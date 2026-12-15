package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.HealthFirestoreRepository
import com.example.data.PreferencesRepository
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.sensor.StepSensorManager
import com.example.ui.components.SleepReportModalSheet
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.NutritionHydrationScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.SleepScreen
import com.example.ui.screens.TodayDashboardScreen
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_TODAY = "today"
const val ROUTE_ACTIVITY = "activity"
const val ROUTE_NUTRITION = "nutrition"
const val ROUTE_SLEEP = "sleep"
const val ROUTE_PROFILE = "profile"

private data class VitalDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val VitalDestinations = listOf(
    VitalDestination(ROUTE_TODAY, "Today", Icons.Filled.Home, Icons.Outlined.Home),
    VitalDestination(ROUTE_ACTIVITY, "Activity", Icons.Filled.FitnessCenter, Icons.Outlined.FitnessCenter),
    VitalDestination(ROUTE_NUTRITION, "Nutrition", Icons.Filled.Restaurant, Icons.Outlined.Restaurant),
    VitalDestination(ROUTE_SLEEP, "Sleep", Icons.Filled.Bedtime, Icons.Outlined.Bedtime),
    VitalDestination(ROUTE_PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person)
)

@Composable
fun VitalPulseApp(
    currentUserId: String,
    themeMode: ThemeMode,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSignOut: () -> Unit
) {
    val healthViewModel: HealthViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                HealthViewModel(
                    repository = HealthFirestoreRepository(db),
                    preferencesRepository = PreferencesRepository(app),
                    stepSensorManager = StepSensorManager(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val healthState by healthViewModel.healthState.collectAsStateWithLifecycle()
    val selectedDateKey by healthViewModel.selectedDateKey.collectAsStateWithLifecycle()
    val isStepSensorActive by healthViewModel.isStepSensorActive.collectAsStateWithLifecycle()
    val stepSensorMode by healthViewModel.stepSensorMode.collectAsStateWithLifecycle()
    val stepTrackerState by healthViewModel.stepTrackerState.collectAsStateWithLifecycle()
    val backgroundStepTrackingEnabled by healthViewModel.backgroundStepTrackingEnabled.collectAsStateWithLifecycle()
    val timerState by healthViewModel.timerState.collectAsStateWithLifecycle()
    val sleepAnalyzerState by healthViewModel.sleepAnalyzerState.collectAsStateWithLifecycle()
    val selectedSleepReport by healthViewModel.selectedSleepReport.collectAsStateWithLifecycle()
    val snackbarMessage by healthViewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_TODAY

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        healthViewModel.consumeSnackbar()
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun cycleTheme() {
        val next = when (themeMode) {
            ThemeMode.SYSTEM -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.SYSTEM
        }
        onSelectThemeMode(next)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        VitalDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(12.dp))
                        VitalDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    when (val state = healthState) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = "Syncing your vitality dashboard...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "Cloud Sync Interrupted",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(20.dp))
                                Button(
                                    onClick = { healthViewModel.retrySync() },
                                    modifier = Modifier.testTag("retry_sync_button")
                                ) {
                                    Text("Retry Sync")
                                }
                            }
                        }

                        is UiState.Success -> {
                            val snapshot = state.data
                            NavHost(
                                navController = navController,
                                startDestination = ROUTE_TODAY,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 760.dp)
                            ) {
                                composable(ROUTE_TODAY) {
                                    TodayDashboardScreen(
                                        snapshot = snapshot,
                                        selectedDateKey = selectedDateKey,
                                        last7Days = healthViewModel.last7Days,
                                        themeMode = themeMode,
                                        hasHardwareStepSensor = healthViewModel.hasHardwareStepSensor,
                                        isStepSensorActive = isStepSensorActive,
                                        stepSensorMode = stepSensorMode,
                                        stepTrackerState = stepTrackerState,
                                        backgroundStepTrackingEnabled = backgroundStepTrackingEnabled,
                                        sleepAnalyzerState = sleepAnalyzerState,
                                        onSelectDate = healthViewModel::selectDate,
                                        onCycleTheme = ::cycleTheme,
                                        onStartStepSensor = healthViewModel::startStepSensorCollection,
                                        onAddManualSteps = healthViewModel::addManualSteps,
                                        onResetSteps = healthViewModel::resetSteps,
                                        onUpdateStepGoal = healthViewModel::updateStepGoal,
                                        onSelectStepSensitivity = healthViewModel::setStepSensitivity,
                                        onSetBackgroundStepTracking = healthViewModel::setBackgroundStepTrackingEnabled,
                                        onResetSessionStepMonitor = healthViewModel::resetSessionStepMonitor,
                                        onAdjustWater = healthViewModel::adjustWater,
                                        onNavigateToActivity = { navigateTo(ROUTE_ACTIVITY) },
                                        onNavigateToNutrition = { navigateTo(ROUTE_NUTRITION) },
                                        onNavigateToSleep = { navigateTo(ROUTE_SLEEP) }
                                    )
                                }
                                composable(ROUTE_ACTIVITY) {
                                    ActivityScreen(
                                        snapshot = snapshot,
                                        selectedDateKey = selectedDateKey,
                                        last7Days = healthViewModel.last7Days,
                                        timerState = timerState,
                                        onSelectTimerType = healthViewModel::selectTimerWorkoutType,
                                        onToggleTimer = healthViewModel::toggleWorkoutTimer,
                                        onResetTimer = healthViewModel::resetWorkoutTimer,
                                        onFinishTimerWorkout = healthViewModel::finishAndSaveTimedWorkout,
                                        onLogManualWorkout = healthViewModel::logWorkout,
                                        onDeleteWorkout = healthViewModel::deleteWorkout
                                    )
                                }
                                composable(ROUTE_NUTRITION) {
                                    NutritionHydrationScreen(
                                        snapshot = snapshot,
                                        selectedDateKey = selectedDateKey,
                                        onAdjustWater = healthViewModel::adjustWater,
                                        onLogPresetMeal = healthViewModel::logPresetMeal,
                                        onLogCustomMeal = healthViewModel::logMeal,
                                        onDeleteMeal = healthViewModel::deleteMeal
                                    )
                                }
                                composable(ROUTE_SLEEP) {
                                    SleepScreen(
                                        snapshot = snapshot,
                                        selectedDateKey = selectedDateKey,
                                        last7Days = healthViewModel.last7Days,
                                        sleepAnalyzerState = sleepAnalyzerState,
                                        onOpenSleepReport = healthViewModel::openSleepReport,
                                        onLogSleep = healthViewModel::logSleep,
                                        onDeleteSleepLog = healthViewModel::deleteSleepLog
                                    )
                                }
                                composable(ROUTE_PROFILE) {
                                    ProfileSettingsScreen(
                                        profile = snapshot.profile,
                                        themeMode = themeMode,
                                        onSelectThemeMode = onSelectThemeMode,
                                        onSaveProfile = healthViewModel::saveGoalsAndMetrics,
                                        onSignOut = onSignOut
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val activeReport = selectedSleepReport
    if (activeReport != null) {
        SleepReportModalSheet(
            log = activeReport,
            onDismiss = healthViewModel::dismissSleepReport
        )
    }
}
