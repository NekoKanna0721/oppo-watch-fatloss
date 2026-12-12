package com.watchdemo.sensor.data

enum class ActivityLevel(val label: String, val factor: Float) {
    SEDENTARY("课堂久坐", 1.15f),
    LIGHT("校园走动", 1.25f),
    MODERATE("常跑操场", 1.40f),
    ACTIVE("体育特长", 1.55f),
}

enum class SodiumGrade(val label: String, val standardNote: String) {
    UNKNOWN("钠未测", "原表未收录钠数据"),
    SODIUM_FREE("无钠", "国标 GB 28050 (≤5mg/100g)"),
    VERY_LOW("极低钠", "国标 GB 28050 (≤40mg/100g)"),
    LOW("低钠", "国标 GB 28050 (≤120mg/100g)"),
    MODERATE("中钠", "适量食用，注意全天总量"),
    HIGH("高钠预警", "易引起钠水潴留与次日假性涨重"),
}

enum class MealSlot(val label: String, val budgetRatio: Float) {
    BREAKFAST("早饭", 0.25f),
    LUNCH("午饭", 0.35f),
    DINNER("晚饭", 0.30f),
    SNACK("加餐", 0.10f);

    companion object {
        fun fromNameOrDefault(raw: String?): MealSlot {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LUNCH
        }

        fun currentByClock(): MealSlot {
            val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            return when (h) {
                in 5..10 -> BREAKFAST
                in 11..14 -> LUNCH
                in 17..20 -> DINNER
                else -> SNACK
            }
        }
    }
}

enum class CanteenOilMode(val shortLabel: String, val detail: String) {
    NORMAL("正常", "按常规一份计算"),
    RINSE_OIL("去油", "去皮或过水涮油：热量 -20%，钠 -30%"),
    HALF_PORTION("半份", "只吃一半：热量与钠按 0.5 倍算"),
    LARGE_PORTION("1.5份", "加量或大份：热量与营养按 1.5 倍算"),
}

data class UserProfile(
    val isMale: Boolean = true,
    val age: Int = 18,
    val heightCm: Int = 175,
    val currentWeightKg: Float = 75.0f,
    val targetWeightKg: Float = 68.0f,
    val dailyDeficitKcal: Int = 400,
    val activityLevel: ActivityLevel = ActivityLevel.LIGHT,
    val highSodiumThresholdMg: Int = 600,
)

data class WeightEntry(
    val id: Long,
    val dateKey: String,
    val timestampMs: Long,
    val weightKg: Float,
)

data class RestingHrEntry(
    val id: Long,
    val dateKey: String,
    val timestampMs: Long,
    val bpm: Int,
)

data class DailyHistoryPoint(
    val dateKey: String,
    val intakeKcal: Int,
    val workoutKcal: Int,
)

data class FoodItem(
    val id: Long,
    val foodCode: String,
    val name: String,
    val category: String,
    val subCategory: String,
    val kcal: Float,
    val kj: Float,
    val protein: Float,
    val fat: Float,
    val carbs: Float,
    val fiber: Float,
    val sodiumMg: Float?,
    val potassiumMg: Float?,
    val gi: Int?,
)

data class BarcodeProduct(
    val barcode: String,
    val name: String,
    val brand: String,
    val quantity: String,
    val kcal: Float,
    val protein: Float,
    val fat: Float,
    val carbs: Float,
    val sodiumMg: Float?,
    val isCustom: Boolean = false,
)

data class DietLogEntry(
    val id: Long,
    val dateKey: String,
    val timestampMs: Long,
    val name: String,
    val grams: Int,
    val kcal: Int,
    val protein: Float,
    val fat: Float,
    val carbs: Float,
    val sodiumMg: Int,
    val barcode: String? = null,
    val mealSlot: MealSlot = MealSlot.LUNCH,
)

data class FavoriteMeal(
    val id: Long,
    val title: String,
    val grams: Int,
    val kcal: Int,
    val protein: Float,
    val fat: Float,
    val carbs: Float,
    val sodiumMg: Int,
    val defaultSlot: MealSlot = MealSlot.LUNCH,
    val useCount: Int = 1,
)

data class BodyMetricEntry(
    val id: Long,
    val dateKey: String,
    val timestampMs: Long,
    val waistCm: Float,
    val neckCm: Float,
    val hipCm: Float,
    val bodyFatPct: Float,
)

data class WorkoutSession(
    val id: Long,
    val dateKey: String,
    val startMs: Long,
    val durationSec: Long,
    val avgHr: Int,
    val maxHr: Int,
    val steps: Long,
    val activeKcal: Int,
    val fatBurnSec: Long = 0L,
    val zoneSummary: String = "",
)

