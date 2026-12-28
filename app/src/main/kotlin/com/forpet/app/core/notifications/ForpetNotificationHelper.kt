package com.forpet.app.core.notifications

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
import com.forpet.app.MainActivity
import com.forpet.app.R
import java.util.concurrent.atomic.AtomicInteger

data class NotificationPreferences(
    val enabled: Boolean = true,
    val bookingUpdates: Boolean = true,
    val chatMessages: Boolean = true,
    val reminders: Boolean = true,
)

object ForpetNotificationHelper {
    const val CHANNEL_BOOKINGS = "forpet_bookings"
    const val CHANNEL_CHAT = "forpet_chat"
    const val CHANNEL_REMINDERS = "forpet_reminders"
    const val EXTRA_NAVIGATE_TAB = "forpet_navigate_tab"
    const val EXTRA_BOOKING_ID = "forpet_booking_id"
    const val EXTRA_CHANNEL_ID = "forpet_channel_id"
    const val TAB_BOOKINGS = "bookings"

    @Volatile
    private var channelsInitialized = false
    private val nextId = AtomicInteger(((System.currentTimeMillis() / 1000L) % 1_000_000L).toInt() + 1000)

    fun ensureChannels(context: Context) {
        if (channelsInitialized) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val bookings = NotificationChannel(
            CHANNEL_BOOKINGS,
            "Booking updates",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Alerts when bookings are requested, confirmed, declined, or completed."
        }
        val chat = NotificationChannel(
            CHANNEL_CHAT,
            "Chat messages",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Alerts for new messages from pet owners or providers."
        }
        val reminders = NotificationChannel(
            CHANNEL_REMINDERS,
            "Visit & vaccine reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Reminders for upcoming visits and pet vaccines due soon."
        }
        manager.createNotificationChannels(listOf(bookings, chat, reminders))
        channelsInitialized = true
    }

    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun notificationIdFor(channelId: String, bookingId: String?): Int {
        if (bookingId.isNullOrBlank()) return nextId.incrementAndGet()
        val hash = ("$channelId:$bookingId").hashCode() and 0x7FFFFFFF
        return if (hash == 0) 1 else hash
    }

    fun showNotification(
        context: Context,
        channelId: String,
        title: String,
        body: String,
        notificationId: Int? = null,
        bookingId: String? = null,
    ): Boolean {
        if (!hasPermission(context)) return false
        ensureChannels(context)

        val resolvedId = notificationId ?: notificationIdFor(channelId, bookingId)
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CHANNEL_ID, channelId)
            if (channelId == CHANNEL_BOOKINGS || channelId == CHANNEL_CHAT || !bookingId.isNullOrBlank()) {
                putExtra(EXTRA_NAVIGATE_TAB, TAB_BOOKINGS)
            }
            if (!bookingId.isNullOrBlank()) {
                putExtra(EXTRA_BOOKING_ID, bookingId)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            resolvedId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_forpet)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(
                if (channelId == CHANNEL_REMINDERS) NotificationCompat.PRIORITY_DEFAULT
                else NotificationCompat.PRIORITY_HIGH,
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(resolvedId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
