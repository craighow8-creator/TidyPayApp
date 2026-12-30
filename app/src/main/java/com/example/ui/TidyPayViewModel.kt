package com.example.ui

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppealStatus
import com.example.data.AutoPaydayBatchRecord
import com.example.data.AutoPaydayScheduleHelper
import com.example.data.BehaviorNotice
import com.example.data.BehaviorPreset
import com.example.data.BucketSplitCalculator
import com.example.data.CareAndGrowthEngine
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.ChildTimeWindowSchedule
import com.example.data.ChoreCategory
import com.example.data.ChoreJob
import com.example.data.ChoreRewardType
import com.example.data.ChoreScheduleType
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.DayCalendarContext
import com.example.data.DeviceRole
import com.example.data.DriveAuthOutcome
import com.example.data.FamilySettings
import com.example.data.GoogleDriveBackupClient
import com.example.data.InAppReviewPolicy
import com.example.data.IssueLogItem
import com.example.data.LocalProofStore
import com.example.data.NearbySyncManager
import com.example.data.NearbyUiState
import com.example.data.OnboardingChildDraft
import com.example.data.PairedDevice
import com.example.data.PaydayMethod
import com.example.data.PayoutSchedule
import com.example.data.PerkProposal
import com.example.data.PerkProposalStatus
import com.example.data.PinSecurityManager
import com.example.data.PinVerificationResult
import com.example.data.RewardCategory
import com.example.data.RewardItem
import com.example.data.RolloverCalculator
import com.example.data.SchoolCalendarEvaluator
import com.example.data.SchoolCalendarRegistry
import com.example.data.ScreenTimeBankEngine
import com.example.data.SpendCategory
import com.example.data.SpotCheckItem
import com.example.data.SpotCheckStatus
import com.example.data.StandardPeriod
import com.example.data.StandardTaskState
import com.example.data.StandardTimeGateStatus
import com.example.data.StandardTimeWindowEngine
import com.example.data.StarterStandardTemplate
import com.example.data.TidyPayEconomics
import com.example.data.TidyPayRepository
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.VaultSnapshot
import com.example.data.VaultSnapshotSerializer
import com.example.data.WalletTransaction
import com.example.data.WeekdayScheduleMask
import com.example.data.WishCategory
import com.example.data.WishListItem
import com.example.data.formatCurrencyPence
import com.example.data.cloud.CloudHouseholdSyncEngine
import com.example.data.cloud.CloudResetOutcome
import com.example.data.cloud.CloudSessionState
import com.example.data.cloud.CloudSyncStatus
import com.example.data.cloud.ResetHouseholdUiState
import com.example.data.cloud.authStateFlow
import com.example.data.cloud.formatCloudJoinMessage
import com.example.data.cloud.mapFriendlyCloudSyncError
import com.example.data.cloud.signOutGoogle
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.example.notifications.AutoPaydayScheduler
import com.example.notifications.ReminderScheduleConfig
import com.example.notifications.SmartReminderEngine
import com.example.notifications.TidyPayReminderManager
import com.example.ui.theme.ParentLockTimeout
import com.example.ui.theme.TidyPayAppearancePreferences
import com.example.widget.TidyPayWidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "TidyPayVM"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

/**
 * Pure cold-start role routing rule:
 * - Onboarded Parent Hub devices (not linked as a cloud child, not kid-locked to a child)
 *   ALWAYS land directly in Admin HQ on cold start.
 * - Un-onboarded fresh installs, Cloud Sync child devices, and kid-locked devices stay
 *   on the child/first-run flow.
 */
internal fun resolveColdStartParentMode(
    settings: FamilySettings?,
    hasChildren: Boolean,
    isCloudChildDevice: Boolean,
    deviceOwnerChildId: String
): Boolean {
    if (settings == null || !settings.onboarded || !hasChildren) return false
    if (isCloudChildDevice) return false
    if (settings.deviceRoleEnum == DeviceRole.LINKED_CHILD) return false
    if (deviceOwnerChildId.isNotBlank()) return false
    return true
}

enum class ColdStartParentRoute {
    CHILD_FLOW,
    PARENT_LOCK_GATE,
    ADMIN_HQ_UNLOCKED
}

/**
 * Pure cold-start destination rule combining parent-device role detection with the
 * user's "Lock Admin HQ" security policy.
 * - Non-parent / child / un-onboarded devices -> [ColdStartParentRoute.CHILD_FLOW].
 * - Parent devices with [ParentLockTimeout.EVERY_LAUNCH] (default) or expired/cleared session
 *   -> [ColdStartParentRoute.PARENT_LOCK_GATE] (never opens Admin HQ unlocked, never flashes Child Home).
 * - Parent devices within their configured inactivity window (5 min / 15 min) with an active
 *   session -> [ColdStartParentRoute.ADMIN_HQ_UNLOCKED].
 */
internal fun resolveColdStartRoute(
    settings: FamilySettings?,
    hasChildren: Boolean,
    isCloudChildDevice: Boolean,
    deviceOwnerChildId: String,
    lockPolicy: ParentLockTimeout,
    lastParentActivityEpochMs: Long,
    nowMs: Long = System.currentTimeMillis()
): ColdStartParentRoute {
    if (!resolveColdStartParentMode(settings, hasChildren, isCloudChildDevice, deviceOwnerChildId)) {
        return ColdStartParentRoute.CHILD_FLOW
    }
    return if (TidyPayAppearancePreferences.shouldRequireParentLock(lockPolicy, lastParentActivityEpochMs, nowMs)) {
        ColdStartParentRoute.PARENT_LOCK_GATE
    } else {
        ColdStartParentRoute.ADMIN_HQ_UNLOCKED
    }
}

data class BehaviorUndoRecord(
    val childId: String,
    val childName: String,
    val label: String,
    val amountPence: Long
)

sealed interface ActionableUndoCommand {
    val label: String

    data class StandardStates(
        override val label: String,
        val previousStates: List<Pair<String, StandardTaskState>>
    ) : ActionableUndoCommand

    data class ChoreClaim(
        override val label: String,
        val choreId: String
    ) : ActionableUndoCommand

    data class BehaviorAdjustment(
        override val label: String,
        val record: BehaviorUndoRecord
    ) : ActionableUndoCommand
}

data class CelebrationEvent(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val isGold: Boolean = false
)

data class TidyPayDashboardData(
    val settings: FamilySettings,
    val children: List<ChildProfile>,
    val activeChild: ChildProfile?,
    val standards: List<DailyStandard>,
    val chores: List<ChoreJob>,
    val rewards: List<RewardItem>,
    val transactions: List<WalletTransaction>,
    val spotChecks: List<SpotCheckItem>,
    val issues: List<IssueLogItem>,
    val behaviorPresets: List<BehaviorPreset>,
    val notices: List<BehaviorNotice>,
    val todayDayCode: String,
    val todayIsoDate: String,
    val isPaydayDay: Boolean,
    val pairedDevices: List<PairedDevice> = emptyList(),
    val wishItems: List<WishListItem> = emptyList(),
    val perkProposals: List<PerkProposal> = emptyList(),
    val dayCalendarContext: DayCalendarContext = SchoolCalendarEvaluator.evaluateDate(
        isoDate = todayIsoDate,
        regionId = settings.schoolCalendarRegionId,
        customInsetDates = settings.customInsetDates
    ),
    val currentLocalMinuteOfDay: Int = StandardTimeWindowEngine.currentLocalMinuteOfDay()
) {
    val hasLocalHistoryToMigrate: Boolean
        get() = transactions.isNotEmpty() ||
            chores.isNotEmpty() ||
            issues.isNotEmpty() ||
            spotChecks.isNotEmpty() ||
            wishItems.isNotEmpty() ||
            perkProposals.isNotEmpty() ||
            children.any {
                it.balancePence != 0L ||
                    it.savedGoalPence != 0L ||
                    it.pointsBalance != 0L ||
                    it.weekCompletedDays.isNotEmpty()
            }

    val activeChildTimeSchedule: ChildTimeWindowSchedule
        get() = StandardTimeWindowEngine.resolveSchedule(activeChild)

    fun timeGateFor(standard: DailyStandard): StandardTimeGateStatus =
        StandardTimeWindowEngine.evaluateStandard(
            standard = standard,
            dayCalendarContext = dayCalendarContext,
            currentMinuteOfDay = currentLocalMinuteOfDay,
            child = activeChild
        )

    fun timeGateForPeriod(period: StandardPeriod): StandardTimeGateStatus =
        StandardTimeWindowEngine.evaluate(
            period = period,
            dayCalendarContext = dayCalendarContext,
            currentMinuteOfDay = currentLocalMinuteOfDay,
            schedule = activeChildTimeSchedule
        )

    val activeChildWishItems: List<WishListItem>
        get() = activeChild?.let { child ->
            wishItems.filter { it.childId == child.id }
        } ?: emptyList()

    /** All configured standards for the active child (used in Admin HQ management). */
    val activeChildAllStandards: List<DailyStandard>
        get() = activeChild?.let { child ->
            standards.filter { it.childId == child.id }
        } ?: emptyList()

    /**
     * Active daily standards visible today.
     * Filters by both school-holiday/INSET calendar rules AND custom weekday schedules.
     */
    val activeChildStandards: List<DailyStandard>
        get() = activeChildAllStandards.filter { std ->
            (!dayCalendarContext.hideSchoolOnlyHabits || !std.schoolOnly) &&
                WeekdayScheduleMask.isActiveOnDayCode(std.activeDaysMask, todayDayCode)
        }

    val hiddenSchoolStandardsCount: Int
        get() = if (dayCalendarContext.hideSchoolOnlyHabits) {
            activeChildAllStandards.count { it.schoolOnly }
        } else {
            0
        }

    val activeChildSpotChecks: List<SpotCheckItem>
        get() = activeChild?.let { child ->
            spotChecks.filter { it.childId == child.id && it.statusEnum != SpotCheckStatus.PASSED }
        } ?: emptyList()

    val activeChildIssues: List<IssueLogItem>
        get() = activeChild?.let { child ->
            issues.filter { it.childId == child.id && it.appealStatusEnum != AppealStatus.RESOLVED }
        } ?: emptyList()

    val activeChildNotices: List<BehaviorNotice>
        get() = activeChild?.let { child ->
            notices.filter { it.childId == child.id && !it.dismissed }
        } ?: emptyList()

    val activeChildSentBackChores: List<ChoreJob>
        get() = activeChild?.let { child ->
            chores.filter {
                it.claimedByChildId == child.id &&
                    it.statusEnum == ChoreStatus.IN_PROGRESS &&
                    it.rejectedReason.isNotBlank()
            }
        } ?: emptyList()

    val pendingApprovalChores: List<ChoreJob>
        get() = chores.filter { it.statusEnum == ChoreStatus.AWAITING_APPROVAL }

    val pendingKidProposals: List<ChoreJob>
        get() = chores.filter { it.statusEnum == ChoreStatus.PROPOSED }

    val activeChildProposals: List<ChoreJob>
        get() = activeChild?.let { child ->
            chores.filter {
                it.statusEnum == ChoreStatus.PROPOSED &&
                    (it.proposedByChildId == child.id || it.assignedChildId == child.id)
            }
        } ?: emptyList()

    val pendingFulfillmentRedemptions: List<WalletTransaction>
        get() = transactions.filter { it.statusEnum == TransactionStatus.PENDING_FULFILLMENT }

    val submittedSpotChecks: List<SpotCheckItem>
        get() = spotChecks.filter { it.statusEnum == SpotCheckStatus.SUBMITTED }

    val openSpotChecks: List<SpotCheckItem>
        get() = spotChecks.filter { it.statusEnum != SpotCheckStatus.PASSED }

    val openOrAppealedIssues: List<IssueLogItem>
        get() = issues.filter { it.appealStatusEnum != AppealStatus.RESOLVED }

    val pendingPerkProposals: List<PerkProposal>
        get() = perkProposals.filter { it.statusEnum == PerkProposalStatus.PENDING }

    val activeChildPendingPerkProposals: List<PerkProposal>
        get() = activeChild?.let { child ->
            pendingPerkProposals.filter { it.childId == child.id }
        } ?: emptyList()

    val standardsAwaitingSignOff: List<DailyStandard>
        get() = standards.filter { it.isAwaitingSignOffForDate(todayIsoDate) }

    val failedAuditStandards: List<DailyStandard>
        get() = standards.filter { it.isAuditFailedForDate(todayIsoDate) }

    val failedAuditChores: List<ChoreJob>
        get() = chores.filter { it.isAuditFailedForDate(todayIsoDate) }

    val lastActiveAutoPaydayBatch: AutoPaydayBatchRecord?
        get() = AutoPaydayBatchRecord.fromJson(settings.lastAutoPaydayBatchJson)
            ?.takeIf { !it.undone && (it.paidChildren.isNotEmpty() || it.skippedChildren.isNotEmpty()) }

    val pendingNotificationCount: Int
        get() = pendingApprovalChores.size +
            standardsAwaitingSignOff.size +
            failedAuditStandards.size +
            failedAuditChores.size +
            pendingKidProposals.size +
            pendingPerkProposals.size +
            pendingFulfillmentRedemptions.size +
            submittedSpotChecks.size +
            issues.count { it.appealStatusEnum == AppealStatus.APPEALED } +
            (lastActiveAutoPaydayBatch?.skippedChildren?.size ?: 0)

    fun effectiveStreakFor(child: ChildProfile): Long =
        TidyPayEconomics.effectiveStreakDays(
            child = child,
            todayDateKey = todayIsoDate,
            todayDayCode = todayDayCode
        )

    fun isCashoutUnlocked(child: ChildProfile): Boolean =
        !child.isAuditBlockedOn(todayIsoDate) &&
            TidyPayEconomics.isStandardsUnlockMet(
                completedDaysThisWeek = child.weekCompletedDays.size,
                requiredUnlockDays = settings.standardsUnlockDays,
                payoutSchedule = settings.payoutScheduleEnum
            )

    fun pendingEarningsForChild(childId: String): Long =
        chores.filter { it.claimedByChildId == childId && it.statusEnum == ChoreStatus.AWAITING_APPROVAL }
            .sumOf { if (it.rewardTypeEnum == ChoreRewardType.POINTS) 0L else it.rewardPence }

    fun weeklyJobEarningsForChild(childId: String): Long {
        val weekAgoMs = System.currentTimeMillis() - 7L * 86_400_000L
        return transactions
            .filter {
                it.childId == childId &&
                    (it.typeEnum == TransactionType.EARN_CHORE || it.typeEnum == TransactionType.EARN_BONUS) &&
                    it.createdAtEpochMs >= weekAgoMs
            }
            .sumOf { it.amountPence.coerceAtLeast(0L) }
    }
}

data class PendingRestoreNeedingPin(
    val snapshot: VaultSnapshot,
    val sourceLabel: String
)

