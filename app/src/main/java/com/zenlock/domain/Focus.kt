package com.zenlock.domain

import java.time.*

object DurationMath {
    const val MAX = 30L * 24 * 60 * 60 * 1000
    fun parse(days: String, hours: String, minutes: String): Long? {
        val parts = listOf(days, hours, minutes).map { if (it.isBlank()) 0L else it.toLongOrNull() ?: return null }
        if (parts.any { it < 0 } || parts[0] > 30 || parts[1] > 720 || parts[2] > 43200) return null
        return ((parts[0] * 1440 + parts[1] * 60 + parts[2]) * 60000).takeIf { it in 60000..MAX }
    }
    fun format(ms: Long): String {
        val s = ((ms.coerceAtLeast(0) + 999) / 1000)
        val days = s / 86400
        val clock = "%02d:%02d:%02d".format(java.util.Locale.ROOT, s / 3600 % 24, s / 60 % 60, s % 60)
        return if (days > 0) "${days}d $clock" else clock
    }
}
sealed interface LockState {
    data object Idle : LockState
    data object Locking : LockState
    data object Locked : LockState
    data object Completed : LockState
    data class Error(val message: String) : LockState
}
class LockStateMachine {
    var state: LockState = LockState.Idle; private set
    fun begin(): Boolean {
        if (state == LockState.Locking || state == LockState.Locked) return false
        state = LockState.Locking
        return true
    }
    fun locked() { check(state == LockState.Locking); state = LockState.Locked }
    fun complete() { check(state == LockState.Locked); state = LockState.Completed }
    fun fail(message: String) { state = LockState.Error(message) }
}
data class Session(
    val isActive: Boolean = false,
    val startWallClockMs: Long = 0,
    val endWallClockMs: Long = 0,
    val remainingMsSnapshot: Long = 0,
    val deadlineElapsedMs: Long = 0,
    val bootCount: Int = 0,
    val totalMs: Long = 0
) {
    fun remaining(elapsed: Long): Long = if (isActive) (deadlineElapsedMs - elapsed).coerceAtLeast(0) else 0
    fun recoveredRemaining(wall: Long): Long = (endWallClockMs - wall).coerceIn(0, remainingMsSnapshot)
    fun recover(boot: Int, elapsed: Long, wall: Long): Session {
        if (!isActive || boot == bootCount) return this
        val remaining = recoveredRemaining(wall)
        return copy(isActive = remaining > 0, bootCount = boot, deadlineElapsedMs = elapsed + remaining,
            remainingMsSnapshot = remaining, endWallClockMs = wall + remaining)
    }
    fun extend(newDuration: Long, elapsed: Long, wall: Long): Session {
        val remain = maxOf(remaining(elapsed), newDuration)
        return copy(deadlineElapsedMs = elapsed + remain, endWallClockMs = wall + remain,
            remainingMsSnapshot = remain, totalMs = maxOf(totalMs, remain))
    }
}
data class FocusSchedule(val id: Int, val hour: Int, val minute: Int, val durationMs: Long, val days: Set<Int>, val enabled: Boolean = true) {
    init { require(hour in 0..23 && minute in 0..59 && durationMs in 60000..DurationMath.MAX && days.isNotEmpty() && days.all { it in 1..7 }) }
    // java.time shifts nonexistent local times forward through a DST gap; at a fold use
    // the earlier offset. Strictly after now prevents a duplicate during the repeated hour.
    fun next(after: Instant, zone: ZoneId): ZonedDateTime {
        val today = after.atZone(zone).toLocalDate()
        return (0L..7L).asSequence().map { today.plusDays(it) }
            .filter { it.dayOfWeek.value in days }
            .map { it.atTime(hour, minute).atZone(zone) }
            .first { it.toInstant().isAfter(after) }
    }
}
