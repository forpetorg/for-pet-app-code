package com.forpet.app.core.notifications

import android.util.Log
import com.forpet.app.data.firebase.FirebaseClient
import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

/**
 * Handles Firebase Cloud Messaging pushes so booking alerts arrive even when
 * the app is closed or swiped away.
 */
class ForpetMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = FirebaseClient.auth.currentUser?.uid ?: return
        saveTokenDocument(uid, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title
            ?: message.data["title"]
            ?: "forpet update"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: return
        val bookingId = message.data["bookingId"]?.takeIf { it.isNotBlank() }
        val channelId = message.data["channelId"]?.takeIf { it.isNotBlank() }
            ?: ForpetNotificationHelper.CHANNEL_BOOKINGS
        // #91: Respect user-muted notification categories before displaying a push.
        if (!isChannelEnabled(this, channelId)) return
        ForpetNotificationHelper.showNotification(
            context = this,
            channelId = channelId,
            title = title,
            body = body,
            notificationId = ForpetNotificationHelper.notificationIdFor(channelId, bookingId),
            bookingId = bookingId,
        )
    }

    companion object {
        private const val TAG = "ForpetFcm"
        private const val PREFS_NAME = "forpet_notif_prefs"

        fun saveChannelPrefs(context: android.content.Context, pref: NotificationPreferences) {
            context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
                .edit()
                .putBoolean("enabled", pref.enabled)
                .putBoolean("bookingUpdates", pref.bookingUpdates)
                .putBoolean("chatMessages", pref.chatMessages)
                .putBoolean("reminders", pref.reminders)
                .apply()
        }

        fun isChannelEnabled(context: android.content.Context, channelId: String): Boolean {
            val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            if (!prefs.getBoolean("enabled", true)) return false
            return when (channelId) {
                ForpetNotificationHelper.CHANNEL_CHAT -> prefs.getBoolean("chatMessages", true)
                ForpetNotificationHelper.CHANNEL_REMINDERS -> prefs.getBoolean("reminders", true)
                else -> prefs.getBoolean("bookingUpdates", true)
            }
        }

        private fun tokenDocId(token: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }.take(32)
        }

        fun saveTokenDocument(uid: String, token: String) {
            if (uid.isBlank() || token.length < 20) return
            val payload = hashMapOf(
                "token" to token,
                "platform" to "android",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            FirebaseClient.firestore
                .collection("users")
                .document(uid)
                .collection("fcmTokens")
                .document(tokenDocId(token))
                .set(payload)
                .addOnFailureListener { err ->
                    Log.w(TAG, "Failed to sync FCM token: ${err.message}")
                }
        }

        suspend fun syncCurrentToken(uid: String) {
            runCatching {
                val token = Firebase.messaging.token.await()
                saveTokenDocument(uid, token)
            }.onFailure { err ->
                Log.w(TAG, "Could not fetch FCM token: ${err.message}")
            }
        }

        suspend fun removeCurrentToken(uid: String) {
            if (uid.isBlank()) return
            runCatching {
                val token = Firebase.messaging.token.await()
                if (token.isBlank()) return
                FirebaseClient.firestore
                    .collection("users")
                    .document(uid)
                    .collection("fcmTokens")
                    .document(tokenDocId(token))
                    .delete()
                    .await()
            }.onFailure { err ->
                Log.w(TAG, "Failed to delete FCM token on sign-out: ${err.message}")
            }
        }
    }
}
