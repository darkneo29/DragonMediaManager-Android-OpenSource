package com.example.mediamanager.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * GraphQL request for Unraid API.
 */
data class GraphQLRequest(
    val query: String,
    val variables: Map<String, Any>? = null
)

/**
 * GraphQL response wrapper.
 */
data class GraphQLResponse<T>(
    val data: T?,
    val errors: List<GraphQLError>?
)

data class GraphQLError(
    val message: String,
    val locations: List<GraphQLLocation>?,
    val path: List<String>?
)

data class GraphQLLocation(
    val line: Int,
    val column: Int
)

/**
 * Unraid system info response for Unraid 7.2+.
 */
data class UnraidSystemInfoData(
    val info: UnraidInfoDto?
)

data class UnraidInfoDto(
    @SerializedName("os") val os: UnraidOsDto?,
    @SerializedName("cpu") val cpu: UnraidCpuDto?,
    @SerializedName("memory") val memory: UnraidMemoryDto?,
    @SerializedName("baseboard") val baseboard: UnraidBaseboardDto?
)

data class UnraidOsDto(
    @SerializedName("hostname") val hostname: String?,
    @SerializedName("platform") val platform: String?,
    @SerializedName("distro") val distro: String?,
    @SerializedName("release") val release: String?,  // Contains version e.g. "7.2 x86_64"
    @SerializedName("uptime") val uptime: String?     // ISO 8601 timestamp
)

data class UnraidCpuDto(
    @SerializedName("manufacturer") val manufacturer: String?,
    @SerializedName("brand") val brand: String?,
    @SerializedName("cores") val cores: Int?,
    @SerializedName("threads") val threads: Int?,
    @SerializedName("speed") val speed: Double?  // GHz
)

data class UnraidBaseboardDto(
    @SerializedName("manufacturer") val manufacturer: String?,
    @SerializedName("model") val model: String?
)

data class UnraidMemoryDto(
    @SerializedName("layout") val layout: List<UnraidMemoryLayoutDto>?
)

data class UnraidMemoryLayoutDto(
    @SerializedName("size") val size: Long?,        // bytes
    @SerializedName("type") val type: String?,      // DDR4, Empty, etc.
    @SerializedName("clockSpeed") val clockSpeed: Int?
)

/**
 * Unraid array/storage response for Unraid 7.2+.
 */
data class UnraidArrayData(
    val array: UnraidArrayDto?
)

data class UnraidArrayDto(
    @SerializedName("state") val state: String?,  // STARTED, STOPPED, etc.
    @SerializedName("capacity") val capacity: UnraidCapacityDto?,
    @SerializedName("parities") val parities: List<UnraidParityDto>?,
    @SerializedName("disks") val disks: List<UnraidDiskDto>?
)

data class UnraidCapacityDto(
    @SerializedName("kilobytes") val kilobytes: UnraidCapacityKilobytesDto?
)

data class UnraidCapacityKilobytesDto(
    @SerializedName("total") val total: String?,  // KB as string
    @SerializedName("used") val used: String?,    // KB as string
    @SerializedName("free") val free: String?     // KB as string
)

data class UnraidParityDto(
    @SerializedName("name") val name: String?,
    @SerializedName("size") val size: Long?,      // kilobytes
    @SerializedName("status") val status: String? // DISK_OK, etc.
)

data class UnraidDiskDto(
    @SerializedName("name") val name: String?,
    @SerializedName("device") val device: String?,
    @SerializedName("size") val size: Long?,  // kilobytes
    @SerializedName("temp") val temp: Int?,   // celsius
    @SerializedName("status") val status: String?
)

/**
 * Unraid Docker containers response.
 */
data class UnraidDockerData(
    val docker: UnraidDockerDto?
)

data class UnraidDockerDto(
    @SerializedName("containers") val containers: List<UnraidContainerDto>?
)

