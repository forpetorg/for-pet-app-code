import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { after, before, beforeEach, test } from "node:test";
import { fileURLToPath } from "node:url";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import {
  Timestamp,
  deleteDoc,
  doc,
  getDoc,
  serverTimestamp,
  setDoc,
  updateDoc,
  writeBatch,
} from "firebase/firestore";

const __dirname = dirname(fileURLToPath(import.meta.url));
const PROJECT_ID = "demo-forpet";
let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: readFileSync(resolve(__dirname, "../../firestore.rules"), "utf8"),
      host: "127.0.0.1",
      port: 8080,
    },
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  await testEnv?.cleanup();
});

const now = () => Timestamp.now();
const futureTs = (offsetMs) => Timestamp.fromMillis(Date.now() + offsetMs);
const pastTs = (offsetMs) => Timestamp.fromMillis(Date.now() - offsetMs);
const VALID_JPEG_DATA_URL = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/";

test("guests can browse approved active providers, services, and open times without signing in", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "providers/prov1"), {
      ownerUid: "prov1",
      businessName: "Happy Tails",
      description: "Trusted walking and pet care in Kukatpally.",
      area: "Kukatpally",
      serviceType: "walking",
      startingPriceInr: 350,
      isActive: true,
      approvalStatus: "approved",
      verificationSubmitted: true,
      createdAt: now(),
      updatedAt: now(),
    });
    await setDoc(doc(db, "providers/prov1/services/s1"), {
      name: "Morning Walk",
      durationMinutes: 45,
      priceInr: 350,
      createdAt: now(),
      updatedAt: now(),
    });
    await setDoc(doc(db, "providers/prov1/openTimes/slot1"), {
      dateKey: "2026-12-26",
      timeLabel: "10:00 AM",
      startAt: now(),
      status: "open",
      createdAt: now(),
    });
  });

  const guestDb = testEnv.unauthenticatedContext().firestore();
  const otherAuthDb = testEnv.authenticatedContext("ownerB").firestore();
  await assertSucceeds(getDoc(doc(guestDb, "providers/prov1")));
  await assertSucceeds(getDoc(doc(otherAuthDb, "providers/prov1")));
  await assertSucceeds(getDoc(doc(guestDb, "providers/prov1/services/s1")));
  await assertSucceeds(getDoc(doc(guestDb, "providers/prov1/openTimes/slot1")));
  await assertSucceeds(getDoc(doc(guestDb, "providers/prov1/reviews/r1")));

  // Direct client writes to reviews are strictly denied.
  const ownerDb = testEnv.authenticatedContext("ownerA").firestore();
  await assertFails(
    setDoc(doc(ownerDb, "providers/prov1/reviews/fake"), {
      rating: 5,
      comment: "Fake review",
    }),
  );
});

test("unapproved or inactive providers are hidden from guests/other users but readable by owner and staff", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "providers/provPending"), {
      ownerUid: "provPending",
      businessName: "Pending Paws",
      description: "Waiting for verification approval.",
      area: "Madhapur",
      serviceType: "sitting",
      startingPriceInr: null,
      isActive: false,
      approvalStatus: "pending",
      verificationSubmitted: true,
      createdAt: now(),
      updatedAt: now(),
    });
    await setDoc(doc(db, "providers/provPaused"), {
      ownerUid: "provPaused",
      businessName: "Paused Paws",
      description: "Approved but temporarily paused.",
      area: "Madhapur",
      serviceType: "sitting",
      startingPriceInr: null,
      isActive: false,
      approvalStatus: "approved",
      verificationSubmitted: true,
      createdAt: now(),
      updatedAt: now(),
    });
  });

  const guestDb = testEnv.unauthenticatedContext().firestore();
  const otherDb = testEnv.authenticatedContext("ownerA").firestore();
  const ownerDb = testEnv.authenticatedContext("provPending").firestore();
  const staffDb = testEnv.authenticatedContext("staff1", { staff: true }).firestore();

  await assertFails(getDoc(doc(guestDb, "providers/provPending")));
  await assertFails(getDoc(doc(otherDb, "providers/provPending")));
  await assertFails(getDoc(doc(guestDb, "providers/provPaused")));
  await assertSucceeds(getDoc(doc(ownerDb, "providers/provPending")));
  await assertSucceeds(getDoc(doc(staffDb, "providers/provPending")));
  await assertSucceeds(getDoc(doc(staffDb, "providers/provPaused")));
});

