# StarNook — QA & Test Plan (Phase 7)

## 1. Automated Unit Tests (`./gradlew testDebugUnitTest`)
- **`RankingEngineTest`:** Verifies anchor score on first item, binary search top/bottom insertion, tier recalibration, and excluding self-visit during re-rank.
- **`RecommendationEngineTest`:** Verifies transparent rule-based ordering by preferred categories, home city, and loved-visit overlap.
- **`TasteProfileCalculatorTest`:** Verifies empty-state null average, category/city aggregation, and top dishes count.
- **`BackupSerializationTest`:** Verifies full JSON backup round-trip for preferences, custom places, visits, and collections.

## 2. Manual & Emulator Verification Matrix
Tested across **API 36 (Android 16)** and **API 30 (Android 11)** emulator profiles:
- [ ] **Fresh Install & Onboarding:** Slide pager -> category & city selection -> Discover landing.
- [ ] **Discover & Search:** Category/city/price filters, keyword search, empty filter reset, Add Custom Place creation.
- [ ] **Want to Try & Place Detail:** Toggle bookmark across Discover/Search/Detail/Lists; verify state sync; share place via Android Share Sheet.
- [ ] **Visit Logging & Comparative Ranking:** Log visit with dishes, tags, compressed Photo Picker image, private note; complete binary comparison; verify score badge and leaderboard position; move up/down; edit & delete visit with confirmation.
- [ ] **Collections:** Create, rename, add/remove places, share collection, delete collection.
- [ ] **Map:** Pin rendering for All / Want to Try / Visited; city jump chips; tap pin -> preview card -> Place Detail; deny location permission -> graceful hint; airplane mode -> offline fallback list + retry.
- [ ] **Profile & Data Controls:** Edit profile + avatar; inspect Taste Profile; switch Light/Dark/System theme; export JSON backup; Delete All Personal Data -> verify wipe.
- [ ] **Accessibility & Scaling:** Test TalkBack labels, `48.dp` touch targets, and 200% system font size.
