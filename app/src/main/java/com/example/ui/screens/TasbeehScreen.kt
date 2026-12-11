package com.example.ui.screens
import com.example.ui.i18n.S
import com.example.ui.i18n.L10n

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import com.example.utils.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.MaterialTheme
import com.example.ui.oneui.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.oneui.OneUIButton
import com.example.ui.oneui.OneUIChip
import com.example.ui.oneui.OneUIDialog
import com.example.ui.oneui.OneUIScreen
import com.example.ui.oneui.OneUITextField
import com.example.ui.theme.OneUIActiveGreen
import com.example.ui.viewmodel.MainViewModel

@Composable
fun TasbeehScreen(viewModel: MainViewModel, onMenu: (() -> Unit)? = null) {
    val count by viewModel.tasbeehCount.collectAsStateWithLifecycle()
    val target by viewModel.tasbeehTarget.collectAsStateWithLifecycle()
    TasbeehContent(
        count = count,
        target = target,
        onMenu = onMenu,
        onTap = viewModel::incrementTasbeeh,
        onReset = viewModel::resetTasbeeh,
        onTarget = viewModel::setTasbeehTarget
    )
}

@Composable
fun TasbeehContent(
    count: Int,
    target: Int,
    onMenu: (() -> Unit)?,
    onTap: () -> Unit,
    onReset: () -> Unit,
    onTarget: (Int) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val presets = listOf(33, 99, 100)
    // 3.7.0: his target, not a fixed 33. Presets stay one tap away; "تخصيص" opens a field for
    // any number he wants, and the choice is remembered (see MainViewModel.tasbeehTarget).
    val safeTarget = if (target < 1) 33 else target
    var showCustom by remember { mutableStateOf(false) }
    var progress = (count % safeTarget).toFloat() / safeTarget
    if (count > 0 && count % safeTarget == 0) progress = 1f
    val finalProgress = progress
    val track = cs.surfaceVariant

    OneUIScreen(title = L10n.t(S.TasbeehTab), subtitle = L10n.tasbeehCount(count), onBack = onMenu) {
        item(key = "ring") {
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(268.dp)
                        .clip(CircleShape)
                        .background(cs.surface)
                        .semantics {
                            role = androidx.compose.ui.semantics.Role.Button
                            contentDescription = L10n.t(S.TasbeehTab)
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            onTap()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        val stroke = 12.dp.toPx()
                        val inset = stroke / 2f
                        val arcSize = Size(size.width - stroke, size.height - stroke)
                        drawArc(
                            color = track, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                            topLeft = Offset(inset, inset), size = arcSize,
                            style = Stroke(stroke, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = OneUIActiveGreen, startAngle = -90f, sweepAngle = finalProgress * -360f, useCenter = false,
                            topLeft = Offset(inset, inset), size = arcSize,
                            style = Stroke(stroke, cap = StrokeCap.Round)
                        )
                    }
                    Column(
                        modifier = Modifier.fillMaxSize().padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            count.toString(),
                            color = cs.onSurface,
                            fontSize = 72.sp,
                            lineHeight = 80.sp,
                            style = MaterialTheme.typography.displayLarge
                        )
                        Text(L10n.t(S.TapToCount), color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        item(key = "targets") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                presets.forEach { t ->
                    OneUIChip(label = t.toString(), selected = t == safeTarget, onClick = { onTarget(t) })
                }
                OneUIChip(
                    label = if (safeTarget in presets) L10n.t(S.TasbeehCustomTarget) else safeTarget.toString(),
                    selected = safeTarget !in presets,
                    onClick = { showCustom = true }
                )
            }
        }
        item(key = "reset") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                OneUIButton(
                    text = L10n.t(S.ResetCounter),
                    onClick = onReset,
                    filled = false,
                    icon = Icons.Outlined.Refresh,
                    destructive = true
                )
            }
        }
    }

    if (showCustom) {
        var text by remember { mutableStateOf(safeTarget.toString()) }
        val value = text.toIntOrNull()
        OneUIDialog(
            title = L10n.t(S.TasbeehTargetTitle),
            onDismiss = { showCustom = false },
            onConfirm = {
                if (value != null && value in 1..100000) {
                    onTarget(value)
                    showCustom = false
                }
            },
            confirmText = L10n.t(S.Save),
            dismissText = L10n.t(S.Cancel),
            confirmEnabled = value != null && value in 1..100000
        ) {
            Text(
                L10n.t(S.TasbeehTargetHint),
                color = cs.onSurface,
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(Modifier.height(6.dp))
            OneUITextField(
                value = text,
                onValueChange = { input -> text = input.filter { it.isDigit() }.take(5) },
                placeholder = "33"
            )
            Spacer(Modifier.height(10.dp))
            Text(
                L10n.t(S.TasbeehTargetRange),
                color = cs.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
