package dev.carnager.noteriouscompanion.reminder

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

object ReminderTimeParser {
    fun parseRemindAt(raw: String): LocalDateTime? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) {
            return null
        }

        val formatters = listOf(
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
        )
        for (formatter in formatters) {
            try {
                return LocalDateTime.parse(trimmed, formatter)
            } catch (_: DateTimeParseException) {
            }
        }

        return try {
            val date = LocalDate.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE)
            LocalDateTime.of(date, LocalTime.of(9, 0))
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
