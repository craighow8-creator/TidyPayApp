package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.example.data.ChildAgeMode
import com.example.data.formatCurrencyPence
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.TidyBorderControl
import com.example.ui.theme.TidyCardTranslucent
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyHairline
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyFocusIndigo
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidySwitchTrackOff
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import com.example.ui.theme.TidyPrimaryText

/**
 * Standardized design system tokens for border radius, elevation, card padding, and button padding
 * shared across every TidyPay screen so cards and actions never drift visually.
 */
object TidyTokens {
    val CardRadius: Dp = 20.dp
    val SubCardRadius: Dp = 16.dp
    val ButtonRadius: Dp = 16.dp
    val InputRadius: Dp = 16.dp
    val CardElevation: Dp = 0.dp
    val HeroElevation: Dp = 0.dp
    val SubCardElevation: Dp = 0.dp
    val CardPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 16.dp)
    val HeroCardPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 20.dp)
    val ButtonPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
    const val MotionFastMs: Int = 140
    const val MotionStandardMs: Int = 180
}

/**
 * Returns true when the user has disabled system animations (reduced motion preference).
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Standardized haptic feedback wrapper for consistent tactile ticks and confirmations.
 */
class TidyHaptics internal constructor(private val feedback: HapticFeedback) {
    fun tick() = feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    fun confirm() = feedback.performHapticFeedback(HapticFeedbackType.LongPress)
    fun error() = feedback.performHapticFeedback(HapticFeedbackType.LongPress)
}

@Composable
fun rememberTidyHaptics(): TidyHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { TidyHaptics(feedback) }
}

/**
 * Applies tabular numerals ("tnum") so currency values, percentages, and counters never
 * jitter horizontally during live updates.
 */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/**
 * Soft alpha fade along the horizontal edges of scrollable chip/child strips so overflow
 * reads cleanly on any background surface color.
 */
fun Modifier.tidyHorizontalEdgeFade(
    showStartFade: Boolean,
    showEndFade: Boolean,
    fadeWidth: Dp = 20.dp
): Modifier {
    if (!showStartFade && !showEndFade) return this
    return this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            val widthPx = fadeWidth.toPx().coerceAtMost(size.width / 3f)
            if (showStartFade && widthPx > 0f) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to Color.Transparent,
                        1f to Color.Black,
                        startX = 0f,
                        endX = widthPx
                    ),
                    topLeft = Offset.Zero,
                    size = Size(widthPx, size.height),
                    blendMode = BlendMode.DstIn
                )
            }
            if (showEndFade && widthPx > 0f) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to Color.Black,
                        1f to Color.Transparent,
                        startX = size.width - widthPx,
                        endX = size.width
                    ),
                    topLeft = Offset(size.width - widthPx, 0f),
                    size = Size(widthPx, size.height),
                    blendMode = BlendMode.DstIn
                )
            }
        }
}

/**
 * Subtle tactile spring press-scale feedback for interactive task rows and cards.
 * Automatically disables scaling when system reduced-motion is enabled.
 */
