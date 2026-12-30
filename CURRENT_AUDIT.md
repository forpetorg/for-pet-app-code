# Forpet audit | 0a35da4 plus local edits

27 static findings. No device or live backend reproduction. The default Android target is Express. Entries 9–27 apply only when BACKEND_BASE_URL is empty. Kotlin paths are unique filenames under app/src/main/kotlin/com/forpet/app. Line numbers refer to this working tree.

## Recommended order

1. Restore clean CI checkouts and run the Express tests in CI.
2. If supporting both backends, share booking and deletion logic. Run the same contract suite against both before enabling the callable option.
3. Verify pagination with seeded datasets beyond each query limit. Test navigation on a minimal emulator.

## Checks

Gradle testDebugUnitTest lintDebug assembleDebug succeeded with cached tasks. The XML reports show 19 passing tests and 65 lint warnings. Express passed 12 tests. Functions TypeScript compiled. Firestore rules and Functions integration tests were not run. Warnings are excluded from the count.

## Findings

| ID | Scope | Source | Failure condition and impact | Fix and regression check |
|---|---|---|---|---|
| 1 | CI | .github/workflows/ci.yml:91 | Ubuntu runs ./gradlew but Git records mode 100644. A clean checkout cannot execute the file. | Commit mode 100755 or invoke bash gradlew. Test from a clean Linux checkout. |
| 2 | CI | .github/workflows/ci.yml:20 | The job requires server/package-lock.json and server/ but the root repository ignores the separate server checkout. | Check out the backend explicitly at a pinned revision or move this job to its own repository. Verify with git ls-files server. |
| 3 | Android | ProviderRepository.kt:145 | Explore sorts after a 100-document cap. Searching for an approved provider outside that set returns no match. | Page by name and document ID. Search for the last of 101 providers. |
| 4 | Android | ProviderRepository.kt:100 | Both admin reads stop at 100. With 101 pending listings and identical first pages, the last application is invisible. | Page the pending queue independently and test with 101 applications. |
| 5 | Android | CommunityRepository.kt:157 | Support limits by default document order before sorting locally. A new ticket can disappear when there are 51. | Order by createdAt descending before limiting. Test with a new ID that sorts last. |
| 6 | Android | ProviderRepository.kt:170 | The first 120 times include booked entries. A fully booked prefix can hide later availability. | Query open times separately or page through occupied slots. Test 120 occupied slots followed by one opening. |
| 7 | Android | NearbyDirectoryScreen.kt:1551 | The navigation fallback launches an unguarded web intent. On a device with no Maps or browser this throws. | Catch ActivityNotFoundException and offer to copy the address. Test with both handlers disabled. |
| 8 | Android | BackendClient.kt:36 | Concurrent warm-ups can all pass the cooldown before any successful response updates it. | Share a single in-flight request and verify two simultaneous calls produce one GET. |
| 9 | Functions | BookingRepository.kt:243 | Chat calls sendBookingMessage but the callable module exports no such handler. | Implement the callable and verify one message appears after sending twice with one client ID. |
| 10 | Functions | BookingRepository.kt:178 | The revokeBookingPhone action has no matching callable. | Implement revocation and check a subsequent contact read is denied. |
| 11 | Functions | ProviderRepository.kt:130 | Admin review calls admin/reviewProvider, absent from the callable exports. | Route to a named admin callable and verify approval changes the listing. |
| 12 | Functions | functions/src/index.ts:155 | An open slot in the past passes creation checks. | Validate startAt against server time. Reject yesterday's slot. |
| 13 | Functions | functions/src/index.ts:299 | A waiting request can still be confirmed after its start time. | Recheck time inside confirmation. Advance the test clock between create and confirm. |
| 14 | Functions | functions/src/index.ts:199 | The client sends expected price and duration but the callable ignores both. A changed quote is silently booked. | Compare both fields transactionally. Change the quote after opening checkout and require renewed consent. |
| 15 | Functions | functions/src/index.ts:320 | Only the selected slot is booked. Two distinct starts can overlap for a single provider. | Check intervals transactionally. Confirm a 60-minute appointment and reject a second start 30 minutes later. |
| 16 | Functions | functions/src/index.ts:340 | The decline count accumulates across transaction retries because it is initialized outside the callback. | Return the count from the committed attempt. Force a retry with two competing requests and expect two. |
| 17 | Functions | functions/src/index.ts:411 | Confirmed bookings cannot be cancelled through the same flow as Express. | Implement confirmed cancellation with slot release and test rebooking. |
| 18 | Functions | functions/src/index.ts:449 | A future confirmed appointment can be completed immediately and grant loyalty credit. | Gate completion on the appointment time and assert the points remain unchanged before it. |
| 19 | Functions | functions/src/index.ts:327 | Confirmation persists the phone on the booking with no expiry. Completion leaves the field intact. | Use the private contact record with expiry and clear it on terminal transitions. Inspect both documents after completion. |
| 20 | Functions | functions/src/index.ts:765 | Deleting a reviewer fails if the provider already removed the review. Batch update requires the document to exist. | Handle missing reviews transactionally. Delete the provider first and then the reviewer. |
| 21 | Functions | functions/src/index.ts:789 | Deleting a provider only declines waiting requests. Confirmed appointments survive without a provider. | Cancel future confirmations and notify affected owners. Check the owner calendar after deletion. |
| 22 | Functions | functions/src/index.ts:753 | Deleting an owner leaves future confirmations occupying the provider calendar. | Release reserved times when cancelling future appointments. Verify another owner can reserve the slot. |
| 23 | Functions | functions/src/index.ts:801 | Deletion skips booking message subcollections, retaining chat content after identity cleanup. | Match Express chat cleanup and verify a seeded thread is removed. |
| 24 | Functions | functions/src/index.ts:801 | Provider deletion leaves verification proofs and the private verification record behind. | Delete both paths and check for orphan documents after removing a verified provider. |
| 25 | Functions | functions/src/index.ts:801 | Community posts and support tickets remain after the author account is deleted. | Apply the Express author cleanup queries. Check lost pets, adoption posts and tickets for the removed UID. |
| 26 | Functions | functions/src/index.ts:801 | User cleanup omits fcmTokens, leaving device registrations under a missing parent. | Delete token documents before removing the user and assert the collection is empty. |
| 27 | Functions | functions/src/index.ts:52 | Concurrent service edits can publish a stale minimum because the trigger reads and writes separately. | Compute and write the minimum in one transaction. Interleave two edits and compare with the final price set. |

## Previous audit

Historical-triage.csv indexes 208 prior entries. Changed claims need fresh assessment. For example, old #79 says messages are unlimited, but BookingRepository.kt:210 now limits them to 100. Old #138 reports no Express tests. The current suite passed 12. Historical severities were not reassigned and these rows are excluded from the current count.
