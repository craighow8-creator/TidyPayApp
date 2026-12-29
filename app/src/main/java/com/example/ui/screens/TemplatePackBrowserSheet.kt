package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChoreTemplate
import com.example.data.RewardTemplate
import com.example.data.StarterTemplatePacksCatalog
import com.example.data.formatCurrencyPence
import com.example.ui.components.StatusPill
import com.example.ui.components.TidyTextField
import com.example.ui.components.TidyTokens
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tidyHorizontalEdgeFade
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.TidyBlueLight
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyPrimaryText

enum class TemplatePackMode {
    CHORES,
    REWARDS
}

/**
 * Interactive Template Pack Browser bottom sheet inside Admin HQ allowing parents to preview,
 * customize individual items, and bulk-import curated age-based Chore & Reward Packs with
 * automatic case-insensitive deduplication.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatePackBrowserSheet(
    initialMode: TemplatePackMode,
    existingChoreTitles: Set<String>,
    existingRewardTitles: Set<String>,
    currencySymbol: String,
    onImportChores: (List<ChoreTemplate>) -> Unit,
    onImportRewards: (List<RewardTemplate>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    val focusManager = LocalFocusManager.current
    val packListState = rememberLazyListState()
    var activeMode by remember(initialMode) { mutableStateOf(initialMode) }
    var selectedChorePackId by remember { mutableStateOf(StarterTemplatePacksCatalog.CHORE_PACKS.first().id) }
    var selectedRewardPackId by remember { mutableStateOf(StarterTemplatePacksCatalog.REWARD_PACKS.first().id) }
    var searchQuery by remember { mutableStateOf("") }

    val normalizedExistingChores = remember(existingChoreTitles) {
        existingChoreTitles.map { it.trim().lowercase() }.toSet()
    }
    val normalizedExistingRewards = remember(existingRewardTitles) {
        existingRewardTitles.map { it.trim().lowercase() }.toSet()
    }

    val chorePack = StarterTemplatePacksCatalog.CHORE_PACKS.firstOrNull { it.id == selectedChorePackId }
        ?: StarterTemplatePacksCatalog.CHORE_PACKS.first()
    val rewardPack = StarterTemplatePacksCatalog.REWARD_PACKS.firstOrNull { it.id == selectedRewardPackId }
        ?: StarterTemplatePacksCatalog.REWARD_PACKS.first()

    val selectedPackIndex = remember(activeMode, selectedChorePackId, selectedRewardPackId) {
        if (activeMode == TemplatePackMode.CHORES) {
            StarterTemplatePacksCatalog.CHORE_PACKS.indexOfFirst { it.id == selectedChorePackId }.coerceAtLeast(0)
        } else {
            StarterTemplatePacksCatalog.REWARD_PACKS.indexOfFirst { it.id == selectedRewardPackId }.coerceAtLeast(0)
        }
    }
    LaunchedEffect(activeMode, selectedPackIndex) {
        if (reducedMotion) {
            packListState.scrollToItem(selectedPackIndex)
        } else {
            packListState.animateScrollToItem(selectedPackIndex)
        }
    }

    // Track per-template checkbox state (default checked for any non-duplicate item)
    val choreCheckedMap = remember(selectedChorePackId, normalizedExistingChores) {
        mutableStateMapOf<String, Boolean>().apply {
            chorePack.items.forEach { item ->
                this[item.id] = item.title.trim().lowercase() !in normalizedExistingChores
            }
        }
    }
    val rewardCheckedMap = remember(selectedRewardPackId, normalizedExistingRewards) {
        mutableStateMapOf<String, Boolean>().apply {
            rewardPack.items.forEach { item ->
                this[item.id] = item.title.trim().lowercase() !in normalizedExistingRewards
            }
        }
    }

    val query = searchQuery.trim().lowercase()
    val filteredChoreItems = remember(chorePack.items, query) {
        if (query.isEmpty()) chorePack.items else chorePack.items.filter { item ->
            item.title.lowercase().contains(query) ||
                item.description.lowercase().contains(query) ||
                item.scheduleType.displayName.lowercase().contains(query)
        }
    }
    val filteredRewardItems = remember(rewardPack.items, query) {
        if (query.isEmpty()) rewardPack.items else rewardPack.items.filter { item ->
            item.title.lowercase().contains(query) ||
                item.description.lowercase().contains(query) ||
                item.category.displayName.lowercase().contains(query)
        }
    }

    val selectedChores = chorePack.items.filter { item ->
        choreCheckedMap[item.id] == true && item.title.trim().lowercase() !in normalizedExistingChores
    }
    val selectedRewards = rewardPack.items.filter { item ->
        rewardCheckedMap[item.id] == true && item.title.trim().lowercase() !in normalizedExistingRewards
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 640.dp,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = TidyCardWhite,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("template_pack_browser_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            // Header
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
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(TidyBlueLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = TidyPrimaryText, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            text = "Starter Template Packs",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = TidyNavyDeep,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Pick an age pack & customize items before adding",
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                }
                IconButton(onClick = {
                    haptics.tick()
                    onDismiss()
                }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Template Packs", tint = TidyTextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val isFilteredEmpty = (activeMode == TemplatePackMode.CHORES && filteredChoreItems.isEmpty()) ||
                (activeMode == TemplatePackMode.REWARDS && filteredRewardItems.isEmpty())

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .testTag("template_pack_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 6.dp)
            ) {
                item(key = "mode_switcher") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ModePillButton(
                            label = "Chore Packs (${StarterTemplatePacksCatalog.CHORE_PACKS.size})",
                            selected = activeMode == TemplatePackMode.CHORES,
                            onClick = {
                                haptics.tick()
                                activeMode = TemplatePackMode.CHORES
                            },
                            testTag = "template_mode_chores",
                            modifier = Modifier.weight(1f)
                        )
                        ModePillButton(
                            label = "${com.example.TidyTerms.TERM_REWARDS} (${StarterTemplatePacksCatalog.REWARD_PACKS.size})",
                            selected = activeMode == TemplatePackMode.REWARDS,
                            onClick = {
                                haptics.tick()
                                activeMode = TemplatePackMode.REWARDS
                            },
                            testTag = "template_mode_rewards",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "pack_selector_strip") {
                    LazyRow(
                        state = packListState,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .tidyHorizontalEdgeFade(
                                showStartFade = packListState.canScrollBackward,
                                showEndFade = packListState.canScrollForward
                            )
                    ) {
                        if (activeMode == TemplatePackMode.CHORES) {
                            items(StarterTemplatePacksCatalog.CHORE_PACKS, key = { it.id }) { pack ->
                                PackSelectorChip(
                                    title = pack.title,
                                    badge = pack.badgeLabel,
                                    selected = pack.id == selectedChorePackId,
                                    onClick = {
                                        haptics.tick()
                                        selectedChorePackId = pack.id
                                    },
                                    testTag = "template_pack_chip_${pack.id}"
                                )
                            }
                        } else {
                            items(StarterTemplatePacksCatalog.REWARD_PACKS, key = { it.id }) { pack ->
                                PackSelectorChip(
                                    title = pack.title,
                                    badge = pack.badgeLabel,
                                    selected = pack.id == selectedRewardPackId,
                                    onClick = {
                                        haptics.tick()
                                        selectedRewardPackId = pack.id
                                    },
                                    testTag = "template_pack_chip_${pack.id}"
                                )
                            }
                        }
                    }
                }

                item(key = "search_bar") {
                    TidyTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = "",
                        placeholder = if (activeMode == TemplatePackMode.CHORES) "Search chores in pack…" else "Search rewards in pack…",
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = TidyTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = {
                                        haptics.tick()
                                        searchQuery = ""
                                    },
                                    modifier = Modifier.testTag("template_pack_search_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = TidyTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else null,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("template_pack_search_input")
                    )
                }

                item(key = "pack_subtitle") {
                    Text(
                        text = if (activeMode == TemplatePackMode.CHORES) chorePack.subtitle else rewardPack.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isFilteredEmpty) {
                    item(key = "empty_search_state") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = TidySurfaceSubtle,
                            border = BorderStroke(1.dp, TidyOutlineSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("template_pack_empty_search_state")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = TidyTextMuted,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "No matches for \"${searchQuery.trim()}\"",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TidyNavyDeep
                                )
                                Text(
                                    text = "Try another keyword or clear the filter to view all items.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyTextSecondary
                                )
                                TextButton(
                                    onClick = {
                                        haptics.tick()
                                        searchQuery = ""
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Clear search", color = TidyPrimaryText, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else if (activeMode == TemplatePackMode.CHORES) {
                    items(filteredChoreItems, key = { it.id }) { item ->
                        val isDuplicate = item.title.trim().lowercase() in normalizedExistingChores
                        val checked = choreCheckedMap[item.id] == true && !isDuplicate
                        TemplateItemRow(
                            title = item.title,
                            description = item.description,
                            priceLabel = formatCurrencyPence(item.rewardPence, currencySymbol),
                            metaLabel = "${item.estimatedMinutes}m · ${item.scheduleType.displayName}",
                            isDuplicate = isDuplicate,
                            checked = checked,
                            onToggle = {
                                if (!isDuplicate) {
                                    haptics.tick()
                                    choreCheckedMap[item.id] = !checked
                                }
                            },
                            testTag = "template_item_${item.id}"
                        )
                    }
                } else {
                    items(filteredRewardItems, key = { it.id }) { item ->
                        val isDuplicate = item.title.trim().lowercase() in normalizedExistingRewards
                        val checked = rewardCheckedMap[item.id] == true && !isDuplicate
                        TemplateItemRow(
                            title = item.title,
                            description = item.description,
                            priceLabel = formatCurrencyPence(item.costPence, currencySymbol),
                            metaLabel = item.category.displayName,
                            isDuplicate = isDuplicate,
                            checked = checked,
                            onToggle = {
                                if (!isDuplicate) {
                                    haptics.tick()
                                    rewardCheckedMap[item.id] = !checked
                                }
                            },
                            testTag = "template_item_${item.id}"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = TidyOutlineSubtle)
            Spacer(modifier = Modifier.height(10.dp))

            val countToAdd = if (activeMode == TemplatePackMode.CHORES) selectedChores.size else selectedRewards.size
            val ctaLabel = when {
                countToAdd == 0 -> "All Items Already Added"
                activeMode == TemplatePackMode.CHORES -> "Add $countToAdd ${if (countToAdd == 1) "Chore" else "Chores"} to Board"
                else -> "Add $countToAdd ${if (countToAdd == 1) "Reward" else "Rewards"} to Shop"
            }

            Button(
                onClick = {
                    haptics.confirm()
                    if (activeMode == TemplatePackMode.CHORES) {
                        onImportChores(selectedChores)
                    } else {
                        onImportRewards(selectedRewards)
                    }
                    onDismiss()
                },
                enabled = countToAdd > 0,
                shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                contentPadding = TidyTokens.ButtonPadding,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(bottom = 12.dp)
                    .testTag("template_pack_import_button")
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(ctaLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ModePillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else TidySurfaceSubtle,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else TidyOutlineSubtle),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else TidyTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PackSelectorChip(
    title: String,
    badge: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) TidyBlueLight else TidySurfaceSubtle,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) TidyPrimaryText else TidyOutlineSubtle),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected) TidyPrimaryText else TidyNavyDeep
            )
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) TidyPrimaryText else TidyTextMuted
            )
        }
    }
}

@Composable
private fun TemplateItemRow(
    title: String,
    description: String,
    priceLabel: String,
    metaLabel: String,
    isDuplicate: Boolean,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (checked) TidyBlueLight.copy(alpha = 0.45f) else TidySurfaceSubtle,
        border = BorderStroke(1.dp, if (checked) TidyPrimaryText.copy(alpha = 0.35f) else TidyOutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !isDuplicate, onClick = onToggle)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked || isDuplicate,
                onCheckedChange = { if (!isDuplicate) onToggle() },
                enabled = !isDuplicate,
                colors = CheckboxDefaults.colors(
                    checkedColor = if (isDuplicate) TidyEmerald else MaterialTheme.colorScheme.primary,
                    checkmarkColor = if (isDuplicate) Color.White else MaterialTheme.colorScheme.onPrimary
                )
            )
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isDuplicate) TidyTextMuted else TidyNavyDeep,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = priceLabel,
                        containerColor = TidyEmeraldContainer,
                        contentColor = TidyEmeraldOnContainer
                    )
                    if (isDuplicate) {
                        StatusPill(
                            label = "Already Added",
                            containerColor = StatusAmberContainer,
                            contentColor = StatusAmberText
                        )
                    } else {
                        StatusPill(
                            label = metaLabel,
                            containerColor = StatusPurpleContainer,
                            contentColor = StatusPurpleText
                        )
                    }
                }
            }
        }
    }
}
