package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import com.example.TidyTerms
import com.example.ui.components.TidySheetDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.ChoreCategory
import com.example.data.ChoreJob
import com.example.data.ChoreRewardType
import com.example.data.ChoreScheduleType
import com.example.data.DailyStandard
import com.example.data.RewardCategory
import com.example.data.RewardItem
import com.example.data.ScreenTimeBankEngine
import com.example.data.StandardPeriod
import com.example.data.StandardTimeWindowEngine
import com.example.data.WeekdayScheduleMask
import com.example.data.formatDueDate
import com.example.ui.components.AgeModeSelectorChips
import com.example.ui.components.ChildAvatarCircle
import com.example.ui.components.ChildAvatarPhotoSection
import com.example.ui.components.LocalChildAvatarContext
import com.example.ui.components.TidyAdvancedOptionsAccordion
import com.example.ui.components.TidyChipRow
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidyQuickAmountRow
import com.example.ui.components.TidySwitch
import com.example.ui.components.TidyTextField
import com.example.ui.components.TidyWeekdayPickerRow
import com.example.ui.components.UnsavedChangesDiscardDialog
import com.example.ui.components.parseAvatarColor
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.components.tidyHorizontalEdgeFade
import com.example.ui.components.tidyShake
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.TidyAvatarSwatches
import com.example.ui.theme.TidyBlueSurfaceTint
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPillNeutral
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import java.util.Locale
import kotlin.math.roundToLong

