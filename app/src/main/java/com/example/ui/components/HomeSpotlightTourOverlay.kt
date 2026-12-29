package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.TidyTerms
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyHairline
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidyTextSecondary
import kotlin.math.roundToInt

/**
 * Step descriptor rendered by the shared [SpotlightTourOverlay] across Home and Admin HQ.
 */
data class SpotlightTourStep(
    val key: String,
    val title: String,
    val description: String,
    val cornerRadiusDp: Float = 18f,
    val paddingDp: Float = 6f
)

/**
 * Ordered 3-step interactive spotlight tour shown after setup completes (and on Replay),
 * keeping first impressions concise and focused on what matters right away.
 */
enum class HomeTourStep(
    val title: String,
    val description: String,
    val cornerRadiusDp: Float = 20f,
    val paddingDp: Float = 6f
) {
    BALANCE(
        title = "Your ${TidyTerms.TERM_AVAILABLE_BALANCE}",
        description = "Check pocket money, pending earnings, and payday unlock progress in one calm view.",
        cornerRadiusDp = 20f,
        paddingDp = 6f
    ),
    STANDARDS(
        title = TidyTerms.TERM_DAILY_STANDARDS,
        description = "Tick off your ${TidyTerms.TERM_DAILY_STANDARDS} here to keep streaks going and unlock pocket money.",
        cornerRadiusDp = 20f,
        paddingDp = 6f
    ),
    PROFILE_ADMIN(
        title = "Profile & Admin HQ",
        description = "Tap to switch children or sync a phone. Long-press anytime to open Admin HQ.",
        cornerRadiusDp = 28f,
        paddingDp = 4f
    );

    fun toSpotlightStep(): SpotlightTourStep = SpotlightTourStep(
        key = name,
        title = title,
        description = description,
        cornerRadiusDp = cornerRadiusDp,
        paddingDp = paddingDp
    )
}

/**
 * Ordered 4-step interactive spotlight tour shown inside Admin HQ on initial parent access
 * and on demand via Household Settings or the Admin HQ overflow menu.
 * [tabIdToSelect] drives live tab switching behind the overlay so parents preview each hub.
 */
enum class AdminTourStep(
    val tabIdToSelect: Int?,
    val title: String,
    val description: String,
    val cornerRadiusDp: Float = 16f,
    val paddingDp: Float = 4f
) {
    INBOX(
        tabIdToSelect = 0,
        title = "Inbox",
        description = "Approve finished tasks, handle ${TidyTerms.TERM_REWARDS} requests, and clear family updates in one place.",
        cornerRadiusDp = 16f,
        paddingDp = 4f
    ),
    INSIGHTS(
        tabIdToSelect = 4,
        title = "Insights",
        description = "Review weekly progress, ${TidyTerms.TERM_STANDARDS_HISTORY}, and care highlights across your household.",
        cornerRadiusDp = 16f,
        paddingDp = 4f
    ),
    JOBS(
        tabIdToSelect = 1,
        title = "Jobs",
        description = "Create chores, customise ${TidyTerms.TERM_DAILY_STANDARDS}, and keep routines balanced for every child.",
        cornerRadiusDp = 16f,
        paddingDp = 4f
    ),
    REWARDS(
        tabIdToSelect = 2,
        title = TidyTerms.TERM_REWARDS,
        description = "Manage the family ${TidyTerms.TERM_REWARDS} shop, adjust prices, and add perks as your kids grow.",
        cornerRadiusDp = 16f,
        paddingDp = 4f
    );

    fun toSpotlightStep(): SpotlightTourStep = SpotlightTourStep(
        key = name,
        title = title,
        description = description,
        cornerRadiusDp = cornerRadiusDp,
        paddingDp = paddingDp
    )
}

@Stable
class SpotlightTourAnchorRegistry {
    private val anchors = mutableStateMapOf<String, Rect>()

    fun register(key: String, boundsInRoot: Rect) {
        if (boundsInRoot.width > 1f && boundsInRoot.height > 1f) {
            anchors[key] = boundsInRoot
        }
    }

    fun rectFor(key: String): Rect? = anchors[key]
}

val LocalSpotlightTourAnchorRegistry = staticCompositionLocalOf<SpotlightTourAnchorRegistry?> { null }

/**
 * Records the composable's root bounds under [key] so [SpotlightTourOverlay] can cut out a live spotlight.
 */
