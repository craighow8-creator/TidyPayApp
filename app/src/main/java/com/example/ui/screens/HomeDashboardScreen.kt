package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppealStatus
import com.example.data.BehaviorNotice
import com.example.data.BucketSplitCalculator
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChildAgeMode
import com.example.ui.theme.TidyPayAppearancePreferences
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.DayScheduleType
import com.example.data.FamilyGoalAndAllowanceEngine
import com.example.data.IssueLogItem
import com.example.data.LocalProofStore
import com.example.data.SpotCheckItem
import com.example.data.SpotCheckStatus
import com.example.data.StandardPeriod
import com.example.data.StandardTaskState
import com.example.data.StandardTimeGateStatus
import com.example.data.TidyPayEconomics
import com.example.data.WEEK_DAY_CODES
import com.example.data.formatCurrencyPence
import com.example.data.formatSignedCurrencyPence
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.AgeModePresentation
import com.example.ui.components.AnimatedBalanceText
import com.example.ui.components.ChildAvatarCircle
import com.example.ui.components.CompactEarnedBadgesRow
import com.example.ui.components.CompactSharedFamilyGoalBanner
import com.example.ui.components.HabitDetailBottomSheet
import com.example.ui.components.HabitUndoConfirmDialog
import com.example.ui.components.HomeTourStep
import com.example.ui.components.ChildCareStatusBanner
import com.example.ui.components.LocalProofImage
import com.example.ui.components.StandardsUnlockProgressBar
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyEmptyStateCard
import com.example.ui.components.TidyGroupedCard
import com.example.ui.components.TidyGroupedDivider
import com.example.ui.components.TidyInlineStatus
import com.example.ui.components.TidyTokens
import com.example.ui.components.homeTourAnchor
import com.example.ui.components.parseAvatarColor
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.components.tidyPressScale
import com.example.ui.theme.FinancialLockedContainer
import com.example.ui.theme.FinancialLockedText
import com.example.ui.theme.FinancialPendingContainer
import com.example.ui.theme.FinancialPendingText
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyBlueLight
import com.example.ui.theme.TidyBlueSurfaceTint
import com.example.ui.theme.TidyBonusGold
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardTranslucent
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyMarkerNeutral
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPillNeutral
import com.example.ui.theme.TidyStreakOrange
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import com.example.ui.theme.TidyTrackNeutral
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import com.example.ui.theme.TidyGoldText
import com.example.ui.theme.TidyOrangeText

private val WEEK_DAY_LABELS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

private fun computeWeekSlotIsoDates(todayIsoDate: String, todayIndex: Int): List<String> {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val baseDate = runCatching { fmt.parse(todayIsoDate) }.getOrNull() ?: Date()
    return List(7) { idx ->
        val cal = Calendar.getInstance().apply {
            time = baseDate
            add(Calendar.DAY_OF_YEAR, idx - todayIndex)
        }
        fmt.format(cal.time)
    }
}

