package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ChildAgeMode
import com.example.data.ChoreTemplate
import com.example.data.OnboardingChildDraft
import com.example.data.PayoutSchedule
import com.example.data.RewardTemplate
import com.example.data.StandardPeriod
import com.example.data.StarterStandardTemplate
import com.example.data.StarterTemplatePacksCatalog
import com.example.data.TidyPayEconomics
import com.example.data.formatCurrencyPence
import com.example.ui.components.BiometricAuthHelper
import com.example.ui.components.ChildAvatarCircle
import com.example.ui.components.ChildAvatarPhotoSection
import com.example.ui.components.LocalChildAvatarContext
import com.example.ui.components.StatusPill
import com.example.ui.components.TidySwitch
import com.example.ui.components.TidyTextField
import com.example.ui.components.TidyTokens
import com.example.ui.components.parseAvatarColor
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.components.tidyHorizontalEdgeFade
import com.example.ui.components.tidyShake
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyAvatarSwatches
import com.example.ui.theme.TidyBlueLight
import com.example.ui.theme.TidyBorderControl
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardTranslucent
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldBright
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOnbCardBottom
import com.example.ui.theme.TidyOnbCardTop
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPillNeutral
import com.example.ui.theme.TidyStreakOrange
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import com.example.ui.theme.TidyTrackNeutral
import kotlinx.coroutines.delay
import kotlin.math.roundToLong
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidyOrangeText

private val CURRENCY_OPTIONS = listOf("£" to "£ GBP", "$" to "$ USD", "€" to "€ EUR")
private val STEP_SHORT_LABELS = listOf("Household", "Children", com.example.TidyTerms.TERM_STANDARDS)
private val STEP_TITLES = listOf(
    "Household & Rules",
    "Add Your Children",
    "Starter ${com.example.TidyTerms.TERM_DAILY_STANDARDS}"
)
private val STEP_SUBTITLES = listOf(
    "Set family name, Parent PIN, and unlock rules.",
    "Create a profile and badge colour for each child.",
    "Pick ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} to start, or begin clean."
)
private val STEP_ICON_RES = listOf(
    R.drawable.ic_onb_household,
    R.drawable.ic_onb_child,
    R.drawable.ic_onb_habits
)

// Harmonized Onboarding Surface Tokens derived from the unified TidyPay palette
private val OnbBackdropTop: Color
    @Composable @ReadOnlyComposable get() = TidyBlueLight
private val OnbBackdropMid: Color
    @Composable @ReadOnlyComposable get() = TidyCanvas
private val OnbBackdropBottom: Color
    @Composable @ReadOnlyComposable get() = TidySurfaceSubtle
private val OnbCardBorder: Color
    @Composable @ReadOnlyComposable get() = TidyOutlineSubtle
private val OnbTileSurface: Color
    @Composable @ReadOnlyComposable get() = TidySurfaceSubtle
private val OnbTileBorder: Color
    @Composable @ReadOnlyComposable get() = TidyOutlineSubtle
