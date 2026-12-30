const assert = require("node:assert/strict");
const { test, before } = require("node:test");
const admin = require("firebase-admin");

const PROJECT_ID = "forpet-dev-local";
const REGION = "us-central1";
const AUTH_URL = "http://127.0.0.1:9099";
const FN_URL = `http://127.0.0.1:5001/${PROJECT_ID}/${REGION}`;

if (!admin.apps.length) {
  admin.initializeApp({ projectId: PROJECT_ID });
}
const db = admin.firestore();

async function createUser(email, password) {
  const res = await fetch(
    `${AUTH_URL}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=demo-api-key`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email, password, returnSecureToken: true }),
    },
  );
  const json = await res.json();
  if (!res.ok) throw new Error(JSON.stringify(json));
  return { uid: json.localId, idToken: json.idToken };
}

async function callFn(name, idToken, data) {
  const res = await fetch(`${FN_URL}/${name}`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      ...(idToken ? { Authorization: `Bearer ${idToken}` } : {}),
    },
    body: JSON.stringify({ data }),
  });
  const json = await res.json();
  return { ok: res.ok, status: res.status, body: json };
}

before(async () => {
  // Ensure emulator host env vars are active for firebase-admin.
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST, "FIRESTORE_EMULATOR_HOST must be set");
});

