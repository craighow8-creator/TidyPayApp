package com.example.notifications

import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.RolloverCalculator
import com.example.data.SchoolCalendarEvaluator
import com.example.data.StandardPeriod
import com.example.data.TidyPayEconomics
import com.example.data.WeekdayScheduleMask
import com.example.data.formatCurrencyPence

data class SmartNotificationCopy(
    val title: String,
    val body: String
)

/**
 * Pure deterministic engine for Smart Reminders, Quiet Hours, Per-Child Muting,
 * Due-Soon Chore Alerts, and Instant Parent Approval Notifications.
 * All counts and names come directly from real Room household data.
 */
object SmartReminderEngine {

    private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

    /**
     * Checks whether [hourOfDay] (0..23) falls inside quiet hours.
     * Supports both overnight ranges (e.g. 21 -> 7) and same-day ranges (e.g. 13 -> 15).
     */
    fun isWithinQuietHours(
        hourOfDay: Int,
        enabled: Boolean,
        startHour: Int,
        endHour: Int
    ): Boolean {
        if (!enabled) return false
        val h = hourOfDay.coerceIn(0, 23)
        val start = startHour.coerceIn(0, 23)
        val end = endHour.coerceIn(0, 23)
        if (start == end) return false
        return if (start > end) {
            // Overnight window, e.g., 21:00 -> 07:00
            h >= start || h < end
        } else {
            // Same-day window, e.g., 13:00 -> 15:00
            h in start until end
        }
    }

    fun isChildMuted(childId: String, mutedChildIds: List<String>): Boolean =
        childId.isNotBlank() && childId in mutedChildIds

    fun formatHourLabel(hour24: Int): String {
        val h = hour24.coerceIn(0, 23)
        val suffix = if (h >= 12) "PM" else "AM"
        val display12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return "$display12:00 $suffix"
    }

    /**
     * Builds a personalized morning check-in nudge listing remaining morning/daytime habits
     * for unmuted children (respecting school holiday/INSET auto-hiding).
     * Returns null if every unmuted child has already finished or is excused.
     */
    fun buildMorningDigest(
        children: List<ChildProfile>,
        standards: List<DailyStandard>,
        chores: List<ChoreJob>,
        settings: FamilySettings,
        isoDate: String = RolloverCalculator.formatIsoDateKey(),
        nowEpochMs: Long = System.currentTimeMillis()
    ): SmartNotificationCopy? {
        val activeChildren = children.filter { !it.excusedToday && !isChildMuted(it.id, settings.mutedReminderChildIds) }
        if (activeChildren.isEmpty()) return null

        val dayContext = SchoolCalendarEvaluator.evaluateDate(
            isoDate = isoDate,
            regionId = settings.schoolCalendarRegionId,
            customInsetDates = settings.customInsetDates
        )

        val todayCode = TidyPayEconomics.computeTodayDayCode()
        val childSummaries = activeChildren.mapNotNull { child ->
            val pendingHabits = standards.count { s ->
                (s.childId == child.id || s.sharedTeam) &&
                    !s.completedToday &&
                    (!s.schoolOnly || !dayContext.hideSchoolOnlyHabits) &&
                    WeekdayScheduleMask.isActiveOnDayCode(s.activeDaysMask, todayCode) &&
                    s.periodEnum != StandardPeriod.EVENING
            }
            val dueTodayChores = chores.count { c ->
                c.statusEnum in setOf(ChoreStatus.AVAILABLE, ChoreStatus.CLAIMED, ChoreStatus.IN_PROGRESS) &&
                    (c.assignedChildId == child.id || c.claimedByChildId == child.id) &&
                    WeekdayScheduleMask.isActiveOnDayCode(c.activeDaysMask, todayCode) &&
                    (c.dueDateEpochMs in 1L..(nowEpochMs + ONE_DAY_MS) || c.isRotating)
            }
            when {
                pendingHabits > 0 && dueTodayChores > 0 ->
                    "${child.name}: $pendingHabits ${plural(pendingHabits, "habit")} & $dueTodayChores ${plural(dueTodayChores, "chore")}"
                pendingHabits > 0 ->
                    "${child.name}: $pendingHabits morning ${plural(pendingHabits, "habit")}"
                dueTodayChores > 0 ->
                    "${child.name}: $dueTodayChores ${plural(dueTodayChores, "chore")} lined up"
                else -> null
            }
        }

        if (childSummaries.isEmpty()) return null
        val headline = if (dayContext.hideSchoolOnlyHabits) {
            "Morning Check-In (${dayContext.dayType.badgeLabel})"
        } else {
            "Morning Standards Check-In"
        }
        return SmartNotificationCopy(
            title = headline,
            body = "Ready to roll — ${childSummaries.joinToString(" · ")}."
        )
    }