data class UnraidContainerDto(
    @SerializedName("id") val id: String?,
    @SerializedName("names") val names: List<String>?,  // Container names as array
    @SerializedName("image") val image: String?,
    @SerializedName("state") val state: String?,  // RUNNING, EXITED, etc.
    @SerializedName("status") val status: String?,
    @SerializedName("autoStart") val autoStart: Boolean?
)

/**
 * Unraid Docker mutation response for Unraid 7.2+.
 * Mutations return the container with updated state.
 */
data class UnraidDockerMutationData(
    val docker: UnraidDockerMutationDto?
)

data class UnraidDockerMutationDto(
    @SerializedName("start") val start: UnraidContainerDto?,
    @SerializedName("stop") val stop: UnraidContainerDto?
)

// MARK: - Section queries (ported from iOS UnraidSections.swift)
// BigInt/Int fields are read as String? (Gson accepts JSON numbers for String fields) and parsed leniently.

data class UnraidHardwareResponse(
    @SerializedName("vars") val vars: UnraidVarsDto?,
    @SerializedName("info") val info: UnraidHardwareInfoDto?
)

data class UnraidVarsDto(@SerializedName("version") val version: String?)

data class UnraidHardwareInfoDto(
    @SerializedName("os") val os: UnraidHardwareOsDto?,
    @SerializedName("cpu") val cpu: UnraidHardwareCpuDto?
)

data class UnraidHardwareOsDto(
    @SerializedName("hostname") val hostname: String?,
    @SerializedName("uptime") val uptime: String?
)

data class UnraidHardwareCpuDto(
    @SerializedName("brand") val brand: String?,
    @SerializedName("model") val model: String?,
    @SerializedName("cores") val cores: String?
)

data class UnraidMetricsResponse(@SerializedName("metrics") val metrics: UnraidMetricsDto?)

data class UnraidMetricsDto(
    @SerializedName("cpu") val cpu: UnraidCpuUtilizationDto?,
    @SerializedName("memory") val memory: UnraidMemoryUtilizationDto?
)

data class UnraidCpuUtilizationDto(@SerializedName("percentTotal") val percentTotal: Double?)

data class UnraidMemoryUtilizationDto(
    @SerializedName("total") val total: String?,
    @SerializedName("used") val used: String?,
    @SerializedName("free") val free: String?,
    @SerializedName("available") val available: String?,
    @SerializedName("percentTotal") val percentTotal: Double?
)

data class UnraidStorageResponse(@SerializedName("array") val array: UnraidStorageArrayDto?)

data class UnraidStorageArrayDto(
    @SerializedName("state") val state: String?,
    @SerializedName("capacity") val capacity: UnraidCapacityDto?
)

data class UnraidDisksResponse(@SerializedName("array") val array: UnraidDisksArrayDto?)

data class UnraidDisksArrayDto(
    @SerializedName("state") val state: String?,
    @SerializedName("capacity") val capacity: UnraidCapacityDto?,
    @SerializedName("disks") val disks: List<UnraidArrayDiskDto>?,
    @SerializedName("caches") val caches: List<UnraidArrayDiskDto>?,
    @SerializedName("parities") val parities: List<UnraidArrayDiskDto>?,
    @SerializedName("boot") val boot: UnraidArrayDiskDto?
)

data class UnraidArrayDiskDto(
    @SerializedName("id") val id: String?,
    @SerializedName("name") val name: String?,
    @SerializedName("size") val size: String?,
    @SerializedName("fsSize") val fsSize: String?,
    @SerializedName("fsUsed") val fsUsed: String?,
    @SerializedName("fsFree") val fsFree: String?,
    @SerializedName("status") val status: String?,
    @SerializedName("temp") val temp: Double?,
    @SerializedName("type") val type: String?,
    @SerializedName("device") val device: String?
)

data class UnraidContainerSummaryResponse(@SerializedName("docker") val docker: UnraidContainerSummaryDocker?)

data class UnraidContainerSummaryDocker(@SerializedName("containers") val containers: List<UnraidContainerSummaryDto>?)

