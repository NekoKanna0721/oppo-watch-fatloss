# 轻脂手表 (`oppo-watch-fatloss`)

适用于 OPPO Watch 4 Pro（378×496 屏，Android 11 / API 30，`armeabi-v7a`）及同类 Android 手表的离线热量与体重记录工具。

应用不申请网络权限，所有饮食、体重、心率和运动记录保存在本地 SQLite 数据库（WAL 模式）中，无需手机端或云账号。界面基于 Jetpack Compose 与 Wear Compose Material 3（`1.6.2`）。

## 界面预览（演示数据）

| 今日 | 记餐 | 心率 | 进度 | 设置 |
| :---: | :---: | :---: | :---: | :---: |
| ![今日](docs/screenshots/deck0-today.png) | ![记餐](docs/screenshots/deck1-log.png) | ![心率](docs/screenshots/deck2-hr.png) | ![进度](docs/screenshots/deck3-progress.png) | ![设置](docs/screenshots/deck4-settings.png) |

## 主要功能

主界面为 5 个横向滑动页面（基于 Wear Compose `HorizontalPager` 与 `PagerDefaults.snapFlingBehavior`，针对方屏使用无圆形裁切的缩放过渡与单行顶栏），二级与三级页面维护真实返回栈并支持从左侧边缘右滑返回，实体表冠用于列表上下滚动。

- 今日：双同心环显示当日摄入预算与实时代谢消耗进度，下方显示已吃、已消耗、步数、快捷记餐与喝水按钮，以及四餐进度、三大营养素比例条和明细入口。
- 记餐：支持早、午、晚、加餐切换，提供最近吃过快捷录入、常吃收藏、复制昨日餐单、3 秒食堂拼盘估算、外食与食堂推荐套餐、手输大卡/千焦。内置 260+ 常见中式餐品（居家早饭、学校食堂、肯德基/麦当劳/塔斯汀、奶茶咖啡、火锅烤肉、便利店等），支持正常、去油、半份、1.5 份调整与“仅看今日预算内”筛选；另附 2,086 条 69 码零食数据与 1,662 条食材营养表。
- 饮食日记：可切换查看最近 7 天的记录，支持删除历史误记或把往日某餐复记到今天。
- 心率与运动：240° 五区心率表盘，显示当前区间、每分钟耗卡及相对静坐倍率。支持单次调用手表 PPG 实测心率（离开页面或熄屏自动注销监听）和实时心率跟练；跟练期间持有带 3 小时上限的 `PARTIAL_WAKE_LOCK`，按真实时间差积分净运动消耗与 Z1–Z5 区间时长，支持离腕自动暂停测心率，并记录心率折线与区间分布。
- 进度与身体数据：7 天摄入柱状图、连续记录天数、基于完整历史日的近 7 天热量缺口估算、去水肿体重趋势（Gap-Aware EWMA）、目标体重预计达成时间、美国海军围度体脂率与腰高比、常见零食对应的操场 400 米圈数换算。
- 设置与数据：6 套预置深色配色主题切换（静态 `ColorScheme` 色盘）、身体参数（含 4 档日常活动量），以及 11 张表的全量离线 JSON 导出与事务级恢复。

## 计算口径与已知限制

- 基础代谢与每日消耗：Mifflin-St Jeor 公式结合所选 4 档活动量下限、硬件步数与净运动消耗。连续记录满 5 个完整历史日且同时间窗内有足够体重记录时，按历史趋势做自适应修正（严格排除当日未完成摄入）。
- 运动耗卡：Keytel (2005) 心率消耗公式减去同期基础代谢，仅记录净主动消耗（Net Active Kcal），避免与全天基础代谢重复计账；心率未锁定或离腕时退回计步估算。手动补录运动不虚构步数，不倒扣日常步行消耗。
- 体重平滑：间隔加权指数移动平均（Gap-Aware EWMA）。
- 体脂率：美国海军围度估算公式（需腰围、颈围，女性另需臀围）。
- 已知限制：
  - 食堂和外卖菜品因油量、分量差异较大，热量仅为参考值。
  - 为避免 24 小时常驻耗电，应用仅在前台打开时读取硬件 `TYPE_STEP_COUNTER`；若跨天长时间未打开应用，无法自动按零点拆分前一日未记录步数，可在心率页手动微调步数。
  - 仅支持单表本地存储，没有云同步或手机配套应用；首次使用心率和计步需授予 `BODY_SENSORS` 与 `ACTIVITY_RECOGNITION` 权限。

## 安装与签名说明

从 [Releases](https://github.com/NekoKanna0721/oppo-watch-fatloss/releases) 下载对应版本的 APK，通过 ADB 安装：

```powershell
adb install -r qingzhi-watch-v1.3.0-armeabi-v7a.apk
adb shell cmd package compile -m speed -f com.watchdemo.sensor
```

第二条命令用于触发 ART 本地 AOT 编译，减少手表端首次滑动掉帧。

关于覆盖安装与数据迁移：

- 只有使用**同一把签名密钥**构建的 APK 才能直接 `adb install -r` 覆盖升级并保留原 SQLite 数据。仓库的 GitHub Actions 支持通过 Secrets（`RELEASE_KEYSTORE_BASE64`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`）注入固定发布密钥；若未配置这些 Secrets，CI 会退回临时 debug 签名，导致不同 Release 间无法直接覆盖安装。
- 切换签名或换表前，可在「设置 → 导出全量备份」导出全部 11 张表至 `/sdcard/Android/data/com.watchdemo.sensor/files/qingzhi_latest_backup.json`，用 `adb pull` 保存到电脑；重装后再 `adb push` 回同一路径并点「恢复最近备份」即可完整还原。

## 本地编译与测试

环境要求：JDK 17 或 21、Android SDK（`compileSdk 36`，在 `local.properties` 配置 `sdk.dir`）。

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleRelease --no-daemon
```

本地如要使用正式密钥签名，可设置环境变量 `RELEASE_STORE_FILE`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD` 后再执行 `assembleRelease`。变更记录见 [CHANGELOG.md](CHANGELOG.md)。

## 开源协议

[MIT](LICENSE)
