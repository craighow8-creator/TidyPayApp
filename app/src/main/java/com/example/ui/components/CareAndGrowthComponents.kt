package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.TidyTerms
import com.example.data.BucketSplitCalculator
import com.example.data.CareAndGrowthEngine
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.GroundedDurationPreset
import com.example.data.HouseholdCareAndGrowthSummary
import com.example.data.RolloverCalculator
import com.example.data.formatCurrencyPence
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyBonusGold
import com.example.ui.theme.TidyCanvas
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
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidyGoldText

/**
 * Unified Parent HQ Care & Boundaries control surface inside ChildAuditSheet:
 * 1. Multi-Day Sick Day (Streak Freeze) preserving Daily Standards streaks & history.
 * 2. Grounded Mode with auto-lift presets, reason chips, and Reward / Screen-Time locks.
 */
@Composable
fun ChildCareAndBoundariesCard(
    child: ChildProfile,
    todayIsoDate: String = RolloverCalculator.formatIsoDateKey(),
    nowMs: Long = System.currentTimeMillis(),
    onSetSickFreeze: (days: Int) -> Unit,
    onSetGroundedMode: (
        untilEpochMs: Long,
        reason: String,
        lockRewards: Boolean,
        lockScreenTime: Boolean
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberTidyHaptics()
    val sickActive = child.isSickFrozenToday(todayIsoDate)
    val groundedActive = child.isGroundedActive(nowMs)

    var selectedSickDays by remember(child.id, child.sickFreezeUntilIsoDate) {
        mutableStateOf(1)
    }
    var selectedGroundedReason by remember(child.id, child.groundedReason) {
        mutableStateOf(child.groundedReason.ifBlank { CareAndGrowthEngine.GROUNDED_REASON_PRESETS.first() })
    }
    var selectedGroundedPreset by remember(child.id) {
        mutableStateOf(GroundedDurationPreset.REST_OF_TODAY)
    }
    var lockRewards by remember(child.id, child.groundedLockRewards) {
        mutableStateOf(child.groundedLockRewards)
    }
    var lockScreenTime by remember(child.id, child.groundedLockScreenTime) {
        mutableStateOf(child.groundedLockScreenTime)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("child_care_and_boundaries_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Care & Boundaries",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = TidyNavyDeep,
            modifier = Modifier.semantics { heading() }
        )

        // 1. Multi-Day Sick Day (Streak Freeze)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (sickActive) StatusSkyContainer else TidyCanvas,
            border = if (sickActive) BorderStroke(1.dp, StatusSkyText.copy(alpha = 0.35f)) else null,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("care_sick_freeze_card")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Healing,
                        contentDescription = null,
                        tint = if (sickActive) StatusSkyText else TidyPrimaryText,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sick Day · Streak Freeze",
                            style = MaterialTheme.typography.titleSmall,
                            color = TidyTextPrimary
                        )
                        val untilIso = child.sickFreezeUntilIsoDate.ifBlank { todayIsoDate }
                        Text(
                            text = if (sickActive) {
                                "Protected until ${CareAndGrowthEngine.formatShortIsoDate(untilIso)} · Counts toward weekly standards"
                            } else {
                                "Freeze streak without penalising ${TidyTerms.TERM_DAILY_STANDARDS_LOWER}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (sickActive) StatusSkyText else TidyTextSecondary
                        )
                    }
                    TidySwitch(
                        checked = sickActive,
                        onCheckedChange = { enable ->
                            haptics.tick()
                            if (enable) {
                                onSetSickFreeze(selectedSickDays)
                            } else {
                                onSetSickFreeze(0)
                            }
                        },
                        modifier = Modifier.testTag("care_sick_freeze_switch")
                    )
                }

                if (sickActive) {
                    TidyChipRow {
                        CareAndGrowthEngine.SICK_FREEZE_DAY_OPTIONS.forEach { days ->
                            val (candidateUntil, _) = remember(todayIsoDate, days) {
                                CareAndGrowthEngine.buildSickFreezeRange(todayIsoDate, days)
                            }
                            val isSelected = child.sickFreezeUntilIsoDate == candidateUntil ||
                                (child.sickFreezeUntilIsoDate.isBlank() && days == 1)
                            TidyFilterChip(
                                label = if (days == 1) "Today" else "$days Days",
                                selected = isSelected,
                                onClick = {
                                    haptics.tick()
                                    selectedSickDays = days
                                    onSetSickFreeze(days)
                                },
                                modifier = Modifier.testTag("care_sick_days_$days")
                            )
                        }
                    }
                }
            }
        }

        // 2. Grounded Mode (Boundaries & Privilege Pause)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (groundedActive) StatusAmberContainer.copy(alpha = 0.85f) else TidyCanvas,
            border = if (groundedActive) BorderStroke(1.dp, StatusAmberText.copy(alpha = 0.4f)) else null,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("care_grounded_card")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = if (groundedActive) StatusAmberText else TidyPrimaryText,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Grounded Mode",
                            style = MaterialTheme.typography.titleSmall,
                            color = TidyTextPrimary
                        )
                        val liftLabel = CareAndGrowthEngine.formatGroundedLiftLabel(child.groundedUntilEpochMs, nowMs)
                        Text(
                            text = if (groundedActive) {
                                "$liftLabel · ${child.groundedReason.ifBlank { "Privileges paused" }}"
                            } else {
                                "Temporarily pause ${TidyTerms.TERM_REWARDS_LOWER} or screen time — balances stay safe"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (groundedActive) StatusAmberText else TidyTextSecondary
                        )
                    }
                    TidySwitch(
                        checked = groundedActive,
                        onCheckedChange = { enable ->
                            haptics.tick()
                            if (enable) {
                                val until = CareAndGrowthEngine.computeGroundedUntilEpochMs(selectedGroundedPreset, nowMs)
                                onSetGroundedMode(until, selectedGroundedReason, lockRewards, lockScreenTime)
                            } else {
                                onSetGroundedMode(0L, "", true, true)
                            }
                        },
                        modifier = Modifier.testTag("care_grounded_switch")
                    )
                }

                if (groundedActive) {
                    Text(
                        text = "Reason",
                        style = MaterialTheme.typography.labelSmall,
                        color = TidyTextSecondary
                    )
                    TidyChipRow {
                        CareAndGrowthEngine.GROUNDED_REASON_PRESETS.forEach { reason ->
                            TidyFilterChip(
                                label = reason,
                                selected = child.groundedReason == reason,
                                onClick = {
                                    haptics.tick()
                                    selectedGroundedReason = reason
                                    onSetGroundedMode(
                                        child.groundedUntilEpochMs,
                                        reason,
                                        lockRewards,
                                        lockScreenTime
                                    )
                                },
                                modifier = Modifier.testTag("care_grounded_reason_${reason.lowercase().replace(" ", "_")}")
                            )
                        }
                    }

                    Text(
                        text = "Auto-Lift Timer",
                        style = MaterialTheme.typography.labelSmall,
                        color = TidyTextSecondary
                    )
                    TidyChipRow {
                        GroundedDurationPreset.entries.forEach { preset ->
                            val isSelected = selectedGroundedPreset == preset &&
                                ((preset == GroundedDurationPreset.UNTIL_LIFTED) == (child.groundedUntilEpochMs == Long.MAX_VALUE))
                            TidyFilterChip(
                                label = preset.label,
                                selected = isSelected,
                                onClick = {
                                    haptics.tick()
                                    selectedGroundedPreset = preset
                                    val nextUntil = CareAndGrowthEngine.computeGroundedUntilEpochMs(preset, nowMs)
                                    onSetGroundedMode(
                                        nextUntil,
                                        selectedGroundedReason,
                                        lockRewards,
                                        lockScreenTime
                                    )
                                },
                                modifier = Modifier.testTag("care_grounded_duration_${preset.name.lowercase()}")
                            )
                        }
                    }

                    HorizontalDivider(color = StatusAmberText.copy(alpha = 0.2f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Lock ${TidyTerms.TERM_REWARDS} Shop",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = TidyTextPrimary
                        )
                        TidySwitch(
                            checked = lockRewards,
                            onCheckedChange = { checked ->
                                haptics.tick()
                                lockRewards = checked
                                onSetGroundedMode(
                                    child.groundedUntilEpochMs,
                                    selectedGroundedReason,
                                    checked,
                                    lockScreenTime
                                )
                            },
                            modifier = Modifier.testTag("care_grounded_lock_rewards_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Pause Screen-Time Bank",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = TidyTextPrimary
                        )
                        TidySwitch(
                            checked = lockScreenTime,
                            onCheckedChange = { checked ->
                                haptics.tick()
                                lockScreenTime = checked
                                onSetGroundedMode(
                                    child.groundedUntilEpochMs,
                                    selectedGroundedReason,
                                    lockRewards,
                                    checked
                                )
                            },
                            modifier = Modifier.testTag("care_grounded_lock_screen_switch")
                        )
                    }
                }
            }
        }
    }
}

