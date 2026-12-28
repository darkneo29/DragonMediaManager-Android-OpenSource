# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build Commands

```bash
# Build all modules
./gradlew assembleDebug

# Build specific module
./gradlew :app:assembleDebug
./gradlew :wear:assembleDebug

# Install on connected device
./gradlew :app:installDebug
adb -s <watch-ip>:5555 install wear/build/outputs/apk/debug/wear-debug.apk

# Run unit tests
./gradlew testDebugUnitTest

# Run a specific test class
./gradlew test --tests com.example.mediamanager.ExampleUnitTest

# Run a specific test method
./gradlew test --tests com.example.mediamanager.ExampleUnitTest.addition_isCorrect

# Run instrumented tests (requires device/emulator)
./gradlew connectedAndroidTest

# Clean build
./gradlew clean build
```

## Multi-Module Structure

The project has two application modules:

| Module | Purpose | Min SDK |
|--------|---------|---------|
| `:app` | Phone/tablet/TV app | 26 |
| `:wear` | Wear OS watch companion | 30 |

Both share `applicationId = "com.example.mediamanager"` (required for Wearable Data Layer pairing). Dependency versions are centralized in `gradle/libs.versions.toml`.

## Architecture Overview

MediaManager is an Android app for managing media services (Radarr, Sonarr, SABnzbd, TMDB, Unraid). It follows **MVVM with Clean Architecture** in three layers:

### Phone App (`:app`) Layer Structure

```
app/src/main/java/com/example/mediamanager/
├── ui/                    # Presentation Layer
│   ├── screens/           # Feature screens with ViewModels (dashboard=Home, discovery, radarr=Movies,
│   │   │                  # sonarr=TV Shows, downloads, calendar, server=Unraid, operations, settings,
│   │   │                  # more, whatsnew, adddefaults, library (shared list/detail/file sheets), quickadd, tmdb)
│   │   └── tv/            # Android TV-specific screens (TvDashboard/TvDiscovery use DashboardViewModel)
│   ├── components/        # Reusable Compose components (design system, widgets, sheets)
│   │   └── adaptive/      # AdaptiveScaffold, AdaptiveSupportingPaneLayout, hinge-aware panes
│   ├── navigation/        # NavGraph.kt, TvNavGraph.kt, Screen.kt (route definitions)
│   └── theme/             # Material 3 theming, Gradients.kt (AppGradients), Dimensions
├── domain/                # Business Logic Layer
│   ├── model/             # Domain models (Movie, Series, Episode, WhatsNew catalog, etc.)
│   ├── mapper/            # DTO to domain model transformations
│   ├── releaseradar/      # ReleaseRadar: pure Release Radar/Calendar event rules (unit tested)
│   ├── library/           # Library status + MediaFileRecovery port
│   └── operations/        # Operations Center analyzer
├── data/                  # Data Layer
│   ├── repository/        # Repository interfaces + implementations (incl. ReleaseRadarRepository)
│   ├── remote/
│   │   ├── api/           # Retrofit service interfaces
│   │   └── dto/           # Data transfer objects
│   ├── backup/            # SettingsBackupCodec + BackupEncryption (iOS-compatible .mediabackup)
│   ├── local/datastore/   # DataStore preferences, SecretCipher (Keystore), UnraidPreferencesStore
│   └── sync/              # WearSettingsSyncService (pushes settings to watch)
├── widget/                # Glance "Upcoming Releases" widget + WidgetUpdater
├── alerts/, car/          # Background alerts (WorkManager), Android Auto
├── di/                    # Hilt dependency injection modules
├── tasker/                # Tasker plugin actions and configuration
└── util/                  # Constants, Resource<T>, InMemoryCache, Extensions
```

### Wear App (`:wear`) Layer Structure

