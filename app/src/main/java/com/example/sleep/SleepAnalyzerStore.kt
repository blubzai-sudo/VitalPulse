package com.example.sleep

import com.example.data.RestfulnessTag
import com.example.data.SleepLog
import com.example.data.SleepStage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class SleepAnalyzerLiveState(
    val isTracking: Boolean = false,
    val startTimeMillis: Long = 0L,
    val bedtimeLabel: String = "",
    val elapsedSeconds: Int = 0,
    val liveMotionIntensity: Float = 0f,
    val liveNoiseDb: Int = 32,
    val peakNoiseDb: Int = 32,
    val soundEventsCount: Int = 0,
    val movementEventsCount: Int = 0,
    val microphoneActive: Boolean = false,
    val accelerometerActive: Boolean = false,
    val currentStage: SleepStage = SleepStage.AWAKE,
    val recentHypnogram: List<Int> = emptyList(),
    val pendingCompletedReport: SleepAnalysisReport? = null
)

data class SleepAnalysisReport(
    val dateKey: String,
    val bedtimeLabel: String,
    val wakeTimeLabel: String,
    val durationMinutes: Int,
    val qualityScore: Int,
    val restfulnessTag: RestfulnessTag,
    val sleepScore: Int,
    val efficiencyPercent: Int,
    val fallAsleepMinutes: Int,
    val awakeMinutes: Int,
    val remMinutes: Int,
    val lightMinutes: Int,
    val deepMinutes: Int,
    val snoreEvents: Int,
    val avgNoiseDb: Int,
    val peakNoiseDb: Int,
    val movementEvents: Int,
    val hypnogram: List<Int>,
    val notes: String
) {
    fun toPreviewSleepLog(userId: String): SleepLog = SleepLog(
        id = "preview_${System.currentTimeMillis()}",
        userId = userId,
        dateKey = dateKey,
        bedtimeLabel = bedtimeLabel,
        wakeTimeLabel = wakeTimeLabel,
        durationMinutes = durationMinutes,
        qualityScore = qualityScore,
        restfulnessTag = restfulnessTag.name,
        notes = notes,
        analyzerSession = true,
        sleepScore = sleepScore,
        efficiencyPercent = efficiencyPercent,
        fallAsleepMinutes = fallAsleepMinutes,
        awakeMinutes = awakeMinutes,
        remMinutes = remMinutes,
        lightMinutes = lightMinutes,
        deepMinutes = deepMinutes,
        snoreEvents = snoreEvents,
        avgNoiseDb = avgNoiseDb,
        peakNoiseDb = peakNoiseDb,
        movementEvents = movementEvents,
        hypnogram = hypnogram
    )
}

object SleepAnalyzerStore {
    private val _state = MutableStateFlow(SleepAnalyzerLiveState())
    val state: StateFlow<SleepAnalyzerLiveState> = _state.asStateFlow()

    fun updateState(transform: (SleepAnalyzerLiveState) -> SleepAnalyzerLiveState) {
        _state.update(transform)
    }

    fun consumePendingReport(): SleepAnalysisReport? {
        val report = _state.value.pendingCompletedReport
        if (report != null) {
            _state.update { it.copy(pendingCompletedReport = null) }
        }
        return report
    }

    fun formatClockLabel(timeMillis: Long): String =
        SimpleDateFormat("HH:mm", Locale.US).format(Date(timeMillis))

