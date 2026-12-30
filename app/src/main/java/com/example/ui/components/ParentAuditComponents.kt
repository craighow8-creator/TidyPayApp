package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AuditStatus
import com.example.data.LocalProofStore
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import java.io.File

enum class AuditOverrideAction(
    val title: String,
    val subtitle: String
) {
    VOID_FAILURE(
        title = "Void Failure",
        subtitle = "Clear the failed audit and restore today's streak and unlock progress."
    ),
    MANUAL_APPROVE(
        title = "Manually Approve",
        subtitle = "Mark this task approved and immediately restore streak and unlock progress."
    ),
    ISSUE_BONUS(
        title = "Issue Bonus",
        subtitle = "Override the failure, restore progress, and credit a one-time bonus."
    )
}

data class AuditEvidenceUiModel(
    val itemType: String, // "standard" | "chore"
    val itemId: String,
    val childId: String,
    val title: String,
    val auditStatus: AuditStatus,
    val auditNote: String,
    val beforeThumbId: String,
    val afterThumbId: String,
    val beforeCapturedAtMs: Long,
    val afterCapturedAtMs: Long,
    val auditLoggedAtMs: Long,
    val auditDateKey: String
)

data class AuditLogSubmission(
    val note: String,
    val beforeProofKey: String,
    val afterProofKey: String,
    val beforeCapturedAtMs: Long,
    val afterCapturedAtMs: Long
)

@Composable
fun PhotoRequiredPill(
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = StatusAmberContainer,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoCamera,
                contentDescription = null,
                tint = StatusAmberText,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "Photo Required",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = StatusAmberText
            )
        }
    }
}

@Composable
fun AuditFailedPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "audit_failed_pill"
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = StatusCoralContainer,
        border = BorderStroke(1.dp, StatusCoralText.copy(alpha = 0.35f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = StatusCoralText,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "Parent Audit: Failed",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = StatusCoralText
            )
        }
    }
}

@Composable
fun AuditBlockedUnlockBanner(
    reason: String,
    modifier: Modifier = Modifier,
    onReviewTap: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StatusCoralContainer,
        border = BorderStroke(1.dp, StatusCoralText.copy(alpha = 0.3f)),
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onReviewTap != null) {
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onReviewTap)
                } else {
                    Modifier
                }
            )
            .testTag("audit_unlock_blocked_banner")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Gavel,
                contentDescription = null,
                tint = StatusCoralText,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Today's unlock is paused",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = StatusCoralText
                )
                Text(
                    text = reason.ifBlank {
                        "A parent logged a failed audit. Screen time, Rewards, and cashouts stay locked until a parent overrides it in Admin HQ."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusCoralText
                )
            }
        }
    }
}

/**
 * Parent-only dialog to capture live camera-only timestamped Before and After photos,
 * add an optional note, and void completion (removing streak credit and hard-blocking today's unlock).
 */
