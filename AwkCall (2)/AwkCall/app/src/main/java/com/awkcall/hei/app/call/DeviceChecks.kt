package com.awkcall.hei.app.call

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.provider.Settings as SystemSettings
import androidx.core.app.NotificationManagerCompat
import com.awkcall.hei.app.quick.VolumeShortcutService

object DeviceChecks {
    fun ringerNormal(ctx: Context): Boolean =
        ctx.getSystemService(AudioManager::class.java).ringerMode == AudioManager.RINGER_MODE_NORMAL

    fun ringerSilent(ctx: Context): Boolean =
        ctx.getSystemService(AudioManager::class.java).ringerMode == AudioManager.RINGER_MODE_SILENT

    /** True when any Do Not Disturb mode is filtering interruptions. */
    fun dndActive(ctx: Context): Boolean {
        val filter = ctx.getSystemService(NotificationManager::class.java).currentInterruptionFilter
        return filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }

    fun canScheduleExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun canUseFullScreenIntent(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 34 || ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    fun notificationsEnabled(ctx: Context): Boolean =
        NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    fun volumeServiceEnabled(ctx: Context): Boolean {
        val enabled = SystemSettings.Secure.getString(
            ctx.contentResolver, SystemSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val mine = ComponentName(ctx, VolumeShortcutService::class.java)
        return enabled.split(':').mapNotNull { ComponentName.unflattenFromString(it) }.any { it == mine }
    }
}

data class SetupChecks(
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val fullScreen: Boolean,
    val dnd: Boolean,
)

fun readSetupChecks(ctx: Context) = SetupChecks(
    notifications = DeviceChecks.notificationsEnabled(ctx),
    exactAlarms = DeviceChecks.canScheduleExact(ctx),
    fullScreen = DeviceChecks.canUseFullScreenIntent(ctx),
    dnd = DeviceChecks.dndActive(ctx),
)
