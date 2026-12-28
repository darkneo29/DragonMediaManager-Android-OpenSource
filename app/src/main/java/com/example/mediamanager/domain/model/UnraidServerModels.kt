package com.example.mediamanager.domain.model

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

// Rich Unraid models used by the Server screen and the server health widget.
// Ported from the iOS app's Models/Unraid.swift and Models/UnraidIntegration.swift.

// MARK: - Formatting helpers

object ServerMetric {
    fun percentage(value: Double): Double = if (value.isFinite()) min(100.0, max(0.0, value)) else 0.0

    fun temperatureText(celsius: Double, fahrenheit: Boolean = false): String {
        val value = if (fahrenheit) celsius * 9 / 5 + 32 else celsius
        if (!value.isFinite()) return "Unavailable"
        return "${value.toLong()}°${if (fahrenheit) "F" else "C"}"
    }

    /** Binary storage size limited to GB/TB units (iOS `ByteCountFormatter` with [.useTB, .useGB]). */
    fun storageBytes(bytes: Long): String {
        val gb = max(0L, bytes) / (1024.0 * 1024.0 * 1024.0)
        // Match the binary GB/TB readings in the iOS inventory, including small free-space values.
        val formatter = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }
        return if (gb >= 1024) "${formatter.format(gb / 1024)} TB" else "${formatter.format(gb)} GB"
    }

    /** Binary memory size with adaptive units (iOS `.memory` count style). */
    fun memoryBytes(bytes: Long): String {
        if (bytes <= 0) return "0 KB"
        val units = listOf("bytes", "KB", "MB", "GB", "TB", "PB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        return if (unit == 0) "$bytes bytes" else formatUnit(value, units[unit])
    }

    private fun formatUnit(value: Double, unit: String): String =
        if (value >= 100 || value == Math.floor(value)) "${value.toLong()} $unit"
        else String.format(Locale.getDefault(), "%.1f %s", value, unit)
}

// MARK: - System

data class UnraidCpuInfo(
    val model: String,
    val cores: Int,
    /** Percentage 0-100; null when metrics are unavailable. */
    val usage: Double?,
    /** Celsius. */
    val temperature: Double? = null
)

data class UnraidMemoryUsage(
    val total: Long,
    val used: Long,
    val free: Long,
    val available: Long? = null,
    val percentTotalFromApi: Double? = null
) {
    /** Prefers the API percentage, then (total - available) / total, then used / total. */
    val usagePercentage: Double
        get() {
            percentTotalFromApi?.let { return min(100.0, max(0.0, it)) }
            if (available != null && total > 0) {
                return (total - min(total, max(0L, available))).toDouble() / total * 100
            }
            if (total <= 0) return 0.0
            return min(100.0, max(0.0, used.toDouble() / total * 100))
        }
}

data class UnraidServerInfo(
    val hostname: String,
    val version: String,
    val uptimeSeconds: Long,
    val cpu: UnraidCpuInfo,
    val memory: UnraidMemoryUsage
) {
    val formattedUptime: String
        get() {
            val days = uptimeSeconds / 86400
            val hours = (uptimeSeconds % 86400) / 3600
            val minutes = (uptimeSeconds % 3600) / 60
            return when {
                days > 0 -> "${days}d ${hours}h"
                hours > 0 -> "${hours}h ${minutes}m"
                else -> "${minutes}m"
            }
        }
}

data class UnraidMetrics(
    val cpuPercent: Double?,
    val memory: UnraidMemoryUsage?
)

// MARK: - Array & Disks

enum class UnraidArrayState(val apiValue: String, val displayName: String) {
    STARTED("STARTED", "Started"),
    STOPPED("STOPPED", "Stopped"),
    STARTING("STARTING", "Starting"),
    STOPPING("STOPPING", "Stopping"),
    NEW_ARRAY("NEW_ARRAY", "New Array"),
    UNKNOWN("UNKNOWN", "Unknown");

    val isOnline: Boolean get() = this == STARTED

    companion object {
        fun fromApi(value: String?): UnraidArrayState =
            entries.firstOrNull { it.apiValue == value } ?: UNKNOWN
    }
}

