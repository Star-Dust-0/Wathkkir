package com.example.receiver
import android.app.NotificationManager
import android.content.*
import com.example.alarm.AlarmScheduler
import com.example.data.*
import com.example.ui.i18n.L10n
import com.example.utils.PrayerTrackerStore
import kotlinx.coroutines.*
/** Secondary reconstruction of original APK receiver action routing. */
class NotificationActionReceiver : BroadcastReceiver() {
 override fun onReceive(context: Context, intent: Intent) {
  L10n.init(context)
  val notificationId = intent.getIntExtra("NOTIFICATION_ID",-1)
  val id = intent.getIntExtra("DHIKR_ID",-1)
  if(notificationId != -1) context.getSystemService(NotificationManager::class.java)?.cancel(notificationId)
  // 3.7.0: "تم أداء الصلاة" on an adhan or iqama notification marks that prayer for that day
  // in متتبع الصلوات. Handled before the dhikr branch, which returns early without a dhikr id.
  if(intent.action == ACTION_PRAYER_DONE) {
   val prayer = intent.getIntExtra(EXTRA_PRAYER,-1)
   val date = intent.getStringExtra(EXTRA_DATE) ?: PrayerTrackerStore.todayKey()
   if(prayer in 0..4) PrayerTrackerStore.setDone(context,date,prayer,true)
   // 3.7.1: once the prayer is marked, its other bell notifications (adhan, iqama, early) have nothing left to say.
   val bell = intArrayOf(0,2,3,4,5).getOrNull(prayer)
   if(bell != null) {
    val nm = context.getSystemService(NotificationManager::class.java)
    for(k in intArrayOf(0,1,3)) nm?.cancel(400 + bell + k*10)
    com.example.prayer.alerts.PrayerAlertReceiver.restoreDndIfOwnedBy(context, bell)
   }
   return
  }
  if(id == -1) return
  when(intent.action) {
   ACTION_MARK_AS_READ -> { val pending=goAsync(); CoroutineScope(Dispatchers.IO).launch {
    try { val db=AppDatabase.getDatabase(context); DhikrRepository(db,db.dhikrDao(),db.tagDao(),db.historyDao()).markAsRead(id) }
    catch (t: Throwable) { android.util.Log.w("NotificationAction", "markAsRead failed", t) }
    finally {pending.finish()}
   } }
   ACTION_SNOOZE -> AlarmScheduler(context).scheduleSnooze(id,intent.getStringExtra("DHIKR_TITLE") ?: "ذكر",intent.getStringExtra("DHIKR_CONTENT") ?: "",10)
  }
 }
 companion object {
  const val ACTION_MARK_AS_READ="com.example.ACTION_MARK_AS_READ"
  const val ACTION_SNOOZE="com.example.ACTION_SNOOZE"
  const val ACTION_PRAYER_DONE="com.example.ACTION_PRAYER_DONE"
  const val EXTRA_PRAYER="PRAYER_INDEX"
  const val EXTRA_DATE="PRAYER_DATE"
 }
}
