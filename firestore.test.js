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
const ADMIN_UID = "admin_uid_789";
const ADMIN_EMAIL = "polsatsejmwojtaszko1@gmail.com";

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

test("Unauthenticated users cannot read or write profiles or shipments", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("shipments").get());
});

test("Authenticated user can create and update own CUSTOMER profile, cannot escalate role", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.pl", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alicja Nowak",
      email: "alice@example.pl",
      role: "CUSTOMER",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      phone: "+48 600 100 200",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Role escalation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access is denied; verified admin can read profiles", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      fullName: "Jan Kowalski",
      email: "bob@example.pl",
      role: "CUSTOMER",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.pl", email_verified: true }).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());

  const spoofAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofAdminDb.collection("users").doc(BOB_UID).get());

  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(realAdminDb.collection("users").doc(BOB_UID).get());
});

test("Owner can create, list, and update status of own shipments", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.pl", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shipments").doc("2612190001112223").set({
      userId: ALICE_UID,
      trackingNumber: "2612190001112223",
      status: "AWAITING_DROPOFF",
      senderCity: "Warszawa",
      recipientName: "Piotr Nowak",
      recipientCity: "Kraków",
      pricePln: 17.99,
      labelFormat: "PRINTABLE_PDF",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("shipments").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shipments").doc("2612190001112223").update({
      status: "DELIVERED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
