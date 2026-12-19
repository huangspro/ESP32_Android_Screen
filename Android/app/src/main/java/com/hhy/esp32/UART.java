/*
uart = new UART(this);

uart.setOnReceiveListener(data -> {
    runOnUiThread(() -> {
        //do sth
    });
});
uart.setOnStatusListener(new UART.OnStatusListener() {
    @Override
    public void onConnected() {
        ui.setText("txt1", "connected");
    }
    @Override
    public void onDisconnected() {
        ui.setText("txt1", "disconnected");
    }
    @Override
    public void onError(String error) {
        ui.setText("txt1", "error");
    }
});

uart.connect();
uart.send("Hello ESP32\n");
*/
package com.hhy.esp32;

import android.app.PendingIntent;
import android.content.*;
import android.hardware.usb.*;
import android.os.Build;

import androidx.core.content.ContextCompat;

import com.hoho.android.usbserial.driver.*;
import com.hoho.android.usbserial.util.SerialInputOutputManager;

import java.nio.charset.StandardCharsets;
import java.util.List;

public class UART {

    private static final String ACTION_USB_PERMISSION =
            "com.hhy.esp32.USB_PERMISSION";

    private final Context context;
    private final UsbManager usbManager;

    private UsbSerialPort port;
    private UsbDeviceConnection connection;
    private SerialInputOutputManager ioManager;

    private boolean receiverRegistered = false;
    private boolean connecting = false;

    private OnReceiveListener receiveListener;
    private OnStatusListener statusListener;
    private static final long RECONNECT_INTERVAL = 2000;

    private final android.os.Handler handler =
            new android.os.Handler(android.os.Looper.getMainLooper());

    private boolean autoReconnect = true;
    private boolean released = false;
    private boolean reconnectScheduled = false;

    public interface OnReceiveListener {
        void onReceive(String data);
    }

    public interface OnStatusListener {
        void onConnected();

        void onDisconnected();

        void onError(String error);
    }

    public UART(Context context) {
        this.context = context.getApplicationContext();
        usbManager = (UsbManager)
                this.context.getSystemService(Context.USB_SERVICE);

        registerReceiver();
    }

    // =========================
    // 注册USB权限广播
    // =========================

    private final BroadcastReceiver usbReceiver =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {

                    if (!ACTION_USB_PERMISSION.equals(intent.getAction())) {
                        return;
                    }

                    connecting = false;

                    UsbDevice device;

                    if (Build.VERSION.SDK_INT >= 33) {
                        device = intent.getParcelableExtra(
                                UsbManager.EXTRA_DEVICE,
                                UsbDevice.class);
                    } else {
                        device = intent.getParcelableExtra(
                                UsbManager.EXTRA_DEVICE);
                    }

                    boolean granted = intent.getBooleanExtra(
                            UsbManager.EXTRA_PERMISSION_GRANTED, false);

                    if (granted && device != null) {
                        openDevice(device);
                    } else {
                        error("USB权限申请失败");
                    }
                }
            };

    private void registerReceiver() {
        if (receiverRegistered) return;

        IntentFilter filter =
                new IntentFilter(ACTION_USB_PERMISSION);

        ContextCompat.registerReceiver(
                context,
                usbReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
        );

        receiverRegistered = true;
    }
