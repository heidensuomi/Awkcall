package com.awkcall.hei.app

import android.app.Application
import com.awkcall.hei.app.call.CallNotifier
import com.awkcall.hei.app.call.CallScheduler
import com.awkcall.hei.app.data.SettingsRepository

class AwkCallApplication : Application() {
    val settings: SettingsRepository by lazy { SettingsRepository(this) }
    val scheduler: CallScheduler by lazy { CallScheduler(this, settings) }

    override fun onCreate() {
        super.onCreate()
        CallNotifier.ensureChannels(this)
    }
}
