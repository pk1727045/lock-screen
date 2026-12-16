package com.zenlock.ui

import android.content.*
import android.app.Activity
import android.app.KeyguardManager
import com.zenlock.domain.LockState
import android.net.Uri
import android.os.*
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.enableEdgeToEdge
import com.zenlock.platform.LockSessionService
import com.zenlock.platform.SessionStarter

class MainActivity : ComponentActivity() {
    private val vm: FocusViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ZenTheme(vm.theme) { MainApp(vm, this) } }
    }
    override fun onResume() {
        super.onResume(); vm.refresh()
        if (vm.repo.remaining() > 0) SessionStarter.start(this)
    }
}
class LockSessionActivity : ComponentActivity() {
    private val vm: FocusViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(false) }
        else @Suppress("DEPRECATION") window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        enableEdgeToEdge()
        setContent { ZenTheme(vm.theme) { LockScreen(vm, onCall = ::dial, onClose = ::finish) } }
    }
    override fun onResume() { super.onResume(); vm.refresh() }
    private var dialLaunchPending = false
    private fun dial(number: String) {
        if (dialLaunchPending) return
        val sanitized = number.filter { it.isDigit() || it in "+*#" }.take(40)
        val intent = Intent(Intent.ACTION_DIAL).apply {
            if (sanitized.isNotEmpty()) data = Uri.fromParts("tel", sanitized, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        fun launchPhone() {
            dialLaunchPending = false
            if (isFinishing || isDestroyed) return
            try { startActivity(intent) }
            catch (e: ActivityNotFoundException) { vm.report("No Phone app is installed. Use Android's emergency dialer if needed.") }
            catch (e: RuntimeException) { vm.report("Could not open the Phone app. Use Android's emergency dialer if needed.") }
        }
        fun dismissThenLaunch() {
            if (isFinishing || isDestroyed) { dialLaunchPending = false; return }
            val keyguard = getSystemService(KeyguardManager::class.java)
            if (!keyguard.isKeyguardLocked) { launchPhone(); return }
            keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { launchPhone() }
                override fun onDismissCancelled() { dialLaunchPending = false; vm.report("Unlock cancelled. No call was placed; the focus timer is still running.") }
                override fun onDismissError() { dialLaunchPending = false; vm.report("Android could not dismiss keyguard. Try again or use its emergency call button.") }
            })
        }
        if (vm.repo.remaining() > 0 && vm.repo.state() != LockState.Locked) {
            vm.report("The session is still starting. Try Call Anyone again in a moment.")
            return
        }
        dialLaunchPending = true
        // The service must acknowledge the persisted grace BEFORE prompting for credentials:
        // ACTION_USER_PRESENT may arrive before onDismissSucceeded.
        if (vm.repo.state() == LockState.Locked && vm.repo.remaining() > 0) {
            val result = object : ResultReceiver(Handler(Looper.getMainLooper())) {
                override fun onReceiveResult(resultCode: Int, resultData: Bundle?) {
                    if (resultCode == Activity.RESULT_OK) dismissThenLaunch()
                    else { dialLaunchPending = false; vm.report("Call grace could not start. Reopen Call Anyone or use Android's emergency dialer.") }
                }
            }
            try {
                startService(Intent(this, LockSessionService::class.java).setAction(LockSessionService.ACTION_GRACE)
                    .putExtra(LockSessionService.EXTRA_GRACE_RESULT, result))
            } catch (e: RuntimeException) { dialLaunchPending = false; vm.report("Could not prepare call access. Use Android's emergency dialer if needed.") }
        } else dismissThenLaunch() // Completed: no service start and no grace activation.
    }
}
