package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.ui.components.LocalProofImage
import com.example.data.ChildProfile
import com.example.data.DailyStandard
import com.example.data.DayScheduleType
import com.example.data.LocalProofStore
import com.example.data.StandardPeriod
import com.example.data.StandardTaskState
import com.example.data.StandardTimeGateStatus
import com.example.data.StandardTimeWindowEngine
import com.example.data.TransactionType
import com.example.data.WalletTransaction
import com.example.data.formatCurrencyPence
import com.example.data.formatShortTimestamp
import com.example.data.formatSignedCurrencyPence
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.HabitUndoConfirmDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyChipRow
import com.example.ui.components.TidyEmptyStateCard
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidyInlineStatus
import com.example.ui.components.TidyTabularDivider
import com.example.ui.components.TidyTokens
import com.example.ui.theme.TidyCardTranslucent
import com.example.ui.theme.TidyTintBorder
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.components.tidyPressScale
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyBorderControl
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyMarkerNeutral
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPillNeutral
import com.example.ui.theme.TidyStreakOrange
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import com.example.ui.theme.TidyOrangeText

@Composable
fun DailyStandardsScreen(
    data: TidyPayDashboardData,
    canEdit: Boolean,
    proofStore: LocalProofStore,
    proofVersion: Int,
    onProofUpdated: () -> Unit,
    onStandardProofAttached: (String, String) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onToggleStandard: (DailyStandard) -> Unit,
    onSetStandardState: ((DailyStandard, StandardTaskState) -> Unit)? = null,
    onCompleteAllToday: () -> Unit,
    onSuggestJob: () -> Unit = {}
) {
    BackHandler { onBack() }

    val child = data.activeChild ?: return
    val ageUi = remember(child.ageModeEnum) {
        com.example.ui.components.AgeModePresentation.forMode(child.ageModeEnum)
    }
    val standards = data.activeChildStandards
    val completedCount = standards.count { it.completedToday }
    val allDone = standards.isNotEmpty() && completedCount == standards.size
    val alreadyClaimedToday = child.weekCompletedDays.contains(data.todayDayCode)
    val sym = data.settings.currencySymbol
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    var pendingPhotoStandardId by remember { mutableStateOf<String?>(null) }
    var pendingUndoStandardId by remember { mutableStateOf<String?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var photoRequiredNoticeId by remember { mutableStateOf<String?>(null) }
    var inspectingAuditStandard by remember { mutableStateOf<DailyStandard?>(null) }

    val applyStandardState: (DailyStandard, StandardTaskState) -> Unit = { std, target ->
        val blockedByPhotoProof = target == StandardTaskState.COMPLETED &&
            std.requiresPhotoProof &&
            proofStore.getProofFileIfExists(LocalProofStore.standardProofKey(std.id)) == null
        if (blockedByPhotoProof) {
            photoRequiredNoticeId = std.id
        } else {
            photoRequiredNoticeId = null
            haptics.performHapticFeedback(
                if (target == StandardTaskState.COMPLETED) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
            if (onSetStandardState != null) {
                onSetStandardState(std, target)
            } else {
                onToggleStandard(std)
            }
        }
    }

    val cameraController = com.example.ui.components.rememberLiveCameraCaptureController(
        proofStore = proofStore,
        onCaptured = {
            val stdId = pendingPhotoStandardId
            pendingPhotoStandardId = null
            cameraError = null
            photoRequiredNoticeId = null
            onProofUpdated()
            if (stdId != null) onStandardProofAttached(stdId, child.id)
        },
        onError = { msg ->
            cameraError = msg
            pendingPhotoStandardId = null
        }
    )

    val grouped = remember(standards) {
        StandardPeriod.entries.mapNotNull { period ->
            val items = standards.filter { it.periodEnum == period }
            if (items.isEmpty()) null else period to items
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TidyCanvas)
    ) {
        // Clean Structural Header directly on canvas (single progress indicator, zero redundancy)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 4.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("standards_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Home",
                    tint = TidyNavyDeep
                )
            }
            Text(
                text = "${child.name}'s ${ageUi.standardsScreenTitle}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = TidyNavyDeep,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            Spacer(modifier = Modifier.width(8.dp))
            if (child.excusedToday) {
                TidyInlineStatus(
                    label = "Excused",
                    accentColor = StatusSkyText
                )
            } else {
                TidyInlineStatus(
                    label = if (allDone) "All Done" else "$completedCount/${standards.size}",
                    accentColor = if (allDone) TidyEmeraldOnContainer else TidyPrimaryText
                )
            }
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!canEdit) {
                    item(key = "standards_readonly_banner") {
                        Surface(
                            shape = RoundedCornerShape(TidyTokens.SubCardRadius),
                            color = TidyCardTranslucent,
                            border = BorderStroke(1.dp, TidyTintBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "View-only mode: this phone is assigned to another sibling.",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusAmberText,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (data.dayCalendarContext.hideSchoolOnlyHabits) {
                    item(key = "standards_calendar_banner") {
                        val calCtx = data.dayCalendarContext
                        val fgColor = when (calCtx.dayType) {
                            DayScheduleType.SCHOOL_HOLIDAY -> StatusAmberText
                            DayScheduleType.INSET_DAY -> StatusPurpleText
                            else -> TidyEmeraldOnContainer
                        }
                        Surface(
                            shape = RoundedCornerShape(TidyTokens.SubCardRadius),
                            color = TidyCardTranslucent,
                            border = BorderStroke(1.dp, TidyTintBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("standards_calendar_mode_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = fgColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${calCtx.dayType.badgeLabel} · ${calCtx.title}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = fgColor
                                    )
                                    Text(
                                        text = if (data.hiddenSchoolStandardsCount > 0) {
                                            "${data.hiddenSchoolStandardsCount} school-only ${if (data.hiddenSchoolStandardsCount == 1) "${com.example.TidyTerms.TERM_DAILY_STANDARD_LOWER} is" else "${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} are"} hidden today."
                                        } else {
                                            calCtx.detail
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TidyTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                if (grouped.isEmpty()) {
                    item(key = "standards_empty_state") {
                        TidyEmptyStateCard(
                            title = "All clear for today!",
                            subtitle = "Ask a parent to add morning or evening routines — or suggest an extra job to earn today!",
                            icon = Icons.Rounded.TaskAlt,
                            iconTint = TidyPrimaryText,
                            iconContainerColor = StatusPurpleContainer,
                            actionLabel = "Suggest a Job",
                            actionTestTag = "empty_standards_suggest_cta",
                            onActionClick = onSuggestJob
                        )
                    }
                }

                grouped.forEach { (period, periodItems) ->
                    item(key = "period_group_${period.name}") {
                        Surface(
                            shape = RoundedCornerShape(TidyTokens.CardRadius),
                            color = TidyCardTranslucent,
                            border = BorderStroke(1.dp, TidyTintBorder),
                            shadowElevation = TidyTokens.CardElevation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("standards_period_group_${period.name}")
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = period.displayName.uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TidyTextSecondary,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                    val doneInPeriod = periodItems.count { it.completedToday }
                                    Text(
                                        text = "$doneInPeriod / ${periodItems.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (doneInPeriod == periodItems.size) TidyEmeraldOnContainer else TidyTextSecondary
                                    )
                                }
                                TidyTabularDivider()
                                periodItems.forEachIndexed { idx, std ->
                                    if (idx > 0) {
                                        TidyTabularDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                    }
                                    val proofFile = remember(std.id, proofVersion) {
                                        proofStore.getProofFileIfExists(LocalProofStore.standardProofKey(std.id))
                                    }
                                    StandardChecklistCard(
                                        standard = std,
                                        currencySymbol = sym,
                                        canEdit = canEdit,
                                        timeGate = data.timeGateFor(std),
                                        proofFile = proofFile,
                                        showPhotoRequiredError = photoRequiredNoticeId == std.id,
                                        cameraError = if (photoRequiredNoticeId == std.id) cameraError else null,
                                        onToggle = {
                                            when (std.taskState) {
                                                StandardTaskState.NOT_STARTED,
                                                StandardTaskState.IN_PROGRESS -> applyStandardState(std, StandardTaskState.COMPLETED)
                                                StandardTaskState.COMPLETED -> pendingUndoStandardId = std.id
                                            }
                                        },
                                        onTakePhoto = {
                                            pendingPhotoStandardId = std.id
                                            cameraError = null
                                            cameraController.launch(LocalProofStore.standardProofKey(std.id))
                                        },
                                        onInspectAudit = { inspectingAuditStandard = std }
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "standards_complete_all_footer") {
                    val lockedClaimMessage = remember(standards, data.dayCalendarContext, data.currentLocalMinuteOfDay, child) {
                        StandardTimeWindowEngine.summarizeLockedStandardsMessage(
                            standards = standards,
                            dayCalendarContext = data.dayCalendarContext,
                            currentMinuteOfDay = data.currentLocalMinuteOfDay,
                            child = child
                        )
                    }
                    val missingProofStandards = remember(standards, proofVersion) {
                        standards.filter { std ->
                            !std.completedToday &&
                                std.requiresPhotoProof &&
                                proofStore.getProofFileIfExists(LocalProofStore.standardProofKey(std.id)) == null
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCompleteAllToday()
                        },
                        enabled = canEdit && !(allDone && alreadyClaimedToday) && lockedClaimMessage == null && missingProofStandards.isEmpty(),
                        shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (allDone && alreadyClaimedToday) TidyEmerald else MaterialTheme.colorScheme.primary,
                            contentColor = if (allDone && alreadyClaimedToday) Color.White else MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = TidyTokens.ButtonPadding,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("standards_complete_all_button")
                    ) {
                        Icon(
                            imageVector = when {
                                lockedClaimMessage != null && !allDone -> Icons.Rounded.Lock
                                missingProofStandards.isNotEmpty() -> Icons.Rounded.PhotoCamera
                                else -> Icons.Rounded.Check
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                allDone && alreadyClaimedToday -> "Today's Standards Claimed"
                                lockedClaimMessage != null && !allDone -> "Available Later Today"
                                missingProofStandards.isNotEmpty() -> "Photo Proof Required"
                                else -> "Complete & Claim Today's Standards"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (lockedClaimMessage != null && !allDone) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = lockedClaimMessage,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TidyTextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("standards_complete_all_locked_hint")
                        )
                    } else if (missingProofStandards.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Take a live proof photo for ${missingProofStandards.first().title} first.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusAmberText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("standards_complete_all_photo_hint")
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    val pendingUndoStandard = remember(pendingUndoStandardId, standards) {
        pendingUndoStandardId?.let { id -> standards.firstOrNull { it.id == id } }
    }
    if (pendingUndoStandard != null) {
        HabitUndoConfirmDialog(
            standard = pendingUndoStandard,
            onConfirmUndo = {
                applyStandardState(pendingUndoStandard, StandardTaskState.NOT_STARTED)
                pendingUndoStandardId = null
            },
            onDismiss = { pendingUndoStandardId = null }
        )
    }

    inspectingAuditStandard?.let { target ->
        com.example.ui.components.AuditEvidenceViewerDialog(
            evidence = com.example.ui.components.AuditEvidenceUiModel(
                itemType = "standard",
                itemId = target.id,
                childId = target.childId,
                title = target.title,
                auditStatus = target.auditStatusEnum,
                auditNote = target.auditNote,
                beforeThumbId = target.auditBeforeThumbId,
                afterThumbId = target.auditAfterThumbId,
                beforeCapturedAtMs = target.auditBeforeCapturedAtMs,
                afterCapturedAtMs = target.auditAfterCapturedAtMs,
                auditLoggedAtMs = target.auditLoggedAtMs,
                auditDateKey = target.auditDateKey
            ),
            proofStore = proofStore,
            proofVersion = proofVersion,
            onDismiss = { inspectingAuditStandard = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StandardChecklistCard(
    standard: DailyStandard,
    currencySymbol: String,
    canEdit: Boolean,
    timeGate: StandardTimeGateStatus,
    proofFile: java.io.File?,
    showPhotoRequiredError: Boolean = false,
    cameraError: String? = null,
    onToggle: () -> Unit,
    onTakePhoto: () -> Unit,
    onInspectAudit: () -> Unit = {}
) {
    var expanded by remember(standard.id, standard.flaggedNote, standard.isAuditFailed, showPhotoRequiredError) {
        mutableStateOf(standard.flaggedNote.isNotBlank() || standard.isAuditFailed || showPhotoRequiredError)
    }
    val checkInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (standard.flaggedNote.isNotBlank()) {
                    Modifier.background(StatusCoralContainer.copy(alpha = 0.25f))
                } else {
                    Modifier
                }
            )
            .tidyPressScale(checkInteraction)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val taskState = standard.taskState
                val reducedMotion = rememberReducedMotion()
                val visualStateKey = if (timeGate.isLocked) "LOCKED" else taskState.name
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .semantics {
                            role = Role.Checkbox
                            stateDescription = when {
                                timeGate.isLocked -> "Locked. ${timeGate.inlineMessage}"
                                taskState == StandardTaskState.COMPLETED -> "Completed"
                                taskState == StandardTaskState.IN_PROGRESS -> "In progress"
                                else -> "Not started"
                            }
                        }
                        .clickable(
                            enabled = canEdit && !timeGate.isLocked,
                            interactionSource = checkInteraction,
                            indication = androidx.compose.material3.ripple(bounded = false)
                        ) { onToggle() }
                        .testTag("std_check_${standard.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = visualStateKey,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                            } else {
                                (scaleIn(
                                    initialScale = 0.7f,
                                    animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
                                ) + fadeIn(tween(140))) togetherWith (scaleOut(targetScale = 0.8f) + fadeOut(tween(100)))
                            }
                        },
                        label = "std_check_anim_${standard.id}"
                    ) { stateKey ->
                        when (stateKey) {
                            "LOCKED" -> {
                                Surface(
                                    shape = CircleShape,
                                    color = TidyPillNeutral,
                                    border = BorderStroke(1.5.dp, TidyOutlineSubtle),
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Locked",
                                            tint = TidyTextMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            StandardTaskState.COMPLETED.name -> {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(TidyEmerald),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Completed",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            StandardTaskState.IN_PROGRESS.name -> {
                                Surface(
                                    shape = CircleShape,
                                    color = StatusSkyContainer,
                                    border = BorderStroke(1.8.dp, StatusSkyText),
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = "In Progress",
                                            tint = StatusSkyText,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                            else -> {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    border = BorderStroke(2.dp, TidyBorderControl),
                                    modifier = Modifier.size(26.dp)
                                ) {}
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                        .clickable { expanded = !expanded }
                ) {
                    Text(
                        text = standard.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TidyTextPrimary
                    )
                    if (standard.description.isNotBlank()) {
                        Text(
                            text = standard.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                    if (timeGate.isLocked) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.testTag("std_locked_msg_${standard.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = TidyTextMuted,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = timeGate.inlineMessage,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyTextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = formatCurrencyPence(standard.rewardPence, currencySymbol),
                            containerColor = TidyEmeraldContainer,
                            contentColor = TidyEmeraldOnContainer
                        )
                        if (taskState == StandardTaskState.IN_PROGRESS) {
                            StatusPill(
                                label = "In Progress",
                                containerColor = StatusSkyContainer,
                                contentColor = StatusSkyText
                            )
                        }
                        if (standard.sharedTeam) {
                            StatusPill(
                                label = "Team",
                                containerColor = StatusSkyContainer,
                                contentColor = StatusSkyText
                            )
                        }
                        if (standard.schoolOnly) {
                            StatusPill(
                                label = "School Days",
                                containerColor = StatusAmberContainer,
                                contentColor = StatusAmberText
                            )
                        }
                        if (standard.requiresPhotoProof) {
                            com.example.ui.components.PhotoRequiredPill()
                        }
                        if (standard.flaggedNote.isNotBlank() && !standard.isAuditFailed) {
                            StatusPill(
                                label = "Needs Fix",
                                containerColor = StatusCoralContainer,
                                contentColor = StatusCoralText,
                                modifier = Modifier.testTag("std_needs_fix_pill_${standard.id}")
                            )
                        }
                        if (standard.isAuditFailed) {
                            StatusPill(
                                label = "Voided",
                                containerColor = StatusCoralContainer,
                                contentColor = StatusCoralText,
                                modifier = Modifier.testTag("std_voided_pill_${standard.id}")
                            )
                            com.example.ui.components.AuditFailedPill(
                                onClick = onInspectAudit,
                                testTag = "std_audit_failed_pill_${standard.id}"
                            )
                        }
                        if (standard.verifiedByParent && !standard.isAuditFailed && standard.flaggedNote.isBlank()) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Verified by parent",
                                tint = TidyEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Hide steps" else "Show steps",
                        tint = TidyTextSecondary
                    )
                }
            }

            if (standard.flaggedNote.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusCoralContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = StatusCoralText,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Parent note: ${standard.flaggedNote}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = StatusCoralText
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    HorizontalDivider(color = TidyOutlineSubtle)
                    Spacer(modifier = Modifier.height(10.dp))
                    if (standard.steps.isNotEmpty()) {
                        Text(
                            text = "How to do it properly",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TidyTextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        standard.steps.forEachIndexed { idx, step ->
                            Row(
                                modifier = Modifier.padding(vertical = 2.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "${idx + 1}. ",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TidyPrimaryText
                                )
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyTextSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (proofFile != null) {
                        LocalProofImage(
                            file = proofFile,
                            contentDescription = "Standard proof photo",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    if (showPhotoRequiredError && proofFile == null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusAmberContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            Text(
                                text = "Take a live camera photo before marking this task done.",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = StatusAmberText,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (!cameraError.isNullOrBlank()) {
                        Text(
                            text = cameraError,
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusCoralText,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }

                    if (canEdit) {
                        OutlinedButton(
                            onClick = onTakePhoto,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("std_camera_button_${standard.id}")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (proofFile != null) "Retake Live Photo" else "Take Live Photo",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Text(
                            text = "Live camera only — gallery uploads are disabled.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TidyTextMuted,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

private enum class HistoryDayState {
    PASSED,
    SICK_FROZEN,
    PRE_LAUNCH,
    TODAY_IN_PROGRESS,
    FUTURE,
    MISSED
}

private fun calendarDayKey(year: Int, monthZeroBased: Int, dayOfMonth: Int): Int =
    year * 10000 + (monthZeroBased + 1) * 100 + dayOfMonth

private fun epochToDayKey(epochMs: Long): Int? {
    if (epochMs <= 0L) return null
    val c = Calendar.getInstance().apply { timeInMillis = epochMs }
    return calendarDayKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
}

private val HISTORY_WEEK_DAY_CODES = listOf("M", "T", "W", "Th", "F", "Sa", "Su")
private val HISTORY_WEEK_DAY_LABELS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StandardsHistorySheet(
    child: ChildProfile,
    transactions: List<WalletTransaction>,
    currencySymbol: String,
    householdCreatedAtEpochMs: Long = 0L,
    todayDayCode: String = "",
    todayIsoDate: String = "",
    effectiveStreakDays: Long? = null,
    onDismiss: () -> Unit
) {
    var monthOffset by remember { mutableIntStateOf(0) }
    val cal = remember(monthOffset) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
    }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOfWeekMonBased = ((cal.get(Calendar.DAY_OF_WEEK) + 5) % 7) // 0=Mon..6=Sun

    val todayCal = remember { Calendar.getInstance() }
    val todayYear = todayCal.get(Calendar.YEAR)
    val todayMonth = todayCal.get(Calendar.MONTH)
    val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)
    val todayKey = remember(todayYear, todayMonth, todayDay) {
        calendarDayKey(todayYear, todayMonth, todayDay)
    }

    val resolvedTodayDayCode = remember(todayDayCode, todayCal) {
        if (todayDayCode.isNotBlank()) todayDayCode
        else {
            val monIdx = ((todayCal.get(Calendar.DAY_OF_WEEK) + 5) % 7).coerceIn(0, 6)
            HISTORY_WEEK_DAY_CODES[monIdx]
        }
    }

    // Header month label stays crisp on a single line ("December" for current year, "Nov 2025" for other years)
    val monthHeaderLabel = remember(year, month, todayYear) {
        val pattern = if (year == todayYear) "MMMM" else "MMM yyyy"
        SimpleDateFormat(pattern, Locale.UK).format(cal.time)
    }
    val fullMonthLabel = remember(year, month) {
        SimpleDateFormat("MMMM yyyy", Locale.UK).format(cal.time)
    }

    // Authoritative cold-start tracking launch date: days strictly prior to this are neutral, NEVER red failures.
    val effectiveStartKey = remember(child.createdAtEpochMs, householdCreatedAtEpochMs, transactions, child.id, todayKey) {
        val earliestTxEpoch = transactions
            .asSequence()
            .filter { it.childId == child.id && it.typeEnum == TransactionType.EARN_STANDARD && it.createdAtEpochMs > 0L }
            .minOfOrNull { it.createdAtEpochMs } ?: 0L
        val earliestCompletedIsoKey = child.completedDateKeys
            .mapNotNull { iso ->
                val parts = iso.split("-")
                if (parts.size == 3) {
                    val y = parts[0].toIntOrNull()
                    val m = parts[1].toIntOrNull()
                    val d = parts[2].toIntOrNull()
                    if (y != null && m != null && d != null) y * 10000 + m * 100 + d else null
                } else null
            }
            .minOrNull()
        val epochKeys = listOfNotNull(
            epochToDayKey(child.createdAtEpochMs),
            epochToDayKey(householdCreatedAtEpochMs),
            epochToDayKey(earliestTxEpoch),
            earliestCompletedIsoKey
        )
        val earliest = epochKeys.minOrNull() ?: todayKey
        minOf(earliest, todayKey)
    }

    val childStdTxByDay = remember(transactions, child.id, year, month) {
        val map = mutableMapOf<Int, Long>()
        transactions.filter { it.childId == child.id && it.typeEnum == TransactionType.EARN_STANDARD }
            .forEach { tx ->
                if (tx.createdAtEpochMs <= 0L) return@forEach
                val c = Calendar.getInstance().apply { timeInMillis = tx.createdAtEpochMs }
                if (c.get(Calendar.YEAR) == year && c.get(Calendar.MONTH) == month) {
                    val d = c.get(Calendar.DAY_OF_MONTH)
                    map[d] = (map[d] ?: 0L) + tx.amountPence
                }
            }
        map
    }

    // Include current week completed days AND rollover-preserved completedDateKeys for this month
    val passedDays = remember(childStdTxByDay, child.weekCompletedDays, child.completedDateKeys, monthOffset, year, month) {
        val set = childStdTxByDay.keys.toMutableSet()
        val monthPrefix = String.format(Locale.US, "%04d-%02d-", year, month + 1)
        child.completedDateKeys.forEach { key ->
            if (key.startsWith(monthPrefix)) {
                key.removePrefix(monthPrefix).toIntOrNull()?.let { day ->
                    if (day in 1..daysInMonth) set.add(day)
                }
            }
        }
        if (monthOffset == 0) {
            val monCal = Calendar.getInstance().apply {
                firstDayOfWeek = Calendar.MONDAY
                set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            }
            HISTORY_WEEK_DAY_CODES.forEachIndexed { idx, code ->
                if (child.weekCompletedDays.contains(code)) {
                    val dCal = (monCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, idx) }
                    if (dCal.get(Calendar.MONTH) == month && dCal.get(Calendar.YEAR) == year) {
                        set.add(dCal.get(Calendar.DAY_OF_MONTH))
                    }
                }
            }
        }
        set
    }

    val sickFrozenDays = remember(child.excusedDateKeys, child.excusedToday, child.sickFreezeUntilIsoDate, year, month, daysInMonth, todayYear, todayMonth, todayDay) {
        val set = mutableSetOf<Int>()
        val monthPrefix = String.format(Locale.US, "%04d-%02d-", year, month + 1)
        child.excusedDateKeys.forEach { key ->
            if (key.startsWith(monthPrefix)) {
                key.removePrefix(monthPrefix).toIntOrNull()?.let { day ->
                    if (day in 1..daysInMonth) set.add(day)
                }
            }
        }
        if (child.excusedToday && year == todayYear && month == todayMonth) {
            set.add(todayDay)
        }
        set
    }

    fun classifyDay(y: Int, mZeroBased: Int, d: Int, isPassed: Boolean): HistoryDayState {
        val iso = String.format(Locale.US, "%04d-%02d-%02d", y, mZeroBased + 1, d)
        val isSick = (y == year && mZeroBased == month && sickFrozenDays.contains(d)) ||
            child.isSickFrozenOn(iso) ||
            (child.excusedToday && y == todayYear && mZeroBased == todayMonth && d == todayDay)
        if (isSick) return HistoryDayState.SICK_FROZEN
        if (isPassed) return HistoryDayState.PASSED
        val key = calendarDayKey(y, mZeroBased, d)
        return when {
            key < effectiveStartKey -> HistoryDayState.PRE_LAUNCH
            key > todayKey -> HistoryDayState.FUTURE
            key == todayKey -> HistoryDayState.TODAY_IN_PROGRESS
            else -> HistoryDayState.MISSED
        }
    }

    var selectedDay by remember(monthOffset) { mutableStateOf<Int?>(if (monthOffset == 0) todayDay else null) }

    val passedCount = passedDays.size
    val missedCount = remember(year, month, daysInMonth, passedDays, sickFrozenDays, effectiveStartKey, todayKey) {
        (1..daysInMonth).count { d ->
            classifyDay(year, month, d, passedDays.contains(d)) == HistoryDayState.MISSED
        }
    }
    val totalValue = childStdTxByDay.values.sum()
    val displayStreak = effectiveStreakDays ?: child.currentStreakDays

    val historySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = historySheetState,
        sheetMaxWidth = 640.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = TidyBorderControl.copy(alpha = 0.65f))
        },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = TidyCardWhite,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            // Single-line header with capped dynamic font scale so "December" never wraps onto two lines
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = baseDensity.density,
                    fontScale = baseDensity.fontScale.coerceAtMost(1.15f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("standards_history_header"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = com.example.TidyTerms.TERM_STANDARDS_HISTORY,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TidyTextPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 4.dp)
                            .semantics { heading() }
                            .testTag("standards_history_title")
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { monthOffset -= 1 },
                            modifier = Modifier.testTag("standards_history_prev_month")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronLeft,
                                contentDescription = "Previous month",
                                tint = TidyTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = monthHeaderLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TidyTextPrimary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.testTag("standards_history_month_label")
                        )
                        IconButton(
                            onClick = { if (monthOffset < 0) monthOffset += 1 },
                            enabled = monthOffset < 0,
                            modifier = Modifier.testTag("standards_history_next_month")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Next month",
                                tint = if (monthOffset < 0) TidyTextPrimary else TidyTextMuted.copy(alpha = 0.45f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Weekly Streak Chain (moved off main dashboard via progressive disclosure)
            Surface(
                shape = RoundedCornerShape(TidyTokens.SubCardRadius),
                color = TidySurfaceSubtle,
                border = BorderStroke(1.dp, TidyTintBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_weekly_streak_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "This Week",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = TidyNavyDeep
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = if (displayStreak > 0) TidyOrangeText else TidyTextMuted,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${displayStreak}-Day Streak",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = if (displayStreak > 0) StatusAmberText else TidyTextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val todayIndex = HISTORY_WEEK_DAY_CODES.indexOf(resolvedTodayDayCode).coerceAtLeast(0)
                    val weekDayKeys = remember(todayIsoDate, todayIndex, todayCal) {
                        val base = (todayCal.clone() as Calendar).apply {
                            if (todayIsoDate.isNotBlank()) {
                                val parts = todayIsoDate.split("-")
                                if (parts.size == 3) {
                                    val y = parts[0].toIntOrNull()
                                    val m = parts[1].toIntOrNull()
                                    val d = parts[2].toIntOrNull()
                                    if (y != null && m != null && d != null) {
                                        set(y, m - 1, d)
                                    }
                                }
                            }
                        }
                        HISTORY_WEEK_DAY_CODES.indices.map { idx ->
                            val c = (base.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, idx - todayIndex) }
                            calendarDayKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        HISTORY_WEEK_DAY_CODES.forEachIndexed { idx, code ->
                            val isToday = idx == todayIndex
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = HISTORY_WEEK_DAY_LABELS[idx],
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isToday) TidyPrimaryText else TidyTextSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val railColor = TidyOutlineSubtle
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 17.dp)
                                .height(2.dp)
                        ) {
                            drawLine(
                                color = railColor,
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width, size.height / 2f),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HISTORY_WEEK_DAY_CODES.forEachIndexed { idx, code ->
                                val isCompleted = child.weekCompletedDays.contains(code)
                                val isToday = idx == todayIndex
                                val slotKey = weekDayKeys[idx]
                                val slotIso = String.format(
                                    Locale.US,
                                    "%04d-%02d-%02d",
                                    slotKey / 10000,
                                    (slotKey % 10000) / 100,
                                    slotKey % 100
                                )
                                val isSickSlot = child.isSickFrozenOn(slotIso) || (isToday && child.excusedToday)
                                val isPreLaunch = idx < todayIndex && !isCompleted && !isSickSlot && slotKey < effectiveStartKey
                                val isPastMissed = idx < todayIndex && !isCompleted && !isSickSlot && !isPreLaunch
                                Box(
                                    modifier = Modifier.width(34.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        isSickSlot -> {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(StatusSkyContainer)
                                                    .testTag("streak_day_sick_$code"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(StatusSkyText)
                                                )
                                            }
                                        }
                                        isCompleted -> {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(TidyEmerald)
                                                    .testTag("streak_day_done_$code"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "${HISTORY_WEEK_DAY_LABELS[idx]} completed",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                        isToday -> {
                                            Surface(
                                                shape = CircleShape,
                                                color = TidyCardWhite,
                                                border = BorderStroke(1.5.dp, TidyPrimaryText),
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .testTag("streak_day_today_$code")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(TidyPrimaryText)
                                                    )
                                                }
                                            }
                                        }
                                        isPreLaunch -> {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(TidyPillNeutral)
                                                    .testTag("streak_day_prejoin_$code"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(TidyMarkerNeutral.copy(alpha = 0.65f))
                                                )
                                            }
                                        }
                                        isPastMissed -> {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(StatusCoralContainer)
                                                    .testTag("streak_day_missed_$code"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(StatusCoralText)
                                                )
                                            }
                                        }
                                        else -> {
                                            Surface(
                                                shape = CircleShape,
                                                color = TidyCardWhite,
                                                border = BorderStroke(1.dp, TidyTintBorder),
                                                modifier = Modifier.size(24.dp)
                                            ) {}
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatChipBox(
                    label = "Passed",
                    value = "$passedCount days",
                    bg = TidyEmeraldContainer,
                    fg = TidyEmeraldOnContainer,
                    modifier = Modifier.weight(1f).testTag("history_stat_passed")
                )
                StatChipBox(
                    label = "Missed",
                    value = "$missedCount days",
                    bg = if (missedCount > 0) StatusCoralContainer else TidySurfaceSubtle,
                    fg = if (missedCount > 0) StatusCoralText else TidyTextSecondary,
                    modifier = Modifier.weight(1f).testTag("history_stat_missed")
                )
                StatChipBox(
                    label = "Earned",
                    value = formatCurrencyPence(totalValue, currencySymbol),
                    bg = StatusSkyContainer,
                    fg = StatusSkyText,
                    modifier = Modifier.weight(1f).testTag("history_stat_earned")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 14-day Trend Sparkline Canvas (neutral muted gray dots for pre-launch/today/future; coral ONLY for post-launch missed past days)
            Text("Consistency Trend", style = MaterialTheme.typography.labelMedium, color = TidyTextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            val missDotColor = StatusCoralText
            val skyDotColor = StatusSkyText
            val neutralDotColor = TidyMarkerNeutral
            val trendAnchorDay = when {
                year < todayYear || (year == todayYear && month < todayMonth) -> daysInMonth
                year == todayYear && month == todayMonth -> todayDay
                else -> 1
            }
            val trendStates = remember(year, month, trendAnchorDay, passedDays, sickFrozenDays, effectiveStartKey, todayKey) {
                val anchorCal = Calendar.getInstance().apply { set(year, month, trendAnchorDay) }
                (13 downTo 0).map { offset ->
                    val slotCal = (anchorCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
                    val sy = slotCal.get(Calendar.YEAR)
                    val sm = slotCal.get(Calendar.MONTH)
                    val sd = slotCal.get(Calendar.DAY_OF_MONTH)
                    val slotPassed = if (sy == year && sm == month) {
                        passedDays.contains(sd)
                    } else {
                        val iso = String.format(Locale.US, "%04d-%02d-%02d", sy, sm + 1, sd)
                        child.completedDateKeys.contains(iso)
                    }
                    classifyDay(sy, sm, sd, slotPassed)
                }
            }
            val todayDotColor = TidyPrimaryText
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(TidyCanvas)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("standards_history_trend_canvas")
            ) {
                if (trendStates.size >= 2) {
                    val stepX = size.width / (trendStates.size - 1)
                    val coords = trendStates.mapIndexed { idx, state ->
                        val v = when (state) {
                            HistoryDayState.PASSED -> 1f
                            HistoryDayState.SICK_FROZEN -> 0.85f
                            HistoryDayState.MISSED -> 0.15f
                            HistoryDayState.PRE_LAUNCH,
                            HistoryDayState.TODAY_IN_PROGRESS,
                            HistoryDayState.FUTURE -> 0.45f
                        }
                        Offset(idx * stepX, size.height * (1f - v * 0.85f))
                    }
                    // Draw connecting baseline in muted gray, and highlight active post-launch segments in Emerald
                    val basePath = Path().apply {
                        coords.forEachIndexed { i, pt ->
                            if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                        }
                    }
                    drawPath(basePath, color = neutralDotColor.copy(alpha = 0.45f), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                    for (i in 0 until coords.lastIndex) {
                        val s1 = trendStates[i]
                        val s2 = trendStates[i + 1]
                        if (s1 == HistoryDayState.PASSED || s2 == HistoryDayState.PASSED) {
                            drawLine(
                                color = TidyEmerald,
                                start = coords[i],
                                end = coords[i + 1],
                                strokeWidth = 2.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    coords.forEachIndexed { idx, pt ->
                        val dotColor = when (trendStates[idx]) {
                            HistoryDayState.PASSED -> TidyEmerald
                            HistoryDayState.SICK_FROZEN -> skyDotColor
                            HistoryDayState.MISSED -> missDotColor
                            HistoryDayState.TODAY_IN_PROGRESS -> todayDotColor
                            HistoryDayState.PRE_LAUNCH,
                            HistoryDayState.FUTURE -> neutralDotColor
                        }
                        drawCircle(
                            color = dotColor,
                            radius = if (trendStates[idx] == HistoryDayState.PRE_LAUNCH) 2.8.dp.toPx() else 3.5.dp.toPx(),
                            center = pt
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Weekday Header Row
            Row(modifier = Modifier.fillMaxWidth()) {
                HISTORY_WEEK_DAY_CODES.forEach { d ->
                    Text(
                        text = d,
                        style = MaterialTheme.typography.labelSmall,
                        color = TidyTextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            val totalCells = firstDayOfWeekMonBased + daysInMonth
            val rows = (totalCells + 6) / 7
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (r in 0 until rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (c in 0 until 7) {
                            val cellIndex = r * 7 + c
                            val dayNum = cellIndex - firstDayOfWeekMonBased + 1
                            if (dayNum < 1 || dayNum > daysInMonth) {
                                Spacer(modifier = Modifier.weight(1f))
                            } else {
                                val dayState = classifyDay(year, month, dayNum, passedDays.contains(dayNum))
                                val isSelected = selectedDay == dayNum
                                val bgColor = when (dayState) {
                                    HistoryDayState.PASSED -> TidyEmeraldContainer
                                    HistoryDayState.SICK_FROZEN -> StatusSkyContainer
                                    HistoryDayState.PRE_LAUNCH -> TidySurfaceSubtle
                                    HistoryDayState.FUTURE -> TidyCanvas
                                    HistoryDayState.TODAY_IN_PROGRESS -> TidyPrimaryText.copy(alpha = 0.14f)
                                    HistoryDayState.MISSED -> StatusCoralContainer.copy(alpha = 0.55f)
                                }
                                val fgColor = when (dayState) {
                                    HistoryDayState.PASSED -> TidyEmeraldOnContainer
                                    HistoryDayState.SICK_FROZEN -> StatusSkyText
                                    HistoryDayState.PRE_LAUNCH -> TidyTextMuted.copy(alpha = 0.55f)
                                    HistoryDayState.FUTURE -> TidyTextMuted
                                    HistoryDayState.TODAY_IN_PROGRESS -> TidyPrimaryText
                                    HistoryDayState.MISSED -> StatusCoralText
                                }
                                val cellTag = when (dayState) {
                                    HistoryDayState.PASSED -> "history_day_passed_$dayNum"
                                    HistoryDayState.SICK_FROZEN -> "history_day_sick_$dayNum"
                                    HistoryDayState.PRE_LAUNCH -> "history_day_prelaunch_$dayNum"
                                    HistoryDayState.FUTURE -> "history_day_future_$dayNum"
                                    HistoryDayState.TODAY_IN_PROGRESS -> "history_day_today_$dayNum"
                                    HistoryDayState.MISSED -> "history_day_missed_$dayNum"
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = bgColor,
                                    border = when {
                                        isSelected -> BorderStroke(1.5.dp, TidyPrimaryText)
                                        dayState == HistoryDayState.SICK_FROZEN -> BorderStroke(1.dp, StatusSkyText.copy(alpha = 0.4f))
                                        dayState == HistoryDayState.TODAY_IN_PROGRESS -> BorderStroke(1.dp, TidyPrimaryText.copy(alpha = 0.45f))
                                        else -> null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { selectedDay = dayNum }
                                        .testTag(cellTag)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "$dayNum",
                                            style = MaterialTheme.typography.labelMedium.tabular(),
                                            fontWeight = if (dayState == HistoryDayState.PASSED || dayState == HistoryDayState.SICK_FROZEN || dayState == HistoryDayState.TODAY_IN_PROGRESS || isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = fgColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            selectedDay?.let { day ->
                Spacer(modifier = Modifier.height(12.dp))
                val dayState = classifyDay(year, month, day, passedDays.contains(day))
                val earned = childStdTxByDay[day] ?: 0L
                val statusMessage = when (dayState) {
                    HistoryDayState.PASSED -> "${com.example.TidyTerms.TERM_DAILY_STANDARDS} completed"
                    HistoryDayState.SICK_FROZEN -> "Sick Day — streak protected"
                    HistoryDayState.PRE_LAUNCH -> "Before TidyPay started — not tracked"
                    HistoryDayState.TODAY_IN_PROGRESS -> "In progress today — finish ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} to extend your streak"
                    HistoryDayState.FUTURE -> "Upcoming day"
                    HistoryDayState.MISSED -> "Missed day — no ${com.example.TidyTerms.TERM_STANDARDS_LOWER} logged"
                }
                val statusColor = when (dayState) {
                    HistoryDayState.PASSED -> TidyEmeraldOnContainer
                    HistoryDayState.SICK_FROZEN -> StatusSkyText
                    HistoryDayState.TODAY_IN_PROGRESS -> TidyPrimaryText
                    HistoryDayState.MISSED -> StatusCoralText
                    HistoryDayState.PRE_LAUNCH,
                    HistoryDayState.FUTURE -> TidyTextSecondary
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TidyCanvas,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("standards_history_selected_day_card")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Day $day · $fullMonthLabel",
                                style = MaterialTheme.typography.titleSmall,
                                color = TidyTextPrimary
                            )
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColor
                            )
                        }
                        if (earned > 0L) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatSignedCurrencyPence(earned, currencySymbol),
                                style = MaterialTheme.typography.titleSmall.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = TidyEmeraldOnContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChipBox(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                value,
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EarningsBreakdownSheet(
    child: ChildProfile,
    transactions: List<WalletTransaction>,
    pendingApprovalPence: Long,
    currencySymbol: String,
    onDismiss: () -> Unit
) {
    var filter by remember { mutableStateOf("ALL") } // ALL, STANDARDS, JOBS
    val childTx = remember(transactions, child.id) {
        transactions.filter { it.childId == child.id && it.amountPence > 0L }
    }
    val standardsSum = childTx.filter { it.typeEnum == TransactionType.EARN_STANDARD }.sumOf { it.amountPence }
    val jobsSum = childTx.filter {
        it.typeEnum == TransactionType.EARN_CHORE || it.typeEnum == TransactionType.EARN_BONUS
    }.sumOf { it.amountPence }

    val filtered = remember(childTx, filter) {
        when (filter) {
            "STANDARDS" -> childTx.filter { it.typeEnum == TransactionType.EARN_STANDARD }
            "JOBS" -> childTx.filter {
                it.typeEnum == TransactionType.EARN_CHORE || it.typeEnum == TransactionType.EARN_BONUS
            }
            else -> childTx
        }
    }

    val breakdownHaptics = rememberTidyHaptics()
    val breakdownSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = breakdownSheetState,
        sheetMaxWidth = 640.dp,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = TidyCardWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                "${child.name}'s Earnings Breakdown",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatChipBox("Standards", formatCurrencyPence(standardsSum, currencySymbol), TidyEmeraldContainer, TidyEmeraldOnContainer, Modifier.weight(1f))
                StatChipBox("Extra Jobs", formatCurrencyPence(jobsSum, currencySymbol), StatusSkyContainer, StatusSkyText, Modifier.weight(1f))
                StatChipBox("Pending", formatCurrencyPence(pendingApprovalPence, currencySymbol), StatusAmberContainer, StatusAmberText, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(12.dp))
            TidyChipRow {
                TidyFilterChip(
                    label = "All",
                    selected = filter == "ALL",
                    onClick = { filter = "ALL" }
                )
                TidyFilterChip(
                    label = "Standards",
                    selected = filter == "STANDARDS",
                    onClick = { filter = "STANDARDS" }
                )
                TidyFilterChip(
                    label = "Extra Jobs",
                    selected = filter == "JOBS",
                    onClick = { filter = "JOBS" }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            if (filtered.isEmpty()) {
                Text(
                    text = "No earnings logged in this category yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TidyTextSecondary,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered.take(20), key = { it.id }) { tx ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TidyCanvas,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.title, style = MaterialTheme.typography.titleSmall, color = TidyTextPrimary)
                                    Text(formatShortTimestamp(tx.createdAtEpochMs), style = MaterialTheme.typography.bodySmall, color = TidyTextMuted)
                                }
                                Text(
                                    text = formatSignedCurrencyPence(tx.amountPence, currencySymbol),
                                    style = MaterialTheme.typography.titleSmall.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = TidyEmeraldOnContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