fun Modifier.tidyPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.985f
): Modifier = composed {
    if (rememberReducedMotion()) return@composed this
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "tidy_press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Crisp directional rolling currency transition with tabular numerals whenever a child's
 * balance, pending amount, or vault total changes. Respects system reduced motion.
 */
@Composable
fun AnimatedBalanceText(
    amountPence: Long,
    currencySymbol: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Bold
) {
    val reducedMotion = rememberReducedMotion()
    val tabularStyle = remember(style) { style.tabular() }
    if (reducedMotion) {
        Text(
            text = formatCurrencyPence(amountPence, currencySymbol),
            style = tabularStyle,
            fontWeight = fontWeight,
            color = color,
            modifier = modifier
        )
        return
    }
    AnimatedContent(
        targetState = amountPence,
        transitionSpec = {
            val increasing = targetState >= initialState
            val enterSlide = slideInVertically(
                animationSpec = tween(durationMillis = TidyTokens.MotionStandardMs)
            ) { height -> if (increasing) height / 3 else -height / 3 }
            val exitSlide = slideOutVertically(
                animationSpec = tween(durationMillis = TidyTokens.MotionFastMs)
            ) { height -> if (increasing) -height / 3 else height / 3 }
            (enterSlide + fadeIn(tween(TidyTokens.MotionStandardMs))) togetherWith
                (exitSlide + fadeOut(tween(TidyTokens.MotionFastMs)))
        },
        label = "animated_balance_text",
        modifier = modifier
    ) { valuePence ->
        Text(
            text = formatCurrencyPence(valuePence, currencySymbol),
            style = tabularStyle,
            fontWeight = fontWeight,
            color = color
        )
    }
}

/**
 * Layered translucent card with standardized 22.dp radius, native Material elevation,
 * tint-matched 1.dp hairline border, and generous touch-friendly spacing across all TidyPay screens.
 */
@Composable
fun TidyCard(
    modifier: Modifier = Modifier,
    containerColor: Color = TidyCardTranslucent,
    borderColor: Color? = null,
    elevation: Dp = TidyTokens.CardElevation,
    cornerRadius: Dp = TidyTokens.CardRadius,
    contentPadding: PaddingValues = TidyTokens.CardPadding,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        shadowElevation = elevation,
        border = borderColor?.let { BorderStroke(1.dp, it) },
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Clean hairline divider separating rows inside grouped tabular views (Schedules, Privilege Banks,
 * Ledger, Savings buckets) so nested card stacks never cause visual noise or scroll fatigue.
 */
@Composable
fun TidyTabularDivider(
    modifier: Modifier = Modifier
) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.5.dp,
        color = TidyHairline
    )
}

/**
 * Standardized native Material 3 bottom sheet replacing legacy floating AlertDialogs across
 * TidyPay forms, editors, pickers, and action confirmations.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TidyBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    scrollable: Boolean = true,
    headerTrailing: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        sheetMaxWidth = 640.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = TidyCardWhite,
        tonalElevation = 0.dp,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = TidyBorderControl.copy(alpha = 0.7f)
            )
        },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            if (!title.isNullOrBlank() || headerTrailing != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (!title.isNullOrBlank()) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                        if (!subtitle.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary
                            )
                        }
                    }
                    headerTrailing?.invoke()
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(weight = 1f, fill = false)
                    .then(
                        if (scrollable) {
                            Modifier
                                .blockBottomSheetNestedScroll()
                                .verticalScroll(rememberScrollState())
                        } else {
                            Modifier
                        }
                    ),
                content = content
            )

            if (footer != null) {
                Spacer(modifier = Modifier.height(16.dp))
                footer()
            }
        }
    }
}

/**
 * Native Material 3 bottom sheet with structured header/body/action slots that replaces
 * legacy floating AlertDialogs for forms, editors, pickers, and action confirmations.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TidySheetDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        sheetMaxWidth = 640.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = TidyCardWhite,
        tonalElevation = 0.dp,
        dragHandle = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(TidyTintBorder)
                )
                BottomSheetDefaults.DragHandle(
                    color = TidyBorderControl.copy(alpha = 0.65f)
                )
            }
        },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            if (icon != null || title != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (icon != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TidySurfaceSubtle,
                            border = BorderStroke(1.dp, TidyTintBorder),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                icon()
                            }
                        }
                    }
                    if (title != null) {
                        Box(modifier = Modifier.weight(1f)) {
                            CompositionLocalProvider(
                                LocalTextStyle provides MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = TidyNavyDeep
                                ),
                                LocalContentColor provides TidyNavyDeep
                            ) {
                                title()
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (text != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(weight = 1f, fill = false)
                        .blockBottomSheetNestedScroll()
                ) {
                    text()
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            HorizontalDivider(color = TidyTintBorder, thickness = 1.dp)
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                dismissButton?.invoke()
                confirmButton()
            }
        }
    }
}

/**
 * Unified, high-contrast form field with consistent 14.dp corner radius, crisp placeholder contrast,
 * soft resting surface tint, and clear Royal Indigo focus ring.
 */
