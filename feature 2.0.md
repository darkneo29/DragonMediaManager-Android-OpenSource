# MediaManager 2.0 - What's New

## Tasker Plugin Integration

Full automation support through Tasker, enabling hands-free media management:

**Movie Actions:**
- Get Movie Count - Returns total movies in Radarr library
- Get Movie Info - Retrieve detailed info about a specific movie
- Search Movies - Search TMDB for movies
- Add Movie - Add a movie to Radarr by TMDB ID
- Trigger Movie Search - Initiate download search for a movie
- Refresh Movies - Refresh Radarr movie library metadata

**TV Show Actions:**
- Get TV Show Count - Returns total series in Sonarr library
- Get TV Show Info - Retrieve detailed info about a specific series
- Search TV Shows - Search for TV shows
- Add TV Show - Add a series to Sonarr by TVDB ID
- Trigger TV Show Search - Initiate download search for a series
- Refresh TV Shows - Refresh Sonarr series library metadata

**Download & System Actions:**
- Get Download Queue - Get SABnzbd queue status and speed
- Get Wanted Count - Get count of wanted/missing items
- Test Connection - Test connectivity to all configured services

## Android TV Support

Single APK with automatic device detection and optimized UI:

- D-pad navigation with focus states and glow effects
- TV Navigation Drawer for side navigation
- TV-optimized screens for Dashboard, Movies, and TV Shows
- Leanback launcher integration
- Runtime detection using `PackageManager.FEATURE_LEANBACK`

## Adaptive Responsive Layouts

Material 3 WindowSizeClass implementation for phones, foldables, and tablets:

- **Dashboard:** Two-column layout on large tablets (Expanded width AND height)
- **Movies/TV Shows:** Grid layout adapting to screen size
  - Compact (phones): Single-column list
  - Medium (foldables): 2 columns
  - Expanded (tablets): 3 columns

## Enhanced Unraid Integration

Upgraded to support Unraid 7.2+ GraphQL API:

- Detailed hardware specs display (CPU, memory, storage)
- Container action feedback with loading indicators and success messages
- Start/stop/restart Docker containers with visual feedback
- Persistent connection test results

## Enhanced Downloads Screen

Combined view of SABnzbd queue with Sonarr wanted items:

- Queue tab: Active SABnzbd downloads with pause/resume/delete controls
- Wanted tab: Missing TV episodes from Sonarr with series and air date info
- History tab: Completed downloads from SABnzbd

## Performance Improvements

- In-memory caching with thread-safe TTL-based implementation
- Library data cache: 5 minutes
- TMDB data cache: 15 minutes
- Quality profiles/root folders cache: 30 minutes
- Updated splash screen

## Settings Backup & Restore

Export and import API settings:

- JSON export of all service configurations
- Import settings from backup file
- Includes URLs and API keys for all services

## Episode & File Management

- Sonarr episode management
- Radarr movie file details
- New domain models for episodes and movie files
