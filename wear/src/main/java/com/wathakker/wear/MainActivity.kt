package com.wathakker.wear
import androidx.compose.runtime.mutableIntStateOf

import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.HorizontalPageIndicator
import androidx.wear.compose.material3.HorizontalPagerScaffold
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.ambient.AmbientLifecycleObserver
import androidx.wear.remote.interactions.RemoteActivityHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

val Gold: Color get() = WTheme.cur.main
val Ink = Color(0xFF0B0B0C)
val Pill = Color(0xFF1B1B1D)
val SoftGrey = Color(0xFF9D9DA2)
fun tx(size: Float, color: Color = Color.White, bold: Boolean = false, align: TextAlign = TextAlign.Center) =
    TextStyle(fontFamily = WFonts.cur.family, fontSize = (size * WFonts.scale).sp, color = color, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, textAlign = align)

class MainActivity : ComponentActivity() {
    private var isAmbient by mutableStateOf(false)
    private var ambientNow by mutableLongStateOf(System.currentTimeMillis())
    private var startPage by mutableIntStateOf(0)
    private var startSub by mutableIntStateOf(0)
    private var intentSeq by mutableIntStateOf(0)

    private val ambientObserver = AmbientLifecycleObserver(
        this,
        object : AmbientLifecycleObserver.AmbientLifecycleCallback {
            override fun onEnterAmbient(ambientDetails: AmbientLifecycleObserver.AmbientDetails) {
                isAmbient = true
                ambientNow = System.currentTimeMillis()
            }

            override fun onExitAmbient() {
                isAmbient = false
                ambientNow = System.currentTimeMillis()
            }

            override fun onUpdateAmbient() {
                ambientNow = System.currentTimeMillis()
            }
        }
    )

