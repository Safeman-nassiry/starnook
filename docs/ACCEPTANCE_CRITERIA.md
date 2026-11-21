# StarNook — Release 1 Acceptance Criteria

Release 1 is accepted for Google Play Closed Testing / Release Candidate review only when **all** criteria below are verified:

## 1. Product & User Journeys
- [ ] First launch completes onboarding and lands on Discover without crashes or dead ends.
- [ ] User can search, filter by category/city/price, and open any Place Detail page.
- [ ] User can save/unsave a place to **Want to Try** and see it reflected immediately in `Lists` and `Map`.
- [ ] User can log a **Visit** with dishes, tags, compressed photo(s), and private notes.
- [ ] User can rank a visited place via head-to-head comparisons (or skip ranking), edit/re-rank it, or delete the visit with confirmation.
- [ ] User can create, rename, populate, share, and delete **Collections**.
- [ ] User can add a **Custom Place** when a spot is missing from the catalog.
- [ ] **Map** displays saved/visited pins cleanly, works when location permission is denied, and shows OSM attribution.
- [ ] **Taste Profile** reflects real user data accurately and handles 0-visit empty state gracefully.
- [ ] **Delete All Data** removes all personal records, preferences, and local photos cleanly.

## 2. Engineering, Quality & Performance
- [ ] `./gradlew test` (unit tests including `RankingEngine`, `RecommendationEngine`, repositories) passes 100%.
- [ ] `./gradlew lint` has 0 errors / critical warnings.
- [ ] `./gradlew bundleRelease` succeeds with R8 minification/shrinking enabled and produces a valid `.aab`.
- [ ] Zero fake/placeholder buttons, zero hardcoded secrets, zero PII in release logs.
- [ ] Verified on both Android 16 (API 36) and Android 11 (API 30) emulator profiles, including dark mode and increased font scaling.

## 3. Google Play & Privacy Compliance
- [ ] `targetSdk = 36`, `compileSdk = 36`, `minSdk = 26`.
- [ ] No unused dangerous permissions in merged `AndroidManifest.xml`.
- [ ] Privacy Policy, Data Safety answers, Store Listing, and Release Notes match actual app behavior.
- [ ] Release signing instructions/keystore stay outside Git; owner approval gate respected before any Play Console submission.
