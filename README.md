# Marvel MCU Tracker — Native Android App

A pure native Android app built with **Kotlin + Jetpack Compose (Material 3)** that connects directly to the same live **Firebase (`marvel-mcu-tracker`)** backend and **Render TMDB proxy** used by the [MARVEL-MCU-TRACKER web app](https://github.com/Shashwat0213/MARVEL-MCU-TRACKER).

## Features

### User Experience
- **Auth & Guest Mode:** Email/Password Sign In, Sign Up, Password Reset, and offline Guest Mode (merges local guest progress automatically on sign-in).
- **Home Dashboard:** Live story progress bar, Watched / Favorites / Remaining stats, active **Countdown Banner** (IST formatting + live 1-second tick + default fallback hide/show), **Recommended Next** card, and inline display name editor.
- **7 Hero Themes + Light/Dark Mode:** Stark, Asgard, Hulk, Wakanda, Sanctum, Doomsday, and Spider-Verse accents that persist across both Dark and Light modes.
- **Full Catalog:** Search across title/cast/genres/phase/year, filter chips (`All`, `Movies`, `Series`, `Specials`, `Watched`, `Unwatched`, `Favorites`, `Dropped`), natural sorting (`Story Order`, `Title`, `Year`, `Rating`, `Phase`), pull-to-refresh, and offline JSON cache.
- **Detail Dialog:** Backdrop banner, metadata pills, safe external links (`Trailer`, `Watch Now`, `Download`), cast, genres, and Watched / Favorite / Drop toggles.
- **Profile:** Account info, cloud sync trigger, theme/light mode controls, Reset Tracker dialog, and Feedback submission (saves to Firestore + Web3Forms email relay).

### Admin Control Center (6 Tabs)
Visible only to accounts with `role == "admin"` (or primary owner `mcutrackersupport@gmail.com`):
1. **Stats (Dashboard):** Total users, movies, watched, favorites (orphan IDs excluded), and Top 5 Most Watched progress bars.
2. **Add / Edit Movie:** TMDB Auto-Fill search via Render proxy (with cold-start status hint & race protection), full metadata form, Save & Publish / Save Draft, and ID-rename orphan warning confirmation.
3. **Catalog:** Search + All/Published/Draft filter, Edit, and Delete with confirmation.
4. **Timers:** Create, edit, and delete release countdown timers using native Android Date/Time pickers (IST → ISO-8601), overwrite confirmation for duplicate slugs, `LIVE` / `UPCOMING` / `EXPIRED` status pills, and **Default Fallback Countdown** Show/Hide toggle (`timers/default-settings`).
5. **Users:** Search users and Promote/Demote roles with primary owner & self-demotion protection.
6. **Feedback:** View submitted user feedback with timestamps and delete entries.

## Tech Stack
- **Language / UI:** Kotlin 2.0.21, Jetpack Compose (BOM `2024.10.01`), Material 3
- **Networking / Data:** OkHttp `4.12.0`, `kotlinx-serialization-json`, Firebase Auth & Firestore REST v1 APIs (no `google-services.json` required to build!)
- **Images:** Coil Compose `2.7.0`
- **Min / Target SDK:** `minSdk = 24` (with `java.time` core library desugaring), `compileSdk = 35`, `targetSdk = 35`

## Build Instructions

```bash
# Build debug APK
./gradlew assembleDebug
```

Output APK location:
```
app/build/outputs/apk/debug/app-debug.apk
```

You can also open this folder directly in **Android Studio** (Ladybug or newer) and click **Run** on a device or emulator.

## Optional: Enabling Native Google Sign-In
The app compiles and runs immediately using Firebase REST APIs (Email/Password, Sign Up, Password Reset, and Guest Mode work out of the box). To add native Google Sign-In later:
1. Open Firebase Console → Project `marvel-mcu-tracker` → **Project Settings** → Add Android App (`com.shashwat.mcutracker`).
2. Add your debug/release **SHA-1** fingerprint.
3. Download `google-services.json` into `app/google-services.json` (already `.gitignore`d — never commit it).
4. Add the Google Services Gradle plugin and Credential Manager / Google Identity dependency.

## Security & Git Hygiene
- APKs, AABs, keystores (`*.jks`, `*.keystore`), `local.properties`, and `google-services.json` are excluded in `.gitignore`.
- Uses `usesCleartextTraffic="false"` and validates external URLs to `http://` or `https://` before launching intents.
- Matches the web app's Firestore schema, including safe non-reserved config doc ID `timers/default-settings`.
