package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildProfile
import com.example.data.DeviceRole
import com.example.data.FamilySettings
import com.example.data.NearbySessionMode
import com.example.data.NearbySyncEnvelope
import com.example.data.PairedDevice
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.VaultSnapshot
import com.example.data.VaultSnapshotSerializer
import com.example.data.WalletTransaction
import com.example.data.cloud.CloudInvite
import com.example.data.cloud.CloudSessionState
import com.example.data.cloud.CloudSyncStatus
import com.example.data.cloud.ResetHouseholdUiState
import com.example.data.cloud.formatCloudJoinMessage
import com.example.data.cloud.mapFriendlyCloudSyncError
import com.example.data.cloud.requiresSignInBeforeCloudReset
import com.example.data.cloud.shouldReuseActiveListeners
import com.example.data.toEntity
import com.example.data.validateIncomingSyncEnvelope
import com.example.ui.screens.DangerZoneCard
import com.example.ui.theme.TidyPayTheme
import com.example.widget.TidyPayWidgetSnapshot
import com.example.widget.TidyPayWidgetStore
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
class FinalPolishAuditTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TidyPayDatabase
    private lateinit var repository: TidyPayRepository

    @Before
    fun setUp() {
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

    @Test
    fun updateRedemptionStatus_doubleRefund_onlyCreditsOnce() = runBlocking {
        val child = ChildProfile(
            id = "child-1",
            name = "Maya",
            balancePence = 500L,
            pointsBalance = 10L
        )
        val pendingTx = WalletTransaction(
            id = "tx-redeem-1",
            childId = child.id,
            childName = child.name,
            title = "Movie Night",
            type = TransactionType.REDEEM_REWARD.name,
            amountPence = -200L,
            pointsDelta = -5L,
            status = TransactionStatus.PENDING_FULFILLMENT.name
        )
        db.dao().upsertSettings(FamilySettings(onboarded = true).toEntity())
        db.dao().upsertChild(child.toEntity())
        db.dao().upsertTransaction(pendingTx.toEntity())

        val firstRefund = repository.updateRedemptionStatus(pendingTx, child, fulfill = false)
        assertTrue(firstRefund.isSuccess)
        // Simulate stale UI passing the original PENDING_FULFILLMENT tx object on a second rapid tap
        val secondRefund = repository.updateRedemptionStatus(pendingTx, child, fulfill = false)
        assertTrue(secondRefund.isSuccess)

        val updatedChild = db.dao().getChildById(child.id)!!
        assertEquals(700L, updatedChild.balancePence)
        assertEquals(15L, updatedChild.pointsBalance)

        val ledger = db.dao().getEntireLedger()
        assertEquals("Double-tap refund must not create duplicate ledger entries", 1, ledger.size)
        assertEquals(TransactionStatus.REFUNDED.name, db.dao().getTransactionById(pendingTx.id)?.status)
    }

    @Test
    fun formatCloudJoinMessage_coversNamedChildUnnamedChildAndParent() {
        val namedChild = CloudInvite(
            code = "123456",
            householdId = "hh-1",
            householdName = "Smiths",
            role = "child",
            linkedChildId = "child-1",
            linkedChildName = "Leo"
        )
        val unnamedChild = namedChild.copy(linkedChildName = "")
        val parentInvite = namedChild.copy(role = "parent", linkedChildId = "", linkedChildName = "")

        assertEquals("Joined household as Leo.", formatCloudJoinMessage(namedChild))
        assertEquals("Joined household as a linked child device.", formatCloudJoinMessage(unnamedChild))
        assertEquals("Joined household as Parent.", formatCloudJoinMessage(parentInvite))
    }

    @Test
    fun mapFriendlyCloudSyncError_hidesRawFirebaseAndFirestoreJargon() {
        val msg = mapFriendlyCloudSyncError(
            IllegalStateException("PERMISSION_DENIED: Missing or insufficient permissions in Firestore"),
            fallback = "Fallback message."
        )
        assertFalse(msg.contains("Firestore", ignoreCase = true))
        assertFalse(msg.contains("Firebase", ignoreCase = true))
        assertTrue(msg.contains("Cloud Sync"))
    }

    @Test
    fun validateIncomingSyncEnvelope_enforcesLocalRoleAndPairingToken() {
        val parentSpoofEnvelope = NearbySyncEnvelope.SyncSnapshot(
            pairingToken = "token-abc",
            senderRole = DeviceRole.PARENT_HUB,
            senderName = "Spoofed Child",
            snapshotJson = "{}"
        )
        val spoofResult = validateIncomingSyncEnvelope(
            localMode = NearbySessionMode.PARENT_ADVERTISING,
            persistedDeviceRole = DeviceRole.PARENT_HUB,
            activePairingToken = "token-abc",
            knownPairedTokens = setOf("token-abc"),
            envelope = parentSpoofEnvelope
        )
        assertFalse("Parent Hub must reject a snapshot claiming PARENT_HUB role", spoofResult.accepted)

        val badTokenChildEnvelope = NearbySyncEnvelope.SyncSnapshot(
            pairingToken = "wrong-token",
            senderRole = DeviceRole.LINKED_CHILD,
            senderName = "Leo's Phone",
            snapshotJson = "{}"
        )
        val badTokenResult = validateIncomingSyncEnvelope(
            localMode = NearbySessionMode.PARENT_ADVERTISING,
            persistedDeviceRole = DeviceRole.PARENT_HUB,
            activePairingToken = "token-abc",
            knownPairedTokens = setOf("token-abc"),
            envelope = badTokenChildEnvelope
        )
        assertFalse("Parent Hub must reject unrecognized pairing tokens", badTokenResult.accepted)

        val validChildEnvelope = badTokenChildEnvelope.copy(pairingToken = "token-abc")
        val validParentMerge = validateIncomingSyncEnvelope(
            localMode = NearbySessionMode.PARENT_ADVERTISING,
            persistedDeviceRole = DeviceRole.PARENT_HUB,
            activePairingToken = "token-abc",
            knownPairedTokens = emptySet(),
            envelope = validChildEnvelope
        )
        assertTrue(validParentMerge.accepted)
        assertFalse("Parent Hub must merge as parent, not asChildDevice", validParentMerge.applyAsChildDevice)

        val validChildReceive = validateIncomingSyncEnvelope(
            localMode = NearbySessionMode.CHILD_DISCOVERING,
            persistedDeviceRole = DeviceRole.LINKED_CHILD,
            activePairingToken = "token-abc",
            knownPairedTokens = emptySet(),
            persistedParentToken = "token-abc",
            envelope = parentSpoofEnvelope
        )
        assertTrue(validChildReceive.accepted)
        assertTrue("Child device must apply Parent Hub snapshot as child device", validChildReceive.applyAsChildDevice)
    }

    @Test
    fun dangerZoneDriveToggle_hasSingleMergedSwitchSemantics_andHidesResetForChildRole() {
        composeTestRule.setContent {
            TidyPayTheme {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DangerZoneCard(
                        cloudSession = CloudSessionState(
                            isSignedIn = true,
                            uid = "owner-1",
                            householdId = "hh-1",
                            role = "parent",
                            isHouseholdOwner = true,
                            syncStatus = CloudSyncStatus.SYNCED
                        ),
                        driveBackupEnabled = true,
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

        val switchRoleMatcher = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)
        composeTestRule.onAllNodes(switchRoleMatcher).assertCountEquals(1)
        composeTestRule.onNodeWithTag("reset_delete_drive_switch")
            .performScrollTo()
            .assert(switchRoleMatcher)
            .assertIsOff()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reset_delete_drive_switch").assertIsOn()
    }

    @Test
    fun dangerZoneCard_childRole_neverShowsCoParentUnlinkOrResetButton() {
        composeTestRule.setContent {
            TidyPayTheme {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DangerZoneCard(
                        cloudSession = CloudSessionState(
                            isSignedIn = true,
                            uid = "child-uid-1",
                            householdId = "hh-1",
                            role = "child",
                            linkedChildId = "child-1",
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

        composeTestRule.onAllNodesWithTag("danger_zone_reset_button").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("co-parent", substring = true, ignoreCase = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Unlink & Reset", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test
    fun stripSensitiveCredentials_clearsPinHashesRecoveryAndPairingTokens() {
        val snapshot = VaultSnapshot(
            settings = FamilySettings(
                onboarded = true,
                familyName = "Smiths",
                parentPin = "4321",
                pinHash = "secret-hash",
                pinSalt = "secret-salt",
                recoveryCodeHash = "rec-hash",
                recoveryCodeSalt = "rec-salt",
                pairedParentToken = "parent-token-1"
            ),
            children = emptyList(),
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            pairedDevices = listOf(
                PairedDevice(
                    peerId = "peer-1",
                    deviceName = "Leo's Phone",
                    linkedChildId = "child-1",
                    linkedChildName = "Leo",
                    pairingToken = "peer-token-secret"
                )
            )
        )

        val stripped = VaultSnapshotSerializer.stripSensitiveCredentials(snapshot)
        assertEquals("", stripped.settings.parentPin)
        assertEquals("", stripped.settings.pinHash)
        assertEquals("", stripped.settings.pinSalt)
        assertEquals("", stripped.settings.recoveryCodeHash)
        assertEquals("", stripped.settings.recoveryCodeSalt)
        assertEquals("", stripped.settings.pairedParentToken)
        assertEquals("", stripped.pairedDevices.first().pairingToken)
        assertEquals("Smiths", stripped.settings.familyName)
    }

    @Test
    fun cloudListenerReuseAndSignedOutResetGuards_workAsExpected() {
        assertTrue(
            shouldReuseActiveListeners("hh-1", "parent", "", true, "hh-1", "parent", "")
        )
        assertFalse(
            "Role change on same household must restart listeners",
            shouldReuseActiveListeners("hh-1", "parent", "", true, "hh-1", "child", "child-1")
        )
        assertFalse(
            "Linked child change on same household must restart listeners",
            shouldReuseActiveListeners("hh-1", "child", "child-1", true, "hh-1", "child", "child-2")
        )

        assertTrue(
            "Signed-out device that was ever linked must require sign-in before reset",
            requiresSignInBeforeCloudReset(uid = null, activeOrCachedHid = "", everLinkedHid = "hh-1")
        )
        assertFalse(
            "Never-linked local device may reset while signed out",
            requiresSignInBeforeCloudReset(uid = null, activeOrCachedHid = "", everLinkedHid = "")
        )
        assertFalse(
            "Signed-in device may proceed with online cloud reset",
            requiresSignInBeforeCloudReset(uid = "owner-1", activeOrCachedHid = "hh-1", everLinkedHid = "hh-1")
        )
    }

    @Test
    fun widgetStore_clearSnapshot_wipesCachedNamesAndBalances() {
        TidyPayWidgetStore.saveSnapshot(
            context,
            TidyPayWidgetSnapshot(
                hasChildren = true,
                familyName = "Smiths",
                childId = "child-1",
                childName = "Maya",
                spendableBalanceLabel = "£12.50"
            )
        )
        assertTrue(TidyPayWidgetStore.loadSnapshot(context).hasChildren)
        assertEquals("Maya", TidyPayWidgetStore.loadSnapshot(context).childName)

        TidyPayWidgetStore.clearSnapshot(context)
        val cleared = TidyPayWidgetStore.loadSnapshot(context)
        assertFalse(cleared.hasChildren)
        assertEquals("TidyPay Family", cleared.familyName)
        assertEquals("Open TidyPay", cleared.childName)
        assertEquals("£0.00", cleared.spendableBalanceLabel)
    }
}
