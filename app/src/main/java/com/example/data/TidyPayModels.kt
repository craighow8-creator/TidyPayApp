package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class PayoutSchedule(val displayName: String, val shortLabel: String) {
    WEEKLY_FRIDAY("Weekly (Friday)", "Weekly · Fri"),
    WEEKLY_SUNDAY("Weekly (Sunday)", "Weekly · Sun"),
    MONTHLY("Monthly (End of Month)", "Monthly"),
    FLEXIBLE("Flexible (Anytime)", "Flexible");

    companion object {
        fun fromRaw(raw: String): PayoutSchedule =
            entries.firstOrNull { it.name == raw } ?: WEEKLY_FRIDAY
    }
}

enum class IrlSpendFundingSource {
    AVAILABLE_ONLY,
    VAULT_FIRST,
    AVAILABLE_THEN_VAULT
}

enum class StandardPeriod(val displayName: String) {
    MORNING("Morning"),
    AFTER_SCHOOL("After-School / College"),
    EVENING("Evening / Bedtime");

    companion object {
        fun fromRaw(raw: String): StandardPeriod =
            entries.firstOrNull { it.name == raw } ?: MORNING
    }
}

enum class StandardTaskState(val label: String) {
    NOT_STARTED("Not Started"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed")
}

enum class ChoreCategory(val displayName: String) {
    HOUSEHOLD("Household"),
    DEEP_CLEAN("Deep Clean"),
    OUTDOOR("Outdoor"),
    LEARNING("Learning"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String): ChoreCategory =
            entries.firstOrNull { it.name == raw } ?: HOUSEHOLD
    }
}

enum class ChoreRewardType(val displayName: String) {
    MONEY("Money"),
    POINTS("Points"),
    BOTH("Money + Points");

    companion object {
        fun fromRaw(raw: String): ChoreRewardType =
            entries.firstOrNull { it.name == raw } ?: MONEY
    }
}

enum class ChoreScheduleType(val displayName: String) {
    ONE_TIME("One-time"),
    DAILY("Daily"),
    WEEKLY("Weekly");

    companion object {
        fun fromRaw(raw: String): ChoreScheduleType =
            entries.firstOrNull { it.name == raw } ?: ONE_TIME
    }
}

enum class ChoreStatus(val label: String) {
    PROPOSED("Kid Proposal"),
    AVAILABLE("Available"),
    CLAIMED("Claimed"),
    IN_PROGRESS("In Progress"),
    AWAITING_APPROVAL("Awaiting Approval"),
    APPROVED("Approved");

    companion object {
        fun fromRaw(raw: String): ChoreStatus =
            entries.firstOrNull { it.name == raw } ?: AVAILABLE
    }
}

enum class RewardCategory(val displayName: String) {
    SCREEN_TIME("Screen Time"),
    TOYS("Toys"),
    OUTINGS("Outings"),
    TREATS("Treats"),
    PRIVILEGES("Privileges");

    companion object {
        fun fromRaw(raw: String): RewardCategory =
            entries.firstOrNull { it.name == raw } ?: SCREEN_TIME
    }
}

enum class TransactionType(val label: String) {
    EARN_CHORE("Chore Earned"),
    EARN_STANDARD("Daily Standards"),
    EARN_BONUS("Bonus"),
    REDEEM_REWARD("Reward Redeemed"),
    ADJUSTMENT("Adjustment"),
    BEHAVIOR_BONUS("Behaviour Bonus"),
    BEHAVIOR_DEDUCTION("Deduction"),
    CASHOUT_REQUEST("Cashout / Voucher"),
    PAYDAY_PAYOUT("Payday Payout"),
    VAULT_TRANSFER("Savings Vault"),
    INTEREST_EARNED("Vault Interest"),
    PARENT_MATCH("Parent Match"),
    CHARITY_GIFT("Give Jar Donation"),
    FAMILY_GOAL_CONTRIBUTION("Family Goal"),
    WEEKLY_ALLOWANCE("Weekly Allowance"),
    SCREEN_TIME_EARNED("Screen Time Banked"),
    SCREEN_TIME_USED("Screen Time Used"),
    GIFT_MONEY("Gift / Cash"),
    IRL_CARD_SPEND("Paid with Card"),
    ADVANCE_ISSUED("Advance / IOU"),
    ADVANCE_REPAYMENT("IOU Repayment");

