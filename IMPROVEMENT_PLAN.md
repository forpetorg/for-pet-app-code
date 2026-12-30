# Forpet — Improvement Plan (2026-12-30)

This plan turns the findings in `AUDIT_2026-12-30.md` (205 findings: 7 S1, 60 S2, 138 S3) into steps.
Finding numbers refer to that file. "S" = 1 point in the audit severity scale.
Effort: **XS** = under 2 hours, **S** = under 1 day, **M** = 1–3 days, **L** = 1 week or more.
No build, lint, test, or device run was done for this plan. Each step lists a "Done when" check for you to run later.

## Phase 0 — Stop the bleeding (about 3–5 days)

Goal: remove data-loss and money/safety risks. Do these first.

| # | Task | Where | Fixes | Effort | Done when |
|---|------|-------|-------|--------|-----------|
| 0.1 | Track the Express server in git. Remove `server/` from `.gitignore`. Keep `server/node_modules/` and `server/dist/` ignored. Commit the source. | `.gitignore` | 36, 149 | XS | `git ls-files server` lists `src/app.ts` and `domain.ts` |
| 0.2 | Make CI run server tests and functions tests. Remove the server job skip. Add `npm test` to the functions job. | `.github/workflows/*` | 149, 174 | XS | CI log shows both suites run and pass |
| 0.3 | Make booking messages server-only. Set `allow create: if false` on the booking message path. | `firestore.rules` 1079–1084, 769–787 | 1, 65 | XS | Rules test: direct client create is denied; callable path still works |
| 0.4 | Block client deletes of `users/{uid}` and `providers/{id}` docs. Deletion goes through the backend only. | `firestore.rules` 912, 978 | 2 | XS | Rules test: client delete is denied |
| 0.5 | Pin `createdAt == request.time` for message and open-time creates. | `firestore.rules` 744–767 | 4 | XS | Rules test: forged timestamp is denied |
| 0.6 | Gate reads on provider status. `services`, `openTimes`, `reviews` should be readable only when the parent provider is approved and active. Watch out: allow rules are needed for explore, so keep provider listing readable but hide non-approved children. | `firestore.rules` 1028–1054 | 3 | S | Rules test: pending/rejected provider children are not readable by a normal user |
| 0.7 | Stop owner edits of trust fields. Add `businessPhone`, `verificationIdType`, `verificationRefLast4`, `approvalStatus` to the fields an approved owner cannot change. | `firestore.rules` 409–421 | 5 | S | Rules test: approved owner update of `businessPhone` is denied |
| 0.8 | Restrict lost-pet and adoption reads. Any signed-in user can read all of them today, including phone numbers. Limit to signed-in users with a public-safe projection, or remove the phone field from public docs. | `firestore.rules` 1089, 1107 | 6 | S | Rules test: unrelated signed-in user cannot read phone fields |
| 0.9 | Functions booking create: require `approvalStatus === "approved"` and `isActive === true`, the same as Express. | `functions/src/index.ts` 249 | 16 | XS | Unit test: pending provider booking is rejected |
| 0.10 | Add the missing `admin/reviewProvider` callable, or remove the Functions path for admin review. | `functions/src/index.ts`, `ProviderRepository.kt:144` | 18 | M | App approve/reject works in both backend modes |

## Phase 1 — Pick one backend and make it correct (about 1–2 weeks)

Decision needed: keep **Express** or **Cloud Functions** as the source of truth.
Express currently has admin review, pushes, booking pause, and rate limits. Functions has none of the admin and push code.
- **Recommended now:** make Express the source of truth. The app already calls it. Move the two missing server checks into Express (see 1.4).
- **If you want no server to run:** port the server features into Functions instead. Do not keep both half-complete.

