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

const CHAT_ALLOWED_BOOKING_STATUSES = new Set([
  "waiting",
  "confirmed",
  "completed",
]);

const DEFAULT_DURATION_MINUTES = 30;
const MAX_DURATION_MINUTES = 1440;
const PHONE_GRACE_MS = 24 * 60 * 60 * 1000;

function toMillis(value: unknown): number | null {
  if (value instanceof Timestamp) {
    return value.toMillis();
  }
  if (
    typeof value === "object" &&
    value !== null &&
    typeof (value as { toMillis?: unknown }).toMillis === "function"
  ) {
    const ms = (value as { toMillis: () => number }).toMillis();
    return typeof ms === "number" && Number.isFinite(ms) ? ms : null;
  }
  return null;
}

function validateDurationMinutes(value: unknown): number {
  if (
    typeof value !== "number" ||
    !Number.isFinite(value) ||
    value < 1 ||
    value > MAX_DURATION_MINUTES
  ) {
    throw new HttpsError(
      "failed-precondition",
      "Service duration must be between 1 and 1440 minutes.",
    );
  }
  return Math.round(value);
}

function intervalsOverlap(
  startAMs: number,
  endAMs: number,
  startBMs: number,
  endBMs: number,
): boolean {
  return startAMs < endBMs && startBMs < endAMs;
}

function resolveBookingIntervalMs(
  bookingData: DocumentData,
  fallbackDurationMinutes = DEFAULT_DURATION_MINUTES,
): { startMs: number; endMs: number } | null {
  const providerSnap = bookingData.providerSnapshot as Record<string, unknown> | undefined;
  const serviceSnap = bookingData.serviceSnapshot as Record<string, unknown> | undefined;
  const startMs = toMillis(providerSnap?.slotStartAt);
  if (startMs === null) return null;

  const explicitEndMs = toMillis(providerSnap?.slotEndAt);
  if (explicitEndMs !== null && explicitEndMs > startMs) {
    return { startMs, endMs: explicitEndMs };
  }

  const rawDuration = serviceSnap?.durationMinutes;
  const durationMinutes =
    typeof rawDuration === "number" && Number.isFinite(rawDuration) && rawDuration > 0
      ? rawDuration
      : fallbackDurationMinutes;
  return {
    startMs,
    endMs: startMs + durationMinutes * 60_000,
  };
}

