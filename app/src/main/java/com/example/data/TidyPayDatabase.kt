package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

// --- Room Type Converters ---

class TidyPayConverters {
    @TypeConverter
    fun fromStringList(list: List<String>): String =
        list.joinToString(separator = DELIMITER)

    @TypeConverter
    fun toStringList(raw: String): List<String> =
        if (raw.isEmpty()) emptyList() else raw.split(DELIMITER)

    companion object {
        private const val DELIMITER = "\u001F"
    }
}

// --- Room Entities ---

@Entity(tableName = "family_settings")
data class FamilySettingsEntity(
    @PrimaryKey val id: String = "primary",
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
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

@Entity(tableName = "paired_devices")
data class PairedDeviceEntity(
    @PrimaryKey val peerId: String,
    val deviceName: String,
    val linkedChildId: String,
    val linkedChildName: String,
    val pairingToken: String,
    val lastSyncedEpochMs: Long,
    val remoteResetArmed: Boolean,
    val lastRemoteResetEpochMs: Long,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "children")
data class ChildProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val initial: String,
    val avatarColorHex: String,
    val balancePence: Long,
    val pointsBalance: Long,
    val weeklyEarnedPence: Long,
    val savedGoalPence: Long,
    val savingsGoalName: String,
    val savingsGoalTargetPence: Long,
    val personalBestPence: Long,
    val currentStreakDays: Long,
    val excellentCount: Long,
    val excusedToday: Boolean,
    val weekCompletedDays: List<String>,
    val completedDateKeys: List<String>,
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
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "daily_standards")
data class DailyStandardEntity(
    @PrimaryKey val id: String,
    val childId: String,
    val title: String,
    val description: String,
    val period: String,
    val steps: List<String>,
    val schoolOnly: Boolean,
    val sharedTeam: Boolean,
    val inProgressToday: Boolean = false,
    val completedToday: Boolean,
    val verifiedByParent: Boolean,
    val flaggedNote: String,
    val rewardPence: Long,
    val sortOrder: Long,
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
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "chores")
data class ChoreJobEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val category: String,
    val rewardPence: Long,
    val rewardPoints: Long,
    val rewardType: String,
    val durationMins: Long,
    val capLabel: String,
    val scheduleType: String,
    val dueDateEpochMs: Long,
    val assignedChildId: String,
    val claimedByChildId: String,
    val status: String,
    val steps: List<String>,
    val cooldownHours: Long,
    val cooldownUntilEpochMs: Long,
    val lastApprovedBy: String,
    val rejectedReason: String,
    val hasBeforePhoto: Boolean,
    val hasAfterPhoto: Boolean,
    val qualityBonusAwarded: Boolean,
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
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "rewards")
data class RewardItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val category: String,
    val costPence: Long,
    val costPoints: Long,
    val iconKey: String,
    val active: Boolean,
    val screenTimeMinutes: Long = 0L,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "transactions")
data class WalletTransactionEntity(
    @PrimaryKey val id: String,
    val childId: String,
    val childName: String,
    val title: String,
    val type: String,
    val amountPence: Long,
    val pointsDelta: Long,
    val status: String,
    val rewardId: String,
    val spendCategory: String = SpendCategory.OTHER.name,
    val screenTimeMinutes: Long = 0L,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "spot_checks")
data class SpotCheckEntity(
    @PrimaryKey val id: String,
    val childId: String,
    val childName: String,
    val room: String,
    val status: String,
    val note: String,
    val photoCount: Long,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "issues")
data class IssueLogEntity(
    @PrimaryKey val id: String,
    val childId: String,
    val childName: String,
    val title: String,
    val notes: String,
    val deductionPence: Long,
    val appealStatus: String,
    val appealNote: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "behavior_presets")
data class BehaviorPresetEntity(
    @PrimaryKey val id: String,
    val label: String,
    val amountPence: Long,
    val positive: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "behavior_notices")
