import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import {
  FieldValue,
  Timestamp,
  getFirestore,
  type DocumentData,
} from "firebase-admin/firestore";
import { onDocumentWritten } from "firebase-functions/v2/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";

initializeApp();
const db = getFirestore();

const ALLOWED_SERVICE_TYPES = new Set([
  "grooming",
  "walking",
  "boarding",
  "vet",
  "training",
  "sitting",
]);

function requireAuthUid(request: { auth?: { uid: string } | null }): string {
  if (!request.auth?.uid) {
    throw new HttpsError("unauthenticated", "Please sign in to continue.");
  }
  return request.auth.uid;
}

function requireNonEmptyString(value: unknown, fieldName: string): string {
  if (typeof value !== "string" || value.trim().length === 0) {
    throw new HttpsError(
      "invalid-argument",
      `Missing or invalid ${fieldName}.`,
    );
  }
  return value.trim();
}

/**
 * Keeps providers/{providerId}.startingPriceInr strictly derived from its services.
 */
export const syncProviderStartingPrice = onDocumentWritten(
  "providers/{providerId}/services/{serviceId}",
  async (event) => {
    const { providerId } = event.params;
    const providerRef = db.collection("providers").doc(providerId);
    const providerSnap = await providerRef.get();
    if (!providerSnap.exists) return;

    const servicesSnap = await providerRef.collection("services").get();
    let minPrice: number | null = null;
    for (const doc of servicesSnap.docs) {
      const price = doc.get("priceInr");
      if (typeof price === "number" && price > 0) {
        if (minPrice === null || price < minPrice) {
          minPrice = price;
        }
      }
    }

    await providerRef.update({
      startingPriceInr: minPrice,
      updatedAt: FieldValue.serverTimestamp(),
    });
  },
);

/**
 * Creates a waiting booking request atomically.
 * IMPORTANT: Deliberately omits ownerPhone from the booking document until confirmation.
 */
