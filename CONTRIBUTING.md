# Contributing to StarNook

Thank you for your interest in contributing to **starnook**! Whether you're polishing Jetpack Compose UI, adding curated city spots, improving Arabic/French localization, or hardening Supabase SQL policies, your help is welcome.

## Development Setup

### Prerequisites
- **Android Studio** (Ladybug or newer) with **JDK 17**
- **Android SDK 36** (`minSdk 26`, `compileSdk 36`, `targetSdk 36`)
- *(Optional)* A free [Supabase](https://supabase.com) project if testing live cloud sync

### Running Locally (Zero-Config Local-First Mode)
```bash
git clone https://github.com/Safeman-nassiry/starnook.git
cd starnook
./gradlew assembleDebug
```
The debug build works immediately out of the box using Room + DataStore + bundled Morocco guides + OpenFreeMap/OpenStreetMap.

### Enabling Optional Cloud Sync (Supabase + Sentry)
Add to your gitignored `local.properties`:
```properties
SUPABASE_URL=https://<your-project>.supabase.co
SUPABASE_ANON_KEY=<your-publishable-or-anon-key>
SENTRY_DSN=<optional-sentry-dsn>
```
Run the 3 SQL migrations in `backend/supabase/migrations/` in chronological order in your Supabase SQL Editor.

## Quality Standards

Before opening a Pull Request, please verify:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

1. **Tests:** All JVM unit, Room concurrency/migration, and MockWebServer integration tests must pass (`0 failures`).
2. **Lint:** Keep code, resource, and manifest warnings at **0**.
3. **Localization (`EN` / `AR` / `FR`):** Every user-facing string must be added to:
   - `app/src/main/res/values/strings.xml`
   - `app/src/main/res/values-ar/strings.xml` (including all 6 CLDR plural forms when adding `<plurals>`)
   - `app/src/main/res/values-fr/strings.xml` (escape apostrophes as `\'`)
4. **Privacy & Security:** Never upload `private_note` to cloud sync and never commit secrets, `.jks`, `keystore.properties`, or `local.properties`.

## Code Style & Architecture
- Keep `domain.model` free of Android `R` / framework dependencies so JVM tests stay fast and isolated.
- Prefer Room `@Upsert` and `@Insert(onConflict = IGNORE)` over `REPLACE` to avoid cascading deletes.
- Avoid N+1 queries on both Room and PostgREST (use indexed `IN(...)` batching and keyset pagination).
