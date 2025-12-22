package com.example.crm

import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

class MessageGenerator(private val policyStore: PolicyStore) {

    // High-quality, multi-line message templates based on the specification
    private val messageTemplates = listOf(
        """{contactName} 대표님, 빅디퍼입니다.
{month}월 요소수 가격을 안내해 드립니다.

■ {month}월 특별 단가
* 10L 1개: {price}원
* 1팔렛트(75개): {palletPrice}원
(부가세/배송비 포함)

재고 소진 전 연락주세요.

고객지원: 010-5487-3335
(주)빅디퍼
https://ureasolution.co.kr/""",
        """(광고) {contactName} 사장님!
따뜻한 {month}월, 빅디퍼에서 요소수 특별가 프로모션을 시작합니다.

▶ {month}월 한정 가격
- 10L 1개: {price}원
- 1팔렛트(75개): {palletPrice}원
(VAT 및 운송비 포함)

지금 바로 전화주문 가능합니다.
HP: 010-5487-3335
TEL: 02-6092-3335

(주)빅디퍼
https://ureasolution.co.kr/"""
    )

    fun generateMessage(contactName: String): String {
        val policy = policyStore.policyState.value
        val currentMonth = Calendar.getInstance().get(Calendar.MONTH) + 1
        
        // Calculate and format prices dynamically
        val unitPrice = policy.pricePerSms
        val palletPrice = unitPrice * 75
        val formattedUnitPrice = NumberFormat.getNumberInstance(Locale.KOREA).format(unitPrice)
        val formattedPalletPrice = NumberFormat.getNumberInstance(Locale.KOREA).format(palletPrice)

        // Select a random template
        val template = messageTemplates.random(Random(System.nanoTime()))

        // Replace all placeholders
        return template
            .replace("{contactName}", contactName)
            .replace("{month}", currentMonth.toString())
            .replace("{price}", formattedUnitPrice)
            .replace("{palletPrice}", formattedPalletPrice)
    }
}
