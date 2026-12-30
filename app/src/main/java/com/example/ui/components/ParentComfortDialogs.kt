package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.IrlSpendFundingSource
import com.example.data.LocalProofStore
import com.example.data.SpendCategory
import com.example.data.StandardPeriod
import com.example.data.formatCurrencyPence
import java.io.File
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import kotlin.math.roundToLong
import com.example.ui.theme.TidyPrimaryText

private val IRL_SPEND_PRESETS = listOf("Book Fair", "Sweet Treat", "Toy Shop", "Cafe Snack")
private val GIFT_OCCASION_PRESETS = listOf("Tooth Fairy", "Birthday Gift", "Grandparents", "Holiday Money")
private val REPAY_RATE_OPTIONS = listOf(100L, 200L, 500L)

/**
 * 1-Tap Evening Bulk Sign-Off modal sheet for parents at bedtime.
 * Signs off all remaining daily habits (or evening-only) and optionally approves awaiting chores.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkEveningSignOffSheet(
    children: List<ChildProfile>,
    standards: List<DailyStandard>,
    chores: List<ChoreJob>,
    onConfirm: (childIds: Set<String>, periodFilter: StandardPeriod?, approvePendingChores: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTidyHaptics()
    val context = LocalContext.current
    val proofStore = remember(context) { LocalProofStore(context) }
    var selectedIds by remember(children) { mutableStateOf(children.map { it.id }.toSet()) }
    var periodMode by remember { mutableStateOf("ALL") } // "ALL" or "EVENING"
    var approvePendingChores by remember { mutableStateOf(true) }
    var zoomingProof by remember { mutableStateOf<Pair<String, File>?>(null) }

    val periodFilter = if (periodMode == "EVENING") StandardPeriod.EVENING else null

    val totalPendingStandards = remember(selectedIds, standards, periodFilter) {
        standards.count { std ->
            std.childId in selectedIds &&
                (!std.completedToday || !std.verifiedByParent) &&
                (periodFilter == null || std.periodEnum == periodFilter)
        }
    }
    val totalPendingChores = remember(selectedIds, chores, approvePendingChores) {
        if (!approvePendingChores) 0 else chores.count { c ->
            c.statusEnum == ChoreStatus.AWAITING_APPROVAL &&
                c.claimedByChildId in selectedIds
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 620.dp,
        tonalElevation = 0.dp,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = TidyCardWhite,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("bulk_evening_signoff_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TidySurfaceSubtle,
                    border = BorderStroke(1.dp, TidyTintBorder),
                    modifier = Modifier.size(36.dp)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(20.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "1-Tap Evening Sign-Off",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyNavyDeep,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Sign off remaining ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} & waiting chores before bedtime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                }
            }

            TidyChipRow {
                TidyFilterChip(
                    label = "All Remaining ${com.example.TidyTerms.TERM_DAILY_STANDARDS}",
                    selected = periodMode == "ALL",
                    onClick = { periodMode = "ALL" }
                )
                TidyFilterChip(
                    label = "Evening Only",
                    selected = periodMode == "EVENING",
                    onClick = { periodMode = "EVENING" }
                )
            }

            children.forEach { child ->
                val checked = child.id in selectedIds
                val childPendingStandards = standards.filter { std ->
                    std.childId == child.id &&
                        (!std.completedToday || !std.verifiedByParent) &&
                        (periodFilter == null || std.periodEnum == periodFilter)
                }
                val awaitingReviewCount = childPendingStandards.count { it.completedToday && !it.verifiedByParent }
                val uncompletedCount = childPendingStandards.count { !it.completedToday }
                val awaitingChores = chores.count {
                    it.claimedByChildId == child.id && it.statusEnum == ChoreStatus.AWAITING_APPROVAL
                }
                Surface(
                    shape = RoundedCornerShape(TidyTokens.SubCardRadius),
                    color = if (checked) TidyPrimaryText.copy(alpha = 0.10f) else TidySurfaceSubtle,
                    border = BorderStroke(1.dp, if (checked) TidyPrimaryText else TidyTintBorder),
                    onClick = {
                        haptics.tick()
                        selectedIds = if (checked) selectedIds - child.id else selectedIds + child.id
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ChildAvatarCircle(
                                initial = child.displayInitial,
                                colorHex = child.avatarColorHex,
                                size = 34.dp,
                                childId = child.id
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(child.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = TidyNavyDeep)
                                val stdSummary = when {
                                    awaitingReviewCount > 0 && uncompletedCount > 0 ->
                                        "$awaitingReviewCount ready for review · $uncompletedCount not done"
                                    awaitingReviewCount > 0 ->
                                        "$awaitingReviewCount completed · ready for sign-off"
                                    else ->
                                        "$uncompletedCount ${com.example.TidyTerms.TERM_DAILY_STANDARD_LOWER}(s) remaining"
                                }
                                Text(
                                    text = stdSummary +
                                        if (awaitingChores > 0) " · $awaitingChores chore(s) awaiting" else "",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = TidyTextSecondary
                                )
                            }
                            TidyInlineStatus(
                                label = if (checked) "Included" else "Skip",
                                accentColor = if (checked) TidyPrimaryText else TidyTextSecondary
                            )
                        }
                        if (checked && childPendingStandards.isNotEmpty()) {
                            HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.6f))
                            childPendingStandards.forEach { std ->
                                val stdProof = remember(std.id, std.updatedAtEpochMs) {
                                    proofStore.getProofFileIfExists(LocalProofStore.standardProofKey(std.id))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = std.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TidyTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (stdProof != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { zoomingProof = "${child.name} · ${std.title}" to stdProof }
                                                .testTag("signoff_std_proof_${std.id}")
                                        ) {
                                            LocalProofImage(
                                                file = stdProof,
                                                contentDescription = "${std.title} proof photo",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxWidth().height(48.dp)
                                            )
                                        }
                                    }
                                    StatusPill(
                                        label = if (std.completedToday) "Done by kid" else "Not done",
                                        containerColor = if (std.completedToday) TidyEmeraldContainer else TidyCardWhite,
                                        contentColor = if (std.completedToday) TidyEmeraldOnContainer else TidyTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(TidyTokens.SubCardRadius),
                color = TidySurfaceSubtle,
                border = BorderStroke(1.dp, TidyTintBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Also approve waiting extra chores", style = MaterialTheme.typography.titleSmall)
                        Text("Pays & marks awaiting chores approved in the same tap", style = MaterialTheme.typography.bodySmall, color = TidyTextSecondary)
                    }
                    TidySwitch(
                        checked = approvePendingChores,
                        onCheckedChange = { haptics.tick(); approvePendingChores = it }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        haptics.confirm()
                        onConfirm(selectedIds, periodFilter, approvePendingChores)
                    },
                    enabled = selectedIds.isNotEmpty() && (totalPendingStandards > 0 || totalPendingChores > 0),
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("confirm_bulk_signoff_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (totalPendingStandards + totalPendingChores > 0) {
                            "Sign Off ($totalPendingStandards ${com.example.TidyTerms.TERM_STANDARDS_LOWER}, $totalPendingChores chores)"
                        } else {
                            "Everything Signed Off"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    zoomingProof?.let { (caption, file) ->
        AlertDialog(
            onDismissRequest = { zoomingProof = null },
            containerColor = TidyCardWhite,
            title = { Text(caption, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                LocalProofImage(
                    file = file,
                    contentDescription = caption,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { zoomingProof = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close", fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

/**
 * Dual-mode parent quick logger:
 * 1) "Paid with My Card" -> deducts from child Spend balance (optional shortfall-to-IOU).
 * 2) "Gift / Tooth Fairy" -> credits birthday/gift cash (Spend-only or Spend/Save/Give split).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IrlCardSpendAndGiftDialog(
    children: List<ChildProfile>,
    settings: FamilySettings,
    initialMode: Int = 0, // 0 = Card Spend, 1 = Gift Money
    onRecordCardSpend: (child: ChildProfile, title: String, amountPence: Long, allowAdvance: Boolean, weeklyRepayPence: Long) -> Unit,
    onRecordGiftMoney: (child: ChildProfile, occasion: String, amountPence: Long, applySplit: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onRecordCardSpendWithCategory: ((child: ChildProfile, title: String, amountPence: Long, allowAdvance: Boolean, weeklyRepayPence: Long, category: SpendCategory) -> Unit)? = null,
    onRecordCardSpendWithSource: ((child: ChildProfile, title: String, amountPence: Long, allowAdvance: Boolean, weeklyRepayPence: Long, category: SpendCategory, fundingSource: IrlSpendFundingSource) -> Unit)? = null
) {
    val haptics = rememberTidyHaptics()
    val currency = settings.currencySymbol
    var mode by remember { mutableIntStateOf(initialMode) } // 0 = IRL Spend, 1 = Gift
    var selectedChildId by remember(children) { mutableStateOf(children.firstOrNull()?.id ?: "") }
    val targetChild = children.firstOrNull { it.id == selectedChildId } ?: children.firstOrNull()

    var title by remember(mode) {
        mutableStateOf(if (mode == 0) "Book Fair" else "Tooth Fairy")
    }
    var spendCategory by remember { mutableStateOf(SpendCategory.BOOKS) }
    var fundingSource by remember { mutableStateOf(IrlSpendFundingSource.AVAILABLE_ONLY) }
    var amountText by remember { mutableStateOf("5.00") }
    var allowAdvanceShortfall by remember { mutableStateOf(false) }
    var weeklyRepayPence by remember { mutableLongStateOf(200L) }
    var applyBucketSplit by remember { mutableStateOf(false) }

    val amountPence = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
    val isValidAmount = amountPence in 10L..100_000L
    val childBalance = targetChild?.balancePence ?: 0L
    val childVault = targetChild?.savedGoalPence ?: 0L
    val effectiveAvailable = when (fundingSource) {
        IrlSpendFundingSource.AVAILABLE_ONLY -> childBalance
        IrlSpendFundingSource.VAULT_FIRST -> childVault
        IrlSpendFundingSource.AVAILABLE_THEN_VAULT -> childBalance + childVault
    }
    val shortfallPence = (amountPence - effectiveAvailable).coerceAtLeast(0L)
    val canSubmitSpend = targetChild != null && isValidAmount && title.trim().isNotEmpty() &&
        (shortfallPence == 0L || allowAdvanceShortfall)
    val canSubmitGift = targetChild != null && isValidAmount && title.trim().isNotEmpty()

    TidySheetDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (mode == 0) "Real-Shop Card Spend" else "Gift / Tooth Fairy Money",
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TidyChipRow {
                    TidyFilterChip(
                        label = "Card Spend",
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        leadingIcon = { Icon(Icons.Rounded.CreditCard, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    TidyFilterChip(
                        label = "Gift Money",
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        leadingIcon = { Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }

                if (children.size > 1) {
                    TidyChipRow {
                        children.forEach { c ->
                            TidyFilterChip(
                                label = "${c.name} (${formatCurrencyPence(c.balancePence, currency)})",
                                selected = c.id == selectedChildId,
                                onClick = { selectedChildId = c.id }
                            )
                        }
                    }
                } else if (targetChild != null) {
                    Text(
                        text = "${targetChild.name} · ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE} ${formatCurrencyPence(targetChild.balancePence, currency)}",
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        color = TidyNavyDeep
                    )
                }

                val presets = if (mode == 0) IRL_SPEND_PRESETS else GIFT_OCCASION_PRESETS
                TidyChipRow {
                    presets.forEach { preset ->
                        TidyFilterChip(
                            label = preset,
                            selected = title == preset,
                            onClick = {
                                title = preset
                                if (mode == 0) {
                                    spendCategory = when (preset) {
                                        "Book Fair" -> SpendCategory.BOOKS
                                        "Sweet Treat", "Cafe Snack" -> SpendCategory.SNACKS
                                        else -> SpendCategory.OTHER
                                    }
                                }
                            }
                        )
                    }
                }

                if (mode == 0) {
                    Text(
                        text = "Spend Category (Optional)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyTextSecondary
                    )
                    TidyChipRow {
                        SpendCategory.entries.forEach { cat ->
                            TidyFilterChip(
                                label = cat.displayName,
                                selected = spendCategory == cat,
                                onClick = { spendCategory = cat },
                                modifier = Modifier.testTag("spend_category_chip_${cat.name.lowercase()}")
                            )
                        }
                    }
                }

                TidyTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = if (mode == 0) "Shop / Item" else "Giver / Occasion",
                    placeholder = if (mode == 0) "e.g., Lego set at shop" else "e.g., Granny Birthday",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth().testTag("irl_gift_title_input")
                )

                TidyTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = "Amount",
                    prefix = currency,
                    placeholder = "5.00",
                    isError = amountText.isNotBlank() && !isValidAmount,
                    supportingText = if (amountText.isNotBlank() && !isValidAmount) {
                        { Text("Enter an amount between ${currency}0.10 and ${currency}1000", color = StatusCoralText) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("irl_gift_amount_input")
                )

                if (mode == 0 && targetChild != null && targetChild.savedGoalPence > 0L) {
                    Text(
                        text = "Pay from",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyTextSecondary
                    )
                    TidyChipRow {
                        TidyFilterChip(
                            label = "Available (${formatCurrencyPence(childBalance, currency)})",
                            selected = fundingSource == IrlSpendFundingSource.AVAILABLE_ONLY,
                            onClick = { fundingSource = IrlSpendFundingSource.AVAILABLE_ONLY },
                            modifier = Modifier.testTag("irl_spend_source_available")
                        )
                        TidyFilterChip(
                            label = "Vault (${formatCurrencyPence(childVault, currency)})",
                            selected = fundingSource == IrlSpendFundingSource.VAULT_FIRST,
                            onClick = { fundingSource = IrlSpendFundingSource.VAULT_FIRST },
                            modifier = Modifier.testTag("irl_spend_source_vault")
                        )
                        TidyFilterChip(
                            label = "Both",
                            selected = fundingSource == IrlSpendFundingSource.AVAILABLE_THEN_VAULT,
                            onClick = { fundingSource = IrlSpendFundingSource.AVAILABLE_THEN_VAULT },
                            modifier = Modifier.testTag("irl_spend_source_both")
                        )
                    }
                }

                if (mode == 0 && targetChild != null && isValidAmount) {
                    if (shortfallPence > 0L) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusAmberContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "${targetChild.name} only has ${formatCurrencyPence(effectiveAvailable, currency)} available (${formatCurrencyPence(shortfallPence, currency)} short).",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = StatusAmberText,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Cover shortfall as IOU", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                    TidySwitch(
                                        checked = allowAdvanceShortfall,
                                        onCheckedChange = { haptics.tick(); allowAdvanceShortfall = it }
                                    )
                                }
                                if (allowAdvanceShortfall) {
                                    Text("Weekly IOU deduction", style = MaterialTheme.typography.labelMedium, color = TidyTextSecondary)
                                    TidyChipRow {
                                        REPAY_RATE_OPTIONS.forEach { rate ->
                                            TidyFilterChip(
                                                label = "${formatCurrencyPence(rate, currency)}/wk",
                                                selected = weeklyRepayPence == rate,
                                                onClick = { weeklyRepayPence = rate }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Deducts ${formatCurrencyPence(amountPence, currency)} straight from ${targetChild.name}'s Spend jar.",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = TidyEmeraldOnContainer
                        )
                    }
                } else if (mode == 1) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TidyCanvas,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Apply Spend / Save / Give split", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (applyBucketSplit) {
                                        "Splits across Spend/Save/Give jars. Never counts toward weekly chore cap."
                                    } else {
                                        "Goes 100% into ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE}. Never counts toward weekly chore cap."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyTextSecondary
                                )
                            }
                            TidySwitch(
                                checked = applyBucketSplit,
                                onCheckedChange = { haptics.tick(); applyBucketSplit = it }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val child = targetChild ?: return@Button
                    haptics.confirm()
                    if (mode == 0) {
                        if (onRecordCardSpendWithSource != null) {
                            onRecordCardSpendWithSource(
                                child, title.trim(), amountPence, allowAdvanceShortfall, weeklyRepayPence, spendCategory, fundingSource
                            )
                        } else if (onRecordCardSpendWithCategory != null) {
                            onRecordCardSpendWithCategory(
                                child, title.trim(), amountPence, allowAdvanceShortfall, weeklyRepayPence, spendCategory
                            )
                        } else {
                            onRecordCardSpend(child, title.trim(), amountPence, allowAdvanceShortfall, weeklyRepayPence)
                        }
                    } else {
                        onRecordGiftMoney(child, title.trim(), amountPence, applyBucketSplit)
                    }
                },
                enabled = if (mode == 0) canSubmitSpend else canSubmitGift,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (mode == 0) MaterialTheme.colorScheme.primary else TidyEmerald,
                    contentColor = if (mode == 0) MaterialTheme.colorScheme.onPrimary else Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("irl_gift_submit_button")
            ) {
                Text(if (mode == 0) "Deduct Purchase" else "Add Gift Money")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Child-facing modal dialog for proposing a custom Extra Job to Parent HQ.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KidChoreProposalDialog(
    childName: String,
    currencySymbol: String,
    onSubmit: (title: String, suggestedPence: Long, description: String, screenTimeMinutes: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("1.50") }
    var screenMins by remember { mutableLongStateOf(0L) }

    val pence = ((priceText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
    val valid = title.trim().isNotEmpty() && pence in 0L..10_000L

    TidySheetDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(20.dp)) },
        title = {
            Text("Pitch an Extra Job", modifier = Modifier.semantics { heading() })
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Have an idea to help around the house, $childName? Suggest a fair reward and send it to a parent to review.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )

                TidyTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Job Idea",
                    placeholder = "e.g., Wash the car, Weed flowerbed",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().testTag("kid_proposal_title_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Suggested Reward",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyTextSecondary
                    )
                    TidyTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = "Amount",
                        prefix = currencySymbol,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("kid_proposal_price_input")
                    )
                    TidyChipRow(testTag = "kid_proposal_reward_chip_row") {
                        listOf(50L, 100L, 200L, 300L, 500L).forEach { preset ->
                            val str = String.format(java.util.Locale.UK, "%.2f", preset / 100.0)
                            val isSelected = pence == preset
                            TidyFilterChip(
                                label = formatCurrencyPence(preset, currencySymbol),
                                selected = isSelected,
                                onClick = { priceText = str },
                                modifier = Modifier.testTag("kid_proposal_preset_$preset")
                            )
                        }
                    }
                }

                TidyTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Why it helps (optional)",
                    placeholder = "e.g., Takes about 25 minutes",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Optional Screen-Time Bonus",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyTextSecondary
                    )
                    TidyChipRow(testTag = "kid_proposal_screentime_chip_row") {
                        listOf(0L to "None", 15L to "+15m", 30L to "+30m").forEach { (mins, label) ->
                            TidyFilterChip(
                                label = label,
                                selected = screenMins == mins,
                                onClick = { screenMins = mins },
                                modifier = Modifier.testTag("kid_proposal_screentime_$mins")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.confirm()
                    onSubmit(title.trim(), pence, note.trim(), screenMins)
                },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                modifier = Modifier.heightIn(min = 48.dp).testTag("submit_kid_proposal_button")
            ) { Text("Send Idea", fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Parent review dialog for a Kid-Proposed extra job (adjust price/scope, approve, or decline).
 */
