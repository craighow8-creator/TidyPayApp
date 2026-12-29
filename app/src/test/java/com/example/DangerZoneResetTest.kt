package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.cloud.CloudSessionState
import com.example.data.cloud.CloudSyncStatus
import com.example.data.cloud.ResetHouseholdUiState
import com.example.ui.screens.DangerZoneCard
import com.example.ui.screens.DisconnectedChildDeviceScreen
import com.example.ui.theme.TidyPayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DangerZoneResetTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun dangerZoneCard_requiresTypingReset_andShowsCreatorCloudScopeAndBackupDefaults() {
        var resetCalled = false
        var passedDeleteDrive: Boolean? = null

        composeTestRule.setContent {
            TidyPayTheme {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DangerZoneCard(
                        cloudSession = CloudSessionState(
                            isSignedIn = true,
                            uid = "owner-1",
                            householdId = "hh-1",
                            isHouseholdOwner = true,
                            syncStatus = CloudSyncStatus.SYNCED
                        ),
                        driveBackupEnabled = true,
                        resetState = ResetHouseholdUiState.Idle,
                        onLockAdminHq = {},
                        onResetAllFamilyData = { deleteDrive, onDone ->
                            resetCalled = true
                            passedDeleteDrive = deleteDrive
                            onDone()
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("danger_zone_reset_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("danger_zone_reset_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Reset Household Everywhere?").assertIsDisplayed()
        composeTestRule.onNodeWithText(
            "The app stays installed on linked child phones until removed manually",
            substring = true
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(
            "tidypay_vault_backup.tidypay.json",
            substring = true
        ).performScrollTo().assertIsDisplayed()

        // Drive deletion must default to OFF
        composeTestRule.onNodeWithTag("reset_delete_drive_switch").performScrollTo().assertIsOff()

        // Confirm button stays disabled until RESET is typed
        composeTestRule.onNodeWithTag("confirm_reset_all_data_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("reset_confirmation_input").performScrollTo().performTextInput("NOPE")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_reset_all_data_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("reset_confirmation_input").performTextClearance()
        composeTestRule.onNodeWithTag("reset_confirmation_input").performTextInput("RESET")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_reset_all_data_button").assertIsEnabled()

        // Opt in to Drive backup deletion, then confirm
        composeTestRule.onNodeWithTag("reset_delete_drive_switch").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reset_delete_drive_switch").assertIsOn()

        composeTestRule.onNodeWithTag("confirm_reset_all_data_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue("Expected reset callback to invoke", resetCalled)
        assertEquals(true, passedDeleteDrive)
        composeTestRule.onAllNodesWithText("Firebase", substring = true, ignoreCase = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Firestore", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test
    fun dangerZoneCard_coParentScope_clarifiesUnlinkOnly() {
        composeTestRule.setContent {
            TidyPayTheme {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DangerZoneCard(
                        cloudSession = CloudSessionState(
                            isSignedIn = true,
                            uid = "coparent-2",
                            householdId = "hh-1",
                            isHouseholdOwner = false,
                            syncStatus = CloudSyncStatus.SYNCED
                        ),
                        driveBackupEnabled = false,
                        resetState = ResetHouseholdUiState.Idle,
                        onLockAdminHq = {},
                        onResetAllFamilyData = { _, _ -> }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("danger_zone_reset_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Unlink & Reset This Device?").assertIsDisplayed()
        composeTestRule.onNodeWithText(
            "creator's Cloud Sync household and other family devices stay intact",
            substring = true
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText("Unlink & Reset").assertIsDisplayed()
    }

    @Test
    fun dangerZoneCard_errorState_displaysRetryableErrorAndRetryButton() {
        composeTestRule.setContent {
            TidyPayTheme {
                var state by remember {
                    mutableStateOf<ResetHouseholdUiState>(
                        ResetHouseholdUiState.Error("Offline — could not reach Cloud Sync.")
                    )
                }
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DangerZoneCard(
                        cloudSession = CloudSessionState(
                            isSignedIn = true,
                            uid = "owner-1",
                            householdId = "hh-1",
                            isHouseholdOwner = true,
                            syncStatus = CloudSyncStatus.SYNCED
                        ),
                        driveBackupEnabled = false,
                        resetState = state,
                        onLockAdminHq = {},
                        onClearResetError = {},
                        onResetAllFamilyData = { _, _ -> }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("danger_zone_reset_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reset_error_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Offline — could not reach Cloud Sync.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reset_confirmation_input").performScrollTo().performTextInput("RESET")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Retry Reset").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun disconnectedChildDeviceScreen_showsLockedRecoveryWithoutAdminHq() {
        var openedReLink = false
        var confirmedLocalReset = false

        composeTestRule.setContent {
            TidyPayTheme {
                DisconnectedChildDeviceScreen(
                    statusMessage = "This device was disconnected because the parent reset the household.",
                    onOpenReLink = { openedReLink = true },
                    onResetLocalDevice = { confirmedLocalReset = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("disconnected_child_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Device Disconnected").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Admin HQ", substring = true, ignoreCase = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Firebase", substring = true, ignoreCase = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Firestore", substring = true, ignoreCase = true).assertCountEquals(0)

        composeTestRule.onNodeWithTag("disconnected_relink_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue("Expected Re-Link action to run", openedReLink)

        composeTestRule.onNodeWithTag("disconnected_reset_local_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("disconnected_reset_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_disconnected_reset_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Expected local reset confirmation to run", confirmedLocalReset)
    }
}
