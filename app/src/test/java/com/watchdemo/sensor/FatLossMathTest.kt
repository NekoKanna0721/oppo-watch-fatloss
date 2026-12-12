package com.watchdemo.sensor

import com.watchdemo.sensor.data.ActivityLevel
import com.watchdemo.sensor.data.CanteenOilMode
import com.watchdemo.sensor.data.DailyHistoryPoint
import com.watchdemo.sensor.data.FatLossCoach
import com.watchdemo.sensor.data.FatLossMath
import com.watchdemo.sensor.data.QuickMealPreset
import com.watchdemo.sensor.data.TodaySummary
import com.watchdemo.sensor.data.TrafficLight
import com.watchdemo.sensor.data.UserProfile
import com.watchdemo.sensor.data.WeightEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FatLossMathTest {

    private val baseProfile = UserProfile(
        isMale = true,
        age = 20,
        heightCm = 175,
        currentWeightKg = 72.0f,
        targetWeightKg = 65.0f,
        dailyDeficitKcal = 400,
        activityLevel = ActivityLevel.LIGHT,
    )

    @Test
    fun adaptiveEnergy_honorsAllFourActivityLevels() {
        val today = TodaySummary(dateKey = "2026-12-12", dailySteps = 0L)
        val targets = ActivityLevel.entries.map { level ->
            FatLossMath.calculateAdaptiveEnergy(
                profile = baseProfile.copy(activityLevel = level),
                today = today,
                weightsNewestFirst = emptyList(),
                history14d = emptyList(),
            ).todayTargetKcal
        }
        assertTrue("Expected strictly increasing target across SEDENTARY < LIGHT < MODERATE < ACTIVE, got $targets",
            targets[0] < targets[1] && targets[1] < targets[2] && targets[2] < targets[3])
    }

    @Test
    fun adaptiveEnergy_excludesIncompleteTodayFromCalibration() {
        val dayMs = 86_400_000L
        val baseMs = 1_765_000_000_000L
        val weights = listOf(
            WeightEntry(4, "2026-12-11", baseMs + 6 * dayMs, 71.4f),
            WeightEntry(3, "2026-12-09", baseMs + 4 * dayMs, 71.6f),
            WeightEntry(2, "2026-12-07", baseMs + 2 * dayMs, 71.8f),
            WeightEntry(1, "2026-12-05", baseMs, 72.0f),
        )
        val pastHistory = listOf(
            DailyHistoryPoint("2026-12-11", 1700, 0),
            DailyHistoryPoint("2026-12-10", 1720, 0),
            DailyHistoryPoint("2026-12-09", 1680, 0),
            DailyHistoryPoint("2026-12-08", 1710, 0),
            DailyHistoryPoint("2026-12-07", 1690, 0),
            DailyHistoryPoint("2026-12-06", 1700, 0),
        )

        val morning = FatLossMath.calculateAdaptiveEnergy(
            profile = baseProfile,
            today = TodaySummary(dateKey = "2026-12-12", intakeKcal = 420),
            weightsNewestFirst = weights,
            history14d = listOf(DailyHistoryPoint("2026-12-12", 420, 0)) + pastHistory,
        )
        val night = FatLossMath.calculateAdaptiveEnergy(
            profile = baseProfile,
            today = TodaySummary(dateKey = "2026-12-12", intakeKcal = 1750),
            weightsNewestFirst = weights,
            history14d = listOf(DailyHistoryPoint("2026-12-12", 1750, 0)) + pastHistory,
        )

        assertTrue("Should calibrate using 6 complete past days", morning.isAdaptiveCalibrated)
        assertEquals("Incomplete today intake must not alter calibrated TDEE", morning.effectiveTdeeKcal, night.effectiveTdeeKcal)
        assertEquals("Logged past day count must exclude today", 6, morning.loggedDaysCount)
    }

    @Test
    fun adaptiveEnergy_requiresAlignedWeightSpan() {
        val dayMs = 86_400_000L
        val oldMs = 1_750_000_000_000L
        // Weights are months older than the recent 6-day diet window -> must NOT falsely calibrate
        val oldWeights = listOf(
            WeightEntry(2, "2026-09-10", oldMs + 10 * dayMs, 73.0f),
            WeightEntry(1, "2026-09-01", oldMs, 74.0f),
        )
        val recentHistory = (6..11).map { d ->
            DailyHistoryPoint("2026-12-%02d".format(d), 1700, 0)
        }
        val res = FatLossMath.calculateAdaptiveEnergy(
            profile = baseProfile,
            today = TodaySummary(dateKey = "2026-12-12"),
            weightsNewestFirst = oldWeights,
            history14d = recentHistory,
        )
        assertFalse("Weights outside the diet history window must not trigger adaptive TDEE", res.isAdaptiveCalibrated)
    }

    @Test
    fun netActiveKcalPerSec_subtractsBmrToAvoidDoubleCounting() {
        val gross = FatLossMath.keytelKcalPerSec(140f, baseProfile)
        val net = FatLossMath.netActiveKcalPerSec(140f, baseProfile)
        val bmrPerSec = FatLossMath.calculatePlan(baseProfile).bmrKcal / 86_400f

        assertTrue("Gross expenditure at 140 BPM must be positive", gross > bmrPerSec)
        assertEquals(gross - bmrPerSec, net, 0.0001f)
        assertTrue("Resting HR net active burn must be near zero", FatLossMath.netActiveKcalPerSec(55f, baseProfile) < 0.03f)
    }

    @Test
    fun gapAwareEwma_dampensSingleDayWaterSpike() {
        val dayMs = 86_400_000L
        val t0 = 1_765_000_000_000L
        val weights = listOf(
            WeightEntry(3, "2026-12-03", t0 + 2 * dayMs, 73.2f), // salty-meal +1.2kg spike
            WeightEntry(2, "2026-12-02", t0 + 1 * dayMs, 72.0f),
            WeightEntry(1, "2026-12-01", t0, 72.0f),
        )
        val ewma = FatLossMath.computeGapAwareEwma(weights)
        val latestTrend = ewma.last().second
        assertTrue("EWMA should dampen +1.2kg spike to < 72.3kg, got $latestTrend", latestTrend in 72.05f..72.25f)
    }

    @Test
    fun canteenModifiers_scalePortionsAccurately() {
        val dish = QuickMealPreset("番茄炒蛋", "食堂荤菜", 200, 240, 12f, 16f, 10f, 600, TrafficLight.YELLOW, canRinseOil = true)
        val half = FatLossCoach.applyCanteenModifier(dish, CanteenOilMode.HALF_PORTION)
        val large = FatLossCoach.applyCanteenModifier(dish, CanteenOilMode.LARGE_PORTION)
        val rinse = FatLossCoach.applyCanteenModifier(dish, CanteenOilMode.RINSE_OIL)

        assertEquals(120, half.kcal)
        assertEquals(360, large.kcal)
        assertEquals(192, rinse.kcal)
        assertEquals(420, rinse.sodiumMg)
    }
}
