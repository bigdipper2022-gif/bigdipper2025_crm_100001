package com.example.crm.service

import android.util.Log

class FakeSmsSender : SmsSender {

    override fun sendMessage(phoneNumber: String, message: String) {
        // This is a fake sender, so it only logs the action.
        // It does not send a real SMS.
        Log.i("FakeSmsSender", "[TEST MODE] SMS to $phoneNumber: \"$message\"")
    }
}
