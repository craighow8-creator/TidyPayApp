package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.LocalProofStore
import com.example.data.PinSecurityManager
import com.example.data.WalletTransaction
import com.example.data.formatCurrencyPence
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.TidyBorderControl
import com.example.ui.theme.TidyCardTranslucent
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidySecurityScrim
import com.example.ui.theme.TidyStreakOrange
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import com.example.ui.theme.TidyTrackNeutral
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidyOrangeText

@Composable
fun LocalProofImage(
    file: File,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val imageBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = file.absolutePath,
        key2 = file.lastModified()
    ) {
        value = withContext(Dispatchers.IO) {
            if (!file.exists() || file.length() <= 0L) null
            else runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
        }
    }
    val bmp = imageBitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(TidyTrackNeutral),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Photo unavailable",
                style = MaterialTheme.typography.labelSmall,
                color = TidyTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

fun parseAvatarColor(hex: String): Color {
    return try {
        val cleaned = hex.removePrefix("#")
        val value = cleaned.toLong(16)
        when (cleaned.length) {
            6 -> Color(0xFF000000 or value)
            8 -> Color(value)
            else -> TidyCobalt
        }
    } catch (_: Exception) {
        TidyCobalt
    }
}

@Composable
fun BrandShieldLogo(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(30.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = "TidyPay shield icon",
            tint = Color.White,
            modifier = Modifier.size(28.dp)
        )
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = Color(0xFF141624),
            modifier = Modifier.size(14.dp)
        )
    }
}

data class ChildAvatarStoreContext(
    val proofStore: LocalProofStore? = null,
    val proofVersion: Int = 0
)

val LocalChildAvatarContext = staticCompositionLocalOf { ChildAvatarStoreContext() }

