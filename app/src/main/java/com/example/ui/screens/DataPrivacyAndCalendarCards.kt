package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import com.example.data.VaultBackupCrypto
import com.example.ui.components.TidySheetDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DayCalendarContext
import com.example.data.DayScheduleType
import com.example.data.FamilySettings
import com.example.data.NearbyUiState
import com.example.data.PairedDevice
import com.example.data.SchoolCalendarEvaluator
import com.example.data.SchoolCalendarRegistry
import com.example.ui.components.CollapsibleSettingsHeader
import com.example.ui.components.QuietEmptyState
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyCard
import com.example.ui.components.TidySwitch
import com.example.ui.components.TidyTextField
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyBlueSurfaceTint
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPillNeutral
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import com.example.ui.theme.TidyPrimaryText
import androidx.compose.foundation.shape.CircleShape

@Composable
fun DataAndPrivacyCard(
    settings: FamilySettings,
    driveBackupBusy: Boolean,
    onToggleCloudBackup: (Boolean) -> Unit,
    onToggleCloudAutoSync: (Boolean) -> Unit,
    onBackupToDriveNow: () -> Unit,
    onRestoreFromDrive: () -> Unit,
    onExportLocalVault: () -> Unit,
    onImportLocalVault: () -> Unit,
    cloudSyncActive: Boolean = false,
    initialExpanded: Boolean = true
) {
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    var expanded by remember { mutableStateOf(initialExpanded) }
    var showDriveRestoreConfirm by remember { mutableStateOf(false) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }

    val lastDriveText = remember(settings.lastCloudBackupEpochMs) {
        if (settings.lastCloudBackupEpochMs > 0L) {
            "Last Drive backup: ${formatShortTimestamp(settings.lastCloudBackupEpochMs)}"
        } else {
            "No Google Drive backup saved yet"
        }
    }

    val lastLocalBackupNote = remember(settings.lastLocalExportEpochMs) {
        if (settings.lastLocalExportEpochMs > 0L) {
            "Last backup saved to phone: ${formatShortTimestamp(settings.lastLocalExportEpochMs)}"
        } else {
            null
        }
    }

    TidyCard(modifier = Modifier.testTag("data_privacy_card")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CollapsibleSettingsHeader(
                title = "Data & Privacy",
                subtitle = if (cloudSyncActive) {
                    "Cloud Sync active · verification photos stay local"
                } else {
                    "Local-first vault with opt-in sync & backups"
                },
                icon = Icons.Rounded.VerifiedUser,
                iconTint = TidyEmerald,
                iconBg = TidyEmeraldContainer,
                expanded = expanded,
                onToggle = { expanded = !expanded },
                testTag = "data_privacy_collapse_header",
                badge = {
                    val pillLabel = when {
                        cloudSyncActive && settings.cloudBackupEnabled -> "Cloud + Drive"
                        cloudSyncActive -> "Cloud On"
                        settings.cloudBackupEnabled -> "Drive On"
                        else -> "Local"
                    }
                    val pillActive = cloudSyncActive || settings.cloudBackupEnabled
                    StatusPill(
                        label = pillLabel,
                        containerColor = if (pillActive) TidyBlueSurfaceTint else TidyEmeraldContainer,
                        contentColor = if (pillActive) TidyPrimaryText else TidyEmeraldOnContainer
                    )
                }
            )

            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) EnterTransition.None else expandVertically() + fadeIn(),
                exit = if (reducedMotion) ExitTransition.None else shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {

            // Local-First Vault Assurance Pill
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidyEmeraldContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, TidyEmerald.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = TidyEmeraldOnContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (cloudSyncActive) "Cloud Sync Connected" else "Local-First Vault Active",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TidyEmeraldOnContainer
                        )
                        Text(
                            text = if (cloudSyncActive) {
                                "Available Balance, Daily Standards, Rewards, and Standards History sync live via Cloud Sync. Verification photos remain strictly local on-device or Nearby Sync."
                            } else {
                                "Available Balance, Daily Standards, Rewards, Standards History, and proof photos stay on-device unless you opt in to Cloud Sync above or Google Drive Backup below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                }
            }

            // Opt-In Google Drive App Data Backup (optional secondary backup, separate from live Cloud Sync)
            val driveContainerColor by animateColorAsState(
                targetValue = if (settings.cloudBackupEnabled) TidyBlueSurfaceTint else TidySurfaceSubtle,
                animationSpec = if (reducedMotion) snap() else tween(durationMillis = 200),
                label = "drive_toggle_container"
            )
            val driveBorderColor by animateColorAsState(
                targetValue = if (settings.cloudBackupEnabled) TidyPrimaryText.copy(alpha = 0.35f) else TidyOutlineSubtle,
                animationSpec = if (reducedMotion) snap() else tween(durationMillis = 200),
                label = "drive_toggle_border"
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = driveContainerColor,
                border = BorderStroke(1.dp, driveBorderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Google Drive Backup",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep
                            )
                            StatusPill(
                                label = if (settings.cloudBackupEnabled) "Active" else "Off",
                                containerColor = if (settings.cloudBackupEnabled) MaterialTheme.colorScheme.primary else TidyPillNeutral,
                                contentColor = if (settings.cloudBackupEnabled) MaterialTheme.colorScheme.onPrimary else TidyTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Optional secondary snapshot in your private Drive app folder, separate from live Cloud Sync. Never required to use TidyPay.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    TidySwitch(
                        checked = settings.cloudBackupEnabled,
                        enabled = !driveBackupBusy,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        onCheckedChange = onToggleCloudBackup,
                        modifier = Modifier.testTag("toggle_drive_backup_switch")
                    )
                }
            }

            AnimatedVisibility(
                visible = settings.cloudBackupEnabled,
                enter = expandVertically() + fadeIn(tween(200)),
                exit = shrinkVertically() + fadeOut(tween(150))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Automatic Backup on Changes",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = TidyTextPrimary
                            )
                            Text(
                                text = lastDriveText,
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary
                            )
                        }
                        TidySwitch(
                            checked = settings.cloudBackupAutoSync,
                            enabled = !driveBackupBusy,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            onCheckedChange = onToggleCloudAutoSync,
                            modifier = Modifier.testTag("toggle_drive_autosync_switch")
                        )
                    }

                    val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.25f
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackDriveButtons = maxWidth < 320.dp || isLargeFont
                        if (stackDriveButtons) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onBackupToDriveNow,
                                    enabled = !driveBackupBusy,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("drive_backup_now_button")
                                ) {
                                    if (driveBackupBusy) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Back Up", textAlign = TextAlign.Center)
                                }

                                OutlinedButton(
                                    onClick = { showDriveRestoreConfirm = true },
                                    enabled = !driveBackupBusy,
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("drive_restore_button")
                                ) {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Restore", textAlign = TextAlign.Center)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onBackupToDriveNow,
                                    enabled = !driveBackupBusy,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("drive_backup_now_button")
                                ) {
                                    if (driveBackupBusy) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Back Up", textAlign = TextAlign.Center)
                                }

                                OutlinedButton(
                                    onClick = { showDriveRestoreConfirm = true },
                                    enabled = !driveBackupBusy,
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("drive_restore_button")
                                ) {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Restore", textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }

            if (!settings.cloudBackupEnabled) {
                TextButton(
                    onClick = {
                        haptics.tick()
                        showDriveRestoreConfirm = true
                    },
                    enabled = !driveBackupBusy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("drive_restore_button")
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore an existing Drive backup")
                }
            }

            HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.7f))

            // Local Phone Backup & Restore (Zero Cloud)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Phone Backup & Restore",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TidyNavyDeep
                )
                Text(
                    text = "Export a passphrase-protected backup of your family vault to phone storage, or restore a previous backup anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
                lastLocalBackupNote?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelSmall,
                        color = TidyTextMuted
                    )
                }
                Button(
                    onClick = onExportLocalVault,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("export_local_vault_button")
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Save a portable backup to your phone",
                        textAlign = TextAlign.Center
                    )
                }

                OutlinedButton(
                    onClick = onImportLocalVault,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("import_local_vault_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Restore backup from phone",
                        textAlign = TextAlign.Center
                    )
                }
            }

            HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.7f))

            // In-App Privacy Policy Viewer Entry
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidySurfaceSubtle,
                border = BorderStroke(1.dp, TidyOutlineSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showPrivacyPolicy = true }
                    .testTag("open_privacy_policy_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TidyEmeraldContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Policy,
                                contentDescription = null,
                                tint = TidyEmeraldOnContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.privacy_policy_row_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TidyNavyDeep
                        )
                        Text(
                            text = stringResource(R.string.privacy_policy_row_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = stringResource(R.string.privacy_policy_open_cd),
                        tint = TidyPrimaryText
                    )
                }
            }
                }
            }
        }
    }

    if (showPrivacyPolicy) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyPolicy = false })
    }

    if (showDriveRestoreConfirm) {
        TidySheetDialog(
            onDismissRequest = { showDriveRestoreConfirm = false },
            icon = { Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = TidyPrimaryText) },
            title = {
                Text(
                    "Restore from Google Drive?",
                    modifier = Modifier.semantics { heading() }
                )
            },
            text = {
                Text(
                    "This replaces the current local ledger on this device with the latest backup stored in your private Google Drive app folder."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.confirm()
                        showDriveRestoreConfirm = false
                        onRestoreFromDrive()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Restore Vault")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        haptics.tick()
                        showDriveRestoreConfirm = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SchoolCalendarSettingsCard(
    settings: FamilySettings,
    dayCalendarContext: DayCalendarContext,
    todayIsoDate: String,
    onSelectRegion: (String) -> Unit,
    onAddInsetDate: (String) -> Unit,
    onRemoveInsetDate: (String) -> Unit
) {
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    var expanded by remember { mutableStateOf(false) }
    var showRegionDialog by remember { mutableStateOf(false) }
    var showInsetDatePicker by remember { mutableStateOf(false) }
    var regionSearch by remember { mutableStateOf("") }

    val activeRegion = remember(settings.schoolCalendarRegionId) {
        SchoolCalendarRegistry.findRegion(settings.schoolCalendarRegionId)
    }
    val nextHoliday = remember(todayIsoDate, settings.schoolCalendarRegionId) {
        SchoolCalendarEvaluator.nextUpcomingHoliday(todayIsoDate, settings.schoolCalendarRegionId)
    }

    val (pillBg, pillText) = when (dayCalendarContext.dayType) {
        DayScheduleType.TERM_TIME -> StatusSkyContainer to StatusSkyText
        DayScheduleType.SCHOOL_HOLIDAY -> StatusAmberContainer to StatusAmberText
        DayScheduleType.INSET_DAY -> StatusPurpleContainer to StatusPurpleText
        DayScheduleType.WEEKEND -> TidyEmeraldContainer to TidyEmeraldOnContainer
    }

    TidyCard(modifier = Modifier.testTag("school_calendar_card")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CollapsibleSettingsHeader(
                title = "School Calendar & INSET Days",
                subtitle = "${activeRegion.name} · ${dayCalendarContext.title}",
                icon = Icons.Rounded.CalendarMonth,
                iconTint = TidyPrimaryText,
                iconBg = StatusPurpleContainer,
                expanded = expanded,
                onToggle = { expanded = !expanded },
                testTag = "school_calendar_collapse_header",
                badge = {
                    StatusPill(
                        label = dayCalendarContext.dayType.badgeLabel,
                        containerColor = pillBg,
                        contentColor = pillText
                    )
                }
            )

            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) EnterTransition.None else expandVertically() + fadeIn(),
                exit = if (reducedMotion) ExitTransition.None else shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {

            // Live contextual status summary
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidyCanvas,
                border = BorderStroke(1.dp, TidyOutlineSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Today: ${dayCalendarContext.title}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TidyNavyDeep
                        )
                        StatusPill(
                            label = dayCalendarContext.dayType.badgeLabel,
                            containerColor = pillBg,
                            contentColor = pillText
                        )
                    }
                    Text(
                        text = dayCalendarContext.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                    nextHoliday?.let { holiday ->
                        Text(
                            text = "Next break: ${holiday.name} (${SchoolCalendarEvaluator.formatReadableIsoDate(holiday.startIso)} – ${SchoolCalendarEvaluator.formatReadableIsoDate(holiday.endIso)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = TidyPrimaryText
                        )
                    }
                }
            }

            // Council / Nation Selector Row
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidySurfaceSubtle,
                border = BorderStroke(1.dp, TidyOutlineSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showRegionDialog = true }
                    .testTag("school_calendar_region_picker")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Local Council / UK Nation",
                            style = MaterialTheme.typography.labelMedium,
                            color = TidyTextMuted
                        )
                        Text(
                            text = activeRegion.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TidyNavyDeep
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Choose school calendar region",
                        tint = TidyPrimaryText
                    )
                }
            }

            HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.7f))

            // Custom INSET Days section
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "School INSET Days",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyNavyDeep
                    )
                    Text(
                        text = "School-only habits hide automatically on dates you add here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                }
            }

            if (settings.customInsetDates.isEmpty()) {
                Text(
                    text = "No custom INSET days added yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextMuted
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    settings.customInsetDates.forEach { iso ->
                        Surface(
                            shape = CircleShape,
                            color = StatusPurpleContainer,
                            border = BorderStroke(1.dp, TidyPrimaryText.copy(alpha = 0.25f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp)
                            ) {
                                Text(
                                    text = SchoolCalendarEvaluator.formatReadableIsoDate(iso),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StatusPurpleText
                                )
                                IconButton(
                                    onClick = { onRemoveInsetDate(iso) },
                                    modifier = Modifier.testTag("remove_inset_date_$iso")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove INSET day $iso",
                                        tint = StatusPurpleText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { showInsetDatePicker = true },
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("add_inset_day_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Custom INSET Day")
            }
                }
            }
        }
    }

    if (showRegionDialog) {
        val filtered = remember(regionSearch) {
            val q = regionSearch.trim().lowercase(Locale.UK)
            if (q.isBlank()) SchoolCalendarRegistry.regions
            else SchoolCalendarRegistry.regions.filter {
                it.name.lowercase(Locale.UK).contains(q) || it.nation.lowercase(Locale.UK).contains(q)
            }
        }
        TidySheetDialog(
            onDismissRequest = { showRegionDialog = false },
            title = {
                Text(
                    "Select Local Council Calendar",
                    modifier = Modifier.semantics { heading() }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TidyTextField(
                        value = regionSearch,
                        onValueChange = { regionSearch = it },
                        label = "Search council or UK nation",
                        placeholder = "e.g., Kent, Scotland, London"
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.id }) { region ->
                            val isSelected = region.id == activeRegion.id
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) StatusPurpleContainer else TidySurfaceSubtle,
                                border = BorderStroke(
                                    width = if (isSelected) 1.2.dp else 0.8.dp,
                                    color = if (isSelected) TidyPrimaryText else TidyOutlineSubtle
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSelectRegion(region.id)
                                        showRegionDialog = false
                                    }
                                    .testTag("select_region_${region.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = region.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = TidyNavyDeep
                                        )
                                        Text(
                                            text = region.nation,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TidyTextMuted
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = TidyPrimaryText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRegionDialog = false }) {
                    Text("Done")
                }
            }
        )
    }

    if (showInsetDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showInsetDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            onAddInsetDate(fmt.format(Date(millis)))
                        }
                        showInsetDatePicker = false
                    }
                ) {
                    Text("Add INSET Day")
                }
            },
            dismissButton = {
                TextButton(onClick = { showInsetDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun LinkedDevicesAndResetCard(
    pairedDevices: List<PairedDevice>,
    nearbyState: NearbyUiState,
    onOpenPairSheet: (PairedDevice?) -> Unit,
    onToggleRemoteResetArmed: (String, Boolean) -> Unit,
    onTriggerImmediateRemoteReset: (PairedDevice) -> Unit,
    onRemovePairedDevice: (String) -> Unit
) {
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    var expanded by remember { mutableStateOf(pairedDevices.isNotEmpty()) }
    var confirmingResetPeer by remember { mutableStateOf<PairedDevice?>(null) }

    TidyCard(modifier = Modifier.testTag("linked_devices_card")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CollapsibleSettingsHeader(
                title = "Linked Devices & Remote Reset",
                subtitle = if (pairedDevices.isEmpty()) {
                    "Offline Nearby pairing without child Google accounts"
                } else {
                    "${pairedDevices.size} linked ${if (pairedDevices.size == 1) "device" else "devices"} · Offline Nearby sync"
                },
                icon = Icons.Rounded.Devices,
                iconTint = TidyPrimaryText,
                iconBg = StatusSkyContainer,
                expanded = expanded,
                onToggle = { expanded = !expanded },
                testTag = "linked_devices_collapse_header",
                badge = if (pairedDevices.isNotEmpty()) {
                    {
                        StatusPill(
                            label = "${pairedDevices.size} linked",
                            containerColor = StatusSkyContainer,
                            contentColor = StatusSkyText
                        )
                    }
                } else null
            )

            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) EnterTransition.None else expandVertically() + fadeIn(),
                exit = if (reducedMotion) ExitTransition.None else shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {

            Button(
                onClick = { onOpenPairSheet(null) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("open_parent_nearby_pairing_button")
            ) {
                Icon(Icons.Rounded.PhonelinkSetup, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Pair Child Device Offline",
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            if (pairedDevices.isEmpty()) {
                QuietEmptyState(
                    message = "No linked child devices yet",
                    subtitle = "Pair a child's phone offline using Nearby Connections to sync tasks, proof photos, balances, and remote resets.",
                    icon = Icons.Rounded.Devices,
                    iconTint = StatusSkyText,
                    iconContainerColor = StatusSkyContainer
                )
            } else {
                pairedDevices.forEach { peer ->
                    val isConnected = nearbyState.connectedPeerRecordId == peer.peerId &&
                        nearbyState.connectedEndpointId != null
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = TidyCanvas,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (peer.remoteResetArmed) StatusCoralText.copy(alpha = 0.45f) else TidyOutlineSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("paired_device_item_${peer.peerId}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = peer.deviceName.ifBlank { "Child Device" },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = TidyNavyDeep
                                        )
                                        if (isConnected) {
                                            StatusPill(
                                                label = "Connected",
                                                containerColor = TidyEmeraldContainer,
                                                contentColor = TidyEmeraldOnContainer
                                            )
                                        }
                                    }
                                    val childLabel = peer.linkedChildName.ifBlank { "Shared family access" }
                                    val syncedLabel = if (peer.lastSyncedEpochMs > 0L) {
                                        "Synced ${formatShortTimestamp(peer.lastSyncedEpochMs)}"
                                    } else {
                                        "Waiting for first sync"
                                    }
                                    Text(
                                        text = "$childLabel · $syncedLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TidyTextSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { onRemovePairedDevice(peer.peerId) },
                                    modifier = Modifier.testTag("unpair_device_${peer.peerId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Unpair ${peer.deviceName}",
                                        tint = TidyTextMuted
                                    )
                                }
                            }

                            // Remote Lifecycle Governance Toggle
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Remote Reset Toggle",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (peer.remoteResetArmed) StatusCoralText else TidyNavyDeep
                                    )
                                    Text(
                                        text = if (peer.remoteResetArmed) {
                                            "Armed: this device will wipe its local state on next Nearby sync."
                                        } else {
                                            "Arm to remotely reset this child's local device state on next sync."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TidyTextSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                TidySwitch(
                                    checked = peer.remoteResetArmed,
                                    onCheckedChange = { armed -> onToggleRemoteResetArmed(peer.peerId, armed) },
                                    activeTrackColor = StatusCoralText,
                                    modifier = Modifier.testTag("remote_reset_toggle_${peer.peerId}")
                                )
                            }

                            val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.25f
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val stackPeerButtons = maxWidth < 310.dp || isLargeFont
                                if (stackPeerButtons) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onOpenPairSheet(peer) },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Sync", textAlign = TextAlign.Center)
                                        }

                                        OutlinedButton(
                                            onClick = { confirmingResetPeer = peer },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusCoralText),
                                            border = BorderStroke(1.dp, StatusCoralText.copy(alpha = 0.45f)),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("remote_reset_now_${peer.peerId}")
                                        ) {
                                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Reset Device", textAlign = TextAlign.Center)
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { onOpenPairSheet(peer) },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Sync", textAlign = TextAlign.Center)
                                        }

                                        OutlinedButton(
                                            onClick = { confirmingResetPeer = peer },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusCoralText),
                                            border = BorderStroke(1.dp, StatusCoralText.copy(alpha = 0.45f)),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("remote_reset_now_${peer.peerId}")
                                        ) {
                                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Reset Device", textAlign = TextAlign.Center)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
                }
            }
        }
    }

    confirmingResetPeer?.let { peer ->
        TidySheetDialog(
            onDismissRequest = { confirmingResetPeer = null },
            icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusCoralText) },
            title = {
                Text(
                    "Remote Reset ${peer.deviceName}?",
                    modifier = Modifier.semantics { heading() }
                )
            },
            text = {
                Text(
                    "This clears all local data on ${peer.deviceName} immediately if connected, or automatically on its next Nearby sync. Your Parent Hub ledger remains intact."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.error()
                        confirmingResetPeer = null
                        onTriggerImmediateRemoteReset(peer)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCoralText),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Send Remote Reset")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        haptics.tick()
                        confirmingResetPeer = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun formatShortTimestamp(epochMs: Long): String {
    return try {
        SimpleDateFormat("d MMM, HH:mm", Locale.UK).format(Date(epochMs))
    } catch (_: Exception) {
        ""
    }
}

@Composable
fun ExportBackupPassphraseDialog(
    onConfirmEncrypted: (String) -> Unit,
    onConfirmUnencrypted: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var revealPassphrase by remember { mutableStateOf(false) }

    val tooShort = passphrase.isNotEmpty() && passphrase.length < VaultBackupCrypto.MIN_PASSPHRASE_LENGTH
    val mismatch = confirmPassphrase.isNotEmpty() && passphrase != confirmPassphrase
    val canEncrypt = passphrase.length >= VaultBackupCrypto.MIN_PASSPHRASE_LENGTH && passphrase == confirmPassphrase

    TidySheetDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = TidyPrimaryText
            )
        },
        title = {
            Text(
                text = "Protect Your Backup",
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Set a passphrase to encrypt your children's names, balances, and history before saving to phone storage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Backup passphrase (min ${VaultBackupCrypto.MIN_PASSPHRASE_LENGTH} chars)") },
                    singleLine = true,
                    isError = tooShort,
                    visualTransformation = if (revealPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { revealPassphrase = !revealPassphrase },
                            modifier = Modifier.testTag("toggle_export_passphrase_visibility")
                        ) {
                            Icon(
                                imageVector = if (revealPassphrase) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (revealPassphrase) "Hide passphrase" else "Show passphrase"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_backup_passphrase_input")
                )
                OutlinedTextField(
                    value = confirmPassphrase,
                    onValueChange = { confirmPassphrase = it },
                    label = { Text("Confirm passphrase") },
                    singleLine = true,
                    isError = mismatch,
                    visualTransformation = if (revealPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_backup_confirm_input")
                )
                if (tooShort) {
                    Text(
                        text = "Use at least ${VaultBackupCrypto.MIN_PASSPHRASE_LENGTH} characters.",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusCoralText
                    )
                } else if (mismatch) {
                    Text(
                        text = "Passphrases do not match.",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusCoralText
                    )
                }
                TextButton(
                    onClick = {
                        haptics.tick()
                        onConfirmUnencrypted()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("export_unencrypted_fallback_button")
                ) {
                    Text("Save without passphrase (plain JSON)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.confirm()
                    onConfirmEncrypted(passphrase)
                },
                enabled = canEncrypt,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_encrypted_export_button")
            ) {
                Text("Encrypt & Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ImportBackupPassphraseDialog(
    errorMessage: String?,
    onUnlockAndImport: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    var passphrase by remember { mutableStateOf("") }
    var revealPassphrase by remember { mutableStateOf(false) }

    TidySheetDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = TidyPrimaryText
            )
        },
        title = {
            Text(
                text = "Unlock Encrypted Backup",
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "This TidyPay backup is passphrase-protected. Enter the passphrase used when it was saved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Backup passphrase") },
                    singleLine = true,
                    isError = !errorMessage.isNullOrBlank(),
                    visualTransformation = if (revealPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { revealPassphrase = !revealPassphrase },
                            modifier = Modifier.testTag("toggle_import_passphrase_visibility")
                        ) {
                            Icon(
                                imageVector = if (revealPassphrase) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (revealPassphrase) "Hide passphrase" else "Show passphrase"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_backup_passphrase_input")
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusCoralText
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.tick()
                    onUnlockAndImport(passphrase)
                },
                enabled = passphrase.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_encrypted_import_button")
            ) {
                Text("Unlock & Restore")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

