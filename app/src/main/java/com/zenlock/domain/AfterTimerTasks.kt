package com.zenlock.domain

data class AfterTimerTask(val id: Long, val text: String, val done: Boolean = false)
sealed interface TaskAction {
    data class Add(val id: Long, val text: String) : TaskAction
    data class Remove(val id: Long) : TaskAction
    data class SetDone(val id: Long, val done: Boolean) : TaskAction
    data object ClearAll : TaskAction
}
/** Completion never mutates this list. The data layer persists the resulting value separately. */
object AfterTimerTaskRules {
    fun canAdd(state: LockState) = state == LockState.Locked
    fun canManage(state: LockState) = state == LockState.Idle || state == LockState.Completed || state is LockState.Error
    fun apply(state: LockState, tasks: List<AfterTimerTask>, action: TaskAction): List<AfterTimerTask> = when (action) {
        is TaskAction.Add -> {
            val text = action.text.trim().take(200)
            if (!canAdd(state) || text.isBlank() || tasks.any { it.id == action.id }) tasks
            else tasks + AfterTimerTask(action.id, text)
        }
        is TaskAction.Remove -> if (canManage(state)) tasks.filterNot { it.id == action.id } else tasks
        is TaskAction.SetDone -> if (canManage(state)) tasks.map { if (it.id == action.id) it.copy(done = action.done) else it } else tasks
        TaskAction.ClearAll -> if (canManage(state)) emptyList() else tasks
    }
}
