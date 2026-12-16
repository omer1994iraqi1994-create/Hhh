package com.example.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class SignalNotificationManager(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "asiacell_signal_alerts"
        private const val NOTIF_WEAK_ID = 1001
        private const val NOTIF_IMPROVED_ID = 1002
        private const val NOTIF_CONNECTIVITY_ID = 1003
    }

    init {
        ensureChannel()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
            }
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun notifyWeakSignal(dbm: Int, networkLabel: String) {
        postNotification(
            id = NOTIF_WEAK_ID,
            title = "تنبيه: ضعف إشارة الشبكة ($networkLabel)",
            message = "انخفضت قوة الإشارة إلى $dbm dBm. جرّب الاقتراب من نافذة أو استخدام مستشار المكان.",
        )
    }

    fun notifySignalImproved(dbm: Int, networkLabel: String) {
        postNotification(
            id = NOTIF_IMPROVED_ID,
            title = "تحسن ملحوظ في الإشارة ($networkLabel)",
            message = "ارتفعت جودة الاستقبال الحالية إلى $dbm dBm.",
        )
    }

    fun notifyConnectivityChanged(connected: Boolean) {
        if (connected) {
            postNotification(
                id = NOTIF_CONNECTIVITY_ID,
                title = "عودة اتصال الإنترنت",
                message = "تم التحقق من استعادة اتصال الإنترنت بنجاح.",
            )
        } else {
            postNotification(
                id = NOTIF_CONNECTIVITY_ID,
                title = "انقطاع اتصال الإنترنت",
                message = "تعذر الوصول للإنترنت حالياً. افحص بيانات الجوال أو شريحة آسياسيل.",
            )
        }
    }

    private fun postNotification(id: Int, title: String, message: String) {
        if (!hasNotificationPermission()) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
        }
    }
}
