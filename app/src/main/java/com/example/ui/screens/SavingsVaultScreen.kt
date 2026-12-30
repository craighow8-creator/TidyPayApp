package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.TidyTerms
import com.example.data.FamilyGoalAndAllowanceEngine
import com.example.data.LocalProofStore
import com.example.data.SpendBreakdownEngine
import com.example.data.TransactionType
import com.example.data.WishCategory
import com.example.data.WishListItem
import com.example.data.formatCurrencyPence
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.AnimatedBalanceText
import com.example.ui.components.BucketsOverviewCard
import com.example.ui.components.MilestoneBadgesShelf
import com.example.ui.components.SavingsGrowthSimulatorCard
import com.example.ui.components.SharedFamilyGoalCard
import com.example.ui.components.SpendBreakdownTabularCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyChipRow
import com.example.ui.components.TidyEmptyStateCard
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidyGroupedCard
import com.example.ui.components.TidyGroupedDivider
import com.example.ui.components.TidyGroupedNavigationRow
import com.example.ui.components.TidySectionHeader
import com.example.ui.components.TidySheetDialog
import com.example.ui.components.TidyTabularDivider
import com.example.ui.components.TidyTextField
import com.example.ui.components.TidyTokens
import com.example.ui.components.WishListPlannerCard
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.theme.FinancialLockedContainer
import com.example.ui.theme.FinancialLockedText
import com.example.ui.theme.FinancialPendingText
import com.example.ui.theme.FinancialSpendableContainer
import com.example.ui.theme.FinancialSpendableText
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.TidyBonusGold
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyHairline
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTrackNeutral
import com.example.ui.theme.TidyGoldText
import androidx.compose.foundation.shape.CircleShape
import kotlin.math.roundToLong

private enum class SavingsToolSheet {
    BUCKETS,
    WISHES,
    GROWTH,
    FAMILY_GOAL,
    CASHOUT,
    BREAKDOWN,
    BADGES
}

