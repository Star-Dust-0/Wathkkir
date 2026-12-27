package com.example.alarm

import android.app.*
import android.content.*
import android.graphics.BitmapFactory
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppDatabase
import com.example.receiver.NotificationActionReceiver
import com.example.ui.i18n.L10n
import com.example.ui.i18n.S
import com.example.utils.AppScopes
import com.example.utils.NotifPrefs
import kotlinx.coroutines.*

/** Secondary reconstruction of original APK AlarmReceiver, using recovered data/channel APIs. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        L10n.init(context)
        val id = intent.getIntExtra("DHIKR_ID", -1)
        if (id == -1) return
        val title = intent.getStringExtra("DHIKR_TITLE") ?: "ذكر"
        val content = intent.getStringExtra("DHIKR_CONTENT") ?: ""
        val nm = context.getSystemService(NotificationManager::class.java)
        createNotificationChannel(context)
        val notifId = 10_000 + id
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val launch = Intent(context, MainActivity::class.java).setFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        )
            .putExtra("DHIKR_ID",id).putExtra("NOTIFICATION_ID",notifId)
        fun action(name: String, code: Int) = PendingIntent.getBroadcast(context,code,
            Intent(context,NotificationActionReceiver::class.java).setAction(name).putExtra("DHIKR_ID",id)
                .putExtra("DHIKR_TITLE",title).putExtra("DHIKR_CONTENT",content).putExtra("NOTIFICATION_ID",notifId),flags)
        val rtlContent = L10n.rtl(content)
        val notification = NotificationCompat.Builder(context,NotifPrefs.channelId(context,"dhikr_channel"))
            .setContentTitle(L10n.rtl(title)).setContentText(rtlContent).setSmallIcon(R.drawable.ic_stat_prayer)
            .setStyle(NotificationCompat.BigTextStyle().bigText(rtlContent)).setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true).setContentIntent(PendingIntent.getActivity(context,id*10+1,launch,flags))
            .addAction(0,L10n.rtl(L10n.t(S.NotifReadDone)),action(NotificationActionReceiver.ACTION_MARK_AS_READ,id*10+2))
            .addAction(0,L10n.rtl(L10n.t(S.NotifRemindLater)),action(NotificationActionReceiver.ACTION_SNOOZE,id*10+3)).build()
        try { nm?.notify(notifId,notification) } catch (t: Throwable) { android.util.Log.w("AlarmReceiver", "notify failed", t) }
        if (!intent.getBooleanExtra("IS_SNOOZE",false)) {
            val pending = goAsync()
            AppScopes.io.launch {
                try { AppDatabase.getDatabase(context).dhikrDao().getDhikrById(id)?.let { if(it.isEnabled) AlarmScheduler(context).schedule(it) } }
                catch (t: Throwable) { android.util.Log.w("AlarmReceiver", "reschedule failed", t) }
                finally { pending.finish() }
            }
        }
    }
    companion object {
        fun createNotificationChannel(context: Context) {
            if(android.os.Build.VERSION.SDK_INT >= 26) {
                val nm = context.getSystemService(NotificationManager::class.java)
                NotifPrefs.configureChannel(context,nm,NotificationChannel("dhikr_channel",L10n.t(S.NotifChannelAzkar),NotificationManager.IMPORTANCE_HIGH))
            }
        }
    }
}
