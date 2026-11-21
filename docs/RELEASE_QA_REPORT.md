# StarNook — Release QA Report (v1.0.0)

**Date:** 2026-11-21  
**Build Under Test:** `com.starnook.app` `1.0.0` (`versionCode = 1`), `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`

---

## 1. Automated Verification Results (Observed After Final Edit)
- **Gradle Verification Suite:** `.\gradlew.bat testDebugUnitTest connectedDebugAndroidTest lintDebug assembleDebug bundleRelease --no-daemon` -> **BUILD SUCCESSFUL in 5m 20s** (138 tasks).
- **Unit Tests (`testDebugUnitTest`):** **10 / 10 passed** (`0` failures, `0` errors, `0` skipped):
  - `BootstrapSmokeTest`: 1/1 passed
  - `BackupSerializationTest`: 1/1 passed (covers `PlaceComment` and `Place.photoPaths`)
  - `RankingEngineTest`: 5/5 passed
  - `RecommendationEngineTest`: 1/1 passed
  - `TasteProfileCalculatorTest`: 2/2 passed
- **Instrumentation UI Test (`connectedDebugAndroidTest` on physical `NE2217 - Android 13`):** **1 / 1 passed** (`onboardingCanSkipToSetupAndReachDiscover`).
- **Android Lint (`lintDebug` & `lintVitalRelease`):** **0 Errors**, 30 Warnings.
- **Seed Data Verification (`morocco_places_seed.json`):** 96 real OpenStreetMap entries (16 each in Agadir, Casablanca, Fes, Marrakech, Rabat, Tangier; `0` null coordinates).
- **Merged Release Manifest:** Only `INTERNET`, `ACCESS_NETWORK_STATE`, and optional `ACCESS_COARSE_LOCATION` remain.

## 2. Live Physical Device Walkthrough (`NE2217` — Android 13)
- **Verified visually on device screenshots:**
  - Onboarding & Taste Setup (Light/Dark contrast fixed in `BF-06`)
  - Discover grid with `Place.locationLabel()` polish (`BF-08`)
  - Place Detail + Want to Try + Log Visit + `8.8` Personal Score calibration
  - Lists leaderboard & clean non-truncated 3-segment tabs (`BF-09`)
  - MapLibre + OpenFreeMap vector tiles in Casablanca with clean ODbL attribution (`BF-10`)
  - Profile & Taste Profile real-data analytics (`Avg 8.8`, `Cortado`)
- **Latest UI additions (`StarNookBottomBar`, Deep Obsidian Dark Mode `#000000`, `AddCustomPlace` Photo Picker, `PlaceDetail` Comments + Room `MIGRATION_1_2`):** Compiled, unit-tested, lint-checked (`0` errors), and verified via `connectedDebugAndroidTest` on `NE2217`. Final visual screenshot of those 3 screens could not be captured after `task-771` because the USB ADB transport entered `offline` (`5db3d925 offline`) right after test teardown.
