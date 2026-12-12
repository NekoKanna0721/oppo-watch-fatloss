package com.watchdemo.sensor.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Evidence-based fat-loss calculation engine inspired by open-source trackers on GitHub
 * (WeightTrack gap-aware Hacker's Diet EWMA + OpenMacro / nSuns Adaptive TDEE +
 * Rolling 7-Day Calorie Bank + Zero Double-Counting NEAT).
 */
object FatLossMath {

    private const val KCAL_PER_KG_TISSUE = 7700f
    private const val DAILY_EWMA_ALPHA = 0.12

    fun calculatePlan(profile: UserProfile): FatLossPlan {
        val hMeter = (profile.heightCm.coerceIn(120, 230)) / 100f
        val weight = profile.currentWeightKg.coerceIn(30f, 220f)
        val target = profile.targetWeightKg.coerceIn(30f, 220f)
        val bmi = weight / (hMeter * hMeter)
        val bmiLabel = when {
            bmi < 18.5f -> "偏瘦"
            bmi < 24.0f -> "正常"
            bmi < 28.0f -> "超重"
            else -> "肥胖"
        }

        // Mifflin-St Jeor BMR
        val bmrRaw = if (profile.isMale) {
            10f * weight + 6.25f * profile.heightCm - 5f * profile.age + 5f
        } else {
            10f * weight + 6.25f * profile.heightCm - 5f * profile.age - 161f
        }
        val bmr = bmrRaw.roundToInt().coerceAtLeast(1050)
        val tdee = (bmr * profile.activityLevel.factor).roundToInt()

        val floorKcal = if (profile.isMale) 1350 else 1200
        val targetIntake = (tdee - profile.dailyDeficitKcal).coerceAtLeast(floorKcal)

        // Protein-first student fat-loss macro split (1.5g/kg target weight prevents canteen hunger)
        val proteinG = (target * 1.5f).roundToInt().coerceIn(65, 200)
        val fatG = ((targetIntake * 0.25f) / 9f).roundToInt().coerceAtLeast(35)
        val remainingKcal = (targetIntake - proteinG * 4 - fatG * 9).coerceAtLeast(220)
        val carbsG = (remainingKcal / 4f).roundToInt()

        val maxHr = (220 - profile.age).coerceIn(140, 210)
        val fatLow = (maxHr * 0.60f).roundToInt()
        val fatHigh = (maxHr * 0.75f).roundToInt()

        val loseKg = (weight - target).coerceAtLeast(0f)
        val actualDeficit = (tdee - targetIntake).coerceAtLeast(100)
        val weeks = if (loseKg <= 0.05f) 0f else (loseKg * KCAL_PER_KG_TISSUE) / (actualDeficit * 7f)

        return FatLossPlan(
            bmi = bmi,
            bmiLabel = bmiLabel,
            bmrKcal = bmr,
            tdeeKcal = tdee,
            targetIntakeKcal = targetIntake,
            proteinTargetG = proteinG,
            fatTargetG = fatG,
            carbsTargetG = carbsG,
            maxHr = maxHr,
            fatBurnLowHr = fatLow,
            fatBurnHighHr = fatHigh,
            weightToLoseKg = loseKg,
            estimatedWeeks = weeks,
        )
    }

    /**
     * Gap-Aware Hacker's Diet EWMA (like SysAdminDoc/WeightTrack):
     * Handles skipped weigh-ins accurately via alpha_eff = 1 - (1 - 0.12)^gapDays.
     */
    fun computeGapAwareEwma(weightsNewestFirst: List<WeightEntry>): List<Pair<WeightEntry, Float>> {
        if (weightsNewestFirst.isEmpty()) return emptyList()
        val oldestFirst = weightsNewestFirst.reversed()
        val out = ArrayList<Pair<WeightEntry, Float>>(oldestFirst.size)
        var ema = oldestFirst.first().weightKg.toDouble()
        out.add(oldestFirst.first() to ema.toFloat())

        for (i in 1 until oldestFirst.size) {
            val prev = oldestFirst[i - 1]
            val cur = oldestFirst[i]
            val gapDays = ((cur.timestampMs - prev.timestampMs) / 86_400_000.0).coerceIn(0.25, 30.0)
            val alphaEff = 1.0 - (1.0 - DAILY_EWMA_ALPHA).pow(gapDays)
            ema += alphaEff * (cur.weightKg.toDouble() - ema)
            out.add(cur to ema.toFloat())
        }
        return out
    }