@Composable
fun TidyTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    prefix: String? = null,
    suffix: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    supportingText: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val focusRingColor by animateColorAsState(
        targetValue = when {
            isFocused && isError -> StatusCoralText.copy(alpha = 0.16f)
            isFocused -> TidyFocusIndigo.copy(alpha = 0.15f)
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 150),
        label = "tidy_text_field_focus_ring"
    )
    val hasSupporting = supportingText != null

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        interactionSource = interactionSource,
        label = if (label.isNotEmpty()) {
            {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else null,
        placeholder = placeholder?.let { hint ->
            {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TidyTextSecondary.copy(alpha = 0.72f),
                    maxLines = if (singleLine) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 1.dp)
                )
            }
        },
        prefix = prefix?.let { p ->
            {
                Text(
                    text = p,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = TidyNavyDeep
                )
            }
        },
        suffix = suffix?.let { s ->
            {
                Text(
                    text = s,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = TidyTextSecondary
                )
            }
        },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        isError = isError,
        supportingText = supportingText,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        shape = RoundedCornerShape(TidyTokens.InputRadius),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = TidySurfaceSubtle,
            unfocusedContainerColor = TidySurfaceSubtle,
            errorContainerColor = TidySurfaceSubtle,
            focusedBorderColor = TidyFocusIndigo,
            unfocusedBorderColor = TidyTintBorder,
            errorBorderColor = StatusCoralText,
            focusedLabelColor = TidyFocusIndigo,
            unfocusedLabelColor = TidyTextSecondary,
            errorLabelColor = StatusCoralText,
            focusedTextColor = TidyTextPrimary,
            unfocusedTextColor = TidyTextPrimary,
            cursorColor = TidyFocusIndigo
        ),
        modifier = modifier.drawBehind {
            if (focusRingColor.alpha > 0f) {
                val haloPx = 3.dp.toPx()
                val topOffset = 8.dp.toPx()
                val bottomInset = if (hasSupporting) 20.dp.toPx() else 0f
                val boxHeight = (size.height - topOffset - bottomInset).coerceAtLeast(0f)
                drawRoundRect(
                    color = focusRingColor,
                    topLeft = Offset(-haloPx, topOffset - haloPx),
                    size = Size(size.width + haloPx * 2f, boxHeight + haloPx * 2f),
                    cornerRadius = CornerRadius(19.dp.toPx(), 19.dp.toPx())
                )
            }
        }
    )
}

/**
 * Restrained inline semantic status indicator (6.dp semantic dot + high-contrast text).
 * Replaces noisy multi-color pill fills across cards and headers.
 */
@Composable
fun TidyInlineStatus(
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = true
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = accentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Single-line horizontally scrollable chip strip that guarantees preset/filter options
 * never wrap into ragged multi-line orphan rows on any phone width or font scale.
 */
@Composable
fun TidyChipRow(
    modifier: Modifier = Modifier,
    testTag: String? = null,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * Sleek hairline selection chip (36.dp visible pill) inside a guaranteed >= 48.dp touch target
 * with consistent Cobalt active styling across dark and light modes.
 */
@Composable
fun TidyFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val haptics = rememberTidyHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor = if (selected) TidyPrimaryText.copy(alpha = 0.14f) else TidySurfaceSubtle
    val borderColor = if (selected) TidyPrimaryText else TidyTintBorder
    val contentColor = if (selected) TidyPrimaryText else TidyTextSecondary

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .semantics {
                role = Role.Checkbox
                this.selected = selected
            }
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current
            ) {
                haptics.tick()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = bgColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (leadingIcon != null) {
                    CompositionLocalProvider(LocalContentColor provides contentColor) {
                        leadingIcon()
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Disciplined structural section header with neutral 1.dp hairline icon vessel and trailing metadata.
 */
@Composable
fun TidySectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = TidyPrimaryText,
    @Suppress("UNUSED_PARAMETER") iconBg: Color = StatusPurpleContainer,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TidySurfaceSubtle)
                        .border(1.dp, TidyTintBorder, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TidyNavyDeep,
                    modifier = Modifier.semantics { heading() }
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextMuted
                    )
                }
            }
        }
        trailing?.invoke()
    }
}