test("private user profiles, pets, and bookings are inaccessible to guests and other users", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "users/ownerA"), {
      name: "Ananya",
      phone: "+919000000001",
      email: "ananya@example.com",
      profileComplete: true,
      createdAt: now(),
      updatedAt: now(),
    });
    await setDoc(doc(db, "users/ownerA/pets/pet1"), {
      name: "Bruno",
      type: "Dog",
      breed: "Golden Retriever",
      age: "3 years",
      notes: "Friendly",
      createdAt: now(),
      updatedAt: now(),
    });
    await setDoc(doc(db, "bookings/b1"), {
      ownerUid: "ownerA",
      providerUid: "prov1",
      slotId: "slot1",
      status: "waiting",
    });
  });

  const guestDb = testEnv.unauthenticatedContext().firestore();
  const ownerBDb = testEnv.authenticatedContext("ownerB").firestore();
  const ownerADb = testEnv.authenticatedContext("ownerA").firestore();
  const prov1Db = testEnv.authenticatedContext("prov1").firestore();

  await assertFails(getDoc(doc(guestDb, "users/ownerA")));
  await assertFails(getDoc(doc(ownerBDb, "users/ownerA")));
  await assertSucceeds(getDoc(doc(ownerADb, "users/ownerA")));

  await assertFails(getDoc(doc(ownerBDb, "users/ownerA/pets/pet1")));
  await assertFails(getDoc(doc(prov1Db, "users/ownerA/pets/pet1")));
  await assertSucceeds(getDoc(doc(ownerADb, "users/ownerA/pets/pet1")));

  await assertFails(getDoc(doc(guestDb, "bookings/b1")));
  await assertFails(getDoc(doc(ownerBDb, "bookings/b1")));
  await assertSucceeds(getDoc(doc(ownerADb, "bookings/b1")));
  await assertSucceeds(getDoc(doc(prov1Db, "bookings/b1")));
});

test("bookings/{id}/private/contact enforces server-only write and time-bounded provider read", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "bookings/bValid/private/contact"), {
      ownerUid: "ownerA",
      providerUid: "prov1",
      ownerPhone: "+919000000001",
      status: "confirmed",
      expiresAt: futureTs(60 * 60 * 1000),
    });
    await setDoc(doc(db, "bookings/bExpired/private/contact"), {
      ownerUid: "ownerA",
      providerUid: "prov1",
      ownerPhone: "+919000000001",
      status: "confirmed",
      expiresAt: pastTs(60 * 1000),
    });
    await setDoc(doc(db, "bookings/bNotConfirmed/private/contact"), {
      ownerUid: "ownerA",
      providerUid: "prov1",
      ownerPhone: "+919000000001",
      status: "cancelled",
      expiresAt: futureTs(60 * 60 * 1000),
    });
  });

  const guestDb = testEnv.unauthenticatedContext().firestore();
  const otherDb = testEnv.authenticatedContext("other").firestore();
  const ownerDb = testEnv.authenticatedContext("ownerA").firestore();
  const provDb = testEnv.authenticatedContext("prov1").firestore();

  await assertFails(getDoc(doc(guestDb, "bookings/bValid/private/contact")));
  await assertFails(getDoc(doc(otherDb, "bookings/bValid/private/contact")));

  await assertSucceeds(getDoc(doc(ownerDb, "bookings/bValid/private/contact")));
  await assertSucceeds(getDoc(doc(ownerDb, "bookings/bExpired/private/contact")));

  await assertSucceeds(getDoc(doc(provDb, "bookings/bValid/private/contact")));
  await assertFails(getDoc(doc(provDb, "bookings/bExpired/private/contact")));
  await assertFails(getDoc(doc(provDb, "bookings/bNotConfirmed/private/contact")));

  // Client writes strictly denied
  await assertFails(
    setDoc(doc(ownerDb, "bookings/bValid/private/contact"), {
      ownerUid: "ownerA",
      providerUid: "prov1",
      ownerPhone: "+919000000001",
      status: "confirmed",
      expiresAt: futureTs(60 * 60 * 1000),
    }),
  );
  await assertFails(deleteDoc(doc(ownerDb, "bookings/bValid/private/contact")));
});

