package com.example.mediamanager.domain.mapper

import com.example.mediamanager.data.remote.dto.UnraidArrayDto
import com.example.mediamanager.data.remote.dto.UnraidContainerDto
import com.example.mediamanager.data.remote.dto.UnraidDiskDto
import com.example.mediamanager.data.remote.dto.UnraidInfoDto
import com.example.mediamanager.domain.model.ArrayState
import com.example.mediamanager.domain.model.ContainerState
import com.example.mediamanager.domain.model.UnraidArray
import com.example.mediamanager.domain.model.UnraidContainer
import com.example.mediamanager.domain.model.UnraidDisk
import com.example.mediamanager.domain.model.UnraidSystemInfo
import com.example.mediamanager.util.formatFileSize
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Mapper for converting Unraid DTOs to domain models.
 * Updated for Unraid 7.2+ GraphQL API schema.
 */
object UnraidMapper {

    fun UnraidInfoDto.toDomain(): UnraidSystemInfo {
        // Parse uptime from ISO 8601 timestamp to seconds since boot
        val uptimeSeconds = parseUptimeFromTimestamp(os?.uptime)

        // Calculate total memory from layout (sum of non-empty sticks)
        val memorySticks = memory?.layout?.filter { it.size != null && it.size > 0 } ?: emptyList()
        val memTotal = memorySticks.sumOf { it.size ?: 0L }

        // Get memory type and speed from first non-empty stick
        val firstStick = memorySticks.firstOrNull()
        val memType = firstStick?.type ?: "Unknown"
        val memSpeed = firstStick?.clockSpeed ?: 0

        // Extract version from release string (e.g., "7.2 x86_64" -> "7.2")
        val version = os?.release?.split(" ")?.firstOrNull() ?: "Unknown"

        // Format CPU model (shorten if too long)
        val cpuBrand = cpu?.brand ?: "Unknown CPU"
        val cpuModel = cpuBrand
            .replace("(R)", "")
            .replace("(TM)", "")
            .replace("CPU", "")
            .replace("Processor", "")
            .trim()
            .replace("  ", " ")

        // Format motherboard info
        val mbManufacturer = baseboard?.manufacturer ?: ""
        val mbModel = baseboard?.model ?: ""
        val motherboard = if (mbModel.isNotBlank()) {
            if (mbManufacturer.isNotBlank() && !mbModel.contains(mbManufacturer, ignoreCase = true)) {
                "$mbManufacturer $mbModel"
            } else {
                mbModel
            }
        } else {
            "Unknown"
        }

        return UnraidSystemInfo(
            hostname = os?.hostname ?: "Unknown",
            version = version,
            uptime = uptimeSeconds,
            uptimeFormatted = formatUptime(uptimeSeconds),
            cpuModel = cpuModel,
            cpuCores = cpu?.cores ?: 0,
            cpuThreads = cpu?.threads ?: 0,
            cpuSpeed = cpu?.speed ?: 0.0,
            memoryTotal = memTotal,
            memoryTotalFormatted = memTotal.formatFileSize(),
            memoryType = memType,
            memorySpeed = memSpeed,
            motherboard = motherboard,
            isOnline = true
        )
    }

    fun UnraidArrayDto.toDomain(): UnraidArray {
        // Parse capacity from kilobytes strings to bytes
        val totalKb = capacity?.kilobytes?.total?.toLongOrNull() ?: 0L
        val usedKb = capacity?.kilobytes?.used?.toLongOrNull() ?: 0L
        val total = totalKb * 1024L  // KB to bytes
        val used = usedKb * 1024L
        val usedPercent = if (total > 0) ((used.toDouble() / total) * 100).toInt() else 0

        // Get parity status from first parity disk
        val firstParity = parities?.firstOrNull()
        val parityStatus = firstParity?.status ?: "Unknown"

        return UnraidArray(
            state = when (state?.uppercase()) {
                "STARTED" -> ArrayState.STARTED
                "STOPPED" -> ArrayState.STOPPED
                else -> ArrayState.UNKNOWN
            },
            totalCapacity = total,
            usedCapacity = used,
            usedPercent = usedPercent,
            parityStatus = parityStatus,
            isParityValid = parityStatus.uppercase() == "DISK_OK",
            disks = disks?.map { it.toDomain() } ?: emptyList()
        )
    }

    fun UnraidDiskDto.toDomain(): UnraidDisk {
        // Disk size is in kilobytes, convert to bytes
        val sizeBytes = (size ?: 0L) * 1024L
        return UnraidDisk(
            name = name ?: "Unknown",
            size = sizeBytes,
            sizeFormatted = sizeBytes.formatFileSize(),
            temperature = temp ?: 0,
            status = status ?: "Unknown"
        )
    }

    fun UnraidContainerDto.toDomain(): UnraidContainer {
        // Extract container name from names list (remove leading slash)
        val containerName = names?.firstOrNull()?.removePrefix("/") ?: "Unknown"

        return UnraidContainer(
            id = id ?: "",
            name = containerName,
            image = image ?: "",
            state = when (state?.uppercase()) {
                "RUNNING" -> ContainerState.RUNNING
                "STOPPED" -> ContainerState.STOPPED
                "PAUSED" -> ContainerState.PAUSED
                "RESTARTING" -> ContainerState.RESTARTING
                "EXITED" -> ContainerState.EXITED
                else -> ContainerState.UNKNOWN
            },
            status = status ?: "",
            autoStart = autoStart ?: false
        )
    }

    private fun parseUptimeFromTimestamp(uptimeString: String?): Long {
        if (uptimeString == null) return 0L
        return try {
            val bootTime = Instant.parse(uptimeString)
            val now = Instant.now()
            ChronoUnit.SECONDS.between(bootTime, now)
        } catch (e: Exception) {
            0L
        }
    }

    private fun formatUptime(seconds: Long): String {
        val days = seconds / 86400
        val hours = (seconds % 86400) / 3600
        val minutes = (seconds % 3600) / 60

        return buildString {
            if (days > 0) append("${days}d ")
            if (hours > 0 || days > 0) append("${hours}h ")
            append("${minutes}m")
        }.trim()
    }

}
