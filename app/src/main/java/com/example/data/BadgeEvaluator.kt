package com.example.data

enum class BadgeTone {
    INDIGO,
    EMERALD,
    AMBER,
    TEAL,
    CORAL
}

data class TidyBadge(
    val id: String,
    val title: String,
    val description: String,
    val tone: BadgeTone
)

/**
 * Deterministic milestone badge evaluator backed strictly by real persisted child metrics.
 * Zero mock unlocks or synthetic progress timers.
 */
object BadgeEvaluator {

    fun badgesForCurrency(currencySymbol: String): List<TidyBadge> {
        val sym = currencySymbol.ifBlank { "£" }
        return listOf(
            TidyBadge(
                id = "first_pound",
                title = "First ${sym}1 Earned",
                description = "Earned at least ${sym}1.00 across daily standards and chores.",
                tone = BadgeTone.INDIGO
            ),
            TidyBadge(
                id = "five_saved",
                title = "${sym}5 Saver Club",
                description = "Built ${sym}5.00 or more inside the Savings Vault.",
                tone = BadgeTone.EMERALD
            ),
            TidyBadge(
                id = "streak_3",
                title = "3-Day Spark",
                description = "Completed Daily Standards for 3 days in a row.",
                tone = BadgeTone.AMBER
            ),
            TidyBadge(
                id = "streak_5",
                title = "5-Day Champion",
                description = "Hit a 5-day Daily Standards streak.",
                tone = BadgeTone.INDIGO
            ),
            TidyBadge(
                id = "streak_14",
                title = "Unstoppable 14d",
                description = "Maintained Daily Standards for two full weeks.",
                tone = BadgeTone.CORAL
            ),
            TidyBadge(
                id = "quality_pro",
                title = "Quality Star",
                description = "Earned 3+ parent +25% Star quality bonuses.",
                tone = BadgeTone.AMBER
            ),
            TidyBadge(
                id = "generous_heart",
                title = "Generous Heart",
                description = "Shared or donated from the Give Jar.",
                tone = BadgeTone.TEAL
            ),
            TidyBadge(
                id = "compound_kid",
                title = "Compound Saver",
                description = "Earned weekly interest inside the Savings Vault.",
                tone = BadgeTone.EMERALD
            )
        )
    }

    val ALL_BADGES: List<TidyBadge> = badgesForCurrency("£")

    fun evaluateEarnedBadgeIds(
        child: ChildProfile,
        effectiveStreakDays: Long = child.currentStreakDays,
        transactions: List<WalletTransaction> = emptyList()
    ): List<String> {
        val totalEarnedFromTx = transactions
            .filter {
                it.childId == child.id &&
                    (it.typeEnum == TransactionType.EARN_CHORE ||
                        it.typeEnum == TransactionType.EARN_STANDARD ||
                        it.typeEnum == TransactionType.EARN_BONUS) &&
                    it.amountPence > 0L
            }
            .sumOf { it.amountPence }

        val bestEarned = maxOf(
            totalEarnedFromTx,
            child.personalBestPence,
            child.weeklyEarnedPence,
            child.balancePence + child.savedGoalPence + child.giveBalancePence
        )

        val donated = maxOf(
            child.totalDonatedPence,
            transactions
                .filter { it.childId == child.id && it.typeEnum == TransactionType.CHARITY_GIFT && it.statusEnum != TransactionStatus.REFUNDED }
                .sumOf { kotlin.math.abs(it.amountPence) }
        )

        val interest = maxOf(
            child.totalInterestEarnedPence,
            transactions
                .filter { it.childId == child.id && it.typeEnum == TransactionType.INTEREST_EARNED }
                .sumOf { it.amountPence }
        )

        val earned = linkedSetOf<String>()
        earned.addAll(child.earnedBadgeIds)
        if (bestEarned >= 100L) earned.add("first_pound")
        if (child.savedGoalPence >= 500L) earned.add("five_saved")
        if (effectiveStreakDays >= 3L) earned.add("streak_3")
        if (effectiveStreakDays >= 5L) earned.add("streak_5")
        if (effectiveStreakDays >= 14L) earned.add("streak_14")
        if (child.excellentCount >= 3L) earned.add("quality_pro")
        if (donated > 0L) earned.add("generous_heart")
        if (interest > 0L) earned.add("compound_kid")
        return ALL_BADGES.map { it.id }.filter { it in earned }
    }
}
