package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.DayChipItem
import com.example.ui.theme.LocalVitalityColors
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun DateRibbon(
    days: List<DayChipItem>,
    selectedDateKey: String,
    onSelectDate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val vitality = LocalVitalityColors.current
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        items(days, key = { it.dateKey }) { day ->
            val selected = day.dateKey == selectedDateKey
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else vitality.cardBorder
                ),
                modifier = Modifier
                    .width(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectDate(day.dateKey) }
                    .testTag("date_chip_${day.dateKey}")
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = day.dayOfWeekShort.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = day.dayOfMonth,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (day.isToday) {
                        Spacer(Modifier.height(3.dp))
                        Surface(
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else vitality.steps,
                            modifier = Modifier.size(5.dp)
                        ) {}
                    }
                }
            }
        }
    }
}

@Composable
fun VitalityRingsHero(
    steps: Int,
    stepGoal: Int,
    activeCalories: Int,
    activeCalorieGoal: Int,
    waterMl: Int,
    waterGoalMl: Int,
    vitalityScore: Int,
    modifier: Modifier = Modifier
) {
    val vitality = LocalVitalityColors.current
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    val stepProgress by animateFloatAsState(
        targetValue = (steps.toFloat() / stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "steps_ring"
    )
    val calProgress by animateFloatAsState(
        targetValue = (activeCalories.toFloat() / activeCalorieGoal.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "calories_ring"
    )
    val waterProgress by animateFloatAsState(
        targetValue = (waterMl.toFloat() / waterGoalMl.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "water_ring"
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, vitality.cardBorder),
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(238.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val minDim = size.minDimension
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val strokeWidth = minDim * 0.068f
                    val gap = minDim * 0.025f

                    // Ambient vitality radial halo behind rings
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                vitality.steps.copy(alpha = if (vitality.isDark) 0.16f else 0.10f),
                                vitality.water.copy(alpha = if (vitality.isDark) 0.07f else 0.04f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = minDim * 0.54f
                        ),
                        center = center,
                        radius = minDim * 0.54f
                    )

                    val outerRadius = (minDim / 2f) - strokeWidth
                    val midRadius = outerRadius - strokeWidth - gap
                    val innerRadius = midRadius - strokeWidth - gap

                    fun drawGlowingRing(radius: Float, progress: Float, color: Color) {
                        val topLeft = Offset(center.x - radius, center.y - radius)
                        val arcSize = Size(radius * 2f, radius * 2f)
                        // Subtle track
                        drawArc(
                            color = vitality.ringTrack,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        val sweep = (progress * 360f).coerceAtLeast(if (progress > 0f) 6f else 0f)
                        if (sweep > 0f) {
                            // Outer glow halo
                            drawArc(
                                color = color.copy(alpha = if (vitality.isDark) 0.24f else 0.16f),
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth * 1.65f, cap = StrokeCap.Round)
                            )
                            // Crisp vibrant foreground arc
                            drawArc(
                                brush = Brush.sweepGradient(
                                    0f to color.copy(alpha = 0.78f),
                                    0.5f to color,
                                    1f to color
                                ),
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                    }

                    drawGlowingRing(outerRadius, stepProgress, vitality.steps)
                    drawGlowingRing(midRadius, calProgress, vitality.workouts)
                    drawGlowingRing(innerRadius, waterProgress, vitality.water)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = numberFmt.format(steps),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "STEPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = vitality.stepsContainer
                    ) {
                        Text(
                            text = "Vitality $vitalityScore%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = vitality.steps,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RingLegendStat(
                    label = "Steps",
                    value = "${numberFmt.format(steps)}",
                    goal = "/ ${numberFmt.format(stepGoal)}",
                    accent = vitality.steps
                )
                RingLegendStat(
                    label = "Active",
                    value = "$activeCalories",
                    goal = "/ $activeCalorieGoal kcal",
                    accent = vitality.workouts
                )
                RingLegendStat(
                    label = "Water",
                    value = "${waterMl}",
                    goal = "/ $waterGoalMl ml",
                    accent = vitality.water
                )
            }
        }
    }
}

@Composable
private fun RingLegendStat(
    label: String,
    value: String,
    goal: String,
    accent: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = accent,
                modifier = Modifier.size(8.dp)
            ) {}
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = goal,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

data class WeeklyBarPoint(
    val label: String,
    val value: Float,
    val formattedValue: String,
    val isHighlighted: Boolean = false
)

@Composable
fun WeeklyBarChartCard(
    title: String,
    subtitle: String,
    points: List<WeeklyBarPoint>,
    goalValue: Float,
    goalLabel: String,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val vitality = LocalVitalityColors.current
    var selectedIdx by remember(points) {
        mutableIntStateOf(
            points.indexOfLast { it.isHighlighted }.takeIf { it >= 0 } ?: (points.lastIndex.coerceAtLeast(0))
        )
    }

    val maxValue = remember(points, goalValue) {
        maxOf(goalValue * 1.15f, (points.maxOfOrNull { it.value } ?: 0f) * 1.15f, 1f)
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, vitality.cardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val activePoint = points.getOrNull(selectedIdx)
                if (activePoint != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = barColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${activePoint.label}: ${activePoint.formattedValue}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = barColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val goalY = size.height * (1f - (goalValue / maxValue).coerceIn(0f, 1f))
                    drawLine(
                        color = barColor.copy(alpha = 0.45f),
                        start = Offset(0f, goalY),
                        end = Offset(size.width, goalY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )

                    if (points.isNotEmpty()) {
                        val slotWidth = size.width / points.size
                        val barWidth = (slotWidth * 0.46f).coerceIn(14f, 44f)
                        points.forEachIndexed { idx, pt ->
                            val ratio = (pt.value / maxValue).coerceIn(0f, 1f)
                            val barHeight = (size.height * ratio).coerceAtLeast(if (pt.value > 0f) 8f else 4f)
                            val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                            val top = size.height - barHeight
                            val isSelected = idx == selectedIdx
                            drawRoundRect(
                                brush = if (isSelected) {
                                    Brush.verticalGradient(
                                        listOf(barColor, barColor.copy(alpha = 0.65f))
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        listOf(barColor.copy(alpha = 0.48f), barColor.copy(alpha = 0.25f))
                                    )
                                },
                                topLeft = Offset(left, top),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                points.forEachIndexed { idx, pt ->
                    val isSelected = idx == selectedIdx
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedIdx = idx }
                            .padding(vertical = 6.dp)
                    ) {
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) barColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = "Dashed line: $goalLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun HydrationWaveGauge(
    progress: Float,
    waterMl: Int,
    goalMl: Int,
    modifier: Modifier = Modifier
) {
    val vitality = LocalVitalityColors.current
    val animatedFill by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "water_fill"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "wave")
    val wavePhaseState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val percent = (progress * 100f).toInt().coerceAtLeast(0)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(144.dp)
            .clip(CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val phase = wavePhaseState.value

            // Vessel background
            drawCircle(color = vitality.waterContainer.copy(alpha = 0.55f))

            if (animatedFill > 0.01f) {
                val baseY = h * (1f - animatedFill)
                val amplitude = h * 0.045f

                val backPath = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, baseY)
                    var x = 0f
                    while (x <= w) {
                        val y = baseY + amplitude * sin((x / w) * 2.2f * PI + phase + 1.4f).toFloat()
                        lineTo(x, y)
                        x += 6f
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(backPath, color = vitality.water.copy(alpha = 0.35f))

                val frontPath = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, baseY)
                    var x = 0f
                    while (x <= w) {
                        val y = baseY + amplitude * sin((x / w) * 2.2f * PI + phase).toFloat()
                        lineTo(x, y)
                        x += 6f
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    frontPath,
                    brush = Brush.verticalGradient(
                        listOf(vitality.water.copy(alpha = 0.85f), vitality.water)
                    )
                )
            }

            // Crisp ring border
            drawCircle(
                color = vitality.water.copy(alpha = 0.65f),
                style = Stroke(width = 6f)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = if (animatedFill > 0.52f) Color.White else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${waterMl} / ${goalMl} ml",
                style = MaterialTheme.typography.labelSmall,
                color = if (animatedFill > 0.42f) {
                    Color.White.copy(alpha = 0.9f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
