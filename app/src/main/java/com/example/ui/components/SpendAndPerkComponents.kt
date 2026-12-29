package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PerkProposal
import com.example.data.RewardCategory
import com.example.data.SpendBreakdownReport
import com.example.data.SpendCategory
import com.example.data.formatCurrencyPence
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyCardTranslucent
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import com.example.ui.theme.TidyTrackNeutral
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import com.example.ui.theme.TidyPrimaryText

@Composable
fun spendCategoryAccentColor(category: SpendCategory): Color = when (category) {
    SpendCategory.SNACKS -> StatusAmberText
    SpendCategory.GAMING -> StatusPurpleText
    SpendCategory.BOOKS -> TidyPrimaryText
    SpendCategory.OUTINGS -> TidyEmerald
    SpendCategory.OTHER -> StatusSkyText
}

/**
 * Compact, tabular Spend Category Breakdown card (zero pie-chart clutter).
 * Reconciles 100% with IRL_CARD_SPEND ledger totals and adheres to:
 * - Layered translucency (`TidyCardTranslucent`)
 * - 1dp hairline border (`TidyTintBorder`)
 * - <= 3 top-level visual components (Header + Tabular rows)
 */
@Composable
fun SpendBreakdownTabularCard(
    report: SpendBreakdownReport,
    currencySymbol: String,
    title: String = "Card Spend by Category",
    emptyMessage: String = "Tag real-shop card purchases with Snacks, Gaming, Books, or Outings to see a breakdown here.",
    modifier: Modifier = Modifier,
    cardTestTag: String = "spend_breakdown_card"
) {
    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardTranslucent,
        border = BorderStroke(1.dp, TidyTintBorder),
        shadowElevation = TidyTokens.CardElevation,
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTestTag)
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
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = if (report.totalTransactions > 0) {
                            "${report.totalTransactions} card ${if (report.totalTransactions == 1) "purchase" else "purchases"}"
                        } else {
                            "No card purchases logged yet"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextMuted
                    )
                }
                if (report.totalSpendPence > 0L) {
                    Text(
                        text = formatCurrencyPence(report.totalSpendPence, currencySymbol),
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = FontWeight.ExtraBold,
                        color = TidyNavyDeep,
                        modifier = Modifier.testTag("${cardTestTag}_total")
                    )
                }
            }

            if (report.rows.isEmpty()) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    report.rows.forEachIndexed { idx, row ->
                        if (idx > 0) {
                            TidyTabularDivider()
                        }
                        val accent = spendCategoryAccentColor(row.category)
                        val pct = (row.shareFraction * 100f).roundToInt().coerceIn(0, 100)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .testTag("${cardTestTag}_row_${row.category.name.lowercase()}"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Text(
                                        text = row.category.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TidyTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "($pct%)",
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = TidyTextMuted
                                    )
                                }
                                Text(
                                    text = formatCurrencyPence(row.totalPence, currencySymbol),
                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = TidyNavyDeep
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
                                        .fillMaxWidth(row.shareFraction.coerceIn(0.04f, 1f))
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Kid-friendly native bottom sheet to pitch a new Perk / Reward idea.
 * Children cannot set final prices or bypass parent approval — proposals route
 * straight into Admin HQ Inbox where a parent sets the cost and approves or dismisses.
 */
@Composable
fun KidPerkProposalSheet(
    childName: String,
    onSubmit: (title: String, category: RewardCategory, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(RewardCategory.TREATS) }
    var note by remember { mutableStateOf("") }
    val catScroll = rememberScrollState()
    val canSubmit = title.trim().isNotEmpty()

    TidySheetDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = TidyPrimaryText) },
        title = {
            Text(
                text = com.example.TidyTerms.TERM_SUGGEST_REWARD,
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Have a cool reward idea, $childName? Send it to your parent — they will check it and choose the final shop price.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )

                TidyTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = com.example.TidyTerms.TERM_REWARD_IDEA,
                    placeholder = "e.g., Pick Friday movie or Ice cream outing",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("perk_proposal_title_input")
                )

                Text(
                    text = "Type of ${com.example.TidyTerms.TERM_REWARD}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TidyTextSecondary
                )
                TidyChipRow {
                    RewardCategory.entries.forEach { cat ->
                        TidyFilterChip(
                            label = cat.displayName,
                            selected = category == cat,
                            onClick = { category = cat },
                            modifier = Modifier.testTag("perk_proposal_cat_${cat.name.lowercase()}")
                        )
                    }
                }

                TidyTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Why I'd love this (Optional)",
                    placeholder = "e.g., Great treat after finishing my week!",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("perk_proposal_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.confirm()
                    onSubmit(title.trim(), category, note.trim())
                },
                enabled = canSubmit,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("submit_perk_proposal_button")
            ) {
                Text("Send Idea")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Parent-only sheet opened from Admin HQ Inbox when approving a child's Perk Proposal.
 * Allows parent to confirm/edit the final title, category, and shop cost before publishing.
 */
@Composable
fun ApprovePerkProposalSheet(
    proposal: PerkProposal,
    currencySymbol: String,
    onApprove: (finalTitle: String, finalCostPence: Long, finalCategory: RewardCategory) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    var title by remember(proposal) { mutableStateOf(proposal.title) }
    var category by remember(proposal) { mutableStateOf(proposal.categoryEnum) }
    var costText by remember(proposal) {
        val defaultPence = proposal.suggestedCostPence.takeIf { it >= 50L } ?: 200L
        mutableStateOf(String.format(Locale.UK, "%.2f", defaultPence / 100.0))
    }
    val catScroll = rememberScrollState()

    val parsedCostPence = ((costText.toDoubleOrNull() ?: -1.0) * 100.0).roundToLong()
    val costValid = parsedCostPence in 10L..100_000L
    val canApprove = title.trim().isNotEmpty() && costValid

    TidySheetDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = TidyEmerald) },
        title = {
            Text(
                text = com.example.TidyTerms.TERM_APPROVE_REWARD,
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Suggested by ${proposal.childName}" +
                        if (proposal.note.isNotBlank()) " · \"${proposal.note}\"" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )

                TidyTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Shop Reward Title",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("approve_perk_title_input")
                )

                TidyTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = "Parent-Set Shop Price",
                    prefix = currencySymbol,
                    placeholder = "2.00",
                    isError = costText.isNotBlank() && !costValid,
                    supportingText = if (costText.isNotBlank() && !costValid) {
                        { Text("Enter a valid price (${currencySymbol}0.10–${currencySymbol}1000)", color = StatusCoralText) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("approve_perk_cost_input")
                )

                TidyQuickAmountRow(
                    currencySymbol = currencySymbol,
                    presets = listOf("1.00", "2.00", "5.00", "10.00"),
                    currentValue = costText,
                    onSelectPreset = { costText = it },
                    tagPrefix = "approve_perk_amount"
                )

                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TidyTextSecondary
                )
                TidyChipRow {
                    RewardCategory.entries.forEach { cat ->
                        TidyFilterChip(
                            label = cat.displayName,
                            selected = category == cat,
                            onClick = { category = cat }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.confirm()
                    onApprove(title.trim(), parsedCostPence, category)
                },
                enabled = canApprove,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_approve_perk_button")
            ) {
                Text("Add to Shop")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