function isSlotCoveredByOtherConfirmedBooking(
  slotId: string,
  slotStartMs: number | null,
  confirmedBookings: Array<{ id: string; data: DocumentData }>,
  cancelledBookingId: string,
): boolean {
  for (const other of confirmedBookings) {
    if (other.id === cancelledBookingId) continue;
    if (other.data.status !== "confirmed") continue;

    if (other.data.slotId === slotId) return true;
    const blocked = other.data.blockedSlotIds;
    if (Array.isArray(blocked) && blocked.includes(slotId)) return true;

    if (slotStartMs !== null) {
      const interval = resolveBookingIntervalMs(other.data);
      if (interval && slotStartMs >= interval.startMs && slotStartMs < interval.endMs) {
        return true;
      }
    }
  }
  return false;
}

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
  const expectedPriceInr =
    typeof request.data?.expectedPriceInr === "number" &&
    Number.isFinite(request.data.expectedPriceInr)
      ? request.data.expectedPriceInr
      : null;
  const expectedDurationMinutes =
    typeof request.data?.expectedDurationMinutes === "number" &&
    Number.isFinite(request.data.expectedDurationMinutes)
      ? Math.round(request.data.expectedDurationMinutes)
      : null;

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

  const configRef = db.collection("appConfig").doc("global");
  await db.runTransaction(async (tx) => {
    const [configSnap, userSnap, petSnap, providerSnap, serviceSnap, slotSnap] =
      await Promise.all([
        tx.get(configRef),
        tx.get(userRef),
        tx.get(petRef),
        tx.get(providerRef),
        tx.get(serviceRef),
        tx.get(slotRef),
      ]);

    if (configSnap.exists && configSnap.get("bookingEnabled") === false) {
      throw new HttpsError(
        "failed-precondition",
        "New booking requests are temporarily paused. Please try again shortly.",
      );
    }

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
    if (
      !providerSnap.exists ||
      providerSnap.get("approvalStatus") !== "approved" ||
      providerSnap.get("isActive") !== true
    ) {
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

    const reqStartMs = toMillis(slotData.startAt);
    if (reqStartMs === null) {
      throw new HttpsError(
        "failed-precondition",
        "This time slot is missing a valid start time.",
      );
    }
    if (reqStartMs <= Date.now()) {
      throw new HttpsError(
        "failed-precondition",
        "This time slot has already passed.",
      );
    }

    const providerData = providerSnap.data() as DocumentData;
    if (!ALLOWED_SERVICE_TYPES.has(providerData.serviceType)) {
      throw new HttpsError("failed-precondition", "Invalid provider service type.");
    }

    const serviceData = serviceSnap.data() as DocumentData;
    const durationMinutes = validateDurationMinutes(serviceData.durationMinutes);
    if (
      expectedPriceInr !== null &&
      typeof serviceData.priceInr === "number" &&
      Math.abs(serviceData.priceInr - expectedPriceInr) > 0.001
    ) {
      throw new HttpsError(
        "failed-precondition",
        "This service price changed. Please review the latest price before booking.",
      );
    }
    if (expectedDurationMinutes !== null && durationMinutes !== expectedDurationMinutes) {
      throw new HttpsError(
        "failed-precondition",
        "This service duration changed. Please review the updated duration before booking.",
      );
    }
    const reqEndMs = reqStartMs + durationMinutes * 60_000;
    const slotStartTs = Timestamp.fromMillis(reqStartMs);
    const slotEndTs = Timestamp.fromMillis(reqEndMs);

    const existingQuery = db
      .collection("bookings")
      .where("ownerUid", "==", ownerUid)
      .where("providerUid", "==", providerUid)
      .where("slotId", "==", slotId)
      .where("status", "==", "waiting");
    const confirmedQuery = db
      .collection("bookings")
      .where("providerUid", "==", providerUid)
      .where("status", "==", "confirmed");
    const ownerConfirmedQuery = db
      .collection("bookings")
      .where("ownerUid", "==", ownerUid)
      .where("status", "==", "confirmed");
    const overlappingSlotsQuery = providerRef
      .collection("openTimes")
      .where("startAt", ">=", slotStartTs)
      .where("startAt", "<", slotEndTs);

    const [existingSnap, confirmedSnap, ownerConfirmedSnap, overlappingSlotsSnap] =
      await Promise.all([
        tx.get(existingQuery),
        tx.get(confirmedQuery),
        tx.get(ownerConfirmedQuery),
        tx.get(overlappingSlotsQuery),
      ]);

    if (!existingSnap.empty) {
      throw new HttpsError(
        "already-exists",
        "You already have a waiting request for this time slot.",
      );
    }

    for (const confirmedDoc of confirmedSnap.docs) {
      const interval = resolveBookingIntervalMs(confirmedDoc.data(), DEFAULT_DURATION_MINUTES);
      if (interval && intervalsOverlap(interval.startMs, interval.endMs, reqStartMs, reqEndMs)) {
        throw new HttpsError(
          "failed-precondition",
          "This time overlaps an existing confirmed booking for the selected service duration.",
        );
      }
    }

    for (const ownerDoc of ownerConfirmedSnap.docs) {
      if (ownerDoc.get("petSnapshot")?.petId !== petId) continue;
      const interval = resolveBookingIntervalMs(ownerDoc.data(), DEFAULT_DURATION_MINUTES);
      if (interval && intervalsOverlap(interval.startMs, interval.endMs, reqStartMs, reqEndMs)) {
        throw new HttpsError(
          "already-exists",
          "This pet already has a confirmed booking that overlaps this time.",
        );
      }
    }

    for (const sDoc of overlappingSlotsSnap.docs) {
      if (sDoc.get("status") === "booked") {
        throw new HttpsError(
          "failed-precondition",
          "This time overlaps an already booked time slot for the selected service duration.",
        );
      }
    }

    const petData = petSnap.data() as DocumentData;
    const now = FieldValue.serverTimestamp();

    tx.set(bookingRef, {
      ownerUid,
      providerUid,
      slotId,
      status: "waiting",
      ownerName,
      ownerNote,
      // ownerPhone is intentionally NOT written while waiting (stored in private/contact on confirm)
      ownerDeleted: false,
      providerDeleted: false,
      reviewSubmitted: false,
      serviceSnapshot: {
        serviceId,
        name: serviceData.name,
        durationMinutes,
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
        slotStartAt: slotStartTs,
        slotEndAt: slotEndTs,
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
    autoDeclinedCount = 0;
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

    const providerRef = db.collection("providers").doc(providerUid);
    const slotRef = providerRef.collection("openTimes").doc(booking.slotId);
    const ownerRef = db.collection("users").doc(booking.ownerUid);

    const reqInterval = resolveBookingIntervalMs(booking, DEFAULT_DURATION_MINUTES);
    if (!reqInterval) {
      throw new HttpsError(
        "failed-precondition",
        "This booking request is missing a valid start time.",
      );
    }
    const { startMs: reqStartMs, endMs: reqEndMs } = reqInterval;
    if (reqStartMs <= Date.now()) {
      throw new HttpsError(
        "failed-precondition",
        "This booking request has already expired and cannot be confirmed.",
      );
    }
    const startTs = Timestamp.fromMillis(reqStartMs);
    const endTs = Timestamp.fromMillis(reqEndMs);

    const confirmedBookingsQuery = db
      .collection("bookings")
      .where("providerUid", "==", providerUid)
      .where("status", "==", "confirmed");
    const ownerConfirmedQuery = db
      .collection("bookings")
      .where("ownerUid", "==", booking.ownerUid)
      .where("status", "==", "confirmed");
    const waitingBookingsQuery = db
      .collection("bookings")
      .where("providerUid", "==", providerUid)
      .where("status", "==", "waiting");
    const overlappingSlotsQuery = providerRef
      .collection("openTimes")
      .where("startAt", ">=", startTs)
      .where("startAt", "<", endTs);

    const [
      providerSnap,
      slotSnap,
      ownerSnap,
      confirmedSnap,
      ownerConfirmedSnap,
      waitingSnap,
      overlappingSlotsSnap,
    ] = await Promise.all([
      tx.get(providerRef),
      tx.get(slotRef),
      tx.get(ownerRef),
      tx.get(confirmedBookingsQuery),
      tx.get(ownerConfirmedQuery),
      tx.get(waitingBookingsQuery),
      tx.get(overlappingSlotsQuery),
    ]);

    if (
      !providerSnap.exists ||
      providerSnap.get("approvalStatus") !== "approved" ||
      providerSnap.get("isActive") === false
    ) {
      throw new HttpsError(
        "failed-precondition",
        "Your provider listing must be approved and active to confirm bookings.",
      );
    }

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

    for (const confirmedDoc of confirmedSnap.docs) {
      const interval = resolveBookingIntervalMs(confirmedDoc.data(), DEFAULT_DURATION_MINUTES);
      if (interval && intervalsOverlap(interval.startMs, interval.endMs, reqStartMs, reqEndMs)) {
        throw new HttpsError(
          "failed-precondition",
          "This booking overlaps an existing confirmed booking.",
        );
      }
    }

    const requestedPetId =
      typeof booking.petSnapshot?.petId === "string" ? booking.petSnapshot.petId : "";
    if (requestedPetId.length > 0) {
      for (const ownerDoc of ownerConfirmedSnap.docs) {
        if (ownerDoc.id === bookingId) continue;
        if (ownerDoc.get("petSnapshot")?.petId !== requestedPetId) continue;
        const interval = resolveBookingIntervalMs(ownerDoc.data(), DEFAULT_DURATION_MINUTES);
        if (interval && intervalsOverlap(interval.startMs, interval.endMs, reqStartMs, reqEndMs)) {
          throw new HttpsError(
            "failed-precondition",
            "This pet already has another confirmed booking at an overlapping time.",
          );
        }
      }
    }

    for (const sDoc of overlappingSlotsSnap.docs) {
      if (sDoc.get("status") !== "open") {
        throw new HttpsError(
          "failed-precondition",
          "An overlapping time slot is already booked.",
        );
      }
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
    const phoneExpiresAt = Timestamp.fromMillis(reqEndMs + PHONE_GRACE_MS);

    const slotsToBook = new Map<string, FirebaseFirestore.DocumentReference>();
    slotsToBook.set(slotRef.id, slotRef);
    for (const sDoc of overlappingSlotsSnap.docs) {
      slotsToBook.set(sDoc.id, sDoc.ref);
    }
    const blockedSlotIds: string[] = [];
    for (const [id, ref] of slotsToBook) {
      tx.update(ref, { status: "booked", updatedAt: now });
      blockedSlotIds.push(id);
    }

    const contactRef = bookingRef.collection("private").doc("contact");
    tx.set(contactRef, {
      ownerUid: typeof booking.ownerUid === "string" ? booking.ownerUid : "",
      providerUid,
      ownerPhone,
      status: "confirmed",
      expiresAt: phoneExpiresAt,
    });

    tx.update(bookingRef, {
      status: "confirmed",
      ownerName,
      blockedSlotIds,
      ownerPhoneExpiresAt: phoneExpiresAt,
      ownerPhoneHidden: false,
      confirmedAt: now,
      updatedAt: now,
    });

    for (const doc of waitingSnap.docs) {
      if (doc.id === bookingId) continue;
      const wData = doc.data();
      const wInterval = resolveBookingIntervalMs(wData, DEFAULT_DURATION_MINUTES);
      const sameSlot = wData.slotId === booking.slotId;
      const overlaps =
        sameSlot ||
        (wInterval !== null &&
          intervalsOverlap(wInterval.startMs, wInterval.endMs, reqStartMs, reqEndMs));
      if (overlaps) {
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
 * Pet owner or provider cancels a waiting or confirmed booking.
 * Releases blocked future slots when cancelling a confirmed booking.
 */
export const cancelBooking = onCall(async (request) => {
  const uid = requireAuthUid(request);
  const bookingId = requireNonEmptyString(request.data?.bookingId, "bookingId");
  const rawReason =
    typeof request.data?.reason === "string" ? request.data.reason.trim().slice(0, 240) : "";
  const expectedStatus =
    typeof request.data?.expectedStatus === "string"
      ? request.data.expectedStatus.trim()
      : "";

  const bookingRef = db.collection("bookings").doc(bookingId);
  let reopenedSlotsCount = 0;

  await db.runTransaction(async (tx) => {
    reopenedSlotsCount = 0;
    const snap = await tx.get(bookingRef);
    if (!snap.exists) {
      throw new HttpsError("not-found", "Booking request not found.");
    }
    const booking = snap.data() as DocumentData;
    const isOwner = booking.ownerUid === uid;
    const isProvider = booking.providerUid === uid;
    if (!isOwner && !isProvider) {
      throw new HttpsError(
        "permission-denied",
        "Only the booking owner or provider can cancel this booking.",
      );
    }
    if (expectedStatus.length > 0 && booking.status !== expectedStatus) {
      throw new HttpsError(
        "failed-precondition",
        "This booking status changed. Please refresh and try again.",
      );
    }
    if (isProvider && booking.status === "waiting") {
      throw new HttpsError(
        "failed-precondition",
        "Please decline waiting requests instead of cancelling.",
      );
    }
    if (booking.status !== "waiting" && booking.status !== "confirmed") {
      throw new HttpsError(
        "failed-precondition",
        "Only waiting or confirmed bookings can be cancelled.",
      );
    }

    const cancelledBy: "owner" | "provider" = isOwner ? "owner" : "provider";
    const slotIdsToReopen: string[] = [];
    if (Array.isArray(booking.blockedSlotIds) && booking.blockedSlotIds.length > 0) {
      for (const id of booking.blockedSlotIds) {
        if (typeof id === "string" && id.length > 0 && !slotIdsToReopen.includes(id)) {
          slotIdsToReopen.push(id);
        }
      }
    } else if (typeof booking.slotId === "string" && booking.slotId.length > 0) {
      slotIdsToReopen.push(booking.slotId);
    }

    let slotSnaps: FirebaseFirestore.DocumentSnapshot[] = [];
    let otherConfirmedBookings: Array<{ id: string; data: DocumentData }> = [];

    if (booking.status === "confirmed" && typeof booking.providerUid === "string") {
      const openTimesCol = db
        .collection("providers")
        .doc(booking.providerUid)
        .collection("openTimes");
      const slotRefs = slotIdsToReopen.map((id) => openTimesCol.doc(id));
      const confirmedQuery = db
        .collection("bookings")
        .where("providerUid", "==", booking.providerUid)
        .where("status", "==", "confirmed");
      const [confirmedSnap, ...fetchedSlots] = await Promise.all([
        tx.get(confirmedQuery),
        ...slotRefs.map((ref) => tx.get(ref)),
      ]);
      slotSnaps = fetchedSlots;
      otherConfirmedBookings = confirmedSnap.docs.map((d) => ({ id: d.id, data: d.data() }));
    }

    const now = FieldValue.serverTimestamp();
    for (const slotSnap of slotSnaps) {
      if (!slotSnap.exists || slotSnap.get("status") !== "booked") continue;
      const slotStartMs = toMillis(slotSnap.get("startAt"));
      if (slotStartMs === null) continue;
      if (
        !isSlotCoveredByOtherConfirmedBooking(
          slotSnap.id,
          slotStartMs,
          otherConfirmedBookings,
          bookingId,
        )
      ) {
        tx.update(slotSnap.ref, { status: "open", updatedAt: now });
        reopenedSlotsCount += 1;
      }
    }

    tx.delete(bookingRef.collection("private").doc("contact"));
    const cancelReason =
      rawReason ||
      (cancelledBy === "provider" ? "The provider cancelled this confirmed booking." : "");
    const bookingUpdates: Record<string, unknown> = {
      status: "cancelled",
      cancelledBy,
      cancelReason,
      ownerPhone: FieldValue.delete(),
      ownerPhoneExpiresAt: FieldValue.delete(),
      cancelledAt: now,
      updatedAt: now,
    };
    if (cancelReason.length > 0) {
      bookingUpdates.declineReason = cancelReason;
    }
    tx.update(bookingRef, bookingUpdates);
  });

  return { status: "cancelled", reopenedSlotsCount };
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
    const slotStartMs = toMillis(booking.providerSnapshot?.slotStartAt);
    if (slotStartMs !== null && slotStartMs > Date.now()) {
      throw new HttpsError(
        "failed-precondition",
        "You cannot mark a booking completed before its scheduled visit time.",
      );
    }
    // All Firestore transaction reads MUST happen before writes.
    const ownerRef = db.collection("users").doc(booking.ownerUid);
    const ownerSnap = await tx.get(ownerRef);

    const now = FieldValue.serverTimestamp();
    tx.delete(bookingRef.collection("private").doc("contact"));
    tx.update(bookingRef, {
      status: "completed",
      ownerPhone: FieldValue.delete(),
      ownerPhoneExpiresAt: FieldValue.delete(),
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
 * Pet owner revokes phone number sharing on a confirmed booking.
 */
export const revokeBookingPhone = onCall(async (request) => {
  const uid = requireAuthUid(request);
  const bookingId = requireNonEmptyString(request.data?.bookingId, "bookingId");
  const bookingRef = db.collection("bookings").doc(bookingId);

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(bookingRef);
    if (!snap.exists) {
      throw new HttpsError("not-found", "Booking not found.");
    }
    const booking = snap.data() as DocumentData;
    if (booking.ownerUid !== uid) {
      throw new HttpsError(
        "permission-denied",
        "Only the pet owner can hide their phone number.",
      );
    }
    if (booking.status !== "confirmed") {
      throw new HttpsError(
        "failed-precondition",
        "Phone sharing can only be hidden on confirmed bookings.",
      );
    }

    const now = FieldValue.serverTimestamp();
    tx.delete(bookingRef.collection("private").doc("contact"));
    tx.update(bookingRef, {
      ownerPhoneHidden: true,
      ownerPhone: FieldValue.delete(),
      ownerPhoneExpiresAt: FieldValue.delete(),
      updatedAt: now,
    });
  });

  return { hidden: true };
});

/**
 * Booking participant sends a chat message (idempotent when clientMessageId is supplied).
 */
export const sendBookingMessage = onCall(async (request) => {
  const uid = requireAuthUid(request);
  const bookingId = requireNonEmptyString(request.data?.bookingId, "bookingId");
  if (typeof request.data?.text !== "string") {
    throw new HttpsError("invalid-argument", "Message must be 1–500 characters.");
  }
  const text = request.data.text.trim();
  if (text.length < 1 || text.length > 500) {
    throw new HttpsError("invalid-argument", "Message must be 1–500 characters.");
  }

  const rawClientMsgId =
    typeof request.data?.clientMessageId === "string"
      ? request.data.clientMessageId.trim()
      : "";
  const clientMessageId = /^[A-Za-z0-9_-]{8,64}$/.test(rawClientMsgId)
    ? rawClientMsgId
    : "";

  const bookingRef = db.collection("bookings").doc(bookingId);
  const userRef = db.collection("users").doc(uid);
  const msgRef = clientMessageId
    ? bookingRef.collection("messages").doc(clientMessageId)
    : bookingRef.collection("messages").doc();

  let duplicate = false;

  await db.runTransaction(async (tx) => {
    const [bookingSnap, userSnap, existingMsgSnap] = await Promise.all([
      tx.get(bookingRef),
      tx.get(userRef),
      clientMessageId ? tx.get(msgRef) : Promise.resolve(null),
    ]);

    if (!bookingSnap.exists) {
      throw new HttpsError("not-found", "Booking not found.");
    }
    const booking = bookingSnap.data() as DocumentData;
    const isOwner = booking.ownerUid === uid;
    const isProvider = booking.providerUid === uid;
    if (!isOwner && !isProvider) {
      throw new HttpsError(
        "permission-denied",
        "Only booking participants can send messages.",
      );
    }
    if (booking.ownerDeleted === true || booking.providerDeleted === true) {
      throw new HttpsError(
        "failed-precondition",
        "Chat is closed because a participant deleted their account.",
      );
    }
    if (!CHAT_ALLOWED_BOOKING_STATUSES.has(booking.status)) {
      throw new HttpsError(
        "failed-precondition",
        "Chat is closed for declined or cancelled bookings.",
      );
    }

    if (existingMsgSnap && existingMsgSnap.exists) {
      duplicate = true;
      return;
    }

    const userDocName =
      userSnap.exists && typeof userSnap.get("name") === "string"
        ? userSnap.get("name").trim()
        : "";
    const fallbackName = isOwner
      ? typeof booking.ownerName === "string"
        ? booking.ownerName.trim()
        : ""
      : typeof booking.providerSnapshot?.businessName === "string"
        ? booking.providerSnapshot.businessName.trim()
        : "";
    const senderName = (userDocName || fallbackName || "forpet User").slice(0, 80);

    tx.set(msgRef, {
      senderUid: uid,
      senderName,
      text,
      createdAt: FieldValue.serverTimestamp(),
    });
  });

  return { messageId: msgRef.id, sent: true, duplicate };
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
    const slotStartMs = toMillis(booking.providerSnapshot?.slotStartAt);
    if (booking.status === "confirmed" && slotStartMs !== null && slotStartMs > Date.now()) {
      throw new HttpsError(
        "failed-precondition",
        "Service reports can only be added after the visit has started.",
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
    declinedCount = 0;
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

    if (!providerSnap.exists) {
      throw new HttpsError("not-found", "Provider listing no longer exists.");
    }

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

    const prevCount =
      typeof providerSnap.get("reviewCount") === "number"
        ? providerSnap.get("reviewCount")
        : 0;
    const prevAvg =
      typeof providerSnap.get("averageRating") === "number"
        ? providerSnap.get("averageRating")
        : 0;
    const prevSum =
      typeof providerSnap.get("ratingSum") === "number"
        ? providerSnap.get("ratingSum")
        : prevAvg * prevCount;
    const updatedSum = prevSum + rating;
    updatedCount = prevCount + 1;
    updatedAverage = Math.round((updatedSum / updatedCount) * 10) / 10;

    tx.update(providerRef, {
      ratingSum: updatedSum,
      averageRating: updatedAverage,
      reviewCount: updatedCount,
      updatedAt: now,
    });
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
  const currentMs = Date.now();

  // 1. Cancel waiting/future-confirmed owner bookings, release slots, delete messages & anonymize history.
  const ownerBookingsSnap = await db
    .collection("bookings")
    .where("ownerUid", "==", uid)
    .get();
  if (!ownerBookingsSnap.empty) {
    const ops: Array<(batch: FirebaseFirestore.WriteBatch) => void> = [];
    for (const doc of ownerBookingsSnap.docs) {
      const status = doc.get("status");
      const slotStartMs = toMillis(doc.get("providerSnapshot")?.slotStartAt);
      const updates: Record<string, unknown> = {
        ownerName: "Deleted user",
        ownerNote: "",
        ownerPhone: FieldValue.delete(),
        ownerPhoneExpiresAt: FieldValue.delete(),
        ownerDeleted: true,
        petSnapshot: {
          name: "Pet",
          notes: "",
          allergies: "",
        },
        updatedAt: FieldValue.serverTimestamp(),
      };
      if (status === "waiting") {
        updates.status = "cancelled";
        updates.cancelledAt = FieldValue.serverTimestamp();
        updates.cancelReason = "The pet owner account was deleted.";
      } else if (status === "confirmed") {
        const isFutureOrUnknown = slotStartMs === null || slotStartMs > currentMs;
        if (isFutureOrUnknown || doc.get("providerDeleted") === true) {
          updates.status = "cancelled";
          updates.cancelledAt = FieldValue.serverTimestamp();
          updates.cancelReason =
            doc.get("providerDeleted") === true
              ? "Both accounts were deleted."
              : "The pet owner account was deleted.";
          const providerId = doc.get("providerUid");
          if (
            isFutureOrUnknown &&
            typeof providerId === "string" &&
            providerId.length > 0 &&
            doc.get("providerDeleted") !== true
          ) {
            const blockedIds: string[] = Array.isArray(doc.get("blockedSlotIds"))
              ? doc.get("blockedSlotIds")
              : typeof doc.get("slotId") === "string"
                ? [doc.get("slotId")]
                : [];
            for (const sId of blockedIds) {
              if (typeof sId === "string" && sId.length > 0) {
                const sRef = db
                  .collection("providers")
                  .doc(providerId)
                  .collection("openTimes")
                  .doc(sId);
                const sSnap = await sRef.get();
                const sStartMs = toMillis(sSnap.get("startAt"));
                if (
                  sSnap.exists &&
                  sSnap.get("status") === "booked" &&
                  (sStartMs === null || sStartMs > currentMs)
                ) {
                  ops.push((batch) =>
                    batch.update(sRef, {
                      status: "open",
                      updatedAt: FieldValue.serverTimestamp(),
                    }),
                  );
                }
              }
            }
          }
        }
      }
      ops.push((batch) => batch.set(doc.ref, updates, { merge: true }));
      ops.push((batch) => batch.delete(doc.ref.collection("private").doc("contact")));

      await deleteCollectionDocs(doc.ref.collection("messages"));

      if (doc.get("reviewSubmitted") === true && typeof doc.get("providerUid") === "string") {
        const reviewRef = db
          .collection("providers")
          .doc(doc.get("providerUid"))
          .collection("reviews")
          .doc(doc.id);
        const reviewSnap = await reviewRef.get();
        if (reviewSnap.exists) {
          ops.push((batch) =>
            batch.update(reviewRef, {
              authorName: "Deleted user",
            }),
          );
        }
      }
    }
    await commitInChunks(ops);
  }

  // 2. Decline waiting / cancel future-confirmed provider requests, delete messages & anonymize history.
  const providerBookingsSnap = await db
    .collection("bookings")
    .where("providerUid", "==", uid)
    .get();
  if (!providerBookingsSnap.empty) {
    for (const doc of providerBookingsSnap.docs) {
      await deleteCollectionDocs(doc.ref.collection("messages"));
    }
    const ops: Array<(batch: FirebaseFirestore.WriteBatch) => void> = [];
    for (const doc of providerBookingsSnap.docs) {
      const status = doc.get("status");
      const slotStartMs = toMillis(doc.get("providerSnapshot")?.slotStartAt);
      const updates: Record<string, unknown> = {
        providerSnapshot: { businessName: "Deleted provider" },
        ownerPhone: FieldValue.delete(),
        ownerPhoneExpiresAt: FieldValue.delete(),
        providerDeleted: true,
        updatedAt: FieldValue.serverTimestamp(),
      };
      if (status === "waiting") {
        updates.status = "declined";
        updates.declineReason = "This provider account was deleted.";
        updates.respondedAt = FieldValue.serverTimestamp();
      } else if (status === "confirmed") {
        const isFutureOrUnknown = slotStartMs === null || slotStartMs > currentMs;
        if (isFutureOrUnknown || doc.get("ownerDeleted") === true) {
          updates.status = "cancelled";
          updates.cancelledAt = FieldValue.serverTimestamp();
          updates.cancelReason =
            doc.get("ownerDeleted") === true
              ? "Both accounts were deleted."
              : "This provider account was deleted.";
        }
      }
      ops.push((batch) => batch.set(doc.ref, updates, { merge: true }));
      ops.push((batch) => batch.delete(doc.ref.collection("private").doc("contact")));
    }
    await commitInChunks(ops);
  }

  // 3. Remove subcollections, community posts, support tickets, and root documents.
  await Promise.all([
    deleteCollectionDocs(userRef.collection("pets")),
    deleteCollectionDocs(userRef.collection("savedProviders")),
    deleteCollectionDocs(userRef.collection("fcmTokens")),
    deleteCollectionDocs(providerRef.collection("services")),
    deleteCollectionDocs(providerRef.collection("openTimes")),
    deleteCollectionDocs(providerRef.collection("reviews")),
    deleteCollectionDocs(providerRef.collection("customerNotes")),
    deleteCollectionDocs(providerRef.collection("verificationProofs")),
  ]);

  const [lostPetsSnap, adoptionsSnap, supportTicketsSnap] = await Promise.all([
    db.collection("lostPets").where("reporterUid", "==", uid).get(),
    db.collection("adoptions").where("posterUid", "==", uid).get(),
    db.collection("supportTickets").where("reporterUid", "==", uid).get(),
  ]);
  await commitInChunks([
    ...lostPetsSnap.docs.map((doc) => (batch: FirebaseFirestore.WriteBatch) => batch.delete(doc.ref)),
    ...adoptionsSnap.docs.map((doc) => (batch: FirebaseFirestore.WriteBatch) => batch.delete(doc.ref)),
    ...supportTicketsSnap.docs.map((doc) => (batch: FirebaseFirestore.WriteBatch) => batch.delete(doc.ref)),
  ]);

  const rootBatch = db.batch();
  rootBatch.delete(providerRef.collection("private").doc("verification"));
  rootBatch.delete(providerRef);
  rootBatch.delete(userRef);
  await rootBatch.commit();

  // 4. Delete Firebase Auth record.
  try {
    await getAuth().deleteUser(uid);
  } catch (err: unknown) {
    const code = (err as { code?: string } | null)?.code;
    if (code !== "auth/user-not-found") {
      throw err;
    }
  }

  return { deleted: true };
});
