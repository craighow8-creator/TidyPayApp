package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.foundation.layout.heightIn
import com.example.ui.components.TidySheetDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.LocalProofImage
import com.example.data.ChildProfile
import com.example.data.ChoreCategory
import com.example.data.ChoreJob
import com.example.data.ChoreRewardType
import com.example.data.ChoreStatus
import com.example.data.LocalProofStore
import com.example.data.WeekdayScheduleMask
import com.example.data.formatCurrencyPence
import com.example.data.formatDueDate
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.AgeModePresentation
import com.example.ui.components.ChoreFocusTimerPanel
import com.example.ui.components.KidChoreProposalDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyEmptyStateCard
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidyTokens
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.components.tidyHorizontalEdgeFade
import com.example.ui.components.tidyPressScale
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardTranslucent
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavIndicator
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import kotlinx.coroutines.launch
import com.example.ui.theme.TidyPrimaryText
import androidx.compose.foundation.shape.CircleShape

private enum class ChoreSortOption(val label: String) {
    DEFAULT("Default Order"),
    HIGHEST_PAY("Highest Pay"),
    SOONEST_DUE("Soonest Due"),
    ONLY_AVAILABLE("Available Only")
}

@Composable
fun EarnMoneyScreen(
    data: TidyPayDashboardData,
    canEditActiveChild: Boolean,
    proofStore: LocalProofStore,
    proofVersion: Int,
    onBackClick: () -> Unit,
    onClaimChore: (ChoreJob) -> Unit,
    onReleaseChore: (ChoreJob) -> Unit,
    onSubmitChoreForApproval: (ChoreJob) -> Unit,
    onChorePhotoAttached: (String, Boolean) -> Unit,
    onOpenParentMode: () -> Unit = {},
    onStartChoreTimer: (String) -> Unit = {},
    onPauseChoreTimer: (String) -> Unit = {},
    onResetChoreTimer: (String) -> Unit = {},
    onSubmitJobProposal: (String, Long, String, Long) -> Unit = { _, _, _, _ -> }
) {
    val activeChild = data.activeChild ?: return
    val ageUi = remember(activeChild.ageModeEnum) { AgeModePresentation.forMode(activeChild.ageModeEnum) }
    val currency = data.settings.currencySymbol
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    var selectedCategory by remember { mutableStateOf<ChoreCategory?>(null) }
    var sortOption by remember { mutableStateOf(ChoreSortOption.DEFAULT) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showProposalDialog by remember { mutableStateOf(false) }
    var claimConfirmChore by remember { mutableStateOf<ChoreJob?>(null) }
    var pendingPhotoTarget by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // choreId to isBefore
    var cameraError by remember { mutableStateOf<String?>(null) }
    var photoRequiredChoreId by remember { mutableStateOf<String?>(null) }
    var inspectingAuditChore by remember { mutableStateOf<ChoreJob?>(null) }

    val cameraController = com.example.ui.components.rememberLiveCameraCaptureController(
        proofStore = proofStore,
        onCaptured = {
            val target = pendingPhotoTarget
            pendingPhotoTarget = null
            cameraError = null
            if (target != null) {
                val (choreId, isBefore) = target
                photoRequiredChoreId = null
                onChorePhotoAttached(choreId, isBefore)
            }
        },
        onError = { msg ->
            cameraError = msg
            pendingPhotoTarget = null
        }
    )

    val relevantChores = remember(data.chores, activeChild.id, data.todayDayCode) {
        data.chores.filter { chore ->
            val assignedToChild = chore.assignedChildId.isBlank() ||
                chore.assignedChildId == activeChild.id ||
                chore.claimedByChildId == activeChild.id
            val visibleToday = chore.statusEnum != ChoreStatus.AVAILABLE ||
                WeekdayScheduleMask.isActiveOnDayCode(chore.activeDaysMask, data.todayDayCode)
            chore.statusEnum != ChoreStatus.PROPOSED && assignedToChild && visibleToday
        }
    }

    val categoryCounts = remember(relevantChores) {
        ChoreCategory.entries.associateWith { cat ->
            relevantChores.count { it.categoryEnum == cat }
        }
    }

    val displayedChores = remember(relevantChores, selectedCategory, sortOption) {
        val byCategory = if (selectedCategory == null) relevantChores
        else relevantChores.filter { it.categoryEnum == selectedCategory }

        when (sortOption) {
            ChoreSortOption.DEFAULT -> byCategory
            ChoreSortOption.HIGHEST_PAY -> byCategory.sortedByDescending { it.rewardPence }
            ChoreSortOption.SOONEST_DUE -> byCategory.sortedBy {
                if (it.dueDateEpochMs > 0L) it.dueDateEpochMs else Long.MAX_VALUE
            }
            ChoreSortOption.ONLY_AVAILABLE -> byCategory.filter {
                it.statusEnum == ChoreStatus.AVAILABLE && !it.isInCooldown()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TidyCanvas),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .testTag("earn_list"),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1) Single-Source Header + Native M3 FilterChip Strip (zero duplicate title card, zero redundant back arrow)
            item(key = "earn_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ageUi.choresScreenTitle,
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep,
                                modifier = Modifier
                                    .semantics { heading() }
                                    .testTag("earn_screen_title")
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = ageUi.choresSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier.testTag("earn_filter_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Filter and sort chores",
                                    tint = TidyNavyDeep
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                containerColor = TidyCardWhite
                            ) {
                                ChoreSortOption.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                fontWeight = if (sortOption == option) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (sortOption == option) TidyPrimaryText else TidyTextPrimary
                                            )
                                        },
                                        onClick = {
                                            sortOption = option
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (relevantChores.isNotEmpty()) {
                        val catScroll = rememberScrollState()
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .tidyHorizontalEdgeFade(
                                    showStartFade = catScroll.canScrollBackward,
                                    showEndFade = catScroll.canScrollForward
                                )
                                .horizontalScroll(catScroll),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TidyFilterChip(
                                label = "All Jobs",
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                modifier = Modifier.testTag("filter_cat_all")
                            )
                            ChoreCategory.entries.forEach { cat ->
                                val count = categoryCounts[cat] ?: 0
                                if (count > 0) {
                                    TidyFilterChip(
                                        label = "${cat.displayName} ($count)",
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                        modifier = Modifier.testTag("filter_cat_${cat.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (data.activeChildProposals.isNotEmpty()) {
                item(key = "earn_proposals_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Waiting for Parent Approval",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TidyNavyDeep,
                            modifier = Modifier.semantics { heading() }
                        )
                        data.activeChildProposals.forEach { proposal ->
                            Surface(
                                shape = RoundedCornerShape(TidyTokens.SubCardRadius),
                                color = TidyCardTranslucent,
                                border = BorderStroke(1.dp, TidyTintBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("kid_proposal_card_${proposal.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lightbulb,
                                        contentDescription = null,
                                        tint = TidyPrimaryText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = proposal.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TidyTextPrimary
                                        )
                                        Text(
                                            text = "Suggested ${formatCurrencyPence(proposal.rewardPence, currency)}" +
                                                if (proposal.screenTimeMinutes > 0L) " + ${proposal.screenTimeMinutes}m screen" else "",
                                            style = MaterialTheme.typography.bodySmall.tabular(),
                                            color = TidyTextSecondary
                                        )
                                    }
                                    StatusPill(
                                        label = "Pending",
                                        containerColor = TidySurfaceSubtle,
                                        contentColor = StatusPurpleText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (displayedChores.isEmpty()) {
                item(key = "earn_empty_state") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        TidyEmptyStateCard(
                            title = if (relevantChores.isEmpty()) "No extra jobs posted right now" else "No jobs in this category",
                            subtitle = if (relevantChores.isEmpty()) {
                                "Got a great idea to help around the house? Suggest a job and pitch a fair reward."
                            } else {
                                "Try switching back to All Jobs to browse every open family task."
                            },
                            icon = Icons.Rounded.TaskAlt,
                            iconTint = TidyPrimaryText,
                            iconContainerColor = StatusPurpleContainer,
                            actionLabel = if (relevantChores.isEmpty()) "Suggest a Job" else "Show All Jobs",
                            actionTestTag = "empty_chores_primary_cta",
                            onActionClick = if (relevantChores.isEmpty()) ({ showProposalDialog = true }) else ({ selectedCategory = null })
                        )
                    }
                }
            } else {
                items(displayedChores, key = { it.id }) { chore ->
                    val beforeFile = remember(chore.id, proofVersion) {
                        proofStore.getProofFileIfExists(LocalProofStore.choreBeforeKey(chore.id))
                    }
                    val afterFile = remember(chore.id, proofVersion) {
                        proofStore.getProofFileIfExists(LocalProofStore.choreAfterKey(chore.id))
                    }
                    ChoreJobCard(
                        chore = chore,
                        activeChild = activeChild,
                        ageUi = ageUi,
                        allChildren = data.children,
                        currencySymbol = currency,
                        canEdit = canEditActiveChild,
                        beforeFile = beforeFile,
                        afterFile = afterFile,
                        onRequestClaim = { claimConfirmChore = chore },
                        onRelease = { onReleaseChore(chore) },
                        onSubmitForApproval = {
                            val hasBefore = chore.hasBeforePhoto || beforeFile != null
                            val hasAfter = chore.hasAfterPhoto || afterFile != null
                            if (chore.requiresPhotoProof && (!hasBefore || !hasAfter)) {
                                photoRequiredChoreId = chore.id
                            } else {
                                photoRequiredChoreId = null
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSubmitChoreForApproval(chore)
                            }
                        },
                        showPhotoRequiredError = photoRequiredChoreId == chore.id,
                        onInspectAudit = { inspectingAuditChore = chore },
                        onTakeBeforePhoto = {
                            pendingPhotoTarget = chore.id to true
                            cameraError = null
                            cameraController.launch(LocalProofStore.choreBeforeKey(chore.id))
                        },
                        onTakeAfterPhoto = {
                            pendingPhotoTarget = chore.id to false
                            cameraError = null
                            cameraController.launch(LocalProofStore.choreAfterKey(chore.id))
                        },
                        onStartTimer = { onStartChoreTimer(chore.id) },
                        onPauseTimer = { onPauseChoreTimer(chore.id) },
                        onResetTimer = { onResetChoreTimer(chore.id) }
                    )
                }
            }
            item(key = "earn_suggest_footer") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    OutlinedButton(
                        onClick = { showProposalDialog = true },
                        enabled = canEditActiveChild,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("suggest_chore_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = TidyPrimaryText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Suggest a Job",
                            color = TidyPrimaryText,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    // Claim Job Confirmation Dialog
    claimConfirmChore?.let { chore ->
        val beforeFile = remember(chore.id, proofVersion) {
            proofStore.getProofFileIfExists(LocalProofStore.choreBeforeKey(chore.id))
        }
        TidySheetDialog(
            onDismissRequest = { claimConfirmChore = null },
            title = { Text("Claim \"${chore.title}\"?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Payout: ${formatCurrencyPence(chore.rewardPence, currency)} · ~${chore.durationMins} mins",
                        style = MaterialTheme.typography.titleSmall,
                        color = TidyEmeraldOnContainer
                    )
                    if (chore.steps.isNotEmpty()) {
                        Text("Checklist to get approved:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        chore.steps.forEachIndexed { idx, step ->
                            Text("${idx + 1}. $step", style = MaterialTheme.typography.bodySmall, color = TidyTextSecondary)
                        }
                    }
                    Text(
                        text = "Tip: Snap a quick Before photo now so you can upload an After photo when finished!",
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                    if (beforeFile != null) {
                        LocalProofImage(
                            file = beforeFile,
                            contentDescription = "Before photo preview",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            pendingPhotoTarget = chore.id to true
                            cameraError = null
                            cameraController.launch(LocalProofStore.choreBeforeKey(chore.id))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("claim_chore_before_camera_button")
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (beforeFile != null) "Retake Before Photo" else "Take Live Before Photo")
                    }
                    Text(
                        text = "Live camera only — gallery uploads are disabled.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TidyTextMuted
                    )
                    if (!cameraError.isNullOrBlank()) {
                        Text(
                            text = cameraError.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusCoralText
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClaimChore(chore)
                        claimConfirmChore = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier.testTag("confirm_claim_chore_button")
                ) {
                    Text("Claim Job")
                }
            },
            dismissButton = {
                TextButton(onClick = { claimConfirmChore = null }) { Text("Cancel") }
            }
        )
    }

    if (showProposalDialog) {
        KidChoreProposalDialog(
            childName = activeChild.name,
            currencySymbol = currency,
            onSubmit = { title, suggestedPence, description, screenTimeMins ->
                onSubmitJobProposal(title, suggestedPence, description, screenTimeMins)
                showProposalDialog = false
            },
            onDismiss = { showProposalDialog = false }
        )
    }

    inspectingAuditChore?.let { target ->
        com.example.ui.components.AuditEvidenceViewerDialog(
            evidence = com.example.ui.components.AuditEvidenceUiModel(
                itemType = "chore",
                itemId = target.id,
                childId = target.claimedByChildId.ifBlank { target.assignedChildId },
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
            onDismiss = { inspectingAuditChore = null }
        )
    }
}

@Composable
private fun CategoryFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = CircleShape,
        color = if (selected) TidyNavIndicator else TidyCardWhite,
        border = BorderStroke(1.dp, if (selected) TidyPrimaryText.copy(alpha = 0.4f) else TidyOutlineSubtle),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable { onClick() }
            .testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) TidyNavyDeep else TidyTextSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoreJobCard(
    chore: ChoreJob,
    activeChild: ChildProfile,
    ageUi: AgeModePresentation,
    allChildren: List<ChildProfile>,
    currencySymbol: String,
    canEdit: Boolean,
    beforeFile: java.io.File?,
    afterFile: java.io.File?,
    onRequestClaim: () -> Unit,
    onRelease: () -> Unit,
    onSubmitForApproval: () -> Unit,
    onTakeBeforePhoto: () -> Unit,
    onTakeAfterPhoto: () -> Unit,
    showPhotoRequiredError: Boolean = false,
    onInspectAudit: () -> Unit = {},
    onStartTimer: () -> Unit = {},
    onPauseTimer: () -> Unit = {},
    onResetTimer: () -> Unit = {}
) {
    val assignedName = remember(chore.assignedChildId, allChildren) {
        if (chore.assignedChildId.isBlank()) null
        else allChildren.firstOrNull { it.id == chore.assignedChildId }?.name
    }
    val inCooldown = chore.isInCooldown()
    val hasBefore = chore.hasBeforePhoto || beforeFile != null
    val hasAfter = chore.hasAfterPhoto || afterFile != null
    val isMine = chore.claimedByChildId == activeChild.id || chore.claimedByChildId.isBlank()
    var expanded by remember {
        mutableStateOf(
            chore.rejectedReason.isNotBlank() ||
                (isMine && (chore.statusEnum == ChoreStatus.CLAIMED || chore.statusEnum == ChoreStatus.IN_PROGRESS))
        )
    }

    val valueText = when (chore.rewardTypeEnum) {
        ChoreRewardType.MONEY -> formatCurrencyPence(chore.rewardPence, currencySymbol)
        ChoreRewardType.POINTS -> "${chore.rewardPoints} pts"
        ChoreRewardType.BOTH -> formatCurrencyPence(chore.rewardPence, currencySymbol)
    }

    val cardInteraction = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardWhite,
        shadowElevation = TidyTokens.CardElevation,
        border = if (chore.rejectedReason.isNotBlank()) BorderStroke(1.5.dp, StatusAmberText.copy(alpha = 0.5f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .tidyPressScale(cardInteraction)
            .testTag("chore_card_${chore.id}")
    ) {
        val infoBlock: @Composable (Modifier) -> Unit = { infoMod ->
            Column(
                modifier = infoMod
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = LocalIndication.current
                    ) { expanded = !expanded }
            ) {
                Text(chore.title, style = MaterialTheme.typography.titleMedium, color = TidyTextPrimary)
                if (chore.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(chore.description, style = MaterialTheme.typography.bodySmall, color = TidyTextSecondary)
                }
                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = TidyTextMuted, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${chore.durationMins} mins" + if (chore.capLabel.isNotBlank()) " • ${chore.capLabel}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                    if (ageUi.showEfficiencyRateChip && chore.rewardPence > 0L && chore.durationMins > 0L) {
                        val hourlyPence = ((chore.rewardPence.toDouble() / chore.durationMins.toDouble()) * 60.0).toLong()
                        StatusPill(
                            label = "~${formatCurrencyPence(hourlyPence, currencySymbol)}/hr",
                            containerColor = StatusPurpleContainer,
                            contentColor = StatusPurpleText,
                            modifier = Modifier.testTag("chore_rate_chip_${chore.id}")
                        )
                    }
                }
                if (chore.requiresPhotoProof || chore.isAuditFailed || chore.rejectedReason.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (chore.requiresPhotoProof) {
                            com.example.ui.components.PhotoRequiredPill()
                        }
                        if (chore.rejectedReason.isNotBlank() && !chore.isAuditFailed) {
                            StatusPill(
                                label = "Needs Fix",
                                containerColor = StatusAmberContainer,
                                contentColor = StatusAmberText,
                                modifier = Modifier.testTag("chore_needs_fix_pill_${chore.id}")
                            )
                        }
                        if (chore.isAuditFailed) {
                            StatusPill(
                                label = "Voided",
                                containerColor = StatusCoralContainer,
                                contentColor = StatusCoralText,
                                modifier = Modifier.testTag("chore_voided_pill_${chore.id}")
                            )
                            com.example.ui.components.AuditFailedPill(
                                onClick = onInspectAudit,
                                testTag = "chore_audit_failed_pill_${chore.id}"
                            )
                        }
                    }
                }

                val nextRotationName = remember(chore.rotationChildIds, chore.rotationCursor, allChildren) {
                    chore.nextRotationChildId()?.let { nextId ->
                        allChildren.firstOrNull { it.id == nextId }?.name
                    }
                }

                if (chore.dueDateEpochMs > 0L || assignedName != null || (chore.isRotating && nextRotationName != null)) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (chore.dueDateEpochMs > 0L) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(formatDueDate(chore.dueDateEpochMs), style = MaterialTheme.typography.labelSmall, color = TidyPrimaryText)
                            }
                        }
                        if (chore.isRotating && nextRotationName != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.testTag("chore_rotation_pill_${chore.id}")
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, tint = StatusPurpleText, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                val turnLabel = if (chore.assignedChildId == activeChild.id) {
                                    "Your turn · Next: $nextRotationName"
                                } else {
                                    "${assignedName ?: "Turn"} → $nextRotationName"
                                }
                                Text(
                                    text = turnLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StatusPurpleText
                                )
                            }
                        } else if (assignedName != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = StatusPurpleText, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(assignedName, style = MaterialTheme.typography.labelSmall, color = StatusPurpleText)
                            }
                        }
                    }
                }
            }
        }

        val actionBlock: @Composable (Boolean) -> Unit = { stacked ->
            val alignEnd = if (stacked) Alignment.Start else Alignment.End
            val contentCol: @Composable () -> Unit = {
                if (stacked) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(valueText, style = MaterialTheme.typography.titleLarge.tabular(), fontWeight = FontWeight.ExtraBold, color = TidyNavyDeep)
                            if (chore.rewardTypeEnum == ChoreRewardType.BOTH && chore.rewardPoints > 0L) {
                                Text("+${chore.rewardPoints} pts", style = MaterialTheme.typography.labelSmall.tabular(), color = StatusPurpleText)
                            }
                        }
                        if (inCooldown) {
                            StatusPill(
                                label = "Locked ${chore.cooldownRemainingText()}",
                                containerColor = StatusAmberContainer,
                                contentColor = StatusAmberText
                            )
                        } else {
                            when (chore.statusEnum) {
                                ChoreStatus.AVAILABLE -> StatusPill("Available", TidyEmeraldContainer, TidyEmeraldOnContainer)
                                ChoreStatus.CLAIMED, ChoreStatus.IN_PROGRESS -> StatusPill("In Progress", StatusSkyContainer, StatusSkyText)
                                ChoreStatus.PROPOSED -> StatusPill("Pending Review", StatusPurpleContainer, StatusPurpleText)
                                ChoreStatus.AWAITING_APPROVAL -> StatusPill("Awaiting Approval", StatusAmberContainer, StatusAmberText)
                                ChoreStatus.APPROVED -> StatusPill("Approved", TidyEmeraldContainer, TidyEmeraldOnContainer)
                            }
                        }
                    }
                    if (!inCooldown) {
                        when (chore.statusEnum) {
                            ChoreStatus.AVAILABLE -> Button(
                                onClick = onRequestClaim,
                                enabled = canEdit,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("claim_chore_${chore.id}")
                            ) {
                                Text(ageUi.claimJobLabel, style = MaterialTheme.typography.labelLarge)
                            }
                            ChoreStatus.CLAIMED, ChoreStatus.IN_PROGRESS -> if (isMine && canEdit) {
                                Button(
                                    onClick = onSubmitForApproval,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("submit_chore_${chore.id}")
                                ) {
                                    Text(ageUi.markJobDoneLabel, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            else -> Unit
                        }
                    }
                } else {
                    Text(valueText, style = MaterialTheme.typography.titleLarge.tabular(), fontWeight = FontWeight.ExtraBold, color = TidyNavyDeep)
                    if (chore.rewardTypeEnum == ChoreRewardType.BOTH && chore.rewardPoints > 0L) {
                        Text("+${chore.rewardPoints} pts", style = MaterialTheme.typography.labelSmall.tabular(), color = StatusPurpleText)
                    }
                    if (inCooldown) {
                        StatusPill(
                            label = "Locked ${chore.cooldownRemainingText()}",
                            containerColor = StatusAmberContainer,
                            contentColor = StatusAmberText
                        )
                    } else {
                        when (chore.statusEnum) {
                            ChoreStatus.AVAILABLE -> {
                                StatusPill("Available", TidyEmeraldContainer, TidyEmeraldOnContainer)
                                Button(
                                    onClick = onRequestClaim,
                                    enabled = canEdit,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("claim_chore_${chore.id}")
                                ) {
                                    Text(ageUi.claimJobLabel, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            ChoreStatus.CLAIMED, ChoreStatus.IN_PROGRESS -> {
                                StatusPill("In Progress", StatusSkyContainer, StatusSkyText)
                                if (isMine && canEdit) {
                                    Button(
                                        onClick = onSubmitForApproval,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("submit_chore_${chore.id}")
                                    ) {
                                        Text(ageUi.markJobDoneLabel, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                            ChoreStatus.PROPOSED -> StatusPill("Pending Review", StatusPurpleContainer, StatusPurpleText)
                            ChoreStatus.AWAITING_APPROVAL -> StatusPill("Awaiting Approval", StatusAmberContainer, StatusAmberText)
                            ChoreStatus.APPROVED -> StatusPill("Approved", TidyEmeraldContainer, TidyEmeraldOnContainer)
                        }
                    }
                }
            }
            Column(
                horizontalAlignment = alignEnd,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = if (stacked) Modifier.fillMaxWidth() else Modifier
            ) {
                contentCol()
            }
        }

        Column(modifier = Modifier.padding(TidyTokens.CardPadding)) {
            val isLargeFont = LocalDensity.current.fontScale >= 1.25f
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackCardHeader = maxWidth < 340.dp || isLargeFont
                if (stackCardHeader) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        infoBlock(Modifier.fillMaxWidth())
                        actionBlock(true)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        infoBlock(Modifier.weight(1f))
                        Spacer(modifier = Modifier.width(12.dp))
                        actionBlock(false)
                    }
                }
            }

            if (inCooldown && chore.lastApprovedBy.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = StatusAmberText, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Recently completed by ${chore.lastApprovedBy} · Cooldown active",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusAmberText
                    )
                }
            }

            if (chore.rejectedReason.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusAmberContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusAmberText, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Parent sent back: ${chore.rejectedReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusAmberText
                        )
                    }
                }
            }

            // Expand / Collapse Checklist & Before/After Photos Row
            if (chore.steps.isNotEmpty() || (isMine && (chore.statusEnum == ChoreStatus.CLAIMED || chore.statusEnum == ChoreStatus.IN_PROGRESS))) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(
                            text = if (expanded) "Hide checklist & photos" else "Checklist & Before/After photos",
                            style = MaterialTheme.typography.labelMedium,
                            color = TidyPrimaryText
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = TidyPrimaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (isMine && canEdit && (chore.statusEnum == ChoreStatus.CLAIMED || chore.statusEnum == ChoreStatus.IN_PROGRESS)) {
                        TextButton(
                            onClick = onRelease,
                            modifier = Modifier.testTag("release_chore_${chore.id}")
                        ) {
                            Text("Release Job", style = MaterialTheme.typography.labelMedium, color = StatusCoralText)
                        }
                    }
                }
            }

            if (isMine && canEdit && (chore.statusEnum == ChoreStatus.CLAIMED || chore.statusEnum == ChoreStatus.IN_PROGRESS)) {
                Spacer(modifier = Modifier.height(8.dp))
                ChoreFocusTimerPanel(
                    chore = chore,
                    onStart = onStartTimer,
                    onPause = onPauseTimer,
                    onReset = onResetTimer,
                    headline = ageUi.timerHeadline
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    HorizontalDivider(color = TidyOutlineSubtle)
                    Spacer(modifier = Modifier.height(8.dp))

                    if (chore.steps.isNotEmpty()) {
                        Text(
                            text = "Checklist to get approved",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TidyTextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        chore.steps.forEachIndexed { idx, step ->
                            Text(
                                text = "${idx + 1}. $step",
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (isMine && canEdit && (chore.statusEnum == ChoreStatus.CLAIMED || chore.statusEnum == ChoreStatus.IN_PROGRESS)) {
                        Text(
                            text = "Before & After Photo Proof",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TidyTextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (showPhotoRequiredError && !hasAfter) {
                            Text(
                                text = "Capture live Before & After photos before submitting this job.",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = StatusAmberText,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PhotoProofSlotCard(
                                label = "Before Photo",
                                file = beforeFile,
                                attached = hasBefore,
                                locked = false,
                                onCamera = onTakeBeforePhoto,
                                modifier = Modifier.weight(1f)
                            )
                            PhotoProofSlotCard(
                                label = "After Photo",
                                file = afterFile,
                                attached = hasAfter,
                                locked = false,
                                onCamera = onTakeAfterPhoto,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = "Live camera only — gallery uploads are disabled.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TidyTextMuted,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoProofSlotCard(
    label: String,
    file: java.io.File?,
    attached: Boolean,
    locked: Boolean,
    onCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (locked) TidyCanvas else TidySurfaceSubtle,
        border = BorderStroke(1.dp, if (attached) TidyEmerald else TidyOutlineSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when {
                        locked -> Icons.Rounded.Lock
                        attached -> Icons.Rounded.CheckCircle
                        else -> Icons.Rounded.CameraAlt
                    },
                    contentDescription = null,
                    tint = when {
                        locked -> TidyTextMuted
                        attached -> TidyEmerald
                        else -> TidyPrimaryText
                    },
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (file != null) {
                LocalProofImage(
                    file = file,
                    contentDescription = label,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.height(6.dp))
            } else if (locked) {
                Text(
                    text = "Add Before photo first",
                    style = MaterialTheme.typography.labelSmall,
                    color = TidyTextMuted,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
            if (!locked) {
                OutlinedButton(
                    onClick = onCamera,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(if (attached) "Retake" else "Camera", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
