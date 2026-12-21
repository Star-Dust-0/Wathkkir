package com.example.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.fajr.calculation.CalculationMethod
import com.example.fajr.calculation.PrayerAdjustments
import com.example.fajr.data.FajrPreferences
import com.example.lockwidgets.HomeWidgets
import com.example.ui.i18n.L10n
import com.example.ui.i18n.S
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object WidgetUpdater {
    fun updateAll(context: Context) {
        HomeWidgets.updateAll(context)
        try { pushFaceWidget(context, FaceWidgetReceiver.PAGE_ID_PRAYER) } catch (e: Exception) {}
    }

    /** Re-renders one Home widget family plus the face widget - used by a provider's own onUpdate so
     *  adding or updating a single widget no longer redraws every Home widget. */
    fun updateKind(context: Context, kind: String) {
        HomeWidgets.updateAll(context, false, kind)
        try { pushFaceWidget(context, FaceWidgetReceiver.PAGE_ID_PRAYER) } catch (e: Exception) {}
    }

    /** Face-widget push only - used by the minute pulse, which already updates home widgets itself. */
    fun updateFace(context: Context) {
        try { pushFaceWidget(context, FaceWidgetReceiver.PAGE_ID_PRAYER) } catch (e: Exception) { android.util.Log.w("WathakkerHome", "face widget push failed", e) }
    }

    private fun formatTime(millis: Long): String {
        val cal = Calendar.getInstance(); cal.timeInMillis = millis
        val lx0 = L10n
        val ampm = if (cal.get(Calendar.AM_PM) == 0) lx0.t(S.AmMarker) else lx0.t(S.PmMarker)
        return SimpleDateFormat("h:mm", Locale.US).format(cal.time) + " " + ampm
    }

    data class PrayerState(val names: List<String>, val times: List<Long>, val nextIndex: Int, val nextName: String, val nextMillis: Long, val prevName: String, val prevMillis: Long, val city: String)

    private fun compactRemaining(j: Long, str: String): String {
        var i = (j / 60000).toInt(); if (i < 0) i = 0
        val i2 = i / 60; val i3 = i % 60
        if (str.startsWith("ar")) {
            val sb = StringBuilder()
            if (i2 > 0) { sb.append(i2); sb.append(" س ") }
            sb.append(i3); sb.append(" د")
            return sb.toString()
        }
        val str3: String; val str2: String
        if (str.startsWith("tr")) { str3 = "sa"; str2 = "dk" }
        else if (str.startsWith("id")) { str3 = "jam"; str2 = "mnt" }
        else if (str.startsWith("ru")) { str3 = "ч"; str2 = "мин" }
        else if (str.startsWith("ur")) { str3 = "گھنٹے"; str2 = "منٹ" }
        else { str2 = if (str.startsWith("en")) "m" else "min"; str3 = "h" }
        val sb3 = StringBuilder()
        if (i2 > 0) sb3.append(i2).append(" ").append(str3).append(" ")
        sb3.append(i3); sb3.append(" "); sb3.append(str2)
        return sb3.toString()
    }

    private fun computeState(context: Context): PrayerState {
        val fajrPreferences = FajrPreferences(context)
        val calculationMethodFromId = CalculationMethod.fromId(fajrPreferences.calculationMethodId)
        val jCurrentTimeMillis = System.currentTimeMillis()
        val calendar = Calendar.getInstance(); calendar.timeInMillis = jCurrentTimeMillis
        val dayPrayerTimesCalculateAll = PrayerAdjustments.calculateAll(context, calendar, fajrPreferences.latitude, fajrPreferences.longitude, calculationMethodFromId)
        val listAsList = listOf(dayPrayerTimesCalculateAll.fajr, dayPrayerTimesCalculateAll.sunrise, dayPrayerTimesCalculateAll.dhuhr, dayPrayerTimesCalculateAll.asr, dayPrayerTimesCalculateAll.maghrib, dayPrayerTimesCalculateAll.isha)
        L10n.init(context)
        val str = L10n.lang.code
        val list = mutableListOf(L10n.t(S.PrayerFajr), L10n.t(S.PrayerShuruq), L10n.t(S.PrayerDhuhr), L10n.t(S.PrayerAsr), L10n.t(S.PrayerMaghrib), L10n.t(S.PrayerIsha))
        if (calendar.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) list[2] = L10n.t(S.PrayerJumuah)
        var i4 = listAsList.indexOfFirst { it > jCurrentTimeMillis }
        val j: Long; val str5: String; val i2: Int
        if (i4 == -1) {
            val calendar2 = calendar.clone() as Calendar; calendar2.add(Calendar.DAY_OF_YEAR, 1)
            j = PrayerAdjustments.calculateAll(context, calendar2, fajrPreferences.latitude, fajrPreferences.longitude, calculationMethodFromId).fajr
            str5 = list[0]; i2 = 0
        } else {
            j = listAsList[i4]; str5 = list[i4]; i2 = i4
        }
        val iNextIndex = listAsList.indexOfLast { it <= jCurrentTimeMillis }
        val jLongValue2: Long; val str3: String
        if (iNextIndex == -1) {
            val calendar3 = calendar.clone() as Calendar; calendar3.add(Calendar.DAY_OF_YEAR, -1)
            jLongValue2 = PrayerAdjustments.calculateAll(context, calendar3, fajrPreferences.latitude, fajrPreferences.longitude, calculationMethodFromId).isha
            str3 = list[5]
        } else {
            jLongValue2 = listAsList[iNextIndex]; str3 = list[iNextIndex]
        }
        return PrayerState(list, listAsList, i2, str5, j, str3, jLongValue2, fajrPreferences.getCityNameLocalized(str))
    }

    private fun faceRemaining(str: String, str2: String, str3: String): String {
        if (str3.startsWith("ar")) return "باقي على صلاة $str $str2"
        if (str3.startsWith("ur")) return "باقی $str $str2"
        if (str3.startsWith("fr")) return "$str dans $str2"
        if (str3.startsWith("de")) return "$str in $str2"
        if (str3.startsWith("es")) return "$str en $str2"
        if (str3.startsWith("it")) return "$str tra $str2"
        if (!str3.startsWith("tr")) {
            return if (str3.startsWith("id")) "$str dalam $str2" else if (str3.startsWith("ru")) "$str через $str2" else if (str3.startsWith("pt")) "$str em $str2" else "$str in $str2"
        }
        return "$str: $str2 kaldı"
    }

    private fun launchIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildFace(context: Context, prayerState: PrayerState, str: String, i: Int, i2: Int): RemoteViews {
        val remoteViews = RemoteViews(context.packageName, i2)
        remoteViews.setTextViewText(R.id.facewidget_prayer_name, prayerState.nextName)
        remoteViews.setTextViewText(R.id.facewidget_prayer_time, formatTime(prayerState.nextMillis))
        remoteViews.setTextViewText(R.id.facewidget_remaining, str)
        remoteViews.setProgressBar(R.id.facewidget_progress, 100, i, false)
        remoteViews.setOnClickPendingIntent(R.id.facewidget_root, launchIntent(context))
        return remoteViews
    }

    fun pushFaceWidget(context: Context, str: String) {
        if (str == FaceWidgetReceiver.PAGE_ID_PRAYER) {
            val prayerState = computeState(context)
            val jCurrentTimeMillis = System.currentTimeMillis()
            var nextMillis = prayerState.nextMillis - prayerState.prevMillis
            if (nextMillis < 1) nextMillis = 1
            val iR = (((jCurrentTimeMillis - prayerState.prevMillis) * 100) / nextMillis).toInt().coerceIn(0, 100)
            val strFaceRemaining = faceRemaining(prayerState.nextName, compactRemaining(prayerState.nextMillis - jCurrentTimeMillis), L10n.lang.code)
            val intent = Intent(FaceWidgetReceiver.ACTION_RESPONSE)
            intent.setPackage("com.android.systemui")
            intent.putExtra("package", context.packageName)
            intent.putExtra("pageId", str)
            intent.putExtra("show", true)
            intent.putExtra("origin", buildFace(context, prayerState, strFaceRemaining, iR, R.layout.facewidget_prayer))
            intent.putExtra("aod", buildFace(context, prayerState, strFaceRemaining, iR, R.layout.facewidget_prayer_aod))
            context.sendBroadcast(intent)
        }
    }

    private fun compactRemaining(j: Long): String = compactRemaining(j, L10n.lang.code)
}