test("direct client writes to bookings and openTime status updates are strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "providers/prov1/openTimes/slot1"), {
      dateKey: "2026-12-26",
      timeLabel: "10:00 AM",
      startAt: now(),
      status: "open",
      createdAt: now(),
    });
  });

  const ownerDb = testEnv.authenticatedContext("ownerA").firestore();
  const provDb = testEnv.authenticatedContext("prov1").firestore();

  await assertFails(
    setDoc(doc(ownerDb, "bookings/fake"), {
      ownerUid: "ownerA",
      providerUid: "prov1",
      slotId: "slot1",
      status: "confirmed",
    }),
  );
  await assertFails(
    updateDoc(doc(provDb, "providers/prov1/openTimes/slot1"), {
      status: "booked",
    }),
  );
  await assertFails(
    deleteDoc(doc(provDb, "providers/prov1/openTimes/slot1")),
  );
  await assertFails(
    setDoc(doc(provDb, "providers/prov1/openTimes/slotWithLeak"), {
      dateKey: "2026-12-27",
      timeLabel: "10:00 AM",
      startAt: now(),
      status: "open",
      confirmedBookingId: "secret-booking-id",
      createdAt: now(),
    }),
  );
});

test("provider listing creation requires pending status, atomic verification doc, and prevents rating/approval spoofing", async () => {
  const provDb = testEnv.authenticatedContext("prov1").firestore();

  // Standalone create without private/verification fails
  await assertFails(
    setDoc(doc(provDb, "providers/prov1"), {
      ownerUid: "prov1",
      businessName: "KPHB Paws",
      description: "Daily walks and grooming in KPHB Colony.",
      area: "KPHB",
      serviceType: "walking",
      startingPriceInr: null,
      isActive: false,
      approvalStatus: "pending",
      verificationSubmitted: true,
      createdAt: now(),
      updatedAt: now(),
    }),
  );

  // Batch create with approved/active status fails
  {
    const badBatch = writeBatch(provDb);
    badBatch.set(doc(provDb, "providers/prov1"), {
      ownerUid: "prov1",
      businessName: "KPHB Paws",
      description: "Daily walks and grooming in KPHB Colony.",
      area: "KPHB",
      serviceType: "walking",
      startingPriceInr: null,
      isActive: true,
      approvalStatus: "approved",
      verificationSubmitted: true,
      createdAt: now(),
      updatedAt: now(),
    });
    badBatch.set(doc(provDb, "providers/prov1/private/verification"), {
      providerUid: "prov1",
      businessPhone: "+919000000010",
      verificationIdType: "pan",
      verificationRefLast4: "1234",
      submittedAt: now(),
    });
    await assertFails(badBatch.commit());
  }

  // Example prefix fails
  await assertFails(
    setDoc(doc(provDb, "providers/example-fake"), {
      ownerUid: "example-fake",
      businessName: "Fake Example",
      description: "Trying to spoof an example listing.",
      area: "Madhapur",
      serviceType: "vet",
      startingPriceInr: null,
      isActive: false,
      approvalStatus: "pending",
      verificationSubmitted: true,
      createdAt: now(),
      updatedAt: now(),
    }),
  );

  // Valid atomic WriteBatch create succeeds
  {
    const goodBatch = writeBatch(provDb);
    goodBatch.set(doc(provDb, "providers/prov1"), {
      ownerUid: "prov1",
      businessName: "KPHB Paws",
      description: "Daily walks and grooming in KPHB Colony.",
      area: "KPHB",
      serviceType: "walking",
      startingPriceInr: null,
      isActive: false,
      approvalStatus: "pending",
      verificationSubmitted: true,
      lat: 17.485,
      lng: 78.391,
      photoDataUrl: VALID_JPEG_DATA_URL,
      createdAt: now(),
      updatedAt: now(),
    });
    goodBatch.set(doc(provDb, "providers/prov1/private/verification"), {
      providerUid: "prov1",
      businessPhone: "+919000000010",
      verificationIdType: "pan",
      verificationRefLast4: "1234",
      submittedAt: now(),
      decision: "pending",
    });
    await assertSucceeds(goodBatch.commit());
  }

  // Non-staff owner cannot self-approve or spoof startingPriceInr or ratingSum
  await assertFails(
    updateDoc(doc(provDb, "providers/prov1"), {
      approvalStatus: "approved",
      isActive: true,
    }),
  );
  await assertFails(
    updateDoc(doc(provDb, "providers/prov1"), {
      startingPriceInr: 1,
    }),
  );
  await assertFails(
    updateDoc(doc(provDb, "providers/prov1"), {
      ratingSum: 500,
    }),
  );

  // Non-staff owner cannot spoof verification audit fields
  await assertFails(
    updateDoc(doc(provDb, "providers/prov1/private/verification"), {
      decision: "approved",
      reviewedByUid: "prov1",
    }),
  );

  // Staff can approve listing and verification
  const staffDb = testEnv.authenticatedContext("staff1", { staff: true }).firestore();
  await assertSucceeds(
    updateDoc(doc(staffDb, "providers/prov1"), {
      approvalStatus: "approved",
      isActive: true,
      rejectionReason: "",
      updatedAt: now(),
    }),
  );
  await assertSucceeds(
    updateDoc(doc(staffDb, "providers/prov1/private/verification"), {
      decision: "approved",
      reviewedByUid: "staff1",
      reviewedAt: now(),
      rejectionReason: "",
    }),
  );
});

