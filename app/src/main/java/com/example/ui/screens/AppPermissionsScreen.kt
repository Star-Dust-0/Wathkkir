package com.example.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessAlarm
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.GetApp
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.i18n.L10n
import com.example.ui.i18n.S
import com.example.ui.oneui.OneUICard
import com.example.ui.oneui.OneUIDivider
import com.example.ui.oneui.OneUIIconBadge
import com.example.ui.oneui.OneUIRow
import com.example.ui.oneui.OneUIScreen
import com.example.ui.oneui.SectionLabel
import com.example.ui.oneui.Text
import com.example.ui.theme.OneUIActiveGreen

/**
 * 4.0 "أذونات التطبيق": the permissions the manifest really declares and that the user can change,
 * each with its live state. The state is read again every time the screen resumes, so coming back
 * from a system page shows the new answer. Tapping opens the system screen or asks.
 */
object AppPermissions {
    enum class State { GRANTED, NOT_GRANTED, DENIED }

    class Item(
        val key: String,
        val icon: ImageVector,
        val title: S,
        val why: S,
        val state: (Context) -> State,
        val act: (Context, (Array<String>) -> Unit) -> Unit
    )

    private const val PREFS = "app_permissions"

    fun asked(c: Context, perm: String) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("asked_$perm", false)
    fun markAsked(c: Context, perm: String) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("asked_$perm", true).apply()

    private fun runtime(c: Context, p: String) =
        c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun runtimeState(c: Context, p: String) =
        if (runtime(c, p)) State.GRANTED else if (asked(c, p)) State.DENIED else State.NOT_GRANTED

    fun openAppDetails(c: Context) {
        try {
            c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (t: Throwable) { android.util.Log.w("AppPermissions", "details page unavailable", t) }
    }

    private fun runtimeAct(p: Array<String>): (Context, (Array<String>) -> Unit) -> Unit = { c, request ->
        val denied = p.any { asked(c, it) && !runtime(c, it) }
        if (denied) openAppDetails(c) else { p.forEach { markAsked(c, it) }; request(p) }
    }

    /** Only permissions that appear in the manifest AND can be changed by the user. */
    fun items(): List<Item> {
        val list = ArrayList<Item>()
        if (Build.VERSION.SDK_INT >= 33) {
            list.add(Item("notif", Icons.Outlined.Notifications, S.PermNotifTitle, S.PermNotifWhy,
                { runtimeState(it, Manifest.permission.POST_NOTIFICATIONS) }, runtimeAct(arrayOf(Manifest.permission.POST_NOTIFICATIONS))))
        }
        list.add(Item("dnd", Icons.Outlined.DoNotDisturbOn, S.DndPermRowTitle, S.PermDndWhy,
            { c ->
                val granted = com.example.utils.NotificationAccess.granted(c)
                if (granted) State.GRANTED else State.NOT_GRANTED
            }, { c, _ -> com.example.utils.NotificationAccess.open(c) }))
        if (Build.VERSION.SDK_INT >= 31) {
            list.add(Item("alarm", Icons.Outlined.AccessAlarm, S.PermAlarmTitle, S.PermAlarmWhy,
                { c -> if ((c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()) State.GRANTED else State.NOT_GRANTED },
                { c, _ ->
                    try {
                        c.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + c.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (t: Throwable) { openAppDetails(c) }
                }))
        }
        list.add(Item("loc", Icons.Outlined.LocationOn, S.PermLocTitle, S.PermLocWhy,
            { c ->
                if (runtime(c, Manifest.permission.ACCESS_FINE_LOCATION) || runtime(c, Manifest.permission.ACCESS_COARSE_LOCATION)) State.GRANTED
                else if (asked(c, Manifest.permission.ACCESS_FINE_LOCATION)) State.DENIED else State.NOT_GRANTED
            },
            { c, request ->
                val p = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                if (asked(c, p[0]) && !runtime(c, p[0])) openAppDetails(c) else { p.forEach { markAsked(c, it) }; request(p) }
            }))
        if (Build.VERSION.SDK_INT >= 34) {
            list.add(Item("fsi", Icons.Outlined.Fullscreen, S.PermFsiTitle, S.PermFsiWhy,
                { c -> if ((c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).canUseFullScreenIntent()) State.GRANTED else State.NOT_GRANTED },
                { c, _ ->
                    try {
                        c.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + c.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (t: Throwable) { openAppDetails(c) }
                }))
        }
        if (Build.VERSION.SDK_INT >= 26) {
            list.add(Item("install", Icons.Outlined.GetApp, S.PermInstallTitle, S.PermInstallWhy,
                { c -> if (c.packageManager.canRequestPackageInstalls()) State.GRANTED else State.NOT_GRANTED },
                { c, _ ->
                    try {
                        c.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (t: Throwable) { openAppDetails(c) }
                }))
        }
        if (Build.VERSION.SDK_INT <= 32) {
            list.add(Item("files", Icons.Outlined.FolderOpen, S.PermFilesTitle, S.PermFilesBody,
                { runtimeState(it, Manifest.permission.READ_EXTERNAL_STORAGE) }, runtimeAct(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))))
        }
        return list
    }
}

@Composable
fun AppPermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val items = remember { AppPermissions.items() }
    OneUIScreen(title = L10n.t(S.AppPermsTitle), onBack = onBack) {
        item(key = "perm-label") { SectionLabel(L10n.t(S.AppPermsSection)) }
        item(key = "perm-list") {
            OneUICard {
                items.forEachIndexed { i, it ->
                    if (i > 0) OneUIDivider(70.dp)
                    val st = remember(tick) { it.state(context) }
                    OneUIRow(
                        title = L10n.t(it.title),
                        summary = L10n.t(it.why),
                        leading = { OneUIIconBadge(it.icon) },
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    when (st) {
                                        AppPermissions.State.GRANTED -> L10n.t(S.PermStateGranted)
                                        AppPermissions.State.DENIED -> L10n.t(S.PermStateDenied)
                                        else -> L10n.t(S.PermStateNotGranted)
                                    },
                                    color = if (st == AppPermissions.State.GRANTED) OneUIActiveGreen else cs.error,
                                    fontSize = 13.sp, fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        onClick = { it.act(context) { p -> launcher.launch(p) } }
                    )
                }
            }
        }
        item(key = "perm-note") {
            Text(
                L10n.t(S.AppPermsNote),
                color = cs.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}
