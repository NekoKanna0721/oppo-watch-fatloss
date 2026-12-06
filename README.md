# 轻脂手表 (`oppo-watch-fatloss`)

一款面向 **OPPO Watch 4 Pro**（`378×496` 曲面方屏 / Android 11 API 30 / `armeabi-v7a`）的 **100% 离线**学生减脂手表应用，基于官方 **Google Wear Compose Material 3 Expressive (`1.6.2`)** 与 **莫奈取色（Material You Monet）** 打造。

## 核心特性

- **首页双核心看板**：第一屏直接展示「今天还能吃多少大卡」与「到此刻已消耗多少大卡 / 已吃 / 步数」，下滑查看实时热量账单（自然基础代谢 + 步数消耗 + 运动消耗 + 当日热量缺口）。
- **谷歌莫奈取色（6 套实时换肤）**：内置 `晴空蓝`、`鸢尾紫`、`睡莲青`、`落日桃`、`麦田金`、`晨雾粉` 6 套 Material You 深色低饱和莫奈色盘，支持动态平滑切换并持久化保存。
- **70 款学校食堂 & 小卖部热量大全**：覆盖 `早饭`、`主食`、`素菜`、`荤菜`、`盖饭面`、`饮品零食` 6 大窗口，支持 `正常 / 去油(-20%热量 -30%钠) / 半份(-50%)` 一键记餐。
- **校园减脂实用工具**：
  - `手输大卡 / 千焦快记`（支持 `kJ` 自动除以 `4.184` 转大卡）
  - `7 天减脂周报`（7 天柱状图 + 理论减脂斤数换算）
  - `帮我配一顿饭`（早/午/晚食堂套餐一键记餐）
  - `零食要跑几圈？`（热量折算 400m 操场圈数与快走分钟数）
  - `课间 3 分钟微运动`（震动节拍计时）
  - `小卖部 69 码查零食`（离线内置 2,086 款 69 条码商品）
  - `国标食物红绿灯`（离线内置《中国食物成分表》1,662 种食材与 GB 28050 高钠分级）
  - `体重记录 & 勋章`（支持周末断续称重的 Gap-Aware EWMA 趋势平滑）
- **零后台耗电 & 100% 离线**：无 `INTERNET` 权限，仅在前台读取硬件计步器 `TYPE_STEP_COUNTER`，退出应用即释放全部传感器连接。

## 技术栈

- **Kotlin** `2.2.20` + **AGP** `8.7.3` + **Jetpack Compose BOM** `2025.11.00`
- **Wear Compose Material 3 Expressive**：`androidx.wear.compose:compose-material3:1.6.2`、`compose-foundation:1.6.2`
- **本地存储**：Android SQLite（用户记录库 `user_fit_v1.db` + 只读预置营养库 `assets/nutrition.db`）

## 编译与安装

需要 JDK 17/21 与 Android SDK（`compileSdk 36`，在 `local.properties` 配置 `sdk.dir`）：

```powershell
# 编译 Release APK
.\gradlew.bat assembleRelease --no-daemon

# 安装到手表并执行 ART 本地化 AOT 加速编译
adb install -r app\build\outputs\apk\release\app-release.apk
adb shell cmd package compile -m speed -f com.watchdemo.sensor
```
