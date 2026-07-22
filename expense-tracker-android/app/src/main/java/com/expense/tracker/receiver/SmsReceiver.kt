package com.expense.tracker.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.util.Log
import androidx.core.app.NotificationCompat
import com.expense.tracker.model.SmsParseRequest
import com.expense.tracker.network.ApiClient
import com.expense.tracker.parser.SmsParserUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * SmsReceiver — BroadcastReceiver for incoming SMS messages.
 *
 * Lifecycle:
 *   1. Android delivers SMS_RECEIVED intent (even when app is background/killed)
 *   2. We filter: only process debit transaction SMS (reject OTPs, promos)
 *   3. Quick local parse to show an immediate notification
 *   4. Send full SMS text to Spring Boot API via Retrofit
 *   5. On success → show "Expense added" notification
 *   6. On duplicate → show "Already recorded" notification
 *   7. On network failure → show "Could not sync" notification
 */
class SmsReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "SmsReceiver"
        private const val CHANNEL_ID = "expense_sms_channel"
        private const val NOTIFICATION_ID_BASE = 1000
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        // Extract SMS messages from the intent
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // Combine multi-part SMS into single string
        val smsText = messages.joinToString("") { it.messageBody ?: "" }
        val sender  = messages[0]?.originatingAddress ?: "Unknown"

        Log.d(TAG, "SMS received from $sender: ${smsText.take(80)}")

        // ── Quick local filter ────────────────────────────────────
        if (!SmsParserUtil.isTransactionSms(smsText)) {
            Log.d(TAG, "SMS rejected (not a transaction): ${smsText.take(50)}")
            return
        }

        // ── Local parse for immediate notification ────────────────
        val localParsed = SmsParserUtil.parse(smsText)
        if (localParsed != null) {
            showNotification(
                context,
                title  = "💸 New Expense Detected",
                message = "₹${localParsed.amount} at ${localParsed.merchant} — syncing…",
                notifId = NOTIFICATION_ID_BASE + smsText.hashCode()
            )
        }

        // ── Send to Spring Boot API via Coroutine ─────────────────
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val api = ApiClient.getService(appContext)
                val request = SmsParseRequest(smsText = smsText, deviceId = getDeviceId(appContext))
                val response = api.parseSms(request)

                when {
                    response.isSuccessful -> {
                        val tx = response.body()
                        Log.i(TAG, "Transaction saved: id=${tx?.id}, name=${tx?.name}, amount=${tx?.amount}")
                        showNotification(
                            context    = appContext,
                            title      = "✅ Expense Added",
                            message    = "₹${tx?.amount} at ${tx?.name} (${tx?.category}) recorded automatically.",
                            notifId    = NOTIFICATION_ID_BASE + smsText.hashCode()
                        )
                    }
                    response.code() == 409 -> {
                        // Duplicate — already recorded
                        Log.w(TAG, "Duplicate transaction, skipped.")
                        showNotification(
                            context = appContext,
                            title   = "ℹ️ Already Recorded",
                            message = "This transaction was already in your expense tracker.",
                            notifId = NOTIFICATION_ID_BASE + smsText.hashCode()
                        )
                    }
                    else -> {
                        Log.e(TAG, "API error: ${response.code()} — ${response.errorBody()?.string()}")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Network error sending SMS to API: ${e.message}", e)
                showNotification(
                    context = appContext,
                    title   = "⚠️ Sync Failed",
                    message = "Could not sync expense. Open the app to retry.",
                    notifId = NOTIFICATION_ID_BASE + smsText.hashCode()
                )
            }
        }
    }

    // ── Notification helper ───────────────────────────────────────

    private fun showNotification(context: Context, title: String, message: String, notifId: Int) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Create notification channel (required on Android 8+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Expense SMS Tracking",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications for auto-detected bank transactions"
            }
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        manager.notify(notifId, notification)
    }

    private fun getDeviceId(context: Context): String {
        return context.getSharedPreferences("expense_tracker_prefs", Context.MODE_PRIVATE)
            .getString("device_id", "android-device") ?: "android-device"
    }
}
