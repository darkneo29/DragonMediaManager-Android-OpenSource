package com.example.mediamanager.domain.mapper

import com.example.mediamanager.data.remote.dto.UnraidArrayDiskDto
import com.example.mediamanager.data.remote.dto.UnraidCapacityDto
import com.example.mediamanager.data.remote.dto.UnraidContainerDto
import com.example.mediamanager.data.remote.dto.UnraidContainerLogsDto
import com.example.mediamanager.data.remote.dto.UnraidContainerStatsDto
import com.example.mediamanager.data.remote.dto.UnraidDisksArrayDto
import com.example.mediamanager.data.remote.dto.UnraidHardwareResponse
import com.example.mediamanager.data.remote.dto.UnraidIdentityDto
import com.example.mediamanager.data.remote.dto.UnraidMetricsDto
import com.example.mediamanager.data.remote.dto.UnraidParityCheckDto
import com.example.mediamanager.data.remote.dto.UnraidSchemaDto
import com.example.mediamanager.data.remote.dto.UnraidVmDomainDto
import com.example.mediamanager.domain.model.UnraidArrayState
import com.example.mediamanager.domain.model.UnraidCapacity
import com.example.mediamanager.domain.model.UnraidContainerLogs
import com.example.mediamanager.domain.model.UnraidContainerState
import com.example.mediamanager.domain.model.UnraidContainerStats
import com.example.mediamanager.domain.model.UnraidCpuInfo
import com.example.mediamanager.domain.model.UnraidDiskInfo
import com.example.mediamanager.domain.model.UnraidDiskStatus
import com.example.mediamanager.domain.model.UnraidDiskType
import com.example.mediamanager.domain.model.UnraidDockerContainer
import com.example.mediamanager.domain.model.UnraidIdentity
import com.example.mediamanager.domain.model.UnraidMemoryUsage
import com.example.mediamanager.domain.model.UnraidMetrics
import com.example.mediamanager.domain.model.UnraidParityCheck
import com.example.mediamanager.domain.model.UnraidPermission
import com.example.mediamanager.domain.model.UnraidSchema
import com.example.mediamanager.domain.model.UnraidServerInfo
import com.example.mediamanager.domain.model.UnraidStorage
import com.example.mediamanager.domain.model.UnraidVm
import com.example.mediamanager.domain.model.UnraidVmState
import java.time.Instant
import kotlin.math.max
import kotlin.math.min

/** DTO -> domain transformations for the section queries (port of iOS `UnraidService` parsing helpers). */
object UnraidSectionParser {

    fun systemInfo(hardware: UnraidHardwareResponse, metrics: UnraidMetricsDto?, nowMillis: Long = System.currentTimeMillis()): UnraidServerInfo {
        val memory = metrics?.memory
        return UnraidServerInfo(
            hostname = hardware.info?.os?.hostname ?: "Unknown",
            version = hardware.vars?.version ?: "Unknown",
            uptimeSeconds = uptimeSeconds(hardware.info?.os?.uptime, nowMillis),
            cpu = UnraidCpuInfo(
                model = hardware.info?.cpu?.brand ?: hardware.info?.cpu?.model ?: "Unknown",
                cores = hardware.info?.cpu?.cores?.trim()?.toDoubleOrNull()?.toInt() ?: 0,
                usage = metrics?.cpu?.percentTotal?.let { min(100.0, max(0.0, it)) }
            ),
            memory = UnraidMemoryUsage(
                total = bytes(memory?.total) ?: 0,
                used = bytes(memory?.used) ?: 0,
                free = bytes(memory?.free) ?: 0,
                available = bytes(memory?.available),
                percentTotalFromApi = memory?.percentTotal
            )
        )
    }

    fun metrics(dto: UnraidMetricsDto?): UnraidMetrics? {
        dto ?: return null
        val memory = dto.memory?.let {
            UnraidMemoryUsage(
                total = bytes(it.total) ?: 0,
                used = bytes(it.used) ?: 0,
                free = bytes(it.free) ?: 0,
                available = bytes(it.available),
                percentTotalFromApi = it.percentTotal
            )
        }
        return UnraidMetrics(cpuPercent = dto.cpu?.percentTotal?.let { min(100.0, max(0.0, it)) }, memory = memory)
    }