enum class StorageWarningLevel { LOW, CRITICAL }

data class UnraidCapacity(val total: Long, val used: Long, val free: Long) {
    val usagePercentage: Double
        get() = if (total <= 0) 0.0 else min(100.0, max(0.0, used.toDouble() / total * 100))

    /** Rejects unavailable or inconsistent readings instead of showing a healthy empty disk. */
    val isUsable: Boolean
        get() = total > 0 && used >= 0 && free >= 0 && used <= total && free <= total && used <= total - free

    /** Critical at 5% free (or the threshold if lower), low at or below [threshold]% free. */
    fun warningLevel(threshold: Int, current: Boolean = true): StorageWarningLevel? {
        if (!current || !isUsable || threshold <= 0) return null
        val remaining = free.toDouble() / total * 100
        if (remaining <= min(5.0, threshold.toDouble())) return StorageWarningLevel.CRITICAL
        if (remaining <= threshold) return StorageWarningLevel.LOW
        return null
    }

    val formattedTotal: String get() = ServerMetric.storageBytes(total)
    val formattedUsed: String get() = ServerMetric.storageBytes(used)
    val formattedFree: String get() = ServerMetric.storageBytes(free)
}

enum class UnraidDiskStatus(val displayName: String) {
    HEALTHY("Healthy"),
    WARNING("Warning"),
    ERROR("Error"),
    SPUN_DOWN("Spun Down"),
    DISABLED("Disabled"),
    MISSING("Not Present"),
    UNKNOWN("Unknown");

    val isHealthy: Boolean get() = this == HEALTHY || this == SPUN_DOWN

    companion object {
        fun fromApi(value: String?): UnraidDiskStatus = when (value?.uppercase()) {
            "DISK_OK" -> HEALTHY
            "DISK_WARN", "DISK_NEW" -> WARNING
            "DISK_ERROR", "DISK_INVALID", "DISK_WRONG" -> ERROR
            "DISK_SPUN_DOWN" -> SPUN_DOWN
            "DISK_DISABLED", "DISK_DSBL", "DISK_NP_DSBL", "DISK_DSBL_NEW" -> DISABLED
            "DISK_NP", "DISK_NP_MISSING" -> MISSING
            else -> UNKNOWN
        }
    }
}

enum class UnraidDiskType {
    PARITY, DATA, CACHE, FLASH, UNKNOWN;

    companion object {
        fun fromTypeOrName(value: String): UnraidDiskType {
            val lower = value.lowercase()
            return when {
                lower.contains("parity") -> PARITY
                lower.contains("cache") -> CACHE
                lower.contains("flash") || lower.contains("boot") -> FLASH
                else -> DATA
            }
        }
    }
}

enum class DiskTemperatureLevel { COOL, NORMAL, WARM, HOT, UNKNOWN }

data class UnraidDiskInfo(
    val id: String,
    val name: String,
    val size: Long,
    val used: Long,
    val status: UnraidDiskStatus,
    val temperature: Int?,
    val type: UnraidDiskType,
    val device: String? = null,
    val filesystemCapacity: UnraidCapacity? = null
) {
    val formattedSize: String get() = ServerMetric.storageBytes(size)

    val temperatureLevel: DiskTemperatureLevel
        get() {
            val temp = temperature ?: return DiskTemperatureLevel.UNKNOWN
            return when {
                temp < 35 -> DiskTemperatureLevel.COOL
                temp < 45 -> DiskTemperatureLevel.NORMAL
                temp < 55 -> DiskTemperatureLevel.WARM
                else -> DiskTemperatureLevel.HOT
            }
        }
}

data class UnraidStorage(
    val state: UnraidArrayState,
    val capacity: UnraidCapacity,
    val disks: List<UnraidDiskInfo> = emptyList()
)

data class UnraidParityCheck(
    val status: String,
    val date: String?,
    val duration: Int?,
    val speed: String?,
    val errors: Int?,
    val progress: Int?,
    val running: Boolean?,
    val paused: Boolean?
) {
    val displayStatus: String
        get() = status.replace("_", " ").lowercase().split(" ")
            .joinToString(" ") { word -> word.replaceFirstChar { it.titlecase(Locale.getDefault()) } }
}

