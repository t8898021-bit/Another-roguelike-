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

function validSavedRunPayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId,
    heroName: "Thorin",
    raceName: "Dwarf",
    className: "Warrior",
    level: 3,
    locationTitle: "Misty Crags Depth 2",
    turnCount: 42,
    seedLabel: "IRON-771",
    stateJson: "{\"turnCount\":42}",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validHallOfFamePayload(userId, overrides = {}) {
  return {
    userId,
    heroName: "Thorin",
    raceName: "Dwarf",
    className: "Warrior",
    level: 12,
    maxDepth: 15,
    score: 8450,
    kills: 134,
    victory: true,
    causeOfDeath: "Vanquished the Overlord of Angband",
    seedLabel: "IRON-771",
    artifactsCount: 3,
    createdAt: new Date(Date.now() - 5000),
    ...overrides,
  };
}

function validArtifactPayload(userId, overrides = {}) {
  return {
    userId,
    artifactName: "Ringil of Frost",
    lore: "A blade forged beneath starlight that bites with eternal winter.",
    rarity: "Mythic",
    depthFound: 9,
    createdAt: new Date(Date.now() - 5000),
    ...overrides,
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

test("Unauthenticated user: cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("saved_runs").doc("active").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("saved_runs")
      .doc("active")
      .set(validSavedRunPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("hall_of_fame").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("hall_of_fame")
      .doc("run_1")
      .set(validHallOfFamePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("artifact_codex").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("artifact_codex")
      .doc("ringil")
      .set(validArtifactPayload(ALICE_UID))
  );
});

test("Cross-user isolation: Bob cannot read, list, update, or delete Alice's records", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("saved_runs")
      .doc("active")
      .set(validSavedRunPayload(ALICE_UID));
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("hall_of_fame")
      .doc("entry_1")
      .set(validHallOfFamePayload(ALICE_UID));
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("artifact_codex")
      .doc("Ringil_of_Frost")
      .set(validArtifactPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saved_runs").doc("active").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saved_runs").doc("active").delete()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("saved_runs")
      .doc("active")
      .set(validSavedRunPayload(BOB_UID))
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("hall_of_fame").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("hall_of_fame")
      .doc("entry_2")
      .set(validHallOfFamePayload(ALICE_UID))
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("artifact_codex").get()
  );
});

test("Owner saved_runs: Kotlin create, get, list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const runRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("saved_runs")
    .doc("active");

  await assertSucceeds(runRef.set(validSavedRunPayload(ALICE_UID)));
  await assertSucceeds(runRef.get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_runs").get()
  );

  await assertSucceeds(
    runRef.update({
      heroName: "Thorin",
      raceName: "Dwarf",
      className: "Warrior",
      level: 4,
      locationTitle: "Angband Caverns Depth 4",
      turnCount: 65,
      seedLabel: "IRON-771",
      stateJson: "{\"turnCount\":65}",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(runRef.delete());
});

test("Owner saved_runs: rejects @DocumentId 'id', spoofed userId, future timestamp, and immutable field mutation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const runRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("saved_runs")
    .doc("active");

  await assertFails(runRef.set(validSavedRunPayload(ALICE_UID, { id: "active" })));
  await assertFails(runRef.set(validSavedRunPayload(BOB_UID)));
  await assertFails(runRef.set(validSavedRunPayload(ALICE_UID, { level: 0 })));
  await assertFails(runRef.set(validSavedRunPayload(ALICE_UID, { heroName: "" })));
  await assertFails(
    runRef.set(
      validSavedRunPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  await assertSucceeds(runRef.set(validSavedRunPayload(ALICE_UID)));

  await assertFails(
    runRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    runRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner hall_of_fame: Kotlin create & ordered query succeed; updates fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const hofCol = aliceDb.collection("users").doc(ALICE_UID).collection("hall_of_fame");
  const entryRef = hofCol.doc("run_001");

  await assertFails(
    entryRef.set(validHallOfFamePayload(ALICE_UID, { id: "run_001" }))
  );
  await assertFails(entryRef.set(validHallOfFamePayload(ALICE_UID, { score: -10 })));

  await assertSucceeds(entryRef.set(validHallOfFamePayload(ALICE_UID)));
  await assertSucceeds(hofCol.orderBy("score", "desc").limit(30).get());

  await assertFails(entryRef.update({ score: 999999 }));
  await assertSucceeds(entryRef.delete());
});

test("Owner artifact_codex: Kotlin create & ordered query succeed; updates fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const codexCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("artifact_codex");
  const artRef = codexCol.doc("Ringil_of_Frost");

  await assertFails(
    artRef.set(validArtifactPayload(ALICE_UID, { id: "Ringil_of_Frost" }))
  );
  await assertFails(artRef.set(validArtifactPayload(ALICE_UID, { lore: "" })));

  await assertSucceeds(artRef.set(validArtifactPayload(ALICE_UID)));
  await assertSucceeds(codexCol.orderBy("createdAt", "desc").get());

  await assertFails(artRef.update({ depthFound: 1 }));
});
