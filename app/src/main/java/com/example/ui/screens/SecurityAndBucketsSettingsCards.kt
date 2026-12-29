package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import com.example.ui.components.TidySheetDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BucketSplitCalculator
import com.example.data.FamilySettings
import com.example.ui.components.BiometricAuthHelper
import com.example.ui.components.CollapsibleSettingsHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyChipRow
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidySwitch
import com.example.ui.components.TidyTokens
import com.example.ui.components.copyPlainTextToClipboard
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.components.tidyShake
import com.example.ui.theme.ParentLockTimeout
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPayAppearancePreferences
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import kotlinx.coroutines.delay

private val INTEREST_PRESET_BPS = listOf(0, 100, 200, 300, 500)
private val MATCH_PRESET_PCTS = listOf(0, 10, 25, 50, 100)

/**
 * Admin HQ Settings card for configuring Spend/Save/Give auto-split ratios,
 * weekly Savings Vault interest rate, and Parent Goal Match percentage.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoneyRulesSettingsCard(
    settings: FamilySettings,
    onSave: (spendPct: Int, savePct: Int, givePct: Int, interestBps: Int, matchPct: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    var expanded by remember { mutableStateOf(false) }
    var savePct by remember(settings.saveSplitPct) { mutableIntStateOf(settings.saveSplitPct) }
    var givePct by remember(settings.giveSplitPct) { mutableIntStateOf(settings.giveSplitPct) }
    var interestBps by remember(settings.savingsInterestRateBps) { mutableIntStateOf(settings.savingsInterestRateBps) }
    var matchPct by remember(settings.parentMatchPercent) { mutableIntStateOf(settings.parentMatchPercent) }
    val spendPct = (100 - savePct - givePct).coerceIn(0, 100)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("money_rules_settings_card"),
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardWhite,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(TidyTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CollapsibleSettingsHeader(
                title = "Spend / Save / Give Rules",
                subtitle = "$spendPct% Spend · $savePct% Save · $givePct% Give" +
                    (if (interestBps > 0) " · ${BucketSplitCalculator.formatInterestRatePercent(interestBps)} interest" else ""),
                icon = Icons.Rounded.Savings,
                iconTint = TidyEmeraldOnContainer,
                iconBg = TidyEmeraldContainer,
                expanded = expanded,
                onToggle = { expanded = !expanded },
                testTag = "money_rules_collapse_header",
                badge = {
                    StatusPill(
                        label = "$spendPct/$savePct/$givePct",
                        containerColor = TidyEmeraldContainer,
                        contentColor = TidyEmeraldOnContainer
                    )
                }
            )

            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) EnterTransition.None else expandVertically() + fadeIn(),
                exit = if (reducedMotion) ExitTransition.None else shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Quick presets
                    TidyChipRow {
                        val presets = listOf(
                            Triple(100, 0, 0) to "100% Spend",
                            Triple(70, 20, 10) to "70 / 20 / 10",
                            Triple(60, 30, 10) to "60 / 30 / 10",
                            Triple(50, 40, 10) to "50 / 40 / 10"
                        )
                        presets.forEach { (triple, label) ->
                            val selected = spendPct == triple.first && savePct == triple.second && givePct == triple.third
                            TidyFilterChip(
                                selected = selected,
                                onClick = {
                                    haptics.tick()
                                    savePct = triple.second
                                    givePct = triple.third
                                },
                                label = label
                            )
                        }
                    }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TidySurfaceSubtle,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Current Split: $spendPct% Spend · $savePct% Save · $givePct% Give",
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep
                    )
                    Text(
                        text = "Save Vault share: $savePct%",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = TidyTextSecondary
                    )
                    Slider(
                        value = savePct.toFloat(),
                        onValueChange = { v ->
                            val nextSave = ((v.toInt() + 2) / 5) * 5
                            savePct = nextSave.coerceIn(0, 100 - givePct)
                        },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = TidyPrimaryText,
                            activeTrackColor = TidyPrimaryText
                        )
                    )
                    Text(
                        text = "Give Jar share: $givePct%",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = TidyTextSecondary
                    )
                    Slider(
                        value = givePct.toFloat(),
                        onValueChange = { v ->
                            val nextGive = ((v.toInt() + 2) / 5) * 5
                            givePct = nextGive.coerceIn(0, 100 - savePct)
                        },
                        valueRange = 0f..50f,
                        colors = SliderDefaults.colors(
                            thumbColor = TidyPrimaryText,
                            activeTrackColor = TidyPrimaryText
                        )
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Weekly Vault Interest",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = TidyNavyDeep
                )
                TidyChipRow {
                    INTEREST_PRESET_BPS.forEach { bps ->
                        TidyFilterChip(
                            selected = interestBps == bps,
                            onClick = {
                                haptics.tick()
                                interestBps = bps
                            },
                            label = if (bps == 0) "Off" else BucketSplitCalculator.formatInterestRatePercent(bps)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Parent Match on Savings Deposits",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = TidyNavyDeep
                )
                TidyChipRow {
                    MATCH_PRESET_PCTS.forEach { pct ->
                        TidyFilterChip(
                            selected = matchPct == pct,
                            onClick = {
                                haptics.tick()
                                matchPct = pct
                            },
                            label = if (pct == 0) "Off" else "+$pct%"
                        )
                    }
                }
            }

            Button(
                onClick = {
                    haptics.confirm()
                    onSave(spendPct, savePct, givePct, interestBps, matchPct)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("save_money_rules_button"),
                shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = TidyTokens.ButtonPadding
            ) {
                Text("Save Bucket & Interest Rules", fontWeight = FontWeight.SemiBold)
            }
                }
            }
        }
    }
}

/**
 * Admin HQ Settings card for Parent Mode Security:
 * salted PBKDF2 PIN status, biometric toggle, PIN change, and one-time recovery code regeneration.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SaveRecoveryCodeBanner(
    onViewAndSaveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StatusAmberContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("save_recovery_code_banner")
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            val stackBanner = maxWidth < 240.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.35f
            if (stackBanner) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = StatusAmberText,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Save your recovery code",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = StatusAmberText
                            )
                            Text(
                                text = "Store this one-time code safely in case you forget your Parent PIN.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusAmberText
                            )
                        }
                    }
                    Button(
                        onClick = onViewAndSaveClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusAmberText,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("save_recovery_code_banner_button")
                    ) {
                        Text("View & Save", fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = StatusAmberText,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Save your recovery code",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = StatusAmberText
                        )
                        Text(
                            text = "Store this one-time code safely in case you forget your Parent PIN.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusAmberText
                        )
                    }
                    Button(
                        onClick = onViewAndSaveClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusAmberText,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("save_recovery_code_banner_button")
                    ) {
                        Text("View & Save", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun ParentSecuritySettingsCard(
    settings: FamilySettings,
    onToggleBiometric: (Boolean) -> Unit,
    onOpenChangePin: () -> Unit,
    onRegenerateRecoveryCode: () -> Unit,
    hasPendingSetupRecoveryCode: Boolean = false,
    onViewPendingRecoveryCode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    var expanded by remember { mutableStateOf(false) }
    val biometricAvailable = remember(context) { BiometricAuthHelper.canUseBiometric(context) }
    val lockTimeout by TidyPayAppearancePreferences.observeParentLockTimeout(context).collectAsStateWithLifecycle()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("parent_security_settings_card"),
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardWhite,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(TidyTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CollapsibleSettingsHeader(
                title = "Parent Security & Access",
                subtitle = "Lock: ${lockTimeout.shortLabel} · " + if (settings.hasRecoveryCode) {
                    "Recovery code set"
                } else {
                    "Set a recovery code"
                },
                icon = Icons.Rounded.Security,
                iconTint = StatusPurpleText,
                iconBg = StatusPurpleContainer,
                expanded = expanded,
                onToggle = { expanded = !expanded },
                testTag = "parent_security_collapse_header",
                badge = {
                    StatusPill(
                        label = when {
                            hasPendingSetupRecoveryCode -> "Save code"
                            settings.biometricUnlockEnabled && biometricAvailable -> "Biometric"
                            else -> "PIN"
                        },
                        containerColor = if (hasPendingSetupRecoveryCode) StatusAmberContainer else StatusPurpleContainer,
                        contentColor = if (hasPendingSetupRecoveryCode) StatusAmberText else StatusPurpleText
                    )
                }
            )

            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) EnterTransition.None else expandVertically() + fadeIn(),
                exit = if (reducedMotion) ExitTransition.None else shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (hasPendingSetupRecoveryCode) {
                        SaveRecoveryCodeBanner(onViewAndSaveClick = onViewPendingRecoveryCode)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TidyEmeraldContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = TidyEmeraldOnContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = buildString {
                                    append(if (settings.hasHashedPin) "Salted PIN hash active" else "Upgrading PIN protection")
                                    append(" · ")
                                    append(if (settings.hasRecoveryCode) "Recovery code set" else "No recovery code yet")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyEmeraldOnContainer
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                tint = if (biometricAvailable) TidyPrimaryText else TidyTextMuted,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "Biometric Unlock",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TidyTextPrimary
                                )
                                Text(
                                    text = if (biometricAvailable) {
                                        "Use fingerprint or face for Admin HQ. Keep off on shared tablets."
                                    } else {
                                        "Not set up on this device. PIN unlock stays active."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyTextMuted
                                )
                            }
                        }
                        TidySwitch(
                            checked = settings.biometricUnlockEnabled && biometricAvailable,
                            onCheckedChange = onToggleBiometric,
                            enabled = biometricAvailable,
                            modifier = Modifier.testTag("biometric_unlock_switch")
                        )
                    }

                    if (settings.biometricUnlockEnabled) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = StatusAmberContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("biometric_shared_tablet_warning")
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
                                    text = "Shared device warning: any fingerprint or face saved in Android Settings can unlock Admin HQ. Use PIN-only on a shared family tablet or phone.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = StatusAmberText
                                )
                            }
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("lock_admin_hq_section")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = TidyPrimaryText,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Lock Admin HQ",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = TidyNavyDeep
                            )
                        }
                        Text(
                            text = "${lockTimeout.label}. Hand Back always locks immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                        TidyChipRow {
                            ParentLockTimeout.entries.forEach { option ->
                                TidyFilterChip(
                                    selected = lockTimeout == option,
                                    onClick = {
                                        haptics.tick()
                                        TidyPayAppearancePreferences.setParentLockTimeout(context, option)
                                    },
                                    label = option.shortLabel,
                                    modifier = Modifier.testTag("parent_lock_timeout_${option.storageValue}")
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                haptics.tick()
                                onOpenChangePin()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("open_change_pin_button"),
                            shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Change PIN", maxLines = 1, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                haptics.confirm()
                                onRegenerateRecoveryCode()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("regenerate_recovery_code_button"),
                            shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Code", maxLines = 1, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * One-time dialog shown after onboarding or regeneration displaying the plaintext recovery code.
 */
