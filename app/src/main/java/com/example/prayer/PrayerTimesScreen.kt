package com.example.prayer

import android.content.Context
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.background
import com.example.utils.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import com.example.utils.plainClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FilterDrama
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.foundation.layout.offset
import com.example.ui.oneui.OneUIDimens
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.example.ui.oneui.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fajr.calculation.CalculationMethod
import com.example.fajr.data.FajrPreferences
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.outlined.Brightness2
import androidx.compose.material.icons.outlined.Brightness3
import androidx.compose.material.icons.outlined.Brightness5
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import com.example.prayer.alerts.PrayerAlertScheduler
import com.example.prayer.alerts.PrayerAlertStore
import com.example.fajr.calculation.PrayerAdjustments
import com.example.fajr.calculation.PrayerTimesCalculator
import com.example.fajr.ui.CitySearchDialog
import com.example.ui.oneui.OneUICard
import com.example.ui.oneui.OneUIDivider
import com.example.ui.oneui.OneUIProgressBar
import com.example.ui.oneui.OneUIIconAction
import com.example.ui.oneui.FrostSpec
import com.example.ui.oneui.LocalHazeState
import com.example.ui.oneui.OneUIScreen
import com.example.ThemeSettings
import com.example.ui.theme.OneUIActiveGreen
import com.example.ui.theme.OneUITimeCyan
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import com.example.ui.i18n.L10n
import com.example.ui.i18n.S
import com.example.ui.i18n.Lang

@Composable
fun SavedCity(): String {
    val context = LocalContext.current
    val prefs = remember(context) { FajrPreferences(context) }
    return prefs.cityNameFlow.collectAsStateWithLifecycle("القاهرة").value
}