fun Modifier.spotlightTourAnchor(key: String): Modifier = composed {
    val registry = LocalSpotlightTourAnchorRegistry.current
    if (registry == null) {
        this
    } else {
        onGloballyPositioned { coords ->
            if (coords.isAttached) {
                registry.register(key, coords.boundsInRoot())
            }
        }
    }
}

@Stable
class HomeTourAnchorRegistry {
    private val anchors = mutableStateMapOf<HomeTourStep, Rect>()

    fun register(step: HomeTourStep, boundsInRoot: Rect) {
        if (boundsInRoot.width > 1f && boundsInRoot.height > 1f) {
            anchors[step] = boundsInRoot
        }
    }

    fun rectFor(step: HomeTourStep): Rect? = anchors[step]
}

val LocalHomeTourAnchorRegistry = staticCompositionLocalOf<HomeTourAnchorRegistry?> { null }

/**
 * Records the composable's root bounds so [HomeSpotlightTourOverlay] can cut out a live spotlight.
 */
fun Modifier.homeTourAnchor(step: HomeTourStep): Modifier = composed {
    val registry = LocalHomeTourAnchorRegistry.current
    if (registry == null) {
        this
    } else {
        onGloballyPositioned { coords ->
            if (coords.isAttached) {
                registry.register(step, coords.boundsInRoot())
            }
        }
    }
}

@Composable
fun HomeSpotlightTourOverlay(
    visible: Boolean,
    currentStepIndex: Int,
    registry: HomeTourAnchorRegistry,
    onStepChange: (Int) -> Unit,
    onSkipAll: () -> Unit,
    onComplete: () -> Unit
) {
    val spotlightSteps = remember { HomeTourStep.entries.map { it.toSpotlightStep() } }
    SpotlightTourOverlay(
        visible = visible,
        steps = spotlightSteps,
        currentStepIndex = currentStepIndex,
        rectProvider = { step ->
            HomeTourStep.entries.firstOrNull { it.name == step.key }?.let { registry.rectFor(it) }
        },
        overlayTestTag = "home_tour_overlay",
        cardTestTag = "home_tour_card",
        stepCounterTestTag = "home_tour_step_counter",
        titleTestTag = "home_tour_title",
        bodyTestTag = "home_tour_body",
        skipTestTag = "home_tour_skip_button",
        backTestTag = "home_tour_back_button",
        nextTestTag = "home_tour_next_button",
        onStepChange = onStepChange,
        onSkipAll = onSkipAll,
        onComplete = onComplete
    )
}

