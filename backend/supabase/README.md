# StarNook Supabase Backend Foundation

StarNook uses **Supabase + PostgreSQL** as its cloud backend because StarNook's core domain is relational (`profiles`, `places`, `visits`, `saved_places`, `collections`, `collection_memberships`, `place_comments`, `comment_likes`, `post_interactions`, `followers`, `notifications`, `violation_reports`).

## Included Files
- `migrations/202611270001_initial_schema.sql`: Tables, foreign keys, `CHECK` constraints, `UNIQUE` constraints, trigram & spatial indexes.
- `migrations/202611270002_rls_and_atomic_rpcs.sql`: Row-Level Security (RLS) policies, rating aggregation trigger, server-side rate limiting (`check_rate_limit`), idempotent/atomic RPCs (`submit_comment`, `toggle_comment_like`, `upsert_post_interaction`, `submit_violation_report`, `search_places_paged`, `delete_my_account_data`).
- `migrations/202611270003_storage_buckets.sql`: `starnook-photos` bucket (3 MB limit, WebP/JPEG/PNG only, user-folder-scoped RLS).
- `functions/moderation-webhook/index.ts`: HMAC-SHA256 verified, replay-protected, idempotent Edge Function webhook.
- `scripts/backup_and_restore.ps1`: Free-tier `pg_dump` / `psql` backup & restoration verification script.
- `scripts/build_morocco_supabase_seed.mjs`: Open-data catalog collector & enricher (OpenStreetMap Overpass + Wikidata/Wikimedia Commons + Venue OpenGraph/Schema.org) that generates idempotent SQL seed chunks in `seeds/`.
- `seeds/morocco_places_part1.sql` .. `part5.sql` (and `morocco_all_places.sql`): 2,174 verified Moroccan restaurants, cafés, bakeries, rooftops, dessert & brunch venues ready for Supabase SQL Editor or `psql`.

## Connection Checklist (Owner Setup)
1. Create a free project at `https://supabase.com` (Free Tier: 500 MB DB, 1 GB Storage, 50K MAU, \$0/mo).
2. Run the SQL files in `migrations/` in order (`0001` -> `0002` -> `0003`) via Supabase SQL Editor or `supabase db push`.
3. Add your project URL and **anon** key (NEVER the `service_role` key!) to untracked `local.properties`:
   ```properties
   SUPABASE_URL=https://YOUR_PROJECT_REF.supabase.co
   SUPABASE_ANON_KEY=YOUR_SUPABASE_ANON_KEY
   ```
4. (Optional) Deploy the moderation webhook and set `STARNOOK_WEBHOOK_SECRET` in Supabase Edge Function Secrets.
5. (Optional) Add free Sentry error tracking DSN to `local.properties`:
   ```properties
   SENTRY_DSN=https://PUBLIC_KEY@o0.ingest.sentry.io/PROJECT_ID
   ```
6. Rebuild the Android app (`./gradlew assembleDebug` / `bundleRelease`). StarNook automatically switches from Local-First mode to live Supabase Auth + Outbox Sync.
