package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import com.example.lockwidgets.HomeWidgets

/** Base provider: refreshes widget content and the shared tick on lifecycle events. */
abstract class BaseWathakkerWidgetProvider : AppWidgetProvider() {
    /** The HomeWidgets family name of this provider, e.g. "Hero" for HeroWidgetProvider. */
    private val kind: String get() = javaClass.simpleName.removeSuffix("WidgetProvider")

    override fun onReceive(context: Context, intent: android.content.Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        val intentCopy = android.content.Intent(intent)
        com.example.lockwidgets.LockWidgets.widgetExecutor.execute {
            try {
                super.onReceive(app, intentCopy)
            } finally {
                pending?.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle?) {
        // A resize only affects this widget family, so only it is redrawn.
        HomeWidgets.updateAll(context, false, kind)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateKind(context, kind)
        WidgetTickScheduler.schedule(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val e = context.getSharedPreferences("fajr_prefs", 0).edit()
        for (id in appWidgetIds) {
            e.remove("widget_bg_color_$id")
            e.remove("widget_bar_color_$id")
            e.remove("widget_tap_$id")
            e.remove("widget_pattern_$id")
            e.remove("widget_oneui_color_$id")
        }
        e.apply()
        // Re-evaluate the shared pulse: LockWidgets.schedule cancels it only when no widget of
        // ANY family remains, so deleting the last com.example.widget.* instance stops the pulse
        // immediately instead of at the next (possibly doze-deferred) tick delivery.
        WidgetTickScheduler.schedule(context)
    }

    override fun onEnabled(context: Context) {
        WidgetUpdater.updateAll(context)
        WidgetTickScheduler.schedule(context)
    }
}

/** One UI prayer progress + date tile widget (3.2.2). */
class OneUIWidgetProvider : BaseWathakkerWidgetProvider()

class HeroWidgetProvider : BaseWathakkerWidgetProvider()

class NextPrayerWidgetProvider : BaseWathakkerWidgetProvider()

class PrayerBarWidgetProvider : BaseWathakkerWidgetProvider()
class ScheduleWidgetProvider : BaseWathakkerWidgetProvider()
class HijriWidgetProvider : BaseWathakkerWidgetProvider()
class GregorianWidgetProvider : BaseWathakkerWidgetProvider()
class DayPrayerWidgetProvider : BaseWathakkerWidgetProvider()
class PillWidgetProvider : BaseWathakkerWidgetProvider()
class ClockWidgetProvider : BaseWathakkerWidgetProvider()
class WideBarWidgetProvider : BaseWathakkerWidgetProvider()
class IqamaWidgetProvider : BaseWathakkerWidgetProvider()
class IqamaSmallWidgetProvider : BaseWathakkerWidgetProvider()
