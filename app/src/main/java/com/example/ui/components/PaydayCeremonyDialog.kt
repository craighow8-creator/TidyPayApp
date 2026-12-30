package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.example.data.ChildProfile
import com.example.data.DenominationLine
import com.example.data.PaydayCeremonyEngine
import com.example.data.PaydayCeremonyPlan
import com.example.data.PaydayMethod
import com.example.data.formatCurrencyPence
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.TidyHeaderDark
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyPrimaryText

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PaydayCeremonyDialog(
    familyName: String,
    children: List<ChildProfile>,
    currencySymbol: String,
    scheduleLabel: String,
    onDismiss: () -> Unit,
    onSettleBatch: (selectedChildIds: Set<String>, method: PaydayMethod, note: String, onDone: () -> Unit) -> Unit,
    onShareReceipt: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val eligibleChildren = remember(children) { children.filter { it.balancePence > 0L } }
    var currentStep by remember { mutableIntStateOf(0) } // 0=Review, 1=Cash Helper, 2=Confirm, 3=Celebration
    var selectedIds by remember(eligibleChildren) {
        mutableStateOf(eligibleChildren.map { it.id }.toSet())
    }
    val context = LocalContext.current
    val paydayPrefs = remember(context) {
        context.getSharedPreferences("tidypay_appearance_prefs", Context.MODE_PRIVATE)
    }
    var payoutMethod by remember {
        val saved = paydayPrefs.getString("last_payday_method", null)
        mutableStateOf(
            PaydayMethod.entries.firstOrNull { it.name == saved } ?: PaydayMethod.CASH
        )
    }
    var showPerEnvelope by remember { mutableStateOf(false) }
    var packedEnvelopeIds by remember { mutableStateOf(emptySet<String>()) }
    var lastPackedChild by remember { mutableStateOf<Pair<String, String>?>(null) }
    var noteText by remember { mutableStateOf("") }
    var settledSnapshot by remember { mutableStateOf<PaydayCeremonyPlan?>(null) }
    var isSettling by remember { mutableStateOf(false) }

    LaunchedEffect(lastPackedChild?.first) {
        if (lastPackedChild != null) {
            delay(3200L)
            lastPackedChild = null
        }
    }
    LaunchedEffect(currentStep, showPerEnvelope, payoutMethod) {
        if (currentStep != 1 || !showPerEnvelope || payoutMethod != PaydayMethod.CASH) {
            lastPackedChild = null
        }
    }

    val plan = remember(children, selectedIds, currencySymbol, payoutMethod, noteText) {
        PaydayCeremonyEngine.buildCeremonyPlan(
            children = children,
            selectedChildIds = selectedIds,
            currencySymbol = currencySymbol,
            payoutMethod = payoutMethod,
            note = noteText
        )
    }

    val allowSwipeDismiss = (currentStep == 0 || currentStep == 3) && !isSettling
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            if (target == SheetValue.Hidden) allowSwipeDismiss else true
        }
    )

    ModalBottomSheet(
        onDismissRequest = { if (!isSettling) onDismiss() },
        sheetState = sheetState,
        sheetMaxWidth = 640.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = TidyHeaderDark,
        contentColor = TidyTextPrimary,
        sheetGesturesEnabled = allowSwipeDismiss,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !isSettling),
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                if (allowSwipeDismiss) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.36f))
                    )
                } else {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        },
        modifier = Modifier
            .statusBarsPadding()
            .testTag("payday_ceremony_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(TidyCardWhite)
        ) {
            // Header Banner
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TidyHeaderDark)
                    .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 12.dp)
            ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (currentStep == 3) "Payday Settled" else "Payday Ceremony",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                text = scheduleLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { if (!isSettling) onDismiss() },
                            modifier = Modifier.testTag("payday_ceremony_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Payday Ceremony",
                                tint = Color.White
                            )
                        }
                    }

                    if (currentStep < 3) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PaydayStepPill("Review", active = currentStep == 0, completed = currentStep > 0, modifier = Modifier.weight(1f))
                            PaydayStepPill("Cash", active = currentStep == 1, completed = currentStep > 1, modifier = Modifier.weight(1f))
                            PaydayStepPill("Confirm", active = currentStep == 2, completed = false, modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Scrollable Step Content
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    AnimatedContent(
                        targetState = currentStep,
                        transitionSpec = {
                            val forward = targetState > initialState
                            (slideInHorizontally(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) { width -> if (forward) width / 5 else -width / 5 } + fadeIn(tween(180))) togetherWith
                                (slideOutHorizontally(
                                    animationSpec = tween(160)
                                ) { width -> if (forward) -width / 6 else width / 6 } + fadeOut(tween(120)))
                        },
                        label = "payday_ceremony_step"
                    ) { step ->
                        when (step) {
                            0 -> ReviewStepContent(
                                eligibleChildren = eligibleChildren,
                                excludedZeroCount = (children.size - eligibleChildren.size).coerceAtLeast(0),
                                selectedIds = selectedIds,
                                plan = plan,
                                currencySymbol = currencySymbol,
                                onToggleChild = { id ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                                },
                                onSelectAll = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedIds = eligibleChildren.map { it.id }.toSet()
                                },
                                onClearAll = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedIds = emptySet()
                                }
                            )

                            1 -> CashHelperStepContent(
                                plan = plan,
                                currencySymbol = currencySymbol,
                                payoutMethod = payoutMethod,
                                showPerEnvelope = showPerEnvelope,
                                packedEnvelopeIds = packedEnvelopeIds,
                                onSelectMethod = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    payoutMethod = it
                                    paydayPrefs.edit().putString("last_payday_method", it.name).apply()
                                },
                                onTogglePerEnvelope = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showPerEnvelope = it
                                },
                                onToggleEnvelopePacked = { childId ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (childId in packedEnvelopeIds) {
                                        packedEnvelopeIds = packedEnvelopeIds - childId
                                        if (lastPackedChild?.first == childId) lastPackedChild = null
                                    } else {
                                        packedEnvelopeIds = packedEnvelopeIds + childId
                                        val childName = plan.allocations.firstOrNull { it.childId == childId }?.childName
                                        if (childName != null) {
                                            lastPackedChild = childId to childName
                                        }
                                    }
                                }
                            )

                            2 -> ConfirmStepContent(
                                plan = plan,
                                currencySymbol = currencySymbol,
                                noteText = noteText,
                                onNoteChange = { noteText = it.take(48) }
                            )

                            else -> CelebrationStepContent(
                                plan = settledSnapshot ?: plan,
                                currencySymbol = currencySymbol
                            )
                        }
                    }
                }

                // Sticky Thumb-Zone Action Bar (edge-to-edge safe insets)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TidyCardWhite)
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    AnimatedVisibility(
                        visible = lastPackedChild != null && currentStep == 1 && showPerEnvelope && payoutMethod == PaydayMethod.CASH,
                        enter = slideInVertically { it / 2 } + fadeIn(tween(160)),
                        exit = slideOutVertically { it / 2 } + fadeOut(tween(140))
                    ) {
                        val packedInfo = lastPackedChild
                        if (packedInfo != null) {
                            Surface(
                                color = TidyNavyDeep,
                                shape = RoundedCornerShape(12.dp),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .testTag("payday_packed_undo_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${packedInfo.second} moved to Packed",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            packedEnvelopeIds = packedEnvelopeIds - packedInfo.first
                                            lastPackedChild = null
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("payday_packed_undo_banner_btn")
                                    ) {
                                        Text(
                                            text = "Undo",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = StatusAmberContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = TidyOutlineSubtle)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                    when (currentStep) {
                        0 -> {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Cancel", maxLines = 1)
                            }
                            Button(
                                onClick = { currentStep = 1 },
                                enabled = plan.allocations.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("payday_next_to_cash_btn")
                            ) {
                                Text("Cash Helper", fontWeight = FontWeight.Bold)
                            }
                        }

                        1 -> {
                            OutlinedButton(
                                onClick = { currentStep = 0 },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Back", maxLines = 1)
                            }
                            Button(
                                onClick = { currentStep = 2 },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("payday_next_to_confirm_btn")
                            ) {
                                Text("Review & Pay", fontWeight = FontWeight.Bold)
                            }
                        }

                        2 -> {
                            OutlinedButton(
                                onClick = { if (!isSettling) currentStep = 1 },
                                enabled = !isSettling,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Back", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    if (!isSettling && plan.allocations.isNotEmpty()) {
                                        isSettling = true
                                        val frozenPlan = plan
                                        onSettleBatch(
                                            frozenPlan.allocations.map { it.childId }.toSet(),
                                            payoutMethod,
                                            noteText
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            settledSnapshot = frozenPlan
                                            isSettling = false
                                            currentStep = 3
                                        }
                                    }
                                },
                                enabled = !isSettling && plan.allocations.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("payday_confirm_settle_btn")
                            ) {
                                if (isSettling) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = if (isSettling) "Settling..." else "Settle ${formatCurrencyPence(plan.totalPayoutPence, currencySymbol)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        else -> {
                            OutlinedButton(
                                onClick = {
                                    val receipt = PaydayCeremonyEngine.formatPaydayReceiptText(
                                        settledSnapshot ?: plan,
                                        familyName
                                    )
                                    onShareReceipt(receipt)
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 48.dp)
                                    .testTag("payday_share_receipt_btn")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Receipt", maxLines = 1)
                            }
                            Button(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("payday_done_btn")
                            ) {
                                Text("Done", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaydayStepPill(
    label: String,
    active: Boolean,
    completed: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = when {
        active -> TidyPrimaryText
        completed -> TidyEmerald.copy(alpha = 0.85f)
        else -> Color.White.copy(alpha = 0.14f)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (active || completed) FontWeight.Bold else FontWeight.Medium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ReviewStepContent(
    eligibleChildren: List<ChildProfile>,
    excludedZeroCount: Int,
    selectedIds: Set<String>,
    plan: PaydayCeremonyPlan,
    currencySymbol: String,
    onToggleChild: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Compact Hero Total Due Summary (preserves vertical room for larger families)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = TidySurfaceSubtle,
            border = BorderStroke(1.dp, TidyOutlineSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Total Selected Payout",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = TidyTextPrimary
                    )
                    Text(
                        text = "${plan.selectedChildCount} of ${eligibleChildren.size} ready · Vaults safe",
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                    if (excludedZeroCount > 0) {
                        Text(
                            text = "$excludedZeroCount at ${formatCurrencyPence(0L, currencySymbol)} skipped",
                            style = MaterialTheme.typography.labelSmall,
                            color = TidyTextSecondary.copy(alpha = 0.85f)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = formatCurrencyPence(plan.totalPayoutPence, currencySymbol),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 26.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = TidyNavyDeep,
                    modifier = Modifier.testTag("payday_total_due")
                )
            }
        }

        if (eligibleChildren.isEmpty()) {
            Text(
                text = "All children have a zero ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE_LOWER}. Approve chores or ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} to build up the next payday.",
                style = MaterialTheme.typography.bodyMedium,
                color = TidyTextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp)
            )
        } else {
            if (eligibleChildren.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Include in this Payday",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TidyTextPrimary
                    )
                    TextButton(
                        onClick = {
                            if (selectedIds.size == eligibleChildren.size) onClearAll() else onSelectAll()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(if (selectedIds.size == eligibleChildren.size) "Clear" else "Select All")
                    }
                }
            }

            eligibleChildren.forEach { child ->
                val checked = child.id in selectedIds
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (checked) TidyCardWhite else TidySurfaceSubtle,
                    border = BorderStroke(
                        width = if (checked) 1.5.dp else 1.dp,
                        color = if (checked) TidyPrimaryText.copy(alpha = 0.5f) else TidyOutlineSubtle
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onToggleChild(child.id) }
                        .testTag("payday_child_row_${child.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleChild(child.id) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = child.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TidyTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Vault ${formatCurrencyPence(child.savedGoalPence, currencySymbol)} · Give ${formatCurrencyPence(child.giveBalancePence, currencySymbol)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatCurrencyPence(child.balancePence, currencySymbol),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (checked) TidyPrimaryText else TidyTextSecondary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CashHelperStepContent(
    plan: PaydayCeremonyPlan,
    currencySymbol: String,
    payoutMethod: PaydayMethod,
    showPerEnvelope: Boolean,
    packedEnvelopeIds: Set<String>,
    onSelectMethod: (PaydayMethod) -> Unit,
    onTogglePerEnvelope: (Boolean) -> Unit,
    onToggleEnvelopePacked: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "How are you paying out?",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = TidyTextPrimary
        )

        TidyChipRow {
            TidyFilterChip(
                label = "Physical Cash",
                selected = payoutMethod == PaydayMethod.CASH,
                onClick = { onSelectMethod(PaydayMethod.CASH) },
                leadingIcon = {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                modifier = Modifier.testTag("payday_method_cash")
            )
            TidyFilterChip(
                label = "Bank / Digital",
                selected = payoutMethod == PaydayMethod.DIGITAL,
                onClick = { onSelectMethod(PaydayMethod.DIGITAL) },
                leadingIcon = {
                    Icon(Icons.Rounded.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                modifier = Modifier.testTag("payday_method_digital")
            )
        }

        if (payoutMethod == PaydayMethod.CASH) {
            if (plan.allocations.size > 1) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TidySurfaceSubtle,
                    border = BorderStroke(1.dp, TidyOutlineSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SegmentedModeTab(
                            label = "Combined",
                            selected = !showPerEnvelope,
                            onClick = { onTogglePerEnvelope(false) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("payday_cash_combined_chip")
                        )
                        SegmentedModeTab(
                            label = "Per Envelope",
                            selected = showPerEnvelope,
                            onClick = { onTogglePerEnvelope(true) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("payday_cash_envelope_chip")
                        )
                    }
                }
            }

            if (!showPerEnvelope || plan.allocations.size <= 1) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = TidySurfaceSubtle,
                    border = BorderStroke(1.dp, TidyOutlineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payday_combined_cash_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Exact Cash to Withdraw",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep
                            )
                            Text(
                                text = formatCurrencyPence(plan.totalPayoutPence, currencySymbol),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = TidyPrimaryText
                            )
                        }
                        DenominationChipsGrid(lines = plan.combinedCashBreakdown)
                        Text(
                            text = "${plan.totalNotesCount} notes · ${plan.totalCoinsCount} coins (pre-split for each child's envelope)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                }
            } else {
                val unpackedAllocations = plan.allocations.filter { it.childId !in packedEnvelopeIds }
                val packedAllocations = plan.allocations.filter { it.childId in packedEnvelopeIds }
                val packedCount = packedAllocations.size
                val allPacked = packedCount == plan.allocations.size && plan.allocations.isNotEmpty()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (allPacked) {
                            "All envelopes packed!"
                        } else {
                            "Tap each envelope once stuffed"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (allPacked) FontWeight.Bold else FontWeight.Normal,
                        color = if (allPacked) TidyEmeraldOnContainer else TidyTextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = if (allPacked) TidyEmeraldContainer else TidySurfaceSubtle,
                        border = BorderStroke(
                            1.dp,
                            if (allPacked) TidyEmerald.copy(alpha = 0.4f) else TidyOutlineSubtle
                        )
                    ) {
                        Text(
                            text = "$packedCount/${plan.allocations.size} packed",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (allPacked) TidyEmeraldOnContainer else TidyTextPrimary,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("payday_envelope_packed_status")
                        )
                    }
                }

                unpackedAllocations.forEach { alloc ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = TidySurfaceSubtle,
                        border = BorderStroke(1.dp, TidyOutlineSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .semantics {
                                role = Role.Checkbox
                                stateDescription = "Not packed"
                            }
                            .clickable { onToggleEnvelopePacked(alloc.childId) }
                            .testTag("payday_envelope_${alloc.childId}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .border(
                                            width = 2.dp,
                                            color = TidyOutlineSubtle,
                                            shape = CircleShape
                                        )
                                )
                                Text(
                                    text = "${alloc.childName}'s Envelope",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TidyTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatCurrencyPence(alloc.payoutPence, currencySymbol),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TidyPrimaryText
                                )
                            }
                            DenominationChipsGrid(lines = alloc.cashBreakdown)
                        }
                    }
                }

                if (packedAllocations.isNotEmpty()) {
                    if (unpackedAllocations.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(
                                color = TidyOutlineSubtle,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Packed (${packedAllocations.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyTextSecondary,
                                modifier = Modifier.testTag("payday_packed_section_header")
                            )
                            HorizontalDivider(
                                color = TidyOutlineSubtle,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    packedAllocations.forEach { alloc ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TidyEmeraldContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, TidyEmerald.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .animateContentSize(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .semantics {
                                    role = Role.Checkbox
                                    stateDescription = "Packed"
                                }
                                .clickable { onToggleEnvelopePacked(alloc.childId) }
                                .testTag("payday_envelope_${alloc.childId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "${alloc.childName} envelope packed. Tap to undo",
                                    tint = TidyEmerald,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = alloc.childName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TidyEmeraldOnContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatCurrencyPence(alloc.payoutPence, currencySymbol),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = TidyEmeraldOnContainer
                                )
                                Text(
                                    text = "Undo",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TidyPrimaryText
                                )
                            }
                        }
                    }
                }
            }
        } else {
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
                        text = "Transfer Amounts",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep
                    )
                    plan.allocations.forEach { alloc ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(alloc.childName, style = MaterialTheme.typography.bodyMedium, color = TidyTextPrimary)
                            Text(
                                text = formatCurrencyPence(alloc.payoutPence, currencySymbol),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = TidyPrimaryText
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DenominationChipsGrid(lines: List<DenominationLine>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        lines.forEach { line ->
            val isNote = line.denomination.isNote
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isNote) TidyCardWhite else StatusAmberContainer.copy(alpha = 0.85f),
                border = BorderStroke(
                    1.dp,
                    if (isNote) TidyPrimaryText.copy(alpha = 0.4f) else TidyOutlineSubtle
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${line.count}×",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = TidyTextSecondary
                    )
                    Text(
                        text = line.denomination.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isNote) TidyNavyDeep else TidyTextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfirmStepContent(
    plan: PaydayCeremonyPlan,
    currencySymbol: String,
    noteText: String,
    onNoteChange: (String) -> Unit
) {
    val focusManager = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = TidyEmeraldContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, TidyEmerald.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Ready to Settle",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = TidyEmeraldOnContainer
                )
                Text(
                    text = formatCurrencyPence(plan.totalPayoutPence, currencySymbol),
                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.ExtraBold,
                    color = TidyNavyDeep
                )
                Text(
                    text = "${plan.selectedChildCount} ${if (plan.selectedChildCount == 1) "child" else "kids"} · ${plan.payoutMethod.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextPrimary
                )
                if (plan.payoutMethod == PaydayMethod.CASH && plan.combinedCashBreakdown.isNotEmpty()) {
                    Text(
                        text = "Cash: ${PaydayCeremonyEngine.formatCashBreakdownInline(plan.combinedCashBreakdown)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = TidyTextSecondary
                    )
                }
            }
        }

        OutlinedTextField(
            value = noteText,
            onValueChange = onNoteChange,
            label = { Text("Optional receipt note") },
            placeholder = { Text("e.g. Paid in Friday envelope") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = { focusManager.clearFocus() }
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("payday_note_input")
        )

        Text(
            text = "Settling resets each selected child's ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE_LOWER} and weekly tracker to zero and logs a Payday Payout receipt in their ledger. Savings Vaults and Give Jars stay safe.",
            style = MaterialTheme.typography.bodySmall,
            color = TidyTextSecondary
        )
    }
}

@Composable
private fun CelebrationStepContent(
    plan: PaydayCeremonyPlan,
    currencySymbol: String
) {
    val badgeScale = remember { Animatable(0.65f) }
    LaunchedEffect(Unit) {
        badgeScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .testTag("payday_celebration_view"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .graphicsLayer {
                    scaleX = badgeScale.value
                    scaleY = badgeScale.value
                }
                .clip(CircleShape)
                .background(TidyEmeraldContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Payday settled",
                tint = TidyEmerald,
                modifier = Modifier.size(38.dp)
            )
        }
        Text(
            text = "Payday Complete!",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = TidyNavyDeep,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = "${formatCurrencyPence(plan.totalPayoutPence, currencySymbol)} settled for ${plan.selectedChildCount} ${if (plan.selectedChildCount == 1) "child" else "kids"} via ${plan.payoutMethod.label}.",
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = TidyTextSecondary,
            textAlign = TextAlign.Center
        )
        if (plan.note.isNotBlank()) {
            Text(
                text = "\"${plan.note.trim()}\"",
                style = MaterialTheme.typography.bodySmall,
                fontStyle = FontStyle.Italic,
                color = TidyTextSecondary,
                textAlign = TextAlign.Center
            )
        }
        if (plan.allocations.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidySurfaceSubtle,
                border = BorderStroke(1.dp, TidyOutlineSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    plan.allocations.forEach { alloc ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = alloc.childName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatCurrencyPence(alloc.payoutPence, currencySymbol),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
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
private fun SegmentedModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) TidyCardWhite else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) TidyNavyDeep else TidyTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
