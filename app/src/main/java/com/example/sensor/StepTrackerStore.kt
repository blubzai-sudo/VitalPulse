package com.example.sensor

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class StepTrackerLiveState(
    val isSensorActive: Boolean = false,
    val isBackgroundServiceRunning: Boolean = false,
    val activeMode: StepSensorMode = StepSensorMode.UNAVAILABLE,
    val sensitivity: StepSensitivity = StepSensitivity.BALANCED,
    val liveMotionLevel: Float = 0f,
    val recentMotionSamples: List<Float> = emptyList(),
    val sessionDetectedSteps: Int = 0,
    val pendingBackgroundSteps: Int = 0,
    val lastStepTimestampMs: Long = 0L,
    val cadenceStepsPerMin: Int = 0,
    val todayDisplaySteps: Int = 0,
    val todayStepGoal: Int = 10000
)

/**
 * Shared in-process state store connecting the background StepCounterService (when pocket mode
 * is active) or foreground sensor runner directly to HealthViewModel and the Live Sensor Monitor UI.
 */
object StepTrackerStore {
    private const val MAX_WAVEFORM_SAMPLES = 36

    private val _state = MutableStateFlow(StepTrackerLiveState())
    val state: StateFlow<StepTrackerLiveState> = _state.asStateFlow()

    private val _stepDeltas = MutableSharedFlow<Int>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.SUSPEND
    )
    val stepDeltas: SharedFlow<Int> = _stepDeltas.asSharedFlow()

    private val recentStepTimestampsMs = ArrayDeque<Long>()

    fun updateMode(mode: StepSensorMode, isBackgroundService: Boolean) {
        _state.update {
            it.copy(
                activeMode = mode,
                isSensorActive = mode != StepSensorMode.UNAVAILABLE,
                isBackgroundServiceRunning = isBackgroundService && mode != StepSensorMode.UNAVAILABLE
            )
        }
    }

    fun setBackgroundServiceStopped() {
        _state.update {
            it.copy(
                isBackgroundServiceRunning = false,
                pendingBackgroundSteps = 0
            )
        }
    }

    fun setSensitivity(sensitivity: StepSensitivity) {
        _state.update { it.copy(sensitivity = sensitivity) }
    }

    fun updateTodayDisplayGoal(todaySteps: Int, stepGoal: Int) {
        _state.update {
            it.copy(
                todayDisplaySteps = todaySteps.coerceAtLeast(0),
                todayStepGoal = stepGoal.coerceAtLeast(1000)
            )
        }
    }

    fun addPendingBackgroundSteps(delta: Int) {
        if (delta <= 0) return
        _state.update { it.copy(pendingBackgroundSteps = it.pendingBackgroundSteps + delta) }
    }

    fun consumePendingBackgroundSteps(flushed: Int) {
        if (flushed <= 0) return
        _state.update {
            it.copy(pendingBackgroundSteps = (it.pendingBackgroundSteps - flushed).coerceAtLeast(0))
        }
    }

    fun clearPendingBackgroundSteps() {
        _state.update { it.copy(pendingBackgroundSteps = 0, todayDisplaySteps = 0) }
    }

    fun recordMotionSample(linearAcceleration: Float) {
        val clamped = linearAcceleration.coerceIn(0f, 6f)
        _state.update { current ->
            val nextSamples = if (current.recentMotionSamples.size >= MAX_WAVEFORM_SAMPLES) {
                current.recentMotionSamples.drop(1) + clamped
            } else {
                current.recentMotionSamples + clamped
            }
            current.copy(
                liveMotionLevel = clamped,
                recentMotionSamples = nextSamples
            )
        }
    }

    fun recordDetectedSteps(delta: Int, nowMs: Long = System.currentTimeMillis()) {
        if (delta <= 0) return
        synchronized(recentStepTimestampsMs) {
            repeat(delta.coerceAtMost(20)) {
                recentStepTimestampsMs.addLast(nowMs)
            }
            val cutoff = nowMs - 20_000L
            while (recentStepTimestampsMs.isNotEmpty() && recentStepTimestampsMs.first() < cutoff) {
                recentStepTimestampsMs.removeFirst()
            }
            val cadence = if (recentStepTimestampsMs.size >= 2) {
                val spanMs = (nowMs - recentStepTimestampsMs.first()).coerceAtLeast(1500L)
                ((recentStepTimestampsMs.size.toDouble() / spanMs.toDouble()) * 60_000.0).toInt().coerceIn(0, 240)
            } else {
                0
            }
            _state.update {
                it.copy(
                    sessionDetectedSteps = it.sessionDetectedSteps + delta,
                    lastStepTimestampMs = nowMs,
                    cadenceStepsPerMin = cadence,
                    todayDisplaySteps = it.todayDisplaySteps + delta
                )
            }
        }
        _stepDeltas.tryEmit(delta)
    }

    fun resetSessionCounter() {
        synchronized(recentStepTimestampsMs) {
            recentStepTimestampsMs.clear()
        }
        _state.update {
            it.copy(
                sessionDetectedSteps = 0,
                cadenceStepsPerMin = 0,
                lastStepTimestampMs = 0L
            )
        }
    }
}
