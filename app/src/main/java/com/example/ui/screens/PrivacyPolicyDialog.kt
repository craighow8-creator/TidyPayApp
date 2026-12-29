package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import com.example.ui.components.TidySheetDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextSecondary

private data class PrivacyPolicySection(
    val title: String,
    val body: String,
    val icon: ImageVector,
    val tint: Color,
    val containerColor: Color
)

@Composable
private fun rememberPrivacyPolicySections(): List<PrivacyPolicySection> = listOf(
    PrivacyPolicySection(
        title = "1. Local-First Family Vault",
        body = "TidyPay runs as an on-device ledger by default. No account is required unless you opt in to Cloud Household Sync in Admin HQ → Devices & Sync. TidyPay contains zero ads and zero third-party analytics trackers.",
        icon = Icons.Rounded.VerifiedUser,
        tint = TidyEmeraldOnContainer,
        containerColor = TidyEmeraldContainer
    ),
    PrivacyPolicySection(
        title = "2. Data Stored on Your Device",
        body = "Your family name, salted/hashed 4–6 digit Parent PIN, child display names, Daily Standards, age-group time windows, chore logs, savings goals, school calendar settings, and any optional verification photos chosen through Android Photo Picker remain inside private on-device storage. TidyPay tracks family pocket-money records only and never connects to bank accounts or payment cards.",
        icon = Icons.Rounded.Lock,
        tint = StatusSkyText,
        containerColor = StatusSkyContainer
    ),
    PrivacyPolicySection(
        title = "3. Optional Cloud Sync & Backups",
        body = "Cloud features are strictly off by default and never block app use. Inside Admin HQ → Devices & Sync, families can opt in to real-time Cloud Sync across parent and child devices using Google Sign-In (with offline caching and short-lived high-entropy invite tokens / QR links). Parents may also export an optional AES-256-GCM encrypted local backup or enable private Google Drive App Data backup (drive.appdata scope only).",
        icon = Icons.Rounded.Security,
        tint = StatusPurpleText,
        containerColor = StatusPurpleContainer
    ),
    PrivacyPolicySection(
        title = "4. Child-Scoped Offline Nearby Sync",
        body = "For zero-account local syncing, parent and child devices can pair directly using Android Nearby Connections over Wi-Fi and Bluetooth to sync tasks, verification photos, balances, and remote resets. Verification photos remain strictly local on-device / Nearby even when Cloud Sync is enabled. Each child device receives only its own scoped data—never Parent PIN hashes or sibling balances—and TidyPay never reads or stores GPS location.",
        icon = Icons.Rounded.Devices,
        tint = StatusSkyText,
        containerColor = StatusSkyContainer
    ),
    PrivacyPolicySection(
        title = "5. Children's Privacy & Safe Design Principles",
        body = "TidyPay is designed for parents and children together under parental supervision with children's privacy principles in mind. There are no ads, no third-party trackers, no chat or public social features, and no in-app purchases. All backups, Cloud Sync setup, approvals, device pairing, and data deletion controls stay behind your 4–6 digit Admin HQ PIN.",
        icon = Icons.Rounded.FamilyRestroom,
        tint = TidyEmeraldOnContainer,
        containerColor = TidyEmeraldContainer
    ),
    PrivacyPolicySection(
        title = "6. Your Control & Contact",
        body = "You can delete any profile, record, paired device, or wipe the local vault at any time from Admin HQ or Android app storage settings. For privacy questions or household support, email support@tidypay.app.",
        icon = Icons.Rounded.Email,
        tint = StatusSkyText,
        containerColor = StatusSkyContainer
    )
)

@Composable
fun PrivacyPolicyDialog(
    onDismiss: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    val privacySections = rememberPrivacyPolicySections()
    TidySheetDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("privacy_policy_dialog"),
        icon = {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidyEmeraldContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Policy,
                        contentDescription = null,
                        tint = TidyEmeraldOnContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.privacy_policy_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TidyNavyDeep,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.privacy_policy_effective_date),
                    style = MaterialTheme.typography.labelMedium,
                    color = TidyTextMuted
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .testTag("privacy_policy_scroll_content"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                privacySections.forEach { section ->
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
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = section.containerColor,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = section.icon,
                                            contentDescription = null,
                                            tint = section.tint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = section.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TidyNavyDeep,
                                    modifier = Modifier
                                        .weight(1f)
                                        .semantics { heading() }
                                )
                            }
                            Text(
                                text = section.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = TidyEmeraldContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, TidyEmerald.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Email,
                            contentDescription = null,
                            tint = TidyEmeraldOnContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.privacy_policy_contact_footer),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TidyEmeraldOnContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("close_privacy_policy_button")
            ) {
                Text(stringResource(R.string.privacy_policy_close))
            }
        }
    )
}
