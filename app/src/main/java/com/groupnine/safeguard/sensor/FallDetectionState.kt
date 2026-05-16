package com.groupnine.safeguard.sensor

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object FallDetectionState {
    private val _fallDetected = MutableStateFlow(false)
    val fallDetected: StateFlow<Boolean> = _fallDetected

    fun triggerFall() {
        _fallDetected.value = true
    }

    fun reset() {
        _fallDetected.value = false
    }
}
