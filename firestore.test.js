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

test("Unauthenticated user: denied across all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set({
    userId: ALICE_UID,
    appLanguage: "ENGLISH",
    readingPreset: "STANDARD",
    darkMode: false,
    defaultReaderTheme: "LIGHT",
    createdAt: now,
    updatedAt: now,
  }));
  await assertFails(db.collection("users").doc(ALICE_UID).collection("starredEditions").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("bookmarks").get());
});

test("UserProfile: owner create, partial update, immutable guards, and ghost-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set({
    userId: ALICE_UID,
    displayName: "Ahmed Khan",
    appLanguage: "URDU",
    readingPreset: "LARGE_PRINT",
    darkMode: false,
    defaultReaderTheme: "SCAN_TINT",
    createdAt: created,
    updatedAt: created,
  }));

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).update({
    appLanguage: "ENGLISH",
    darkMode: true,
    updatedAt: updated,
  }));

  // Reject immutable createdAt modification
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({
    createdAt: updated,
    updatedAt: updated,
  }));

  // Reject future timestamp
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({
    updatedAt: new Date(Date.now() + 60000),
  }));

  // Reject ghost field / role escalation
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).set({
    userId: ALICE_UID,
    appLanguage: "ENGLISH",
    readingPreset: "STANDARD",
    darkMode: false,
    defaultReaderTheme: "LIGHT",
    role: "admin",
    createdAt: created,
    updatedAt: created,
  }));

  // Reject cross-user read and list
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
});

test("StarredEditions: owner create/update/list/delete and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  // Empty subcollection list must succeed for owner
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("starredEditions").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("starredEditions").doc("2026-12-26").set({
      editionDate: "2026-12-26",
      displayDate: "26-12-2026",
      title: "Daily Jang Quetta • 26-12-2026",
      lastPage: 0,
      pageCount: 6,
      starred: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial progress update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("starredEditions").doc("2026-12-26").update({
      lastPage: 2,
      starred: true,
      updatedAt: updated,
    })
  );

  // Reject mismatched editionDate ID
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("starredEditions").doc("2026-12-25").set({
      editionDate: "2026-12-26",
      displayDate: "26-12-2026",
      title: "Mismatched ID",
      lastPage: 0,
      pageCount: 6,
      starred: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject cross-user access
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("starredEditions").doc("2026-12-26").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("starredEditions").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("starredEditions").doc("2026-12-26").delete()
  );
});

test("Bookmarks: owner CRUD, no @DocumentId field, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").set({
      docKey: "epaper_2026-12-26",
      pageNumber: 3,
      label: "Editorial",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject extra `id` field (@DocumentId guard)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_2").set({
      id: "bm_2",
      docKey: "epaper_2026-12-26",
      pageNumber: 1,
      label: "Bad Payload",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").update({
      label: "Quetta Editorial",
      updatedAt: updated,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").delete()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").delete()
  );
});
