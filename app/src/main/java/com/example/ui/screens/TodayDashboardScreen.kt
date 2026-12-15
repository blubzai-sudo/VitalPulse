package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.DateKeyUtil
import com.example.data.DayChipItem
import com.example.data.ThemeMode
import com.example.sensor.StepCounterService
import com.example.sensor.StepSensitivity
import com.example.sensor.StepSensorMode
import com.example.sensor.StepTrackerLiveState
import com.example.sleep.SleepAnalyzerLiveState
import com.example.ui.HealthSnapshot
import com.example.ui.components.DateRibbon
import com.example.ui.components.StepSensorMonitorSheet
import com.example.ui.components.VitalityRingsHero
import com.example.ui.theme.LocalVitalityColors
import java.text.NumberFormat
import java.util.Locale

@Composable
fun TodayDashboardScreen(
    snapshot: HealthSnapshot,
    selectedDateKey: String,
    last7Days: List<DayChipItem>,
    themeMode: ThemeMode,
    hasHardwareStepSensor: Boolean,
    isStepSensorActive: Boolean,
    stepSensorMode: StepSensorMode,
    stepTrackerState: StepTrackerLiveState,
    backgroundStepTrackingEnabled: Boolean,
    sleepAnalyzerState: SleepAnalyzerLiveState,
    onSelectDate: (String) -> Unit,
    onCycleTheme: () -> Unit,
    onStartStepSensor: (Boolean) -> Unit,
    onAddManualSteps: (Int) -> Unit,
    onResetSteps: () -> Unit,
    onUpdateStepGoal: (Int) -> Unit,
    onSelectStepSensitivity: (StepSensitivity) -> Unit,
    onSetBackgroundStepTracking: (Boolean) -> Unit,
    onResetSessionStepMonitor: () -> Unit,
    onAdjustWater: (Int) -> Unit,
    onNavigateToActivity: () -> Unit,
    onNavigateToNutrition: () -> Unit,
    onNavigateToSleep: () -> Unit
) {
    val context = LocalContext.current
    val vitality = LocalVitalityColors.current
    val numFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    var showAddStepsDialog by remember { mutableStateOf(false) }
    var showStepTargetDialog by remember { mutableStateOf(false) }
    var showResetStepsDialog by remember { mutableStateOf(false) }
    var showStepMonitorSheet by remember { mutableStateOf(false) }

    var hasActivityPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACTIVITY_RECOGNITION
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasActivityPermission = granted
        if (stepTrackerState.isBackgroundServiceRunning || backgroundStepTrackingEnabled) {
            StepCounterService.start(context)
        } else {
            onStartStepSensor(true)
        }
    }

    LaunchedEffect(hasActivityPermission) {
        onStartStepSensor(false)
    }

    LaunchedEffect(backgroundStepTrackingEnabled) {
        if (backgroundStepTrackingEnabled && !stepTrackerState.isBackgroundServiceRunning) {
            StepCounterService.start(context)
        }
    }

    val summary = snapshot.summaryFor(selectedDateKey)
    val totalSteps = snapshot.totalStepsFor(selectedDateKey)
    val distanceKm = snapshot.distanceKmFor(selectedDateKey)
    val activeCalories = snapshot.activeCaloriesFor(selectedDateKey)
    val vitalityScore = snapshot.vitalityScoreFor(selectedDateKey)
    val workoutsToday = snapshot.workoutsFor(selectedDateKey)
    val mealsToday = snapshot.mealsFor(selectedDateKey)
    val caloriesEaten = snapshot.caloriesConsumedFor(selectedDateKey)
    val sleepToday = snapshot.sleepFor(selectedDateKey)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to vitality.heroGlowStart,
                    0.28f to MaterialTheme.colorScheme.background,
                    1.0f to MaterialTheme.colorScheme.background
                )
            ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = DateKeyUtil.formatReadableDate(selectedDateKey),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Hi, ${snapshot.profile.displayName.substringBefore(" ").ifBlank { "there" }}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, vitality.cardBorder)
                ) {
                    IconButton(
                        onClick = onCycleTheme,
                        modifier = Modifier.testTag("quick_theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (vitality.isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Switch theme mode (${themeMode.label})",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 7-day date strip
        item {
            DateRibbon(
                days = last7Days,
                selectedDateKey = selectedDateKey,
                onSelectDate = onSelectDate
            )
        }

        // Active Background Sleep Analyzer Banner
        if (sleepAnalyzerState.isTracking) {
            item {
                val h = sleepAnalyzerState.elapsedSeconds / 3600
                val m = (sleepAnalyzerState.elapsedSeconds % 3600) / 60
                val s = sleepAnalyzerState.elapsedSeconds % 60
                val elapsed = String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = vitality.sleepContainer,
                    border = BorderStroke(1.2.dp, vitality.sleep),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onNavigateToSleep() }
                        .testTag("active_sleep_analyzer_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bedtime,
                                contentDescription = "Sleep analyzer active",
                                tint = vitality.sleep,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Sleep Analyzer Active • $elapsed",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Stage: ${sleepAnalyzerState.currentStage.label} • Tap to view or wake up",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = vitality.sleep
                        ) {
                            Text(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Hero glowing rings
        item {
            VitalityRingsHero(
                steps = totalSteps,
                stepGoal = snapshot.profile.stepGoal,
                activeCalories = activeCalories,
                activeCalorieGoal = snapshot.profile.activeCalorieGoal,
                waterMl = summary.waterMl,
                waterGoalMl = snapshot.profile.waterGoalMl,
                vitalityScore = vitalityScore
            )
        }

        // Live Step Counter & Distance strip
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, vitality.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = vitality.stepsContainer,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isStepSensorActive) Icons.Default.Sensors else Icons.AutoMirrored.Filled.DirectionsWalk,
                                        contentDescription = "Step tracker",
                                        tint = vitality.steps,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (isStepSensorActive) "Live Step Sensor" else "Daily Step Tracker",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (stepTrackerState.isBackgroundServiceRunning) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = vitality.stepsContainer
                                        ) {
                                            Text(
                                                text = "POCKET ON",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = vitality.steps,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%.2f km • %d kcal • %s",
                                        distanceKm,
                                        DateKeyUtil.estimateWalkingCalories(totalSteps, snapshot.profile.weightKg),
                                        stepSensorMode.label
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = vitality.stepsContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showStepMonitorSheet = true }
                                .testTag("open_step_monitor_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = "Open live step sensor monitor",
                                    tint = vitality.steps,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Monitor",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = vitality.steps
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { showAddStepsDialog = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_steps_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Steps", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showStepTargetDialog = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("set_step_target_button")
                        ) {
                            Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Target", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showResetStepsDialog = true },
                            enabled = totalSteps > 0,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reset_steps_button")
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }

                    if (!hasActivityPermission && hasHardwareStepSensor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(vitality.stepsContainer.copy(alpha = 0.55f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Motion step detection is active. Allow Physical Activity to use the hardware pedometer chip.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    permissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("enable_step_sensor_button")
                            ) {
                                Text("Allow", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // Quick Hydration Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, vitality.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onNavigateToNutrition() }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = vitality.waterContainer,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.WaterDrop,
                                        contentDescription = "Hydration",
                                        tint = vitality.water,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Hydration",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${numFmt.format(summary.waterMl)} / ${numFmt.format(snapshot.profile.waterGoalMl)} ml",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onAdjustWater(250) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("quick_water_250_button")
                            ) {
                                Text("+250 ml", style = MaterialTheme.typography.labelMedium)
                            }
                            FilledTonalButton(
                                onClick = { onAdjustWater(500) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("quick_water_500_button")
                            ) {
                                Text("+500 ml", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = {
                            (summary.waterMl.toFloat() / snapshot.profile.waterGoalMl.coerceAtLeast(1)).coerceIn(0f, 1f)
                        },
                        color = vitality.water,
                        trackColor = vitality.ringTrack,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )
                }
            }
        }

        // Bento 2-column Row: Workouts & Nutrition
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PillarBentoCard(
                    title = "Workouts",
                    metric = "${workoutsToday.sumOf { it.durationMinutes }} min",
                    subtitle = if (workoutsToday.isEmpty()) "Start or log session" else "${workoutsToday.size} logged • ${workoutsToday.sumOf { it.caloriesBurned }} kcal",
                    progress = (activeCalories.toFloat() / snapshot.profile.activeCalorieGoal.coerceAtLeast(1)).coerceIn(0f, 1f),
                    icon = Icons.Default.FitnessCenter,
                    accent = vitality.workouts,
                    container = vitality.workoutsContainer,
                    onClick = onNavigateToActivity,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bento_workouts_card")
                )
                PillarBentoCard(
                    title = "Nutrition",
                    metric = "${numFmt.format(caloriesEaten)} kcal",
                    subtitle = if (mealsToday.isEmpty()) "Log your first meal" else "${mealsToday.size} meals • ${snapshot.proteinFor(selectedDateKey)}g protein",
                    progress = (caloriesEaten.toFloat() / snapshot.profile.nutritionCalorieGoal.coerceAtLeast(1)).coerceIn(0f, 1f),
                    icon = Icons.Default.Restaurant,
                    accent = vitality.nutrition,
                    container = vitality.nutritionContainer,
                    onClick = onNavigateToNutrition,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bento_nutrition_card")
                )
            }
        }

        // Sleep & Recovery Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, vitality.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onNavigateToSleep() }
                    .testTag("bento_sleep_card")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = vitality.sleepContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Bedtime,
                                    contentDescription = "Sleep and recovery",
                                    tint = vitality.sleep,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Sleep & Recovery",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (sleepToday != null) {
                                    "${DateKeyUtil.formatDuration(sleepToday.durationMinutes)} • ${sleepToday.bedtimeLabel} - ${sleepToday.wakeTimeLabel} • ${sleepToday.restfulness().displayName}"
                                } else {
                                    "Goal: ${DateKeyUtil.formatDuration(snapshot.profile.sleepGoalMinutes)} • Tap to log sleep"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = vitality.sleepContainer
                    ) {
                        val badgeLabel = when {
                            sleepToday?.sleepScore != null -> "${sleepToday.sleepScore}/100"
                            sleepToday != null -> "${sleepToday.qualityScore}/5 ★"
                            else -> "Analyze"
                        }
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = vitality.sleep,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Daily Burn Breakdown mini-card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, vitality.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalFireDepartment,
                        contentDescription = "Active energy",
                        tint = vitality.workouts,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Energy Balance",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$activeCalories kcal burned vs. $caloriesEaten kcal consumed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Developed by Akshit",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("dashboard_developer_credit")
                )
            }
        }
    }

    if (showAddStepsDialog) {
        AddStepsDialog(
            onDismiss = { showAddStepsDialog = false },
            onConfirm = { delta ->
                onAddManualSteps(delta)
                showAddStepsDialog = false
            }
        )
    }

    if (showStepTargetDialog) {
        SetStepTargetDialog(
            currentGoal = snapshot.profile.stepGoal,
            onDismiss = { showStepTargetDialog = false },
            onConfirm = { newGoal ->
                onUpdateStepGoal(newGoal)
                StepCounterService.syncNotification(context)
                showStepTargetDialog = false
            }
        )
    }

    if (showResetStepsDialog) {
        AlertDialog(
            onDismissRequest = { showResetStepsDialog = false },
            title = { Text("Reset Steps?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = "Reset all ${numFmt.format(totalSteps)} steps recorded for ${DateKeyUtil.formatReadableDate(selectedDateKey)} back to 0?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetSteps()
                        StepCounterService.syncNotification(context)
                        showResetStepsDialog = false
                    },
                    modifier = Modifier.testTag("confirm_reset_steps_button")
                ) {
                    Text("Reset to 0")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetStepsDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showStepMonitorSheet) {
        StepSensorMonitorSheet(
            stepTrackerState = stepTrackerState,
            backgroundTrackingEnabled = backgroundStepTrackingEnabled,
            onSetBackgroundTracking = onSetBackgroundStepTracking,
            onSelectSensitivity = onSelectStepSensitivity,
            onResetSessionCounter = onResetSessionStepMonitor,
            onDismiss = { showStepMonitorSheet = false }
        )
    }
}

@Composable
private fun PillarBentoCard(
    title: String,
    metric: String,
    subtitle: String,
    progress: Float,
    icon: ImageVector,
    accent: Color,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vitality = LocalVitalityColors.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, vitality.cardBorder),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(
                shape = CircleShape,
                color = container,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = metric,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = accent,
                trackColor = vitality.ringTrack,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            )
        }
    }
}

