# StarNook — Release QA Report (v1.0.0)

**Date:** 2026-11-21  
**Build Under Test:** `com.starnook.app` `1.0.0` (`versionCode = 1`), `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`

---

## 1. Automated Verification Results (Observed After Final Edit)
- **Gradle Verification Task:** `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug bundleRelease --no-daemon` -> **BUILD SUCCESSFUL** (107 tasks: 39 executed, 68 up-to-date).
- **Unit Tests (`testDebugUnitTest`):** **10 / 10 passed** (`0` failures, `0` errors, `0` skipped):
  - `BootstrapSmokeTest`: 1/1 passed
  - `BackupSerializationTest`: 1/1 passed
  - `RankingEngineTest`: 5/5 passed (first anchor score, top/bottom binary search insertion, self-exclusion on re-rank, reorder/deletion recalibration)
  - `RecommendationEngineTest`: 1/1 passed
  - `TasteProfileCalculatorTest`: 2/2 passed
- **Android Lint (`lintDebug` & `lintVitalRelease`):** **0 Errors**, 30 Warnings (25 dependency-update hints, 1 `VectorRaster` 288dp splash size hint, 2 `MonochromeLauncherIcon` hints, 1 `ObsoleteSdkInt` `mipmap-anydpi-v26` hint, 1 `ModifierParameter` hint, 1 `UseKtx` hint).
- **Seed Data Verification (`morocco_places_seed.json`):** 96 real OpenStreetMap entries (16 each in Agadir, Casablanca, Fes, Marrakech, Rabat, Tangier; `0` null coordinates).
- **Merged Release Manifest Check:** Verified only `INTERNET`, `ACCESS_NETWORK_STATE`, and optional `ACCESS_COARSE_LOCATION` remain; `ACCESS_FINE_LOCATION` and `ACCESS_WIFI_STATE` stripped cleanly.

## 2. Device / Emulator QA Status & Environment Constraint
- **Compose UI Smoke Test Written:** `app/src/androidTest/java/com/starnook/app/StarNookUiSmokeTest.kt` (not yet executed on live device).
- **Host Emulator Constraint:** Created `medium_phone` (API 36) AVD via `android` CLI, which failed to boot because the host `C:` drive had only `0.78 GB` free disk space (`Your device does not have enough disk space to run avd`). The unbootable AVD was removed cleanly.
- **Required Owner Action Before Play Production:** Install `app-debug.apk` or signed `.aab` on a physical Android device (or host with ≥ 8 GB free disk space) and run the manual checklist in [TEST_PLAN.md](TEST_PLAN.md) plus `./gradlew connectedDebugAndroidTest`.
