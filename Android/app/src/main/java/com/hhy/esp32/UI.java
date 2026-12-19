/*
 * 1. 初始化 UI
 *    UI ui = new UI(this);
 * 2. 创建控件
 *    ui.button("btn1", 20, 20, 120, 50,
 *              "连接 ESP32", "#2196F3");
 *    ui.text("txt1", 20, 80, 200, 40,
 *            "等待连接...", 18, "#000000");
 *    ui.input("input1", 20, 130, 200, 50,
 *             "请输入内容", "#000000");
 *    ui.multiInput("input2", 20, 190, 250, 100,
 *                  "请输入多行内容", "#000000");
 *    ui.progress("progress1", 20, 310, 250, 30,
 *                50, "#4CAF50");
 * 3. 绘制图形
 *    ui.line("line1", 20, 360, 200, 360, 3, "#FF0000");
 *    ui.circle("circle1", 20, 380, 80, 80, 3, "#2196F3");
 *    ui.rect("rect1", 120, 380, 120, 80, 3, "#4CAF50");
 *
 * 4. 获取和修改文本
 *    String value = ui.getText("input1");
 *    ui.setText("txt1", "连接成功！");
 *    ui.color("txt1", "#FF0000");
 *    ui.textSize("txt1", 24);
 *
 * 5. 控制进度条
 *    // 设置进度为 80%
 *    ui.setProgress("progress1", 80);
 *    // 获取当前进度
 *    int progress = ui.getProgress("progress1");
 * 6. 控件显示和隐藏
 *    ui.visible("txt1", false);
 *    ui.visible("txt1", true);
 * 7. 获取原始 View
 *    View view = ui.getView("btn1");
 * 8. 删除控件
 *    ui.remove("btn1");
 * 9. 清空页面
 *    ui.clear();
 */


package com.hhy.esp32;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.graphics.drawable.GradientDrawable;

import androidx.annotation.NonNull;

import java.util.HashMap;
import java.util.Map;

public class UI {

    private final Activity activity;
    private final FrameLayout root;

    private final Map<String, View> views = new HashMap<>();
    private UART uart;

    public void setUart(UART uart) {
        this.uart = uart;
    }
    public UI(Activity activity) {
        if (activity == null) {
            throw new IllegalArgumentException("activity == null");
        }

        this.activity = activity;

        ViewGroup content = activity.findViewById(
                android.R.id.content
        );

        View old = content.findViewWithTag("EasyUI");

        if (old instanceof FrameLayout) {
            root = (FrameLayout) old;
        } else {
            root = new FrameLayout(activity);
            root.setTag("EasyUI");

            content.addView(
                    root,
                    new ViewGroup.LayoutParams(-1, -1)
            );
        }
    }

    // =========================
    // 基础方法
    // =========================

    private int dp(float value) {
        return Math.round(
                value * activity.getResources()
                        .getDisplayMetrics().density
        );
    }

    // #ffffff 转换成颜色
    private int parseColor(String color) {
        try {
            return Color.parseColor(color);
        } catch (Exception e) {
            return Color.TRANSPARENT;
        }
    }

