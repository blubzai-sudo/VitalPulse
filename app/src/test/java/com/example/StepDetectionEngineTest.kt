package com.example

import com.example.sensor.GaitPeakDetector
import com.example.sensor.HardwareCounterDeltaTracker
import com.example.sensor.StepSensitivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class StepDetectionEngineTest {

    private fun simulateStrideSignal(
        detector: GaitPeakDetector,
        strideCount: Int,
        peakAmplitudeMs2: Float,
        stridePeriodMs: Long = 520L,
        sampleIntervalMs: Long = 20L
    ): Int {
        var detected = 0
        var timeMs = 1_000L

        // Warm up gravity estimate on tilted pocket orientation (unit vector ~ (0.5, 0.7, 0.51))
        val ux = 0.5f
        val uy = 0.7f
        val uz = 0.509902f
        repeat(25) {
            detector.onAccelerometerSample(
                x = GaitPeakDetector.STANDARD_GRAVITY * ux,
                y = GaitPeakDetector.STANDARD_GRAVITY * uy,
                z = GaitPeakDetector.STANDARD_GRAVITY * uz,
                timestampNs = timeMs * 1_000_000L
            )
            timeMs += sampleIntervalMs
        }

        val samplesPerStride = (stridePeriodMs / sampleIntervalMs).toInt().coerceAtLeast(10)
        repeat(strideCount) {
            for (i in 0 until samplesPerStride) {
                val phase = i.toDouble() / samplesPerStride.toDouble()
                val dynamicAccel = (sin(phase * 2.0 * PI) * peakAmplitudeMs2).toFloat()
                val totalMag = GaitPeakDetector.STANDARD_GRAVITY + dynamicAccel
                val result = detector.onAccelerometerSample(
                    x = totalMag * ux,
                    y = totalMag * uy,
                    z = totalMag * uz,
                    timestampNs = timeMs * 1_000_000L
                )
                if (result.stepDetected) {
                    detected++
                }
                timeMs += sampleIntervalMs
            }
        }
        return detected
    }

    @Test
    fun `balanced sensitivity detects exact simulated walking steps in tilted pocket orientation`() {
        val detector = GaitPeakDetector(StepSensitivity.BALANCED)
        val detected = simulateStrideSignal(
            detector = detector,
            strideCount = 6,
            peakAmplitudeMs2 = 2.6f,
            stridePeriodMs = 520L
        )
        assertEquals(6, detected)
    }

    @Test
    fun `high sensitivity detects gentle indoor steps that low sensitivity filters out`() {
        val highDetector = GaitPeakDetector(StepSensitivity.HIGH)
        val lowDetector = GaitPeakDetector(StepSensitivity.LOW)

        val highDetected = simulateStrideSignal(
            detector = highDetector,
            strideCount = 5,
            peakAmplitudeMs2 = 1.65f,
            stridePeriodMs = 560L
        )
        val lowDetected = simulateStrideSignal(
            detector = lowDetector,
            strideCount = 5,
            peakAmplitudeMs2 = 1.65f,
            stridePeriodMs = 560L
        )

        assertTrue("Expected High sensitivity to detect gentle strides, got $highDetected", highDetected >= 4)
        assertEquals("Expected Low sensitivity to reject gentle indoor motion", 0, lowDetected)
    }

    @Test
    fun `resting desk noise, rapid micro-vibrations, and hard drop spikes are rejected`() {
        val detector = GaitPeakDetector(StepSensitivity.BALANCED)
        var timeMs = 1_000L
        var falseSteps = 0

        // 1. Resting flat on a desk with tiny sensor jitter (< 0.20 m/s^2)
        for (i in 0 until 80) {
            val jitter = if (i % 2 == 0) 0.14f else -0.14f
            val res = detector.onAccelerometerSample(
                x = 0f,
                y = 0f,
                z = GaitPeakDetector.STANDARD_GRAVITY + jitter,
                timestampNs = timeMs * 1_000_000L
            )
            if (res.stepDetected) falseSteps++
            timeMs += 20L
        }
        assertEquals("Desk jitter should produce 0 steps", 0, falseSteps)

        // 2. Rapid sub-120ms vibration (pocket buzz / motor vibration)
        for (i in 0 until 40) {
            val buzz = if (i % 2 == 0) 1.8f else -1.8f
            val res = detector.onAccelerometerSample(
                x = 0f,
                y = 0f,
                z = GaitPeakDetector.STANDARD_GRAVITY + buzz,
                timestampNs = timeMs * 1_000_000L
            )
            if (res.stepDetected) falseSteps++
            timeMs += 20L
        }
        assertEquals("Rapid vibration should produce 0 steps", 0, falseSteps)

        // 3. Hard single drop impact (> 22 m/s^2 peak)
        detector.reset()
        timeMs = 5_000L
        repeat(10) {
            detector.onAccelerometerSample(0f, 0f, GaitPeakDetector.STANDARD_GRAVITY, timeMs * 1_000_000L)
            timeMs += 20L
        }
        // Extreme impact spike
        repeat(4) {
            val res = detector.onAccelerometerSample(0f, 0f, GaitPeakDetector.STANDARD_GRAVITY + 34f, timeMs * 1_000_000L)
            if (res.stepDetected) falseSteps++
            timeMs += 20L
        }
        repeat(15) {
            val res = detector.onAccelerometerSample(0f, 0f, GaitPeakDetector.STANDARD_GRAVITY, timeMs * 1_000_000L)
            if (res.stepDetected) falseSteps++
            timeMs += 20L
        }
        assertEquals("Extreme drop spike should be rejected", 0, falseSteps)
    }

    @Test
    fun `hardware counter delta tracker handles normal walking, restart recovery, day rollover, and device reboot`() {
        val tracker = HardwareCounterDeltaTracker()

        // 1. Fresh day with no prior baseline -> delta 0, baseline recorded
        val first = tracker.onCounterReading(
            todayDateKey = "2026-12-15",
            totalStepsSinceBoot = 1000,
            savedBaselineDateKey = null,
            savedBaselineCount = null
        )
        assertEquals(0, first.stepDelta)
        assertEquals(1000, first.nextBaselineCount)

        // 2. Normal walking ticks in same session -> exact delta
        val walk1 = tracker.onCounterReading(
            todayDateKey = "2026-12-15",
            totalStepsSinceBoot = 1042,
            savedBaselineDateKey = first.nextBaselineDateKey,
            savedBaselineCount = first.nextBaselineCount
        )
        assertEquals(42, walk1.stepDelta)
        assertEquals(1042, walk1.nextBaselineCount)

        // 3. App restarted later same day after walking 150 steps while closed -> recovers 150
        tracker.resetSession()
        val recovered = tracker.onCounterReading(
            todayDateKey = "2026-12-15",
            totalStepsSinceBoot = 1192,
            savedBaselineDateKey = walk1.nextBaselineDateKey,
            savedBaselineCount = walk1.nextBaselineCount
        )
        assertEquals(150, recovered.stepDelta)
        assertEquals(1192, recovered.nextBaselineCount)

        // 4. Device rebooted mid-session (hardware counter resets to 25) -> safe 0 delta, re-baselines to 25
        val afterReboot = tracker.onCounterReading(
            todayDateKey = "2026-12-15",
            totalStepsSinceBoot = 25,
            savedBaselineDateKey = recovered.nextBaselineDateKey,
            savedBaselineCount = recovered.nextBaselineCount
        )
        assertEquals(0, afterReboot.stepDelta)
        assertEquals(25, afterReboot.nextBaselineCount)

        // 5. Next morning day rollover after app restart -> does not carry yesterday's steps into today
        tracker.resetSession()
        val nextDay = tracker.onCounterReading(
            todayDateKey = "2026-12-16",
            totalStepsSinceBoot = 500,
            savedBaselineDateKey = "2026-12-15",
            savedBaselineCount = 25
        )
        assertEquals(0, nextDay.stepDelta)
        assertEquals("2026-12-16", nextDay.nextBaselineDateKey)
        assertEquals(500, nextDay.nextBaselineCount)
    }
}
