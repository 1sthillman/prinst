package com.mxw01.printpro.printer;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.util.Set;

// Kotlin sınıfını import et
import com.mxw01.printpro.printer.PrinterForegroundService;

@CapacitorPlugin(name = "PrinterService")
public class PrinterServicePlugin extends Plugin {

    private static final String TAG = "PrinterServicePlugin";
    private BroadcastReceiver statusReceiver;

    @Override
    public void load() {
        super.load();
        registerStatusReceiver();
    }

    @PluginMethod
    public void startService(PluginCall call) {
        String bluetoothAddress = call.getString("bluetoothAddress");
        String watchDirectory = call.getString("watchDirectory", "/storage/emulated/0/PrintQueue");

        if (bluetoothAddress == null || bluetoothAddress.isEmpty()) {
            call.reject("Bluetooth adresi gerekli");
            return;
        }

        Log.d(TAG, "startService çağrıldı: " + bluetoothAddress);

        Context context = getContext();
        Intent intent = new Intent(context, PrinterForegroundService.class);
        intent.setAction(PrinterForegroundService.ACTION_START);
        intent.putExtra(PrinterForegroundService.EXTRA_BT_ADDRESS, bluetoothAddress);
        intent.putExtra(PrinterForegroundService.EXTRA_WATCH_DIR, watchDirectory);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }

        call.resolve();
    }

    @PluginMethod
    public void stopService(PluginCall call) {
        Log.d(TAG, "stopService çağrıldı");
        Context context = getContext();
        Intent intent = new Intent(context, PrinterForegroundService.class);
        intent.setAction(PrinterForegroundService.ACTION_STOP);
        context.startService(intent);
        call.resolve();
    }

    @PluginMethod
    public void getPairedDevices(PluginCall call) {
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) {
                call.reject("Bu cihaz Bluetooth desteklemiyor");
                return;
            }
            if (!adapter.isEnabled()) {
                call.reject("Bluetooth kapalı");
                return;
            }

            JSArray devicesArray = new JSArray();
            Set<BluetoothDevice> pairedDevices = adapter.getBondedDevices();

            for (BluetoothDevice device : pairedDevices) {
                JSObject map = new JSObject();
                map.put("name", device.getName() != null ? device.getName() : "Bilinmeyen");
                map.put("address", device.getAddress());
                map.put("type", device.getType());
                devicesArray.put(map);
            }

            JSObject result = new JSObject();
            result.put("devices", devicesArray);
            call.resolve(result);

        } catch (SecurityException e) {
            call.reject("Bluetooth izni reddedildi: " + e.getMessage());
        } catch (Exception e) {
            call.reject("Hata: " + e.getMessage());
        }
    }

    @PluginMethod
    public void requestBatteryOptimizationExemption(PluginCall call) {
        PowerManager pm = (PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
        String packageName = getContext().getPackageName();

        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + packageName));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
        }
        call.resolve();
    }

    @PluginMethod
    public void isBatteryOptimizationIgnored(PluginCall call) {
        PowerManager pm = (PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
        boolean isIgnored = pm.isIgnoringBatteryOptimizations(getContext().getPackageName());
        JSObject result = new JSObject();
        result.put("ignored", isIgnored);
        call.resolve(result);
    }

    private void registerStatusReceiver() {
        statusReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String status = intent.getStringExtra(PrinterForegroundService.EXTRA_STATUS_MSG);
                if (status != null) {
                    Log.d(TAG, "Servis durumu: " + status);
                    JSObject data = new JSObject();
                    data.put("status", status);
                    notifyListeners("printerStatusChanged", data);
                }
            }
        };

        IntentFilter filter = new IntentFilter(PrinterForegroundService.BROADCAST_STATUS);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getContext().registerReceiver(statusReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            getContext().registerReceiver(statusReceiver, filter);
        }
    }

    @Override
    protected void handleOnDestroy() {
        try {
            if (statusReceiver != null) {
                getContext().unregisterReceiver(statusReceiver);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error unregistering receiver", e);
        }
        super.handleOnDestroy();
    }
}
