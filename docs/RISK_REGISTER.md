# StarNook — Risk Register

**Last Updated:** 2026-11-21

| ID | Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|---|
| R-01 | **Scope Creep (Full Social Network in R1)** — Trying to ship cloud social feeds, comments, follow graphs, notifications, and moderation without a backend risks an unfinished or insecure R1. | High | High | Gate cloud social features behind owner backend approval; design R1 around a rock-solid, zero-cost Local-First MVP (unless owner approves/provisions Firebase or Supabase now). |
| R-02 | **OSM Public Endpoint Rate Limiting / Blocking** — Direct client calls to public `tile.openstreetmap.org`, `nominatim.openstreetmap.org` (1 req/sec global limit), or `overpass-api.de` violate usage policies at scale. | High | High | Bundle a verified/attributed Morocco OSM culinary seed dataset in-app for instant offline search; use compliant tile provider or cached vector/fallback map view with clear ODbL attribution; never run keystroke autocomplete against public Nominatim. |
| R-03 | **Google Play Target API Rejection** — Submissions after Aug 31, 2026 require `targetSdk = 36`. | Medium | High | Configure `compileSdk = 36` and `targetSdk = 36` from Milestone 1 (`android-36` is already installed locally). |
| R-04 | **Google Play Closed Testing Delay (12 Testers / 14 Days)** — New personal Play Console accounts require 12 opted-in testers for 14 consecutive days before Production unlock. | High | Medium | Surface this early in the release roadmap; prepare an internal/closed test AAB build and tester checklist ahead of launch. |
| R-05 | **Fabricated or Stale Place Data** — Showing invented ratings, fake reviews, or wrong opening hours erodes user trust. | Medium | High | Never fabricate business data or reviews. Clearly separate curated/OSM metadata (with attribution) from personal user notes/rankings, and allow users to add or suggest edits to places. |
| R-06 | **Missing Physical Device / Emulator AVD Setup** — Currently 0 connected devices and no AVD created yet; `cmdline-tools` not in SDK folder. | Medium | Medium | Verify `emulator.exe` with existing `android-36` / `android-30` system images (or install `cmdline-tools` / `android` CLI) in Milestone 1 so every milestone is verified on a real emulator. |
| R-07 | **Release Signing Loss or Secret Exposure** — Committing keystore or losing upload key prevents Play Store updates. | Low | Critical | Keep keystore outside Git (`~/.starnook-keys/` or local untracked path), document owner generation steps, and verify `.gitignore` before first commit. |
