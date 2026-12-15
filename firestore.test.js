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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Alice Green",
    verifiedIdentity: true,
    sellerPro: false,
    responseBadge: "Fast (<1h)",
    neighborhood: "Mission District",
    co2SavedKg: 14.5,
    waterSavedLiters: 1800,
    moneySavedUsd: 95.0,
    dealsCompleted: 3,
    ratingAvg: 4.9,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validListing(sellerId, ts) {
  return {
    sellerId,
    sellerName: "Alice Green",
    sellerVerified: true,
    sellerPro: false,
    title: "Vintage Olive Chore Jacket",
    description: "Organic cotton canvas chore coat in great condition.",
    category: "FASHION",
    brand: "Everlane",
    color: "Olive",
    condition: "GENTLY_USED",
    priceUsd: 38.0,
    originalRetailUsd: 120.0,
    co2SavedKg: 9.5,
    waterSavedLiters: 2700,
    neighborhood: "Mission District",
    distanceKm: 2,
    meetupSpot: "Valencia Public Library Locker",
    imageKey: "sample_jacket",
    aiVerified: true,
    bumped: false,
    status: "ACTIVE",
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("listings").where("status", "==", "ACTIVE").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("listings").doc("list_1").set(validListing(ALICE_UID, ts)));
});

test("User profile, wardrobe, and alerts enforce strict owner isolation and immutable fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ sellerPro: true, updatedAt: new Date(Date.now() - 1000) }));

  // Wardrobe CRUD + wearCount increment
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wardrobe").doc("w_1").set({
      userId: ALICE_UID,
      title: "Canvas Chore Coat",
      category: "FASHION",
      brand: "Everlane",
      color: "Olive",
      condition: "LIKE_NEW",
      purchasePriceUsd: 110,
      wearCount: 4,
      listedOnMarket: false,
      imageKey: "sample_jacket",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wardrobe").doc("w_1").update({
      wearCount: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("wardrobe").get());

  // Alerts CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("alerts").doc("a_1").set({
      userId: ALICE_UID,
      keyword: "headphones",
      category: "TECH",
      maxBudgetUsd: 120,
      radiusKm: 10,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("alerts").get());
});

