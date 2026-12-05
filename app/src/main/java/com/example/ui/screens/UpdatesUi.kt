package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.i18n.L10n
import com.example.ui.i18n.Lang
import com.example.ui.oneui.OneUICard
import com.example.ui.oneui.OneUIDivider
import com.example.ui.oneui.OneUIIconBadge
import com.example.ui.oneui.OneUIRow
import com.example.ui.oneui.OneUISwitch
import com.example.ui.oneui.Text
import com.example.utils.UpdateChecker
import com.example.utils.UpdateFlow
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.utils.plainClickable

private fun t(ar: String, en: String) = if (L10n.lang == Lang.AR) ar else en

/** Small outlined pill in the theme's accent, used for the row actions. */
@Composable
internal fun UpdatePill(label: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.clip(RoundedCornerShape(50)).border(BorderStroke(1.dp, cs.primary), RoundedCornerShape(50))
            .plainClickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = cs.primary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
}

private fun mb(b: Long) = String.format(java.util.Locale.US, "%.1f", b / 1048576.0)

/** One state for both the home card and the Settings row: what the update is doing right now. */
internal fun updateActive(): Boolean =
    UpdateChecker.allowed && (UpdateChecker.state is UpdateChecker.State.Available || UpdateFlow.state !is UpdateFlow.State.Idle)

internal fun updateTitle(): String = when (UpdateFlow.state) {
    is UpdateFlow.State.Downloading -> t("جارٍ تحميل التحديث", "Downloading the update")
    is UpdateFlow.State.Ready -> t("التحديث جاهز للتثبيت", "The update is ready to install")
    is UpdateFlow.State.Failed -> t("تعذّر تحميل التحديث", "The update could not be downloaded")
    else -> t("يتوفر تحديث جديد", "A new update is available")
}

internal fun updateSub(): String {
    val st = UpdateFlow.state
    val v = (UpdateChecker.state as? UpdateChecker.State.Available)?.version ?: UpdateChecker.asset?.version ?: ""
    return when (st) {
        is UpdateFlow.State.Downloading -> if (st.total > 0) t("${mb(st.done)} من ${mb(st.total)} ميجابايت", "${mb(st.done)} of ${mb(st.total)} MB") else t("جارٍ التحميل", "Downloading")
        is UpdateFlow.State.Ready -> t("لو أغلقت شاشة النظام، اضغط تثبيت لفتحها مرة أخرى", "If you closed the system screen, tap Install to open it again")
        is UpdateFlow.State.Failed -> t("تحقق من الاتصال ثم حاول مرة أخرى", "Check your connection and try again")
        else -> {
            val size = UpdateChecker.asset?.size ?: 0L
            val tail = if (size > 0) t(" · ${size / 1048576} ميجابايت", " · ${size / 1048576} MB") else ""
            t("وذكّر $v", "Wathkkir $v") + tail
        }
    }
}

/** A circular progress ring with the percentage in the middle. */
@Composable
fun UpdateRing(percent: Int, size: androidx.compose.ui.unit.Dp, stroke: androidx.compose.ui.unit.Dp, textSize: Int) {
    val cs = MaterialTheme.colorScheme
    val track = cs.onSurface.copy(alpha = 0.18f)
    val arc = cs.primary
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val d = Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, false, Offset(w / 2, w / 2), d, style = Stroke(w))
            drawArc(arc, -90f, 360f * percent / 100f, false, Offset(w / 2, w / 2), d, style = Stroke(w, cap = StrokeCap.Round))
        }
        Text("$percent%", color = cs.onSurface, fontSize = textSize.sp, fontWeight = FontWeight.Bold)
    }
}

/** The trailing control shared by the card and the Settings row: the button for the current state, or the ring. */
@Composable
fun UpdateAction(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    when (val st = UpdateFlow.state) {
        is UpdateFlow.State.Downloading -> Box(modifier.clickable { UpdateFlow.progressScreen = true }) { UpdateRing(st.percent, 52.dp, 5.dp, 13) }
        is UpdateFlow.State.Ready -> com.example.ui.oneui.OneUIButton(t("تثبيت", "Install"), { UpdateFlow.start(ctx) }, modifier, true)
        is UpdateFlow.State.Failed -> com.example.ui.oneui.OneUIButton(t("إعادة المحاولة", "Try again"), { UpdateFlow.start(ctx) }, modifier, true)
        else -> com.example.ui.oneui.OneUIButton(t("اضغط للتحديث", "Tap to update"), { UpdateFlow.start(ctx) }, modifier, true)
    }
}

