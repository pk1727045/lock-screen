package com.zenlock.domain

/** Permission-free audio mode classification; no Android dependencies in this policy. */
enum class CallMode { IDLE, IN_CALL, IN_COMMUNICATION, RINGTONE }

data class CallSafety(
    val dialerGraceUntilElapsedMs: Long = 0,
    val callWasActive: Boolean = false,
    val resumeAfterElapsedMs: Long = 0
) {
    fun activate(state: LockState, remainingMs: Long, now: Long): CallSafety =
        if (state == LockState.Locked && remainingMs > 0) copy(dialerGraceUntilElapsedMs = now + DIALER_GRACE_MS) else this

    fun observe(mode: CallMode, now: Long): CallSafety = when {
        mode != CallMode.IDLE -> copy(dialerGraceUntilElapsedMs = 0, callWasActive = true, resumeAfterElapsedMs = 0)
        callWasActive -> copy(dialerGraceUntilElapsedMs = 0, callWasActive = false, resumeAfterElapsedMs = now + CALL_END_BUFFER_MS)
        else -> this
    }

    fun paused(mode: CallMode, now: Long): Boolean = mode != CallMode.IDLE || callWasActive || now < resumeAt()
    fun shouldRelock(state: LockState, remainingMs: Long, adminActive: Boolean, mode: CallMode, now: Long): Boolean =
        state == LockState.Locked && remainingMs > 0 && adminActive && !paused(mode, now)
    fun resumeAt(): Long = maxOf(dialerGraceUntilElapsedMs, resumeAfterElapsedMs)
    companion object {
        const val DIALER_GRACE_MS = 45_000L
        const val CALL_END_BUFFER_MS = 5_000L
    }
}