    /**
     * Builds an evening wrap-up nudge for remaining daily habits and awaiting parent approvals.
     * Returns null when all unmuted children are 100% done and nothing awaits approval.
     */
    fun buildEveningDigest(
        children: List<ChildProfile>,
        standards: List<DailyStandard>,
        chores: List<ChoreJob>,
        settings: FamilySettings,
        isoDate: String = RolloverCalculator.formatIsoDateKey()
    ): SmartNotificationCopy? {
        val activeChildren = children.filter { !it.excusedToday && !isChildMuted(it.id, settings.mutedReminderChildIds) }
        val dayContext = SchoolCalendarEvaluator.evaluateDate(
            isoDate = isoDate,
            regionId = settings.schoolCalendarRegionId,
            customInsetDates = settings.customInsetDates
        )

        val todayCode = TidyPayEconomics.computeTodayDayCode()
        val remainingByChild = activeChildren.mapNotNull { child ->
            val left = standards.count { s ->
                (s.childId == child.id || s.sharedTeam) &&
                    !s.completedToday &&
                    (!s.schoolOnly || !dayContext.hideSchoolOnlyHabits) &&
                    WeekdayScheduleMask.isActiveOnDayCode(s.activeDaysMask, todayCode)
            }
            if (left > 0) "${child.name} ($left left)" else null
        }

        val awaitingApprovalCount = chores.count {
            it.statusEnum == ChoreStatus.AWAITING_APPROVAL &&
                !isChildMuted(it.claimedByChildId.ifBlank { it.assignedChildId }, settings.mutedReminderChildIds)
        }

        if (remainingByChild.isEmpty() && awaitingApprovalCount == 0) return null

        val parts = mutableListOf<String>()
        if (remainingByChild.isNotEmpty()) {
            parts += "Finish before midnight: ${remainingByChild.joinToString(", ")}"
        }
        if (awaitingApprovalCount > 0) {
            parts += "$awaitingApprovalCount ${plural(awaitingApprovalCount, "chore")} awaiting parent review"
        }
        return SmartNotificationCopy(
            title = "Evening Wrap-Up",
            body = "${parts.joinToString(". ")}."
        )
    }

    /**
     * Finds active chores that are overdue or due within the next 24 hours for unmuted children.
     * Returns null if no chores are due soon.
     */
    fun buildDueSoonDigest(
        children: List<ChildProfile>,
        chores: List<ChoreJob>,
        settings: FamilySettings,
        nowEpochMs: Long = System.currentTimeMillis()
    ): SmartNotificationCopy? {
        val childNames = children.associate { it.id to it.name }
        val dueSoon = chores.filter { chore ->
            val active = chore.statusEnum in setOf(ChoreStatus.AVAILABLE, ChoreStatus.CLAIMED, ChoreStatus.IN_PROGRESS)
            if (!active || chore.dueDateEpochMs <= 0L) return@filter false
            val targetChildId = chore.claimedByChildId.ifBlank { chore.assignedChildId }
            if (isChildMuted(targetChildId, settings.mutedReminderChildIds)) return@filter false
            chore.dueDateEpochMs <= nowEpochMs + ONE_DAY_MS
        }.sortedBy { it.dueDateEpochMs }

        if (dueSoon.isEmpty()) return null

        val overdueCount = dueSoon.count { it.dueDateEpochMs < nowEpochMs }
        val previewItems = dueSoon.take(3).map { chore ->
            val ownerId = chore.claimedByChildId.ifBlank { chore.assignedChildId }
            val ownerName = childNames[ownerId]
            if (ownerName != null) "${chore.title} ($ownerName)" else chore.title
        }
        val extraCount = (dueSoon.size - previewItems.size).coerceAtLeast(0)
        val suffix = if (extraCount > 0) " +$extraCount more" else ""
        val title = when {
            overdueCount > 0 && dueSoon.size == 1 -> "1 Chore Overdue"
            overdueCount > 0 -> "${dueSoon.size} Chores Due (${overdueCount} overdue)"
            dueSoon.size == 1 -> "1 Chore Due Soon"
            else -> "${dueSoon.size} Chores Due Soon"
        }
        return SmartNotificationCopy(
            title = title,
            body = "${previewItems.joinToString(", ")}$suffix."
        )
    }

    fun buildPaydayDigest(
        children: List<ChildProfile>,
        chores: List<ChoreJob>,
        settings: FamilySettings
    ): SmartNotificationCopy {
        val awaiting = chores.count { it.statusEnum == ChoreStatus.AWAITING_APPROVAL }
        val totalBalancePence = children.sumOf { it.balancePence.coerceAtLeast(0L) }
        val totalFormatted = formatCurrencyPence(totalBalancePence, settings.currencySymbol)
        val detail = if (awaiting > 0) {
            "$awaiting ${plural(awaiting, "chore")} awaiting approval · $totalFormatted ready across ${children.size} ${plural(children.size, "child", "children")}."
        } else {
            "Review earnings ($totalFormatted total), distribute weekly allowance, and celebrate Goal Zone milestones."
        }
        return SmartNotificationCopy(
            title = "TidyPay Payday Alert",
            body = detail
        )
    }

