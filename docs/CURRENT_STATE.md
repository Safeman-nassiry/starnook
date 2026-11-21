# StarNook — Current State

**As of:** 2026-11-21  
**Stage:** Phase 0 / Phase 1 (Discovery, Audit & Product Planning)

## What Exists Today
- **Workspace:** Empty project root (`c:\Users\hP\Downloads\antigravity\starnook`), now hosting Phase 0–1 planning documentation under `docs/`.
- **Build & Runtime:** No Android project, source code, tests, or APKs exist yet.
- **Environment Ready:** JDK 21, Git, and Android SDK (`platforms/android-35`, `android-36`, `build-tools/36.0.0`, `adb`, `emulator`, and `android-36` / `android-30` Play Store system images) are installed locally.

## What Works
- Local Android SDK tooling (`adb` starts cleanly, SDK 35 & 36 present).

## What Is Missing / Not Yet Built
- Git repository initialization and `.gitignore`.
- Android Gradle project (`settings.gradle.kts`, `build.gradle.kts`, `app/`).
- StarNook Design System, brand assets, app icon, and splash screen.
- Local database (Room), Preferences (DataStore), Domain logic, and UI screens.
- Place discovery dataset (Morocco initial coverage + extensible global schema) and map integration.
- Automated unit, UI, and instrumentation test suites.
- Release signing setup (local-only, never committed) and AAB generation.
