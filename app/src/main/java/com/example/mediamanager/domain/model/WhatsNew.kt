package com.example.mediamanager.domain.model

/** Kind of change shown as the coloured overline on a Feature Log entry. */
enum class WhatsNewEntryKind(val label: String) {
    NewFeature("New"),
    Improvement("Improved"),
    Fix("Fixed")
}

data class WhatsNewEntry(
    val id: String,
    val kind: WhatsNewEntryKind,
    val title: String,
    val description: String
)

data class WhatsNewRelease(
    val id: String,
    val title: String,
    val subtitle: String,
    val entries: List<WhatsNewEntry>
)

/**
 * Static Feature Log (iOS `WhatsNewCatalog`). Keep the newest release first so Settings can
 * summarise the latest changes.
 */
object WhatsNewCatalog {
    val releases: List<WhatsNewRelease> = listOf(
        WhatsNewRelease(
            id = "android-3.1.1-public",
            title = "Version 3.1.1",
            subtitle = "Open-source release",
            entries = listOf(
                WhatsNewEntry(
                    id = "public-release-311",
                    kind = WhatsNewEntryKind.Improvement,
                    title = "GitHub releases",
                    description = "This public edition uses manual APK downloads. It does not contact a personal update server."
                )
            )
        ),
        WhatsNewRelease(
            id = "android-3.0-ios-parity",
            title = "Version 3.0",
            subtitle = "Dragon Media Manager, now matching the iOS app",
            entries = listOf(
                WhatsNewEntry(
                    id = "ios-design-30",
                    kind = WhatsNewEntryKind.Improvement,
                    title = "A Fresh iOS-Style Design",
                    description = "A purple and cyan palette, gradient-bordered cards, glowing buttons, top toasts and a new loading spinner bring the look in line with the iPhone app."
                ),
                WhatsNewEntry(
                    id = "navigation-30",
                    kind = WhatsNewEntryKind.Improvement,
                    title = "Simpler Navigation",
                    description = "Phones get Home, Discover, Movies, TV Shows and More. Downloads, Calendar, Unraid, Operations and Settings live under More, while tablets and foldables show every destination."
                ),
                WhatsNewEntry(
                    id = "home-30",
                    kind = WhatsNewEntryKind.Improvement,
                    title = "A New Home",
                    description = "Home now shows your movie and TV counts, Unraid health, active downloads, Coming Soon and Recently Added, with a two-pane layout on tablets and foldables."
                ),
                WhatsNewEntry(
                    id = "release-radar-30",
                    kind = WhatsNewEntryKind.NewFeature,
                    title = "Release Radar",
                    description = "Follow movies and shows from their detail screens and see their theatrical, digital, physical and episode dates for the next 30 days on Home, with premiere and finale labels and colour-coded filters."
                ),
                WhatsNewEntry(
                    id = "calendar-30",
                    kind = WhatsNewEntryKind.Improvement,
                    title = "Redesigned Calendar",
                    description = "A locale-aware month grid with movie and TV dots, Release Radar filters, followed-title markers and a side-by-side day list on wide screens."
                ),
                WhatsNewEntry(
                    id = "discover-search-30",
                    kind = WhatsNewEntryKind.NewFeature,
                    title = "Search Discover & Quick Add",
                    description = "Discover searches TMDB and holds the trending, popular and upcoming rows. Add anything straight from a Quick Add sheet without leaving the screen."
                ),
                WhatsNewEntry(
                    id = "add-presets-30",
                    kind = WhatsNewEntryKind.NewFeature,
                    title = "Add Defaults & Presets",
                    description = "Choose default quality, folders, monitoring and tags, then add with Download Now, Monitor Only or Add Only presets. The watch and Android Auto use the same defaults."
                ),
                WhatsNewEntry(
                    id = "library-30",
                    kind = WhatsNewEntryKind.Improvement,
                    title = "Library Grid, Filters & Bulk Actions",
                    description = "Switch between grid and list, sort and filter your library, see live download progress, and long-press to monitor, search, change quality or delete several titles at once."
                ),
                WhatsNewEntry(
                    id = "collections-30",
                    kind = WhatsNewEntryKind.NewFeature,
                    title = "Radarr Collections",
                    description = "Browse collections, see what's missing and monitor or search a whole collection from the Movies screen."
                ),
                WhatsNewEntry(
                    id = "file-management-30",
                    kind = WhatsNewEntryKind.NewFeature,
                    title = "File Management",
                    description = "Inspect movie and episode files with quality and codec details, then delete, blocklist and re-search a bad release in one guided flow."
                ),
                WhatsNewEntry(
                    id = "activity-tab-30",
                    kind = WhatsNewEntryKind.NewFeature,
                    title = "Downloads Activity & Warnings",
                    description = "Downloads gains Active, Activity, Wanted and History views, queue speed limits, Radarr and Sonarr blocklists, and a SABnzbd Warnings screen (also in Settings → Troubleshooting)."
                ),
                WhatsNewEntry(
                    id = "unraid-vms-30",
                    kind = WhatsNewEntryKind.NewFeature,
                    title = "Unraid VMs & Container Diagnostics",
                    description = "Check CPU, RAM, array and cache space at a glance. Manage VMs and Docker containers, view live stats alongside logs on wide screens, and test your API permissions in Unraid Settings."
                ),
                WhatsNewEntry(
                    id = "widget-30",
                    kind = WhatsNewEntryKind.NewFeature,
                    title = "Upcoming Releases Widget",
                    description = "Keep an eye on upcoming movies and episodes from your home screen. It refreshes after library changes and every few hours."
                ),
                WhatsNewEntry(
                    id = "shortcuts-30",
                    kind = WhatsNewEntryKind.NewFeature,
                    title = "App Shortcuts",
                    description = "Long-press the app icon to jump straight to Add Movie, Add TV Show, Downloads or Calendar."
                ),
                WhatsNewEntry(
                    id = "watch-dashboard-30",
                    kind = WhatsNewEntryKind.NewFeature,
                    title = "Watch Dashboard",
                    description = "The Wear OS app adds a Media dashboard with download controls, upcoming releases, library counts and service status alongside voice and typed search."
                ),
                WhatsNewEntry(
                    id = "encrypted-backups-30",
                    kind = WhatsNewEntryKind.NewFeature,
                    title = "Encrypted, iOS-Compatible Backups",
                    description = "Protect settings backups with a passphrase. The same .mediabackup file restores on iPhone and Android, including Unraid display preferences."
                ),
                WhatsNewEntry(
                    id = "secure-keys-30",
                    kind = WhatsNewEntryKind.Improvement,
                    title = "Secure Key Storage",
                    description = "API keys and tokens are now encrypted with a key held in the Android Keystore. Existing keys are migrated automatically."
                )
            )
        )
    )

    /** The newest release, used for summaries (e.g. in Settings → About). */
    val latest: WhatsNewRelease? get() = releases.firstOrNull()
}
