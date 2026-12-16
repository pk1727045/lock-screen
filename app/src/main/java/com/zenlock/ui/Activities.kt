package com.zenlock.ui

import android.content.*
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
    private fun dial() {
        val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            if (vm.repo.remaining() > 0) {
                vm.repo.grantDialerGrace()
                startService(Intent(this, LockSessionService::class.java).setAction(LockSessionService.ACTION_GRACE))
            }
            startActivity(dial)
        } catch (e: ActivityNotFoundException) { vm.report("No dialer is installed. The system emergency dialer remains available on the keyguard.") }
        catch (e: RuntimeException) { vm.report("Could not open the dialer. Use the system emergency call button.") }
    }
}
