# StarNook — Global English Ads, Reels/TikTok & Cloud Scheduling Playbook

All public copy, creatives, captions, hashtags, and video scripts are **100% English-first** to position **StarNook** as a global café & restaurant discovery brand across Europe, North America, MENA, Latin America, and Asia.

---

## 0. Current Stage: Pre-Google Play Console Readiness vs. Public Launch

- **Right Now (Before Purchasing Google Play Console):**
  - Keep `const PLAY_STORE_LIVE = false;` in [docs/app.js](../docs/app.js) so every visitor clicking your website downloads the working signed Android release cleanly (zero 404 errors).
  - Focus on **organic content** (Reels, TikTok, Instagram Carousels, X) to build an audience and collect your **15–20 Closed Testing volunteers** for free.
  - **Hold paid ad spend** until your Play Console account is active and StarNook is approved on Google Play Production!
- **Launch Day (After Google Play Production Approval):**
  - Flip `const PLAY_STORE_LIVE = true;` in [docs/app.js](../docs/app.js) (1-line change!) and push to GitHub — every button on your website and all `UTM` ad links instantly route to Google Play with install referrer attribution.

---

## 1. 15-Minute Weekly Cloud Scheduling Workflow (Covers Your 4 Away Days Automatically)

Upload once per week using [SOCIAL_SCHEDULE_4WEEKS.csv](SOCIAL_SCHEDULE_4WEEKS.csv) and the English visuals in `marketing/ads/`, `marketing/instagram/`, and `marketing/play-store/`:

1. **Instagram & Facebook (Free — Meta Business Suite):**
   - Open [business.facebook.com](https://business.facebook.com) → **Planner** → **Create Post / Story**.
   - Schedule 4 posts from `SOCIAL_SCHEDULE_4WEEKS.csv` for your 4 away days (best global engagement windows: **17:00–20:00 UTC**).
   - Meta's cloud servers publish automatically even while your PC is completely turned off.
2. **TikTok (Free — TikTok Studio Web):**
   - Open [tiktok.com/tiktokstudio](https://www.tiktok.com/tiktokstudio), upload your short videos or vertical visuals, and schedule up to 10 days ahead.
3. **X / Multi-Platform (Optional — Buffer or Metricool Free Tier):**
   - Connect X, Instagram, and Facebook in one queue to auto-publish while away.

---

## 2. Five High-Converting Short Video Scripts (Reels / TikTok / YouTube Shorts — 15–22s)

> **Rule of thumb:** The first **3 seconds** decide retention. Record crisp 60fps screen captures of StarNook with bold on-screen text and fast cuts.

### Script 1: "5-Star Ratings Are Broken" (Best Paid Ad Hook)
- **0–3s:** Show a generic map search where every café is `4.8★`.
  - *On-screen text:* **"Why does every mid café have 4.8 stars now?"**
- **3–10s:** Open **StarNook** → tap *Mark Visited & Rank* → show the 2-tap head-to-head comparison.
  - *On-screen text:* **"Stop guessing stars. Just pick which spot you liked better."**
- **10–16s:** Reveal the calibrated **`9.2 / 10`** Personal Score & ranked list.
  - *On-screen text:* **"StarNook calculates your honest 0–10 score automatically."**
- **16–20s:** End card (`marketing/ads/ad_story_reel_en_1080x1920.png`).
  - *On-screen text:* **"Free on Android · Zero Ads · Link in Bio"**

### Script 2: "Where Should We Go Tonight?" (5.05M+ Global Map & Heatmap)
- **0–3s:** Open StarNook Map and toggle **Heatmap** on.
  - *On-screen text:* **"Stop spending 40 minutes deciding where to eat."**
- **3–11s:** Pan across vibrant category pins and tap a spot with real photography and taste-match badge.
  - *On-screen text:* **"5.05M+ cafés & restaurants worldwide — live heatmap, zero sponsored clutter."**
- **11–18s:** Tap *Want to Try* and *Directions*.
  - *On-screen text:* **"Find your next favorite table · Link in Bio"**

### Script 3: "Share Your Top 5 Spots in One Tap" (Viral Story Loop)
- **0–4s:** Open Profile → tap **Share Taste Card**.
  - *On-screen text:* **"Rate your city's Top 5 cafés like Spotify Wrapped."**
- **4–12s:** Show the generated **1080×1920 Taste Card PNG** dropping right into Instagram Stories.
  - *On-screen text:* **"One tap turns your rankings into a Story-ready card."**
- **12–17s:** *On-screen text:* **"Try it free on StarNook & tag us in your Story!"**

### Script 4: "Works Offline Even on a Flight" (Speed & Privacy Angle)
- **0–4s:** Toggle Airplane Mode ON → open StarNook instantaneously.
  - *On-screen text:* **"A food discovery app that works 100% offline?"**
- **4–12s:** Browse saved lists and type a private visit note.
  - *On-screen text:* **"Your private notes stay strictly on your phone — syncs automatically when you're back online."**
- **12–17s:** *On-screen text:* **"8 global languages · Free on Android"**

### Script 5: "Built for Independent Cafés & Food Creators"
- **0–4s:** Open Settings → **Professional Account** (Venue & Creator modes).
  - *On-screen text:* **"Run a specialty café or curate city food guides?"**
- **4–13s:** Show menu showcase, photos, and creator profile cards.
  - *On-screen text:* **"Switch to a free Professional Account and reach people who care about real craft."**
- **13–18s:** *On-screen text:* **"Join StarNook free today · Link in Bio"**

---

## 3. Ready-to-Launch Global Paid Ads Setup (Run After Google Play Approval)

### Creative Mapping
| Channel / Placement | Ready Creative File | Size |
| :--- | :--- | :---: |
| **Instagram & Facebook Feed Ads** | [ad_feed_en_1080x1350.png](ads/ad_feed_en_1080x1350.png) | `1080×1350` (`4:5`) |
| **Reels / Stories / TikTok Ads** | [ad_story_reel_en_1080x1920.png](ads/ad_story_reel_en_1080x1920.png) | `1080×1920` (`9:16`) |
| **Google App Campaigns / Facebook Link / X Ads** | [ad_landscape_en_1200x628.png](ads/ad_landscape_en_1200x628.png) | `1200×628` (`1.91:1`) |
| **Google Play Store Listing** | `marketing/play-store/` (`512×512` icon, `1024×500` feature graphic, 4× `1080×1920` screenshots) | Play Spec |

### Starter Budget & Targeting Rules
1. **Test Budget (First 5–7 Days):** \$5–\$10/day across 2–3 creatives to identify the lowest Cost Per Install (CPI).
2. **Device Filter:** **Android 8.0+ ONLY** (never pay for iOS clicks until an iOS build exists).
3. **Global English Audience:** Ages `18–38`, interests: *Specialty coffee, cafés, dining out, travel guides, food photography, city exploration*.
4. **UTM-Tagged Landing Links** (auto-pass campaign attribution to Google Play once `PLAY_STORE_LIVE = true`):
   - **Instagram Ads:** `https://safeman-nassiry.github.io/starnook/?utm_source=instagram&utm_medium=paid&utm_campaign=global_launch`
   - **TikTok Ads:** `https://safeman-nassiry.github.io/starnook/?utm_source=tiktok&utm_medium=paid&utm_campaign=global_launch`
   - **Facebook / X Ads:** `https://safeman-nassiry.github.io/starnook/?utm_source=facebook&utm_medium=paid&utm_campaign=global_launch`
   - **Google App Campaigns:** Direct link to `com.starnook.app` in Google Play Console.