    fun formatDateKey(timeMillis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timeMillis))

    fun downsampleHypnogram(rawStages: List<Int>, maxPoints: Int = 72): List<Int> {
        if (rawStages.isEmpty()) return listOf(SleepStage.AWAKE.code, SleepStage.LIGHT.code, SleepStage.AWAKE.code)
        if (rawStages.size <= maxPoints) return rawStages
        val step = rawStages.size.toDouble() / maxPoints.toDouble()
        return List(maxPoints) { idx ->
            val sourceIdx = (idx * step).toInt().coerceIn(0, rawStages.lastIndex)
            rawStages[sourceIdx]
        }
    }

    fun buildReport(
        startTimeMillis: Long,
        endTimeMillis: Long,
        rawEpochStages: List<Int>,
        snoreEvents: Int,
        movementEvents: Int,
        avgNoiseDb: Int,
        peakNoiseDb: Int,
        firstAsleepEpochIndex: Int?,
        epochDurationSeconds: Int,
        micWasActive: Boolean
    ): SleepAnalysisReport {
        val totalSeconds = ((endTimeMillis - startTimeMillis) / 1000L).toInt().coerceAtLeast(1)
        val totalMinutes = (totalSeconds / 60.0).roundToInt().coerceIn(1, 1440)

        val stages = if (rawEpochStages.isEmpty()) {
            listOf(SleepStage.AWAKE.code, SleepStage.LIGHT.code, SleepStage.DEEP.code, SleepStage.LIGHT.code)
        } else {
            rawEpochStages
        }

        val totalEpochs = stages.size.coerceAtLeast(1)
        val awakeCount = stages.count { it == SleepStage.AWAKE.code }
        val remCount = stages.count { it == SleepStage.REM.code }
        val lightCount = stages.count { it == SleepStage.LIGHT.code }
        val deepCount = stages.count { it == SleepStage.DEEP.code }

        var awakeMin = ((awakeCount.toDouble() / totalEpochs) * totalMinutes).roundToInt()
        var remMin = ((remCount.toDouble() / totalEpochs) * totalMinutes).roundToInt()
        var deepMin = ((deepCount.toDouble() / totalEpochs) * totalMinutes).roundToInt()
        var lightMin = (totalMinutes - awakeMin - remMin - deepMin).coerceAtLeast(0)

        // Ensure stage sum matches totalMinutes cleanly
        val sum = awakeMin + remMin + lightMin + deepMin
        if (sum != totalMinutes && totalMinutes > 0) {
            lightMin = (lightMin + (totalMinutes - sum)).coerceAtLeast(0)
        }

        val asleepMinutes = (totalMinutes - awakeMin).coerceAtLeast(0)
        val efficiencyPercent = ((asleepMinutes.toDouble() / totalMinutes.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)

        val fallAsleepMinutes = if (firstAsleepEpochIndex != null) {
            ((firstAsleepEpochIndex * epochDurationSeconds) / 60.0)
                .roundToInt()
                .coerceIn(0, (totalMinutes - 1).coerceAtLeast(0).coerceAtMost(300))
        } else {
            (awakeMin / 2).coerceIn(0, 300)
        }

        // Weighted Alarmy-style sleep score (0..100)
        val durationComponent = (totalMinutes.toDouble() / 480.0).coerceIn(0.25, 1.0) * 35.0
        val efficiencyComponent = (efficiencyPercent / 100.0) * 35.0
        val restorativeRatio = ((deepMin + remMin).toDouble() / totalMinutes.coerceAtLeast(1)).coerceIn(0.0, 0.55) / 0.45
        val restorativeComponent = restorativeRatio.coerceIn(0.0, 1.0) * 20.0
        val disturbancePenalty = ((snoreEvents * 0.6) + (movementEvents * 0.25)).coerceAtMost(10.0)
        val quietnessComponent = (10.0 - disturbancePenalty).coerceIn(0.0, 10.0)
        val sleepScore = (durationComponent + efficiencyComponent + restorativeComponent + quietnessComponent)
            .roundToInt()
            .coerceIn(25, 100)

        val qualityScore = when {
            sleepScore >= 85 -> 5
            sleepScore >= 72 -> 4
            sleepScore >= 56 -> 3
            sleepScore >= 40 -> 2
            else -> 1
        }

        val restfulnessTag = when {
            sleepScore >= 82 && deepMin >= (totalMinutes * 0.16) -> RestfulnessTag.DEEP
            sleepScore >= 68 -> RestfulnessTag.RESTED
            sleepScore >= 48 -> RestfulnessTag.FAIR
            else -> RestfulnessTag.INTERRUPTED
        }

        val sensorSummary = if (micWasActive) {
            "Analyzed with motion + acoustic sensors (${avgNoiseDb} dB avg, $snoreEvents sound events)."
        } else {
            "Analyzed with background motion actigraphy ($movementEvents movements detected)."
        }

        return SleepAnalysisReport(
            dateKey = formatDateKey(endTimeMillis),
            bedtimeLabel = formatClockLabel(startTimeMillis),
            wakeTimeLabel = formatClockLabel(endTimeMillis),
            durationMinutes = totalMinutes,
            qualityScore = qualityScore,
            restfulnessTag = restfulnessTag,
            sleepScore = sleepScore,
            efficiencyPercent = efficiencyPercent,
            fallAsleepMinutes = fallAsleepMinutes,
            awakeMinutes = awakeMin.coerceIn(0, 1440),
            remMinutes = remMin.coerceIn(0, 1440),
            lightMinutes = lightMin.coerceIn(0, 1440),
            deepMinutes = deepMin.coerceIn(0, 1440),
            snoreEvents = snoreEvents.coerceIn(0, 5000),
            avgNoiseDb = avgNoiseDb.coerceIn(0, 130),
            peakNoiseDb = peakNoiseDb.coerceIn(0, 130),
            movementEvents = movementEvents.coerceIn(0, 5000),
            hypnogram = downsampleHypnogram(stages, maxPoints = 72),
            notes = sensorSummary.take(300)
        )
    }
}
