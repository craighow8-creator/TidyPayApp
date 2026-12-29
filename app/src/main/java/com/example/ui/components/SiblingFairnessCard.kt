package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreRotationEngine
import com.example.data.FairnessLevel
import com.example.data.WalletTransaction
import com.example.data.formatCurrencyPence
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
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
import androidx.compose.foundation.shape.CircleShape

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SiblingFairnessCard(
    children: List<ChildProfile>,
    chores: List<ChoreJob>,
    transactions: List<WalletTransaction>,
    currencySymbol: String,
    onRotateAll: () -> Unit,
    onAutoBalance: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (children.size < 2) return

    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    val snapshot = remember(children, chores, transactions) {
        ChoreRotationEngine.computeFairnessSnapshot(
            children = children,
            chores = chores,
            transactions = transactions
        )
    }

    val (pillBg, pillFg) = when (snapshot.level) {
        FairnessLevel.BALANCED -> TidyEmeraldContainer to TidyEmeraldOnContainer
        FairnessLevel.SLIGHT_IMBALANCE -> StatusAmberContainer to StatusAmberText
        FairnessLevel.NEEDS_REBALANCE -> StatusCoralContainer to StatusCoralText
        FairnessLevel.NOT_APPLICABLE -> StatusPurpleContainer to StatusPurpleText
    }

    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardWhite,
        border = BorderStroke(1.dp, TidyOutlineSubtle),
        shadowElevation = TidyTokens.CardElevation,
        modifier = modifier
            .fillMaxWidth()
            .testTag("sibling_fairness_card")
    ) {
        Column(
            modifier = Modifier.padding(TidyTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f, fill = true)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(StatusPurpleContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Balance,
                            contentDescription = null,
                            tint = StatusPurpleText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Fairness & Auto-Rotation",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TidyNavyDeep,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = if (snapshot.rotatingChoreCount > 0) {
                                "${snapshot.rotatingChoreCount} rotating ${if (snapshot.rotatingChoreCount == 1) "chore" else "chores"} active"
                            } else {
                                "Sibling workload distribution"
                            },
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = TidyTextMuted
                        )
                    }
                }
                StatusPill(
                    label = "${snapshot.fairnessScorePercent}% · ${snapshot.level.label}",
                    containerColor = pillBg,
                    contentColor = pillFg,
                    modifier = Modifier.testTag("fairness_status_pill")
                )
            }

            // Per-sibling load bars
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                snapshot.metrics.forEach { metric ->
                    val targetProgress = (metric.loadSharePercent / 100f).coerceIn(0f, 1f)
                    val animatedProgress by animateFloatAsState(
                        targetValue = targetProgress,
                        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                        label = "fairness_bar_${metric.child.id}"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(end = 8.dp)
                            ) {
                                ChildAvatarCircle(
                                    initial = metric.child.displayInitial,
                                    colorHex = metric.child.avatarColorHex,
                                    size = 26.dp,
                                    childId = metric.child.id
                                )
                                Text(
                                    text = metric.child.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TidyTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (metric.rotatingChoreCount > 0) {
                                    Text(
                                        text = "(${metric.rotatingChoreCount} rot.)",
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = StatusPurpleText,
                                        maxLines = 1
                                    )
                                }
                            }
                            Text(
                                text = "${metric.assignedChoreCount} jobs · ${metric.estimatedMinutesAssigned}m · ${formatCurrencyPence(metric.potentialEarningsPence, currencySymbol)}",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = FontWeight.Medium,
                                color = TidyTextSecondary,
                                maxLines = 1
                            )
                        }
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            color = parseAvatarColor(metric.child.avatarColorHex),
                            trackColor = TidyTrackNeutral,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape)
                        )
                    }
                }
            }

            // Actionable guidance note
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TidySurfaceSubtle,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = snapshot.suggestion,
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            if (snapshot.rotatingChoreCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            onRotateAll()
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("fairness_rotate_all_button")
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rotate All")
                    }
                    Button(
                        onClick = {
                            haptics.confirm()
                            onAutoBalance()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("fairness_auto_balance_button")
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Auto-Balance")
                    }
                }
            }
        }
    }
}
