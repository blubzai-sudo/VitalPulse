package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class WorkoutType(
    val displayName: String,
    val metValue: Double,
    val tracksDistance: Boolean
) {
    RUNNING("Running", 9.8, true),
    WALKING("Walking", 3.8, true),
    CYCLING("Cycling", 7.5, true),
    STRENGTH("Strength", 5.0, false),
    HIIT("HIIT", 8.5, false),
    YOGA("Yoga", 3.0, false),
    SWIMMING("Swimming", 7.0, true);

    companion object {
        fun fromRaw(raw: String?): WorkoutType =
            entries.firstOrNull { it.name == raw } ?: WALKING
    }
}

enum class MealType(val displayName: String) {
    BREAKFAST("Breakfast"),
    LUNCH("Lunch"),
    DINNER("Dinner"),
    SNACK("Snack");

    companion object {
        fun fromRaw(raw: String?): MealType =
            entries.firstOrNull { it.name == raw } ?: SNACK
    }
}

enum class RestfulnessTag(val displayName: String) {
    DEEP("Deep"),
    RESTED("Rested"),
    FAIR("Fair"),
    INTERRUPTED("Interrupted");

    companion object {
        fun fromRaw(raw: String?): RestfulnessTag =
            entries.firstOrNull { it.name == raw } ?: RESTED
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val stepGoal: Int = 10000,
    val activeCalorieGoal: Int = 500,
    val waterGoalMl: Int = 2500,
    val nutritionCalorieGoal: Int = 2100,
    val proteinGoalG: Int = 130,
    val carbsGoalG: Int = 240,
    val fatGoalG: Int = 65,
    val sleepGoalMinutes: Int = 480,
    val heightCm: Int = 172,
    val weightKg: Double = 68.0,
    val strideLengthCm: Int = 74,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun bmi(): Double {
        val meters = heightCm / 100.0
        return if (meters > 0.0) weightKg / (meters * meters) else 0.0
    }

    fun bmiCategory(): String {
        val value = bmi()
        return when {
            value < 18.5 -> "Underweight"
            value < 25.0 -> "Healthy"
            value < 30.0 -> "Overweight"
            else -> "Elevated"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class DailySummary(
    val userId: String = "",
    val dateKey: String = "",
    val sensorSteps: Int = 0,
    val manualSteps: Int = 0,
    val waterMl: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalSteps: Int
        get() = (sensorSteps + manualSteps).coerceAtLeast(0)
}

@Keep
@IgnoreExtraProperties
data class WorkoutEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val type: String = WorkoutType.WALKING.name,
    val title: String = "",
    val durationMinutes: Int = 0,
    val caloriesBurned: Int = 0,
    val distanceKm: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun workoutType(): WorkoutType = WorkoutType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class MealEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val mealType: String = MealType.BREAKFAST.name,
    val name: String = "",
    val calories: Int = 0,
    val proteinG: Int = 0,
    val carbsG: Int = 0,
    val fatG: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun category(): MealType = MealType.fromRaw(mealType)
}

enum class SleepStage(val code: Int, val label: String) {
    DEEP(0, "Deep"),
    LIGHT(1, "Light"),
    REM(2, "REM"),
    AWAKE(3, "Awake");

    companion object {
        fun fromCode(code: Int): SleepStage =
            entries.firstOrNull { it.code == code } ?: LIGHT
    }
}

@Keep
@IgnoreExtraProperties
data class SleepLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val bedtimeLabel: String = "23:00",
    val wakeTimeLabel: String = "07:00",
    val durationMinutes: Int = 480,
    val qualityScore: Int = 4,
    val restfulnessTag: String = RestfulnessTag.RESTED.name,
    val notes: String? = null,
    val analyzerSession: Boolean = false,
    val sleepScore: Int? = null,
    val efficiencyPercent: Int? = null,
    val fallAsleepMinutes: Int? = null,
    val awakeMinutes: Int? = null,
    val remMinutes: Int? = null,
    val lightMinutes: Int? = null,
    val deepMinutes: Int? = null,
    val snoreEvents: Int? = null,
    val avgNoiseDb: Int? = null,
    val peakNoiseDb: Int? = null,
    val movementEvents: Int? = null,
    val hypnogram: List<Int> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun restfulness(): RestfulnessTag = RestfulnessTag.fromRaw(restfulnessTag)

    fun hasDetailedReport(): Boolean = analyzerSession || sleepScore != null || hypnogram.isNotEmpty()
}

data class QuickMealPreset(
    val name: String,
    val mealType: MealType,
    val calories: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int
)

val DefaultMealPresets = listOf(
    QuickMealPreset("Greek Yogurt Berry Bowl", MealType.BREAKFAST, 340, 24, 42, 8),
    QuickMealPreset("Avocado Egg Toast", MealType.BREAKFAST, 430, 18, 36, 24),
    QuickMealPreset("Grilled Chicken Quinoa Bowl", MealType.LUNCH, 580, 44, 52, 18),
    QuickMealPreset("Salmon & Greens Salad", MealType.DINNER, 620, 42, 24, 34),
    QuickMealPreset("Protein Smoothie", MealType.SNACK, 260, 28, 26, 4),
    QuickMealPreset("Almonds & Apple", MealType.SNACK, 210, 6, 24, 11)
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DayChipItem(
    val dateKey: String,
    val dayOfWeekShort: String,
    val dayOfMonth: String,
    val isToday: Boolean
)

object DateKeyUtil {
    private fun formatter(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayKey(): String = formatter().format(Calendar.getInstance().time)

    fun lastNDays(days: Int = 7): List<DayChipItem> {
        val fmt = formatter()
        val dowFmt = SimpleDateFormat("EEE", Locale.US)
        val domFmt = SimpleDateFormat("d", Locale.US)
        val today = todayKey()
        return (days - 1 downTo 0).map { offset ->
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            val key = fmt.format(cal.time)
            DayChipItem(
                dateKey = key,
                dayOfWeekShort = dowFmt.format(cal.time),
                dayOfMonth = domFmt.format(cal.time),
                isToday = key == today
            )
        }
    }

    fun formatReadableDate(dateKey: String): String {
        return try {
            val parsed = formatter().parse(dateKey) ?: return dateKey
            SimpleDateFormat("EEEE, MMM d", Locale.US).format(parsed)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatDuration(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun estimateWalkingCalories(steps: Int, weightKg: Double): Int {
        // Approx 0.04 kcal per step scaled gently by weight vs 70kg baseline
        val factor = (weightKg / 70.0).coerceIn(0.6, 1.8)
        return (steps * 0.04 * factor).roundToInt()
    }

    fun estimateDistanceKm(steps: Int, strideLengthCm: Int): Double {
        return (steps.toDouble() * strideLengthCm.toDouble()) / 100_000.0
    }

    fun estimateWorkoutCalories(type: WorkoutType, durationSeconds: Int, weightKg: Double): Int {
        val hours = durationSeconds / 3600.0
        return (type.metValue * weightKg * hours).roundToInt()
    }
}
