/*
 * CommandHandler processor = new CommandHandler(ui);
 * processor.execute(
 *    "CREATE,btn1,BUTTON,连接ESP32,20,20,120,50,#2196F3,*"
 * );
 *
 *
 * 统一格式：
 * CMD,ID,TYPE,TEXT,X,Y,W,H,P1,P2
 *
 * 无效/空字段使用 *，指令以换行符结束。
 * TEXT 使用 UTF-8 URL 编码。
 *
 * 【操作指令 CMD】
 * CREATE       创建控件
 * UPDATE       更新控件
 * DELETE       删除控件
 * CLEAR        清空页面
 * VISIBLE      显示/隐藏控件
 * SET_TEXT     设置文本
 * SET_COLOR    设置文字颜色
 * SET_SIZE     设置字体大小
 * SET_PROGRESS 设置进度
 * GET_TEXT     获取文本
 * GET_PROGRESS 获取进度
 *
 * 【控件类型 TYPE】
 * BUTTON       按钮
 * TEXT         文本
 * INPUT        单行输入框
 * MULTI_INPUT  多行输入框
 * PROGRESS     进度条
 * LINE         直线
 * CIRCLE       圆形
 * RECT         矩形
 *
 * 【通用字段】
 * ID           控件唯一标识
 * TEXT         控件文本
 * X,Y          控件位置（px）
 * W,H          控件宽高（px）
 *
 * 【参数 P1 / P2】
 * BUTTON       P1=背景颜色
 * TEXT         P1=文字颜色，P2=字体大小
 * INPUT        P1=文字颜色
 * MULTI_INPUT  P1=文字颜色
 * PROGRESS     P1=进度(0~100)，P2=颜色
 * LINE         P1=线宽，P2=颜色
 * CIRCLE       P1=线宽，P2=颜色
 * RECT         P1=线宽，P2=颜色
 *
 * 【特殊操作参数】
 * VISIBLE      P1=true/false
 * SET_COLOR    P1=颜色
 * SET_SIZE     P1=字体大小
 * SET_PROGRESS P1=进度(0~100)
 *
 * 【示例】
 * CREATE,btn1,BUTTON,连接ESP32,20,20,120,50,#2196F3,*
 * CREATE,txt1,TEXT,等待连接,20,80,200,40,#000000,18
 * SET_TEXT,txt1,*,连接成功,*,*,*,*,*,*
 * SET_PROGRESS,progress1,*,*,*,*,*,*,80,*
 * DELETE,btn1,*,*,*,*,*,*,*,*
 * CLEAR,*,*,*,*,*,*,*,*,*
 */

package com.hhy.esp32;


import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class CommandHandler {

    private final UI ui;
    private final Handler handler;

    // 控件 ID 与类型的映射
    private final Map<String, String> controls = new HashMap<>();

    public CommandHandler(UI ui) {
        this.ui = ui;
        this.handler = new Handler(Looper.getMainLooper());
    }

    /**
     * 执行一条 UI 指令
     * <p>
     * 格式：
     * CMD,ID,TYPE,TEXT,X,Y,W,H,PARAM1,PARAM2
     */
    public void execute(String command) {

        try {
            String[] p = command.trim().split(",", -1);

            if (p.length != 10) {
                throw new IllegalArgumentException("指令字段数量错误");
            }

            String cmd = p[0].trim();
            String id = p[1].trim();
            String type = p[2].trim();

            String text = decode(p[3]);

            int x = toInt(p[4]);
            int y = toInt(p[5]);
            int w = toInt(p[6]);
            int h = toInt(p[7]);

            String p1 = p[8].trim();
            String p2 = p[9].trim();

            // 统一在 Android 主线程执行
            handler.post(() -> {
                try {
                    dispatch(cmd, id, type, text,
                            x, y, w, h, p1, p2);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void dispatch(
            String cmd,
            String id,
            String type,
            String text,
            int x, int y, int w, int h,
            String p1, String p2) {

        switch (cmd) {

            case "CREATE":
                create(id, type, text,
                        x, y, w, h, p1, p2);
                break;

            case "UPDATE":
                if (!controls.containsKey(id)) {
                    throw new IllegalArgumentException("控件不存在");
                }

                ui.remove(id);
                controls.remove(id);

                create(id, type, text,
                        x, y, w, h, p1, p2);
                break;

            case "DELETE":
                checkId(id);
                ui.remove(id);
                controls.remove(id);
                break;

            case "CLEAR":
                ui.clear();
                controls.clear();
                break;

            case "VISIBLE":
                checkId(id);

                View view = ui.getView(id);
                if (view == null) {
                    throw new IllegalArgumentException("View不存在");
                }

                ui.visible(id, Boolean.parseBoolean(p1));
                break;

            case "SET_TEXT":
                checkId(id);
                ui.setText(id, text);
                break;

            case "SET_COLOR":
                checkType(id, "TEXT");
                ui.color(id, p1);
                break;

            case "SET_SIZE":
                checkType(id, "TEXT");
                ui.textSize(id, Integer.parseInt(p1));
                break;

            case "SET_PROGRESS":
                checkType(id, "PROGRESS");
                ui.setProgress(id, Integer.parseInt(p1));
                break;

            case "GET_TEXT":
                checkId(id);
                // 如需获取结果，可以扩展回调接口
                String result = ui.getText(id);
                break;

            case "GET_PROGRESS":
                checkType(id, "PROGRESS");
                int progress = ui.getProgress(id);
                break;

            default:
                throw new IllegalArgumentException("未知命令：" + cmd);
        }
    }

    private void create(
            String id, String type, String text,
            int x, int y, int w, int h,
            String p1, String p2) {

        if (controls.containsKey(id)) {
            throw new IllegalArgumentException("控件ID已存在：" + id);
        }

        switch (type) {

            case "BUTTON":
                ui.button(id, x, y, w, h, text, p1);
                break;

            case "TEXT":
                ui.text(id, x, y, w, h,
                        text, Integer.parseInt(p2), p1);
                break;

            case "INPUT":
                ui.input(id, x, y, w, h, text, p1);
                break;

            case "MULTI_INPUT":
                ui.multiInput(id, x, y, w, h, text, p1);
                break;

            case "PROGRESS":
                ui.progress(id, x, y, w, h,
                        Integer.parseInt(p1), p2);
                break;

            case "LINE":
                ui.line(id, x, y, w, h,
                        Integer.parseInt(p1), p2);
                break;

            case "CIRCLE":
                ui.circle(id, x, y, w, h,
                        Integer.parseInt(p1), p2);
                break;

            case "RECT":
                ui.rect(id, x, y, w, h,
                        Integer.parseInt(p1), p2);
                break;

            default:
                throw new IllegalArgumentException("未知控件类型：" + type);
        }

        controls.put(id, type);
    }

    private void checkId(String id) {
        if (!controls.containsKey(id)) {
            throw new IllegalArgumentException("控件不存在：" + id);
        }
    }

    private void checkType(String id, String type) {
        checkId(id);

        if (!type.equals(controls.get(id))) {
            throw new IllegalArgumentException("控件类型不匹配");
        }
    }

    private int toInt(String value) {
        return value.equals("*") ? 0 : Integer.parseInt(value);
    }

    private String decode(String value) {
        if (value.equals("*")) return "";

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        }
        return value;
    }
}
