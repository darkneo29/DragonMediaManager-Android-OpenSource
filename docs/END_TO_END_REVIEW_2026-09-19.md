# MediaManager review — September 19, 2026

This review covered the shared data layer and the phone/tablet, TV, Wear OS, Android Auto, Tasker, settings, alerts, discovery, library, detail, downloads, calendar, and server-management paths. Validation uses local builds, regression tests, and an Android 17 emulator. It does not establish correctness against live media servers or physical companion devices.

## Changes

- **Server isolation:** Radarr, Sonarr, and Bazarr cache keys now include the request's server and credentials. A delayed response from a previous server cannot populate the active server's cache. Configuration and manual-import snapshots are also scoped, bounded, and expire. An import refuses missing snapshots instead of silently importing only part of a selection.
- **Configuration safety:** changing an indexer's priority preserves its individual RSS/automatic/interactive search flags. Deleting an inactive saved instance preserves the active instance.
- **Refresh correctness:** library, dashboard, and server screens ignore unrelated preference writes. Server changes clear old data; library refreshes cancel superseded loads. Bulk operations reject duplicate submissions and report completion/failure after their refresh finishes.
- **Detail navigation:** movie/series detail work is canceled when selecting another title. Discovery details cancel older requests and pending trailer lookups. Android Auto cancels superseded searches. Settings cancel connection tests when inputs change, preventing obsolete results from appearing on edited credentials.
- **Downloads search:** one search field filters queue, wanted media/subtitles, and history by title and applicable category, status, episode number, or failure text. Counts follow the search, and clearing it restores the lists.
- **Partial failure recovery:** independent queue/wanted/history errors are visible with Retry. Healthy services and previously successful rows remain usable during an outage. An idle queue is labeled Idle. Routine polling no longer triggers a full-screen loading flash.
- **Network/battery work:** queue polling remains every five seconds; history, wanted lists, and subtitle details use a thirty-second cadence. Manual refresh still reloads everything. Refresh batches are serialized. Management metadata loads in parallel. Duplicate discovery external-ID lookups are removed. Phone-to-watch sync ignores unrelated preference changes; canceled watch reads are not retried.
- **Alerts:** unavailable queue/count responses cannot announce download completion or reset notification baselines to zero. The worker preserves coroutine cancellation, retries unexpected failures, and bounds retained notification fingerprints to current candidates.

## Regression coverage

- Repository tests use actual Retrofit/OkHttp adapters with synthetic responses, including a held old-server request released after switching servers.
- Coverage includes changed API keys, cross-server edit prevention, preservation of indexer flags, settings-triggered refreshes, request cancellation, polling cadence/lifecycle, retained history after failure, download search, and alert baselines.
- Compose tests run on the Android 17 Pixel emulator with fake repositories: history search/clear and a healthy Sonarr queue alongside a SABnzbd failure. They do not connect to or modify real servers.
- Espresso was updated from 3.6.1 to 3.7.0 after the older version failed before UI interaction with `InputManager.getInstance`. The [official AndroidX Test release notes](https://developer.android.com/jetpack/androidx/releases/test) document the replacement of this reflective call.

## Verification boundaries

Existing lint/deprecation warnings remain; broad production dependency upgrades were outside this fix set. No store submission, Drive replacement, production signing change, or live add/delete/import/container operation was performed. Physical Wear pairing/voice/tile behavior, TV remote focus across all screens, Android Auto host behavior, live notifications, and real-server interoperability still need device/service validation.

## Final checks

- Unit tests: **70 passed** (64 app, 6 Wear), with no failures or skips.
- Android 17 Pixel emulator: **3 instrumentation tests passed**, including both new Compose regression tests.
- Launcher and Downloads, Calendar, Server, and Operations deep-link smoke launches succeeded; no Android runtime crash was logged.
- Screenshot review confirmed search/history rendering and healthy queue visibility during a partial outage.
- Both modules: **debug and release builds passed**, including release shrinking.
- Both modules: **lint passed with zero errors**; existing warnings remain.
- Diff whitespace validation passed. No version or production-signing settings changed.

Local verification evidence is in `build/review-2026-09-19/`, including XML test results, build logs, and screenshots. The screenshots use synthetic test content.

![Partial service failure with healthy queue still visible](../build/review-2026-09-19/downloads-partial-failure.png)
