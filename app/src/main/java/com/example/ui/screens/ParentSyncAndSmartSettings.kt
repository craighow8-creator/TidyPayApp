package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WarningAmber
import com.example.ui.components.TidySheetDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.ChildProfile
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.RolloverCalculator
import com.example.data.TidyPayEconomics
import com.example.data.cloud.CloudSessionState
import com.example.data.cloud.ResetHouseholdUiState
import com.example.notifications.SmartReminderEngine
import com.example.notifications.TidyPayReminderManager
import com.example.ui.components.CollapsibleSettingsHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyCard
import com.example.ui.components.TidyChipRow
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidySwitch
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.components.tidyHorizontalEdgeFade
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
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
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTrackNeutral
import java.util.Locale
import com.example.ui.theme.TidyPrimaryText
import androidx.compose.foundation.shape.CircleShape

@Composable
fun LocalHouseholdInfoCard(
    settings: FamilySettings,
    childCount: Int
) {
    TidyCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Storage, contentDescription = null, tint = TidyPrimaryText)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = settings.familyName.ifBlank { "Local Family Household" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep
                    )
                    Text(
                        text = "On-device · $childCount ${if (childCount == 1) "child" else "children"} · Zero cloud fees",
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                }
            }
            Text(
                text = "Balances, chores, daily standards, and proof photos stay privately on this device with no sign-in or subscriptions.",
                style = MaterialTheme.typography.bodySmall,
                color = TidyTextSecondary
            )
        }
    }
}

