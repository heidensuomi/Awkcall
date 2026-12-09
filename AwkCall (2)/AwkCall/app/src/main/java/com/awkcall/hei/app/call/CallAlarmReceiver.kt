package com.awkcall.hei.app.call

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.awkcall.hei.app.AwkCallApplication
import com.awkcall.hei.app.data.Keys
import com.awkcall.hei.app.quick.AwkCallWidget
import com.awkcall.hei.app.util.runAsync

class CallAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as AwkCallApplication
        runAsync {
            // Cancelled in the meantime: nothing to do.
            if (app.settings.pendingAtNow() == 0L) return@runAsync
            app.settings.set(Keys.PENDING_AT, 0L)
            AwkCallWidget.refresh(app)

            if (!CallEngine.start(app, app.settings.snapshot())) return@runAsync
            try {
                ContextCompat.startForegroundService(app, Intent(app, CallService::class.java))
            } catch (e: Exception) {
                // Android refused the foreground service; a notification still lets the user open the call.
                CallNotifier.notifyIncoming(app, CallEngine.state.value)
            }
        }
    }
}
