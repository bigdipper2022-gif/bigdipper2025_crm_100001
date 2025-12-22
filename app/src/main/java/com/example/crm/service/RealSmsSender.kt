package com.example.crm.service

import android.content.Context
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import java.nio.charset.Charset

class RealSmsSender(private val context: Context) : SmsSender {

    override fun sendMessage(phoneNumber: String, message: String) {
        try {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }

            val messageBytes = message.toByteArray(Charset.forName("UTF-8"))
            val byteLength = messageBytes.size

            if (byteLength <= 2000) {
                smsManager.sendTextMessage(phoneNumber, null, message, null, null)
                val type = if (byteLength <= 90) "SMS" else "LMS"
                Log.i("RealSmsSender", "$type ($byteLength bytes) to $phoneNumber: \"$message\"")
            } else {
                val parts = smsManager.divideMessage(message)
                smsManager.sendMultipartTextMessage(phoneNumber, null, parts, null, null)
                Log.w(
                    "RealSmsSender",
                    "Message exceeds 2000 bytes, sending as MMS. ($byteLength bytes) to $phoneNumber"
                )
            }
        } catch (e: Exception) {
            Log.e("RealSmsSender", "Failed to send SMS to $phoneNumber", e)
        }
    }
}