export const createBookingRequest = onCall(async (request) => {
  const ownerUid = requireAuthUid(request);
  const providerUid = requireNonEmptyString(
    request.data?.providerUid,
    "providerUid",
  );
  const serviceId = requireNonEmptyString(request.data?.serviceId, "serviceId");
  const slotId = requireNonEmptyString(request.data?.slotId, "slotId");
  const petId = requireNonEmptyString(request.data?.petId, "petId");
  const rawNote =
    typeof request.data?.note === "string" ? request.data.note.trim() : "";
  const ownerNote = rawNote.slice(0, 300);

  if (providerUid.startsWith("example-")) {
    throw new HttpsError(
      "failed-precondition",
      "Example listings cannot be booked.",
    );
  }
  if (providerUid === ownerUid) {
    throw new HttpsError(
      "failed-precondition",
      "You cannot book your own listing.",
    );
  }

  const userRef = db.collection("users").doc(ownerUid);
  const petRef = userRef.collection("pets").doc(petId);
  const providerRef = db.collection("providers").doc(providerUid);
  const serviceRef = providerRef.collection("services").doc(serviceId);
  const slotRef = providerRef.collection("openTimes").doc(slotId);
  const bookingRef = db.collection("bookings").doc();

  await db.runTransaction(async (tx) => {
    const [userSnap, petSnap, providerSnap, serviceSnap, slotSnap] =
      await Promise.all([
        tx.get(userRef),
        tx.get(petRef),
        tx.get(providerRef),
        tx.get(serviceRef),
        tx.get(slotRef),
      ]);

    if (!userSnap.exists) {
      throw new HttpsError(
        "failed-precondition",
        "Please complete your profile (name and phone number) before booking.",
      );
    }
    const userData = userSnap.data() as DocumentData;
    const ownerPhone =
      typeof userData.phone === "string" ? userData.phone.trim() : "";
    const ownerName =
      typeof userData.name === "string" && userData.name.trim().length > 0
        ? userData.name.trim()
        : "Pet Owner";

    if (ownerPhone.length < 7) {
      throw new HttpsError(
        "failed-precondition",
        "Please add your phone number in Account before sending a booking request.",
      );
    }

    if (!petSnap.exists) {
      throw new HttpsError("not-found", "Selected pet was not found.");
    }
    if (!providerSnap.exists || providerSnap.get("isActive") === false) {
      throw new HttpsError("not-found", "This provider is no longer available.");
    }
    if (!serviceSnap.exists) {
      throw new HttpsError("not-found", "Selected service was not found.");
    }
    if (!slotSnap.exists) {
      throw new HttpsError(
        "not-found",
        "This open time slot is no longer available.",
      );
    }

    const slotData = slotSnap.data() as DocumentData;
    if (slotData.status !== "open") {
      throw new HttpsError(
        "failed-precondition",
        "This time slot has already been booked.",
      );
    }

    const providerData = providerSnap.data() as DocumentData;
    if (!ALLOWED_SERVICE_TYPES.has(providerData.serviceType)) {
      throw new HttpsError("failed-precondition", "Invalid provider service type.");
    }

    const existingQuery = db
      .collection("bookings")
      .where("ownerUid", "==", ownerUid)
      .where("providerUid", "==", providerUid)
      .where("slotId", "==", slotId)
      .where("status", "==", "waiting");
    const existingSnap = await tx.get(existingQuery);
    if (!existingSnap.empty) {
      throw new HttpsError(
        "already-exists",
        "You already have a waiting request for this time slot.",
      );
    }

    const serviceData = serviceSnap.data() as DocumentData;
    const petData = petSnap.data() as DocumentData;
    const now = FieldValue.serverTimestamp();

    tx.set(bookingRef, {
      ownerUid,
      providerUid,
      slotId,
      status: "waiting",
      ownerName,
      ownerNote,
      // ownerPhone is intentionally NOT written while waiting!
      ownerDeleted: false,
      providerDeleted: false,
      reviewSubmitted: false,
      serviceSnapshot: {
        serviceId,
        name: serviceData.name,
        durationMinutes: serviceData.durationMinutes,
        priceInr: serviceData.priceInr,
      },
      petSnapshot: {
        petId,
        name: petData.name,
        type: petData.type,
        breed: petData.breed ?? "",
        age: petData.age ?? "",
        notes: petData.notes ?? "",
        weightKg: typeof petData.weightKg === "string" ? petData.weightKg : "",
        allergies: typeof petData.allergies === "string" ? petData.allergies : "",
        behaviorTags: Array.isArray(petData.behaviorTags)
          ? petData.behaviorTags.slice(0, 6)
          : [],
      },
      providerSnapshot: {
        businessName: providerData.businessName,
        area: providerData.area,
        serviceType: providerData.serviceType,
        cancellationPolicy:
          typeof providerData.cancellationPolicy === "string"
            ? providerData.cancellationPolicy
            : "",
        preVisitChecklist:
          typeof providerData.preVisitChecklist === "string"
            ? providerData.preVisitChecklist
            : "",
        slotDateKey: slotData.dateKey,
        slotTimeLabel: slotData.timeLabel,
        slotStartAt:
          slotData.startAt instanceof Timestamp
            ? slotData.startAt
            : Timestamp.now(),
      },
      createdAt: now,
      updatedAt: now,
    });
  });

  return { bookingId: bookingRef.id };
});

/**
 * Confirms one waiting booking request atomically:
 * - Marks the slot as booked (one confirmed booking per slot).
 * - Copies the pet owner's phone number onto the confirmed booking ONLY now.
 * - Automatically declines all other waiting requests for the same slot.
 */
