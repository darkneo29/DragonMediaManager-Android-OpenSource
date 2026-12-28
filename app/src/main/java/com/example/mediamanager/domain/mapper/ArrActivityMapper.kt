package com.example.mediamanager.domain.mapper

import com.example.mediamanager.data.remote.ArrPage
import com.example.mediamanager.data.remote.dto.ArrActivityPageDto
import com.example.mediamanager.data.remote.dto.ArrActivityRecordDto
import com.example.mediamanager.data.remote.dto.ArrQueueStatusMessageDto
import com.example.mediamanager.domain.model.ArrActivityRecord

fun ArrActivityRecordDto.toActivityRecord(service: String): ArrActivityRecord {
    fun dataString(key: String) =
        data?.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
    return ArrActivityRecord(
        id = id,
        service = service,
        sourceTitle = sourceTitle,
        date = date,
        eventType = eventType,
        indexer = indexer ?: dataString("indexer"),
        message = message?.takeIf { it.isNotBlank() } ?: dataString("message") ?: dataString("reason"),
        movieId = movieId,
        seriesId = seriesId,
        episodeId = episodeId
    )
}

fun ArrActivityPageDto.toPage(service: String): ArrPage<ArrActivityRecord> =
    ArrPage(page, pageSize, totalRecords, records.orEmpty().map { it.toActivityRecord(service) })

/** Flattens queue `statusMessages` into display lines (titles plus distinct detail lines). */
fun List<ArrQueueStatusMessageDto>?.toStatusLines(): List<String> = orEmpty().flatMap { message ->
    val title = message.title?.trim().orEmpty()
    val details = message.messages.orEmpty().map { it.trim() }.filter { it.isNotEmpty() && it != title }
    if (title.isNotEmpty()) listOf(title) + details else details
}.distinct()
