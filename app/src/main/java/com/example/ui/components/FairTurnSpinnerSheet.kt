package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChildProfile
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import com.example.ui.theme.TidyPrimaryText

private val SPINNER_PROMPTS = listOf(
    "Front Seat",
    "Dog Walk",
    "Movie Pick",
    "First Shower",
    "Table Duty"
)

private val FALLBACK_SLICE_COLORS = listOf(
    Color(0xFF4F46E5),
    Color(0xFF059669),
    Color(0xFFD97706),
    Color(0xFFDB2777),
    Color(0xFF0284C7),
    Color(0xFF7C3AED)
)

/**
 * Pure helper selecting the next Fair Turn Spinner winner.
 * When [fairMode] is true and 2+ participants exist, avoids picking [lastWinnerId] twice in a row.
 */
internal fun pickFairSpinnerWinnerIndex(
    participantIds: List<String>,
    lastWinnerId: String?,
    fairMode: Boolean,
    random: Random = Random.Default
): Int {
    if (participantIds.isEmpty()) return 0
    if (participantIds.size == 1) return 0
    val candidates = if (fairMode && !lastWinnerId.isNullOrBlank()) {
        participantIds.mapIndexedNotNull { idx, id -> if (id != lastWinnerId) idx else null }
            .ifEmpty { participantIds.indices.toList() }
    } else {
        participantIds.indices.toList()
    }
    return candidates[random.nextInt(candidates.size)]
}

