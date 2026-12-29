package com.secretwars.countdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class CountdownCalculatorTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private val target = CountdownCalculator.TARGET_DATE_TIME

    @Test
    fun targetDateIs17December2027MidnightIST() {
        assertEquals(2027, target.year)
        assertEquals(12, target.monthValue)
        assertEquals(17, target.dayOfMonth)
        assertEquals(0, target.hour)
        assertEquals(0, target.minute)
        assertEquals(0, target.second)
        assertEquals(ist, target.zone)
    }

    @Test
    fun calculatesReferenceExampleAccurately() {
        // 2026-12-29 15:05:05 IST -> 2027-12-17 00:00:00 IST
        val now = ZonedDateTime.of(2026, 12, 29, 15, 5, 5, 0, ist)
        val result = CountdownCalculator.calculateBetween(now, target)

        assertFalse(result.isFinished)
        assertEquals(11, result.months)
        assertEquals(17, result.days)
        assertEquals(8, result.hours)
        assertEquals(54, result.minutes)
        assertEquals(55, result.seconds)
    }

    @Test
    fun handlesExactMidnightTargetArrival() {
        val result = CountdownCalculator.calculateBetween(target, target)
        assertTrue(result.isFinished)
        assertEquals(0, result.months)
        assertEquals(0, result.days)
        assertEquals(0, result.hours)
        assertEquals(0, result.minutes)
        assertEquals(0, result.seconds)
    }

    @Test
    fun neverReturnsNegativeValuesAfterTarget() {
        val after = target.plusDays(15).plusHours(4)
        val result = CountdownCalculator.calculateBetween(after, target)
        assertTrue(result.isFinished)
        assertEquals(0, result.months)
        assertEquals(0, result.days)
        assertEquals(0, result.hours)
        assertEquals(0, result.minutes)
        assertEquals(0, result.seconds)
    }

    @Test
    fun handlesDifferentTimezonesViaISTConversion() {
        // 2027-12-16 18:29:59 UTC == 2027-12-16 23:59:59 IST (1 second left)
        val utc = ZonedDateTime.of(2027, 12, 16, 18, 29, 59, 0, ZoneId.of("UTC"))
        val result = CountdownCalculator.calculateBetween(utc, target)

        assertFalse(result.isFinished)
        assertEquals(0, result.months)
        assertEquals(0, result.days)
        assertEquals(0, result.hours)
        assertEquals(0, result.minutes)
        assertEquals(1, result.seconds)
    }

    @Test
    fun handlesNewYorkDSTCorrectly() {
        // 2027-12-16 13:29:00 EST (UTC-5) == 2027-12-16 23:59:00 IST (1 minute left)
        val ny = ZonedDateTime.of(2027, 12, 16, 13, 29, 0, 0, ZoneId.of("America/New_York"))
        val result = CountdownCalculator.calculateBetween(ny, target)

        assertFalse(result.isFinished)
        assertEquals(0, result.months)
        assertEquals(0, result.days)
        assertEquals(0, result.hours)
        assertEquals(1, result.minutes)
        assertEquals(0, result.seconds)
    }

    @Test
    fun handlesFebruary28NonLeapYear() {
        // From Feb 28, 2027 -> Dec 17, 2027 = 9 months + 19 days
        val feb = ZonedDateTime.of(2027, 2, 28, 0, 0, 0, 0, ist)
        val result = CountdownCalculator.calculateBetween(feb, target)
        assertEquals(9, result.months)
        assertEquals(19, result.days)
        assertEquals(0, result.hours)
        assertEquals(0, result.minutes)
        assertEquals(0, result.seconds)
    }

    @Test
    fun handlesLeapYearCalculation() {
        val leapTarget = ZonedDateTime.of(2028, 3, 1, 0, 0, 0, 0, ist)
        val jan = ZonedDateTime.of(2028, 1, 31, 0, 0, 0, 0, ist)
        val result = CountdownCalculator.calculateBetween(jan, leapTarget)
        assertFalse(result.isFinished)
        assertEquals(1, result.months)
        assertEquals(1, result.days) // Feb 29, 2028 exists in leap year!
    }

    @Test
    fun formatsTwoDigitsWithLeadingZeros() {
        val snap = CountdownCalculator.CountdownSnapshot(
            months = 4, days = 7, hours = 3, minutes = 9, seconds = 0, isFinished = false
        )
        assertEquals("04", snap.formattedMonths())
        assertEquals("07", snap.formattedDays())
        assertEquals("03", snap.formattedHours())
        assertEquals("09", snap.formattedMinutes())
        assertEquals("00", snap.formattedSeconds())
    }
}