private val OnbCardSheenBottom: Color
    @Composable @ReadOnlyComposable get() = TidyCardWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    onLinkChildDevice: (() -> Unit)? = null,
    onLockedDeviceChildChanged: ((String?) -> Unit)? = null,
    onCompleteOnboarding: (
        familyName: String,
        parentPin: String,
        currencySymbol: String,
        payoutSchedule: PayoutSchedule,
        weeklyBudgetPence: Long,
        standardsUnlockDays: Long,
        pointsPerPound: Long,
        children: List<OnboardingChildDraft>,
        starterStandards: List<StarterStandardTemplate>,
        biometricUnlockEnabled: Boolean,
        starterChores: List<ChoreTemplate>,
        starterRewards: List<RewardTemplate>
    ) -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    val biometricAvailable = remember(context) { BiometricAuthHelper.canUseBiometric(context) }

    var showWelcome by remember { mutableStateOf(true) }
    var currentStep by remember { mutableIntStateOf(0) } // 0 = Household, 1 = Children, 2 = Starter Standards & Packs

    var familyName by remember { mutableStateOf("") }
    var familyNameTouched by remember { mutableStateOf(false) }
    var parentPin by remember { mutableStateOf("") }
    var pinTouched by remember { mutableStateOf(false) }
    var pinShakeTrigger by remember { mutableIntStateOf(0) }
    var biometricUnlockEnabled by remember { mutableStateOf(false) }
    var currencySymbol by remember { mutableStateOf("£") }
    var payoutSchedule by remember { mutableStateOf(PayoutSchedule.WEEKLY_FRIDAY) }
    var weeklyCapText by remember { mutableStateOf("20.00") }
    var standardsUnlockDays by remember { mutableIntStateOf(5) }

    // Draft child form (zero pre-filled hardcoded names, no fixed £10 base goal)
    val avatarContext = LocalChildAvatarContext.current
    var childNameInput by remember { mutableStateOf("") }
    var childColorHex by remember { mutableStateOf(TidyAvatarSwatches.first()) }
    var childSavingsGoalName by remember { mutableStateOf("") }
    var childSavingsTargetText by remember { mutableStateOf("20.00") }
    var childAgeMode by remember { mutableStateOf(ChildAgeMode.EARNER) }
    var childPendingPhotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var childPendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var childError by remember { mutableStateOf<String?>(null) }
    var childShakeTrigger by remember { mutableIntStateOf(0) }

    val draftChildPreviewBitmap by produceState<Bitmap?>(
        initialValue = childPendingPhotoBitmap,
        key1 = childPendingPhotoBitmap,
        key2 = childPendingPhotoUri,
        key3 = avatarContext.proofStore
    ) {
        value = when {
            childPendingPhotoBitmap != null -> childPendingPhotoBitmap
            childPendingPhotoUri != null -> avatarContext.proofStore?.decodePreviewBitmapFromUri(childPendingPhotoUri!!)
            else -> null
        }
    }

    val addedChildren = remember { mutableStateListOf<OnboardingChildDraft>() }
    var lockedDeviceChildName by remember { mutableStateOf<String?>(null) }
    val selectedStarterIds = remember { mutableStateListOf<String>() }

    // Optional Step 3 starter packs (off by default to preserve clean-slate option)
    var includeChorePack by remember { mutableStateOf(false) }
    var selectedChorePackId by remember { mutableStateOf("") }
    var includeRewardPack by remember { mutableStateOf(false) }
    var selectedRewardPackId by remember { mutableStateOf(StarterTemplatePacksCatalog.REWARD_PACKS.first().id) }

    val distinctChildAgeModes = remember(addedChildren.toList()) {
        addedChildren.map { it.ageMode }.distinct()
    }
    var matchChoresByAgeGroup by remember(distinctChildAgeModes) {
        mutableStateOf(distinctChildAgeModes.size > 1)
    }
    val ageMatchedChorePacks = remember(distinctChildAgeModes) {
        distinctChildAgeModes.map { mode ->
            mode to StarterTemplatePacksCatalog.chorePackForAgeMode(mode)
        }
    }
    val recommendedChorePack = remember(addedChildren.toList()) {
        StarterTemplatePacksCatalog.recommendedChorePackFor(addedChildren.map { it.ageMode })
    }
    val activeChorePack = remember(selectedChorePackId, recommendedChorePack) {
        StarterTemplatePacksCatalog.CHORE_PACKS.firstOrNull { it.id == selectedChorePackId }
            ?: recommendedChorePack
    }
    val activeRewardPack = remember(selectedRewardPackId) {
        StarterTemplatePacksCatalog.REWARD_PACKS.firstOrNull { it.id == selectedRewardPackId }
            ?: StarterTemplatePacksCatalog.REWARD_PACKS.first()
    }

    val pinValid = parentPin.length in 4..6 && parentPin.all { it.isDigit() }
    val parsedWeeklyCap = weeklyCapText.toDoubleOrNull()
    val weeklyCapInvalid = weeklyCapText.isNotBlank() && (parsedWeeklyCap == null || parsedWeeklyCap < 1.0)
    val parsedChildTarget = childSavingsTargetText.toDoubleOrNull()
    val childTargetInvalid = childSavingsTargetText.isNotBlank() && (parsedChildTarget == null || parsedChildTarget < 5.0)
    val weeklyCapPence = ((parsedWeeklyCap ?: 20.0) * 100.0).roundToLong().coerceAtLeast(100L)
    val step0Valid = familyName.trim().isNotEmpty() && pinValid && !weeklyCapInvalid
    val step1Valid = addedChildren.isNotEmpty()
    val canFinish = step0Valid && step1Valid

    BackHandler(enabled = !showWelcome) {
        haptics.tick()
        if (currentStep > 0) {
            currentStep -= 1
        } else {
            showWelcome = true
        }
    }

    AnimatedContent(
        targetState = showWelcome,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
                val enteringSetup = !targetState
                (slideInHorizontally(animationSpec = tween(280)) { if (enteringSetup) it / 3 else -it / 3 } + fadeIn(tween(240))) togetherWith
                    (slideOutHorizontally(animationSpec = tween(220)) { if (enteringSetup) -it / 3 else it / 3 } + fadeOut(tween(180)))
            }
        },
        label = "welcome_to_setup_transition"
    ) { isWelcome ->
        if (isWelcome) {
            EditorialWelcomeStep(
                onGetStarted = {
                    showWelcome = false
                    currentStep = 0
                },
                onLinkChildDevice = onLinkChildDevice
            )
        } else {
            // Crisp flat canvas backdrop (zero decorative gradients)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TidyCanvas)
            ) {
                // Single-Source Stepper Header (Back + Step Title + Tabular Step Count + Single Linear Progress Hairline)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 620.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        haptics.tick()
                                        if (currentStep > 0) currentStep -= 1 else showWelcome = true
                                    },
                                    modifier = Modifier.testTag("onboarding_header_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = TidyNavyDeep
                                    )
                                }
                                Text(
                                    text = STEP_TITLES[currentStep],
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TidyNavyDeep,
                                    maxLines = 2,
                                    modifier = Modifier
                                        .weight(1f)
                                        .semantics { heading() }
                                        .testTag("onboarding_step_title")
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Step ${currentStep + 1} of 3",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = TidyPrimaryText,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = STEP_SUBTITLES[currentStep],
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary,
                                maxLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp)
                                    .testTag("onboarding_step_subtitle")
                            )
                        }

                        val progressFraction by animateFloatAsState(
                            targetValue = (currentStep + 1) / 3f,
                            animationSpec = if (reducedMotion) snap() else tween(durationMillis = TidyTokens.MotionStandardMs),
                            label = "onboarding_step_progress_bar"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 8.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(TidyTrackNeutral)
                                .testTag("onboarding_progress_bar")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(TidyPrimaryText)
                            )
                        }
                    }
                }

                // Focused Step Scrollable Content Area (clipped cleanly below header banner)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    AnimatedContent(
                        targetState = currentStep,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                val forward = targetState > initialState
                                (slideInHorizontally(animationSpec = tween(260)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(220))) togetherWith
                                    (slideOutHorizontally(animationSpec = tween(200)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(160)))
                            }
                        },
                        label = "onboarding_step_transition"
                    ) { step ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 620.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)
                                .testTag("onboarding_step_$step"),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            when (step) {
                                // ==================== STEP 1: HOUSEHOLD & RULES ====================
                                0 -> {
                                    OnboardingElevatedCard {
                                        OnboardingVectorSectionHeader(
                                            iconRes = R.drawable.ic_onb_household,
                                            iconBg = StatusPurpleContainer,
                                            iconBorder = TidyPrimaryText.copy(alpha = 0.18f),
                                            title = "Family Details",
                                            subtitle = "Personalizes your household dashboard"
                                        )

                                        TidyTextField(
                                            value = familyName,
                                            onValueChange = {
                                                familyName = it
                                                if (!familyNameTouched && it.isNotEmpty()) familyNameTouched = true
                                            },
                                            label = "Family Name",
                                            placeholder = "e.g., The Taylor Family",
                                            isError = familyNameTouched && familyName.trim().isEmpty(),
                                            supportingText = if (familyNameTouched && familyName.trim().isEmpty()) {
                                                { Text("Enter your family name to continue", color = StatusCoralText) }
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
                                                .testTag("onboarding_family_name_input")
                                        )

                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            TidyTextField(
                                                value = parentPin,
                                                onValueChange = { v ->
                                                    if (v.length <= 6 && v.all { it.isDigit() }) {
                                                        parentPin = v
                                                        if (!pinTouched && v.isNotEmpty()) pinTouched = true
                                                    }
                                                },
                                                label = "Parent PIN",
                                                placeholder = "4–6 digits",
                                                leadingIcon = {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.ic_onb_pin_lock),
                                                        contentDescription = null,
                                                        tint = Color.Unspecified,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                },
                                                isError = !pinValid,
                                                supportingText = {
                                                    Text(
                                                        text = if (pinValid) "Locks Admin HQ" else "Enter 4–6 digits",
                                                        fontWeight = FontWeight.Medium,
                                                        color = if (pinValid) TidyTextSecondary else StatusCoralText
                                                    )
                                                },
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = KeyboardType.NumberPassword,
                                                    imeAction = ImeAction.Next
                                                ),
                                                keyboardActions = KeyboardActions(
                                                    onNext = {
                                                        if (!pinValid) {
                                                            pinTouched = true
                                                            pinShakeTrigger++
                                                            haptics.error()
                                                        }
                                                        focusManager.moveFocus(FocusDirection.Right)
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .tidyShake(if (!pinValid) pinShakeTrigger else 0)
                                                    .testTag("onboarding_pin_input")
                                            )

                                            TidyTextField(
                                                value = weeklyCapText,
                                                onValueChange = { weeklyCapText = it },
                                                label = "Weekly Cap",
                                                prefix = currencySymbol,
                                                placeholder = "20.00",
                                                isError = weeklyCapInvalid,
                                                supportingText = {
                                                    Text(
                                                        text = if (weeklyCapInvalid) "Min ${currencySymbol}1.00" else "Max earned/week",
                                                        fontWeight = FontWeight.Medium,
                                                        color = if (weeklyCapInvalid) StatusCoralText else TidyTextSecondary
                                                    )
                                                },
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = KeyboardType.Decimal,
                                                    imeAction = ImeAction.Done
                                                ),
                                                keyboardActions = KeyboardActions(
                                                    onDone = {
                                                        focusManager.clearFocus()
                                                        if (!pinValid) {
                                                            pinShakeTrigger++
                                                            haptics.error()
                                                        }
                                                    }
                                                ),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        // Optional Biometric Unlock toggle right under Parent PIN
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (biometricUnlockEnabled && biometricAvailable) {
                                                TidyPrimaryText.copy(alpha = 0.06f)
                                            } else {
                                                OnbTileSurface
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (biometricUnlockEnabled && biometricAvailable) {
                                                    TidyPrimaryText.copy(alpha = 0.25f)
                                                } else {
                                                    OnbTileBorder
                                                }
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("onboarding_biometric_card")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(
                                                                if (biometricAvailable) StatusPurpleContainer else TidyPillNeutral
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Fingerprint,
                                                            contentDescription = null,
                                                            tint = if (biometricAvailable) TidyPrimaryText else TidyTextMuted,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                    Column {
                                                        Text(
                                                            text = "Unlock with Biometrics",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (biometricAvailable) TidyNavyDeep else TidyTextSecondary
                                                        )
                                                        Text(
                                                            text = if (biometricAvailable) {
                                                                "Opens fingerprint or face scanner for Admin HQ. Skip on shared tablets."
                                                            } else {
                                                                "Set up fingerprint or face in device settings to enable later"
                                                            },
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = TidyTextSecondary
                                                        )
                                                    }
                                                }
                                                TidySwitch(
                                                    checked = biometricUnlockEnabled && biometricAvailable,
                                                    onCheckedChange = { biometricUnlockEnabled = it },
                                                    enabled = biometricAvailable,
                                                    modifier = Modifier.testTag("onboarding_biometric_switch")
                                                )
                                            }
                                        }

                                        if (biometricUnlockEnabled) {
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = StatusAmberContainer,
                                                border = BorderStroke(1.dp, StatusAmberText.copy(alpha = 0.28f)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("onboarding_biometric_shared_warning")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.WarningAmber,
                                                        contentDescription = "Shared tablet security warning",
                                                        tint = StatusAmberText,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = "Shared device notice: any fingerprint or face saved in Android Settings can unlock Admin HQ. Use PIN-only on a shared family tablet.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Medium,
                                                        color = StatusAmberText
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    OnboardingElevatedCard {
                                        OnboardingVectorSectionHeader(
                                            iconRes = R.drawable.ic_onb_cadence,
                                            iconBg = TidyEmeraldContainer,
                                            iconBorder = TidyEmerald.copy(alpha = 0.22f),
                                            title = "Currency & Payout Cadence",
                                            subtitle = "Choose how and when pocket money settles"
                                        )

                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(
                                                text = "Currency",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = TidyNavyDeep
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                CURRENCY_OPTIONS.forEach { (sym, label) ->
                                                    val selected = currencySymbol == sym
                                                    val tileElevation by animateDpAsState(
                                                        targetValue = if (selected) 4.dp else 0.dp,
                                                        label = "currency_elev_$sym"
                                                    )
                                                    val tileBorderColor by animateColorAsState(
                                                        targetValue = if (selected) MaterialTheme.colorScheme.primary else OnbTileBorder,
                                                        label = "currency_border_$sym"
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(16.dp),
                                                        color = if (selected) MaterialTheme.colorScheme.primary else OnbTileSurface,
                                                        shadowElevation = tileElevation,
                                                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, tileBorderColor),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .minimumInteractiveComponentSize()
                                                            .clip(RoundedCornerShape(16.dp))
                                                            .clickable { currencySymbol = sym }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(vertical = 13.dp),
                                                            horizontalArrangement = Arrangement.Center,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            if (selected) {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.Check,
                                                                    contentDescription = null,
                                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                                Spacer(modifier = Modifier.width(5.dp))
                                                            }
                                                            Text(
                                                                text = label,
                                                                style = MaterialTheme.typography.labelLarge,
                                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else TidyTextPrimary
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(
                                                text = "Daily Standards Unlock Rule",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = TidyNavyDeep
                                            )
                                            Text(
                                                text = "Earnings unlock after completing Daily Standards on $standardsUnlockDays of 7 days.",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                color = TidyTextSecondary
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                listOf(3, 4, 5, 6, 7).forEach { days ->
                                                    val selected = standardsUnlockDays == days
                                                    Surface(
                                                        shape = RoundedCornerShape(16.dp),
                                                        color = if (selected) MaterialTheme.colorScheme.primary else OnbTileSurface,
                                                        shadowElevation = if (selected) 3.dp else 0.dp,
                                                        border = BorderStroke(
                                                            if (selected) 1.5.dp else 1.dp,
                                                            if (selected) MaterialTheme.colorScheme.primary else OnbTileBorder
                                                        ),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .minimumInteractiveComponentSize()
                                                            .clip(RoundedCornerShape(16.dp))
                                                            .clickable { standardsUnlockDays = days }
                                                            .testTag("onboarding_unlock_days_$days")
                                                    ) {
                                                        Box(
                                                            modifier = Modifier.padding(vertical = 11.dp),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = "${days}d",
                                                                style = MaterialTheme.typography.labelLarge,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else TidyTextPrimary
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(
                                                text = "Payout Schedule",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = TidyNavyDeep
                                            )
                                            PayoutScheduleGrid(
                                                selected = payoutSchedule,
                                                onSelect = { payoutSchedule = it }
                                            )
                                        }
                                    }

                                    // Tactile Privacy Assurance Card with Two-Tone Shield Vector
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = TidyEmeraldContainer,
                                        border = BorderStroke(1.dp, TidyEmerald.copy(alpha = 0.25f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(TidyCardWhite)
                                                    .border(1.dp, TidyEmerald.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.ic_onb_shield),
                                                    contentDescription = null,
                                                    tint = Color.Unspecified,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "100% Private & On-Device",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TidyEmeraldOnContainer
                                                )
                                                Text(
                                                    text = "Your family ledger stays right on this phone — no accounts or cloud fees.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TidyEmeraldOnContainer.copy(alpha = 0.82f)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                }

                                // ==================== STEP 2: CHILD PROFILES ====================
                                1 -> {
                                    // Family Roster Card (either added profiles or guided empty state)
                                    OnboardingElevatedCard {
                                        OnboardingVectorSectionHeader(
                                            iconRes = R.drawable.ic_onb_roster,
                                            iconBg = if (addedChildren.isNotEmpty()) TidyEmeraldContainer else StatusPurpleContainer,
                                            iconBorder = if (addedChildren.isNotEmpty()) TidyEmerald.copy(alpha = 0.22f) else TidyPrimaryText.copy(alpha = 0.18f),
                                            title = "Family Roster",
                                            subtitle = if (addedChildren.isEmpty()) {
                                                "Add at least one child below to continue"
                                            } else {
                                                "Each child gets their own ledger & streak"
                                            },
                                            trailing = {
                                                StatusPill(
                                                    label = if (addedChildren.isEmpty()) "0 Added" else "${addedChildren.size} Ready",
                                                    containerColor = if (addedChildren.isEmpty()) StatusAmberContainer else TidyEmeraldContainer,
                                                    contentColor = if (addedChildren.isEmpty()) StatusAmberText else TidyEmeraldOnContainer
                                                )
                                            }
                                        )

                                        if (addedChildren.isNotEmpty()) {
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                addedChildren.forEachIndexed { idx, draft ->
                                                    Surface(
                                                        shape = RoundedCornerShape(16.dp),
                                                        color = OnbTileSurface,
                                                        border = BorderStroke(1.dp, OnbTileBorder),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            if (draft.pendingPhotoBitmap != null) {
                                                                Image(
                                                                    bitmap = draft.pendingPhotoBitmap.asImageBitmap(),
                                                                    contentDescription = "${draft.name} profile photo",
                                                                    contentScale = ContentScale.Crop,
                                                                    modifier = Modifier
                                                                        .size(44.dp)
                                                                        .clip(CircleShape)
                                                                        .border(1.dp, TidyTintBorder, CircleShape)
                                                                )
                                                            } else {
                                                                ChildAvatarCircle(
                                                                    initial = draft.name.first().uppercase(),
                                                                    colorHex = draft.avatarColorHex,
                                                                    size = 44.dp
                                                                )
                                                            }
                                                            Spacer(modifier = Modifier.width(12.dp))
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = draft.name,
                                                                    style = MaterialTheme.typography.titleSmall,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = TidyNavyDeep
                                                                )
                                                                Spacer(modifier = Modifier.height(3.dp))
                                                                FlowRow(
                                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                                ) {
                                                                    MiniMetaTag(
                                                                        text = "${draft.ageMode.shortLabel} (${draft.ageMode.ageRange})",
                                                                        bg = StatusPurpleContainer,
                                                                        fg = StatusPurpleText
                                                                    )
                                                                    MiniMetaTag(
                                                                        text = "Unlocks at $standardsUnlockDays/7 days",
                                                                        bg = TidyCardWhite,
                                                                        fg = TidyTextSecondary
                                                                    )
                                                                    if (draft.savingsGoalName.isNotBlank()) {
                                                                        MiniMetaTag(
                                                                            text = "${draft.savingsGoalName} (${formatCurrencyPence(draft.savingsGoalTargetPence, currencySymbol)})",
                                                                            bg = TidyEmeraldContainer,
                                                                            fg = TidyEmeraldOnContainer
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                            Surface(
                                                                shape = CircleShape,
                                                                color = StatusCoralContainer.copy(alpha = 0.7f)
                                                            ) {
                                                                IconButton(onClick = {
                                                                    val removed = addedChildren.removeAt(idx)
                                                                    if (lockedDeviceChildName.equals(removed.name, ignoreCase = true)) {
                                                                        lockedDeviceChildName = null
                                                                        onLockedDeviceChildChanged?.invoke(null)
                                                                    }
                                                                }) {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.Close,
                                                                        contentDescription = "Remove ${draft.name}",
                                                                        tint = StatusCoralText,
                                                                        modifier = Modifier.size(18.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Create Child Profile Card
                                    OnboardingElevatedCard {
                                        OnboardingVectorSectionHeader(
                                            iconRes = R.drawable.ic_onb_child,
                                            iconBg = StatusPurpleContainer,
                                            iconBorder = TidyPrimaryText.copy(alpha = 0.18f),
                                            title = if (addedChildren.isEmpty()) "Create First Child Profile" else "Add Another Child",
                                            subtitle = "Payouts come from completed chores, unlocked via Daily Standards"
                                        )

                                        // Profile Photo Picker (Camera / Zero-Permission Gallery) + Live Preview
                                        val previewName = childNameInput.trim().ifEmpty { "Child" }
                                        ChildAvatarPhotoSection(
                                            childId = null,
                                            childName = previewName,
                                            initial = previewName.first().uppercase(),
                                            colorHex = childColorHex,
                                            previewBitmap = draftChildPreviewBitmap,
                                            onBitmapCaptured = { bmp ->
                                                childPendingPhotoBitmap = bmp
                                                childPendingPhotoUri = null
                                            },
                                            onUriSelected = { uri ->
                                                childPendingPhotoUri = uri
                                                childPendingPhotoBitmap = null
                                            },
                                            onPhotoRemoved = {
                                                childPendingPhotoBitmap = null
                                                childPendingPhotoUri = null
                                            }
                                        )

                                        TidyTextField(
                                            value = childNameInput,
                                            onValueChange = {
                                                childNameInput = it
                                                childError = null
                                            },
                                            label = "Child's Name",
                                            placeholder = "Enter first name",
                                            keyboardOptions = KeyboardOptions(
                                                capitalization = KeyboardCapitalization.Words,
                                                imeAction = ImeAction.Next
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                            ),
                                            isError = childError != null,
                                            supportingText = childError?.let { err -> { Text(err, color = StatusCoralText) } },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .tidyShake(if (childError != null) childShakeTrigger else 0)
                                                .testTag("onboarding_child_name_input")
                                        )

                                        // Stacked full-width Savings Goal & Goal Target inputs for crisp alignment across all font scales
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            TidyTextField(
                                                value = childSavingsGoalName,
                                                onValueChange = { childSavingsGoalName = it },
                                                label = "Savings Goal (Optional)",
                                                placeholder = "e.g., New Bike, Headphones",
                                                keyboardOptions = KeyboardOptions(
                                                    capitalization = KeyboardCapitalization.Words,
                                                    imeAction = ImeAction.Next
                                                ),
                                                keyboardActions = KeyboardActions(
                                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("onboarding_savings_goal_input")
                                            )
                                            TidyTextField(
                                                value = childSavingsTargetText,
                                                onValueChange = { childSavingsTargetText = it },
                                                label = "Goal Target",
                                                prefix = currencySymbol,
                                                placeholder = "20.00",
                                                isError = childTargetInvalid,
                                                supportingText = if (childTargetInvalid) {
                                                    { Text("Minimum target is ${currencySymbol}5.00", color = StatusCoralText) }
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
                                                    .testTag("onboarding_goal_target_input")
                                            )
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(
                                                text = "Experience Mode (Age Group)",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = TidyNavyDeep
                                            )
                                            Text(
                                                text = "Adapts language, visual simplicity, and money telemetry for this child.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TidyTextSecondary
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                ChildAgeMode.entries.forEach { mode ->
                                                    val selected = childAgeMode == mode
                                                    Surface(
                                                        shape = RoundedCornerShape(16.dp),
                                                        color = if (selected) MaterialTheme.colorScheme.primary else OnbTileSurface,
                                                        shadowElevation = if (selected) 3.dp else 0.dp,
                                                        border = BorderStroke(
                                                            if (selected) 1.5.dp else 1.dp,
                                                            if (selected) MaterialTheme.colorScheme.primary else OnbTileBorder
                                                        ),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .minimumInteractiveComponentSize()
                                                            .clip(RoundedCornerShape(16.dp))
                                                            .clickable { childAgeMode = mode }
                                                            .testTag("onboarding_age_mode_${mode.name}")
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                                        ) {
                                                            Text(
                                                                text = mode.shortLabel,
                                                                style = MaterialTheme.typography.labelLarge,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else TidyNavyDeep,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = mode.ageRange,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else TidyTextSecondary,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(
                                                text = "Avatar Colour",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = TidyNavyDeep
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = OnbTileSurface,
                                                border = BorderStroke(1.dp, OnbTileBorder),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                FlowRow(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    TidyAvatarSwatches.forEach { hex ->
                                                        val selected = childColorHex == hex
                                                        val swatchColor = parseAvatarColor(hex)
                                                        Box(
                                                            modifier = Modifier
                                                                .minimumInteractiveComponentSize()
                                                                .size(42.dp)
                                                                .clip(CircleShape)
                                                                .then(
                                                                    if (selected) {
                                                                        Modifier
                                                                            .background(TidyCardWhite)
                                                                            .border(2.2.dp, swatchColor, CircleShape)
                                                                    } else {
                                                                        Modifier
                                                                    }
                                                                )
                                                                .clickable { childColorHex = hex },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(if (selected) 31.dp else 34.dp)
                                                                    .clip(CircleShape)
                                                                    .background(swatchColor),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                if (selected) {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.Check,
                                                                        contentDescription = "Selected colour",
                                                                        tint = Color.White,
                                                                        modifier = Modifier.size(17.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        val hasTypedChildName = childNameInput.trim().isNotEmpty()
                                        Button(
                                            onClick = {
                                                val clean = childNameInput.trim()
                                                if (clean.isEmpty()) {
                                                    childError = "Please enter a name before adding."
                                                    childShakeTrigger++
                                                    haptics.error()
                                                    return@Button
                                                }
                                                if (addedChildren.any { it.name.equals(clean, ignoreCase = true) }) {
                                                    childError = "$clean is already added."
                                                    childShakeTrigger++
                                                    haptics.error()
                                                    return@Button
                                                }
                                                haptics.confirm()
                                                val targetPence = ((childSavingsTargetText.toDoubleOrNull() ?: 20.0) * 100.0).roundToLong().coerceAtLeast(500L)
                                                addedChildren += OnboardingChildDraft(
                                                    name = clean,
                                                    avatarColorHex = childColorHex,
                                                    savingsGoalName = childSavingsGoalName.trim(),
                                                    savingsGoalTargetPence = targetPence,
                                                    ageMode = childAgeMode,
                                                    pendingPhotoBitmap = childPendingPhotoBitmap ?: draftChildPreviewBitmap,
                                                    pendingPhotoUri = childPendingPhotoUri
                                                )
                                                childNameInput = ""
                                                childSavingsGoalName = ""
                                                childSavingsTargetText = "20.00"
                                                childAgeMode = ChildAgeMode.EARNER
                                                childPendingPhotoBitmap = null
                                                childPendingPhotoUri = null
                                                childColorHex = TidyAvatarSwatches[addedChildren.size % TidyAvatarSwatches.size]
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (hasTypedChildName) MaterialTheme.colorScheme.primary else TidyBlueLight,
                                                contentColor = if (hasTypedChildName) MaterialTheme.colorScheme.onPrimary else TidyPrimaryText
                                            ),
                                            elevation = ButtonDefaults.buttonElevation(
                                                defaultElevation = if (hasTypedChildName) 3.dp else 0.dp
                                            ),
                                            border = if (hasTypedChildName) null else BorderStroke(1.2.dp, TidyPrimaryText.copy(alpha = 0.25f)),
                                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .testTag("onboarding_add_child_button")
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (hasTypedChildName) "Add ${childNameInput.trim()} to Family" else "Add Child Profile",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    // Optional Kid-Device Lockdown Card (visible once at least 1 child is added)
                                    if (addedChildren.isNotEmpty()) {
                                        OnboardingElevatedCard(
                                            modifier = Modifier.testTag("onboarding_device_mode_card")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(StatusPurpleContainer),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PhoneAndroid,
                                                        contentDescription = null,
                                                        tint = TidyPrimaryText,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Device Mode (Optional)",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = TidyNavyDeep
                                                    )
                                                    Text(
                                                        text = "Keep shared for the family, or lock this phone to one child.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = TidyTextSecondary
                                                    )
                                                }
                                            }

                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                val sharedSelected = lockedDeviceChildName == null
                                                Surface(
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = if (sharedSelected) TidyPrimaryText.copy(alpha = 0.08f) else OnbTileSurface,
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (sharedSelected) TidyPrimaryText else OnbTileBorder
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(16.dp))
                                                        .clickable {
                                                            haptics.tick()
                                                            lockedDeviceChildName = null
                                                            onLockedDeviceChildChanged?.invoke(null)
                                                        }
                                                        .testTag("onboarding_device_mode_shared")
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 52.dp)
                                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        RadioButton(
                                                            selected = sharedSelected,
                                                            onClick = {
                                                                haptics.tick()
                                                                lockedDeviceChildName = null
                                                                onLockedDeviceChildChanged?.invoke(null)
                                                            }
                                                        )
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = "Shared Family Device",
                                                                style = MaterialTheme.typography.labelLarge,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = TidyNavyDeep
                                                            )
                                                            Text(
                                                                text = "Profile switcher & Admin HQ available",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = TidyTextSecondary
                                                            )
                                                        }
                                                    }
                                                }

                                                addedChildren.forEach { draft ->
                                                    val isLockedHere = lockedDeviceChildName.equals(draft.name, ignoreCase = true)
                                                    Surface(
                                                        shape = RoundedCornerShape(16.dp),
                                                        color = if (isLockedHere) TidyPrimaryText.copy(alpha = 0.08f) else OnbTileSurface,
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (isLockedHere) TidyPrimaryText else OnbTileBorder
                                                        ),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(16.dp))
                                                            .clickable {
                                                                haptics.tick()
                                                                lockedDeviceChildName = draft.name
                                                                onLockedDeviceChildChanged?.invoke(draft.name)
                                                            }
                                                            .testTag("onboarding_device_mode_lock_${draft.name.lowercase()}")
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .heightIn(min = 52.dp)
                                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            RadioButton(
                                                                selected = isLockedHere,
                                                                onClick = {
                                                                    haptics.tick()
                                                                    lockedDeviceChildName = draft.name
                                                                    onLockedDeviceChildChanged?.invoke(draft.name)
                                                                }
                                                            )
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = "Kid Device — Lock to ${draft.name}",
                                                                    style = MaterialTheme.typography.labelLarge,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = TidyNavyDeep
                                                                )
                                                                Text(
                                                                    text = "Hides siblings & Admin HQ (long-press avatar for Parent PIN)",
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = TidyTextSecondary
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                }

                                // ==================== STEP 3: OPTIONAL STARTER HABITS ====================
                                else -> {
                                    OnboardingElevatedCard {
                                        val allSelected = selectedStarterIds.size == TidyPayEconomics.OPTIONAL_STARTER_STANDARDS.size
                                        OnboardingVectorSectionHeader(
                                            iconRes = R.drawable.ic_onb_habits,
                                            iconBg = StatusPurpleContainer,
                                            iconBorder = TidyPrimaryText.copy(alpha = 0.18f),
                                            title = "Starter ${com.example.TidyTerms.TERM_DAILY_STANDARDS}",
                                            subtitle = if (selectedStarterIds.isEmpty()) {
                                                "Tap any routines to pre-load, or skip to start blank"
                                            } else {
                                                "${selectedStarterIds.size} of ${TidyPayEconomics.OPTIONAL_STARTER_STANDARDS.size} ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} selected"
                                            },
                                            trailing = {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (allSelected) TidyPillNeutral else TidyBlueLight,
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (allSelected) OnbTileBorder else TidyPrimaryText.copy(alpha = 0.25f)
                                                    ),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable {
                                                            if (allSelected) {
                                                                selectedStarterIds.clear()
                                                            } else {
                                                                selectedStarterIds.clear()
                                                                selectedStarterIds.addAll(
                                                                    TidyPayEconomics.OPTIONAL_STARTER_STANDARDS.map { it.id }
                                                                )
                                                            }
                                                        }
                                                ) {
                                                    Text(
                                                        text = if (allSelected) "Clear" else "Select All",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (allSelected) TidyTextSecondary else TidyPrimaryText,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                                    )
                                                }
                                            }
                                        )

                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            TidyPayEconomics.OPTIONAL_STARTER_STANDARDS.forEach { tmpl ->
                                                val checked = selectedStarterIds.contains(tmpl.id)
                                                val (periodIcon, periodBg, periodTint) = when (tmpl.period) {
                                                    StandardPeriod.MORNING -> Triple(
                                                        Icons.Rounded.Bed,
                                                        StatusPurpleContainer,
                                                        TidyPrimaryText
                                                    )
                                                    StandardPeriod.AFTER_SCHOOL -> Triple(
                                                        Icons.AutoMirrored.Rounded.MenuBook,
                                                        StatusSkyContainer,
                                                        StatusSkyText
                                                    )
                                                    StandardPeriod.EVENING -> Triple(
                                                        Icons.Rounded.NightsStay,
                                                        StatusAmberContainer,
                                                        TidyOrangeText
                                                    )
                                                }
                                                val cardBg by animateColorAsState(
                                                    targetValue = if (checked) TidyEmeraldContainer else OnbTileSurface,
                                                    label = "starter_bg_${tmpl.id}"
                                                )
                                                val cardBorder by animateColorAsState(
                                                    targetValue = if (checked) TidyEmerald else OnbTileBorder,
                                                    label = "starter_border_${tmpl.id}"
                                                )
                                                val cardElev by animateDpAsState(
                                                    targetValue = if (checked) 3.dp else 0.dp,
                                                    label = "starter_elev_${tmpl.id}"
                                                )

                                                Surface(
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = cardBg,
                                                    shadowElevation = cardElev,
                                                    border = BorderStroke(if (checked) 1.5.dp else 1.dp, cardBorder),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(16.dp))
                                                        .clickable {
                                                            if (checked) selectedStarterIds.remove(tmpl.id)
                                                            else selectedStarterIds.add(tmpl.id)
                                                        }
                                                        .testTag("onboarding_starter_${tmpl.id}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(start = 14.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(44.dp)
                                                                .clip(RoundedCornerShape(12.dp))
                                                                .background(
                                                                    if (checked) TidyEmerald.copy(alpha = 0.14f) else periodBg
                                                                ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = periodIcon,
                                                                contentDescription = null,
                                                                tint = if (checked) TidyEmeraldOnContainer else periodTint,
                                                                modifier = Modifier.size(22.dp)
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(12.dp))
                                                        Column(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .padding(end = 6.dp)
                                                        ) {
                                                            Text(
                                                                text = tmpl.title,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (checked) TidyEmeraldOnContainer else TidyNavyDeep,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Spacer(modifier = Modifier.height(4.dp))
                                                            FlowRow(
                                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                                itemVerticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text(
                                                                    text = tmpl.period.displayName,
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = TidyTextSecondary,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                if (tmpl.rewardPence > 0L) {
                                                                    MiniMetaTag(
                                                                        text = "+${formatCurrencyPence(tmpl.rewardPence, currencySymbol)}/day",
                                                                        bg = if (checked) TidyEmerald.copy(alpha = 0.14f) else StatusPurpleContainer,
                                                                        fg = if (checked) TidyEmeraldOnContainer else TidyPrimaryText
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        // Unified vector toggle indicator
                                                        Box(
                                                            modifier = Modifier
                                                                .size(28.dp)
                                                                .clip(CircleShape)
                                                                .background(if (checked) TidyEmerald else Color.Transparent)
                                                                .border(
                                                                    width = if (checked) 0.dp else 1.8.dp,
                                                                    color = if (checked) Color.Transparent else TidyBorderControl,
                                                                    shape = CircleShape
                                                                ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            if (checked) {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.Check,
                                                                    contentDescription = "Selected",
                                                                    tint = Color.White,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Optional Quick-Start Chore & Reward Packs Card
                                    OnboardingElevatedCard {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(StatusPurpleContainer)
                                                    .border(1.dp, TidyPrimaryText.copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = TidyPrimaryText,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Quick-Start Chores & ${com.example.TidyTerms.TERM_REWARDS}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TidyNavyDeep
                                                )
                                                Text(
                                                    text = "Optional — pre-load age-matched chores & ${com.example.TidyTerms.TERM_REWARDS_LOWER} now, or add later in Admin HQ",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TidyTextSecondary
                                                )
                                            }
                                        }

                                        // Chore Pack Toggle + Selector
                                        val isMultiChild = addedChildren.size > 1
                                        val hasMultipleAgeModes = distinctChildAgeModes.size > 1
                                        val chorePackSubtitle = when {
                                            hasMultipleAgeModes && matchChoresByAgeGroup ->
                                                "Applies to matching age groups · ${ageMatchedChorePacks.sumOf { it.second.items.size }} chores"
                                            isMultiChild ->
                                                "${activeChorePack.title} (${activeChorePack.badgeLabel}) · All ${addedChildren.size} children"
                                            else ->
                                                "${activeChorePack.title} (${activeChorePack.badgeLabel}) · ${activeChorePack.items.size} chores"
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (includeChorePack) TidyEmeraldContainer.copy(alpha = 0.55f) else OnbTileSurface,
                                            border = BorderStroke(
                                                if (includeChorePack) 1.4.dp else 1.dp,
                                                if (includeChorePack) TidyEmerald else OnbTileBorder
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                                        Text(
                                                            text = "Include Starter Chore Pack",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            color = TidyNavyDeep
                                                        )
                                                        Text(
                                                            text = chorePackSubtitle,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = TidyTextSecondary
                                                        )
                                                    }
                                                    TidySwitch(
                                                        checked = includeChorePack,
                                                        onCheckedChange = { includeChorePack = it },
                                                        modifier = Modifier.testTag("onboarding_chore_pack_toggle")
                                                    )
                                                }
                                                if (includeChorePack) {
                                                    if (hasMultipleAgeModes) {
                                                        FlowRow(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Surface(
                                                                shape = RoundedCornerShape(12.dp),
                                                                color = if (matchChoresByAgeGroup) MaterialTheme.colorScheme.primary else TidyCardWhite,
                                                                border = BorderStroke(
                                                                    1.dp,
                                                                    if (matchChoresByAgeGroup) MaterialTheme.colorScheme.primary else OnbTileBorder
                                                                ),
                                                                modifier = Modifier
                                                                    .minimumInteractiveComponentSize()
                                                                    .clip(RoundedCornerShape(12.dp))
                                                                    .clickable {
                                                                        haptics.tick()
                                                                        matchChoresByAgeGroup = true
                                                                    }
                                                                    .testTag("onboarding_chore_scope_match_age")
                                                            ) {
                                                                Text(
                                                                    text = "Match Age Groups",
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = if (matchChoresByAgeGroup) MaterialTheme.colorScheme.onPrimary else TidyNavyDeep,
                                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                                                )
                                                            }
                                                            Surface(
                                                                shape = RoundedCornerShape(12.dp),
                                                                color = if (!matchChoresByAgeGroup) MaterialTheme.colorScheme.primary else TidyCardWhite,
                                                                border = BorderStroke(
                                                                    1.dp,
                                                                    if (!matchChoresByAgeGroup) MaterialTheme.colorScheme.primary else OnbTileBorder
                                                                ),
                                                                modifier = Modifier
                                                                    .minimumInteractiveComponentSize()
                                                                    .clip(RoundedCornerShape(12.dp))
                                                                    .clickable {
                                                                        haptics.tick()
                                                                        matchChoresByAgeGroup = false
                                                                    }
                                                                    .testTag("onboarding_chore_scope_all")
                                                            ) {
                                                                Text(
                                                                    text = "One Pack for All",
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = if (!matchChoresByAgeGroup) MaterialTheme.colorScheme.onPrimary else TidyNavyDeep,
                                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                                                )
                                                            }
                                                        }
                                                    } else if (isMultiChild) {
                                                        Text(
                                                            text = "Applies to all ${addedChildren.size} children (${addedChildren.first().ageMode.displayName}).",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = TidyEmeraldOnContainer,
                                                            modifier = Modifier.testTag("onboarding_chore_scope_note")
                                                        )
                                                    }

                                                    if (hasMultipleAgeModes && matchChoresByAgeGroup) {
                                                        Text(
                                                            text = "Applies to matching age groups automatically:",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = TidyEmeraldOnContainer,
                                                            modifier = Modifier.testTag("onboarding_chore_age_match_note")
                                                        )
                                                        Column(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            ageMatchedChorePacks.forEach { (mode, pack) ->
                                                                val matchedNames = addedChildren
                                                                    .filter { it.ageMode == mode }
                                                                    .joinToString(", ") { it.name }
                                                                Surface(
                                                                    shape = RoundedCornerShape(12.dp),
                                                                    color = TidyCardWhite,
                                                                    border = BorderStroke(1.dp, TidyEmerald.copy(alpha = 0.28f)),
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .testTag("onboarding_chore_matched_group_${mode.name}")
                                                                ) {
                                                                    Column(
                                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                                                    ) {
                                                                        Text(
                                                                            text = "${pack.title} (${pack.badgeLabel}) → $matchedNames",
                                                                            style = MaterialTheme.typography.labelMedium,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = TidyNavyDeep
                                                                        )
                                                                        Text(
                                                                            text = pack.items.joinToString(" · ") { it.title },
                                                                            style = MaterialTheme.typography.bodySmall,
                                                                            color = TidyTextSecondary
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    } else {
                                                        if (hasMultipleAgeModes) {
                                                            Text(
                                                                text = "Applies selected pack to all ${addedChildren.size} children.",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = TidyEmeraldOnContainer,
                                                                modifier = Modifier.testTag("onboarding_chore_scope_note")
                                                            )
                                                        }
                                                        FlowRow(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .testTag("onboarding_chore_pack_grid"),
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            StarterTemplatePacksCatalog.CHORE_PACKS.forEach { pack ->
                                                                val selected = activeChorePack.id == pack.id
                                                                Surface(
                                                                    shape = RoundedCornerShape(12.dp),
                                                                    color = if (selected) MaterialTheme.colorScheme.primary else TidyCardWhite,
                                                                    border = BorderStroke(
                                                                        1.dp,
                                                                        if (selected) MaterialTheme.colorScheme.primary else OnbTileBorder
                                                                    ),
                                                                    modifier = Modifier
                                                                        .minimumInteractiveComponentSize()
                                                                        .clip(RoundedCornerShape(12.dp))
                                                                        .clickable {
                                                                            haptics.tick()
                                                                            selectedChorePackId = pack.id
                                                                        }
                                                                        .testTag("onboarding_chore_pack_${pack.id}")
                                                                ) {
                                                                    Text(
                                                                        text = "${pack.title} · ${pack.badgeLabel}",
                                                                        style = MaterialTheme.typography.labelMedium,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else TidyNavyDeep,
                                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        Text(
                                                            text = activeChorePack.items.joinToString(" · ") { it.title },
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = TidyEmeraldOnContainer
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // Reward Pack Toggle + Selector
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (includeRewardPack) TidyEmeraldContainer.copy(alpha = 0.55f) else OnbTileSurface,
                                            border = BorderStroke(
                                                if (includeRewardPack) 1.4.dp else 1.dp,
                                                if (includeRewardPack) TidyEmerald else OnbTileBorder
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                                        Text(
                                                            text = "Include ${com.example.TidyTerms.TERM_STARTER_REWARDS}",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            color = TidyNavyDeep
                                                        )
                                                        Text(
                                                            text = "${activeRewardPack.title} · ${activeRewardPack.items.size} ${com.example.TidyTerms.TERM_REWARDS_LOWER}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = TidyTextSecondary
                                                        )
                                                    }
                                                    TidySwitch(
                                                        checked = includeRewardPack,
                                                        onCheckedChange = { includeRewardPack = it },
                                                        modifier = Modifier.testTag("onboarding_reward_pack_toggle")
                                                    )
                                                }
                                                if (includeRewardPack) {
                                                    FlowRow(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        StarterTemplatePacksCatalog.REWARD_PACKS.forEach { pack ->
                                                            val selected = activeRewardPack.id == pack.id
                                                            Surface(
                                                                shape = RoundedCornerShape(12.dp),
                                                                color = if (selected) MaterialTheme.colorScheme.primary else TidyCardWhite,
                                                                border = BorderStroke(
                                                                    1.dp,
                                                                    if (selected) MaterialTheme.colorScheme.primary else OnbTileBorder
                                                                ),
                                                                modifier = Modifier
                                                                    .minimumInteractiveComponentSize()
                                                                    .clip(RoundedCornerShape(12.dp))
                                                                    .clickable {
                                                                        haptics.tick()
                                                                        selectedRewardPackId = pack.id
                                                                    }
                                                                    .testTag("onboarding_reward_pack_${pack.id}")
                                                            ) {
                                                                Text(
                                                                    text = pack.title,
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else TidyNavyDeep,
                                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Text(
                                                        text = activeRewardPack.items.joinToString(" · ") { it.title },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = TidyEmeraldOnContainer
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Gentle Tip Card explaining Admin HQ customization
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = StatusPurpleContainer.copy(alpha = 0.45f),
                                        border = BorderStroke(1.dp, TidyPrimaryText.copy(alpha = 0.14f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = TidyPrimaryText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "You can browse more starter sets or edit any ${com.example.TidyTerms.TERM_DAILY_STANDARD_LOWER}, chore, and ${com.example.TidyTerms.TERM_REWARD_LOWER} anytime in Admin HQ.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TidyTextSecondary,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }
                        }
                    }
                }

                // Elevated Floating Bottom Navigation Dock
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = TidyCardWhite,
                    shadowElevation = 14.dp,
                    border = BorderStroke(1.dp, OnbCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 620.dp)
                                .navigationBarsPadding()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                        val (guideText, isReadyCue) = when {
                            currentStep == 0 && familyName.trim().isEmpty() ->
                                "Enter your family name above to continue." to false
                            currentStep == 0 && !pinValid ->
                                "Enter a 4–6 digit Parent PIN above to continue." to false
                            currentStep == 0 ->
                                "Household rules set — next up, add your children." to true
                            currentStep == 1 && !step1Valid ->
                                "Add at least one child profile above to continue." to false
                            currentStep == 1 ->
                                "${addedChildren.size} ${if (addedChildren.size == 1) "child" else "children"} ready — next up, ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER}." to true
                            else -> {
                                val packCount = (if (includeChorePack) 1 else 0) + (if (includeRewardPack) 1 else 0)
                                when {
                                    selectedStarterIds.isEmpty() && packCount == 0 ->
                                        "Starting with a clean slate — you can add ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} & ${com.example.TidyTerms.TERM_REWARDS_LOWER} anytime." to true
                                    packCount > 0 ->
                                        "${selectedStarterIds.size} ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} & $packCount starter set${if (packCount > 1) "s" else ""} ready to launch!" to true
                                    else ->
                                        "${selectedStarterIds.size} starter ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} selected — ready to launch!" to true
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isReadyCue) TidyEmeraldContainer.copy(alpha = 0.55f) else OnbTileSurface,
                            border = BorderStroke(
                                1.dp,
                                if (isReadyCue) TidyEmerald.copy(alpha = 0.22f) else OnbTileBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(if (isReadyCue) TidyEmerald else TidyPrimaryText.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isReadyCue) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(TidyPrimaryText)
                                        )
                                    }
                                }
                                Text(
                                    text = guideText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isReadyCue) TidyEmeraldOnContainer else TidyTextSecondary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (currentStep > 0) {
                                OutlinedButton(
                                    onClick = {
                                        haptics.tick()
                                        currentStep -= 1
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.2.dp, OnbTileBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = OnbTileSurface,
                                        contentColor = TidyNavyDeep
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                                    modifier = Modifier
                                        .heightIn(min = 52.dp)
                                        .testTag("onboarding_back_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Previous step",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Back",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            if (currentStep < 2) {
                                val canAdvance = if (currentStep == 0) step0Valid else step1Valid
                                Button(
                                    onClick = {
                                        haptics.confirm()
                                        currentStep += 1
                                    },
                                    enabled = canAdvance,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        disabledContainerColor = TidyTrackNeutral,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        disabledContentColor = TidyTextMuted
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(
                                        defaultElevation = if (canAdvance) 3.dp else 0.dp
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("onboarding_next_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = if (currentStep == 0) "Continue to Children" else "Continue",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else {
                                Button(
                                    onClick = {
                                        val chosenTemplates = TidyPayEconomics.OPTIONAL_STARTER_STANDARDS
                                            .filter { selectedStarterIds.contains(it.id) }
                                        val chosenChores = when {
                                            !includeChorePack -> emptyList()
                                            matchChoresByAgeGroup && distinctChildAgeModes.size > 1 ->
                                                ageMatchedChorePacks.flatMap { (mode, pack) ->
                                                    pack.items.map { it.copy(targetAgeMode = mode) }
                                                }
                                            else -> activeChorePack.items
                                        }
                                        val chosenRewards = if (includeRewardPack) activeRewardPack.items else emptyList()
                                        onCompleteOnboarding(
                                            familyName.trim(),
                                            parentPin.trim(),
                                            currencySymbol,
                                            payoutSchedule,
                                            weeklyCapPence,
                                            standardsUnlockDays.toLong(),
                                            100L,
                                            addedChildren.toList(),
                                            chosenTemplates,
                                            biometricUnlockEnabled && biometricAvailable,
                                            chosenChores,
                                            chosenRewards
                                        )
                                    },
                                    enabled = canFinish,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TidyEmerald,
                                        disabledContainerColor = TidyTrackNeutral,
                                        contentColor = Color.White,
                                        disabledContentColor = TidyTextMuted
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(
                                        defaultElevation = if (canFinish) 3.dp else 0.dp
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("onboarding_finish_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Start Using TidyPay",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

/**
 * Tactile elevated onboarding container matching the depth and studio lighting of the 3D Welcome hero.
 */
@Composable
private fun OnboardingElevatedCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = TidyCardWhite,
        shadowElevation = 6.dp,
        border = BorderStroke(1.1.dp, OnbCardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content
        )
    }
}

/**
 * Unified section header backed by bespoke two-tone vector line art inside a crisp tinted badge.
 */
@Composable
private fun OnboardingVectorSectionHeader(
    @DrawableRes iconRes: Int,
    iconBg: Color,
    iconBorder: Color,
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg)
                    .border(1.dp, iconBorder, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (iconRes == R.drawable.ic_onb_habits) {
                    Icon(
                        imageVector = Icons.Rounded.Checklist,
                        contentDescription = null,
                        tint = TidyPrimaryText,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    color = TidyNavyDeep
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = TidyTextSecondary
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
private fun MiniMetaTag(text: String, bg: Color, fg: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(0.8.dp, fg.copy(alpha = 0.16f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun OnboardingStepIndicator(currentStep: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        STEP_SHORT_LABELS.forEachIndexed { idx, label ->
            val isCompleted = idx < currentStep
            val isCurrent = idx == currentStep
            val circleColor by animateColorAsState(
                targetValue = when {
                    isCompleted -> TidyEmerald
                    isCurrent -> TidyPrimaryText
                    else -> OnbTileSurface
                },
                label = "stepper_circle_$idx"
            )
            val circleBorderColor by animateColorAsState(
                targetValue = when {
                    isCompleted -> TidyEmerald
                    isCurrent -> TidyPrimaryText
                    else -> OnbTileBorder
                },
                label = "stepper_border_$idx"
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(circleColor)
                        .border(1.2.dp, circleBorderColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "$label complete",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrent) Color.White else TidyTextSecondary
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isCurrent || isCompleted) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                        isCurrent -> TidyNavyDeep
                        isCompleted -> TidyEmeraldOnContainer
                        else -> TidyTextMuted
                    }
                )
            }
            if (idx < STEP_SHORT_LABELS.lastIndex) {
                val connectorColor by animateColorAsState(
                    targetValue = if (idx < currentStep) TidyEmerald else OnbTileBorder,
                    label = "stepper_line_$idx"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(connectorColor)
                )
            }
        }
    }
}

/**
 * Full-bleed editorial consumer Welcome Screen powered by bespoke 3D studio hero artwork,
 * calm typography hierarchy, restrained entrance animation, and a single crisp CTA.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorialWelcomeStep(
    onGetStarted: () -> Unit,
    onLinkChildDevice: (() -> Unit)? = null
) {
    val reducedMotion = rememberReducedMotion()
    var artVisible by remember { mutableStateOf(true) }
    var copyVisible by remember { mutableStateOf(true) }
    var ctaVisible by remember { mutableStateOf(true) }

    val heroAlpha by animateFloatAsState(
        targetValue = if (artVisible) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = TidyTokens.MotionStandardMs),
        label = "welcome_hero_alpha"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(TidyCanvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val isCompactWidth = maxWidth < 360.dp
        val isCompactHeight = maxHeight < 640.dp
        val isCompact = isCompactWidth || isCompactHeight

        val horizontalOuterPadding = 16.dp
        val copyHorizontalPadding = if (isCompactWidth) 16.dp else 24.dp
        val heroToCopySpacing = if (isCompactHeight) 10.dp else 24.dp
        val headlineFontSize = if (isCompact) 26.sp else 36.sp
        val headlineLineHeight = if (isCompact) 31.sp else 42.sp
        val bodyFontSize = if (isCompact) 13.5.sp else 15.sp
        val bodyLineHeight = if (isCompact) 18.sp else 22.sp
        val ctaVerticalPadding = if (isCompactHeight) 10.dp else 16.dp
        val ctaHorizontalPadding = 16.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = if (isCompactHeight) 10.dp else 28.dp, bottom = if (isCompactHeight) 6.dp else 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Restrained structural identity card (zero promotional gradient/navy hero banner)
                    Surface(
                        shape = RoundedCornerShape(TidyTokens.CardRadius),
                        shadowElevation = TidyTokens.CardElevation,
                        color = TidyCardTranslucent,
                        border = BorderStroke(1.dp, TidyTintBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalOuterPadding)
                            .graphicsLayer { alpha = heroAlpha }
                            .testTag("welcome_hero_banner")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = if (isCompactHeight) 12.dp else if (isCompact) 16.dp else 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.tidypay_logo),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(if (isCompactHeight) 40.dp else if (isCompact) 48.dp else 56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Text(
                                text = "TidyPay",
                                style = if (isCompactHeight) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep
                            )
                            Text(
                                text = "Family Ledger · Daily Standards · Allowances",
                                style = MaterialTheme.typography.labelMedium,
                                color = TidyTextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(heroToCopySpacing))

                    AnimatedVisibility(
                        visible = copyVisible,
                        enter = fadeIn(tween(TidyTokens.MotionStandardMs))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = copyHorizontalPadding),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)
                        ) {
                            Text(
                                text = "Great habits.\nRewarded.",
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = headlineFontSize,
                                    lineHeight = headlineLineHeight
                                ),
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .semantics { heading() }
                                    .testTag("welcome_headline")
                            )

                            Text(
                                text = "Track daily routines, pocket money, and savings goals together — privately on your device.",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = bodyFontSize,
                                    lineHeight = bodyLineHeight
                                ),
                                color = TidyTextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 360.dp)
                                    .testTag("welcome_body_copy")
                            )

                            Spacer(modifier = Modifier.height(if (isCompact) 2.dp else 4.dp))

                            // Responsive wrapping editorial feature strip (never clips on compact width or large font scale)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                WelcomeDotLabel(com.example.TidyTerms.TERM_DAILY_STANDARDS, TidyPrimaryText)
                                WelcomeDotLabel("Smart Payday", TidyEmerald)
                                WelcomeDotLabel("100% Private", TidyOrangeText)
                            }
                        }
                    }
                }
            }

            // Anchored primary CTAs
            AnimatedVisibility(
                visible = ctaVisible,
                enter = fadeIn(tween(380)) + slideInVertically(tween(380)) { it / 3 }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .padding(horizontal = ctaHorizontalPadding, vertical = ctaVerticalPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp)
                ) {
                    Button(
                        onClick = onGetStarted,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = if (isCompactHeight) 10.dp else 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("onboarding_get_started_button")
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                text = "Set up a new family",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Parent · Create household & routines",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (onLinkChildDevice != null) {
                        OutlinedButton(
                            onClick = onLinkChildDevice,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.2.dp, TidyPrimaryText.copy(alpha = 0.4f)),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = if (isCompactHeight) 10.dp else 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("onboarding_link_child_device_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = TidyPrimaryText,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text(
                                    text = "Link this device to a family",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TidyPrimaryText
                                )
                                Text(
                                    text = "Child or Co-Parent · Scan QR or invite token",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TidyTextSecondary
                                )
                            }
                        }
                    }
                    Text(
                        text = "Set up in under a minute · No account required",
                        style = MaterialTheme.typography.labelSmall,
                        color = TidyTextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeDotLabel(label: String, dotColor: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = TidyTextSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Shared 2x2 tactile Payout Schedule selector grid used in both Onboarding and Parent Settings
 * with crisp surface borders, soft elevation, and clear active feedback.
 */
@Composable
fun PayoutScheduleGrid(
    selected: PayoutSchedule,
    onSelect: (PayoutSchedule) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    val rows = remember { PayoutSchedule.entries.chunked(2) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { schedule ->
                    val isSelected = selected == schedule
                    val elev by animateDpAsState(
                        targetValue = if (isSelected) 4.dp else 0.dp,
                        animationSpec = if (reducedMotion) snap() else spring(),
                        label = "schedule_elev_${schedule.name}"
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else OnbTileBorder,
                        animationSpec = if (reducedMotion) snap() else tween(160),
                        label = "schedule_border_${schedule.name}"
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else OnbTileSurface,
                        shadowElevation = elev,
                        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                haptics.tick()
                                onSelect(schedule)
                            }
                            .testTag("payout_schedule_${schedule.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = schedule.shortLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else TidyTextPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
