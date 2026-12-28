# forpet - Production Readiness Review

Scope: Android app (app/), Cloud Functions (functions/), Express backend (server/), Firestore rules, Firebase config, tests.
Method: static reading of the source in this folder, in two passes. The second pass re-read the files and corrected items that were fixed in the meantime (CORS allowlist, rate limit, SIGTERM, ProGuard file, CI workflow). Parts 1 to 3 are static. Parts 4 to 6 come from building the debug APK and running it on an API 37 emulator, signed out and then with one test account that was deleted afterwards. Part 7 is a re-test of the fixed build with one provider account and one customer account, both deleted afterwards. Part 8 is a fourth run after I fixed the open items, with one provider account and one customer account, both deleted afterwards.
Severity: S1 = blocks release / security or data loss, S2 = real defect users will hit, S3 = quality / maintainability.

Counts: 208 bugs (10 S1, 114 S2, 84 S3), 210 improvements, 50 real-world user problems (Part 3), 8 findings from a first device run (Part 4), 10 findings from a second device run (Part 5), 9 findings from a signed-in run (Part 6), 18 findings from the re-test after the fixes (Part 7), and 7 findings from the run after the fixes (Part 8).

---

## Part 1 - Bugs

### A. Firestore rules and data security

1. **S1** `firestore.rules` - `lostPets` and `adoptions` use `allow read: if true`. Any guest can read `contactPhone`, `reporterUid`, `posterUid` and exact `area`. That is personal data of private users, not business data.
2. **S1** `firestore.rules` - `providers/*` is public read and the document contains `ownerUid`, which equals the Firebase Auth UID. The rule comment says "no PII", but the auth UID is exposed to everyone.
3. **S2** `firestore.rules` - `lostPets`, `adoptions` and `supportTickets` accept a client-written `createdAt`. A client can backdate or post-date a record and move it to the top of the list. Rules should compare to `request.time`.
4. **S2** `firestore.rules` - `isValidOpenTimeCreate` accepts any `startAt`, including a past time. A provider can create slots that can never be booked.
5. **S2** `firestore.rules` - `isValidOpenTimeCreate` does not check that `dateKey` matches `startAt` and `timeLabel`. A client can create a slot labelled "Monday 9 AM" with an unrelated timestamp. The app trusts `dateKey` for grouping.
6. **S2** `firestore.rules` - `users/{uid}` has `allow delete: if isOwner(uid)`. A modified client can delete the profile document and leave the Auth user alive. Bookings and pets then point to a missing profile.
7. **S2** `firestore.rules` - `providers/{providerId}` has `allow delete: if isOwner(providerId)`, but subcollections `services`, `openTimes` and `reviews` are not deleted. They stay publicly readable after the listing is gone.
8. **S2** `firestore.rules` - `reviews` are public read and contain `authorName` (the owner's full name) and `petName`. Other users can see who reviewed what.
9. **S2** `firestore.rules` - `providers` `description` allows 10..800 characters of untrusted text with no link, phone or abuse checks. Providers can put phone numbers or phishing links to bypass the booking and chat flow.
10. **S2** `firestore.rules` - `bookings/{id}/messages` has no rate limit and no per-booking cap. A participant can send unlimited 500-character messages.
11. **S3** `firestore.rules` - `isBookingParticipant` does `exists()` plus two `get()` calls. Every message write bills extra reads and adds latency.
12. **S3** `firestore.rules` - `lostPets`/`adoptions` update allows the poster to rewrite every field, including `area` and `petName`, with no `updatedAt` field. There is no audit trail.
13. **S3** `firestore.rules` - `supportTickets` has no client read path for staff and no status transition. Tickets cannot be closed without a manual Admin SDK script.
14. **S3** `firestore.rules` - the field allow list (`hasOnlyAllowedFields`) is strict. Adding one field to a model breaks all writes until the rules are deployed. App and rules must ship together, and nothing enforces that.
15. **S3** `firestore.rules` - `isValidUser` requires `email` on create, but `AuthRepository.ensureUserDocument` writes `user.email.orEmpty()`. A phone-only account creates an empty email, and the rules accept `''` while other checks treat it as missing.
16. **S3** `firestore.rules` - no rule uses `request.time`, so there is no clock-skew protection anywhere.
17. **S3** `firestore.rules` - no App Check is enforced. Any client with the public Firebase config can write.
18. **S3** `firestore.rules` - rules require `notes`, `breed` and `age` on every pet, even when the user leaves them empty. Other clients that omit the fields are denied. The schema is enforced in rules but not documented in the model.
19. **S3** `firestore.rules` - a provider can set `isActive: true` and `startingPriceInr: null` forever. Explore shows a listing with no price and no services.
20. **S3** `firestore.rules` - `bookings` read rule uses `resource.data`, so every list query must filter by `ownerUid` or `providerUid`. There is no rule test for a query without the filter, which fails at runtime with "permission denied".
21. **S3** `firestore.rules` - no rule limits `providers` per owner. One account can create many listings and flood Explore.
22. **S3** `firestore.rules` - the file is 793 lines of duplicated validators with long comment blocks that already differ from the code (the comment says `startingPriceInr` is required, while create allows 0).

### B. Cloud Functions (functions/src/index.ts)

23. **S1** The same business logic is copied into `functions/src/index.ts` (818 lines) and `server/src/index.ts` (755 lines). Any fix must be made twice. The app can use either one, so the two can silently diverge.
24. **S2** `syncProviderStartingPrice` is a Firestore trigger, but `ProviderRepository.saveService`/`deleteService` call `/api/syncStartingPrice` only when the external server is used. On the Cloud Functions path the price depends on the trigger, so a failed deploy leaves `startingPriceInr` stale with no error.
25. **S2** `syncProviderStartingPrice` reads the provider, reads the services, then calls `update()` with no transaction. Two service edits at the same time can write a stale minimum price.
26. **S2** `createBookingRequest` does not check that `slot.startAt` is in the future. A stale slot can be booked.
27. **S2** `createBookingRequest` has no rate limit and no cap on waiting bookings per owner. One owner can create hundreds of requests.
28. **S2** `completeBooking` only checks that the status is `confirmed`. A provider can mark a booking completed before the visit time. That awards +10 loyalty points and unlocks `submitReview` early.
29. **S2** `cancelBooking` works only for `waiting`. An owner cannot cancel a `confirmed` booking, and there is no provider-side cancellation. Real users will get stuck.
30. **S2** `deleteAccount` never deletes or anonymizes `bookings/{id}/messages`. Chat text and names stay readable by the other participant forever.
31. **S2** `deleteAccount` uses `batch.update(reviewRef, ...)` for every submitted review. If a review document is missing, the whole batch fails and the account is not deleted.
32. **S2** `deleteAccount` also uses `batch.update` for bookings. A booking deleted in parallel makes the whole call fail.
33. **S2** `deleteAccount` loads every booking for the user with `.get()` and no limit. A long-time user with thousands of bookings can hit memory and timeout limits.
34. **S2** `deleteAccount` is not idempotent. If the last step (`getAuth().deleteUser`) fails, a retry repeats all batches and can fail on already-updated documents.
35. **S2** Waiting bookings never expire and there is no reminder. A provider who ignores the app leaves owners in `waiting` forever.
36. **S2** No FCM/push function exists. All notifications are local and only work while the app is running.
37. **S3** `onCall` functions use the default region, no `enforceAppCheck`, no `maxInstances`, no memory or timeout settings, and no CORS options.
38. **S3** `confirmBooking` returns `autoDeclinedCount` from a `let` declared outside the transaction. If the transaction retries, the counter double-counts.
39. **S3** `removeOpenTime` declines waiting requests and deletes the slot in one transaction, but no notification is created for the owner. They learn by reopening the app.
40. **S3** `submitReview` writes `authorName` from the booking snapshot, which may be `"Deleted user"` after account deletion. Reviews by deleted users show a meaningless name.
41. **S3** `submitReview` rounds the new average to one decimal on every write, so repeated rounding drifts from the true average. Store a rating sum instead.
42. **S3** `saveServiceReport` is allowed for `confirmed` bookings, so a provider can write the report before the visit.
43. **S3** No function re-checks service price and provider data after confirmation. The booking snapshot is trusted.
44. **S3** Every function returns raw objects with no version field or API contract. Client and server must be upgraded together.
45. **S3** `functions/test/bookingFlow.test.js` is a single end-to-end test that needs a running Auth, Firestore and Functions emulator. It hard-codes ports and a project ID.

### C. Express server (server/src/index.ts)

46. **S2** CORS now uses an `ALLOWED_ORIGINS` allowlist. Native clients send no `Origin` header and are always allowed. If the list is empty every web client is silently blocked, and no log line says why.
47. **S2** The rate limiter is an in-memory `Map`. Render can run more than one instance and every restart clears the counters, so the 60 req/min limit is only approximate. `app.set("trust proxy", ...)` is missing, so `req.ip` is the proxy address and all users can share one bucket.
48. **S1** No App Check verification. The public Firebase API key is enough to call the API.
49. **S2** The auth wrapper checks the IP rate limit before the token but the UID limit after it. A bad token still costs a full Firebase `verifyIdToken` network call, so token spam is a cheap way to add load.
50. **S2** `verifyIdToken(token, true)` checks revocation, but the decoded token's `email_verified` is never checked. A user can sign up with an address they do not own and still call every write endpoint.
51. **S2** `initAdmin` runs `JSON.parse` on `FIREBASE_SERVICE_ACCOUNT_JSON` with no guard. A malformed value crashes the process at boot with a stack trace and no clear message.
52. **S2** `Number(process.env.PORT || 8080)` can be `NaN`. `app.listen(NaN)` throws at startup.
53. **S2** There is no 404 handler for unknown `/api/*` routes. Clients get Express' HTML error page, and the app shows a JSON parse failure.
54. **S2** The `SIGTERM` handler calls `httpServer.close()` but never forces an exit. One stuck request keeps the old instance alive until Render kills it, which can cut a batch in half.
55. **S2** There is no idempotency key. A client retry after a lost response re-runs the handler.
56. **S2** No request logging, no request ID, no structured logs, no error tracker. Production errors are invisible.
57. **S2** `express.json({ limit: "64kb" })` is the only body validation. Values are cast with `as` and trimmed, but there is no schema and no type check on numbers.
58. **S3** The health endpoint does not check Firestore or Auth. A pod can report healthy while every write fails.
59. **S3** The server duplicates the Cloud Functions code and has already started to drift (different error codes, 400 vs `failed-precondition`).
60. **S3** Free Render instances sleep. `BackendClient` connect timeout is 25 s and read timeout is 45 s, so a cold start can show a 45-second "Please wait" spinner.
61. **S3** `server/dist/index.js` is committed build output. It can be stale or out of sync with `src`.
62. **S3** No `helmet` or equivalent security headers. Not critical for a JSON API but standard for production.
63. **S3** `server/.git` is a nested repository inside the project. Two Git roots make deploys and commits ambiguous.

### D. Android data layer

64. **S1** `app/build.gradle.kts` - the release `signingConfig` is added only when `keystore.properties` exists, and the build does not fail when the file is missing. A build without it writes an unsigned release AAB with no error. `isMinifyEnabled = false` and `shrinkResources` is off, so `proguard-rules.pro` is never used.
65. **S1** `app/build.gradle.kts` - a debug keystore with hard-coded passwords is committed (`forpet-debug.keystore`, `storePassword = "forpet123"`). Anyone can sign a debug build that looks like the app.
66. **S1** `app/build.gradle.kts` - `BACKEND_BASE_URL` is hard-coded to `https://forpet-api.onrender.com` for every build type. There is no way to point a build at staging or at Cloud Functions without editing the file.
67. **S2** `app/build.gradle.kts` - `USE_FIREBASE_EMULATOR = false` in `debug`. Debug builds hit production Firebase and production data by default.
68. **S2** `.gitignore` does not ignore `google-services.json`, `*.keystore`, `firestore-debug.log`, `functions/lib/`, `server/dist/`, `.env` or `server/.git`. Secrets and build output can be committed.
69. **S2** `firestore-debug.log` is in the project root. Logs and local state are mixed with sources.
70. **S2** `AuthRepository.ensureUserDocument` uses `.set(data)` with no merge. A race between sign-up and profile setup can erase `loyaltyPoints` and `profileComplete`.
71. **S2** `updateProfile` is a read-then-write (`get()` then `set(merge)`). Two devices editing at the same time can overwrite each other.
72. **S2** `AuthRepository.fetchProfile` swallows every error and returns `null`. The UI cannot tell "offline" from "no profile".
73. **S2** `signUpWithEmail` ignores a failed profile-document write and still reports success. The user then gets "permission denied" on the first pet write.
74. **S2** `Formatters.isValidEmail` accepts "a@b.c" (only checks `@`, `.` and length 6). Firestore rules use a strict regex. The app accepts addresses that the server and rules reject.
75. **S2** No FCM. `ForpetViewModel` creates notifications from Firestore snapshot listeners, so booking and chat alerts arrive only when the app is open.
76. **S2** `ForpetNotificationHelper` uses `R.mipmap.ic_launcher` as the small icon. Android 8+ needs a white, transparent drawable; a colored launcher icon shows as a white square or is dropped.
77. **S2** The notification `PendingIntent` has no extra. Tapping a booking notification always opens Explore, not the booking.
78. **S2** `CHANNEL_CHAT` is created but never used. There are no chat notifications.
79. **S2** `BookingRepository.observeMessages` orders by `createdAt` but has no limit. A long chat loads every message and keeps a live listener.
80. **S2** `ProviderRepository.fetchExploreProviders` fetches every active provider with no `limit()`. Cost and memory grow with the marketplace.
81. **S2** `ProviderRepository.fetchProviderDetail` fetches all reviews and all slots with no limit and no pagination.
82. **S2** Only `AuthRepository` uses timeouts. Other reads and snapshot writes can hang for minutes on a bad network.
83. **S2** `BackendClient` builds a new `HttpURLConnection` for every call. No connection reuse, no retry, no backoff, no gzip.
84. **S2** `BackendClient` throws `IllegalStateException` for HTTP errors. The UI shows raw messages, and code cannot branch on error type (retry vs sign-in vs validation).
85. **S2** `BackendClient.warmUp` sets `lastWarmUpAtMillis` before the request. A failed warm-up blocks retries for 10 minutes.
86. **S2** `ThemeRepository` stores guest saved providers as a comma-joined string. Firestore document IDs may contain commas, so the list can corrupt.
87. **S2** `Formatters.approxHyderabadDistanceKm` hard-codes distances from Kukatpally. "Nearest" sort is wrong for every other area and for every other city.
88. **S2** `filterProviders` uses `lowercase()` with the default locale. On Turkish devices "I" lowercases to a dotless "i" and search fails.
89. **S2** `BookingStatus.fromId` falls back to `WAITING` for an unknown status. A new server status shows as "Waiting" and the owner thinks nothing happened.
90. **S2** `ServiceType.fromId` falls back to `GROOMING`. An unknown type is silently mislabelled.
91. **S2** `ProviderRepository.addOpenTime` uses `ZoneId.systemDefault()` and writes a device-local `dateKey` and `timeLabel`. A provider who travels creates slots that look wrong to customers in another zone.
92. **S2** `Formatters.formatDateHeader`, `formatTimeRange` and `toDateKey` also use the device zone. "Today" can be wrong around midnight for a slot created in another zone.
93. **S2** `QrCodeHelper.generate` creates a 512x512 `IntArray` and runs ZXing on the calling thread (inside composition). This janks the frame and is recomputed on every recomposition.
94. **S3** `BookingRepository` has unused imports, and `AuthRepository` imports `SetOptions`/`functions` that are not all used.
95. **S3** `BookingRepository.toBooking` returns `slotStartAtMillis = 0` when `providerSnapshot.slotStartAt` is missing. `0` sorts as the oldest booking and the UI shows 1 Jan 1970.
96. **S3** `CommunityRepository.observeAdoptions` injects two fake "example" listings with real-looking Indian phone numbers (`+91 90000 11223`) into the live list.
97. **S3** `CommunityRepository.observeAdoptions` sends the example list when the listener errors, so a broken connection looks like a working (but fake) list.
98. **S3** `PetRepository.savePet` uses `update()` for existing pets. If another device deleted the pet, the save fails with a raw NOT_FOUND.
99. **S3** `PetRepository.savePet` writes `weightKg` as a string, while the rules also allow a number. Two data types for one field.
100. **S3** No repository has a unit test. All Firestore access is constructed directly, so nothing can be swapped for a fake in a test.
101. **S3** `ForpetViewModel` starts 9+ collectors per signed-in user, each with its own snapshot listener. There is no pause when the app goes to background.
102. **S3** `vaccineReminderSent` is a process-wide flag. The reminder repeats on every launch, and only the first due pet is mentioned.
103. **S3** `BookingRepository.sendMessage` keeps no pending state. A failed send is lost after the error result, and the user must type the message again.
104. **S3** `observeOwnerBookings` and `observeProviderBookings` have no `orderBy`, so the server sorts a full collection and the client re-sorts. Indexes in `firestore.indexes.json` are unused by these queries.
105. **S3** `BookingRepository` maps a missing `serviceSnapshot` to zero price and empty name. The booking card shows a blank service instead of an error.

### E. UI, Compose and accessibility

106. **S2** There are 36 `contentDescription = null` in `app/src/main/kotlin`. Images and icons are invisible to TalkBack.
107. **S2** `MainActivity` keeps the back stack in `remember { mutableStateListOf(...) }`. Rotation and process death lose the whole navigation state, and there is no `rememberSaveable`.
108. **S2** `MainActivity` has no deep-link intent filter. A provider link, a booking link or a share link cannot open the app.
109. **S2** No string resources: `stringResource` is used 0 times and every label is a Kotlin literal. Hindi, Telugu and any other language cannot be added without touching every screen.
110. **S2** `values/themes.xml` uses `android:Theme.Material.Light.NoActionBar`, not a Material 3 theme. Window background and splash screen are light-only, and there is no splash screen API.
111. **S2** `AndroidManifest.xml` declares `allowBackup="true"` but never references `backup_rules.xml` or `data_extraction_rules.xml`. The two files in `res/xml` are dead.
112. **S2** No `imePadding()` or `WindowInsets` usage anywhere, with `enableEdgeToEdge()` enabled. The keyboard will cover input fields and chat on some devices.
113. **S3** `collectAsState()` is used in 3 places. `collectAsStateWithLifecycle()` is used 0 times, so flows keep collecting while the screen is in the background.
114. **S3** No `rememberSaveable` usage at all: search text, filters, selected tab and sheet state are lost on rotation.
115. **S3** 81 hard-coded `.dp` values and no design tokens. Spacing and sizes will drift between screens.
116. **S3** `MainActivity` handles back manually for a custom stack. Predictive back (Android 13+) is not declared (`android:enableOnBackInvokedCallback`), so the system animation is missing.
117. **S3** Errors are shown as raw `localizedMessage`. Users see "PERMISSION_DENIED: Missing or insufficient permissions" instead of an action.
118. **S3** `MainActivity` stores `dismissedUpdateCode` with `remember`, not `rememberSaveable`. A dismissed optional-update banner reappears after rotation or process death.
119. **S3** `PlayUpdateHelper` swallows every exception with `runCatching`, so a real Play Core misconfiguration is invisible in logs.
120. **S3** `QrCodeHelper` has no error message. A failed QR generation returns `null` and the screen shows nothing.

### F. Build, configuration and deployment

121. **S2** `.firebaserc` and `app/google-services.json` point at `food-lens-623c7`, a project named for another app. There is no separate dev/staging/prod project, so tests and production share one database.
122. **S2** `local.properties` with an absolute Windows SDK path is present in the project tree (ignored, but easy to commit by accident).
123. **S2** `firebase.json` has no `hosting`, no `storage`, no emulator for Remote Config, and `singleProjectMode: true`. Two emulator projects cannot run at the same time.
124. **S2** `gradle.properties` sets `org.gradle.configuration-cache=true` with AGP 9 and an Android app. Any plugin that touches the file system at configuration time will fail the build; this is not guarded.
125. **S2** `app/build.gradle.kts` declares `androidTestImplementation` for Compose test, runner and Espresso, but `app/src/androidTest` contains no test files.
126. **S3** `versionCode` is 1 and `versionName` "1.0.0" with a manual bump process. Remote Config force-update keys depend on them; a forgotten bump disables the update gate.
127. **S3** There are no product flavors (`dev`, `staging`, `prod`). `local.properties` and `google-services.json` are the only environment switches.
128. **S3** No `lint` configuration, no `detekt`, no `ktlint`, no `abortOnError` policy. Style and correctness rules are not enforced.
129. **S3** No `baseline-prof.txt`, no R8/ProGuard rules, so the APK stays large and startup is slower than it needs to be.
130. **S3** `gradle/libs.versions.toml` pins AGP 9.0.1, Kotlin 2.3.20, Compose BOM 2026.03.01 and compileSdk 36 with no documented compatibility check or upgrade step, and several library aliases are not referenced.
131. **S3** `settings.gradle.kts` includes only `:app`. The `server/` and `functions/` projects are outside the build, so one `./gradlew build` cannot validate the whole repo.

### G. Testing, CI and operations

132. **S1** `.github/workflows/ci.yml` builds the server and runs the Android debug build only. It never builds `functions/`, never runs the rules tests, never runs lint or a release bundle, and never uploads an artifact. Most of the repo is unchecked on every push.
133. **S2** Android coverage is 8 unit tests in one file, all for formatters and filters. There are no repository, ViewModel or Compose UI tests.
134. **S2** No instrumentation tests. The booking flow, auth flow and chat have never been tested on a device.
135. **S2** `tests/rules/firestore.rules.test.mjs` needs a Firestore emulator on port 8080, but `tests/rules/package.json` has no script to start it. A new developer cannot run the tests.
136. **S2** The rules tests do not appear to cover `lostPets`, `adoptions`, `supportTickets` or the delete paths. The newest collections are untested.
137. **S2** `functions/test/bookingFlow.test.js` needs `FIRESTORE_EMULATOR_HOST` and a running Functions emulator, with no `pretest` script to set it up.
138. **S2** No test for `server/` endpoints. The Express API has zero automated tests.
139. **S2** No crash reporting (Crashlytics) and no analytics. Production crashes are invisible.
140. **S2** No privacy policy URL, no data-safety declaration text and no account-deletion URL in the repo. Play review will ask for them.
141. **S3** No coverage reporting and no minimum coverage gate.
142. **S3** No dependency update automation (Renovate or Dependabot). Firebase and Compose versions will age silently.
143. **S3** No staging deployment script. `firebase deploy` and the Render deploy are manual and documented only in `server/README.md`.
144. **S3** No load or soak test. Firestore read cost per user (27 listeners, unbounded lists) is unknown.
145. **S3** No accessibility testing and no screenshot testing.
146. **S3** No API contract test between the Android client and the two backends.
147. **S3** `server/README.md` is the only deployment doc. There is no root README, no architecture diagram and no runbook for incidents.
148. **S3** `firestore.indexes.json` defines six indexes, but no query in the app uses the `collectionGroup` form they declare. Some indexes are likely unused, while `orderBy` queries have none.

### H. Authentication and account lifecycle

149. **S2** `AuthRepository.signUpWithEmail` wraps `ensureUserDocument` in `runCatching` and only logs "deferred". If that write fails, the account exists with no `users/{uid}` document, every protected write is denied, and the UI looks normal.
150. **S2** `signInWithEmail` and `signUpWithEmail` log the full email in logcat (`"Starting email sign-in for $cleanEmail"`), and the Google path logs the UID. Both end up in device logs and bug reports.
151. **S2** `observeProfile` sends `null` when the listener reports an error. The app cannot tell "no profile" from "permission denied" or "offline", so it opens the profile form and the user can overwrite data they already had.
152. **S2** `fetchProfile` returns `null` on any failure for the same reason. A cold start on a bad network shows an empty profile.
153. **S2** The only password rule is `password.length >= 6` in `AuthScreen`. `123456` is accepted. There is no check against the email, no common-password check and no check on the server.
154. **S2** The app never calls `sendEmailVerification` and never reads `user.isEmailVerified`. A user can register with an address they do not own.
155. **S2** `deleteAccount` does not re-authenticate first. When Firebase returns `requires-recent-login`, the raw message goes to a snackbar and there is no "sign in again" action.
156. **S2** `ForpetViewModel.signOut` calls `authRepository.signOut()` and shows "Signed out" in the same frame without awaiting the result. A failed sign-out reports success.
157. **S3** `signInWithGoogle` falls back to browser OAuth when `e.javaClass.simpleName.contains("Credential")`. Many configuration errors match, so a broken OAuth client looks like a normal sign-in.

### I. Android data layer, second pass

158. **S2** Every snapshot listener in `BookingRepository`, `PetRepository`, `CommunityRepository` and `ProviderRepository` ignores the error (`if (error != null) return@addSnapshotListener`). The list stays empty with no retry and no message.
159. **S2** `ProviderRepository.addOpenTime` reads a slot and then writes it with `set()` outside a transaction. Two devices can create the same slot, and the second write silently replaces the first.
160. **S2** `addOpenTime` builds the document ID from the device time zone and compares `startAt` with `System.currentTimeMillis()`. A wrong device clock creates past slots or blocks valid ones.
161. **S2** `fetchProviderDetail` makes four reads one after another. On a mobile network the detail screen waits for four round trips before it opens.
162. **S2** The same method downloads every review and every future slot with no `limit()`, then shows a few. Cost grows with each review.
163. **S2** `CommunityRepository.observeLostPets` has no `orderBy` and no `limit`, so every change re-downloads the whole collection and sorts it in memory.
164. **S2** `markLostPetFound` updates the document without an ownership check and without `updatedAt`. Another account gets a raw `PERMISSION_DENIED` toast.
165. **S2** `postLostPet` and `postAdoption` accept any `contactPhone` string up to 24 characters. `Formatters.isValidPhone` is not used here.
166. **S3** `PetRepository.savePet` checks the vaccine date with a regex only, so `2027-02-31` is accepted.
167. **S3** `savePet` uses `update()` for an existing pet. A pet deleted on another device gives a raw NOT_FOUND.
168. **S3** `observePets`, `observeOwnerBookings` and `observeProviderBookings` sort the full list on every snapshot, so each change costs O(n log n) on the main thread.
169. **S3** `observeAdoptions` sends an empty list on error while `observeLostPets` sends nothing. Two screens behave differently on the same failure.
170. **S3** `AuthRepository.ensureUserDocument` uses `set()` without merge. A profile update that races with the first sign-in can be overwritten with an empty name and phone.
171. **S3** `BookingRepository.createBookingRequest` maps a missing `bookingId` to `""`. The caller treats `""` as success and opens a chat that does not exist.
172. **S3** `BookingRepository.submitReview` falls back to the local rating when the response has no `averageRating`, so a partial response shows a wrong average.

### J. UI and Compose, second pass

173. **S2** Forced unwraps of nullable UI state: `ListingManagerScreen` line 450 (`editingService!!`), `PetsScreen` line 264 (`editingPet!!`), `ProviderDetailScreen` lines 429-430 (`selectedService!!`, `selectedSlot!!`) and `NearbyDirectoryScreen` line 299 (`selectedPlace!!`). A rotation or a deleted item between tap and confirm crashes the screen.
174. **S2** `testTag` is used 0 times. The declared Compose UI test libraries cannot select a single node, so no UI test can be written until the screens get tags.
175. **S2** The 24/7 vet tab shows `HyderabadDirectory.places`, a hard-coded list with real-looking phone numbers compiled into the APK. It cannot be updated without a release, and it looks like live data.
176. **S2** The booking chat has no `LazyListState` and no `animateScrollToItem`. New messages arrive below the current scroll position and the user does not see them.
177. **S2** `NearbyDirectoryScreen` decides that a location fix is fresh by comparing `location.time` with `System.currentTimeMillis()`. A wrong device clock makes every fix look 10 minutes old, and the map falls back to the default centre.
178. **S2** `CommunityScreen` keeps the tab index, the three sheets and the drafts in `remember`. Rotation returns the user to the first tab and clears the form.
179. **S2** `AccountScreen` asks for POST_NOTIFICATIONS only inside the toggle handler. If the toggle is already on from an earlier install and the permission was denied later, no prompt appears and no notification is ever shown.
180. **S3** `ForpetNotificationHelper.nextId` starts at 1000 in every process. After a restart a new alert can reuse the ID of an alert that is still in the shade and replace it.
181. **S3** `showNotification` calls `ensureChannels` for every alert, so three `NotificationChannel` objects and a manager lookup are created per notification.
182. **S3** Only the chat bubble limits its width (`widthIn(max = 260.dp)`). No screen caps content width and nothing uses a window size class, so lists stretch edge to edge on tablets and in landscape.
183. **S3** `@Preview` is used 0 times. No screen can be checked in Android Studio without a device, and no screenshot test can start.
184. **S3** `MainActivity` shows every message through one `showSnackbar` call in a `LaunchedEffect`. `showSnackbar` suspends until the snackbar is dismissed, so a burst of messages is shown many seconds late.

### K. Build, CI and release, second pass

185. **S1** The Android CI job does not create `app/google-services.json`. The file is gitignored, so the checkout has none and the Google Services plugin fails the job.
186. **S1** The same job does not create `app/forpet-debug.keystore`. The file is gitignored and the debug signing config points at it, so a clean checkout cannot assemble a debug APK.
187. **S2** CI never runs `npm ci && npm run build` in `functions/`. A TypeScript error in a Cloud Function reaches `firebase deploy`, not the pull request.
188. **S2** CI never runs the Firestore rules tests, although `tests/rules` exists. Rule changes merge without a single check.
189. **S2** CI runs no `lint`, `detekt` or `ktlint` and no `tsc --noEmit` for the server. Warnings and style breaks pass.
190. **S2** CI does not run `bundleRelease`. Signing, R8 and resource problems appear only when a release is cut by hand.
191. **S2** The workflow triggers only on `main` and on pull requests to `main`. A long-lived feature branch has no checks.
192. **S3** CI has no `timeout-minutes`, no `concurrency` group to cancel old runs, and no upload of test or lint reports.
193. **S3** Nothing checks that `versionCode` changed before a release. The Remote Config update gate depends on `versionCode`, so a stale value silently disables it.
194. **S3** `keystore.properties` is gitignored and has no `.example`, and the four key names are not documented. A new developer cannot set up signing.
195. **S3** `firebase.json` has no `predeploy` hook for `functions`. `firebase deploy --only functions` ships whatever is in `functions/lib`, which may be older than `src`.
196. **S3** `.firebaserc` has a single `default` alias pointing at `food-lens-623c7`. There is no staging target and no way to deploy a test build to a separate project.
197. **S3** The `server/` and `functions/` projects are not part of the Gradle build. One `./gradlew build` still validates only the app.
### L. Express server, second pass

198. **S2** `/api/syncStartingPrice` reads the provider and the services and then calls `update()`, all outside a transaction. Two service edits at the same time can write a stale minimum price.
199. **S2** `/api/completeBooking` checks only that the status is `confirmed`. The provider can complete a booking before the visit time and award +10 loyalty points early.
200. **S2** `/api/deleteAccount` deletes pets, saved providers, services, slots, reviews and customer notes. It never touches `lostPets`, `adoptions` or `supportTickets`, so those keep the phone number and the UID.
201. **S2** The same handler never deletes or anonymizes `bookings/{id}/messages`. The other participant keeps the chat text and the sender name forever.
202. **S2** The handler uses `batch.update(reviewRef, ...)` for every submitted review. One missing review document fails the whole batch and the account is not deleted.
203. **S2** The handler is not idempotent. If `deleteUser` succeeds but the response is lost, the retry returns `user-not-found` and the app shows an error for a deleted account.
204. **S2** `createBookingRequest` writes `slotStartAt: Timestamp.now()` when the slot has no `startAt`. The booking sorts as "now", and any reminder or cancellation window uses the wrong time.
205. **S3** `/health` returns `ok` without touching Firestore or Auth. A container with a bad service account reports healthy.
206. **S3** The server returns `{ data }` and `{ error: { code, message } }`, while Cloud Functions throw `HttpsError` with a different code set. `BackendClient` must handle both shapes and the two lists drift.
207. **S3** `commitInChunks` commits chunk by chunk. A failure in chunk 3 leaves chunks 1 and 2 applied with no rollback record.
208. **S3** `ALLOWED_SERVICE_TYPES` exists in `server/`, in `functions/` and as `ServiceType` in the app. A new type needs three edits and one forgotten edit breaks booking.

---

## Part 2 - Improvements

### Security and privacy

1. Move PII out of public collections: put `contactPhone` in a private document that only the owner and the confirmed counterpart can read.
2. Remove `ownerUid` from the public provider document and use `providerId` only. Keep the mapping in a private collection.
3. Replace client `createdAt` with `request.time` in rules, or create these records through a callable function.
4. Add basic content moderation to free-text fields: max lengths, no URLs, no phone-number patterns, simple profanity filter.
5. Shorten the review author to a first name and an initial ("Sri C."). Never expose full names publicly.
6. Add App Check (Play Integrity for Android) and enforce it in rules, callable functions and the Express server.
7. Add Firebase Auth email verification and require it before the first booking.
8. Disable client-side profile and provider deletes in rules. Route deletion through callables.
9. Delete subcollections in `deleteAccount` before deleting the parent provider document.
10. Add rate limits per uid and per IP: 5 booking requests per hour, 20 messages per minute, 10 listings per day.
11. Add a staff read path for support tickets through a callable with a custom claim `staff: true`.
12. Add a `role` custom claim (`owner`, `provider`, `staff`, `admin`) and use it in rules instead of deriving roles from document ids.
13. Add a rules test for every collection, including deny cases, and make it required in CI.
14. Keep the rules file small: share validators through a data dictionary and generate the field lists from the model.
15. Rotate the debug keystore out of the repo and use the standard local debug keystore or a CI-provided key.
16. Store signing keys in CI secrets (or Play App Signing) and never in `build.gradle.kts`.
17. Restrict the Android API key and OAuth client in Google Cloud to the app package and SHA-1s.
18. Add API hardening: `helmet`, `cors({ origin: <app or website only> })`, `express-rate-limit`.
19. Check `decodedToken.email_verified` and `auth_time` for sensitive endpoints.
20. Use `checkRevoked: true` on `verifyIdToken` for account deletion and profile changes.
21. Add App Check debug tokens for local development and document them.
22. Add a data retention policy: delete declined and cancelled bookings after 12 months, chats after 6 months.
23. Replace the debug-only cleartext exception with an explicit, per-flavor `networkSecurityConfig` for the emulator only.
24. Add abuse reporting that creates a ticket and hides the reported listing for staff review.

### Architecture and code structure

25. Extract the booking domain into one shared package (`packages/booking-core`) and compile it into both the Functions bundle and the Express server.
26. Or pick one backend: deploy Cloud Functions and delete `server/`, or run only the Express server. Two paths double the maintenance and testing cost.
27. Move Firestore access behind interfaces that the ViewModel depends on. This unlocks fakes and unit tests.
28. Split `ForpetViewModel` (983 lines) into feature ViewModels: Explore, Booking, Listing, Account.
29. Split `NearbyDirectoryScreen` (1546 lines) and `ProviderDetailScreen` (1137 lines) into smaller composables with previews.
30. Replace the hand-rolled back stack with Navigation Compose (type-safe routes) to get deep links and state restoration.
31. Introduce a per-screen `UiState` and `UiEvent` wrapper so loading, empty and error states are explicit and testable.
32. Add a domain error type (`ForpetError`) and map Firebase and HTTP errors to it in the data layer.
33. Use `Result` consistently. Some functions return `Result`, some throw, and some swallow errors.
34. Replace `error(...)` with typed exceptions so callers can branch on failure reason.
35. Add a small in-memory cache for provider detail and explore lists with a TTL, so tab switches do not refetch.
36. Add an offline-first repository: read from the Firestore cache, then refresh. The disk cache is enabled but not used deliberately.
37. Add a `SessionManager` that owns auth state, profile bootstrap and sign-out cleanup in one place.
38. Define the Firestore schema in one Kotlin file with serializer mappings, and generate rules field lists from it.
39. Add a `Booking` state machine enum with allowed transitions and enforce it on the server.

### Reliability and correctness

40. Put `syncProviderStartingPrice` in a transaction and make it idempotent.
41. Validate `slot.startAt > now` in `createBookingRequest`.
42. Add slot expiry: a `waiting` request auto-declines after 24 hours (scheduled function plus an `expiresAt` field).
43. Add reminders: a scheduled function at 18:00 for next-day confirmed bookings.
44. Allow owners to cancel a confirmed booking inside a configurable window, and record `cancelledBy`.
45. Allow providers to cancel with a reason, notify the owner and reopen the slot.
46. Use a `ratingSum` field and compute the average from it. Avoid per-write rounding.
47. Use Firestore transactions for every read-then-write in repositories (`updateProfile`, `saveListing`, `ensureUserDocument`).
48. Add `SetOptions.merge()` to `ensureUserDocument`, and never overwrite `loyaltyPoints`.
49. Add optimistic UI for save actions: update local state, then roll back on failure.
50. Make `deleteAccount` resumable: store a `deletionState` field and skip already-done steps on retry.
51. Guard `batch.update` calls in `deleteAccount` with a `get()`, or use `set(..., { merge: true })`.
52. Delete booking messages in `deleteAccount`, or replace the text with "[deleted]".
53. Add an `updatedAt` field to `lostPets` and `adoptions`, and a `foundAt` timestamp.
54. Index `lostPets` by `status + createdAt`, and limit public queries to the last 30 days.
55. Add `limit()` and pagination (`startAfter`) to explore, reviews, slots, chats and bookings.
56. Add `orderBy` to booking queries and create the matching composite indexes.
57. Cap chat history to the last 200 messages and add a "load older" button.
58. Add an explicit `BookingStatus.UNKNOWN` instead of defaulting to `WAITING`.
59. Add an explicit `ServiceType.UNKNOWN` instead of defaulting to `GROOMING`.
60. Re-validate service type, price and duration on the server at confirmation time.
61. Add a `version` field to booking documents for optimistic concurrency when both parties edit.
62. Add a dead-letter collection for failed functions, and alerts on it.
63. Add `maxInstances` and `concurrency` to functions to cap cost.
64. Add a scheduled job that closes stale `openTimes` slots after their start time.
65. Add a `waiting` request cap per owner (for example 3 open requests).

### Performance and cost

66. Add `limit(30)` to `fetchExploreProviders` and paginate on scroll.
67. Cache public provider summaries in a read-only `providersPublic` collection.
68. Move Explore filtering and sorting to the server for large catalogs.
69. Replace 9 separate snapshot listeners per user with 3: profile, booking feed, listing bundle.
70. Pause listeners when the app goes to the background (`repeatOnLifecycle`).
71. Use `collectAsStateWithLifecycle()` in every Composable.
72. Add a stable `key` to every `items()` call in Lazy lists.
73. Reuse a single HTTP client. Add retry with exponential backoff for idempotent calls.
74. Enable gzip and connection pooling, or move to Retrofit plus OkHttp.
75. Add a cold-start strategy for the free Render tier: warm up from `Application` and retry on failure; better, use an always-on instance or Cloud Functions.
76. Cache QR bitmaps in `remember(content)` and generate them on `Dispatchers.Default`.
77. Add a baseline profile and enable R8 for release. Measure startup before and after.
78. Trim `material-icons-extended`; import only the icons used or use a subset artifact.
79. Remove unused `androidTest` dependencies until tests exist.
80. Reduce Firestore document size: the booking snapshots duplicate provider and pet data. Keep only the fields the UI needs.
81. Use a projection (`select`) on review reads for the provider detail screen.
82. Add a daily Firestore cost report from the emulator or a staging run, so read growth is visible.
83. Add `java.time` formatting caches (`DateTimeFormatter` is already cached for some patterns, not all).

### UX and product

84. Add real time-zone handling: store the provider zone in the listing and render slots in the viewer zone with an explicit label.
85. Replace the hard-coded Hyderabad distances with real coordinates and device location.
86. Remove the fake "example" adoptions or mark them clearly and replace the phone numbers with a non-callable placeholder.
87. Show a proper error state when community lists fail instead of fake data.
88. Add a booking detail screen reachable from notifications and deep links.
89. Add chat notifications on `CHANNEL_CHAT`, grouped per booking, with a tap target that opens the chat.
90. Use Inbox-style notifications: one summary per booking instead of one per status change.
91. Add empty states for Explore, Bookings, Community and Saved with a clear next action.
92. Add a "Retry" action on every error state.
93. Add loading skeletons instead of full-screen spinners.
94. Add pull-to-refresh on all list screens.
95. Add search debounce (250 ms) and use the stored recent searches as suggestions.
96. Add filters for price range, rating and availability, and persist them.
97. Add a provider onboarding checklist (photos, services, slots, price) so new listings are never empty.
98. Add listing photos. The current model has no image field, which is a product blocker for a marketplace.
99. Add a dispute and refund flow linked to a booking.
100. Add a "Report this listing" action wired to `supportTickets` with `targetId`.
101. Add email and phone verification before a provider can receive bookings.
102. Enforce the cancellation policy that is currently only displayed as text.
103. Add a share action for provider and adoption links (this needs the deep links noted in bug 108).
104. Add a "repeat this booking" action on past bookings.
105. Add provider availability suggestions ("add 3 slots this week") based on the current schedule.

### Accessibility and localization

106. Add `contentDescription` to every informative image and icon, and mark decorative ones explicitly.
107. Raise the minimum touch target to 48 dp and test with TalkBack.
108. Move all user-visible strings to `strings.xml` and add `values-hi` and `values-te` translations.
109. Support dynamic font scaling: check layouts at 200% font size, and use `sp` for text.
110. Add `rememberSaveable` for every input and filter.
111. Add `imePadding()` to form screens and the chat composer.
112. Add a Material 3 splash screen and a `Theme.Forpet` that inherits from `Theme.Material3.DayNight.NoActionBar`.
113. Add `android:enableOnBackInvokedCallback="true"` and test predictive back.
114. Add high-contrast and dark-mode checks for every screen.
115. Add a text-size preference preview so the setting can be judged before saving.

### Build, CI and release

116. Add product flavors: `dev` (emulator), `staging` (Render plus staging Firebase), `prod` (Cloud Functions plus prod Firebase). Set `BACKEND_BASE_URL` and `USE_FIREBASE_EMULATOR` per flavor.
117. Add a release signing config that reads from `keystore.properties` or CI secrets, and fail fast when it is missing.
118. Create `app/proguard-rules.pro`, enable R8, and add keep rules for the model classes.
119. Add a GitHub Actions pipeline: `./gradlew testDebugUnitTest`, `./gradlew assembleRelease`, `npm ci && npm test` for functions and server, and the rules tests against the emulator.
120. Add a rules test job with `firebase emulators:exec` so it runs in one command.
121. Add a lint, detekt and ktlint job and make warnings blocking for new code.
122. Add Dependabot or Renovate for Gradle, npm and GitHub Actions.
123. Add Crashlytics (or Sentry) and non-fatal reporting for caught exceptions.
124. Add Firebase Analytics events: sign-up, listing created, booking requested, confirmed, completed, review submitted.
125. Add one structured log line per API request (route, uid hash, status, duration) and a request ID.
126. Add `/health/ready` that checks Firestore and Auth, and keep `/health` as a liveness probe.
127. Add a root `README.md`: architecture, setup, emulator commands, deploy steps, environment variables.
128. Add a `CONTRIBUTING` doc with the rule that rules, app and functions must ship together.
129. Add `docs/runbook.md` for incidents: disable bookings (`booking_enabled`), maintenance mode, rollback.
130. Add a hosted privacy policy page and link it from the app and the Play listing.
131. Add a data-safety form draft in `docs/` for the Play Console.
132. Separate Firebase projects for dev and prod, and update `.firebaserc` with aliases (`default`, `dev`, `prod`).
133. Add Firebase Hosting for the privacy policy and a simple marketing page.
134. Add Cloud Monitoring alerts on function error rate and latency.
135. Add a release checklist: bump `versionCode`, update `latest_version_code` and `min_version_code`, smoke-test the booking flow on a device.
136. Add a `Makefile` or npm scripts at the root that wrap the build, test and deploy commands for all three projects.
137. Add an `.editorconfig` so Kotlin and TypeScript formatting match across editors.

### Testing

138. Add unit tests for every repository using the Firestore emulator or a fake, and ViewModel tests with `kotlinx-coroutines-test`.
139. Add a Compose UI test for the booking flow: pick provider, pick slot, send request, confirm.
140. Add an instrumentation test for auth (email and Google) against the Auth emulator.
141. Add a server test suite with `supertest` for every Express endpoint, including unauthorized and invalid input cases.
142. Add a functions test for `deleteAccount` and for `submitReview` idempotency.
143. Add rules tests for all deny paths, not only happy paths.
144. Add a golden test for `Formatters.formatInr` with negative and zero amounts.
145. Add a test that app email and phone validation and rules validation accept exactly the same strings.
146. Add a contract test that runs the app payloads against the Express server.
147. Add coverage reporting with a floor (for example 60% for new data-layer files).
148. Add a nightly emulator run of the full booking lifecycle test.
149. Add a device matrix (API 26, 31, 34, 36) for instrumentation tests using Firebase Test Lab.
150. Add a performance test for the cold start and the explore list render.

### Security hardening, second pass

151. Write `google-services.json` in CI from a base64 secret, or commit a placeholder file for the emulator build.
152. Use the standard `~/.android/debug.keystore` or a script-generated keystore. Remove `forpet-debug.keystore` from the signing config.
153. Send a verification email at sign-up and require `emailVerified` before the first booking.
154. Re-authenticate before `deleteAccount`, and show a sign-in sheet when Firebase returns `requires-recent-login`.
155. Raise the password rule to 12+ characters, reject the email and a common-password list, and show a strength hint.
156. Remove the email and UID from every log line. Keep a hashed UID in debug builds only.
157. Add App Check verification to the Express server with `getAppCheck().verifyToken`.
158. Set `app.set("trust proxy", 1)` so the rate limiter sees the real client IP on Render.
159. Move the rate-limit counters to Firestore or Redis so all instances share one limit.
160. Add a per-UID daily quota for new listings, lost-pet posts, adoption posts and support tickets.
161. Add a "Report" button on lost-pet, adoption and review cards that hides the post while staff review it.
162. Add an audit log for staff actions: who hid, restored or deleted a post and when.

### Reliability and data correctness, second pass

163. Replace every `if (error != null) return@addSnapshotListener` with an error channel and a Retry state in the UI.
164. Wrap `addOpenTime` in a transaction, or create the slot ID on the server.
165. Require `startAt > request.time` in the rules and on both backends. Do not compare with the device clock.
166. Add a booking state machine and reject `completeBooking` before `slotStartAt` plus the service duration.
167. Let an owner cancel a confirmed booking and a provider cancel any booking. Reopen the slot and record who cancelled.
168. Expire `waiting` bookings after 24 hours with a scheduled function and an `expiresAt` field.
169. Delete `lostPets`, `adoptions`, `supportTickets` and `bookings/*/messages` in both `deleteAccount` copies.
170. Make `deleteAccount` idempotent: skip missing documents and treat `user-not-found` as success.
171. Use `set(..., merge = true)` in `ensureUserDocument`, and create the document from a callable.
172. Validate every phone number with `Formatters.isValidPhone` before a community post.
173. Store `weightKg` as a number or document it as a string in one schema file and in the rules.
174. Use `orderBy` + `limit` + `startAfter` for every list, and add the matching composite indexes.

### Performance, second pass

175. Add `limit(50)` and pagination to explore, reviews, slots and lost pets.
176. Cache provider detail for 60 seconds and show the cached data while it refreshes.
177. Run the four reads in `fetchProviderDetail` in parallel with `awaitAll`.
178. Move filtering and sorting out of composable bodies into the ViewModel or `derivedStateOf`.
179. Add `baseline-prof.txt`, enable R8 and `shrinkResources` for release, and keep the ProGuard file tested.
180. Compute the QR bitmap at 256 px on `Dispatchers.Default` and cache it per pet ID.
181. Pause snapshot listeners while the app is in the background with `repeatOnLifecycle`.
182. Load only the newest 200 chat messages, and load older ones on scroll.
183. Replace `HttpURLConnection` with OkHttp or Ktor for connection reuse, gzip and HTTP/2.
184. Add a skeleton loader for Explore and Provider detail instead of a full-screen spinner.
185. Prefetch the provider detail when a card is tapped, so the next screen opens with data.
186. Add a cold-start trace and a frame-timing benchmark before each release.

### UX and accessibility, second pass

187. Give all 36 image and icon nodes a content description, or mark them decorative on purpose.
188. Move the 24/7 vet list to Firestore and add a staff screen to edit it.
189. Add a share sheet for lost pets and adoptions, with a deep link that opens the post.
190. Add a city and area picker and compute distance from the user's location, not from Kukatpally.
191. Scroll the chat to the newest message when the user is already at the bottom.
192. Add "Report" and "Block" actions to chat, reviews and listings.
193. Map every error code to one plain sentence and one action (Retry, Sign in again, Check network).
194. Show a booking timeline: requested, confirmed, completed, with the time of each step.
195. Ask for notification permission after the first booking, with a one-line reason.
196. Add an empty state with a call to action to every list and every tab.
197. Add "Download my data" and "Delete my account" actions in Account, both with a clear confirmation.
198. Add a "What's new" sheet driven by Remote Config, with a "don't show again" option.

### Delivery and quality gates, second pass

199. Add a `functions` job to CI: `npm ci`, `npm run build`, `npm test`.
200. Add a rules job: `firebase emulators:exec --only firestore "npm test"` in `tests/rules`.
201. Add `./gradlew lint` and `detekt` to CI, with a baseline file so old warnings do not block.
202. Add `./gradlew bundleRelease` to CI and sign it from repository secrets.
203. Add a nightly scheduled job for the emulator booking-flow test and the rules tests.
204. Enable Dependabot or Renovate for Gradle, npm and GitHub Actions.
205. Read `versionCode` and `versionName` from one `version.properties` file and check them on release tags.
206. Create `dev`, `staging` and `prod` Firebase projects and add `.firebaserc` aliases for each.
207. Add `predeploy` hooks that build `functions` and `server` before a deploy.
208. Add a root README with the architecture diagram, env vars, and build and deploy steps.
209. Add `google-services.json.example` and `keystore.properties.example` with placeholder values.
210. Add a release checklist in `docs/` and link it from the pull-request template.

---

## Part 3 - Real-world problems users will hit

This part is ordered by the user's journey, not by severity. Each item says what the user does, what goes wrong, and the cause in the code. All items come from static reading. I did not run the app, so the timing figures come from the values in the code (timeouts, limits), not from a device.

Impact key: H = the user cannot finish the task or is misled, M = the user loses time or trust, L = small friction.

### 3.1 First open and sign-in

U1 (H). Most users get no alerts. On Android 13+ the app asks for the notification permission only when the user finds a switch in Account, so the permission stays off by default. Every `showNotification` call then returns false and nothing appears (`ForpetNotificationHelper.kt:92`; the only request is `AccountScreen.kt:272` and `:280`). Ask right after the first booking request, with a short reason.

U2 (M). Sign-in failures show developer text. `friendlyAuthError` shows messages like "Enable Email/Password & Google under Authentication -> Sign-in method" and "Verify SHA-1 98:DA:BB:20:... on com.forpet.app" (`ForpetViewModel.kt:969-983`). A normal user cannot act on this, and it exposes project details. Log the detail, show a plain message and a support contact.

U3 (H). Any person can register any email and any phone number. There is no email verification and no SMS code; the phone number comes from a free text field at profile setup. That phone number is the only way a provider reaches the owner after confirmation, and the only way someone reaches a lost-pet poster. Verify both before the first booking.

U4 (L). The password rule is 6 characters with no strength check (`AuthScreen.kt:90`). Add a length or strength rule, and a caps-lock and show-password hint.

U5 (M). On sign-up, "Terms & Privacy Policy" is plain text, not a link (`AuthScreen.kt:203`). The user agrees without being able to open either page, although `PrivacyScreen` exists. Make both tappable.

U6 (H). If the user document cannot be created, the failure is only logged (`AuthRepository.ensureUserDocument`), and the user is signed in with no profile. Booking then fails later with "Please complete your profile", and no screen offers to repair the document. Retry the create and show a fix path.

U7 (M). An expired or revoked session is a dead end. `BackendClient` throws "Could not verify your sign-in session." (`BackendClient.kt:88`) with no sign-out or re-login action, so the user keeps tapping a button that cannot work. Catch this case and send the user to sign-in.

### 3.2 Finding a provider

U8 (H). "Nearest" is not real. It uses a fixed table of Hyderabad area names around Kukatpally (`Formatters.kt:95-113`, used at `ForpetViewModel.kt:111`). It never reads the device location, and every unknown area gets 15 km. A user in Bengaluru, or in a new Hyderabad area, gets a wrong order and the same distances as everyone else.

U9 (H). Only the first 100 listings can be found. `fetchExploreProviders` has `.limit(100)` and no ordering (`ProviderRepository.kt:41-45`). When the directory grows, listings beyond 100 never appear, and which 100 appear is arbitrary.

U10 (M). Search matches only business name and area text (`ForpetViewModel.kt:102-108`). A user who types "grooming", "vaccination" or a service name misses providers whose name and area do not contain that word.

U11 (M). There is no filter for price, rating, open-now or a free date. The user must open each listing to see the price and the free slots. This is the main reason a first-time user closes the app.

U12 (H). There are no photos at all. The project has no Firebase Storage, no image picker and no image loading library; covers and pets use drawn placeholders. An owner cannot judge a business, and a lost-pet alert has no photo of the pet, which is the most important part of such an alert.

U13 (M). The provider page makes four Firestore reads one after the other: provider, services, slots, reviews (`ProviderRepository.kt:47-77`), all under one spinner with no timeout. On a slow network the page stays empty for several seconds.

U14 (M). Reviews are capped at 50 with no ordering (`ProviderRepository.kt:72`) and then sorted on the phone. Older reviews past 50 may be missing, so the rating shown on the card and the reviews shown on the page can disagree. There is also no way to report a review.

U15 (M). Slots are capped at 120 (`ProviderRepository.kt:60-66`). A provider who opens many weeks of times loses the far dates, and a user cannot book a date that the provider did open.

### 3.3 Booking

U16 (H). Two bookings can overlap. Slots are 30-minute starts and the service duration is ignored, so a 90-minute groom at 10:00 and a second booking at the 10:30 slot can both be confirmed. The slot id is `dateKey_HHmm` (`ProviderRepository.kt:270`) and confirm checks only that the slot is still `open` (`functions/src/index.ts:315`). Reserve the full duration.

U17 (H). A confirmed booking cannot be cancelled by either side. `cancelBooking` allows the `waiting` status only (`functions/src/index.ts:408-414`); there is no provider cancel and no no-show status. When plans change after confirmation, the only exit is the provider pressing "Completed", which then awards points and a review right.

U18 (M). Waiting requests never expire. There is no scheduled job and no timeout. If the provider never answers, the owner sees "Waiting" forever and the slot stays visible as open for other owners.

U19 (M). The owner's phone number, shared at confirmation, stays in the booking document and in both histories for good. The user cannot hide it again while the account exists, and nothing expires it.

U20 (M). "Mark completed" has no time check (`functions/src/index.ts:431-470`). The provider can complete a future booking, and the owner can then review a visit that has not happened and receives the 10 loyalty points early.

U21 (H). There is no payment, deposit or cancellation fee. The cancellation policy is free text from `saveListing` and nothing enforces it, so a no-show costs the provider a slot and costs the owner nothing.

U22 (M). There is no reschedule. The only way to move a booking is to cancel it (waiting only) and book again, which puts the owner behind other waiting requests.

U23 (M). The default backend is a free Render instance that sleeps when idle. The first request after a quiet period can take tens of seconds, while the booking sheet shows a spinner and blocks the button (`state.isBusy`) with no "the server is waking up" hint. `warmUp()` runs only after sign-in and at most every 10 minutes (`BackendClient.kt:29-40`).

U24 (M). A slow request can succeed after the app has given up. The HTTP client uses a 45 s read timeout (`BackendClient.kt:104`), so the user sees "Request failed" while the booking may exist. The duplicate guard blocks only a second `waiting` request for the same slot (`functions/src/index.ts:166-179`), so a retry on another slot can leave two requests.

U25 (L). Times are fixed to Asia/Kolkata everywhere (`Formatters.HYDERABAD_ZONE`). For a user who travels outside India, slot and booking labels do not match the phone clock.

### 3.4 After the booking

U26 (H). There is no push notification. Every alert is a local notification raised by a Firestore listener inside the ViewModel (`ForpetViewModel.kt:243-330`). The project has no `firebase-messaging` dependency and no FCM code in `functions`. If the app process is closed, the provider never learns about a new request and the owner never learns about a confirmation.

U27 (M). Chat alerts are promised but never sent. `CHANNEL_CHAT` exists, and the test notification says "chat messages", but no code posts to that channel. Messages are watched only while a chat screen is open (`ForpetViewModel.kt:701`), so the other side never gets an alert.

U28 (M). There is no unread count or badge anywhere (no `unread` in the app code). Users miss messages and cannot tell which booking has new text.

U29 (M). A notification tap opens the Bookings tab, not the booking. `EXTRA_BOOKING_ID` is written into the intent (`ForpetNotificationHelper.kt:94-98`), but `MainActivity` reads only `EXTRA_NAVIGATE_TAB` (`MainActivity.kt:111-117`). With 20 bookings, the user must search for the right one.

U30 (M). A change that happens while the app is closed is never announced. Both status observers skip the first snapshot (`prev != null`) and live only while the process lives, so the notification is lost, not delayed.

U31 (M). There are no deep links. The manifest has only the launcher filter, so a provider cannot share a listing link and a message cannot open the app.

U32 (M). Old support tickets survive an account switch. Sign-out clears profile, pets, bookings and the listing, but not `supportTickets` (`ForpetViewModel.kt:186-200`), so the next user on the same phone can see the previous user's tickets.

### 3.5 Provider side

U33 (H). Any signed-in user can publish a listing at once. `saveListing` writes `isActive = true` (`ProviderRepository.kt:161-176`) with no phone check, no document check and no approval. On a pet-care marketplace, fake or unsafe providers are visible to the public from the first minute, and a search for "who came to my house" has no answer.

U34 (M). A provider cannot pause the listing. `saveListing` always writes `isActive = true` (`ProviderRepository.kt:189`), and no screen has a pause switch. On holiday, the listing keeps taking requests; the only option is to delete slots by hand, one at a time.

U35 (H). The rating depends on the provider's memory. The owner can review only after the provider presses "Mark completed" (`functions/src/index.ts:651-657`), and no job completes past bookings. A provider who forgets gets no reviews, and the owner never receives the points or the chance to review.

U36 (M). A real schedule cannot be entered. The 7-day template creates only 9:00, 10:30, 16:30 and 18:00 (`ListingManagerScreen.kt:353-363`), and every other time is one slot at a time with a date picker. A groomer with a 8:00-20:00 day gives up.

U37 (M). The provider gets no "today" view. Provider bookings are sorted by status then start time (`BookingRepository.kt:53-60`), and the same three tabs are used as for owners. On a busy day the provider scrolls instead of seeing the next visit.

U38 (M). There is no earnings or visit history. "Completed" only changes status; the amount comes from `serviceSnapshot.priceInr` inside each card. There is no daily total, no record of cash collected, and no export for tax.

### 3.6 Data, offline and errors

U39 (H). Listener errors are silent. Every repository does `if (error != null) return@addSnapshotListener` (for example `BookingRepository.kt:33`, `ProviderRepository.kt:105`, `PetRepository`). A permission or network problem looks like "no pets", "no bookings" or "no shops", so the user thinks the data is gone and the support team gets no signal.

U40 (M). Writes need a network. Bookings, reviews, messages and reports go through functions or HTTP; offline taps give one snackbar and nothing is queued. The read cache works, so the app looks usable offline and then fails on the first write.

U41 (M). Error text comes from the server and is shown short in a snackbar. Raw Firebase and HTTP messages reach the user, and a long message is cut, so the user cannot tell what to fix.

U42 (M). There is no retry or backoff. Pull-to-refresh on Explore is the only retry; the provider page, bookings, pets and community have none.

U43 (L). Chat keeps only the last 100 messages (`BookingRepository.kt:145-149`) with no "load older" button, so a long conversation loses its first days after the cap is reached.

U44 (M). "Nearby directory" is a fixed list of Hyderabad places inside the app (`HyderabadDirectory.kt`, 446 lines). Addresses, hours and phone numbers go stale, and the app presents them as fact and dials the numbers. Add a "last checked" date and a "report wrong info" action.

U45 (M). The map depends on public, keyless services: OSM-FR HOT tiles and the OSRM demo router (`NearbyDirectoryScreen.kt:1478-1481`). These can rate-limit or block the app, and then the route and ETA fail with no fallback and no message.

### 3.7 Language and accessibility

U46 (M). All text is hard-coded English (0 `stringResource` hits). There is no Hindi or Telugu, in a city where many users read those first. This also blocks a Play listing in those languages.

U47 (M). 36 icons have `contentDescription = null`. TalkBack reads them as "button", including the slot delete, share and sort actions, so a blind user cannot use the listing manager or most cards.

### 3.8 Release and update

U48 (M). Release builds are not minified: `isMinifyEnabled = false` and no resource shrinking (`app/build.gradle.kts:75`). The package carries unused code and is larger than needed, on the low-end phones this app targets.

U49 (M). The release is signed only if `keystore.properties` exists (`app/build.gradle.kts:76-79`). A release built on any other machine is unsigned and cannot be installed, so a test build from a teammate fails with "app not installed" and no clear reason.

U50 (M). `versionCode` is still 1 and Remote Config `min_version_code` defaults to 1. A force-update screen exists, but nothing on Play can be above version 1 until the code is bumped, so users on a broken build cannot be pushed to a fixed one.

---

## Part 4 - First device run (what the app does today)

I built the debug APK and ran it on an Android emulator (API 37, 1080x2400). These items come from the running app and the logcat output, not from reading code.

D1 (info). `./gradlew assembleDebug --offline` finished and produced `app-debug.apk`. The app cold-started in about 11.5 s on this emulator.
D2 (S2). Signed out, the Lost Pets tab shows "No active lost pet alerts in Hyderabad right now." At the same moment logcat shows `W ForpetCommunity: Lost pets listener error: PERMISSION_DENIED` and the same for Adoptions. The screen shows an empty result for a permission error. A user cannot tell that sign-in is the cause, and there is no sign-in button on that tab.
D3 (S2). Explore shows "No matching providers." with no spinner, no error text and no retry. Any query error, timeout or empty database looks the same as "no providers near you".
D4 (S2). The Nearby map opened at the device's real position (San Francisco on this emulator), the city chip still said "Hyderabad", and the footer said "Live GPS ready - sorted nearest first". The sort uses the fixed Hyderabad distance table in `Formatters.kt`, so the label is wrong for every user outside Hyderabad.
D5 (S3). In the 24/7 Vets list, cards whose button says "Open in Maps" show a phone handset icon. The icon and the action do not match.
D6 (S3). The Account screen shows "Chat messages" switched on, but no code posts to `CHANNEL_CHAT`, so this setting never produces a notification.
D7 (S3). The first onboarding page says "24/7 hospitals in Kukatpally". That is city copy in an app that opens anywhere.
D8 (S3). The debug build calls the Play update check and gets `InstallErrorCode -6` on a sideloaded APK. This is expected, but it means the update path was not tested here.

Not seen in this run: signed-in screens, real provider data, booking, chat, notifications, rules on a live project. The Firebase project used by this build had no provider documents, so the list screens were empty.

---

## Part 5 - Second device run: edges, gestures and themes

Same debug APK, same API 37 emulator, signed out. Text size XL, dark mode, then landscape. Each item was seen on screen or in logcat.

E1 (S3). With the keyboard open in Explore search, the keyboard covers the bottom navigation. The user cannot change tab until the keyboard is closed. The screen does not pad for the keyboard.
E2 (S3). The service chips are cut at the right edge ("Vet" is half visible at normal text size, and the last chip is off screen). The row scrolls sideways, but nothing shows that more chips exist.
E3 (S2). "Open in Maps" starts the Google Maps app. On a phone where Maps has no account yet, the user lands on the Maps first-run sign-in page, and Back does not return to forpet. The user leaves the app and must reopen it from the home screen.
E4 (S3). Every "Open in Maps" button shows a phone handset icon, and every "Call" button shows the same icon. The icon does not match the action.
E5 (S3). In dark mode the Android notification permission dialog and the "Test notification sent!" snackbar are light. The app theme is light-based with dark colors on top, so system surfaces stay light.
E6 (S2). The test notification says "You'll get instant alerts here for booking updates, chat messages, and vaccine reminders." None of the three comes from a server. They work only while the app is open, and chat never posts at all.
E7 (S3). The 24/7 Vets cards print the area twice, for example "Aditya Nagar, Kukatpally - Flat 101, ... Aditya Nagar, Kukatpally 500072". The address is long and repeats the area.
E8 (S2). In landscape the bottom bar covers the content. The Nearby banner card is cut in half and its arrow is hidden, and only about 60% of the screen height is left for the list.
E9 (S3). The Lost Pets empty state has no sign-in button, while the Bookings empty state does. The same guest sees two different answers to the same problem.
E10 (S3). "Continue with Google" left the app three times: a white "Checking info" page, a Google "Sign in with ease" page, then Chrome. The app gives no message while this runs, and Back did not return to forpet on its own.

Checked and fine in this run: onboarding, guest states, empty form errors ("Please enter a valid email address.", "Password must be at least 6 characters.", "Enter your email first to reset your password."), filter and sort menus, search text and suggestion, notification permission request, notification small icon and body, and a notification tap that opens the Bookings tab.

Still not tested: any signed-in screen (pets, listing manager, slot creation, booking request, confirm, chat, review, account deletion), a device without Google Play services, TalkBack, and a real payment.

---

## Part 6 - Signed-in run with a real test account

I created one test owner account in the live Firebase project (email `forpet.qa.2712.a@mailinator.com`, phone 9876500001), used it, and deleted it at the end with the in-app delete flow. The delete flow worked and returned the app to the signed-out state. No provider listing was left behind because none was created.

Note: the source changed during this test. `ListingManagerScreen.kt` was modified at 16:42 and the APK was rebuilt at 17:03 by another process. The new build renames strings ("No approved providers available yet.", "My pets", "All areas"), so some Part 4 and Part 5 items may already be different. Items below are from the 17:03 build.

F1 (S1). A new listing is saved with `approvalStatus = pending` (`ProviderRepository.kt:265`), but nothing in `functions/src/index.ts` or `server/src/index.ts` ever writes `approved`. Explore only asks for `approvalStatus == approved` (`ProviderRepository.kt:46`). The screen tells the provider: "New listings require verification and staff review before appearing on Explore." There is no staff screen or admin call in this repo. So every real provider stays invisible forever.
F2 (S2). "Create & submit for review" produced no visible result and no error on several attempts with filled name, area, description, phone and a registration reference. After the tap the reference field was empty, and Account still showed "Create provider listing". A write failure or a silent validation miss leaves the provider with no message and no listing.
F3 (S2). The Details form loses every typed value when the provider opens the Services, Open Times or Requests tab and comes back. Test: typed "TabSwitchTest" in Business name, tapped Services, tapped Details. The field was empty. The fields use `remember(...)`, not `rememberSaveable`, so the state dies with the tab.
F4 (S2). A wrong password shows the raw Firebase text: "The supplied auth credential is incorrect, malformed or has expired." A normal user cannot read this. The same screen shows "Dismiss error" as the only help.
F5 (S3). Sign up fills the name field with the email prefix ("forpet.qa.2712.a"). Most users must clear it before they continue.
F6 (S3). The sign-up checkbox says "I agree to forpet's Terms & Privacy Policy", but the text is not a link and there is no other way to read those documents before agreeing.
F7 (S3). On the profile form, Continue does nothing when the phone number is empty. There is no message and the button looks enabled.
F8 (S3). Sign out happens on a single tap with no confirmation, and the app jumps back to Explore. A mis-tap logs the user out.
F9 (S3). On the Account card the email breaks in the middle of the domain ("forpet.qa.2712.a@mailinator" then ".com" on the next line).

Reached and working: sign up, profile edit, sign out, sign in (correct and wrong password), Account items, My pets empty state, Manage listing tabs (Details/Services/Open Times/Requests), the "Save your business details first" notice, "No booking requests yet.", and the two-step delete-account dialog.

Not reached: saving a listing, creating a service, creating a time slot, sending a booking request, confirming, chat, review, and the "My pets" add form (the sheet closed before I could fill it). A full booking run needs a second account and a working listing, which F1 blocks.

---

## Part 7 - Third device run after the fixes (18:10 build)

You said the items were fixed. I rebuilt the same source (`./gradlew assembleDebug --offline`, APK 18:03, no build errors), installed it on the same API 37 emulator, and ran one provider account and one customer account against the live Firebase project. Both accounts were deleted at the end.

G1 (fixed). F1, the approval gap. Account now shows "Admin · Provider approvals" for an account with the `admin`/`staff` claim. The screen lists the pending listing with Approve and Reject. Approve worked: `approvalStatus` became `approved`, `isActive` became `true`, and "QA Pet Care" then appeared in Explore. The claim has to be granted outside the app (`server/src/grantAdmin.ts` or the Admin API); I used the Admin API. There is still no in-app way to make the first admin.
G2 (fixed). F2, silent submit. "Create & submit for review" now shows "Listing saved!" and the document is written with `approvalStatus = pending`.
G3 (fixed). F3, tab data loss. I typed "TabSwitchTest", opened Services, came back to Details, and the value was still there.
G4 (fixed). F5, default name. The profile form starts with "Pet Lover", not the email prefix.
G5 (fixed). F7, dead Continue. Continue with an empty phone shows "Please enter a valid phone number."
G6 (fixed). F8, instant sign out. Sign out now opens a "Sign out?" dialog with Go back and Sign out.
G7 (fixed). D3, blank error state. Explore shows "Our service is not available in your area yet." with a Refresh button instead of "No matching providers."
G8 (fixed). D7, city copy. The first onboarding page now says "near you" instead of "24/7 hospitals in Kukatpally".
G9 (fixed). E4/E7, icons and repeated area. The 24/7 list now uses a phone icon for Call, a location pin for "Open in Maps" and a navigation arrow for "Google Maps", and it does not print the area twice. Read in the code; I did not open that screen on this run.
G10 (fixed). D2, permission error shown as empty. The Lost Pets, Adoptions and Support tabs now show a sign-in prompt card when signed out. Read in the code (`CommunityScreen.kt:147`); I did not open the tab on this run.
G11 (new, seen). "7-day template" fills the next week of open slots in one tap, and the provider console shows "Earnings & overview" with Earned, Waiting, Upcoming and Repeat.
G12 (works). Full booking loop, first time end to end. Customer sent a request for tomorrow 9:00 AM with a pet added inside the sheet ("Quick add pet"). Provider saw the request with the owner phone hidden ("Phone revealed after you confirm"). Chat worked in both directions. Confirm asked for a second confirmation and then worked. Owner saw Requested, Confirmed and Completed steps plus "Your phone is shared until Tue, 29 Dec · 10:00 AM".
G13 (works). Account deletion for both roles. The provider document, its services and its open times were removed, and the booking stayed with `ownerName = "Deleted user"` and `ownerDeleted`/`providerDeleted` flags. The one `users` document left in the project is your own account (sricharan586511@gmail.com), not a test account.
G14 (new S2). Booking now needs a verified email. The first "Send request" did nothing visible; the gate is `ForpetViewModel.kt:1349`, which shows a toast for about two seconds and returns. Nothing on the button, the sheet or the booking card says the email is unverified. I had to mark the address verified with the Admin API, and only then the request went through. A new user will tap and see nothing.
G15 (still open). E1, keyboard over the bottom bar. With the Explore search field focused, the keyboard still covers the bottom navigation, and no screen uses `imePadding`.
G16 (still open). F6, terms. The sign-up text "I agree to forpet's Terms & Privacy Policy …" is still plain text with no link and no tap target.
G17 (new S3). A booking whose two accounts are both deleted stays with `status = "confirmed"` and no participant who can act on it. Only a script can close it.
G18 (works, checked in code). The complete-booking step now refuses before the slot start (`server/src/app.ts:889`). That is correct, but it is also why I could not test the review flow: the only booking was for the next day.

Not tested on this build: a wrong password (the friendly text exists at `ForpetViewModel.kt:1468`, but I did not type a wrong password here), the review and rating flow, notification delivery in the background, Play update and billing, and any screen in another city or time zone.

---

## Part 8 - Fourth device run: open items fixed, review flow tested (19:04 build)

Changes in the source for this run:
- E1 (G15). `MainActivity.kt` keeps the bottom bar when the keyboard is open, and the whole screen is padded with `imePadding` so the bar sits above the keys.
- F6 (G16). The signup text is underlined so it reads as a link, and `PrivacyScreen.kt` now starts with a "Terms of use" card. Tapping the text opens that page.
- G14. `createBookingRequest` no longer only shows a two second toast. It sets `showVerifyEmailPrompt`, and `MainActivity` opens a dialog with "Resend link", "I've verified" and "Close".
- G17. `server/src/app.ts` `deleteAccount` now closes a confirmed booking with `status = "cancelled"` and `cancelReason = "Both accounts were deleted."` when the other participant is already deleted.

Checked on the API 37 emulator with a fresh install (both test accounts deleted after the run):
H1 (fixed). E1. With the Explore search field focused and "groom" typed, the bottom bar stayed on the screen above the keyboard, and a tap on Account switched tab with the keyboard still open.
H2 (fixed). F6. The signup text now shows an underline and opens "Privacy & safety", whose first card is "Terms of use".
H3 (fixed). G14. "Send request" with an unverified email opens "Verify your email to book" with Resend link, I've verified and Close. I marked the address verified with the Admin API, tapped "I've verified", the dialog closed, and the next tap sent the request.
H4 (works). Review and rating flow, first time end to end. The provider marked the confirmed booking completed, and the provider console asked for no phone share. The owner opened Past, tapped "Rate provider", chose 5 stars, wrote a comment and submitted. The sheet closed, the booking now shows "Your rating: 5 / 5", the provider document got `averageRating = 5`, `reviewCount = 1` and `ratingSum = 5`, the `reviews` document holds the text, and the Explore card shows "5.0 (1)".
H5 (works). Both accounts deleted again through the app. Both `users` documents and the `providers` document are gone (404 through the REST API), services, open times, the review and the claims went with them, and the one booking row is anonymized: `ownerName = "Deleted user"`, `providerSnapshot.businessName = "Deleted provider"`, both deleted flags true.
H6 (new S3). The review sheet title is "Rate " with no provider name after it.
H7 (new S3). With a slot time of 10:00 AM already past, "Save slot" closed the sheet, created no slot, and the screen stayed as it was. I did not see a message that says why.
H8 (not verified). G17. The fix is in `server/src/app.ts`, but the app calls the deployed `https://forpet-api.onrender.com`, and that deployment does not have this change yet. It needs a new deploy, and I did not deploy.

Bookings work again end to end on this build: request, confirm, complete and review all passed. The one booking I created was moved to today through the Admin API so the provider could complete it; the app was not asked to allow past slots.

---

## Suggested release order

1. Fix the 10 S1 items first: the CI checkout without `google-services.json` or the debug keystore, the unsigned release build, the committed debug keystore and password, PII in the public `lostPets`/`adoptions`/provider documents, and the duplicated backend logic.
2. Then S2 correctness: slot validation, start-time checks, cancellation paths, account-deletion cleanup, the notification icon and tap target, and the silent listener errors.
3. Add the missing CI jobs (functions, rules, lint, release bundle) before the next feature.
4. Then performance and UX items in batches of ten, measured on a device.

## What I did not check

- I did build the debug APK and run it on an API 37 emulator, signed out (Parts 4 and 5) and with one test account (Part 6). The test account was deleted after the run. I did not sign in, open a booking, send a chat message or receive a notification, and I did not run any test suite.
- I did not open the Compose screens beyond reading the code, so UI items are static findings. The 36 null content descriptions are a grep count, not a visual review.
- I did not verify the deployed Render URL, the Firebase project billing plan or the Play Console state.
- The rules test file was read only partly, so the coverage claim about lostPets/adoptions/supportTickets is based on the first 60 lines and should be confirmed.
- The second pass re-read `build.gradle.kts`, `.gitignore`, `firestore.rules`, `server/src/index.ts`, `ci.yml`, the repositories and part of `MainActivity`, and corrected items that no longer applied. Items I did not re-read stay as they were in the first pass.
- Line numbers in items 173 and 174 refer to the files as they are in this folder today.
- In Part 7 I did not run any test suite. The review and rating flow, a wrong password on that build, background notifications, Play billing and the update path were not tested. I granted the `admin`/`staff` claim and the customer email verification with the Firebase Admin API, because the app has no in-app path for either.
- In Part 8 the review and rating flow was tested, but the G17 change to `deleteAccount` was not, because it is not deployed. I moved one booking to a past time with the Admin API so the provider could mark it complete; the app itself still refuses past slots. Background notifications, Play billing and the update path remain untested. No test suite was run.
- Part 3 is a re-read of the same code from the user's point of view. It adds no new evidence and no test or device run; the timings it quotes come from the timeout and limit values in the code.
