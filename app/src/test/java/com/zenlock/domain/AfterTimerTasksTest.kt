package com.zenlock.domain

import org.junit.Assert.*
import org.junit.Test

class AfterTimerTasksTest {
    private val task = AfterTimerTask(1, "Buy milk")
    @Test fun addOnlyInLockedStateAndTrimWhitespace() {
        assertEquals(listOf(task), AfterTimerTaskRules.apply(LockState.Locked, emptyList(), TaskAction.Add(1, "  Buy milk  ")))
        for (state in listOf(LockState.Idle, LockState.Completed, LockState.Locking, LockState.Error("stopped"))) {
            assertEquals(emptyList<AfterTimerTask>(), AfterTimerTaskRules.apply(state, emptyList(), TaskAction.Add(1, "Buy milk")))
        }
    }
    @Test fun ignoreBlankAndDuplicateInput() {
        assertTrue(AfterTimerTaskRules.apply(LockState.Locked, emptyList(), TaskAction.Add(1, " \t\n ")).isEmpty())
        assertEquals(listOf(task), AfterTimerTaskRules.apply(LockState.Locked, listOf(task), TaskAction.Add(1, "Duplicate")))
    }
    @Test fun lockedAndLockingAreAddOnlyNoRemovalCheckOrClear() {
        for (state in listOf(LockState.Locked, LockState.Locking)) {
            for (action in listOf(TaskAction.Remove(1), TaskAction.SetDone(1, true), TaskAction.ClearAll)) {
                assertEquals(listOf(task), AfterTimerTaskRules.apply(state, listOf(task), action))
            }
        }
    }
    @Test fun completionRetainsTasksAndEnablesIndividualManagement() {
        val machine = LockStateMachine(); machine.begin(); machine.locked()
        val captured = AfterTimerTaskRules.apply(machine.state, emptyList(), TaskAction.Add(1, task.text))
        machine.complete()
        assertEquals(listOf(task), captured)
        assertEquals(captured, AfterTimerTaskRules.apply(machine.state, captured, TaskAction.Add(2, "Forbidden")))
        val checked = AfterTimerTaskRules.apply(machine.state, captured, TaskAction.SetDone(1, true))
        assertTrue(checked.single().done)
        assertTrue(AfterTimerTaskRules.apply(machine.state, checked, TaskAction.Remove(1)).isEmpty())
    }
    @Test fun idleAndCompletedCanClearButNeverAdd() {
        for (state in listOf(LockState.Idle, LockState.Completed)) {
            assertTrue(AfterTimerTaskRules.apply(state, listOf(task), TaskAction.ClearAll).isEmpty())
            assertTrue(AfterTimerTaskRules.apply(state, listOf(task), TaskAction.Remove(1)).isEmpty())
            assertEquals(listOf(task), AfterTimerTaskRules.apply(state, listOf(task), TaskAction.Add(2, "Not allowed")))
        }
    }
}