@Composable
fun ReviewChoreProposalDialog(
    chore: ChoreJob,
    proposerName: String,
    currencySymbol: String,
    onAccept: (finalPence: Long, finalScreenTimeMinutes: Long, assignOpenToAll: Boolean) -> Unit,
    onDecline: (note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    var priceText by remember(chore.id) {
        mutableStateOf(String.format(java.util.Locale.UK, "%.2f", chore.rewardPence / 100.0))
    }
    var screenMinsText by remember(chore.id) {
        mutableStateOf(if (chore.screenTimeMinutes > 0L) chore.screenTimeMinutes.toString() else "0")
    }
    var openToAll by remember { mutableStateOf(false) }
    var declineNote by remember { mutableStateOf("") }

    val pence = ((priceText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val screenMins = (screenMinsText.toLongOrNull() ?: 0L).coerceAtLeast(0L)

    TidySheetDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Review \"$proposerName's Idea\"", modifier = Modifier.semantics { heading() })
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(chore.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TidyNavyDeep)
                if (chore.description.isNotBlank()) {
                    Text(chore.description, style = MaterialTheme.typography.bodySmall, color = TidyTextSecondary)
                }
                TidyTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = "Approved Reward",
                    prefix = currencySymbol,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                TidyTextField(
                    value = screenMinsText,
                    onValueChange = { screenMinsText = it.filter { ch -> ch.isDigit() } },
                    label = "Screen-Time Bonus (mins)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = RoundedCornerShape(TidyTokens.SubCardRadius),
                    color = TidySurfaceSubtle,
                    border = BorderStroke(1.dp, TidyTintBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Open to any sibling", style = MaterialTheme.typography.titleSmall)
                            Text("Off = reserved exclusively for $proposerName", style = MaterialTheme.typography.bodySmall, color = TidyTextSecondary)
                        }
                        TidySwitch(checked = openToAll, onCheckedChange = { haptics.tick(); openToAll = it })
                    }
                }
                HorizontalDivider(color = TidyTintBorder)
                TidyTextField(
                    value = declineNote,
                    onValueChange = { declineNote = it },
                    label = "Decline Note (only if declining)",
                    placeholder = "e.g., Let's save this for Saturday",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.confirm()
                    onAccept(pence, screenMins, openToAll)
                },
                colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("accept_proposal_button")
            ) { Text("Approve & Post") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = {
                        haptics.tick()
                        onDecline(declineNote.trim())
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("decline_proposal_button")
                ) { Text("Decline", color = StatusCoralText) }
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel")
                }
            }
        }
    )
}

