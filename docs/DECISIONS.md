# StarNook — Architecture & Product Decisions Log

All significant product, UX, technical, and compliance decisions are recorded here with rationale and reversibility.

---

## DEC-001: Target Platform & UI Stack — Native Android (Kotlin + Jetpack Compose + Material 3)
- **Date:** 2026-11-21
- **Status:** Confirmed by Owner ("ابدأ بالافتراضيات", 2026-11-21)
- **Context:** Workspace is empty; target is Google Play Release 1 on Android; local machine has OpenJDK 21 and Android SDK 35/36 (`android-36`, `android-30` system images), with no Flutter SDK installed.
- **Decision:** Build StarNook natively in **Kotlin** with **Jetpack Compose**, **Material 3**, **Navigation Compose**, **Room**, **DataStore**, and **Coil**.
- **Rationale:** Best cold-start performance, smallest APK/AAB footprint, first-class Android 16 (API 36) support, predictable accessibility/text scaling, and direct compatibility with the installed SDK.
- **Reversibility:** Hard once implementation begins; ideal choice for Android-first Play release.

## DEC-002: Release 1 Backend Strategy — Local-First Core vs. Cloud Social
- **Date:** 2026-11-21
- **Status:** Confirmed by Owner ("ابدأ بالافتراضيات" — Local-First Core selected for Release 1, 2026-11-21)
- **Context:** No backend exists and autonomous guidelines prohibit creating external cloud accounts or paid subscriptions without owner approval. Cloud social features (multi-user feed, follow graph, comments, reporting/moderation, account deletion endpoint) require a real backend (e.g., Firebase Auth + Firestore + Storage or Supabase) plus operational moderation.
- **Decision:** Recommend **Local-First Release 1** (all core Beli/Pinterest personal value works 100% offline-first on-device via Room + local media + shareable taste cards/lists + JSON backup/export/wipe), while designing domain IDs and repository interfaces to support an optional cloud sync adapter in Release 2. If the owner prefers cloud social in Release 1 and provisions a Firebase/Supabase project, we can switch to the cloud path.
- **Rationale:** Guarantees a polished, trustworthy, zero-cost, policy-compliant Release 1 without fake social feeds or insecure client-only auth.

## DEC-003: Google Play SDK & Compliance Targets
- **Date:** 2026-11-21
- **Status:** Adopted
- **Context:** Verified Google Play policy for late 2026 requires `targetSdk = 36` (Android 16) for all new apps submitted after August 31, 2026.
- **Decision:** Set `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26` (Android 8.0 — covers ~95%+ active devices while enabling modern adaptive icons, notification channels, and Compose performance).
- **Reversibility:** Easy to adjust `minSdk` prior to first release.

## DEC-004: Place Data & Map Strategy — Zero-Cost Compliant Open Data
- **Date:** 2026-11-21
- **Status:** Adopted (Pending Owner Preference on Paid APIs)
- **Context:** Paid map/place APIs (Google Maps/Places) require billing and owner approval. Public OSM endpoints (`tile.openstreetmap.org`, `nominatim.openstreetmap.org`) forbid heavy mobile app client traffic and keystroke autocomplete.
- **Decision:**
  1. Bundle a clean, attributed, OpenStreetMap-derived culinary seed dataset for **Morocco** (Casablanca, Rabat, Marrakech, Tangier, Fes, Agadir — restaurants, cafés, bakeries, dessert spots) with a country-agnostic schema (`countryCode`, `city`, `lat`, `lng`, `osmId`).
  2. Allow users to also **create/log any custom place** locally if a spot isn't in the seed catalog yet.
  3. For the Map view in Release 1, use **MapLibre Android SDK** (BSD-3-Clause) paired with a compliant free/open vector tile style (or OpenFreeMap with caching + proper `© OpenStreetMap contributors` attribution) and a graceful list/card fallback when offline.
- **Rationale:** Zero API billing, legally compliant attribution, fast offline-capable discovery, and zero dependency on rate-limited public Nominatim autocomplete.

## DEC-005: Comparative Ranking Algorithm (Beli-Inspired)
- **Date:** 2026-11-21
- **Status:** Adopted
- **Context:** Star ratings (1–5) suffer from inflation; Beli's head-to-head binary comparison creates meaningful personal rankings mapped to a 0–10 score.
- **Decision:** Implement a transparent **3-step Visit Ranking flow**:
  1. Sentiment bucket: **Loved it** / **It was good** / **Wasn't for me** (optional skip if user just wants to log a visit without ranking).
  2. Binary-search head-to-head comparisons (typically 2–4 quick taps against existing ranked places in the same sentiment tier, or across all ranked places if < 5 places exist).
  3. Deterministic rank-to-score mapping (e.g., `Loved it` spans `7.5–9.9`, `Good` spans `5.0–7.4`, `Not for me` spans `1.0–4.9`) clearly labeled **"Personal Score"** (never disguised as an objective rating), with full manual re-ranking/drag-or-move correction support.