export const confirmBooking = onCall(async (request) => {
  const providerUid = requireAuthUid(request);
  const bookingId = requireNonEmptyString(request.data?.bookingId, "bookingId");

  const bookingRef = db.collection("bookings").doc(bookingId);
  let autoDeclinedCount = 0;

  await db.runTransaction(async (tx) => {
    const bookingSnap = await tx.get(bookingRef);
    if (!bookingSnap.exists) {
      throw new HttpsError("not-found", "Booking request not found.");
    }
    const booking = bookingSnap.data() as DocumentData;
    if (booking.providerUid !== providerUid) {
      throw new HttpsError(
        "permission-denied",
        "Only the provider can confirm this booking request.",
      );
    }
    if (booking.status !== "waiting") {
      throw new HttpsError(
        "failed-precondition",
        "Only waiting requests can be confirmed.",
      );
    }

    const slotRef = db
      .collection("providers")
      .doc(providerUid)
      .collection("openTimes")
      .doc(booking.slotId);
    const ownerRef = db.collection("users").doc(booking.ownerUid);

    const competingQuery = db
      .collection("bookings")
      .where("providerUid", "==", providerUid)
      .where("slotId", "==", booking.slotId)
      .where("status", "==", "waiting");

    const [slotSnap, ownerSnap, competingSnap] = await Promise.all([
      tx.get(slotRef),
      tx.get(ownerRef),
      tx.get(competingQuery),
    ]);

    if (!slotSnap.exists) {
      throw new HttpsError(
        "failed-precondition",
        "This open time slot was removed.",
      );
    }
    if (slotSnap.get("status") !== "open") {
      throw new HttpsError(
        "failed-precondition",
        "This time slot is already confirmed for another booking.",
      );
    }

    const ownerPhone =
      ownerSnap.exists && typeof ownerSnap.get("phone") === "string"
        ? ownerSnap.get("phone").trim()
        : "";
    const ownerName =
      ownerSnap.exists &&
      typeof ownerSnap.get("name") === "string" &&
      ownerSnap.get("name").trim().length > 0
        ? ownerSnap.get("name").trim()
        : booking.ownerName ?? "Pet Owner";

    const now = FieldValue.serverTimestamp();

    tx.update(slotRef, {
      status: "booked",
      updatedAt: now,
    });

    tx.update(bookingRef, {
      status: "confirmed",
      ownerName,
      ownerPhone,
      confirmedAt: now,
      updatedAt: now,
    });

    for (const doc of competingSnap.docs) {
      if (doc.id !== bookingId) {
        tx.update(doc.ref, {
          status: "declined",
          declineReason: "This time slot was confirmed for another booking.",
          respondedAt: now,
          updatedAt: now,
        });
        autoDeclinedCount += 1;
      }
    }
  });

  return { status: "confirmed", autoDeclinedCount };
});

/**
 * Provider declines a waiting booking request.
 */
export const declineBooking = onCall(async (request) => {
  const providerUid = requireAuthUid(request);
  const bookingId = requireNonEmptyString(request.data?.bookingId, "bookingId");
  const rawReason =
    typeof request.data?.reason === "string" ? request.data.reason.trim() : "";
  const reason = rawReason.slice(0, 240) || "The provider declined this request.";

  const bookingRef = db.collection("bookings").doc(bookingId);

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(bookingRef);
    if (!snap.exists) {
      throw new HttpsError("not-found", "Booking request not found.");
    }
    const booking = snap.data() as DocumentData;
    if (booking.providerUid !== providerUid) {
      throw new HttpsError(
        "permission-denied",
        "Only the provider can decline this request.",
      );
    }
    if (booking.status !== "waiting") {
      throw new HttpsError(
        "failed-precondition",
        "Only waiting requests can be declined.",
      );
    }
    const now = FieldValue.serverTimestamp();
    tx.update(bookingRef, {
      status: "declined",
      declineReason: reason,
      respondedAt: now,
      updatedAt: now,
    });
  });

  return { status: "declined" };
});

/**
 * Pet owner cancels a booking request ONLY while it is still waiting.
 */
export const cancelBooking = onCall(async (request) => {
  const ownerUid = requireAuthUid(request);
  const bookingId = requireNonEmptyString(request.data?.bookingId, "bookingId");

  const bookingRef = db.collection("bookings").doc(bookingId);

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(bookingRef);
    if (!snap.exists) {
      throw new HttpsError("not-found", "Booking request not found.");
    }
    const booking = snap.data() as DocumentData;
    if (booking.ownerUid !== ownerUid) {
      throw new HttpsError(
        "permission-denied",
        "Only the pet owner can cancel this booking request.",
      );
    }
    if (booking.status !== "waiting") {
      throw new HttpsError(
        "failed-precondition",
        "You can only cancel a booking while it is still waiting.",
      );
    }
    const now = FieldValue.serverTimestamp();
    tx.update(bookingRef, {
      status: "cancelled",
      cancelledAt: now,
      updatedAt: now,
    });
  });

  return { status: "cancelled" };
});

