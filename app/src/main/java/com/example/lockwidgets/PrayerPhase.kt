package com.example.lockwidgets

import androidx.compose.runtime.Immutable

/**
 * Shared, clock-injected countdown state. Fixed iqama delays are unchanged.
 *
 * 4.2.5: [equals]/[hashCode] are by value and the type is marked [Immutable], so a
 * `derivedStateOf` over it (the prayer screen's phase) compares structurally instead of by
 * reference identity and stops invalidating the whole screen once per second.
 * The fields stay `@JvmField` because tools/parity/tests/Parity.java reads them by reflection.
 */
@Immutable
class PrayerPhase private constructor(
    @JvmField val targetIndex: Int,
    @JvmField val previousIndex: Int,
    @JvmField val start: Long,
    @JvmField val target: Long,
    @JvmField val iqama: Boolean,
) {
    fun label(names: Array<String>, code: String): String =
        if (iqama) iqamaFor(code, names[targetIndex]) else names[targetIndex]

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PrayerPhase) return false
        return targetIndex == other.targetIndex && previousIndex == other.previousIndex &&
            start == other.start && target == other.target && iqama == other.iqama
    }

    override fun hashCode(): Int {
        var result = targetIndex
        result = 31 * result + previousIndex
        result = 31 * result + (start xor (start ushr 32)).toInt()
        result = 31 * result + (target xor (target ushr 32)).toInt()
        result = 31 * result + if (iqama) 1 else 0
        return result
    }

    override fun toString(): String =
        "PrayerPhase(target=$targetIndex, previous=$previousIndex, start=$start, target=$target, iqama=$iqama)"

    companion object {
        /** 4.0 (his decision): a per-prayer setting, 0 = no iqama for that prayer. */
        @JvmStatic
        fun iqamaMinutes(prayer: Int): Int = IqamaMinutes.get(prayer)

        @JvmStatic
        fun window(today: LongArray, yesterday: LongArray?, now: Long, friday: Boolean): LongArray? {
            for (i in 5 downTo 0) {
                val gap = iqamaMinutes(i) * 60000L
                val end = today[i] + gap
                if (gap > 0 && !(friday && i == 2) && today[i] <= now && now < end)
                    return longArrayOf(i.toLong(), today[i], end)
            }
            val lastGap = iqamaMinutes(5) * 60000L
            if (yesterday != null && lastGap > 0 && yesterday[5] <= now && now < yesterday[5] + lastGap)
                return longArrayOf(5, yesterday[5], yesterday[5] + lastGap)
            return null
        }

        @JvmStatic
        fun resolve(today: LongArray, yesterday: LongArray, tomorrow: LongArray, now: Long, friday: Boolean, includeSunrise: Boolean): PrayerPhase {
            val w = window(today, yesterday, now, friday)
            if (w != null) return PrayerPhase(w[0].toInt(), w[0].toInt(), w[1], w[2], true)
            var previous = 5
            var start = yesterday[5]
            for (i in 0 until 6) {
                if (i == 1 && !includeSunrise) continue
                if (today[i] > now) return PrayerPhase(i, previous, start, today[i], false)
                previous = i
                start = today[i]
            }
            return PrayerPhase(0, 5, today[5], tomorrow[0], false)
        }

        @JvmStatic
        fun iqamaLabel(code: String): String {
            if (code.startsWith("ar")) return "الإقامة"
            if (code.startsWith("fr")) return "Iqama"
            if (code.startsWith("de")) return "Iqama"
            if (code.startsWith("tr")) return "Kamet"
            if (code.startsWith("ur")) return "اقامت"
            if (code.startsWith("id")) return "Iqamah"
            if (code.startsWith("ru")) return "Икама"
            return "Iqama"
        }

        /** "Iqama Dhuhr" in other languages; Arabic needs the preposition: الإقامة للظهر (ل + الظهر = للظهر). */
        @JvmStatic
        fun iqamaFor(code: String, name: String?): String {
            if (code.startsWith("ar")) {
                val n = name ?: ""
                return "الإقامة " + (if (n.startsWith("ال")) "لل" + n.substring(2) else "ل$n")
            }
            return iqamaLabel(code) + " " + name
        }
    }
}
