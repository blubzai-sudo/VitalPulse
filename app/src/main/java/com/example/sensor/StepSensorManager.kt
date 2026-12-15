package com.example.sensor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class StepSensorMode(val label: String) {
    HARDWARE_STEP_DETECTOR("Hardware Step Detector"),
    HARDWARE_STEP_COUNTER("Hardware Step Counter"),
    ACCELEROMETER_PEDOMETER("Motion Step Sensor"),
    UNAVAILABLE("Manual Only")
}

sealed interface StepSensorReading {
    data class CumulativeCounter(val totalStepsSinceBoot: Int) : StepSensorReading
    data class StepDetected(val increment: Int = 1) : StepSensorReading
}

class StepSensorManager(context: Context) {

    private val appContext = context.applicationContext
    private val sensorManager =
        appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val stepDetectorSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

    private val stepCounterSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    private val accelerometerSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    val hasHardwareStepSensor: Boolean
        get() = stepDetectorSensor != null || stepCounterSensor != null

    val hasAnyStepSensor: Boolean
        get() = hasHardwareStepSensor || accelerometerSensor != null

    fun hasActivityRecognitionPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun resolvePreferredMode(): StepSensorMode {
        val canUseHardware = hasActivityRecognitionPermission()
        return when {
            canUseHardware && stepDetectorSensor != null -> StepSensorMode.HARDWARE_STEP_DETECTOR
            canUseHardware && stepCounterSensor != null -> StepSensorMode.HARDWARE_STEP_COUNTER
            accelerometerSensor != null -> StepSensorMode.ACCELEROMETER_PEDOMETER
            else -> StepSensorMode.UNAVAILABLE
        }
    }

    /**
     * Observes real walking steps using the best available on-device sensor:
     * 1. TYPE_STEP_DETECTOR (instant per-step hardware interrupt when ACTIVITY_RECOGNITION granted)
     * 2. TYPE_STEP_COUNTER (zero-latency hardware pedometer counter when ACTIVITY_RECOGNITION granted)
     * 3. TYPE_ACCELEROMETER (calibrated GaitPeakDetector using live StepSensitivity)
     *
     * Also feeds throttled (~10 Hz) motion samples to StepTrackerStore so the Live Sensor Monitor
     * displays real-time walking pulses regardless of which mode is active.
     */
    fun observeSteps(
        isBackgroundService: Boolean = false,
        onModeChanged: (StepSensorMode) -> Unit = {}
    ): Flow<StepSensorReading> = callbackFlow {
        val manager = sensorManager
        if (manager == null) {
            onModeChanged(StepSensorMode.UNAVAILABLE)
            close()
            return@callbackFlow
        }

        val canUseHardware = hasActivityRecognitionPermission()
        val gaitDetector = GaitPeakDetector(StepTrackerStore.state.value.sensitivity)
        var lastMotionUiEmitMs = 0L
        var useAccelerometerForSteps = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val values = event?.values ?: return
                if (values.isEmpty()) return

                when (event.sensor.type) {
                    Sensor.TYPE_STEP_DETECTOR -> {
                        trySend(StepSensorReading.StepDetected(values.size.coerceAtLeast(1)))
                    }

                    Sensor.TYPE_STEP_COUNTER -> {
                        trySend(StepSensorReading.CumulativeCounter(values[0].toInt()))
                    }

                    Sensor.TYPE_ACCELEROMETER -> {
                        if (values.size < 3) return
                        // Always read the latest sensitivity chosen in the Live Sensor Monitor
                        gaitDetector.sensitivity = StepTrackerStore.state.value.sensitivity
                        val result = gaitDetector.onAccelerometerSample(
                            x = values[0],
                            y = values[1],
                            z = values[2],
                            timestampNs = event.timestamp
                        )
                        val nowMs = System.currentTimeMillis()
                        if (nowMs - lastMotionUiEmitMs >= 110L) {
                            lastMotionUiEmitMs = nowMs
                            StepTrackerStore.recordMotionSample(result.linearAcceleration)
                        }
                        if (useAccelerometerForSteps && result.stepDetected) {
                            trySend(StepSensorReading.StepDetected(1))
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        var activeMode = StepSensorMode.UNAVAILABLE

        // 1. Try instant hardware STEP_DETECTOR first
        if (canUseHardware && stepDetectorSensor != null) {
            val ok = manager.registerListener(
                listener,
                stepDetectorSensor,
                SensorManager.SENSOR_DELAY_FASTEST,
                0
            )
            if (ok) {
                activeMode = StepSensorMode.HARDWARE_STEP_DETECTOR
            }
        }

        // 2. Next try hardware STEP_COUNTER with zero report latency
        if (activeMode == StepSensorMode.UNAVAILABLE && canUseHardware && stepCounterSensor != null) {
            val ok = manager.registerListener(
                listener,
                stepCounterSensor,
                SensorManager.SENSOR_DELAY_FASTEST,
                0
            )
            if (ok) {
                activeMode = StepSensorMode.HARDWARE_STEP_COUNTER
            }
        }

        // 3. Universal fallback: real-time accelerometer gait peak detector
        if (activeMode == StepSensorMode.UNAVAILABLE && accelerometerSensor != null) {
            useAccelerometerForSteps = true
            val ok = manager.registerListener(
                listener,
                accelerometerSensor,
                SensorManager.SENSOR_DELAY_GAME,
                0
            )
            if (ok) {
                activeMode = StepSensorMode.ACCELEROMETER_PEDOMETER
            }
        } else if (activeMode != StepSensorMode.UNAVAILABLE && !isBackgroundService && accelerometerSensor != null) {
            // In foreground UI mode only, attach a low-rate accelerometer feed solely for the Live Monitor waveform
            useAccelerometerForSteps = false
            manager.registerListener(
                listener,
                accelerometerSensor,
                SensorManager.SENSOR_DELAY_UI
            )
        }

        Log.i(TAG, "Step sensing started in mode=$activeMode (bg=$isBackgroundService, activityPerm=$canUseHardware)")
        StepTrackerStore.updateMode(activeMode, isBackgroundService = isBackgroundService)
        onModeChanged(activeMode)

        if (activeMode == StepSensorMode.UNAVAILABLE) {
            close()
            return@callbackFlow
        }

        awaitClose {
            manager.unregisterListener(listener)
        }
    }

    companion object {
        private const val TAG = "StepSensorManager"
    }
}
