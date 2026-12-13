const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_001";
const BOB_UID = "bob_user_002";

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

function buildValidUserDoc(uid, pastDate) {
  return {
    userId: uid,
    email: `${uid}@example.com`,
    displayName: "Test Creator",
    planId: "free_trial",
    creditsRemaining: 40,
    monthlyCreditsLimit: 40,
    voiceUsedThisMonth: 0,
    videoUsedThisMonth: 0,
    imageUsedThisMonth: 0,
    chatUsedThisMonth: 0,
    voiceConsentAccepted: false,
    autoRenewEnabled: false,
    billingPeriodKey: "2026-11",
    createdAt: pastDate,
    updatedAt: pastDate,
  };
}

test("Unauthenticated users cannot read or write any user or generation collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(buildValidUserDoc(ALICE_UID, past)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("voiceGenerations").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("videoGenerations").get());
});

test("Authenticated owner can create and update user account, toggle voice consent, and upgrade plan cleanly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(buildValidUserDoc(ALICE_UID, created))
  );

  // Toggle voice consent
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      voiceConsentAccepted: true,
      voiceConsentAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Upgrade to Premium plan with explicit autoRenew = false
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planId: "premium",
      creditsRemaining: 1500,
      monthlyCreditsLimit: 1500,
      autoRenewEnabled: false,
      lastPlanConsentAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject shadow/ghost fields, invalid plan IDs, and immutable createdAt overwrite
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planId: "hacked_unlimited",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation blocks reading or writing another user's private account, voice, video, or subscription data", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(buildValidUserDoc(BOB_UID, past));
    await db.collection("users").doc(BOB_UID).collection("voiceGenerations").doc("v1").set({
      userId: BOB_UID,
      prompt: "Bob private voice note",
      generatedScript: "Private script",
      persona: "Aarti India",
      tone: "Warm",
      pitch: 1.1,
      speed: 0.92,
      creditsUsed: 5,
      consentVerified: true,
      engine: "gemini-3.8-flash",
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("voiceGenerations").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("voiceGenerations").doc("v1").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      creditsRemaining: 9999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("All registered users can create private voice, video, image, subscription, and credit ledger records only with valid schemas and consent", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Voice generation requires consentVerified == true
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("voiceGenerations").doc("vg_no_consent").set({
      userId: BOB_UID,
      prompt: "Hello Aarti",
      generatedScript: "Hello everyone",
      persona: "Aarti India",
      tone: "Warm",
      pitch: 1.0,
      speed: 1.0,
      creditsUsed: 5,
      consentVerified: false,
      engine: "gemini-3.8-flash",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("voiceGenerations").doc("vg_1").set({
      userId: BOB_UID,
      prompt: "Hello Aarti",
      generatedScript: "Namaste, welcome to DG AI.",
      persona: "Aarti India",
      tone: "Warm",
      pitch: 1.1,
      speed: 0.95,
      creditsUsed: 5,
      consentVerified: true,
      engine: "gemini-3.8-flash",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Video generation
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("videoGenerations").doc("vid_1").set({
      userId: BOB_UID,
      prompt: "Neon futuristic skyline",
      title: "Neon Skyline",
      summary: "Flying vehicles above violet skyline.",
      style: "Cinematic 8K",
      aspectRatio: "16:9 Landscape",
      durationSeconds: 15,
      cameraMotion: "Orbital tracking",
      lighting: "Neon magenta and cyan",
      status: "COMPLETED",
      creditsUsed: 20,
      sceneCount: 3,
      scenesText: "Scene 1 | Scene 2 | Scene 3",
      engine: "gemini-3.8-flash",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Image generation
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("imageGenerations").doc("img_1").set({
      userId: BOB_UID,
      prompt: "Purple moon temple",
      aspectRatio: "1:1",
      status: "COMPLETED",
      creditsUsed: 10,
      engine: "gemini-nano-banana-2.1",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Subscription requires explicitConsentAccepted == true
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("subscriptions").doc("sub_bad").set({
      userId: BOB_UID,
      planId: "starter",
      planName: "Starter",
      priceInr: 99,
      monthlyCredits: 150,
      explicitConsentAccepted: false,
      autoRenewEnabled: true,
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("subscriptions").doc("sub_1").set({
      userId: BOB_UID,
      planId: "starter",
      planName: "Starter",
      priceInr: 99,
      monthlyCredits: 150,
      explicitConsentAccepted: true,
      autoRenewEnabled: false,
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Credit ledger immutable on update
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("creditTransactions").doc("tx_1").set({
      userId: BOB_UID,
      type: "PLAN_GRANT",
      amountDelta: 150,
      balanceAfter: 190,
      description: "Starter Plan ₹99/mo activated",
      planId: "starter",
      createdAt: past,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("creditTransactions").doc("tx_1").update({
      amountDelta: 9999,
    })
  );

  // List subcollection works for owner
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).collection("voiceGenerations").get());
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).collection("videoGenerations").get());
});