    /** Uptime from an ISO-8601 boot timestamp (Unraid 7.2+), falling back to legacy text formats. */
    fun uptimeSeconds(value: String?, nowMillis: Long): Long {
        value ?: return 0
        runCatching { Instant.parse(value.trim()) }.getOrNull()?.let {
            return max(0L, (nowMillis - it.toEpochMilli()) / 1000)
        }
        value.trim().toLongOrNull()?.let { return max(0L, it) }
        val lower = value.lowercase()
        var total = 0L
        Regex("""(\d+)\s*days?""").find(lower)?.let { total += (it.groupValues[1].toLongOrNull() ?: return 0) * 86400 }
        Regex("""(\d+):(\d+):(\d+)""").find(lower)?.let { match ->
            val (h, m, s) = match.destructured
            total += (h.toLongOrNull() ?: return 0) * 3600 + (m.toLongOrNull() ?: return 0) * 60 + (s.toLongOrNull() ?: return 0)
        }
        return total
    }

    /** Compact storage query: state + capacity only (disk counts come from the disks section). */
    fun storage(state: String?, capacity: UnraidCapacityDto?): UnraidStorage =
        array(UnraidDisksArrayDto(state, capacity, emptyList(), null, null, null))

    fun array(dto: UnraidDisksArrayDto): UnraidStorage {
        val disks = buildList {
            dto.parities?.let { list -> addAll(list.map(::disk)) }
            dto.disks?.let { list -> addAll(list.map(::disk)) }
            dto.caches?.let { list -> addAll(list.map(::disk)) }
            dto.boot?.let { add(disk(it)) }
        }
        val dataDisks = disks.filter { it.type == UnraidDiskType.DATA }
        val totalBytes = dataDisks.fold(0L) { acc, d -> saturatingSum(acc, d.size) }
        val usedBytes = dataDisks.fold(0L) { acc, d -> saturatingSum(acc, d.used) }
        // The API's authoritative capacity is in kilobytes (SI): never treat disk counts as bytes.
        val apiTotal = kilobytesToBytes(dto.capacity?.kilobytes?.total)
        val apiUsed = kilobytesToBytes(dto.capacity?.kilobytes?.used)
        val apiFree = kilobytesToBytes(dto.capacity?.kilobytes?.free)
        // A total by itself is not evidence that the whole array is free. Only the
        // detailed query can fall back to individual data disks.
        val total = if (dataDisks.isEmpty() && apiUsed == null && apiFree == null) 0L else apiTotal ?: totalBytes
        val used = apiUsed ?: if (apiFree != null && total >= apiFree) total - apiFree else usedBytes
        val free = apiFree ?: max(0L, total - used)
        return UnraidStorage(
            state = UnraidArrayState.fromApi(dto.state),
            capacity = UnraidCapacity(total, used, free),
            disks = disks
        )
    }

    fun disk(dto: UnraidArrayDiskDto): UnraidDiskInfo {
        val sizeBytes = saturatingKilobytes(number(dto.size) ?: 0)
        val usedBytes = saturatingKilobytes(number(dto.fsUsed) ?: 0)
        // Filesystem capacity can differ from physical size; never infer free space or zero-fill.
        val fsTotal = number(dto.fsSize)
        val fsUsed = number(dto.fsUsed)
        val fsFree = number(dto.fsFree)
        val limit = Long.MAX_VALUE / 1000
        val filesystem = if (fsTotal != null && fsUsed != null && fsFree != null && fsTotal > 0 && fsUsed >= 0 && fsFree >= 0 &&
            fsTotal <= limit && fsUsed <= limit && fsFree <= limit
        ) {
            UnraidCapacity(fsTotal * 1000, fsUsed * 1000, fsFree * 1000).takeIf { it.isUsable }
        } else null
        return UnraidDiskInfo(
            id = dto.id ?: dto.name ?: dto.device ?: "unknown",
            name = dto.name ?: dto.device ?: "Unknown disk",
            size = sizeBytes,
            used = usedBytes,
            status = UnraidDiskStatus.fromApi(dto.status ?: "UNKNOWN"),
            temperature = dto.temp?.takeIf { it.isFinite() }?.toInt(),
            type = UnraidDiskType.fromTypeOrName(dto.type ?: dto.name ?: ""),
            device = dto.device,
            filesystemCapacity = filesystem
        )
    }

