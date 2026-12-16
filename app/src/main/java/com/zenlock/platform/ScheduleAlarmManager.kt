package com.zenlock.platform

import android.app.*
import android.content.*
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.zenlock.data.*
import com.zenlock.domain.*
import com.zenlock.ui.MainActivity
import java.time.*

class ScheduleAlarmManager(private val c: Context) {
    private val am = c.getSystemService(AlarmManager::class.java)
    fun exactAllowed() = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
    fun requestIntent() = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${c.packageName}"))
    private fun pending(id: Int, action: String) = PendingIntent.getBroadcast(c, id,
        Intent(c, AlarmReceiver::class.java).setAction(action).setData(Uri.parse("zenlock://alarm/$id")).putExtra("id", id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun cancel(s: FocusSchedule) { am.cancel(pending(s.id, ACTION_SCHEDULE)) }
    fun schedule(s: FocusSchedule) {
        cancel(s)
        if (!s.enabled) return
        val whenMs = s.next(Instant.now(), ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pi = pending(s.id, ACTION_SCHEDULE)
        if (exactAllowed()) {
            val show = PendingIntent.getActivity(c, s.id, Intent(c, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            try { am.setAlarmClock(AlarmManager.AlarmClockInfo(whenMs, show), pi) }
            catch (e: SecurityException) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi) }
        } else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi)
    }
    fun restore() { LocalStore(c).schedules().forEach { schedule(it) } }
    fun armEnd() {
        val repo = LockSessionRepository.get(c)
        val pi = pending(-1, ACTION_END)
        if (repo.remaining() <= 0) { am.cancel(pi); return }
        val at = SystemClock.elapsedRealtime() + repo.remaining()
        if (exactAllowed()) try { am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi) }
            catch (e: SecurityException) { am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi) }
        else am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
    }
    fun cancelEnd() { am.cancel(pending(-1, ACTION_END)) }
    companion object { const val ACTION_SCHEDULE = "com.zenlock.SCHEDULE"; const val ACTION_END = "com.zenlock.END" }
}

object SessionStarter {
    fun start(c: Context, duration: Long? = null, scheduled: Boolean = false): Boolean {
        val repo = LockSessionRepository.get(c)
        val controller = AndroidDeviceLockController(c)
        if (!controller.isAdminActive()) {
            repo.finish("Enable Device Administrator before starting a focus session.")
            SessionNotifications.attention(c, repo.error()!!); return false
        }
        return try {
            if (duration != null && !repo.begin(duration, scheduled)) return false
            ContextCompat.startForegroundService(c, Intent(c, LockSessionService::class.java))
            true
        } catch (e: RuntimeException) {
            // Includes ForegroundServiceStartNotAllowedException on Android 12+ and SecurityException.
            val message = if (Build.VERSION.SDK_INT >= 31 && e is ForegroundServiceStartNotAllowedException)
                "Android blocked this background lock. Open ZenLock to start it; allow exact alarms for reliable schedules."
                else "Session could not start (${e.javaClass.simpleName}). Open ZenLock to retry."
            repo.finish(message); c.stopService(Intent(c, LockSessionService::class.java))
            SessionNotifications.attention(c, message); false
        }
    }
}
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = LockSessionRepository.get(context)
        val alarms = ScheduleAlarmManager(context)
        when (intent.action) {
            ScheduleAlarmManager.ACTION_END -> {
                if (repo.remaining() <= 0) {
                    repo.finish(); context.stopService(Intent(context, LockSessionService::class.java))
                    context.getSystemService(NotificationManager::class.java).cancel(SessionNotifications.ID)
                } else alarms.armEnd()
            }
            ScheduleAlarmManager.ACTION_SCHEDULE -> {
                val s = LocalStore(context).schedules().firstOrNull { it.id == intent.getIntExtra("id", -1) && it.enabled } ?: return
                alarms.schedule(s)
                if (SessionStarter.start(context, s.durationMs, true)) {
                    // Never launch an Activity from a scheduled/background receiver.
                    if (!AndroidDeviceLockController(context).lock()) {
                        repo.finish("Android refused the scheduled lock.")
                        context.stopService(Intent(context, LockSessionService::class.java))
                    }
                }
            }
        }
    }
}
class BootAndTimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Reject forged unprotected extras/actions; all accepted actions here are system protected.
        if (intent.action !in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED, AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED)) return
        val repo = LockSessionRepository.get(context)
        val alarms = ScheduleAlarmManager(context)
        alarms.restore()
        if (intent.action == Intent.ACTION_TIME_CHANGED || intent.action == Intent.ACTION_TIMEZONE_CHANGED) {
            repo.snapshot() // updates wall label, never changes elapsed deadline
        } else {
            repo.recover()
            if (repo.remaining() > 0) {
                if (SessionStarter.start(context)) AndroidDeviceLockController(context).lock()
            } else if (repo.session.isActive) repo.finish()
        }
    }
}
