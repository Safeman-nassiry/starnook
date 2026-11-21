# StarNook — Security Review (Phase 7)

**Scope:** StarNook Android Release 1 (`com.starnook.app`, Local-First Core)

| Area | Control Implemented | Status |
|---|---|---|
| **Secrets & Credentials** | Zero API keys, signing passwords, or tokens in source code or `BuildConfig`; `*.jks`, `*.keystore`, `keystore.properties`, `.env*` excluded in `.gitignore`. | Verified |
| **Permissions Minimization** | Only `INTERNET`, `ACCESS_NETWORK_STATE` (for vector map tiles), and optional `ACCESS_COARSE_LOCATION` (never `ACCESS_FINE_LOCATION` or broad `READ_MEDIA_IMAGES`). Transitive `ACCESS_FINE_LOCATION` and `ACCESS_WIFI_STATE` from MapLibre AAR are explicitly stripped via `tools:node="remove"` in `AndroidManifest.xml`. Photo picking uses Android Photo Picker (`PickVisualMedia`). | Verified |
| **Backup & File Exposure** | `android:allowBackup="false"` and explicit `data_extraction_rules.xml`; `FileProvider` restricted strictly to `photos/` and `cache/exports/` with `exported="false"`. | Verified |
| **Input & Media Validation** | Imported photos are decoded via `BitmapFactory` bounds check, downscaled (`max 1440px`), and compressed as JPEG inside app-private `filesDir/photos/`; delete checks canonical path containment inside `photosDir`. | Verified |
| **Logging & PII** | No personal notes, visit logs, or locations are logged to Logcat. | Verified |
| **Release Shrinking** | `isMinifyEnabled = true` and `isShrinkResources = true` enabled for `release` builds with R8 optimization. | Verified |
| **Open Dependencies** | Room, DataStore, Navigation, Compose, Coil, Kotlinx Serialization, MapLibre Android SDK (`android-sdk-opengl`). | Verified |