// =========================
// 自动重连
// =========================

    private final Runnable reconnectRunnable = new Runnable() {
        @Override
        public void run() {

            reconnectScheduled = false;

            if (released || !autoReconnect) {
                return;
            }

            if (isConnected() || connecting) {
                return;
            }

            connect();
        }
    };

    private void scheduleReconnect() {

        if (released || !autoReconnect) {
            return;
        }

        if (isConnected() || connecting) {
            return;
        }

        if (reconnectScheduled) {
            return;
        }

        reconnectScheduled = true;

        handler.postDelayed(
                reconnectRunnable,
                RECONNECT_INTERVAL
        );
    }

    private void stopReconnect() {

        handler.removeCallbacks(reconnectRunnable);
        reconnectScheduled = false;
    }
    // =========================
    // 一键扫描、申请权限、连接
    // =========================

    public void connect() {

        if (isConnected() || connecting) return;

        List<UsbSerialDriver> drivers =
                UsbSerialProber.getDefaultProber()
                        .findAllDrivers(usbManager);

        if (drivers.isEmpty()) {
            error("没有找到USB串口设备");
            return;
        }

        UsbSerialDriver driver = drivers.get(0);
        UsbDevice device = driver.getDevice();

        if (usbManager.hasPermission(device)) {
            openDevice(device);
            return;
        }

        connecting = true;

        Intent intent = new Intent(ACTION_USB_PERMISSION);
        intent.setPackage(context.getPackageName());

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;

        if (Build.VERSION.SDK_INT >= 31) {
            flags |= PendingIntent.FLAG_MUTABLE;
        }

        PendingIntent pendingIntent =
                PendingIntent.getBroadcast(
                        context,
                        0,
                        intent,
                        flags
                );

        usbManager.requestPermission(device, pendingIntent);
    }

    // =========================
    // 打开串口
    // =========================

    private void openDevice(UsbDevice device) {

        try {
            UsbSerialDriver driver = null;

            for (UsbSerialDriver d :
                    UsbSerialProber.getDefaultProber()
                            .findAllDrivers(usbManager)) {

                if (d.getDevice().getDeviceId()
                        == device.getDeviceId()) {
                    driver = d;
                    break;
                }
            }

            if (driver == null) {
                error("找不到串口驱动");
                return;
            }

            connection = usbManager.openDevice(device);

            if (connection == null) {
                error("USB设备打开失败");
                return;
            }

            List<UsbSerialPort> ports = driver.getPorts();

            if (ports.isEmpty()) {
                error("没有可用串口");
                closeInternal();
                return;
            }

            port = ports.get(0);
            port.open(connection);

            port.setParameters(
                    115200,
                    UsbSerialPort.DATABITS_8,
                    UsbSerialPort.STOPBITS_1,
                    UsbSerialPort.PARITY_NONE
            );

            ioManager = new SerialInputOutputManager(
                    port,
                    new SerialInputOutputManager.Listener() {

                        @Override
                        public void onNewData(byte[] data) {
                            String str = new String(
                                    data,
                                    StandardCharsets.UTF_8
                            );

                            if (receiveListener != null) {
                                receiveListener.onReceive(str);
                            }
                        }

                        @Override
                        public void onRunError(Exception e) {

                            connecting = false;

                            error("串口异常：" + e.getMessage());
                        }
                    });

            ioManager.start();

            // 连接成功，停止自动重连
            stopReconnect();

            connecting = false;

            if (statusListener != null) {
                statusListener.onConnected();
            }

        } catch (Exception e) {
            closeInternal();
            error("连接失败：" + e.getMessage());
        }
    }

    // =========================
    // 一键发送字符串
    // =========================

    public void send(String data) {
        if (!isConnected()) {
            error("串口未连接");
            return;
        }

        try {
            port.write(
                    data.getBytes(StandardCharsets.UTF_8),
                    2000
            );
        } catch (Exception e) {
            error("发送失败：" + e.getMessage());
        }
    }

    // =========================
    // 一键发送HEX
    // =========================

    public void sendHex(String hex) {

        if (!isConnected()) {
            error("串口未连接");
            return;
        }

        try {
            String clean = hex.replaceAll("\\s+", "");

            if (clean.isEmpty() || clean.length() % 2 != 0) {
                error("HEX格式错误");
                return;
            }

            byte[] data = new byte[clean.length() / 2];

            for (int i = 0; i < data.length; i++) {
                data[i] = (byte) Integer.parseInt(
                        clean.substring(i * 2, i * 2 + 2),
                        16
                );
            }

            port.write(data, 2000);

        } catch (Exception e) {
            error("HEX发送失败：" + e.getMessage());
        }
    }

    // =========================
    // 设置接收回调
    // =========================

    public void setOnReceiveListener(OnReceiveListener listener) {
        receiveListener = listener;
    }

    // =========================
    // 设置状态回调
    // =========================

    public void setOnStatusListener(OnStatusListener listener) {
        statusListener = listener;
    }

    // =========================
    // 判断是否连接
    // =========================

    public boolean isConnected() {
        return port != null && connection != null;
    }

    // =========================
    // 关闭串口
    // =========================

    private void closeInternal() {

        if (ioManager != null) {
            ioManager.setListener(null);
            ioManager.stop();
            ioManager = null;
        }

        if (port != null) {
            try {
                port.close();
            } catch (Exception ignored) {
            }
            port = null;
        }

        if (connection != null) {
            connection.close();
            connection = null;
        }
    }

    public void close() {

        connecting = false;

        boolean wasConnected = isConnected();

        closeInternal();

        if (wasConnected && statusListener != null) {
            statusListener.onDisconnected();
        }

        // 断开后自动重连
        scheduleReconnect();
    }

    // =========================
    // 注销广播
    // =========================

    public void release() {

        // 永久停止自动重连
        released = true;
        autoReconnect = false;

        connecting = false;

        stopReconnect();

        closeInternal();

        if (receiverRegistered) {
            try {
                context.unregisterReceiver(usbReceiver);
            } catch (Exception ignored) {
            }

            receiverRegistered = false;
        }
    }

    private void error(String msg) {

        if (statusListener != null) {
            statusListener.onError(msg);
        }

        // 出错后释放旧连接
        closeInternal();

        // 自动重连
        scheduleReconnect();
    }
}
