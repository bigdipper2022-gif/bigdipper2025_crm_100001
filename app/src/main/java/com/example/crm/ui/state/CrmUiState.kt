package com.example.crm.ui.state

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LogEntry(
    val timestamp: Date = Date(),
    val message: String,
    val isError: Boolean = false
) {
    fun formattedTime(): String =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(timestamp)
}

data class CrmUiState(
    val isRunning: Boolean = false,
    val serviceStatus: String = "중지됨",
    val isRealSendMode: Boolean = false,
    val smsFeatureAvailable: Boolean = true,

    val dailySentCount: Int = 0,
    val monthlySentCount: Int = 0,
    val dailySendLimit: Int = 50,
    val monthlySendLimit: Int = 1500,

    val pricePerUnitInput: String = "7700",
    val formattedPricePerUnit: String = "7,700원",
    val pricePerPallet: Long = 7700L * 75,

    // Log System
    val logEntries: List<LogEntry> = listOf(LogEntry(message = "앱 준비 완료. 권한을 확인해주세요.")),
    val logSearchQuery: String = "",

    // Dirty & Blackcustomer & Group
    val isContactsDirty: Boolean = true,
    val blackCustomers: Set<String> = emptySet(), // 용어 변경
    val contactGroups: List<String> = emptyList(),
    val selectedStartGroup: String = "",
) {
    val filteredLogEntries: List<LogEntry>
        get() = if (logSearchQuery.isBlank()) {
            logEntries
        } else {
            logEntries.filter { it.message.contains(logSearchQuery, ignoreCase = true) }
        }
}
