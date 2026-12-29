package com.example.data

enum class PaydayMethod(val label: String) {
    CASH("Physical Cash"),
    DIGITAL("Bank / Digital")
}

data class CashDenomination(
    val valuePence: Long,
    val label: String,
    val isNote: Boolean
)

data class DenominationLine(
    val denomination: CashDenomination,
    val count: Int
) {
    val subtotalPence: Long get() = denomination.valuePence * count
}

data class ChildPaydayAllocation(
    val childId: String,
    val childName: String,
    val payoutPence: Long,
    val vaultBalancePence: Long,
    val giveBalancePence: Long,
    val weeklyEarnedPence: Long,
    val cashBreakdown: List<DenominationLine>
)

data class PaydayCeremonyPlan(
    val currencySymbol: String,
    val payoutMethod: PaydayMethod,
    val note: String,
    val allocations: List<ChildPaydayAllocation>,
    val combinedCashBreakdown: List<DenominationLine>
) {
    val totalPayoutPence: Long get() = allocations.sumOf { it.payoutPence }
    val selectedChildCount: Int get() = allocations.size
    val totalNotesCount: Int get() = combinedCashBreakdown.filter { it.denomination.isNote }.sumOf { it.count }
    val totalCoinsCount: Int get() = combinedCashBreakdown.filter { !it.denomination.isNote }.sumOf { it.count }
}

/**
 * Pure deterministic engine for Weekly Payday settlement previews,
 * exact physical cash/coin breakdowns, and shareable payday receipts.
 */
object PaydayCeremonyEngine {

    private val GBP_DENOMINATIONS = listOf(
        CashDenomination(2000L, "£20", isNote = true),
        CashDenomination(1000L, "£10", isNote = true),
        CashDenomination(500L, "£5", isNote = true),
        CashDenomination(200L, "£2", isNote = false),
        CashDenomination(100L, "£1", isNote = false),
        CashDenomination(50L, "50p", isNote = false),
        CashDenomination(20L, "20p", isNote = false),
        CashDenomination(10L, "10p", isNote = false),
        CashDenomination(5L, "5p", isNote = false),
        CashDenomination(2L, "2p", isNote = false),
        CashDenomination(1L, "1p", isNote = false)
    )

    private val USD_DENOMINATIONS = listOf(
        CashDenomination(2000L, "$20", isNote = true),
        CashDenomination(1000L, "$10", isNote = true),
        CashDenomination(500L, "$5", isNote = true),
        CashDenomination(100L, "$1", isNote = true),
        CashDenomination(25L, "25¢", isNote = false),
        CashDenomination(10L, "10¢", isNote = false),
        CashDenomination(5L, "5¢", isNote = false),
        CashDenomination(1L, "1¢", isNote = false)
    )

    private val EUR_DENOMINATIONS = listOf(
        CashDenomination(2000L, "€20", isNote = true),
        CashDenomination(1000L, "€10", isNote = true),
        CashDenomination(500L, "€5", isNote = true),
        CashDenomination(200L, "€2", isNote = false),
        CashDenomination(100L, "€1", isNote = false),
        CashDenomination(50L, "50c", isNote = false),
        CashDenomination(20L, "20c", isNote = false),
        CashDenomination(10L, "10c", isNote = false),
        CashDenomination(5L, "5c", isNote = false),
        CashDenomination(2L, "2c", isNote = false),
        CashDenomination(1L, "1c", isNote = false)
    )

    fun denominationsForCurrency(currencySymbol: String): List<CashDenomination> =
        when (currencySymbol.trim()) {
            "$" -> USD_DENOMINATIONS
            "€" -> EUR_DENOMINATIONS
            else -> GBP_DENOMINATIONS
        }

    fun breakdownCash(amountPence: Long, currencySymbol: String): List<DenominationLine> {
        var remaining = amountPence.coerceAtLeast(0L)
        if (remaining == 0L) return emptyList()
        val result = mutableListOf<DenominationLine>()
        for (denom in denominationsForCurrency(currencySymbol)) {
            if (remaining <= 0L) break
            val count = (remaining / denom.valuePence).toInt()
            if (count > 0) {
                result.add(DenominationLine(denomination = denom, count = count))
                remaining -= denom.valuePence * count
            }
        }
        return result
    }

    /**
     * Builds a ceremony plan. Note: combinedCashBreakdown sums exact per-child envelope
     * denominations so parents pulling cash from the bank always have enough change for each child.
     */
    fun buildCeremonyPlan(
        children: List<ChildProfile>,
        selectedChildIds: Set<String>,
        currencySymbol: String,
        payoutMethod: PaydayMethod,
        note: String = ""
    ): PaydayCeremonyPlan {
        val allocations = children
            .filter { it.id in selectedChildIds && it.balancePence > 0L }
            .map { child ->
                ChildPaydayAllocation(
                    childId = child.id,
                    childName = child.name,
                    payoutPence = child.balancePence,
                    vaultBalancePence = child.savedGoalPence,
                    giveBalancePence = child.giveBalancePence,
                    weeklyEarnedPence = child.weeklyEarnedPence,
                    cashBreakdown = breakdownCash(child.balancePence, currencySymbol)
                )
            }

        val combinedMap = linkedMapOf<Long, Pair<CashDenomination, Int>>()
        allocations.forEach { alloc ->
            alloc.cashBreakdown.forEach { line ->
                val existing = combinedMap[line.denomination.valuePence]
                combinedMap[line.denomination.valuePence] = line.denomination to ((existing?.second ?: 0) + line.count)
            }
        }
        val combined = denominationsForCurrency(currencySymbol).mapNotNull { denom ->
            combinedMap[denom.valuePence]?.let { (d, cnt) -> DenominationLine(d, cnt) }
        }

        return PaydayCeremonyPlan(
            currencySymbol = currencySymbol,
            payoutMethod = payoutMethod,
            note = note.trim(),
            allocations = allocations,
            combinedCashBreakdown = combined
        )
    }

    fun formatCashBreakdownInline(lines: List<DenominationLine>): String =
        if (lines.isEmpty()) "None" else lines.joinToString(" · ") { "${it.count}× ${it.denomination.label}" }

    fun formatPaydayReceiptText(plan: PaydayCeremonyPlan, familyName: String): String {
        val c = plan.currencySymbol
        return buildString {
            appendLine("${familyName.ifBlank { "TidyPay" }} — Payday Receipt")
            appendLine("Method: ${plan.payoutMethod.label}")
            appendLine("Total Paid: ${formatCurrencyPence(plan.totalPayoutPence, c)} (${plan.selectedChildCount} ${if (plan.selectedChildCount == 1) "child" else "kids"})")
            if (plan.note.isNotBlank()) appendLine("Note: ${plan.note}")
            appendLine()
            plan.allocations.forEach { alloc ->
                append("• ${alloc.childName}: ${formatCurrencyPence(alloc.payoutPence, c)}")
                if (plan.payoutMethod == PaydayMethod.CASH && alloc.cashBreakdown.isNotEmpty()) {
                    append(" (${formatCashBreakdownInline(alloc.cashBreakdown)})")
                }
                appendLine()
            }
            if (plan.payoutMethod == PaydayMethod.CASH && plan.combinedCashBreakdown.isNotEmpty()) {
                appendLine()
                appendLine("Cash Needed: ${formatCashBreakdownInline(plan.combinedCashBreakdown)}")
            }
        }.trimEnd()
    }
}