test("approved reviewed provider with ratingSum can toggle isActive but cannot edit locked details or ratingSum", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "providers/prov1"), {
      ownerUid: "prov1",
      businessName: "Reviewed Paws",
      description: "Trusted walking and grooming in Jubilee Hills.",
      area: "Jubilee Hills",
      serviceType: "walking",
      startingPriceInr: 400,
      ratingSum: 9,
      averageRating: 4.5,
      reviewCount: 2,
      isActive: true,
      approvalStatus: "approved",
      verificationSubmitted: true,
      createdAt: now(),
      updatedAt: now(),
    });
  });

  const provDb = testEnv.authenticatedContext("prov1").firestore();
  await assertSucceeds(
    updateDoc(doc(provDb, "providers/prov1"), {
      isActive: false,
      updatedAt: now(),
    }),
  );
  await assertFails(
    updateDoc(doc(provDb, "providers/prov1"), {
      description: "Updated trusted walking and grooming in Jubilee Hills.",
      isActive: false,
      updatedAt: now(),
    }),
  );
  await assertFails(
    updateDoc(doc(provDb, "providers/prov1"), {
      businessName: "Renamed Paws",
      updatedAt: now(),
    }),
  );
  await assertFails(
    updateDoc(doc(provDb, "providers/prov1"), {
      ratingSum: 100,
    }),
  );
});

