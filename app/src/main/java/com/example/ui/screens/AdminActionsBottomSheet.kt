package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.TidyGroupedCard
import com.example.ui.components.TidyGroupedDivider
import com.example.ui.components.TidyGroupedNavigationRow
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyHairline
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextSecondary

private val GROUP_ROW_DIVIDER_INDENT = 64.dp

/**
 * Native Material 3 / Apple HIG inset-grouped overflow sheet for Admin HQ.
 * Groups session controls, household controls, daily utilities, and guidance
 * with 16.dp inter-group spacing and 0.5.dp inset hairlines.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdminActionsBottomSheet(
    familyName: String,
    lockedChildName: String?,
    onDismiss: () -> Unit,
    onOpenDeviceLockdown: () -> Unit,
    onOpenHouseholdSettings: () -> Unit,
    onOpenEveningSignOff: () -> Unit,
    onOpenCardSpend: () -> Unit,
    onOpenGiftMoney: () -> Unit,
    onOpenFairSpinner: () -> Unit,
    onOpenLogIssue: () -> Unit,
    onOpenSpotCheck: () -> Unit,
    onOpenFeedback: () -> Unit,
    onReplayAdminTour: () -> Unit,
    activeChildName: String? = null,
    onViewAsChild: (() -> Unit)? = null,
    onLockAndHandBack: (() -> Unit)? = null
) {
    val haptics = rememberTidyHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun trigger(action: () -> Unit) {
        haptics.tick()
        onDismiss()
        action()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 640.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = TidyCanvas,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = TidyOutlineSubtle) },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = Modifier.testTag("admin_actions_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Admin HQ Menu",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = familyName.ifBlank { "Family Household" },
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                }
                IconButton(
                    onClick = {
                        haptics.tick()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("close_admin_actions_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Admin HQ Menu",
                        tint = TidyNavyDeep
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = TidyHairline)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .testTag("admin_actions_sheet_list"),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Section 1: Household & Device Controls
                AdminActionGroupSection(title = "Household & Device Controls") {
                    TidyGroupedCard {
                        TidyGroupedNavigationRow(
                            title = "Kid-Device Lockdown",
                            subtitle = if (!lockedChildName.isNullOrBlank()) {
                                "Locked to $lockedChildName"
                            } else {
                                "Shared family device"
                            },
                            icon = Icons.Rounded.PhoneAndroid,
                            iconTint = if (!lockedChildName.isNullOrBlank()) TidyPrimaryText else TidyTextSecondary,
                            iconContainerColor = if (!lockedChildName.isNullOrBlank()) StatusPurpleContainer else TidySurfaceSubtle,
                            onClick = { trigger(onOpenDeviceLockdown) },
                            testTag = "admin_device_lockdown_menu"
                        )
                        TidyGroupedDivider(startIndent = GROUP_ROW_DIVIDER_INDENT)
                        TidyGroupedNavigationRow(
                            title = "Household Settings",
                            subtitle = "Children, rules, security & backups",
                            icon = Icons.Rounded.Settings,
                            iconTint = TidyPrimaryText,
                            iconContainerColor = StatusPurpleContainer,
                            onClick = { trigger(onOpenHouseholdSettings) },
                            testTag = "admin_settings_menu"
                        )
                    }
                }

                // Section 2: Session & Child View
                if (onViewAsChild != null || onLockAndHandBack != null) {
                    AdminActionGroupSection(title = "Session & Child View") {
                        TidyGroupedCard {
                            if (onViewAsChild != null && !activeChildName.isNullOrBlank()) {
                                TidyGroupedNavigationRow(
                                    title = "View as $activeChildName",
                                    subtitle = "Preview child dashboard and lock Admin HQ",
                                    icon = Icons.Rounded.Visibility,
                                    iconTint = TidyPrimaryText,
                                    iconContainerColor = StatusPurpleContainer,
                                    onClick = { trigger(onViewAsChild) },
                                    testTag = "admin_sheet_view_as_child_menu"
                                )
                                if (onLockAndHandBack != null) {
                                    TidyGroupedDivider(startIndent = GROUP_ROW_DIVIDER_INDENT)
                                }
                            }
                            if (onLockAndHandBack != null) {
                                TidyGroupedNavigationRow(
                                    title = "Hand Back & Lock Admin HQ",
                                    subtitle = "Requires biometrics or PIN to re-enter",
                                    icon = Icons.Rounded.Lock,
                                    iconTint = StatusCoralText,
                                    iconContainerColor = StatusCoralContainer,
                                    onClick = { trigger(onLockAndHandBack) },
                                    testTag = "admin_sheet_lock_menu"
                                )
                            }
                        }
                    }
                }

                // Section 2: Daily Family Utilities
                AdminActionGroupSection(title = "Daily Family Utilities") {
                    TidyGroupedCard {
                        TidyGroupedNavigationRow(
                            title = "1-Tap Evening Sign-Off",
                            subtitle = "Check off tonight's Daily Standards",
                            icon = Icons.Rounded.CheckCircle,
                            iconTint = TidyEmeraldOnContainer,
                            iconContainerColor = TidyEmeraldContainer,
                            onClick = { trigger(onOpenEveningSignOff) },
                            testTag = "admin_bulk_signoff_menu"
                        )
                        TidyGroupedDivider(startIndent = GROUP_ROW_DIVIDER_INDENT)
                        TidyGroupedNavigationRow(
                            title = "Log Card Spend",
                            icon = Icons.Rounded.Payments,
                            iconTint = TidyPrimaryText,
                            iconContainerColor = StatusPurpleContainer,
                            onClick = { trigger(onOpenCardSpend) },
                            testTag = "admin_card_spend_menu"
                        )
                        TidyGroupedDivider(startIndent = GROUP_ROW_DIVIDER_INDENT)
                        TidyGroupedNavigationRow(
                            title = "Add Gift / Tooth Fairy",
                            icon = Icons.Rounded.CardGiftcard,
                            iconTint = TidyEmeraldOnContainer,
                            iconContainerColor = TidyEmeraldContainer,
                            onClick = { trigger(onOpenGiftMoney) },
                            testTag = "admin_gift_money_menu"
                        )
                        TidyGroupedDivider(startIndent = GROUP_ROW_DIVIDER_INDENT)
                        TidyGroupedNavigationRow(
                            title = "Fair Turn Spinner",
                            icon = Icons.Rounded.AutoAwesome,
                            iconTint = TidyPrimaryText,
                            iconContainerColor = StatusPurpleContainer,
                            onClick = { trigger(onOpenFairSpinner) },
                            testTag = "admin_fair_spinner_menu"
                        )
                        TidyGroupedDivider(startIndent = GROUP_ROW_DIVIDER_INDENT)
                        TidyGroupedNavigationRow(
                            title = "Log Issue",
                            icon = Icons.Rounded.WarningAmber,
                            iconTint = StatusCoralText,
                            iconContainerColor = StatusCoralContainer,
                            onClick = { trigger(onOpenLogIssue) },
                            testTag = "admin_log_issue_button"
                        )
                        TidyGroupedDivider(startIndent = GROUP_ROW_DIVIDER_INDENT)
                        TidyGroupedNavigationRow(
                            title = "Spot Check",
                            icon = Icons.Rounded.CameraAlt,
                            iconTint = StatusSkyText,
                            iconContainerColor = StatusSkyContainer,
                            onClick = { trigger(onOpenSpotCheck) },
                            testTag = "admin_spot_check_button"
                        )
                    }
                }

                // Section 3: Support & Guidance
                AdminActionGroupSection(title = "Support & Guidance") {
                    TidyGroupedCard {
                        TidyGroupedNavigationRow(
                            title = "Send Feedback & Ideas",
                            icon = Icons.Rounded.Feedback,
                            iconTint = TidyPrimaryText,
                            iconContainerColor = StatusPurpleContainer,
                            onClick = { trigger(onOpenFeedback) },
                            testTag = "admin_feedback_menu"
                        )
                        TidyGroupedDivider(startIndent = GROUP_ROW_DIVIDER_INDENT)
                        TidyGroupedNavigationRow(
                            title = "Replay Admin HQ Tour",
                            icon = Icons.Rounded.PlayCircleOutline,
                            iconTint = TidyPrimaryText,
                            iconContainerColor = StatusPurpleContainer,
                            onClick = { trigger(onReplayAdminTour) },
                            testTag = "admin_replay_tour_menu"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminActionGroupSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = TidyTextSecondary,
            modifier = Modifier
                .padding(horizontal = 6.dp)
                .semantics { heading() }
        )
        content()
    }
}
