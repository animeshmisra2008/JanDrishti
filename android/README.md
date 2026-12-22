# JanDrishti Android App

Native Android citizen app for JanDrishti: Kotlin, Jetpack Compose Material 3, and an offline-first report outbox. No AI/ML features and no WebView.

## Stack

- Kotlin 2.0.21, AGP 8.11.0, Gradle 8.14.3, compileSdk/targetSdk 35, minSdk 26
- Jetpack Compose (BOM 2025.05.01), Material 3, Navigation Compose, Material icons extended
- Hilt (KSP) dependency injection, Room for drafts/outbox, WorkManager for uploads
- Retrofit + OkHttp + kotlinx.serialization, DataStore preferences for tokens/profile/location
- CameraX capture + Android Photo Picker, Coil images, AOSP `LocationManager` (no Play Services dependency)
- JVM unit tests with JUnit4

## Package layout

```text
app/src/main/java/com/jandrishti/app/
├── JanDrishtiApplication.kt      # @HiltAndroidApp, WorkManager Configuration.Provider
├── MainActivity.kt               # single activity, Compose entry point
├── navigation/                   # routes, NavHost, bottom navigation
├── core/
│   ├── common/                   # catalogs, validators, formatters, idempotency, outbox state
│   ├── database/                 # Room database, outbox entities/DAO
│   ├── datastore/                # session tokens, profile, language, selected location
│   ├── designsystem/             # Material3 theme, badges, cards, fields, states
│   ├── location/                 # LocationManager provider + location repository
│   └── network/                  # Retrofit API, DTOs, auth interceptor, token refresh
└── feature/
    ├── nearby/                   # nearby feed, list/schematic map, location picker
    ├── reports/                  # report form, CameraX capture, submitted screen, outbox
    ├── tracking/                 # report detail, support, before/after verification
    ├── toilets/                  # public toilet discovery with filters and directions
    ├── authentication/           # OTP sign-in
    ├── profile/                  # profile, language, my reports, drafts
    └── activity/                 # local uploads + server report history
```

## Build and run

Requirements: JDK 17/21, Android SDK platform 35 + build-tools, an emulator or device.

```bash
cd android
# Windows
gradlew.bat :app:assembleDebug
gradlew.bat :app:testDebugUnitTest
# macOS / Linux
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Install on a running emulator/device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`local.properties` must point at your SDK (`sdk.dir=...`). It is gitignored.

## Backend URL

Default: `http://10.0.2.2:8000` (the Android emulator's alias for the host machine). Override at build time:

```bash
./gradlew :app:assembleDebug -PJANDRISHTI_API_BASE_URL=http://192.168.1.20:8000
```

Debug builds allow cleartext HTTP for local development; release builds keep cleartext disabled. Media URLs returned as relative paths (`/api/v1/media/...`, `/static/...`) are resolved against the API origin.

## Offline-first report flow

1. The form autosaves into a Room draft; photos are copied into app-private storage, downscaled, re-encoded as JPEG (EXIF/GPS stripped).
2. Submitting validates the draft, persists an `Idempotency-Key`, marks the item `QUEUED`, and schedules unique WorkManager work with a network constraint and exponential backoff.
3. The worker uploads photos one by one (persisting returned media IDs), then calls `POST /reports` with the stored idempotency key.
4. States: `DRAFT → QUEUED → UPLOADING → SUBMITTED`, or `FAILED` with a message. Deterministic `4xx` errors stop automatic retries; the user can retry manually or discard. Network/`5xx` errors retry in the background.
5. The "Report submitted" screen is only reachable after the backend returns a real tracking code. Nothing is ever shown as submitted while it is only queued.

Sign-out clears tokens but never drafts or queued uploads.

## Permissions

`INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`. No storage permissions (Photo Picker), no phone permissions.

If location is denied or unavailable, the app falls back to the Indiranagar demo location and says so in the UI.

## Tests

`gradlew.bat :app:testDebugUnitTest` covers phone normalisation/validation, idempotency keys, outbox transitions, draft validation, URL resolution, and catalog labels. These are JVM tests; no emulator is required.

## Known limitations

- The app has been built and unit-tested locally, but not exercised on a physical device or emulator in this environment.
- The map view is a schematic Compose canvas (no paid Maps SDK or API key).
- OTP delivery uses the backend's dev OTP mode until an SMS provider is integrated.
- UI strings are in English; the 10-language preference is stored, with translation as follow-up work.
