package com.example.paysound.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.paysound.data.PreferenceManager

class NotificationInterceptorService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName

        val extras = sbn.notification?.extras ?: return
        val title = extras.getString(Notification.EXTRA_TITLE) ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: ""

        Log.d(TAG, "Notification from $pkg: $title | $text | $bigText")

        val fullText = "$title $text $bigText"
        val parsed = parsePayment(fullText) ?: return

        Log.d(TAG, "Payment detected: ${parsed.amount} ${parsed.currency}")

        val prefs = PreferenceManager.getInstance(applicationContext)
        if (prefs.isMuted()) {
            Log.d(TAG, "Muted, skipping")
            return
        }

        AudioPlaybackService.play(
            context = applicationContext,
            amount = parsed.amount,
            currency = parsed.currency.lowercase(),
            language = prefs.getVoiceLanguage().key,
            voiceType = prefs.getVoiceType().key
        )
    }

    private fun parsePayment(text: String): PaymentInfo? {
        val patterns = listOf(
            Regex("""(USD|KHR)\s*([\d,]+\.?\d*)""", RegexOption.IGNORE_CASE),
            Regex("""([\d,]+\.?\d*)\s*(USD|KHR)""", RegexOption.IGNORE_CASE),
            Regex("""\$([\d,]+\.?\d*)"""),
        )

        for (pattern in patterns) {
            val match = pattern.find(text) ?: continue
            val groups = match.groupValues
            return when {
                groups.size >= 3 && groups[1].matches(Regex("[A-Za-z]+")) -> {
                    val amount = groups[2].replace(",", "").toDoubleOrNull() ?: continue
                    PaymentInfo(amount, groups[1].uppercase())
                }
                groups.size >= 3 && groups[2].matches(Regex("[A-Za-z]+")) -> {
                    val amount = groups[1].replace(",", "").toDoubleOrNull() ?: continue
                    PaymentInfo(amount, groups[2].uppercase())
                }
                groups.size >= 2 -> {
                    val amount = groups[1].replace(",", "").toDoubleOrNull() ?: continue
                    PaymentInfo(amount, "USD")
                }
                else -> continue
            }
        }
        return null
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {}

    data class PaymentInfo(val amount: Double, val currency: String)

    companion object {
        const val TAG = "PaySoundNotif"
        const val TARGET_PACKAGE = "com.paygo24.ibank"
    }
}