@Composable
fun ParentAuditLogDialog(
    itemType: String,
    itemId: String,
    itemTitle: String,
    childName: String,
    proofStore: LocalProofStore,
    proofVersion: Int,
    onDismiss: () -> Unit,
    onConfirmVoid: (AuditLogSubmission) -> Unit
) {
    var note by remember { mutableStateOf("") }
    var beforeKey by remember { mutableStateOf("") }
    var afterKey by remember { mutableStateOf("") }
    var beforeCapturedAtMs by remember { mutableLongStateOf(0L) }
    var afterCapturedAtMs by remember { mutableLongStateOf(0L) }
    var pendingSlot by remember { mutableStateOf<String?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val cameraController = rememberLiveCameraCaptureController(
        proofStore = proofStore,
        onCaptured = { result ->
            cameraError = null
            if (pendingSlot == "before") {
                beforeKey = result.proofKey
                beforeCapturedAtMs = result.capturedAtMs
            } else if (pendingSlot == "after") {
                afterKey = result.proofKey
                afterCapturedAtMs = result.capturedAtMs
            }
            pendingSlot = null
        },
        onError = { msg ->
            cameraError = msg
            pendingSlot = null
        }
    )

    val beforeFile = remember(beforeKey, proofVersion) {
        if (beforeKey.isBlank()) null else proofStore.getProofFileIfExists(beforeKey)
    }
    val afterFile = remember(afterKey, proofVersion) {
        if (afterKey.isBlank()) null else proofStore.getProofFileIfExists(afterKey)
    }
    val canSubmit = note.trim().isNotEmpty() ||
        (beforeFile != null && beforeCapturedAtMs > 0L) ||
        (afterFile != null && afterCapturedAtMs > 0L)
    val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.25f

    TidySheetDialog(
        onDismissRequest = onDismiss,
        title = { Text("Audit & Log Failure") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Add a short note (or optional live photo) for \"$itemTitle\" ($childName). Voiding removes streak credit and pauses today's unlock until you override it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
                Text(
                    text = "Live camera only — gallery uploads are disabled.",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = StatusAmberText
                )

                val beforeCard: @Composable (Modifier) -> Unit = { m ->
                    AuditCameraSlotCard(
                        label = "Current / Before",
                        file = beforeFile,
                        capturedAtMs = beforeCapturedAtMs,
                        testTag = "audit_capture_before_button",
                        onCaptureLive = {
                            pendingSlot = "before"
                            val ts = System.currentTimeMillis()
                            cameraController.launch(LocalProofStore.auditPhotoKey(itemType, itemId, "before", ts))
                        },
                        modifier = m
                    )
                }
                val afterCard: @Composable (Modifier) -> Unit = { m ->
                    AuditCameraSlotCard(
                        label = "After (optional)",
                        file = afterFile,
                        capturedAtMs = afterCapturedAtMs,
                        testTag = "audit_capture_after_button",
                        onCaptureLive = {
                            pendingSlot = "after"
                            val ts = System.currentTimeMillis()
                            cameraController.launch(LocalProofStore.auditPhotoKey(itemType, itemId, "after", ts))
                        },
                        modifier = m
                    )
                }
                if (isLargeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        beforeCard(Modifier.fillMaxWidth())
                        afterCard(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        beforeCard(Modifier.weight(1f))
                        afterCard(Modifier.weight(1f))
                    }
                }

                if (!cameraError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusCoralContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = cameraError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusCoralText,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                TidyTextField(
                    value = note,
                    onValueChange = { note = it.take(240) },
                    label = "Parent note (optional)",
                    placeholder = "e.g. Clothes still on floor under desk",
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audit_note_input")
                )

                if (!canSubmit) {
                    Text(
                        text = "Capture at least one live photo to void completion.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TidyTextMuted
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmVoid(
                        AuditLogSubmission(
                            note = note.trim(),
                            beforeProofKey = beforeKey,
                            afterProofKey = afterKey,
                            beforeCapturedAtMs = beforeCapturedAtMs,
                            afterCapturedAtMs = afterCapturedAtMs
                        )
                    )
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("audit_void_completion_button")
            ) {
                Text("Void Completion")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun AuditCameraSlotCard(
    label: String,
    file: File?,
    capturedAtMs: Long,
    testTag: String,
    onCaptureLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TidySurfaceSubtle,
        border = BorderStroke(1.dp, if (file != null) TidyEmerald else TidyOutlineSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (file != null) Icons.Rounded.CheckCircle else Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = if (file != null) TidyEmerald else TidyTextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = TidyTextPrimary
                )
            }
            if (file != null) {
                LocalProofImage(
                    file = file,
                    contentDescription = "$label audit photo",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(88.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Text(
                    text = formatAuditTimestamp(capturedAtMs),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = TidyTextSecondary
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TidyCanvas),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Not captured",
                        style = MaterialTheme.typography.labelSmall,
                        color = TidyTextMuted
                    )
                }
            }
            OutlinedButton(
                onClick = onCaptureLive,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(testTag)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (file != null) "Retake" else "Camera",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

/**
 * Transparent evidence viewer for both children ("Parent Audit: Failed" pill) and parents.
 * Shows timestamped Before/After photos (local file or Cloud Sync compressed thumbnail) + note.
 */
@Composable
fun AuditEvidenceViewerDialog(
    evidence: AuditEvidenceUiModel,
    proofStore: LocalProofStore,
    proofVersion: Int,
    onDismiss: () -> Unit,
    onParentOverrideClick: (() -> Unit)? = null
) {
    val beforeFile = remember(evidence.beforeThumbId, proofVersion) {
        if (evidence.beforeThumbId.isBlank()) null else proofStore.getProofFileIfExists(evidence.beforeThumbId)
    }
    val afterFile = remember(evidence.afterThumbId, proofVersion) {
        if (evidence.afterThumbId.isBlank()) null else proofStore.getProofFileIfExists(evidence.afterThumbId)
    }

    TidySheetDialog(
        onDismissRequest = onDismiss,
        title = { Text("Parent Audit: Failed") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusCoralContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = evidence.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = StatusCoralText
                        )
                        Text(
                            text = "Logged ${formatAuditTimestamp(evidence.auditLoggedAtMs)}. Today's unlock for screen time, Rewards, and cashouts is paused until a parent overrides this audit.",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = StatusCoralText
                        )
                    }
                }

                val isViewerLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.25f
                if (isViewerLargeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EvidencePhotoCard(
                            label = "Before",
                            file = beforeFile,
                            capturedAtMs = evidence.beforeCapturedAtMs,
                            modifier = Modifier.fillMaxWidth()
                        )
                        EvidencePhotoCard(
                            label = "After",
                            file = afterFile,
                            capturedAtMs = evidence.afterCapturedAtMs,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EvidencePhotoCard(
                            label = "Before",
                            file = beforeFile,
                            capturedAtMs = evidence.beforeCapturedAtMs,
                            modifier = Modifier.weight(1f)
                        )
                        EvidencePhotoCard(
                            label = "After",
                            file = afterFile,
                            capturedAtMs = evidence.afterCapturedAtMs,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (evidence.auditNote.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TidySurfaceSubtle,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Parent Note",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = TidyTextSecondary
                            )
                            Text(
                                text = evidence.auditNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TidyTextPrimary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (onParentOverrideClick != null) {
                Button(
                    onClick = onParentOverrideClick,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("audit_viewer_override_button")
                ) {
                    Text("Admin Override")
                }
            } else {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("audit_viewer_close_button")
                ) {
                    Text("Got It")
                }
            }
        },
        dismissButton = if (onParentOverrideClick != null) {
            {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close")
                }
            }
        } else {
            null
        }
    )
}

@Composable
private fun EvidencePhotoCard(
    label: String,
    file: File?,
    capturedAtMs: Long,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TidySurfaceSubtle,
        border = BorderStroke(1.dp, TidyOutlineSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = TidyNavyDeep
            )
            if (file != null) {
                LocalProofImage(
                    file = file,
                    contentDescription = "$label audit evidence photo",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TidyCanvas),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Syncing photo…",
                        style = MaterialTheme.typography.labelSmall,
                        color = TidyTextMuted
                    )
                }
            }
            Text(
                text = formatAuditTimestamp(capturedAtMs),
                style = MaterialTheme.typography.labelSmall,
                color = TidyTextSecondary
            )
        }
    }
}

/**
 * Flexible Admin Override dialog allowing parents to Void Failure, Manually Approve,
 * or Issue Bonus to immediately restore streak and unlock progress.
 */
@Composable
fun AdminOverrideDialog(
    itemTitle: String,
    childName: String,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirmOverride: (
        action: AuditOverrideAction,
        bonusPence: Long,
        bonusPoints: Long,
        note: String
    ) -> Unit
) {
    var selectedAction by remember { mutableStateOf(AuditOverrideAction.VOID_FAILURE) }
    var bonusPoundsInput by remember { mutableStateOf("1.00") }
    var bonusPointsInput by remember { mutableStateOf("25") }
    var note by remember { mutableStateOf("") }

    TidySheetDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = TidyEmerald
                )
                Text("Admin Override")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Override the failed audit on \"$itemTitle\" for $childName.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )

                AuditOverrideAction.entries.forEach { action ->
                    val selected = selectedAction == action
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) TidyEmeraldContainer.copy(alpha = 0.55f) else TidySurfaceSubtle,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) TidyEmerald else TidyOutlineSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedAction = action }
                            .testTag("override_action_${action.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { selectedAction = action }
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = action.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TidyTextPrimary
                                )
                                Text(
                                    text = action.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyTextSecondary
                                )
                            }
                        }
                    }
                }

                if (selectedAction == AuditOverrideAction.ISSUE_BONUS) {
                    val isOverrideLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.25f
                    if (isOverrideLargeFont) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            TidyTextField(
                                value = bonusPoundsInput,
                                onValueChange = { bonusPoundsInput = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                                label = "Bonus ($currencySymbol)",
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("override_bonus_amount_input")
                            )
                            TidyTextField(
                                value = bonusPointsInput,
                                onValueChange = { bonusPointsInput = it.filter { ch -> ch.isDigit() }.take(6) },
                                label = "Bonus pts",
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("override_bonus_points_input")
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TidyTextField(
                                value = bonusPoundsInput,
                                onValueChange = { bonusPoundsInput = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                                label = "Bonus ($currencySymbol)",
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("override_bonus_amount_input")
                            )
                            TidyTextField(
                                value = bonusPointsInput,
                                onValueChange = { bonusPointsInput = it.filter { ch -> ch.isDigit() }.take(6) },
                                label = "Bonus pts",
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("override_bonus_points_input")
                            )
                        }
                    }
                }

                TidyTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = "Override note (optional)",
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("override_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bonusPence = if (selectedAction == AuditOverrideAction.ISSUE_BONUS) {
                        ((bonusPoundsInput.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceIn(0L, 100_000L)
                    } else 0L
                    val bonusPoints = if (selectedAction == AuditOverrideAction.ISSUE_BONUS) {
                        (bonusPointsInput.toLongOrNull() ?: 0L).coerceIn(0L, 100_000L)
                    } else 0L
                    onConfirmOverride(selectedAction, bonusPence, bonusPoints, note.trim())
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TidyEmerald,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("override_confirm_button")
            ) {
                Text("Apply Override")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
