package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Schedule
import com.example.ui.components.TidySheetDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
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
import com.example.data.FamilyGoalAndAllowanceEngine
import com.example.data.FamilySettings
import com.example.data.RolloverCalculator
import com.example.data.WalletTransaction
import com.example.data.formatCurrencyPence
import com.example.ui.components.CollapsibleSettingsHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyChipRow
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidySwitch
import com.example.ui.components.TidyTextField
import com.example.ui.components.TidyTokens
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTrackNeutral
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import com.example.ui.theme.TidyPrimaryText
import androidx.compose.foundation.shape.CircleShape

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SharedFamilyGoalSettingsCard(
    settings: FamilySettings,
    children: List<ChildProfile>,
    transactions: List<WalletTransaction>,
    onSaveGoal: (title: String, targetPence: Long, active: Boolean) -> Unit,
    onParentBoost: (amountPence: Long) -> Unit,
    onCelebrateAndReset: (keepActive: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    val focusManager = LocalFocusManager.current
    val currency = settings.currencySymbol
    var expanded by remember { mutableStateOf(settings.sharedGoalActive) }
    var active by remember(settings.sharedGoalActive) { mutableStateOf(settings.sharedGoalActive) }
    var title by remember(settings.sharedGoalTitle) { mutableStateOf(settings.sharedGoalTitle) }
    var targetText by remember(settings.sharedGoalTargetPence) {
        val defaultVal = if (settings.sharedGoalTargetPence > 0L) settings.sharedGoalTargetPence else 1500L
        mutableStateOf(String.format(Locale.UK, "%.2f", defaultVal / 100.0))
    }
    var showResetConfirm by remember { mutableStateOf(false) }

    val parsedTargetPence = ((targetText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val isLive = FamilyGoalAndAllowanceEngine.isSharedGoalVisible(settings)
    val progress = FamilyGoalAndAllowanceEngine.sharedGoalProgressFraction(settings)
    val goalReached = isLive && settings.sharedGoalSavedPence >= settings.sharedGoalTargetPence
    val contributions = remember(settings.sharedGoalResetEpochMs, children, transactions) {
        FamilyGoalAndAllowanceEngine.computeGoalContributions(settings, children, transactions)
    }
    val titleError = if (active && title.isBlank()) "Enter a name for the family goal" else null
    val targetError = if (active && targetText.isNotBlank() && parsedTargetPence < 100L) {
        "Minimum goal target is ${formatCurrencyPence(100L, currency)}"
    } else null

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("shared_family_goal_settings_card"),
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardWhite,
        border = BorderStroke(1.dp, TidyOutlineSubtle),
        shadowElevation = TidyTokens.CardElevation
    ) {
        Column(
            modifier = Modifier.padding(TidyTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CollapsibleSettingsHeader(
                title = "Shared Family Goal",
                subtitle = if (isLive) {
                    "${formatCurrencyPence(settings.sharedGoalSavedPence, currency)} / ${formatCurrencyPence(settings.sharedGoalTargetPence, currency)} pooled"
                } else {
                    "Kids chip in together for a family reward."
                },
                icon = Icons.Rounded.Groups,
                iconTint = StatusPurpleText,
                iconBg = StatusPurpleContainer,
                expanded = expanded,
                onToggle = { expanded = !expanded },
                testTag = "shared_goal_collapse_header",
                badge = {
                    StatusPill(
                        label = when {
                            goalReached -> "Reached!"
                            isLive -> "${(progress * 100f).roundToInt()}%"
                            active -> "Draft"
                            else -> "Paused"
                        },
                        containerColor = if (goalReached) TidyEmeraldContainer else StatusPurpleContainer,
                        contentColor = if (goalReached) TidyEmeraldOnContainer else StatusPurpleText
                    )
                }
            )

            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) EnterTransition.None else expandVertically() + fadeIn(),
                exit = if (reducedMotion) ExitTransition.None else shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Enable Shared Family Goal",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyTextPrimary
                            )
                            Text(
                                text = if (active) "Visible on kids' Home screen" else "Hidden until turned on",
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextMuted
                            )
                        }
                        TidySwitch(
                            checked = active,
                            onCheckedChange = { active = it },
                            modifier = Modifier.testTag("shared_goal_active_switch")
                        )
                    }

                    // Quick Preset Ideas
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Quick family goal ideas",
                            style = MaterialTheme.typography.labelMedium,
                            color = TidyTextSecondary
                        )
                        TidyChipRow {
                            FamilyGoalAndAllowanceEngine.FAMILY_GOAL_PRESETS.forEach { preset ->
                                val selected = title.equals(preset.title, ignoreCase = true)
                                TidyFilterChip(
                                    selected = selected,
                                    onClick = {
                                        haptics.tick()
                                        title = preset.title
                                        targetText = String.format(Locale.UK, "%.2f", preset.targetPence / 100.0)
                                        active = true
                                    },
                                    label = "${preset.title} (${formatCurrencyPence(preset.targetPence, currency)})"
                                )
                            }
                        }
                    }

                    TidyTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = "Family Goal Name",
                        placeholder = "e.g., Family Movie & Pizza Night",
                        supportingText = titleError?.let { { Text(it) } },
                        isError = titleError != null,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shared_goal_title_input")
                    )

                    TidyTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        label = "Goal Target",
                        prefix = currency,
                        placeholder = "15.00",
                        supportingText = targetError?.let { { Text(it) } },
                        isError = targetError != null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shared_goal_target_input")
                    )

            if (isLive) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (goalReached) TidyEmeraldContainer.copy(alpha = 0.5f) else TidySurfaceSubtle,
                    border = BorderStroke(
                        1.dp,
                        if (goalReached) TidyEmerald.copy(alpha = 0.45f) else TidyOutlineSubtle
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Current Pool: ${formatCurrencyPence(settings.sharedGoalSavedPence, currency)} / ${formatCurrencyPence(settings.sharedGoalTargetPence, currency)}",
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep
                            )
                            StatusPill(
                                label = if (goalReached) "Reached!" else "${(progress * 100f).roundToInt()}%",
                                containerColor = if (goalReached) TidyEmeraldContainer else StatusPurpleContainer,
                                contentColor = if (goalReached) TidyEmeraldOnContainer else StatusPurpleText
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = if (goalReached) TidyEmerald else TidyPrimaryText,
                            trackColor = TidyTrackNeutral,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                        )
                        val activeContributors = contributions.filter { it.contributedPence > 0L }
                        if (activeContributors.isNotEmpty()) {
                            Text(
                                text = activeContributors.joinToString(" · ") {
                                    "${it.childName}: ${formatCurrencyPence(it.contributedPence, currency)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onParentBoost(100L) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("shared_goal_parent_boost_button")
                            ) {
                                Text(
                                    "+ ${formatCurrencyPence(100L, currency)} Boost"
                                )
                            }
                            if (settings.sharedGoalSavedPence > 0L) {
                                OutlinedButton(
                                    onClick = { showResetConfirm = true },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("shared_goal_reset_button")
                                ) {
                                    Icon(Icons.Rounded.Celebration, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Celebrate & Reset")
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    haptics.confirm()
                    onSaveGoal(title.trim(), parsedTargetPence, active)
                },
                enabled = !active || (title.trim().isNotEmpty() && parsedTargetPence >= 100L),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("save_family_goal_button")
            ) {
                Text(if (active) "Save Shared Family Goal" else "Save (Paused)")
            }
                }
            }
        }
    }

    if (showResetConfirm) {
        TidySheetDialog(
            onDismissRequest = { showResetConfirm = false },
            icon = { Icon(Icons.Rounded.Celebration, contentDescription = null, tint = TidyEmerald) },
            title = {
                Text(
                    "Celebrate & Reset Pool?",
                    modifier = Modifier.semantics { heading() }
                )
            },
            text = {
                Text(
                    "Mark \"${settings.sharedGoalTitle}\" (${formatCurrencyPence(settings.sharedGoalSavedPence, currency)} pooled) as redeemed and reset the pool to ${formatCurrencyPence(0L, currency)}? Historical transactions stay in the ledger."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.confirm()
                        onCelebrateAndReset(true)
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Reset & Start Again") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        haptics.tick()
                        onCelebrateAndReset(false)
                        showResetConfirm = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Archive Goal") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AllowancePackSettingsCard(
    settings: FamilySettings,
    children: List<ChildProfile>,
    onSaveAllowance: (enabled: Boolean, weeklyPence: Long, requiresStandards: Boolean, streakBonusPence: Long) -> Unit,
    onDistributeNow: () -> Unit,
    modifier: Modifier = Modifier,
    onSaveAutoPayday: ((enabled: Boolean, dayOfWeek: Int, hour: Int) -> Unit)? = null,
    onSetChildCustomAllowance: ((child: ChildProfile, customPenceOrInherit: Long) -> Unit)? = null,
    initialExpanded: Boolean = true
) {
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    val focusManager = LocalFocusManager.current
    val currency = settings.currencySymbol
    val currentWeekKey = remember { RolloverCalculator.formatIsoWeekKey() }
    var expanded by remember { mutableStateOf(initialExpanded) }
    var enabled by remember(settings.allowanceEnabled) { mutableStateOf(settings.allowanceEnabled) }
    var amountText by remember(settings.weeklyAllowancePence) {
        val defaultPence = if (settings.weeklyAllowancePence > 0L) settings.weeklyAllowancePence else 500L
        mutableStateOf(String.format(Locale.UK, "%.2f", defaultPence / 100.0))
    }
    var requiresStandards by remember(settings.allowanceRequiresStandards) {
        mutableStateOf(settings.allowanceRequiresStandards)
    }
    var streakBonusPence by remember(settings.streakBonusPence) {
        mutableLongStateOf(settings.streakBonusPence)
    }
    var autoPaydayEnabled by remember(settings.autoPaydayEnabled) { mutableStateOf(settings.autoPaydayEnabled) }
    var autoPaydayDay by remember(settings.autoPaydayDayOfWeek) { mutableStateOf(settings.autoPaydayDayOfWeek.coerceIn(1, 7)) }
    var autoPaydayHour by remember(settings.autoPaydayHour) { mutableStateOf(settings.autoPaydayHour.coerceIn(0, 23)) }
    var editingOverrideChild by remember { mutableStateOf<ChildProfile?>(null) }
    var overrideAmountDraft by remember { mutableStateOf("") }

    val parsedWeeklyPence = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val amountError = if (enabled && amountText.isNotBlank() && parsedWeeklyPence < 50L) {
        "Minimum weekly allowance is ${formatCurrencyPence(50L, currency)}"
    } else null
    val previewSettings = remember(settings, enabled, parsedWeeklyPence, requiresStandards, streakBonusPence) {
        settings.copy(
            allowanceEnabled = enabled,
            weeklyAllowancePence = parsedWeeklyPence,
            allowanceRequiresStandards = requiresStandards,
            streakBonusPence = streakBonusPence
        )
    }
    val previewDecisions = remember(previewSettings, children) {
        FamilyGoalAndAllowanceEngine.computeWeeklyAllowanceDecisions(previewSettings, children)
    }
    val qualifiedCount = previewDecisions.count { it.qualified }
    val alreadyPaidThisWeek = settings.lastAllowanceWeekKey == currentWeekKey

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("allowance_pack_settings_card"),
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardWhite,
        border = BorderStroke(1.dp, TidyOutlineSubtle),
        shadowElevation = TidyTokens.CardElevation
    ) {
        Column(
            modifier = Modifier.padding(TidyTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CollapsibleSettingsHeader(
                title = "Automatic Weekly Allowance",
                subtitle = if (enabled && parsedWeeklyPence > 0L) {
                    "${formatCurrencyPence(parsedWeeklyPence, currency)}/wk · $qualifiedCount/${children.size} ready"
                } else {
                    "Auto-pays on your scheduled payday respecting Spend / Save / Give splits."
                },
                icon = Icons.Rounded.AutoAwesome,
                iconTint = TidyEmeraldOnContainer,
                iconBg = TidyEmeraldContainer,
                expanded = expanded,
                onToggle = { expanded = !expanded },
                testTag = "allowance_pack_collapse_header",
                badge = {
                    StatusPill(
                        label = if (enabled) "On" else "Paused",
                        containerColor = if (enabled) TidyEmeraldContainer else TidySurfaceSubtle,
                        contentColor = if (enabled) TidyEmeraldOnContainer else TidyTextMuted
                    )
                }
            )

            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) EnterTransition.None else expandVertically() + fadeIn(),
                exit = if (reducedMotion) ExitTransition.None else shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Enable Weekly Allowance",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyTextPrimary
                            )
                            Text(
                                text = if (enabled) "Auto-pays on your scheduled payday" else "Paused until turned on",
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextMuted
                            )
                        }
                        TidySwitch(
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                            modifier = Modifier.testTag("allowance_enabled_switch")
                        )
                    }

                    // Preset Allowance Packs
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Quick Allowance Packs",
                            style = MaterialTheme.typography.labelMedium,
                            color = TidyTextSecondary
                        )
                        TidyChipRow {
                            FamilyGoalAndAllowanceEngine.ALLOWANCE_PACK_PRESETS.forEach { pack ->
                                val selected = parsedWeeklyPence == pack.weeklyAllowancePence &&
                                    streakBonusPence == pack.streakBonusPence
                                TidyFilterChip(
                                    selected = selected,
                                    onClick = {
                                        haptics.tick()
                                        amountText = String.format(Locale.UK, "%.2f", pack.weeklyAllowancePence / 100.0)
                                        streakBonusPence = pack.streakBonusPence
                                        enabled = true
                                    },
                                    label = "${pack.label} · ${formatCurrencyPence(pack.weeklyAllowancePence, currency)}/wk",
                                    modifier = Modifier.testTag("allowance_preset_${pack.id}")
                                )
                            }
                        }
                    }

                    TidyTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = "Weekly Base Allowance",
                        prefix = currency,
                        placeholder = "5.00",
                        supportingText = amountError?.let { { Text(it) } },
                        isError = amountError != null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("allowance_amount_input")
                    )

            // Standards Gate Toggle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidySurfaceSubtle,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Require Daily Standards (${settings.standardsUnlockDays}d/wk)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = TidyTextPrimary
                        )
                        Text(
                            text = if (requiresStandards) {
                                "Only pays children who hit ${settings.standardsUnlockDays} habit days."
                            } else {
                                "Pays every child automatically each week."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextMuted
                        )
                    }
                    TidySwitch(
                        checked = requiresStandards,
                        onCheckedChange = { requiresStandards = it },
                        modifier = Modifier.testTag("allowance_standards_gate_switch")
                    )
                }
            }

            // Perfect-Week Streak Bonus Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "7-Day Perfect-Week Streak Bonus",
                    style = MaterialTheme.typography.labelMedium,
                    color = TidyTextSecondary
                )
                TidyChipRow {
                    FamilyGoalAndAllowanceEngine.STREAK_BONUS_OPTIONS_PENCE.forEach { bonus ->
                        TidyFilterChip(
                            selected = streakBonusPence == bonus,
                            onClick = {
                                haptics.tick()
                                streakBonusPence = bonus
                            },
                            label = if (bonus == 0L) "Off" else "+${formatCurrencyPence(bonus, currency)}"
                        )
                    }
                }
            }

            // Per-Child Custom Weekly Allowance Overrides
            if (children.isNotEmpty() && onSetChildCustomAllowance != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = TidySurfaceSubtle,
                    border = BorderStroke(1.dp, TidyOutlineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("per_child_allowance_section")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Per-Child Weekly Base Rates",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TidyNavyDeep
                        )
                        Text(
                            text = "Give older or younger children their own weekly base rate, or inherit the household default.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextMuted
                        )
                        HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.6f))
                        children.forEach { child ->
                            val hasCustom = child.customWeeklyAllowancePence >= 0L
                            val effectivePence = child.effectiveWeeklyAllowancePence(parsedWeeklyPence)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("child_allowance_row_${child.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = child.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TidyTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (hasCustom) {
                                            "Custom rate · ${formatCurrencyPence(effectivePence, currency)}/wk"
                                        } else {
                                            "Inherits default · ${formatCurrencyPence(effectivePence, currency)}/wk"
                                        },
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        color = if (hasCustom) TidyPrimaryText else TidyTextMuted
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptics.tick()
                                        editingOverrideChild = child
                                        overrideAmountDraft = String.format(
                                            Locale.UK,
                                            "%.2f",
                                            effectivePence / 100.0
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("edit_child_allowance_${child.id}")
                                ) {
                                    Text(if (hasCustom) "Edit" else "Customise", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Live Eligibility Preview for Children
            if (children.isNotEmpty() && (parsedWeeklyPence > 0L || children.any { it.customWeeklyAllowancePence > 0L })) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = TidySurfaceSubtle,
                    border = BorderStroke(1.dp, TidyOutlineSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Current Week Eligibility",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep
                            )
                            Text(
                                text = "$qualifiedCount/${children.size} ready",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (qualifiedCount > 0) TidyEmeraldOnContainer else TidyTextMuted
                            )
                        }
                        HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.6f))
                        previewDecisions.forEach { d ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (d.qualified) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = if (d.qualified) TidyEmerald else TidyTextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${d.childName} · ${d.reason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TidyTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (d.qualified) formatCurrencyPence(d.totalPence, currency) else "—",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = if (d.qualified) TidyEmeraldOnContainer else TidyTextMuted
                                )
                            }
                        }
                    }
                }
            }

            // Opt-in Scheduled Auto-Payday (defaults to OFF)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidySurfaceSubtle,
                border = BorderStroke(1.dp, TidyOutlineSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auto_payday_settings_section")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Scheduled Auto-Payday (Opt-In)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyTextPrimary
                            )
                            Text(
                                text = if (autoPaydayEnabled) {
                                    "Runs ${com.example.data.AutoPaydayScheduleHelper.formatSchedule(autoPaydayDay, autoPaydayHour)} · 1-tap Undo in Inbox"
                                } else {
                                    "Off by default — turn on to settle weekly allowance on a schedule."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextMuted
                            )
                        }
                        TidySwitch(
                            checked = autoPaydayEnabled,
                            onCheckedChange = { next ->
                                haptics.tick()
                                autoPaydayEnabled = next
                                onSaveAutoPayday?.invoke(next, autoPaydayDay, autoPaydayHour)
                            },
                            modifier = Modifier.testTag("auto_payday_toggle_switch")
                        )
                    }

                    if (autoPaydayEnabled) {
                        Text(
                            text = "Payday Day",
                            style = MaterialTheme.typography.labelMedium,
                            color = TidyTextSecondary
                        )
                        TidyChipRow {
                            com.example.data.AutoPaydayScheduleHelper.DAY_SHORT_NAMES.forEachIndexed { idx, label ->
                                val dayNum = idx + 1
                                TidyFilterChip(
                                    selected = autoPaydayDay == dayNum,
                                    onClick = {
                                        haptics.tick()
                                        autoPaydayDay = dayNum
                                        onSaveAutoPayday?.invoke(true, dayNum, autoPaydayHour)
                                    },
                                    label = label,
                                    modifier = Modifier.testTag("auto_payday_day_$dayNum")
                                )
                            }
                        }

                        Text(
                            text = "Time of Day",
                            style = MaterialTheme.typography.labelMedium,
                            color = TidyTextSecondary
                        )
                        TidyChipRow {
                            listOf(7, 8, 9, 10, 12, 18).forEach { hr ->
                                val hrLabel = "${hr.toString().padStart(2, '0')}:00"
                                TidyFilterChip(
                                    selected = autoPaydayHour == hr,
                                    onClick = {
                                        haptics.tick()
                                        autoPaydayHour = hr
                                        onSaveAutoPayday?.invoke(true, autoPaydayDay, hr)
                                    },
                                    label = hrLabel,
                                    modifier = Modifier.testTag("auto_payday_hour_$hr")
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    haptics.confirm()
                    onSaveAllowance(enabled, parsedWeeklyPence, requiresStandards, streakBonusPence)
                    onSaveAutoPayday?.invoke(autoPaydayEnabled, autoPaydayDay, autoPaydayHour)
                },
                enabled = !enabled || parsedWeeklyPence >= 50L,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("save_allowance_pack_button")
            ) {
                Text(if (enabled) "Save Weekly Allowance Pack" else "Save (Paused)")
            }

            if (settings.allowanceEnabled && (settings.weeklyAllowancePence > 0L || children.any { it.customWeeklyAllowancePence > 0L })) {
                OutlinedButton(
                    onClick = {
                        haptics.confirm()
                        onDistributeNow()
                    },
                    enabled = qualifiedCount > 0,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("distribute_allowance_now_button")
                ) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (alreadyPaidThisWeek) {
                            "Distribute Bonus Allowance Run Now"
                        } else {
                            "Distribute This Week's Allowance Now"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
                }
            }
        }
    }

    val targetChild = editingOverrideChild
    if (targetChild != null && onSetChildCustomAllowance != null) {
        val parsedOverride = ((overrideAmountDraft.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
        TidySheetDialog(
            onDismissRequest = { editingOverrideChild = null },
            title = {
                Text(
                    text = "${targetChild.name}'s Weekly Allowance",
                    modifier = Modifier.semantics { heading() }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Set an age-appropriate weekly base rate for ${targetChild.name}, or reset to inherit the household default (${formatCurrencyPence(parsedWeeklyPence, currency)}/wk).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                    TidyChipRow {
                        listOf(200L, 500L, 750L, 1000L).forEach { preset ->
                            TidyFilterChip(
                                label = formatCurrencyPence(preset, currency),
                                selected = parsedOverride == preset,
                                onClick = {
                                    haptics.tick()
                                    overrideAmountDraft = String.format(Locale.UK, "%.2f", preset / 100.0)
                                },
                                modifier = Modifier.testTag("custom_allowance_preset_$preset")
                            )
                        }
                    }
                    TidyTextField(
                        value = overrideAmountDraft,
                        onValueChange = { overrideAmountDraft = it },
                        label = "Weekly Base Rate",
                        prefix = currency,
                        placeholder = "5.00",
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_allowance_amount_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.confirm()
                        onSetChildCustomAllowance(targetChild, parsedOverride)
                        editingOverrideChild = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("save_custom_allowance_button")
                ) {
                    Text("Save Rate")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        haptics.tick()
                        onSetChildCustomAllowance(targetChild, -1L)
                        editingOverrideChild = null
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reset_custom_allowance_button")
                ) {
                    Text("Use Default")
                }
            }
        )
    }
}
