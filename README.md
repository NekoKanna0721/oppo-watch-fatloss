# 轻脂手表 (`oppo-watch-fatloss`)

适用于 OPPO Watch 4 Pro（378×496 屏，Android 11 / API 30，`armeabi-v7a`）及同类 Android 手表的离线热量与体重记录工具。

应用不申请网络权限，所有饮食、体重、心率和运动记录均保存在本地 SQLite 数据库中，无需配套手机 App 或云端账号。界面使用 Jetpack Compose 与 Wear Compose Material 3（`1.6.2`）。

## 真机截图

| 今日 | 记餐 | 心率 | 进度 | 设置 |
| :---: | :---: | :---: | :---: | :---: |
| ![今日](docs/screenshots/deck0-today.png) | ![记餐](docs/screenshots/deck1-log.png) | ![心率](docs/screenshots/deck2-hr.png) | ![进度](docs/screenshots/deck3-progress.png) | ![设置](docs/screenshots/deck4-settings.png) |

## 主要功能

应用主界面分为 5 个横向滑动页面（基于 Wear Compose `HorizontalPager` 与 `PagerDefaults.snapFlingBehavior`，针对方屏使用无圆形裁切的缩放过渡），二级页面支持从左侧边缘右滑返回，实体表冠用于列表上下滚动。

- 今日：双同心环显示当日摄入预算与实时代谢消耗进度，下方展示已吃、已消耗、步数、快捷记餐与喝水按钮，以及四餐进度条、三大营养素比例条和当日明细入口。
- 记餐：按早、午、晚、加餐切换餐次。支持最近吃过快捷录入、常吃收藏、复制昨日餐单、3 秒食堂拼盘估算、外食与食堂推荐套餐、手输大卡/千焦。内嵌 260+ 常见中式餐品（居家早饭、学校食堂、肯德基/麦当劳/塔斯汀、奶茶咖啡、火锅烤肉、便利店等），支持正常、去油、半份、1.5 份调整以及“仅看今日剩余预算内”筛选；另附 2,086 条 69 码零食数据与 1,662 条食材营养表。
- 饮食日记：可切换查看最近 7 天的饮食记录、删除误记或将历史某餐复记到今天，当日超预算时给出分摊 3 天的调整数值。
- 心率与运动：240° 五区心率表盘，显示当前心率区间、每分钟耗卡及相对静坐的倍率。支持单次调用手表 PPG 实测心率（离开页面或熄屏自动注销监听）和实时心率跟练，记录实时心率曲线与 Z1–Z5 区间时长分布，并支持离腕自动暂停测心率。
- 进度与身体数据：7 天摄入柱状图、连续记录天数、去水肿体重趋势（Gap-Aware EWMA）、目标体重预计达成时间、美国海军公式体脂率与腰高比，以及常见零食对应的操场 400 米圈数换算。
- 设置与数据：6 套 Material You 莫奈色盘切换、身体参数设置，以及将本地数据导出为 JSON 文件。

## 计算口径与已知限制

- 基础代谢与每日消耗：Mifflin-St Jeor 公式结合当日步数与运动记录，持续记录饮食和体重后按历史趋势做自适应修正。
- 心率耗卡：Keytel (2005) 心率能量消耗公式，心率未锁定或离腕时退回计步估算。
- 体重平滑：间隔加权指数移动平均（Gap-Aware EWMA），用来弱化高盐或饮水导致的单日波动。
- 体脂率：美国海军围度估算公式（需腰围、颈围，女性另需臀围）。
- 已知限制：食堂和外卖菜品因油量和分量差异较大，热量仅为参考值；目前仅支持单表本地存储，没有云同步或手机端；首次使用心率和计步需要在手表端授予 `BODY_SENSORS` 与 `ACTIVITY_RECOGNITION` 权限。

## 安装

从 [Releases](https://github.com/NekoKanna0721/oppo-watch-fatloss/releases) 下载对应版本的 APK，通过 ADB 安装：

```powershell
adb install -r qingzhi-watch-v1.2.0-armeabi-v7a.apk
adb shell cmd package compile -m speed -f com.watchdemo.sensor
```

第二条命令用于手动触发 ART 本地 AOT 编译，可明显减少手表端首次滑动掉帧。覆盖安装会保留原有 SQLite 数据。

## 本地编译

环境要求：JDK 17 或 21、Android SDK（`compileSdk 36`，在项目根目录 `local.properties` 配置 `sdk.dir`）。

```powershell
.\gradlew.bat assembleRelease --no-daemon
```

编译产物位于 `app/build/outputs/apk/release/app-release.apk`。变更记录见 [CHANGELOG.md](CHANGELOG.md)。

## 开源协议

[MIT](LICENSE)
