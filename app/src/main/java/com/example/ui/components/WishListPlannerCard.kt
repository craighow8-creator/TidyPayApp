package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Toys
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.SavingsPlannerEngine
import com.example.data.WalletTransaction
import com.example.data.WishCategory
import com.example.data.WishForecast
import com.example.data.WishListItem
import com.example.data.formatCurrencyPence
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPillNeutral
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTrackNeutral
import java.util.Locale
import kotlin.math.roundToLong
import com.example.ui.theme.TidyPrimaryText
import androidx.compose.foundation.shape.CircleShape

private fun iconForWishCategory(category: WishCategory): ImageVector = when (category) {
    WishCategory.TOYS_GAMES -> Icons.Rounded.Toys
    WishCategory.TECH_GEAR -> Icons.Rounded.Headphones
    WishCategory.SPORTS_OUTDOORS -> Icons.Rounded.SportsSoccer
    WishCategory.BOOKS_CREATIVE -> Icons.AutoMirrored.Rounded.MenuBook
    WishCategory.EXPERIENCE -> Icons.Rounded.ConfirmationNumber
    WishCategory.OTHER -> Icons.Rounded.CardGiftcard
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WishListPlannerCard(
    child: ChildProfile,
    wishItems: List<WishListItem>,
    transactions: List<WalletTransaction>,
    settings: FamilySettings,
    canEdit: Boolean,
    proofStore: LocalProofStore? = null,
    proofVersion: Int = 0,
    onSaveWish: (
        wishId: String?,
        title: String,
        targetPence: Long,
        category: WishCategory,
        notes: String,
        priority: Int,
        pickedPhotoUri: Uri?,
        keepExistingPhoto: Boolean
    ) -> Unit,
    onPromoteWishToVaultGoal: (WishListItem) -> Unit,
    onToggleWishPurchased: (WishListItem) -> Unit,
    onDeleteWish: (WishListItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = settings.currencySymbol
    val haptics = rememberTidyHaptics()
    val weeklyPace = remember(child, transactions, settings) {
        SavingsPlannerEngine.estimateWeeklyPacePence(child, transactions, settings)
    }
    val forecasts = remember(wishItems, child, transactions, settings) {
        SavingsPlannerEngine.buildPlannerList(wishItems, child, transactions, settings)
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingWish by remember { mutableStateOf<WishListItem?>(null) }

    val heading = if (child.ageModeEnum == ChildAgeMode.EXPLORER) "My Dream List" else "Wish List & Planner"
    val activeCount = forecasts.count { !it.item.purchased }

    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardWhite,
        shadowElevation = TidyTokens.CardElevation,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("wish_list_planner_card")
    ) {
        Column(
            modifier = Modifier.padding(TidyTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(StatusPurpleContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = heading,
                        tint = StatusPurpleText,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = heading,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = if (weeklyPace > 0L) {
                            "Earning pace: ${formatCurrencyPence(weeklyPace, currency)}/wk"
                        } else {
                            "Save wishes and forecast weeks to goal"
                        },
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = TidyTextSecondary,
                        modifier = Modifier.testTag("wish_planner_pace_text")
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        haptics.tick()
                        showCreateDialog = true
                    },
                    enabled = canEdit,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .testTag("add_wish_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Wish")
                }
            }

            if (forecasts.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = TidySurfaceSubtle,
                    border = BorderStroke(1.dp, TidyOutlineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wish_list_empty_state")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "No wishes planned yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TidyNavyDeep
                        )
                        Text(
                            text = "Add toys, games, books, or big experiences with prices and photos to see how many weeks it will take to reach each one.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                }
            } else {
                if (activeCount > 0) {
                    Text(
                        text = "$activeCount active ${if (activeCount == 1) "wish" else "wishes"} · Promote any item to your Savings Vault goal",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = TidyTextMuted
                    )
                }

                forecasts.forEachIndexed { idx, forecast ->
                    if (idx > 0) {
                        HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.65f))
                    }
                    WishForecastRow(
                        forecast = forecast,
                        currencySymbol = currency,
                        canEdit = canEdit,
                        proofStore = proofStore,
                        proofVersion = proofVersion,
                        onPromote = { onPromoteWishToVaultGoal(forecast.item) },
                        onTogglePurchased = { onToggleWishPurchased(forecast.item) },
                        onEdit = { editingWish = forecast.item },
                        onDelete = { onDeleteWish(forecast.item) }
                    )
                }
            }
        }
    }

    if (showCreateDialog || editingWish != null) {
        WishEditorDialog(
            initial = editingWish,
            currencySymbol = currency,
            proofStore = proofStore,
            proofVersion = proofVersion,
            onDismiss = {
                showCreateDialog = false
                editingWish = null
            },
            onSave = { id, title, targetPence, category, notes, priority, pickedUri, keepPhoto ->
                onSaveWish(id, title, targetPence, category, notes, priority, pickedUri, keepPhoto)
                showCreateDialog = false
                editingWish = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WishForecastRow(
    forecast: WishForecast,
    currencySymbol: String,
    canEdit: Boolean,
    proofStore: LocalProofStore?,
    proofVersion: Int,
    onPromote: () -> Unit,
    onTogglePurchased: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val wish = forecast.item
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    val photoFile = remember(wish.id, wish.hasPhoto, proofVersion, proofStore) {
        if (wish.hasPhoto && proofStore != null) {
            proofStore.getProofFileIfExists(LocalProofStore.wishPhotoKey(wish.id))
        } else {
            null
        }
    }
    val animatedProgress by animateFloatAsState(
        targetValue = if (wish.purchased) 1f else forecast.progressFraction,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "wish_progress_${wish.id}"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("wish_item_card_${wish.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        when {
                            wish.purchased -> TidyEmeraldContainer
                            forecast.isActiveVaultGoal -> StatusSkyContainer
                            else -> StatusPurpleContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (photoFile != null) {
                    LocalProofImage(
                        file = photoFile,
                        contentDescription = wish.title,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = iconForWishCategory(wish.categoryEnum),
                        contentDescription = wish.categoryEnum.displayName,
                        tint = when {
                            wish.purchased -> TidyEmeraldOnContainer
                            forecast.isActiveVaultGoal -> StatusSkyText
                            else -> StatusPurpleText
                        },
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = wish.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (wish.purchased) TidyTextMuted else TidyTextPrimary,
                        textDecoration = if (wish.purchased) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatCurrencyPence(wish.targetPence, currencySymbol),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        fontWeight = FontWeight.ExtraBold,
                        color = TidyNavyDeep,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (forecast.isActiveVaultGoal) {
                        StatusPill(
                            label = "Active Vault Goal",
                            containerColor = TidyEmeraldContainer,
                            contentColor = TidyEmeraldOnContainer,
                            modifier = Modifier.testTag("wish_active_goal_badge_${wish.id}")
                        )
                    }
                    StatusPill(
                        label = SavingsPlannerEngine.priorityLabel(wish.priority),
                        containerColor = when (wish.priority) {
                            1 -> StatusAmberContainer
                            2 -> StatusSkyContainer
                            else -> TidyPillNeutral
                        },
                        contentColor = when (wish.priority) {
                            1 -> StatusAmberText
                            2 -> StatusSkyText
                            else -> TidyTextSecondary
                        }
                    )
                    StatusPill(
                        label = wish.categoryEnum.displayName,
                        containerColor = TidyPillNeutral,
                        contentColor = TidyTextSecondary
                    )
                }

                if (wish.notes.isNotBlank()) {
                    Text(
                        text = wish.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        LinearProgressIndicator(
            progress = { animatedProgress },
            color = when {
                wish.purchased || forecast.canAffordWithVault -> TidyEmerald
                forecast.isActiveVaultGoal -> TidyPrimaryText
                else -> StatusPurpleText
            },
            trackColor = TidyTrackNeutral,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = SavingsPlannerEngine.formatForecastLabel(forecast, currencySymbol),
                style = MaterialTheme.typography.labelMedium.tabular(),
                fontWeight = FontWeight.SemiBold,
                color = when {
                    wish.purchased || forecast.canAffordWithVault -> TidyEmeraldOnContainer
                    forecast.canAffordCombined -> TidyPrimaryText
                    else -> TidyTextSecondary
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("wish_forecast_${wish.id}")
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${(animatedProgress * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium.tabular(),
                fontWeight = FontWeight.Bold,
                color = TidyNavyDeep,
                maxLines = 1,
                softWrap = false
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!wish.purchased && !forecast.isActiveVaultGoal) {
                OutlinedButton(
                    onClick = {
                        haptics.confirm()
                        onPromote()
                    },
                    enabled = canEdit,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .testTag("wish_promote_${wish.id}")
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp), tint = TidyPrimaryText)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Make Vault Goal", color = TidyPrimaryText)
                }
            }
            OutlinedButton(
                onClick = {
                    haptics.confirm()
                    onTogglePurchased()
                },
                enabled = canEdit,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 48.dp)
                    .testTag("wish_toggle_purchased_${wish.id}")
            ) {
                Icon(
                    imageVector = if (wish.purchased) Icons.Rounded.Replay else Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (wish.purchased) TidyTextSecondary else TidyEmerald
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (wish.purchased) "Reopen" else "Got It")
            }
            IconButton(
                onClick = {
                    haptics.tick()
                    onEdit()
                },
                enabled = canEdit,
                modifier = Modifier.testTag("wish_edit_${wish.id}")
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit wish", tint = TidyPrimaryText, modifier = Modifier.size(20.dp))
            }
            IconButton(
                onClick = {
                    haptics.tick()
                    onDelete()
                },
                enabled = canEdit,
                modifier = Modifier.testTag("wish_delete_${wish.id}")
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete wish", tint = StatusCoralText, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WishEditorDialog(
    initial: WishListItem?,
    currencySymbol: String,
    proofStore: LocalProofStore?,
    proofVersion: Int,
    onDismiss: () -> Unit,
    onSave: (
        wishId: String?,
        title: String,
        targetPence: Long,
        category: WishCategory,
        notes: String,
        priority: Int,
        pickedPhotoUri: Uri?,
        keepExistingPhoto: Boolean
    ) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var targetText by remember {
        mutableStateOf(String.format(Locale.UK, "%.2f", (initial?.targetPence ?: 2500L) / 100.0))
    }
    var category by remember { mutableStateOf(initial?.categoryEnum ?: WishCategory.TOYS_GAMES) }
    var priority by remember { mutableIntStateOf(initial?.priority ?: 1) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var keepExistingPhoto by remember { mutableStateOf(initial?.hasPhoto == true) }

    val existingPhotoFile = remember(initial?.id, keepExistingPhoto, proofVersion, proofStore) {
        if (initial != null && keepExistingPhoto && proofStore != null) {
            proofStore.getProofFileIfExists(LocalProofStore.wishPhotoKey(initial.id))
        } else {
            null
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri
            keepExistingPhoto = false
        }
    }

    val haptics = rememberTidyHaptics()
    val focusManager = LocalFocusManager.current
    val parsedPence = ((targetText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
    val priceError = when {
        targetText.isNotBlank() && targetText.toDoubleOrNull() == null -> "Enter a valid number"
        targetText.isNotBlank() && parsedPence < SavingsPlannerEngine.MIN_TARGET_PENCE ->
            "Minimum price is ${formatCurrencyPence(SavingsPlannerEngine.MIN_TARGET_PENCE, currencySymbol)}"
        else -> null
    }
    val canSave = title.trim().isNotEmpty() && parsedPence >= SavingsPlannerEngine.MIN_TARGET_PENCE

    TidySheetDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) "Add to Wish List" else "Edit Wish",
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TidyTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Wish Name",
                    placeholder = "e.g., Lego Spaceship, New Scooter",
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wish_editor_title")
                )
                TidyTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = "Target Price",
                    prefix = currencySymbol,
                    placeholder = "25.00",
                    isError = priceError != null,
                    supportingText = priceError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { focusManager.clearFocus() }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wish_editor_target")
                )

                Text("Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TidyTextSecondary)
                TidyChipRow {
                    WishCategory.entries.forEach { cat ->
                        TidyFilterChip(
                            label = cat.displayName,
                            selected = category == cat,
                            onClick = { category = cat },
                            modifier = Modifier.testTag("wish_cat_${cat.name.lowercase()}")
                        )
                    }
                }

                Text("Priority", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TidyTextSecondary)
                TidyChipRow {
                    listOf(1 to "Dream", 2 to "Soon", 3 to "Later").forEach { (rank, label) ->
                        TidyFilterChip(
                            label = label,
                            selected = priority == rank,
                            onClick = { priority = rank },
                            modifier = Modifier.testTag("wish_priority_$rank")
                        )
                    }
                }

                TidyTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = "Notes (Optional)",
                    placeholder = "Colour, store, or size note",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wish_editor_notes")
                )

                // Zero-permission Android Photo Picker attachment
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (existingPhotoFile != null) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            LocalProofImage(
                                file = existingPhotoFile,
                                contentDescription = "Current wish photo",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wish_editor_photo_button")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            when {
                                pickedPhotoUri != null -> "Photo Selected ✓"
                                keepExistingPhoto -> "Change Photo"
                                else -> "Add Photo"
                            }
                        )
                    }
                    if (pickedPhotoUri != null || keepExistingPhoto) {
                        TextButton(
                            onClick = {
                                haptics.tick()
                                pickedPhotoUri = null
                                keepExistingPhoto = false
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Remove", color = StatusCoralText)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isNotEmpty()) {
                        haptics.confirm()
                        onSave(
                            initial?.id,
                            cleanTitle,
                            parsedPence.coerceAtLeast(SavingsPlannerEngine.MIN_TARGET_PENCE),
                            category,
                            notes,
                            priority,
                            pickedPhotoUri,
                            keepExistingPhoto
                        )
                    }
                },
                enabled = canSave,
                shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("wish_editor_save_button")
            ) {
                Text(if (initial == null) "Save Wish" else "Update Wish")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Cancel") }
        }
    )
}