@Composable
fun RecoveryCodeDisplayDialog(
    recoveryCode: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = rememberTidyHaptics()
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2500L)
            copied = false
        }
    }

    TidySheetDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Save Your Recovery Code",
                fontWeight = FontWeight.Bold,
                color = TidyNavyDeep,
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Store this one-time code somewhere safe outside the app. If you ever forget your Parent PIN, it lets you unlock and reset it. For security, it will not be shown again.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (copied) TidyEmeraldContainer else StatusPurpleContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = recoveryCode,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 2.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = if (copied) TidyEmeraldOnContainer else TidyNavyDeep,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("recovery_code_value")
                        )
                        TextButton(
                            onClick = {
                                copyPlainTextToClipboard(context, "TidyPay recovery code", recoveryCode)
                                haptics.confirm()
                                copied = true
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("copy_recovery_code_button")
                        ) {
                            Icon(
                                if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = if (copied) "Copied recovery code" else "Copy recovery code",
                                tint = if (copied) TidyEmeraldOnContainer else TidyPrimaryText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (copied) "Copied ✓" else "Copy",
                                color = if (copied) TidyEmeraldOnContainer else TidyPrimaryText,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dismiss_recovery_code_button")
            ) {
                Text("I Saved It")
            }
        }
    )
}