@Composable
fun PrayerTimesScreen(onQibla: (() -> Unit)? = null, onMenu: (() -> Unit)? = null, onLocation: (() -> Unit)? = null) {
    val context: Context = LocalContext.current
    val prefs = remember { FajrPreferences(context) }
    // Same instance the rest of the app uses (ViewModelStore-scoped), so a refresh started here
    // also updates the state every other screen reads.
    val fajrVm: com.example.fajr.ui.FajrViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val latitude by prefs.latitudeFlow.collectAsStateWithLifecycle(30.0444)
    val longitude by prefs.longitudeFlow.collectAsStateWithLifecycle(31.2357)
    val city by prefs.cityNameFlow.collectAsStateWithLifecycle("القاهرة")
    val country by prefs.countryNameFlow.collectAsStateWithLifecycle("مصر")
    val calculationMethodId by prefs.calculationMethodIdFlow.collectAsStateWithLifecycle(1)
    var showCitySearch by remember { mutableStateOf(false) }
    var alertDialogPrayer by remember { mutableStateOf<Int?>(null) }
    var bellTick by remember { mutableIntStateOf(0) }
    // 1 Hz tick for the countdown only. Scoped to RESUMED so backgrounding stops all 1s wakeups.
    val nowState = remember { mutableLongStateOf(System.currentTimeMillis()) }
    // Real refresh when returning from Settings / Location & calculation (city, method,
    // offsets, optional rows, bells) instead of relying on the per-second recomposition.
    var resumeTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            while (true) {
                nowState.longValue = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(resumeTick) {
                // Opening or coming back to this screen refreshes an old fix, so the times are never
        // computed from coordinates the user has left behind.
        fajrVm.refreshLocationIfStale()
    }

    val method = remember(calculationMethodId) { CalculationMethod.INSTANCE.fromId(calculationMethodId) }
    // Heavy astronomy math: once per day/location/method, not every second of countdown.
    // 4.2.5: the per-second tick used to recompose this whole screen once a second because the
    // minute value was read in the composition body. derivedStateOf only reports a change when the
    // minute actually flips.
    val minuteTick by remember { derivedStateOf { nowState.longValue / 60_000L } }
    val dayKey = remember(minuteTick) {
        Calendar.getInstance().apply { timeInMillis = minuteTick * 60_000L }
            .let { it.get(Calendar.YEAR) * 1000 + it.get(Calendar.DAY_OF_YEAR) }
    }
    val cal = remember(dayKey) { Calendar.getInstance().apply { timeInMillis = minuteTick * 60_000L } }
    val days = remember(dayKey, latitude, longitude, method, resumeTick) {
        val todayCal = Calendar.getInstance()
        val t = PrayerAdjustments.calculateAll(context, todayCal, latitude, longitude, method)
        val tomorrowCal = todayCal.clone() as Calendar
        tomorrowCal.add(Calendar.DAY_OF_YEAR, 1)
        val tm = PrayerAdjustments.calculateAll(context, tomorrowCal, latitude, longitude, method)
        val yesterdayCal = todayCal.clone() as Calendar
        yesterdayCal.add(Calendar.DAY_OF_YEAR, -1)
        val y = PrayerAdjustments.calculateAll(context, yesterdayCal, latitude, longitude, method)
        Triple(t, tm, y)
    }
    val today = days.first
    val nightLen = (days.second.fajr - today.maghrib).coerceAtLeast(1L)
    val ordered: List<Triple<String, Long, ImageVector>> = remember(days, cal, L10n.lang) {
        val dhuhr = if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) L10n.t(S.PrayerJumuah) else L10n.t(S.PrayerDhuhr)
        listOf(
            Triple(L10n.t(S.PrayerFajr), today.fajr, Icons.Outlined.WbTwilight),
            Triple(L10n.t(S.PrayerShuruq), today.sunrise, Icons.Outlined.WbSunny),
            Triple(dhuhr, today.dhuhr, Icons.Outlined.LightMode),
            Triple(L10n.t(S.PrayerAsr), today.asr, Icons.Outlined.FilterDrama),
            Triple(L10n.t(S.PrayerMaghrib), today.maghrib, Icons.Outlined.NightsStay),
            Triple(L10n.t(S.PrayerIsha), today.isha, Icons.Outlined.DarkMode)
        )
    }
    val prayerArrays = remember(days) {
        val t = days.first; val y = days.third; val tm = days.second
        Triple(
            longArrayOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha),
            longArrayOf(y.fajr, y.sunrise, y.dhuhr, y.asr, y.maghrib, y.isha),
            longArrayOf(tm.fajr, tm.sunrise, tm.dhuhr, tm.asr, tm.maghrib, tm.isha)
        )
    }
    val phaseState = remember(days, L10n.lang, cal) {
        androidx.compose.runtime.derivedStateOf {
            com.example.lockwidgets.PrayerPhase.resolve(
                prayerArrays.first, prayerArrays.second, prayerArrays.third, nowState.longValue,
                cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY, true
            )
        }
    }
    val phase = phaseState.value
    val nextPrev = remember(phase, ordered) {
        val nx = Triple(phase.label(ordered.map { it.first }.toTypedArray(), L10n.lang.code), phase.target, ordered[phase.targetIndex].third)
        val pv = Triple(ordered[phase.previousIndex].first, phase.start, ordered[phase.previousIndex].third)
        Triple(nx, pv, phase.iqama)
    }
    // The highlighted row is the prayer the phase targets, by index. During the iqama window the
    // countdown label reads "الإقامة للعشاء" and its target is the iqama end, so comparing the
    // label and time against a row (as before) matched nothing and the highlight vanished.
    // Outside iqama the time check stays, so the overnight wrap to tomorrow's Fajr still highlights nothing, as before.
    val targetRow = phase.targetIndex
    val next = nextPrev.first
    val prev = nextPrev.second
    val gregorian = remember(dayKey, L10n.lang) { if (L10n.lang == Lang.AR) SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar", "EG")).format(cal.time) else SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag(L10n.lang.code)).format(cal.time) }
    val hijri = remember(dayKey, L10n.lang, resumeTick) {
        val off = PrayerAdjustments.hijriOffsetDays(context)
        val hcal = if (off != 0) (cal.clone() as Calendar).apply { add(Calendar.DATE, off) } else cal
        HijriDate.format(hcal, L10n.lang.code)
    }

    val optionalOn = remember(resumeTick) {
        listOf("imsak", "duha", "midnight", "qiyam").map { PrayerAdjustments.optionalRow(context, it) }
    }
    val orderedRows = remember(days, optionalOn, L10n.lang) {
        val rows = mutableListOf<Triple<String, Long, ImageVector>>()
        val bells = mutableListOf<Int?>()
        if (optionalOn[0]) {
            rows.add(Triple(L10n.t(S.Imsak), today.fajr - 10 * 60000L, Icons.Outlined.Brightness2)); bells.add(null)
        }
        ordered.forEachIndexed { i, t ->
            rows.add(t); bells.add(i)
            if (i == 1 && optionalOn[1]) {
                rows.add(Triple(L10n.t(S.Duha), today.sunrise + 15 * 60000L, Icons.Outlined.Brightness5)); bells.add(null)
            }
        }
        if (optionalOn[2]) {
            rows.add(Triple(L10n.t(S.Midnight), today.maghrib + nightLen / 2, Icons.Outlined.Bedtime)); bells.add(null)
        }
        if (optionalOn[3]) {
            rows.add(Triple(L10n.t(S.Qiyam), today.maghrib + nightLen * 2 / 3, Icons.Outlined.Brightness3)); bells.add(null)
        }
        rows to bells
    }
    val displayRows = orderedRows.first
    val rowBells = orderedRows.second

    // 3.7.0 (his request): reminder card recomputed only at minute boundaries, resume, or store revisions (never at 1 Hz).
    val trackerRev by com.example.utils.PrayerTrackerStore.revision.collectAsStateWithLifecycle()
    val reminderCardRev by com.example.utils.NotifPrefs.reminderCardRevision.collectAsStateWithLifecycle()
    // `ordered` carries the six rows (fajr, sunrise, dhuhr, asr, maghrib, isha) while the tracker
    // counts only the five prayers, so map tracker index -> ordered index instead of reusing it.
    val trackerRowOf = remember { listOf(0, 2, 3, 4, 5) }
    val reminderPrayer: Int? = remember(days, minuteTick, trackerRev, reminderCardRev, resumeTick) {
        val appCtx = context.applicationContext
        if (!com.example.utils.NotifPrefs.prayerReminderCard(appCtx)) null
        else {
            val dateKey = com.example.utils.PrayerTrackerStore.todayKey()
            val done = com.example.utils.PrayerTrackerStore.doneSet(appCtx, dateKey)
            val nowMs = minuteTick * 60_000L + 59_999L
            // Only the latest prayer whose time has come: answering it closes the card, so it
            // must not fall back to an earlier unmarked prayer and ask again right away.
            val due = (0 until com.example.utils.PrayerTrackerStore.PRAYER_COUNT)
                .lastOrNull { ordered[trackerRowOf[it]].second <= System.currentTimeMillis() && ordered[trackerRowOf[it]].second <= nowMs }
            if (due == null || due in done ||
                com.example.utils.PrayerTrackerStore.isReminderDismissed(appCtx, dateKey, due)
            ) null else due
        }
    }
    // The row's own name, so Friday reads الجمعة exactly like the list above.
    val reminderName: String? = reminderPrayer?.let { ordered[trackerRowOf[it]].first }
    // 4.2.5: these lambdas were rebuilt on every recomposition (i.e. every second), which made
    // the reminder card and the row list see new parameters and recompose with them.
    val appContextForReminder = remember { context.applicationContext }
    val onReminderYes: (Int) -> Unit = remember(appContextForReminder) {
        { p ->
            com.example.utils.PrayerTrackerStore.setDone(
                appContextForReminder, com.example.utils.PrayerTrackerStore.todayKey(), p, true
            )
        }
    }
    val onReminderDismiss: (Int) -> Unit = remember(appContextForReminder) {
        { p ->
            com.example.utils.PrayerTrackerStore.dismissReminder(
                appContextForReminder, com.example.utils.PrayerTrackerStore.todayKey(), p
            )
        }
    }

    // Time-of-day sky (v3.2.0): period flips at each prayer-time boundary; the
    // background crossfades between the six bundled skies. Keyed on `days` so a
    // day/location/method change re-reads the right prayer times.
    val period by remember(days) {
        androidx.compose.runtime.derivedStateOf {
            val t = days.first
            DayPeriod.forTime(nowState.longValue, t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha)
        }
    }
    val nextPrayerTimeFormatted = remember(next.second, L10n.lang) { formatPrayerTime(next.second) }
    val formattedRows = remember(displayRows, rowBells, targetRow, nextPrev.third, next.second, L10n.lang) {
        displayRows.mapIndexed { i, (name, time, icon) ->
            PrayerRowDisplay(name, formatPrayerTime(time), rowBells[i] != null && rowBells[i] == targetRow && (nextPrev.third || time == next.second), icon)
        }
    }

    PrayerTimesContent(
        period = period,
        city = city,
        country = country,
        hijriText = hijri,
        gregorianText = gregorian,
        nextPrayerName = next.first,
        isIqama = nextPrev.third,
        nextPrayerTime = nextPrayerTimeFormatted,
        prevMillis = prev.second,
        nextMillis = next.second,
        nowState = nowState,
        rows = formattedRows,
        rowBells = rowBells,
        reminderPrayer = reminderPrayer,
        reminderName = reminderName,
        onReminderYes = onReminderYes,
        onReminderDismiss = onReminderDismiss,
        onChangeCity = remember(onLocation) { { if (onLocation != null) onLocation() else showCitySearch = true } },
        onMenu = onMenu,
        onQibla = onQibla,
        bellStates = remember(bellTick, resumeTick, L10n.lang) { (0..5).map { PrayerAlertStore.isEnabled(context, it) } },
        onBellClick = remember(context) {
            { idx: Int ->
                PrayerAlertStore.setEnabled(context, idx, !PrayerAlertStore.isEnabled(context, idx))
                PrayerAlertScheduler.scheduleAll(context)
                bellTick++
            }
        },
        onBellLongClick = remember { { idx: Int -> alertDialogPrayer = idx } }
    )


    alertDialogPrayer?.let { idx ->
        val names = listOf(S.PrayerFajr, S.PrayerShuruq, S.PrayerDhuhr, S.PrayerAsr, S.PrayerMaghrib, S.PrayerIsha)
        PrayerAlertDialog(
            prayer = idx,
            prayerName = L10n.t(if (idx == 2 && cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) S.PrayerJumuah else names[idx]),
            onDismiss = { alertDialogPrayer = null; bellTick++ }
        )
    }

    if (showCitySearch) {
        CitySearchDialog(
            onDismiss = { showCitySearch = false },
            onCitySelected = { item ->
                prefs.latitude = item.latitude
                prefs.longitude = item.longitude
                prefs.cityName = item.cityNameAr
                prefs.countryName = item.countryNameAr
                prefs.useCurrentLocation = false
                showCitySearch = false
            }
        )
    }
}

