package com.example.prayer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.RadioButton
import com.example.utils.plainClickable

import com.example.ui.i18n.Lang

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.utils.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import com.example.ui.oneui.OneUIRadio
import com.example.ui.oneui.Text
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fajr.data.FajrPreferences
import com.example.fajr.sound.RingtoneHelper
import com.example.prayer.alerts.PrayerAlertScheduler
import com.example.prayer.alerts.PrayerAlertStore
import com.example.ui.i18n.L10n
import com.example.ui.i18n.S
import com.example.ui.oneui.OneUIDialog
import com.example.ui.oneui.OneUISwitch

/**
 * Per-prayer bell settings (long-press a bell on the Prayer screen): enable,
 * timing relative to adhan, iqama reminder. Below the divider,
 * the SHARED sound/vibration/volume/duration profile (single profile for all prayers).
 */
@Composable
fun PrayerAlertDialog(prayer: Int, prayerName: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var tick by remember { mutableIntStateOf(0) }
    val snapshot = remember { PrayerAlertStore.snapshot(context, prayer) }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == -1) {
            @Suppress("DEPRECATION")
            val uri: android.net.Uri? = result.data?.getParcelableExtra("android.intent.extra.ringtone.PICKED_URI")
            if (uri != null) {
                val title = RingtoneHelper(context).getRingtoneTitle(uri)
                PrayerAlertStore.setToneOverride(context, prayer, uri.toString(), title); com.example.prayer.alerts.PrayerAlertScheduler.scheduleAll(context)
                tick++
            }
        }
    }
    val audioPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            val title = RingtoneHelper(context).getRingtoneTitle(uri)
            PrayerAlertStore.setToneOverride(context, prayer, uri.toString(), title)
            PrayerAlertStore.setSoundMode(context, prayer, PrayerAlertStore.SOUND_CUSTOM)
            com.example.prayer.alerts.PrayerAlertScheduler.scheduleAll(context)
            tick++
        }
    }

    fun changed() {
        tick++
        PrayerAlertScheduler.scheduleAll(context)
    }

    val prefs = remember(tick) { FajrPreferences(context) }
    val enabled = remember(tick) { PrayerAlertStore.isEnabled(context, prayer) }
    val offset = remember(tick) { PrayerAlertStore.offsetMinutes(context, prayer) }
    val iqama = remember(tick) { PrayerAlertStore.iqamaReminder(context, prayer) }
    // Friday has no iqama: the option stays hidden for Jumu'a (3.3.3 behavior).
    val friday = remember { java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.FRIDAY }

    // 4.1.0: Re-check DND permission immediately when returning from System Settings.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    OneUIDialog(
        title = prayerName,
        titleIcon = Icons.Outlined.Notifications,
        onDismiss = {
            // Cancel: discard everything changed in this dialog and restore channels.
            PrayerAlertStore.restore(context, prayer, snapshot)
            com.example.prayer.alerts.PrayerAlertReceiver.refreshChannels(context)
            PrayerAlertScheduler.scheduleAll(context)
            onDismiss()
        },
        onConfirm = onDismiss,
        confirmText = L10n.t(S.Apply)
    ) {
        Column {
            // Two clearly separate notifications: the base adhan-time notification, and an
            // optional ADDITIONAL early reminder (its switch reveals the exact-minute control).
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Column {
                        Text(L10n.t(S.AtAdhanRow), color = cs.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(L10n.t(S.AtAdhanRowSub), modifier = Modifier.padding(top = 2.dp), color = cs.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
                OneUISwitch(enabled, { PrayerAlertStore.setEnabled(context, prayer, it); changed() })
            }
            if (enabled) {
                Spacer(Modifier.height(10.dp))
                // Early reminder: an ADDITION to the adhan-time notification, never a replacement.
                val earlyOn = offset > 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(L10n.t(S.BeforeAdhanRow), color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(L10n.t(S.BeforeAdhanHelper), modifier = Modifier.padding(top = 2.dp), color = cs.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                    OneUISwitch(earlyOn, { want ->
                        PrayerAlertStore.setOffsetMinutes(context, prayer, if (want) (if (offset > 0) offset else 10) else 0)
                        changed()
                    })
                }
                if (earlyOn) {
                    Spacer(Modifier.height(6.dp))
                    // Exact lead time: One UI slider, 1..60 minutes; tap the value to type it.
                    var dragOffset by remember(tick) { mutableIntStateOf(offset) }
                    var showMinuteInput by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(L10n.t(S.AlertTiming), color = cs.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            L10n.t(S.MinBeforeFmt).format(dragOffset),
                            color = cs.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.plainClickable { showMinuteInput = true }
                        )
                    }
                    if (showMinuteInput) {
                        var text by remember { mutableStateOf(dragOffset.toString()) }
                        OneUIDialog(
                            title = L10n.t(S.AlertTiming),
                            onDismiss = { showMinuteInput = false },
                            onConfirm = {
                                val v = text.toIntOrNull()
                                if (v != null && v in 1..60) {
                                    dragOffset = v
                                    if (v != offset) {
                                        PrayerAlertStore.setOffsetMinutes(context, prayer, v)
                                        changed()
                                    }
                                    showMinuteInput = false
                                }
                            },
                            confirmText = L10n.t(S.Save)
                        ) {
                            OutlinedTextField(
                                value = text,
                                onValueChange = { v -> text = v.filter { ch -> ch.isDigit() }.take(3) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    val hapticView = androidx.compose.ui.platform.LocalView.current
                    Slider(
                        value = dragOffset.toFloat(),
                        onValueChange = {
                            val v = it.roundToInt().coerceIn(1, 60)
                            if (v != dragOffset) com.example.utils.AppHaptics.tick(hapticView)
                            dragOffset = v
                        },
                        onValueChangeFinished = {
                            if (dragOffset != offset) {
                                PrayerAlertStore.setOffsetMinutes(context, prayer, dragOffset)
                                changed()
                            }
                        },
                        valueRange = 1f..60f,
                        steps = 58,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                // Iqama reminder (no iqama for Shuruq, and none for Jumu'a on Friday)
                if (prayer != 1 && !(prayer == 2 && friday)) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(L10n.t(S.IqamaReminder), color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            Text(L10n.t(S.IqamaReminderSub), modifier = Modifier.padding(top = 2.dp), color = cs.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)
                        }
                        OneUISwitch(iqama, { PrayerAlertStore.setIqamaReminder(context, prayer, it); changed() })
                    }
                }
                if (prayer != 1) {
                    Spacer(Modifier.height(8.dp))
                    // 4.0: the switch needs the DND access permission. Until 4.0 the manifest never
                    // declared it, so the app was missing from the system list and the switch could
                    // never be turned on. Now the state is read here, the reason is explained inside
                    // the app first, and the system page opens on this app's own toggle.
                    val dndGranted = remember(tick) { com.example.utils.NotificationAccess.granted(context) }
                    val dndOn = remember(tick) { PrayerAlertStore.autoDnd(context, prayer) }
                    var askDnd by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(L10n.t(S.AutoDnd), color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            Text(
                                if (dndGranted) L10n.t(S.AutoDndSub) else L10n.t(S.AutoDndNeedsPerm),
                                modifier = Modifier.padding(top = 2.dp), color = cs.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp
                            )
                            // 4.0.1 (his request): say in plain words when the silence ends.
                            Text(
                                L10n.t(S.AutoDndOffSub),
                                modifier = Modifier.padding(top = 2.dp), color = cs.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp
                            )
                            // 4.0.1: without the access the iqama bell cannot break through DND, so
                            // say it here instead of leaving the user wondering why it went missing.
                            if (!dndGranted) Text(
                                L10n.t(S.AutoDndNoPermNotify),
                                modifier = Modifier.padding(top = 2.dp), color = cs.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp
                            )
                        }
                        OneUISwitch(dndOn && dndGranted, { want ->
                            if (want && !dndGranted) askDnd = true
                            else {
                                PrayerAlertStore.setAutoDnd(context, prayer, want)
                                changed()
                            }
                        })
                    }
                    if (askDnd) {
                        OneUIDialog(
                            title = L10n.t(S.PermDndTitle),
                            onDismiss = { askDnd = false },
                            onConfirm = {
                                askDnd = false
                                com.example.utils.NotificationAccess.open(context)
                            },
                            confirmText = L10n.t(S.PermAllow),
                            dismissText = L10n.t(S.PermNotNow)
                        ) {
                            Text(
                                L10n.t(S.PermDndBody),
                                color = cs.onSurfaceVariant, fontSize = 15.sp, lineHeight = 24.sp
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                // 3.7.0 (his request): the prayer's own sound, following the app settings by default.
                // Three explicit choices: follow the app, a ringtone from the device, or notification only.
                val mode = PrayerAlertStore.soundMode(context, prayer)
                val customTitle = PrayerAlertStore.toneOverrideTitle(context, prayer)
                val pickRingtone: () -> Unit = {
                    val intent = Intent("android.intent.action.RINGTONE_PICKER")
                    intent.putExtra("android.intent.extra.ringtone.TYPE", 4)
                    intent.putExtra("android.intent.extra.ringtone.TITLE", L10n.t(S.PrayerSoundPick))
                    intent.putExtra("android.intent.extra.ringtone.SHOW_SILENT", false)
                    intent.putExtra("android.intent.extra.ringtone.SHOW_DEFAULT", true)
                    ringtonePickerLauncher.launch(intent)
                }
                Text(
                    L10n.t(S.PrayerSoundTitle),
                    color = cs.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                SoundOptionRow(
                    selected = mode == PrayerAlertStore.SOUND_FOLLOW,
                    title = L10n.t(S.PrayerSoundFollow),
                    subtitle = appSoundSummary(context),
                    onClick = { PrayerAlertStore.setSoundMode(context, prayer, PrayerAlertStore.SOUND_FOLLOW); changed() }
                )
                // 4.0 (his approved sheet): four choices, each one saying in plain words what it does.
                // The custom ringtone is not a line of its own any more: it is a small button on the
                // tone row that names the tone in use and opens the device picker.
                SoundOptionRow(
                    selected = mode == PrayerAlertStore.SOUND_TONE_VIBRATE || mode == PrayerAlertStore.SOUND_CUSTOM,
                    title = L10n.t(S.PrayerSoundToneVibrate),
                    subtitle = L10n.t(S.PrayerSoundToneVibrateSub),
                    onClick = { PrayerAlertStore.setSoundMode(context, prayer, PrayerAlertStore.SOUND_TONE_VIBRATE); changed() },
                    trailing = {
                        Text(
                            if (customTitle != null) L10n.t(S.PrayerSoundToneChipFmt).format(customTitle)
                            else L10n.t(S.PrayerSoundToneChip),
                            color = cs.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                            modifier = Modifier
                                // A long device ringtone title must not squeeze the row title.
                                .widthIn(max = 150.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(cs.primary.copy(alpha = 0.12f))
                                .plainClickable {
                                    PrayerAlertStore.setSoundMode(context, prayer, PrayerAlertStore.SOUND_TONE_VIBRATE)
                                    changed()
                                    pickRingtone()
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                )
                SoundOptionRow(
                    selected = mode == PrayerAlertStore.SOUND_NOTIFY_ONLY,
                    title = L10n.t(S.PrayerSoundVibrateOnly),
                    subtitle = L10n.t(S.PrayerSoundVibrateOnlySub),
                    onClick = { PrayerAlertStore.setSoundMode(context, prayer, PrayerAlertStore.SOUND_NOTIFY_ONLY); changed() }
                )
                SoundOptionRow(
                    selected = mode == PrayerAlertStore.SOUND_SILENT,
                    title = L10n.t(S.PrayerSoundSilentRow),
                    subtitle = L10n.t(S.PrayerSoundSilentRowSub),
                    onClick = { PrayerAlertStore.setSoundMode(context, prayer, PrayerAlertStore.SOUND_SILENT); changed() }
                )

            }
        }
    }
}

@Composable
private fun AlertModeRow(selected: Boolean, icon: ImageVector, title: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .background(if (selected) cs.primary.copy(alpha = 0.12f) else Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OneUIRadio(selected = selected, onClick = onClick)
        Icon(icon, null, tint = cs.primary)
        Spacer(Modifier.width(8.dp))
        Text(title, color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun RoundBtn(icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (enabled) cs.primary.copy(alpha = 0.12f) else cs.onSurface.copy(alpha = 0.05f))
    ) {
        Icon(icon, null, tint = if (enabled) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.4f), modifier = Modifier.size(16.dp))
    }
}

/** One of the three sound choices: a radio row with the value it resolves to underneath. */
@Composable
private fun SoundOptionRow(
    selected: Boolean,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .background(if (selected) cs.primary.copy(alpha = 0.10f) else Color.Transparent)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OneUIRadio(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f)) {
            Text(title, color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(
                    subtitle,
                    modifier = Modifier.padding(top = 2.dp),
                    color = cs.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp
                )
            }
        }
        // 4.0 (his note): the tone button sits in the switch column, on the same left edge as every
        // switch above it and centred on the row, instead of hanging under the subtitle text.
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/** What "follow the app settings" plays right now, so the choice is never a guess. */
private fun appSoundSummary(context: Context): String {
    // 4.0 (his note): the line used to be the bare fragment «يتبع: تكبير», which read as "follows:
    // takbir" and never said the alert mode. It is one sentence now, naming the sound AND what the
    // app will do, so the row cannot be misread.
    val modeLabel = when (com.example.utils.NotifPrefs.alertMode(context)) {
        com.example.utils.NotifPrefs.MODE_VIBRATE_ONLY -> return L10n.t(S.PrayerSoundFollowVibOnly)
        com.example.utils.NotifPrefs.MODE_SILENT -> return L10n.t(S.PrayerSoundFollowSilent)
        else -> L10n.t(S.NotifModeSound)
    }
    val id = com.example.utils.AdhanSounds.selected(context)
    val sound = when {
        id == com.example.utils.AdhanSounds.CUSTOM -> L10n.t(S.PrayerSoundCustomApp)
        com.example.utils.AdhanSounds.takbirOnly(context, id) -> L10n.t(S.AdhanTakbirOnly)
        else -> com.example.utils.AdhanSounds.label(context, id)
    }
    return L10n.t(S.PrayerSoundFollowDetailFmt).format(sound, modeLabel)
}