/**
 * Copies all non-duplicate Daily Standards from one sibling to another.
 */
@Composable
fun CopyRoutineFromSiblingDialog(
    children: List<ChildProfile>,
    standards: List<DailyStandard>,
    onCopyRoutine: (sourceChild: ChildProfile, targetChild: ChildProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    var sourceId by remember(children) {
        val bestSource = children.maxByOrNull { c -> standards.count { it.childId == c.id } }
        mutableStateOf(bestSource?.id ?: children.firstOrNull()?.id ?: "")
    }
    var targetId by remember(children, sourceId) {
        mutableStateOf(children.firstOrNull { it.id != sourceId }?.id ?: "")
    }

    val sourceChild = children.firstOrNull { it.id == sourceId }
    val targetChild = children.firstOrNull { it.id == targetId }
    val sourceCount = standards.count { it.childId == sourceId }

    TidySheetDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Copy Daily Routine", modifier = Modifier.semantics { heading() })
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Copy missing ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} from one child's routine to another sibling without creating duplicates.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
                Text("Copy From", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TidyTextSecondary)
                TidyChipRow {
                    children.forEach { c ->
                        val count = standards.count { it.childId == c.id }
                        TidyFilterChip(
                            label = "${c.name} ($count)",
                            selected = sourceId == c.id,
                            onClick = {
                                sourceId = c.id
                                if (targetId == c.id) {
                                    targetId = children.firstOrNull { it.id != c.id }?.id ?: ""
                                }
                            }
                        )
                    }
                }
                Text("Copy To", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TidyTextSecondary)
                TidyChipRow {
                    children.filter { it.id != sourceId }.forEach { c ->
                        TidyFilterChip(
                            label = c.name,
                            selected = targetId == c.id,
                            onClick = { targetId = c.id }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (sourceChild != null && targetChild != null) {
                        haptics.confirm()
                        onCopyRoutine(sourceChild, targetChild)
                    }
                },
                enabled = sourceChild != null && targetChild != null && sourceCount > 0,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_copy_routine_button")
            ) { Text("Copy $sourceCount ${com.example.TidyTerms.TERM_STANDARD}(s)") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}