/**
 * Clean, neutral translucent empty state with strict 1.dp hairline border and <= 3 visual components.
 */
@Composable
fun TidyEmptyStateCard(
    title: String,
    subtitle: String,
    icon: ImageVector = Icons.Rounded.Inbox,
    modifier: Modifier = Modifier,
    iconTint: Color = TidyPrimaryText,
    @Suppress("UNUSED_PARAMETER") iconContainerColor: Color = StatusPurpleContainer,
    actionLabel: String? = null,
    actionTestTag: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    TidyCard(
        modifier = modifier,
        elevation = TidyTokens.CardElevation,
        cornerRadius = TidyTokens.CardRadius,
        borderColor = TidyTintBorder,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(TidySurfaceSubtle)
                    .border(1.dp, TidyTintBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TidyNavyDeep,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TidyTextSecondary,
                    textAlign = TextAlign.Center
                )
            }
            if (actionLabel != null && onActionClick != null) {
                Button(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    contentPadding = TidyTokens.ButtonPadding,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .then(if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Centered minimalist empty state used inside cards or standalone sections.
 */
@Composable
fun QuietEmptyState(
    message: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector = Icons.Rounded.Inbox,
    iconTint: Color = TidyPrimaryText,
    @Suppress("UNUSED_PARAMETER") iconContainerColor: Color = StatusPurpleContainer
) {
    Surface(
        shape = RoundedCornerShape(TidyTokens.SubCardRadius),
        color = TidySurfaceSubtle,
        border = BorderStroke(1.dp, TidyTintBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(TidyCardTranslucent)
                    .border(1.dp, TidyTintBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TidyNavyDeep,
                textAlign = TextAlign.Center
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * High-contrast toggle switch using solid brand Royal Indigo when enabled
 * (or solid Coral for destructive governance toggles) and a crisp neutral resting track.
 */
@Composable
fun TidySwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeTrackColor: Color = TidyPrimaryText
) {
    val haptics = rememberTidyHaptics()
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange?.let { callback ->
            { nextChecked ->
                haptics.tick()
                callback(nextChecked)
            }
        },
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = activeTrackColor,
            checkedBorderColor = activeTrackColor,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = TidySwitchTrackOff,
            uncheckedBorderColor = TidyBorderControl,
            disabledCheckedThumbColor = Color.White,
            disabledCheckedTrackColor = activeTrackColor.copy(alpha = 0.72f),
            disabledCheckedBorderColor = activeTrackColor.copy(alpha = 0.72f),
            disabledUncheckedThumbColor = Color.White.copy(alpha = 0.9f),
            disabledUncheckedTrackColor = TidySwitchTrackOff.copy(alpha = 0.65f),
            disabledUncheckedBorderColor = TidyOutlineSubtle
        ),
        modifier = modifier
    )
}

/**
 * Horizontal shake animation triggered when [trigger] increments (e.g., invalid PIN or blocked form submit).
 * Respects the system reduced-motion setting by turning off physical shake motion.
 */
fun Modifier.tidyShake(
    trigger: Int,
    amplitudeDp: Dp = 8.dp
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    val offsetX = remember { Animatable(0f) }
    LaunchedEffect(trigger, reducedMotion) {
        if (trigger > 0 && !reducedMotion) {
            offsetX.snapTo(0f)
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 360
                    (-1f) at 45
                    1f at 105
                    (-0.75f) at 165
                    0.55f at 225
                    (-0.25f) at 285
                    0f at 360
                }
            )
        }
    }
    this.offset {
        IntOffset((offsetX.value * amplitudeDp.toPx()).roundToInt(), 0)
    }
}

/**
 * Standardized one-tap collapsible header for dense Admin HQ settings cards.
 * Keeps a crisp summary visible when collapsed so parents can scan Settings effortlessly.
 */
@Composable
fun CollapsibleSettingsHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    badge: (@Composable () -> Unit)? = null
) {
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = TidyTokens.MotionStandardMs),
        label = "settings_chevron_rotation"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button
            ) {
                haptics.tick()
                onToggle()
            }
            .semantics {
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            }
            .padding(vertical = 2.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(TidySurfaceSubtle)
                .border(1.dp, TidyTintBorder, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = TidyNavyDeep,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TidyTextSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        badge?.invoke()
        Icon(
            imageVector = Icons.Rounded.ExpandMore,
            contentDescription = if (expanded) "Collapse $title" else "Expand $title",
            tint = TidyTextSecondary,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer { rotationZ = chevronRotation }
        )
    }
}

/**
 * Reusable native bottom sheet confirmation shown when dismissing an editor with unsaved changes.
 */
@Composable
fun UnsavedChangesDiscardDialog(
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    TidyBottomSheet(
        onDismissRequest = onKeepEditing,
        title = "Discard changes?",
        subtitle = "You have unsaved edits. Discard them or keep editing?",
        scrollable = false,
        modifier = Modifier.testTag("unsaved_changes_dialog"),
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    onClick = {
                        haptics.tick()
                        onKeepEditing()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("unsaved_changes_keep_button")
                ) {
                    Text("Keep Editing", fontWeight = FontWeight.SemiBold, color = TidyPrimaryText)
                }
                Button(
                    onClick = {
                        haptics.confirm()
                        onDiscard()
                    },
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusCoralText,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("unsaved_changes_discard_button")
                ) {
                    Text("Discard", fontWeight = FontWeight.Bold)
                }
            }
        }
    ) {}
}

