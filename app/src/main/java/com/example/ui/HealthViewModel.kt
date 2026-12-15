package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DailySummary
import com.example.data.DateKeyUtil
import com.example.data.DayChipItem
import com.example.data.HealthFirestoreRepository
import com.example.data.MealEntry
import com.example.data.MealType
import com.example.data.PreferencesRepository
import com.example.data.QuickMealPreset
import com.example.data.RestfulnessTag
import com.example.data.SleepLog
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WorkoutEntry
import com.example.data.WorkoutType
import com.example.sensor.HardwareCounterDeltaTracker
import com.example.sensor.StepSensitivity
import com.example.sensor.StepSensorManager
import com.example.sensor.StepSensorMode
import com.example.sensor.StepSensorReading
import com.example.sensor.StepTrackerLiveState
import com.example.sensor.StepTrackerStore
import com.example.sleep.SleepAnalyzerLiveState
import com.example.sleep.SleepAnalyzerStore
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class HealthSnapshot(
    val profile: UserProfile,
    val summariesByDate: Map<String, DailySummary>,
    val workouts: List<WorkoutEntry>,
    val meals: List<MealEntry>,
    val sleepLogs: List<SleepLog>
) {
    fun summaryFor(dateKey: String): DailySummary =
        summariesByDate[dateKey] ?: DailySummary(userId = profile.userId, dateKey = dateKey)

    fun workoutsFor(dateKey: String): List<WorkoutEntry> =
        workouts.filter { it.dateKey == dateKey }
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }

    fun mealsFor(dateKey: String): List<MealEntry> =
        meals.filter { it.dateKey == dateKey }
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }

    fun sleepFor(dateKey: String): SleepLog? =
        sleepLogs.filter { it.dateKey == dateKey }
            .maxByOrNull { it.createdAt ?: Timestamp(0, 0) }

    fun totalStepsFor(dateKey: String): Int = summaryFor(dateKey).totalSteps

    fun distanceKmFor(dateKey: String): Double =
        DateKeyUtil.estimateDistanceKm(totalStepsFor(dateKey), profile.strideLengthCm)

    fun activeCaloriesFor(dateKey: String): Int {
        val walkKcal = DateKeyUtil.estimateWalkingCalories(totalStepsFor(dateKey), profile.weightKg)
        val workoutKcal = workoutsFor(dateKey).sumOf { it.caloriesBurned }
        return walkKcal + workoutKcal
    }

    fun caloriesConsumedFor(dateKey: String): Int =
        mealsFor(dateKey).sumOf { it.calories }

    fun proteinFor(dateKey: String): Int = mealsFor(dateKey).sumOf { it.proteinG }
    fun carbsFor(dateKey: String): Int = mealsFor(dateKey).sumOf { it.carbsG }
    fun fatFor(dateKey: String): Int = mealsFor(dateKey).sumOf { it.fatG }

    fun vitalityScoreFor(dateKey: String): Int {
        val stepRatio = (totalStepsFor(dateKey).toFloat() / profile.stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
        val calRatio = (activeCaloriesFor(dateKey).toFloat() / profile.activeCalorieGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
        val waterRatio = (summaryFor(dateKey).waterMl.toFloat() / profile.waterGoalMl.coerceAtLeast(1)).coerceIn(0f, 1f)
        val sleepRatio = ((sleepFor(dateKey)?.durationMinutes ?: 0).toFloat() / profile.sleepGoalMinutes.coerceAtLeast(1)).coerceIn(0f, 1f)
        val weighted = (stepRatio * 0.35f) + (calRatio * 0.25f) + (waterRatio * 0.20f) + (sleepRatio * 0.20f)
        return (weighted * 100f).roundToInt().coerceIn(0, 100)
    }
}

data class LiveWorkoutTimerState(
    val selectedType: WorkoutType = WorkoutType.RUNNING,
    val elapsedSeconds: Int = 0,
    val isRunning: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class HealthViewModel(
    private val repository: HealthFirestoreRepository,
    private val preferencesRepository: PreferencesRepository,
    private val stepSensorManager: StepSensorManager,
    private val currentUserId: String
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    private val _selectedDateKey = MutableStateFlow(DateKeyUtil.todayKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    val last7Days: List<DayChipItem> = DateKeyUtil.lastNDays(7)

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _pendingUnsyncedSteps = MutableStateFlow(0)
    private var pendingStepsDateKey: String = DateKeyUtil.todayKey()

    val stepTrackerState: StateFlow<StepTrackerLiveState> = StepTrackerStore.state

    val backgroundStepTrackingEnabled: StateFlow<Boolean> = preferencesRepository.backgroundStepTrackingFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = false
        )

    private val _isStepSensorActive = MutableStateFlow(false)
    val isStepSensorActive: StateFlow<Boolean> = _isStepSensorActive.asStateFlow()

    private val _stepSensorMode = MutableStateFlow(stepSensorManager.resolvePreferredMode())
    val stepSensorMode: StateFlow<StepSensorMode> = _stepSensorMode.asStateFlow()

    val hasHardwareStepSensor: Boolean = stepSensorManager.hasHardwareStepSensor

    private val _timerState = MutableStateFlow(LiveWorkoutTimerState())
    val timerState: StateFlow<LiveWorkoutTimerState> = _timerState.asStateFlow()

    val sleepAnalyzerState: StateFlow<SleepAnalyzerLiveState> = SleepAnalyzerStore.state

    private val _selectedSleepReport = MutableStateFlow<SleepLog?>(null)
    val selectedSleepReport: StateFlow<SleepLog?> = _selectedSleepReport.asStateFlow()

    private var timerJob: Job? = null
    private var sensorJob: Job? = null
    private var stepFlushJob: Job? = null
    private var isFlushingSteps: Boolean = false
    private val hardwareDeltaTracker = HardwareCounterDeltaTracker()

    private val firestoreSnapshotFlow = retryTrigger.flatMapLatest {
        combine(
            repository.observeUserProfile(currentUserId),
            repository.observeDailySummaries(currentUserId),
            repository.observeWorkouts(currentUserId),
            repository.observeMeals(currentUserId),
            repository.observeSleepLogs(currentUserId)
        ) { profile, summaries, workouts, meals, sleepLogs ->
            val resolvedProfile = profile ?: UserProfile(userId = currentUserId)
            HealthSnapshot(
                profile = resolvedProfile,
                summariesByDate = summaries.associateBy { it.dateKey },
                workouts = workouts.sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
                meals = meals.sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
                sleepLogs = sleepLogs.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            )
        }
            .map<HealthSnapshot, UiState<HealthSnapshot>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing health data", rootError)
                emit(UiState.Error(rootError.message ?: "Unable to sync your health data."))
            }
    }

    val healthState: StateFlow<UiState<HealthSnapshot>> = combine(
        firestoreSnapshotFlow,
        _pendingUnsyncedSteps,
        StepTrackerStore.state
    ) { state, fgPendingSteps, trackerLive ->
        if (state is UiState.Success) {
            val todayKey = DateKeyUtil.todayKey()
            val totalOverlay = fgPendingSteps + trackerLive.pendingBackgroundSteps
            val baseSnapshot = state.data
            val finalSnapshot = if (totalOverlay > 0) {
                val dateKey = if (fgPendingSteps > 0) pendingStepsDateKey else todayKey
                val existingSummary = baseSnapshot.summariesByDate[dateKey]
                    ?: DailySummary(userId = currentUserId, dateKey = dateKey)
                val mergedSummary = existingSummary.copy(
                    sensorSteps = (existingSummary.sensorSteps + totalOverlay).coerceAtMost(200000)
                )
                val mergedMap = baseSnapshot.summariesByDate.toMutableMap().apply {
                    put(dateKey, mergedSummary)
                }
                baseSnapshot.copy(summariesByDate = mergedMap)
            } else {
                baseSnapshot
            }
            val todayTotal = finalSnapshot.totalStepsFor(todayKey)
            if (trackerLive.todayDisplaySteps != todayTotal || trackerLive.todayStepGoal != finalSnapshot.profile.stepGoal) {
                StepTrackerStore.updateTodayDisplayGoal(todayTotal, finalSnapshot.profile.stepGoal)
            }
            UiState.Success(finalSnapshot)
        } else {
            state
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId)
        }
        viewModelScope.launch {
            preferencesRepository.stepSensitivityFlow.collect { savedSensitivity ->
                StepTrackerStore.setSensitivity(savedSensitivity)
            }
        }
        viewModelScope.launch {
            StepTrackerStore.state.collect { live ->
                _isStepSensorActive.value = live.isSensorActive
                _stepSensorMode.value = live.activeMode
                if (live.isBackgroundServiceRunning) {
                    // Single sensor owner: background service handles hardware sensors and cloud sync
                    if (sensorJob?.isActive == true) {
                        sensorJob?.cancel()
                    }
                } else if (sensorJob?.isActive != true && stepSensorManager.hasAnyStepSensor) {
                    startStepSensorCollection(forceRestart = false)
                }
            }
        }
        if (!StepTrackerStore.state.value.isBackgroundServiceRunning) {
            startStepSensorCollection(forceRestart = false)
        }
        viewModelScope.launch {
            SleepAnalyzerStore.state.collect { live ->
                if (live.pendingCompletedReport != null) {
                    val report = SleepAnalyzerStore.consumePendingReport() ?: return@collect
                    _selectedSleepReport.value = report.toPreviewSleepLog(currentUserId)
                    _selectedDateKey.value = report.dateKey
                    val result = repository.addAnalyzedSleepReport(currentUserId, report)
                    if (result.isSuccess) {
                        showSnackbar("Sleep report ready • Score ${report.sleepScore}/100")
                    } else {
                        showSnackbar("Sleep report generated (cloud sync retry needed)")
                    }
                }
            }
        }
    }

    fun openSleepReport(log: SleepLog) {
        _selectedSleepReport.value = log
    }

    fun dismissSleepReport() {
        _selectedSleepReport.value = null
    }

    fun retrySync() {
        retryTrigger.update { it + 1 }
    }

    fun selectDate(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    private fun showSnackbar(message: String) {
        _snackbarMessage.value = message
    }

    // --- Live Step Sensor Integration (Hardware + Accelerometer Fallback) ---

    fun startStepSensorCollection(forceRestart: Boolean = false) {
        if (StepTrackerStore.state.value.isBackgroundServiceRunning) {
            sensorJob?.cancel()
            return
        }
        if (!stepSensorManager.hasAnyStepSensor) {
            _isStepSensorActive.value = false
            _stepSensorMode.value = StepSensorMode.UNAVAILABLE
            return
        }
        if (sensorJob?.isActive == true) {
            if (!forceRestart) return
            sensorJob?.cancel()
        }

        hardwareDeltaTracker.resetSession()
        sensorJob = viewModelScope.launch {
            stepSensorManager.observeSteps(
                isBackgroundService = false,
                onModeChanged = { mode ->
                    _stepSensorMode.value = mode
                    _isStepSensorActive.value = mode != StepSensorMode.UNAVAILABLE
                }
            ).collect { reading ->
                val today = DateKeyUtil.todayKey()
                if (pendingStepsDateKey != today) {
                    flushPendingStepsNow()
                    pendingStepsDateKey = today
                }

                val stepDelta = when (reading) {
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

                if (stepDelta > 0) {
                    StepTrackerStore.recordDetectedSteps(stepDelta)
                    _pendingUnsyncedSteps.update { it + stepDelta }
                    scheduleStepFlush()
                }
            }
        }
    }

    fun setStepSensitivity(sensitivity: StepSensitivity) {
        StepTrackerStore.setSensitivity(sensitivity)
        viewModelScope.launch {
            preferencesRepository.setStepSensitivity(sensitivity)
            showSnackbar("Step sensitivity set to ${sensitivity.label}")
        }
    }

    fun setBackgroundStepTrackingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBackgroundStepTrackingEnabled(enabled)
            showSnackbar(
                if (enabled) "Pocket background step tracking enabled"
                else "Pocket background step tracking paused"
            )
        }
    }

    fun resetSessionStepMonitor() {
        StepTrackerStore.resetSessionCounter()
    }

    private fun scheduleStepFlush() {
        if (_pendingUnsyncedSteps.value >= 5) {
            stepFlushJob?.cancel()
            viewModelScope.launch { flushPendingStepsNow() }
            return
        }
        if (stepFlushJob?.isActive == true) return
        stepFlushJob = viewModelScope.launch {
            delay(2500L)
            flushPendingStepsNow()
        }
    }

    private suspend fun flushPendingStepsNow() {
        if (isFlushingSteps) return
        val batch = _pendingUnsyncedSteps.value
        if (batch <= 0) return
        val dateKey = pendingStepsDateKey
        isFlushingSteps = true
        try {
            val result = repository.upsertDailySummary(
                userId = currentUserId,
                dateKey = dateKey,
                sensorStepsDelta = batch
            )
            if (result.isSuccess) {
                _pendingUnsyncedSteps.update { (it - batch).coerceAtLeast(0) }
            }
        } finally {
            isFlushingSteps = false
            if (_pendingUnsyncedSteps.value > 0) {
                scheduleStepFlush()
            }
        }
    }

    // --- Steps & Hydration Mutations ---

    fun addManualSteps(delta: Int) {
        if (delta == 0) return
        val dateKey = _selectedDateKey.value
        viewModelScope.launch {
            val result = repository.upsertDailySummary(
                userId = currentUserId,
                dateKey = dateKey,
                manualStepsDelta = delta
            )
            if (result.isSuccess) {
                showSnackbar(if (delta > 0) "+$delta steps logged" else "$delta steps adjusted")
            } else {
                showSnackbar("Could not update steps. Please try again.")
            }
        }
    }

    fun resetSteps() {
        val dateKey = _selectedDateKey.value
        if (dateKey == DateKeyUtil.todayKey() || dateKey == pendingStepsDateKey) {
            stepFlushJob?.cancel()
            _pendingUnsyncedSteps.value = 0
            StepTrackerStore.clearPendingBackgroundSteps()
            StepTrackerStore.resetSessionCounter()
        }
        viewModelScope.launch {
            val result = repository.resetDailySteps(
                userId = currentUserId,
                dateKey = dateKey
            )
            if (result.isSuccess) {
                showSnackbar("Steps reset to 0")
            } else {
                showSnackbar("Could not reset steps. Please try again.")
            }
        }
    }

    fun updateStepGoal(newGoal: Int) {
        val safeGoal = newGoal.coerceIn(1000, 100000)
        viewModelScope.launch {
            val result = repository.updateStepGoal(
                userId = currentUserId,
                stepGoal = safeGoal
            )
            if (result.isSuccess) {
                showSnackbar("Daily step target set to $safeGoal")
            } else {
                showSnackbar("Could not update step target. Please try again.")
            }
        }
    }

    fun adjustWater(deltaMl: Int) {
        if (deltaMl == 0) return
        val dateKey = _selectedDateKey.value
        viewModelScope.launch {
            val result = repository.upsertDailySummary(
                userId = currentUserId,
                dateKey = dateKey,
                waterMlDelta = deltaMl
            )
            if (result.isSuccess) {
                showSnackbar(if (deltaMl > 0) "+$deltaMl ml water logged" else "${-deltaMl} ml removed")
            } else {
                showSnackbar("Could not update hydration. Please try again.")
            }
        }
    }

    // --- Live Workout Timer & Workout Logging ---

    fun selectTimerWorkoutType(type: WorkoutType) {
        _timerState.update { it.copy(selectedType = type) }
    }

    fun toggleWorkoutTimer() {
        val running = _timerState.value.isRunning
        if (running) {
            timerJob?.cancel()
            _timerState.update { it.copy(isRunning = false) }
        } else {
            _timerState.update { it.copy(isRunning = true) }
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (isActive) {
                    delay(1000L)
                    _timerState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
                }
            }
        }
    }

    fun resetWorkoutTimer() {
        timerJob?.cancel()
        _timerState.update { it.copy(elapsedSeconds = 0, isRunning = false) }
    }

    fun finishAndSaveTimedWorkout() {
        val state = _timerState.value
        if (state.elapsedSeconds < 5) {
            showSnackbar("Run the timer for at least a few seconds before saving.")
            return
        }
        timerJob?.cancel()
        val weightKg = (healthState.value as? UiState.Success)?.data?.profile?.weightKg ?: 68.0
        val durationMin = (state.elapsedSeconds / 60).coerceAtLeast(1)
        val estimatedKcal = DateKeyUtil.estimateWorkoutCalories(
            type = state.selectedType,
            durationSeconds = state.elapsedSeconds.coerceAtLeast(60),
            weightKg = weightKg
        )
        val estimatedDistKm = if (state.selectedType.tracksDistance) {
            val speedKmh = when (state.selectedType) {
                WorkoutType.RUNNING -> 9.0
                WorkoutType.CYCLING -> 18.0
                WorkoutType.WALKING -> 5.0
                WorkoutType.SWIMMING -> 2.5
                else -> 0.0
            }
            ((durationMin / 60.0) * speedKmh * 10.0).roundToInt() / 10.0
        } else {
            0.0
        }
        _timerState.update { it.copy(elapsedSeconds = 0, isRunning = false) }

        logWorkout(
            type = state.selectedType,
            title = "${state.selectedType.displayName} Session",
            durationMinutes = durationMin,
            caloriesBurned = estimatedKcal,
            distanceKm = estimatedDistKm
        )
    }

    fun logWorkout(
        type: WorkoutType,
        title: String,
        durationMinutes: Int,
        caloriesBurned: Int,
        distanceKm: Double
    ) {
        val dateKey = _selectedDateKey.value
        viewModelScope.launch {
            val result = repository.addWorkout(
                userId = currentUserId,
                dateKey = dateKey,
                type = type,
                title = title,
                durationMinutes = durationMinutes,
                caloriesBurned = caloriesBurned,
                distanceKm = distanceKm
            )
            if (result.isSuccess) {
                showSnackbar("${title.ifBlank { type.displayName }} saved ($caloriesBurned kcal)")
            } else {
                showSnackbar("Could not save workout. Check inputs and retry.")
            }
        }
    }

    fun deleteWorkout(workoutId: String) {
        viewModelScope.launch {
            val result = repository.deleteWorkout(currentUserId, workoutId)
            showSnackbar(if (result.isSuccess) "Workout deleted" else "Could not delete workout")
        }
    }

    // --- Nutrition & Meal Logging ---

    fun logPresetMeal(preset: QuickMealPreset) {
        logMeal(
            mealType = preset.mealType,
            name = preset.name,
            calories = preset.calories,
            proteinG = preset.proteinG,
            carbsG = preset.carbsG,
            fatG = preset.fatG
        )
    }

    fun logMeal(
        mealType: MealType,
        name: String,
        calories: Int,
        proteinG: Int,
        carbsG: Int,
        fatG: Int
    ) {
        val dateKey = _selectedDateKey.value
        viewModelScope.launch {
            val result = repository.addMeal(
                userId = currentUserId,
                dateKey = dateKey,
                mealType = mealType,
                name = name,
                calories = calories,
                proteinG = proteinG,
                carbsG = carbsG,
                fatG = fatG
            )
            if (result.isSuccess) {
                showSnackbar("Logged ${name.ifBlank { mealType.displayName }} ($calories kcal)")
            } else {
                showSnackbar("Could not log meal. Please try again.")
            }
        }
    }

    fun deleteMeal(mealId: String) {
        viewModelScope.launch {
            val result = repository.deleteMeal(currentUserId, mealId)
            showSnackbar(if (result.isSuccess) "Meal removed" else "Could not remove meal")
        }
    }

    // --- Sleep Tracking ---

    fun logSleep(
        bedtimeLabel: String,
        wakeTimeLabel: String,
        durationMinutes: Int,
        qualityScore: Int,
        restfulnessTag: RestfulnessTag,
        notes: String?
    ) {
        val dateKey = _selectedDateKey.value
        viewModelScope.launch {
            val result = repository.addSleepLog(
                userId = currentUserId,
                dateKey = dateKey,
                bedtimeLabel = bedtimeLabel,
                wakeTimeLabel = wakeTimeLabel,
                durationMinutes = durationMinutes,
                qualityScore = qualityScore,
                restfulnessTag = restfulnessTag,
                notes = notes
            )
            if (result.isSuccess) {
                showSnackbar("Sleep logged (${DateKeyUtil.formatDuration(durationMinutes)})")
            } else {
                showSnackbar("Could not log sleep. Please check duration and try again.")
            }
        }
    }

    fun deleteSleepLog(sleepId: String) {
        viewModelScope.launch {
            val result = repository.deleteSleepLog(currentUserId, sleepId)
            showSnackbar(if (result.isSuccess) "Sleep entry deleted" else "Could not delete sleep entry")
        }
    }

    // --- Profile & Goals ---

    fun saveGoalsAndMetrics(
        displayName: String,
        stepGoal: Int,
        activeCalorieGoal: Int,
        waterGoalMl: Int,
        nutritionCalorieGoal: Int,
        proteinGoalG: Int,
        carbsGoalG: Int,
        fatGoalG: Int,
        sleepGoalMinutes: Int,
        heightCm: Int,
        weightKg: Double,
        strideLengthCm: Int
    ) {
        viewModelScope.launch {
            val result = repository.updateUserProfile(
                userId = currentUserId,
                displayName = displayName,
                stepGoal = stepGoal,
                activeCalorieGoal = activeCalorieGoal,
                waterGoalMl = waterGoalMl,
                nutritionCalorieGoal = nutritionCalorieGoal,
                proteinGoalG = proteinGoalG,
                carbsGoalG = carbsGoalG,
                fatGoalG = fatGoalG,
                sleepGoalMinutes = sleepGoalMinutes,
                heightCm = heightCm,
                weightKg = weightKg,
                strideLengthCm = strideLengthCm
            )
            showSnackbar(
                if (result.isSuccess) "Daily goals & profile synced to cloud"
                else "Could not save profile updates"
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        sensorJob?.cancel()
        stepFlushJob?.cancel()
    }

    companion object {
        private const val TAG = "HealthViewModel"
    }
}
