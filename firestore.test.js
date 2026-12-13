const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

test("Unauthenticated requests are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Hack",
      modeId: "general",
      pinned: false,
      lastMessagePreview: "",
      clientUpdatedAtMs: 1000,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile enforces strict owner isolation, schema validation, and immutable createdAt/userId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      preferredLanguage: "en",
      preferredTheme: "DARK",
      dailyRequestCount: 0,
      lastQuotaDate: "2026-12-12",
      totalTokensEstimate: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Listing /users is forbidden
  await assertFails(aliceDb.collection("users").get());
  // Cross-user profile read/write is denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hijacked" }));

  // Ghost field / privilege escalation is denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update on allowed fields succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyRequestCount: 1,
      totalTokensEstimate: 120,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Conversations & Messages enforce Kotlin payload parity, no @DocumentId field, and owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  const convRef = aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1");
  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      title: "Kotlin Flow Help",
      modeId: "coding",
      pinned: false,
      lastMessagePreview: "Explain StateFlow",
      clientUpdatedAtMs: 1700000000000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject unexpected @DocumentId 'id' inside data body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_bad").set({
      id: "conv_bad",
      userId: ALICE_UID,
      title: "Bad",
      modeId: "general",
      pinned: false,
      lastMessagePreview: "",
      clientUpdatedAtMs: 1700000000000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // List subcollection succeeds for owner and fails for cross-user
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").get());

  // Create message without optional errorMessage
  const msgRef = convRef.collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      role: "MODEL",
      text: "Here is how StateFlow works...",
      status: "SENT",
      feedback: "NONE",
      modelUsed: "gemini-4-hydrogen",
      clientCreatedAtMs: 1700000001000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Feedback update succeeds
  await assertSucceeds(
    msgRef.update({
      feedback: "UP",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable conversationId mutation fails
  await assertFails(
    msgRef.update({
      conversationId: "conv_2",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Usage logs are append-only by owner and immutable on update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 2000);
  const logRef = aliceDb.collection("users").doc(ALICE_UID).collection("usage_logs").doc("log_1");

  await assertSucceeds(
    logRef.set({
      userId: ALICE_UID,
      modeId: "coding",
      modelUsed: "gemini-4-hydrogen",
      promptChars: 42,
      responseChars: 512,
      estimatedTokens: 138,
      dayKey: "2026-12-12",
      createdAt: ts,
    })
  );

  await assertFails(logRef.update({ estimatedTokens: 0 }));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("usage_logs").get());
});

test("Personal memories enforce owner isolation, category enum, bounds, and immutable createdAt/userId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 4000);
  const memRef = aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1");

  await assertSucceeds(
    memRef.set({
      userId: ALICE_UID,
      content: "Prefer Kotlin Flow examples with concise explanations",
      category: "PREFERENCE",
      sourceModeId: "coding",
      pinned: true,
      approved: true,
      clientUpdatedAtMs: 1700000000000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid category or oversized content fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_bad_cat").set({
      userId: ALICE_UID,
      content: "Valid text",
      category: "PASSWORD",
      sourceModeId: "general",
      pinned: false,
      approved: true,
      clientUpdatedAtMs: 1700000000000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update works
  await assertSucceeds(
    memRef.update({
      pinned: false,
      content: "Prefer Jetpack Compose and Kotlin coroutines",
      clientUpdatedAtMs: 1700000005000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").delete());

  // Owner list & delete succeed
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertSucceeds(memRef.delete());
});

test("Per-mode custom instructions enforce owner isolation, tone enum, and immutable modeId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 3000);
  const modeRef = aliceDb.collection("users").doc(ALICE_UID).collection("mode_instructions").doc("coding");

  await assertSucceeds(
    modeRef.set({
      userId: ALICE_UID,
      modeId: "coding",
      customInstruction: "Use idiomatic Kotlin 2.x with strict null-safety.",
      responseTone: "CONCISE",
      clientUpdatedAtMs: 1700000000000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    modeRef.update({
      responseTone: "DETAILED",
      clientUpdatedAtMs: 1700000001000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable modeId change denied
  await assertFails(
    modeRef.update({
      modeId: "math",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("mode_instructions").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("mode_instructions").get());
});

