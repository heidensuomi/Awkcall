package com.awkcall.hei.app.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.awkcall.hei.app.R
import com.awkcall.hei.app.call.DeviceChecks
import com.awkcall.hei.app.data.Keys
import com.awkcall.hei.app.data.ThemeMode
import com.awkcall.hei.app.data.VibrationPattern
import com.awkcall.hei.app.quick.AwkCallWidget
import com.awkcall.hei.app.util.secondsLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class SettingsDialog { Name, Number, AutoEnd, Vibration, Theme, VolumeShortcut }

private val AUTO_END_OPTIONS = listOf(0, 15, 30, 60, 120, 300)

private fun autoEndLabel(seconds: Int): String = when (seconds) {
    0 -> "Off"
    60 -> "1 minute"
    120 -> "2 minutes"
    300 -> "5 minutes"
    else -> secondsLabel(seconds)
}

@Composable
fun SettingsScreen(vm: SettingsViewModel = viewModel()) {
    val ctx = LocalContext.current
    val loaded by vm.settings.collectAsStateWithLifecycle()
    val s = loaded ?: return
    val previewing by vm.previewing.collectAsStateWithLifecycle()

    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    var serviceOn by remember { mutableStateOf(DeviceChecks.volumeServiceEnabled(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { serviceOn = DeviceChecks.volumeServiceEnabled(ctx) }
    DisposableEffect(Unit) { onDispose { vm.stopFeedback() } }

    val defaultRingtone = remember { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) }
    val ringtoneTitle by produceState("Default", s.ringtoneUri) {
        value = withContext(Dispatchers.IO) {
            val uri = if (s.ringtoneUri.isEmpty()) defaultRingtone else Uri.parse(s.ringtoneUri)
            runCatching { RingtoneManager.getRingtone(ctx, uri)?.getTitle(ctx) }.getOrNull() ?: "Default"
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val picked = result.data?.let {
                IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            }
            if (picked != null) {
                vm.set(Keys.RINGTONE_URI, if (picked == defaultRingtone) "" else picked.toString())
            }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            "Settings",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp),
        )

        SectionHeader("General")
        SliderRow("Default countdown", { secondsLabel(it) }, s.defaultDelay, 1..30) {
            vm.set(Keys.DEFAULT_DELAY, it)
        }
        ClickRow("Caller name", s.callerName) { dialog = SettingsDialog.Name }
        ClickRow("Caller number", s.callerNumber.ifBlank { "Not set" }) { dialog = SettingsDialog.Number }
        ClickRow("End call automatically", autoEndLabel(s.autoEndSeconds)) { dialog = SettingsDialog.AutoEnd }
        SwitchRow("Keep screen awake", "During simulated calls", s.keepAwake) { vm.set(Keys.KEEP_AWAKE, it) }

        SectionHeader("Sound and vibration")
        SwitchRow("Ringtone", null, s.ringtoneEnabled) { vm.set(Keys.RINGTONE_ENABLED, it) }
        ClickRow("Select ringtone", ringtoneTitle, enabled = s.ringtoneEnabled) {
            val existing = if (s.ringtoneUri.isEmpty()) defaultRingtone else Uri.parse(s.ringtoneUri)
            picker.launch(
                Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing)
            )
        }
        ClickRow(
            if (previewing) "Stop preview" else "Preview ringtone",
            "Plays for a few seconds",
            enabled = s.ringtoneEnabled,
        ) {
            if (!previewing && !DeviceChecks.ringerNormal(ctx)) {
                Toast.makeText(ctx, "Your phone isn't set to ring, so this may be silent", Toast.LENGTH_SHORT).show()
            }
            vm.togglePreview()
        }
        SliderRow(
            "Ringtone volume",
            { "$it%, relative to your ring volume" },
            s.ringtoneVolume, 5..100,
            enabled = s.ringtoneEnabled,
        ) { vm.set(Keys.RINGTONE_VOLUME, it) }
        SwitchRow("Vibration", null, s.vibrationEnabled) { vm.set(Keys.VIBRATION_ENABLED, it) }
        ClickRow("Vibration pattern", s.vibrationPattern.label, enabled = s.vibrationEnabled) {
            dialog = SettingsDialog.Vibration
        }
        if (vm.canAdjustStrength) {
            SliderRow(
                "Vibration strength",
                { "$it%" },
                s.vibrationStrength, 10..100,
                enabled = s.vibrationEnabled,
            ) {
                vm.set(Keys.VIBRATION_STRENGTH, it)
                vm.previewVibration(s.vibrationPattern, it)
            }
        }

        SectionHeader("Appearance")
        ClickRow("Theme", themeLabel(s.themeMode)) { dialog = SettingsDialog.Theme }
        if (Build.VERSION.SDK_INT >= 31) {
            SwitchRow("Dynamic colors", "Use colors from your wallpaper", s.dynamicColor) {
                vm.set(Keys.DYNAMIC_COLOR, it)
            }
        }

        SectionHeader("Quick activation")
        SwitchRow(
            "Quick activation",
            "Let the widget and volume shortcut start a call without opening AwkCall",
            s.quickEnabled,
        ) { vm.set(Keys.QUICK_ENABLED, it) }
        SliderRow(
            "Shortcut countdown",
            { secondsLabel(it) },
            s.shortcutDelay, 1..30,
            enabled = s.quickEnabled,
        ) { vm.setShortcutDelay(it) }

        val widgetManager = remember { AppWidgetManager.getInstance(ctx) }
        val pinSupported = widgetManager.isRequestPinAppWidgetSupported
        ClickRow(
            "Home-screen widget",
            if (pinSupported) "Add it to your home screen" else "Add it from your launcher's widget list",
        ) {
            if (pinSupported) {
                widgetManager.requestPinAppWidget(ComponentName(ctx, AwkCallWidget::class.java), null, null)
            } else {
                Toast.makeText(ctx, "Long-press your home screen and pick the AwkCall widget", Toast.LENGTH_LONG).show()
            }
        }
        SwitchRow(
            "Volume-button shortcut",
            "Hold both volume buttons for a second",
            s.volumeShortcut,
            enabled = s.quickEnabled,
        ) { on ->
            when {
                !on -> vm.set(Keys.VOLUME_SHORTCUT, false)
                serviceOn -> vm.set(Keys.VOLUME_SHORTCUT, true)
                else -> dialog = SettingsDialog.VolumeShortcut
            }
        }
        if (s.volumeShortcut && !serviceOn) {
            ClickRow("Accessibility settings", "AwkCall isn't switched on there yet") {
                openAccessibilitySettings(ctx)
            }
        }

        SectionHeader("Privacy")
        Text(
            stringResource(R.string.privacy_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
        )
    }

    val close = { dialog = null }
    when (dialog) {
        SettingsDialog.Name -> TextDialog(
            "Caller name", s.callerName, KeyboardType.Text, allowBlank = false,
            onSave = { vm.set(Keys.CALLER_NAME, it) }, onDismiss = close,
        )
        SettingsDialog.Number -> TextDialog(
            "Caller number", s.callerNumber, KeyboardType.Phone, allowBlank = true,
            onSave = { vm.set(Keys.CALLER_NUMBER, it) }, onDismiss = close,
        )
        SettingsDialog.AutoEnd -> ChoiceDialog(
            "End call automatically",
            AUTO_END_OPTIONS.map { autoEndLabel(it) },
            AUTO_END_OPTIONS.indexOf(s.autoEndSeconds).coerceAtLeast(0),
            onSelect = { vm.set(Keys.AUTO_END, AUTO_END_OPTIONS[it]) },
            onDismiss = close,
        )
        SettingsDialog.Vibration -> ChoiceDialog(
            "Vibration pattern",
            VibrationPattern.entries.map { it.label },
            s.vibrationPattern.ordinal,
            onSelect = {
                val pattern = VibrationPattern.entries[it]
                vm.set(Keys.VIBRATION_PATTERN, pattern.name)
                vm.previewVibration(pattern, s.vibrationStrength)
            },
            onDismiss = close,
        )
        SettingsDialog.Theme -> ChoiceDialog(
            "Theme",
            ThemeMode.entries.map { themeLabel(it) },
            s.themeMode.ordinal,
            onSelect = { vm.set(Keys.THEME_MODE, ThemeMode.entries[it].name) },
            onDismiss = close,
        )
        SettingsDialog.VolumeShortcut -> AlertDialog(
            onDismissRequest = close,
            title = { Text("Volume-button shortcut") },
            text = {
                Text(
                    "Android only lets an app see volume button presses through an accessibility " +
                        "service, so AwkCall has to be switched on in Accessibility settings. It only " +
                        "listens for the volume buttons and doesn't read your screen.\n\n" +
                        "Hold both volume buttons for about a second to start a call. This works with " +
                        "the screen on and may not work with it off, depending on the phone. On " +
                        "Android 13 and up you may first need to allow restricted settings for " +
                        "AwkCall in App info."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.set(Keys.VOLUME_SHORTCUT, true)
                    dialog = null
                    openAccessibilitySettings(ctx)
                }) { Text("Open settings") }
            },
            dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
        )
        null -> Unit
    }
}

private fun themeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.System -> "Follow system"
    ThemeMode.Light -> "Light"
    ThemeMode.Dark -> "Dark"
}

private fun openAccessibilitySettings(ctx: Context) {
    try {
        ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    } catch (_: ActivityNotFoundException) {
    }
}