    private val permLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(ambientObserver)
        LocationSync.refresh(this)
        Settings.load(this)
        Adhan.schedule(this)
        requestComplicationsIfDue(this)
        if (Settings.locMode(this) == 1) refreshGps(this)
        applyIntentExtras(intent)
        val prefs = getSharedPreferences("wear_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("perm_asked", false) && !intent.hasExtra("page")) {
            prefs.edit().putBoolean("perm_asked", true).apply()
            permLauncher.launch(arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.POST_NOTIFICATIONS))
        }
        startPage = intent.getIntExtra("page", 0)
        startSub = intent.getIntExtra("sub", 0)
        setContent { WearApp(startPage, startSub, intentSeq, isAmbient, ambientNow) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyIntentExtras(intent)
        startPage = intent.getIntExtra("page", 0)
        startSub = intent.getIntExtra("sub", 0)
        intentSeq++
    }

    private fun applyIntentExtras(intent: Intent) {
        if (!BuildConfig.DEBUG) return
        if (intent.hasExtra("pat")) starPattern = intent.getIntExtra("pat", 1)
        if (intent.hasExtra("adhan_test")) Adhan.testIn(this, intent.getIntExtra("adhan_test", 15))
        if (intent.hasExtra("lang")) Loc.save(this, intent.getIntExtra("lang", 0))
        if (intent.hasExtra("theme")) Settings.saveTheme(this, intent.getIntExtra("theme", 0))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WearApp(
    startPage: Int,
    startSub: Int = 0,
    intentSeq: Int = 0,
    isAmbient: Boolean = false,
    ambientNow: Long = 0L
) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(ambientNow) { if (ambientNow > 0L) now = ambientNow }
    LaunchedEffect(lifecycleOwner, isAmbient) {
        if (!isAmbient) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    val cur = System.currentTimeMillis()
                    now = cur
                    delay((60_000L - (cur % 60_000L)).coerceAtLeast(100L))
                }
            }
        }
    }
    val state = remember(now / 60_000L, langTick, wearPrefsTick) { Prayer.compute(ctx, now) }
    val appDir = if (langTick >= 0 && Loc.en) LayoutDirection.Ltr else LayoutDirection.Rtl
    val colorScheme = remember(WTheme.idx) {
        ColorScheme(
            primary = Gold,
            onPrimary = Color.Black,
            primaryDim = Gold,
            // Container roles are pinned to the app's dark card colour so no default Material 3
            // purple container can leak into SwitchButton / RadioButton / FilledTonalButton rows.
            primaryContainer = Color(0xFF26262B),
            onPrimaryContainer = Color.White,
            secondary = Gold,
            secondaryDim = Gold,
            secondaryContainer = Color(0xFF26262B),
            onSecondaryContainer = Color.White,
            tertiary = Gold,
            onTertiary = Color.Black,
            tertiaryContainer = Color(0xFF26262B),
            onTertiaryContainer = Color.White,
            background = Color.Black,
            onBackground = Color.White,
            surfaceContainer = Color(0xFF26262B),
            surfaceContainerLow = Pill,
            surfaceContainerHigh = Color(0xFF26262B),
            onSurface = Color.White,
            onSurfaceVariant = SoftGrey
        )
    }

    MaterialTheme(colorScheme = colorScheme) {
        AppScaffold(timeText = {}) {
            CompositionLocalProvider(LocalLayoutDirection provides appDir) {
                BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
                    val w = maxWidth.value
                    val navController = rememberSwipeDismissableNavController()
                    val pager = rememberPagerState(initialPage = startPage.coerceIn(0, 3)) { 4 }
                    val settingsListState = rememberTransformingLazyColumnState()

                    LaunchedEffect(intentSeq) {
                        if (intentSeq > 0) {
                            pager.scrollToPage(startPage.coerceIn(0, 3))
                            if (startPage == 3 && startSub != 0) {
                                navController.navigate("settings/$startSub") {
                                    launchSingleTop = true
                                }
                            } else if (navController.currentDestination?.route != "pager") {
                                navController.popBackStack("pager", inclusive = false)
                            }
                        }
                    }

                    var prevPagerPage by remember { mutableIntStateOf(pager.currentPage) }
                    LaunchedEffect(pager.currentPage) {
                        if (pager.currentPage == 3 && prevPagerPage != 3) settingsListState.scrollToItem(0)
                        prevPagerPage = pager.currentPage
                    }

                    SwipeDismissableNavHost(
                        navController = navController,
                        startDestination = "pager"
                    ) {
                        composable("pager") {
                            // Keep pager direction fixed to LTR: Wear back gesture is always a right swipe.
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                HorizontalPagerScaffold(
                                    pagerState = pager,
                                    pageIndicator = { HorizontalPageIndicator(pagerState = pager) }
                                ) {
                                    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                                        CompositionLocalProvider(LocalLayoutDirection provides appDir) {
                                            when (page) {
                                                0 -> MainPage(state, now, w, isAmbient)
                                                1 -> ListPage(state, w, isAmbient)
                                                2 -> QiblaPage(w, active = pager.currentPage == 2 && isResumed && !isAmbient)
                                                else -> SettingsPage(
                                                    w = w,
                                                    sub = 0,
                                                    go = { target ->
                                                        if (target != 0) navController.navigate("settings/$target")
                                                    },
                                                    rootListState = settingsListState
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        composable("settings/{sub}") { entry ->
                            val sub = entry.arguments?.getString("sub")?.toIntOrNull() ?: 0
                            CompositionLocalProvider(LocalLayoutDirection provides appDir) {
                                SettingsPage(
                                    w = w,
                                    sub = sub,
                                    go = { target ->
                                        if (target == 0) navController.popBackStack()
                                        else navController.navigate("settings/$target")
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Pattern chosen for the main page background: 1 = Rub el Hizb stars touching tip to tip, 2 = 12-fold interlaced rosette. */
var starPattern by androidx.compose.runtime.mutableIntStateOf(1)

/** Rub el Hizb (eight-pointed Islamic star, two overlaid squares) as a 16-vertex outline. */
private fun starPath(cx: Float, cy: Float, r: Float): Path {
    val p = Path(); val inner = r * 0.7654f
    for (i in 0 until 16) {
        val a = -Math.PI / 2 + i * Math.PI / 8
        val rr = if (i % 2 == 0) r else inner
        val x = cx + cos(a).toFloat() * rr; val y = cy + sin(a).toFloat() * rr
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close(); return p
}

private fun diamondPath(cx: Float, cy: Float, r: Float): Path {
    val p = Path(); p.moveTo(cx, cy - r); p.lineTo(cx + r, cy); p.lineTo(cx, cy + r); p.lineTo(cx - r, cy); p.close(); return p
}

/** Outline of an n-pointed star: outer radius ro, inner radius ri, first tip at the top. */
private fun starOutline(cx: Float, cy: Float, n: Int, ro: Float, ri: Float): Path {
    val p = Path()
    for (i in 0 until 2 * n) {
        val a = -Math.PI / 2 + i * Math.PI / n
        val rr = if (i % 2 == 0) ro else ri
        val x = cx + cos(a).toFloat() * rr; val y = cy + sin(a).toFloat() * rr
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close(); return p
}

private class StarStrokeCmd(val path: Path, val alpha: Float)
private class StarCircleCmd(val cx: Float, val cy: Float, val r: Float, val alpha: Float)

/** Regular square-grid Islamic star pattern that emerges from the bottom-left corner and fades out. */
@Composable
fun StarField(modifier: Modifier, pat: Int = starPattern, boost: Float = 1f) {
    val curPat by rememberUpdatedState(pat)
    val curBoost by rememberUpdatedState(boost)
    Spacer(
        modifier.drawWithCache {
            val activePat = curPat
            val activeBoost = curBoost
            val r = size.minDimension * 0.085f
            val step = r * 2f
            val maxD = hypot(size.width, size.height) * 0.95f
            val sw = size.minDimension * 0.003f
            val stroke = Stroke(width = sw)
            val strokes = ArrayList<StarStrokeCmd>()
            val circles = ArrayList<StarCircleCmd>()
            if (activePat >= 8) {
                val ro = size.minDimension * 0.095f
                val hex = activePat == 9
                val dx = if (hex) ro * 1.732f else ro * 2f
                val dy = if (hex) ro * 1.5f else ro * 2f
                val c0 = (size.width / dx).toInt() + 3; val r0 = (size.height / dy).toInt() + 3
                for (row in 0..r0) for (col in 0..c0) {
                    val cx = col * dx + (if (hex && row % 2 == 1) dx / 2 else if (!hex && row % 2 == 1 && activePat == 11) dx / 2 else 0f)
                    val cy = size.height - row * dy
                    val al = (0.30f * activeBoost * (1f - hypot(cx, size.height - cy) / maxD).coerceIn(0f, 1f)).coerceAtMost(1f)
                    if (al < 0.01f) continue
                    when (activePat) {
                        8 -> {
                            strokes.add(StarStrokeCmd(starOutline(cx, cy, 8, ro, ro * 0.7654f), al))
                            strokes.add(StarStrokeCmd(diamondPath(cx + dx / 2, cy - dy / 2, ro * 0.30f), al))
                        }
                        9 -> {
                            strokes.add(StarStrokeCmd(starOutline(cx, cy, 6, ro * 0.98f, ro * 0.577f), al))
                            circles.add(StarCircleCmd(cx, cy, ro * 0.16f, al))
                        }
                        10 -> {
                            strokes.add(StarStrokeCmd(starOutline(cx, cy, 8, ro, ro * 0.541f), al))
                            strokes.add(StarStrokeCmd(starOutline(cx, cy, 8, ro * 0.5f, ro * 0.27f), al * 0.7f))
                        }
                        else -> {
                            strokes.add(StarStrokeCmd(starOutline(cx, cy, 12, ro, ro * 0.5176f), al))
                            circles.add(StarCircleCmd(cx, cy, ro * 0.22f, al))
                            circles.add(StarCircleCmd(cx, cy, ro * 0.62f, al * 0.6f))
                        }
                    }
                }
            } else {
                val cols = (size.width / step).toInt() + 2; val rows = (size.height / step).toInt() + 2
                for (row in 0..rows) for (col in 0..cols) {
                    val cx = col * step; val cy = size.height - row * step
                    val a = (1f - hypot(cx, size.height - cy) / maxD).coerceIn(0f, 1f)
                    if (a > 0.03f) {
                        val al = (0.34f * activeBoost * a).coerceAtMost(1f)
                        strokes.add(StarStrokeCmd(starPath(cx, cy, r), al))
                    }
                }
            }
            onDrawBehind {
                for (cmd in strokes) {
                    drawPath(cmd.path, Color.White.copy(alpha = cmd.alpha), style = stroke)
                }
                for (cmd in circles) {
                    drawCircle(Color.White.copy(alpha = cmd.alpha), cmd.r, Offset(cmd.cx, cmd.cy), style = stroke)
                }
            }
        }
    )
}

@Composable
fun MainPage(s: PrayerState, now: Long, w: Float, isAmbient: Boolean = false) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (!isAmbient) StarField(Modifier.fillMaxSize())
        Text1(Prayer.weekday(now), tx(w * 0.062f, if (isAmbient) Color.LightGray else SoftGrey), Modifier.align(Alignment.TopStart).padding(start = (w * 0.24f).dp, top = (w * 0.12f).dp))
        Text1(Prayer.gregDate(now), tx(w * 0.062f, SoftGrey), Modifier.align(Alignment.TopEnd).padding(end = (w * 0.24f).dp, top = (w * 0.12f).dp))
        Text1(Prayer.hijri(now), tx(w * 0.055f, SoftGrey), Modifier.align(Alignment.TopCenter).padding(top = (w * 0.205f).dp))
        Column(Modifier.align(Alignment.Center).padding(top = (w * 0.13f).dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text1(s.next.name, tx(w * 0.15f, Color.White, true))
            Text1(Prayer.time12(s.next.at), tx(w * 0.095f, Color.White))
            Spacer(Modifier.height((w * 0.035f).dp))
            Text1(T("متبقي ", "Time left ") + Prayer.remainingText(s.next.at - now), tx(w * 0.062f, if (isAmbient) Color.White else Gold))
        }
    }
}

@Composable
fun Text1(t: String, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = 1) {
    androidx.compose.foundation.text.BasicText(t, modifier, style = style, maxLines = maxLines)
}

@Composable
fun ListPage(s: PrayerState, w: Float, isAmbient: Boolean = false) {
    val nextIdx = s.today.indexOfFirst { it.at == s.next.at }.let { if (it < 0) 0 else it }
    // item 0 is the title, prayers are items 1..6
    val listState = androidx.wear.compose.foundation.lazy.rememberScalingLazyListState(initialCenterItemIndex = nextIdx + 1)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        androidx.wear.compose.foundation.lazy.ScalingLazyColumn(Modifier.fillMaxSize(), state = listState) {
            item { Text1(T("مواقيت الصلاة", "Prayer times"), tx(w * 0.07f, Color(0xFFB9B9BE)), Modifier.padding(top = (w * 0.07f).dp, bottom = (w * 0.05f).dp)) }
            items(s.today.size) { i ->
                val slot = s.today[i]
                val isNext = slot.at == s.next.at
                val past = slot.at <= s.now
                Row(
                    Modifier.fillMaxWidth().height((w * 0.19f).dp).clip(RoundedCornerShape(50)).then(if (isAmbient) Modifier.border(1.dp, Color.DarkGray, RoundedCornerShape(50)) else if (isNext) Modifier.background(WTheme.cur.brush()) else Modifier.background(Pill))
                        .padding(horizontal = (w * 0.065f).dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val c = if (isAmbient) Color.White else if (isNext) Ink else if (past) SoftGrey else Color.White
                    Text1(slot.name, tx(w * 0.07f, c, isNext))
                    Spacer(Modifier.weight(1f).widthIn(min = (w * 0.07f).dp))
                    Text1(Prayer.time12(slot.at), tx(w * 0.066f, c, isNext))
                }
            }
        }
    }
}

@Composable
fun QiblaPage(w: Float, active: Boolean = true) {
    val ctx = LocalContext.current
    var heading by remember { mutableFloatStateOf(0f) }
    var locationRevision by remember { mutableIntStateOf(0) }
    DisposableEffect(ctx) {
        val prefs = ctx.getSharedPreferences("wear_prefs", Context.MODE_PRIVATE)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key in setOf("lat", "lon", "gps_lat", "gps_lon", "locmode")) locationRevision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val coordinates = remember(ctx, locationRevision) { Prayer.coordinates(ctx) }
    val bearing = remember(coordinates.first, coordinates.second) { Prayer.qiblaBearing(ctx) }
    val declination = remember(coordinates.first, coordinates.second) {
        android.hardware.GeomagneticField(
            coordinates.first.toFloat(),
            coordinates.second.toFloat(),
            0f,
            System.currentTimeMillis()
        ).declination
    }
    val curDeclination by rememberUpdatedState(declination)
    DisposableEffect(active) {
        if (!active) return@DisposableEffect onDispose {}
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val r = FloatArray(9)
        val o = FloatArray(3)
        var lastHeading = -1f
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(r, e.values)
                SensorManager.getOrientation(r, o)
                val newHeading = ((Math.toDegrees(o[0].toDouble()) + curDeclination + 360.0) % 360.0).toFloat()
                val rawDelta = abs(newHeading - lastHeading)
                val delta = minOf(rawDelta, 360f - rawDelta)
                if (lastHeading < 0f || delta >= 0.5f) {
                    lastHeading = newHeading
                    heading = newHeading
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (sensor != null) sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(l) }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Text1(T("القبلة", "Qibla"), tx(w * 0.065f, Color(0xFFB9B9BE)), Modifier.align(Alignment.TopCenter).padding(top = (w * 0.085f).dp))
        Box(Modifier.align(Alignment.Center).padding(bottom = (w * 0.07f).dp).size((w * 0.54f).dp)) {
            Spacer(
                Modifier.fillMaxSize().drawWithCache {
                    val ringRadius = size.minDimension / 2 - 2f
                    val ringStroke = Stroke(width = size.minDimension * 0.008f)
                    val hubRadius = size.minDimension * 0.045f
                    val hubStroke = Stroke(width = size.minDimension * 0.016f)
                    onDrawBehind {
                        drawCircle(Color(0xFF2B2B2E), radius = ringRadius, style = ringStroke)
                        drawCircle(Color.Black, radius = hubRadius)
                        drawCircle(Gold, radius = hubRadius, style = hubStroke)
                    }
                }
            )
            Spacer(
                Modifier.fillMaxSize()
                    .graphicsLayer { rotationZ = bearing - heading }
                    .drawWithCache {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val len = size.minDimension * 0.46f
                        val half = size.minDimension * 0.055f
                        val tip = Path().apply { moveTo(c.x, c.y - len); lineTo(c.x + half, c.y); lineTo(c.x - half, c.y); close() }
                        val k = size.minDimension * 0.034f
                        val ky = c.y - len - k * 1.15f
                        val cube = Path().apply { moveTo(c.x - k, ky - k * 0.9f); lineTo(c.x + k, ky - k * 0.9f); lineTo(c.x + k, ky + k * 0.9f); lineTo(c.x - k, ky + k * 0.9f); close() }
                        val cubeStroke = Stroke(width = k * 0.14f)
                        val tail = Path().apply { moveTo(c.x, c.y + len * 0.62f); lineTo(c.x + half, c.y); lineTo(c.x - half, c.y); close() }
                        onDrawBehind {
                            drawPath(tip, Gold)
                            drawPath(cube, Color(0xFF141414))
                            drawPath(cube, Gold, style = cubeStroke)
                            drawRect(Gold, Offset(c.x - k, ky - k * 0.45f), Size(k * 2f, k * 0.32f))
                            drawRect(Gold, Offset(c.x - k * 0.55f, ky - k * 0.45f + k * 0.55f), Size(k * 0.3f, k * 0.62f))
                            drawPath(tail, Color(0xFF3C3C40))
                        }
                    }
            )
            val ls = tx(w * 0.062f, Color(0xFFD0D0D4), true)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = -heading }) {
                    Text1("N", tx(w * 0.07f, Gold, true), Modifier.align(Alignment.TopCenter).padding(top = (w * 0.035f).dp).graphicsLayer { rotationZ = heading })
                    Text1("E", ls, Modifier.align(Alignment.CenterEnd).padding(end = (w * 0.04f).dp).graphicsLayer { rotationZ = heading })
                    Text1("W", ls, Modifier.align(Alignment.CenterStart).padding(start = (w * 0.04f).dp).graphicsLayer { rotationZ = heading })
                    Text1("S", ls, Modifier.align(Alignment.BottomCenter).padding(bottom = (w * 0.035f).dp).graphicsLayer { rotationZ = heading })
                }
            }
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = (w * 0.105f).dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((w * 0.025f).dp)) {
            Text1("${bearing.roundToInt()}°", tx(w * 0.072f, Color.White))
            Text1(Prayer.directionName(bearing), tx(w * 0.044f, SoftGrey))
        }
    }
}

@Composable
fun CirclesPage(s: PrayerState, now: Long, w: Float, visible: Boolean, bg: Color = Color.Black, isAmbient: Boolean = false) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(visible, isAmbient) {
        when {
            !visible -> anim.snapTo(0f)
            isAmbient -> anim.snapTo(1f)
            else -> {
                anim.snapTo(0f)
                anim.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow))
            }
        }
    }
    val localDensity = androidx.compose.ui.platform.LocalDensity.current.density
    val ids = listOf(0, 2, 3, 4, 5)  // clockwise from the top: Fajr, Dhuhr, Asr, Maghrib, Isha
    val slots = ids.map { id -> if (id == 0 && s.next.at == s.nextFajrTomorrow.at) s.nextFajrTomorrow else s.today[id] }
    val d = w * 0.295f
    val rad = w * 0.285f
    Box(Modifier.fillMaxSize().background(if (isAmbient) Color.Black else bg)) {
        slots.forEachIndexed { i, slot ->
            val ang = Math.toRadians(-90.0 + i * 72.0)
            val tx0 = (cos(ang) * rad).toFloat(); val ty0 = (sin(ang) * rad - w * 0.012f).toFloat()
            val isNext = slot.at == s.next.at
            val past = slot.at <= now && !isNext
            Box(
                Modifier.align(Alignment.Center)
                    .offset { IntOffset((tx0 * anim.value * localDensity).roundToInt(), (ty0 * anim.value * localDensity).roundToInt()) }
                    .size(d.dp)
                    .graphicsLayer { scaleX = anim.value.coerceAtLeast(0.001f); scaleY = anim.value.coerceAtLeast(0.001f); alpha = anim.value.coerceIn(0f, 1f) },
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = size.minDimension * 0.045f
                    if (isAmbient) {
                        drawCircle(Color.White.copy(alpha = if (isNext) 0.9f else 0.45f), radius = size.minDimension / 2 - sw / 2, style = Stroke(width = sw * 0.55f))
                    } else if (isNext) {
                        drawCircle(WTheme.cur.brush())
                        drawArc(Ink, -90f, 360f * s.progress, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(width = sw * 0.6f, cap = StrokeCap.Round))
                    } else if (past) {
                        drawCircle(Color(0xFF1D1D1F))
                        drawCircle(Gold.copy(alpha = 0.35f), radius = size.minDimension / 2 - sw / 2, style = Stroke(width = sw))
                    } else {
                        drawCircle(Color(0xFF2A2A2D))
                    }
                }
                val c = if (isAmbient) Color.White else if (isNext) Ink else if (past) Color(0xFFC9C9CE) else Color.White
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text1(slot.name, tx(w * 0.05f, c, true))
                    Text1(if (past) Prayer.time24(slot.at) else Prayer.hhmm(slot.at - now), tx(w * 0.078f, c))
                    Text1(if (past) T("مضت", "Passed") else T("متبقية", "Left"), tx(w * 0.042f, if (isAmbient) Color.LightGray else if (isNext) Ink else SoftGrey))
                }
            }
        }
    }
}

fun openOnPhone(ctx: Context, report: (String) -> Unit) {
    try {
        val helper = RemoteActivityHelper(ctx, Dispatchers.IO.asExecutor())
        val i = Intent(Intent.ACTION_VIEW).addCategory(Intent.CATEGORY_BROWSABLE).setData(Uri.parse("wathakker://open"))
        val f = helper.startRemoteActivity(i)
        f.addListener({
            try { f.get(); report(T("تم الفتح على الهاتف", "Opened on phone")) } catch (e: Exception) { report(T("الهاتف غير متصل", "Phone not connected")) }
        }, ContextCompat.getMainExecutor(ctx))
    } catch (e: Exception) {
        report(T("الهاتف غير متصل", "Phone not connected"))
    }
}
