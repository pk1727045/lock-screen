package com.zenlock.platform

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.*
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.zenlock.domain.CallMode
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
        val graceResult = intent?.let { IntentCompat.getParcelableExtra(it, EXTRA_GRACE_RESULT, ResultReceiver::class.java) }
        try {
            repo.recover()
            if (repo.remaining() <= 0 || !controller.isAdminActive()) {
                graceResult?.send(Activity.RESULT_CANCELED, Bundle.EMPTY)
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
                    val listener = AudioManager.OnModeChangedListener { enforce() }
                    modeListener = listener
                    audio.addOnModeChangedListener(mainExecutor, listener)
                }
            }
            repo.markLocked()
            armDeadline()
            if (intent?.action == ACTION_GRACE) {
                val granted = repo.activateDialerGrace()
                enforce() // schedules grace expiry and observes any already-active call before acknowledging
                graceResult?.send(if (granted) Activity.RESULT_OK else Activity.RESULT_CANCELED, Bundle.EMPTY)
            } else enforce()
            return START_STICKY
        } catch (e: RuntimeException) {
            graceResult?.send(Activity.RESULT_CANCELED, Bundle.EMPTY)
            finishSession("Could not enforce the session: ${e.javaClass.simpleName}. Please reopen ZenLock.")
            return START_NOT_STICKY
        }
    }
    private fun enforce() {
        handler.removeCallbacks(graceEnd)
        if (repo.remaining() <= 0) { finishSession(); return }
        if (!controller.isAdminActive()) { finishSession("Device Administrator was revoked."); return }
        val mode = currentCallMode(audio)
        val now = SystemClock.elapsedRealtime()
        val safety = repo.observeCallMode(mode)
        if (safety.paused(mode, now)) {
            val delay = safety.resumeAt() - now
            if (delay > 0) handler.postDelayed(graceEnd, delay)
            return
        }
        if (safety.shouldRelock(repo.state(), repo.remaining(), controller.isAdminActive(), mode, now) && !controller.lock()) finishSession("Android refused to lock the device. Check Device Administrator access.")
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
    companion object {
        const val ACTION_GRACE = "com.zenlock.DIALER_GRACE"
        const val EXTRA_GRACE_RESULT = "grace_result"
    }
}
class LockEnforcementReceiver(private val event: (String?) -> Unit) : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { event(intent.action) }
}

/** Audio mode reads require no contacts, telephony, or audio recording permission. */
fun currentCallMode(audio: AudioManager): CallMode = when (audio.mode) {
    AudioManager.MODE_IN_CALL -> CallMode.IN_CALL
    AudioManager.MODE_IN_COMMUNICATION -> CallMode.IN_COMMUNICATION
    AudioManager.MODE_RINGTONE -> CallMode.RINGTONE
    else -> CallMode.IDLE
}
