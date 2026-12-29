package com.example.data

import android.graphics.Bitmap
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class StarterStandardTemplate(
    val id: String,
    val title: String,
    val description: String,
    val period: StandardPeriod,
    val steps: List<String>,
    val rewardPence: Long,
    val schoolOnly: Boolean = false
)

data class OnboardingChildDraft(
    val name: String,
    val avatarColorHex: String,
    val savingsGoalName: String = "",
    val savingsGoalTargetPence: Long = 2000L,
    val ageMode: ChildAgeMode = ChildAgeMode.EARNER,
    val pendingPhotoBitmap: Bitmap? = null,
    val pendingPhotoUri: Uri? = null
)

data class CapApplicationResult(
    val awardedPence: Long,
    val cappedOutPence: Long,
    val newWeeklyEarnedPence: Long,
    val hitWeeklyCap: Boolean
)

/**
 * Single source of truth for all TidyPay financial rules, points conversion,
 * weekly budget cap enforcement, streak calculation, and payday cadence logic.
 */
object TidyPayEconomics {

    /**
     * Gentle, age-appropriate starter daily standards for Little Explorers (Ages 4–7).
     * Excludes heavy/older-kid tasks such as formal homework blocks or dog walking.
     */
    val EXPLORER_STARTER_STANDARDS: List<StarterStandardTemplate> = listOf(
        StarterStandardTemplate(
            id = "starter_explorer_make_bed",
            title = "Make bed & fluff pillow",
            description = "Pull duvet up and straighten pillows",
            period = StandardPeriod.MORNING,
            steps = listOf("Pull duvet straight", "Put pillow and teddies neatly"),
            rewardPence = 50L
        ),
        StarterStandardTemplate(
            id = "starter_explorer_tidy_toys",
            title = "Put toys & books away",
            description = "Return toys and storybooks to their shelf or box",
            period = StandardPeriod.AFTER_SCHOOL,
            steps = listOf("Put toys back in the toy box", "Stack picture books neatly"),
            rewardPence = 50L
        ),
        StarterStandardTemplate(
            id = "starter_explorer_clear_plate",
            title = "Carry plate to the kitchen",
            description = "Bring your plate and cup safely to the kitchen counter",
            period = StandardPeriod.AFTER_SCHOOL,
            steps = listOf("Carry plate and cup to the kitchen", "Wipe up any little spills"),
            rewardPence = 50L
        ),
        StarterStandardTemplate(
            id = "starter_explorer_bedtime",
            title = "Brush teeth & bedtime routine",
            description = "Pyjamas on, teeth brushed, ready for stories",
            period = StandardPeriod.EVENING,
            steps = listOf("Put pyjamas on", "Brush teeth for 2 minutes"),
            rewardPence = 50L
        )
    )

    /**
     * Optional daily standard templates parents can opt into during onboarding
     * (default balanced set for Rising Earners, Ages 8–11).
     * Chores and rewards are NEVER pre-seeded.
     */
    val OPTIONAL_STARTER_STANDARDS: List<StarterStandardTemplate> = listOf(
        StarterStandardTemplate(
            id = "starter_make_bed",
            title = "Make bed & tidy bedroom",
            description = "Straighten bedding and clear floor clutter",
            period = StandardPeriod.MORNING,
            steps = listOf("Pull duvet straight and fluff pillow", "Put clothes in hamper or drawers"),
            rewardPence = 50L
        ),
        StarterStandardTemplate(
            id = "starter_school_prep",
            title = "Homework & school bag ready",
            description = "Finish schoolwork and pack bag for tomorrow",
            period = StandardPeriod.AFTER_SCHOOL,
            steps = listOf("Complete assigned homework", "Pack lunchbox, bottle, and books"),
            rewardPence = 50L,
            schoolOnly = true
        ),
        StarterStandardTemplate(
            id = "starter_dishes",
            title = "Clear plate & tidy living area",
            description = "Bring dishes to the kitchen and reset play spaces",
            period = StandardPeriod.AFTER_SCHOOL,
            steps = listOf("Place dishes in sink or dishwasher", "Put away toys, books, or controllers"),
            rewardPence = 50L
        ),
        StarterStandardTemplate(
            id = "starter_bedtime",
            title = "Brush teeth & bedtime routine",
            description = "Ready for bed calmly and on time",
            period = StandardPeriod.EVENING,
            steps = listOf("Brush teeth thoroughly for 2 minutes", "Put screens away on charge"),
            rewardPence = 50L
        )
    )

