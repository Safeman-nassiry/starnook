# StarNook — Google Play Readiness & Release Checklist

**App Name:** StarNook  
**Application ID:** `com.starnook.app`  
**Target API:** `36` (Android 16 — meets Google Play 2026 API requirement)  
**Min API:** `26` (Android 8.0)  
**Version:** `1.1.1` (`versionCode = 14`)  
**Play Product Flavor:** `play` (`ALLOW_DIRECT_APK_INSTALL = false`, zero `REQUEST_INSTALL_PACKAGES`, zero `AD_ID`)

---

## 0. Account Setup (When Ready to Purchase Google Play Console)
- [ ] Purchase & verify a **Google Play Console** developer account (\$25 one-time registration fee).
- [ ] Keep `const PLAY_STORE_LIVE = false;` in [app.js](app.js) until StarNook is live on Google Play Production (so visitors currently download the working GitHub release without hitting a 404).
- [ ] Once approved for Production on Google Play, set `const PLAY_STORE_LIVE = true;` in [app.js](app.js) and push to GitHub to switch all website CTAs & UTM links to Google Play automatically.

## 1. Build & Signing (Already Ready!)
- [x] `play` and `direct` product flavors separated in `app/build.gradle.kts` (`play` strips `REQUEST_INSTALL_PACKAGES` and APK installer bytecode).
- [x] Signed Play App Bundle built and verified: `app/build/outputs/bundle/playRelease/app-play-release.aab` (`./gradlew bundlePlayRelease`).
- [x] Verified merged `playRelease` manifest contains **zero** `REQUEST_INSTALL_PACKAGES` and **zero** `AD_ID` permissions.
- [ ] Back up your upload keystore (`keystore.properties` + `release.jks`) securely offline outside public Git.
- [ ] Enroll in **Google Play App Signing** inside Play Console when creating the app.

## 2. Global English Store Listing & Visual Assets (Already Ready!)
- [x] Adaptive Launcher Icon (`ic_launcher`, `ic_launcher_round`) and Splash Screen configured.
- [x] Global English Store Short & Full Description ready in [STORE_LISTING.md](STORE_LISTING.md).
- [x] Exported 512×512 PNG app icon: [icon-512x512.png](../marketing/play-store/icon-512x512.png).
- [x] Prepared 1024×500 Feature Graphic: [feature-graphic-1024x500.png](../marketing/play-store/feature-graphic-1024x500.png).
- [x] Prepared 4 framed 1080×1920 phone screenshots in `marketing/play-store/`: [Discover](../marketing/play-store/01_discover_1080x1920.png), [Detail & Ranking](../marketing/play-store/02_ranking_detail_1080x1920.png), [Global Map & Heatmap](../marketing/play-store/03_global_map_1080x1920.png), [Visual Feed](../marketing/play-store/04_visual_feed_1080x1920.png).
- [x] Prepared Global English ad creatives (`marketing/ads/`), 4-week cloud posting schedule ([SOCIAL_SCHEDULE_4WEEKS.csv](../marketing/SOCIAL_SCHEDULE_4WEEKS.csv)), and Reels/Ads playbook ([ADS_AND_REELS_PLAYBOOK.md](../marketing/ADS_AND_REELS_PLAYBOOK.md)).

## 3. Policy, Privacy & Data Safety Declarations
- [x] Public English Privacy Policy hosted at `https://safeman-nassiry.github.io/starnook/privacy.html` ([privacy.html](privacy.html)) with active contact `anassennassiri001@gmail.com`.
- [x] Public English Account Deletion page hosted at `https://safeman-nassiry.github.io/starnook/delete-account.html` ([delete-account.html](delete-account.html)), matched by in-app **Delete Account Data** calling `delete_my_account_data()` RPC on Supabase + wiping local Room/DataStore/files.
- [x] **UGC Moderation Compliance:** Report & Block available on feed posts, place details, and individual comments/replies, plus Blocked Users & Hidden Content management in Settings.
- [ ] Run [202612040005_full_auth_account_deletion.sql](../backend/supabase/migrations/202612040005_full_auth_account_deletion.sql) in Supabase SQL Editor.
- [ ] **Data Safety Form in Play Console:**
  - **Collects/shares data?** **Yes** (optional account/cloud sync).
  - **Encrypted in transit?** **Yes** (HTTPS/TLS across Supabase, OpenFreeMap, OSM/Overpass/Photon, Cloudflare R2, Sentry).
  - **Account deletion available?** **Yes** — in-app + `https://safeman-nassiry.github.io/starnook/delete-account.html`.
  - **Data types:** Personal info (Name, Email, User ID — optional sign-in), Photos (optional uploads), App activity / UGC (visits, ratings, comments, collections — optional sync), Location (Approximate & Precise — optional ephemeral for Map centering, never stored or sold), Crash logs (optional privacy-redacted Sentry).
- [ ] **Ads Declaration:** **"No, my app does not contain ads"**.
- [ ] **App Access:** **"All or some functionality is available without special access"** (Guest browsing works immediately).
- [ ] **Content Rating (IARC):** Complete questionnaire (Food & Drink / Social UGC with active report & block controls).

## 4. Closed Testing Gate (Personal Accounts Created On/After Nov 13, 2023)
- [ ] Upload `app/build/outputs/bundle/playRelease/app-play-release.aab` to **Internal Testing** and review the Pre-launch Report (0 crashes, 0 ANRs, 16 KB page-size alignment check).
- [ ] Promote to **Closed Testing** with **15–20 testers** (minimum **12 opted-in testers** continuously for **14 consecutive days**).
- [ ] Apply for **Production** access, publish, flip `PLAY_STORE_LIVE = true` in `docs/app.js`, and launch paid campaigns from [ADS_AND_REELS_PLAYBOOK.md](../marketing/ADS_AND_REELS_PLAYBOOK.md).