    companion object {
        fun fromRaw(raw: String): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EARN_CHORE
    }
}

enum class ChildAgeMode(
    val displayName: String,
    val ageRange: String,
    val shortLabel: String,
    val agesChipLabel: String
) {
    EXPLORER("Little Explorer", "4–7 yrs", "Explorer", "Ages 4–7"),
    EARNER("Rising Earner", "8–11 yrs", "Earner", "Ages 8–11"),
    TEEN("Independent Teen", "12–16 yrs", "Teen", "Ages 12–16");

    companion object {
        fun fromRaw(raw: String): ChildAgeMode =
            entries.firstOrNull { it.name == raw } ?: EARNER
    }
}

enum class TransactionStatus(val label: String) {
    COMPLETED("Completed"),
    PENDING_FULFILLMENT("Pending Parent"),
    FULFILLED("Fulfilled"),
    REFUNDED("Refunded");

    companion object {
        fun fromRaw(raw: String): TransactionStatus =
            entries.firstOrNull { it.name == raw } ?: COMPLETED
    }
}

enum class SpotCheckStatus(val label: String) {
    REQUESTED("Photo Requested"),
    SUBMITTED("Submitted for Review"),
    PASSED("Passed");

    companion object {
        fun fromRaw(raw: String): SpotCheckStatus =
            entries.firstOrNull { it.name == raw } ?: REQUESTED
    }
}

enum class AppealStatus(val label: String) {
    NONE("Open"),
    APPEALED("Appealed"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String): AppealStatus =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class DeviceRole(val displayName: String) {
    PARENT_HUB("Parent Hub"),
    LINKED_CHILD("Linked Child Device");

    companion object {
        fun fromRaw(raw: String): DeviceRole =
            entries.firstOrNull { it.name == raw } ?: PARENT_HUB
    }
}

enum class AuditStatus(val label: String) {
    NONE("None"),
    FAILED("Parent Audit: Failed"),
    OVERRIDDEN_VOID("Failure Voided"),
    OVERRIDDEN_APPROVED("Manually Approved"),
    OVERRIDDEN_BONUS("Approved + Bonus");

