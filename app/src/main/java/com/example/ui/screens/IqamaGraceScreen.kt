package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lockwidgets.IqamaMinutes
import com.example.prayer.alerts.PrayerAlertScheduler
import com.example.ui.i18n.L10n
import com.example.ui.i18n.S
import com.example.ui.oneui.OneUICard
import com.example.ui.oneui.OneUIDivider
import com.example.ui.oneui.OneUIScreen
import com.example.ui.oneui.Text

/**
 * 4.0 (his decision): «مهلة الإقامة» - the gap between the adhan and the iqama, per prayer.
 * 0 = no iqama for that prayer. Shuruq is not listed (it has no iqama at all) and Friday Dhuhr
 * keeps its existing rule. Every change reschedules the alarms immediately.
 */
@Composable
fun IqamaGraceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val values = remember(tick) {
        IqamaMinutes.load(context)
        IntArray(6) { IqamaMinutes.get(it) }
    }
    val prayers = listOf(
        0 to S.PrayerFajr,
        2 to S.PrayerDhuhr,
        3 to S.PrayerAsr,
        4 to S.PrayerMaghrib,
        5 to S.PrayerIsha
    )
    OneUIScreen(title = L10n.t(S.IqamaGraceTitle), onBack = onBack) {
        item(key = "rows") {
            OneUICard {
                prayers.forEachIndexed { index, entry ->
                    if (index > 0) OneUIDivider(70.dp)
                    IqamaRow(
                        name = L10n.t(entry.second),
                        minutes = values[entry.first]
                    ) { next ->
                        IqamaMinutes.set(context, entry.first, next)
                        PrayerAlertScheduler.scheduleAll(context)
                        tick++
                    }
                }
            }
        }
        item(key = "note") {
            Text(
                L10n.t(S.IqamaGraceNote),
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun IqamaRow(name: String, minutes: Int, onChange: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = 24.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            name,
            modifier = Modifier.weight(1f),
            color = cs.onSurface,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
        )
        StepButton(Icons.Outlined.Add, L10n.t(S.IqamaMore), enabled = minutes < IqamaMinutes.MAX) { onChange(minutes + 1) }
        Text(
            if (minutes <= 0) L10n.t(S.IqamaNone) else L10n.t(S.IqamaMinutesFmt).format(minutes),
            modifier = Modifier.padding(horizontal = 12.dp),
            color = if (minutes <= 0) cs.onSurfaceVariant else cs.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
        StepButton(Icons.Outlined.Remove, L10n.t(S.IqamaLess), enabled = minutes > 0) { onChange(minutes - 1) }
    }
}

@Composable
private fun StepButton(icon: ImageVector, desc: String, enabled: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    // The haptic wrapper is a composable call, so it is built here and only invoked on tap.
    val tap = com.example.utils.AppHaptics.tap(onClick)
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (enabled) cs.surfaceVariant else cs.surfaceVariant.copy(alpha = 0.35f))
            .clickable(enabled = enabled) { tap() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = cs.onSurface, modifier = Modifier.size(18.dp))
    }
}
