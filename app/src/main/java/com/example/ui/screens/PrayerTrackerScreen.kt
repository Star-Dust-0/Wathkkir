package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fajr.calculation.CalculationMethod
import com.example.fajr.calculation.PrayerAdjustments
import com.example.fajr.data.FajrPreferences
import com.example.ui.i18n.L10n
import com.example.ui.i18n.Lang
import com.example.ui.i18n.S
import com.example.ui.oneui.OneUICard
import com.example.ui.oneui.OneUIDivider
import com.example.ui.oneui.OneUIIconAction
import com.example.ui.oneui.OneUIRow
import com.example.ui.oneui.OneUIScreen
import com.example.ui.oneui.SectionLabel
import com.example.ui.oneui.Text
import com.example.ui.theme.OneUIActiveGreen
import com.example.utils.PrayerTrackerStore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 3.7.0 (his request): متتبع الصلوات - a One UI checklist of the day's prayers, kept per date so
 * he can walk back to earlier days, with a summary of the prayers that came in and are still
 * unmarked. The adhan and iqama notifications carry the same "تم أداء الصلاة" action, which
 * writes straight into [PrayerTrackerStore].
 */
@Composable
fun PrayerTrackerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { FajrPreferences(context) }
    // 0 = today, -1 = yesterday, ... The next day is never offered: a future day has no prayers yet.
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val cal = remember(offset) { Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) } }
    val dateKey = remember(offset) { PrayerTrackerStore.dateKey(cal) }
    val method = remember { CalculationMethod.INSTANCE.fromId(prefs.calculationMethodId) }
    val times = remember(offset, method) {
        PrayerAdjustments.calculateAll(context, cal, prefs.latitude, prefs.longitude, method)
    }
    val revision by PrayerTrackerStore.revision.collectAsStateWithLifecycle()
    val done = remember(dateKey, revision) { PrayerTrackerStore.doneSet(context, dateKey) }

    val prayerTimes = remember(times) { listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha) }
    val now = System.currentTimeMillis()
    val came = remember(prayerTimes, offset, now) {
        prayerTimes.indices.filter { offset < 0 || prayerTimes[it] <= now }
    }
    val remaining = came.filter { it !in done }

    val dateLabel = remember(dateKey) {
        if (L10n.lang == Lang.AR) SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar", "EG")).format(cal.time)
        else SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag(L10n.lang.code)).format(cal.time)
    }
    val subtitle = if (offset == 0) dateLabel + " · " + L10n.t(S.PrayerTrackerToday) else dateLabel

    OneUIScreen(
        title = L10n.t(S.PrayerTrackerTitle),
        subtitle = subtitle,
        onBack = onBack,
        actions = {
            // Arabic RTL: an earlier day sits to the RIGHT and a later day to the LEFT, so the
            // auto-mirrored arrows are the other way round from the LTR instinct - "previous" is the
            // auto-mirrored LEFT arrow (it points right in RTL), "next" the auto-mirrored RIGHT one.
            OneUIIconAction(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, L10n.t(S.PrayerTrackerPrevDay)) {
                offset -= 1
            }
            if (offset < 0) {
                OneUIIconAction(Icons.Outlined.Today, L10n.t(S.PrayerTrackerToday)) { offset = 0 }
                // Never offer a day after today: there is nothing to show there.
                OneUIIconAction(Icons.AutoMirrored.Outlined.KeyboardArrowRight, L10n.t(S.PrayerTrackerNextDay)) {
                    offset += 1
                }
            }
        }
    ) {
        item(key = "tracker-label") { SectionLabel(L10n.t(S.PrayerTrackerTitle)) }
        item(key = "tracker-list") {
            OneUICard {
                (0 until PrayerTrackerStore.PRAYER_COUNT).forEachIndexed { index, prayer ->
                    if (index > 0) OneUIDivider(70.dp)
                    val hasCome = prayer in came
                    val isDone = prayer in done
                    val name = L10n.t(prayerNameKey(prayer))
                    OneUIRow(
                        title = name,
                        summary = if (hasCome) formatTime(prayerTimes[prayer]) else L10n.t(S.PrayerTrackerNotYet),
                        titleColor = when {
                            isDone -> OneUIActiveGreen
                            hasCome -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        // The trailing status icon is the only mark on the row: the leading badge that
                        // repeated it was removed on his instruction (it read as a second checkbox).
                        trailing = {
                            if (hasCome) {
                                Icon(
                                    if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = if (isDone) L10n.t(S.PrayerTrackerDone) else L10n.t(S.PrayerDone),
                                    tint = if (isDone) OneUIActiveGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        },
                        onClick = if (hasCome) {
                            { PrayerTrackerStore.toggle(context, dateKey, prayer) }
                        } else null
                    )
                }
            }
        }
        item(key = "tracker-summary") {
            OneUICard {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        L10n.t(S.PrayerTrackerSummary),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    if (remaining.isEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.CheckCircle, null, tint = OneUIActiveGreen, modifier = Modifier.size(22.dp))
                            Text(
                                if (came.isEmpty()) L10n.t(S.PrayerTrackerNoPrayers) else L10n.t(S.PrayerTrackerAllDone),
                                color = OneUIActiveGreen,
                                fontSize = 17.sp
                            )
                        }
                    } else {
                        Text(
                            remaining.joinToString("، ") { L10n.t(prayerNameKey(it)) },
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 17.sp
                        )
                    }
                }
            }
        }
    }
}

private fun prayerNameKey(prayer: Int) = when (prayer) {
    0 -> S.PrayerFajr
    1 -> S.PrayerDhuhr
    2 -> S.PrayerAsr
    3 -> S.PrayerMaghrib
    else -> S.PrayerIsha
}

private fun formatTime(millis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val hm = SimpleDateFormat("hh:mm", Locale.US).format(cal.time)
    val marker = L10n.t(if (cal.get(Calendar.AM_PM) == 0) S.AmMarker else S.PmMarker)
    return "$hm $marker"
}
