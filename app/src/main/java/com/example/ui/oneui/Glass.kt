package com.example.ui.oneui

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import com.example.ThemeSettings
import dev.chrisbanes.haze.hazeEffect

val LocalHazeState = compositionLocalOf<HazeState?> { null }

val blurSupported: Boolean
    get() = Build.VERSION.SDK_INT >= 31

@Composable
fun isBlurEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        if (Build.VERSION.SDK_INT < 31) false
        else {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.isLowRamDevice != true
        }
    }
}

/** 1dp hairline border shared by every frosted surface in the app. */
@Composable
fun oneUIBorderColor(): Color =
    if (ThemeSettings.isDark()) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.10f)

/**
 * v3.2.0 "one glass system": the frost material every card, box, bar and dialog in
 * the app shares (same recipe as the prayer-screen cards: blur + translucent tint +
 * hairline border + noise). Tint follows the theme so text stays legible in both
 * themes; alphaOverride for surfaces that need extra solidity (bars, tiles, dialogs).
 */
@Composable
fun themeFrostSpec(alphaOverride: Float? = null): FrostSpec {
    val dark = ThemeSettings.isDark()
    return FrostSpec(
        base = MaterialTheme.colorScheme.surfaceContainerHigh,
        alpha = alphaOverride ?: if (dark) 0.50f else 0.62f,
        border = oneUIBorderColor()
    )
}

/** Frosted-material spec (base tint, tint alpha, border) shared across surfaces. */
@Immutable
class FrostSpec(val base: Color, val alpha: Float, val border: Color) {
    // 4.2.5: value equality, so an unchanged spec lets Compose skip the surface instead of
    // re-running the blur because the instance is new.
    override fun equals(other: Any?): Boolean =
        this === other || (other is FrostSpec && other.base == base && other.alpha == alpha && other.border == border)

    override fun hashCode(): Int = 31 * (31 * base.hashCode() + alpha.hashCode()) + border.hashCode()
}

/**
 * Same blur recipe as oneUIGlass (haze, 0.04 noise) but with an explicit tint alpha
 * and a subtle 1dp border - the v3.2.0 "one glass system" material used by the prayer
 * cards, and by the header pills / bottom bar / drawer while the prayer sky is showing.
 */
@OptIn(dev.chrisbanes.haze.ExperimentalHazeApi::class)
@Composable
fun Modifier.oneUIFrosted(
    shape: Shape,
    spec: FrostSpec,
    blurRadius: Int = 28,
    haze: HazeState? = null,
    downsampleBlur: Boolean = true
): Modifier {
    val state = haze ?: LocalHazeState.current
    val enabled = isBlurEnabled()
    return if (state != null && enabled) {
        this.clip(shape)
            .hazeEffect(
                state,
                HazeStyle(spec.base, HazeTint(spec.base.copy(alpha = spec.alpha)), blurRadius.dp, 0.04f)
            ) {
                inputScale = if (downsampleBlur) HazeInputScale.Auto else HazeInputScale.None
            }
            .border(1.dp, spec.border, shape)
    } else {
        this.clip(shape).background(spec.base.copy(alpha = 0.96f))
    }
}

@OptIn(dev.chrisbanes.haze.ExperimentalHazeApi::class)
@Composable
fun Modifier.oneUIGlass(
    shape: Shape,
    base: Color,
    alpha: Float = 0.72f,
    blurRadius: Int = 28,
    downsampleBlur: Boolean = true
): Modifier {
    val state = LocalHazeState.current
    val enabled = isBlurEnabled()
    return if (state != null && enabled) {
        this.clip(shape).hazeEffect(
            state,
            HazeStyle(base, HazeTint(base.copy(alpha = alpha)), blurRadius.dp, 0.04f)
        ) {
            inputScale = if (downsampleBlur) HazeInputScale.Auto else HazeInputScale.None
        }
    } else {
        this.clip(shape).background(base.copy(alpha = if (com.example.ThemeSettings.isDark()) 0.96f else 0.97f))
    }
}

