# StarNook — Changelog

## [1.0.0-rc2] — 2026-11-21
### Added & Improved
- Sleek Instagram-inspired bottom navigation bar (`StarNookBottomBar`) and Deep Obsidian Dark Mode (`#000000` / `#121214` / `#1F1F23`).
- Gallery Photo Picker (`PickMultipleVisualMedia`) in `AddCustomPlaceScreen` with Room `MIGRATION_1_2` (`places.photoPaths`).
- Place Comments thread (`PlaceComment` / `place_comments` table) on `PlaceDetailScreen` with add, delete confirmation, and JSON backup support.
- Physical device (`NE2217 - Android 13`) visual QA fixes: Dark Mode root `Surface` contrast (`BF-06`), OxygenOS splash screen fix (`BF-07`), `Place.locationLabel()` deduplication (`BF-08`), `Lists` segmented button labels (`BF-09`), and MapLibre ODbL attribution cleanup (`BF-10`).

## [1.0.0-rc1] — 2026-11-21
### Added
- **M1 Foundation:** Initialized Git repository, `.gitignore`, Gradle `8.14.3` wrapper, Version Catalog (`libs.versions.toml`), `com.starnook.app` (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`), adaptive launcher icon, and Splash Screen.
- **M2 Design System & Shell:** Implemented StarNook warm alabaster & espresso Material 3 light/dark themes, typography, reusable components (`PlaceDiscoveryCard`, `PersonalScoreBadge`, `PlaceArtworkBanner`, `EmptyStateView`, `ConfirmDestructiveDialog`), and 4-tab Navigation (`Discover`, `Map`, `Lists`, `Profile`).
- **M3 Data Layer:** Implemented Room database (`PlaceEntity`, `SavedPlaceEntity`, `VisitEntity`, `CollectionEntity`, `CollectionMembershipEntity`), `PreferencesStore` (DataStore), `ImageStorageManager` (downscaling & JPEG compression), `SeedDataLoader`, and `StarNookRepository`.
- **M4–M7 Core Features:**
  - 3-slide Onboarding & Taste Setup.
  - Visual staggered Discover grid with rule-based recommendations (`RecommendationEngine`), Search & multi-facet Filters, and Add Custom Place.
  - Place Detail with Want to Try, Visit history, Private Notes, Photo Picker media, and Collection picker.
  - Beli-inspired binary-search `RankingEngine` with 0–10 Personal Score calibration, manual reordering, edit, and delete confirmation.
  - Collections CRUD & Share Sheet export.
  - Interactive MapLibre (`android-sdk-opengl` + OpenFreeMap bright/dark styles) with optional location centering, ODbL attribution, and offline fallback list.
  - Profile, real-data `TasteProfileCalculator`, Share Taste Card, JSON Export/Import backup, Privacy Policy, and Delete All Personal Data.
- **Tests & Docs:** Added unit tests (`RankingEngineTest`, `RecommendationEngineTest`, `TasteProfileCalculatorTest`, `BackupSerializationTest`), Compose UI smoke test, and Phase 3/7/9 documentation (`DESIGN_SYSTEM.md`, `SCREEN_INVENTORY.md`, `COMPONENT_LIBRARY.md`, `UX_REVIEW.md`, `TEST_PLAN.md`, `SECURITY_REVIEW.md`, `PRIVACY_DATA_MAP.md`, `GOOGLE_PLAY_CHECKLIST.md`, `STORE_LISTING.md`, `PRIVACY_POLICY_DRAFT.md`, `RELEASE_NOTES.md`, `BUGS_AND_FIXES.md`).
