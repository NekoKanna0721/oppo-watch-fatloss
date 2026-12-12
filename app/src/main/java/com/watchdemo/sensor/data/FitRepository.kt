package com.watchdemo.sensor.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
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
    private val mainHandler = Handler(Looper.getMainLooper())
    private val foodQuerySeq = AtomicInteger(0)
    private val barcodeQuerySeq = AtomicInteger(0)
    private val userDb = UserFitDatabase(context)
    private val nutritionDb = NutritionDatabase(context)

    private inline fun postMain(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post { block() }
        }
    }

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

    private val _yesterdaySodiumMg = MutableStateFlow(0)
    val yesterdaySodiumMg: StateFlow<Int> = _yesterdaySodiumMg.asStateFlow()

    private val _restingHrs = MutableStateFlow<List<RestingHrEntry>>(emptyList())
    val restingHrs: StateFlow<List<RestingHrEntry>> = _restingHrs.asStateFlow()

    private val _history14d = MutableStateFlow<List<DailyHistoryPoint>>(emptyList())
    val history14d: StateFlow<List<DailyHistoryPoint>> = _history14d.asStateFlow()

    private val _favorites = MutableStateFlow<List<FavoriteMeal>>(emptyList())
    val favorites: StateFlow<List<FavoriteMeal>> = _favorites.asStateFlow()

    private val _recentMeals = MutableStateFlow<List<FavoriteMeal>>(emptyList())
    val recentMeals: StateFlow<List<FavoriteMeal>> = _recentMeals.asStateFlow()

    private val _bodyMetrics = MutableStateFlow<List<BodyMetricEntry>>(emptyList())
    val bodyMetrics: StateFlow<List<BodyMetricEntry>> = _bodyMetrics.asStateFlow()

    private val _streakDays = MutableStateFlow(0)
    val streakDays: StateFlow<Int> = _streakDays.asStateFlow()

    private val _yesterdayDietCount = MutableStateFlow(0)
    val yesterdayDietCount: StateFlow<Int> = _yesterdayDietCount.asStateFlow()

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
            val yest = yesterdayDateKey()
            _yesterdaySodiumMg.value = userDb.getSodiumForDate(yest)
            _yesterdayDietCount.value = userDb.getDietLogsForDate(yest).size
            _restingHrs.value = userDb.getRecentRestingHrs(14)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            _favorites.value = userDb.getFavoriteMeals(30)
            _recentMeals.value = userDb.getRecentUniqueMeals(12)
            _bodyMetrics.value = userDb.getRecentBodyMetrics(20)
            _streakDays.value = computeStreakLocked()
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
            _streakDays.value = computeStreakLocked()
        }
    }

    fun addQuickMeal(meal: QuickMealPreset, slot: MealSlot = MealSlot.currentByClock()) {
        addCanteenMeal(meal, CanteenOilMode.NORMAL, slot)
    }

    fun addCanteenMeal(
        meal: QuickMealPreset,
        mode: CanteenOilMode,
        slot: MealSlot = MealSlot.currentByClock(),
    ) {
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
            mealSlot = slot,
        )
        ioExecutor.execute {
            userDb.insertDietLog(entry)
            refreshTodayLocked(entry.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            _recentMeals.value = userDb.getRecentUniqueMeals(12)
            _streakDays.value = computeStreakLocked()
        }
    }

    fun addCustomTrayMeal(
        title: String,
        kcal: Int,
        protein: Float,
        fat: Float,
        carbs: Float,
        sodiumMg: Int,
        slot: MealSlot = MealSlot.currentByClock(),
    ) {
        val entry = DietLogEntry(
            id = 0,
            dateKey = todayDateKey(),
            timestampMs = System.currentTimeMillis(),
            name = title,
            grams = 380,
            kcal = kcal.coerceIn(10, 3500),
            protein = protein,
            fat = fat,
            carbs = carbs,
            sodiumMg = sodiumMg,
            barcode = null,
            mealSlot = slot,
        )
        ioExecutor.execute {
            userDb.insertDietLog(entry)
            refreshTodayLocked(entry.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            _recentMeals.value = userDb.getRecentUniqueMeals(12)
            _streakDays.value = computeStreakLocked()
        }
    }

    fun undoLastDietLog(onDone: (String?) -> Unit = {}) {
        ioExecutor.execute {
            val today = todayDateKey()
            val removed = userDb.deleteLatestDietLogForDate(today)
            refreshTodayLocked(today)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            _recentMeals.value = userDb.getRecentUniqueMeals(12)
            _streakDays.value = computeStreakLocked()
            postMain { onDone(removed) }
        }
    }

    fun addCanteenCombo(combo: CanteenCombo) {
        val slot = when (combo.slot) {
            "早饭" -> MealSlot.BREAKFAST
            "午饭" -> MealSlot.LUNCH
            "晚饭" -> MealSlot.DINNER
            "外食" -> MealSlot.currentByClock()
            else -> MealSlot.SNACK
        }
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
            mealSlot = slot,
        )
        ioExecutor.execute {
            userDb.insertDietLog(entry)
            refreshTodayLocked(entry.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            _recentMeals.value = userDb.getRecentUniqueMeals(12)
            _streakDays.value = computeStreakLocked()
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
            steps = 0L, // Do not fabricate steps that would subtract from real hardware NEAT
            activeKcal = routine.estKcal,
        )
        saveWorkoutSession(session)
    }

    fun addManualKcal(label: String, kcal: Int, slot: MealSlot = MealSlot.currentByClock()) {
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
            mealSlot = slot,
        )
        ioExecutor.execute {
            userDb.insertDietLog(entry)
            refreshTodayLocked(entry.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            _recentMeals.value = userDb.getRecentUniqueMeals(12)
            _streakDays.value = computeStreakLocked()
        }
    }

    fun toggleFavoritePreset(meal: QuickMealPreset, slot: MealSlot = MealSlot.currentByClock()) {
        ioExecutor.execute {
            val existing = userDb.getFavoriteMeals(50).firstOrNull { it.title == meal.title }
            if (existing != null) {
                userDb.deleteFavoriteMeal(existing.id)
            } else {
                userDb.upsertFavoriteMeal(
                    FavoriteMeal(
                        id = 0,
                        title = meal.title,
                        grams = meal.grams,
                        kcal = meal.kcal,
                        protein = meal.protein,
                        fat = meal.fat,
                        carbs = meal.carbs,
                        sodiumMg = meal.sodiumMg,
                        defaultSlot = slot,
                        useCount = 1,
                    )
                )
            }
            _favorites.value = userDb.getFavoriteMeals(30)
        }
    }

    fun saveDietLogAsFavorite(log: DietLogEntry) {
        ioExecutor.execute {
            userDb.upsertFavoriteMeal(
                FavoriteMeal(
                    id = 0,
                    title = log.name,
                    grams = log.grams,
                    kcal = log.kcal,
                    protein = log.protein,
                    fat = log.fat,
                    carbs = log.carbs,
                    sodiumMg = log.sodiumMg,
                    defaultSlot = log.mealSlot,
                    useCount = 1,
                )
            )
            _favorites.value = userDb.getFavoriteMeals(30)
        }
    }

    fun logFavoriteMeal(fav: FavoriteMeal, slot: MealSlot = MealSlot.currentByClock()) {
        val entry = DietLogEntry(
            id = 0,
            dateKey = todayDateKey(),
            timestampMs = System.currentTimeMillis(),
            name = fav.title,
            grams = fav.grams,
            kcal = fav.kcal,
            protein = fav.protein,
            fat = fav.fat,
            carbs = fav.carbs,
            sodiumMg = fav.sodiumMg,
            barcode = null,
            mealSlot = slot,
        )
        ioExecutor.execute {
            userDb.insertDietLog(entry)
            userDb.upsertFavoriteMeal(fav)
            _favorites.value = userDb.getFavoriteMeals(30)
            refreshTodayLocked(entry.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            _streakDays.value = computeStreakLocked()
        }
    }

    fun deleteFavorite(id: Long) {
        ioExecutor.execute {
            userDb.deleteFavoriteMeal(id)
            _favorites.value = userDb.getFavoriteMeals(30)
        }
    }

    fun copyYesterdayMealsToToday(onResult: (Int) -> Unit = {}) {
        ioExecutor.execute {
            val today = todayDateKey()
            val yest = yesterdayDateKey()
            val copied = userDb.copyDietLogsToDate(yest, today)
            if (copied > 0) {
                refreshTodayLocked(today)
                _history14d.value = userDb.getDailyHistoryLastDays(14)
                _streakDays.value = computeStreakLocked()
            }
            postMain { onResult(copied) }
        }
    }

    fun loadDietLogsForDate(dateKey: String, onResult: (List<DietLogEntry>) -> Unit) {
        ioExecutor.execute {
            val logs = userDb.getDietLogsForDate(dateKey)
            postMain { onResult(logs) }
        }
    }

    fun deleteDietLogOnDate(id: Long, dateKey: String, onDone: (List<DietLogEntry>) -> Unit = {}) {
        ioExecutor.execute {
            userDb.deleteDietLog(id)
            val today = todayDateKey()
            if (dateKey == today) {
                refreshTodayLocked(today)
            }
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            _recentMeals.value = userDb.getRecentUniqueMeals(12)
            _streakDays.value = computeStreakLocked()
            val updated = userDb.getDietLogsForDate(dateKey)
            postMain { onDone(updated) }
        }
    }

    fun relogMealToToday(src: DietLogEntry) {
        val entry = src.copy(
            id = 0,
            dateKey = todayDateKey(),
            timestampMs = System.currentTimeMillis(),
        )
        ioExecutor.execute {
            userDb.insertDietLog(entry)
            refreshTodayLocked(entry.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            _recentMeals.value = userDb.getRecentUniqueMeals(12)
            _streakDays.value = computeStreakLocked()
        }
    }

    fun recordBodyMetric(waistCm: Float, neckCm: Float, hipCm: Float) {
        val p = _profile.value
        val bf = FatLossMath.estimateNavyBodyFatPct(
            isMale = p.isMale,
            heightCm = p.heightCm,
            waistCm = waistCm,
            neckCm = neckCm,
            hipCm = hipCm,
        )
        val entry = BodyMetricEntry(
            id = 0,
            dateKey = todayDateKey(),
            timestampMs = System.currentTimeMillis(),
            waistCm = (waistCm * 10f).roundToInt() / 10f,
            neckCm = (neckCm * 10f).roundToInt() / 10f,
            hipCm = (hipCm * 10f).roundToInt() / 10f,
            bodyFatPct = (bf * 10f).roundToInt() / 10f,
        )
        ioExecutor.execute {
            userDb.insertBodyMetric(entry)
            _bodyMetrics.value = userDb.getRecentBodyMetrics(20)
        }
    }

    fun deleteBodyMetric(id: Long) {
        ioExecutor.execute {
            userDb.deleteBodyMetric(id)
            _bodyMetrics.value = userDb.getRecentBodyMetrics(20)
        }
    }

    fun logHeartRateSimulatedWorkout(hrBpm: Int, minutes: Int, netActiveKcal: Int) {
        val session = WorkoutSession(
            id = 0,
            dateKey = todayDateKey(),
            startMs = System.currentTimeMillis(),
            durationSec = minutes * 60L,
            avgHr = hrBpm,
            maxHr = (hrBpm + 8).coerceAtMost(200),
            steps = 0L, // Simulated session does not overlap hardware step counter
            activeKcal = netActiveKcal.coerceAtLeast(1),
        )
        saveWorkoutSession(session)
    }

    /**
     * Full-database offline JSON backup (all 11 SQLite tables, schemaVersion = 2).
     */
    fun exportOfflineBackupJson(context: Context, onResult: (String) -> Unit) {
        val appCtx = context.applicationContext
        ioExecutor.execute {
            try {
                val root = userDb.exportFullTablesJson()
                root.put("exportedAt", SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
                val jsonText = root.toString(2)

                val dir = appCtx.getExternalFilesDir(null) ?: appCtx.filesDir
                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                val stampedFile = File(dir, "qingzhi_backup_v2_$stamp.json")
                val latestFile = File(dir, "qingzhi_latest_backup.json")
                stampedFile.writeText(jsonText, Charsets.UTF_8)
                latestFile.writeText(jsonText, Charsets.UTF_8)
                val diets = root.optJSONArray("dietLogs")?.length() ?: 0
                val weights = root.optJSONArray("weights")?.length() ?: 0
                postMain { onResult("已备份全部数据（${diets}饮食/${weights}体重）") }
            } catch (e: Exception) {
                postMain { onResult("导出失败：${e.message}") }
            }
        }
    }

    /**
     * Transactional full-database restore from qingzhi_latest_backup.json (or newest backup file).
     */
    fun importLatestBackupJson(context: Context, onResult: (String) -> Unit) {
        val appCtx = context.applicationContext
        ioExecutor.execute {
            try {
                val dir = appCtx.getExternalFilesDir(null) ?: appCtx.filesDir
                val latest = File(dir, "qingzhi_latest_backup.json").takeIf { it.exists() }
                    ?: dir.listFiles { f -> f.isFile && f.name.startsWith("qingzhi_backup_v2_") && f.name.endsWith(".json") }
                        ?.maxByOrNull { it.lastModified() }
                if (latest == null) {
                    postMain { onResult("未找到备份文件，请先导出或拷贝 qingzhi_latest_backup.json") }
                    return@execute
                }
                val root = JSONObject(latest.readText(Charsets.UTF_8))
                val (diets, weights) = userDb.importFullTablesJson(root)
                reloadAll()
                postMain { onResult("已恢复（${diets}饮食/${weights}体重）") }
            } catch (e: Exception) {
                postMain { onResult("恢复失败：${e.message}") }
            }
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
            steps = 0L, // Manual activity entry must not subtract from hardware walking steps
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
            mealSlot = MealSlot.currentByClock(),
        )
        ioExecutor.execute {
            userDb.insertDietLog(entry)
            refreshTodayLocked(entry.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            _recentMeals.value = userDb.getRecentUniqueMeals(12)
            _streakDays.value = computeStreakLocked()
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
            mealSlot = MealSlot.SNACK,
        )
        ioExecutor.execute {
            userDb.insertDietLog(entry)
            refreshTodayLocked(entry.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            _recentMeals.value = userDb.getRecentUniqueMeals(12)
            _streakDays.value = computeStreakLocked()
        }
    }

    fun deleteDietLog(id: Long) {
        ioExecutor.execute {
            userDb.deleteDietLog(id)
            refreshTodayLocked(todayDateKey())
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            _recentMeals.value = userDb.getRecentUniqueMeals(12)
            _streakDays.value = computeStreakLocked()
        }
    }

    fun saveWorkoutSession(session: WorkoutSession) {
        ioExecutor.execute {
            userDb.insertWorkout(session)
            _recentWorkouts.value = userDb.getRecentWorkouts(12)
            refreshTodayLocked(session.dateKey)
            _history14d.value = userDb.getDailyHistoryLastDays(14)
            _streakDays.value = computeStreakLocked()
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
            postMain { onDone() }
        }
    }

    fun queryFoodsAsync(
        query: String,
        category: String?,
        filterMode: String,
        onResult: (List<FoodItem>) -> Unit,
    ) {
        val threshold = _profile.value.highSodiumThresholdMg
        val seq = foodQuerySeq.incrementAndGet()
        ioExecutor.execute {
            val res = nutritionDb.searchFoods(
                query = query,
                category = category,
                filterMode = filterMode,
                highSodiumThreshold = threshold,
                limit = 45,
            )
            postMain {
                if (foodQuerySeq.get() == seq) {
                    onResult(res)
                }
            }
        }
    }

    fun queryBarcodesAsync(
        digits: String,
        onResult: (List<BarcodeProduct>) -> Unit,
    ) {
        val seq = barcodeQuerySeq.incrementAndGet()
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
            val finalResults = merged.take(20)
            postMain {
                if (barcodeQuerySeq.get() == seq) {
                    onResult(finalResults)
                }
            }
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

    private fun computeStreakLocked(): Int {
        val active = userDb.getAllActiveDateKeys()
        if (active.isEmpty()) return 0
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        val todayKey = fmt.format(Date(cal.timeInMillis))
        if (!active.contains(todayKey)) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            if (!active.contains(fmt.format(Date(cal.timeInMillis)))) return 0
        }
        var count = 0
        while (active.contains(fmt.format(Date(cal.timeInMillis)))) {
            count += 1
            cal.add(Calendar.DAY_OF_YEAR, -1)
            if (count > 365) break
        }
        return count
    }

    /**
     * In-memory anonymized demo state for debug screenshot generation only.
     * Never writes to SQLite. Stripped by R8 in release builds via BuildConfig.DEBUG guard.
     */
    internal fun applyDebugDemoState() {
        val today = todayDateKey()
        val now = System.currentTimeMillis()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        _profile.value = UserProfile(
            isMale = true,
            age = 22,
            heightCm = 175,
            currentWeightKg = 72.0f,
            targetWeightKg = 65.0f,
            dailyDeficitKcal = 400,
            activityLevel = ActivityLevel.LIGHT,
            highSodiumThresholdMg = 600,
        )
        _weights.value = listOf(
            WeightEntry(1, today, now, 72.0f),
            WeightEntry(2, fmt.format(Date(now - 2 * 86_400_000L)), now - 2 * 86_400_000L, 72.3f),
            WeightEntry(3, fmt.format(Date(now - 5 * 86_400_000L)), now - 5 * 86_400_000L, 72.6f),
            WeightEntry(4, fmt.format(Date(now - 8 * 86_400_000L)), now - 8 * 86_400_000L, 72.9f),
        )
        _restingHrs.value = listOf(
            RestingHrEntry(1, today, now, 62),
            RestingHrEntry(2, fmt.format(Date(now - 86_400_000L)), now - 86_400_000L, 64),
            RestingHrEntry(3, fmt.format(Date(now - 2 * 86_400_000L)), now - 2 * 86_400_000L, 63),
            RestingHrEntry(4, fmt.format(Date(now - 3 * 86_400_000L)), now - 3 * 86_400_000L, 65),
        )
        val demoLogs = listOf(
            DietLogEntry(1, today, now - 7_200_000L, "去皮卤鸡腿 + 青菜", 320, 310, 31f, 11f, 14f, 760, null, MealSlot.LUNCH),
            DietLogEntry(2, today, now - 7_100_000L, "食堂米饭(半碗)", 100, 116, 2.6f, 0.3f, 25.6f, 5, null, MealSlot.LUNCH),
            DietLogEntry(3, today, now - 21_600_000L, "纯牛奶 + 水煮蛋×2 + 燕麦", 360, 340, 21f, 12f, 36f, 190, null, MealSlot.BREAKFAST),
        )
        _todaySummary.value = TodaySummary(
            dateKey = today,
            intakeKcal = demoLogs.sumOf { it.kcal },
            intakeProtein = demoLogs.sumOf { it.protein.toDouble() }.toFloat(),
            intakeCarbs = demoLogs.sumOf { it.carbs.toDouble() }.toFloat(),
            intakeFat = demoLogs.sumOf { it.fat.toDouble() }.toFloat(),
            intakeSodiumMg = demoLogs.sumOf { it.sodiumMg },
            waterMl = 1000,
            dailySteps = 6420L,
            neatKcal = 264,
            bonusNeatKcal = 100,
            workoutKcal = 165,
            workoutSteps = 0L,
            workoutMinutes = 25,
            dietLogs = demoLogs,
            workouts = emptyList(),
        )
        _history14d.value = (1..6).map { offset ->
            val dk = fmt.format(Date(now - offset * 86_400_000L))
            val kcal = listOf(1680, 1790, 1620, 1840, 1710, 1650)[offset - 1]
            DailyHistoryPoint(dk, kcal, if (offset % 2 == 0) 180 else 0)
        }
        _recentMeals.value = listOf(
            FavoriteMeal(1, "纯牛奶 + 水煮蛋×2", 350, 285, 20f, 15f, 13f, 220, MealSlot.BREAKFAST, 5),
            FavoriteMeal(2, "去皮卤鸡腿", 150, 185, 26f, 8f, 2f, 540, MealSlot.LUNCH, 4),
            FavoriteMeal(3, "食堂米饭(半碗)", 100, 116, 2.6f, 0.3f, 25.6f, 5, MealSlot.LUNCH, 6),
        )
        _streakDays.value = 7
    }
}
