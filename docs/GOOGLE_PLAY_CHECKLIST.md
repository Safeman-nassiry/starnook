# StarNook — Google Play Release Checklist

**App Name:** StarNook  
**Application ID:** `com.starnook.app`  
**Target API:** `36` (Android 16 — meets Google Play 2026 API requirement)  
**Min API:** `26` (Android 8.0)  
**Version:** `1.1.1` (`versionCode = 14`)  
**Play Product Flavor:** `play` (`ALLOW_DIRECT_APK_INSTALL = false`, zero `REQUEST_INSTALL_PACKAGES`)

---

## 1. Build & Signing
- [x] `play` and `direct` product flavors separated in `app/build.gradle.kts` (`play` strips `REQUEST_INSTALL_PACKAGES` and APK installer APIs).
- [ ] Ensure your release upload keystore (`keystore.properties` + `release.jks`) is backed up securely offline outside public Git.
- [ ] Build the signed Play App Bundle:
  ```bash
  ./gradlew bundlePlayRelease
  ```
  Verify output exists at `app/build/outputs/bundle/playRelease/app-play-release.aab`.
- [ ] Verify merged `playRelease` manifest contains **zero** `REQUEST_INSTALL_PACKAGES` permissions.
- [ ] Enroll in **Google Play App Signing** in Play Console.

## 2. Store Listing & Visual Assets
- [x] Adaptive Launcher Icon (`ic_launcher`, `ic_launcher_round`) and Splash Screen configured.
- [x] Store Short & Full Descriptions drafted in **العربية**, **English**, and **Français** in [STORE_LISTING.md](STORE_LISTING.md).
- [x] Exported 512×512 PNG app icon: [icon-512x512.png](../marketing/play-store/icon-512x512.png).
- [x] Prepared 1024×500 Feature Graphic: [feature-graphic-1024x500.png](../marketing/play-store/feature-graphic-1024x500.png).
- [x] Prepared 4 framed 1080×1920 phone screenshots in `marketing/play-store/`: [Discover](../marketing/play-store/01_discover_1080x1920.png), [Detail & Ranking](../marketing/play-store/02_ranking_detail_1080x1920.png), [Global Map & Heatmap](../marketing/play-store/03_global_map_1080x1920.png), [Visual Feed](../marketing/play-store/04_visual_feed_1080x1920.png).
- [x] Prepared localized **Arabic (`ar`)** Play Store Feature Graphic & 4 screenshots in `marketing/play-store/ar/` + multi-channel ad creatives in `marketing/ads/` + 4-week cloud schedule ([SOCIAL_SCHEDULE_4WEEKS.csv](../marketing/SOCIAL_SCHEDULE_4WEEKS.csv)) & playbook ([ADS_AND_REELS_PLAYBOOK_AR.md](../marketing/ADS_AND_REELS_PLAYBOOK_AR.md)).

## 3. Policy, Privacy & Data Safety Declarations
- [x] Public Privacy Policy hosted at `https://safeman-nassiry.github.io/starnook/privacy.html` ([privacy.html](privacy.html)) with active contact `anassennassiri001@gmail.com`.
- [x] Public Account Deletion page hosted at `https://safeman-nassiry.github.io/starnook/delete-account.html` ([delete-account.html](delete-account.html)), matched by in-app **Delete Account Data** calling `delete_my_account_data()` RPC on Supabase + wiping local Room/DataStore/files.
- [x] **UGC Moderation Compliance:** Report & Block available on feed posts, place details, and individual comments/replies, plus Blocked Users & Hidden Content management in Settings.
- [ ] **Data Safety Form in Play Console:**
  - **Does your app collect or share any required user data types?** **Yes** (when users optionally sign in / sync to cloud).
  - **Is all data encrypted in transit?** **Yes** (HTTPS/TLS across Supabase, OpenFreeMap, OSM/Overpass/Photon, Cloudflare R2, Sentry).
  - **Can users request data deletion?** **Yes** — provide both in-app instructions and URL `https://safeman-nassiry.github.io/starnook/delete-account.html`.
  - **Data types to declare:**
    - *Personal info (Name, Email address, User IDs)* — Optional account creation/sign-in via Google or Email OTP (Supabase Auth); App functionality, Account management.
    - *Photos (User-uploaded venue/avatar photos)* — Optional when user uploads photos; App functionality.
    - *App activity / User-generated content (Visits, ratings, comments, collections)* — Optional cloud sync; App functionality.
    - *Location (Approximate & Precise)* — Collected ephemerally only when user centers Map or searches nearby (optional; not stored on servers or shared for ads).
    - *App info & performance (Crash logs / diagnostics)* — Optional via privacy-redacted Sentry if `SENTRY_DSN` is enabled at build time.
- [ ] **Ads Declaration:** Declare **"No, my app does not contain ads"**.
- [ ] **App Access:** Declare **"All or some functionality is available without special access"** (Guest browsing works immediately without sign-in; optionally provide a test email OTP note if reviewing cloud sync).
- [ ] **Content Rating (IARC):** Complete questionnaire (Food & Drink / Social UGC with active report & block controls).

## 4. Closed Testing Gate (Personal Developer Accounts Created On/After Nov 13, 2023)
- [ ] Upload `app/build/outputs/bundle/playRelease/app-play-release.aab` to **Internal Testing** first and inspect the Play Pre-launch Report (0 crashes, 0 ANRs, 16 KB page-size alignment check).
- [ ] Promote to **Closed Testing** and recruit **15–20 testers** (minimum **12 opted-in testers** continuously for **14 consecutive days**).
- [ ] Encourage testers to actively browse, rank places, open the Map, and submit feedback before applying for **Production** access.
