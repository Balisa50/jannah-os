# SIRAJ engineering rules

SIRAJ is meant as a sadaqah jariyah: it must be correct before it is clever.

## How to work (adapted from the Karpathy-inspired guidelines, github.com/multica-ai/andrej-karpathy-skills)

1. **Think first.** State assumptions. If a request has two readings, say so instead of picking one silently. Push back when a simpler path exists.
2. **Simplest thing that works.** No speculative features, abstractions or settings nobody asked for. If 200 lines could be 50, rewrite.
3. **Surgical changes.** Every changed line traces to the request. Don't reformat or refactor neighbouring code; mention unrelated problems instead of fixing them unasked. Remove only what your change made unused.
4. **Goal-driven.** Turn each task into a check that can fail: a unit test, a golden test, a screenshot. Loop until it passes on CI.

## SIRAJ-specific rules

- **No local Android SDK.** GitHub Actions is the build. A change is not done until both workflows (Build APK, Screenshots) pass.
- **Religious content is never invented.** Quran text comes only from the bundled Tanzil file; hadith only from the bundled dataset with its reference. Grading, translation and source must be shown, not guessed.
- **Prayer times are tested.** `PrayerAccuracyTest` compares every official method against reference timetables. Any change to calculation must keep it green; add a city when adding a method.
- **No streaks, scores, feeds, ads, analytics or tracking.** Worship stays private.
- **Outside the app first.** Prefer notifications, widgets, tiles and shortcuts over new screens.
- **Size budget.** Release download under 50 MB; large content is delivered on demand.
- **Shell pushes:** `git -c http.postBuffer=52428800 push` (the global postBuffer setting is too large for this machine).