| # | Task | Where | Fixes | Effort | Done when |
|---|------|-------|-------|--------|-----------|
| 1.1 | Add FCM pushes after each state change in Functions (request, confirm, decline, cancel, complete, chat, removeOpenTime, admin review), or remove the Functions path. Prune invalid tokens. | `functions/src/index.ts` | 19 | L | Device A gets a push when device B changes a booking |
| 1.2 | Check the booking pause flag before create and confirm in Functions. | `functions/src/index.ts` | 17 | XS | Test: paused provider cannot be booked |
| 1.3 | Reject early service reports in Functions. A report needs a started visit. | `functions/src/index.ts` | 22 | S | Test: report before slot start fails |
| 1.4 | In Express `reviewProvider`, cancel confirmed future bookings when a provider is rejected, and reopen the slots. | `server/src/app.ts` 1423–1527 | 38 | M | Test: reject provider with a future booking cancels it |
| 1.5 | When a confirmed booking is cancelled, reopen the slot even if its time has passed (both backends). | `functions` 764–779, `server` 929–944 | 23, 39 | S | Test: late cancel reopens the slot |
| 1.6 | Check that the provider exists before saving a review. | `functions` 1213–1224 | 21 | XS | Test: review for missing provider fails |
| 1.7 | Store `ratingSum` + `ratingCount` instead of rounding the average each time. | `functions` 1213–1224 | 20 | S | Two reviews of 4 and 5 give average 4.5, not 4 |
| 1.8 | Move `declinedCount` inside the transaction. | `functions` 1058 | 24 | XS | Concurrent declines count correctly |
| 1.9 | Make `deleteAccount` safe in both backends. Mark `users/{uid}.deleting = true`, run cleanup in a retryable job or queue, then delete the Auth user. Make every step safe to repeat. | `functions` 1248–1434, `server` 1529–1709 | 25, 40 | M | Test: force a failure after cleanup; retry completes with no error |

## Phase 2 — App data, privacy, and stability (about 1–2 weeks)

| # | Task | Where | Fixes | Effort | Done when |
|---|------|-------|-------|--------|-----------|
| 2.1 | Move photos out of Firestore. Upload to Firebase Storage, save a URL and a small thumbnail. | `BookingRepository.kt`, `CommunityRepository.kt`, models | 71, 72 | L | New booking and post docs are under 100 KB |
| 2.2 | Fix `runBusy` in the ViewModel. Use separate busy flags per action and catch exceptions inside the block. | `ForpetViewModel.kt` 1469–1478 | 101 | S | A failed save shows an error and does not lock other actions |
| 2.3 | Clear the chat draft only after send succeeds. Send `clientMessageId` for retries. | `BookingRepository.kt` 231, chat UI | 78, 103 | S | A failed send keeps the text and can be retried without duplicates |
| 2.4 | Remove listeners when the screen closes or the app goes to the background. | chat screen, customer-note screen, `ForpetViewModel` | 104, 105, 107 | S | Firestore listener count stops growing as you open and close chats |
| 2.5 | Keep guest saved providers after sign-in. | auth flow | 106 | S | Guest saves a provider, signs in, the saved list is still there |
| 2.6 | Clear the offline pet cache, cancel reminders, and remove the FCM token on sign-out and account deletion. | pet cache, reminder code, auth | 84, 85, 115 | S | Sign out, sign in as another user: old pets and reminders are gone |
| 2.7 | Stop backup of private prefs. Set `allowBackup="false"` or exclude private prefs and the pet cache from cloud backup. | `AndroidManifest.xml`, backup rules | 87 | XS | Backup rules exclude the folder; check on a device |
| 2.8 | Reschedule reminders after app updates. Add the `MY_PACKAGE_REPLACED` receiver. | `AndroidManifest.xml`, reminder code | 86 | XS | Update the app; a future reminder still fires |
| 2.9 | Fix `Formatters.buildReceiptText` blank date. | `Formatters.kt` 255–257 | 79 | XS | Receipt shows the booking date |
| 2.10 | Use one time zone (Hyderabad) for vaccine status and dates. | date helpers | 80 | S | A pet due today shows correct status at 00:30 IST |
| 2.11 | Do not put phone, allergy, and microchip in plain text in the QR payload. Use a short ID or a signed link. | QR helper | 90 | M | Scanner gets only an ID; the app fetches the rest with permission |
| 2.12 | Make debug builds safe. Set debug `BACKEND_BASE_URL` to empty or a staging URL. Do not default to production. | `BuildConfig`, gradle | 91 | XS | A debug build does not write to production |
| 2.13 | Fix the package name in the Google sign-in error text. | auth UI string | 92 | XS | Error text matches `com.forpetcare.app` |

