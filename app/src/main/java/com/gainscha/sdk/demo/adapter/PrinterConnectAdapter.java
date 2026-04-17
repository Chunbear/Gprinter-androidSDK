package com.gainscha.sdk.demo.adapter;

import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.gainscha.sdk.demo.databinding.ListItemPrinterBinding;
import com.gainscha.sdk2.model.BluetoothPrinterDevice;
import com.gainscha.sdk2.model.PrinterDevice;
import com.gainscha.sdk2.model.SerialPortPrinterDevice;
import com.gainscha.sdk2.model.UsbAccessoryPrinterDevice;
import com.gainscha.sdk2.model.UsbPrinterDevice;

import java.util.ArrayList;
import java.util.List;

public class PrinterConnectAdapter extends RecyclerView.Adapter<PrinterConnectAdapter.Holder> {

    private List<PrinterDevice> items;
    private final ArrayList<PrinterDevice> allDevices = new ArrayList<>();
    private final ArrayList<PrinterDevice> onlyGpPrinterDevices = new ArrayList<>();
    private boolean isFilter = false;
    public static final int CONNECTION_TYPE_ALL = 0;
    public static final int CONNECTION_TYPE_BLUETOOTH = 1;
    public static final int CONNECTION_TYPE_USB = 2;
    public static final int CONNECTION_TYPE_SERIAL = 3;
    private int connectionTypeFilter = CONNECTION_TYPE_ALL;

    public boolean isFilter() {
        return isFilter;
    }

    public void setFilter(boolean filter) {
        isFilter = filter;
        updateFilteredList();
//        items = isFilter ? onlyGpPrinterDevices : allDevices;
//        notifyDataSetChanged();
    }

    /**
     * 设置连接方式过滤
     *
     * @param connectionType 连接类型：0-全部，1-蓝牙，2-USB，3-串口
     */
    public void setConnectionTypeFilter(int connectionType) {
        this.connectionTypeFilter = connectionType;
        updateFilteredList();
    }

    /**
     * 根据连接方式筛选过滤设备
     */
    private void updateFilteredList() {
        if (connectionTypeFilter == CONNECTION_TYPE_ALL) {
            items = isFilter ? onlyGpPrinterDevices : allDevices;
        } else {
            ArrayList<PrinterDevice> filteredList = new ArrayList<>();
            ArrayList<PrinterDevice> sourceList = isFilter ? onlyGpPrinterDevices : allDevices;
            for (PrinterDevice device : sourceList) {
                boolean shouldAdd = false;
                switch (connectionTypeFilter) {
                    case CONNECTION_TYPE_BLUETOOTH:
                        shouldAdd = device instanceof BluetoothPrinterDevice;
                        break;
                    case CONNECTION_TYPE_USB:
                        shouldAdd = device instanceof UsbPrinterDevice || device instanceof UsbAccessoryPrinterDevice;
                        break;
                    case CONNECTION_TYPE_SERIAL:
                        shouldAdd = device instanceof SerialPortPrinterDevice;
                        break;
                }
                if (shouldAdd) {
                    filteredList.add(device);
                }
            }
            items = filteredList;
        }
        notifyDataSetChanged();
    }
    /**
     * 获取所有设备数量
     */
    public int getAllDevicesCount() {
        return allDevices.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        private final ListItemPrinterBinding binding;

        public Holder(@NonNull ListItemPrinterBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    public void addItem(PrinterDevice printerDevice) {
        allDevices.add(printerDevice);
        if (printerDevice instanceof BluetoothPrinterDevice) {
            BluetoothDevice device = ((BluetoothPrinterDevice) printerDevice).getBluetoothDevice();
            String name = device.getName();
            if (name != null/* && device.getBluetoothClass().getMajorDeviceClass() == BluetoothClass.Device.Major.IMAGING*/) {
                if (name.startsWith("Printer") || name.startsWith("Gprinter") || name.startsWith("GP")) {
                    onlyGpPrinterDevices.add(printerDevice);
                }
            }
        }
        updateFilteredList();
//
//        items.add(item);
//        notifyItemInserted(items.size() - 1);
    }

    public PrinterDevice getItem(int position) {
        if (position >= 0 && position < items.size()) {
            return items.get(position);
        }
        return null;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ListItemPrinterBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.binding.name.setText(items.get(position).getPrinterName());
    }

    @Override
    public int getItemCount() {
        return items == null ? 0 : items.size();
    }

}
