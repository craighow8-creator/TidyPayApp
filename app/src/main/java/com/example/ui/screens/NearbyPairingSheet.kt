package com.example.ui.screens

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhonelinkRing
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.ChildProfile
import com.example.data.NearbyPermissionHelper
import com.example.data.NearbySessionMode
import com.example.data.NearbyUiState
import com.example.data.PairedDevice
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyChipRow
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.blockBottomSheetNestedScroll
import com.example.ui.components.copyPlainTextToClipboard
import com.example.ui.components.rememberTidyHaptics
import kotlinx.coroutines.delay
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyPrimaryText

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NearbyPairingSheet(
    isParentHub: Boolean,
    familyName: String,
    children: List<ChildProfile>,
    initialPeer: PairedDevice? = null,
    nearbyState: NearbyUiState,
    onStartParentAdvertising: (ChildProfile?, PairedDevice?) -> Unit,
    onStartChildDiscovery: () -> Unit,
    onConnectToParent: (String) -> Unit,
    onAcceptAuth: () -> Unit,
    onRejectAuth: () -> Unit,
    onSyncNow: () -> Unit,
    onStopAndDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedChildId by remember(initialPeer, children) {
        mutableStateOf(initialPeer?.linkedChildId?.ifBlank { null } ?: children.firstOrNull()?.id.orEmpty())
    }
    var permissionDeniedNote by remember { mutableStateOf<String?>(null) }

    val requiredPerms = remember { NearbyPermissionHelper.requiredPermissions() }

    fun hasAllNearbyPerms(): Boolean = requiredPerms.all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    fun launchSession() {
        permissionDeniedNote = null
        if (isParentHub) {
            val chosen = children.firstOrNull { it.id == selectedChildId }
            onStartParentAdvertising(chosen, initialPeer)
        } else {
            onStartChildDiscovery()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            launchSession()
        } else {
            permissionDeniedNote = "Nearby Bluetooth & Wi-Fi permissions are needed only while linking devices offline."
        }
    }

    DisposableEffect(Unit) {
        onDispose { onStopAndDismiss() }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTidyHaptics()
    val copyContext = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onStopAndDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 640.dp,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = TidyCardWhite,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .blockBottomSheetNestedScroll()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 8.dp)
                .padding(bottom = 20.dp)
                .testTag("nearby_pairing_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StatusSkyContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (isParentHub) Icons.Rounded.WifiTethering else Icons.AutoMirrored.Rounded.BluetoothSearching,
                        contentDescription = null,
                        tint = TidyPrimaryText,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isParentHub) "Link Child Device Offline" else "Link to Parent Hub",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = if (isParentHub) {
                            "Sync tasks, verification photos, balances & remote reset over Nearby Connections."
                        } else {
                            "No Google account sign-in required on this device."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                }
            }

            // Privacy badge
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidyEmeraldContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, TidyEmerald.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = TidyEmeraldOnContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Direct peer-to-peer local link · Zero cloud accounts needed on children's phones.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyEmeraldOnContainer
                    )
                }
            }

            // Parent chooses which child profile to bind to this paired phone
            if (isParentHub && children.isNotEmpty() && nearbyState.connectedEndpointId == null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Assign device to child profile:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyNavyDeep
                    )
                    TidyChipRow {
                        children.forEach { child ->
                            TidyFilterChip(
                                label = child.name,
                                selected = selectedChildId == child.id,
                                onClick = { selectedChildId = child.id }
                            )
                        }
                    }
                }
            }

            // 4-Digit Mutual Verification Card
            nearbyState.pendingAuth?.let { auth ->
                var copiedAuthCode by remember(auth.authDigits) { mutableStateOf(false) }
                LaunchedEffect(copiedAuthCode) {
                    if (copiedAuthCode) {
                        delay(2500L)
                        copiedAuthCode = false
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StatusAmberContainer,
                    border = BorderStroke(1.2.dp, StatusAmberText.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("nearby_auth_verification_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Confirm Matching Pairing Code",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = StatusAmberText,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Device: ${auth.endpointName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                        Text(
                            text = auth.authDigits,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 32.sp,
                            letterSpacing = 6.sp,
                            color = TidyNavyDeep
                        )
                        TextButton(
                            onClick = {
                                copyPlainTextToClipboard(copyContext, "TidyPay pairing code", auth.authDigits)
                                haptics.confirm()
                                copiedAuthCode = true
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("nearby_copy_code_button")
                        ) {
                            Icon(
                                imageVector = if (copiedAuthCode) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = if (copiedAuthCode) TidyEmerald else StatusAmberText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (copiedAuthCode) "Copied ✓" else "Copy Code",
                                color = if (copiedAuthCode) TidyEmerald else StatusAmberText,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    haptics.tick()
                                    onRejectAuth()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Decline")
                            }
                            Button(
                                onClick = {
                                    haptics.confirm()
                                    onAcceptAuth()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("nearby_confirm_code_button")
                            ) {
                                Text("Codes Match", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Live status card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidyCanvas,
                border = BorderStroke(1.dp, TidyOutlineSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when {
                        nearbyState.isSyncing ||
                            (nearbyState.mode != NearbySessionMode.IDLE && nearbyState.connectedEndpointId == null && nearbyState.pendingAuth == null) -> {
                            CircularProgressIndicator(
                                color = TidyPrimaryText,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        nearbyState.connectedEndpointId != null -> {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = TidyEmerald,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Rounded.Devices,
                                contentDescription = null,
                                tint = TidyPrimaryText,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = nearbyState.statusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = TidyNavyDeep
                        )
                        if (nearbyState.connectedEndpointId != null) {
                            Text(
                                text = "Connected to ${nearbyState.connectedEndpointName} · ${nearbyState.syncedPhotosCount} proof photo(s) synced",
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextMuted
                            )
                        }
                    }
                }
            }

            // Error or permission note
            (permissionDeniedNote ?: nearbyState.errorMessage)?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusCoralContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusCoralText,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Child Discovery List
            if (!isParentHub && nearbyState.discoveredParents.isNotEmpty() && nearbyState.connectedEndpointId == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Nearby Parent Hubs",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyNavyDeep
                    )
                    nearbyState.discoveredParents.forEach { endpoint ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = StatusPurpleContainer,
                            border = BorderStroke(1.dp, TidyPrimaryText.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onConnectToParent(endpoint.endpointId) }
                                .testTag("nearby_discovered_${endpoint.endpointId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhonelinkRing,
                                    contentDescription = null,
                                    tint = TidyPrimaryText
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = endpoint.endpointName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TidyNavyDeep
                                    )
                                    Text(
                                        text = "Tap to pair securely",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TidyTextSecondary
                                    )
                                }
                                StatusPill(label = "Connect", containerColor = TidyCardWhite, contentColor = TidyPrimaryText)
                            }
                        }
                    }
                }
            }

            // Primary Action CTA
            if (nearbyState.connectedEndpointId != null) {
                Button(
                    onClick = onSyncNow,
                    enabled = !nearbyState.isSyncing,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("nearby_sync_now_button")
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sync Tasks, Photos & Balances Now", fontWeight = FontWeight.Bold)
                }
            } else if (nearbyState.mode == NearbySessionMode.IDLE) {
                Button(
                    onClick = {
                        if (hasAllNearbyPerms()) {
                            launchSession()
                        } else {
                            permissionLauncher.launch(requiredPerms)
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag(
                            if (isParentHub) "nearby_start_advertising_button"
                            else "nearby_start_discovery_button"
                        )
                ) {
                    Icon(
                        imageVector = if (isParentHub) Icons.Rounded.WifiTethering else Icons.AutoMirrored.Rounded.BluetoothSearching,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isParentHub) {
                            "Start ${familyName.ifBlank { "TidyPay" }} Pairing Hub"
                        } else {
                            "Scan for Nearby Parent Hub"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            OutlinedButton(
                onClick = onStopAndDismiss,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(if (nearbyState.connectedEndpointId != null) "Done & Disconnect" else "Close")
            }
        }
    }
}
