# AGENTS.md

This file provides guidance to Codex (Codex.ai/code) when working with code in this repository.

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

For a release, update the version and build numbers in gradle.properties and publish the APKs on GitHub Releases.

Both apps share `applicationId = "com.example.mediamanager"` (required for Wearable Data Layer pairing). Dependency versions are centralized in `gradle/libs.versions.toml`.

## Architecture Overview

MediaManager is an Android app for managing media services (Radarr, Sonarr, SABnzbd, TMDB, Unraid). It follows **MVVM with Clean Architecture** in three layers:

### Phone App (`:app`) Layer Structure

```
app/src/main/java/com/example/mediamanager/
├── ui/                    # Presentation Layer
│   ├── screens/           # Feature screens with ViewModels
│   │   └── tv/            # Android TV-specific screens
│   ├── components/        # Reusable Compose components
│   │   └── adaptive/      # AdaptiveScaffold, ListDetailLayout
│   ├── navigation/        # NavGraph.kt, Screen.kt (route definitions)
│   └── theme/             # Material 3 theming
├── domain/                # Business Logic Layer
│   ├── model/             # Domain models (Movie, Series, Episode, etc.)
│   └── mapper/            # DTO to domain model transformations
├── data/                  # Data Layer
│   ├── repository/        # Repository interfaces + implementations
│   ├── remote/
│   │   ├── api/           # Retrofit service interfaces (5 APIs)
│   │   └── dto/           # Data transfer objects
│   ├── local/datastore/   # DataStore preferences
│   └── sync/              # WearSettingsSyncService (pushes settings to watch)
├── di/                    # Hilt dependency injection modules
├── tasker/                # Tasker plugin actions and configuration
└── util/                  # Constants, Resource<T>, InMemoryCache, Extensions
```

### Wear App (`:wear`) Layer Structure

```
wear/src/main/java/com/example/mediamanager/wear/
├── data/
│   ├── api/               # Simplified Retrofit services (Radarr + Sonarr only)
│   ├── dto/               # Minimal DTOs for lookup, add, quality profiles, root folders
│   ├── repository/        # WearSettings, WearRadarr, WearSonarr repositories
│   └── sync/              # WearSettingsDataLayerListener (receives settings from phone)
├── di/                    # WearNetworkModule, WearDataStoreModule, WearRepositoryModule
├── ui/
│   ├── navigation/        # WearScreen.kt routes, WearNavGraph.kt (SwipeDismissableNavHost)
│   ├── screens/           # HomeScreen, SearchScreen, ResultsScreen, AddScreen, NotConfiguredScreen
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

## Settings Sync (Phone → Watch)

Settings flow from the phone app to the watch via the Wearable Data Layer API:

1. `MediaManagerApplication.onCreate()` injects and starts `WearSettingsSyncService`
2. `WearSettingsSyncService` collects `SettingsDataStore.apiSettings` flow
3. On each change, pushes radarrUrl, radarrApiKey, sonarrUrl, sonarrApiKey to Data Layer path `/settings` via `PutDataMapRequest` with `.setUrgent()`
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
Deep links supported via `mediamanager://` scheme:
- `movie/{movieId}`, `tvshow/{seriesId}`, `downloads`, `calendar`, `server`

Routes defined in `ui/navigation/Screen.kt`, graph in `ui/navigation/NavGraph.kt`.

### Wear App
Five screens via `SwipeDismissableNavHost` in `ui/navigation/WearNavGraph.kt`:
- `home` - Movie/TV selection chips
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
API settings can be exported to JSON and imported via `SettingsRepository`. Backup includes all service configurations (URLs, API keys).

### Downloads Screen
Three tabs: Queue (SABnzbd active downloads), Wanted (missing TV episodes from Sonarr), and History (completed downloads). Wanted tab shows episode details with series title and air date.

### Container Management
Unraid Docker containers support start/stop/restart actions with loading indicators and success feedback.
