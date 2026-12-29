package com.example.data

import kotlin.math.ceil
import kotlin.math.roundToLong

data class WishForecast(
    val item: WishListItem,
    val isActiveVaultGoal: Boolean,
    val savedTowardPence: Long,
    val remainingPence: Long,
    val progressFraction: Float,
    val canAffordWithVault: Boolean,
    val canAffordCombined: Boolean,
    val weeklyPacePence: Long,
    val estimatedWeeksToGoal: Int?
)

/**
 * Pure deterministic engine for the Wish List & Smart Savings Planner.
 * Estimates a child's realistic weekly earning pace from recent transaction history
 * (and configured automatic allowance), forecasts "weeks to goal" for each wish,
 * and sorts wishes cleanly with the active Savings Vault goal pinned first.
 */
object SavingsPlannerEngine {

    private const val DAY_MS = 86_400_000L
    private const val WINDOW_DAYS = 28L
    const val MIN_TARGET_PENCE = 100L
    const val MAX_TARGET_PENCE = 100_000_000L // 1,000,000.00 upper bound

    private val EARNING_TYPES = setOf(
        TransactionType.EARN_STANDARD,
        TransactionType.EARN_CHORE,
        TransactionType.EARN_BONUS,
        TransactionType.BEHAVIOR_BONUS,
        TransactionType.WEEKLY_ALLOWANCE,
        TransactionType.INTEREST_EARNED,
        TransactionType.PARENT_MATCH
    )

    fun estimateWeeklyPacePence(
        child: ChildProfile,
        transactions: List<WalletTransaction>,
        settings: FamilySettings,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Long {
        val cutoff = nowEpochMs - WINDOW_DAYS * DAY_MS
        val recentEarnings = transactions.filter { tx ->
            tx.childId == child.id &&
                tx.amountPence > 0L &&
                tx.typeEnum in EARNING_TYPES &&
                tx.createdAtEpochMs >= cutoff &&
                tx.createdAtEpochMs <= nowEpochMs + DAY_MS
        }

        val observedWeekly = if (recentEarnings.isNotEmpty()) {
            val totalEarned = recentEarnings.sumOf { it.amountPence }
            val earliestMs = recentEarnings.minOf { it.createdAtEpochMs }
            val spanDays = ((nowEpochMs - earliestMs).coerceAtLeast(DAY_MS)).toDouble() / DAY_MS.toDouble()
            val spanWeeks = (spanDays / 7.0).coerceIn(1.0, 4.0)
            (totalEarned.toDouble() / spanWeeks).roundToLong().coerceAtLeast(0L)
        } else {
            0L
        }

        val allowanceBaseline = if (settings.allowanceEnabled && settings.weeklyAllowancePence > 0L) {
            settings.weeklyAllowancePence
        } else {
            0L
        }

        val fallbackCurrentWeek = if (observedWeekly == 0L && child.weeklyEarnedPence > 0L) {
            child.weeklyEarnedPence
        } else {
            0L
        }

        return maxOf(observedWeekly, allowanceBaseline, fallbackCurrentWeek)
    }

    fun isActiveVaultGoal(item: WishListItem, child: ChildProfile): Boolean {
        if (item.purchased) return false
        val cleanGoal = child.savingsGoalName.trim()
        val cleanWish = item.title.trim()
        return cleanGoal.isNotEmpty() &&
            cleanGoal.equals(cleanWish, ignoreCase = true) &&
            child.savingsGoalTargetPence == item.targetPence
    }

    fun buildForecast(
        item: WishListItem,
        child: ChildProfile,
        weeklyPacePence: Long
    ): WishForecast {
        val target = item.targetPence.coerceAtLeast(MIN_TARGET_PENCE)
        val saved = child.savedGoalPence.coerceAtLeast(0L)
        val combined = (saved + child.balancePence.coerceAtLeast(0L))
        val savedToward = saved.coerceAtMost(target)
        val remaining = (target - saved).coerceAtLeast(0L)
        val progress = (saved.toFloat() / target.toFloat()).coerceIn(0f, 1f)
        val canVault = saved >= target
        val canCombined = combined >= target
        val weeks: Int? = when {
            item.purchased || remaining == 0L -> 0
            weeklyPacePence <= 0L -> null
            else -> ceil(remaining.toDouble() / weeklyPacePence.toDouble()).toInt().coerceAtLeast(1)
        }

        return WishForecast(
            item = item,
            isActiveVaultGoal = isActiveVaultGoal(item, child),
            savedTowardPence = savedToward,
            remainingPence = remaining,
            progressFraction = progress,
            canAffordWithVault = canVault,
            canAffordCombined = canCombined,
            weeklyPacePence = weeklyPacePence,
            estimatedWeeksToGoal = weeks
        )
    }

    fun buildPlannerList(
        items: List<WishListItem>,
        child: ChildProfile,
        transactions: List<WalletTransaction>,
        settings: FamilySettings,
        nowEpochMs: Long = System.currentTimeMillis()
    ): List<WishForecast> {
        val childItems = items.filter { it.childId == child.id }
        if (childItems.isEmpty()) return emptyList()
        val pace = estimateWeeklyPacePence(child, transactions, settings, nowEpochMs)
        return childItems
            .map { buildForecast(it, child, pace) }
            .sortedWith(
                compareBy<WishForecast>(
                    { it.item.purchased },
                    { !it.isActiveVaultGoal },
                    { it.item.priority.coerceIn(1, 3) },
                    { it.item.targetPence },
                    { -it.item.createdAtEpochMs }
                )
            )
    }

    fun formatForecastLabel(forecast: WishForecast, currencySymbol: String): String {
        if (forecast.item.purchased) return "Goal achieved!"
        if (forecast.canAffordWithVault) return "Ready in Savings Vault!"
        if (forecast.canAffordCombined) return "Affordable now (Vault + ${com.example.TidyTerms.TERM_AVAILABLE_SHORT})"
        val weeks = forecast.estimatedWeeksToGoal
        return when {
            weeks == null -> "Complete chores to forecast weeks to goal"
            weeks == 1 -> "~1 week left at ${formatCurrencyPence(forecast.weeklyPacePence, currencySymbol)}/wk"
            else -> "~$weeks weeks left at ${formatCurrencyPence(forecast.weeklyPacePence, currencySymbol)}/wk"
        }
    }

    fun priorityLabel(priority: Int): String = when (priority) {
        1 -> "Dream"
        2 -> "Soon"
        else -> "Later"
    }
}