data class BehaviorNoticeEntity(
    @PrimaryKey val id: String,
    val childId: String,
    val label: String,
    val amountPence: Long,
    val dismissed: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

// --- Entity <-> Domain Mappers ---

fun FamilySettingsEntity.toDomain() = FamilySettings(
    id = id,
    familyName = familyName,
    parentPin = parentPin,
    currencySymbol = currencySymbol,
    pointsPerPound = pointsPerPound,
    weeklyBudgetPence = weeklyBudgetPence,
    standardsUnlockDays = standardsUnlockDays,
    payoutSchedule = payoutSchedule,
    lastDailyResetDate = lastDailyResetDate,
    lastWeeklyResetKey = lastWeeklyResetKey,
    remindersEnabled = remindersEnabled,
    morningReminderHour = morningReminderHour,
    eveningReminderHour = eveningReminderHour,
    paydayReminderEnabled = paydayReminderEnabled,
    approvalAlertsEnabled = approvalAlertsEnabled,
    dueSoonAlertsEnabled = dueSoonAlertsEnabled,
    quietHoursEnabled = quietHoursEnabled,
    quietStartHour = quietStartHour,
    quietEndHour = quietEndHour,
    mutedReminderChildIds = mutedReminderChildIds,
    schoolCalendarRegionId = schoolCalendarRegionId,
    customInsetDates = customInsetDates,
    cloudBackupEnabled = cloudBackupEnabled,
    cloudBackupAutoSync = cloudBackupAutoSync,
    lastCloudBackupEpochMs = lastCloudBackupEpochMs,
    lastLocalExportEpochMs = lastLocalExportEpochMs,
    deviceRole = deviceRole,
    pairedParentToken = pairedParentToken,
    pairedParentName = pairedParentName,
    spendSplitPct = spendSplitPct,
    saveSplitPct = saveSplitPct,
    giveSplitPct = giveSplitPct,
    savingsInterestRateBps = savingsInterestRateBps,
    parentMatchPercent = parentMatchPercent,
    lastInterestWeekKey = lastInterestWeekKey,
    pinHash = pinHash,
    pinSalt = pinSalt,
    recoveryCodeHash = recoveryCodeHash,
    recoveryCodeSalt = recoveryCodeSalt,
    failedPinAttempts = failedPinAttempts,
    pinLockoutUntilEpochMs = pinLockoutUntilEpochMs,
    biometricUnlockEnabled = biometricUnlockEnabled,
    sharedGoalTitle = sharedGoalTitle,
    sharedGoalTargetPence = sharedGoalTargetPence,
    sharedGoalSavedPence = sharedGoalSavedPence,
    sharedGoalActive = sharedGoalActive,
    sharedGoalResetEpochMs = sharedGoalResetEpochMs,
    allowanceEnabled = allowanceEnabled,
    weeklyAllowancePence = weeklyAllowancePence,
    allowanceRequiresStandards = allowanceRequiresStandards,
    streakBonusPence = streakBonusPence,
    lastAllowanceWeekKey = lastAllowanceWeekKey,
    completedPaydaysCount = completedPaydaysCount,
    lastReviewPromptEpochMs = lastReviewPromptEpochMs,
    autoPaydayEnabled = autoPaydayEnabled,
    autoPaydayDayOfWeek = autoPaydayDayOfWeek,
    autoPaydayHour = autoPaydayHour,
    lastAutoPaydayPeriodKey = lastAutoPaydayPeriodKey,
    lastAutoPaydayBatchJson = lastAutoPaydayBatchJson,
    simpleModeEnabled = simpleModeEnabled,
    onboarded = onboarded,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun FamilySettings.toEntity() = FamilySettingsEntity(
    id = id.ifBlank { "primary" },
    familyName = familyName,
    parentPin = parentPin,
    currencySymbol = currencySymbol,
    pointsPerPound = pointsPerPound,
    weeklyBudgetPence = weeklyBudgetPence,
    standardsUnlockDays = standardsUnlockDays,
    payoutSchedule = payoutSchedule,
    lastDailyResetDate = lastDailyResetDate,
    lastWeeklyResetKey = lastWeeklyResetKey,
    remindersEnabled = remindersEnabled,
    morningReminderHour = morningReminderHour,
    eveningReminderHour = eveningReminderHour,
    paydayReminderEnabled = paydayReminderEnabled,
    approvalAlertsEnabled = approvalAlertsEnabled,
    dueSoonAlertsEnabled = dueSoonAlertsEnabled,
    quietHoursEnabled = quietHoursEnabled,
    quietStartHour = quietStartHour,
    quietEndHour = quietEndHour,
    mutedReminderChildIds = mutedReminderChildIds,
    schoolCalendarRegionId = schoolCalendarRegionId,
    customInsetDates = customInsetDates,
    cloudBackupEnabled = cloudBackupEnabled,
    cloudBackupAutoSync = cloudBackupAutoSync,
    lastCloudBackupEpochMs = lastCloudBackupEpochMs,
    lastLocalExportEpochMs = lastLocalExportEpochMs,
    deviceRole = deviceRole,
    pairedParentToken = pairedParentToken,
    pairedParentName = pairedParentName,
    spendSplitPct = spendSplitPct,
    saveSplitPct = saveSplitPct,
    giveSplitPct = giveSplitPct,
    savingsInterestRateBps = savingsInterestRateBps,
    parentMatchPercent = parentMatchPercent,
    lastInterestWeekKey = lastInterestWeekKey,
    pinHash = pinHash,
    pinSalt = pinSalt,
    recoveryCodeHash = recoveryCodeHash,
    recoveryCodeSalt = recoveryCodeSalt,
    failedPinAttempts = failedPinAttempts,
    pinLockoutUntilEpochMs = pinLockoutUntilEpochMs,
    biometricUnlockEnabled = biometricUnlockEnabled,
    sharedGoalTitle = sharedGoalTitle,
    sharedGoalTargetPence = sharedGoalTargetPence,
    sharedGoalSavedPence = sharedGoalSavedPence,
    sharedGoalActive = sharedGoalActive,
    sharedGoalResetEpochMs = sharedGoalResetEpochMs,
    allowanceEnabled = allowanceEnabled,
    weeklyAllowancePence = weeklyAllowancePence,
    allowanceRequiresStandards = allowanceRequiresStandards,
    streakBonusPence = streakBonusPence,
    lastAllowanceWeekKey = lastAllowanceWeekKey,
    completedPaydaysCount = completedPaydaysCount,
    lastReviewPromptEpochMs = lastReviewPromptEpochMs,
    autoPaydayEnabled = autoPaydayEnabled,
    autoPaydayDayOfWeek = autoPaydayDayOfWeek,
    autoPaydayHour = autoPaydayHour,
    lastAutoPaydayPeriodKey = lastAutoPaydayPeriodKey,
    lastAutoPaydayBatchJson = lastAutoPaydayBatchJson,
    simpleModeEnabled = simpleModeEnabled,
    onboarded = onboarded,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun PairedDeviceEntity.toDomain() = PairedDevice(
    peerId = peerId,
    deviceName = deviceName,
    linkedChildId = linkedChildId,
    linkedChildName = linkedChildName,
    pairingToken = pairingToken,
    lastSyncedEpochMs = lastSyncedEpochMs,
    remoteResetArmed = remoteResetArmed,
    lastRemoteResetEpochMs = lastRemoteResetEpochMs,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun PairedDevice.toEntity() = PairedDeviceEntity(
    peerId = peerId,
    deviceName = deviceName,
    linkedChildId = linkedChildId,
    linkedChildName = linkedChildName,
    pairingToken = pairingToken,
    lastSyncedEpochMs = lastSyncedEpochMs,
    remoteResetArmed = remoteResetArmed,
    lastRemoteResetEpochMs = lastRemoteResetEpochMs,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun ChildProfileEntity.toDomain() = ChildProfile(
    id = id, name = name, initial = initial, avatarColorHex = avatarColorHex,
    balancePence = balancePence, pointsBalance = pointsBalance,
    weeklyEarnedPence = weeklyEarnedPence, savedGoalPence = savedGoalPence,
    savingsGoalName = savingsGoalName, savingsGoalTargetPence = savingsGoalTargetPence,
    personalBestPence = personalBestPence, currentStreakDays = currentStreakDays,
    excellentCount = excellentCount, excusedToday = excusedToday,
    weekCompletedDays = weekCompletedDays, completedDateKeys = completedDateKeys,
    giveBalancePence = giveBalancePence, ageMode = ageMode,
    totalInterestEarnedPence = totalInterestEarnedPence, totalDonatedPence = totalDonatedPence,
    earnedBadgeIds = earnedBadgeIds,
    screenTimeBankMinutes = screenTimeBankMinutes,
    activeScreenSessionLabel = activeScreenSessionLabel,
    activeScreenSessionTotalSeconds = activeScreenSessionTotalSeconds,
    activeScreenSessionRemainingSeconds = activeScreenSessionRemainingSeconds,
    activeScreenSessionStartedEpochMs = activeScreenSessionStartedEpochMs,
    advanceOwedPence = advanceOwedPence,
    advanceWeeklyRepayPence = advanceWeeklyRepayPence,
    allowancePaused = allowancePaused,
    allowancePauseReason = allowancePauseReason,
    sickFreezeUntilIsoDate = sickFreezeUntilIsoDate,
    excusedDateKeys = excusedDateKeys,
    groundedUntilEpochMs = groundedUntilEpochMs,
    groundedReason = groundedReason,
    groundedLockRewards = groundedLockRewards,
    groundedLockScreenTime = groundedLockScreenTime,
    customWeeklyAllowancePence = customWeeklyAllowancePence,
    morningStartMinute = morningStartMinute,
    afterSchoolStartMinute = afterSchoolStartMinute,
    eveningStartMinute = eveningStartMinute,
    auditBlockedDateKey = auditBlockedDateKey,
    auditBlockedReason = auditBlockedReason,
    auditBlockedItemId = auditBlockedItemId,
    createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun ChildProfile.toEntity() = ChildProfileEntity(
    id = id, name = name, initial = displayInitial, avatarColorHex = avatarColorHex,
    balancePence = balancePence, pointsBalance = pointsBalance,
    weeklyEarnedPence = weeklyEarnedPence, savedGoalPence = savedGoalPence,
    savingsGoalName = savingsGoalName, savingsGoalTargetPence = savingsGoalTargetPence,
    personalBestPence = personalBestPence, currentStreakDays = currentStreakDays,
    excellentCount = excellentCount, excusedToday = excusedToday,
    weekCompletedDays = weekCompletedDays, completedDateKeys = completedDateKeys,
    giveBalancePence = giveBalancePence, ageMode = ageMode,
    totalInterestEarnedPence = totalInterestEarnedPence, totalDonatedPence = totalDonatedPence,
    earnedBadgeIds = earnedBadgeIds,
    screenTimeBankMinutes = screenTimeBankMinutes,
    activeScreenSessionLabel = activeScreenSessionLabel,
    activeScreenSessionTotalSeconds = activeScreenSessionTotalSeconds,
    activeScreenSessionRemainingSeconds = activeScreenSessionRemainingSeconds,
    activeScreenSessionStartedEpochMs = activeScreenSessionStartedEpochMs,
    advanceOwedPence = advanceOwedPence,
    advanceWeeklyRepayPence = advanceWeeklyRepayPence,
    allowancePaused = allowancePaused,
    allowancePauseReason = allowancePauseReason,
    sickFreezeUntilIsoDate = sickFreezeUntilIsoDate,
    excusedDateKeys = excusedDateKeys,
    groundedUntilEpochMs = groundedUntilEpochMs,
    groundedReason = groundedReason,
    groundedLockRewards = groundedLockRewards,
    groundedLockScreenTime = groundedLockScreenTime,
    customWeeklyAllowancePence = customWeeklyAllowancePence,
    morningStartMinute = morningStartMinute,
    afterSchoolStartMinute = afterSchoolStartMinute,
    eveningStartMinute = eveningStartMinute,
    auditBlockedDateKey = auditBlockedDateKey,
    auditBlockedReason = auditBlockedReason,
    auditBlockedItemId = auditBlockedItemId,
    createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun DailyStandardEntity.toDomain() = DailyStandard(
    id = id, childId = childId, title = title, description = description,
    period = period, steps = steps, schoolOnly = schoolOnly, sharedTeam = sharedTeam,
    inProgressToday = inProgressToday, completedToday = completedToday,
    verifiedByParent = verifiedByParent, flaggedNote = flaggedNote,
    rewardPence = rewardPence, sortOrder = sortOrder,
    activeDaysMask = WeekdayScheduleMask.normalize(activeDaysMask),
    requiresPhotoProof = requiresPhotoProof,
    auditStatus = auditStatus,
    auditNote = auditNote,
    auditBeforeCapturedAtMs = auditBeforeCapturedAtMs,
    auditAfterCapturedAtMs = auditAfterCapturedAtMs,
    auditLoggedAtMs = auditLoggedAtMs,
    auditDateKey = auditDateKey,
    auditPrevCompleted = auditPrevCompleted,
    auditBeforeThumbId = auditBeforeThumbId,
    auditAfterThumbId = auditAfterThumbId,
    progressDateKey = progressDateKey,
    createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun DailyStandard.toEntity() = DailyStandardEntity(
    id = id, childId = childId, title = title, description = description,
    period = period, steps = steps, schoolOnly = schoolOnly, sharedTeam = sharedTeam,
    inProgressToday = inProgressToday, completedToday = completedToday,
    verifiedByParent = verifiedByParent, flaggedNote = flaggedNote,
    rewardPence = rewardPence, sortOrder = sortOrder,
    activeDaysMask = WeekdayScheduleMask.normalize(activeDaysMask),
    requiresPhotoProof = requiresPhotoProof,
    auditStatus = auditStatus,
    auditNote = auditNote,
    auditBeforeCapturedAtMs = auditBeforeCapturedAtMs,
    auditAfterCapturedAtMs = auditAfterCapturedAtMs,
    auditLoggedAtMs = auditLoggedAtMs,
    auditDateKey = auditDateKey,
    auditPrevCompleted = auditPrevCompleted,
    auditBeforeThumbId = auditBeforeThumbId,
    auditAfterThumbId = auditAfterThumbId,
    progressDateKey = progressDateKey,
    createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun ChoreJobEntity.toDomain() = ChoreJob(
    id = id, title = title, description = description, category = category,
    rewardPence = rewardPence, rewardPoints = rewardPoints, rewardType = rewardType,
    durationMins = durationMins, capLabel = capLabel, scheduleType = scheduleType,
    dueDateEpochMs = dueDateEpochMs, assignedChildId = assignedChildId,
    claimedByChildId = claimedByChildId, status = status, steps = steps,
    cooldownHours = cooldownHours, cooldownUntilEpochMs = cooldownUntilEpochMs,
    lastApprovedBy = lastApprovedBy, rejectedReason = rejectedReason,
    hasBeforePhoto = hasBeforePhoto, hasAfterPhoto = hasAfterPhoto,
    qualityBonusAwarded = qualityBonusAwarded,
    timerStartedEpochMs = timerStartedEpochMs,
    timerRemainingSeconds = timerRemainingSeconds,
    rotationChildIds = rotationChildIds,
    rotationCursor = rotationCursor,
    screenTimeMinutes = screenTimeMinutes,
    isKidProposal = isKidProposal,
    proposedByChildId = proposedByChildId,
    activeDaysMask = WeekdayScheduleMask.normalize(activeDaysMask),
    requiresPhotoProof = requiresPhotoProof,
    auditStatus = auditStatus,
    auditNote = auditNote,
    auditBeforeCapturedAtMs = auditBeforeCapturedAtMs,
    auditAfterCapturedAtMs = auditAfterCapturedAtMs,
    auditLoggedAtMs = auditLoggedAtMs,
    auditDateKey = auditDateKey,
    auditPrevStatus = auditPrevStatus,
    auditBeforeThumbId = auditBeforeThumbId,
    auditAfterThumbId = auditAfterThumbId,
    createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun ChoreJob.toEntity() = ChoreJobEntity(
    id = id, title = title, description = description, category = category,
    rewardPence = rewardPence, rewardPoints = rewardPoints, rewardType = rewardType,
    durationMins = durationMins, capLabel = capLabel, scheduleType = scheduleType,
    dueDateEpochMs = dueDateEpochMs, assignedChildId = assignedChildId,
    claimedByChildId = claimedByChildId, status = status, steps = steps,
    cooldownHours = cooldownHours, cooldownUntilEpochMs = cooldownUntilEpochMs,
    lastApprovedBy = lastApprovedBy, rejectedReason = rejectedReason,
    hasBeforePhoto = hasBeforePhoto, hasAfterPhoto = hasAfterPhoto,
    qualityBonusAwarded = qualityBonusAwarded,
    timerStartedEpochMs = timerStartedEpochMs,
    timerRemainingSeconds = timerRemainingSeconds,
    rotationChildIds = rotationChildIds,
    rotationCursor = rotationCursor,
    screenTimeMinutes = screenTimeMinutes,
    isKidProposal = isKidProposal,
    proposedByChildId = proposedByChildId,
    activeDaysMask = WeekdayScheduleMask.normalize(activeDaysMask),
    requiresPhotoProof = requiresPhotoProof,
    auditStatus = auditStatus,
    auditNote = auditNote,
    auditBeforeCapturedAtMs = auditBeforeCapturedAtMs,
    auditAfterCapturedAtMs = auditAfterCapturedAtMs,
    auditLoggedAtMs = auditLoggedAtMs,
    auditDateKey = auditDateKey,
    auditPrevStatus = auditPrevStatus,
    auditBeforeThumbId = auditBeforeThumbId,
    auditAfterThumbId = auditAfterThumbId,
    createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun RewardItemEntity.toDomain() = RewardItem(
    id = id, title = title, description = description, category = category,
    costPence = costPence, costPoints = costPoints, iconKey = iconKey, active = active,
    screenTimeMinutes = screenTimeMinutes,
    createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun RewardItem.toEntity() = RewardItemEntity(
    id = id, title = title, description = description, category = category,
    costPence = costPence, costPoints = costPoints, iconKey = iconKey, active = active,
    screenTimeMinutes = screenTimeMinutes,
    createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun WalletTransactionEntity.toDomain() = WalletTransaction(
    id = id, childId = childId, childName = childName, title = title, type = type,
    amountPence = amountPence, pointsDelta = pointsDelta, status = status,
    rewardId = rewardId, spendCategory = SpendCategory.fromRaw(spendCategory).name,
    screenTimeMinutes = screenTimeMinutes,
    createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun WalletTransaction.toEntity() = WalletTransactionEntity(
    id = id, childId = childId, childName = childName, title = title, type = type,
    amountPence = amountPence, pointsDelta = pointsDelta, status = status,
    rewardId = rewardId, spendCategory = SpendCategory.fromRaw(spendCategory).name,
    screenTimeMinutes = screenTimeMinutes,
    createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun SpotCheckEntity.toDomain() = SpotCheckItem(
    id = id, childId = childId, childName = childName, room = room, status = status,
    note = note, photoCount = photoCount, createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun SpotCheckItem.toEntity() = SpotCheckEntity(
    id = id, childId = childId, childName = childName, room = room, status = status,
    note = note, photoCount = photoCount, createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun IssueLogEntity.toDomain() = IssueLogItem(
    id = id, childId = childId, childName = childName, title = title, notes = notes,
    deductionPence = deductionPence, appealStatus = appealStatus, appealNote = appealNote,
    createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun IssueLogItem.toEntity() = IssueLogEntity(
    id = id, childId = childId, childName = childName, title = title, notes = notes,
    deductionPence = deductionPence, appealStatus = appealStatus, appealNote = appealNote,
    createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun BehaviorPresetEntity.toDomain() = BehaviorPreset(
    id = id, label = label, amountPence = amountPence, positive = positive,
    createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun BehaviorPreset.toEntity() = BehaviorPresetEntity(
    id = id, label = label, amountPence = amountPence, positive = positive,
    createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun BehaviorNoticeEntity.toDomain() = BehaviorNotice(
    id = id, childId = childId, label = label, amountPence = amountPence,
    dismissed = dismissed, createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

fun BehaviorNotice.toEntity() = BehaviorNoticeEntity(
    id = id, childId = childId, label = label, amountPence = amountPence,
    dismissed = dismissed, createdAtEpochMs = createdAtEpochMs, updatedAtEpochMs = updatedAtEpochMs
)

@Entity(tableName = "wish_items")
data class WishListEntity(
    @PrimaryKey val id: String,
    val childId: String,
    val title: String,
    val targetPence: Long,
    val category: String,
    val notes: String,
    val priority: Int,
    val hasPhoto: Boolean,
    val purchased: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "perk_proposals")
data class PerkProposalEntity(
    @PrimaryKey val id: String,
    val childId: String,
    val childName: String,
    val title: String,
    val category: String,
    val suggestedCostPence: Long,
    val note: String,
    val status: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

fun PerkProposalEntity.toDomain() = PerkProposal(
    id = id,
    childId = childId,
    childName = childName,
    title = title,
    category = category,
    suggestedCostPence = suggestedCostPence,
    note = note,
    status = status,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun PerkProposal.toEntity() = PerkProposalEntity(
    id = id,
    childId = childId,
    childName = childName,
    title = title,
    category = category,
    suggestedCostPence = suggestedCostPence,
    note = note,
    status = status,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun WishListEntity.toDomain() = WishListItem(
    id = id,
    childId = childId,
    title = title,
    targetPence = targetPence,
    category = category,
    notes = notes,
    priority = priority,
    hasPhoto = hasPhoto,
    purchased = purchased,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun WishListItem.toEntity() = WishListEntity(
    id = id,
    childId = childId,
    title = title,
    targetPence = targetPence,
    category = category,
    notes = notes,
    priority = priority,
    hasPhoto = hasPhoto,
    purchased = purchased,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

@Entity(
    tableName = "sync_tombstones",
    primaryKeys = ["entityType", "entityId"]
)
data class SyncTombstoneEntity(
    val entityType: String,
    val entityId: String,
    val deletedAtEpochMs: Long
)

fun SyncTombstoneEntity.toDomain() = SyncTombstone(
    entityType = entityType,
    entityId = entityId,
    deletedAtEpochMs = deletedAtEpochMs
)

fun SyncTombstone.toEntity() = SyncTombstoneEntity(
    entityType = entityType,
    entityId = entityId,
    deletedAtEpochMs = deletedAtEpochMs
)

// --- Room DAO ---

@Dao
interface TidyPayDao {

    // Settings
    @Query("SELECT * FROM family_settings WHERE id = 'primary' LIMIT 1")
    fun observeSettings(): Flow<FamilySettingsEntity?>

    @Query("SELECT * FROM family_settings WHERE id = 'primary' LIMIT 1")
    suspend fun getSettings(): FamilySettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(entity: FamilySettingsEntity)

    // Children
    @Query("SELECT * FROM children ORDER BY createdAtEpochMs ASC, name ASC")
    fun observeChildren(): Flow<List<ChildProfileEntity>>

    @Query("SELECT * FROM children WHERE id = :id LIMIT 1")
    suspend fun getChildById(id: String): ChildProfileEntity?

    @Query("SELECT * FROM children")
    suspend fun getAllChildren(): List<ChildProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChild(entity: ChildProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChildren(entities: List<ChildProfileEntity>)

    @Query("DELETE FROM children WHERE id = :id")
    suspend fun deleteChildById(id: String)

    // Daily Standards
    @Query("SELECT * FROM daily_standards ORDER BY sortOrder ASC, createdAtEpochMs ASC, id ASC")
    fun observeStandards(): Flow<List<DailyStandardEntity>>

    @Query("SELECT * FROM daily_standards WHERE id = :id LIMIT 1")
    suspend fun getStandardById(id: String): DailyStandardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStandard(entity: DailyStandardEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStandards(entities: List<DailyStandardEntity>)

    @Query("DELETE FROM daily_standards WHERE id = :id")
    suspend fun deleteStandardById(id: String)

    @Query("DELETE FROM daily_standards WHERE childId = :childId")
    suspend fun deleteStandardsForChild(childId: String)

    // Chores
    @Query("SELECT * FROM chores ORDER BY createdAtEpochMs DESC")
    fun observeChores(): Flow<List<ChoreJobEntity>>

    @Query("SELECT * FROM chores WHERE id = :id LIMIT 1")
    suspend fun getChoreById(id: String): ChoreJobEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChore(entity: ChoreJobEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChores(entities: List<ChoreJobEntity>)

    @Query("DELETE FROM chores WHERE id = :id")
    suspend fun deleteChoreById(id: String)

    // Rewards
    @Query("SELECT * FROM rewards ORDER BY costPence ASC, title ASC")
    fun observeRewards(): Flow<List<RewardItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReward(entity: RewardItemEntity)

    @Query("DELETE FROM rewards WHERE id = :id")
    suspend fun deleteRewardById(id: String)

    // Transactions
    @Query("SELECT * FROM transactions ORDER BY createdAtEpochMs DESC LIMIT 200")
    fun observeTransactions(): Flow<List<WalletTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(entity: WalletTransactionEntity)

    // Spot Checks
    @Query("SELECT * FROM spot_checks ORDER BY createdAtEpochMs DESC")
    fun observeSpotChecks(): Flow<List<SpotCheckEntity>>

    @Query("SELECT * FROM spot_checks WHERE id = :id LIMIT 1")
    suspend fun getSpotCheckById(id: String): SpotCheckEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSpotCheck(entity: SpotCheckEntity)

    @Query("DELETE FROM spot_checks WHERE id = :id")
    suspend fun deleteSpotCheckById(id: String)

    // Issues
    @Query("SELECT * FROM issues ORDER BY createdAtEpochMs DESC")
    fun observeIssues(): Flow<List<IssueLogEntity>>

    @Query("SELECT * FROM issues WHERE id = :id LIMIT 1")
    suspend fun getIssueById(id: String): IssueLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIssue(entity: IssueLogEntity)

    // Behavior Presets
    @Query("SELECT * FROM behavior_presets ORDER BY positive DESC, createdAtEpochMs ASC")
    fun observeBehaviorPresets(): Flow<List<BehaviorPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBehaviorPreset(entity: BehaviorPresetEntity)

    @Query("DELETE FROM behavior_presets WHERE id = :id")
    suspend fun deleteBehaviorPresetById(id: String)

    // Behavior Notices
    @Query("SELECT * FROM behavior_notices ORDER BY createdAtEpochMs DESC LIMIT 40")
    fun observeNotices(): Flow<List<BehaviorNoticeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotice(entity: BehaviorNoticeEntity)

    @Query("UPDATE behavior_notices SET dismissed = 1, updatedAtEpochMs = :nowMs WHERE id = :id")
    suspend fun dismissNoticeById(id: String, nowMs: Long)

    // Paired Devices (Nearby Connections P2P)
    @Query("SELECT * FROM paired_devices ORDER BY updatedAtEpochMs DESC")
    fun observePairedDevices(): Flow<List<PairedDeviceEntity>>

    @Query("SELECT * FROM paired_devices")
    suspend fun getAllPairedDevices(): List<PairedDeviceEntity>

    @Query("SELECT * FROM paired_devices WHERE peerId = :peerId LIMIT 1")
    suspend fun getPairedDeviceById(peerId: String): PairedDeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPairedDevice(entity: PairedDeviceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPairedDevices(entities: List<PairedDeviceEntity>)

    @Query("DELETE FROM paired_devices WHERE peerId = :peerId")
    suspend fun deletePairedDeviceById(peerId: String)

    // Snapshot bulk reads & writes for Vault Backup / Restore & P2P Sync
    @Query("SELECT * FROM daily_standards ORDER BY sortOrder ASC, createdAtEpochMs ASC, id ASC")
    suspend fun getAllStandards(): List<DailyStandardEntity>

    @Query("SELECT * FROM chores ORDER BY createdAtEpochMs DESC")
    suspend fun getAllChores(): List<ChoreJobEntity>

    @Query("SELECT * FROM rewards ORDER BY costPence ASC, title ASC")
    suspend fun getAllRewards(): List<RewardItemEntity>

    @Query("SELECT * FROM transactions ORDER BY createdAtEpochMs DESC LIMIT 250")
    suspend fun getAllTransactions(): List<WalletTransactionEntity>

    @Query("SELECT * FROM transactions ORDER BY createdAtEpochMs DESC")
    suspend fun getEntireLedger(): List<WalletTransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: String): WalletTransactionEntity?

    @Query("SELECT * FROM spot_checks ORDER BY createdAtEpochMs DESC")
    suspend fun getAllSpotChecks(): List<SpotCheckEntity>

    @Query("SELECT * FROM issues ORDER BY createdAtEpochMs DESC")
    suspend fun getAllIssues(): List<IssueLogEntity>

    @Query("SELECT * FROM behavior_presets ORDER BY positive DESC, createdAtEpochMs ASC")
    suspend fun getAllBehaviorPresets(): List<BehaviorPresetEntity>

    @Query("SELECT * FROM behavior_notices ORDER BY createdAtEpochMs DESC LIMIT 60")
    suspend fun getAllNotices(): List<BehaviorNoticeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRewards(entities: List<RewardItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(entities: List<WalletTransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSpotChecks(entities: List<SpotCheckEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIssues(entities: List<IssueLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBehaviorPresets(entities: List<BehaviorPresetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotices(entities: List<BehaviorNoticeEntity>)

    // Wish List Items
    @Query("SELECT * FROM wish_items ORDER BY purchased ASC, priority ASC, targetPence ASC, createdAtEpochMs DESC")
    fun observeWishItems(): Flow<List<WishListEntity>>

    @Query("SELECT * FROM wish_items ORDER BY purchased ASC, priority ASC, targetPence ASC, createdAtEpochMs DESC")
    suspend fun getAllWishItems(): List<WishListEntity>

    @Query("SELECT * FROM wish_items WHERE id = :id LIMIT 1")
    suspend fun getWishItemById(id: String): WishListEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWishItem(entity: WishListEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWishItems(entities: List<WishListEntity>)

    @Query("DELETE FROM wish_items WHERE id = :id")
    suspend fun deleteWishItemById(id: String)

    @Query("DELETE FROM wish_items WHERE childId = :childId")
    suspend fun deleteWishItemsForChild(childId: String)

    @Query("DELETE FROM wish_items")
    suspend fun deleteAllWishItems()

    // Child Perk Proposals (Admin HQ Approval Queue)
    @Query("SELECT * FROM perk_proposals ORDER BY createdAtEpochMs DESC")
    fun observePerkProposals(): Flow<List<PerkProposalEntity>>

    @Query("SELECT * FROM perk_proposals ORDER BY createdAtEpochMs DESC")
    suspend fun getAllPerkProposals(): List<PerkProposalEntity>

    @Query("SELECT * FROM perk_proposals WHERE id = :id LIMIT 1")
    suspend fun getPerkProposalById(id: String): PerkProposalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPerkProposal(entity: PerkProposalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPerkProposals(entities: List<PerkProposalEntity>)

    @Query("DELETE FROM perk_proposals WHERE id = :id")
    suspend fun deletePerkProposalById(id: String)

    @Query("DELETE FROM perk_proposals")
    suspend fun deleteAllPerkProposals()

    @Query("DELETE FROM transactions WHERE id IN (:ids)")
    suspend fun deleteTransactionsByIds(ids: List<String>)

    // Sync Deletion Tombstones
    @Query("SELECT * FROM sync_tombstones")
    suspend fun getAllTombstones(): List<SyncTombstoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTombstone(entity: SyncTombstoneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTombstones(entities: List<SyncTombstoneEntity>)

    @Query("DELETE FROM sync_tombstones")
    suspend fun deleteAllTombstones()

    // Atomic multi-table wipe for Danger Zone & Remote Reset
    @Transaction
    suspend fun resetAllTables() {
        deleteAllTombstones()
        deleteAllPerkProposals()
        deleteAllWishItems()
        deleteAllPairedDevices()
        deleteAllNotices()
        deleteAllPresets()
        deleteAllIssues()
        deleteAllSpotChecks()
        deleteAllTransactions()
        deleteAllRewards()
        deleteAllChores()
        deleteAllStandards()
        deleteAllChildren()
        deleteAllSettings()
    }

    @Query("DELETE FROM paired_devices")
    suspend fun deleteAllPairedDevices()

    @Query("DELETE FROM behavior_notices")
    suspend fun deleteAllNotices()

    @Query("DELETE FROM behavior_presets")
    suspend fun deleteAllPresets()

    @Query("DELETE FROM issues")
    suspend fun deleteAllIssues()

    @Query("DELETE FROM spot_checks")
    suspend fun deleteAllSpotChecks()

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()

    @Query("DELETE FROM rewards")
    suspend fun deleteAllRewards()

    @Query("DELETE FROM chores")
    suspend fun deleteAllChores()

    @Query("DELETE FROM daily_standards")
    suspend fun deleteAllStandards()

    @Query("DELETE FROM children")
    suspend fun deleteAllChildren()

    @Query("DELETE FROM family_settings")
    suspend fun deleteAllSettings()
}

// --- Room Database Singleton ---

@Database(
    entities = [
        FamilySettingsEntity::class,
        PairedDeviceEntity::class,
        ChildProfileEntity::class,
        DailyStandardEntity::class,
        ChoreJobEntity::class,
        RewardItemEntity::class,
        WalletTransactionEntity::class,
        SpotCheckEntity::class,
        IssueLogEntity::class,
        BehaviorPresetEntity::class,
        BehaviorNoticeEntity::class,
        WishListEntity::class,
        PerkProposalEntity::class,
        SyncTombstoneEntity::class
    ],
    version = 18,
    exportSchema = false
)
@TypeConverters(TidyPayConverters::class)
abstract class TidyPayDatabase : RoomDatabase() {

    abstract fun dao(): TidyPayDao

    companion object {
        @Volatile
        private var INSTANCE: TidyPayDatabase? = null

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // FamilySettings new columns (Upgrade 1 & Upgrade 3)
                db.execSQL("ALTER TABLE family_settings ADD COLUMN spendSplitPct INTEGER NOT NULL DEFAULT 100")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN saveSplitPct INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN giveSplitPct INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN savingsInterestRateBps INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN parentMatchPercent INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN lastInterestWeekKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN pinHash TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN pinSalt TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN recoveryCodeHash TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN recoveryCodeSalt TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN failedPinAttempts INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN pinLockoutUntilEpochMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN biometricUnlockEnabled INTEGER NOT NULL DEFAULT 0")

                // ChildProfile new columns (Upgrade 1 & Upgrade 2)
                db.execSQL("ALTER TABLE children ADD COLUMN giveBalancePence INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE children ADD COLUMN ageMode TEXT NOT NULL DEFAULT 'EARNER'")
                db.execSQL("ALTER TABLE children ADD COLUMN totalInterestEarnedPence INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE children ADD COLUMN totalDonatedPence INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE children ADD COLUMN earnedBadgeIds TEXT NOT NULL DEFAULT ''")

                // ChoreJob new timer columns (Upgrade 2)
                db.execSQL("ALTER TABLE chores ADD COLUMN timerStartedEpochMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chores ADD COLUMN timerRemainingSeconds INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Shared Family Goal columns
                db.execSQL("ALTER TABLE family_settings ADD COLUMN sharedGoalTitle TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN sharedGoalTargetPence INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN sharedGoalSavedPence INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN sharedGoalActive INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN sharedGoalResetEpochMs INTEGER NOT NULL DEFAULT 0")

                // Automatic Weekly Allowance Pack columns
                db.execSQL("ALTER TABLE family_settings ADD COLUMN allowanceEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN weeklyAllowancePence INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN allowanceRequiresStandards INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN streakBonusPence INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN lastAllowanceWeekKey TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chores ADD COLUMN rotationChildIds TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE chores ADD COLUMN rotationCursor INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE family_settings ADD COLUMN approvalAlertsEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN dueSoonAlertsEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN quietHoursEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN quietStartHour INTEGER NOT NULL DEFAULT 21")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN quietEndHour INTEGER NOT NULL DEFAULT 7")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN mutedReminderChildIds TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE children ADD COLUMN screenTimeBankMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE children ADD COLUMN activeScreenSessionLabel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE children ADD COLUMN activeScreenSessionTotalSeconds INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE children ADD COLUMN activeScreenSessionRemainingSeconds INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE children ADD COLUMN activeScreenSessionStartedEpochMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chores ADD COLUMN screenTimeMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE rewards ADD COLUMN screenTimeMinutes INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_8_9: Migration = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS wish_items (
                        id TEXT NOT NULL PRIMARY KEY,
                        childId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        targetPence INTEGER NOT NULL,
                        category TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        priority INTEGER NOT NULL,
                        hasPhoto INTEGER NOT NULL,
                        purchased INTEGER NOT NULL,
                        createdAtEpochMs INTEGER NOT NULL,
                        updatedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_9_10: Migration = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE children ADD COLUMN advanceOwedPence INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE children ADD COLUMN advanceWeeklyRepayPence INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE children ADD COLUMN allowancePaused INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE children ADD COLUMN allowancePauseReason TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE chores ADD COLUMN isKidProposal INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chores ADD COLUMN proposedByChildId TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_10_11: Migration = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE daily_standards ADD COLUMN activeDaysMask INTEGER NOT NULL DEFAULT 127")
                db.execSQL("ALTER TABLE chores ADD COLUMN activeDaysMask INTEGER NOT NULL DEFAULT 127")
                db.execSQL("ALTER TABLE transactions ADD COLUMN spendCategory TEXT NOT NULL DEFAULT 'OTHER'")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN completedPaydaysCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN lastReviewPromptEpochMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN autoPaydayEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN autoPaydayDayOfWeek INTEGER NOT NULL DEFAULT 6")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN autoPaydayHour INTEGER NOT NULL DEFAULT 9")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN lastAutoPaydayPeriodKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE family_settings ADD COLUMN lastAutoPaydayBatchJson TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS perk_proposals (
                        id TEXT NOT NULL PRIMARY KEY,
                        childId TEXT NOT NULL,
                        childName TEXT NOT NULL,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        suggestedCostPence INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        status TEXT NOT NULL,
                        createdAtEpochMs INTEGER NOT NULL,
                        updatedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_11_12: Migration = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE children ADD COLUMN sickFreezeUntilIsoDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE children ADD COLUMN excusedDateKeys TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE children ADD COLUMN groundedUntilEpochMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE children ADD COLUMN groundedReason TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE children ADD COLUMN groundedLockRewards INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE children ADD COLUMN groundedLockScreenTime INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE children ADD COLUMN customWeeklyAllowancePence INTEGER NOT NULL DEFAULT -1")
            }
        }

        val MIGRATION_12_13: Migration = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE children ADD COLUMN morningStartMinute INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE children ADD COLUMN afterSchoolStartMinute INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE children ADD COLUMN eveningStartMinute INTEGER NOT NULL DEFAULT -1")
            }
        }

        val MIGRATION_13_14: Migration = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_tombstones (
                        entityType TEXT NOT NULL,
                        entityId TEXT NOT NULL,
                        deletedAtEpochMs INTEGER NOT NULL,
                        PRIMARY KEY(entityType, entityId)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_14_15: Migration = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE family_settings ADD COLUMN simpleModeEnabled INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_15_16: Migration = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN screenTimeMinutes INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_16_17: Migration = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE children ADD COLUMN auditBlockedDateKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE children ADD COLUMN auditBlockedReason TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE children ADD COLUMN auditBlockedItemId TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE daily_standards ADD COLUMN requiresPhotoProof INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE daily_standards ADD COLUMN auditStatus TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE daily_standards ADD COLUMN auditNote TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE daily_standards ADD COLUMN auditBeforeCapturedAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE daily_standards ADD COLUMN auditAfterCapturedAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE daily_standards ADD COLUMN auditLoggedAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE daily_standards ADD COLUMN auditDateKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE daily_standards ADD COLUMN auditPrevCompleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE daily_standards ADD COLUMN auditBeforeThumbId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE daily_standards ADD COLUMN auditAfterThumbId TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE chores ADD COLUMN requiresPhotoProof INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chores ADD COLUMN auditStatus TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE chores ADD COLUMN auditNote TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE chores ADD COLUMN auditBeforeCapturedAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chores ADD COLUMN auditAfterCapturedAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chores ADD COLUMN auditLoggedAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chores ADD COLUMN auditDateKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE chores ADD COLUMN auditPrevStatus TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE chores ADD COLUMN auditBeforeThumbId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE chores ADD COLUMN auditAfterThumbId TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_17_18: Migration = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE daily_standards ADD COLUMN progressDateKey TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): TidyPayDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TidyPayDatabase::class.java,
                    "tidypay_local.db"
                )
                    .addMigrations(
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17,
                        MIGRATION_17_18
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
