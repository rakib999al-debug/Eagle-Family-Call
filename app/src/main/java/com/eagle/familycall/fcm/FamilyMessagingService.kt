package com.eagle.familycall.fcm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.eagle.familycall.MainActivity
import com.eagle.familycall.data.FamilyRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class FamilyMessagingService : FirebaseMessagingService() {

    companion object {
        const val CALL_CHANNEL_ID = "eagle_call_channel"
        const val EXTRA_INCOMING_CALL_ID = "incoming_call_id"
        const val EXTRA_INCOMING_CALLER_NAME = "incoming_caller_name"
        const val EXTRA_INCOMING_CALLER_ID = "incoming_caller_id"
        const val EXTRA_INCOMING_CALL_TYPE = "incoming_call_type"
        private const val PREFS_NAME = "eagle_fcm_dedup"
        private const val MAX_CALL_AGE_MS = 65_000L
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val type = data["type"] ?: "incoming_call"
        val callId = data["callId"] ?: return

        if (type == "call_cancelled" || data["status"] in listOf("ended", "rejected", "missed")) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancel(callId.hashCode())
            return
        }

        val sentTimestamp = data["timestamp"]?.toLongOrNull() ?: System.currentTimeMillis()
        if (System.currentTimeMillis() - sentTimestamp > MAX_CALL_AGE_MS) {
            return
        }

        if (wasCallAlreadyNotified(callId)) return
        markCallNotified(callId)

        val callerId = data["callerId"] ?: ""
        val callerName = data["callerName"] ?: "Family Member"
        val callType = data["callType"] ?: "audio"

        showCallNotification(callId, callerId, callerName, callType)
    }

    private fun wasCallAlreadyNotified(callId: String): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("notified_$callId", false)
    }

    private fun markCallNotified(callId: String) {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean("notified_$callId", true).apply()
    }

    private fun showCallNotification(
        callId: String,
        callerId: String,
        callerName: String,
        callType: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CALL_CHANNEL_ID,
            "Incoming Family Calls",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Incoming voice and video calls from family"
            enableVibration(true)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                null
            )
        }
        notificationManager.createNotificationChannel(channel)

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_INCOMING_CALL_ID, callId)
            putExtra(EXTRA_INCOMING_CALLER_ID, callerId)
            putExtra(EXTRA_INCOMING_CALLER_NAME, callerName)
            putExtra(EXTRA_INCOMING_CALL_TYPE, callType)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            callId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callLabel = if (callType == "video") "video" else "voice"
        val notification = NotificationCompat.Builder(this, CALL_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_phone_call)
            .setContentTitle("Incoming Eagle $callLabel call")
            .setContentText("$callerName is calling you...")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setFullScreenIntent(pendingIntent, true)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setTimeoutAfter(MAX_CALL_AGE_MS)
            .build()

        notificationManager.notify(callId.hashCode(), notification)
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        FamilyRepository.saveFcmTokenDirect(token)
    }
}