    /**
     * Ownership-focused starter daily standards for Independent Teens (Ages 12–16).
     */
    val TEEN_STARTER_STANDARDS: List<StarterStandardTemplate> = listOf(
        StarterStandardTemplate(
            id = "starter_teen_bedroom",
            title = "Reset bedroom & laundry hamper",
            description = "Keep bed, desk, and laundry sorted each morning",
            period = StandardPeriod.MORNING,
            steps = listOf("Make bed and clear desk", "Put laundry in the hamper"),
            rewardPence = 50L
        ),
        StarterStandardTemplate(
            id = "starter_teen_study",
            title = "Study block & next-day prep",
            description = "Stay on top of assignments and pack kit for tomorrow",
            period = StandardPeriod.AFTER_SCHOOL,
            steps = listOf("Complete study or homework block", "Pack bag, charger, and next-day kit"),
            rewardPence = 50L,
            schoolOnly = true
        ),
        StarterStandardTemplate(
            id = "starter_teen_kitchen",
            title = "Kitchen reset & help clear up",
            description = "Load dishwasher and wipe down shared kitchen counters",
            period = StandardPeriod.AFTER_SCHOOL,
            steps = listOf("Rinse and load dishes into the dishwasher", "Wipe counters and table"),
            rewardPence = 50L
        ),
        StarterStandardTemplate(
            id = "starter_teen_wind_down",
            title = "Evening wind-down & phone on charge",
            description = "Wrap up screens and set alarm ready for tomorrow",
            period = StandardPeriod.EVENING,
            steps = listOf("Plug phone in to charge outside bed", "Set morning alarm and wind down"),
            rewardPence = 50L
        )
    )

    /**
     * Returns the curated starter Daily Standards appropriate for the chosen [ChildAgeMode].
     */
    fun starterStandardsForAgeMode(ageMode: ChildAgeMode): List<StarterStandardTemplate> = when (ageMode) {
        ChildAgeMode.EXPLORER -> EXPLORER_STARTER_STANDARDS
        ChildAgeMode.EARNER -> OPTIONAL_STARTER_STANDARDS
        ChildAgeMode.TEEN -> TEEN_STARTER_STANDARDS
    }

    /**
     * Dynamic helper preview shown inside the Starter Daily Standards toggle card.
     */
    fun starterStandardsPreviewSummary(ageMode: ChildAgeMode): String {
        val count = starterStandardsForAgeMode(ageMode).size
        val highlights = when (ageMode) {
            ChildAgeMode.EXPLORER -> "Make bed, Tidy toys, Clear plate, Bedtime"
            ChildAgeMode.EARNER -> "Make bed, School bag, Clear plate, Bedtime"
            ChildAgeMode.TEEN -> "Room reset, Study prep, Kitchen reset, Wind-down"
        }
        return "$count editable habits for ${ageMode.agesChipLabel} · $highlights"
    }

    /**
     * Canonical conversion between currency pence and points using FamilySettings.pointsPerPound.
     * Example: pointsPerPound = 100 -> 100p (£1.00) = 100 pts, 50p = 50 pts.
     */
    fun penceToPoints(pence: Long, pointsPerPound: Long): Long {
        if (pence <= 0L) return 0L
        val rate = pointsPerPound.coerceAtLeast(1L)
        return ((pence * rate) / 100L).coerceAtLeast(1L)
    }

    /**
     * Canonical conversion from points back to equivalent pence.
     */
    fun pointsToPence(points: Long, pointsPerPound: Long): Long {
        if (points <= 0L) return 0L
        val rate = pointsPerPound.coerceAtLeast(1L)
        return (points * 100L) / rate
    }

    /**
     * Enforces the family's Weekly Budget Cap so Home weekly earned, Wallet spendable balance,
     * and Ledger transaction amounts NEVER contradict each other.
     */
    fun applyWeeklyCap(
        rawAwardPence: Long,
        currentWeeklyEarnedPence: Long,
        weeklyBudgetPence: Long
    ): CapApplicationResult {
        val safeRaw = rawAwardPence.coerceAtLeast(0L)
        val safeCurrent = currentWeeklyEarnedPence.coerceAtLeast(0L)
        val safeCap = weeklyBudgetPence.coerceAtLeast(0L)

        if (safeCap <= 0L) {
            return CapApplicationResult(
                awardedPence = safeRaw,
                cappedOutPence = 0L,
                newWeeklyEarnedPence = safeCurrent + safeRaw,
                hitWeeklyCap = false
            )
        }

        val headroom = (safeCap - safeCurrent).coerceAtLeast(0L)
        val awarded = safeRaw.coerceAtMost(headroom)
        val cappedOut = (safeRaw - awarded).coerceAtLeast(0L)
        return CapApplicationResult(
            awardedPence = awarded,
            cappedOutPence = cappedOut,
            newWeeklyEarnedPence = safeCurrent + awarded,
            hitWeeklyCap = cappedOut > 0L
        )
    }

    /**
     * Checks whether a child has completed enough Daily Standards days this week
     * (e.g., 5 out of 7) to unlock earnings payout / cashout.
     */
    fun isStandardsUnlockMet(
        completedDaysThisWeek: Int,
        requiredUnlockDays: Long,
        payoutSchedule: PayoutSchedule
    ): Boolean {
        val required = requiredUnlockDays.coerceIn(1L, 7L).toInt()
        return completedDaysThisWeek >= required || payoutSchedule == PayoutSchedule.FLEXIBLE
    }

