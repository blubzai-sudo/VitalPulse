package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DateKeyUtil
import com.example.data.DayChipItem
import com.example.data.WorkoutEntry
import com.example.data.WorkoutType
import com.example.ui.HealthSnapshot
import com.example.ui.LiveWorkoutTimerState
import com.example.ui.components.WeeklyBarChartCard
import com.example.ui.components.WeeklyBarPoint
import com.example.ui.theme.LocalVitalityColors
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(
    snapshot: HealthSnapshot,
    selectedDateKey: String,
    last7Days: List<DayChipItem>,
    timerState: LiveWorkoutTimerState,
    onSelectTimerType: (WorkoutType) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onFinishTimerWorkout: () -> Unit,
    onLogManualWorkout: (WorkoutType, String, Int, Int, Double) -> Unit,
    onDeleteWorkout: (String) -> Unit
) {
    val vitality = LocalVitalityColors.current
    val numFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    var showLogSheet by remember { mutableStateOf(false) }

    val stepPoints = remember(snapshot, last7Days, selectedDateKey) {
        last7Days.map { day ->
            val steps = snapshot.totalStepsFor(day.dateKey)
            WeeklyBarPoint(
                label = day.dayOfWeekShort,
                value = steps.toFloat(),
                formattedValue = "${numFmt.format(steps)} steps",
                isHighlighted = day.dateKey == selectedDateKey
            )
        }
    }

    val weeklyActiveMinutes = remember(snapshot, last7Days) {
        val validKeys = last7Days.map { it.dateKey }.toSet()
        snapshot.workouts.filter { it.dateKey in validKeys }.sumOf { it.durationMinutes }
    }
    val weeklyBurned = remember(snapshot, last7Days) {
        last7Days.sumOf { snapshot.activeCaloriesFor(it.dateKey) }
    }
    val dayWorkouts = snapshot.workoutsFor(selectedDateKey)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Activity & Workouts",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "$weeklyActiveMinutes active min • ${numFmt.format(weeklyBurned)} kcal this week",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showLogSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("open_log_workout_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log")
                }
            }
        }

        // 7-day Steps bar chart
        item {
            WeeklyBarChartCard(
                title = "7-Day Step Trend",
                subtitle = "Tap any day to inspect daily steps",
                points = stepPoints,
                goalValue = snapshot.profile.stepGoal.toFloat(),
                goalLabel = "Daily goal (${numFmt.format(snapshot.profile.stepGoal)} steps)",
                barColor = vitality.steps
            )
        }

        // Live Workout Session Timer
        item {
            val liveKcal = DateKeyUtil.estimateWorkoutCalories(
                type = timerState.selectedType,
                durationSeconds = timerState.elapsedSeconds,
                weightKg = snapshot.profile.weightKg
            )
            val mins = timerState.elapsedSeconds / 60
            val secs = timerState.elapsedSeconds % 60
            val hrs = mins / 60
            val displayTime = if (hrs > 0) {
                String.format(Locale.US, "%02d:%02d:%02d", hrs, mins % 60, secs)
            } else {
                String.format(Locale.US, "%02d:%02d", mins, secs)
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, vitality.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = "Live workout timer",
                                tint = vitality.workouts,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Live Workout Timer",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = vitality.workoutsContainer
                        ) {
                            Text(
                                text = "~$liveKcal kcal",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = vitality.workouts,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(WorkoutType.entries) { type ->
                            FilterChip(
                                selected = timerState.selectedType == type,
                                onClick = { onSelectTimerType(type) },
                                label = { Text(type.displayName) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = workoutIcon(type),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = displayTime,
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onToggleTimer,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = vitality.workouts,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("workout_timer_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (timerState.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (timerState.isRunning) "Pause" else "Start")
                        }

                        if (timerState.elapsedSeconds > 0) {
                            FilledTonalButton(
                                onClick = onFinishTimerWorkout,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("workout_timer_finish_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Finish")
                            }
                            OutlinedButton(
                                onClick = onResetTimer,
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reset timer")
                            }
                        }
                    }
                }
            }
        }

        // Workouts list header
        item {
            Text(
                text = "Workouts on ${DateKeyUtil.formatReadableDate(selectedDateKey)}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (dayWorkouts.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, vitality.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.FitnessCenter,
                            contentDescription = null,
                            tint = vitality.workouts.copy(alpha = 0.7f),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "No workouts logged yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Start the live timer above or tap Log to record a completed workout.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(dayWorkouts, key = { it.id }) { workout ->
                WorkoutRowCard(
                    workout = workout,
                    onDelete = { onDeleteWorkout(workout.id) }
                )
            }
        }
    }

    if (showLogSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLogSheet = false },
            sheetState = sheetState
        ) {
            LogWorkoutSheetContent(
                weightKg = snapshot.profile.weightKg,
                onSave = { type, title, mins, kcal, dist ->
                    onLogManualWorkout(type, title, mins, kcal, dist)
                    showLogSheet = false
                }
            )
        }
    }
}