class TidyPayViewModel(
    private val repository: TidyPayRepository,
    private val proofStore: LocalProofStore,
    private val appContext: Context
) : ViewModel() {

    private val _selectedChildId = MutableStateFlow<String?>(null)

    private val _deviceOwnerChildId = MutableStateFlow("")
    val deviceOwnerChildId: StateFlow<String> = _deviceOwnerChildId.asStateFlow()

    private val _proofVersion = MutableStateFlow(0)
    val proofVersion: StateFlow<Int> = _proofVersion.asStateFlow()

    private val _proofStorageBytes = MutableStateFlow(0L)
    val proofStorageBytes: StateFlow<Long> = _proofStorageBytes.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isParentMode = MutableStateFlow(false)
    val isParentMode: StateFlow<Boolean> = _isParentMode.asStateFlow()

    private val _isParentLockGateVisible = MutableStateFlow(false)
    val isParentLockGateVisible: StateFlow<Boolean> = _isParentLockGateVisible.asStateFlow()

    private val _isStartupReady = MutableStateFlow(false)
    val isStartupReady: StateFlow<Boolean> = _isStartupReady.asStateFlow()

    @Volatile
    private var hasUserExplicitlyChangedParentMode: Boolean = false

    private fun applyColdStartRoute(route: ColdStartParentRoute) {
        when (route) {
            ColdStartParentRoute.PARENT_LOCK_GATE -> {
                _isParentMode.value = false
                _isParentLockGateVisible.value = true
            }
            ColdStartParentRoute.ADMIN_HQ_UNLOCKED -> {
                _isParentLockGateVisible.value = false
                _isParentMode.value = true
                TidyPayAppearancePreferences.recordParentActivity(appContext)
            }
            ColdStartParentRoute.CHILD_FLOW -> {
                _isParentLockGateVisible.value = false
                _isParentMode.value = false
            }
        }
    }

    private val _pinErrorMessage = MutableStateFlow<String?>(null)
    val pinErrorMessage: StateFlow<String?> = _pinErrorMessage.asStateFlow()

    private val _pinLockoutUntilMs = MutableStateFlow(0L)
    val pinLockoutUntilMs: StateFlow<Long> = _pinLockoutUntilMs.asStateFlow()

    private val _pendingRecoveryCodeToShow = MutableStateFlow<String?>(null)
    val pendingRecoveryCodeToShow: StateFlow<String?> = _pendingRecoveryCodeToShow.asStateFlow()

    private val _pendingSetupRecoveryCode = MutableStateFlow<String?>(null)
    val pendingSetupRecoveryCode: StateFlow<String?> = _pendingSetupRecoveryCode.asStateFlow()

    private val _forcePinResetAfterRecovery = MutableStateFlow(false)
    val forcePinResetAfterRecovery: StateFlow<Boolean> = _forcePinResetAfterRecovery.asStateFlow()

    private val _lastBehaviorUndo = MutableStateFlow<BehaviorUndoRecord?>(null)
    val lastBehaviorUndo: StateFlow<BehaviorUndoRecord?> = _lastBehaviorUndo.asStateFlow()

    private val _pendingUndoAction = MutableStateFlow<ActionableUndoCommand?>(null)
    val pendingUndoAction: StateFlow<ActionableUndoCommand?> = _pendingUndoAction.asStateFlow()

    private val _celebrationEvent = MutableStateFlow<CelebrationEvent?>(null)
    val celebrationEvent: StateFlow<CelebrationEvent?> = _celebrationEvent.asStateFlow()

    @Volatile
    private var lastBackgroundEpochMs: Long = 0L

    private enum class DrivePendingAction { BACKUP, RESTORE, ENABLE_AND_BACKUP, DELETE_BACKUP_AND_RESET }

    private val driveClient = GoogleDriveBackupClient(appContext)

    private val _driveBackupBusy = MutableStateFlow(false)
    val driveBackupBusy: StateFlow<Boolean> = _driveBackupBusy.asStateFlow()

    private val _pendingDriveConsentIntent = MutableStateFlow<PendingIntent?>(null)
    val pendingDriveConsentIntent: StateFlow<PendingIntent?> = _pendingDriveConsentIntent.asStateFlow()

    private val _pendingEncryptedImportUri = MutableStateFlow<Uri?>(null)
    val pendingEncryptedImportUri: StateFlow<Uri?> = _pendingEncryptedImportUri.asStateFlow()

    private val _encryptedImportError = MutableStateFlow<String?>(null)
    val encryptedImportError: StateFlow<String?> = _encryptedImportError.asStateFlow()

    private val _pendingRestoreNeedingPin = MutableStateFlow<PendingRestoreNeedingPin?>(null)
    val pendingRestoreNeedingPin: StateFlow<PendingRestoreNeedingPin?> = _pendingRestoreNeedingPin.asStateFlow()

    private val _restorePinError = MutableStateFlow<String?>(null)
    val restorePinError: StateFlow<String?> = _restorePinError.asStateFlow()

    private val _isCloudDisconnected = MutableStateFlow(false)
    val isCloudDisconnected: StateFlow<Boolean> = _isCloudDisconnected.asStateFlow()

    private val _resetHouseholdUiState = MutableStateFlow<ResetHouseholdUiState>(ResetHouseholdUiState.Idle)
    val resetHouseholdUiState: StateFlow<ResetHouseholdUiState> = _resetHouseholdUiState.asStateFlow()

    @Volatile
    private var pendingDriveAction: DrivePendingAction? = null

    @Volatile
    private var pendingResetCloudOutcome: CloudResetOutcome? = null

    @Volatile
    private var pendingResetCredentialManager: CredentialManager? = null

    @Volatile
    private var pendingResetOnComplete: (() -> Unit)? = null

    @Volatile
    private var lastCompletedCloudResetOutcome: CloudResetOutcome? = null

    private val nearbySyncManager = NearbySyncManager(
        context = appContext,
        repository = repository,
        proofStore = proofStore,
        scope = viewModelScope,
        onRemoteResetExecuted = {
            _deviceOwnerChildId.value = ""
            _selectedChildId.value = null
            _isParentMode.value = false
            _isParentLockGateVisible.value = false
            TidyPayAppearancePreferences.clearParentSession(appContext)
            _lastBehaviorUndo.value = null
            lastAutoRolloverSignature = ""
            lastReminderConfigSignature = ""
            TidyPayReminderManager.saveAndApplySchedule(
                context = appContext,
                config = ReminderScheduleConfig(enabled = false, paydayEnabled = false)
            )
            TidyPayWidgetUpdater.clearAndNotify(appContext)
        },
        onStatusToast = { msg -> _snackbarMessage.value = msg }
    )

    val nearbyState: StateFlow<NearbyUiState> = nearbySyncManager.state

    private val cloudSyncEngine: CloudHouseholdSyncEngine? =
        CloudHouseholdSyncEngine.createIfConfigured(appContext, repository.database)

    private val _fallbackCloudSessionState = MutableStateFlow(CloudSessionState())
    val cloudSessionState: StateFlow<CloudSessionState> =
        cloudSyncEngine?.sessionState ?: _fallbackCloudSessionState.asStateFlow()

    @Volatile
    private var lastCloudPushedSignature: String = ""

    @Volatile
    private var lastCloudPushedHouseholdKey: String = ""

    private val _sessionHadDisputeOrUndo = MutableStateFlow(false)
    val sessionHadDisputeOrUndo: StateFlow<Boolean> = _sessionHadDisputeOrUndo.asStateFlow()

    @Volatile
    private var lastAutoRolloverSignature: String = ""

    @Volatile
    private var lastReminderConfigSignature: String = ""

    @Volatile
    private var lastAutoPaydaySignature: String = ""

    @Volatile
    private var lastSurfacedCloudErrorMessage: String? = null

    private fun requestImmediateCloudPush(reason: String) {
        val engine = cloudSyncEngine ?: return
        val state = cloudSessionState.value
        if (state.isSignedIn && state.householdId.isNotBlank()) {
            engine.pushCurrentDaoSnapshotAsync(reason)
        }
    }

    private val _currentLocalDate = MutableStateFlow(
        RolloverCalculator.formatIsoDateKey() to TidyPayEconomics.computeTodayDayCode()
    )

    val todayDayCode: String get() = _currentLocalDate.value.second
    val todayIsoDate: String get() = _currentLocalDate.value.first

    private val _currentLocalMinuteOfDay = MutableStateFlow(StandardTimeWindowEngine.currentLocalMinuteOfDay())

    fun refreshLocalClock(minuteOfDay: Int = StandardTimeWindowEngine.currentLocalMinuteOfDay()) {
        val clamped = minuteOfDay.coerceIn(0, StandardTimeWindowEngine.END_OF_DAY_MINUTE - 1)
        if (_currentLocalMinuteOfDay.value != clamped) {
            _currentLocalMinuteOfDay.value = clamped
        }
        val nextDate = RolloverCalculator.formatIsoDateKey() to TidyPayEconomics.computeTodayDayCode()
        if (_currentLocalDate.value != nextDate) {
            _currentLocalDate.value = nextDate
        }
    }

    private data class CoreBundle(
        val settings: FamilySettings?,
        val children: List<ChildProfile>,
        val standards: List<DailyStandard>,
        val chores: List<ChoreJob>,
        val rewards: List<RewardItem>
    )

    private data class OpsBundle(
        val transactions: List<WalletTransaction>,
        val spotChecks: List<SpotCheckItem>,
        val issues: List<IssueLogItem>,
        val behaviorPresets: List<BehaviorPreset>,
        val notices: List<BehaviorNotice>
    )

    private data class AuxBundle(
        val pairedDevices: List<PairedDevice>,
        val wishItems: List<WishListItem>,
        val perkProposals: List<PerkProposal>
    )

    private data class LocalRuntimeContext(
        val selectedChildId: String?,
        val currentMinuteOfDay: Int,
        val todayIsoDate: String,
        val todayDayCode: String,
        val isStartupReady: Boolean
    )

    private val coreStreams = combine(
        repository.observeFamilySettings(),
        repository.observeChildren(),
        repository.observeStandards().onStart { emit(emptyList()) },
        repository.observeChores().onStart { emit(emptyList()) },
        repository.observeRewards().onStart { emit(emptyList()) }
    ) { settings, children, standards, chores, rewards ->
        CoreBundle(settings, children, standards, chores, rewards)
    }

    private val opsStreams = combine(
        repository.observeTransactions().onStart { emit(emptyList()) },
        repository.observeSpotChecks().onStart { emit(emptyList()) },
        repository.observeIssues().onStart { emit(emptyList()) },
        repository.observeBehaviorPresets().onStart { emit(emptyList()) },
        repository.observeNotices().onStart { emit(emptyList()) }
    ) { transactions, spotChecks, issues, presets, notices ->
        OpsBundle(transactions, spotChecks, issues, presets, notices)
    }

    private val auxStreams = combine(
        repository.observePairedDevices().onStart { emit(emptyList()) },
        repository.observeWishItems().onStart { emit(emptyList()) },
        repository.observePerkProposals().onStart { emit(emptyList()) }
    ) { pairedDevices, wishItems, perkProposals ->
        AuxBundle(pairedDevices, wishItems, perkProposals)
    }

    private val runtimeContextStream = combine(
        _selectedChildId,
        _currentLocalMinuteOfDay,
        _currentLocalDate,
        _isStartupReady
    ) { selectedId, currentMinuteOfDay, datePair, ready ->
        LocalRuntimeContext(
            selectedChildId = selectedId,
            currentMinuteOfDay = currentMinuteOfDay,
            todayIsoDate = datePair.first,
            todayDayCode = datePair.second,
            isStartupReady = ready
        )
    }

    @OptIn(FlowPreview::class)
    val uiState: StateFlow<UiState<TidyPayDashboardData>> = combine(
        coreStreams,
        opsStreams,
        auxStreams,
        runtimeContextStream
    ) { core, ops, aux, runtime ->
        if (!runtime.isStartupReady) return@combine null
        val settings = core.settings ?: FamilySettings(onboarded = false)
        val resolvedChild = core.children.firstOrNull { it.id == runtime.selectedChildId }
            ?: core.children.firstOrNull()
        val calendarContext = SchoolCalendarEvaluator.evaluateDate(
            isoDate = runtime.todayIsoDate,
            regionId = settings.schoolCalendarRegionId,
            customInsetDates = settings.customInsetDates
        )
        // Normalize stale previous-day standard completions deterministically and apply stable sort order
        val normalizedStandards = core.standards
            .map { it.normalizedForActiveDate(runtime.todayIsoDate) }
            .sortedWith(compareBy<DailyStandard>({ it.sortOrder }, { it.createdAtEpochMs }, { it.id }))
        TidyPayDashboardData(
            settings = settings,
            children = core.children,
            activeChild = resolvedChild,
            standards = normalizedStandards,
            chores = core.chores,
            rewards = core.rewards,
            transactions = ops.transactions,
            spotChecks = ops.spotChecks,
            issues = ops.issues,
            behaviorPresets = ops.behaviorPresets,
            notices = ops.notices,
            todayDayCode = runtime.todayDayCode,
            todayIsoDate = runtime.todayIsoDate,
            isPaydayDay = TidyPayEconomics.isPaydayToday(settings.payoutScheduleEnum),
            pairedDevices = aux.pairedDevices,
            wishItems = aux.wishItems,
            perkProposals = aux.perkProposals,
            dayCalendarContext = calendarContext,
            currentLocalMinuteOfDay = runtime.currentMinuteOfDay
        )
    }
        .debounce(80L)
        .map<TidyPayDashboardData?, UiState<TidyPayDashboardData>> { data ->
            if (data == null) UiState.Loading else UiState.Success(data)
        }
        .distinctUntilChanged()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error reading local TidyPay database", error)
            emit(UiState.Error(error.localizedMessage ?: "Unable to read local family data."))
        }
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    init {
        observeCloudAuthState()
        bootstrapInitialSession()
        observeDashboardSideEffects()
    }

    private fun observeCloudAuthState() {
        val engine = cloudSyncEngine ?: return
        engine.onRemoteCompletionDetected = { event ->
            val currentData = (uiState.value as? UiState.Success)?.data
            val childName = currentData?.children?.firstOrNull { it.id == event.childId }?.name ?: "Your child"
            val currency = currentData?.settings?.currencySymbol ?: "£"
            val copy = if (event.isStandard) {
                SmartReminderEngine.buildStandardCompletedAlert(
                    childName = childName,
                    standardTitle = event.title,
                    periodLabel = event.detailLabel
                )
            } else {
                val rewardPence = currentData?.chores?.firstOrNull { it.id == event.itemId }?.rewardPence ?: 0L
                SmartReminderEngine.buildChoreApprovalAlert(
                    childName = childName,
                    choreTitle = event.title,
                    rewardPence = rewardPence,
                    currencySymbol = currency
                )
            }
            TidyPayReminderManager.postApprovalAlertIfEnabled(
                context = appContext,
                childId = event.childId,
                copy = copy
            )
        }
        engine.onAuditPhotoSynced = {
            notifyProofUpdated()
        }
        engine.onRemoteChildActionDetected = { event ->
            val copy = when (event.alertKind) {
                com.example.widget.TidyPayWidgetDeepLink.ALERT_AUDIT_FAILED ->
                    SmartReminderEngine.buildChildTaskNeedsAttentionAlert(
                        taskTitle = event.title,
                        isAuditFailed = true,
                        note = event.note
                    )
                com.example.widget.TidyPayWidgetDeepLink.ALERT_SENT_BACK ->
                    SmartReminderEngine.buildChildTaskNeedsAttentionAlert(
                        taskTitle = event.title,
                        isAuditFailed = false,
                        note = event.note
                    )
                com.example.widget.TidyPayWidgetDeepLink.ALERT_PROOF_REQUESTED ->
                    SmartReminderEngine.buildChildProofRequestedAlert(event.title)
                com.example.widget.TidyPayWidgetDeepLink.ALERT_SIGN_OFF ->
                    SmartReminderEngine.buildChildEveningSignOffAlert(event.note.toIntOrNull() ?: 1)
                com.example.widget.TidyPayWidgetDeepLink.ALERT_REWARD_APPROVED ->
                    SmartReminderEngine.buildChildRewardApprovedAlert(event.title)
                else -> null
            }
            if (copy != null) {
                val destination = when {
                    event.alertKind == com.example.widget.TidyPayWidgetDeepLink.ALERT_REWARD_APPROVED ->
                        com.example.widget.TidyPayWidgetDeepLink.DEST_HOME
                    event.itemType == "chore" ->
                        com.example.widget.TidyPayWidgetDeepLink.DEST_HOME
                    else ->
                        com.example.widget.TidyPayWidgetDeepLink.DEST_HOME
                }
                TidyPayReminderManager.postChildAlert(
                    context = appContext,
                    childId = event.childId,
                    copy = copy,
                    alertKind = event.alertKind,
                    itemType = event.itemType.ifBlank { null },
                    itemId = event.itemId.ifBlank { null },
                    destination = destination
                )
            }
        }
        if (FirebaseApp.getApps(appContext).isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                Firebase.auth.authStateFlow().collectLatest {
                    engine.onAuthStateChanged()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Cloud auth observation skipped: ${e.message}")
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            engine.sessionState.collectLatest { state ->
                if (state.syncStatus == CloudSyncStatus.DISCONNECTED) {
                    proofStore.setCloudDisconnected(true)
                    _isCloudDisconnected.value = true
                }
                if (state.isCloudChildDevice && _deviceOwnerChildId.value != state.linkedChildId) {
                    proofStore.setDeviceOwnerChildId(state.linkedChildId)
                    _deviceOwnerChildId.value = state.linkedChildId
                    _selectedChildId.value = state.linkedChildId
                }
                if (state.syncStatus == CloudSyncStatus.ERROR && !state.statusMessage.isNullOrBlank()) {
                    if (lastSurfacedCloudErrorMessage != state.statusMessage) {
                        lastSurfacedCloudErrorMessage = state.statusMessage
                        _snackbarMessage.value = state.statusMessage
                    }
                } else if (state.syncStatus == CloudSyncStatus.SYNCED || state.syncStatus == CloudSyncStatus.LOCAL_ONLY) {
                    lastSurfacedCloudErrorMessage = null
                }
                if (state.isSignedIn && state.householdId.isNotBlank()) {
                    seedCloudPushBaselineFromCurrentUi(
                        householdId = state.householdId,
                        role = state.role,
                        linkedChildId = state.linkedChildId
                    )
                } else {
                    lastCloudPushedSignature = ""
                    lastCloudPushedHouseholdKey = ""
                }
            }
        }
    }

    private fun computeCloudPushSignature(data: TidyPayDashboardData): String = buildString {
        append(data.settings.hashCode())
        append('|').append(data.children.size).append(':').append(data.children.hashCode())
        append('|').append(data.standards.size).append(':').append(data.standards.hashCode())
        append('|').append(data.chores.size).append(':').append(data.chores.hashCode())
        append('|').append(data.rewards.size).append(':').append(data.rewards.hashCode())
        append('|').append(data.transactions.size).append(':').append(data.transactions.hashCode())
        append('|').append(data.spotChecks.size).append(':').append(data.spotChecks.hashCode())
        append('|').append(data.issues.size).append(':').append(data.issues.hashCode())
        append('|').append(data.behaviorPresets.size).append(':').append(data.behaviorPresets.hashCode())
        append('|').append(data.notices.size).append(':').append(data.notices.hashCode())
        append('|').append(data.wishItems.size).append(':').append(data.wishItems.hashCode())
        append('|').append(data.perkProposals.size).append(':').append(data.perkProposals.hashCode())
    }

    private fun seedCloudPushBaselineFromCurrentUi(
        householdId: String,
        role: String,
        linkedChildId: String
    ) {
        val householdKey = "$householdId|$role|$linkedChildId"
        if (householdKey == lastCloudPushedHouseholdKey && lastCloudPushedSignature.isNotEmpty()) return
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        if (!currentData.settings.onboarded) return
        lastCloudPushedHouseholdKey = householdKey
        lastCloudPushedSignature = computeCloudPushSignature(currentData)
    }

    /**
     * Reconciles local proof prefs, midnight/weekly day rollover, cold-start parent routing,
     * and bounded initial Cloud Sync settlement BEFORE unlocking [uiState] from [UiState.Loading].
     * This prevents both parent-to-child cold-start flash and Today's Focus startup flicker.
     */
    private fun bootstrapInitialSession() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                refreshLocalClock()
                val savedOwner = proofStore.warmCache()
                _isCloudDisconnected.value = proofStore.isCloudDisconnected()
                if (savedOwner.isNotBlank()) {
                    _deviceOwnerChildId.value = savedOwner
                    _selectedChildId.value = savedOwner
                } else if (_selectedChildId.value.isNullOrBlank()) {
                    val lastSelected = proofStore.getLastSelectedChildId()
                    if (lastSelected.isNotBlank()) {
                        _selectedChildId.value = lastSelected
                    }
                }
                _proofStorageBytes.value = proofStore.getTotalStorageBytes()

                val initial = repository.loadInitialBootstrapSnapshot()
                val initialSettings = initial.settings
                val isChildMode = isCloudChildDevice() ||
                    initialSettings?.deviceRoleEnum == DeviceRole.LINKED_CHILD
                val todayIso = RolloverCalculator.formatIsoDateKey()
                val weekIso = RolloverCalculator.formatIsoWeekKey()

                if (initialSettings != null &&
                    initialSettings.onboarded &&
                    !isChildMode &&
                    initial.children.isNotEmpty()
                ) {
                    val customAllowanceSig = initial.children.joinToString(",") { "${it.id}:${it.customWeeklyAllowancePence}" }
                    lastAutoRolloverSignature =
                        "$todayIso|$weekIso|${initialSettings.savingsInterestRateBps}|${initialSettings.lastInterestWeekKey}|${initialSettings.allowanceEnabled}|${initialSettings.weeklyAllowancePence}|$customAllowanceSig|${initialSettings.lastAllowanceWeekKey}"
                    repository.performAutoRolloversIfNeeded(
                        settings = initialSettings,
                        children = initial.children,
                        standards = initial.standards,
                        chores = initial.chores,
                        todayDateKey = todayIso,
                        yesterdayDateKey = RolloverCalculator.formatYesterdayIsoDateKey(),
                        currentWeekKey = weekIso
                    )
                }

                // Deterministically route onboarded parent devices to Parent Lock Gate (or active session)
                // before first frame so Child Home never flashes and Admin HQ never opens unprotected.
                if (!hasUserExplicitlyChangedParentMode) {
                    val coldRoute = resolveColdStartRoute(
                        settings = initialSettings,
                        hasChildren = initial.children.isNotEmpty(),
                        isCloudChildDevice = isCloudChildDevice(),
                        deviceOwnerChildId = savedOwner,
                        lockPolicy = TidyPayAppearancePreferences.getParentLockTimeout(appContext),
                        lastParentActivityEpochMs = TidyPayAppearancePreferences.getLastParentActivityEpochMs(appContext),
                        nowMs = System.currentTimeMillis()
                    )
                    applyColdStartRoute(coldRoute)
                }

                // If actively linked to Cloud Sync, wait briefly (bounded) for core snapshots to stabilize
                val engine = cloudSyncEngine
                val session = cloudSessionState.value
                if (engine != null && session.isSignedIn && session.householdId.isNotBlank()) {
                    val settled = engine.awaitInitialCoreSync(timeoutMs = 1_200L)
                    if (settled) {
                        val refreshed = repository.loadInitialBootstrapSnapshot()
                        val refSettings = refreshed.settings
                        val refIsChild = isCloudChildDevice() ||
                            refSettings?.deviceRoleEnum == DeviceRole.LINKED_CHILD
                        if (refSettings != null && refSettings.onboarded && !refIsChild && refreshed.children.isNotEmpty()) {
                            repository.performAutoRolloversIfNeeded(
                                settings = refSettings,
                                children = refreshed.children,
                                standards = refreshed.standards,
                                chores = refreshed.chores,
                                todayDateKey = todayIso,
                                yesterdayDateKey = RolloverCalculator.formatYesterdayIsoDateKey(),
                                currentWeekKey = weekIso
                            )
                        }
                        if (!hasUserExplicitlyChangedParentMode) {
                            val refreshedRoute = resolveColdStartRoute(
                                settings = refSettings,
                                hasChildren = refreshed.children.isNotEmpty(),
                                isCloudChildDevice = isCloudChildDevice(),
                                deviceOwnerChildId = _deviceOwnerChildId.value,
                                lockPolicy = TidyPayAppearancePreferences.getParentLockTimeout(appContext),
                                lastParentActivityEpochMs = TidyPayAppearancePreferences.getLastParentActivityEpochMs(appContext),
                                nowMs = System.currentTimeMillis()
                            )
                            applyColdStartRoute(refreshedRoute)
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Exception) {
                Log.w(TAG, "Startup bootstrap fallback: ${err.message}", err)
            } finally {
                _isStartupReady.value = true
            }

            proofStore.proofVersion.collect { version ->
                _proofVersion.value = version
                _proofStorageBytes.value = proofStore.getTotalStorageBytes()
            }
        }
    }

    private fun observeDashboardSideEffects() {
        viewModelScope.launch(Dispatchers.IO) {
            uiState.collectLatest { state ->
                if (state !is UiState.Success) return@collectLatest
                val data = state.data

                // Reset stale device lock if the locked child was deleted
                val owner = _deviceOwnerChildId.value
                if (owner.isNotBlank() && data.children.isNotEmpty() && data.children.none { it.id == owner }) {
                    proofStore.setDeviceOwnerChildId("")
                    _deviceOwnerChildId.value = ""
                }

                // Keep local AlarmManager reminders aligned with household settings
                val reminderSig = listOf(
                    data.settings.remindersEnabled,
                    data.settings.morningReminderHour,
                    data.settings.eveningReminderHour,
                    data.settings.paydayReminderEnabled,
                    data.settings.payoutSchedule,
                    data.settings.approvalAlertsEnabled,
                    data.settings.dueSoonAlertsEnabled,
                    data.settings.quietHoursEnabled,
                    data.settings.quietStartHour,
                    data.settings.quietEndHour,
                    data.settings.mutedReminderChildIds.joinToString(",")
                ).joinToString("_")
                if (data.settings.onboarded && reminderSig != lastReminderConfigSignature) {
                    lastReminderConfigSignature = reminderSig
                    TidyPayReminderManager.saveAndApplySchedule(
                        context = appContext,
                        config = ReminderScheduleConfig(
                            enabled = data.settings.remindersEnabled,
                            morningHour = data.settings.morningReminderHour.toInt(),
                            eveningHour = data.settings.eveningReminderHour.toInt(),
                            paydayEnabled = data.settings.paydayReminderEnabled,
                            payoutScheduleName = data.settings.payoutSchedule,
                            approvalAlertsEnabled = data.settings.approvalAlertsEnabled,
                            dueSoonAlertsEnabled = data.settings.dueSoonAlertsEnabled,
                            quietHoursEnabled = data.settings.quietHoursEnabled,
                            quietStartHour = data.settings.quietStartHour.toInt(),
                            quietEndHour = data.settings.quietEndHour.toInt(),
                            mutedReminderChildIds = data.settings.mutedReminderChildIds
                        )
                    )
                }

                // Seamless auto-upgrade of pre-Upgrade-3 plaintext PIN into salted PBKDF2 hash
                if (
                    data.settings.onboarded &&
                    !isCloudChildDevice() &&
                    data.settings.deviceRoleEnum != DeviceRole.LINKED_CHILD &&
                    !data.settings.hasHashedPin &&
                    data.settings.parentPin.isNotBlank()
                ) {
                    repository.ensurePinMigratedToHash()
                }
                if (data.settings.pinLockoutUntilEpochMs != _pinLockoutUntilMs.value) {
                    _pinLockoutUntilMs.value = data.settings.pinLockoutUntilEpochMs
                }

                // Auto-push local updates to Cloud Firestore when linked (applyingRemoteSnapshot suppresses echo loops)
                val cloudEngine = cloudSyncEngine
                val cloudState = cloudSessionState.value
                if (cloudEngine != null && cloudState.isSignedIn && cloudState.householdId.isNotBlank() && data.settings.onboarded) {
                    val householdKey = "${cloudState.householdId}|${cloudState.role}|${cloudState.linkedChildId}"
                    val pushSig = computeCloudPushSignature(data)
                    if (householdKey != lastCloudPushedHouseholdKey) {
                        lastCloudPushedHouseholdKey = householdKey
                        lastCloudPushedSignature = pushSig
                    } else if (cloudEngine.isApplyingRemoteSnapshot()) {
                        // Incoming remote snapshot apply: update baseline without triggering an echo push
                        lastCloudPushedSignature = pushSig
                    } else if (pushSig != lastCloudPushedSignature) {
                        lastCloudPushedSignature = pushSig
                        repository.createVaultSnapshot().getOrNull()?.let { snap ->
                            cloudEngine.pushLocalSnapshotAsync(snap)
                        }
                    }
                }

                val nowMs = System.currentTimeMillis()
                if (data.children.any { it.groundedUntilEpochMs in 1L..nowMs }) {
                    repository.clearExpiredGroundedStates(nowMs)
                }

                // Automatic daily midnight & weekly Monday rollovers (+ idempotent weekly vault interest & allowance)
                val isChildMode = isCloudChildDevice() || data.settings.deviceRoleEnum == DeviceRole.LINKED_CHILD
                val todayIso = RolloverCalculator.formatIsoDateKey()
                val weekIso = RolloverCalculator.formatIsoWeekKey()
                val customAllowanceSig = data.children.joinToString(",") { "${it.id}:${it.customWeeklyAllowancePence}" }
                val rolloverSig = "$todayIso|$weekIso|${data.settings.savingsInterestRateBps}|${data.settings.lastInterestWeekKey}|${data.settings.allowanceEnabled}|${data.settings.weeklyAllowancePence}|$customAllowanceSig|${data.settings.lastAllowanceWeekKey}"
                if (data.settings.onboarded && !isChildMode && data.children.isNotEmpty() && rolloverSig != lastAutoRolloverSignature) {
                    lastAutoRolloverSignature = rolloverSig
                    val rolled = repository.performAutoRolloversIfNeeded(
                        settings = data.settings,
                        children = data.children,
                        standards = data.standards,
                        chores = data.chores,
                        todayDateKey = todayIso,
                        yesterdayDateKey = RolloverCalculator.formatYesterdayIsoDateKey(),
                        currentWeekKey = weekIso
                    ).getOrDefault(false)
                    if (rolled) {
                        _snackbarMessage.value = "New day ready! Daily standards refreshed automatically."
                    }
                }

                // Keep opt-in WorkManager Auto-Payday aligned with household settings (parent devices only)
                val effectiveAutoPaydayEnabled = data.settings.autoPaydayEnabled && !isChildMode
                val autoPaydaySig = "$effectiveAutoPaydayEnabled|${data.settings.autoPaydayDayOfWeek}|${data.settings.autoPaydayHour}"
                if (data.settings.onboarded && autoPaydaySig != lastAutoPaydaySignature) {
                    lastAutoPaydaySignature = autoPaydaySig
                    AutoPaydayScheduler.syncSchedule(
                        context = appContext,
                        enabled = effectiveAutoPaydayEnabled,
                        dayOfWeek = data.settings.autoPaydayDayOfWeek,
                        hour = data.settings.autoPaydayHour
                    )
                }
            }
        }
    }

    // --- ONBOARDING & FACTORY RESET ---

    fun completeOnboarding(
        familyName: String,
        parentPin: String,
        currencySymbol: String,
        payoutSchedule: PayoutSchedule,
        weeklyBudgetPence: Long,
        standardsUnlockDays: Long,
        pointsPerPound: Long,
        children: List<OnboardingChildDraft>,
        starterStandards: List<StarterStandardTemplate>,
        biometricUnlockEnabled: Boolean = false,
        starterChores: List<com.example.data.ChoreTemplate> = emptyList(),
        starterRewards: List<com.example.data.RewardTemplate> = emptyList(),
        lockedDeviceChildName: String? = null,
        unlockAdminAfter: Boolean = false
    ) {
        viewModelScope.launch {
            repository.completeOnboarding(
                familyName = familyName,
                parentPin = parentPin,
                currencySymbol = currencySymbol,
                payoutSchedule = payoutSchedule,
                weeklyBudgetPence = weeklyBudgetPence,
                standardsUnlockDays = standardsUnlockDays,
                pointsPerPound = pointsPerPound,
                childrenDrafts = children,
                selectedStarterStandards = starterStandards,
                biometricUnlockEnabled = biometricUnlockEnabled,
                selectedStarterChores = starterChores,
                selectedStarterRewards = starterRewards
            ).onSuccess { recoveryCode ->
                val createdChildren = repository.createVaultSnapshot().getOrNull()?.children.orEmpty()
                var savedAnyAvatar = false
                children.forEach { draft ->
                    val matched = createdChildren.firstOrNull { it.name.equals(draft.name.trim(), ignoreCase = true) }
                    if (matched != null) {
                        val avatarKey = LocalProofStore.childAvatarKey(matched.id)
                        when {
                            draft.pendingPhotoBitmap != null -> {
                                if (proofStore.saveBitmapProof(avatarKey, draft.pendingPhotoBitmap) != null) {
                                    savedAnyAvatar = true
                                }
                            }
                            draft.pendingPhotoUri != null -> {
                                if (proofStore.saveUriProof(avatarKey, draft.pendingPhotoUri) != null) {
                                    savedAnyAvatar = true
                                }
                            }
                        }
                    }
                }
                if (savedAnyAvatar) {
                    notifyProofUpdated()
                }
                val lockedChild = lockedDeviceChildName
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { target ->
                        createdChildren.firstOrNull { it.name.equals(target, ignoreCase = true) }
                    }
                if (lockedChild != null) {
                    proofStore.setDeviceOwnerChildId(lockedChild.id)
                    _deviceOwnerChildId.value = lockedChild.id
                    _selectedChildId.value = lockedChild.id
                    proofStore.setLastSelectedChildId(lockedChild.id)
                } else {
                    val firstChildId = createdChildren.firstOrNull()?.id
                    if (!firstChildId.isNullOrBlank()) {
                        _selectedChildId.value = firstChildId
                        proofStore.setLastSelectedChildId(firstChildId)
                    }
                }
                _pendingSetupRecoveryCode.value = recoveryCode
                _snackbarMessage.value = null
                if (unlockAdminAfter) {
                    hasUserExplicitlyChangedParentMode = true
                    _isParentLockGateVisible.value = false
                    _isParentMode.value = true
                    TidyPayAppearancePreferences.recordParentActivity(appContext)
                }
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not complete setup."
            }
        }
    }

    fun importChoreTemplates(
        templates: List<com.example.data.ChoreTemplate>,
        pointsPerPound: Long,
        assignedChildId: String = ""
    ) {
        viewModelScope.launch {
            repository.importChoreTemplates(templates, pointsPerPound, assignedChildId)
                .onSuccess { summary ->
                    _snackbarMessage.value = when {
                        summary.addedCount == 0 && summary.skippedDuplicateCount > 0 ->
                            "All selected chores are already in your board."
                        summary.skippedDuplicateCount > 0 ->
                            "Added ${summary.addedCount} ${if (summary.addedCount == 1) "chore" else "chores"} (${summary.skippedDuplicateCount} already existed)."
                        else ->
                            "Added ${summary.addedCount} starter ${if (summary.addedCount == 1) "chore" else "chores"} to your board!"
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not import chore pack."
                }
        }
    }

    fun importRewardTemplates(
        templates: List<com.example.data.RewardTemplate>,
        pointsPerPound: Long
    ) {
        viewModelScope.launch {
            repository.importRewardTemplates(templates, pointsPerPound)
                .onSuccess { summary ->
                    _snackbarMessage.value = when {
                        summary.addedCount == 0 && summary.skippedDuplicateCount > 0 ->
                            "All selected rewards are already in your shop."
                        summary.skippedDuplicateCount > 0 ->
                            "Added ${summary.addedCount} ${if (summary.addedCount == 1) "reward" else "rewards"} (${summary.skippedDuplicateCount} already existed)."
                        else ->
                            "Added ${summary.addedCount} starter ${if (summary.addedCount == 1) "reward" else "rewards"} to your shop!"
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not import ${com.example.TidyTerms.TERM_REWARDS_LOWER}."
                }
        }
    }

    fun buildWeeklyReportShareText(
        data: TidyPayDashboardData,
        filterChildId: String? = null
    ): String {
        val snapshot = com.example.data.FamilyInsightsCalculator.compute(
            settings = data.settings,
            children = data.children,
            chores = data.chores,
            transactions = data.transactions,
            todayDayCode = data.todayDayCode,
            todayIsoDate = data.todayIsoDate,
            filterChildId = filterChildId
        )
        return com.example.data.FamilyInsightsCalculator.formatWeeklyReportText(snapshot)
    }

    fun openPendingSetupRecoveryCode() {
        val code = _pendingSetupRecoveryCode.value
        if (!code.isNullOrBlank()) {
            _pendingRecoveryCodeToShow.value = code
        }
    }

    fun dismissRecoveryCodeDialog() {
        val shown = _pendingRecoveryCodeToShow.value
        _pendingRecoveryCodeToShow.value = null
        if (!shown.isNullOrBlank() && shown == _pendingSetupRecoveryCode.value) {
            _pendingSetupRecoveryCode.value = null
        }
    }

    fun dismissForcePinResetDialog() {
        _forcePinResetAfterRecovery.value = false
    }

    fun clearResetHouseholdError() {
        if (_resetHouseholdUiState.value is ResetHouseholdUiState.Error) {
            _resetHouseholdUiState.value = ResetHouseholdUiState.Idle
        }
    }

    fun resetAllFamilyData(
        credentialManager: CredentialManager? = null,
        deleteDriveBackup: Boolean = false,
        onResetSuccess: () -> Unit = {}
    ) {
        if (_resetHouseholdUiState.value is ResetHouseholdUiState.InProgress) return
        viewModelScope.launch {
            val cloudOutcome = lastCompletedCloudResetOutcome ?: if (cloudSyncEngine != null) {
                val res = withContext(Dispatchers.IO) {
                    cloudSyncEngine.deleteOrUnlinkHouseholdBeforeLocalReset { msg ->
                        _resetHouseholdUiState.value = ResetHouseholdUiState.InProgress(msg)
                    }
                }
                if (res.isFailure) {
                    _resetHouseholdUiState.value = ResetHouseholdUiState.Error(
                        res.exceptionOrNull()?.message
                            ?: "Could not reach Cloud Sync. Check your connection and tap Retry—your local data has not been erased."
                    )
                    return@launch
                }
                res.getOrNull() ?: CloudResetOutcome.LOCAL_ONLY
            } else {
                CloudResetOutcome.LOCAL_ONLY
            }
            lastCompletedCloudResetOutcome = cloudOutcome

            if (deleteDriveBackup) {
                _resetHouseholdUiState.value = ResetHouseholdUiState.InProgress("Removing Google Drive backup…")
                when (val outcome = driveClient.requestAuthorization()) {
                    is DriveAuthOutcome.Authorized -> {
                        val delRes = driveClient.deleteVaultBackup(outcome.accessToken)
                        if (delRes.isFailure) {
                            _resetHouseholdUiState.value = ResetHouseholdUiState.Error(
                                formatDriveDeleteResetError(
                                    baseMsg = GoogleDriveBackupClient.mapFriendlyDriveError(delRes.exceptionOrNull()!!),
                                    cloudOutcome = cloudOutcome
                                )
                            )
                            return@launch
                        }
                    }
                    is DriveAuthOutcome.NeedsConsent -> {
                        pendingResetCloudOutcome = cloudOutcome
                        pendingResetCredentialManager = credentialManager
                        pendingResetOnComplete = onResetSuccess
                        pendingDriveAction = DrivePendingAction.DELETE_BACKUP_AND_RESET
                        _resetHouseholdUiState.value = ResetHouseholdUiState.InProgress("Waiting for Google Drive permission…")
                        _pendingDriveConsentIntent.value = outcome.pendingIntent
                        return@launch
                    }
                    is DriveAuthOutcome.Failed -> {
                        _resetHouseholdUiState.value = ResetHouseholdUiState.Error(
                            formatDriveDeleteResetError(
                                baseMsg = outcome.message,
                                cloudOutcome = cloudOutcome
                            )
                        )
                        return@launch
                    }
                }
            }
            completeLocalResetAndSignOut(cloudOutcome, credentialManager, onResetSuccess)
        }
    }

    private fun formatDriveDeleteResetError(
        baseMsg: String,
        cloudOutcome: CloudResetOutcome?
    ): String {
        val cloudPrefix = when (cloudOutcome) {
            CloudResetOutcome.DELETED_CLOUD_HOUSEHOLD ->
                "Cloud Sync household was deleted, but "
            CloudResetOutcome.UNLINKED_COPARENT_DEVICE ->
                "Cloud Sync was unlinked on this device, but "
            else -> ""
        }
        return "$cloudPrefix$baseMsg Local data is still intact—turn off Google Drive deletion or tap Retry Reset."
    }

    private suspend fun completeLocalResetAndSignOut(
        cloudOutcome: CloudResetOutcome?,
        credentialManager: CredentialManager?,
        onResetSuccess: () -> Unit
    ) {
        _resetHouseholdUiState.value = ResetHouseholdUiState.InProgress("Clearing local household data…")
        val localRes = repository.resetAllFamilyData()
        if (localRes.isFailure) {
            _resetHouseholdUiState.value = ResetHouseholdUiState.Error(
                localRes.exceptionOrNull()?.localizedMessage ?: "Could not reset local family data."
            )
            return
        }

        clearLocalRuntimeStateAfterReset()

        withContext(NonCancellable) {
            try {
                if (FirebaseApp.getApps(appContext).isNotEmpty() && Firebase.auth.currentUser != null) {
                    Firebase.auth.signOut()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Auth sign-out warning during reset: ${e.message}")
            }
            if (credentialManager != null) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "CredentialManager clear warning during reset: ${e.message}")
                }
            }
        }

        lastCompletedCloudResetOutcome = null
        _resetHouseholdUiState.value = ResetHouseholdUiState.Idle
        onResetSuccess()
        _snackbarMessage.value = when (cloudOutcome) {
            CloudResetOutcome.DELETED_CLOUD_HOUSEHOLD ->
                "Household deleted from Cloud Sync, local device reset, and signed out."
            CloudResetOutcome.UNLINKED_COPARENT_DEVICE ->
                "Unlinked from Cloud Sync, cleared local data on this phone, and signed out."
            else ->
                "All local family data cleared."
        }
    }

    private suspend fun clearLocalRuntimeStateAfterReset() {
        proofStore.clearAllProofs()
        proofStore.setDeviceOwnerChildId("")
        proofStore.setCloudDisconnected(false)
        _isCloudDisconnected.value = false
        _deviceOwnerChildId.value = ""
        _selectedChildId.value = null
        _pendingSetupRecoveryCode.value = null
        _isParentMode.value = false
        _isParentLockGateVisible.value = false
        TidyPayAppearancePreferences.clearParentSession(appContext)
        _lastBehaviorUndo.value = null
        lastAutoRolloverSignature = ""
        lastReminderConfigSignature = ""
        lastCloudPushedSignature = ""
        lastCloudPushedHouseholdKey = ""
        TidyPayReminderManager.saveAndApplySchedule(
            context = appContext,
            config = ReminderScheduleConfig(enabled = false, paydayEnabled = false)
        )
        TidyPayWidgetUpdater.clearAndNotify(appContext)
    }

    fun resetDisconnectedChildDevice(credentialManager: CredentialManager? = null) {
        viewModelScope.launch {
            repository.resetAllFamilyData().onSuccess {
                clearLocalRuntimeStateAfterReset()
                cloudSyncEngine?.stopListeners()
                cloudSyncEngine?.clearCachedHousehold()
                withContext(NonCancellable) {
                    try {
                        if (FirebaseApp.getApps(appContext).isNotEmpty() && Firebase.auth.currentUser != null) {
                            Firebase.auth.signOut()
                        }
                    } catch (_: Exception) {}
                    if (credentialManager != null) {
                        try {
                            credentialManager.clearCredentialState(ClearCredentialStateRequest())
                        } catch (_: Exception) {}
                    }
                }
                _snackbarMessage.value = "Local device reset. Ready to set up or link again."
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not reset local device."
            }
        }
    }

    fun clearCachedProofPhotos() {
        viewModelScope.launch {
            proofStore.clearCachedProofsOnly()
            _proofStorageBytes.value = proofStore.getTotalStorageBytes()
            _snackbarMessage.value = "Cleared cached chore proof photos (profile photos kept)."
        }
    }

    // --- DEVICE LOCK & NAVIGATION HELPERS ---

    fun canEditChild(childId: String): Boolean {
        val owner = _deviceOwnerChildId.value
        return _isParentMode.value || owner.isBlank() || owner == childId
    }

    fun setDeviceOwnerChild(childId: String) {
        proofStore.setDeviceOwnerChildId(childId)
        _deviceOwnerChildId.value = childId
        if (childId.isNotBlank()) _selectedChildId.value = childId
        _snackbarMessage.value = if (childId.isBlank()) {
            "Device set to Shared Family mode."
        } else {
            "Kid Device Mode on — siblings & Admin HQ hidden. Long-press the profile photo on Home for Parent PIN."
        }
    }

    fun notifyProofUpdated() {
        viewModelScope.launch(Dispatchers.IO) {
            _proofVersion.value += 1
            _proofStorageBytes.value = proofStore.getTotalStorageBytes()
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun selectChild(childId: String) {
        _selectedChildId.value = childId
        if (childId.isNotBlank()) {
            proofStore.setLastSelectedChildId(childId)
        }
    }

    fun clearPinFeedback() {
        _pinErrorMessage.value = null
    }

    fun isCloudChildDevice(): Boolean {
        if (cloudSyncEngine?.isPersistedChildRole() == true) return true
        val session = cloudSessionState.value
        if (session.role == "child" && session.householdId.isNotBlank()) return true
        val persistedRole = appContext
            .getSharedPreferences(CloudHouseholdSyncEngine.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(CloudHouseholdSyncEngine.KEY_ROLE, "")
        return persistedRole == "child"
    }

    fun verifyAndUnlockParentMode(enteredPin: String, onResult: (PinVerificationResult) -> Unit = {}) {
        if (isCloudChildDevice()) {
            _isParentMode.value = false
            _pinErrorMessage.value = "Admin HQ is managed on a parent device in Cloud Sync."
            onResult(PinVerificationResult.Invalid(0, 0))
            return
        }
        viewModelScope.launch {
            repository.verifyParentPinAndTrackLockout(enteredPin)
                .onSuccess { res ->
                    when (res) {
                        is PinVerificationResult.Success -> {
                            hasUserExplicitlyChangedParentMode = true
                            _pinErrorMessage.value = null
                            _pinLockoutUntilMs.value = 0L
                            _isParentLockGateVisible.value = false
                            _isParentMode.value = true
                            TidyPayAppearancePreferences.recordParentActivity(appContext)
                        }
                        is PinVerificationResult.Invalid -> {
                            if (res.lockoutSeconds > 0) {
                                _pinLockoutUntilMs.value = System.currentTimeMillis() + (res.lockoutSeconds * 1000L)
                                _pinErrorMessage.value = "Too many attempts. Try again in ${res.lockoutSeconds}s."
                            } else {
                                val left = (PinSecurityManager.MAX_FREE_ATTEMPTS - res.failedAttempts).coerceAtLeast(1)
                                _pinErrorMessage.value = "Incorrect PIN. $left attempt${if (left == 1) "" else "s"} before brief pause."
                            }
                        }
                        is PinVerificationResult.LockedOut -> {
                            _pinLockoutUntilMs.value = System.currentTimeMillis() + (res.lockoutSeconds * 1000L)
                            _pinErrorMessage.value = "Locked for ${res.lockoutSeconds}s for security."
                        }
                    }
                    onResult(res)
                }
                .onFailure {
                    _pinErrorMessage.value = it.localizedMessage ?: "Could not verify PIN."
                }
        }
    }

    fun unlockParentModeBiometric() {
        if (isCloudChildDevice()) {
            hasUserExplicitlyChangedParentMode = true
            _isParentMode.value = false
            _isParentLockGateVisible.value = false
            _pinErrorMessage.value = "Admin HQ is managed on a parent device in Cloud Sync."
            _snackbarMessage.value = "Admin HQ is managed on a parent device in Cloud Sync."
            return
        }
        hasUserExplicitlyChangedParentMode = true
        _pinErrorMessage.value = null
        _pinLockoutUntilMs.value = 0L
        _isParentLockGateVisible.value = false
        _isParentMode.value = true
        TidyPayAppearancePreferences.recordParentActivity(appContext)
    }

    fun recoverParentModeWithCode(code: String, onResult: (Boolean) -> Unit = {}) {
        if (isCloudChildDevice()) {
            hasUserExplicitlyChangedParentMode = true
            _isParentMode.value = false
            _isParentLockGateVisible.value = false
            _pinErrorMessage.value = "Admin HQ is managed on a parent device in Cloud Sync."
            onResult(false)
            return
        }
        viewModelScope.launch {
            repository.recoverParentPinWithCode(code)
                .onSuccess { ok ->
                    if (ok) {
                        hasUserExplicitlyChangedParentMode = true
                        _pinErrorMessage.value = null
                        _pinLockoutUntilMs.value = 0L
                        _isParentLockGateVisible.value = false
                        _isParentMode.value = true
                        TidyPayAppearancePreferences.recordParentActivity(appContext)
                        _forcePinResetAfterRecovery.value = true
                        _snackbarMessage.value = "Recovery code accepted. Please choose a new PIN."
                    } else {
                        _pinErrorMessage.value = "Recovery code did not match."
                    }
                    onResult(ok)
                }
                .onFailure {
                    _pinErrorMessage.value = it.localizedMessage ?: "Could not verify recovery code."
                    onResult(false)
                }
        }
    }

    fun regenerateRecoveryCode() {
        viewModelScope.launch {
            repository.regenerateRecoveryCode()
                .onSuccess { code ->
                    _pendingRecoveryCodeToShow.value = code
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not generate recovery code."
                }
        }
    }

    fun setBiometricUnlockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateBiometricUnlockEnabled(enabled)
                .onSuccess {
                    _snackbarMessage.value = if (enabled) {
                        "Biometric unlock enabled for Admin HQ."
                    } else {
                        "Biometric unlock turned off."
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not update biometric setting."
                }
        }
    }

    fun lockParentMode() {
        hasUserExplicitlyChangedParentMode = true
        _isParentMode.value = false
        _isParentLockGateVisible.value = false
        _pinErrorMessage.value = null
        TidyPayAppearancePreferences.clearParentSession(appContext)
    }

    fun requireParentLockGate() {
        if (isCloudChildDevice()) {
            lockParentMode()
            return
        }
        hasUserExplicitlyChangedParentMode = true
        _isParentMode.value = false
        _isParentLockGateVisible.value = true
        _pinErrorMessage.value = null
        TidyPayAppearancePreferences.clearParentSession(appContext)
    }

    fun recordParentSessionActivity(nowMs: Long = System.currentTimeMillis()) {
        if (_isParentMode.value) {
            TidyPayAppearancePreferences.recordParentActivity(appContext, nowMs)
        }
    }

    fun checkParentInactivity(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!_isParentMode.value) return false
        val policy = TidyPayAppearancePreferences.getParentLockTimeout(appContext)
        if (policy == ParentLockTimeout.EVERY_LAUNCH) return false
        val lastActive = TidyPayAppearancePreferences.getLastParentActivityEpochMs(appContext)
        if (TidyPayAppearancePreferences.shouldRequireParentLock(policy, lastActive, nowMs)) {
            requireParentLockGate()
            return true
        }
        return false
    }

    fun onAppMovedToBackground(
        nowMs: Long = System.currentTimeMillis(),
        isChangingConfigurations: Boolean = false
    ) {
        if (isChangingConfigurations) return
        if (_isParentMode.value) {
            if (lastBackgroundEpochMs == 0L) {
                lastBackgroundEpochMs = nowMs
            }
            val policy = TidyPayAppearancePreferences.getParentLockTimeout(appContext)
            if (policy == ParentLockTimeout.EVERY_LAUNCH) {
                // Immediately invalidate persisted session so force-close + relaunch or Recents
                // switch can NEVER re-enter Admin HQ without passing the Parent Lock Gate.
                TidyPayAppearancePreferences.clearParentSession(appContext)
            } else {
                TidyPayAppearancePreferences.recordParentActivity(appContext, nowMs)
            }
        }
    }

    fun onAppReturnedToForeground(nowMs: Long = System.currentTimeMillis()): Boolean {
        val bgAt = lastBackgroundEpochMs
        lastBackgroundEpochMs = 0L
        if (!_isParentMode.value || bgAt <= 0L) return false
        val policy = TidyPayAppearancePreferences.getParentLockTimeout(appContext)
        val elapsed = (nowMs - bgAt).coerceAtLeast(0L)
        return if (policy == ParentLockTimeout.EVERY_LAUNCH || elapsed >= policy.timeoutMs) {
            requireParentLockGate()
            true
        } else {
            TidyPayAppearancePreferences.recordParentActivity(appContext, nowMs)
            false
        }
    }

    fun clearPendingUndo() {
        _pendingUndoAction.value = null
    }

    fun clearCelebration() {
        _celebrationEvent.value = null
    }

    fun triggerCelebration(title: String, isGold: Boolean = false) {
        _celebrationEvent.value = CelebrationEvent(
            id = System.currentTimeMillis(),
            title = title,
            isGold = isGold
        )
    }

    // --- CHILD ACTIONS ---

    fun setStandardState(
        standard: DailyStandard,
        targetState: StandardTaskState,
        allStandards: List<DailyStandard> = emptyList()
    ) {
        val activeData = (uiState.value as? UiState.Success)?.data
        if (activeData != null && targetState != StandardTaskState.NOT_STARTED) {
            val gate = activeData.timeGateFor(standard)
            if (gate.isLocked) {
                _snackbarMessage.value = gate.inlineMessage
                return
            }
        }
        val targets = if (standard.sharedTeam) {
            allStandards.filter { it.sharedTeam && it.title.equals(standard.title, ignoreCase = true) }
                .ifEmpty { listOf(standard) }
        } else {
            listOf(standard)
        }
        val prevSnapshot = targets.map { it.id to it.taskState }
        viewModelScope.launch {
            repository.setStandardState(standard, targetState, allStandards)
                .onSuccess { newState ->
                    if (prevSnapshot.any { it.second != newState }) {
                        val verb = when (newState) {
                            StandardTaskState.COMPLETED -> "Marked \"${standard.title}\" done"
                            StandardTaskState.IN_PROGRESS -> "Started \"${standard.title}\""
                            StandardTaskState.NOT_STARTED -> "Reset \"${standard.title}\""
                        }
                        _pendingUndoAction.value = ActionableUndoCommand.StandardStates(
                            label = verb,
                            previousStates = prevSnapshot
                        )
                        _snackbarMessage.value = verb
                        if (newState == StandardTaskState.COMPLETED && cloudSyncEngine?.isPersistedChildRole() != true) {
                            val childName = activeData?.children?.firstOrNull { it.id == standard.childId }?.name ?: "Your child"
                            TidyPayReminderManager.postApprovalAlertIfEnabled(
                                context = appContext,
                                childId = standard.childId,
                                copy = SmartReminderEngine.buildStandardCompletedAlert(
                                    childName = childName,
                                    standardTitle = standard.title,
                                    periodLabel = standard.period
                                )
                            )
                        }
                    }
                    requestImmediateCloudPush("setStandardState:${standard.id}")
                }
                .onFailure {
                    Log.e("TidyPayStandards", "ViewModel setStandardState failed id=${standard.id}", it)
                    _snackbarMessage.value = it.localizedMessage ?: "Could not update standard."
                }
        }
    }

    fun toggleStandard(standard: DailyStandard, allStandards: List<DailyStandard> = emptyList()) {
        val nextState = when (standard.taskState) {
            StandardTaskState.NOT_STARTED -> StandardTaskState.IN_PROGRESS
            StandardTaskState.IN_PROGRESS -> StandardTaskState.COMPLETED
            StandardTaskState.COMPLETED -> StandardTaskState.NOT_STARTED
        }
        setStandardState(standard, nextState, allStandards)
    }

    fun completeTodayStandards(
        child: ChildProfile,
        standards: List<DailyStandard>,
        settings: FamilySettings
    ) {
        val activeData = (uiState.value as? UiState.Success)?.data
        if (activeData != null) {
            val lockedMessage = StandardTimeWindowEngine.summarizeLockedStandardsMessage(
                standards = standards,
                dayCalendarContext = activeData.dayCalendarContext,
                currentMinuteOfDay = activeData.currentLocalMinuteOfDay,
                child = child
            )
            if (lockedMessage != null) {
                _snackbarMessage.value = lockedMessage
                return
            }
        }
        viewModelScope.launch {
            val isCloudChild = cloudSyncEngine?.isPersistedChildRole() == true
            val alreadyDoneToday = child.weekCompletedDays.contains(todayDayCode) ||
                child.completedDateKeys.contains(todayIsoDate)
            repository.completeAllTodayStandards(
                child = child,
                standards = standards,
                todayDayCode = todayDayCode,
                settings = settings,
                requireParentSignOffOnly = isCloudChild
            )
                .onSuccess { capRes ->
                    if (!isCloudChild && !alreadyDoneToday) {
                        triggerCelebration("All Daily Standards Complete!", isGold = true)
                    }
                    _snackbarMessage.value = when {
                        isCloudChild ->
                            "All today's Daily Standards marked done — sent to Admin HQ for parent sign-off!"
                        alreadyDoneToday -> "All today's standards are complete!"
                        capRes.hitWeeklyCap && capRes.awardedPence == 0L ->
                            "Standards complete! Weekly cap of ${formatCurrencyPence(settings.weeklyBudgetPence, settings.currencySymbol)} already reached."
                        capRes.hitWeeklyCap ->
                            "Standards complete! Earned ${formatCurrencyPence(capRes.awardedPence, settings.currencySymbol)} (weekly cap reached)."
                        else ->
                            "Awesome job, ${child.name}! Earned ${formatCurrencyPence(capRes.awardedPence, settings.currencySymbol)}."
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not complete standards."
                }
        }
    }

    /**
     * Claiming a job transitions directly into IN_PROGRESS so an active claimed job
     * shows only "Mark Done" + "Release Job" with zero conflicting "Start" state.
     */
    fun claimChore(chore: ChoreJob, child: ChildProfile) {
        viewModelScope.launch {
            repository.updateChoreStatus(chore.id, ChoreStatus.IN_PROGRESS, child.id)
                .onSuccess {
                    val msg = "Claimed \"${chore.title}\" — tap Mark Done when finished!"
                    _pendingUndoAction.value = ActionableUndoCommand.ChoreClaim(label = msg, choreId = chore.id)
                    _snackbarMessage.value = msg
                    requestImmediateCloudPush("claimChore:${chore.id}")
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to claim job." }
        }
    }

    fun releaseChore(chore: ChoreJob) {
        viewModelScope.launch {
            repository.updateChoreStatus(chore.id, ChoreStatus.AVAILABLE, "")
                .onSuccess {
                    _snackbarMessage.value = "Released \"${chore.title}\" back to available jobs."
                    requestImmediateCloudPush("releaseChore:${chore.id}")
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to release job." }
        }
    }

    fun submitChoreForApproval(chore: ChoreJob, child: ChildProfile) {
        viewModelScope.launch {
            repository.updateChoreStatus(chore.id, ChoreStatus.AWAITING_APPROVAL, child.id)
                .onSuccess {
                    val currency = (uiState.value as? UiState.Success)?.data?.settings?.currencySymbol ?: "£"
                    if (cloudSyncEngine?.isPersistedChildRole() != true) {
                        TidyPayReminderManager.postApprovalAlertIfEnabled(
                            context = appContext,
                            childId = child.id,
                            copy = SmartReminderEngine.buildChoreApprovalAlert(
                                childName = child.name,
                                choreTitle = chore.title,
                                rewardPence = chore.rewardPence,
                                currencySymbol = currency
                            )
                        )
                    }
                    _snackbarMessage.value = "Sent \"${chore.title}\" to Admin HQ for approval!"
                    requestImmediateCloudPush("submitChore:${chore.id}")
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to submit job." }
        }
    }

    fun startChoreTimer(choreId: String) {
        viewModelScope.launch {
            repository.startChoreTimer(choreId)
                .onSuccess { requestImmediateCloudPush("startChoreTimer:$choreId") }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not start timer." }
        }
    }

    fun pauseChoreTimer(choreId: String) {
        viewModelScope.launch {
            repository.pauseChoreTimer(choreId)
                .onSuccess { requestImmediateCloudPush("pauseChoreTimer:$choreId") }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not pause timer." }
        }
    }

    fun resetChoreTimer(choreId: String) {
        viewModelScope.launch {
            repository.resetChoreTimer(choreId)
                .onSuccess { requestImmediateCloudPush("resetChoreTimer:$choreId") }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not reset timer." }
        }
    }

    fun markChorePhotoAttached(choreId: String, isBefore: Boolean) {
        viewModelScope.launch {
            repository.setChorePhotoFlag(choreId, isBefore, true)
                .onSuccess {
                    notifyProofUpdated()
                    _snackbarMessage.value = if (isBefore) "Before photo saved locally." else "After photo saved locally."
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not attach photo." }
        }
    }

    fun onStandardProofSaved() {
        notifyProofUpdated()
        _snackbarMessage.value = "Proof photo saved on this device."
    }

    fun redeemReward(child: ChildProfile, reward: RewardItem, pointsPerPound: Long) {
        viewModelScope.launch {
            repository.redeemReward(child, reward, pointsPerPound)
                .onSuccess {
                    cloudSyncEngine?.trackLocalChildSpendTransactions(child.id)
                    val currency = (uiState.value as? UiState.Success)?.data?.settings?.currencySymbol ?: "£"
                    if (cloudSyncEngine?.isPersistedChildRole() != true) {
                        TidyPayReminderManager.postApprovalAlertIfEnabled(
                            context = appContext,
                            childId = child.id,
                            copy = SmartReminderEngine.buildRewardRequestAlert(
                                childName = child.name,
                                rewardTitle = reward.title,
                                costPence = reward.costPence,
                                currencySymbol = currency
                            )
                        )
                    }
                    val bankedMins = ScreenTimeBankEngine.resolveRewardBankMinutes(reward)
                    _snackbarMessage.value = if (bankedMins > 0L) {
                        "Redeemed \"${reward.title}\"! +${ScreenTimeBankEngine.formatMinutesLabel(bankedMins)} added to Screen-Time Bank."
                    } else {
                        "Redeemed \"${reward.title}\"! Parent notified."
                    }
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not redeem reward." }
        }
    }

    fun requestCashoutOrVoucher(child: ChildProfile, label: String, amountPence: Long, pointsPerPound: Long) {
        viewModelScope.launch {
            repository.requestCashoutOrVoucher(child, label, amountPence, pointsPerPound)
                .onSuccess {
                    cloudSyncEngine?.trackLocalChildSpendTransactions(child.id)
                    val currency = (uiState.value as? UiState.Success)?.data?.settings?.currencySymbol ?: "£"
                    if (cloudSyncEngine?.isPersistedChildRole() != true) {
                        TidyPayReminderManager.postApprovalAlertIfEnabled(
                            context = appContext,
                            childId = child.id,
                            copy = SmartReminderEngine.buildCashoutRequestAlert(
                                childName = child.name,
                                label = label,
                                amountPence = amountPence,
                                currencySymbol = currency
                            )
                        )
                    }
                    _snackbarMessage.value = "Sent \"$label\" request to Admin HQ!"
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not submit cashout request." }
        }
    }

    fun transferSavingsVault(
        child: ChildProfile,
        deltaToVaultPence: Long,
        currencySymbol: String,
        settings: FamilySettings? = null
    ) {
        viewModelScope.launch {
            val isCloudChild = cloudSyncEngine?.isPersistedChildRole() == true
            repository.transferSavingsVault(
                child = child,
                deltaToVaultPence = deltaToVaultPence,
                settings = settings,
                isCloudChildDevice = isCloudChild
            )
                .onSuccess { matchBonus ->
                    cloudSyncEngine?.trackLocalChildSpendTransactions(child.id)
                    val newVault = child.savedGoalPence + deltaToVaultPence + matchBonus
                    val goalReached = deltaToVaultPence > 0L &&
                        child.savingsGoalTargetPence > 0L &&
                        child.savedGoalPence < child.savingsGoalTargetPence &&
                        newVault >= child.savingsGoalTargetPence
                    if (goalReached) {
                        triggerCelebration(
                            title = "${child.name} reached ${child.savingsGoalName.ifBlank { "Savings Goal" }}!",
                            isGold = true
                        )
                    }
                    _snackbarMessage.value = when {
                        goalReached ->
                            "Goal reached! Locked ${formatCurrencyPence(deltaToVaultPence, currencySymbol)} into ${child.savingsGoalName.ifBlank { "Savings Vault" }}!"
                        isCloudChild && deltaToVaultPence > 0 && (settings?.parentMatchPercent ?: 0) > 0 ->
                            "Locked ${formatCurrencyPence(deltaToVaultPence, currencySymbol)} in Savings Vault! Parent Match bonus applies once synced."
                        deltaToVaultPence > 0 && matchBonus > 0L ->
                            "Locked ${formatCurrencyPence(deltaToVaultPence, currencySymbol)} + ${formatCurrencyPence(matchBonus, currencySymbol)} Parent Match!"
                        deltaToVaultPence > 0 ->
                            "Locked ${formatCurrencyPence(deltaToVaultPence, currencySymbol)} in Savings Vault!"
                        else ->
                            "Moved ${formatCurrencyPence(-deltaToVaultPence, currencySymbol)} back to ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE_LOWER}."
                    }
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Vault transfer failed." }
        }
    }

    fun donateFromGiveJar(child: ChildProfile, causeLabel: String, amountPence: Long, currencySymbol: String) {
        viewModelScope.launch {
            repository.donateFromGiveJar(child, causeLabel, amountPence)
                .onSuccess {
                    cloudSyncEngine?.trackLocalChildSpendTransactions(child.id)
                    _snackbarMessage.value = "Donated ${formatCurrencyPence(amountPence, currencySymbol)} to $causeLabel!"
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not record donation." }
        }
    }

    fun updateSavingsGoal(childId: String, goalName: String, targetPence: Long) {
        viewModelScope.launch {
            repository.updateSavingsGoal(childId, goalName, targetPence)
                .onSuccess { _snackbarMessage.value = "Savings goal updated!" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not update goal." }
        }
    }

    fun submitSpotCheck(spotId: String, photoCount: Long) {
        viewModelScope.launch {
            val spot = (uiState.value as? UiState.Success)?.data?.spotChecks?.firstOrNull { it.id == spotId }
            repository.submitSpotCheck(spotId, photoCount)
                .onSuccess {
                    notifyProofUpdated()
                    if (spot != null && cloudSyncEngine?.isPersistedChildRole() != true) {
                        TidyPayReminderManager.postApprovalAlertIfEnabled(
                            context = appContext,
                            childId = spot.childId,
                            copy = SmartReminderEngine.buildSpotCheckSubmittedAlert(
                                childName = spot.childName,
                                room = spot.room
                            )
                        )
                    }
                    _snackbarMessage.value = "Spot check photo submitted for review!"
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not submit spot check." }
        }
    }

    fun submitIssueAppeal(issueId: String, appealNote: String) {
        viewModelScope.launch {
            val issue = (uiState.value as? UiState.Success)?.data?.issues?.firstOrNull { it.id == issueId }
            repository.submitIssueAppeal(issueId, appealNote)
                .onSuccess {
                    if (issue != null && cloudSyncEngine?.isPersistedChildRole() != true) {
                        TidyPayReminderManager.postApprovalAlertIfEnabled(
                            context = appContext,
                            childId = issue.childId,
                            copy = SmartReminderEngine.buildIssueAppealAlert(
                                childName = issue.childName,
                                issueTitle = issue.title
                            )
                        )
                    }
                    _snackbarMessage.value = "Appeal sent to Admin HQ for review!"
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not submit appeal." }
        }
    }

    fun dismissNotice(noticeId: String) {
        viewModelScope.launch {
            repository.dismissNotice(noticeId)
        }
    }

    // --- PARENT ACTIONS ---

    fun approveChore(
        chore: ChoreJob,
        child: ChildProfile,
        reopenIfRecurring: Boolean,
        excellentBonus: Boolean,
        settings: FamilySettings
    ) {
        viewModelScope.launch {
            repository.approveChoreAndPayChild(chore, child, reopenIfRecurring, excellentBonus, settings)
                .onSuccess { capRes ->
                    val paidText = formatCurrencyPence(capRes.awardedPence, settings.currencySymbol)
                    _snackbarMessage.value = when {
                        capRes.hitWeeklyCap -> "Approved \"${chore.title}\" · Paid $paidText (weekly cap reached)."
                        excellentBonus -> "Approved with +25% Excellent Bonus ($paidText) for ${child.name}!"
                        else -> "Approved \"${chore.title}\" and paid $paidText to ${child.name}!"
                    }
                    requestImmediateCloudPush("approveChore:${chore.id}")
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Approval failed." }
        }
    }

    fun sendBackChore(chore: ChoreJob, reason: String) {
        _sessionHadDisputeOrUndo.value = true
        viewModelScope.launch {
            repository.sendBackChore(chore, reason)
                .onSuccess {
                    _snackbarMessage.value = "Sent \"${chore.title}\" back with feedback."
                    requestImmediateCloudPush("sendBackChore:${chore.id}")
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to send back chore." }
        }
    }

    fun unlockChoreCooldown(choreId: String) {
        viewModelScope.launch {
            repository.unlockChoreCooldown(choreId)
                .onSuccess {
                    _snackbarMessage.value = "Cooldown unlocked — job is available now!"
                    requestImmediateCloudPush("unlockChore:$choreId")
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not unlock cooldown." }
        }
    }

    fun resolveRedemption(tx: WalletTransaction, child: ChildProfile?, fulfill: Boolean) {
        if (!fulfill) {
            _sessionHadDisputeOrUndo.value = true
        }
        viewModelScope.launch {
            repository.updateRedemptionStatus(tx, child, fulfill)
                .onSuccess {
                    _snackbarMessage.value = if (fulfill) "Marked fulfilled!" else "Refunded back to wallet."
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not update request." }
        }
    }

    fun saveChore(
        choreId: String?,
        title: String,
        description: String,
        category: ChoreCategory,
        rewardPence: Long,
        rewardPoints: Long,
        rewardType: ChoreRewardType,
        durationMins: Long,
        capLabel: String,
        scheduleType: ChoreScheduleType,
        dueDateEpochMs: Long,
        assignedChildId: String,
        steps: List<String>,
        cooldownHours: Long,
        pointsPerPound: Long,
        rotationChildIds: List<String> = emptyList(),
        screenTimeMinutes: Long = 0L,
        activeDaysMask: Int = WeekdayScheduleMask.ALL_DAYS,
        requiresPhotoProof: Boolean = false
    ) {
        viewModelScope.launch {
            repository.saveChore(
                choreId, title, description, category, rewardPence, rewardPoints,
                rewardType, durationMins, capLabel, scheduleType, dueDateEpochMs,
                assignedChildId, steps, cooldownHours, pointsPerPound, rotationChildIds,
                screenTimeMinutes, activeDaysMask, requiresPhotoProof
            ).onSuccess {
                val rotSuffix = if (rotationChildIds.size >= 2) " (Auto-rotate active)" else ""
                val screenSuffix = if (screenTimeMinutes > 0L) " (+${ScreenTimeBankEngine.formatMinutesLabel(screenTimeMinutes)} screen time)" else ""
                _snackbarMessage.value = if (choreId == null) "Chore created!$rotSuffix$screenSuffix" else "Chore updated!$rotSuffix$screenSuffix"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not save chore."
            }
        }
    }

    fun rotateChoreTurnNow(choreId: String) {
        viewModelScope.launch {
            repository.rotateChoreTurnNow(choreId)
                .onSuccess { nextName ->
                    _snackbarMessage.value = "Rotated turn to $nextName!"
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not rotate chore turn."
                }
        }
    }

    fun rotateAllRotatingChoresNow() {
        viewModelScope.launch {
            repository.rotateAllRotatingChoresNow()
                .onSuccess { count ->
                    _snackbarMessage.value = if (count > 0) {
                        "Rotated $count recurring ${if (count == 1) "chore" else "chores"} to the next sibling!"
                    } else {
                        "No available rotating chores to advance right now."
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not rotate chores."
                }
        }
    }

    fun autoBalanceChoreRotations() {
        viewModelScope.launch {
            repository.autoBalanceChoreRotations()
                .onSuccess { moved ->
                    _snackbarMessage.value = if (moved > 0) {
                        "Auto-balanced $moved rotating ${if (moved == 1) "chore" else "chores"} for a fairer workload!"
                    } else {
                        "Rotating chores are already as balanced as possible!"
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not auto-balance chores."
                }
        }
    }

    fun deleteChore(choreId: String) {
        viewModelScope.launch {
            repository.deleteChore(choreId)
                .onSuccess { _snackbarMessage.value = "Chore removed." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to delete chore." }
        }
    }

    fun saveStandard(
        standardId: String?,
        childId: String,
        title: String,
        description: String,
        period: StandardPeriod,
        steps: List<String>,
        schoolOnly: Boolean,
        sharedTeam: Boolean,
        rewardPence: Long,
        sortOrder: Long,
        activeDaysMask: Int = WeekdayScheduleMask.ALL_DAYS,
        requiresPhotoProof: Boolean = false
    ) {
        viewModelScope.launch {
            repository.saveStandard(
                standardId, childId, title, description, period, steps,
                schoolOnly, sharedTeam, rewardPence, sortOrder, activeDaysMask,
                requiresPhotoProof
            ).onSuccess {
                _snackbarMessage.value = if (standardId == null) "Daily standard added!" else "Daily standard updated!"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not save standard."
            }
        }
    }

    fun logStandardAuditFailure(
        standard: DailyStandard,
        note: String,
        beforeProofKey: String,
        afterProofKey: String,
        beforeCapturedAtMs: Long,
        afterCapturedAtMs: Long
    ) {
        val activeData = (uiState.value as? UiState.Success)?.data
        val todayIso = activeData?.todayIsoDate ?: RolloverCalculator.formatIsoDateKey()
        val todayDayCode = activeData?.todayDayCode ?: TidyPayEconomics.computeTodayDayCode()
        viewModelScope.launch {
            repository.logStandardAuditFailure(
                standardId = standard.id,
                note = note,
                beforeCapturedAtMs = beforeCapturedAtMs,
                afterCapturedAtMs = afterCapturedAtMs,
                beforeThumbId = beforeProofKey,
                afterThumbId = afterProofKey,
                todayIso = todayIso,
                todayDayCode = todayDayCode
            ).onSuccess {
                _snackbarMessage.value = "Audit failure logged. Unlock paused until overridden."
                syncAuditThumbnailsToCloud("standard", standard.id, standard.childId, beforeProofKey, beforeCapturedAtMs, afterProofKey, afterCapturedAtMs)
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not log audit failure."
            }
        }
    }

    fun logChoreAuditFailure(
        chore: ChoreJob,
        note: String,
        beforeProofKey: String,
        afterProofKey: String,
        beforeCapturedAtMs: Long,
        afterCapturedAtMs: Long
    ) {
        val activeData = (uiState.value as? UiState.Success)?.data
        val todayIso = activeData?.todayIsoDate ?: RolloverCalculator.formatIsoDateKey()
        val todayDayCode = activeData?.todayDayCode ?: TidyPayEconomics.computeTodayDayCode()
        val targetChildId = chore.claimedByChildId.ifBlank { chore.assignedChildId }
        viewModelScope.launch {
            repository.logChoreAuditFailure(
                choreId = chore.id,
                note = note,
                beforeCapturedAtMs = beforeCapturedAtMs,
                afterCapturedAtMs = afterCapturedAtMs,
                beforeThumbId = beforeProofKey,
                afterThumbId = afterProofKey,
                todayIso = todayIso,
                todayDayCode = todayDayCode
            ).onSuccess {
                _snackbarMessage.value = "Audit failure logged. Unlock paused until overridden."
                if (targetChildId.isNotBlank()) {
                    syncAuditThumbnailsToCloud("chore", chore.id, targetChildId, beforeProofKey, beforeCapturedAtMs, afterProofKey, afterCapturedAtMs)
                }
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not log audit failure."
            }
        }
    }

    fun overrideAuditFailure(
        itemType: String,
        itemId: String,
        action: com.example.data.RepositoryAuditOverrideAction,
        bonusPence: Long = 0L,
        bonusPoints: Long = 0L,
        note: String = ""
    ) {
        val activeData = (uiState.value as? UiState.Success)?.data
        val todayIso = activeData?.todayIsoDate ?: RolloverCalculator.formatIsoDateKey()
        val todayDayCode = activeData?.todayDayCode ?: TidyPayEconomics.computeTodayDayCode()
        viewModelScope.launch {
            repository.overrideAuditFailure(
                itemType = itemType,
                itemId = itemId,
                action = action,
                bonusPence = bonusPence,
                bonusPoints = bonusPoints,
                note = note,
                todayIso = todayIso,
                todayDayCode = todayDayCode
            ).onSuccess {
                _snackbarMessage.value = when (action) {
                    com.example.data.RepositoryAuditOverrideAction.VOID_FAILURE -> "Failure voided — streak & unlock restored."
                    com.example.data.RepositoryAuditOverrideAction.MANUAL_APPROVE -> "Manually approved — streak & unlock restored."
                    com.example.data.RepositoryAuditOverrideAction.ISSUE_BONUS -> "Override applied & bonus credited!"
                }
                requestImmediateCloudPush("overrideAuditFailure:$itemType:$itemId")
            }.onFailure {
                Log.e("TidyPayStandards", "ViewModel overrideAuditFailure failed $itemType/$itemId", it)
                _snackbarMessage.value = it.localizedMessage ?: "Could not apply override."
            }
        }
    }

    private fun syncAuditThumbnailsToCloud(
        itemType: String,
        itemId: String,
        childId: String,
        beforeKey: String,
        beforeCapturedAtMs: Long,
        afterKey: String,
        afterCapturedAtMs: Long
    ) {
        val engine = cloudSyncEngine ?: return
        viewModelScope.launch(Dispatchers.IO) {
            listOf(
                Triple("before", beforeKey, beforeCapturedAtMs),
                Triple("after", afterKey, afterCapturedAtMs)
            ).forEach { (slot, key, ts) ->
                if (key.isBlank()) return@forEach
                val base64 = proofStore.encodeAuditThumbnailBase64(key) ?: return@forEach
                engine.uploadAuditPhotoThumbnail(
                    com.example.data.cloud.AuditPhotoSyncRecord(
                        photoId = key,
                        itemType = itemType,
                        itemId = itemId,
                        childId = childId,
                        slot = slot,
                        capturedAtEpochMs = ts,
                        jpegBase64 = base64
                    )
                )
            }
        }
    }

    fun deleteStandard(standardId: String) {
        viewModelScope.launch {
            repository.deleteStandard(standardId)
                .onSuccess { _snackbarMessage.value = "Daily standard removed." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to remove standard." }
        }
    }

    fun verifyOrFlagStandard(
        standard: DailyStandard,
        completedToday: Boolean,
        verifiedByParent: Boolean,
        flaggedNote: String
    ) {
        viewModelScope.launch {
            repository.verifyOrFlagStandard(standard, completedToday, verifiedByParent, flaggedNote)
                .onSuccess {
                    _snackbarMessage.value = when {
                        flaggedNote.isNotBlank() -> "Flagged \"${standard.title}\" with fix note."
                        verifiedByParent -> "Verified \"${standard.title}\"!"
                        else -> "Updated \"${standard.title}\"."
                    }
                    requestImmediateCloudPush("verifyOrFlagStandard:${standard.id}")
                }
                .onFailure {
                    Log.e("TidyPayStandards", "ViewModel verifyOrFlagStandard failed id=${standard.id}", it)
                    _snackbarMessage.value = it.localizedMessage ?: "Could not update standard."
                }
        }
    }

    fun toggleChildExcusedToday(child: ChildProfile) {
        viewModelScope.launch {
            repository.toggleChildExcusedToday(child, todayDayCode)
                .onSuccess {
                    _snackbarMessage.value = if (!child.excusedToday) {
                        "${child.name} marked Sick / Excused today (streak protected)."
                    } else {
                        "Removed excused status for ${child.name}."
                    }
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not update excused status." }
        }
    }

    fun requestSpotCheck(child: ChildProfile, room: String, note: String) {
        viewModelScope.launch {
            repository.requestSpotCheck(child, room, note)
                .onSuccess { _snackbarMessage.value = "Spot check requested for ${child.name}'s $room!" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not create spot check." }
        }
    }

    fun reviewSpotCheck(spot: SpotCheckItem, passed: Boolean, note: String = "") {
        viewModelScope.launch {
            repository.reviewSpotCheck(spot, passed, note)
                .onSuccess {
                    _snackbarMessage.value = if (passed) {
                        "${spot.childName}'s ${spot.room} passed spot check!"
                    } else {
                        "Sent spot check back to ${spot.childName}."
                    }
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not update spot check." }
        }
    }

    fun cancelSpotCheck(spotId: String) {
        viewModelScope.launch {
            repository.cancelSpotCheck(spotId)
                .onSuccess { _snackbarMessage.value = "Spot check cancelled." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not cancel spot check." }
        }
    }

    fun logIssue(child: ChildProfile, title: String, notes: String, deductionPence: Long, pointsPerPound: Long) {
        _sessionHadDisputeOrUndo.value = true
        viewModelScope.launch {
            repository.logIssue(child, title, notes, deductionPence, pointsPerPound)
                .onSuccess { _snackbarMessage.value = "Issue logged for ${child.name}." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not log issue." }
        }
    }

    fun resolveIssueAppeal(issue: IssueLogItem, child: ChildProfile?, upholdAndRestore: Boolean, pointsPerPound: Long) {
        _sessionHadDisputeOrUndo.value = true
        viewModelScope.launch {
            repository.resolveIssueAppeal(issue, child, upholdAndRestore, pointsPerPound)
                .onSuccess {
                    _snackbarMessage.value = if (upholdAndRestore) {
                        "Appeal upheld & penalty restored!"
                    } else {
                        "Issue resolved."
                    }
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not resolve issue." }
        }
    }

    fun applyBehaviorAdjustment(child: ChildProfile, label: String, amountPence: Long, settings: FamilySettings) {
        viewModelScope.launch {
            repository.applyBehaviorAdjustment(child, label, amountPence, settings)
                .onSuccess { appliedDelta ->
                    val sign = if (appliedDelta > 0) "+" else ""
                    val msg = if (appliedDelta == 0L && amountPence > 0L) {
                        "${child.name} has already reached the weekly cap."
                    } else {
                        "${child.name}: $label ($sign${formatCurrencyPence(appliedDelta, settings.currencySymbol)})"
                    }
                    if (appliedDelta != 0L) {
                        val undoRec = BehaviorUndoRecord(child.id, child.name, label, appliedDelta)
                        _lastBehaviorUndo.value = undoRec
                        _pendingUndoAction.value = ActionableUndoCommand.BehaviorAdjustment(msg, undoRec)
                    }
                    _snackbarMessage.value = msg
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not apply adjustment." }
        }
    }

    fun undoLastBehaviorAdjustment(children: List<ChildProfile>, settings: FamilySettings) {
        val last = _lastBehaviorUndo.value ?: return
        val child = children.firstOrNull { it.id == last.childId } ?: return
        _sessionHadDisputeOrUndo.value = true
        viewModelScope.launch {
            repository.applyBehaviorAdjustment(child, "Undo: ${last.label}", -last.amountPence, settings)
                .onSuccess {
                    _lastBehaviorUndo.value = null
                    _pendingUndoAction.value = null
                    _snackbarMessage.value = "Undid \"${last.label}\" for ${child.name}."
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not undo adjustment." }
        }
    }

    fun executePendingUndo() {
        val cmd = _pendingUndoAction.value ?: return
        _pendingUndoAction.value = null
        _sessionHadDisputeOrUndo.value = true
        val data = (uiState.value as? UiState.Success)?.data
        when (cmd) {
            is ActionableUndoCommand.StandardStates -> {
                viewModelScope.launch {
                    repository.restoreStandardStates(cmd.previousStates)
                        .onSuccess { _snackbarMessage.value = "Undid daily standard change." }
                        .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not undo change." }
                }
            }
            is ActionableUndoCommand.ChoreClaim -> {
                viewModelScope.launch {
                    repository.updateChoreStatus(cmd.choreId, ChoreStatus.AVAILABLE, "")
                        .onSuccess { _snackbarMessage.value = "Released job back to available." }
                        .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not undo job claim." }
                }
            }
            is ActionableUndoCommand.BehaviorAdjustment -> {
                val children = data?.children.orEmpty()
                val settings = data?.settings ?: FamilySettings()
                val child = children.firstOrNull { it.id == cmd.record.childId } ?: return
                viewModelScope.launch {
                    repository.applyBehaviorAdjustment(child, "Undo: ${cmd.record.label}", -cmd.record.amountPence, settings)
                        .onSuccess {
                            _lastBehaviorUndo.value = null
                            _snackbarMessage.value = "Undid \"${cmd.record.label}\" for ${child.name}."
                        }
                        .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not undo adjustment." }
                }
            }
        }
    }

    fun addBehaviorPreset(label: String, amountPence: Long, positive: Boolean) {
        viewModelScope.launch {
            repository.addBehaviorPreset(label, amountPence, positive)
                .onSuccess { _snackbarMessage.value = "Saved behaviour preset!" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not save preset." }
        }
    }

    fun deleteBehaviorPreset(presetId: String) {
        viewModelScope.launch {
            repository.deleteBehaviorPreset(presetId)
                .onSuccess { _snackbarMessage.value = "Removed preset." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not remove preset." }
        }
    }

    fun paydayPayoutChild(
        child: ChildProfile,
        pointsPerPound: Long,
        amountPence: Long? = null,
        currencySymbol: String = "£"
    ) {
        viewModelScope.launch {
            repository.paydayPayoutChild(child, pointsPerPound, amountPence)
                .onSuccess {
                    _snackbarMessage.value = if (amountPence != null && amountPence < child.balancePence) {
                        "Paid out ${formatCurrencyPence(amountPence, currencySymbol)} to ${child.name}."
                    } else {
                        "Paid out ${child.name} and reset weekly tracker!"
                    }
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Payday payout failed." }
        }
    }

    fun settlePaydayBatch(
        childIds: Set<String>,
        pointsPerPound: Long,
        payoutMethod: PaydayMethod,
        note: String = "",
        onComplete: (Int) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.settlePaydayBatch(childIds, pointsPerPound, payoutMethod, note)
                .onSuccess { count ->
                    if (count > 0) {
                        triggerCelebration("Payday Settled!", isGold = true)
                    }
                    _snackbarMessage.value = if (count > 0) {
                        "Payday settled for $count ${if (count == 1) "child" else "kids"}!"
                    } else {
                        "No pending balances to settle."
                    }
                    onComplete(count)
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Batch payday settlement failed."
                }
        }
    }

    fun saveReward(
        rewardId: String?,
        title: String,
        description: String,
        category: RewardCategory,
        costPence: Long,
        iconKey: String,
        pointsPerPound: Long,
        screenTimeMinutes: Long = 0L
    ) {
        viewModelScope.launch {
            repository.saveReward(rewardId, title, description, category, costPence, iconKey, pointsPerPound, screenTimeMinutes)
                .onSuccess {
                    _snackbarMessage.value = if (rewardId == null) "Reward added to shop!" else "Reward updated!"
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not save reward." }
        }
    }

    fun deleteReward(rewardId: String) {
        viewModelScope.launch {
            repository.deleteReward(rewardId)
                .onSuccess { _snackbarMessage.value = "Reward removed from shop." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to delete reward." }
        }
    }

    fun addChild(
        name: String,
        avatarColorHex: String,
        savingsGoalName: String,
        savingsGoalTargetPence: Long,
        ageMode: ChildAgeMode = ChildAgeMode.EARNER,
        pendingPhotoBitmap: android.graphics.Bitmap? = null,
        pendingPhotoUri: android.net.Uri? = null,
        morningStartMinute: Int = StandardTimeWindowEngine.USE_AGE_DEFAULT,
        afterSchoolStartMinute: Int = StandardTimeWindowEngine.USE_AGE_DEFAULT,
        eveningStartMinute: Int = StandardTimeWindowEngine.USE_AGE_DEFAULT
    ) {
        viewModelScope.launch {
            repository.addChildProfile(
                name = name,
                avatarColorHex = avatarColorHex,
                savingsGoalName = savingsGoalName,
                savingsGoalTargetPence = savingsGoalTargetPence,
                ageMode = ageMode,
                morningStartMinute = morningStartMinute,
                afterSchoolStartMinute = afterSchoolStartMinute,
                eveningStartMinute = eveningStartMinute
            )
                .onSuccess { newChildId ->
                    val avatarKey = LocalProofStore.childAvatarKey(newChildId)
                    var savedPhoto = false
                    when {
                        pendingPhotoBitmap != null -> {
                            savedPhoto = proofStore.saveBitmapProof(avatarKey, pendingPhotoBitmap) != null
                        }
                        pendingPhotoUri != null -> {
                            savedPhoto = proofStore.saveUriProof(avatarKey, pendingPhotoUri) != null
                        }
                    }
                    if (savedPhoto) {
                        notifyProofUpdated()
                    }
                    _snackbarMessage.value = "Added $name to TidyPay!"
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to add child." }
        }
    }

    fun updateChildProfile(
        child: ChildProfile,
        name: String,
        avatarColorHex: String,
        savingsGoalName: String,
        savingsGoalTargetPence: Long,
        ageMode: ChildAgeMode = ChildAgeMode.EARNER,
        morningStartMinute: Int? = null,
        afterSchoolStartMinute: Int? = null,
        eveningStartMinute: Int? = null
    ) {
        viewModelScope.launch {
            repository.updateChildProfile(
                childId = child.id,
                name = name,
                avatarColorHex = avatarColorHex,
                savingsGoalName = savingsGoalName,
                savingsGoalTargetPence = savingsGoalTargetPence,
                ageMode = ageMode,
                morningStartMinute = morningStartMinute,
                afterSchoolStartMinute = afterSchoolStartMinute,
                eveningStartMinute = eveningStartMinute
            )
                .onSuccess { _snackbarMessage.value = "Updated ${name.ifBlank { child.name }}'s profile!" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not update profile." }
        }
    }

    fun updateChildTimeWindows(
        child: ChildProfile,
        morningStartMinute: Int,
        afterSchoolStartMinute: Int,
        eveningStartMinute: Int
    ) {
        viewModelScope.launch {
            repository.updateChildTimeWindows(
                childId = child.id,
                morningStartMinute = morningStartMinute,
                afterSchoolStartMinute = afterSchoolStartMinute,
                eveningStartMinute = eveningStartMinute
            )
                .onSuccess { updated ->
                    val resolved = StandardTimeWindowEngine.resolveSchedule(updated)
                    _snackbarMessage.value = if (resolved.isCustom) {
                        "Updated ${updated.name}'s ${com.example.TidyTerms.TERM_DAILY_STANDARDS} schedule"
                    } else {
                        "Reset ${updated.name}'s schedule to age default"
                    }
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not update time schedule." }
        }
    }

    fun deleteChild(child: ChildProfile) {
        viewModelScope.launch {
            repository.deleteChildProfile(child.id)
                .onSuccess { _snackbarMessage.value = "Removed ${child.name}." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not remove child." }
        }
    }

    fun updateHouseholdProfile(familyName: String, currencySymbol: String) {
        viewModelScope.launch {
            repository.updateHouseholdProfile(familyName, currencySymbol)
                .onSuccess {
                    requestImmediateCloudPush("updateHouseholdProfile")
                    _snackbarMessage.value = "Household details saved."
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not save household details." }
        }
    }

    fun updateHouseholdConfig(
        weeklyBudgetPence: Long,
        standardsUnlockDays: Long,
        payoutSchedule: PayoutSchedule,
        pointsPerPound: Long
    ) {
        viewModelScope.launch {
            repository.updateHouseholdConfig(weeklyBudgetPence, standardsUnlockDays, payoutSchedule, pointsPerPound)
                .onSuccess { _snackbarMessage.value = "Saved family budget & payout rules!" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not save rules." }
        }
    }

    fun updateMoneyRulesSettings(
        spendSplitPct: Int,
        saveSplitPct: Int,
        giveSplitPct: Int,
        savingsInterestRateBps: Int,
        parentMatchPercent: Int
    ) {
        viewModelScope.launch {
            repository.updateMoneyRulesSettings(
                spendSplitPct = spendSplitPct,
                saveSplitPct = saveSplitPct,
                giveSplitPct = giveSplitPct,
                savingsInterestRateBps = savingsInterestRateBps,
                parentMatchPercent = parentMatchPercent
            ).onSuccess {
                _snackbarMessage.value = "Saved Spend / Save / Give rules!"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not save bucket rules."
            }
        }
    }

    fun updateParentPin(newPin: String) {
        viewModelScope.launch {
            repository.updateParentPin(newPin)
                .onSuccess {
                    _forcePinResetAfterRecovery.value = false
                    _snackbarMessage.value = "Parent PIN securely updated!"
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Invalid PIN." }
        }
    }

    fun updateReminderSettings(
        remindersEnabled: Boolean,
        morningHour: Long,
        eveningHour: Long,
        paydayEnabled: Boolean,
        payoutSchedule: PayoutSchedule,
        approvalAlertsEnabled: Boolean? = null,
        dueSoonAlertsEnabled: Boolean? = null,
        quietHoursEnabled: Boolean? = null,
        quietStartHour: Long? = null,
        quietEndHour: Long? = null,
        mutedReminderChildIds: List<String>? = null
    ) {
        viewModelScope.launch {
            val currentSettings = (uiState.value as? UiState.Success)?.data?.settings ?: FamilySettings()
            val finalApproval = approvalAlertsEnabled ?: currentSettings.approvalAlertsEnabled
            val finalDueSoon = dueSoonAlertsEnabled ?: currentSettings.dueSoonAlertsEnabled
            val finalQuiet = quietHoursEnabled ?: currentSettings.quietHoursEnabled
            val finalQuietStart = (quietStartHour ?: currentSettings.quietStartHour).coerceIn(18L, 23L)
            val finalQuietEnd = (quietEndHour ?: currentSettings.quietEndHour).coerceIn(5L, 10L)
            val finalMuted = mutedReminderChildIds ?: currentSettings.mutedReminderChildIds
            repository.updateReminderSettings(
                remindersEnabled = remindersEnabled,
                morningReminderHour = morningHour,
                eveningReminderHour = eveningHour,
                paydayReminderEnabled = paydayEnabled,
                approvalAlertsEnabled = finalApproval,
                dueSoonAlertsEnabled = finalDueSoon,
                quietHoursEnabled = finalQuiet,
                quietStartHour = finalQuietStart,
                quietEndHour = finalQuietEnd,
                mutedReminderChildIds = finalMuted
            ).onSuccess {
                TidyPayReminderManager.saveAndApplySchedule(
                    context = appContext,
                    config = ReminderScheduleConfig(
                        enabled = remindersEnabled,
                        morningHour = morningHour.toInt(),
                        eveningHour = eveningHour.toInt(),
                        paydayEnabled = paydayEnabled,
                        payoutScheduleName = payoutSchedule.name,
                        approvalAlertsEnabled = finalApproval,
                        dueSoonAlertsEnabled = finalDueSoon,
                        quietHoursEnabled = finalQuiet,
                        quietStartHour = finalQuietStart.toInt(),
                        quietEndHour = finalQuietEnd.toInt(),
                        mutedReminderChildIds = finalMuted
                    )
                )
                _snackbarMessage.value = if (remindersEnabled || paydayEnabled || finalDueSoon || finalApproval) {
                    "Smart reminder settings saved!"
                } else {
                    "All reminders paused."
                }
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not update reminders."
            }
        }
    }

    fun sendTestReminderNotification() {
        val posted = TidyPayReminderManager.postTestNotification(appContext)
        _snackbarMessage.value = if (posted) {
            "Test notification sent! Check your status bar."
        } else {
            "Notification permission required. Allow notifications to preview alerts."
        }
    }

    fun runManualDailyReset(data: TidyPayDashboardData) {
        viewModelScope.launch {
            repository.performAutoRolloversIfNeeded(
                settings = data.settings,
                children = data.children,
                standards = data.standards,
                chores = data.chores,
                todayDateKey = RolloverCalculator.formatIsoDateKey(),
                yesterdayDateKey = RolloverCalculator.formatYesterdayIsoDateKey(),
                currentWeekKey = RolloverCalculator.formatIsoWeekKey(),
                forceDailyReset = true
            ).onSuccess {
                _snackbarMessage.value = "Daily standards checklist reset for a fresh day!"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not reset today's standards."
            }
        }
    }

    // --- SCHOOL CALENDAR & INSET DAYS ---

    fun selectSchoolCalendarRegion(regionId: String) {
        viewModelScope.launch {
            repository.updateSchoolCalendarRegion(regionId)
                .onSuccess {
                    val name = SchoolCalendarRegistry.findRegion(regionId).name
                    _snackbarMessage.value = "School calendar set to $name."
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not update school calendar."
                }
        }
    }

    fun addCustomInsetDate(isoDate: String) {
        viewModelScope.launch {
            repository.addCustomInsetDate(isoDate)
                .onSuccess {
                    _snackbarMessage.value = "Added INSET day (${SchoolCalendarEvaluator.formatReadableIsoDate(isoDate)})."
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not add INSET day."
                }
        }
    }

    fun removeCustomInsetDate(isoDate: String) {
        viewModelScope.launch {
            repository.removeCustomInsetDate(isoDate)
                .onSuccess { _snackbarMessage.value = "Removed INSET day." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not remove INSET day." }
        }
    }

    // --- DATA & PRIVACY: OPT-IN GOOGLE DRIVE BACKUP & LOCAL VAULT EXPORT/IMPORT ---

    fun setCloudBackupEnabled(enabled: Boolean, currentAutoSync: Boolean) {
        if (!enabled) {
            viewModelScope.launch {
                repository.updateCloudBackupSettings(enabled = false, autoSync = currentAutoSync)
                    .onSuccess { _snackbarMessage.value = "Google Drive backup turned off. All data stays local-only." }
            }
        } else {
            beginDriveOperation(DrivePendingAction.ENABLE_AND_BACKUP)
        }
    }

    fun setCloudBackupAutoSync(enabled: Boolean, autoSync: Boolean) {
        viewModelScope.launch {
            repository.updateCloudBackupSettings(enabled = enabled, autoSync = autoSync)
                .onSuccess {
                    _snackbarMessage.value = if (autoSync) {
                        "Automatic Drive vault backup enabled."
                    } else {
                        "Manual-only Drive backup selected."
                    }
                }
        }
    }

    fun triggerGoogleDriveBackup() {
        beginDriveOperation(DrivePendingAction.BACKUP)
    }

    private fun isCloudSyncLinkedForRestoreGuard(): Boolean =
        cloudSessionState.value.isLinkedToHousehold || cloudSyncEngine?.hasCachedHousehold() == true

    fun triggerGoogleDriveRestore() {
        if (isCloudSyncLinkedForRestoreGuard()) {
            _snackbarMessage.value = "Sign out or unlink Cloud Sync before restoring a Google Drive backup so cloud and local data do not conflict."
            return
        }
        beginDriveOperation(DrivePendingAction.RESTORE)
    }

    fun clearPendingDriveConsent() {
        _pendingDriveConsentIntent.value = null
    }

    fun handleDriveConsentResult(data: Intent?, resultCode: Int = android.app.Activity.RESULT_OK) {
        val action = pendingDriveAction
        pendingDriveAction = null
        _pendingDriveConsentIntent.value = null
        if (action == null) return

        if (resultCode != android.app.Activity.RESULT_OK || data == null) {
            _driveBackupBusy.value = false
            if (action == DrivePendingAction.DELETE_BACKUP_AND_RESET) {
                val savedOutcome = pendingResetCloudOutcome
                pendingResetCloudOutcome = null
                pendingResetCredentialManager = null
                pendingResetOnComplete = null
                _resetHouseholdUiState.value = ResetHouseholdUiState.Error(
                    formatDriveDeleteResetError(
                        baseMsg = "Google Drive permission was cancelled.",
                        cloudOutcome = savedOutcome
                    )
                )
            } else {
                _snackbarMessage.value = GoogleDriveBackupClient.DRIVE_CANCELLED_MESSAGE
            }
            return
        }

        viewModelScope.launch {
            driveClient.extractTokenFromConsentResult(data, resultCode)
                .onSuccess { token ->
                    executeDriveActionWithToken(action, token)
                }
                .onFailure { err ->
                    _driveBackupBusy.value = false
                    if (action == DrivePendingAction.DELETE_BACKUP_AND_RESET) {
                        val savedOutcome = pendingResetCloudOutcome
                        pendingResetCloudOutcome = null
                        pendingResetCredentialManager = null
                        pendingResetOnComplete = null
                        _resetHouseholdUiState.value = ResetHouseholdUiState.Error(
                            formatDriveDeleteResetError(
                                baseMsg = GoogleDriveBackupClient.mapFriendlyDriveError(err),
                                cloudOutcome = savedOutcome
                            )
                        )
                    } else {
                        _snackbarMessage.value = GoogleDriveBackupClient.mapFriendlyDriveError(err)
                    }
                }
        }
    }

    private fun beginDriveOperation(action: DrivePendingAction) {
        if (_driveBackupBusy.value) return
        viewModelScope.launch {
            _driveBackupBusy.value = true
            when (val outcome = driveClient.requestAuthorization()) {
                is DriveAuthOutcome.Authorized -> {
                    executeDriveActionWithToken(action, outcome.accessToken)
                }
                is DriveAuthOutcome.NeedsConsent -> {
                    pendingDriveAction = action
                    _driveBackupBusy.value = false
                    _pendingDriveConsentIntent.value = outcome.pendingIntent
                }
                is DriveAuthOutcome.Failed -> {
                    _driveBackupBusy.value = false
                    _snackbarMessage.value = outcome.message
                }
            }
        }
    }

    private suspend fun executeDriveActionWithToken(action: DrivePendingAction, accessToken: String) {
        _driveBackupBusy.value = true
        try {
            when (action) {
                DrivePendingAction.ENABLE_AND_BACKUP, DrivePendingAction.BACKUP -> {
                    val baseSnapshot = repository.createVaultSnapshot().getOrThrow()
                    val snapshot = VaultSnapshotSerializer.stripSensitiveCredentials(
                        baseSnapshot.copy(proofBlobs = proofStore.exportProofBlobs())
                    )
                    val json = VaultSnapshotSerializer.toJson(snapshot)
                    driveClient.uploadVaultBackup(accessToken, json).getOrThrow()
                    val now = System.currentTimeMillis()
                    repository.updateCloudBackupSettings(
                        enabled = true,
                        autoSync = snapshot.settings.cloudBackupAutoSync,
                        lastBackupEpochMs = now
                    )
                    _snackbarMessage.value = "Vault backed up to your private Google Drive app folder."
                }
                DrivePendingAction.RESTORE -> {
                    if (isCloudSyncLinkedForRestoreGuard()) {
                        _snackbarMessage.value = "Sign out or unlink Cloud Sync before restoring a Google Drive backup so cloud and local data do not conflict."
                        return
                    }
                    val restored = driveClient.downloadLatestBackup(accessToken).getOrThrow()
                    restoreSnapshotOrRequestPin(restored, sourceLabel = "Google Drive")
                }
                DrivePendingAction.DELETE_BACKUP_AND_RESET -> {
                    val delRes = driveClient.deleteVaultBackup(accessToken)
                    val savedCloudOutcome = pendingResetCloudOutcome
                    val credMgr = pendingResetCredentialManager
                    val onDone = pendingResetOnComplete ?: {}
                    pendingResetCloudOutcome = null
                    pendingResetCredentialManager = null
                    pendingResetOnComplete = null
                    if (delRes.isFailure) {
                        _resetHouseholdUiState.value = ResetHouseholdUiState.Error(
                            formatDriveDeleteResetError(
                                baseMsg = GoogleDriveBackupClient.mapFriendlyDriveError(delRes.exceptionOrNull()!!),
                                cloudOutcome = savedCloudOutcome
                            )
                        )
                    } else {
                        completeLocalResetAndSignOut(savedCloudOutcome, credMgr, onDone)
                    }
                }
            }
        } catch (err: Exception) {
            if (err is CancellationException) throw err
            if (action == DrivePendingAction.DELETE_BACKUP_AND_RESET) {
                val savedOutcome = pendingResetCloudOutcome
                pendingResetCloudOutcome = null
                pendingResetCredentialManager = null
                pendingResetOnComplete = null
                _resetHouseholdUiState.value = ResetHouseholdUiState.Error(
                    formatDriveDeleteResetError(
                        baseMsg = GoogleDriveBackupClient.mapFriendlyDriveError(err),
                        cloudOutcome = savedOutcome
                    )
                )
            } else {
                _snackbarMessage.value = GoogleDriveBackupClient.mapFriendlyDriveError(err)
            }
        } finally {
            _driveBackupBusy.value = false
        }
    }

    fun exportLocalVaultToUri(uri: Uri, passphrase: String? = null) {
        viewModelScope.launch {
            val cleanPassphrase = passphrase?.takeIf { it.isNotBlank() }
            val encrypted = cleanPassphrase != null
            runCatching {
                val baseSnapshot = repository.createVaultSnapshot().getOrThrow()
                val rawSnapshot = baseSnapshot.copy(proofBlobs = proofStore.exportProofBlobs())
                val snapshot = if (encrypted) {
                    rawSnapshot
                } else {
                    VaultSnapshotSerializer.stripSensitiveCredentials(rawSnapshot)
                }
                val plainJson = VaultSnapshotSerializer.toJson(snapshot)
                val payload = if (cleanPassphrase != null) {
                    withContext(Dispatchers.Default) {
                        com.example.data.VaultBackupCrypto.encrypt(plainJson, cleanPassphrase).getOrThrow()
                    }
                } else {
                    plainJson
                }
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: throw IllegalStateException("Could not open export destination.")
                }
                repository.recordLocalExportTimestamp()
            }.onSuccess {
                _snackbarMessage.value = if (encrypted) {
                    "Encrypted TidyPay vault backup saved safely."
                } else {
                    "Local TidyPay vault exported safely."
                }
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Could not export local vault."
            }
        }
    }

    fun dismissEncryptedImportPrompt() {
        _pendingEncryptedImportUri.value = null
        _encryptedImportError.value = null
    }

    fun submitEncryptedImportPassphrase(passphrase: String) {
        val uri = _pendingEncryptedImportUri.value ?: return
        _encryptedImportError.value = null
        importLocalVaultFromUri(uri, passphrase = passphrase)
    }

    fun dismissPendingRestorePinSetup() {
        _pendingRestoreNeedingPin.value = null
        _restorePinError.value = null
        _snackbarMessage.value = "Backup restore cancelled."
    }

    fun clearRestorePinError() {
        _restorePinError.value = null
    }

    fun completePendingRestoreWithNewPin(newPin: String) {
        val pending = _pendingRestoreNeedingPin.value ?: return
        if (isCloudSyncLinkedForRestoreGuard()) {
            _pendingRestoreNeedingPin.value = null
            _restorePinError.value = null
            _snackbarMessage.value = "Sign out or unlink Cloud Sync before restoring a backup so cloud and local data do not conflict."
            return
        }
        viewModelScope.launch {
            _restorePinError.value = null
            repository.restoreVaultSnapshotWithOutcome(
                snapshot = pending.snapshot,
                replacementParentPin = newPin,
                generateRecoveryCode = true
            ).onSuccess { outcome ->
                _pendingRestoreNeedingPin.value = null
                _restorePinError.value = null
                finalizeSuccessfulRestore(pending.snapshot, outcome, pending.sourceLabel)
            }.onFailure { err ->
                _restorePinError.value = err.localizedMessage
                    ?: "Enter a 4–6 digit PIN to finish restoring this backup."
            }
        }
    }

    private suspend fun restoreSnapshotOrRequestPin(
        snapshot: VaultSnapshot,
        sourceLabel: String
    ): Boolean {
        val result = repository.restoreVaultSnapshotWithOutcome(snapshot)
        val outcome = result.getOrElse { err ->
            if (err is com.example.data.MissingRestoreParentPinException) {
                _pendingRestoreNeedingPin.value = PendingRestoreNeedingPin(
                    snapshot = snapshot,
                    sourceLabel = sourceLabel
                )
                _restorePinError.value = null
                return false
            }
            throw err
        }
        finalizeSuccessfulRestore(snapshot, outcome, sourceLabel)
        return true
    }

    private suspend fun finalizeSuccessfulRestore(
        snapshot: VaultSnapshot,
        outcome: com.example.data.RestoreVaultOutcome,
        sourceLabel: String
    ) {
        if (snapshot.proofBlobs.isNotEmpty()) {
            proofStore.importProofBlobs(snapshot.proofBlobs)
        }
        snapshot.children.firstOrNull()?.id?.let { firstId ->
            _selectedChildId.value = firstId
            proofStore.setLastSelectedChildId(firstId)
        }
        outcome.generatedRecoveryCode?.takeIf { it.isNotBlank() }?.let { code ->
            _pendingRecoveryCodeToShow.value = code
        }
        val familyName = snapshot.settings.familyName.ifBlank { "TidyPay" }
        _snackbarMessage.value = if (sourceLabel == "Google Drive") {
            "Restored $familyName vault from Google Drive!"
        } else {
            "Imported $familyName vault (${snapshot.children.size} child profiles)."
        }
    }

    fun importLocalVaultFromUri(uri: Uri, passphrase: String? = null) {
        if (isCloudSyncLinkedForRestoreGuard()) {
            _pendingEncryptedImportUri.value = null
            _encryptedImportError.value = null
            _snackbarMessage.value = "Sign out or unlink Cloud Sync before importing a local backup file so cloud and local data do not conflict."
            return
        }
        viewModelScope.launch {
            runCatching {
                val raw = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: throw IllegalStateException("Could not read selected backup file.")
                }
                if (com.example.data.VaultBackupCrypto.isEncryptedVault(raw)) {
                    if (passphrase == null) {
                        _pendingEncryptedImportUri.value = uri
                        _encryptedImportError.value = null
                        return@launch
                    }
                    val decryptedJson = withContext(Dispatchers.Default) {
                        com.example.data.VaultBackupCrypto.decrypt(raw, passphrase).getOrThrow()
                    }
                    val snapshot = VaultSnapshotSerializer.fromJson(decryptedJson).getOrThrow()
                    _pendingEncryptedImportUri.value = null
                    _encryptedImportError.value = null
                    restoreSnapshotOrRequestPin(snapshot, sourceLabel = "local backup")
                    return@runCatching
                }

                val snapshot = VaultSnapshotSerializer.fromJson(raw).getOrThrow()
                restoreSnapshotOrRequestPin(snapshot, sourceLabel = "local backup")
            }.onFailure { err ->
                if (_pendingEncryptedImportUri.value != null && passphrase != null) {
                    _encryptedImportError.value = err.localizedMessage ?: "Incorrect backup passphrase. Please try again."
                } else {
                    _snackbarMessage.value = err.localizedMessage ?: "Selected file is not a valid TidyPay backup."
                }
            }
        }
    }

    // --- NEARBY P2P PAIRING, TWO-WAY SYNC & REMOTE RESET ---

    fun startParentNearbyPairing(familyName: String, targetChild: ChildProfile?, existingPeer: PairedDevice? = null) {
        nearbySyncManager.startParentAdvertising(familyName, targetChild, existingPeer)
    }

    fun startChildNearbyDiscovery(deviceLabel: String = "") {
        nearbySyncManager.startChildDiscovery(deviceLabel)
    }

    fun connectToDiscoveredParent(endpointId: String) {
        nearbySyncManager.requestConnectionToParent(endpointId)
    }

    fun acceptNearbyPairing() {
        nearbySyncManager.acceptPendingConnection()
    }

    fun rejectNearbyPairing() {
        nearbySyncManager.rejectPendingConnection()
    }

    fun syncConnectedNearbyPeer() {
        nearbySyncManager.syncNow()
    }

    fun stopNearbySession() {
        nearbySyncManager.stopAll()
    }

    fun setPairedDeviceRemoteResetArmed(peerId: String, armed: Boolean) {
        viewModelScope.launch {
            repository.setPairedDeviceRemoteResetArmed(peerId, armed)
                .onSuccess {
                    _snackbarMessage.value = if (armed) {
                        "Remote Reset armed — child device will reset cleanly on its next sync."
                    } else {
                        "Remote Reset disarmed."
                    }
                }
        }
    }

    fun triggerImmediateRemoteReset(peer: PairedDevice) {
        nearbySyncManager.sendImmediateRemoteReset(peer)
    }

    fun removePairedDevice(peerId: String) {
        viewModelScope.launch {
            repository.removePairedDevice(peerId)
                .onSuccess { _snackbarMessage.value = "Removed paired device from Admin HQ." }
        }
    }

    fun onCloudSignInSuccess() {
        val engine = cloudSyncEngine
        if (engine == null) {
            _snackbarMessage.value = "Cloud Sync is not configured in this build."
            return
        }
        engine.onAuthStateChanged()
        _snackbarMessage.value = "Signed in with Google. Checking your household…"
    }

    fun migrateLocalHouseholdToCloud() {
        val engine = cloudSyncEngine ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = repository.createVaultSnapshot().getOrNull()
            if (snapshot == null) {
                _snackbarMessage.value = "Could not read local family data to migrate."
                return@launch
            }
            engine.createHouseholdAndMigrateLocal(snapshot)
                .onSuccess { householdId ->
                    seedCloudPushBaselineFromCurrentUi(
                        householdId = householdId,
                        role = "parent",
                        linkedChildId = ""
                    )
                    _snackbarMessage.value = "Household created and connected to Cloud Sync."
                }
                .onFailure { e ->
                    _snackbarMessage.value = mapFriendlyCloudSyncError(e, "Could not connect Cloud Sync right now.")
                }
        }
    }

    fun syncCloudNow() {
        val engine = cloudSyncEngine ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = repository.createVaultSnapshot().getOrNull()
            if (snapshot != null) {
                engine.pushLocalSnapshotAsync(snapshot)
                _snackbarMessage.value = "Syncing household with Cloud Sync…"
            }
        }
    }

    fun createCloudInvite(role: String, childId: String, childName: String) {
        val engine = cloudSyncEngine ?: return
        val currentFamilyName = (uiState.value as? UiState.Success)?.data?.settings?.familyName.orEmpty()
        viewModelScope.launch(Dispatchers.IO) {
            engine.createInviteCode(
                role = role,
                linkedChildId = childId,
                linkedChildName = childName,
                householdName = currentFamilyName
            )
                .onSuccess { invite ->
                    _snackbarMessage.value = "Invite QR & share link ready for 15 minutes."
                }
                .onFailure { e ->
                    _snackbarMessage.value = mapFriendlyCloudSyncError(e, "Could not create a Cloud Sync invite.")
                }
        }
    }

    fun enableCloudSyncAndCreateInvite(role: String, childId: String, childName: String) {
        val engine = cloudSyncEngine ?: return
        val session = cloudSessionState.value
        if (session.isLinkedToHousehold) {
            createCloudInvite(role = role, childId = childId, childName = childName)
            return
        }
        val currentFamilyName = (uiState.value as? UiState.Success)?.data?.settings?.familyName.orEmpty()
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = repository.createVaultSnapshot().getOrNull()
            if (snapshot == null) {
                _snackbarMessage.value = "Could not read local family data to enable Cloud Sync."
                return@launch
            }
            engine.createHouseholdAndMigrateLocal(snapshot)
                .onSuccess { householdId ->
                    seedCloudPushBaselineFromCurrentUi(
                        householdId = householdId,
                        role = "parent",
                        linkedChildId = ""
                    )
                    engine.createInviteCode(
                        role = role,
                        linkedChildId = childId,
                        linkedChildName = childName,
                        householdName = currentFamilyName
                    ).onSuccess {
                        _snackbarMessage.value = "Cloud Sync enabled — QR invite ready for 15 minutes."
                    }.onFailure { e ->
                        _snackbarMessage.value = mapFriendlyCloudSyncError(e, "Cloud Sync enabled, but could not create invite.")
                    }
                }
                .onFailure { e ->
                    _snackbarMessage.value = mapFriendlyCloudSyncError(e, "Could not enable Cloud Sync right now.")
                }
        }
    }

    fun revokeCloudInvite(code: String) {
        val engine = cloudSyncEngine ?: return
        viewModelScope.launch(Dispatchers.IO) {
            engine.revokeInviteCode(code)
                .onSuccess { _snackbarMessage.value = "Invite revoked." }
                .onFailure { e ->
                    _snackbarMessage.value = mapFriendlyCloudSyncError(e, "Could not revoke the invite.")
                }
        }
    }

    fun revokeCloudMember(targetUid: String) {
        val engine = cloudSyncEngine ?: return
        viewModelScope.launch(Dispatchers.IO) {
            engine.revokeHouseholdMember(targetUid)
                .onSuccess { _snackbarMessage.value = "Device removed from household." }
                .onFailure { e ->
                    _snackbarMessage.value = mapFriendlyCloudSyncError(e, "Could not remove that device.")
                }
        }
    }

    fun redeemCloudInvite(rawCode: String) {
        val engine = cloudSyncEngine ?: return
        viewModelScope.launch(Dispatchers.IO) {
            engine.redeemInviteCodeAndJoin(rawCode)
                .onSuccess { invite ->
                    proofStore.setCloudDisconnected(false)
                    _isCloudDisconnected.value = false
                    if (invite.role == "child" && invite.linkedChildId.isNotBlank()) {
                        proofStore.setDeviceOwnerChildId(invite.linkedChildId)
                        _deviceOwnerChildId.value = invite.linkedChildId
                        _selectedChildId.value = invite.linkedChildId
                    } else {
                        proofStore.setDeviceOwnerChildId("")
                        _deviceOwnerChildId.value = ""
                        _selectedChildId.value = null
                    }
                    seedCloudPushBaselineFromCurrentUi(
                        householdId = invite.householdId,
                        role = invite.role,
                        linkedChildId = invite.linkedChildId
                    )
                    _snackbarMessage.value = formatCloudJoinMessage(invite)
                }
                .onFailure { e ->
                    _snackbarMessage.value = mapFriendlyCloudSyncError(e, "Could not redeem the invite.")
                }
        }
    }

    fun signOutCloud(credentialManager: CredentialManager) {
        val engine = cloudSyncEngine ?: return
        signOutGoogle(
            credentialManager = credentialManager,
            scope = viewModelScope,
            beforeSignOut = {
                engine.stopListeners()
                engine.clearCachedHousehold()
            },
            onSignOutComplete = {
                _snackbarMessage.value = "Signed out of Cloud Sync. Local data stays on this device."
            }
        )
    }

    override fun onCleared() {
        super.onCleared()
        nearbySyncManager.stopAll()
        cloudSyncEngine?.stopListeners()
    }

    fun buildPayoutShareText(data: TidyPayDashboardData): String {
        val sym = data.settings.currencySymbol
        val scheduleName = data.settings.payoutScheduleEnum.displayName
        val header = if (data.settings.familyName.isNotBlank()) {
            "TidyPay Payout Summary — ${data.settings.familyName} ($scheduleName)"
        } else {
            "TidyPay Payout Summary ($scheduleName)"
        }
        val lines = data.children.map { c ->
            val streak = data.effectiveStreakFor(c)
            val gate = if (data.isCashoutUnlocked(c)) "Cashout Unlocked" else "${c.weekCompletedDays.size}/${data.settings.standardsUnlockDays} days"
            "• ${c.name}: ${formatCurrencyPence(c.balancePence, sym)} ${com.example.TidyTerms.TERM_AVAILABLE_SHORT.lowercase()} | ${formatCurrencyPence(c.savedGoalPence, sym)} vault | ${streak}d streak | $gate"
        }
        return (listOf(header) + lines).joinToString("\n")
    }

    // --- SHARED FAMILY GOAL & AUTOMATIC WEEKLY ALLOWANCE PACKS ---

    fun saveSharedFamilyGoal(
        title: String,
        targetPence: Long,
        active: Boolean,
        currencySymbol: String = "£"
    ) {
        viewModelScope.launch {
            repository.saveSharedFamilyGoal(title, targetPence, active)
                .onSuccess {
                    _snackbarMessage.value = if (active) {
                        "Shared Family Goal \"$title\" (${formatCurrencyPence(targetPence, currencySymbol)}) is now live!"
                    } else {
                        "Shared Family Goal paused."
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not save Shared Family Goal."
                }
        }
    }

    fun contributeToSharedFamilyGoal(
        child: ChildProfile,
        amountPence: Long,
        settings: FamilySettings
    ) {
        if (!canEditChild(child.id)) {
            _snackbarMessage.value = "This device is locked to another child profile."
            return
        }
        viewModelScope.launch {
            repository.contributeToSharedFamilyGoal(child, amountPence, settings)
                .onSuccess { nextTotal ->
                    cloudSyncEngine?.trackLocalChildSpendTransactions(child.id)
                    val sym = settings.currencySymbol
                    val reached = settings.sharedGoalTargetPence > 0L && nextTotal >= settings.sharedGoalTargetPence
                    if (reached) {
                        triggerCelebration("Family Goal Reached: ${settings.sharedGoalTitle}!", isGold = true)
                    }
                    _snackbarMessage.value = if (reached) {
                        "Amazing! ${child.name} chipped in ${formatCurrencyPence(amountPence, sym)} — Family Goal Reached!"
                    } else {
                        "${child.name} chipped in ${formatCurrencyPence(amountPence, sym)} toward ${settings.sharedGoalTitle}!"
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not contribute to Shared Family Goal."
                }
        }
    }

    fun parentBoostSharedFamilyGoal(amountPence: Long, currencySymbol: String = "£") {
        viewModelScope.launch {
            repository.parentBoostSharedFamilyGoal(amountPence)
                .onSuccess {
                    _snackbarMessage.value = "Added ${formatCurrencyPence(amountPence, currencySymbol)} Parent Boost to the Shared Family Goal!"
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not add Parent Boost."
                }
        }
    }

    fun celebrateAndResetSharedFamilyGoal(keepActive: Boolean = false) {
        viewModelScope.launch {
            val sym = (uiState.value as? UiState.Success)?.data?.settings?.currencySymbol ?: "£"
            repository.celebrateAndResetSharedFamilyGoal(keepActive)
                .onSuccess {
                    _snackbarMessage.value = if (keepActive) {
                        "Goal celebrated! Pool reset to ${formatCurrencyPence(0L, sym)} for the next round."
                    } else {
                        "Goal celebrated and archived! Ready for your next family goal."
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not reset Shared Family Goal."
                }
        }
    }

    fun saveAllowancePackSettings(
        enabled: Boolean,
        weeklyAllowancePence: Long,
        requiresStandards: Boolean,
        streakBonusPence: Long,
        currencySymbol: String = "£"
    ) {
        viewModelScope.launch {
            repository.saveAllowancePackSettings(
                enabled = enabled,
                weeklyAllowancePence = weeklyAllowancePence,
                requiresStandards = requiresStandards,
                streakBonusPence = streakBonusPence
            ).onSuccess {
                _snackbarMessage.value = if (enabled) {
                    val gateLabel = if (requiresStandards) "standards-gated" else "automatic"
                    "Weekly Allowance (${formatCurrencyPence(weeklyAllowancePence, currencySymbol)}/wk, $gateLabel) saved!"
                } else {
                    "Automatic Weekly Allowance paused."
                }
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not save allowance pack."
            }
        }
    }

    fun distributeWeeklyAllowanceNow(currencySymbol: String = "£", forceCurrentWeek: Boolean = false) {
        viewModelScope.launch {
            repository.distributeWeeklyAllowanceNow(forceCurrentWeek = forceCurrentWeek)
                .onSuccess { summary ->
                    _snackbarMessage.value = when {
                        summary.alreadyDistributedThisWeek ->
                            "This week's allowance has already been distributed."
                        summary.paidChildCount == 0 ->
                            "No children qualified yet (check daily standards requirement)."
                        summary.skippedChildCount > 0 ->
                            "Paid ${formatCurrencyPence(summary.totalPaidPence, currencySymbol)} to ${summary.paidChildCount} child(ren) (${summary.skippedChildCount} did not meet standards yet)."
                        else ->
                            "Distributed ${formatCurrencyPence(summary.totalPaidPence, currencySymbol)} across ${summary.paidChildCount} child(ren)!"
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not distribute allowance."
                }
        }
    }

    // --- SCREEN-TIME & PRIVILEGE TOKEN BANK ---

    fun adjustChildScreenTime(child: ChildProfile, deltaMinutes: Long, reason: String = "") {
        viewModelScope.launch {
            repository.adjustChildScreenTime(child.id, deltaMinutes, reason)
                .onSuccess { nextMins ->
                    val label = ScreenTimeBankEngine.formatMinutesLabel(kotlin.math.abs(deltaMinutes))
                    _snackbarMessage.value = if (deltaMinutes > 0L) {
                        "Added $label to ${child.name}'s Screen-Time Bank (${ScreenTimeBankEngine.formatMinutesLabel(nextMins)} total)."
                    } else {
                        "Deducted $label from ${child.name}'s Screen-Time Bank (${ScreenTimeBankEngine.formatMinutesLabel(nextMins)} left)."
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not update screen time."
                }
        }
    }

    fun startScreenTimeSession(child: ChildProfile, minutesToUse: Long, label: String) {
        val todayIso = (uiState.value as? UiState.Success)?.data?.todayIsoDate ?: RolloverCalculator.formatIsoDateKey()
        if (child.isAuditBlockedOn(todayIso)) {
            _snackbarMessage.value = "Today's unlock is paused after a failed parent audit. Ask a parent to review in Admin HQ."
            return
        }
        viewModelScope.launch {
            repository.startScreenTimeSession(child.id, minutesToUse, label)
                .onSuccess {
                    cloudSyncEngine?.trackLocalChildSpendTransactions(child.id)
                    _snackbarMessage.value = "Started ${ScreenTimeBankEngine.formatMinutesLabel(minutesToUse)} $label timer for ${child.name}!"
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not start screen-time session."
                }
        }
    }

    fun pauseScreenTimeSession(child: ChildProfile) {
        viewModelScope.launch {
            repository.pauseScreenTimeSession(child.id)
                .onSuccess { _snackbarMessage.value = "Paused ${child.name}'s session." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not pause session." }
        }
    }

    fun resumeScreenTimeSession(child: ChildProfile) {
        viewModelScope.launch {
            repository.resumeScreenTimeSession(child.id)
                .onSuccess { _snackbarMessage.value = "Resumed ${child.name}'s session." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not resume session." }
        }
    }

    fun endScreenTimeSession(child: ChildProfile, refundUnusedMinutes: Boolean = true) {
        viewModelScope.launch {
            repository.endScreenTimeSession(child.id, refundUnusedMinutes)
                .onSuccess { refunded ->
                    _snackbarMessage.value = if (refunded > 0L) {
                        "Session ended — refunded ${ScreenTimeBankEngine.formatMinutesLabel(refunded)} back to ${child.name}'s bank."
                    } else {
                        "${child.name}'s screen-time session finished."
                    }
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not end session." }
        }
    }

    fun completeExpiredScreenTimeSession(child: ChildProfile) {
        val label = child.activeScreenSessionLabel.ifBlank { "Screen Time" }
        viewModelScope.launch {
            repository.endScreenTimeSession(child.id, refundUnusedMinutes = false)
                .onSuccess {
                    TidyPayReminderManager.postReminderNotification(
                        context = appContext,
                        notificationId = 4300 + (child.id.hashCode() and 0xFF),
                        title = "Time's Up: ${child.name}",
                        body = "${child.name}'s $label session has finished!",
                        channelId = TidyPayReminderManager.CHANNEL_ID_APPROVALS
                    )
                    _snackbarMessage.value = "Time's up! ${child.name}'s $label session is complete."
                }
        }
    }

    // --- WISH LIST & SMART SAVINGS PLANNER ---

    fun saveWishItem(
        wishId: String?,
        childId: String,
        title: String,
        targetPence: Long,
        category: WishCategory,
        notes: String,
        priority: Int,
        pickedPhotoUri: Uri?,
        keepExistingPhoto: Boolean
    ) {
        viewModelScope.launch {
            val hasPhotoAfterSave = pickedPhotoUri != null || keepExistingPhoto
            repository.saveWishItem(
                wishId = wishId,
                childId = childId,
                title = title,
                targetPence = targetPence,
                category = category,
                notes = notes,
                priority = priority,
                hasPhoto = hasPhotoAfterSave
            ).onSuccess { savedId ->
                val photoKey = LocalProofStore.wishPhotoKey(savedId)
                if (pickedPhotoUri != null) {
                    val savedFile = proofStore.saveUriProof(photoKey, pickedPhotoUri)
                    if (savedFile == null) {
                        repository.saveWishItem(
                            wishId = savedId,
                            childId = childId,
                            title = title,
                            targetPence = targetPence,
                            category = category,
                            notes = notes,
                            priority = priority,
                            hasPhoto = keepExistingPhoto
                        )
                    } else {
                        notifyProofUpdated()
                    }
                } else if (!keepExistingPhoto && wishId != null) {
                    proofStore.deleteProof(photoKey)
                    notifyProofUpdated()
                }
                _snackbarMessage.value = if (wishId == null) {
                    "Added \"${title.trim()}\" to Wish List!"
                } else {
                    "Updated \"${title.trim()}\"!"
                }
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not save wish item."
            }
        }
    }

    fun promoteWishToSavingsGoal(child: ChildProfile, wish: WishListItem, currencySymbol: String) {
        viewModelScope.launch {
            repository.promoteWishToSavingsGoal(child.id, wish.id)
                .onSuccess {
                    _snackbarMessage.value =
                        "Savings Vault goal set to ${wish.title} (${formatCurrencyPence(wish.targetPence, currencySymbol)})!"
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not update Savings Vault goal."
                }
        }
    }

    fun toggleWishPurchased(wish: WishListItem) {
        viewModelScope.launch {
            val nextState = !wish.purchased
            repository.toggleWishPurchased(wish.id, nextState)
                .onSuccess {
                    _snackbarMessage.value = if (nextState) {
                        "Marked \"${wish.title}\" as achieved!"
                    } else {
                        "Moved \"${wish.title}\" back to your active Wish List."
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not update wish item."
                }
        }
    }

    fun deleteWishItem(wish: WishListItem) {
        viewModelScope.launch {
            repository.deleteWishItem(wish.id)
                .onSuccess {
                    proofStore.deleteProof(LocalProofStore.wishPhotoKey(wish.id))
                    notifyProofUpdated()
                    _snackbarMessage.value = "Removed \"${wish.title}\" from Wish List."
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not delete wish item."
                }
        }
    }

    // --- FAMILY COMFORTS: IRL CARD SPEND, GIFT MONEY, KID PROPOSALS, BULK SIGN-OFF, IOUs & CLONING ---

    fun recordIrlCardSpend(
        child: ChildProfile,
        itemTitle: String,
        amountPence: Long,
        allowAdvanceForShortfall: Boolean,
        weeklyRepayPence: Long,
        settings: FamilySettings,
        spendCategory: SpendCategory = SpendCategory.OTHER,
        fundingSource: com.example.data.IrlSpendFundingSource = com.example.data.IrlSpendFundingSource.AVAILABLE_ONLY
    ) {
        viewModelScope.launch {
            repository.recordIrlCardSpend(
                childId = child.id,
                itemTitle = itemTitle,
                amountPence = amountPence,
                allowAdvanceForShortfall = allowAdvanceForShortfall,
                weeklyRepayPence = weeklyRepayPence,
                settings = settings,
                spendCategory = spendCategory,
                fundingSource = fundingSource
            ).onSuccess { outcome ->
                val sym = settings.currencySymbol
                _snackbarMessage.value = if (outcome.advanceShortfallPence > 0L) {
                    "Logged ${formatCurrencyPence(amountPence, sym)} card purchase for ${child.name} (${formatCurrencyPence(outcome.advanceShortfallPence, sym)} added to IOU)."
                } else {
                    "Deducted ${formatCurrencyPence(outcome.spendDeductedPence, sym)} from ${child.name} (${spendCategory.displayName})."
                }
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not record card purchase."
            }
        }
    }

    fun recordGiftMoney(
        child: ChildProfile,
        giverOrOccasion: String,
        amountPence: Long,
        applyBucketSplit: Boolean,
        settings: FamilySettings
    ) {
        viewModelScope.launch {
            repository.recordGiftMoney(
                childId = child.id,
                giverOrOccasion = giverOrOccasion,
                amountPence = amountPence,
                applyBucketSplit = applyBucketSplit,
                settings = settings
            ).onSuccess {
                triggerCelebration("Gift logged for ${child.name}!")
                _snackbarMessage.value = "Added ${formatCurrencyPence(amountPence, settings.currencySymbol)} ($giverOrOccasion) to ${child.name}'s wallet!"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not record gift money."
            }
        }
    }

    fun submitKidChoreProposal(
        child: ChildProfile,
        title: String,
        suggestedPence: Long,
        description: String,
        screenTimeMinutes: Long,
        settings: FamilySettings
    ) {
        viewModelScope.launch {
            repository.submitKidChoreProposal(
                childId = child.id,
                title = title,
                suggestedPence = suggestedPence,
                description = description,
                screenTimeMinutes = screenTimeMinutes,
                pointsPerPound = settings.pointsPerPound
            ).onSuccess {
                if (cloudSyncEngine?.isPersistedChildRole() != true) {
                    TidyPayReminderManager.postApprovalAlertIfEnabled(
                        context = appContext,
                        childId = child.id,
                        copy = SmartReminderEngine.buildChoreProposalAlert(
                            childName = child.name,
                            choreTitle = title.trim(),
                            suggestedPence = suggestedPence,
                            currencySymbol = settings.currencySymbol
                        )
                    )
                }
                _snackbarMessage.value = "Sent \"${title.trim()}\" to Admin HQ for review!"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not send job suggestion."
            }
        }
    }

    fun reviewKidChoreProposal(
        chore: ChoreJob,
        accept: Boolean,
        finalPence: Long,
        finalScreenTimeMinutes: Long,
        assignOpenToAll: Boolean,
        declineNote: String,
        pointsPerPound: Long
    ) {
        viewModelScope.launch {
            repository.reviewKidChoreProposal(
                choreId = chore.id,
                accept = accept,
                finalPence = finalPence,
                finalScreenTimeMinutes = finalScreenTimeMinutes,
                assignOpenToAll = assignOpenToAll,
                declineNote = declineNote,
                pointsPerPound = pointsPerPound
            ).onSuccess {
                _snackbarMessage.value = if (accept) {
                    "Approved & posted \"${chore.title}\" to Extra Jobs!"
                } else {
                    "Declined \"${chore.title}\" with a note."
                }
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not review proposal."
            }
        }
    }

    fun bulkEveningSignOff(
        childIds: Set<String>,
        periodFilter: StandardPeriod?,
        approvePendingChores: Boolean,
        settings: FamilySettings
    ) {
        viewModelScope.launch {
            repository.bulkEveningSignOff(
                childIds = childIds,
                periodFilter = periodFilter,
                approvePendingChores = approvePendingChores,
                todayDayCode = todayDayCode,
                settings = settings
            ).onSuccess { summary ->
                if (summary.standardsSignedOff == 0 && summary.choresApproved == 0) {
                    _snackbarMessage.value = "Nothing left to sign off for those selections."
                } else {
                    if (summary.totalAwardedPence > 0L) {
                        triggerCelebration("Evening Sign-Off Complete!")
                    }
                    val parts = buildList {
                        if (summary.standardsSignedOff > 0) add("${summary.standardsSignedOff} ${com.example.TidyTerms.TERM_DAILY_STANDARD_LOWER}(s)")
                        if (summary.choresApproved > 0) add("${summary.choresApproved} chore(s)")
                    }.joinToString(" & ")
                    _snackbarMessage.value = "Signed off $parts across ${summary.childrenUpdated} child(ren)!"
                }
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Bulk sign-off failed."
            }
        }
    }

    fun issueAdvanceIou(
        child: ChildProfile,
        title: String,
        amountPence: Long,
        weeklyRepayPence: Long,
        creditToWallet: Boolean,
        settings: FamilySettings
    ) {
        viewModelScope.launch {
            repository.issueAdvanceIou(
                childId = child.id,
                title = title,
                amountPence = amountPence,
                weeklyRepayPence = weeklyRepayPence,
                creditToWallet = creditToWallet,
                pointsPerPound = settings.pointsPerPound
            ).onSuccess {
                _snackbarMessage.value = "Recorded ${formatCurrencyPence(amountPence, settings.currencySymbol)} advance IOU for ${child.name}."
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not issue advance IOU."
            }
        }
    }

    fun forgiveOrReduceAdvanceIou(child: ChildProfile, reduceByPence: Long, currencySymbol: String) {
        viewModelScope.launch {
            repository.forgiveOrReduceAdvanceIou(child.id, reduceByPence)
                .onSuccess { cleared ->
                    _snackbarMessage.value = "Reduced ${child.name}'s IOU by ${formatCurrencyPence(cleared, currencySymbol)}."
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not adjust IOU."
                }
        }
    }

    fun setChildAllowancePause(child: ChildProfile, paused: Boolean, reason: String) {
        viewModelScope.launch {
            repository.setChildAllowancePause(child.id, paused, reason)
                .onSuccess {
                    _snackbarMessage.value = if (paused) {
                        "Paused weekly allowance for ${child.name}."
                    } else {
                        "Resumed weekly allowance for ${child.name}."
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not update allowance pause."
                }
        }
    }

    fun setChildSickFreeze(child: ChildProfile, days: Int) {
        viewModelScope.launch {
            val todayDayCode = TidyPayEconomics.computeTodayDayCode()
            repository.setChildSickFreeze(child.id, days, todayDayCode)
                .onSuccess { updated ->
                    _snackbarMessage.value = if (days <= 0) {
                        "Cleared Sick Day streak freeze for ${child.name}."
                    } else {
                        val untilLabel = CareAndGrowthEngine.formatShortIsoDate(updated.sickFreezeUntilIsoDate)
                        "${child.name}'s streak is frozen until $untilLabel."
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not update Sick Day freeze."
                }
        }
    }

    fun setChildGroundedMode(
        child: ChildProfile,
        untilEpochMs: Long,
        reason: String,
        lockRewards: Boolean,
        lockScreenTime: Boolean,
        pauseAllowance: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.setChildGroundedMode(
                childId = child.id,
                untilEpochMs = untilEpochMs,
                reason = reason,
                lockRewards = lockRewards,
                lockScreenTime = lockScreenTime,
                pauseAllowance = pauseAllowance
            ).onSuccess { updated ->
                _snackbarMessage.value = if (updated.isGroundedActive()) {
                    val liftText = CareAndGrowthEngine.formatGroundedLiftLabel(updated.groundedUntilEpochMs)
                    "Grounded Mode active for ${child.name} ($liftText)."
                } else {
                    "Lifted Grounded Mode for ${child.name}."
                }
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not update Grounded Mode."
            }
        }
    }

    fun setChildCustomWeeklyAllowance(child: ChildProfile, customPenceOrInherit: Long, currencySymbol: String) {
        viewModelScope.launch {
            repository.setChildCustomWeeklyAllowance(child.id, customPenceOrInherit)
                .onSuccess {
                    _snackbarMessage.value = if (customPenceOrInherit < 0L) {
                        "${child.name} now uses the household default allowance."
                    } else {
                        "${child.name}'s weekly allowance set to ${formatCurrencyPence(customPenceOrInherit, currencySymbol)}."
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not update custom allowance."
                }
        }
    }

    fun copyStandardToSiblings(
        title: String,
        description: String,
        period: StandardPeriod,
        steps: List<String>,
        schoolOnly: Boolean,
        sharedTeam: Boolean,
        rewardPence: Long,
        sortOrder: Long,
        targetChildIds: List<String>,
        activeDaysMask: Int = WeekdayScheduleMask.ALL_DAYS
    ) {
        viewModelScope.launch {
            repository.copyStandardToSiblings(
                title = title,
                description = description,
                period = period,
                steps = steps,
                schoolOnly = schoolOnly,
                sharedTeam = sharedTeam,
                rewardPence = rewardPence,
                sortOrder = sortOrder,
                targetChildIds = targetChildIds,
                activeDaysMask = activeDaysMask
            ).onSuccess { count ->
                _snackbarMessage.value = if (count > 0) {
                    "Copied \"$title\" to $count sibling(s)!"
                } else {
                    "Selected siblings already had \"$title\"."
                }
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not copy standard."
            }
        }
    }

    fun copyAllStandardsBetweenChildren(sourceChild: ChildProfile, targetChild: ChildProfile) {
        viewModelScope.launch {
            repository.copyAllStandardsBetweenChildren(sourceChild.id, targetChild.id)
                .onSuccess { count ->
                    _snackbarMessage.value = if (count > 0) {
                        "Copied $count ${com.example.TidyTerms.TERM_DAILY_STANDARD_LOWER}(s) from ${sourceChild.name} to ${targetChild.name}!"
                    } else {
                        "${targetChild.name} already has all of ${sourceChild.name}'s ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER}."
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not copy ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER}."
                }
        }
    }

    fun duplicateChoreToSiblings(chore: ChoreJob, targetChildIds: List<String>) {
        viewModelScope.launch {
            repository.duplicateChoreToSiblings(chore.id, targetChildIds)
                .onSuccess { count ->
                    if (count > 0) {
                        _snackbarMessage.value = "Created $count sibling copy/copies of \"${chore.title}\"!"
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not duplicate chore."
                }
        }
    }

    // --- V1.1 WAVE 1: CHILD PERK PROPOSALS ---

    fun submitKidPerkProposal(
        child: ChildProfile,
        title: String,
        category: RewardCategory,
        suggestedCostPence: Long = 200L,
        note: String = ""
    ) {
        viewModelScope.launch {
            repository.submitKidPerkProposal(
                child = child,
                title = title,
                category = category,
                suggestedCostPence = suggestedCostPence,
                note = note
            ).onSuccess {
                _snackbarMessage.value = "Sent \"$title\" to your parent for review!"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not send ${com.example.TidyTerms.TERM_REWARD_LOWER} idea."
            }
        }
    }

    fun approvePerkProposal(
        proposalId: String,
        finalTitle: String,
        finalCostPence: Long,
        finalCategory: RewardCategory,
        pointsPerPound: Long
    ) {
        viewModelScope.launch {
            repository.approvePerkProposal(
                proposalId = proposalId,
                finalTitle = finalTitle,
                finalCostPence = finalCostPence,
                finalCategory = finalCategory,
                pointsPerPound = pointsPerPound
            ).onSuccess {
                _snackbarMessage.value = "Added \"$finalTitle\" to the Family Shop!"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not approve ${com.example.TidyTerms.TERM_REWARD_LOWER} suggestion."
            }
        }
    }

    fun dismissPerkProposal(proposalId: String) {
        viewModelScope.launch {
            repository.dismissPerkProposal(proposalId)
                .onSuccess { _snackbarMessage.value = "${com.example.TidyTerms.TERM_REWARD} suggestion dismissed." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not dismiss ${com.example.TidyTerms.TERM_REWARD_LOWER} suggestion." }
        }
    }

    // --- V1.1 WAVE 1: GATED PLAY STORE IN-APP REVIEW ---

    fun isEligibleForPlayReview(
        data: TidyPayDashboardData,
        isAdminHqContext: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = InAppReviewPolicy.isEligible(
        completedPaydaysCount = data.settings.completedPaydaysCount,
        sessionHadDisputeOrUndo = _sessionHadDisputeOrUndo.value,
        lastReviewPromptEpochMs = data.settings.lastReviewPromptEpochMs,
        isAdminHqContext = isAdminHqContext,
        nowMs = nowMs
    )

    fun markPlayReviewPrompted(nowMs: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            repository.recordReviewPromptShown(nowMs)
        }
    }

    // --- V1.1 WAVE 2: OPT-IN SCHEDULED AUTO-PAYDAY & 1-TAP UNDO ---

    fun saveAutoPaydaySettings(
        enabled: Boolean,
        dayOfWeek: Int,
        hour: Int
    ) {
        viewModelScope.launch {
            repository.saveAutoPaydaySettings(enabled, dayOfWeek, hour)
                .onSuccess {
                    AutoPaydayScheduler.syncSchedule(
                        context = appContext,
                        enabled = enabled,
                        dayOfWeek = dayOfWeek,
                        hour = hour
                    )
                    _snackbarMessage.value = if (enabled) {
                        "Auto-Payday armed for ${AutoPaydayScheduleHelper.formatSchedule(dayOfWeek, hour)}."
                    } else {
                        "Auto-Payday turned off."
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not save Auto-Payday schedule."
                }
        }
    }

    fun undoLastAutoPaydayBatch() {
        _sessionHadDisputeOrUndo.value = true
        viewModelScope.launch {
            repository.undoLastAutoPaydayBatch()
                .onSuccess { undone ->
                    _snackbarMessage.value = if (undone != null) {
                        "Auto-Payday reversed for ${undone.paidChildren.size} child(ren)."
                    } else {
                        "No recent Auto-Payday to undo."
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not undo Auto-Payday."
                }
        }
    }

    fun dismissAutoPaydayBanner() {
        viewModelScope.launch {
            repository.dismissAutoPaydayBanner()
        }
    }
}
