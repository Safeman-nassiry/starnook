# StarNook — Release Candidate Report (Release 1)

**Date:** 2026-11-21  
**Application Name:** StarNook  
**Application ID:** `com.starnook.app`  
**Version:** `1.0.0` (`versionCode = 1`)  
**SDK Targets:** `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`

---

## 1. Produced Artifacts
- **Debug APK:** `app/build/outputs/apk/debug/app-debug.apk` (`59.74 MB`)
- **Release App Bundle (R8 Minified & Resource-Shrunk):** `app/build/outputs/bundle/release/app-release.aab` (`19.22 MB`)
- **Lint HTML Report:** `app/build/reports/lint-results-debug.html`

## 2. Implemented & Verified Scope
- Warm StarNook Light & Dark Material 3 design system (`#FAF6F0` / `#C85A32` / `#3E6B52`), original adaptive launcher icon & splash screen.
- 3-slide Onboarding + Category/City personalization.
- Visual staggered Discover grid with transparent rule-based recommendations, full Search & Category/City/Price filters, and Add Custom Place.
- Place Detail with Want to Try toggle, Visit History, Private Notes (on-device badge), compressed Android Photo Picker images, and Collections assignment.
- Beli-inspired head-to-head comparative `RankingEngine` (0.0–10.0 Personal Score, skip option, manual reorder, edit, delete confirmation).
- Interactive MapLibre (`android-sdk-opengl`) + OpenFreeMap bright/dark vector map with ODbL attribution, optional approximate location centering, and offline list fallback.
- Real-data Taste Profile, Share Taste Card, JSON Export/Import backup, Privacy Policy screen, and Delete All Personal Data.

## 3. Remaining Owner Steps for Google Play Publication
1. Run manual & instrumentation UI walkthrough on a physical Android device (host `C:` disk space of `0.75–0.78 GB` prevented booting an emulator locally).
2. Generate an upload keystore outside the repository and sign `app-release.aab`.
3. Capture real device screenshots & 512×512 icon / 1024×500 feature graphic, host Privacy Policy URL, and complete Play Console Data Safety / IARC forms per [GOOGLE_PLAY_CHECKLIST.md](GOOGLE_PLAY_CHECKLIST.md).
4. Run Closed Testing (**12 testers for 14 consecutive days** if on a newer personal developer account) before requesting Production approval.
