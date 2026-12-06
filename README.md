# oppo-watch-fatloss

给 OPPO Watch 4 Pro（378×496 方屏 / Android 11 / `armeabi-v7a`）写的离线减脂记录手表应用，使用 Wear Compose Material 3（1.6.2）和 SQLite 本地存储。

## 功能

- 首页显示当日剩余可摄入热量、已消耗、已摄入与步数，下滑查看基础代谢、步数与运动消耗明细
- 内置 6 套 Material You 深色配色（晴空蓝、鸢尾紫、睡莲青、落日桃、麦田金、晨雾粉），切换后本地保存
- 70 款常见食堂与小卖部食物热量库（早饭、主食、素菜、荤菜、盖饭面、饮品零食），支持正常 / 去油（-20% 热量、-30% 钠）/ 半份（-50%）快捷记餐
- 其他工具：手输大卡或千焦（自动除以 4.184 换算）、7 天周报与柱状图、早午晚餐搭配、零食热量折算 400m 操场圈数与快走时间、课间 3 分钟微运动计时、2,086 款 69 条码离线查询、1,662 种国标食材成分与高钠分级、体重记录与趋势平滑
- 纯离线运行，未申请 `INTERNET` 权限；仅在前台读取硬件计步传感器 `TYPE_STEP_COUNTER`，退出后释放

## 技术栈

- Kotlin 2.2.20 / AGP 8.7.3 / Jetpack Compose BOM 2025.11.00
- Wear Compose Material 3 (`1.6.2`) / Wear Compose Foundation (`1.6.2`)
- Android SQLite（用户库 `user_fit_v1.db` + 只读预置营养库 `assets/nutrition.db`）

## 编译与安装

需要 JDK 17 或 21 与 Android SDK（`compileSdk 36`，在 `local.properties` 配置 `sdk.dir`）：

```powershell
# 编译 Release APK
.\gradlew.bat assembleRelease --no-daemon

# 安装到手表并执行 ART AOT 编译
adb install -r app\build\outputs\apk\release\app-release.apk
adb shell cmd package compile -m speed -f com.watchdemo.sensor
```
