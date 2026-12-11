package ru.dayplan

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

internal class DaySchedule(private val date: LocalDate, events: List<Event>) {
    // Kotlin's stable sort preserves insertion order for visits with equal start times.
    val visits = events.filter { it.date == date }.sortedBy { it.start }

    fun activeEventId(now: LocalDateTime): String? {
        if (date != now.toLocalDate()) return null
        val minute = now.toLocalTime().truncatedTo(ChronoUnit.MINUTES)
        val current = visits.firstOrNull {
            !it.completed && it.end != null && it.start <= minute && minute < it.end
        }
        return current?.id
            ?: visits.firstOrNull { !it.completed && it.start >= minute }?.id
            // Only the actual last stop can stay active. Never fall back to an earlier missed visit.
            ?: visits.lastOrNull()?.takeIf { !it.completed && it.end == null }?.id
    }
}