// MARK: - Docker

enum class UnraidContainerState(val displayName: String) {
    RUNNING("Running"),
    STOPPED("Stopped"),
    PAUSED("Paused"),
    RESTARTING("Restarting"),
    EXITED("Exited"),
    CREATED("Created"),
    DEAD("Dead"),
    UNKNOWN("Unknown");

    val isRunning: Boolean get() = this == RUNNING

    companion object {
        fun fromApi(value: String?): UnraidContainerState =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: UNKNOWN
    }
}

/** Icon categories matched by container name (mirrors iOS `containerIcon`). */
enum class ContainerIconKind { MOVIES, TV, DOWNLOADS, PLAYER, MUSIC, BOOKS, SEARCH, SUBTITLES, REQUESTS, STATS, NETWORK, DATABASE, CACHE, GENERIC }

data class UnraidDockerContainer(
    val id: String,
    val name: String,
    val image: String,
    val state: UnraidContainerState,
    val status: String,
    val autoStart: Boolean,
    val memoryUsage: Long? = null
) {
    val displayName: String get() = name.removePrefix("/")

    val formattedMemory: String? get() = memoryUsage?.let { ServerMetric.memoryBytes(it) }

    val isMediaStack: Boolean
        get() {
            val lower = displayName.lowercase()
            return MEDIA_CONTAINER_NAMES.any { lower.contains(it) }
        }

    val iconKind: ContainerIconKind
        get() {
            val lower = displayName.lowercase()
            return CONTAINER_ICONS.firstOrNull { (keywords, _) -> keywords.any { lower.contains(it) } }?.second
                ?: ContainerIconKind.GENERIC
        }

    companion object {
        val MEDIA_CONTAINER_NAMES = setOf(
            "radarr", "sonarr", "sabnzbd", "nzbget", "plex", "jellyfin", "emby",
            "lidarr", "readarr", "prowlarr", "bazarr", "overseerr", "tautulli", "ombi"
        )

        private val CONTAINER_ICONS: List<Pair<List<String>, ContainerIconKind>> = listOf(
            listOf("radarr") to ContainerIconKind.MOVIES,
            listOf("sonarr") to ContainerIconKind.TV,
            listOf("sabnzbd", "nzbget") to ContainerIconKind.DOWNLOADS,
            listOf("plex", "jellyfin", "emby") to ContainerIconKind.PLAYER,
            listOf("lidarr") to ContainerIconKind.MUSIC,
            listOf("readarr") to ContainerIconKind.BOOKS,
            listOf("prowlarr") to ContainerIconKind.SEARCH,
            listOf("bazarr") to ContainerIconKind.SUBTITLES,
            listOf("overseerr", "ombi") to ContainerIconKind.REQUESTS,
            listOf("tautulli") to ContainerIconKind.STATS,
            listOf("nginx", "traefik") to ContainerIconKind.NETWORK,
            listOf("postgres", "mysql", "mariadb") to ContainerIconKind.DATABASE,
            listOf("redis") to ContainerIconKind.CACHE
        )
    }
}

data class UnraidContainerSummary(val id: String, val state: UnraidContainerState)

data class UnraidContainerLogs(
    val containerId: String,
    val lines: List<Line>,
    val cursor: String?
) {
    data class Line(val timestamp: String, val message: String)
}

data class UnraidContainerStats(
    val id: String,
    val cpuPercent: Double,
    val memUsage: String,
    val memPercent: Double,
    val netIO: String,
    val blockIO: String
)

// MARK: - Virtual machines

enum class UnraidVmState(val apiValue: String, val displayName: String) {
    RUNNING("RUNNING", "Running"),
    STOPPED("SHUTOFF", "Stopped"),
    SHUTTING_DOWN("SHUTDOWN", "Shutting down"),
    PAUSED("PAUSED", "Paused"),
    SUSPENDED("PMSUSPENDED", "Suspended"),
    IDLE("IDLE", "Idle"),
    CRASHED("CRASHED", "Crashed"),
    UNKNOWN("UNKNOWN", "Unknown");