data class UnraidContainerSummaryDto(
    @SerializedName("id") val id: String?,
    @SerializedName("state") val state: String?
)

data class UnraidVmsResponse(@SerializedName("vms") val vms: UnraidVmsDto?)

data class UnraidVmsDto(@SerializedName("domains") val domains: List<UnraidVmDomainDto>?)

data class UnraidVmDomainDto(
    @SerializedName("id") val id: String?,
    @SerializedName("name") val name: String?,
    @SerializedName("uuid") val uuid: String?,
    @SerializedName("state") val state: String?
)

data class UnraidSchemaResponse(@SerializedName("__schema") val schema: UnraidSchemaDto?)

data class UnraidSchemaDto(@SerializedName("types") val types: List<UnraidSchemaTypeDto>?)

data class UnraidSchemaTypeDto(
    @SerializedName("name") val name: String?,
    @SerializedName("fields") val fields: List<UnraidSchemaFieldDto>?
)

data class UnraidSchemaFieldDto(@SerializedName("name") val name: String?)

data class UnraidPermissionsResponse(@SerializedName("me") val me: UnraidIdentityDto?)

data class UnraidIdentityDto(
    @SerializedName("roles") val roles: List<String>?,
    @SerializedName("permissions") val permissions: List<UnraidPermissionDto>?
)

data class UnraidPermissionDto(
    @SerializedName("resource") val resource: String?,
    @SerializedName("actions") val actions: List<String>?
)

data class UnraidApiVersionResponse(@SerializedName("info") val info: UnraidApiVersionInfoDto?)

data class UnraidApiVersionInfoDto(@SerializedName("versions") val versions: UnraidVersionsDto?)

data class UnraidVersionsDto(@SerializedName("core") val core: UnraidCoreVersionsDto?)

data class UnraidCoreVersionsDto(@SerializedName("api") val api: String?)

data class UnraidParityResponse(@SerializedName("array") val array: UnraidParityArrayDto?)

data class UnraidParityArrayDto(@SerializedName("parityCheckStatus") val parityCheckStatus: UnraidParityCheckDto?)

data class UnraidParityCheckDto(
    @SerializedName("status") val status: String?,
    @SerializedName("date") val date: String?,
    @SerializedName("duration") val duration: Int?,
    @SerializedName("speed") val speed: String?,
    @SerializedName("errors") val errors: Int?,
    @SerializedName("progress") val progress: Int?,
    @SerializedName("running") val running: Boolean?,
    @SerializedName("paused") val paused: Boolean?
)

data class UnraidLogsResponse(@SerializedName("docker") val docker: UnraidLogsDocker?)

data class UnraidLogsDocker(@SerializedName("logs") val logs: UnraidContainerLogsDto?)

data class UnraidContainerLogsDto(
    @SerializedName("containerId") val containerId: String?,
    @SerializedName("lines") val lines: List<UnraidLogLineDto>?,
    @SerializedName("cursor") val cursor: String?
)

data class UnraidLogLineDto(
    @SerializedName("timestamp") val timestamp: String?,
    @SerializedName("message") val message: String?
)

data class UnraidStatsResponse(@SerializedName("dockerContainerStats") val dockerContainerStats: UnraidContainerStatsDto?)

data class UnraidContainerStatsDto(
    @SerializedName("id") val id: String?,
    @SerializedName("cpuPercent") val cpuPercent: Double?,
    @SerializedName("memUsage") val memUsage: String?,
    @SerializedName("memPercent") val memPercent: Double?,
    @SerializedName("netIO") val netIO: String?,
    @SerializedName("blockIO") val blockIO: String?
)

data class UnraidVmActionResponse(@SerializedName("vm") val vm: UnraidVmActionResultDto?)

data class UnraidVmActionResultDto(@SerializedName("result") val result: Boolean?)

data class UnraidDockerActionResponse(@SerializedName("docker") val docker: UnraidDockerActionResultDto?)

data class UnraidDockerActionResultDto(@SerializedName("result") val result: UnraidContainerDto?)
