package com.example.ui.components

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
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.TidyPayDashboardData
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyHeaderDark
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.widget.TidyPayWidgetSnapshotEngine
import com.example.ui.theme.TidyPrimaryText
import androidx.compose.foundation.shape.CircleShape

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreenWidgetsCard(
    data: TidyPayDashboardData,
    preferredWidgetChildId: String?,
    onSelectWidgetChild: (String?) -> Unit,
    onPinKidWidget: () -> Unit,
    onPinParentWidget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberTidyHaptics()
    val snapshot = remember(data, preferredWidgetChildId) {
        TidyPayWidgetSnapshotEngine.buildSnapshot(
            data = data,
            preferredChildId = preferredWidgetChildId
        )
    }

    TidyCard(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        modifier = modifier.testTag("home_screen_widgets_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StatusSkyContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Widgets,
                    contentDescription = "Home Screen Widgets",
                    tint = StatusSkyText,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Home Screen Widgets",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TidyNavyDeep,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Live kid ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER}, balances & parent approvals",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
            }
            StatusPill(
                label = "Auto-Sync",
                containerColor = TidyEmeraldContainer,
                contentColor = TidyEmeraldOnContainer
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Live Mini Preview of the Kid Progress Widget
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = TidyCardWhite,
            border = BorderStroke(1.dp, TidyOutlineSubtle),
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("widget_live_preview")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(TidyHeaderDark)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = snapshot.childName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("widget_preview_child_name")
                        )
                        Text(
                            text = snapshot.familyName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusPill(
                        label = if (snapshot.streakDays > 0L) "${snapshot.streakDays}d streak" else "Start streak",
                        containerColor = TidyEmeraldContainer,
                        contentColor = TidyEmeraldOnContainer
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = com.example.TidyTerms.TERM_DAILY_STANDARDS,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TidyTextPrimary
                        )
                        Text(
                            text = if (snapshot.habitsTotal > 0) "${snapshot.habitsDone} / ${snapshot.habitsTotal} done" else "No ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} today",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = TidyEmerald
                        )
                    }
                    LinearProgressIndicator(
                        progress = { snapshot.habitsProgressPercent / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape),
                        color = TidyEmerald,
                        trackColor = TidyOutlineSubtle.copy(alpha = 0.6f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TidySurfaceSubtle,
                        border = BorderStroke(1.dp, TidyOutlineSubtle),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            Text(com.example.TidyTerms.TERM_AVAILABLE_BALANCE, style = MaterialTheme.typography.labelSmall, color = TidyTextSecondary)
                            Text(
                                text = snapshot.spendableBalanceLabel,
                                style = MaterialTheme.typography.titleSmall.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TidySurfaceSubtle,
                        border = BorderStroke(1.dp, TidyOutlineSubtle),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            Text("Savings Vault", style = MaterialTheme.typography.labelSmall, color = TidyTextSecondary)
                            Text(
                                text = snapshot.savingsVaultLabel,
                                style = MaterialTheme.typography.titleSmall.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = TidyPrimaryText
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TidySurfaceSubtle,
                    border = BorderStroke(1.dp, TidyOutlineSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (snapshot.hasNextChore) "Next: ${snapshot.nextChoreTitle}" else snapshot.nextChoreTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TidyTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (snapshot.nextChoreRewardLabel.isNotBlank()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = snapshot.nextChoreRewardLabel,
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = TidyEmerald
                            )
                        }
                    }
                }
            }
        }

        if (data.children.size > 1) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Kid Widget tracks:",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = TidyTextSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            TidyChipRow {
                TidyFilterChip(
                    selected = preferredWidgetChildId.isNullOrBlank(),
                    onClick = {
                        haptics.tick()
                        onSelectWidgetChild(null)
                    },
                    label = "Active Child",
                    modifier = Modifier.testTag("widget_child_chip_active")
                )
                data.children.forEach { child ->
                    TidyFilterChip(
                        selected = preferredWidgetChildId == child.id,
                        onClick = {
                            haptics.tick()
                            onSelectWidgetChild(child.id)
                        },
                        label = child.name,
                        modifier = Modifier.testTag("widget_child_chip_${child.id}")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onPinKidWidget,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 48.dp)
                    .testTag("pin_kid_widget_btn")
            ) {
                Icon(Icons.AutoMirrored.Rounded.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Kid Widget")
            }
            OutlinedButton(
                onClick = onPinParentWidget,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 48.dp)
                    .testTag("pin_parent_widget_btn")
            ) {
                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Parent Widget")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Parent Glance shows ${snapshot.pendingApprovalsCount} pending approvals & ${snapshot.householdHabitsDone}/${snapshot.householdHabitsTotal} ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} today.",
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = TidyTextSecondary
        )
    }
}
