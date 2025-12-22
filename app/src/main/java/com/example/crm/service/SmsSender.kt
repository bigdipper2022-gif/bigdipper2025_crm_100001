package com.example.crm.service

interface SmsSender {
    fun sendMessage(phoneNumber: String, message: String)
}