/**
 * Calm, dignified Child Home status banner(s) shown when Sick Day Freeze and/or Grounded Mode is active.
 */
@Composable
fun ChildCareStatusBanner(
    child: ChildProfile,
    todayIsoDate: String,
    nowMs: Long = System.currentTimeMillis(),
    modifier: Modifier = Modifier
) {
    val sickActive = child.isSickFrozenToday(todayIsoDate)
    val groundedActive = child.isGroundedActive(nowMs)
    if (!sickActive && !groundedActive) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (sickActive) {
            val untilIso = child.sickFreezeUntilIsoDate.ifBlank { todayIsoDate }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = StatusSkyContainer,
                border = BorderStroke(1.dp, StatusSkyText.copy(alpha = 0.32f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_sick_freeze_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(StatusSkyText.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = StatusSkyText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sick Day · Streak Protected",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = StatusSkyText
                        )
                        Text(
                            text = "Rest up — your ${TidyTerms.TERM_DAILY_STANDARDS_LOWER} streak is safely frozen until ${CareAndGrowthEngine.formatShortIsoDate(untilIso)}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextPrimary
                        )
                    }
                }
            }
        }

        if (groundedActive) {
            val liftLabel = CareAndGrowthEngine.formatGroundedLiftLabel(child.groundedUntilEpochMs, nowMs)
            val lockedParts = buildList {
                if (child.groundedLockRewards) add(TidyTerms.TERM_REWARDS)
                if (child.groundedLockScreenTime) add("Screen Time")
            }.joinToString(" & ").ifBlank { "Privileges" }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = StatusAmberContainer,
                border = BorderStroke(1.dp, StatusAmberText.copy(alpha = 0.38f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_grounded_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(StatusAmberText.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = null,
                            tint = StatusAmberText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Grounded · $liftLabel",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = StatusAmberText
                        )
                        val reasonPart = if (child.groundedReason.isNotBlank()) "${child.groundedReason} · " else ""
                        Text(
                            text = "$reasonPart$lockedParts paused. Your ${TidyTerms.TERM_AVAILABLE_BALANCE_LOWER} and savings are safe.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextPrimary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive 12-Week Savings Growth Simulator inside Child Savings & Vault.
 * Visualises Your Deposits (Cobalt) vs. Interest & Parent Match Bonus (Emerald) using Compose Canvas.
 */
@Composable
fun SavingsGrowthSimulatorCard(
    currentVaultPence: Long,
    interestRateBps: Int,
    parentMatchPercent: Int,
    currencySymbol: String,
    ageMode: ChildAgeMode = ChildAgeMode.EARNER,
    modifier: Modifier = Modifier
) {
    val haptics = rememberTidyHaptics()
    var selectedWeeklyDepositPence by remember { mutableLongStateOf(200L) }
    val projection = remember(currentVaultPence, selectedWeeklyDepositPence, interestRateBps, parentMatchPercent) {
        CareAndGrowthEngine.computeSavingsGrowthProjection(
            currentVaultPence = currentVaultPence,
            weeklyDepositPence = selectedWeeklyDepositPence,
            interestRateBps = interestRateBps,
            parentMatchPercent = parentMatchPercent,
            weeks = CareAndGrowthEngine.DEFAULT_SIMULATION_WEEKS
        )
    }

    val rateLabel = BucketSplitCalculator.formatInterestRatePercent(interestRateBps)
    val subtitle = when {
        interestRateBps > 0 && parentMatchPercent > 0 ->
            "$rateLabel/wk Vault Interest + $parentMatchPercent% Parent Match"
        interestRateBps > 0 ->
            "$rateLabel/wk Vault Interest compounding every Monday"
        parentMatchPercent > 0 ->
            "$parentMatchPercent% Parent Match on every deposit"
        else ->
            "See how weekly saving adds up over 12 weeks"
    }

    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardWhite,
        border = BorderStroke(1.dp, TidyOutlineSubtle),
        shadowElevation = TidyTokens.CardElevation,
        modifier = modifier
            .fillMaxWidth()
            .testTag("savings_growth_simulator_card")
    ) {
        Column(
            modifier = Modifier.padding(TidyTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(TidyEmeraldContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoGraph,
                            contentDescription = null,
                            tint = TidyEmeraldOnContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (ageMode == ChildAgeMode.EXPLORER) {
                                "Watch Your Savings Grow"
                            } else {
                                "12-Week Savings Growth"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TidyTextPrimary,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                }
                StatusPill(
                    label = formatCurrencyPence(projection.endTotalPence, currencySymbol),
                    containerColor = TidyEmeraldContainer,
                    contentColor = TidyEmeraldOnContainer,
                    modifier = Modifier.testTag("growth_sim_end_total_pill")
                )
            }

            // Interactive weekly deposit chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "If I save each week:",
                    style = MaterialTheme.typography.labelMedium,
                    color = TidyTextSecondary
                )
                TidyChipRow {
                    CareAndGrowthEngine.SIMULATOR_WEEKLY_DEPOSIT_PRESETS_PENCE.forEach { presetPence ->
                        val chipLabel = if (presetPence == 0L) {
                            "+${currencySymbol}0/wk"
                        } else {
                            "+${formatCurrencyPence(presetPence, currencySymbol)}/wk"
                        }
                        TidyFilterChip(
                            label = chipLabel,
                            selected = selectedWeeklyDepositPence == presetPence,
                            onClick = {
                                haptics.tick()
                                selectedWeeklyDepositPence = presetPence
                            },
                            modifier = Modifier.testTag("growth_sim_deposit_$presetPence")
                        )
                    }
                }
            }

            // 12-week Canvas growth chart (Principal Cobalt + Total Emerald)
            val cobaltColor = TidyPrimaryText
            val emeraldColor = TidyEmerald
            val gridColor = TidyOutlineSubtle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidySurfaceSubtle,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                            .testTag("growth_sim_canvas")
                    ) {
                        val pts = projection.points
                        if (pts.size < 2) return@Canvas
                        val maxVal = pts.maxOf { it.totalPence }.coerceAtLeast(100L).toFloat()
                        val padTop = 8.dp.toPx()
                        val padBottom = 6.dp.toPx()
                        val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                        val stepX = size.width / (pts.size - 1).coerceAtLeast(1)

                        // Subtle horizontal guide lines
                        listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                            val y = padTop + chartH * (1f - frac)
                            drawLine(
                                color = gridColor.copy(alpha = 0.5f),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        fun yFor(pence: Long): Float =
                            padTop + chartH * (1f - (pence.toFloat() / maxVal).coerceIn(0f, 1f))

                        // Total (Principal + Interest + Match) filled area & stroke
                        val totalLine = Path()
                        val totalArea = Path()
                        pts.forEachIndexed { idx, p ->
                            val x = idx * stepX
                            val y = yFor(p.totalPence)
                            if (idx == 0) {
                                totalLine.moveTo(x, y)
                                totalArea.moveTo(x, size.height - padBottom)
                                totalArea.lineTo(x, y)
                            } else {
                                totalLine.lineTo(x, y)
                                totalArea.lineTo(x, y)
                            }
                        }
                        totalArea.lineTo(size.width, size.height - padBottom)
                        totalArea.close()

                        drawPath(
                            path = totalArea,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    emeraldColor.copy(alpha = 0.28f),
                                    emeraldColor.copy(alpha = 0.03f)
                                )
                            )
                        )

                        // Principal (Deposits) filled area & stroke
                        val principalLine = Path()
                        val principalArea = Path()
                        pts.forEachIndexed { idx, p ->
                            val x = idx * stepX
                            val y = yFor(p.principalPence)
                            if (idx == 0) {
                                principalLine.moveTo(x, y)
                                principalArea.moveTo(x, size.height - padBottom)
                                principalArea.lineTo(x, y)
                            } else {
                                principalLine.lineTo(x, y)
                                principalArea.lineTo(x, y)
                            }
                        }
                        principalArea.lineTo(size.width, size.height - padBottom)
                        principalArea.close()

                        drawPath(
                            path = principalArea,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    cobaltColor.copy(alpha = 0.22f),
                                    cobaltColor.copy(alpha = 0.02f)
                                )
                            )
                        )
                        drawPath(
                            path = principalLine,
                            color = cobaltColor,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = totalLine,
                            color = emeraldColor,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )

                        // End milestone dot
                        val lastPoint = pts.last()
                        drawCircle(
                            color = emeraldColor,
                            radius = 4.dp.toPx(),
                            center = Offset(size.width - 2.dp.toPx(), yFor(lastPoint.totalPence))
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("Now", "Wk 4", "Wk 8", "Wk 12").forEach { lbl ->
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelSmall,
                                color = TidyTextMuted
                            )
                        }
                    }
                }
            }

            // Three tabular breakdown metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GrowthMetricTile(
                    label = "Your Deposits",
                    value = formatCurrencyPence(projection.endPrincipalPence, currencySymbol),
                    dotColor = TidyPrimaryText,
                    modifier = Modifier.weight(1f)
                )
                GrowthMetricTile(
                    label = "Interest",
                    value = "+${formatCurrencyPence(projection.endInterestPence, currencySymbol)}",
                    dotColor = TidyEmerald,
                    modifier = Modifier.weight(1f)
                )
                GrowthMetricTile(
                    label = "Parent Match",
                    value = "+${formatCurrencyPence(projection.endParentMatchPence, currencySymbol)}",
                    dotColor = TidyGoldText,
                    modifier = Modifier.weight(1f)
                )
            }

            if (interestRateBps == 0 && parentMatchPercent == 0) {
                Text(
                    text = "Tip: Ask a parent to enable Vault Interest or Goal Matching in Admin HQ to earn extra bonuses automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextMuted
                )
            }
        }
    }
}

