package com.example.crm

import android.content.Context
import android.telephony.SmsManager
import android.util.Log
import java.nio.charset.StandardCharsets

class RealSmsSender(private val context: Context) : SmsSender {

    override fun sendMessage(phoneNumber: String, message: String) {
        try {
            val smsManager = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }

            // Calculate message size in bytes using UTF-8 encoding which is a safe proxy for how carriers handle it.
            val messageBytes = message.toByteArray(StandardCharsets.UTF_8)

            if (messageBytes.size > 90) { // SMS/LMS Check based on byte length
                val parts = smsManager.divideMessage(message)
                smsManager.sendMultipartTextMessage(phoneNumber, null, parts, null, null)
                Log.i("RealSmsSender", "LMS (${messageBytes.size} bytes) to $phoneNumber: \"$message\"")
            } else {
                smsManager.sendTextMessage(phoneNumber, null, message, null, null)
                Log.i("RealSmsSender", "SMS (${messageBytes.size} bytes) to $phoneNumber: \"$message\"")
            }
        } catch (e: Exception) {
            Log.e("RealSmsSender", "Failed to send SMS to $phoneNumber", e)
        }
    }
}