/**
 * Provider marks a confirmed booking as completed.
 */
export const completeBooking = onCall(async (request) => {
  const providerUid = requireAuthUid(request);
  const bookingId = requireNonEmptyString(request.data?.bookingId, "bookingId");

  const bookingRef = db.collection("bookings").doc(bookingId);

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(bookingRef);
    if (!snap.exists) {
      throw new HttpsError("not-found", "Booking not found.");
    }
    const booking = snap.data() as DocumentData;
    if (booking.providerUid !== providerUid) {
      throw new HttpsError(
        "permission-denied",
        "Only the provider can mark this booking as completed.",
      );
    }
    if (booking.status !== "confirmed") {
      throw new HttpsError(
        "failed-precondition",
        "Only confirmed bookings can be marked as completed.",
      );
    }
    // All Firestore transaction reads MUST happen before writes.
    const ownerRef = db.collection("users").doc(booking.ownerUid);
    const ownerSnap = await tx.get(ownerRef);

    const now = FieldValue.serverTimestamp();
    tx.update(bookingRef, {
      status: "completed",
      completedAt: now,
      updatedAt: now,
    });

    // Award +10 loyalty points to the pet owner on completion.
    if (ownerSnap.exists) {
      tx.update(ownerRef, {
        loyaltyPoints: FieldValue.increment(10),
        updatedAt: now,
      });
    }
  });

  return { status: "completed" };
});

/**
 * Provider saves a post-visit Service Report / Pet Diary entry (mood, food, medicine, notes).
 */
export const saveServiceReport = onCall(async (request) => {
  const providerUid = requireAuthUid(request);
  const bookingId = requireNonEmptyString(request.data?.bookingId, "bookingId");
  const mood =
    typeof request.data?.mood === "string"
      ? request.data.mood.trim().slice(0, 60)
      : "";
  const food =
    typeof request.data?.food === "string"
      ? request.data.food.trim().slice(0, 120)
      : "";
  const medicine =
    typeof request.data?.medicine === "string"
      ? request.data.medicine.trim().slice(0, 120)
      : "";
  const notes =
    typeof request.data?.notes === "string"
      ? request.data.notes.trim().slice(0, 400)
      : "";

  const bookingRef = db.collection("bookings").doc(bookingId);
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(bookingRef);
    if (!snap.exists) {
      throw new HttpsError("not-found", "Booking not found.");
    }
    const booking = snap.data() as DocumentData;
    if (booking.providerUid !== providerUid) {
      throw new HttpsError(
        "permission-denied",
        "Only the provider can write a service report.",
      );
    }
    if (booking.status !== "confirmed" && booking.status !== "completed") {
      throw new HttpsError(
        "failed-precondition",
        "Service reports can only be added to confirmed or completed bookings.",
      );
    }
    const now = FieldValue.serverTimestamp();
    tx.update(bookingRef, {
      serviceReport: { mood, food, medicine, notes, updatedAt: now },
      updatedAt: now,
    });
  });

  return { saved: true };
});

/**
 * Provider removes an unbooked open time slot and auto-declines waiting requests on it.
 */
export const removeOpenTime = onCall(async (request) => {
  const providerUid = requireAuthUid(request);
  const slotId = requireNonEmptyString(request.data?.slotId, "slotId");

  const slotRef = db
    .collection("providers")
    .doc(providerUid)
    .collection("openTimes")
    .doc(slotId);
  let declinedCount = 0;

  await db.runTransaction(async (tx) => {
    const slotSnap = await tx.get(slotRef);
    if (!slotSnap.exists) {
      throw new HttpsError("not-found", "Time slot not found.");
    }
    if (slotSnap.get("status") === "booked") {
      throw new HttpsError(
        "failed-precondition",
        "Cannot remove a time slot that has a confirmed booking.",
      );
    }

    const waitingQuery = db
      .collection("bookings")
      .where("providerUid", "==", providerUid)
      .where("slotId", "==", slotId)
      .where("status", "==", "waiting");
    const waitingSnap = await tx.get(waitingQuery);

    const now = FieldValue.serverTimestamp();
    for (const doc of waitingSnap.docs) {
      tx.update(doc.ref, {
        status: "declined",
        declineReason: "The provider removed this time slot.",
        respondedAt: now,
        updatedAt: now,
      });
      declinedCount += 1;
    }

    tx.delete(slotRef);
  });

  return { removed: true, declinedCount };
});

