package com.example.data

import kotlin.math.abs

data class AllowancePackPreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val weeklyAllowancePence: Long,
    val streakBonusPence: Long
)

data class FamilyGoalPreset(
    val id: String,
    val title: String,
    val targetPence: Long
)

data class AllowancePayoutDecision(
    val childId: String,
    val childName: String,
    val completedDays: Int,
    val requiredDays: Int,
    val baseAllowancePence: Long,
    val streakBonusPence: Long,
    val totalPence: Long,
    val qualified: Boolean,
    val reason: String,
    val advanceRepaymentPence: Long = 0L,
    val netCreditPence: Long = totalPence,
    val paused: Boolean = false
)

data class AllowanceDistributionSummary(
    val paidChildCount: Int,
    val skippedChildCount: Int,
    val totalPaidPence: Long,
    val alreadyDistributedThisWeek: Boolean = false
)

data class ChildGoalContribution(
    val childId: String,
    val childName: String,
    val displayInitial: String,
    val avatarColorHex: String,
    val contributedPence: Long
)

/**
 * Pure deterministic calculator for Shared Family Goal progress/contributors
 * and Automatic Weekly Allowance Packs (standards gate + perfect-week streak bonus + IOU/pause handling).
 */
object FamilyGoalAndAllowanceEngine {

    val ALLOWANCE_PACK_PRESETS: List<AllowancePackPreset> = listOf(
        AllowancePackPreset(
            id = "starter",
            label = "Starter",
            subtitle = "Great for ages 4–7",
            weeklyAllowancePence = 200L,
            streakBonusPence = 50L
        ),
        AllowancePackPreset(
            id = "standard",
            label = "Standard",
            subtitle = "Great for ages 8–11",
            weeklyAllowancePence = 500L,
            streakBonusPence = 100L
        ),
        AllowancePackPreset(
            id = "teen",
            label = "Teen",
            subtitle = "Great for ages 12–16",
            weeklyAllowancePence = 1000L,
            streakBonusPence = 200L
        )
    )

    val FAMILY_GOAL_PRESETS: List<FamilyGoalPreset> = listOf(
        FamilyGoalPreset(id = "movie_pizza", title = "Family Movie & Pizza Night", targetPence = 1500L),
        FamilyGoalPreset(id = "bowling", title = "Family Bowling Outing", targetPence = 3000L),
        FamilyGoalPreset(id = "day_out", title = "Weekend Adventure Day Out", targetPence = 6000L)
    )

    val STREAK_BONUS_OPTIONS_PENCE: List<Long> = listOf(0L, 50L, 100L, 200L)

