/*
#include "SerialUI.h"
UI ui(Serial2);
void setup() {
Serial2.begin(115200);
Serial.begin(115200);

// 创建控件
ui.button("btn1", 20, 20, 120, 50,
"连接 ESP32", "#2196F3");

ui.text("txt1", 20, 80, 200, 40,
"等待连接...", 18, "#000000");

ui.input("input1", 20, 130, 200, 50,
"请输入内容", "#000000");

ui.multiInput("input2", 20, 190, 250, 100,
"请输入多行内容", "#000000");

ui.progress("progress1", 20, 310, 250, 30,
50, "#4CAF50");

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

*/

#ifndef SERIAL_UI_H
#define SERIAL_UI_H

#include <Arduino.h>

class UI {
private:
    Stream* serial;

    // 点击事件结构体
    struct ClickEvent {
        String id;
        void (*callback)();
    };

    ClickEvent events[20];
    int eventCount = 0;

    // =========================
    // UTF-8 URL 编码
    // =========================
    String encode(const String& str) {
        const char hex[] = "0123456789ABCDEF";
        String result;

        for (unsigned int i = 0; i < str.length(); i++) {
            uint8_t c = (uint8_t)str[i];

            if ((c >= 'a' && c <= 'z') ||
                (c >= 'A' && c <= 'Z') ||
                (c >= '0' && c <= '9') ||
                c == '-' || c == '_' ||
                c == '.' || c == '~') {

                result += (char)c;

            } else {
                result += '%';
                result += hex[c >> 4];
                result += hex[c & 0x0F];
            }
        }

        return result;
    }

    // =========================
    // 发送统一格式指令
    // =========================
    void send(
        String cmd,
        String id = "*",
        String type = "*",
        String txt = "*",
        String x = "*",
        String y = "*",
        String w = "*",
        String h = "*",
        String p1 = "*",
        String p2 = "*"
    ) {
        serial->print(cmd);
        serial->print(",");
        serial->print(id);
        serial->print(",");
        serial->print(type);
        serial->print(",");
        serial->print(txt);
        serial->print(",");
        serial->print(x);
        serial->print(",");
        serial->print(y);
        serial->print(",");
        serial->print(w);
        serial->print(",");
        serial->print(h);
        serial->print(",");
        serial->print(p1);
        serial->print(",");
        serial->print(p2);
        serial->print("\n");
    }

public:

    // =========================
    // 初始化
    // =========================
    UI(Stream& port) {
        serial = &port;
    }

    // =========================
    // 创建控件
    // =========================

    // 按钮
    void button(
        String id,
        int x, int y,
        int w, int h,
        String txt,
        String color
    ) {
        send(
            "CREATE", id, "BUTTON", encode(txt),
            String(x), String(y),
            String(w), String(h),
            color
        );
    }

    // 文本
    void text(
        String id,
        int x, int y,
        int w, int h,
        String txt,
        int size,
        String color
    ) {
        send(
            "CREATE", id, "TEXT", encode(txt),
            String(x), String(y),
            String(w), String(h),
            color, String(size)
        );
    }

    // 单行输入框
    void input(
        String id,
        int x, int y,
        int w, int h,
        String hint,
        String color
    ) {
        send(
            "CREATE", id, "INPUT", encode(hint),
            String(x), String(y),
            String(w), String(h),
            color
        );
    }

    // 多行输入框
    void multiInput(
        String id,
        int x, int y,
        int w, int h,
        String hint,
        String color
    ) {
        send(
            "CREATE", id, "MULTI_INPUT", encode(hint),
            String(x), String(y),
            String(w), String(h),
            color
        );
    }

    // 进度条
    void progress(
        String id,
        int x, int y,
        int w, int h,
        int value,
        String color
    ) {
        send(
            "CREATE", id, "PROGRESS", "*",
            String(x), String(y),
            String(w), String(h),
            String(value), color
        );
    }

    // =========================
    // 绘制图形
    // =========================

    // 直线
    void line(
        String id,
        int x1, int y1,
        int x2, int y2,
        int width,
        String color
    ) {
        send(
            "CREATE", id, "LINE", "*",
            String(x1), String(y1),
            String(x2 - x1), String(y2 - y1),
            String(width), color
        );
    }

    // 圆形
    void circle(
        String id,
        int x, int y,
        int w, int h,
        int width,
        String color
    ) {
        send(
            "CREATE", id, "CIRCLE", "*",
            String(x), String(y),
            String(w), String(h),
            String(width), color
        );
    }

    // 矩形
    void rect(
        String id,
        int x, int y,
        int w, int h,
        int width,
        String color
    ) {
        send(
            "CREATE", id, "RECT", "*",
            String(x), String(y),
            String(w), String(h),
            String(width), color
        );
    }

    // =========================
    // 文本操作
    // =========================

    // 设置文本
    void setText(String id, String txt) {
        send(
            "SET_TEXT", id, "*", encode(txt)
        );
    }

    // 设置颜色
    void color(String id, String color) {
        send(
            "SET_COLOR", id, "*", "*",
            "*", "*", "*", "*",
            color
        );
    }

    // 设置字体大小
    void textSize(String id, int size) {
        send(
            "SET_SIZE", id, "*", "*",
            "*", "*", "*", "*",
            String(size)
        );
    }

    // =========================
    // 进度条操作
    // =========================

    // 设置进度
    void setProgress(String id, int value) {
        send(
            "SET_PROGRESS", id, "*", "*",
            "*", "*", "*", "*",
            String(value)
        );
    }

    // =========================
    // 显示与隐藏
    // =========================

    void visible(String id, bool show) {
        send(
            "VISIBLE", id, "*", "*",
            "*", "*", "*", "*",
            show ? "true" : "false"
        );
    }

    // =========================
    // 删除控件
    // =========================

    // 删除指定控件
    void remove(String id) {
        send("DELETE", id);
    }

    // 清空全部控件
    void clear() {
        send("CLEAR");
    }

    // =========================
    // 点击事件
    // =========================

    // 注册点击事件
    void onClick(String id, void (*callback)()) {
        if (eventCount >= 20) {
            return;
        }

        events[eventCount].id = id;
        events[eventCount].callback = callback;

        eventCount++;
    }

    // =========================
    // 串口事件更新
    // 在 loop() 中持续调用
    // =========================

    void update() {
        static String line;

        while (serial->available()) {
            char c = serial->read();

            if (c == '\n') {
                line.trim();

                if (line.startsWith("CLICK,")) {
                    String id = line.substring(6);

                    for (int i = 0; i < eventCount; i++) {
                        if (events[i].id == id) {
                            if (events[i].callback) {
                                events[i].callback();
                            }
                        }
                    }
                }

                line = "";
            }
            else if (c != '\r') {
                if (line.length() < 128) {
                    line += c;
                }
            }
        }
    }
};

#endif
