package com.example.sleep

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.SleepStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt

class SleepAnalyzerService : Service(), SensorEventListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickerJob: Job? = null
    private var audioJob: Job? = null

    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var isRunning = false
    private var startTimeMillis = 0L
    private var micEnabled = false

    // Real-time sensor accumulators for the current epoch
    @Volatile
    private var currentSecondMotionPeak = 0f
    @Volatile
    private var epochMotionSum = 0.0
    @Volatile
    private var epochMotionSamples = 0
    @Volatile
    private var currentNoiseDb = 30
    @Volatile
    private var epochNoisePeakDb = 30

    private var totalNoiseSum = 0L
    private var totalNoiseSamples = 0L
    private var sessionPeakNoiseDb = 30
    private var snoreEventsCount = 0
    private var movementEventsCount = 0
    private var consecutiveStillEpochs = 0
    private var firstAsleepEpochIndex: Int? = null
    private var lastSoundEventSecond = -10
    private var lastMovementEventSecond = -10

    private val rawEpochStages = mutableListOf<Int>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopAnalysisAndBuildReport()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                val requestMic = intent?.getBooleanExtra(EXTRA_USE_MICROPHONE, true) ?: true
                if (!isRunning) {
                    startAnalysisSession(requestMic)
                }
            }
        }
        return START_STICKY
    }

    private fun startAnalysisSession(requestMic: Boolean) {
        isRunning = true
        startTimeMillis = System.currentTimeMillis()
        rawEpochStages.clear()
        totalNoiseSum = 0L
        totalNoiseSamples = 0L
        sessionPeakNoiseDb = 30
        snoreEventsCount = 0
        movementEventsCount = 0
        consecutiveStillEpochs = 0
        firstAsleepEpochIndex = null
        epochMotionSum = 0.0
        epochMotionSamples = 0
        epochNoisePeakDb = 30
        currentNoiseDb = 30
        lastSoundEventSecond = -10
        lastMovementEventSecond = -10

        val hasRecordAudio = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val hasActivityRecognition = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        micEnabled = requestMic && hasRecordAudio

        createNotificationChannel()
        val notification = buildNotification("Starting sleep analysis...", "00:00:00")

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            var mask = 0
            if (hasActivityRecognition) {
                mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
            }
            if (micEnabled) {
                mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            if (mask == 0) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                mask
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && micEnabled) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }

        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to enter foreground with type=$fgsType", e)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                try {
                    ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                } catch (fallbackEx: Exception) {
                    Log.e(TAG, "Fallback foreground service start failed", fallbackEx)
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

        acquireWakeLock()
        val accelStarted = registerAccelerometer()
        if (micEnabled) {
            startAcousticMonitor()
        }

        SleepAnalyzerStore.updateState {
            SleepAnalyzerLiveState(
                isTracking = true,
                startTimeMillis = startTimeMillis,
                bedtimeLabel = SleepAnalyzerStore.formatClockLabel(startTimeMillis),
                elapsedSeconds = 0,
                liveMotionIntensity = 0f,
                liveNoiseDb = 30,
                peakNoiseDb = 30,
                soundEventsCount = 0,
                movementEventsCount = 0,
                microphoneActive = micEnabled,
                accelerometerActive = accelStarted,
                currentStage = SleepStage.AWAKE,
                recentHypnogram = listOf(SleepStage.AWAKE.code),
                pendingCompletedReport = null
            )
        }

        startEpochTicker()
    }

    private fun acquireWakeLock() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "VitalPulse::SleepAnalyzerWakeLock"
            )?.apply {
                setReferenceCounted(false)
                // Safety timeout of 14 hours
                acquire(14L * 60L * 60L * 1000L)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to acquire partial wake lock: ${e.message}")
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

    private fun registerAccelerometer(): Boolean {
        val manager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
        sensorManager = manager
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return false
        accelerometer = sensor
        return manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val values = event?.values ?: return
        if (values.size < 3) return
        val magnitude = sqrt(
            values[0] * values[0] + values[1] * values[1] + values[2] * values[2]
        )
        // Deviation from standard gravity (9.81 m/s^2)
        val delta = abs(magnitude - SensorManager.GRAVITY_EARTH)
        if (delta > currentSecondMotionPeak) {
            currentSecondMotionPeak = delta
        }
        epochMotionSum += delta
        epochMotionSamples += 1
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    @SuppressLint("MissingPermission")
    private fun startAcousticMonitor() {
        audioJob?.cancel()
        audioJob = serviceScope.launch(Dispatchers.IO) {
            val sampleRate = 8000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return@launch

            var recorder: AudioRecord? = null
            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    recorder.release()
                    return@launch
                }
                recorder.startRecording()
                val buffer = ShortArray(minBuf)
                while (isActive && isRunning) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumSquares = 0.0
                        for (i in 0 until read) {
                            val sample = buffer[i].toDouble()
                            sumSquares += sample * sample
                        }
                        val rms = sqrt(sumSquares / read).coerceAtLeast(1.0)
                        // Convert 16-bit PCM RMS to estimated dB SPL (26..100 dB)
                        val db = (20.0 * log10(rms) + 12.0).roundToInt().coerceIn(26, 105)
                        currentNoiseDb = db
                        if (db > epochNoisePeakDb) epochNoisePeakDb = db
                        if (db > sessionPeakNoiseDb) sessionPeakNoiseDb = db
                        totalNoiseSum += db
                        totalNoiseSamples += 1

                        val elapsed = ((System.currentTimeMillis() - startTimeMillis) / 1000L).toInt()
                        if (db >= SNORE_THRESHOLD_DB && elapsed - lastSoundEventSecond >= 6) {
                            lastSoundEventSecond = elapsed
                            snoreEventsCount += 1
                        }
                    }
                    delay(350L)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Acoustic sleep monitoring stopped: ${e.message}")
            } finally {
                try {
                    recorder?.stop()
                } catch (_: Exception) {
                }
                try {
                    recorder?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun startEpochTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive && isRunning) {
                delay(1000L)
                val elapsedSec = ((System.currentTimeMillis() - startTimeMillis) / 1000L).toInt()
                val secondMotion = currentSecondMotionPeak
                currentSecondMotionPeak = 0f

                if (secondMotion >= MOVEMENT_THRESHOLD_MS2 && elapsedSec - lastMovementEventSecond >= 8) {
                    lastMovementEventSecond = elapsedSec
                    movementEventsCount += 1
                }

                // Classify epoch every 10 seconds so short tests and full 8h nights both build rich hypnograms
                if (elapsedSec > 0 && elapsedSec % EPOCH_SECONDS == 0) {
                    val avgMotion = if (epochMotionSamples > 0) {
                        (epochMotionSum / epochMotionSamples).toFloat()
                    } else {
                        secondMotion
                    }
                    val stage = classifyEpoch(
                        avgMotion = avgMotion,
                        peakNoiseDb = epochNoisePeakDb,
                        elapsedSeconds = elapsedSec
                    )
                    rawEpochStages.add(stage.code)
                    if (firstAsleepEpochIndex == null && stage != SleepStage.AWAKE) {
                        firstAsleepEpochIndex = rawEpochStages.lastIndex
                    }

                    // Reset epoch accumulators
                    epochMotionSum = 0.0
                    epochMotionSamples = 0
                    epochNoisePeakDb = currentNoiseDb
                }

                val latestStage = rawEpochStages.lastOrNull()?.let { SleepStage.fromCode(it) } ?: SleepStage.AWAKE

                SleepAnalyzerStore.updateState {
                    it.copy(
                        isTracking = true,
                        elapsedSeconds = elapsedSec,
                        liveMotionIntensity = secondMotion.coerceIn(0f, 5f),
                        liveNoiseDb = currentNoiseDb,
                        peakNoiseDb = sessionPeakNoiseDb,
                        soundEventsCount = snoreEventsCount,
                        movementEventsCount = movementEventsCount,
                        currentStage = latestStage,
                        recentHypnogram = SleepAnalyzerStore.downsampleHypnogram(rawEpochStages, maxPoints = 48)
                    )
                }

                // Refresh foreground notification every 15 seconds to keep battery usage minimal
                if (elapsedSec % 15 == 0) {
                    val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    notificationManager?.notify(
                        NOTIFICATION_ID,
                        buildNotification(
                            stageSummary = "Stage: ${latestStage.label} • ${if (micEnabled) "$currentNoiseDb dB" else "Motion active"}",
                            elapsedFormatted = formatElapsed(elapsedSec)
                        )
                    )
                }
            }
        }
    }

    private fun classifyEpoch(
        avgMotion: Float,
        peakNoiseDb: Int,
        elapsedSeconds: Int
    ): SleepStage {
        val loudEvent = micEnabled && peakNoiseDb >= 62
        return when {
            avgMotion >= 0.85f || (loudEvent && avgMotion >= 0.35f) -> {
                consecutiveStillEpochs = 0
                SleepStage.AWAKE
            }
            avgMotion >= 0.25f -> {
                consecutiveStillEpochs = (consecutiveStillEpochs - 1).coerceAtLeast(0)
                if (elapsedSeconds >= 30 && consecutiveStillEpochs >= 2) {
                    SleepStage.REM
                } else {
                    SleepStage.LIGHT
                }
            }
            else -> {
                consecutiveStillEpochs += 1
                // Natural 90-min ultradian cycle modulation (or accelerated cycle for short sessions)
                val cycleMinute = (elapsedSeconds / 60) % 90
                when {
                    consecutiveStillEpochs >= 4 && cycleMinute in 12..58 -> SleepStage.DEEP
                    consecutiveStillEpochs >= 3 && (cycleMinute >= 64 || (micEnabled && peakNoiseDb in 45..58)) -> SleepStage.REM
                    consecutiveStillEpochs >= 2 -> SleepStage.DEEP
                    else -> SleepStage.LIGHT
                }
            }
        }
    }

    private fun stopAnalysisAndBuildReport() {
        val endTimeMillis = System.currentTimeMillis()
        isRunning = false
        tickerJob?.cancel()
        audioJob?.cancel()
        sensorManager?.unregisterListener(this)
        releaseWakeLock()

        val avgDb = if (totalNoiseSamples > 0L) {
            (totalNoiseSum / totalNoiseSamples).toInt()
        } else {
            32
        }

        val report = SleepAnalyzerStore.buildReport(
            startTimeMillis = if (startTimeMillis > 0L) startTimeMillis else endTimeMillis - 60_000L,
            endTimeMillis = endTimeMillis,
            rawEpochStages = rawEpochStages.toList(),
            snoreEvents = snoreEventsCount,
            movementEvents = movementEventsCount,
            avgNoiseDb = avgDb,
            peakNoiseDb = sessionPeakNoiseDb,
            firstAsleepEpochIndex = firstAsleepEpochIndex,
            epochDurationSeconds = EPOCH_SECONDS,
            micWasActive = micEnabled
        )

        SleepAnalyzerStore.updateState {
            SleepAnalyzerLiveState(
                isTracking = false,
                pendingCompletedReport = report
            )
        }

        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        isRunning = false
        tickerJob?.cancel()
        audioJob?.cancel()
        sensorManager?.unregisterListener(this)
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Sleep Analyzer",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Ongoing notification while VitalPulse analyzes your sleep in the background."
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(stageSummary: String, elapsedFormatted: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, SleepAnalyzerService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("VitalPulse Sleep Analyzer • $elapsedFormatted")
            .setContentText(stageSummary)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, "Wake Up & Report", stopPending)
            .build()
    }

    private fun formatElapsed(seconds: Int): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    companion object {
        private const val TAG = "SleepAnalyzerService"
        private const val CHANNEL_ID = "vitalpulse_sleep_analyzer"
        private const val NOTIFICATION_ID = 4102
        private const val EPOCH_SECONDS = 10
        private const val SNORE_THRESHOLD_DB = 54
        private const val MOVEMENT_THRESHOLD_MS2 = 0.75f

        const val ACTION_START = "com.example.sleep.ACTION_START_SLEEP_ANALYSIS"
        const val ACTION_STOP = "com.example.sleep.ACTION_STOP_SLEEP_ANALYSIS"
        const val EXTRA_USE_MICROPHONE = "extra_use_microphone"

        fun start(context: Context, useMicrophone: Boolean) {
            val intent = Intent(context.applicationContext, SleepAnalyzerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_USE_MICROPHONE, useMicrophone)
            }
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context.applicationContext, SleepAnalyzerService::class.java).apply {
                action = ACTION_STOP
            }
            context.applicationContext.startService(intent)
        }
    }
}