private fun formatEpochToIsoDate(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMs))
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun HomeDashboardScreen(
    data: TidyPayDashboardData,
    canEditActiveChild: Boolean,
    isKidLockedDevice: Boolean = false,
    proofStore: LocalProofStore,
    proofVersion: Int,
    onProofUpdated: () -> Unit,
    onSwitchChildClick: () -> Unit,
    onParentLockClick: () -> Unit,
    onToggleStandard: (DailyStandard) -> Unit,
    onSetStandardState: ((DailyStandard, StandardTaskState) -> Unit)? = null,
    onOpenDailyStandards: () -> Unit,
    onOpenCalendarHistory: () -> Unit,
    onOpenEarningsBreakdown: () -> Unit,
    onOpenEarnTab: () -> Unit,
    onOpenSavingsTab: () -> Unit = {},
    onOpenPerksTab: () -> Unit = {},
    onSharePaydaySummary: () -> Unit,
    onSubmitSpotCheck: (String, Long) -> Unit,
    onSubmitIssueAppeal: (String, String) -> Unit,
    onDismissNotice: (String) -> Unit,
    onOpenFairSpinner: () -> Unit = {},
    onSuggestJob: () -> Unit = {},
    isSetupPreview: Boolean = false,
    onAddFirstChildClick: () -> Unit = {},
    onLinkDeviceClick: () -> Unit = {},
    deepLinkFocusItemType: String? = null,
    deepLinkFocusItemId: String? = null,
    deepLinkFocusTick: Int = 0,
    onConsumeDeepLinkFocus: () -> Unit = {},
    onCompleteAllToday: (() -> Unit)? = null,
    onStandardProofAttached: ((DailyStandard, String) -> Unit)? = null
) {
    val activeChild = data.activeChild ?: return
    val homeContext = LocalContext.current
    val showSiblingLeaderboard by TidyPayAppearancePreferences
        .observeShowSiblingLeaderboard(homeContext)
        .collectAsStateWithLifecycle()
    val ageUi = remember(activeChild.ageModeEnum) { AgeModePresentation.forMode(activeChild.ageModeEnum) }
    val currency = data.settings.currencySymbol
    val standards = data.activeChildStandards
    val completedCount = standards.count { it.completedToday }
    val allStandardsDone = standards.isNotEmpty() && completedCount == standards.size
    val alreadyClaimedToday = activeChild.weekCompletedDays.contains(data.todayDayCode) ||
        activeChild.completedDateKeys.contains(data.todayIsoDate)
    val effectiveStreak = data.effectiveStreakFor(activeChild)
    val cashoutUnlocked = data.isCashoutUnlocked(activeChild)
    val unlockDaysReq = data.settings.standardsUnlockDays.toInt()
    val totalFocusPotentialPence = remember(standards) { standards.sumOf { it.rewardPence } }
    val activeRewards = remember(data.rewards) { data.rewards.filter { it.active } }
    val affordableRewardsCount = remember(activeRewards, activeChild.balancePence) {
        activeRewards.count { it.costPence <= activeChild.balancePence }
    }
    val goalTarget = activeChild.savingsGoalTargetPence.coerceAtLeast(100L)
    val goalFraction = (activeChild.savedGoalPence.toFloat() / goalTarget.toFloat()).coerceIn(0f, 1f)
    val goalPercent = (goalFraction * 100f).roundToInt()

    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var selectedStandardIdForDetail by remember { mutableStateOf<String?>(null) }
    var pendingUndoStandardId by remember { mutableStateOf<String?>(null) }
    var spotCameraError by remember { mutableStateOf<String?>(null) }
    var standardCameraError by remember { mutableStateOf<String?>(null) }
    var pendingPhotoStandard by remember { mutableStateOf<DailyStandard?>(null) }
    var inspectingAuditEvidence by remember { mutableStateOf<com.example.ui.components.AuditEvidenceUiModel?>(null) }

    val childActionNeededItems = remember(
        activeChild,
        standards,
        data.chores,
        data.activeChildSentBackChores,
        data.todayIsoDate,
        proofVersion
    ) {
        if (isSetupPreview) emptyList()
        else buildChildActionNeededItems(
            activeChild = activeChild,
            standards = standards,
            allChores = data.chores,
            sentBackChores = data.activeChildSentBackChores,
            todayIsoDate = data.todayIsoDate,
            proofStore = proofStore
        )
    }

    LaunchedEffect(deepLinkFocusTick, deepLinkFocusItemType, deepLinkFocusItemId, standards, data.chores) {
        val targetId = deepLinkFocusItemId
        if (deepLinkFocusTick <= 0 || targetId.isNullOrBlank()) return@LaunchedEffect
        when (deepLinkFocusItemType) {
            "standard" -> {
                val std = standards.firstOrNull { it.id == targetId }
                if (std != null) {
                    if (std.isAuditFailed) {
                        inspectingAuditEvidence = std.toAuditEvidence()
                    } else {
                        selectedStandardIdForDetail = std.id
                    }
                    onConsumeDeepLinkFocus()
                }
            }
            "chore" -> {
                val chore = data.chores.firstOrNull { it.id == targetId }
                if (chore != null) {
                    if (chore.isAuditFailed) {
                        inspectingAuditEvidence = chore.toAuditEvidence(activeChild.id)
                    } else {
                        onOpenEarnTab()
                    }
                    onConsumeDeepLinkFocus()
                }
            }
            else -> onConsumeDeepLinkFocus()
        }
    }

    val applyStandardState: (DailyStandard, StandardTaskState) -> Unit = { std, target ->
        haptics.performHapticFeedback(
            if (target == StandardTaskState.COMPLETED) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
        )
        if (onSetStandardState != null) {
            onSetStandardState(std, target)
        } else {
            onToggleStandard(std)
        }
    }

    val spotCameraController = com.example.ui.components.rememberLiveCameraCaptureController(
        proofStore = proofStore,
        onCaptured = {
            spotCameraError = null
            onProofUpdated()
        },
        onError = { msg -> spotCameraError = msg }
    )

    val standardCameraController = com.example.ui.components.rememberLiveCameraCaptureController(
        proofStore = proofStore,
        onCaptured = { result ->
            val targetStd = pendingPhotoStandard
            pendingPhotoStandard = null
            standardCameraError = null
            onProofUpdated()
            if (targetStd != null) {
                onStandardProofAttached?.invoke(targetStd, result.proofKey)
            }
        },
        onError = { msg ->
            pendingPhotoStandard = null
            standardCameraError = msg
        }
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TidyCanvas),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .testTag("home_dashboard_list"),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // 1) Clean Identity Top Bar: Greeting Title Left, Circular Profile Avatar Right (no bell or parent badge)
            item(key = "home_top_bar") {
                val topBarHaptics = rememberTidyHaptics()
                val displayName = remember(activeChild.name) {
                    val trimmed = activeChild.name.trim()
                    if (trimmed.isEmpty()) "Friend"
                    else trimmed.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isSetupPreview) "Hi there" else "Hi, $displayName",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                            .semantics { heading() }
                            .testTag("home_greeting_title")
                    )

                    // Right: Circular Profile Photo Avatar (>= 48.dp touch target)
                    // Single tap opens Profile sheet; long-press discreetly unlocks Parent Mode PIN/Biometrics.
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .semantics {
                                role = Role.Button
                                contentDescription = if (isKidLockedDevice) {
                                    "$displayName profile photo. Double tap to edit photo, long press for parent unlock."
                                } else {
                                    "$displayName profile and family menu. Double tap to open, long press for parent unlock."
                                }
                            }
                            .combinedClickable(
                                onClickLabel = if (isKidLockedDevice) "Open my profile" else "Open profile and family",
                                onLongClickLabel = "Unlock Admin HQ",
                                onClick = {
                                    topBarHaptics.tick()
                                    onSwitchChildClick()
                                },
                                onLongClick = {
                                    topBarHaptics.confirm()
                                    onParentLockClick()
                                }
                            )
                            .homeTourAnchor(HomeTourStep.PROFILE_ADMIN)
                            .testTag("home_switch_child_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        ChildAvatarCircle(
                            initial = activeChild.displayInitial,
                            colorHex = activeChild.avatarColorHex,
                            size = 36.dp,
                            childId = activeChild.id
                        )
                    }
                }
            }

            // 2) Neutral Translucent 3-Component Balance Hero Card (Header -> Spendable/Saved Value -> Progress Footer)
            item(key = "home_balance_hero") {
                val heroPendingPence = remember(data.chores, activeChild.id) {
                    data.chores
                        .filter { it.claimedByChildId == activeChild.id && it.statusEnum == com.example.data.ChoreStatus.AWAITING_APPROVAL }
                        .sumOf { it.rewardPence }
                }
                val isZeroDayStarter = !cashoutUnlocked && activeChild.weekCompletedDays.isEmpty()
                Surface(
                    shape = RoundedCornerShape(TidyTokens.CardRadius),
                    color = TidyCardWhite,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .homeTourAnchor(HomeTourStep.BALANCE)
                        .testTag("home_balance_hero_card")
                ) {
                    val isLargeFont = LocalDensity.current.fontScale >= 1.35f
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(TidyTokens.HeroCardPadding),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Component 1: Quiet Balance Label + restrained status indicator
                        val heroStatusLabel = when {
                            cashoutUnlocked -> "Cashout ready"
                            isZeroDayStarter -> "Start Day 1 of $unlockDaysReq"
                            else -> "${activeChild.weekCompletedDays.size}/$unlockDaysReq days"
                        }
                        val heroStatusAccent = when {
                            cashoutUnlocked -> TidyEmeraldOnContainer
                            isZeroDayStarter -> TidyPrimaryText
                            else -> FinancialPendingText
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = ageUi.balanceLabel.uppercase(Locale.getDefault()),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.7.sp,
                                color = TidyTextMuted,
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .testTag("home_balance_label")
                            )
                            TidyInlineStatus(
                                label = heroStatusLabel,
                                accentColor = heroStatusAccent
                            )
                        }

                        // Component 2: Primary Spendable Balance + Neutral 1.dp Saved Mini-Tile
                        val subtitleLine = when {
                            heroPendingPence > 0L -> "Pending ${formatCurrencyPence(heroPendingPence, currency)} · Payday ${data.settings.payoutScheduleEnum.shortLabel}"
                            ageUi.showEncouragingExplorerBanner -> ageUi.homeGreetingSubtitle
                            else -> "Payday · ${data.settings.payoutScheduleEnum.shortLabel}"
                        }
                        val savedMiniTile: @Composable (Modifier) -> Unit = { tileMod ->
                            Surface(
                                shape = RoundedCornerShape(TidyTokens.SubCardRadius),
                                color = TidySurfaceSubtle,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = tileMod
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(TidyTokens.SubCardRadius))
                                    .clickable { onOpenSavingsTab() }
                                    .testTag("home_vault_mini_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Savings,
                                        contentDescription = null,
                                        tint = FinancialLockedText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Saved",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = FinancialLockedText
                                        )
                                        AnimatedBalanceText(
                                            amountPence = activeChild.savedGoalPence,
                                            currencySymbol = currency,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TidyNavyDeep
                                        )
                                    }
                                }
                            }
                        }

                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val stackBalanceAndSaved = maxWidth < 340.dp || isLargeFont || LocalDensity.current.fontScale >= 1.25f
                            if (stackBalanceAndSaved) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AnimatedBalanceText(
                                        amountPence = activeChild.balancePence,
                                        currencySymbol = currency,
                                        style = MaterialTheme.typography.displayLarge,
                                        color = TidyNavyDeep
                                    )
                                    Text(
                                        text = subtitleLine,
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        color = if (heroPendingPence > 0L) FinancialPendingText else TidyTextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    savedMiniTile(Modifier.fillMaxWidth())
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        AnimatedBalanceText(
                                            amountPence = activeChild.balancePence,
                                            currencySymbol = currency,
                                            style = MaterialTheme.typography.displayLarge,
                                            color = TidyNavyDeep
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = subtitleLine,
                                            style = MaterialTheme.typography.bodySmall.tabular(),
                                            color = if (heroPendingPence > 0L) FinancialPendingText else TidyTextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    savedMiniTile(Modifier)
                                }
                            }
                        }

                        // Component 3: Standards Unlock Progress Footer -> taps to Earnings Breakdown Sheet
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenEarningsBreakdown() }
                                .padding(vertical = 2.dp)
                                .testTag("home_progress_breakdown_trigger")
                        ) {
                            if (ageUi.showCapMathOnHero) {
                                StandardsUnlockProgressBar(
                                    completedDaysCount = activeChild.weekCompletedDays.size,
                                    requiredUnlockDays = unlockDaysReq,
                                    weeklyEarnedPence = activeChild.weeklyEarnedPence,
                                    weeklyCapPence = data.settings.weeklyBudgetPence,
                                    cashoutUnlocked = cashoutUnlocked,
                                    currencySymbol = currency
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = TidySurfaceSubtle,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("home_explorer_quest_banner")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = if (cashoutUnlocked) TidyEmeraldOnContainer else TidyPrimaryText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (cashoutUnlocked) {
                                                "All $unlockDaysReq Star Days unlocked"
                                            } else {
                                                "${activeChild.weekCompletedDays.size} of $unlockDaysReq Star Days earned this week"
                                            },
                                            style = MaterialTheme.typography.labelLarge.tabular(),
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (cashoutUnlocked) TidyEmeraldOnContainer else TidyNavyDeep
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2b) Calm Care & Boundaries Status Banner (Sick Day Freeze / Grounded Mode)
            if (activeChild.isSickFrozenToday(data.todayIsoDate) || activeChild.isGroundedActive()) {
                item(key = "home_care_status_banner") {
                    ChildCareStatusBanner(
                        child = activeChild,
                        todayIsoDate = data.todayIsoDate,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // 2c) Inline "Action Needed" Alert Banner directly above Today's Focus (hidden when clear)
            if (childActionNeededItems.isNotEmpty()) {
                item(key = "home_action_needed_banner") {
                    Spacer(modifier = Modifier.height(16.dp))
                    ChildActionNeededBanner(
                        items = childActionNeededItems,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        onItemClick = { item ->
                            when {
                                item.auditEvidence != null -> inspectingAuditEvidence = item.auditEvidence
                                item.itemType == "standard" -> selectedStandardIdForDetail = item.itemId
                                else -> onOpenEarnTab()
                            }
                        }
                    )
                }
            }

            // 3) "Today's Focus" Directly Below Hero — Primary Hero Viewport Stays Uncluttered
            item(key = "home_todays_focus") {
                Spacer(modifier = Modifier.height(20.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .homeTourAnchor(HomeTourStep.STANDARDS)
                ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = ageUi.focusSectionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyNavyDeep,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .semantics { heading() }
                            .testTag("home_focus_section_title")
                    )
                    if (standards.isNotEmpty()) {
                        Text(
                            text = if (totalFocusPotentialPence > 0L) {
                                "${standards.size} tasks · ${formatCurrencyPence(totalFocusPotentialPence, currency)}"
                            } else {
                                "$completedCount/${standards.size} done"
                            },
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = TidyTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                if (standards.isEmpty()) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        if (isSetupPreview) {
                            Surface(
                                shape = RoundedCornerShape(TidyTokens.CardRadius),
                                color = TidyCardWhite,
                                border = BorderStroke(1.dp, TidyTintBorder),
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("first_run_role_choice_card")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = StatusPurpleContainer,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.TaskAlt,
                                                contentDescription = null,
                                                tint = TidyPrimaryText,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "How will this phone be used?",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TidyNavyDeep
                                    )
                                    Text(
                                        text = "Start a new family household as a parent, or join an existing family on a child or co-parent device.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TidyTextSecondary,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Button(
                                        onClick = onAddFirstChildClick,
                                        shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 54.dp)
                                            .testTag("first_run_setup_family_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonAdd,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.Start
                                        ) {
                                            Text(
                                                text = "Set up a new family",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Parent · Routines, jobs & pocket money",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = onLinkDeviceClick,
                                        shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                                        border = BorderStroke(1.2.dp, TidyPrimaryText.copy(alpha = 0.4f)),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 54.dp)
                                            .testTag("first_run_link_device_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCodeScanner,
                                            contentDescription = null,
                                            tint = TidyPrimaryText,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.Start
                                        ) {
                                            Text(
                                                text = "Link this device to a family",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = TidyPrimaryText
                                            )
                                            Text(
                                                text = "Child or Co-Parent · Scan QR or invite token",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TidyTextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            TidyEmptyStateCard(
                                title = "All clear for today",
                                subtitle = "Your daily checklist is quiet right now. Pitch an extra job to earn pocket money.",
                                icon = Icons.Rounded.TaskAlt,
                                iconTint = TidyPrimaryText,
                                iconContainerColor = StatusPurpleContainer,
                                actionLabel = "Suggest a Job",
                                actionTestTag = "empty_home_habits_cta",
                                onActionClick = onSuggestJob
                            )
                        }
                    }
                } else {
                    TidyGroupedCard(
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        val visibleStandards = standards.take(4)
                        visibleStandards.forEachIndexed { idx, std ->
                            androidx.compose.runtime.key(std.id) {
                                val timeGate = data.timeGateFor(std)
                                val missingRequiredProof = remember(std.id, std.requiresPhotoProof, std.verifiedByParent, std.isAuditFailed, proofVersion) {
                                    std.requiresPhotoProof &&
                                        !std.verifiedByParent &&
                                        !std.isAuditFailed &&
                                        proofStore.getProofFileIfExists(LocalProofStore.standardProofKey(std.id)) == null
                                }
                                V3FocusTaskRow(
                                    standard = std,
                                    currencySymbol = currency,
                                    canEdit = canEditActiveChild,
                                    timeGate = timeGate,
                                    missingRequiredProof = missingRequiredProof,
                                    onOpenDetails = {
                                        if (std.isAuditFailed) {
                                            inspectingAuditEvidence = std.toAuditEvidence()
                                        } else {
                                            selectedStandardIdForDetail = std.id
                                        }
                                    },
                                    onStart = { applyStandardState(std, StandardTaskState.IN_PROGRESS) },
                                    onMarkDone = { applyStandardState(std, StandardTaskState.COMPLETED) },
                                    onRequestUndo = { pendingUndoStandardId = std.id }
                                )
                                if (idx < visibleStandards.lastIndex || standards.size > 4) {
                                    TidyGroupedDivider(startIndent = 66.dp)
                                }
                            }
                        }
                        if (standards.size > 4) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { onOpenDailyStandards() }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .testTag("home_standards_more_row"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "+${standards.size - 4} more ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TidyPrimaryText
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "View all ${com.example.TidyTerms.TERM_DAILY_STANDARDS}",
                                    tint = TidyPrimaryText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (!isSetupPreview) {
                    Spacer(modifier = Modifier.height(10.dp))

                    val readyToClaim = standards.isNotEmpty() && allStandardsDone && !alreadyClaimedToday
                    val claimedAll = standards.isNotEmpty() && allStandardsDone && alreadyClaimedToday

                    if (readyToClaim) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(TidyTokens.ButtonRadius))
                                .background(TidyEmerald)
                                .clickable {
                                    if (onCompleteAllToday != null) {
                                        onCompleteAllToday()
                                    } else {
                                        onOpenDailyStandards()
                                    }
                                }
                                .padding(vertical = 12.dp)
                                .testTag("complete_standards_cta"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Claim Today's Standards Reward",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                            color = TidyCardWhite,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(TidyTokens.ButtonRadius))
                                .clickable { onOpenDailyStandards() }
                                .testTag("complete_standards_cta")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when {
                                        standards.isEmpty() -> "Open Daily Standards Checklist"
                                        claimedAll -> "All Today's Standards Done"
                                        else -> "Open full checklist ($completedCount/${standards.size})"
                                    },
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (claimedAll) TidyEmeraldOnContainer else TidyPrimaryText
                                )
                                if (!claimedAll) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = TidyPrimaryText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }

            // 4) Secondary Status, Alerts & Streaks Zone — Relocated Below Today's Focus
            val hasAccountAdvisories = ageUi.showFinancialTelemetryPill || activeChild.hasActiveAdvance || activeChild.allowancePaused
            if (hasAccountAdvisories) {
                item(key = "home_secondary_status_row") {
                    Spacer(modifier = Modifier.height(16.dp))
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("home_secondary_status_row"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (ageUi.showFinancialTelemetryPill) {
                            val capPence = data.settings.weeklyBudgetPence.coerceAtLeast(100L)
                            val capPct = ((activeChild.weeklyEarnedPence.toFloat() / capPence.toFloat()) * 100f)
                                .roundToInt()
                                .coerceIn(0, 999)
                            val yieldPart = if (data.settings.savingsInterestRateBps > 0) {
                                " · ${BucketSplitCalculator.formatInterestRatePercent(data.settings.savingsInterestRateBps)}/wk"
                            } else ""
                            StatusPill(
                                label = "Weekly cap $capPct%$yieldPart",
                                containerColor = TidySurfaceSubtle,
                                contentColor = TidyPrimaryText,
                                modifier = Modifier.testTag("home_teen_telemetry_pill")
                            )
                        }
                        if (activeChild.hasActiveAdvance) {
                            StatusPill(
                                label = "IOU ${formatCurrencyPence(activeChild.advanceOwedPence, currency)}",
                                containerColor = TidySurfaceSubtle,
                                contentColor = StatusAmberText,
                                modifier = Modifier.testTag("home_iou_pill")
                            )
                        }
                        if (activeChild.allowancePaused) {
                            StatusPill(
                                label = "Allowance Paused",
                                containerColor = TidySurfaceSubtle,
                                contentColor = StatusCoralText,
                                modifier = Modifier.testTag("home_allowance_paused_pill")
                            )
                        }
                    }
                }
            }

            // Contextual School Calendar Mode Notice (Holiday Mode / INSET Day / Weekend)
            if (data.dayCalendarContext.hideSchoolOnlyHabits) {
                item(key = "home_calendar_mode_notice") {
                    val calCtx = data.dayCalendarContext
                    val accentColor = when (calCtx.dayType) {
                        DayScheduleType.SCHOOL_HOLIDAY -> StatusAmberText
                        DayScheduleType.INSET_DAY -> StatusPurpleText
                        else -> TidyEmeraldOnContainer
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(TidyTokens.SubCardRadius),
                        color = TidyCardWhite,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("home_calendar_mode_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${calCtx.dayType.badgeLabel} · ${calCtx.title}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = if (data.hiddenSchoolStandardsCount > 0) {
                                    "${data.hiddenSchoolStandardsCount} school ${if (data.hiddenSchoolStandardsCount == 1) com.example.TidyTerms.TERM_DAILY_STANDARD_LOWER else com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} paused today"
                                } else {
                                    calCtx.detail
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyTextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Read-Only Mode Notice if phone is assigned to another child
            if (!canEditActiveChild) {
                item(key = "home_read_only_notice") {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(TidyTokens.SubCardRadius),
                        color = StatusAmberContainer,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = StatusAmberText, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Viewing ${activeChild.name} in read-only mode (device assigned to another child).",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusAmberText
                            )
                        }
                    }
                }
            }

            // Payday Summary Card with Sharesheet
            if (data.isPaydayDay && activeChild.balancePence > 0L) {
                item(key = "home_payday_summary") {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(TidyTokens.CardRadius),
                        color = TidyCardWhite,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = TidyPayEconomics.paydayBannerTitle(data.settings.payoutScheduleEnum),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TidyEmeraldOnContainer
                                )
                                Text(
                                    text = "${formatCurrencyPence(activeChild.balancePence, currency)} ${com.example.TidyTerms.TERM_AVAILABLE_SHORT.lowercase()} · ${if (cashoutUnlocked) "Unlocked" else "Complete ${com.example.TidyTerms.TERM_STANDARDS_LOWER} to unlock"}",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = TidyTextSecondary
                                )
                            }
                            OutlinedButton(
                                onClick = onSharePaydaySummary,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, TidyTintBorder),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("home_share_payday_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, tint = TidyEmeraldOnContainer, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share", color = TidyEmeraldOnContainer, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // Active Spot Check Request Banner(s)
            data.activeChildSpotChecks.forEach { spot ->
                item(key = "spot_${spot.id}") {
                    Spacer(modifier = Modifier.height(12.dp))
                    SpotCheckChildBanner(
                        spot = spot,
                        canEdit = canEditActiveChild,
                        proofFile = remember(spot.id, proofVersion) {
                            proofStore.getProofFileIfExists(LocalProofStore.spotCheckPhotoKey(spot.id, 0))
                        },
                        cameraError = spotCameraError,
                        onTakePhoto = {
                            spotCameraError = null
                            spotCameraController.launch(LocalProofStore.spotCheckPhotoKey(spot.id, 0))
                        },
                        onSubmit = { count -> onSubmitSpotCheck(spot.id, count) }
                    )
                }
            }

            // Logged Issues & Child Appeal Banner(s)
            data.activeChildIssues.forEach { issue ->
                item(key = "issue_${issue.id}") {
                    Spacer(modifier = Modifier.height(12.dp))
                    IssueChildAppealBanner(
                        issue = issue,
                        currencySymbol = currency,
                        canEdit = canEditActiveChild,
                        onSubmitAppeal = { note -> onSubmitIssueAppeal(issue.id, note) }
                    )
                }
            }

            // Behaviour Notices (dismissible with OK)
            data.activeChildNotices.take(3).forEach { notice ->
                item(key = "notice_${notice.id}") {
                    Spacer(modifier = Modifier.height(10.dp))
                    BehaviorNoticeBanner(
                        notice = notice,
                        currencySymbol = currency,
                        onDismiss = { onDismissNotice(notice.id) }
                    )
                }
            }

            // Compact Progressive-Disclosure Streak & History Trigger (Detailed chain & calendar live in StandardsHistorySheet)
            item(key = "home_streak_history") {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(TidyTokens.SubCardRadius),
                    color = TidyCardWhite,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(TidyTokens.SubCardRadius))
                        .clickable { onOpenCalendarHistory() }
                        .testTag("home_streak_history_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = if (effectiveStreak > 0) TidyOrangeText else TidyTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (effectiveStreak > 0) {
                                    "${effectiveStreak}-Day Streak"
                                } else {
                                    "Streak & ${com.example.TidyTerms.TERM_STANDARDS_HISTORY}"
                                },
                                style = MaterialTheme.typography.titleSmall.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = TidyNavyDeep,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "View History",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyPrimaryText,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = TidyPrimaryText,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            // Compact Earned Milestone Badges Strip (below Today's Focus)
            if (activeChild.earnedBadgeIds.isNotEmpty() || data.effectiveStreakFor(activeChild) >= 3L || activeChild.savedGoalPence >= 500L) {
                item(key = "home_earned_badges") {
                    Spacer(modifier = Modifier.height(12.dp))
                    CompactEarnedBadgesRow(
                        child = activeChild,
                        effectiveStreakDays = data.effectiveStreakFor(activeChild),
                        transactions = data.transactions,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        currencySymbol = currency
                    )
                }
            }

            // Compact Shared Family Goal Progress Banner (below Today's Focus)
            if (FamilyGoalAndAllowanceEngine.isSharedGoalVisible(data.settings)) {
                item(key = "home_shared_family_goal") {
                    Spacer(modifier = Modifier.height(12.dp))
                    CompactSharedFamilyGoalBanner(
                        settings = data.settings,
                        ageUi = ageUi,
                        onClick = onOpenSavingsTab
                    )
                }
            }

            // 5) Vertically Stacked Full-Width "Savings & Goals" Cards
            item(key = "home_savings_goals") {
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Savings & Goals",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyNavyDeep,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "View All",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyPrimaryText,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenSavingsTab() }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Savings Card
                    val savingsInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(TidyTokens.CardRadius),
                        color = TidyCardWhite,
                        tonalElevation = 0.dp,
                        shadowElevation = TidyTokens.CardElevation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .tidyPressScale(savingsInteraction, pressedScale = 0.99f)
                            .clip(RoundedCornerShape(TidyTokens.CardRadius))
                            .clickable(
                                interactionSource = savingsInteraction,
                                indication = androidx.compose.material3.ripple(),
                                onClick = onOpenSavingsTab
                            )
                            .testTag("home_savings_quick_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(StatusPurpleContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Savings,
                                        contentDescription = null,
                                        tint = StatusPurpleText,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                ) {
                                    Text(
                                        text = activeChild.savingsGoalName.ifBlank { "Savings Vault" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TidyNavyDeep,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${formatCurrencyPence(activeChild.savedGoalPence, currency)} / ${formatCurrencyPence(goalTarget, currency)}",
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        color = TidyTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "$goalPercent% saved",
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = TidyPrimaryText,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = TidyMarkerNeutral,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(TidyTrackNeutral)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(goalFraction.coerceAtLeast(if (activeChild.savedGoalPence > 0L) 0.08f else 0f))
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(TidyPrimaryText)
                                )
                            }
                        }
                    }

                    // Rewards Card
                    val rewardsInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(TidyTokens.CardRadius),
                        color = TidyCardWhite,
                        tonalElevation = 0.dp,
                        shadowElevation = TidyTokens.CardElevation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 68.dp)
                            .tidyPressScale(rewardsInteraction, pressedScale = 0.99f)
                            .clip(RoundedCornerShape(TidyTokens.CardRadius))
                            .clickable(
                                interactionSource = rewardsInteraction,
                                indication = androidx.compose.material3.ripple(),
                                onClick = onOpenPerksTab
                            )
                            .testTag("home_perks_quick_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(StatusAmberContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CardGiftcard,
                                    contentDescription = null,
                                    tint = TidyOrangeText,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Text(
                                    text = com.example.TidyTerms.TERM_REWARDS,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TidyNavyDeep,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = when {
                                        affordableRewardsCount > 0 -> "$affordableRewardsCount Ready to Claim"
                                        activeRewards.isNotEmpty() -> "${activeRewards.size} ${com.example.TidyTerms.TERM_REWARDS} in Shop"
                                        else -> "Explore ${com.example.TidyTerms.TERM_REWARDS}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = if (affordableRewardsCount > 0) "Claim" else "Browse",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = StatusAmberText,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = TidyMarkerNeutral,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 6) Opt-in Sibling Leaderboard & Fair Turn Spinner (hidden for Teens)
            if (data.children.size >= 2 && showSiblingLeaderboard) {
                item(key = "home_sibling_rivalry") {
                    Spacer(modifier = Modifier.height(16.dp))
                    SiblingRivalryCard(
                        children = data.children,
                        data = data,
                        currencySymbol = currency
                    )
                }
            }
            if (data.children.size >= 2 && activeChild.ageModeEnum != ChildAgeMode.TEEN) {
                item(key = "home_fair_spinner") {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(TidyTokens.CardRadius),
                        color = TidyCardWhite,
                        shadowElevation = TidyTokens.CardElevation,
                        onClick = onOpenFairSpinner,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .heightIn(min = 56.dp)
                            .testTag("home_fair_spinner_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(StatusPurpleContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Casino,
                                    contentDescription = null,
                                    tint = StatusPurpleText,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Fair Turn Spinner",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TidyNavyDeep
                                )
                                Text(
                                    text = "Spin to settle front seat, movie pick, or chores fairly.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyTextSecondary
                                )
                            }
                            StatusPill(
                                label = "Spin",
                                containerColor = StatusPurpleContainer,
                                contentColor = StatusPurpleText
                            )
                        }
                    }
                }
            }
        }
    }

    val selectedStandardForDetail = remember(selectedStandardIdForDetail, standards) {
        selectedStandardIdForDetail?.let { id -> standards.firstOrNull { it.id == id } }
    }
    if (selectedStandardForDetail != null) {
        val detailProofFile = remember(selectedStandardForDetail.id, proofVersion) {
            proofStore.getProofFileIfExists(LocalProofStore.standardProofKey(selectedStandardForDetail.id))
        }
        HabitDetailBottomSheet(
            standard = selectedStandardForDetail,
            currencySymbol = currency,
            canEdit = canEditActiveChild,
            proofFile = detailProofFile,
            timeGate = data.timeGateFor(selectedStandardForDetail),
            onStart = { applyStandardState(selectedStandardForDetail, StandardTaskState.IN_PROGRESS) },
            onMarkDone = { applyStandardState(selectedStandardForDetail, StandardTaskState.COMPLETED) },
            onResetToStart = { applyStandardState(selectedStandardForDetail, StandardTaskState.NOT_STARTED) },
            onRequestUndoCompleted = { pendingUndoStandardId = selectedStandardForDetail.id },
            onOpenFullChecklist = onOpenDailyStandards,
            onDismiss = {
                standardCameraError = null
                selectedStandardIdForDetail = null
            },
            onTakePhotoProof = {
                pendingPhotoStandard = selectedStandardForDetail
                standardCameraError = null
                standardCameraController.launch(LocalProofStore.standardProofKey(selectedStandardForDetail.id))
            },
            cameraError = standardCameraError
        )
    }

    if (inspectingAuditEvidence != null) {
        com.example.ui.components.AuditEvidenceViewerDialog(
            evidence = inspectingAuditEvidence!!,
            proofStore = proofStore,
            proofVersion = proofVersion,
            onDismiss = { inspectingAuditEvidence = null }
        )
    }

    val pendingUndoStandard = remember(pendingUndoStandardId, standards) {
        pendingUndoStandardId?.let { id -> standards.firstOrNull { it.id == id } }
    }
    if (pendingUndoStandard != null) {
        HabitUndoConfirmDialog(
            standard = pendingUndoStandard,
            onConfirmUndo = {
                applyStandardState(pendingUndoStandard, StandardTaskState.NOT_STARTED)
                pendingUndoStandardId = null
            },
            onDismiss = { pendingUndoStandardId = null }
        )
    }
}

private data class ChildActionNeededItem(
    val id: String,
    val itemType: String, // "standard" | "chore" | "unlock"
    val itemId: String,
    val headline: String,
    val subtitle: String,
    val badgeLabel: String,
    val isCritical: Boolean,
    val auditEvidence: com.example.ui.components.AuditEvidenceUiModel? = null
)

private fun DailyStandard.toAuditEvidence() = com.example.ui.components.AuditEvidenceUiModel(
    itemType = "standard",
    itemId = id,
    childId = childId,
    title = title,
    auditStatus = auditStatusEnum,
    auditNote = auditNote,
    beforeThumbId = auditBeforeThumbId,
    afterThumbId = auditAfterThumbId,
    beforeCapturedAtMs = auditBeforeCapturedAtMs,
    afterCapturedAtMs = auditAfterCapturedAtMs,
    auditLoggedAtMs = auditLoggedAtMs,
    auditDateKey = auditDateKey
)

private fun ChoreJob.toAuditEvidence(fallbackChildId: String) = com.example.ui.components.AuditEvidenceUiModel(
    itemType = "chore",
    itemId = id,
    childId = claimedByChildId.ifBlank { assignedChildId.ifBlank { fallbackChildId } },
    title = title,
    auditStatus = auditStatusEnum,
    auditNote = auditNote,
    beforeThumbId = auditBeforeThumbId,
    afterThumbId = auditAfterThumbId,
    beforeCapturedAtMs = auditBeforeCapturedAtMs,
    afterCapturedAtMs = auditAfterCapturedAtMs,
    auditLoggedAtMs = auditLoggedAtMs,
    auditDateKey = auditDateKey
)

private fun buildChildActionNeededItems(
    activeChild: ChildProfile,
    standards: List<DailyStandard>,
    allChores: List<ChoreJob>,
    sentBackChores: List<ChoreJob>,
    todayIsoDate: String,
    proofStore: LocalProofStore
): List<ChildActionNeededItem> {
    val result = mutableListOf<ChildActionNeededItem>()
    val seenIds = mutableSetOf<String>()

    val failedStds = standards.filter { it.isAuditFailedForDate(todayIsoDate) }
    val failedChores = allChores.filter {
        it.isAuditFailedForDate(todayIsoDate) && (it.claimedByChildId == activeChild.id || it.assignedChildId == activeChild.id)
    }

    if (activeChild.isAuditBlockedOn(todayIsoDate)) {
        val primaryStd = failedStds.firstOrNull { it.id == activeChild.auditBlockedItemId } ?: failedStds.firstOrNull()
        val primaryChore = failedChores.firstOrNull { it.id == activeChild.auditBlockedItemId } ?: failedChores.firstOrNull()
        val evidence = primaryStd?.toAuditEvidence() ?: primaryChore?.toAuditEvidence(activeChild.id)
        val taskTitle = primaryStd?.title ?: primaryChore?.title ?: "Daily Unlock"
        val noteText = activeChild.auditBlockedReason.ifBlank {
            primaryStd?.auditNote?.ifBlank { primaryChore?.auditNote.orEmpty() }.orEmpty()
        }
        result += ChildActionNeededItem(
            id = "unlock_blocked_${activeChild.id}",
            itemType = primaryStd?.let { "standard" } ?: primaryChore?.let { "chore" } ?: "unlock",
            itemId = primaryStd?.id ?: primaryChore?.id ?: activeChild.auditBlockedItemId,
            headline = "Action Needed: $taskTitle — Daily Unlock blocked",
            subtitle = noteText.ifBlank { "Tap to view parent feedback and live photos." },
            badgeLabel = "Voided",
            isCritical = true,
            auditEvidence = evidence
        )
        primaryStd?.id?.let { seenIds += "std:$it" }
        primaryChore?.id?.let { seenIds += "chore:$it" }
    }

    failedStds.forEach { std ->
        if (seenIds.add("std:${std.id}")) {
            result += ChildActionNeededItem(
                id = "audit_std_${std.id}",
                itemType = "standard",
                itemId = std.id,
                headline = "Action Needed: ${std.title} — Voided",
                subtitle = std.auditNote.ifBlank { "Tap to view Before/After audit photos." },
                badgeLabel = "Voided",
                isCritical = true,
                auditEvidence = std.toAuditEvidence()
            )
        }
    }

    failedChores.forEach { chore ->
        if (seenIds.add("chore:${chore.id}")) {
            result += ChildActionNeededItem(
                id = "audit_chore_${chore.id}",
                itemType = "chore",
                itemId = chore.id,
                headline = "Action Needed: ${chore.title} — Voided",
                subtitle = chore.auditNote.ifBlank { "Tap to view Before/After audit photos." },
                badgeLabel = "Voided",
                isCritical = true,
                auditEvidence = chore.toAuditEvidence(activeChild.id)
            )
        }
    }

    standards.filter { it.flaggedNote.isNotBlank() && !it.isAuditFailed }.forEach { std ->
        if (seenIds.add("std:${std.id}")) {
            result += ChildActionNeededItem(
                id = "flagged_std_${std.id}",
                itemType = "standard",
                itemId = std.id,
                headline = "Action Needed: ${std.title} — Needs Fix",
                subtitle = std.flaggedNote,
                badgeLabel = "Needs Fix",
                isCritical = true
            )
        }
    }

    sentBackChores.forEach { chore ->
        if (seenIds.add("chore:${chore.id}")) {
            result += ChildActionNeededItem(
                id = "sentback_chore_${chore.id}",
                itemType = "chore",
                itemId = chore.id,
                headline = "Action Needed: ${chore.title} — Needs Fix",
                subtitle = chore.rejectedReason.ifBlank { "Your parent sent this job back — tap to redo." },
                badgeLabel = "Needs Fix",
                isCritical = false
            )
        }
    }

    standards.filter {
        it.requiresPhotoProof && !it.verifiedByParent && !it.isAuditFailed && it.flaggedNote.isBlank() &&
            proofStore.getProofFileIfExists(LocalProofStore.standardProofKey(it.id)) == null
    }.forEach { std ->
        if (seenIds.add("std:${std.id}")) {
            result += ChildActionNeededItem(
                id = "proof_std_${std.id}",
                itemType = "standard",
                itemId = std.id,
                headline = "Action Needed: ${std.title} — Proof requested",
                subtitle = "Take a live camera photo to complete this Daily Standard.",
                badgeLabel = "Proof Requested",
                isCritical = false
            )
        }
    }

    allChores.filter { chore ->
        chore.claimedByChildId == activeChild.id &&
            (chore.statusEnum == ChoreStatus.CLAIMED || chore.statusEnum == ChoreStatus.IN_PROGRESS) &&
            chore.requiresPhotoProof &&
            !chore.isAuditFailed &&
            chore.rejectedReason.isBlank() &&
            proofStore.getProofFileIfExists(LocalProofStore.choreAfterKey(chore.id)) == null
    }.forEach { chore ->
        if (seenIds.add("chore:${chore.id}")) {
            result += ChildActionNeededItem(
                id = "proof_chore_${chore.id}",
                itemType = "chore",
                itemId = chore.id,
                headline = "Action Needed: ${chore.title} — Proof requested",
                subtitle = "Take a live camera photo before submitting this job.",
                badgeLabel = "Proof Requested",
                isCritical = false
            )
        }
    }

    return result
}

@Composable
private fun ChildActionNeededBanner(
    items: List<ChildActionNeededItem>,
    modifier: Modifier = Modifier,
    onItemClick: (ChildActionNeededItem) -> Unit
) {
    val hasCritical = items.any { it.isCritical }
    val containerColor = if (hasCritical) StatusCoralContainer else StatusAmberContainer
    val accentColor = if (hasCritical) StatusCoralText else StatusAmberText

    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.38f)),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_action_needed_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (hasCritical) Icons.Rounded.WarningAmber else Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (items.size == 1) "Action Needed" else "Action Needed (${items.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier.semantics { heading() }
                )
            }
            items.forEachIndexed { idx, item ->
                val itemColor = if (item.isCritical) StatusCoralText else StatusAmberText
                val pillBg = if (item.isCritical) StatusCoralText.copy(alpha = 0.14f) else StatusAmberText.copy(alpha = 0.14f)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TidyCardWhite.copy(alpha = 0.88f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { onItemClick(item) }
                        .testTag("home_action_needed_item_${item.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = item.headline,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep
                            )
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusPill(
                            label = item.badgeLabel,
                            containerColor = pillBg,
                            contentColor = itemColor
                        )
                    }
                }
                if (idx < items.lastIndex) {
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
private fun V3FocusTaskRow(
    standard: DailyStandard,
    currencySymbol: String,
    canEdit: Boolean,
    timeGate: StandardTimeGateStatus,
    missingRequiredProof: Boolean = false,
    onOpenDetails: () -> Unit,
    onStart: () -> Unit,
    onMarkDone: () -> Unit,
    onRequestUndo: () -> Unit
) {
    val (icon, iconBg, iconTint) = when (standard.periodEnum) {
        StandardPeriod.MORNING -> Triple(Icons.Rounded.Bed, StatusPurpleContainer, StatusPurpleText)
        StandardPeriod.AFTER_SCHOOL -> Triple(Icons.AutoMirrored.Rounded.MenuBook, StatusSkyContainer, StatusSkyText)
        StandardPeriod.EVENING -> Triple(Icons.Rounded.NightsStay, StatusAmberContainer, TidyOrangeText)
    }

    val bodyInteraction = remember { MutableInteractionSource() }
    val actionInteraction = remember { MutableInteractionSource() }
    val isAuditFailed = standard.isAuditFailed
    val isFlagged = standard.flaggedNote.isNotBlank() && !isAuditFailed
    val rowBgColor by animateColorAsState(
        targetValue = when {
            isAuditFailed || isFlagged -> StatusCoralContainer.copy(alpha = 0.28f)
            missingRequiredProof -> StatusAmberContainer.copy(alpha = 0.22f)
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 200),
        label = "focus_row_bg_${standard.id}"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBgColor)
            .testTag("home_standard_${standard.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Card body tap target: opens Habit Detail bottom sheet (steps, notes, proof photo)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .tidyPressScale(bodyInteraction)
                    .clickable(
                        interactionSource = bodyInteraction,
                        indication = androidx.compose.material3.ripple(),
                        onClick = onOpenDetails
                    )
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("home_standard_body_${standard.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp)
                ) {
                    Text(
                        text = standard.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val rewardLabel = if (standard.rewardPence > 0L) {
                        " · +${formatCurrencyPence(standard.rewardPence, currencySymbol)}"
                    } else {
                        ""
                    }
                    Text(
                        text = "${standard.periodEnum.displayName}$rewardLabel",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = TidyTextSecondary
                    )
                    if (timeGate.isLocked) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.testTag("home_standard_locked_msg_${standard.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = TidyTextMuted,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = timeGate.inlineMessage,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyTextSecondary
                            )
                        }
                    } else if (!isFlagged && standard.taskState == StandardTaskState.IN_PROGRESS) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.testTag("home_standard_in_progress_${standard.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "In Progress",
                                tint = StatusSkyText,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "In Progress",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = StatusSkyText
                            )
                        }
                    } else if (!isFlagged && standard.taskState == StandardTaskState.COMPLETED && standard.verifiedByParent) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Verified by parent",
                                tint = TidyEmerald,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Parent Verified",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyEmeraldOnContainer
                            )
                        }
                    } else if (isAuditFailed) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = standard.auditNote.ifBlank { "Parent logged an audit failure — tap to review." },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusCoralText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (isFlagged) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = standard.flaggedNote,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusCoralText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (standard.steps.isNotEmpty() && standard.taskState == StandardTaskState.NOT_STARTED) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${standard.steps.size} steps · Tap for details",
                            style = MaterialTheme.typography.labelSmall,
                            color = TidyTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Dedicated right-hand action button (Voided / Needs Fix / Proof Requested override Done!)
            val pillKey = when {
                isAuditFailed -> "VOIDED"
                isFlagged && !timeGate.isLocked -> "FLAGGED"
                timeGate.isLocked -> "LOCKED"
                missingRequiredProof -> "PROOF_REQUESTED"
                else -> standard.taskState.name
            }
            val onActionClick: () -> Unit = when {
                isAuditFailed || isFlagged || missingRequiredProof -> onOpenDetails
                timeGate.isLocked -> ({})
                standard.taskState == StandardTaskState.NOT_STARTED -> onStart
                standard.taskState == StandardTaskState.IN_PROGRESS -> onMarkDone
                else -> onRequestUndo
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .tidyPressScale(actionInteraction)
                    .semantics {
                        role = Role.Checkbox
                        stateDescription = when {
                            isAuditFailed -> "Voided by parent audit"
                            isFlagged -> "Needs fix"
                            timeGate.isLocked -> "Locked. ${timeGate.inlineMessage}"
                            missingRequiredProof -> "Proof requested"
                            standard.taskState == StandardTaskState.COMPLETED -> "Completed"
                            standard.taskState == StandardTaskState.IN_PROGRESS -> "In progress"
                            else -> "Not started"
                        }
                    }
                    .clickable(
                        enabled = (isAuditFailed || isFlagged || missingRequiredProof) || (!timeGate.isLocked && canEdit),
                        interactionSource = actionInteraction,
                        indication = androidx.compose.material3.ripple(),
                        onClick = onActionClick
                    )
                    .padding(vertical = 4.dp)
                    .testTag("home_standard_action_${standard.id}"),
                contentAlignment = Alignment.Center
            ) {
                val reducedMotion = rememberReducedMotion()
                AnimatedContent(
                    targetState = pillKey,
                    transitionSpec = {
                        val dur = if (reducedMotion) 60 else 120
                        fadeIn(tween(dur)) togetherWith fadeOut(tween(dur))
                    },
                    label = "focus_row_pill_${standard.id}"
                ) { stateKey ->
                    when (stateKey) {
                        "VOIDED" -> {
                            StatusPill(
                                label = "Voided",
                                containerColor = StatusCoralContainer,
                                contentColor = StatusCoralText,
                                modifier = Modifier.testTag("home_standard_voided_${standard.id}")
                            )
                        }
                        "LOCKED" -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TidyPillNeutral,
                                border = BorderStroke(1.dp, TidyOutlineSubtle),
                                modifier = Modifier.testTag("home_standard_locked_${standard.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Locked",
                                        tint = TidyTextMuted,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = timeGate.shortBadgeLabel.ifBlank { "Locked" },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TidyTextMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        "PROOF_REQUESTED" -> {
                            StatusPill(
                                label = "Proof Requested",
                                containerColor = StatusAmberContainer,
                                contentColor = StatusAmberText,
                                modifier = Modifier.testTag("home_standard_proof_requested_${standard.id}")
                            )
                        }
                        "FLAGGED" -> {
                            StatusPill(
                                label = "Needs Fix",
                                containerColor = StatusCoralContainer,
                                contentColor = StatusCoralText,
                                modifier = Modifier.testTag("home_standard_needs_fix_${standard.id}")
                            )
                        }
                        StandardTaskState.COMPLETED.name -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TidyEmeraldContainer,
                                border = BorderStroke(1.dp, TidyEmerald.copy(alpha = 0.25f)),
                                modifier = Modifier.testTag("home_standard_completed_${standard.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Done",
                                        tint = TidyEmeraldOnContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Done",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TidyEmeraldOnContainer
                                    )
                                }
                            }
                        }
                        StandardTaskState.IN_PROGRESS.name -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TidyEmerald,
                                shadowElevation = 1.dp,
                                modifier = Modifier.testTag("home_standard_mark_done_${standard.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Mark Done",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Mark Done",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        else -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary,
                                shadowElevation = 1.dp,
                                modifier = Modifier.testTag("home_standard_start_${standard.id}")
                            ) {
                                Text(
                                    text = "Start",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SiblingRivalryCard(
    children: List<ChildProfile>,
    data: TidyPayDashboardData,
    currencySymbol: String
) {
    val sorted = remember(children, data.transactions) {
        children.sortedByDescending { it.weeklyEarnedPence }
    }
    val leader = sorted.first()
    val totalEarned = sorted.sumOf { it.weeklyEarnedPence.coerceAtLeast(1L) }.coerceAtLeast(1L)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = TidyCardWhite,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = TidyGoldText, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Family Jobs Leaderboard", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TidyNavyDeep)
                }
                StatusPill(
                    label = "${leader.name} Leads",
                    containerColor = StatusAmberContainer,
                    contentColor = StatusAmberText
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
            ) {
                sorted.forEach { child ->
                    val weight = (child.weeklyEarnedPence.coerceAtLeast(50L).toFloat() / totalEarned.toFloat()).coerceAtLeast(0.15f)
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxHeight()
                            .background(parseAvatarColor(child.avatarColorHex))
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            sorted.forEachIndexed { idx, child ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChildAvatarCircle(
                        initial = child.displayInitial,
                        colorHex = child.avatarColorHex,
                        size = 32.dp,
                        childId = child.id
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (idx == 0) "${child.name} (Leader)" else child.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = TidyTextPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = TidyOrangeText, modifier = Modifier.size(14.dp))
                                Text("${data.effectiveStreakFor(child)}d streak", style = MaterialTheme.typography.labelSmall, color = TidyTextSecondary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = TidyGoldText, modifier = Modifier.size(14.dp))
                                Text("${child.excellentCount} excellent", style = MaterialTheme.typography.labelSmall, color = TidyTextSecondary)
                            }
                        }
                    }
                    Text(
                        text = formatCurrencyPence(child.weeklyEarnedPence, currencySymbol),
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotCheckChildBanner(
    spot: SpotCheckItem,
    canEdit: Boolean,
    proofFile: java.io.File?,
    cameraError: String? = null,
    onTakePhoto: () -> Unit,
    onSubmit: (Long) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StatusSkyContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.5.dp, TidyPrimaryText.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Room Spot Check: ${spot.room}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TidyNavyDeep)
                StatusPill(spot.statusEnum.label, TidyCardWhite, TidyPrimaryText)
            }
            if (spot.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text("Parent note: ${spot.note}", style = MaterialTheme.typography.bodySmall, color = TidyTextPrimary)
            }
            if (proofFile != null) {
                Spacer(modifier = Modifier.height(8.dp))
                LocalProofImage(
                    file = proofFile,
                    contentDescription = "Spot check photo",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
            if (canEdit && spot.statusEnum == SpotCheckStatus.REQUESTED) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onTakePhoto,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("spot_check_camera_button_${spot.id}")
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (proofFile != null) "Retake Live Photo" else "Take Live Photo")
                }
                Text(
                    text = "Live camera only — gallery uploads are disabled.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TidyTextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                if (!cameraError.isNullOrBlank()) {
                    Text(
                        text = cameraError,
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusCoralText,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { onSubmit(if (proofFile != null) 1L else 0L) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(if (proofFile != null) "Submit Photo for Review" else "Mark Room Ready for Review")
                }
            }
        }
    }
}

@Composable
private fun IssueChildAppealBanner(
    issue: IssueLogItem,
    currencySymbol: String,
    canEdit: Boolean,
    onSubmitAppeal: (String) -> Unit
) {
    var appealText by remember(issue.id) { mutableStateOf("") }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StatusCoralContainer,
        border = BorderStroke(1.dp, StatusCoralText.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusCoralText, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Logged Issue: ${issue.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StatusCoralText)
                }
                if (issue.deductionPence > 0L) {
                    StatusPill("-${formatCurrencyPence(issue.deductionPence, currencySymbol)}", TidyCardWhite, StatusCoralText)
                }
            }
            if (issue.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(issue.notes, style = MaterialTheme.typography.bodySmall, color = TidyTextPrimary)
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (issue.appealStatusEnum == AppealStatus.APPEALED) {
                StatusPill("Appeal sent — awaiting review", TidyCardWhite, TidyPrimaryText)
            } else if (canEdit) {
                OutlinedTextField(
                    value = appealText,
                    onValueChange = { appealText = it },
                    placeholder = { Text("Explain how you fixed it...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { onSubmitAppeal(appealText) },
                    enabled = canEdit && appealText.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCoralText),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Fixed It & Appeal")
                }
            }
        }
    }
}

@Composable
private fun BehaviorNoticeBanner(
    notice: BehaviorNotice,
    currencySymbol: String,
    onDismiss: () -> Unit
) {
    val isPositive = notice.amountPence >= 0L
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isPositive) TidyEmeraldContainer else StatusCoralContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notice.label,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isPositive) TidyEmeraldOnContainer else StatusCoralText
                )
                if (notice.amountPence != 0L) {
                    Text(
                        text = formatSignedCurrencyPence(notice.amountPence, currencySymbol),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = if (isPositive) TidyEmeraldOnContainer else StatusCoralText
                    )
                }
            }
            TextButton(onClick = onDismiss) {
                Text("OK", fontWeight = FontWeight.Bold, color = if (isPositive) TidyEmeraldOnContainer else StatusCoralText)
            }
        }
    }
}
