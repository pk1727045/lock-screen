package com.zenlock.ui

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import com.zenlock.data.*
import com.zenlock.domain.*
import com.zenlock.platform.*

class FocusViewModel(app: Application) : AndroidViewModel(app) {
    val store = LocalStore(app)
    val repo = LockSessionRepository.get(app)
    val controller = AndroidDeviceLockController(app)
    val alarms = ScheduleAlarmManager(app)
    var theme by mutableStateOf(store.theme); private set
    var clock by mutableStateOf(store.showClock); private set
    var haptics by mutableStateOf(store.haptics); private set
    var onboarded by mutableStateOf(store.onboarded); private set
    var tasks by mutableStateOf(store.tasks()); private set
    var schedules by mutableStateOf(store.schedules()); private set
    var error by mutableStateOf<String?>(null); private set
    var revision by mutableIntStateOf(0); private set
    fun refresh() { revision++; error = repo.error() ?: store.dataError(); schedules = store.schedules(); tasks = store.tasks() }
    fun updateTheme(v: String) { store.theme = v; theme = v }
    fun updateClock(v: Boolean) { store.showClock = v; clock = v }
    fun updateHaptics(v: Boolean) { store.haptics = v; haptics = v }
    fun onboard() { store.onboarded = true; onboarded = true }
    fun report(message: String) { error = message }
    fun saveSchedule(s: FocusSchedule) = guarded {
        val updated = schedules.filterNot { it.id == s.id } + s
        store.saveSchedules(updated); schedules = updated; alarms.schedule(s)
    }
    fun deleteSchedule(s: FocusSchedule) = guarded { alarms.cancel(s); schedules = schedules.filterNot { it.id == s.id }; store.saveSchedules(schedules) }
    fun addTask(text: String) = guarded { tasks = store.mutateTasks(TaskAction.Add(System.nanoTime(), text)) }
    fun removeTask(id: Long) = guarded { tasks = store.mutateTasks(TaskAction.Remove(id)) }
    fun checkTask(id: Long, done: Boolean) = guarded { tasks = store.mutateTasks(TaskAction.SetDone(id, done)) }
    fun clearTasks() = guarded { tasks = store.mutateTasks(TaskAction.ClearAll) }
    fun start(duration: Long): Boolean {
        val success = SessionStarter.start(getApplication(), duration)
        if (!success) refresh()
        return success
    }
    fun deactivate() = guarded {
        if (repo.remaining() > 0) { error = "Finish your session before deactivating Device Administrator."; return@guarded }
        controller.deactivate(); refresh()
    }
    private fun guarded(block: () -> Unit) { try { block() } catch (e: RuntimeException) { error = e.message ?: "Could not save changes." } }
}
