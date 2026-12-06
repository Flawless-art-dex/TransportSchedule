package com.example.transportschedule

import com.example.transportschedule.data.local.StopTrip
import com.example.transportschedule.domain.ScheduleUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScheduleUtilsTest {
    private fun trip(route: Int, minutes: Int) = StopTrip(route, "$route", "BUS", "Маршрут $route", minutes)

    @Test
    fun upcoming_skipsPastTripsAndSortsByTime() {
        val trips = listOf(trip(1, 600), trip(1, 480), trip(2, 540)) // 10:00, 08:00, 09:00
        val now = 8 * 3600 + 30 * 60 // 08:30
        val result = ScheduleUtils.upcoming(trips, now)
        assertEquals(listOf(540, 600), result.map { it.trip.minutes })
        assertEquals(30 * 60, result.first().secondsLeft)
    }

    @Test
    fun upcoming_filtersByRoute() {
        val trips = listOf(trip(1, 600), trip(2, 540))
        val result = ScheduleUtils.upcoming(trips, 0, routeFilter = 2)
        assertEquals(1, result.size)
        assertEquals(2, result[0].trip.routeId)
    }

    @Test
    fun parseMinutes_handlesValidAndInvalid() {
        assertEquals(375, ScheduleUtils.parseMinutes("06:15"))
        assertNull(ScheduleUtils.parseMinutes("25:00"))
        assertNull(ScheduleUtils.parseMinutes("abc"))
    }

    @Test
    fun formatting() {
        assertEquals("06:05", ScheduleUtils.formatTime(365))
        assertEquals("менее минуты", ScheduleUtils.formatCountdown(30))
        assertEquals("5 мин", ScheduleUtils.formatCountdown(310))
        assertEquals("1 ч 05 мин", ScheduleUtils.formatCountdown(3900))
    }

    @Test
    fun dayMasks() {
        assertEquals(127, ScheduleUtils.maskOf(null))
        assertEquals(127, ScheduleUtils.maskOf(emptyList()))
        val weekdays = ScheduleUtils.maskOf(listOf(1, 2, 3, 4, 5))
        assertEquals(31, weekdays)
        assertEquals(true, ScheduleUtils.runsOn(weekdays, 5))
        assertEquals(false, ScheduleUtils.runsOn(weekdays, 6))
    }

    @Test
    fun forDay_keepsOnlyTripsOfThatDay() {
        val weekday = StopTrip(1, "1", "BUS", "A", 360, ScheduleUtils.maskOf(listOf(1, 2, 3, 4, 5)))
        val weekend = StopTrip(1, "1", "BUS", "A", 480, ScheduleUtils.maskOf(listOf(6, 7)))
        val all = listOf(weekday, weekend)
        assertEquals(listOf(360), ScheduleUtils.forDay(all, 2).map { it.minutes })
        assertEquals(listOf(480), ScheduleUtils.forDay(all, 7).map { it.minutes })
    }

    @Test
    fun upcomingOnDay_countsFromNowAcrossDays() {
        val trips = listOf(trip(1, 300)) // 05:00
        val now = 23 * 3600 + 57 * 60     // 23:57
        val result = ScheduleUtils.upcomingOnDay(trips, now, daysAhead = 1)
        assertEquals(1, result.size)
        assertEquals(5 * 3600 + 3 * 60, result[0].secondsLeft)
        assertEquals(1, result[0].daysAhead)
        // сегодня в 05:00 уже поздно — рейса нет
        assertEquals(0, ScheduleUtils.upcomingOnDay(trips, now, daysAhead = 0).size)
    }

    @Test
    fun daysAhead_wrapsAroundWeek() {
        assertEquals(0, ScheduleUtils.daysAhead(7, 7))
        assertEquals(1, ScheduleUtils.daysAhead(7, 1)) // вс -> пн
        assertEquals(5, ScheduleUtils.daysAhead(7, 5)) // вс -> пт (следующая)
        assertEquals(1, ScheduleUtils.dayAfter(7, 1))
        assertEquals("2 д 3 ч", ScheduleUtils.formatCountdown(2 * 86400 + 3 * 3600 + 120))
    }

    @Test
    fun routeNumbers_sortNaturally() {
        val sorted = listOf("100", "2", "К-1", "10", "10А", "1").sortedWith { a, b -> ScheduleUtils.compareRouteNumbers(a, b) }
        assertEquals(listOf("1", "2", "10", "10А", "100", "К-1"), sorted)
    }

    @Test
    fun numberSearch_matchesPartOfNumber() {
        assertEquals(true, ScheduleUtils.matchesNumber("193", "19"))
        assertEquals(false, ScheduleUtils.matchesNumber("22", "19"))
        assertEquals("Трамваи", ScheduleUtils.typePlural("TRAM"))
    }
}
