# 更新日志

本文件记录 `oppo-watch-fatloss`（轻脂手表）各版本的实际变更，格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)。

## [v1.3.0] - 2026-12-13

### 修复
- 修复运动记录在熄屏时停摆与计量偏差：`WorkoutSensorService` 申请 `WAKE_LOCK` 权限并在运动期间持有带 3 小时上限的 `PARTIAL_WAKE_LOCK`（结束或销毁时释放），按真实时间差 `dt` 积分热量与心率区间秒数。
- 消除运动基础代谢双重计账：`WorkoutSensorService` 与心率模拟器改为记录净主动消耗（Keytel 总耗减去同期 BMR）。
- 修复手动补录/微运动倒扣步行消耗：手动补录、微运动与模拟心率记录不再写入虚构步数。
- 修复自适应 TDEE 与周报统计口径：校准仅使用截至昨日的完整历史日，并将 EWMA 体重区间对齐到同一时间窗；`ProgressDeck` 与 `WeeklyReportScreen` 的预计减重仅统计完整历史日。
- 修复设置中活动量不生效及截断问题：`calculateAdaptiveEnergy` 接入全部 4 档 `ActivityLevel`，个人参数页补全 4 档选择。
- 修复后台线程直接回调修改 Compose 状态的问题：`FitRepository` 全部异步回调切回主线程，并为食物/条码搜索增加序号防乱序覆盖。
- 修复内置 `nutrition.db` 拷贝校验脆弱问题：改为按版本号 + 临时文件原子替换。
- 移除生产环境 `dump_png` 后门：截屏与演示模式严格限制在 `BuildConfig.DEBUG` 内并对文件名做路径净化，Release 包由 R8 完整剥离。

### 新增
- 全量离线备份与恢复：导出扩展至全部 11 张 SQLite 表（`schemaVersion = 2`），并在设置页与个人参数页新增事务级一键恢复入口。
- 真实多级返回栈：`MainActivity` 改为维护路由栈，二级/三级页面右滑或点返回均回到上一页。
- 单元测试与 CI 门禁：新增 `FatLossMathTest`（6 项核心算法与分量测试）及 `.github/workflows/ci.yml`（推送/PR 自动跑单元测试与 `lintDebug`）。
- 正式版签名支持：`app/build.gradle.kts` 与 `.github/workflows/release.yml` 支持通过环境变量 / GitHub Secrets 注入固定 Release Keystore。

### 改进与清理
- 移除 `app/proguard-rules.pro` 中阻断 R8 裁剪的 `-keep class com.watchdemo.sensor.** { *; }`，开启 Release Lint，Release APK 体积由 3.32 MB 降至 2.96 MB。
- 删除无入口死代码：`HeartRateLabScreen.kt`、`MonetThemeScreen`、`FastingState` 相关表读写与 `CoachAdvice`。
- 方屏顶部改为单行状态栏（时间与页码合并），替代弧形 `TimeText` 与双层叠放，释放首屏纵向空间。
- 清理 Demo 残留标识：主题重命名为 `Theme.QingZhiWatch`，界面版本号改用 `BuildConfig.VERSION_NAME`，配色文案改为如实描述的“配色主题”，README 截图替换为脱敏演示数据。
- `UserFitDatabase` 开启 SQLite WAL 模式，复制昨日餐单改为事务写入。

## [v1.2.0] - 2026-12-12

### 新增
- 二级页面支持从左侧边缘右滑返回（Wear Compose `BasicSwipeToDismissBox`）。
- 记餐页新增 `1.5份` 分量选项，以及“仅看今日预算内”筛选按钮。
- 饮食日记支持按天切换查看最近 7 天记录，支持删除历史记录或一键复记到今天。
- 运动跟练新增实时心率折线图与 Z1–Z5 五区时长分布条；SQLite 升级至 v5，保存每次运动的燃脂区间汇总并在历史记录中展示。
- 心率页在已有多次静息心率记录时显示静息心率趋势折线。
- 今日页与饮食日记新增三大营养素（蛋白、碳水、脂肪）热量占比条。

### 改进
- 主界面横滑容器由通用 Compose `HorizontalPager` 替换为 Wear Compose `HorizontalPager` + `PagerDefaults.snapFlingBehavior`，针对方屏采用无圆形裁切的缩放/淡入过渡，同时保留实体表冠上下滚动列表。
- 重写 `README.md`，补充真机截图、算法口径、已知限制与 `CHANGELOG.md`；GitHub Actions 发布 Release 时改为直接读取对应版本的更新日志。

## [v1.1.0] - 2026-12-12

### 新增
- 主界面拆分为 5 个横向滑动页面：今日、记餐、心率、进度、设置，顶部增加 5 点页码条。
- 今日页新增自绘双同心能量环（外环预算进度、内环实时消耗进度）。
- 心率页新增 240° 五色心率区间表盘，显示实时每分钟耗卡及相对静坐倍率，支持调用手表 PPG 单次实测心率并在划走或熄屏时自动断开传感器。
- 设置页内置 3×2 色盘预览，支持 6 套主题即时切换。

### 改进
- 全应用数字字体启用等宽数字（`tnum`），减少数值变化时的宽度抖动。
- 修复小屏（378×496）上双环内侧文字贴边与进度页、设置页副标题截断的问题。

## [v1.0.0] - 2026-12-12

### 新增
- 首个公开离线版本（无网络权限，SQLite 本地存储）。
- 内置 260+ 常见中式餐品（居家早饭、学校食堂、肯德基/麦当劳等快餐、奶茶咖啡、火锅烤肉、便利店与零食）、2,086 条 69 码零食数据及 1,662 条国标食材表。
- 支持 3 秒食堂拼盘估算、4 档盲估、早午晚加餐分餐记录、复制昨日餐单与撤销误点。
- 支持 Keytel (2005) 心率耗卡测算、离腕自动暂停测心率、Gap-Aware EWMA 体重平滑、美国海军体脂率估算、零食对应 400m 操场圈数换算与本地 JSON 导出。
