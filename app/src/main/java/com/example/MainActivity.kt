package com.example

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.example.fajr.data.FajrPreferences
import com.example.ui.screens.MainScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.widget.WidgetUpdater
import com.example.lockwidgets.HomeWidgets

class MainActivity : AppCompatActivity() {
    private val mainViewModel: MainViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        // 4.2.5: the watch sync talks to Play Services and refreshing the channels is a binder call
        // per channel. Both used to run on the main thread on every resume, before the first frame.
        lifecycleScope.launch(Dispatchers.IO) {
            try { FajrPreferences(this@MainActivity).awaitLoaded() }
            catch (t: Throwable) { android.util.Log.w("MainActivity", "prefs hydrate failed", t) }
            try { com.example.utils.WearSync.push(this@MainActivity) }
            catch (t: Throwable) { android.util.Log.w("MainActivity", "wear sync failed", t) }
            try { com.example.utils.NotifPrefs.refreshChannels(this@MainActivity) }
            catch (t: Throwable) { android.util.Log.w("MainActivity", "channel refresh failed", t) }
        }
        // The "today" statistics window is keyed on the local day; resuming is the moment to notice
        // that the day rolled over while the process was alive.
        mainViewModel.refreshToday()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // A widget tap that targets a specific tab starts the activity fresh, without saved state.
        val state = if (HomeWidgets.handleIntent(intent)) null else savedInstanceState
        super.onCreate(state)
        com.example.ui.i18n.L10n.init(this)
        ThemeSettings.init(this)
        com.example.FontScaleSettings.init(this)
        com.example.utils.Digits.init(this)
        // 4.2.5: none of these is needed before the first frame - they read preferences, open the
        // UpdateChecker's HTTP client or touch shared state. Deferred off the main thread.
        lifecycleScope.launch(Dispatchers.IO) {
            try { com.example.utils.AppHaptics.load(this@MainActivity) }
            catch (t: Throwable) { android.util.Log.w("MainActivity", "haptics load failed", t) }
            try { com.example.lockwidgets.IqamaMinutes.load(this@MainActivity) }
            catch (t: Throwable) { android.util.Log.w("MainActivity", "iqama load failed", t) }
            try { com.example.utils.UpdateChecker.init(this@MainActivity) }
            catch (t: Throwable) { android.util.Log.w("MainActivity", "update init failed", t) }
            try { com.example.utils.UpdateChecker.autoCheck(this@MainActivity) }
            catch (t: Throwable) { android.util.Log.w("MainActivity", "update check failed", t) }
        }
        FajrPreferences.preload(this)
        lifecycleScope.launch(Dispatchers.IO) {
            try { FajrPreferences(this@MainActivity).awaitLoaded() }
            catch (t: Throwable) { android.util.Log.w("MainActivity", "startup prefs load failed", t) }
            try { WidgetUpdater.updateAll(this@MainActivity) }
            catch (t: Throwable) { android.util.Log.w("MainActivity", "startup widget update failed", t) }
            try { com.example.prayer.alerts.PrayerAlertScheduler.scheduleAll(this@MainActivity) }
            catch (t: Throwable) { android.util.Log.w("MainActivity", "startup alert schedule failed", t) }
        }
        handleIntent(intent)
        enableEdgeToEdge()
        setContent {
            val appFont by mainViewModel.appFont.collectAsStateWithLifecycle()
            val dark = ThemeSettings.isDark()
            val dynamicColor by ThemeSettings.dynamicColor.collectAsStateWithLifecycle()
            val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
            var onb by remember { mutableStateOf(com.example.ui.Onboarding.isPending(this@MainActivity)) }
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= 33 && !onb &&
                    androidx.core.content.ContextCompat.checkSelfPermission(
                        this@MainActivity, android.Manifest.permission.POST_NOTIFICATIONS
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    try {
                        launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    } catch (e: Exception) {
                        android.util.Log.w("MainActivity", "startup task failed", e)
                    }
                }
            }
            MyApplicationTheme(fontChoice = appFont, darkTheme = dark, dynamicColor = dynamicColor) {
                MainScreen(mainViewModel)
                com.example.ui.screens.UpdateProgressScreen()
                if (onb) com.example.ui.Onboarding.Host { onb = false } else com.example.ui.PermissionFlow.Host()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
        if (HomeWidgets.handleIntent(intent)) {
            setIntent(intent)
            recreate()
        }
    }

    private fun handleIntent(intent: Intent?) {
        HomeWidgets.handleIntent(intent)
        com.example.ui.ShortcutNav.fromIntent(intent)
        com.example.ui.ShortcutNav.publish(this)
        val dhikrId = intent?.getIntExtra("DHIKR_ID", -1) ?: -1
        if (dhikrId != -1) mainViewModel.onDhikrSelectedFromNotification(dhikrId)
    }
}
