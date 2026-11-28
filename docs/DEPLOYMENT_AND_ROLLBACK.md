# StarNook — Deployment, Environment Separation & Rollback Plan

## 1. Environments
| Environment | Android Build Variant | Backend | Auth Sandbox |
|---|---|---|---|
| **Local / Dev** | `debug` (`com.starnook.app.debug`) | Local Room + DataStore (or staging Supabase via `local.properties`) | `ALLOW_SANDBOX_AUTH = true` |
| **Staging** | `debug` or signed internal `release` | Separate staging Supabase project | `ALLOW_SANDBOX_AUTH = false` |
| **Production** | Signed `release` (`com.starnook.app`) | Production Supabase project (`SUPABASE_URL`, `SUPABASE_ANON_KEY`) | `ALLOW_SANDBOX_AUTH = false` |

## 2. Database Migration & Rollback Strategy
### On-Device Room (`starnook.db`, currently v6)
- All Room JSON schemas are exported to `app/schemas/` on build.
- Every schema change requires an explicit `Migration(N, N+1)` in `StarNookDatabase.kt` (no `fallbackToDestructiveMigration()` in production).
- Never use `OnConflictStrategy.REPLACE` on parent tables (`places`, `collections`, `visits`), which triggers `ON DELETE CASCADE`; always use `@Upsert`.

### Cloud PostgreSQL (`backend/supabase/migrations/`)
- Migrations are forward-only, numbered (`202611270001_...`, `202611270002_...`).
- Before applying any schema migration to production:
  1. Take an immediate pre-release dump via `backend/supabase/scripts/backup_and_restore.ps1 -Mode backup`.
  2. Test the migration against `STAGING_DB_URL`.
  3. Apply additive changes first (`ADD COLUMN ... NULL`, `CREATE INDEX CONCURRENTLY`) before deploying client code that writes to new columns.
- **Rollback Procedure:**
  1. Android Play Console: halt staged rollout (start every release at **10% -> 25% -> 50% -> 100%**).
  2. If a backend migration introduced an incompatible RPC or policy, apply a corrective forward migration reverting the function/policy or restore the pre-release `pg_dump` to a clean database instance.
