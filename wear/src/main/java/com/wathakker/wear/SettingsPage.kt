package com.wathakker.wear

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListSubHeader
import androidx.wear.compose.material3.RadioButton
import androidx.wear.compose.material3.RadioButtonDefaults
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.SwitchButtonDefaults

fun themeName(i: Int) = T(WTheme.defs[i].name, listOf("Gold", "Turquoise", "Blue", "Green")[i])
fun patName(id: Int): String {
    val i = Settings.patterns.indexOfFirst { it.first == id }.coerceAtLeast(0)
    return T(Settings.patterns[i].second, listOf("Rub el Hizb", "Stars and diamonds", "Hex grid", "Crossed octagram", "Round arabesque")[i])
}

/** Small "open externally" glyph: a square with an arrow leaving its top-right corner. */
@Composable
private fun ExternalIcon(w: Float, color: Color) {
    Canvas(Modifier.size((w * 0.055f).dp)) {
        val m = size.minDimension; val sw = m * 0.14f
        val box = Path().apply {
            moveTo(m * 0.10f, m * 0.32f); lineTo(m * 0.10f, m * 0.90f); lineTo(m * 0.68f, m * 0.90f); lineTo(m * 0.68f, m * 0.60f)
        }
        drawPath(box, color, style = Stroke(width = sw, cap = StrokeCap.Round))
        drawLine(color, Offset(m * 0.42f, m * 0.58f), Offset(m * 0.88f, m * 0.12f), strokeWidth = sw, cap = StrokeCap.Round)
        val head = Path().apply { moveTo(m * 0.52f, m * 0.12f); lineTo(m * 0.88f, m * 0.12f); lineTo(m * 0.88f, m * 0.48f) }
        drawPath(head, color, style = Stroke(width = sw, cap = StrokeCap.Round))
    }
}

/** sub: 0 root, 1 pattern list, 2 theme colors, 3 location source, 4 permissions, 5 language,
 *  6 alert style, 7 font style, 8 font size.
 *  Swipe-back navigation is owned by SwipeDismissableNavHost in WearApp. */
@Composable
fun SettingsPage(w: Float, sub: Int, go: (Int) -> Unit, rootListState: TransformingLazyColumnState? = null) {
    SettingsContent(sub, w, go, rootListState)
}

private class RadioOpt(
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit,
    val lead: (@Composable () -> Unit)? = null,
    val labelStyle: (TextStyle) -> TextStyle = { it }
)

@Composable
private fun M3RadioList(w: Float, options: List<RadioOpt>) {
    Column(
        Modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { opt ->
            RadioButton(
                selected = opt.selected,
                onSelect = opt.onClick,
                modifier = Modifier.fillMaxWidth(),
                colors = RadioButtonDefaults.radioButtonColors(
                    selectedContainerColor = Color(0xFF26262B),
                    selectedContentColor = Color.White,
                    selectedSecondaryContentColor = Gold,
                    selectedControlColor = Gold,
                    unselectedContainerColor = Color(0xFF26262B),
                    unselectedContentColor = Color.White,
                    unselectedSecondaryContentColor = Gold
                ),
                icon = opt.lead?.let { lead -> { lead() } },
                label = {
                    Text1(
                        opt.label,
                        opt.labelStyle(tx(w * 0.065f, Color.White, align = TextAlign.Start)),
                        maxLines = 2
                    )
                }
            )
        }
    }
}

@Composable
private fun M3RowButton(
    w: Float,
    title: String,
    value: String?,
    onClick: () -> Unit,
    trailIcon: (@Composable () -> Unit)? = null
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        label = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text1(title, tx(w * 0.068f, Color.White, align = TextAlign.Start), Modifier.weight(1f), maxLines = 2)
                if (trailIcon != null) {
                    Spacer(Modifier.width((w * 0.025f).dp))
                    trailIcon()
                }
            }
        },
        secondaryLabel = value?.let { v ->
            { Text1(v, tx(w * 0.052f, Gold, align = TextAlign.Start), maxLines = 2) }
        }
    )
}

/** One dark Wear Material 3 card row with a gold switch: the same styling as the adhan alert switch. */
@Composable
private fun M3SwitchRow(w: Float, title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    SwitchButton(
        checked = checked,
        onCheckedChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        colors = SwitchButtonDefaults.switchButtonColors(
            checkedContainerColor = Color(0xFF26262B),
            checkedContentColor = Color.White,
            checkedSecondaryContentColor = Gold,
            checkedTrackColor = Gold,
            uncheckedContainerColor = Color(0xFF26262B),
            uncheckedContentColor = Color.White,
            uncheckedSecondaryContentColor = Gold
        ),
        label = {
            Text1(title, tx(w * 0.068f, Color.White, align = TextAlign.Start), maxLines = 2)
        }
    )
}

