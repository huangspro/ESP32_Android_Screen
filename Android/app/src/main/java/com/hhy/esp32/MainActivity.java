package com.hhy.esp32;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;


public class MainActivity extends Activity {

    private UI ui;
    private UART uart;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setBackgroundColor(Color.WHITE);
        ui = new UI(this);
        CommandHandler processor = new CommandHandler(ui);

        ui.text("txt1", 20, 80, 200, 40, "等待连接...", 18, "#000000");

        uart = new UART(this);
        uart.setOnReceiveListener(data -> {
            runOnUiThread(() -> {
                processor.execute(data);
                ui.setText("txt1", data);
            });
        });
        uart.setOnStatusListener(new UART.OnStatusListener() {
            @Override
            public void onConnected() {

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
    }



    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (uart != null) {
            uart.release();
        }
    }
}
