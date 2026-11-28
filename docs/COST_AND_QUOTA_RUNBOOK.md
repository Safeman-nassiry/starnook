# StarNook — Cost Control, Free-Tier Limits & Spend Alerts Runbook

**Budget Constraint:** `< 1,000 MAD/month` (~`< $100/month`), targeting **0 MAD/month** at launch.

## 1. Service Cost Breakdown (Launch -> 1,000 Users -> 10,000 Users)
| Service | Free Tier Limits | Monthly Cost Now | Trigger for Upgrade | Paid Tier Estimate |
|---|---|---|---|---|
| **Supabase** (Postgres + Auth + Storage + Edge Functions) | 500 MB DB, 1 GB file storage, 5 GB egress, 50,000 MAU | **\$0 (0 MAD)** | >500 MB DB or >1 GB photos or >5 GB egress | Pro \$25/mo (~250 MAD) |
| **GitHub Pages** (`docs/` landing & legal pages) | 100 GB/mo soft bandwidth | **\$0 (0 MAD)** | Custom high-traffic CDN | \$0 (Cloudflare Free) |
| **OpenStreetMap Photon + Overpass** | Free public fair-use API (throttled client-side to 12 req/min & 120/day) | **\$0 (0 MAD)** | Heavy map/POI traffic | Self-host Photon VPS ~\$10/mo (~100 MAD) |
| **OpenFreeMap + MapLibre** | Free vector tiles, zero API key | **\$0 (0 MAD)** | Enterprise SLA | MapTiler/self-host tiles |
| **Sentry** (optional error tracking) | 5,000 errors/month (Developer Free) | **\$0 (0 MAD)** | >5,000 errors/mo | Team \$26/mo (~260 MAD) |
| **Google Play Developer** (one-time) | \$25 one-time registration fee | One-time ~250 MAD | N/A | N/A |

## 2. Built-In Technical Cost Controls
- **Client Image Compression (`ImageStorageManager`):** All uploaded photos resized to max `1280px` (`512px` avatars) and compressed as WebP (~60–150 KB/photo instead of 4–8 MB camera originals -> **~95% bandwidth & storage savings**).
- **Bounded Coil Disk Cache (`StarNookApplication`):** Capped at `50 MB`, HTTP cache capped at `15 MB`.
- **Rate Limiter + Daily Quota Guard (`SlidingWindowRateLimiter`, `CostAndQuotaGuard`):** Prevents runaway loops from exhausting Overpass/Photon or Supabase limits (`120 OSM calls/day`, `600 Supabase calls/day`, `15 MB/day` upload guard per device).
- **Supabase Spend Cap:** When creating your Supabase project, ensure **Spend Cap is ON** (default on Free plan) so unexpected spikes pause rather than silently billing a card. Do **not** attach a credit card until user growth justifies Pro (\$25/mo).
