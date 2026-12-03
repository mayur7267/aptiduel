package com.apticks.app.core

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.apticks.app.MainActivity
import com.apticks.app.R
import kotlinx.coroutines.CompletableDeferred
import java.util.Calendar

// An evening nudge on days you haven't played the Daily (ReminderState.swift).
// The phone sets them itself (no server or push): the next week's 8 pm
// reminders are planned whenever the app learns how today is going, so a
// day you've already played gets none, and if you stop opening the app they
// stop after a week instead of nagging for ever.

data class Reminder(val id: String, val fireAt: Long, val title: String, val body: String)

object ReminderPlan {
    const val HOUR = 20
    const val PREFIX = "apticks-daily-"
    const val DAYS = 7

    fun next(now: Long, doneToday: Boolean, streak: Int): List<Reminder> {
        val plan = mutableListOf<Reminder>()
        for (offset in 0 until DAYS) {
            val c = Calendar.getInstance().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, HOUR); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            if (c.timeInMillis <= now || (offset == 0 && doneToday)) continue
            // Only the next one can count on the streak still being alive.
            val body = if (plan.isEmpty() && streak >= 2) "Don't lose your $streak-day streak 🔥 5 questions, about 3 minutes."
                else "5 new placement questions, the same for everyone. About 3 minutes."
            val key = String.format("%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
            plan += Reminder(PREFIX + key, c.timeInMillis, "Today's Daily is ready ⚡", body)
        }
        return plan
    }
}

class ReminderState(private val context: Context, private val prefs: SharedPreferences) {
    var on by mutableStateOf(prefs.getBoolean(ON, false))
        private set
    // The offer after a Daily was answered (yes or no), so it isn't repeated.
    var offered by mutableStateOf(prefs.getBoolean(OFFERED, false))
        private set
    // Notifications are off for Apticks in Settings: only Settings can fix it.
    var blocked by mutableStateOf(false)
        private set
    private var last = false to 0

    // Set by the activity: asks Android for the notification permission.
    var askPermission: (suspend () -> Boolean)? = null

    val shouldOffer get() = !on && !offered

    fun dismissOffer() { offered = true; prefs.edit().putBoolean(OFFERED, true).apply() }

    private fun allowed(): Boolean = Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    suspend fun turnOn(doneToday: Boolean? = null, streak: Int? = null): Boolean {
        if (doneToday != null) last = doneToday to last.second
        if (streak != null) last = last.first to streak
        dismissOffer()
        val ok = allowed() || (askPermission?.invoke() ?: false)
        blocked = !ok
        if (!ok) return false
        on = true
        prefs.edit().putBoolean(ON, true).apply()
        reschedule()
        return true
    }

    fun turnOff() {
        on = false
        prefs.edit().putBoolean(ON, false).apply()
        cancelAll()
    }

    // Call whenever the app learns how today is going (home loading).
    fun update(doneToday: Boolean, streak: Int) {
        last = doneToday to streak
        reschedule()
    }

    private fun alarms() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun pending(id: String, r: Reminder? = null): PendingIntent {
        val i = Intent(context, ReminderReceiver::class.java).setAction(id)
        if (r != null) i.putExtra("title", r.title).putExtra("body", r.body)
        return PendingIntent.getBroadcast(context, id.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun cancelAll() {
        prefs.getStringSet(PLANNED, emptySet())!!.forEach { alarms().cancel(pending(it)) }
        prefs.edit().putStringSet(PLANNED, emptySet()).apply()
    }

    private fun reschedule() {
        if (!on) return
        // Turned off in Settings since: nothing would show.
        val ok = allowed()
        blocked = !ok
        if (!ok) return
        cancelAll()
        val plan = ReminderPlan.next(System.currentTimeMillis(), last.first, last.second)
        // A 10-minute window (Android's least for an inexact alarm): an
        // allow-while-idle alarm may come up to an hour late, and exact
        // alarms need a permission a reminder app doesn't get.
        plan.forEach { r -> alarms().setWindow(AlarmManager.RTC_WAKEUP, r.fireAt, WINDOW, pending(r.id, r)) }
        prefs.edit().putStringSet(PLANNED, plan.map { it.id }.toSet()).apply()
    }

    companion object {
        const val ON = "apticks-reminder-on"
        const val OFFERED = "apticks-reminder-offered"
        const val PLANNED = "apticks-reminder-planned"
        const val CHANNEL = "daily"
        const val WINDOW = 10 * 60 * 1000L
    }
}

// Shows a planned reminder. Tapping it opens the Daily tab.
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(ReminderState.CHANNEL, "Daily Challenge", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java).putExtra("open_daily", true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = android.app.Notification.Builder(context, ReminderState.CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(intent.getStringExtra("title"))
            .setContentText(intent.getStringExtra("body"))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(intent.action.hashCode(), n) }
    }
}

// The activity answers the permission prompt through this.
class PermissionAsk {
    var pending: CompletableDeferred<Boolean>? = null
}