@Composable
fun SpotlightTourOverlay(
    visible: Boolean,
    steps: List<SpotlightTourStep>,
    currentStepIndex: Int,
    rectProvider: (SpotlightTourStep) -> Rect?,
    overlayTestTag: String = "spotlight_tour_overlay",
    cardTestTag: String = "spotlight_tour_card",
    stepCounterTestTag: String = "spotlight_tour_step_counter",
    titleTestTag: String = "spotlight_tour_title",
    bodyTestTag: String = "spotlight_tour_body",
    skipTestTag: String = "spotlight_tour_skip_button",
    backTestTag: String = "spotlight_tour_back_button",
    nextTestTag: String = "spotlight_tour_next_button",
    onStepChange: (Int) -> Unit,
    onSkipAll: () -> Unit,
    onComplete: () -> Unit
) {
    if (steps.isEmpty()) return
    val reducedMotion = rememberReducedMotion()
    val haptics = rememberTidyHaptics()
    val safeIndex = currentStepIndex.coerceIn(0, steps.lastIndex)
    val step = steps[safeIndex]
    val isFirst = safeIndex == 0
    val isLast = safeIndex == steps.lastIndex

    BackHandler(enabled = visible) {
        haptics.tick()
        if (safeIndex > 0) {
            onStepChange(safeIndex - 1)
        } else {
            onSkipAll()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) fadeIn(tween(1)) else fadeIn(tween(220)),
        exit = if (reducedMotion) fadeOut(tween(1)) else fadeOut(tween(180))
    ) {
        val density = LocalDensity.current
        var overlayOriginInRoot by remember { mutableStateOf(Offset.Zero) }
        var cardHeightPx by remember { mutableIntStateOf(0) }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        overlayOriginInRoot = coords.positionInRoot()
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { /* Consume taps so underlying controls stay protected while touring */ }
                }
                .testTag(overlayTestTag)
        ) {
            val isDark = TidyCanvas.luminance() < 0.5f
            val scrimColor = if (isDark) Color(0xFF07080C).copy(alpha = 0.68f) else Color(0xFF0E0F14).copy(alpha = 0.50f)
            val haloColor = TidyPrimaryText.copy(alpha = if (isDark) 0.30f else 0.24f)
            val ringColor = if (isDark) TidyPrimaryText.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.92f)
            val containerWidthPx = with(density) { maxWidth.toPx() }
            val containerHeightPx = with(density) { maxHeight.toPx() }
            val horizontalMarginPx = with(density) { 16.dp.toPx() }
            val gapPx = with(density) { 14.dp.toPx() }
            val safeTopPx = with(density) { 40.dp.toPx() }
            val safeBottomPx = with(density) { 28.dp.toPx() }
            val cutoutPadPx = with(density) { step.paddingDp.dp.toPx() }
            val cutoutRadiusPx = with(density) { step.cornerRadiusDp.dp.toPx() }
            val haloStrokePx = with(density) { 6.dp.toPx() }
            val ringStrokePx = with(density) { 2.dp.toPx() }

            val rawAnchor = rectProvider(step)
            val localAnchor = rawAnchor?.let { rect ->
                val translated = rect.translate(-overlayOriginInRoot.x, -overlayOriginInRoot.y)
                val clampedLeft = (translated.left - cutoutPadPx).coerceIn(0f, containerWidthPx)
                val clampedTop = (translated.top - cutoutPadPx).coerceIn(0f, containerHeightPx)
                val clampedRight = (translated.right + cutoutPadPx).coerceIn(clampedLeft, containerWidthPx)
                val clampedBottom = (translated.bottom + cutoutPadPx).coerceIn(clampedTop, containerHeightPx)
                if (clampedRight - clampedLeft > 8f && clampedBottom - clampedTop > 8f) {
                    Rect(clampedLeft, clampedTop, clampedRight, clampedBottom)
                } else {
                    null
                }
            }

            val animLeft by animateFloatAsState(
                targetValue = localAnchor?.left ?: (containerWidthPx / 2f),
                animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.85f, stiffness = 420f),
                label = "spotlight_left"
            )
            val animTop by animateFloatAsState(
                targetValue = localAnchor?.top ?: (containerHeightPx / 2f),
                animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.85f, stiffness = 420f),
                label = "spotlight_top"
            )
            val animWidth by animateFloatAsState(
                targetValue = localAnchor?.width ?: 0f,
                animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.85f, stiffness = 420f),
                label = "spotlight_width"
            )
            val animHeight by animateFloatAsState(
                targetValue = localAnchor?.height ?: 0f,
                animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.85f, stiffness = 420f),
                label = "spotlight_height"
            )
            val animCornerDp by animateDpAsState(
                targetValue = step.cornerRadiusDp.dp,
                animationSpec = if (reducedMotion) tween(0) else tween(200),
                label = "spotlight_corner"
            )

            // Scrim with crisp Porter-Duff cutout so the live UI shines through
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            ) {
                drawRect(color = scrimColor)
                if (localAnchor != null && animWidth > 4f && animHeight > 4f) {
                    val cornerPx = if (reducedMotion) cutoutRadiusPx else with(density) { animCornerDp.toPx() }
                    drawRoundRect(
                        color = Color.Transparent,
                        topLeft = Offset(animLeft, animTop),
                        size = Size(animWidth, animHeight),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        blendMode = BlendMode.Clear
                    )
                    drawRoundRect(
                        color = haloColor,
                        topLeft = Offset(animLeft - ringStrokePx, animTop - ringStrokePx),
                        size = Size(animWidth + ringStrokePx * 2f, animHeight + ringStrokePx * 2f),
                        cornerRadius = CornerRadius(cornerPx + ringStrokePx, cornerPx + ringStrokePx),
                        style = Stroke(width = haloStrokePx)
                    )
                    drawRoundRect(
                        color = ringColor,
                        topLeft = Offset(animLeft, animTop),
                        size = Size(animWidth, animHeight),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(width = ringStrokePx)
                    )
                }
            }

            // Compute non-overlapping tooltip card Y position relative to spotlight cutout
            val effectiveCardHeight = if (cardHeightPx > 0) cardHeightPx.toFloat() else with(density) { 210.dp.toPx() }
            val desiredTopY = if (localAnchor == null) {
                ((containerHeightPx - effectiveCardHeight) / 2f)
                    .coerceIn(safeTopPx, (containerHeightPx - effectiveCardHeight - safeBottomPx).coerceAtLeast(safeTopPx))
            } else {
                val spaceBelow = containerHeightPx - localAnchor.bottom - safeBottomPx
                val spaceAbove = localAnchor.top - safeTopPx
                val preferBelow = when {
                    spaceBelow >= effectiveCardHeight + gapPx -> true
                    spaceAbove >= effectiveCardHeight + gapPx -> false
                    else -> spaceBelow >= spaceAbove
                }
                val rawY = if (preferBelow) {
                    localAnchor.bottom + gapPx
                } else {
                    localAnchor.top - effectiveCardHeight - gapPx
                }
                rawY.coerceIn(
                    safeTopPx,
                    (containerHeightPx - effectiveCardHeight - safeBottomPx).coerceAtLeast(safeTopPx)
                )
            }

            val cardWidthMaxDp = 420.dp
            val useHorizontalCenter = containerWidthPx > with(density) { (cardWidthMaxDp + 32.dp).toPx() }
            val targetOffsetX = if (useHorizontalCenter) {
                val maxW = with(density) { cardWidthMaxDp.toPx() }
                ((containerWidthPx - maxW) / 2f).roundToInt()
            } else {
                horizontalMarginPx.roundToInt()
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = TidyCardWhite,
                border = if (isDark) BorderStroke(0.5.dp, TidyHairline) else null,
                shadowElevation = if (isDark) 0.dp else 6.dp,
                modifier = Modifier
                    .offset { IntOffset(x = targetOffsetX, y = desiredTopY.roundToInt()) }
                    .then(
                        if (useHorizontalCenter) Modifier.widthIn(max = cardWidthMaxDp)
                        else Modifier.fillMaxWidth().padding(end = 32.dp)
                    )
                    .onSizeChanged { cardHeightPx = it.height }
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .testTag(cardTestTag)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header: Quiet step counter + prominent Skip all action
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${safeIndex + 1} of ${steps.size}",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            color = TidyPrimaryText,
                            modifier = Modifier.testTag(stepCounterTestTag)
                        )

                        TextButton(
                            onClick = {
                                haptics.tick()
                                onSkipAll()
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(skipTestTag)
                        ) {
                            Text(
                                text = "Skip all",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyTextSecondary
                            )
                        }
                    }

                    // Body copy with crisp optical crossfade between steps
                    AnimatedContent(
                        targetState = step,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(tween(1)) togetherWith fadeOut(tween(1))
                            } else {
                                (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 8 }) togetherWith
                                    (fadeOut(tween(110)) + slideOutVertically(tween(110)) { -it / 10 })
                            }
                        },
                        label = "spotlight_copy_transition"
                    ) { activeStep ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = activeStep.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep,
                                modifier = Modifier
                                    .semantics { heading() }
                                    .testTag(titleTestTag)
                            )
                            Text(
                                text = activeStep.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TidyTextSecondary,
                                modifier = Modifier.testTag(bodyTestTag)
                            )
                        }
                    }

                    // Animated step indicator dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        steps.indices.forEach { idx ->
                            val isActive = idx == safeIndex
                            val dotWidth by animateDpAsState(
                                targetValue = if (isActive) 22.dp else 6.dp,
                                animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.8f, stiffness = 460f),
                                label = "spotlight_dot_width"
                            )
                            Box(
                                modifier = Modifier
                                    .height(6.dp)
                                    .width(dotWidth)
                                    .clip(CircleShape)
                                    .background(
                                        if (isActive) TidyPrimaryText
                                        else TidyOutlineSubtle
                                    )
                            )
                        }
                    }

                    // Navigation buttons (Back + Next / Got it), >= 48dp touch targets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isFirst) {
                            OutlinedButton(
                                onClick = {
                                    haptics.tick()
                                    onStepChange((safeIndex - 1).coerceAtLeast(0))
                                },
                                shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                                border = BorderStroke(1.dp, TidyHairline),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag(backTestTag)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    tint = TidyNavyDeep,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Back",
                                    color = TidyNavyDeep,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }

                        Button(
                            onClick = {
                                haptics.confirm()
                                if (isLast) {
                                    onComplete()
                                } else {
                                    onStepChange((safeIndex + 1).coerceAtMost(steps.lastIndex))
                                }
                            },
                            shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag(nextTestTag)
                        ) {
                            Text(
                                text = if (isLast) "Got it" else "Next",
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = if (isLast) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
