package com.awkcall.hei.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.awkcall.hei.app.AwkCallApplication
import com.awkcall.hei.app.call.CallScheduler
import com.awkcall.hei.app.data.Keys
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ActionsUi(val defaultDelay: Int, val remaining: Int?)

@OptIn(ExperimentalCoroutinesApi::class)
class ActionsViewModel(app: Application) : AndroidViewModel(app) {
    private val awk = app as AwkCallApplication
    private val repo = awk.settings

    // Seconds left, or null when nothing is scheduled. Driven by the stored trigger time, so it
    // survives the app being closed and reopened mid-countdown.
    private val remaining: Flow<Int?> = repo.pendingAt.distinctUntilChanged().flatMapLatest { at ->
        if (at == 0L) {
            flowOf(null)
        } else {
            flow {
                while (true) {
                    val left = at - System.currentTimeMillis()
                    if (left < -CallScheduler.STALE_MS) {
                        // Leftover from a reboot or a killed alarm.
                        repo.set(Keys.PENDING_AT, 0L)
                        emit(null)
                        break
                    }
                    emit(((left + 999) / 1000).toInt().coerceAtLeast(0))
                    delay(200)
                }
            }
        }
    }

    val ui: StateFlow<ActionsUi> = combine(
        repo.flow.map { it.defaultDelay }.distinctUntilChanged(),
        remaining,
    ) { delaySeconds, left -> ActionsUi(delaySeconds, left) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ActionsUi(10, null))

    fun schedule(seconds: Int) {
        viewModelScope.launch { awk.scheduler.schedule(seconds) }
    }

    fun cancel() {
        viewModelScope.launch { awk.scheduler.cancel() }
    }
}
