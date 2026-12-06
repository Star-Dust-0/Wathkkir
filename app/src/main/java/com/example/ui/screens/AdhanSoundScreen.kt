package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.i18n.L10n
import com.example.ui.i18n.S
import com.example.ui.oneui.OneUICard
import com.example.ui.oneui.OneUIDivider
import com.example.ui.oneui.OneUIIconBadge
import com.example.ui.oneui.OneUIRow
import com.example.ui.oneui.OneUIScreen
import com.example.ui.oneui.OneUISwitch
import com.example.ui.oneui.SectionLabel
import com.example.ui.oneui.Text
import com.example.utils.AdhanSounds
import com.example.utils.clickable

/**
 * 3.7.0: Settings > Notifications > صوت الأذان.
 *
 * The list he asked for (مكي، مدني، مصري، قدس، راشد العفاسي، القطامي) with the Egyptian one as the
 * default, a "تكبير فقط" switch beside every entry, and an "إضافة صوت" row for his own file.
 * Rows whose recording is not in this build yet are marked instead of pretending to work;
 * the prayer alert keeps the normal notification tone until the files are added.
 */
@Composable
fun AdhanSoundScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var selected by remember { mutableStateOf(AdhanSounds.selected(context)) }
    // Bumped after a switch or the picker so the rows re-read the stored values.
    var revision by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf<Ringtone?>(null) }

    fun stopPreview() {
        try { playing?.stop() } catch (_: Throwable) { }
        playing = null
    }

    fun preview(id: String) {
        stopPreview()
        val uri = AdhanSounds.uriFor(context, id) ?: return
        try {
            val r = RingtoneManager.getRingtone(context, Uri.parse(uri))
            r.play()
            playing = r
        } catch (t: Throwable) {
            android.util.Log.w("AdhanSoundScreen", "preview failed", t)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri: Uri? = result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if (uri != null) {
                val title = com.example.fajr.sound.RingtoneHelper(context).getRingtoneTitle(uri)
                AdhanSounds.setCustom(context, uri.toString(), title)
                selected = AdhanSounds.CUSTOM
                revision++
            }
        }
    }

    DisposableEffect(Unit) { onDispose { stopPreview() } }

    OneUIScreen(title = L10n.t(S.AdhanSoundTitle), onBack = onBack) {
        item(key = "adhan-label") { SectionLabel(L10n.t(S.AdhanSoundTitle)) }
        item(key = "adhan-list") {
            OneUICard {
                AdhanSounds.entries.forEachIndexed { index, entry ->
                    if (index > 0) OneUIDivider(70.dp)
                    val bundled = remember(revision, entry.id) { AdhanSounds.isBundled(context, entry.id) }
                    val takbir = remember(revision, entry.id) { AdhanSounds.takbirOnly(context, entry.id) }
                    val takbirToggle: ((Boolean) -> Unit)? = if (bundled) ({ on: Boolean ->
                        AdhanSounds.setTakbirOnly(context, entry.id, on)
                        revision++
                    }) else null
                    val isSelected = selected == entry.id
                    OneUIRow(
                        title = AdhanSounds.label(context, entry.id),
                        summary = when {
                            !bundled -> L10n.t(S.AdhanNotBundled)
                            isSelected -> L10n.t(S.AdhanDefaultBadge)
                            else -> null
                        },
                        titleColor = if (bundled) cs.onSurface else cs.onSurfaceVariant,
                        leading = { OneUIIconBadge(if (isSelected) Icons.Outlined.Check else Icons.Outlined.VolumeUp, tint = if (isSelected) com.example.ui.theme.OneUIActiveGreen else cs.primary) },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (bundled) {
                                    Icon(
                                        Icons.Outlined.PlayArrow,
                                        contentDescription = L10n.t(S.AdhanPreview),
                                        tint = cs.primary,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clickable { preview(entry.id) }
                                            .padding(7.dp)
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        L10n.t(S.AdhanTakbirOnly),
                                        color = if (bundled) cs.onSurface else cs.onSurfaceVariant,
                                        fontSize = 13.sp
                                    )
                                    androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
                                    OneUISwitch(takbir, takbirToggle)
                                }
                            }
                        },
                        onClick = {
                            if (bundled) {
                                AdhanSounds.setSelected(context, entry.id)
                                selected = entry.id
                                revision++
                                preview(entry.id)
                            }
                        }
                    )
                }
                OneUIDivider(70.dp)
                OneUIRow(
                    title = L10n.t(S.AdhanAddCustom),
                    summary = AdhanSounds.customTitle(context) ?: L10n.t(S.AdhanCustomSub),
                    titleColor = cs.primary,
                    leading = { OneUIIconBadge(Icons.Outlined.Add) },
                    onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, L10n.t(S.AdhanAddCustom))
                        picker.launch(intent)
                    }
                )
            }
        }
        item(key = "adhan-note") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Outlined.GraphicEq, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
                Text(
                    L10n.t(S.AdhanSoundNote),
                    color = cs.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