/**
 * Prompted immediately after unlocking with a one-time recovery code so the parent
 * sets a fresh 4–6 digit PIN right away.
 */
@Composable
fun ForcePinResetDialog(
    onSaveNewPin: (String) -> Unit,
    onDismissLater: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    var pin by remember { mutableStateOf("") }
    var attempted by remember { mutableStateOf(false) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    val valid = pin.length in 4..6 && pin.all { it.isDigit() }
    val showPinHint = pin.isNotEmpty() && !valid

    fun submit() {
        attempted = true
        if (valid) {
            haptics.confirm()
            onSaveNewPin(pin)
        } else {
            haptics.error()
            shakeTrigger++
        }
    }

    TidySheetDialog(
        onDismissRequest = onDismissLater,
        title = {
            Text(
                "Set a New Parent PIN",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Your one-time recovery code has been used and cleared. Choose a new 4–6 digit PIN to keep Admin HQ protected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { v -> if (v.length <= 6 && v.all { it.isDigit() }) pin = v },
                    label = { Text("New PIN (4–6 digits)") },
                    isError = showPinHint || (attempted && !valid),
                    supportingText = {
                        Text(
                            if (showPinHint || (attempted && !valid)) {
                                "Enter 4 to 6 digits"
                            } else {
                                "Use a PIN your children won't easily guess"
                            }
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .tidyShake(shakeTrigger)
                        .testTag("force_new_pin_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { submit() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("force_new_pin_save")
            ) {
                Text("Save New PIN")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.tick()
                    onDismissLater()
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Later") }
        }
    )
}

/**
 * Shown before committing a credential-stripped Google Drive or local JSON backup onto a fresh
 * device with no existing Parent PIN, ensuring Admin HQ can never end up permanently locked out.
 */
@Composable
fun RestoreBackupPinSetupDialog(
    familyName: String,
    externalError: String? = null,
    onClearExternalError: () -> Unit = {},
    onConfirmPinAndRestore: (String) -> Unit,
    onCancel: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    val focusManager = LocalFocusManager.current
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    var shakeTrigger by remember { mutableIntStateOf(0) }

    val pinValid = pin.length in 4..6 && pin.all { it.isDigit() }
    val pinsMatch = pin == confirmPin && confirmPin.isNotEmpty()
    val activeError = externalError?.takeIf { it.isNotBlank() } ?: localError
    val targetFamily = familyName.trim().ifBlank { "your family" }

    fun submit() {
        when {
            !pinValid -> {
                localError = "Enter a 4 to 6 digit Parent PIN."
                haptics.error()
                shakeTrigger++
            }
            !pinsMatch -> {
                localError = "PIN entries don't match. Please re-enter to confirm."
                haptics.error()
                shakeTrigger++
            }
            else -> {
                localError = null
                haptics.confirm()
                onConfirmPinAndRestore(pin)
            }
        }
    }

    TidySheetDialog(
        onDismissRequest = onCancel,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Set Parent PIN to Restore",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "This backup doesn't include a Parent PIN. Choose a new 4–6 digit PIN to protect Admin HQ before restoring $targetFamily vault. A fresh Recovery Code will also be created.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { v ->
                        if (v.length <= 6 && v.all { it.isDigit() }) {
                            pin = v
                            localError = null
                            onClearExternalError()
                        }
                    },
                    label = { Text("New Parent PIN (4–6 digits)") },
                    isError = activeError != null && !pinValid,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .tidyShake(shakeTrigger)
                        .testTag("restore_pin_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { v ->
                        if (v.length <= 6 && v.all { it.isDigit() }) {
                            confirmPin = v
                            localError = null
                            onClearExternalError()
                        }
                    },
                    label = { Text("Confirm Parent PIN") },
                    isError = activeError != null,
                    supportingText = if (activeError == null) {
                        { Text("Use a PIN your children won't easily guess") }
                    } else {
                        null
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .tidyShake(shakeTrigger)
                        .testTag("restore_pin_confirm_input")
                )
                if (activeError != null) {
                    Text(
                        text = activeError,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("restore_pin_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { submit() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("restore_pin_confirm_button")
            ) {
                Text("Set PIN & Restore")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.tick()
                    onCancel()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("restore_pin_cancel_button")
            ) {
                Text("Cancel")
            }
        }
    )
}