    // 设置背景颜色
    private void setBg(View view, String color) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(parseColor(color));
        view.setBackground(bg);
    }

    // 添加控件
    private void add(
            String id,
            View view,
            float x,
            float y,
            float w,
            float h
    ) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("id is empty");
        }

        // 相同 ID 自动替换
        remove(id);

        FrameLayout.LayoutParams lp =
                new FrameLayout.LayoutParams(
                        dp(w),
                        dp(h)
                );

        lp.leftMargin = dp(x);
        lp.topMargin = dp(y);
        lp.gravity = Gravity.TOP | Gravity.LEFT;

        root.addView(view, lp);

        views.put(id, view);
        view.setTag(id);
    }

    // =========================
    // ESP32 数据发送
    // =========================

    public void send(String data) {
        if (uart != null) {
            uart.send(data);
        }
    }
    // =========================
    // 绘制直线
    // =========================

    public void line(
            String id,
            float x1,
            float y1,
            float x2,
            float y2,
            float width,
            String color
    ) {
        float left = Math.min(x1, x2);
        float top = Math.min(y1, y2);

        float w = Math.max(1, Math.abs(x2 - x1));
        float h = Math.max(1, Math.abs(y2 - y1));

        View v = new View(activity) {
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(@NonNull Canvas canvas) {
                super.onDraw(canvas);

                paint.setColor(parseColor(color));
                paint.setStrokeWidth(dp(width));
                paint.setStyle(Paint.Style.STROKE);

                canvas.drawLine(
                        dp(x1 - left),
                        dp(y1 - top),
                        dp(x2 - left),
                        dp(y2 - top),
                        paint
                );
            }
        };

        add(id, v, left, top, w, h);
    }

    // =========================
    // 绘制圆圈
    // =========================

    public void circle(
            String id,
            float x,
            float y,
            float w,
            float h,
            float strokeWidth,
            String color
    ) {
        View v = new View(activity) {
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(@NonNull Canvas canvas) {
                super.onDraw(canvas);

                paint.setColor(parseColor(color));
                paint.setStrokeWidth(dp(strokeWidth));
                paint.setStyle(Paint.Style.STROKE);

                float p = dp(strokeWidth) / 2f;

                canvas.drawOval(
                        p, p,
                        getWidth() - p,
                        getHeight() - p,
                        paint
                );
            }
        };

        add(id, v, x, y, w, h);
    }

    // =========================
    // 绘制长方形
    // =========================

    public void rect(
            String id,
            float x,
            float y,
            float w,
            float h,
            float strokeWidth,
            String color
    ) {
        View v = new View(activity) {
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(@NonNull Canvas canvas) {
                super.onDraw(canvas);

                paint.setColor(parseColor(color));
                paint.setStrokeWidth(dp(strokeWidth));
                paint.setStyle(Paint.Style.STROKE);

                float p = dp(strokeWidth) / 2f;

                canvas.drawRect(
                        p, p,
                        getWidth() - p,
                        getHeight() - p,
                        paint
                );
            }
        };

        add(id, v, x, y, w, h);
    }
    // =========================
    // 按钮
    // =========================

    public void button(
            String id,
            float x,
            float y,
            float w,
            float h,
            String text,
            String color
    ) {
        Button v = new Button(activity);

        v.setText(text);
        setBg(v, color);

        add(id, v, x, y, w, h);

        v.setOnClickListener(view -> send("CLICK," + id + "\n"));
    }

    // =========================
    // 文本
    // =========================

    public void text(
            String id,
            float x,
            float y,
            float w,
            float h,
            String text,
            float size,
            String color
    ) {
        TextView v = new TextView(activity);

        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(parseColor(color));
        v.setGravity(Gravity.CENTER_VERTICAL);

        add(id, v, x, y, w, h);
    }

    // =========================
    // 单行输入框
    // =========================

    public void input(
            String id,
            float x,
            float y,
            float w,
            float h,
            String hint,
            String color
    ) {
        EditText v = new EditText(activity);

        v.setSingleLine(true);
        v.setHint(hint);
        v.setTextColor(parseColor(color));

        add(id, v, x, y, w, h);
    }

    // =========================
    // 多行输入框
    // =========================

    public void multiInput(
            String id,
            float x,
            float y,
            float w,
            float h,
            String hint,
            String color
    ) {
        EditText v = new EditText(activity);

        v.setSingleLine(false);
        v.setGravity(Gravity.TOP | Gravity.START);
        v.setHint(hint);
        v.setTextColor(parseColor(color));

        add(id, v, x, y, w, h);
    }

    // =========================
    // 获取文本
    // =========================

    public String getText(String id) {
        View v = views.get(id);

        if (v instanceof TextView) {
            return ((TextView) v)
                    .getText().toString();
        }

        return null;
    }

    // =========================
    // 设置文本
    // =========================

    public void setText(String id, String text) {
        View v = views.get(id);

        if (v instanceof TextView) {
            ((TextView) v).setText(text);
        }
    }

    // =========================
    // 进度条
    // =========================

    public void progress(
            String id,
            float x,
            float y,
            float w,
            float h,
            int value,
            String color
    ) {
        ProgressBar v = new ProgressBar(
                activity,
                null,
                android.R.attr.progressBarStyleHorizontal
        );

        v.setMax(100);
        v.setProgress(
                Math.max(0, Math.min(100, value))
        );

        if (android.os.Build.VERSION.SDK_INT >= 21) {
            v.setProgressTintList(
                    android.content.res.ColorStateList.valueOf(
                            parseColor(color)
                    )
            );
        }

        add(id, v, x, y, w, h);
    }

    // 设置进度
    public void setProgress(String id, int value) {
        View v = views.get(id);

        if (v instanceof ProgressBar) {
            ((ProgressBar) v).setProgress(
                    Math.max(0, Math.min(100, value))
            );
        }
    }

    // 获取进度
    public int getProgress(String id) {
        View v = views.get(id);

        if (v instanceof ProgressBar) {
            return ((ProgressBar) v).getProgress();
        }

        return -1;
    }

    // =========================
    // 修改颜色
    // =========================

    public void color(String id, String color) {
        View v = views.get(id);

        if (v == null) return;

        int c = parseColor(color);

        if (v instanceof TextView) {
            ((TextView) v).setTextColor(c);
        } else if (v instanceof ProgressBar) {
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                ((ProgressBar) v).setProgressTintList(
                        android.content.res.ColorStateList.valueOf(c)
                );
            }
        } else {
            setBg(v, color);
        }
    }

    // =========================
    // 修改文字大小
    // =========================

    public void textSize(String id, float size) {
        View v = views.get(id);

        if (v instanceof TextView) {
            ((TextView) v).setTextSize(size);
        }
    }

    // =========================
    // 显示 / 隐藏
    // =========================

    public void visible(String id, boolean show) {
        View v = views.get(id);

        if (v != null) {
            v.setVisibility(
                    show ? View.VISIBLE : View.GONE
            );
        }
    }

    // =========================
    // 删除控件
    // =========================

    public void remove(String id) {
        View v = views.remove(id);

        if (v != null) {
            root.removeView(v);
        }
    }

    // =========================
    // 清空页面
    // =========================

    public void clear() {
        root.removeAllViews();
        views.clear();
    }

    // =========================
    // 获取原始 View
    // =========================

    public View getView(String id) {
        return views.get(id);
    }

}
