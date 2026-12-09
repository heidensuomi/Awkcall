package com.awkcall.hei.app.call

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import com.awkcall.hei.app.R

object CallNotifier {
    const val NOTIFICATION_ID = 4101
    const val CHANNEL_INCOMING = "incoming_call"
    const val CHANNEL_ONGOING = "ongoing_call"
    const val ACTION_DECLINE = "com.awkcall.hei.app.DECLINE"
    const val ACTION_END = "com.awkcall.hei.app.END"

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        // Sound and vibration are handled by CallEngine, so the channels stay quiet.
        val incoming = NotificationChannel(CHANNEL_INCOMING, "Incoming calls", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Simulated incoming calls"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val ongoing = NotificationChannel(CHANNEL_ONGOING, "Ongoing call", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Shown while a simulated call is active"
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannels(listOf(incoming, ongoing))
    }

    fun build(context: Context, state: CallState): Notification {
        ensureChannels(context)
        return when (state) {
            is CallState.Ringing -> incoming(context, state)
            is CallState.Active -> ongoing(context, state)
            CallState.Idle -> NotificationCompat.Builder(context, CHANNEL_ONGOING)
                .setSmallIcon(R.drawable.ic_stat_call)
                .setContentTitle(context.getString(R.string.app_name))
                .build()
        }
    }

    /** Fallback when the foreground service can't be started. */
    @SuppressLint("MissingPermission")
    fun notifyIncoming(context: Context, state: CallState) {
        val nm = NotificationManagerCompat.from(context)
        if (nm.areNotificationsEnabled()) nm.notify(NOTIFICATION_ID, build(context, state))
    }

    private fun incoming(context: Context, state: CallState.Ringing): Notification {
        val person = Person.Builder().setName(state.name.ifBlank { "Unknown" }).setImportant(true).build()
        val open = activity(context, answer = false, code = 10)
        val answer = activity(context, answer = true, code = 11)
        val decline = broadcast(context, ACTION_DECLINE, 12)
        return NotificationCompat.Builder(context, CHANNEL_INCOMING)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle(state.name.ifBlank { "Unknown" })
            .setContentText("Incoming call")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .setStyle(NotificationCompat.CallStyle.forIncomingCall(person, decline, answer))
            .build()
    }

    private fun ongoing(context: Context, state: CallState.Active): Notification {
        val person = Person.Builder().setName(state.name.ifBlank { "Unknown" }).setImportant(true).build()
        val startedAtWall = System.currentTimeMillis() - (SystemClock.elapsedRealtime() - state.answeredAt)
        return NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle(state.name.ifBlank { "Unknown" })
            .setContentText("Ongoing call")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(true)
            .setShowWhen(true)
            .setWhen(startedAtWall)
            .setContentIntent(activity(context, answer = false, code = 10))
            .setStyle(NotificationCompat.CallStyle.forOngoingCall(person, broadcast(context, ACTION_END, 13)))
            .build()
    }

    private fun activity(context: Context, answer: Boolean, code: Int): PendingIntent =
        PendingIntent.getActivity(
            context, code, CallActivity.intent(context, answer),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun broadcast(context: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, code, Intent(context, CallActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
}
