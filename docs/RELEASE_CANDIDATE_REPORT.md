# StarNook — Release Candidate Report (Release 1)

**Date:** 2026-11-21  
**Application Name:** StarNook  
**Application ID:** `com.starnook.app`  
**Version:** `1.0.0` (`versionCode = 1`)  
**SDK Targets:** `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`

---

## 1. Produced Artifacts
- **Debug APK:** `app/build/outputs/apk/debug/app-debug.apk` (`59.76 MB`)
- **Release App Bundle (R8 Minified & Resource-Shrunk):** `app/build/outputs/bundle/release/app-release.aab` (`19.21 MB`)
- **Lint HTML Report:** `app/build/reports/lint-results-debug.html` (`0` errors)

## 2. Implemented & Verified Scope
- Sleek Instagram-inspired bottom navigation bar (`StarNookBottomBar`) and Deep Obsidian Dark Mode (`#000000` canvas, `#121214` / `#1F1F23` cards) alongside warm Alabaster Light Mode (`#FAF6F0`), plus original StarNook adaptive icon & splash screen.
- 3-slide Onboarding + Category/City personalization.
- Visual staggered Discover grid with transparent rule-based recommendations, full Search & Category/City/Price filters, and **Add Custom Place with Gallery Photo Picker** (up to 5 compressed photos).
- Place Detail with Want to Try toggle, Visit History, Private Notes (on-device badge), compressed photos, **Comments thread** (`PlaceComment` in Room v2), and Collections assignment.
- Beli-inspired head-to-head comparative `RankingEngine` (0.0–10.0 Personal Score, skip option, manual reorder, edit, delete confirmation).
- Interactive MapLibre (`android-sdk-opengl`) + OpenFreeMap bright/dark vector map with ODbL attribution, optional approximate location centering, and offline list fallback.
- Real-data Taste Profile, Share Taste Card, JSON Export/Import backup, Privacy Policy screen, and Delete All Personal Data.

## 3. External Credentials Needed for Optional Cloud Auth & Multi-User Comments
- **Google (Gmail) & Meta Sign-In + Multi-User Public Comments** were intentionally **not faked** with placeholder buttons. To enable real OAuth login and cloud-moderated comments, owner provisioning is required for:
  1. A backend project (**Firebase** `google-services.json` or **Supabase** URL/anon key) + published Account Deletion URL.
  2. **Google Cloud OAuth 2.0 Web Client ID** (plus release SHA-1 fingerprint) for Credential Manager Google Sign-In.
  3. **Meta for Developers App ID & Client Token** for Facebook/Meta Login.
  4. Public comment moderation / report / block enforcement rules.

## 4. Remaining Owner Steps for Google Play Publication
1. Generate an upload keystore outside the repository and sign `app-release.aab`.
2. Capture final store screenshots & 512×512 icon / 1024×500 feature graphic, host Privacy Policy URL, and complete Play Console Data Safety / IARC forms per [GOOGLE_PLAY_CHECKLIST.md](GOOGLE_PLAY_CHECKLIST.md).
3. Run Closed Testing (**12 testers for 14 consecutive days** if on a newer personal developer account) before requesting Production approval.
