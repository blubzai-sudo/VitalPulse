package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.DateKeyUtil
import com.example.data.DayChipItem
import com.example.data.RestfulnessTag
import com.example.data.SleepLog
import com.example.sleep.SleepAnalyzerLiveState
import com.example.sleep.SleepAnalyzerService
import com.example.ui.HealthSnapshot
import com.example.ui.components.SleepHypnogramChart
import com.example.ui.components.WeeklyBarChartCard
import com.example.ui.components.WeeklyBarPoint
import com.example.ui.components.sleepStageColor
import com.example.ui.theme.LocalVitalityColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepScreen(
    snapshot: HealthSnapshot,
    selectedDateKey: String,
    last7Days: List<DayChipItem>,
    sleepAnalyzerState: SleepAnalyzerLiveState,
    onOpenSleepReport: (SleepLog) -> Unit,
    onLogSleep: (String, String, Int, Int, RestfulnessTag, String?) -> Unit,
    onDeleteSleepLog: (String) -> Unit
) {
    val vitality = LocalVitalityColors.current
    var showLogSleepSheet by remember { mutableStateOf(false) }

    val selectedSleep = snapshot.sleepFor(selectedDateKey)
    val sleepPoints = remember(snapshot, last7Days, selectedDateKey) {
        last7Days.map { day ->
            val mins = snapshot.sleepFor(day.dateKey)?.durationMinutes ?: 0
            WeeklyBarPoint(
                label = day.dayOfWeekShort,
                value = mins / 60f,
                formattedValue = if (mins > 0) DateKeyUtil.formatDuration(mins) else "0h",
                isHighlighted = day.dateKey == selectedDateKey
            )
        }
    }

    val loggedDays = remember(snapshot, last7Days) {
        last7Days.mapNotNull { snapshot.sleepFor(it.dateKey) }
    }
    val avgMinutes = if (loggedDays.isNotEmpty()) loggedDays.map { it.durationMinutes }.average().toInt() else 0
    val avgQuality = if (loggedDays.isNotEmpty()) loggedDays.map { it.qualityScore }.average() else 0.0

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
                        text = "Sleep & Recovery",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = DateKeyUtil.formatReadableDate(selectedDateKey),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = { showLogSleepSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("open_log_sleep_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Manual")
                }
            }
        }

        // Alarmy-style Background Sleep Analyzer Card
        item {
            BackgroundSleepAnalyzerCard(liveState = sleepAnalyzerState)
        }

        // Selected Night Hero Summary (clickable for full report)
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, vitality.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(enabled = selectedSleep != null) {
                        if (selectedSleep != null) onOpenSleepReport(selectedSleep)
                    }
                    .testTag("selected_sleep_hero_card")
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = vitality.sleepContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.NightsStay,
                                        contentDescription = "Sleep duration",
                                        tint = vitality.sleep,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Last Logged Rest",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = selectedSleep?.let { DateKeyUtil.formatDuration(it.durationMinutes) } ?: "Not logged",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (selectedSleep != null) {
                            val badgeText = selectedSleep.sleepScore?.let { "Score $it" }
                                ?: selectedSleep.restfulness().displayName
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = vitality.sleepContainer
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = vitality.sleep,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    if (selectedSleep != null) {
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${selectedSleep.bedtimeLabel}  →  ${selectedSleep.wakeTimeLabel}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row {
                                repeat(5) { idx ->
                                    Icon(
                                        imageVector = if (idx < selectedSleep.qualityScore) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                        contentDescription = null,
                                        tint = vitality.sleep,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        if (selectedSleep.hasDetailedReport()) {
                            Spacer(Modifier.height(12.dp))
                            SleepHypnogramChart(
                                stages = selectedSleep.hypnogram,
                                bedtimeLabel = selectedSleep.bedtimeLabel,
                                wakeTimeLabel = selectedSleep.wakeTimeLabel,
                                chartHeight = 76.dp,
                                compact = true
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedSleep.notes ?: "Tap to view full sleep stages & recovery report",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = vitality.sleepContainer.copy(alpha = 0.75f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Assessment,
                                        contentDescription = null,
                                        tint = vitality.sleep,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Full Report",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = vitality.sleep
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Start the Background Sleep Analyzer above before bed, or tap + Manual to log your rest.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Weekly averages row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, vitality.cardBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "7-Day Average",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (avgMinutes > 0) DateKeyUtil.formatDuration(avgMinutes) else "--",
                            style = MaterialTheme.typography.headlineSmall,
                            color = vitality.sleep
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, vitality.cardBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Avg Quality",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (avgQuality > 0.0) String.format(Locale.US, "%.1f / 5 ★", avgQuality) else "--",
                            style = MaterialTheme.typography.headlineSmall,
                            color = vitality.sleep
                        )
                    }
                }
            }
        }

        // 7-day Sleep Chart
        item {
            WeeklyBarChartCard(
                title = "7-Day Sleep Consistency",
                subtitle = "Hours rested each night",
                points = sleepPoints,
                goalValue = snapshot.profile.sleepGoalMinutes / 60f,
                goalLabel = "Sleep goal (${DateKeyUtil.formatDuration(snapshot.profile.sleepGoalMinutes)})",
                barColor = vitality.sleep
            )
        }

        // Recent sleep logs
        item {
            Text(
                text = "Sleep Reports & History (${snapshot.sleepLogs.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (snapshot.sleepLogs.isEmpty()) {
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
                            imageVector = Icons.Default.Bedtime,
                            contentDescription = null,
                            tint = vitality.sleep.copy(alpha = 0.7f),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "No sleep reports yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Turn on Background Sleep Analysis tonight for your full sleep score & hypnogram.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(snapshot.sleepLogs.take(14), key = { it.id }) { log ->
                SleepHistoryRow(
                    log = log,
                    onClick = { onOpenSleepReport(log) },
                    onDelete = { onDeleteSleepLog(log.id) }
                )
            }
        }
    }

    if (showLogSleepSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLogSleepSheet = false },
            sheetState = sheetState
        ) {
            LogSleepSheetContent(
                onSave = { bed, wake, duration, quality, tag, notes ->
                    onLogSleep(bed, wake, duration, quality, tag, notes)
                    showLogSleepSheet = false
                }
            )
        }
    }
}

