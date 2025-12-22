package com.example.crm.service

import com.example.crm.data.PolicyStore
import com.example.crm.data.dao.SentMessageLogDao
import com.example.crm.data.model.Contact
import java.nio.charset.Charset
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

data class MessageTemplate(val id: String, val tone: String, val content: String)

class MessageGenerator(
    private val policyStore: PolicyStore,
    private val logDao: SentMessageLogDao
) {

    private val allTemplates = listOf(
        MessageTemplate(
            "T001",
            "tone_A",
            """{contactName} 대표님, 빅디퍼입니다.\n{month}월 요소수 가격을 안내해 드립니다.\n\n■ {month}월 특별 단가\n* 10L 1개: {price}원\n* 1팔렛트(75개): {palletPrice}원\n(부가세/배송비 포함)\n\n재고 소진 전 연락주세요.\n\n{signature}"""
        ),
        MessageTemplate(
            "T002",
            "tone_B",
            """(광고) {contactName} 사장님!\n따뜻한 {month}월, 빅디퍼에서 요소수 특별가 프로모션을 시작합니다.\n\n▶ {month}월 한정 가격\n- 10L 1개: {price}원\n- 1팔렛트(75개): {palletPrice}원\n(VAT 및 운송비 포함)\n\n지금 바로 전화주문 가능합니다.\n{signature}"""
        )
    )

    private val signature = """\n\n고객지원: 010-5487-3335\n(주)빅디퍼\nhttps://ureasolution.co.kr"""

    suspend fun generateMessage(contact: Contact): Pair<String, String>? {
        val sixtyDaysAgo = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -60) }.time
        val fourteenDaysAgo = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -14) }.time

        val recentLogs = logDao.getLogsForPhoneNumberSince(contact.phoneNumber, sixtyDaysAgo)

        val usedTemplateIdsIn60Days = recentLogs.map { it.templateId }.toSet()
        val usedTonesIn14Days = recentLogs.filter { it.sentAt.after(fourteenDaysAgo) }
            .mapNotNull { findTemplateById(it.templateId)?.tone }.toSet()

        val eligibleTemplates = allTemplates.filter {
            !usedTemplateIdsIn60Days.contains(it.id) && !usedTonesIn14Days.contains(it.tone)
        }

        val chosenTemplate = eligibleTemplates.randomOrNull() ?: allTemplates.firstOrNull()
        if (chosenTemplate == null) return null

        val policy = policyStore.policyState.value
        val currentMonth = Calendar.getInstance().get(Calendar.MONTH) + 1
        
        val unitPrice = policy.pricePerSms
        val palletPrice = unitPrice * 75L
        val formattedUnitPrice =
            NumberFormat.getNumberInstance(Locale.KOREA).format(unitPrice.toLong())
        val formattedPalletPrice = NumberFormat.getNumberInstance(Locale.KOREA).format(palletPrice)

        var message = chosenTemplate.content
            .replace("{contactName}", contact.name)
            .replace("{month}", currentMonth.toString())
            .replace("{price}", formattedUnitPrice)
            .replace("{palletPrice}", formattedPalletPrice)
            .replace("{signature}", "")

        message = truncateBytes(message, signature, 2000)

        return Pair(message, chosenTemplate.id)
    }

    private fun truncateBytes(body: String, signature: String, maxBytes: Int): String {
        val charset = Charset.forName("UTF-8")
        val signatureBytes = signature.toByteArray(charset)
        val maxBodyBytes = maxBytes - signatureBytes.size

        var bodyBytes = body.toByteArray(charset)
        if (bodyBytes.size <= maxBodyBytes) {
            return body + signature
        }

        var truncatedBody = body
        while (bodyBytes.size > maxBodyBytes - 3) {
            truncatedBody = truncatedBody.dropLast(1)
            bodyBytes = truncatedBody.toByteArray(charset)
        }
        return truncatedBody + "..." + signature
    }

    private fun findTemplateById(id: String): MessageTemplate? {
        return allTemplates.find { it.id == id }
    }
}
