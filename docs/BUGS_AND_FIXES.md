# StarNook — Bugs & Fixes Log

| ID | Phase / Build | Issue | Resolution | Status |
|---|---|---|---|---|
| BF-01 | M1 Bootstrap | `org.jetbrains.kotlin.plugin.android` plugin ID failed resolution | Replaced with correct Gradle plugin ID `org.jetbrains.kotlin.android` in `gradle/libs.versions.toml` | Fixed |
| BF-02 | M3 Seed Script | Overpass API returned 406 without custom `User-Agent`, and transient 502 on Fes | Added compliant `User-Agent` header and exponential retry/backoff in seed fetcher | Fixed |
| BF-03 | M1/M2 Integration | `StarNookApplication` temporarily existed in both `StarNookApplication.kt` and `MainActivity.kt` | Kept `StarNookApplication` solely in `StarNookApplication.kt` and cleaned up `MainActivity.kt` | Fixed |
| BF-04 | M8 Manifest Audit | MapLibre AAR transitively merged `ACCESS_FINE_LOCATION` and `ACCESS_WIFI_STATE` into the release manifest | Added `tools:node="remove"` for both permissions in `app/src/main/AndroidManifest.xml` | Fixed |
| BF-05 | M5/M8 Code Review | `LogVisitScreen` mutated `comparisonSession` inside composition if a candidate place was missing | Pre-filtered `state.visits` to known places and moved fallback progression to `LaunchedEffect` | Fixed |
| BF-06 | M8 Physical Device QA (`NE2217`) | Dark Mode title text in Onboarding rendered dark on `#14110F` because root lacked `Surface(contentColor = onBackground)` | Wrapped `StarNookAppShell` in `Surface(color = background, contentColor = onBackground)` | Fixed |
| BF-07 | M8 Physical Device QA (`NE2217`) | Blank frame before Room seed completed caused `StarNookUiSmokeTest` race; `setKeepOnScreenCondition` reading Compose state blocked `OnPreDrawListener` on OxygenOS | Kept standard `installSplashScreen()` with themed loading `Surface` in `StarNookAppShell` and `runCatching`/`waitUntil` in `StarNookUiSmokeTest` | Fixed |
| BF-08 | M8 Physical Device QA (`NE2217`) | Places with missing OSM suburb repeated city (`Casablanca, Casablanca`) | Added `Place.locationLabel()` helper and cleaned seed descriptions | Fixed |
| BF-09 | M8 Physical Device QA (`NE2217`) | `ListsScreen` 3-tab `SegmentedButton` truncated labels (`Want to Try ...`, `Collections ...`) | Removed redundant checkmark icon on segments and used `labelMedium` | Fixed |
| BF-10 | M8 Physical Device QA (`NE2217`) | MapLibre built-in logo/`(i)` overlapped custom ODbL attribution pill on `MapScreen` | Disabled duplicate MapLibre default logo/attribution (`isLogoEnabled = false`, `isAttributionEnabled = false`) | Fixed |
