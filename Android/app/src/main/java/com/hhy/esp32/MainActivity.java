package com.hhy.esp32;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;

public class MainActivity extends Activity {

    private UI ui;
    private UART uart;
    private CommandHandler processor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setBackgroundColor(Color.WHITE);

        ui = new UI(this);
        processor = new CommandHandler(ui);
        uart = new UART(this);
        ui.setUart(uart);

        uart.setOnReceiveListener(data -> {
            processor.feed(data);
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