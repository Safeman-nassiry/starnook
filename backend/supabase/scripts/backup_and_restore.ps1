<#
.SYNOPSIS
Free-tier PostgreSQL backup and restoration verification script for StarNook Supabase.
Requires PostgreSQL client tools (pg_dump, psql) and SUPABASE_DB_URL environment variable.
Never stores credentials inside the repository.
#>
param(
    [Parameter(Mandatory=$false)]
    [ValidateSet("backup", "verify-restore")]
    [string]$Mode = "backup",

    [Parameter(Mandatory=$false)]
    [string]$BackupFile = ""
)

$ErrorActionPreference = "Stop"

if ([string]::IsNullOrWhiteSpace($env:SUPABASE_DB_URL)) {
    Write-Error "Set SUPABASE_DB_URL in your environment (never commit it to git)."
    exit 1
}

$backupDir = Join-Path $PSScriptRoot "..\backups"
New-Item -ItemType Directory -Force -Path $backupDir | Out-Null

if ($Mode -eq "backup") {
    $stamp = Get-Date -Format "yyyyMMdd_HHmmss"
    $outFile = Join-Path $backupDir "starnook_pg_$stamp.dump"
    Write-Host "Creating compressed pg_dump backup at $outFile ..."
    & pg_dump --format=custom --no-owner --no-privileges --schema=public --file="$outFile" "$env:SUPABASE_DB_URL"
    $hash = (Get-FileHash -Algorithm SHA256 $outFile).Hash
    "$hash  $(Split-Path -Leaf $outFile)" | Out-File -FilePath "$outFile.sha256" -Encoding ascii
    Write-Host "Backup complete. SHA256: $hash"
}
elseif ($Mode -eq "verify-restore") {
    if ([string]::IsNullOrWhiteSpace($BackupFile) -or -not (Test-Path $BackupFile)) {
        Write-Error "Provide -BackupFile pointing to an existing .dump file."
        exit 1
    }
    if ([string]::IsNullOrWhiteSpace($env:STAGING_DB_URL)) {
        Write-Error "Set STAGING_DB_URL to a staging/local Postgres database to verify restore safely."
        exit 1
    }
    Write-Host "Verifying SHA256 checksum if present..."
    $shaFile = "$BackupFile.sha256"
    if (Test-Path $shaFile) {
        $expected = (Get-Content $shaFile).Split(" ")[0].Trim().ToLower()
        $actual = (Get-FileHash -Algorithm SHA256 $BackupFile).Hash.ToLower()
        if ($expected -ne $actual) {
            Write-Error "Checksum mismatch! Expected $expected, got $actual"
            exit 1
        }
    }
    Write-Host "Restoring into STAGING_DB_URL..."
    & pg_restore --clean --if-exists --no-owner --no-privileges --dbname="$env:STAGING_DB_URL" "$BackupFile"
    Write-Host "Checking restored table row counts..."
    & psql "$env:STAGING_DB_URL" -c "SELECT 'places' AS tbl, count(*) FROM public.places UNION ALL SELECT 'profiles', count(*) FROM public.profiles UNION ALL SELECT 'visits', count(*) FROM public.visits;"
    Write-Host "Restore verification succeeded."
}
