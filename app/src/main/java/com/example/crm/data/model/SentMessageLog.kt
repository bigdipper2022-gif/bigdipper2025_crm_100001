package com.example.crm.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Date

/**
 * 발송된 모든 문자 메시지의 기록을 저장하는 데이터 클래스입니다.
 *
 * @param id 자동 생성되는 고유 ID
 * @param phoneNumber 문자를 수신한 전화번호
 * @param contactName 수신자 이름
 * @param message 실제 발송된 전체 메시지 내용
 * @param templateId 사용된 메시지 템플릿의 고유 ID (재발송 방지 규칙에 사용)
 * @param sentAt 메시지가 발송된 정확한 시간
 */
@Entity(
    tableName = "sent_message_logs",
    indices = [Index(value = ["phoneNumber", "sentAt"])] // 번호 및 날짜로 조회를 빠르게 하기 위한 인덱스
)
data class SentMessageLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val phoneNumber: String,
    val contactName: String,
    val message: String,
    val templateId: String, // 예: "template_001", "template_002"
    val sentAt: Date
)
