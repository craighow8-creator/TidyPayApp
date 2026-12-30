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
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DailyStandard
import com.example.data.StandardPeriod
import com.example.data.StandardTaskState
import com.example.data.StandardTimeGateStatus
import com.example.data.formatCurrencyPence
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPillNeutral
import com.example.ui.theme.TidyStreakOrange
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import java.io.File
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidyOrangeText
import androidx.compose.foundation.shape.CircleShape

/**
 * Confirmation dialog preventing accidental resets of completed Daily Standards.
 * Explicitly alerts the user if a parent has already verified the habit today.
 */
@Composable
fun HabitUndoConfirmDialog(
    standard: DailyStandard,
    onConfirmUndo: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    TidySheetDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("habit_undo_confirm_dialog"),
        icon = {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Undo,
                contentDescription = null,
                tint = StatusCoralText,
                modifier = Modifier.size(26.dp)
            )
        },
        title = {
            Text(
                text = "Undo completed ${com.example.TidyTerms.TERM_DAILY_STANDARD_LOWER}?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TidyNavyDeep,
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Mark \"${standard.title}\" as not done yet? You can start and complete it again anytime today.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TidyTextSecondary
                )
                if (standard.verifiedByParent) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusAmberContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = StatusAmberText,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "A parent already verified this ${com.example.TidyTerms.TERM_DAILY_STANDARD_LOWER} today. Undoing it will clear their check.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = StatusAmberText
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.confirm()
                    onConfirmUndo()
                },
                shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("habit_undo_confirm_button")
            ) {
                Text("Undo Completion", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("habit_undo_cancel_button")
            ) {
                Text("Keep Done", fontWeight = FontWeight.SemiBold, color = TidyPrimaryText)
            }
        }
    )
}