    /**
     * Adaptive TDEE + Zero-Double-Counting NEAT + 7-Day Rolling Calorie Bank:
     * 1) Cold-start: Sedentary Base (BMR * 1.15) + real hardware steps (no double counting) + logged exercise.
     * 2) Calibrated (>=5 diet days & >=5 days weight span): solves true TDEE from Intake - (DeltaTrendKg * 7700 / days).
     * 3) Rolling 7-day bank spreads any oily canteen day gently across the rest of the week.
     */
    fun calculateAdaptiveEnergy(
        profile: UserProfile,
        today: TodaySummary,
        weightsNewestFirst: List<WeightEntry>,
        history14d: List<DailyHistoryPoint>,
    ): AdaptiveEnergySnapshot {
        val plan = calculatePlan(profile)
        val bmr = plan.bmrKcal
        val floorKcal = if (profile.isMale) 1350 else 1200

        // 1. Zero double-counting baseline: BMR*1.15 sitting base + max(real steps, activityLevel allowance) + net workouts
        val sedentaryBase = (bmr * 1.15f).roundToInt()
        val levelAllowance = (bmr * (profile.activityLevel.factor - 1.15f).coerceAtLeast(0f)).roundToInt()
        val neatSteps = (today.dailySteps - today.workoutSteps).coerceAtLeast(0L)
        val realStepKcal = (neatSteps * kcalPerStep(profile.currentWeightKg)).roundToInt()
        val effectiveWalkKcal = max(realStepKcal, levelAllowance)
        val measuredActivity = effectiveWalkKcal + today.workoutKcal
        val formulaTdee = (sedentaryBase + measuredActivity).coerceIn(sedentaryBase, (bmr * 2.15f).roundToInt())

        // 2. Adaptive TDEE calibration strictly over COMPLETED past days + time-aligned EWMA weight window
        val completedPastDays = history14d.filter { it.dateKey < today.dateKey && it.intakeKcal >= 400 }
        val ewmaSeries = computeGapAwareEwma(weightsNewestFirst)
        val oldestDietDate = completedPastDays.minOfOrNull { it.dateKey }
        val anchorStartDate = oldestDietDate?.let { shiftDateKey(it, -2) }
        val alignedWeights = if (anchorStartDate != null) {
            ewmaSeries.filter { (entry, _) -> entry.dateKey >= anchorStartDate && entry.dateKey < today.dateKey }
        } else {
            emptyList()
        }

        var effectiveTdee = formulaTdee
        var isAdaptive = false
        val calibrationLabel: String

        if (completedPastDays.size >= 5 && alignedWeights.size >= 2) {
            val newest = alignedWeights.last()
            val oldest = alignedWeights.first()
            val spanDays = ((newest.first.timestampMs - oldest.first.timestampMs) / 86_400_000f)
            if (spanDays >= 5f) {
                val avgIntake = completedPastDays.map { it.intakeKcal }.average().toFloat()
                val trendDeltaKg = newest.second - oldest.second
                val impliedTdee = avgIntake - (trendDeltaKg * KCAL_PER_KG_TISSUE / spanDays)
                val clampedImplied = impliedTdee.coerceIn(bmr * 1.05f, bmr * 2.15f)
                val confidence = ((completedPastDays.size - 3) / 14f).coerceIn(0.25f, 0.75f)
                effectiveTdee = (formulaTdee * (1f - confidence) + clampedImplied * confidence).roundToInt()
                isAdaptive = true
                calibrationLabel = if (completedPastDays.size >= 10) {
                    "已按历史趋势校准"
                } else {
                    "趋势校准中 (${completedPastDays.size}/10天)"
                }
            } else {
                calibrationLabel = "公式+步数 (${completedPastDays.size}天)"
            }
        } else {
            calibrationLabel = "公式+步数"
        }

        // 3. Rolling 7-Day Calorie Bank over completed past days
        val baseDailyTarget = (effectiveTdee - profile.dailyDeficitKcal).coerceAtLeast(floorKcal)
        val past6Days = history14d
            .filter { it.dateKey < today.dateKey && it.intakeKcal >= 300 }
            .take(6)

        val pastBankBalance = past6Days.sumOf { day ->
            val dayTarget = (sedentaryBase + levelAllowance + day.workoutKcal - profile.dailyDeficitKcal).coerceAtLeast(floorKcal)
            dayTarget - day.intakeKcal
        }
        val gentleTodayAdj = (pastBankBalance / 4f).roundToInt().coerceIn(-140, 140)
        val todayTarget = (baseDailyTarget + gentleTodayAdj).coerceAtLeast(floorKcal)
        val todayRemain = todayTarget - today.intakeKcal
        val weeklyNet = pastBankBalance + todayRemain

        val proteinTargetG = (profile.targetWeightKg.coerceIn(35f, 150f) * 1.5f).roundToInt().coerceIn(65, 200)
        val fatTargetG = ((todayTarget * 0.25f) / 9f).roundToInt().coerceAtLeast(35)
        val carbsTargetG = ((todayTarget - proteinTargetG * 4 - fatTargetG * 9).coerceAtLeast(200) / 4f).roundToInt()

        // Real-time calories burned up to this exact minute of the day (basal + steps + NET workouts)
        val calNow = Calendar.getInstance()
        val minsPassed = (calNow.get(Calendar.HOUR_OF_DAY) * 60 + calNow.get(Calendar.MINUTE)).coerceIn(1, 1440)
        val naturalBurnSoFar = (sedentaryBase * (minsPassed / 1440f)).roundToInt()
        val burnedSoFar = naturalBurnSoFar + realStepKcal + today.workoutKcal

        return AdaptiveEnergySnapshot(
            bmrKcal = bmr,
            sedentaryBaseKcal = sedentaryBase,
            measuredActivityKcal = measuredActivity,
            naturalBurnSoFarKcal = naturalBurnSoFar,
            stepBurnKcal = realStepKcal,
            workoutBurnKcal = today.workoutKcal,
            burnedSoFarKcal = burnedSoFar,
            effectiveTdeeKcal = effectiveTdee,
            calibrationLabel = calibrationLabel,
            isAdaptiveCalibrated = isAdaptive,
            loggedDaysCount = completedPastDays.size,
            todayTargetKcal = todayTarget,
            todayRemainingKcal = todayRemain,
            weeklyBankAdjustmentKcal = gentleTodayAdj,
            weeklyNetBalanceKcal = weeklyNet,
            proteinTargetG = proteinTargetG,
            fatTargetG = fatTargetG,
            carbsTargetG = carbsTargetG,
        )
    }

