package com.wathakker.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.ambient.AmbientLifecycleObserver
import kotlinx.coroutines.delay

/** Standalone prayer circles screen, opened by the complication. 80% dark scrim over whatever is behind it. */
class CirclesActivity : ComponentActivity() {
    private var isAmbient by mutableStateOf(false)
    private var ambientNow by mutableLongStateOf(System.currentTimeMillis())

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(ambientObserver)
        Settings.load(this)
        LocationSync.refresh(this)
        requestComplicationsIfDue(this)
        setContent {
            val ctx = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(ambientNow) { now = ambientNow }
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
            CompositionLocalProvider(LocalLayoutDirection provides if (Loc.en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    CirclesPage(state, now, maxWidth.value, true, Color.Black.copy(alpha = 0.8f), isAmbient)
                }
            }
        }
    }
}
