# StarNook — Backup & Recovery Strategy

## 1. On-Device User Data Backups (Free, Automatic + Manual)
1. **Automatic Rolling Local Snapshots:** `MaintenanceWorker` (WorkManager, every 24h on battery-not-low) writes a SHA-256 checksummed `VerifiedBackupEnvelope` (`auto_backup_latest.json` and `auto_backup_previous.json`) into app-private `filesDir/backups/`.
2. **Manual User Archive Export/Restore:** Users can export and restore `starnook-archive.json` anytime under **Settings → Privacy and data**. Imports verify the SHA-256 digest, check `schemaVersion`, sanitize coordinates and photo paths, and execute atomically inside a Room transaction.

## 2. Cloud PostgreSQL Backups (Free-Tier Compatible)
Supabase Free Tier does not include automated Point-in-Time Recovery (PITR requires Pro at \$25/mo + add-on). To stay at **\$0/month**:
- Run `backend/supabase/scripts/backup_and_restore.ps1 -Mode backup` on a scheduled GitHub Actions cron or local task (requires `SUPABASE_DB_URL` secret).
- Store encrypted `.dump` + `.sha256` files off-site (e.g., private GitHub Artifact / encrypted cloud drive).

## 3. Restoration Verification Procedure
Never trust an untested backup:
1. Run `backend/supabase/scripts/backup_and_restore.ps1 -Mode verify-restore -BackupFile <path.dump>` against `STAGING_DB_URL`.
2. Confirm SHA-256 verification passes and `places`, `profiles`, `visits` row counts match expectations.
3. For Android client backups, `BackupAndSecurityTest` verifies round-trip export -> tamper detection -> transactional restore on every CI run.
