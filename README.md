# Toasty Travel Tools

An Android app for booking campsites through lotteries. Anyone can browse campsites, join a
campsite's lottery and, if they win, claim a spot. Anyone can also list their own campsite and
manage it: edit it, run lotteries, see bookings and message guests. Admins get extra moderation
tools.

The app works like Airbnb for browsing and like Instagram for ownership. There are no modes:
everyone uses the same app, and owner tools appear on the campsites you listed.

Built for CMPUT 301 (Fall 2026) by team Toasty.

## Features

- **Explore:** every campsite is listed when the app opens. Search by name, description,
  location or tag, or filter by location, date, number of guests and tags.
- **Campsite details:** photos, rating, max guests, description and reviews. Join or leave an
  active lottery, and rate a campsite you've stayed at.
- **Lotteries:** the app draws winners automatically when registration ends, each time it comes
  to the foreground. Winners pick their dates in Reservations and get a notification if
  notifications are on. They can also decline.
- **Reservations:** active and past stays. Cancel with confirmation, download a CSV
  confirmation, and message the campsite owner.
- **List a campsite:** the "List a campsite" button on Explore or Profile. You become the
  campsite's owner.
- **Owner tools:** on a campsite you own, the Details page shows **Edit**, **Delete** (with a
  confirmation), **Create lottery** and **View bookings**.
- **Profile:** your info and photo, notification setting, **My campsites**, **Bookings for my
  campsites** (with guest messaging) and, for admins, **Admin tools**.
- **Admin tools:** manage campsites, user profiles, uploaded images and reviews.

## Tech stack

| | |
|---|---|
| Language | Kotlin 2.2 |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Backend | Firebase Cloud Firestore and Firebase Storage |
| Images | Coil |
| Build | Gradle (Kotlin DSL), Android Gradle Plugin 9.4 |
| Android | minSdk 24, targetSdk 37 |

## Getting started

### Requirements

- A recent Android Studio
- JDK 17 (the version CI uses)
- An emulator or a device running Android 7.0 (API 24) or newer

### Run it

1. Clone the repository and open the `ToastyTravelTools/` folder in Android Studio. That folder
   is the Gradle project; the repository root is not.
2. Let Gradle sync.
3. Run the `app` configuration on an emulator or device.

From the command line:

```bash
cd ToastyTravelTools
./gradlew assembleDebug     # build the debug APK
./gradlew installDebug      # install it on a connected device or emulator
```

### Firebase

The app connects to the team's Firebase project through
`ToastyTravelTools/app/google-services.json`, which is committed to the repo. To use your own
Firebase project, replace that file with yours and enable Cloud Firestore and Storage.

## How it works

### Identity

There is no login. The current user is the device, identified by
`Settings.Secure.ANDROID_ID` (called `deviceId` in the code). On first launch the app asks for a
name, email and phone number, then saves the profile to `entrants/{deviceId}`.

### Ownership

When you list a campsite, its `ownerId` is set to your `deviceId`. A campsite is yours when
`campsite.ownerId == deviceId` (see `view/Ownership.kt`). On campsites you own:

- the Details page shows the owner tools instead of the lottery join button
- the campsite appears under **My campsites** on your Profile

### Admins

A profile is an admin when `entrants/{deviceId}.role` is `"admin"`. Admins see an
**Admin tools** entry on their Profile. The admin screens (`admin`, `admin_campsites`,
`admin_profiles`, `admin_images` and `admin_reviews`) are wrapped in `AdminGate`:

- while the role is still loading, they show a spinner and no admin content
- non-admins are sent back to Explore

**To make someone an admin:**

1. Find the device's ID: `adb shell settings get secure android_id`.
2. In the Firebase console, open `entrants/{that id}` and set `role` to `"admin"`.

The app has no way to promote yourself.

> **Note:** the admin check only hides screens in the app. It is not access control. To keep
> non-admins from reading or writing admin data directly, your Firestore security rules have to
> check the role too.

