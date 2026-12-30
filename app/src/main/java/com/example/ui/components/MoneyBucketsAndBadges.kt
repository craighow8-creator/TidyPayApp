package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BadgeEvaluator
import com.example.data.BadgeTone
import com.example.data.BucketSplitCalculator
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.FamilySettings
import com.example.data.TidyBadge
import com.example.data.WalletTransaction
import com.example.data.formatCurrencyPence
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.FinancialLockedContainer
import com.example.ui.theme.FinancialLockedText
import com.example.ui.theme.FinancialSpendableContainer
import com.example.ui.theme.FinancialSpendableText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyCardTranslucent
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
import com.example.ui.theme.TidyTintBorder
import com.example.ui.theme.TidyTrackNeutral
import kotlinx.coroutines.delay
import com.example.ui.theme.TidyPrimaryText

/**
 * Spend / Save / Give 3-Bucket overview card with weekly vault interest preview,
 * optional parent match indicator, and Give Jar donation action.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BucketsOverviewCard(
    child: ChildProfile,
    settings: FamilySettings,
    onDonateFromGiveJar: (causeLabel: String, amountPence: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDonateDialog by remember { mutableStateOf(false) }
    val ageUi = remember(child.ageModeEnum) { AgeModePresentation.forMode(child.ageModeEnum) }
    val sym = settings.currencySymbol
    val projectedInterest = BucketSplitCalculator.computeWeeklyInterestPence(
        vaultBalancePence = child.savedGoalPence,
        interestRateBps = settings.savingsInterestRateBps
    )
    val splitActive = settings.saveSplitPct > 0 || settings.giveSplitPct > 0

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("buckets_overview_card"),
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardTranslucent,
        border = BorderStroke(1.dp, TidyTintBorder),
        shadowElevation = TidyTokens.CardElevation
    ) {
        Column(
            modifier = Modifier.padding(TidyTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Component 1: Concise Header
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = ageUi.bucketsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TidyNavyDeep,
                    modifier = Modifier
                        .semantics { heading() }
                        .testTag("buckets_card_title")
                )
                Text(
                    text = when {
                        !ageUi.showSplitPercentBadges ->
                            "Spend, Save & Share jars"
                        splitActive ->
                            "Auto-split · ${settings.spendSplitPct}% Spend · ${settings.saveSplitPct}% Save · ${settings.giveSplitPct}% Give"
                        else ->
                            "100% goes to ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextMuted
                )
            }

            // Component 2: Compact Tabular Jar Rows (Semantic Spendable / Locked / Give)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(TidyTokens.SubCardRadius))
                    .background(TidySurfaceSubtle)
            ) {
                BucketTabularRow(
                    title = ageUi.spendBucketLabel,
                    subtitle = "Ready to spend",
                    amountText = formatCurrencyPence(child.balancePence, sym),
                    accent = FinancialSpendableText,
                    container = FinancialSpendableContainer,
                    icon = Icons.Rounded.AccountBalanceWallet,
                    testTag = "bucket_spend_tile"
                )
                TidyTabularDivider(modifier = Modifier.padding(horizontal = 12.dp))
                BucketTabularRow(
                    title = ageUi.saveBucketLabel,
                    subtitle = when {
                        settings.savingsInterestRateBps > 0 && ageUi.showExactYieldRates -> {
                            val rate = BucketSplitCalculator.formatInterestRatePercent(settings.savingsInterestRateBps)
                            if (projectedInterest > 0L) "$rate/wk · +${formatCurrencyPence(projectedInterest, sym)}" else "$rate/wk interest"
                        }
                        settings.parentMatchPercent > 0 && ageUi.showExactYieldRates -> "Parent match +${settings.parentMatchPercent}%"
                        settings.savingsInterestRateBps > 0 || settings.parentMatchPercent > 0 -> "Bonus coins grow here"
                        else -> "Locked for goals"
                    },
                    amountText = formatCurrencyPence(child.savedGoalPence, sym),
                    accent = FinancialLockedText,
                    container = FinancialLockedContainer,
                    icon = Icons.Rounded.Savings,
                    testTag = "bucket_save_tile"
                )
                TidyTabularDivider(modifier = Modifier.padding(horizontal = 12.dp))
                BucketTabularRow(
                    title = ageUi.giveBucketLabel,
                    subtitle = if (child.totalInterestEarnedPence > 0L && ageUi.showExactYieldRates) {
                        "Interest earned: ${formatCurrencyPence(child.totalInterestEarnedPence, sym)}"
                    } else {
                        "Charity & sharing"
                    },
                    amountText = formatCurrencyPence(child.giveBalancePence, sym),
                    accent = StatusAmberText,
                    container = StatusAmberContainer,
                    icon = Icons.Rounded.VolunteerActivism,
                    testTag = "bucket_give_tile"
                )
            }

            // Component 3 (optional): Give Jar Action
            if (child.giveBalancePence > 0L) {
                OutlinedButton(
                    onClick = { showDonateDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("log_give_donation_button"),
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    border = BorderStroke(1.dp, StatusAmberText.copy(alpha = 0.45f)),
                    contentPadding = TidyTokens.ButtonPadding
                ) {
                    Icon(
                        Icons.Rounded.VolunteerActivism,
                        contentDescription = null,
                        tint = StatusAmberText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Donate from Give Jar",
                        fontWeight = FontWeight.SemiBold,
                        color = StatusAmberText
                    )
                }
            }
        }
    }

    if (showDonateDialog) {
        GiveJarDonateDialog(
            maxPence = child.giveBalancePence,
            currencySymbol = sym,
            onDismiss = { showDonateDialog = false },
            onConfirm = { cause, amount ->
                showDonateDialog = false
                onDonateFromGiveJar(cause, amount)
            }
        )
    }
}

@Composable
private fun BucketTabularRow(
    title: String,
    subtitle: String,
    amountText: String,
    accent: Color,
    container: Color,
    icon: ImageVector,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(container),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = TidyTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TidyTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = amountText,
            style = MaterialTheme.typography.titleMedium.tabular(),
            fontWeight = FontWeight.ExtraBold,
            color = accent,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun GiveJarDonateDialog(
    maxPence: Long,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (cause: String, amountPence: Long) -> Unit
) {
    val haptics = rememberTidyHaptics()
    val focusManager = LocalFocusManager.current
    var cause by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf(String.format(java.util.Locale.UK, "%.2f", maxPence / 100.0)) }
    val parsedPence = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceAtLeast(0L)
    val valid = parsedPence in 1L..maxPence
    val errorHint = when {
        amountText.isNotBlank() && amountText.toDoubleOrNull() == null -> "Enter a valid number"
        parsedPence <= 0L && amountText.isNotBlank() -> "Enter an amount above ${formatCurrencyPence(0L, currencySymbol)}"
        parsedPence > maxPence -> "Exceeds Give Jar balance (${formatCurrencyPence(maxPence, currencySymbol)})"
        else -> null
    }

    TidySheetDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Share from Give Jar",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Available: ${formatCurrencyPence(maxPence, currencySymbol)}. Record a charity gift, school fundraiser, or family kindness donation.",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = TidyTextSecondary
                )
                OutlinedTextField(
                    value = cause,
                    onValueChange = { cause = it },
                    label = { Text("Cause or charity") },
                    placeholder = { Text("Animal shelter, food bank...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("give_cause_input")
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($currencySymbol)") },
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
                                onConfirm(cause.ifBlank { "Community Donation" }, parsedPence)
                            } else {
                                haptics.error()
                            }
                        }
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("give_amount_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.confirm()
                    onConfirm(cause.ifBlank { "Community Donation" }, parsedPence)
                },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_give_donation_button")
            ) {
                Text("Record Gift")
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

/**
 * Deterministic milestone badges shelf rendered from real persisted child stats & ledger history.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MilestoneBadgesShelf(
    child: ChildProfile,
    effectiveStreakDays: Long,
    transactions: List<WalletTransaction>,
    modifier: Modifier = Modifier,
    currencySymbol: String = "£"
) {
    val badges = remember(currencySymbol) { BadgeEvaluator.badgesForCurrency(currencySymbol) }
    val earnedIds = remember(child, effectiveStreakDays, transactions) {
        BadgeEvaluator.evaluateEarnedBadgeIds(child, effectiveStreakDays, transactions).toSet()
    }
    var selectedBadge by remember { mutableStateOf<TidyBadge?>(null) }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("milestone_badges_shelf"),
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardTranslucent,
        border = BorderStroke(1.dp, TidyTintBorder),
        shadowElevation = TidyTokens.CardElevation
    ) {
        Column(
            modifier = Modifier.padding(TidyTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = StatusAmberText,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Milestone Badges",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep,
                        modifier = Modifier.semantics { heading() }
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusPurpleContainer
                ) {
                    Text(
                        text = "${earnedIds.size}/${badges.size}",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = StatusPurpleText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                badges.forEach { badge ->
                    val unlocked = badge.id in earnedIds
                    BadgeChip(
                        badge = badge,
                        unlocked = unlocked,
                        onClick = {
                            selectedBadge = if (selectedBadge?.id == badge.id) null else badge
                        }
                    )
                }
            }
            selectedBadge?.let { badge ->
                val isEarned = badge.id in earnedIds
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TidySurfaceSubtle,
                    border = BorderStroke(1.dp, TidyOutlineSubtle),
                    modifier = Modifier.fillMaxWidth().testTag("badge_detail_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${badge.title} · ${if (isEarned) "Earned" else "Locked"}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isEarned) TidyEmeraldOnContainer else TidyNavyDeep
                        )
                        Text(
                            text = badge.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeChip(
    badge: TidyBadge,
    unlocked: Boolean,
    onClick: (() -> Unit)? = null
) {
    val (bg, fg, icon) = if (unlocked) {
        when (badge.tone) {
            BadgeTone.INDIGO -> Triple(StatusPurpleContainer, StatusPurpleText, Icons.Rounded.AutoAwesome)
            BadgeTone.EMERALD -> Triple(TidyEmeraldContainer, TidyEmeraldOnContainer, Icons.Rounded.Savings)
            BadgeTone.AMBER -> Triple(StatusAmberContainer, StatusAmberText, Icons.Rounded.Star)
            BadgeTone.TEAL -> Triple(StatusSkyContainer, StatusSkyText, Icons.Rounded.VolunteerActivism)
            BadgeTone.CORAL -> Triple(StatusCoralContainer, StatusCoralText, Icons.Rounded.LocalFireDepartment)
        }
    } else {
        Triple(TidySurfaceSubtle, TidyTextMuted, Icons.Rounded.Lock)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(
            width = 1.dp,
            color = if (unlocked) fg.copy(alpha = 0.25f) else TidyOutlineSubtle
        ),
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = Modifier.testTag("badge_chip_${badge.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = if (unlocked) "${badge.title} earned" else "${badge.title} locked",
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = badge.title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (unlocked) FontWeight.Bold else FontWeight.Medium,
                color = fg
            )
        }
    }
}

/**
 * Compact horizontal badge pill strip for the Home Dashboard.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompactEarnedBadgesRow(
    child: ChildProfile,
    effectiveStreakDays: Long,
    transactions: List<WalletTransaction>,
    modifier: Modifier = Modifier,
    currencySymbol: String = "£"
) {
    val earned = remember(child, effectiveStreakDays, transactions, currencySymbol) {
        val ids = BadgeEvaluator.evaluateEarnedBadgeIds(child, effectiveStreakDays, transactions).toSet()
        BadgeEvaluator.badgesForCurrency(currencySymbol).filter { it.id in ids }
    }
    if (earned.isEmpty()) return

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        earned.take(4).forEach { badge ->
            BadgeChip(badge = badge, unlocked = true)
        }
    }
}

/**
 * Built-in persistent Chore Focus Timer backed by epoch timestamps so it survives
 * navigation, backgrounding, and rotation without losing elapsed progress.
 */
