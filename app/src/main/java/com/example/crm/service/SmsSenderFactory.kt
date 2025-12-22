package com.example.crm.service

import android.content.Context

object SmsSenderFactory {

    // This flag can be controlled by a setting in the UI in the future.
    private var isTestMode = true

    fun create(context: Context): SmsSender {
        return if (isTestMode) {
            FakeSmsSender()
        } else {
            RealSmsSender(context)
        }
    }

    fun setTestMode(isTest: Boolean) {
        isTestMode = isTest
    }

    fun isTestMode(): Boolean {
        return isTestMode
    }
}
