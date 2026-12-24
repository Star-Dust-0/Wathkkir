package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.withStyle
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
import com.example.ui.theme.OneUIUpcomingAmber
import com.example.ui.theme.OneUIErrorDark
import com.example.ui.theme.OneUIErrorLight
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
    val latitude by prefs.latitudeFlow.collectAsStateWithLifecycle(30.0444)
    val longitude by prefs.longitudeFlow.collectAsStateWithLifecycle(31.2357)
    val calculationMethodId by prefs.calculationMethodIdFlow.collectAsStateWithLifecycle(1)
    // 0 = today, -1 = yesterday, ... The next day is never offered: a future day has no prayers yet.
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    val cal = remember(offset) { Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) } }
    val dateKey = remember(offset) { PrayerTrackerStore.dateKey(cal) }
    val method = remember(calculationMethodId) { CalculationMethod.INSTANCE.fromId(calculationMethodId) }
    val times = remember(offset, method, latitude, longitude) {
        PrayerAdjustments.calculateAll(context, cal, latitude, longitude, method)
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

    if (showCalendar) {
        TrackerCalendarSheet(
            selected = cal,
            onPick = { picked ->
                offset = daysFromToday(picked)
                showCalendar = false
            },
            onDismiss = { showCalendar = false }
        )
    }

    OneUIScreen(
        title = L10n.t(S.PrayerTrackerTitle),
        subtitle = subtitle,
        onBack = onBack,
        actions = {
            OneUIIconAction(Icons.Outlined.CalendarMonth, L10n.t(S.TrackerPickDay)) { showCalendar = true }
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
            } else {
                // Same left slot on today, dimmed: with it the pair always reads ‹ later | earlier ›.
                // Without it the lone earlier-day arrow sat on the left pointing right, so the header
                // showed two right-pointing arrows and read as a second back button.
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    L10n.t(S.PrayerTrackerNextDay),
                    modifier = Modifier.padding(horizontal = 12.dp).size(24.dp).alpha(0.35f),
                    tint = MaterialTheme.colorScheme.onBackground
                )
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
                    // Two labelled lines instead of one summary (his design): what is done, and what
                    // has come and is still unmarked. A prayer whose time has not come belongs to
                    // neither line - it is not missed - and on a past date every prayer counts.
                    val doneList = came.filter { it in done }
                    val missedList = came.filter { it !in done }
                    val missedColor = if (androidx.compose.foundation.isSystemInDarkTheme()) OneUIErrorDark else OneUIErrorLight
                    if (doneList.isEmpty() && missedList.isEmpty()) {
                        Text(
                            L10n.t(S.PrayerTrackerNothingDue),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 15.sp
                        )
                    } else {
                        if (doneList.isNotEmpty()) SummaryLine(L10n.t(S.PrayerTrackerDoneLine), doneList, OneUIActiveGreen)
                        if (doneList.isNotEmpty() && missedList.isNotEmpty()) Spacer(Modifier.height(10.dp))
                        if (missedList.isNotEmpty()) SummaryLine(L10n.t(S.PrayerTrackerMissedLine), missedList, missedColor)
                    }
                }
            }
        }
    }
}

/** One labelled line of the day's summary: the label bold in [color], the prayers after it in the same colour. */
@Composable
private fun SummaryLine(label: String, prayers: List<Int>, color: androidx.compose.ui.graphics.Color) {
    Text(
        androidx.compose.ui.text.buildAnnotatedString {
            withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)) { append(label) }
            append(" ")
            append(prayers.joinToString("، ") { L10n.t(prayerNameKey(it)) })
        },
        color = color,
        fontSize = 16.sp,
        lineHeight = 22.sp
    )
}

private fun prayerNameKey(prayer: Int) = when (prayer) {
    0 -> S.PrayerFajr
    1 -> S.PrayerDhuhr
    2 -> S.PrayerAsr
    3 -> S.PrayerMaghrib
    else -> S.PrayerIsha
}

private fun formatTime(millis: Long): String {
    // 4.2.5: read the fields instead of building a SimpleDateFormat per call (same "hh:mm" output).
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val h24 = cal.get(Calendar.HOUR_OF_DAY)
    val h12 = if (h24 % 12 == 0) 12 else h24 % 12
    val hm = String.format(Locale.US, "%02d:%02d", h12, cal.get(Calendar.MINUTE))
    val marker = L10n.t(if (cal.get(Calendar.AM_PM) == 0) S.AmMarker else S.PmMarker)
    return "$hm $marker"
}