/**
 * Tactile Fair Turn Spinner modal sheet to settle sibling debates ("Who gets the front seat?",
 * "Who walks the dog?", "Who picks movie night?") with optional Fair Mode to avoid repeat winners.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FairTurnSpinnerSheet(
    children: List<ChildProfile>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()

    var selectedIds by remember(children) {
        mutableStateOf(children.map { it.id }.toSet())
    }
    var promptText by remember { mutableStateOf(SPINNER_PROMPTS.first()) }
    var fairMode by remember { mutableStateOf(true) }
    var isSpinning by remember { mutableStateOf(false) }
    var lastWinnerId by remember { mutableStateOf<String?>(null) }
    var currentWinner by remember { mutableStateOf<ChildProfile?>(null) }
    val wheelRotationDeg = remember { Animatable(0f) }

    val participants = remember(children, selectedIds) {
        children.filter { it.id in selectedIds }
            .ifEmpty { children.take(1) }
    }

    fun launchSpin() {
        if (isSpinning || participants.isEmpty()) return
        isSpinning = true
        currentWinner = null
        haptics.confirm()

        val winnerIdx = pickFairSpinnerWinnerIndex(
            participantIds = participants.map { it.id },
            lastWinnerId = lastWinnerId,
            fairMode = fairMode
        )
        val winner = participants[winnerIdx]
        val sliceAngle = 360f / participants.size.toFloat()
        // Pointer sits at top (-90 deg). Slice i spans from (-90 + i*sliceAngle + rot)
        val sliceCenterOffset = (winnerIdx + 0.5f) * sliceAngle
        val desiredMod = ((360f - sliceCenterOffset) % 360f + 360f) % 360f
        val currentMod = ((wheelRotationDeg.value % 360f) + 360f) % 360f
        val deltaMod = ((desiredMod - currentMod) + 360f) % 360f
        val jitter = if (participants.size > 1) {
            (Random.nextFloat() - 0.5f) * (sliceAngle * 0.42f)
        } else 0f
        val extraTurns = if (reducedMotion) 360f else (5 + Random.nextInt(3)) * 360f
        val targetDeg = wheelRotationDeg.value + extraTurns + deltaMod + jitter

        scope.launch {
            var lastSliceTick = -1
            wheelRotationDeg.animateTo(
                targetValue = targetDeg,
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 280 else 2800,
                    easing = CubicBezierEasing(0.12f, 0.85f, 0.22f, 1f)
                )
            ) {
                if (!reducedMotion && participants.size > 1) {
                    val step = (value / sliceAngle).toInt()
                    if (step != lastSliceTick) {
                        lastSliceTick = step
                        haptics.tick()
                    }
                }
            }
            haptics.confirm()
            lastWinnerId = winner.id
            currentWinner = winner
            isSpinning = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 620.dp,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = TidyCardWhite,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("fair_turn_spinner_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Fair Turn Spinner",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = TidyTextPrimary,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Settle sibling debates fairly with one spin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                }
                StatusPill(
                    label = if (fairMode) "Fair Mode" else "Random",
                    containerColor = StatusPurpleContainer,
                    contentColor = StatusPurpleText
                )
            }

            // Prompt chips + custom prompt input
            TidyChipRow {
                SPINNER_PROMPTS.forEach { preset ->
                    TidyFilterChip(
                        label = preset,
                        selected = promptText == preset,
                        onClick = {
                            if (!isSpinning) {
                                promptText = preset
                            }
                        }
                    )
                }
            }

            TidyTextField(
                value = promptText,
                onValueChange = { if (!isSpinning) promptText = it },
                label = "What are we spinning for?",
                placeholder = "e.g., Front seat, Dog walk, Board game",
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("spinner_prompt_input")
            )

            // Participating Children Filter
            if (children.size > 1) {
                TidyChipRow {
                    children.forEach { child ->
                        val active = child.id in selectedIds
                        TidyFilterChip(
                            label = child.name,
                            selected = active,
                            onClick = {
                                if (!isSpinning) {
                                    selectedIds = if (active && selectedIds.size > 1) {
                                        selectedIds - child.id
                                    } else {
                                        selectedIds + child.id
                                    }
                                    currentWinner = null
                                }
                            },
                            leadingIcon = if (active) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            // Fair Mode Toggle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidyCanvas,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Fair Turn Protection", style = MaterialTheme.typography.titleSmall, color = TidyTextPrimary)
                        Text("Prevents the same sibling winning twice in a row", style = MaterialTheme.typography.bodySmall, color = TidyTextSecondary)
                    }
                    TidySwitch(
                        checked = fairMode,
                        onCheckedChange = {
                            if (!isSpinning) {
                                haptics.tick()
                                fairMode = it
                            }
                        }
                    )
                }
            }

            // Roulette Wheel Canvas
            val cardBorderColor = TidyOutlineSubtle
            val pointerColor = TidyNavyDeep
            val hubColor = TidyCardWhite
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 260.dp)
                        .fillMaxWidth(0.76f)
                        .aspectRatio(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val rot = wheelRotationDeg.value
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val diameter = size.minDimension - 16.dp.toPx()
                        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f + 6.dp.toPx())
                        val radius = diameter / 2f
                        val center = Offset(topLeft.x + radius, topLeft.y + radius)
                        val count = participants.size.coerceAtLeast(1)
                        val sweep = 360f / count.toFloat()

                        val textPaint = Paint().apply {
                            isAntiAlias = true
                            color = android.graphics.Color.WHITE
                            textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                            textSize = (if (count >= 4) 13.sp else 15.sp).toPx()
                        }

                        participants.forEachIndexed { idx, child ->
                            val sliceColor = runCatching {
                                parseAvatarColor(child.avatarColorHex)
                            }.getOrElse { FALLBACK_SLICE_COLORS[idx % FALLBACK_SLICE_COLORS.size] }
                            val startAngle = -90f + rot + idx * sweep
                            drawArc(
                                color = sliceColor,
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = true,
                                topLeft = topLeft,
                                size = Size(diameter, diameter)
                            )
                            drawArc(
                                color = Color.White.copy(alpha = 0.65f),
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = true,
                                topLeft = topLeft,
                                size = Size(diameter, diameter),
                                style = Stroke(width = 2.dp.toPx())
                            )

                            val midAngleRad = ((startAngle + sweep / 2f) * PI / 180.0)
                            val labelDist = radius * 0.58f
                            val tx = center.x + (cos(midAngleRad) * labelDist).toFloat()
                            val ty = center.y + (sin(midAngleRad) * labelDist).toFloat() + textPaint.textSize * 0.35f
                            val label = if (child.name.length > 9) "${child.name.take(8)}…" else child.name
                            drawContext.canvas.nativeCanvas.drawText(label, tx, ty, textPaint)
                        }

                        // Outer ring
                        drawCircle(
                            color = cardBorderColor,
                            radius = radius,
                            center = center,
                            style = Stroke(width = 3.dp.toPx())
                        )

                        // Center hub
                        drawCircle(
                            color = hubColor,
                            radius = 22.dp.toPx(),
                            center = center
                        )
                        drawCircle(
                            color = pointerColor,
                            radius = 22.dp.toPx(),
                            center = center,
                            style = Stroke(width = 2.5.dp.toPx())
                        )

                        // Top pointer triangle
                        val pointerPath = Path().apply {
                            val tipY = topLeft.y + 10.dp.toPx()
                            val baseY = topLeft.y - 10.dp.toPx()
                            moveTo(center.x, tipY)
                            lineTo(center.x - 11.dp.toPx(), baseY)
                            lineTo(center.x + 11.dp.toPx(), baseY)
                            close()
                        }
                        drawPath(pointerPath, color = pointerColor)
                    }
                }
            }

            // Winner Result Banner
            AnimatedVisibility(visible = currentWinner != null) {
                currentWinner?.let { winner ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = TidyEmeraldContainer,
                        border = BorderStroke(1.2.dp, TidyEmerald.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("spinner_winner_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ChildAvatarCircle(
                                initial = winner.displayInitial,
                                colorHex = winner.avatarColorHex,
                                size = 40.dp,
                                childId = winner.id
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${winner.name}'s Turn!",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TidyEmeraldOnContainer
                                )
                                val cleanPrompt = promptText.trim().ifBlank { "Fair Turn" }
                                Text(
                                    text = "Won \"$cleanPrompt\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyEmeraldOnContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { launchSpin() },
                    enabled = !isSpinning && participants.isNotEmpty(),
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("spinner_spin_button")
                ) {
                    Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            isSpinning -> "Spinning…"
                            currentWinner != null -> "Spin Again"
                            else -> "Spin the Wheel"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = {
                        haptics.tick()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    modifier = Modifier.heightIn(min = 50.dp)
                ) {
                    Text("Done")
                }
            }
        }
    }
}
