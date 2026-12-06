package com.honeychecker.app;

import android.annotation.SuppressLint;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;

import org.json.JSONException;

@SuppressLint("MissingPermission")   // permissions MainActivity eke check karala thiyenawa
public class BleManager {

    public interface Listener {
        void onStatus(String status, boolean connected);
        void onReading(HoneyReading reading);
        void onDeviceFound(BluetoothDevice device);
    }

    private final Context ctx;
    private final Listener listener;
    private final BluetoothAdapter adapter;
    private final Handler main = new Handler(Looper.getMainLooper());
    private BluetoothGatt gatt;
    private boolean scanning = false;
    private final StringBuilder buf = new StringBuilder();

    public BleManager(Context ctx, Listener l) {
        this.ctx = ctx;
        this.listener = l;
        BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
        adapter = bm.getAdapter();
    }

    public boolean isBluetoothOn() { return adapter != null && adapter.isEnabled(); }

    // ---------------- Scan ----------------
    private final ScanCallback scanCb = new ScanCallback() {
        @Override public void onScanResult(int type, ScanResult r) {
            BluetoothDevice d = r.getDevice();
            String name = d.getName();
            boolean byName = name != null && name.startsWith(Constants.DEVICE_NAME);
            boolean byUuid = r.getScanRecord() != null && r.getScanRecord().getServiceUuids() != null
                    && r.getScanRecord().getServiceUuids().contains(new ParcelUuid(Constants.SERVICE_UUID));
            if (byName || byUuid) main.post(() -> listener.onDeviceFound(d));
        }
    };

    public void startScan() {
        if (!isBluetoothOn() || scanning) return;
        BluetoothLeScanner sc = adapter.getBluetoothLeScanner();
        if (sc == null) return;
        scanning = true;
        sc.startScan(scanCb);
        listener.onStatus("Scanning...", false);
        main.postDelayed(this::stopScan, 12000);
    }

    public void stopScan() {
        if (!scanning) return;
        scanning = false;
        BluetoothLeScanner sc = adapter.getBluetoothLeScanner();
        if (sc != null) sc.stopScan(scanCb);
    }

    // ---------------- Connect ----------------
    public void connect(BluetoothDevice d) {
        stopScan();
        listener.onStatus("Connecting...", false);
        gatt = d.connectGatt(ctx, false, gattCb, BluetoothDevice.TRANSPORT_LE);
    }

    public void disconnect() {
        stopScan();
        if (gatt != null) gatt.disconnect();
    }

    private final BluetoothGattCallback gattCb = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt g, int status, int newState) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                main.post(() -> listener.onStatus("Connected - setting up...", false));
                g.discoverServices();
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                g.close();
                gatt = null;
                main.post(() -> listener.onStatus("Disconnected", false));
            }
        }

        @Override public void onServicesDiscovered(BluetoothGatt g, int status) {
            g.requestMtu(185);   // JSON eka ekapaarata enna
        }

        @Override public void onMtuChanged(BluetoothGatt g, int mtu, int status) {
            BluetoothGattService s = g.getService(Constants.SERVICE_UUID);
            if (s == null) { main.post(() -> listener.onStatus("HoneyCheck service not found", false)); return; }
            BluetoothGattCharacteristic c = s.getCharacteristic(Constants.CHAR_UUID);
            if (c == null) { main.post(() -> listener.onStatus("Data characteristic not found", false)); return; }
            g.setCharacteristicNotification(c, true);
            BluetoothGattDescriptor d = c.getDescriptor(Constants.CCCD_UUID);
            d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
            g.writeDescriptor(d);
        }

        @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) {
            main.post(() -> listener.onStatus("Connected", true));
        }

        // Android 13+ wala default implementation meka call karanawa, ewage eka hari
        @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) {
            handleData(c.getValue());
        }
    };

    private void handleData(byte[] data) {
        if (data == null) return;
        buf.append(new String(data));
        int end;
        while ((end = buf.indexOf("}")) >= 0) {
            int start = buf.indexOf("{");
            if (start < 0 || start > end) { buf.delete(0, end + 1); continue; }
            String json = buf.substring(start, end + 1);
            buf.delete(0, end + 1);
            try {
                HoneyReading r = HoneyReading.fromJson(json);
                main.post(() -> listener.onReading(r));
            } catch (JSONException ignored) { }
        }
    }
}
