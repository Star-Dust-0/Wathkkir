package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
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
            title = t("البحث عن تحديثات", "Check for updates"),
            summary = summary,
            leading = { OneUIIconBadge(Icons.Outlined.SystemUpdate) },
            trailing = {
                if (available != null) UpdatePill(t("تنزيل", "Download"), openPage)
                else if (allowed && state !is UpdateChecker.State.Checking) UpdatePill(t("بحث", "Check")) { UpdateChecker.manualCheck(ctx) }
            },
            onClick = { if (available != null) openPage() else if (allowed) UpdateChecker.manualCheck(ctx) }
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
