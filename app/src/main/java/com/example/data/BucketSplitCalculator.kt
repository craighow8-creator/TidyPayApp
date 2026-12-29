package com.example.data

import kotlin.math.roundToLong

data class BucketSplitResult(
    val spendPence: Long,
    val savePence: Long,
    val givePence: Long
) {
    val totalPence: Long get() = spendPence + savePence + givePence
}

/**
 * Pure financial calculator for Spend / Save / Give auto-splitting,
 * weekly Savings Vault interest accrual, and optional Parent Goal Matching.
 * All arithmetic uses integer pence so rounding remainders never leak pennies.
 */
object BucketSplitCalculator {

    const val MIN_PERCENT = 0
    const val MAX_PERCENT = 100
    const val MAX_INTEREST_BPS = 1000 // 10.00% weekly cap

    fun isValidSplit(spendPct: Int, savePct: Int, givePct: Int): Boolean =
        spendPct in MIN_PERCENT..MAX_PERCENT &&
            savePct in MIN_PERCENT..MAX_PERCENT &&
            givePct in MIN_PERCENT..MAX_PERCENT &&
            (spendPct + savePct + givePct) == 100

    fun normalizedSplit(spendPct: Int, savePct: Int, givePct: Int): Triple<Int, Int, Int> {
        return if (isValidSplit(spendPct, savePct, givePct)) {
            Triple(spendPct, savePct, givePct)
        } else {
            val safeSave = savePct.coerceIn(0, 100)
            val safeGive = givePct.coerceIn(0, 100 - safeSave)
            Triple(100 - safeSave - safeGive, safeSave, safeGive)
        }
    }

    /**
     * Splits positive earnings into Spend, Save Vault, and Give Jar.
     * Any rounding remainder stays in Spend so spend + save + give == amountPence exactly.
     */
    fun splitEarnings(
        amountPence: Long,
        spendPct: Int,
        savePct: Int,
        givePct: Int
    ): BucketSplitResult {
        if (amountPence <= 0L) return BucketSplitResult(0L, 0L, 0L)
        val (_, safeSave, safeGive) = normalizedSplit(spendPct, savePct, givePct)
        val savePence = (amountPence * safeSave) / 100L
        val givePence = (amountPence * safeGive) / 100L
        val spendPence = (amountPence - savePence - givePence).coerceAtLeast(0L)
        return BucketSplitResult(
            spendPence = spendPence,
            savePence = savePence,
            givePence = givePence
        )
    }

    /**
     * Computes weekly vault interest in pence from basis points (100 bps = 1.00% weekly).
     */
    fun computeWeeklyInterestPence(
        vaultBalancePence: Long,
        interestRateBps: Int
    ): Long {
        if (vaultBalancePence <= 0L || interestRateBps <= 0) return 0L
        val safeBps = interestRateBps.coerceIn(0, MAX_INTEREST_BPS)
        return ((vaultBalancePence.toDouble() * safeBps) / 10_000.0)
            .roundToLong()
            .coerceAtLeast(0L)
    }

    /**
     * Computes optional Parent Match bonus when a child moves money into their Savings Vault.
     */
    fun computeParentMatchPence(
        depositPence: Long,
        matchPercent: Int
    ): Long {
        if (depositPence <= 0L || matchPercent <= 0) return 0L
        val safePct = matchPercent.coerceIn(0, 100)
        return ((depositPence.toDouble() * safePct) / 100.0)
            .roundToLong()
            .coerceAtLeast(0L)
    }

    fun formatInterestRatePercent(interestRateBps: Int): String {
        val safeBps = interestRateBps.coerceIn(0, MAX_INTEREST_BPS)
        val whole = safeBps / 100
        val frac = safeBps % 100
        return if (frac == 0) "$whole%" else "$whole.${(frac / 10).toString().trimEnd('0').ifEmpty { "0" }}%"
    }
}
