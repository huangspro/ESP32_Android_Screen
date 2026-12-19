#include "SerialUI.h"

UI ui(Serial);

void setup() {
    Serial.begin(115200);

    // 创建控件
    ui.button("btn1", 20, 20, 120, 50, "连接 ESP32", "#2196F3");

    ui.text("txt1", 20, 80, 200, 40, "等待连接...", 18, "#000000");

    ui.input("input1", 20, 130, 200, 50, "请输入内容", "#000000");

    ui.multiInput("input2", 20, 190, 250, 100, "请输入多行内容", "#000000");

    ui.progress("progress1", 20, 310, 250, 30, 50, "#4CAF50");

    // 绘制图形
    ui.line("line1", 20, 360, 200, 360, 3, "#FF0000");
    ui.circle("circle1", 20, 380, 80, 80, 3, "#2196F3");
    ui.rect("rect1", 120, 380, 120, 80, 3, "#4CAF50");

    // 点击事件
    ui.onClick("btn1", []() {
        Serial.println("按钮1被点击");

        ui.setText("txt1", "连接成功！");
        ui.setProgress("progress1", 100);
    });
}

void loop() {
    ui.update();
}