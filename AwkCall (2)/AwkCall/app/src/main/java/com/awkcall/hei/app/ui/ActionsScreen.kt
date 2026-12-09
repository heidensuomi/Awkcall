package com.awkcall.hei.app.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.awkcall.hei.app.R
import com.awkcall.hei.app.call.SetupChecks
import com.awkcall.hei.app.call.readSetupChecks
import com.awkcall.hei.app.util.secondsLabel
import kotlin.math.roundToInt

@Composable
fun ActionsScreen(vm: ActionsViewModel = viewModel()) {
    val ctx = LocalContext.current
    val ui by vm.ui.collectAsStateWithLifecycle()

    // The slider starts at the default from Settings; moving it only changes this one call.
    var chosen by rememberSaveable { mutableStateOf<Int?>(null) }
    val delaySeconds = chosen ?: ui.defaultDelay

    var checks by remember { mutableStateOf(readSetupChecks(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { checks = readSetupChecks(ctx) }

    // Denying notifications doesn't block scheduling; the hint below explains what that costs.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        checks = readSetupChecks(ctx)
        vm.schedule(delaySeconds)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Text("AwkCall", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(40.dp))

        val remaining = ui.remaining
        if (remaining == null) {
            Text("Call delay", style = MaterialTheme.typography.titleMedium)
            Text(
                secondsLabel(delaySeconds),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Slider(
                value = delaySeconds.toFloat(),
                onValueChange = { chosen = it.roundToInt() },
                valueRange = 1f..30f,
                steps = 28,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val needsPermission = Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    if (needsPermission) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        vm.schedule(delaySeconds)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Schedule Call") }
        } else {
            Text("Call scheduled", style = MaterialTheme.typography.titleMedium)
            if (remaining > 0) {
                Text(remaining.toString(), style = MaterialTheme.typography.displayMedium)
                Text(
                    if (remaining == 1) "second left" else "seconds left",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text("Calling…", style = MaterialTheme.typography.displaySmall)
            }
            Spacer(Modifier.height(24.dp))
            FilledTonalButton(onClick = vm::cancel, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel")
            }
        }

        SetupHints(checks, ctx)
    }
}

@Composable
private fun SetupHints(checks: SetupChecks, ctx: Context) {
    val pkg = ctx.packageName
    Column(Modifier.padding(top = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!checks.notifications) {
            Hint(
                "Notifications are off. The call may not show up while the screen is locked.",
                "Settings",
            ) {
                open(
                    ctx,
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
                )
            }
        }
        if (!checks.exactAlarms && Build.VERSION.SDK_INT >= 31) {
            Hint("Exact alarms are off. The call can arrive late while the phone is idle.", "Allow") {
                open(ctx, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$pkg")))
            }
        }
        if (!checks.fullScreen && Build.VERSION.SDK_INT >= 34) {
            Hint("Full-screen calls are off. On a locked screen you'll only get a notification.", "Allow") {
                open(ctx, Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$pkg")))
            }
        }
        if (checks.dnd) {
            Hint("Do Not Disturb is on, so the call may be silent.", null) {}
        }
    }
}

@Composable
private fun Hint(text: String, action: String?, onAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

private fun open(ctx: Context, intent: Intent) {
    try {
        ctx.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Some devices don't ship every settings screen.
    }
}
