package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Icecream
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Toys
import androidx.compose.material.icons.rounded.Tv
import com.example.ui.components.TidySheetDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChildProfile
import com.example.data.LocalProofStore
import com.example.data.RewardCategory
import com.example.data.RewardItem
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.WalletTransaction
import com.example.data.WishCategory
import com.example.data.WishListItem
import com.example.data.formatCurrencyPence
import com.example.data.formatShortTimestamp
import com.example.data.formatSignedCurrencyPence
import com.example.data.FamilyGoalAndAllowanceEngine
import com.example.data.ScreenTimeBankEngine
import com.example.data.SpendBreakdownEngine
import com.example.data.TidyPayEconomics
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.AnimatedBalanceText
import com.example.ui.components.BucketsOverviewCard
import com.example.ui.components.ChildScreenTimeBankCard
import com.example.ui.components.MilestoneBadgesShelf
import com.example.ui.components.SharedFamilyGoalCard
import com.example.ui.components.SpendBreakdownTabularCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyChipRow
import com.example.ui.components.TidyEmptyStateCard
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidyTabularDivider
import com.example.ui.components.TidyTextField
import com.example.ui.components.TidyTokens
import com.example.data.CareAndGrowthEngine
import com.example.ui.components.SavingsGrowthSimulatorCard
import com.example.ui.components.WishListPlannerCard
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.components.tidyHorizontalEdgeFade
import com.example.ui.theme.FinancialLockedContainer
import com.example.ui.theme.FinancialLockedText
import com.example.ui.theme.FinancialPendingContainer
import com.example.ui.theme.FinancialPendingText
import com.example.ui.theme.FinancialSpendableContainer
import com.example.ui.theme.FinancialSpendableText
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
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyHeaderDark
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPillNeutral
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import com.example.ui.theme.TidyTrackNeutral
import java.util.Locale
import kotlin.math.roundToLong
import com.example.ui.theme.TidyPrimaryText

fun iconForRewardKey(key: String, category: RewardCategory): ImageVector {
    return when (key.lowercase()) {
        "tv", "screen" -> Icons.Rounded.Tv
        "icecream", "treat" -> Icons.Rounded.Icecream
        "toys", "lego" -> Icons.Rounded.Toys
        "movie", "cinema" -> Icons.Rounded.Movie
        "gift" -> Icons.Rounded.CardGiftcard
        else -> when (category) {
            RewardCategory.SCREEN_TIME -> Icons.Rounded.Tv
            RewardCategory.TOYS -> Icons.Rounded.Toys
            RewardCategory.OUTINGS -> Icons.Rounded.Movie
            RewardCategory.TREATS -> Icons.Rounded.Icecream
            RewardCategory.PRIVILEGES -> Icons.Rounded.Star
        }
    }
}

private val VOUCHER_BRANDS = listOf("PlayStation", "Roblox", "Amazon", "Xbox", "Cinema", "Other")

@Composable
fun WalletAndShopScreen(
    data: TidyPayDashboardData,
    canEditActiveChild: Boolean,
    initialSegment: Int = 0,
    onRedeemReward: (RewardItem) -> Unit,
    onRequestCashoutOrVoucher: (String, Long) -> Unit,
    onTransferVault: (Long) -> Unit,
    onUpdateSavingsGoal: (String, Long) -> Unit,
    onOpenParentMode: () -> Unit,
    onDonateFromGiveJar: (String, Long) -> Unit = { _, _ -> },
    onContributeSharedGoal: (Long) -> Unit = {},
    onStartScreenSession: (Long, String) -> Unit = { _, _ -> },
    onPauseScreenSession: () -> Unit = {},
    onResumeScreenSession: () -> Unit = {},
    onEndScreenSession: (Boolean) -> Unit = {},
    onScreenSessionExpired: () -> Unit = {},
    proofStore: LocalProofStore? = null,
    proofVersion: Int = 0,
    onSaveWishItem: (String?, String, Long, WishCategory, String, Int, Uri?, Boolean) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onPromoteWishToVaultGoal: (WishListItem) -> Unit = {},
    onToggleWishPurchased: (WishListItem) -> Unit = {},
    onDeleteWishItem: (WishListItem) -> Unit = {},
    onSuggestJob: () -> Unit = {},
    onSuggestPerk: (() -> Unit)? = null
) {
    val effectiveSuggestPerk: () -> Unit = onSuggestPerk ?: onSuggestJob
    if (initialSegment == 1) {
        SavingsVaultScreen(
            data = data,
            canEditActiveChild = canEditActiveChild,
            onRequestCashoutOrVoucher = onRequestCashoutOrVoucher,
            onTransferVault = onTransferVault,
            onUpdateSavingsGoal = onUpdateSavingsGoal,
            onOpenParentMode = onOpenParentMode,
            onDonateFromGiveJar = onDonateFromGiveJar,
            onContributeSharedGoal = onContributeSharedGoal,
            proofStore = proofStore,
            proofVersion = proofVersion,
            onSaveWishItem = onSaveWishItem,
            onPromoteWishToVaultGoal = onPromoteWishToVaultGoal,
            onToggleWishPurchased = onToggleWishPurchased,
            onDeleteWishItem = onDeleteWishItem
        )
    } else {
        RewardsShopScreen(
            data = data,
            canEditActiveChild = canEditActiveChild,
            onRedeemReward = onRedeemReward,
            onOpenParentMode = onOpenParentMode,
            onStartScreenSession = onStartScreenSession,
            onPauseScreenSession = onPauseScreenSession,
            onResumeScreenSession = onResumeScreenSession,
            onEndScreenSession = onEndScreenSession,
            onScreenSessionExpired = onScreenSessionExpired,
            onSuggestPerk = effectiveSuggestPerk
        )
    }
}