test("full booking lifecycle: privacy reveal, auto-decline, role checks, slot removal, account deletion", async () => {
  const provider = await createUser("prov@forpet.test", "secret123");
  const ownerA = await createUser("ownera@forpet.test", "secret123");
  const ownerB = await createUser("ownerb@forpet.test", "secret123");

  const now = admin.firestore.Timestamp.now();

  // Seed profiles, pets, listing, service, and two open slots.
  await db.doc(`users/${provider.uid}`).set({
    name: "Kiran Provider",
    phone: "+919111111111",
    email: "prov@forpet.test",
    profileComplete: true,
    createdAt: now,
    updatedAt: now,
  });
  await db.doc(`users/${ownerA.uid}`).set({
    name: "Ananya Rao",
    phone: "+919222222222",
    email: "ownera@forpet.test",
    profileComplete: true,
    createdAt: now,
    updatedAt: now,
  });
  await db.doc(`users/${ownerB.uid}`).set({
    name: "Rahul Verma",
    phone: "+919333333333",
    email: "ownerb@forpet.test",
    profileComplete: true,
    createdAt: now,
    updatedAt: now,
  });

  await db.doc(`users/${ownerA.uid}/pets/petA`).set({
    name: "Bruno",
    type: "Dog",
    breed: "Golden Retriever",
    age: "3 years",
    notes: "Loves treats",
    createdAt: now,
    updatedAt: now,
  });
  await db.doc(`users/${ownerB.uid}/pets/petB`).set({
    name: "Milo",
    type: "Cat",
    breed: "Persian",
    age: "2 years",
    notes: "Shy",
    createdAt: now,
    updatedAt: now,
  });

  await db.doc(`providers/${provider.uid}`).set({
    ownerUid: provider.uid,
    businessName: "Happy Tails Kukatpally",
    description: "Reliable neighborhood walks and care in Kukatpally.",
    area: "Kukatpally",
    serviceType: "walking",
    startingPriceInr: 350,
    approvalStatus: "approved",
    isActive: true,
    createdAt: now,
    updatedAt: now,
  });
  await db.doc(`providers/${provider.uid}/services/svc1`).set({
    name: "Morning Walk",
    durationMinutes: 45,
    priceInr: 350,
    createdAt: now,
    updatedAt: now,
  });
  const futureSlot1 = admin.firestore.Timestamp.fromMillis(Date.now() + 2 * 60 * 60 * 1000);
  const futureSlot2 = admin.firestore.Timestamp.fromMillis(Date.now() + 3 * 60 * 60 * 1000);
  await db.doc(`providers/${provider.uid}/openTimes/slot1`).set({
    dateKey: "2026-12-26",
    timeLabel: "10:00 AM",
    startAt: futureSlot1,
    status: "open",
    createdAt: now,
  });
  await db.doc(`providers/${provider.uid}/openTimes/slot2`).set({
    dateKey: "2026-12-26",
    timeLabel: "11:30 AM",
    startAt: futureSlot2,
    status: "open",
    createdAt: now,
  });

  // 1. Example provider must be rejected.
  const exRes = await callFn("createBookingRequest", ownerA.idToken, {
    providerUid: "example-grooming",
    serviceId: "s1",
    slotId: "t1",
    petId: "petA",
  });
  assert.equal(exRes.ok, false);

  // 2. Owner A and Owner B both request slot1 (Owner A includes a booking note).
  const reqA = await callFn("createBookingRequest", ownerA.idToken, {
    providerUid: provider.uid,
    serviceId: "svc1",
    slotId: "slot1",
    petId: "petA",
    note: "Please ring the bell twice.",
  });
  assert.equal(reqA.ok, true, JSON.stringify(reqA.body));
  const bookingAId = reqA.body.result.bookingId;

  const reqB = await callFn("createBookingRequest", ownerB.idToken, {
    providerUid: provider.uid,
    serviceId: "svc1",
    slotId: "slot1",
    petId: "petB",
  });
  assert.equal(reqB.ok, true, JSON.stringify(reqB.body));
  const bookingBId = reqB.body.result.bookingId;

  // 3. Phone number must NOT exist on waiting bookings!
  const snapAWaiting = await db.doc(`bookings/${bookingAId}`).get();
  assert.equal(snapAWaiting.get("status"), "waiting");
  assert.equal(snapAWaiting.get("ownerPhone"), undefined);
  assert.equal(snapAWaiting.get("petSnapshot.name"), "Bruno");
  assert.equal(snapAWaiting.get("serviceSnapshot.priceInr"), 350);
  assert.equal(snapAWaiting.get("ownerNote"), "Please ring the bell twice.");

  // Cannot review a waiting booking.
  assert.equal(
    (await callFn("submitReview", ownerA.idToken, { bookingId: bookingAId, rating: 5, comment: "Too early" })).ok,
    false,
  );

  // 4. Role enforcement: Owner cannot confirm; Provider cannot cancel.
  assert.equal((await callFn("confirmBooking", ownerA.idToken, { bookingId: bookingAId })).ok, false);
  assert.equal((await callFn("cancelBooking", provider.idToken, { bookingId: bookingAId })).ok, false);

  // 5. Provider confirms Owner A -> slot1 booked, Owner A gets phone revealed, Owner B auto-declined!
  const conf = await callFn("confirmBooking", provider.idToken, { bookingId: bookingAId });
  assert.equal(conf.ok, true, JSON.stringify(conf.body));
  assert.equal(conf.body.result.autoDeclinedCount, 1);

  const [snapAConf, contactASnap, snapBDecl, slot1Snap] = await Promise.all([
    db.doc(`bookings/${bookingAId}`).get(),
    db.doc(`bookings/${bookingAId}/private/contact`).get(),
    db.doc(`bookings/${bookingBId}`).get(),
    db.doc(`providers/${provider.uid}/openTimes/slot1`).get(),
  ]);
  assert.equal(snapAConf.get("status"), "confirmed");
  assert.equal(snapAConf.get("ownerPhone"), undefined);
  assert.equal(contactASnap.get("ownerPhone"), "+919222222222");
  assert.equal(snapBDecl.get("status"), "declined");
  assert.equal(snapBDecl.get("ownerPhone"), undefined);
  assert.equal(slot1Snap.get("status"), "booked");

  // 6. Unrelated owner B cannot cancel Owner A's confirmed booking.
  assert.equal((await callFn("cancelBooking", ownerB.idToken, { bookingId: bookingAId })).ok, false);

  // 7. Provider cannot delete booked slot1.
  assert.equal((await callFn("removeOpenTime", provider.idToken, { slotId: "slot1" })).ok, false);

  // 8. Provider cannot write a service report before visit starts; once started, report & completion succeed (+10 loyalty points).
  const earlyRep = await callFn("saveServiceReport", provider.idToken, {
    bookingId: bookingAId,
    mood: "Too early",
  });
  assert.equal(earlyRep.ok, false);
  await db.doc(`bookings/${bookingAId}`).update({
    "providerSnapshot.slotStartAt": admin.firestore.Timestamp.fromMillis(Date.now() - 60_000),
  });
  const repRes = await callFn("saveServiceReport", provider.idToken, {
    bookingId: bookingAId,
    mood: "Happy",
    food: "Chicken treats",
    medicine: "None",
    notes: "Enjoyed the morning walk!",
  });
  assert.equal(repRes.ok, true, JSON.stringify(repRes.body));
  assert.equal(
    (await db.doc(`bookings/${bookingAId}`).get()).get("serviceReport.mood"),
    "Happy",
  );

  const comp = await callFn("completeBooking", provider.idToken, { bookingId: bookingAId });
  assert.equal(comp.ok, true);
  assert.equal((await db.doc(`bookings/${bookingAId}`).get()).get("status"), "completed");
  assert.equal((await db.doc(`users/${ownerA.uid}`).get()).get("loyaltyPoints"), 10);

  // 8b. Owner A reviews completed booking -> updates provider averageRating/reviewCount; duplicate rejected; wrong user rejected.
  assert.equal(
    (await callFn("submitReview", ownerB.idToken, { bookingId: bookingAId, rating: 1, comment: "Not my booking" })).ok,
    false,
  );
  const rev = await callFn("submitReview", ownerA.idToken, {
    bookingId: bookingAId,
    rating: 5,
    comment: "Bruno had a wonderful walk!",
  });
  assert.equal(rev.ok, true, JSON.stringify(rev.body));
  assert.equal(rev.body.result.averageRating, 5);
  assert.equal(rev.body.result.reviewCount, 1);
  assert.equal(
    (await callFn("submitReview", ownerA.idToken, { bookingId: bookingAId, rating: 4, comment: "Duplicate" })).ok,
    false,
  );
  const revSnap = await db.doc(`providers/${provider.uid}/reviews/${bookingAId}`).get();
  assert.equal(revSnap.get("rating"), 5);
  assert.equal(revSnap.get("comment"), "Bruno had a wonderful walk!");
  const provAfterRev = await db.doc(`providers/${provider.uid}`).get();
  assert.equal(provAfterRev.get("averageRating"), 5);
  assert.equal(provAfterRev.get("reviewCount"), 1);

  // 9. Remove unbooked slot2 auto-declines waiting requests on slot2.
  const reqSlot2 = await callFn("createBookingRequest", ownerB.idToken, {
    providerUid: provider.uid,
    serviceId: "svc1",
    slotId: "slot2",
    petId: "petB",
  });
  assert.equal(reqSlot2.ok, true);
  const slot2BookingId = reqSlot2.body.result.bookingId;

  const rem = await callFn("removeOpenTime", provider.idToken, { slotId: "slot2" });
  assert.equal(rem.ok, true);
  assert.equal(rem.body.result.declinedCount, 1);
  assert.equal((await db.doc(`bookings/${slot2BookingId}`).get()).get("status"), "declined");

  // 10. Verify public openTimes doc does NOT leak confirmedBookingId.
  assert.equal(slot1Snap.get("confirmedBookingId"), undefined);

  // 11. Same owner can request the SAME slotId at TWO DIFFERENT providers,
  //     but cannot send a duplicate waiting request at the SAME provider.
  const provider2 = await createUser("prov2@forpet.test", "secret123");
  const ownerC = await createUser("ownerc@forpet.test", "secret123");
  await db.doc(`users/${ownerC.uid}`).set({
    name: "Owner C",
    phone: "+919444444444",
    email: "ownerc@forpet.test",
    profileComplete: true,
    createdAt: now,
    updatedAt: now,
  });
  await db.doc(`users/${ownerC.uid}/pets/petC`).set({
    name: "Coco",
    type: "Dog",
    breed: "Beagle",
    age: "1 year",
    notes: "",
    createdAt: now,
    updatedAt: now,
  });
  await db.doc(`providers/${provider2.uid}`).set({
    ownerUid: provider2.uid,
    businessName: "Second Provider",
    description: "Second provider in Hyderabad.",
    area: "KPHB",
    serviceType: "grooming",
    startingPriceInr: 700,
    approvalStatus: "approved",
    isActive: true,
    createdAt: now,
    updatedAt: now,
  });
  await db.doc(`providers/${provider2.uid}/services/svc2`).set({
    name: "Bath",
    durationMinutes: 45,
    priceInr: 700,
    createdAt: now,
    updatedAt: now,
  });
  const sharedSlotId = "2026-12-27_1000";
  const futureSlotShared = admin.firestore.Timestamp.fromMillis(Date.now() + 24 * 60 * 60 * 1000);
  await db.doc(`providers/${provider.uid}/openTimes/${sharedSlotId}`).set({
    dateKey: "2026-12-27",
    timeLabel: "10:00 AM",
    startAt: futureSlotShared,
    status: "open",
    createdAt: now,
  });
  await db.doc(`providers/${provider2.uid}/openTimes/${sharedSlotId}`).set({
    dateKey: "2026-12-27",
    timeLabel: "10:00 AM",
    startAt: futureSlotShared,
    status: "open",
    createdAt: now,
  });

  const cProv1 = await callFn("createBookingRequest", ownerC.idToken, {
    providerUid: provider.uid,
    serviceId: "svc1",
    slotId: sharedSlotId,
    petId: "petC",
  });
  assert.equal(cProv1.ok, true, JSON.stringify(cProv1.body));

  const cProv1Dup = await callFn("createBookingRequest", ownerC.idToken, {
    providerUid: provider.uid,
    serviceId: "svc1",
    slotId: sharedSlotId,
    petId: "petC",
  });
  assert.equal(cProv1Dup.ok, false);

  const cProv2 = await callFn("createBookingRequest", ownerC.idToken, {
    providerUid: provider2.uid,
    serviceId: "svc2",
    slotId: sharedSlotId,
    petId: "petC",
  });
  assert.equal(cProv2.ok, true, JSON.stringify(cProv2.body));

  // 12. Delete Owner A's account with >400 docs -> chunked fresh batches succeed!
  const seedBatch1 = db.batch();
  for (let i = 0; i < 420; i++) {
    seedBatch1.set(db.doc(`users/${ownerA.uid}/pets/bulk_${i}`), {
      name: `Pet ${i}`,
      type: "Dog",
      breed: "Indi",
      age: "1",
      notes: "",
      createdAt: now,
      updatedAt: now,
    });
  }
  await seedBatch1.commit();

  const del = await callFn("deleteAccount", ownerA.idToken, {});
  assert.equal(del.ok, true, JSON.stringify(del.body));
  assert.equal((await db.doc(`users/${ownerA.uid}`).get()).exists, false);
  assert.equal((await db.doc(`users/${ownerA.uid}/pets/petA`).get()).exists, false);
  assert.equal((await db.doc(`users/${ownerA.uid}/pets/bulk_419`).get()).exists, false);
  const postDelBooking = await db.doc(`bookings/${bookingAId}`).get();
  assert.equal(postDelBooking.get("ownerName"), "Deleted user");
  assert.equal(postDelBooking.get("ownerPhone"), undefined);
  assert.equal(postDelBooking.get("ownerDeleted"), true);
  const postDelReview = await db.doc(`providers/${provider.uid}/reviews/${bookingAId}`).get();
  assert.equal(postDelReview.get("authorName"), "Deleted user");
  assert.equal(postDelReview.get("authorUid"), undefined);
});
