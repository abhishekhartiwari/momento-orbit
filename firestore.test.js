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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

function buildValidEvent(userId, nowDate = new Date(Date.now() - 1000)) {
  return {
    userId,
    title: "Priya's Birthday",
    dateIso: "2026-11-20",
    time24: "09:00",
    eventType: "BIRTHDAY",
    categoryId: "cat_birthday",
    categoryName: "Birthday",
    colorHex: "#FF6B6B",
    notes: "Bring chocolate truffle cake",
    contactName: "Priya Sharma",
    contactPhone: "+15551234567",
    whatsappTemplate: "Happy Birthday {name}! Wishing you an amazing year ahead!",
    whatsappReminderEnabled: true,
    reminderDaysBefore: 1,
    recurringYearly: true,
    isCompleted: false,
    syncedToGoogleCalendar: false,
    originYear: 1998,
    createdAt: nowDate,
    updatedAt: nowDate,
  };
}

test("Unauthenticated user: cannot list or get events", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("events").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("events").doc("ev_1").get());
});

test("Authenticated user: can create, read, list, update (full Kotlin updateEvent map), and delete own event", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("events").doc("ev_1");
  const created = new Date(Date.now() - 5000);
  await assertSucceeds(docRef.set(buildValidEvent(ALICE_UID, created)));
  await assertSucceeds(docRef.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("events").get());

  // Mirror exact EventRepository.updateEvent(event) map payload
  await assertSucceeds(
    docRef.update({
      title: "Priya's 28th Birthday",
      dateIso: "2026-11-20",
      time24: "09:00",
      eventType: "BIRTHDAY",
      categoryId: "cat_birthday",
      categoryName: "Birthday",
      colorHex: "#FF6B6B",
      notes: "Bring chocolate truffle cake",
      contactName: "Priya Sharma",
      contactPhone: "+15551234567",
      whatsappTemplate: "Happy Birthday {name}! Wishing you an amazing year ahead!",
      whatsappReminderEnabled: true,
      reminderDaysBefore: 1,
      recurringYearly: true,
      isCompleted: true,
      syncedToGoogleCalendar: false,
      originYear: 1998,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(docRef.delete());
});

test("Authenticated user: cannot read, list, or modify another user's events", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("events")
      .doc("bob_ev")
      .set(buildValidEvent(BOB_UID, now));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("events").doc("bob_ev").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("events").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("events").doc("bob_ev").update({ title: "Hacked" })
  );
});

test("Shadow Update & Value Poisoning: rejects ghost fields and invalid enum values", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("events").doc("ev_bad");

  // Ghost field on create
  await assertFails(
    docRef.set({
      ...buildValidEvent(ALICE_UID),
      isAdmin: true,
    })
  );

  // Invalid eventType enum
  await assertFails(
    docRef.set({
      ...buildValidEvent(ALICE_UID),
      eventType: "INVALID_TYPE",
    })
  );
});

test("Categories & Templates: authenticated owner can create and read own records", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const catRef = aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("cat_1");
  await assertSucceeds(
    catRef.set({
      userId: ALICE_UID,
      name: "Family Milestones",
      colorHex: "#FFD166",
      iconName: "celebration",
      createdAt: now,
      updatedAt: now,
    })
  );

  const tplRef = aliceDb.collection("users").doc(ALICE_UID).collection("templates").doc("tpl_1");
  await assertSucceeds(
    tplRef.set({
      userId: ALICE_UID,
      title: "Warm Birthday Wish",
      eventType: "BIRTHDAY",
      messageBody: "Happy Birthday {name}! Have a magical day!",
      createdAt: now,
      updatedAt: now,
    })
  );
});