    val isRunning: Boolean get() = this == RUNNING
    val canForceStop: Boolean get() = this == RUNNING || this == PAUSED || this == SUSPENDED || this == SHUTTING_DOWN || this == IDLE

    companion object {
        fun fromApi(value: String?): UnraidVmState =
            entries.firstOrNull { it.apiValue == value?.uppercase() } ?: UNKNOWN
    }
}

enum class VmIconKind { HOME, DESKTOP, TERMINAL, LAPTOP, NETWORK, SHIELD, CLOUD, GAME, GENERIC }

data class UnraidVm(
    val id: String,
    val name: String,
    val uuid: String,
    val state: UnraidVmState
) {
    val iconKind: VmIconKind
        get() {
            val lower = name.lowercase()
            return VM_ICONS.firstOrNull { (keywords, _) -> keywords.any { lower.contains(it) } }?.second
                ?: VmIconKind.GENERIC
        }

    private companion object {
        val VM_ICONS: List<Pair<List<String>, VmIconKind>> = listOf(
            listOf("hassio", "home assistant", "hass") to VmIconKind.HOME,
            listOf("windows", "win10", "win11") to VmIconKind.DESKTOP,
            listOf("ubuntu", "debian", "linux", "fedora", "centos") to VmIconKind.TERMINAL,
            listOf("macos", "mac os", "hackintosh") to VmIconKind.LAPTOP,
            listOf("pfsense", "opnsense", "router") to VmIconKind.NETWORK,
            listOf("pihole", "adguard") to VmIconKind.SHIELD,
            listOf("nextcloud", "cloud") to VmIconKind.CLOUD,
            listOf("minecraft", "game") to VmIconKind.GAME
        )
    }
}

/** GraphQL field names on `VmMutations`. */
enum class UnraidVmAction(val field: String, val verb: String) {
    START("start", "started"),
    STOP("stop", "stopped"),
    FORCE_STOP("forceStop", "force stopped"),
    REBOOT("reboot", "restarted"),
    PAUSE("pause", "paused"),
    RESUME("resume", "resumed")
}

sealed interface UnraidVmCommandResult {
    data object Verified : UnraidVmCommandResult
    data class Unverified(val message: String) : UnraidVmCommandResult
}

/** A running sample alone cannot prove that a reboot happened. */
class UnraidVmVerification(val action: UnraidVmAction) {
    var sawRebootTransition: Boolean = false
        private set

    fun observe(state: UnraidVmState): Boolean = when (action) {
        UnraidVmAction.STOP, UnraidVmAction.FORCE_STOP -> state == UnraidVmState.STOPPED
        UnraidVmAction.PAUSE -> state == UnraidVmState.PAUSED
        UnraidVmAction.START, UnraidVmAction.RESUME -> state == UnraidVmState.RUNNING
        UnraidVmAction.REBOOT -> {
            if (state == UnraidVmState.SHUTTING_DOWN || state == UnraidVmState.STOPPED) sawRebootTransition = true
            sawRebootTransition && state == UnraidVmState.RUNNING
        }
    }
}

// MARK: - Sections

/** A failed section may retain its last value, but never loses the failure or its age. */
data class UnraidSection<out T>(
    val value: T? = null,
    /** Epoch millis of the last successful read. */
    val updatedAt: Long? = null,
    val error: String? = null,
    val connectionUnavailable: Boolean = false
) {
    val isStale: Boolean get() = value != null && error != null

    fun <R> map(transform: (T) -> R): UnraidSection<R> =
        UnraidSection(value?.let(transform), updatedAt, error, connectionUnavailable)

    fun <R> mapNotNull(transform: (T) -> R?): UnraidSection<R> =
        UnraidSection(value?.let(transform), updatedAt, error, connectionUnavailable)

    companion object {
        fun <T> unavailable(message: String): UnraidSection<T> = UnraidSection(error = message)
    }
}

