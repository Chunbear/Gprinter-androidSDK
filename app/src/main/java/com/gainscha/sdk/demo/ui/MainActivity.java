package com.gainscha.sdk.demo.ui;

import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.gainscha.fimage.FImage;
import com.gainscha.sdk.demo.R;
import com.gainscha.sdk.demo.databinding.ActivityMainBinding;
import com.gainscha.sdk.demo.util.BitmapUtil;
import com.gainscha.sdk.demo.util.DataQueue;
import com.gainscha.sdk.demo.util.Util;
import com.gainscha.sdk2.ConnectionListener;
import com.gainscha.sdk2.model.Instruction;
import com.gainscha.sdk2.model.PrinterState;
import com.gainscha.sdk2.util.KLog;
import com.gainscha.sdk2.Printer;
import com.gainscha.sdk2.PrinterResponse;
import com.gainscha.sdk2.command.Cpcl;
import com.gainscha.sdk2.command.Esc;
import com.gainscha.sdk2.command.EscForDotPrinter;
import com.gainscha.sdk2.command.Tspl;
import com.gainscha.sdk2.command.Zpl;
import com.gainscha.sdk2.command.zpl.BitmapDataFormat;
import com.gainscha.sdk2.command.zpl.Code128Mode;
import com.gainscha.sdk2.command.zpl.LengthUnit;
import com.gainscha.sdk2.command.zpl.PaperType;
import com.gainscha.sdk2.command.zpl.PrintMode;
import com.gainscha.sdk2.command.zpl.Rotation;
import com.gainscha.sdk2.command.zpl.TextAlignment;
import com.gainscha.sdk2.model.Instruction;
import com.gainscha.sdk2.model.PrinterState;
import com.gainscha.sdk2.model.PrintStatus;

import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;

public class MainActivity extends AppCompatActivity implements Toolbar.OnMenuItemClickListener, ConnectionListener {

    private ActivityMainBinding binding;
    private Printer printer;
    private LoadingDialog loadingDialog;
    private static final String TAG = "MainActivity";
    private static final int REQ_BITMAP_ADJUST = 100;
    private float brightness = 2f;
    private float gamma = 3.6f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        loadingDialog = new LoadingDialog(this);
        binding.toolbar.setOnMenuItemClickListener(this);
        //Add printer connection listener
        Printer.addConnectionListener(this);
        if (!Printer.getConnectedPrinters().isEmpty()) {
            printer = Printer.getConnectedPrinters().get(0);
            binding.toolbar.getMenu().getItem(0).setTitle(R.string.connected);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        //Remove printer connected listener
        Printer.removeConnectionListener(this);
        loadingDialog.dismiss();
        if(readThread != null){
            System.out.println("MainActivity.onDestroy readThread.interrupt();");
            readThread.interrupt();
        }
        if(escReadThread != null){
            System.out.println("MainActivity.onDestroy escReadThread.interrupt();");
            escReadThread.interrupt();
        }
    }

    private boolean isConnectedFirst;
    @Override
    public void onPrinterConnected(Printer printer) {
        isConnectedFirst = true;
        binding.toolbar.getMenu().getItem(0).setTitle(R.string.connected);
        this.printer = printer;
        
        // 连接成功后立即检查打印机硬件状态
        Log.i(TAG, "打印机已连接，正在检查硬件状态...");
        printer.getPrinterStatus(Instruction.ESC, 1500, new PrinterResponse<PrinterState>() {
            @Override
            public void onPrinterResponse(PrinterState state) {
                if (state != null) {
                    String errorMsg = null;
                    if (state.isOutOfPaper()) {
                        errorMsg = "打印机已连接，但检测到：纸尽";
                    } else if (state.isOpenCover()) {
                        errorMsg = "打印机已连接，但检测到：开盖";
                    } else if (state.isJampPaper()) {
                        errorMsg = "打印机已连接，但检测到：卡纸";
                    } else if (state.isPausePrint()) {
                        errorMsg = "打印机已连接，但检测到：暂停状态";
                    } else if (state.isOtherError()) {
                        errorMsg = "打印机已连接，但检测到：其他错误";
                    }
                    
                    if (errorMsg != null) {
                        final String finalErrorMsg = errorMsg;
                        Log.w(TAG, "连接后状态检查: " + finalErrorMsg);
                        runOnUiThread(() -> {
                            Toast.makeText(MainActivity.this, finalErrorMsg, Toast.LENGTH_LONG).show();
                        });
                    } else {
                        Log.i(TAG, "连接后状态检查: 打印机状态正常");
                        runOnUiThread(() -> {
                            Toast.makeText(MainActivity.this, "打印机已连接，状态正常", Toast.LENGTH_SHORT).show();
                        });
                    }
                } else {
                    Log.w(TAG, "连接后状态检查: 无法获取打印机状态");
                }
            }
        });
    }

