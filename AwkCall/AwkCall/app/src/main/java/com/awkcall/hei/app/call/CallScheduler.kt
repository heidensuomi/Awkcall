package com.awkcall.hei.app.call

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.awkcall.hei.app.data.Keys
import com.awkcall.hei.app.data.SettingsRepository
import com.awkcall.hei.app.quick.AwkCallWidget
import com.awkcall.hei.app.util.secondsLabel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class ScheduleResult { Scheduled, AlreadyScheduled, CallInProgress }

class CallScheduler(context: Context, private val settings: SettingsRepository) {
    private val context = context.applicationContext
    private val alarms = this.context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()

    // One fixed PendingIntent: scheduling twice replaces the alarm instead of stacking a second one.
    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, 1,
        Intent(context, CallAlarmReceiver::class.java).setAction(ACTION_FIRE),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    suspend fun schedule(seconds: Int): ScheduleResult = mutex.withLock {
        if (CallEngine.state.value !is CallState.Idle) return@withLock ScheduleResult.CallInProgress
        val now = System.currentTimeMillis()
        val existing = settings.pendingAtNow()
        if (existing != 0L && existing > now - STALE_MS) return@withLock ScheduleResult.AlreadyScheduled

        val delayMs = seconds.coerceIn(1, 30) * 1000L
        // Record the pending call before arming the alarm, so a 1 second alarm can't beat the write.
        settings.set(Keys.PENDING_AT, now + delayMs)
        val trigger = SystemClock.elapsedRealtime() + delayMs
        val pi = alarmIntent()
        try {
            if (DeviceChecks.canScheduleExact(context)) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, trigger, pi)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, trigger, pi)
            }
        } catch (e: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, trigger, pi)
        }
        AwkCallWidget.refresh(context)
        ScheduleResult.Scheduled
    }

    suspend fun cancel() = mutex.withLock {
        alarms.cancel(alarmIntent())
        settings.set(Keys.PENDING_AT, 0L)
        AwkCallWidget.refresh(context)
    }

    /** Used by the widget and the volume shortcut. Returns a short message to show. */
    suspend fun quickStart(): String {
        val s = settings.snapshot()
        if (!s.quickEnabled) return "Quick activation is off in Settings"
        return when (schedule(s.shortcutDelay)) {
            ScheduleResult.Scheduled -> "Call in ${secondsLabel(s.shortcutDelay)}"
            ScheduleResult.AlreadyScheduled -> "A call is already scheduled"
            ScheduleResult.CallInProgress -> "A call is already in progress"
        }
    }

    companion object {
        const val ACTION_FIRE = "com.awkcall.hei.app.FIRE_CALL"
        const val STALE_MS = 60_000L
    }
}
