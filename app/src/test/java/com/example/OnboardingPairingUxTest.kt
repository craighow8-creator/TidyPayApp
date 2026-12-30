package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildProfile
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.NearbyUiState
import com.example.data.cloud.CloudSessionState
import com.example.data.cloud.CloudSyncStatus
import com.example.ui.TidyPayDashboardData
import com.example.ui.screens.CloudSyncSettingsCard
import com.example.ui.screens.HouseholdSettingsSheet
import com.example.ui.screens.LinkChildDeviceDialog
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ParentModeScreen
import com.example.ui.screens.QuickSetupBottomSheet
import com.example.ui.screens.QuickSetupMode
import com.example.ui.theme.TidyPayAppearancePreferences
import com.example.ui.theme.TidyPayTheme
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
class OnboardingPairingUxTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("tidypay_appearance_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        TidyPayAppearancePreferences.resetCacheForTesting()
    }

    private fun sampleChild(id: String = "c_maya", name: String = "Maya") = ChildProfile(
        id = id,
        name = name,
        initial = name.first().uppercase(),
        avatarColorHex = "#5B4FE9"
    )

    private fun sampleDashboard(child: ChildProfile = sampleChild()) = TidyPayDashboardData(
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

    @Test
    fun quickSetupBottomSheet_childFirst_alsoLandsInAdminHq() {
        var capturedOpenAdminAfter: Boolean? = null

        composeRule.setContent {
            TidyPayTheme {
                QuickSetupBottomSheet(
                    mode = QuickSetupMode.CHILD_FIRST,
                    hasExistingPin = true,
                    onLinkChildDevice = {},
                    onCompleteSetup = { _, _, _, _, _, _, _, _, _, _, openAdminAfter ->
                        capturedOpenAdminAfter = openAdminAfter
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("quick_setup_child_name_input").performTextInput("Maya")
        composeRule.onNodeWithTag("quick_setup_submit_button")
            .assertTextContains("Save & open Admin HQ", substring = true)
            .assertIsEnabled()
            .performClick()

        assertEquals(true, capturedOpenAdminAfter)
        composeRule.onAllNodesWithTag("quick_setup_link_phone_button").assertCountEquals(0)
    }

    @Test
    fun onboardingWelcomeStep_presentsEqualRoleFirstSetupAndLinkChoices() {
        var linkClicked = false

        composeRule.setContent {
            TidyPayTheme {
                OnboardingScreen(
                    onLinkChildDevice = { linkClicked = true },
                    onCompleteOnboarding = { _, _, _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("onboarding_get_started_button")
            .assertIsDisplayed()
            .assertTextContains("Set up a new family", substring = true)
        composeRule.onNodeWithTag("onboarding_link_child_device_button")
            .assertIsDisplayed()
            .assertTextContains("Link this device to a family", substring = true)
            .performClick()

        assertTrue(linkClicked)
    }

    @Test
    fun adminHq_showsDismissiblePairingNextStepCard_andVisibleViewAsChildAction() {
        val child = sampleChild(id = "c_maya", name = "Maya")
        val data = sampleDashboard(child)
        var dismissed = false
        var viewedChild: ChildProfile? = null
        var enableInviteCalled = false

        composeRule.setContent {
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
                    cloudSession = CloudSessionState(
                        isSignedIn = true,
                        householdId = "hh_123",
                        role = "parent",
                        syncStatus = CloudSyncStatus.SYNCED
                    ),
                    showPairingNextStepCard = true,
                    onDismissPairingNextStepCard = { dismissed = true },
                    onViewAsChild = { viewedChild = it },
                    onEnableCloudAndCreateInvite = { _, _, _ -> enableInviteCalled = true }
                )
            }
        }

        // Pairing next-step card shows both options on Today tab
        composeRule.onNodeWithTag("admin_pairing_next_step_card").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_pair_child_phone_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Pair Maya's phone", substring = true)
            .performClick()
        composeRule.waitForIdle()

        // Tapping "Pair Maya's phone" opens Household Settings -> Devices & Sync and CloudInviteDialog pre-selected to Child Device + Maya
        assertTrue(enableInviteCalled)
        composeRule.onNodeWithTag("household_settings_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("cloud_invite_dialog").assertIsDisplayed()
        composeRule.onNode(
            hasText("Child Device") and hasAnyAncestor(hasTestTag("cloud_invite_dialog"))
        ).performScrollTo().assertIsSelected()
        composeRule.onNode(
            hasText("Maya") and hasAnyAncestor(hasTestTag("cloud_invite_dialog"))
        ).performScrollTo().assertIsSelected()

        // Close invite & settings, then test "Keep on this phone" dismiss
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNodeWithTag("close_household_settings_button").performClick()
        composeRule.onNodeWithTag("admin_keep_on_this_phone_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Keep on this phone", substring = true)
            .performClick()
        assertTrue(dismissed)

        // Explicit "View as Maya" action lives on Family tab
        composeRule.onNodeWithTag("parent_tab_family").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_view_as_child_button")
            .assertIsDisplayed()
            .assertTextContains("View as Maya", substring = true)
            .performClick()
        assertEquals("c_maya", viewedChild?.id)
    }

    @Test
    fun linkChildDeviceDialog_hasScanQrPrimaryButton_andPopulatesScannedToken() {
        var joinedToken: String? = null
        val sampleToken = "TIDY_TEST_TOKEN_ABCDEF123456"

        composeRule.setContent {
            TidyPayTheme {
                LinkChildDeviceDialog(
                    cloudSession = CloudSessionState(
                        isSignedIn = true,
                        syncStatus = CloudSyncStatus.LOCAL_ONLY
                    ),
                    onGoogleSignInSuccess = {},
                    onGoogleSignInError = {},
                    onJoinWithCode = { joinedToken = it },
                    onOpenOfflineNearbySync = {},
                    onDismiss = {},
                    onScanQrCode = { onScanned, _ ->
                        onScanned("tidypay://join/$sampleToken")
                    }
                )
            }
        }

        // Confirm button disabled before scan/input
        composeRule.onNodeWithTag("child_link_confirm_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("child_link_scan_qr_button")
            .assertIsDisplayed()
            .assertTextContains("Scan QR Code", substring = true)
            .performClick()

        composeRule.onNodeWithTag("child_link_scan_feedback").assertIsDisplayed()
        composeRule.onNodeWithTag("child_link_code_input").assertTextContains(sampleToken, substring = true)
        composeRule.onNodeWithTag("child_link_confirm_button").assertIsEnabled().performClick()

        assertEquals(sampleToken, joinedToken)
    }

    @Test
    fun cloudSyncCard_distinguishesFreshEnableCloudSyncFromLocalHistoryMigration() {
        var migrateFresh = false

        composeRule.setContent {
            TidyPayTheme {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    CloudSyncSettingsCard(
                        cloudSession = CloudSessionState(
                            isSignedIn = true,
                            email = "parent@example.com",
                            householdId = "",
                            syncStatus = CloudSyncStatus.LOCAL_ONLY
                        ),
                        children = listOf(sampleChild()),
                        familyName = "Patel",
                        onGoogleSignInSuccess = {},
                        onGoogleSignInError = {},
                        onMigrateLocalToCloud = { migrateFresh = true },
                        onSyncNow = {},
                        onCreateInvite = { _, _, _ -> },
                        onRevokeInvite = {},
                        onJoinWithCode = {},
                        onSignOut = {},
                        hasLocalHistoryToMigrate = false
                    )
                }
            }
        }

        composeRule.onNodeWithTag("cloud_migrate_household_button")
            .assertIsDisplayed()
            .assertTextContains("Enable Cloud Sync", substring = false)
            .performClick()
        assertTrue(migrateFresh)
        composeRule.onAllNodesWithText("Create & Migrate Household", substring = false).assertCountEquals(0)
    }

    @Test
    fun cloudSyncCard_usesCreateAndMigrateWhenLocalHistoryExists() {
        composeRule.setContent {
            TidyPayTheme {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    CloudSyncSettingsCard(
                        cloudSession = CloudSessionState(
                            isSignedIn = true,
                            email = "parent@example.com",
                            householdId = "",
                            syncStatus = CloudSyncStatus.LOCAL_ONLY
                        ),
                        children = listOf(sampleChild()),
                        familyName = "Patel",
                        onGoogleSignInSuccess = {},
                        onGoogleSignInError = {},
                        onMigrateLocalToCloud = {},
                        onSyncNow = {},
                        onCreateInvite = { _, _, _ -> },
                        onRevokeInvite = {},
                        onJoinWithCode = {},
                        onSignOut = {},
                        hasLocalHistoryToMigrate = true
                    )
                }
            }
        }

        composeRule.onNodeWithTag("cloud_migrate_household_button")
            .assertIsDisplayed()
            .assertTextContains("Create & Migrate Household", substring = false)
    }

    @Test
    fun householdSettingsSheet_doesNotDismissOnDownwardScroll_andClosesOnExplicitCloseButton() {
        var dismissCount = 0
        val data = sampleDashboard()

        composeRule.setContent {
            TidyPayTheme {
                HouseholdSettingsSheet(
                    data = data,
                    deviceOwnerChildId = "",
                    proofStorageBytes = 0L,
                    driveBackupBusy = false,
                    nearbyState = NearbyUiState(),
                    onDismiss = { dismissCount++ },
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
                    onExitParentMode = {},
                    onResetAllFamilyData = {}
                )
            }
        }

        // Swiping down inside the scrollable settings list must NOT dismiss the sheet
        composeRule.onNodeWithTag("household_settings_list").performTouchInput { swipeDown() }
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithTag("household_settings_sheet").assertIsDisplayed()

        // Explicit close button closes cleanly
        composeRule.onNodeWithTag("close_household_settings_button").performClick()
        assertEquals(1, dismissCount)
    }

    @Test
    fun tutorialDismissalFlags_areScopedPerScreen_skipHomeDoesNotSuppressAdminOrPairing() {
        assertFalse(TidyPayAppearancePreferences.isHomeTutorialDismissed(context))
        assertFalse(TidyPayAppearancePreferences.isAdminHqTutorialDismissed(context))
        assertFalse(TidyPayAppearancePreferences.isPairingCardDismissed(context))

        // Skipping Home tutorial must leave Admin HQ tour & pairing next-step card visible
        TidyPayAppearancePreferences.setHomeTutorialDismissed(context, true)
        assertTrue(TidyPayAppearancePreferences.isHomeTutorialDismissed(context))
        assertFalse(TidyPayAppearancePreferences.isAdminHqTutorialDismissed(context))
        assertFalse(TidyPayAppearancePreferences.isPairingCardDismissed(context))

        // Dismissing Admin HQ tour must leave pairing card untouched
        TidyPayAppearancePreferences.setAdminHqTutorialDismissed(context, true)
        assertTrue(TidyPayAppearancePreferences.isAdminHqTutorialDismissed(context))
        assertFalse(TidyPayAppearancePreferences.isPairingCardDismissed(context))

        // Replaying Home tour does not re-enable dismissed Admin HQ tour
        TidyPayAppearancePreferences.setHomeTutorialDismissed(context, false)
        assertFalse(TidyPayAppearancePreferences.isHomeTutorialDismissed(context))
        assertTrue(TidyPayAppearancePreferences.isAdminHqTutorialDismissed(context))
    }
}
