package com.securecall.telecom

import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory holder of live calls, shared between CallService and the in-call UI. */
object CallManager {
    private val _calls = MutableStateFlow<List<Call>>(emptyList())
    val calls: StateFlow<List<Call>> = _calls.asStateFlow()

    /** Bumped whenever any call changes state so Compose re-reads call.state / details. */
    private val _tick = MutableStateFlow(0)
    val tick: StateFlow<Int> = _tick.asStateFlow()

    private val _audio = MutableStateFlow<CallAudioState?>(null)
    val audio: StateFlow<CallAudioState?> = _audio.asStateFlow()

    @Volatile var service: InCallService? = null

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) = bump()
        override fun onDetailsChanged(call: Call, details: Call.Details) = bump()
    }

    private fun bump() { _tick.value = _tick.value + 1 }

    fun add(call: Call) {
        call.registerCallback(callback)
        _calls.value = _calls.value + call
        bump()
    }

    fun remove(call: Call) {
        call.unregisterCallback(callback)
        _calls.value = _calls.value - call
        bump()
    }

    fun updateAudio(state: CallAudioState?) { _audio.value = state }

    @Suppress("DEPRECATION")
    fun primary(): Call? =
        _calls.value.firstOrNull { it.state == Call.STATE_RINGING } ?: _calls.value.firstOrNull()
}
