package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.BiometricAuthHelper
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidyTextField
import com.example.ui.components.TidyTokens
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.components.tidyShake
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyHairline
import com.example.ui.theme.TidyHeaderDark
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextSecondary
import kotlinx.coroutines.delay

/**
 * Full-screen mandatory Parent Lock Gate protecting Admin HQ on parent devices.
 *
 * Security invariants:
 * - Intercepts the Android system back button so a child cannot dismiss back into Admin HQ.
 * - Supports fingerprint/face biometrics (when enabled & enrolled) with immediate PIN fallback
 *   and one-time Recovery Code unlock.
 * - Offers a discreet "Switch to [Child]'s View" action that routes cleanly to the child runtime
 *   while keeping Admin HQ strictly locked behind biometric/PIN verification.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentLockGateScreen(
    familyName: String,
    activeChildName: String?,
    biometricEnabled: Boolean,
    hasRecoveryCode: Boolean,
    errorMessage: String?,
    lockoutUntilMs: Long,
    onUnlockWithBiometric: () -> Unit,
    onSubmitPin: (String) -> Unit,
    onSubmitRecoveryCode: (String) -> Unit,
    onClearError: () -> Unit,
    onSwitchToChildView: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    children: List<com.example.data.ChildProfile> = emptyList(),
    onSwitchToSpecificChild: ((com.example.data.ChildProfile) -> Unit)? = null
) {
    val context = LocalContext.current
    val haptics = rememberTidyHaptics()
    val biometricAvailable = remember(context) { BiometricAuthHelper.canUseBiometric(context) }
    val showBiometricAction = biometricEnabled && biometricAvailable

    var pinInput by remember { mutableStateOf("") }
    var recoveryInput by remember { mutableStateOf("") }
    var recoveryMode by remember { mutableStateOf(false) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var biometricAutoPrompted by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val pinFocusRequester = remember { FocusRequester() }

    val remainingLockoutSec = ((lockoutUntilMs - nowMs) / 1000L).coerceAtLeast(0L)
    val isLockedOut = remainingLockoutSec > 0L

    // Absorb Android Back so a child can never bypass the Parent Lock Gate.
    BackHandler(enabled = true) {
        haptics.tick()
    }

    LaunchedEffect(lockoutUntilMs) {
        while (System.currentTimeMillis() < lockoutUntilMs) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
        nowMs = System.currentTimeMillis()
    }

    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrBlank()) {
            haptics.error()
            shakeTrigger++
        }
    }

    fun launchBiometricPrompt() {
        val activity = BiometricAuthHelper.findFragmentActivity(context)
        if (activity == null) {
            onShowMessage("Biometrics unavailable on this screen. Use your Parent PIN.")
            runCatching { pinFocusRequester.requestFocus() }
            return
        }
        BiometricAuthHelper.showParentUnlockPrompt(
            activity = activity,
            onSuccess = {
                haptics.confirm()
                onUnlockWithBiometric()
            },
            onUsePinFallback = {
                onClearError()
                runCatching { pinFocusRequester.requestFocus() }
            },
            onCancelled = { /* Stay calmly on the lock screen with PIN ready */ },
            onError = { err ->
                if (err.isNotBlank()) onShowMessage(err)
            }
        )
    }

    LaunchedEffect(showBiometricAction, isLockedOut) {
        if (showBiometricAction && !isLockedOut && !biometricAutoPrompted) {
            biometricAutoPrompted = true
            launchBiometricPrompt()
        }
    }

    fun submitCurrent() {
        if (recoveryMode) {
            val cleaned = recoveryInput.trim()
            if (cleaned.length >= 6) {
                onSubmitRecoveryCode(cleaned)
            } else {
                haptics.error()
                shakeTrigger++
            }
        } else {
            if (!isLockedOut && pinInput.length in 4..6) {
                onSubmitPin(pinInput)
            } else {
                haptics.error()
                shakeTrigger++
            }
        }
    }

    Surface(
        color = TidyCanvas,
        modifier = Modifier
            .fillMaxSize()
            .testTag("parent_lock_gate_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Brand & Lock Header
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(StatusPurpleContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Admin HQ Locked",
                            tint = StatusPurpleText,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = "Admin HQ Locked",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("parent_lock_gate_title")
                    )
                    Text(
                        text = familyName.ifBlank { "Family Household" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyPrimaryText,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (recoveryMode) {
                            "Enter your one-time recovery code to unlock Admin HQ and choose a new PIN."
                        } else {
                            "Verify with biometrics or your Parent PIN to manage standards, balances, and settings."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TidyTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                // Main Verification Card
                Surface(
                    shape = RoundedCornerShape(TidyTokens.CardRadius),
                    color = TidyCardWhite,
                    border = BorderStroke(1.dp, TidyOutlineSubtle),
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (showBiometricAction && !recoveryMode) {
                            Button(
                                onClick = {
                                    haptics.tick()
                                    launchBiometricPrompt()
                                },
                                enabled = !isLockedOut,
                                shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("parent_lock_gate_biometric_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Fingerprint,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Unlock with Biometrics",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HorizontalDivider(modifier = Modifier.weight(1f), color = TidyHairline)
                                Text(
                                    text = "or use Parent PIN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TidyTextMuted
                                )
                                HorizontalDivider(modifier = Modifier.weight(1f), color = TidyHairline)
                            }
                        }

                        if (!recoveryMode) {
                            TidyTextField(
                                value = pinInput,
                                onValueChange = { raw ->
                                    if (raw.length <= 6 && raw.all { it.isDigit() }) {
                                        pinInput = raw
                                        onClearError()
                                    }
                                },
                                label = "Parent PIN (4–6 digits)",
                                placeholder = "••••",
                                enabled = !isLockedOut,
                                isError = !errorMessage.isNullOrBlank(),
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.NumberPassword,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { submitCurrent() }),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(pinFocusRequester)
                                    .tidyShake(shakeTrigger)
                                    .testTag("parent_lock_gate_pin_input")
                            )
                        } else {
                            TidyTextField(
                                value = recoveryInput,
                                onValueChange = { raw ->
                                    recoveryInput = raw.uppercase()
                                    onClearError()
                                },
                                label = "One-Time Recovery Code",
                                placeholder = "ABCD-EFGH",
                                isError = !errorMessage.isNullOrBlank(),
                                textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Characters,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { submitCurrent() }),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tidyShake(shakeTrigger)
                                    .testTag("parent_lock_gate_recovery_input")
                            )
                        }

                        if (!errorMessage.isNullOrBlank() || isLockedOut) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = StatusCoralContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("parent_lock_gate_error")
                            ) {
                                Text(
                                    text = if (recoveryMode && !errorMessage.isNullOrBlank()) {
                                        errorMessage.orEmpty()
                                    } else if (isLockedOut) {
                                        "Too many attempts. Try again in ${remainingLockoutSec}s."
                                    } else {
                                        errorMessage.orEmpty()
                                    },
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    fontWeight = FontWeight.Medium,
                                    color = StatusCoralText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }

                        Button(
                            onClick = { submitCurrent() },
                            enabled = if (recoveryMode) {
                                recoveryInput.trim().length >= 6
                            } else {
                                !isLockedOut && pinInput.length in 4..6
                            },
                            shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (showBiometricAction && !recoveryMode) {
                                    TidyHeaderDark
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                contentColor = if (showBiometricAction && !recoveryMode) {
                                    Color.White
                                } else {
                                    MaterialTheme.colorScheme.onPrimary
                                }
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("parent_lock_gate_unlock_button")
                        ) {
                            Icon(
                                imageVector = if (recoveryMode) Icons.Rounded.Key else Icons.Rounded.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (recoveryMode) "Verify Recovery Code" else "Unlock Admin HQ",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (hasRecoveryCode || recoveryMode) {
                            TextButton(
                                onClick = {
                                    haptics.tick()
                                    recoveryMode = !recoveryMode
                                    onClearError()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("parent_lock_gate_forgot_pin_button")
                            ) {
                                Text(
                                    text = if (recoveryMode) "Back to Parent PIN" else "Forgot PIN? Use Recovery Code",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TidyPrimaryText
                                )
                            }
                        }
                    }
                }

                // Hand-off to Child View (Admin HQ remains strictly locked)
                if (!activeChildName.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            onSwitchToChildView()
                        },
                        shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                        border = BorderStroke(1.dp, TidyOutlineSubtle),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("parent_lock_gate_switch_to_child_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Face,
                            contentDescription = null,
                            tint = TidyNavyDeep,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Switch to $activeChildName's View",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = TidyNavyDeep
                        )
                    }
                }
                if (children.size >= 2 && onSwitchToSpecificChild != null) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        children.forEach { targetChild ->
                            TidyFilterChip(
                                label = "Hand to ${targetChild.name}",
                                selected = false,
                                onClick = {
                                    haptics.tick()
                                    onSwitchToSpecificChild(targetChild)
                                },
                                modifier = Modifier.testTag("lock_gate_handoff_child_${targetChild.id}")
                            )
                        }
                    }
                }
            }
        }
    }
}
