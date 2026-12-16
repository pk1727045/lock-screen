package com.zenlock.platform

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.*
import androidx.core.content.ContextCompat
import com.zenlock.data.LockSessionRepository

/** No per-second or screen-off polling. A handler and alarm are used only for deadline/grace cleanup. */
class LockSessionService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var repo: LockSessionRepository
    private lateinit var controller: AndroidDeviceLockController
    private lateinit var audio: AudioManager
    private var registered = false
    private var modeListener: AudioManager.OnModeChangedListener? = null
    private val receiver = LockEnforcementReceiver { action ->
        if (action == Intent.ACTION_SCREEN_OFF) repo.snapshot()
        else if (action == Intent.ACTION_USER_PRESENT || !getSystemService(KeyguardManager::class.java).isKeyguardLocked) enforce()
    }
    private val deadline = Runnable { if (repo.remaining() <= 0) finishSession() else armDeadline() }
    private val graceEnd = Runnable { enforce() }
    override fun onCreate() {
        super.onCreate()
        repo = LockSessionRepository.get(this); controller = AndroidDeviceLockController(this); audio = getSystemService(AudioManager::class.java)
    }
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            repo.recover()
            if (repo.remaining() <= 0 || !controller.isAdminActive()) {
                finishSession(if (repo.remaining() > 0) "Device Administrator is required." else null)
                return START_NOT_STICKY
            }
            val n = SessionNotifications.build(this)
            if (Build.VERSION.SDK_INT >= 34) startForeground(SessionNotifications.ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(SessionNotifications.ID, n)
            if (!registered) {
                ContextCompat.registerReceiver(this, receiver, IntentFilter().apply {
                    addAction(Intent.ACTION_USER_PRESENT); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_SCREEN_OFF)
                }, ContextCompat.RECEIVER_EXPORTED) // protected system broadcasts from the OS
                registered = true
                if (Build.VERSION.SDK_INT >= 31) {
                    val listener = AudioManager.OnModeChangedListener { if (!callActive()) enforce() }
                    modeListener = listener
                    audio.addOnModeChangedListener(mainExecutor, listener)
                }
            }
            armDeadline()
            handler.removeCallbacks(graceEnd)
            val graceRemaining = repo.graceUntil() - SystemClock.elapsedRealtime()
            if (graceRemaining > 0) handler.postDelayed(graceEnd, graceRemaining)
            if (intent?.action != ACTION_GRACE) enforce()
            return START_STICKY
        } catch (e: RuntimeException) {
            finishSession("Could not enforce the session: ${e.javaClass.simpleName}. Please reopen ZenLock.")
            return START_NOT_STICKY
        }
    }
    private fun callActive() = audio.mode in setOf(AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION, AudioManager.MODE_RINGTONE)
    private fun enforce() {
        if (repo.remaining() <= 0) { finishSession(); return }
        if (!controller.isAdminActive()) { finishSession("Device Administrator was revoked."); return }
        if (callActive() || repo.graceUntil() > SystemClock.elapsedRealtime()) return
        if (!controller.lock()) finishSession("Android refused to lock the device. Check Device Administrator access.")
    }
    private fun armDeadline() {
        handler.removeCallbacks(deadline)
        handler.postDelayed(deadline, repo.remaining())
        ScheduleAlarmManager(this).armEnd()
    }
    private fun finishSession(error: String? = null) {
        repo.finish(error)
        if (error != null) SessionNotifications.attention(this, error)
        ScheduleAlarmManager(this).cancelEnd()
        cleanup()
        stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
    }
    private fun cleanup() {
        handler.removeCallbacksAndMessages(null)
        if (registered) { unregisterReceiver(receiver); registered = false }
        if (Build.VERSION.SDK_INT >= 31) modeListener?.let { audio.removeOnModeChangedListener(it) }
        modeListener = null
    }
    override fun onDestroy() {
        cleanup()
        if (repo.remaining() > 0) repo.snapshot()
        super.onDestroy()
    }
    companion object { const val ACTION_GRACE = "com.zenlock.DIALER_GRACE" }
}
class LockEnforcementReceiver(private val event: (String?) -> Unit) : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { event(intent.action) }
}
