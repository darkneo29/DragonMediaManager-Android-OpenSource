package com.example.mediamanager.data.remote.dto.sabnzbd

import com.google.gson.annotations.SerializedName

data class VersionResponseDto(
    @SerializedName("version") val version: String?
)

data class QueueResponseDto(
    @SerializedName("queue") val queue: QueueDto?
)

data class QueueDto(
    @SerializedName("status") val status: String?,
    @SerializedName("speedlimit") val speedlimit: String?,
    @SerializedName("speedlimit_abs") val speedlimitAbs: String?,
    @SerializedName("paused") val paused: Boolean?,
    @SerializedName("noofslots_total") val noofSlotsTotal: Int?,
    @SerializedName("noofslots") val noofSlots: Int?,
    @SerializedName("limit") val limit: Int?,
    @SerializedName("start") val start: Int?,
    @SerializedName("timeleft") val timeleft: String?,
    @SerializedName("speed") val speed: String?,
    @SerializedName("kbpersec") val kbpersec: String?,
    @SerializedName("size") val size: String?,
    @SerializedName("sizeleft") val sizeleft: String?,
    @SerializedName("mb") val mb: String?,
    @SerializedName("mbleft") val mbleft: String?,
    @SerializedName("slots") val slots: List<QueueSlotDto>?
)

data class QueueSlotDto(
    @SerializedName("status") val status: String?,
    @SerializedName("index") val index: Int?,
    @SerializedName("eta") val eta: String?,
    @SerializedName("timeleft") val timeleft: String?,
    @SerializedName("avg_age") val avgAge: String?,
    @SerializedName("script") val script: String?,
    @SerializedName("filename") val filename: String?,
    @SerializedName("priority") val priority: String?,
    @SerializedName("cat") val cat: String?,
    @SerializedName("mbleft") val mbleft: String?,
    @SerializedName("mb") val mb: String?,
    @SerializedName("size") val size: String?,
    @SerializedName("sizeleft") val sizeleft: String?,
    @SerializedName("percentage") val percentage: String?,
    @SerializedName("nzo_id") val nzoId: String?
)

data class HistoryResponseDto(
    @SerializedName("history") val history: HistoryDto?
)

data class HistoryDto(
    @SerializedName("noofslots") val noofslots: Int?,
    @SerializedName("slots") val slots: List<HistorySlotDto>?
)

data class HistorySlotDto(
    @SerializedName("status") val status: String?,
    @SerializedName("nzo_id") val nzoId: String?,
    @SerializedName("name") val name: String?,
    @SerializedName("category") val category: String?,
    @SerializedName("size") val size: String?,
    @SerializedName("completed") val completed: Long?,
    @SerializedName("download_time") val downloadTime: Int?,
    @SerializedName("storage") val storage: String?,
    @SerializedName("fail_message") val failMessage: String?
)

data class ApiResultDto(
    @SerializedName("status") val status: Boolean?,
    @SerializedName("error") val error: String?
)

/**
 * `mode=warnings` response. Newer SABnzbd returns objects ({type, text, time}); older releases
 * return plain strings, so entries are decoded leniently.
 */
data class WarningsResponseDto(
    @SerializedName("warnings") val warnings: List<com.google.gson.JsonElement>?
)