@Composable
fun ChoreFocusTimerPanel(
    chore: ChoreJob,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    headline: String = "Focus Timer"
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(chore.isTimerRunning, chore.timerStartedEpochMs) {
        nowMs = System.currentTimeMillis()
        while (chore.isTimerRunning) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val totalSeconds = chore.totalTimerDurationSeconds().coerceAtLeast(1L)
    val remainingSeconds = chore.effectiveTimerRemainingSeconds(nowMs)
    val finished = remainingSeconds == 0L && (chore.isTimerRunning || chore.timerRemainingSeconds == 0L)
    val progressTarget = (1f - (remainingSeconds.toFloat() / totalSeconds.toFloat())).coerceIn(0f, 1f)
    val progress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = spring(stiffness = 280f),
        label = "chore_timer_progress"
    )
    val tint by animateColorAsState(
        targetValue = when {
            finished -> TidyEmerald
            chore.isTimerRunning -> TidyPrimaryText
            else -> TidyTextSecondary
        },
        label = "chore_timer_tint"
    )

    val mins = remainingSeconds / 60L
    val secs = remainingSeconds % 60L
    val formattedTime = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("chore_timer_panel_${chore.id}"),
        shape = RoundedCornerShape(16.dp),
        color = if (finished) TidyEmeraldContainer.copy(alpha = 0.65f) else TidySurfaceSubtle,
        border = BorderStroke(1.dp, if (chore.isTimerRunning) TidyPrimaryText.copy(alpha = 0.35f) else TidyOutlineSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp).tabular(),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (finished) TidyEmeraldOnContainer else TidyNavyDeep,
                            modifier = Modifier.testTag("chore_timer_value_${chore.id}")
                        )
                        Text(
                            text = when {
                                finished -> "Time's up! Ready to submit."
                                chore.isTimerRunning -> "$headline · running"
                                else -> "$headline · Est. ${chore.durationMins} min"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (finished) TidyEmeraldOnContainer else TidyTextMuted
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier.testTag("chore_timer_reset_${chore.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reset timer",
                            tint = TidyTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Surface(
                        onClick = { if (chore.isTimerRunning) onPause() else onStart() },
                        shape = CircleShape,
                        color = if (chore.isTimerRunning) StatusAmberContainer else MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chore_timer_toggle_${chore.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (chore.isTimerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (chore.isTimerRunning) "Pause timer" else "Start timer",
                                tint = if (chore.isTimerRunning) StatusAmberText else MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(8.dp)),
                color = tint,
                trackColor = TidyTrackNeutral,
                strokeCap = StrokeCap.Round
            )
        }
    }
}
