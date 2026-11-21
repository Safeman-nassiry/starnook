# StarNook — Information Architecture

## Navigation Structure (4 Primary Destinations)

Clean, predictable bottom navigation bar (Material 3 `NavigationBar`) with clear active/inactive states and no hidden dead tabs:

1. **Discover** (`DiscoverRoute`)
   - Editorial header + search trigger + filter chips (Category, City, Price)
   - "Picked for your taste" row (rule-based with transparent reason tags)
   - Staggered 2-column visual discovery grid
   - FAB / CTA to **Add Custom Place**
2. **Map** (`MapRoute`)
   - Interactive MapLibre map with filter pills (*All*, *Want to Try*, *Visited*, *Explore*)
   - Optional location centering (never forced)
   - Selected place preview card at bottom -> `PlaceDetail`
3. **Lists** (`ListsRoute`)
   - Top segmented switcher:
     - **Visited (Ranked)** — ordered leaderboard with Personal Score badges & sort/filter
     - **Want to Try** — saved bucket list with quick "Mark Visited" action
     - **Collections** — personal visual boards + "Create Collection"
4. **Profile** (`ProfileRoute`)
   - User header (Name, Handle, Bio, City, Edit Profile)
   - Stats strip (Visited, Want to Try, Collections)
   - **Taste Profile** module (Top Categories, Top Cities, Favorite Dishes, Score Breakdown)
   - **Share Taste Card** action
   - Settings gear -> `SettingsRoute`

## Secondary / Modal Routes
- `OnboardingRoute` (first-launch welcome + interest setup)
- `SearchRoute` (full search & multi-filter sheet)
- `PlaceDetailRoute(placeId)`
- `LogVisitRoute(placeId, visitId?)` (Visit details + Comparative Ranking modal/screen)
- `CollectionDetailRoute(collectionId)`
- `AddCustomPlaceRoute`
- `SettingsRoute` (Theme, Export/Import JSON, Privacy Policy, Licenses/OSM Attribution, Delete All Data)
