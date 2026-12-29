package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import com.example.ui.theme.TidyPrimaryText

/**
 * Shared 1-tap currency preset row used across unified Chore, Habit, and Reward editors
 * so parents can set common pocket-money values without typing decimals.
 */
@Composable
fun TidyQuickAmountRow(
    currencySymbol: String,
    presets: List<String>,
    currentValue: String,
    onSelectPreset: (String) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "quick_amount"
) {
    val haptics = rememberTidyHaptics()
    val scrollState = rememberScrollState()
    val normalizedCurrent = currentValue.trim().toDoubleOrNull()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .tidyHorizontalEdgeFade(scrollState.canScrollBackward, scrollState.canScrollForward)
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        presets.forEach { preset ->
            val presetVal = preset.toDoubleOrNull()
            val selected = normalizedCurrent != null && presetVal != null &&
                kotlin.math.abs(normalizedCurrent - presetVal) < 0.001
            TidyFilterChip(
                label = "$currencySymbol$preset",
                selected = selected,
                onClick = { onSelectPreset(preset) },
                modifier = Modifier.testTag("${tagPrefix}_${preset.replace(".", "_")}")
            )
        }
    }
}

/**
 * Shared progressive-disclosure accordion for parent creation sheets.
 * Keeps quick-add essentials fast (<10s) while keeping power options one tap away.
 */
@Composable
fun TidyAdvancedOptionsAccordion(
    expanded: Boolean,
    onToggle: () -> Unit,
    summary: String,
    toggleTestTag: String,
    modifier: Modifier = Modifier,
    title: String = "More Options",
    content: @Composable ColumnScope.() -> Unit
) {
    val haptics = rememberTidyHaptics()

    Surface(
        shape = RoundedCornerShape(TidyTokens.SubCardRadius),
        color = TidySurfaceSubtle,
        border = BorderStroke(1.dp, TidyTintBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(TidyTokens.SubCardRadius))
                    .testTag(toggleTestTag)
                    .semantics {
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                    }
                    .clickable(role = Role.Button) {
                        haptics.tick()
                        onToggle()
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = if (expanded) TidyPrimaryText else TidyTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyNavyDeep
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = TidyTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = TidyTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.7f))
                    Spacer(modifier = Modifier.height(2.dp))
                    content()
                }
            }
        }
    }
}

/**
 * Compact 7-day Monday-first weekday bitmask picker with 1-tap schedule presets.
 * Used inside the collapsible Advanced Options of Chore and Daily Habit editors.
 * Enforces >= 48dp touch targets and >= 4.5:1 contrast with 1dp hairline borders.
 */
@Composable
fun TidyWeekdayPickerRow(
    activeDaysMask: Int,
    onMaskChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "weekday_picker"
) {
    val haptics = rememberTidyHaptics()
    val normalized = com.example.data.WeekdayScheduleMask.normalize(activeDaysMask)
    val presetScroll = rememberScrollState()
    val presets = listOf(
        Triple("Every Day", com.example.data.WeekdayScheduleMask.ALL_DAYS, "all"),
        Triple("Weekdays", com.example.data.WeekdayScheduleMask.WEEKDAYS, "weekdays"),
        Triple("Weekends", com.example.data.WeekdayScheduleMask.WEEKENDS, "weekends"),
        Triple("Mon/Wed/Fri", com.example.data.WeekdayScheduleMask.MON_WED_FRI, "mwf")
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Active Days",
                style = MaterialTheme.typography.labelLarge,
                color = TidyTextSecondary
            )
            Text(
                text = com.example.data.WeekdayScheduleMask.formatSummary(normalized),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = TidyPrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("${tagPrefix}_summary")
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tidyHorizontalEdgeFade(presetScroll.canScrollBackward, presetScroll.canScrollForward)
                .horizontalScroll(presetScroll),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { (label, mask, key) ->
                val selected = normalized == mask
                TidyFilterChip(
                    label = label,
                    selected = selected,
                    onClick = { onMaskChange(mask) },
                    modifier = Modifier.testTag("${tagPrefix}_preset_$key")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            com.example.data.WeekdayScheduleMask.DAY_SINGLE_LABELS.forEachIndexed { index, shortChar ->
                val selected = com.example.data.WeekdayScheduleMask.isDaySelected(normalized, index)
                val fullDay = com.example.data.WeekdayScheduleMask.DAY_SHORT_LABELS[index]
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else com.example.ui.theme.TidyCardWhite,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else TidyTintBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .testTag("${tagPrefix}_day_$index")
                        .semantics {
                            stateDescription = if (selected) "$fullDay selected" else "$fullDay not selected"
                        }
                        .clickable(role = Role.Checkbox) {
                            haptics.tick()
                            onMaskChange(com.example.data.WeekdayScheduleMask.toggleDay(normalized, index))
                        }
                ) {
                    androidx.compose.foundation.layout.Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 10.dp)
                    ) {
                        Text(
                            text = shortChar,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else TidyNavyDeep
                        )
                    }
                }
            }
        }
    }
}

