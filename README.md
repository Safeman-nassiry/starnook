<div align="center">

<a href="https://safeman-nassiry.github.io/starnook/">
  <img src="docs/assets/github/hero-banner.jpg" alt="starnook — Global Visual Café & Restaurant Discovery" width="100%" />
</a>

<br />

# starnook

**Global visual-first café & restaurant discovery — built on editorial photography, pairwise personal taste ranking, open worldwide maps, and local-first cloud sync.**

<p>
  <a href="https://github.com/Safeman-nassiry/starnook/releases/latest">
    <img src="https://img.shields.io/github/v/release/Safeman-nassiry/starnook?style=for-the-badge&color=10B981&label=Release" alt="Latest Release" />
  </a>
  <a href="https://github.com/Safeman-nassiry/starnook/actions/workflows/ci.yml">
    <img src="https://img.shields.io/github/actions/workflow/status/Safeman-nassiry/starnook/ci.yml?style=for-the-badge&label=Android%20CI" alt="Android CI" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026--36)-0C4137?style=for-the-badge&logo=android&logoColor=10B981" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-18181B?style=for-the-badge&logo=kotlin&logoColor=F59E0B" alt="Kotlin & Jetpack Compose" />
  <img src="https://img.shields.io/badge/Backend-Supabase%20RLS-0C4137?style=for-the-badge&logo=supabase&logoColor=10B981" alt="Supabase RLS" />
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-F59E0B?style=for-the-badge" alt="MIT License" />
  </a>
</p>

<p>
  <a href="https://github.com/Safeman-nassiry/starnook/releases/latest"><strong>⬇️ Download Signed APK (Latest)</strong></a>
  &nbsp;&middot;&nbsp;
  <a href="https://safeman-nassiry.github.io/starnook/"><strong>🌐 Live Showcase</strong></a>
  &nbsp;&middot;&nbsp;
  <a href="#-inside-starnook"><strong>Screenshots</strong></a>
  &nbsp;&middot;&nbsp;
  <a href="#-architecture"><strong>Architecture</strong></a>
  &nbsp;&middot;&nbsp;
  <a href="#-quick-start"><strong>Quick Start</strong></a>
  &nbsp;&middot;&nbsp;
  <a href="SECURITY.md"><strong>Security</strong></a>
</p>

</div>

---

## ✨ Inside StarNook

> Designed with gallery-grade restraint on a pure OLED dark canvas and crisp light theme — with full **8-language localization**: **English**, **العربية (RTL)**, **Français**, **Español**, **Deutsch**, **Português**, **Italiano**, and **Türkçe**.

<div align="center">
<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/assets/github/screens/discover.jpg" alt="Discover Feed & Top Rated Shelf" width="210" />
      <br /><sub><strong>Discover & Top Rated</strong></sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/assets/github/screens/feed.jpg" alt="Editorial Visual Feed & Reactions" width="210" />
      <br /><sub><strong>Editorial Feed & Reactions</strong></sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/assets/github/screens/detail.jpg" alt="Place Detail & Taste Match" width="210" />
      <br /><sub><strong>Place Detail & Taste Match</strong></sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/assets/github/screens/search.jpg" alt="Visual Boards & Live OSM Search" width="210" />
      <br /><sub><strong>Visual Boards & Live Search</strong></sub>
    </td>
  </tr>
</table>
</div>

---

## 🎯 Why StarNook?

Most food apps drown great places in inflated 5-star noise, ad-heavy lists, and sluggish webviews. **starnook** is built natively in Kotlin & Jetpack Compose to feel instant, honest, and private:

| Capability | What Makes It Different |
| :--- | :--- |
| **⚖️ Pairwise Personal Ranking (0–10)** | Instead of guessing arbitrary star ratings, log a visit into a sentiment tier (*Loved it*, *It was good*, *Wasn't for me*) and compare head-to-head to compute an honest, calibrated **0–10 personal score**. |
| **🗺️ Open Interactive Maps & Heatmap** | Powered by **MapLibre GL** + **OpenFreeMap** + **OpenStreetMap** — browse clustered neighborhood pins, toggle live activity heatmaps, and pull live spots around any city worldwide with zero paid map API bills. |
| **⚡ Offline-First + Bi-Directional Cloud Sync** | Instant local reads via **Room (WAL)** and **DataStore**, paired with a durable transactional **Sync Outbox**, compressed **Supabase Storage** photo uploads (`starnook-photos`), and **keyset-paginated Pull Sync** with batched `IN(...)` comment loading (**zero N+1 queries**). |
| **🌍 Native 8-Language UX (`EN` · `AR` · `FR` · `ES` · `DE` · `PT` · `IT` · `TR`)** | **515 translatable strings + 14 CLDR plural rules** localized across 8 global languages — including full Arabic RTL layout & plurals — switch languages live in Settings without restarting. |
| **🔒 Privacy-First & Zero-Trust Security** | Personal visit `private_note` entries stay **strictly on-device** (never synced to cloud), tokens are encrypted in **Android Keystore (AES-256-GCM)**, PostgreSQL enforces strict **Row-Level Security (RLS)**, and diagnostics automatically redact PII & tokens. |
| **🎨 Tactile Social Interactions** | Double-tap heart bursts, drag-to-pick emoji reactions, 1–5★ + radiant **Superstar** ratings, threaded comments with atomic likes, custom collections, and one-tap **JSON Backup & Restore**. |

---

## 🏗️ Architecture

```mermaid
flowchart LR
    UI["Jetpack Compose UI\nMaterial 3 · 8 Languages (incl. AR RTL)"] --> VM["StarNookViewModel\nStateFlow · Indexed O(1) Lookups"]
    VM --> REPO["StarNookRepository\nAtomic Transactions · Rate Limiter"]
    REPO --> ROOM[("Room SQLite (WAL)\nPlaces · Visits · Outbox · Comments")]
    REPO --> PREFS[("DataStore + Keystore\nPreferences · AES-256-GCM JWT")]

    WM["WorkManager\nCloudSyncWorker · Maintenance"] --> REPO
    WM --> SYNC["SupabaseCloudSyncGateway\nOutbox Push · Keyset Pull · Zero N+1"]
    VM --> SYNC

    SYNC --> SUPA[("Supabase PostgreSQL\nRLS Policies · Atomic RPCs")]
    SYNC --> BUCKET[("Supabase Storage\nstarnook-photos (≤3MB WebP/JPG)")]
    VM --> OSM["OpenStreetMap & Photon\nLive Discovery · MapLibre GL"]
    REPO --> SENTRY["ErrorTracker\nLocal Ring Buffer + Optional Sentry"]
```

---

## 🛠️ Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **UI & Navigation** | Kotlin · Jetpack Compose · Material 3 · Navigation Compose · Coil 3 |
| **Local Persistence** | Room (v1 → v6 tested migrations, WAL mode) · DataStore Preferences · Android Keystore |
| **Background & Sync** | WorkManager · OkHttp (HTTP cache) · Kotlinx Serialization · Transactional Outbox |
| **Cloud Backend (Optional)** | Supabase PostgreSQL · Row-Level Security (RLS) · Atomic SQL RPCs · Supabase Storage · GoTrue Email OTP |
| **Maps & Discovery** | MapLibre Android SDK · OpenFreeMap vector tiles · OpenStreetMap Overpass & Photon |
| **Observability & Quality** | Privacy-redacted `ErrorTracker` (+ optional Sentry DSN) · Sliding-window rate limiting · R8 minification · JUnit + Robolectric + MockWebServer + Compose UI Tests |

---

## ✅ Engineering & Quality Scorecard (v3.5.0)

| Check | Status | Details |
| :--- | :---: | :--- |
| **Unit, Room Concurrency & MockWebServer Tests** | ![49/49](https://img.shields.io/badge/49%2F49_Passing-10B981?style=flat-square) | Migrations v1→v6, concurrent ranking, Direct Updater, Storage upload, keyset Pull Sync, 10k-row benchmark |
| **Android Emulator End-to-End UI Tests** | ![5/5](https://img.shields.io/badge/5%2F5_Passing-10B981?style=flat-square) | Verified on Android 16 (API 36) against live Supabase (`error_events.json = []`) |
| **Android Lint (Code / Resources / Manifest)** | ![0 Warnings](https://img.shields.io/badge/0_Code%2FRes_Warnings-10B981?style=flat-square) | 0 errors, 0 hints, 0 unused resources, full CLDR plural parity across all 8 locales |
| **Release Build & Signature** | ![v3.5.0](https://img.shields.io/badge/Signed_v3.5.0_APK-0C4137?style=flat-square) | R8-minified, resource-optimized, verified with `apksigner` (APK Signature Scheme v2) |

---

## 🚀 Quick Start

### 1. Install on Android (No Build Needed)
Download the latest signed APK directly from [**GitHub Releases**](https://github.com/Safeman-nassiry/starnook/releases/latest) and install it on any device running **Android 8.0+ (API 26+)**.

### 2. Build from Source (Zero-Config Local-First Mode)
```bash
git clone https://github.com/Safeman-nassiry/starnook.git
cd starnook
./gradlew assembleDebug
```
> Works immediately with **zero API keys or secrets** using local Room storage, global OpenStreetMap live search, and open vector maps.

### 3. Connect Your Own Free Cloud Backend (Optional)
1. Create a free project on [Supabase](https://supabase.com) and run the 3 SQL migrations in order from [`backend/supabase/migrations/`](backend/supabase/migrations/):
   - `202611270001_initial_schema.sql`
   - `202611270002_rls_and_atomic_rpcs.sql`
   - `202611270003_storage_buckets.sql`
2. Add your public client configuration to your gitignored `local.properties`:
   ```properties
   SUPABASE_URL=https://<your-project>.supabase.co
   SUPABASE_ANON_KEY=<your-publishable-or-anon-key>
   SENTRY_DSN=<optional-sentry-dsn>
   ```
3. Run verification & build:
   ```bash
   ./gradlew testDebugUnitTest lintDebug assembleDebug
   ```

---

## 📚 Documentation & Operations

- 🌐 **Live Landing Page & Privacy Docs:** [safeman-nassiry.github.io/starnook](https://safeman-nassiry.github.io/starnook/)
- 🔐 **Security Policy & Threat Model:** [`SECURITY.md`](SECURITY.md)
- 🤝 **Contributing Guide:** [`CONTRIBUTING.md`](CONTRIBUTING.md)
- 💾 **Backup & Disaster Recovery Runbook:** [`docs/BACKUP_AND_RECOVERY.md`](docs/BACKUP_AND_RECOVERY.md)
- 🚢 **Deployment & Rollback Guide:** [`docs/DEPLOYMENT_AND_ROLLBACK.md`](docs/DEPLOYMENT_AND_ROLLBACK.md)
- 💰 **Cost & Free-Tier Quota Runbook:** [`docs/COST_AND_QUOTA_RUNBOOK.md`](docs/COST_AND_QUOTA_RUNBOOK.md)

---

<div align="center">

Built for coffee & food explorers **worldwide** 🌍 · Released under the [MIT License](LICENSE).

<sub>Map data © <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors (ODbL) · Vector tiles via <a href="https://openfreemap.org/">OpenFreeMap</a></sub>

</div>
