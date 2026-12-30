package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.data.ChildProfile
import com.example.data.cloud.CloudInvite
import com.example.data.cloud.CloudSessionState
import com.example.data.cloud.CloudSyncStatus
import com.example.data.cloud.InviteQrScanner
import com.example.data.cloud.InviteTokenPolicy
import com.example.data.cloud.QrCodeMatrixGenerator
import com.example.data.cloud.onGoogleSignInClicked
import com.example.data.formatShortTimestamp
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyCard
import com.example.ui.components.TidyChipRow
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidySheetDialog
import com.example.ui.components.copyPlainTextToClipboard
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOrangeText
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextSecondary
import kotlinx.coroutines.delay

@Composable
fun CloudSyncSettingsCard(
    cloudSession: CloudSessionState,
    children: List<ChildProfile>,
    familyName: String,
    onGoogleSignInSuccess: () -> Unit,
    onGoogleSignInError: (String) -> Unit,
    onMigrateLocalToCloud: () -> Unit,
    onSyncNow: () -> Unit,
    onCreateInvite: (role: String, childId: String, childName: String) -> Unit,
    onRevokeInvite: (code: String) -> Unit,
    onJoinWithCode: (code: String) -> Unit,
    onSignOut: (CredentialManager) -> Unit,
    hasLocalHistoryToMigrate: Boolean = false,
    initialInviteDialogOpen: Boolean = false,
    initialInviteRole: String = "parent",
    initialInviteChildId: String = "",
    onInviteDialogDismissed: () -> Unit = {},
    onRevokeMember: ((uid: String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberTidyHaptics()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isLargeFont = LocalDensity.current.fontScale >= 1.25f

    var signingIn by remember { mutableStateOf(false) }
    var showInviteDialog by remember(initialInviteDialogOpen) { mutableStateOf(initialInviteDialogOpen) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var confirmingRevokeMember by remember { mutableStateOf<com.example.data.cloud.CloudMemberInfo?>(null) }
    LaunchedEffect(initialInviteDialogOpen) {
        if (initialInviteDialogOpen) {
            showInviteDialog = true
        }
    }

    val (pillBg, pillFg, statusIcon) = when (cloudSession.syncStatus) {
        CloudSyncStatus.SYNCED -> Triple(TidyEmeraldContainer, TidyEmeraldOnContainer, Icons.Rounded.CloudDone)
        CloudSyncStatus.SYNCING, CloudSyncStatus.SIGNING_IN -> Triple(StatusSkyContainer, StatusSkyText, Icons.Rounded.CloudSync)
        CloudSyncStatus.OFFLINE_QUEUED -> Triple(StatusAmberContainer, TidyOrangeText, Icons.Rounded.CloudQueue)
        CloudSyncStatus.DISCONNECTED, CloudSyncStatus.ERROR -> Triple(StatusCoralContainer, StatusCoralText, Icons.Rounded.CloudOff)
        CloudSyncStatus.LOCAL_ONLY -> Triple(TidySurfaceSubtle, TidyTextSecondary, Icons.Rounded.CloudOff)
    }

    TidyCard(modifier = Modifier.testTag("cloud_sync_settings_card")) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackControls = maxWidth < 340.dp || isLargeFont
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (stackControls) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = pillBg,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = null,
                                        tint = pillFg,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Cloud Sync",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TidyNavyDeep
                                )
                                Text(
                                    text = when {
                                        cloudSession.isLinkedToHousehold ->
                                            "${cloudSession.householdName.ifBlank { familyName }} · ${cloudSession.memberCount.coerceAtLeast(1)} device(s) · ${cloudSession.role.replaceFirstChar { it.uppercase() }}"
                                        cloudSession.isSignedIn -> "Signed in as ${cloudSession.email.ifBlank { cloudSession.displayName }}"
                                        else -> "Live sync across parent & child devices"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyTextSecondary
                                )
                            }
                        }
                        StatusPill(
                            label = cloudSession.syncStatus.label,
                            containerColor = pillBg,
                            contentColor = pillFg
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = pillBg,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = statusIcon,
                                    contentDescription = null,
                                    tint = pillFg,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cloud Sync",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep
                            )
                            Text(
                                text = when {
                                    cloudSession.isLinkedToHousehold ->
                                        "${cloudSession.householdName.ifBlank { familyName }} · ${cloudSession.memberCount.coerceAtLeast(1)} device(s) · ${cloudSession.role.replaceFirstChar { it.uppercase() }}"
                                    cloudSession.isSignedIn -> "Signed in as ${cloudSession.email.ifBlank { cloudSession.displayName }}"
                                    else -> "Live sync across parent & child devices"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary
                            )
                        }
                        StatusPill(
                            label = cloudSession.syncStatus.label,
                            containerColor = pillBg,
                            contentColor = pillFg
                        )
                    }
                }

                if (cloudSession.migrationProgress != null || cloudSession.isBusy || signingIn) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary
                        )
                        cloudSession.migrationProgress?.let { prog ->
                            Text(
                                text = prog,
                                style = MaterialTheme.typography.labelSmall,
                                color = TidyTextSecondary
                            )
                        }
                    }
                }

                cloudSession.statusMessage?.let { msg ->
                    val isAlert = cloudSession.syncStatus == CloudSyncStatus.ERROR ||
                        cloudSession.syncStatus == CloudSyncStatus.DISCONNECTED
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isAlert) StatusCoralContainer else TidySurfaceSubtle,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isAlert) StatusCoralText else TidyNavyDeep,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                when {
                    // 1) Not signed in yet
                    !cloudSession.isSignedIn -> {
                        Text(
                            text = "Parents sign in with Google to create a household or join an existing one—each parent only sees the household data they have access to. Changes queue safely offline, and local Nearby Sync below remains available for zero-account child phones.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                        Button(
                            onClick = {
                                haptics.tick()
                                signingIn = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onAuthSuccess = {
                                        signingIn = false
                                        onGoogleSignInSuccess()
                                    },
                                    onAuthError = { err ->
                                        signingIn = false
                                        onGoogleSignInError(err)
                                    },
                                    onAuthCancelled = {
                                        signingIn = false
                                    }
                                )
                            },
                            enabled = !signingIn,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("cloud_google_sign_in_button")
                        ) {
                            if (signingIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Sign in with Google",
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // 2) Signed in, not yet linked to a household
                    !cloudSession.isLinkedToHousehold -> {
                        Text(
                            text = if (hasLocalHistoryToMigrate) {
                                "Enable Cloud Sync and migrate your existing local records into a shared household, or enter an invite link or token from a co-parent's Admin HQ → Devices & Sync."
                            } else {
                                "Enable Cloud Sync to generate QR invites for child or co-parent phones and keep ${com.example.TidyTerms.TERM_DAILY_STANDARDS} and ${com.example.TidyTerms.TERM_REWARDS} synced."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                        Button(
                            onClick = {
                                haptics.tick()
                                onMigrateLocalToCloud()
                            },
                            enabled = !cloudSession.isBusy,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("cloud_migrate_household_button")
                        ) {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (hasLocalHistoryToMigrate) "Create & Migrate Household" else "Enable Cloud Sync",
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                        }
                        if (stackControls) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        haptics.tick()
                                        showJoinDialog = true
                                    },
                                    enabled = !cloudSession.isBusy,
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("cloud_join_household_button")
                                ) {
                                    Icon(Icons.Rounded.Key, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Join with Code", color = TidyPrimaryText, textAlign = TextAlign.Center)
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptics.tick()
                                        onSignOut(credentialManager)
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("cloud_sign_out_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = TidyTextSecondary, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Sign out", color = TidyTextSecondary, textAlign = TextAlign.Center)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        haptics.tick()
                                        showJoinDialog = true
                                    },
                                    enabled = !cloudSession.isBusy,
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("cloud_join_household_button")
                                ) {
                                    Icon(Icons.Rounded.Key, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Join with Code", color = TidyPrimaryText, textAlign = TextAlign.Center)
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptics.tick()
                                        onSignOut(credentialManager)
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("cloud_sign_out_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out", tint = TidyTextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    // 3) Connected & Syncing
                    else -> {
                        if (cloudSession.lastSyncedEpochMs > 0L) {
                            Text(
                                text = "Last synced ${formatShortTimestamp(cloudSession.lastSyncedEpochMs)} · Works offline & syncs on reconnect",
                                style = MaterialTheme.typography.labelSmall,
                                color = TidyTextMuted
                            )
                        }

                        if (cloudSession.members.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = TidySurfaceSubtle,
                                modifier = Modifier.fillMaxWidth().testTag("cloud_members_list")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Household Devices (${cloudSession.members.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TidyNavyDeep
                                    )
                                    cloudSession.members.forEachIndexed { idx, member ->
                                        if (idx > 0) HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.6f))
                                        val isSelf = member.uid == cloudSession.uid
                                        val linkedChildName = children.firstOrNull { it.id == member.linkedChildId }?.name
                                        val memberLabel = when {
                                            member.role == "child" && !linkedChildName.isNullOrBlank() -> "$linkedChildName's Device"
                                            member.displayName.isNotBlank() -> member.displayName
                                            member.role == "child" -> "Child Device"
                                            else -> "Parent Device"
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (isSelf) "$memberLabel (You)" else memberLabel,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = TidyNavyDeep
                                                )
                                                Text(
                                                    text = if (member.role == "child") "Child" else "Parent",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TidyTextSecondary
                                                )
                                            }
                                            if (cloudSession.isHouseholdOwner && !isSelf && onRevokeMember != null) {
                                                TextButton(
                                                    onClick = { confirmingRevokeMember = member },
                                                    modifier = Modifier.heightIn(min = 48.dp).testTag("revoke_cloud_member_${member.uid}")
                                                ) {
                                                    Text("Remove", color = StatusCoralText, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (stackControls) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        haptics.tick()
                                        onSyncNow()
                                    },
                                    enabled = !cloudSession.isBusy,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("cloud_sync_now_button")
                                ) {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Sync Now", fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptics.tick()
                                        showInviteDialog = true
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("cloud_invite_button")
                                ) {
                                    Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Invite / QR", color = TidyPrimaryText, textAlign = TextAlign.Center)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        haptics.tick()
                                        onSyncNow()
                                    },
                                    enabled = !cloudSession.isBusy,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("cloud_sync_now_button")
                                ) {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sync Now", fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptics.tick()
                                        showInviteDialog = true
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("cloud_invite_button")
                                ) {
                                    Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Invite / QR", color = TidyPrimaryText, textAlign = TextAlign.Center)
                                }
                            }
                        }

                        AnimatedVisibility(visible = cloudSession.activeInvite != null) {
                            cloudSession.activeInvite?.let { invite ->
                                ActiveInviteQrBanner(
                                    invite = invite,
                                    onRevoke = { onRevokeInvite(invite.code) }
                                )
                            }
                        }

                        HorizontalDivider(color = TidyOutlineSubtle)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = cloudSession.email.ifBlank { cloudSession.displayName },
                                style = MaterialTheme.typography.labelSmall,
                                color = TidyTextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    haptics.tick()
                                    onSignOut(credentialManager)
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("cloud_sign_out_linked_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = StatusCoralText, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Sign out", color = StatusCoralText)
                            }
                        }
                    }
                }
            }
        }
    }

    confirmingRevokeMember?.let { member ->
        val linkedChildName = children.firstOrNull { it.id == member.linkedChildId }?.name
        val label = member.displayName.ifBlank {
            if (!linkedChildName.isNullOrBlank()) "$linkedChildName's Device" else "this device"
        }
        AlertDialog(
            onDismissRequest = { confirmingRevokeMember = null },
            containerColor = TidyCardWhite,
            title = { Text("Remove device?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Disconnect $label from your Cloud Sync household? It will stop syncing immediately.",
                    color = TidyTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRevokeMember?.invoke(member.uid)
                        confirmingRevokeMember = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCoralText, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_revoke_cloud_member_button")
                ) {
                    Text("Remove", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmingRevokeMember = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showInviteDialog && cloudSession.isLinkedToHousehold) {
        CloudInviteDialog(
            children = children,
            activeInvite = cloudSession.activeInvite,
            initialRole = initialInviteRole,
            initialChildId = initialInviteChildId,
            onGenerate = { role, childId, childName ->
                onCreateInvite(role, childId, childName)
            },
            onRevoke = { code -> onRevokeInvite(code) },
            onDismiss = {
                showInviteDialog = false
                onInviteDialogDismissed()
            }
        )
    }

    if (showJoinDialog) {
        JoinHouseholdDialog(
            isBusy = cloudSession.isBusy,
            onJoin = { code ->
                onJoinWithCode(code)
                showJoinDialog = false
            },
            onDismiss = { showJoinDialog = false }
        )
    }
}

/**
 * Child-device onboarding & linking dialog:
 * Offers an in-app QR scanner primary CTA (via Play Services Code Scanner), a fallback invite link
 * or token input field (supporting legacy 6-digit codes cleanly), Google Sign-In when connecting
 * via Cloud Sync, and one-tap fallback to zero-account Nearby Sync.
 */
@Composable
fun LinkChildDeviceDialog(
    cloudSession: CloudSessionState,
    initialCode: String = "",
    hasLinkedHousehold: Boolean = false,
    isParentModeUnlocked: Boolean = false,
    onRequestParentUnlock: () -> Unit = {},
    onGoogleSignInSuccess: () -> Unit,
    onGoogleSignInError: (String) -> Unit,
    onJoinWithCode: (String) -> Unit,
    onOpenOfflineNearbySync: () -> Unit,
    onDismiss: () -> Unit,
    onScanQrCode: ((onScanned: (String) -> Unit, onError: (String) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberTidyHaptics()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var codeInput by remember(initialCode) {
        mutableStateOf(InviteTokenPolicy.normalizeInviteInput(initialCode))
    }
    var signingInAndLinking by remember { mutableStateOf(false) }
    var scanningQr by remember { mutableStateOf(false) }
    var scanFeedback by remember { mutableStateOf<String?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }
    val normalizedToken = InviteTokenPolicy.normalizeInviteInput(codeInput)
    val isTokenValid = InviteTokenPolicy.isAcceptableRedeemToken(normalizedToken)

    val isActivelyLinked = hasLinkedHousehold ||
        (cloudSession.isLinkedToHousehold && cloudSession.syncStatus != CloudSyncStatus.DISCONNECTED)
    val isLinkedCloudChild = cloudSession.isCloudChildDevice &&
        cloudSession.syncStatus != CloudSyncStatus.DISCONNECTED
    val requiresParentUnlock = isActivelyLinked && !isParentModeUnlocked

    TidySheetDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("link_child_device_dialog"),
        icon = {
            Icon(Icons.Rounded.PhonelinkSetup, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(28.dp))
        },
        title = {
            Text(
                text = "Link This Device",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TidyNavyDeep,
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Tap Scan QR Code to scan from Admin HQ → Devices & Sync, or paste an invite link or token below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
                Surface(
                    color = StatusAmberContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("child_link_replace_warning")
                ) {
                    Text(
                        text = "Joining a Cloud Sync household replaces local data on this device with the linked household.",
                        style = MaterialTheme.typography.labelMedium,
                        color = TidyOrangeText,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                if (requiresParentUnlock) {
                    Surface(
                        color = StatusCoralContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("child_link_parent_lock_warning")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = if (isLinkedCloudChild) {
                                    "This device is already linked to a Cloud Sync household. A parent must unlink or reset it before joining a different household."
                                } else {
                                    "A household is already set up on this device. Unlock Admin HQ with your parent PIN before joining another household."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusCoralText
                            )
                            if (!isLinkedCloudChild) {
                                OutlinedButton(
                                    onClick = {
                                        haptics.tick()
                                        onRequestParentUnlock()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("child_link_unlock_parent_button")
                                ) {
                                    Icon(Icons.Rounded.Key, contentDescription = null, tint = StatusCoralText, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Unlock Admin HQ",
                                        color = StatusCoralText,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
                Button(
                    onClick = {
                        haptics.tick()
                        scanError = null
                        scanFeedback = null
                        scanningQr = true
                        val handleScanned: (String) -> Unit = { scannedToken ->
                            scanningQr = false
                            codeInput = InviteTokenPolicy.normalizeInviteInput(scannedToken)
                            scanFeedback = "QR invite scanned. Tap ${if (cloudSession.isSignedIn) "Link Device" else "Sign in & Link"} below."
                        }
                        val handleScanError: (String) -> Unit = { message ->
                            scanningQr = false
                            if (message.isNotBlank()) scanError = message
                        }
                        if (onScanQrCode != null) {
                            onScanQrCode.invoke(handleScanned, handleScanError)
                        } else {
                            InviteQrScanner.launchQrScan(
                                context = context,
                                onTokenScanned = handleScanned,
                                onCancelled = { scanningQr = false },
                                onError = handleScanError
                            )
                        }
                    },
                    enabled = !requiresParentUnlock && !scanningQr && !cloudSession.isBusy && !signingInAndLinking,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("child_link_scan_qr_button")
                ) {
                    if (scanningQr) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Opening QR scanner…", fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Scan QR Code",
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                scanFeedback?.let { okMsg ->
                    Surface(
                        color = TidyEmeraldContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("child_link_scan_feedback")
                    ) {
                        Text(
                            text = okMsg,
                            style = MaterialTheme.typography.labelMedium,
                            color = TidyEmeraldOnContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                scanError?.let { errMsg ->
                    Surface(
                        color = StatusCoralContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("child_link_scan_error")
                    ) {
                        Text(
                            text = errMsg,
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusCoralText,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { raw ->
                        codeInput = InviteTokenPolicy.normalizeInviteInput(raw)
                        scanError = null
                        if (raw.isBlank()) scanFeedback = null
                    },
                    label = { Text("Paste invite link or token") },
                    enabled = !requiresParentUnlock,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("child_link_code_input")
                )
                if (!cloudSession.isSignedIn) {
                    Text(
                        text = "Linking over Cloud Sync uses a Google sign-in on this device when you tap Link Device. No Google account on this phone? Pair offline below instead.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TidyTextMuted
                    )
                }
                OutlinedButton(
                    onClick = {
                        haptics.tick()
                        onDismiss()
                        onOpenOfflineNearbySync()
                    },
                    enabled = !requiresParentUnlock,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("child_link_nearby_fallback_button")
                ) {
                    Icon(Icons.Rounded.Devices, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "No Google account? Pair offline via Nearby Sync",
                        color = TidyPrimaryText,
                        textAlign = TextAlign.Center
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.confirm()
                    if (cloudSession.isSignedIn) {
                        onJoinWithCode(normalizedToken)
                        onDismiss()
                    } else {
                        signingInAndLinking = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            scope = scope,
                            onAuthSuccess = {
                                signingInAndLinking = false
                                onGoogleSignInSuccess()
                                onJoinWithCode(normalizedToken)
                                onDismiss()
                            },
                            onAuthError = { err ->
                                signingInAndLinking = false
                                onGoogleSignInError(err)
                            },
                            onAuthCancelled = {
                                signingInAndLinking = false
                            }
                        )
                    }
                },
                enabled = !requiresParentUnlock && isTokenValid && !cloudSession.isBusy && !signingInAndLinking,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("child_link_confirm_button")
            ) {
                if (signingInAndLinking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Signing in…")
                } else {
                    Text(
                        text = if (cloudSession.isSignedIn) "Link Device" else "Sign in & Link",
                        textAlign = TextAlign.Center
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = TidyPrimaryText)
            }
        }
    )
}

@Composable
private fun ActiveInviteQrBanner(
    invite: CloudInvite,
    onRevoke: () -> Unit
) {
    val context = LocalContext.current
    val haptics = rememberTidyHaptics()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var copiedToken by remember { mutableStateOf(false) }
    LaunchedEffect(invite.code) {
        copiedToken = false
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }
    LaunchedEffect(copiedToken) {
        if (copiedToken) {
            delay(2000L)
            copiedToken = false
        }
    }
    val remainingSec = ((invite.expiresAtEpochMs - nowMs).coerceAtLeast(0L) / 1000L)
    val mins = remainingSec / 60L
    val secs = remainingSec % 60L
    val qrMatrix = remember(invite.qrPayload) { QrCodeMatrixGenerator.encode(invite.qrPayload) }
    val formattedToken = remember(invite.code) {
        if (invite.isHighEntropyToken) {
            invite.code.chunked(4).joinToString(" ")
        } else {
            invite.code.chunked(3).joinToString(" ")
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = TidyCanvas,
        border = BorderStroke(1.dp, TidyOutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_invite_qr_banner")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (invite.role == "child") "Link ${invite.linkedChildName.ifBlank { "Child" }}'s Device" else "Co-Parent Invite Link",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TidyNavyDeep
                )
                IconButton(onClick = onRevoke) {
                    Icon(Icons.Rounded.Close, contentDescription = "Revoke invite", tint = StatusCoralText)
                }
            }

            // Pure white quiet zone ensures reliable camera scanning in both light & dark modes
            Box(
                modifier = Modifier
                    .background(Color.White, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Canvas(modifier = Modifier.size(160.dp)) {
                    val count = qrMatrix.size
                    val cellW = size.width / count
                    val cellH = size.height / count
                    for (r in 0 until count) {
                        for (c in 0 until count) {
                            if (qrMatrix[r][c]) {
                                drawRect(
                                    color = Color.Black,
                                    topLeft = Offset(c * cellW, r * cellH),
                                    size = Size(cellW + 0.5f, cellH + 0.5f)
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = formattedToken,
                style = if (invite.isHighEntropyToken) {
                    MaterialTheme.typography.titleSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                } else {
                    MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 4.sp
                    )
                },
                fontWeight = FontWeight.Bold,
                color = TidyNavyDeep,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("active_invite_code_text")
            )
            Text(
                text = if (remainingSec > 0L) {
                    "Single-use high-entropy token · Expires in %d:%02d".format(mins, secs)
                } else {
                    "Expired — tap Revoke and generate a new invite."
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (remainingSec > 0L) TidyTextSecondary else StatusCoralText,
                textAlign = TextAlign.Center
            )
            if (remainingSec > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            copyPlainTextToClipboard(context, "TidyPay Invite Token", invite.code)
                            copiedToken = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("active_invite_copy_button")
                    ) {
                        Icon(
                            imageVector = if (copiedToken) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = TidyPrimaryText,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (copiedToken) "Copied" else "Copy Token",
                            color = TidyPrimaryText,
                            textAlign = TextAlign.Center
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "TidyPay Household Invite")
                                putExtra(Intent.EXTRA_TEXT, InviteTokenPolicy.buildShareMessage(invite))
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, "Share TidyPay Invite Link"))
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("active_invite_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = TidyPrimaryText,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Share Link",
                            color = TidyPrimaryText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudInviteDialog(
    children: List<ChildProfile>,
    activeInvite: CloudInvite?,
    initialRole: String = "parent",
    initialChildId: String = "",
    onGenerate: (role: String, childId: String, childName: String) -> Unit,
    onRevoke: (code: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedRole by remember(initialRole, children) {
        mutableStateOf(if (initialRole == "child" && children.isNotEmpty()) "child" else "parent")
    }
    var selectedChildId by remember(initialChildId, children) {
        mutableStateOf(
            children.firstOrNull { it.id == initialChildId }?.id
                ?: children.firstOrNull()?.id.orEmpty()
        )
    }
    val selectedChild = children.firstOrNull { it.id == selectedChildId }

    TidySheetDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("cloud_invite_dialog"),
        icon = {
            Icon(Icons.Rounded.GroupAdd, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(28.dp))
        },
        title = {
            Text(
                text = "Invite Family Device",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TidyNavyDeep
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Generate a single-use, high-entropy QR code & share link (expires in 15 min) for a co-parent phone or child device. Invited parents access only this household.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
                TidyChipRow {
                    TidyFilterChip(
                        selected = selectedRole == "parent",
                        onClick = { selectedRole = "parent" },
                        label = "Co-Parent"
                    )
                    if (children.isNotEmpty()) {
                        TidyFilterChip(
                            selected = selectedRole == "child",
                            onClick = { selectedRole = "child" },
                            label = "Child Device"
                        )
                    }
                }
                if (selectedRole == "child" && children.isNotEmpty()) {
                    Text("Select child profile:", style = MaterialTheme.typography.labelMedium, color = TidyNavyDeep)
                    TidyChipRow {
                        children.forEach { child ->
                            TidyFilterChip(
                                selected = selectedChildId == child.id,
                                onClick = { selectedChildId = child.id },
                                label = child.name
                            )
                        }
                    }
                }
                if (activeInvite != null) {
                    ActiveInviteQrBanner(
                        invite = activeInvite,
                        onRevoke = { onRevoke(activeInvite.code) }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onGenerate(
                        selectedRole,
                        if (selectedRole == "child") selectedChildId else "",
                        if (selectedRole == "child") selectedChild?.name.orEmpty() else ""
                    )
                },
                enabled = selectedRole == "parent" || selectedChildId.isNotBlank(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("generate_invite_code_button")
            ) {
                Text(
                    text = if (activeInvite == null) "Generate Link & QR" else "New Invite",
                    textAlign = TextAlign.Center
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Done", color = TidyPrimaryText)
            }
        }
    )
}

@Composable
private fun JoinHouseholdDialog(
    isBusy: Boolean,
    onJoin: (code: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }
    var scanningQr by remember { mutableStateOf(false) }
    var scanFeedback by remember { mutableStateOf<String?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }
    val normalizedToken = InviteTokenPolicy.normalizeInviteInput(codeInput)
    val isTokenValid = InviteTokenPolicy.isAcceptableRedeemToken(normalizedToken)

    TidySheetDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("join_household_dialog"),
        icon = {
            Icon(Icons.Rounded.Key, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(28.dp))
        },
        title = {
            Text(
                text = "Join Household",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TidyNavyDeep
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Scan the QR invite or paste the invite link from the other parent's Admin HQ → Devices & Sync.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
                Button(
                    onClick = {
                        scanError = null
                        scanFeedback = null
                        scanningQr = true
                        InviteQrScanner.launchQrScan(
                            context = context,
                            onTokenScanned = { scanned ->
                                scanningQr = false
                                codeInput = InviteTokenPolicy.normalizeInviteInput(scanned)
                                scanFeedback = "QR invite scanned. Tap Join Household below."
                            },
                            onCancelled = { scanningQr = false },
                            onError = { message ->
                                scanningQr = false
                                if (message.isNotBlank()) scanError = message
                            }
                        )
                    },
                    enabled = !scanningQr && !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("join_household_scan_qr_button")
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (scanningQr) "Opening QR scanner…" else "Scan QR Code", fontWeight = FontWeight.SemiBold)
                }
                scanFeedback?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.labelMedium, color = TidyEmeraldOnContainer)
                }
                scanError?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.labelMedium, color = StatusCoralText)
                }
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { raw -> codeInput = InviteTokenPolicy.normalizeInviteInput(raw) },
                    label = { Text("Invite link or token") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_invite_code_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoin(normalizedToken) },
                enabled = isTokenValid && !isBusy,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_join_household_button")
            ) {
                Text("Join Household", textAlign = TextAlign.Center)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = TidyPrimaryText)
            }
        }
    )
}

/**
 * Locked recovery screen shown on a child device after the parent resets the
 * Cloud Sync household or revokes this device's access. Prevents access to Admin HQ
 * or stale household syncing until the child re-links with a new code or resets locally.
 */
@Composable
fun DisconnectedChildDeviceScreen(
    statusMessage: String? = null,
    onOpenReLink: () -> Unit,
    onResetLocalDevice: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    var showResetConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TidyCanvas)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(scrollState)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("disconnected_child_screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TidyCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = StatusCoralContainer,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = StatusCoralText,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Text(
                        text = "Device Disconnected",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() }
                    )

                    Text(
                        text = statusMessage?.takeIf { it.isNotBlank() }
                            ?: "This device's Cloud Sync access was revoked or the household was reset by a parent. Cached local data is locked and can no longer sync.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TidyTextSecondary,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = TidySurfaceSubtle,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "TidyPay stays installed on this phone until you uninstall it. To keep using it, scan or enter a fresh invite link or reset cached data on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyNavyDeep,
                            modifier = Modifier.padding(14.dp)
                        )
                    }

                    Button(
                        onClick = {
                            haptics.tick()
                            onOpenReLink()
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("disconnected_relink_button")
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Re-Link Device",
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            showResetConfirm = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, StatusCoralText.copy(alpha = 0.55f)),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("disconnected_reset_local_button")
                    ) {
                        Text(
                            text = "Reset Local Device",
                            color = StatusCoralText,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        TidySheetDialog(
            onDismissRequest = { showResetConfirm = false },
            modifier = Modifier.testTag("disconnected_reset_confirm_dialog"),
            icon = {
                Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = StatusCoralText)
            },
            title = {
                Text(
                    text = "Reset Local Device?",
                    modifier = Modifier.semantics { heading() }
                )
            },
            text = {
                Text(
                    text = "This permanently clears cached local household records and proof photos on this phone and returns you to setup. Any saved backup files (tidypay_vault_backup.tidypay.json or tidypay_vault_backup.json) or parent Google Drive backups are untouched.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TidyTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.error()
                        showResetConfirm = false
                        onResetLocalDevice()
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCoralText),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_disconnected_reset_button")
                ) {
                    Text("Reset Device", textAlign = TextAlign.Center)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        haptics.tick()
                        showResetConfirm = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = TidyPrimaryText)
                }
            }
        )
    }
}

