package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.ChildProfile
import com.example.data.NearbyUiState
import com.example.data.PairedDevice
import com.example.data.PayoutSchedule
import com.example.data.StandardPeriod
import com.example.data.StandardTimeWindowEngine
import com.example.data.TidyPayEconomics
import com.example.data.cloud.CloudSessionState
import com.example.data.cloud.ResetHouseholdUiState
import com.example.data.formatCurrencyPence
import com.example.data.formatSignedCurrencyPence
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.ChildAvatarCircle
import com.example.ui.components.CollapsibleSettingsHeader
import com.example.ui.components.TidyCard
import com.example.ui.components.TidyChipRow
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidySectionHeader
import com.example.ui.components.TidySwitch
import com.example.ui.components.TidyTextField
import com.example.ui.components.blockBottomSheetNestedScroll
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.components.tabular
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyHairline
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HouseholdSettingsSheet(
    data: TidyPayDashboardData,
    deviceOwnerChildId: String,
    proofStorageBytes: Long,
    driveBackupBusy: Boolean,
    nearbyState: NearbyUiState,
    onDismiss: () -> Unit,
    onEditChild: (ChildProfile) -> Unit,
    onDeleteChild: (ChildProfile) -> Unit,
    onOpenAddChild: () -> Unit,
    onUpdateHouseholdConfig: (Long, Long, PayoutSchedule, Long) -> Unit,
    onSelectSchoolCalendarRegion: (String) -> Unit,
    onAddCustomInsetDate: (String) -> Unit,
    onRemoveCustomInsetDate: (String) -> Unit,
    onSaveReminders: (Boolean, Long, Long, Boolean) -> Unit,
    onSaveSmartReminders: ((Boolean, Long, Long, Boolean, Boolean, Boolean, Boolean, Long, Long, List<String>) -> Unit)?,
    onSendTestReminder: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSaveAllowancePack: (Boolean, Long, Boolean, Long) -> Unit,
    onDistributeAllowanceNow: () -> Unit,
    onSaveAutoPayday: (Boolean, Int, Int) -> Unit,
    onSetChildCustomWeeklyAllowance: (ChildProfile, Long) -> Unit,
    onUpdateMoneyRules: (Int, Int, Int, Int, Int) -> Unit,
    onSaveSharedFamilyGoal: (String, Long, Boolean) -> Unit,
    onParentBoostSharedGoal: (Long) -> Unit,
    onCelebrateResetSharedGoal: (Boolean) -> Unit,
    onAddBehaviorPreset: (String, Long, Boolean) -> Unit,
    onDeleteBehaviorPreset: (String) -> Unit,
    onOpenNearbyPairing: (PairedDevice?) -> Unit,
    onToggleRemoteResetArmed: (String, Boolean) -> Unit,
    onTriggerImmediateRemoteReset: (PairedDevice) -> Unit,
    onRemovePairedDevice: (String) -> Unit,
    onSetDeviceOwnerChild: (String) -> Unit,
    onToggleCloudBackup: (Boolean) -> Unit,
    onToggleCloudAutoSync: (Boolean) -> Unit,
    onBackupToDriveNow: () -> Unit,
    onRestoreFromDrive: () -> Unit,
    onExportLocalVault: () -> Unit,
    onImportLocalVault: () -> Unit,
    onToggleBiometricUnlock: (Boolean) -> Unit,
    onRegenerateRecoveryCode: () -> Unit,
    onUpdatePin: (String) -> Unit,
    onRunDailyResetNow: () -> Unit,
    onClearProofPhotos: () -> Unit,
    onOpenFeedbackSheet: () -> Unit,
    onReplayHomeTour: () -> Unit = {},
    onReplayAdminTour: () -> Unit = {},
    hasPendingSetupRecoveryCode: Boolean = false,
    onViewPendingRecoveryCode: () -> Unit = {},
    onExitParentMode: () -> Unit,
    onResetAllFamilyData: () -> Unit,
    resetHouseholdUiState: ResetHouseholdUiState = ResetHouseholdUiState.Idle,
    onClearResetHouseholdError: () -> Unit = {},
    onResetHouseholdWithOptions: (CredentialManager, Boolean, () -> Unit) -> Unit = { _, _, onDone ->
        onDone()
        onResetAllFamilyData()
    },
    cloudSession: CloudSessionState = CloudSessionState(),
    onCloudSignInSuccess: () -> Unit = {},
    onCloudSignInError: (String) -> Unit = {},
    onMigrateLocalToCloud: () -> Unit = {},
    onSyncCloudNow: () -> Unit = {},
    onCreateCloudInvite: (role: String, childId: String, childName: String) -> Unit = { _, _, _ -> },
    onRevokeCloudInvite: (code: String) -> Unit = {},
    onRevokeCloudMember: ((uid: String) -> Unit)? = null,
    onJoinCloudWithCode: (code: String) -> Unit = {},
    onSignOutCloud: (CredentialManager) -> Unit = {},
    initialCategory: HouseholdSettingsCategory = HouseholdSettingsCategory.ESSENTIALS,
    autoOpenInviteChildId: String? = null,
    onConsumeAutoOpenInvite: () -> Unit = {},
    onEnableCloudAndCreateInvite: (role: String, childId: String, childName: String) -> Unit = onCreateCloudInvite,
    onUpdateHouseholdProfile: ((familyName: String, currencySymbol: String) -> Unit)? = null
) {
    val currency = data.settings.currencySymbol
    val haptics = rememberTidyHaptics()
    val isLargeFont = LocalDensity.current.fontScale >= 1.25f
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var pinSavedFeedback by remember { mutableStateOf(false) }
    var budgetText by remember(data.settings.weeklyBudgetPence) {
        mutableStateOf(String.format(Locale.UK, "%.2f", data.settings.weeklyBudgetPence / 100.0))
    }
    var unlockDays by remember(data.settings.standardsUnlockDays) { mutableLongStateOf(data.settings.standardsUnlockDays) }
    var payoutSchedule by remember(data.settings.payoutSchedule) { mutableStateOf(data.settings.payoutScheduleEnum) }
    var newPresetLabel by remember { mutableStateOf("") }
    var newPresetAmount by remember { mutableStateOf("0.50") }
    var newPresetPositive by remember { mutableStateOf(true) }
    var presetError by remember { mutableStateOf<String?>(null) }

    BackHandler { onDismiss() }

    Surface(
        color = TidyCanvas,
        modifier = Modifier
            .fillMaxSize()
            .testTag("household_settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Surface(
                color = TidyCardWhite,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .heightIn(min = 56.dp)
                        .padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_household_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Admin HQ",
                            tint = TidyNavyDeep
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Household Settings",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TidyNavyDeep,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = data.settings.familyName.ifBlank { "Family rules, security & devices" },
                            style = MaterialTheme.typography.bodySmall,
                            color = TidyTextSecondary
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = TidyHairline)

            var selectedSettingsCategory by rememberSaveable(initialCategory) { mutableStateOf(initialCategory) }
            val settingsListState = rememberLazyListState()
            var pinExpanded by rememberSaveable(selectedSettingsCategory) {
                mutableStateOf(false)
            }
            var pendingScrollToPin by remember { mutableStateOf(false) }
            var pendingInviteChildId by remember(autoOpenInviteChildId) {
                mutableStateOf(autoOpenInviteChildId)
            }
            LaunchedEffect(pendingScrollToPin, selectedSettingsCategory) {
                if (pendingScrollToPin) {
                    pinExpanded = true
                    val targetIdx = settingsListState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.key == "settings_change_pin" }?.index
                    if (targetIdx != null) {
                        settingsListState.animateScrollToItem(targetIdx)
                    } else if (selectedSettingsCategory == HouseholdSettingsCategory.MORE) {
                        settingsListState.animateScrollToItem(if (hasPendingSetupRecoveryCode) 3 else 2)
                    } else {
                        val lastIdx = (settingsListState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                        settingsListState.animateScrollToItem(lastIdx)
                    }
                    pendingScrollToPin = false
                }
            }
            LaunchedEffect(autoOpenInviteChildId) {
                if (autoOpenInviteChildId != null) {
                    selectedSettingsCategory = HouseholdSettingsCategory.DEVICES
                    pendingInviteChildId = autoOpenInviteChildId
                    val targetChild = data.children.firstOrNull { it.id == autoOpenInviteChildId }
                    if (cloudSession.isSignedIn && targetChild != null) {
                        onEnableCloudAndCreateInvite("child", targetChild.id, targetChild.name)
                    }
                }
            }
            LaunchedEffect(selectedSettingsCategory) {
                settingsListState.scrollToItem(0)
            }

            // Sticky Category Filter Strip — turns 16 settings cards into focused 1-tap sections
            Surface(
                color = TidyCardWhite,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    TidyChipRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("household_settings_category_bar")
                    ) {
                        HouseholdSettingsCategory.entries.forEach { category ->
                            TidyFilterChip(
                                selected = selectedSettingsCategory == category,
                                onClick = { selectedSettingsCategory = category },
                                label = category.label,
                                modifier = Modifier.testTag(category.testTag)
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = TidyHairline)
                }
            }

            val showEssentials = selectedSettingsCategory == HouseholdSettingsCategory.ESSENTIALS || selectedSettingsCategory == HouseholdSettingsCategory.ALL
            val showMoney = selectedSettingsCategory == HouseholdSettingsCategory.MONEY || selectedSettingsCategory == HouseholdSettingsCategory.ALL
            val showDevices = selectedSettingsCategory == HouseholdSettingsCategory.DEVICES || selectedSettingsCategory == HouseholdSettingsCategory.ALL
            val showMore = selectedSettingsCategory == HouseholdSettingsCategory.MORE || selectedSettingsCategory == HouseholdSettingsCategory.ALL

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    state = settingsListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 620.dp)
                        .testTag("household_settings_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                // ==================== ESSENTIALS: Child Profiles, Budget & Pay Gate, School Calendar, Reminders ====================
                if (showEssentials) {
                    if (onUpdateHouseholdProfile != null) {
                        item(key = "settings_household_profile") {
                            var familyNameDraft by remember(data.settings.familyName) {
                                mutableStateOf(data.settings.familyName)
                            }
                            var currencyDraft by remember(data.settings.currencySymbol) {
                                mutableStateOf(data.settings.currencySymbol.ifBlank { "£" })
                            }
                            val dirty = familyNameDraft.trim() != data.settings.familyName.trim() ||
                                currencyDraft != data.settings.currencySymbol.ifBlank { "£" }
                            TidyCard(modifier = Modifier.testTag("settings_household_profile_card")) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        text = "Household Name & Currency",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TidyNavyDeep
                                    )
                                    TidyTextField(
                                        value = familyNameDraft,
                                        onValueChange = { familyNameDraft = it },
                                        label = "Family name",
                                        placeholder = "My Family",
                                        modifier = Modifier.fillMaxWidth().testTag("settings_family_name_input")
                                    )
                                    TidyChipRow {
                                        listOf("£" to "£ GBP", "$" to "$ USD", "€" to "€ EUR").forEach { (sym, label) ->
                                            TidyFilterChip(
                                                selected = currencyDraft == sym,
                                                onClick = { currencyDraft = sym },
                                                label = label,
                                                modifier = Modifier.testTag("settings_currency_$sym")
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            haptics.confirm()
                                            onUpdateHouseholdProfile(familyNameDraft.trim(), currencyDraft)
                                        },
                                        enabled = dirty && familyNameDraft.trim().isNotEmpty(),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("save_household_profile_button")
                                    ) {
                                        Text("Save Household", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                    item(key = "settings_children_header") {
                        TidySectionHeader(
                            title = "Child Profiles (${data.children.size})",
                            subtitle = "Edit savings goals, bedtime windows, avatar colours, or add another child"
                        )
                    }

                    items(data.children, key = { "settings_child_${it.id}" }) { child ->
                        TidyCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                ChildAvatarCircle(
                                    initial = child.displayInitial,
                                    colorHex = child.avatarColorHex,
                                    size = 40.dp,
                                    childId = child.id
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(child.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    val goalSummary = if (child.savingsGoalName.isNotBlank()) {
                                        "Goal: ${child.savingsGoalName} (${formatCurrencyPence(child.savingsGoalTargetPence, currency)})"
                                    } else {
                                        "Savings Target ${formatCurrencyPence(child.savingsGoalTargetPence, currency)}"
                                    }
                                    Text(
                                        "Wallet ${formatCurrencyPence(child.balancePence, currency)} · $goalSummary",
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        color = TidyTextSecondary
                                    )
                                    val resolvedSchedule = StandardTimeWindowEngine.resolveSchedule(child)
                                    val eveningLabel = StandardTimeWindowEngine.formatMinuteOfDay(resolvedSchedule.eveningStartMinute)
                                    val modeSuffix = if (resolvedSchedule.isCustom) "Custom" else "${child.ageModeEnum.shortLabel} default"
                                    Text(
                                        text = "${StandardPeriod.EVENING.displayName} unlocks at $eveningLabel · $modeSuffix",
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = TidyTextMuted,
                                        modifier = Modifier.testTag("parent_child_schedule_summary_${child.id}")
                                    )
                                }
                                IconButton(onClick = { onEditChild(child) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit child", tint = TidyPrimaryText)
                                }
                                if (data.children.size > 1) {
                                    IconButton(onClick = { onDeleteChild(child) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete child", tint = StatusCoralText)
                                    }
                                }
                            }
                        }
                    }

                    item(key = "settings_add_child_btn") {
                        Button(
                            onClick = onOpenAddChild,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("parent_add_child_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Child Profile", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Budget Cap & Pay Gate appears once in Money & Rules (and All)
                if (showMoney) {
                    item(key = "settings_budget_gate_card") {
                        var budgetExpanded by rememberSaveable(selectedSettingsCategory) {
                            mutableStateOf(false)
                        }
                        TidyCard(modifier = Modifier.testTag("settings_budget_gate_card")) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CollapsibleSettingsHeader(
                                    title = "Budget Cap & Pay Gate",
                                    subtitle = "Cap ${formatCurrencyPence(data.settings.weeklyBudgetPence, currency)} · ${unlockDays}d gate · ${payoutSchedule.shortLabel}",
                                    icon = Icons.Rounded.Tune,
                                    iconTint = TidyEmerald,
                                    iconBg = TidyEmeraldContainer,
                                    expanded = budgetExpanded,
                                    onToggle = { budgetExpanded = !budgetExpanded },
                                    testTag = "settings_budget_gate_toggle"
                                )
                                AnimatedVisibility(visible = budgetExpanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        TidyTextField(
                                            value = budgetText,
                                            onValueChange = { budgetText = it },
                                            label = "Weekly Cap",
                                            prefix = currency,
                                            placeholder = "20.00",
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            "Standards Pay Gate: $unlockDays days to unlock cashout",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TidyTextSecondary
                                        )
                                        TidyChipRow {
                                            listOf(3L, 4L, 5L, 6L, 7L).forEach { d ->
                                                TidyFilterChip(
                                                    selected = unlockDays == d,
                                                    onClick = {
                                                        haptics.tick()
                                                        unlockDays = d
                                                    },
                                                    label = "${d}d"
                                                )
                                            }
                                        }
                                        Text("Payout Schedule", style = MaterialTheme.typography.labelLarge, color = TidyTextSecondary)
                                        PayoutScheduleGrid(
                                            selected = payoutSchedule,
                                            onSelect = { payoutSchedule = it }
                                        )
                                        Text(
                                            text = TidyPayEconomics.paydayScheduleSubtitle(payoutSchedule),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TidyTextSecondary
                                        )
                                        Button(
                                            onClick = {
                                                val capPence = ((budgetText.toDoubleOrNull() ?: 20.0) * 100.0).roundToLong().coerceAtLeast(100L)
                                                onUpdateHouseholdConfig(capPence, unlockDays, payoutSchedule, data.settings.pointsPerPound)
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_household_rules_button")
                                        ) { Text("Save Rules") }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showEssentials) {
                    item(key = "settings_school_calendar") {
                        SchoolCalendarSettingsCard(
                            settings = data.settings,
                            dayCalendarContext = data.dayCalendarContext,
                            todayIsoDate = data.todayIsoDate,
                            onSelectRegion = onSelectSchoolCalendarRegion,
                            onAddInsetDate = onAddCustomInsetDate,
                            onRemoveInsetDate = onRemoveCustomInsetDate
                        )
                    }

                    item(key = "settings_smart_reminders") {
                        SmartRemindersCard(
                            settings = data.settings,
                            children = data.children,
                            onSaveReminders = onSaveReminders,
                            onSaveSmartReminders = onSaveSmartReminders,
                            onSendTestReminder = onSendTestReminder,
                            onShowMessage = onShowMessage,
                            initialExpanded = false
                        )
                    }
                }

                // ==================== MONEY & RULES: Allowance, Buckets & Interest, Shared Goal, Behaviour Presets ====================
                if (showMoney) {
                    item(key = "settings_allowance_pack") {
                        AllowancePackSettingsCard(
                            settings = data.settings,
                            children = data.children,
                            onSaveAllowance = onSaveAllowancePack,
                            onDistributeNow = onDistributeAllowanceNow,
                            onSaveAutoPayday = onSaveAutoPayday,
                            onSetChildCustomAllowance = onSetChildCustomWeeklyAllowance,
                            initialExpanded = false
                        )
                    }

                    item(key = "settings_money_rules") {
                        MoneyRulesSettingsCard(
                            settings = data.settings,
                            onSave = onUpdateMoneyRules
                        )
                    }

                    item(key = "settings_shared_family_goal") {
                        SharedFamilyGoalSettingsCard(
                            settings = data.settings,
                            children = data.children,
                            transactions = data.transactions,
                            onSaveGoal = onSaveSharedFamilyGoal,
                            onParentBoost = onParentBoostSharedGoal,
                            onCelebrateAndReset = onCelebrateResetSharedGoal
                        )
                    }

                    item(key = "settings_behaviour_presets") {
                            var presetsExpanded by rememberSaveable(selectedSettingsCategory) {
                                mutableStateOf(false)
                            }
                            TidyCard(modifier = Modifier.testTag("settings_behaviour_presets_card")) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CollapsibleSettingsHeader(
                                    title = "Behaviour Presets",
                                    subtitle = "One-tap bonuses & penalties (${data.behaviorPresets.size} saved)",
                                    icon = Icons.Rounded.Star,
                                    iconTint = StatusAmberText,
                                    iconBg = StatusAmberContainer,
                                    expanded = presetsExpanded,
                                    onToggle = { presetsExpanded = !presetsExpanded },
                                    testTag = "settings_behaviour_presets_toggle"
                                )
                                AnimatedVisibility(visible = presetsExpanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        val bonusPenaltyContent: @Composable (Modifier) -> Unit = { m ->
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (newPresetPositive) TidyEmerald else TidySurfaceSubtle,
                                                modifier = m
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { newPresetPositive = true }
                                                    .testTag("preset_toggle_bonus")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(vertical = 11.dp, horizontal = 8.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (newPresetPositive) {
                                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                    }
                                                    Text(
                                                        "+ Bonus",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (newPresetPositive) Color.White else TidyTextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                        val penaltyToggleContent: @Composable (Modifier) -> Unit = { m ->
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (!newPresetPositive) MaterialTheme.colorScheme.error else TidySurfaceSubtle,
                                                modifier = m
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { newPresetPositive = false }
                                                    .testTag("preset_toggle_penalty")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(vertical = 11.dp, horizontal = 8.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (!newPresetPositive) {
                                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onError, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                    }
                                                    Text(
                                                        "- Penalty",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (!newPresetPositive) MaterialTheme.colorScheme.onError else TidyTextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                        if (isLargeFont) {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                bonusPenaltyContent(Modifier.fillMaxWidth())
                                                penaltyToggleContent(Modifier.fillMaxWidth())
                                            }
                                        } else {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                bonusPenaltyContent(Modifier.weight(1f))
                                                penaltyToggleContent(Modifier.weight(1f))
                                            }
                                        }
                                        if (isLargeFont) {
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                TidyTextField(
                                                    value = newPresetLabel,
                                                    onValueChange = {
                                                        newPresetLabel = it
                                                        presetError = null
                                                    },
                                                    label = "Label",
                                                    placeholder = "e.g., Great kindness",
                                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                TidyTextField(
                                                    value = newPresetAmount,
                                                    onValueChange = {
                                                        newPresetAmount = it
                                                        presetError = null
                                                    },
                                                    label = "Amount",
                                                    prefix = currency,
                                                    placeholder = "0.50",
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        } else {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                TidyTextField(
                                                    value = newPresetLabel,
                                                    onValueChange = {
                                                        newPresetLabel = it
                                                        presetError = null
                                                    },
                                                    label = "Label",
                                                    placeholder = "e.g., Great kindness",
                                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                                    modifier = Modifier.weight(1.4f)
                                                )
                                                TidyTextField(
                                                    value = newPresetAmount,
                                                    onValueChange = {
                                                        newPresetAmount = it
                                                        presetError = null
                                                    },
                                                    label = "Amount",
                                                    prefix = currency,
                                                    placeholder = "0.50",
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    modifier = Modifier.weight(0.95f)
                                                )
                                            }
                                        }
                                        presetError?.let { err ->
                                            Text(err, style = MaterialTheme.typography.bodySmall, color = StatusCoralText)
                                        }
                                        Button(
                                            onClick = {
                                                val pence = ((newPresetAmount.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
                                                when {
                                                    newPresetLabel.isBlank() -> presetError = "Enter a short label for this preset."
                                                    pence <= 0L -> presetError = "Enter an amount greater than 0."
                                                    else -> {
                                                        onAddBehaviorPreset(newPresetLabel.trim(), pence, newPresetPositive)
                                                        newPresetLabel = ""
                                                        presetError = null
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (newPresetPositive) TidyEmerald else MaterialTheme.colorScheme.error,
                                                contentColor = if (newPresetPositive) Color.White else MaterialTheme.colorScheme.onError
                                            ),
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        ) { Text(if (newPresetPositive) "Add Bonus Preset" else "Add Penalty Preset") }

                                        if (data.behaviorPresets.isNotEmpty()) {
                                            HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.6f))
                                            data.behaviorPresets.forEach { preset ->
                                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        "${preset.label} (${formatSignedCurrencyPence(preset.amountPence, currency)})",
                                                        style = MaterialTheme.typography.bodyMedium.tabular(),
                                                        color = if (preset.positive) TidyEmeraldOnContainer else StatusCoralText,
                                                        fontWeight = FontWeight.Medium,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    IconButton(onClick = { onDeleteBehaviorPreset(preset.id) }) {
                                                        Icon(Icons.Rounded.Close, contentDescription = "Remove preset", tint = StatusCoralText, modifier = Modifier.size(18.dp))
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

                // ==================== DEVICES & SYNC: Cloud Sync, Linked Devices, Kid-Device Lockdown, Backups ====================
                if (showDevices) {
                    if (pendingInviteChildId != null && !cloudSession.isSignedIn) {
                        val inviteTargetName = data.children
                            .firstOrNull { it.id == pendingInviteChildId }
                            ?.name
                            ?.ifBlank { "your child" }
                            ?: "your child"
                        item(key = "settings_pair_child_hint") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = StatusPurpleContainer,
                                border = BorderStroke(1.dp, TidyTintBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pair_child_signin_hint")
                            ) {
                                Text(
                                    text = "Sign in with Google below to generate a QR invite for $inviteTargetName's phone, or pair offline via Nearby Sync.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TidyNavyDeep,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    item(key = "settings_cloud_sync") {
                        CloudSyncSettingsCard(
                            cloudSession = cloudSession,
                            children = data.children,
                            familyName = data.settings.familyName,
                            onGoogleSignInSuccess = onCloudSignInSuccess,
                            onGoogleSignInError = onCloudSignInError,
                            onMigrateLocalToCloud = onMigrateLocalToCloud,
                            onSyncNow = onSyncCloudNow,
                            onCreateInvite = onCreateCloudInvite,
                            onRevokeInvite = onRevokeCloudInvite,
                            onRevokeMember = onRevokeCloudMember,
                            onJoinWithCode = onJoinCloudWithCode,
                            onSignOut = onSignOutCloud,
                            hasLocalHistoryToMigrate = data.hasLocalHistoryToMigrate,
                            initialInviteDialogOpen = pendingInviteChildId != null && cloudSession.isLinkedToHousehold,
                            initialInviteRole = if (pendingInviteChildId != null) "child" else "parent",
                            initialInviteChildId = pendingInviteChildId.orEmpty(),
                            onInviteDialogDismissed = {
                                pendingInviteChildId = null
                                onConsumeAutoOpenInvite()
                            }
                        )
                    }

                    item(key = "settings_linked_devices") {
                        LinkedDevicesAndResetCard(
                            pairedDevices = data.pairedDevices,
                            nearbyState = nearbyState,
                            onOpenPairSheet = onOpenNearbyPairing,
                            onToggleRemoteResetArmed = onToggleRemoteResetArmed,
                            onTriggerImmediateRemoteReset = onTriggerImmediateRemoteReset,
                            onRemovePairedDevice = onRemovePairedDevice
                        )
                    }

                    item(key = "settings_device_lockdown") {
                        val lockedOwner = data.children.firstOrNull { it.id == deviceOwnerChildId }
                        var lockdownExpanded by rememberSaveable(selectedSettingsCategory) {
                            mutableStateOf(selectedSettingsCategory == HouseholdSettingsCategory.DEVICES)
                        }
                        TidyCard(modifier = Modifier.testTag("settings_device_lockdown_card")) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                CollapsibleSettingsHeader(
                                    title = "Kid-Device Lockdown",
                                    subtitle = if (lockedOwner != null) {
                                        "Locked to ${lockedOwner.name} — siblings & Admin HQ hidden"
                                    } else {
                                        "Shared Family Device · tap to assign to one child"
                                    },
                                    icon = Icons.Rounded.PhoneAndroid,
                                    iconTint = TidyPrimaryText,
                                    iconBg = StatusPurpleContainer,
                                    expanded = lockdownExpanded,
                                    onToggle = { lockdownExpanded = !lockdownExpanded },
                                    testTag = "settings_device_lockdown_toggle"
                                )
                                AnimatedVisibility(visible = lockdownExpanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .clickable { onSetDeviceOwnerChild("") }
                                                .padding(vertical = 2.dp)
                                                .testTag("device_lockdown_option_shared"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(selected = deviceOwnerChildId.isBlank(), onClick = { onSetDeviceOwnerChild("") })
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Shared Family Device", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                Text("Switch between children & show Admin HQ button", style = MaterialTheme.typography.labelSmall, color = TidyTextSecondary)
                                            }
                                        }
                                        data.children.forEach { c ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .minimumInteractiveComponentSize()
                                                    .clickable { onSetDeviceOwnerChild(c.id) }
                                                    .padding(vertical = 2.dp)
                                                    .testTag("device_lockdown_option_${c.id}"),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                RadioButton(selected = deviceOwnerChildId == c.id, onClick = { onSetDeviceOwnerChild(c.id) })
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("Lock to ${c.name}'s Device", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                    Text("Hides siblings & all admin controls on this device", style = MaterialTheme.typography.labelSmall, color = TidyTextSecondary)
                                                }
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = TidySurfaceSubtle,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Lock,
                                                    contentDescription = null,
                                                    tint = TidyPrimaryText,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Parent unlock: long-press the child's profile photo on Home anytime to open Parent PIN.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TidyTextSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "settings_data_privacy") {
                        DataAndPrivacyCard(
                            settings = data.settings,
                            driveBackupBusy = driveBackupBusy,
                            onToggleCloudBackup = onToggleCloudBackup,
                            onToggleCloudAutoSync = onToggleCloudAutoSync,
                            onBackupToDriveNow = onBackupToDriveNow,
                            onRestoreFromDrive = onRestoreFromDrive,
                            onExportLocalVault = onExportLocalVault,
                            onImportLocalVault = onImportLocalVault,
                            cloudSyncActive = cloudSession.isLinkedToHousehold,
                            initialExpanded = false
                        )
                    }
                }

                // ==================== MORE: Appearance, Parent Security & PIN, Storage, Feedback, Danger Zone ====================
                if (showMore) {
                    if (hasPendingSetupRecoveryCode) {
                        item(key = "settings_save_recovery_code_banner") {
                            SaveRecoveryCodeBanner(
                                onViewAndSaveClick = {
                                    onDismiss()
                                    onViewPendingRecoveryCode()
                                }
                            )
                        }
                    }

                    item(key = "settings_appearance") { AppearanceSettingsCard() }

                    item(key = "settings_parent_security") {
                        ParentSecuritySettingsCard(
                            settings = data.settings,
                            onToggleBiometric = onToggleBiometricUnlock,
                            onOpenChangePin = {
                                pinSavedFeedback = false
                                pinExpanded = true
                                pendingScrollToPin = true
                            },
                            onRegenerateRecoveryCode = onRegenerateRecoveryCode,
                            hasPendingSetupRecoveryCode = hasPendingSetupRecoveryCode,
                            onViewPendingRecoveryCode = {
                                onDismiss()
                                onViewPendingRecoveryCode()
                            }
                        )
                    }

                    item(key = "settings_change_pin") {
                        val pinHasInput = newPin.isNotEmpty()
                        val pinLengthValid = newPin.length in 4..6
                        val pinIsError = pinHasInput && !pinLengthValid
                        val confirmHasInput = confirmPin.isNotEmpty()
                        val confirmMatches = confirmPin == newPin
                        val confirmIsError = confirmHasInput && !confirmMatches
                        val pinIsValid = pinLengthValid && confirmMatches
                        TidyCard(modifier = Modifier.testTag("settings_change_pin_card")) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CollapsibleSettingsHeader(
                                    title = "Change Parent PIN",
                                    subtitle = "Protects Admin HQ approvals and family rules",
                                    icon = Icons.Rounded.Pin,
                                    iconTint = TidyPrimaryText,
                                    iconBg = StatusPurpleContainer,
                                    expanded = pinExpanded,
                                    onToggle = { pinExpanded = !pinExpanded },
                                    testTag = "settings_change_pin_toggle"
                                )
                                AnimatedVisibility(visible = pinExpanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        TidyTextField(
                                            value = newPin,
                                            onValueChange = { v ->
                                                if (v.length <= 6 && v.all { it.isDigit() }) {
                                                    newPin = v
                                                    pinSavedFeedback = false
                                                }
                                            },
                                            label = "New PIN",
                                            placeholder = "4–6 digits",
                                            isError = pinIsError,
                                            visualTransformation = PasswordVisualTransformation(),
                                            supportingText = {
                                                when {
                                                    pinIsError -> Text("Need ${4 - newPin.length} more digit(s)", color = StatusCoralText)
                                                    pinSavedFeedback -> Text("Parent PIN updated", color = TidyEmeraldOnContainer)
                                                    else -> Text("4–6 numeric digits", color = TidyTextMuted)
                                                }
                                            },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                            modifier = Modifier.fillMaxWidth().testTag("parent_change_pin_input")
                                        )
                                        TidyTextField(
                                            value = confirmPin,
                                            onValueChange = { v ->
                                                if (v.length <= 6 && v.all { it.isDigit() }) {
                                                    confirmPin = v
                                                    pinSavedFeedback = false
                                                }
                                            },
                                            label = "Confirm New PIN",
                                            placeholder = "Re-enter PIN",
                                            isError = confirmIsError,
                                            visualTransformation = PasswordVisualTransformation(),
                                            supportingText = {
                                                when {
                                                    confirmIsError -> Text("PINs do not match", color = StatusCoralText)
                                                    pinIsValid -> Text("Ready to save", color = TidyEmeraldOnContainer)
                                                    else -> Text("Confirm to prevent accidental lockout", color = TidyTextMuted)
                                                }
                                            },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                            modifier = Modifier.fillMaxWidth().testTag("parent_confirm_pin_input")
                                        )
                                        Button(
                                            onClick = {
                                                onUpdatePin(newPin)
                                                newPin = ""
                                                confirmPin = ""
                                                pinSavedFeedback = true
                                            },
                                            enabled = pinIsValid,
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("parent_change_pin_button")
                                        ) { Text("Update PIN") }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "settings_rollover_storage") {
                        RolloverAndStorageCard(
                            settings = data.settings,
                            proofStorageBytes = proofStorageBytes,
                            onRunDailyResetNow = onRunDailyResetNow,
                            onClearProofPhotos = onClearProofPhotos
                        )
                    }

                    item(key = "settings_feedback") {
                        ParentFeedbackSettingsCard(
                            onOpenFeedbackSheet = {
                                onDismiss()
                                onOpenFeedbackSheet()
                            }
                        )
                    }

                    item(key = "settings_replay_home_tour") {
                        TidyCard(modifier = Modifier.testTag("settings_replay_home_tour_card")) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = StatusPurpleContainer,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayCircleOutline,
                                                contentDescription = null,
                                                tint = TidyPrimaryText,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Walkthrough Tours",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TidyNavyDeep
                                        )
                                        Text(
                                            text = "Replay the spotlight guide on Home or Admin HQ",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TidyTextSecondary
                                        )
                                    }
                                }
                                if (isLargeFont) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                onDismiss()
                                                onReplayHomeTour()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = TidySurfaceSubtle,
                                                contentColor = TidyPrimaryText
                                            ),
                                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("settings_replay_home_tour_button")
                                        ) {
                                            Text("Home Tour", fontWeight = FontWeight.SemiBold)
                                        }
                                        Button(
                                            onClick = {
                                                onDismiss()
                                                onReplayAdminTour()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = TidySurfaceSubtle,
                                                contentColor = TidyPrimaryText
                                            ),
                                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("settings_replay_admin_tour_button")
                                        ) {
                                            Text("Admin HQ Tour", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                onDismiss()
                                                onReplayHomeTour()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = TidySurfaceSubtle,
                                                contentColor = TidyPrimaryText
                                            ),
                                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("settings_replay_home_tour_button")
                                        ) {
                                            Text("Home Tour", fontWeight = FontWeight.SemiBold)
                                        }
                                        Button(
                                            onClick = {
                                                onDismiss()
                                                onReplayAdminTour()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = TidySurfaceSubtle,
                                                contentColor = TidyPrimaryText
                                            ),
                                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("settings_replay_admin_tour_button")
                                        ) {
                                            Text("Admin HQ Tour", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "settings_danger_zone") {
                        DangerZoneCard(
                            cloudSession = cloudSession,
                            driveBackupEnabled = data.settings.cloudBackupEnabled,
                            resetState = resetHouseholdUiState,
                            onLockAdminHq = {
                                onDismiss()
                                onExitParentMode()
                            },
                            onClearResetError = onClearResetHouseholdError,
                            onResetAllFamilyData = { deleteDriveBackup, onResetSuccess ->
                                onResetHouseholdWithOptions(credentialManager, deleteDriveBackup) {
                                    onResetSuccess()
                                    onDismiss()
                                }
                            }
                        )
                    }
                }
            }
            }
        }
    }
}

internal enum class HouseholdSettingsCategory(
    val label: String,
    val testTag: String
) {
    ESSENTIALS("Essentials", "settings_category_essentials"),
    MONEY("Money & Rules", "settings_category_money"),
    DEVICES("Devices & Sync", "settings_category_devices"),
    MORE("More", "settings_category_more"),
    ALL("All", "settings_category_all")
}
