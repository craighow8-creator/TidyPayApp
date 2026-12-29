package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildProfile
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.RewardCategory
import com.example.data.StandardPeriod
import com.example.ui.TidyPayDashboardData
import com.example.ui.screens.ChoreEditorDialog
import com.example.ui.screens.DailyStandardsScreen
import com.example.ui.screens.FeedbackCategory
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.PARENT_WISHLIST_TOPICS
import com.example.ui.screens.ParentFeedbackFormatter
import com.example.ui.screens.ParentFeedbackSheet
import com.example.ui.screens.ParentModeScreen
import com.example.ui.screens.PrivacyPolicyDialog
import com.example.ui.screens.RewardEditorDialog
import com.example.ui.screens.StandardEditorDialog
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
class UnifiedExperienceAndFeedbackTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun emptyHouseholdData(): TidyPayDashboardData {
        val child = ChildProfile(id = "child_1", name = "Maya", initial = "M", balancePence = 450L)
        return TidyPayDashboardData(
            settings = FamilySettings(id = "local_family", familyName = "Patel Family", onboarded = true),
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
    }

    @Test
    fun `unified chore editor shows essentials first and collapses advanced options by default`() {
        val child = ChildProfile(id = "child_1", name = "Maya", initial = "M")
        var savedTitle = ""
        var savedRewardPence = -1L

        composeTestRule.setContent {
            TidyPayTheme {
                ChoreEditorDialog(
                    initial = null,
                    children = listOf(child),
                    currencySymbol = "£",
                    onDismiss = {},
                    onSave = { _, title, _, _, rewardPence, _, _, _, _, _, _, _, _, _, _ ->
                        savedTitle = title
                        savedRewardPence = rewardPence
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Essentials immediately visible; advanced controls collapsed by default
        composeTestRule.onNodeWithTag("chore_editor_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chore_quick_amount_2_00").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("chore_advanced_toggle").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Cooldown Lock").assertDoesNotExist()

        // Tap quick-amount preset £2.00 and enter title
        composeTestRule.onNodeWithTag("chore_quick_amount_2_00").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("chore_editor_title").performScrollTo().performTextInput("Empty dishwasher")

        // Expand advanced options and verify controls appear
        composeTestRule.onNodeWithTag("chore_advanced_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Cooldown Lock").performScrollTo().assertIsDisplayed()

        // Save emits clean title and quick-selected reward
        composeTestRule.onNodeWithTag("chore_editor_save_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Empty dishwasher", savedTitle)
        assertEquals(200L, savedRewardPence)
    }

    @Test
    fun `unified daily habit editor shows essentials first and expands advanced options cleanly`() {
        val child = ChildProfile(id = "child_1", name = "Maya", initial = "M")
        var savedTitle = ""
        var savedPeriod = StandardPeriod.EVENING
        var savedReward = -1L

        composeTestRule.setContent {
            TidyPayTheme {
                StandardEditorDialog(
                    initial = null,
                    defaultChildId = child.id,
                    children = listOf(child),
                    currencySymbol = "£",
                    onDismiss = {},
                    onSave = { _, _, title, _, period, _, _, _, rewardPence, _ ->
                        savedTitle = title
                        savedPeriod = period
                        savedReward = rewardPence
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("standard_editor_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("standard_editor_title").performTextInput("Pack PE kit")
        composeTestRule.onNodeWithTag("standard_advanced_toggle").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("School-Day Only").assertDoesNotExist()

        // Scroll quick-amount row into viewport and pick £0.50
        composeTestRule.onNodeWithTag("standard_editor_amount").performScrollTo()
        composeTestRule.onNodeWithTag("standard_quick_amount_0_50").performClick()

        composeTestRule.onNodeWithTag("standard_advanced_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("School-Day Only").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("standard_editor_save_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Pack PE kit", savedTitle)
        assertEquals(StandardPeriod.MORNING, savedPeriod)
        assertEquals(50L, savedReward)
    }

    @Test
    fun `unified reward editor shows essentials first and expands advanced options on demand`() {
        var savedTitle = ""
        var savedCost = -1L
        var savedCategory = RewardCategory.TREATS

        composeTestRule.setContent {
            TidyPayTheme {
                RewardEditorDialog(
                    initial = null,
                    currencySymbol = "£",
                    onDismiss = {},
                    onSave = { _, title, _, cat, cost, _ ->
                        savedTitle = title
                        savedCost = cost
                        savedCategory = cat
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reward_editor_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reward_quick_amount_5_00").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("reward_advanced_toggle").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Banked Minutes (Optional)").assertDoesNotExist()

        composeTestRule.onNodeWithTag("reward_editor_title").performScrollTo().performTextInput("Pizza night pick")
        composeTestRule.onNodeWithTag("reward_quick_amount_5_00").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("reward_advanced_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Banked Minutes (Optional)").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("reward_editor_save_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Pizza night pick", savedTitle)
        assertEquals(500L, savedCost)
        assertEquals(RewardCategory.SCREEN_TIME, savedCategory)
    }

    @Test
    fun `child Home Today's Focus empty state has zero Admin HQ copy and triggers Suggest a Job`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val data = emptyHouseholdData()
        var openedAdmin = false
        var suggestedJob = false

        composeTestRule.setContent {
            TidyPayTheme {
                HomeDashboardScreen(
                    data = data,
                    canEditActiveChild = true,
                    proofStore = LocalProofStore(context),
                    proofVersion = 0,
                    onProofUpdated = {},
                    onSwitchChildClick = {},
                    onParentLockClick = { openedAdmin = true },
                    onToggleStandard = {},
                    onOpenDailyStandards = {},
                    onOpenCalendarHistory = {},
                    onOpenEarningsBreakdown = {},
                    onOpenEarnTab = {},
                    onSharePaydaySummary = {},
                    onSubmitSpotCheck = { _, _ -> },
                    onSubmitIssueAppeal = { _, _ -> },
                    onDismissNotice = {},
                    onSuggestJob = { suggestedJob = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasAnyDescendant(hasTestTag("empty_home_habits_cta")))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Admin HQ", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Parent HQ", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("empty_home_habits_cta").assertIsDisplayed().performClick()
        assertTrue("Expected Today's Focus empty CTA to launch Suggest a Job", suggestedJob)
        assertFalse("Today's Focus empty CTA must never launch Admin HQ", openedAdmin)
    }

    @Test
    fun `child Perks empty state omits Admin HQ copy and triggers Suggest a Job`() {
        val data = emptyHouseholdData()
        var perksSuggested = false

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
                    onOpenParentMode = {},
                    onSuggestJob = { perksSuggested = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Admin HQ", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("empty_rewards_primary_cta").assertIsDisplayed().performClick()
        assertTrue("Expected Perks empty CTA to trigger Suggest a Job", perksSuggested)
    }

    @Test
    fun `child Daily Standards empty state omits Admin HQ copy and triggers Suggest a Job`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val data = emptyHouseholdData()
        var standardsSuggested = false

        composeTestRule.setContent {
            TidyPayTheme {
                DailyStandardsScreen(
                    data = data,
                    canEdit = true,
                    proofStore = LocalProofStore(context),
                    proofVersion = 0,
                    onProofUpdated = {},
                    onBack = {},
                    onToggleStandard = {},
                    onCompleteAllToday = {},
                    onSuggestJob = { standardsSuggested = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Admin HQ", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("empty_standards_suggest_cta").assertIsDisplayed().performClick()
        assertTrue("Expected Daily Standards empty CTA to trigger Suggest a Job", standardsSuggested)
    }

    @Test
    fun `parent feedback formatter builds structured zero-PII email body and respects diagnostics toggle`() {
        val subject = ParentFeedbackFormatter.buildSubject(FeedbackCategory.FEATURE_IDEA, appVersionName = "1.0")
        assertEquals("[TidyPay v1.0] Feature Idea", subject)

        val bodyWithDiag = ParentFeedbackFormatter.buildBody(
            category = FeedbackCategory.FEATURE_IDEA,
            selectedTopics = setOf("Co-parent sync", "More UK templates"),
            message = "Would love an alternating weekend rota!",
            includeDiagnostics = true,
            appVersionName = "1.0",
            androidRelease = "16",
            deviceModel = "Pixel 9"
        )
        assertTrue(bodyWithDiag.contains("Category: Feature Idea"))
        assertTrue(bodyWithDiag.contains("Wishlist Topics: Co-parent sync, More UK templates"))
        assertTrue(bodyWithDiag.contains("Would love an alternating weekend rota!"))
        assertTrue(bodyWithDiag.contains("TidyPay v1.0 · Android 16 · Pixel 9"))

        val bodyWithoutDiag = ParentFeedbackFormatter.buildBody(
            category = FeedbackCategory.BUG_REPORT,
            selectedTopics = emptySet(),
            message = "Timer paused unexpectedly",
            includeDiagnostics = false,
            appVersionName = "1.0",
            androidRelease = "16",
            deviceModel = "Pixel 9"
        )
        assertFalse(bodyWithoutDiag.contains("Non-Personal Device Info"))
        assertFalse(bodyWithoutDiag.contains("Pixel 9"))
    }

    @Test
    fun `parent feedback sheet enables submission once topic or note is entered and copies cleanly`() {
        var noticed = ""

        composeTestRule.setContent {
            TidyPayTheme {
                ParentFeedbackSheet(
                    onFeedbackNotice = { noticed = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("feedback_send_email_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("feedback_topic_0").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("feedback_send_email_button").assertIsEnabled()

        composeTestRule.onNodeWithTag("feedback_copy_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue("Expected copy confirmation notice", noticed.contains(ParentFeedbackFormatter.SUPPORT_EMAIL))
    }

    @Test
    fun `admin hq overflow menu opens Parent Feedback sheet cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val proofStore = LocalProofStore(context)
        val data = emptyHouseholdData()

        composeTestRule.setContent {
            TidyPayTheme {
                ParentModeScreen(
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
                    onUpdatePin = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_more_actions_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_actions_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_feedback_menu").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parent_feedback_sheet").assertIsDisplayed()
        assertTrue(PARENT_WISHLIST_TOPICS.isNotEmpty())
    }

    @Test
    fun `privacy policy dialog reflects families policy uk childrens code and encrypted backup disclosures`() {
        composeTestRule.setContent {
            TidyPayTheme {
                PrivacyPolicyDialog(onDismiss = {})
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("privacy_policy_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("AES-256-GCM", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Children's Privacy & Safe Design Principles", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }
}
