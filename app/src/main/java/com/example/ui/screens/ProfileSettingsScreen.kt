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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode
import com.example.data.UserProfile
import com.example.ui.theme.LocalVitalityColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsScreen(
    profile: UserProfile,
    themeMode: ThemeMode,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSaveProfile: (
        displayName: String,
        stepGoal: Int,
        activeCalorieGoal: Int,
        waterGoalMl: Int,
        nutritionCalorieGoal: Int,
        proteinGoalG: Int,
        carbsGoalG: Int,
        fatGoalG: Int,
        sleepGoalMinutes: Int,
        heightCm: Int,
        weightKg: Double,
        strideLengthCm: Int
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val vitality = LocalVitalityColors.current

    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var stepGoal by remember(profile.stepGoal) { mutableStateOf(profile.stepGoal.toString()) }
    var activeCalGoal by remember(profile.activeCalorieGoal) { mutableStateOf(profile.activeCalorieGoal.toString()) }
    var waterGoal by remember(profile.waterGoalMl) { mutableStateOf(profile.waterGoalMl.toString()) }
    var nutritionCalGoal by remember(profile.nutritionCalorieGoal) { mutableStateOf(profile.nutritionCalorieGoal.toString()) }
    var proteinGoal by remember(profile.proteinGoalG) { mutableStateOf(profile.proteinGoalG.toString()) }
    var carbsGoal by remember(profile.carbsGoalG) { mutableStateOf(profile.carbsGoalG.toString()) }
    var fatGoal by remember(profile.fatGoalG) { mutableStateOf(profile.fatGoalG.toString()) }
    var sleepHours by remember(profile.sleepGoalMinutes) {
        mutableStateOf(String.format(Locale.US, "%.1f", profile.sleepGoalMinutes / 60.0))
    }
    var heightCm by remember(profile.heightCm) { mutableStateOf(profile.heightCm.toString()) }
    var weightKg by remember(profile.weightKg) {
        mutableStateOf(String.format(Locale.US, "%.1f", profile.weightKg))
    }
    var strideCm by remember(profile.strideLengthCm) { mutableStateOf(profile.strideLengthCm.toString()) }

    val previewHeight = heightCm.toIntOrNull()?.coerceIn(80, 260) ?: profile.heightCm
    val previewWeight = weightKg.toDoubleOrNull()?.coerceIn(20.0, 350.0) ?: profile.weightKg
    val previewProfile = profile.copy(heightCm = previewHeight, weightKg = previewWeight)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Profile & Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Account & Cloud Sync Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, vitality.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = vitality.stepsContainer,
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = profile.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "V",
                                style = MaterialTheme.typography.headlineSmall,
                                color = vitality.steps
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName.ifBlank { "VitalPulse Member" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (profile.email.isNotBlank()) {
                            Text(
                                text = profile.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CloudDone,
                                contentDescription = "Cloud sync active",
                                tint = vitality.steps,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Cloud Sync Active",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = vitality.steps
                            )
                        }
                    }
                }
            }
        }

        // Appearance / Theme Switcher
        item {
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
                        text = "Appearance",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Follow your device setting or lock Dark OLED / Light mode.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = themeMode == mode,
                                onClick = { onSelectThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ThemeMode.entries.size
                                ),
                                icon = {
                                    Icon(
                                        imageVector = when (mode) {
                                            ThemeMode.SYSTEM -> Icons.Default.PhoneAndroid
                                            ThemeMode.DARK -> Icons.Default.DarkMode
                                            ThemeMode.LIGHT -> Icons.Default.LightMode
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase(Locale.US)}")
                            ) {
                                Text(mode.label)
                            }
                        }
                    }
                }
            }
        }

        // Body Metrics & BMI Summary
        item {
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
                        Text(
                            text = "Body Metrics & BMI",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = vitality.stepsContainer
                        ) {
                            Text(
                                text = String.format(Locale.US, "BMI %.1f • %s", previewProfile.bmi(), previewProfile.bmiCategory()),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = vitality.steps,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(100) },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = heightCm,
                            onValueChange = { heightCm = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Height (cm)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = weightKg,
                            onValueChange = { weightKg = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                            label = { Text("Weight (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = strideCm,
                            onValueChange = { strideCm = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Stride (cm)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Daily Health Goals Editor
        item {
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
                        text = "Daily Vitality Goals",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = stepGoal,
                            onValueChange = { stepGoal = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = { Text("Steps / day") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("goal_steps_input")
                        )
                        OutlinedTextField(
                            value = activeCalGoal,
                            onValueChange = { activeCalGoal = it.filter { ch -> ch.isDigit() }.take(5) },
                            label = { Text("Active kcal") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = waterGoal,
                            onValueChange = { waterGoal = it.filter { ch -> ch.isDigit() }.take(5) },
                            label = { Text("Water (ml)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sleepHours,
                            onValueChange = { sleepHours = it.filter { ch -> ch.isDigit() || ch == '.' }.take(4) },
                            label = { Text("Sleep (hrs)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = nutritionCalGoal,
                        onValueChange = { nutritionCalGoal = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("Daily Calorie Intake Goal (kcal)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = proteinGoal,
                            onValueChange = { proteinGoal = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Protein (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = carbsGoal,
                            onValueChange = { carbsGoal = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Carbs (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = fatGoal,
                            onValueChange = { fatGoal = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Fat (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    Button(
                        onClick = {
                            val parsedSleepMins = ((sleepHours.toDoubleOrNull() ?: 8.0) * 60.0)
                                .toInt()
                                .coerceIn(180, 960)
                            onSaveProfile(
                                displayName,
                                stepGoal.toIntOrNull() ?: profile.stepGoal,
                                activeCalGoal.toIntOrNull() ?: profile.activeCalorieGoal,
                                waterGoal.toIntOrNull() ?: profile.waterGoalMl,
                                nutritionCalGoal.toIntOrNull() ?: profile.nutritionCalorieGoal,
                                proteinGoal.toIntOrNull() ?: profile.proteinGoalG,
                                carbsGoal.toIntOrNull() ?: profile.carbsGoalG,
                                fatGoal.toIntOrNull() ?: profile.fatGoalG,
                                parsedSleepMins,
                                heightCm.toIntOrNull() ?: profile.heightCm,
                                weightKg.toDoubleOrNull() ?: profile.weightKg,
                                strideCm.toIntOrNull() ?: profile.strideLengthCm
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_profile_goals_button")
                    ) {
                        Text("Save Goals & Metrics")
                    }
                }
            }
        }

        // Sign Out Action
        item {
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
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
                    modifier = Modifier.testTag("profile_developer_credit")
                )
            }
        }
    }
}
