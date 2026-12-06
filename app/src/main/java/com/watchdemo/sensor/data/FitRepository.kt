package com.watchdemo.sensor.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * Single source of truth for all offline persistence & bundled nutrition queries.
 * All SQLite operations execute on a dedicated single-thread IO executor so the
 * watch UI thread stays locked at 60fps.
 */
class FitRepository private constructor(context: Context) {

    companion object {
        @Volatile
        private var instance: FitRepository? = null

        fun getInstance(context: Context): FitRepository {
            return instance ?: synchronized(this) {
                instance ?: FitRepository(context.applicationContext).also { instance = it }
            }
        }

        fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun yesterdayDateKey(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() - 86_400_000L))
    }

    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val userDb = UserFitDatabase(context)
    private val nutritionDb = NutritionDatabase(context)

    private val _profile = MutableStateFlow(UserProfile())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _weights = MutableStateFlow<List<WeightEntry>>(emptyList())
    val weights: StateFlow<List<WeightEntry>> = _weights.asStateFlow()

    private val _todaySummary = MutableStateFlow(TodaySummary(dateKey = todayDateKey()))
    val todaySummary: StateFlow<TodaySummary> = _todaySummary.asStateFlow()

    private val _recentWorkouts = MutableStateFlow<List<WorkoutSession>>(emptyList())
    val recentWorkouts: StateFlow<List<WorkoutSession>> = _recentWorkouts.asStateFlow()

    private val _checklist = MutableStateFlow(DailyChecklist(dateKey = todayDateKey()))
    val checklist: StateFlow<DailyChecklist> = _checklist.asStateFlow()

    private val _categories = MutableStateFlow<List<String>>(emptyList())
    val categories: StateFlow<List<String>> = _categories.asStateFlow()

    private val _dbStats = MutableStateFlow(0 to 0) // (foodsCount, barcodesCount)
    val dbStats: StateFlow<Pair<Int, Int>> = _dbStats.asStateFlow()

    private val _fasting = MutableStateFlow(FastingState())
    val fasting: StateFlow<FastingState> = _fasting.asStateFlow()

    private val _yesterdaySodiumMg = MutableStateFlow(0)
    val yesterdaySodiumMg: StateFlow<Int> = _yesterdaySodiumMg.asStateFlow()

    private val _restingHrs = MutableStateFlow<List<RestingHrEntry>>(emptyList())
    val restingHrs: StateFlow<List<RestingHrEntry>> = _restingHrs.asStateFlow()

    private val _history14d = MutableStateFlow<List<DailyHistoryPoint>>(emptyList())
    val history14d: StateFlow<List<DailyHistoryPoint>> = _history14d.asStateFlow()

    init {
        reloadAll()
    }

    fun reloadAll() {
        ioExecutor.execute {
            val today = todayDateKey()
            val p = userDb.loadProfile()
            val w = userDb.getRecentWeights(30)
            val syncedProfile = if (w.isNotEmpty() && w.first().weightKg != p.currentWeightKg) {
                p.copy(currentWeightKg = w.first().weightKg).also { userDb.saveProfile(it) }
            } else {
                p
            }
            _profile.value = syncedProfile
            _weights.value = w
            _recentWorkouts.value = userDb.getRecentWorkouts(12)
            refreshTodayLocked(today)
            _checklist.value = userDb.loadChecklist(today)
            _fasting.value = userDb.loadFastingState()
            val yest = yesterdayDateKey()
            _yesterdaySodiumMg.value = userDb.getSodiumForDate(yest)
            _restingHrs.value = userDb.getRecentRestingHrs(14)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            _categories.value = nutritionDb.getCategories()
            _dbStats.value = nutritionDb.getCounts()
        }
    }

    fun onHardwareStepCounter(bootCounter: Long) {
        if (bootCounter < 0L) return
        ioExecutor.execute {
            val today = todayDateKey()
            userDb.recordHardwareStepCounter(today, yesterdayDateKey(), bootCounter)
            refreshTodayLocked(today)
        }
    }

    fun recordRestingHr(bpm: Int) {
        val clean = bpm.coerceIn(35, 210)
        ioExecutor.execute {
            val today = todayDateKey()
            userDb.insertRestingHr(today, System.currentTimeMillis(), clean)
            _restingHrs.value = userDb.getRecentRestingHrs(14)
        }
    }

    fun addWater(deltaMl: Int) {
        ioExecutor.execute {
            val today = todayDateKey()
            val cur = userDb.getWaterMl(today)
            val next = (cur + deltaMl).coerceIn(0, 6000)
            userDb.setWaterMl(today, next)
            refreshTodayLocked(today)
        }
    }

    fun addQuickMeal(meal: QuickMealPreset) {
        addCanteenMeal(meal, CanteenOilMode.NORMAL)
    }

    fun addCanteenMeal(meal: QuickMealPreset, mode: CanteenOilMode) {
        val adj = FatLossCoach.applyCanteenModifier(meal, mode)
        val entry = DietLogEntry(
            id = 0,
            dateKey = todayDateKey(),
            timestampMs = System.currentTimeMillis(),
            name = adj.title,
            grams = adj.grams,
            kcal = adj.kcal,
            protein = adj.protein,
            fat = adj.fat,
            carbs = adj.carbs,
            sodiumMg = adj.sodiumMg,
            barcode = null,
        )
        ioExecutor.execute {
            userDb.insertDietLog(entry)
            refreshTodayLocked(entry.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
        }
    }

    fun addCanteenCombo(combo: CanteenCombo) {
        val entry = DietLogEntry(
            id = 0,
            dateKey = todayDateKey(),
            timestampMs = System.currentTimeMillis(),
            name = combo.title,
            grams = 350,
            kcal = combo.kcal,
            protein = combo.protein,
            fat = combo.fat,
            carbs = combo.carbs,
            sodiumMg = combo.sodiumMg,
            barcode = null,
        )
        ioExecutor.execute {
            userDb.insertDietLog(entry)
            refreshTodayLocked(entry.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
        }
    }

    fun logMicroWorkout(routine: MicroWorkoutRoutine) {
        val session = WorkoutSession(
            id = 0,
            dateKey = todayDateKey(),
            startMs = System.currentTimeMillis(),
            durationSec = routine.totalSec.toLong(),
            avgHr = 0,
            maxHr = 0,
            steps = (routine.totalSec * 2L),
            activeKcal = routine.estKcal,
        )
        saveWorkoutSession(session)
    }

    fun addManualKcal(label: String, kcal: Int) {
        val clean = kcal.coerceIn(1, 5000)
        val entry = DietLogEntry(
            id = 0,
            dateKey = todayDateKey(),
            timestampMs = System.currentTimeMillis(),
            name = label,
            grams = 100,
            kcal = clean,
            protein = 0f,
            fat = 0f,
            carbs = 0f,
            sodiumMg = 0,
            barcode = null,
        )
        ioExecutor.execute {
            userDb.insertDietLog(entry)
            refreshTodayLocked(entry.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
        }
    }

    fun logQuickActivity(preset: QuickActivityPreset) {
        val today = todayDateKey()
        val session = WorkoutSession(
            id = 0,
            dateKey = today,
            startMs = System.currentTimeMillis(),
            durationSec = preset.minutes * 60L,
            avgHr = 0,
            maxHr = 0,
            steps = preset.stepsEst,
            activeKcal = preset.kcal,
        )
        saveWorkoutSession(session)
    }

    fun adjustDailyStepsManual(deltaSteps: Long) {
        ioExecutor.execute {
            val today = todayDateKey()
            userDb.adjustDailyStepsManual(today, deltaSteps)
            refreshTodayLocked(today)
        }
    }

    fun startFasting(targetHours: Int) {
        val st = FastingState(isFasting = true, startMs = System.currentTimeMillis(), targetHours = targetHours)
        _fasting.value = st
        ioExecutor.execute { userDb.saveFastingState(st) }
    }

    fun stopFasting() {
        val st = _fasting.value.copy(isFasting = false)
        _fasting.value = st
        ioExecutor.execute { userDb.saveFastingState(st) }
    }

    fun setFastingTargetHours(hours: Int) {
        val st = _fasting.value.copy(targetHours = hours.coerceIn(12, 20))
        _fasting.value = st
        ioExecutor.execute { userDb.saveFastingState(st) }
    }

    fun updateProfile(newProfile: UserProfile) {
        _profile.value = newProfile
        ioExecutor.execute {
            userDb.saveProfile(newProfile)
        }
    }

    fun recordWeight(weightKg: Float) {
        val rounded = (weightKg * 10f).roundToInt() / 10f
        ioExecutor.execute {
            val today = todayDateKey()
            userDb.insertWeight(today, System.currentTimeMillis(), rounded)
            val updatedProfile = _profile.value.copy(currentWeightKg = rounded)
            userDb.saveProfile(updatedProfile)
            _profile.value = updatedProfile
            _weights.value = userDb.getRecentWeights(30)

            val chk = userDb.loadChecklist(today).copy(weighed = true)
            userDb.saveChecklist(chk)
            _checklist.value = chk
        }
    }

    fun deleteWeight(id: Long) {
        ioExecutor.execute {
            userDb.deleteWeight(id)
            val list = userDb.getRecentWeights(30)
            _weights.value = list
            if (list.isNotEmpty()) {
                val updatedProfile = _profile.value.copy(currentWeightKg = list.first().weightKg)
                userDb.saveProfile(updatedProfile)
                _profile.value = updatedProfile
            }
        }
    }

    fun addDietFromFood(food: FoodItem, grams: Int) {
        val factor = grams / 100f
        val entry = DietLogEntry(
            id = 0,
            dateKey = todayDateKey(),
            timestampMs = System.currentTimeMillis(),
            name = food.name,
            grams = grams,
            kcal = (food.kcal * factor).roundToInt(),
            protein = (food.protein * factor * 10f).roundToInt() / 10f,
            fat = (food.fat * factor * 10f).roundToInt() / 10f,
            carbs = (food.carbs * factor * 10f).roundToInt() / 10f,
            sodiumMg = ((food.sodiumMg ?: 0f) * factor).roundToInt(),
            barcode = null,
        )
        ioExecutor.execute {
            userDb.insertDietLog(entry)
            refreshTodayLocked(entry.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
        }
    }

    fun addDietFromBarcode(product: BarcodeProduct, grams: Int) {
        val factor = grams / 100f
        val entry = DietLogEntry(
            id = 0,
            dateKey = todayDateKey(),
            timestampMs = System.currentTimeMillis(),
            name = product.name,
            grams = grams,
            kcal = (product.kcal * factor).roundToInt(),
            protein = (product.protein * factor * 10f).roundToInt() / 10f,
            fat = (product.fat * factor * 10f).roundToInt() / 10f,
            carbs = (product.carbs * factor * 10f).roundToInt() / 10f,
            sodiumMg = ((product.sodiumMg ?: 0f) * factor).roundToInt(),
            barcode = product.barcode,
        )
        ioExecutor.execute {
            userDb.insertDietLog(entry)
            refreshTodayLocked(entry.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
        }
    }

    fun deleteDietLog(id: Long) {
        ioExecutor.execute {
            userDb.deleteDietLog(id)
            refreshTodayLocked(todayDateKey())
            _history14d.value = userDb.getDailyHistoryLastDays(14)
        }
    }

    fun saveWorkoutSession(session: WorkoutSession) {
        ioExecutor.execute {
            userDb.insertWorkout(session)
            _recentWorkouts.value = userDb.getRecentWorkouts(12)
            refreshTodayLocked(session.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            val chk = userDb.loadChecklist(session.dateKey).copy(workedOut = true)
            userDb.saveChecklist(chk)
            _checklist.value = chk
        }
    }

    fun toggleChecklist(transform: (DailyChecklist) -> DailyChecklist) {
        val updated = transform(_checklist.value.copy(dateKey = todayDateKey()))
        _checklist.value = updated
        ioExecutor.execute {
            userDb.saveChecklist(updated)
        }
    }

    fun saveCustomBarcode(product: BarcodeProduct, onDone: () -> Unit = {}) {
        ioExecutor.execute {
            userDb.saveCustomBarcode(product.copy(isCustom = true))
            onDone()
        }
    }

    fun queryFoodsAsync(
        query: String,
        category: String?,
        filterMode: String,
        onResult: (List<FoodItem>) -> Unit,
    ) {
        val threshold = _profile.value.highSodiumThresholdMg
        ioExecutor.execute {
            val res = nutritionDb.searchFoods(
                query = query,
                category = category,
                filterMode = filterMode,
                highSodiumThreshold = threshold,
                limit = 45,
            )
            onResult(res)
        }
    }

    fun queryBarcodesAsync(
        digits: String,
        onResult: (List<BarcodeProduct>) -> Unit,
    ) {
        ioExecutor.execute {
            val custom = userDb.searchCustomBarcodes(digits)
            val bundled = nutritionDb.searchBarcodes(digits, limit = 18)
            val seen = HashSet<String>(custom.size + bundled.size)
            val merged = mutableListOf<BarcodeProduct>()
            for (c in custom) {
                if (seen.add(c.barcode)) merged.add(c)
            }
            for (b in bundled) {
                if (seen.add(b.barcode)) merged.add(b)
            }
            onResult(merged.take(20))
        }
    }

    private fun refreshTodayLocked(dateKey: String) {
        val diets = userDb.getDietLogsForDate(dateKey)
        val workouts = userDb.getWorkoutsForDate(dateKey)
        val water = userDb.getWaterMl(dateKey)
        val workoutSteps = workouts.sumOf { it.steps }
        val dailySteps = maxOf(userDb.getDailySteps(dateKey), workoutSteps)
        val neatSteps = (dailySteps - workoutSteps).coerceAtLeast(0L)
        val weightKg = _profile.value.currentWeightKg
        val neatKcal = (neatSteps * FatLossMath.kcalPerStep(weightKg)).roundToInt()
        val bonusNeatKcal = ((neatSteps - 4000L).coerceAtLeast(0L) * FatLossMath.kcalPerStep(weightKg)).roundToInt()
        _todaySummary.value = TodaySummary(
            dateKey = dateKey,
            intakeKcal = diets.sumOf { it.kcal },
            intakeProtein = diets.sumOf { it.protein.toDouble() }.toFloat(),
            intakeCarbs = diets.sumOf { it.carbs.toDouble() }.toFloat(),
            intakeFat = diets.sumOf { it.fat.toDouble() }.toFloat(),
            intakeSodiumMg = diets.sumOf { it.sodiumMg },
            waterMl = water,
            dailySteps = dailySteps,
            neatKcal = neatKcal,
            bonusNeatKcal = bonusNeatKcal,
            workoutKcal = workouts.sumOf { it.activeKcal },
            workoutSteps = workoutSteps,
            workoutMinutes = (workouts.sumOf { it.durationSec } / 60L).toInt(),
            dietLogs = diets,
            workouts = workouts,
        )
    }
}
