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

function validProfile(uid, ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    displayName: "Aarav Explorer",
    spawnZone: "VILLAGE",
    virtualCoins: 1500,
    level: 1,
    xp: 0,
    shirtColor: "#E86A33",
    pantsColor: "#283655",
    skinTone: "#C68642",
    hatStyle: "NONE",
    posX: -72.0,
    posZ: 12.0,
    missionsCompleted: 0,
    discoveredZones: ["VILLAGE"],
    inventoryItems: ["Village Map", "Masala Chai Flask"],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validProperty(uid, ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    catalogId: "plot_res_1",
    propertyName: "Sunrise Courtyard",
    propertyType: "LAND",
    builtHouseTier: "EMPTY",
    wallColor: "#F5E6CC",
    roofColor: "#C85A32",
    furnitureCount: 0,
    gardenEnabled: false,
    garageEnabled: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validVehicle(uid, ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    modelKey: "HATCHBACK",
    nickname: "Desi Cruiser",
    paintColor: "#E63946",
    accentColor: "#FFD166",
    speedUpgrade: 1,
    parkedZone: "VILLAGE",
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

test("Unauthenticated user: denied on profiles, properties, and vehicles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("properties").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("vehicles").get());
});

test("Authenticated owner: profile create, partial updates, and security guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfile(ALICE_UID)));
  await assertSucceeds(profileRef.get());

  // Cannot list top-level users collection
  await assertFails(aliceDb.collection("users").get());

  // Action 1: Customize appearance
  await assertSucceeds(
    profileRef.update({
      displayName: "Aarav Pro",
      shirtColor: "#2A9D8F",
      hatStyle: "TURBAN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action 2: Save progress & coins
  await assertSucceeds(
    profileRef.update({
      virtualCoins: 2000,
      xp: 150,
      posX: 45.5,
      posZ: -20.0,
      missionsCompleted: 1,
      discoveredZones: ["VILLAGE", "HIGHWAY", "CITY"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost/shadow field injection
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid future timestamp
  await assertFails(
    profileRef.update({
      virtualCoins: 3000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Authenticated owner: properties CRUD, build/customize update, and subcollection list", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const propsCol = aliceDb.collection("users").doc(ALICE_UID).collection("properties");

  // Empty subcollection list must succeed
  await assertSucceeds(propsCol.get());

  // Create owned property
  await assertSucceeds(propsCol.doc("plot_res_1").set(validProperty(ALICE_UID)));
  await assertSucceeds(propsCol.get());

  // Build house & customize colors/garden/garage
  await assertSucceeds(
    propsCol.doc("plot_res_1").update({
      builtHouseTier: "MODERN_HOUSE",
      wallColor: "#264653",
      roofColor: "#E76F51",
      furnitureCount: 6,
      gardenEnabled: true,
      garageEnabled: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating immutable catalogId
  await assertFails(
    propsCol.doc("plot_res_1").update({
      catalogId: "hacked_plot",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId 'id' field in create payload
  await assertFails(
    propsCol.doc("plot_res_2").set({
      ...validProperty(ALICE_UID),
      id: "plot_res_2",
    })
  );
});

test("Authenticated owner: vehicles CRUD and customization", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const vehiclesCol = aliceDb.collection("users").doc(ALICE_UID).collection("vehicles");

  await assertSucceeds(vehiclesCol.get());
  await assertSucceeds(vehiclesCol.doc("veh_starter").set(validVehicle(ALICE_UID)));

  // Customize paint & upgrade engine
  await assertSucceeds(
    vehiclesCol.doc("veh_starter").update({
      nickname: "Saffron Bolt",
      paintColor: "#F4A261",
      speedUpgrade: 3,
      parkedZone: "CITY",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject out-of-bounds speedUpgrade
  await assertFails(
    vehiclesCol.doc("veh_starter").update({
      speedUpgrade: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Alice cannot read or modify Bob's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfile(BOB_UID));
    await db.collection("users").doc(BOB_UID).collection("properties").doc("bob_prop").set(validProperty(BOB_UID));
    await db.collection("users").doc(BOB_UID).collection("vehicles").doc("bob_veh").set(validVehicle(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ displayName: "Hacked", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("properties").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("vehicles").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("properties").doc("bob_prop").delete());
});
