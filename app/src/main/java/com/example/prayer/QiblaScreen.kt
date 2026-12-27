package com.example.prayer

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import com.example.ui.oneui.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fajr.data.FajrPreferences
import com.example.ui.i18n.L10n
import com.example.ui.i18n.S
import com.example.ui.oneui.OneUIScreen
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/** Qibla compass. Own implementation of a classic tick-ring dial:
 *  fine ticks, bold ticks + degree labels every 30 deg, cardinal words inside,
 *  fixed top arrow, center heading readout, Kaaba-styled Qibla marker.
 *  Smoothness: sensor events only update a raw target value (no Compose state);
 *  a frame-synced loop applies time-normalized circular interpolation at display
 *  rate. displayDeg is read only in the Canvas draw phase (redraw, no
 *  recomposition); text reads a rounded Int state that changes at 1 deg steps.
 *  Kaaba: 21.422487 N, 39.826206 E. */
private const val KAABA_LAT = 21.422487
private const val KAABA_LON = 39.826206

private fun qiblaBearing(lat: Double, lon: Double): Double {
    val phi1 = Math.toRadians(lat)
    val phi2 = Math.toRadians(KAABA_LAT)
    val dLambda = Math.toRadians(KAABA_LON - lon)
    val y = sin(dLambda)
    val x = cos(phi1) * tan(phi2) - sin(phi1) * cos(dLambda)
    return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
}

private fun circularDelta(from: Float, to: Float): Float = ((to - from + 540f) % 360f) - 180f

private fun directionKey(deg: Int): S = when (((deg + 22) / 45) % 8) {
    0 -> S.DirN
    1 -> S.DirNE
    2 -> S.DirE
    3 -> S.DirSE
    4 -> S.DirS
    5 -> S.DirSW
    6 -> S.DirW
    else -> S.DirNW
}

/** Latest target angle written by the sensor callback, read by the frame loop.
 *  No Compose state: sensor events must not trigger recomposition. */
private object SensorTargetHolder {
    @Volatile var value: Float = Float.NaN
}

