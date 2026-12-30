package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreScheduleType
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.TransactionType
import com.example.data.VaultSnapshot
import com.example.data.VaultSnapshotSerializer
import com.example.data.WalletTransaction
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.PinUnlockDialog
import com.example.ui.screens.EarnMoneyScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ParentModeScreen
import com.example.ui.screens.WalletAndShopScreen
import com.example.ui.theme.TidyPayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `onboarding wizard guides through 3 steps and requires family name, valid pin, and a child`() {
        var submitted = false
        var capturedChildren: List<com.example.data.OnboardingChildDraft> = emptyList()
        var capturedChores: List<com.example.data.ChoreTemplate> = emptyList()
        var capturedRewards: List<com.example.data.RewardTemplate> = emptyList()
        composeTestRule.setContent {
            TidyPayTheme {
                OnboardingScreen(
                    onCompleteOnboarding = { _, _, _, _, _, _, _, children, _, _, starterChores, starterRewards ->
                        submitted = true
                        capturedChildren = children
                        capturedChores = starterChores
                        capturedRewards = starterRewards
                    }
                )
            }
        }
        composeTestRule.waitForIdle()
        // Welcome Screen -> Get Started CTA
        composeTestRule.onNodeWithTag("onboarding_get_started_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // Step 1: Continue disabled until family name entered; biometric unlock toggle shown below PIN
        composeTestRule.onNodeWithTag("onboarding_next_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("onboarding_family_name_input").performTextInput("Taylor Family")
        composeTestRule.onNodeWithTag("onboarding_pin_input").performTextReplacement("2468")
        composeTestRule.onNodeWithTag("onboarding_biometric_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_biometric_switch").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_next_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        // Step 2: Continue disabled until at least one child added; select Teen mode
        composeTestRule.onNodeWithTag("onboarding_next_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("onboarding_child_name_input").performScrollTo().performTextInput("Alex")
        composeTestRule.onNodeWithTag("onboarding_age_mode_TEEN").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("onboarding_add_child_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_next_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        // Step 3: Toggle optional starter chore & reward packs -> Finish enabled immediately
        composeTestRule.onNodeWithTag("onboarding_chore_pack_toggle").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("onboarding_reward_pack_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_finish_button").assertIsEnabled().performClick()
        assertTrue("Expected onboarding completion callback", submitted)
        assertEquals(com.example.data.ChildAgeMode.TEEN, capturedChildren.first().ageMode)
        assertTrue("Expected Teen starter chores to be passed", capturedChores.isNotEmpty())
        assertTrue("Expected starter rewards to be passed", capturedRewards.isNotEmpty())
    }

    @Test
    fun `home dashboard renders cleanly with dynamic children and non-zero streak`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val childOne = ChildProfile(
            id = "child_1",
            name = "Alex",
            initial = "A",
            avatarColorHex = "#1A46A0",
            balancePence = 750L,
            weeklyEarnedPence = 750L,
            currentStreakDays = 0L,
            weekCompletedDays = listOf("M", "T")
        )
        val childTwo = ChildProfile(
            id = "child_2",
            name = "Sam",
            initial = "S",
            avatarColorHex = "#249F65",
            balancePence = 1050L,
            weeklyEarnedPence = 1050L,
            currentStreakDays = 3L,
            weekCompletedDays = listOf("M", "T", "W")
        )
        val data = TidyPayDashboardData(
            settings = FamilySettings(id = "local_family", familyName = "Taylor Family", onboarded = true),
            children = listOf(childOne, childTwo),
            activeChild = childOne,
            standards = listOf(
                DailyStandard(id = "s1", childId = "child_1", title = "Keep room tidy", completedToday = true)
            ),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "W",
            todayIsoDate = "2026-12-23",
            isPaydayDay = false
        )
        var switchClicked = false
        composeTestRule.setContent {
            TidyPayTheme {
                HomeDashboardScreen(
                    data = data,
                    canEditActiveChild = true,
                    proofStore = LocalProofStore(context),
                    proofVersion = 0,
                    onProofUpdated = {},
                    onSwitchChildClick = { switchClicked = true },
                    onParentLockClick = {},
                    onToggleStandard = {},
                    onOpenDailyStandards = {},
                    onOpenCalendarHistory = {},
                    onOpenEarningsBreakdown = {},
                    onOpenEarnTab = {},
                    onSharePaydaySummary = {},
                    onSubmitSpotCheck = { _, _ -> },
                    onSubmitIssueAppeal = { _, _ -> },
                    onDismissNotice = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule
            .onNodeWithTag("home_switch_child_button")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        assertTrue("Expected switch child callback to trigger", switchClicked)
        composeTestRule.onNodeWithText("Standards Unlock", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_streak_history_row"))
        composeTestRule.onNodeWithText("2-Day Streak", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_week_summary_card").assertDoesNotExist()
        composeTestRule.onNodeWithText("Base Goal", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Teen View", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Virtual Card", substring = true).assertDoesNotExist()
    }

    @Test
    fun `home dashboard Start button moves daily standard to In Progress before Completed`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val child = ChildProfile(
            id = "child_1",
            name = "Alex",
            initial = "A",
            avatarColorHex = "#1A46A0",
            balancePence = 500L,
            weeklyEarnedPence = 500L
        )
        composeTestRule.setContent {
            TidyPayTheme {
                var std by remember {
                    mutableStateOf(
                        DailyStandard(
                            id = "s1",
                            childId = "child_1",
                            title = "Make bed & tidy room",
                            description = "Pull duvet neatly and put pillows in place.",
                            steps = listOf("Smooth duvet", "Put toys away"),
                            completedToday = false,
                            inProgressToday = false
                        )
                    )
                }
                val data = TidyPayDashboardData(
                    settings = FamilySettings(id = "local_family", familyName = "Taylor Family", onboarded = true),
                    children = listOf(child),
                    activeChild = child,
                    standards = listOf(std),
                    chores = emptyList(),
                    rewards = emptyList(),
                    transactions = emptyList(),
                    spotChecks = emptyList(),
                    issues = emptyList(),
                    behaviorPresets = emptyList(),
                    notices = emptyList(),
                    todayDayCode = "W",
                    todayIsoDate = "2026-12-23",
                    isPaydayDay = false
                )
                HomeDashboardScreen(
                    data = data,
                    canEditActiveChild = true,
                    proofStore = LocalProofStore(context),
                    proofVersion = 0,
                    onProofUpdated = {},
                    onSwitchChildClick = {},
                    onParentLockClick = {},
                    onToggleStandard = {},
                    onSetStandardState = { current, target ->
                        std = current.copy(
                            inProgressToday = target == com.example.data.StandardTaskState.IN_PROGRESS,
                            completedToday = target == com.example.data.StandardTaskState.COMPLETED
                        )
                    },
                    onOpenDailyStandards = {},
                    onOpenCalendarHistory = {},
                    onOpenEarningsBreakdown = {},
                    onOpenEarnTab = {},
                    onSharePaydaySummary = {},
                    onSubmitSpotCheck = { _, _ -> },
                    onSubmitIssueAppeal = { _, _ -> },
                    onDismissNotice = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_standard_s1"))
        composeTestRule.waitForIdle()

        // Initially NOT_STARTED -> Start action button visible
        composeTestRule.onNodeWithTag("home_standard_start_s1", useUnmergedTree = true).assertIsDisplayed()

        // Tapping right action button -> moves to In Progress with explicit Mark Done button
        composeTestRule.onNodeWithTag("home_standard_action_s1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_standard_in_progress_s1", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_standard_mark_done_s1", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_standard_completed_s1", useUnmergedTree = true).assertDoesNotExist()

        // Tapping Mark Done -> moves to Done
        composeTestRule.onNodeWithTag("home_standard_action_s1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_standard_completed_s1", useUnmergedTree = true).assertIsDisplayed()

        // Tapping Done asks confirmation instead of silently resetting
        composeTestRule.onNodeWithTag("home_standard_action_s1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("habit_undo_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("habit_undo_cancel_button").performClick()
        composeTestRule.waitForIdle()
        // Canceling keeps it Done
        composeTestRule.onNodeWithTag("home_standard_completed_s1", useUnmergedTree = true).assertIsDisplayed()

        // Confirming Undo safely resets back to Start
        composeTestRule.onNodeWithTag("home_standard_action_s1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("habit_undo_confirm_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_standard_start_s1", useUnmergedTree = true).assertIsDisplayed()

        // Tapping card body opens Habit Detail sheet with checklist steps without mutating state
        composeTestRule.onNodeWithTag("home_standard_body_s1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("habit_detail_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Smooth duvet").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("habit_detail_action_start").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `earn screen claimed job shows Mark Done and Release Job without conflicting Start button`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val child = ChildProfile(id = "child_1", name = "Alex", initial = "A")
        val claimedJob = ChoreJob(
            id = "chore_1",
            title = "Sweep Kitchen",
            rewardPence = 200L,
            status = ChoreStatus.IN_PROGRESS.name,
            claimedByChildId = "child_1"
        )
        val data = TidyPayDashboardData(
            settings = FamilySettings(id = "local_family", familyName = "Taylor Family", onboarded = true),
            children = listOf(child),
            activeChild = child,
            standards = emptyList(),
            chores = listOf(claimedJob),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "W",
            todayIsoDate = "2026-12-23",
            isPaydayDay = false
        )
        composeTestRule.setContent {
            TidyPayTheme {
                EarnMoneyScreen(
                    data = data,
                    canEditActiveChild = true,
                    proofStore = LocalProofStore(context),
                    proofVersion = 0,
                    onBackClick = {},
                    onClaimChore = {},
                    onReleaseChore = {},
                    onSubmitChoreForApproval = {},
                    onChorePhotoAttached = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("submit_chore_chore_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("release_chore_chore_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("start_chore_chore_1").assertDoesNotExist()
    }

    @Test
    fun `pin unlock dialog hides default hint, renders digit boxes and dots, and auto unlocks on valid pin`() {
        var unlocked = false
        composeTestRule.setContent {
            TidyPayTheme {
                PinUnlockDialog(
                    expectedPin = "1234",
                    onDismiss = {},
                    onUnlocked = { unlocked = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        // Hardcoded default PIN hint must be completely removed
        composeTestRule.onNodeWithText("1234", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Default", substring = true).assertDoesNotExist()
        // Individual digit containers rendered without redundant indicator dots underneath
        for (i in 0 until 4) {
            composeTestRule.onNodeWithTag("parent_pin_digit_box_$i", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("parent_pin_dot_$i", useUnmergedTree = true).assertDoesNotExist()
        }
        // Redesigned full-width submit CTA rendered
        composeTestRule.onNodeWithTag("parent_pin_submit").assertIsDisplayed()
        composeTestRule.onNodeWithText("Unlock Admin HQ").assertIsDisplayed()

        composeTestRule.onNodeWithTag("parent_pin_input").performTextInput("1234")
        composeTestRule.waitForIdle()
        assertTrue("Expected PIN dialog to auto-unlock on valid 4-digit PIN", unlocked)
    }

    @Test
    fun `admin hq decluttered header nests secondary actions in overflow menu and pins sticky bottom actions per tab`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val child = ChildProfile(
            id = "child_1",
            name = "Alex",
            initial = "A",
            avatarColorHex = "#5B4FE9",
            balancePence = 500L,
            weeklyEarnedPence = 500L
        )
        val data = TidyPayDashboardData(
            settings = FamilySettings(id = "local_family", familyName = "Taylor Family", onboarded = true),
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
            todayDayCode = "W",
            todayIsoDate = "2026-12-23",
            isPaydayDay = false
        )
        composeTestRule.setContent {
            TidyPayTheme {
                ParentModeScreen(
                    data = data,
                    deviceOwnerChildId = "",
                    lastBehaviorUndo = null,
                    proofStore = LocalProofStore(context),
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
                    onUpdatePin = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Top bar shows Admin HQ, Lock, and Overflow Menu; Issue & Spot Check are nested inside overflow menu
        composeTestRule.onNodeWithText("Admin HQ").assertIsDisplayed()
        composeTestRule.onNodeWithTag("exit_parent_mode_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_more_actions_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_log_issue_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("admin_spot_check_button").assertDoesNotExist()

        // Open overflow menu -> reveals Log Issue and Spot Check
        composeTestRule.onNodeWithTag("admin_more_actions_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_actions_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_log_issue_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_spot_check_button").performScrollTo().assertIsDisplayed()

        // Close menu by selecting Spot Check then dismissing dialog or clicking tab directly
        composeTestRule.onNodeWithTag("admin_log_issue_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Cancel").performClick()
        composeTestRule.waitForIdle()

        // Today tab has no contextual FAB
        composeTestRule.onNodeWithTag("parent_create_chore_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("parent_create_standard_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("parent_create_reward_button").assertDoesNotExist()

        // House tab segmented control drives contextual Extended FAB
        composeTestRule.onNodeWithTag("parent_tab_house").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("house_segment_standards").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parent_create_standard_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("house_segment_chores").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parent_create_chore_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("house_segment_rewards").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parent_create_reward_button").assertIsDisplayed()

        // Settings is consolidated into the overflow menu (no 5th top tab)
        composeTestRule.onNodeWithTag("parent_tab_settings").assertDoesNotExist()
        composeTestRule.onNodeWithTag("admin_brand_banner").assertDoesNotExist()
        composeTestRule.onNodeWithTag("admin_more_actions_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_settings_menu").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_settings_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("household_settings_list")
            .performScrollToNode(hasTestTag("parent_add_child_button"))
        composeTestRule.onNodeWithTag("parent_add_child_button").assertIsDisplayed()
    }

    @Test
    fun `savings and perks screens are distinct with no switcher and no points clutter`() {
        val child = ChildProfile(
            id = "child_1",
            name = "Alex",
            initial = "A",
            avatarColorHex = "#1A46A0",
            balancePence = 500L,
            savedGoalPence = 300L,
            savingsGoalTargetPence = 1000L,
            savingsGoalName = "New Bike"
        )
        val data = TidyPayDashboardData(
            settings = FamilySettings(id = "local_family", familyName = "Taylor Family", onboarded = true),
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
            todayDayCode = "W",
            todayIsoDate = "2026-12-23",
            isPaydayDay = false
        )
        // Savings & Vault dedicated screen (initialSegment = 1)
        composeTestRule.setContent {
            TidyPayTheme {
                WalletAndShopScreen(
                    data = data,
                    canEditActiveChild = true,
                    initialSegment = 1,
                    onRedeemReward = {},
                    onRequestCashoutOrVoucher = { _, _ -> },
                    onTransferVault = {},
                    onUpdateSavingsGoal = { _, _ -> },
                    onOpenParentMode = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("savings_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wallet_tab_vault").assertDoesNotExist()
        composeTestRule.onNodeWithText("pts", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("wallet_list")
            .performScrollToNode(hasTestTag("savings_tool_cashout"))
        composeTestRule.onNodeWithTag("savings_tool_cashout").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("submit_cashout_request_button").assertIsDisplayed()
    }

    @Test
    fun `perks screen displays dedicated rewards catalog without inner switcher or points clutter`() {
        val child = ChildProfile(
            id = "child_1",
            name = "Alex",
            initial = "A",
            avatarColorHex = "#1A46A0",
            balancePence = 500L
        )
        val data = TidyPayDashboardData(
            settings = FamilySettings(id = "local_family", familyName = "Taylor Family", onboarded = true),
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
            todayDayCode = "W",
            todayIsoDate = "2026-12-23",
            isPaydayDay = false
        )
        composeTestRule.setContent {
            TidyPayTheme {
                WalletAndShopScreen(
                    data = data,
                    canEditActiveChild = true,
                    initialSegment = 0,
                    onRedeemReward = {},
                    onRequestCashoutOrVoucher = { _, _ -> },
                    onTransferVault = {},
                    onUpdateSavingsGoal = { _, _ -> },
                    onOpenParentMode = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("perks_balance_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wallet_tab_vault").assertDoesNotExist()
        composeTestRule.onNodeWithText("pts", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("rewards_category_filter_row").assertDoesNotExist()
        composeTestRule.onNodeWithText("Screen Time").assertDoesNotExist()
        composeTestRule.onNodeWithText("Toys").assertDoesNotExist()
        composeTestRule.onNodeWithText("Outings").assertDoesNotExist()
        composeTestRule.onNodeWithText("No rewards added yet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("empty_rewards_primary_cta").assertIsDisplayed()
    }

    @Test
    fun `perks screen reveals category filters once at least one reward exists`() {
        val child = ChildProfile(id = "child_1", name = "Alex", initial = "A", balancePence = 500L)
        val reward = com.example.data.RewardItem(
            id = "rew_1",
            title = "30 mins Extra Gaming",
            costPence = 250L,
            category = com.example.data.RewardCategory.SCREEN_TIME.name,
            active = true
        )
        val data = TidyPayDashboardData(
            settings = FamilySettings(id = "local_family", familyName = "Taylor Family", onboarded = true),
            children = listOf(child),
            activeChild = child,
            standards = emptyList(),
            chores = emptyList(),
            rewards = listOf(reward),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "W",
            todayIsoDate = "2026-12-23",
            isPaydayDay = false
        )
        composeTestRule.setContent {
            TidyPayTheme {
                WalletAndShopScreen(
                    data = data,
                    canEditActiveChild = true,
                    initialSegment = 0,
                    onRedeemReward = {},
                    onRequestCashoutOrVoucher = { _, _ -> },
                    onTransferVault = {},
                    onUpdateSavingsGoal = { _, _ -> },
                    onOpenParentMode = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("rewards_category_filter_row").assertIsDisplayed()
        composeTestRule.onNodeWithText("All Rewards").assertIsDisplayed()
        composeTestRule.onNode(
            hasText("Screen Time", substring = true) and
                hasAnyAncestor(hasTestTag("rewards_category_filter_row"))
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText("30 mins Extra Gaming").assertIsDisplayed()
    }

    @Test
    fun `extra chores empty state hides zero-count filters and opens Suggest a Job sheet`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val child = ChildProfile(id = "child_1", name = "Alex", initial = "A")
        val data = TidyPayDashboardData(
            settings = FamilySettings(id = "local_family", familyName = "Taylor Family", onboarded = true),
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
            todayDayCode = "W",
            todayIsoDate = "2026-12-23",
            isPaydayDay = false
        )
        var openedAdmin = false
        composeTestRule.setContent {
            TidyPayTheme {
                EarnMoneyScreen(
                    data = data,
                    canEditActiveChild = true,
                    proofStore = LocalProofStore(context),
                    proofVersion = 0,
                    onBackClick = {},
                    onClaimChore = {},
                    onReleaseChore = {},
                    onSubmitChoreForApproval = {},
                    onChorePhotoAttached = { _, _ -> },
                    onOpenParentMode = { openedAdmin = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("filter_cat_all").assertDoesNotExist()
        composeTestRule.onNodeWithText("No extra jobs posted right now").assertIsDisplayed()
        composeTestRule.onNodeWithText("Admin HQ", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("empty_chores_primary_cta").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertFalse("Empty chores CTA should stay child-friendly rather than opening Admin HQ", openedAdmin)
        composeTestRule.onNodeWithTag("kid_proposal_title_input").assertIsDisplayed()
    }

    @Test
    fun `new starter weekly streak shows pre-join dashes with zero exclamation marks and no GBP pill`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val wednesdayNoonUtc = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.parse("2026-12-23 12:00")!!.time

        val newChild = ChildProfile(
            id = "child_new",
            name = "Sam",
            initial = "S",
            avatarColorHex = "#1A46A0",
            balancePence = 0L,
            weeklyEarnedPence = 0L,
            currentStreakDays = 0L,
            weekCompletedDays = emptyList(),
            createdAtEpochMs = wednesdayNoonUtc
        )
        val data = TidyPayDashboardData(
            settings = FamilySettings(id = "local_family", familyName = "Smith", onboarded = true),
            children = listOf(newChild),
            activeChild = newChild,
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "W",
            todayIsoDate = "2026-12-23",
            isPaydayDay = false
        )
        composeTestRule.setContent {
            TidyPayTheme {
                HomeDashboardScreen(
                    data = data,
                    canEditActiveChild = true,
                    proofStore = LocalProofStore(context),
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
                    onDismissNotice = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("GBP").assertDoesNotExist()
        composeTestRule.onNodeWithText("Start Day 1 of 5").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_streak_history_row"))
        composeTestRule.onNodeWithTag("home_streak_history_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_week_summary_card").assertDoesNotExist()
        composeTestRule.onNodeWithText("!").assertDoesNotExist()
    }

    @Test
    fun `vault snapshot serializer round-trips full household and rejects invalid files`() {
        val snapshot = com.example.data.VaultSnapshot(
            settings = FamilySettings(
                familyName = "Rivera Family",
                schoolCalendarRegionId = "council_kent",
                customInsetDates = listOf("2026-11-10"),
                cloudBackupEnabled = true,
                standardsUnlockDays = 5L
            ),
            children = listOf(ChildProfile(id = "c1", name = "Jordan", balancePence = 850L)),
            standards = listOf(DailyStandard(id = "s1", childId = "c1", title = "Pack school bag", schoolOnly = true)),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            pairedDevices = listOf(
                com.example.data.PairedDevice(
                    peerId = "peer_1",
                    deviceName = "Pixel 8a",
                    linkedChildId = "c1",
                    linkedChildName = "Jordan",
                    pairingToken = "tok_abc123",
                    remoteResetArmed = true
                )
            )
        )
        val json = com.example.data.VaultSnapshotSerializer.toJson(snapshot)
        val restored = com.example.data.VaultSnapshotSerializer.fromJson(json).getOrThrow()
        assertTrue(restored.settings.familyName == "Rivera Family")
        assertTrue(restored.settings.schoolCalendarRegionId == "council_kent")
        assertTrue(restored.settings.customInsetDates == listOf("2026-11-10"))
        assertTrue(restored.pairedDevices.size == 1 && restored.pairedDevices.first().remoteResetArmed)

        val invalid = com.example.data.VaultSnapshotSerializer.fromJson("""{"app":"OtherApp","schemaVersion":1}""")
        assertTrue("Non-TidyPay JSON must fail validation", invalid.isFailure)
    }

    @Test
    fun `nearby sync protocol encodes and decodes remote reset and photo envelopes`() {
        val resetEnv = com.example.data.NearbySyncEnvelope.RemoteReset(
            pairingToken = "secure_token_99",
            issuedAtEpochMs = 1766500000000L,
            reason = "Parent reset"
        )
        val decoded = com.example.data.NearbySyncProtocol.decode(
            com.example.data.NearbySyncProtocol.encode(resetEnv)
        ).getOrThrow() as com.example.data.NearbySyncEnvelope.RemoteReset
        assertTrue(decoded.pairingToken == "secure_token_99")
        assertTrue(decoded.reason == "Parent reset")
    }

    @Test
    fun `holiday mode and inset day auto-hide school-only habits and display badge`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val child = ChildProfile(id = "child_1", name = "Alex", initial = "A")
        val schoolHabit = DailyStandard(
            id = "std_school",
            childId = "child_1",
            title = "Pack school bag",
            schoolOnly = true
        )
        val homeHabit = DailyStandard(
            id = "std_home",
            childId = "child_1",
            title = "Make bed",
            schoolOnly = false
        )

        // Christmas holiday in England -> schoolOnly habit automatically filtered out
        val holidayData = TidyPayDashboardData(
            settings = FamilySettings(
                familyName = "Taylor Family",
                schoolCalendarRegionId = "uk_england_standard",
                onboarded = true
            ),
            children = listOf(child),
            activeChild = child,
            standards = listOf(schoolHabit, homeHabit),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "W",
            todayIsoDate = "2026-12-23",
            isPaydayDay = false
        )
        assertTrue(holidayData.activeChildStandards.map { it.id } == listOf("std_home"))
        assertTrue(holidayData.hiddenSchoolStandardsCount == 1)

        composeTestRule.setContent {
            TidyPayTheme {
                HomeDashboardScreen(
                    data = holidayData,
                    canEditActiveChild = true,
                    proofStore = LocalProofStore(context),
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
                    onDismissNotice = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Pack school bag").assertDoesNotExist()
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_calendar_mode_badge"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_calendar_mode_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Holiday Mode · Christmas Holiday").assertIsDisplayed()
    }

    @Test
    fun `admin data privacy and linked devices cards expose opt-in backup and remote reset toggle`() {
        var armedToggled = false
        val peer = com.example.data.PairedDevice(
            peerId = "peer_child_1",
            deviceName = "Alex's Phone",
            linkedChildId = "child_1",
            linkedChildName = "Alex",
            pairingToken = "tok_123",
            remoteResetArmed = false
        )
        composeTestRule.setContent {
            TidyPayTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    com.example.ui.screens.DataAndPrivacyCard(
                        settings = FamilySettings(cloudBackupEnabled = false, onboarded = true),
                        driveBackupBusy = false,
                        onToggleCloudBackup = {},
                        onToggleCloudAutoSync = {},
                        onBackupToDriveNow = {},
                        onRestoreFromDrive = {},
                        onExportLocalVault = {},
                        onImportLocalVault = {}
                    )
                    com.example.ui.screens.LinkedDevicesAndResetCard(
                        pairedDevices = listOf(peer),
                        nearbyState = com.example.data.NearbyUiState(),
                        onOpenPairSheet = {},
                        onToggleRemoteResetArmed = { _, armed -> armedToggled = armed },
                        onTriggerImmediateRemoteReset = {},
                        onRemovePairedDevice = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("data_privacy_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("toggle_drive_backup_switch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drive_backup_now_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("export_local_vault_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("remote_reset_toggle_peer_child_1").performScrollTo().performClick()
        assertTrue("Expected Remote Reset toggle callback to fire", armedToggled)
    }

    @Test
    fun `admin data privacy card opens and closes in-app privacy policy viewer`() {
        composeTestRule.setContent {
            TidyPayTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    com.example.ui.screens.DataAndPrivacyCard(
                        settings = FamilySettings(cloudBackupEnabled = false, onboarded = true),
                        driveBackupBusy = false,
                        onToggleCloudBackup = {},
                        onToggleCloudAutoSync = {},
                        onBackupToDriveNow = {},
                        onRestoreFromDrive = {},
                        onExportLocalVault = {},
                        onImportLocalVault = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule
            .onNodeWithTag("open_privacy_policy_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("privacy_policy_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("TidyPay Privacy Policy").assertIsDisplayed()
        composeTestRule.onNodeWithText("1. Local-First Family Vault").assertIsDisplayed()
        composeTestRule.onNodeWithTag("close_privacy_policy_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("privacy_policy_dialog").assertDoesNotExist()
    }

    @Test
    fun `bucket split calculator conserves pennies and computes interest and parent match`() {
        val split = com.example.data.BucketSplitCalculator.splitEarnings(
            amountPence = 333L,
            spendPct = 60,
            savePct = 30,
            givePct = 10
        )
        assertEquals(333L, split.totalPence)
        assertEquals(99L, split.savePence)
        assertEquals(33L, split.givePence)
        assertEquals(201L, split.spendPence)

        val interest = com.example.data.BucketSplitCalculator.computeWeeklyInterestPence(
            vaultBalancePence = 1000L,
            interestRateBps = 200
        )
        assertEquals(20L, interest)

        val match = com.example.data.BucketSplitCalculator.computeParentMatchPence(
            depositPence = 400L,
            matchPercent = 25
        )
        assertEquals(100L, match)
    }

    @Test
    fun `badge evaluator deterministically unlocks earned badges from real stats`() {
        val child = ChildProfile(
            id = "c_badge",
            name = "Sam",
            savedGoalPence = 550L,
            excellentCount = 3L,
            totalDonatedPence = 100L,
            totalInterestEarnedPence = 10L
        )
        val badges = com.example.data.BadgeEvaluator.evaluateEarnedBadgeIds(
            child = child,
            effectiveStreakDays = 5L
        )
        assertTrue(badges.contains("first_pound"))
        assertTrue(badges.contains("five_saved"))
        assertTrue(badges.contains("streak_3"))
        assertTrue(badges.contains("streak_5"))
        assertTrue(!badges.contains("streak_14"))
        assertTrue(badges.contains("quality_pro"))
        assertTrue(badges.contains("generous_heart"))
        assertTrue(badges.contains("compound_kid"))
    }

    @Test
    fun `pin security manager hashes with unique salts, verifies recovery code, and enforces lockout backoff`() {
        val h1 = com.example.data.PinSecurityManager.hashSecret("4829")
        val h2 = com.example.data.PinSecurityManager.hashSecret("4829")
        assertTrue(h1.saltBase64 != h2.saltBase64)
        assertTrue(com.example.data.PinSecurityManager.verifySecret("4829", h1.hashBase64, h1.saltBase64))
        assertTrue(!com.example.data.PinSecurityManager.verifySecret("1234", h1.hashBase64, h1.saltBase64))

        val code = com.example.data.PinSecurityManager.generateRecoveryCode()
        val ch = com.example.data.PinSecurityManager.hashSecret(
            com.example.data.PinSecurityManager.normalizeRecoveryCode(code)
        )
        val settings = FamilySettings(
            parentPin = "",
            pinHash = h1.hashBase64,
            pinSalt = h1.saltBase64,
            recoveryCodeHash = ch.hashBase64,
            recoveryCodeSalt = ch.saltBase64
        )
        assertTrue(com.example.data.PinSecurityManager.verifyPin("4829", settings))
        assertTrue(com.example.data.PinSecurityManager.verifyRecoveryCode(code.lowercase(), settings))
        assertEquals(0L, com.example.data.PinSecurityManager.lockoutDurationMs(4))
        assertEquals(15_000L, com.example.data.PinSecurityManager.lockoutDurationMs(5))
        assertEquals(30_000L, com.example.data.PinSecurityManager.lockoutDurationMs(6))
        assertEquals(60_000L, com.example.data.PinSecurityManager.lockoutDurationMs(8))
    }

    @Test
    fun `vault snapshot v4 omits plaintext pin and round-trips new upgrade fields`() {
        val h = com.example.data.PinSecurityManager.hashSecret("9081")
        val snapshot = com.example.data.VaultSnapshot(
            settings = FamilySettings(
                familyName = "Patel Family",
                parentPin = "9081",
                pinHash = h.hashBase64,
                pinSalt = h.saltBase64,
                spendSplitPct = 70,
                saveSplitPct = 20,
                giveSplitPct = 10,
                savingsInterestRateBps = 200,
                parentMatchPercent = 25,
                onboarded = true
            ),
            children = listOf(
                ChildProfile(
                    id = "c1",
                    name = "Maya",
                    giveBalancePence = 150L,
                    ageMode = com.example.data.ChildAgeMode.TEEN.name,
                    earnedBadgeIds = listOf("first_pound", "five_saved")
                )
            ),
            standards = emptyList(),
            chores = listOf(
                ChoreJob(
                    id = "ch1",
                    title = "Hoover Rug",
                    durationMins = 20L,
                    timerRemainingSeconds = 600L
                )
            ),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList()
        )
        val json = com.example.data.VaultSnapshotSerializer.toJson(snapshot)
        assertTrue("Exported backup JSON must never contain plaintext parentPin", !json.contains("\"parentPin\""))
        assertTrue("Exported backup JSON must not leak PIN digits", !json.contains("9081"))

        val parsed = com.example.data.VaultSnapshotSerializer.fromJson(json).getOrThrow()
        assertEquals(70, parsed.settings.spendSplitPct)
        assertEquals(20, parsed.settings.saveSplitPct)
        assertEquals(10, parsed.settings.giveSplitPct)
        assertEquals(200, parsed.settings.savingsInterestRateBps)
        assertEquals(25, parsed.settings.parentMatchPercent)
        assertEquals(150L, parsed.children.first().giveBalancePence)
        assertEquals(com.example.data.ChildAgeMode.TEEN, parsed.children.first().ageModeEnum)
        assertEquals(600L, parsed.chores.first().timerRemainingSeconds)
    }

    @Test
    fun `migration 3 to 4 preserves existing rows and adds new columns cleanly`() {
        val supportDb = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
            .create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(
                    ApplicationProvider.getApplicationContext()
                ).name(null).callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {}
                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                }).build()
            ).writableDatabase

        supportDb.execSQL("CREATE TABLE family_settings (id TEXT PRIMARY KEY NOT NULL, familyName TEXT NOT NULL, parentPin TEXT NOT NULL)")
        supportDb.execSQL("INSERT INTO family_settings VALUES ('primary', 'Legacy Family', '1234')")
        supportDb.execSQL("CREATE TABLE children (id TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL)")
        supportDb.execSQL("INSERT INTO children VALUES ('child_legacy', 'Leo')")
        supportDb.execSQL("CREATE TABLE chores (id TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL)")
        supportDb.execSQL("INSERT INTO chores VALUES ('chore_legacy', 'Sweep Patio')")

        com.example.data.TidyPayDatabase.MIGRATION_3_4.migrate(supportDb)

        supportDb.query("SELECT familyName, spendSplitPct, saveSplitPct, giveSplitPct, pinHash FROM family_settings WHERE id = 'primary'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Legacy Family", c.getString(0))
            assertEquals(100, c.getInt(1))
            assertEquals(0, c.getInt(2))
            assertEquals(0, c.getInt(3))
            assertEquals("", c.getString(4))
        }
        supportDb.query("SELECT name, giveBalancePence, ageMode FROM children WHERE id = 'child_legacy'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Leo", c.getString(0))
            assertEquals(0L, c.getLong(1))
            assertEquals("EARNER", c.getString(2))
        }
        supportDb.query("SELECT title, timerStartedEpochMs, timerRemainingSeconds FROM chores WHERE id = 'chore_legacy'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Sweep Patio", c.getString(0))
            assertEquals(0L, c.getLong(1))
            assertEquals(0L, c.getLong(2))
        }
        supportDb.close()
    }

    @Test
    fun `buckets overview, milestone badges, and chore timer ui render correctly`() {
        val child = ChildProfile(
            id = "c_ui",
            name = "Ava",
            balancePence = 600L,
            savedGoalPence = 500L,
            giveBalancePence = 150L,
            currentStreakDays = 3L
        )
        val settings = FamilySettings(
            spendSplitPct = 70,
            saveSplitPct = 20,
            giveSplitPct = 10,
            savingsInterestRateBps = 200,
            parentMatchPercent = 25,
            onboarded = true
        )
        val chore = ChoreJob(
            id = "ch_timer",
            title = "Tidy Desk",
            durationMins = 10L,
            status = ChoreStatus.IN_PROGRESS.name,
            claimedByChildId = child.id
        )
        composeTestRule.setContent {
            TidyPayTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    com.example.ui.components.BucketsOverviewCard(
                        child = child,
                        settings = settings,
                        onDonateFromGiveJar = { _, _ -> }
                    )
                    com.example.ui.components.MilestoneBadgesShelf(
                        child = child,
                        effectiveStreakDays = 3L,
                        transactions = emptyList()
                    )
                    com.example.ui.components.ChoreFocusTimerPanel(
                        chore = chore,
                        onStart = {},
                        onPause = {},
                        onReset = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("buckets_overview_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("log_give_donation_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("milestone_badges_shelf").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("chore_timer_panel_ch_timer").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("chore_timer_value_ch_timer", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `pin unlock dialog shows lockout state and submits recovery code`() {
        var recoveredCode: String? = null
        composeTestRule.setContent {
            TidyPayTheme {
                PinUnlockDialog(
                    onDismiss = {},
                    onUnlocked = {},
                    onVerifyPin = {},
                    lockoutUntilEpochMs = System.currentTimeMillis() + 15_000L,
                    hasRecoveryCode = true,
                    onSubmitRecoveryCode = { recoveredCode = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parent_pin_error", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("forgot_pin_recovery_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recovery_code_input").performScrollTo().performTextInput("ABCD-2345")
        composeTestRule.onNodeWithTag("recovery_code_submit").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("ABCD-2345", recoveredCode)
    }

    @Test
    fun `family insights calculator computes real metrics, 7-day bars, and formatted weekly report`() {
        val childA = ChildProfile(
            id = "c_a",
            name = "Mia",
            balancePence = 600L,
            savedGoalPence = 400L,
            giveBalancePence = 100L,
            weeklyEarnedPence = 800L,
            currentStreakDays = 4L,
            weekCompletedDays = listOf("M", "T", "W", "Th"),
            ageMode = com.example.data.ChildAgeMode.EXPLORER.name
        )
        val childB = ChildProfile(
            id = "c_b",
            name = "Noah",
            balancePence = 900L,
            savedGoalPence = 500L,
            giveBalancePence = 200L,
            weeklyEarnedPence = 1200L,
            currentStreakDays = 5L,
            weekCompletedDays = listOf("M", "T", "W", "Th", "F"),
            ageMode = com.example.data.ChildAgeMode.TEEN.name
        )
        val settings = FamilySettings(
            familyName = "Taylor Family",
            currencySymbol = "£",
            standardsUnlockDays = 5L,
            weeklyBudgetPence = 2000L,
            onboarded = true
        )
        val tx = com.example.data.WalletTransaction(
            id = "tx_1",
            childId = "c_b",
            childName = "Noah",
            title = "Mow Lawn",
            type = com.example.data.TransactionType.EARN_CHORE.name,
            amountPence = 500L,
            createdAtEpochMs = System.currentTimeMillis()
        )
        val snapshot = com.example.data.FamilyInsightsCalculator.compute(
            settings = settings,
            children = listOf(childA, childB),
            chores = emptyList(),
            transactions = listOf(tx),
            todayDayCode = "F",
            todayIsoDate = "2026-12-25",
            filterChildId = null
        )
        assertEquals(2000L, snapshot.totalWeeklyEarnedPence)
        assertEquals(1500L, snapshot.totalSpendPence)
        assertEquals(900L, snapshot.totalSavePence)
        assertEquals(300L, snapshot.totalGivePence)
        assertEquals(1, snapshot.choresApprovedThisWeek)
        assertEquals(7, snapshot.dailyBars.size)
        assertEquals(2, snapshot.childRows.size)
        assertTrue(snapshot.childRows.first { it.child.id == "c_b" }.isUnlocked)
        assertTrue(!snapshot.childRows.first { it.child.id == "c_a" }.isUnlocked)

        val reportText = com.example.data.FamilyInsightsCalculator.formatWeeklyReportText(snapshot)
        assertTrue(reportText.contains("Taylor Family"))
        assertTrue(reportText.contains("Mia"))
        assertTrue(reportText.contains("Noah"))
        assertTrue(reportText.contains("Unlocked"))
    }

    @Test
    fun `parent mode insights tab renders charts, report cards, share CTA, and template pack browser`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val child = ChildProfile(
            id = "child_1",
            name = "Maya",
            balancePence = 700L,
            savedGoalPence = 350L,
            giveBalancePence = 150L,
            weeklyEarnedPence = 900L,
            currentStreakDays = 3L,
            weekCompletedDays = listOf("M", "T", "W"),
            ageMode = com.example.data.ChildAgeMode.EARNER.name
        )
        val data = TidyPayDashboardData(
            settings = FamilySettings(id = "local_family", familyName = "Taylor Family", onboarded = true),
            children = listOf(child),
            activeChild = child,
            standards = emptyList(),
            chores = listOf(ChoreJob(id = "ch_existing", title = "5-Minute Toy Patrol")),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "W",
            todayIsoDate = "2026-12-23",
            isPaydayDay = false
        )
        var shareTriggered = false
        var importedChoresCount = 0
        composeTestRule.setContent {
            TidyPayTheme {
                ParentModeScreen(
                    data = data,
                    deviceOwnerChildId = "",
                    lastBehaviorUndo = null,
                    proofStore = LocalProofStore(context),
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
                    onShareWeeklyReport = { shareTriggered = true },
                    onImportChoreTemplates = { importedChoresCount = it.size }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Switch to Insights tab -> verify KPIs, charts, report card, and Share CTA
        composeTestRule.onNodeWithTag("parent_tab_insights").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parent_insights_dashboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_hq_scroll_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("admin_share_weekly_report_button"))
        composeTestRule.onNodeWithTag("admin_share_weekly_report_button").assertIsDisplayed().performClick()
        assertTrue("Expected Share Weekly Report callback to fire", shareTriggered)

        // Switch to House -> Chores segment -> open Template Pack Browser -> import selected chores
        composeTestRule.onNodeWithTag("parent_tab_house").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("house_segment_chores").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_open_chore_packs_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("template_pack_browser_sheet").assertIsDisplayed()
        // "Put Toys Away" already exists so should be marked Already Added & excluded from default import count
        composeTestRule.onNodeWithTag("template_pack_list")
            .performScrollToNode(androidx.compose.ui.test.hasText("Already Added", substring = true))
        composeTestRule.onNodeWithText("Already Added", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("template_pack_import_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Expected non-duplicate chores from pack to be imported", importedChoresCount > 0)
    }

    @Test
    fun `adaptive age modes tailor home, chores, and buckets for Explorer and Teen children`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val explorer = ChildProfile(
            id = "c_exp",
            name = "Lily",
            balancePence = 300L,
            savedGoalPence = 200L,
            giveBalancePence = 50L,
            weekCompletedDays = listOf("M", "T"),
            ageMode = com.example.data.ChildAgeMode.EXPLORER.name
        )
        val teen = ChildProfile(
            id = "c_teen",
            name = "Ethan",
            balancePence = 1500L,
            savedGoalPence = 1000L,
            giveBalancePence = 250L,
            weeklyEarnedPence = 1000L,
            weekCompletedDays = listOf("M", "T", "W"),
            ageMode = com.example.data.ChildAgeMode.TEEN.name
        )
        val settings = FamilySettings(
            familyName = "Taylor Family",
            weeklyBudgetPence = 2000L,
            savingsInterestRateBps = 200,
            onboarded = true
        )
        val sampleChore = ChoreJob(
            id = "ch_lawn",
            title = "Mow Lawn",
            rewardPence = 500L,
            durationMins = 30L,
            status = ChoreStatus.AVAILABLE.name
        )

        var useTeen by mutableStateOf(false)
        var showBuckets by mutableStateOf(false)
        composeTestRule.setContent {
            TidyPayTheme {
                val active = if (useTeen) teen else explorer
                val data = TidyPayDashboardData(
                    settings = settings,
                    children = listOf(explorer, teen),
                    activeChild = active,
                    standards = emptyList(),
                    chores = listOf(sampleChore),
                    rewards = emptyList(),
                    transactions = emptyList(),
                    spotChecks = emptyList(),
                    issues = emptyList(),
                    behaviorPresets = emptyList(),
                    notices = emptyList(),
                    todayDayCode = "W",
                    todayIsoDate = "2026-12-23",
                    isPaydayDay = false
                )
                if (showBuckets) {
                    com.example.ui.components.BucketsOverviewCard(
                        child = active,
                        settings = settings,
                        onDonateFromGiveJar = { _, _ -> }
                    )
                } else {
                    HomeDashboardScreen(
                        data = data,
                        canEditActiveChild = true,
                        proofStore = LocalProofStore(context),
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
                        onDismissNotice = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        // Explorer Home: Explorer quest banner visible, Teen telemetry pill absent
        composeTestRule.onNodeWithTag("home_explorer_quest_banner", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_teen_telemetry_pill", useUnmergedTree = true).assertDoesNotExist()

        // Explorer Buckets: friendly Money Jars
        showBuckets = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("My 3 Money Jars").assertIsDisplayed()
        composeTestRule.onNodeWithText("Spend Jar").assertIsDisplayed()

        // Teen Buckets: Portfolio & Buckets + Liquid Spend
        useTeen = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Portfolio & Buckets").assertIsDisplayed()
        composeTestRule.onNodeWithText("Liquid Spend").assertIsDisplayed()

        // Teen Home: Teen telemetry pill visible (below Today's Focus), Explorer quest banner absent
        showBuckets = false
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_explorer_quest_banner", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_teen_telemetry_pill"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_teen_telemetry_pill", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun familyGoalAndAllowanceEngineComputesDecisionsAndScopedContributions() {
        val qualifiedChild = ChildProfile(
            id = "c1",
            name = "Maya",
            weekCompletedDays = listOf("M", "T", "W", "Th", "F"),
            currentStreakDays = 5L
        )
        val perfectWeekChild = ChildProfile(
            id = "c2",
            name = "Leo",
            weekCompletedDays = listOf("M", "T", "W", "Th", "F", "Sa", "Su"),
            currentStreakDays = 7L
        )
        val shortWeekChild = ChildProfile(
            id = "c3",
            name = "Zoe",
            weekCompletedDays = listOf("M", "T"),
            currentStreakDays = 2L
        )

        val gatedSettings = FamilySettings(
            standardsUnlockDays = 5L,
            allowanceEnabled = true,
            weeklyAllowancePence = 500L,
            allowanceRequiresStandards = true,
            streakBonusPence = 100L,
            sharedGoalTitle = "Family Movie & Pizza Night",
            sharedGoalTargetPence = 1500L,
            sharedGoalSavedPence = 450L,
            sharedGoalActive = true,
            sharedGoalResetEpochMs = 2000L
        )

        val gatedDecisions = com.example.data.FamilyGoalAndAllowanceEngine.computeWeeklyAllowanceDecisions(
            settings = gatedSettings,
            children = listOf(qualifiedChild, perfectWeekChild, shortWeekChild)
        ).associateBy { it.childId }

        assertTrue(gatedDecisions.getValue("c1").qualified)
        assertEquals(500L, gatedDecisions.getValue("c1").totalPence)
        assertEquals(0L, gatedDecisions.getValue("c1").streakBonusPence)

        assertTrue(gatedDecisions.getValue("c2").qualified)
        assertEquals(600L, gatedDecisions.getValue("c2").totalPence)
        assertEquals(100L, gatedDecisions.getValue("c2").streakBonusPence)

        assertFalse(gatedDecisions.getValue("c3").qualified)
        assertEquals(0L, gatedDecisions.getValue("c3").totalPence)

        // Unconditional allowance pays everyone regardless of standards days
        val ungatedDecisions = com.example.data.FamilyGoalAndAllowanceEngine.computeWeeklyAllowanceDecisions(
            settings = gatedSettings.copy(allowanceRequiresStandards = false),
            children = listOf(shortWeekChild)
        )
        assertTrue(ungatedDecisions.single().qualified)
        assertEquals(500L, ungatedDecisions.single().totalPence)

        // Per-child shared goal contributions ignore historical transactions prior to sharedGoalResetEpochMs
        val txs = listOf(
            WalletTransaction(
                id = "old_tx",
                childId = "c1",
                childName = "Maya",
                title = "Old Family Goal",
                type = TransactionType.FAMILY_GOAL_CONTRIBUTION.name,
                amountPence = -500L,
                createdAtEpochMs = 1500L
            ),
            WalletTransaction(
                id = "new_tx_1",
                childId = "c1",
                childName = "Maya",
                title = "Family Goal: Movie",
                type = TransactionType.FAMILY_GOAL_CONTRIBUTION.name,
                amountPence = -250L,
                createdAtEpochMs = 2500L
            ),
            WalletTransaction(
                id = "new_tx_2",
                childId = "c2",
                childName = "Leo",
                title = "Family Goal: Movie",
                type = TransactionType.FAMILY_GOAL_CONTRIBUTION.name,
                amountPence = -100L,
                createdAtEpochMs = 3000L
            )
        )
        val contribs = com.example.data.FamilyGoalAndAllowanceEngine.computeGoalContributions(
            settings = gatedSettings,
            children = listOf(qualifiedChild, perfectWeekChild, shortWeekChild),
            transactions = txs
        )
        assertEquals("c1", contribs[0].childId)
        assertEquals(250L, contribs[0].contributedPence)
        assertEquals("c2", contribs[1].childId)
        assertEquals(100L, contribs[1].contributedPence)
        assertEquals(0L, contribs[2].contributedPence)
    }

    @Test
    fun roomMigration4To5PreservesSettingsAndAddsGoalAndAllowanceDefaults() {
        val db = android.database.sqlite.SQLiteDatabase.create(null)
        try {
            db.execSQL(
                """
                CREATE TABLE family_settings (
                    id TEXT NOT NULL PRIMARY KEY,
                    familyName TEXT NOT NULL,
                    currencySymbol TEXT NOT NULL,
                    spendSplitPct INTEGER NOT NULL DEFAULT 100
                )
                """.trimIndent()
            )
            db.execSQL(
                "INSERT INTO family_settings (id, familyName, currencySymbol, spendSplitPct) VALUES ('primary', 'Patel Family', '£', 70)"
            )

            // Wrap SQLiteDatabase with a lightweight SupportSQLiteDatabase adapter for MIGRATION_4_5
            val supportDb = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
                .create(
                    androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(
                        androidx.test.core.app.ApplicationProvider.getApplicationContext()
                    )
                        .name("migration_4_5_test.db")
                        .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(4) {
                            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                                db.execSQL(
                                    """
                                    CREATE TABLE family_settings (
                                        id TEXT NOT NULL PRIMARY KEY,
                                        familyName TEXT NOT NULL,
                                        currencySymbol TEXT NOT NULL
                                    )
                                    """.trimIndent()
                                )
                                db.execSQL(
                                    "INSERT INTO family_settings (id, familyName, currencySymbol) VALUES ('primary', 'Patel Family', '£')"
                                )
                            }
                            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                        })
                        .build()
                ).writableDatabase

            try {
                com.example.data.TidyPayDatabase.MIGRATION_4_5.migrate(supportDb)
                supportDb.query(
                    "SELECT familyName, sharedGoalTitle, sharedGoalTargetPence, sharedGoalSavedPence, sharedGoalActive, sharedGoalResetEpochMs, allowanceEnabled, weeklyAllowancePence, allowanceRequiresStandards, streakBonusPence, lastAllowanceWeekKey FROM family_settings WHERE id = 'primary'"
                ).use { c ->
                    assertTrue(c.moveToFirst())
                    assertEquals("Patel Family", c.getString(0))
                    assertEquals("", c.getString(1))
                    assertEquals(0L, c.getLong(2))
                    assertEquals(0L, c.getLong(3))
                    assertEquals(0, c.getInt(4))
                    assertEquals(0L, c.getLong(5))
                    assertEquals(0, c.getInt(6))
                    assertEquals(0L, c.getLong(7))
                    assertEquals(1, c.getInt(8))
                    assertEquals(0L, c.getLong(9))
                    assertEquals("", c.getString(10))
                }
            } finally {
                supportDb.close()
                androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
                    .deleteDatabase("migration_4_5_test.db")
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun vaultSnapshotSerializerRoundTripsSharedGoalAndAllowanceSettings() {
        val originalSettings = FamilySettings(
            familyName = "Carter Household",
            sharedGoalTitle = "Family Bowling Outing",
            sharedGoalTargetPence = 3000L,
            sharedGoalSavedPence = 1250L,
            sharedGoalActive = true,
            sharedGoalResetEpochMs = 1700000000000L,
            allowanceEnabled = true,
            weeklyAllowancePence = 500L,
            allowanceRequiresStandards = false,
            streakBonusPence = 150L,
            lastAllowanceWeekKey = "2026-W52",
            onboarded = true
        )
        val snapshot = VaultSnapshot(
            schemaVersion = VaultSnapshot.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = 1700000005000L,
            settings = originalSettings,
            children = emptyList(),
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList()
        )
        val json = VaultSnapshotSerializer.toJson(snapshot)
        val restored = VaultSnapshotSerializer.fromJson(json).getOrThrow()
        assertEquals(VaultSnapshot.CURRENT_SCHEMA_VERSION, restored.schemaVersion)
        assertEquals("Family Bowling Outing", restored.settings.sharedGoalTitle)
        assertEquals(3000L, restored.settings.sharedGoalTargetPence)
        assertEquals(1250L, restored.settings.sharedGoalSavedPence)
        assertTrue(restored.settings.sharedGoalActive)
        assertEquals(1700000000000L, restored.settings.sharedGoalResetEpochMs)
        assertTrue(restored.settings.allowanceEnabled)
        assertEquals(500L, restored.settings.weeklyAllowancePence)
        assertFalse(restored.settings.allowanceRequiresStandards)
        assertEquals(150L, restored.settings.streakBonusPence)
        assertEquals("2026-W52", restored.settings.lastAllowanceWeekKey)
    }

    @Test
    fun sharedFamilyGoalCardAndAllowanceSettingsCardRenderAndTriggerActions() {
        val child = ChildProfile(
            id = "c_mia",
            name = "Mia",
            balancePence = 800L,
            pointsBalance = 800L,
            weekCompletedDays = listOf("M", "T", "W", "Th", "F"),
            ageMode = com.example.data.ChildAgeMode.EXPLORER.name
        )
        val settings = FamilySettings(
            familyName = "Evans Family",
            currencySymbol = "£",
            standardsUnlockDays = 5L,
            sharedGoalTitle = "Family Movie & Pizza Night",
            sharedGoalTargetPence = 1500L,
            sharedGoalSavedPence = 350L,
            sharedGoalActive = true,
            sharedGoalResetEpochMs = 1000L,
            allowanceEnabled = true,
            weeklyAllowancePence = 500L,
            allowanceRequiresStandards = true,
            streakBonusPence = 100L,
            onboarded = true
        )
        val txs = listOf(
            WalletTransaction(
                id = "tx_g1",
                childId = "c_mia",
                childName = "Mia",
                title = "Family Goal: Family Movie & Pizza Night",
                type = TransactionType.FAMILY_GOAL_CONTRIBUTION.name,
                amountPence = -350L,
                createdAtEpochMs = 2000L
            )
        )

        var contributedPence = 0L
        var savedAllowanceTuple: Triple<Boolean, Long, Long>? = null
        var distributedClicked = false
        var showAdminCard by mutableStateOf(false)

        composeTestRule.setContent {
            TidyPayTheme {
                if (!showAdminCard) {
                    com.example.ui.components.SharedFamilyGoalCard(
                        settings = settings,
                        activeChild = child,
                        children = listOf(child),
                        transactions = txs,
                        canEdit = true,
                        onContribute = { contributedPence = it }
                    )
                } else {
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier.verticalScroll(
                            androidx.compose.foundation.rememberScrollState()
                        )
                    ) {
                        com.example.ui.screens.AllowancePackSettingsCard(
                            settings = settings,
                            children = listOf(child),
                            onSaveAllowance = { enabled, weekly, _, bonus ->
                                savedAllowanceTuple = Triple(enabled, weekly, bonus)
                            },
                            onDistributeNow = { distributedClicked = true }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        // Explorer adaptive heading + goal title + contributor pill
        composeTestRule.onNodeWithText("Family Team Goal").assertIsDisplayed()
        composeTestRule.onNodeWithText("Family Movie & Pizza Night").assertIsDisplayed()
        composeTestRule.onNodeWithText("Mia: £3.50").assertIsDisplayed()

        // Chip in £1.00
        composeTestRule.onNodeWithTag("shared_goal_contribute_100").performClick()
        assertEquals(100L, contributedPence)

        // Switch to Admin HQ Allowance Pack card
        showAdminCard = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("allowance_preset_teen").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("save_allowance_pack_button").performScrollTo().performClick()
        assertEquals(Triple(true, 1000L, 200L), savedAllowanceTuple)

        composeTestRule.onNodeWithTag("distribute_allowance_now_button").performScrollTo().performClick()
        assertTrue(distributedClicked)
    }

    @Test
    fun choreRotationEngineAdvancesTurnsBalancesWorkloadAndHandlesRollovers() {
        val mia = ChildProfile(id = "c_mia", name = "Mia")
        val leo = ChildProfile(id = "c_leo", name = "Leo")
        val children = listOf(mia, leo)
        val validIds = setOf("c_mia", "c_leo")

        val dishes = ChoreJob(
            id = "ch_dishes",
            title = "Empty Dishwasher",
            durationMins = 20L,
            rewardPence = 200L,
            scheduleType = ChoreScheduleType.DAILY.name,
            status = ChoreStatus.AVAILABLE.name,
            assignedChildId = "c_mia",
            rotationChildIds = listOf("c_mia", "c_leo"),
            rotationCursor = 0
        )
        val bins = ChoreJob(
            id = "ch_bins",
            title = "Take Out Recycling",
            durationMins = 20L,
            rewardPence = 250L,
            scheduleType = ChoreScheduleType.WEEKLY.name,
            status = ChoreStatus.AVAILABLE.name,
            assignedChildId = "c_mia",
            rotationChildIds = listOf("c_mia", "c_leo"),
            rotationCursor = 0
        )
        val inFlight = ChoreJob(
            id = "ch_vacuum",
            title = "Vacuum Hallway",
            durationMins = 15L,
            rewardPence = 200L,
            scheduleType = ChoreScheduleType.DAILY.name,
            status = ChoreStatus.IN_PROGRESS.name,
            assignedChildId = "c_mia",
            rotationChildIds = listOf("c_mia", "c_leo"),
            rotationCursor = 0
        )

        // 1. Single advance wraps cleanly from Mia -> Leo
        val nextTurn = com.example.data.ChoreRotationEngine.advanceChoreTurn(dishes, validIds)
        assertEquals("c_leo", nextTurn?.nextAssignedChildId)
        assertEquals(1, nextTurn?.nextCursor)

        // 2. Daily rollover rotates available DAILY chore, skips WEEKLY and IN_PROGRESS chores
        val dailyRollover = com.example.data.ChoreRotationEngine.computeRolloverRotations(
            chores = listOf(dishes, bins, inFlight),
            validChildIds = validIds,
            needsDailyReset = true,
            needsWeeklyReset = false
        )
        assertEquals(1, dailyRollover.size)
        assertEquals("ch_dishes", dailyRollover.first().choreId)
        assertEquals("c_leo", dailyRollover.first().nextAssignedChildId)

        // 3. Weekly rollover includes both available DAILY and WEEKLY chores, still skips IN_PROGRESS
        val weeklyRollover = com.example.data.ChoreRotationEngine.computeRolloverRotations(
            chores = listOf(dishes, bins, inFlight),
            validChildIds = validIds,
            needsDailyReset = true,
            needsWeeklyReset = true
        )
        assertEquals(setOf("ch_dishes", "ch_bins"), weeklyRollover.map { it.choreId }.toSet())

        // 4. Fairness snapshot flags heavy imbalance when Mia holds all 55 mins and Leo has 0
        val unbalanced = com.example.data.ChoreRotationEngine.computeFairnessSnapshot(
            children = children,
            chores = listOf(dishes, bins, inFlight),
            transactions = emptyList()
        )
        assertEquals(0, unbalanced.fairnessScorePercent)
        assertEquals(com.example.data.FairnessLevel.NEEDS_REBALANCE, unbalanced.level)
        assertEquals(3, unbalanced.rotatingChoreCount)

        // 5. Auto-balance assigns available rotating chores to minimize sibling workload gap
        val balanceUpdates = com.example.data.ChoreRotationEngine.computeAutoBalanceUpdates(
            children = children,
            chores = listOf(dishes, bins, inFlight)
        )
        val rebalancedChores = listOf(dishes, bins, inFlight).map { chore ->
            val upd = balanceUpdates.firstOrNull { it.choreId == chore.id }
            if (upd != null) chore.copy(assignedChildId = upd.nextAssignedChildId, rotationCursor = upd.nextCursor) else chore
        }
        val balancedSnapshot = com.example.data.ChoreRotationEngine.computeFairnessSnapshot(
            children = children,
            chores = rebalancedChores,
            transactions = emptyList()
        )
        // Mia has 15m in-flight + 20m = 35m vs Leo 20m -> or Leo gets both 20m = 40m vs Mia 15m?
        // Greedy LPT: start load Mia=15, Leo=0. 1st 20m -> Leo (20). 2nd 20m -> Mia (35). Result: Mia 35m, Leo 20m -> score 57% (improved from 0%).
        assertTrue(balancedSnapshot.fairnessScorePercent > unbalanced.fairnessScorePercent)
        assertEquals(1, balanceUpdates.size)
        assertEquals("c_leo", balanceUpdates.first().nextAssignedChildId)
    }

    @Test
    fun roomMigration5To6PreservesChoresAndAddsRotationDefaults() {
        val supportDb = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
            .create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(
                    androidx.test.core.app.ApplicationProvider.getApplicationContext()
                )
                    .name("migration_5_6_test.db")
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(5) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE chores (
                                    id TEXT NOT NULL PRIMARY KEY,
                                    title TEXT NOT NULL,
                                    rewardPence INTEGER NOT NULL
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                "INSERT INTO chores (id, title, rewardPence) VALUES ('ch_1', 'Sweep Kitchen', 250)"
                            )
                        }

                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            ).writableDatabase

        try {
            com.example.data.TidyPayDatabase.MIGRATION_5_6.migrate(supportDb)
            supportDb.query(
                "SELECT title, rewardPence, rotationChildIds, rotationCursor FROM chores WHERE id = 'ch_1'"
            ).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Sweep Kitchen", c.getString(0))
                assertEquals(250L, c.getLong(1))
                assertEquals("", c.getString(2))
                assertEquals(0, c.getInt(3))
            }
        } finally {
            supportDb.close()
            androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
                .deleteDatabase("migration_5_6_test.db")
        }
    }

    @Test
    fun vaultSnapshotSerializerRoundTripsChoreRotationFields() {
        val rotatingChore = ChoreJob(
            id = "ch_rot_1",
            title = "Load Dishwasher",
            rewardPence = 150L,
            durationMins = 15L,
            scheduleType = ChoreScheduleType.DAILY.name,
            assignedChildId = "c_leo",
            rotationChildIds = listOf("c_mia", "c_leo", "c_sam"),
            rotationCursor = 1
        )
        val snapshot = VaultSnapshot(
            schemaVersion = VaultSnapshot.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = 1700000100000L,
            settings = FamilySettings(familyName = "Taylor Family", onboarded = true),
            children = emptyList(),
            standards = emptyList(),
            chores = listOf(rotatingChore),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList()
        )
        val json = VaultSnapshotSerializer.toJson(snapshot)
        val restored = VaultSnapshotSerializer.fromJson(json).getOrThrow()
        assertEquals(VaultSnapshot.CURRENT_SCHEMA_VERSION, restored.schemaVersion)
        assertEquals(1, restored.chores.size)
        val restoredChore = restored.chores.first()
        assertEquals(listOf("c_mia", "c_leo", "c_sam"), restoredChore.rotationChildIds)
        assertEquals(1, restoredChore.rotationCursor)
        assertEquals("c_leo", restoredChore.assignedChildId)
        assertEquals("c_sam", restoredChore.nextRotationChildId())
    }

    @Test
    fun siblingFairnessCardAndChoreEditorRotationUiWorkCorrectly() {
        val mia = ChildProfile(id = "c_mia", name = "Mia", avatarColorHex = "#2563EB")
        val leo = ChildProfile(id = "c_leo", name = "Leo", avatarColorHex = "#10B981")
        val children = listOf(mia, leo)
        val chores = listOf(
            ChoreJob(
                id = "ch_1",
                title = "Empty Bins",
                durationMins = 20L,
                rewardPence = 200L,
                assignedChildId = "c_mia",
                rotationChildIds = listOf("c_mia", "c_leo"),
                rotationCursor = 0
            )
        )

        var rotatedAll = false
        var autoBalanced = false
        var savedRotation: List<String>? = null
        var savedAssigned: String? = null
        var showEditor by mutableStateOf(false)

        composeTestRule.setContent {
            TidyPayTheme {
                if (!showEditor) {
                    com.example.ui.components.SiblingFairnessCard(
                        children = children,
                        chores = chores,
                        transactions = emptyList(),
                        currencySymbol = "£",
                        onRotateAll = { rotatedAll = true },
                        onAutoBalance = { autoBalanced = true }
                    )
                } else {
                    com.example.ui.screens.ChoreEditorDialog(
                        initial = null,
                        children = children,
                        currencySymbol = "£",
                        onDismiss = {},
                        onSave = { _, _, _, _, _, _, _, _, _, _, _, assignedId, _, _, rotationIds ->
                            savedAssigned = assignedId
                            savedRotation = rotationIds
                        }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sibling_fairness_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fairness_status_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fairness_rotate_all_button").performClick()
        assertTrue(rotatedAll)
        composeTestRule.onNodeWithTag("fairness_auto_balance_button").performClick()
        assertTrue(autoBalanced)

        // Open ChoreEditorDialog, enter title, pick Auto-Rotate mode, and save
        showEditor = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chore_editor_title").performTextInput("Feed the Dog")
        composeTestRule.onNodeWithText("Repeats").performScrollTo()
        composeTestRule.onNodeWithTag("chore_assign_mode_rotate").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Turn order: Mia → Leo → repeats automatically").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("chore_editor_save_button").performClick()

        assertEquals("c_mia", savedAssigned)
        assertEquals(listOf("c_mia", "c_leo"), savedRotation)
    }

    @Test
    fun smartReminderEngineHandlesQuietHoursPerChildMuteAndLiveDigests() {
        // Overnight quiet hours 21:00 -> 07:00
        assertTrue(com.example.notifications.SmartReminderEngine.isWithinQuietHours(21, true, 21, 7))
        assertTrue(com.example.notifications.SmartReminderEngine.isWithinQuietHours(23, true, 21, 7))
        assertTrue(com.example.notifications.SmartReminderEngine.isWithinQuietHours(0, true, 21, 7))
        assertTrue(com.example.notifications.SmartReminderEngine.isWithinQuietHours(6, true, 21, 7))
        assertFalse(com.example.notifications.SmartReminderEngine.isWithinQuietHours(7, true, 21, 7))
        assertFalse(com.example.notifications.SmartReminderEngine.isWithinQuietHours(14, true, 21, 7))
        assertFalse(com.example.notifications.SmartReminderEngine.isWithinQuietHours(22, false, 21, 7))

        val mia = ChildProfile(id = "c_mia", name = "Mia")
        val leo = ChildProfile(id = "c_leo", name = "Leo")
        val settings = FamilySettings(
            currencySymbol = "£",
            mutedReminderChildIds = listOf("c_leo"),
            customInsetDates = listOf("2026-06-15")
        )
        val standards = listOf(
            DailyStandard(
                id = "st_1",
                childId = "c_mia",
                title = "Pack School Bag",
                schoolOnly = true,
                completedToday = false
            ),
            DailyStandard(
                id = "st_2",
                childId = "c_mia",
                title = "Make Bed",
                schoolOnly = false,
                completedToday = false
            ),
            DailyStandard(
                id = "st_3",
                childId = "c_leo",
                title = "Brush Teeth",
                schoolOnly = false,
                completedToday = false
            )
        )

        val nowMs = 1_780_000_000_000L
        val chores = listOf(
            ChoreJob(
                id = "ch_due",
                title = "Empty Dishwasher",
                status = ChoreStatus.AVAILABLE.name,
                assignedChildId = "c_mia",
                dueDateEpochMs = nowMs + 2 * 60 * 60 * 1000L
            ),
            ChoreJob(
                id = "ch_muted",
                title = "Walk Dog",
                status = ChoreStatus.AVAILABLE.name,
                assignedChildId = "c_leo",
                dueDateEpochMs = nowMs - 60 * 60 * 1000L
            ),
            ChoreJob(
                id = "ch_far",
                title = "Wash Car",
                status = ChoreStatus.AVAILABLE.name,
                assignedChildId = "c_mia",
                dueDateEpochMs = nowMs + 72 * 60 * 60 * 1000L
            )
        )

        // On INSET day 2026-06-15, Mia's schoolOnly habit is skipped -> only 1 morning habit; Leo is muted
        val morning = com.example.notifications.SmartReminderEngine.buildMorningDigest(
            children = listOf(mia, leo),
            standards = standards,
            chores = chores,
            settings = settings,
            isoDate = "2026-06-15",
            nowEpochMs = nowMs
        )
        assertTrue(morning != null)
        assertTrue(morning!!.title.contains("INSET Day"))
        assertTrue(morning.body.contains("Mia: 1 habit & 1 chore"))
        assertFalse(morning.body.contains("Leo"))

        // Due-soon digest picks up Mia's <24h chore, excludes Leo (muted) and Wash Car (+72h)
        val dueSoon = com.example.notifications.SmartReminderEngine.buildDueSoonDigest(
            children = listOf(mia, leo),
            chores = chores,
            settings = settings,
            nowEpochMs = nowMs
        )
        assertEquals("1 Chore Due Soon", dueSoon?.title)
        assertTrue(dueSoon!!.body.contains("Empty Dishwasher (Mia)"))
        assertFalse(dueSoon.body.contains("Walk Dog"))
        assertFalse(dueSoon.body.contains("Wash Car"))

        // Instant parent approval alert copy
        val alert = com.example.notifications.SmartReminderEngine.buildChoreApprovalAlert(
            childName = "Mia",
            choreTitle = "Empty Dishwasher",
            rewardPence = 250L,
            currencySymbol = "£"
        )
        assertEquals("Approval Needed: Mia", alert.title)
        assertTrue(alert.body.contains("£2.50"))
    }

    @Test
    fun roomMigration6To7PreservesSettingsAndAddsSmartReminderDefaults() {
        val supportDb = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
            .create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(
                    androidx.test.core.app.ApplicationProvider.getApplicationContext()
                )
                    .name("migration_6_7_test.db")
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(6) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE family_settings (
                                    id TEXT NOT NULL PRIMARY KEY,
                                    familyName TEXT NOT NULL,
                                    remindersEnabled INTEGER NOT NULL DEFAULT 0
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                "INSERT INTO family_settings (id, familyName, remindersEnabled) VALUES ('primary', 'Morgan Family', 1)"
                            )
                        }

                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            ).writableDatabase

        try {
            com.example.data.TidyPayDatabase.MIGRATION_6_7.migrate(supportDb)
            supportDb.query(
                "SELECT familyName, remindersEnabled, approvalAlertsEnabled, dueSoonAlertsEnabled, quietHoursEnabled, quietStartHour, quietEndHour, mutedReminderChildIds FROM family_settings WHERE id = 'primary'"
            ).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Morgan Family", c.getString(0))
                assertEquals(1, c.getInt(1))
                assertEquals(1, c.getInt(2))
                assertEquals(0, c.getInt(3))
                assertEquals(0, c.getInt(4))
                assertEquals(21L, c.getLong(5))
                assertEquals(7L, c.getLong(6))
                assertEquals("", c.getString(7))
            }
        } finally {
            supportDb.close()
            androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
                .deleteDatabase("migration_6_7_test.db")
        }
    }

    @Test
    fun vaultSnapshotSerializerRoundTripsSmartReminderAndQuietHoursSettings() {
        val originalSettings = FamilySettings(
            familyName = "Bennett Family",
            remindersEnabled = true,
            morningReminderHour = 7L,
            eveningReminderHour = 20L,
            paydayReminderEnabled = true,
            approvalAlertsEnabled = true,
            dueSoonAlertsEnabled = true,
            quietHoursEnabled = true,
            quietStartHour = 22L,
            quietEndHour = 6L,
            mutedReminderChildIds = listOf("c_leo"),
            onboarded = true
        )
        val snapshot = VaultSnapshot(
            schemaVersion = VaultSnapshot.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = 1700000200000L,
            settings = originalSettings,
            children = emptyList(),
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList()
        )
        val json = VaultSnapshotSerializer.toJson(snapshot)
        val restored = VaultSnapshotSerializer.fromJson(json).getOrThrow()
        assertEquals(VaultSnapshot.CURRENT_SCHEMA_VERSION, restored.schemaVersion)
        assertTrue(restored.settings.approvalAlertsEnabled)
        assertTrue(restored.settings.dueSoonAlertsEnabled)
        assertTrue(restored.settings.quietHoursEnabled)
        assertEquals(22L, restored.settings.quietStartHour)
        assertEquals(6L, restored.settings.quietEndHour)
        assertEquals(listOf("c_leo"), restored.settings.mutedReminderChildIds)
    }

    @Test
    fun smartRemindersCardRendersTogglesQuietHoursAndPerChildMuteChips() {
        val mia = ChildProfile(id = "c_mia", name = "Mia")
        val leo = ChildProfile(id = "c_leo", name = "Leo")
        val settings = FamilySettings(
            remindersEnabled = false,
            approvalAlertsEnabled = true,
            dueSoonAlertsEnabled = false,
            quietHoursEnabled = false,
            quietStartHour = 21L,
            quietEndHour = 7L,
            mutedReminderChildIds = emptyList(),
            onboarded = true
        )

        var lastQuietEnabled = false
        var lastQuietStart = 21L
        var lastMuted: List<String> = emptyList()

        composeTestRule.setContent {
            TidyPayTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    com.example.ui.screens.SmartRemindersCard(
                        settings = settings,
                        children = listOf(mia, leo),
                        onSaveSmartReminders = { _, _, _, _, _, _, quiet, qStart, _, muted ->
                            lastQuietEnabled = quiet
                            lastQuietStart = qStart
                            lastMuted = muted
                        },
                        onSendTestReminder = {},
                        onShowMessage = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_reminders_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_reminders_status_pill", useUnmergedTree = true).assertIsDisplayed()

        // Enable Quiet Hours & pick 8:00 PM start
        composeTestRule.onNodeWithTag("toggle_quiet_hours_switch").performScrollTo().performClick()
        assertTrue(lastQuietEnabled)
        composeTestRule.onNodeWithText("Quiet Ends").performScrollTo()
        composeTestRule.onNodeWithTag("quiet_start_20").performScrollTo().performClick()
        assertEquals(20L, lastQuietStart)

        // Mute Leo via per-child toggle chip
        composeTestRule.onNodeWithTag("send_test_notification_button").performScrollTo()
        composeTestRule.onNodeWithTag("child_reminder_toggle_c_leo").performScrollTo().performClick()
        assertEquals(listOf("c_leo"), lastMuted)
    }

    @Test
    fun screenTimeBankEngineManagesBankCountdownPauseResumeRefundAndTitleHints() {
        val baseTime = 1_700_000_000_000L
        val mia = ChildProfile(id = "c_mia", name = "Mia", screenTimeBankMinutes = 20L)

        // Adjust bank (+30m -> 50m, clamp at 0 on large deduction)
        val added = com.example.data.ScreenTimeBankEngine.computeAdjustBank(mia, 30L, baseTime)
        assertEquals(50L, added.screenTimeBankMinutes)
        assertEquals("50m", com.example.data.ScreenTimeBankEngine.formatMinutesLabel(50L))
        assertEquals("1h 15m", com.example.data.ScreenTimeBankEngine.formatMinutesLabel(75L))

        val clampedZero = com.example.data.ScreenTimeBankEngine.computeAdjustBank(added, -200L, baseTime)
        assertEquals(0L, clampedZero.screenTimeBankMinutes)

        // Start a 30m Gaming session (leaves 20m in bank)
        val started = com.example.data.ScreenTimeBankEngine.computeStartSession(added, 30L, "Gaming", baseTime).getOrThrow()
        assertEquals(20L, started.screenTimeBankMinutes)
        assertEquals("Gaming", started.activeScreenSessionLabel)
        assertEquals(1800L, started.activeScreenSessionTotalSeconds)
        assertEquals(
            com.example.data.ScreenTimeSessionState.RUNNING,
            com.example.data.ScreenTimeBankEngine.sessionState(started, baseTime + 600_000L)
        )
        assertEquals(1200L, com.example.data.ScreenTimeBankEngine.effectiveRemainingSeconds(started, baseTime + 600_000L))
        assertEquals("20:00", com.example.data.ScreenTimeBankEngine.formatCountdown(1200L))

        // Pause after 10 minutes elapsed -> 20m remaining frozen
        val paused = com.example.data.ScreenTimeBankEngine.computePauseSession(started, baseTime + 600_000L)
        assertEquals(com.example.data.ScreenTimeSessionState.PAUSED, com.example.data.ScreenTimeBankEngine.sessionState(paused, baseTime + 900_000L))
        assertEquals(1200L, com.example.data.ScreenTimeBankEngine.effectiveRemainingSeconds(paused, baseTime + 900_000L))

        // Resume and then end early with refund (5 more minutes elapsed -> 15m refunded -> 35m total)
        val resumed = com.example.data.ScreenTimeBankEngine.computeResumeSession(paused, baseTime + 900_000L)
        val (ended, refunded) = com.example.data.ScreenTimeBankEngine.computeEndSession(resumed, refundUnusedMinutes = true, nowEpochMs = baseTime + 1_200_000L)
        assertEquals(15L, refunded)
        assertEquals(35L, ended.screenTimeBankMinutes)
        assertEquals(com.example.data.ScreenTimeSessionState.IDLE, com.example.data.ScreenTimeBankEngine.sessionState(ended, baseTime + 1_200_000L))

        // Smart reward duration parsing
        val screenReward = com.example.data.RewardItem(
            id = "r_1",
            title = "45 mins Extra Gaming",
            category = com.example.data.RewardCategory.SCREEN_TIME.name,
            costPence = 300L
        )
        assertEquals(45L, com.example.data.ScreenTimeBankEngine.resolveRewardBankMinutes(screenReward))
        val explicitReward = com.example.data.RewardItem(
            id = "r_2",
            title = "Friday Privilege Pass",
            category = com.example.data.RewardCategory.PRIVILEGES.name,
            costPence = 500L,
            screenTimeMinutes = 60L
        )
        assertEquals(60L, com.example.data.ScreenTimeBankEngine.resolveRewardBankMinutes(explicitReward))
    }

    @Test
    fun roomMigration7To8PreservesExistingRowsAndAddsScreenTimeDefaults() {
        val supportDb = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
            .create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(
                    androidx.test.core.app.ApplicationProvider.getApplicationContext()
                )
                    .name("migration_7_8_test.db")
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(7) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL("CREATE TABLE children (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)")
                            db.execSQL("CREATE TABLE chores (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL)")
                            db.execSQL("CREATE TABLE rewards (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL)")
                            db.execSQL("INSERT INTO children (id, name) VALUES ('c_1', 'Maya')")
                            db.execSQL("INSERT INTO chores (id, title) VALUES ('ch_1', 'Tidy Hallway')")
                            db.execSQL("INSERT INTO rewards (id, title) VALUES ('rw_1', '30 mins Gaming')")
                        }

                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            ).writableDatabase

        try {
            com.example.data.TidyPayDatabase.MIGRATION_7_8.migrate(supportDb)
            supportDb.query(
                "SELECT name, screenTimeBankMinutes, activeScreenSessionLabel, activeScreenSessionTotalSeconds, activeScreenSessionRemainingSeconds, activeScreenSessionStartedEpochMs FROM children WHERE id = 'c_1'"
            ).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Maya", c.getString(0))
                assertEquals(0L, c.getLong(1))
                assertEquals("", c.getString(2))
                assertEquals(0L, c.getLong(3))
                assertEquals(0L, c.getLong(4))
                assertEquals(0L, c.getLong(5))
            }
            supportDb.query("SELECT title, screenTimeMinutes FROM chores WHERE id = 'ch_1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Tidy Hallway", c.getString(0))
                assertEquals(0L, c.getLong(1))
            }
            supportDb.query("SELECT title, screenTimeMinutes FROM rewards WHERE id = 'rw_1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("30 mins Gaming", c.getString(0))
                assertEquals(0L, c.getLong(1))
            }
        } finally {
            supportDb.close()
            androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
                .deleteDatabase("migration_7_8_test.db")
        }
    }

    @Test
    fun vaultSnapshotSerializerRoundTripsScreenTimeBankAndSessionFields() {
        val child = ChildProfile(
            id = "c_1",
            name = "Leo",
            screenTimeBankMinutes = 45L,
            activeScreenSessionLabel = "Tablet / iPad",
            activeScreenSessionTotalSeconds = 1800L,
            activeScreenSessionRemainingSeconds = 900L,
            activeScreenSessionStartedEpochMs = 0L
        )
        val chore = ChoreJob(
            id = "ch_1",
            title = "Sweep Patio",
            rewardPence = 200L,
            screenTimeMinutes = 15L
        )
        val reward = com.example.data.RewardItem(
            id = "rw_1",
            title = "Movie Night Pass",
            category = com.example.data.RewardCategory.SCREEN_TIME.name,
            costPence = 400L,
            screenTimeMinutes = 90L
        )
        val snapshot = VaultSnapshot(
            schemaVersion = VaultSnapshot.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = 1_700_000_500_000L,
            settings = FamilySettings(familyName = "Carter Family", onboarded = true),
            children = listOf(child),
            standards = emptyList(),
            chores = listOf(chore),
            rewards = listOf(reward),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList()
        )
        val json = VaultSnapshotSerializer.toJson(snapshot)
        val restored = VaultSnapshotSerializer.fromJson(json).getOrThrow()
        assertEquals(VaultSnapshot.CURRENT_SCHEMA_VERSION, restored.schemaVersion)
        assertEquals(45L, restored.children.first().screenTimeBankMinutes)
        assertEquals("Tablet / iPad", restored.children.first().activeScreenSessionLabel)
        assertEquals(1800L, restored.children.first().activeScreenSessionTotalSeconds)
        assertEquals(900L, restored.children.first().activeScreenSessionRemainingSeconds)
        assertEquals(15L, restored.chores.first().screenTimeMinutes)
        assertEquals(90L, restored.rewards.first().screenTimeMinutes)
    }

    @Test
    fun screenTimeBankCardsRenderBankedMinutesStartSessionAndControlTimer() {
        val mia = ChildProfile(id = "c_mia", name = "Mia", screenTimeBankMinutes = 45L)
        val leo = ChildProfile(
            id = "c_leo",
            name = "Leo",
            screenTimeBankMinutes = 15L,
            activeScreenSessionLabel = "Gaming",
            activeScreenSessionTotalSeconds = 1800L,
            activeScreenSessionRemainingSeconds = 1200L,
            activeScreenSessionStartedEpochMs = 0L // Paused so test clock stays deterministic
        )
        var addedDelta = 0L
        var startedMins = 0L
        var startedLabel = ""
        var resumedChildId = ""

        composeTestRule.setContent {
            TidyPayTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    com.example.ui.components.ChildScreenTimeBankCard(
                        child = mia,
                        canEdit = true,
                        onStartSession = { mins, label ->
                            startedMins = mins
                            startedLabel = label
                        },
                        onPauseSession = {},
                        onResumeSession = {},
                        onEndSession = {},
                        onSessionExpired = {}
                    )
                    com.example.ui.components.ParentScreenTimeBankCard(
                        children = listOf(mia, leo),
                        onAdjustMinutes = { _, delta -> addedDelta = delta },
                        onStartSession = { _, _, _ -> },
                        onPauseSession = {},
                        onResumeSession = { child -> resumedChildId = child.id },
                        onEndSession = { _, _ -> },
                        onSessionExpired = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("child_screen_time_bank_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("child_screen_bank_balance").assertIsDisplayed()

        // Child opens Start Timed Session dialog and picks 30m
        composeTestRule.onNodeWithTag("child_screen_start_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("screen_session_duration_row").performScrollTo()
        composeTestRule.onNodeWithTag("screen_session_dur_30").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("screen_session_confirm_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(30L, startedMins)
        assertEquals("Gaming", startedLabel)

        // Parent quick +15m and Resume paused Leo timer
        composeTestRule.onNodeWithTag("parent_screen_balance_c_mia").performScrollTo()
        composeTestRule.onNodeWithTag("parent_screen_add_15_c_mia").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(15L, addedDelta)
        composeTestRule.onNodeWithTag("parent_screen_balance_c_leo").performScrollTo()
        composeTestRule.onNodeWithTag("parent_screen_resume_c_leo").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("c_leo", resumedChildId)
    }

    @Test
    fun savingsPlannerEngineForecastsWeeksToGoalPaceAndSorting() {
        val now = 1_700_000_000_000L
        val dayMs = 86_400_000L
        val mia = ChildProfile(
            id = "c_mia",
            name = "Mia",
            balancePence = 500L,
            savedGoalPence = 1000L,
            savingsGoalName = "New Scooter",
            savingsGoalTargetPence = 3000L
        )
        val settings = FamilySettings(currencySymbol = "£", allowanceEnabled = false, onboarded = true)
        // £10 earned across 2 weeks -> £5.00/wk pace
        val txs = listOf(
            WalletTransaction(
                id = "t1",
                childId = "c_mia",
                title = "Chores Week 1",
                type = TransactionType.EARN_CHORE.name,
                amountPence = 500L,
                createdAtEpochMs = now - 14L * dayMs
            ),
            WalletTransaction(
                id = "t2",
                childId = "c_mia",
                title = "Chores Week 2",
                type = TransactionType.EARN_STANDARD.name,
                amountPence = 500L,
                createdAtEpochMs = now - 2L * dayMs
            )
        )
        val pace = com.example.data.SavingsPlannerEngine.estimateWeeklyPacePence(mia, txs, settings, now)
        assertEquals(500L, pace)

        val wishSmall = com.example.data.WishListItem(
            id = "w_small",
            childId = "c_mia",
            title = "Comic Book",
            targetPence = 800L,
            priority = 2
        )
        val wishActive = com.example.data.WishListItem(
            id = "w_scooter",
            childId = "c_mia",
            title = "New Scooter",
            targetPence = 3000L,
            priority = 1
        )
        val wishDone = com.example.data.WishListItem(
            id = "w_done",
            childId = "c_mia",
            title = "Football",
            targetPence = 1200L,
            priority = 1,
            purchased = true
        )

        val list = com.example.data.SavingsPlannerEngine.buildPlannerList(
            items = listOf(wishDone, wishSmall, wishActive),
            child = mia,
            transactions = txs,
            settings = settings,
            nowEpochMs = now
        )
        assertEquals(listOf("w_scooter", "w_small", "w_done"), list.map { it.item.id })
        assertTrue(list[0].isActiveVaultGoal)
        assertEquals(4, list[0].estimatedWeeksToGoal) // £20 remaining / £5 per week = 4 weeks
        assertEquals("~4 weeks left at £5.00/wk", com.example.data.SavingsPlannerEngine.formatForecastLabel(list[0], "£"))
        assertTrue(list[1].canAffordWithVault)
        assertEquals("Ready in Savings Vault!", com.example.data.SavingsPlannerEngine.formatForecastLabel(list[1], "£"))
        assertEquals("Goal achieved!", com.example.data.SavingsPlannerEngine.formatForecastLabel(list[2], "£"))
    }

    @Test
    fun roomMigration8To9CreatesWishItemsTableCleanly() {
        val supportDb = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
            .create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(
                    androidx.test.core.app.ApplicationProvider.getApplicationContext()
                )
                    .name("migration_8_9_test.db")
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(8) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL("CREATE TABLE children (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)")
                            db.execSQL("INSERT INTO children (id, name) VALUES ('c_1', 'Mia')")
                        }

                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            ).writableDatabase

        try {
            com.example.data.TidyPayDatabase.MIGRATION_8_9.migrate(supportDb)
            supportDb.execSQL(
                """
                INSERT INTO wish_items (id, childId, title, targetPence, category, notes, priority, hasPhoto, purchased, createdAtEpochMs, updatedAtEpochMs)
                VALUES ('w_1', 'c_1', 'Lego Rocket', 3500, 'TOYS_GAMES', 'Space set', 1, 0, 0, 1700000000000, 1700000000000)
                """.trimIndent()
            )
            supportDb.query("SELECT title, targetPence, category, priority, purchased FROM wish_items WHERE id = 'w_1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Lego Rocket", c.getString(0))
                assertEquals(3500L, c.getLong(1))
                assertEquals("TOYS_GAMES", c.getString(2))
                assertEquals(1, c.getInt(3))
                assertEquals(0, c.getInt(4))
            }
        } finally {
            supportDb.close()
            androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
                .deleteDatabase("migration_8_9_test.db")
        }
    }

    @Test
    fun vaultSnapshotSerializerRoundTripsWishListItems() {
        val wish = com.example.data.WishListItem(
            id = "w_9",
            childId = "c_mia",
            title = "Headphones",
            targetPence = 4500L,
            category = com.example.data.WishCategory.TECH_GEAR.name,
            notes = "Blue wireless",
            priority = 2,
            hasPhoto = true,
            purchased = false
        )
        val snapshot = VaultSnapshot(
            schemaVersion = VaultSnapshot.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = 1_700_000_900_000L,
            settings = FamilySettings(familyName = "Evans Family", onboarded = true),
            children = emptyList(),
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            wishItems = listOf(wish)
        )
        val json = VaultSnapshotSerializer.toJson(snapshot)
        val restored = VaultSnapshotSerializer.fromJson(json).getOrThrow()
        assertEquals(VaultSnapshot.CURRENT_SCHEMA_VERSION, restored.schemaVersion)
        assertEquals(1, restored.wishItems.size)
        assertEquals("Headphones", restored.wishItems.first().title)
        assertEquals(4500L, restored.wishItems.first().targetPence)
        assertEquals(com.example.data.WishCategory.TECH_GEAR, restored.wishItems.first().categoryEnum)
        assertEquals(2, restored.wishItems.first().priority)
        assertTrue(restored.wishItems.first().hasPhoto)
    }

    @Test
    fun wishListPlannerCardRendersForecastsAddsWishAndPromotesToVaultGoal() {
        val mia = ChildProfile(
            id = "c_mia",
            name = "Mia",
            balancePence = 400L,
            savedGoalPence = 1000L,
            savingsGoalName = "Old Goal",
            savingsGoalTargetPence = 2000L
        )
        val settings = FamilySettings(
            currencySymbol = "£",
            allowanceEnabled = true,
            weeklyAllowancePence = 500L,
            onboarded = true
        )
        val existingWish = com.example.data.WishListItem(
            id = "w_bike",
            childId = "c_mia",
            title = "Skateboard",
            targetPence = 2500L,
            category = com.example.data.WishCategory.SPORTS_OUTDOORS.name,
            priority = 1
        )
        var promotedId = ""
        var savedTitle = ""
        var savedTarget = 0L

        composeTestRule.setContent {
            TidyPayTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    com.example.ui.components.WishListPlannerCard(
                        child = mia,
                        wishItems = listOf(existingWish),
                        transactions = emptyList(),
                        settings = settings,
                        canEdit = true,
                        onSaveWish = { _, title, target, _, _, _, _, _ ->
                            savedTitle = title
                            savedTarget = target
                        },
                        onPromoteWishToVaultGoal = { promotedId = it.id },
                        onToggleWishPurchased = {},
                        onDeleteWish = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("wish_list_planner_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wish_item_card_w_bike").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wish_forecast_w_bike").assertIsDisplayed()

        // Promote existing wish to Vault Goal
        composeTestRule.onNodeWithTag("wish_promote_w_bike").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("w_bike", promotedId)

        // Open Add Wish dialog and save a new wish
        composeTestRule.onNodeWithTag("add_wish_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("wish_editor_title").performTextInput("Art Kit")
        composeTestRule.onNodeWithTag("wish_editor_target").performTextReplacement("18.50")
        composeTestRule.onNodeWithTag("wish_editor_save_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Art Kit", savedTitle)
        assertEquals(1850L, savedTarget)
    }

    @Test
    fun printableReportEngineBuildsChoreChartsMonthlyStatementsAndSafeFileNames() {
        val fixedCal = java.util.Calendar.getInstance(java.util.Locale.UK).apply {
            set(2026, java.util.Calendar.MAY, 15, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nowMs = fixedCal.timeInMillis
        val lastMonthCal = java.util.Calendar.getInstance(java.util.Locale.UK).apply {
            set(2026, java.util.Calendar.APRIL, 10, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val lastMonthMs = lastMonthCal.timeInMillis

        val mia = ChildProfile(
            id = "c_mia",
            name = "Mia",
            balancePence = 650L,
            savedGoalPence = 1200L,
            giveBalancePence = 150L,
            screenTimeBankMinutes = 45L,
            savingsGoalName = "New Bike",
            savingsGoalTargetPence = 5000L
        )
        val leo = ChildProfile(
            id = "c_leo",
            name = "Leo",
            balancePence = 300L,
            savedGoalPence = 400L
        )
        val settings = FamilySettings(
            familyName = "The Carter Family!",
            currencySymbol = "£",
            weeklyBudgetPence = 1000L,
            onboarded = true
        )
        val standards = listOf(
            DailyStandard(
                id = "s_1",
                childId = "c_mia",
                title = "Make Bed",
                period = com.example.data.StandardPeriod.MORNING.name,
                rewardPence = 50L,
                schoolOnly = true
            ),
            DailyStandard(
                id = "s_2",
                childId = "c_leo",
                title = "Brush Teeth",
                period = com.example.data.StandardPeriod.EVENING.name,
                rewardPence = 25L
            )
        )
        val chores = listOf(
            ChoreJob(
                id = "ch_1",
                title = "Empty Dishwasher",
                rewardPence = 200L,
                screenTimeMinutes = 20L,
                assignedChildId = "c_mia",
                rotationChildIds = listOf("c_mia", "c_leo")
            ),
            ChoreJob(
                id = "ch_2",
                title = "Wash Car",
                rewardPence = 350L,
                assignedChildId = ""
            )
        )
        val transactions = listOf(
            WalletTransaction(
                id = "t_1",
                childId = "c_mia",
                title = "Make Bed",
                amountPence = 50L,
                type = TransactionType.EARN_STANDARD.name,
                createdAtEpochMs = nowMs - 60_000L
            ),
            WalletTransaction(
                id = "t_2",
                childId = "c_mia",
                title = "Empty Dishwasher",
                amountPence = 200L,
                type = TransactionType.EARN_CHORE.name,
                createdAtEpochMs = nowMs - 30_000L
            ),
            WalletTransaction(
                id = "t_3",
                childId = "c_mia",
                title = "Weekly Allowance",
                amountPence = 500L,
                type = TransactionType.WEEKLY_ALLOWANCE.name,
                createdAtEpochMs = nowMs - 20_000L
            ),
            WalletTransaction(
                id = "t_4",
                childId = "c_mia",
                title = "Comic Book",
                amountPence = -250L,
                type = TransactionType.REDEEM_REWARD.name,
                createdAtEpochMs = nowMs - 10_000L
            ),
            WalletTransaction(
                id = "t_5",
                childId = "c_mia",
                title = "Move to Vault",
                amountPence = -100L,
                type = TransactionType.VAULT_TRANSFER.name,
                createdAtEpochMs = nowMs - 5_000L
            ),
            WalletTransaction(
                id = "t_6",
                childId = "c_mia",
                title = "April Bonus",
                amountPence = 400L,
                type = TransactionType.EARN_BONUS.name,
                createdAtEpochMs = lastMonthMs
            )
        )

        val dashboard = com.example.ui.TidyPayDashboardData(
            settings = settings,
            children = listOf(mia, leo),
            activeChild = mia,
            standards = standards,
            chores = chores,
            rewards = emptyList(),
            transactions = transactions,
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "FRI",
            todayIsoDate = "2026-05-15",
            isPaydayDay = false
        )

        // All kids chore chart
        val allChart = com.example.data.PrintableReportEngine.buildChoreChartModel(dashboard, null, nowMs)
        assertEquals(2, allChart.childCharts.size)
        assertEquals(2, allChart.totalHabitsCount)
        val miaChart = allChart.childCharts.first { it.childId == "c_mia" }
        assertTrue(miaChart.currentSavingsGoalLabel.contains("New Bike"))
        assertEquals("Your turn (Auto-Rotate)", miaChart.assignedChores.first { it.title == "Empty Dishwasher" }.rotationHint)
        assertEquals("+20m", miaChart.assignedChores.first { it.title == "Empty Dishwasher" }.screenTimeBonusLabel)
        val leoChart = allChart.childCharts.first { it.childId == "c_leo" }
        assertEquals("Shared rotation", leoChart.assignedChores.first { it.title == "Empty Dishwasher" }.rotationHint)
        assertEquals("Open to any sibling", leoChart.assignedChores.first { it.title == "Wash Car" }.rotationHint)

        // Single child filter
        val miaOnlyChart = com.example.data.PrintableReportEngine.buildChoreChartModel(dashboard, "c_mia", nowMs)
        assertEquals(1, miaOnlyChart.childCharts.size)

        // Current month statement (May 2026)
        val mayStmt = com.example.data.PrintableReportEngine.buildMonthlyStatementModel(dashboard, "c_mia", 0, nowMs)
        assertEquals("May 2026", mayStmt.monthLabel)
        val miaMay = mayStmt.childStatements.single()
        assertEquals(50L, miaMay.habitsEarnedPence)
        assertEquals(200L, miaMay.choresEarnedPence)
        assertEquals(500L, miaMay.bonusesAndInterestPence)
        assertEquals(750L, miaMay.totalEarnedPence)
        assertEquals(250L, miaMay.totalSpentPence) // Vault transfer excluded from spent
        assertEquals(500L, miaMay.netChangePence)
        assertEquals(5, miaMay.transactions.size)

        // Previous month statement (April 2026)
        val aprStmt = com.example.data.PrintableReportEngine.buildMonthlyStatementModel(dashboard, "c_mia", -1, nowMs)
        assertEquals("April 2026", aprStmt.monthLabel)
        assertEquals(400L, aprStmt.householdTotalEarnedPence)
        assertEquals(1, aprStmt.totalTransactionCount)

        // Filename sanitization
        assertEquals(
            "tidypay_chore_chart_the_carter_family.pdf",
            com.example.data.PrintableReportEngine.suggestedChoreChartFileName("The Carter Family!", null)
        )
        assertEquals(
            "tidypay_statement_may_2026_mia.pdf",
            com.example.data.PrintableReportEngine.suggestedStatementFileName("May 2026", "Mia")
        )
    }

    @Test
    fun tidyPayPdfExporterRendersChoreChartAndMonthlyStatementPagesAndPagination() {
        val chartModel = com.example.data.PrintableChoreChartModel(
            familyName = "Carter Family",
            weekRangeLabel = "Week of 11 May – 17 May 2026",
            generatedDateLabel = "15 May 2026",
            currencySymbol = "£",
            childCharts = listOf(
                com.example.data.ChildChoreChartSection(
                    childId = "c_mia",
                    childName = "Mia",
                    ageModeLabel = "Junior",
                    dailyStandards = listOf(
                        com.example.data.PrintableHabitRow("Make Bed", "Morning", "£0.50", schoolOnly = true),
                        com.example.data.PrintableHabitRow("Tidy Toys", "After School", "£0.50", schoolOnly = false)
                    ),
                    assignedChores = listOf(
                        com.example.data.PrintableChoreRow("Empty Dishwasher", "Daily", "£2.00", "+20m", "Your turn (Auto-Rotate)")
                    ),
                    weeklyCapLabel = "£10.00",
                    currentSavingsGoalLabel = "New Bike (£12.00 / £50.00)"
                )
            )
        )
        var startedChartPages = 0
        var finishedChartPages = 0
        val chartSink = object : com.example.data.TidyPayPdfExporter.PdfPageSink {
            override fun beginPage(pageNumber: Int, width: Int, height: Int): android.graphics.Canvas {
                assertEquals(595, width)
                assertEquals(842, height)
                startedChartPages += 1
                val bmp = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                return android.graphics.Canvas(bmp)
            }

            override fun endPage() {
                finishedChartPages += 1
            }
        }
        val chartPages = com.example.data.TidyPayPdfExporter.renderChoreChartToSink(chartModel, chartSink)
        assertEquals(1, chartPages)
        assertEquals(1, startedChartPages)
        assertEquals(1, finishedChartPages)

        // Exercise multi-page pagination with 36 ledger entries
        val manyRows = (1..36).map { idx ->
            com.example.data.PrintableTransactionRow(
                dateLabel = "$idx May",
                title = "Chore Entry #$idx with a slightly longer title to test ellipsize behavior",
                typeLabel = "Chore Earned",
                signedAmountLabel = "+£1.00",
                amountPence = 100L
            )
        }
        val stmtModel = com.example.data.MonthlyStatementModel(
            familyName = "Carter Family",
            monthLabel = "May 2026",
            generatedDateLabel = "15 May 2026",
            currencySymbol = "£",
            childStatements = listOf(
                com.example.data.ChildMonthlyStatementSection(
                    childId = "c_mia",
                    childName = "Mia",
                    spendableBalancePence = 650L,
                    savingsVaultPence = 1200L,
                    giveJarPence = 150L,
                    screenTimeBankMinutes = 45L,
                    totalEarnedPence = 3600L,
                    totalSpentPence = 500L,
                    netChangePence = 3100L,
                    habitsEarnedPence = 1000L,
                    choresEarnedPence = 2000L,
                    bonusesAndInterestPence = 600L,
                    transactions = manyRows
                )
            )
        )
        var startedStmtPages = 0
        var finishedStmtPages = 0
        val stmtSink = object : com.example.data.TidyPayPdfExporter.PdfPageSink {
            override fun beginPage(pageNumber: Int, width: Int, height: Int): android.graphics.Canvas {
                startedStmtPages += 1
                val bmp = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                return android.graphics.Canvas(bmp)
            }

            override fun endPage() {
                finishedStmtPages += 1
            }
        }
        val stmtPages = com.example.data.TidyPayPdfExporter.renderMonthlyStatementToSink(stmtModel, stmtSink)
        assertTrue("Expected statement with 36 ledger rows to paginate across >= 2 pages, got $stmtPages", stmtPages >= 2)
        assertEquals(stmtPages, startedStmtPages)
        assertEquals(stmtPages, finishedStmtPages)

        // Verify writePdfBytesToUri persists exact PDF bytes cleanly
        val appContext = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val outFile = java.io.File(appContext.cacheDir, "test_export.pdf")
        val sampleBytes = "%PDF-1.4\n%%EOF\n".toByteArray(Charsets.US_ASCII)
        val writeResult = com.example.data.TidyPayPdfExporter.writePdfBytesToUri(
            context = appContext,
            uri = android.net.Uri.fromFile(outFile),
            pdfBytes = sampleBytes
        )
        assertTrue(writeResult.isSuccess)
        assertEquals("%PDF-1.4\n%%EOF\n", outFile.readText(Charsets.US_ASCII))
    }

    @Test
    fun printAndPdfCenterCardRendersScopeTogglesMonthAndTriggersPdfActions() {
        val mia = ChildProfile(id = "c_mia", name = "Mia", balancePence = 500L)
        val dashboard = com.example.ui.TidyPayDashboardData(
            settings = FamilySettings(familyName = "Carter Family", currencySymbol = "£", onboarded = true),
            children = listOf(mia),
            activeChild = mia,
            standards = listOf(DailyStandard(id = "s_1", childId = "c_mia", title = "Make Bed", rewardPence = 50L)),
            chores = listOf(ChoreJob(id = "ch_1", title = "Hoover Hall", rewardPence = 200L, assignedChildId = "c_mia")),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "FRI",
            todayIsoDate = "2026-05-15",
            isPaydayDay = false
        )

        var printedChartScope: String? = "UNSET"
        var savedChartScope: String? = "UNSET"
        var sharedChartScope: String? = "UNSET"
        var printedStmtArgs: Pair<String?, Int>? = null
        var savedStmtArgs: Pair<String?, Int>? = null
        var sharedStmtArgs: Pair<String?, Int>? = null

        composeTestRule.setContent {
            TidyPayTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    com.example.ui.components.PrintAndPdfCenterCard(
                        data = dashboard,
                        selectedChildFilterId = "c_mia",
                        onPrintChoreChart = { printedChartScope = it },
                        onSaveChoreChartPdf = { savedChartScope = it },
                        onShareChoreChartPdf = { sharedChartScope = it },
                        onPrintMonthlyStatement = { childId, offset -> printedStmtArgs = childId to offset },
                        onSaveMonthlyStatementPdf = { childId, offset -> savedStmtArgs = childId to offset },
                        onShareMonthlyStatementPdf = { childId, offset -> sharedStmtArgs = childId to offset }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("print_pdf_center_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("print_pdf_scope_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("statement_preview_summary").assertIsDisplayed()

        composeTestRule.onNodeWithTag("print_chore_chart_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("save_chore_chart_pdf_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("share_chore_chart_pdf_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("c_mia", printedChartScope)
        assertEquals("c_mia", savedChartScope)
        assertEquals("c_mia", sharedChartScope)

        // Toggle to Last Month (-1) and invoke all 3 statement PDF actions
        composeTestRule.onNodeWithTag("statement_month_previous").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("print_statement_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("save_statement_pdf_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("share_statement_pdf_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals("c_mia" to -1, printedStmtArgs)
        assertEquals("c_mia" to -1, savedStmtArgs)
        assertEquals("c_mia" to -1, sharedStmtArgs)
    }

    @Test
    fun homeScreenWidgetSnapshotStoreAndRemoteViewsRenderAccurately() {
        val mia = ChildProfile(
            id = "c_mia",
            name = "Mia",
            balancePence = 750L,
            savedGoalPence = 1500L,
            weeklyEarnedPence = 600L,
            currentStreakDays = 6L,
            screenTimeBankMinutes = 30L
        )
        val leo = ChildProfile(
            id = "c_leo",
            name = "Leo",
            balancePence = 250L,
            savedGoalPence = 500L,
            weeklyEarnedPence = 400L,
            currentStreakDays = 2L,
            screenTimeBankMinutes = 15L
        )
        val dashboard = com.example.ui.TidyPayDashboardData(
            settings = FamilySettings(familyName = "Carter Family", currencySymbol = "£", onboarded = true),
            children = listOf(mia, leo),
            activeChild = mia,
            standards = listOf(
                DailyStandard(id = "s_1", childId = "c_mia", title = "Make Bed", completedToday = true),
                DailyStandard(id = "s_2", childId = "c_mia", title = "Brush Teeth", completedToday = false),
                DailyStandard(id = "s_3", childId = "c_leo", title = "Tidy Room", completedToday = true)
            ),
            chores = listOf(
                ChoreJob(
                    id = "ch_avail",
                    title = "Water Plants",
                    rewardPence = 150L,
                    assignedChildId = "c_mia",
                    status = ChoreStatus.AVAILABLE.name
                ),
                ChoreJob(
                    id = "ch_active",
                    title = "Empty Dishwasher",
                    rewardPence = 200L,
                    assignedChildId = "c_mia",
                    claimedByChildId = "c_mia",
                    status = ChoreStatus.IN_PROGRESS.name
                ),
                ChoreJob(
                    id = "ch_pending",
                    title = "Hoover Stairs",
                    rewardPence = 250L,
                    assignedChildId = "c_leo",
                    claimedByChildId = "c_leo",
                    status = ChoreStatus.AWAITING_APPROVAL.name
                )
            ),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "TUE",
            todayIsoDate = "2026-05-12",
            isPaydayDay = false
        )

        val snapshot = com.example.widget.TidyPayWidgetSnapshotEngine.buildSnapshot(dashboard, preferredChildId = "c_mia")
        assertTrue(snapshot.hasChildren)
        assertEquals("Mia", snapshot.childName)
        assertEquals(1, snapshot.habitsDone)
        assertEquals(2, snapshot.habitsTotal)
        assertEquals(50, snapshot.habitsProgressPercent)
        assertEquals(6L, snapshot.streakDays)
        assertEquals("£7.50", snapshot.spendableBalanceLabel)
        assertEquals("£15.00", snapshot.savingsVaultLabel)
        // IN_PROGRESS chore prioritized over AVAILABLE
        assertEquals("Empty Dishwasher", snapshot.nextChoreTitle)
        assertEquals("£2.00", snapshot.nextChoreRewardLabel)
        // 1 pending chore approval + 2 completed Daily Standards awaiting Evening Sign-Off
        assertEquals(3, snapshot.pendingApprovalsCount)
        assertEquals(2, snapshot.householdHabitsDone)
        assertEquals(3, snapshot.householdHabitsTotal)
        assertEquals("£10.00", snapshot.householdWeeklyEarnedLabel)
        assertEquals("45m", snapshot.householdScreenTimeLabel)

        val appContext = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        com.example.widget.TidyPayWidgetStore.setPreferredChildId(appContext, "c_leo")
        assertEquals("c_leo", com.example.widget.TidyPayWidgetStore.getPreferredChildId(appContext))
        com.example.widget.TidyPayWidgetStore.saveSnapshot(appContext, snapshot)
        val restored = com.example.widget.TidyPayWidgetStore.loadSnapshot(appContext)
        assertEquals("Mia", restored.childName)
        assertEquals("Empty Dishwasher", restored.nextChoreTitle)
        assertEquals(50, restored.habitsProgressPercent)

        // Inflate real Android RemoteViews for both Kid and Parent widgets
        val container = android.widget.FrameLayout(appContext)
        val kidView = com.example.widget.TidyPayWidgetUpdater.buildKidRemoteViews(appContext, snapshot)
            .apply(appContext, container)
        assertEquals(
            "Mia",
            kidView.findViewById<android.widget.TextView>(R.id.widget_kid_name).text.toString()
        )
        assertEquals(
            "6d streak",
            kidView.findViewById<android.widget.TextView>(R.id.widget_kid_streak).text.toString()
        )
        assertEquals(
            "1 / 2 done",
            kidView.findViewById<android.widget.TextView>(R.id.widget_kid_habits_count).text.toString()
        )
        assertEquals(
            50,
            kidView.findViewById<android.widget.ProgressBar>(R.id.widget_kid_habits_progress).progress
        )
        assertEquals(
            "Next: Empty Dishwasher",
            kidView.findViewById<android.widget.TextView>(R.id.widget_kid_next_chore).text.toString()
        )

        val parentView = com.example.widget.TidyPayWidgetUpdater.buildParentRemoteViews(appContext, snapshot)
            .apply(appContext, container)
        assertEquals(
            "3 Pending",
            parentView.findViewById<android.widget.TextView>(R.id.widget_parent_pending_badge).text.toString()
        )
        assertEquals(
            "2 / 3",
            parentView.findViewById<android.widget.TextView>(R.id.widget_parent_habits).text.toString()
        )
        assertEquals(
            "£10.00",
            parentView.findViewById<android.widget.TextView>(R.id.widget_parent_weekly).text.toString()
        )
    }

    @Test
    fun homeScreenWidgetsCardRendersLivePreviewSwitchesChildAndTriggersPinActions() {
        val mia = ChildProfile(id = "c_mia", name = "Mia", balancePence = 500L, savedGoalPence = 1000L)
        val leo = ChildProfile(id = "c_leo", name = "Leo", balancePence = 300L, savedGoalPence = 700L)
        val dashboard = com.example.ui.TidyPayDashboardData(
            settings = FamilySettings(familyName = "Carter Family", currencySymbol = "£", onboarded = true),
            children = listOf(mia, leo),
            activeChild = mia,
            standards = listOf(DailyStandard(id = "s_1", childId = "c_mia", title = "Make Bed", completedToday = true)),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "TUE",
            todayIsoDate = "2026-05-12",
            isPaydayDay = false
        )

        var selectedChildId: String? = null
        var kidPinClicks = 0
        var parentPinClicks = 0

        composeTestRule.setContent {
            TidyPayTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    com.example.ui.components.HomeScreenWidgetsCard(
                        data = dashboard,
                        preferredWidgetChildId = selectedChildId,
                        onSelectWidgetChild = { selectedChildId = it },
                        onPinKidWidget = { kidPinClicks += 1 },
                        onPinParentWidget = { parentPinClicks += 1 }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_screen_widgets_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("widget_live_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("widget_preview_child_name").assertIsDisplayed()
        val previewText = composeTestRule.onNodeWithTag("widget_preview_child_name")
            .fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.Text]
            .joinToString("") { it.text }
        assertEquals("Mia", previewText)

        composeTestRule.onNodeWithTag("widget_child_chip_c_leo").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("pin_kid_widget_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("pin_parent_widget_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals("c_leo", selectedChildId)
        assertEquals(1, kidPinClicks)
        assertEquals(1, parentPinClicks)
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun welcomeScreenHoldsUpOnCompact320dpViewportWithNoRedundantLogoHeader() {
        val density = androidx.test.core.app.ApplicationProvider
            .getApplicationContext<Context>()
            .resources.displayMetrics.density
        val viewportWidthPx = 320f * density

        composeTestRule.setContent {
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    density = baseDensity.density,
                    fontScale = 1.3f
                )
            ) {
                TidyPayTheme {
                    OnboardingScreen(
                        onCompleteOnboarding = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
                        onLinkChildDevice = {}
                    )
                }
            }
        }

        // Advance past staggered entry animations (140ms + 140ms + 480ms)
        composeTestRule.mainClock.advanceTimeBy(1200L)
        composeTestRule.waitForIdle()

        // No redundant top brand header/logo above the hero banner
        assertTrue(
            "Expected no redundant TidyPay logo icon above the banner on the welcome screen",
            composeTestRule.onAllNodes(androidx.compose.ui.test.hasContentDescription("TidyPay logo"))
                .fetchSemanticsNodes()
                .isEmpty()
        )

        val bannerBounds = composeTestRule.onNodeWithTag("welcome_hero_banner")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        val headlineBounds = composeTestRule.onNodeWithTag("welcome_headline")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        val bodyNode = composeTestRule.onNodeWithTag("welcome_body_copy")
            .assertIsDisplayed()
            .fetchSemanticsNode()
        val bodyBounds = bodyNode.boundsInRoot

        assertTrue("Banner should stay within 320dp width", bannerBounds.right <= viewportWidthPx + 1f)
        assertTrue("Headline should stay within 320dp width", headlineBounds.right <= viewportWidthPx + 1f)
        assertTrue("Body copy should start at or after left edge", bodyBounds.left >= 0f)
        assertTrue("Body copy should fit cleanly inside 320dp width with no horizontal overflow", bodyBounds.right <= viewportWidthPx + 1f)
        assertTrue("Body copy should have non-zero readable height", bodyBounds.height > 20f * density)

        // Anchored CTAs stay visible and tappable on compact 320x568 viewport
        composeTestRule.onNodeWithTag("onboarding_get_started_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_link_child_device_button").assertIsDisplayed()
    }

    @Test
    fun paydayCeremonyEngineBreaksDownCashAcrossCurrenciesAndPreservesEnvelopes() {
        val mia = ChildProfile(id = "c_mia", name = "Mia", balancePence = 250L, savedGoalPence = 1200L, giveBalancePence = 100L)
        val leo = ChildProfile(id = "c_leo", name = "Leo", balancePence = 250L, savedGoalPence = 800L, giveBalancePence = 50L)
        val sam = ChildProfile(id = "c_sam", name = "Sam", balancePence = 0L)

        // Two £2.50 kids must sum per-envelope (2x £2 + 2x 50p), NOT 1x £5
        val gbpPlan = com.example.data.PaydayCeremonyEngine.buildCeremonyPlan(
            children = listOf(mia, leo, sam),
            selectedChildIds = setOf("c_mia", "c_leo", "c_sam"),
            currencySymbol = "£",
            payoutMethod = com.example.data.PaydayMethod.CASH,
            note = "Friday envelopes"
        )
        assertEquals(2, gbpPlan.selectedChildCount) // Sam (£0) excluded automatically
        assertEquals(500L, gbpPlan.totalPayoutPence)
        assertEquals("2× £2 · 2× 50p", com.example.data.PaydayCeremonyEngine.formatCashBreakdownInline(gbpPlan.combinedCashBreakdown))
        assertEquals(0, gbpPlan.totalNotesCount)
        assertEquals(4, gbpPlan.totalCoinsCount)
        assertEquals(500L, gbpPlan.combinedCashBreakdown.sumOf { it.subtotalPence })

        val usdBreakdown = com.example.data.PaydayCeremonyEngine.breakdownCash(1641L, "$")
        assertEquals(1641L, usdBreakdown.sumOf { it.subtotalPence })
        assertEquals("1× $10 · 1× $5 · 1× $1 · 1× 25¢ · 1× 10¢ · 1× 5¢ · 1× 1¢", com.example.data.PaydayCeremonyEngine.formatCashBreakdownInline(usdBreakdown))

        val eurBreakdown = com.example.data.PaydayCeremonyEngine.breakdownCash(788L, "€")
        assertEquals(788L, eurBreakdown.sumOf { it.subtotalPence })

        val receipt = com.example.data.PaydayCeremonyEngine.formatPaydayReceiptText(gbpPlan, "Carter Family")
        assertTrue(receipt.contains("Carter Family — Payday Receipt"))
        assertTrue(receipt.contains("Friday envelopes"))
        assertTrue(receipt.contains("2× £2 · 2× 50p"))
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun paydayCeremonyDialogCompletes3StepFlowOnCompact320dpScreen() {
        val mia = ChildProfile(id = "c_mia", name = "Mia", balancePence = 650L, savedGoalPence = 1000L, giveBalancePence = 150L)
        val leo = ChildProfile(id = "c_leo", name = "Leo", balancePence = 350L, savedGoalPence = 500L, giveBalancePence = 50L)

        var settledIds: Set<String> = emptySet()
        var settledMethod: com.example.data.PaydayMethod? = null
        var settledNote = ""
        var sharedReceipt = ""

        composeTestRule.setContent {
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    density = baseDensity.density,
                    fontScale = 1.25f
                )
            ) {
                TidyPayTheme {
                    com.example.ui.components.PaydayCeremonyDialog(
                        familyName = "Carter Family",
                        children = listOf(mia, leo),
                        currencySymbol = "£",
                        scheduleLabel = "Every Friday",
                        onDismiss = {},
                        onSettleBatch = { ids, method, note, onDone ->
                            settledIds = ids
                            settledMethod = method
                            settledNote = note
                            onDone()
                        },
                        onShareReceipt = { sharedReceipt = it }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payday_ceremony_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payday_total_due").assertIsDisplayed()

        // Step 1 -> Step 2 (Cash Helper)
        composeTestRule.onNodeWithTag("payday_next_to_cash_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payday_combined_cash_card").assertIsDisplayed()

        // Switch to Per Envelope view cleanly on 320dp width
        composeTestRule.onNodeWithTag("payday_cash_envelope_chip").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payday_envelope_c_mia").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("payday_envelope_c_leo").performScrollTo().assertIsDisplayed()

        // Step 2 -> Step 3 (Confirm)
        composeTestRule.onNodeWithTag("payday_next_to_confirm_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payday_note_input").performScrollTo().performTextInput("Paid Friday cash")
        composeTestRule.onNodeWithTag("payday_confirm_settle_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals(setOf("c_mia", "c_leo"), settledIds)
        assertEquals(com.example.data.PaydayMethod.CASH, settledMethod)
        assertEquals("Paid Friday cash", settledNote)

        // Step 4 (Celebration + Receipt Share)
        composeTestRule.onNodeWithTag("payday_celebration_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payday_share_receipt_btn").performClick()
        assertTrue(sharedReceipt.contains("£10.00"))
        assertTrue(sharedReceipt.contains("Paid Friday cash"))
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun paydayCeremonyBottomSheetSupportsLargeFamilyEnvelopeChecklistOnCompact320dpScreen() {
        val largeFamily = listOf(
            ChildProfile(id = "c1", name = "Mia", balancePence = 550L, savedGoalPence = 800L),
            ChildProfile(id = "c2", name = "Leo", balancePence = 350L, savedGoalPence = 600L),
            ChildProfile(id = "c3", name = "Ava", balancePence = 420L, savedGoalPence = 400L),
            ChildProfile(id = "c4", name = "Noah", balancePence = 280L, savedGoalPence = 500L),
            ChildProfile(id = "c5", name = "Zoe", balancePence = 300L, savedGoalPence = 250L),
            ChildProfile(id = "c6", name = "Eli", balancePence = 200L, savedGoalPence = 150L),
            ChildProfile(id = "c7", name = "Sam", balancePence = 0L, savedGoalPence = 100L)
        )

        var settledIds: Set<String> = emptySet()

        composeTestRule.setContent {
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    density = baseDensity.density,
                    fontScale = 1.25f
                )
            ) {
                TidyPayTheme {
                    com.example.ui.components.PaydayCeremonyDialog(
                        familyName = "Large Family",
                        children = largeFamily,
                        currencySymbol = "£",
                        scheduleLabel = "Every Friday",
                        onDismiss = {},
                        onSettleBatch = { ids, _, _, onDone ->
                            settledIds = ids
                            onDone()
                        },
                        onShareReceipt = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payday_ceremony_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payday_total_due").assertIsDisplayed()

        // Scroll to the 6th eligible child on compact viewport
        composeTestRule.onNodeWithTag("payday_child_row_c6").performScrollTo().assertIsDisplayed()

        // Step 1 -> Step 2 (Cash Helper -> Per Envelope checklist)
        composeTestRule.onNodeWithTag("payday_next_to_cash_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payday_cash_envelope_chip").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        val packedStatusBefore = composeTestRule.onNodeWithTag("payday_envelope_packed_status")
            .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text]
            .joinToString { it.text }
        assertEquals("0/6 packed", packedStatusBefore)

        // Check off 2 envelopes (including the last child after scrolling)
        composeTestRule.onNodeWithTag("payday_envelope_c1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("payday_envelope_c6").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        val packedStatusAfter = composeTestRule.onNodeWithTag("payday_envelope_packed_status")
            .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text]
            .joinToString { it.text }
        assertEquals("2/6 packed", packedStatusAfter)

        // Thumb-zone undo banner appears immediately and restores c6 without scrolling to the bottom
        composeTestRule.onNodeWithTag("payday_packed_undo_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payday_packed_section_header").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("payday_packed_undo_banner_btn").performClick()
        composeTestRule.waitForIdle()
        val packedStatusAfterUndo = composeTestRule.onNodeWithTag("payday_envelope_packed_status")
            .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text]
            .joinToString { it.text }
        assertEquals("1/6 packed", packedStatusAfterUndo)

        // Complete settlement (zero-balance child c7 stays excluded)
        composeTestRule.onNodeWithTag("payday_next_to_confirm_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payday_confirm_settle_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals(setOf("c1", "c2", "c3", "c4", "c5", "c6"), settledIds)
        composeTestRule.onNodeWithTag("payday_celebration_view").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun childSwitcherSheetHandlesEightChildrenOnCompact320dpAndShowsHeadingSemantics() {
        val children = (1..8).map { idx ->
            ChildProfile(
                id = "child_$idx",
                name = "Child $idx",
                balancePence = idx * 150L,
                savedGoalPence = idx * 300L
            )
        }
        var selectedId = ""
        composeTestRule.setContent {
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    density = baseDensity.density,
                    fontScale = 1.3f
                )
            ) {
                TidyPayTheme {
                    com.example.ui.components.ChildSwitcherSheet(
                        children = children,
                        activeChildId = "child_1",
                        currencySymbol = "£",
                        onSelectChild = { selectedId = it },
                        onOpenParentMode = {},
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        // Heading semantics present on sheet title
        val headingNode = composeTestRule.onNodeWithText("Profile & Family").fetchSemanticsNode()
        assertTrue(headingNode.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Heading))
        // Pinned Parent Mode button stays reachable despite 8 children
        composeTestRule.onNodeWithTag("switch_to_parent_mode_button").assertIsDisplayed()
        // 8th child is scrollable and selectable
        composeTestRule.onNodeWithTag("switch_child_child_8").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("child_8", selectedId)
    }

    @Test
    @Config(qualifiers = "w840dp-h600dp-mdpi")
    fun homeDashboardHoldsUpOnTabletLandscape840dpWithHeadingSemantics() {
        val longNameChild = ChildProfile(
            id = "c_long",
            name = "Maximilian Bartholomew",
            balancePence = 1250L,
            savedGoalPence = 2500L,
            savingsGoalTargetPence = 5000L
        )
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val data = com.example.ui.TidyPayDashboardData(
            settings = FamilySettings(currencySymbol = "£"),
            children = listOf(longNameChild),
            activeChild = longNameChild,
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "W",
            todayIsoDate = "2026-12-23",
            isPaydayDay = false
        )
        composeTestRule.setContent {
            TidyPayTheme {
                HomeDashboardScreen(
                    data = data,
                    canEditActiveChild = true,
                    proofStore = LocalProofStore(context),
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
                    onDismissNotice = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_switch_child_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .assertIsDisplayed()
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("home_focus_section_title"))
        val focusHeading = composeTestRule.onNodeWithTag("home_focus_section_title").fetchSemanticsNode()
        assertTrue(focusHeading.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Heading))
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun parentModeScalesToEightChildrenOnCompact320dpWithHeadingsAndTabs() {
        val children = (1..8).map { idx ->
            ChildProfile(
                id = "c_$idx",
                name = if (idx == 8) "Bartholomew Jr" else "Kid $idx",
                balancePence = idx * 200L,
                savedGoalPence = idx * 350L,
                savingsGoalTargetPence = 5000L
            )
        }
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val data = com.example.ui.TidyPayDashboardData(
            settings = FamilySettings(familyName = "Large Household", currencySymbol = "£"),
            children = children,
            activeChild = children.first(),
            standards = emptyList(),
            chores = listOf(
                ChoreJob(
                    id = "ch_pending",
                    title = "Wash Kitchen Floor",
                    rewardPence = 350L,
                    status = ChoreStatus.AWAITING_APPROVAL.name,
                    claimedByChildId = "c_1"
                )
            ),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "F",
            todayIsoDate = "2026-12-25",
            isPaydayDay = true
        )

        composeTestRule.setContent {
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    density = baseDensity.density,
                    fontScale = 1.25f
                )
            ) {
                TidyPayTheme {
                    com.example.ui.screens.ParentModeScreen(
                        data = data,
                        deviceOwnerChildId = "",
                        lastBehaviorUndo = null,
                        proofStore = LocalProofStore(context),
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
                        onUpdatePin = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Admin HQ heading semantics
        val adminHeading = composeTestRule.onNodeWithText("Admin HQ").fetchSemanticsNode()
        assertTrue(adminHeading.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Heading))

        // Scroll Today down to Payday Payouts heading and verify Payday button reachable
        composeTestRule.onNodeWithTag("admin_hq_scroll_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("start_payday_ceremony_btn"))
        val paydayHeading = composeTestRule.onNodeWithText("Payday Payouts").fetchSemanticsNode()
        assertTrue(paydayHeading.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Heading))
        composeTestRule.onNodeWithTag("start_payday_ceremony_btn").assertIsDisplayed()

        // Switch to Family tab and scroll vertical child list to 8th child with long name
        composeTestRule.onNodeWithTag("parent_tab_family").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_hq_scroll_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("admin_audit_child_c_8"))
        composeTestRule.onNodeWithTag("admin_audit_child_c_8").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w840dp-h600dp-mdpi")
    fun insightsAndFairnessHoldUpOnTabletLandscape840dpWithEightChildren() {
        val children = (1..8).map { idx ->
            ChildProfile(
                id = "c_$idx",
                name = "Sibling $idx",
                balancePence = idx * 175L,
                savedGoalPence = idx * 250L,
                savingsGoalTargetPence = 4000L
            )
        }
        val chores = children.mapIndexed { idx, child ->
            ChoreJob(
                id = "ch_$idx",
                title = "Task ${idx + 1}",
                durationMins = 10L + (idx % 3) * 5L,
                rewardPence = 150L + (idx % 2) * 50L,
                assignedChildId = child.id,
                rotationChildIds = listOf("c_1", "c_2", "c_3", "c_4"),
                rotationCursor = idx % 4
            )
        }
        val data = com.example.ui.TidyPayDashboardData(
            settings = FamilySettings(currencySymbol = "£"),
            children = children,
            activeChild = children.first(),
            standards = emptyList(),
            chores = chores,
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "W",
            todayIsoDate = "2026-12-23",
            isPaydayDay = false
        )

        composeTestRule.setContent {
            TidyPayTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    com.example.ui.components.SiblingFairnessCard(
                        children = children,
                        chores = chores,
                        transactions = emptyList(),
                        currencySymbol = "£",
                        onRotateAll = {},
                        onAutoBalance = {}
                    )
                    com.example.ui.screens.ParentInsightsDashboardSection(
                        data = data,
                        selectedChildFilterId = null,
                        onSelectChildFilter = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val fairnessHeading = composeTestRule.onNodeWithText("Fairness & Auto-Rotation").fetchSemanticsNode()
        assertTrue(fairnessHeading.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Heading))
        composeTestRule.onNodeWithTag("fairness_auto_balance_button").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithText("Weekly Report Cards").performScrollTo()
        val reportHeading = composeTestRule.onNodeWithText("Weekly Report Cards").fetchSemanticsNode()
        assertTrue(reportHeading.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Heading))
        composeTestRule.onNodeWithTag("insights_child_report_c_8").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun choreEditorShowsUnsavedChangesGuardOnlyWhenDirty() {
        var dismissedCount = 0
        var showDialog by androidx.compose.runtime.mutableStateOf(true)
        val child = ChildProfile(id = "c_1", name = "Mia")

        composeTestRule.setContent {
            TidyPayTheme {
                if (showDialog) {
                    com.example.ui.screens.ChoreEditorDialog(
                        initial = null,
                        children = listOf(child),
                        currencySymbol = "£",
                        onDismiss = {
                            dismissedCount++
                            showDialog = false
                        },
                        onSave = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
                    )
                }
            }
        }

        // Untouched editor closes immediately without guard dialog
        composeTestRule.onNodeWithTag("chore_editor_cancel_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, dismissedCount)
        composeTestRule.onNodeWithTag("unsaved_changes_dialog").assertDoesNotExist()

        // Reopen, edit title, cancel -> triggers unsaved changes guard
        composeTestRule.runOnIdle { showDialog = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chore_editor_title").performTextInput("Sweep Porch")
        composeTestRule.onNodeWithTag("chore_editor_cancel_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("unsaved_changes_dialog").assertIsDisplayed()
        assertEquals(1, dismissedCount)

        // Keep Editing keeps editor open
        composeTestRule.onNodeWithTag("unsaved_changes_keep_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("unsaved_changes_dialog").assertDoesNotExist()
        composeTestRule.onNodeWithTag("chore_editor_title").assertIsDisplayed()
        assertEquals(1, dismissedCount)

        // Cancel again and Discard closes editor
        composeTestRule.onNodeWithTag("chore_editor_cancel_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("unsaved_changes_discard_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(2, dismissedCount)
    }

    @Test
    fun templatePackBrowserFiltersAndClearsSearch() {
        composeTestRule.setContent {
            TidyPayTheme {
                com.example.ui.screens.TemplatePackBrowserSheet(
                    initialMode = com.example.ui.screens.TemplatePackMode.CHORES,
                    existingChoreTitles = emptySet(),
                    existingRewardTitles = emptySet(),
                    currencySymbol = "£",
                    onImportChores = {},
                    onImportRewards = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("template_pack_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("template_pack_search_input"))
        composeTestRule.onNodeWithTag("template_pack_search_input")
            .performTextInput("zzzz_no_such_chore")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("template_pack_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("template_pack_empty_search_state"))
        composeTestRule.onNodeWithTag("template_pack_empty_search_state").assertIsDisplayed()

        composeTestRule.onNodeWithTag("template_pack_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("template_pack_search_clear_button"))
        composeTestRule.onNodeWithTag("template_pack_search_clear_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("template_pack_empty_search_state").assertDoesNotExist()
        composeTestRule.onNodeWithTag("template_pack_import_button").assertIsDisplayed()
    }

    @Test
    fun pinUnlockDialogShowsErrorOnWrongPin() {
        var unlocked = false
        composeTestRule.setContent {
            TidyPayTheme {
                com.example.ui.components.PinUnlockDialog(
                    expectedPin = "2580",
                    pinLength = 4,
                    onDismiss = {},
                    onUnlocked = { unlocked = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parent_pin_input").performTextInput("1234")
        composeTestRule.onNodeWithTag("parent_pin_submit").performClick()
        composeTestRule.waitForIdle()

        assertFalse(unlocked)
        composeTestRule.onNodeWithTag("parent_pin_error", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun childAuditSheetScalesOnCompact320dpWithHeadings() {
        val child = ChildProfile(
            id = "c_1",
            name = "Bartholomew",
            balancePence = 1250L,
            savedGoalPence = 3400L,
            weeklyEarnedPence = 800L
        )
        val standards = listOf(
            DailyStandard(
                id = "s_1",
                childId = "c_1",
                title = "Brush Teeth Morning",
                rewardPence = 50L,
                completedToday = true
            )
        )
        composeTestRule.setContent {
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    density = baseDensity.density,
                    fontScale = 1.25f
                )
            ) {
                TidyPayTheme {
                    com.example.ui.screens.ChildAuditSheet(
                        child = child,
                        standards = standards,
                        activeChores = emptyList(),
                        currencySymbol = "£",
                        onToggleExcused = {},
                        onVerifyOrFlagStandard = { _, _, _, _ -> },
                        onQuickApproveChore = {},
                        onQuickReleaseChore = {},
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        val auditHeading = composeTestRule.onNodeWithText("Bartholomew · Parent Audit").fetchSemanticsNode()
        assertTrue(auditHeading.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Heading))
        composeTestRule.onNodeWithText("Today's Standards Audit").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun collapsibleSettingsCardTogglesExpandedState() {
        composeTestRule.setContent {
            TidyPayTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    com.example.ui.screens.MoneyRulesSettingsCard(
                        settings = FamilySettings(saveSplitPct = 20, giveSplitPct = 10),
                        onSave = { _, _, _, _, _ -> }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val header = composeTestRule.onNodeWithTag("money_rules_collapse_header")
        assertEquals(
            "Collapsed",
            header.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription]
        )
        composeTestRule.onNodeWithTag("save_money_rules_button").assertDoesNotExist()

        header.performClick()
        composeTestRule.waitForIdle()
        assertEquals(
            "Expanded",
            header.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription]
        )
        composeTestRule.onNodeWithTag("save_money_rules_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun onboardingDisplaysProgressBarOnCompact320dp() {
        composeTestRule.setContent {
            TidyPayTheme {
                OnboardingScreen(
                    onCompleteOnboarding = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onLinkChildDevice = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(1200L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_get_started_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(600L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_progress_bar").assertIsDisplayed()
    }

    // ==================== PHASE 4: CROSS-APP VERIFICATION GATE ====================

    private fun buildEightChildDashboardData(): TidyPayDashboardData {
        val names = listOf(
            "Bartholomew", "Evangeline", "Maximilian", "Charlotte",
            "Sebastian", "Genevieve", "Alexander", "Penelope"
        )
        val colors = listOf("#5B4FE9", "#22A06B", "#2563EB", "#EA7B1C", "#E11D48", "#0D9488", "#5B4FE9", "#22A06B")
        val kids = names.mapIndexed { idx, name ->
            ChildProfile(
                id = "kid_$idx",
                name = name,
                avatarColorHex = colors[idx],
                balancePence = 850L + (idx * 150L),
                pointsBalance = 850L + (idx * 150L),
                savedGoalPence = 1200L + (idx * 200L),
                savingsGoalName = "Big Bike",
                savingsGoalTargetPence = 5000L,
                giveBalancePence = 350L,
                screenTimeBankMinutes = 45L,
                currentStreakDays = (idx + 1).toLong(),
                weeklyEarnedPence = 600L
            )
        }
        val standards = listOf(
            DailyStandard(
                id = "std_1",
                childId = "kid_0",
                title = "Make Bed & Tidy Room",
                rewardPence = 50L,
                completedToday = false
            )
        )
        val chores = listOf(
            ChoreJob(
                id = "ch_1",
                title = "Sweep Kitchen Floor",
                description = "Under the table and around the island",
                rewardPence = 200L,
                durationMins = 15L,
                category = "HOME"
            )
        )
        val rewards = listOf(
            com.example.data.RewardItem(
                id = "rw_1",
                title = "Movie Night Pick",
                costPence = 400L,
                active = true
            )
        )
        val txs = kids.mapIndexed { idx, kid ->
            WalletTransaction(
                id = "tx_goal_$idx",
                childId = kid.id,
                type = "SHARED_GOAL_CONTRIBUTION",
                title = "Chip in to Family Trip",
                amountPence = -(50L + idx * 10L),
                createdAtEpochMs = System.currentTimeMillis()
            )
        }
        return TidyPayDashboardData(
            settings = FamilySettings(
                id = "local_family",
                familyName = "The Montgomery Household",
                onboarded = true,
                currencySymbol = "£",
                saveSplitPct = 20,
                giveSplitPct = 10,
                sharedGoalActive = true,
                sharedGoalTitle = "Weekend Seaside Trip",
                sharedGoalTargetPence = 5000L,
                sharedGoalSavedPence = 1400L
            ),
            children = kids,
            activeChild = kids.first(),
            standards = standards,
            chores = chores,
            rewards = rewards,
            transactions = txs,
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "W",
            todayIsoDate = "2026-12-23",
            isPaydayDay = false
        )
    }

    private fun assertNodeHeightAtLeast48Dp(node: androidx.compose.ui.semantics.SemanticsNode, density: Float) {
        val heightDp = node.boundsInRoot.height / density
        assertTrue(
            "Expected interactive node height >= 48dp, got ${heightDp}dp for node ${node.config}",
            heightDp >= 47.5f
        )
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun compact320dpLargeFontDailyStandardsRendersCleanly() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val data = buildEightChildDashboardData()
        composeTestRule.setContent {
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    density = baseDensity.density,
                    fontScale = 1.3f
                )
            ) {
                TidyPayTheme {
                    com.example.ui.screens.DailyStandardsScreen(
                        data = data,
                        canEdit = true,
                        proofStore = LocalProofStore(context),
                        proofVersion = 0,
                        onProofUpdated = {},
                        onBack = {},
                        onToggleStandard = {},
                        onCompleteAllToday = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Make Bed & Tidy Room").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun compact320dpLargeFontEarnMoneyRendersCleanly() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val data = buildEightChildDashboardData()
        composeTestRule.setContent {
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    density = baseDensity.density,
                    fontScale = 1.3f
                )
            ) {
                TidyPayTheme {
                    com.example.ui.screens.EarnMoneyScreen(
                        data = data,
                        canEditActiveChild = true,
                        proofStore = LocalProofStore(context),
                        proofVersion = 0,
                        onBackClick = {},
                        onClaimChore = {},
                        onReleaseChore = {},
                        onSubmitChoreForApproval = {},
                        onChorePhotoAttached = { _, _ -> }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Sweep Kitchen Floor").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun compact320dpLargeFontWalletAndRewardsRenderCleanly() {
        val data = buildEightChildDashboardData()
        composeTestRule.setContent {
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    density = baseDensity.density,
                    fontScale = 1.3f
                )
            ) {
                TidyPayTheme {
                    WalletAndShopScreen(
                        data = data,
                        canEditActiveChild = true,
                        initialSegment = 1,
                        onRedeemReward = {},
                        onRequestCashoutOrVoucher = { _, _ -> },
                        onTransferVault = {},
                        onUpdateSavingsGoal = { _, _ -> },
                        onOpenParentMode = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("wallet_list")
            .performScrollToNode(hasTestTag("savings_tool_buckets"))
        composeTestRule.onNodeWithTag("savings_tool_buckets").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("buckets_card_title").assertExists()
        val bucketsHeading = composeTestRule.onNodeWithTag("buckets_card_title").fetchSemanticsNode()
        assertTrue(bucketsHeading.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Heading))
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun compact320dpLargeFontOnboardingSetupRendersCleanly() {
        composeTestRule.setContent {
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    density = baseDensity.density,
                    fontScale = 1.3f
                )
            ) {
                TidyPayTheme {
                    OnboardingScreen(
                        onCompleteOnboarding = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
                        onLinkChildDevice = {}
                    )
                }
            }
        }
        composeTestRule.mainClock.advanceTimeBy(1200L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_get_started_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(600L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_progress_bar").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w840dp-h600dp-mdpi")
    fun tabletLandscape840dpCoreScreensRenderCleanly() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val data = buildEightChildDashboardData()
        composeTestRule.setContent {
            TidyPayTheme {
                HomeDashboardScreen(
                    data = data,
                    canEditActiveChild = true,
                    proofStore = LocalProofStore(context),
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
                    onDismissNotice = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Hi, Bartholomew", useUnmergedTree = true).assertExists()
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun eightChildrenScaleAcrossRemainingMultiChildCards() {
        val data = buildEightChildDashboardData()
        var density = 1f
        composeTestRule.setContent {
            density = androidx.compose.ui.platform.LocalDensity.current.density
            TidyPayTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    com.example.ui.components.SharedFamilyGoalCard(
                        settings = data.settings,
                        activeChild = data.activeChild!!,
                        children = data.children,
                        transactions = data.transactions,
                        canEdit = true,
                        onContribute = {}
                    )
                    com.example.ui.components.ParentScreenTimeBankCard(
                        children = data.children,
                        onAdjustMinutes = { _, _ -> },
                        onStartSession = { _, _, _ -> },
                        onPauseSession = {},
                        onResumeSession = {},
                        onEndSession = { _, _ -> },
                        onSessionExpired = {}
                    )
                    com.example.ui.components.HomeScreenWidgetsCard(
                        data = data,
                        preferredWidgetChildId = null,
                        onSelectWidgetChild = {},
                        onPinKidWidget = {},
                        onPinParentWidget = {}
                    )
                    com.example.ui.components.PrintAndPdfCenterCard(
                        data = data,
                        selectedChildFilterId = null,
                        onPrintChoreChart = {},
                        onSaveChoreChartPdf = {},
                        onShareChoreChartPdf = {},
                        onPrintMonthlyStatement = { _, _ -> },
                        onSaveMonthlyStatementPdf = { _, _ -> },
                        onShareMonthlyStatementPdf = { _, _ -> }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Headings present on newly audited summary cards
        val widgetsHeading = composeTestRule.onNodeWithText("Home Screen Widgets").performScrollTo().fetchSemanticsNode()
        assertTrue(widgetsHeading.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Heading))
        val printHeading = composeTestRule.onNodeWithText("Printable Charts & PDF Statements").performScrollTo().fetchSemanticsNode()
        assertTrue(printHeading.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Heading))

        // 8th child chip exists and meets >= 48dp touch target
        val lastWidgetChip = composeTestRule.onNodeWithTag("widget_child_chip_kid_7").performScrollTo().fetchSemanticsNode()
        assertNodeHeightAtLeast48Dp(lastWidgetChip, density)

        composeTestRule.onNodeWithTag("statement_month_chip_row").performScrollTo()
        val monthChip = composeTestRule.onNodeWithTag("statement_month_current").performScrollTo().fetchSemanticsNode()
        assertNodeHeightAtLeast48Dp(monthChip, density)
    }

    @Test
    fun secondaryDialogsExposeHeadingsAnd48dpButtons() {
        var density = 1f
        composeTestRule.setContent {
            density = androidx.compose.ui.platform.LocalDensity.current.density
            TidyPayTheme {
                com.example.ui.components.StartScreenSessionDialog(
                    childName = "Bartholomew",
                    availableMinutes = 60L,
                    onDismiss = {},
                    onConfirm = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        val timerHeading = composeTestRule.onNodeWithText("Start Timer for Bartholomew").fetchSemanticsNode()
        assertTrue(timerHeading.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Heading))
        assertNodeHeightAtLeast48Dp(
            composeTestRule.onNodeWithTag("screen_session_confirm_btn").fetchSemanticsNode(),
            density
        )
        assertNodeHeightAtLeast48Dp(
            composeTestRule.onNodeWithText("Cancel").fetchSemanticsNode(),
            density
        )
    }

    @Test
    fun wishEditorDialogExposesHeadingAnd48dpButtons() {
        var density = 1f
        composeTestRule.setContent {
            density = androidx.compose.ui.platform.LocalDensity.current.density
            TidyPayTheme {
                com.example.ui.components.WishEditorDialog(
                    initial = null,
                    currencySymbol = "£",
                    proofStore = null,
                    proofVersion = 0,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        val headingNode = composeTestRule.onNodeWithText("Add to Wish List").fetchSemanticsNode()
        assertTrue(headingNode.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Heading))
        assertNodeHeightAtLeast48Dp(
            composeTestRule.onNodeWithTag("wish_editor_save_button").fetchSemanticsNode(),
            density
        )
        assertNodeHeightAtLeast48Dp(
            composeTestRule.onNodeWithText("Cancel").fetchSemanticsNode(),
            density
        )
    }

    @Test
    fun sharedGoalCustomContributionDialogExposesHeadingAnd48dpButtons() {
        val data = buildEightChildDashboardData()
        var density = 1f
        composeTestRule.setContent {
            density = androidx.compose.ui.platform.LocalDensity.current.density
            TidyPayTheme {
                com.example.ui.components.SharedFamilyGoalCard(
                    settings = data.settings,
                    activeChild = data.activeChild!!,
                    children = data.children,
                    transactions = data.transactions,
                    canEdit = true,
                    onContribute = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("shared_goal_contribute_custom").performClick()
        composeTestRule.waitForIdle()
        val headingNode = composeTestRule.onNodeWithText("Chip In to \"Weekend Seaside Trip\"").fetchSemanticsNode()
        assertTrue(headingNode.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Heading))
        assertNodeHeightAtLeast48Dp(
            composeTestRule.onNodeWithTag("confirm_custom_shared_goal_button").fetchSemanticsNode(),
            density
        )
        assertNodeHeightAtLeast48Dp(
            composeTestRule.onNodeWithText("Cancel").fetchSemanticsNode(),
            density
        )
    }

    // ==================== DARK MODE & CLIPBOARD CLEANUP GATE ====================

    @Test
    fun appearancePreferencesPersistAcrossCacheReset() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        com.example.ui.theme.TidyPayAppearancePreferences.setThemeMode(context, com.example.ui.theme.ThemeMode.SYSTEM)
        com.example.ui.theme.TidyPayAppearancePreferences.resetCacheForTesting()
        assertEquals(
            com.example.ui.theme.ThemeMode.SYSTEM,
            com.example.ui.theme.TidyPayAppearancePreferences.getThemeMode(context)
        )

        com.example.ui.theme.TidyPayAppearancePreferences.setThemeMode(context, com.example.ui.theme.ThemeMode.DARK)
        com.example.ui.theme.TidyPayAppearancePreferences.resetCacheForTesting()
        assertEquals(
            com.example.ui.theme.ThemeMode.DARK,
            com.example.ui.theme.TidyPayAppearancePreferences.getThemeMode(context)
        )

        com.example.ui.theme.TidyPayAppearancePreferences.setThemeMode(context, com.example.ui.theme.ThemeMode.LIGHT)
        com.example.ui.theme.TidyPayAppearancePreferences.resetCacheForTesting()
        assertEquals(
            com.example.ui.theme.ThemeMode.LIGHT,
            com.example.ui.theme.TidyPayAppearancePreferences.getThemeMode(context)
        )

        // Reset to default for subsequent tests
        com.example.ui.theme.TidyPayAppearancePreferences.setThemeMode(context, com.example.ui.theme.ThemeMode.SYSTEM)
    }

    @Test
    fun appearanceSettingsCardSwitchesModesWith48dpTargets() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        com.example.ui.theme.TidyPayAppearancePreferences.setThemeMode(context, com.example.ui.theme.ThemeMode.SYSTEM)
        var density = 1f
        composeTestRule.setContent {
            density = androidx.compose.ui.platform.LocalDensity.current.density
            TidyPayTheme(darkTheme = true) {
                com.example.ui.screens.AppearanceSettingsCard()
            }
        }
        composeTestRule.waitForIdle()

        val sysNode = composeTestRule.onNodeWithTag("appearance_mode_system").fetchSemanticsNode()
        val lightNode = composeTestRule.onNodeWithTag("appearance_mode_light").fetchSemanticsNode()
        val darkNode = composeTestRule.onNodeWithTag("appearance_mode_dark").fetchSemanticsNode()
        assertNodeHeightAtLeast48Dp(sysNode, density)
        assertNodeHeightAtLeast48Dp(lightNode, density)
        assertNodeHeightAtLeast48Dp(darkNode, density)

        composeTestRule.onNodeWithTag("appearance_mode_dark").performClick()
        composeTestRule.waitForIdle()
        assertEquals(
            com.example.ui.theme.ThemeMode.DARK,
            com.example.ui.theme.TidyPayAppearancePreferences.getThemeMode(context)
        )
        assertTrue(
            composeTestRule.onNodeWithTag("appearance_mode_dark")
                .fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.Selected]
        )

        composeTestRule.onNodeWithTag("appearance_mode_light").performClick()
        composeTestRule.waitForIdle()
        assertEquals(
            com.example.ui.theme.ThemeMode.LIGHT,
            com.example.ui.theme.TidyPayAppearancePreferences.getThemeMode(context)
        )
        com.example.ui.theme.TidyPayAppearancePreferences.setThemeMode(context, com.example.ui.theme.ThemeMode.SYSTEM)
    }

    @Test
    fun darkThemeExposesDarkAdaptivePaletteAcrossCoreScreens() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val data = buildEightChildDashboardData()
        var resolvedCardColor: androidx.compose.ui.graphics.Color? = null
        composeTestRule.setContent {
            TidyPayTheme(darkTheme = true) {
                resolvedCardColor = com.example.ui.theme.TidyCardWhite
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    com.example.ui.components.HomeScreenWidgetsCard(
                        data = data,
                        preferredWidgetChildId = null,
                        onSelectWidgetChild = {},
                        onPinKidWidget = {},
                        onPinParentWidget = {}
                    )
                    com.example.ui.components.SharedFamilyGoalCard(
                        settings = data.settings,
                        activeChild = data.activeChild!!,
                        children = data.children,
                        transactions = data.transactions,
                        canEdit = true,
                        onContribute = {}
                    )
                    com.example.ui.components.PrintAndPdfCenterCard(
                        data = data,
                        selectedChildFilterId = null,
                        onPrintChoreChart = {},
                        onSaveChoreChartPdf = {},
                        onShareChoreChartPdf = {},
                        onPrintMonthlyStatement = { _, _ -> },
                        onSaveMonthlyStatementPdf = { _, _ -> },
                        onShareMonthlyStatementPdf = { _, _ -> }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(com.example.ui.theme.DarkTidyColors.cardSurface, resolvedCardColor)
        composeTestRule.onNodeWithText("Home Screen Widgets").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Printable Charts & PDF Statements").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun recoveryCodeCopyUsesPlatformClipboardManager() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        composeTestRule.setContent {
            TidyPayTheme(darkTheme = true) {
                com.example.ui.screens.RecoveryCodeDisplayDialog(
                    recoveryCode = "ABCD-1234-EFGH",
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("copy_recovery_code_button").performClick()
        composeTestRule.waitForIdle()

        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
        val copiedText = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()
        assertEquals("ABCD-1234-EFGH", copiedText)
        composeTestRule.onNodeWithText("Copied ✓", useUnmergedTree = true).assertIsDisplayed()
    }
}



