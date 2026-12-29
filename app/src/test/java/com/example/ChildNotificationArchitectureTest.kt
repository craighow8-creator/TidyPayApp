package com.example

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuditStatus
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.StandardPeriod
import com.example.notifications.SmartReminderEngine
import com.example.notifications.TidyPayReminderManager
import com.example.ui.TidyPayDashboardData
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.theme.TidyPayTheme
import com.example.widget.TidyPayWidgetDeepLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChildNotificationArchitectureTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun sampleChild(
        id: String = "c_anna",
        name: String = "Anna"
    ) = ChildProfile(
        id = id,
        name = name,
        initial = name.first().uppercase(),
        avatarColorHex = "#5B4FE9",
        balancePence = 800L,
        pointsBalance = 400L,
        screenTimeBankMinutes = 60L,
        currentStreakDays = 3L,
        weekCompletedDays = listOf("MON", "TUE", "WED")
    )

    private fun sampleDashboard(
        child: ChildProfile = sampleChild(),
        standards: List<DailyStandard> = emptyList(),
        chores: List<ChoreJob> = emptyList()
    ) = TidyPayDashboardData(
        settings = FamilySettings(onboarded = true, familyName = "Taylor"),
        children = listOf(child),
        activeChild = child,
        standards = standards,
        chores = chores,
        rewards = emptyList(),
        transactions = emptyList(),
        spotChecks = emptyList(),
        issues = emptyList(),
        behaviorPresets = emptyList(),
        notices = emptyList(),
        todayDayCode = "MON",
        todayIsoDate = "2026-12-28",
        isPaydayDay = false
    )

    @Test
    fun viewAsChild_withPendingEveningSignOffs_showsNoBellAndLeaksNoParentBadgeCount() {
        val anna = sampleChild()
        val pendingStd1 = DailyStandard(
            id = "std_1",
            childId = anna.id,
            title = "Make Bed",
            period = StandardPeriod.MORNING.name,
            completedToday = true,
            verifiedByParent = false
        )
        val pendingStd2 = DailyStandard(
            id = "std_2",
            childId = anna.id,
            title = "Tidy Desk",
            period = StandardPeriod.EVENING.name,
            completedToday = true,
            verifiedByParent = false
        )
        val pendingChore = ChoreJob(
            id = "ch_1",
            title = "Hoover Lounge",
            status = ChoreStatus.AWAITING_APPROVAL.name,
            claimedByChildId = anna.id,
            rewardPence = 200L
        )
        val data = sampleDashboard(
            child = anna,
            standards = listOf(pendingStd1, pendingStd2),
            chores = listOf(pendingChore)
        )
        // Sanity check: Admin HQ sees 3 pending items
        assertEquals(3, data.pendingNotificationCount)

        composeRule.setContent {
            TidyPayTheme {
                HomeDashboardScreen(
                    data = data,
                    canEditActiveChild = true,
                    isKidLockedDevice = false, // Parent "View as Anna" mode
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
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Hi, Anna").assertIsDisplayed()
        composeRule.onNodeWithTag("home_switch_child_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_notifications_button").assertDoesNotExist()
        composeRule.onNodeWithText("Awaiting Sign-Off").assertDoesNotExist()
        composeRule.onNodeWithText("Evening Sign-Off").assertDoesNotExist()
        composeRule.onNodeWithTag("home_action_needed_banner").assertDoesNotExist()
    }

    @Test
    fun actionNeededBanner_showsVoidedNeedsFixAndProofRequested_thenHidesWhenCleared() {
        val anna = sampleChild()
        val initialStandards = listOf(
            DailyStandard(
                id = "std_voided",
                childId = anna.id,
                title = "Clean Room",
                period = StandardPeriod.MORNING.name,
                completedToday = false,
                auditStatus = AuditStatus.FAILED.name,
                auditNote = "Toys still on floor"
            ),
            DailyStandard(
                id = "std_flagged",
                childId = anna.id,
                title = "Brush Teeth",
                period = StandardPeriod.MORNING.name,
                completedToday = false,
                flaggedNote = "Please try again carefully"
            ),
            DailyStandard(
                id = "std_proof",
                childId = anna.id,
                title = "Put Dishes Away",
                period = StandardPeriod.EVENING.name,
                completedToday = true,
                requiresPhotoProof = true
            )
        )
        val clearedStandards = listOf(
            initialStandards[0].copy(
                auditStatus = AuditStatus.NONE.name,
                auditNote = "",
                completedToday = true,
                verifiedByParent = true
            ),
            initialStandards[1].copy(
                flaggedNote = "",
                completedToday = true,
                verifiedByParent = true
            ),
            initialStandards[2].copy(
                requiresPhotoProof = false,
                verifiedByParent = true
            )
        )

        var currentData by mutableStateOf(sampleDashboard(child = anna, standards = initialStandards))

        composeRule.setContent {
            TidyPayTheme {
                HomeDashboardScreen(
                    data = currentData,
                    canEditActiveChild = true,
                    isKidLockedDevice = true,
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
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_action_needed_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("home_action_needed_item_audit_std_std_voided").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_action_needed_item_flagged_std_std_flagged").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_action_needed_item_proof_std_std_proof").performScrollTo().assertIsDisplayed()

        // Inline status pills on Today's Focus rows replace green Done
        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_standard_action_std_voided"))
        composeRule.onNodeWithTag("home_standard_voided_std_voided", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_standard_completed_std_voided", useUnmergedTree = true).assertDoesNotExist()

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_standard_action_std_flagged"))
        composeRule.onNodeWithTag("home_standard_needs_fix_std_flagged", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_standard_completed_std_flagged", useUnmergedTree = true).assertDoesNotExist()

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_standard_action_std_proof"))
        composeRule.onNodeWithTag("home_standard_proof_requested_std_proof", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_standard_completed_std_proof", useUnmergedTree = true).assertDoesNotExist()

        // Clear all parent actions -> inline banner disappears completely
        composeRule.runOnIdle {
            currentData = sampleDashboard(child = anna, standards = clearedStandards)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_action_needed_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("home_standard_voided_std_voided", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("home_standard_needs_fix_std_flagged", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("home_standard_proof_requested_std_proof", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun childPushAlert_embedsDeepLinkExtras_andHomeDashboardOpensFocusedTask() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val copy = SmartReminderEngine.buildChildTaskNeedsAttentionAlert(
            taskTitle = "Clean Room",
            isAuditFailed = true,
            note = "Toys on floor"
        )
        assertTrue(copy.title.contains("Action Needed"))
        assertTrue(copy.body.contains("Daily Unlock paused"))

        val proofCopy = SmartReminderEngine.buildChildProofRequestedAlert("Make Bed")
        assertEquals("Photo Proof Requested", proofCopy.title)
        assertTrue(proofCopy.body.contains("live camera"))

        val signOffCopy = SmartReminderEngine.buildChildEveningSignOffAlert(3)
        assertEquals("Evening Sign-Off Complete", signOffCopy.title)
        assertTrue(signOffCopy.body.contains("3 Daily Standards"))

        val rewardCopy = SmartReminderEngine.buildChildRewardApprovedAlert("Movie Night")
        assertEquals("Reward Approved!", rewardCopy.title)

        val posted = TidyPayReminderManager.postChildAlert(
            context = context,
            childId = "c_anna",
            copy = copy,
            alertKind = TidyPayWidgetDeepLink.ALERT_AUDIT_FAILED,
            itemType = "standard",
            itemId = "std_voided",
            destination = TidyPayWidgetDeepLink.DEST_HOME,
            notificationId = 9055
        )
        assertTrue(posted)

        val notification = Shadows.shadowOf(nm).getNotification(9055)
        val savedIntent: Intent = Shadows.shadowOf(notification.contentIntent).savedIntent
        assertEquals(TidyPayWidgetDeepLink.DEST_HOME, savedIntent.getStringExtra(TidyPayWidgetDeepLink.EXTRA_DESTINATION))
        assertEquals("c_anna", savedIntent.getStringExtra(TidyPayWidgetDeepLink.EXTRA_CHILD_ID))
        assertEquals("standard", savedIntent.getStringExtra(TidyPayWidgetDeepLink.EXTRA_ITEM_TYPE))
        assertEquals("std_voided", savedIntent.getStringExtra(TidyPayWidgetDeepLink.EXTRA_ITEM_ID))
        assertEquals(TidyPayWidgetDeepLink.ALERT_AUDIT_FAILED, savedIntent.getStringExtra(TidyPayWidgetDeepLink.EXTRA_ALERT_KIND))

        // Verify HomeDashboardScreen consumes deep-link focus and opens the AuditEvidenceViewerDialog
        val anna = sampleChild()
        val voidedStd = DailyStandard(
            id = "std_voided",
            childId = anna.id,
            title = "Clean Room",
            period = StandardPeriod.MORNING.name,
            auditStatus = AuditStatus.FAILED.name,
            auditNote = "Toys on floor"
        )
        var consumed = false
        composeRule.setContent {
            var tick by remember { mutableIntStateOf(1) }
            TidyPayTheme {
                HomeDashboardScreen(
                    data = sampleDashboard(child = anna, standards = listOf(voidedStd)),
                    canEditActiveChild = true,
                    isKidLockedDevice = true,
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
                    onDismissNotice = {},
                    deepLinkFocusItemType = "standard",
                    deepLinkFocusItemId = "std_voided",
                    deepLinkFocusTick = tick,
                    onConsumeDeepLinkFocus = {
                        consumed = true
                        tick = 0
                    }
                )
            }
        }
        composeRule.waitForIdle()

        assertTrue("Deep-link focus should be consumed once matched", consumed)
        composeRule.onNode(isDialog()).assertIsDisplayed()
        composeRule.onNodeWithText("Parent Audit: Failed").assertIsDisplayed()
        composeRule.onNodeWithText("Parent Note").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Toys on floor").assertCountEquals(2)
        composeRule.onNodeWithTag("audit_viewer_close_button").performClick()
        composeRule.waitForIdle()
        assertFalse(consumed.not())
    }
}
