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
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

function futureDate() {
  return new Date(Date.now() + 60000);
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

test("Unauthenticated user: denied across users, lists, shareCodes, items, coupons, expenses", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("lists").get());
  await assertFails(unauthDb.collection("shareCodes").doc("MERCATO1").get());
  await assertFails(
    unauthDb.collection("lists").doc("list_1").collection("items").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      activeListId: "list_1",
      selectedChains: ["Esselunga"],
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("UserProfile: owner create/read/update succeeds; cross-user & ghost field & future timestamp rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Rossi",
      activeListId: "list_alice",
      selectedChains: ["Esselunga", "Lidl", "Conad"],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      selectedChains: ["Esselunga", "Lidl", "Eurospin", "Coop"],
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );

  // Ghost field & future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: futureDate(),
    })
  );
});

test("SharedGroceryList + ShareCodeInvite: create, share code join, member isolation, non-owner delete denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = pastDate(10000);

  // Alice creates her list
  await assertSucceeds(
    aliceDb.collection("lists").doc("list_1").set({
      ownerId: ALICE_UID,
      name: "Spesa Casa",
      shareCode: "CASA2026",
      memberUids: [ALICE_UID],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice registers shareCode invite
  await assertSucceeds(
    aliceDb.collection("shareCodes").doc("CASA2026").set({
      listId: "list_1",
      ownerId: ALICE_UID,
      listName: "Spesa Casa",
      createdAt: created,
    })
  );

  // Bob cannot list all shareCodes (anti-scraping)
  await assertFails(bobDb.collection("shareCodes").get());

  // Bob can look up the exact shareCode when Alice gives it to him
  await assertSucceeds(bobDb.collection("shareCodes").doc("CASA2026").get());

  // Bob joins list_1 via valid shareCode
  await assertSucceeds(
    bobDb.collection("lists").doc("list_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(1000),
    })
  );

  // Bob can query lists where he is a member
  await assertSucceeds(
    bobDb.collection("lists").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Unfiltered query on lists fails
  await assertFails(bobDb.collection("lists").get());

  // Charlie (non-member) cannot read list_1
  await assertFails(charlieDb.collection("lists").doc("list_1").get());

  // Bob (member, not owner) cannot delete list_1
  await assertFails(bobDb.collection("lists").doc("list_1").delete());

  // Alice (owner) cannot have ownerId changed
  await assertFails(
    aliceDb.collection("lists").doc("list_1").update({
      ownerId: BOB_UID,
      updatedAt: pastDate(500),
    })
  );
});

test("CloudGroceryItem, CloudCoupon, CloudExpenseRecord: Kotlin-mirrored CRUD & rules parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("lists").doc("list_shared").set({
      ownerId: ALICE_UID,
      name: "Casa Condivisa",
      shareCode: "SHARE99",
      memberUids: [ALICE_UID],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("shareCodes").doc("SHARE99").set({
      listId: "list_shared",
      ownerId: ALICE_UID,
      listName: "Casa Condivisa",
      createdAt: created,
    })
  );
  await assertSucceeds(
    bobDb.collection("lists").doc("list_shared").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(5000),
    })
  );

  // Alice creates a CloudGroceryItem mirroring Kotlin write map (NO "id" key, "checked" not "isChecked")
  await assertSucceeds(
    aliceDb
      .collection("lists")
      .doc("list_shared")
      .collection("items")
      .doc("item_1")
      .set({
        listId: "list_shared",
        createdBy: ALICE_UID,
        memberUids: [ALICE_UID, BOB_UID],
        name: "Olio Extravergine Monini",
        price: 0.0,
        quantity: 1.0,
        unit: "L",
        category: "Dispensa",
        checked: false,
        storeLocation: "Lidl",
        estimatedPrice: 7.49,
        storePrices: { Esselunga: 8.29, Lidl: 7.49, Conad: 7.99 },
        discountAmount: 0.8,
        discountDetails: "Offerta Lidl -€0,80 rispetto a Esselunga",
        comparisonNotes: "Lidl: €7,49\nConad: €7,99\nEsselunga: €8,29",
        barcode: "8005510001234",
        createdAt: created,
        updatedAt: created,
      })
  );

  // @DocumentId "id" injection must fail
  await assertFails(
    aliceDb
      .collection("lists")
      .doc("list_shared")
      .collection("items")
      .doc("item_bad_id")
      .set({
        id: "item_bad_id",
        listId: "list_shared",
        createdBy: ALICE_UID,
        memberUids: [ALICE_UID, BOB_UID],
        name: "Pane",
        price: 0.0,
        quantity: 1.0,
        unit: "pz",
        category: "Pane e Forno",
        checked: false,
        storeLocation: "Esselunga",
        estimatedPrice: 1.5,
        storePrices: {},
        discountAmount: 0.0,
        discountDetails: "",
        comparisonNotes: "",
        barcode: "",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Bob queries items using array-contains filter (matches Kotlin)
  await assertSucceeds(
    bobDb
      .collection("lists")
      .doc("list_shared")
      .collection("items")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Unfiltered items list fails
  await assertFails(
    bobDb.collection("lists").doc("list_shared").collection("items").get()
  );

  // Bob marks item checked and confirms price
  await assertSucceeds(
    bobDb
      .collection("lists")
      .doc("list_shared")
      .collection("items")
      .doc("item_1")
      .update({
        checked: true,
        price: 7.29,
        updatedAt: pastDate(1000),
      })
  );

  // Charlie cannot read or write item
  await assertFails(
    charlieDb
      .collection("lists")
      .doc("list_shared")
      .collection("items")
      .doc("item_1")
      .get()
  );
  await assertFails(
    charlieDb
      .collection("lists")
      .doc("list_shared")
      .collection("items")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  // Coupons CRUD
  await assertSucceeds(
    aliceDb
      .collection("lists")
      .doc("list_shared")
      .collection("coupons")
      .doc("coupon_1")
      .set({
        listId: "list_shared",
        createdBy: ALICE_UID,
        memberUids: [ALICE_UID, BOB_UID],
        code: "LIDL10",
        description: "Sconto 10% su spesa minima",
        discountValue: 3.5,
        chain: "Lidl",
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    bobDb
      .collection("lists")
      .doc("list_shared")
      .collection("coupons")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Expense archive create + read
  await assertSucceeds(
    bobDb
      .collection("lists")
      .doc("list_shared")
      .collection("expenses")
      .doc("exp_1")
      .set({
        listId: "list_shared",
        createdBy: BOB_UID,
        memberUids: [ALICE_UID, BOB_UID],
        storeName: "Lidl",
        totalAmount: 24.8,
        savedAmount: 3.2,
        itemCount: 6,
        monthKey: "2026-12",
        summaryItems: ["Olio Extravergine Monini • €7,29"],
        createdAt: pastDate(500),
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("lists")
      .doc("list_shared")
      .collection("expenses")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
});
