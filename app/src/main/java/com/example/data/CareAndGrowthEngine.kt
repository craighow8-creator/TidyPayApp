package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class GroundedDurationPreset(val label: String) {
    REST_OF_TODAY("Rest of Today"),
    HOURS_24("24 Hours"),
    UNTIL_SUNDAY("Until Sunday"),
    UNTIL_LIFTED("Until I Lift")
}

data class SavingsGrowthPoint(
    val week: Int,
    val principalPence: Long,
    val interestPence: Long,
    val parentMatchPence: Long
) {
    val totalPence: Long get() = principalPence + interestPence + parentMatchPence
    val bonusPence: Long get() = interestPence + parentMatchPence
}

data class SavingsGrowthProjection(
    val startingVaultPence: Long,
    val weeklyDepositPence: Long,
    val interestRateBps: Int,
    val parentMatchPercent: Int,
    val weeks: Int,
    val points: List<SavingsGrowthPoint>,
    val endPrincipalPence: Long,
    val endInterestPence: Long,
    val endParentMatchPence: Long,
    val endTotalPence: Long,
    val totalDepositsPence: Long
) {
    val totalBonusPence: Long get() = endInterestPence + endParentMatchPence
}

data class HouseholdCareAndGrowthSummary(
    val monthLabel: String,
    val baseAllowancePence: Long,
    val choresAndStandardsPence: Long,
    val interestAndMatchPence: Long,
    val totalInflowPence: Long,
    val sickDaysProtectedCount: Int,
    val activeGroundedCount: Int,
    val activeSickFreezeCount: Int,
    val perChildOverridesCount: Int
)

/**
 * Pure deterministic engine for v1.2 Care & Boundaries (Multi-Day Sick Day Streak Freeze +
 * Grounded Mode auto-lift timers), 12-Week Savings Growth Simulator projections, and
 * Parent Insights Monthly Allowance, Growth & Care Analytics.
 */
object CareAndGrowthEngine {

    val SICK_FREEZE_DAY_OPTIONS: List<Int> = listOf(1, 2, 3, 5)

    val GROUNDED_REASON_PRESETS: List<String> = listOf(
        "Screen-Time Break",
        "Behaviour Reset",
        "Homework Catch-Up"
    )

    val SIMULATOR_WEEKLY_DEPOSIT_PRESETS_PENCE: List<Long> = listOf(0L, 100L, 200L, 500L)

    const val DEFAULT_SIMULATION_WEEKS = 12

    /**
     * Generates consecutive ISO date keys (`yyyy-MM-dd`) starting at [startIsoDate] for [days] (1..7).
     * Returns `(untilIsoDate, listOfDateKeys)`.
     */
    fun buildSickFreezeRange(startIsoDate: String, days: Int): Pair<String, List<String>> {
        val clampedDays = days.coerceIn(1, 7)
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val startDate = runCatching { parser.parse(startIsoDate) }.getOrNull() ?: Date()
        val cal = Calendar.getInstance().apply { time = startDate }
        val keys = mutableListOf<String>()
        repeat(clampedDays) { index ->
            if (index > 0) cal.add(Calendar.DAY_OF_YEAR, 1)
            keys += parser.format(cal.time)
        }
        return keys.last() to keys
    }

    /**
     * Formats an ISO `yyyy-MM-dd` date into a crisp short date like `"26 Dec"`.
     */
    fun formatShortIsoDate(isoDate: String): String {
        if (isoDate.isBlank()) return ""
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val parsed = runCatching { parser.parse(isoDate) }.getOrNull() ?: return isoDate
        return SimpleDateFormat("d MMM", Locale.UK).format(parsed)
    }