data class UnraidOverview(
    val system: UnraidSection<UnraidServerInfo>,
    val metrics: UnraidSection<UnraidMetrics>,
    val storage: UnraidSection<UnraidStorage>,
    val containers: UnraidSection<List<UnraidContainerSummary>>
) {
    val connectionUnavailable: Boolean
        get() = system.connectionUnavailable || metrics.connectionUnavailable ||
            storage.connectionUnavailable || containers.connectionUnavailable

    val errors: List<String>
        get() = listOf(
            "System" to system.error,
            "Metrics" to metrics.error,
            "Storage" to storage.error,
            "Containers" to containers.error
        ).mapNotNull { (name, error) -> error?.let { "$name: $it" } }
}

// MARK: - Capabilities

data class UnraidPermission(val resource: String, val actions: List<String>)

data class UnraidIdentity(val roles: List<String>, val permissions: List<UnraidPermission>?)

/** Schema type name -> field names. */
data class UnraidSchema(val types: Map<String, Set<String>>) {
    fun supports(type: String, field: String): Boolean = types[type]?.contains(field) == true
}

enum class UnraidAccess {
    ALLOWED, DENIED, UNSUPPORTED, UNKNOWN;

    val permitsAttempt: Boolean get() = this == ALLOWED || this == UNKNOWN

    val explanation: String?
        get() = when (this) {
            ALLOWED -> null
            DENIED -> "The API key does not grant access. Update its permissions in Unraid settings."
            UNSUPPORTED -> "This API version does not support this feature."
            UNKNOWN -> "Access could not be verified. The server will check each request."
        }

    val label: String
        get() = when (this) {
            ALLOWED -> "Allowed"
            DENIED -> "Read only / permission required"
            UNSUPPORTED -> "Not supported"
            UNKNOWN -> "Not verified"
        }
}

data class UnraidCapabilities(
    val schema: UnraidSchema? = null,
    val identity: UnraidIdentity? = null,
    val apiVersion: String? = null,
    val issues: List<String> = emptyList()
) {
    fun access(resource: String, action: String = "READ_ANY", type: String, field: String): UnraidAccess {
        if (schema != null && !schema.supports(type, field)) return UnraidAccess.UNSUPPORTED
        val identity = identity ?: return UnraidAccess.UNKNOWN
        if ("ADMIN" in identity.roles) return UnraidAccess.ALLOWED
        if (identity.permissions?.any { it.resource == resource && action in it.actions } == true) return UnraidAccess.ALLOWED
        if (action == "READ_ANY" && "VIEWER" in identity.roles) return UnraidAccess.ALLOWED
        // Unknown/custom inherited roles must not be treated as an authoritative denial.
        if (identity.roles.any { it != "VIEWER" && it != "GUEST" }) return UnraidAccess.UNKNOWN
        return if (identity.permissions == null) UnraidAccess.UNKNOWN else UnraidAccess.DENIED
    }

    fun dockerAction(action: String): UnraidAccess {
        val native = access("DOCKER", "UPDATE_ANY", "DockerMutations", action)
        if (action == "restart" && native == UnraidAccess.UNSUPPORTED) {
            val start = dockerAction("start")
            val stop = dockerAction("stop")
            return when {
                start == UnraidAccess.ALLOWED && stop == UnraidAccess.ALLOWED -> UnraidAccess.ALLOWED
                start == UnraidAccess.DENIED || stop == UnraidAccess.DENIED -> UnraidAccess.DENIED
                start == UnraidAccess.UNSUPPORTED || stop == UnraidAccess.UNSUPPORTED -> UnraidAccess.UNSUPPORTED
                else -> UnraidAccess.UNKNOWN
            }
        }
        return native
    }

    fun vmAction(action: String): UnraidAccess = access("VMS", "UPDATE_ANY", "VmMutations", action)
}

data class UnraidDetailSnapshot(
    val overview: UnraidOverview,
    val disks: UnraidSection<UnraidStorage>,
    val containers: UnraidSection<List<UnraidDockerContainer>>,
    val vms: UnraidSection<List<UnraidVm>>,
    val parity: UnraidSection<UnraidParityCheck>,
    val capabilities: UnraidCapabilities
)

/** Result of a successful connection test. */
data class UnraidConnectionInfo(
    val hostname: String,
    val version: String,
    val capabilities: UnraidCapabilities? = null
)
