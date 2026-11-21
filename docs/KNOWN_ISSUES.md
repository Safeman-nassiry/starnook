# StarNook — Known Issues & Environment Constraints

**Last Updated:** 2026-11-21

| ID | Severity | Area | Status | Description |
|---|---|---|---|---|
| KI-01 | Info | Host Environment | Open | Host `C:` drive has ~`0.78 GB` free disk space, causing the Android emulator (`medium_phone`, API 36) to exit during startup (`Your device does not have enough disk space to run avd`). Unit tests, compilation, R8 release shrinking, and AAB packaging succeeded, while live on-device/emulator QA should be run by the owner on a physical Android device or after freeing ~8 GB on `C:`. |
| KI-02 | Info | Release Signing | Pending Owner | Release `.aab` is unsigned/debug-config until the owner generates an upload keystore outside the repository (`GOOGLE_PLAY_CHECKLIST.md`). |
| KI-03 | Info | Play Store Policy | Pending Owner | Personal Google Play accounts created on/after Nov 13, 2023 require 12 opted-in testers for 14 consecutive days in Closed Testing before Production release. |
