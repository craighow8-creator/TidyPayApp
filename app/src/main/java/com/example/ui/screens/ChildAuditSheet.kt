package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.LocalProofStore
import com.example.data.RolloverCalculator
import com.example.data.TidyPayEconomics
import com.example.data.WEEK_DAY_CODES
import com.example.data.formatCurrencyPence
import com.example.data.formatShortTimestamp
import java.io.File
import java.util.Calendar
import java.util.Locale
import com.example.ui.components.ChildAvatarCircle
import com.example.ui.components.ChildCareAndBoundariesCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyChipRow
import com.example.ui.components.TidyEmptyStateCard
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidySheetDialog
import com.example.ui.components.TidySwitch
import com.example.ui.components.TidyTextField
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.components.tidyHorizontalEdgeFade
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
import com.example.ui.theme.TidyHairline
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTrackNeutral

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.TransactionType
import com.example.data.WalletTransaction
import com.example.data.formatSignedCurrencyPence
import com.example.ui.theme.TidyTextMuted
import kotlin.math.roundToLong
import com.example.ui.theme.TidyPrimaryText

private val FLAG_PRESETS = listOf(
    "Bed not neat yet",
    "Clothes still on floor",
    "Homework not checked",
    "Forgot to brush teeth",
    "Left dishes behind"
)

