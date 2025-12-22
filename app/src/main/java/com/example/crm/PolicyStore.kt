package com.example.crm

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
            dailySendLimit = prefs.getInt(KEY_DAILY_LIMIT, 50), // Default to 50
            monthlySendLimit = prefs.getInt(KEY_MONTHLY_LIMIT, 1500), // Default to 1500
            blacklist = prefs.getStringSet(KEY_BLACKLIST, emptySet()) ?: emptySet(),
            isWeekendSendDisabled = prefs.getBoolean(KEY_WEEKEND_DISABLED, true)
        )
    }

    fun savePrice(price: Int) {
        prefs.edit().putInt(KEY_PRICE_PER_SMS, price).apply()
        _policyState.value = _policyState.value.copy(pricePerSms = price)
    }

    // In the future, we can add a UI to modify these limits
    fun saveLimits(daily: Int, monthly: Int) {
        prefs.edit()
            .putInt(KEY_DAILY_LIMIT, daily)
            .putInt(KEY_MONTHLY_LIMIT, monthly)
            .apply()
        _policyState.value = _policyState.value.copy(
            dailySendLimit = daily,
            monthlySendLimit = monthly
        )
    }

    companion object {
        private const val PREFS_NAME = "crm_policy_prefs"
        private const val KEY_PRICE_PER_SMS = "price_per_sms"
        private const val KEY_START_HOUR = "start_hour"
        private const val KEY_END_HOUR = "end_hour"
        private const val KEY_DAILY_LIMIT = "daily_limit"
        private const val KEY_MONTHLY_LIMIT = "monthly_limit"
        private const val KEY_BLACKLIST = "blacklist"
        private const val KEY_WEEKEND_DISABLED = "weekend_disabled"
    }
}

data class Policy(
    val pricePerSms: Int,
    val startHour: Int,
    val endHour: Int,
    val dailySendLimit: Int,
    val monthlySendLimit: Int,
    val blacklist: Set<String>,
    val isWeekendSendDisabled: Boolean
)
