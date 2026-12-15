package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.sensor.StepCounterService
import com.example.sensor.StepSensitivity
import com.example.sensor.StepTrackerLiveState
import com.example.ui.theme.LocalVitalityColors
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StepSensorMonitorSheet(
    stepTrackerState: StepTrackerLiveState,
    backgroundTrackingEnabled: Boolean,
    onSetBackgroundTracking: (Boolean) -> Unit,
    onSelectSensitivity: (StepSensitivity) -> Unit,
    onResetSessionCounter: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val vitality = LocalVitalityColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isStepPulseVisible by remember { mutableStateOf(false) }

    LaunchedEffect(stepTrackerState.lastStepTimestampMs) {
        if (stepTrackerState.lastStepTimestampMs > 0L) {
            isStepPulseVisible = true
            delay(1300L)
            isStepPulseVisible = false
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        // Always start pocket step tracking regardless of optional permission denial;
        // StepCounterService automatically uses hardware pedometer when granted or accelerometer fallback otherwise.
        StepCounterService.start(context)
        onSetBackgroundTracking(true)
    }

    fun enablePocketTracking() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.ACTIVITY_RECOGNITION
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        if (needed.isNotEmpty()) {
            permissionsLauncher.launch(needed.toTypedArray())
        } else {
            StepCounterService.start(context)
            onSetBackgroundTracking(true)
        }
    }

    val isPocketActive = backgroundTrackingEnabled || stepTrackerState.isBackgroundServiceRunning
    val pulseBadgeBg by animateColorAsState(
        targetValue = if (isStepPulseVisible) vitality.steps else vitality.stepsContainer,
        label = "stepPulseBg"
    )
    val pulseBadgeText by animateColorAsState(
        targetValue = if (isStepPulseVisible) MaterialTheme.colorScheme.onPrimary else vitality.steps,
        label = "stepPulseText"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("step_sensor_monitor_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Step Sensor Monitor",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = vitality.stepsContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sensors,
                                    contentDescription = "Active step sensor",
                                    tint = vitality.steps,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stepTrackerState.activeMode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = vitality.steps
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_step_monitor_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close step sensor monitor",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Pocket & Screen-Off Background Tracking Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(
                    1.dp,
                    if (isPocketActive) vitality.steps.copy(alpha = 0.6f) else vitality.cardBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isPocketActive) vitality.stepsContainer else MaterialTheme.colorScheme.surface,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.PhonelinkLock,
                                    contentDescription = "Pocket background mode",
                                    tint = if (isPocketActive) vitality.steps else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Pocket & Screen-Off Mode",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (stepTrackerState.isBackgroundServiceRunning) {
                                    "Running in background • Live count shown in notification"
                                } else {
                                    "Keep counting accurately while locked or in your pocket"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = isPocketActive,
                        onCheckedChange = { enable ->
                            if (enable) {
                                enablePocketTracking()
                            } else {
                                StepCounterService.stop(context)
                                onSetBackgroundTracking(false)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = vitality.steps
                        ),
                        modifier = Modifier.testTag("toggle_pocket_step_service_switch")
                    )
                }
            }

            // Live Detection Test & Motion Waveform Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, vitality.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = "Live motion waveform",
                                tint = vitality.steps,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Live Detection Check",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = pulseBadgeBg
                        ) {
                            Text(
                                text = if (isStepPulseVisible) "STEP DETECTED!" else "LISTENING",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = pulseBadgeText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Live metrics row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MonitorStatTile(
                            label = "Test Steps",
                            value = "${stepTrackerState.sessionDetectedSteps}",
                            modifier = Modifier.weight(1f)
                        )
                        MonitorStatTile(
                            label = "Cadence",
                            value = "${stepTrackerState.cadenceStepsPerMin} spm",
                            modifier = Modifier.weight(1f)
                        )
                        MonitorStatTile(
                            label = "Motion",
                            value = String.format(Locale.US, "%.2f", stepTrackerState.liveMotionLevel),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Real-time Motion Waveform Canvas (draw-phase only)
                    val samples = stepTrackerState.recentMotionSamples
                    val threshold = stepTrackerState.sensitivity.peakThreshold
                    val activeBarColor = vitality.steps
                    val normalBarColor = vitality.steps.copy(alpha = 0.42f)
                    val emptyBarColor = vitality.ringTrack
                    val guideColor = MaterialTheme.colorScheme.tertiary

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(108.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp)
                                .testTag("live_motion_waveform_canvas")
                        ) {
                            val totalSlots = 36
                            val maxScale = 3.5f
                            val slotWidth = size.width / totalSlots
                            val barWidth = (slotWidth * 0.62f).coerceAtLeast(3f)
                            val thresholdY = size.height * (1f - (threshold / maxScale).coerceIn(0.08f, 0.92f))

                            // Draw threshold dashed guide line
                            drawLine(
                                color = guideColor.copy(alpha = 0.75f),
                                start = Offset(0f, thresholdY),
                                end = Offset(size.width, thresholdY),
                                strokeWidth = 3f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            )

                            val padLeft = totalSlots - samples.size
                            for (i in 0 until totalSlots) {
                                val sampleIndex = i - padLeft
                                val value = if (sampleIndex in samples.indices) samples[sampleIndex] else 0f
                                val normalized = (value / maxScale).coerceIn(0.06f, 1f)
                                val barHeight = size.height * normalized
                                val x = i * slotWidth + (slotWidth - barWidth) / 2f
                                val y = size.height - barHeight
                                val barColor = when {
                                    sampleIndex < 0 -> emptyBarColor
                                    value >= threshold -> activeBarColor
                                    else -> normalBarColor
                                }
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(x, y),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "Walk 3–5 steps • Dashed line = %.2f m/s² threshold",
                                threshold
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onResetSessionCounter,
                            enabled = stepTrackerState.sessionDetectedSteps > 0,
                            modifier = Modifier.testTag("reset_session_steps_button")
                        ) {
                            Text("Clear", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Sensitivity Controls Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, vitality.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Sensitivity",
                            tint = vitality.steps,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Step Sensitivity",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StepSensitivity.entries.forEach { sensitivity ->
                            val selected = stepTrackerState.sensitivity == sensitivity
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectSensitivity(sensitivity) },
                                label = {
                                    Text(
                                        text = sensitivity.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = vitality.stepsContainer,
                                    selectedLabelColor = vitality.steps,
                                    selectedLeadingIconColor = vitality.steps
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sensitivity_chip_${sensitivity.name.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = "${stepTrackerState.sensitivity.description}. If light steps in a loose pocket are missed, switch to High.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MonitorStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
