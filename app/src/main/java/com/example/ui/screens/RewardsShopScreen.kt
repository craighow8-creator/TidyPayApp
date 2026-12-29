package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.TidyTerms
import com.example.data.CareAndGrowthEngine
import com.example.data.RewardCategory
import com.example.data.RewardItem
import com.example.data.formatCurrencyPence
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.AnimatedBalanceText
import com.example.ui.components.ChildScreenTimeBankCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyEmptyStateCard
import com.example.ui.components.TidyGroupedCard
import com.example.ui.components.TidyQuietBanner
import com.example.ui.components.TidySheetDialog
import com.example.ui.components.TidyTabularDivider
import com.example.ui.components.TidyTokens
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.components.tidyHorizontalEdgeFade
import com.example.ui.theme.FinancialPendingText
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary

/**
 * Dedicated calm App Store / Wallet-style Rewards destination.
 * Focused strictly on browsing, filtering, pitching, and redeeming family rewards with
 * zero nested border clutter and crisp dark-mode contrast.
 */
@Composable
fun RewardsShopScreen(
    data: TidyPayDashboardData,
    canEditActiveChild: Boolean,
    onRedeemReward: (RewardItem) -> Unit,
    onOpenParentMode: () -> Unit,
    onStartScreenSession: (Long, String) -> Unit = { _, _ -> },
    onPauseScreenSession: () -> Unit = {},
    onResumeScreenSession: () -> Unit = {},
    onEndScreenSession: (Boolean) -> Unit = {},
    onScreenSessionExpired: () -> Unit = {},
    onSuggestPerk: () -> Unit = {}
) {
    val activeChild = data.activeChild ?: return
    val currency = data.settings.currencySymbol
    val cashoutUnlocked = data.isCashoutUnlocked(activeChild)
    val pendingPence = data.pendingEarningsForChild(activeChild.id)
    val rewardHaptics = rememberTidyHaptics()

    var selectedRewardCategory by remember { mutableStateOf<RewardCategory?>(null) }
    var pendingRedeemReward by remember { mutableStateOf<RewardItem?>(null) }

    val hasAnyActiveRewards = remember(data.rewards) {
        data.rewards.any { it.active }
    }
    val effectiveRewardCategory = if (hasAnyActiveRewards) selectedRewardCategory else null
    val activeRewards = remember(data.rewards, effectiveRewardCategory) {
        data.rewards
            .filter { it.active }
            .filter { effectiveRewardCategory == null || it.categoryEnum == effectiveRewardCategory }
    }
    val auditBlockedToday = activeChild.isAuditBlockedOn(data.todayIsoDate)
    val groundedRewardsLocked = activeChild.isRewardsLockedByGrounded() || auditBlockedToday
    val groundedScreenLocked = activeChild.isScreenTimeLockedByGrounded() || auditBlockedToday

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
                        text = TidyTerms.TERM_REWARDS,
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

            // Borderless Available Balance Header Card
            item {
                TidyGroupedCard(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("perks_balance_card"),
                    contentPadding = TidyTokens.CardPadding
                ) {
                    val isLargeFont = LocalDensity.current.fontScale >= 1.25f
                    val pillLabel = when {
                        pendingPence > 0L -> "${formatCurrencyPence(pendingPence, currency)} pending"
                        cashoutUnlocked -> "Ready to redeem"
                        activeChild.weekCompletedDays.isEmpty() -> "Start Day 1"
                        else -> "${activeChild.weekCompletedDays.size}/${data.settings.standardsUnlockDays} days done"
                    }
                    val pillBg = when {
                        pendingPence > 0L -> StatusAmberContainer
                        cashoutUnlocked -> TidyEmeraldContainer
                        else -> StatusPurpleContainer
                    }
                    val pillFg = when {
                        pendingPence > 0L -> FinancialPendingText
                        cashoutUnlocked -> TidyEmeraldOnContainer
                        else -> StatusPurpleText
                    }
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        if (maxWidth < 310.dp || isLargeFont) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column {
                                    Text(
                                        text = "${activeChild.name}'s ${TidyTerms.TERM_AVAILABLE_BALANCE}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TidyTextSecondary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    AnimatedBalanceText(
                                        amountPence = activeChild.balancePence,
                                        currencySymbol = currency,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = TidyNavyDeep
                                    )
                                }
                                StatusPill(
                                    label = pillLabel,
                                    containerColor = pillBg,
                                    contentColor = pillFg
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${activeChild.name}'s ${TidyTerms.TERM_AVAILABLE_BALANCE}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TidyTextSecondary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    AnimatedBalanceText(
                                        amountPence = activeChild.balancePence,
                                        currencySymbol = currency,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = TidyNavyDeep
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                StatusPill(
                                    label = pillLabel,
                                    containerColor = pillBg,
                                    contentColor = pillFg
                                )
                            }
                        }
                    }
                }
            }

            if (auditBlockedToday) {
                item {
                    com.example.ui.components.AuditBlockedUnlockBanner(
                        reason = activeChild.auditBlockedReason,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else if (groundedRewardsLocked || groundedScreenLocked) {
                item {
                    val liftLabel = CareAndGrowthEngine.formatGroundedLiftLabel(activeChild.groundedUntilEpochMs)
                    val pausedWhat = buildList {
                        if (groundedRewardsLocked) add(TidyTerms.TERM_REWARDS)
                        if (groundedScreenLocked) add("Screen Time")
                    }.joinToString(" & ")
                    val reasonPrefix = if (activeChild.groundedReason.isNotBlank()) "${activeChild.groundedReason} · " else ""
                    TidyQuietBanner(
                        title = "$pausedWhat paused · $liftLabel",
                        subtitle = "${reasonPrefix}Your ${TidyTerms.TERM_AVAILABLE_BALANCE_LOWER} and savings stay safe while grounded.",
                        icon = Icons.Rounded.PauseCircleOutline,
                        containerColor = StatusAmberContainer,
                        accentColor = StatusAmberText,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        testTag = "rewards_grounded_banner"
                    )
                }
            }

            if (activeChild.screenTimeBankMinutes > 0L || activeChild.hasScreenTimeSession) {
                item {
                    ChildScreenTimeBankCard(
                        child = activeChild,
                        canEdit = canEditActiveChild && !groundedScreenLocked,
                        onStartSession = onStartScreenSession,
                        onPauseSession = onPauseScreenSession,
                        onResumeSession = onResumeScreenSession,
                        onEndSession = onEndScreenSession,
                        onSessionExpired = onScreenSessionExpired
                    )
                }
            }

            if (hasAnyActiveRewards) {
                item {
                    val rewardCatScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tidyHorizontalEdgeFade(
                                showStartFade = rewardCatScroll.canScrollBackward,
                                showEndFade = rewardCatScroll.canScrollForward
                            )
                            .horizontalScroll(rewardCatScroll)
                            .padding(horizontal = 16.dp)
                            .testTag("rewards_category_filter_row"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RewardCategoryPill(TidyTerms.TERM_ALL_REWARDS, effectiveRewardCategory == null) {
                            rewardHaptics.tick()
                            selectedRewardCategory = null
                        }
                        RewardCategory.entries.forEach { cat ->
                            RewardCategoryPill(cat.displayName, effectiveRewardCategory == cat) {
                                rewardHaptics.tick()
                                selectedRewardCategory = cat
                            }
                        }
                    }
                }
            }

            if (data.activeChildPendingPerkProposals.isNotEmpty()) {
                item {
                    TidyGroupedCard(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .testTag("child_pending_perk_proposals_card"),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Text(
                            text = TidyTerms.TERM_REWARD_IDEAS,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = TidyNavyDeep
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        data.activeChildPendingPerkProposals.forEachIndexed { idx, proposal ->
                            if (idx > 0) TidyTabularDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = proposal.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TidyTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = proposal.categoryEnum.displayName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TidyTextMuted
                                    )
                                }
                                StatusPill(
                                    label = "Waiting on parent",
                                    containerColor = StatusAmberContainer,
                                    contentColor = StatusAmberText
                                )
                            }
                        }
                    }
                }
            }

            if (activeRewards.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        TidyEmptyStateCard(
                            title = if (!hasAnyActiveRewards) "No ${TidyTerms.TERM_REWARDS_LOWER} added yet" else "No ${TidyTerms.TERM_REWARDS_LOWER} in this category",
                            subtitle = if (!hasAnyActiveRewards) {
                                "Pitch a ${TidyTerms.TERM_REWARD_LOWER} idea you'd love to save for, and your parent can add it to the family shop."
                            } else {
                                "Try switching back to ${TidyTerms.TERM_ALL_REWARDS} to browse the full family shop."
                            },
                            icon = Icons.Rounded.CardGiftcard,
                            iconTint = StatusAmberText,
                            iconContainerColor = StatusAmberContainer,
                            actionLabel = if (!hasAnyActiveRewards) TidyTerms.TERM_SUGGEST_REWARD else TidyTerms.TERM_SHOW_ALL_REWARDS,
                            actionTestTag = "empty_rewards_primary_cta",
                            onActionClick = if (!hasAnyActiveRewards) {
                                onSuggestPerk
                            } else {
                                { selectedRewardCategory = null }
                            }
                        )
                    }
                }
            } else {
                items(activeRewards, key = { it.id }) { reward ->
                    RewardCatalogCard(
                        reward = reward,
                        childBalancePence = activeChild.balancePence,
                        currencySymbol = currency,
                        canEdit = canEditActiveChild,
                        rewardsLockedByGrounded = groundedRewardsLocked,
                        childPointsBalance = activeChild.pointsBalance,
                        pointsPerPound = data.settings.pointsPerPound,
                        onRedeemClick = { pendingRedeemReward = reward }
                    )
                }
            }

            if (canEditActiveChild && hasAnyActiveRewards) {
                item {
                    TidyGroupedCard(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .testTag("perks_suggest_strip_card"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)
                    ) {
                        val isLargeFont = LocalDensity.current.fontScale >= 1.25f
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            if (maxWidth < 310.dp || isLargeFont) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lightbulb,
                                            contentDescription = null,
                                            tint = TidyPrimaryText
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Have a reward idea?",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TidyNavyDeep
                                            )
                                            Text(
                                                text = "Pitch a ${TidyTerms.TERM_REWARD_LOWER} and your parent will review it.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TidyTextSecondary
                                            )
                                        }
                                    }
                                    TextButton(
                                        onClick = onSuggestPerk,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("suggest_perk_button")
                                    ) {
                                        Text(
                                            text = TidyTerms.TERM_SUGGEST_REWARD,
                                            color = TidyPrimaryText,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lightbulb,
                                        contentDescription = null,
                                        tint = TidyPrimaryText
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Have a reward idea?",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TidyNavyDeep
                                        )
                                        Text(
                                            text = "Pitch a ${TidyTerms.TERM_REWARD_LOWER} and your parent will review it.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TidyTextSecondary
                                        )
                                    }
                                    TextButton(
                                        onClick = onSuggestPerk,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("suggest_perk_button")
                                    ) {
                                        Text(
                                            text = TidyTerms.TERM_SUGGEST_REWARD,
                                            color = TidyPrimaryText,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRedeemReward?.let { reward ->
        TidySheetDialog(
            onDismissRequest = { pendingRedeemReward = null },
            icon = {
                Icon(iconForRewardKey(reward.iconKey, reward.categoryEnum), contentDescription = null, tint = TidyPrimaryText)
            },
            title = {
                Text(
                    "Redeem \"${reward.title}\"?",
                    modifier = Modifier.semantics { heading() }
                )
            },
            text = {
                val promptCopy = if (reward.costPence <= 0L) {
                    "Claim \"${reward.title}\" for ${activeChild.name} (${formatCurrencyPence(0L, currency)})? Your parent will be notified to fulfill this reward."
                } else {
                    "Spend ${formatCurrencyPence(reward.costPence, currency)} from ${activeChild.name}'s wallet? Your parent will be notified to fulfill this reward."
                }
                Text(
                    text = promptCopy,
                    style = MaterialTheme.typography.bodyMedium.tabular()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        rewardHaptics.confirm()
                        onRedeemReward(reward)
                        pendingRedeemReward = null
                    },
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_redeem_button")
                ) {
                    Text("Redeem Now", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingRedeemReward = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
