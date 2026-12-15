package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.DateKeyUtil
import com.example.data.SleepLog
import com.example.data.SleepStage
import com.example.ui.theme.LocalVitalityColors
import kotlin.math.roundToInt

@Composable
fun sleepStageColor(stage: SleepStage): Color {
    val vitality = LocalVitalityColors.current
    return when (stage) {
        SleepStage.AWAKE -> vitality.workouts
        SleepStage.REM -> vitality.water
        SleepStage.LIGHT -> vitality.sleep
        SleepStage.DEEP -> vitality.steps
    }
}

@Composable
fun SleepScoreRing(
    score: Int,
    modifier: Modifier = Modifier,
    ringSize: Dp = 122.dp
) {
    val vitality = LocalVitalityColors.current
    val safeScore = score.coerceIn(0, 100)
    var animated by remember { mutableStateOf(false) }
    LaunchedEffect(safeScore) { animated = true }

    val progress by animateFloatAsState(
        targetValue = if (animated) safeScore / 100f else 0f,
        animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing),
        label = "sleep_score_ring"
    )

    val ringColor = when {
        safeScore >= 80 -> vitality.steps
        safeScore >= 65 -> vitality.water
        safeScore >= 50 -> vitality.nutrition
        else -> vitality.workouts
    }
    val ratingLabel = when {
        safeScore >= 85 -> "Optimal"
        safeScore >= 72 -> "Good"
        safeScore >= 55 -> "Fair"
        else -> "Needs Rest"
    }

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 11.dp.toPx()
            val inset = strokePx / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Outer ambient glow
            drawArc(
                color = ringColor.copy(alpha = if (vitality.isDark) 0.18f else 0.14f),
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx + 9.dp.toPx(), cap = StrokeCap.Round)
            )
            // Track
            drawArc(
                color = vitality.ringTrack,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            // Foreground score arc
            drawArc(
                brush = Brush.sweepGradient(
                    0.0f to ringColor,
                    0.5f to vitality.sleep,
                    1.0f to ringColor
                ),
                startAngle = -90f,
                sweepAngle = (360f * progress).coerceAtLeast(6f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$safeScore",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = ratingLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = ringColor
            )
        }
    }
}

