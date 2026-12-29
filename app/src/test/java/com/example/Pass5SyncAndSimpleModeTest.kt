package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BehaviorPreset
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.DailyStandard
import com.example.data.DeviceRole
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.NearbySyncEnvelope
import com.example.data.NearbySyncProtocol
import com.example.data.OnboardingChildDraft
import com.example.data.PayoutSchedule
import com.example.data.PinSecurityManager
import com.example.data.RolloverCalculator
import com.example.data.StandardPeriod
import com.example.data.SyncEntityType
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.TransactionType
import com.example.data.VaultSnapshotSerializer
import com.example.data.dailyStandardsEarnTxId
import com.example.data.toDomain
import com.example.data.toEntity
import com.example.ui.TidyPayDashboardData
import com.example.ui.screens.ParentModeScreen
import com.example.ui.screens.ParentSecuritySettingsCard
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
class Pass5SyncAndSimpleModeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var parentDb: TidyPayDatabase
    private lateinit var childDb: TidyPayDatabase
    private lateinit var parentRepo: TidyPayRepository
    private lateinit var childRepo: TidyPayRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        parentDb = Room.inMemoryDatabaseBuilder(context, TidyPayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        childDb = Room.inMemoryDatabaseBuilder(context, TidyPayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        parentRepo = TidyPayRepository(context, parentDb)
        childRepo = TidyPayRepository(context, childDb)
    }

    @After
    fun tearDown() {
        parentDb.close()
        childDb.close()
    }

    /**
     * Simulates the real two-phase wire-encoded Nearby Connections message exchange:
     *   1) Child encodes its VaultSnapshot into NearbySyncEnvelope.SyncSnapshot bytes -> wire -> Parent decodes & merges.
     *   2) Parent creates child-scoped redacted VaultSnapshot, encodes into bytes -> wire -> Child decodes & merges.
     */
    private suspend fun exchangeWireSync(
        linkedChildId: String,
        pairingToken: String = "pair_token_pass5",
        parentName: String = "Parent Hub",
        childDeviceName: String = "Leo's Phone"
    ) {
        val childSnapshot = childRepo.createVaultSnapshot().getOrThrow()
        val childWireBytes = NearbySyncProtocol.encode(
            NearbySyncEnvelope.SyncSnapshot(
                pairingToken = pairingToken,
                senderRole = DeviceRole.LINKED_CHILD,
                senderName = childDeviceName,
                snapshotJson = VaultSnapshotSerializer.toJson(childSnapshot)
            )
        )
        val decodedAtParent = NearbySyncProtocol.decode(childWireBytes).getOrThrow() as NearbySyncEnvelope.SyncSnapshot
        assertEquals(pairingToken, decodedAtParent.pairingToken)
        assertEquals(DeviceRole.LINKED_CHILD, decodedAtParent.senderRole)
        val parsedChildSnapshot = VaultSnapshotSerializer.fromJson(decodedAtParent.snapshotJson).getOrThrow()
        parentRepo.mergePeerSyncSnapshot(
            incoming = parsedChildSnapshot,
            asChildDevice = false,
            parentDeviceName = parentName,
            pairingToken = pairingToken
        ).getOrThrow()

        val parentFullSnapshot = parentRepo.createVaultSnapshot().getOrThrow()
        val redactedForChild = VaultSnapshotSerializer.redactForChildDevice(parentFullSnapshot, linkedChildId)
        val parentWireBytes = NearbySyncProtocol.encode(
            NearbySyncEnvelope.SyncSnapshot(
                pairingToken = pairingToken,
                senderRole = DeviceRole.PARENT_HUB,
                senderName = parentName,
                snapshotJson = VaultSnapshotSerializer.toJson(redactedForChild)
            )
        )
        val decodedAtChild = NearbySyncProtocol.decode(parentWireBytes).getOrThrow() as NearbySyncEnvelope.SyncSnapshot
        assertEquals(pairingToken, decodedAtChild.pairingToken)
        assertEquals(DeviceRole.PARENT_HUB, decodedAtChild.senderRole)
        val parsedParentSnapshot = VaultSnapshotSerializer.fromJson(decodedAtChild.snapshotJson).getOrThrow()
        childRepo.mergePeerSyncSnapshot(
            incoming = parsedParentSnapshot,
            asChildDevice = true,
            parentDeviceName = parentName,
            pairingToken = pairingToken
        ).getOrThrow()
    }

    private suspend fun seedPairedHousehold(
        weeklyBudgetPence: Long = 2000L,
        initialWeeklyEarnedPence: Long = 0L,
        initialBalancePence: Long = 0L,
        standardRewardPence: Long = 250L,
        allowanceEnabled: Boolean = false,
        weeklyAllowancePence: Long = 0L
    ): Pair<ChildProfile, DailyStandard> {
        val now = System.currentTimeMillis() - 60_000L
        val pinHash = PinSecurityManager.hashSecret("4829")
        val recHash = PinSecurityManager.hashSecret("ABCD1234")
        val settings = FamilySettings(
            id = "primary",
            familyName = "The Taylors",
            parentPin = "",
            pinHash = pinHash.hashBase64,
            pinSalt = pinHash.saltBase64,
            recoveryCodeHash = recHash.hashBase64,
            recoveryCodeSalt = recHash.saltBase64,
            weeklyBudgetPence = weeklyBudgetPence,
            pointsPerPound = 100L,
            allowanceEnabled = allowanceEnabled,
            weeklyAllowancePence = weeklyAllowancePence,
            allowanceRequiresStandards = false,
            autoPaydayEnabled = allowanceEnabled,
            autoPaydayDayOfWeek = 6,
            autoPaydayHour = 9,
            onboarded = true,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        val leo = ChildProfile(
            id = "child_leo",
            name = "Leo",
            initial = "L",
            avatarColorHex = "#1A46A0",
            balancePence = initialBalancePence,
            weeklyEarnedPence = initialWeeklyEarnedPence,
            ageMode = ChildAgeMode.EARNER.name,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        val sibling = ChildProfile(
            id = "child_mia",
            name = "Mia",
            initial = "M",
            avatarColorHex = "#10B981",
            balancePence = 999L,
            ageMode = ChildAgeMode.TEEN.name,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        val std = DailyStandard(
            id = "std_leo_morning",
            childId = leo.id,
            title = "Make bed",
            period = StandardPeriod.MORNING.name,
            rewardPence = standardRewardPence,
            sortOrder = 0L,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        parentDb.dao().upsertSettings(settings.toEntity())
        parentDb.dao().upsertChildren(listOf(leo.toEntity(), sibling.toEntity()))
        parentDb.dao().upsertStandard(std.toEntity())

        // Simulate initial PairHandshake + child-scoped initial pull over the wire
        val handshakeBytes = NearbySyncProtocol.encode(
            NearbySyncEnvelope.PairHandshake(
                peerId = "peer_leo_1",
                deviceName = "Leo's Phone",
                pairingToken = "pair_token_pass5",
                childId = leo.id,
                childName = leo.name,
                senderRole = DeviceRole.PARENT_HUB
            )
        )
        val handshake = NearbySyncProtocol.decode(handshakeBytes).getOrThrow() as NearbySyncEnvelope.PairHandshake
        assertEquals(leo.id, handshake.childId)

        val initialParentSnap = VaultSnapshotSerializer.redactForChildDevice(
            parentRepo.createVaultSnapshot().getOrThrow(),
            leo.id
        )
        childRepo.mergePeerSyncSnapshot(
            incoming = initialParentSnap,
            asChildDevice = true,
            parentDeviceName = "Parent Hub",
            pairingToken = handshake.pairingToken
        ).getOrThrow()

        // Confirm child-scoped privacy on initial sync (no sibling, no PIN hashes)
        assertEquals(listOf(leo.id), childDb.dao().getAllChildren().map { it.id })
        assertEquals("", childDb.dao().getSettings()?.pinHash.orEmpty())
        assertEquals("", childDb.dao().getSettings()?.recoveryCodeHash.orEmpty())

        return leo to std
    }

    @Test
    fun twoDeviceProtocolExchange_preventsDailyStandardsDoublePayment() = runBlocking {
        val (leo, std) = seedPairedHousehold(weeklyBudgetPence = 2000L, standardRewardPence = 250L)
        val todayIso = RolloverCalculator.formatIsoDateKey(System.currentTimeMillis())

        // Both Parent Hub and Linked Child complete the exact same day's Daily Standards while offline
        val parentSettings = parentDb.dao().getSettings()!!.toDomain()
        val childSettings = childDb.dao().getSettings()!!.toDomain()
        parentRepo.completeAllTodayStandards(leo, listOf(std), "M", parentSettings).getOrThrow()
        childRepo.completeAllTodayStandards(leo, listOf(std), "M", childSettings).getOrThrow()

        // Both generated the exact same deterministic daily transaction ID
        val expectedId = dailyStandardsEarnTxId(leo.id, todayIso)
        assertEquals(expectedId, parentDb.dao().getAllTransactions().single { it.type == TransactionType.EARN_STANDARD.name }.id)
        assertEquals(expectedId, childDb.dao().getAllTransactions().single { it.type == TransactionType.EARN_STANDARD.name }.id)

        // Now exchange full wire-encoded Nearby protocol messages (Child -> Parent -> Child)
        exchangeWireSync(linkedChildId = leo.id)

        val parentLeo = parentDb.dao().getChildById(leo.id)!!.toDomain()
        val childLeo = childDb.dao().getChildById(leo.id)!!.toDomain()
        val parentStdTxs = parentDb.dao().getAllTransactions().filter { it.type == TransactionType.EARN_STANDARD.name }
        val childStdTxs = childDb.dao().getAllTransactions().filter { it.type == TransactionType.EARN_STANDARD.name }

        assertEquals("Parent must credit Daily Standards only once per day", 250L, parentLeo.balancePence)
        assertEquals("Child must receive single authoritative payment", 250L, childLeo.balancePence)
        assertEquals(1, parentStdTxs.size)
        assertEquals(1, childStdTxs.size)
        assertEquals(expectedId, parentStdTxs.single().id)
    }

    @Test
    fun twoDeviceProtocolExchange_reEnforcesWeeklyCapOnSyncedDailyStandards() = runBlocking {
        // Weekly cap = £5.00 (500p). Child starts with £0, then parent awards £4.00 (400p) while child is offline
        val (leo, std) = seedPairedHousehold(
            weeklyBudgetPence = 500L,
            initialWeeklyEarnedPence = 0L,
            initialBalancePence = 0L,
            standardRewardPence = 300L
        )
        // Parent hub already recorded 400p earned this week (e.g. from an approved chore)
        val parentBefore = parentDb.dao().getChildById(leo.id)!!.toDomain()
        parentDb.dao().upsertChild(
            parentBefore.copy(
                balancePence = 400L,
                weeklyEarnedPence = 400L,
                updatedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )

        // Meanwhile, offline Child device completes Daily Standards worth 300p (thinks it has 300p room left)
        val childSettings = childDb.dao().getSettings()!!.toDomain()
        val childLeoBefore = childDb.dao().getChildById(leo.id)!!.toDomain()
        childRepo.completeAllTodayStandards(childLeoBefore, listOf(std), "M", childSettings).getOrThrow()

        // Exchange real wire-encoded Nearby protocol messages
        exchangeWireSync(linkedChildId = leo.id)

        val parentLeo = parentDb.dao().getChildById(leo.id)!!.toDomain()
        val childLeo = childDb.dao().getChildById(leo.id)!!.toDomain()
        val reconciledStdTx = parentDb.dao().getAllTransactions().single { it.type == TransactionType.EARN_STANDARD.name }

        // Only 100p room remained under the 500p weekly cap -> total balance = 400 + 100 = 500p
        assertEquals("Parent must enforce weekly budget cap on synced EARN_STANDARD", 500L, parentLeo.balancePence)
        assertEquals(500L, parentLeo.weeklyEarnedPence)
        assertEquals("Child must converge to capped balance after reply", 500L, childLeo.balancePence)
        assertEquals(100L, reconciledStdTx.amountPence)
        assertTrue(reconciledStdTx.title.contains("Weekly cap", ignoreCase = true))
    }

    @Test
    fun twoDeviceProtocolExchange_undoneAutoPaydayStaysDeletedAcrossSync() = runBlocking {
        val (leo, _) = seedPairedHousehold(
            weeklyBudgetPence = 2000L,
            initialBalancePence = 100L,
            allowanceEnabled = true,
            weeklyAllowancePence = 500L
        )

        // 1) Parent executes scheduled Auto-Payday (credits 500p to Leo)
        val runOutcome = parentRepo.runScheduledAutoPaydayIfDue(
            nowMs = System.currentTimeMillis(),
            forceRun = true
        ).getOrThrow()
        assertTrue(runOutcome.executed)
        val paydayTxIds = runOutcome.batch?.paidChildren
            ?.firstOrNull { it.childId == leo.id }
            ?.transactionIds.orEmpty()
        assertTrue("Auto-Payday should create at least one ledger tx", paydayTxIds.isNotEmpty())

        // 2) Sync to Child via wire protocol -> Child now holds the Auto-Payday tx and 600p balance
        exchangeWireSync(linkedChildId = leo.id)
        assertEquals(600L, childDb.dao().getChildById(leo.id)!!.balancePence)
        assertTrue(childDb.dao().getAllTransactions().any { it.id in paydayTxIds })

        // 3) Parent taps Undo on the Auto-Payday batch -> emits reversal tx, keeps period closed, zero tx tombstones
        val undone = parentRepo.undoLastAutoPaydayBatch().getOrThrow()
        assertNotNull(undone)
        assertTrue(undone!!.undone)
        assertEquals(100L, parentDb.dao().getChildById(leo.id)!!.balancePence)
        val parentTxsAfterUndo = parentDb.dao().getAllTransactions()
        assertTrue(parentTxsAfterUndo.any { it.id in paydayTxIds })
        assertTrue(
            "Undoing Auto-Payday must emit a reversal ledger entry",
            parentTxsAfterUndo.any { it.id.startsWith("tx_payday_undo_") }
        )
        assertEquals(0L, parentTxsAfterUndo.sumOf { it.amountPence })
        val txTombstones = parentDb.dao().getAllTombstones().filter { it.entityType == SyncEntityType.TRANSACTION }
        assertTrue("Reversal-based undo must not rely on TRANSACTION tombstones", txTombstones.isEmpty())

        // 4) Sync again over the wire: Child still had only the original payday tx before sync
        exchangeWireSync(linkedChildId = leo.id)

        // 5) Reversal entry propagates to Child and balances remain reverted on both Parent and Child
        val parentSyncedTxs = parentDb.dao().getAllTransactions()
        val childSyncedTxs = childDb.dao().getAllTransactions()
        assertEquals(0L, parentSyncedTxs.sumOf { it.amountPence })
        assertEquals(0L, childSyncedTxs.sumOf { it.amountPence })
        assertTrue(
            "Reversal ledger entry must sync cleanly to Linked Child device",
            childSyncedTxs.any { it.id.startsWith("tx_payday_undo_") }
        )
        assertEquals(100L, parentDb.dao().getChildById(leo.id)!!.balancePence)
        assertEquals(100L, childDb.dao().getChildById(leo.id)!!.balancePence)
    }

    @Test
    fun newFamilyOnboarding_defaultsSimpleModeOff_andRoundTripsInVaultSnapshot() = runBlocking {
        parentRepo.completeOnboarding(
            familyName = "The Evans Family",
            parentPin = "2468",
            currencySymbol = "£",
            payoutSchedule = PayoutSchedule.WEEKLY_FRIDAY,
            weeklyBudgetPence = 1500L,
            standardsUnlockDays = 5L,
            pointsPerPound = 100L,
            childrenDrafts = listOf(OnboardingChildDraft(name = "Sam", avatarColorHex = "#1A46A0")),
            selectedStarterStandards = emptyList()
        ).getOrThrow()

        val settings = parentDb.dao().getSettings()!!.toDomain()
        assertFalse("New households should default simpleModeEnabled to false", settings.simpleModeEnabled)

        val snap = parentRepo.createVaultSnapshot().getOrThrow()
        val legacySnap = snap.copy(settings = snap.settings.copy(simpleModeEnabled = true))
        val roundTripped = VaultSnapshotSerializer.fromJson(VaultSnapshotSerializer.toJson(legacySnap)).getOrThrow()
        assertTrue(roundTripped.settings.simpleModeEnabled)

        val defaultRoundTripped = VaultSnapshotSerializer.fromJson(VaultSnapshotSerializer.toJson(snap)).getOrThrow()
        assertFalse(defaultRoundTripped.settings.simpleModeEnabled)
    }

    @Test
    fun parentMode_alwaysShowsAllTools_evenWithLegacySimpleModeFlag() {
        val child = ChildProfile(
            id = "child_sam",
            name = "Sam",
            initial = "S",
            avatarColorHex = "#1A46A0",
            balancePence = 450L
        )
        val proofStore = LocalProofStore(context)

        composeTestRule.setContent {
            val dashboard = TidyPayDashboardData(
                settings = FamilySettings(
                    id = "primary",
                    familyName = "The Evans Family",
                    simpleModeEnabled = true,
                    onboarded = true
                ),
                children = listOf(child),
                activeChild = child,
                chores = emptyList(),
                standards = emptyList(),
                rewards = emptyList(),
                transactions = emptyList(),
                behaviorPresets = listOf(
                    BehaviorPreset(id = "bp_1", label = "Kindness", amountPence = 50L, positive = true)
                ),
                spotChecks = emptyList(),
                issues = emptyList(),
                notices = emptyList(),
                todayDayCode = "M",
                todayIsoDate = "2026-06-15",
                isPaydayDay = false,
                currentLocalMinuteOfDay = 9 * 60
            )
            TidyPayTheme {
                ParentModeScreen(
                    data = dashboard,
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

        // Even if a legacy household record has simpleModeEnabled = true, Simple Mode UI is gone
        composeTestRule.onNodeWithTag("admin_simple_mode_banner").assertDoesNotExist()
        composeTestRule.onNodeWithTag("admin_hq_scroll_list")
            .performScrollToNode(hasTestTag("parent_quick_behaviour_card"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parent_quick_behaviour_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("admin_more_actions_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_actions_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_toggle_simple_mode_menu").assertDoesNotExist()
        composeTestRule.onNodeWithTag("admin_log_issue_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_spot_check_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun parentSecuritySettingsCard_showsSharedTabletWarningWhenBiometricEnabled() {
        composeTestRule.setContent {
            TidyPayTheme {
                ParentSecuritySettingsCard(
                    settings = FamilySettings(
                        id = "primary",
                        familyName = "The Taylors",
                        biometricUnlockEnabled = true,
                        onboarded = true
                    ),
                    onToggleBiometric = {},
                    onOpenChangePin = {},
                    onRegenerateRecoveryCode = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("parent_security_collapse_header").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("biometric_shared_tablet_warning").assertIsDisplayed()
    }
}
