package com.example

import android.content.Context
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildProfile
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.NearbyUiState
import com.example.data.OnboardingChildDraft
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.HomeSpotlightTourOverlay
import com.example.ui.components.HomeTourAnchorRegistry
import com.example.ui.components.HomeTourStep
import com.example.ui.components.LocalHomeTourAnchorRegistry
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.HouseholdSettingsSheet
import com.example.ui.screens.QuickSetupBottomSheet
import com.example.ui.screens.QuickSetupMode
import com.example.ui.theme.TidyPayAppearancePreferences
import com.example.ui.theme.TidyPayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StraightToHomeTourTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("tidypay_appearance_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        TidyPayAppearancePreferences.resetCacheForTesting()
    }

    @Test
    fun homeTourPreferences_defaultsFalse_andPersistsCompletion() {
        assertFalse(TidyPayAppearancePreferences.isHomeTourCompleted(context))

        TidyPayAppearancePreferences.setHomeTourCompleted(context, true)
        assertTrue(TidyPayAppearancePreferences.isHomeTourCompleted(context))

        // Reload from SharedPreferences after cache clear
        TidyPayAppearancePreferences.resetCacheForTesting()
        assertTrue(TidyPayAppearancePreferences.isHomeTourCompleted(context))

        TidyPayAppearancePreferences.setHomeTourCompleted(context, false)
        TidyPayAppearancePreferences.resetCacheForTesting()
        assertFalse(TidyPayAppearancePreferences.isHomeTourCompleted(context))
    }

    @Test
    fun homeSpotlightTour_nextBackSkipAll_worksAndPersists() {
        var skipped = false
        composeTestRule.setContent {
            TidyPayTheme {
                val registry = remember {
                    HomeTourAnchorRegistry().apply {
                        register(HomeTourStep.BALANCE, Rect(24f, 120f, 360f, 280f))
                        register(HomeTourStep.STANDARDS, Rect(24f, 300f, 360f, 480f))
                    }
                }
                var step by remember { mutableIntStateOf(0) }
                var visible by remember { mutableStateOf(true) }
                Box(modifier = Modifier.fillMaxSize()) {
                    HomeSpotlightTourOverlay(
                        visible = visible,
                        currentStepIndex = step,
                        registry = registry,
                        onStepChange = { step = it },
                        onSkipAll = {
                            skipped = true
                            TidyPayAppearancePreferences.setHomeTourCompleted(context, true)
                            visible = false
                        },
                        onComplete = { visible = false }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("home_tour_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_tour_step_counter").assertTextEquals("1 of 3")
        composeTestRule.onNodeWithTag("home_tour_next_button").performClick()
        composeTestRule.onNodeWithTag("home_tour_step_counter").assertTextEquals("2 of 3")
        composeTestRule.onNodeWithTag("home_tour_back_button").performClick()
        composeTestRule.onNodeWithTag("home_tour_step_counter").assertTextEquals("1 of 3")
        composeTestRule.onNodeWithTag("home_tour_skip_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(skipped)
        assertTrue(TidyPayAppearancePreferences.isHomeTourCompleted(context))
    }

    @Test
    fun homeSpotlightTour_completingFinalStep_triggersOnComplete() {
        var completed = false
        composeTestRule.setContent {
            TidyPayTheme {
                val registry = remember { HomeTourAnchorRegistry() }
                var step by remember { mutableIntStateOf(0) }
                var visible by remember { mutableStateOf(true) }
                Box(modifier = Modifier.fillMaxSize()) {
                    HomeSpotlightTourOverlay(
                        visible = visible,
                        currentStepIndex = step,
                        registry = registry,
                        onStepChange = { step = it },
                        onSkipAll = { visible = false },
                        onComplete = {
                            completed = true
                            visible = false
                        }
                    )
                }
            }
        }

        repeat(2) {
            composeTestRule.onNodeWithTag("home_tour_next_button").performClick()
        }
        composeTestRule.onNodeWithTag("home_tour_step_counter").assertTextEquals("3 of 3")
        composeTestRule.onNodeWithTag("home_tour_next_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(completed)
    }

    @Test
    fun homeDashboardSetupPreview_showsEqualSetupFamilyAndLinkDeviceChoices() {
        var setupFamilyClicked = false
        var linkDeviceClicked = false
        val previewChild = ChildProfile(
            id = "__preview_setup__",
            name = "there",
            initial = "T",
            avatarColorHex = "#5B4FE9"
        )
        val data = TidyPayDashboardData(
            settings = FamilySettings(onboarded = false),
            children = emptyList(),
            activeChild = previewChild,
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "FRI",
            todayIsoDate = "2026-12-27",
            isPaydayDay = false
        )
        val proofStore = LocalProofStore(context)

        composeTestRule.setContent {
            TidyPayTheme {
                val registry = remember { HomeTourAnchorRegistry() }
                CompositionLocalProvider(LocalHomeTourAnchorRegistry provides registry) {
                    HomeDashboardScreen(
                        data = data,
                        canEditActiveChild = false,
                        isKidLockedDevice = false,
                        proofStore = proofStore,
                        proofVersion = 0,
                        onProofUpdated = {},
                        onSwitchChildClick = {},
                        onParentLockClick = {},
                        onToggleStandard = {},
                        onOpenDailyStandards = {},
                        onOpenCalendarHistory = {},
                        onOpenEarningsBreakdown = {},
                        onOpenEarnTab = {},
                        onSharePaydaySummary = {},
                        onSubmitSpotCheck = { _, _ -> },
                        onSubmitIssueAppeal = { _, _ -> },
                        onDismissNotice = {},
                        isSetupPreview = true,
                        onAddFirstChildClick = { setupFamilyClicked = true },
                        onLinkDeviceClick = { linkDeviceClicked = true }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("home_greeting_title").assertTextEquals("Hi there")
        composeTestRule.onNodeWithTag("first_run_role_choice_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("first_run_link_device_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Link this device to a family", substring = true)
            .performClick()
        assertTrue(linkDeviceClicked)

        composeTestRule.onNodeWithTag("first_run_setup_family_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Set up a new family", substring = true)
            .performClick()
        assertTrue(setupFamilyClicked)
    }

    @Test
    fun quickSetupBottomSheet_pinFirst_stepsToChildThenOpensAdmin() {
        var submittedPin: String? = null
        var submittedChild: OnboardingChildDraft? = null
        var submittedOpenAdmin: Boolean? = null

        composeTestRule.setContent {
            TidyPayTheme {
                QuickSetupBottomSheet(
                    mode = QuickSetupMode.PIN_FIRST,
                    hasExistingPin = false,
                    onLinkChildDevice = {},
                    onCompleteSetup = { _, pin, _, _, _, _, _, child, _, _, openAdminAfter ->
                        submittedPin = pin
                        submittedChild = child
                        submittedOpenAdmin = openAdminAfter
                    },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("quick_setup_continue_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("quick_setup_pin_input").performTextInput("2580")
        composeTestRule.onNodeWithTag("quick_setup_continue_button").assertIsEnabled().performClick()

        composeTestRule.onNodeWithTag("quick_setup_child_name_input").performTextInput("Maya")
        composeTestRule.onNodeWithTag("quick_setup_submit_button").assertIsEnabled().performClick()

        assertEquals("2580", submittedPin)
        assertNotNull(submittedChild)
        assertEquals("Maya", submittedChild?.name)
        assertEquals(true, submittedOpenAdmin)
    }

    @Test
    fun householdSettings_replayHomeTour_invokesCallback() {
        var replayed = false
        val child = ChildProfile(id = "c1", name = "Leo", initial = "L", avatarColorHex = "#2563EB")
        val data = TidyPayDashboardData(
            settings = FamilySettings(onboarded = true, familyName = "Patel"),
            children = listOf(child),
            activeChild = child,
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "FRI",
            todayIsoDate = "2026-12-27",
            isPaydayDay = false
        )

        composeTestRule.setContent {
            TidyPayTheme {
                HouseholdSettingsSheet(
                    data = data,
                    deviceOwnerChildId = "",
                    proofStorageBytes = 0L,
                    driveBackupBusy = false,
                    nearbyState = NearbyUiState(),
                    onDismiss = {},
                    onEditChild = {},
                    onDeleteChild = {},
                    onOpenAddChild = {},
                    onUpdateHouseholdConfig = { _, _, _, _ -> },
                    onSelectSchoolCalendarRegion = {},
                    onAddCustomInsetDate = {},
                    onRemoveCustomInsetDate = {},
                    onSaveReminders = { _, _, _, _ -> },
                    onSaveSmartReminders = null,
                    onSendTestReminder = {},
                    onShowMessage = {},
                    onSaveAllowancePack = { _, _, _, _ -> },
                    onDistributeAllowanceNow = {},
                    onSaveAutoPayday = { _, _, _ -> },
                    onSetChildCustomWeeklyAllowance = { _, _ -> },
                    onUpdateMoneyRules = { _, _, _, _, _ -> },
                    onSaveSharedFamilyGoal = { _, _, _ -> },
                    onParentBoostSharedGoal = {},
                    onCelebrateResetSharedGoal = {},
                    onAddBehaviorPreset = { _, _, _ -> },
                    onDeleteBehaviorPreset = {},
                    onOpenNearbyPairing = {},
                    onToggleRemoteResetArmed = { _, _ -> },
                    onTriggerImmediateRemoteReset = {},
                    onRemovePairedDevice = {},
                    onSetDeviceOwnerChild = {},
                    onToggleCloudBackup = {},
                    onToggleCloudAutoSync = {},
                    onBackupToDriveNow = {},
                    onRestoreFromDrive = {},
                    onExportLocalVault = {},
                    onImportLocalVault = {},
                    onToggleBiometricUnlock = {},
                    onRegenerateRecoveryCode = {},
                    onUpdatePin = {},
                    onRunDailyResetNow = {},
                    onClearProofPhotos = {},
                    onOpenFeedbackSheet = {},
                    onReplayHomeTour = { replayed = true },
                    onExitParentMode = {},
                    onResetAllFamilyData = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("settings_category_more").performClick()
        composeTestRule.onNodeWithTag("household_settings_list")
            .performScrollToNode(hasTestTag("settings_replay_home_tour_button"))
        composeTestRule.onNodeWithTag("settings_replay_home_tour_button").performClick()

        assertTrue(replayed)
    }

    @Test
    fun adminTourPreferences_defaultsFalse_andPersistsCompletion() {
        assertFalse(TidyPayAppearancePreferences.isAdminTourCompleted(context))

        TidyPayAppearancePreferences.setAdminTourCompleted(context, true)
        assertTrue(TidyPayAppearancePreferences.isAdminTourCompleted(context))

        TidyPayAppearancePreferences.resetCacheForTesting()
        assertTrue(TidyPayAppearancePreferences.isAdminTourCompleted(context))

        TidyPayAppearancePreferences.setAdminTourCompleted(context, false)
        TidyPayAppearancePreferences.resetCacheForTesting()
        assertFalse(TidyPayAppearancePreferences.isAdminTourCompleted(context))
    }

    @Test
    fun adminHqTour_autoSwitchesTabs_nextBackSkipAll_andPersists() {
        var skipped = false
        val child = ChildProfile(id = "c1", name = "Leo", initial = "L", avatarColorHex = "#2563EB")
        val data = TidyPayDashboardData(
            settings = FamilySettings(onboarded = true, familyName = "Patel"),
            children = listOf(child),
            activeChild = child,
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "FRI",
            todayIsoDate = "2026-12-27",
            isPaydayDay = false
        )
        val proofStore = LocalProofStore(context)

        composeTestRule.setContent {
            TidyPayTheme {
                var step by remember { mutableIntStateOf(0) }
                var visible by remember { mutableStateOf(true) }
                com.example.ui.screens.ParentModeScreen(
                    data = data,
                    deviceOwnerChildId = "",
                    lastBehaviorUndo = null,
                    proofStore = proofStore,
                    proofVersion = 0,
                    proofStorageBytes = 0L,
                    onExitParentMode = {},
                    onApproveChore = { _, _, _, _ -> },
                    onSendBackChore = { _, _ -> },
                    onUnlockChoreCooldown = {},
                    onReleaseChore = {},
                    onResolveRedemption = { _, _, _ -> },
                    onSaveChore = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onDeleteChore = {},
                    onSaveStandard = { _, _, _, _, _, _, _, _, _, _ -> },
                    onDeleteStandard = {},
                    onVerifyOrFlagStandard = { _, _, _, _ -> },
                    onToggleChildExcused = {},
                    onSaveReward = { _, _, _, _, _, _ -> },
                    onDeleteReward = {},
                    onAddChild = { _, _, _, _, _ -> },
                    onUpdateChildProfile = { _, _, _, _, _, _ -> },
                    onDeleteChild = {},
                    onRequestSpotCheck = { _, _, _ -> },
                    onReviewSpotCheck = { _, _, _ -> },
                    onCancelSpotCheck = {},
                    onLogIssue = { _, _, _, _ -> },
                    onResolveIssueAppeal = { _, _, _ -> },
                    onApplyBehaviorAdjustment = { _, _, _ -> },
                    onUndoLastBehavior = {},
                    onAddBehaviorPreset = { _, _, _ -> },
                    onDeleteBehaviorPreset = {},
                    onPaydayPayoutChild = {},
                    onSharePayoutSummary = {},
                    onSetDeviceOwnerChild = {},
                    onUpdateHouseholdConfig = { _, _, _, _ -> },
                    onUpdatePin = {},
                    showAdminTour = visible,
                    adminTourStepIndex = step,
                    onAdminTourStepChange = { step = it },
                    onSkipAdminTour = {
                        skipped = true
                        TidyPayAppearancePreferences.setAdminTourCompleted(context, true)
                        visible = false
                    },
                    onCompleteAdminTour = {
                        TidyPayAppearancePreferences.setAdminTourCompleted(context, true)
                        visible = false
                    }
                )
            }
        }

        // Step 1: Today
        composeTestRule.onNodeWithTag("admin_tour_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_tour_step_counter").assertTextEquals("1 of 4")
        composeTestRule.onNodeWithTag("admin_tour_title").assertTextEquals("Today")
        composeTestRule.onNodeWithTag("parent_tab_inbox").assertIsSelected()

        // Step 2: Family
        composeTestRule.onNodeWithTag("admin_tour_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_tour_step_counter").assertTextEquals("2 of 4")
        composeTestRule.onNodeWithTag("admin_tour_title").assertTextEquals("Family")
        composeTestRule.onNodeWithTag("parent_tab_family").assertIsSelected()

        // Step 3: House
        composeTestRule.onNodeWithTag("admin_tour_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_tour_step_counter").assertTextEquals("3 of 4")
        composeTestRule.onNodeWithTag("admin_tour_title").assertTextEquals("House")
        composeTestRule.onNodeWithTag("parent_tab_house").assertIsSelected()

        // Step 4: Insights
        composeTestRule.onNodeWithTag("admin_tour_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_tour_step_counter").assertTextEquals("4 of 4")
        composeTestRule.onNodeWithTag("admin_tour_title").assertTextEquals("Insights")
        composeTestRule.onNodeWithTag("parent_tab_insights").assertIsSelected()

        // Back returns to House tab
        composeTestRule.onNodeWithTag("admin_tour_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_tour_title").assertTextEquals("House")
        composeTestRule.onNodeWithTag("parent_tab_house").assertIsSelected()

        // Skip all persists completion
        composeTestRule.onNodeWithTag("admin_tour_skip_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(skipped)
        assertTrue(TidyPayAppearancePreferences.isAdminTourCompleted(context))
    }

    @Test
    fun adminHq_saveRecoveryCodeBanner_andReplayMenu_workCleanly() {
        var viewCodeClicked = false
        var replayClicked = false
        val child = ChildProfile(id = "c1", name = "Leo", initial = "L", avatarColorHex = "#2563EB")
        val data = TidyPayDashboardData(
            settings = FamilySettings(onboarded = true, familyName = "Patel"),
            children = listOf(child),
            activeChild = child,
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "FRI",
            todayIsoDate = "2026-12-27",
            isPaydayDay = false
        )
        val proofStore = LocalProofStore(context)

        composeTestRule.setContent {
            TidyPayTheme {
                com.example.ui.screens.ParentModeScreen(
                    data = data,
                    deviceOwnerChildId = "",
                    lastBehaviorUndo = null,
                    proofStore = proofStore,
                    proofVersion = 0,
                    proofStorageBytes = 0L,
                    onExitParentMode = {},
                    onApproveChore = { _, _, _, _ -> },
                    onSendBackChore = { _, _ -> },
                    onUnlockChoreCooldown = {},
                    onReleaseChore = {},
                    onResolveRedemption = { _, _, _ -> },
                    onSaveChore = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onDeleteChore = {},
                    onSaveStandard = { _, _, _, _, _, _, _, _, _, _ -> },
                    onDeleteStandard = {},
                    onVerifyOrFlagStandard = { _, _, _, _ -> },
                    onToggleChildExcused = {},
                    onSaveReward = { _, _, _, _, _, _ -> },
                    onDeleteReward = {},
                    onAddChild = { _, _, _, _, _ -> },
                    onUpdateChildProfile = { _, _, _, _, _, _ -> },
                    onDeleteChild = {},
                    onRequestSpotCheck = { _, _, _ -> },
                    onReviewSpotCheck = { _, _, _ -> },
                    onCancelSpotCheck = {},
                    onLogIssue = { _, _, _, _ -> },
                    onResolveIssueAppeal = { _, _, _ -> },
                    onApplyBehaviorAdjustment = { _, _, _ -> },
                    onUndoLastBehavior = {},
                    onAddBehaviorPreset = { _, _, _ -> },
                    onDeleteBehaviorPreset = {},
                    onPaydayPayoutChild = {},
                    onSharePayoutSummary = {},
                    onSetDeviceOwnerChild = {},
                    onUpdateHouseholdConfig = { _, _, _, _ -> },
                    onUpdatePin = {},
                    hasPendingSetupRecoveryCode = true,
                    onViewPendingRecoveryCode = { viewCodeClicked = true },
                    onReplayAdminTour = { replayClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("save_recovery_code_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_recovery_code_banner_button").performClick()
        assertTrue(viewCodeClicked)

        composeTestRule.onNodeWithTag("admin_more_actions_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_replay_tour_menu").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(replayClicked)
    }

    @Test
    fun householdSettings_replayAdminTour_andRecoveryBanner_workCleanly() {
        var replayedAdmin = false
        var viewCodeClicked = false
        val child = ChildProfile(id = "c1", name = "Leo", initial = "L", avatarColorHex = "#2563EB")
        val data = TidyPayDashboardData(
            settings = FamilySettings(onboarded = true, familyName = "Patel"),
            children = listOf(child),
            activeChild = child,
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "FRI",
            todayIsoDate = "2026-12-27",
            isPaydayDay = false
        )

        composeTestRule.setContent {
            TidyPayTheme {
                HouseholdSettingsSheet(
                    data = data,
                    deviceOwnerChildId = "",
                    proofStorageBytes = 0L,
                    driveBackupBusy = false,
                    nearbyState = NearbyUiState(),
                    onDismiss = {},
                    onEditChild = {},
                    onDeleteChild = {},
                    onOpenAddChild = {},
                    onUpdateHouseholdConfig = { _, _, _, _ -> },
                    onSelectSchoolCalendarRegion = {},
                    onAddCustomInsetDate = {},
                    onRemoveCustomInsetDate = {},
                    onSaveReminders = { _, _, _, _ -> },
                    onSaveSmartReminders = null,
                    onSendTestReminder = {},
                    onShowMessage = {},
                    onSaveAllowancePack = { _, _, _, _ -> },
                    onDistributeAllowanceNow = {},
                    onSaveAutoPayday = { _, _, _ -> },
                    onSetChildCustomWeeklyAllowance = { _, _ -> },
                    onUpdateMoneyRules = { _, _, _, _, _ -> },
                    onSaveSharedFamilyGoal = { _, _, _ -> },
                    onParentBoostSharedGoal = {},
                    onCelebrateResetSharedGoal = {},
                    onAddBehaviorPreset = { _, _, _ -> },
                    onDeleteBehaviorPreset = {},
                    onOpenNearbyPairing = {},
                    onToggleRemoteResetArmed = { _, _ -> },
                    onTriggerImmediateRemoteReset = {},
                    onRemovePairedDevice = {},
                    onSetDeviceOwnerChild = {},
                    onToggleCloudBackup = {},
                    onToggleCloudAutoSync = {},
                    onBackupToDriveNow = {},
                    onRestoreFromDrive = {},
                    onExportLocalVault = {},
                    onImportLocalVault = {},
                    onToggleBiometricUnlock = {},
                    onRegenerateRecoveryCode = {},
                    onUpdatePin = {},
                    onRunDailyResetNow = {},
                    onClearProofPhotos = {},
                    onOpenFeedbackSheet = {},
                    onReplayHomeTour = {},
                    onReplayAdminTour = { replayedAdmin = true },
                    hasPendingSetupRecoveryCode = true,
                    onViewPendingRecoveryCode = { viewCodeClicked = true },
                    onExitParentMode = {},
                    onResetAllFamilyData = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("settings_category_more").performClick()
        composeTestRule.onNodeWithTag("save_recovery_code_banner_button").assertIsDisplayed().performClick()
        assertTrue(viewCodeClicked)

        composeTestRule.onNodeWithTag("household_settings_list")
            .performScrollToNode(hasTestTag("settings_replay_admin_tour_button"))
        composeTestRule.onNodeWithTag("settings_replay_admin_tour_button").performClick()
        assertTrue(replayedAdmin)
    }

    @Test
    fun homeSpotlightTour_systemBackStepsBackward_thenSkipsOnFirstStep() {
        var stepIndex by mutableIntStateOf(1)
        var visible by mutableStateOf(true)
        var skipped = false
        var dispatcher: OnBackPressedDispatcher? = null

        composeTestRule.setContent {
            dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            val registry = remember { HomeTourAnchorRegistry() }
            TidyPayTheme {
                HomeSpotlightTourOverlay(
                    visible = visible,
                    currentStepIndex = stepIndex,
                    registry = registry,
                    onStepChange = { stepIndex = it },
                    onSkipAll = {
                        skipped = true
                        visible = false
                    },
                    onComplete = { visible = false }
                )
            }
        }

        // Step 2 (index 1) is Daily Standards and no longer says "daily habits"
        composeTestRule.onNodeWithTag("home_tour_body")
            .assertTextEquals("Tick off your ${TidyTerms.TERM_DAILY_STANDARDS} here to keep streaks going and unlock pocket money.")

        // First Back goes from step 2 -> step 1 without skipping
        composeTestRule.runOnIdle { dispatcher?.onBackPressed() }
        composeTestRule.waitForIdle()
        assertEquals(0, stepIndex)
        assertTrue(visible)
        assertFalse(skipped)

        // Second Back on step 1 skips/dismisses the tour
        composeTestRule.runOnIdle { dispatcher?.onBackPressed() }
        composeTestRule.waitForIdle()
        assertTrue(skipped)
        assertFalse(visible)
    }
}
