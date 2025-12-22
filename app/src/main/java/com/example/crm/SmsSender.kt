package com.example.crm

interface SmsSender {
    fun sendMessage(phoneNumber: String, message: String)
}
