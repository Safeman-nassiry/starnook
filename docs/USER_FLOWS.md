# StarNook — Core User Flows (Release 1)

## Flow 1: First Launch & Onboarding
1. Splash screen transitions smoothly into Onboarding (first launch only).
2. 3 concise value cards: *Discover Places Worth Trying* -> *Rank Visits Your Way* -> *Organize & Share Your Taste*.
3. **Taste Setup Screen:** Pick 2+ favorite categories (Cafés, Restaurants, Bakeries, Desserts, Brunch, Street Food) + optional City (e.g., Casablanca, Rabat, Marrakech, Tangier, Fes, Agadir, or Any) + Display Name (optional/editable).
4. Tap **Start Exploring** -> lands on `DiscoverScreen` pre-filtered/personalized by selected interests.

## Flow 2: Discover -> Place Detail -> Save to Want to Try
1. User scrolls visual `DiscoverScreen` (editorial spotlight + staggered Pinterest-style place cards) or taps Search.
2. User taps a place card -> opens `PlaceDetailScreen`.
3. User taps **Want to Try** -> button updates immediately to saved state with subtle haptic/visual confirmation; place appears in `Lists -> Want to Try` and on `Map`.

## Flow 3: Log Visit & Beli-Style Comparative Ranking
1. From `PlaceDetailScreen` (or `Lists -> Want to Try`), user taps **Mark Visited / Rank**.
2. `LogVisitSheet` opens:
   - Choose Visit Date, optional Favorite Dish(es), Tags (e.g., *Cozy*, *Great Espresso*, *Date Night*), Photo(s) via Android Photo Picker, and Private Note.
   - Choose Sentiment Tier: **Loved it** / **It was good** / **Wasn't for me** (or **Log without ranking**).
3. If user picks a tier and has existing ranked places:
   - `CompareRankStep` presents a clean head-to-head card: *"Which did you prefer?"* — `[New Place]` vs `[Existing Place]`.
   - Binary search converges in 1–4 taps (or 0 taps if it's the user's first ranked place in that tier).
4. Confirm -> computes deterministic **Personal Score** (0.0–10.0), removes place from *Want to Try* (if present) and adds to *Visited (Ranked)*, updates Taste Profile.

## Flow 4: Correct / Edit / Delete a Ranking
1. User opens a ranked place from `Lists -> Visited` or `PlaceDetailScreen`.
2. User can **Edit Visit** (dishes, notes, photos), **Re-rank** (re-run comparison or adjust position), or **Remove Visit** (confirmation dialog prevents accidental loss).

## Flow 5: Create & Manage Collections
1. On `Lists -> Collections` (or from `PlaceDetailScreen -> Add to Collection`), user taps **New Collection**.
2. Enters Title, optional Description, and accent/cover.
3. Adds places from `PlaceDetailScreen` or inside the collection detail view.
4. User can rename, remove places, share collection summary via Android Share Sheet, or delete collection (with confirmation).

## Flow 6: Search, Filter & Add Custom Place
1. User taps Search bar on `DiscoverScreen` or `Search` view.
2. Types query (matches name, city, neighborhood, cuisine, tags) and toggles filters (Category, City, Price Tier).
3. If a spot isn't found, empty/footer CTA offers **Add a New Place** -> opens `AddCustomPlaceSheet` -> saves locally as `User Added` and immediately opens its `PlaceDetailScreen`.

## Flow 7: Map Exploration (Permission-Safe)
1. User opens `Map` tab.
2. If location permission not granted, map centers on user's selected home city (default: Casablanca) with an optional, non-blocking chip **"Center on me"**.
3. User toggles chips: *All*, *Want to Try*, *Visited*, *Discover*.
4. Tapping a pin opens a bottom preview card -> tap to open `PlaceDetailScreen`.

## Flow 8: Profile, Taste Profile, Export & Data Deletion
1. User opens `Profile` tab -> sees Visited / Want to Try / Collections counts, **Taste Profile** breakdown (top categories, cities, score distribution, top dishes), and **Share Taste Card**.
2. Taps Settings icon -> switches Light/Dark/System theme, exports local JSON backup, views Attribution/Privacy Policy, or taps **Delete All Data** (requires explicit confirmation, wiping Room DB, DataStore, and cached local images cleanly).
