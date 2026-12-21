package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.L10n
import com.example.ui.i18n.S
import com.example.ui.oneui.OneUIRadio
import com.example.ui.oneui.OneUICard
import com.example.ui.oneui.OneUIDivider
import com.example.ui.oneui.OneUIRow
import com.example.ui.oneui.OneUIScreen
import com.example.ui.viewmodel.MainViewModel
import com.example.utils.NotifPrefs

/**
 * 3.7.1 (his request): Settings > Notifications > نمط التنبيه moved off the main settings list
 * into its own sub-page, same pattern as صوت الأذان. The settings row keeps the chevron and shows
 * the current choice as its summary. Selection still goes through MainViewModel.updateAlertMode,
 * which keeps the migration and the channel refresh in NotifPrefs.setAlertMode.
 *
 * 3.7.1 (his note): each choice carries the icon that says what it does - a speaker for sound with
 * vibration, a vibrating phone, and a crossed-out bell for the silent notification - drawn at the
 * label's colour and a matching size, sitting between the radio and the label. No icon in the title.
 */
@Composable
fun NotifModeScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val alertMode: Int by viewModel.alertMode.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val options = listOf(
        Triple(NotifPrefs.MODE_SOUND_VIBRATE, L10n.t(S.NotifModeSound), Icons.Outlined.VolumeUp),
        Triple(NotifPrefs.MODE_VIBRATE_ONLY, L10n.t(S.NotifModeVibrate), Icons.Outlined.Vibration),
        Triple(NotifPrefs.MODE_SILENT, L10n.t(S.NotifModeSilent), Icons.Outlined.NotificationsOff)
    )
    OneUIScreen(title = L10n.t(S.NotifModeTitle), onBack = onBack) {
        item(key = "notif-mode-list") {
            OneUICard {
                options.forEachIndexed { index, (mode, label, icon) ->
                    if (index > 0) OneUIDivider(70.dp)
                    OneUIRow(
                        title = label,
                        leading = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                OneUIRadio(selected = alertMode == mode, onClick = null)
                                Icon(
                                    icon,
                                    contentDescription = null,
                                    tint = cs.onSurface,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        },
                        onClick = com.example.utils.AppHaptics.tap { viewModel.updateAlertMode(mode) }
                    )
                }
            }
        }
    }
}
