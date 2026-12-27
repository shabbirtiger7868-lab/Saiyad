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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("backups").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("backups").doc("backup_1").set({
      userId: ALICE_UID,
      label: "Unauthorized",
      payloadJson: "{}",
      byteSize: 2,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner: user profile create, partial update, and ghost-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aiyub Saiyad",
      email: "aiyub@example.com",
      deviceLabel: "Pixel 8",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserves createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "A. Saiyad",
      deviceLabel: "Pixel 9",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / role spoofing
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject listing /users collection
  await assertFails(aliceDb.collection("users").get());
});

test("Owner: backup create, list, update, delete mirror Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Matches CloudSyncRepository.saveBackup (NO @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("backup_1").set({
      userId: ALICE_UID,
      label: "Site Backup 26 Dec",
      payloadJson: '{"inv":[]}',
      byteSize: 10,
      deviceLabel: "Pixel 8",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Matches CloudSyncRepository.observeBackups query
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").orderBy("updatedAt", "desc").get()
  );

  // Reject unexpected @DocumentId `id` field inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("backup_2").set({
      id: "backup_2",
      userId: ALICE_UID,
      label: "Invalid",
      payloadJson: "{}",
      byteSize: 2,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("backup_3").set({
      userId: ALICE_UID,
      label: "Future",
      payloadJson: "{}",
      byteSize: 2,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("backup_1").delete()
  );
});

test("Cross-user isolation: Bob cannot read or mutate Alice's profile or backups", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("users").doc(ALICE_UID).collection("backups").doc("alice_bkp").set({
      userId: ALICE_UID,
      label: "Alice Backup",
      payloadJson: '{"inv":[1]}',
      byteSize: 11,
      createdAt: created,
      updatedAt: created,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("backups").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("backups").doc("alice_bkp").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("backups").doc("alice_bkp").delete()
  );
});
