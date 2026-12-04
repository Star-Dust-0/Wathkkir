package com.example.ui.hisn

/**
 * Display only: a long Quran passage shows the surah name instead of the whole text.
 * The full text stays in the asset data; nothing here changes what is stored.
 *
 * The data layer marks a qualifying passage with a leading [[surah:from:to]] tag inside the
 * ornate brackets. A passage qualifies when it is a complete surah or ten ayahs or more.
 * Shorter passages carry no tag and render exactly as stored.
 *
 * Complete surah -> "سورة يس"; part of a surah -> "سورة آل عمران، الآيات ١٩٠–٢٠٠".
 */
object DhikrText {
    private const val AR_DIGITS = "٠١٢٣٤٥٦٧٨٩"
    private const val RANGE_DASH = "\u2013"

    // Surah titles and ayah counts from the Quran source's chapter index (quran.com v4 /chapters).
    private val SURAH_NAMES = arrayOf("الفاتحة", "البقرة", "آل عمران", "النساء", "المائدة", "الأنعام", "الأعراف", "الأنفال", "التوبة", "يونس", "هود", "يوسف", "الرعد", "ابراهيم", "الحجر", "النحل", "الإسراء", "الكهف", "مريم", "طه", "الأنبياء", "الحج", "المؤمنون", "النور", "الفرقان", "الشعراء", "النمل", "القصص", "العنكبوت", "الروم", "لقمان", "السجدة", "الأحزاب", "سبإ", "فاطر", "يس", "الصافات", "ص", "الزمر", "غافر", "فصلت", "الشورى", "الزخرف", "الدخان", "الجاثية", "الأحقاف", "محمد", "الفتح", "الحجرات", "ق", "الذاريات", "الطور", "النجم", "القمر", "الرحمن", "الواقعة", "الحديد", "المجادلة", "الحشر", "الممتحنة", "الصف", "الجمعة", "المنافقون", "التغابن", "الطلاق", "التحريم", "الملك", "القلم", "الحاقة", "المعارج", "نوح", "الجن", "المزمل", "المدثر", "القيامة", "الانسان", "المرسلات", "النبإ", "النازعات", "عبس", "التكوير", "الإنفطار", "المطففين", "الإنشقاق", "البروج", "الطارق", "الأعلى", "الغاشية", "الفجر", "البلد", "الشمس", "الليل", "الضحى", "الشرح", "التين", "العلق", "القدر", "البينة", "الزلزلة", "العاديات", "القارعة", "التكاثر", "العصر", "الهمزة", "الفيل", "قريش", "الماعون", "الكوثر", "الكافرون", "النصر", "المسد", "الإخلاص", "الفلق", "الناس")
    private val AYAH_COUNTS = intArrayOf(7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135, 112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85, 54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13, 14, 11, 11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42, 29, 19, 36, 25, 22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11, 11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6)

    private val BLOCK = Regex("\uFD3F(.*?)\uFD3E", RegexOption.DOT_MATCHES_ALL)
    private val TAG = Regex("^\\[\\[(\\d+):(\\d+):(\\d+)\\]\\]")

    private fun arabicNumeral(n: Int): String = n.toString().map { ch -> AR_DIGITS[ch - '0'] }.joinToString("")

    fun display(raw: String): String {
        if (!raw.contains('\uFD3F')) return raw
        return BLOCK.replace(raw) { m ->
            val inner = m.groupValues[1]
            val tag = TAG.find(inner)
            if (tag == null) {
                "\uFD3F" + inner + "\uFD3E"
            } else {
                val s = tag.groupValues[1].toInt()
                val from = tag.groupValues[2].toInt()
                val to = tag.groupValues[3].toInt()
                val name = SURAH_NAMES.getOrNull(s - 1) ?: ""
                val total = AYAH_COUNTS.getOrNull(s - 1) ?: -1
                if (from == 1 && to == total) "سورة " + name
                else "سورة " + name + "، الآيات " + arabicNumeral(from) + RANGE_DASH + arabicNumeral(to)
            }
        }
    }

    /** The same passage with the display tag removed and the full text kept, for saved copies. */
    fun plain(raw: String): String {
        if (!raw.contains('\uFD3F')) return raw
        return BLOCK.replace(raw) { m ->
            val inner = m.groupValues[1]
            val tag = TAG.find(inner)
            "\uFD3F" + (if (tag == null) inner else inner.substring(tag.range.last + 1)) + "\uFD3E"
        }
    }
}