    companion object {
        fun fromRaw(raw: String): AuditStatus =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

data class FamilySettings(
    val id: String = "primary",
    val familyName: String = "",
    val parentPin: String = "1234",
    val currencySymbol: String = "£",
    val pointsPerPound: Long = 100L,
    val weeklyBudgetPence: Long = 2000L,
    val standardsUnlockDays: Long = 5L,
    val payoutSchedule: String = PayoutSchedule.WEEKLY_FRIDAY.name,
    val lastDailyResetDate: String = "",
    val lastWeeklyResetKey: String = "",
    val remindersEnabled: Boolean = false,
    val morningReminderHour: Long = 8L,
    val eveningReminderHour: Long = 19L,
    val paydayReminderEnabled: Boolean = false,
    val approvalAlertsEnabled: Boolean = true,
    val dueSoonAlertsEnabled: Boolean = false,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Long = 21L,
    val quietEndHour: Long = 7L,
    val mutedReminderChildIds: List<String> = emptyList(),
    val schoolCalendarRegionId: String = SchoolCalendarRegistry.DEFAULT_REGION_ID,
    val customInsetDates: List<String> = emptyList(),
    val cloudBackupEnabled: Boolean = false,
    val cloudBackupAutoSync: Boolean = true,
    val lastCloudBackupEpochMs: Long = 0L,
    val lastLocalExportEpochMs: Long = 0L,
    val deviceRole: String = DeviceRole.PARENT_HUB.name,
    val pairedParentToken: String = "",
    val pairedParentName: String = "",
    val spendSplitPct: Int = 100,
    val saveSplitPct: Int = 0,
    val giveSplitPct: Int = 0,
    val savingsInterestRateBps: Int = 0,
    val parentMatchPercent: Int = 0,
    val lastInterestWeekKey: String = "",
    val pinHash: String = "",
    val pinSalt: String = "",
    val recoveryCodeHash: String = "",
    val recoveryCodeSalt: String = "",
    val failedPinAttempts: Int = 0,
    val pinLockoutUntilEpochMs: Long = 0L,
    val biometricUnlockEnabled: Boolean = false,
    val sharedGoalTitle: String = "",
    val sharedGoalTargetPence: Long = 0L,
    val sharedGoalSavedPence: Long = 0L,
    val sharedGoalActive: Boolean = false,
    val sharedGoalResetEpochMs: Long = 0L,
    val allowanceEnabled: Boolean = false,
    val weeklyAllowancePence: Long = 0L,
    val allowanceRequiresStandards: Boolean = true,
    val streakBonusPence: Long = 0L,
    val lastAllowanceWeekKey: String = "",
    val completedPaydaysCount: Int = 0,
    val lastReviewPromptEpochMs: Long = 0L,
    val autoPaydayEnabled: Boolean = false,
    val autoPaydayDayOfWeek: Int = 6,
    val autoPaydayHour: Int = 9,
    val lastAutoPaydayPeriodKey: String = "",
    val lastAutoPaydayBatchJson: String = "",
    val simpleModeEnabled: Boolean = false,
    val onboarded: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val payoutScheduleEnum: PayoutSchedule get() = PayoutSchedule.fromRaw(payoutSchedule)
    val deviceRoleEnum: DeviceRole get() = DeviceRole.fromRaw(deviceRole)
    val hasHashedPin: Boolean get() = pinHash.isNotBlank() && pinSalt.isNotBlank()
    val hasRecoveryCode: Boolean get() = recoveryCodeHash.isNotBlank() && recoveryCodeSalt.isNotBlank()
}

data class PairedDevice(
    val peerId: String = "",
    val deviceName: String = "",
    val linkedChildId: String = "",
    val linkedChildName: String = "",
    val pairingToken: String = "",
    val lastSyncedEpochMs: Long = 0L,
    val remoteResetArmed: Boolean = false,
    val lastRemoteResetEpochMs: Long = 0L,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

data class ChildProfile(
    val id: String = "",
    val name: String = "",
    val initial: String = "",
    val avatarColorHex: String = "#1A46A0",
    val balancePence: Long = 0L,
    val pointsBalance: Long = 0L,
    val weeklyEarnedPence: Long = 0L,
    val savedGoalPence: Long = 0L,
    val savingsGoalName: String = "",
    val savingsGoalTargetPence: Long = 2000L,
    val personalBestPence: Long = 0L,
    val currentStreakDays: Long = 0L,
    val excellentCount: Long = 0L,
    val excusedToday: Boolean = false,
    val weekCompletedDays: List<String> = emptyList(),
    val completedDateKeys: List<String> = emptyList(),
    val giveBalancePence: Long = 0L,
    val ageMode: String = ChildAgeMode.EARNER.name,
    val totalInterestEarnedPence: Long = 0L,
    val totalDonatedPence: Long = 0L,
    val earnedBadgeIds: List<String> = emptyList(),
    val screenTimeBankMinutes: Long = 0L,
    val activeScreenSessionLabel: String = "",
    val activeScreenSessionTotalSeconds: Long = 0L,
    val activeScreenSessionRemainingSeconds: Long = 0L,
    val activeScreenSessionStartedEpochMs: Long = 0L,
    val advanceOwedPence: Long = 0L,
    val advanceWeeklyRepayPence: Long = 0L,
    val allowancePaused: Boolean = false,
    val allowancePauseReason: String = "",
    val sickFreezeUntilIsoDate: String = "",
    val excusedDateKeys: List<String> = emptyList(),
    val groundedUntilEpochMs: Long = 0L,
    val groundedReason: String = "",
    val groundedLockRewards: Boolean = true,
    val groundedLockScreenTime: Boolean = true,
    val customWeeklyAllowancePence: Long = -1L,
    val morningStartMinute: Int = StandardTimeWindowEngine.USE_AGE_DEFAULT,
    val afterSchoolStartMinute: Int = StandardTimeWindowEngine.USE_AGE_DEFAULT,
    val eveningStartMinute: Int = StandardTimeWindowEngine.USE_AGE_DEFAULT,
    val auditBlockedDateKey: String = "",
    val auditBlockedReason: String = "",
    val auditBlockedItemId: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val displayInitial: String
        get() = initial.ifBlank { name.trim().firstOrNull()?.uppercase() ?: "?" }
    val ageModeEnum: ChildAgeMode
        get() = ChildAgeMode.fromRaw(ageMode)
    val hasScreenTimeSession: Boolean
        get() = activeScreenSessionStartedEpochMs > 0L || activeScreenSessionRemainingSeconds > 0L
    val hasActiveAdvance: Boolean
        get() = advanceOwedPence > 0L

    fun isSickFrozenOn(isoDate: String): Boolean {
        if (isoDate.isBlank()) return false
        return isoDate in excusedDateKeys
    }

    fun isSickFrozenToday(todayIso: String): Boolean =
        excusedToday ||
            isSickFrozenOn(todayIso) ||
            (todayIso.isNotBlank() && sickFreezeUntilIsoDate.isNotBlank() && todayIso <= sickFreezeUntilIsoDate)

    fun isGroundedActive(nowMs: Long = System.currentTimeMillis()): Boolean =
        groundedUntilEpochMs > nowMs

    fun isRewardsLockedByGrounded(nowMs: Long = System.currentTimeMillis()): Boolean =
        isGroundedActive(nowMs) && groundedLockRewards

    fun isScreenTimeLockedByGrounded(nowMs: Long = System.currentTimeMillis()): Boolean =
        isGroundedActive(nowMs) && groundedLockScreenTime

    fun isAuditBlockedOn(todayIso: String): Boolean =
        todayIso.isNotBlank() && auditBlockedDateKey == todayIso

    fun effectiveWeeklyAllowancePence(householdDefaultPence: Long): Long =
        if (customWeeklyAllowancePence >= 0L) customWeeklyAllowancePence else householdDefaultPence
}

data class DailyStandard(
    val id: String = "",
    val childId: String = "",
    val title: String = "",
    val description: String = "",
    val period: String = StandardPeriod.MORNING.name,
    val steps: List<String> = emptyList(),
    val schoolOnly: Boolean = false,
    val sharedTeam: Boolean = false,
    val inProgressToday: Boolean = false,
    val completedToday: Boolean = false,
    val verifiedByParent: Boolean = false,
    val flaggedNote: String = "",
    val rewardPence: Long = 50L,
    val sortOrder: Long = 0L,
    val activeDaysMask: Int = WeekdayScheduleMask.ALL_DAYS,
    val requiresPhotoProof: Boolean = false,
    val auditStatus: String = AuditStatus.NONE.name,
    val auditNote: String = "",
    val auditBeforeCapturedAtMs: Long = 0L,
    val auditAfterCapturedAtMs: Long = 0L,
    val auditLoggedAtMs: Long = 0L,
    val auditDateKey: String = "",
    val auditPrevCompleted: Boolean = false,
    val auditBeforeThumbId: String = "",
    val auditAfterThumbId: String = "",
    val progressDateKey: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val periodEnum: StandardPeriod get() = StandardPeriod.fromRaw(period)
    val auditStatusEnum: AuditStatus get() = AuditStatus.fromRaw(auditStatus)
    val isAuditFailed: Boolean get() = auditStatusEnum == AuditStatus.FAILED
    val isAwaitingSignOff: Boolean get() = completedToday && !verifiedByParent && !isAuditFailed
    val taskState: StandardTaskState
        get() = when {
            completedToday -> StandardTaskState.COMPLETED
            inProgressToday -> StandardTaskState.IN_PROGRESS
            else -> StandardTaskState.NOT_STARTED
        }

    fun hasStaleAuditForDate(todayIsoDate: String): Boolean {
        if (todayIsoDate.isBlank()) return false
        val hasAuditState = auditStatusEnum != AuditStatus.NONE ||
            auditNote.isNotBlank() ||
            auditDateKey.isNotBlank() ||
            auditLoggedAtMs > 0L
        if (!hasAuditState) return false
        if (auditDateKey.isNotBlank()) {
            return auditDateKey != todayIsoDate
        }
        val minRealEpochMs = 946_684_800_000L // 2000-01-01T00:00:00Z
        if (auditLoggedAtMs >= minRealEpochMs) {
            return RolloverCalculator.formatIsoDateKey(auditLoggedAtMs) < todayIsoDate
        }
        if (progressDateKey.isNotBlank()) {
            return progressDateKey != todayIsoDate
        }
        return updatedAtEpochMs >= minRealEpochMs &&
            RolloverCalculator.formatIsoDateKey(updatedAtEpochMs) < todayIsoDate
    }

    fun isAuditFailedForDate(todayIsoDate: String): Boolean =
        isAuditFailed && !hasStaleAuditForDate(todayIsoDate)

    fun isAwaitingSignOffForDate(todayIsoDate: String): Boolean =
        completedToday &&
            !verifiedByParent &&
            !isAuditFailedForDate(todayIsoDate) &&
            !hasStaleProgressForDate(todayIsoDate)

    fun hasStaleProgressForDate(todayIsoDate: String): Boolean {
        if (todayIsoDate.isBlank()) return false
        if (hasStaleAuditForDate(todayIsoDate)) return true
        val hasProgress = inProgressToday || completedToday || verifiedByParent || flaggedNote.isNotBlank()
        if (!hasProgress) return false
        if (progressDateKey.isNotBlank()) {
            return progressDateKey != todayIsoDate
        }
        // Legacy pre-v18 rows without progressDateKey: treat real calendar timestamps from an earlier day as stale.
        val minRealEpochMs = 946_684_800_000L // 2000-01-01T00:00:00Z
        return updatedAtEpochMs >= minRealEpochMs &&
            RolloverCalculator.formatIsoDateKey(updatedAtEpochMs) < todayIsoDate
    }

    fun normalizedForActiveDate(todayIsoDate: String): DailyStandard {
        val staleAudit = hasStaleAuditForDate(todayIsoDate)
        val staleProgress = hasStaleProgressForDate(todayIsoDate)
        if (!staleProgress && !staleAudit) return this
        return copy(
            inProgressToday = false,
            completedToday = false,
            verifiedByParent = false,
            flaggedNote = "",
            auditStatus = if (staleAudit) AuditStatus.NONE.name else auditStatus,
            auditNote = if (staleAudit) "" else auditNote,
            auditBeforeCapturedAtMs = if (staleAudit) 0L else auditBeforeCapturedAtMs,
            auditAfterCapturedAtMs = if (staleAudit) 0L else auditAfterCapturedAtMs,
            auditLoggedAtMs = if (staleAudit) 0L else auditLoggedAtMs,
            auditDateKey = if (staleAudit) "" else auditDateKey,
            auditPrevCompleted = if (staleAudit) false else auditPrevCompleted,
            auditBeforeThumbId = if (staleAudit) "" else auditBeforeThumbId,
            auditAfterThumbId = if (staleAudit) "" else auditAfterThumbId,
            progressDateKey = todayIsoDate
        )
    }
}

data class ChoreJob(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = ChoreCategory.HOUSEHOLD.name,
    val rewardPence: Long = 100L,
    val rewardPoints: Long = 100L,
    val rewardType: String = ChoreRewardType.MONEY.name,
    val durationMins: Long = 15L,
    val capLabel: String = "Daily cap: 1x",
    val scheduleType: String = ChoreScheduleType.ONE_TIME.name,
    val dueDateEpochMs: Long = 0L,
    val assignedChildId: String = "",
    val claimedByChildId: String = "",
    val status: String = ChoreStatus.AVAILABLE.name,
    val steps: List<String> = emptyList(),
    val cooldownHours: Long = 0L,
    val cooldownUntilEpochMs: Long = 0L,
    val lastApprovedBy: String = "",
    val rejectedReason: String = "",
    val hasBeforePhoto: Boolean = false,
    val hasAfterPhoto: Boolean = false,
    val qualityBonusAwarded: Boolean = false,
    val timerStartedEpochMs: Long = 0L,
    val timerRemainingSeconds: Long = 0L,
    val rotationChildIds: List<String> = emptyList(),
    val rotationCursor: Int = 0,
    val screenTimeMinutes: Long = 0L,
    val isKidProposal: Boolean = false,
    val proposedByChildId: String = "",
    val activeDaysMask: Int = WeekdayScheduleMask.ALL_DAYS,
    val requiresPhotoProof: Boolean = false,
    val auditStatus: String = AuditStatus.NONE.name,
    val auditNote: String = "",
    val auditBeforeCapturedAtMs: Long = 0L,
    val auditAfterCapturedAtMs: Long = 0L,
    val auditLoggedAtMs: Long = 0L,
    val auditDateKey: String = "",
    val auditPrevStatus: String = "",
    val auditBeforeThumbId: String = "",
    val auditAfterThumbId: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val categoryEnum: ChoreCategory get() = ChoreCategory.fromRaw(category)
    val rewardTypeEnum: ChoreRewardType get() = ChoreRewardType.fromRaw(rewardType)
    val scheduleTypeEnum: ChoreScheduleType get() = ChoreScheduleType.fromRaw(scheduleType)
    val statusEnum: ChoreStatus get() = ChoreStatus.fromRaw(status)
    val auditStatusEnum: AuditStatus get() = AuditStatus.fromRaw(auditStatus)
    val isAuditFailed: Boolean get() = auditStatusEnum == AuditStatus.FAILED

    fun hasStaleAuditForDate(todayIsoDate: String): Boolean {
        if (todayIsoDate.isBlank()) return false
        val hasAuditState = auditStatusEnum != AuditStatus.NONE ||
            auditNote.isNotBlank() ||
            auditDateKey.isNotBlank() ||
            auditLoggedAtMs > 0L
        if (!hasAuditState) return false
        if (auditDateKey.isNotBlank()) {
            return auditDateKey != todayIsoDate
        }
        val minRealEpochMs = 946_684_800_000L
        return auditLoggedAtMs >= minRealEpochMs &&
            RolloverCalculator.formatIsoDateKey(auditLoggedAtMs) < todayIsoDate
    }

    fun isAuditFailedForDate(todayIsoDate: String): Boolean =
        isAuditFailed && !hasStaleAuditForDate(todayIsoDate)

    val isTimerRunning: Boolean get() = timerStartedEpochMs > 0L
    val isRotating: Boolean get() = rotationChildIds.size >= 2

    fun currentRotationChildId(): String =
        if (rotationChildIds.isNotEmpty()) {
            rotationChildIds[rotationCursor.mod(rotationChildIds.size)]
        } else {
            assignedChildId
        }

    fun nextRotationChildId(): String? =
        if (rotationChildIds.size >= 2) {
            rotationChildIds[(rotationCursor + 1).mod(rotationChildIds.size)]
        } else {
            null
        }

    fun totalTimerDurationSeconds(): Long = (durationMins.coerceAtLeast(1L)) * 60L

    fun effectiveTimerRemainingSeconds(nowMs: Long = System.currentTimeMillis()): Long {
        val fallback = if (timerRemainingSeconds > 0L) timerRemainingSeconds else totalTimerDurationSeconds()
        if (timerStartedEpochMs <= 0L) return fallback
        val elapsedSec = ((nowMs - timerStartedEpochMs).coerceAtLeast(0L)) / 1000L
        return (timerRemainingSeconds - elapsedSec).coerceAtLeast(0L)
    }

    fun isInCooldown(nowMs: Long = System.currentTimeMillis()): Boolean =
        cooldownUntilEpochMs > nowMs && statusEnum == ChoreStatus.AVAILABLE

    fun cooldownRemainingText(nowMs: Long = System.currentTimeMillis()): String {
        val diffMs = (cooldownUntilEpochMs - nowMs).coerceAtLeast(0L)
        val totalMins = diffMs / 60_000L
        val hours = totalMins / 60L
        val mins = totalMins % 60L
        return if (hours > 0L) "${hours}h ${mins}m" else "${mins.coerceAtLeast(1L)}m"
    }
}

data class RewardItem(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = RewardCategory.SCREEN_TIME.name,
    val costPence: Long = 200L,
    val costPoints: Long = 200L,
    val iconKey: String = "tv",
    val active: Boolean = true,
    val screenTimeMinutes: Long = 0L,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val categoryEnum: RewardCategory get() = RewardCategory.fromRaw(category)
}

data class WalletTransaction(
    val id: String = "",
    val childId: String = "",
    val childName: String = "",
    val title: String = "",
    val type: String = TransactionType.EARN_CHORE.name,
    val amountPence: Long = 0L,
    val pointsDelta: Long = 0L,
    val status: String = TransactionStatus.COMPLETED.name,
    val rewardId: String = "",
    val spendCategory: String = SpendCategory.OTHER.name,
    val screenTimeMinutes: Long = 0L,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val typeEnum: TransactionType get() = TransactionType.fromRaw(type)
    val statusEnum: TransactionStatus get() = TransactionStatus.fromRaw(status)
    val spendCategoryEnum: SpendCategory get() = SpendCategory.fromRaw(spendCategory)
}

data class SpotCheckItem(
    val id: String = "",
    val childId: String = "",
    val childName: String = "",
    val room: String = "Bedroom",
    val status: String = SpotCheckStatus.REQUESTED.name,
    val note: String = "",
    val photoCount: Long = 0L,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val statusEnum: SpotCheckStatus get() = SpotCheckStatus.fromRaw(status)
}

data class IssueLogItem(
    val id: String = "",
    val childId: String = "",
    val childName: String = "",
    val title: String = "",
    val notes: String = "",
    val deductionPence: Long = 0L,
    val appealStatus: String = AppealStatus.NONE.name,
    val appealNote: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val appealStatusEnum: AppealStatus get() = AppealStatus.fromRaw(appealStatus)
}

data class BehaviorPreset(
    val id: String = "",
    val label: String = "",
    val amountPence: Long = 50L,
    val positive: Boolean = true,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

data class BehaviorNotice(
    val id: String = "",
    val childId: String = "",
    val label: String = "",
    val amountPence: Long = 0L,
    val dismissed: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

enum class WishCategory(val displayName: String) {
    TOYS_GAMES("Toys & Games"),
    TECH_GEAR("Tech & Gear"),
    SPORTS_OUTDOORS("Sports & Outdoors"),
    BOOKS_CREATIVE("Books & Creative"),
    EXPERIENCE("Experience"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): WishCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TOYS_GAMES
    }
}

data class WishListItem(
    val id: String = "",
    val childId: String = "",
    val title: String = "",
    val targetPence: Long = 1000L,
    val category: String = WishCategory.TOYS_GAMES.name,
    val notes: String = "",
    val priority: Int = 1,
    val hasPhoto: Boolean = false,
    val purchased: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val categoryEnum: WishCategory get() = WishCategory.fromRaw(category)
}

object SyncEntityType {
    const val CHILD = "CHILD"
    const val STANDARD = "STANDARD"
    const val CHORE = "CHORE"
    const val REWARD = "REWARD"
    const val SPOT_CHECK = "SPOT_CHECK"
    const val BEHAVIOR_PRESET = "BEHAVIOR_PRESET"
    const val WISH_ITEM = "WISH_ITEM"
    const val PERK_PROPOSAL = "PERK_PROPOSAL"
    const val TRANSACTION = "TRANSACTION"
}

data class SyncTombstone(
    val entityType: String = "",
    val entityId: String = "",
    val deletedAtEpochMs: Long = System.currentTimeMillis()
)

private val DAILY_STD_TX_DATE_REGEX = Regex("""^tx_std_.+_(\d{4}-\d{2}-\d{2})$""")

fun dailyStandardsEarnTxId(childId: String, isoDate: String): String =
    "tx_std_${childId.trim()}_${isoDate.trim()}"

fun extractDailyStandardsTxDateKey(tx: WalletTransaction): String {
    val match = DAILY_STD_TX_DATE_REGEX.find(tx.id.trim())
    if (match != null) return match.groupValues[1]
    return RolloverCalculator.formatIsoDateKey(tx.createdAtEpochMs)
}

// --- Formatting & Display Utilities ---

val WEEK_DAY_CODES = listOf("M", "T", "W", "Th", "F", "Sa", "Su")

fun formatCurrencyPence(pence: Long, symbol: String = "£"): String {
    val sign = if (pence < 0) "-" else ""
    val absolute = abs(pence)
    val pounds = absolute / 100
    val rem = absolute % 100
    return "$sign$symbol$pounds.${rem.toString().padStart(2, '0')}"
}

fun formatSignedCurrencyPence(pence: Long, symbol: String = "£"): String {
    val prefix = if (pence >= 0) "+" else "-"
    val absolute = abs(pence)
    val pounds = absolute / 100
    val rem = absolute % 100
    return "$prefix$symbol$pounds.${rem.toString().padStart(2, '0')}"
}

fun formatDueDate(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    val formatter = SimpleDateFormat("EEE, d MMM", Locale.UK)
    return formatter.format(Date(epochMs))
}

fun formatShortTimestamp(epochMs: Long): String {
    val safeMs = if (epochMs > 0L) epochMs else System.currentTimeMillis()
    val formatter = SimpleDateFormat("d MMM, HH:mm", Locale.UK)
    return formatter.format(Date(safeMs))
}
