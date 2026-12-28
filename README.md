# Dragon Media Manager for Android

**Take control of your digital life.**

Dragon Media Manager is an evolving, open-source project built to make managing your digital world simpler. Our goal is to bring the services and devices you rely on together in one approachable, privacy-conscious experience, so you spend less time switching between apps and more time enjoying the things that matter.

Today, Dragon Media Manager connects your self-hosted media and home-server services across Android phones, tablets, foldables, Android TV, and Wear OS. Manage Radarr, Sonarr, Bazarr, SABnzbd, and Unraid from a unified interface, with TMDB integration for discovery.

## Where we're going

This is a long-term project, not a finished product. As the ecosystem grows, so will Dragon Media Manager. The direction is to:

- Make self-hosted tools easier to discover, configure, and manage, regardless of technical experience.
- Expand integrations and automation thoughtfully, keeping users in control of their own services and data.
- Improve accessibility, reliability, documentation, and the experience across devices.
- Build in the open, welcome community ideas and contributions, and make each release more useful than the last.

The public repository is the home of ongoing development. Everyone is welcome to report issues, suggest improvements, test releases, or contribute code. Use the integrations for media and services you are authorized to access.

## Features

### Dashboard
- Trending movies and TV shows from TMDB
- Upcoming releases and currently airing shows
- Server health monitoring at a glance
- Pull-to-refresh for real-time updates

### Movie Management (Radarr)
- Browse and search your movie library
- Add new movies with quality profile selection
- View movie details, files, and status
- Trigger automatic or interactive searches

### TV Show Management (Sonarr)
- Browse and search your TV series library
- Add new series with monitoring options
- Episode-level management and tracking
- Season and episode status overview

### Subtitle Management (Bazarr)
- Monitor missing subtitle gaps for movies and episodes
- Download missing subtitles directly from movie and series detail screens
- Search for missing subtitles at series and movie level
- View subtitle gaps in Downloads overview

### Downloads (SABnzbd)
- Real-time download queue monitoring
- Pause, resume, and delete downloads
- View wanted items from Radarr/Sonarr
- Download history tracking

### Calendar
- Interactive release calendar
- Upcoming movie and TV show premieres
- Easy date navigation

### Server Monitoring (Unraid)
- System status (CPU, memory, uptime)
- Storage array overview with disk health
- Docker container management
- Start, stop, and restart containers

### Settings
- Configure all service connections
- Connection testing with status indicators
- Backup and restore settings
- Service logs for troubleshooting

## More ways to manage your library

- Adaptive layouts for phones, foldables, and tablets
- Android TV interface
- Wear OS companion with voice search and movie/series adding
- Android Auto integration and Tasker automation
- Search across download queues, wanted items, and history

## Requirements

- Android 8.0 (API 26) or higher
- Self-hosted services:
  - [Radarr](https://radarr.video/) - Movie management
  - [Sonarr](https://sonarr.tv/) - TV show management
  - [Bazarr](https://www.bazarr.media/) - Subtitle management
  - [SABnzbd](https://sabnzbd.org/) - Download client
  - [Unraid](https://unraid.net/) 7.2+ - Server management (optional)
- [TMDB API key](https://www.themoviedb.org/documentation/api) - For discovery features

## Installation

### Install the APK
Download the phone/tablet/TV APK or the Wear OS APK from [GitHub Releases](../../releases/latest). The public edition does not include the automatic updater. Install newer versions manually and back up your settings before switching signing keys. See [Wear OS setup](wear/WEARSETUP.md) for watch installation.

### Build from Source
```bash
# Clone the repository
git clone https://github.com/darkneo29/DragonMediaManager-Android-OpenSource.git
cd DragonMediaManager-Android-OpenSource

# Build debug APK
./gradlew assembleDebug

# Install on connected device
./gradlew :app:installDebug
```

## Configuration

### Service Setup

Each service requires a URL and API key:

| Service | Default Port | API Key Location |
|---------|--------------|------------------|
| Radarr | 7878 | Settings → General → Security |
| Sonarr | 8989 | Settings → General → Security |
| Bazarr | 6767 | Settings → General → Security |
| SABnzbd | 8080 | Config → General → API Key |
| TMDB | N/A | [TMDB Account](https://www.themoviedb.org/settings/api) |
| Unraid | 443 | My Servers → API Key |

### URL Format
- Local: `http://10.123.45.100:7878`
- Domain: `https://radarr.yourdomain.com`
- Reverse proxy: `https://yourdomain.com/radarr`

## Architecture

Built with modern Android development practices:

- **UI**: Jetpack Compose with Material 3
- **Architecture**: MVVM with Clean Architecture
- **DI**: Hilt
- **Networking**: Retrofit + OkHttp
- **State Management**: StateFlow
- **Local Storage**: DataStore Preferences

### Responsive Design

Adaptive layouts for phones, foldables, and tablets:
- Single-column layouts on phones
- 2-column grids on foldables
- Multi-column layouts on tablets

## Tech Stack

| Category | Technology |
|----------|------------|
| Language | Kotlin |
| UI Framework | Jetpack Compose |
| Design System | Material 3 |
| Dependency Injection | Hilt 2.53.1 |
| Networking | Retrofit 2.11.0, OkHttp 4.12.0 |
| Image Loading | Coil 2.7.0 |
| Local Storage | DataStore Preferences |
| Min SDK | 26 (Android 8.0) |
| Target SDK | 35 |

## API Integrations

| Service | Protocol | Purpose |
|---------|----------|---------|
| Radarr | REST v3 | Movie management |
| Sonarr | REST v3 | TV show management |
| Bazarr | REST | Subtitle management |
| SABnzbd | REST | Download queue |
| TMDB | REST | Movie/TV discovery |
| Unraid | GraphQL | Server monitoring |

## Deep Links

The app supports deep linking with the `mediamanager://` scheme:

```
mediamanager://movie/{movieId}
mediamanager://tvshow/{seriesId}
mediamanager://downloads
mediamanager://calendar
mediamanager://server
```

## Contributing

Contributions are welcome! Please feel free to submit a Pull Request.

1. Fork the repository
2. Create your feature branch (`git checkout -b feature/AmazingFeature`)
3. Commit your changes (`git commit -m 'Add some AmazingFeature'`)
4. Push to the branch (`git push origin feature/AmazingFeature`)
5. Open a Pull Request

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## Acknowledgments

- [Radarr](https://radarr.video/) - Movie management
- [Sonarr](https://sonarr.tv/) - TV show management
- [Bazarr](https://www.bazarr.media/) - Subtitle management
- [SABnzbd](https://sabnzbd.org/) - Download client
- [TMDB](https://www.themoviedb.org/) - Movie and TV database
- [Unraid](https://unraid.net/) - Server OS

---

**Note**: This app is not affiliated with any of the services it integrates with. All product names, logos, and brands are property of their respective owners.
