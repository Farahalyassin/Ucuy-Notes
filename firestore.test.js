const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_ucuy_123";
const BOB_UID = "bob_ucuy_456";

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

test("Unauthenticated user cannot read or write notes, todos, or transactions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Secret",
      content: "Body",
      category: "PENTING",
      pinned: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("todos").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get());
});

test("Notes CRUD respects ownership, schema, and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);
  const noteRef = aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1");

  await assertSucceeds(
    noteRef.set({
      userId: ALICE_UID,
      title: "Rencana Liburan",
      content: "Booking tiket dan hotel.",
      category: "PENTING",
      pinned: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List own empty/populated subcollection succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notes").get());

  // Valid partial update
  await assertSucceeds(
    noteRef.update({
      title: "Rencana Liburan Bali",
      pinned: false,
      updatedAt: updated,
    })
  );

  // Reject ghost field
  await assertFails(
    noteRef.update({
      isAdmin: true,
      updatedAt: updated,
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    noteRef.update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Reject @DocumentId collision field `id`
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_2").set({
      id: "note_2",
      userId: ALICE_UID,
      title: "Bad",
      content: "Has id field",
      category: "PRIBADI",
      pinned: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_3").set({
      userId: ALICE_UID,
      title: "Future",
      content: "Clock spoof",
      category: "IDE",
      pinned: false,
      createdAt: new Date(Date.now() + 120000),
      updatedAt: created,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").update({
      title: "Hacked",
      updatedAt: updated,
    })
  );

  // Owner delete
  await assertSucceeds(noteRef.delete());
});

test("Todos CRUD validates priority, optional dueDateMillis, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);
  const todoRef = aliceDb.collection("users").doc(ALICE_UID).collection("todos").doc("todo_1");

  // Without optional dueDateMillis
  await assertSucceeds(
    todoRef.set({
      userId: ALICE_UID,
      title: "Bayar listrik",
      details: "Token PLN 200rb",
      priority: "TINGGI",
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // With optional dueDateMillis
  await assertSucceeds(
    todoRef.update({
      completed: true,
      dueDateMillis: Date.now() + 86400000,
      updatedAt: updated,
    })
  );

  // Reject invalid priority
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("todos").doc("todo_bad").set({
      userId: ALICE_UID,
      title: "Bad task",
      details: "",
      priority: "URGENT",
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject empty title
  await assertFails(
    todoRef.update({
      title: "",
      updatedAt: updated,
    })
  );
});

test("Transactions CRUD validates positive amount and transaction type", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);
  const txRef = aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1");

  await assertSucceeds(
    txRef.set({
      userId: ALICE_UID,
      title: "Gaji Bulanan",
      note: "Transfer bank",
      type: "MASUK",
      category: "Gaji",
      amount: 5500000,
      occurredAtMillis: Date.now() - 3600000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    txRef.update({
      amount: 5600000,
      updatedAt: updated,
    })
  );

  // Reject zero or negative amount
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_zero").set({
      userId: ALICE_UID,
      title: "Zero",
      note: "",
      type: "KELUAR",
      category: "Makan",
      amount: 0,
      occurredAtMillis: Date.now() - 3600000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid type
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_type").set({
      userId: ALICE_UID,
      title: "Bad Type",
      note: "",
      type: "TRANSFER",
      category: "Lainnya",
      amount: 50000,
      occurredAtMillis: Date.now() - 3600000,
      createdAt: created,
      updatedAt: created,
    })
  );
});
