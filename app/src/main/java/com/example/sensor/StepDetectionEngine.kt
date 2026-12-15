package com.example.sensor

import kotlin.math.abs
import kotlin.math.sqrt

enum class StepSensitivity(
    val label: String,
    val description: String,
    val peakThreshold: Float,
    val valleyThreshold: Float,
    val minStepIntervalMs: Long
) {
    HIGH(
        label = "High",
        description = "Best for light steps or loose pockets",
        peakThreshold = 0.85f,
        valleyThreshold = 0.25f,
        minStepIntervalMs = 260L
    ),
    BALANCED(
        label = "Balanced",
        description = "Recommended for everyday walking",
        peakThreshold = 1.15f,
        valleyThreshold = 0.35f,
        minStepIntervalMs = 280L
    ),
    LOW(
        label = "Low",
        description = "Filters out bumpy rides and hand movement",
        peakThreshold = 1.65f,
        valleyThreshold = 0.50f,
        minStepIntervalMs = 310L
    );

    companion object {
        fun fromRaw(raw: String?): StepSensitivity =
            entries.firstOrNull { it.name == raw } ?: BALANCED
    }
}

data class GaitSampleResult(
    val stepDetected: Boolean,
    val linearAcceleration: Float
)

/**
 * Pure, orientation-independent accelerometer gait peak detector.
 * Uses an exponential moving average gravity estimator so the phone works
 * reliably in any pocket angle, bag, or hand position.
 */
class GaitPeakDetector(
    initialSensitivity: StepSensitivity = StepSensitivity.BALANCED
) {
    @Volatile
    var sensitivity: StepSensitivity = initialSensitivity

    private var gravityEstimate = STANDARD_GRAVITY
    private var smoothedLinear = 0f
    private var peakArmed = false
    private var peakMax = 0f
    private var lastStepTimestampNs = 0L

    fun reset() {
        gravityEstimate = STANDARD_GRAVITY
        smoothedLinear = 0f
        peakArmed = false
        peakMax = 0f
        lastStepTimestampNs = 0L
    }

    fun onAccelerometerSample(
        x: Float,
        y: Float,
        z: Float,
        timestampNs: Long
    ): GaitSampleResult {
        val currentSens = sensitivity
        val magnitude = sqrt(x * x + y * y + z * z)
        // Low-pass filter tracks baseline gravity regardless of phone tilt
        gravityEstimate = GRAVITY_ALPHA * gravityEstimate + (1f - GRAVITY_ALPHA) * magnitude
        val linearAccel = magnitude - gravityEstimate
        // Smooth short micro-jitter while preserving stride peaks
        smoothedLinear = 0.65f * smoothedLinear + 0.35f * linearAccel

        val elapsedMs = if (lastStepTimestampNs == 0L || timestampNs < lastStepTimestampNs) {
            Long.MAX_VALUE
        } else {
            (timestampNs - lastStepTimestampNs) / 1_000_000L
        }

        var stepDetected = false
        if (!peakArmed && smoothedLinear >= currentSens.peakThreshold) {
            peakArmed = true
            peakMax = smoothedLinear
        } else if (peakArmed) {
            if (smoothedLinear > peakMax) {
                peakMax = smoothedLinear
            }
            if (smoothedLinear <= currentSens.valleyThreshold) {
                peakArmed = false
                if (elapsedMs >= currentSens.minStepIntervalMs && peakMax <= MAX_VALID_PEAK_MS2) {
                    lastStepTimestampNs = timestampNs
                    stepDetected = true
                }
                peakMax = 0f
            }
        }

        return GaitSampleResult(
            stepDetected = stepDetected,
            linearAcceleration = abs(smoothedLinear).coerceIn(0f, 10f)
        )
    }

    companion object {
        const val STANDARD_GRAVITY = 9.80665f
        private const val GRAVITY_ALPHA = 0.88f
        private const val MAX_VALID_PEAK_MS2 = 18.0f
    }
}

data class CounterDeltaResult(
    val stepDelta: Int,
    val nextBaselineDateKey: String,
    val nextBaselineCount: Int
)

/**
 * Pure, reboot-safe and day-rollover-safe delta tracker for Android's cumulative
 * Sensor.TYPE_STEP_COUNTER hardware pedometer.
 */
class HardwareCounterDeltaTracker {
    private var lastSessionCounter: Int? = null

    fun resetSession() {
        lastSessionCounter = null
    }

    fun onCounterReading(
        todayDateKey: String,
        totalStepsSinceBoot: Int,
        savedBaselineDateKey: String?,
        savedBaselineCount: Int?
    ): CounterDeltaResult {
        val safeCount = totalStepsSinceBoot.coerceAtLeast(0)
        val previous = lastSessionCounter
        lastSessionCounter = safeCount

        val delta = if (previous == null) {
            // First event of session: recover steps accumulated since last saved checkpoint today
            if (savedBaselineDateKey == todayDateKey &&
                savedBaselineCount != null &&
                safeCount >= savedBaselineCount
            ) {
                (safeCount - savedBaselineCount).coerceIn(0, MAX_RECOVERY_DELTA)
            } else {
                0
            }
        } else if (safeCount > previous) {
            (safeCount - previous).coerceIn(0, MAX_SINGLE_TICK_DELTA)
        } else {
            // Device rebooted mid-session or counter reset
            0
        }

        return CounterDeltaResult(
            stepDelta = delta,
            nextBaselineDateKey = todayDateKey,
            nextBaselineCount = safeCount
        )
    }

    companion object {
        private const val MAX_RECOVERY_DELTA = 50000
        private const val MAX_SINGLE_TICK_DELTA = 5000
    }
}
