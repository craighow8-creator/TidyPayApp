package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.ChildProfile
import com.example.ui.components.ChildAvatarCircle
import com.example.ui.components.LocalProofImage
import com.example.ui.components.TidySheetDialog
import com.example.ui.components.TidyTokens
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import java.io.File
import com.example.ui.theme.TidyPrimaryText

@Composable
internal fun KidDeviceLockdownSheet(
    children: List<ChildProfile>,
    deviceOwnerChildId: String,
    onSetDeviceOwnerChild: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberTidyHaptics()
    TidySheetDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("kid_device_lockdown_sheet"),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Kid-Device Lockdown",
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Assign this phone or tablet to one child to hide siblings and all Admin HQ buttons.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val sharedSelected = deviceOwnerChildId.isBlank()
                Surface(
                    shape = RoundedCornerShape(TidyTokens.SubCardRadius),
                    color = if (sharedSelected) TidyPrimaryText.copy(alpha = 0.10f) else TidySurfaceSubtle,
                    border = BorderStroke(1.dp, if (sharedSelected) TidyPrimaryText else TidyTintBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(TidyTokens.SubCardRadius))
                        .clickable {
                            haptics.tick()
                            onSetDeviceOwnerChild("")
                        }
                        .testTag("sheet_device_lockdown_shared")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = sharedSelected, onClick = {
                            haptics.tick()
                            onSetDeviceOwnerChild("")
                        })
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Shared Family Device",
                                style = MaterialTheme.typography.titleSmall,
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

                children.forEach { child ->
                    val isSelected = deviceOwnerChildId == child.id
                    Surface(
                        shape = RoundedCornerShape(TidyTokens.SubCardRadius),
                        color = if (isSelected) TidyPrimaryText.copy(alpha = 0.10f) else TidySurfaceSubtle,
                        border = BorderStroke(1.dp, if (isSelected) TidyPrimaryText else TidyTintBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(TidyTokens.SubCardRadius))
                            .clickable {
                                haptics.tick()
                                onSetDeviceOwnerChild(child.id)
                            }
                            .testTag("sheet_device_lockdown_${child.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = isSelected, onClick = {
                                haptics.tick()
                                onSetDeviceOwnerChild(child.id)
                            })
                            Spacer(modifier = Modifier.width(6.dp))
                            ChildAvatarCircle(
                                initial = child.displayInitial,
                                colorHex = child.avatarColorHex,
                                size = 34.dp,
                                childId = child.id
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Lock to ${child.name}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TidyNavyDeep
                                )
                                Text(
                                    text = "Hides siblings, sync & Admin HQ buttons",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyTextSecondary
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TidySurfaceSubtle,
                    border = BorderStroke(1.dp, TidyTintBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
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
                            text = "How to unlock Admin HQ when locked: long-press the child's circular profile photo on the top right of Home.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("kid_device_lockdown_done_button")
            ) {
                Text("Done", fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProofZoomViewerSheet(
    caption: String,
    file: File,
    onDismiss: () -> Unit
) {
    val zoomSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = zoomSheetState,
        sheetMaxWidth = 640.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = TidyCardWhite,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = TidyOutlineSubtle) },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = Modifier.testTag("proof_zoom_viewer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TidyNavyDeep,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_proof_zoom_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close proof preview", tint = TidyNavyDeep)
                }
            }
            var scale by remember(file.absolutePath) { mutableFloatStateOf(1f) }
            var offset by remember(file.absolutePath) { mutableStateOf(Offset.Zero) }
            val transformState = rememberTransformableState { zoomChange, panChange, _ ->
                val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                scale = nextScale
                offset = if (nextScale > 1f) offset + panChange else Offset.Zero
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(TidySurfaceSubtle)
                    .clipToBounds()
                    .pointerInput(file.absolutePath) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            }
                        )
                    }
                    .transformable(state = transformState),
                contentAlignment = Alignment.Center
            ) {
                LocalProofImage(
                    file = file,
                    contentDescription = caption,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            }
            Text(
                text = "Pinch or double-tap to zoom",
                style = MaterialTheme.typography.labelSmall,
                color = TidyTextSecondary
            )
        }
    }
}

@Composable
internal fun InlineProofThumbnailTile(
    label: String,
    file: File,
    contentDescription: String,
    height: Dp,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(TidySurfaceSubtle)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag)
    ) {
        LocalProofImage(
            file = file,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize()
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color(0xCC17182B),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Surface(
            shape = CircleShape,
            color = Color(0xB817182B),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .size(26.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.ZoomIn,
                    contentDescription = "Zoom $label photo",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
internal fun TemplatePackBannerCard(
    title: String,
    subtitle: String,
    ctaLabel: String,
    onClick: () -> Unit,
    testTag: String
) {
    val isLargeFont = LocalDensity.current.fontScale >= 1.25f
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StatusPurpleContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, TidyPrimaryText.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            val stackCta = maxWidth < 340.dp || isLargeFont
            if (stackCta) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(TidyCardWhite),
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
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Button(
                        onClick = onClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag(testTag)
                    ) {
                        Text(ctaLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(TidyCardWhite),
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
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TidyNavyDeep
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(testTag)
                    ) {
                        Text(ctaLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
