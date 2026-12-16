package com.zenlock.domain

import org.junit.Assert.*
import org.junit.Test

class CallSafetyTest {
    @Test fun graceOnlyActivatesDuringLockedActiveSession() {
        val idle = CallSafety()
        for (state in listOf(LockState.Idle, LockState.Locking, LockState.Completed, LockState.Error("test"))) {
            assertEquals(idle, idle.activate(state, 60000, 1000))
        }
        assertEquals(idle, idle.activate(LockState.Locked, 0, 1000))
        assertEquals(46000L, idle.activate(LockState.Locked, 60000, 1000).dialerGraceUntilElapsedMs)
    }
    @Test fun graceSuppressesUserPresentRelockUntilExactExpiry() {
        val s = CallSafety().activate(LockState.Locked, 60000, 1000)
        assertFalse(s.shouldRelock(LockState.Locked, 60000, true, CallMode.IDLE, 45999))
        assertTrue(s.shouldRelock(LockState.Locked, 15000, true, CallMode.IDLE, 46000))
    }
    @Test fun everyCallModeSuppressesRelockEvenBeyondGrace() {
        for (mode in listOf(CallMode.IN_CALL, CallMode.IN_COMMUNICATION, CallMode.RINGTONE)) {
            val s = CallSafety().activate(LockState.Locked, 120000, 0).observe(mode, 10000)
            assertFalse(s.shouldRelock(LockState.Locked, 60000, true, mode, 60000))
            assertTrue(s.callWasActive)
        }
    }
    @Test fun callEndReplacesUnusedGraceWithFiveSecondBuffer() {
        val ringing = CallSafety().activate(LockState.Locked, 120000, 0).observe(CallMode.RINGTONE, 1000)
        val inCall = ringing.observe(CallMode.IN_CALL, 2000)
        val ended = inCall.observe(CallMode.IDLE, 3000)
        assertEquals(8000L, ended.resumeAt())
        assertFalse(ended.shouldRelock(LockState.Locked, 100000, true, CallMode.IDLE, 7999))
        assertTrue(ended.shouldRelock(LockState.Locked, 100000, true, CallMode.IDLE, 8000))
        assertEquals(ended, ended.observe(CallMode.IDLE, 7999)) // no repeated extension on screen/user events
    }
    @Test fun longCallAndAnotherIncomingCallRespectBuffer() {
        val call = CallSafety().activate(LockState.Locked, 300000, 0).observe(CallMode.IN_CALL, 1000)
        val end = call.observe(CallMode.IDLE, 120000)
        assertEquals(125000L, end.resumeAt())
        val newCall = end.observe(CallMode.RINGTONE, 122000)
        assertTrue(newCall.paused(CallMode.RINGTONE, 130000))
        assertEquals(155000L, newCall.observe(CallMode.IDLE, 150000).resumeAt())
    }
    @Test fun noRelockWhenSessionEndsOrAdminRevoked() {
        val s = CallSafety()
        assertFalse(s.shouldRelock(LockState.Completed, 0, true, CallMode.IDLE, 60000))
        assertFalse(s.shouldRelock(LockState.Locked, 0, true, CallMode.IDLE, 60000))
        assertFalse(s.shouldRelock(LockState.Locked, 1000, false, CallMode.IDLE, 60000))
        assertFalse(s.shouldRelock(LockState.Idle, 1000, true, CallMode.IDLE, 60000))
    }
}