@Composable
private fun SectionHeader(w: Float, text: String) {
    ListSubHeader(modifier = Modifier.fillMaxWidth()) {
        Text1(text, tx(w * 0.058f, SoftGrey, align = TextAlign.Start))
    }
}

@Composable
private fun SizeBtn(w: Float, minus: Boolean, onClick: () -> Unit) {
    Box(Modifier.size((w * 0.22f).dp).clip(CircleShape).background(Color(0xFF3A3A3E)).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size((w * 0.07f).dp)) {
            val sw = size.minDimension * 0.16f
            drawLine(Color.White, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = sw, cap = StrokeCap.Round)
            if (!minus) drawLine(Color.White, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), strokeWidth = sw, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun SettingsContent(sub: Int, w: Float, go: (Int) -> Unit, rootListState: TransformingLazyColumnState? = null) {
    val ctx = LocalContext.current
    var locMode by remember { mutableIntStateOf(Settings.locMode(ctx)) }
    var perm by remember { mutableIntStateOf(0) }
    var activeGpsSignal by remember { mutableStateOf<android.os.CancellationSignal?>(null) }
    val triggerGps = {
        activeGpsSignal?.cancel()
        activeGpsSignal = refreshGps(ctx)
    }
    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perm++; triggerGps() }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { perm++ }
    fun has(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    // 2.1.4: the permissions page must re-read the switches after the user comes back from the
    // system screen, so every ON_RESUME bumps the same counter the permission launchers bump.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) perm++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val locOk = perm >= 0 && has(Manifest.permission.ACCESS_COARSE_LOCATION)
    val notifOk = perm >= 0 && has(Manifest.permission.POST_NOTIFICATIONS)
    val installOk = perm >= 0 && WearUpdater.canInstall(ctx)

    val title = if (langTick < 0) "" else when (sub) {
        1 -> T("الزخرفة", "Pattern")
        2 -> T("لون السمة", "Theme color")
        3 -> T("مصدر الموقع", "Location source")
        4 -> T("الأذونات", "Permissions")
        5 -> T("اللغة", "Language")
        6 -> T("نوع التنبيه", "Alert style")
        7 -> T("نوع الخط", "Font style")
        8 -> T("حجم الخط", "Font size")
        else -> T("الإعدادات", "Settings")
    }
    val localListState = rememberTransformingLazyColumnState()
    val listState = if (sub == 0 && rootListState != null) rootListState else localListState

    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item {
                ListHeader(modifier = Modifier.fillMaxWidth()) {
                    Text1(title, tx(w * 0.075f, Color(0xFFB9B9BE)))
                }
            }
            when (sub) {
                0 -> {
                    item { SectionHeader(w, T("المظهر", "Appearance")) }
                    item { M3RowButton(w, T("الزخرفة", "Pattern"), patName(starPattern), { go(1) }) }
                    item { M3RowButton(w, T("لون السمة", "Theme color"), themeName(WTheme.idx), { go(2) }) }
                    item { M3RowButton(w, T("نوع الخط", "Font style"), WFonts.cur.label, { go(7) }) }
                    item { M3RowButton(w, T("حجم الخط", "Font size"), null, { go(8) }) }

                    item { SectionHeader(w, T("الإشعارات", "Notifications")) }
                    item {
                        var on by remember { mutableIntStateOf(if (Adhan.enabled(ctx)) 1 else 0) }
                        SwitchButton(
                            checked = on == 1,
                            onCheckedChange = { want ->
                                on = if (want) 1 else 0
                                Adhan.setEnabled(ctx, want)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = SwitchButtonDefaults.switchButtonColors(
                                checkedContainerColor = Color(0xFF26262B),
                                checkedContentColor = Color.White,
                                checkedSecondaryContentColor = Gold,
                                checkedTrackColor = Gold,
                                uncheckedContainerColor = Color(0xFF26262B),
                                uncheckedContentColor = Color.White,
                                uncheckedSecondaryContentColor = Gold
                            ),
                            label = {
                                Text1(T("تنبيه الأذان", "Adhan alert"), tx(w * 0.068f, Color.White, align = TextAlign.Start), maxLines = 2)
                            }
                        )
                    }
                    item {
                        val fs = if (Adhan.fullScreen(ctx)) 1 else 0
                        M3RowButton(
                            w,
                            T("نوع التنبيه", "Alert style"),
                            if (fs == 1) T("تنبيه إشعار بملء الشاشة", "Full-screen notification alert") else T("تنبيه إشعار", "Notification alert"),
                            { go(6) }
                        )
                    }

                    item { SectionHeader(w, T("اللغة والموقع", "Language & location")) }
                    item {
                        M3RowButton(
                            w,
                            T("اللغة", "Language"),
                            listOf(T("مزامنة", "Sync"), "عربي", "English")[Loc.mode(ctx)],
                            { go(5) }
                        )
                    }
                    item {
                        M3RowButton(
                            w,
                            T("مصدر الموقع", "Location source"),
                            if (locMode == 0) T("من الهاتف", "Phone") else T("تلقائي", "Auto"),
                            { go(3) }
                        )
                    }

                    item { SectionHeader(w, T("عام", "General")) }
                    item { M3RowButton(w, T("الأذونات", "Permissions"), null, { go(4) }) }
                    item {
                        M3RowButton(w, T("فتح في الجهاز", "Open on phone"), null, { openOnPhone(ctx) { message -> android.widget.Toast.makeText(ctx, message, android.widget.Toast.LENGTH_SHORT).show() } }) {
                            ExternalIcon(w, SoftGrey)
                        }
                    }

                    item { SectionHeader(w, T("معلومات حول التطبيق", "About this app")) }
                    item {
                        val appVer = remember {
                            try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" } catch (_: Throwable) { "" }
                        }
                        Column(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape((w * 0.08f).dp))
                                .background(Color(0xFF26262B))
                                .padding(horizontal = (w * 0.07f).dp, vertical = (w * 0.045f).dp)
                        ) {
                            Text1(T("إصدار التطبيق", "App version"), tx(w * 0.068f, Color.White, align = TextAlign.Start), maxLines = 2)
                            Text1(appVer, tx(w * 0.052f, Gold, align = TextAlign.Start), maxLines = 1)
                        }
                    }
                    item {
                        val st = WearUpdater.state
                        M3RowButton(
                            w,
                            T("البحث عن التحديثات", "Check for updates"),
                            when (st) {
                                is WearUpdater.State.Idle -> T("اضغط للتحقق", "Tap to check")
                                is WearUpdater.State.Checking -> T("جارٍ البحث...", "Checking...")
                                is WearUpdater.State.UpToDate -> T("التطبيق محدّث", "Up to date")
                                is WearUpdater.State.Available -> T("تحديث متاح v${st.version} — اضغط للتحميل", "Update v${st.version} — tap to download")
                                is WearUpdater.State.Downloading -> T("جارٍ التحميل ${st.percent}%", "Downloading ${st.percent}%")
                                is WearUpdater.State.Ready -> T("جاهز للتثبيت v${st.version}", "Ready to install v${st.version}")
                                is WearUpdater.State.Failed -> T("تعذّر التحقق — حاول مجددًا", "Check failed — retry")
                            },
                            onClick = {
                                when (st) {
                                    is WearUpdater.State.Available, is WearUpdater.State.Ready -> WearUpdater.downloadAndInstall(ctx)
                                    is WearUpdater.State.Checking, is WearUpdater.State.Downloading -> Unit
                                    else -> WearUpdater.check(ctx)
                                }
                            }
                        )
                    }
                    item { Spacer(Modifier.height((w * 0.12f).dp)) }
                }
                7 -> {
                    // 4.2.5: one lazy item per font. As a single Column item the list composed all
                    // 13 rows at once, loading every TTF (~1.95 MiB) as soon as Font settings opened.
                    items(WFonts.choices.size) { i ->
                        val ch = WFonts.choices[i]
                        RadioButton(
                            selected = WFonts.idx == i,
                            onSelect = { WFonts.saveChoice(ctx, i) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = RadioButtonDefaults.radioButtonColors(
                                selectedContainerColor = Color(0xFF26262B),
                                selectedContentColor = Color.White,
                                selectedSecondaryContentColor = Gold,
                                selectedControlColor = Gold,
                                unselectedContainerColor = Color(0xFF26262B),
                                unselectedContentColor = Color.White,
                                unselectedSecondaryContentColor = Gold
                            ),
                            label = {
                                Text1(
                                    ch.label,
                                    tx(w * 0.065f, Color.White, align = TextAlign.Start).copy(fontFamily = ch.family),
                                    maxLines = 2
                                )
                            }
                        )
                    }
                    item { Spacer(Modifier.height((w * 0.12f).dp)) }
                }
                8 -> {
                    item {
                        var step by remember { mutableIntStateOf(WFonts.stepIdx) }
                        fun applyStep(i: Int) { step = i.coerceIn(0, WFonts.STEPS.size - 1); WFonts.saveScale(ctx, WFonts.STEPS[step]) }
                        Column(Modifier.fillMaxWidth().padding(horizontal = (w * 0.05f).dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text1(T("هكذا سيبدو النص الرئيسي.", "Main text will look like this."), tx(w * 0.07f, Color.White), maxLines = 2)
                            Spacer(Modifier.height((w * 0.02f).dp))
                            Text1(WFonts.scaleLabel(WFonts.STEPS[step]), tx(w * 0.05f, Gold))
                            Spacer(Modifier.height((w * 0.05f).dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                WFonts.STEPS.indices.forEach { i ->
                                    val sel = i == step
                                    Box(Modifier.size(if (sel) (w * 0.042f).dp else (w * 0.024f).dp).clip(CircleShape).background(if (sel) Gold else Color(0xFF5A5A60)))
                                    if (i < WFonts.STEPS.size - 1) Spacer(Modifier.width((w * 0.032f).dp))
                                }
                            }
                            Spacer(Modifier.height((w * 0.06f).dp))
                            Row {
                                SizeBtn(w, true) { applyStep(step - 1) }
                                Spacer(Modifier.width((w * 0.14f).dp))
                                SizeBtn(w, false) { applyStep(step + 1) }
                            }
                        }
                    }
                    item { Spacer(Modifier.height((w * 0.12f).dp)) }
                }
                6 -> {
                    item {
                        var fs by remember { mutableIntStateOf(if (Adhan.fullScreen(ctx)) 1 else 0) }
                        M3RadioList(w, listOf(
                            RadioOpt(T("تنبيه إشعار", "Notification alert"), fs == 0, onClick = { fs = 0; Adhan.setFullScreen(ctx, false) }),
                            RadioOpt(T("تنبيه إشعار بملء الشاشة", "Full-screen notification alert"), fs == 1, onClick = { fs = 1; Adhan.setFullScreen(ctx, true) })
                        ))
                    }
                    item {
                        var snd by remember { mutableIntStateOf(if (Adhan.soundEnabled(ctx)) 1 else 0) }
                        M3SwitchRow(w, T("تفعيل الصوت", "Sound"), snd == 1) { want ->
                            snd = if (want) 1 else 0
                            Adhan.setSoundEnabled(ctx, want)
                        }
                    }
                    item {
                        var vib by remember { mutableIntStateOf(if (Adhan.vibrateEnabled(ctx)) 1 else 0) }
                        M3SwitchRow(w, T("تفعيل الاهتزاز", "Vibration"), vib == 1) { want ->
                            vib = if (want) 1 else 0
                            Adhan.setVibrateEnabled(ctx, want)
                        }
                    }
                    item { Spacer(Modifier.height((w * 0.12f).dp)) }
                }
                1 -> {
                    item {
                        M3RadioList(w, Settings.patterns.map { (id, _) ->
                            RadioOpt(patName(id), starPattern == id, { Settings.savePattern(ctx, id) }, lead = {
                                Box(Modifier.size((w * 0.095f).dp).clip(CircleShape).background(Color.Black)) { StarField(Modifier.fillMaxSize(), id, 3f) }
                            })
                        })
                    }
                    item { Spacer(Modifier.height((w * 0.12f).dp)) }
                }
                2 -> {
                    item {
                        M3RadioList(w, WTheme.defs.mapIndexed { i, d ->
                            RadioOpt(themeName(i), WTheme.idx == i, { Settings.saveTheme(ctx, i) }, lead = {
                                Box(Modifier.size((w * 0.085f).dp).clip(CircleShape).background(d.brush()))
                            })
                        })
                    }
                    item { Spacer(Modifier.height((w * 0.12f).dp)) }
                }
                3 -> {
                    item {
                        M3RadioList(w, listOf(
                            RadioOpt(T("مزامنة مع الهاتف", "Sync with phone"), locMode == 0, onClick = { locMode = 0; Settings.saveLocMode(ctx, 0) }),
                            RadioOpt(T("تلقائي (GPS)", "Automatic (GPS)"), locMode == 1, onClick = {
                                locMode = 1; Settings.saveLocMode(ctx, 1)
                                if (!locOk) locLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)) else triggerGps()
                            })
                        ))
                    }
                    item { Spacer(Modifier.height((w * 0.12f).dp)) }
                }
                5 -> {
                    item {
                        M3RadioList(w, listOf(
                            RadioOpt(T("مزامنة (الافتراضي)", "Sync (default)"), Loc.mode(ctx) == 0 && langTick >= 0, onClick = { Loc.save(ctx, 0) }),
                            RadioOpt("عربي", Loc.mode(ctx) == 1 && langTick >= 0, onClick = { Loc.save(ctx, 1) }),
                            RadioOpt("English", Loc.mode(ctx) == 2 && langTick >= 0, onClick = { Loc.save(ctx, 2) })
                        ))
                    }
                    item { Spacer(Modifier.height((w * 0.12f).dp)) }
                }
                else -> {
                    item {
                        M3RowButton(w, T("الموقع", "Location"), if (locOk) T("مسموح", "Allowed") else T("غير مسموح", "Not allowed"), {
                            if (!locOk) locLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                        })
                    }
                    item {
                        M3RowButton(w, T("الإشعارات", "Notifications"), if (notifOk) T("مسموح", "Allowed") else T("غير مسموح", "Not allowed"), {
                            if (!notifOk) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        })
                    }
                    item {
                        M3RowButton(w, T("تثبيت التحديثات", "Install updates"), if (installOk) T("مسموح", "Allowed") else T("غير مسموح", "Not allowed"), {
                            if (!installOk) WearUpdater.openUnknownSources(ctx)
                        })
                    }
                    item {
                        // 2.1.6: on Wear OS 5+ a sideloaded APK is not granted full-screen intents by
                        // default. The row appears only where the system screen exists, and the
                        // ON_RESUME observer above re-reads it on the way back.
                        val fsiIntent = remember(ctx) { Adhan.fullScreenIntentSettingsIntent(ctx) }
                        if (fsiIntent != null) {
                            val fsiOk = perm >= 0 && Adhan.canUseFullScreenIntent(ctx)
                            M3RowButton(w, T("التنبيه بملء الشاشة", "Full-screen alerts"), if (fsiOk) T("مسموح", "Allowed") else T("غير مسموح", "Not allowed"), {
                                if (!fsiOk) Adhan.openFullScreenIntentSettings(ctx)
                            })
                        }
                    }
                    item { Spacer(Modifier.height((w * 0.12f).dp)) }
                }
            }
        }
    }
}

/** Same gate the phone uses for prayer-time location: at most 30 minutes old, accuracy 500 m or better when reported. */
internal fun isAcceptableGpsFix(ageMs: Long, hasAccuracy: Boolean, accuracyM: Float): Boolean =
    ageMs <= 30L * 60 * 1000 && (!hasAccuracy || accuracyM <= 500f)

private fun acceptableFix(l: android.location.Location): Boolean =
    isAcceptableGpsFix((System.currentTimeMillis() - l.time).coerceAtLeast(0L), l.hasAccuracy(), l.accuracy)

@android.annotation.SuppressLint("MissingPermission")
fun refreshGps(c: Context): android.os.CancellationSignal? {
    val app = c.applicationContext
    return try {
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
        val lm = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = lm.getProviders(true)
        val last = providers.mapNotNull { lm.getLastKnownLocation(it) }.filter { acceptableFix(it) }.maxByOrNull { it.time }
        if (last != null) { Settings.saveGps(app, last.latitude, last.longitude); return null }
        val fine = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        // 4.2.5: the network provider answers in seconds indoors; GPS is the fallback, not the first ask.
        val provider = when {
            LocationManager.NETWORK_PROVIDER in providers -> LocationManager.NETWORK_PROVIDER
            fine && LocationManager.GPS_PROVIDER in providers -> LocationManager.GPS_PROVIDER
            else -> return null
        }
        val cancel = android.os.CancellationSignal()
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val timeout = Runnable { cancel.cancel() }
        cancel.setOnCancelListener { handler.removeCallbacks(timeout) }
        handler.postDelayed(timeout, 20_000L)
        lm.getCurrentLocation(provider, cancel, app.mainExecutor) { l ->
            handler.removeCallbacks(timeout)
            if (l != null && acceptableFix(l)) Settings.saveGps(app, l.latitude, l.longitude)
        }
        cancel
    } catch (_: Throwable) {
        null
    }
}