@Composable
private fun AddStepsDialog(
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var stepText by remember { mutableStateOf("1000") }
    val parsed = stepText.toIntOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Steps", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Add steps walked without your phone or from a treadmill session.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(500, 1000, 2500).forEach { preset ->
                        FilledTonalButton(
                            onClick = { stepText = preset.toString() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+$preset", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                OutlinedTextField(
                    value = stepText,
                    onValueChange = { input -> stepText = input.filter { it.isDigit() }.take(6) },
                    label = { Text("Steps to add") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_steps_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsed != null && parsed in 1..100000) onConfirm(parsed) },
                enabled = parsed != null && parsed in 1..100000,
                modifier = Modifier.testTag("confirm_add_steps_button")
            ) {
                Text("Save Steps")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SetStepTargetDialog(
    currentGoal: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var goalText by remember(currentGoal) { mutableStateOf(currentGoal.toString()) }
    val parsed = goalText.toIntOrNull()
    val isValid = parsed != null && parsed in 1000..100000

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set Daily Step Target", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Choose your daily step goal (1,000 – 100,000 steps).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5000, 8000, 10000, 15000).forEach { preset ->
                        FilledTonalButton(
                            onClick = { goalText = preset.toString() },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("${preset / 1000}k", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { input -> goalText = input.filter { it.isDigit() }.take(6) },
                    label = { Text("Daily step target") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = goalText.isNotEmpty() && !isValid,
                    supportingText = if (goalText.isNotEmpty() && !isValid) {
                        { Text("Enter a target between 1,000 and 100,000") }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("step_target_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsed != null && isValid) onConfirm(parsed) },
                enabled = isValid,
                modifier = Modifier.testTag("confirm_step_target_button")
            ) {
                Text("Save Target")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
