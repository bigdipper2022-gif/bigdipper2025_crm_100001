package com.example.crm.data.model

import androidx.room.TypeConverter
import java.util.Date

/**
 * Room은 기본적으로 Date 타입을 저장할 수 없으므로,
 * Long 타입(타임스탬프)으로 변환해주는 TypeConverter가 필요합니다.
 */
class DateConverter {
    @TypeConverter
    fun toDate(timestamp: Long?): Date? {
        return timestamp?.let { Date(it) }
    }

    @TypeConverter
    fun toTimestamp(date: Date?): Long? {
        return date?.time
    }
}
