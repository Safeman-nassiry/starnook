# StarNook — Bugs & Fixes Log

| ID | Phase / Build | Issue | Resolution | Status |
|---|---|---|---|---|
| BF-01 | M1 Bootstrap | `org.jetbrains.kotlin.plugin.android` plugin ID failed resolution | Replaced with correct Gradle plugin ID `org.jetbrains.kotlin.android` in `gradle/libs.versions.toml` | Fixed |
| BF-02 | M3 Seed Script | Overpass API returned 406 without custom `User-Agent`, and transient 502 on Fes | Added compliant `User-Agent` header and exponential retry/backoff in seed fetcher | Fixed |
| BF-03 | M1/M2 Integration | `StarNookApplication` temporarily existed in both `StarNookApplication.kt` and `MainActivity.kt` | Kept `StarNookApplication` solely in `StarNookApplication.kt` and cleaned up `MainActivity.kt` | Fixed |
| BF-04 | M8 Manifest Audit | MapLibre AAR transitively merged `ACCESS_FINE_LOCATION` and `ACCESS_WIFI_STATE` into the release manifest | Added `tools:node="remove"` for both permissions in `app/src/main/AndroidManifest.xml` | Fixed |
| BF-05 | M5/M8 Code Review | `LogVisitScreen` mutated `comparisonSession` inside composition if a candidate place was missing | Pre-filtered `state.visits` to known places and moved fallback progression to `LaunchedEffect` | Fixed |