    fun container(dto: UnraidContainerDto): UnraidDockerContainer = UnraidDockerContainer(
        id = dto.id.orEmpty(),
        name = dto.names?.firstOrNull() ?: "Unknown",
        image = dto.image.orEmpty(),
        state = UnraidContainerState.fromApi(dto.state),
        status = dto.status.orEmpty(),
        autoStart = dto.autoStart ?: false
    )

    fun vm(dto: UnraidVmDomainDto): UnraidVm = UnraidVm(
        id = dto.id ?: dto.uuid ?: "unknown",
        name = dto.name ?: "Unnamed VM",
        uuid = dto.uuid ?: dto.id ?: "unknown",
        state = UnraidVmState.fromApi(dto.state)
    )

    fun parity(dto: UnraidParityCheckDto): UnraidParityCheck = UnraidParityCheck(
        status = dto.status ?: "UNKNOWN",
        date = dto.date,
        duration = dto.duration,
        speed = dto.speed,
        errors = dto.errors,
        progress = dto.progress,
        running = dto.running,
        paused = dto.paused
    )

    fun logs(dto: UnraidContainerLogsDto): UnraidContainerLogs = UnraidContainerLogs(
        containerId = dto.containerId.orEmpty(),
        lines = dto.lines.orEmpty().filterNotNull().take(200).map {
            UnraidContainerLogs.Line(it.timestamp.orEmpty(), it.message.orEmpty().take(4096))
        },
        cursor = dto.cursor
    )

    fun stats(dto: UnraidContainerStatsDto): UnraidContainerStats = UnraidContainerStats(
        id = dto.id.orEmpty(),
        cpuPercent = dto.cpuPercent ?: 0.0,
        memUsage = dto.memUsage.orEmpty(),
        memPercent = dto.memPercent ?: 0.0,
        netIO = dto.netIO.orEmpty(),
        blockIO = dto.blockIO.orEmpty()
    )

    fun schema(dto: UnraidSchemaDto?): UnraidSchema? = dto?.types?.let { types ->
        UnraidSchema(
            types.mapNotNull { type ->
                type.name?.let { name -> name to type.fields.orEmpty().mapNotNull { it.name }.toSet() }
            }.toMap()
        )
    }

    fun identity(dto: UnraidIdentityDto?): UnraidIdentity? = dto?.let {
        UnraidIdentity(
            roles = it.roles.orEmpty(),
            permissions = it.permissions?.map { p -> UnraidPermission(p.resource.orEmpty(), p.actions.orEmpty()) }
        )
    }

    /** Stream ids may be prefixed (`serverId:containerId`); compare the container part. */
    fun sameContainer(received: String, selected: String): Boolean =
        received.isNotBlank() && selected.isNotBlank() &&
            (received == selected || ((':' !in received || ':' !in selected) &&
                received.substringAfterLast(':') == selected.substringAfterLast(':')))

    private fun number(value: String?): Long? = value?.trim()?.let { it.toLongOrNull() ?: it.toDoubleOrNull()?.takeIf(Double::isFinite)?.toLong() }

    private fun bytes(value: String?): Long? = number(value)?.let { max(0L, it) }

    private fun kilobytesToBytes(value: String?): Long? {
        val kilobytes = value?.trim()?.toLongOrNull() ?: return null
        if (kilobytes < 0) return null
        return if (kilobytes > Long.MAX_VALUE / 1000) null else kilobytes * 1000
    }

    fun saturatingKilobytes(value: Long): Long {
        val v = max(0L, value)
        return if (v > Long.MAX_VALUE / 1000) Long.MAX_VALUE else v * 1000
    }

    private fun saturatingSum(a: Long, b: Long): Long {
        val r = a + b
        return if (((a xor r) and (b xor r)) < 0) Long.MAX_VALUE else r
    }
}