@Composable
fun SleepHypnogramChart(
    stages: List<Int>,
    bedtimeLabel: String,
    wakeTimeLabel: String,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 164.dp,
    compact: Boolean = false
) {
    val vitality = LocalVitalityColors.current
    val awakeColor = vitality.workouts
    val remColor = vitality.water
    val lightColor = vitality.sleep
    val deepColor = vitality.steps
    val gridColor = vitality.cardBorder

    val points = remember(stages) {
        if (stages.size >= 2) stages else listOf(3, 1, 0, 1, 2, 1, 3)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!compact) {
                Column(
                    modifier = Modifier
                        .width(46.dp)
                        .fillMaxHeight()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf(
                        "Awake" to awakeColor,
                        "REM" to remColor,
                        "Light" to lightColor,
                        "Deep" to deepColor
                    ).forEach { (label, color) ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = color
                        )
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                val topPad = 14.dp.toPx()
                val bottomPad = 14.dp.toPx()
                val usableHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val stepX = if (points.size > 1) size.width / (points.size - 1).toFloat() else size.width

                fun yForStage(stageCode: Int): Float {
                    // 3 = Awake (top, row 0), 2 = REM (row 1), 1 = Light (row 2), 0 = Deep (bottom, row 3)
                    val row = (3 - stageCode.coerceIn(0, 3)).toFloat()
                    return topPad + (row / 3f) * usableHeight
                }

                // Draw 4 horizontal stage lanes
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                for (stageCode in 0..3) {
                    val y = yForStage(stageCode)
                    drawLine(
                        color = gridColor.copy(alpha = 0.65f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                // Build smooth hypnogram path
                val linePath = Path()
                val fillPath = Path()
                val coords = points.mapIndexed { idx, code ->
                    Offset(idx * stepX, yForStage(code))
                }

                coords.forEachIndexed { idx, pt ->
                    if (idx == 0) {
                        linePath.moveTo(pt.x, pt.y)
                        fillPath.moveTo(pt.x, size.height - bottomPad)
                        fillPath.lineTo(pt.x, pt.y)
                    } else {
                        val prev = coords[idx - 1]
                        val midX = (prev.x + pt.x) / 2f
                        linePath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                        fillPath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                    }
                }
                val lastPt = coords.last()
                fillPath.lineTo(lastPt.x, size.height - bottomPad)
                fillPath.close()

                // Soft nocturnal gradient under curve
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        0.0f to awakeColor.copy(alpha = 0.22f),
                        0.33f to remColor.copy(alpha = 0.24f),
                        0.66f to lightColor.copy(alpha = 0.28f),
                        1.0f to deepColor.copy(alpha = 0.34f),
                        startY = topPad,
                        endY = size.height - bottomPad
                    )
                )

                // Colored glow halo behind main curve
                drawPath(
                    path = linePath,
                    brush = Brush.verticalGradient(
                        0.0f to awakeColor.copy(alpha = 0.35f),
                        0.33f to remColor.copy(alpha = 0.35f),
                        0.66f to lightColor.copy(alpha = 0.35f),
                        1.0f to deepColor.copy(alpha = 0.38f),
                        startY = topPad,
                        endY = size.height - bottomPad
                    ),
                    style = Stroke(
                        width = if (compact) 5.dp.toPx() else 7.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Primary sharp stage line
                drawPath(
                    path = linePath,
                    brush = Brush.verticalGradient(
                        0.0f to awakeColor,
                        0.33f to remColor,
                        0.66f to lightColor,
                        1.0f to deepColor,
                        startY = topPad,
                        endY = size.height - bottomPad
                    ),
                    style = Stroke(
                        width = if (compact) 2.4.dp.toPx() else 3.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Stage transition highlight dots
                val dotStride = (coords.size / 14).coerceAtLeast(1)
                coords.forEachIndexed { idx, pt ->
                    if (idx == 0 || idx == coords.lastIndex || idx % dotStride == 0) {
                        val dotColor = when (points[idx]) {
                            3 -> awakeColor
                            2 -> remColor
                            1 -> lightColor
                            else -> deepColor
                        }
                        drawCircle(
                            color = dotColor,
                            radius = if (compact) 2.5.dp.toPx() else 3.4.dp.toPx(),
                            center = pt
                        )
                    }
                }
            }
        }

        if (!compact) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 46.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = bedtimeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Mid-Night",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = wakeTimeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepReportModalSheet(
    log: SleepLog,
    onDismiss: () -> Unit
) {
    val vitality = LocalVitalityColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val totalMin = log.durationMinutes.coerceAtLeast(1)
    val deepMin = log.deepMinutes ?: (totalMin * 0.22).roundToInt()
    val remMin = log.remMinutes ?: (totalMin * 0.21).roundToInt()
    val awakeMin = log.awakeMinutes ?: (totalMin * 0.08).roundToInt()
    val lightMin = log.lightMinutes ?: (totalMin - deepMin - remMin - awakeMin).coerceAtLeast(0)
    val asleepMin = (totalMin - awakeMin).coerceAtLeast(0)

    val score = log.sleepScore ?: ((log.qualityScore / 5.0) * 92.0).roundToInt().coerceIn(30, 100)
    val efficiency = log.efficiencyPercent ?: ((asleepMin.toDouble() / totalMin) * 100.0).roundToInt().coerceIn(0, 100)
    val fallAsleepMin = log.fallAsleepMinutes ?: 12
    val snoreEvents = log.snoreEvents ?: 0
    val avgDb = log.avgNoiseDb ?: 34
    val peakDb = log.peakNoiseDb ?: 46
    val movementEvents = log.movementEvents ?: 0

    val insights = remember(log, score, efficiency, deepMin, remMin, snoreEvents, avgDb, fallAsleepMin) {
        buildList {
            when {
                efficiency >= 88 -> add("High sleep efficiency ($efficiency%): you spent almost the entire session in continuous rest.")
                efficiency >= 75 -> add("Solid sleep continuity ($efficiency% efficiency) with only brief nocturnal awakenings.")
                else -> add("Rest was fragmented ($efficiency% efficiency). A darker, cooler room can reduce mid-night wakeups.")
            }
            val restorativePct = (((deepMin + remMin).toDouble() / totalMin) * 100.0).roundToInt()
            if (restorativePct >= 38) {
                add("Strong recovery balance: $restorativePct% of your night was Deep & REM restorative sleep.")
            } else {
                add("Deep & REM sleep made up $restorativePct% of the session. Avoiding late screens boosts deep cycles.")
            }
            if (snoreEvents >= 6 || peakDb >= 62) {
                add("Sound spikes detected ($snoreEvents events, peak $peakDb dB). Side-sleeping or ambient white noise may help.")
            } else {
                add("Quiet sleep environment (${avgDb} dB avg) with minimal acoustic disturbances.")
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp)
                .testTag("sleep_report_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Full Sleep Report",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (log.analyzerSession) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = vitality.sleepContainer
                            ) {
                                Text(
                                    text = "Analyzed",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = vitality.sleep,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${DateKeyUtil.formatReadableDate(log.dateKey)} • ${log.bedtimeLabel} → ${log.wakeTimeLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_sleep_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close sleep report"
                    )
                }
            }

            // Hero Score & Key Timing Card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, vitality.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    SleepScoreRing(score = score, ringSize = 118.dp)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Sleep Score",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = DateKeyUtil.formatDuration(asleepMin),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Asleep of ${DateKeyUtil.formatDuration(totalMin)} in bed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = vitality.stepsContainer
                            ) {
                                Text(
                                    text = "$efficiency% Efficiency",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = vitality.steps,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = vitality.sleepContainer
                            ) {
                                Text(
                                    text = log.restfulness().displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = vitality.sleep,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Sleep Stages Hypnogram
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, vitality.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Sleep Stages Timeline",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (log.hypnogram.isNotEmpty()) "Sensor-tracked hypnogram cycles" else "Estimated cycle profile",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.NightsStay,
                            contentDescription = null,
                            tint = vitality.sleep
                        )
                    }

                    SleepHypnogramChart(
                        stages = log.hypnogram,
                        bedtimeLabel = log.bedtimeLabel,
                        wakeTimeLabel = log.wakeTimeLabel,
                        chartHeight = 160.dp
                    )
                }
            }

            // Stage Breakdown Stacked Bar + Legend
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, vitality.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Stage Breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    val stageItems = listOf(
                        Triple("Deep Sleep", deepMin, vitality.steps),
                        Triple("REM Sleep", remMin, vitality.water),
                        Triple("Light Sleep", lightMin, vitality.sleep),
                        Triple("Awake", awakeMin, vitality.workouts)
                    )
                    val sumStage = stageItems.sumOf { it.second }.coerceAtLeast(1)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        stageItems.forEach { (_, mins, color) ->
                            val frac = (mins.toFloat() / sumStage).coerceAtLeast(0.03f)
                            Box(
                                modifier = Modifier
                                    .weight(frac)
                                    .fillMaxHeight()
                                    .background(color)
                            )
                        }
                    }

                    stageItems.forEach { (label, mins, color) ->
                        val pct = ((mins.toDouble() / sumStage) * 100.0).roundToInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${DateKeyUtil.formatDuration(mins)} ($pct%)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 2x2 Acoustic & Motion Telemetry Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SleepTelemetryTile(
                    icon = Icons.Default.AccessTime,
                    label = "Time to Fall Asleep",
                    value = "$fallAsleepMin min",
                    subtext = if (fallAsleepMin <= 20) "Healthy latency" else "Elevated latency",
                    accent = vitality.sleep,
                    container = vitality.sleepContainer,
                    modifier = Modifier.weight(1f)
                )
                SleepTelemetryTile(
                    icon = Icons.Default.RecordVoiceOver,
                    label = "Snore & Sound Events",
                    value = "$snoreEvents",
                    subtext = if (snoreEvents == 0) "Peaceful night" else "Peaks above 54 dB",
                    accent = vitality.nutrition,
                    container = vitality.nutritionContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SleepTelemetryTile(
                    icon = Icons.Default.GraphicEq,
                    label = "Ambient Sound",
                    value = "$avgDb dB",
                    subtext = "Peak $peakDb dB",
                    accent = vitality.water,
                    container = vitality.waterContainer,
                    modifier = Modifier.weight(1f)
                )
                SleepTelemetryTile(
                    icon = Icons.Default.Sensors,
                    label = "Night Movements",
                    value = "$movementEvents",
                    subtext = "Body turns detected",
                    accent = vitality.steps,
                    container = vitality.stepsContainer,
                    modifier = Modifier.weight(1f)
                )
            }

            // Recovery Insights
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, vitality.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = vitality.sleep,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Sleep Recovery Insights",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    insights.forEach { tip ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 7.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(vitality.sleep)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = tip,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!log.notes.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = log.notes,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("done_sleep_report_button")
            ) {
                Text("Done")
            }
        }
    }
}

@Composable
private fun SleepTelemetryTile(
    icon: ImageVector,
    label: String,
    value: String,
    subtext: String,
    accent: Color,
    container: Color,
    modifier: Modifier = Modifier
) {
    val vitality = LocalVitalityColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, vitality.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = container,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
    }
}
