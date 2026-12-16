package com.zenlock.platform

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.zenlock.R
import com.zenlock.data.LockSessionRepository
import com.zenlock.domain.DurationMath
import com.zenlock.ui.LockSessionActivity
import com.zenlock.ui.MainActivity

object SessionNotifications {
    const val ID = 24
    private const val CHANNEL = "lock_session_channel"
    private fun channels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Active focus session", NotificationManager.IMPORTANCE_LOW).apply { setSound(null, null); enableVibration(false); setShowBadge(false) })
        nm.createNotificationChannel(NotificationChannel("schedule_attention", "Schedule needs attention", NotificationManager.IMPORTANCE_HIGH))
    }
    fun allowed(c: Context): Boolean = c.getSystemService(NotificationManager::class.java).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    fun build(c: Context): Notification {
        channels(c)
        val repo = LockSessionRepository.get(c)
        val open = PendingIntent.getActivity(c, 1, Intent(c, LockSessionActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val deleted = PendingIntent.getBroadcast(c, 2, Intent(c, NotificationDismissedReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_notification).setContentTitle("A little space to focus")
            .setContentText("Remaining ${DurationMath.format(repo.remaining())}")
            .setWhen(System.currentTimeMillis() + repo.remaining()).setUsesChronometer(true).setChronometerCountDown(true)
            .setOngoing(true).setSilent(true).setOnlyAlertOnce(true).setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(open).setDeleteIntent(deleted).setVisibility(NotificationCompat.VISIBILITY_PUBLIC).build()
    }
    fun repost(c: Context) {
        if (LockSessionRepository.get(c).remaining() > 0 && allowed(c)) c.getSystemService(NotificationManager::class.java).notify(ID, build(c))
    }
    fun attention(c: Context, message: String) {
        channels(c)
        // This is best-effort when notification permission is denied; the error is also persisted for Home.
        if (!allowed(c)) return
        val open = PendingIntent.getActivity(c, 3, Intent(c, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        c.getSystemService(NotificationManager::class.java).notify(25, NotificationCompat.Builder(c, "schedule_attention")
            .setSmallIcon(R.drawable.ic_notification).setContentTitle("ZenLock needs your attention").setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message)).setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).setContentIntent(open).build())
    }
}
class NotificationDismissedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { SessionNotifications.repost(context) }
}
