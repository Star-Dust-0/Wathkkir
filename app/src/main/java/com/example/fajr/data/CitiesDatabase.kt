package com.example.fajr.data

// Uncovered city list recovered literally from original APK ak.a.
object CitiesDatabase {
    // The 67 hand-picked cities stay first and keep their exact names. The worldwide list below
    // (GeoNames cities5000, CC BY 4.0, bundled as assets/cities.tsv) is searched behind them.
    val cities = listOf(
        CityItem("مكة المكرمة", "Makkah", "المملكة العربية السعودية", "Saudi Arabia", 21.4225, 39.8262),
        CityItem("المدينة المنورة", "Madinah", "المملكة العربية السعودية", "Saudi Arabia", 24.4672, 39.6112),
        CityItem("الرياض", "Riyadh", "المملكة العربية السعودية", "Saudi Arabia", 24.7136, 46.6753),
        CityItem("جدة", "Jeddah", "المملكة العربية السعودية", "Saudi Arabia", 21.5433, 39.1728),
        CityItem("الدمام", "Dammam", "المملكة العربية السعودية", "Saudi Arabia", 26.4207, 50.0888),
        CityItem("الخبر", "Khobar", "المملكة العربية السعودية", "Saudi Arabia", 26.2172, 50.1971),
        CityItem("أبها", "Abha", "المملكة العربية السعودية", "Saudi Arabia", 18.2164, 42.5053),
        CityItem("تبوك", "Tabuk", "المملكة العربية السعودية", "Saudi Arabia", 28.3835, 36.5662),
        CityItem("الطائف", "Taif", "المملكة العربية السعودية", "Saudi Arabia", 21.2854, 40.4244),
        CityItem("بريدة", "Buraidah", "المملكة العربية السعودية", "Saudi Arabia", 26.326, 43.975),
        CityItem("القاهرة", "Cairo", "مصر", "Egypt", 30.0444, 31.2357),
        CityItem("الإسكندرية", "Alexandria", "مصر", "Egypt", 31.2001, 29.9187),
        CityItem("الجيزة", "Giza", "مصر", "Egypt", 30.0131, 31.2089),
        CityItem("المنصورة", "Mansoura", "مصر", "Egypt", 31.0409, 31.3785),
        CityItem("طنطا", "Tanta", "مصر", "Egypt", 30.7865, 31.0004),
        CityItem("بورسعيد", "Port Said", "مصر", "Egypt", 31.2653, 32.3019),
        CityItem("السويس", "Suez", "مصر", "Egypt", 29.9668, 32.5498),
        CityItem("الأقصر", "Luxor", "مصر", "Egypt", 25.6872, 32.6396),
        CityItem("أسوان", "Aswan", "مصر", "Egypt", 24.0889, 32.8998),
        CityItem("أسيوط", "Asyut", "مصر", "Egypt", 27.1783, 31.1859),
        CityItem("الزقازيق", "Zagazig", "مصر", "Egypt", 30.5877, 31.502),
        CityItem("أبوظبي", "Abu Dhabi", "الإمارات العربية المتحدة", "UAE", 24.4539, 54.3773),
        CityItem("دبي", "Dubai", "الإمارات العربية المتحدة", "UAE", 25.2048, 55.2708),
        CityItem("الشارقة", "Sharjah", "الإمارات العربية المتحدة", "UAE", 25.3463, 55.4209),
        CityItem("عجمان", "Ajman", "الإمارات العربية المتحدة", "UAE", 25.4052, 55.5136),
        CityItem("رأس الخيمة", "Ras Al Khaimah", "الإمارات العربية المتحدة", "UAE", 25.7895, 55.9432),
        CityItem("الكويت", "Kuwait City", "الكويت", "Kuwait", 29.3759, 47.9774),
        CityItem("حولي", "Hawalli", "الكويت", "Kuwait", 29.3328, 48.0283),
        CityItem("الأحمدي", "Ahmadi", "الكويت", "Kuwait", 29.0772, 48.0839),
        CityItem("الدوحة", "Doha", "قطر", "Qatar", 25.2854, 51.531),
        CityItem("الريان", "Al Rayyan", "قطر", "Qatar", 25.2919, 51.4244),
        CityItem("عمّان", "Amman", "الأردن", "Jordan", 31.9454, 35.9284),
        CityItem("الزرقاء", "Zarqa", "الأردن", "Jordan", 32.0608, 36.0942),
        CityItem("إربد", "Irbid", "الأردن", "Jordan", 32.5568, 35.8469),
        CityItem("العقبة", "Aqaba", "الأردن", "Jordan", 29.5321, 35.0063),
        CityItem("القدس الشريف", "Jerusalem", "فلسطين", "Palestine", 31.7683, 35.2137),
        CityItem("غزة", "Gaza", "فلسطين", "Palestine", 31.5017, 34.4668),
        CityItem("رام الله", "Ramallah", "فلسطين", "Palestine", 31.9038, 35.2034),
        CityItem("نابلس", "Nablus", "فلسطين", "Palestine", 32.2211, 35.2544),
        CityItem("بغداد", "Baghdad", "العراق", "Iraq", 33.3152, 44.3661),
        CityItem("أربيل", "Erbil", "العراق", "Iraq", 36.1901, 44.0091),
        CityItem("البصرة", "Basra", "العراق", "Iraq", 30.5081, 47.7835),
        CityItem("الموصل", "Mosul", "العراق", "Iraq", 36.34, 43.13),
        CityItem("الجزائر العاصمة", "Algiers", "الجزائر", "Algeria", 36.7538, 3.0588),
        CityItem("وهران", "Oran", "الجزائر", "Algeria", 35.6971, -0.6308),
        CityItem("قسنطينة", "Constantine", "الجزائر", "Algeria", 36.365, 6.6147),
        CityItem("الرباط", "Rabat", "المغرب", "Morocco", 34.0209, -6.8416),
        CityItem("الدار البيضاء", "Casablanca", "المغرب", "Morocco", 33.5731, -7.5898),
        CityItem("مراكش", "Marrakesh", "المغرب", "Morocco", 31.6295, -7.9811),
        CityItem("فاس", "Fes", "المغرب", "Morocco", 34.0333, -5.0),
        CityItem("طنجة", "Tangier", "المغرب", "Morocco", 35.7595, -5.834),
        CityItem("تونس", "Tunis", "تونس", "Tunisia", 36.8065, 10.1815),
        CityItem("صفاقس", "Sfax", "تونس", "Tunisia", 34.7406, 10.7603),
        CityItem("المنامة", "Manama", "البحرين", "Bahrain", 26.2285, 50.586),
        CityItem("مسقط", "Muscat", "عمان", "Oman", 23.588, 58.3829),
        CityItem("صلالة", "Salalah", "عمان", "Oman", 17.0151, 54.0924),
        CityItem("الخرطوم", "Khartoum", "السودان", "Sudan", 15.5007, 32.5599),
        CityItem("طرابلس", "Tripoli", "ليبيا", "Libya", 32.8872, 13.1913),
        CityItem("بنغازي", "Benghazi", "ليبيا", "Libya", 32.1167, 20.0667),
        CityItem("إسطنبول", "Istanbul", "تركيا", "Turkey", 41.0082, 28.9784),
        CityItem("أنقرة", "Ankara", "تركيا", "Turkey", 39.9334, 32.8597),
        CityItem("لندن", "London", "المملكة المتحدة", "UK", 51.5074, -0.1278),
        CityItem("واشنطن", "Washington D.C.", "الولايات المتحدة", "USA", 38.9072, -77.0369),
        CityItem("نيويورك", "New York", "الولايات المتحدة", "USA", 40.7128, -74.006),
        CityItem("باريس", "Paris", "فرنسا", "France", 48.8566, 2.3522),
        CityItem("برلين", "Berlin", "ألمانيا", "Germany", 52.52, 13.405)
    ).mapIndexed { idx, item -> item.copy(id = -(idx + 1)) }