@Composable
fun SmartRemindersCard(
    settings: FamilySettings,
    children: List<ChildProfile> = emptyList(),
    onSaveReminders: (Boolean, Long, Long, Boolean) -> Unit = { _, _, _, _ -> },
    onSaveSmartReminders: ((
        remindersEnabled: Boolean,
        morningHour: Long,
        eveningHour: Long,
        paydayEnabled: Boolean,
        approvalAlertsEnabled: Boolean,
        dueSoonAlertsEnabled: Boolean,
        quietHoursEnabled: Boolean,
        quietStartHour: Long,
        quietEndHour: Long,
        mutedChildIds: List<String>
    ) -> Unit)? = null,
    onSendTestReminder: () -> Unit = {},
    onShowMessage: (String) -> Unit,
    initialExpanded: Boolean = true
) {
    val context = LocalContext.current
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    var expanded by remember { mutableStateOf(initialExpanded) }
    var remindersEnabled by remember(settings.remindersEnabled) { mutableStateOf(settings.remindersEnabled) }
    var morningHour by remember(settings.morningReminderHour) { mutableLongStateOf(settings.morningReminderHour.coerceIn(5L, 11L)) }
    var eveningHour by remember(settings.eveningReminderHour) { mutableLongStateOf(settings.eveningReminderHour.coerceIn(15L, 22L)) }
    var paydayEnabled by remember(settings.paydayReminderEnabled) { mutableStateOf(settings.paydayReminderEnabled) }
    var approvalAlertsEnabled by remember(settings.approvalAlertsEnabled) { mutableStateOf(settings.approvalAlertsEnabled) }
    var dueSoonEnabled by remember(settings.dueSoonAlertsEnabled) { mutableStateOf(settings.dueSoonAlertsEnabled) }
    var quietHoursEnabled by remember(settings.quietHoursEnabled) { mutableStateOf(settings.quietHoursEnabled) }
    var quietStartHour by remember(settings.quietStartHour) { mutableLongStateOf(settings.quietStartHour.coerceIn(18L, 23L)) }
    var quietEndHour by remember(settings.quietEndHour) { mutableLongStateOf(settings.quietEndHour.coerceIn(5L, 10L)) }
    var mutedChildIds by remember(settings.mutedReminderChildIds) { mutableStateOf(settings.mutedReminderChildIds) }
    var pendingEnableTarget by remember { mutableStateOf<String?>(null) }

    fun persistAll(
        daily: Boolean = remindersEnabled,
        morning: Long = morningHour,
        evening: Long = eveningHour,
        payday: Boolean = paydayEnabled,
        approvals: Boolean = approvalAlertsEnabled,
        dueSoon: Boolean = dueSoonEnabled,
        quiet: Boolean = quietHoursEnabled,
        qStart: Long = quietStartHour,
        qEnd: Long = quietEndHour,
        muted: List<String> = mutedChildIds
    ) {
        if (onSaveSmartReminders != null) {
            onSaveSmartReminders(daily, morning, evening, payday, approvals, dueSoon, quiet, qStart, qEnd, muted)
        } else {
            onSaveReminders(daily, morning, evening, payday)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            when (pendingEnableTarget) {
                "daily" -> {
                    remindersEnabled = true
                    persistAll(daily = true)
                }
                "payday" -> {
                    paydayEnabled = true
                    persistAll(payday = true)
                }
                "approvals" -> {
                    approvalAlertsEnabled = true
                    persistAll(approvals = true)
                }
                "due_soon" -> {
                    dueSoonEnabled = true
                    persistAll(dueSoon = true)
                }
                "test" -> onSendTestReminder()
            }
        } else {
            onShowMessage("Notification permission denied. Enable notifications in Android Settings to receive alerts.")
        }
        pendingEnableTarget = null
    }

    fun requestOrApply(target: String, turnOn: Boolean) {
        if (!turnOn && target != "test") {
            when (target) {
                "daily" -> { remindersEnabled = false; persistAll(daily = false) }
                "payday" -> { paydayEnabled = false; persistAll(payday = false) }
                "approvals" -> { approvalAlertsEnabled = false; persistAll(approvals = false) }
                "due_soon" -> { dueSoonEnabled = false; persistAll(dueSoon = false) }
            }
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !TidyPayReminderManager.hasNotificationPermission(context)
        ) {
            pendingEnableTarget = target
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            when (target) {
                "daily" -> { remindersEnabled = true; persistAll(daily = true) }
                "payday" -> { paydayEnabled = true; persistAll(payday = true) }
                "approvals" -> { approvalAlertsEnabled = true; persistAll(approvals = true) }
                "due_soon" -> { dueSoonEnabled = true; persistAll(dueSoon = true) }
                "test" -> onSendTestReminder()
            }
        }
    }

    val anyActive = remindersEnabled || paydayEnabled || approvalAlertsEnabled || dueSoonEnabled
    val statusLabel = when {
        !anyActive -> "Paused"
        quietHoursEnabled -> "Quiet ${SmartReminderEngine.formatHourLabel(quietStartHour.toInt()).replace(":00 ", "")}–${SmartReminderEngine.formatHourLabel(quietEndHour.toInt()).replace(":00 ", "")}"
        else -> "Active"
    }

    TidyCard(modifier = Modifier.testTag("smart_reminders_card")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CollapsibleSettingsHeader(
                title = "Smart Reminders & Alerts",
                subtitle = "On-device nudges, payday alerts & bedtime quiet hours",
                icon = Icons.Rounded.NotificationsActive,
                iconTint = TidyPrimaryText,
                iconBg = StatusPurpleContainer,
                expanded = expanded,
                onToggle = { expanded = !expanded },
                testTag = "smart_reminders_collapse_header",
                badge = {
                    StatusPill(
                        label = statusLabel,
                        containerColor = when {
                            !anyActive -> TidySurfaceSubtle
                            quietHoursEnabled -> StatusPurpleContainer
                            else -> TidyEmeraldContainer
                        },
                        contentColor = when {
                            !anyActive -> TidyTextMuted
                            quietHoursEnabled -> StatusPurpleText
                            else -> TidyEmeraldOnContainer
                        },
                        modifier = Modifier.testTag("smart_reminders_status_pill")
                    )
                }
            )

            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) EnterTransition.None else expandVertically() + fadeIn(),
                exit = if (reducedMotion) ExitTransition.None else shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Smart on-device ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} nudges that auto-skip finished days and school holidays, plus instant alerts when kids submit chores or request ${com.example.TidyTerms.TERM_REWARDS_LOWER}.",
                style = MaterialTheme.typography.bodySmall,
                color = TidyTextSecondary
            )

            // 1. Daily Standards Reminders
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${com.example.TidyTerms.TERM_DAILY_STANDARDS} Nudges", style = MaterialTheme.typography.titleSmall)
                    Text("Personalized morning & evening check-ins before midnight", style = MaterialTheme.typography.bodySmall, color = TidyTextSecondary)
                }
                TidySwitch(
                    checked = remindersEnabled,
                    onCheckedChange = { requestOrApply("daily", it) },
                    modifier = Modifier.testTag("toggle_daily_reminders_switch")
                )
            }

            if (remindersEnabled) {
                Text("Morning Check-In Time", style = MaterialTheme.typography.labelMedium, color = TidyTextSecondary)
                TidyChipRow {
                    listOf(7L to "7:00 AM", 8L to "8:00 AM", 9L to "9:00 AM").forEach { (hr, label) ->
                        TidyFilterChip(
                            selected = morningHour == hr,
                            onClick = {
                                haptics.tick()
                                morningHour = hr
                                persistAll(morning = hr)
                            },
                            label = label
                        )
                    }
                }
                Text("Evening Wrap-Up Time", style = MaterialTheme.typography.labelMedium, color = TidyTextSecondary)
                TidyChipRow {
                    listOf(18L to "6:00 PM", 19L to "7:00 PM", 20L to "8:00 PM").forEach { (hr, label) ->
                        TidyFilterChip(
                            selected = eveningHour == hr,
                            onClick = {
                                haptics.tick()
                                eveningHour = hr
                                persistAll(evening = hr)
                            },
                            label = label
                        )
                    }
                }
            }

            // 2. Due-Soon Chore Alerts
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Due-Soon Chore Alerts", style = MaterialTheme.typography.titleSmall)
                    Text("4:00 PM summary when scheduled chores are due within 24h or overdue", style = MaterialTheme.typography.bodySmall, color = TidyTextSecondary)
                }
                TidySwitch(
                    checked = dueSoonEnabled,
                    onCheckedChange = { requestOrApply("due_soon", it) },
                    modifier = Modifier.testTag("toggle_due_soon_reminders_switch")
                )
            }

            // 3. Instant Parent Approval Alerts
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Parent Approval Alerts", style = MaterialTheme.typography.titleSmall)
                    Text("Instant ping when a child submits a chore, reward, spot check, or appeal", style = MaterialTheme.typography.bodySmall, color = TidyTextSecondary)
                }
                TidySwitch(
                    checked = approvalAlertsEnabled,
                    onCheckedChange = { requestOrApply("approvals", it) },
                    modifier = Modifier.testTag("toggle_approval_alerts_switch")
                )
            }

            // 4. Payday Alert
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Payday Alert (${settings.payoutScheduleEnum.displayName})", style = MaterialTheme.typography.titleSmall)
                    Text(
                        TidyPayEconomics.paydayScheduleSubtitle(settings.payoutScheduleEnum),
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                }
                TidySwitch(
                    checked = paydayEnabled,
                    onCheckedChange = { requestOrApply("payday", it) },
                    modifier = Modifier.testTag("toggle_payday_reminders_switch")
                )
            }

            HorizontalDivider(color = TidyOutlineSubtle)

            // 5. Quiet Hours (Bedtime Do Not Disturb)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = StatusPurpleText, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Quiet Hours (Bedtime DND)", style = MaterialTheme.typography.titleSmall)
                    Text("Silence alerts overnight so notifications never interrupt sleep", style = MaterialTheme.typography.bodySmall, color = TidyTextSecondary)
                }
                TidySwitch(
                    checked = quietHoursEnabled,
                    onCheckedChange = { enabled ->
                        quietHoursEnabled = enabled
                        persistAll(quiet = enabled)
                    },
                    modifier = Modifier.testTag("toggle_quiet_hours_switch")
                )
            }

            if (quietHoursEnabled) {
                Text("Quiet Starts", style = MaterialTheme.typography.labelMedium, color = TidyTextSecondary)
                TidyChipRow {
                    listOf(20L to "8:00 PM", 21L to "9:00 PM", 22L to "10:00 PM").forEach { (hr, label) ->
                        TidyFilterChip(
                            selected = quietStartHour == hr,
                            onClick = {
                                haptics.tick()
                                quietStartHour = hr
                                persistAll(qStart = hr)
                            },
                            label = label,
                            modifier = Modifier.testTag("quiet_start_$hr")
                        )
                    }
                }
                Text("Quiet Ends", style = MaterialTheme.typography.labelMedium, color = TidyTextSecondary)
                TidyChipRow {
                    listOf(6L to "6:00 AM", 7L to "7:00 AM", 8L to "8:00 AM").forEach { (hr, label) ->
                        TidyFilterChip(
                            selected = quietEndHour == hr,
                            onClick = {
                                haptics.tick()
                                quietEndHour = hr
                                persistAll(qEnd = hr)
                            },
                            label = label,
                            modifier = Modifier.testTag("quiet_end_$hr")
                        )
                    }
                }
            }

            // 6. Per-Child Reminder Toggles
            if (children.isNotEmpty()) {
                HorizontalDivider(color = TidyOutlineSubtle)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Per-Child Reminders", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Tap any child to mute or resume reminders (great for sleepovers or camp).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                    TidyChipRow {
                        children.forEach { child ->
                            val isMuted = child.id in mutedChildIds
                            TidyFilterChip(
                                selected = !isMuted,
                                onClick = {
                                    haptics.tick()
                                    val updated = if (isMuted) {
                                        mutedChildIds.filterNot { it == child.id }
                                    } else {
                                        (mutedChildIds + child.id).distinct()
                                    }
                                    mutedChildIds = updated
                                    persistAll(muted = updated)
                                },
                                label = if (isMuted) "${child.name} (Muted)" else child.name,
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("child_reminder_toggle_${child.id}")
                            )
                        }
                    }
                }
            }

            // 7. Send Test Notification Preview
            OutlinedButton(
                onClick = {
                    haptics.tick()
                    requestOrApply("test", turnOn = true)
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("send_test_notification_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Send Test Notification")
            }
                }
            }
        }
    }
}

