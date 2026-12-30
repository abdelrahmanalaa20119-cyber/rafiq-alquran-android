package com.example.rafiqalquran.ui.quran.prayer

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val arabicLocale = Locale.forLanguageTag("ar")
private val dateFormatter = DateTimeFormatter.ofPattern("EEEE، d MMMM yyyy", arabicLocale)
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private const val ARABIC_INDIC_ZERO = '\u0660'

internal fun formatPrayerTime(epochMillis: Long, zoneId: ZoneId): String {
    val formatted = timeFormatter.format(Instant.ofEpochMilli(epochMillis).atZone(zoneId))
    return arabicIndicDigits(formatted)
}

internal fun formatPrayerDate(date: LocalDate): String =
    arabicIndicDigits(dateFormatter.format(date))

internal data class RemainingTime(val hours: Int, val minutes: Int, val isNow: Boolean)

internal fun remainingTime(nowMillis: Long, targetMillis: Long): RemainingTime {
    val difference = targetMillis - nowMillis
    if (difference <= 0L) return RemainingTime(hours = 0, minutes = 0, isNow = true)
    val totalMinutes = (difference + 59_999L) / 60_000L
    return RemainingTime(
        hours = (totalMinutes / 60L).toInt(),
        minutes = (totalMinutes % 60L).toInt(),
        isNow = false,
    )
}

internal fun arabicIndicDigits(value: String): String = buildString(value.length) {
    value.forEach { character ->
        if (character in '0'..'9') {
            append(ARABIC_INDIC_ZERO + (character - '0'))
        } else {
            append(character)
        }
    }
}
