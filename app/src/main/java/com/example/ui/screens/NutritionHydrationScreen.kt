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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DinnerDining
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.LunchDining
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DateKeyUtil
import com.example.data.DefaultMealPresets
import com.example.data.MealEntry
import com.example.data.MealType
import com.example.data.QuickMealPreset
import com.example.ui.HealthSnapshot
import com.example.ui.components.HydrationWaveGauge
import com.example.ui.theme.LocalVitalityColors
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NutritionHydrationScreen(
    snapshot: HealthSnapshot,
    selectedDateKey: String,
    onAdjustWater: (Int) -> Unit,
    onLogPresetMeal: (QuickMealPreset) -> Unit,
    onLogCustomMeal: (MealType, String, Int, Int, Int, Int) -> Unit,
    onDeleteMeal: (String) -> Unit
) {
    val vitality = LocalVitalityColors.current
    val numFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    var showMealSheet by remember { mutableStateOf(false) }

    val summary = snapshot.summaryFor(selectedDateKey)
    val mealsToday = snapshot.mealsFor(selectedDateKey)
    val caloriesConsumed = snapshot.caloriesConsumedFor(selectedDateKey)
    val calorieGoal = snapshot.profile.nutritionCalorieGoal
    val remaining = (calorieGoal - caloriesConsumed).coerceAtLeast(0)
    val proteinG = snapshot.proteinFor(selectedDateKey)
    val carbsG = snapshot.carbsFor(selectedDateKey)
    val fatG = snapshot.fatFor(selectedDateKey)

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
                        text = "Nutrition & Hydration",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = DateKeyUtil.formatReadableDate(selectedDateKey),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showMealSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("open_log_meal_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Meal")
                }
            }
        }

        // Hydration Wave Tracker Card
        item {
            val waterProgress = (summary.waterMl.toFloat() / snapshot.profile.waterGoalMl.coerceAtLeast(1))
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, vitality.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.WaterDrop,
                                contentDescription = "Hydration tracker",
                                tint = vitality.water,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Daily Hydration",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (summary.waterMl > 0) {
                            IconButton(
                                onClick = { onAdjustWater(-250) },
                                modifier = Modifier.testTag("water_undo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = "Undo 250 ml",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    HydrationWaveGauge(
                        progress = waterProgress,
                        waterMl = summary.waterMl,
                        goalMl = snapshot.profile.waterGoalMl
                    )

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(150, 250, 500).forEach { amount ->
                            FilledTonalButton(
                                onClick = { onAdjustWater(amount) },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hydration_add_${amount}_button")
                            ) {
                                Text("+$amount ml", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // Calorie & Macro Summary Card
        item {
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
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = "Calorie Intake",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = numFmt.format(caloriesConsumed),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = vitality.nutrition
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "/ ${numFmt.format(calorieGoal)} kcal",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = vitality.nutritionContainer
                        ) {
                            Text(
                                text = "${numFmt.format(remaining)} left",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = vitality.nutrition,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    LinearProgressIndicator(
                        progress = { (caloriesConsumed.toFloat() / calorieGoal.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        color = vitality.nutrition,
                        trackColor = vitality.ringTrack,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                    )

                    Spacer(Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MacroBarColumn(
                            label = "Protein",
                            currentG = proteinG,
                            goalG = snapshot.profile.proteinGoalG,
                            color = vitality.steps,
                            modifier = Modifier.weight(1f)
                        )
                        MacroBarColumn(
                            label = "Carbs",
                            currentG = carbsG,
                            goalG = snapshot.profile.carbsGoalG,
                            color = vitality.water,
                            modifier = Modifier.weight(1f)
                        )
                        MacroBarColumn(
                            label = "Fat",
                            currentG = fatG,
                            goalG = snapshot.profile.fatGoalG,
                            color = vitality.workouts,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Quick-add meal presets
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Quick-Add Meals",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(DefaultMealPresets) { preset ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, vitality.cardBorder),
                            modifier = Modifier.width(190.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = preset.mealType.displayName.uppercase(Locale.US),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = vitality.nutrition
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${preset.calories} kcal • P${preset.proteinG} C${preset.carbsG} F${preset.fatG}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { onLogPresetMeal(preset) },
                                    contentPadding = PaddingValues(vertical = 6.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Quick Add", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Meals logged today
        item {
            Text(
                text = "Logged Meals (${mealsToday.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (mealsToday.isEmpty()) {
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
                            imageVector = Icons.Default.Restaurant,
                            contentDescription = null,
                            tint = vitality.nutrition.copy(alpha = 0.7f),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "No meals logged yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Use a quick-add meal above or tap + Meal to enter your own macros.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(mealsToday, key = { it.id }) { meal ->
                MealRowCard(
                    meal = meal,
                    onDelete = { onDeleteMeal(meal.id) }
                )
            }
        }
    }

    if (showMealSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMealSheet = false },
            sheetState = sheetState
        ) {
            LogMealSheetContent(
                onSave = { type, name, cal, p, c, f ->
                    onLogCustomMeal(type, name, cal, p, c, f)
                    showMealSheet = false
                }
            )
        }
    }
}

@Composable
private fun MacroBarColumn(
    label: String,
    currentG: Int,
    goalG: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    val vitality = LocalVitalityColors.current
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "${currentG}g / ${goalG}g",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { (currentG.toFloat() / goalG.coerceAtLeast(1)).coerceIn(0f, 1f) },
            color = color,
            trackColor = vitality.ringTrack,
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
        )
    }
}

@Composable
private fun MealRowCard(
    meal: MealEntry,
    onDelete: () -> Unit
) {
    val vitality = LocalVitalityColors.current
    val category = meal.category()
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
                color = vitality.nutritionContainer,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = mealIcon(category),
                        contentDescription = category.displayName,
                        tint = vitality.nutrition,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = meal.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${category.displayName} • P ${meal.proteinG}g • C ${meal.carbsG}g • F ${meal.fatG}g",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "${meal.calories} kcal",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = vitality.nutrition
            )
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete meal",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LogMealSheetContent(
    onSave: (MealType, String, Int, Int, Int, Int) -> Unit
) {
    var mealType by remember { mutableStateOf(MealType.LUNCH) }
    var name by remember { mutableStateOf("") }
    var caloriesText by remember { mutableStateOf("450") }
    var proteinText by remember { mutableStateOf("30") }
    var carbsText by remember { mutableStateOf("45") }
    var fatText by remember { mutableStateOf("14") }

    val calories = caloriesText.toIntOrNull()
    val protein = proteinText.toIntOrNull() ?: 0
    val carbs = carbsText.toIntOrNull() ?: 0
    val fat = fatText.toIntOrNull() ?: 0
    val isValid = name.trim().isNotEmpty() && calories != null && calories in 0..10000

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Log Meal",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MealType.entries) { type ->
                FilterChip(
                    selected = mealType == type,
                    onClick = { mealType = type },
                    label = { Text(type.displayName) }
                )
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(80) },
            label = { Text("Meal Name") },
            placeholder = { Text("e.g., Grilled Chicken Salad") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("meal_name_input")
        )

        OutlinedTextField(
            value = caloriesText,
            onValueChange = { caloriesText = it.filter { ch -> ch.isDigit() }.take(5) },
            label = { Text("Calories (kcal)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("meal_calories_input")
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = proteinText,
                onValueChange = { proteinText = it.filter { ch -> ch.isDigit() }.take(3) },
                label = { Text("Protein (g)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = carbsText,
                onValueChange = { carbsText = it.filter { ch -> ch.isDigit() }.take(4) },
                label = { Text("Carbs (g)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = fatText,
                onValueChange = { fatText = it.filter { ch -> ch.isDigit() }.take(3) },
                label = { Text("Fat (g)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Button(
            onClick = {
                if (isValid) {
                    onSave(mealType, name.trim(), calories!!, protein, carbs, fat)
                }
            },
            enabled = isValid,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_meal_button")
        ) {
            Text("Save Meal")
        }
    }
}

private fun mealIcon(type: MealType): ImageVector = when (type) {
    MealType.BREAKFAST -> Icons.Default.BakeryDining
    MealType.LUNCH -> Icons.Default.LunchDining
    MealType.DINNER -> Icons.Default.DinnerDining
    MealType.SNACK -> Icons.Default.Fastfood
}
