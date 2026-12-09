package com.awkcall.hei.app.call

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            CallNotifier.ACTION_DECLINE -> CallEngine.decline()
            CallNotifier.ACTION_END -> CallEngine.end()
        }
    }
}
