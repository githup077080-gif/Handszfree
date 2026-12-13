const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_heis_123";
const BOB_UID = "bob_heis_456";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write any HEIS user collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("identified_devices").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("diagnostic_reports").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("battery_samples").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("frequency_presets").get());
});

test("Authenticated owner: valid identified_device create & cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const validDevicePayload = {
    userId: ALICE_UID,
    manufacturer: "Sony",
    model: "WF-1000XM5",
    productFamily: "1000X Series",
    confidenceScore: 95,
    dataSourceStatus: "HYBRID_CATALOG_AND_AI",
    verifiedCatalogMatch: true,
    bluetoothVersion: "Bluetooth 5.3",
    codecsCsv: "LDAC, AAC, SBC, LC3",
    drivers: "8.4mm Dynamic Driver X",
    microphoneSpecs: "3 mics per bud + bone conduction",
    officialIpRating: "IPX4",
    ipRatingVerified: true,
    countryOfManufacture: "Malaysia",
    estimatedPriceUsd: "$299 MSRP",
    gamingCapabilities: "LC3 / LDAC",
    authenticityScore: 88,
    authenticityVerdict: "Catalog match verified",
    summary: "Sony flagship noise cancelling earbuds",
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("identified_devices").doc("dev_1").set(validDevicePayload)
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("identified_devices").get()
  );

  // Reject @DocumentId 'id' field leakage or ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("identified_devices").doc("dev_2").set({
      ...validDevicePayload,
      id: "dev_2",
    })
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("identified_devices").doc("dev_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("identified_devices").doc("dev_1").delete()
  );
});

test("Authenticated owner: diagnostic_reports with optional fields omitted succeeds; out-of-range fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("diagnostic_reports").doc("rep_1").set({
      userId: ALICE_UID,
      deviceName: "Sony WF-1000XM5",
      leftChannelOk: true,
      rightChannelOk: true,
      stereoPhaseOk: true,
      measuredLatencyMs: 145,
      ipRatingOfficial: "IPX4",
      aiSummary: "Balanced acoustic output.",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject out-of-range batteryPercent
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("diagnostic_reports").doc("rep_bad").set({
      userId: ALICE_UID,
      deviceName: "Bad",
      leftChannelOk: true,
      rightChannelOk: true,
      stereoPhaseOk: true,
      batteryPercent: 150,
      ipRatingOfficial: "Unknown",
      aiSummary: "Invalid",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Authenticated owner: battery_samples & frequency_presets validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("battery_samples").doc("bat_1").set({
      userId: ALICE_UID,
      deviceName: "Galaxy Buds3 Pro",
      deviceAddress: "AA:BB:CC:DD:EE:FF",
      batteryPercent: 84,
      recordedAtMs: Date.now() - 2000,
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("frequency_presets").doc("pre_1").set({
      userId: ALICE_UID,
      name: "PUBG Footsteps",
      frequencyHz: 3600.0,
      waveformName: "SINE",
      balance: 0.0,
      phaseInverted: false,
      eqSubBassDb: -2,
      eqBassDb: 0,
      eqMidDb: 2,
      eqPresenceDb: 5,
      eqTrebleDb: 3,
      bassBoostStrength: 180,
      voiceEnhanceMb: 650,
      gamingProfileId: "pubg_mobile",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject frequency out of 20..20000 range
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("frequency_presets").doc("pre_bad").set({
      userId: ALICE_UID,
      name: "Invalid Hz",
      frequencyHz: 5.0,
      waveformName: "SINE",
      balance: 0.0,
      phaseInverted: false,
      eqSubBassDb: 0,
      eqBassDb: 0,
      eqMidDb: 0,
      eqPresenceDb: 0,
      eqTrebleDb: 0,
      bassBoostStrength: 0,
      voiceEnhanceMb: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});
