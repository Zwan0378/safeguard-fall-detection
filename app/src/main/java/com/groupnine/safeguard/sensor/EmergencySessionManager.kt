package com.groupnine.safeguard.sensor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EmergencyState(
    val active: Boolean = false,
    val remainingSeconds: Int = 0,
    val triggerFinalAction: Boolean = false,
    val cancelled: Boolean = false
)

object EmergencySessionManager {
    private val _state = MutableStateFlow(EmergencyState())
    val state = _state.asStateFlow()

    private var job: Job? = null

    @OptIn(ExperimentalStdlibApi::class)
    fun startCountdown(seconds: Int = 30) {
        job?.cancel()

        _state.value = EmergencyState(remainingSeconds = seconds)

        job = CoroutineScope(Dispatchers.Default).launch {
            for (i in seconds downTo 0) {
                _state.value = _state.value.copy(
                    remainingSeconds = i,
                    active = true
                )
                delay(1000)
            }

            _state.value = _state.value.copy(active = false, triggerFinalAction = true)
        }
    }

    fun cancel() {
        job?.cancel()
        _state.value = _state.value.copy(active = false, remainingSeconds = 0, cancelled = true)
    }
}