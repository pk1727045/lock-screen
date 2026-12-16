package com.zenlock.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.zenlock.domain.*
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** All enforcement reads are synchronous, in-memory SharedPreferences reads. Single process only. */
class LockSessionRepository private constructor(private val context: Context) {
    private val prefs = context.createDeviceProtectedStorageContext().getSharedPreferences("session_v1", Context.MODE_PRIVATE)
    private fun read() = Session(prefs.getBoolean("active", false), prefs.getLong("startWall", 0), prefs.getLong("endWall", 0),
        prefs.getLong("remaining", 0), prefs.getLong("deadline", 0), prefs.getInt("boot", 0), prefs.getLong("total", 0))
    private val mutable = MutableStateFlow(read())
    val sessions = mutable.asStateFlow()
    val session: Session get() = mutable.value
    private val mutableState = MutableStateFlow<LockState>(state())
    val states = mutableState.asStateFlow()
    fun boot() = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
    fun remaining() = session.remaining(SystemClock.elapsedRealtime())
    @Synchronized private fun save(s: Session) {
        check(prefs.edit().putBoolean("active", s.isActive).putLong("startWall", s.startWallClockMs).putLong("endWall", s.endWallClockMs)
            .putLong("remaining", s.remainingMsSnapshot).putLong("deadline", s.deadlineElapsedMs).putInt("boot", s.bootCount).putLong("total", s.totalMs).commit()) { "Could not persist session" }
        mutable.value = s
        mutableState.value = state()
    }
    @Synchronized fun begin(duration: Long, scheduled: Boolean = false): Boolean {
        require(duration in 60000..DurationMath.MAX)
        val now = SystemClock.elapsedRealtime(); val wall = System.currentTimeMillis()
        if (session.isActive && remaining() > 0) {
            if (scheduled) save(session.extend(duration, now, wall))
            return scheduled
        }
        val machine = LockStateMachine()
        check(machine.begin())
        prefs.edit().putString("phase", "locking").remove("grace").remove("callBuffer").remove("callActive").commit()
        save(Session(true, wall, wall + duration, duration, now + duration, boot(), duration))
        machine.locked()
        prefs.edit().remove("error").commit()
        return true
    }
    @Synchronized fun recover() { save(session.recover(boot(), SystemClock.elapsedRealtime(), System.currentTimeMillis())) }
    @Synchronized fun snapshot() {
        if (session.isActive) { val r = remaining(); save(session.copy(remainingMsSnapshot = r, endWallClockMs = System.currentTimeMillis() + r)) }
    }
    @Synchronized fun finish(error: String? = null) {
        save(session.copy(isActive = false, remainingMsSnapshot = 0))
        prefs.edit().putString("error", error).remove("grace").remove("callBuffer").remove("callActive").commit()
        mutableState.value = state()
    }
    fun error(): String? = prefs.getString("error", null)
    fun state(): LockState = when {
        remaining() <= 0 -> error()?.let { LockState.Error(it) } ?: if (session.totalMs > 0) LockState.Completed else LockState.Idle
        prefs.getString("phase", "locked") == "locking" -> LockState.Locking
        else -> LockState.Locked
    }
    fun markLocked() {
        if (remaining() > 0) check(prefs.edit().putString("phase", "locked").commit())
        mutableState.value = state()
    }
    @Synchronized fun callSafety(): CallSafety = if (prefs.getInt("graceBoot", -1) != boot()) CallSafety() else
        CallSafety(prefs.getLong("grace", 0), prefs.getBoolean("callActive", false), prefs.getLong("callBuffer", 0))
    @Synchronized private fun saveCallSafety(s: CallSafety) {
        check(prefs.edit().putLong("grace", s.dialerGraceUntilElapsedMs).putBoolean("callActive", s.callWasActive)
            .putLong("callBuffer", s.resumeAfterElapsedMs).putInt("graceBoot", boot()).commit())
    }
    @Synchronized fun activateDialerGrace(): Boolean {
        if (state() != LockState.Locked || remaining() <= 0) return false
        saveCallSafety(callSafety().activate(state(), remaining(), SystemClock.elapsedRealtime()))
        return true
    }
    @Synchronized fun observeCallMode(mode: CallMode): CallSafety {
        val current = callSafety()
        val next = current.observe(mode, SystemClock.elapsedRealtime())
        if (next != current) saveCallSafety(next)
        return next
    }
    companion object {
        @Volatile private var instance: LockSessionRepository? = null
        fun get(context: Context) = instance ?: synchronized(this) { instance ?: LockSessionRepository(context.applicationContext).also { instance = it } }
    }
}

/** Explicit JSON schema v1; no reflection or database startup on the enforcement path. */
class LocalStore(private val context: Context) {
    private val p = context.createDeviceProtectedStorageContext().getSharedPreferences("local_v1", Context.MODE_PRIVATE)
    var theme: String get() = p.getString("theme", "System")!!; set(v) { p.edit().putString("theme", v).apply() }
    var showClock: Boolean get() = p.getBoolean("clock", true); set(v) { p.edit().putBoolean("clock", v).apply() }
    var haptics: Boolean get() = p.getBoolean("haptics", true); set(v) { p.edit().putBoolean("haptics", v).apply() }
    var onboarded: Boolean get() = p.getBoolean("onboarded", false); set(v) { p.edit().putBoolean("onboarded", v).apply() }
    var alarmPrompted: Boolean get() = p.getBoolean("alarmPrompted", false); set(v) { p.edit().putBoolean("alarmPrompted", v).apply() }
    private fun array(key: String): JSONArray = try { JSONArray(p.getString(key, "[]")) } catch (e: org.json.JSONException) {
        p.edit().putString("dataError", "Could not read $key; original data retained.").apply(); JSONArray()
    }
    fun dataError(): String? = p.getString("dataError", null)
    fun schedules(): List<FocusSchedule> {
        val a = array("schedules")
        return (0 until a.length()).mapNotNull { i ->
            try {
                val o = a.getJSONObject(i); val days = o.getJSONArray("days")
                FocusSchedule(o.getInt("id"), o.getInt("hour"), o.getInt("minute"), o.getLong("duration"), (0 until days.length()).map { days.getInt(it) }.toSet(), o.getBoolean("enabled"))
            } catch (e: Exception) { p.edit().putString("dataError", "An invalid schedule was ignored; please recreate it.").apply(); null }
        }
    }
    fun saveSchedules(items: List<FocusSchedule>) {
        val a = JSONArray()
        items.forEach { s -> a.put(JSONObject().put("v", 1).put("id", s.id).put("hour", s.hour).put("minute", s.minute).put("duration", s.durationMs).put("days", JSONArray(s.days.sorted())).put("enabled", s.enabled)) }
        check(p.edit().putString("schedules", a.toString()).commit()) { "Could not save schedules" }
    }
    fun tasks(): List<AfterTimerTask> = try { AfterTimerTaskJson.decode(p.getString("tasks", "[]")!!) }
        catch (e: org.json.JSONException) { p.edit().putString("dataError", "Could not read tasks; original data is retained.").apply(); emptyList() }
    @Synchronized fun mutateTasks(action: TaskAction): List<AfterTimerTask> {
        // Re-read actual session state at mutation time: UI visibility is not an authorization check.
        val updated = AfterTimerTaskRules.apply(LockSessionRepository.get(context).state(), tasks(), action)
        saveTasks(updated)
        return updated
    }
    private fun saveTasks(items: List<AfterTimerTask>) {
        check(p.edit().putString("tasks", AfterTimerTaskJson.encode(items)).commit()) { "Could not save tasks" }
    }
}
