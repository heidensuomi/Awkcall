package com.awkcall.hei.app.ui

import android.app.Application
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.awkcall.hei.app.AwkCallApplication
import com.awkcall.hei.app.call.Buzzer
import com.awkcall.hei.app.call.Ringer
import com.awkcall.hei.app.data.AppSettings
import com.awkcall.hei.app.data.Keys
import com.awkcall.hei.app.data.VibrationPattern
import com.awkcall.hei.app.quick.AwkCallWidget
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val awk = app as AwkCallApplication
    private val ringer = Ringer(app)
    private val buzzer = Buzzer(app)
    private var previewJob: Job? = null

    val settings: StateFlow<AppSettings?> =
        awk.settings.flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val canAdjustStrength: Boolean = buzzer.canAdjustStrength

    private val _previewing = MutableStateFlow(false)
    val previewing: StateFlow<Boolean> = _previewing.asStateFlow()

    fun <T> set(key: Preferences.Key<T>, value: T) {
        viewModelScope.launch { awk.settings.set(key, value) }
    }

    fun setShortcutDelay(seconds: Int) {
        viewModelScope.launch {
            awk.settings.set(Keys.SHORTCUT_DELAY, seconds)
            AwkCallWidget.refresh(awk)
        }
    }

    fun togglePreview() {
        if (_previewing.value) {
            stopPreview()
            return
        }
        val s = settings.value ?: return
        previewJob = viewModelScope.launch {
            _previewing.value = true
            ringer.play(s.ringtoneUri, s.ringtoneVolume, loop = false)
            delay(5_000)
            stopPreview()
        }
    }

    fun previewVibration(pattern: VibrationPattern, strength: Int) {
        buzzer.start(pattern, strength, repeat = false, ringing = false)
    }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        ringer.stop()
        _previewing.value = false
    }

    fun stopFeedback() {
        stopPreview()
        buzzer.cancel()
    }

    override fun onCleared() {
        ringer.stop()
        buzzer.cancel()
    }
}
