# Security Policy

## Supported Versions

| Version | Supported |
| :--- | :---: |
| `3.0.x` | ✅ Active |
| `< 3.0.0` | ❌ Unsupported |

## Security & Privacy Architecture

StarNook is engineered with a **local-first, zero-trust mobile security model**:

- **Zero Secrets in Source or Client:** Only public client identifiers (`SUPABASE_URL`, `SUPABASE_ANON_KEY` publishable key, optional `SENTRY_DSN`) are injected via gitignored `local.properties` or CI secrets. `service_role` keys are **never** used in Android code.
- **PostgreSQL Row-Level Security (RLS):** All cloud tables enforce strict user ownership and least-privilege policies ([`202611270002_rls_and_atomic_rpcs.sql`](backend/supabase/migrations/202611270002_rls_and_atomic_rpcs.sql)).
- **Storage Isolation:** Photo uploads to `starnook-photos` are constrained by RLS to `${auth.uid()}/...`, capped at 3 MB, and restricted to `image/webp`, `image/jpeg`, and `image/png`.
- **Android Keystore Token Storage:** Active JWT tokens are encrypted using Android Keystore (`AES-256-GCM`) via [`AndroidKeystoreTokenStorage.kt`](app/src/main/java/com/starnook/app/core/AndroidKeystoreTokenStorage.kt).
- **Private Notes Stay On-Device:** Personal visit `private_note` fields are intentionally excluded from cloud sync payloads.
- **PII Redaction:** [`ErrorTracker.kt`](app/src/main/java/com/starnook/app/core/ErrorTracker.kt) automatically redacts emails, phone numbers, JWT/publishable tokens, and local file paths before persisting or forwarding diagnostics.
- **Abuse Protection:** Client-side sliding-window rate limits + Supabase PostgreSQL triggers guard authentication, comments, likes, uploads, and live OSM discovery.

## Reporting a Vulnerability

Please **do not** open a public GitHub issue for security vulnerabilities.

Instead, report vulnerabilities privately via **GitHub Security Advisories** (`Security → Advisories → New draft security advisory`) in this repository, including:
1. A clear description of the vulnerability and affected component.
2. Minimal reproduction steps or proof-of-concept.
3. Suggested remediation if known.

We aim to acknowledge reports within 48 hours and ship a verified fix promptly.