```
wear/src/main/java/com/example/mediamanager/wear/
├── data/
│   ├── api/               # Simplified Retrofit services (Radarr, Sonarr, SABnzbd)
│   ├── dashboard/         # WearDashboardRepository (downloads, upcoming, counts, services)
│   ├── dto/               # Minimal DTOs for lookup, add, quality profiles, root folders
│   ├── repository/        # WearSettings, WearRadarr, WearSonarr repositories
│   └── sync/              # WearSettingsDataLayerListener (receives settings from phone)
├── di/                    # WearNetworkModule, WearDataStoreModule, WearRepositoryModule
├── ui/
│   ├── navigation/        # WearScreen.kt routes, WearNavGraph.kt (SwipeDismissableNavHost)
│   ├── screens/           # Home (Media dashboard), Find, Search, Results, Add, Downloads, Upcoming,
│   │                      # SubtitleStatus, NotConfigured
│   └── theme/             # Wear Material theme
└── util/                  # WearResource<T>, SearchResultsCache
```

### Key Patterns

- **Resource<T>**: Sealed class for result handling (`Loading`, `Success`, `Error`) in `util/Resource.kt`. The wear module has its own `WearResource<T>` in `wear/util/WearResource.kt`.
- **InMemoryCache**: Thread-safe TTL-based caching with ConcurrentHashMap + Mutex, LRU eviction (max 100 entries). Cache prefixes: `radarr:`, `sonarr:`, `tmdb:`. Phone app only.
- **StateFlow**: ViewModels expose `StateFlow<XyzUiState>` data classes for reactive UI updates. All ViewModels use `@HiltViewModel` with constructor injection.
- **Repository Pattern**: Interface + Implementation pairs (e.g., `RadarrRepository` + `RadarrRepositoryImpl`). All data access goes through repository interfaces.
- **Mapper Pattern**: Separate mapper files per service in `domain/mapper/` transform DTOs to domain models. Phone app only; wear module uses DTOs directly.
- **Dynamic Retrofit**: Wear repositories create Retrofit instances on-the-fly from settings URLs (no static base URL).

### Cache TTL Configuration

- Library data (movies/series): 5 minutes
- TMDB data: 15 minutes
- Quality profiles/root folders: 30 minutes

### Responsive Layout System

The phone app uses Material 3 `WindowSizeClass` for adaptive layouts across phones, foldables, and tablets.

**Key files:**
- `ui/theme/Dimensions.kt` - `AdaptiveDimensions` object with responsive sizing functions
- `ui/util/WindowSizeClassProvider.kt` - `LocalWindowSizeClass` CompositionLocal

**Grid columns (`AdaptiveDimensions.gridColumns()`):**
- Compact (phones): 1 column (list view used instead)
- Medium (foldables): 2 columns
- Expanded (tablets): 3 columns

### Design System (iOS parity)

Purple `Primary` / cyan `Secondary` palette in `ui/theme/Color.kt`, gradients in `ui/theme/Gradients.kt`
(`AppGradients`). Shared components in `ui/components/`: `GradientBorderCard`, `GlowingButton`,
`PosterTile`/`PosterStatus`, `DashboardCard` (130x195 Home poster), `ReleaseRadarFilterBar`,
`PlaceholderView`, `LoadingOverlay`, toasts via `LocalToastState`. The Android UI follows the existing iOS design.

### Home & Release Radar

- `DashboardScreen` + `HomeViewModel`: large "Home" header (Discover search, Operations, Settings),
  Movies/TV count cards (switch tabs), `ServerHealthWidget`, `DashboardDownloadsWidget`, then Release
  Radar, Coming Soon and Recently Added rows. Wide (>=760dp) and fold postures use two panes (library
  left, server column right) via `dashboardLayoutMode` in `DashboardLayoutPolicy.kt`.
- `domain/releaseradar/ReleaseRadar.kt` ports iOS `ReleaseRadarService`/`CalendarEventBuilder`: 30-day
  window from Radarr `inCinemas`/`digitalRelease`/`physicalRelease` + Sonarr calendar, sort (followed →
  now available → date → title), badges, subtitles, premiere/finale labels. Calendar reuses it.
