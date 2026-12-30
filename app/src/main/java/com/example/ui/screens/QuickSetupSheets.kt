package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.TidyTerms
import com.example.data.ChildAgeMode
import com.example.data.OnboardingChildDraft
import com.example.data.PayoutSchedule
import com.example.data.StarterStandardTemplate
import com.example.data.TidyPayEconomics
import com.example.ui.components.AgeModeSelectorChips
import com.example.ui.components.BiometricAuthHelper
import com.example.ui.components.ChildAvatarCircle
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidySwitch
import com.example.ui.components.TidyTextField
import com.example.ui.components.TidyTokens
import com.example.ui.components.blockBottomSheetNestedScroll
import com.example.ui.components.parseAvatarColor
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.TidyAvatarSwatches
import com.example.ui.theme.TidyBorderControl
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import com.example.ui.theme.TidyPrimaryText

enum class QuickSetupMode {
    CHILD_FIRST,
    PIN_FIRST
}

/**
 * Just-in-time setup bottom sheet launched when a user first taps "Add your first child"
 * or tries to unlock Admin HQ before a household PIN and child profile exist.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickSetupBottomSheet(
    mode: QuickSetupMode,
    hasExistingPin: Boolean,
    initialFamilyName: String = "",
    initialCurrencySymbol: String = "£",
    onLinkChildDevice: () -> Unit,
    onCompleteSetup: (
        familyName: String,
        parentPin: String,
        currencySymbol: String,
        payoutSchedule: PayoutSchedule,
        weeklyBudgetPence: Long,
        standardsUnlockDays: Long,
        pointsPerPound: Long,
        child: OnboardingChildDraft,
        starterStandards: List<StarterStandardTemplate>,
        biometricUnlockEnabled: Boolean,
        openAdminAfter: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 640.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 0.dp,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = TidyBorderControl.copy(alpha = 0.65f))
        },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = TidyCardWhite
    ) {
        QuickSetupSheetContent(
            mode = mode,
            hasExistingPin = hasExistingPin,
            initialFamilyName = initialFamilyName,
            initialCurrencySymbol = initialCurrencySymbol,
            onLinkChildDevice = onLinkChildDevice,
            onCompleteSetup = onCompleteSetup,
            onDismiss = onDismiss
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickSetupSheetContent(
    mode: QuickSetupMode,
    hasExistingPin: Boolean,
    initialFamilyName: String = "",
    initialCurrencySymbol: String = "£",
    onLinkChildDevice: () -> Unit,
    onCompleteSetup: (
        familyName: String,
        parentPin: String,
        currencySymbol: String,
        payoutSchedule: PayoutSchedule,
        weeklyBudgetPence: Long,
        standardsUnlockDays: Long,
        pointsPerPound: Long,
        child: OnboardingChildDraft,
        starterStandards: List<StarterStandardTemplate>,
        biometricUnlockEnabled: Boolean,
        openAdminAfter: Boolean
    ) -> Unit,
    onDismiss: () -> Unit,
    initialStageOverride: QuickSetupStage? = null
) {
    val context = LocalContext.current
    val haptics = rememberTidyHaptics()
    val biometricAvailable = remember(context) { BiometricAuthHelper.canUseBiometric(context) }

    var stage by rememberSaveable(mode, initialStageOverride) {
        mutableStateOf(
            initialStageOverride ?: if (mode == QuickSetupMode.PIN_FIRST && !hasExistingPin) {
                QuickSetupStage.PIN
            } else {
                QuickSetupStage.CHILD
            }
        )
    }
    var familyName by rememberSaveable { mutableStateOf(initialFamilyName) }
    var selectedCurrency by rememberSaveable { mutableStateOf(initialCurrencySymbol.ifBlank { "£" }) }
    var parentPin by rememberSaveable { mutableStateOf("") }
    var biometricEnabled by rememberSaveable { mutableStateOf(false) }

    var childName by rememberSaveable { mutableStateOf("") }
    var selectedSwatch by rememberSaveable { mutableStateOf(TidyAvatarSwatches.first()) }
    var selectedAgeModeName by rememberSaveable { mutableStateOf(ChildAgeMode.EARNER.name) }
    var includeStarterStandards by rememberSaveable { mutableStateOf(true) }

    val selectedAgeMode = remember(selectedAgeModeName) { ChildAgeMode.fromRaw(selectedAgeModeName) }
    val pinValid = parentPin.length in 4..6 && parentPin.all { it.isDigit() }
    val childNameValid = childName.trim().isNotEmpty()
    val canSubmitDirectlyFromChild = childNameValid && (hasExistingPin || pinValid)

    val commitSetup = {
        val cleanName = childName.trim()
        val resolvedFamily = familyName.trim().ifBlank { "My Family" }
        val draft = OnboardingChildDraft(
            name = cleanName,
            avatarColorHex = selectedSwatch,
            ageMode = selectedAgeMode
        )
        val starters = if (includeStarterStandards) {
            TidyPayEconomics.starterStandardsForAgeMode(selectedAgeMode)
        } else {
            emptyList()
        }
        onCompleteSetup(
            resolvedFamily,
            parentPin,
            selectedCurrency,
            PayoutSchedule.WEEKLY_FRIDAY,
            2000L,
            5L,
            100L,
            draft,
            starters,
            biometricEnabled && biometricAvailable,
            true
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp)
            .testTag("quick_setup_sheet"),
        horizontalAlignment = Alignment.Start
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (stage == QuickSetupStage.PIN) Icons.Rounded.Lock else Icons.Rounded.PersonAdd,
                    contentDescription = null,
                    tint = TidyPrimaryText,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = if (stage == QuickSetupStage.PIN) {
                        "Set Parent PIN"
                    } else {
                        "Add your first child"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TidyNavyDeep,
                    modifier = Modifier.semantics { heading() }
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("quick_setup_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close setup sheet",
                    tint = TidyTextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (stage == QuickSetupStage.PIN) {
                "Protect Admin HQ approvals and family rules. Next, add your first child."
            } else {
                "Set up your first child to start tracking jobs, pocket money, and payday."
            },
            style = MaterialTheme.typography.bodySmall,
            color = TidyTextSecondary
        )

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .blockBottomSheetNestedScroll()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (stage == QuickSetupStage.PIN) {
                PinSetupSection(
                    familyName = familyName,
                    onFamilyNameChange = { familyName = it },
                    currencySymbol = selectedCurrency,
                    onCurrencyChange = { selectedCurrency = it },
                    parentPin = parentPin,
                    onParentPinChange = { raw ->
                        if (raw.length <= 6 && raw.all { it.isDigit() }) parentPin = raw
                    },
                    biometricAvailable = biometricAvailable,
                    biometricEnabled = biometricEnabled,
                    onToggleBiometric = { biometricEnabled = it }
                )
            } else {
                // Child profile preview + name + avatar color + age mode + optional starter standards
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ChildAvatarCircle(
                        initial = childName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                        colorHex = selectedSwatch,
                        size = 52.dp
                    )
                    TidyTextField(
                        value = childName,
                        onValueChange = { childName = it },
                        label = "Child's first name",
                        placeholder = "e.g. Maya",
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_setup_child_name_input")
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Badge colour",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyTextSecondary
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TidyAvatarSwatches.forEach { hex ->
                            val selected = hex == selectedSwatch
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(parseAvatarColor(hex))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) TidyNavyDeep else TidyTintBorder,
                                        shape = CircleShape
                                    )
                                    .semantics {
                                        role = Role.RadioButton
                                        contentDescription = "Avatar colour $hex"
                                    }
                                    .clickable {
                                        haptics.tick()
                                        selectedSwatch = hex
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Age mode",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyTextSecondary
                    )
                    AgeModeSelectorChips(
                        selectedMode = selectedAgeMode,
                        onSelectMode = { modeChoice ->
                            selectedAgeModeName = modeChoice.name
                        },
                        chipTagPrefix = "quick_setup_age_"
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = TidySurfaceSubtle,
                    border = BorderStroke(1.dp, TidyTintBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .toggleable(
                                value = includeStarterStandards,
                                role = Role.Switch,
                                onValueChange = { next ->
                                    haptics.tick()
                                    includeStarterStandards = next
                                }
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("quick_setup_starters_switch"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            horizontalAlignment = Alignment.Start,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Starter ${TidyTerms.TERM_DAILY_STANDARDS}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyNavyDeep
                            )
                            Text(
                                text = if (includeStarterStandards) {
                                    TidyPayEconomics.starterStandardsPreviewSummary(selectedAgeMode)
                                } else {
                                    "Off — add your own ${TidyTerms.TERM_DAILY_STANDARDS} later in Admin HQ"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary,
                                modifier = Modifier.testTag("quick_setup_starters_preview")
                            )
                        }
                        TidySwitch(
                            checked = includeStarterStandards,
                            onCheckedChange = null
                        )
                    }
                }

                // Show PIN inline when triggered from Child-first flow and no PIN exists yet
                if (mode == QuickSetupMode.CHILD_FIRST && !hasExistingPin) {
                    HorizontalDivider(color = TidyTintBorder, thickness = 1.dp)
                    PinSetupSection(
                        familyName = familyName,
                        onFamilyNameChange = { familyName = it },
                        currencySymbol = selectedCurrency,
                        onCurrencyChange = { selectedCurrency = it },
                        parentPin = parentPin,
                        onParentPinChange = { raw ->
                            if (raw.length <= 6 && raw.all { it.isDigit() }) parentPin = raw
                        },
                        biometricAvailable = biometricAvailable,
                        biometricEnabled = biometricEnabled,
                        onToggleBiometric = { biometricEnabled = it }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Primary actions
        if (stage == QuickSetupStage.PIN) {
            Button(
                onClick = {
                    haptics.confirm()
                    stage = QuickSetupStage.CHILD
                },
                enabled = pinValid,
                shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("quick_setup_continue_button")
            ) {
                Text(
                    text = "Continue to first child",
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            val showBack = mode == QuickSetupMode.PIN_FIRST && !hasExistingPin
            val submitLabel = "Save & open Admin HQ"
            val fontScale = LocalDensity.current.fontScale

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackActions = showBack && (maxWidth < 340.dp || fontScale >= 1.35f)

                if (stackActions) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                haptics.confirm()
                                commitSetup()
                            },
                            enabled = canSubmitDirectlyFromChild,
                            shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("quick_setup_submit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = submitLabel,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                haptics.tick()
                                stage = QuickSetupStage.PIN
                            },
                            shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                            border = BorderStroke(1.dp, TidyTintBorder),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("quick_setup_back_button")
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
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showBack) {
                            OutlinedButton(
                                onClick = {
                                    haptics.tick()
                                    stage = QuickSetupStage.PIN
                                },
                                shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                                border = BorderStroke(1.dp, TidyTintBorder),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .heightIn(min = 50.dp)
                                    .testTag("quick_setup_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    tint = TidyNavyDeep,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Back",
                                    color = TidyNavyDeep,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Button(
                            onClick = {
                                haptics.confirm()
                                commitSetup()
                            },
                            enabled = canSubmitDirectlyFromChild,
                            shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("quick_setup_submit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = submitLabel,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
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
private fun PinSetupSection(
    familyName: String,
    onFamilyNameChange: (String) -> Unit,
    currencySymbol: String = "£",
    onCurrencyChange: (String) -> Unit = {},
    parentPin: String,
    onParentPinChange: (String) -> Unit,
    biometricAvailable: Boolean,
    biometricEnabled: Boolean,
    onToggleBiometric: (Boolean) -> Unit
) {
    val pinHasInput = parentPin.isNotEmpty()
    val pinValid = parentPin.length in 4..6 && parentPin.all { it.isDigit() }
    val pinError = pinHasInput && !pinValid

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TidyTextField(
            value = familyName,
            onValueChange = onFamilyNameChange,
            label = "Family name (optional)",
            placeholder = "My Family",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_setup_family_name_input")
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Currency",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = TidyTextSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("£" to "£ GBP", "$" to "$ USD", "€" to "€ EUR").forEach { (sym, label) ->
                    TidyFilterChip(
                        selected = currencySymbol == sym,
                        onClick = { onCurrencyChange(sym) },
                        label = label,
                        modifier = Modifier.testTag("quick_setup_currency_$sym")
                    )
                }
            }
        }

        TidyTextField(
            value = parentPin,
            onValueChange = onParentPinChange,
            label = "Parent PIN (4–6 digits)",
            placeholder = "Choose a PIN",
            isError = pinError,
            supportingText = {
                when {
                    pinError -> Text("Enter ${4 - parentPin.length} more digit(s)", color = StatusCoralText)
                    pinValid -> Text("PIN ready", color = TidyEmerald)
                    else -> Text("Stored securely with a salted hash on this device", color = TidyTextMuted)
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_setup_pin_input")
        )

        if (biometricAvailable) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidySurfaceSubtle,
                border = BorderStroke(1.dp, TidyTintBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                tint = TidyPrimaryText,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Biometric Unlock",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TidyNavyDeep
                                )
                                Text(
                                    text = "Use fingerprint or face for Admin HQ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyTextSecondary
                                )
                            }
                        }
                        TidySwitch(
                            checked = biometricEnabled,
                            onCheckedChange = onToggleBiometric,
                            modifier = Modifier.testTag("quick_setup_biometric_switch")
                        )
                    }

                    if (biometricEnabled) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusAmberContainer,
                            border = BorderStroke(1.dp, StatusAmberText.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_setup_biometric_warning")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Shared tablet security warning",
                                    tint = StatusAmberText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Shared device warning: any fingerprint or face saved in Android Settings can unlock Admin HQ. Use PIN-only on a shared family tablet or phone.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = StatusAmberText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal enum class QuickSetupStage {
    PIN,
    CHILD
}