@Composable
fun ChildAvatarCircle(
    initial: String,
    colorHex: String,
    size: Dp = 44.dp,
    childId: String? = null,
    modifier: Modifier = Modifier
) {
    val avatarContext = LocalChildAvatarContext.current
    val avatarFile = remember(childId, avatarContext.proofStore, avatarContext.proofVersion) {
        val id = childId?.takeIf { it.isNotBlank() }
        if (id != null && avatarContext.proofStore != null) {
            avatarContext.proofStore.getProofFileIfExists(LocalProofStore.childAvatarKey(id))
        } else {
            null
        }
    }
    val photoBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = avatarFile?.absolutePath,
        key2 = avatarFile?.lastModified(),
        key3 = avatarContext.proofVersion
    ) {
        value = if (avatarFile != null) {
            withContext(Dispatchers.IO) {
                if (!avatarFile.exists() || avatarFile.length() <= 0L) null
                else runCatching { BitmapFactory.decodeFile(avatarFile.absolutePath)?.asImageBitmap() }.getOrNull()
            }
        } else {
            null
        }
    }

    val textStyle = when {
        size >= 56.dp -> MaterialTheme.typography.headlineSmall
        size <= 32.dp -> MaterialTheme.typography.labelLarge
        else -> MaterialTheme.typography.titleMedium
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(parseAvatarColor(colorHex))
            .border(1.5.dp, Color.White.copy(alpha = 0.22f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val bmp = photoBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "Profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("child_avatar_photo_${childId.orEmpty()}")
            )
        } else {
            Text(
                text = initial.ifBlank { "?" },
                color = Color.White,
                style = textStyle,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Reusable zero-permission Camera & Photo Picker control bar for setting or removing
 * a child's circular profile photo (used in Profile & Account Sheet and Admin Edit Profile).
 */
@Composable
fun ChildAvatarPhotoSection(
    childId: String?,
    childName: String,
    initial: String,
    colorHex: String,
    modifier: Modifier = Modifier,
    previewBitmap: Bitmap? = null,
    onBitmapCaptured: ((Bitmap) -> Unit)? = null,
    onUriSelected: ((Uri) -> Unit)? = null,
    onPhotoRemoved: (() -> Unit)? = null,
    onPhotoUpdated: () -> Unit = {}
) {
    val avatarContext = LocalChildAvatarContext.current
    val proofStore = avatarContext.proofStore
    val haptics = rememberTidyHaptics()
    val scope = rememberCoroutineScope()

    val hasSavedPhoto = remember(childId, proofStore, avatarContext.proofVersion, previewBitmap) {
        previewBitmap != null || (
            !childId.isNullOrBlank() &&
                proofStore?.getProofFileIfExists(LocalProofStore.childAvatarKey(childId)) != null
            )
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp: Bitmap? ->
        if (bmp != null) {
            haptics.confirm()
            if (onBitmapCaptured != null) {
                onBitmapCaptured(bmp)
            } else if (!childId.isNullOrBlank() && proofStore != null) {
                scope.launch {
                    proofStore.saveBitmapProof(LocalProofStore.childAvatarKey(childId), bmp)
                    onPhotoUpdated()
                }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            haptics.confirm()
            if (onUriSelected != null) {
                onUriSelected(uri)
            } else if (!childId.isNullOrBlank() && proofStore != null) {
                scope.launch {
                    proofStore.saveUriProof(LocalProofStore.childAvatarKey(childId), uri)
                    onPhotoUpdated()
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidySurfaceSubtle,
        border = BorderStroke(1.dp, TidyTintBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("child_avatar_photo_section")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                contentAlignment = Alignment.BottomEnd,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClickLabel = "Change profile photo") {
                        haptics.tick()
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .testTag("avatar_preview_tap_target")
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Selected profile photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .border(1.dp, TidyTintBorder, CircleShape)
                    )
                } else {
                    ChildAvatarCircle(
                        initial = initial,
                        colorHex = colorHex,
                        size = 60.dp,
                        childId = childId
                    )
                }
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .border(1.5.dp, TidyCardWhite, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val displayChildName = childName.trim().replaceFirstChar { it.uppercase() }
                Text(
                    text = if (displayChildName.isNotBlank()) "$displayChildName's Photo" else "Profile Photo",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TidyNavyDeep,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (hasSavedPhoto) "Saved on this device" else "Tap photo, camera, or gallery",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(4.dp))
                TidyChipRow(testTag = "child_avatar_photo_actions_row") {
                    TidyFilterChip(
                        label = "Camera",
                        selected = false,
                        onClick = { cameraLauncher.launch(null) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        modifier = Modifier.testTag("avatar_take_photo_button")
                    )
                    TidyFilterChip(
                        label = "Gallery",
                        selected = false,
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        modifier = Modifier.testTag("avatar_pick_gallery_button")
                    )
                    if (hasSavedPhoto) {
                        TidyFilterChip(
                            label = "Remove",
                            selected = false,
                            onClick = {
                                if (onPhotoRemoved != null) {
                                    onPhotoRemoved()
                                } else if (!childId.isNullOrBlank() && proofStore != null) {
                                    proofStore.deleteProof(LocalProofStore.childAvatarKey(childId))
                                    onPhotoUpdated()
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            modifier = Modifier.testTag("avatar_remove_photo_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        border = BorderStroke(0.5.dp, contentColor.copy(alpha = 0.18f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(contentColor)
            )
            Text(
                text = label,
                color = contentColor,
                style = MaterialTheme.typography.labelSmall.tabular(),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Standards Unlock & Weekly Earnings progress bar:
 * Tracks Daily Standards days completed toward the household's unlock gate (e.g., 5 of 7 days)
 * alongside direct chore & habit earnings for the week.
 */
@Composable
fun StandardsUnlockProgressBar(
    completedDaysCount: Int,
    requiredUnlockDays: Int,
    weeklyEarnedPence: Long,
    weeklyCapPence: Long,
    cashoutUnlocked: Boolean,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val safeRequired = requiredUnlockDays.coerceIn(1, 7)
    val clampedDays = completedDaysCount.coerceIn(0, 7)
    val targetFillFraction = (clampedDays.toFloat() / safeRequired.toFloat()).coerceIn(0f, 1f)
    val fillFraction by animateFloatAsState(
        targetValue = targetFillFraction,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = TidyTokens.MotionStandardMs),
        label = "standards_unlock_progress"
    )
    val percentUnlocked = (targetFillFraction * 100f).roundToInt().coerceIn(0, 100)
    val remainingDays = (safeRequired - clampedDays).coerceAtLeast(0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Standards Unlock · $clampedDays / $safeRequired days",
                style = MaterialTheme.typography.labelLarge.tabular(),
                fontWeight = FontWeight.SemiBold,
                color = TidyTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (cashoutUnlocked) "Unlocked" else "$percentUnlocked%",
                style = MaterialTheme.typography.labelMedium.tabular(),
                fontWeight = FontWeight.Bold,
                color = if (cashoutUnlocked) TidyEmeraldOnContainer else TidyPrimaryText,
                maxLines = 1,
                softWrap = false
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        val trackNeutralColor = TidyTrackNeutral
        val primaryFillColor = TidyPrimaryText
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
        ) {
            val barHeight = 9.dp.toPx()
            val barTop = (size.height - barHeight) / 2f
            val corner = CornerRadius(barHeight / 2f, barHeight / 2f)

            drawRoundRect(
                color = trackNeutralColor,
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barHeight),
                cornerRadius = corner
            )

            val fillWidth = (size.width * fillFraction).coerceAtLeast(
                if (clampedDays > 0) barHeight else 0f
            )
            if (fillWidth > 0f) {
                drawRoundRect(
                    color = if (cashoutUnlocked) TidyEmerald else primaryFillColor,
                    topLeft = Offset(0f, barTop),
                    size = Size(fillWidth, barHeight),
                    cornerRadius = corner
                )
            }

            // Subtle stepping-stone milestone notches so 0/5 days feels inviting rather than blank
            if (safeRequired in 2..7) {
                val dotRadius = 2.dp.toPx()
                for (step in 1..safeRequired) {
                    val fraction = step.toFloat() / safeRequired.toFloat()
                    val cx = (size.width * fraction - barHeight / 2f).coerceIn(barHeight / 2f, size.width - barHeight / 2f)
                    val isReached = step <= clampedDays
                    drawCircle(
                        color = if (isReached) Color.White.copy(alpha = 0.72f) else primaryFillColor.copy(alpha = 0.22f),
                        radius = dotRadius,
                        center = Offset(cx, size.height / 2f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = when {
                        cashoutUnlocked -> Icons.Rounded.CheckCircle
                        clampedDays == 0 -> Icons.Rounded.AutoAwesome
                        else -> Icons.Rounded.LocalFireDepartment
                    },
                    contentDescription = null,
                    tint = when {
                        cashoutUnlocked -> TidyEmerald
                        clampedDays == 0 -> TidyPrimaryText
                        else -> TidyOrangeText
                    },
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        cashoutUnlocked -> "Earnings unlocked · ${formatCurrencyPence(weeklyEarnedPence, currencySymbol)} from chores & ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER}"
                        clampedDays == 0 -> "Complete today's ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} to light up Day 1 of $safeRequired!"
                        else -> "$remainingDays more ${if (remainingDays == 1) "day" else "days"} of ${com.example.TidyTerms.TERM_DAILY_STANDARDS} to unlock payout"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = when {
                        cashoutUnlocked -> TidyEmeraldOnContainer
                        else -> TidyTextSecondary
                    }
                )
            }
            if (weeklyCapPence > 0L) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${formatCurrencyPence(weeklyEarnedPence, currencySymbol)} / ${formatCurrencyPence(weeklyCapPence, currencySymbol)}",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = TidyTextSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PinUnlockDialog(
    expectedPin: String = "",
    onDismiss: () -> Unit,
    onUnlocked: () -> Unit,
    pinLength: Int = expectedPin.length.coerceIn(4, 6),
    externalError: String? = null,
    lockoutUntilEpochMs: Long = 0L,
    onVerifyPin: ((String) -> Unit)? = null,
    onClearExternalError: (() -> Unit)? = null,
    biometricEnabled: Boolean = false,
    onBiometricUnlocked: (() -> Unit)? = null,
    hasRecoveryCode: Boolean = false,
    onSubmitRecoveryCode: ((String) -> Unit)? = null
) {
    var enteredPin by remember { mutableStateOf("") }
    var localErrorText by remember { mutableStateOf<String?>(null) }
    var isFieldFocused by remember { mutableStateOf(false) }
    var showRecoveryMode by remember { mutableStateOf(false) }
    var recoveryInput by remember { mutableStateOf("") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var remainingLockout by remember(lockoutUntilEpochMs) {
        mutableIntStateOf(PinSecurityManager.remainingLockoutSeconds(lockoutUntilEpochMs, System.currentTimeMillis()))
    }

    LaunchedEffect(lockoutUntilEpochMs) {
        nowMs = System.currentTimeMillis()
        remainingLockout = PinSecurityManager.remainingLockoutSeconds(lockoutUntilEpochMs, nowMs)
        while (remainingLockout > 0) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
            remainingLockout = PinSecurityManager.remainingLockoutSeconds(lockoutUntilEpochMs, nowMs)
        }
    }

    val isLockedOut = remainingLockout > 0
    val errorText = if (isLockedOut) {
        "Too many tries. Wait ${remainingLockout}s before trying again."
    } else {
        externalError ?: localErrorText
    }

    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var lastErrorSeen by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(errorText) {
        if (errorText != null && errorText != lastErrorSeen) {
            shakeTrigger++
            haptics.error()
        }
        lastErrorSeen = errorText
    }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val isImeVisible = WindowInsets.isImeVisible
    val dotCount = if (onVerifyPin != null) {
        maxOf(4, enteredPin.length).coerceAtMost(6)
    } else {
        pinLength.coerceIn(4, 6)
    }
    val maxDigits = if (onVerifyPin != null) 6 else dotCount
    val boxWidth = if (dotCount <= 4) 54.dp else 44.dp
    val canShowBiometric = remember(context, biometricEnabled, onBiometricUnlocked) {
        biometricEnabled && onBiometricUnlocked != null && BiometricAuthHelper.canUseBiometric(context)
    }

    fun showKeyboardNow() {
        keyboardController?.show()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(view, 0)
    }

    fun activatePinInput() {
        if (isLockedOut || showRecoveryMode) return
        if (isFieldFocused || !isImeVisible) {
            coroutineScope.launch {
                if (isFieldFocused) {
                    runCatching { focusManager.clearFocus(force = true) }
                    delay(32)
                }
                runCatching { focusRequester.requestFocus() }
                showKeyboardNow()
            }
        } else {
            runCatching { focusRequester.requestFocus() }
            showKeyboardNow()
        }
    }

    fun verifyAndSubmit(candidate: String = enteredPin) {
        if (isLockedOut || candidate.isEmpty()) return
        if (onVerifyPin != null) {
            haptics.tick()
            onVerifyPin(candidate)
            enteredPin = ""
        } else {
            if (candidate == expectedPin) {
                haptics.confirm()
                onUnlocked()
            } else {
                shakeTrigger++
                haptics.error()
                localErrorText = "Incorrect PIN. Please try again."
            }
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Deterministic focus acquisition after the native sheet window settles
    LaunchedEffect(showRecoveryMode, isLockedOut) {
        if (!showRecoveryMode && !isLockedOut) {
            withFrameNanos { }
            delay(100)
            runCatching { focusRequester.requestFocus() }
            showKeyboardNow()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 540.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = TidyCardWhite,
        tonalElevation = 8.dp,
        scrimColor = TidySecurityScrim,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = TidyBorderControl.copy(alpha = 0.7f))
        },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = Modifier.testTag("parent_pin_modal_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(top = 4.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Security Emblem Vessel (neutral 1.dp hairline, zero multi-ring color fill)
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(TidySurfaceSubtle)
                            .border(1.dp, TidyTintBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Parent security lock",
                            tint = TidyPrimaryText,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Admin HQ PIN",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = TidyNavyDeep,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Enter your $dotCount-digit parent PIN to approve chores, manage schedules, and update family settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TidyTextSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    if (showRecoveryMode) {
                        Text(
                            text = "Enter your one-time 8-character recovery code (e.g. ABCD-2345) to unlock and reset your PIN.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        val canSubmitRecovery = PinSecurityManager.normalizeRecoveryCode(recoveryInput).length >= 8
                        OutlinedTextField(
                            value = recoveryInput,
                            onValueChange = {
                                recoveryInput = it.uppercase().take(12)
                                localErrorText = null
                                onClearExternalError?.invoke()
                            },
                            label = { Text("Recovery Code") },
                            placeholder = { Text("XXXX-XXXX") },
                            singleLine = true,
                            isError = errorText != null,
                            keyboardOptions = KeyboardOptions(
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (canSubmitRecovery) {
                                        onSubmitRecoveryCode?.invoke(recoveryInput)
                                    } else {
                                        shakeTrigger++
                                        haptics.error()
                                        localErrorText = "Enter all 8 recovery code characters."
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .tidyShake(shakeTrigger)
                                .testTag("recovery_code_input")
                        )
                        if (errorText != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = errorText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = StatusCoralText,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = { onSubmitRecoveryCode?.invoke(recoveryInput) },
                            enabled = PinSecurityManager.normalizeRecoveryCode(recoveryInput).length >= 8,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("recovery_code_submit")
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Verify Recovery Code", fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = {
                                showRecoveryMode = false
                                localErrorText = null
                                onClearExternalError?.invoke()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Back to PIN Entry", color = TidyTextSecondary)
                        }
                    } else {
                    // Backing system numeric keyboard input rendered as individual digit containers
                    BasicTextField(
                        value = enteredPin,
                        enabled = !isLockedOut,
                        onValueChange = { value ->
                            val digits = value.filter { it.isDigit() }.take(maxDigits)
                            enteredPin = digits
                            localErrorText = null
                            onClearExternalError?.invoke()
                            if (digits.length == dotCount && onVerifyPin == null) {
                                if (digits == expectedPin) {
                                    haptics.confirm()
                                    onUnlocked()
                                } else {
                                    shakeTrigger++
                                    haptics.error()
                                    localErrorText = "Incorrect PIN. Please try again."
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { verifyAndSubmit() }),
                        singleLine = true,
                        cursorBrush = SolidColor(Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged { isFieldFocused = it.isFocused }
                            .testTag("parent_pin_input"),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        activatePinInput()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                // Keep innerTextField composed so Android preserves a valid InputConnection
                                Box(
                                    modifier = Modifier
                                        .size(1.dp)
                                        .alpha(0f)
                                ) {
                                    innerTextField()
                                }
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .tidyShake(shakeTrigger),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                    repeat(dotCount) { index ->
                                        val isFilled = index < enteredPin.length
                                        val isActive = index == enteredPin.length && errorText == null
                                        val isError = errorText != null

                                        val borderColor by animateColorAsState(
                                            targetValue = when {
                                                isError -> StatusCoralText
                                                isActive -> TidyPrimaryText
                                                isFilled -> TidyPrimaryText.copy(alpha = 0.55f)
                                                else -> TidyBorderControl
                                            },
                                            animationSpec = if (reducedMotion) snap() else tween(160),
                                            label = "pin_box_border_$index"
                                        )
                                        val boxBg by animateColorAsState(
                                            targetValue = when {
                                                isError -> StatusCoralContainer.copy(alpha = 0.28f)
                                                isFilled || isActive -> TidySurfaceSubtle
                                                else -> TidyCardWhite
                                            },
                                            animationSpec = if (reducedMotion) snap() else tween(TidyTokens.MotionFastMs),
                                            label = "pin_box_bg_$index"
                                        )
                                        val dotScale by animateFloatAsState(
                                            targetValue = if (isFilled) 1f else 0f,
                                            animationSpec = if (reducedMotion) snap() else tween(TidyTokens.MotionFastMs),
                                            label = "pin_box_dot_scale_$index"
                                        )

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .widthIn(max = boxWidth)
                                                .height(56.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(boxBg)
                                                .border(
                                                    width = if (isActive || isError) 2.dp else 1.2.dp,
                                                    color = borderColor,
                                                    shape = RoundedCornerShape(16.dp)
                                                )
                                                .testTag("parent_pin_digit_box_$index"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isFilled) {
                                                Box(
                                                    modifier = Modifier
                                                        .scale(dotScale)
                                                        .size(13.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isError) StatusCoralText else TidyPrimaryText)
                                                )
                                            } else if (isActive) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.dp)
                                                        .height(22.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(TidyPrimaryText)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            }
                        }
                    )

                    if (errorText != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusCoralText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("parent_pin_error")
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    val isComplete = enteredPin.length == dotCount
                    Button(
                        onClick = { verifyAndSubmit() },
                        enabled = enteredPin.isNotEmpty() && !isLockedOut,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isComplete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.86f),
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = TidySurfaceSubtle,
                            disabledContentColor = TidyTextMuted
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("parent_pin_submit")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isLockedOut) "Locked (${remainingLockout}s)" else "Unlock Admin HQ",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (canShowBiometric) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                val activity = BiometricAuthHelper.findFragmentActivity(context)
                                if (activity != null) {
                                    BiometricAuthHelper.showParentUnlockPrompt(
                                        activity = activity,
                                        onSuccess = { onBiometricUnlocked?.invoke() },
                                        onError = { err ->
                                            if (err.isNotBlank()) localErrorText = err
                                        }
                                    )
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, TidyPrimaryText.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("parent_pin_biometric_button")
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(19.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Unlock with Biometrics", color = TidyPrimaryText, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (hasRecoveryCode && onSubmitRecoveryCode != null) {
                            Arrangement.SpaceBetween
                        } else {
                            Arrangement.Center
                        }
                    ) {
                        if (hasRecoveryCode && onSubmitRecoveryCode != null) {
                            TextButton(
                                onClick = {
                                    showRecoveryMode = true
                                    localErrorText = null
                                    onClearExternalError?.invoke()
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("forgot_pin_recovery_button")
                            ) {
                                Text(
                                    text = "Forgot PIN?",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TidyPrimaryText
                                )
                            }
                        }
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelLarge,
                                color = TidyTextSecondary
                            )
                        }
                    }
                }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChildSwitcherSheet(
    children: List<ChildProfile>,
    activeChildId: String?,
    currencySymbol: String,
    isKidLockedDevice: Boolean = false,
    onSelectChild: (String) -> Unit,
    onOpenParentMode: () -> Unit,
    onOpenNearbySync: () -> Unit = {},
    onOpenCalendarHistory: (() -> Unit)? = null,
    onOpenFairSpinner: (() -> Unit)? = null,
    onAvatarUpdated: () -> Unit = {},
    onAddFirstChildClick: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeChild = remember(children, activeChildId) {
        children.firstOrNull { it.id == activeChildId } ?: children.firstOrNull()
    }
    val showSiblingSwitcher = !isKidLockedDevice && children.size > 1
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 640.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 0.dp,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = TidyBorderControl.copy(alpha = 0.65f)
            )
        },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = TidyCardWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = if (isKidLockedDevice) "My Profile" else "Profile & Family",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = TidyNavyDeep,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = when {
                    isKidLockedDevice -> "Personalise your photo or view your ${com.example.TidyTerms.TERM_STANDARDS_HISTORY_LOWER}"
                    showSiblingSwitcher -> "Personalise photo, switch child profile, or open family tools"
                    else -> "Personalise profile photo or open family tools"
                },
                style = MaterialTheme.typography.bodySmall,
                color = TidyTextSecondary
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeChild != null) {
                    ChildAvatarPhotoSection(
                        childId = activeChild.id,
                        childName = activeChild.name,
                        initial = activeChild.displayInitial,
                        colorHex = activeChild.avatarColorHex,
                        onPhotoUpdated = onAvatarUpdated
                    )
                }

                if (showSiblingSwitcher) {
                    Text(
                        text = if (children.size > 4) "Switch Child (${children.size})" else "Switch Child",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyTextSecondary
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        children.forEach { child ->
                        val isSelected = child.id == activeChildId
                        val interactionSource = remember(child.id) { MutableInteractionSource() }
                        Surface(
                            shape = RoundedCornerShape(TidyTokens.SubCardRadius),
                            color = if (isSelected) TidyPrimaryText.copy(alpha = 0.10f) else TidySurfaceSubtle,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) TidyPrimaryText else TidyTintBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .tidyPressScale(interactionSource)
                                .clip(RoundedCornerShape(TidyTokens.SubCardRadius))
                                .semantics {
                                    role = Role.RadioButton
                                    stateDescription = if (isSelected) "Active child" else "Not selected"
                                }
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = LocalIndication.current
                                ) {
                                    haptics.tick()
                                    onSelectChild(child.id)
                                    onDismiss()
                                }
                                .testTag("switch_child_${child.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChildAvatarCircle(
                                    initial = child.displayInitial,
                                    colorHex = child.avatarColorHex,
                                    size = 42.dp,
                                    childId = child.id
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = child.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TidyNavyDeep,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${com.example.TidyTerms.TERM_AVAILABLE_SHORT} ${formatCurrencyPence(child.balancePence, currencySymbol)} · Saved ${formatCurrencyPence(child.savedGoalPence, currencySymbol)}",
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        color = TidyTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    TidyInlineStatus(
                                        label = "Active",
                                        accentColor = TidyEmeraldOnContainer
                                    )
                                }
                            }
                        }
                        }
                    }
                }

                val showCalendarTool = onOpenCalendarHistory != null
                val showSpinnerTool = !isKidLockedDevice && onOpenFairSpinner != null && children.size >= 2
                if (showCalendarTool || showSpinnerTool) {
                    Text(
                        text = "Quick Tools",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TidyTextSecondary
                    )
                    TidyChipRow(testTag = "profile_quick_tools_row") {
                        if (onOpenCalendarHistory != null) {
                            TidyFilterChip(
                                label = com.example.TidyTerms.TERM_STANDARDS_HISTORY,
                                selected = false,
                                onClick = {
                                    onDismiss()
                                    onOpenCalendarHistory()
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("profile_tool_calendar_history")
                            )
                        }
                        if (showSpinnerTool) {
                            TidyFilterChip(
                                label = "Fair Turn Spinner",
                                selected = false,
                                onClick = {
                                    onDismiss()
                                    onOpenFairSpinner()
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Casino,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("profile_tool_fair_spinner")
                            )
                        }
                    }
                }
            }

            if (!isKidLockedDevice) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = TidyTintBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(14.dp))

                if (children.isEmpty() && onAddFirstChildClick != null) {
                    Button(
                        onClick = {
                            haptics.confirm()
                            onDismiss()
                            onAddFirstChildClick()
                        },
                        shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("child_switcher_add_first_child_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Set up a new family", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                OutlinedButton(
                    onClick = {
                        haptics.tick()
                        onDismiss()
                        onOpenNearbySync()
                    },
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    border = BorderStroke(1.dp, TidyTintBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("child_switcher_nearby_sync_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        tint = TidyPrimaryText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Link this device to a family",
                        color = TidyPrimaryText,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        haptics.tick()
                        onDismiss()
                        onOpenParentMode()
                    },
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("switch_to_parent_mode_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Admin HQ & Manage Family", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