test("lat/lng co-occurrence and photoDataUrl validation are enforced across providers, pets, and lostPets", async () => {
  const provDb = testEnv.authenticatedContext("prov1").firestore();
  const ownerADb = testEnv.authenticatedContext("ownerA").firestore();

  // Partial lat without lng fails
  {
    const badGeoBatch = writeBatch(provDb);
    badGeoBatch.set(doc(provDb, "providers/prov1"), {
      ownerUid: "prov1",
      businessName: "Geo Test",
      description: "Testing partial geo coordinates rejection.",
      area: "KPHB",
      serviceType: "walking",
      startingPriceInr: null,
      isActive: false,
      approvalStatus: "pending",
      verificationSubmitted: true,
      lat: 17.4,
      createdAt: now(),
      updatedAt: now(),
    });
    badGeoBatch.set(doc(provDb, "providers/prov1/private/verification"), {
      providerUid: "prov1",
      businessPhone: "+919000000010",
      verificationIdType: "pan",
      verificationRefLast4: "1234",
      submittedAt: now(),
    });
    await assertFails(badGeoBatch.commit());
  }

  // Pet photoDataUrl rejects non-JPEG prefix and accepts valid JPEG data URL
  await assertFails(
    setDoc(doc(ownerADb, "users/ownerA/pets/badPhoto"), {
      name: "Milo",
      type: "Cat",
      breed: "Persian",
      age: "2 years",
      notes: "Shy",
      photoDataUrl: "https://evil.example.com/cat.png",
      createdAt: now(),
      updatedAt: now(),
    }),
  );
  await assertFails(
    setDoc(doc(ownerADb, "users/ownerA/pets/hugePhoto"), {
      name: "Milo",
      type: "Cat",
      breed: "Persian",
      age: "2 years",
      notes: "Shy",
      photoDataUrl: "data:image/jpeg;base64," + "A".repeat(130000),
      createdAt: now(),
      updatedAt: now(),
    }),
  );
  await assertSucceeds(
    setDoc(doc(ownerADb, "users/ownerA/pets/goodPhoto"), {
      name: "Milo",
      type: "Cat",
      breed: "Persian",
      age: "2 years",
      notes: "Shy",
      photoDataUrl: VALID_JPEG_DATA_URL,
      createdAt: now(),
      updatedAt: now(),
    }),
  );

  const ownerBDb = testEnv.authenticatedContext("ownerB").firestore();
  await assertFails(
    setDoc(doc(ownerBDb, "users/ownerA/pets/p2"), {
      name: "Bad",
      type: "Dog",
      breed: "",
      age: "1",
      notes: "",
      createdAt: now(),
      updatedAt: now(),
    }),
  );

  // lostPets photoDataUrl validation
  await assertFails(
    setDoc(doc(ownerADb, "lostPets/lpBad"), {
      reporterUid: "ownerA",
      petName: "Bruno",
      petType: "Dog",
      area: "Madhapur",
      description: "Lost near Mindspace gate.",
      contactPhone: "+919000000001",
      photoDataUrl: "data:image/png;base64,iVBORw0KGgo=",
      status: "lost",
      createdAt: serverTimestamp(),
    }),
  );
  await assertSucceeds(
    setDoc(doc(ownerADb, "lostPets/lpGood"), {
      reporterUid: "ownerA",
      petName: "Bruno",
      petType: "Dog",
      area: "Madhapur",
      description: "Lost near Mindspace gate.",
      contactPhone: "+919000000001",
      photoDataUrl: VALID_JPEG_DATA_URL,
      status: "lost",
      createdAt: serverTimestamp(),
    }),
  );
});

test("rejected provider can resubmit to pending and clear rejectionReason, but cannot self-approve", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "providers/prov1"), {
      ownerUid: "prov1",
      businessName: "Rejected Paws",
      description: "Needs updated verification reference.",
      area: "KPHB",
      serviceType: "walking",
      startingPriceInr: null,
      isActive: false,
      approvalStatus: "rejected",
      verificationSubmitted: true,
      rejectionReason: "Invalid PAN last 4.",
      createdAt: now(),
      updatedAt: now(),
    });
  });

  const provDb = testEnv.authenticatedContext("prov1").firestore();
  await assertFails(
    updateDoc(doc(provDb, "providers/prov1"), {
      approvalStatus: "approved",
      isActive: true,
      updatedAt: now(),
    }),
  );
  await assertFails(
    updateDoc(doc(provDb, "providers/prov1"), {
      approvalStatus: "pending",
      isActive: false,
      rejectionReason: "I fixed it myself",
      updatedAt: now(),
    }),
  );
  await assertSucceeds(
    updateDoc(doc(provDb, "providers/prov1"), {
      approvalStatus: "pending",
      isActive: false,
      rejectionReason: "",
      businessName: "Fixed Paws",
      updatedAt: now(),
    }),
  );
});

