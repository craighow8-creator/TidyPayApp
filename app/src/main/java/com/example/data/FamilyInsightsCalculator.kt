package com.example.data

import kotlin.math.roundToInt

data class DayCompletionBar(
    val dayCode: String,
    val label: String,
    val completedCount: Int,
    val totalChildren: Int,
    val isToday: Boolean
) {
    val ratio: Float
        get() = if (totalChildren <= 0) 0f else (completedCount.toFloat() / totalChildren.toFloat()).coerceIn(0f, 1f)
}

data class ChildWeeklyReportRow(
    val child: ChildProfile,
    val weeklyEarnedPence: Long,
    val weeklyCapPence: Long,
    val habitDaysCompleted: Int,
    val unlockDaysRequired: Int,
    val isUnlocked: Boolean,
    val streakDays: Long,
    val choresApprovedThisWeek: Int,
    val spendPence: Long,
    val savePence: Long,
    val givePence: Long,
    val earnedBadgeCount: Int,
    val statusLabel: String
)

data class FamilyInsightsSnapshot(
    val familyName: String,
    val currencySymbol: String,
    val filterChildId: String?,
    val totalWeeklyEarnedPence: Long,
    val totalWeeklyCapPence: Long,
    val habitConsistencyPercent: Int,
    val choresApprovedThisWeek: Int,
    val totalSpendPence: Long,
    val totalSavePence: Long,
    val totalGivePence: Long,
    val interestAndMatchBonusPence: Long,
    val dailyBars: List<DayCompletionBar>,
    val childRows: List<ChildWeeklyReportRow>,
    val topStreakChildName: String?,
    val topStreakDays: Long
) {
    val totalBucketWealthPence: Long
        get() = (totalSpendPence + totalSavePence + totalGivePence).coerceAtLeast(0L)

    val savingsSharePercent: Int
        get() = if (totalBucketWealthPence <= 0L) 0
        else ((totalSavePence.toFloat() / totalBucketWealthPence.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
}

/**
 * Pure deterministic analytics engine computing household & per-child weekly metrics
 * strictly from persisted Room entities (zero mock numbers or synthetic history).
 */
object FamilyInsightsCalculator {

    private val DAY_LABELS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    private const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L

    fun compute(
        settings: FamilySettings,
        children: List<ChildProfile>,
        chores: List<ChoreJob>,
        transactions: List<WalletTransaction>,
        todayDayCode: String,
        todayIsoDate: String,
        filterChildId: String? = null,
        nowEpochMs: Long = System.currentTimeMillis()
    ): FamilyInsightsSnapshot {
        val scopedChildren = if (filterChildId.isNullOrBlank()) {
            children
        } else {
            children.filter { it.id == filterChildId }.ifEmpty { children }
        }
        val scopedIds = scopedChildren.map { it.id }.toSet()
        val weekCutoffMs = nowEpochMs - SEVEN_DAYS_MS
        val unlockRequired = settings.standardsUnlockDays.toInt().coerceIn(1, 7)
        val todayIdx = WEEK_DAY_CODES.indexOf(todayDayCode).coerceIn(0, 6)
        val elapsedDaysInWeek = (todayIdx + 1).coerceIn(1, 7)

        val recentChoreTxByChild = transactions
            .filter {
                it.childId in scopedIds &&
                    (it.typeEnum == TransactionType.EARN_CHORE || it.typeEnum == TransactionType.EARN_BONUS) &&
                    it.createdAtEpochMs >= weekCutoffMs
            }
            .groupBy { it.childId }

        val interestAndMatchBonusPence = transactions
            .filter {
                it.childId in scopedIds &&
                    (it.typeEnum == TransactionType.INTEREST_EARNED || it.typeEnum == TransactionType.PARENT_MATCH) &&
                    it.amountPence > 0L
            }
            .sumOf { it.amountPence }

        val childRows = scopedChildren.map { child ->
            val daysCompleted = child.weekCompletedDays.distinct().size.coerceIn(0, 7)
            val isUnlocked = TidyPayEconomics.isStandardsUnlockMet(
                completedDaysThisWeek = daysCompleted,
                requiredUnlockDays = settings.standardsUnlockDays,
                payoutSchedule = settings.payoutScheduleEnum
            )
            val streakDays = TidyPayEconomics.effectiveStreakDays(
                child = child,
                todayDateKey = todayIsoDate,
                todayDayCode = todayDayCode
            )
            val txChoreCount = recentChoreTxByChild[child.id]?.size ?: 0
            val approvedChoreCount = maxOf(
                txChoreCount,
                chores.count {
                    it.claimedByChildId == child.id &&
                        it.statusEnum == ChoreStatus.APPROVED &&
                        it.updatedAtEpochMs >= weekCutoffMs
                }
            )
            val badgeCount = BadgeEvaluator.evaluateEarnedBadgeIds(
                child = child,
                effectiveStreakDays = streakDays,
                transactions = transactions
            ).size

            val remainingDays = (unlockRequired - daysCompleted).coerceAtLeast(0)
            val statusLabel = when {
                isUnlocked && child.savedGoalPence >= child.savingsGoalTargetPence && child.savingsGoalTargetPence > 0L ->
                    "Goal Hit & Unlocked"
                isUnlocked -> "Payday Unlocked"
                remainingDays == 1 -> "1 day to unlock"
                else -> "$remainingDays days to unlock"
            }

            ChildWeeklyReportRow(
                child = child,
                weeklyEarnedPence = child.weeklyEarnedPence.coerceAtLeast(0L),
                weeklyCapPence = settings.weeklyBudgetPence.coerceAtLeast(0L),
                habitDaysCompleted = daysCompleted,
                unlockDaysRequired = unlockRequired,
                isUnlocked = isUnlocked,
                streakDays = streakDays,
                choresApprovedThisWeek = approvedChoreCount,
                spendPence = child.balancePence.coerceAtLeast(0L),
                savePence = child.savedGoalPence.coerceAtLeast(0L),
                givePence = child.giveBalancePence.coerceAtLeast(0L),
                earnedBadgeCount = badgeCount,
                statusLabel = statusLabel
            )
        }

        val dailyBars = WEEK_DAY_CODES.mapIndexed { idx, code ->
            val count = scopedChildren.count { it.weekCompletedDays.contains(code) }
            DayCompletionBar(
                dayCode = code,
                label = DAY_LABELS[idx],
                completedCount = count,
                totalChildren = scopedChildren.size,
                isToday = code == todayDayCode
            )
        }

        val possibleChildDays = (scopedChildren.size * elapsedDaysInWeek).coerceAtLeast(1)
        val achievedChildDays = dailyBars.take(elapsedDaysInWeek).sumOf { it.completedCount }
        val consistencyPct = if (scopedChildren.isEmpty()) 0 else {
            ((achievedChildDays.toFloat() / possibleChildDays.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        }

        val topStreakRow = childRows.maxByOrNull { it.streakDays }?.takeIf { it.streakDays > 0L }

        return FamilyInsightsSnapshot(
            familyName = settings.familyName.ifBlank { "Family Household" },
            currencySymbol = settings.currencySymbol.ifBlank { "£" },
            filterChildId = filterChildId,
            totalWeeklyEarnedPence = childRows.sumOf { it.weeklyEarnedPence },
            totalWeeklyCapPence = settings.weeklyBudgetPence.coerceAtLeast(0L) * scopedChildren.size,
            habitConsistencyPercent = consistencyPct,
            choresApprovedThisWeek = childRows.sumOf { it.choresApprovedThisWeek },
            totalSpendPence = childRows.sumOf { it.spendPence },
            totalSavePence = childRows.sumOf { it.savePence },
            totalGivePence = childRows.sumOf { it.givePence },
            interestAndMatchBonusPence = interestAndMatchBonusPence,
            dailyBars = dailyBars,
            childRows = childRows,
            topStreakChildName = topStreakRow?.child?.name,
            topStreakDays = topStreakRow?.streakDays ?: 0L
        )
    }

    fun formatWeeklyReportText(snapshot: FamilyInsightsSnapshot): String {
        val sym = snapshot.currencySymbol
        val sb = StringBuilder()
        sb.appendLine("${snapshot.familyName} — Weekly Report Card")
        sb.appendLine("----------------------------------------")
        sb.appendLine("Habit Consistency: ${snapshot.habitConsistencyPercent}%")
        sb.appendLine("Weekly Earned: ${formatCurrencyPence(snapshot.totalWeeklyEarnedPence, sym)}" +
            if (snapshot.totalWeeklyCapPence > 0L) " / ${formatCurrencyPence(snapshot.totalWeeklyCapPence, sym)} cap" else "")
        sb.appendLine("Chores Approved (7d): ${snapshot.choresApprovedThisWeek}")
        sb.appendLine(
            "Money Buckets: Spend ${formatCurrencyPence(snapshot.totalSpendPence, sym)} · " +
                "Save ${formatCurrencyPence(snapshot.totalSavePence, sym)} · " +
                "Give ${formatCurrencyPence(snapshot.totalGivePence, sym)}"
        )
        if (snapshot.interestAndMatchBonusPence > 0L) {
            sb.appendLine("Vault Interest & Parent Match Earned: ${formatCurrencyPence(snapshot.interestAndMatchBonusPence, sym)}")
        }
        sb.appendLine()
        snapshot.childRows.forEach { row ->
            sb.appendLine("• ${row.child.name} (${row.child.ageModeEnum.shortLabel}) — ${row.statusLabel}")
            sb.appendLine(
                "  Habits: ${row.habitDaysCompleted}/${row.unlockDaysRequired} days · " +
                    "Streak: ${row.streakDays}d · Chores: ${row.choresApprovedThisWeek}"
            )
            sb.appendLine(
                "  Earned this week: ${formatCurrencyPence(row.weeklyEarnedPence, sym)} · " +
                    "Saved: ${formatCurrencyPence(row.savePence, sym)} · " +
                    "Badges: ${row.earnedBadgeCount}"
            )
        }
        return sb.toString().trim()
    }
}