    private class CuratedEntry(val item: CityItem, val key: String)

    private const val DB_NAME = "cities_v1.db"
    private const val DB_VERSION_KEY = "cities_db_ver"
    private const val DB_VERSION = 1

    @Volatile private var db: android.database.sqlite.SQLiteDatabase? = null
    private val curatedEntries: List<CuratedEntry> by lazy {
        cities.map {
            CuratedEntry(it, norm(it.cityNameAr + " " + it.cityNameEn + " " + it.countryNameAr + " " + it.countryNameEn))
        }
    }

    /** Lower case, no Latin accents, and the Arabic spellings people mix (أإآ/ا، ة/ه، ى/ي) and marks folded. */
    private fun norm(t: String): String {
        val d = java.text.Normalizer.normalize(t.lowercase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD)
        val b = StringBuilder(d.length)
        for (c in d) when {
            Character.getType(c) == Character.NON_SPACING_MARK.toInt() -> {}
            c == '\u0640' || c == '\u200c' || c == '\u200f' || c in '\u064B'..'\u065F' -> {}
            c == 'أ' || c == 'إ' || c == 'آ' || c == 'ٱ' -> b.append('ا')
            c == 'ة' -> b.append('ه')
            c == 'ى' -> b.append('ي')
            c == '\'' || c == '\u2018' || c == '\u2019' || c == '\u02BB' -> {}
            else -> b.append(c)
        }
        return b.toString().trim()
    }

