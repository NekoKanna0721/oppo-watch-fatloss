package com.watchdemo.sensor.data

import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class CanteenCombo(
    val id: String,
    val slot: String, // 早饭 / 午饭 / 晚饭 / 加餐
    val title: String,
    val itemsDesc: String,
    val kcal: Int,
    val protein: Float,
    val fat: Float,
    val carbs: Float,
    val sodiumMg: Int,
    val reason: String,
)

data class SnackTrapPreset(
    val id: String,
    val name: String,
    val portion: String,
    val kcal: Int,
    val sodiumMg: Int,
    val betterSwap: String,
)

data class MicroWorkoutRoutine(
    val id: String,
    val title: String,
    val totalSec: Int,
    val workSec: Int,
    val restSec: Int,
    val estKcal: Int,
    val cueWork: String,
    val cueRest: String,
    val benefit: String,
)

/**
 * Plain-Chinese Student Campus Fat-Loss Coach & Practical Tools:
 * - Zero English jargon
 * - Smart Chinese school canteen meal combos
 * - Snack-to-track-laps (400m playground laps) reality check
 * - Zero-battery vibration-guided dorm/break micro-workouts
 * - 16 real canteen presets with oil-rinse / half-portion modifiers
 */
object FatLossCoach {

    val workoutPresets = listOf(
        WorkoutGoalPreset("walk", "操场快走", 140, 25, "中低心率·适合饭后消食"),
        WorkoutGoalPreset("jog", "操场慢跑", 220, 25, "稳态燃脂心率区间"),
        WorkoutGoalPreset("pe", "体育课打球", 240, 40, "间歇高消耗"),
        WorkoutGoalPreset("free", "自由记录", 100, 15, "离腕自动省电"),
    )

    val quickActivities = listOf(
        QuickActivityPreset("pe_class", "体育课 45 分钟", 45, 220, 3200L, "不费电直接记入消耗"),
        QuickActivityPreset("track_jog", "操场慢跑 20 分钟", 20, 190, 2600L, "约跑 400m 操场 6 圈"),
        QuickActivityPreset("ball_game", "打球 30 分钟", 30, 230, 2800L, "篮球/羽毛球高消耗"),
        QuickActivityPreset("campus_walk", "饭后快走 15 分钟", 15, 75, 1600L, "助消化稳血糖"),
        QuickActivityPreset("rope_jump", "跳绳 12 分钟", 12, 130, 900L, "短时高效燃脂"),
    )

