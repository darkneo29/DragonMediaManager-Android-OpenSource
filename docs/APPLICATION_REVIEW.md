# Application review — 2026-09-07

Reviewed phone/tablet and TV navigation, repositories and network handling, settings and backup paths, downloads, calendar, media add flows, server controls, Tasker/Auto entry points, and Wear OS search/add/settings code. Runtime coverage is narrower than source review; see validation below.

## Changes

- Propagate coroutine cancellation through phone and watch repositories and the media action executor. Leaving a screen or replacing a search no longer converts cancellation into a user-facing network failure.
- Publish cached Retrofit services together with their base URLs in one immutable snapshot. Concurrent connection tests and settings changes cannot read a URL paired with another service instance.
- Replace timestamp-based LRU selection with deterministic access ordering. Updating a full cache preserves other entries; zero capacity fails immediately; TTL expiry uses a monotonic clock and expires at the exact boundary.
- Check SABnzbd's response `status` for pause/resume/delete actions, including HTTP 200 rejection bodies. Show failed actions through the Downloads snackbar.
- Do not replay SABnzbd commands simply because their API uses HTTP GET. Cancelled HTTP reads also stop retrying.
- Redact API credential query values in BASIC network logs while preserving useful endpoint/timing diagnostics.
- Calendar entries use episode IDs for distinctness and Compose keys while retaining series IDs for navigation. Multiple episodes released on the same date remain visible.
- Cancel previous calendar loads when navigating months or changing services, clear events when configuration changes, and query only configured services.
- Reject repeated phone add submissions while an add is running or already succeeded.
- Preserve successful watch adds when saving optional defaults fails with an I/O error.
- Stop Downloads and Server polling when the activity is backgrounded, and restart on return using the screen lifecycle.
- Avoid restarting download polling when unrelated preferences change, reset its loading indicator when polling stops, and correct the subtitle polling interval accounting.

## Regression coverage

Added tests for full-cache updates, LRU ties, TTL boundaries, invalid capacity, zero TTL replacement, API cancellation, SABnzbd rejection/empty/success responses, safe retries, log redaction, same-day episode identity, and watch cancellation propagation.

## Validation

- `./gradlew testDebugUnitTest assembleDebug lintDebug`: **BUILD SUCCESSFUL**, final run 56 seconds.
- Phone: 46 unit tests passed. Wear: 5 unit tests passed. No failures or skipped tests; 16 new regression tests across both modules.
- Lint: zero errors; 132 phone warnings, 7 watch warnings and 2 hints remain.
- Pixel 10 Pro XL emulator, Android 17: installed the final debug APK; cold launch and Downloads, Calendar, Server and Operations deep links worked in an empty-settings session. The final APK also returned successfully from background to Downloads. Crash log contained no app crashes.
- Inspected the Operations screen screenshot and the navigation screens' UI hierarchies. This checks empty-state rendering and navigation, not service data or polling behavior against real endpoints.
- Emulator ran with `-read-only` and `-no-snapshot-save`, and was shut down after testing.
- `git diff --check` passed. Restored generated tracked build outputs and updated `.gitignore` to ignore build directories in every module.

## Scope limits

Live Radarr, Sonarr, SABnzbd, Bazarr, TMDB and Unraid operations require configured test services. Physical watch pairing, voice recognition, TV remote interaction and Android Auto host integration require their respective devices/hosts. A successful build or emulator launch does not establish those workflows as verified.

Existing lint warnings include dependency/SDK modernization, icons and API/style suggestions. Broad dependency or target-SDK migrations were not part of these behavior fixes.

## References

- [Kotlin cancellation and exception handling](https://kotlinlang.org/docs/exception-handling.html)
- [SABnzbd API response and command reference](https://sabnzbd.org/wiki/advanced/api)