- `ReleaseRadarRepository` persists followed movie/series IDs and enabled filters (shared by Home,
  Calendar and detail screens). The last enabled filter cannot be turned off.
- `DashboardViewModel` (TMDB trending) now only backs the Android TV dashboard/discovery screens.

## Settings Sync (Phone → Watch)

Settings flow from the phone app to the watch via the Wearable Data Layer API:

1. `MediaManagerApplication.onCreate()` injects and starts `WearSettingsSyncService`
2. `WearSettingsSyncService` collects `SettingsDataStore.apiSettings` flow
3. On each change, pushes radarrUrl, radarrApiKey, sonarrUrl, sonarrApiKey (plus SABnzbd and Bazarr) to Data Layer path `/settings` via `PutDataMapRequest` with `.setUrgent()`
4. Watch-side `WearSettingsDataLayerListener` (a `WearableListenerService`) receives the data change
5. Extracts settings from `DataMapItem` and writes to watch's local `wear_settings` DataStore

A `timestamp` field is included in each push to ensure the Data Layer detects changes even when settings values haven't changed. The `kotlinx-coroutines-play-services` library provides the `await()` extension for GMS Tasks.

## Technology Stack

- **UI**: Jetpack Compose with Material 3 (BOM 2024.12.01)
- **Wear UI**: Wear Compose 1.4.0 + Horologist 0.6.20
- **Language**: Kotlin 2.0.21, Java 11 compatibility
- **DI**: Hilt 2.53.1 (with KSP 2.0.21-1.0.28)
- **Networking**: Retrofit 2.11.0 + OkHttp 4.12.0 + Gson 2.11.0
- **Image Loading**: Coil 2.7.0
- **Navigation**: Navigation Compose 2.8.5 (phone), Wear Compose Navigation (watch)
- **Local Storage**: DataStore Preferences
- **Wearable**: Play Services Wearable 18.2.0
- **TV**: TV Foundation 1.0.0-alpha12, TV Material 1.1.0-alpha01
- **Tasker**: Tasker Plugin Library 0.4.10
- **Build**: AGP 8.13.2, Gradle 8.13

## API Services

Five remote APIs in `app/data/remote/api/`:
- `SonarrApiService` - TV show management (REST api/v3/)
- `RadarrApiService` - Movie management (REST api/v3/)
- `SabnzbdApiService` - Download queue management (REST)
- `TmdbApiService` - Movie/TV discovery (REST)
- `UnraidApiService` - Server/container monitoring (GraphQL, requires Unraid 7.2+)

The wear module has simplified versions (`WearRadarrApiService`, `WearSonarrApiService`) with only lookup, add, quality profiles, and root folders endpoints.

**Unraid GraphQL**: Uses `GraphQLRequest`/`GraphQLResponse` DTOs. Queries defined in `UnraidApiService.Queries` companion object.

**Network config**: Cleartext traffic enabled (for local servers). OkHttp timeouts: 30s (phone), 15s (watch). Logging: BASIC in debug, NONE in release (phone); always BASIC (watch).

## Navigation