private val PAUSE_REASONS = listOf("Holiday", "At Granny's", "Grounded")
private val AUDIT_LEDGER_FILTERS = listOf("ALL" to "All", "EARN" to "Earned", "SPEND" to "Spent & Card", "GIFT_IOU" to "Gifts & IOUs")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChildAuditSheet(
    child: ChildProfile,
    standards: List<DailyStandard>,
    activeChores: List<ChoreJob>,
    currencySymbol: String,
    transactions: List<WalletTransaction> = emptyList(),
    onToggleExcused: () -> Unit,
    onVerifyOrFlagStandard: (DailyStandard, Boolean, Boolean, String) -> Unit,
    onQuickApproveChore: (ChoreJob) -> Unit,
    onQuickReleaseChore: (ChoreJob) -> Unit,
    onSetAllowancePause: (Boolean, String) -> Unit = { _, _ -> },
    onIssueAdvanceIou: (title: String, amountPence: Long, weeklyRepayPence: Long, creditToWallet: Boolean) -> Unit = { _, _, _, _ -> },
    onForgiveOrReduceIou: (reduceByPence: Long) -> Unit = {},
    onSetSickFreeze: ((days: Int) -> Unit)? = null,
    onSetGroundedMode: ((untilEpochMs: Long, reason: String, lockRewards: Boolean, lockScreenTime: Boolean) -> Unit)? = null,
    todayDayCode: String = TidyPayEconomics.computeTodayDayCode(),
    todayIsoDate: String = RolloverCalculator.formatIsoDateKey(),
    onAuditStandardFailure: ((DailyStandard) -> Unit)? = null,
    onAuditChoreFailure: ((ChoreJob) -> Unit)? = null,
    onViewAsChild: (() -> Unit)? = null,
    onEditChildProfile: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    var flaggingStandard by remember { mutableStateOf<DailyStandard?>(null) }
    var showIssueIouDialog by remember { mutableStateOf(false) }
    var showReduceIouDialog by remember { mutableStateOf(false) }
    var pauseReasonDraft by remember(child.id, child.allowancePauseReason) {
        mutableStateOf(child.allowancePauseReason)
    }
    var ledgerQuery by remember(child.id) { mutableStateOf("") }
    var ledgerFilter by remember(child.id) { mutableStateOf("ALL") }
    var showAllLedger by remember(child.id) { mutableStateOf(false) }
    var zoomingProof by remember { mutableStateOf<Pair<String, File>?>(null) }
    val context = LocalContext.current
    val proofStore = remember(context) { LocalProofStore(context) }
    val haptics = rememberTidyHaptics()

    Surface(
        color = TidyCanvas,
        modifier = Modifier
            .fillMaxSize()
            .testTag("child_audit_sheet")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = TidyCardWhite,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_child_audit_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = TidyNavyDeep
                            )
                        }
                        Text(
                            text = "${child.name} · Parent Audit",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TidyNavyDeep,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { heading() }
                        )
                        if (onEditChildProfile != null) {
                            IconButton(
                                onClick = {
                                    haptics.tick()
                                    onEditChildProfile()
                                },
                                modifier = Modifier.testTag("child_audit_edit_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit ${child.name}'s profile",
                                    tint = TidyPrimaryText
                                )
                            }
                        }
                        if (onViewAsChild != null) {
                            TextButton(
                                onClick = {
                                    haptics.tick()
                                    onViewAsChild()
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("child_audit_view_as_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    tint = TidyPrimaryText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("View as", color = TidyPrimaryText, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = TidyHairline)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 620.dp)
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = TidyCardWhite,
                        border = BorderStroke(1.dp, TidyOutlineSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChildAvatarCircle(
                                initial = child.displayInitial,
                                colorHex = child.avatarColorHex,
                                size = 46.dp,
                                childId = child.id
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = child.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TidyNavyDeep
                                )
                                Text(
                                    text = "Wallet ${formatCurrencyPence(child.balancePence, currencySymbol)} · Vault ${formatCurrencyPence(child.savedGoalPence, currencySymbol)} · ${child.currentStreakDays}d streak",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = TidyTextSecondary
                                )
                            }
                        }
                    }

            // 7-Day Consistency Bar Chart (distinguishes Completed emerald, Sick Freeze sky-indigo, and Pending neutral)
            val weekSlotIsoDates = remember(todayDayCode, todayIsoDate) {
                val todayIdx = WEEK_DAY_CODES.indexOf(todayDayCode).coerceAtLeast(0)
                val baseCal = Calendar.getInstance().apply {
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
                WEEK_DAY_CODES.indices.map { idx ->
                    val c = (baseCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, idx - todayIdx) }
                    String.format(
                        Locale.US,
                        "%04d-%02d-%02d",
                        c.get(Calendar.YEAR),
                        c.get(Calendar.MONTH) + 1,
                        c.get(Calendar.DAY_OF_MONTH)
                    )
                }
            }
            val anySickThisWeek = remember(child.excusedToday, child.excusedDateKeys, child.sickFreezeUntilIsoDate, weekSlotIsoDates, todayDayCode) {
                WEEK_DAY_CODES.indices.any { idx ->
                    val code = WEEK_DAY_CODES[idx]
                    val slotIso = weekSlotIsoDates[idx]
                    child.isSickFrozenOn(slotIso) || (code == todayDayCode && child.excusedToday)
                }
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidyCardWhite,
                border = BorderStroke(1.dp, TidyOutlineSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("audit_consistency_card")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "7-Day Standards Consistency",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TidyTextPrimary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(TidyEmerald)
                                )
                                Text(
                                    text = "Done",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TidyTextSecondary
                                )
                            }
                            if (anySickThisWeek) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.testTag("audit_consistency_legend_sick")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(StatusSkyText)
                                    )
                                    Text(
                                        text = "Sick Freeze",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusSkyText,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        WEEK_DAY_CODES.forEachIndexed { idx, code ->
                            val slotIso = weekSlotIsoDates[idx]
                            val isToday = code == todayDayCode
                            val isSickFrozen = child.isSickFrozenOn(slotIso) || (isToday && child.excusedToday)
                            val isCompleted = !isSickFrozen && child.weekCompletedDays.contains(code)
                            val barFraction = when {
                                isCompleted -> 0.92f
                                isSickFrozen -> 0.78f
                                else -> 0.25f
                            }
                            val barColor = when {
                                isSickFrozen -> StatusSkyText
                                isCompleted -> TidyEmerald
                                else -> TidyTrackNeutral
                            }
                            val barStatusDesc = when {
                                isSickFrozen -> "$code sick day freeze"
                                isCompleted -> "$code completed"
                                else -> "$code pending"
                            }
                            val barTag = when {
                                isSickFrozen -> "audit_consistency_bar_sick_$code"
                                isCompleted -> "audit_consistency_bar_done_$code"
                                else -> "audit_consistency_bar_empty_$code"
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(barFraction)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSickFrozen) StatusSkyContainer else barColor)
                                            .then(
                                                if (isSickFrozen) {
                                                    Modifier.border(
                                                        width = 1.5.dp,
                                                        color = StatusSkyText,
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .semantics { contentDescription = barStatusDesc }
                                            .testTag(barTag),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSickFrozen) {
                                            Icon(
                                                imageVector = Icons.Rounded.Healing,
                                                contentDescription = null,
                                                tint = StatusSkyText,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = code,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = when {
                                        isSickFrozen || isToday -> FontWeight.Bold
                                        isCompleted -> FontWeight.SemiBold
                                        else -> FontWeight.Normal
                                    },
                                    color = when {
                                        isSickFrozen -> StatusSkyText
                                        isCompleted -> TidyEmerald
                                        isToday -> TidyPrimaryText
                                        else -> TidyTextSecondary
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Care & Boundaries: Multi-Day Sick Day Streak Freeze + Grounded Mode
            ChildCareAndBoundariesCard(
                child = child,
                onSetSickFreeze = { days ->
                    if (onSetSickFreeze != null) {
                        onSetSickFreeze(days)
                    } else {
                        onToggleExcused()
                    }
                },
                onSetGroundedMode = { untilEpochMs, reason, lockRewards, lockScreenTime ->
                    onSetGroundedMode?.invoke(untilEpochMs, reason, lockRewards, lockScreenTime)
                }
            )

            // Pocket Money Pause Toggle & Reason
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (child.allowancePaused) StatusAmberContainer.copy(alpha = 0.7f) else TidyCardWhite,
                border = BorderStroke(1.dp, if (child.allowancePaused) StatusAmberText.copy(alpha = 0.35f) else TidyOutlineSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PauseCircle, contentDescription = null, tint = if (child.allowancePaused) StatusAmberText else TidyPrimaryText, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pause Weekly Allowance", style = MaterialTheme.typography.titleSmall, color = TidyTextPrimary)
                            Text(
                                text = if (child.allowancePaused) {
                                    "Automatic pocket money paused${if (child.allowancePauseReason.isNotBlank()) " (${child.allowancePauseReason})" else ""}"
                                } else {
                                    "Temporarily pause during holidays or time off"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary
                            )
                        }
                        TidySwitch(
                            checked = child.allowancePaused,
                            onCheckedChange = { paused ->
                                haptics.tick()
                                onSetAllowancePause(paused, pauseReasonDraft.trim())
                            },
                            modifier = Modifier.testTag("child_audit_pause_allowance_switch")
                        )
                    }
                    if (child.allowancePaused) {
                        TidyChipRow {
                            PAUSE_REASONS.forEach { reason ->
                                TidyFilterChip(
                                    label = reason,
                                    selected = child.allowancePauseReason == reason,
                                    onClick = {
                                        pauseReasonDraft = reason
                                        onSetAllowancePause(true, reason)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Advance / IOU Manager Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (child.hasActiveAdvance) StatusAmberContainer.copy(alpha = 0.55f) else TidyCardWhite,
                border = BorderStroke(1.dp, if (child.hasActiveAdvance) StatusAmberText.copy(alpha = 0.35f) else TidyOutlineSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(20.dp))
                            Column {
                                Text("Allowance Advance & IOU", style = MaterialTheme.typography.titleSmall, color = TidyTextPrimary)
                                Text(
                                    text = if (child.hasActiveAdvance) {
                                        "Owes ${formatCurrencyPence(child.advanceOwedPence, currencySymbol)} · Repays ${formatCurrencyPence(child.advanceWeeklyRepayPence, currencySymbol)}/wk"
                                    } else {
                                        "No active IOU · Auto-deducts from weekly allowance when issued"
                                    },
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = if (child.hasActiveAdvance) StatusAmberText else TidyTextSecondary
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { haptics.tick(); showIssueIouDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("issue_iou_button")
                        ) {
                            Text("Issue IOU", maxLines = 2)
                        }
                        if (child.hasActiveAdvance) {
                            OutlinedButton(
                                onClick = { haptics.tick(); showReduceIouDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("reduce_iou_button")
                            ) {
                                Text("Reduce / Forgive", maxLines = 2)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = TidyOutlineSubtle)

            // Standards Verify / Undo / Flag Controls
            Text(
                text = "Today's Standards Audit",
                style = MaterialTheme.typography.titleMedium,
                color = TidyTextPrimary,
                modifier = Modifier.semantics { heading() }
            )
            if (standards.isEmpty()) {
                TidyEmptyStateCard(
                    title = "No ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} assigned",
                    subtitle = "Add ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} in House so ${child.name} can track and unlock earnings.",
                    icon = Icons.Rounded.TaskAlt,
                    iconTint = TidyPrimaryText,
                    iconContainerColor = StatusPurpleContainer
                )
            } else {
                standards.forEach { std ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = TidyCardWhite,
                        border = BorderStroke(1.dp, TidyOutlineSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(std.title, style = MaterialTheme.typography.titleSmall, color = TidyTextPrimary)
                                Spacer(modifier = Modifier.height(4.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val failedToday = std.isAuditFailedForDate(todayIsoDate)
                                    StatusPill(
                                        label = when {
                                            failedToday -> "Audit Failed"
                                            std.flaggedNote.isNotBlank() -> "Flagged"
                                            std.verifiedByParent -> "Verified"
                                            std.completedToday -> "Completed"
                                            std.inProgressToday -> "In Progress"
                                            else -> "Not Started"
                                        },
                                        containerColor = when {
                                            failedToday || std.flaggedNote.isNotBlank() -> StatusCoralContainer
                                            std.verifiedByParent || std.completedToday -> TidyEmeraldContainer
                                            std.inProgressToday -> StatusSkyContainer
                                            else -> TidyCanvas
                                        },
                                        contentColor = when {
                                            failedToday || std.flaggedNote.isNotBlank() -> StatusCoralText
                                            std.verifiedByParent || std.completedToday -> TidyEmeraldOnContainer
                                            std.inProgressToday -> StatusSkyText
                                            else -> TidyTextSecondary
                                        }
                                    )
                                }
                                if (std.flaggedNote.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(std.flaggedNote, style = MaterialTheme.typography.bodySmall, color = StatusCoralText)
                                }
                            }
                            val stdProof = remember(std.id, std.updatedAtEpochMs) {
                                proofStore.getProofFileIfExists(LocalProofStore.standardProofKey(std.id))
                            }
                            if (stdProof != null) {
                                InlineProofThumbnailTile(
                                    label = "PROOF",
                                    file = stdProof,
                                    contentDescription = "${std.title} proof photo",
                                    height = 108.dp,
                                    testTag = "child_audit_std_proof_${std.id}",
                                    onClick = { zoomingProof = std.title to stdProof },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TextButton(
                                    onClick = {
                                        haptics.confirm()
                                        onVerifyOrFlagStandard(std, true, true, "")
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics { contentDescription = "Verify ${std.title}" }
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = TidyEmerald, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Verify", color = TidyEmeraldOnContainer, fontWeight = FontWeight.SemiBold)
                                }
                                TextButton(
                                    onClick = {
                                        haptics.tick()
                                        onVerifyOrFlagStandard(std, false, false, "")
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics { contentDescription = "Undo ${std.title}" }
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, tint = TidyTextSecondary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Undo", color = TidyTextSecondary, fontWeight = FontWeight.Medium)
                                }
                                TextButton(
                                    onClick = {
                                        haptics.tick()
                                        flaggingStandard = std
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics { contentDescription = "Flag ${std.title}" }
                                ) {
                                    Icon(Icons.Rounded.Flag, contentDescription = null, tint = StatusCoralText, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Flag", color = StatusCoralText, fontWeight = FontWeight.Medium)
                                }
                                if (onAuditStandardFailure != null) {
                                    TextButton(
                                        onClick = {
                                            haptics.tick()
                                            onAuditStandardFailure(std)
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .semantics { contentDescription = "Log audit failure for ${std.title}" }
                                            .testTag("child_audit_log_failure_std_${std.id}")
                                    ) {
                                        Icon(Icons.Rounded.Gavel, contentDescription = null, tint = StatusCoralText, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Audit Fail", color = StatusCoralText, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (activeChores.isNotEmpty()) {
                HorizontalDivider(color = TidyOutlineSubtle)
                Text(
                    text = "Active Jobs Override",
                    style = MaterialTheme.typography.titleMedium,
                    color = TidyTextPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                activeChores.forEach { chore ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = TidyCardWhite,
                        border = BorderStroke(1.dp, TidyOutlineSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(chore.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${chore.statusEnum.label} · ${formatCurrencyPence(chore.rewardPence, currencySymbol)}",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = TidyTextSecondary
                                )
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (chore.statusEnum != ChoreStatus.APPROVED) {
                                    TextButton(
                                        onClick = {
                                            haptics.confirm()
                                            onQuickApproveChore(chore)
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Pay Now", color = TidyEmeraldOnContainer, fontWeight = FontWeight.Bold)
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        haptics.tick()
                                        onQuickReleaseChore(chore)
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Reset", color = StatusAmberText)
                                }
                                if (onAuditChoreFailure != null) {
                                    TextButton(
                                        onClick = {
                                            haptics.tick()
                                            onAuditChoreFailure(chore)
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("child_audit_log_failure_chore_${chore.id}")
                                    ) {
                                        Text("Log Failure", color = StatusCoralText)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Searchable Child Ledger History
            if (transactions.isNotEmpty()) {
                HorizontalDivider(color = TidyOutlineSubtle)
                Text(
                    text = "${child.name}'s Activity Ledger",
                    style = MaterialTheme.typography.titleMedium,
                    color = TidyTextPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                TidyTextField(
                    value = ledgerQuery,
                    onValueChange = { ledgerQuery = it },
                    label = "Search ledger",
                    placeholder = "Filter by title or note",
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = if (ledgerQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { ledgerQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                            }
                        }
                    } else null,
                    modifier = Modifier.fillMaxWidth().testTag("audit_ledger_search")
                )
                TidyChipRow {
                    AUDIT_LEDGER_FILTERS.forEach { (key, label) ->
                        TidyFilterChip(
                            label = label,
                            selected = ledgerFilter == key,
                            onClick = { ledgerFilter = key }
                        )
                    }
                }
                val matchingAllTxs = remember(transactions, ledgerQuery, ledgerFilter) {
                    val q = ledgerQuery.trim().lowercase()
                    transactions.filter { tx ->
                        val typeMatch = when (ledgerFilter) {
                            "EARN" -> tx.typeEnum in setOf(
                                TransactionType.EARN_STANDARD,
                                TransactionType.EARN_CHORE,
                                TransactionType.EARN_BONUS,
                                TransactionType.BEHAVIOR_BONUS,
                                TransactionType.WEEKLY_ALLOWANCE,
                                TransactionType.INTEREST_EARNED,
                                TransactionType.PARENT_MATCH
                            )
                            "SPEND" -> tx.typeEnum in setOf(
                                TransactionType.REDEEM_REWARD,
                                TransactionType.IRL_CARD_SPEND,
                                TransactionType.BEHAVIOR_DEDUCTION,
                                TransactionType.CASHOUT_REQUEST,
                                TransactionType.CHARITY_GIFT
                            )
                            "GIFT_IOU" -> tx.typeEnum in setOf(
                                TransactionType.GIFT_MONEY,
                                TransactionType.ADVANCE_ISSUED,
                                TransactionType.ADVANCE_REPAYMENT
                            )
                            else -> true
                        }
                        val queryMatch = q.isEmpty() ||
                            tx.title.lowercase().contains(q) ||
                            tx.typeEnum.label.lowercase().contains(q)
                        typeMatch && queryMatch
                    }
                }
                val visibleTxs = if (showAllLedger) matchingAllTxs else matchingAllTxs.take(25)
                if (matchingAllTxs.isEmpty()) {
                    Text(
                        text = "No matching entries for \"$ledgerQuery\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextMuted
                    )
                } else {
                    visibleTxs.forEach { tx ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TidyCardWhite,
                            border = BorderStroke(1.dp, TidyOutlineSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = TidyTextPrimary)
                                    Text(
                                        text = "${tx.typeEnum.label} · ${formatShortTimestamp(tx.createdAtEpochMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TidyTextSecondary
                                    )
                                }
                                Text(
                                    text = formatSignedCurrencyPence(tx.amountPence, currencySymbol),
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = if (tx.amountPence >= 0L) TidyEmeraldOnContainer else StatusCoralText
                                )
                            }
                        }
                    }
                    if (matchingAllTxs.size > 25 && !showAllLedger) {
                        OutlinedButton(
                            onClick = { showAllLedger = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("Show all ${matchingAllTxs.size} entries", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
                }
            }
        }
    }

    zoomingProof?.let { (caption, file) ->
        ProofZoomViewerSheet(
            caption = caption,
            file = file,
            onDismiss = { zoomingProof = null }
        )
    }

    if (showIssueIouDialog) {
        var iouTitle by remember { mutableStateOf("Toy Shop Advance") }
        var iouAmountText by remember { mutableStateOf("5.00") }
        var repayPence by remember { mutableLongStateOf(200L) }
        var creditWallet by remember { mutableStateOf(false) }
        val amtPence = ((iouAmountText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
        val valid = iouTitle.trim().isNotEmpty() && amtPence in 50L..50_000L

        TidySheetDialog(
            onDismissRequest = { showIssueIouDialog = false },
            title = { Text("Issue Advance / IOU", modifier = Modifier.semantics { heading() }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TidyTextField(
                        value = iouTitle,
                        onValueChange = { iouTitle = it },
                        label = "What is this advance for?",
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )
                    TidyTextField(
                        value = iouAmountText,
                        onValueChange = { iouAmountText = it },
                        label = "Amount",
                        prefix = currencySymbol,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Weekly Auto-Repayment", style = MaterialTheme.typography.labelMedium, color = TidyTextSecondary)
                    TidyChipRow {
                        listOf(100L, 200L, 500L).forEach { rate ->
                            TidyFilterChip(
                                label = "${formatCurrencyPence(rate, currencySymbol)}/wk",
                                selected = repayPence == rate,
                                onClick = { repayPence = rate }
                            )
                        }
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = TidyCanvas, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Add to ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE}", style = MaterialTheme.typography.labelLarge)
                                Text("Off if you already paid cash/card outside app", style = MaterialTheme.typography.bodySmall, color = TidyTextSecondary)
                            }
                            TidySwitch(checked = creditWallet, onCheckedChange = { haptics.tick(); creditWallet = it })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.confirm()
                        onIssueAdvanceIou(iouTitle.trim(), amtPence, repayPence, creditWallet)
                        showIssueIouDialog = false
                    },
                    enabled = valid,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Record IOU") }
            },
            dismissButton = {
                TextButton(onClick = { showIssueIouDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showReduceIouDialog) {
        var reduceText by remember(child.advanceOwedPence) {
            mutableStateOf(String.format(java.util.Locale.UK, "%.2f", child.advanceOwedPence / 100.0))
        }
        val reducePence = ((reduceText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
        val valid = reducePence in 1L..child.advanceOwedPence
        TidySheetDialog(
            onDismissRequest = { showReduceIouDialog = false },
            title = { Text("Reduce or Forgive IOU", modifier = Modifier.semantics { heading() }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${child.name} currently owes ${formatCurrencyPence(child.advanceOwedPence, currencySymbol)}.",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = TidyTextSecondary
                    )
                    TidyTextField(
                        value = reduceText,
                        onValueChange = { reduceText = it },
                        label = "Amount to reduce",
                        prefix = currencySymbol,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.confirm()
                        onForgiveOrReduceIou(reducePence)
                        showReduceIouDialog = false
                    },
                    enabled = valid,
                    colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Apply Reduction") }
            },
            dismissButton = {
                TextButton(onClick = { showReduceIouDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel")
                }
            }
        )
    }

    flaggingStandard?.let { std ->
        var note by remember(std.id) { mutableStateOf(std.flaggedNote) }
        val presetScroll = rememberScrollState()
        fun submitFlag() {
            haptics.confirm()
            onVerifyOrFlagStandard(std, false, false, note.ifBlank { "Please re-check and finish properly." })
            flaggingStandard = null
        }
        TidySheetDialog(
            onDismissRequest = { flaggingStandard = null },
            title = {
                Text(
                    text = "Flag \"${std.title}\"",
                    modifier = Modifier.semantics { heading() }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Unchecks the standard and pushes a fix note straight to ${child.name}'s Home banner.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                    TidyChipRow {
                        FLAG_PRESETS.forEach { preset ->
                            TidyFilterChip(
                                label = preset,
                                selected = note == preset,
                                onClick = { note = preset }
                            )
                        }
                    }
                    TidyTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = "Fix Note",
                        placeholder = "Explain what needs fixing",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitFlag() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { submitFlag() },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCoralText),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Flag & Notify") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        haptics.tick()
                        flaggingStandard = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}
