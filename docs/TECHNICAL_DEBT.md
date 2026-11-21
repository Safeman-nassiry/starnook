# StarNook — Technical Debt & Pre-Build Hygiene

**As of:** 2026-11-21

Because StarNook is starting from an empty directory, there is **no inherited code debt**. Instead, this register tracks **structural pitfalls to prevent from Day 1**:

| ID | Category | Risk / Preventable Debt | Prevention Rule |
|---|---|---|---|
| TD-01 | Project Setup | Missing Git history / unignored build artifacts | Run `git init` in Milestone 1 with strict Android `.gitignore` (exclude `*.jks`, `*.keystore`, `keystore.properties`, `local.properties`, `.env*`, `build/`). |
| TD-02 | Architecture | Mixing UI, Room entities, and network DTOs | Enforce clean boundaries: `ui/` (Compose + ViewModels) -> `domain/` (models, ranking engine, use cases) -> `data/` (Room DAOs, repositories, remote/seed sources). |
| TD-03 | Place Data | Hardcoding Moroccan cities or fake business names | Use normalized `Place` schema (`countryCode`, `city`, `neighborhood`, `source`, `sourceId`, `isVerified`) and only real/OSM-verified or explicitly user-created places. |
| TD-04 | Media | Storing full-resolution camera bitmaps or loading huge images in feeds | Downscale/compress user photos on import (max 1600px, JPEG/WebP), generate thumbnails, and load via Coil with memory/disk caching. |
| TD-05 | Ranking Engine | Fragile score calculation that drifts or breaks on edits/deletions | Make the comparative ranking engine deterministic, pure-Kotlin in `domain/`, and backed by thorough unit tests (binary-search insertion, tie/edit/delete recalibration). |
| TD-06 | Navigation & State | Dead buttons, placeholder tabs, or unpreserved state on rotation | Every visible control must perform a real action; use `StateFlow` + `SavedStateHandle` / Room single source of truth. |
| TD-07 | Security & Privacy | Logging PII or embedding API keys in `BuildConfig` | Zero PII in logs in release builds; no privileged keys in client; strict R8/ProGuard shrinking on release. |