private fun formatPrayerTime(millis: Long): String {
    // 4.2.5: no SimpleDateFormat per call - the hour and minute are read off the Calendar.
    // Output is identical to the old "hh:mm" pattern (12-hour, zero padded).
    val cal = Calendar.getInstance()
    cal.timeInMillis = millis
    val h24 = cal.get(Calendar.HOUR_OF_DAY)
    val h12 = if (h24 % 12 == 0) 12 else h24 % 12
    val ampm = if (cal.get(Calendar.AM_PM) == 0) L10n.t(S.AmMarker) else L10n.t(S.PmMarker)
    return String.format(Locale.US, "%02d:%02d", h12, cal.get(Calendar.MINUTE)) + " " + ampm
}

private fun formatCountdown(millis: Long, minutesOnly: Boolean = false): String {
    val totalSeconds = millis / 1000
    if (minutesOnly) return String.format("%02d:%02d", totalSeconds / 60, totalSeconds % 60)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return String.format("%d:%02d:%02d", h, m, s)
}

/** 3.8: the update card, same glass card, width and corners as the prayer reminder above it. Title and
 *  subtitle on the right, the button (or the progress ring) on the same line at the left. */
@Composable
private fun UpdateHomeCard(sc: SceneColors, haze: dev.chrisbanes.haze.HazeState?) {
    OneUICard(
        modifier = Modifier.skyGlass(RoundedCornerShape(OneUIDimens.CardRadius), haze, sc),
        padding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        color = Color.Transparent
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(com.example.ui.screens.updateTitle(), color = sc.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(3.dp))
                Text(com.example.ui.screens.updateSub(), color = sc.textSecondary, fontSize = 13.sp, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.width(10.dp))
            com.example.ui.screens.UpdateAction()
        }
    }
}

