package com.example

import android.content.ComponentName
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.test.core.app.ApplicationProvider
import com.example.data.PreferencesRepository
import com.example.sensor.StepCounterService
import com.example.sensor.StepSensitivity
import com.example.sensor.StepSensorMode
import com.example.sensor.StepTrackerStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StepServiceAndPreferencesRobolectricTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        StepTrackerStore.resetSessionCounter()
        StepTrackerStore.clearPendingBackgroundSteps()
        StepTrackerStore.setBackgroundServiceStopped()
    }

    @Test
    fun `step counter service is registered in manifest with health and specialUse foreground service types`() {
        val component = ComponentName(context, StepCounterService::class.java)
        val serviceInfo = context.packageManager.getServiceInfo(component, 0)
        assertNotNull(serviceInfo)
        assertFalse("StepCounterService must not be exported", serviceInfo.exported)
        val fgsType = serviceInfo.foregroundServiceType
        assertTrue(
            "Expected FOREGROUND_SERVICE_TYPE_HEALTH flag",
            (fgsType and ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH) != 0
        )
        assertTrue(
            "Expected FOREGROUND_SERVICE_TYPE_SPECIAL_USE flag",
            (fgsType and ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) != 0
        )
    }

    @Test
    fun `step tracker store records steps, calculates cadence, caps waveform buffer, and resets cleanly`() {
        StepTrackerStore.updateMode(StepSensorMode.ACCELEROMETER_PEDOMETER, isBackgroundService = true)
        assertTrue(StepTrackerStore.state.value.isSensorActive)
        assertTrue(StepTrackerStore.state.value.isBackgroundServiceRunning)

        // Push 50 waveform samples and confirm cap at 36
        repeat(50) { idx ->
            StepTrackerStore.recordMotionSample(idx * 0.08f)
        }
        assertEquals(36, StepTrackerStore.state.value.recentMotionSamples.size)

        // Record 4 steps spaced 500ms apart (120 steps/min)
        val baseTime = 100_000L
        StepTrackerStore.recordDetectedSteps(1, baseTime)
        StepTrackerStore.recordDetectedSteps(1, baseTime + 500L)
        StepTrackerStore.recordDetectedSteps(1, baseTime + 1_000L)
        StepTrackerStore.recordDetectedSteps(1, baseTime + 1_500L)
        StepTrackerStore.addPendingBackgroundSteps(4)

        val live = StepTrackerStore.state.value
        assertEquals(4, live.sessionDetectedSteps)
        assertEquals(4, live.pendingBackgroundSteps)
        assertTrue("Expected positive walking cadence, got ${live.cadenceStepsPerMin}", live.cadenceStepsPerMin >= 100)

        // Reset session and pending counters
        StepTrackerStore.resetSessionCounter()
        StepTrackerStore.clearPendingBackgroundSteps()
        val afterReset = StepTrackerStore.state.value
        assertEquals(0, afterReset.sessionDetectedSteps)
        assertEquals(0, afterReset.cadenceStepsPerMin)
        assertEquals(0, afterReset.pendingBackgroundSteps)
    }

    @Test
    fun `step sensitivity and background tracking preferences persist cleanly`() = runTest {
        val prefs = PreferencesRepository(context)

        prefs.setStepSensitivity(StepSensitivity.HIGH)
        assertEquals(StepSensitivity.HIGH, prefs.getStepSensitivity())
        assertEquals(StepSensitivity.HIGH, prefs.stepSensitivityFlow.first())

        prefs.setBackgroundStepTrackingEnabled(true)
        assertTrue(prefs.backgroundStepTrackingFlow.first())

        prefs.setBackgroundStepTrackingEnabled(false)
        assertFalse(prefs.backgroundStepTrackingFlow.first())
    }
}
