# StarNook — UX Review & Guardrails (Phase 3)

1. **No Dead Ends:** Every empty state (0 saved places, 0 visits, 0 collections, 0 search matches, denied location permission) offers a single, clear next action.
2. **Minimum Touch Targets:** All icon buttons (bookmark, back, filter, map pin chips, delete) enforce `48.dp x 48.dp` minimum interactive bounds.
3. **Honest Scores & Data:**
   - Never display fabricated community star ratings (e.g., fake `4.8 ★ (312)`). Only show the user's own **Personal Score** once ranked, plus real tags/attributes.
   - Private notes carry a lock icon + `"Private note · only on this device"` label.
4. **System Scaling & RTL Readiness:** Avoid fixed-height containers around multi-line text; use `Modifier.widthIn` / `Modifier.defaultMinSize` and `Arrangement.spacedBy` so both 200% font scale and RTL layouts remain clean.
5. **Back Navigation Predictability:** Top-level 4 tabs share single-top back behavior returning to `Discover` before exiting; modal flows (`LogVisit`, `PlaceDetail`, `Settings`) pop cleanly back to their caller.
6. **Zero Fake Social Controls:** No disabled/non-functional "Like", "Comment", or "Follow" buttons in Release 1.
