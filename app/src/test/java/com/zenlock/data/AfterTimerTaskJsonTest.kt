package com.zenlock.data

import com.zenlock.domain.*
import org.junit.Assert.*
import org.junit.Test

class AfterTimerTaskJsonTest {
    @Test fun capturedTasksPersistAcrossCompletionAndCodecReload() {
        val m = LockStateMachine(); m.begin(); m.locked()
        val tasks = AfterTimerTaskRules.apply(m.state, emptyList(), TaskAction.Add(7, "Buy milk • mañana"))
        val persisted = AfterTimerTaskJson.encode(tasks)
        m.complete()
        val reloaded = AfterTimerTaskJson.decode(persisted)
        assertEquals(tasks, reloaded)
        assertEquals(reloaded, AfterTimerTaskRules.apply(m.state, reloaded, TaskAction.Add(8, "Not allowed")))
        val checked = AfterTimerTaskRules.apply(m.state, reloaded, TaskAction.SetDone(7, true))
        assertEquals(checked, AfterTimerTaskJson.decode(AfterTimerTaskJson.encode(checked)))
        val cleared = AfterTimerTaskRules.apply(m.state, checked, TaskAction.ClearAll)
        assertTrue(AfterTimerTaskJson.decode(AfterTimerTaskJson.encode(cleared)).isEmpty())
    }
    @Test fun legacyVersionOneTasksRemainReadable() {
        assertEquals(listOf(AfterTimerTask(1, "Existing task", true)), AfterTimerTaskJson.decode("""[{"v":1,"id":1,"text":"Existing task","done":true}]"""))
    }
}