test("Listings: seller create/update/bump, query alignment, shadow-update rejection, and buyer reserve", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.collection("listings").doc("list_1").set(validListing(ALICE_UID, ts)));

  // Reject @DocumentId `id` field in payload
  await assertFails(
    aliceDb.collection("listings").doc("list_bad").set({
      ...validListing(ALICE_UID, ts),
      id: "list_bad",
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("listings").doc("list_future").set(validListing(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Filtered queries succeed; unfiltered list fails
  await assertSucceeds(bobDb.collection("listings").where("status", "==", "ACTIVE").get());
  await assertSucceeds(aliceDb.collection("listings").where("sellerId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("listings").get());

  // Seller bump succeeds
  await assertSucceeds(
    aliceDb.collection("listings").doc("list_1").update({
      bumped: true,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Bob cannot hijack seller fields
  await assertFails(
    bobDb.collection("listings").doc("list_1").update({
      priceUsd: 1.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob can reserve active listing for escrow checkout
  await assertSucceeds(
    bobDb.collection("listings").doc("list_1").update({
      status: "RESERVED",
      buyerId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Escrow orders and swap proposals: participant isolation, terminal state lock, and exists check", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const ts = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.collection("listings").doc("list_1").set(validListing(ALICE_UID, ts)));

  // Bob creates escrow order referencing existing listing
  await assertSucceeds(
    bobDb.collection("orders").doc("order_1").set({
      listingId: "list_1",
      listingTitle: "Vintage Olive Chore Jacket",
      bundleCount: 1,
      buyerId: BOB_UID,
      sellerId: ALICE_UID,
      sellerName: "Alice Green",
      itemSubtotalUsd: 38.0,
      buyerProtectionFeeUsd: 2.65,
      shippingFeeUsd: 4.5,
      totalPaidUsd: 45.15,
      deliveryMethod: "COURIER_LABEL",
      fulfillmentInfo: "RELOOP-LBL-88412",
      escrowStatus: "HELD",
      co2SavedKg: 9.5,
      waterSavedLiters: 2700,
      retailSavingsUsd: 82.0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Charlie cannot read Bob/Alice order
  await assertFails(charlieDb.collection("orders").doc("order_1").get());
  await assertSucceeds(bobDb.collection("orders").where("buyerId", "==", BOB_UID).get());
  await assertSucceeds(aliceDb.collection("orders").where("sellerId", "==", ALICE_UID).get());

  // Seller marks shipped, buyer releases escrow, terminal state locked
  await assertSucceeds(
    aliceDb.collection("orders").doc("order_1").update({
      escrowStatus: "SHIPPED",
      fulfillmentInfo: "RELOOP-LBL-88412",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("orders").doc("order_1").update({
      escrowStatus: "RELEASED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Terminal state lock rejects further updates
  await assertFails(
    bobDb.collection("orders").doc("order_1").update({
      escrowStatus: "DISPUTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Swap proposal workflow
  await assertSucceeds(
    bobDb.collection("swaps").doc("swap_1").set({
      proposerId: BOB_UID,
      proposerName: "Bob Stone",
      recipientId: ALICE_UID,
      targetListingId: "list_1",
      targetTitle: "Vintage Olive Chore Jacket",
      offeredTitle: "Refurbished Sony Earbuds",
      offeredCondition: "LIKE_NEW",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("swaps").doc("swap_1").update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("swaps").doc("swap_1").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Optional imageUrl and listingIds stay compatible with older documents", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 10000);
  const photoUrl = "https://firebasestorage.googleapis.com/v0/b/reloop/o/jacket.jpg?alt=media";

  await assertSucceeds(
    aliceDb.collection("listings").doc("list_photo").set({
      ...validListing(ALICE_UID, ts),
      imageUrl: photoUrl,
    })
  );
  await assertFails(
    aliceDb.collection("listings").doc("list_long_photo").set({
      ...validListing(ALICE_UID, ts),
      imageUrl: `https://example.com/${"a".repeat(500)}`,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wardrobe").doc("w_photo").set({
      userId: ALICE_UID,
      title: "Canvas Chore Coat",
      category: "FASHION",
      brand: "Everlane",
      color: "Olive",
      condition: "LIKE_NEW",
      purchasePriceUsd: 110,
      wearCount: 4,
      listedOnMarket: false,
      imageKey: "sample_jacket",
      imageUrl: photoUrl,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(aliceDb.collection("listings").doc("list_bundle").set(validListing(ALICE_UID, ts)));
  await assertSucceeds(
    bobDb.collection("orders").doc("order_bundle").set({
      listingId: "list_bundle",
      listingIds: ["list_bundle", "list_extra"],
      listingTitle: "Vintage Olive Chore Jacket (+1 bundled)",
      bundleCount: 2,
      buyerId: BOB_UID,
      sellerId: ALICE_UID,
      sellerName: "Alice Green",
      itemSubtotalUsd: 70,
      buyerProtectionFeeUsd: 4.25,
      shippingFeeUsd: 3.5,
      totalPaidUsd: 77.75,
      deliveryMethod: "COURIER_LABEL",
      fulfillmentInfo: "RELOOP-LBL-88412",
      escrowStatus: "HELD",
      co2SavedKg: 12,
      waterSavedLiters: 3000,
      retailSavingsUsd: 90,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("orders").doc("order_bad_bundle").set({
      listingId: "list_bundle",
      listingIds: ["list_extra", "list_bundle"],
      listingTitle: "Mismatched bundle",
      bundleCount: 2,
      buyerId: BOB_UID,
      sellerId: ALICE_UID,
      sellerName: "Alice Green",
      itemSubtotalUsd: 70,
      buyerProtectionFeeUsd: 4.25,
      shippingFeeUsd: 3.5,
      totalPaidUsd: 77.75,
      deliveryMethod: "COURIER_LABEL",
      fulfillmentInfo: "RELOOP-LBL-88412",
      escrowStatus: "HELD",
      co2SavedKg: 12,
      waterSavedLiters: 3000,
      retailSavingsUsd: 90,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    bobDb.collection("orders").doc("order_bundle").update({
      escrowStatus: "RELEASED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Buyer can rate a released order once, and only the parties can read it", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const ts = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.collection("listings").doc("list_rate").set(validListing(ALICE_UID, ts)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).set(validProfile(BOB_UID, ts)));

  const heldOrder = {
    listingId: "list_rate",
    listingTitle: "Vintage Olive Chore Jacket",
    bundleCount: 1,
    buyerId: BOB_UID,
    sellerId: ALICE_UID,
    sellerName: "Alice Green",
    itemSubtotalUsd: 38,
    buyerProtectionFeeUsd: 2.65,
    shippingFeeUsd: 4.5,
    totalPaidUsd: 45.15,
    deliveryMethod: "SAFE_MEETUP",
    fulfillmentInfo: "Library locker",
    escrowStatus: "HELD",
    co2SavedKg: 9.5,
    waterSavedLiters: 2700,
    retailSavingsUsd: 82,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(bobDb.collection("orders").doc("order_held").set(heldOrder));
  const ratingWhileHeld = {
    orderId: "order_held",
    raterId: BOB_UID,
    rateeId: ALICE_UID,
    stars: 5,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertFails(bobDb.collection("ratings").doc("order_held_bob_456").set(ratingWhileHeld));

  await assertSucceeds(
    bobDb.collection("orders").doc("order_held").update({
      escrowStatus: "RELEASED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  const rating = {
    ...ratingWhileHeld,
    updatedAt: new Date(Date.now() - 500),
  };
  await assertFails(bobDb.collection("ratings").doc("wrong_id").set(rating));
  await assertSucceeds(bobDb.collection("ratings").doc("order_held_bob_456").set(rating));
  await assertFails(bobDb.collection("ratings").doc("order_held_bob_456").set(rating));
  await assertSucceeds(aliceDb.collection("ratings").doc("order_held_bob_456").get());
  await assertSucceeds(bobDb.collection("ratings").where("raterId", "==", BOB_UID).get());
  await assertSucceeds(aliceDb.collection("ratings").where("rateeId", "==", ALICE_UID).get());
  await assertFails(charlieDb.collection("ratings").doc("order_held_bob_456").get());
});

test("Disputes resolve to refund or release, and payments, GPS, billing, and swap listings stay optional", async () => {
  const { deleteField } = require("firebase/firestore");
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("listings").doc("list_gps").set({
      ...validListing(ALICE_UID, ts),
      latitude: 30.05,
      longitude: 31.25,
      distanceKm: 200,
    })
  );

  await assertSucceeds(aliceDb.collection("listings").doc("list_pay").set(validListing(ALICE_UID, ts)));
  await assertSucceeds(
    bobDb.collection("orders").doc("order_pay").set({
      listingId: "list_pay",
      listingTitle: "Vintage Olive Chore Jacket",
      bundleCount: 1,
      buyerId: BOB_UID,
      sellerId: ALICE_UID,
      sellerName: "Alice Green",
      itemSubtotalUsd: 38,
      buyerProtectionFeeUsd: 2.65,
      shippingFeeUsd: 4.5,
      totalPaidUsd: 45.15,
      deliveryMethod: "COURIER_LABEL",
      fulfillmentInfo: "RL12345678",
      escrowStatus: "HELD",
      paymentStatus: "AUTHORIZED",
      paymentBrand: "Visa",
      paymentLast4: "4242",
      trackingNumber: "RL12345678",
      shipFrom: "Mission District",
      shipTo: "Maadi",
      co2SavedKg: 9.5,
      waterSavedLiters: 2700,
      retailSavingsUsd: 82,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("orders").doc("order_pay").update({
      escrowStatus: "DISPUTED",
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("orders").doc("order_pay").update({
      escrowStatus: "REFUNDED",
      paymentStatus: "VOIDED",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertFails(
    bobDb.collection("orders").doc("order_pay").update({
      escrowStatus: "RELEASED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("listings").doc("list_hold").set(validListing(ALICE_UID, ts)));
  await assertSucceeds(
    bobDb.collection("listings").doc("list_hold").update({
      status: "RESERVED",
      buyerId: BOB_UID,
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("listings").doc("list_hold").update({
      status: "ACTIVE",
      buyerId: deleteField(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("listings").doc("list_dispute").set(validListing(ALICE_UID, ts)));
  await assertSucceeds(
    bobDb.collection("orders").doc("order_dispute").set({
      listingId: "list_dispute",
      listingTitle: "Vintage Olive Chore Jacket",
      bundleCount: 1,
      buyerId: BOB_UID,
      sellerId: ALICE_UID,
      sellerName: "Alice Green",
      itemSubtotalUsd: 38,
      buyerProtectionFeeUsd: 2.65,
      shippingFeeUsd: 0,
      totalPaidUsd: 40.65,
      deliveryMethod: "SAFE_MEETUP",
      fulfillmentInfo: "Library locker",
      escrowStatus: "HELD",
      co2SavedKg: 9.5,
      waterSavedLiters: 2700,
      retailSavingsUsd: 82,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("orders").doc("order_dispute").update({
      escrowStatus: "DISPUTED",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("orders").doc("order_dispute").update({
      escrowStatus: "RELEASED",
      paymentStatus: "CAPTURED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      sellerPro: true,
      subscriptionStatus: "ACTIVE",
      subscriptionPriceUsd: 9.99,
      fcmToken: "token-abc",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(bobDb.collection("listings").doc("list_offer").set(validListing(BOB_UID, ts)));
  await assertSucceeds(
    bobDb.collection("listings").doc("list_offer").update({
      status: "RESERVED",
      swapRecipientId: ALICE_UID,
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("swaps").doc("swap_offer").set({
      proposerId: BOB_UID,
      proposerName: "Bob Stone",
      recipientId: ALICE_UID,
      targetListingId: "list_gps",
      targetTitle: "Vintage Olive Chore Jacket",
      offeredTitle: "Vintage Olive Chore Jacket",
      offeredListingId: "list_offer",
      offeredCondition: "GENTLY_USED",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("listings").doc("list_offer").get());
  await assertSucceeds(
    aliceDb.collection("listings").doc("list_offer").update({
      status: "SOLD",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