    /**
     * Computes the exact epoch timestamp at which Grounded Mode should automatically lift.
     */
    fun computeGroundedUntilEpochMs(
        preset: GroundedDurationPreset,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        return when (preset) {
            GroundedDurationPreset.UNTIL_LIFTED -> Long.MAX_VALUE
            GroundedDurationPreset.HOURS_24 -> nowMs + 24L * 60L * 60L * 1000L
            GroundedDurationPreset.REST_OF_TODAY -> {
                Calendar.getInstance().apply {
                    timeInMillis = nowMs
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
            }
            GroundedDurationPreset.UNTIL_SUNDAY -> {
                Calendar.getInstance().apply {
                    timeInMillis = nowMs
                    val dow = get(Calendar.DAY_OF_WEEK)
                    val daysUntilSunday = if (dow == Calendar.SUNDAY) {
                        val currentHour = get(Calendar.HOUR_OF_DAY)
                        if (currentHour < 20) 0 else 7
                    } else {
                        (Calendar.SUNDAY - dow + 7) % 7
                    }
                    add(Calendar.DAY_OF_YEAR, daysUntilSunday)
                    set(Calendar.HOUR_OF_DAY, 20)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            }
        }
    }

    /**
     * Formats a concise, calm lift label for Child Home & Parent Audit surfaces.
     */
    fun formatGroundedLiftLabel(
        untilEpochMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        if (untilEpochMs <= nowMs) return ""
        if (untilEpochMs == Long.MAX_VALUE) return "Until parent lifts"
        val remainingMs = (untilEpochMs - nowMs).coerceAtLeast(0L)
        val totalMinutes = (remainingMs / 60_000L).coerceAtLeast(1L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return when {
            hours < 24L -> {
                if (hours <= 0L) "Lifts in ${mins}m"
                else if (mins == 0L) "Lifts in ${hours}h"
                else "Lifts in ${hours}h ${mins}m"
            }
            else -> {
                val fmt = SimpleDateFormat("EEE h:mm a", Locale.UK)
                "Lifts ${fmt.format(Date(untilEpochMs))}"
            }
        }
    }

    /**
     * Simulates 12-week Savings Vault growth using the exact same weekly interest and parent match
     * rounding formulas used by [BucketSplitCalculator].
     */
    fun computeSavingsGrowthProjection(
        currentVaultPence: Long,
        weeklyDepositPence: Long,
        interestRateBps: Int,
        parentMatchPercent: Int,
        weeks: Int = DEFAULT_SIMULATION_WEEKS
    ): SavingsGrowthProjection {
        val safeStart = currentVaultPence.coerceAtLeast(0L)
        val safeWeeklyDeposit = weeklyDepositPence.coerceAtLeast(0L)
        val safeBps = interestRateBps.coerceIn(0, BucketSplitCalculator.MAX_INTEREST_BPS)
        val safeMatchPct = parentMatchPercent.coerceIn(0, 100)
        val safeWeeks = weeks.coerceIn(1, 52)

        var principal = safeStart
        var totalInterest = 0L
        var totalMatch = 0L

        val points = mutableListOf(
            SavingsGrowthPoint(
                week = 0,
                principalPence = principal,
                interestPence = 0L,
                parentMatchPence = 0L
            )
        )

        for (w in 1..safeWeeks) {
            if (safeWeeklyDeposit > 0L) {
                principal += safeWeeklyDeposit
                totalMatch += BucketSplitCalculator.computeParentMatchPence(
                    depositPence = safeWeeklyDeposit,
                    matchPercent = safeMatchPct
                )
            }
            val runningVault = principal + totalInterest + totalMatch
            val weekInterest = BucketSplitCalculator.computeWeeklyInterestPence(
                vaultBalancePence = runningVault,
                interestRateBps = safeBps
            )
            totalInterest += weekInterest
            points += SavingsGrowthPoint(
                week = w,
                principalPence = principal,
                interestPence = totalInterest,
                parentMatchPence = totalMatch
            )
        }

        val endTotal = principal + totalInterest + totalMatch
        return SavingsGrowthProjection(
            startingVaultPence = safeStart,
            weeklyDepositPence = safeWeeklyDeposit,
            interestRateBps = safeBps,
            parentMatchPercent = safeMatchPct,
            weeks = safeWeeks,
            points = points,
            endPrincipalPence = principal,
            endInterestPence = totalInterest,
            endParentMatchPence = totalMatch,
            endTotalPence = endTotal,
            totalDepositsPence = safeWeeklyDeposit * safeWeeks
        )
    }

    /**
     * Aggregates current-month inflows (Base Allowance vs. Chores & Daily Standards vs.
     * Interest & Parent Match) plus Care & Boundaries counts for Parent HQ Insights.
     */
    fun computeMonthlyCareAndGrowthSummary(
        children: List<ChildProfile>,
        transactions: List<WalletTransaction>,
        nowMs: Long = System.currentTimeMillis()
    ): HouseholdCareAndGrowthSummary {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val targetYear = cal.get(Calendar.YEAR)
        val targetMonth = cal.get(Calendar.MONTH)
        val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.UK).format(Date(nowMs))
        val todayIso = RolloverCalculator.formatIsoDateKey(nowMs)
        val monthPrefix = todayIso.take(7) // yyyy-MM

        val childIds = children.map { it.id }.toSet()
        val txCal = Calendar.getInstance()

        var baseAllowancePence = 0L
        var choresAndStandardsPence = 0L
        var interestAndMatchPence = 0L

        transactions.forEach { tx ->
            if (tx.childId !in childIds || tx.amountPence <= 0L) return@forEach
            txCal.timeInMillis = tx.createdAtEpochMs
            if (txCal.get(Calendar.YEAR) != targetYear || txCal.get(Calendar.MONTH) != targetMonth) {
                return@forEach
            }
            when (tx.typeEnum) {
                TransactionType.WEEKLY_ALLOWANCE -> baseAllowancePence += tx.amountPence
                TransactionType.EARN_CHORE,
                TransactionType.EARN_STANDARD,
                TransactionType.EARN_BONUS -> choresAndStandardsPence += tx.amountPence
                TransactionType.INTEREST_EARNED,
                TransactionType.PARENT_MATCH -> interestAndMatchPence += tx.amountPence
                else -> Unit
            }
        }

        var sickDaysProtected = 0
        children.forEach { child ->
            val monthExcusedDates = child.excusedDateKeys
                .filter { it.startsWith(monthPrefix) }
                .toMutableSet()
            if (child.isSickFrozenToday(todayIso)) {
                monthExcusedDates += todayIso
            }
            sickDaysProtected += monthExcusedDates.size
        }

        val activeGroundedCount = children.count { it.isGroundedActive(nowMs) }
        val activeSickFreezeCount = children.count { it.isSickFrozenToday(todayIso) }
        val perChildOverridesCount = children.count { it.customWeeklyAllowancePence >= 0L }

        return HouseholdCareAndGrowthSummary(
            monthLabel = monthLabel,
            baseAllowancePence = baseAllowancePence,
            choresAndStandardsPence = choresAndStandardsPence,
            interestAndMatchPence = interestAndMatchPence,
            totalInflowPence = baseAllowancePence + choresAndStandardsPence + interestAndMatchPence,
            sickDaysProtectedCount = sickDaysProtected,
            activeGroundedCount = activeGroundedCount,
            activeSickFreezeCount = activeSickFreezeCount,
            perChildOverridesCount = perChildOverridesCount
        )
    }
}
