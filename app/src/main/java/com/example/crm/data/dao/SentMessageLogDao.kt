package com.example.crm.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.crm.data.model.SentMessageLog
import java.util.Date

@Dao
interface SentMessageLogDao {

    @Insert
    suspend fun insert(log: SentMessageLog)

    @Query("SELECT * FROM sent_message_logs WHERE phoneNumber = :phoneNumber AND sentAt >= :since ORDER BY sentAt DESC LIMIT 1")
    suspend fun getLatestLogForPhoneNumber(phoneNumber: String, since: Date): SentMessageLog?

    @Query("SELECT * FROM sent_message_logs WHERE phoneNumber = :phoneNumber ORDER BY sentAt DESC")
    suspend fun getLogsForPhoneNumber(phoneNumber: String): List<SentMessageLog>

    /**
     * 특정 전화번호에 대해 지정된 날짜 이후의 모든 발송 기록을 조회합니다.
     * 스팸 회피 규칙(최근 사용 템플릿/톤 분석)에 사용됩니다.
     */
    @Query("SELECT * FROM sent_message_logs WHERE phoneNumber = :phoneNumber AND sentAt >= :since ORDER BY sentAt DESC")
    suspend fun getLogsForPhoneNumberSince(phoneNumber: String, since: Date): List<SentMessageLog>
}
