package com.zenlock.platform

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.*

interface DeviceLockController {
    fun isAdminActive(): Boolean
    fun lock(): Boolean
}
class AndroidDeviceLockController(private val context: Context) : DeviceLockController {
    private val manager get() = context.getSystemService(DevicePolicyManager::class.java)
    val component get() = ComponentName(context, ZenDeviceAdminReceiver::class.java)
    override fun isAdminActive() = manager.isAdminActive(component)
    override fun lock(): Boolean = try {
        if (!isAdminActive()) false
        else if (com.zenlock.data.LockSessionRepository.get(context).graceUntil() > android.os.SystemClock.elapsedRealtime()) true
        else if (context.getSystemService(android.media.AudioManager::class.java).mode in setOf(
                android.media.AudioManager.MODE_IN_CALL, android.media.AudioManager.MODE_IN_COMMUNICATION, android.media.AudioManager.MODE_RINGTONE)) true
        else { manager.lockNow(); true }
    } catch (e: SecurityException) { false }
    fun grantIntent() = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component)
        .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "ZenLock uses only the force-lock policy to blank the screen and enforce your chosen focus timer. No data is collected.")
    fun deactivate() = manager.removeActiveAdmin(component)
}
class ZenDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onDisabled(context: Context, intent: Intent) {
        com.zenlock.data.LockSessionRepository.get(context).finish("Device Administrator was disabled. Enforcement stopped.")
        context.stopService(Intent(context, LockSessionService::class.java))
    }
}
