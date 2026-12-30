package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.ZoomIn
import com.example.data.AuditStatus
import com.example.data.RepositoryAuditOverrideAction
import com.example.ui.components.AdminOverrideDialog
import com.example.ui.components.AuditEvidenceUiModel
import com.example.ui.components.AuditEvidenceViewerDialog
import com.example.ui.components.AuditFailedPill
import com.example.ui.components.AuditOverrideAction
import com.example.ui.components.ParentAuditLogDialog
import com.example.ui.components.PhotoRequiredPill
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected as selectedSemantic
import androidx.compose.ui.semantics.semantics
import com.example.R
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppealStatus
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.ChoreCategory
import com.example.data.ChoreJob
import com.example.data.ChoreRewardType
import com.example.data.ChoreScheduleType
import com.example.data.ChoreStatus
import com.example.data.ChoreTemplate
import com.example.data.DailyStandard
import com.example.data.IssueLogItem
import com.example.data.LocalProofStore
import com.example.data.NearbyUiState
import com.example.data.PairedDevice
import com.example.data.PayoutSchedule
import com.example.data.RewardCategory
import com.example.data.RewardItem
import com.example.data.RewardTemplate
import com.example.data.ScreenTimeBankEngine
import com.example.data.SpotCheckItem
import com.example.data.StandardPeriod
import com.example.data.TidyPayEconomics
import com.example.data.WalletTransaction
import com.example.data.formatCurrencyPence
import com.example.data.formatDueDate
import com.example.data.formatSignedCurrencyPence
import com.example.ui.BehaviorUndoRecord
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.ChildAvatarCircle
import com.example.ui.components.LocalProofImage
import com.example.ui.components.ParentScreenTimeBankCard
import com.example.data.PaydayMethod
import com.example.ui.components.BulkEveningSignOffSheet
import com.example.ui.components.CopyRoutineFromSiblingDialog
import com.example.ui.components.HomeScreenWidgetsCard
import com.example.data.AutoPaydayScheduleHelper
import com.example.data.PerkProposal
import com.example.data.SpendCategory
import com.example.ui.components.ApprovePerkProposalSheet
import com.example.ui.components.IrlCardSpendAndGiftDialog
import com.example.ui.components.PaydayCeremonyDialog
import com.example.ui.components.PrintAndPdfCenterCard
import com.example.ui.components.ReviewChoreProposalDialog
import com.example.ui.components.SiblingFairnessCard
import com.example.ui.components.CollapsibleSettingsHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyCard
import com.example.ui.components.TidyChipRow
import com.example.ui.components.TidyEmptyStateCard
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidyGroupedCard
import com.example.ui.components.TidyGroupedDivider
import com.example.ui.components.TidySectionHeader
import com.example.ui.components.TidySheetDialog
import com.example.ui.components.TidyTabularDivider
import com.example.ui.components.TidyTextField
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.runtime.CompositionLocalProvider
import com.example.ui.components.AdminTourStep
import com.example.ui.components.LocalSpotlightTourAnchorRegistry
import com.example.ui.components.SpotlightTourAnchorRegistry
import com.example.ui.components.SpotlightTourOverlay
import com.example.ui.components.spotlightTourAnchor
import com.example.ui.components.TidyTokens
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.components.tidyHorizontalEdgeFade
import com.example.ui.components.tidyPressScale
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyBonusGold
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardTranslucent
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyHairline
import com.example.ui.theme.TidyNavIndicator
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPillNeutral
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.data.CareAndGrowthEngine
import com.example.ui.components.ParentInsightsCareAndGrowthCard
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ParentModeScreen(
    data: TidyPayDashboardData,
    deviceOwnerChildId: String,
    lastBehaviorUndo: BehaviorUndoRecord?,
    proofStore: LocalProofStore,
    proofVersion: Int,
    proofStorageBytes: Long,
    onExitParentMode: () -> Unit,
    onApproveChore: (ChoreJob, ChildProfile, Boolean, Boolean) -> Unit,
    onSendBackChore: (ChoreJob, String) -> Unit,
    onUnlockChoreCooldown: (String) -> Unit,
    onReleaseChore: (ChoreJob) -> Unit,
    onResolveRedemption: (WalletTransaction, ChildProfile?, Boolean) -> Unit,
    onSaveChore: (String?, String, String, ChoreCategory, Long, Long, ChoreRewardType, Long, String, ChoreScheduleType, Long, String, List<String>, Long) -> Unit,
    onDeleteChore: (String) -> Unit,
    onSaveStandard: (String?, String, String, String, StandardPeriod, List<String>, Boolean, Boolean, Long, Long) -> Unit,
    onDeleteStandard: (String) -> Unit,
    onVerifyOrFlagStandard: (DailyStandard, Boolean, Boolean, String) -> Unit,
    onToggleChildExcused: (ChildProfile) -> Unit,
    onSaveReward: (String?, String, String, RewardCategory, Long, String) -> Unit,
    onDeleteReward: (String) -> Unit,
    onAddChild: (String, String, String, Long, ChildAgeMode) -> Unit,
    onUpdateChildProfile: (ChildProfile, String, String, String, Long, ChildAgeMode) -> Unit,
    onDeleteChild: (ChildProfile) -> Unit,
    onRequestSpotCheck: (ChildProfile, String, String) -> Unit,
    onReviewSpotCheck: (SpotCheckItem, Boolean, String) -> Unit,
    onCancelSpotCheck: (String) -> Unit,
    onLogIssue: (ChildProfile, String, String, Long) -> Unit,
    onResolveIssueAppeal: (IssueLogItem, ChildProfile?, Boolean) -> Unit,
    onApplyBehaviorAdjustment: (ChildProfile, String, Long) -> Unit,
    onUndoLastBehavior: () -> Unit,
    onAddBehaviorPreset: (String, Long, Boolean) -> Unit,
    onDeleteBehaviorPreset: (String) -> Unit,
    onPaydayPayoutChild: (ChildProfile) -> Unit,
    onSharePayoutSummary: () -> Unit,
    onSetDeviceOwnerChild: (String) -> Unit,
    onUpdateHouseholdConfig: (Long, Long, PayoutSchedule, Long) -> Unit,
    onUpdateHouseholdProfile: ((String, String) -> Unit)? = null,
    onUpdatePin: (String) -> Unit,
    onUpdateMoneyRules: (Int, Int, Int, Int, Int) -> Unit = { _, _, _, _, _ -> },
    onToggleBiometricUnlock: (Boolean) -> Unit = {},
    onRegenerateRecoveryCode: () -> Unit = {},
    onSaveReminders: (Boolean, Long, Long, Boolean) -> Unit = { _, _, _, _ -> },
    onRunDailyResetNow: () -> Unit = {},
    onClearProofPhotos: () -> Unit = {},
    onResetAllFamilyData: () -> Unit = {},
    resetHouseholdUiState: com.example.data.cloud.ResetHouseholdUiState = com.example.data.cloud.ResetHouseholdUiState.Idle,
    onClearResetHouseholdError: () -> Unit = {},
    onResetHouseholdWithOptions: (androidx.credentials.CredentialManager, Boolean, () -> Unit) -> Unit = { _, _, onDone ->
        onDone()
        onResetAllFamilyData()
    },
    onShowMessage: (String) -> Unit = {},
    // Data & Privacy (Opt-in Google Drive + Local Vault Export/Import)
    driveBackupBusy: Boolean = false,
    onToggleCloudBackup: (Boolean) -> Unit = {},
    onToggleCloudAutoSync: (Boolean) -> Unit = {},
    onBackupToDriveNow: () -> Unit = {},
    onRestoreFromDrive: () -> Unit = {},
    onExportLocalVault: () -> Unit = {},
    onImportLocalVault: () -> Unit = {},
    // Cloud Firestore Real-Time Household Sync (optional, Google Sign-In)
    cloudSession: com.example.data.cloud.CloudSessionState = com.example.data.cloud.CloudSessionState(),
    onCloudSignInSuccess: () -> Unit = {},
    onCloudSignInError: (String) -> Unit = {},
    onMigrateLocalToCloud: () -> Unit = {},
    onSyncCloudNow: () -> Unit = {},
    onCreateCloudInvite: (role: String, childId: String, childName: String) -> Unit = { _, _, _ -> },
    onRevokeCloudInvite: (code: String) -> Unit = {},
    onRevokeCloudMember: ((uid: String) -> Unit)? = null,
    onJoinCloudWithCode: (code: String) -> Unit = {},
    onSignOutCloud: (androidx.credentials.CredentialManager) -> Unit = {},
    // School Calendar & INSET Days
    onSelectSchoolCalendarRegion: (String) -> Unit = {},
    onAddCustomInsetDate: (String) -> Unit = {},
    onRemoveCustomInsetDate: (String) -> Unit = {},
    // Nearby P2P Pairing & Remote Reset Governance
    nearbyState: NearbyUiState = NearbyUiState(),
    onStartParentNearbyPairing: (ChildProfile?, PairedDevice?) -> Unit = { _, _ -> },
    onAcceptNearbyPairing: () -> Unit = {},
    onRejectNearbyPairing: () -> Unit = {},
    onSyncConnectedPeer: () -> Unit = {},
    onStopNearbySession: () -> Unit = {},
    onToggleRemoteResetArmed: (String, Boolean) -> Unit = { _, _ -> },
    onTriggerImmediateRemoteReset: (PairedDevice) -> Unit = {},
    onRemovePairedDevice: (String) -> Unit = {},
    // Parent Insights & Starter Template Packs
    onShareWeeklyReport: (String?) -> Unit = {},
    onImportChoreTemplates: (List<ChoreTemplate>) -> Unit = {},
    onImportRewardTemplates: (List<RewardTemplate>) -> Unit = {},
    // Shared Family Goal & Automatic Weekly Allowance Packs
    onSaveSharedFamilyGoal: (String, Long, Boolean) -> Unit = { _, _, _ -> },
    onParentBoostSharedGoal: (Long) -> Unit = {},
    onCelebrateResetSharedGoal: (Boolean) -> Unit = {},
    onSaveAllowancePack: (Boolean, Long, Boolean, Long) -> Unit = { _, _, _, _ -> },
    onDistributeAllowanceNow: () -> Unit = {},
    // Chore Auto-Rotation & Sibling Fairness Scheduler
    onSaveChoreWithRotation: ((String?, String, String, ChoreCategory, Long, Long, ChoreRewardType, Long, String, ChoreScheduleType, Long, String, List<String>, Long, List<String>) -> Unit)? = null,
    onRotateChoreTurn: (String) -> Unit = {},
    onRotateAllChores: () -> Unit = {},
    onAutoBalanceChores: () -> Unit = {},
    // Smart Reminders & Approval Notifications
    onSaveSmartReminders: ((Boolean, Long, Long, Boolean, Boolean, Boolean, Boolean, Long, Long, List<String>) -> Unit)? = null,
    onSendTestReminder: () -> Unit = {},
    // Screen-Time & Privilege Token Bank
    onAdjustChildScreenTime: (ChildProfile, Long) -> Unit = { _, _ -> },
    onStartScreenTimeSession: (ChildProfile, Long, String) -> Unit = { _, _, _ -> },
    onPauseScreenTimeSession: (ChildProfile) -> Unit = {},
    onResumeScreenTimeSession: (ChildProfile) -> Unit = {},
    onEndScreenTimeSession: (ChildProfile, Boolean) -> Unit = { _, _ -> },
    onCompleteExpiredScreenSession: (ChildProfile) -> Unit = {},
    onSaveChoreWithScreenTime: ((String?, String, String, ChoreCategory, Long, Long, ChoreRewardType, Long, String, ChoreScheduleType, Long, String, List<String>, Long, List<String>, Long) -> Unit)? = null,
    onSaveRewardWithScreenTime: ((String?, String, String, RewardCategory, Long, String, Long) -> Unit)? = null,
    // Printable Chore Charts & Monthly PDF Statements
    onPrintChoreChart: (String?) -> Unit = {},
    onSaveChoreChartPdf: (String?) -> Unit = {},
    onShareChoreChartPdf: (String?) -> Unit = {},
    onPrintMonthlyStatement: (String?, Int) -> Unit = { _, _ -> },
    onSaveMonthlyStatementPdf: (String?, Int) -> Unit = { _, _ -> },
    onShareMonthlyStatementPdf: (String?, Int) -> Unit = { _, _ -> },
    // Android Home Screen Widgets
    preferredWidgetChildId: String? = null,
    onSelectWidgetChild: (String?) -> Unit = {},
    onPinKidWidget: () -> Unit = {},
    onPinParentWidget: () -> Unit = {},
    // Interactive Payday Ceremony & Cash Helper
    onSettlePaydayBatch: (Set<String>, PaydayMethod, String, () -> Unit) -> Unit = { _, _, _, onDone -> onDone() },
    onSharePaydayReceipt: (String) -> Unit = {},
    // Family Comforts & Ergonomics
    deepLinkInboxTick: Int = 0,
    onOpenFairSpinner: () -> Unit = {},
    onRecordIrlCardSpend: (ChildProfile, String, Long, Boolean, Long) -> Unit = { _, _, _, _, _ -> },
    onRecordGiftMoney: (ChildProfile, String, Long, Boolean) -> Unit = { _, _, _, _ -> },
    onReviewKidChoreProposal: (ChoreJob, Boolean, Long, Long, Boolean, String) -> Unit = { _, _, _, _, _, _ -> },
    onBulkEveningSignOff: (Set<String>, StandardPeriod?, Boolean) -> Unit = { _, _, _ -> },
    onIssueAdvanceIou: (ChildProfile, String, Long, Long, Boolean) -> Unit = { _, _, _, _, _ -> },
    onForgiveOrReduceAdvanceIou: (ChildProfile, Long) -> Unit = { _, _ -> },
    onSetChildAllowancePause: (ChildProfile, Boolean, String) -> Unit = { _, _, _ -> },
    onCopyStandardToSiblings: (String, String, StandardPeriod, List<String>, Boolean, Boolean, Long, Long, List<String>) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onCopyAllStandardsBetweenChildren: (ChildProfile, ChildProfile) -> Unit = { _, _ -> },
    onDuplicateChoreToSiblings: (ChoreJob, List<String>) -> Unit = { _, _ -> },
    // v1.1 Wave 1 & Wave 2 callbacks
    onSaveChoreWithSchedule: ((String?, String, String, ChoreCategory, Long, Long, ChoreRewardType, Long, String, ChoreScheduleType, Long, String, List<String>, Long, List<String>, Long, Int) -> Unit)? = null,
    onSaveStandardWithSchedule: ((String?, String, String, String, StandardPeriod, List<String>, Boolean, Boolean, Long, Long, Int) -> Unit)? = null,
    onCopyStandardToSiblingsWithSchedule: ((String, String, StandardPeriod, List<String>, Boolean, Boolean, Long, Long, List<String>, Int) -> Unit)? = null,
    onRecordIrlCardSpendWithCategory: ((ChildProfile, String, Long, Boolean, Long, SpendCategory) -> Unit)? = null,
    onRecordIrlCardSpendWithSource: ((ChildProfile, String, Long, Boolean, Long, SpendCategory, com.example.data.IrlSpendFundingSource) -> Unit)? = null,
    onPartialPaydayPayoutChild: ((ChildProfile, Long) -> Unit)? = null,
    onApprovePerkProposal: (String, String, Long, RewardCategory) -> Unit = { _, _, _, _ -> },
    onDismissPerkProposal: (String) -> Unit = {},
    onSaveAutoPayday: (Boolean, Int, Int) -> Unit = { _, _, _ -> },
    onUndoLastAutoPayday: () -> Unit = {},
    onDismissAutoPaydayBanner: () -> Unit = {},
    onAddChildWithPhoto: ((String, String, String, Long, ChildAgeMode, android.graphics.Bitmap?, android.net.Uri?) -> Unit)? = null,
    onAvatarUpdated: () -> Unit = {},
    // v1.2 Care & Boundaries + Per-Child Weekly Allowance callbacks
    onSetChildSickFreeze: (ChildProfile, Int) -> Unit = { _, _ -> },
    onSetChildGroundedMode: (ChildProfile, Long, String, Boolean, Boolean) -> Unit = { _, _, _, _, _ -> },
    onSetChildCustomWeeklyAllowance: (ChildProfile, Long) -> Unit = { _, _ -> },
    onSaveChildWithSchedule: ((ChildProfile?, String, String, String, Long, ChildAgeMode, android.graphics.Bitmap?, android.net.Uri?, Int, Int, Int) -> Unit)? = null,
    onReplayHomeTour: () -> Unit = {},
    hasPendingSetupRecoveryCode: Boolean = false,
    onViewPendingRecoveryCode: () -> Unit = {},
    showAdminTour: Boolean = false,
    adminTourStepIndex: Int = 0,
    onAdminTourStepChange: (Int) -> Unit = {},
    onSkipAdminTour: () -> Unit = {},
    onCompleteAdminTour: () -> Unit = {},
    onReplayAdminTour: () -> Unit = {},
    showPairingNextStepCard: Boolean = false,
    onDismissPairingNextStepCard: () -> Unit = {},
    onViewAsChild: (ChildProfile) -> Unit = { onExitParentMode() },
    onEnableCloudAndCreateInvite: (role: String, childId: String, childName: String) -> Unit = onCreateCloudInvite,
    onSaveChoreWithPhotoProof: ((String?, String, String, ChoreCategory, Long, Long, ChoreRewardType, Long, String, ChoreScheduleType, Long, String, List<String>, Long, List<String>, Long, Int, Boolean) -> Unit)? = null,
    onSaveStandardWithPhotoProof: ((String?, String, String, String, StandardPeriod, List<String>, Boolean, Boolean, Long, Long, Int, Boolean) -> Unit)? = null,
    onLogStandardAuditFailure: (DailyStandard, String, String, String, Long, Long) -> Unit = { _, _, _, _, _, _ -> },
    onLogChoreAuditFailure: (ChoreJob, String, String, String, Long, Long) -> Unit = { _, _, _, _, _, _ -> },
    onOverrideAuditFailure: (String, String, RepositoryAuditOverrideAction, Long, Long, String) -> Unit = { _, _, _, _, _, _ -> }
) {
    BackHandler { onExitParentMode() }

    val currency = data.settings.currencySymbol
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0=Today, 1=Family, 2=House, 3=Insights
    var selectedHouseSegment by rememberSaveable { mutableIntStateOf(0) } // 0=Standards, 1=Chores, 2=Rewards
    LaunchedEffect(deepLinkInboxTick) {
        if (deepLinkInboxTick > 0) {
            selectedTab = 0
        }
    }
    var showHouseholdSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var householdSettingsCategoryName by rememberSaveable { mutableStateOf(HouseholdSettingsCategory.ESSENTIALS.name) }
    val householdSettingsInitialCategory = runCatching {
        HouseholdSettingsCategory.valueOf(householdSettingsCategoryName)
    }.getOrDefault(HouseholdSettingsCategory.ESSENTIALS)
    var autoOpenInviteChildId by remember { mutableStateOf<String?>(null) }
    var showDeviceLockdownSheet by remember { mutableStateOf(false) }
    var showParentFeedbackSheet by remember { mutableStateOf(false) }
    var zoomedProofEntry by remember { mutableStateOf<Pair<String, java.io.File>?>(null) }
    var showPaydayCeremonyDialog by remember { mutableStateOf(false) }
    var showBulkEveningSignOff by remember { mutableStateOf(false) }
    var confirmingDeleteTarget by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }
    var confirmingPaydayChild by remember { mutableStateOf<ChildProfile?>(null) }
    var showIrlOrGiftDialogMode by remember { mutableStateOf<Int?>(null) } // null=hidden, 0=card spend, 1=gift
    var reviewingProposal by remember { mutableStateOf<ChoreJob?>(null) }
    var approvingPerkProposal by remember { mutableStateOf<PerkProposal?>(null) }
    var showCopyRoutineDialog by remember { mutableStateOf(false) }
    var choreSearchQuery by remember { mutableStateOf("") }
    var choreStatusFilter by remember { mutableStateOf("ALL") } // ALL, AVAILABLE, ACTIVE, COOLDOWN

    var editingChore by remember { mutableStateOf<ChoreJob?>(null) }
    var showCreateChore by remember { mutableStateOf(false) }
    var editingStandard by remember { mutableStateOf<DailyStandard?>(null) }
    var showCreateStandard by remember { mutableStateOf(false) }
    var editingReward by remember { mutableStateOf<RewardItem?>(null) }
    var showCreateReward by remember { mutableStateOf(false) }
    var editingChild by remember { mutableStateOf<ChildProfile?>(null) }
    var showAddChild by remember { mutableStateOf(false) }
    var auditingChildId by rememberSaveable { mutableStateOf<String?>(null) }
    var showLogIssueDialog by remember { mutableStateOf(false) }
    var showSpotCheckDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var sendingBackChore by remember { mutableStateOf<ChoreJob?>(null) }
    var sendingBackSpot by remember { mutableStateOf<SpotCheckItem?>(null) }
    var showNearbyPairingSheet by remember { mutableStateOf(false) }
    var nearbyTargetPeer by remember { mutableStateOf<PairedDevice?>(null) }
    var insightsChildFilterId by rememberSaveable { mutableStateOf<String?>(null) }
    var templatePackSheetMode by remember { mutableStateOf<TemplatePackMode?>(null) }
    var auditingStandardTarget by remember { mutableStateOf<DailyStandard?>(null) }
    var auditingChoreTarget by remember { mutableStateOf<ChoreJob?>(null) }
    var inspectingAuditEvidence by remember { mutableStateOf<AuditEvidenceUiModel?>(null) }
    var overridingAuditTarget by remember { mutableStateOf<AuditEvidenceUiModel?>(null) }

    var behaviorTargetChildId by remember(data.children) { mutableStateOf(data.children.firstOrNull()?.id ?: "") }
    var customBehaviorLabel by remember { mutableStateOf("") }
    var customBehaviorPounds by remember { mutableStateOf("0.50") }

    // Pre-group standards by child so child names are shown once per group instead of repeated on every row
    val groupedStandards = remember(data.children, data.standards) {
        data.children.mapNotNull { child ->
            val list = data.standards.filter { it.childId == child.id }
            if (list.isEmpty()) null else child to list
        }
    }

    val hasAnyPendingInbox = data.openOrAppealedIssues.isNotEmpty() ||
        data.openSpotChecks.isNotEmpty() ||
        data.pendingApprovalChores.isNotEmpty() ||
        data.pendingKidProposals.isNotEmpty() ||
        data.pendingPerkProposals.isNotEmpty() ||
        data.pendingFulfillmentRedemptions.isNotEmpty() ||
        data.standardsAwaitingSignOff.isNotEmpty() ||
        data.failedAuditStandards.isNotEmpty() ||
        data.failedAuditChores.isNotEmpty() ||
        data.lastActiveAutoPaydayBatch != null

    val isLargeFont = LocalDensity.current.fontScale >= 1.25f
    val isExtraLargeFont = LocalDensity.current.fontScale >= 1.45f
    val adminTourRegistry = remember { SpotlightTourAnchorRegistry() }
    val adminTourSteps = remember { AdminTourStep.entries }
    val adminSpotlightSteps = remember { adminTourSteps.map { it.toSpotlightStep() } }

    LaunchedEffect(showAdminTour, adminTourStepIndex) {
        if (showAdminTour) {
            val step = adminTourSteps.getOrNull(adminTourStepIndex.coerceIn(0, adminTourSteps.lastIndex))
            val targetTabId = step?.tabIdToSelect
            if (targetTabId != null) {
                selectedTab = targetTabId
            }
        }
    }

    CompositionLocalProvider(LocalSpotlightTourAnchorRegistry provides adminTourRegistry) {
    val density = LocalDensity.current
    val containerWidthDp = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    val useNavigationRail = containerWidthDp >= 600.dp
    val adminNavDestinations = listOf(
        Triple(0, "Today", "parent_tab_inbox"),
        Triple(1, "Family", "parent_tab_family"),
        Triple(2, "House", "parent_tab_house"),
        Triple(3, "Insights", "parent_tab_insights")
    )
    val activeTabLabel = adminNavDestinations.firstOrNull { it.first == selectedTab }?.second ?: "Today"
    val renderNavIcon: @Composable (Int, Boolean) -> Unit = { tabId, isSelected ->
        val badgeCount = if (tabId == 0) data.pendingNotificationCount else 0
        val iconVec = when (tabId) {
            0 -> Icons.Rounded.Inbox
            1 -> Icons.Rounded.Groups
            2 -> Icons.Rounded.HomeWork
            else -> Icons.Rounded.Insights
        }
        val iconLabel = adminNavDestinations.firstOrNull { it.first == tabId }?.second.orEmpty()
        if (badgeCount > 0) {
            BadgedBox(
                badge = {
                    Badge(
                        containerColor = if (isSelected) TidyPrimaryText else StatusAmberContainer,
                        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else StatusAmberText,
                        modifier = Modifier.testTag("admin_inbox_tab_badge")
                    ) {
                        Text(
                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            ) {
                Icon(iconVec, contentDescription = iconLabel, modifier = Modifier.size(22.dp))
            }
        } else {
            Icon(iconVec, contentDescription = iconLabel, modifier = Modifier.size(22.dp))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TidyCanvas)
    ) {
        // 1. Lean Standalone Top App Bar: Title + Subtitle + Lock + Settings + Overflow
        Surface(
            color = TidyCardWhite,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                        .testTag("admin_top_app_bar"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = "Admin HQ",
                            style = MaterialTheme.typography.titleLarge,
                            color = TidyNavyDeep,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "${data.settings.familyName.ifBlank { "Family Household" }} · $activeTabLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TidySurfaceSubtle,
                        border = BorderStroke(0.5.dp, TidyOutlineSubtle),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) {
                                haptics.tick()
                                onExitParentMode()
                            }
                            .testTag("exit_parent_mode_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Lock Admin HQ",
                                tint = TidyNavyDeep,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Child View",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyNavyDeep,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            haptics.tick()
                            householdSettingsCategoryName = HouseholdSettingsCategory.ESSENTIALS.name
                            autoOpenInviteChildId = null
                            showHouseholdSettingsSheet = true
                        },
                        modifier = Modifier.testTag("admin_top_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Household Settings",
                            tint = TidyNavyDeep
                        )
                    }
                    IconButton(
                        onClick = {
                            haptics.tick()
                            showOverflowMenu = true
                        },
                        modifier = Modifier.testTag("admin_more_actions_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More Admin HQ actions",
                            tint = TidyNavyDeep
                        )
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = TidyHairline)
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (useNavigationRail) {
                NavigationRail(
                    containerColor = TidyCardWhite,
                    modifier = Modifier.testTag("admin_hq_tab_bar")
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    adminNavDestinations.forEach { (tabId, label, tag) ->
                        val isSelected = selectedTab == tabId
                        val anchorKey = when (tabId) {
                            0 -> AdminTourStep.TODAY.name
                            1 -> AdminTourStep.FAMILY.name
                            2 -> AdminTourStep.HOUSE.name
                            else -> AdminTourStep.INSIGHTS.name
                        }
                        NavigationRailItem(
                            selected = isSelected,
                            onClick = {
                                haptics.tick()
                                selectedTab = tabId
                            },
                            icon = { renderNavIcon(tabId, isSelected) },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = TidyPrimaryText,
                                selectedTextColor = TidyPrimaryText,
                                unselectedIconColor = TidyTextMuted,
                                unselectedTextColor = TidyTextMuted,
                                indicatorColor = TidyNavIndicator
                            ),
                            modifier = Modifier
                                .spotlightTourAnchor(anchorKey)
                                .testTag(tag)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .fillMaxHeight()
                        .background(TidyHairline)
                )
            }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        val forward = targetState >= initialState
                        val enter = slideInHorizontally(
                            animationSpec = tween(TidyTokens.MotionStandardMs)
                        ) { width -> if (forward) width / 16 else -width / 16 } + fadeIn(tween(TidyTokens.MotionStandardMs))
                        val exit = slideOutHorizontally(
                            animationSpec = tween(TidyTokens.MotionFastMs)
                        ) { width -> if (forward) -width / 16 else width / 16 } + fadeOut(tween(TidyTokens.MotionFastMs))
                        enter togetherWith exit
                    }
                },
                label = "admin_hq_tab_transition"
            ) { activeTab ->
                val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 620.dp)
                        .testTag("admin_hq_scroll_list"),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                        bottom = if (activeTab == 2) 96.dp else if (useNavigationRail) navBarBottom + 32.dp else 32.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (activeTab) {
                    // ==================== TAB 0: TODAY (TRIAGE, QUICK LOG & PAYDAY) ====================
                    0 -> {
                        item(key = "inbox_quick_actions_row") {
                            val comfortScroll = rememberScrollState()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tidyHorizontalEdgeFade(comfortScroll.canScrollBackward, comfortScroll.canScrollForward)
                                    .horizontalScroll(comfortScroll),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { haptics.tick(); showBulkEveningSignOff = true },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("inbox_evening_signoff_button")
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (data.standardsAwaitingSignOff.isNotEmpty()) {
                                            "Evening Sign-Off (${data.standardsAwaitingSignOff.size})"
                                        } else {
                                            "Evening Sign-Off"
                                        },
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                                Button(
                                    onClick = { haptics.tick(); showIrlOrGiftDialogMode = 0 },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TidyCardWhite,
                                        contentColor = TidyNavyDeep
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("inbox_card_spend_button")
                                ) {
                                    Icon(Icons.Rounded.Payments, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Card Spend", fontWeight = FontWeight.Medium, maxLines = 1)
                                }
                                Button(
                                    onClick = { haptics.tick(); showIrlOrGiftDialogMode = 1 },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TidyCardWhite,
                                        contentColor = TidyNavyDeep
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("inbox_gift_money_button")
                                ) {
                                    Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = TidyEmeraldOnContainer, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Gift Money", fontWeight = FontWeight.Medium, maxLines = 1)
                                }
                                Button(
                                    onClick = { haptics.tick(); onOpenFairSpinner() },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TidyCardWhite,
                                        contentColor = TidyNavyDeep
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("inbox_fair_spinner_button")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Spinner", fontWeight = FontWeight.Medium, maxLines = 1)
                                }
                            }
                        }

                        if (showPairingNextStepCard && data.children.isNotEmpty()) {
                            val pairTargetChild = data.activeChild ?: data.children.first()
                            item(key = "admin_pairing_next_step_card") {
                                Surface(
                                    shape = RoundedCornerShape(TidyTokens.CardRadius),
                                    color = TidyCardWhite,
                                    border = BorderStroke(1.dp, TidyPrimaryText.copy(alpha = 0.24f)),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_pairing_next_step_card")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(TidyTokens.CardPadding),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = StatusPurpleContainer,
                                                modifier = Modifier.size(40.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PhoneAndroid,
                                                        contentDescription = null,
                                                        tint = TidyPrimaryText,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Use TidyPay on ${pairTargetChild.name}'s phone?",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TidyNavyDeep
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "Generate a QR invite for ${pairTargetChild.name}'s own device, or keep managing everything right here.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TidyTextSecondary
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    haptics.tick()
                                                    onDismissPairingNextStepCard()
                                                },
                                                modifier = Modifier.testTag("admin_pairing_card_dismiss_icon")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Dismiss device pairing prompt",
                                                    tint = TidyTextSecondary
                                                )
                                            }
                                        }
                                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                            val stackPairActions = maxWidth < 360.dp || isLargeFont
                                            val onPairClick = {
                                                haptics.confirm()
                                                householdSettingsCategoryName = HouseholdSettingsCategory.DEVICES.name
                                                autoOpenInviteChildId = pairTargetChild.id
                                                showHouseholdSettingsSheet = true
                                            }
                                            val onKeepClick = {
                                                haptics.tick()
                                                onDismissPairingNextStepCard()
                                            }
                                            if (stackPairActions) {
                                                Column(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Button(
                                                        onClick = onPairClick,
                                                        shape = RoundedCornerShape(14.dp),
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = MaterialTheme.colorScheme.primary,
                                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                                        ),
                                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 48.dp)
                                                            .testTag("admin_pair_child_phone_button")
                                                    ) {
                                                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        Spacer(Modifier.width(8.dp))
                                                        Text("Pair ${pairTargetChild.name}'s phone", fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                                                    }
                                                    OutlinedButton(
                                                        onClick = onKeepClick,
                                                        shape = RoundedCornerShape(14.dp),
                                                        border = BorderStroke(1.dp, TidyTintBorder),
                                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 48.dp)
                                                            .testTag("admin_keep_on_this_phone_button")
                                                    ) {
                                                        Text("Keep on this phone", color = TidyNavyDeep, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                                                    }
                                                }
                                            } else {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Button(
                                                        onClick = onPairClick,
                                                        shape = RoundedCornerShape(14.dp),
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = MaterialTheme.colorScheme.primary,
                                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                                        ),
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("admin_pair_child_phone_button")
                                                    ) {
                                                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Pair ${pairTargetChild.name}'s phone", fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                                                    }
                                                    OutlinedButton(
                                                        onClick = onKeepClick,
                                                        shape = RoundedCornerShape(14.dp),
                                                        border = BorderStroke(1.dp, TidyTintBorder),
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("admin_keep_on_this_phone_button")
                                                    ) {
                                                        Text("Keep on this phone", color = TidyNavyDeep, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (hasPendingSetupRecoveryCode) {
                            item(key = "admin_save_recovery_code_banner") {
                                SaveRecoveryCodeBanner(
                                    onViewAndSaveClick = onViewPendingRecoveryCode
                                )
                            }
                        }

                        if (data.standardsAwaitingSignOff.isNotEmpty()) {
                            item(key = "inbox_awaiting_signoff_banner") {
                                val awaitingCount = data.standardsAwaitingSignOff.size
                                val childNames = data.standardsAwaitingSignOff
                                    .mapNotNull { std -> data.children.firstOrNull { it.id == std.childId }?.name }
                                    .distinct()
                                    .joinToString(", ")
                                Surface(
                                    shape = RoundedCornerShape(TidyTokens.CardRadius),
                                    color = TidyCardWhite,
                                    border = BorderStroke(1.dp, StatusAmberText.copy(alpha = 0.28f)),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("inbox_awaiting_signoff_banner")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(TidyTokens.CardPadding),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            StatusPill(
                                                label = "Awaiting Sign-Off",
                                                containerColor = StatusAmberContainer,
                                                contentColor = StatusAmberText,
                                                modifier = Modifier.testTag("inbox_awaiting_signoff_badge")
                                            )
                                            Text(
                                                text = "$awaitingCount ${if (awaitingCount == 1) "item" else "items"}",
                                                style = MaterialTheme.typography.labelMedium.tabular(),
                                                fontWeight = FontWeight.Bold,
                                                color = StatusAmberText
                                            )
                                        }
                                        Text(
                                            text = if (awaitingCount == 1) {
                                                "1 completed Daily Standard is waiting for your review."
                                            } else {
                                                "$awaitingCount completed Daily Standards are waiting for your review."
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = TidyNavyDeep
                                        )
                                        if (childNames.isNotBlank()) {
                                            Text(
                                                text = "Completed by $childNames",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TidyTextSecondary
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                haptics.tick()
                                                showBulkEveningSignOff = true
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("inbox_review_awaiting_signoff_button")
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Review & Sign Off", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }

                        if (data.failedAuditStandards.isNotEmpty() || data.failedAuditChores.isNotEmpty()) {
                            item(key = "inbox_failed_audits_card") {
                                Surface(
                                    shape = RoundedCornerShape(TidyTokens.CardRadius),
                                    color = TidyCardWhite,
                                    border = BorderStroke(1.dp, StatusCoralText.copy(alpha = 0.28f)),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("inbox_failed_audits_card")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(TidyTokens.CardPadding),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            StatusPill(
                                                label = "Parent Audit: Failed",
                                                containerColor = StatusCoralContainer,
                                                contentColor = StatusCoralText
                                            )
                                            Text(
                                                text = "${data.failedAuditStandards.size + data.failedAuditChores.size}",
                                                style = MaterialTheme.typography.labelMedium.tabular(),
                                                fontWeight = FontWeight.Bold,
                                                color = StatusCoralText
                                            )
                                        }
                                        Text(
                                            text = "Daily unlocks remain paused until you apply an Admin Override.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TidyTextSecondary
                                        )
                                        data.failedAuditStandards.forEachIndexed { idx, std ->
                                            val childName = data.children.firstOrNull { it.id == std.childId }?.name ?: "Child"
                                            val evidence = AuditEvidenceUiModel(
                                                itemType = "standard",
                                                itemId = std.id,
                                                childId = std.childId,
                                                title = std.title,
                                                auditStatus = std.auditStatusEnum,
                                                auditNote = std.auditNote,
                                                beforeThumbId = std.auditBeforeThumbId,
                                                afterThumbId = std.auditAfterThumbId,
                                                beforeCapturedAtMs = std.auditBeforeCapturedAtMs,
                                                afterCapturedAtMs = std.auditAfterCapturedAtMs,
                                                auditLoggedAtMs = std.auditLoggedAtMs,
                                                auditDateKey = std.auditDateKey
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    text = "${std.title} · $childName",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = TidyNavyDeep
                                                )
                                                if (std.auditNote.isNotBlank()) {
                                                    Text(
                                                        text = std.auditNote,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = TidyTextSecondary
                                                    )
                                                }
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = { inspectingAuditEvidence = evidence },
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("inbox_failed_audit_view_${std.id}")
                                                    ) {
                                                        Text("View Evidence", fontWeight = FontWeight.SemiBold)
                                                    }
                                                    Button(
                                                        onClick = { overridingAuditTarget = evidence },
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("inbox_failed_audit_override_${std.id}")
                                                    ) {
                                                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Admin Override", fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                            if (idx < data.failedAuditStandards.lastIndex || data.failedAuditChores.isNotEmpty()) {
                                                HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.55f))
                                            }
                                        }
                                        data.failedAuditChores.forEach { chore ->
                                            val targetId = chore.claimedByChildId.ifBlank { chore.assignedChildId }
                                            val childName = data.children.firstOrNull { it.id == targetId }?.name ?: "Child"
                                            val evidence = AuditEvidenceUiModel(
                                                itemType = "chore",
                                                itemId = chore.id,
                                                childId = targetId,
                                                title = chore.title,
                                                auditStatus = chore.auditStatusEnum,
                                                auditNote = chore.auditNote,
                                                beforeThumbId = chore.auditBeforeThumbId,
                                                afterThumbId = chore.auditAfterThumbId,
                                                beforeCapturedAtMs = chore.auditBeforeCapturedAtMs,
                                                afterCapturedAtMs = chore.auditAfterCapturedAtMs,
                                                auditLoggedAtMs = chore.auditLoggedAtMs,
                                                auditDateKey = chore.auditDateKey
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    text = "${chore.title} · $childName",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = TidyNavyDeep
                                                )
                                                if (chore.auditNote.isNotBlank()) {
                                                    Text(
                                                        text = chore.auditNote,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = TidyTextSecondary
                                                    )
                                                }
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = { inspectingAuditEvidence = evidence },
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("inbox_failed_audit_view_${chore.id}")
                                                    ) {
                                                        Text("View Evidence", fontWeight = FontWeight.SemiBold)
                                                    }
                                                    Button(
                                                        onClick = { overridingAuditTarget = evidence },
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("inbox_failed_audit_override_${chore.id}")
                                                    ) {
                                                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Admin Override", fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!hasAnyPendingInbox) {
                            item {
                                TidyEmptyStateCard(
                                    title = "All caught up",
                                    subtitle = "No pending chore approvals, ${com.example.TidyTerms.TERM_REWARD_LOWER} ideas, cashout requests, or appeals right now.",
                                    icon = Icons.Rounded.CheckCircle,
                                    iconTint = TidyEmerald,
                                    iconContainerColor = TidyEmeraldContainer
                                )
                            }
                        } else {
                            // Opt-In Auto-Payday Summary & 1-Tap Undo Banner (with Skipped-Child Review Flags)
                            data.lastActiveAutoPaydayBatch?.let { batch ->
                                item(key = "auto_payday_banner_${batch.periodKey}") {
                                    Surface(
                                        shape = RoundedCornerShape(TidyTokens.CardRadius),
                                        color = TidyCardWhite,
                                        shadowElevation = 0.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("inbox_auto_payday_banner")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(TidyTokens.CardPadding),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = if (batch.paidChildren.isNotEmpty()) {
                                                            "Auto-Payday Settled · ${formatCurrencyPence(batch.totalCreditedPence, currency)}"
                                                        } else {
                                                            "Auto-Payday Review Needed"
                                                        },
                                                        style = MaterialTheme.typography.titleMedium.tabular(),
                                                        fontWeight = FontWeight.Bold,
                                                        color = TidyNavyDeep
                                                    )
                                                    Text(
                                                        text = AutoPaydayScheduleHelper.formatExecutedTime(batch.executedAtEpochMs),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = TidyTextMuted
                                                    )
                                                }
                                                StatusPill(
                                                    label = batch.periodKey,
                                                    containerColor = TidyEmeraldContainer,
                                                    contentColor = TidyEmeraldOnContainer
                                                )
                                            }

                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                batch.paidChildren.forEachIndexed { idx, paid ->
                                                    if (idx > 0) TidyTabularDivider()
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(vertical = 6.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = paid.childName,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = TidyTextPrimary
                                                        )
                                                        Text(
                                                            text = "+${formatCurrencyPence(paid.grossCreditedPence, currency)}" +
                                                                if (paid.iouRepaidPence > 0L) " (IOU -${formatCurrencyPence(paid.iouRepaidPence, currency)})" else "",
                                                            style = MaterialTheme.typography.bodySmall.tabular(),
                                                            fontWeight = FontWeight.Bold,
                                                            color = TidyEmeraldOnContainer
                                                        )
                                                    }
                                                }
                                                batch.skippedChildren.forEachIndexed { idx, skipped ->
                                                    if (idx > 0 || batch.paidChildren.isNotEmpty()) TidyTabularDivider()
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(vertical = 6.dp)
                                                            .testTag("auto_payday_skipped_${skipped.childId}"),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = "${skipped.childName} (Skipped)",
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = StatusAmberText
                                                            )
                                                            Text(
                                                                text = skipped.reason,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = TidyTextSecondary
                                                            )
                                                        }
                                                        StatusPill(
                                                            label = "Review",
                                                            containerColor = StatusAmberContainer,
                                                            contentColor = StatusAmberText
                                                        )
                                                    }
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                if (batch.paidChildren.isNotEmpty()) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            haptics.confirm()
                                                            onUndoLastAutoPayday()
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        border = BorderStroke(1.dp, StatusCoralText),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("undo_auto_payday_button")
                                                    ) {
                                                        Text("Undo Auto-Payday", color = StatusCoralText, fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                                TextButton(
                                                    onClick = {
                                                        haptics.tick()
                                                        onDismissAutoPaydayBanner()
                                                    },
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("dismiss_auto_payday_banner_button")
                                                ) {
                                                    Text("Dismiss")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Child Perk Proposals (Compact Tabular Queue)
                            if (data.pendingPerkProposals.isNotEmpty()) {
                                item { TidySectionHeader("${com.example.TidyTerms.TERM_REWARD_SUGGESTIONS} (${data.pendingPerkProposals.size})") }
                                item(key = "inbox_perk_proposals_card") {
                                    Surface(
                                        shape = RoundedCornerShape(TidyTokens.CardRadius),
                                        color = TidyCardWhite,
                                        shadowElevation = 0.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("inbox_perk_proposals_card")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                        ) {
                                            data.pendingPerkProposals.forEachIndexed { idx, perk ->
                                                if (idx > 0) TidyTabularDivider()
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 10.dp)
                                                        .testTag("inbox_perk_row_${perk.id}"),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Column(modifier = Modifier.fillMaxWidth()) {
                                                        Text(
                                                            text = perk.title,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = TidyTextPrimary,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "By ${perk.childName} · ${perk.categoryEnum.displayName}" +
                                                                if (perk.note.isNotBlank()) " · ${perk.note}" else "",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = TidyTextSecondary,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    FlowRow(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        TextButton(
                                                            onClick = {
                                                                haptics.tick()
                                                                onDismissPerkProposal(perk.id)
                                                            },
                                                            modifier = Modifier
                                                                .heightIn(min = 48.dp)
                                                                .testTag("dismiss_perk_proposal_${perk.id}")
                                                        ) {
                                                            Text("Dismiss", color = TidyTextMuted)
                                                        }
                                                        Button(
                                                            onClick = {
                                                                haptics.tick()
                                                                approvingPerkProposal = perk
                                                            },
                                                            colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                                                            shape = RoundedCornerShape(12.dp),
                                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                            modifier = Modifier
                                                                .heightIn(min = 48.dp)
                                                                .testTag("approve_perk_proposal_${perk.id}")
                                                        ) {
                                                            Text("Approve")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Kid Job Proposals
                            if (data.pendingKidProposals.isNotEmpty()) {
                                item { TidySectionHeader("Kid Job Ideas (${data.pendingKidProposals.size})") }
                                items(data.pendingKidProposals, key = { "prop_${it.id}" }) { proposal ->
                                    val proposerName = data.children.firstOrNull {
                                        it.id == proposal.proposedByChildId.ifBlank { proposal.assignedChildId }
                                    }?.name ?: "Child"
                                    TidyCard {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(proposal.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    text = "Suggested by $proposerName · ${formatCurrencyPence(proposal.rewardPence, currency)}" +
                                                        if (proposal.screenTimeMinutes > 0L) " + ${ScreenTimeBankEngine.formatMinutesLabel(proposal.screenTimeMinutes)}" else "",
                                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                                    color = TidyTextSecondary
                                                )
                                                if (proposal.description.isNotBlank()) {
                                                    Spacer(Modifier.height(4.dp))
                                                    Text(proposal.description, style = MaterialTheme.typography.bodySmall, color = TidyTextPrimary)
                                                }
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Button(
                                                onClick = { haptics.tick(); reviewingProposal = proposal },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("review_proposal_${proposal.id}")
                                            ) { Text("Review", fontWeight = FontWeight.SemiBold) }
                                        }
                                    }
                                }
                            }

                            // Appealed / Open Issues
                            if (data.openOrAppealedIssues.isNotEmpty()) {
                                item { TidySectionHeader("Issues & Child Appeals") }
                                items(data.openOrAppealedIssues, key = { it.id }) { issue ->
                                    val child = data.children.firstOrNull { it.id == issue.childId }
                                    TidyCard(borderColor = StatusCoralText.copy(alpha = 0.35f)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(
                                                text = "${issue.childName}: ${issue.title}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            StatusPill(
                                                label = issue.appealStatusEnum.label,
                                                containerColor = if (issue.appealStatusEnum == AppealStatus.APPEALED) StatusAmberContainer else StatusCoralContainer,
                                                contentColor = if (issue.appealStatusEnum == AppealStatus.APPEALED) StatusAmberText else StatusCoralText
                                            )
                                        }
                                        if (issue.appealNote.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text("Appeal: \"${issue.appealNote}\"", style = MaterialTheme.typography.bodySmall, color = TidyPrimaryText)
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    haptics.confirm()
                                                    onResolveIssueAppeal(issue, child, true)
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text(
                                                    if (issue.deductionPence > 0) "Restore ${formatCurrencyPence(issue.deductionPence, currency)}" else "Uphold",
                                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    haptics.tick()
                                                    onResolveIssueAppeal(issue, child, false)
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text(
                                                    "Keep Penalty",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Spot Checks Review
                            if (data.openSpotChecks.isNotEmpty()) {
                                item { TidySectionHeader("Active Spot Checks") }
                                items(data.openSpotChecks, key = { it.id }) { spot ->
                                    val spotFile = remember(spot.id, proofVersion) {
                                        proofStore.getProofFileIfExists(LocalProofStore.spotCheckPhotoKey(spot.id, 0))
                                    }
                                    TidyCard {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${spot.childName} · ${spot.room}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            StatusPill(spot.statusEnum.label, StatusSkyContainer, StatusSkyText)
                                        }
                                        if (spotFile != null) {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            InlineProofThumbnailTile(
                                                label = "SPOT CHECK",
                                                file = spotFile,
                                                contentDescription = "Spot check proof photo for ${spot.room}",
                                                height = 128.dp,
                                                testTag = "inbox_spot_proof_${spot.id}",
                                                onClick = {
                                                    haptics.tick()
                                                    zoomedProofEntry = "${spot.childName} · ${spot.room}" to spotFile
                                                }
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    haptics.confirm()
                                                    onReviewSpotCheck(spot, true, "")
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) { Text("Pass") }
                                            OutlinedButton(
                                                onClick = {
                                                    haptics.tick()
                                                    sendingBackSpot = spot
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) { Text("Send Back") }
                                            IconButton(onClick = {
                                                haptics.tick()
                                                onCancelSpotCheck(spot.id)
                                            }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Cancel spot check", tint = StatusCoralText)
                                            }
                                        }
                                    }
                                }
                            }

                            // Jobs Awaiting Approval (with integrated inline Before/After Photo Validation)
                            if (data.pendingApprovalChores.isNotEmpty()) {
                                item { TidySectionHeader("Jobs Awaiting Approval (${data.pendingApprovalChores.size})") }
                                items(data.pendingApprovalChores, key = { it.id }) { chore ->
                                    val child = data.children.firstOrNull { it.id == chore.claimedByChildId } ?: data.children.firstOrNull()
                                    val beforeFile = remember(chore.id, proofVersion) { proofStore.getProofFileIfExists(LocalProofStore.choreBeforeKey(chore.id)) }
                                    val afterFile = remember(chore.id, proofVersion) { proofStore.getProofFileIfExists(LocalProofStore.choreAfterKey(chore.id)) }
                                    val expectedPhotoMissing = (chore.hasBeforePhoto && beforeFile == null) || (chore.hasAfterPhoto && afterFile == null)
                                    val proofStatusLabel = when {
                                        beforeFile != null && afterFile != null -> "Before + After Verified"
                                        afterFile != null -> "After Photo Ready"
                                        beforeFile != null -> "Before Photo Only"
                                        expectedPhotoMissing -> "Photo Proof Missing"
                                        else -> "No Photo Attached"
                                    }
                                    val proofReady = (afterFile != null || beforeFile != null) && !expectedPhotoMissing
                                    TidyCard {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(chore.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    "${child?.name ?: "Child"} · ${chore.scheduleTypeEnum.displayName}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TidyTextSecondary
                                                )
                                            }
                                            Text(
                                                formatCurrencyPence(chore.rewardPence, currency),
                                                style = MaterialTheme.typography.titleLarge.tabular(),
                                                fontWeight = FontWeight.Bold,
                                                color = TidyNavyDeep
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        // Inline Photo Validation Strip
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("inbox_chore_proof_strip_${chore.id}"),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                StatusPill(
                                                    label = proofStatusLabel,
                                                    containerColor = when {
                                                        proofReady -> TidyEmeraldContainer
                                                        expectedPhotoMissing -> StatusAmberContainer
                                                        else -> TidySurfaceSubtle
                                                    },
                                                    contentColor = when {
                                                        proofReady -> TidyEmeraldOnContainer
                                                        expectedPhotoMissing -> StatusAmberText
                                                        else -> TidyTextSecondary
                                                    },
                                                    modifier = Modifier.testTag("inbox_chore_proof_status_${chore.id}")
                                                )
                                                if (beforeFile != null || afterFile != null) {
                                                    Text(
                                                        text = "Tap photo to zoom",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TidyTextMuted
                                                    )
                                                }
                                            }
                                            if (beforeFile != null || afterFile != null) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    beforeFile?.let { file ->
                                                        InlineProofThumbnailTile(
                                                            label = "BEFORE",
                                                            file = file,
                                                            contentDescription = "Before proof for ${chore.title}",
                                                            height = 104.dp,
                                                            testTag = "inbox_chore_before_photo_${chore.id}",
                                                            onClick = {
                                                                haptics.tick()
                                                                zoomedProofEntry = "${chore.title} · Before" to file
                                                            },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                    afterFile?.let { file ->
                                                        InlineProofThumbnailTile(
                                                            label = "AFTER",
                                                            file = file,
                                                            contentDescription = "After proof for ${chore.title}",
                                                            height = 104.dp,
                                                            testTag = "inbox_chore_after_photo_${chore.id}",
                                                            onClick = {
                                                                haptics.tick()
                                                                zoomedProofEntry = "${chore.title} · After" to file
                                                            },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Button(
                                                onClick = {
                                                    if (child != null) {
                                                        haptics.confirm()
                                                        onApproveChore(chore, child, true, false)
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("parent_approve_chore_${chore.id}")
                                            ) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Approve", style = MaterialTheme.typography.labelMedium)
                                            }
                                            Button(
                                                onClick = {
                                                    if (child != null) {
                                                        haptics.confirm()
                                                        onApproveChore(chore, child, true, true)
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("parent_excellent_chore_${chore.id}")
                                            ) {
                                                Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("+25% Star", style = MaterialTheme.typography.labelMedium.tabular())
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    haptics.tick()
                                                    sendingBackChore = chore
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Send Back", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }

                            // Cashouts & Redemptions (only shown when non-empty)
                            if (data.pendingFulfillmentRedemptions.isNotEmpty()) {
                                item { TidySectionHeader("Cashouts & Redemptions (${data.pendingFulfillmentRedemptions.size})") }
                                items(data.pendingFulfillmentRedemptions, key = { it.id }) { tx ->
                                    val child = data.children.firstOrNull { it.id == tx.childId }
                                    TidyCard {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(tx.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text("${tx.childName} · ${tx.typeEnum.label}", style = MaterialTheme.typography.bodySmall, color = TidyTextSecondary)
                                            }
                                            Text(
                                                formatCurrencyPence(-tx.amountPence, currency),
                                                style = MaterialTheme.typography.titleMedium.tabular(),
                                                fontWeight = FontWeight.Bold,
                                                color = TidyPrimaryText
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    haptics.confirm()
                                                    onResolveRedemption(tx, child, true)
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("parent_fulfill_tx_${tx.id}")
                                            ) { Text("Mark Paid / Done") }
                                            OutlinedButton(
                                                onClick = {
                                                    haptics.tick()
                                                    onResolveRedemption(tx, child, false)
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) { Text("Refund", color = StatusCoralText) }
                                        }
                                    }
                                }
                            }
                        }

                        // One-Tap Behaviour Adjustments (Collapsible)
                        item {
                            val targetChild = data.children.firstOrNull { it.id == behaviorTargetChildId } ?: data.children.firstOrNull()
                            var behaviourExpanded by rememberSaveable {
                                mutableStateOf(
                                    data.pendingApprovalChores.isEmpty() &&
                                        data.pendingFulfillmentRedemptions.isEmpty() &&
                                        data.pendingPerkProposals.isEmpty()
                                )
                            }
                            TidyCard(modifier = Modifier.testTag("parent_quick_behaviour_card")) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    CollapsibleSettingsHeader(
                                        title = "Quick Behaviour Adjustments",
                                        subtitle = if (targetChild != null) {
                                            "One-tap bonus or deduction for ${targetChild.name}"
                                        } else {
                                            "One-tap bonuses & deductions"
                                        },
                                        icon = Icons.Rounded.Star,
                                        iconTint = StatusAmberText,
                                        iconBg = StatusAmberContainer,
                                        expanded = behaviourExpanded,
                                        onToggle = { behaviourExpanded = !behaviourExpanded },
                                        testTag = "inbox_behaviour_toggle",
                                        badge = {
                                            if (lastBehaviorUndo != null) {
                                                TextButton(
                                                    onClick = {
                                                        haptics.tick()
                                                        onUndoLastBehavior()
                                                    },
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Undo")
                                                }
                                            } else if (!behaviourExpanded && data.behaviorPresets.isNotEmpty()) {
                                                StatusPill(
                                                    label = "${data.behaviorPresets.size} quick",
                                                    containerColor = TidySurfaceSubtle,
                                                    contentColor = TidyTextSecondary
                                                )
                                            }
                                        }
                                    )
                                    AnimatedVisibility(visible = behaviourExpanded) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.testTag("inbox_behaviour_content")
                                        ) {
                                            if (data.children.size > 1) {
                                                TidyChipRow {
                                                    data.children.forEach { c ->
                                                        TidyFilterChip(
                                                            selected = targetChild?.id == c.id,
                                                            onClick = {
                                                                haptics.tick()
                                                                behaviorTargetChildId = c.id
                                                            },
                                                            label = c.name
                                                        )
                                                    }
                                                }
                                            }
                                            if (data.behaviorPresets.isNotEmpty()) {
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    data.behaviorPresets.forEach { preset ->
                                                        val presetInteraction = remember { MutableInteractionSource() }
                                                        Surface(
                                                            shape = RoundedCornerShape(12.dp),
                                                            color = if (preset.positive) TidyEmeraldContainer.copy(alpha = 0.65f) else StatusCoralContainer.copy(alpha = 0.65f),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .tidyPressScale(presetInteraction)
                                                                .clip(RoundedCornerShape(12.dp))
                                                                .clickable(
                                                                    enabled = targetChild != null,
                                                                    interactionSource = presetInteraction,
                                                                    indication = LocalIndication.current
                                                                ) {
                                                                    if (targetChild != null) {
                                                                        haptics.confirm()
                                                                        onApplyBehaviorAdjustment(targetChild, preset.label, preset.amountPence)
                                                                    }
                                                                }
                                                        ) {
                                                            Row(
                                                                modifier = Modifier
                                                                    .heightIn(min = 48.dp)
                                                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text(
                                                                    preset.label,
                                                                    style = MaterialTheme.typography.bodyMedium,
                                                                    fontWeight = FontWeight.Medium,
                                                                    color = if (preset.positive) TidyEmeraldOnContainer else StatusCoralText,
                                                                    modifier = Modifier.weight(1f)
                                                                )
                                                                Spacer(modifier = Modifier.width(8.dp))
                                                                Text(
                                                                    formatSignedCurrencyPence(preset.amountPence, currency),
                                                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = if (preset.positive) TidyEmeraldOnContainer else StatusCoralText
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.6f))
                                            }
                                            if (isLargeFont) {
                                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    TidyTextField(
                                                        value = customBehaviorLabel,
                                                        onValueChange = { customBehaviorLabel = it },
                                                        label = "Reason",
                                                        placeholder = "e.g., Helped sibling",
                                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    TidyTextField(
                                                        value = customBehaviorPounds,
                                                        onValueChange = { customBehaviorPounds = it },
                                                        label = "Amount",
                                                        prefix = currency,
                                                        placeholder = "0.50",
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                }
                                            } else {
                                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    TidyTextField(
                                                        value = customBehaviorLabel,
                                                        onValueChange = { customBehaviorLabel = it },
                                                        label = "Reason",
                                                        placeholder = "e.g., Helped sibling",
                                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                                        modifier = Modifier.weight(1.35f)
                                                    )
                                                    TidyTextField(
                                                        value = customBehaviorPounds,
                                                        onValueChange = { customBehaviorPounds = it },
                                                        label = "Amount",
                                                        prefix = currency,
                                                        placeholder = "0.50",
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                        modifier = Modifier.weight(0.95f)
                                                    )
                                                }
                                            }
                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Button(
                                                    onClick = {
                                                        val amt = ((customBehaviorPounds.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
                                                        if (targetChild != null && amt > 0L) {
                                                            onApplyBehaviorAdjustment(targetChild, customBehaviorLabel.ifBlank { "Parent Bonus" }, amt)
                                                            customBehaviorLabel = ""
                                                        }
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                                                    shape = RoundedCornerShape(12.dp),
                                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) { Text("+ Bonus") }
                                                OutlinedButton(
                                                    onClick = {
                                                        val amt = ((customBehaviorPounds.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
                                                        if (targetChild != null && amt > 0L) {
                                                            onApplyBehaviorAdjustment(targetChild, customBehaviorLabel.ifBlank { "Deduction" }, -amt)
                                                            customBehaviorLabel = ""
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(12.dp),
                                                    border = BorderStroke(1.dp, StatusCoralText.copy(alpha = 0.45f)),
                                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) { Text("- Deduct", color = StatusCoralText) }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Payday Payouts Card (with Guided Payday Ceremony & Collapsible Per-Child Breakdown)
                        item {
                            val totalDuePence = data.children.sumOf { it.balancePence.coerceAtLeast(0L) }
                            var showPaydayBreakdown by rememberSaveable {
                                mutableStateOf(
                                    data.pendingApprovalChores.isEmpty() &&
                                        data.pendingFulfillmentRedemptions.isEmpty() &&
                                        data.pendingPerkProposals.isEmpty()
                                )
                            }
                            TidyCard(
                                modifier = Modifier.testTag("parent_payday_payouts_card")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    CollapsibleSettingsHeader(
                                        title = "Payday Payouts",
                                        subtitle = data.settings.payoutScheduleEnum.displayName,
                                        icon = Icons.Rounded.Payments,
                                        iconTint = TidyPrimaryText,
                                        iconBg = StatusPurpleContainer,
                                        expanded = showPaydayBreakdown,
                                        onToggle = { showPaydayBreakdown = !showPaydayBreakdown },
                                        testTag = "inbox_payday_toggle",
                                        badge = {
                                            StatusPill(
                                                label = formatCurrencyPence(totalDuePence, currency),
                                                containerColor = if (totalDuePence > 0L) TidyEmeraldContainer else TidySurfaceSubtle,
                                                contentColor = if (totalDuePence > 0L) TidyEmeraldOnContainer else TidyTextSecondary
                                            )
                                        }
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Button(
                                            onClick = {
                                                haptics.tick()
                                                showPaydayCeremonyDialog = true
                                            },
                                            enabled = totalDuePence > 0L,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .heightIn(min = 48.dp)
                                                .testTag("start_payday_ceremony_btn")
                                        ) {
                                            Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Start Payday Ceremony")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                haptics.tick()
                                                onSharePayoutSummary()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Share")
                                        }
                                    }
                                    AnimatedVisibility(visible = showPaydayBreakdown) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.testTag("inbox_payday_breakdown")
                                        ) {
                                            data.children.forEachIndexed { idx, c ->
                                                if (idx > 0) HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.55f))
                                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                    Column(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .padding(end = 10.dp)
                                                    ) {
                                                        Text(
                                                            c.name,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            "Wallet ${formatCurrencyPence(c.balancePence, currency)} · Vault ${formatCurrencyPence(c.savedGoalPence, currency)}",
                                                            style = MaterialTheme.typography.bodySmall.tabular(),
                                                            color = TidyTextSecondary,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Button(
                                                        onClick = {
                                                            haptics.tick()
                                                            confirmingPaydayChild = c
                                                        },
                                                        enabled = c.balancePence > 0L,
                                                        shape = RoundedCornerShape(12.dp),
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = MaterialTheme.colorScheme.primary,
                                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                                        ),
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .heightIn(min = 48.dp)
                                                            .testTag("payday_settle_child_${c.id}")
                                                    ) {
                                                        Text(
                                                            "Pay ${formatCurrencyPence(c.balancePence, currency)}",
                                                            style = MaterialTheme.typography.labelLarge.tabular(),
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item { Spacer(modifier = Modifier.height(12.dp)) }
                    }

                    // ==================== TAB 1: FAMILY (CHILDREN, SCREEN TIME & FAIRNESS) ====================
                    1 -> {
                        item(key = "family_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TidySectionHeader(
                                    title = "Children (${data.children.size})",
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        haptics.tick()
                                        showAddChild = true
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("family_add_child_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Child", color = TidyPrimaryText, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        if (data.children.isEmpty()) {
                            item(key = "family_empty") {
                                TidyEmptyStateCard(
                                    title = "No children added yet",
                                    subtitle = "Add your first child profile to start tracking ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} and pocket money.",
                                    icon = Icons.Rounded.Groups,
                                    iconTint = TidyPrimaryText,
                                    iconContainerColor = StatusPurpleContainer,
                                    actionLabel = "Add Child",
                                    onActionClick = { showAddChild = true }
                                )
                            }
                        } else {
                            item(key = "family_children_list") {
                                val primaryChildId = (data.activeChild ?: data.children.firstOrNull())?.id
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_child_overview_strip"),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    data.children.forEach { child ->
                                        val childStds = data.standards.filter { it.childId == child.id }
                                        val doneStds = childStds.count { it.completedToday }
                                        val awaitingSignOff = childStds.count {
                                            it.completedToday && !it.verifiedByParent && !it.isAuditFailedForDate(data.todayIsoDate)
                                        }
                                        val streakDays = data.effectiveStreakFor(child)
                                        val viewAsTag = if (child.id == primaryChildId) {
                                            "admin_view_as_child_button"
                                        } else {
                                            "admin_view_as_child_${child.id}"
                                        }
                                        TidyGroupedCard(
                                            contentPadding = PaddingValues(16.dp),
                                            modifier = Modifier.testTag("admin_audit_child_${child.id}")
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable(role = Role.Button) {
                                                            haptics.tick()
                                                            auditingChildId = child.id
                                                        },
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    ChildAvatarCircle(
                                                        initial = child.displayInitial,
                                                        colorHex = child.avatarColorHex,
                                                        size = 44.dp,
                                                        childId = child.id
                                                    )
                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Text(
                                                            text = child.name,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = TidyNavyDeep,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "Wallet ${formatCurrencyPence(child.balancePence, currency)} · Saved ${formatCurrencyPence(child.savedGoalPence, currency)}",
                                                            style = MaterialTheme.typography.bodySmall.tabular(),
                                                            color = TidyTextSecondary
                                                        )
                                                        Text(
                                                            text = "${streakDays}d streak · $doneStds/${childStds.size} ${com.example.TidyTerms.TERM_STANDARDS_LOWER}",
                                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                                            color = TidyTextMuted
                                                        )
                                                    }
                                                }
                                                if (awaitingSignOff > 0 || child.isSickFrozenToday(data.todayIsoDate) || child.isGroundedActive() || child.allowancePaused) {
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        if (awaitingSignOff > 0) {
                                                            StatusPill(
                                                                label = "Awaiting Sign-Off ($awaitingSignOff)",
                                                                containerColor = StatusAmberContainer,
                                                                contentColor = StatusAmberText
                                                            )
                                                        }
                                                        if (child.isSickFrozenToday(data.todayIsoDate)) {
                                                            StatusPill("Sick Freeze", StatusSkyContainer, StatusSkyText)
                                                        }
                                                        if (child.isGroundedActive()) {
                                                            StatusPill("Grounded", StatusCoralContainer, StatusCoralText)
                                                        }
                                                        if (child.allowancePaused) {
                                                            StatusPill("Allowance Paused", StatusPurpleContainer, StatusPurpleText)
                                                        }
                                                    }
                                                }
                                                FlowRow(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            haptics.tick()
                                                            auditingChildId = child.id
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                    ) {
                                                        Text("Audit & Details", fontWeight = FontWeight.SemiBold)
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            haptics.tick()
                                                            editingChild = child
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("admin_edit_child_${child.id}")
                                                    ) {
                                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Edit", fontWeight = FontWeight.SemiBold)
                                                    }
                                                    Button(
                                                        onClick = {
                                                            haptics.tick()
                                                            onViewAsChild(child)
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = MaterialTheme.colorScheme.primary,
                                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                                        ),
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag(viewAsTag)
                                                    ) {
                                                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("View as ${child.name}", fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item(key = "family_screen_time_bank") {
                                ParentScreenTimeBankCard(
                                    children = data.children,
                                    onAdjustMinutes = onAdjustChildScreenTime,
                                    onStartSession = onStartScreenTimeSession,
                                    onPauseSession = onPauseScreenTimeSession,
                                    onResumeSession = onResumeScreenTimeSession,
                                    onEndSession = onEndScreenTimeSession,
                                    onSessionExpired = onCompleteExpiredScreenSession
                                )
                            }
                        }

                        if (data.children.size >= 2) {
                            item(key = "family_sibling_fairness") {
                                SiblingFairnessCard(
                                    children = data.children,
                                    chores = data.chores,
                                    transactions = data.transactions,
                                    currencySymbol = currency,
                                    onRotateAll = onRotateAllChores,
                                    onAutoBalance = onAutoBalanceChores
                                )
                            }
                        }
                    }

                    // ==================== TAB 2: HOUSE (STANDARDS | CHORES | REWARDS) ====================
                    2 -> {
                        item(key = "house_segmented_bar") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = TidySurfaceSubtle,
                                border = BorderStroke(0.5.dp, TidyTintBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("house_segment_bar")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(
                                        Triple(0, "Standards", "house_segment_standards"),
                                        Triple(1, "Chores", "house_segment_chores"),
                                        Triple(2, com.example.TidyTerms.TERM_REWARDS, "house_segment_rewards")
                                    ).forEach { (segId, label, segTag) ->
                                        val isSegSelected = selectedHouseSegment == segId
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSegSelected) TidyCardWhite else Color.Transparent,
                                            shadowElevation = 0.dp,
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable(role = Role.Tab) {
                                                    haptics.tick()
                                                    selectedHouseSegment = segId
                                                }
                                                .testTag(segTag)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = if (isSegSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                    color = if (isSegSelected) TidyNavyDeep else TidyTextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (selectedHouseSegment == 1) {
                        item {
                            TemplatePackBannerCard(
                                title = "Starter Chore Packs",
                                subtitle = "Import age-matched chore sets (4–16) with smart deduplication",
                                ctaLabel = "Browse Packs",
                                onClick = { templatePackSheetMode = TemplatePackMode.CHORES },
                                testTag = "admin_open_chore_packs_button"
                            )
                        }

                        // Scheduled Chores: collapse quietly with clean whitespace when empty (excludes unapproved kid proposals)
                        val regularChores = data.chores.filter { it.statusEnum != ChoreStatus.PROPOSED }
                        if (regularChores.isNotEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TidySectionHeader("Scheduled Chores (${regularChores.size})")
                                    TidyTextField(
                                        value = choreSearchQuery,
                                        onValueChange = { choreSearchQuery = it },
                                        label = "Search chores",
                                        placeholder = "Search by title or child name",
                                        trailingIcon = if (choreSearchQuery.isNotEmpty()) {
                                            {
                                                IconButton(onClick = { choreSearchQuery = "" }) {
                                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                                }
                                            }
                                        } else null,
                                        modifier = Modifier.fillMaxWidth().testTag("admin_chore_search")
                                    )
                                    TidyChipRow {
                                        listOf("ALL" to "All", "AVAILABLE" to "Available", "ACTIVE" to "In Progress", "COOLDOWN" to "Cooldown").forEach { (key, label) ->
                                            TidyFilterChip(
                                                selected = choreStatusFilter == key,
                                                onClick = { haptics.tick(); choreStatusFilter = key },
                                                label = label
                                            )
                                        }
                                    }
                                }
                            }
                            val filteredAdminChores = regularChores.filter { chore ->
                                val statusOk = when (choreStatusFilter) {
                                    "AVAILABLE" -> chore.statusEnum == ChoreStatus.AVAILABLE && !chore.isInCooldown()
                                    "ACTIVE" -> chore.statusEnum in setOf(ChoreStatus.CLAIMED, ChoreStatus.IN_PROGRESS, ChoreStatus.AWAITING_APPROVAL)
                                    "COOLDOWN" -> chore.isInCooldown()
                                    else -> true
                                }
                                val q = choreSearchQuery.trim().lowercase()
                                val assignedName = data.children.firstOrNull { it.id == chore.assignedChildId }?.name.orEmpty()
                                val queryOk = q.isEmpty() ||
                                    chore.title.lowercase().contains(q) ||
                                    chore.description.lowercase().contains(q) ||
                                    assignedName.lowercase().contains(q)
                                statusOk && queryOk
                            }
                            items(filteredAdminChores, key = { it.id }) { chore ->
                                val assignedLabel = data.children.firstOrNull { it.id == chore.assignedChildId }?.name ?: "Any Child"
                                val nextRotName = chore.nextRotationChildId()?.let { nextId ->
                                    data.children.firstOrNull { it.id == nextId }?.name
                                }
                                TidyCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(chore.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "$assignedLabel · ${chore.scheduleTypeEnum.displayName}" +
                                                    (if (chore.dueDateEpochMs > 0L) " · Due ${formatDueDate(chore.dueDateEpochMs)}" else "") +
                                                    " · ${formatCurrencyPence(chore.rewardPence, currency)}" +
                                                    (if (chore.screenTimeMinutes > 0L) " + ${ScreenTimeBankEngine.formatMinutesLabel(chore.screenTimeMinutes)} screen time" else ""),
                                                style = MaterialTheme.typography.bodySmall.tabular(),
                                                color = TidyTextSecondary
                                            )
                                            if (chore.isRotating && nextRotName != null) {
                                                Spacer(modifier = Modifier.height(6.dp))
                                                StatusPill(
                                                    label = "Auto-Rotate · Next: $nextRotName",
                                                    containerColor = StatusPurpleContainer,
                                                    contentColor = StatusPurpleText,
                                                    modifier = Modifier.testTag("admin_chore_rotation_pill_${chore.id}")
                                                )
                                            }
                                            if (chore.requiresPhotoProof || chore.isAuditFailedForDate(data.todayIsoDate)) {
                                                Spacer(modifier = Modifier.height(6.dp))
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    if (chore.requiresPhotoProof) {
                                                        PhotoRequiredPill()
                                                    }
                                                    if (chore.isAuditFailedForDate(data.todayIsoDate)) {
                                                        AuditFailedPill(
                                                            onClick = {
                                                                val targetId = chore.claimedByChildId.ifBlank { chore.assignedChildId }
                                                                inspectingAuditEvidence = AuditEvidenceUiModel(
                                                                    itemType = "chore",
                                                                    itemId = chore.id,
                                                                    childId = targetId,
                                                                    title = chore.title,
                                                                    auditStatus = chore.auditStatusEnum,
                                                                    auditNote = chore.auditNote,
                                                                    beforeThumbId = chore.auditBeforeThumbId,
                                                                    afterThumbId = chore.auditAfterThumbId,
                                                                    beforeCapturedAtMs = chore.auditBeforeCapturedAtMs,
                                                                    afterCapturedAtMs = chore.auditAfterCapturedAtMs,
                                                                    auditLoggedAtMs = chore.auditLoggedAtMs,
                                                                    auditDateKey = chore.auditDateKey
                                                                )
                                                            },
                                                            testTag = "admin_chore_audit_failed_pill_${chore.id}"
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (chore.isRotating) {
                                            IconButton(
                                                onClick = { onRotateChoreTurn(chore.id) },
                                                modifier = Modifier.testTag("admin_rotate_chore_${chore.id}")
                                            ) {
                                                Icon(Icons.Rounded.Sync, contentDescription = "Rotate chore turn", tint = StatusPurpleText)
                                            }
                                        }
                                        IconButton(onClick = { editingChore = chore }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit chore", tint = TidyPrimaryText)
                                        }
                                        IconButton(onClick = {
                                            confirmingDeleteTarget = Triple("Chore", chore.title) { onDeleteChore(chore.id) }
                                        }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete chore", tint = StatusCoralText)
                                        }
                                    }
                                    if (chore.isAuditFailedForDate(data.todayIsoDate)) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    val targetId = chore.claimedByChildId.ifBlank { chore.assignedChildId }
                                                    overridingAuditTarget = AuditEvidenceUiModel(
                                                        itemType = "chore",
                                                        itemId = chore.id,
                                                        childId = targetId,
                                                        title = chore.title,
                                                        auditStatus = chore.auditStatusEnum,
                                                        auditNote = chore.auditNote,
                                                        beforeThumbId = chore.auditBeforeThumbId,
                                                        afterThumbId = chore.auditAfterThumbId,
                                                        beforeCapturedAtMs = chore.auditBeforeCapturedAtMs,
                                                        afterCapturedAtMs = chore.auditAfterCapturedAtMs,
                                                        auditLoggedAtMs = chore.auditLoggedAtMs,
                                                        auditDateKey = chore.auditDateKey
                                                    )
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("admin_override_chore_${chore.id}")
                                            ) {
                                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Admin Override", fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                    if (chore.isInCooldown()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = { onUnlockChoreCooldown(chore.id) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Unlock Cooldown (${chore.cooldownRemainingText()})")
                                        }
                                    }
                                }
                            }
                        }

                        if (regularChores.isEmpty()) {
                            item {
                                TidyEmptyStateCard(
                                    title = "No chores added yet",
                                    subtitle = "Tap New Chore below to post an extra paid job for your household.",
                                    icon = Icons.Rounded.TaskAlt,
                                    iconTint = TidyPrimaryText,
                                    iconContainerColor = StatusPurpleContainer
                                )
                            }
                        }
                        }

                        // Daily Standards: grouped by child so the child's name is NEVER repeated on every row
                        if (selectedHouseSegment == 0) {
                        if (groupedStandards.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TidySectionHeader(
                                        title = "${com.example.TidyTerms.TERM_DAILY_STANDARDS} (${data.standards.size})",
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (data.children.size >= 2) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        OutlinedButton(
                                            onClick = { haptics.tick(); showCopyRoutineDialog = true },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("admin_copy_routine_button")
                                        ) {
                                            Text("Copy Routine", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            groupedStandards.forEach { (child, childStandards) ->
                                item(key = "std_group_${child.id}") {
                                    TidyCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            ChildAvatarCircle(
                                                initial = child.displayInitial,
                                                colorHex = child.avatarColorHex,
                                                size = 28.dp,
                                                childId = child.id
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = child.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = TidyNavyDeep,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${childStandards.size}",
                                                style = MaterialTheme.typography.labelMedium.tabular(),
                                                color = TidyTextMuted
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        childStandards.forEachIndexed { idx, std ->
                                            if (idx > 0) {
                                                HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.55f))
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .padding(end = 8.dp)
                                                    ) {
                                                        Text(
                                                            text = std.title,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Medium,
                                                            color = TidyTextPrimary,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${std.periodEnum.displayName} · ${formatCurrencyPence(std.rewardPence, currency)}",
                                                            style = MaterialTheme.typography.bodySmall.tabular(),
                                                            color = TidyTextSecondary,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (std.requiresPhotoProof || std.isAuditFailedForDate(data.todayIsoDate)) {
                                                            Spacer(modifier = Modifier.height(4.dp))
                                                            FlowRow(
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                if (std.requiresPhotoProof) {
                                                                    PhotoRequiredPill()
                                                                }
                                                                if (std.isAuditFailedForDate(data.todayIsoDate)) {
                                                                    AuditFailedPill(
                                                                        onClick = {
                                                                            inspectingAuditEvidence = AuditEvidenceUiModel(
                                                                                itemType = "standard",
                                                                                itemId = std.id,
                                                                                childId = std.childId,
                                                                                title = std.title,
                                                                                auditStatus = std.auditStatusEnum,
                                                                                auditNote = std.auditNote,
                                                                                beforeThumbId = std.auditBeforeThumbId,
                                                                                afterThumbId = std.auditAfterThumbId,
                                                                                beforeCapturedAtMs = std.auditBeforeCapturedAtMs,
                                                                                afterCapturedAtMs = std.auditAfterCapturedAtMs,
                                                                                auditLoggedAtMs = std.auditLoggedAtMs,
                                                                                auditDateKey = std.auditDateKey
                                                                            )
                                                                        },
                                                                        testTag = "admin_standard_audit_failed_pill_${std.id}"
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                    IconButton(onClick = { editingStandard = std }) {
                                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit standard", tint = TidyPrimaryText, modifier = Modifier.size(20.dp))
                                                    }
                                                    IconButton(onClick = {
                                                        confirmingDeleteTarget = Triple("Daily Standard", std.title) { onDeleteStandard(std.id) }
                                                    }) {
                                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete standard", tint = StatusCoralText, modifier = Modifier.size(20.dp))
                                                    }
                                                }
                                                if (std.isAuditFailedForDate(data.todayIsoDate)) {
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Button(
                                                            onClick = {
                                                                overridingAuditTarget = AuditEvidenceUiModel(
                                                                    itemType = "standard",
                                                                    itemId = std.id,
                                                                    childId = std.childId,
                                                                    title = std.title,
                                                                    auditStatus = std.auditStatusEnum,
                                                                    auditNote = std.auditNote,
                                                                    beforeThumbId = std.auditBeforeThumbId,
                                                                    afterThumbId = std.auditAfterThumbId,
                                                                    beforeCapturedAtMs = std.auditBeforeCapturedAtMs,
                                                                    afterCapturedAtMs = std.auditAfterCapturedAtMs,
                                                                    auditLoggedAtMs = std.auditLoggedAtMs,
                                                                    auditDateKey = std.auditDateKey
                                                                )
                                                            },
                                                            shape = RoundedCornerShape(10.dp),
                                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                            modifier = Modifier
                                                                .heightIn(min = 48.dp)
                                                                .testTag("admin_override_standard_${std.id}")
                                                        ) {
                                                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(Modifier.width(6.dp))
                                                            Text("Admin Override", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (groupedStandards.isEmpty()) {
                            item {
                                TidyEmptyStateCard(
                                    title = "No ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} yet",
                                    subtitle = "Tap New Standard below to build a calm morning, after-school, or evening routine.",
                                    icon = Icons.Rounded.TaskAlt,
                                    iconTint = TidyPrimaryText,
                                    iconContainerColor = StatusPurpleContainer
                                )
                            }
                        }
                        }

                        if (selectedHouseSegment == 2) {
                        item {
                            TemplatePackBannerCard(
                                title = com.example.TidyTerms.TERM_STARTER_REWARDS,
                                subtitle = "Add curated screen ${com.example.TidyTerms.TERM_REWARDS_LOWER}, family outings, or weekend treats in one tap",
                                ctaLabel = "Browse ${com.example.TidyTerms.TERM_REWARDS}",
                                onClick = { templatePackSheetMode = TemplatePackMode.REWARDS },
                                testTag = "admin_open_reward_packs_button"
                            )
                        }

                        if (data.rewards.isEmpty()) {
                            item {
                                TidyEmptyStateCard(
                                    title = "No ${com.example.TidyTerms.TERM_REWARDS_LOWER} added yet",
                                    subtitle = "Add family outings, treats, or screen-time ${com.example.TidyTerms.TERM_REWARDS_LOWER} below for kids to claim.",
                                    icon = Icons.Rounded.CardGiftcard,
                                    iconTint = StatusAmberText,
                                    iconContainerColor = StatusAmberContainer
                                )
                            }
                        } else {
                            items(data.rewards, key = { it.id }) { reward ->
                                val bankedMins = ScreenTimeBankEngine.resolveRewardBankMinutes(reward)
                                TidyCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(reward.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "${reward.categoryEnum.displayName} · ${formatCurrencyPence(reward.costPence, currency)}" +
                                                    (if (bankedMins > 0L) " · +${ScreenTimeBankEngine.formatMinutesLabel(bankedMins)} banked" else ""),
                                                style = MaterialTheme.typography.bodySmall.tabular(),
                                                color = TidyTextSecondary
                                            )
                                        }
                                        IconButton(onClick = { editingReward = reward }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit reward", tint = TidyPrimaryText)
                                        }
                                        IconButton(onClick = {
                                            confirmingDeleteTarget = Triple("Reward", reward.title) { onDeleteReward(reward.id) }
                                        }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete reward", tint = StatusCoralText)
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }

                    // ==================== TAB 3: PARENT INSIGHTS & WEEKLY REPORT ====================
                    3 -> {
                        item {
                            ParentInsightsDashboardSection(
                                data = data,
                                selectedChildFilterId = insightsChildFilterId,
                                onSelectChildFilter = { insightsChildFilterId = it }
                            )
                        }
                        item {
                            val scopedChildren = remember(data.children, insightsChildFilterId) {
                                if (insightsChildFilterId.isNullOrBlank()) data.children
                                else data.children.filter { it.id == insightsChildFilterId }
                            }
                            val careAndGrowthSummary = remember(scopedChildren, data.transactions) {
                                CareAndGrowthEngine.computeMonthlyCareAndGrowthSummary(
                                    children = scopedChildren,
                                    transactions = data.transactions
                                )
                            }
                            ParentInsightsCareAndGrowthCard(
                                summary = careAndGrowthSummary,
                                currencySymbol = currency
                            )
                        }
                        item {
                            PrintAndPdfCenterCard(
                                data = data,
                                selectedChildFilterId = insightsChildFilterId,
                                onPrintChoreChart = onPrintChoreChart,
                                onSaveChoreChartPdf = onSaveChoreChartPdf,
                                onShareChoreChartPdf = onShareChoreChartPdf,
                                onPrintMonthlyStatement = onPrintMonthlyStatement,
                                onSaveMonthlyStatementPdf = onSaveMonthlyStatementPdf,
                                onShareMonthlyStatementPdf = onShareMonthlyStatementPdf
                            )
                        }
                        item {
                            HomeScreenWidgetsCard(
                                data = data,
                                preferredWidgetChildId = preferredWidgetChildId,
                                onSelectWidgetChild = onSelectWidgetChild,
                                onPinKidWidget = onPinKidWidget,
                                onPinParentWidget = onPinParentWidget
                            )
                        }
                        item(key = "insights_share_report") {
                            Button(
                                onClick = { onShareWeeklyReport(insightsChildFilterId) },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("admin_share_weekly_report_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Share Weekly Report", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            }

            // Contextual Material 3 Extended FAB on House tab only
            androidx.compose.animation.AnimatedVisibility(
                visible = selectedTab == 2,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(120)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            ) {
                val (fabLabel, fabTag, fabAction) = when (selectedHouseSegment) {
                    0 -> Triple("New Standard", "parent_create_standard_button") { showCreateStandard = true }
                    1 -> Triple("New Chore", "parent_create_chore_button") { showCreateChore = true }
                    else -> Triple("Add ${com.example.TidyTerms.TERM_REWARD}", "parent_create_reward_button") { showCreateReward = true }
                }
                ExtendedFloatingActionButton(
                    onClick = {
                        haptics.tick()
                        fabAction()
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    text = { Text(fabLabel, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag(fabTag)
                )
            }
        }
        }

        // Dedicated Standalone Admin Bottom Navigation Bar (phones < 600dp)
        if (!useNavigationRail) {
            Surface(
                color = TidyCardWhite,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = TidyHairline, thickness = 0.5.dp)
                    NavigationBar(
                        containerColor = Color.Transparent,
                        tonalElevation = 0.dp,
                        modifier = Modifier.testTag("admin_hq_tab_bar")
                    ) {
                        adminNavDestinations.forEach { (tabId, label, tag) ->
                            val isSelected = selectedTab == tabId
                            val anchorKey = when (tabId) {
                                0 -> AdminTourStep.TODAY.name
                                1 -> AdminTourStep.FAMILY.name
                                2 -> AdminTourStep.HOUSE.name
                                else -> AdminTourStep.INSIGHTS.name
                            }
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = {
                                    haptics.tick()
                                    selectedTab = tabId
                                },
                                icon = { renderNavIcon(tabId, isSelected) },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = TidyPrimaryText,
                                    selectedTextColor = TidyPrimaryText,
                                    unselectedIconColor = TidyTextMuted,
                                    unselectedTextColor = TidyTextMuted,
                                    indicatorColor = TidyNavIndicator
                                ),
                                modifier = Modifier
                                    .spotlightTourAnchor(anchorKey)
                                    .testTag(tag)
                            )
                        }
                    }
                }
            }
        }
    }

    // --- DIALOGS & SHEETS ---

    if (showOverflowMenu) {
        val sheetViewAsChild = data.activeChild ?: data.children.firstOrNull()
        AdminActionsBottomSheet(
            familyName = data.settings.familyName,
            lockedChildName = data.children.firstOrNull { it.id == deviceOwnerChildId }?.name,
            onDismiss = { showOverflowMenu = false },
            onOpenDeviceLockdown = { showDeviceLockdownSheet = true },
            onOpenHouseholdSettings = {
                householdSettingsCategoryName = HouseholdSettingsCategory.ESSENTIALS.name
                autoOpenInviteChildId = null
                showHouseholdSettingsSheet = true
            },
            onOpenEveningSignOff = { showBulkEveningSignOff = true },
            onOpenCardSpend = { showIrlOrGiftDialogMode = 0 },
            onOpenGiftMoney = { showIrlOrGiftDialogMode = 1 },
            onOpenFairSpinner = onOpenFairSpinner,
            onOpenLogIssue = { showLogIssueDialog = true },
            onOpenSpotCheck = { showSpotCheckDialog = true },
            onOpenFeedback = { showParentFeedbackSheet = true },
            onReplayAdminTour = onReplayAdminTour,
            activeChildName = sheetViewAsChild?.name,
            onViewAsChild = sheetViewAsChild?.let { target -> { onViewAsChild(target) } },
            onLockAndHandBack = onExitParentMode
        )
    }

    auditingChildId?.let { childId ->
        val child = data.children.firstOrNull { it.id == childId }
        if (child != null) {
            ChildAuditSheet(
                child = child,
                standards = data.standards.filter { it.childId == child.id },
                activeChores = data.chores.filter {
                    it.claimedByChildId == child.id &&
                        it.statusEnum != ChoreStatus.AVAILABLE &&
                        it.statusEnum != ChoreStatus.PROPOSED
                },
                currencySymbol = currency,
                transactions = data.transactions.filter { it.childId == child.id },
                onToggleExcused = { onToggleChildExcused(child) },
                onVerifyOrFlagStandard = onVerifyOrFlagStandard,
                onQuickApproveChore = { chore -> onApproveChore(chore, child, true, false) },
                onQuickReleaseChore = onReleaseChore,
                onSetAllowancePause = { paused, reason -> onSetChildAllowancePause(child, paused, reason) },
                onIssueAdvanceIou = { title, amt, repay, credit ->
                    onIssueAdvanceIou(child, title, amt, repay, credit)
                },
                onForgiveOrReduceIou = { reduce -> onForgiveOrReduceAdvanceIou(child, reduce) },
                onSetSickFreeze = { days -> onSetChildSickFreeze(child, days) },
                onSetGroundedMode = { untilMs, reason, lockRewards, lockScreenTime ->
                    onSetChildGroundedMode(child, untilMs, reason, lockRewards, lockScreenTime)
                },
                todayDayCode = data.todayDayCode,
                todayIsoDate = data.todayIsoDate,
                onAuditStandardFailure = { std ->
                    auditingChildId = null
                    auditingStandardTarget = std
                },
                onAuditChoreFailure = { chore ->
                    auditingChildId = null
                    auditingChoreTarget = chore
                },
                onViewAsChild = {
                    auditingChildId = null
                    onViewAsChild(child)
                },
                onEditChildProfile = {
                    auditingChildId = null
                    editingChild = child
                },
                onDismiss = { auditingChildId = null }
            )
        }
    }

    if (showBulkEveningSignOff) {
        BulkEveningSignOffSheet(
            children = data.children,
            standards = data.standards,
            chores = data.chores,
            onConfirm = { ids, periodFilter, approveChores ->
                onBulkEveningSignOff(ids, periodFilter, approveChores)
                showBulkEveningSignOff = false
            },
            onDismiss = { showBulkEveningSignOff = false }
        )
    }

    showIrlOrGiftDialogMode?.let { initialMode ->
        IrlCardSpendAndGiftDialog(
            children = data.children,
            settings = data.settings,
            initialMode = initialMode,
            onRecordCardSpend = { child, title, amt, allowAdvance, repay ->
                onRecordIrlCardSpend(child, title, amt, allowAdvance, repay)
                showIrlOrGiftDialogMode = null
            },
            onRecordGiftMoney = { child, occasion, amt, split ->
                onRecordGiftMoney(child, occasion, amt, split)
                showIrlOrGiftDialogMode = null
            },
            onDismiss = { showIrlOrGiftDialogMode = null },
            onRecordCardSpendWithCategory = if (onRecordIrlCardSpendWithCategory != null) {
                { child, title, amt, allowAdvance, repay, category ->
                    onRecordIrlCardSpendWithCategory(child, title, amt, allowAdvance, repay, category)
                    showIrlOrGiftDialogMode = null
                }
            } else null,
            onRecordCardSpendWithSource = if (onRecordIrlCardSpendWithSource != null) {
                { child, title, amt, allowAdvance, repay, category, source ->
                    onRecordIrlCardSpendWithSource(child, title, amt, allowAdvance, repay, category, source)
                    showIrlOrGiftDialogMode = null
                }
            } else null
        )
    }

    approvingPerkProposal?.let { perk ->
        ApprovePerkProposalSheet(
            proposal = perk,
            currencySymbol = currency,
            onApprove = { finalTitle, finalCost, finalCategory ->
                onApprovePerkProposal(perk.id, finalTitle, finalCost, finalCategory)
                approvingPerkProposal = null
            },
            onDismiss = { approvingPerkProposal = null }
        )
    }

    reviewingProposal?.let { proposal ->
        val proposerName = data.children.firstOrNull {
            it.id == proposal.proposedByChildId.ifBlank { proposal.assignedChildId }
        }?.name ?: "Child"
        ReviewChoreProposalDialog(
            chore = proposal,
            proposerName = proposerName,
            currencySymbol = currency,
            onAccept = { finalPence, finalScreenMins, openToAll ->
                onReviewKidChoreProposal(proposal, true, finalPence, finalScreenMins, openToAll, "")
                reviewingProposal = null
            },
            onDecline = { note ->
                onReviewKidChoreProposal(proposal, false, proposal.rewardPence, proposal.screenTimeMinutes, false, note)
                reviewingProposal = null
            },
            onDismiss = { reviewingProposal = null }
        )
    }

    if (showCopyRoutineDialog) {
        CopyRoutineFromSiblingDialog(
            children = data.children,
            standards = data.standards,
            onCopyRoutine = { src, dst ->
                onCopyAllStandardsBetweenChildren(src, dst)
                showCopyRoutineDialog = false
            },
            onDismiss = { showCopyRoutineDialog = false }
        )
    }

    if (showPaydayCeremonyDialog) {
        PaydayCeremonyDialog(
            familyName = data.settings.familyName,
            children = data.children,
            currencySymbol = currency,
            scheduleLabel = data.settings.payoutScheduleEnum.displayName,
            onDismiss = { showPaydayCeremonyDialog = false },
            onSettleBatch = { ids, method, note, onDone ->
                onSettlePaydayBatch(ids, method, note, onDone)
            },
            onShareReceipt = { receiptText -> onSharePaydayReceipt(receiptText) }
        )
    }

    if (showLogIssueDialog) {
        LogIssueDialog(
            children = data.children,
            currencySymbol = currency,
            onDismiss = { showLogIssueDialog = false },
            onLogIssue = { child, title, notes, deduct ->
                onLogIssue(child, title, notes, deduct)
                showLogIssueDialog = false
            }
        )
    }

    if (showSpotCheckDialog) {
        SpotCheckRequestDialog(
            children = data.children,
            onDismiss = { showSpotCheckDialog = false },
            onSendSpotCheck = { child, room, note ->
                onRequestSpotCheck(child, room, note)
                showSpotCheckDialog = false
            }
        )
    }

    sendingBackChore?.let { chore ->
        SendBackReasonDialog(
            title = chore.title,
            onDismiss = { sendingBackChore = null },
            onConfirm = { reason ->
                onSendBackChore(chore, reason)
                sendingBackChore = null
            }
        )
    }

    sendingBackSpot?.let { spot ->
        SendBackReasonDialog(
            title = "${spot.childName}'s ${spot.room}",
            onDismiss = { sendingBackSpot = null },
            onConfirm = { reason ->
                onReviewSpotCheck(spot, false, reason)
                sendingBackSpot = null
            }
        )
    }

    if (showCreateChore || editingChore != null) {
        ChoreEditorDialog(
            initial = editingChore,
            children = data.children,
            currencySymbol = currency,
            onDismiss = { showCreateChore = false; editingChore = null },
            onSave = { id, title, desc, cat, pence, pts, rType, mins, cap, sched, due, assigned, steps, cooldown, rotationIds ->
                if (onSaveChoreWithRotation != null) {
                    onSaveChoreWithRotation(id, title, desc, cat, pence, pts, rType, mins, cap, sched, due, assigned, steps, cooldown, rotationIds)
                } else {
                    onSaveChore(id, title, desc, cat, pence, pts, rType, mins, cap, sched, due, assigned, steps, cooldown)
                }
                showCreateChore = false
                editingChore = null
            },
            onSaveWithScreenTime = if (onSaveChoreWithScreenTime != null) {
                { id, title, desc, cat, pence, pts, rType, mins, cap, sched, due, assigned, steps, cooldown, rotationIds, screenMins ->
                    onSaveChoreWithScreenTime(id, title, desc, cat, pence, pts, rType, mins, cap, sched, due, assigned, steps, cooldown, rotationIds, screenMins)
                    showCreateChore = false
                    editingChore = null
                }
            } else null,
            onSaveWithSchedule = if (onSaveChoreWithSchedule != null) {
                { id, title, desc, cat, pence, pts, rType, mins, cap, sched, due, assigned, steps, cooldown, rotationIds, screenMins, activeDaysMask ->
                    onSaveChoreWithSchedule(id, title, desc, cat, pence, pts, rType, mins, cap, sched, due, assigned, steps, cooldown, rotationIds, screenMins, activeDaysMask)
                    showCreateChore = false
                    editingChore = null
                }
            } else null,
            onSaveWithPhotoProof = if (onSaveChoreWithPhotoProof != null) {
                { id, title, desc, cat, pence, pts, rType, mins, cap, sched, due, assigned, steps, cooldown, rotationIds, screenMins, activeDaysMask, requiresPhoto ->
                    onSaveChoreWithPhotoProof(id, title, desc, cat, pence, pts, rType, mins, cap, sched, due, assigned, steps, cooldown, rotationIds, screenMins, activeDaysMask, requiresPhoto)
                    showCreateChore = false
                    editingChore = null
                }
            } else null,
            onDuplicateToSiblings = { chore, targetIds ->
                onDuplicateChoreToSiblings(chore, targetIds)
            }
        )
    }

    if (showCreateStandard || editingStandard != null) {
        StandardEditorDialog(
            initial = editingStandard,
            defaultChildId = data.activeChild?.id ?: "",
            children = data.children,
            currencySymbol = currency,
            onDismiss = { showCreateStandard = false; editingStandard = null },
            onSave = { id, childId, title, desc, period, steps, school, team, reward, order ->
                onSaveStandard(id, childId, title, desc, period, steps, school, team, reward, order)
                showCreateStandard = false
                editingStandard = null
            },
            onCopyToSiblings = onCopyStandardToSiblings,
            onSaveWithSchedule = if (onSaveStandardWithSchedule != null) {
                { id, childId, title, desc, period, steps, school, team, reward, order, activeDaysMask ->
                    onSaveStandardWithSchedule(id, childId, title, desc, period, steps, school, team, reward, order, activeDaysMask)
                    showCreateStandard = false
                    editingStandard = null
                }
            } else null,
            onSaveWithPhotoProof = if (onSaveStandardWithPhotoProof != null) {
                { id, childId, title, desc, period, steps, school, team, reward, order, activeDaysMask, requiresPhoto ->
                    onSaveStandardWithPhotoProof(id, childId, title, desc, period, steps, school, team, reward, order, activeDaysMask, requiresPhoto)
                    showCreateStandard = false
                    editingStandard = null
                }
            } else null,
            onCopyToSiblingsWithSchedule = onCopyStandardToSiblingsWithSchedule
        )
    }

    if (showCreateReward || editingReward != null) {
        RewardEditorDialog(
            initial = editingReward,
            currencySymbol = currency,
            onDismiss = { showCreateReward = false; editingReward = null },
            onSave = { id, title, desc, cat, cost, icon ->
                onSaveReward(id, title, desc, cat, cost, icon)
                showCreateReward = false
                editingReward = null
            },
            onSaveWithScreenTime = if (onSaveRewardWithScreenTime != null) {
                { id, title, desc, cat, cost, icon, screenMins ->
                    onSaveRewardWithScreenTime(id, title, desc, cat, cost, icon, screenMins)
                    showCreateReward = false
                    editingReward = null
                }
            } else null
        )
    }

    if (showAddChild || editingChild != null) {
        ChildProfileDialog(
            initial = editingChild,
            currencySymbol = currency,
            usedColors = data.children.map { it.avatarColorHex },
            onDismiss = { showAddChild = false; editingChild = null },
            onSave = { name, colorHex, goalName, goalTarget, ageMode ->
                val target = editingChild
                if (target == null) onAddChild(name, colorHex, goalName, goalTarget, ageMode)
                else onUpdateChildProfile(target, name, colorHex, goalName, goalTarget, ageMode)
                showAddChild = false
                editingChild = null
            },
            onSaveWithPhoto = if (onAddChildWithPhoto != null) {
                { name, colorHex, goalName, goalTarget, ageMode, bmp, uri ->
                    onAddChildWithPhoto(name, colorHex, goalName, goalTarget, ageMode, bmp, uri)
                    showAddChild = false
                    editingChild = null
                }
            } else null,
            onSaveWithSchedule = if (onSaveChildWithSchedule != null) {
                { name, colorHex, goalName, goalTarget, ageMode, bmp, uri, morningMin, afterMin, eveningMin ->
                    val target = editingChild
                    onSaveChildWithSchedule(
                        target,
                        name,
                        colorHex,
                        goalName,
                        goalTarget,
                        ageMode,
                        bmp,
                        uri,
                        morningMin,
                        afterMin,
                        eveningMin
                    )
                    showAddChild = false
                    editingChild = null
                }
            } else null,
            onPhotoUpdated = onAvatarUpdated
        )
    }

    if (showNearbyPairingSheet) {
        NearbyPairingSheet(
            isParentHub = true,
            familyName = data.settings.familyName,
            children = data.children,
            initialPeer = nearbyTargetPeer,
            nearbyState = nearbyState,
            onStartParentAdvertising = onStartParentNearbyPairing,
            onStartChildDiscovery = {},
            onConnectToParent = {},
            onAcceptAuth = onAcceptNearbyPairing,
            onRejectAuth = onRejectNearbyPairing,
            onSyncNow = onSyncConnectedPeer,
            onStopAndDismiss = {
                onStopNearbySession()
                showNearbyPairingSheet = false
                nearbyTargetPeer = null
            }
        )
    }

    templatePackSheetMode?.let { mode ->
        TemplatePackBrowserSheet(
            initialMode = mode,
            existingChoreTitles = remember(data.chores) { data.chores.map { it.title }.toSet() },
            existingRewardTitles = remember(data.rewards) { data.rewards.map { it.title }.toSet() },
            currencySymbol = currency,
            onImportChores = { selected ->
                onImportChoreTemplates(selected)
                templatePackSheetMode = null
            },
            onImportRewards = { selected ->
                onImportRewardTemplates(selected)
                templatePackSheetMode = null
            },
            onDismiss = { templatePackSheetMode = null }
        )
    }

    // Native Full-Height Household Settings Sheet (launched from Admin HQ overflow menu)
    if (showHouseholdSettingsSheet) {
        HouseholdSettingsSheet(
            data = data,
            deviceOwnerChildId = deviceOwnerChildId,
            proofStorageBytes = proofStorageBytes,
            driveBackupBusy = driveBackupBusy,
            nearbyState = nearbyState,
            onDismiss = {
                showHouseholdSettingsSheet = false
                autoOpenInviteChildId = null
            },
            onEditChild = { editingChild = it },
            onDeleteChild = onDeleteChild,
            onOpenAddChild = { showAddChild = true },
            onUpdateHouseholdConfig = onUpdateHouseholdConfig,
            onSelectSchoolCalendarRegion = onSelectSchoolCalendarRegion,
            onAddCustomInsetDate = onAddCustomInsetDate,
            onRemoveCustomInsetDate = onRemoveCustomInsetDate,
            onSaveReminders = onSaveReminders,
            onSaveSmartReminders = onSaveSmartReminders,
            onSendTestReminder = onSendTestReminder,
            onShowMessage = onShowMessage,
            onSaveAllowancePack = onSaveAllowancePack,
            onDistributeAllowanceNow = onDistributeAllowanceNow,
            onSaveAutoPayday = onSaveAutoPayday,
            onSetChildCustomWeeklyAllowance = onSetChildCustomWeeklyAllowance,
            onUpdateMoneyRules = onUpdateMoneyRules,
            onSaveSharedFamilyGoal = onSaveSharedFamilyGoal,
            onParentBoostSharedGoal = onParentBoostSharedGoal,
            onCelebrateResetSharedGoal = onCelebrateResetSharedGoal,
            onAddBehaviorPreset = onAddBehaviorPreset,
            onDeleteBehaviorPreset = onDeleteBehaviorPreset,
            onOpenNearbyPairing = { peer ->
                nearbyTargetPeer = peer
                showNearbyPairingSheet = true
            },
            onToggleRemoteResetArmed = onToggleRemoteResetArmed,
            onTriggerImmediateRemoteReset = onTriggerImmediateRemoteReset,
            onRemovePairedDevice = onRemovePairedDevice,
            onSetDeviceOwnerChild = onSetDeviceOwnerChild,
            onToggleCloudBackup = onToggleCloudBackup,
            onToggleCloudAutoSync = onToggleCloudAutoSync,
            onBackupToDriveNow = onBackupToDriveNow,
            onRestoreFromDrive = onRestoreFromDrive,
            onExportLocalVault = onExportLocalVault,
            onImportLocalVault = onImportLocalVault,
            onToggleBiometricUnlock = onToggleBiometricUnlock,
            onRegenerateRecoveryCode = onRegenerateRecoveryCode,
            onUpdatePin = onUpdatePin,
            onRunDailyResetNow = onRunDailyResetNow,
            onClearProofPhotos = onClearProofPhotos,
            onOpenFeedbackSheet = { showParentFeedbackSheet = true },
            onReplayHomeTour = onReplayHomeTour,
            onReplayAdminTour = onReplayAdminTour,
            hasPendingSetupRecoveryCode = hasPendingSetupRecoveryCode,
            onViewPendingRecoveryCode = onViewPendingRecoveryCode,
            onExitParentMode = onExitParentMode,
            onResetAllFamilyData = onResetAllFamilyData,
            resetHouseholdUiState = resetHouseholdUiState,
            onClearResetHouseholdError = onClearResetHouseholdError,
            onResetHouseholdWithOptions = onResetHouseholdWithOptions,
            cloudSession = cloudSession,
            onCloudSignInSuccess = onCloudSignInSuccess,
            onCloudSignInError = onCloudSignInError,
            onMigrateLocalToCloud = onMigrateLocalToCloud,
            onSyncCloudNow = onSyncCloudNow,
            onCreateCloudInvite = onCreateCloudInvite,
            onRevokeCloudInvite = onRevokeCloudInvite,
            onRevokeCloudMember = onRevokeCloudMember,
            onJoinCloudWithCode = onJoinCloudWithCode,
            onSignOutCloud = onSignOutCloud,
            initialCategory = householdSettingsInitialCategory,
            autoOpenInviteChildId = autoOpenInviteChildId,
            onConsumeAutoOpenInvite = { autoOpenInviteChildId = null },
            onEnableCloudAndCreateInvite = onEnableCloudAndCreateInvite,
            onUpdateHouseholdProfile = onUpdateHouseholdProfile
        )
    }

    if (showDeviceLockdownSheet) {
        KidDeviceLockdownSheet(
            children = data.children,
            deviceOwnerChildId = deviceOwnerChildId,
            onSetDeviceOwnerChild = onSetDeviceOwnerChild,
            onDismiss = { showDeviceLockdownSheet = false }
        )
    }

    if (showParentFeedbackSheet) {
        ParentFeedbackSheet(
            onFeedbackNotice = onShowMessage,
            onDismiss = { showParentFeedbackSheet = false }
        )
    }

    // 1-Tap Full-Screen Proof Photo Zoom Viewer Sheet
    zoomedProofEntry?.let { (caption, file) ->
        ProofZoomViewerSheet(
            caption = caption,
            file = file,
            onDismiss = { zoomedProofEntry = null }
        )
    }

    auditingStandardTarget?.let { std ->
        val childName = data.children.firstOrNull { it.id == std.childId }?.name ?: "Child"
        ParentAuditLogDialog(
            itemType = "standard",
            itemId = std.id,
            itemTitle = std.title,
            childName = childName,
            proofStore = proofStore,
            proofVersion = proofVersion,
            onDismiss = { auditingStandardTarget = null },
            onConfirmVoid = { submission ->
                onLogStandardAuditFailure(
                    std,
                    submission.note,
                    submission.beforeProofKey,
                    submission.afterProofKey,
                    submission.beforeCapturedAtMs,
                    submission.afterCapturedAtMs
                )
                auditingStandardTarget = null
            }
        )
    }

    auditingChoreTarget?.let { chore ->
        val targetChildId = chore.claimedByChildId.ifBlank { chore.assignedChildId }
        val childName = data.children.firstOrNull { it.id == targetChildId }?.name ?: "Child"
        ParentAuditLogDialog(
            itemType = "chore",
            itemId = chore.id,
            itemTitle = chore.title,
            childName = childName,
            proofStore = proofStore,
            proofVersion = proofVersion,
            onDismiss = { auditingChoreTarget = null },
            onConfirmVoid = { submission ->
                onLogChoreAuditFailure(
                    chore,
                    submission.note,
                    submission.beforeProofKey,
                    submission.afterProofKey,
                    submission.beforeCapturedAtMs,
                    submission.afterCapturedAtMs
                )
                auditingChoreTarget = null
            }
        )
    }

    inspectingAuditEvidence?.let { evidence ->
        AuditEvidenceViewerDialog(
            evidence = evidence,
            proofStore = proofStore,
            proofVersion = proofVersion,
            onDismiss = { inspectingAuditEvidence = null },
            onParentOverrideClick = {
                inspectingAuditEvidence = null
                overridingAuditTarget = evidence
            }
        )
    }

    overridingAuditTarget?.let { evidence ->
        val childName = data.children.firstOrNull { it.id == evidence.childId }?.name ?: "Child"
        AdminOverrideDialog(
            itemTitle = evidence.title,
            childName = childName,
            currencySymbol = currency,
            onDismiss = { overridingAuditTarget = null },
            onConfirmOverride = { action, bonusPence, bonusPoints, note ->
                val repoAction = when (action) {
                    AuditOverrideAction.VOID_FAILURE -> RepositoryAuditOverrideAction.VOID_FAILURE
                    AuditOverrideAction.MANUAL_APPROVE -> RepositoryAuditOverrideAction.MANUAL_APPROVE
                    AuditOverrideAction.ISSUE_BONUS -> RepositoryAuditOverrideAction.ISSUE_BONUS
                }
                onOverrideAuditFailure(
                    evidence.itemType,
                    evidence.itemId,
                    repoAction,
                    bonusPence,
                    bonusPoints,
                    note
                )
                overridingAuditTarget = null
            }
        )
    }

    confirmingDeleteTarget?.let { (kind, title, action) ->
        AlertDialog(
            onDismissRequest = { confirmingDeleteTarget = null },
            containerColor = TidyCardWhite,
            title = { Text("Delete $kind?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove \"$title\" from your household? Past ledger history won't be erased.",
                    color = TidyTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.confirm()
                        action()
                        confirmingDeleteTarget = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCoralText, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_delete_item_button")
                ) {
                    Text("Delete", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmingDeleteTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    confirmingPaydayChild?.let { child ->
        var partialMode by remember(child.id) { mutableStateOf(false) }
        var partialAmountText by remember(child.id) {
            mutableStateOf(String.format(Locale.US, "%.2f", child.balancePence / 100.0))
        }
        val enteredPence = ((partialAmountText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
        val effectivePayPence = if (partialMode) enteredPence else child.balancePence
        val isFullPayout = !partialMode || effectivePayPence >= child.balancePence
        val canPay = effectivePayPence in 1L..child.balancePence
        val remainingPence = (child.balancePence - effectivePayPence).coerceAtLeast(0L)
        AlertDialog(
            onDismissRequest = { confirmingPaydayChild = null },
            containerColor = TidyCardWhite,
            title = { Text("Pay out ${child.name}?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onPartialPaydayPayoutChild != null && child.balancePence > 0L) {
                        TidyChipRow {
                            TidyFilterChip(
                                label = "Full (${formatCurrencyPence(child.balancePence, currency)})",
                                selected = !partialMode,
                                onClick = { partialMode = false }
                            )
                            TidyFilterChip(
                                label = "Partial Amount",
                                selected = partialMode,
                                onClick = { partialMode = true }
                            )
                        }
                    }
                    if (partialMode) {
                        TidyTextField(
                            value = partialAmountText,
                            onValueChange = { partialAmountText = it },
                            label = "Amount to pay now",
                            prefix = currency,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("payday_partial_amount_input")
                        )
                    }
                    Text(
                        text = if (isFullPayout) {
                            "Settles ${child.name}'s full ${formatCurrencyPence(child.balancePence, currency)} Available Balance and resets their weekly earnings tracker to ${formatCurrencyPence(0L, currency)}."
                        } else {
                            "Pays ${formatCurrencyPence(effectivePayPence.coerceAtLeast(0L), currency)} now, leaving ${formatCurrencyPence(remainingPence, currency)} in ${child.name}'s Available Balance without resetting their weekly tracker."
                        },
                        color = TidyTextSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.confirm()
                        if (isFullPayout) {
                            onPaydayPayoutChild(child)
                        } else {
                            onPartialPaydayPayoutChild?.invoke(child, effectivePayPence)
                        }
                        confirmingPaydayChild = null
                    },
                    enabled = canPay,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_payday_payout_button")
                ) {
                    Text("Pay ${formatCurrencyPence(effectivePayPence.coerceAtLeast(0L), currency)}", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmingPaydayChild = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    val overlayVisible = showAdminTour &&
        !showHouseholdSettingsSheet &&
        !showParentFeedbackSheet &&
        !showDeviceLockdownSheet &&
        zoomedProofEntry == null &&
        auditingStandardTarget == null &&
        auditingChoreTarget == null &&
        inspectingAuditEvidence == null &&
        overridingAuditTarget == null &&
        confirmingDeleteTarget == null &&
        confirmingPaydayChild == null

    SpotlightTourOverlay(
        visible = overlayVisible,
        steps = adminSpotlightSteps,
        currentStepIndex = adminTourStepIndex,
        rectProvider = { step -> adminTourRegistry.rectFor(step.key) },
        overlayTestTag = "admin_tour_overlay",
        cardTestTag = "admin_tour_card",
        stepCounterTestTag = "admin_tour_step_counter",
        titleTestTag = "admin_tour_title",
        bodyTestTag = "admin_tour_body",
        skipTestTag = "admin_tour_skip_button",
        backTestTag = "admin_tour_back_button",
        nextTestTag = "admin_tour_next_button",
        onStepChange = onAdminTourStepChange,
        onSkipAll = onSkipAdminTour,
        onComplete = onCompleteAdminTour
    )
    }
    }
}


