package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.data.FamilySettings
import com.example.data.cloud.CloudSessionState
import com.example.data.cloud.CloudSyncStatus
import com.example.ui.screens.CloudSyncSettingsCard
import com.example.ui.screens.DataAndPrivacyCard
import com.example.ui.screens.LinkChildDeviceDialog
import com.example.ui.theme.TidyPayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudSyncUiPolishTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun cloudSyncSettingsCard_usesCloudSyncBranding_withoutRawFirebaseLabels() {
        composeTestRule.setContent {
            TidyPayTheme {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    CloudSyncSettingsCard(
                        cloudSession = CloudSessionState(
                            isSignedIn = false,
                            syncStatus = CloudSyncStatus.LOCAL_ONLY
                        ),
                        children = emptyList(),
                        familyName = "The Taylors",
                        onGoogleSignInSuccess = {},
                        onGoogleSignInError = {},
                        onMigrateLocalToCloud = {},
                        onSyncNow = {},
                        onCreateInvite = { _, _, _ -> },
                        onRevokeInvite = {},
                        onJoinWithCode = {},
                        onSignOut = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Cloud Sync", substring = false).assertIsDisplayed()
        composeTestRule.onNodeWithTag("cloud_google_sign_in_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sign in with Google", substring = true).assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Firebase", substring = true, ignoreCase = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Firestore", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test
    fun cloudSyncSettingsCard_stacksButtonsCleanly_onNarrowScreenWhenSignedIn() {
        composeTestRule.setContent {
            TidyPayTheme {
                Box(
                    modifier = Modifier
                        .width(300.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    CloudSyncSettingsCard(
                        cloudSession = CloudSessionState(
                            isSignedIn = true,
                            email = "parent@example.com",
                            householdId = "",
                            syncStatus = CloudSyncStatus.LOCAL_ONLY
                        ),
                        children = emptyList(),
                        familyName = "The Taylors",
                        onGoogleSignInSuccess = {},
                        onGoogleSignInError = {},
                        onMigrateLocalToCloud = {},
                        onSyncNow = {},
                        onCreateInvite = { _, _, _ -> },
                        onRevokeInvite = {},
                        onJoinWithCode = {},
                        onSignOut = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val migrateNode = composeTestRule.onNodeWithTag("cloud_migrate_household_button")
        val joinNode = composeTestRule.onNodeWithTag("cloud_join_household_button")
        val signOutNode = composeTestRule.onNodeWithTag("cloud_sign_out_button")

        migrateNode.assertIsDisplayed()
        joinNode.assertIsDisplayed()
        signOutNode.assertIsDisplayed()

        // On narrow (<340dp) viewports, Join with Code and Sign out must stack vertically
        val joinBounds = joinNode.fetchSemanticsNode().boundsInRoot
        val signOutBounds = signOutNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected stacked Sign out button below Join with Code button on 300dp viewport",
            signOutBounds.top >= joinBounds.bottom
        )
    }

    @Test
    fun dataAndPrivacyCard_keepsDriveBackupSeparateAndLocalFirstClear() {
        composeTestRule.setContent {
            TidyPayTheme {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DataAndPrivacyCard(
                        settings = FamilySettings(
                            id = "primary",
                            familyName = "The Taylors",
                            cloudBackupEnabled = true,
                            cloudBackupAutoSync = true,
                            onboarded = true
                        ),
                        driveBackupBusy = false,
                        cloudSyncActive = false,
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

        composeTestRule.onNodeWithText("Local-First Vault Active").assertIsDisplayed()
        composeTestRule.onNodeWithText("Google Drive Backup").assertIsDisplayed()
        composeTestRule.onNodeWithText("Automatic Backup on Changes").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("drive_backup_now_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("drive_restore_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("export_local_vault_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("import_local_vault_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Firebase", substring = true, ignoreCase = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Firestore", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test
    fun linkChildDeviceDialog_promptsSixDigitCodeFirst_andExposesNearbyFallback() {
        var openedNearbyFallback = false

        composeTestRule.setContent {
            TidyPayTheme {
                LinkChildDeviceDialog(
                    cloudSession = CloudSessionState(isSignedIn = false),
                    initialCode = "",
                    onGoogleSignInSuccess = {},
                    onGoogleSignInError = {},
                    onJoinWithCode = {},
                    onOpenOfflineNearbySync = { openedNearbyFallback = true },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("link_child_device_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("child_link_code_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("child_link_confirm_button").assertIsDisplayed().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("child_link_nearby_fallback_button").performScrollTo().assertIsDisplayed()

        // Entering a QR URI or 6 digits normalizes cleanly and enables the Sign in & Link CTA
        composeTestRule.onNodeWithTag("child_link_code_input").performScrollTo().performTextInput("tidypay://join/482910")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("child_link_confirm_button").assertIsEnabled()

        // Tapping the zero-account fallback opens Nearby Sync
        composeTestRule.onNodeWithTag("child_link_nearby_fallback_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue("Expected offline Nearby Sync fallback callback to run", openedNearbyFallback)
    }
}
