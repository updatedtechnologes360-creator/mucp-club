package com.example.model

import java.util.Calendar

enum class MonthlyDuesStanding(val label: String) {
    DUE("বাকি আছে"),
    UP_TO_DATE("হালনাগাদ"),
    ADVANCE("অগ্রিম পরিশোধিত"),
    INACTIVE("নিষ্ক্রিয়")
}

data class MemberMonthlyStatus(
    val member: ClubMember,
    val expectedMonthKeys: List<String>,
    val paidMonthKeys: Set<String>,
    val dueMonthKeys: List<String>,
    val advanceMonthKeys: List<String>,
    val dueAmount: Double,
    val advanceAmount: Double,
    val totalPaidMonthsCount: Int,
    val standing: MonthlyDuesStanding
)

object MonthlyDuesCalculator {

    private val banglaMonthsShort = listOf(
        "জানু", "ফেব্রু", "মার্চ", "এপ্রি", "মে", "জুন",
        "জুলা", "আগ", "সেপ্টে", "অক্টো", "নভে", "ডিসে"
    )

    private val banglaDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun toBanglaDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(banglaDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatMonthLabel(ymKey: String): String {
        val parsed = parseYearMonth(ymKey) ?: return ymKey
        val monthName = banglaMonthsShort.getOrElse(parsed.second - 1) { ymKey }
        return "$monthName ${toBanglaDigits(parsed.first.toString())}"
    }

    fun currentYearMonthKey(): String {
        val cal = Calendar.getInstance()
        return formatYearMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun formatYearMonthKey(year: Int, month: Int): String =
        "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}"

    fun parseYearMonth(raw: String): Pair<Int, Int>? {
        val trimmed = raw.trim()
        val match = Regex("""^(\d{4})-(\d{1,2})""").find(trimmed) ?: return null
        val y = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        if (m !in 1..12 || y < 2000 || y > 2100) return null
        return y to m
    }

    fun addMonths(ymKey: String, delta: Int): String {
        val (y, m) = parseYearMonth(ymKey) ?: return ymKey
        val total = y * 12 + (m - 1) + delta
        val newYear = total / 12
        val newMonth = (total % 12) + 1
        return formatYearMonthKey(newYear, newMonth)
    }

    fun monthsRange(startYm: String, endYm: String, maxMonths: Int = 120): List<String> {
        val start = parseYearMonth(startYm) ?: return emptyList()
        val end = parseYearMonth(endYm) ?: return emptyList()
        val startIdx = start.first * 12 + (start.second - 1)
        val endIdx = end.first * 12 + (end.second - 1)
        if (endIdx < startIdx) return emptyList()
        val count = (endIdx - startIdx + 1).coerceAtMost(maxMonths)
        return (0 until count).map { offset ->
            val idx = startIdx + offset
            formatYearMonthKey(idx / 12, (idx % 12) + 1)
        }
    }

    fun nextMonthsKeys(fromYm: String = currentYearMonthKey(), count: Int = 6): List<String> =
        (1..count).map { addMonths(fromYm, it) }

    fun calculateForMember(
        member: ClubMember,
        contributions: List<ContributionRecord>,
        monthlyFeeDefault: Double,
        currentYmKey: String = currentYearMonthKey()
    ): MemberMonthlyStatus {
        val memberContribs = contributions.filter { it.memberId == member.id }
        val fee = monthlyFeeDefault.coerceAtLeast(0.0)

        val paidMonths = sortedSetOf<String>()
        val paidAmountsByMonth = linkedMapOf<String, Double>()
        val coveredYears = mutableSetOf<Int>()

        memberContribs.forEach { rec ->
            when (rec.typeEnum()) {
                ContributionType.MONTHLY -> {
                    val parsed = parseYearMonth(rec.periodKey)
                    if (parsed != null) {
                        val key = formatYearMonthKey(parsed.first, parsed.second)
                        paidMonths.add(key)
                        paidAmountsByMonth[key] = (paidAmountsByMonth[key] ?: 0.0) + rec.amount
                    } else {
                        val payParsed = parseYearMonth(rec.paymentDate)
                        if (payParsed != null) {
                            val key = formatYearMonthKey(payParsed.first, payParsed.second)
                            paidMonths.add(key)
                            paidAmountsByMonth[key] = (paidAmountsByMonth[key] ?: 0.0) + rec.amount
                        }
                    }
                }
                ContributionType.ANNUAL -> {
                    val yr = rec.periodKey.trim().take(4).toIntOrNull()
                    if (yr != null && yr in 2000..2100) {
                        coveredYears.add(yr)
                        for (m in 1..12) {
                            paidMonths.add(formatYearMonthKey(yr, m))
                        }
                    }
                }
            }
        }

        val isActive = member.statusEnum() == MemberStatus.ACTIVE
        if (!isActive) {
            val futurePaid = paidMonths.filter { it > currentYmKey }
            val advAmt = futurePaid.sumOf { paidAmountsByMonth[it] ?: fee }
            return MemberMonthlyStatus(
                member = member,
                expectedMonthKeys = emptyList(),
                paidMonthKeys = paidMonths,
                dueMonthKeys = emptyList(),
                advanceMonthKeys = futurePaid,
                dueAmount = 0.0,
                advanceAmount = advAmt,
                totalPaidMonthsCount = paidMonths.size,
                standing = MonthlyDuesStanding.INACTIVE
            )
        }

        val joinYm = parseYearMonth(member.joiningDate)?.let { formatYearMonthKey(it.first, it.second) }
            ?: currentYmKey
        val effectiveStartYm = if (joinYm > currentYmKey) currentYmKey else joinYm
        val expectedMonths = monthsRange(effectiveStartYm, currentYmKey)

        val dueMonths = expectedMonths.filter { it !in paidMonths }
        val advanceMonths = paidMonths.filter { it > currentYmKey }

        val dueAmount = dueMonths.size * fee
        val advanceAmount = advanceMonths.sumOf { key ->
            paidAmountsByMonth[key] ?: fee
        }

        val standing = when {
            dueMonths.isNotEmpty() -> MonthlyDuesStanding.DUE
            advanceMonths.isNotEmpty() -> MonthlyDuesStanding.ADVANCE
            else -> MonthlyDuesStanding.UP_TO_DATE
        }

        return MemberMonthlyStatus(
            member = member,
            expectedMonthKeys = expectedMonths,
            paidMonthKeys = paidMonths,
            dueMonthKeys = dueMonths,
            advanceMonthKeys = advanceMonths,
            dueAmount = dueAmount,
            advanceAmount = advanceAmount,
            totalPaidMonthsCount = paidMonths.size,
            standing = standing
        )
    }

    fun calculateAll(
        members: List<ClubMember>,
        contributions: List<ContributionRecord>,
        monthlyFeeDefault: Double,
        currentYmKey: String = currentYearMonthKey()
    ): List<MemberMonthlyStatus> {
        return members.map { member ->
            calculateForMember(member, contributions, monthlyFeeDefault, currentYmKey)
        }
    }
}
