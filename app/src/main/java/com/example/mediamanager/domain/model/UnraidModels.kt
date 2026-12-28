package com.example.mediamanager.domain.model

/**
 * Domain model for Unraid system status.
 */
data class UnraidSystemInfo(
    val hostname: String,
    val version: String,
    val uptime: Long,  // seconds
    val uptimeFormatted: String,
    // CPU info
    val cpuModel: String,
    val cpuCores: Int,
    val cpuThreads: Int,
    val cpuSpeed: Double,  // GHz
    // Memory info
    val memoryTotal: Long,  // bytes
    val memoryTotalFormatted: String,
    val memoryType: String,  // e.g., "DDR4"
    val memorySpeed: Int,  // MHz
    // Motherboard info
    val motherboard: String,
    val isOnline: Boolean = true
)

/**
 * Domain model for Unraid array/storage.
 */
data class UnraidArray(
    val state: ArrayState,
    val totalCapacity: Long,  // bytes
    val usedCapacity: Long,   // bytes
    val usedPercent: Int,
    val parityStatus: String,
    val isParityValid: Boolean,
    val disks: List<UnraidDisk>
)

enum class ArrayState {
    STARTED,
    STOPPED,
    UNKNOWN
}

/**
 * Domain model for a single Unraid disk.
 */
data class UnraidDisk(
    val name: String,
    val size: Long,  // bytes
    val sizeFormatted: String,
    val temperature: Int,  // celsius
    val status: String
)

/**
 * Domain model for a Docker container.
 */
data class UnraidContainer(
    val id: String,
    val name: String,
    val image: String,
    val state: ContainerState,
    val status: String,
    val autoStart: Boolean
)

enum class ContainerState {
    RUNNING,
    STOPPED,
    PAUSED,
    RESTARTING,
    EXITED,
    UNKNOWN
}

/**
 * Combined server status for display.
 */
data class ServerStatus(
    val systemInfo: UnraidSystemInfo?,
    val array: UnraidArray?,
    val containers: List<UnraidContainer>
)