    fun buildStandardCompletedAlert(
        childName: String,
        standardTitle: String,
        periodLabel: String
    ): SmartNotificationCopy {
        val periodPart = periodLabel
            .replace('_', ' ')
            .lowercase()
            .replaceFirstChar { it.uppercase() }
            .takeIf { it.isNotBlank() }
        val suffix = if (periodPart != null) " ($periodPart)" else ""
        return SmartNotificationCopy(
            title = "Awaiting Sign-Off: $childName",
            body = "$childName completed \"$standardTitle\"$suffix. Open Admin HQ to review and sign off."
        )
    }

    fun buildChoreApprovalAlert(
        childName: String,
        choreTitle: String,
        rewardPence: Long,
        currencySymbol: String
    ): SmartNotificationCopy {
        val rewardPart = if (rewardPence > 0L) " (${formatCurrencyPence(rewardPence, currencySymbol)})" else ""
        return SmartNotificationCopy(
            title = "Approval Needed: $childName",
            body = "$childName finished \"$choreTitle\"$rewardPart. Open Admin HQ to review and pay."
        )
    }

    fun buildRewardRequestAlert(
        childName: String,
        rewardTitle: String,
        costPence: Long,
        currencySymbol: String
    ): SmartNotificationCopy {
        val costPart = if (costPence > 0L) " for ${formatCurrencyPence(costPence, currencySymbol)}" else ""
        return SmartNotificationCopy(
            title = "Reward Request: $childName",
            body = "$childName redeemed \"$rewardTitle\"$costPart. Tap to fulfill in Admin HQ."
        )
    }

    fun buildCashoutRequestAlert(
        childName: String,
        label: String,
        amountPence: Long,
        currencySymbol: String
    ): SmartNotificationCopy = SmartNotificationCopy(
        title = "Cashout Request: $childName",
        body = "$childName requested \"$label\" (${formatCurrencyPence(amountPence, currencySymbol)}). Review in Admin HQ."
    )

    fun buildSpotCheckSubmittedAlert(
        childName: String,
        room: String
    ): SmartNotificationCopy = SmartNotificationCopy(
        title = "Spot Check Photo: $childName",
        body = "$childName uploaded proof for the $room spot check. Open Admin HQ to verify."
    )

    fun buildIssueAppealAlert(
        childName: String,
        issueTitle: String
    ): SmartNotificationCopy = SmartNotificationCopy(
        title = "Appeal Filed: $childName",
        body = "$childName appealed \"$issueTitle\". Review their note in Admin HQ."
    )

    fun buildChoreProposalAlert(
        childName: String,
        choreTitle: String,
        suggestedPence: Long,
        currencySymbol: String
    ): SmartNotificationCopy {
        val pricePart = if (suggestedPence > 0L) " (${formatCurrencyPence(suggestedPence, currencySymbol)})" else ""
        return SmartNotificationCopy(
            title = "Job Idea from $childName",
            body = "$childName suggested \"$choreTitle\"$pricePart. Tap to approve or adjust price in Admin HQ."
        )
    }

    fun buildChildTaskNeedsAttentionAlert(
        taskTitle: String,
        isAuditFailed: Boolean,
        note: String = ""
    ): SmartNotificationCopy {
        val cleanNote = note.trim().take(120)
        return if (isAuditFailed) {
            SmartNotificationCopy(
                title = "Action Needed: $taskTitle",
                body = if (cleanNote.isNotBlank()) {
                    "$taskTitle was voided ($cleanNote) — Daily Unlock paused. Tap to check."
                } else {
                    "$taskTitle needs attention — Daily Unlock paused. Tap to check."
                }
            )
        } else {
            SmartNotificationCopy(
                title = "Action Needed: $taskTitle",
                body = if (cleanNote.isNotBlank()) {
                    "$taskTitle needs attention: $cleanNote"
                } else {
                    "$taskTitle needs attention — tap to check."
                }
            )
        }
    }

    fun buildChildProofRequestedAlert(taskTitle: String): SmartNotificationCopy =
        SmartNotificationCopy(
            title = "Photo Proof Requested",
            body = "Take a live camera photo for \"$taskTitle\" — tap to open."
        )

    fun buildChildEveningSignOffAlert(approvedCount: Int): SmartNotificationCopy =
        SmartNotificationCopy(
            title = "Evening Sign-Off Complete",
            body = if (approvedCount <= 1) {
                "Your parent signed off on your Daily Standard. Great job today!"
            } else {
                "Your parent signed off on $approvedCount Daily Standards. Great job today!"
            }
        )

    fun buildChildRewardApprovedAlert(rewardTitle: String): SmartNotificationCopy =
        SmartNotificationCopy(
            title = "Reward Approved!",
            body = "\"$rewardTitle\" was approved by your parent — tap to view."
        )

    private fun plural(count: Int, singular: String, pluralForm: String = "${singular}s"): String =
        if (count == 1) singular else pluralForm
}
