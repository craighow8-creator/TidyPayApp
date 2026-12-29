package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildProfile
import com.example.data.DeviceRole
import com.example.data.FamilySettings
import com.example.data.MissingRestoreParentPinException
import com.example.data.PinSecurityManager
import com.example.data.PinVerificationResult
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.VaultSnapshot
import com.example.data.VaultSnapshotSerializer
import com.example.data.toDomain
import com.example.data.toEntity
import com.example.ui.screens.RestoreBackupPinSetupDialog
import com.example.ui.theme.TidyPayTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupRestoreBlocker4Test {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TidyPayDatabase
    private lateinit var repository: TidyPayRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TidyPayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = TidyPayRepository(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun buildStrippedSnapshot(): VaultSnapshot {
        val raw = VaultSnapshot(
            settings = FamilySettings(
                familyName = "The Taylors",
                currencySymbol = "£",
                parentPin = "",
                pinHash = "should_be_stripped",
                pinSalt = "should_be_stripped_salt",
                recoveryCodeHash = "should_be_stripped_rec",
                recoveryCodeSalt = "should_be_stripped_rec_salt",
                biometricUnlockEnabled = false,
                onboarded = true
            ),
            children = listOf(
                ChildProfile(
                    id = "child_maya",
                    name = "Maya",
                    balancePence = 1_250L,
                    savedGoalPence = 400L
                )
            ),
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList()
        )
        return VaultSnapshotSerializer.stripSensitiveCredentials(raw)
    }

    @Test
    fun b4_restoreStrippedBackupOverExistingParent_preservesPinRecoveryBiometricAndLockout(): Unit = runBlocking {
        val pinHash = PinSecurityManager.hashSecret("4321")
        val recoveryPlain = "ABCD-2345"
        val recoveryHash = PinSecurityManager.hashSecret(PinSecurityManager.normalizeRecoveryCode(recoveryPlain))

        db.dao().upsertSettings(
            FamilySettings(
                familyName = "Local Family",
                parentPin = "",
                pinHash = pinHash.hashBase64,
                pinSalt = pinHash.saltBase64,
                recoveryCodeHash = recoveryHash.hashBase64,
                recoveryCodeSalt = recoveryHash.saltBase64,
                biometricUnlockEnabled = true,
                failedPinAttempts = 2,
                pinLockoutUntilEpochMs = 0L,
                deviceRole = DeviceRole.PARENT_HUB.name,
                onboarded = true
            ).toEntity()
        )
        db.dao().upsertChild(ChildProfile(id = "old_kid", name = "OldKid", balancePence = 100L).toEntity())

        val stripped = buildStrippedSnapshot()
        assertFalse(stripped.settings.hasHashedPin)
        assertTrue(stripped.settings.parentPin.isBlank())

        val outcome = repository.restoreVaultSnapshotWithOutcome(stripped).getOrThrow()
        assertTrue(outcome.preservedExistingCredentials)
        assertNull(outcome.generatedRecoveryCode)

        val restoredSettings = db.dao().getSettings()!!.toDomain()
        assertEquals("The Taylors", restoredSettings.familyName)
        assertTrue(restoredSettings.hasHashedPin)
        assertEquals("", restoredSettings.parentPin)
        assertEquals(pinHash.hashBase64, restoredSettings.pinHash)
        assertEquals(pinHash.saltBase64, restoredSettings.pinSalt)
        assertEquals(recoveryHash.hashBase64, restoredSettings.recoveryCodeHash)
        assertEquals(recoveryHash.saltBase64, restoredSettings.recoveryCodeSalt)
        assertTrue(restoredSettings.biometricUnlockEnabled)
        assertEquals(2, restoredSettings.failedPinAttempts)

        val restoredChildren = db.dao().getAllChildren().map { it.toDomain() }
        assertEquals(listOf("Maya"), restoredChildren.map { it.name })
        assertEquals(1_250L, restoredChildren.single().balancePence)

        // Admin HQ unlocks cleanly with the preserved parent PIN and recovery code
        assertEquals(PinVerificationResult.Success, repository.verifyParentPinAndTrackLockout("4321").getOrThrow())
        assertTrue(PinSecurityManager.verifyRecoveryCode(recoveryPlain, restoredSettings))
        assertFalse(PinSecurityManager.verifyPin("1234", restoredSettings))
    }

    @Test
    fun b4_restoreStrippedBackupOnFreshDevice_requiresNewPinBeforeCommit_andEnablesAdminUnlock(): Unit = runBlocking {
        // Fresh device has no settings row and no children
        assertNull(db.dao().getSettings())
        assertTrue(db.dao().getAllChildren().isEmpty())

        val stripped = buildStrippedSnapshot()

        // 1. Attempting restore without a replacement PIN fails BEFORE touching tables
        val missingPinRes = repository.restoreVaultSnapshotWithOutcome(stripped)
        assertTrue(missingPinRes.isFailure)
        assertTrue(missingPinRes.exceptionOrNull() is MissingRestoreParentPinException)
        assertNull(db.dao().getSettings())
        assertTrue(db.dao().getAllChildren().isEmpty())

        // 2. Attempting restore with an invalid short PIN also fails cleanly
        val shortPinRes = repository.restoreVaultSnapshotWithOutcome(stripped, replacementParentPin = "12")
        assertTrue(shortPinRes.isFailure)
        assertTrue(shortPinRes.exceptionOrNull() is MissingRestoreParentPinException)
        assertNull(db.dao().getSettings())

        // 3. Supplying a valid new 4-digit PIN + generateRecoveryCode commits atomically
        val outcome = repository.restoreVaultSnapshotWithOutcome(
            snapshot = stripped,
            replacementParentPin = "7890",
            generateRecoveryCode = true
        ).getOrThrow()

        assertFalse(outcome.preservedExistingCredentials)
        val generatedCode = outcome.generatedRecoveryCode
        assertNotNull(generatedCode)
        assertTrue(generatedCode!!.matches(Regex("[A-Z2-9]{4}-[A-Z2-9]{4}")))

        val restoredSettings = db.dao().getSettings()!!.toDomain()
        assertTrue(restoredSettings.onboarded)
        assertTrue(restoredSettings.hasHashedPin)
        assertEquals("", restoredSettings.parentPin)
        assertTrue(restoredSettings.hasRecoveryCode)
        assertFalse(restoredSettings.biometricUnlockEnabled)
        assertEquals(DeviceRole.PARENT_HUB.name, restoredSettings.deviceRole)

        // Restored family data is present and Admin HQ unlocks with the newly set PIN
        val restoredChildren = db.dao().getAllChildren().map { it.toDomain() }
        assertEquals(listOf("Maya"), restoredChildren.map { it.name })
        assertEquals(PinVerificationResult.Success, repository.verifyParentPinAndTrackLockout("7890").getOrThrow())
        assertTrue(PinSecurityManager.verifyRecoveryCode(generatedCode, restoredSettings))
    }

    @Test
    fun b4_restoreStrippedBackupOverLinkedChildDevice_stillRequiresNewParentPin(): Unit = runBlocking {
        db.dao().upsertSettings(
            FamilySettings(
                familyName = "Child Device",
                parentPin = "",
                pinHash = "",
                pinSalt = "",
                deviceRole = DeviceRole.LINKED_CHILD.name,
                onboarded = true
            ).toEntity()
        )

        val stripped = buildStrippedSnapshot()
        val res = repository.restoreVaultSnapshotWithOutcome(stripped)
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull() is MissingRestoreParentPinException)
        // Existing child settings untouched until a parent PIN is explicitly created
        assertEquals("Child Device", db.dao().getSettings()?.familyName)
    }

    @Test
    fun b4_restoreBackupPinSetupDialog_validatesPinAndSubmitsMatchingPin() {
        var submittedPin: String? = null
        var cancelledCount = 0

        composeTestRule.setContent {
            TidyPayTheme {
                RestoreBackupPinSetupDialog(
                    familyName = "The Taylors",
                    onConfirmPinAndRestore = { submittedPin = it },
                    onCancel = { cancelledCount++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Short PIN rejected with inline error
        composeTestRule.onNodeWithTag("restore_pin_input").performTextInput("12")
        composeTestRule.onNodeWithTag("restore_pin_confirm_button").performClick()
        composeTestRule.waitForIdle()
        assertNull(submittedPin)
        composeTestRule.onNodeWithTag("restore_pin_error").assertIsDisplayed()

        // Mismatched confirmation rejected
        composeTestRule.onNodeWithTag("restore_pin_input").performTextClearance()
        composeTestRule.onNodeWithTag("restore_pin_input").performTextInput("5678")
        composeTestRule.onNodeWithTag("restore_pin_confirm_input").performTextInput("5679")
        composeTestRule.onNodeWithTag("restore_pin_confirm_button").performClick()
        composeTestRule.waitForIdle()
        assertNull(submittedPin)
        composeTestRule.onNodeWithTag("restore_pin_error").assertIsDisplayed()

        // Matching PIN submits cleanly
        composeTestRule.onNodeWithTag("restore_pin_confirm_input").performTextClearance()
        composeTestRule.onNodeWithTag("restore_pin_confirm_input").performTextInput("5678")
        composeTestRule.onNodeWithTag("restore_pin_confirm_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("5678", submittedPin)

        // Cancel button invokes cancel callback
        composeTestRule.onNodeWithTag("restore_pin_cancel_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, cancelledCount)
    }
}
