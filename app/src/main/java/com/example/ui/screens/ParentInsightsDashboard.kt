package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected as selectedSemantic
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChildWeeklyReportRow
import com.example.data.DayCompletionBar
import com.example.data.FamilyInsightsCalculator
import com.example.data.FamilyInsightsSnapshot
import com.example.data.SpendBreakdownEngine
import com.example.data.formatCurrencyPence
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.ChildAvatarCircle
import com.example.ui.components.SpendBreakdownTabularCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidyTokens
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.components.tidyHorizontalEdgeFade
import com.example.ui.components.tidyPressScale
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyBlueLight
import com.example.ui.theme.TidyCardTranslucent
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyStreakOrange
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import com.example.ui.theme.TidyTrackNeutral
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidyOrangeText

/**
 * Modular Parent Insights & Weekly Report Card dashboard rendered inside Admin HQ's Insights tab.
 * All metrics and charts are computed deterministically from real Room data.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentInsightsDashboardSection(
    data: TidyPayDashboardData,
    selectedChildFilterId: String?,
    onSelectChildFilter: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = remember(data, selectedChildFilterId) {
        FamilyInsightsCalculator.compute(
            settings = data.settings,
            children = data.children,
            chores = data.chores,
            transactions = data.transactions,
            todayDayCode = data.todayDayCode,
            todayIsoDate = data.todayIsoDate,
            filterChildId = selectedChildFilterId
        )
    }
    val sym = snapshot.currencySymbol
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("parent_insights_dashboard"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1) Child Filter Strip (All Kids + individual child chips)
        if (data.children.size > 1) {
            val filterListState = rememberLazyListState()
            val selectedIndex = if (selectedChildFilterId == null) 0 else {
                (data.children.indexOfFirst { it.id == selectedChildFilterId } + 1).coerceAtLeast(0)
            }
            LaunchedEffect(selectedIndex, reducedMotion) {
                if (reducedMotion) {
                    filterListState.scrollToItem(selectedIndex)
                } else {
                    filterListState.animateScrollToItem(selectedIndex)
                }
            }
            LazyRow(
                state = filterListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .tidyHorizontalEdgeFade(
                        showStartFade = filterListState.canScrollBackward,
                        showEndFade = filterListState.canScrollForward
                    ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                item {
                    InsightsFilterPill(
                        label = "All Kids (${data.children.size})",
                        selected = selectedChildFilterId == null,
                        onClick = {
                            haptics.tick()
                            onSelectChildFilter(null)
                        },
                        testTag = "insights_filter_all"
                    )
                }
                items(data.children, key = { it.id }) { child ->
                    InsightsFilterPill(
                        label = child.name,
                        selected = selectedChildFilterId == child.id,
                        onClick = {
                            haptics.tick()
                            onSelectChildFilter(child.id)
                        },
                        testTag = "insights_filter_${child.id}"
                    )
                }
            }
        }

        // 2) Responsive 2x2 (or 1-column on ultra-narrow / extra-large accessibility font) Household KPI Grid
        val isExtraLargeFont = LocalDensity.current.fontScale >= 1.5f
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("insights_kpi_grid")
        ) {
            val stackKpiCards = maxWidth < 300.dp || isExtraLargeFont
            val weeklyEarnedSubtitle = if (snapshot.totalWeeklyCapPence > 0L) {
                "of ${formatCurrencyPence(snapshot.totalWeeklyCapPence, sym)} cap"
            } else {
                "This week's total"
            }
            val consistencySubtitle = if (snapshot.topStreakChildName != null) {
                "${snapshot.topStreakChildName} leads (${snapshot.topStreakDays}d)"
            } else {
                "Daily standards rate"
            }

            if (stackKpiCards) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InsightsKpiCard(
                        title = "Weekly Earned",
                        value = formatCurrencyPence(snapshot.totalWeeklyEarnedPence, sym),
                        subtitle = weeklyEarnedSubtitle,
                        icon = Icons.Rounded.AutoGraph,
                        iconTint = TidyPrimaryText,
                        iconBg = TidyBlueLight,
                        modifier = Modifier.fillMaxWidth()
                    )
                    InsightsKpiCard(
                        title = "Habit Consistency",
                        value = "${snapshot.habitConsistencyPercent}%",
                        subtitle = consistencySubtitle,
                        icon = Icons.Rounded.LocalFireDepartment,
                        iconTint = TidyOrangeText,
                        iconBg = StatusAmberContainer,
                        modifier = Modifier.fillMaxWidth()
                    )
                    InsightsKpiCard(
                        title = "Chores Approved",
                        value = "${snapshot.choresApprovedThisWeek}",
                        subtitle = "Completed in last 7 days",
                        icon = Icons.Rounded.TaskAlt,
                        iconTint = TidyEmerald,
                        iconBg = TidyEmeraldContainer,
                        modifier = Modifier.fillMaxWidth()
                    )
                    InsightsKpiCard(
                        title = "Total Saved",
                        value = formatCurrencyPence(snapshot.totalSavePence, sym),
                        subtitle = "${snapshot.savingsSharePercent}% of family funds",
                        icon = Icons.Rounded.Savings,
                        iconTint = StatusPurpleText,
                        iconBg = StatusPurpleContainer,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        InsightsKpiCard(
                            title = "Weekly Earned",
                            value = formatCurrencyPence(snapshot.totalWeeklyEarnedPence, sym),
                            subtitle = weeklyEarnedSubtitle,
                            icon = Icons.Rounded.AutoGraph,
                            iconTint = TidyPrimaryText,
                            iconBg = TidyBlueLight,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        InsightsKpiCard(
                            title = "Habit Consistency",
                            value = "${snapshot.habitConsistencyPercent}%",
                            subtitle = consistencySubtitle,
                            icon = Icons.Rounded.LocalFireDepartment,
                            iconTint = TidyOrangeText,
                            iconBg = StatusAmberContainer,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        InsightsKpiCard(
                            title = "Chores Approved",
                            value = "${snapshot.choresApprovedThisWeek}",
                            subtitle = "Completed in last 7 days",
                            icon = Icons.Rounded.TaskAlt,
                            iconTint = TidyEmerald,
                            iconBg = TidyEmeraldContainer,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        InsightsKpiCard(
                            title = "Total Saved",
                            value = formatCurrencyPence(snapshot.totalSavePence, sym),
                            subtitle = "${snapshot.savingsSharePercent}% of family funds",
                            icon = Icons.Rounded.Savings,
                            iconTint = StatusPurpleText,
                            iconBg = StatusPurpleContainer,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }

        // 3) 7-Day Habit Consistency Bar Chart
        HabitConsistencyChartCard(bars = snapshot.dailyBars)

        // 4) Spend / Save / Give Distribution Card
        BucketDistributionChartCard(snapshot = snapshot)

        // 5) Card Spend Breakdown by Category (Compact Tabular View, zero pie-chart clutter)
        val spendBreakdown = remember(data.transactions, selectedChildFilterId) {
            SpendBreakdownEngine.compute(
                transactions = data.transactions,
                childId = selectedChildFilterId
            )
        }
        SpendBreakdownTabularCard(
            report = spendBreakdown,
            currencySymbol = sym,
            title = "Card Spend Breakdown",
            cardTestTag = "insights_spend_breakdown_card"
        )

        // 5) Per-Child Weekly Report Cards
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Weekly Report Cards",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TidyNavyDeep,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "${snapshot.childRows.size} ${if (snapshot.childRows.size == 1) "child" else "children"}",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = TidyTextSecondary
                )
            }
            snapshot.childRows.forEach { row ->
                ChildWeeklyReportCard(row = row, currencySymbol = sym)
            }
        }
    }
}

@Composable
private fun InsightsFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    TidyFilterChip(
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun InsightsKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    @Suppress("UNUSED_PARAMETER") iconBg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardTranslucent,
        shadowElevation = TidyTokens.CardElevation,
        border = BorderStroke(1.dp, TidyTintBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TidySurfaceSubtle)
                    .border(1.dp, TidyTintBorder, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = TidyTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = TidyNavyDeep,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = TidyTextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HabitConsistencyChartCard(bars: List<DayCompletionBar>) {
    val reducedMotion = rememberReducedMotion()
    val animatedRatios = bars.map { bar ->
        val ratio by animateFloatAsState(
            targetValue = bar.ratio,
            animationSpec = if (reducedMotion) snap() else tween(durationMillis = TidyTokens.MotionStandardMs),
            label = "consistency_bar_${bar.dayCode}"
        )
        ratio
    }

    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardWhite,
        shadowElevation = TidyTokens.CardElevation,
        border = BorderStroke(1.dp, TidyOutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("insights_consistency_chart_card")
    ) {
        Column(
            modifier = Modifier.padding(TidyTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "7-Day Habit Consistency",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep,
                        maxLines = 2,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Daily Standards completed across Mon–Sun",
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                }
                StatusPill(
                    label = "${bars.sumOf { it.completedCount }} check-ins",
                    containerColor = TidyBlueLight,
                    contentColor = TidyPrimaryText
                )
            }

            // Native Compose Canvas bar chart (DrawScope-sized for responsive layouts)
            val chartOutlineColor = TidyOutlineSubtle
            val chartTrackColor = TidyTrackNeutral
            val chartPrimaryColor = TidyPrimaryText
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .padding(top = 6.dp)
            ) {
                val count = bars.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.44f).coerceIn(14.dp.toPx(), 32.dp.toPx())
                val maxBarHeight = size.height - 6.dp.toPx()

                // Subtle top 100% dashed reference line
                drawLine(
                    color = chartOutlineColor,
                    start = Offset(0f, 4.dp.toPx()),
                    end = Offset(size.width, 4.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                )

                bars.forEachIndexed { idx, bar ->
                    val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

                    // Background track capsule
                    drawRoundRect(
                        color = chartTrackColor.copy(alpha = 0.65f),
                        topLeft = Offset(left, 4.dp.toPx()),
                        size = Size(barWidth, maxBarHeight),
                        cornerRadius = corner
                    )

                    val animRatio = animatedRatios[idx]
                    val fillHeight = (maxBarHeight * animRatio).coerceAtLeast(
                        if (bar.completedCount > 0) 10.dp.toPx() else 0f
                    )
                    if (fillHeight > 0f) {
                        val barColor = when {
                            bar.ratio >= 1f -> TidyEmerald
                            bar.isToday -> chartPrimaryColor
                            else -> chartPrimaryColor.copy(alpha = 0.72f)
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, size.height - fillHeight),
                            size = Size(barWidth, fillHeight),
                            cornerRadius = corner
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                bars.forEach { bar ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = bar.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (bar.isToday) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (bar.isToday) TidyPrimaryText else TidyTextSecondary
                        )
                        Text(
                            text = "${bar.completedCount}/${bar.totalChildren}",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = TidyTextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BucketDistributionChartCard(snapshot: FamilyInsightsSnapshot) {
    val sym = snapshot.currencySymbol
    val total = snapshot.totalBucketWealthPence
    val spendFrac = if (total > 0L) snapshot.totalSpendPence.toFloat() / total else 0f
    val saveFrac = if (total > 0L) snapshot.totalSavePence.toFloat() / total else 0f
    val giveFrac = if (total > 0L) snapshot.totalGivePence.toFloat() / total else 0f

    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardWhite,
        shadowElevation = TidyTokens.CardElevation,
        border = BorderStroke(1.dp, TidyOutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("insights_buckets_chart_card")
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PieChart, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(20.dp))
                    Column {
                        Text(
                            text = "Money Buckets Split",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TidyNavyDeep,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Spend vs. Save Vault vs. Give Jar",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                }
                Text(
                    text = formatCurrencyPence(total, sym),
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = FontWeight.ExtraBold,
                    color = TidyNavyDeep
                )
            }

            val splitTrackColor = TidyTrackNeutral
            val splitSpendColor = TidyPrimaryText
            val splitGiveColor = TidyOrangeText
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(CircleShape)
            ) {
                drawRect(color = splitTrackColor)
                if (total > 0L) {
                    val spendW = size.width * spendFrac
                    val saveW = size.width * saveFrac
                    val giveW = size.width * giveFrac
                    if (spendW > 0f) {
                        drawRect(color = splitSpendColor, topLeft = Offset.Zero, size = Size(spendW, size.height))
                    }
                    if (saveW > 0f) {
                        drawRect(color = TidyEmerald, topLeft = Offset(spendW, 0f), size = Size(saveW, size.height))
                    }
                    if (giveW > 0f) {
                        drawRect(color = splitGiveColor, topLeft = Offset(spendW + saveW, 0f), size = Size(giveW, size.height))
                    }
                }
            }

            val isLargeFont = LocalDensity.current.fontScale >= 1.25f
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth < 300.dp || isLargeFont) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BucketLegendPill("Spend", formatCurrencyPence(snapshot.totalSpendPence, sym), TidyPrimaryText, Modifier.fillMaxWidth())
                        BucketLegendPill("Save Vault", formatCurrencyPence(snapshot.totalSavePence, sym), TidyEmerald, Modifier.fillMaxWidth())
                        BucketLegendPill("Give Jar", formatCurrencyPence(snapshot.totalGivePence, sym), TidyOrangeText, Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BucketLegendPill("Spend", formatCurrencyPence(snapshot.totalSpendPence, sym), TidyPrimaryText, Modifier.weight(1f).fillMaxHeight())
                        BucketLegendPill("Save Vault", formatCurrencyPence(snapshot.totalSavePence, sym), TidyEmerald, Modifier.weight(1f).fillMaxHeight())
                        BucketLegendPill("Give Jar", formatCurrencyPence(snapshot.totalGivePence, sym), TidyOrangeText, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }

            if (snapshot.interestAndMatchBonusPence > 0L) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TidyEmeraldContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = TidyEmerald, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Vault interest & parent match earned: ${formatCurrencyPence(snapshot.interestAndMatchBonusPence, sym)}",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            color = TidyEmeraldOnContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BucketLegendPill(
    label: String,
    amount: String,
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
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TidyTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = amount,
                style = MaterialTheme.typography.labelLarge.tabular(),
                fontWeight = FontWeight.Bold,
                color = TidyNavyDeep,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChildWeeklyReportCard(
    row: ChildWeeklyReportRow,
    currencySymbol: String
) {
    val capFrac = if (row.weeklyCapPence > 0L) {
        (row.weeklyEarnedPence.toFloat() / row.weeklyCapPence.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardWhite,
        shadowElevation = TidyTokens.SubCardElevation,
        border = BorderStroke(1.dp, TidyOutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("insights_child_report_${row.child.id}")
    ) {
        Column(
            modifier = Modifier.padding(TidyTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ChildAvatarCircle(
                    initial = row.child.displayInitial,
                    colorHex = row.child.avatarColorHex,
                    size = 42.dp,
                    childId = row.child.id
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = row.child.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TidyNavyDeep,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        StatusPill(
                            label = row.child.ageModeEnum.shortLabel,
                            containerColor = StatusSkyContainer,
                            contentColor = StatusSkyText
                        )
                    }
                    Text(
                        text = "${formatCurrencyPence(row.weeklyEarnedPence, currencySymbol)} earned this week",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = TidyTextSecondary
                    )
                }
                StatusPill(
                    label = row.statusLabel,
                    containerColor = if (row.isUnlocked) TidyEmeraldContainer else StatusAmberContainer,
                    contentColor = if (row.isUnlocked) TidyEmeraldOnContainer else StatusAmberText
                )
            }

            if (row.weeklyCapPence > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(TidyTrackNeutral)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(capFrac.coerceAtLeast(if (row.weeklyEarnedPence > 0L) 0.06f else 0f))
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(if (row.isUnlocked) TidyEmerald else TidyPrimaryText)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportStatChip("Habits ${row.habitDaysCompleted}/${row.unlockDaysRequired}d")
                ReportStatChip("Streak ${row.streakDays}d")
                ReportStatChip("Chores ${row.choresApprovedThisWeek}")
                ReportStatChip("Badges ${row.earnedBadgeCount}")
                if (row.savePence > 0L) {
                    ReportStatChip("Saved ${formatCurrencyPence(row.savePence, currencySymbol)}")
                }
            }
        }
    }
}

@Composable
private fun ReportStatChip(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TidySurfaceSubtle,
        border = BorderStroke(0.8.dp, TidyOutlineSubtle)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = TidyTextPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