    /**
     * Evaluates weekly allowance eligibility for every child using the pre-reset
     * [ChildProfile.weekCompletedDays] snapshot, respecting pocket money pauses and IOU repayments.
     */
    fun computeWeeklyAllowanceDecisions(
        settings: FamilySettings,
        children: List<ChildProfile>
    ): List<AllowancePayoutDecision> {
        val defaultBasePence = settings.weeklyAllowancePence.coerceAtLeast(0L)
        val bonusPence = settings.streakBonusPence.coerceAtLeast(0L)
        val requiredDays = settings.standardsUnlockDays.toInt().coerceIn(1, 7)

        return children.map { child ->
            val basePence = child.effectiveWeeklyAllowancePence(defaultBasePence).coerceAtLeast(0L)
            val completedDays = child.weekCompletedDays.distinct().size.coerceIn(0, 7)
            if (child.allowancePaused) {
                return@map AllowancePayoutDecision(
                    childId = child.id,
                    childName = child.name,
                    completedDays = completedDays,
                    requiredDays = requiredDays,
                    baseAllowancePence = 0L,
                    streakBonusPence = 0L,
                    totalPence = 0L,
                    qualified = false,
                    reason = child.allowancePauseReason.ifBlank { "Pocket money paused" },
                    advanceRepaymentPence = 0L,
                    netCreditPence = 0L,
                    paused = true
                )
            }
            val standardsMet = completedDays >= requiredDays
            val qualified = basePence > 0L && (!settings.allowanceRequiresStandards || standardsMet)

            if (!qualified) {
                val reason = if (basePence <= 0L) {
                    "Allowance amount is ${formatCurrencyPence(0L, settings.currencySymbol)}"
                } else {
                    "Completed $completedDays/$requiredDays standard days"
                }
                AllowancePayoutDecision(
                    childId = child.id,
                    childName = child.name,
                    completedDays = completedDays,
                    requiredDays = requiredDays,
                    baseAllowancePence = 0L,
                    streakBonusPence = 0L,
                    totalPence = 0L,
                    qualified = false,
                    reason = reason,
                    advanceRepaymentPence = 0L,
                    netCreditPence = 0L
                )
            } else {
                val earnedStreakBonus = if (bonusPence > 0L && (completedDays >= 7 || child.currentStreakDays >= 7L)) {
                    bonusPence
                } else {
                    0L
                }
                val total = basePence + earnedStreakBonus
                val owed = child.advanceOwedPence.coerceAtLeast(0L)
                val targetRepay = if (child.advanceWeeklyRepayPence > 0L) child.advanceWeeklyRepayPence else owed
                val repayPence = if (owed > 0L) minOf(owed, targetRepay, total) else 0L
                val netCredit = (total - repayPence).coerceAtLeast(0L)
                val reason = buildString {
                    append(
                        when {
                            earnedStreakBonus > 0L -> "Qualified + 7-day streak bonus"
                            settings.allowanceRequiresStandards -> "Met $completedDays/$requiredDays standard days"
                            else -> "Automatic weekly allowance"
                        }
                    )
                    if (child.customWeeklyAllowancePence >= 0L) {
                        append(" · Custom rate")
                    }
                    if (repayPence > 0L) {
                        append(" · IOU repaid")
                    }
                }
                AllowancePayoutDecision(
                    childId = child.id,
                    childName = child.name,
                    completedDays = completedDays,
                    requiredDays = requiredDays,
                    baseAllowancePence = basePence,
                    streakBonusPence = earnedStreakBonus,
                    totalPence = total,
                    qualified = true,
                    reason = reason,
                    advanceRepaymentPence = repayPence,
                    netCreditPence = netCredit
                )
            }
        }
    }

    /**
     * Derives per-child Shared Family Goal contribution totals strictly from Room transactions
     * recorded at or after [FamilySettings.sharedGoalResetEpochMs].
     */
    fun computeGoalContributions(
        settings: FamilySettings,
        children: List<ChildProfile>,
        transactions: List<WalletTransaction>
    ): List<ChildGoalContribution> {
        val cutoff = settings.sharedGoalResetEpochMs.coerceAtLeast(0L)
        val totalsByChild = mutableMapOf<String, Long>()
        transactions.forEach { tx ->
            if (tx.typeEnum == TransactionType.FAMILY_GOAL_CONTRIBUTION &&
                tx.createdAtEpochMs >= cutoff &&
                tx.childId.isNotBlank()
            ) {
                val contribution = abs(tx.amountPence)
                if (contribution > 0L) {
                    totalsByChild[tx.childId] = (totalsByChild[tx.childId] ?: 0L) + contribution
                }
            }
        }
        return children.map { child ->
            ChildGoalContribution(
                childId = child.id,
                childName = child.name,
                displayInitial = child.displayInitial,
                avatarColorHex = child.avatarColorHex,
                contributedPence = totalsByChild[child.id] ?: 0L
            )
        }.sortedByDescending { it.contributedPence }
    }

    fun isSharedGoalVisible(settings: FamilySettings): Boolean =
        settings.sharedGoalActive &&
            settings.sharedGoalTitle.isNotBlank() &&
            settings.sharedGoalTargetPence > 0L

    fun sharedGoalProgressFraction(settings: FamilySettings): Float {
        if (settings.sharedGoalTargetPence <= 0L) return 0f
        return (settings.sharedGoalSavedPence.toFloat() / settings.sharedGoalTargetPence.toFloat())
            .coerceIn(0f, 1f)
    }
}
