package com.example.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import com.example.ui.i18n.L10n
import com.example.ui.i18n.S
import com.example.ui.oneui.OneUICard
import com.example.ui.oneui.OneUIDivider
import com.example.ui.oneui.OneUIIconBadge
import com.example.ui.oneui.OneUIRow
import com.example.ui.oneui.OneUIScreen
import com.example.ui.oneui.SectionLabel
import com.example.ui.viewmodel.MainViewModel
import com.example.utils.NotifPrefs

/**
 * 3.7.1 (his request): Settings > Notifications > نمط التنبيه moved off the main settings list
 * into its own sub-page, same pattern as صوت الأذان. The settings row keeps the chevron and shows
 * the current choice as its summary. Selection still goes through MainViewModel.updateAlertMode,
 * which keeps the migration and the channel refresh in NotifPrefs.setAlertMode.
 */
@Composable
fun NotifModeScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val alertMode: Int by viewModel.alertMode.collectAsState()
    val options = listOf(
        Triple(NotifPrefs.MODE_SOUND_VIBRATE, L10n.t(S.NotifModeSound), Icons.Outlined.VolumeUp),
        Triple(NotifPrefs.MODE_VIBRATE_ONLY, L10n.t(S.NotifModeVibrate), Icons.Outlined.Vibration),
        Triple(NotifPrefs.MODE_SILENT, L10n.t(S.NotifModeSilent), Icons.Outlined.VolumeOff)
    )
    OneUIScreen(title = L10n.t(S.NotifModeTitle), onBack = onBack) {
        item(key = "notif-mode-label") { SectionLabel(L10n.t(S.NotifModeTitle)) }
        item(key = "notif-mode-list") {
            OneUICard {
                options.forEachIndexed { index, (mode, label, icon) ->
                    if (index > 0) OneUIDivider(70.dp)
                    OneUIRow(
                        title = label,
                        leading = {
                            androidx.compose.material3.RadioButton(
                                selected = alertMode == mode,
                                onClick = null
                            )
                        },
                        onClick = com.example.utils.AppHaptics.tap { viewModel.updateAlertMode(mode) }
                    )
                }
            }
        }
    }
}