private val COOLDOWN_OPTIONS = listOf(0L to "None", 12L to "12h", 24L to "24h", 48L to "48h", 72L to "72h")
private val SPOT_ROOMS = listOf("Bedroom", "Kitchen", "Bathroom", "Garden", "Hall / Stairs", "Playroom")
private val ISSUE_PRESETS = listOf("Left mess behind", "Arguing / answering back", "Ignored screen limit", "Skipped bedtime", "Didn't finish chore")
private val SENDBACK_REASONS = listOf("Missed a spot", "Not put away properly", "Please add After photo", "Check checklist steps")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoreEditorDialog(
    initial: ChoreJob?,
    children: List<ChildProfile>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (
        choreId: String?,
        title: String,
        description: String,
        category: ChoreCategory,
        rewardPence: Long,
        rewardPoints: Long,
        rewardType: ChoreRewardType,
        durationMins: Long,
        capLabel: String,
        scheduleType: ChoreScheduleType,
        dueDateEpochMs: Long,
        assignedChildId: String,
        steps: List<String>,
        cooldownHours: Long,
        rotationChildIds: List<String>
    ) -> Unit,
    onSaveWithScreenTime: ((
        choreId: String?,
        title: String,
        description: String,
        category: ChoreCategory,
        rewardPence: Long,
        rewardPoints: Long,
        rewardType: ChoreRewardType,
        durationMins: Long,
        capLabel: String,
        scheduleType: ChoreScheduleType,
        dueDateEpochMs: Long,
        assignedChildId: String,
        steps: List<String>,
        cooldownHours: Long,
        rotationChildIds: List<String>,
        screenTimeMinutes: Long
    ) -> Unit)? = null,
    onSaveWithSchedule: ((
        choreId: String?,
        title: String,
        description: String,
        category: ChoreCategory,
        rewardPence: Long,
        rewardPoints: Long,
        rewardType: ChoreRewardType,
        durationMins: Long,
        capLabel: String,
        scheduleType: ChoreScheduleType,
        dueDateEpochMs: Long,
        assignedChildId: String,
        steps: List<String>,
        cooldownHours: Long,
        rotationChildIds: List<String>,
        screenTimeMinutes: Long,
        activeDaysMask: Int
    ) -> Unit)? = null,
    onSaveWithPhotoProof: ((
        choreId: String?,
        title: String,
        description: String,
        category: ChoreCategory,
        rewardPence: Long,
        rewardPoints: Long,
        rewardType: ChoreRewardType,
        durationMins: Long,
        capLabel: String,
        scheduleType: ChoreScheduleType,
        dueDateEpochMs: Long,
        assignedChildId: String,
        steps: List<String>,
        cooldownHours: Long,
        rotationChildIds: List<String>,
        screenTimeMinutes: Long,
        activeDaysMask: Int,
        requiresPhotoProof: Boolean
    ) -> Unit)? = null,
    onDuplicateToSiblings: ((ChoreJob, List<String>) -> Unit)? = null
) {
    val haptics = rememberTidyHaptics()
    val focusManager = LocalFocusManager.current

    val initTitle = remember(initial) { initial?.title ?: "" }
    val initDescription = remember(initial) { initial?.description ?: "" }
    val initCategory = remember(initial) { initial?.categoryEnum ?: ChoreCategory.HOUSEHOLD }
    val initPounds = remember(initial) { String.format(Locale.UK, "%.2f", (initial?.rewardPence ?: 200L) / 100.0) }
    val initDuration = remember(initial) { (initial?.durationMins ?: 20L).toString() }
    val initCap = remember(initial) { initial?.capLabel ?: "Weekly cap: 2x" }
    val initSchedule = remember(initial) { initial?.scheduleTypeEnum ?: ChoreScheduleType.WEEKLY }
    val initAssigned = remember(initial) { initial?.assignedChildId ?: "" }
    val initAssignMode = remember(initial) {
        when {
            (initial?.rotationChildIds?.size ?: 0) >= 2 -> "ROTATE"
            !initial?.assignedChildId.isNullOrBlank() -> "SINGLE"
            else -> "ANY"
        }
    }
    val initRotation = remember(initial, children) {
        if ((initial?.rotationChildIds?.size ?: 0) >= 2) initial!!.rotationChildIds else children.map { it.id }
    }
    val initDueDate = remember(initial) { initial?.dueDateEpochMs ?: 0L }
    val initSteps = remember(initial) { (initial?.steps ?: emptyList()).joinToString("\n") }
    val initCooldown = remember(initial) { initial?.cooldownHours ?: 24L }
    val initScreenMins = remember(initial) {
        if ((initial?.screenTimeMinutes ?: 0L) > 0L) initial!!.screenTimeMinutes.toString() else ""
    }
    val initActiveDaysMask = remember(initial) {
        WeekdayScheduleMask.normalize(initial?.activeDaysMask ?: WeekdayScheduleMask.ALL_DAYS)
    }
    val initRequiresPhotoProof = remember(initial) { initial?.requiresPhotoProof ?: false }

    var title by remember(initial) { mutableStateOf(initTitle) }
    var description by remember(initial) { mutableStateOf(initDescription) }
    var category by remember(initial) { mutableStateOf(initCategory) }
    var poundsText by remember(initial) { mutableStateOf(initPounds) }
    var durationText by remember(initial) { mutableStateOf(initDuration) }
    var capLabel by remember(initial) { mutableStateOf(initCap) }
    var scheduleType by remember(initial) { mutableStateOf(initSchedule) }
    var assignedChildId by remember(initial) { mutableStateOf(initAssigned) }
    var assignMode by remember(initial) { mutableStateOf(initAssignMode) }
    var rotationQueue by remember(initial, children) { mutableStateOf(initRotation) }
    var dueDateMs by remember(initial) { mutableLongStateOf(initDueDate) }
    var stepsText by remember(initial) { mutableStateOf(initSteps) }
    var cooldownHours by remember(initial) { mutableLongStateOf(initCooldown) }
    var screenTimeMinsText by remember(initial) { mutableStateOf(initScreenMins) }
    var activeDaysMask by remember(initial) { mutableIntStateOf(initActiveDaysMask) }
    var requiresPhotoProof by remember(initial) { mutableStateOf(initRequiresPhotoProof) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var titleTouched by remember { mutableStateOf(false) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var copyTargetChildIds by remember(initial, children) { mutableStateOf<Set<String>>(emptySet()) }

    val isDirty = title != initTitle ||
        description != initDescription ||
        category != initCategory ||
        poundsText != initPounds ||
        durationText != initDuration ||
        capLabel != initCap ||
        scheduleType != initSchedule ||
        assignedChildId != initAssigned ||
        assignMode != initAssignMode ||
        rotationQueue != initRotation ||
        dueDateMs != initDueDate ||
        stepsText != initSteps ||
        cooldownHours != initCooldown ||
        screenTimeMinsText != initScreenMins ||
        activeDaysMask != initActiveDaysMask ||
        requiresPhotoProof != initRequiresPhotoProof

    val parsedAmount = poundsText.toDoubleOrNull()
    val amountInvalid = poundsText.isNotBlank() && (parsedAmount == null || parsedAmount < 0.0)
    val parsedDuration = durationText.toLongOrNull()
    val durationInvalid = durationText.isNotBlank() && (parsedDuration == null || parsedDuration !in 1L..480L)
    val titleError = titleTouched && title.trim().isEmpty()
    val rotationValid = assignMode != "ROTATE" || rotationQueue.size >= 2

    fun requestDismiss() {
        if (isDirty) {
            haptics.tick()
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    fun submitChore() {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || !rotationValid || amountInvalid || durationInvalid) {
            titleTouched = true
            shakeTrigger++
            haptics.error()
            return
        }
        haptics.confirm()
        val pence = ((parsedAmount ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
        val mins = parsedDuration?.coerceIn(1L, 480L) ?: 15L
        val parsedSteps = stepsText.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(10)
        val finalRotation = if (assignMode == "ROTATE") rotationQueue else emptyList()
        val finalAssigned = when (assignMode) {
            "ANY" -> ""
            "ROTATE" -> rotationQueue.firstOrNull().orEmpty()
            else -> assignedChildId
        }
        val screenTimeMins = (screenTimeMinsText.toLongOrNull() ?: 0L)
            .coerceIn(0L, ScreenTimeBankEngine.MAX_BANK_MINUTES)
        if (onSaveWithPhotoProof != null) {
            onSaveWithPhotoProof(
                initial?.id, cleanTitle, description, category, pence, 0L,
                ChoreRewardType.MONEY, mins, capLabel, scheduleType, dueDateMs,
                finalAssigned, parsedSteps, cooldownHours, finalRotation, screenTimeMins, activeDaysMask,
                requiresPhotoProof
            )
        } else if (onSaveWithSchedule != null) {
            onSaveWithSchedule(
                initial?.id, cleanTitle, description, category, pence, 0L,
                ChoreRewardType.MONEY, mins, capLabel, scheduleType, dueDateMs,
                finalAssigned, parsedSteps, cooldownHours, finalRotation, screenTimeMins, activeDaysMask
            )
        } else if (onSaveWithScreenTime != null) {
            onSaveWithScreenTime(
                initial?.id, cleanTitle, description, category, pence, 0L,
                ChoreRewardType.MONEY, mins, capLabel, scheduleType, dueDateMs,
                finalAssigned, parsedSteps, cooldownHours, finalRotation, screenTimeMins
            )
        } else {
            onSave(
                initial?.id, cleanTitle, description, category, pence, 0L,
                ChoreRewardType.MONEY, mins, capLabel, scheduleType, dueDateMs,
                finalAssigned, parsedSteps, cooldownHours, finalRotation
            )
        }
    }

    val categoryScroll = rememberScrollState()
    val assignModeScroll = rememberScrollState()
    val singleChildScroll = rememberScrollState()
    val rotateChildScroll = rememberScrollState()
    val scheduleScroll = rememberScrollState()
    val cooldownScroll = rememberScrollState()

    var showAdvanced by remember(initial) { mutableStateOf(false) }

    val parsedStepCount = remember(stepsText) { stepsText.lines().count { it.trim().isNotEmpty() } }
    val choreAdvancedSummary = remember(category, parsedStepCount, cooldownHours, screenTimeMinsText, dueDateMs, activeDaysMask) {
        val parts = buildList {
            if (!WeekdayScheduleMask.isEveryDay(activeDaysMask)) {
                add(WeekdayScheduleMask.formatSummary(activeDaysMask))
            }
            add(category.displayName)
            if (parsedStepCount > 0) add("$parsedStepCount step${if (parsedStepCount == 1) "" else "s"}")
            if (cooldownHours > 0L) add("${cooldownHours}h lock")
            val mins = screenTimeMinsText.toLongOrNull() ?: 0L
            if (mins > 0L) add("+${mins}m screen")
            if (dueDateMs > 0L) add("Due ${formatDueDate(dueDateMs)}")
        }
        if (parts.isEmpty()) "Active days, checklist, notes, category, cooldown & screen time" else parts.joinToString(" · ")
    }

    TidySheetDialog(
        onDismissRequest = { requestDismiss() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (initial == null) "New Chore" else "Edit Chore",
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Quick essentials first — expand extras only if needed",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextMuted
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // --- QUICK-ADD ESSENTIALS ---
                TidyTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (!titleTouched && it.isNotEmpty()) titleTouched = true
                    },
                    label = "Chore Title",
                    placeholder = "e.g., Empty dishwasher",
                    isError = titleError,
                    supportingText = if (titleError) {
                        { Text("Enter a chore title to continue", color = StatusCoralText) }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tidyShake(if (titleError) shakeTrigger else 0)
                        .testTag("chore_editor_title")
                )

                TidyTextField(
                    value = poundsText,
                    onValueChange = { poundsText = it },
                    label = "Reward Amount",
                    prefix = currencySymbol,
                    placeholder = "2.00",
                    isError = amountInvalid,
                    supportingText = if (amountInvalid) {
                        { Text("Enter a valid non-negative amount", color = StatusCoralText) }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { focusManager.clearFocus() }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chore_editor_amount")
                )

                TidyQuickAmountRow(
                    currencySymbol = currencySymbol,
                    presets = listOf("0.50", "1.00", "2.00", "5.00"),
                    currentValue = poundsText,
                    onSelectPreset = { poundsText = it },
                    tagPrefix = "chore_quick_amount"
                )

                Text("Who", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TidyTextSecondary)
                TidyChipRow {
                    TidyFilterChip(
                        label = "Any Child",
                        selected = assignMode == "ANY",
                        onClick = {
                            assignMode = "ANY"
                            assignedChildId = ""
                        },
                        modifier = Modifier.testTag("chore_assign_mode_any")
                    )
                    TidyFilterChip(
                        label = "Specific Child",
                        selected = assignMode == "SINGLE",
                        onClick = {
                            assignMode = "SINGLE"
                            if (assignedChildId.isBlank()) {
                                assignedChildId = children.firstOrNull()?.id ?: ""
                            }
                        },
                        modifier = Modifier.testTag("chore_assign_mode_single")
                    )
                    if (children.size >= 2) {
                        TidyFilterChip(
                            label = "Auto-Rotate",
                            selected = assignMode == "ROTATE",
                            onClick = {
                                assignMode = "ROTATE"
                                if (rotationQueue.size < 2) {
                                    rotationQueue = children.map { it.id }
                                }
                                if (scheduleType == ChoreScheduleType.ONE_TIME) {
                                    scheduleType = ChoreScheduleType.WEEKLY
                                }
                            },
                            modifier = Modifier.testTag("chore_assign_mode_rotate")
                        )
                    }
                }

                if (assignMode == "SINGLE") {
                    TidyChipRow {
                        children.forEach { c ->
                            TidyFilterChip(
                                label = c.name,
                                selected = assignedChildId == c.id,
                                onClick = { assignedChildId = c.id }
                            )
                        }
                    }
                } else if (assignMode == "ROTATE") {
                    TidyChipRow {
                        children.forEach { c ->
                            val idx = rotationQueue.indexOf(c.id)
                            val inQueue = idx >= 0
                            TidyFilterChip(
                                label = if (inQueue) "${idx + 1}. ${c.name}" else c.name,
                                selected = inQueue,
                                onClick = {
                                    rotationQueue = if (inQueue) {
                                        rotationQueue.filterNot { it == c.id }
                                    } else {
                                        rotationQueue + c.id
                                    }
                                },
                                modifier = Modifier.testTag("chore_rotate_child_${c.id}")
                            )
                        }
                    }
                    val turnNames = rotationQueue.mapNotNull { id -> children.firstOrNull { it.id == id }?.name }
                    Text(
                        text = if (turnNames.size >= 2) {
                            "Turn order: ${turnNames.joinToString(" → ")} → repeats automatically"
                        } else {
                            "Select at least 2 siblings to enable automatic rotation."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (turnNames.size >= 2) TidyPrimaryText else StatusCoralText
                    )
                }

                Text("Repeats", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TidyTextSecondary)
                TidyChipRow {
                    ChoreScheduleType.entries.forEach { sched ->
                        TidyFilterChip(
                            label = sched.displayName,
                            selected = scheduleType == sched,
                            onClick = { scheduleType = sched }
                        )
                    }
                }

                RequirePhotoProofToggleRow(
                    checked = requiresPhotoProof,
                    onCheckedChange = { requiresPhotoProof = it },
                    testTag = "chore_require_photo_proof_switch"
                )

                // --- COLLAPSIBLE ADVANCED OPTIONS ---
                TidyAdvancedOptionsAccordion(
                    expanded = showAdvanced,
                    onToggle = { showAdvanced = !showAdvanced },
                    summary = choreAdvancedSummary,
                    toggleTestTag = "chore_advanced_toggle",
                    title = "Advanced Options"
                ) {
                    TidyWeekdayPickerRow(
                        activeDaysMask = activeDaysMask,
                        onMaskChange = { activeDaysMask = it },
                        tagPrefix = "chore_weekday"
                    )
                    TidyTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = "Short Summary",
                        placeholder = "Optional details for kids",
                        singleLine = false,
                        minLines = 2,
                        maxLines = 3,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    TidyTextField(
                        value = stepsText,
                        onValueChange = { stepsText = it },
                        label = "Checklist Steps",
                        placeholder = "One step per line",
                        singleLine = false,
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TidyTextSecondary)
                    TidyChipRow {
                        ChoreCategory.entries.forEach { cat ->
                            TidyFilterChip(
                                label = cat.displayName,
                                selected = category == cat,
                                onClick = { category = cat }
                            )
                        }
                    }

                    Text("Cooldown Lock", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TidyTextSecondary)
                    TidyChipRow {
                        COOLDOWN_OPTIONS.forEach { (hrs, lbl) ->
                            TidyFilterChip(
                                label = "Lock $lbl",
                                selected = cooldownHours == hrs,
                                onClick = { cooldownHours = hrs }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                haptics.tick()
                                showDatePicker = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (dueDateMs > 0L) "Due: ${formatDueDate(dueDateMs)}" else "Set Due Date")
                        }
                        if (dueDateMs > 0L) {
                            IconButton(onClick = {
                                haptics.tick()
                                dueDateMs = 0L
                            }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear due date")
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TidyTextField(
                            value = durationText,
                            onValueChange = { durationText = it },
                            label = "Duration",
                            suffix = "min",
                            placeholder = "20",
                            isError = durationInvalid,
                            supportingText = if (durationInvalid) {
                                { Text("1–480 min", color = StatusCoralText) }
                            } else null,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Right) }
                            ),
                            modifier = Modifier.weight(0.95f)
                        )
                        TidyTextField(
                            value = capLabel,
                            onValueChange = { capLabel = it },
                            label = "Limit Note",
                            placeholder = "Weekly cap: 2x",
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            modifier = Modifier.weight(1.35f)
                        )
                    }

                    TidyTextField(
                        value = screenTimeMinsText,
                        onValueChange = { screenTimeMinsText = it.filter { ch -> ch.isDigit() } },
                        label = "Bonus Screen Time (Optional)",
                        suffix = "min",
                        placeholder = "0 (e.g., 15)",
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                submitChore()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chore_editor_screen_mins")
                    )

                    val copyCandidates = remember(initial, children) {
                        if (initial == null) emptyList()
                        else children.filter { it.id != initial.assignedChildId }
                    }
                    if (initial != null && copyCandidates.isNotEmpty() && onDuplicateToSiblings != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Duplicate Chore to Sibling(s)",
                                style = MaterialTheme.typography.labelLarge,
                                color = TidyTextSecondary
                            )
                            TidyChipRow {
                                copyCandidates.forEach { sibling ->
                                    val picked = sibling.id in copyTargetChildIds
                                    TidyFilterChip(
                                        label = sibling.name,
                                        selected = picked,
                                        onClick = {
                                            copyTargetChildIds = if (picked) {
                                                copyTargetChildIds - sibling.id
                                            } else {
                                                copyTargetChildIds + sibling.id
                                            }
                                        },
                                        leadingIcon = if (picked) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null
                                    )
                                }
                            }
                            if (copyTargetChildIds.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        haptics.confirm()
                                        onDuplicateToSiblings(initial, copyTargetChildIds.toList())
                                        copyTargetChildIds = emptySet()
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("chore_editor_duplicate_siblings_button")
                                ) {
                                    Text("Duplicate to ${copyTargetChildIds.size} Sibling(s)")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { submitChore() },
                enabled = title.trim().isNotEmpty() && rotationValid && !amountInvalid && !durationInvalid,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("chore_editor_save_button")
            ) { Text("Save Chore") }
        },
        dismissButton = {
            TextButton(
                onClick = { requestDismiss() },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("chore_editor_cancel_button")
            ) { Text("Cancel") }
        }
    )

    if (showDiscardDialog) {
        UnsavedChangesDiscardDialog(
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            }
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = if (dueDateMs > 0L) dueDateMs else System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    haptics.confirm()
                    dueDateMs = pickerState.selectedDateMillis ?: 0L
                    showDatePicker = false
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = pickerState) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StandardEditorDialog(
    initial: DailyStandard?,
    defaultChildId: String,
    children: List<ChildProfile>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (
        standardId: String?,
        childId: String,
        title: String,
        description: String,
        period: StandardPeriod,
        steps: List<String>,
        schoolOnly: Boolean,
        sharedTeam: Boolean,
        rewardPence: Long,
        sortOrder: Long
    ) -> Unit,
    onCopyToSiblings: ((
        title: String,
        description: String,
        period: StandardPeriod,
        steps: List<String>,
        schoolOnly: Boolean,
        sharedTeam: Boolean,
        rewardPence: Long,
        sortOrder: Long,
        targetChildIds: List<String>
    ) -> Unit)? = null,
    onSaveWithSchedule: ((
        standardId: String?,
        childId: String,
        title: String,
        description: String,
        period: StandardPeriod,
        steps: List<String>,
        schoolOnly: Boolean,
        sharedTeam: Boolean,
        rewardPence: Long,
        sortOrder: Long,
        activeDaysMask: Int
    ) -> Unit)? = null,
    onCopyToSiblingsWithSchedule: ((
        title: String,
        description: String,
        period: StandardPeriod,
        steps: List<String>,
        schoolOnly: Boolean,
        sharedTeam: Boolean,
        rewardPence: Long,
        sortOrder: Long,
        targetChildIds: List<String>,
        activeDaysMask: Int
    ) -> Unit)? = null,
    onSaveWithPhotoProof: ((
        standardId: String?,
        childId: String,
        title: String,
        description: String,
        period: StandardPeriod,
        steps: List<String>,
        schoolOnly: Boolean,
        sharedTeam: Boolean,
        rewardPence: Long,
        sortOrder: Long,
        activeDaysMask: Int,
        requiresPhotoProof: Boolean
    ) -> Unit)? = null
) {
    val haptics = rememberTidyHaptics()
    val focusManager = LocalFocusManager.current

    val initChildId = remember(initial, defaultChildId, children) {
        initial?.childId ?: defaultChildId.ifBlank { children.firstOrNull()?.id ?: "" }
    }
    val initTitle = remember(initial) { initial?.title ?: "" }
    val initDescription = remember(initial) { initial?.description ?: "" }
    val initPeriod = remember(initial) { initial?.periodEnum ?: StandardPeriod.MORNING }
    val initSteps = remember(initial) { (initial?.steps ?: emptyList()).joinToString("\n") }
    val initSchoolOnly = remember(initial) { initial?.schoolOnly ?: false }
    val initSharedTeam = remember(initial) { initial?.sharedTeam ?: false }
    val initReward = remember(initial) { String.format(Locale.UK, "%.2f", (initial?.rewardPence ?: 50L) / 100.0) }
    val initActiveDaysMask = remember(initial) {
        WeekdayScheduleMask.normalize(initial?.activeDaysMask ?: WeekdayScheduleMask.ALL_DAYS)
    }
    val initRequiresPhotoProof = remember(initial) { initial?.requiresPhotoProof ?: false }

    var childId by remember(initial) { mutableStateOf(initChildId) }
    var title by remember(initial) { mutableStateOf(initTitle) }
    var description by remember(initial) { mutableStateOf(initDescription) }
    var period by remember(initial) { mutableStateOf(initPeriod) }
    var stepsText by remember(initial) { mutableStateOf(initSteps) }
    var schoolOnly by remember(initial) { mutableStateOf(initSchoolOnly) }
    var sharedTeam by remember(initial) { mutableStateOf(initSharedTeam) }
    var rewardText by remember(initial) { mutableStateOf(initReward) }
    var activeDaysMask by remember(initial) { mutableIntStateOf(initActiveDaysMask) }
    var requiresPhotoProof by remember(initial) { mutableStateOf(initRequiresPhotoProof) }
    var titleTouched by remember { mutableStateOf(false) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var copyToSiblingIds by remember(initial, childId) { mutableStateOf<Set<String>>(emptySet()) }

    val isDirty = childId != initChildId ||
        title != initTitle ||
        description != initDescription ||
        period != initPeriod ||
        stepsText != initSteps ||
        schoolOnly != initSchoolOnly ||
        sharedTeam != initSharedTeam ||
        rewardText != initReward ||
        activeDaysMask != initActiveDaysMask ||
        requiresPhotoProof != initRequiresPhotoProof

    val parsedReward = rewardText.toDoubleOrNull()
    val rewardInvalid = rewardText.isNotBlank() && (parsedReward == null || parsedReward < 0.0)
    val titleError = titleTouched && title.trim().isEmpty()

    fun requestDismiss() {
        if (isDirty) {
            haptics.tick()
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    fun submitStandard() {
        if (title.trim().isEmpty() || childId.isBlank() || rewardInvalid) {
            titleTouched = true
            shakeTrigger++
            haptics.error()
            return
        }
        haptics.confirm()
        val pence = ((parsedReward ?: 0.5) * 100.0).roundToLong().coerceAtLeast(0L)
        val parsedSteps = stepsText.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(10)
        val cleanTitle = title.trim()
        val sortVal = initial?.sortOrder ?: 5L
        val extraSiblings = copyToSiblingIds.filter { it != childId }
        if (onSaveWithPhotoProof != null) {
            onSaveWithPhotoProof(
                initial?.id, childId, cleanTitle, description, period, parsedSteps,
                schoolOnly, sharedTeam, pence, sortVal, activeDaysMask, requiresPhotoProof
            )
        } else if (onSaveWithSchedule != null) {
            onSaveWithSchedule(
                initial?.id, childId, cleanTitle, description, period, parsedSteps,
                schoolOnly, sharedTeam, pence, sortVal, activeDaysMask
            )
        } else {
            onSave(initial?.id, childId, cleanTitle, description, period, parsedSteps, schoolOnly, sharedTeam, pence, sortVal)
        }
        if (extraSiblings.isNotEmpty()) {
            if (onCopyToSiblingsWithSchedule != null) {
                onCopyToSiblingsWithSchedule(
                    cleanTitle, description, period, parsedSteps, schoolOnly, sharedTeam, pence, sortVal, extraSiblings, activeDaysMask
                )
            } else if (onCopyToSiblings != null) {
                onCopyToSiblings(cleanTitle, description, period, parsedSteps, schoolOnly, sharedTeam, pence, sortVal, extraSiblings)
            }
        }
    }

    val childScroll = rememberScrollState()
    val periodScroll = rememberScrollState()

    var showAdvanced by remember(initial) { mutableStateOf(false) }
    val stdStepCount = remember(stepsText) { stepsText.lines().count { it.trim().isNotEmpty() } }
    val standardAdvancedSummary = remember(description, stdStepCount, schoolOnly, sharedTeam, copyToSiblingIds, activeDaysMask) {
        val parts = buildList {
            if (!WeekdayScheduleMask.isEveryDay(activeDaysMask)) {
                add(WeekdayScheduleMask.formatSummary(activeDaysMask))
            }
            if (stdStepCount > 0) add("$stdStepCount step${if (stdStepCount == 1) "" else "s"}")
            if (schoolOnly) add("School days only")
            if (sharedTeam) add("Team task")
            if (copyToSiblingIds.isNotEmpty()) add("Copy to ${copyToSiblingIds.size}")
            if (description.isNotBlank()) add("Note added")
        }
        if (parts.isEmpty()) "Active days, note, checklist, school-day rule & sibling copy" else parts.joinToString(" · ")
    }

    TidySheetDialog(
        onDismissRequest = { requestDismiss() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (initial == null) "New ${com.example.TidyTerms.TERM_DAILY_STANDARD}" else "Edit ${com.example.TidyTerms.TERM_DAILY_STANDARD}",
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Quick essentials first — expand extras only if needed",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextMuted
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // --- QUICK-ADD ESSENTIALS ---
                if (initial == null && children.isNotEmpty()) {
                    Text("Child", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TidyTextSecondary)
                    TidyChipRow {
                        children.forEach { c ->
                            TidyFilterChip(
                                label = c.name,
                                selected = childId == c.id,
                                onClick = { childId = c.id }
                            )
                        }
                    }
                }
                TidyTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (!titleTouched && it.isNotEmpty()) titleTouched = true
                    },
                    label = "${com.example.TidyTerms.TERM_DAILY_STANDARD} Title",
                    placeholder = "e.g., Make bed & tidy room",
                    isError = titleError,
                    supportingText = if (titleError) {
                        { Text("Enter a ${com.example.TidyTerms.TERM_DAILY_STANDARD_LOWER} title to continue", color = StatusCoralText) }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tidyShake(if (titleError) shakeTrigger else 0)
                        .testTag("standard_editor_title")
                )
                Text("Time of Day", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TidyTextSecondary)
                TidyChipRow {
                    StandardPeriod.entries.forEach { p ->
                        TidyFilterChip(
                            label = p.displayName,
                            selected = period == p,
                            onClick = { period = p }
                        )
                    }
                }
                TidyTextField(
                    value = rewardText,
                    onValueChange = { rewardText = it },
                    label = "Daily Value",
                    prefix = currencySymbol,
                    placeholder = "0.50",
                    isError = rewardInvalid,
                    supportingText = if (rewardInvalid) {
                        { Text("Enter a valid non-negative amount", color = StatusCoralText) }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            submitStandard()
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("standard_editor_amount")
                )
                TidyQuickAmountRow(
                    currencySymbol = currencySymbol,
                    presets = listOf("0.25", "0.50", "1.00", "2.00"),
                    currentValue = rewardText,
                    onSelectPreset = { rewardText = it },
                    tagPrefix = "standard_quick_amount"
                )

                RequirePhotoProofToggleRow(
                    checked = requiresPhotoProof,
                    onCheckedChange = { requiresPhotoProof = it },
                    testTag = "standard_require_photo_proof_switch"
                )

                // --- COLLAPSIBLE ADVANCED OPTIONS ---
                TidyAdvancedOptionsAccordion(
                    expanded = showAdvanced,
                    onToggle = { showAdvanced = !showAdvanced },
                    summary = standardAdvancedSummary,
                    toggleTestTag = "standard_advanced_toggle",
                    title = "Advanced Options"
                ) {
                    TidyWeekdayPickerRow(
                        activeDaysMask = activeDaysMask,
                        onMaskChange = { activeDaysMask = it },
                        tagPrefix = "standard_weekday"
                    )
                    TidyTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = "Short Note",
                        placeholder = "Optional expectation",
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    TidyTextField(
                        value = stepsText,
                        onValueChange = { stepsText = it },
                        label = "Checklist Steps",
                        placeholder = "One step per line",
                        singleLine = false,
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("School-Day Only", style = MaterialTheme.typography.bodyMedium)
                        TidySwitch(checked = schoolOnly, onCheckedChange = {
                            haptics.tick()
                            schoolOnly = it
                        })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Shared Team Task", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TidySwitch(checked = sharedTeam, onCheckedChange = {
                            haptics.tick()
                            sharedTeam = it
                        })
                    }
                    val otherSiblings = remember(children, childId) { children.filter { it.id != childId } }
                    if (otherSiblings.isNotEmpty() && onCopyToSiblings != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Also copy ${com.example.TidyTerms.TERM_DAILY_STANDARD_LOWER} to sibling(s)",
                                style = MaterialTheme.typography.labelLarge,
                                color = TidyTextSecondary
                            )
                            TidyChipRow {
                                otherSiblings.forEach { sibling ->
                                    val selected = sibling.id in copyToSiblingIds
                                    TidyFilterChip(
                                        label = sibling.name,
                                        selected = selected,
                                        onClick = {
                                            copyToSiblingIds = if (selected) {
                                                copyToSiblingIds - sibling.id
                                            } else {
                                                copyToSiblingIds + sibling.id
                                            }
                                        },
                                        leadingIcon = if (selected) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { submitStandard() },
                enabled = title.trim().isNotEmpty() && childId.isNotBlank() && !rewardInvalid,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("standard_editor_save_button")
            ) { Text("Save ${com.example.TidyTerms.TERM_STANDARD}") }
        },
        dismissButton = {
            TextButton(
                onClick = { requestDismiss() },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Cancel") }
        }
    )

    if (showDiscardDialog) {
        UnsavedChangesDiscardDialog(
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            }
        )
    }
}

@Composable
fun LogIssueDialog(
    children: List<ChildProfile>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onLogIssue: (ChildProfile, String, String, Long) -> Unit
) {
    val haptics = rememberTidyHaptics()
    val focusManager = LocalFocusManager.current
    var selectedChild by remember { mutableStateOf(children.firstOrNull()) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var deductText by remember { mutableStateOf("0.50") }
    var titleTouched by remember { mutableStateOf(false) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val isDirty = title.isNotEmpty() || notes.isNotEmpty() || deductText != "0.50"
    val parsedDeduct = deductText.toDoubleOrNull()
    val deductInvalid = deductText.isNotBlank() && (parsedDeduct == null || parsedDeduct < 0.0)
    val titleError = titleTouched && title.trim().isEmpty()

    fun requestDismiss() {
        if (isDirty) {
            haptics.tick()
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    fun submitIssue() {
        val child = selectedChild
        if (child == null || title.trim().isEmpty() || deductInvalid) {
            titleTouched = true
            shakeTrigger++
            haptics.error()
            return
        }
        haptics.confirm()
        val pence = ((parsedDeduct ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
        onLogIssue(child, title.trim(), notes, pence)
    }

    val childScroll = rememberScrollState()
    val presetScroll = rememberScrollState()

    TidySheetDialog(
        onDismissRequest = { requestDismiss() },
        title = {
            Text(
                text = "Log Issue & Deduction",
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TidyChipRow {
                    children.forEach { c ->
                        TidyFilterChip(
                            label = c.name,
                            selected = selectedChild?.id == c.id,
                            onClick = { selectedChild = c }
                        )
                    }
                }
                TidyChipRow {
                    ISSUE_PRESETS.forEach { preset ->
                        TidyFilterChip(
                            label = preset,
                            selected = title == preset,
                            onClick = {
                                title = preset
                                titleTouched = true
                            }
                        )
                    }
                }
                TidyTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (!titleTouched && it.isNotEmpty()) titleTouched = true
                    },
                    label = "Issue Title",
                    placeholder = "Select preset or type reason",
                    isError = titleError,
                    supportingText = if (titleError) {
                        { Text("Enter a reason or pick a preset", color = StatusCoralText) }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tidyShake(if (titleError) shakeTrigger else 0)
                )
                TidyTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = "Notes",
                    placeholder = "What needs fixing?",
                    singleLine = false,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                TidyTextField(
                    value = deductText,
                    onValueChange = { deductText = it },
                    label = "Deduction",
                    prefix = currencySymbol,
                    placeholder = "0.00 for warning",
                    isError = deductInvalid,
                    supportingText = if (deductInvalid) {
                        { Text("Enter a valid non-negative amount", color = StatusCoralText) }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            submitIssue()
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { submitIssue() },
                enabled = selectedChild != null && title.trim().isNotEmpty() && !deductInvalid,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StatusCoralText),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Log Issue") }
        },
        dismissButton = {
            TextButton(
                onClick = { requestDismiss() },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Cancel") }
        }
    )

    if (showDiscardDialog) {
        UnsavedChangesDiscardDialog(
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            }
        )
    }
}

@Composable
fun SpotCheckRequestDialog(
    children: List<ChildProfile>,
    onDismiss: () -> Unit,
    onSendSpotCheck: (ChildProfile, String, String) -> Unit
) {
    val haptics = rememberTidyHaptics()
    val focusManager = LocalFocusManager.current
    var selectedChild by remember { mutableStateOf(children.firstOrNull()) }
    var room by remember { mutableStateOf(SPOT_ROOMS.first()) }
    var note by remember { mutableStateOf("") }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val isDirty = room != SPOT_ROOMS.first() || note.isNotEmpty()

    fun requestDismiss() {
        if (isDirty) {
            haptics.tick()
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    val childScroll = rememberScrollState()
    val roomScroll = rememberScrollState()

    TidySheetDialog(
        onDismissRequest = { requestDismiss() },
        title = {
            Text(
                text = "Request Spot Check",
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Request an instant photo check from a child:", style = MaterialTheme.typography.bodySmall, color = TidyTextSecondary)
                TidyChipRow {
                    children.forEach { c ->
                        TidyFilterChip(
                            label = c.name,
                            selected = selectedChild?.id == c.id,
                            onClick = { selectedChild = c }
                        )
                    }
                }
                TidyChipRow {
                    SPOT_ROOMS.forEach { r ->
                        TidyFilterChip(
                            label = r,
                            selected = room == r,
                            onClick = { room = r }
                        )
                    }
                }
                TidyTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = "Room / Area",
                    placeholder = "e.g., Bedroom",
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                TidyTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Optional Note",
                    placeholder = "e.g., Check under the bed",
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            selectedChild?.let { child ->
                                haptics.confirm()
                                onSendSpotCheck(child, room.trim().ifBlank { "Bedroom" }, note)
                            }
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val child = selectedChild ?: return@Button
                    haptics.confirm()
                    onSendSpotCheck(child, room.trim().ifBlank { "Bedroom" }, note)
                },
                enabled = selectedChild != null,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Send Request") }
        },
        dismissButton = {
            TextButton(
                onClick = { requestDismiss() },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Cancel") }
        }
    )

    if (showDiscardDialog) {
        UnsavedChangesDiscardDialog(
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            }
        )
    }
}

@Composable
fun SendBackReasonDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val haptics = rememberTidyHaptics()
    val focusManager = LocalFocusManager.current
    var reason by remember { mutableStateOf(SENDBACK_REASONS.first()) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    val reasonScroll = rememberScrollState()

    fun requestDismiss() {
        if (reason != SENDBACK_REASONS.first()) {
            haptics.tick()
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    TidySheetDialog(
        onDismissRequest = { requestDismiss() },
        title = {
            Text(
                text = "Send Back: $title",
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TidyChipRow {
                    SENDBACK_REASONS.forEach { chip ->
                        TidyFilterChip(
                            label = chip,
                            selected = reason == chip,
                            onClick = { reason = chip }
                        )
                    }
                }
                TidyTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = "Feedback",
                    placeholder = "Tell them what needs fixing",
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            haptics.confirm()
                            onConfirm(reason.ifBlank { SENDBACK_REASONS.first() })
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.confirm()
                    onConfirm(reason.ifBlank { SENDBACK_REASONS.first() })
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StatusAmberText),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Send Back") }
        },
        dismissButton = {
            TextButton(
                onClick = { requestDismiss() },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Cancel") }
        }
    )

    if (showDiscardDialog) {
        UnsavedChangesDiscardDialog(
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            }
        )
    }
}

@Composable
fun RewardEditorDialog(
    initial: RewardItem?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, RewardCategory, Long, String) -> Unit,
    onSaveWithScreenTime: ((String?, String, String, RewardCategory, Long, String, Long) -> Unit)? = null
) {
    val haptics = rememberTidyHaptics()
    val focusManager = LocalFocusManager.current

    val initTitle = remember(initial) { initial?.title ?: "" }
    val initDescription = remember(initial) { initial?.description ?: "" }
    val initCategory = remember(initial) { initial?.categoryEnum ?: RewardCategory.SCREEN_TIME }
    val initCost = remember(initial) { String.format(Locale.UK, "%.2f", (initial?.costPence ?: 250L) / 100.0) }
    val initMinsStr = remember(initial) {
        val initialMins = initial?.let { ScreenTimeBankEngine.resolveRewardBankMinutes(it) } ?: 0L
        if (initialMins > 0L) initialMins.toString() else ""
    }

    var title by remember(initial) { mutableStateOf(initTitle) }
    var description by remember(initial) { mutableStateOf(initDescription) }
    var category by remember(initial) { mutableStateOf(initCategory) }
    var costText by remember(initial) { mutableStateOf(initCost) }
    var screenTimeMinsText by remember(initial) { mutableStateOf(initMinsStr) }
    var titleTouched by remember { mutableStateOf(false) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val isDirty = title != initTitle ||
        description != initDescription ||
        category != initCategory ||
        costText != initCost ||
        screenTimeMinsText != initMinsStr

    val parsedCost = costText.toDoubleOrNull()
    val costInvalid = costText.isNotBlank() && (parsedCost == null || parsedCost < 0.0)
    val titleError = titleTouched && title.trim().isEmpty()
    val showsMinutes = category == RewardCategory.SCREEN_TIME || category == RewardCategory.PRIVILEGES

    fun requestDismiss() {
        if (isDirty) {
            haptics.tick()
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    fun submitReward() {
        val clean = title.trim()
        if (clean.isEmpty() || costInvalid) {
            titleTouched = true
            shakeTrigger++
            haptics.error()
            return
        }
        haptics.confirm()
        val pence = ((parsedCost ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
        val iconKey = when (category) {
            RewardCategory.SCREEN_TIME -> "tv"
            RewardCategory.TOYS -> "toys"
            RewardCategory.OUTINGS -> "movie"
            RewardCategory.TREATS -> "icecream"
            RewardCategory.PRIVILEGES -> "star"
        }
        val bankedMins = if (showsMinutes) {
            (screenTimeMinsText.toLongOrNull() ?: 0L).coerceIn(0L, ScreenTimeBankEngine.MAX_BANK_MINUTES)
        } else {
            0L
        }
        if (onSaveWithScreenTime != null) {
            onSaveWithScreenTime(initial?.id, clean, description, category, pence, iconKey, bankedMins)
        } else {
            onSave(initial?.id, clean, description, category, pence, iconKey)
        }
    }

    val categoryScroll = rememberScrollState()

    var showAdvanced by remember(initial) { mutableStateOf(false) }
    val rewardAdvancedSummary = remember(description, screenTimeMinsText, showsMinutes) {
        val parts = buildList {
            if (description.isNotBlank()) add("Description added")
            val mins = screenTimeMinsText.toLongOrNull() ?: 0L
            if (showsMinutes && mins > 0L) add("${mins}m banked")
        }
        if (parts.isEmpty()) {
            if (showsMinutes) "Description & auto-banked screen minutes" else "Optional description"
        } else {
            parts.joinToString(" · ")
        }
    }

    TidySheetDialog(
        onDismissRequest = { requestDismiss() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (initial == null) "New Shop Reward" else "Edit Reward",
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Quick essentials first — expand extras only if needed",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextMuted
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // --- QUICK-ADD ESSENTIALS ---
                TidyTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (!titleTouched && it.isNotEmpty()) titleTouched = true
                    },
                    label = "Reward Title",
                    placeholder = "e.g., 30 mins extra gaming",
                    isError = titleError,
                    supportingText = if (titleError) {
                        { Text("Enter a reward title to continue", color = StatusCoralText) }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tidyShake(if (titleError) shakeTrigger else 0)
                        .testTag("reward_editor_title")
                )
                TidyTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = "Cost",
                    prefix = currencySymbol,
                    placeholder = "2.50",
                    isError = costInvalid,
                    supportingText = if (costInvalid) {
                        { Text("Enter a valid non-negative cost", color = StatusCoralText) }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            submitReward()
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reward_editor_cost")
                )
                TidyQuickAmountRow(
                    currencySymbol = currencySymbol,
                    presets = listOf("1.00", "2.50", "5.00", "10.00"),
                    currentValue = costText,
                    onSelectPreset = { costText = it },
                    tagPrefix = "reward_quick_amount"
                )
                Text("Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TidyTextSecondary)
                TidyChipRow {
                    RewardCategory.entries.forEach { cat ->
                        TidyFilterChip(
                            label = cat.displayName,
                            selected = category == cat,
                            onClick = { category = cat }
                        )
                    }
                }

                // --- COLLAPSIBLE ADVANCED OPTIONS ---
                TidyAdvancedOptionsAccordion(
                    expanded = showAdvanced,
                    onToggle = { showAdvanced = !showAdvanced },
                    summary = rewardAdvancedSummary,
                    toggleTestTag = "reward_advanced_toggle",
                    title = "Advanced Options"
                ) {
                    TidyTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = "Description",
                        placeholder = "Optional details",
                        singleLine = false,
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (showsMinutes) {
                        TidyTextField(
                            value = screenTimeMinsText,
                            onValueChange = { screenTimeMinsText = it.filter { ch -> ch.isDigit() } },
                            label = "Banked Minutes (Optional)",
                            suffix = "min",
                            placeholder = "e.g., 30 (auto-credited to Bank)",
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    submitReward()
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reward_editor_screen_mins")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { submitReward() },
                enabled = title.trim().isNotEmpty() && !costInvalid,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("reward_editor_save_button")
            ) { Text("Save Reward") }
        },
        dismissButton = {
            TextButton(
                onClick = { requestDismiss() },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Cancel") }
        }
    )

    if (showDiscardDialog) {
        UnsavedChangesDiscardDialog(
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChildProfileDialog(
    initial: ChildProfile?,
    currencySymbol: String,
    usedColors: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long, ChildAgeMode) -> Unit,
    onSaveWithPhoto: ((String, String, String, Long, ChildAgeMode, Bitmap?, Uri?) -> Unit)? = null,
    onSaveWithSchedule: ((String, String, String, Long, ChildAgeMode, Bitmap?, Uri?, Int, Int, Int) -> Unit)? = null,
    onPhotoUpdated: () -> Unit = {}
) {
    val haptics = rememberTidyHaptics()
    val focusManager = LocalFocusManager.current
    val avatarContext = LocalChildAvatarContext.current

    val defaultColor = remember(initial, usedColors) {
        initial?.avatarColorHex
            ?: TidyAvatarSwatches.firstOrNull { it !in usedColors }
            ?: TidyAvatarSwatches[usedColors.size % TidyAvatarSwatches.size]
    }
    val initName = remember(initial) { initial?.name ?: "" }
    val initAgeMode = remember(initial) { initial?.ageModeEnum ?: ChildAgeMode.EARNER }
    val initGoalName = remember(initial) { initial?.savingsGoalName ?: "" }
    val initGoalTarget = remember(initial) { String.format(Locale.UK, "%.2f", (initial?.savingsGoalTargetPence ?: 2000L) / 100.0) }
    val initResolvedSchedule = remember(initial) { StandardTimeWindowEngine.resolveSchedule(initial) }
    val initUsesCustomSchedule = initResolvedSchedule.isCustom

    var name by remember(initial) { mutableStateOf(initName) }
    var colorHex by remember(defaultColor) { mutableStateOf(defaultColor) }
    var ageMode by remember(initial) { mutableStateOf(initAgeMode) }
    var goalName by remember(initial) { mutableStateOf(initGoalName) }
    var goalTargetText by remember(initial) { mutableStateOf(initGoalTarget) }
    var useCustomSchedule by remember(initial) { mutableStateOf(initUsesCustomSchedule) }
    var morningStartMinute by remember(initial) { mutableIntStateOf(initResolvedSchedule.morningStartMinute) }
    var afterSchoolStartMinute by remember(initial) { mutableIntStateOf(initResolvedSchedule.afterSchoolStartMinute) }
    var eveningStartMinute by remember(initial) { mutableIntStateOf(initResolvedSchedule.eveningStartMinute) }
    var pendingPhotoBitmap by remember(initial) { mutableStateOf<Bitmap?>(null) }
    var pendingPhotoUri by remember(initial) { mutableStateOf<Uri?>(null) }
    var nameTouched by remember { mutableStateOf(false) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val ageDefaultSchedule = remember(ageMode) {
        StandardTimeWindowEngine.defaultScheduleForAgeMode(ageMode)
    }
    val activeSchedule = remember(useCustomSchedule, morningStartMinute, afterSchoolStartMinute, eveningStartMinute, ageDefaultSchedule) {
        if (!useCustomSchedule) {
            ageDefaultSchedule
        } else {
            val normalized = StandardTimeWindowEngine.normalizeSchedule(
                morningStartMinute = morningStartMinute,
                afterSchoolStartMinute = afterSchoolStartMinute,
                eveningStartMinute = eveningStartMinute,
                isCustom = true
            )
            val matchesDefault = normalized.morningStartMinute == ageDefaultSchedule.morningStartMinute &&
                normalized.afterSchoolStartMinute == ageDefaultSchedule.afterSchoolStartMinute &&
                normalized.eveningStartMinute == ageDefaultSchedule.eveningStartMinute
            normalized.copy(isCustom = !matchesDefault)
        }
    }

    val draftPreviewBitmap by produceState<Bitmap?>(
        initialValue = pendingPhotoBitmap,
        key1 = pendingPhotoBitmap,
        key2 = pendingPhotoUri,
        key3 = avatarContext.proofStore
    ) {
        value = when {
            pendingPhotoBitmap != null -> pendingPhotoBitmap
            pendingPhotoUri != null -> avatarContext.proofStore?.decodePreviewBitmapFromUri(pendingPhotoUri!!)
            else -> null
        }
    }

    val scheduleChanged = activeSchedule.isCustom != initUsesCustomSchedule ||
        (activeSchedule.isCustom && (
            activeSchedule.morningStartMinute != initResolvedSchedule.morningStartMinute ||
                activeSchedule.afterSchoolStartMinute != initResolvedSchedule.afterSchoolStartMinute ||
                activeSchedule.eveningStartMinute != initResolvedSchedule.eveningStartMinute
            ))

    val isDirty = name != initName ||
        colorHex != defaultColor ||
        ageMode != initAgeMode ||
        goalName != initGoalName ||
        goalTargetText != initGoalTarget ||
        scheduleChanged ||
        pendingPhotoBitmap != null ||
        pendingPhotoUri != null

    val parsedTarget = goalTargetText.toDoubleOrNull()
    val targetInvalid = goalTargetText.isNotBlank() && (parsedTarget == null || parsedTarget < 1.0)
    val nameError = nameTouched && name.trim().isEmpty()

    fun requestDismiss() {
        if (isDirty) {
            haptics.tick()
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    fun applyScheduleChange(newMorning: Int, newAfterSchool: Int, newEvening: Int) {
        val normalized = StandardTimeWindowEngine.normalizeSchedule(
            morningStartMinute = newMorning,
            afterSchoolStartMinute = newAfterSchool,
            eveningStartMinute = newEvening,
            isCustom = true
        )
        morningStartMinute = normalized.morningStartMinute
        afterSchoolStartMinute = normalized.afterSchoolStartMinute
        eveningStartMinute = normalized.eveningStartMinute
        val matchesDefault = normalized.morningStartMinute == ageDefaultSchedule.morningStartMinute &&
            normalized.afterSchoolStartMinute == ageDefaultSchedule.afterSchoolStartMinute &&
            normalized.eveningStartMinute == ageDefaultSchedule.eveningStartMinute
        useCustomSchedule = !matchesDefault
    }

    fun submitChild() {
        if (name.trim().isEmpty() || targetInvalid) {
            nameTouched = true
            shakeTrigger++
            haptics.error()
            return
        }
        haptics.confirm()
        val targetPence = ((parsedTarget ?: 20.0) * 100.0).roundToLong().coerceAtLeast(100L)
        val persistMorning = if (activeSchedule.isCustom) activeSchedule.morningStartMinute else StandardTimeWindowEngine.USE_AGE_DEFAULT
        val persistAfter = if (activeSchedule.isCustom) activeSchedule.afterSchoolStartMinute else StandardTimeWindowEngine.USE_AGE_DEFAULT
        val persistEvening = if (activeSchedule.isCustom) activeSchedule.eveningStartMinute else StandardTimeWindowEngine.USE_AGE_DEFAULT
        when {
            onSaveWithSchedule != null -> {
                onSaveWithSchedule(
                    name.trim(),
                    colorHex,
                    goalName.trim(),
                    targetPence,
                    ageMode,
                    pendingPhotoBitmap,
                    pendingPhotoUri,
                    persistMorning,
                    persistAfter,
                    persistEvening
                )
            }
            onSaveWithPhoto != null && initial == null -> {
                onSaveWithPhoto(
                    name.trim(),
                    colorHex,
                    goalName.trim(),
                    targetPence,
                    ageMode,
                    pendingPhotoBitmap,
                    pendingPhotoUri
                )
            }
            else -> {
                onSave(name.trim(), colorHex, goalName.trim(), targetPence, ageMode)
            }
        }
    }

    TidySheetDialog(
        onDismissRequest = { requestDismiss() },
        title = {
            Text(
                text = if (initial == null) "Add Child Profile" else "Edit ${initial.name}",
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (initial != null) {
                    ChildAvatarPhotoSection(
                        childId = initial.id,
                        childName = name.trim().ifBlank { initial.name },
                        initial = name.trim().firstOrNull()?.uppercase() ?: initial.displayInitial,
                        colorHex = colorHex,
                        onPhotoUpdated = onPhotoUpdated
                    )
                } else {
                    ChildAvatarPhotoSection(
                        childId = null,
                        childName = name.trim().ifBlank { "New Child" },
                        initial = name.trim().firstOrNull()?.uppercase() ?: "?",
                        colorHex = colorHex,
                        previewBitmap = draftPreviewBitmap,
                        onBitmapCaptured = { bmp ->
                            pendingPhotoBitmap = bmp
                            pendingPhotoUri = null
                        },
                        onUriSelected = { uri ->
                            pendingPhotoUri = uri
                            pendingPhotoBitmap = null
                        },
                        onPhotoRemoved = {
                            pendingPhotoBitmap = null
                            pendingPhotoUri = null
                        }
                    )
                }
                TidyTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (!nameTouched && it.isNotEmpty()) nameTouched = true
                    },
                    label = "Child's Name",
                    placeholder = "Enter first name",
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text("Enter a first name to continue", color = StatusCoralText) }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tidyShake(if (nameError) shakeTrigger else 0)
                        .testTag("child_name_input")
                )
                Text("Profile Colour", style = MaterialTheme.typography.labelLarge, color = TidyTextSecondary)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TidyAvatarSwatches.forEach { hex ->
                        val selected = colorHex == hex
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(parseAvatarColor(hex))
                                .clickable {
                                    haptics.tick()
                                    colorHex = hex
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected colour",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                Text("Age mode", style = MaterialTheme.typography.labelLarge, color = TidyTextSecondary)
                AgeModeSelectorChips(
                    selectedMode = ageMode,
                    onSelectMode = { mode ->
                        ageMode = mode
                        if (!useCustomSchedule) {
                            val nextDefaults = StandardTimeWindowEngine.defaultScheduleForAgeMode(mode)
                            morningStartMinute = nextDefaults.morningStartMinute
                            afterSchoolStartMinute = nextDefaults.afterSchoolStartMinute
                            eveningStartMinute = nextDefaults.eveningStartMinute
                        }
                    },
                    chipTagPrefix = "age_mode_chip_",
                    modifier = Modifier.testTag("child_age_mode_chip_row")
                )
                ChildTimeWindowsEditorCard(
                    schedule = activeSchedule,
                    ageMode = ageMode,
                    onAdjustMorning = { delta ->
                        haptics.tick()
                        applyScheduleChange(
                            activeSchedule.morningStartMinute + delta,
                            activeSchedule.afterSchoolStartMinute,
                            activeSchedule.eveningStartMinute
                        )
                    },
                    onAdjustAfterSchool = { delta ->
                        haptics.tick()
                        applyScheduleChange(
                            activeSchedule.morningStartMinute,
                            activeSchedule.afterSchoolStartMinute + delta,
                            activeSchedule.eveningStartMinute
                        )
                    },
                    onAdjustEvening = { delta ->
                        haptics.tick()
                        applyScheduleChange(
                            activeSchedule.morningStartMinute,
                            activeSchedule.afterSchoolStartMinute,
                            activeSchedule.eveningStartMinute + delta
                        )
                    },
                    onResetToAgeDefault = {
                        haptics.tick()
                        useCustomSchedule = false
                        morningStartMinute = ageDefaultSchedule.morningStartMinute
                        afterSchoolStartMinute = ageDefaultSchedule.afterSchoolStartMinute
                        eveningStartMinute = ageDefaultSchedule.eveningStartMinute
                    }
                )
                TidyTextField(
                    value = goalName,
                    onValueChange = { goalName = it },
                    label = "Savings Goal (Optional)",
                    placeholder = "e.g., New Bike, Headphones",
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("child_goal_name_input")
                )
                TidyTextField(
                    value = goalTargetText,
                    onValueChange = { goalTargetText = it },
                    label = "Goal Target",
                    prefix = currencySymbol,
                    placeholder = "20.00",
                    isError = targetInvalid,
                    supportingText = if (targetInvalid) {
                        { Text("Minimum goal target is ${currencySymbol}1.00", color = StatusCoralText) }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            submitChild()
                        }
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("child_goal_target_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { submitChild() },
                enabled = name.trim().isNotEmpty() && !targetInvalid,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("child_profile_save_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(
                onClick = { requestDismiss() },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Cancel") }
        }
    )

    if (showDiscardDialog) {
        UnsavedChangesDiscardDialog(
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            }
        )
    }
}

@Composable
private fun ChildTimeWindowsEditorCard(
    schedule: com.example.data.ChildTimeWindowSchedule,
    ageMode: ChildAgeMode,
    onAdjustMorning: (Int) -> Unit,
    onAdjustAfterSchool: (Int) -> Unit,
    onAdjustEvening: (Int) -> Unit,
    onResetToAgeDefault: () -> Unit
) {
    val step = StandardTimeWindowEngine.STEP_MINUTES
    val canDecMorning = schedule.morningStartMinute - step >= StandardTimeWindowEngine.MIN_MORNING_START_MINUTE
    val canIncMorning = schedule.morningStartMinute + step <= minOf(
        StandardTimeWindowEngine.MAX_MORNING_START_MINUTE,
        schedule.afterSchoolStartMinute - StandardTimeWindowEngine.MIN_SLOT_GAP_MINUTES
    )
    val canDecAfter = schedule.afterSchoolStartMinute - step >= maxOf(
        StandardTimeWindowEngine.MIN_AFTER_SCHOOL_START_MINUTE,
        schedule.morningStartMinute + StandardTimeWindowEngine.MIN_SLOT_GAP_MINUTES
    )
    val canIncAfter = schedule.afterSchoolStartMinute + step <= minOf(
        StandardTimeWindowEngine.MAX_AFTER_SCHOOL_START_MINUTE,
        schedule.eveningStartMinute - StandardTimeWindowEngine.MIN_SLOT_GAP_MINUTES
    )
    val canDecEvening = schedule.eveningStartMinute - step >= maxOf(
        StandardTimeWindowEngine.MIN_EVENING_START_MINUTE,
        schedule.afterSchoolStartMinute + StandardTimeWindowEngine.MIN_SLOT_GAP_MINUTES
    )
    val canIncEvening = schedule.eveningStartMinute + step <= StandardTimeWindowEngine.MAX_EVENING_START_MINUTE

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = TidySurfaceSubtle,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("child_schedule_editor_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = TidyPrimaryText,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "${TidyTerms.TERM_DAILY_STANDARDS} Schedule",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TidyTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = if (schedule.isCustom) TidyBlueSurfaceTint else TidyPillNeutral
                ) {
                    Text(
                        text = if (schedule.isCustom) "Custom" else "Age Default",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (schedule.isCustom) TidyPrimaryText else TidyTextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("child_schedule_status_badge")
                    )
                }
            }

            Text(
                text = "Scales with ${ageMode.shortLabel} (${ageMode.ageRange}). School Mode gates all 3 windows; Holiday Mode only gates Evening / Bedtime.",
                style = MaterialTheme.typography.bodySmall,
                color = TidyTextSecondary
            )

            ChildScheduleWindowRow(
                label = StandardPeriod.MORNING.displayName,
                rangeText = schedule.morningRangeLabel,
                canDecrement = canDecMorning,
                canIncrement = canIncMorning,
                onDecrement = { onAdjustMorning(-step) },
                onIncrement = { onAdjustMorning(step) },
                rowTag = "child_schedule_row_morning",
                decTag = "child_schedule_morning_dec",
                incTag = "child_schedule_morning_inc"
            )
            ChildScheduleWindowRow(
                label = StandardPeriod.AFTER_SCHOOL.displayName,
                rangeText = schedule.afterSchoolRangeLabel,
                canDecrement = canDecAfter,
                canIncrement = canIncAfter,
                onDecrement = { onAdjustAfterSchool(-step) },
                onIncrement = { onAdjustAfterSchool(step) },
                rowTag = "child_schedule_row_after_school",
                decTag = "child_schedule_after_school_dec",
                incTag = "child_schedule_after_school_inc"
            )
            ChildScheduleWindowRow(
                label = StandardPeriod.EVENING.displayName,
                rangeText = schedule.eveningRangeLabel,
                canDecrement = canDecEvening,
                canIncrement = canIncEvening,
                onDecrement = { onAdjustEvening(-step) },
                onIncrement = { onAdjustEvening(step) },
                rowTag = "child_schedule_row_evening",
                decTag = "child_schedule_evening_dec",
                incTag = "child_schedule_evening_inc"
            )

            if (schedule.isCustom) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onResetToAgeDefault,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("child_schedule_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset to Age Default")
                    }
                }
            }
        }
    }
}

@Composable
private fun ChildScheduleWindowRow(
    label: String,
    rangeText: String,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    rowTag: String,
    decTag: String,
    incTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(rowTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = TidyTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = rangeText,
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = TidyTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onDecrement,
            enabled = canDecrement,
            modifier = Modifier.testTag(decTag)
        ) {
            Icon(
                imageVector = Icons.Rounded.Remove,
                contentDescription = "Earlier $label start time",
                tint = if (canDecrement) TidyPrimaryText else TidyTextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(
            onClick = onIncrement,
            enabled = canIncrement,
            modifier = Modifier.testTag(incTag)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Later $label start time",
                tint = if (canIncrement) TidyPrimaryText else TidyTextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun RequirePhotoProofToggleRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TidySurfaceSubtle,
        border = BorderStroke(1.dp, TidyOutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Require Photo Proof",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TidyTextPrimary
                )
                Text(
                    text = "Live camera only — gallery uploads disabled",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