test("verificationProofs enforces privacy, schema, upload lock while pending/approved, and rejection unlock", async () => {
  const guestDb = testEnv.unauthenticatedContext().firestore();
  const otherDb = testEnv.authenticatedContext("ownerA").firestore();
  const provDb = testEnv.authenticatedContext("provProof").firestore();
  const staffDb = testEnv.authenticatedContext("staff1", { staff: true }).firestore();

  const validProof = {
    label: "Shop Front Photo",
    photoDataUrl: VALID_JPEG_DATA_URL,
    uploadedAt: serverTimestamp(),
  };

  // Before provider doc exists: owner can create and delete valid proof
  await assertSucceeds(
    setDoc(doc(provDb, "providers/provProof/verificationProofs/p1"), validProof),
  );
  await assertSucceeds(
    setDoc(doc(provDb, "providers/provProof/verificationProofs/pPng"), {
      label: "ID Proof PNG",
      photoDataUrl: "data:image/png;base64,iVBORw0KGgo=",
      uploadedAt: serverTimestamp(),
    }),
  );

  // Guests and other users cannot read or write
  await assertFails(getDoc(doc(guestDb, "providers/provProof/verificationProofs/p1")));
  await assertFails(getDoc(doc(otherDb, "providers/provProof/verificationProofs/p1")));
  await assertFails(
    setDoc(doc(otherDb, "providers/provProof/verificationProofs/pBad"), validProof),
  );
  // Owner and staff can read
  await assertSucceeds(getDoc(doc(provDb, "providers/provProof/verificationProofs/p1")));
  await assertSucceeds(getDoc(doc(staffDb, "providers/provProof/verificationProofs/p1")));

  // Invalid schemas fail
  await assertFails(
    setDoc(doc(provDb, "providers/provProof/verificationProofs/pExtra"), {
      ...validProof,
      extra: "nope",
    }),
  );
  await assertFails(
    setDoc(doc(provDb, "providers/provProof/verificationProofs/pShortLabel"), {
      ...validProof,
      label: "A",
    }),
  );
  await assertFails(
    setDoc(doc(provDb, "providers/provProof/verificationProofs/pBadMime"), {
      ...validProof,
      photoDataUrl: "data:image/svg+xml;base64,PHN2Zz4=",
    }),
  );
  await assertFails(
    setDoc(doc(provDb, "providers/provProof/verificationProofs/pHuge"), {
      ...validProof,
      photoDataUrl: "data:image/jpeg;base64," + "A".repeat(250000),
    }),
  );
  await assertFails(
    setDoc(doc(provDb, "providers/provProof/verificationProofs/pBadTime"), {
      ...validProof,
      uploadedAt: pastTs(60 * 1000),
    }),
  );

  // Updates are always denied
  await assertFails(
    updateDoc(doc(provDb, "providers/provProof/verificationProofs/p1"), {
      label: "Updated Label",
    }),
  );
  await assertFails(
    updateDoc(doc(staffDb, "providers/provProof/verificationProofs/p1"), {
      label: "Staff Updated",
    }),
  );

  // Owner can delete before provider doc exists
  await assertSucceeds(
    deleteDoc(doc(provDb, "providers/provProof/verificationProofs/pPng")),
  );

  // Pending with verificationSubmitted == false: owner can create proof
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "providers/provProof"), {
      ownerUid: "provProof",
      businessName: "Proof Paws",
      description: "Testing verification proof lock rules.",
      area: "KPHB",
      serviceType: "grooming",
      startingPriceInr: null,
      isActive: false,
      approvalStatus: "pending",
      verificationSubmitted: false,
      createdAt: now(),
      updatedAt: now(),
    });
  });
  await assertSucceeds(
    setDoc(doc(provDb, "providers/provProof/verificationProofs/pDraft"), validProof),
  );

  // Pending with verificationSubmitted == true: owner locked out of proofs AND details
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await updateDoc(doc(ctx.firestore(), "providers/provProof"), {
      verificationSubmitted: true,
    });
  });
  await assertFails(
    setDoc(doc(provDb, "providers/provProof/verificationProofs/pLocked"), validProof),
  );
  await assertFails(
    deleteDoc(doc(provDb, "providers/provProof/verificationProofs/p1")),
  );
  await assertFails(
    updateDoc(doc(provDb, "providers/provProof"), {
      description: "Trying to edit while pending review.",
      updatedAt: now(),
    }),
  );

  // Approved: owner still locked out of proofs; staff can delete proofs
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await updateDoc(doc(ctx.firestore(), "providers/provProof"), {
      approvalStatus: "approved",
      isActive: true,
    });
  });
  await assertFails(
    setDoc(doc(provDb, "providers/provProof/verificationProofs/pApproved"), validProof),
  );
  await assertFails(
    deleteDoc(doc(provDb, "providers/provProof/verificationProofs/p1")),
  );
  await assertSucceeds(
    deleteDoc(doc(staffDb, "providers/provProof/verificationProofs/pDraft")),
  );

  // Rejected: owner can create and delete proofs again
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await updateDoc(doc(ctx.firestore(), "providers/provProof"), {
      approvalStatus: "rejected",
      isActive: false,
      rejectionReason: "Blurry photo.",
    });
  });
  await assertSucceeds(
    setDoc(doc(provDb, "providers/provProof/verificationProofs/pResubmit"), validProof),
  );
  await assertSucceeds(
    deleteDoc(doc(provDb, "providers/provProof/verificationProofs/p1")),
  );
});

