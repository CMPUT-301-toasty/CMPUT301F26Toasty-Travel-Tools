# Testing plan — Toasty Travel Tools

Inventory of every non-private function in `model/`, `controller/` and `view/` (including
`view/components/` and `view/theme/`), the bucket it falls in, the tests that already cover it,
and the plan.

Buckets:

- **A** pure logic (no Android/Firebase calls) — unit tested in `app/src/test`.
  **A\*** pure logic that touches `android.util` (e.g. `Patterns`, `Log`) so it can't run on the
  plain JVM — tested as instrumented unit tests in `app/src/androidTest/.../InstrumentedLogicTests.kt`.
- **B** logic tangled with Firebase — either **extract** a pure decision function (listed in the
  "Extracted functions" table and tested as A) or **defer**.
- **C** Composable screens/components — UI tested in `UITests.kt` with fake data, or deferred.
- **D** skip, with a reason.

Paths are relative to `ToastyTravelTools/app/src/main/java/com/example/toastytraveltools/`.

## Functions

| function | file | bucket | existing tests | plan |
|---|---|---|---|---|
| addCampsite | controller/CampsiteRepository.kt | B | – | defer: Storage upload + Firestore write, no pure decision |
| deleteCampsite | controller/CampsiteRepository.kt | B | – | defer: single Firestore delete + Storage cleanup |
| deleteCampsiteAndRelatedData | controller/CampsiteRepository.kt | B | – | extract `lotteryCampsiteFieldsWithout`; rest (batch, reads) deferred |
| removeCampsiteImage | controller/CampsiteRepository.kt | B | – | defer: Firestore arrayRemove + Storage delete |
| updateCampsite | controller/CampsiteRepository.kt | B | – | defer: Storage upload then Firestore set |
| acceptInvite | controller/LotteryRepository.kt | B | – | defer: transaction with two reads, checks need document snapshots |
| addLottery | controller/LotteryRepository.kt | B | – | defer: single Firestore write |
| declineInvite | controller/LotteryRepository.kt | B | – | defer: blank-id guard + single update |
| joinWaitlist | controller/LotteryRepository.kt | B | – | extract `waitlistIsFull` |
| listenToLotteriesForCampsite | controller/LotteryRepository.kt | B | – | defer: snapshot listener (sorting is one `sortedByDescending`) |
| listenToLottery | controller/LotteryRepository.kt | B | – | defer: snapshot listener |
| listenToMyInvites | controller/LotteryRepository.kt | B | – | defer: snapshot listener |
| sendInvite | controller/LotteryRepository.kt | B | – | extract `isValidInvite` |
| updateLottery | controller/LotteryRepository.kt | B | – | defer: pass-through update |
| updateMyCampsites | controller/LotteryRepository.kt | B | – | extract `mergeLotteryCampsiteIds` |
| addMessage | controller/MessageRepository.kt | B | – | defer: single write |
| findOwnerId | controller/MessageRepository.kt | B | – | defer: single query |
| listenToConversation | controller/MessageRepository.kt | B | – | extract `sortMessagesOldestFirst` |
| sendMessage | controller/MessageRepository.kt | B | – | defer: single write |
| updateMessage | controller/MessageRepository.kt | B | – | defer: single write |
| addReservation | controller/ReservationRepository.kt | B | – | defer: single write |
| removeRating | controller/ReservationRepository.kt | B | – | extract `ratingAfterRemoval` (from private `recalculateRating`) |
| removeReview | controller/ReservationRepository.kt | B | – | defer: decision is `isMessageId` (tested) |
| AdminCampsitesScreen | view/AdminCampsitesScreen.kt | C | – | defer: takes a live `CampsiteRepository`, no way to inject fake campsites |
| AdminDashboardScreen | view/AdminDashboardScreen.kt | C | – | test render (entries) with a bare `NavController` |
| AdminImagesScreen | view/AdminImagesScreen.kt | C | – | defer: loads from Firestore inside the screen |
| loadImages | view/AdminImagesScreen.kt | D | – | local function inside a Composable (effectively private) |
| removeImage | view/AdminImagesScreen.kt | D | – | local function inside a Composable (effectively private) |
| AdminMessageLogsScreen | view/AdminMessageLogsScreen.kt | C | – | defer: loads from Firestore inside the screen |
| AdminNotificationLogsScreen | view/AdminNotificationLogsScreen.kt | C | – | defer: loads from Firestore inside the screen |
| AdminProfilesScreen | view/AdminProfilesScreen.kt | C | – | defer: loads from Firestore inside the screen |
| removeEntrantProfile | view/AdminProfilesScreen.kt | B | – | extract `entrantListFields`, `reservationsWithoutEntrant` |
| removeOwnerAndCampsitesFromAdminProfiles | view/AdminProfilesScreen.kt | B | – | defer: only sequencing of Firestore calls |
| AdminReviewsScreen | view/AdminReviewsScreen.kt | C | – | defer: takes a live `ReservationRepository` |
| rememberReviewText | view/AdminReviewsScreen.kt | C | – | defer: Firestore read in a LaunchedEffect; branch is `isMessageId` (tested) |
| CampsiteDetailsScreen | view/CampsiteDetailsScreen.kt | C | – | defer: loads campsite, reviews and lotteries from Firestore |
| displayQrCode | view/CampsiteDetailsScreen.kt | C | – | test: QR image appears with its content description |
| displayReviews | view/CampsiteDetailsScreen.kt | C | – | defer (Firestore); extract `reviewsFromOthers` |
| generateQrCode | view/CampsiteDetailsScreen.kt | B | – | extract `qrCodeModules` (A\*, uses `Log`) |
| isMessageId | view/CampsiteDetailsScreen.kt | A | – | **tested**: ReviewTests |
| loadCampsiteReviews | view/CampsiteDetailsScreen.kt | B | – | defer: single query |
| reviewRow | view/CampsiteDetailsScreen.kt | C | – | defer: two Firestore reads before anything renders |
| updateScore | view/CampsiteDetailsScreen.kt | B | – | extract `campsiteAverageRating` (+ regression for PR #157) |
| CampsiteImageCarousel | view/CampsiteImages.kt | C | – | test empty state |
| CampsiteImagePicker | view/CampsiteImages.kt | C | – | test render + remove callbacks + add action present |
| CampsiteThumbnail | view/CampsiteImages.kt | C | – | test placeholder for a missing image |
| CampsiteActionsSection | view/CampsiteOwnerActions.kt | C | UITests (owner/guest/delete flows) | keep; add role-gating loop is already covered |
| OwnerActionsCard | view/CampsiteOwnerActions.kt | C | via CampsiteActionsSection | test deleting/deleteError states |
| CampsiteRulesEditor | view/CampsiteRules.kt | C | – | test add (trim, blank blocked) + remove |
| RulesAgreement | view/CampsiteRules.kt | C | – | test hidden with no rules, checkbox toggles |
| addRule | view/CampsiteRules.kt | D | – | local function inside a Composable (covered by editor UI test) |
| canConfirmReservation | view/CampsiteRules.kt | A | CampsiteRulesTests | **tested**: CampsiteRulesTests |
| cleanRules | view/CampsiteRules.kt | A | CampsiteRulesTests | **tested**: CampsiteRulesTests |
| CancellationScreen | view/CancellationScreen.kt | C | – | test render + Home |
| cancellationToCsv | view/CancellationScreen.kt | A | – | **tested**: CsvExportTests |
| ChatScreen | view/ChatScreen.kt | C | – | defer: listens to Firestore inside the screen |
| ConfirmationScreen | view/ConfirmationScreen.kt | C | – | test render + Home |
| reservationToCsv | view/ConfirmationScreen.kt | A | – | **tested**: CsvExportTests (+1 @Ignore, bug #1) |
| EditLotteryScreen | view/EditLotteryScreen.kt | C | – | defer: loads the lottery from Firestore; validation is `validateLotteryEdit` |
| formatLotteryInputDate | view/EditLotteryScreen.kt | A | EditLotteryTests | **tested**: EditLotteryTests |
| isLotteryDrawn | view/EditLotteryScreen.kt | A | indirectly | **tested**: EditLotteryTests |
| lotteryEditInputFrom | view/EditLotteryScreen.kt | A | EditLotteryTests | **tested**: EditLotteryTests |
| parseLotteryDate | view/EditLotteryScreen.kt | A | EditLotteryTests | **tested**: EditLotteryTests |
| validateLotteryEdit | view/EditLotteryScreen.kt | A | EditLotteryTests | **tested**: EditLotteryTests |
| FirstRunProfileDialog | view/FirstRunProfileDialog.kt | C | – | defer: reads/writes Firestore inside the dialog |
| LotteryDetailsScreen | view/LotteryDetailsScreen.kt | C | – | defer: live repositories + Firestore |
| LotteryListItem | view/LotteryDetailsScreen.kt | C | – | test render + click |
| lotteryEntrantCount | view/LotteryDetailsScreen.kt | A | LotteryDetailsTests | **tested**: LotteryDetailsTests |
| lotteryHeading | view/LotteryDetailsScreen.kt | A | LotteryDetailsTests | **tested**: LotteryDetailsTests |
| lotteryWinnerCount | view/LotteryDetailsScreen.kt | A | LotteryDetailsTests | **tested**: LotteryDetailsTests |
| registrationState | view/LotteryDetailsScreen.kt | A | LotteryDetailsTests | **tested**: LotteryDetailsTests |
| registrationSummary | view/LotteryDetailsScreen.kt | A | – | **tested**: LotteryTextTests |
| sendWaitlistNotification | view/LotteryDetailsScreen.kt | B | – | defer: per-entrant Firestore reads, counting only |
| waitlistPlacesLeft | view/LotteryDetailsScreen.kt | A | LotteryDetailsTests | **tested**: LotteryDetailsTests |
| claimLotterySpot | view/LotteryDraw.kt | B | – | extract `claimRequestProblem`, `lotteryClaimProblem` |
| declineLotterySpot | view/LotteryDraw.kt | B | – | extract `lotteryDeclineProblem` |
| drawDueLotteries | view/LotteryDraw.kt | B | – | extract `isDueForDraw` |
| drawLottery | view/LotteryDraw.kt | B | – | extract `lotteryDrawProblem`, `pickLotteryWinners` |
| endOfDay | view/LotteryDraw.kt | A | – | **tested**: BookingDatesTests |
| hasAvailableDates | view/LotteryDraw.kt | A | – | **tested**: BookingDatesTests |
| listenForLotteryLosses | view/LotteryDraw.kt | B | – | extract `needsLossNotice` |
| listenForLotteryWins | view/LotteryDraw.kt | B | – | extract `needsWinNotice` |
| loadBookedDates | view/LotteryDraw.kt | B | – | defer query; make `toBookingMillis` internal and test it |
| loadCampsiteName | view/LotteryDraw.kt | B | – | defer: single read |
| loadClaimableLotteries | view/LotteryDraw.kt | B | – | extract `isClaimableBy` |
| loadLotteryCampsites | view/LotteryDraw.kt | B | – | defer: reads only |
| overlapsBookedDates | view/LotteryDraw.kt | A | – | **tested**: BookingDatesTests |
| startOfDay | view/LotteryDraw.kt | A | – | **tested**: BookingDatesTests |
| canPost | view/LotteryNotifier.kt | D | – | Android permission/SDK check, framework glue |
| send (LotteryNotifier) | view/LotteryNotifier.kt | B | – | extract `lotteryResultText` |
| OwnerLotteriesScreen | view/OwnerLotteriesScreen.kt | C | – | test render, empty, clicks, bottom bar |
| OwnerScreenBooking | view/OwnerScreenBooking.kt | C | – | defer: loads bookings from Firestore inside the screen |
| loadOwnerReservations | view/OwnerScreenBooking.kt | B | – | extract `isOwnerBooking` |
| CampsitePickerRow | view/OwnerScreens.kt | C | – | test toggle |
| LotteryDateRangeField | view/OwnerScreens.kt | C | – | test shows days / "Not set" |
| OwnerScreenAddCampsite | view/OwnerScreens.kt | C | UITests (empty submit) | add rules editor + image picker visible |
| OwnerScreenCreateLottery | view/OwnerScreens.kt | C | UITests (empty submit) | keep |
| OwnerScreenEditCampsite | view/OwnerScreens.kt | C | – | defer: loads campsite from live repository |
| firstBookingDay | view/OwnerScreens.kt | A | LotteryDatePickerTests | **tested**: LotteryDatePickerTests |
| lotteryDayToPickerMillis | view/OwnerScreens.kt | A | LotteryDatePickerTests | **tested**: LotteryDatePickerTests |
| pickerMillisToLotteryDay | view/OwnerScreens.kt | A | LotteryDatePickerTests | **tested**: LotteryDatePickerTests |
| todayLotteryDay | view/OwnerScreens.kt | D | – | one-line format of "now"; no logic of its own |
| OwnerSentNotificationsScreen | view/OwnerSentNotificationsScreen.kt | C | – | defer: listens to Firestore inside the screen |
| OwnerSitesScreen | view/OwnerSitesScreen.kt | C | – | test render, empty, clicks |
| isCampsiteOwner | view/Ownership.kt | A | OwnershipTests | **tested**: OwnershipTests |
| ownedCampsites | view/Ownership.kt | A | OwnershipTests | **tested**: OwnershipTests |
| reservationsForCampsite | view/Ownership.kt | A | OwnershipTests | **tested**: OwnershipTests |
| LotteryInvitationsSection | view/ProfileScreen.kt | C | – | test empty, accept, decline |
| ProfileHostingSection | view/ProfileScreen.kt | C | UITests | keep |
| ProfileScreen | view/ProfileScreen.kt | C | UITests (admin gating, campsites) | keep |
| deleteProfile | view/ProfileScreen.kt | B | – | defer: Firestore + Storage only |
| loadProfile | view/ProfileScreen.kt | B | – | defer: single read |
| lotterySubtitle | view/ProfileScreen.kt | A | – | **tested**: LotteryTextTests |
| lotteryTitle | view/ProfileScreen.kt | A | – | **tested**: LotteryTextTests |
| removeProfileImage | view/ProfileScreen.kt | B | – | defer: Firestore + Storage only |
| saveProfile | view/ProfileScreen.kt | B | – | defer: single write |
| setNotificationsEnabled | view/ProfileScreen.kt | B | – | defer: single write |
| uploadProfileImage | view/ProfileScreen.kt | B | – | defer: Storage + Firestore only |
| validateEmail | view/ProfileScreen.kt | A\* | ModelAndValidationTests (blank) | **tested**: InstrumentedLogicTests + ModelAndValidationTests (blank) |
| validateName | view/ProfileScreen.kt | A | ModelAndValidationTests | **tested**: ModelAndValidationTests |
| validatePhone | view/ProfileScreen.kt | A\* | – | **tested**: InstrumentedLogicTests (+1 @Ignore, bug #5) |
| averageRating | view/RatingFormat.kt | A | RatingFormatTests | **tested**: RatingFormatTests |
| ratingLabel | view/RatingFormat.kt | A | RatingFormatTests | **tested**: RatingFormatTests |
| ratingRowText | view/RatingFormat.kt | A | RatingFormatTests | **tested**: RatingFormatTests |
| ifEnabled | view/ReservationNotifier.kt | B | – | defer: single read gating a callback |
| send (ReservationNotifier) | view/ReservationNotifier.kt | B | – | defer: Android notification glue |
| sendCancelled | view/ReservationNotifier.kt | B | – | defer: Android notification glue |
| CampsiteRulesDialog | view/ReservationScreen.kt | C | – | test Accept gated by checkbox |
| ChooseCampsiteDialog | view/ReservationScreen.kt | C | – | test choose + decline callbacks |
| ClaimSpotDialog | view/ReservationScreen.kt | C | – | test Next disabled without dates |
| ReservationRecapDialog | view/ReservationScreen.kt | C | – | test recap render + confirm/back + error |
| ReservationScreen | view/ReservationScreen.kt | C | – | defer: loads reservations/lotteries from Firestore |
| askToDecline | view/ReservationScreen.kt | D | – | local function inside a Composable |
| cancelReservation | view/ReservationScreen.kt | B | – | defer: transaction-only |
| claimNights | view/ReservationScreen.kt | A | CampsiteRulesTests | **tested**: BookingDatesTests (+1 @Ignore, bug #13) |
| formatClaimDates | view/ReservationScreen.kt | A | – | **tested**: BookingDatesTests |
| loadReservations | view/ReservationScreen.kt | B | – | defer: single query |
| CampsiteRow | view/SearchScreen.kt | C | – | test render + click |
| SearchScreen | view/SearchScreen.kt | C | UITests | keep |
| filter_search | view/SearchScreen.kt | B | – | extract `matchesCampsiteFilters`, `bookingWindowCovers` |
| qrScanner | view/SearchScreen.kt | D | – | Play Services scanner glue, needs a camera |
| runSearch | view/SearchScreen.kt | D | – | local function inside a Composable |
| searchCampsite | view/SearchScreen.kt | B | – | extract `campsiteMatchesQuery` |
| searchMyCampsites | view/SearchScreen.kt | B | – | defer: single query |
| toCampsiteSafely | view/SearchScreen.kt | B | – | defer: needs a `DocumentSnapshot`, which can't be built without Firestore |
| ToastyTravelToolsApp | view/ToastyTravelToolsApp.kt | C | – | defer: the whole NavHost with live repositories |
| adminOnly | view/ToastyTravelToolsApp.kt | D | – | local wrapper around `AdminGate` (tested) |
| goToExplore | view/ToastyTravelToolsApp.kt | D | – | local navigation helper |
| goToTab | view/ToastyTravelToolsApp.kt | D | – | local navigation helper |
| AdminGate | view/components/AdminGate.kt | C | UITests | keep |
| rememberIsAdmin | view/components/AdminGate.kt | B | – | defer: snapshot listener |
| ConfirmDestructiveDialog | view/components/ConfirmDestructiveDialog.kt | C | via CampsiteActionsSection | test working state |
| ToastyBottomBar | view/components/ToastyBottomBar.kt | C | via bottom bars | covered through the two bars |
| ToastyNavItem | view/components/ToastyBottomBar.kt | C | via bottom bars | covered through the two bars (tab role, selected) |
| ToastyMainBottomBar | view/components/ToastyMainBottomBar.kt | C | UITests | rewrite as one loop over tabs (a11y) |
| ToastyNavRow | view/components/ToastyNavRow.kt | C | – | test click + subtitle |
| ToastySectionLabel | view/components/ToastyNavRow.kt | D | – | uppercases a label; asserting it would be one test per static label |
| ToastyOwnerBottomBar | view/components/ToastyOwnerBottomBar.kt | C | – | one loop over tabs (a11y) |
| ToastyTravelToolsTheme | view/theme/Theme.kt | D | – | theme file |

## Types with meaningful defaults

| type | file | bucket | existing tests | plan |
|---|---|---|---|---|
| Campsite | model/Campsite.kt | A | ModelAndValidationTests, CampsiteRulesTests | **tested**: ModelAndValidationTests, CampsiteRulesTests |
| Lottery | model/Lottery.kt | D | ModelAndValidationTests | defaults carry no business meaning; drop assignment test |
| LotteryInvite | model/LotteryInvite.kt | A | – | **tested**: ModelAndValidationTests |
| Message | model/Message.kt | D | – | plain data holder |
| Reservation | model/Reservation.kt | A | ModelAndValidationTests, CampsiteRulesTests | **tested**: ModelAndValidationTests, CampsiteRulesTests |
| UserProfile | model/UserProfile.kt | A | ModelAndValidationTests | **tested**: ModelAndValidationTests |
| AdminImage, AdminProfile | model/Admin*.kt | D | – | plain data holders |
| LotteryEditInput / LotteryEditResult | view/EditLotteryScreen.kt | D | – | inputs/outputs of `validateLotteryEdit` |
| PendingClaim | view/ReservationScreen.kt | D | – | input of `claimNights` |
| SentNotificationLog | view/OwnerSentNotificationsScreen.kt | D | – | plain data holder |
| RegistrationState, MainTab, OwnerTab | view/… | D | – | enums |
| MainActivity.onCreate | MainActivity.kt | D | – | framework entry point |

## Extracted functions (new, for testability)

Each is a behaviour-preserving refactor: the original function now calls the extracted one,
with the same checks in the same order and the same error messages and exception types.

| function | file | extracted from | bucket | plan |
|---|---|---|---|---|
| lotteryDrawProblem | view/LotteryDraw.kt | drawLottery | A | **tested**: LotteryClaimTests |
| pickLotteryWinners | view/LotteryDraw.kt | drawLottery (takes a `Random`) | A | **tested**: LotteryClaimTests |
| isDueForDraw | view/LotteryDraw.kt | drawDueLotteries | A | **tested**: LotteryClaimTests |
| claimRequestProblem | view/LotteryDraw.kt | claimLotterySpot (takes `nowMillis`) | A | **tested**: LotteryClaimTests |
| lotteryClaimProblem | view/LotteryDraw.kt | claimLotterySpot transaction checks | A | **tested**: LotteryClaimTests |
| isClaimableBy | view/LotteryDraw.kt | loadClaimableLotteries | A | **tested**: LotteryClaimTests |
| lotteryDeclineProblem | view/LotteryDraw.kt | declineLotterySpot | A | **tested**: LotteryClaimTests |
| needsWinNotice | view/LotteryDraw.kt | listenForLotteryWins | A | **tested**: LotteryClaimTests |
| needsLossNotice | view/LotteryDraw.kt | listenForLotteryLosses | A | **tested**: LotteryClaimTests |
| toBookingMillis | view/LotteryDraw.kt | was `private`, now `internal` | A | **tested**: BookingDatesTests |
| hasAvailableDates(`nowMillis`) | view/LotteryDraw.kt | added a defaulted `nowMillis` parameter | A | **tested**: BookingDatesTests |
| campsiteAverageRating | view/CampsiteDetailsScreen.kt | updateScore | A | **tested**: ReviewTests (incl. regression for PR #157) |
| reviewsFromOthers | view/CampsiteDetailsScreen.kt | displayReviews | A | **tested**: ReviewTests |
| qrCodeModules | view/CampsiteDetailsScreen.kt | generateQrCode | A\* | **tested**: InstrumentedLogicTests (+1 @Ignore, bug #6) |
| campsiteMatchesQuery | view/SearchScreen.kt | searchCampsite | A | **tested**: SearchFilterTests |
| matchesCampsiteFilters | view/SearchScreen.kt | filter_search | A | **tested**: SearchFilterTests |
| bookingWindowCovers | view/SearchScreen.kt | filter_search | A | **tested**: SearchFilterTests |
| isOwnerBooking | view/OwnerScreenBooking.kt | loadOwnerReservations | A | **tested**: RepositoryLogicTests |
| asReservationTimestamp | controller/ReservationRepository.kt | was `private`; the identical private copy in OwnerScreenBooking.kt was removed and that file now imports this one | A | **tested**: RepositoryLogicTests (+1 @Ignore, bug #7) |
| ratingAfterRemoval | controller/ReservationRepository.kt | recalculateRating | A | **tested**: RepositoryLogicTests (incl. regression for PR #157) |
| waitlistIsFull | controller/LotteryRepository.kt | joinWaitlist | A | **tested**: RepositoryLogicTests |
| isValidInvite | controller/LotteryRepository.kt | sendInvite | A | **tested**: RepositoryLogicTests |
| mergeLotteryCampsiteIds | controller/LotteryRepository.kt | updateMyCampsites | A | **tested**: RepositoryLogicTests |
| sortMessagesOldestFirst | controller/MessageRepository.kt | listenToConversation | A | **tested**: RepositoryLogicTests |
| lotteryCampsiteFieldsWithout | controller/CampsiteRepository.kt | deleteCampsiteAndRelatedData | A | **tested**: RepositoryLogicTests |
| entrantListFields | view/AdminProfilesScreen.kt | removeEntrantProfile | A | **tested**: RepositoryLogicTests |
| reservationsWithoutEntrant | view/AdminProfilesScreen.kt | removeEntrantProfile | A | **tested**: RepositoryLogicTests |
| lotteryResultText | view/LotteryNotifier.kt | LotteryNotifier.send | A | **tested**: LotteryTextTests |

## Suspected bugs

Found while checking KDoc against the code. None of these were fixed; tests that expose them are
`@Ignore`d with a pointer back here.

| # | where | what |
|---|---|---|
| 1 | view/ConfirmationScreen.kt:96 (`reservationToCsv`) | start/end are written with `Timestamp.toString()` ("Timestamp(seconds=…, nanoseconds=0)"), not as dates; `cancellationToCsv` formats them as yyyy-MM-dd |
| 2 | view/ReservationNotifier.kt:74 (`ReservationNotifier.send`) | same: the confirmation notification text shows raw `Timestamp.toString()` |
| 3 | view/SearchScreen.kt:265 (`filter_search`) | reads `BookingStartDate`/`BookingEndDate` (capitalized) but the app saves `bookingStartDate`/`bookingEndDate`, so lotteries created in the app never match a date filter |
| 4 | view/SearchScreen.kt:283 (`filter_search`) | reservation dates are read with `getString`, but the app saves them as Timestamps, so booked campsites are never filtered out |
| 5 | view/ProfileScreen.kt:133 (`validatePhone`) | the 10–15 length check counts the untrimmed input including spaces/dashes, while the pattern check trims; e.g. a 9-digit number with surrounding spaces passes the length check |
| 6 | view/CampsiteDetailsScreen.kt:1038 (`qrCodeModules`) | assumes a 20-character id: shorter ids throw `IndexOutOfBoundsException`, longer ids are silently cut |
| 7 | controller/ReservationRepository.kt:42 (`asReservationTimestamp`) | the yyyy-MM-dd parse is lenient, so "2026-02-30" becomes March 2 instead of Timestamp(0, 0) |
| 8 | view/OwnerScreenBooking.kt:88 (`loadOwnerReservations`) | also returns the owner's own reservations at other people's campsites on "Bookings for my campsites" |
| 9 | view/AdminDashboardScreen.kt:75 | a "Test Existing Chat" entry with a hard-coded reservation id ships in the admin dashboard |
| 10 | view/CampsiteImages.kt:373–378 (`RemovableThumbnail`) | the "✕" remove-photo button has no content description (TalkBack reads "✕") and a 26dp touch target, below the 48dp minimum |
| 11 | view/LotteryDetailsScreen.kt:466 (`sendWaitlistNotification`) | counts a log as sent before the write succeeds, and `onError` is never called |
| 13 | view/ReservationScreen.kt:829 (`claimNights`) | `(end - start) / DAY` is integer `Long` division, so the `Math.round` that follows never rounds: a stay across the 23-hour spring-forward day (e.g. Mar 13 – Mar 15 in Edmonton) shows 1 night instead of 2. Exposed by `BookingDatesTests.claimNights_springForwardDayStillCountsAsANight` (`@Ignore`) |
| 12 | view/OwnerScreens.kt:293 (`firstBookingDay`) | throws a `NullPointerException` if both `registrationEnd` and `today` are invalid (only reachable by a bad caller) |
