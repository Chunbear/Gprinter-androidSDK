package com.gainscha.sdk.demo.ui;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.gainscha.sdk.demo.R;
import com.gainscha.sdk.demo.adapter.PrinterConnectAdapter;
import com.gainscha.sdk.demo.databinding.ActivityPrinterConnectBinding;
import com.gainscha.sdk.demo.util.OnRecyclerViewItemClickListener;
import com.gainscha.sdk2.ConnectionListener;
import com.gainscha.sdk2.Printer;
import com.gainscha.sdk2.PrinterFinder;
import com.gainscha.sdk2.model.BluetoothPrinterDevice;
import com.gainscha.sdk2.model.PrinterDevice;
import com.gainscha.sdk2.model.SerialPortPrinterDevice;
import com.gainscha.sdk2.model.UsbAccessoryPrinterDevice;
import com.gainscha.sdk2.model.UsbPrinterDevice;
import com.gainscha.sdk2.model.WifiPrinterDevice;

public class PrinterConnectActivity extends AppCompatActivity implements PrinterFinder.SearchPrinterResultListener, ConnectionListener {

    private final PrinterFinder finder = new PrinterFinder();
    private ActivityPrinterConnectBinding binding;
    private PrinterConnectAdapter adapter;
    private LoadingDialog loadingDialog;
    private int currentConnectionType = PrinterConnectAdapter.CONNECTION_TYPE_ALL;
    private boolean isFirstSelection = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        adapter = new PrinterConnectAdapter();
        loadingDialog = new LoadingDialog(this);
        binding = ActivityPrinterConnectBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        binding.recyclerview.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerview.setAdapter(adapter);
        binding.recyclerview.addOnItemTouchListener(new OnRecyclerViewItemClickListener(binding.recyclerview) {
            @Override
            protected void onItemClick(RecyclerView.ViewHolder vh, int position) {
                loadingDialog.show();
                PrinterDevice printerDevice = adapter.getItem(position);
                // connect printer
                Printer.connect(printerDevice);
            }
        });
        binding.swFilter.setOnCheckedChangeListener((view, isChecked) -> {
            System.out.println("BlueToothDeviceActivity.initView sw_filter isChecked:" + isChecked);
            adapter.setFilter(isChecked);
        });
        //初始化连接方式Spinner
        initConnectionTypeSpinner();
        // add printer connection listener
        Printer.addConnectionListener(this);
        // find printer devices(bluetooth wifi usb serial_port)

        if (checkBluetoothPermission()) {
            finder.searchPrinters(this);
        }
    }

    private void initConnectionTypeSpinner() {
        ArrayAdapter<CharSequence> spinnerAdapter = ArrayAdapter.createFromResource(
                this,
                R.array.connection_types,
                android.R.layout.simple_spinner_item
        );
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerConnectionType.setAdapter(spinnerAdapter);
        
        binding.spinnerConnectionType.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                // 跳过首次自动触发的选择事件
                if (isFirstSelection) {
                    isFirstSelection = false;
                    currentConnectionType = position;
                    return;
                }
                
                currentConnectionType = position;
                // 使用适配器的过滤功能
                adapter.setConnectionTypeFilter(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // 不做处理
            }
        });
    }

    private boolean checkBluetoothPermission() {
        String[] pms;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return true;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            pms = new String[]{
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.ACCESS_FINE_LOCATION
            };
        } else {
            pms = new String[]{
                    Manifest.permission.BLUETOOTH,
                    Manifest.permission.ACCESS_FINE_LOCATION
            };
        }
        for (String pm : pms) {
            if (checkSelfPermission(pm) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(pms, 100);
                return false;
            }
        }
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 100) {
            boolean grantAll = true;
            for (int r : grantResults) {
                if (r != PackageManager.PERMISSION_GRANTED) {
                    grantAll = false;
                    break;
                }
            }
            if (grantAll) {
                finder.searchPrinters(this);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // stop find printer device
        finder.stopSearchDevice();
        // remove printer connection listener
        Printer.removeConnectionListener(this);
    }

    @SuppressLint("MissingPermission")
    @Override
    public void onSearchBluetoothPrinter(BluetoothPrinterDevice device) {
        adapter.addItem(device);
    }

    @Override
    public void onSearchUsbPrinter(UsbPrinterDevice device) {
        adapter.addItem(device);
    }

    @Override
    public void onSearchUsbPrinter(UsbAccessoryPrinterDevice device) {
        adapter.addItem(device);
    }

    @Override
    public void onSearchNetworkPrinter(WifiPrinterDevice device) {
        adapter.addItem(device);
    }

    @Override
    public void onSearchSerialPortPrinter(SerialPortPrinterDevice device) {
        adapter.addItem(device);
    }

    @Override
    public void onSearchCompleted() {

    }

    @Override
    public void onPrinterConnected(Printer printer) {
        loadingDialog.dismiss();
        finish();
        Toast.makeText(this, "连接成功", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onPrinterConnectFail(Printer printer) {
        loadingDialog.dismiss();
        Toast.makeText(this, "连接失败", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onPrinterDisconnect(Printer printer) {
        loadingDialog.dismiss();
        Toast.makeText(this, "连接断开", Toast.LENGTH_SHORT).show();
    }

}