const MAX_BATCH_WRITES = 400;

async function commitInChunks(
  ops: Array<(batch: FirebaseFirestore.WriteBatch) => void>,
) {
  for (let i = 0; i < ops.length; i += MAX_BATCH_WRITES) {
    const batch = db.batch();
    const chunk = ops.slice(i, i + MAX_BATCH_WRITES);
    for (const apply of chunk) {
      apply(batch);
    }
    await batch.commit();
  }
}

async function deleteCollectionDocs(
  collectionRef: FirebaseFirestore.CollectionReference,
) {
  const snap = await collectionRef.get();
  await commitInChunks(
    snap.docs.map((doc) => (batch) => {
      batch.delete(doc.ref);
    }),
  );
}

/**
 * Pet owner submits a 1-5 star review for a completed booking.
 * One review per booking (doc ID = bookingId) and updates provider averageRating/reviewCount atomically.
 */
export const submitReview = onCall(async (request) => {
  const ownerUid = requireAuthUid(request);
  const bookingId = requireNonEmptyString(request.data?.bookingId, "bookingId");
  const rating = request.data?.rating;
  if (
    typeof rating !== "number" ||
    !Number.isInteger(rating) ||
    rating < 1 ||
    rating > 5
  ) {
    throw new HttpsError(
      "invalid-argument",
      "Rating must be a whole number between 1 and 5.",
    );
  }
  const rawComment =
    typeof request.data?.comment === "string" ? request.data.comment.trim() : "";
  const comment = rawComment.slice(0, 400);

  const bookingRef = db.collection("bookings").doc(bookingId);

  let updatedAverage = rating;
  let updatedCount = 1;

  await db.runTransaction(async (tx) => {
    const bookingSnap = await tx.get(bookingRef);
    if (!bookingSnap.exists) {
      throw new HttpsError("not-found", "Booking not found.");
    }
    const booking = bookingSnap.data() as DocumentData;
    if (booking.ownerUid !== ownerUid) {
      throw new HttpsError(
        "permission-denied",
        "Only the pet owner who booked this service can submit a review.",
      );
    }
    if (booking.status !== "completed") {
      throw new HttpsError(
        "failed-precondition",
        "You can only review a completed booking.",
      );
    }
    if (booking.reviewSubmitted === true) {
      throw new HttpsError(
        "already-exists",
        "You have already reviewed this booking.",
      );
    }

    const providerUid = booking.providerUid as string;
    const providerRef = db.collection("providers").doc(providerUid);
    const reviewRef = providerRef.collection("reviews").doc(bookingId);

    const [providerSnap, existingReviewSnap] = await Promise.all([
      tx.get(providerRef),
      tx.get(reviewRef),
    ]);
    if (existingReviewSnap.exists) {
      throw new HttpsError(
        "already-exists",
        "You have already reviewed this booking.",
      );
    }

    const now = FieldValue.serverTimestamp();
    const authorName =
      typeof booking.ownerName === "string" && booking.ownerName.trim().length > 0
        ? booking.ownerName.trim()
        : "Pet Owner";

    tx.set(reviewRef, {
      bookingId,
      authorName,
      rating,
      comment,
      petName: booking.petSnapshot?.name ?? "",
      serviceName: booking.serviceSnapshot?.name ?? "",
      createdAt: now,
    });

    tx.update(bookingRef, {
      reviewSubmitted: true,
      reviewRating: rating,
      reviewedAt: now,
      updatedAt: now,
    });

    if (providerSnap.exists) {
      const prevCount =
        typeof providerSnap.get("reviewCount") === "number"
          ? providerSnap.get("reviewCount")
          : 0;
      const prevAvg =
        typeof providerSnap.get("averageRating") === "number"
          ? providerSnap.get("averageRating")
          : 0;
      updatedCount = prevCount + 1;
      updatedAverage =
        Math.round(((prevAvg * prevCount + rating) / updatedCount) * 10) / 10;

      tx.update(providerRef, {
        averageRating: updatedAverage,
        reviewCount: updatedCount,
        updatedAt: now,
      });
    }
  });

  return {
    submitted: true,
    averageRating: updatedAverage,
    reviewCount: updatedCount,
  };
});

