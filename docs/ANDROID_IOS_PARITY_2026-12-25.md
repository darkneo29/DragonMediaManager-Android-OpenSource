# Dragon Media Manager Android and iOS review

Reviewed 25 December 2026. Android started at `0ddf995`. The comparison used the local iOS source at `dc0f851`, including its Dashboard, Library Assistant, offline banner, Dragon Push, Watch summary, widget and platform notes. The iOS checkout was left unchanged. This compares source capabilities. App Store and Google Play availability were outside the review.

## What changed

| Workflow | Android result | Scope and differences |
| --- | --- | --- |
| Unraid dashboard | Server health, storage, cache, individual disks, parity checks, VMs and grouped Docker containers follow the iPhone layout. Foldables use two independently scrolling panes. TV supports remote focus. | Android retains its own navigation and adds a visible menu for VM actions. |
| Unraid diagnostics and access | Test & Save verifies the server and key. Permissions govern available controls. A container sheet displays live readings and recent logs. | Failed sections report unavailable or stale data independently. A Viewer key can still monitor health. |
| First setup | Home opens the relevant server form. A missing service has a Set up button. A denied request explains the problem and marks that library unavailable. | Test Connection checks the draft. Save persists it. Home always returns to the dashboard. |
| Library browsing | Private disk snapshots let Movies, TV Shows, Home, Calendar and TV use saved titles after a disconnected restart. Retry reloads live data. Saved details are read-only. | The system can evict caches. They contain library metadata, not playable media. Calendar can fall back to saved next-airing data, which is less complete than the live calendar. |
| Library Assistant | Open the cyan search icon on Home, send an Android search intent, or open `mediamanager://library?query=missing%20movies`. Search both services by title, year, plot, status and other metadata. Try **Largest**, **Missing movies**, **Complete shows** and **Recently added**. | Local matching and structured filters run on the device. Counts cover all matches. The first 200 titles are shown. Apple Foundation Models, Spotlight ranking and generative answers have no direct implementation here. |
| Image lookup | Select a poster or screenshot. [Bundled ML Kit text recognition](https://developers.google.com/ml-kit/vision/text-recognition/v2/android) suggests a query from Latin-script text. | Text-free artwork and scene identification remain a gap. Suggestions are editable. Searching never adds a title. |
| Release Radar | Follows are scoped to normalized service endpoints. Legacy IDs migrate once per service. | Two servers may reuse an ID without sharing follows. Existing widget filters remain available. |
| Downloads | Arr-only setups open Activity. Bazarr-only setups open Wanted. Long import errors are readable and searchable. Background work is cancelled on server changes. | Errors and valid empty queues are separate states. Imports open Activity → History. The existing queue, history, wanted and cutoff controls are retained. |
| Notifications | Settings → Alerts → Notifications offers a local test and Android notification settings. Alert taps open the relevant download section or Operations. Optional Android FCM relay and client are included. | The default APK uses local scheduled alerts. Remote delivery needs a private relay and Firebase configuration. See the [relay setup and data flow](../push-relay/README.md). |
| Tablet and foldable | A stable navigation host keeps the active destination, search text and settings drafts during layout changes. | Tested by resizing a phone emulator. Physical hinges and multi-window combinations remain unverified. |
| Android TV | Recently Added and Coming Soon work without TMDB. Configuration buttons and saved-title handling use remote-friendly navigation. | Tested with D-pad input on a TV emulator. |
| Wear OS | Summary shows counts, queue state, the next release and service failures. Setup copy fits a round screen. Unconfigured sections are hidden. | The watch reads its existing dashboard data directly. It can refresh without asking an iPhone or a language model. Data Layer pairing and dictation still require device verification. |

## Reliability changes

- Fixed nested scrolling crashes in movie and show editing. Confirmed both dialogs open on the phone emulator.
- Kept service drafts separate from persisted connection state. Changing an active server refreshes clean fields and preserves unrelated edits. Conflicting edits require an explicit reload before saving.
- Scoped cached libraries to the service, server and credential. Authentication failures evict affected snapshots. Successful changes and settings reset invalidate old revisions so late responses cannot restore them. Local-network GET requests have an eight-second budget.
- Kept offline results on the error path for background and automation consumers. Suppressed bulk actions and progress polling for offline lists.
- Fixed the unused layout constraints that blocked Android lint. Prevented blocked notifications from being counted as delivered.

## Checks

| Check | Result |
| --- | --- |
| Android JVM tests | 299 passed |
| Wear OS JVM tests | 27 passed |
| Phone instrumentation, API 37 | 12 passed, including five Unraid checks covering status, disk warnings, permissions, VM actions and recovery |
| Relay tests, Node 24 | 3 passed. Also exercised the production listener locally with a synthetic registration, private token file and deletion. No push was sent to a real device. |
| Debug and release builds | App and watch built. Release outputs are unsigned. Verified both debug APK signatures and release archives. Temporary copies of the optimized builds were debug-signed and launched on the phone, TV and watch emulators. |
| Lint | No errors. App has 87 warnings and two hints. Wear has seven warnings. |
| Optional push build | Compiled separately with synthetic configuration. Checked the Firebase initialization provider and messaging service were enabled only for that build. |

Phone checks used a 1080 × 2400 API 37 emulator, TV used 1920 × 1080 API 36, and Wear used a 454 × 454 round API 36 emulator. Synthetic Radarr and Sonarr responses provided six movies, five shows, queues and import warnings. Checks included cold and warm search, local notification taps, partial authorization failure and recovery, offline browsing, setup, resizing, TV navigation and watch status. The tests used no production media credentials or live library changes.

For the Unraid follow-up, both debug packages use version 3.0. The phone, foldable and TV package has version code 6, and Wear OS has version code 4. Unraid monitoring and controls are in the main package. The watch retains its companion functionality.

The Unraid comparisons used synthetic HTTP and WebSocket responses on loopback. Two iOS reference UI tests passed on an isolated simulator using a temporary test configuration. The Android checks covered low and critical space, missing readings, an unavailable VM service, Docker diagnostics, Viewer access, connection recovery, enlarged text and the two-pane layout. The local comparison for this run is in `app/build/reports/unraid/index.html`. A clean build removes generated reports.

To repeat the automated checks, run the following from the Android project. For instrumentation, select a disposable phone emulator with `ANDROID_SERIAL`.

```sh
./gradlew testDebugUnitTest assembleDebug :app:assembleDebugAndroidTest lintDebug assembleRelease
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.example.mediamanager.test/androidx.test.runner.AndroidJUnitRunner
(cd push-relay && npm ci && npm test)
```

## Remaining verification and platform differences

Real FCM delivery, hardware pairing, live server mutations, third-party download integrations, physical Unraid hardware, Android Auto and production rollout have not been verified. The iOS private iCloud synchronization and StoreKit purchase gate were left out of the Android changes. Android retains its existing encrypted backup, Tasker, widget and automation workflows. The APKs use the existing debug signature. There was no Play Store deployment.
