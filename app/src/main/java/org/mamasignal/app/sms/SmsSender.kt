package org.mamasignal.app.sms

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

/**
 * Sends alert messages. With the SEND_SMS permission the message goes straight out;
 * without it the phone's messaging app opens with the message filled in, and the health worker presses send.
 * Returns the outbox status: SENT, OPENED_SMS_APP or FAILED.
 */
class SmsSender(private val context: Context) {

    fun send(to: String, body: String): String {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            return try {
                val manager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION") SmsManager.getDefault()
                }
                manager.sendMultipartTextMessage(to, null, manager.divideMessage(body), null, null)
                "SENT"
            } catch (e: Exception) {
                openSmsApp(to, body)
            }
        }
        return openSmsApp(to, body)
    }

    private fun openSmsApp(to: String, body: String): String = try {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$to"))
            .putExtra("sms_body", body)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        "OPENED_SMS_APP"
    } catch (e: Exception) {
        "FAILED"
    }
}
