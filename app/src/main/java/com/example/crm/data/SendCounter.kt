package com.example.crm.data

import android.content.Context
import android.content.SharedPreferences
import java.util.Calendar

class SendCounter(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun incrementAndGetCounts(): Pair<Int, Int> {
        resetCountsIfNecessary()
        val daily = prefs.getInt(KEY_DAILY_COUNT, 0) + 1
        val monthly = prefs.getInt(KEY_MONTHLY_COUNT, 0) + 1
        prefs.edit()
            .putInt(KEY_DAILY_COUNT, daily)
            .putInt(KEY_MONTHLY_COUNT, monthly)
            .apply()
        return Pair(daily, monthly)
    }

    fun getCounts(): Pair<Int, Int> {
        resetCountsIfNecessary()
        val daily = prefs.getInt(KEY_DAILY_COUNT, 0)
        val monthly = prefs.getInt(KEY_MONTHLY_COUNT, 0)
        return Pair(daily, monthly)
    }

    private fun resetCountsIfNecessary() {
        val today = Calendar.getInstance()
        val lastResetDate = prefs.getLong(KEY_LAST_RESET_DATE, 0)

        if (lastResetDate == 0L) {
            // First time running
            prefs.edit().putLong(KEY_LAST_RESET_DATE, today.timeInMillis).apply()
            return
        }

        val lastResetCalendar = Calendar.getInstance().apply { timeInMillis = lastResetDate }

        val isNewDay = today.get(Calendar.DAY_OF_YEAR) != lastResetCalendar.get(Calendar.DAY_OF_YEAR) ||
                       today.get(Calendar.YEAR) != lastResetCalendar.get(Calendar.YEAR)

        val isNewMonth = today.get(Calendar.MONTH) != lastResetCalendar.get(Calendar.MONTH) ||
                         today.get(Calendar.YEAR) != lastResetCalendar.get(Calendar.YEAR)

        val editor = prefs.edit()
        var needsApply = false

        if (isNewDay) {
            editor.putInt(KEY_DAILY_COUNT, 0)
            needsApply = true
        }

        if (isNewMonth) {
            editor.putInt(KEY_MONTHLY_COUNT, 0)
            needsApply = true
        }

        if (needsApply) {
            editor.putLong(KEY_LAST_RESET_DATE, today.timeInMillis)
            editor.apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "crm_send_counter_prefs"
        private const val KEY_DAILY_COUNT = "daily_count"
        private const val KEY_MONTHLY_COUNT = "monthly_count"
        private const val KEY_LAST_RESET_DATE = "last_reset_date"
    }
}
