package com.example.mediamanager.util

import java.text.DecimalFormat
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

fun String.ensureTrailingSlash(): String {
    return if (endsWith("/")) this else "$this/"
}

fun String.removeTrailingSlash(): String {
    return if (endsWith("/")) dropLast(1) else this
}

fun Long.formatFileSize(): String {
    if (this <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB", "EB")
    val digitGroups = (Math.log10(this.toDouble()) / Math.log10(1024.0))
        .toInt()
        .coerceIn(0, units.lastIndex)
    val size = this / Math.pow(1024.0, digitGroups.toDouble())
    return DecimalFormat("#,##0.##").format(size) + " " + units[digitGroups]
}

fun Int.formatEpisodeCount(total: Int): String {
    return "$this/$total"
}

fun Double.formatPercentage(): String {
    return DecimalFormat("#.#").format(this) + "%"
}

fun String?.orEmpty(default: String = ""): String {
    return this ?: default
}

fun String?.formatReleaseDate(): String? {
    val value = this?.trim().orEmpty()
    if (value.isBlank()) return null

    val date = parseReleaseDate(value) ?: return value.take(10)
    return date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
}

private fun parseReleaseDate(value: String): LocalDate? {
    return try {
        LocalDate.parse(value.take(10))
    } catch (_: DateTimeParseException) {
        try {
            OffsetDateTime.parse(value).toLocalDate()
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
