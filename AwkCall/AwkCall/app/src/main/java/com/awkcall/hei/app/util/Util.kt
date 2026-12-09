package com.awkcall.hei.app.util

import android.content.BroadcastReceiver
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale

fun secondsLabel(n: Int): String = if (n == 1) "1 second" else "$n seconds"

fun formatDuration(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
    else String.format(Locale.US, "%02d:%02d", m, sec)
}

/** Runs [block] on the main thread and keeps the receiver alive until it finishes. */
fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
        try {
            block()
        } catch (e: Exception) {
            Log.e("AwkCall", "receiver work failed", e)
        } finally {
            pending.finish()
        }
    }
}
