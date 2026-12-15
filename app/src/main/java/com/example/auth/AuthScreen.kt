package com.example.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.theme.LocalVitalityColors
import kotlinx.coroutines.delay

private data class WelcomePromptSlide(
    val headline: String,
    val tag: String,
    val icon: ImageVector,
    val colorSelector: @Composable () -> Color
)

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val vitality = LocalVitalityColors.current

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val slides = remember {
        listOf(
            WelcomePromptSlide(
                headline = "Track every step\nyou take today",
                tag = "Live Steps & Distance",
                icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                colorSelector = { LocalVitalityColors.current.steps }
            ),
            WelcomePromptSlide(
                headline = "Time workouts &\nactive calorie burn",
                tag = "Workouts & Activity",
                icon = Icons.Default.FitnessCenter,
                colorSelector = { LocalVitalityColors.current.workouts }
            ),
            WelcomePromptSlide(
                headline = "Stay hydrated &\nhit daily goals",
                tag = "Hydration Wave",
                icon = Icons.Default.WaterDrop,
                colorSelector = { LocalVitalityColors.current.water }
            ),
            WelcomePromptSlide(
                headline = "Log meals, calories\nand daily macros",
                tag = "Nutrition Tracker",
                icon = Icons.Default.Restaurant,
                colorSelector = { LocalVitalityColors.current.nutrition }
            ),
            WelcomePromptSlide(
                headline = "Sleep deeper &\nrecover stronger",
                tag = "Sleep & Recovery",
                icon = Icons.Default.Bedtime,
                colorSelector = { LocalVitalityColors.current.sleep }
            )
        )
    }

    var activeSlideIndex by remember { mutableIntStateOf(0) }
    var typedLength by remember { mutableIntStateOf(0) }

    val activeSlide = slides[activeSlideIndex]
    val targetAccent = activeSlide.colorSelector()
    val animatedAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "accent_color"
    )

    // ChatGPT-style typewriter rotation loop
    LaunchedEffect(slides) {
        while (true) {
            val phrase = slides[activeSlideIndex].headline
            typedLength = 0
            for (i in 1..phrase.length) {
                typedLength = i
                delay(38L)
            }
            delay(2000L)
            for (i in phrase.length - 1 downTo 0) {
                typedLength = i
                delay(18L)
            }
            delay(180L)
            activeSlideIndex = (activeSlideIndex + 1) % slides.size
        }
    }

    // Silent auto sign-in check deferred briefly so initial MainActivity window sync completes first
    LaunchedEffect(Unit) {
        delay(350L)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    val displayedText = activeSlide.headline.take(typedLength)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Atmospheric breathing color aura isolated to draw phase (zero parent recompositions)
        BreathingWelcomeAura(
            accent = animatedAccent,
            secondary = vitality.sleep,
            isDark = vitality.isDark
        )

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top & Center ChatGPT-Style Immersive Showcase
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .statusBarsPadding()
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Brand emblem + wordmark
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    border = BorderStroke(1.5.dp, animatedAccent.copy(alpha = 0.55f)),
                    tonalElevation = 6.dp,
                    modifier = Modifier.size(72.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_vitalpulse_icon_1797344646652),
                        contentDescription = "VitalPulse logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "VitalPulse",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(Modifier.height(26.dp))

                // Active category tag pill
                Surface(
                    shape = RoundedCornerShape(50),
                    color = animatedAccent.copy(alpha = if (vitality.isDark) 0.18f else 0.12f),
                    border = BorderStroke(1.dp, animatedAccent.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = activeSlide.icon,
                            contentDescription = null,
                            tint = animatedAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = activeSlide.tag,
                            style = MaterialTheme.typography.labelLarge,
                            color = animatedAccent
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                // ChatGPT-style animated typewriter headline + pulsing vitality orb cursor (fixed size, draw-phase pulse)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = displayedText.ifEmpty { " " },
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.width(6.dp))
                        PulsingVitalityDot(accent = animatedAccent)
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Concise explanation of what the app does
                Text(
                    text = "Your all-in-one daily health companion for live steps, workouts, hydration, nutrition, and sleep — synced securely across your devices.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 360.dp)
                )

                Spacer(Modifier.height(20.dp))

                // Slide indicator dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    slides.forEachIndexed { idx, _ ->
                        val isSelected = idx == activeSlideIndex
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) animatedAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (isSelected) 22.dp else 6.dp)
                        ) {}
                    }
                }
            }

            // Bottom-Docked ChatGPT-Style Rounded Sign-In Sheet
            Surface(
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, vitality.cardBorder),
                tonalElevation = 8.dp,
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Subtle handle indicator
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                    ) {}

                    Spacer(Modifier.height(18.dp))

                    if (errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp)
                        ) {
                            Text(
                                text = errorMessage ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // ChatGPT-style sleek pill Continue with Google button
                    val buttonBg = if (vitality.isDark) Color.White else Color(0xFF0E1729)
                    val buttonFg = if (vitality.isDark) Color(0xFF0E1729) else Color.White

                    Button(
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = buttonBg,
                            contentColor = buttonFg,
                            disabledContainerColor = buttonBg.copy(alpha = 0.65f),
                            disabledContentColor = buttonFg.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = buttonFg,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Signing in...",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            GoogleGMark(modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Continue with Google",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = vitality.steps,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Private cloud sync • Your health data stays yours",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = vitality.cardBorder.copy(alpha = 0.6f))
                    Spacer(Modifier.height(12.dp))

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, vitality.cardBorder)
                    ) {
                        Text(
                            text = "Developed by Akshit Karna",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("sign_in_developer_credit")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BreathingWelcomeAura(
    accent: Color,
    secondary: Color,
    isDark: Boolean
) {
    val transition = rememberInfiniteTransition(label = "aura")
    val driftState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_drift"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val drift = driftState.value
        val primaryCenter = Offset(
            x = w * (0.28f + 0.14f * drift),
            y = h * (0.22f + 0.05f * drift)
        )
        val secondaryCenter = Offset(
            x = w * (0.78f - 0.10f * drift),
            y = h * (0.44f - 0.04f * drift)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = if (isDark) 0.28f else 0.16f),
                    Color.Transparent
                ),
                center = primaryCenter,
                radius = w * 0.82f
            ),
            center = primaryCenter,
            radius = w * 0.82f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondary.copy(alpha = if (isDark) 0.16f else 0.09f),
                    Color.Transparent
                ),
                center = secondaryCenter,
                radius = w * 0.70f
            ),
            center = secondaryCenter,
            radius = w * 0.70f
        )
    }
}

@Composable
private fun PulsingVitalityDot(
    accent: Color
) {
    val transition = rememberInfiniteTransition(label = "dot_pulse")
    val scaleState = transition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_scale"
    )

    Canvas(modifier = Modifier.size(18.dp)) {
        val scale = scaleState.value
        drawCircle(
            color = accent.copy(alpha = 0.28f),
            radius = (size.minDimension / 2f) * scale
        )
        drawCircle(
            color = accent,
            radius = (size.minDimension / 3.2f) * scale
        )
    }
}

@Composable
private fun GoogleGMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.19f
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)

        // Blue arc (right + bottom-right)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -10f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Green arc (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 60f,
            sweepAngle = 92f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Yellow arc (left)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 150f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Red arc (top)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 218f,
            sweepAngle = 102f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Horizontal blue bar of the G
        val centerY = size.height / 2f
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.50f, centerY),
            end = Offset(size.width - inset, centerY),
            strokeWidth = stroke,
            cap = StrokeCap.Butt
        )
    }
}