@Composable
private fun GrowthMetricTile(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TidySurfaceSubtle,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TidyTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = TidyTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Parent HQ Insights analytics card consolidating Monthly Allowance vs. Chores & Daily Standards
 * vs. Interest & Parent Match inflows plus Sick Days Protected and active Grounded count.
 */
@Composable
fun ParentInsightsCareAndGrowthCard(
    summary: HouseholdCareAndGrowthSummary,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val cobaltColor = TidyPrimaryText
    val emeraldColor = TidyEmerald
    val goldColor = TidyGoldText
    val trackColor = TidyTrackNeutral

    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardWhite,
        border = BorderStroke(1.dp, TidyOutlineSubtle),
        shadowElevation = TidyTokens.CardElevation,
        modifier = modifier
            .fillMaxWidth()
            .testTag("parent_insights_care_growth_card")
    ) {
        Column(
            modifier = Modifier.padding(TidyTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(TidySurfaceSubtle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Insights,
                            contentDescription = null,
                            tint = TidyPrimaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Allowance, Growth & Care",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TidyTextPrimary,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "${summary.monthLabel} · Earnings & Protection Mix",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                }
                Text(
                    text = formatCurrencyPence(summary.totalInflowPence, currencySymbol),
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = TidyNavyDeep
                )
            }

            // Horizontal stacked Canvas bar
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .testTag("insights_earnings_mix_bar")
            ) {
                val total = summary.totalInflowPence.coerceAtLeast(0L)
                drawRoundRect(
                    color = trackColor,
                    size = size,
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                )
                if (total > 0L) {
                    var offsetX = 0f
                    val segments = listOf(
                        summary.baseAllowancePence to cobaltColor,
                        summary.choresAndStandardsPence to emeraldColor,
                        summary.interestAndMatchPence to goldColor
                    )
                    segments.forEach { (amount, color) ->
                        if (amount > 0L) {
                            val segW = (size.width * (amount.toFloat() / total.toFloat())).coerceAtLeast(4.dp.toPx())
                            drawRect(
                                color = color,
                                topLeft = Offset(offsetX, 0f),
                                size = Size(segW.coerceAtMost(size.width - offsetX), size.height)
                            )
                            offsetX += segW
                        }
                    }
                }
            }

            // Legend rows
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MixLegendRow(
                    label = "Weekly Base Allowance",
                    amount = formatCurrencyPence(summary.baseAllowancePence, currencySymbol),
                    dotColor = TidyPrimaryText
                )
                MixLegendRow(
                    label = "Chores & ${TidyTerms.TERM_DAILY_STANDARDS}",
                    amount = formatCurrencyPence(summary.choresAndStandardsPence, currencySymbol),
                    dotColor = TidyEmerald
                )
                MixLegendRow(
                    label = "Vault Interest & Parent Match",
                    amount = formatCurrencyPence(summary.interestAndMatchPence, currencySymbol),
                    dotColor = TidyGoldText
                )
            }

            HorizontalDivider(color = TidyOutlineSubtle)

            // Care & Boundaries summary footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CareFooterStat(
                    label = "Sick Protected",
                    value = "${summary.sickDaysProtectedCount}d",
                    containerColor = StatusSkyContainer,
                    contentColor = StatusSkyText,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("insights_stat_sick_days")
                )
                CareFooterStat(
                    label = "Grounded Now",
                    value = "${summary.activeGroundedCount}",
                    containerColor = if (summary.activeGroundedCount > 0) StatusAmberContainer else TidySurfaceSubtle,
                    contentColor = if (summary.activeGroundedCount > 0) StatusAmberText else TidyTextSecondary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("insights_stat_grounded")
                )
                CareFooterStat(
                    label = "Custom Rates",
                    value = "${summary.perChildOverridesCount}",
                    containerColor = TidySurfaceSubtle,
                    contentColor = TidyNavyDeep,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("insights_stat_custom_rates")
                )
            }
        }
    }
}

@Composable
private fun MixLegendRow(
    label: String,
    amount: String,
    dotColor: Color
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
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TidyTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = amount,
            style = MaterialTheme.typography.labelLarge.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = TidyTextPrimary
        )
    }
}

@Composable
private fun CareFooterStat(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
