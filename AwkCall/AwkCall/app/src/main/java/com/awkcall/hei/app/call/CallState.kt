package com.awkcall.hei.app.call

sealed interface CallState {
    data object Idle : CallState
    data class Ringing(val id: Long, val name: String, val number: String) : CallState
    data class Active(
        val id: Long,
        val name: String,
        val number: String,
        /** SystemClock.elapsedRealtime() at the moment the call was answered. */
        val answeredAt: Long,
    ) : CallState
}
