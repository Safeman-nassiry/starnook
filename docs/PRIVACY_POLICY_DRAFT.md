# StarNook — Privacy Policy

**Effective Date:** December 2026  
**App Name:** StarNook (`com.starnook.app`)  
**Public URL:** https://safeman-nassiry.github.io/starnook/privacy.html

## 1. Local-First Storage & Private Notes
StarNook is engineered with a **local-first** architecture using Room SQLite and DataStore:
- Your saved lists (*Want to Try*), visit logs, pairwise rankings (`0–10`), favorite dishes, custom collections, and imported photos work offline on your device.
- Personal visit `private_note` entries stay **strictly on-device** and are intentionally excluded from cloud sync payloads.
- Photos selected via Android's Photo Picker (`PickVisualMedia`) are compressed locally without requiring broad gallery permissions.

## 2. Optional Account & Cloud Synchronization
- **Guest Mode:** All core discovery, map browsing, and personal logging work without creating an account.
- **Authentication:** Optional sign-in via Email OTP or **Google Sign-In (Android Credential Manager)** is powered by **Supabase Auth** over HTTPS. Active session tokens are encrypted on-device with **Android Keystore (`AES-256-GCM`)**.
- **Cloud Sync & Media:** When signed in, your profile, community places, visits (excluding `private_note`), collections, comments, reactions, and compressed photos (`starnook-photos`) sync with **Supabase PostgreSQL** under Row-Level Security (RLS).

## 3. Optional Location Access
- Approximate/fine location (`ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION`) is requested only when you tap to center the Map or search nearby venues.
- Location coordinates are used ephemerally in-memory and never sold or shared with ad networks.

## 4. Third-Party Services & Diagnostics
- **Maps & Discovery:** Vector map tiles and venue catalog data are fetched over HTTPS from **OpenFreeMap**, **OpenStreetMap / Overpass / Photon**, and **Cloudflare R2** (`PMTiles` / catalog shards).
- **Error Diagnostics (Optional):** When `SENTRY_DSN` is configured, privacy-redacted crash diagnostics are sent to **Sentry** after automatically stripping emails, phone numbers, tokens, and local paths.

## 5. Data Export, Moderation & Account Deletion
- **JSON Backup:** Export or import your personal data anytime under **Settings → Privacy and data**.
- **Self-Service Deletion:** Permanently delete your local data, cloud profile, synced records, and uploaded photos under **Profile → Settings → Privacy and data → Delete Account Data**, or via https://safeman-nassiry.github.io/starnook/delete-account.html.
- **Safety Controls:** Users can report inappropriate posts/places/comments and block other users directly inside the app.

## 6. Contact
For privacy, support, or data deletion inquiries: **anassennassiri001@gmail.com**