@Composable
internal fun CashoutAndVoucherCard(
    child: ChildProfile,
    currencySymbol: String,
    cashoutUnlocked: Boolean,
    requiredDays: Int,
    canEdit: Boolean,
    pointsPerPound: Long = 100L,
    onSubmitRequest: (String, Long) -> Unit
) {
    var mode by remember { mutableStateOf("CASH") } // CASH or VOUCHER
    var selectedBrand by remember { mutableStateOf(VOUCHER_BRANDS.first()) }
    var amountText by remember { mutableStateOf("5.00") }
    val amountPence = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
    val requiredPoints = TidyPayEconomics.penceToPoints(amountPence.coerceAtLeast(0L), pointsPerPound)
    val hasEnoughPoints = child.pointsBalance >= requiredPoints
    val validAmount = amountPence in 50L..child.balancePence && hasEnoughPoints
    val parsedDouble = amountText.toDoubleOrNull()
    val cashoutPointsShort = amountPence in 50L..child.balancePence && !hasEnoughPoints
    val cashoutFieldHint = when {
        amountText.isNotBlank() && parsedDouble == null -> "Enter a valid amount"
        amountText.isNotBlank() && amountPence < 50L -> "Minimum request is ${formatCurrencyPence(50L, currencySymbol)}"
        amountPence > child.balancePence -> "Exceeds ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE_LOWER} (${formatCurrencyPence(child.balancePence, currencySymbol)})"
        cashoutPointsShort -> "Needs $requiredPoints pts (you have ${child.pointsBalance} pts)"
        else -> null
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = TidyCardWhite,
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Cashout or Gift Voucher", style = MaterialTheme.typography.titleMedium, color = TidyTextPrimary)
                StatusPill(
                    label = if (cashoutUnlocked) "Unlocked ✓" else "${child.weekCompletedDays.size}/$requiredDays days",
                    containerColor = if (cashoutUnlocked) TidyEmeraldContainer else StatusAmberContainer,
                    contentColor = if (cashoutUnlocked) TidyEmeraldOnContainer else StatusAmberText
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (cashoutUnlocked) {
                    "Request real cash or a digital voucher from your ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE_LOWER}."
                } else {
                    "Complete $requiredDays days of ${com.example.TidyTerms.TERM_DAILY_STANDARDS} this week to unlock cashouts."
                },
                style = MaterialTheme.typography.bodySmall,
                color = TidyTextSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${com.example.TidyTerms.TERM_AVAILABLE_BALANCE}: ${formatCurrencyPence(child.balancePence, currencySymbol)} · ${child.pointsBalance} pts",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = TidyTextMuted,
                modifier = Modifier.testTag("cashout_balance_points_summary")
            )

            Spacer(modifier = Modifier.height(12.dp))
            val modeHaptics = rememberTidyHaptics()
            TidyChipRow {
                TidyFilterChip(selected = mode == "CASH", onClick = { modeHaptics.tick(); mode = "CASH" }, label = "Cash Request")
                TidyFilterChip(selected = mode == "VOUCHER", onClick = { modeHaptics.tick(); mode = "VOUCHER" }, label = "Gift / Voucher")
            }

            if (mode == "VOUCHER") {
                Spacer(modifier = Modifier.height(6.dp))
                TidyChipRow {
                    VOUCHER_BRANDS.forEach { brand ->
                        TidyFilterChip(
                            selected = selectedBrand == brand,
                            onClick = { modeHaptics.tick(); selectedBrand = brand },
                            label = brand
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            TidyTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = "Amount",
                prefix = currencySymbol,
                placeholder = "5.00",
                isError = cashoutFieldHint != null,
                supportingText = cashoutFieldHint?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            if (cashoutUnlocked && cashoutPointsShort) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Cashouts require both ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE_LOWER} and points. Vault interest and match bonuses are cash-only and don't add points.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusAmberText,
                    modifier = Modifier.testTag("cashout_points_required_explanation")
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = {
                    val label = if (mode == "CASH") "Cashout Request" else "$selectedBrand Gift Voucher"
                    onSubmitRequest(label, amountPence)
                },
                enabled = canEdit && cashoutUnlocked && validAmount,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("submit_cashout_request_button")
            ) {
                if (!cashoutUnlocked) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Locked by Standards Pay Gate")
                } else if (cashoutPointsShort) {
                    Text(
                        "Requires $requiredPoints pts",
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        if (mode == "CASH") "Request ${formatCurrencyPence(amountPence.coerceAtLeast(0L), currencySymbol)} Cash"
                        else "Request $selectedBrand Voucher",
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun SavingsVaultCard(
    child: ChildProfile,
    currencySymbol: String,
    canEdit: Boolean,
    onLockOnePound: () -> Unit,
    onUnlockOnePound: () -> Unit,
    onEditGoal: () -> Unit
) {
    val target = child.savingsGoalTargetPence.coerceAtLeast(100L)
    val progress = (child.savedGoalPence.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "savings_vault_progress"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = TidyCardWhite,
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Savings, contentDescription = null, tint = TidyEmerald, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Savings Vault", style = MaterialTheme.typography.titleMedium, color = TidyTextPrimary)
                        Text(
                            text = child.savingsGoalName.ifBlank { "Set a big savings goal!" },
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                }
                IconButton(onClick = onEditGoal, enabled = canEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit savings goal", tint = TidyPrimaryText)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                AnimatedBalanceText(
                    amountPence = child.savedGoalPence,
                    currencySymbol = currencySymbol,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TidyEmeraldOnContainer
                )
                Text(
                    text = "of ${formatCurrencyPence(target, currencySymbol)} goal (${(progress * 100).toInt()}%)",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = TidyTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                color = TidyEmerald,
                trackColor = TidyTrackNeutral,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onLockOnePound,
                    enabled = canEdit && child.balancePence >= 100L,
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("vault_lock_one_pound")
                ) {
                    Text("+ Lock ${currencySymbol}1")
                }
                OutlinedButton(
                    onClick = onUnlockOnePound,
                    enabled = canEdit && child.savedGoalPence >= 100L,
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("vault_unlock_one_pound")
                ) {
                    Text("Move ${currencySymbol}1 Back")
                }
            }
        }
    }
}

@Composable
internal fun EditSavingsGoalDialog(
    initialName: String,
    initialTargetPence: Long,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit
) {
    val haptics = rememberTidyHaptics()
    val focusManager = LocalFocusManager.current
    var name by remember { mutableStateOf(initialName) }
    var targetText by remember { mutableStateOf(String.format(Locale.UK, "%.2f", initialTargetPence / 100.0)) }
    val parsedPence = ((targetText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
    val targetError = when {
        targetText.isNotBlank() && targetText.toDoubleOrNull() == null -> "Enter a valid number"
        targetText.isNotBlank() && parsedPence < 100L -> "Minimum goal is ${formatCurrencyPence(100L, currencySymbol)}"
        else -> null
    }
    val canSave = parsedPence >= 100L

    TidySheetDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Edit Savings Vault Goal",
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TidyTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Savings Goal",
                    placeholder = "e.g., Football Boots, Nintendo Game",
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                TidyTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = "Goal Target",
                    prefix = currencySymbol,
                    placeholder = "20.00",
                    isError = targetError != null,
                    supportingText = targetError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (canSave) {
                                haptics.confirm()
                                onSave(name.trim().ifBlank { "My Big Goal" }, parsedPence)
                            } else {
                                haptics.error()
                            }
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.confirm()
                    onSave(name.trim().ifBlank { "My Big Goal" }, parsedPence.coerceAtLeast(100L))
                },
                enabled = canSave,
                shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                contentPadding = TidyTokens.ButtonPadding,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_savings_goal_button")
            ) { Text("Save Goal") }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Cancel") }
        }
    )
}

@Composable
internal fun RewardCategoryPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else TidySurfaceSubtle,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else TidyTintBorder),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else TidyTextSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RewardCatalogCard(
    reward: RewardItem,
    childBalancePence: Long,
    currencySymbol: String,
    canEdit: Boolean,
    rewardsLockedByGrounded: Boolean = false,
    childPointsBalance: Long = Long.MAX_VALUE,
    pointsPerPound: Long = 100L,
    onRedeemClick: () -> Unit
) {
    val hasMoney = childBalancePence >= reward.costPence
    val requiredPoints = TidyPayEconomics.penceToPoints(reward.costPence, pointsPerPound)
    val hasPoints = childPointsBalance >= requiredPoints
    val canAfford = hasMoney && hasPoints
    val shortfall = (reward.costPence - childBalancePence).coerceAtLeast(0L)
    val pointsShortfall = (requiredPoints - childPointsBalance).coerceAtLeast(0L)
    val bankedMinutes = ScreenTimeBankEngine.resolveRewardBankMinutes(reward)
    val isLargeFont = LocalDensity.current.fontScale >= 1.25f

    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardWhite,
        shadowElevation = TidyTokens.CardElevation,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("reward_card_${reward.id}")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            val stackPriceAndButton = maxWidth < 340.dp || isLargeFont
            val leadingIcon: @Composable () -> Unit = {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (canAfford && !rewardsLockedByGrounded) TidyEmeraldContainer else StatusSkyContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForRewardKey(reward.iconKey, reward.categoryEnum),
                        contentDescription = reward.categoryEnum.displayName,
                        tint = if (canAfford && !rewardsLockedByGrounded) TidyEmeraldOnContainer else StatusSkyText,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            val metaBlock: @Composable (Modifier) -> Unit = { metaMod ->
                Column(modifier = metaMod) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(reward.categoryEnum.displayName, TidyPillNeutral, TidyTextSecondary)
                        if (bankedMinutes > 0L) {
                            StatusPill(
                                label = "+${ScreenTimeBankEngine.formatMinutesLabel(bankedMinutes)} banked",
                                containerColor = StatusSkyContainer,
                                contentColor = StatusSkyText
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(reward.title, style = MaterialTheme.typography.titleMedium, color = TidyTextPrimary)
                    if (reward.description.isNotBlank()) {
                        Text(reward.description, style = MaterialTheme.typography.bodySmall, color = TidyTextSecondary)
                    }
                    if (hasMoney && !hasPoints && !rewardsLockedByGrounded) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Needs $requiredPoints pts (${childPointsBalance} pts available; bonus cash has no points)",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = StatusAmberText,
                            modifier = Modifier.testTag("reward_points_short_hint_${reward.id}")
                        )
                    }
                }
            }
            val redeemButton: @Composable (Modifier) -> Unit = { btnMod ->
                Button(
                    onClick = onRedeemClick,
                    enabled = canEdit && canAfford && !rewardsLockedByGrounded,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TidyEmerald,
                        contentColor = Color.White,
                        disabledContainerColor = TidyTrackNeutral,
                        disabledContentColor = TidyTextMuted
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = btnMod
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .testTag("redeem_reward_${reward.id}")
                ) {
                    Text(
                        text = when {
                            rewardsLockedByGrounded -> "Paused"
                            canAfford -> "Redeem"
                            !hasMoney -> "${formatCurrencyPence(shortfall, currencySymbol)} short"
                            else -> "$pointsShortfall pts short"
                        },
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (stackPriceAndButton) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        leadingIcon()
                        Spacer(modifier = Modifier.width(12.dp))
                        metaBlock(Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatCurrencyPence(reward.costPence, currencySymbol),
                            style = MaterialTheme.typography.titleLarge.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = TidyNavyDeep,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        redeemButton(Modifier)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    leadingIcon()
                    Spacer(modifier = Modifier.width(14.dp))
                    metaBlock(Modifier.weight(1f))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = formatCurrencyPence(reward.costPence, currencySymbol),
                            style = MaterialTheme.typography.titleLarge.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = TidyNavyDeep,
                            maxLines = 1
                        )
                        redeemButton(Modifier)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TransactionHistoryRow(tx: WalletTransaction, currencySymbol: String) {
    val isVaultTransfer = tx.typeEnum == TransactionType.VAULT_TRANSFER
    val isScreenTimeTx = tx.typeEnum == TransactionType.SCREEN_TIME_EARNED ||
        tx.typeEnum == TransactionType.SCREEN_TIME_USED
    val isGiftTx = tx.typeEnum == TransactionType.GIFT_MONEY
    val isCardSpendTx = tx.typeEnum == TransactionType.IRL_CARD_SPEND
    val isAdvanceIssued = tx.typeEnum == TransactionType.ADVANCE_ISSUED
    val isAdvanceRepayment = tx.typeEnum == TransactionType.ADVANCE_REPAYMENT
    val isCredit = tx.amountPence >= 0L
    val iconBg = when {
        isScreenTimeTx || isVaultTransfer || isAdvanceRepayment -> StatusSkyContainer
        isAdvanceIssued -> StatusAmberContainer
        isGiftTx -> TidyEmeraldContainer
        isCardSpendTx -> StatusCoralContainer
        isCredit -> TidyEmeraldContainer
        else -> StatusCoralContainer
    }
    val iconTint = when {
        isScreenTimeTx || isVaultTransfer || isAdvanceRepayment -> StatusSkyText
        isAdvanceIssued -> StatusAmberText
        isGiftTx -> TidyEmeraldOnContainer
        isCardSpendTx -> StatusCoralText
        isCredit -> TidyEmeraldOnContainer
        else -> StatusCoralText
    }
    val iconVector = when {
        isScreenTimeTx -> Icons.Rounded.Timer
        isVaultTransfer -> Icons.Rounded.Savings
        isGiftTx -> Icons.Rounded.CardGiftcard
        isCardSpendTx -> Icons.Rounded.CreditCard
        isAdvanceIssued -> Icons.Rounded.Payments
        isAdvanceRepayment -> Icons.Rounded.CheckCircle
        isCredit -> Icons.Rounded.ArrowDownward
        else -> Icons.Rounded.ArrowUpward
    }
    val directionLabel = when {
        tx.typeEnum == TransactionType.SCREEN_TIME_EARNED -> "Banked"
        tx.typeEnum == TransactionType.SCREEN_TIME_USED -> "Session"
        isGiftTx -> "Gift"
        isCardSpendTx -> "Card Spend"
        isAdvanceIssued -> "IOU Issued"
        isAdvanceRepayment -> "IOU Repaid"
        isVaultTransfer -> if (tx.amountPence < 0L) "To Vault" else "From Vault"
        isCredit -> "Credit"
        else -> "Debit"
    }
    val amountColor = when {
        isScreenTimeTx || isAdvanceRepayment -> StatusSkyText
        isVaultTransfer -> TidyPrimaryText
        isAdvanceIssued -> StatusAmberText
        isCredit -> TidyEmeraldOnContainer
        else -> StatusCoralText
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = iconVector,
                contentDescription = directionLabel,
                tint = iconTint,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tx.title,
                style = MaterialTheme.typography.titleSmall,
                color = TidyTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isCardSpendTx) {
                    "${tx.typeEnum.label} • ${tx.spendCategoryEnum.displayName} • ${formatShortTimestamp(tx.createdAtEpochMs)}"
                } else {
                    "${tx.typeEnum.label} • ${formatShortTimestamp(tx.createdAtEpochMs)}"
                },
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = TidyTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatSignedCurrencyPence(tx.amountPence, currencySymbol),
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = amountColor,
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.height(2.dp))
            val badgeText = if (tx.statusEnum != TransactionStatus.COMPLETED) {
                tx.statusEnum.label
            } else {
                directionLabel
            }
            val badgeBg = when {
                tx.statusEnum == TransactionStatus.PENDING_FULFILLMENT -> StatusAmberContainer
                tx.statusEnum == TransactionStatus.FULFILLED -> TidyEmeraldContainer
                tx.statusEnum == TransactionStatus.REFUNDED -> StatusCoralContainer
                isVaultTransfer -> StatusSkyContainer
                isCredit -> TidyEmeraldContainer
                else -> StatusCoralContainer
            }
            val badgeFg = when {
                tx.statusEnum == TransactionStatus.PENDING_FULFILLMENT -> StatusAmberText
                tx.statusEnum == TransactionStatus.FULFILLED -> TidyEmeraldOnContainer
                tx.statusEnum == TransactionStatus.REFUNDED -> StatusCoralText
                isVaultTransfer -> StatusSkyText
                isCredit -> TidyEmeraldOnContainer
                else -> StatusCoralText
            }
            StatusPill(label = badgeText, containerColor = badgeBg, contentColor = badgeFg)
        }
    }
}