## Phase 3 — UX and quality gates (about 1 week)

| # | Task | Fixes | Effort | Done when |
|---|------|-------|--------|-----------|
| 3.1 | Show a loading state before an empty state on Pets and Community screens. | 119–123 | S | Slow network shows a spinner, not "no pets" |
| 3.2 | Show inline errors on all forms (booking, listing, review, profile). | 124–130 | M | Every rejected form shows a field-level message |
| 3.3 | Use a per-item busy state in admin screens. | 131–133 | S | Approving one provider does not disable every row |
| 3.4 | Ask for notification permission at a useful time, not right after "Skip". | 134 | XS | Permission prompt follows the user's action |
| 3.5 | Make state survive rotation and process death: route stack, notification target, auth fields, chat draft, listing form, booking selection. Prefer Navigation Compose. | 135–140 | M | Rotate the phone mid-booking; the selection stays |
| 3.6 | Add screen-reader labels and descriptions for icons and errors. | 141–145 | S | TalkBack reads a clear label for every button |
| 3.7 | Show errors from Firestore listeners instead of swallowing them. | 146–148 | S | Turning off network shows a message, not a blank screen |
| 3.8 | Add Compose UI tests for auth, explore, book, chat, and review. | 170–172 | L | CI runs the UI tests on a device image |
| 3.9 | Add rules tests for each Phase 0 rules change. | 169 | S | Each new rule has a positive and a negative test |
| 3.10 | Add `assembleRelease` to CI, plus ktlint/detekt and ESLint. | 173 | S | A release build and lint run on every push |
| 3.11 | Add Crashlytics (release) and error reporting for the Express server. | 175 | S | A test crash shows in the console within minutes |

## Phase 4 — Product improvements (after the bugs are fixed)

| # | Task | Why it helps | Effort |
|---|------|--------------|--------|
| 4.1 | Booking reschedule | Users cancel and rebook today, which loses the slot | M |
| 4.2 | Auto-expire waiting requests after a set time | Old requests fill the provider queue | S |
| 4.3 | Auto-archive old lost-pet alerts | The feed stays fresh; fewer stale alerts | S |
| 4.4 | Staff queue for support tickets and abuse reports | Today no one reads tickets in the app | M |
| 4.5 | Upcoming-visit reminders for confirmed bookings | Fewer missed visits, fewer disputes | S |
| 4.6 | Real loyalty point redemption, or remove the points UI | The current points number does nothing | M |
| 4.7 | Data export for users | Users can take their data; helps with privacy requests | M |
| 4.8 | City configuration beyond Hyderabad | The app hard-codes one city | S |
| 4.9 | Add App Check (Play Integrity) and quotas on public writes | Stops scripted abuse of community posts | M |
| 4.10 | Document the OSRM/Photon data flow in a privacy note | Reviewers and users see where address data goes | XS |

## Suggested order in one line

Phase 0 (3–5 days) -> Phase 1 (1–2 weeks) -> Phase 2 (1–2 weeks) -> Phase 3 (1 week) -> Phase 4.

## What to check after each phase

1. Run `npm test` in `server/` and `functions/`.
2. Run `firebase emulators:exec --only firestore "node tests/rules/firestore.rules.test.mjs"` (rules tests).
3. Run `./gradlew testDebugUnitTest` and `./gradlew assembleRelease`.
4. Install on a device and try: sign-in, explore, book, chat, cancel, review, provider approve/reject, account deletion.
5. Check Firestore usage and document size in the Firebase console.

*Plan only. No source file was changed for this plan.*
