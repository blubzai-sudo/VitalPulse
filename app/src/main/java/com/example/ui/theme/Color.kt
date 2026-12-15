package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// --- Dark Mode OLED Obsidian Surface Palette ---
val DarkBackground = Color(0xFF080C14)
val DarkSurface = Color(0xFF101724)
val DarkSurfaceVariant = Color(0xFF192336)
val DarkSurfaceContainerHigh = Color(0xFF212E45)
val DarkOnBackground = Color(0xFFF4F7FC)
val DarkOnSurface = Color(0xFFF1F5FD)
val DarkOnSurfaceVariant = Color(0xFF94A3BD)
val DarkOutline = Color(0xFF28354D)
val DarkOutlineVariant = Color(0xFF1D283B)

// --- Light Mode Luminous Alabaster Surface Palette ---
val LightBackground = Color(0xFFF3F6FB)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFE8EFF8)
val LightSurfaceContainerHigh = Color(0xFFDCE6F4)
val LightOnBackground = Color(0xFF0E1729)
val LightOnSurface = Color(0xFF111B2E)
val LightOnSurfaceVariant = Color(0xFF53637E)
val LightOutline = Color(0xFFCBD6E6)
val LightOutlineVariant = Color(0xFFE0E8F2)

// --- Vitality Semantic Pillar Accents (Dark Mode — Neon Luminous) ---
val DarkEmerald = Color(0xFF00E5A3)
val DarkEmeraldContainer = Color(0xFF06382B)
val DarkCoral = Color(0xFFFF5E7E)
val DarkCoralContainer = Color(0xFF421523)
val DarkAzure = Color(0xFF29B6F6)
val DarkAzureContainer = Color(0xFF0B3047)
val DarkViolet = Color(0xFFA78BFA)
val DarkVioletContainer = Color(0xFF2B1F4D)
val DarkAmber = Color(0xFFFFB74D)
val DarkAmberContainer = Color(0xFF422C0A)

// --- Vitality Semantic Pillar Accents (Light Mode — High Contrast Jewel) ---
val LightEmerald = Color(0xFF009B6D)
val LightEmeraldContainer = Color(0xFFD6F7EC)
val LightCoral = Color(0xFFD93658)
val LightCoralContainer = Color(0xFFFFE1E7)
val LightAzure = Color(0xFF0277BD)
val LightAzureContainer = Color(0xFFD9F1FC)
val LightViolet = Color(0xFF6D4AFF)
val LightVioletContainer = Color(0xFFEBE4FF)
val LightAmber = Color(0xFFD97706)
val LightAmberContainer = Color(0xFFFFF0D4)

@Immutable
data class VitalityColors(
    val steps: Color,
    val stepsContainer: Color,
    val workouts: Color,
    val workoutsContainer: Color,
    val water: Color,
    val waterContainer: Color,
    val sleep: Color,
    val sleepContainer: Color,
    val nutrition: Color,
    val nutritionContainer: Color,
    val cardBorder: Color,
    val ringTrack: Color,
    val heroGlowStart: Color,
    val heroGlowEnd: Color,
    val isDark: Boolean
)

val DarkVitalityColors = VitalityColors(
    steps = DarkEmerald,
    stepsContainer = DarkEmeraldContainer,
    workouts = DarkCoral,
    workoutsContainer = DarkCoralContainer,
    water = DarkAzure,
    waterContainer = DarkAzureContainer,
    sleep = DarkViolet,
    sleepContainer = DarkVioletContainer,
    nutrition = DarkAmber,
    nutritionContainer = DarkAmberContainer,
    cardBorder = Color(0xFF22304A),
    ringTrack = Color(0xFF1B263B),
    heroGlowStart = Color(0xFF0E1D33),
    heroGlowEnd = Color(0xFF080C14),
    isDark = true
)

val LightVitalityColors = VitalityColors(
    steps = LightEmerald,
    stepsContainer = LightEmeraldContainer,
    workouts = LightCoral,
    workoutsContainer = LightCoralContainer,
    water = LightAzure,
    waterContainer = LightAzureContainer,
    sleep = LightViolet,
    sleepContainer = LightVioletContainer,
    nutrition = LightAmber,
    nutritionContainer = LightAmberContainer,
    cardBorder = Color(0xFFDCE5F2),
    ringTrack = Color(0xFFE3EBF6),
    heroGlowStart = Color(0xFFE7F5F2),
    heroGlowEnd = Color(0xFFF3F6FB),
    isDark = false
)

val LocalVitalityColors = staticCompositionLocalOf { DarkVitalityColors }
