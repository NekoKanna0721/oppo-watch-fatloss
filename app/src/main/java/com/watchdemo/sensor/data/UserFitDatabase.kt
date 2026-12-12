package com.watchdemo.sensor.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

class UserFitDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    "user_fit_v1.db",
    null,
    5,
) {
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE profile (
                id INTEGER PRIMARY KEY,
                is_male INTEGER NOT NULL,
                age INTEGER NOT NULL,
                height_cm INTEGER NOT NULL,
                current_weight REAL NOT NULL,
                target_weight REAL NOT NULL,
                daily_deficit INTEGER NOT NULL,
                activity_level TEXT NOT NULL,
                high_sodium_mg INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE weights (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                date_key TEXT NOT NULL,
                timestamp_ms INTEGER NOT NULL,
                weight_kg REAL NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_weights_ts ON weights(timestamp_ms DESC)")

        db.execSQL(
            """
            CREATE TABLE diet_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                date_key TEXT NOT NULL,
                timestamp_ms INTEGER NOT NULL,
                name TEXT NOT NULL,
                grams INTEGER NOT NULL,
                kcal INTEGER NOT NULL,
                protein REAL NOT NULL,
                fat REAL NOT NULL,
                carbs REAL NOT NULL,
                sodium_mg INTEGER NOT NULL,
                barcode TEXT,
                meal_slot TEXT NOT NULL DEFAULT 'LUNCH'
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_diet_date ON diet_logs(date_key, timestamp_ms DESC)")

        db.execSQL(
            """
            CREATE TABLE workouts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                date_key TEXT NOT NULL,
                start_ms INTEGER NOT NULL,
                duration_sec INTEGER NOT NULL,
                avg_hr INTEGER NOT NULL,
                max_hr INTEGER NOT NULL,
                steps INTEGER NOT NULL,
                active_kcal INTEGER NOT NULL,
                fat_burn_sec INTEGER NOT NULL DEFAULT 0,
                zone_summary TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_workouts_date ON workouts(date_key, start_ms DESC)")

        db.execSQL(
            """
            CREATE TABLE custom_barcodes (
                barcode TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                brand TEXT NOT NULL,
                quantity TEXT NOT NULL,
                kcal REAL NOT NULL,
                protein REAL NOT NULL,
                fat REAL NOT NULL,
                carbs REAL NOT NULL,
                sodium_mg REAL,
                updated_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE daily_checks (
                date_key TEXT PRIMARY KEY,
                weighed INTEGER NOT NULL,
                under_cal INTEGER NOT NULL,
                under_na INTEGER NOT NULL,
                worked_out INTEGER NOT NULL
            )
            """.trimIndent()
        )
        createV2Tables(db)
        createV3Tables(db)
        createV4Tables(db)
        createV5Tables(db)
    }

    private fun createV2Tables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS water_logs (
                date_key TEXT PRIMARY KEY,
                ml INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS fasting_state (
                id INTEGER PRIMARY KEY,
                is_fasting INTEGER NOT NULL,
                start_ms INTEGER NOT NULL,
                target_hours INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun createV3Tables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS daily_steps (
                date_key TEXT PRIMARY KEY,
                boot_baseline INTEGER NOT NULL,
                latest_boot INTEGER NOT NULL,
                steps INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS resting_hr (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                date_key TEXT NOT NULL,
                timestamp_ms INTEGER NOT NULL,
                bpm INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_rhr_ts ON resting_hr(timestamp_ms DESC)")
    }

    private fun createV4Tables(db: SQLiteDatabase) {
        var hasMealSlot = false
        db.rawQuery("PRAGMA table_info(diet_logs)", null).use { c ->
            while (c.moveToNext()) {
                if (c.getString(1) == "meal_slot") {
                    hasMealSlot = true
                    break
                }
            }
        }
        if (!hasMealSlot) {
            db.execSQL("ALTER TABLE diet_logs ADD COLUMN meal_slot TEXT NOT NULL DEFAULT 'LUNCH'")
        }
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS favorite_meals (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT UNIQUE NOT NULL,
                grams INTEGER NOT NULL,
                kcal INTEGER NOT NULL,
                protein REAL NOT NULL,
                fat REAL NOT NULL,
                carbs REAL NOT NULL,
                sodium_mg INTEGER NOT NULL,
                default_slot TEXT NOT NULL,
                use_count INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS body_metrics (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                date_key TEXT NOT NULL,
                timestamp_ms INTEGER NOT NULL,
                waist_cm REAL NOT NULL,
                neck_cm REAL NOT NULL,
                hip_cm REAL NOT NULL,
                body_fat_pct REAL NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_body_metrics_ts ON body_metrics(timestamp_ms DESC)")
    }

    private fun createV5Tables(db: SQLiteDatabase) {
        val cols = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info(workouts)", null).use { c ->
            while (c.moveToNext()) {
                cols.add(c.getString(1))
            }
        }
        if ("fat_burn_sec" !in cols) {
            db.execSQL("ALTER TABLE workouts ADD COLUMN fat_burn_sec INTEGER NOT NULL DEFAULT 0")
        }
        if ("zone_summary" !in cols) {
            db.execSQL("ALTER TABLE workouts ADD COLUMN zone_summary TEXT NOT NULL DEFAULT ''")
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createV2Tables(db)
        }
        if (oldVersion < 3) {
            createV3Tables(db)
        }
        if (oldVersion < 4) {
            createV4Tables(db)
        }
        if (oldVersion < 5) {
            createV5Tables(db)
        }
    }

    fun loadProfile(): UserProfile {
        readableDatabase.rawQuery(
            "SELECT is_male, age, height_cm, current_weight, target_weight, daily_deficit, activity_level, high_sodium_mg FROM profile WHERE id = 1",
            null,
        ).use { c ->
            if (c.moveToFirst()) {
                val actName = c.getString(6)
                val act = ActivityLevel.entries.firstOrNull { it.name == actName } ?: ActivityLevel.LIGHT
                return UserProfile(
                    isMale = c.getInt(0) == 1,
                    age = c.getInt(1),
                    heightCm = c.getInt(2),
                    currentWeightKg = c.getFloat(3),
                    targetWeightKg = c.getFloat(4),
                    dailyDeficitKcal = c.getInt(5),
                    activityLevel = act,
                    highSodiumThresholdMg = c.getInt(7),
                )
            }
        }
        return UserProfile()
    }

    fun saveProfile(p: UserProfile) {
        val cv = ContentValues().apply {
            put("id", 1)
            put("is_male", if (p.isMale) 1 else 0)
            put("age", p.age)
            put("height_cm", p.heightCm)
            put("current_weight", p.currentWeightKg)
            put("target_weight", p.targetWeightKg)
            put("daily_deficit", p.dailyDeficitKcal)
            put("activity_level", p.activityLevel.name)
            put("high_sodium_mg", p.highSodiumThresholdMg)
        }
        writableDatabase.insertWithOnConflict("profile", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun insertWeight(dateKey: String, timestampMs: Long, weightKg: Float): Long {
        val cv = ContentValues().apply {
            put("date_key", dateKey)
            put("timestamp_ms", timestampMs)
            put("weight_kg", weightKg)
        }
        return writableDatabase.insert("weights", null, cv)
    }

    fun deleteWeight(id: Long) {
        writableDatabase.delete("weights", "id = ?", arrayOf(id.toString()))
    }

    fun getRecentWeights(limit: Int = 30): List<WeightEntry> {
        val list = mutableListOf<WeightEntry>()
        readableDatabase.rawQuery(
            "SELECT id, date_key, timestamp_ms, weight_kg FROM weights ORDER BY timestamp_ms DESC LIMIT $limit",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                list.add(WeightEntry(c.getLong(0), c.getString(1), c.getLong(2), c.getFloat(3)))
            }
        }
        return list
    }

    fun insertDietLog(entry: DietLogEntry): Long {
        val cv = ContentValues().apply {
            put("date_key", entry.dateKey)
            put("timestamp_ms", entry.timestampMs)
            put("name", entry.name)
            put("grams", entry.grams)
            put("kcal", entry.kcal)
            put("protein", entry.protein)
            put("fat", entry.fat)
            put("carbs", entry.carbs)
            put("sodium_mg", entry.sodiumMg)
            if (entry.barcode != null) put("barcode", entry.barcode)
            put("meal_slot", entry.mealSlot.name)
        }
        return writableDatabase.insert("diet_logs", null, cv)
    }

    fun deleteDietLog(id: Long) {
        writableDatabase.delete("diet_logs", "id = ?", arrayOf(id.toString()))
    }

    fun deleteLatestDietLogForDate(dateKey: String): String? {
        var latestId = -1L
        var latestName: String? = null
        readableDatabase.rawQuery(
            "SELECT id, name FROM diet_logs WHERE date_key = ? ORDER BY id DESC LIMIT 1",
            arrayOf(dateKey),
        ).use { c ->
            if (c.moveToFirst()) {
                latestId = c.getLong(0)
                latestName = c.getString(1)
            }
        }
        if (latestId > 0L) {
            deleteDietLog(latestId)
        }
        return latestName
    }

    fun getRecentUniqueMeals(limit: Int = 12): List<FavoriteMeal> {
        val list = mutableListOf<FavoriteMeal>()
        readableDatabase.rawQuery(
            """
            SELECT MAX(id), name, grams, kcal, protein, fat, carbs, sodium_mg, meal_slot, COUNT(*) AS cnt
            FROM diet_logs
            GROUP BY name
            ORDER BY MAX(timestamp_ms) DESC
            LIMIT $limit
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    FavoriteMeal(
                        id = c.getLong(0),
                        title = c.getString(1),
                        grams = c.getInt(2),
                        kcal = c.getInt(3),
                        protein = c.getFloat(4),
                        fat = c.getFloat(5),
                        carbs = c.getFloat(6),
                        sodiumMg = c.getInt(7),
                        defaultSlot = MealSlot.fromNameOrDefault(if (c.isNull(8)) null else c.getString(8)),
                        useCount = c.getInt(9),
                    )
                )
            }
        }
        return list
    }

    fun getDietLogsForDate(dateKey: String): List<DietLogEntry> {
        val list = mutableListOf<DietLogEntry>()
        readableDatabase.rawQuery(
            """
            SELECT id, date_key, timestamp_ms, name, grams, kcal, protein, fat, carbs, sodium_mg, barcode, meal_slot
            FROM diet_logs WHERE date_key = ? ORDER BY timestamp_ms DESC
            """.trimIndent(),
            arrayOf(dateKey),
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    DietLogEntry(
                        id = c.getLong(0),
                        dateKey = c.getString(1),
                        timestampMs = c.getLong(2),
                        name = c.getString(3),
                        grams = c.getInt(4),
                        kcal = c.getInt(5),
                        protein = c.getFloat(6),
                        fat = c.getFloat(7),
                        carbs = c.getFloat(8),
                        sodiumMg = c.getInt(9),
                        barcode = if (c.isNull(10)) null else c.getString(10),
                        mealSlot = MealSlot.fromNameOrDefault(if (c.isNull(11)) null else c.getString(11)),
                    )
                )
            }
        }
        return list
    }

    fun insertWorkout(session: WorkoutSession): Long {
        val cv = ContentValues().apply {
            put("date_key", session.dateKey)
            put("start_ms", session.startMs)
            put("duration_sec", session.durationSec)
            put("avg_hr", session.avgHr)
            put("max_hr", session.maxHr)
            put("steps", session.steps)
            put("active_kcal", session.activeKcal)
            put("fat_burn_sec", session.fatBurnSec)
            put("zone_summary", session.zoneSummary)
        }
        return writableDatabase.insert("workouts", null, cv)
    }

    fun getWorkoutsForDate(dateKey: String): List<WorkoutSession> {
        val list = mutableListOf<WorkoutSession>()
        readableDatabase.rawQuery(
            """
            SELECT id, date_key, start_ms, duration_sec, avg_hr, max_hr, steps, active_kcal, fat_burn_sec, zone_summary
            FROM workouts WHERE date_key = ? ORDER BY start_ms DESC
            """.trimIndent(),
            arrayOf(dateKey),
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    WorkoutSession(
                        id = c.getLong(0),
                        dateKey = c.getString(1),
                        startMs = c.getLong(2),
                        durationSec = c.getLong(3),
                        avgHr = c.getInt(4),
                        maxHr = c.getInt(5),
                        steps = c.getLong(6),
                        activeKcal = c.getInt(7),
                        fatBurnSec = c.getLong(8),
                        zoneSummary = if (c.isNull(9)) "" else c.getString(9),
                    )
                )
            }
        }
        return list
    }

    fun getRecentWorkouts(limit: Int = 10): List<WorkoutSession> {
        val list = mutableListOf<WorkoutSession>()
        readableDatabase.rawQuery(
            """
            SELECT id, date_key, start_ms, duration_sec, avg_hr, max_hr, steps, active_kcal, fat_burn_sec, zone_summary
            FROM workouts ORDER BY start_ms DESC LIMIT $limit
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    WorkoutSession(
                        id = c.getLong(0),
                        dateKey = c.getString(1),
                        startMs = c.getLong(2),
                        durationSec = c.getLong(3),
                        avgHr = c.getInt(4),
                        maxHr = c.getInt(5),
                        steps = c.getLong(6),
                        activeKcal = c.getInt(7),
                        fatBurnSec = c.getLong(8),
                        zoneSummary = if (c.isNull(9)) "" else c.getString(9),
                    )
                )
            }
        }
        return list
    }

    fun saveCustomBarcode(product: BarcodeProduct) {
        val cv = ContentValues().apply {
            put("barcode", product.barcode)
            put("name", product.name)
            put("brand", product.brand)
            put("quantity", product.quantity)
            put("kcal", product.kcal)
            put("protein", product.protein)
            put("fat", product.fat)
            put("carbs", product.carbs)
            if (product.sodiumMg != null) put("sodium_mg", product.sodiumMg) else putNull("sodium_mg")
            put("updated_ms", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("custom_barcodes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun searchCustomBarcodes(digits: String): List<BarcodeProduct> {
        val clean = digits.filter { it.isDigit() }
        val sql: String
        val args: Array<String>
        if (clean.isEmpty()) {
            sql = "SELECT barcode, name, brand, quantity, kcal, protein, fat, carbs, sodium_mg FROM custom_barcodes ORDER BY updated_ms DESC LIMIT 20"
            args = emptyArray()
        } else {
            sql = """
                SELECT barcode, name, brand, quantity, kcal, protein, fat, carbs, sodium_mg
                FROM custom_barcodes
                WHERE barcode = ? OR barcode LIKE ? OR barcode LIKE ?
                ORDER BY updated_ms DESC LIMIT 15
            """.trimIndent()
            args = arrayOf(clean, "$clean%", "%$clean")
        }
        val list = mutableListOf<BarcodeProduct>()
        readableDatabase.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                list.add(
                    BarcodeProduct(
                        barcode = c.getString(0),
                        name = c.getString(1),
                        brand = c.getString(2),
                        quantity = c.getString(3),
                        kcal = c.getFloat(4),
                        protein = c.getFloat(5),
                        fat = c.getFloat(6),
                        carbs = c.getFloat(7),
                        sodiumMg = if (c.isNull(8)) null else c.getFloat(8),
                        isCustom = true,
                    )
                )
            }
        }
        return list
    }

    fun loadChecklist(dateKey: String): DailyChecklist {
        readableDatabase.rawQuery(
            "SELECT weighed, under_cal, under_na, worked_out FROM daily_checks WHERE date_key = ?",
            arrayOf(dateKey),
        ).use { c ->
            if (c.moveToFirst()) {
                return DailyChecklist(
                    dateKey = dateKey,
                    weighed = c.getInt(0) == 1,
                    underCalorie = c.getInt(1) == 1,
                    underSodium = c.getInt(2) == 1,
                    workedOut = c.getInt(3) == 1,
                )
            }
        }
        return DailyChecklist(dateKey = dateKey)
    }

    fun saveChecklist(c: DailyChecklist) {
        val cv = ContentValues().apply {
            put("date_key", c.dateKey)
            put("weighed", if (c.weighed) 1 else 0)
            put("under_cal", if (c.underCalorie) 1 else 0)
            put("under_na", if (c.underSodium) 1 else 0)
            put("worked_out", if (c.workedOut) 1 else 0)
        }
        writableDatabase.insertWithOnConflict("daily_checks", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getWaterMl(dateKey: String): Int {
        readableDatabase.rawQuery(
            "SELECT ml FROM water_logs WHERE date_key = ?",
            arrayOf(dateKey),
        ).use { c ->
            if (c.moveToFirst()) return c.getInt(0)
        }
        return 0
    }

    fun setWaterMl(dateKey: String, ml: Int) {
        val cv = ContentValues().apply {
            put("date_key", dateKey)
            put("ml", ml.coerceIn(0, 8000))
        }
        writableDatabase.insertWithOnConflict("water_logs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getSodiumForDate(dateKey: String): Int {
        readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(sodium_mg), 0) FROM diet_logs WHERE date_key = ?",
            arrayOf(dateKey),
        ).use { c ->
            if (c.moveToFirst()) return c.getInt(0)
        }
        return 0
    }

    fun getDailySteps(dateKey: String): Long {
        readableDatabase.rawQuery(
            "SELECT steps FROM daily_steps WHERE date_key = ?",
            arrayOf(dateKey),
        ).use { c ->
            if (c.moveToFirst()) return c.getLong(0)
        }
        return 0L
    }

    fun recordHardwareStepCounter(dateKey: String, yesterdayKey: String, bootCounter: Long): Long {
        var existingBaseline = -1L
        var existingLatest = -1L
        var existingSteps = 0L
        var hasToday = false

        readableDatabase.rawQuery(
            "SELECT boot_baseline, latest_boot, steps FROM daily_steps WHERE date_key = ?",
            arrayOf(dateKey),
        ).use { c ->
            if (c.moveToFirst()) {
                hasToday = true
                existingBaseline = c.getLong(0)
                existingLatest = c.getLong(1)
                existingSteps = c.getLong(2)
            }
        }

        val nextBaseline: Long
        val nextSteps: Long
        if (hasToday) {
            if (existingLatest < 0L) {
                // Row was created by manual step sync before hardware sensor fired today
                nextBaseline = bootCounter
                nextSteps = existingSteps
            } else {
                nextBaseline = existingBaseline
                nextSteps = if (bootCounter >= existingLatest) {
                    existingSteps + (bootCounter - existingLatest)
                } else {
                    // Watch rebooted during the day; accumulate steps since reboot
                    existingSteps + bootCounter
                }
            }
        } else {
            var yestLatest = -1L
            readableDatabase.rawQuery(
                "SELECT latest_boot FROM daily_steps WHERE date_key = ?",
                arrayOf(yesterdayKey),
            ).use { c ->
                if (c.moveToFirst()) yestLatest = c.getLong(0)
            }
            if (yestLatest >= 0L && bootCounter >= yestLatest) {
                nextBaseline = yestLatest
                nextSteps = (bootCounter - yestLatest).coerceIn(0L, 60_000L)
            } else {
                nextBaseline = bootCounter
                nextSteps = 0L
            }
        }

        val cv = ContentValues().apply {
            put("date_key", dateKey)
            put("boot_baseline", nextBaseline)
            put("latest_boot", bootCounter)
            put("steps", nextSteps)
        }
        writableDatabase.insertWithOnConflict("daily_steps", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        return nextSteps
    }

    fun insertRestingHr(dateKey: String, timestampMs: Long, bpm: Int): Long {
        val cv = ContentValues().apply {
            put("date_key", dateKey)
            put("timestamp_ms", timestampMs)
            put("bpm", bpm)
        }
        return writableDatabase.insert("resting_hr", null, cv)
    }

    fun getRecentRestingHrs(limit: Int = 14): List<RestingHrEntry> {
        val list = mutableListOf<RestingHrEntry>()
        readableDatabase.rawQuery(
            "SELECT id, date_key, timestamp_ms, bpm FROM resting_hr ORDER BY timestamp_ms DESC LIMIT $limit",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                list.add(RestingHrEntry(c.getLong(0), c.getString(1), c.getLong(2), c.getInt(3)))
            }
        }
        return list
    }

    fun adjustDailyStepsManual(dateKey: String, deltaSteps: Long) {
        var base = -1L
        var latest = -1L
        var steps = 0L
        readableDatabase.rawQuery(
            "SELECT boot_baseline, latest_boot, steps FROM daily_steps WHERE date_key = ?",
            arrayOf(dateKey),
        ).use { c ->
            if (c.moveToFirst()) {
                base = c.getLong(0)
                latest = c.getLong(1)
                steps = c.getLong(2)
            }
        }
        val next = (steps + deltaSteps).coerceIn(0L, 80_000L)
        val cv = ContentValues().apply {
            put("date_key", dateKey)
            put("boot_baseline", base)
            put("latest_boot", latest)
            put("steps", next)
        }
        writableDatabase.insertWithOnConflict("daily_steps", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getDailyHistoryLastDays(limitDays: Int = 14): List<DailyHistoryPoint> {
        val map = LinkedHashMap<String, Pair<Int, Int>>()
        readableDatabase.rawQuery(
            "SELECT date_key, COALESCE(SUM(kcal), 0) FROM diet_logs GROUP BY date_key ORDER BY date_key DESC LIMIT $limitDays",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                map[c.getString(0)] = c.getInt(1) to 0
            }
        }
        readableDatabase.rawQuery(
            "SELECT date_key, COALESCE(SUM(active_kcal), 0) FROM workouts GROUP BY date_key ORDER BY date_key DESC LIMIT $limitDays",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val dk = c.getString(0)
                val prev = map[dk] ?: (0 to 0)
                map[dk] = prev.first to c.getInt(1)
            }
        }
        return map.entries
            .sortedByDescending { it.key }
            .take(limitDays)
            .map { (dk, pair) -> DailyHistoryPoint(dk, pair.first, pair.second) }
    }

    // === Favorites (我常吃的食堂菜) ===

    fun upsertFavoriteMeal(fav: FavoriteMeal) {
        var existingCount = 0
        readableDatabase.rawQuery(
            "SELECT use_count FROM favorite_meals WHERE title = ?",
            arrayOf(fav.title),
        ).use { c ->
            if (c.moveToFirst()) existingCount = c.getInt(0)
        }
        val cv = ContentValues().apply {
            put("title", fav.title)
            put("grams", fav.grams)
            put("kcal", fav.kcal)
            put("protein", fav.protein)
            put("fat", fav.fat)
            put("carbs", fav.carbs)
            put("sodium_mg", fav.sodiumMg)
            put("default_slot", fav.defaultSlot.name)
            put("use_count", existingCount + 1)
        }
        writableDatabase.insertWithOnConflict("favorite_meals", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteFavoriteMeal(id: Long) {
        writableDatabase.delete("favorite_meals", "id = ?", arrayOf(id.toString()))
    }

    fun deleteFavoriteByTitle(title: String) {
        writableDatabase.delete("favorite_meals", "title = ?", arrayOf(title))
    }

    fun getFavoriteMeals(limit: Int = 30): List<FavoriteMeal> {
        val list = mutableListOf<FavoriteMeal>()
        readableDatabase.rawQuery(
            """
            SELECT id, title, grams, kcal, protein, fat, carbs, sodium_mg, default_slot, use_count
            FROM favorite_meals ORDER BY use_count DESC, id DESC LIMIT $limit
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    FavoriteMeal(
                        id = c.getLong(0),
                        title = c.getString(1),
                        grams = c.getInt(2),
                        kcal = c.getInt(3),
                        protein = c.getFloat(4),
                        fat = c.getFloat(5),
                        carbs = c.getFloat(6),
                        sodiumMg = c.getInt(7),
                        defaultSlot = MealSlot.fromNameOrDefault(c.getString(8)),
                        useCount = c.getInt(9),
                    )
                )
            }
        }
        return list
    }

    fun copyDietLogsToDate(fromDateKey: String, toDateKey: String): Int {
        val src = getDietLogsForDate(fromDateKey)
        if (src.isEmpty()) return 0
        val now = System.currentTimeMillis()
        val db = writableDatabase
        db.beginTransaction()
        try {
            src.reversed().forEachIndexed { idx, entry ->
                insertDietLog(
                    entry.copy(
                        id = 0,
                        dateKey = toDateKey,
                        timestampMs = now + idx,
                    )
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return src.size
    }

    // === Body Metrics (腰围 / 颈围 / 体脂率) ===

    fun insertBodyMetric(entry: BodyMetricEntry): Long {
        val cv = ContentValues().apply {
            put("date_key", entry.dateKey)
            put("timestamp_ms", entry.timestampMs)
            put("waist_cm", entry.waistCm)
            put("neck_cm", entry.neckCm)
            put("hip_cm", entry.hipCm)
            put("body_fat_pct", entry.bodyFatPct)
        }
        return writableDatabase.insert("body_metrics", null, cv)
    }

    fun deleteBodyMetric(id: Long) {
        writableDatabase.delete("body_metrics", "id = ?", arrayOf(id.toString()))
    }

    fun getRecentBodyMetrics(limit: Int = 20): List<BodyMetricEntry> {
        val list = mutableListOf<BodyMetricEntry>()
        readableDatabase.rawQuery(
            """
            SELECT id, date_key, timestamp_ms, waist_cm, neck_cm, hip_cm, body_fat_pct
            FROM body_metrics ORDER BY timestamp_ms DESC LIMIT $limit
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    BodyMetricEntry(
                        id = c.getLong(0),
                        dateKey = c.getString(1),
                        timestampMs = c.getLong(2),
                        waistCm = c.getFloat(3),
                        neckCm = c.getFloat(4),
                        hipCm = c.getFloat(5),
                        bodyFatPct = c.getFloat(6),
                    )
                )
            }
        }
        return list
    }

    // === Consecutive Active Streak Days ===

    fun getAllActiveDateKeys(): Set<String> {
        val set = HashSet<String>()
        readableDatabase.rawQuery("SELECT DISTINCT date_key FROM diet_logs", null).use { c ->
            while (c.moveToNext()) set.add(c.getString(0))
        }
        readableDatabase.rawQuery("SELECT DISTINCT date_key FROM workouts", null).use { c ->
            while (c.moveToNext()) set.add(c.getString(0))
        }
        readableDatabase.rawQuery("SELECT DISTINCT date_key FROM water_logs WHERE ml >= 250", null).use { c ->
            while (c.moveToNext()) set.add(c.getString(0))
        }
        return set
    }

    // === Full Offline Backup Export & Transactional Restore (schemaVersion = 2) ===

    fun exportFullTablesJson(): JSONObject {
        val rdb = readableDatabase
        val root = JSONObject()
        root.put("schemaVersion", 2)
        root.put("app", "oppo-watch-fatloss")

        val p = loadProfile()
        root.put(
            "profile",
            JSONObject().apply {
                put("isMale", p.isMale)
                put("age", p.age)
                put("heightCm", p.heightCm)
                put("currentWeightKg", p.currentWeightKg)
                put("targetWeightKg", p.targetWeightKg)
                put("dailyDeficitKcal", p.dailyDeficitKcal)
                put("activityLevel", p.activityLevel.name)
                put("highSodiumThresholdMg", p.highSodiumThresholdMg)
            }
        )

        val weightsArr = JSONArray()
        rdb.rawQuery("SELECT date_key, timestamp_ms, weight_kg FROM weights ORDER BY timestamp_ms ASC", null).use { c ->
            while (c.moveToNext()) {
                weightsArr.put(JSONObject().apply {
                    put("dateKey", c.getString(0))
                    put("timestampMs", c.getLong(1))
                    put("weightKg", c.getDouble(2))
                })
            }
        }
        root.put("weights", weightsArr)

        val dietsArr = JSONArray()
        rdb.rawQuery(
            "SELECT date_key, timestamp_ms, name, grams, kcal, protein, fat, carbs, sodium_mg, barcode, meal_slot FROM diet_logs ORDER BY timestamp_ms ASC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                dietsArr.put(JSONObject().apply {
                    put("dateKey", c.getString(0))
                    put("timestampMs", c.getLong(1))
                    put("name", c.getString(2))
                    put("grams", c.getInt(3))
                    put("kcal", c.getInt(4))
                    put("protein", c.getDouble(5))
                    put("fat", c.getDouble(6))
                    put("carbs", c.getDouble(7))
                    put("sodiumMg", c.getInt(8))
                    if (!c.isNull(9)) put("barcode", c.getString(9))
                    put("mealSlot", if (c.isNull(10)) "LUNCH" else c.getString(10))
                })
            }
        }
        root.put("dietLogs", dietsArr)

        val workoutsArr = JSONArray()
        rdb.rawQuery(
            "SELECT date_key, start_ms, duration_sec, avg_hr, max_hr, steps, active_kcal, fat_burn_sec, zone_summary FROM workouts ORDER BY start_ms ASC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                workoutsArr.put(JSONObject().apply {
                    put("dateKey", c.getString(0))
                    put("startMs", c.getLong(1))
                    put("durationSec", c.getLong(2))
                    put("avgHr", c.getInt(3))
                    put("maxHr", c.getInt(4))
                    put("steps", c.getLong(5))
                    put("activeKcal", c.getInt(6))
                    put("fatBurnSec", c.getLong(7))
                    put("zoneSummary", if (c.isNull(8)) "" else c.getString(8))
                })
            }
        }
        root.put("workouts", workoutsArr)

        val bodyArr = JSONArray()
        rdb.rawQuery("SELECT date_key, timestamp_ms, waist_cm, neck_cm, hip_cm, body_fat_pct FROM body_metrics ORDER BY timestamp_ms ASC", null).use { c ->
            while (c.moveToNext()) {
                bodyArr.put(JSONObject().apply {
                    put("dateKey", c.getString(0))
                    put("timestampMs", c.getLong(1))
                    put("waistCm", c.getDouble(2))
                    put("neckCm", c.getDouble(3))
                    put("hipCm", c.getDouble(4))
                    put("bodyFatPct", c.getDouble(5))
                })
            }
        }
        root.put("bodyMetrics", bodyArr)

        val favArr = JSONArray()
        rdb.rawQuery("SELECT title, grams, kcal, protein, fat, carbs, sodium_mg, default_slot, use_count FROM favorite_meals ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                favArr.put(JSONObject().apply {
                    put("title", c.getString(0))
                    put("grams", c.getInt(1))
                    put("kcal", c.getInt(2))
                    put("protein", c.getDouble(3))
                    put("fat", c.getDouble(4))
                    put("carbs", c.getDouble(5))
                    put("sodiumMg", c.getInt(6))
                    put("defaultSlot", c.getString(7))
                    put("useCount", c.getInt(8))
                })
            }
        }
        root.put("favorites", favArr)

        val bcArr = JSONArray()
        rdb.rawQuery("SELECT barcode, name, brand, quantity, kcal, protein, fat, carbs, sodium_mg, updated_ms FROM custom_barcodes", null).use { c ->
            while (c.moveToNext()) {
                bcArr.put(JSONObject().apply {
                    put("barcode", c.getString(0))
                    put("name", c.getString(1))
                    put("brand", c.getString(2))
                    put("quantity", c.getString(3))
                    put("kcal", c.getDouble(4))
                    put("protein", c.getDouble(5))
                    put("fat", c.getDouble(6))
                    put("carbs", c.getDouble(7))
                    if (!c.isNull(8)) put("sodiumMg", c.getDouble(8))
                    put("updatedMs", c.getLong(9))
                })
            }
        }
        root.put("customBarcodes", bcArr)

        val rhrArr = JSONArray()
        rdb.rawQuery("SELECT date_key, timestamp_ms, bpm FROM resting_hr ORDER BY timestamp_ms ASC", null).use { c ->
            while (c.moveToNext()) {
                rhrArr.put(JSONObject().apply {
                    put("dateKey", c.getString(0))
                    put("timestampMs", c.getLong(1))
                    put("bpm", c.getInt(2))
                })
            }
        }
        root.put("restingHrs", rhrArr)

        val waterArr = JSONArray()
        rdb.rawQuery("SELECT date_key, ml FROM water_logs ORDER BY date_key ASC", null).use { c ->
            while (c.moveToNext()) {
                waterArr.put(JSONObject().apply {
                    put("dateKey", c.getString(0))
                    put("ml", c.getInt(1))
                })
            }
        }
        root.put("waterLogs", waterArr)

        val stepsArr = JSONArray()
        rdb.rawQuery("SELECT date_key, boot_baseline, latest_boot, steps FROM daily_steps ORDER BY date_key ASC", null).use { c ->
            while (c.moveToNext()) {
                stepsArr.put(JSONObject().apply {
                    put("dateKey", c.getString(0))
                    put("bootBaseline", c.getLong(1))
                    put("latestBoot", c.getLong(2))
                    put("steps", c.getLong(3))
                })
            }
        }
        root.put("dailySteps", stepsArr)

        val checksArr = JSONArray()
        rdb.rawQuery("SELECT date_key, weighed, under_cal, under_na, worked_out FROM daily_checks ORDER BY date_key ASC", null).use { c ->
            while (c.moveToNext()) {
                checksArr.put(JSONObject().apply {
                    put("dateKey", c.getString(0))
                    put("weighed", c.getInt(1))
                    put("underCal", c.getInt(2))
                    put("underNa", c.getInt(3))
                    put("workedOut", c.getInt(4))
                })
            }
        }
        root.put("dailyChecks", checksArr)

        return root
    }

    fun importFullTablesJson(root: JSONObject): Pair<Int, Int> {
        val ver = root.optInt("schemaVersion", 0)
        require(ver >= 2) { "备份文件版本过旧，缺少完整数据表" }

        val db = writableDatabase
        var dietCount = 0
        var weightCount = 0
        db.beginTransaction()
        try {
            root.optJSONObject("profile")?.let { p ->
                val act = ActivityLevel.entries.firstOrNull { it.name == p.optString("activityLevel") } ?: ActivityLevel.LIGHT
                saveProfile(
                    UserProfile(
                        isMale = p.optBoolean("isMale", true),
                        age = p.optInt("age", 18).coerceIn(10, 100),
                        heightCm = p.optInt("heightCm", 175).coerceIn(120, 230),
                        currentWeightKg = p.optDouble("currentWeightKg", 75.0).toFloat().coerceIn(30f, 220f),
                        targetWeightKg = p.optDouble("targetWeightKg", 68.0).toFloat().coerceIn(30f, 220f),
                        dailyDeficitKcal = p.optInt("dailyDeficitKcal", 400).coerceIn(100, 1000),
                        activityLevel = act,
                        highSodiumThresholdMg = p.optInt("highSodiumThresholdMg", 600).coerceIn(200, 3000),
                    )
                )
            }

            listOf("weights", "diet_logs", "workouts", "body_metrics", "favorite_meals", "custom_barcodes", "resting_hr", "water_logs", "daily_steps", "daily_checks")
                .forEach { table -> db.delete(table, null, null) }

            root.optJSONArray("weights")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    insertWeight(o.getString("dateKey"), o.getLong("timestampMs"), o.getDouble("weightKg").toFloat())
                    weightCount += 1
                }
            }
            root.optJSONArray("dietLogs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    insertDietLog(
                        DietLogEntry(
                            id = 0,
                            dateKey = o.getString("dateKey"),
                            timestampMs = o.getLong("timestampMs"),
                            name = o.getString("name"),
                            grams = o.optInt("grams", 100),
                            kcal = o.getInt("kcal"),
                            protein = o.optDouble("protein", 0.0).toFloat(),
                            fat = o.optDouble("fat", 0.0).toFloat(),
                            carbs = o.optDouble("carbs", 0.0).toFloat(),
                            sodiumMg = o.optInt("sodiumMg", 0),
                            barcode = if (o.has("barcode") && !o.isNull("barcode")) o.getString("barcode") else null,
                            mealSlot = MealSlot.fromNameOrDefault(o.optString("mealSlot", "LUNCH")),
                        )
                    )
                    dietCount += 1
                }
            }
            root.optJSONArray("workouts")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    insertWorkout(
                        WorkoutSession(
                            id = 0,
                            dateKey = o.getString("dateKey"),
                            startMs = o.getLong("startMs"),
                            durationSec = o.getLong("durationSec"),
                            avgHr = o.optInt("avgHr", 0),
                            maxHr = o.optInt("maxHr", 0),
                            steps = o.optLong("steps", 0L),
                            activeKcal = o.optInt("activeKcal", 0),
                            fatBurnSec = o.optLong("fatBurnSec", 0L),
                            zoneSummary = o.optString("zoneSummary", ""),
                        )
                    )
                }
            }
            root.optJSONArray("bodyMetrics")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    insertBodyMetric(
                        BodyMetricEntry(
                            id = 0,
                            dateKey = o.getString("dateKey"),
                            timestampMs = o.getLong("timestampMs"),
                            waistCm = o.getDouble("waistCm").toFloat(),
                            neckCm = o.getDouble("neckCm").toFloat(),
                            hipCm = o.optDouble("hipCm", 0.0).toFloat(),
                            bodyFatPct = o.getDouble("bodyFatPct").toFloat(),
                        )
                    )
                }
            }
            root.optJSONArray("favorites")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val cv = ContentValues().apply {
                        put("title", o.getString("title"))
                        put("grams", o.optInt("grams", 150))
                        put("kcal", o.getInt("kcal"))
                        put("protein", o.optDouble("protein", 0.0).toFloat())
                        put("fat", o.optDouble("fat", 0.0).toFloat())
                        put("carbs", o.optDouble("carbs", 0.0).toFloat())
                        put("sodium_mg", o.optInt("sodiumMg", 0))
                        put("default_slot", o.optString("defaultSlot", "LUNCH"))
                        put("use_count", o.optInt("useCount", 1))
                    }
                    db.insertWithOnConflict("favorite_meals", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            root.optJSONArray("customBarcodes")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    saveCustomBarcode(
                        BarcodeProduct(
                            barcode = o.getString("barcode"),
                            name = o.getString("name"),
                            brand = o.optString("brand", ""),
                            quantity = o.optString("quantity", "100g"),
                            kcal = o.getDouble("kcal").toFloat(),
                            protein = o.optDouble("protein", 0.0).toFloat(),
                            fat = o.optDouble("fat", 0.0).toFloat(),
                            carbs = o.optDouble("carbs", 0.0).toFloat(),
                            sodiumMg = if (o.has("sodiumMg") && !o.isNull("sodiumMg")) o.getDouble("sodiumMg").toFloat() else null,
                            isCustom = true,
                        )
                    )
                }
            }
            root.optJSONArray("restingHrs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    insertRestingHr(o.getString("dateKey"), o.getLong("timestampMs"), o.getInt("bpm"))
                }
            }
            root.optJSONArray("waterLogs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    setWaterMl(o.getString("dateKey"), o.getInt("ml"))
                }
            }
            root.optJSONArray("dailySteps")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val cv = ContentValues().apply {
                        put("date_key", o.getString("dateKey"))
                        put("boot_baseline", o.optLong("bootBaseline", -1L))
                        put("latest_boot", o.optLong("latestBoot", -1L))
                        put("steps", o.optLong("steps", 0L))
                    }
                    db.insertWithOnConflict("daily_steps", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            root.optJSONArray("dailyChecks")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    saveChecklist(
                        DailyChecklist(
                            dateKey = o.getString("dateKey"),
                            weighed = o.optInt("weighed", 0) == 1,
                            underCalorie = o.optInt("underCal", 0) == 1,
                            underSodium = o.optInt("underNa", 0) == 1,
                            workedOut = o.optInt("workedOut", 0) == 1,
                        )
                    )
                }
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return dietCount to weightCount
    }
}