/** The full screen shown while the APK downloads: ring, percentage in the middle, and a way to cancel. */
@Composable
fun UpdateProgressScreen() {
    val st = UpdateFlow.state as? UpdateFlow.State.Downloading
    if (!UpdateFlow.progressScreen || st == null) return
    val cs = MaterialTheme.colorScheme
    Dialog(onDismissRequest = { UpdateFlow.progressScreen = false }, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Box(Modifier.fillMaxSize().background(cs.background), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                UpdateRing(st.percent, 200.dp, 16.dp, 48)
                Spacer(Modifier.height(24.dp))
                Text(t("جارٍ تحميل وذكّر ${UpdateChecker.asset?.version ?: ""}", "Downloading Wathkkir ${UpdateChecker.asset?.version ?: ""}"),
                    color = cs.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(updateSub() + t(" · بعد التحميل تفتح شاشة التثبيت تلقائيًا", " · the install screen opens when it finishes"),
                    color = cs.onSurfaceVariant, fontSize = 15.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                UpdatePill(t("إلغاء", "Cancel")) { UpdateFlow.cancel(); UpdateFlow.progressScreen = false }
            }
        }
    }
}

/** Settings > Updates: automatic switch, internet permission, and the manual check. */
@Composable
fun UpdatesCard() {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val state = UpdateChecker.state
    val allowed = UpdateChecker.allowed
    val current = UpdateChecker.currentVersion(ctx)
    val openPage = {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UpdateChecker.PAGE)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: ActivityNotFoundException) {}
    }
    val available = state as? UpdateChecker.State.Available
    val summary = when {
        !allowed -> t("اسمح بالاتصال بالإنترنت أولًا", "Allow internet access first")
        state is UpdateChecker.State.Checking -> t("جارٍ البحث...", "Checking...")
        available != null -> t("يتوفر إصدار ${available.version}", "Version ${available.version} is available")
        state is UpdateChecker.State.UpToDate -> t("أنت على أحدث إصدار ($current)", "You have the latest version ($current)")
        state is UpdateChecker.State.Failed -> t("تعذّر البحث، حاول لاحقًا", "Couldn't check, try again later")
        else -> t("الإصدار الحالي $current", "Current version $current")
    }
    OneUICard {
        OneUIRow(
            title = t("البحث التلقائي عن التحديثات", "Check for updates automatically"),
            summary = t("مرة واحدة عند فتح التطبيق لأول مرة في اليوم", "Once, the first time you open the app each day"),
            leading = { OneUIIconBadge(Icons.Outlined.Update) },
            trailing = { OneUISwitch(UpdateChecker.auto, { UpdateChecker.setAuto(ctx, it) }) }
        )
        OneUIDivider(70.dp)
        OneUIRow(
            title = t("السماح بالاتصال بالإنترنت", "Allow internet access"),
            summary = t("مطلوبة للبحث عن التحديثات فقط", "Needed only to check for updates"),
            leading = { OneUIIconBadge(Icons.Outlined.Language) },
            trailing = {
                UpdatePill(if (allowed) t("إيقاف", "Turn off") else t("السماح", "Allow")) { UpdateChecker.setAllowed(ctx, !allowed) }
            }
        )
        OneUIDivider(70.dp)
        OneUIRow(
            title = if (updateActive()) updateTitle() else t("البحث عن تحديثات", "Check for updates"),
            summary = if (updateActive()) updateSub() else summary,
            leading = { OneUIIconBadge(Icons.Outlined.SystemUpdate) },
            trailing = {
                if (updateActive()) UpdateAction()
                else if (allowed && state !is UpdateChecker.State.Checking) UpdatePill(t("بحث", "Check")) { UpdateChecker.manualCheck(ctx) }
            },
            onClick = { if (!updateActive() && allowed) UpdateChecker.manualCheck(ctx) }
        )
    }
    Text(
        t("لا تُرسل أي بيانات شخصية. يُقارن رقم الإصدار فقط.", "No personal data is sent. Only the version number is compared."),
        color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

/** The welcome-flow card: the in-app consent for update checks. */
@Composable
fun UpdatesConsentCard(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(cs.surface).padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.CloudDownload, null, tint = cs.primary, modifier = Modifier.size(44.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(t("السماح بالاتصال بالإنترنت", "Allow internet access"), color = cs.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            t("يبحث وذكّر عن الإصدار الجديد مرة واحدة يوميًا عند فتح التطبيق، ولا يرسل أي بيانات شخصية.",
                "Wathkkir looks for a new version once a day when you open the app, and sends no personal data."),
            color = cs.onSurfaceVariant, fontSize = 16.sp, textAlign = TextAlign.Center, lineHeight = 24.sp
        )
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(50)).background(cs.primary)
                .plainClickable { UpdateChecker.setAllowed(ctx, true); onDone() },
            contentAlignment = Alignment.Center
        ) { Text(t("السماح", "Allow"), color = cs.onPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(50)).plainClickable { UpdateChecker.setAllowed(ctx, false); onDone() },
            contentAlignment = Alignment.Center
        ) { Text(t("ليس الآن", "Not now"), color = cs.primary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
    }
    Text(
        t("الإنترنت مطلوبة للبحث عن التحديثات فقط، ويمكنك تغيير ذلك لاحقًا من الإعدادات.", "Internet access is needed only to check for updates. You can change this later in Settings."),
        color = cs.onSurfaceVariant, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)
    )
}