    /**
     * Computes the authoritative active streak so active completed days NEVER display "0d streak".
     * Combines stored streak with consecutive ISO date keys and current-week completed day runs.
     */
    fun effectiveStreakDays(
        child: ChildProfile,
        todayDateKey: String = RolloverCalculator.formatIsoDateKey(),
        todayDayCode: String = computeTodayDayCode()
    ): Long {
        val combinedDates = (child.completedDateKeys + child.excusedDateKeys).distinct()
        val dateRun = computeConsecutiveIsoDateRun(combinedDates, todayDateKey)
        val weekRun = computeCurrentWeekRun(child.weekCompletedDays, todayDayCode)
        val hasAnyActiveCompletion = child.completedDateKeys.contains(todayDateKey) ||
            child.excusedDateKeys.contains(todayDateKey) ||
            child.weekCompletedDays.isNotEmpty() ||
            child.excusedToday

        val baseline = maxOf(child.currentStreakDays, dateRun, weekRun)
        return if (hasAnyActiveCompletion) baseline.coerceAtLeast(1L) else baseline.coerceAtLeast(0L)
    }

    private fun computeConsecutiveIsoDateRun(dateKeys: List<String>, todayDateKey: String): Long {
        if (dateKeys.isEmpty()) return 0L
        val set = dateKeys.toSet()
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val startCal = Calendar.getInstance()
        val parsedToday = runCatching { formatter.parse(todayDateKey) }.getOrNull()
        if (parsedToday != null) {
            startCal.time = parsedToday
        }

        // Start counting from today if completed today, otherwise from yesterday if completed yesterday
        val todayKey = formatter.format(startCal.time)
        if (!set.contains(todayKey)) {
            startCal.add(Calendar.DAY_OF_YEAR, -1)
            val yestKey = formatter.format(startCal.time)
            if (!set.contains(yestKey)) return 0L
        }

        var count = 0L
        while (set.contains(formatter.format(startCal.time))) {
            count += 1L
            startCal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return count
    }

    private fun computeCurrentWeekRun(weekCompletedDays: List<String>, todayDayCode: String): Long {
        if (weekCompletedDays.isEmpty()) return 0L
        val todayIdx = WEEK_DAY_CODES.indexOf(todayDayCode).coerceAtLeast(0)
        val completedSet = weekCompletedDays.toSet()

        // Count contiguous days ending at today (or yesterday if today isn't completed yet)
        var cursor = if (completedSet.contains(WEEK_DAY_CODES[todayIdx])) {
            todayIdx
        } else if (todayIdx > 0 && completedSet.contains(WEEK_DAY_CODES[todayIdx - 1])) {
            todayIdx - 1
        } else {
            // Still at least 1 if child completed active days this week
            return completedSet.size.toLong().coerceAtLeast(1L)
        }

        var run = 0L
        while (cursor >= 0 && completedSet.contains(WEEK_DAY_CODES[cursor])) {
            run += 1L
            cursor -= 1
        }
        return run.coerceAtLeast(1L)
    }

    fun computeTodayDayCode(calendar: Calendar = Calendar.getInstance()): String {
        return when (calendar.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "M"
            Calendar.TUESDAY -> "T"
            Calendar.WEDNESDAY -> "W"
            Calendar.THURSDAY -> "Th"
            Calendar.FRIDAY -> "F"
            Calendar.SATURDAY -> "Sa"
            else -> "Su"
        }
    }

    fun isPaydayToday(
        schedule: PayoutSchedule,
        calendar: Calendar = Calendar.getInstance()
    ): Boolean {
        return when (schedule) {
            PayoutSchedule.WEEKLY_FRIDAY -> calendar.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
            PayoutSchedule.WEEKLY_SUNDAY -> calendar.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
            PayoutSchedule.MONTHLY -> {
                val day = calendar.get(Calendar.DAY_OF_MONTH)
                val maxDay = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
                day == maxDay || day == 1
            }
            PayoutSchedule.FLEXIBLE -> true
        }
    }

    fun paydayBannerTitle(schedule: PayoutSchedule): String = when (schedule) {
        PayoutSchedule.WEEKLY_FRIDAY -> "Friday Payday Summary Ready"
        PayoutSchedule.WEEKLY_SUNDAY -> "Sunday Payday Summary Ready"
        PayoutSchedule.MONTHLY -> "Monthly Payday Summary Ready"
        PayoutSchedule.FLEXIBLE -> "Flexible Payout Ready Anytime"
    }

    fun paydayScheduleSubtitle(schedule: PayoutSchedule): String = when (schedule) {
        PayoutSchedule.WEEKLY_FRIDAY -> "Payouts settle every Friday"
        PayoutSchedule.WEEKLY_SUNDAY -> "Payouts settle every Sunday"
        PayoutSchedule.MONTHLY -> "Payouts settle at the end of each month"
        PayoutSchedule.FLEXIBLE -> "Cash out anytime once earned"
    }
}