/**
 * Modal detail sheet opened when tapping a Today's Focus habit card body.
 * Displays full description, step-by-step instructions, parent notes, proof photo,
 * and explicit state actions separate from accidental card taps.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HabitDetailBottomSheet(
    standard: DailyStandard,
    currencySymbol: String,
    canEdit: Boolean,
    proofFile: File?,
    timeGate: StandardTimeGateStatus? = null,
    onStart: () -> Unit,
    onMarkDone: () -> Unit,
    onResetToStart: () -> Unit,
    onRequestUndoCompleted: () -> Unit,
    onOpenFullChecklist: () -> Unit,
    onDismiss: () -> Unit,
    onTakePhotoProof: (() -> Unit)? = null,
    cameraError: String? = null
) {
    val (icon, iconBg, iconTint) = when (standard.periodEnum) {
        StandardPeriod.MORNING -> Triple(Icons.Rounded.Bed, StatusPurpleContainer, StatusPurpleText)
        StandardPeriod.AFTER_SCHOOL -> Triple(Icons.AutoMirrored.Rounded.MenuBook, StatusSkyContainer, StatusSkyText)
        StandardPeriod.EVENING -> Triple(Icons.Rounded.NightsStay, StatusAmberContainer, TidyOrangeText)
    }

    val isFlagged = standard.flaggedNote.isNotBlank()
    val isTimeLocked = timeGate?.isLocked == true && !standard.completedToday
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTidyHaptics()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 640.dp,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = TidyCardWhite,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("habit_detail_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = standard.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = TidyNavyDeep,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = standard.periodEnum.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    isFlagged -> StatusPill("Fix Needed", StatusCoralContainer, StatusCoralText)
                    standard.taskState == StandardTaskState.COMPLETED -> StatusPill("Completed", TidyEmeraldContainer, TidyEmeraldOnContainer)
                    standard.taskState == StandardTaskState.IN_PROGRESS -> StatusPill("In Progress", StatusSkyContainer, StatusSkyText)
                    else -> StatusPill("Not Started", TidyPillNeutral, TidyTextSecondary)
                }
                if (standard.rewardPence > 0L) {
                    StatusPill(
                        label = "+${formatCurrencyPence(standard.rewardPence, currencySymbol)}",
                        containerColor = TidyEmeraldContainer,
                        contentColor = TidyEmeraldOnContainer
                    )
                }
                if (standard.sharedTeam) {
                    StatusPill("Team ${com.example.TidyTerms.TERM_STANDARD}", StatusSkyContainer, StatusSkyText)
                }
                if (standard.schoolOnly) {
                    StatusPill("School Days", StatusAmberContainer, StatusAmberText)
                }
                if (standard.verifiedByParent) {
                    Surface(
                        shape = CircleShape,
                        color = TidyEmeraldContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Verified by parent",
                                tint = TidyEmeraldOnContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Parent Verified",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyEmeraldOnContainer
                            )
                        }
                    }
                }
            }

            if (isFlagged) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StatusCoralContainer,
                    border = BorderStroke(1.dp, StatusCoralText.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = StatusCoralText,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Parent Feedback",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = StatusCoralText
                            )
                            Text(
                                text = standard.flaggedNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusCoralText
                            )
                        }
                    }
                }
            }

            if (standard.description.isNotBlank()) {
                Text(
                    text = standard.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TidyTextPrimary
                )
            }

            if (standard.steps.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = TidySurfaceSubtle,
                    border = BorderStroke(1.dp, TidyOutlineSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "How to do it properly",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = TidyNavyDeep
                        )
                        standard.steps.forEachIndexed { idx, step ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TidyPrimaryText
                                )
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyTextSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            if (proofFile != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Attached Proof Photo",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep
                    )
                    LocalProofImage(
                        file = proofFile,
                        contentDescription = "${com.example.TidyTerms.TERM_DAILY_STANDARD} proof photo",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }

            HorizontalDivider(color = TidyOutlineSubtle)

            if (isTimeLocked) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = TidySurfaceSubtle,
                    border = BorderStroke(1.dp, TidyOutlineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("habit_detail_locked_notice")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = TidyTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = timeGate.inlineMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TidyTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            val needsProofPhoto = standard.requiresPhotoProof && proofFile == null
            val takePhotoCallback = onTakePhotoProof
            val showInlineTakePhoto = canEdit && takePhotoCallback != null && (standard.requiresPhotoProof || proofFile != null) && !isTimeLocked
            if (canEdit) {
                when {
                    isFlagged -> {
                        Button(
                            onClick = {
                                haptics.confirm()
                                onMarkDone()
                                onDismiss()
                            },
                            enabled = !isTimeLocked && !needsProofPhoto,
                            shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TidyEmerald,
                                contentColor = Color.White,
                                disabledContainerColor = TidyPillNeutral,
                                disabledContentColor = TidyTextMuted
                            ),
                            contentPadding = TidyTokens.ButtonPadding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("habit_detail_action_done")
                        ) {
                            Icon(
                                imageVector = when {
                                    isTimeLocked -> Icons.Rounded.Lock
                                    needsProofPhoto -> Icons.Rounded.PhotoCamera
                                    else -> Icons.Rounded.Check
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (needsProofPhoto) "Photo Proof Required" else "Mark Fixed & Done", fontWeight = FontWeight.Bold)
                        }
                    }
                    standard.taskState == StandardTaskState.NOT_STARTED -> {
                        Button(
                            onClick = {
                                haptics.tick()
                                onStart()
                                onDismiss()
                            },
                            enabled = !isTimeLocked,
                            shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                disabledContainerColor = TidyPillNeutral,
                                disabledContentColor = TidyTextMuted
                            ),
                            contentPadding = TidyTokens.ButtonPadding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("habit_detail_action_start")
                        ) {
                            Icon(
                                imageVector = if (isTimeLocked) Icons.Rounded.Lock else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Start ${com.example.TidyTerms.TERM_STANDARD}", fontWeight = FontWeight.Bold)
                        }
                    }
                    standard.taskState == StandardTaskState.IN_PROGRESS -> {
                        Button(
                            onClick = {
                                haptics.confirm()
                                onMarkDone()
                                onDismiss()
                            },
                            enabled = !isTimeLocked && !needsProofPhoto,
                            shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TidyEmerald,
                                contentColor = Color.White,
                                disabledContainerColor = TidyPillNeutral,
                                disabledContentColor = TidyTextMuted
                            ),
                            contentPadding = TidyTokens.ButtonPadding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("habit_detail_action_done")
                        ) {
                            Icon(
                                imageVector = when {
                                    isTimeLocked -> Icons.Rounded.Lock
                                    needsProofPhoto -> Icons.Rounded.PhotoCamera
                                    else -> Icons.Rounded.Check
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (needsProofPhoto) "Photo Proof Required" else "Mark Done", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                haptics.tick()
                                onResetToStart()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                            border = BorderStroke(1.dp, TidyOutlineSubtle),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("habit_detail_action_reset")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = TidyTextSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Back to Start", color = TidyTextSecondary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    else -> {
                        OutlinedButton(
                            onClick = {
                                haptics.tick()
                                onDismiss()
                                onRequestUndoCompleted()
                            },
                            shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                            border = BorderStroke(1.dp, StatusCoralText.copy(alpha = 0.35f)),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("habit_detail_action_undo")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, tint = StatusCoralText, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Undo Completion", color = StatusCoralText, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (showInlineTakePhoto) {
                OutlinedButton(
                    onClick = {
                        haptics.tick()
                        takePhotoCallback()
                    },
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    border = BorderStroke(1.dp, TidyPrimaryText.copy(alpha = 0.4f)),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("habit_detail_take_photo_button")
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (proofFile != null) "Retake Live Proof Photo" else "Take Live Proof Photo",
                        color = TidyPrimaryText,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (!cameraError.isNullOrBlank()) {
                    Text(
                        text = cameraError,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusCoralText
                    )
                }
            } else {
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenFullChecklist()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("habit_detail_open_checklist")
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (proofFile != null) "Manage Proof in Full Checklist" else "Add Photo Proof in Full Checklist",
                        color = TidyPrimaryText,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