    val canteenMeals = listOf(
        QuickMealPreset("水煮蛋×2 + 纯牛奶", "早饭", 350, 285, 20.5f, 16.0f, 13.0f, 240, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("无糖豆浆 + 肉包×1", "早饭", 320, 315, 14.0f, 8.5f, 45.0f, 430, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("全麦吐司 + 鸡蛋", "早饭", 180, 260, 13.5f, 7.0f, 35.0f, 320, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("食堂米饭(一碗)", "主食", 200, 232, 5.2f, 0.6f, 51.0f, 8, TrafficLight.YELLOW, canRinseOil = false),
        QuickMealPreset("蒸玉米 / 蒸红薯", "主食", 200, 165, 4.0f, 1.0f, 36.0f, 15, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("清炒绿叶青菜", "食堂菜", 180, 115, 3.2f, 7.5f, 9.0f, 420, TrafficLight.GREEN, canRinseOil = true),
        QuickMealPreset("食堂番茄炒蛋", "食堂菜", 200, 235, 11.5f, 16.0f, 11.0f, 680, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("食堂青椒肉丝", "食堂菜", 180, 275, 18.0f, 18.5f, 9.0f, 790, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("卤鸡腿(可去皮)", "食堂菜", 150, 270, 27.0f, 16.0f, 3.0f, 690, TrafficLight.GREEN, canRinseOil = true),
        QuickMealPreset("即食鸡胸肉", "加餐", 120, 150, 27.0f, 2.5f, 3.0f, 480, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("清汤面 / 米线", "正餐", 420, 460, 14.0f, 10.0f, 76.0f, 1250, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("黄焖鸡米饭", "正餐", 500, 680, 32.0f, 24.0f, 82.0f, 1580, TrafficLight.RED, canRinseOil = true),
        QuickMealPreset("食堂盖浇饭/炒饭", "正餐", 480, 720, 20.0f, 28.0f, 94.0f, 1480, TrafficLight.RED, canRinseOil = true),
        QuickMealPreset("食堂麻辣烫/香锅", "正餐", 500, 690, 26.0f, 32.0f, 72.0f, 1920, TrafficLight.RED, canRinseOil = true),
        QuickMealPreset("无糖茶 / 矿泉水", "饮品", 500, 0, 0f, 0f, 0f, 15, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("苹果 / 香蕉", "加餐", 160, 95, 0.8f, 0.3f, 23.0f, 3, TrafficLight.GREEN, canRinseOil = false),
    )

    /**
     * Ready-to-eat Chinese school canteen meal combinations ("帮我配一顿饭").
     */
    val canteenCombos = listOf(
        // 居家早餐 (默认首选，适合在家吃早饭的学生与大众用户)
        CanteenCombo("hb1", "早饭", "在家·牛奶燕麦双蛋", "纯牛奶250ml + 燕麦35g + 水煮蛋×1", 320, 18f, 10f, 39f, 160, "5分钟搞定，高蛋白慢碳稳血糖"),
        CanteenCombo("hb2", "早饭", "在家·全麦鸡蛋三明治", "全麦吐司2片 + 少油煎蛋 + 生菜 + 牛奶", 355, 19f, 12f, 42f, 380, "家常抗饿，上午上课不犯困"),
        CanteenCombo("hb3", "早饭", "在家·蒸红薯双蛋奶", "蒸红薯1个 + 水煮蛋×2 + 纯牛奶半盒", 365, 19f, 14f, 41f, 210, "天然粗粮低钠，几乎零负担"),
        CanteenCombo("hb4", "早饭", "在家·清汤番茄蛋面", "家常少油番茄鸡蛋面(1碗) + 烫青菜", 360, 15f, 8f, 54f, 680, "热乎好消化，少放油就很稳"),
        // 食堂早餐 (供住校/食堂早饭用户选择)
        CanteenCombo("b1", "早饭", "食堂·水煮蛋牛奶玉米", "水煮蛋×2 + 纯牛奶 + 蒸玉米半根", 365, 22f, 16f, 31f, 245, "学校食堂最稳妥的高蛋白选法"),
        CanteenCombo("b2", "早饭", "食堂·无糖豆浆肉包", "无糖豆浆 + 肉包×1 + 水煮蛋×1", 385, 20f, 13f, 46f, 495, "1分钟买完，碳蛋均衡"),

        CanteenCombo("l1", "午饭", "食堂标准减脂餐", "去皮卤鸡腿 + 清炒青菜 + 半碗米饭", 445, 33f, 14f, 38f, 890, "高蛋白饱腹，米饭减半稳瘦"),
        CanteenCombo("l2", "午饭", "过水去油家常餐", "青椒肉丝(涮油) + 番茄炒蛋(半份) + 半碗饭", 455, 23f, 18f, 40f, 900, "开水涮一下少吃约160大卡油"),
        CanteenCombo("l3", "午饭", "食堂大胃满足餐", "清汤面(不喝汤) + 卤蛋×1 + 烫青菜", 495, 22f, 14f, 68f, 920, "不喝汤立省800mg盐和油"),

        CanteenCombo("d1", "晚饭", "轻负担晚饭套餐", "清炒绿叶菜 + 鸡胸肉/去皮鸡腿 + 蒸红薯", 410, 31f, 9f, 45f, 750, "晚上少油少精米，明天晨重更好看"),
        CanteenCombo("d2", "晚饭", "晚自习抗饿晚饭", "番茄炒蛋(去油) + 豆腐/青菜 + 半碗米饭", 390, 19f, 13f, 42f, 760, "清淡好消化，撑过晚自习"),
        CanteenCombo("d3", "晚饭", "极简兜底晚饭", "无糖酸奶/纯牛奶 + 蒸玉米 + 水煮蛋×2", 380, 23f, 15f, 38f, 260, "没空去食堂时的低钠方案"),

        CanteenCombo("s1", "加餐", "课间解馋不胖", "苹果1个 + 无糖乌龙茶", 95, 1f, 0f, 23f, 18, "有甜味又几乎零负担"),
        CanteenCombo("s2", "加餐", "运动后补蛋白", "即食鸡胸肉 / 牛奶1盒", 150, 20f, 4f, 8f, 320, "保肌肉不掉代谢"),

        // 外食减脂神套 (肯德基 / 麦当劳 / 沙县 / 便利店 / 麻辣烫 / 火锅)
        CanteenCombo("o1", "外食", "麦当劳·减脂神套", "板烧鸡腿堡(去酱) + 玉米杯 + 零度可乐", 450, 28f, 12f, 58f, 780, "去酱直接少吃约90大卡油脂"),
        CanteenCombo("o2", "外食", "KFC·高蛋白减脂套", "原味鸡去皮×1 + 烤翅2块 + 土豆泥", 495, 44f, 23f, 27f, 1630, "蛋白高达44g，比炸鸡堡饱腹太多"),
        CanteenCombo("o3", "外食", "沙县·稳瘦鸡腿餐", "鸡腿饭(去皮半碗饭) + 烫青菜 + 瓦罐汤", 510, 36f, 16f, 54f, 1280, "去皮半饭比全套省250大卡"),
        CanteenCombo("o4", "外食", "便利店·快手减脂餐", "鸡胸肉三明治 + 卤蛋1个 + 无糖茶", 345, 22f, 12f, 34f, 800, "放学/补课最方便，低脂抗饿"),
        CanteenCombo("o5", "外食", "麻辣烫·不胖点法", "清汤/番茄底 + 多绿叶菜 + 豆腐 + 牛肉(不喝汤)", 450, 26f, 16f, 48f, 1320, "不加麻酱不喝汤，一顿才450卡"),
        CanteenCombo("o6", "外食", "火锅聚餐·稳控套餐", "清汤/番茄锅 + 嫩牛肉 + 虾滑 + 鸭血 + 青菜 + 醋汁", 510, 48f, 15f, 24f, 1450, "周末聚餐照吃肉照样不涨秤"),
    )

    /**
     * Common school tuck-shop traps ("零食要跑几圈？").
     */
    val snackTraps = listOf(
        SnackTrapPreset("chips", "大包薯片", "约 90g", 495, 560, "换成苹果/黄瓜，立省 400 大卡"),
        SnackTrapPreset("milktea", "全糖奶茶", "中杯 500ml", 420, 95, "换成无糖茶/纯牛奶，少喝 10 块方糖"),
        SnackTrapPreset("latiao", "辣条一大包", "约 100g", 435, 1850, "高油+爆表高钠！明天必水肿涨秤"),
        SnackTrapPreset("noodle", "红烧泡面", "1桶含调料", 510, 2100, "一桶钠超全天上限，换蒸玉米+卤蛋"),
        SnackTrapPreset("chicken", "炸鸡/汉堡", "1份", 580, 1050, "换成去皮卤鸡腿，少吃 300+ 大卡油"),
        SnackTrapPreset("sausage", "小卖部烤肠", "1根", 240, 680, "换成水煮蛋或鸡胸肉肠"),
        SnackTrapPreset("cola", "甜饮料/可乐", "500ml 1瓶", 215, 55, "换成无糖气泡水/白开水，0 大卡"),
    )

    /**
     * Zero-battery vibration-guided micro-workouts for class breaks & dorms.
     */
    val microWorkouts = listOf(
        MicroWorkoutRoutine(
            id = "jacks",
            title = "宿舍开合跳",
            totalSec = 180,
            workSec = 30,
            restSec = 15,
            estKcal = 35,
            cueWork = "全力开合跳！",
            cueRest = "原地踏步深呼吸",
            benefit = "3分钟快速提心率，零耗电计时",
        ),
        MicroWorkoutRoutine(
            id = "wall_stand",
            title = "饭后靠墙站",
            totalSec = 300,
            workSec = 300,
            restSec = 0,
            estKcal = 20,
            cueWork = "收腹贴墙站直",
            cueRest = "完成",
            benefit = "午饭晚饭后防小肚子、改驼背",
        ),
        MicroWorkoutRoutine(
            id = "break_stretch",
            title = "课间肩颈拉伸",
            totalSec = 120,
            workSec = 40,
            restSec = 20,
            estKcal = 12,
            cueWork = "举手扩胸伸展",
            cueRest = "放松甩手",
            benefit = "久坐课间防犯困，活动全身",
        ),
        MicroWorkoutRoutine(
            id = "plank",
            title = "睡前平板支撑",
            totalSec = 60,
            workSec = 60,
            restSec = 0,
            estKcal = 15,
            cueWork = "收紧核心别塌腰",
            cueRest = "完成",
            benefit = "1分钟紧致腰腹核心",
        ),
    )

    /**
     * Converts any calorie amount to 400m school track laps & brisk-walk minutes.
     * Average 70kg student burns ~32 kcal per 400m lap (~75 kcal/km) and ~5.5 kcal/min brisk walking.
     */
    fun kcalToTrackLaps(kcal: Int, weightKg: Float): Float {
        val kcalPerLap = 32f * (weightKg.coerceIn(40f, 130f) / 70f)
        return (kcal / kcalPerLap).coerceAtLeast(0.1f)
    }

    fun kcalToWalkMinutes(kcal: Int, weightKg: Float): Int {
        val kcalPerMin = 5.2f * (weightKg.coerceIn(40f, 130f) / 70f)
        return (kcal / kcalPerMin).roundToInt().coerceAtLeast(1)
    }

    fun applyCanteenModifier(meal: QuickMealPreset, mode: CanteenOilMode): QuickMealPreset {
        return when (mode) {
            CanteenOilMode.NORMAL -> meal
            CanteenOilMode.RINSE_OIL -> {
                if (!meal.canRinseOil) return meal
                meal.copy(
                    title = "${meal.title}(去油)",
                    kcal = (meal.kcal * 0.80f).roundToInt(),
                    fat = ((meal.fat * 0.55f) * 10f).roundToInt() / 10f,
                    sodiumMg = (meal.sodiumMg * 0.70f).roundToInt(),
                )
            }
            CanteenOilMode.HALF_PORTION -> meal.copy(
                title = "${meal.title}(半份)",
                grams = (meal.grams / 2).coerceAtLeast(30),
                kcal = (meal.kcal * 0.5f).roundToInt(),
                protein = ((meal.protein * 0.5f) * 10f).roundToInt() / 10f,
                fat = ((meal.fat * 0.5f) * 10f).roundToInt() / 10f,
                carbs = ((meal.carbs * 0.5f) * 10f).roundToInt() / 10f,
                sodiumMg = (meal.sodiumMg * 0.5f).roundToInt(),
            )
            CanteenOilMode.LARGE_PORTION -> meal.copy(
                title = "${meal.title}(1.5份)",
                grams = (meal.grams * 1.5f).roundToInt(),
                kcal = (meal.kcal * 1.5f).roundToInt(),
                protein = ((meal.protein * 1.5f) * 10f).roundToInt() / 10f,
                fat = ((meal.fat * 1.5f) * 10f).roundToInt() / 10f,
                carbs = ((meal.carbs * 1.5f) * 10f).roundToInt() / 10f,
                sodiumMg = (meal.sodiumMg * 1.5f).roundToInt(),
            )
        }
    }

    fun buildCampusAdvice(
        profile: UserProfile,
        today: TodaySummary,
        energy: AdaptiveEnergySnapshot,
        weights: List<WeightEntry>,
        yesterdaySodiumMg: Int,
    ): CoachAdvice {
        val remain = energy.todayRemainingKcal
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val proteinGap = (energy.proteinTargetG - today.intakeProtein.roundToInt()).coerceAtLeast(0)

        if (today.intakeSodiumMg >= 1800) {
            return CoachAdvice(
                badge = "今天吃得偏咸",
                headline = "钠已 ${today.intakeSodiumMg}mg",
                detail = "明天容易水肿涨秤！多喝两杯水，晚饭选清淡青菜/香蕉帮身体排盐。",
                ctaLabel = "去喝水 +1杯",
                ctaTarget = "CANTEEN",
                tone = "CORAL",
            )
        }

        if (remain < -80) {
            val over = abs(remain)
            val laps = kcalToTrackLaps(over, profile.currentWeightKg)
            return CoachAdvice(
                badge = "吃多了别慌",
                headline = "今天多吃了 $over 大卡",
                detail = "大概等于操场跑 ${"%.1f".format(Locale.US, laps)} 圈，软件已自动帮你在本周平摊，去走动几分钟就好。",
                ctaLabel = "课间3分钟微运动",
                ctaTarget = "MICRO_WORKOUT",
                tone = "GOLD",
            )
        }

        if (hour in 6..9 && today.intakeKcal < 150) {
            return CoachAdvice(
                badge = "早饭怎么吃",
                headline = "先补蛋白质防犯困",
                detail = "选 2 颗水煮蛋 + 牛奶或无糖豆浆，别吃油条炸糕。",
                ctaLabel = "帮我配顿早饭",
                ctaTarget = "MEAL_PLANNER",
                tone = "MINT",
            )
        }

        if (hour in 11..13) {
            return CoachAdvice(
                badge = "食堂午饭怎么打",
                headline = "今天还能吃 $remain 大卡",
                detail = "先打青菜→去皮肉/蛋→只要半碗饭；菜油大就过水涮一下！",
                ctaLabel = "帮我配顿午饭",
                ctaTarget = "MEAL_PLANNER",
                tone = "MINT",
            )
        }

        if (hour in 14..16) {
            return CoachAdvice(
                badge = "下午课间防馋",
                headline = "想买零食前先看一眼",
                detail = "先喝杯水顶住，买小卖部零食前看看「要跑操场几圈」瞬间劝退！",
                ctaLabel = "查零食要跑几圈",
                ctaTarget = "BURN_CALC",
                tone = "BLUE",
            )
        }

        if (hour in 17..19) {
            return CoachAdvice(
                badge = "晚饭与操场",
                headline = if (proteinGap > 25) "还差 ${proteinGap}g 蛋白质" else "晚饭还能吃 $remain 大卡",
                detail = "晚饭少油少主食，饭后靠墙站 5 分钟或操场慢跑几圈！",
                ctaLabel = "帮我配顿晚饭",
                ctaTarget = "MEAL_PLANNER",
                tone = "MINT",
            )
        }

        if (hour >= 20) {
            return CoachAdvice(
                badge = "晚自习防夜宵",
                headline = "今日步数 ${today.dailySteps} · 剩 $remain 卡",
                detail = "晚自习嘴馋喝温水，回宿舍来一组 3 分钟开合跳或平板支撑！",
                ctaLabel = "宿舍3分钟微运动",
                ctaTarget = "MICRO_WORKOUT",
                tone = "BLUE",
            )
        }

        return CoachAdvice(
            badge = "今天状态很稳",
            headline = "还能吃 $remain 大卡",
            detail = "按首页的「今日 4 步任务」做完就能稳稳瘦，点下方按钮直接开始。",
            ctaLabel = "去食堂记一餐",
            ctaTarget = "CANTEEN",
            tone = "MINT",
        )
    }

    fun analyzeWeightTrend(
        weightsNewestFirst: List<WeightEntry>,
        yesterdaySodiumMg: Int,
        todaySodiumMg: Int,
    ): WeightInsight {
        if (weightsNewestFirst.isEmpty()) {
            return WeightInsight(
                emaWeightKg = null,
                weeklyRateKg = null,
                title = "先记一次体重吧",
                explanation = "哪怕在学校只能周末称重，软件也会自动滤掉喝水吃咸导致的假波动。",
                isPositive = true,
            )
        }

        val ewmaSeries = FatLossMath.computeGapAwareEwma(weightsNewestFirst)
        val latest = weightsNewestFirst.first().weightKg
        val emaLatest = ewmaSeries.last().second

        if (weightsNewestFirst.size == 1) {
            return WeightInsight(
                emaWeightKg = latest,
                weeklyRateKg = null,
                title = "已记录基准 ${"%.1f".format(Locale.US, latest)} 公斤",
                explanation = "下次空腹称重后，自动画出你的去水肿真实体重曲线。",
                isPositive = true,
                ewmaPoints = ewmaSeries,
            )
        }

        val prev = weightsNewestFirst[1].weightKg
        val dayDelta = latest - prev
        val oldest = ewmaSeries.first()
        val spanDays = ((ewmaSeries.last().first.timestampMs - oldest.first.timestampMs) / 86_400_000f).coerceAtLeast(1f)
        val weeklyRate = ((emaLatest - oldest.second) / spanDays) * 7f

        return when {
            dayDelta >= 0.4f && (yesterdaySodiumMg >= 1800 || todaySodiumMg >= 1800) -> WeightInsight(
                emaWeightKg = emaLatest,
                weeklyRateKg = weeklyRate,
                title = "涨 +${"%.1f".format(Locale.US, dayDelta)}公斤多是吃咸水肿",
                explanation = "真实体重约 ${"%.1f".format(Locale.US, emaLatest)} 公斤，多喝水两天就会掉回去。",
                isPositive = true,
                ewmaPoints = ewmaSeries,
            )
            dayDelta >= 0.4f -> WeightInsight(
                emaWeightKg = emaLatest,
                weeklyRateKg = weeklyRate,
                title = "单次涨 +${"%.1f".format(Locale.US, dayDelta)}公斤别慌",
                explanation = "长1斤纯脂肪要多吃3850大卡，看真实线 ${"%.1f".format(Locale.US, emaLatest)} 公斤就行。",
                isPositive = true,
                ewmaPoints = ewmaSeries,
            )
            weeklyRate <= -0.2f -> WeightInsight(
                emaWeightKg = emaLatest,
                weeklyRateKg = weeklyRate,
                title = "每周稳瘦 ${"%.2f".format(Locale.US, abs(weeklyRate))} 公斤",
                explanation = "真实体重 ${"%.1f".format(Locale.US, emaLatest)} 公斤，节奏特别棒，继续保持！",
                isPositive = true,
                ewmaPoints = ewmaSeries,
            )
            weeklyRate > 0.15f -> WeightInsight(
                emaWeightKg = emaLatest,
                weeklyRateKg = weeklyRate,
                title = "近期微升 +${"%.2f".format(Locale.US, weeklyRate)} 公斤/周",
                explanation = "注意食堂炒菜底油和小卖部零食，吃饭多点「去油/半份」。",
                isPositive = false,
                ewmaPoints = ewmaSeries,
            )
            else -> WeightInsight(
                emaWeightKg = emaLatest,
                weeklyRateKg = weeklyRate,
                title = "体重平稳 · ${"%.1f".format(Locale.US, emaLatest)} 公斤",
                explanation = "平台期很正常，坚持记录饮食满 7 天，系统会自动调准你的每日消耗。",
                isPositive = true,
                ewmaPoints = ewmaSeries,
            )
        }
    }

    fun foodTrafficLight(kcal: Float, sodiumMg: Float?, highSodiumThreshold: Int): TrafficLight {
        val highNa = sodiumMg != null && sodiumMg >= highSodiumThreshold
        val modNa = sodiumMg != null && sodiumMg > 120f
        return when {
            highNa || kcal >= 380f -> TrafficLight.RED
            modNa || kcal >= 180f -> TrafficLight.YELLOW
            else -> TrafficLight.GREEN
        }
    }

    fun swapRecommendation(
        name: String,
        kcal: Float,
        sodiumMg: Float?,
        highSodiumThreshold: Int,
    ): String {
        val light = foodTrafficLight(kcal, sodiumMg, highSodiumThreshold)
        val highNa = sodiumMg != null && sodiumMg >= highSodiumThreshold
        return when {
            light == TrafficLight.GREEN -> "绿灯放心吃！热量和盐都很友好，减脂期主力食材。"
            highNa && kcal >= 350f -> "高油高盐刺客！换成「蒸玉米/去皮鸡腿/苹果」每百克少吃约 ${(kcal - 90f).roundToInt().coerceAtLeast(150)} 大卡。"
            highNa -> "盐分太高！少喝汤、不拌浓汁，吃完多喝水防明天水肿。"
            kcal >= 380f -> "热量密度偏高（${kcal.roundToInt()}大卡/100g），只吃一小口或换无糖酸奶/水果。"
            else -> "中等热量，建议控制半份，搭配绿叶青菜更顶饿。"
        }
    }

    fun burnEquivalentText(kcal: Float): String {
        val fatG = (kcal / 7.7f).roundToInt()
        return when {
            kcal < 30f -> "刚热身起步 · 继续保持"
            kcal < 120f -> "约燃掉 ${fatG}g 脂肪 · 抵半碗米饭"
            kcal < 220f -> "约燃掉 ${fatG}g 脂肪 · 抵 1 碗米饭"
            kcal < 380f -> "约燃掉 ${fatG}g 脂肪 · 抵半杯奶茶"
            else -> "约燃掉 ${fatG}g 脂肪 · 抵一份炸鸡！"
        }
    }
}