@Composable
fun RolloverAndStorageCard(
    settings: FamilySettings,
    proofStorageBytes: Long,
    onRunDailyResetNow: () -> Unit,
    onClearProofPhotos: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    var expanded by remember { mutableStateOf(false) }
    val lastDaily = settings.lastDailyResetDate.ifBlank { RolloverCalculator.formatIsoDateKey() }
    val lastWeek = settings.lastWeeklyResetKey.ifBlank { RolloverCalculator.formatIsoWeekKey() }
    val maxBytes = LocalProofStore.MAX_PROOF_DIR_BYTES.toFloat()
    val usedRatio = (proofStorageBytes.toFloat() / maxBytes).coerceIn(0f, 1f)
    val usedMbText = String.format(Locale.UK, "%.2f MB", proofStorageBytes / (1024.0 * 1024.0))
    val capMbText = String.format(Locale.UK, "%.0f MB", LocalProofStore.MAX_PROOF_DIR_BYTES / (1024.0 * 1024.0))

    TidyCard(modifier = Modifier.testTag("rollover_storage_card")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CollapsibleSettingsHeader(
                title = "Rollovers & Photo Storage",
                subtitle = "Last reset $lastDaily · Cache $usedMbText / $capMbText",
                icon = Icons.Rounded.Autorenew,
                iconTint = TidyEmerald,
                iconBg = TidyEmeraldContainer,
                expanded = expanded,
                onToggle = { expanded = !expanded },
                testTag = "rollover_storage_collapse_header"
            )

            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) EnterTransition.None else expandVertically() + fadeIn(),
                exit = if (reducedMotion) ExitTransition.None else shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TidyCanvas,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Daily Rollover: Active (last checked $lastDaily)",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = TidyNavyDeep
                            )
                            Text(
                                "Weekly Rollover: Active ($lastWeek)",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = TidyTextSecondary
                            )
                            Text(
                                "${com.example.TidyTerms.TERM_DAILY_STANDARDS} refresh automatically each morning while preserving monthly ${com.example.TidyTerms.TERM_STANDARDS_HISTORY_LOWER}, and weekly Standards Unlock counters and earning caps reset every Monday.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            haptics.confirm()
                            onRunDailyResetNow()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("manual_daily_reset_button")
                    ) {
                        Icon(Icons.Rounded.Autorenew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Today's Standards Checklist Now")
                    }

                    HorizontalDivider(color = TidyOutlineSubtle)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = TidyPrimaryText)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Local Proof Photos Cache", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "$usedMbText used of $capMbText limit (oldest photos auto-trimmed safely)",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = TidyTextSecondary
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { usedRatio },
                        color = TidyPrimaryText,
                        trackColor = TidyTrackNeutral,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                    )

                    OutlinedButton(
                        onClick = {
                            haptics.confirm()
                            onClearProofPhotos()
                        },
                        enabled = proofStorageBytes > 0L,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("clear_proof_photos_button")
                    ) {
                        Text("Clear Cached Proof Photos")
                    }
                }
            }
        }
    }
}