@Composable
private fun WorkoutRowCard(
    workout: WorkoutEntry,
    onDelete: () -> Unit
) {
    val vitality = LocalVitalityColors.current
    val type = workout.workoutType()
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, vitality.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = vitality.workoutsContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = workoutIcon(type),
                        contentDescription = type.displayName,
                        tint = vitality.workouts,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = workout.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val distText = if (workout.distanceKm > 0.0) {
                    String.format(Locale.US, " • %.1f km", workout.distanceKm)
                } else {
                    ""
                }
                Text(
                    text = "${type.displayName} • ${workout.durationMinutes} min$distText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.LocalFireDepartment,
                    contentDescription = null,
                    tint = vitality.workouts,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "${workout.caloriesBurned}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete workout",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LogWorkoutSheetContent(
    weightKg: Double,
    onSave: (WorkoutType, String, Int, Int, Double) -> Unit
) {
    var selectedType by remember { mutableStateOf(WorkoutType.RUNNING) }
    var title by remember { mutableStateOf("Morning Run") }
    var durationText by remember { mutableStateOf("30") }
    var distanceText by remember { mutableStateOf("4.5") }
    var caloriesText by remember { mutableStateOf("320") }

    val duration = durationText.toIntOrNull()
    val calories = caloriesText.toIntOrNull()
    val distance = distanceText.toDoubleOrNull() ?: 0.0
    val isValid = duration != null && duration in 1..1440 && calories != null && calories in 0..10000

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Log Workout",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(WorkoutType.entries) { type ->
                FilterChip(
                    selected = selectedType == type,
                    onClick = {
                        selectedType = type
                        title = "${type.displayName} Session"
                        val mins = durationText.toIntOrNull() ?: 30
                        caloriesText = DateKeyUtil.estimateWorkoutCalories(type, mins * 60, weightKg).toString()
                    },
                    label = { Text(type.displayName) }
                )
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(80) },
            label = { Text("Workout Title") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("workout_title_input")
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = durationText,
                onValueChange = { input ->
                    val cleaned = input.filter { it.isDigit() }.take(4)
                    durationText = cleaned
                    cleaned.toIntOrNull()?.let { mins ->
                        caloriesText = DateKeyUtil.estimateWorkoutCalories(selectedType, mins * 60, weightKg).toString()
                    }
                },
                label = { Text("Minutes") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("workout_duration_input")
            )
            OutlinedTextField(
                value = caloriesText,
                onValueChange = { caloriesText = it.filter { ch -> ch.isDigit() }.take(5) },
                label = { Text("Calories (kcal)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("workout_calories_input")
            )
        }

        if (selectedType.tracksDistance) {
            OutlinedTextField(
                value = distanceText,
                onValueChange = { distanceText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(6) },
                label = { Text("Distance (km, optional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Button(
            onClick = {
                if (isValid) {
                    onSave(
                        selectedType,
                        title.ifBlank { selectedType.displayName },
                        duration!!,
                        calories!!,
                        if (selectedType.tracksDistance) distance.coerceIn(0.0, 500.0) else 0.0
                    )
                }
            },
            enabled = isValid,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_workout_button")
        ) {
            Text("Save Workout")
        }
    }
}

private fun workoutIcon(type: WorkoutType): ImageVector = when (type) {
    WorkoutType.RUNNING -> Icons.AutoMirrored.Filled.DirectionsRun
    WorkoutType.WALKING -> Icons.AutoMirrored.Filled.DirectionsWalk
    WorkoutType.CYCLING -> Icons.AutoMirrored.Filled.DirectionsBike
    WorkoutType.STRENGTH -> Icons.Default.FitnessCenter
    WorkoutType.HIIT -> Icons.Default.LocalFireDepartment
    WorkoutType.YOGA -> Icons.Default.SelfImprovement
    WorkoutType.SWIMMING -> Icons.Default.Pool
}
