#include "SerialUI.h"
#include <Adafruit_TCS3448.h>

Adafruit_TCS3448 tcs3448;
UI ui(Serial);

// ---------- 通道定义 ----------
const int NUM_CH = 13;
const char* CH_NAMES[NUM_CH] = {
  "F1","F2","FZ","F3","F4","F5","FY",
  "FXL","F6","F7","F8","NIR","VIS"
};
const uint16_t CH_ENUM[NUM_CH] = {
  TCS3448_CHANNEL_F1, TCS3448_CHANNEL_F2, TCS3448_CHANNEL_FZ,
  TCS3448_CHANNEL_F3, TCS3448_CHANNEL_F4, TCS3448_CHANNEL_F5,
  TCS3448_CHANNEL_FY, TCS3448_CHANNEL_FXL, TCS3448_CHANNEL_F6,
  TCS3448_CHANNEL_F7, TCS3448_CHANNEL_F8, TCS3448_CHANNEL_NIR,
  TCS3448_CHANNEL_VIS_TL_0
};

// UI 控件 ID（固定字符串，避免动态 String 生命周期问题）
const char* LBL_IDS[NUM_CH] = {
  "lbl_F1","lbl_F2","lbl_FZ","lbl_F3","lbl_F4","lbl_F5","lbl_FY",
  "lbl_FXL","lbl_F6","lbl_F7","lbl_F8","lbl_NIR","lbl_VIS"
};
const char* PRG_IDS[NUM_CH] = {
  "prg_F1","prg_F2","prg_FZ","prg_F3","prg_F4","prg_F5","prg_FY",
  "prg_FXL","prg_F6","prg_F7","prg_F8","prg_NIR","prg_VIS"
};

// ---------- 状态 ----------
uint16_t readings[TCS3448_CHANNEL_COUNT];
uint16_t ch_max[NUM_CH] = {0};   // 每个通道历史最大值

// ---------- 布局参数（按 800x480 屏幕，可按实际屏宽高调整） ----------
const int COLS_X[2] = { 20, 420 };   // 两列起始 x
const int ROW_Y0   = 60;             // 第一行 y
const int ROW_H    = 46;             // 行间距
const int TEXT_H   = 20;             // 文本高度
const int PROG_W   = 340;            // 进度条宽度
const int PROG_H   = 16;             // 进度条高度

// ============================================================
void setup() {
  Serial.begin(115200);
  Wire.begin(8, 9, 100000);
  ui.clear();

  // I2C：GPIO8=SDA, GPIO9=SCL
  Wire.begin(8, 9, 100000);

  ui.text("status", 20, 15, 600, 30, "正在初始化 TCS3448...", 20, "#000000");
  ui.update();

  if (!tcs3448.begin()) {
    ui.setText("status", "找不到 TCS3448 传感器！");
    ui.update();
    while (true) { delay(100); ui.update(); }
  }

  if (!tcs3448.setGain(TCS3448_GAIN_64X) ||
      !tcs3448.setATIME(29) ||
      !tcs3448.setASTEP(599) ||
      !tcs3448.setSMUXMode(TCS3448_SMUX_18CH)) {
    ui.setText("status", "传感器配置失败！");
    ui.update();
    while (true) { delay(100); ui.update(); }
  }

  ui.setText("status", "TCS3448 运行中（进度条按通道最大值自动缩放）");

  // 创建 13 个通道的文本 + 进度条
  for (int i = 0; i < NUM_CH; i++) {
    int col = i / 7;   // 0 或 1
    int row = i % 7;
    int x = COLS_X[col];
    int y = ROW_Y0 + row * ROW_H;

    ui.text(LBL_IDS[i], x, y, PROG_W, TEXT_H, CH_NAMES[i], 16, "#000000");
    ui.progress(PRG_IDS[i], x, y + TEXT_H + 2, PROG_W, PROG_H, 0, "#4CAF50");
  }

  ui.update();
}

// ============================================================
void loop() {
  if (tcs3448.readAllChannels(readings)) {
    for (int i = 0; i < NUM_CH; i++) {
      uint16_t v = readings[CH_ENUM[i]];

      // 更新历史最大值
      if (v > ch_max[i]) ch_max[i] = v;

      // 进度条 = 当前值 / 历史最大值 * 100
      int pct = 0;
      if (ch_max[i] > 0) {
        pct = (int)((uint32_t)v * 100u / (uint32_t)ch_max[i]);
      }

      // 更新文本：名称 + 当前值
      char buf[48];
      snprintf(buf, sizeof(buf), "%s: %u", CH_NAMES[i], v);
      ui.setText(LBL_IDS[i], buf);

      // 更新进度条
      ui.setProgress(PRG_IDS[i], pct);
    }
  }

  ui.update();
  delay(500);   // 与原始读取节拍保持一致
}