private fun midnight(c: Calendar): Calendar = (c.clone() as Calendar).apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}

private fun daysFromToday(picked: Calendar): Int {
    val diff = midnight(picked).timeInMillis - midnight(Calendar.getInstance()).timeInMillis
    return Math.round(diff / 86_400_000.0).toInt().coerceAtMost(0)
}

private fun sameDate(a: Calendar, b: Calendar) =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

/** A month grid in a bottom sheet: pick a day to open it in the tracker. Future days are dimmed and
 *  inactive. The day number carries the day's state - green for all five prayers, amber for some,
 *  the normal text colour for none - and today wears the calendar page's rounded accent frame.
 *  Under the grid, a second button lists the amber days of the shown month with the prayers they
 *  are missing, newest day first. The whole sheet scrolls so neither button is ever clipped. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackerCalendarSheet(selected: Calendar, onPick: (Calendar) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val today = remember { Calendar.getInstance() }
    var month by remember {
        mutableStateOf(midnight(selected).apply { set(Calendar.DAY_OF_MONTH, 1) })
    }
    val locale = if (L10n.lang == Lang.AR) Locale("ar", "EG") else Locale.forLanguageTag(L10n.lang.code)
    val revision by PrayerTrackerStore.revision.collectAsStateWithLifecycle()
    val prefs = remember { FajrPreferences(context) }
    val latitude by prefs.latitudeFlow.collectAsStateWithLifecycle(30.0444)
    val longitude by prefs.longitudeFlow.collectAsStateWithLifecycle(31.2357)
    val calculationMethodId by prefs.calculationMethodIdFlow.collectAsStateWithLifecycle(1)
    val atCurrentMonth = month.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
        month.get(Calendar.MONTH) == today.get(Calendar.MONTH)
    fun shift(by: Int) {
        month = (month.clone() as Calendar).apply { add(Calendar.MONTH, by) }
    }
    // The amber days of the month on screen, newest first, each with the prayers still unmarked.
    // A day with all five is green and a day with none is plain, so neither belongs here.
    val amberDays = remember(revision, month.timeInMillis, latitude, longitude, calculationMethodId) {
        val daysInMonth = month.getActualMaximum(Calendar.DAY_OF_MONTH)
        val nowMs = System.currentTimeMillis()
        val todayMid = midnight(today).timeInMillis
        val todayTimes = try {
            val m = com.example.fajr.calculation.CalculationMethod.fromId(calculationMethodId)
            val r = com.example.fajr.calculation.PrayerAdjustments.calculateAll(context, today, latitude, longitude, m)
            longArrayOf(r.fajr, r.dhuhr, r.asr, r.maghrib, r.isha)
        } catch (_: Throwable) { null }
        (daysInMonth downTo 1).mapNotNull { day ->
            val d = (month.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
            val dMid = midnight(d).timeInMillis
            if (dMid > todayMid) return@mapNotNull null
            val isToday = dMid == todayMid
            val key = PrayerTrackerStore.dateKey(d)
            val eligible = (0 until PrayerTrackerStore.PRAYER_COUNT).filter { idx ->
                !isToday || todayTimes == null || nowMs >= todayTimes[idx]
            }
            val missing = eligible.filterNot { PrayerTrackerStore.isDone(context, key, it) }
            val doneCount = (0 until PrayerTrackerStore.PRAYER_COUNT).count { PrayerTrackerStore.isDone(context, key, it) }
            if (missing.isEmpty() || doneCount == 0) null else day to missing
        }
    }
    var summaryOpen by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = cs.surface) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).navigationBarsPadding()
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                // RTL: the earlier month is on the right, so its arrow is the auto-mirrored LEFT one.
                OneUIIconAction(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, L10n.t(S.TrackerPrevMonth)) { shift(-1) }
                Text(
                    com.example.utils.DateFormats.of("MMMM yyyy", locale).format(month.time),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = cs.onSurface
                )
                Box(Modifier.alpha(if (atCurrentMonth) 0.35f else 1f)) {
                    OneUIIconAction(Icons.AutoMirrored.Outlined.KeyboardArrowRight, L10n.t(S.TrackerNextMonth)) {
                        if (!atCurrentMonth) shift(1)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            // Sunday first, like the Hijri calendar screen.
            val firstDow = month.get(Calendar.DAY_OF_WEEK) - 1
            val daysIn = month.getActualMaximum(Calendar.DAY_OF_MONTH)
            val headerCal = Calendar.getInstance()
            Row(Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    headerCal.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY + i)
                    Text(
                        com.example.utils.DateFormats.of("EEEEE", locale).format(headerCal.time),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 13.sp,
                        color = cs.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val rows = (firstDow + daysIn + 6) / 7
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val day = r * 7 + c - firstDow + 1
                        Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                            if (day in 1..daysIn) {
                                val d = (month.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
                                val future = midnight(d).timeInMillis > midnight(today).timeInMillis
                                val isToday = sameDate(d, today)
                                val isSel = sameDate(d, selected)
                                val doneCount = if (future) 0 else remember(revision, d.timeInMillis) {
                                    PrayerTrackerStore.doneSet(context, PrayerTrackerStore.dateKey(d)).size
                                }
                                // 3.7.1 (his notes): the number's colour carries the day's state, so
                                // the recorded-day dot is gone - green when all five prayers are
                                // logged, the One UI warning amber when only some are, the normal
                                // text colour when none. Today wears the calendar page's frame -
                                // 2.dp accent border, 10.dp corners - and keeps its state colour
                                // inside it. The open day sits on the calendar's soft accent wash so
                                // its number stays readable instead of turning white.
                                val framed = isToday
                                val isAmber = amberDays.any { it.first == day }
                                val numColor = when {
                                    future -> cs.onSurface.copy(alpha = 0.3f)
                                    doneCount >= 5 -> OneUIActiveGreen
                                    doneCount > 0 && isAmber -> OneUIUpcomingAmber
                                    doneCount > 0 -> OneUIActiveGreen
                                    else -> cs.onSurface
                                }
                                Box(
                                    Modifier.size(42.dp)
                                        .clip(if (framed) RoundedCornerShape(10.dp) else CircleShape)
                                        .background(if (isSel) cs.primary.copy(alpha = 0.28f) else Color.Transparent)
                                        .then(
                                            if (framed) Modifier.border(2.dp, cs.primary, RoundedCornerShape(10.dp))
                                            else Modifier
                                        )
                                        .clickable(enabled = !future) { onPick(d) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        String.format(Locale.US, "%d", day),
                                        fontSize = 16.sp,
                                        fontWeight = if (isToday || isSel) FontWeight.Bold else FontWeight.Normal,
                                        color = numColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            com.example.ui.oneui.OneUIButton(L10n.t(S.PrayerTrackerToday), { onPick(Calendar.getInstance()) }, Modifier.fillMaxWidth(), false)
            Spacer(Modifier.height(10.dp))
            // His request: the same secondary shape as "اليوم" so today stays the primary action.
            // With no amber day in this month there is nothing to summarise, so it reads dimmed and
            // does nothing, and no empty text ever appears.
            val hasAmber = amberDays.isNotEmpty()
            com.example.ui.oneui.OneUIButton(
                L10n.t(S.PrayerTrackerRemaining),
                { if (hasAmber) summaryOpen = !summaryOpen },
                Modifier.fillMaxWidth().alpha(if (hasAmber) 1f else 0.4f),
                false
            )
            if (hasAmber && summaryOpen) {
                Spacer(Modifier.height(10.dp))
                val comma = if (L10n.lang == Lang.AR) "، " else ", "
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(cs.surfaceVariant.copy(alpha = 0.55f))
                ) {
                    amberDays.forEachIndexed { index, (day, missing) ->
                        if (index > 0) OneUIDivider(12.dp)
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                String.format(Locale.US, "%d", day),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = OneUIUpcomingAmber
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                missing.joinToString(comma) { L10n.t(prayerNameKey(it)) },
                                modifier = Modifier.weight(1f),
                                fontSize = 14.sp,
                                color = cs.onSurface
                            )
                        }
                    }
                }
            }
            // Clear of the gesture bar, which sat over the button in the emulator frame.
            Spacer(Modifier.height(40.dp))
        }
    }
}
