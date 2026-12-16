package com.zenlock.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class FocusTest {
    @Test fun durationParsingAndMultiDayFormatting() {
        assertEquals(60000L, DurationMath.parse("0", "0", "1"))
        assertEquals(172800000L, DurationMath.parse("2", "0", "0"))
        assertEquals("2d 00:00:00", DurationMath.format(172800000))
        assertEquals("01:01:01", DurationMath.format(3661000))
        assertEquals("00:00:01", DurationMath.format(1))
        assertEquals("00:00:00", DurationMath.format(-1))
        assertEquals(DurationMath.MAX, DurationMath.parse("", "720", ""))
        for (parts in listOf(listOf("0", "0", "0"), listOf("31", "0", "0"), listOf("-1", "0", "1"), listOf("x", "1", "0"), listOf("9999999999999999999999", "0", "0"), listOf("30", "0", "1"))) {
            assertNull(DurationMath.parse(parts[0], parts[1], parts[2]))
        }
    }
    @Test fun stateTransitionsAndDoubleLockGuard() {
        val m = LockStateMachine(); assertEquals(LockState.Idle, m.state)
        assertTrue(m.begin()); assertEquals(LockState.Locking, m.state)
        assertFalse(m.begin()); m.locked(); assertEquals(LockState.Locked, m.state)
        assertFalse(m.begin()); m.complete(); assertEquals(LockState.Completed, m.state)
        assertTrue(m.begin()); m.fail("admin revoked"); assertEquals(LockState.Error("admin revoked"), m.state)
        assertTrue(m.begin())
    }
    @Test fun rebootRecoveryAndClamp() {
        val s = Session(true, 1000, 121000, 90000, 120500, 4, 120000)
        assertEquals(60000L, s.recover(5, 500, 61000).remaining(500))
        assertEquals(90000L, s.recover(5, 500, -100000).remaining(500))
        assertFalse(s.recover(5, 500, 200000).isActive)
        assertEquals(s, s.recover(4, 500, 200000))
    }
    @Test fun wallClockTamperingCannotShortenSameBoot() {
        val s = Session(true, 0, 60000, 60000, 61000, 1, 60000)
        assertEquals(59000L, s.recover(1, 2000, Long.MAX_VALUE).remaining(2000))
        assertEquals(59000L, s.recover(1, 2000, 0).remaining(2000))
        assertEquals(0L, s.remaining(62000))
    }
    @Test fun scheduleOverlapLaterEndWins() {
        val s = Session(true, 1000, 61000, 60000, 61000, 1, 60000)
        assertEquals(61000L, s.extend(10000, 2000, 2000).deadlineElapsedMs)
        assertEquals(122000L, s.extend(120000, 2000, 2000).deadlineElapsedMs)
    }
    @Test fun selectedWeekdayRecurrenceAndNoDuplicateAtExactTime() {
        val s = FocusSchedule(1, 9, 0, 60000, setOf(1, 3, 5))
        val zone = ZoneId.of("Asia/Kolkata")
        val monday = ZonedDateTime.of(2026, 12, 14, 9, 0, 0, 0, zone)
        assertEquals(16, s.next(monday.toInstant(), zone).dayOfMonth)
        assertEquals(14, s.next(monday.minusSeconds(1).toInstant(), zone).dayOfMonth)
    }
    @Test fun springGapShiftsForwardAndFallFoldRunsOnce() {
        val zone = ZoneId.of("America/New_York")
        val gap = FocusSchedule(1, 2, 30, 60000, (1..7).toSet())
        val next = gap.next(Instant.parse("2026-03-08T05:00:00Z"), zone)
        assertEquals(3, next.hour); assertEquals(30, next.minute)
        val fold = FocusSchedule(1, 1, 30, 60000, (1..7).toSet())
        assertEquals(Instant.parse("2026-11-01T05:30:00Z"), fold.next(Instant.parse("2026-11-01T04:00:00Z"), zone).toInstant())
        assertEquals(2, fold.next(Instant.parse("2026-11-01T05:31:00Z"), zone).dayOfMonth)
    }
    @Test fun invalidSchedulesRejected() {
        assertThrows(IllegalArgumentException::class.java) { FocusSchedule(1, 24, 0, 60000, setOf(1)) }
        assertThrows(IllegalArgumentException::class.java) { FocusSchedule(1, 12, 0, 60000, emptySet()) }
    }
}