@Composable
private fun BackgroundSleepAnalyzerCard(
    liveState: SleepAnalyzerLiveState
) {
    val context = LocalContext.current
    val vitality = LocalVitalityColors.current
    var soundTrackingEnabled by remember { mutableStateOf(true) }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        SleepAnalyzerService.start(
            context = context,
            useMicrophone = soundTrackingEnabled && micGranted
        )
    }

    fun launchSleepAnalyzer() {
        val toRequest = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            toRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (soundTrackingEnabled &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) {
            toRequest.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
        ) {
            toRequest.add(Manifest.permission.ACTIVITY_RECOGNITION)
        }
        if (toRequest.isNotEmpty()) {
            permissionsLauncher.launch(toRequest.toTypedArray())
        } else {
            SleepAnalyzerService.start(context = context, useMicrophone = soundTrackingEnabled)
        }
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (liveState.isTracking) 1.5.dp else 1.dp,
            color = if (liveState.isTracking) vitality.sleep else vitality.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sleep_analyzer_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0.0f to vitality.sleepContainer.copy(alpha = if (vitality.isDark) 0.55f else 0.72f),
                        1.0f to MaterialTheme.colorScheme.surface
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(contentAlignment = Alignment.Center) {
                            if (liveState.isTracking) {
                                PulsingSleepOrbHalo(color = vitality.sleep)
                            }
                            Surface(
                                shape = CircleShape,
                                color = vitality.sleep,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Bedtime,
                                        contentDescription = "Sleep Analyzer",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Sleep Analyzer",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (liveState.isTracking) {
                                    "Started ${liveState.bedtimeLabel} • Runs with screen off"
                                } else {
                                    "Background cycle, sound & motion tracking"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (liveState.isTracking) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = vitality.stepsContainer
                        ) {
                            Text(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = vitality.steps,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                if (!liveState.isTracking) {
                    // Pre-sleep setup & sound toggle
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, vitality.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (soundTrackingEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                                    contentDescription = null,
                                    tint = if (soundTrackingEnabled) vitality.water else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Snore & Room Sound Analysis",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Measures dB levels on-device (no audio saved)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = soundTrackingEnabled,
                                onCheckedChange = { soundTrackingEnabled = it },
                                modifier = Modifier.testTag("toggle_sleep_mic_switch")
                            )
                        }
                    }

                    Text(
                        text = "Place your phone on the nightstand or mattress corner, tap Start, and lock your screen. Wake up to a complete Sleep Score, Hypnogram, and Stage Breakdown.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = { launchSleepAnalyzer() },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = vitality.sleep,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("start_sleep_analyzer_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Start Sleep Analysis",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    // Active Background Monitoring Telemetry
                    val stageColor = sleepStageColor(liveState.currentStage)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = "ELAPSED SLEEP TIME",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatElapsedClock(liveState.elapsedSeconds),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("sleep_analyzer_elapsed_clock")
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = stageColor.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, stageColor.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "Stage: ${liveState.currentStage.label}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = stageColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Live Acoustic & Motion Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, vitality.cardBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.GraphicEq,
                                        contentDescription = null,
                                        tint = vitality.water,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (liveState.microphoneActive) "${liveState.liveNoiseDb} dB" else "Mic Off",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = {
                                        if (liveState.microphoneActive) {
                                            ((liveState.liveNoiseDb - 24f) / 60f).coerceIn(0.05f, 1f)
                                        } else {
                                            0f
                                        }
                                    },
                                    color = vitality.water,
                                    trackColor = vitality.ringTrack,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                )
                                Text(
                                    text = "${liveState.soundEventsCount} sound events",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, vitality.cardBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Sensors,
                                        contentDescription = null,
                                        tint = vitality.steps,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${liveState.movementEventsCount} moves",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = {
                                        (liveState.liveMotionIntensity / 2.2f).coerceIn(0.05f, 1f)
                                    },
                                    color = vitality.steps,
                                    trackColor = vitality.ringTrack,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                )
                                Text(
                                    text = if (liveState.accelerometerActive) "Motion sensing ON" else "Timer mode",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (liveState.recentHypnogram.size >= 2) {
                        SleepHypnogramChart(
                            stages = liveState.recentHypnogram,
                            bedtimeLabel = liveState.bedtimeLabel,
                            wakeTimeLabel = "Now",
                            chartHeight = 68.dp,
                            compact = true
                        )
                    }

                    Button(
                        onClick = { SleepAnalyzerService.stop(context) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = vitality.workouts,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("stop_sleep_analyzer_button")
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Wake Up & View Full Report",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PulsingSleepOrbHalo(color: Color) {
    val pulseTransition = rememberInfiniteTransition(label = "sleep_orb_pulse")
    val orbScaleState = pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_scale"
    )
    Box(
        modifier = Modifier
            .size(50.dp)
            .graphicsLayer {
                val s = orbScaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(CircleShape)
            .background(color.copy(alpha = 0.25f))
    )
}

private fun formatElapsedClock(totalSeconds: Int): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

@Composable
private fun SleepHistoryRow(
    log: SleepLog,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val vitality = LocalVitalityColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, vitality.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = vitality.sleepContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (log.sleepScore != null) {
                        Text(
                            text = "${log.sleepScore}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = vitality.sleep
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Bedtime,
                            contentDescription = null,
                            tint = vitality.sleep,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${DateKeyUtil.formatDuration(log.durationMinutes)} • ${log.restfulness().displayName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (log.analyzerSession) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = vitality.sleepContainer
                        ) {
                            Text(
                                text = "Report",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = vitality.sleep,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                val effText = log.efficiencyPercent?.let { " • $it% eff" } ?: ""
                Text(
                    text = "${log.dateKey} • ${log.bedtimeLabel} - ${log.wakeTimeLabel}$effText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete sleep log",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LogSleepSheetContent(
    onSave: (String, String, Int, Int, RestfulnessTag, String?) -> Unit
) {
    val vitality = LocalVitalityColors.current
    var bedMinutes by remember { mutableIntStateOf(22 * 60 + 45) }
    var wakeMinutes by remember { mutableIntStateOf(6 * 60 + 45) }
    var qualityScore by remember { mutableIntStateOf(4) }
    var restfulnessTag by remember { mutableStateOf(RestfulnessTag.RESTED) }
    var notes by remember { mutableStateOf("") }

    val durationMinutes = remember(bedMinutes, wakeMinutes) {
        val diff = wakeMinutes - bedMinutes
        val overnight = if (diff <= 0) diff + 1440 else diff
        overnight.coerceIn(15, 1440)
    }

    fun formatClock(totalMins: Int): String {
        val normalized = ((totalMins % 1440) + 1440) % 1440
        val h = normalized / 60
        val m = normalized % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Log Sleep Manually",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = vitality.sleepContainer
            ) {
                Text(
                    text = DateKeyUtil.formatDuration(durationMinutes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = vitality.sleep,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TimeStepperCard(
                label = "Bedtime",
                timeText = formatClock(bedMinutes),
                onMinus = { bedMinutes = (bedMinutes - 15 + 1440) % 1440 },
                onPlus = { bedMinutes = (bedMinutes + 15) % 1440 },
                modifier = Modifier.weight(1f)
            )
            TimeStepperCard(
                label = "Wake Time",
                timeText = formatClock(wakeMinutes),
                onMinus = { wakeMinutes = (wakeMinutes - 15 + 1440) % 1440 },
                onPlus = { wakeMinutes = (wakeMinutes + 15) % 1440 },
                modifier = Modifier.weight(1f)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Sleep Quality",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..5).forEach { score ->
                    IconButton(
                        onClick = { qualityScore = score },
                        modifier = Modifier.testTag("sleep_quality_star_$score")
                    ) {
                        Icon(
                            imageVector = if (score <= qualityScore) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = "Quality $score stars",
                            tint = vitality.sleep,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(RestfulnessTag.entries) { tag ->
                FilterChip(
                    selected = restfulnessTag == tag,
                    onClick = { restfulnessTag = tag },
                    label = { Text(tag.displayName) }
                )
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it.take(300) },
            label = { Text("Notes (optional)") },
            placeholder = { Text("How rested do you feel?") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                onSave(
                    formatClock(bedMinutes),
                    formatClock(wakeMinutes),
                    durationMinutes,
                    qualityScore,
                    restfulnessTag,
                    notes.ifBlank { null }
                )
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_sleep_button")
        ) {
            Text("Save Sleep Log")
        }
    }
}

@Composable
private fun TimeStepperCard(
    label: String,
    timeText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vitality = LocalVitalityColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, vitality.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onMinus)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease $label by 15 minutes", modifier = Modifier.size(18.dp))
                    }
                }
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPlus)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Add, contentDescription = "Increase $label by 15 minutes", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