test("isFeatured and featuredUntil cannot be written or changed by clients", async () => {
  const provDb = testEnv.authenticatedContext("provFeat").firestore();
  const staffDb = testEnv.authenticatedContext("staff1", { staff: true }).firestore();

  // Create with isFeatured: true fails
  {
    const badBatch = writeBatch(provDb);
    badBatch.set(doc(provDb, "providers/provFeat"), {
      ownerUid: "provFeat",
      businessName: "Feature Paws",
      description: "Attempting to self-feature on create.",
      area: "Madhapur",
      serviceType: "grooming",
      startingPriceInr: null,
      isActive: false,
      approvalStatus: "pending",
      verificationSubmitted: true,
      isFeatured: true,
      createdAt: now(),
      updatedAt: now(),
    });
    badBatch.set(doc(provDb, "providers/provFeat/private/verification"), {
      providerUid: "provFeat",
      businessPhone: "+919000000022",
      verificationIdType: "pan",
      verificationRefLast4: "5678",
      submittedAt: now(),
    });
    await assertFails(badBatch.commit());
  }

  // Create with isFeatured: false and featuredUntil: null succeeds
  {
    const goodBatch = writeBatch(provDb);
    goodBatch.set(doc(provDb, "providers/provFeat"), {
      ownerUid: "provFeat",
      businessName: "Feature Paws",
      description: "Valid provider create with default featured fields.",
      area: "Madhapur",
      serviceType: "grooming",
      startingPriceInr: null,
      isActive: false,
      approvalStatus: "pending",
      verificationSubmitted: true,
      isFeatured: false,
      featuredUntil: null,
      createdAt: now(),
      updatedAt: now(),
    });
    goodBatch.set(doc(provDb, "providers/provFeat/private/verification"), {
      providerUid: "provFeat",
      businessPhone: "+919000000022",
      verificationIdType: "pan",
      verificationRefLast4: "5678",
      submittedAt: now(),
    });
    await assertSucceeds(goodBatch.commit());
  }

  // Update isFeatured or featuredUntil fails for owner AND staff clients
  await assertFails(
    updateDoc(doc(provDb, "providers/provFeat"), {
      isFeatured: true,
      updatedAt: now(),
    }),
  );
  await assertFails(
    updateDoc(doc(provDb, "providers/provFeat"), {
      featuredUntil: futureTs(7 * 24 * 60 * 60 * 1000),
      updatedAt: now(),
    }),
  );
  await assertFails(
    updateDoc(doc(staffDb, "providers/provFeat"), {
      isFeatured: true,
      updatedAt: now(),
    }),
  );
});