    private fun ftsQuery(normalized: String): String {
        val tokens = ArrayList<String>(4)
        for (raw in normalized.split(' ', '\t', '-', ',', '.')) {
            if (tokens.size >= 8) break
            val sb = StringBuilder(raw.length)
            for (c in raw) if (c.isLetterOrDigit()) sb.append(c)
            if (sb.isNotEmpty()) tokens.add(sb.toString() + "*")
        }
        return tokens.joinToString(" ")
    }

    /** Copies the bundled SQLite FTS4 database once and opens it read-only, off the main thread. Safe to call repeatedly. */
    fun load(context: android.content.Context) {
        if (db?.isOpen == true) return
        synchronized(this) {
            if (db?.isOpen == true) return
            val app = context.applicationContext
            try {
                val dbFile = app.getDatabasePath(DB_NAME)
                val prefs = app.getSharedPreferences("cities_db_meta", android.content.Context.MODE_PRIVATE)
                val installedVer = prefs.getInt(DB_VERSION_KEY, 0)
                if (!dbFile.exists() || dbFile.length() == 0L || installedVer != DB_VERSION) {
                    dbFile.parentFile?.mkdirs()
                    val tmpFile = java.io.File(dbFile.parentFile, "$DB_NAME.tmp")
                    app.assets.open("cities.db").use { input ->
                        java.io.FileOutputStream(tmpFile).use { output ->
                            input.copyTo(output, 16 * 1024)
                        }
                    }
                    if (dbFile.exists()) dbFile.delete()
                    if (!tmpFile.renameTo(dbFile)) {
                        tmpFile.copyTo(dbFile, overwrite = true)
                        tmpFile.delete()
                    }
                    prefs.edit().putInt(DB_VERSION_KEY, DB_VERSION).apply()
                }
                db = android.database.sqlite.SQLiteDatabase.openDatabase(
                    dbFile.path,
                    null,
                    android.database.sqlite.SQLiteDatabase.OPEN_READONLY or android.database.sqlite.SQLiteDatabase.NO_LOCALIZED_COLLATORS
                )
            } catch (t: Throwable) {
                android.util.Log.w("CitiesDatabase", "worldwide city database unavailable", t)
            }
        }
    }

    fun isLoaded(): Boolean = db?.isOpen == true

    fun searchCities(query: String): List<CityItem> {
        val q = norm(query)
        if (q.isEmpty()) return cities
        val words = q.split(' ').filter { it.isNotEmpty() }
        val result = ArrayList<CityItem>(50)
        // Curated rows first; worldwide rows within 0.1 degrees were pre-excluded when building cities.db.
        for (e in curatedEntries) {
            if (words.all { e.key.contains(it) }) result.add(e.item)
        }
        val activeDb = db?.takeIf { it.isOpen } ?: return result.take(50)
        val remaining = 50 - result.size
        if (remaining <= 0) return result.take(50)
        val match = ftsQuery(q)
        if (match.isEmpty()) return result
        val sql = "SELECT c.id, CASE WHEN c.name_ar = '' THEN c.name_en ELSE c.name_ar END, " +
            "c.name_en, co.name_ar, co.name_en, c.lat, c.lon " +
            "FROM cities_fts f " +
            "JOIN cities c ON c.id = f.docid " +
            "JOIN countries co ON co.cc = c.cc " +
            "WHERE cities_fts MATCH ? " +
            "ORDER BY c.id ASC LIMIT ?"
        try {
            activeDb.rawQuery(sql, arrayOf(match, remaining.toString())).use { cur ->
                while (cur.moveToNext()) {
                    result.add(
                        CityItem(
                            cityNameAr = cur.getString(1),
                            cityNameEn = cur.getString(2),
                            countryNameAr = cur.getString(3),
                            countryNameEn = cur.getString(4),
                            latitude = cur.getDouble(5),
                            longitude = cur.getDouble(6),
                            id = cur.getInt(0)
                        )
                    )
                }
            }
        } catch (t: Throwable) {
            android.util.Log.w("CitiesDatabase", "FTS city query failed for '$match'", t)
        }
        return result
    }
}
