package com.awkcall.hei.app.call

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import com.awkcall.hei.app.data.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Owns the simulated call: state, ringtone, vibration and timers.
 * Everything here runs on the main thread. Nothing ever touches a real phone call.
 */
object CallEngine {
    private const val RING_TIMEOUT_MS = 45_000L
    private const val WAKE_LOCK_MS = 60_000L

    private val _state = MutableStateFlow<CallState>(CallState.Idle)
    val state: StateFlow<CallState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var appContext: Context? = null
    private var ringer: Ringer? = null
    private var buzzer: Buzzer? = null
    private var timeoutJob: Job? = null
    private var autoEndJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var autoEndSeconds = 0
    private var nextId = 1L

    /** Starts ringing. Returns false if a call is already in progress. */
    fun start(context: Context, s: AppSettings): Boolean {
        if (_state.value !is CallState.Idle) return false
        val app = context.applicationContext
        appContext = app
        autoEndSeconds = s.autoEndSeconds
        _state.value = CallState.Ringing(nextId++, s.callerName, s.callerNumber)
        acquireWakeLock(app)

        // Respect Do Not Disturb and the ringer switch instead of promising sound we can't deliver.
        val mayAlert = !DeviceChecks.dndActive(app)
        if (mayAlert && s.ringtoneEnabled && DeviceChecks.ringerNormal(app)) {
            val r = ringer ?: Ringer(app).also { ringer = it }
            r.play(s.ringtoneUri, s.ringtoneVolume, loop = true)
        }
        if (mayAlert && s.vibrationEnabled && !DeviceChecks.ringerSilent(app)) {
            val b = buzzer ?: Buzzer(app).also { buzzer = it }
            b.start(s.vibrationPattern, s.vibrationStrength, repeat = true, ringing = true)
        }
        timeoutJob = scope.launch {
            delay(RING_TIMEOUT_MS)
            if (_state.value is CallState.Ringing) finish()
        }
        return true
    }

    /** Volume button while ringing: quiet the ringer but keep the call on screen. */
    fun silence() {
        ringer?.stop()
        buzzer?.cancel()
    }

    fun answer() {
        val current = _state.value as? CallState.Ringing ?: return
        timeoutJob?.cancel()
        silence()
        releaseWakeLock()
        _state.value = CallState.Active(current.id, current.name, current.number, SystemClock.elapsedRealtime())
        if (autoEndSeconds > 0) {
            autoEndJob = scope.launch {
                delay(autoEndSeconds * 1000L)
                end()
            }
        }
    }

    fun decline() {
        if (_state.value is CallState.Ringing) finish()
    }

    fun end() {
        if (_state.value is CallState.Active) finish()
    }

    private fun finish() {
        timeoutJob?.cancel()
        autoEndJob?.cancel()
        ringer?.stop()
        buzzer?.cancel()
        releaseWakeLock()
        _state.value = CallState.Idle
        appContext?.let { NotificationManagerCompat.from(it).cancel(CallNotifier.NOTIFICATION_ID) }
    }

    private fun acquireWakeLock(context: Context) {
        releaseWakeLock()
        val pm = context.getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AwkCall:ringing").apply {
            setReferenceCounted(false)
            acquire(WAKE_LOCK_MS)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }
}
