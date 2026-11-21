# StarNook — Google Play Release Checklist (Phase 9)

**App Name:** StarNook  
**Application ID:** `com.starnook.app`  
**Target API:** `36` (Android 16 — meets post-Aug 31, 2026 Play submission requirement)  
**Min API:** `26` (Android 8.0)  
**Version:** `1.0.0` (`versionCode = 1`)

---

## 1. Build & Signing
- [ ] Generate a dedicated release upload keystore **outside** the repository (e.g., `keytool -genkey -v -keystore ~/starnook-upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias starnook`).
- [ ] Configure signing via local untracked `keystore.properties` or environment variables—never commit keystores or passwords.
- [ ] Build signed App Bundle (`./gradlew bundleRelease`) and verify `app/build/outputs/bundle/release/app-release.aab`.
- [ ] Verify Google Play App Signing is enrolled in Play Console.

## 2. Store Listing & Visual Assets
- [x] Adaptive Launcher Icon (`ic_launcher`, `ic_launcher_round`) and Splash Screen configured.
- [x] Store Short & Full Description drafted in [STORE_LISTING.md](STORE_LISTING.md).
- [ ] Export 512×512 high-res PNG app icon for Play Console.
- [ ] Capture 1024×500 Feature Graphic (original StarNook artwork).
- [ ] Capture 4–8 phone screenshots (and optional 7-inch/10-inch tablet screenshots) from the verified release build showing Discover, Place Detail, Comparative Ranking, Lists, Map, and Taste Profile.

## 3. Policy, Privacy & Declarations
- [ ] Host [PRIVACY_POLICY_DRAFT.md](PRIVACY_POLICY_DRAFT.md) on a public HTTPS URL and paste into Play Console.
- [ ] **Data Safety:** Declare local-only storage (no personal data collected/shared to StarNook servers); declare optional approximate location (in-memory only, not stored or shared off-device); note OpenFreeMap vector tile requests when opening Map.
- [ ] **Account Deletion:** Not applicable if no cloud account is created (Release 1 Local-First Core); in-app **Delete All Personal Data** is still provided under Settings.
- [ ] **Ads Declaration:** Declare **"No, my app does not contain ads"**.
- [ ] **Permissions Justification:** `ACCESS_COARSE_LOCATION` is strictly optional for centering the Map; photos use Android Photo Picker (`PickVisualMedia`) requiring zero storage permissions.
- [ ] **App Access:** No login required for reviewers.
- [ ] **Content Rating (IARC):** Complete questionnaire (Food & Drink / Lifestyle, no violence/ads/UGC sharing in R1).

## 4. Testing Track Gate (Personal Accounts Created After Nov 13, 2023)
- [ ] Upload `app-release.aab` to **Internal Testing** first and review Pre-launch Report (crashes, ANRs, accessibility, layout).
- [ ] Promote to **Closed Testing** with at least **12 opted-in testers** remaining opted in for **14 consecutive days** (if publishing under a personal developer account created on/after Nov 13, 2023).
- [ ] Obtain **explicit owner approval** before applying for Production access or publishing.
