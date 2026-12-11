package ru.dayplan

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DayScheduleTest {
    private val day = LocalDate.of(2026, 12, 31)
    private val breakfast = Event("a", day, "Завтрак", LocalTime.of(9, 0))
    private val museum = Event("b", day, "Музей", LocalTime.of(10, 0), end = LocalTime.of(12, 0))
    private val walk = Event("c", day, "Прогулка", LocalTime.of(11, 30))
    private val dinner = Event("d", day, "Ужин", LocalTime.of(19, 0))
    private val schedule = DaySchedule(day, listOf(museum, dinner, breakfast, walk))

    @Test fun currentIntervalTakesPriorityUntilItsExclusiveEnd() {
        assertEquals("a", schedule.activeEventId(day.atTime(8, 0)))
        assertEquals("a", schedule.activeEventId(day.atTime(9, 0, 59)))
        assertEquals("b", schedule.activeEventId(day.atTime(9, 1)))
        assertEquals("b", schedule.activeEventId(day.atTime(10, 0)))
        assertEquals("b", schedule.activeEventId(day.atTime(11, 30)))
        assertEquals("d", schedule.activeEventId(day.atTime(12, 0)))
    }

    @Test fun onlyTheFinalOpenEndedVisitCanRemainActiveUntilMidnight() {
        assertEquals("d", schedule.activeEventId(day.atTime(23, 59, 59)))
        assertNull(schedule.activeEventId(day.plusDays(1).atStartOfDay()))
        assertNull(schedule.activeEventId(day.minusDays(1).atTime(9, 0)))
        assertNull(DaySchedule(day, listOf(breakfast, museum)).activeEventId(day.atTime(12, 0)))
        assertNull(DaySchedule(day, emptyList()).activeEventId(day.atStartOfDay()))
    }

    @Test fun equalTimesStayInInsertionOrderAndProgressNeverMovesBack() {
        val first = dinner.copy(id = "first")
        val second = dinner.copy(id = "second")
        val now = day.atTime(18, 59)
        assertEquals("first", DaySchedule(day, listOf(first, second)).activeEventId(now))
        val afterFirst = DaySchedule(day, listOf(first.copy(completed = true), second))
        assertEquals("second", afterFirst.activeEventId(now))
        val finished = DaySchedule(day, listOf(breakfast, museum, walk, dinner.copy(completed = true)))
        assertNull(finished.activeEventId(day.atTime(18, 59)))
        assertNull(finished.activeEventId(day.atTime(21, 0)))
    }

    @Test fun aNewVisitBeforeAnEarlyCompletionIsStillEligible() {
        val noon = dinner.copy(start = LocalTime.NOON, completed = true)
        val inserted = walk.copy(start = LocalTime.of(11, 0))
        val updated = DaySchedule(day, listOf(breakfast, noon, inserted))
        assertEquals(inserted.id, updated.activeEventId(day.atTime(10, 0)))
        assertNull(updated.activeEventId(day.atTime(13, 0)))
    }

    @Test fun completingAnOngoingVisitSelectsTheNextFutureStop() {
        val afterMuseum = DaySchedule(day, listOf(breakfast, museum.copy(completed = true), walk, dinner))
        assertEquals("c", afterMuseum.activeEventId(day.atTime(11, 0)))
        assertEquals("d", afterMuseum.activeEventId(day.atTime(11, 31)))
    }
}
