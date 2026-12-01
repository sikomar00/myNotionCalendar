package com.ysdoing.notioncal.feature.ledger

/**
 * AX-07 한 줄 입력: 내용 칸에 '점심 12000 식비'처럼 적으면 금액·대분류·내용으로 나눈다.
 * - 금액: 숫자로만 된 첫 낱말(쉼표·'원' 허용, 예: 12,000원).
 * - 대분류: 지금 고를 수 있는 대분류 이름과 똑같은 낱말.
 * - 나머지 낱말은 순서대로 내용이 된다.
 * 금액도 대분류도 없으면 null(적은 그대로 내용).
 */
object LedgerLine {
    data class Parsed(val amount: Long?, val category: String?, val title: String)

    private val amountToken = Regex("""^[0-9][0-9,]*원?$""")

    fun parse(text: String, categories: List<String>): Parsed? {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        var amount: Long? = null
        var category: String? = null
        val rest = mutableListOf<String>()
        for (word in words) {
            when {
                amount == null && amountToken.matches(word) -> amount = word.filter(Char::isDigit).take(MAX_DIGITS).toLongOrNull()
                category == null && word in categories -> category = word
                else -> rest += word
            }
        }
        if (amount == null && category == null) return null
        return Parsed(amount?.takeIf { it > 0 }, category, rest.joinToString(" "))
    }

    private const val MAX_DIGITS = 12
}
