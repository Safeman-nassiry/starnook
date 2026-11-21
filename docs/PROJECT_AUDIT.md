# StarNook — Workspace & Environment Audit (Phase 0)

**Date:** 2026-11-21  
**Workspace Path:** `c:\Users\hP\Downloads\antigravity\starnook`  
**Audit Method:** Direct filesystem inspection, Git status check, and local toolchain/SDK verification.

---

## 1. Repository & Codebase Findings

| Area | Observed State | Notes |
|---|---|---|
| **Git Repository** | Not initialized (`fatal: not a git repository`) | Must initialize `git init` and establish branch/commit hygiene before coding. |
| **Project Files** | **Empty directory (0 files, 0 subdirectories)** | Greenfield project. No existing `build.gradle*`, `AndroidManifest.xml`, `app/`, `README.md`, tests, or assets exist. |
| **Framework / Language** | None present | Recommended stack: Native Android (Kotlin + Jetpack Compose + Material 3). |
| **Existing Build / Run Result** | Not runnable (no project/entrypoint exists) | Verified directly via directory listing (`Get-ChildItem -Force`). |
| **Existing Assets & Branding** | None present | Original StarNook icon, splash screen, typography, and color system must be designed from scratch. |
| **Dependencies & Licenses** | None present | Clean slate; all dependencies must be vetted for permissive licenses (Apache-2.0, MIT, BSD) and Play compliance. |
| **Secrets / Credentials** | None present | No `.env`, keystores, or API keys in workspace. Debug keystore exists only in user profile (`~/.android/debug.keystore`). |

---

## 2. Local Development & Build Environment

Verified directly on the host machine (Windows):

- **Java:** OpenJDK `21.0.13.0.2+1-LTS` (Microsoft build) — compatible with Android Gradle Plugin 8.x / 9.x and Kotlin.
- **Android SDK:** Present at `C:\Users\hP\AppData\Local\Android\Sdk`:
  - **Platforms:** `android-35`, `android-36` (satisfies Google Play's Aug 31, 2026 requirement of `targetSdk = 36`).
  - **Build Tools:** `35.0.0`, `35.0.1`, `36.0.0`.
  - **Platform Tools:** `adb.exe` present (daemon starts cleanly; `0` devices currently attached).
  - **Emulator:** `emulator.exe` present; `Android_Emulator_Hypervisor_Driver` present under `extras/google`.
  - **System Images:** `android-30` (`google_apis_playstore` `x86` & `x86_64`) and `android-36` (`google_apis_playstore` `x86_64`).
  - **AVDs:** None configured yet (`~/.android/avd` does not exist); an AVD can be created using `android-36` and `android-30` images once `cmdline-tools` / `avdmanager` or `android` CLI is available.
- **Other Tools in PATH:** `git`, `node`, `python` (3.12).
- **Missing from PATH / SDK:** `gradle` (each Gradle project should include its own Gradle Wrapper `./gradlew`), `cmdline-tools` (needed if creating AVDs via `avdmanager`), and `android` CLI.

---

## 3. Baseline Execution Record

Because `c:\Users\hP\Downloads\antigravity\starnook` contains no source code or build files, there is no existing application to compile or run at Phase 0. Milestone 1 will bootstrap the Android Gradle project, verify `./gradlew assembleDebug` and unit tests, and configure an Android 36 emulator profile (plus an API 30 lower-tier profile) for UI and performance testing.

---

## 4. Audit Summary & Immediate Priorities

1. **Greenfield Reality:** Because no legacy code exists, there is zero legacy technical debt to untangle, but **every foundational layer** (Git, Gradle, Kotlin/Compose architecture, data model, place data pipeline, design system, and Play Store compliance) must be built intentionally.
2. **Backend Boundary Decision:** Without an existing backend or owner-provisioned cloud account, Release 1 must decide between a **Local-First Architecture** (zero server cost, immediate onboarding, full Beli-style tracker/ranking/collections/taste-profile/map + shareable cards) vs. a **Cloud Social Architecture** (requiring owner-approved Firebase/Supabase setup).
3. **Google Play Readiness:** Target API level must be **API 36 (Android 16)** to meet the post-August 31, 2026 Google Play requirement for new app submissions. Personal developer accounts created after Nov 13, 2023 also require **12 opted-in testers for 14 consecutive days** in Closed Testing before Production release.
