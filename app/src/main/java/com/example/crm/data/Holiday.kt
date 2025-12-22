package com.example.crm.data

import com.ibm.icu.util.ChineseCalendar
import java.util.Calendar

/**
 * 대한민국의 법정 공휴일을 관리하는 객체
 */
object KoreanHolidays {

    private val solarHolidays = setOf(
        "01-01", "03-01", "05-05", "06-06", "08-15", "10-03", "10-09", "12-25"
    )

    private val lunarHolidays = setOf(
        "01-01", // 설날
        "08-15"  // 추석
    )
    private val lunarBuddhaBirthday = "04-08"

    fun isHoliday(cal: Calendar): Boolean {
        // 1. 양력 공휴일 확인
        val solarDate =
            String.format("%02d-%02d", cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
        if (solarHolidays.contains(solarDate)) return true

        // 2. 음력 공휴일 확인
        val lunarCal = ChineseCalendar().apply { time = cal.time }
        val lunarMonth = lunarCal.get(ChineseCalendar.MONTH) + 1
        val lunarDay = lunarCal.get(ChineseCalendar.DAY_OF_MONTH)
        val lunarDate = String.format("%02d-%02d", lunarMonth, lunarDay)

        if (lunarDate == lunarBuddhaBirthday) return true

        // 3. 설날/추석 연휴 확인
        if (lunarHolidays.contains(lunarDate)) return true // 설날, 추석 당일

        val yesterday = cal.clone() as Calendar
        yesterday.add(Calendar.DAY_OF_YEAR, -1)
        val lunarYesterday = ChineseCalendar().apply { time = yesterday.time }
        val lunarYesterdayStr = String.format(
            "%02d-%02d",
            lunarYesterday.get(ChineseCalendar.MONTH) + 1,
            lunarYesterday.get(ChineseCalendar.DAY_OF_MONTH)
        )
        if (lunarHolidays.contains(lunarYesterdayStr)) return true // 설날/추석 다음날

        val tomorrow = cal.clone() as Calendar
        tomorrow.add(Calendar.DAY_OF_YEAR, 1)
        val lunarTomorrow = ChineseCalendar().apply { time = tomorrow.time }
        val lunarTomorrowStr = String.format(
            "%02d-%02d",
            lunarTomorrow.get(ChineseCalendar.MONTH) + 1,
            lunarTomorrow.get(ChineseCalendar.DAY_OF_MONTH)
        )
        return lunarHolidays.contains(lunarTomorrowStr) // 설날/추석 전날
    }
}
