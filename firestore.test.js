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

test("Unauthenticated user cannot read or write channels or history", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("channels").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("channels")
      .doc("ch_1")
      .set({
        userId: ALICE_UID,
        title: "Test Channel",
        url: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
        category: "SPORTS",
        favorite: false,
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("history").get()
  );
});

test("Owner can create, list, toggle favorite, update, and delete channel", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const channelRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("channels")
    .doc("ch_1");

  await assertSucceeds(
    channelRef.set({
      userId: ALICE_UID,
      title: "تجربة البث المباشر",
      url: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      category: "SPORTS",
      favorite: false,
      userAgent: "KooraLive/1.0",
      referer: "",
      origin: "",
      logoUrl: "",
      notes: "بث تجريبي",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("channels").get()
  );

  // Favorite toggle partial update
  await assertSucceeds(
    channelRef.update({
      favorite: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Full metadata update keeping createdAt immutable
  await assertSucceeds(
    channelRef.update({
      title: "مباراة الدوري",
      category: "MATCH",
      notes: "رابط محدث",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(channelRef.delete());
});

test("Rejects invalid channel payloads, ghost fields, future timestamps, and immutable field mutation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const channels = aliceDb.collection("users").doc(ALICE_UID).collection("channels");

  // Extra @DocumentId 'id' field rejected
  await assertFails(
    channels.doc("ch_bad_id").set({
      id: "ch_bad_id",
      userId: ALICE_UID,
      title: "Bad ID",
      url: "https://example.com/live.m3u8",
      category: "MATCH",
      favorite: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Ghost field rejected
  await assertFails(
    channels.doc("ch_ghost").set({
      userId: ALICE_UID,
      title: "Ghost",
      url: "https://example.com/live.m3u8",
      category: "MATCH",
      favorite: false,
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Non-http URL rejected
  await assertFails(
    channels.doc("ch_bad_url").set({
      userId: ALICE_UID,
      title: "Bad URL",
      url: "javascript:alert(1)",
      category: "MATCH",
      favorite: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid category rejected
  await assertFails(
    channels.doc("ch_bad_cat").set({
      userId: ALICE_UID,
      title: "Bad Cat",
      url: "https://example.com/live.m3u8",
      category: "INVALID",
      favorite: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Future timestamp rejected
  await assertFails(
    channels.doc("ch_future").set({
      userId: ALICE_UID,
      title: "Future",
      url: "https://example.com/live.m3u8",
      category: "MATCH",
      favorite: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Valid doc then reject createdAt mutation
  await assertSucceeds(
    channels.doc("ch_ok").set({
      userId: ALICE_UID,
      title: "Valid",
      url: "https://example.com/live.m3u8",
      category: "MATCH",
      favorite: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    channels.doc("ch_ok").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = new Date(Date.now() - 5000);
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("channels")
      .doc("ch_alice")
      .set({
        userId: ALICE_UID,
        title: "Alice Private Stream",
        url: "https://example.com/alice.m3u8",
        category: "UCL",
        favorite: true,
        createdAt: now,
        updatedAt: now,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceRef = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("channels")
    .doc("ch_alice");

  await assertFails(aliceRef.get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("channels").get()
  );
  await assertFails(
    aliceRef.update({ title: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(aliceRef.delete());
});

test("Owner can manage watch history entries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const histRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("history")
    .doc("hist_1");

  await assertSucceeds(
    histRef.set({
      userId: ALICE_UID,
      title: "تجربة بث",
      url: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      category: "SPORTS",
      userAgent: "",
      referer: "",
      origin: "",
      lastPlayedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("history")
      .orderBy("lastPlayedAt", "desc")
      .get()
  );
  await assertSucceeds(histRef.delete());
});
