package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.ChoreTemplate
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.OnboardingChildDraft
import com.example.data.PayoutSchedule
import com.example.data.StarterTemplatePacksCatalog
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.toDomain
import com.example.data.toEntity
import com.example.ui.screens.ChildAuditSheet
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.TidyPayTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SickDayAndOnboardingFixesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: TidyPayDatabase
    private lateinit var repository: TidyPayRepository

    @Before
    fun setUp(): Unit = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        database = TidyPayDatabase.getInstance(context)
        repository = TidyPayRepository(context)
        repository.resetAllFamilyData()
    }

    @After
    fun tearDown(): Unit = runBlocking {
        repository.resetAllFamilyData()
    }

    @Test
    fun sickDayToggleOnThenOff_revertsIncompleteDayAndDistinguishesSickBarFromCompleted(): Unit = runBlocking {
        val todayIso = "2026-04-11" // Saturday
        val todayCode = "Sa"
        val child = ChildProfile(
            id = "child_sick_revert",
            name = "Mia",
            initial = "M",
            currentStreakDays = 0L,
            weekCompletedDays = emptyList(),
            completedDateKeys = emptyList(),
            excusedToday = false
        )
        database.dao().upsertSettings(FamilySettings(familyName = "Clarke", onboarded = true).toEntity())
        database.dao().upsertChild(child.toEntity())
        database.dao().upsertStandard(
            DailyStandard(
                id = "std_bed",
                childId = child.id,
                title = "Make Bed",
                completedToday = false
            ).toEntity()
        )

        // Turn Sick Day ON -> excusedToday = true, distinct sick bar in audit sheet (NOT emerald done)
        val frozen = repository.setChildSickFreeze(
            childId = child.id,
            days = 1,
            todayDayCode = todayCode,
            todayIso = todayIso
        ).getOrThrow()
        assertTrue(frozen.excusedToday)
        assertTrue(frozen.weekCompletedDays.contains(todayCode))
        assertFalse("Sick freeze must not pollute completedDateKeys", frozen.completedDateKeys.contains(todayIso))
        assertTrue(frozen.currentStreakDays >= 1L)

        var renderedChild by mutableStateOf(frozen)
        composeRule.setContent {
            TidyPayTheme {
                ChildAuditSheet(
                    child = renderedChild,
                    standards = emptyList(),
                    activeChores = emptyList(),
                    currencySymbol = "£",
                    onToggleExcused = {},
                    onVerifyOrFlagStandard = { _, _, _, _ -> },
                    onQuickApproveChore = {},
                    onQuickReleaseChore = {},
                    todayDayCode = todayCode,
                    todayIsoDate = todayIso,
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("audit_consistency_bar_sick_Sa").assertIsDisplayed()
        composeRule.onNodeWithTag("audit_consistency_legend_sick").assertIsDisplayed()
        composeRule.onNodeWithTag("audit_consistency_bar_done_Sa").assertDoesNotExist()

        // Turn Sick Day OFF when today's standards are NOT completed -> reverts Sa to pending & streak to 0
        val reverted = repository.setChildSickFreeze(
            childId = child.id,
            days = 0,
            todayDayCode = todayCode,
            todayIso = todayIso
        ).getOrThrow()
        assertFalse(reverted.excusedToday)
        assertFalse("Incomplete day Sa must be removed from weekCompletedDays", reverted.weekCompletedDays.contains(todayCode))
        assertEquals(0L, reverted.currentStreakDays)

        composeRule.runOnIdle { renderedChild = reverted }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("audit_consistency_bar_empty_Sa").assertIsDisplayed()
        composeRule.onNodeWithTag("audit_consistency_bar_done_Sa").assertDoesNotExist()
        composeRule.onNodeWithTag("audit_consistency_bar_sick_Sa").assertDoesNotExist()
    }

    @Test
    fun sickDayToggleOff_preservesCompletedDayWhenStandardsActuallyCompleted(): Unit = runBlocking {
        val todayIso = "2026-04-11"
        val todayCode = "Sa"
        val child = ChildProfile(
            id = "child_sick_done",
            name = "Sam",
            initial = "S",
            currentStreakDays = 1L,
            weekCompletedDays = listOf(todayCode),
            completedDateKeys = listOf(todayIso),
            excusedToday = false
        )
        database.dao().upsertSettings(FamilySettings(familyName = "Clarke", onboarded = true).toEntity())
        database.dao().upsertChild(child.toEntity())
        database.dao().upsertStandard(
            DailyStandard(
                id = "std_done",
                childId = child.id,
                title = "Brush Teeth",
                completedToday = true
            ).toEntity()
        )

        repository.setChildSickFreeze(child.id, 1, todayCode, todayIso).getOrThrow()
        val turnedOff = repository.setChildSickFreeze(child.id, 0, todayCode, todayIso).getOrThrow()

        assertFalse(turnedOff.excusedToday)
        assertTrue("Genuinely completed day Sa must stay completed", turnedOff.weekCompletedDays.contains(todayCode))
        assertTrue(turnedOff.completedDateKeys.contains(todayIso))
        assertEquals(1L, turnedOff.currentStreakDays)
    }

    @Test
    fun onboardingStep2AndStep3_fixTruncationPhotoCopyContinueLabelAndMultiChildChorePackClarity(): Unit = runBlocking {
        var capturedChildren: List<OnboardingChildDraft> = emptyList()
        var capturedChores: List<ChoreTemplate> = emptyList()

        composeRule.setContent {
            TidyPayTheme {
                OnboardingScreen(
                    onCompleteOnboarding = { _, _, _, _, _, _, _, children, _, _, chores, _ ->
                        capturedChildren = children
                        capturedChores = chores
                    }
                )
            }
        }

        // Welcome -> Step 1
        composeRule.onNodeWithTag("onboarding_get_started_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_family_name_input").performTextInput("Taylor")
        composeRule.onNodeWithTag("onboarding_pin_input").performTextInput("1234")
        composeRule.onNodeWithTag("onboarding_next_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        // Step 2: verify full subtitle, concise photo helper text, and shortened "Continue" CTA
        composeRule.onNodeWithTag("onboarding_step_subtitle")
            .assertTextContains("Create a profile and badge colour for each child.")
        composeRule.onNodeWithText("Tap photo, camera, or gallery").performScrollTo().assertIsDisplayed()

        // Add child 1: Maya (Explorer, 4-7)
        composeRule.onNodeWithTag("onboarding_child_name_input").performScrollTo().performTextInput("Maya")
        composeRule.onNodeWithTag("onboarding_age_mode_EXPLORER").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_add_child_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Add child 2: Leo (Earner, 8-11)
        composeRule.onNodeWithTag("onboarding_child_name_input").performScrollTo().performTextInput("Leo")
        composeRule.onNodeWithTag("onboarding_age_mode_EARNER").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_add_child_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Step 2 CTA reads crisp "Continue" (no longer truncated "Continue to Standards")
        composeRule.onNodeWithTag("onboarding_next_button")
            .assertTextContains("Continue")
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()

        // Step 3: verify crisp non-truncated header & subtitle
        composeRule.onNodeWithTag("onboarding_step_title")
            .assertTextContains("Starter Daily Standards")
        composeRule.onNodeWithTag("onboarding_step_subtitle")
            .assertTextContains("Pick daily standards to start, or begin clean.")

        // Toggle Starter Chore Pack -> defaults to matching age groups for Maya & Leo
        composeRule.onNodeWithTag("onboarding_chore_pack_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_chore_age_match_note").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_chore_matched_group_EXPLORER").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_chore_matched_group_EARNER").performScrollTo().assertIsDisplayed()

        // Switch to One Pack for All -> verify all 4 non-clipped age-group pills render cleanly
        composeRule.onNodeWithTag("onboarding_chore_scope_all").performScrollTo().performClick()
        composeRule.waitForIdle()
        StarterTemplatePacksCatalog.CHORE_PACKS.forEach { pack ->
            composeRule.onNodeWithTag("onboarding_chore_pack_${pack.id}").performScrollTo().assertIsDisplayed()
        }

        // Switch back to Match Age Groups and finish onboarding
        composeRule.onNodeWithTag("onboarding_chore_scope_match_age").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_finish_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(2, capturedChildren.size)
        assertTrue(capturedChores.any { it.targetAgeMode == ChildAgeMode.EXPLORER })
        assertTrue(capturedChores.any { it.targetAgeMode == ChildAgeMode.EARNER })

        // Verify repository actually assigns age-matched chores to matching child profiles
        repository.completeOnboarding(
            familyName = "Taylor",
            parentPin = "1234",
            currencySymbol = "£",
            payoutSchedule = PayoutSchedule.WEEKLY_FRIDAY,
            weeklyBudgetPence = 2000L,
            standardsUnlockDays = 5L,
            pointsPerPound = 100L,
            childrenDrafts = capturedChildren,
            selectedStarterStandards = emptyList(),
            selectedStarterChores = capturedChores
        ).getOrThrow()

        val savedChildren = database.dao().getAllChildren().map { it.toDomain() }
        val maya = savedChildren.first { it.name == "Maya" }
        val leo = savedChildren.first { it.name == "Leo" }
        val savedChores = database.dao().getAllChores().map { it.toDomain() }
        assertTrue("Explorer chores should be assigned to Maya", savedChores.any { it.assignedChildId == maya.id })
        assertTrue("Earner chores should be assigned to Leo", savedChores.any { it.assignedChildId == leo.id })
        assertTrue("All age-matched chores should have a matching assignee", savedChores.all { it.assignedChildId == maya.id || it.assignedChildId == leo.id })
    }
}