/**
 * Left-aligned, multi-line Age Mode selector chips that display each mode's name
 * with its age range (e.g. "Ages 4–7") stacked cleanly inside the chip without truncation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgeModeSelectorChips(
    selectedMode: ChildAgeMode,
    onSelectMode: (ChildAgeMode) -> Unit,
    chipTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val haptics = rememberTidyHaptics()
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ChildAgeMode.entries.forEach { mode ->
            val selected = selectedMode == mode
            val containerColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else TidySurfaceSubtle,
                animationSpec = tween(durationMillis = 160),
                label = "age_chip_bg_${mode.name}"
            )
            val borderColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else TidyTintBorder,
                animationSpec = tween(durationMillis = 160),
                label = "age_chip_border_${mode.name}"
            )
            val titleColor = if (selected) MaterialTheme.colorScheme.onPrimary else TidyNavyDeep
            val rangeColor = if (selected) {
                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
            } else {
                TidyTextSecondary
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = containerColor,
                border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = {
                            haptics.tick()
                            onSelectMode(mode)
                        }
                    )
                    .testTag("${chipTagPrefix}${mode.name.lowercase()}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = mode.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor
                    )
                    Text(
                        text = mode.agesChipLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = rangeColor
                    )
                }
            }
        }
    }
}

/**
 * Copies plain text using the platform [ClipboardManager] without deprecated Compose wrappers.
 */
fun copyPlainTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

/**
 * Prevents vertical scrolling or overscroll flings inside a modal sheet's scrollable body
 * from bubbling up into [ModalBottomSheet]'s anchored-draggable dismiss gesture.
 */
fun Modifier.blockBottomSheetNestedScroll(): Modifier = composed {
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset = available.copy(x = 0f)

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity
            ): Velocity = available.copy(x = 0f)
        }
    }
    this.nestedScroll(connection)
}



