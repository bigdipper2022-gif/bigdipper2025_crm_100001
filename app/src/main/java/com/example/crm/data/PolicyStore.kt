package com.example.crm.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class PolicyStore(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _policyState = MutableStateFlow(loadPolicy())
    val policyState: StateFlow<Policy> = _policyState

    private fun loadPolicy(): Policy {
        return Policy(
            pricePerSms = prefs.getInt(KEY_PRICE_PER_SMS, 7700),
            startHour = prefs.getInt(KEY_START_HOUR, 10),
            endHour = prefs.getInt(KEY_END_HOUR, 17),
            dailySendLimit = prefs.getInt(KEY_DAILY_LIMIT, 50),
            monthlySendLimit = prefs.getInt(KEY_MONTHLY_LIMIT, 1500),
            blackCustomers = prefs.getStringSet(KEY_BLACK_CUSTOMERS, emptySet()) ?: emptySet(),
            isWeekendSendDisabled = prefs.getBoolean(KEY_WEEKEND_DISABLED, true),
            lastSentGroupIndex = prefs.getInt(KEY_LAST_GROUP_INDEX, 0),
            lastSentCustomerIndexInGroup = prefs.getInt(KEY_LAST_CUSTOMER_INDEX, -1),
            isServiceRunning = prefs.getBoolean(KEY_SERVICE_RUNNING, false),
            isContactsDirty = prefs.getBoolean(KEY_CONTACTS_DIRTY, true),
            startGroupIndexOffset = prefs.getInt(KEY_START_GROUP_OFFSET, 0)
        )
    }

    fun savePrice(price: Int) {
        prefs.edit().putInt(KEY_PRICE_PER_SMS, price).apply()
        _policyState.value = _policyState.value.copy(pricePerSms = price)
    }

    fun saveServiceRunningState(isRunning: Boolean) {
        prefs.edit().putBoolean(KEY_SERVICE_RUNNING, isRunning).apply()
        _policyState.value = _policyState.value.copy(isServiceRunning = isRunning)
    }

    fun saveLastSentPosition(groupIndex: Int, customerIndex: Int) {
        prefs.edit()
            .putInt(KEY_LAST_GROUP_INDEX, groupIndex)
            .putInt(KEY_LAST_CUSTOMER_INDEX, customerIndex)
            .apply()
        _policyState.value = _policyState.value.copy(
            lastSentGroupIndex = groupIndex,
            lastSentCustomerIndexInGroup = customerIndex
        )
    }

    fun saveStartGroupOffset(offset: Int) {
        prefs.edit().putInt(KEY_START_GROUP_OFFSET, offset).apply()
        _policyState.value = _policyState.value.copy(startGroupIndexOffset = offset)
    }

    fun addCustomerToBlackCustomers(phoneNumber: String) {
        val currentBlacklist = _policyState.value.blackCustomers.toMutableSet()
        currentBlacklist.add(phoneNumber)
        prefs.edit().putStringSet(KEY_BLACK_CUSTOMERS, currentBlacklist).apply()
        _policyState.value = _policyState.value.copy(blackCustomers = currentBlacklist)
    }

    fun removeCustomerFromBlackCustomers(phoneNumber: String) {
        val currentBlacklist = _policyState.value.blackCustomers.toMutableSet()
        currentBlacklist.remove(phoneNumber)
        prefs.edit().putStringSet(KEY_BLACK_CUSTOMERS, currentBlacklist).apply()
        _policyState.value = _policyState.value.copy(blackCustomers = currentBlacklist)
    }

    fun setContactsDirty(isDirty: Boolean) {
        prefs.edit().putBoolean(KEY_CONTACTS_DIRTY, isDirty).apply()
        _policyState.value = _policyState.value.copy(isContactsDirty = isDirty)
    }

    companion object {
        private const val PREFS_NAME = "crm_policy_prefs"
        private const val KEY_PRICE_PER_SMS = "price_per_sms"
        private const val KEY_START_HOUR = "start_hour"
        private const val KEY_END_HOUR = "end_hour"
        private const val KEY_DAILY_LIMIT = "daily_limit"
        private const val KEY_MONTHLY_LIMIT = "monthly_limit"
        private const val KEY_BLACK_CUSTOMERS = "black_customers" // 키 이름 변경
        private const val KEY_WEEKEND_DISABLED = "weekend_disabled"
        private const val KEY_LAST_GROUP_INDEX = "last_group_index"
        private const val KEY_LAST_CUSTOMER_INDEX = "last_customer_index"
        private const val KEY_SERVICE_RUNNING = "service_running"
        private const val KEY_CONTACTS_DIRTY = "contacts_dirty"
        private const val KEY_START_GROUP_OFFSET = "start_group_offset"
    }
}

data class Policy(
    val pricePerSms: Int,
    val startHour: Int,
    val endHour: Int,
    val dailySendLimit: Int,
    val monthlySendLimit: Int,
    val blackCustomers: Set<String>,
    val isWeekendSendDisabled: Boolean,
    val lastSentGroupIndex: Int,
    val lastSentCustomerIndexInGroup: Int,
    val isServiceRunning: Boolean,
    val isContactsDirty: Boolean,
    val startGroupIndexOffset: Int
)