/** 3.7.0 (his approved design): one glass card in the same width, margins and corner radius as
 *  the date and countdown cards. Title and subtitle on the right with the X at the far left edge,
 *  the two buttons on a second line: "نعم، صليت" filled, "لا" text only in a lighter blue. */
@Composable
private fun PrayerReminderCard(
    name: String,
    sc: SceneColors,
    haze: dev.chrisbanes.haze.HazeState?,
    onYes: () -> Unit,
    onDismiss: () -> Unit
) {
    OneUICard(
        modifier = Modifier.skyGlass(RoundedCornerShape(OneUIDimens.CardRadius), haze, sc),
        padding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        color = Color.Transparent
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    L10n.t(S.ReminderAskTitle).format(name),
                    color = sc.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    L10n.t(S.ReminderAskSub).format(name),
                    color = sc.textSecondary,
                    fontSize = 13.sp,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.size(30.dp).clip(CircleShape).plainClickable { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Close, L10n.t(S.Close), Modifier.size(18.dp), tint = Color(0xFF4A4A4E))
            }
        }
        Spacer(Modifier.height(12.dp))
        // The app's own OneUIButton, exactly as the adhkar card uses it: "نعم، صليت" is the filled
        // one (like "تمت القراءة"), "لا" the secondary one (like "أضف إلى أذكاري"). Colours come
        // from the theme, so both follow light and dark.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            com.example.ui.oneui.OneUIButton(L10n.t(S.ReminderYes), { onYes() }, Modifier.weight(1f), true)
            com.example.ui.oneui.OneUIButton(L10n.t(S.ReminderNo), { onDismiss() }, Modifier.weight(1f), false)
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PrayerTimesContent(
    period: DayPeriod,
    city: String,
    country: String,
    hijriText: String,
    gregorianText: String,
    nextPrayerName: String,
    isIqama: Boolean,
    nextPrayerTime: String,
    prevMillis: Long,
    nextMillis: Long,
    nowState: androidx.compose.runtime.State<Long>,
    rows: List<PrayerRowDisplay>,
    onChangeCity: () -> Unit,
    onMenu: (() -> Unit)? = null,
    onQibla: (() -> Unit)? = null,
    bellStates: List<Boolean> = List(6) { false },
    rowBells: List<Int?> = List(rows.size) { it },
    reminderPrayer: Int? = null,
    reminderName: String? = null,
    onReminderYes: (Int) -> Unit = {},
    onReminderDismiss: (Int) -> Unit = {},
    onBellClick: (Int) -> Unit = {},
    onBellLongClick: (Int) -> Unit = {}
) {
    // Per-scene content colors keep text legible over bright and dark skies.
    // Header buttons/icons and the bottom bar are intentionally untouched (user scope):
    // they keep their theme-driven tints. Only the big title follows the scene.
    val sc = sceneColors(period.darkScene)
    val skyHaze = LocalHazeState.current ?: dev.chrisbanes.haze.rememberHazeState()
    // Keep the last name so the reminder card still has its text while it animates away.
    var lastReminderName by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(reminderName) { if (reminderName != null) lastReminderName = reminderName }
    val cardName = remember(reminderName) { reminderName ?: lastReminderName }
    Box(Modifier.fillMaxSize()) {
        TimeOfDayBackground(period, skyHaze)
        SkyStatusBarEffect(period.darkScene)
        // v3.2.0 glass system: the prayer screen's frost material (theme tint +
        // scene alpha/border), shared with the bottom bar and drawer while this
        // tab is visible so every surface over the sky is the same glass.
        // Border-free glass (his call): bottom bar + header pills share this spec.
        // 4.2.5: one FrostSpec instance per (theme, scene) instead of a new object on every
        // recomposition - a fresh instance is never equal, so every frosted surface re-blurred.
        val frostBase = MaterialTheme.colorScheme.surfaceContainerHigh
        val frost = remember(frostBase, sc.glassAlpha) {
            FrostSpec(base = frostBase, alpha = sc.glassAlpha, border = Color.Transparent)
        }
        DisposableEffect(frost.base, frost.alpha, frost.border) {
            PrayerSkyGlass.set(frost)
            onDispose { PrayerSkyGlass.set(null) }
        }
        val wide = com.example.ui.oneui.isTwoPane()
        val overviewCard: @Composable () -> Unit = {
            // One card: date and location, a divider, then the next-prayer block.
            OneUICard(
                modifier = Modifier.skyGlass(RoundedCornerShape(OneUIDimens.CardRadius), skyHaze, sc),
                padding = PaddingValues(20.dp),
                color = Color.Transparent
            ) {
                Text(
                    hijriText,
                    color = sc.textPrimary,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(4.dp))
                Text(gregorianText, color = sc.textSecondary, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).plainClickable(onClick = onChangeCity).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.LocationOn,
                        null,
                        modifier = Modifier.size(40.dp).padding(11.dp),
                        tint = sc.textSecondary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(city, color = sc.textSecondary, style = MaterialTheme.typography.labelLarge)
                }
                // Divider spans the full content width so its ends line up with the icon
                // circles above/below; the row gets real vertical padding (the circle must not
                // touch the divider) and the label is centered with the circle, no offset hack.
                OneUIDivider(0.dp, color = sc.divider)
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(sc.chip),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Mosque, null, modifier = Modifier.size(22.dp), tint = OneUIActiveGreen)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (isIqama) com.example.lockwidgets.PrayerPhase.iqamaLabel(L10n.lang.code) else L10n.t(S.NextPrayer),
                        color = sc.textSecondary,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Spacer(Modifier.height(18.dp))
                NextPrayerCountdownLeaf(
                    nowState = nowState,
                    prevMillis = prevMillis,
                    nextMillis = nextMillis,
                    isIqama = isIqama,
                    nextPrayerName = nextPrayerName,
                    nextPrayerTime = nextPrayerTime,
                    countdownColor = sc.countdown,
                    textPrimary = sc.textPrimary,
                    textSecondary = sc.textSecondary,
                    trackColor = sc.track
                )
            }
        }
        val listCard: @Composable () -> Unit = {
            // Next-prayer row: solid green pill with high-contrast content in both themes.
            val nextDark = false // prayer page always sits on the wallpaper: one pale-green look in both themes
            val nextRowBg = if (nextDark) Color(0xFF24533A) else Color(0xFFC2E8CE)
            val nextChipBg = if (nextDark) Color(0xFF7DDC9A).copy(alpha = 0.22f) else Color(0xFF1E7E34).copy(alpha = 0.18f)
            val nextText = if (nextDark) Color(0xFFE3F7E9) else Color(0xFF0D4A21)
            val nextChipIcon = nextText
            OneUICard(
                modifier = Modifier.skyGlass(RoundedCornerShape(OneUIDimens.CardRadius), skyHaze, sc),
                color = Color.Transparent
            ) {
                rows.forEachIndexed { index, row ->
                    if (index > 0 && !row.isNext && !rows[index - 1].isNext) OneUIDivider(color = sc.divider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(OneUIDimens.CardRadius))
                            .background(if (row.isNext) nextRowBg else Color.Transparent)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (row.isNext) nextChipBg else sc.chip),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                row.icon,
                                null,
                                modifier = Modifier.size(20.dp),
                                tint = if (row.isNext) nextChipIcon else sc.textSecondary
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(
                            row.name,
                            color = if (row.isNext) nextText else sc.textPrimary,
                            fontWeight = if (row.isNext) FontWeight.ExtraBold else FontWeight.Normal,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(Modifier.weight(1f))
                        val bellIndex = rowBells.getOrNull(index)
                        val bellOn = bellIndex != null && bellStates.getOrElse(bellIndex) { false }
                        val bellView = androidx.compose.ui.platform.LocalView.current
                        Text(
                            row.timeText,
                            color = if (row.isNext) nextText else sc.textPrimary,
                            fontWeight = if (row.isNext) FontWeight.ExtraBold else FontWeight.Normal,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(Modifier.width(8.dp))
                        // Fixed-size slot at the row's trailing edge: bells form one straight
                        // column, and bell-less optional rows keep their times aligned.
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .then(
                                    if (bellIndex != null) {
                                        Modifier.combinedClickable(
                                            onClick = { com.example.utils.AppHaptics.tick(bellView); onBellClick(bellIndex) },
                                            onLongClick = { com.example.utils.AppHaptics.tick(bellView); onBellLongClick(bellIndex) }
                                        )
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bellIndex != null) {
                                Icon(
                                    if (bellOn) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                                    contentDescription = "bell_" + bellIndex,
                                    modifier = Modifier.size(19.dp),
                                    tint = if (bellOn) sc.accent else if (row.isNext) nextText.copy(alpha = 0.75f) else sc.textSecondary.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxSize().padding(start = com.example.ui.oneui.LocalRailInset.current)) {
        OneUIScreen(
        title = L10n.t(S.PrayerTimes),
        onMenu = onMenu,
        containerColor = Color.Transparent,
        titleColor = sc.textPrimary,
        alwaysShowHeaderTiles = true,
        titleTopExtra = 1.5.dp,
        titleBottomTrim = 0.dp,
        frost = frost,
        headerHaze = skyHaze,
        actions = if (onQibla != null) {
            { OneUIIconAction(Icons.Outlined.Explore, L10n.t(S.QiblaTitle), onQibla) }
        } else null
    ) {
        // The reminder card sits above the rest of the page and animates away on close, so the
        // cards below slide up instead of jumping.
        item(key = "update-card") {
            AnimatedVisibility(
                visible = com.example.ui.screens.updateActive(),
                enter = fadeIn(tween(160)) + expandVertically(tween(240), expandFrom = Alignment.Top),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(240), shrinkTowards = Alignment.Top)
            ) { UpdateHomeCard(sc, skyHaze) }
        }
        item(key = "prayer-reminder") {
            AnimatedVisibility(
                visible = reminderPrayer != null,
                enter = fadeIn(tween(160)) + expandVertically(tween(240), expandFrom = Alignment.Top),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(240), shrinkTowards = Alignment.Top)
            ) {
                cardName?.let { shown ->
                    PrayerReminderCard(
                        name = shown,
                        sc = sc,
                        haze = skyHaze,
                        onYes = { reminderPrayer?.let { onReminderYes(it) } },
                        onDismiss = { reminderPrayer?.let { onReminderDismiss(it) } }
                    )
                }
            }
        }
        if (wide) {
            item(key = "prayer-wide") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.weight(1f)) { overviewCard() }
                    Box(Modifier.weight(1f)) { listCard() }
                }
            }
        } else {
            item(key = "prayer-overview") { overviewCard() }
            item(key = "prayer-list") { listCard() }
        }
        }
        }
    }
}