test("Section A audit: server-only chat writes, blocked direct deletes, gated unapproved subcollections, locked verification metadata", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "users/aliceAudit"), {
      name: "Alice",
      phone: "+919000000101",
      email: "alice@example.com",
      createdAt: now(),
      updatedAt: now(),
    });
    await setDoc(doc(db, "providers/provPendingAudit"), {
      businessName: "Pending Clinic",
      ownerName: "Dr P",
      serviceType: "clinic",
      area: "Kukatpally",
      description: "Test pending provider",
      approvalStatus: "pending",
      isActive: true,
      verificationSubmitted: true,
      createdAt: now(),
      updatedAt: now(),
    });
    await setDoc(doc(db, "providers/provPendingAudit/services/svc1"), {
      name: "Consult",
      priceInr: 400,
      durationMinutes: 30,
      createdAt: now(),
    });
    await setDoc(doc(db, "providers/provPendingAudit/openTimes/slot1"), {
      dateKey: "2027-01-10",
      timeLabel: "10:00 AM",
      startAt: futureTs(24 * 60 * 60 * 1000),
      status: "open",
      createdAt: now(),
    });
    await setDoc(doc(db, "providers/provApprovedAudit"), {
      businessName: "Approved Clinic",
      ownerName: "Dr A",
      serviceType: "clinic",
      area: "Madhapur",
      description: "Test approved provider",
      approvalStatus: "approved",
      isActive: true,
      verificationSubmitted: true,
      createdAt: now(),
      updatedAt: now(),
    });
    await setDoc(doc(db, "providers/provApprovedAudit/private/verification"), {
      providerUid: "provApprovedAudit",
      businessPhone: "+919000000102",
      verificationIdType: "pan",
      verificationRefLast4: "1234",
      submittedAt: now(),
    });
    await setDoc(doc(db, "bookings/bkAudit"), {
      ownerUid: "aliceAudit",
      providerUid: "provApprovedAudit",
      status: "confirmed",
    });
  });

  const aliceDb = testEnv.authenticatedContext("aliceAudit").firestore();
  const pendingOwnerDb = testEnv.authenticatedContext("provPendingAudit").firestore();
  const approvedOwnerDb = testEnv.authenticatedContext("provApprovedAudit").firestore();

  // Direct client delete of users/{uid} and providers/{id} must fail
  await assertFails(deleteDoc(doc(aliceDb, "users/aliceAudit")));
  await assertFails(deleteDoc(doc(approvedOwnerDb, "providers/provApprovedAudit")));

  // Direct client chat message create must fail (server-only)
  await assertFails(
    setDoc(doc(aliceDb, "bookings/bkAudit/messages/msg1"), {
      senderUid: "aliceAudit",
      senderName: "Alice",
      text: "Bypass test",
      createdAt: now(),
    }),
  );

  // Public/non-owner read of unapproved provider subcollections must fail
  await assertFails(getDoc(doc(aliceDb, "providers/provPendingAudit/services/svc1")));
  await assertFails(getDoc(doc(aliceDb, "providers/provPendingAudit/openTimes/slot1")));

  // Owner can still read their own pending provider subcollection
  await assertSucceeds(getDoc(doc(pendingOwnerDb, "providers/provPendingAudit/services/svc1")));

  // Approved provider cannot silently change verified phone/ID metadata
  await assertFails(
    updateDoc(doc(approvedOwnerDb, "providers/provApprovedAudit/private/verification"), {
      businessPhone: "+919999999999",
    }),
  );
});
