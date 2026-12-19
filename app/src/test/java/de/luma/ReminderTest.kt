package de.luma

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import de.luma.domain.FocusSettings
import de.luma.reminder.Reminders
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReminderTest {
    @Test fun noPermissionNoAlarmAndOnlyOnePendingReminder() {
        val app = RuntimeEnvironment.getApplication()
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))
        val options = FocusSettings(remind = true, minute = 0, quiet = false)
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Reminders.schedule(app, options)
        assertTrue(alarms.scheduledAlarms.isEmpty())
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Reminders.schedule(app, options)
        Reminders.schedule(app, options.copy(minute = 30))
        assertEquals(1, alarms.scheduledAlarms.size)
        Reminders.notify(app, options.copy(quiet = true, quietFrom = 0, quietTo = 0))
        assertEquals(0, notifications.size())
        Reminders.notify(app, options)
        assertEquals(1, notifications.size())
        Reminders.schedule(app, options.copy(remind = false))
        assertTrue(alarms.scheduledAlarms.isEmpty())
        assertEquals(0, notifications.size())
    }
}