/**
 * Deletes the caller's account safely:
 * - Removes profile, pets, saved providers, listing, services, and open times.
 * - Cancels waiting bookings made as pet owner; declines waiting requests received as provider.
 * - Anonymizes personal contact info on past/confirmed bookings so the other party keeps non-identifying history.
 * - Deletes the Firebase Auth user record.
 */
export const deleteAccount = onCall(async (request) => {
  const uid = requireAuthUid(request);

  const userRef = db.collection("users").doc(uid);
  const providerRef = db.collection("providers").doc(uid);

  // 1. Cancel waiting owner bookings, anonymize owner identity on history & any submitted reviews.
  const ownerBookingsSnap = await db
    .collection("bookings")
    .where("ownerUid", "==", uid)
    .get();
  if (!ownerBookingsSnap.empty) {
    const ops: Array<(batch: FirebaseFirestore.WriteBatch) => void> = [];
    for (const doc of ownerBookingsSnap.docs) {
      const status = doc.get("status");
      const updates: Record<string, unknown> = {
        ownerName: "Deleted user",
        ownerPhone: FieldValue.delete(),
        ownerDeleted: true,
        updatedAt: FieldValue.serverTimestamp(),
      };
      if (status === "waiting") {
        updates.status = "cancelled";
        updates.cancelledAt = FieldValue.serverTimestamp();
      }
      ops.push((batch) => batch.update(doc.ref, updates));

      if (doc.get("reviewSubmitted") === true && typeof doc.get("providerUid") === "string") {
        const reviewRef = db
          .collection("providers")
          .doc(doc.get("providerUid"))
          .collection("reviews")
          .doc(doc.id);
        ops.push((batch) =>
          batch.update(reviewRef, {
            authorName: "Deleted user",
          }),
        );
      }
    }
    await commitInChunks(ops);
  }

  // 2. Decline waiting provider requests & anonymize provider name on historical bookings.
  const providerBookingsSnap = await db
    .collection("bookings")
    .where("providerUid", "==", uid)
    .get();
  if (!providerBookingsSnap.empty) {
    await commitInChunks(
      providerBookingsSnap.docs.map((doc) => (batch) => {
        const status = doc.get("status");
        const updates: Record<string, unknown> = {
          "providerSnapshot.businessName": "Deleted provider",
          providerDeleted: true,
          updatedAt: FieldValue.serverTimestamp(),
        };
        if (status === "waiting") {
          updates.status = "declined";
          updates.declineReason = "This provider account was deleted.";
          updates.respondedAt = FieldValue.serverTimestamp();
        }
        batch.update(doc.ref, updates);
      }),
    );
  }

  // 3. Remove subcollections and root documents.
  await Promise.all([
    deleteCollectionDocs(userRef.collection("pets")),
    deleteCollectionDocs(userRef.collection("savedProviders")),
    deleteCollectionDocs(providerRef.collection("services")),
    deleteCollectionDocs(providerRef.collection("openTimes")),
    deleteCollectionDocs(providerRef.collection("reviews")),
    deleteCollectionDocs(providerRef.collection("customerNotes")),
  ]);

  const rootBatch = db.batch();
  rootBatch.delete(providerRef);
  rootBatch.delete(userRef);
  await rootBatch.commit();

  // 4. Delete Firebase Auth record.
  await getAuth().deleteUser(uid);

  return { deleted: true };
});
