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
const ALICE_EMAIL = "syn@gmail.com";
const MOM_UID = "mom_uid_456";
const MOM_EMAIL = "mama@gmail.com";
const STRANGER_UID = "stranger_uid_999";
const STRANGER_EMAIL = "obcy@gmail.com";
const ADMIN_UID = "admin_uid_789";
const ADMIN_EMAIL = "polsatsejmwojtaszko1@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function buildSharedShipmentPayload(now, overrides = {}) {
  return {
    trackingNumber: "2612190001112223",
    senderUid: ALICE_UID,
    senderAccountEmail: ALICE_EMAIL,
    senderName: "Jan Kowalski",
    senderStreet: "ul. Marszałkowska 10",
    senderZip: "00-001",
    senderCity: "Warszawa",
    senderPhone: "600100200",
    senderEmail: ALICE_EMAIL,
    recipientName: "Anna Kowalska",
    recipientStreet: "ul. Długa 5",
    recipientZip: "30-002",
    recipientCity: "Kraków",
    recipientPhone: "600300400",
    recipientEmail: MOM_EMAIL,
    shipmentType: "PARCEL",
    deliveryMethod: "LOCKER_STANDARD",
    parcelSize: "B",
    weightKg: 2.5,
    fragile: false,
    codAmountPln: 0,
    pricePln: 16.99,
    labelFormat: "DIGITAL_QR",
    digitalCode: "123456789",
    physicalLabelAttached: false,
    status: "AWAITING_DROPOFF",
    currentLocationText: "Oczekuje na nadanie (Warszawa)",
    destinationCode: "PL/KR3",
    regionCode: "R30",
    notes: "",
    referenceNumber: "",
    maskRecipientPhone: true,
    createdAt: now,
    updatedAt: now,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write profiles or shipments", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("shipments").get());
  await assertFails(db.collection("shipments").doc("2612190001112223").get());
  await assertFails(db.collection("shipments").where("recipientEmail", "==", MOM_EMAIL).get());
});

test("Authenticated user can create and update own CUSTOMER profile, cannot escalate role", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alicja Nowak",
      email: ALICE_EMAIL,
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

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user profile access is denied; verified admin can read profiles", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(MOM_UID).set({
      userId: MOM_UID,
      fullName: "Mama Kowalska",
      email: MOM_EMAIL,
      role: "CUSTOMER",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  await assertFails(aliceDb.collection("users").doc(MOM_UID).get());

  const spoofAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofAdminDb.collection("users").doc(MOM_UID).get());

  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(realAdminDb.collection("users").doc(MOM_UID).get());
});

test("Shared shipments: sender creates parcel for recipient Gmail; verified recipient receives it; stranger & spoof denied", async () => {
  const senderDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const momDb = testEnv.authenticatedContext(MOM_UID, { email: MOM_EMAIL, email_verified: true }).firestore();
  const unverifiedMomDb = testEnv.authenticatedContext(MOM_UID, { email: MOM_EMAIL, email_verified: false }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: STRANGER_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 3000);
  const docId = "2612190001112223";

  // Sender creates shared shipment addressed to Mom's Gmail
  await assertSucceeds(
    senderDb.collection("shipments").doc(docId).set(buildSharedShipmentPayload(now))
  );

  // Sender can query own sent shipments
  await assertSucceeds(
    senderDb.collection("shipments").where("senderUid", "==", ALICE_UID).get()
  );

  // Mom (verified Gmail) can query & read incoming shipments addressed to her email
  await assertSucceeds(
    momDb.collection("shipments").where("recipientEmail", "==", MOM_EMAIL).get()
  );
  await assertSucceeds(momDb.collection("shipments").doc(docId).get());

  // Unverified email spoof for Mom's email is denied
  await assertFails(
    unverifiedMomDb.collection("shipments").where("recipientEmail", "==", MOM_EMAIL).get()
  );

  // Stranger cannot read Mom's parcel or run unfiltered list query
  await assertFails(strangerDb.collection("shipments").doc(docId).get());
  await assertFails(strangerDb.collection("shipments").get());
  await assertFails(strangerDb.collection("shipments").where("recipientEmail", "==", MOM_EMAIL).get());

  // Mom (recipient) cannot mutate sender's parcel fields or spoof senderUid create
  await assertFails(
    momDb.collection("shipments").doc(docId).update({
      status: "DELIVERED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    strangerDb.collection("shipments").doc("2612190001112224").set(
      buildSharedShipmentPayload(now, {
        trackingNumber: "2612190001112224",
        senderUid: ALICE_UID,
      })
    )
  );

  // Sender cannot spoof courier/delivery statuses; can confirm label before staff intake
  await assertFails(
    senderDb.collection("shipments").doc(docId).update({
      status: "DELIVERED",
      currentLocationText: "Automat Zipp KRK",
      pickupDeadlineAtMs: Date.now() + 72 * 3600 * 1000,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    senderDb.collection("shipments").doc(docId).update({
      status: "SORTING",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    senderDb.collection("shipments").doc(docId).update({
      status: "ACCEPTED",
      physicalLabelAttached: true,
      currentLocationText: "Punkt Zipp Warszawa",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Admin can promote staff with dual Sortownia+Kurier or Admin permissions and manage any shipment", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const momDb = testEnv.authenticatedContext(MOM_UID, { email: MOM_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 4000);
  const docId = "2612199998887776";

  await assertSucceeds(
    momDb.collection("users").doc(MOM_UID).set({
      userId: MOM_UID,
      fullName: "Pracownik Zipp",
      email: MOM_EMAIL,
      role: "CUSTOMER",
      canSort: false,
      canDeliver: false,
      adminAccess: false,
      accountActive: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user cannot self-grant sorting/courier/admin flags
  await assertFails(
    momDb.collection("users").doc(MOM_UID).update({
      canSort: true,
      canDeliver: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin grants BOTH Sorting + Courier to Mom's account
  await assertSucceeds(
    adminDb.collection("users").doc(MOM_UID).update({
      role: "SORTING_WORKER",
      canSort: true,
      canDeliver: true,
      adminAccess: false,
      accountActive: true,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Alice creates a shipment addressed to stranger (not Mom)
  await assertSucceeds(
    aliceDb.collection("shipments").doc(docId).set(
      buildSharedShipmentPayload(now, {
        trackingNumber: docId,
        recipientEmail: STRANGER_EMAIL,
      })
    )
  );

  // Dual-role staff (Mom) can read shipments database, update sorting and courier statuses, but CANNOT delete
  await assertSucceeds(momDb.collection("shipments").get());
  await assertSucceeds(
    momDb.collection("shipments").doc(docId).update({
      status: "SORTING",
      currentLocationText: "Sortownia Zipp",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    momDb.collection("shipments").doc(docId).update({
      status: "OUT_FOR_DELIVERY",
      currentLocationText: "Kurier w trasie",
      updatedAt: new Date(Date.now() - 250),
    })
  );
  await assertFails(momDb.collection("shipments").doc(docId).delete());

  // Admin can promote Mom to Admin, and Admin can delete any shipment
  await assertSucceeds(
    adminDb.collection("users").doc(MOM_UID).update({
      role: "ADMIN",
      adminAccess: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(momDb.collection("shipments").doc(docId).delete());
});
