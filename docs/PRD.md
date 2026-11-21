# StarNook — Product Requirements Document (PRD) — Release 1

**Version:** 1.0  
**Date:** 2026-11-21  
**Target Platform:** Android (`minSdk = 26`, `targetSdk = 36`)

---

## 1. Target Audience & Jobs-to-be-Done
- **Primary Users:** Food lovers, café regulars, travelers, and friend-group planners (starting in Morocco, extensible globally) who save places from word-of-mouth/social media and forget which spots were actually worth returning to.
- **Jobs-to-be-Done:**
  1. *"When I hear about a café or restaurant, I want to save it in 2 taps so I remember to try it when I'm nearby."*
  2. *"After I visit a place, I want to rank it against places I know and note what I ordered so I don't rely on vague 5-star ratings."*
  3. *"When friends ask 'where should we eat?', I want to pull up my ranked list, collections, or a shareable card instantly."*

---

## 2. Functional Requirements (Release 1 Core)

### FR-1: Onboarding & Taste Setup
- Welcome carousel (3 concise slides) introducing Discover -> Track & Rank -> Collect & Share.
- Interest selection (categories: Cafés, Restaurants, Bakeries, Dessert & Gelato, Street Food, Rooftops/Brunch; optional home city selector).
- No forced login wall in Local-First mode; immediate transition to Discover feed.

### FR-2: Discovery Feed & Search
- Visual-first editorial/staggered discovery feed personalized transparently using selected interests + logged activity ("Recommended because you like Cafés").
- Horizontal category & city chips + filter sheet (Category, City/Neighborhood, Price Tier `$`–`$$$`, Saved/Visited status).
- Fast local/cached search across place names, neighborhoods, cuisines, and tags (no rate-limited public Nominatim keystroke queries).
- Ability to add a custom place (Name, Category, City/Neighborhood, optional coordinates/address, price tier) marked clearly as `User Added`.

### FR-3: Place Detail
- Hero visual, place name, category, city/neighborhood, price tier, data source badge (`OpenStreetMap` / `Curated` / `User Added`), and open-hours/website/address when available (gracefully omitted if unavailable—never fabricated).
- Clear dual primary actions: **Save to Want to Try** and **Log Visit / Rank**.
- **Add to Collection** quick sheet.
- User's own visit history, personal score badge, favorite dishes, tags, photos, and private notes (explicitly badged `Private`).
- Related places based on matching category/city/tags.

### FR-4: Personal Place Tracker & Beli-Style Ranking
- **Want to Try** list and **Visited (Ranked)** leaderboard.
- **Log Visit Flow:**
  - Select Visit Date (defaults to today), optional companions/tags, favorite dishes, photos (compressed & cached locally), and private notes.
  - Optional **Comparative Ranking**:
    1. Pick sentiment tier: *Loved it* / *It was good* / *Wasn't for me* (or *Save without ranking*).
    2. Compare head-to-head against 2–4 previously ranked places via binary search.
    3. Compute & display **Personal Score** (0.0–10.0), clearly framed as *"Your personal ranking"* rather than an objective public rating.
  - Edit visit, re-rank, move position, or delete visit with confirmation.

### FR-5: Collections
- Create, rename, edit description, pick cover image/color, and delete collections.
- Add/remove any place to/from one or more collections.
- Filter/sort places inside a collection; share a clean text/image summary via Android Share Sheet.

### FR-6: Map View
- Interactive map plotting **Want to Try** and **Visited** pins (distinct colors/icons) + filter chips (*All*, *Want to Try*, *Visited*).
- Location permission is **strictly optional**; denial shows a calm inline banner with manual city jump chips instead of blocking the screen.
- Attribution (`© OpenStreetMap contributors`) clearly visible on map UI.

### FR-7: Profile, Taste Profile & Data Controls
- Local profile (display name, handle, bio, avatar photo, home city) editable offline.
- **Taste Profile:** Derived purely from real logged data—counts (Visited, Want to Try, Collections), top categories, top cities, favorite dishes summary, and score distribution. Empty state guides user to log their first 3 places.
- **Settings & Privacy:** Light/Dark/System theme toggle, Export Data (JSON backup), Clear Cache, **Delete All Personal Data / Reset Account** with two-step confirmation, Licenses & Attribution, and Privacy Policy screen.

---

## 3. Non-Functional Requirements
- **Performance:** Cold start < 2s on mid-range device; smooth 60fps scrolling; thumbnails in feeds; background DB/IO off main thread.
- **Accessibility:** Minimum 48dp touch targets, WCAG AA contrast, full TalkBack content descriptions, dynamic font scaling support (`sp`).
- **Privacy & Security:** Zero personal data transmitted off-device in Local-First mode; no PII in release logs; scoped photo picker (no broad `READ_EXTERNAL_STORAGE` / `READ_MEDIA_IMAGES` permission needed via Android Photo Picker!).
