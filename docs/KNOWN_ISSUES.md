# StarNook — Known Issues & Environment Constraints

**Last Updated:** 2026-11-21

| ID | Severity | Area | Status | Description |
|---|---|---|---|---|
| KI-01 | Info | Cloud Auth & Social | Deferred / Needs Owner Keys | Real Google (Gmail) & Meta Sign-In and multi-user cloud comments require owner-provisioned OAuth/Firebase/Supabase credentials and moderation tooling. Place comments currently persist locally on-device in Room (`place_comments`) with full CRUD and JSON backup support. |
| KI-02 | Info | Release Signing | Pending Owner | Release `.aab` (`19.21 MB`) is R8-minified and built, awaiting owner's private upload keystore outside the repository (`GOOGLE_PLAY_CHECKLIST.md`). |
| KI-03 | Info | Play Store Policy | Pending Owner | Personal Google Play accounts created on/after Nov 13, 2023 require 12 opted-in testers for 14 consecutive days in Closed Testing before Production release. |
