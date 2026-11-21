# StarNook — Screen Inventory (Release 1)

| # | Screen / Sheet | Route / Host | Primary Action | Empty / Error / Permission States |
|---|---|---|---|---|
| 1 | **Splash** | System SplashScreen API | Automatic transition to Onboarding or Discover | N/A |
| 2 | **Onboarding & Taste Setup** | `OnboardingRoute` | Select 2+ categories & optional city -> Start Exploring | Validation hint if 0 categories selected (still allows skip with default) |
| 3 | **Discover** | `DiscoverRoute` (Tab 1) | Tap place card -> Place Detail; tap Search or Filter | Skeleton placeholders; empty-filter reset CTA |
| 4 | **Search & Filters** | `SearchRoute` | Search query + toggle Category/City/Price filters | "No matching places" -> CTA to **Add Custom Place** |
| 5 | **Place Detail** | `PlaceDetailRoute(id)` | Save to Want to Try / Log Visit & Rank | Graceful fallback when hours/website/phone are absent; missing ID error recovery |
| 6 | **Log Visit & Ranking** | `LogVisitRoute(placeId, visitId?)` | Save visit & complete 1–4 head-to-head comparisons | Works with 0 existing ranked places (assigns tier anchor) or skip ranking |
| 7 | **Add Custom Place** | `AddCustomPlaceRoute` | Save user-created place locally | Inline required field validation (Name, Category, City) |
| 8 | **Map** | `MapRoute` (Tab 2) | Tap pin -> preview card -> Place Detail | Location permission denied -> calm city-picker banner; offline -> interactive list fallback + retry |
| 9 | **Lists (Visited / Want to Try / Collections)** | `ListsRoute` (Tab 3) | Switch segment; tap place or collection; create collection | Guided empty state for each segment linking back to Discover or Create |
| 10 | **Collection Detail** | `CollectionDetailRoute(id)` | Open place, add/remove places, share collection | Empty collection -> "Add places from Discover" CTA |
| 11 | **Profile & Taste Profile** | `ProfileRoute` (Tab 4) | Inspect Taste Profile, Share Taste Card, Edit Profile, open Settings | <3 visits -> encouraging progress card ("Rank 3 places to unlock full breakdown") |
| 12 | **Settings & Data Controls** | `SettingsRoute` | Theme mode, Export JSON, Import JSON, Delete All Data | Confirmation dialog before destructive Delete All Data; file-picker error snackbar |
| 13 | **Privacy Policy & Attribution** | `LegalSheet` / sub-route | Read plain-language local privacy policy & OSM/ODbL credits | N/A |
