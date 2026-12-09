package com.awkcall.hei.app.quick

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.awkcall.hei.app.AwkCallApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Opt-in. Android only hands volume key presses to apps through an accessibility service.
 * This one asks for no window content and ignores every accessibility event; it only watches
 * for both volume buttons held together. Key presses are never consumed.
 */
class VolumeShortcutService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var settingsJob: Job? = null
    private var holdJob: Job? = null
    private var enabled = false
    private var upHeld = false
    private var downHeld = false

    override fun onServiceConnected() {
        val app = application as AwkCallApplication
        settingsJob = scope.launch {
            app.settings.flow.collect { enabled = it.quickEnabled && it.volumeShortcut }
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!enabled) return false
        val down = when (event.action) {
            KeyEvent.ACTION_DOWN -> true
            KeyEvent.ACTION_UP -> false
            else -> return false
        }
        when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> upHeld = down
            KeyEvent.KEYCODE_VOLUME_DOWN -> downHeld = down
            else -> return false
        }
        if (upHeld && downHeld) {
            // A completed job stays non-null until a button is released, so it fires once per hold.
            if (holdJob == null) {
                holdJob = scope.launch {
                    delay(HOLD_MS)
                    val app = application as AwkCallApplication
                    Toast.makeText(app, app.scheduler.quickStart(), Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            holdJob?.cancel()
            holdJob = null
        }
        return false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val HOLD_MS = 1000L
    }
}