### Navigation

| Route | Screen |
|---|---|
| `search` | **Explore** (start screen) |
| `reservation` | Reservations |
| `profile/{deviceId}` | Profile |
| `details/{campsiteId}` | Campsite details (owner tools on your own campsites) |
| `owner_add` | Add campsite |
| `owner_edit_campsite?campsiteId=` | Edit campsite (the campsite can be preselected) |
| `owner_create_lottery?campsiteId=` | Create lottery (the campsite can be preselected) |
| `owner_booking?campsiteId=` | Bookings for your campsites (optionally just one) |
| `chat/{reservationId}` | Chat between a guest and the owner about one reservation |
| `confirmation/{id}`, `claimed_confirmation`, `cancelled_confirmation` | Reservation results |
| `admin`, `admin_*` | Admin tools (admins only) |

Explore, Reservations and Profile share one bottom bar. The navigation graph is in
`view/ToastyTravelToolsApp.kt`.

### Data

Firestore collections:

| Collection | Holds |
|---|---|
| `entrants` | User profiles: name, email, phone, role, notification setting, photo URL |
| `campsites` | Campsites: name, location, description, occupancy, tags, photos, rating, `ownerId` |
| `lotteries` | Lotteries: campsites, registration and booking dates, winners, waitlist |
| `reservations` | Bookings: campsite, entrant, dates, guests, status, review score |
| `messages` | Chat messages and written reviews |

Firebase Storage holds campsite photos under `campsite_images/{campsiteId}/` and profile photos
under `profile_images/{deviceId}.jpg`.

## Project structure

```
ToastyTravelTools/
├── design-tokens.md            # colours, type, shapes and spacing from the Figma mockups
└── app/src/
    ├── main/java/com/example/toastytraveltools/
    │   ├── MainActivity.kt
    │   ├── model/              # data classes: Campsite, Lottery, Reservation, Message, UserProfile, ...
    │   ├── controller/         # Firestore/Storage repositories (campsites, lotteries, reservations, messages)
    │   └── view/               # Compose screens, navigation, lottery drawing and notifications
    │       ├── components/     # shared UI: bottom bar, nav rows, confirmation dialog, AdminGate
    │       └── theme/          # Material 3 theme: Color, Type, Shape
    ├── test/                   # unit tests
    └── androidTest/            # Compose UI tests
```

## Design system

The UI follows the team's Figma mockups. The values are documented in
[`ToastyTravelTools/design-tokens.md`](ToastyTravelTools/design-tokens.md) and implemented in
`view/theme/`:

- colours come from `MaterialTheme.colorScheme` (forest green, sage, clay and cream)
- text uses the Lato font through `MaterialTheme.typography`
- corners come from `MaterialTheme.shapes`
- screens use 20dp side margins and 12dp spacing between blocks

Pieces used on three or more screens live in `view/components/`.

## Testing

```bash
cd ToastyTravelTools
./gradlew testDebugUnitTest            # unit tests (no device needed)
./gradlew connectedDebugAndroidTest    # Compose UI tests (needs a running emulator or device)
```

- **Unit tests** (`app/src/test`): models, profile validation, ownership checks and rating
  display.
- **UI tests** (`app/src/androidTest/.../UITests.kt`): the Explore screen, the add-campsite and
  create-lottery forms, the owner and guest views of campsite details, delete confirmation, the
  admin entry on Profile, and the admin route guard. Ownership and admin role are passed in as
  parameters, so these tests don't depend on what's in Firestore.

## Continuous integration

GitHub Actions (`.github/workflows/CI.yml`) runs on pushes to `main`, on pull requests, and on
demand. It builds the debug APK and runs the unit tests on JDK 17. The UI tests need an
emulator, so CI doesn't run them; run them locally before opening a pull request.

## License

Licensed under the Apache License 2.0. See [LICENSE](LICENSE).