    /**
     * Keytel et al. (2005) gross heart-rate energy expenditure formula (kcal per second).
     */
    fun keytelKcalPerSec(hrBpm: Float, profile: UserProfile): Float {
        if (hrBpm < 45f) return 0f
        val kcalPerMin = if (profile.isMale) {
            (-55.0969f + 0.6309f * hrBpm + 0.1988f * profile.currentWeightKg + 0.2017f * profile.age) / 4.184f
        } else {
            (-20.4022f + 0.4472f * hrBpm - 0.1263f * profile.currentWeightKg + 0.074f * profile.age) / 4.184f
        }
        return max(0f, kcalPerMin / 60f)
    }

    /**
     * Net active expenditure (Keytel Gross EE minus BMR/sec) so workout activeKcal
     * never double-counts resting metabolism when summed with daily basal burn.
     */
    fun netActiveKcalPerSec(hrBpm: Float, profile: UserProfile): Float {
        val gross = keytelKcalPerSec(hrBpm, profile)
        val bmrPerSec = calculatePlan(profile).bmrKcal / 86_400f
        return max(0f, gross - bmrPerSec)
    }

    fun kcalPerStep(weightKg: Float): Float = 0.04f * (weightKg / 70f)

    private fun shiftDateKey(dateKey: String, deltaDays: Int): String {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = fmt.parse(dateKey) ?: return dateKey
            val cal = Calendar.getInstance().apply {
                time = parsed
                add(Calendar.DAY_OF_YEAR, deltaDays)
            }
            fmt.format(cal.time)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun hrZoneLabel(hrBpm: Float?, profile: UserProfile): String {
        if (hrBpm == null || hrBpm <= 0f) return "PPG预热中"
        val maxHr = (220 - profile.age).coerceIn(140, 210)
        val pct = hrBpm / maxHr
        return when {
            pct < 0.50f -> "静息恢复"
            pct < 0.60f -> "热身活动"
            pct <= 0.75f -> "燃脂黄金区"
            pct <= 0.85f -> "有氧强化"
            else -> "高强度无氧"
        }
    }

    fun classifySodium(sodiumMg: Float?, highThresholdMg: Int): SodiumGrade {
        if (sodiumMg == null) return SodiumGrade.UNKNOWN
        return when {
            sodiumMg <= 5f -> SodiumGrade.SODIUM_FREE
            sodiumMg <= 40f -> SodiumGrade.VERY_LOW
            sodiumMg <= 120f -> SodiumGrade.LOW
            sodiumMg < highThresholdMg -> SodiumGrade.MODERATE
            else -> SodiumGrade.HIGH
        }
    }

    fun sodiumVerdictText(foodName: String, sodiumMg: Float?, highThresholdMg: Int): String {
        val grade = classifySodium(sodiumMg, highThresholdMg)
        return when (grade) {
            SodiumGrade.UNKNOWN -> "《中国食物成分表》未测该项钠含量，请结合包装配料表判断。"
            SodiumGrade.SODIUM_FREE -> "非高钠！属国标「无钠」(≤5mg/100g)，减脂期放心吃。"
            SodiumGrade.VERY_LOW -> "非高钠！属国标「极低钠」(≤40mg/100g)，不易引起水肿。"
            SodiumGrade.LOW -> "非高钠！属国标「低钠」(≤120mg/100g)，日常食用较安全。"
            SodiumGrade.MODERATE -> "中等钠（121~${highThresholdMg - 1}mg/100g），食堂打菜少淋汤汁。"
            SodiumGrade.HIGH -> "高钠预警（≥${highThresholdMg}mg/100g）！每100g占全天上限约 ${((sodiumMg ?: 0f) / 20f).roundToInt()}%，易水肿涨秤。"
        }
    }

    /**
     * U.S. Navy Body Fat % estimation (Hodgdon & Beckett) — modeled after WeightTrack & Calog.
     * Requires only a simple tape measure (waist + neck, plus hip for females).
     */
    fun estimateNavyBodyFatPct(
        isMale: Boolean,
        heightCm: Int,
        waistCm: Float,
        neckCm: Float,
        hipCm: Float = 92f,
    ): Float {
        val h = heightCm.coerceIn(130, 220).toDouble()
        val w = waistCm.coerceIn(45f, 160f).toDouble()
        val n = neckCm.coerceIn(22f, 60f).toDouble()
        val hp = hipCm.coerceIn(60f, 165f).toDouble()
        val bf = if (isMale) {
            val diff = (w - n).coerceAtLeast(5.0)
            495.0 / (1.0324 - 0.19077 * log10(diff) + 0.15456 * log10(h)) - 450.0
        } else {
            val diff = (w + hp - n).coerceAtLeast(10.0)
            495.0 / (1.29579 - 0.35004 * log10(diff) + 0.22100 * log10(h)) - 450.0
        }
        return bf.toFloat().coerceIn(5.0f, 55.0f)
    }

    fun bodyFatGrade(isMale: Boolean, bfPct: Float): String {
        return if (isMale) {
            when {
                bfPct < 14f -> "精干线条"
                bfPct < 18f -> "健美紧致"
                bfPct < 22f -> "健康标准"
                bfPct < 26f -> "轻度偏高"
                else -> "体脂偏高(建议减脂)"
            }
        } else {
            when {
                bfPct < 21f -> "精干线条"
                bfPct < 25f -> "健美紧致"
                bfPct < 30f -> "健康标准"
                bfPct < 34f -> "轻度偏高"
                else -> "体脂偏高(建议减脂)"
            }
        }
    }

    fun waistHeightStatus(waistCm: Float, heightCm: Int): Pair<Float, String> {
        val ratio = waistCm / heightCm.coerceAtLeast(120).toFloat()
        val label = when {
            ratio < 0.43f -> "腰围偏细"
            ratio < 0.50f -> "健康腰围 (正常)"
            ratio < 0.55f -> "轻度小肚子 (控油)"
            else -> "腹型偏高 (重点减腰)"
        }
        return ratio to label
    }

    /**
     * Projected goal achievement date (modeled after WeightTrack milestone estimator).
     */
    fun projectedGoalDateText(profile: UserProfile, latestWeightKg: Float): String {
        val remainKg = latestWeightKg - profile.targetWeightKg
        if (remainKg <= 0.1f) return "已达成目标体重！"
        val deficit = profile.dailyDeficitKcal.coerceIn(150, 800)
        val days = ((remainKg * KCAL_PER_KG_TISSUE) / deficit).roundToInt().coerceIn(1, 730)
        val weeks = (days / 7f).roundToInt().coerceAtLeast(1)
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, days) }
        val ym = SimpleDateFormat("yyyy/MM", Locale.US).format(Date(cal.timeInMillis))
        return "预计${ym}达标·${weeks}周"
    }

    fun mealSlotBudget(dailyTargetKcal: Int, slot: MealSlot): Int {
        return (dailyTargetKcal * slot.budgetRatio).roundToInt().coerceAtLeast(100)
    }

    /**
     * Heart-Rate Zone calorie expenditure breakdown (Keytel 2005) personalized to user profile.
     * Lets users immediately see how heart rate directly multiplies calorie burn per minute.
     */
    data class HeartRateZoneInfo(
        val name: String,
        val lowHr: Int,
        val highHr: Int,
        val kcalPerMin: Float,
        val kcalPer30Min: Int,
        val isSweetSpot: Boolean,
        val tip: String,
    )

    data class HeartRateBurnReport(
        val hrBpm: Int,
        val minutes: Int,
        val zoneLabel: String,
        val kcalPerMin: Float,
        val totalKcal: Int,
        val restKcalSameTime: Int,
        val extraVsRestKcal: Int,
        val multiplierVsRest: Float,
        val fatGrams: Int,
        val riceBowls: Float,
    )

    fun computeHeartRateZones(profile: UserProfile): List<HeartRateZoneInfo> {
        val maxHr = (220 - profile.age).coerceIn(140, 210)
        val bmrPerMin = calculatePlan(profile).bmrKcal / 1440f
        fun rateFor(hr: Int): Float = max(bmrPerMin, keytelKcalPerSec(hr.toFloat(), profile) * 60f)

        val z1Hi = (maxHr * 0.50f).roundToInt()
        val z2Hi = (maxHr * 0.60f).roundToInt()
        val z3Hi = (maxHr * 0.75f).roundToInt()
        val z4Hi = (maxHr * 0.85f).roundToInt()

        val defs = listOf(
            Triple("静息 / 上课", 55 to z1Hi, "基础代谢为主，燃脂很慢"),
            Triple("热身 / 校园散步", z1Hi to z2Hi, "适合饭后消食、稳血糖"),
            Triple("燃脂黄金区 ★", z2Hi to z3Hi, "脂肪供能比例高，能坚持久"),
            Triple("有氧强化跑", z3Hi to z4Hi, "每分钟耗卡高，提心肺"),
            Triple("高强度冲刺", z4Hi to maxHr, "单位时间耗卡最高，别硬撑"),
        )
        return defs.mapIndexed { idx, (name, range, tip) ->
            val mid = (range.first + range.second) / 2
            val perMin = rateFor(mid)
            HeartRateZoneInfo(
                name = name,
                lowHr = range.first,
                highHr = range.second,
                kcalPerMin = perMin,
                kcalPer30Min = (perMin * 30f).roundToInt(),
                isSweetSpot = idx == 2,
                tip = tip,
            )
        }
    }

    fun analyzeHeartRateBurn(hrBpm: Int, minutes: Int, profile: UserProfile): HeartRateBurnReport {
        val cleanHr = hrBpm.coerceIn(50, 200)
        val cleanMin = minutes.coerceIn(5, 180)
        val bmrPerMin = calculatePlan(profile).bmrKcal / 1440f
        val perMin = max(bmrPerMin, keytelKcalPerSec(cleanHr.toFloat(), profile) * 60f)
        val total = (perMin * cleanMin).roundToInt()
        val restSame = (bmrPerMin * cleanMin).roundToInt()
        val extra = (total - restSame).coerceAtLeast(0)
        val mult = (perMin / bmrPerMin.coerceAtLeast(0.5f)).coerceAtLeast(1.0f)
        return HeartRateBurnReport(
            hrBpm = cleanHr,
            minutes = cleanMin,
            zoneLabel = hrZoneLabel(cleanHr.toFloat(), profile),
            kcalPerMin = perMin,
            totalKcal = total,
            restKcalSameTime = restSame,
            extraVsRestKcal = extra,
            multiplierVsRest = mult,
            // Energy-deficit equivalent based on NET extra burn above resting (not claiming 100% fat oxidation)
            fatGrams = (extra / 7.7f).roundToInt(),
            riceBowls = total / 232f,
        )
    }
}
