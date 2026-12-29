package com.secretwars.countdown

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Pure calendar-aware countdown engine for Avengers: Secret Wars.
 *
 * Target: 17 December 2027, 00:00:00 Asia/Kolkata (IST, UTC+05:30).
 * Uses java.time so varying month lengths (28/29/30/31), leap years,
 * and timezone/DST differences on the host device are handled accurately.
 */
object CountdownCalculator {

    val IST_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")

    val TARGET_DATE_TIME: ZonedDateTime = ZonedDateTime.of(
        2027, 12, 17, 0, 0, 0, 0, IST_ZONE
    )

    const val FINISHED_MESSAGE = "THE WAIT IS OVER."

    data class CountdownSnapshot(
        val months: Long,
        val days: Long,
        val hours: Long,
        val minutes: Long,
        val seconds: Long,
        val isFinished: Boolean
    ) {
        fun formattedMonths(): String = String.format("%02d", months)
        fun formattedDays(): String = String.format("%02d", days)
        fun formattedHours(): String = String.format("%02d", hours)
        fun formattedMinutes(): String = String.format("%02d", minutes)
        fun formattedSeconds(): String = String.format("%02d", seconds)
    }

    /**
     * Calculates the remaining calendar time from [now] until [TARGET_DATE_TIME] in IST.
     * Never returns negative values.
     */
    fun calculate(now: Instant = Instant.now()): CountdownSnapshot {
        return calculateBetween(now.atZone(IST_ZONE), TARGET_DATE_TIME)
    }

    /**
     * Calculates remaining calendar months, days, hours, minutes, and seconds
     * between [start] and [target] (both normalized to [IST_ZONE]).
     */
    fun calculateBetween(start: ZonedDateTime, target: ZonedDateTime): CountdownSnapshot {
        val current = start.withZoneSameInstant(IST_ZONE)
        val end = target.withZoneSameInstant(IST_ZONE)

        if (!current.isBefore(end)) {
            return CountdownSnapshot(
                months = 0,
                days = 0,
                hours = 0,
                minutes = 0,
                seconds = 0,
                isFinished = true
            )
        }

        // Step 1: Calculate whole calendar months without overshooting target.
        var months = ChronoUnit.MONTHS.between(current, end).coerceAtLeast(0)
        var cursor = current.plusMonths(months)
        while (cursor.isAfter(end) && months > 0) {
            months--
            cursor = current.plusMonths(months)
        }

        // Step 2: Calculate remaining exact days, hours, minutes, seconds.
        val remaining = Duration.between(cursor, end)
        val safeSeconds = remaining.seconds.coerceAtLeast(0)

        val days = safeSeconds / 86_400
        val afterDays = safeSeconds % 86_400
        val hours = afterDays / 3_600
        val afterHours = afterDays % 3_600
        val minutes = afterHours / 60
        val seconds = afterHours % 60

        return CountdownSnapshot(
            months = months,
            days = days,
            hours = hours,
            minutes = minutes,
            seconds = seconds,
            isFinished = false
        )
    }
}
