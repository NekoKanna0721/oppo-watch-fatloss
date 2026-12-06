# 轻脂手表 (`oppo-watch-fatloss`)

一款面向 **OPPO Watch 4 Pro**（`378×496` 曲面方屏 / Android 11 API 30 / `armeabi-v7a`）的 **100% 离线**学生减脂手表应用，基于官方 **Google Wear Compose Material 3 Expressive (`1.6.2`)** 与 **莫奈取色（Material You Monet）** 打造，融合 `OpenNutriTracker`、`MacroTracker`、`WeightTrack`、`Calog`、`FoodYou` 等开源项目最佳实践。

## 核心特性（v8.0.0）

- **首页双核心看板 & 场景化一步引导**：
  - 第一屏直出「今天还能吃多少大卡」与「已吃 / 到此刻已消耗 / 步数」，下方按钮随时间自动切换为「记早饭 / 记午饭 / 记晚饭 / 记加餐」+「+1杯水」。
  - 下滑即见 **「现在一步怎么做」** 实时指引卡与 **「今日四餐账本」**（早饭 25% / 午饭 35% / 晚饭 30% / 加餐 10%，点哪餐直接记哪餐）。
  - 所有工具按「吃什么 & 查热量」「动起来 & 看变化」「使用教程 & 设置」三大分组整理，附带 4 步全天使用图解。
- **谷歌莫奈取色（6 套实时换肤）**：内置 `晴空蓝`、`鸢尾紫`、`睡莲青`、`落日桃`、`麦田金`、`晨雾粉` 6 套 Material You 深色低饱和莫奈色盘，动态平滑过渡并持久化保存。
- **70 款学校食堂热量大全 + 常吃收藏 + 一键复制昨天**：
  - 覆盖 `早饭`、`主食`、`素菜`、`荤菜`、`盖饭面`、`饮品零食` 6 大窗口，支持 `正常 / 去油(-20%热量 -30%钠) / 半份(-50%)` 并按四餐归档。
  - **我常吃 & 复制昨天**：记餐后 1 键收藏高频菜品，下次 1 秒记完；支持「一键复制昨天饮食」。
- **体脂率 & 腰围分析 + 目标达标日期预测**：
  - 内置 **美国海军软尺体脂法（U.S. Navy Method）**、**腰高比（WHtR）内脏脂肪评估**、腰围变化记录，以及基于当前缺口的**预计达成目标日期**。
- **更多校园减脂工具**：
  - `帮我配一顿饭`（自动按剩余热量标注「✓ 刚好够吃」）
  - `手输大卡 / 千焦快记`（支持 `kJ` 自动除以 `4.184` 转大卡）
  - `7 天减脂周报`（7 天柱状图 + 理论减脂斤数 + 连续打卡天数 Streak）
  - `零食要跑几圈？`（热量折算 400m 操场圈数与快走分钟数）
  - `课间 3 分钟微运动`（震动节拍计时）
  - `小卖部 69 码查零食`（离线内置 2,086 款 69 条码商品）
  - `国标食物红绿灯`（离线内置《中国食物成分表》1,662 种食材与 GB 28050 高钠分级）
  - `体重曲线 & 勋章`（支持周末断续称重的 Gap-Aware EWMA 去水肿平滑曲线）
- **零后台耗电 & 100% 离线**：无 `INTERNET` 权限，仅在前台读取硬件计步器 `TYPE_STEP_COUNTER`，退出应用即释放全部传感器连接。

## 技术栈

- **Kotlin** `2.2.20` + **AGP** `8.7.3` + **Jetpack Compose BOM** `2025.11.00`
- **Wear Compose Material 3 Expressive**：`androidx.wear.compose:compose-material3:1.6.2`、`compose-foundation:1.6.2`
- **本地存储**：Android SQLite v4（用户库 `user_fit_v1.db` 支持四餐/常吃/围度无损迁移 + 只读预置营养库 `assets/nutrition.db`）

## 编译与安装

需要 JDK 17/21 与 Android SDK（`compileSdk 36`，在 `local.properties` 配置 `sdk.dir`）：

```powershell
# 编译 Release APK
.\gradlew.bat assembleRelease --no-daemon

# 安装到手表并执行 ART 本地化 AOT 加速编译
adb install -r app\build\outputs\apk\release\app-release.apk
adb shell cmd package compile -m speed -f com.watchdemo.sensor
```
