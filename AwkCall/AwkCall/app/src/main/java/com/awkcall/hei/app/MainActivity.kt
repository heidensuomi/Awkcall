package com.awkcall.hei.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.awkcall.hei.app.call.CallActivity
import com.awkcall.hei.app.call.CallEngine
import com.awkcall.hei.app.call.CallState
import com.awkcall.hei.app.ui.AwkCallApp
import com.awkcall.hei.app.ui.AwkCallTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {
    private var shownCallId = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as AwkCallApplication

        // A few milliseconds on the main thread, in exchange for no light/dark flash on launch.
        val initial = runBlocking { app.settings.snapshot() }
        setContent {
            val settings by app.settings.flow.collectAsStateWithLifecycle(initialValue = initial)
            AwkCallTheme(settings.themeMode, settings.dynamicColor) { AwkCallApp() }
        }

        // If the call arrives while AwkCall is open, show it straight away. The id check stops
        // the call screen from reopening when the user backs out of a call that is still ringing.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                CallEngine.state.collect { state ->
                    if (state is CallState.Ringing && state.id != shownCallId) {
                        shownCallId = state.id
                        startActivity(CallActivity.intent(this@MainActivity))
                    }
                }
            }
        }
    }
}