### Phone App
Compact phones: bottom bar Home, Discover, Movies, TV Shows, More (More hub lists Downloads, Calendar,
Unraid, Operations, Settings, What's New). Medium/expanded windows show every destination in a rail /
sidebar (`Screen.mainRoutes` + `secondaryRoutes`). Other routes: `sab_warnings` (also Settings →
Troubleshooting), `add_defaults`, `whats_new`, `movies/collections`, `settings/arr-management`.

Deep links via `mediamanager://`: `movie/{movieId}`, `tvshow/{seriesId}`, `downloads`, `calendar`,
`server`, `operations`, `settings`, `whatsnew`, `add/movie`, `add/tv`.

Routes defined in `ui/navigation/Screen.kt`, graph in `ui/navigation/NavGraph.kt`. Library mutations set
`library_updated` on the relevant back-stack entries (`markLibraryUpdated`), which also requests a widget
refresh.

### Wear App
Screens via `SwipeDismissableNavHost` in `ui/navigation/WearNavGraph.kt`:
- `home` - "Media" dashboard: Find & Add, Downloads, Upcoming, Subtitles, library counts, services
- `find`, `downloads`, `upcoming`, `subtitle_status` - dashboard destinations
- `search/{mediaType}` - Voice input via `RecognizerIntent`
- `results/{mediaType}/{query}` - Top 2 search results
- `add/{mediaType}/{itemIndex}` - Quality profile + root folder selection, then add
- `not_configured` - Shown when no settings synced from phone

`SearchResultsCache` singleton passes lookup results from Results → Add screen to avoid navigation argument size limits.

## Features

### Wear OS Companion App
Watch app for quickly adding movies/TV shows to Radarr/Sonarr from your wrist. Voice search, top 2 results, quality profile and root folder selection. Settings auto-sync from phone via Data Layer API. See `wear/WEARSETUP.md` for installation instructions.

### Android TV Support
Full Android TV interface with Leanback launcher support. TV-specific screens in `ui/screens/tv/` use TV Foundation and TV Material composables. Touchscreen is marked optional in the manifest.

### Tasker Plugin Integration
14 Tasker actions in `tasker/` package for automation: movie/series management, download queue queries, and connection testing. Configured via `TaskerConfigActivity`.

### Settings Backup/Restore
`data/backup/SettingsBackupCodec` reads/writes the iOS `SettingsBackup` v3 envelope (`.mediabackup`):
URLs in the clear, secrets in `encryptedSecrets` (PBKDF2-HMAC-SHA256 + AES-256-GCM, `BackupEncryption`),
Android-only settings in an `androidSettings` object Swift ignores. The `unraid` object carries
`showMediaStackFirst`, `temperatureUnit` and the Android-only `storageWarningPercent`, applied to
`UnraidPreferencesStore` on restore. Legacy plaintext iOS/Android JSON still imports.

### Secure Storage
API keys/tokens in `SettingsDataStore` are encrypted with `AesGcmSecretCipher` using a key held in the
Android Keystore (`SecretCipher.kt`, `SecretPreferences.kt`); plaintext values migrate automatically.

### Upcoming Releases Widget
Glance widget in `widget/` (small/medium/large, Movies/TV filter config) refreshed every 4h by
WorkManager. Call `WidgetUpdater.requestRefresh(context)` (or inject `WidgetUpdater`) after library,
filter or settings changes; it is a no-op when no widget is placed. Static app shortcuts: Add Movie,
Add TV Show, Downloads, Calendar.

### Calendar
`CalendarScreen` + `CalendarViewModel`: locale-aware month grid (first weekday from the locale), movie
(purple) / TV (cyan) dots, shared Release Radar filter chips, selected-day `CalendarEventCard` list
(Today/Tomorrow/weekday titles, "★ Radar" for followed titles), two panes on wide/fold windows.

### Downloads Screen
Segments: Active (SABnzbd queue, pause/resume, speed limit), Activity (Radarr/Sonarr queue, history,
blocklist), Wanted (missing/cutoff unmet, paged), History. Polls every 5s only while visible
(`DownloadsPollingPolicy`). SABnzbd warnings live on the `sab_warnings` route.

### Unraid (Server)
Per-section GraphQL reads with TTL caches (`UnraidReadCache`), VM and Docker controls, container
diagnostics (live stats over graphql-transport-ws + logs), display preferences in `UnraidPreferencesStore`.

### Committing
The repo tracks some `wear/build/` output. Never `git add -A`; stage source paths only and run
`git checkout -- wear/build` before committing.