@Composable
private fun NextPrayerCountdownLeaf(
    nowState: androidx.compose.runtime.State<Long>,
    prevMillis: Long,
    nextMillis: Long,
    isIqama: Boolean,
    nextPrayerName: String,
    nextPrayerTime: String,
    countdownColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    trackColor: Color
) {
    val now = nowState.value
    val interval = (nextMillis - prevMillis).coerceAtLeast(1L)
    val progressNow = ((now - prevMillis).toFloat() / interval.toFloat()).coerceIn(0f, 1f)
    val countdown = formatCountdown((nextMillis - now).coerceAtLeast(0L), isIqama)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            countdown,
            color = countdownColor,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.headlineMedium
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(
                nextPrayerName,
                color = textPrimary,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge
            )
            Text(nextPrayerTime, color = textSecondary, style = MaterialTheme.typography.bodyMedium)
        }
    }
    Spacer(Modifier.height(14.dp))
    OneUIProgressBar(
        progressNow,
        color = if (isIqama) Color(0xFFE5B455) else OneUIActiveGreen,
        trackColor = trackColor,
        gradient = if (isIqama) listOf(Color(0xFFE5B455), Color(0xFFE5B455)) else listOf(Color(0xFF5BC950), Color(0xFF24C55E))
    )
}
