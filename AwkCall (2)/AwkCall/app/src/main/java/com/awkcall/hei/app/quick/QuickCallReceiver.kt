package com.awkcall.hei.app.quick

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.awkcall.hei.app.AwkCallApplication
import com.awkcall.hei.app.util.runAsync

/** Widget tap. Works without the app being open. */
class QuickCallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as AwkCallApplication
        runAsync {
            Toast.makeText(app, app.scheduler.quickStart(), Toast.LENGTH_SHORT).show()
        }
    }
}
