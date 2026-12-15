package com.example.sensor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.DateKeyUtil
import com.example.data.HealthFirestoreRepository
import com.example.data.PreferencesRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class StepCounterService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var sensorJob: Job? = null
    private var flushJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private lateinit var stepSensorManager: StepSensorManager
    private lateinit var preferencesRepository: PreferencesRepository
    private val hardwareDeltaTracker = HardwareCounterDeltaTracker()
    private val numberFormat = NumberFormat.getIntegerInstance(Locale.US)

    private var isRunning = false
    private var pendingDateKey = DateKeyUtil.todayKey()
    private var isFlushing = false
    private var lastNotificationUpdateMs = 0L

    override fun onCreate() {
        super.onCreate()
        stepSensorManager = StepSensorManager(applicationContext)
        preferencesRepository = PreferencesRepository(applicationContext)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTrackingService()
                return START_NOT_STICKY
            }
            ACTION_SYNC_NOTIFICATION -> {
                if (isRunning) {
                    updateOngoingNotification(force = true)
                }
                return START_STICKY
            }
            ACTION_START, null -> {
                if (!isRunning) {
                    startTrackingService()
                } else {
                    // Restart sensor stream if permission changed while running
                    restartSensorCollection()
                }
            }
        }
        return START_STICKY
    }

    private fun startTrackingService() {
        isRunning = true
        pendingDateKey = DateKeyUtil.todayKey()
        hardwareDeltaTracker.resetSession()

        createNotificationChannel()
        val initialNotification = buildNotification()

        val hasActivityPerm = stepSensorManager.hasActivityRecognitionPermission()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (hasActivityPerm) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
        } else {
            0
        }

        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, initialNotification, fgsType)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start foreground step service with type=$fgsType", e)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                try {
                    ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        initialNotification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                } catch (fallbackEx: Exception) {
                    Log.e(TAG, "Fallback foreground step service failed", fallbackEx)
                    isRunning = false
                    stopSelf()
                    return
                }
            } else {
                isRunning = false
                stopSelf()
                return
            }
        }

        restartSensorCollection()
    }

    private fun restartSensorCollection() {
        sensorJob?.cancel()
        sensorJob = serviceScope.launch {
            val savedSensitivity = preferencesRepository.getStepSensitivity()
            StepTrackerStore.setSensitivity(savedSensitivity)

            stepSensorManager.observeSteps(
                isBackgroundService = true,
                onModeChanged = { mode ->
                    if (mode == StepSensorMode.ACCELEROMETER_PEDOMETER) {
                        acquireWakeLock()
                    } else {
                        releaseWakeLock()
                    }
                    updateOngoingNotification(force = true)
                }
            ).collect { reading ->
                val today = DateKeyUtil.todayKey()
                if (pendingDateKey != today) {
                    flushPendingStepsNow()
                    pendingDateKey = today
                }

                val delta = when (reading) {
                    is StepSensorReading.StepDetected -> reading.increment.coerceAtLeast(1)
                    is StepSensorReading.CumulativeCounter -> {
                        val baseline = preferencesRepository.getStepBaseline()
                        val result = hardwareDeltaTracker.onCounterReading(
                            todayDateKey = today,
                            totalStepsSinceBoot = reading.totalStepsSinceBoot,
                            savedBaselineDateKey = baseline?.dateKey,
                            savedBaselineCount = baseline?.baselineCount
                        )
                        preferencesRepository.saveStepBaseline(
                            result.nextBaselineDateKey,
                            result.nextBaselineCount
                        )
                        result.stepDelta
                    }
                }

                if (delta > 0) {
                    StepTrackerStore.addPendingBackgroundSteps(delta)
                    StepTrackerStore.recordDetectedSteps(delta)
                    scheduleCloudFlush()
                    updateOngoingNotification(force = false)
                }
            }
        }
    }

    private fun scheduleCloudFlush() {
        if (StepTrackerStore.state.value.pendingBackgroundSteps >= 5) {
            flushJob?.cancel()
            serviceScope.launch { flushPendingStepsNow() }
            return
        }
        if (flushJob?.isActive == true) return
        flushJob = serviceScope.launch {
            delay(3000L)
            flushPendingStepsNow()
        }
    }

    private suspend fun flushPendingStepsNow() {
        if (isFlushing) return
        val batch = StepTrackerStore.state.value.pendingBackgroundSteps
        if (batch <= 0) return
        val uid = Firebase.auth.currentUser?.uid ?: return
        val dateKey = pendingDateKey
        isFlushing = true
        try {
            val repo = HealthFirestoreRepository(applicationContext)
            val result = repo.upsertDailySummary(
                userId = uid,
                dateKey = dateKey,
                sensorStepsDelta = batch
            )
            if (result.isSuccess) {
                StepTrackerStore.consumePendingBackgroundSteps(batch)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Background step cloud flush deferred: ${e.message}")
        } finally {
            isFlushing = false
            if (StepTrackerStore.state.value.pendingBackgroundSteps > 0 && isRunning) {
                scheduleCloudFlush()
            }
        }
    }

    private fun stopTrackingService() {
        isRunning = false
        sensorJob?.cancel()
        flushJob?.cancel()
        releaseWakeLock()

        serviceScope.launch {
            flushPendingStepsNow()
            preferencesRepository.setBackgroundStepTrackingEnabled(false)
            StepTrackerStore.setBackgroundServiceStopped()
            ServiceCompat.stopForeground(this@StepCounterService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun acquireWakeLock() {
        try {
            if (wakeLock?.isHeld == true) return
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "VitalPulse::PocketStepWakeLock"
            )?.apply {
                setReferenceCounted(false)
                acquire(12L * 60L * 60L * 1000L)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not acquire pocket step wake lock: ${e.message}")
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        } finally {
            wakeLock = null
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Background Step Counter",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Counts your steps while your phone is locked or in your pocket."
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    private fun updateOngoingNotification(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - lastNotificationUpdateMs < 4000L) return
        lastNotificationUpdateMs = now
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val live = StepTrackerStore.state.value
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            10,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, StepCounterService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            11,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stepsText = numberFormat.format(live.todayDisplaySteps)
        val goalText = numberFormat.format(live.todayStepGoal)
        val progressPct = ((live.todayDisplaySteps.toFloat() / live.todayStepGoal.coerceAtLeast(1)) * 100f)
            .toInt()
            .coerceIn(0, 100)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$stepsText / $goalText steps ($progressPct%)")
            .setContentText("Pocket tracking active • ${live.activeMode.label}")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setProgress(live.todayStepGoal, live.todayDisplaySteps.coerceAtMost(live.todayStepGoal), false)
            .setContentIntent(openPending)
            .addAction(0, "Stop", stopPending)
            .build()
    }

    override fun onDestroy() {
        isRunning = false
        sensorJob?.cancel()
        flushJob?.cancel()
        releaseWakeLock()
        StepTrackerStore.setBackgroundServiceStopped()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "StepCounterService"
        private const val CHANNEL_ID = "vitalpulse_pocket_steps"
        private const val NOTIFICATION_ID = 4108

        const val ACTION_START = "com.example.sensor.ACTION_START_STEP_COUNTER"
        const val ACTION_STOP = "com.example.sensor.ACTION_STOP_STEP_COUNTER"
        const val ACTION_SYNC_NOTIFICATION = "com.example.sensor.ACTION_SYNC_STEP_NOTIFICATION"

        fun start(context: Context) {
            val intent = Intent(context.applicationContext, StepCounterService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context.applicationContext, StepCounterService::class.java).apply {
                action = ACTION_STOP
            }
            context.applicationContext.startService(intent)
        }

        fun syncNotification(context: Context) {
            if (!StepTrackerStore.state.value.isBackgroundServiceRunning) return
            val intent = Intent(context.applicationContext, StepCounterService::class.java).apply {
                action = ACTION_SYNC_NOTIFICATION
            }
            context.applicationContext.startService(intent)
        }
    }
}