@Composable
fun DangerZoneCard(
    cloudSession: CloudSessionState = CloudSessionState(),
    driveBackupEnabled: Boolean = false,
    resetState: ResetHouseholdUiState = ResetHouseholdUiState.Idle,
    onLockAdminHq: () -> Unit,
    onClearResetError: () -> Unit = {},
    onResetAllFamilyData: (deleteDriveBackup: Boolean, onResetSuccess: () -> Unit) -> Unit
) {
    val haptics = rememberTidyHaptics()
    var showResetDialog by remember { mutableStateOf(false) }
    var confirmInput by remember { mutableStateOf("") }
    var deleteDriveBackup by remember { mutableStateOf(false) }

    val isChildDevice = cloudSession.role == "child"
    val isSignedOutCloudLinked = !isChildDevice && !cloudSession.isSignedIn && cloudSession.hasPreviousCloudLink
    val isCloudLinked = cloudSession.isLinkedToHousehold && !isChildDevice
    val isCreator = isCloudLinked && cloudSession.isHouseholdOwner
    val isCoParent = isCloudLinked && !cloudSession.isHouseholdOwner
    val isResetting = resetState is ResetHouseholdUiState.InProgress
    val isResetError = resetState is ResetHouseholdUiState.Error

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = StatusCoralContainer.copy(alpha = 0.28f),
        shadowElevation = 2.dp,
        border = BorderStroke(1.2.dp, StatusCoralText.copy(alpha = 0.42f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parent_danger_zone_card")
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusCoralText)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Danger Zone",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = StatusCoralText,
                    modifier = Modifier.semantics { heading() }
                )
            }
            Text(
                text = when {
                    isChildDevice ->
                        "Lock Admin HQ when handing the phone back. Household reset and Cloud Sync controls are managed on a parent device."
                    isSignedOutCloudLinked ->
                        "This device was linked to Cloud Sync, but your Google account is currently signed out. Sign in under Cloud Sync above before resetting so Cloud Sync can cleanly delete or unlink your household."
                    isCreator ->
                        "Lock Admin HQ when handing the phone back, or permanently delete your Cloud Sync household, revoke linked child devices, and erase all local records to start fresh."
                    isCoParent ->
                        "Lock Admin HQ when handing the phone back, or unlink this co-parent device from Cloud Sync and erase local records on this phone."
                    else ->
                        "Lock Admin HQ when handing the phone back, or permanently erase all local profiles, chores, rewards, balances, and proof photos to start fresh."
                },
                style = MaterialTheme.typography.bodySmall,
                color = TidyTextSecondary
            )

            OutlinedButton(
                onClick = {
                    haptics.tick()
                    onLockAdminHq()
                },
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("danger_zone_lock_button")
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Lock & Exit Admin HQ", textAlign = TextAlign.Center)
            }

            if (!isChildDevice) {
                Button(
                    onClick = {
                        haptics.tick()
                        confirmInput = ""
                        deleteDriveBackup = false
                        onClearResetError()
                        showResetDialog = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCoralText),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("danger_zone_reset_button")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isSignedOutCloudLinked -> "Sign In Required Before Reset"
                            isCreator -> "Reset Local & Cloud Sync Household"
                            isCoParent -> "Unlink & Reset This Device"
                            else -> "Reset All Local Family Data"
                        },
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (!isChildDevice && showResetDialog) {
        val resetConfirmed = confirmInput.trim().equals("RESET", ignoreCase = true)
        TidySheetDialog(
            onDismissRequest = {
                if (!isResetting) {
                    onClearResetError()
                    showResetDialog = false
                }
            },
            modifier = Modifier.testTag("danger_zone_reset_dialog"),
            icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusCoralText) },
            title = {
                Text(
                    text = when {
                        isSignedOutCloudLinked -> "Sign In to Google First"
                        isCreator -> "Reset Household Everywhere?"
                        isCoParent -> "Unlink & Reset This Device?"
                        else -> "Reset All Local Family Data?"
                    },
                    modifier = Modifier.semantics { heading() }
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = when {
                            isSignedOutCloudLinked ->
                                "This device was previously linked to Cloud Sync, and your Google account is currently signed out. Sign in with Google in the Cloud Sync card above first so Cloud Sync can cleanly delete or unlink your household before wiping local data."
                            isCreator ->
                                "This wipes all local household data on this device, permanently deletes the shared household record, ledger, and invites in Cloud Sync, signs out your parent Google account, and revokes linked child devices so they can no longer sync."
                            isCoParent ->
                                "This unlinks your co-parent device from Cloud Sync, signs out your Google account, and erases all local household data on this phone. Because you did not create the household, the creator's Cloud Sync household and other family devices stay intact."
                            else ->
                                "This permanently deletes all child profiles, balances, chores, daily standards, rewards, ledger history, Parent PIN, and cached proof photos on this device, and returns you to first-time setup."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )

                    if (isSignedOutCloudLinked) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusCoralContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, StatusCoralText.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reset_sign_in_required_banner")
                        ) {
                            Text(
                                text = "Local reset is blocked while signed out so your Cloud Sync household isn't left orphaned or still attached to this phone's account.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyNavyDeep,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (isCreator) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusCoralContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, StatusCoralText.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "The app stays installed on linked child phones until removed manually. Any child device with cached local data enters a disconnected locked state prompting them to reset locally or re-link with a new code.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyNavyDeep,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TidySurfaceSubtle,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .toggleable(
                                        value = deleteDriveBackup,
                                        enabled = !isResetting,
                                        role = Role.Switch,
                                        onValueChange = { nextChecked ->
                                            haptics.tick()
                                            deleteDriveBackup = nextChecked
                                        }
                                    )
                                    .padding(vertical = 4.dp)
                                    .testTag("reset_delete_drive_switch"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Also delete Google Drive backup",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TidyNavyDeep
                                    )
                                    Text(
                                        text = if (driveBackupEnabled) {
                                            "Leave off to preserve your optional Google Drive snapshot."
                                        } else {
                                            "Off by default—only removes a hidden Drive snapshot if one exists."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TidyTextSecondary
                                    )
                                }
                                TidySwitch(
                                    checked = deleteDriveBackup,
                                    onCheckedChange = null,
                                    enabled = !isResetting,
                                    activeTrackColor = StatusCoralText
                                )
                            }
                            HorizontalDivider(color = TidyOutlineSubtle)
                            Text(
                                text = "Saved backup files (tidypay_vault_backup.tidypay.json or tidypay_vault_backup.json) in phone storage remain separate unless you delete them manually.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TidyTextMuted
                            )
                        }
                    }

                    if (resetState is ResetHouseholdUiState.InProgress) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TidySurfaceSubtle,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reset_progress_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = StatusCoralText,
                                    trackColor = TidyTrackNeutral
                                )
                                Text(
                                    text = resetState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyNavyDeep
                                )
                            }
                        }
                    }

                    if (resetState is ResetHouseholdUiState.Error) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusCoralContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reset_error_banner")
                        ) {
                            Text(
                                text = resetState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusCoralText,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = confirmInput,
                        onValueChange = { confirmInput = it.take(12) },
                        enabled = !isResetting,
                        singleLine = true,
                        label = { Text("Type RESET to confirm") },
                        placeholder = { Text("RESET") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reset_confirmation_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.error()
                        onResetAllFamilyData(deleteDriveBackup) {
                            showResetDialog = false
                            confirmInput = ""
                        }
                    },
                    enabled = !isSignedOutCloudLinked && resetConfirmed && !isResetting,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCoralText),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_reset_all_data_button")
                ) {
                    Text(
                        text = when {
                            isResetError -> "Retry Reset"
                            isCreator -> "Erase Household"
                            isCoParent -> "Unlink & Reset"
                            else -> "Erase Everything"
                        },
                        textAlign = TextAlign.Center
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        haptics.tick()
                        onClearResetError()
                        showResetDialog = false
                    },
                    enabled = !isResetting,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = TidyPrimaryText)
                }
            }
        )
    }
}
