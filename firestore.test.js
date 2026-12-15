const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_health_01";
const BOB_UID = "bob_health_02";
const TODAY = "2026-12-15";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validProfile(uid) {
  const ts = pastTime(10000);
  return {
    userId: uid,
    displayName: "Alice Runner",
    email: "alice@example.com",
    stepGoal: 10000,
    activeCalorieGoal: 500,
    waterGoalMl: 2500,
    nutritionCalorieGoal: 2100,
    proteinGoalG: 130,
    carbsGoalG: 240,
    fatGoalG: 65,
    sleepGoalMinutes: 480,
    heightCm: 170,
    weightKg: 65.5,
    strideLengthCm: 74,
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any VitalPulse collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("dailySummaries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("workouts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("meals").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sleepLogs").get());
});

test("Owner can create and partially update UserProfile; ghost fields, invalid bounds, and cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update of goals succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      stepGoal: 12000,
      waterGoalMl: 3000,
      updatedAt: pastTime(1000),
    })
  );

  // Immutable createdAt cannot be mutated
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTime(500),
      updatedAt: pastTime(500),
    })
  );

  // Shadow/ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTime(500),
    })
  );

  // Out-of-bounds goal rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      stepGoal: 9999999,
      updatedAt: pastTime(500),
    })
  );

  // Cross-user PII read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      stepGoal: 8000,
      updatedAt: pastTime(500),
    })
  );
});

test("DailySummary: valid create, update, list succeed; mismatched dateKey or future timestamp fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(8000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailySummaries").doc(TODAY).set({
      userId: ALICE_UID,
      dateKey: TODAY,
      sensorSteps: 4200,
      manualSteps: 500,
      waterMl: 1250,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailySummaries").doc(TODAY).update({
      waterMl: 1500,
      manualSteps: 1000,
      updatedAt: pastTime(1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailySummaries").get()
  );

  // Mismatched dateKey vs doc ID rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailySummaries").doc("2026-12-14").set({
      userId: ALICE_UID,
      dateKey: TODAY,
      sensorSteps: 100,
      manualSteps: 0,
      waterMl: 250,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailySummaries").doc("2026-12-13").set({
      userId: ALICE_UID,
      dateKey: "2026-12-13",
      sensorSteps: 100,
      manualSteps: 0,
      waterMl: 250,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("dailySummaries").get());
});

test("Workouts, Meals, and SleepLogs: Kotlin-mirrored create, list, delete succeed; invalid enums or @DocumentId id key fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(6000);

  // Workout
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workouts").doc("wk_1").set({
      userId: ALICE_UID,
      dateKey: TODAY,
      type: "RUNNING",
      title: "Morning Tempo Run",
      durationMinutes: 35,
      caloriesBurned: 380,
      distanceKm: 5.4,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("workouts").get());

  // Workout with @DocumentId "id" key in body must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workouts").doc("wk_2").set({
      id: "wk_2",
      userId: ALICE_UID,
      dateKey: TODAY,
      type: "RUNNING",
      title: "Bad Payload",
      durationMinutes: 20,
      caloriesBurned: 200,
      distanceKm: 3.0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid workout enum rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workouts").doc("wk_3").set({
      userId: ALICE_UID,
      dateKey: TODAY,
      type: "SKYDIVING",
      title: "Invalid Type",
      durationMinutes: 20,
      caloriesBurned: 200,
      distanceKm: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Meal
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("meals").doc("meal_1").set({
      userId: ALICE_UID,
      dateKey: TODAY,
      mealType: "BREAKFAST",
      name: "Greek Yogurt Parfait",
      calories: 420,
      proteinG: 28,
      carbsG: 48,
      fatG: 12,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("meals").get());

  // SleepLog without optional notes
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sleepLogs").doc("sleep_1").set({
      userId: ALICE_UID,
      dateKey: TODAY,
      bedtimeLabel: "22:45",
      wakeTimeLabel: "06:45",
      durationMinutes: 480,
      qualityScore: 5,
      restfulnessTag: "DEEP",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // SleepLog with optional notes
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sleepLogs").doc("sleep_2").set({
      userId: ALICE_UID,
      dateKey: "2026-12-14",
      bedtimeLabel: "23:15",
      wakeTimeLabel: "06:45",
      durationMinutes: 450,
      qualityScore: 4,
      restfulnessTag: "RESTED",
      notes: "Woke up energized before alarm.",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // SleepLog with invalid quality score rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sleepLogs").doc("sleep_3").set({
      userId: ALICE_UID,
      dateKey: "2026-12-13",
      bedtimeLabel: "23:00",
      wakeTimeLabel: "07:00",
      durationMinutes: 480,
      qualityScore: 9,
      restfulnessTag: "DEEP",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user delete rejected; owner delete succeeds
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("workouts").doc("wk_1").delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("workouts").doc("wk_1").delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("meals").doc("meal_1").delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("sleepLogs").doc("sleep_1").delete());
});

test("Full Sleep Analyzer report: valid hypnogram & metrics succeed; oversized hypnogram or invalid score fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sleepLogs").doc("analyzed_1").set({
      userId: ALICE_UID,
      dateKey: TODAY,
      bedtimeLabel: "23:05",
      wakeTimeLabel: "06:50",
      durationMinutes: 465,
      qualityScore: 5,
      restfulnessTag: "DEEP",
      notes: "Background sleep analysis completed.",
      analyzerSession: true,
      sleepScore: 88,
      efficiencyPercent: 92,
      fallAsleepMinutes: 14,
      awakeMinutes: 28,
      remMinutes: 98,
      lightMinutes: 230,
      deepMinutes: 109,
      snoreEvents: 6,
      avgNoiseDb: 36,
      peakNoiseDb: 58,
      movementEvents: 19,
      hypnogram: [3, 1, 0, 0, 1, 2, 1, 0, 1, 2, 1, 3],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Oversized hypnogram (>96 points) rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sleepLogs").doc("analyzed_bad_1").set({
      userId: ALICE_UID,
      dateKey: TODAY,
      bedtimeLabel: "23:00",
      wakeTimeLabel: "07:00",
      durationMinutes: 480,
      qualityScore: 4,
      restfulnessTag: "RESTED",
      analyzerSession: true,
      sleepScore: 80,
      hypnogram: new Array(100).fill(1),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid sleepScore (>100) rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sleepLogs").doc("analyzed_bad_2").set({
      userId: ALICE_UID,
      dateKey: TODAY,
      bedtimeLabel: "23:00",
      wakeTimeLabel: "07:00",
      durationMinutes: 480,
      qualityScore: 4,
      restfulnessTag: "RESTED",
      analyzerSession: true,
      sleepScore: 150,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

