package com.watchdemo.sensor.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.FileOutputStream

/**
 * Read-only offline nutrition database bundled in assets/nutrition.db:
 * - 1,662 foods from China Food Composition Table (6th Ed.) + GI
 * - 2,086 real China 69-barcode packaged foods/snacks from Open Food Facts
 */
class NutritionDatabase(context: Context) {

    companion object {
        private const val ASSET_NAME = "nutrition.db"
        private const val DB_FILE_NAME = "nutrition_bundled_v1.db"
        private const val PREFS_NAME = "nutrition_db_meta"
        private const val KEY_ASSET_VERSION = "asset_version"
        private const val ASSET_DB_VERSION = 2
    }

    private val appContext = context.applicationContext
    private var db: SQLiteDatabase? = null

    @Synchronized
    private fun getReadableDb(): SQLiteDatabase {
        val existing = db
        if (existing != null && existing.isOpen) return existing

        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val installedVer = prefs.getInt(KEY_ASSET_VERSION, 0)
        val targetFile: File = appContext.getDatabasePath(DB_FILE_NAME)
        if (!targetFile.exists() || installedVer < ASSET_DB_VERSION) {
            targetFile.parentFile?.mkdirs()
            val tmpFile = File(targetFile.parentFile, "$DB_FILE_NAME.tmp")
            appContext.assets.open(ASSET_NAME).use { input ->
                FileOutputStream(tmpFile).use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                    output.fd.sync()
                }
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
            prefs.edit().putInt(KEY_ASSET_VERSION, ASSET_DB_VERSION).apply()
        }
        return SQLiteDatabase.openDatabase(
            targetFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY,
        ).also { db = it }
    }

    fun getCategories(): List<String> {
        val list = mutableListOf<String>()
        val sql = "SELECT category FROM foods GROUP BY category ORDER BY COUNT(*) DESC"
        getReadableDb().rawQuery(sql, null).use { c ->
            while (c.moveToNext()) {
                list.add(c.getString(0))
            }
        }
        return list
    }

    fun getCounts(): Pair<Int, Int> {
        var foods = 0
        var barcodes = 0
        val rdb = getReadableDb()
        rdb.rawQuery("SELECT COUNT(*) FROM foods", null).use { c ->
            if (c.moveToFirst()) foods = c.getInt(0)
        }
        rdb.rawQuery("SELECT COUNT(*) FROM barcode_foods", null).use { c ->
            if (c.moveToFirst()) barcodes = c.getInt(0)
        }
        return foods to barcodes
    }

    fun searchFoods(
        query: String = "",
        category: String? = null,
        filterMode: String = "ALL", // ALL, HIGH_SODIUM, LOW_SODIUM
        highSodiumThreshold: Int = 600,
        limit: Int = 40,
    ): List<FoodItem> {
        val where = mutableListOf<String>()
        val args = mutableListOf<String>()

        val q = query.trim().lowercase()
        if (q.isNotEmpty()) {
            where.add("search_key LIKE ?")
            args.add("%$q%")
        }
        if (!category.isNullOrBlank()) {
            where.add("category = ?")
            args.add(category)
        }
        when (filterMode) {
            "HIGH_SODIUM" -> {
                where.add("sodium_mg IS NOT NULL AND sodium_mg >= ?")
                args.add(highSodiumThreshold.toString())
            }
            "LOW_SODIUM" -> {
                where.add("sodium_mg IS NOT NULL AND sodium_mg <= 120")
            }
        }

        val whereClause = if (where.isEmpty()) "" else "WHERE " + where.joinToString(" AND ")
        val orderBy = when {
            filterMode == "HIGH_SODIUM" -> "ORDER BY sodium_mg DESC, kcal DESC"
            filterMode == "LOW_SODIUM" -> "ORDER BY sodium_mg ASC, kcal ASC"
            q.isNotEmpty() -> "ORDER BY CASE WHEN name LIKE ? THEN 0 ELSE 1 END, LENGTH(name) ASC"
            else -> "ORDER BY id ASC"
        }
        if (filterMode != "HIGH_SODIUM" && filterMode != "LOW_SODIUM" && q.isNotEmpty()) {
            args.add("%$q%")
        }

        val sql = """
            SELECT id, food_code, name, category, sub_category, kcal, kj, protein, fat, carbs, fiber, sodium_mg, potassium_mg, gi
            FROM foods
            $whereClause
            $orderBy
            LIMIT $limit
        """.trimIndent()

        val result = mutableListOf<FoodItem>()
        getReadableDb().rawQuery(sql, args.toTypedArray()).use { c ->
            while (c.moveToNext()) {
                result.add(
                    FoodItem(
                        id = c.getLong(0),
                        foodCode = c.getString(1),
                        name = c.getString(2),
                        category = c.getString(3),
                        subCategory = c.getString(4),
                        kcal = c.getFloat(5),
                        kj = c.getFloat(6),
                        protein = c.getFloat(7),
                        fat = c.getFloat(8),
                        carbs = c.getFloat(9),
                        fiber = c.getFloat(10),
                        sodiumMg = if (c.isNull(11)) null else c.getFloat(11),
                        potassiumMg = if (c.isNull(12)) null else c.getFloat(12),
                        gi = if (c.isNull(13)) null else c.getInt(13),
                    )
                )
            }
        }
        return result
    }

    fun searchBarcodes(digits: String, limit: Int = 15): List<BarcodeProduct> {
        val clean = digits.filter { it.isDigit() }
        val sql: String
        val args: Array<String>
        if (clean.isEmpty()) {
            sql = """
                SELECT barcode, name, brand, quantity, kcal, protein, fat, carbs, sodium_mg
                FROM barcode_foods
                ORDER BY scans DESC
                LIMIT $limit
            """.trimIndent()
            args = emptyArray()
        } else {
            sql = """
                SELECT barcode, name, brand, quantity, kcal, protein, fat, carbs, sodium_mg
                FROM barcode_foods
                WHERE barcode = ? OR barcode LIKE ? OR barcode LIKE ?
                ORDER BY CASE WHEN barcode = ? THEN 0 WHEN barcode LIKE ? THEN 1 ELSE 2 END, scans DESC
                LIMIT $limit
            """.trimIndent()
            args = arrayOf(clean, "$clean%", "%$clean", clean, "$clean%")
        }

        val result = mutableListOf<BarcodeProduct>()
        getReadableDb().rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                result.add(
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
                        isCustom = false,
                    )
                )
            }
        }
        return result
    }

    fun close() {
        db?.close()
        db = null
    }
}
