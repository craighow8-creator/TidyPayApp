package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.BehaviorPreset
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.PayoutSchedule
import com.example.data.StandardPeriod
import com.example.ui.TidyPayDashboardData
import com.example.ui.screens.DailyStandardsScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ParentModeScreen
import com.example.ui.theme.TidyPayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Pass2LargeTextAndParentUxTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleChild(): ChildProfile = ChildProfile(
        id = "child_maya",
        name = "Maya",
        initial = "M",
        avatarColorHex = "#1A46A0",
        balancePence = 1250L,
        savedGoalPence = 600L,
        savingsGoalTargetPence = 2000L,
        savingsGoalName = "Art Kit",
        giveBalancePence = 150L,
        currentStreakDays = 4L
    )

    private fun sampleDashboard(
        child: ChildProfile = sampleChild(),
        chores: List<ChoreJob> = emptyList(),
        standards: List<DailyStandard> = emptyList(),
        presets: List<BehaviorPreset> = listOf(
            BehaviorPreset(id = "bp_1", label = "Helped sibling", amountPence = 50L, positive = true)
        )
    ): TidyPayDashboardData = TidyPayDashboardData(
        settings = FamilySettings(
            id = "primary",
            familyName = "The Patels",
            currencySymbol = "£",
            weeklyBudgetPence = 2000L,
            standardsUnlockDays = 5L,
            payoutSchedule = PayoutSchedule.WEEKLY_SUNDAY.name,
            onboarded = true
        ),
        children = listOf(child),
        activeChild = child,
        chores = chores,
        standards = standards,
        rewards = emptyList(),
        transactions = emptyList(),
        behaviorPresets = presets,
        spotChecks = emptyList(),
        issues = emptyList(),
        notices = emptyList(),
        todayDayCode = "M",
        todayIsoDate = "2026-06-15",
        isPaydayDay = false,
        currentLocalMinuteOfDay = 8 * 60 + 30
    )

    @Test
    fun homeDashboard_at180PercentFontScale_stacksSavedCardCleanlyWithoutOverlap() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val proofStore = LocalProofStore(context)
        val dashboard = sampleDashboard(
            standards = listOf(
                DailyStandard(
                    id = "std_1",
                    childId = "child_maya",
                    title = "Make bed",
                    period = StandardPeriod.MORNING.name
                )
            )
        )
        var savingsTapped = false

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 1.8f)) {
                TidyPayTheme {
                    HomeDashboardScreen(
                        data = dashboard,
                        canEditActiveChild = true,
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
                        onOpenSavingsTab = { savingsTapped = true },
                        onSharePaydaySummary = {},
                        onSubmitSpotCheck = { _, _ -> },
                        onSubmitIssueAppeal = { _, _ -> },
                        onDismissNotice = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_balance_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_balance_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_vault_mini_card").assertIsDisplayed()

        val labelBounds = composeTestRule.onNodeWithTag("home_balance_label").getUnclippedBoundsInRoot()
        val vaultBounds = composeTestRule.onNodeWithTag("home_vault_mini_card").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Saved mini-card to stack below balance header at 1.8x font scale",
            vaultBounds.top >= labelBounds.bottom
        )

        composeTestRule.onNodeWithTag("home_vault_mini_card").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Expected Saved mini-card to remain interactive at 1.8x font scale", savingsTapped)
    }

    @Test
    fun dailyStandards_at180PercentFontScale_completeButtonGrowsWithoutClipping() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val proofStore = LocalProofStore(context)
        val dashboard = sampleDashboard(
            standards = listOf(
                DailyStandard(
                    id = "std_1",
                    childId = "child_maya",
                    title = "Make bed & tidy room",
                    period = StandardPeriod.MORNING.name,
                    completedToday = true
                )
            )
        )
        var claimed = false

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 1.8f)) {
                TidyPayTheme {
                    DailyStandardsScreen(
                        data = dashboard,
                        canEdit = true,
                        proofStore = proofStore,
                        proofVersion = 0,
                        onProofUpdated = {},
                        onBack = {},
                        onToggleStandard = {},
                        onCompleteAllToday = { claimed = true }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("standards_complete_all_button").assertIsDisplayed()
        val btnBounds = composeTestRule.onNodeWithTag("standards_complete_all_button").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected CTA button height to be at least 54.dp and grow cleanly at 1.8x font scale",
            (btnBounds.bottom - btnBounds.top) >= 54.dp
        )

        composeTestRule.onNodeWithTag("standards_complete_all_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Expected Daily Standards CTA to remain clickable at 1.8x font scale", claimed)
    }

    @Test
    fun parentMode_at180PercentFontScale_usesScrollableTabsAndCompactLockLabel() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val proofStore = LocalProofStore(context)
        val dashboard = sampleDashboard()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 1.8f)) {
                TidyPayTheme {
                    renderParentModeForTest(dashboard, proofStore)
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("exit_parent_mode_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Lock").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_hq_tab_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parent_tab_inbox").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parent_tab_family").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parent_tab_house").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parent_tab_insights").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun parentInbox_collapsesSecondaryCardsWhenPendingApprovalsExistAndTogglesCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val proofStore = LocalProofStore(context)
        val pendingChore = ChoreJob(
            id = "chore_pending_1",
            title = "Empty Dishwasher",
            rewardPence = 150L,
            claimedByChildId = "child_maya",
            status = ChoreStatus.AWAITING_APPROVAL.name
        )
        val dashboard = sampleDashboard(chores = listOf(pendingChore))

        composeTestRule.setContent {
            TidyPayTheme {
                renderParentModeForTest(dashboard, proofStore)
            }
        }
        composeTestRule.waitForIdle()

        // Behaviour form starts collapsed when approvals are pending so approvals stay front and center
        composeTestRule.onNodeWithTag("admin_hq_scroll_list")
            .performScrollToNode(hasTestTag("parent_quick_behaviour_card"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("inbox_behaviour_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_behaviour_content").assertDoesNotExist()

        // 1-tap expand reveals Quick Behaviour Adjustments
        composeTestRule.onNodeWithTag("inbox_behaviour_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("inbox_behaviour_content").assertIsDisplayed()

        // Payday Ceremony CTA remains directly accessible while per-child breakdown toggles on tap
        composeTestRule.onNodeWithTag("admin_hq_scroll_list")
            .performScrollToNode(hasTestTag("parent_payday_payouts_card"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("start_payday_ceremony_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_payday_breakdown").assertDoesNotExist()

        composeTestRule.onNodeWithTag("inbox_payday_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("inbox_payday_breakdown").assertIsDisplayed()
    }

    @Test
    fun householdSettings_categoryFilterOrganizesSettingsIntoFocusedSections() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val proofStore = LocalProofStore(context)
        val dashboard = sampleDashboard()

        composeTestRule.setContent {
            TidyPayTheme {
                renderParentModeForTest(dashboard, proofStore)
            }
        }
        composeTestRule.waitForIdle()

        // Open Household Settings sheet
        composeTestRule.onNodeWithTag("admin_more_actions_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_settings_menu").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("household_settings_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("household_settings_category_bar").assertIsDisplayed()

        // Essentials default shows Child Profiles + Add Child, hides Devices/More cards
        composeTestRule.onNodeWithTag("household_settings_list")
            .performScrollToNode(hasTestTag("parent_add_child_button"))
        composeTestRule.onNodeWithTag("parent_add_child_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_device_lockdown_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_change_pin_card").assertDoesNotExist()

        // Money & Rules shows Behaviour Presets & Budget Gate
        composeTestRule.onNodeWithTag("settings_category_money").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_settings_list")
            .performScrollToNode(hasTestTag("settings_behaviour_presets_card"))
        composeTestRule.onNodeWithTag("settings_behaviour_presets_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parent_add_child_button").assertDoesNotExist()

        // Devices & Sync shows Kid-Device Lockdown
        composeTestRule.onNodeWithTag("settings_category_devices").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_settings_list")
            .performScrollToNode(hasTestTag("settings_device_lockdown_card"))
        composeTestRule.onNodeWithTag("settings_device_lockdown_card").assertIsDisplayed()

        // More shows Change Parent PIN
        composeTestRule.onNodeWithTag("settings_category_more").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_settings_list")
            .performScrollToNode(hasTestTag("settings_change_pin_card"))
        composeTestRule.onNodeWithTag("settings_change_pin_card").assertIsDisplayed()

        // All shows every section in one list
        composeTestRule.onNodeWithTag("settings_category_all").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_settings_list")
            .performScrollToNode(hasTestTag("settings_change_pin_card"))
        composeTestRule.onNodeWithTag("settings_change_pin_card").assertIsDisplayed()
    }

    @androidx.compose.runtime.Composable
    private fun renderParentModeForTest(
        dashboard: TidyPayDashboardData,
        proofStore: LocalProofStore
    ) {
        ParentModeScreen(
            data = dashboard,
            proofStore = proofStore,
            proofVersion = 0,
            lastBehaviorUndo = null,
            deviceOwnerChildId = "",
            proofStorageBytes = 1024L,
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