data class DailyChecklist(
    val dateKey: String,
    val weighed: Boolean = false,
    val underCalorie: Boolean = false,
    val underSodium: Boolean = false,
    val workedOut: Boolean = false,
)

data class TodaySummary(
    val dateKey: String = "",
    val intakeKcal: Int = 0,
    val intakeProtein: Float = 0f,
    val intakeCarbs: Float = 0f,
    val intakeFat: Float = 0f,
    val intakeSodiumMg: Int = 0,
    val waterMl: Int = 0,
    val dailySteps: Long = 0L,
    val neatKcal: Int = 0,
    val bonusNeatKcal: Int = 0,
    val workoutKcal: Int = 0,
    val workoutSteps: Long = 0L,
    val workoutMinutes: Int = 0,
    val dietLogs: List<DietLogEntry> = emptyList(),
    val workouts: List<WorkoutSession> = emptyList(),
) {
    fun kcalForSlot(slot: MealSlot): Int = dietLogs.filter { it.mealSlot == slot }.sumOf { it.kcal }
    fun countForSlot(slot: MealSlot): Int = dietLogs.count { it.mealSlot == slot }
}

data class FastingState(
    val isFasting: Boolean = false,
    val startMs: Long = 0L,
    val targetHours: Int = 16,
)

enum class TrafficLight(val label: String) {
    GREEN("绿灯放心吃"),
    YELLOW("黄灯控量吃"),
    RED("红灯慎吃"),
}

data class QuickMealPreset(
    val title: String,
    val category: String,
    val grams: Int,
    val kcal: Int,
    val protein: Float,
    val fat: Float,
    val carbs: Float,
    val sodiumMg: Int,
    val light: TrafficLight,
    val canRinseOil: Boolean = true,
)

data class QuickActivityPreset(
    val id: String,
    val title: String,
    val minutes: Int,
    val kcal: Int,
    val stepsEst: Long,
    val hint: String,
)

data class CoachAdvice(
    val badge: String,
    val headline: String,
    val detail: String,
    val ctaLabel: String,
    val ctaTarget: String, // CANTEEN, ACTIVITY, WEIGHT, FOOD, BARCODE, PLAN
    val tone: String,      // MINT, BLUE, GOLD, CORAL
)

data class WeightInsight(
    val emaWeightKg: Float?,
    val weeklyRateKg: Float?,
    val title: String,
    val explanation: String,
    val isPositive: Boolean,
    val ewmaPoints: List<Pair<WeightEntry, Float>> = emptyList(),
)

data class WorkoutGoalPreset(
    val id: String,
    val name: String,
    val targetKcal: Int,
    val targetMin: Int,
    val hint: String,
)

data class FatLossPlan(
    val bmi: Float,
    val bmiLabel: String,
    val bmrKcal: Int,
    val tdeeKcal: Int,
    val targetIntakeKcal: Int,
    val proteinTargetG: Int,
    val fatTargetG: Int,
    val carbsTargetG: Int,
    val maxHr: Int,
    val fatBurnLowHr: Int,
    val fatBurnHighHr: Int,
    val weightToLoseKg: Float,
    val estimatedWeeks: Float,
)

/**
 * Evidence-based Adaptive TDEE + 7-Day Rolling Calorie Bank snapshot
 * (modeled after WeightTrack gap-aware EWMA & OpenMacro / nSuns adaptive expenditure).
 */
data class AdaptiveEnergySnapshot(
    val bmrKcal: Int,
    val sedentaryBaseKcal: Int,
    val measuredActivityKcal: Int,
    val naturalBurnSoFarKcal: Int,
    val stepBurnKcal: Int,
    val workoutBurnKcal: Int,
    val burnedSoFarKcal: Int,
    val effectiveTdeeKcal: Int,
    val calibrationLabel: String,
    val isAdaptiveCalibrated: Boolean,
    val loggedDaysCount: Int,
    val todayTargetKcal: Int,
    val todayRemainingKcal: Int,
    val weeklyBankAdjustmentKcal: Int, // positive = extra room from earlier days; negative = gentle rebalance
    val weeklyNetBalanceKcal: Int,     // positive = ahead of deficit goal; negative = slightly behind
    val proteinTargetG: Int,
    val fatTargetG: Int,
    val carbsTargetG: Int,
)

data class GuideChapter(
    val id: Int,
    val title: String,
    val subtitle: String,
    val bullets: List<String>,
)
