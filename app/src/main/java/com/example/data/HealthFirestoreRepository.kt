package com.example.data

import android.content.Context
import com.example.R
import com.example.sleep.SleepAnalysisReport
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class HealthFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Signed-in user changed; refusing cross-user operation.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun dailySummariesCol(uid: String) = userDoc(uid).collection("dailySummaries")
    private fun workoutsCol(uid: String) = userDoc(uid).collection("workouts")
    private fun mealsCol(uid: String) = userDoc(uid).collection("meals")
    private fun sleepLogsCol(uid: String) = userDoc(uid).collection("sleepLogs")

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- Real-time Snapshot Flows ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeDailySummaries(userId: String): Flow<List<DailySummary>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/dailySummaries"
        emitAll(
            dailySummariesCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DailySummary::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeWorkouts(userId: String): Flow<List<WorkoutEntry>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/workouts"
        emitAll(
            workoutsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WorkoutEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMeals(userId: String): Flow<List<MealEntry>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/meals"
        emitAll(
            mealsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MealEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeSleepLogs(userId: String): Flow<List<SleepLog>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/sleepLogs"
        emitAll(
            sleepLogsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SleepLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    // --- Mutations (strictly validated against firestore.rules, returning Result<Unit>) ---

    suspend fun ensureUserProfile(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = userDoc(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val firebaseUser = auth.currentUser
                val safeName = (firebaseUser?.displayName ?: "VitalPulse Member").take(100)
                val safeEmail = (firebaseUser?.email ?: "").take(200)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "stepGoal" to 10000,
                    "activeCalorieGoal" to 500,
                    "waterGoalMl" to 2500,
                    "nutritionCalorieGoal" to 2100,
                    "proteinGoalG" to 130,
                    "carbsGoalG" to 240,
                    "fatGoalG" to 65,
                    "sleepGoalMinutes" to 480,
                    "heightCm" to 172,
                    "weightKg" to 68.0,
                    "strideLengthCm" to 74,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        userId: String,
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
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val cleanName = displayName.trim().ifBlank { "VitalPulse Member" }.take(100)
            val safeStepGoal = stepGoal.coerceIn(1000, 100000)
            val safeCalGoal = activeCalorieGoal.coerceIn(100, 10000)
            val safeWaterGoal = waterGoalMl.coerceIn(500, 10000)
            val safeNutritionGoal = nutritionCalorieGoal.coerceIn(800, 10000)
            val safeProtein = proteinGoalG.coerceIn(20, 500)
            val safeCarbs = carbsGoalG.coerceIn(20, 800)
            val safeFat = fatGoalG.coerceIn(10, 300)
            val safeSleep = sleepGoalMinutes.coerceIn(180, 960)
            val safeHeight = heightCm.coerceIn(80, 260)
            val safeWeight = weightKg.coerceIn(20.0, 350.0)
            val safeStride = strideLengthCm.coerceIn(30, 150)

            val docRef = userDoc(uid)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "stepGoal" to safeStepGoal,
                        "activeCalorieGoal" to safeCalGoal,
                        "waterGoalMl" to safeWaterGoal,
                        "nutritionCalorieGoal" to safeNutritionGoal,
                        "proteinGoalG" to safeProtein,
                        "carbsGoalG" to safeCarbs,
                        "fatGoalG" to safeFat,
                        "sleepGoalMinutes" to safeSleep,
                        "heightCm" to safeHeight,
                        "weightKg" to safeWeight,
                        "strideLengthCm" to safeStride,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val safeEmail = (auth.currentUser?.email ?: "").take(200)
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "email" to safeEmail,
                        "stepGoal" to safeStepGoal,
                        "activeCalorieGoal" to safeCalGoal,
                        "waterGoalMl" to safeWaterGoal,
                        "nutritionCalorieGoal" to safeNutritionGoal,
                        "proteinGoalG" to safeProtein,
                        "carbsGoalG" to safeCarbs,
                        "fatGoalG" to safeFat,
                        "sleepGoalMinutes" to safeSleep,
                        "heightCm" to safeHeight,
                        "weightKg" to safeWeight,
                        "strideLengthCm" to safeStride,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertDailySummary(
        userId: String,
        dateKey: String,
        sensorSteps: Int? = null,
        sensorStepsDelta: Int = 0,
        manualStepsDelta: Int = 0,
        waterMlDelta: Int = 0
    ): Result<Unit> {
        val path = "users/$userId/dailySummaries/$dateKey"
        return try {
            val uid = requireUserId(userId)
            require(DATE_KEY_REGEX.matches(dateKey)) { "Invalid dateKey format: $dateKey" }
            val docRef = dailySummariesCol(uid).document(dateKey)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val currentSensor = (snapshot.getLong("sensorSteps") ?: 0L).toInt()
                val currentManual = (snapshot.getLong("manualSteps") ?: 0L).toInt()
                val currentWater = (snapshot.getLong("waterMl") ?: 0L).toInt()

                val baseSensor = if (sensorSteps != null) maxOf(currentSensor, sensorSteps) else currentSensor
                val nextSensor = (baseSensor + sensorStepsDelta).coerceIn(0, 200000)
                val nextManual = (currentManual + manualStepsDelta).coerceIn(0, 200000)
                val nextWater = (currentWater + waterMlDelta).coerceIn(0, 20000)

                docRef.update(
                    mapOf(
                        "sensorSteps" to nextSensor,
                        "manualSteps" to nextManual,
                        "waterMl" to nextWater,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val initSensor = ((sensorSteps ?: 0) + sensorStepsDelta).coerceIn(0, 200000)
                val initManual = manualStepsDelta.coerceIn(0, 200000)
                val initWater = waterMlDelta.coerceIn(0, 20000)
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "sensorSteps" to initSensor,
                        "manualSteps" to initManual,
                        "waterMl" to initWater,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun resetDailySteps(
        userId: String,
        dateKey: String
    ): Result<Unit> {
        val path = "users/$userId/dailySummaries/$dateKey"
        return try {
            val uid = requireUserId(userId)
            require(DATE_KEY_REGEX.matches(dateKey)) { "Invalid dateKey format: $dateKey" }
            val docRef = dailySummariesCol(uid).document(dateKey)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "sensorSteps" to 0,
                        "manualSteps" to 0,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStepGoal(
        userId: String,
        stepGoal: Int
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeGoal = stepGoal.coerceIn(1000, 100000)
            val docRef = userDoc(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                ensureUserProfile(uid).getOrThrow()
            }
            docRef.update(
                mapOf(
                    "stepGoal" to safeGoal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addWorkout(
        userId: String,
        dateKey: String,
        type: WorkoutType,
        title: String,
        durationMinutes: Int,
        caloriesBurned: Int,
        distanceKm: Double
    ): Result<Unit> {
        var docPath = "users/$userId/workouts"
        return try {
            val uid = requireUserId(userId)
            require(DATE_KEY_REGEX.matches(dateKey)) { "Invalid dateKey" }
            val cleanTitle = title.trim().ifBlank { type.displayName }.take(80)
            val safeDuration = durationMinutes.coerceIn(1, 1440)
            val safeCalories = caloriesBurned.coerceIn(0, 10000)
            val safeDistance = distanceKm.coerceIn(0.0, 500.0)

            val docRef = workoutsCol(uid).document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "dateKey" to dateKey,
                    "type" to type.name,
                    "title" to cleanTitle,
                    "durationMinutes" to safeDuration,
                    "caloriesBurned" to safeCalories,
                    "distanceKm" to safeDistance,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkout(userId: String, workoutId: String): Result<Unit> {
        val path = "users/$userId/workouts/$workoutId"
        return try {
            val uid = requireUserId(userId)
            require(workoutId.isNotBlank()) { "Workout ID must not be blank" }
            workoutsCol(uid).document(workoutId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addMeal(
        userId: String,
        dateKey: String,
        mealType: MealType,
        name: String,
        calories: Int,
        proteinG: Int,
        carbsG: Int,
        fatG: Int
    ): Result<Unit> {
        var docPath = "users/$userId/meals"
        return try {
            val uid = requireUserId(userId)
            require(DATE_KEY_REGEX.matches(dateKey)) { "Invalid dateKey" }
            val cleanName = name.trim().ifBlank { mealType.displayName }.take(80)
            val docRef = mealsCol(uid).document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "dateKey" to dateKey,
                    "mealType" to mealType.name,
                    "name" to cleanName,
                    "calories" to calories.coerceIn(0, 10000),
                    "proteinG" to proteinG.coerceIn(0, 500),
                    "carbsG" to carbsG.coerceIn(0, 1000),
                    "fatG" to fatG.coerceIn(0, 500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMeal(userId: String, mealId: String): Result<Unit> {
        val path = "users/$userId/meals/$mealId"
        return try {
            val uid = requireUserId(userId)
            require(mealId.isNotBlank()) { "Meal ID must not be blank" }
            mealsCol(uid).document(mealId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addSleepLog(
        userId: String,
        dateKey: String,
        bedtimeLabel: String,
        wakeTimeLabel: String,
        durationMinutes: Int,
        qualityScore: Int,
        restfulnessTag: RestfulnessTag,
        notes: String?
    ): Result<Unit> {
        var docPath = "users/$userId/sleepLogs"
        return try {
            val uid = requireUserId(userId)
            require(DATE_KEY_REGEX.matches(dateKey)) { "Invalid dateKey" }
            val docRef = sleepLogsCol(uid).document()
            docPath = docRef.path
            val trimmedNotes = notes?.trim()?.take(300)?.ifBlank { null }
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("dateKey", dateKey)
                put("bedtimeLabel", bedtimeLabel.trim().ifBlank { "23:00" }.take(20))
                put("wakeTimeLabel", wakeTimeLabel.trim().ifBlank { "07:00" }.take(20))
                put("durationMinutes", durationMinutes.coerceIn(1, 1440))
                put("qualityScore", qualityScore.coerceIn(1, 5))
                put("restfulnessTag", restfulnessTag.name)
                if (trimmedNotes != null) {
                    put("notes", trimmedNotes)
                }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addAnalyzedSleepReport(
        userId: String,
        report: SleepAnalysisReport
    ): Result<Unit> {
        var docPath = "users/$userId/sleepLogs"
        return try {
            val uid = requireUserId(userId)
            require(DATE_KEY_REGEX.matches(report.dateKey)) { "Invalid dateKey: ${report.dateKey}" }
            val docRef = sleepLogsCol(uid).document()
            docPath = docRef.path
            val trimmedNotes = report.notes.trim().take(300).ifBlank { null }
            val safeHypnogram = report.hypnogram
                .take(96)
                .map { it.coerceIn(0, 3) }
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("dateKey", report.dateKey)
                put("bedtimeLabel", report.bedtimeLabel.trim().ifBlank { "23:00" }.take(20))
                put("wakeTimeLabel", report.wakeTimeLabel.trim().ifBlank { "07:00" }.take(20))
                put("durationMinutes", report.durationMinutes.coerceIn(1, 1440))
                put("qualityScore", report.qualityScore.coerceIn(1, 5))
                put("restfulnessTag", report.restfulnessTag.name)
                if (trimmedNotes != null) {
                    put("notes", trimmedNotes)
                }
                put("analyzerSession", true)
                put("sleepScore", report.sleepScore.coerceIn(0, 100))
                put("efficiencyPercent", report.efficiencyPercent.coerceIn(0, 100))
                put("fallAsleepMinutes", report.fallAsleepMinutes.coerceIn(0, 300))
                put("awakeMinutes", report.awakeMinutes.coerceIn(0, 1440))
                put("remMinutes", report.remMinutes.coerceIn(0, 1440))
                put("lightMinutes", report.lightMinutes.coerceIn(0, 1440))
                put("deepMinutes", report.deepMinutes.coerceIn(0, 1440))
                put("snoreEvents", report.snoreEvents.coerceIn(0, 5000))
                put("avgNoiseDb", report.avgNoiseDb.coerceIn(0, 130))
                put("peakNoiseDb", report.peakNoiseDb.coerceIn(0, 130))
                put("movementEvents", report.movementEvents.coerceIn(0, 5000))
                put("hypnogram", safeHypnogram)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSleepLog(userId: String, sleepId: String): Result<Unit> {
        val path = "users/$userId/sleepLogs/$sleepId"
        return try {
            val uid = requireUserId(userId)
            require(sleepId.isNotBlank()) { "Sleep log ID must not be blank" }
            sleepLogsCol(uid).document(sleepId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        private val DATE_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    }
}