@Composable
fun QiblaScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val prefs = remember { FajrPreferences(context) }
    val latitude by prefs.latitudeFlow.collectAsStateWithLifecycle(30.0444)
    val longitude by prefs.longitudeFlow.collectAsStateWithLifecycle(31.2357)
    val cityName by prefs.cityNameFlow.collectAsStateWithLifecycle("القاهرة")
    val hasLocation = latitude != 0.0 || longitude != 0.0
    val qibla = remember(latitude, longitude) { qiblaBearing(latitude, longitude).toFloat() }
    // declination depends on location, not the sensor stream: compute once
    val declination = remember(latitude, longitude) {
        GeomagneticField(
            latitude.toFloat(), longitude.toFloat(), 0f,
            System.currentTimeMillis()
        ).declination
    }

    var displayDeg by remember { mutableFloatStateOf(0f) }  // draw-phase only
    var headingInt by remember { mutableIntStateOf(0) }     // center text, 1-deg steps
    var aligned by remember { mutableStateOf(false) }       // boolean: changes rarely
    var accuracy by remember { mutableIntStateOf(-1) }
    var hasSensor by remember { mutableStateOf(true) }
    var buzzed by remember { mutableStateOf(false) }
    // 4.2.5: starting at `true` meant a screen restored while paused still started the sensor
    // stream (and its frame loop) until the first ON_PAUSE arrived.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var isResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> isResumed = true
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> isResumed = false
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val sensorWakeup = remember { kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED) }
    val curDeclination by androidx.compose.runtime.rememberUpdatedState(declination)
    val curQibla by androidx.compose.runtime.rememberUpdatedState(qibla)

    DisposableEffect(isResumed) {
        if (!isResumed) return@DisposableEffect onDispose {}
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rv = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val rotMatrix = FloatArray(9)
        val orient = FloatArray(3)
        val gravBuf = FloatArray(3)
        val geomBuf = FloatArray(3)
        var hasGrav = false
        var hasGeom = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                if (e.accuracy > 0 && accuracy != e.accuracy) accuracy = e.accuracy
                var have = false
                if (e.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    SensorManager.getRotationMatrixFromVector(rotMatrix, e.values)
                    have = true
                } else if (e.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                    System.arraycopy(e.values, 0, gravBuf, 0, minOf(3, e.values.size))
                    hasGrav = true
                } else if (e.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                    System.arraycopy(e.values, 0, geomBuf, 0, minOf(3, e.values.size))
                    hasGeom = true
                }
                if (!have && hasGrav && hasGeom) {
                    have = SensorManager.getRotationMatrix(rotMatrix, null, gravBuf, geomBuf)
                }
                if (!have) return
                SensorManager.getOrientation(rotMatrix, orient)
                val deg = (Math.toDegrees(orient[0].toDouble()).toFloat() + curDeclination + 360f) % 360f
                val t = SensorTargetHolder.value
                SensorTargetHolder.value = if (t.isNaN()) {
                    deg
                } else {
                    (t + 0.35f * circularDelta(t, deg) + 360f) % 360f
                }
                sensorWakeup.trySend(Unit)
            }

            override fun onAccuracyChanged(sensor: Sensor, acc: Int) {
                accuracy = acc
            }
        }
        SensorTargetHolder.value = Float.NaN
        var registered = false
        if (rv != null) {
            registered = sm.registerListener(listener, rv, SensorManager.SENSOR_DELAY_UI)
        }
        if (!registered && accel != null && mag != null) {
            val a = sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            val b = sm.registerListener(listener, mag, SensorManager.SENSOR_DELAY_UI)
            registered = a && b
            if (!registered) sm.unregisterListener(listener)
        }
        if (!registered) hasSensor = false
        onDispose { sm.unregisterListener(listener) }
    }

    // Frame-synced smoothing: suspends completely when settled (abs(d) < 0.02f) until next sensor event.
    LaunchedEffect(isResumed) {
        if (!isResumed) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            var settled = false
            withFrameNanos { ns ->
                val target = SensorTargetHolder.value
                if (!target.isNaN()) {
                    if (lastNs == 0L) displayDeg = target
                    val dt = if (lastNs == 0L) 0.016f
                        else ((ns - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
                    lastNs = ns
                    val d = circularDelta(displayDeg, target)
                    if (abs(d) < 0.02f) {
                        if (displayDeg != target) displayDeg = target
                        settled = true
                    } else {
                        val k = 1f - exp(-dt / 0.09f)
                        displayDeg = (displayDeg + k * d + 360f) % 360f
                    }
                    val ri = displayDeg.roundToInt().mod(360)
                    if (ri != headingInt) headingInt = ri
                    val accOk = accuracy == -1 || accuracy > 1
                    val al = abs(circularDelta(displayDeg, curQibla)) < 3f && accOk
                    if (al != aligned) aligned = al
                } else {
                    lastNs = ns
                    settled = true
                }
            }
            if (settled) {
                sensorWakeup.receive()
                lastNs = 0L
            }
        }
    }

    LaunchedEffect(aligned) {
        if (aligned && !buzzed) {
            com.example.utils.AppHaptics.load(context)
            if (com.example.utils.AppHaptics.enabled) {
                try {
                    val v = context.getSystemService(Vibrator::class.java)
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        v?.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        v?.vibrate(60L)
                    }
                } catch (t: Throwable) { android.util.Log.w("QiblaScreen", "operation failed", t) }
            }
            buzzed = true
        } else if (!aligned) {
            buzzed = false
        }
    }

    val northColor = Color(0xFFE8496B)
    val qiblaColor = Color(0xFFF0A835)
    val alignedTint = Color(0xFF22C55E)
    val degPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val cardPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
    }

    val cards = remember(L10n.lang) {
        arrayOf(
            0 to L10n.t(S.DirN), 90 to L10n.t(S.DirE),
            180 to L10n.t(S.DirS), 270 to L10n.t(S.DirW)
        )
    }
    // 4.2.5: the dial rebuilt 12 number strings, 12 ARGB ints, four dp conversions and 132
    // sin/cos pairs on every compass frame. Everything that does not depend on the heading is
    // computed once; the draw loop only rotates the cached unit vectors.
    val qDensity = androidx.compose.ui.platform.LocalDensity.current
    val degTextPx = with(qDensity) { 11.dp.toPx() }
    val cardTextPx = with(qDensity) { 19.dp.toPx() }
    val minorStroke = with(qDensity) { 1.2.dp.toPx() }
    val majorStroke = with(qDensity) { 2.6.dp.toPx() }
    val labelArgb = remember(cs) {
        android.graphics.Color.argb(
            255, (cs.onSurfaceVariant.red * 255).toInt(),
            (cs.onSurfaceVariant.green * 255).toInt(), (cs.onSurfaceVariant.blue * 255).toInt()
        )
    }
    val northArgb = remember {
        android.graphics.Color.argb(
            255, (northColor.red * 255).toInt(),
            (northColor.green * 255).toInt(), (northColor.blue * 255).toInt()
        )
    }
    val labelTexts = remember(L10n.lang) { Array(12) { com.example.utils.Digits.ui((it * 30).toString()) } }
    val labelUnit = remember {
        FloatArray(24) { i ->
            val deg = (i / 2) * 30 - 90
            if (i % 2 == 0) cos(Math.toRadians(deg.toDouble())).toFloat()
            else sin(Math.toRadians(deg.toDouble())).toFloat()
        }
    }
    val tickUnit = remember {
        FloatArray(240) { i ->
            val deg = (i / 2) * 3 - 90
            if (i % 2 == 0) cos(Math.toRadians(deg.toDouble())).toFloat()
            else sin(Math.toRadians(deg.toDouble())).toFloat()
        }
    }
    val arrowPath = remember { Path() }
    OneUIScreen(title = L10n.t(S.QiblaTitle), onBack = onBack) {
        item(key = "dial") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .padding(horizontal = 28.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    val c = center
                    val az = displayDeg // draw-phase read: redraw only
                    val al = aligned
                    val ringColor = if (al) alignedTint else cs.primary
                    degPaint.textSize = degTextPx
                    cardPaint.textSize = cardTextPx
                    // Only the heading changes per frame: rotate the cached unit vectors with
                    // cos(a - az) = cos(a)cos(az) + sin(a)sin(az) instead of recomputing 132 angles.
                    val azRad = Math.toRadians(az.toDouble())
                    val ca = cos(azRad).toFloat()
                    val sa = sin(azRad).toFloat()

                    // degree labels every 30, inside the canvas edge
                    degPaint.color = labelArgb
                    for (li in 0 until 12) {
                        val cosA = labelUnit[li * 2] * ca + labelUnit[li * 2 + 1] * sa
                        val sinA = labelUnit[li * 2 + 1] * ca - labelUnit[li * 2] * sa
                        val x = c.x + r * 0.965f * cosA
                        val y = c.y + r * 0.965f * sinA + degTextPx / 3f
                        drawContext.canvas.nativeCanvas.drawText(labelTexts[li], x, y, degPaint)
                    }
                    // tick ring: fine every 3 deg, bold every 30
                    var ti = 0
                    while (ti < 120) {
                        val cosA = tickUnit[ti * 2] * ca + tickUnit[ti * 2 + 1] * sa
                        val sinA = tickUnit[ti * 2 + 1] * ca - tickUnit[ti * 2] * sa
                        val major = ti % 10 == 0
                        val inner = if (major) r * 0.76f else r * 0.82f
                        drawLine(
                            if (major) cs.onSurface else cs.outline,
                            Offset(c.x + inner * cosA, c.y + inner * sinA),
                            Offset(c.x + r * 0.87f * cosA, c.y + r * 0.87f * sinA),
                            strokeWidth = if (major) majorStroke else minorStroke
                        )
                        ti++
                    }
                    // cardinal words inside the ring (N colored)
                    for ((cd, label) in cards) {
                        val k = cd / 30
                        val cosA = labelUnit[k * 2] * ca + labelUnit[k * 2 + 1] * sa
                        val sinA = labelUnit[k * 2 + 1] * ca - labelUnit[k * 2] * sa
                        val x = c.x + r * 0.56f * cosA
                        val y = c.y + r * 0.56f * sinA + cardTextPx / 3f
                        cardPaint.color = if (cd == 0) northArgb else labelArgb
                        drawContext.canvas.nativeCanvas.drawText(label, x, y, cardPaint)
                    }
                    // Qibla marker on the ring (Kaaba-styled square with band)
                    val qa = Math.toRadians((qibla - az - 90f).toDouble())
                    val qx = c.x + (r * 0.68f * cos(qa)).toFloat()
                    val qy = c.y + (r * 0.68f * sin(qa)).toFloat()
                    val ks = 9.dp.toPx()
                    val qCol = if (al) alignedTint else qiblaColor
                    drawLine(qCol.copy(alpha = 0.45f), c, Offset(qx, qy), strokeWidth = 2.dp.toPx())
                    drawRect(qCol, topLeft = Offset(qx - ks / 2f, qy - ks / 2f), size = Size(ks, ks))
                    drawRect(
                        Color.Black.copy(alpha = 0.3f),
                        topLeft = Offset(qx - ks / 2f, qy - ks * 0.2f),
                        size = Size(ks, ks * 0.32f)
                    )
                    // fixed top arrow indicator pointing at the ring
                    val aw = 10.dp.toPx()
                    val ah = 13.dp.toPx()
                    val tipY = c.y - r * 0.76f
                    arrowPath.apply {
                        reset()
                        moveTo(c.x, tipY)
                        lineTo(c.x - aw, tipY - ah)
                        lineTo(c.x + aw, tipY - ah)
                        close()
                    }
                    drawPath(arrowPath, ringColor)
                    drawLine(
                        ringColor,
                        Offset(c.x, tipY),
                        Offset(c.x, tipY + 8.dp.toPx()),
                        strokeWidth = 3.5.dp.toPx()
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        headingInt.toString() + "°",
                        color = cs.onSurface, fontSize = 52.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        L10n.t(directionKey(headingInt)),
                        color = cs.onSurfaceVariant, fontSize = 19.sp, fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        L10n.t(S.QiblaNorthFmt).format(qibla.roundToInt()),
                        color = qiblaColor, fontSize = 13.sp
                    )
                }
            }
        }
        item(key = "status") {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when {
                    !hasLocation -> Text(
                        L10n.t(S.QiblaSetLocation), color = Color(0xFFF59E0B),
                        fontSize = 15.sp, fontWeight = FontWeight.Medium
                    )
                    !hasSensor -> Text(
                        L10n.t(S.QiblaNoSensor), color = Color(0xFFF59E0B),
                        fontSize = 15.sp, fontWeight = FontWeight.Medium
                    )
                    accuracy in 0..1 -> Text(
                        L10n.t(S.QiblaCalibrate), color = Color(0xFFF59E0B),
                        fontSize = 15.sp, fontWeight = FontWeight.Medium
                    )
                    aligned -> Text(
                        L10n.t(S.QiblaAligned), color = Color(0xFF22C55E),
                        fontSize = 17.sp, fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    L10n.t(S.QiblaCityFmt).format(cityName),
                    color = cs.onSurfaceVariant, fontSize = 12.sp
                )
            }
        }
    }
}
