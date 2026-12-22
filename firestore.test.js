const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

const pastDate = (msAgo = 2000) => new Date(Date.now() - msAgo);
const futureDate = () => new Date(Date.now() + 60000);

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("trips").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("trips").doc("t1").set({
      userId: ALICE_UID,
      title: "Goa Getaway",
      destination: "Goa",
      centerLat: 15.2993,
      centerLng: 74.124,
      startDate: "24 Dec",
      endDate: "27 Dec",
      travelersCount: 2,
      totalBudget: 25000,
      currency: "INR",
      coverTheme: "COAST",
      activeFlag: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("UserProfile enforces owner isolation, strict schema, and immutable createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Explorer",
      email: "alice@example.com",
      preferredCurrency: "INR",
      themeMode: "DARK",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update on preferences
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredCurrency: "USD",
      themeMode: "LIGHT",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );

  // Ghost field & invalid enum rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredCurrency: "INVALID",
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "SYSTEM",
      updatedAt: futureDate(),
    })
  );

  // List on /users denied
  await assertFails(aliceDb.collection("users").get());
});

test("Trips CRUD, stops, and expenses mirror Kotlin payloads and enforce ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Create trip (NO @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_goa").set({
      userId: ALICE_UID,
      title: "Goa Escape",
      destination: "Goa, India",
      centerLat: 15.2993,
      centerLng: 74.124,
      startDate: "24 Dec",
      endDate: "27 Dec",
      travelersCount: 2,
      totalBudget: 30000,
      currency: "INR",
      coverTheme: "COAST",
      activeFlag: true,
      summary: "Beach coves, spice farms, and heritage cafes.",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Extra `id` field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_bad").set({
      id: "trip_bad",
      userId: ALICE_UID,
      title: "Bad Trip",
      destination: "Goa",
      centerLat: 15.2993,
      centerLng: 74.124,
      startDate: "24 Dec",
      endDate: "27 Dec",
      travelersCount: 2,
      totalBudget: 10000,
      currency: "INR",
      coverTheme: "COAST",
      activeFlag: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create stop
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("trips")
      .doc("trip_goa")
      .collection("stops")
      .doc("stop_1")
      .set({
        userId: ALICE_UID,
        tripId: "trip_goa",
        dayNumber: 1,
        orderIndex: 0,
        title: "Fort Aguada Sunset",
        category: "ATTRACTION",
        timeSlot: "17:00",
        notes: "Arrive before golden hour.",
        estimatedCost: 500,
        latitude: 15.492,
        longitude: 73.7737,
        completed: false,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Toggle stop completion
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("trips")
      .doc("trip_goa")
      .collection("stops")
      .doc("stop_1")
      .update({
        completed: true,
        updatedAt: pastDate(1000),
      })
  );

  // Create expense
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("trips")
      .doc("trip_goa")
      .collection("expenses")
      .doc("exp_1")
      .set({
        userId: ALICE_UID,
        tripId: "trip_goa",
        title: "Beach Resort Stay",
        category: "STAY",
        amount: 8500,
        currency: "INR",
        dateLabel: "24 Dec",
        createdAt: created,
        updatedAt: created,
      })
  );

  // List queries match Kotlin repository calls
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("trips")
      .doc("trip_goa")
      .collection("stops")
      .get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("trips")
      .doc("trip_goa")
      .collection("expenses")
      .get()
  );

  // Cross-user access denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("trips").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("trips")
      .doc("trip_goa")
      .collection("expenses")
      .doc("exp_1")
      .get()
  );
});

test("Saved places and chat messages enforce ownership and field bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("saved_places")
      .doc("place_1")
      .set({
        userId: ALICE_UID,
        name: "Hawa Mahal",
        city: "Jaipur",
        category: "HERITAGE",
        rating: 4.8,
        description: "Iconic pink sandstone palace.",
        estimatedCostInr: 200,
        latitude: 26.9239,
        longitude: 75.8267,
        coverTheme: "HERITAGE",
        createdAt: created,
      })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("saved_places")
      .doc("place_1")
      .update({ rating: 1.0 })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chat_messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        role: "model",
        text: "Here is your 3-day Jaipur plan!",
        suggestedPlanTitle: "Jaipur Heritage Weekend",
        createdAt: created,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chat_messages")
      .doc("msg_1")
      .update({
        savedTripId: "trip_jaipur",
      })
  );

  // Tampering message text rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chat_messages")
      .doc("msg_1")
      .update({
        text: "Tampered",
      })
  );
});
