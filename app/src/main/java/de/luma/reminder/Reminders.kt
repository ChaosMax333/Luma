package de.luma.reminder

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import de.luma.MainActivity
import de.luma.R
import de.luma.data.LumaDatabase
import de.luma.domain.*
import java.time.ZonedDateTime
import kotlinx.coroutines.*

object Reminders {
    private const val CHANNEL = "learning"
    private const val ID = 500
    const val ACTION = "de.luma.REMIND"

    fun permitted(context: Context) = Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun schedule(context: Context, options: FocusSettings) {
        val alarm = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(context, ID,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION), PendingIntent.FLAG_IMMUTABLE)
        alarm.cancel(intent)
        if (!options.remind) context.getSystemService(NotificationManager::class.java).cancel(ID)
        val next = ReminderPlan.next(options, ZonedDateTime.now()) ?: return
        if (permitted(context)) alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), intent)
    }

    fun notify(context: Context, options: FocusSettings) {
        if (!ReminderPlan.allowed(options, ZonedDateTime.now()) || !permitted(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Lernzeit", NotificationManager.IMPORTANCE_LOW))
        val launch = PendingIntent.getActivity(context, ID, Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        val message = Notification.Builder(context, CHANNEL)
            .setContentTitle("Zeit für eine kurze Sprachübung?")
            .setContentText("Drei kleine Aufgaben, wenn es gerade passt.")
            .setSmallIcon(R.drawable.ic_reminder).setAutoCancel(true).setContentIntent(launch).build()
        if (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED) manager.notify(ID, message)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = LumaDatabase.open(context)
                val options = try { db.dao().options() } finally { db.close() }
                if (options != null && options.remind) {
                    if (intent.action == Reminders.ACTION) Reminders.notify(context, options)
                    Reminders.schedule(context, options)
                }
            } catch (e: Exception) {
                Log.w("Luma", "Reminder scheduling failed", e)
            } finally { pending.finish() }
        }
    }
}
