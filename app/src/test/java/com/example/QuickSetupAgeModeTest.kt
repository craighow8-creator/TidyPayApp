package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildAgeMode
import com.example.data.OnboardingChildDraft
import com.example.data.PayoutSchedule
import com.example.data.StarterStandardTemplate
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayEconomics
import com.example.data.TidyPayRepository
import com.example.ui.screens.ChildProfileDialog
import com.example.ui.screens.QuickSetupMode
import com.example.ui.screens.QuickSetupSheetContent
import com.example.ui.screens.QuickSetupStage
import com.example.ui.theme.TidyPayTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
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
class QuickSetupAgeModeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TidyPayDatabase
    private lateinit var repo: TidyPayRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TidyPayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = TidyPayRepository(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun starterStandardsForAgeMode_tailorsSetsAndPersistsInRoom(): Unit = runBlocking {
        val explorer = TidyPayEconomics.starterStandardsForAgeMode(ChildAgeMode.EXPLORER)
        val earner = TidyPayEconomics.starterStandardsForAgeMode(ChildAgeMode.EARNER)
        val teen = TidyPayEconomics.starterStandardsForAgeMode(ChildAgeMode.TEEN)

        assertEquals(4, explorer.size)
        assertEquals(4, earner.size)
        assertEquals(4, teen.size)
        assertEquals(TidyPayEconomics.OPTIONAL_STARTER_STANDARDS, earner)

        // Explorer pack excludes heavy/older-kid tasks such as dog walking or formal homework blocks
        assertTrue(explorer.none { it.schoolOnly })
        val explorerCopy = explorer.joinToString(" ") { "${it.title} ${it.description}".lowercase() }
        assertFalse(explorerCopy.contains("dog"))
        assertFalse(explorerCopy.contains("homework"))
        assertFalse(explorerCopy.contains("study"))

        // Earner and Teen packs remain distinct and include age-appropriate school/study prep
        assertTrue(earner.any { it.schoolOnly })
        assertTrue(teen.any { it.schoolOnly })
        assertFalse(explorer.map { it.title } == earner.map { it.title })
        assertFalse(earner.map { it.title } == teen.map { it.title })

        // Verify Room persistence via completeOnboarding stores ageMode + age-tailored Daily Standards
        val result = repo.completeOnboarding(
            familyName = "Miller Family",
            parentPin = "4829",
            currencySymbol = "£",
            payoutSchedule = PayoutSchedule.WEEKLY_FRIDAY,
            weeklyBudgetPence = 2000L,
            standardsUnlockDays = 5L,
            pointsPerPound = 100L,
            childrenDrafts = listOf(
                OnboardingChildDraft(
                    name = "Leo",
                    avatarColorHex = "#1A46A0",
                    ageMode = ChildAgeMode.EXPLORER
                )
            ),
            selectedStarterStandards = explorer
        )
        assertTrue(result.isSuccess)

        val children = db.dao().getAllChildren()
        assertEquals(1, children.size)
        assertEquals(ChildAgeMode.EXPLORER.name, children.first().ageMode)

        val standards = db.dao().getAllStandards()
        assertEquals(explorer.map { it.title }.toSet(), standards.map { it.title }.toSet())
    }

    @Test
    fun quickSetupSheet_showsAgeRangesInsideChips_updatesPreview_andSubmitsAgeTailoredStarters() {
        var capturedChild: OnboardingChildDraft? = null
        var capturedStarters: List<StarterStandardTemplate> = emptyList()

        composeRule.setContent {
            TidyPayTheme {
                QuickSetupSheetContent(
                    mode = QuickSetupMode.CHILD_FIRST,
                    hasExistingPin = true,
                    onLinkChildDevice = {},
                    onCompleteSetup = { _, _, _, _, _, _, _, child, starters, _, _ ->
                        capturedChild = child
                        capturedStarters = starters
                    },
                    onDismiss = {}
                )
            }
        }

        val radioRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        val switchRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)

        // All three age mode chips display both title and stacked age range with Role.RadioButton semantics
        composeRule.onNodeWithTag("quick_setup_age_explorer")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(radioRole)
            .assertTextContains("Little Explorer", substring = true)
            .assertTextContains("Ages 4–7", substring = true)
        composeRule.onNodeWithTag("quick_setup_age_earner")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(radioRole)
            .assertIsSelected()
            .assertTextContains("Rising Earner", substring = true)
            .assertTextContains("Ages 8–11", substring = true)
        composeRule.onNodeWithTag("quick_setup_age_teen")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(radioRole)
            .assertTextContains("Independent Teen", substring = true)
            .assertTextContains("Ages 12–16", substring = true)

        // Starter Daily Standards defaults ON as a single merged Role.Switch focus stop (no duplicate inner switch)
        composeRule.onNodeWithTag("quick_setup_starters_switch")
            .performScrollTo()
            .assert(switchRole)
            .assertIsOn()
        composeRule.onAllNodes(switchRole).assertCountEquals(1)
        composeRule.onNodeWithTag("quick_setup_starters_preview", useUnmergedTree = true)
            .assertTextContains("Ages 8–11", substring = true)

        // Switch to Little Explorer -> live preview updates to Ages 4–7
        composeRule.onNodeWithTag("quick_setup_age_explorer").performScrollTo().performClick()
        composeRule.onNodeWithTag("quick_setup_age_explorer").assertIsSelected()
        composeRule.onNodeWithTag("quick_setup_starters_switch").performScrollTo()
        composeRule.onNodeWithTag("quick_setup_starters_preview", useUnmergedTree = true)
            .assertTextContains("Ages 4–7", substring = true)
            .assertTextContains("Tidy toys", substring = true)

        // Fill child's name and submit -> seeds Explorer starter standards
        composeRule.onNodeWithTag("quick_setup_child_name_input").performScrollTo().performTextInput("Leo")
        composeRule.onNodeWithTag("quick_setup_submit_button").performClick()

        assertNotNull(capturedChild)
        assertEquals("Leo", capturedChild?.name)
        assertEquals(ChildAgeMode.EXPLORER, capturedChild?.ageMode)
        assertEquals(TidyPayEconomics.EXPLORER_STARTER_STANDARDS, capturedStarters)
    }

    @Test
    fun quickSetupSheet_togglingStartersOff_updatesPreviewAndSubmitsEmptyList() {
        var capturedChild: OnboardingChildDraft? = null
        var capturedStarters: List<StarterStandardTemplate>? = null

        composeRule.setContent {
            TidyPayTheme {
                QuickSetupSheetContent(
                    mode = QuickSetupMode.CHILD_FIRST,
                    hasExistingPin = true,
                    onLinkChildDevice = {},
                    onCompleteSetup = { _, _, _, _, _, _, _, child, starters, _, _ ->
                        capturedChild = child
                        capturedStarters = starters
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("quick_setup_age_teen").performScrollTo().performClick()
        composeRule.onNodeWithTag("quick_setup_starters_switch").performScrollTo()
        composeRule.onNodeWithTag("quick_setup_starters_preview", useUnmergedTree = true)
            .assertTextContains("Ages 12–16", substring = true)

        // Toggle Starter Daily Standards OFF
        composeRule.onNodeWithTag("quick_setup_starters_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("quick_setup_starters_switch").assertIsOff()
        composeRule.onNodeWithTag("quick_setup_starters_preview", useUnmergedTree = true)
            .assertTextContains("Off", substring = true)

        composeRule.onNodeWithTag("quick_setup_child_name_input").performScrollTo().performTextInput("Sam")
        composeRule.onNodeWithTag("quick_setup_submit_button").performClick()

        assertEquals(ChildAgeMode.TEEN, capturedChild?.ageMode)
        assertEquals(emptyList<StarterStandardTemplate>(), capturedStarters)
    }

    @Test
    fun quickSetupSheet_compact320dpAnd200PercentFontScale_stacksActionsCleanlyWithoutOverlap() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                TidyPayTheme {
                    Box(modifier = Modifier.width(320.dp).height(900.dp)) {
                        QuickSetupSheetContent(
                            mode = QuickSetupMode.PIN_FIRST,
                            hasExistingPin = false,
                            onLinkChildDevice = {},
                            onCompleteSetup = { _, _, _, _, _, _, _, _, _, _, _ -> },
                            onDismiss = {},
                            initialStageOverride = QuickSetupStage.CHILD
                        )
                    }
                }
            }
        }

        val submitNode = composeRule.onNodeWithTag("quick_setup_submit_button")
        val backNode = composeRule.onNodeWithTag("quick_setup_back_button")

        submitNode.assertIsDisplayed()
        backNode.assertIsDisplayed()
        composeRule.onAllNodesWithTag("quick_setup_link_phone_button").assertCountEquals(0)

        val submitBounds = submitNode.getUnclippedBoundsInRoot()
        val backBounds = backNode.getUnclippedBoundsInRoot()

        // Stacked vertically with clear breathing room and zero vertical overlap
        assertTrue(
            "Expected Submit (${submitBounds.bottom}) above Back (${backBounds.top})",
            submitBounds.bottom <= backBounds.top
        )
        // All controls remain within the 320.dp container width
        assertTrue("Submit overflows 320.dp: ${submitBounds.right}", submitBounds.right <= 320.dp)
        assertTrue("Back overflows 320.dp: ${backBounds.right}", backBounds.right <= 320.dp)

        // Age chips remain left-aligned with the form and within 320.dp width without clipping
        val explorerBounds = composeRule.onNodeWithTag("quick_setup_age_explorer")
            .performScrollTo()
            .getUnclippedBoundsInRoot()
        assertTrue("Explorer chip overflows 320.dp: ${explorerBounds.right}", explorerBounds.right <= 320.dp)
        assertTrue(
            "Expected Explorer chip (${explorerBounds.left}) left-aligned with Submit (${submitBounds.left})",
            abs((explorerBounds.left - submitBounds.left).value) <= 1f
        )
    }

    @Test
    fun adminHqAddChildDialog_usesConsistentTwoLineAgeModeChips() {
        composeRule.setContent {
            TidyPayTheme {
                ChildProfileDialog(
                    initial = null,
                    currencySymbol = "£",
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> }
                )
            }
        }

        val radioRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

        composeRule.onNodeWithTag("child_age_mode_chip_row").performScrollTo()
        composeRule.onNodeWithTag("age_mode_chip_explorer")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(radioRole)
            .assertTextContains("Little Explorer", substring = true)
            .assertTextContains("Ages 4–7", substring = true)
        composeRule.onNodeWithTag("age_mode_chip_earner")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(radioRole)
            .assertIsSelected()
            .assertTextContains("Rising Earner", substring = true)
            .assertTextContains("Ages 8–11", substring = true)
        composeRule.onNodeWithTag("age_mode_chip_teen")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(radioRole)
            .assertTextContains("Independent Teen", substring = true)
            .assertTextContains("Ages 12–16", substring = true)

        composeRule.onNodeWithTag("age_mode_chip_teen").performClick()
        composeRule.onNodeWithTag("age_mode_chip_teen").assertIsSelected()
    }
}