/**
 * Dedicated calm iOS/Material 3 hybrid Savings & Vault destination.
 * Keeps the default scroll serene with a borderless 3-metric strip, instant Vault controls,
 * progressive-disclosure grouped tool rows (opening focused sheets), and recent activity ledger.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SavingsVaultScreen(
    data: TidyPayDashboardData,
    canEditActiveChild: Boolean,
    onRequestCashoutOrVoucher: (String, Long) -> Unit,
    onTransferVault: (Long) -> Unit,
    onUpdateSavingsGoal: (String, Long) -> Unit,
    onOpenParentMode: () -> Unit,
    onDonateFromGiveJar: (String, Long) -> Unit = { _, _ -> },
    onContributeSharedGoal: (Long) -> Unit = {},
    proofStore: LocalProofStore? = null,
    proofVersion: Int = 0,
    onSaveWishItem: (String?, String, Long, WishCategory, String, Int, Uri?, Boolean) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onPromoteWishToVaultGoal: (WishListItem) -> Unit = {},
    onToggleWishPurchased: (WishListItem) -> Unit = {},
    onDeleteWishItem: (WishListItem) -> Unit = {}
) {
    val activeChild = data.activeChild ?: return
    val currency = data.settings.currencySymbol
    val isLinkedChildDevice = data.settings.deviceRoleEnum == com.example.data.DeviceRole.LINKED_CHILD
    val cashoutUnlocked = data.isCashoutUnlocked(activeChild)
    val pendingPence = data.pendingEarningsForChild(activeChild.id)
    val haptics = LocalHapticFeedback.current
    val walletHaptics = rememberTidyHaptics()

    var showEditGoalDialog by remember { mutableStateOf(false) }
    var showCustomTransferDialog by remember { mutableStateOf(false) }
    var activeToolSheet by remember { mutableStateOf<SavingsToolSheet?>(null) }
    var activityFilter by remember { mutableStateOf("WEEK") }
    var activityTypeFilter by remember { mutableStateOf("ALL") }
    var activitySearchQuery by remember { mutableStateOf("") }

    val childTransactions = remember(data.transactions, activeChild.id) {
        data.transactions.filter { it.childId == activeChild.id }
    }

    val filteredTransactions = remember(childTransactions, activityFilter, activityTypeFilter, activitySearchQuery) {
        val nowMs = System.currentTimeMillis()
        val timeFiltered = when (activityFilter) {
            "WEEK" -> childTransactions.filter { it.createdAtEpochMs >= nowMs - 7L * 86_400_000L }
            "MONTH" -> childTransactions.filter { it.createdAtEpochMs >= nowMs - 30L * 86_400_000L }
            else -> childTransactions
        }
        val typeFiltered = when (activityTypeFilter) {
            "EARNED" -> timeFiltered.filter {
                it.typeEnum in setOf(
                    TransactionType.EARN_STANDARD,
                    TransactionType.EARN_CHORE,
                    TransactionType.EARN_BONUS,
                    TransactionType.BEHAVIOR_BONUS,
                    TransactionType.WEEKLY_ALLOWANCE,
                    TransactionType.INTEREST_EARNED,
                    TransactionType.PARENT_MATCH,
                    TransactionType.SCREEN_TIME_EARNED
                )
            }
            "SPENT" -> timeFiltered.filter {
                it.typeEnum in setOf(
                    TransactionType.REDEEM_REWARD,
                    TransactionType.CASHOUT_REQUEST,
                    TransactionType.PAYDAY_PAYOUT,
                    TransactionType.IRL_CARD_SPEND,
                    TransactionType.BEHAVIOR_DEDUCTION,
                    TransactionType.CHARITY_GIFT,
                    TransactionType.FAMILY_GOAL_CONTRIBUTION,
                    TransactionType.SCREEN_TIME_USED
                )
            }
            "GIFTS_IOUS" -> timeFiltered.filter {
                it.typeEnum in setOf(
                    TransactionType.GIFT_MONEY,
                    TransactionType.ADVANCE_ISSUED,
                    TransactionType.ADVANCE_REPAYMENT
                )
            }
            else -> timeFiltered
        }
        val q = activitySearchQuery.trim()
        if (q.isEmpty()) typeFiltered
        else typeFiltered.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.typeEnum.label.contains(q, ignoreCase = true)
        }
    }

    val stdEarn = childTransactions.filter { it.typeEnum == TransactionType.EARN_STANDARD && it.amountPence > 0L }.sumOf { it.amountPence }
    val choreEarn = childTransactions.filter { it.typeEnum == TransactionType.EARN_CHORE && it.amountPence > 0L }.sumOf { it.amountPence }
    val bonusEarn = childTransactions.filter {
        (it.typeEnum == TransactionType.EARN_BONUS ||
            it.typeEnum == TransactionType.BEHAVIOR_BONUS ||
            it.typeEnum == TransactionType.WEEKLY_ALLOWANCE) && it.amountPence > 0L
    }.sumOf { it.amountPence }
    val totalEarnBreakdown = (stdEarn + choreEarn + bonusEarn).coerceAtLeast(1L)
    val childSpendReport = remember(childTransactions) {
        SpendBreakdownEngine.compute(childTransactions)
    }

    val childWishCount = remember(data.wishItems, activeChild.id) {
        data.wishItems.count { it.childId == activeChild.id && !it.purchased }
    }
    val goalTarget = activeChild.savingsGoalTargetPence.coerceAtLeast(100L)
    val goalFraction = (activeChild.savedGoalPence.toFloat() / goalTarget.toFloat()).coerceIn(0f, 1f)
    val goalPercent = (goalFraction * 100f).toInt()
    val sharedGoalVisible = FamilyGoalAndAllowanceEngine.isSharedGoalVisible(data.settings)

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
                .testTag("wallet_list"),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Calm Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 0.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Savings & Vault",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() }
                    )
                }
            }

            if (activeChild.isAuditBlockedOn(data.todayIsoDate)) {
                item {
                    com.example.ui.components.AuditBlockedUnlockBanner(
                        reason = activeChild.auditBlockedReason,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // 1) Borderless Apple Wallet-style Summary Ledger (3 metrics separated by crisp hairlines)
            item {
                TidyGroupedCard(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("savings_summary_card"),
                    contentPadding = PaddingValues(vertical = 20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${activeChild.name}'s Ledger",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TidyNavyDeep,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "This week · ${formatCurrencyPence(activeChild.weeklyEarnedPence, currency)} of ${formatCurrencyPence(data.settings.weeklyBudgetPence, currency)} cap",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = TidyTextMuted
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    val isLargeFont = LocalDensity.current.fontScale >= 1.25f
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        if (maxWidth < 310.dp || isLargeFont) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("savings_tile_spendable"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = TidyTerms.TERM_AVAILABLE_SHORT,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FinancialSpendableText
                                    )
                                    AnimatedBalanceText(
                                        amountPence = activeChild.balancePence,
                                        currencySymbol = currency,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TidyNavyDeep
                                    )
                                }
                                TidyTabularDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("savings_tile_pending"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Pending",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FinancialPendingText
                                    )
                                    AnimatedBalanceText(
                                        amountPence = pendingPence,
                                        currencySymbol = currency,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = FinancialPendingText
                                    )
                                }
                                TidyTabularDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("savings_tile_locked"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Saved",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FinancialLockedText
                                    )
                                    AnimatedBalanceText(
                                        amountPence = activeChild.savedGoalPence,
                                        currencySymbol = currency,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = FinancialLockedText
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp)
                                        .testTag("savings_tile_spendable"),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = TidyTerms.TERM_AVAILABLE_SHORT,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FinancialSpendableText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    AnimatedBalanceText(
                                        amountPence = activeChild.balancePence,
                                        currencySymbol = currency,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TidyNavyDeep
                                    )
                                }

                                VerticalDivider(
                                    modifier = Modifier.fillMaxHeight().padding(vertical = 4.dp),
                                    thickness = 0.5.dp,
                                    color = TidyHairline
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp)
                                        .testTag("savings_tile_pending"),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Pending",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FinancialPendingText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    AnimatedBalanceText(
                                        amountPence = pendingPence,
                                        currencySymbol = currency,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = FinancialPendingText
                                    )
                                }

                                VerticalDivider(
                                    modifier = Modifier.fillMaxHeight().padding(vertical = 4.dp),
                                    thickness = 0.5.dp,
                                    color = TidyHairline
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp)
                                        .testTag("savings_tile_locked"),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Saved",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FinancialLockedText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    AnimatedBalanceText(
                                        amountPence = activeChild.savedGoalPence,
                                        currencySymbol = currency,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = FinancialLockedText
                                    )
                                }
                            }
                        }
                    }

                    // Slim inline Savings Goal bar directly beneath metrics
                    Spacer(modifier = Modifier.height(16.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = activeChild.savingsGoalName.ifBlank { "Savings Vault Goal" },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = TidyTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$goalPercent% · ${formatCurrencyPence(goalTarget, currency)}",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = TidyPrimaryText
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
                                    .fillMaxWidth(goalFraction.coerceAtLeast(if (activeChild.savedGoalPence > 0L) 0.04f else 0f))
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(TidyPrimaryText)
                            )
                        }
                    }

                    if (activeChild.hasActiveAdvance || activeChild.allowancePaused) {
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (activeChild.hasActiveAdvance) {
                                StatusPill(
                                    label = "IOU Owed: ${formatCurrencyPence(activeChild.advanceOwedPence, currency)} (${formatCurrencyPence(activeChild.advanceWeeklyRepayPence, currency)}/wk)",
                                    containerColor = StatusAmberContainer,
                                    contentColor = StatusAmberText,
                                    modifier = Modifier.testTag("wallet_iou_status_pill")
                                )
                            }
                            if (activeChild.allowancePaused) {
                                val suffix = if (activeChild.allowancePauseReason.isNotBlank()) {
                                    " · ${activeChild.allowancePauseReason}"
                                } else ""
                                StatusPill(
                                    label = "Allowance Paused$suffix",
                                    containerColor = TidySurfaceSubtle,
                                    contentColor = StatusCoralText,
                                    modifier = Modifier.testTag("wallet_allowance_paused_pill")
                                )
                            }
                        }
                    }
                }
            }

            // 2) Tactile 3-Button Quick Action Strip (Instant Vault control right under balance)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SavingsQuickActionButton(
                        label = "Save ${currency}1",
                        icon = Icons.Rounded.Add,
                        enabled = canEditActiveChild && activeChild.balancePence >= 100L,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTransferVault(100L)
                        },
                        modifier = Modifier.weight(1f).testTag("savings_quick_lock_btn")
                    )
                    SavingsQuickActionButton(
                        label = "Unlock ${currency}1",
                        icon = Icons.Rounded.Remove,
                        enabled = canEditActiveChild && activeChild.savedGoalPence >= 100L,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTransferVault(-100L)
                        },
                        modifier = Modifier.weight(1f).testTag("savings_quick_unlock_btn")
                    )
                    SavingsQuickActionButton(
                        label = "Edit Goal",
                        icon = Icons.Rounded.Edit,
                        enabled = canEditActiveChild,
                        onClick = {
                            walletHaptics.tick()
                            showEditGoalDialog = true
                        },
                        modifier = Modifier.weight(1f).testTag("savings_quick_edit_goal_btn")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        walletHaptics.tick()
                        showCustomTransferDialog = true
                    },
                    enabled = canEditActiveChild && (activeChild.balancePence >= 10L || (!isLinkedChildDevice && activeChild.savedGoalPence >= 10L)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .heightIn(min = 48.dp)
                        .testTag("savings_custom_transfer_btn")
                ) {
                    Text("Transfer Custom Amount", fontWeight = FontWeight.SemiBold)
                }
            }

            // 3) Grouped Goals & Tools (Progressive Disclosure — 1 tap to rich sheets)
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TidySectionHeader(title = "Goals & Tools")
                    TidyGroupedCard {
                        TidyGroupedNavigationRow(
                            title = "Money Buckets",
                            subtitle = "Spend, Save & Give split",
                            icon = Icons.Rounded.AccountBalanceWallet,
                            iconTint = FinancialSpendableText,
                            iconContainerColor = FinancialSpendableContainer,
                            trailingValue = "${data.settings.spendSplitPct}/${data.settings.saveSplitPct}/${data.settings.giveSplitPct}%",
                            onClick = { activeToolSheet = SavingsToolSheet.BUCKETS },
                            testTag = "savings_tool_buckets"
                        )
                        TidyGroupedDivider(startIndent = 64.dp)
                        TidyGroupedNavigationRow(
                            title = "Wish List Planner",
                            subtitle = "Save toward things you want",
                            icon = Icons.Rounded.Savings,
                            iconTint = FinancialLockedText,
                            iconContainerColor = FinancialLockedContainer,
                            trailingValue = if (childWishCount > 0) "$childWishCount saved" else "Add",
                            onClick = { activeToolSheet = SavingsToolSheet.WISHES },
                            testTag = "savings_tool_wishes"
                        )
                        if (data.settings.savingsInterestRateBps > 0 || data.settings.parentMatchPercent > 0) {
                            TidyGroupedDivider(startIndent = 64.dp)
                            TidyGroupedNavigationRow(
                                title = "12-Week Growth Preview",
                                subtitle = "Interest & parent match forecast",
                                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                                iconTint = StatusPurpleText,
                                iconContainerColor = StatusPurpleContainer,
                                onClick = { activeToolSheet = SavingsToolSheet.GROWTH },
                                testTag = "savings_tool_growth"
                            )
                        }
                        if (sharedGoalVisible) {
                            TidyGroupedDivider(startIndent = 64.dp)
                            TidyGroupedNavigationRow(
                                title = "Shared Family Goal",
                                subtitle = data.settings.sharedGoalTitle.ifBlank { "Contribute together" },
                                icon = Icons.Rounded.Groups,
                                iconTint = TidyEmeraldOnContainer,
                                iconContainerColor = FinancialSpendableContainer,
                                onClick = { activeToolSheet = SavingsToolSheet.FAMILY_GOAL },
                                testTag = "savings_tool_family_goal"
                            )
                        }
                        TidyGroupedDivider(startIndent = 64.dp)
                        TidyGroupedNavigationRow(
                            title = "Cashout & Gift Vouchers",
                            subtitle = if (cashoutUnlocked) "Unlocked for requests" else "Complete ${data.settings.standardsUnlockDays} days to unlock",
                            icon = Icons.Rounded.CardGiftcard,
                            iconTint = StatusAmberText,
                            iconContainerColor = StatusAmberContainer,
                            trailingValue = if (cashoutUnlocked) "Ready" else "Locked",
                            trailingValueColor = if (cashoutUnlocked) TidyEmeraldOnContainer else TidyTextMuted,
                            onClick = { activeToolSheet = SavingsToolSheet.CASHOUT },
                            testTag = "savings_tool_cashout"
                        )
                        TidyGroupedDivider(startIndent = 64.dp)
                        TidyGroupedNavigationRow(
                            title = "Earnings & Spend Breakdown",
                            subtitle = "Where money comes from & goes",
                            icon = Icons.Rounded.PieChart,
                            iconTint = TidyPrimaryText,
                            iconContainerColor = StatusPurpleContainer,
                            onClick = { activeToolSheet = SavingsToolSheet.BREAKDOWN },
                            testTag = "savings_tool_breakdown"
                        )
                        TidyGroupedDivider(startIndent = 64.dp)
                        TidyGroupedNavigationRow(
                            title = "Milestone Badges",
                            subtitle = "Streaks & savings achievements",
                            icon = Icons.Rounded.WorkspacePremium,
                            iconTint = StatusAmberText,
                            iconContainerColor = StatusAmberContainer,
                            trailingValue = if (activeChild.earnedBadgeIds.isNotEmpty()) "${activeChild.earnedBadgeIds.size}" else null,
                            onClick = { activeToolSheet = SavingsToolSheet.BADGES },
                            testTag = "savings_tool_badges"
                        )
                    }
                }
            }

            // 4) Recent Activity Ledger
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TidySectionHeader(title = "Recent Activity")
                    if (childTransactions.isNotEmpty()) {
                        TidyTextField(
                            value = activitySearchQuery,
                            onValueChange = { activitySearchQuery = it },
                            label = "Search ledger",
                            placeholder = "Search card spend, gifts, chores…",
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wallet_activity_search_input")
                        )
                        TidyChipRow {
                            TidyFilterChip(selected = activityFilter == "WEEK", onClick = { walletHaptics.tick(); activityFilter = "WEEK" }, label = "This Week")
                            TidyFilterChip(selected = activityFilter == "MONTH", onClick = { walletHaptics.tick(); activityFilter = "MONTH" }, label = "This Month")
                            TidyFilterChip(selected = activityFilter == "ALL", onClick = { walletHaptics.tick(); activityFilter = "ALL" }, label = "All Time")
                        }
                        TidyChipRow {
                            TidyFilterChip(selected = activityTypeFilter == "ALL", onClick = { walletHaptics.tick(); activityTypeFilter = "ALL" }, label = "All Types")
                            TidyFilterChip(selected = activityTypeFilter == "EARNED", onClick = { walletHaptics.tick(); activityTypeFilter = "EARNED" }, label = "Earned")
                            TidyFilterChip(selected = activityTypeFilter == "SPENT", onClick = { walletHaptics.tick(); activityTypeFilter = "SPENT" }, label = "Spent & Card")
                            TidyFilterChip(selected = activityTypeFilter == "GIFTS_IOUS", onClick = { walletHaptics.tick(); activityTypeFilter = "GIFTS_IOUS" }, label = "Gifts & IOUs")
                        }
                    }
                }
            }

            if (filteredTransactions.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        TidyEmptyStateCard(
                            title = "No activity yet",
                            subtitle = "Completed ${TidyTerms.TERM_DAILY_STANDARDS_LOWER}, extra jobs, vault transfers, and reward redemptions will appear here.",
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                            iconTint = TidyPrimaryText,
                            iconContainerColor = StatusPurpleContainer
                        )
                    }
                }
            } else {
                item {
                    TidyGroupedCard(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .testTag("wallet_ledger_tabular_card")
                    ) {
                        filteredTransactions.forEachIndexed { idx, tx ->
                            if (idx > 0) {
                                TidyTabularDivider(modifier = Modifier.padding(horizontal = 14.dp))
                            }
                            TransactionHistoryRow(tx = tx, currencySymbol = currency)
                        }
                    }
                }
            }
        }
    }

    // Interactive Progressive-Disclosure Sheets for secondary Savings tools
    activeToolSheet?.let { sheet ->
        ModalBottomSheet(
            onDismissRequest = { activeToolSheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = TidyCanvas,
            dragHandle = { BottomSheetDefaults.DragHandle(color = TidyHairline) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (sheet) {
                    SavingsToolSheet.BUCKETS -> {
                        BucketsOverviewCard(
                            child = activeChild,
                            settings = data.settings,
                            onDonateFromGiveJar = onDonateFromGiveJar
                        )
                    }
                    SavingsToolSheet.WISHES -> {
                        WishListPlannerCard(
                            child = activeChild,
                            wishItems = data.wishItems,
                            transactions = data.transactions,
                            settings = data.settings,
                            canEdit = canEditActiveChild,
                            proofStore = proofStore,
                            proofVersion = proofVersion,
                            onSaveWish = onSaveWishItem,
                            onPromoteWishToVaultGoal = onPromoteWishToVaultGoal,
                            onToggleWishPurchased = onToggleWishPurchased,
                            onDeleteWish = onDeleteWishItem
                        )
                    }
                    SavingsToolSheet.GROWTH -> {
                        SavingsGrowthSimulatorCard(
                            currentVaultPence = activeChild.savedGoalPence,
                            interestRateBps = data.settings.savingsInterestRateBps,
                            parentMatchPercent = data.settings.parentMatchPercent,
                            currencySymbol = currency,
                            ageMode = activeChild.ageModeEnum,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    SavingsToolSheet.FAMILY_GOAL -> {
                        SharedFamilyGoalCard(
                            settings = data.settings,
                            activeChild = activeChild,
                            children = data.children,
                            transactions = data.transactions,
                            canEdit = canEditActiveChild,
                            onContribute = onContributeSharedGoal
                        )
                    }
                    SavingsToolSheet.CASHOUT -> {
                        CashoutAndVoucherCard(
                            child = activeChild,
                            currencySymbol = currency,
                            cashoutUnlocked = cashoutUnlocked,
                            requiredDays = data.settings.standardsUnlockDays.toInt(),
                            canEdit = canEditActiveChild,
                            pointsPerPound = data.settings.pointsPerPound,
                            onSubmitRequest = { label, amt ->
                                onRequestCashoutOrVoucher(label, amt)
                                activeToolSheet = null
                            }
                        )
                    }
                    SavingsToolSheet.BREAKDOWN -> {
                        TidyGroupedCard(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .testTag("earnings_breakdown_card"),
                            contentPadding = TidyTokens.CardPadding
                        ) {
                            Text(
                                text = "Earnings Breakdown",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyNavyDeep
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(TidyTrackNeutral)
                            ) {
                                if (stdEarn > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .weight(stdEarn.toFloat() / totalEarnBreakdown.toFloat())
                                            .fillMaxHeight()
                                            .background(TidyEmerald)
                                    )
                                }
                                if (choreEarn > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .weight(choreEarn.toFloat() / totalEarnBreakdown.toFloat())
                                            .fillMaxHeight()
                                            .background(TidyPrimaryText)
                                    )
                                }
                                if (bonusEarn > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .weight(bonusEarn.toFloat() / totalEarnBreakdown.toFloat())
                                            .fillMaxHeight()
                                            .background(TidyGoldText)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Standards ${(stdEarn * 100 / totalEarnBreakdown)}%",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = TidyEmeraldOnContainer
                                )
                                Text(
                                    text = "Chores ${(choreEarn * 100 / totalEarnBreakdown)}%",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = TidyPrimaryText
                                )
                                Text(
                                    text = "Bonus ${(bonusEarn * 100 / totalEarnBreakdown)}%",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = StatusAmberText
                                )
                            }
                        }
                        if (childSpendReport.totalTransactions > 0) {
                            SpendBreakdownTabularCard(
                                report = childSpendReport,
                                currencySymbol = currency,
                                title = "Where Card Spend Went",
                                modifier = Modifier.padding(horizontal = 16.dp),
                                cardTestTag = "savings_spend_breakdown_card"
                            )
                        }
                    }
                    SavingsToolSheet.BADGES -> {
                        MilestoneBadgesShelf(
                            child = activeChild,
                            effectiveStreakDays = data.effectiveStreakFor(activeChild),
                            transactions = data.transactions,
                            currencySymbol = currency
                        )
                    }
                }
            }
        }
    }

    if (showEditGoalDialog) {
        EditSavingsGoalDialog(
            initialName = activeChild.savingsGoalName,
            initialTargetPence = activeChild.savingsGoalTargetPence,
            currencySymbol = currency,
            onDismiss = { showEditGoalDialog = false },
            onSave = { name, target ->
                onUpdateSavingsGoal(name, target)
                showEditGoalDialog = false
            }
        )
    }

    if (showCustomTransferDialog) {
        var savingMode by remember { mutableStateOf(activeChild.balancePence >= 10L || isLinkedChildDevice) }
        var amountText by remember { mutableStateOf("5.00") }
        val maxPence = if (savingMode) activeChild.balancePence else activeChild.savedGoalPence
        val enteredPence = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
        val canTransfer = enteredPence in 10L..maxPence && (savingMode || !isLinkedChildDevice)
        TidySheetDialog(
            onDismissRequest = { showCustomTransferDialog = false },
            modifier = Modifier.testTag("custom_vault_transfer_dialog"),
            title = { Text("Transfer to or from Vault", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TidyChipRow {
                        TidyFilterChip(
                            label = "Save to Vault",
                            selected = savingMode,
                            onClick = { savingMode = true }
                        )
                        if (!isLinkedChildDevice) {
                            TidyFilterChip(
                                label = "Unlock to Available",
                                selected = !savingMode,
                                onClick = { savingMode = false }
                            )
                        }
                    }
                    Text(
                        text = if (savingMode) {
                            "Available: ${formatCurrencyPence(activeChild.balancePence, currency)}"
                        } else {
                            "In Vault: ${formatCurrencyPence(activeChild.savedGoalPence, currency)}"
                        },
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = TidyTextSecondary
                    )
                    TidyChipRow {
                        listOf(100L, 500L, 1000L).forEach { preset ->
                            TidyFilterChip(
                                label = formatCurrencyPence(preset, currency),
                                selected = enteredPence == preset,
                                onClick = { amountText = String.format(java.util.Locale.US, "%.2f", preset / 100.0) }
                            )
                        }
                        if (maxPence >= 10L) {
                            TidyFilterChip(
                                label = "All",
                                selected = enteredPence == maxPence,
                                onClick = { amountText = String.format(java.util.Locale.US, "%.2f", maxPence / 100.0) }
                            )
                        }
                    }
                    TidyTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = "Amount",
                        prefix = currency,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("custom_vault_amount_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onTransferVault(if (savingMode) enteredPence else -enteredPence)
                        showCustomTransferDialog = false
                    },
                    enabled = canTransfer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_custom_vault_transfer_button")
                ) {
                    Text(if (savingMode) "Save to Vault" else "Unlock")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCustomTransferDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SavingsQuickActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentAlpha = if (enabled) 1f else 0.45f
    Surface(
        shape = RoundedCornerShape(TidyTokens.SubCardRadius),
        color = TidyCardWhite,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(TidyTokens.SubCardRadius))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TidyPrimaryText.copy(alpha = contentAlpha),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = TidyNavyDeep.copy(alpha = contentAlpha),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