    @Override
    public void onPrinterConnectFail(Printer printer) {
    }

    @Override
    public void onPrinterDisconnect(Printer printer) {
        binding.toolbar.getMenu().getItem(0).setTitle("搜索全部");
        this.printer = null;
    }

    private void print(byte[] bytes){
        print(bytes, null);
    }
    private void print(byte[] bytes, PrinterResponse<byte[]> printerResponse){
        try {
            if(isConnectedFirst){
                isConnectedFirst = false;
                if(binding.cbBitmapCacheSetZero.isChecked()) { // 位图缓存置零
                    byte[] zeros = new byte[2048];
                    System.out.println("MainActivity.print 位图缓存置零");
                    printer.print(zeros, null);
                }
            }
            printer.print(bytes, printerResponse);
        }catch (IOException e){
            e.printStackTrace();
        }
    }

    @Override
    public boolean onMenuItemClick(MenuItem item) {
        if (item.getItemId() == R.id.menu_printer) {
            if (printer != null && printer.isConnected()) {
                //disconnect printer dialog
                new AlertDialog.Builder(this)
                    .setTitle(R.string.disconnect_printer)
                    .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            printer.disconnect();
                        }
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
            } else {
                //connect printer
                Intent intent = new Intent(this, PrinterConnectActivity.class);
                startActivity(intent);
            }
        }
        return true;
    }

    private boolean checkPrinterConnected() {
        if (printer != null && printer.isConnected()) {
            return true;
        } else {
            Toast.makeText(this, R.string.toast_printer_not_connect, Toast.LENGTH_SHORT).show();
        }
        return false;
    }

    public void onClickGetPrinterStatus(View view) {
        if (checkPrinterConnected()) {
            printer.getPrinterStatus(Instruction.ESC, new PrinterResponse<PrinterState>() {
                @Override
                public void onPrinterResponse(PrinterState printerState) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if(printerState==null) return;
                            Toast.makeText(MainActivity.this, "status: " + Integer.toHexString(printerState.getStatus()), Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            });
        }
    }

    public void onClickDrawBitmap(View view) {
        startActivity(new Intent(this, BitmapCanvasActivity.class));
    }

    public void onClickBitmapAdjust(View view) {
        startActivityForResult(new Intent(this, BitmapAdjustActivity.class), REQ_BITMAP_ADJUST);
    }

    public void onClickPrintEscImage(View view) {
        if (checkPrinterConnected()) {
            try {
                loadingDialog.show();
                float width = 48 * 8;
                Esc cmd = new Esc();
                cmd.initPrinter();
                cmd.setPrintableWidth((int) width);
                try {
                    String[] fileList = getAssets().list("avatar");
                    for (String file : fileList) {
                        Bitmap bitmap = BitmapFactory.decodeStream(getAssets().open("avatar/" + file));
                        bitmap = Util.resizeBitmap(bitmap, (int) width, (int) (bitmap.getHeight() * width / bitmap.getWidth()));
                        bitmap = FImage.threshold(bitmap, brightness, gamma, true);
                        cmd.addBitmap(bitmap, true);
                        cmd.printAndFeedBackLines(1);
                    }
                } catch (IOException e) {
                    e.printStackTrace();
                }
                print(cmd.getBytes(), null);
            } finally {
                loadingDialog.dismiss();
            }
        }
    }

    public void onClickPrintPdf(View view){
        if (checkPrinterConnected()) {
            Intent intent = new Intent(MainActivity.this,PdfFileActivity.class);
            startActivity(intent);
        }

    }

    public void onClickPrintEsc(View view) {
        if (checkPrinterConnected()) {
            try {
                loadingDialog.show();
                Esc esc = new Esc();
                esc.initPrinter();
                esc.setTextFont(Esc.TEXT_FONT_KANJI);
                esc.addText("小票打印\n");
                esc.setTextMultiply(2, 2);
                esc.addText("放大字体\n");
                esc.setTextMultiply(1, 1);
                esc.setBarcodeModuleWidth(2);
                esc.addBarcode(Esc.BARCODE_CODE128, "123456787");
                esc.setQrcodeModuleSize(3);
                esc.addQrcode("Qrcode");
                Bitmap bitmap = BitmapFactory.decodeResource(getResources(), R.drawable.keai);
                bitmap = Util.resizeBitmap(bitmap, 400, (int) (bitmap.getHeight() * 400f / bitmap.getWidth()));
                esc.addBitmap(bitmap, true);
                esc.printAndFeedBackLines(1);
                print(esc.getBytes(), null);
            } finally {
                loadingDialog.dismiss();
            }
        }
    }
    public void onClickPrintEscDot(View view) {
        if (checkPrinterConnected()) {
            try {
                loadingDialog.show();
                EscForDotPrinter esc = new EscForDotPrinter();
                esc.initPrinter();
                esc.setTextFont(Esc.TEXT_FONT_KANJI);
                esc.addText("小票打印\n");
                esc.addText("放大字体\n");
                esc.addBarcode(Esc.BARCODE_EAN8,100,50,true,15,"454546546");
                esc.addQrcode(100,100,"sdfsdfsdfsdf");
//                Bitmap bitmap = BitmapFactory.decodeResource(getResources(), R.drawable.keai);
//                bitmap = Util.resizeBitmap(bitmap, 400, (int) (bitmap.getHeight() * 400f / bitmap.getWidth()));
//                esc.addBitmap(bitmap, true);
                esc.printAndFeedBackLines(1);
                print(esc.getBytes(), null);
            } finally {
                loadingDialog.dismiss();
            }
        }
    }

    public void onClickPrintZpl(View view) {
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:SS");
        int x = 0;
        int y = 0;
        Bitmap bitmap = BitmapFactory.decodeResource(getResources(), R.drawable.man);
        bitmap = Util.resizeBitmap(bitmap, 640, (int) (bitmap.getHeight() * 640f / bitmap.getWidth()));
        Zpl zpl = new Zpl();
        zpl.pageBegin()
            //标签大小
            .setSize(80 * 12, 2400)
            //打印后清除内容
            .setCleanUpAfterPrint(true)
            //水平镜像
            .setHorizontalMirror(false)
            //反向出纸
            .setVerticalReverse(false)
            //标签偏移
            .setOffset(0, 0)
            //撕纸偏移
            .setTearOffset(0)
            //打印速度
            .setSpeed(3)
            //打印浓度
            .setDensity(10)
            //文本对齐和旋转
            .setTextAlignAndRotation(Rotation.ROTATE_0, TextAlignment.LEFT)
            //纸张类型
            .setPaperType(PaperType.CONTINUOUS, 0)
            //打印模式：热敏
            .setPrintMode(PrintMode.DIRECT_THERMAL)
            //全局长度单位：点
            .setGlobalLengthUnit(LengthUnit.DOT)
            .addFieldSeparator()
            //设置默认字体
            .setDefaultFont('0', 30, 40)
            //设置字体
            .setFont('0', Rotation.ROTATE_0, 120, 80)
            .moveTo(x, y).addText("ZPL command test")
            .moveTo(x, y += 80).addText(dateFormat.format(new Date()))
            .moveTo(x, y += 80).setFont('0', Rotation.ROTATE_0, 60, 80).addText("font 0")
            .moveTo(x, y += 80).setFont('1', Rotation.ROTATE_0, 30, 40).addText("font 1")
            .moveTo(x, y += 80).setFont('0', Rotation.ROTATE_90, 60, 80).addText("rotate 90")
            .moveTo(x, y += 80).setFont('0', Rotation.ROTATE_180, 60, 80).addText("rotate 180")
            .moveTo(x, y += 80).addBarcode128(Rotation.ROTATE_0,
                80,
                true,
                false,
                true,
                Code128Mode.AUTO,
                "hello code128")
            .moveTo(x, y += 100).addBarcodeAztec(Rotation.ROTATE_0,
                10,
                false,
                2,
                false,
                1,
                "0",
                "gainscha")
            .moveTo(x, y += 200).addBarcode11(
                Rotation.ROTATE_0,
                80,
                true,
                false,
                true,
                "123456")
            .moveTo(x, y += 80).addBarcode39(Rotation.ROTATE_0,
                80,
                true,
                false,
                true,
                "123456")
            .moveTo(x, y += 80).addBarcodeEAN13(Rotation.ROTATE_0,
                80,
                true,
                false,
                "123456789123")
            .moveTo(x, y += 120).addLine(400, 1)
            .moveTo(x, y += 20).addBox(400, 80, 1, false, 5)
            .moveTo(x, y += 80).addBox(400, 80, 1, true, 5)
            .moveTo(x, y += 100).addBox(400, 80, 1, true, 5)
            .moveTo(x, y += 200)
            .addBitmap(bitmap, BitmapDataFormat.ASCII, true)
            .setPrintCount(1)
            .pageEnd();
        if (checkPrinterConnected()) {
            print(zpl.getBytes());
        }
    }

    public void onClickPrintCpcl(View view) {
        if (checkPrinterConnected()) {
            Bitmap bitmap = BitmapFactory.decodeResource(getResources(), R.drawable.man);
            int width = 480;
            int height = (int) (bitmap.getHeight() * ((float) width) / bitmap.getWidth());
            bitmap = Util.resizeBitmap(bitmap, width, height);

            Cpcl cmd = new Cpcl();
            cmd.addInitializePrinter(0, bitmap.getHeight(), 1);
            cmd.addPagewidth(bitmap.getWidth());
            cmd.addJustification(Cpcl.ALIGNMENT.CENTER);
            cmd.addBitmap(0, 0, bitmap, false, true);
            cmd.addPrint();
            byte[] bytes = cmd.getBytes();
            print(bytes);
        }
    }

    public void onClickPrintTspl(View view) {
        if (checkPrinterConnected()) {
            Tspl cmd = getTsplCmd(0);
            byte[] data = cmd.getBytes();
            print(data);
        }
    }
    private Tspl getTsplCmd(int count){
        Tspl cmd = new Tspl();
        int y = 0;
        //set label size
        cmd.addSize(60, 120);
        //clear buffer
        cmd.addCls();
        //add text
        cmd.addText(0, y, Tspl.FONT_TSS24, 0, 1, 1, "This is count: "+count);
        y += 30;
        //add text by bitmap
        cmd.addTextByBitmap(0, y, 0, 36, "8888888", null);
        y += 50;
        //barcode
        cmd.add1DBarcode(0, y, Tspl.BARCODE_CODE_128, 60, true, 0, "12345678");
        y += 90;
        //qrcode
        cmd.addQRCode(0, y, Tspl.BARCODE_ERROR_LEVEL_MEDIUM, 5, 0, "This is a qrcode");
        y += 150;
        //line
        cmd.addBar(0, y, 400, 2);
        y += 20;
        //rectangle
        cmd.addBox(0, y, 400, y + 60, 2);
        y += 80;
        //bitmap

        Bitmap bitmap = BitmapFactory.decodeResource(getResources(), R.drawable.keai);
        bitmap = Util.resizeBitmap(bitmap, 400, (int) (bitmap.getHeight() * 400f / bitmap.getWidth()));
        cmd.addBitmap(0, y, bitmap, bitmap.getWidth(), Tspl.BITMAP_MODE.OVERWRITE, true);
        //print count
        cmd.addPrint(1);
        return cmd;
    }
    private Thread readThread = null;
    private Thread escReadThread = null;
    private final DataQueue<Tspl> cmdDataQueue = new DataQueue<>();
    private final DataQueue<Esc> escCmdDataQueue = new DataQueue<>();
    public void onClickPrintTsplQueue(View view){
        if (!checkPrinterConnected()) {
            System.out.println("MainActivity.onClickPrintTsplQueue 请先连接打印机");
            return;
        }
        String numStr = binding.etQueueNum.getText().toString();
        numStr = numStr.isEmpty() ? "1": numStr;
        final int queueNum = Integer.parseInt(numStr);
        //TODO 队列写线程
        new Thread(()->{
            ArrayList<Tspl> cmds = new ArrayList<>();
            for (int i = 0; i < queueNum; i++) {
                cmds.add(getTsplCmd(i+1));
            }

            for (Tspl item : cmds) {
                cmdDataQueue.enqueue(item);
                try { // 模仿数据制作耗时
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
        }).start();

        //TODO 队列读线程
        if(readThread == null) {
            readThread = new Thread(() -> {
                while (!readThread.isInterrupted()){
                    if (cmdDataQueue.isEmpty()){continue;}
                    Tspl cmd = cmdDataQueue.dequeue();
                    byte[] data = cmd.getBytes();
                    print(data);
                }
                System.out.println("MainActivity.onClickPrintTsplQueue readThread.isInterrupted:" + readThread.isInterrupted());
            });
            readThread.start();
        }
    }

    private Esc getEscCmd(int count){
        Esc esc = new Esc();
        esc.initPrinter();
        esc.addText("ESC#" + count + "\n");
        Bitmap bitmapFromAssets =loadBitmapFromAssets("880x440.png");
        if (bitmapFromAssets != null){
            Bitmap rotateBitmap= BitmapUtil.rotateBitmap(bitmapFromAssets,90);//旋转90度
            if (rotateBitmap != null){
                esc.addBitmap(rotateBitmap,true);
                if (!rotateBitmap.isRecycled()){
                    rotateBitmap.recycle(); //回收
                }
            }else {
                System.out.println("图片旋转失败");
            }
            if (!bitmapFromAssets.isRecycled()){
                bitmapFromAssets.recycle(); //回收
            }
        }
//        esc.setTextFont(Esc.TEXT_FONT_KANJI);
//        esc.addText("ESC小票打印 #" + count + "\n");
//        esc.setTextMultiply(2, 2);
//        esc.addText("放大字体\n");
//        esc.addText("内容行 1\n");
//        esc.addText("内容行 2\n");
//        esc.addText("内容行 3\n");
//        esc.addText("内容行 4\n");
//        esc.addText("内容行 5\n");
//        esc.addText("内容行 6\n");
//        esc.setTextMultiply(1, 1);
//        esc.setBarcodeModuleWidth(2);
//        esc.addBarcode(Esc.BARCODE_CODE128, "12345678" + count);
//        esc.setQrcodeModuleSize(3);
//        esc.addQrcode("Qrcode-" + count);
        esc.printAndFeedLines(3);
        esc.setCutterAfterPrint(Esc.CUT_MODE_FULL, 0);
        return esc;
    }

    /**
     * 从assets加载图片
     * @param image
     * @return
     */
    private Bitmap loadBitmapFromAssets(String image) {
        InputStream inputStream = null;
        try {
            inputStream = getAssets().open(image);
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeStream(inputStream, null, options);
        } catch (IOException e) {
            Log.e(TAG,"加载图片异常"+e.getMessage());
            return  null;
        }finally {
            if (inputStream != null){
                try {
                    inputStream.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    public void onClickPrintEscQueue(View view){
        if (!checkPrinterConnected()) {
            System.out.println("MainActivity.onClickPrintEscQueue 请先连接打印机");
            Toast.makeText(this, "请先连接打印机", Toast.LENGTH_SHORT).show();
            return;
        }
        String numStr = binding.etEscQueueNum.getText().toString();
        numStr = numStr.isEmpty() ? "1": numStr;
        final int queueNum = Integer.parseInt(numStr);

        // 使用一票一控功能进行队列打印
        new Thread(() -> {
            final java.util.concurrent.atomic.AtomicBoolean stopQueue = new java.util.concurrent.atomic.AtomicBoolean(false);

            // 打印前先检查状态，如果不正常（且用户取消等待），则退出
            if (!waitForPrinterRecovery(0, queueNum)) {
                Log.e(TAG, "初始状态检查未通过，取消打印");
                return;
            }

            final int[] iWrapper = {0};

            while (iWrapper[0] < queueNum) {
                int i = iWrapper[0];
                if (stopQueue.get()) {
                    Log.w(TAG, "队列已停止，取消后续打印任务");
                    break;
                }

                final int currentIndex = i + 1;
                final Esc cmd = getEscCmd(currentIndex);
                final byte[] data = cmd.getBytes();

                Log.i(TAG, "开始打印第 " + currentIndex + " 份，共 " + queueNum + " 份，数据长度: " + data.length + " 字节");

                // 使用 CountDownLatch 等待状态返回
                final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
                final PrintStatus[] resultStatus = new PrintStatus[1];

                try {
                    printer.printWithOrderTracking(data, new PrinterResponse<PrintStatus>() {
                        @Override
                        public void onPrinterResponse(PrintStatus status) {
                            long duration = System.currentTimeMillis() - System.currentTimeMillis();
                            Log.i(TAG, "收到状态回调，耗时: " + duration + "ms");

                            resultStatus[0] = status;

                            if (status != null) {
                                int statusCode = status.getStatusCode();
                                Log.d(TAG, "状态码: 0x" + Integer.toHexString(statusCode) + " (" + statusCode + ")");
                                if (status.getOrderNumber() > 0) {
                                    Log.d(TAG, "订单号: " + status.getOrderNumber());
                                }

                                final String statusMsg = parseStatusMessage(status);
                                Log.i(TAG, "第 " + currentIndex + " 份打印状态: " + statusMsg);

                                // 如果状态不是打印成功(0x20)
                                if (statusCode != 0x20) {
                                    Log.e(TAG, "打印状态异常(0x" + Integer.toHexString(statusCode) + ")，需要等待恢复");
                                    // 不要在回调中直接设置停止标志，让主线程去处理恢复逻辑
                                    // 只显示提示信息
                                    runOnUiThread(() -> {
                                        Toast.makeText(MainActivity.this,
                                                "第 " + currentIndex + "/" + queueNum + " 份: " + statusMsg,
                                                Toast.LENGTH_LONG).show();
                                    });
                                } else {
                                    // 成功状态：每一份都显示提示
                                    // 成功状态：每一份都显示提示
                                    runOnUiThread(() -> {
                                        Toast.makeText(MainActivity.this,
                                                "已完成 " + currentIndex + "/" + queueNum + " 份",
                                                Toast.LENGTH_SHORT).show();
                                    });
                                }
                            } else {
                                Log.w(TAG, "第 " + currentIndex + " 份打印状态为空");
                            }

                            // 释放锁
                            latch.countDown();
                        }
                    });

                    // 等待状态回调完成（最多等待6秒，比SDK超时多1秒）
                    Log.d(TAG, "等待第 " + currentIndex + " 份的状态返回...");
                    boolean received = latch.await(6, java.util.concurrent.TimeUnit.SECONDS);


                    if (stopQueue.get()) {
                        Log.w(TAG, "检测到停止标志，退出队列循环");
                        break;
                    }

                    // 检查是否超时、无结果或状态异常
                    boolean isErrorStatus = resultStatus[0] != null && resultStatus[0].getStatusCode() != 0x20;
                    if (!received || resultStatus[0] == null || isErrorStatus) {
                        Log.w(TAG, "打印异常(超时/无响应/错误状态)，开始轮询恢复...");
                        // 在主线程调用恢复逻辑，会阻塞直到恢复或取消
                        boolean recovered = waitForPrinterRecovery(currentIndex, queueNum);

                        if (recovered) {
                            Log.i(TAG, "状态已恢复，等待用户确认是否重试");
                            // 弹出对话框询问用户是否重试当前份
                            final java.util.concurrent.atomic.AtomicBoolean retryCurrent = new java.util.concurrent.atomic.AtomicBoolean(true);
                            final java.util.concurrent.CountDownLatch confirmLatch = new java.util.concurrent.CountDownLatch(1);

                            runOnUiThread(() -> {
                                new androidx.appcompat.app.AlertDialog.Builder(MainActivity.this)
                                        .setTitle("状态已恢复")
                                        .setMessage("是否重试打印第 " + currentIndex + " 份？\n\n注意：如果刚才已经打印出纸，请选择【跳过】以免重复。")
                                        .setCancelable(false)
                                        .setPositiveButton("重试当前份", (dialog, which) -> {
                                            retryCurrent.set(true);
                                            confirmLatch.countDown();
                                        })
                                        .setNegativeButton("跳过，打下一份", (dialog, which) -> {
                                            retryCurrent.set(false);
                                            confirmLatch.countDown();
                                        })
                                        .show();
                            });

                            try {
                                confirmLatch.await();
                            } catch (InterruptedException e) {
                                break;
                            }

                            // 清除停止标志，允许继续打印
                            stopQueue.set(false);

                            if (retryCurrent.get()) {
                                Log.i(TAG, "用户选择重试当前份");
                                continue; // 重试当前份
                            } else {
                                Log.i(TAG, "用户选择跳过当前份");
                                // 正常流程会执行 iWrapper[0]++，从而进入下一份
                            }
                        } else {
                            Log.w(TAG, "恢复失败或用户取消，停止队列");
                            stopQueue.set(true);
                            break;
                        }
                    }

                    // 短暂延迟，避免连续发送过快（减少延迟以提高打印速度）
                    Thread.sleep(50);

                } catch (IOException e) {
                    Log.e(TAG, "第 " + currentIndex + " 份打印失败: " + e.getMessage(), e);
                    final String errorMsg = e.getMessage();
                    runOnUiThread(() -> {
                        Toast.makeText(MainActivity.this,
                                "第 " + currentIndex + "/" + queueNum + " 份打印失败: " + errorMsg,
                                Toast.LENGTH_LONG).show();
                    });
                    break; // 出错则停止后续打印
                } catch (InterruptedException e) {
                    Log.e(TAG, "打印线程被中断", e);
                    break;
                }
                iWrapper[0]++;
            }

            // 根据是否有错误，显示不同的完成消息
            if (stopQueue.get()) {
                Log.w(TAG, "ESC队列打印中断");
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "打印中断", Toast.LENGTH_LONG).show();
                });
            } else {
                Log.i(TAG, "ESC队列打印完成");
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "队列打印完成", Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }
    
    /**
     * 解析打印状态消息（一票一控）
     * 
     * 状态判定说明：
     * - SDK会发送指令1（开始标记）和指令2（结束标记）
     * - 根据打印机返传的两个指令的顺序和订单号来判定状态
     * 
     * @param status 打印状态
     * @return 状态描述
     */
    private String parseStatusMessage(PrintStatus status) {
        int statusCode = status.getStatusCode();
        StringBuilder msg = new StringBuilder();
        
        // 解析订单状态码（一票一控）
        switch (statusCode) {
            case 0x20:
                // 指令1、指令2按顺序解析，且订单号一致，打印机过程无报错
                msg.append("打印成功");
                break;
            case 0x21:
                msg.append("打印中");
                break;
            case 0x22:
                // 指令1、指令2未按顺序解析，或订单号不一致
                msg.append("丢单");
                break;
            case 0x23:
                // 指令2阻塞期间打印机纸尽
                msg.append("纸尽");
                break;
            case 0x24:
                // 指令2阻塞期间打印机开盖
                msg.append("开盖");
                break;
            case 0x25:
                // 指令2阻塞期间打印机过热
                msg.append("过热");
                break;
            case 0x26:
                // 指令2阻塞期间打印机卡切刀
                msg.append("卡切刀");
                break;
            default:
                msg.append("未知状态码: 0x").append(Integer.toHexString(statusCode));
                break;
        }
        
        return msg.toString();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_BITMAP_ADJUST && resultCode == RESULT_OK && data != null) {
            brightness = data.getFloatExtra(BitmapAdjustActivity.EXTRA_BRIGHTNESS, 0f);
            gamma = data.getFloatExtra(BitmapAdjustActivity.EXTRA_GAMMA, 0f);
        }
    }

    public void onClickWifiPrinterConnectTest(View view) {
        startActivity(new Intent(this, TestConnectActivity.class));
    }

    /**
     * 轮询等待打印机状态恢复正常
     * @param currentIndex 当前打印份数
     * @param queueNum 总打印份数
     * @return true=状态已恢复正常, false=用户取消或超时
     */
    private boolean waitForPrinterRecovery(int currentIndex, int queueNum) {
        int retryCount = 0;
        final int MAX_RETRIES = 6;

        while (true) {
            final java.util.concurrent.CountDownLatch statusLatch = new java.util.concurrent.CountDownLatch(1);
            final int[] hardwareStatus = new int[1];
            hardwareStatus[0] = -1;

            try {
                // 使用原始字节命令查询打印机硬件状态: 0x10, 0x04, 0x02
                printer.print(new byte[]{0x10, 0x04, 0x02}, (PrinterResponse<byte[]>) data -> {
                    if (data != null && data.length > 0) {
                        hardwareStatus[0] = data[0] & 0xFF;
                        Log.i(TAG, "查询到硬件状态: 0x" + String.format("%02X", hardwareStatus[0]));
                    }
                    statusLatch.countDown();
                });
            } catch (IOException e) {
                Log.e(TAG, "查询打印机状态失败: " + e.getMessage(), e);
                return false;
            }

            try {
                // 增加超时时间，避免频繁查询干扰USB打印
                statusLatch.await(4000, java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Log.e(TAG, "等待被中断", e);
                return false;
            }

            // 过滤掉订单追踪指令的残留数据 0x1D
            if (hardwareStatus[0] == 0x1D) {
                Log.w(TAG, "读到残留数据 0x1D，忽略本次查询，继续重试...");
                continue;
            }

            // 检查卡切刀状态 (10 04 03 -> 返回 0x3A)
            // 无论常规状态是否正常，都要检查卡切刀，因为卡切刀可能不体现在 10 04 02 中
            boolean isCutterError = false;
            if (hardwareStatus[0] != -1) {
                final java.util.concurrent.CountDownLatch cutterLatch = new java.util.concurrent.CountDownLatch(1);
                final int[] cutterStatus = new int[1];
                cutterStatus[0] = -1;

                try {
                    printer.print(new byte[]{0x10, 0x04, 0x03}, (PrinterResponse<byte[]>) data -> {
                        if (data != null && data.length > 0) {
                            cutterStatus[0] = data[0] & 0xFF;
                            Log.i(TAG, "查询错误状态(10 04 03): 0x" + String.format("%02X", cutterStatus[0]));
                        }
                        cutterLatch.countDown();
                    });
                    cutterLatch.await(2000, java.util.concurrent.TimeUnit.MILLISECONDS);
                } catch (Exception e) {
                    Log.e(TAG, "查询卡切刀状态失败", e);
                }

                if (cutterStatus[0] == 0x3A) {
                    isCutterError = true;
                }
            }

            int status = hardwareStatus[0];

            // 1. 状态正常 (0x12) 且 无卡切刀错误
            if (status == 0x12 && !isCutterError) {
                // 只有在重试过程中才提示恢复，避免每次打印前检查都弹窗
                if (retryCount > 0) {
                    Log.i(TAG, "打印机状态已恢复正常");
                    runOnUiThread(() -> {
                        Toast.makeText(MainActivity.this, "状态恢复，继续打印", Toast.LENGTH_SHORT).show();
                    });
                }
                return true;
            }

            // 2. 状态异常
            retryCount++;
            String errorMsg;
            if (isCutterError) errorMsg = "卡切刀";
            else if (status == -1) errorMsg = "无响应";
            else if (status == 0x32) errorMsg = "缺纸";
            else if (status == 0x16) errorMsg = "开盖";
            else if (status == 0x36) errorMsg = "开盖且缺纸";
            else if (status == 0x52) errorMsg = "过热";
            else if (status == 0x72) errorMsg = "过热且缺纸";
            else errorMsg = "异常(0x" + String.format("%02X", status) + ")";

            Log.w(TAG, "打印机异常: " + errorMsg + "，重试 " + retryCount + "/" + MAX_RETRIES);

            final String msg = errorMsg;
            final int currentRetry = retryCount;
            runOnUiThread(() -> {
                String tip = currentIndex > 0 ? ("第 " + currentIndex + " 份: ") : "准备打印: ";
                Toast.makeText(MainActivity.this,
                        tip + "打印机" + msg + "，等待恢复 (" + currentRetry + "/" + MAX_RETRIES + ")",
                        Toast.LENGTH_SHORT).show();
            });

            // 3. 检查是否达到最大重试次数
            if (retryCount >= MAX_RETRIES) {
                final java.util.concurrent.atomic.AtomicBoolean continueWait = new java.util.concurrent.atomic.AtomicBoolean(false);
                final java.util.concurrent.CountDownLatch dialogLatch = new java.util.concurrent.CountDownLatch(1);

                runOnUiThread(() -> {
                    new androidx.appcompat.app.AlertDialog.Builder(MainActivity.this)
                            .setTitle("打印机状态异常")
                            .setMessage("打印机 " + msg + "，长时间未恢复。\n是否取消打印任务？")
                            .setCancelable(false)
                            .setPositiveButton("取消任务", (dialog, which) -> {
                                continueWait.set(false);
                                dialogLatch.countDown();
                            })
                            .setNegativeButton("继续等待", (dialog, which) -> {
                                continueWait.set(true);
                                dialogLatch.countDown();
                            })
                            .show();
                });

                try {
                    dialogLatch.await();
                } catch (InterruptedException e) {
                    return false;
                }

                if (!continueWait.get()) {
                    Log.w(TAG, "用户选择取消任务");
                    return false; // 用户取消
                }
                retryCount = 0; // 用户继续等待，重置计数
            }

            // 4. 等待2秒
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Log.e(TAG, "等待被中断", e);
                return false;
            }
        }
    }

    private int currentOrderNumber = 1;

    private synchronized int getNextOrderNumber() {
        currentOrderNumber++;
        if (currentOrderNumber > 0xFFFF) {
            currentOrderNumber = 1;
        }
        return currentOrderNumber;
    }
}