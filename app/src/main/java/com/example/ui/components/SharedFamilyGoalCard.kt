package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChildProfile
import com.example.data.FamilyGoalAndAllowanceEngine
import com.example.data.FamilySettings
import com.example.data.TidyPayEconomics
import com.example.data.WalletTransaction
import com.example.data.formatCurrencyPence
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
import com.example.ui.theme.TidyPillNeutral
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTrackNeutral
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import com.example.ui.theme.TidyPrimaryText

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SharedFamilyGoalCard(
    settings: FamilySettings,
    activeChild: ChildProfile,
    children: List<ChildProfile>,
    transactions: List<WalletTransaction>,
    canEdit: Boolean,
    onContribute: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!FamilyGoalAndAllowanceEngine.isSharedGoalVisible(settings)) return

    val currency = settings.currencySymbol
    val ageUi = remember(activeChild.ageModeEnum) { AgeModePresentation.forMode(activeChild.ageModeEnum) }
    val progress = FamilyGoalAndAllowanceEngine.sharedGoalProgressFraction(settings)
    val reducedMotion = rememberReducedMotion()
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "shared_goal_progress"
    )
    val goalReached = settings.sharedGoalSavedPence >= settings.sharedGoalTargetPence
    val remainingPence = (settings.sharedGoalTargetPence - settings.sharedGoalSavedPence).coerceAtLeast(0L)
    val contributions = remember(settings.sharedGoalResetEpochMs, children, transactions) {
        FamilyGoalAndAllowanceEngine.computeGoalContributions(settings, children, transactions)
    }
    val haptics = rememberTidyHaptics()
    var showCustomDialog by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardWhite,
        shadowElevation = TidyTokens.CardElevation,
        border = if (goalReached) BorderStroke(1.5.dp, TidyEmerald.copy(alpha = 0.45f)) else null,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("shared_goal_card")
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (goalReached) TidyEmeraldContainer else StatusPurpleContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (goalReached) Icons.Rounded.Celebration else Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = if (goalReached) TidyEmeraldOnContainer else StatusPurpleText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = ageUi.sharedGoalHeading,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (goalReached) TidyEmeraldOnContainer else StatusPurpleText
                        )
                        Text(
                            text = settings.sharedGoalTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TidyNavyDeep,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(
                    label = if (goalReached) "Goal Reached!" else "${(progress * 100f).roundToInt()}% pooled",
                    containerColor = if (goalReached) TidyEmeraldContainer else StatusPurpleContainer,
                    contentColor = if (goalReached) TidyEmeraldOnContainer else StatusPurpleText
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.Bottom
            ) {
                AnimatedBalanceText(
                    amountPence = settings.sharedGoalSavedPence,
                    currencySymbol = currency,
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (goalReached) TidyEmeraldOnContainer else TidyNavyDeep
                )
                Text(
                    text = if (goalReached) {
                        "Target ${formatCurrencyPence(settings.sharedGoalTargetPence, currency)} hit!"
                    } else {
                        "${formatCurrencyPence(remainingPence, currency)} left to ${formatCurrencyPence(settings.sharedGoalTargetPence, currency)}"
                    },
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = TidyTextSecondary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                color = if (goalReached) TidyEmerald else TidyPrimaryText,
                trackColor = TidyTrackNeutral,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
            )

            // Per-child contributor breakdown pills
            if (contributions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                val contributorsScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tidyHorizontalEdgeFade(
                            showStartFade = contributorsScroll.canScrollBackward,
                            showEndFade = contributorsScroll.canScrollForward
                        )
                        .horizontalScroll(contributorsScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    contributions.forEach { entry ->
                        Surface(
                            shape = CircleShape,
                            color = if (entry.contributedPence > 0L) TidyPillNeutral else TidyCardWhite,
                            border = BorderStroke(1.dp, TidyOutlineSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 6.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(parseAvatarColor(entry.avatarColorHex)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = entry.displayInitial,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Text(
                                    text = "${entry.childName}: ${formatCurrencyPence(entry.contributedPence, currency)}",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    fontWeight = if (entry.contributedPence > 0L) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (entry.contributedPence > 0L) TidyTextPrimary else TidyTextMuted
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Chip-In Controls
            val pts50 = TidyPayEconomics.penceToPoints(50L, settings.pointsPerPound)
            val pts100 = TidyPayEconomics.penceToPoints(100L, settings.pointsPerPound)
            val ptsMinCustom = TidyPayEconomics.penceToPoints(10L, settings.pointsPerPound)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        haptics.confirm()
                        onContribute(50L)
                    },
                    enabled = canEdit && activeChild.balancePence >= 50L && activeChild.pointsBalance >= pts50,
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("shared_goal_contribute_50")
                ) {
                    Text(
                        "+ ${formatCurrencyPence(50L, currency)}",
                        style = MaterialTheme.typography.labelLarge.tabular()
                    )
                }

                Button(
                    onClick = {
                        haptics.confirm()
                        onContribute(100L)
                    },
                    enabled = canEdit && activeChild.balancePence >= 100L && activeChild.pointsBalance >= pts100,
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("shared_goal_contribute_100")
                ) {
                    Text(
                        "+ ${formatCurrencyPence(100L, currency)}",
                        style = MaterialTheme.typography.labelLarge.tabular()
                    )
                }

                OutlinedButton(
                    onClick = {
                        haptics.tick()
                        showCustomDialog = true
                    },
                    enabled = canEdit && activeChild.balancePence >= 10L && activeChild.pointsBalance >= ptsMinCustom,
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("shared_goal_contribute_custom")
                ) {
                    Text("Custom")
                }
            }

            val hasCashForCustom = activeChild.balancePence >= 10L
            val hasCashFor50 = activeChild.balancePence >= 50L
            val hasCashFor100 = activeChild.balancePence >= 100L
            val pointsShortHint = when {
                hasCashForCustom && activeChild.pointsBalance < ptsMinCustom ->
                    "Needs at least $ptsMinCustom pts to chip in (${activeChild.pointsBalance} pts available). Bonus vault cash doesn't mint points."
                hasCashFor50 && activeChild.pointsBalance < pts50 ->
                    "+${formatCurrencyPence(50L, currency)} requires $pts50 pts (${activeChild.pointsBalance} pts available). Tap Custom for smaller chip-ins."
                hasCashFor100 && activeChild.pointsBalance < pts100 ->
                    "+${formatCurrencyPence(100L, currency)} requires $pts100 pts (${activeChild.pointsBalance} pts available)."
                else -> null
            }
            if (pointsShortHint != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = pointsShortHint,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = StatusAmberText,
                    modifier = Modifier.testTag("shared_goal_points_short_hint")
                )
            }
        }
    }

    if (showCustomDialog) {
        CustomSharedGoalContributionDialog(
            goalTitle = settings.sharedGoalTitle,
            childName = activeChild.name,
            maxBalancePence = activeChild.balancePence,
            maxPointsBalance = activeChild.pointsBalance,
            pointsPerPound = settings.pointsPerPound,
            currencySymbol = currency,
            onDismiss = { showCustomDialog = false },
            onConfirm = { amountPence ->
                onContribute(amountPence)
                showCustomDialog = false
            }
        )
    }
}

@Composable
fun CompactSharedFamilyGoalBanner(
    settings: FamilySettings,
    ageUi: AgeModePresentation,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!FamilyGoalAndAllowanceEngine.isSharedGoalVisible(settings)) return

    val currency = settings.currencySymbol
    val progress = FamilyGoalAndAllowanceEngine.sharedGoalProgressFraction(settings)
    val goalReached = settings.sharedGoalSavedPence >= settings.sharedGoalTargetPence
    val haptics = rememberTidyHaptics()
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(TidyTokens.SubCardRadius),
        color = TidyCardWhite,
        shadowElevation = TidyTokens.CardElevation,
        border = BorderStroke(1.dp, if (goalReached) TidyEmerald.copy(alpha = 0.4f) else TidyOutlineSubtle),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .tidyPressScale(interactionSource)
            .clip(RoundedCornerShape(TidyTokens.SubCardRadius))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button
            ) {
                haptics.tick()
                onClick()
            }
            .testTag("home_shared_goal_banner")
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (goalReached) TidyEmeraldContainer else StatusPurpleContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (goalReached) Icons.Rounded.Celebration else Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = if (goalReached) TidyEmeraldOnContainer else StatusPurpleText,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ageUi.sharedGoalHeading,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (goalReached) TidyEmeraldOnContainer else StatusPurpleText
                    )
                    Text(
                        text = settings.sharedGoalTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${formatCurrencyPence(settings.sharedGoalSavedPence, currency)} / ${formatCurrencyPence(settings.sharedGoalTargetPence, currency)}",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = TidyNavyDeep,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open shared family goal",
                    tint = TidyTextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = if (goalReached) TidyEmerald else TidyPrimaryText,
                trackColor = TidyTrackNeutral,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun CustomSharedGoalContributionDialog(
    goalTitle: String,
    childName: String,
    maxBalancePence: Long,
    maxPointsBalance: Long,
    pointsPerPound: Long,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val haptics = rememberTidyHaptics()
    var amountText by remember { mutableStateOf("2.00") }
    val amountPence = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
    val requiredPoints = TidyPayEconomics.penceToPoints(amountPence.coerceAtLeast(0L), pointsPerPound)
    val hasEnoughPoints = maxPointsBalance >= requiredPoints
    val valid = amountPence in 10L..maxBalancePence && hasEnoughPoints
    val errorHint = when {
        amountText.isNotBlank() && amountText.toDoubleOrNull() == null -> "Enter a valid number"
        amountPence < 10L && amountText.isNotBlank() -> "Minimum contribution is ${formatCurrencyPence(10L, currencySymbol)}"
        amountPence > maxBalancePence -> "Exceeds ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE_LOWER} (${formatCurrencyPence(maxBalancePence, currencySymbol)})"
        !hasEnoughPoints -> "Needs $requiredPoints pts (you have $maxPointsBalance pts)"
        else -> null
    }

    TidySheetDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Chip In to \"$goalTitle\"",
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "$childName's ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE_LOWER}: ${formatCurrencyPence(maxBalancePence, currencySymbol)} · $maxPointsBalance pts",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = TidyTextSecondary
                )
                TidyTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = "Contribution Amount",
                    prefix = currencySymbol,
                    placeholder = "2.00",
                    isError = errorHint != null,
                    supportingText = errorHint?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (valid) {
                                haptics.confirm()
                                onConfirm(amountPence)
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
                    onConfirm(amountPence)
                },
                enabled = valid,
                shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                contentPadding = TidyTokens.ButtonPadding,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_custom_shared_goal_button")
            ) {
                Text("Chip In")
            }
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
