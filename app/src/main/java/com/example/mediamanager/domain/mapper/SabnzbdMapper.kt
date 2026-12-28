package com.example.mediamanager.domain.mapper

import com.example.mediamanager.data.remote.dto.sabnzbd.HistorySlotDto
import com.example.mediamanager.data.remote.dto.sabnzbd.QueueDto
import com.example.mediamanager.data.remote.dto.sabnzbd.QueueSlotDto
import com.example.mediamanager.data.remote.dto.sabnzbd.WarningsResponseDto
import com.example.mediamanager.domain.model.SabWarning
import com.example.mediamanager.domain.model.Download
import com.example.mediamanager.domain.model.DownloadStatus
import com.example.mediamanager.domain.model.HistoryItem
import com.example.mediamanager.domain.model.QueueStatus

fun QueueDto.toDomain(): QueueStatus {
    return QueueStatus(
        isPaused = paused ?: false,
        speed = speed ?: "0 B/s",
        sizeLeft = sizeleft ?: "0 B",
        timeLeft = timeleft ?: "0:00:00",
        downloads = slots?.map { it.toDomain() } ?: emptyList(),
        speedBytesPerSec = parseSabNumber(kbpersec).let { kb -> if (kb > 0) (kb * 1024).toLong() else 0L }
    )
}

fun QueueSlotDto.toDomain(): Download {
    val progressPercent = percentage?.toFloatOrNull() ?: 0f

    return Download(
        id = nzoId ?: "",
        name = filename ?: "Unknown",
        status = DownloadStatus.fromString(status),
        progress = progressPercent / 100f,
        size = size ?: "0 B",
        sizeLeft = sizeleft ?: "0 B",
        eta = eta ?: "Unknown",
        speed = "", // Speed is on queue level, not individual download
        category = cat ?: "",
        timeLeft = timeleft.orEmpty(),
        totalMb = parseSabNumber(mb),
        leftMb = parseSabNumber(mbleft)
    )
}

fun HistorySlotDto.toDomain(): HistoryItem {
    return HistoryItem(
        id = nzoId ?: "",
        name = name ?: "Unknown",
        status = status ?: "Unknown",
        size = size ?: "0 B",
        completedTimestamp = completed ?: 0L,
        downloadTime = downloadTime ?: 0,
        category = category ?: "",
        failMessage = failMessage?.takeIf { it.isNotBlank() }
    )
}

/** SABnzbd numbers arrive as strings that may include thousands separators or a percent sign. */
internal fun parseSabNumber(value: String?): Double {
    val normalized = value?.replace(",", "")?.replace("%", "")?.trim().orEmpty()
    return normalized.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: 0.0
}

/** Decodes `mode=warnings` entries: objects ({type, text, time}) or legacy plain strings. */
fun WarningsResponseDto.toDomain(): List<SabWarning> = warnings.orEmpty().mapNotNull { element ->
    when {
        element.isJsonObject -> {
            val obj = element.asJsonObject
            fun str(key: String) = obj.get(key)?.takeIf { it.isJsonPrimitive }?.asString
            val text = str("text")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            SabWarning(
                type = str("type")?.takeIf { it.isNotBlank() } ?: "WARNING",
                text = text,
                time = str("time")?.toDoubleOrNull()?.toLong() ?: 0L
            )
        }
        element.isJsonPrimitive -> element.asString.takeIf { it.isNotBlank() }
            ?.let { SabWarning(type = "WARNING", text = it, time = 0L) }
        else -> null
    }
}
