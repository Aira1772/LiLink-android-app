package top.lilink.app.core.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import top.lilink.app.MainActivity
import top.lilink.app.R

/**
 * The only user-visible output of the reminder. Copy stays deliberately generic: the notification is
 * rendered on the lock screen, so it must not name the partner or expose contact details (§6.4).
 */
object RevealNotifier {
    const val CHANNEL_ID = "reveal"
    private const val NOTIFICATION_ID = 1001

    /** Idempotent; also called from `Application.onCreate` so the channel exists before any tap. */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reveal_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.reveal_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    /** Returns false when the notification could not be posted (permission denied). */
    fun show(context: Context, revealAt: Long, now: Long = System.currentTimeMillis()): Boolean {
        if (!canPost(context)) {
            Log.d("LiLink.Reminder", "notification skipped: posting not allowed")
            return false
        }
        ensureChannel(context)

        val body = if (now < revealAt) {
            context.getString(R.string.reveal_notification_before)
        } else {
            context.getString(R.string.reveal_notification_now)
        }
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.reveal_notification_title))
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (error: SecurityException) {
            // Permission revoked between the check and the post; degrade to the in-app countdown.
            false
        }
    }
}
