const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "customer_alice_101";
const BOB_UID = "customer_bob_202";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCustomerPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    uid,
    fullName: "Ramesh Kumar Patel",
    phoneNumber: "+919876543210",
    email: "ramesh.patel@example.com",
    deliveryAddress: "Plot 14, Krishi Nagar, Near Canal Road",
    city: "Nashik",
    state: "Maharashtra",
    pinCode: "422001",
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read, list, create, update, or delete customers", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("customers").doc(ALICE_UID).set(validCustomerPayload(ALICE_UID));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("customers").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("customers").get());
  await assertFails(
    unauthDb.collection("customers").doc("new_guest_1").set(validCustomerPayload("new_guest_1"))
  );
  await assertFails(
    unauthDb.collection("customers").doc(ALICE_UID).update({
      fullName: "Hacked Name",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(unauthDb.collection("customers").doc(ALICE_UID).delete());
});

test("Owner can create, get, partially update, and delete their own customer profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create without optional email (omitted key mirrors Kotlin .filterValues { it != null })
  const createPayload = validCustomerPayload(ALICE_UID, {
    createdAt: created,
    updatedAt: created,
  });
  delete createPayload.email;

  await assertSucceeds(aliceDb.collection("customers").doc(ALICE_UID).set(createPayload));
  await assertSucceeds(aliceDb.collection("customers").doc(ALICE_UID).get());

  // Partial update mutable fields while preserving uid & createdAt
  await assertSucceeds(
    aliceDb.collection("customers").doc(ALICE_UID).update({
      fullName: "Ramesh K. Patel",
      email: "ramesh@example.com",
      deliveryAddress: "Survey 42, Green Valley Farm",
      city: "Pune",
      state: "Maharashtra",
      pinCode: "411001",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Account deletion flow: owner can delete own profile
  await assertSucceeds(aliceDb.collection("customers").doc(ALICE_UID).delete());
});

test("PII isolation: authenticated user cannot read, list, create, update, or delete another customer", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("customers").doc(BOB_UID).set(validCustomerPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Listing all customers must always fail
  await assertFails(aliceDb.collection("customers").get());
  await assertFails(aliceDb.collection("customers").where("uid", "==", ALICE_UID).get());

  // Cross-user get, create, update, delete must fail
  await assertFails(aliceDb.collection("customers").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("customers").doc(BOB_UID).set(validCustomerPayload(BOB_UID))
  );
  await assertFails(
    aliceDb.collection("customers").doc(BOB_UID).update({
      fullName: "Cross User Edit",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("customers").doc(BOB_UID).delete());
});

test("Shadow updates & secret fields (password, otp, authToken, role, isAdmin) are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).set(
      validCustomerPayload(ALICE_UID, { otp: "123456" })
    )
  );
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).set(
      validCustomerPayload(ALICE_UID, { password: "secret" })
    )
  );
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).set(
      validCustomerPayload(ALICE_UID, { authToken: "jwt-token" })
    )
  );
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).set(
      validCustomerPayload(ALICE_UID, { isAdmin: true })
    )
  );

  // Create valid record then attempt shadow field injection on update
  await assertSucceeds(
    aliceDb.collection("customers").doc(ALICE_UID).set(validCustomerPayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Schema validation rejects invalid PIN, phone, email, future timestamps, and immutable field tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Invalid PIN code
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).set(
      validCustomerPayload(ALICE_UID, { pinCode: "00012" })
    )
  );
  // Invalid phone number
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).set(
      validCustomerPayload(ALICE_UID, { phoneNumber: "abc" })
    )
  );
  // Invalid email format
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).set(
      validCustomerPayload(ALICE_UID, { email: "not-an-email" })
    )
  );
  // Spoofed UID inside payload
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).set(
      validCustomerPayload(BOB_UID)
    )
  );
  // Future timestamp tampering
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).set(
      validCustomerPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Create valid doc and verify createdAt and uid cannot be mutated
  await assertSucceeds(
    aliceDb.collection("customers").doc(ALICE_UID).set(validCustomerPayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).update({
      uid: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  // Value poisoning on allowlisted key (oversized fullName)
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).update({
      fullName: "A".repeat(120),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Default deny blocks arbitrary collections outside customers", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("admins").doc(ALICE_UID).set({ admin: true }));
  await assertFails(aliceDb.collection("other_collection").doc("doc1").get());
});
