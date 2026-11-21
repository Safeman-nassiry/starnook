# StarNook — Component Library Specification

Reusable Compose components under `com.starnook.app.ui.components`:

1. **`StarNookScaffold` & `StarNookBottomBar`:** Edge-to-edge scaffold with 4-item Material 3 navigation bar (`Discover`, `Map`, `Lists`, `Profile`) and consistent top bar spacing.
2. **`PlaceDiscoveryCard`:** Pinterest-inspired visual card with aspect-ratio-safe image (or warm category-themed gradient/monogram fallback if a place has no photo), category pill, city/neighborhood subtitle, price tier, bookmark toggle button (`48.dp` min touch target), and optional Personal Score badge.
3. **`PersonalScoreBadge`:** Compact circular/pill badge displaying `0.0–10.0` tabular score colored by semantic tier (Sage / Saffron / Muted) with `contentDescription` for TalkBack.
4. **`CategoryFilterRow`:** Horizontal scrollable filter pills with clear selected state and icon.
5. **`SourceAttributionBadge`:** Honest, subtle tag showing `Curated · OSM`, `OpenStreetMap`, or `Added by you` — never misleading users about data origin.
6. **`ComparisonPairCard`:** Split head-to-head comparison card for the Beli-inspired ranking step (`Which did you enjoy more?`) with subtle tap elevation and skip/equal escape hatch.
7. **`EmptyStateView` / `ErrorStateView`:** Consistent, warm illustration/icon + clear title + concise explanation + single obvious primary button.
8. **`PlaceArtworkBanner`:** Procedural/palette-harmonized artwork banner + category glyph for places without external photos so no broken image icons ever appear offline.
9. **`ConfirmDestructiveDialog`:** Standard confirmation dialog for deleting visits, collections, or wiping all local data.
