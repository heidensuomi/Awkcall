package com.awkcall.hei.app.call

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.awkcall.hei.app.AwkCallApplication
import com.awkcall.hei.app.data.ThemeMode
import com.awkcall.hei.app.ui.AwkCallTheme
import com.awkcall.hei.app.util.formatDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class CallActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as AwkCallApplication
        handle(intent)

        lifecycleScope.launch {
            if (app.settings.snapshot().keepAwake) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        setContent {
            AwkCallTheme(ThemeMode.Dark, dynamicColor = false) {
                val state by CallEngine.state.collectAsStateWithLifecycle()
                // Declined, ended, timed out: nothing left to show.
                LaunchedEffect(state is CallState.Idle) {
                    if (state is CallState.Idle) finish()
                }
                Surface(color = Color.Black, modifier = Modifier.fillMaxSize()) {
                    when (val s = state) {
                        is CallState.Ringing -> IncomingContent(s)
                        is CallState.Active -> ActiveContent(s)
                        CallState.Idle -> Unit
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_ANSWER, false)) {
            CallEngine.answer()
            intent.removeExtra(EXTRA_ANSWER)
        }
    }

    // Like a real phone: a volume press quiets the ringer.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val volumeKey = keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (volumeKey && CallEngine.state.value is CallState.Ringing) {
            CallEngine.silence()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        private const val EXTRA_ANSWER = "answer"

        fun intent(context: Context, answer: Boolean = false): Intent =
            Intent(context, CallActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_ANSWER, answer)
    }
}

@Composable
private fun IncomingContent(state: CallState.Ringing) {
    CallLayout(name = state.name, number = state.number, subtitle = "Incoming call") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            RoundCallButton("Decline", Color(0xFFD93025), rotation = 135f) { CallEngine.decline() }
            RoundCallButton("Answer", Color(0xFF1E8E3E), rotation = 0f) { CallEngine.answer() }
        }
    }
}

@Composable
private fun ActiveContent(state: CallState.Active) {
    var elapsed by remember(state.answeredAt) {
        mutableLongStateOf(SystemClock.elapsedRealtime() - state.answeredAt)
    }
    LaunchedEffect(state.answeredAt) {
        while (true) {
            elapsed = SystemClock.elapsedRealtime() - state.answeredAt
            delay(500)
        }
    }
    CallLayout(name = state.name, number = state.number, subtitle = formatDuration(elapsed / 1000)) {
        RoundCallButton("End call", Color(0xFFD93025), rotation = 135f) { CallEngine.end() }
    }
}

@Composable
private fun CallLayout(
    name: String,
    number: String,
    subtitle: String,
    buttons: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(subtitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(48.dp))
        Avatar(name)
        Spacer(Modifier.height(24.dp))
        Text(
            name.ifBlank { "Unknown" },
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
        if (number.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(number, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.weight(1f))
        buttons()
    }
}

@Composable
private fun Avatar(name: String) {
    val initial = name.trim().firstOrNull()?.takeIf { it.isLetter() }?.uppercase()
    Box(
        Modifier
            .size(96.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (initial != null) {
            Text(initial, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
        } else {
            Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(48.dp))
        }
    }
}

@Composable
private fun RoundCallButton(label: String, color: Color, rotation: Float, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledIconButton(
            onClick = onClick,
            modifier = Modifier.size(72.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = color, contentColor = Color.White),
        ) {
            Icon(Icons.Filled.Call, contentDescription = label, modifier = Modifier.rotate(rotation).size(32.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
    }
}
