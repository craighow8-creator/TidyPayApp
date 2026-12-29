package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.ChoreCategory
import com.example.data.ChoreJob
import com.example.data.ChoreRewardType
import com.example.data.ChoreScheduleType
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.DeviceRole
import com.example.data.FamilySettings
import com.example.data.GoogleDriveBackupClient
import com.example.data.PairedDevice
import com.example.data.PinSecurityManager
import com.example.data.RewardCategory
import com.example.data.RewardItem
import com.example.data.StandardPeriod
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.VaultBackupCrypto
import com.example.data.VaultSnapshotSerializer
import com.example.data.WalletTransaction
import com.example.data.WishCategory
import com.example.data.toDomain
import com.example.data.toEntity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Status
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncAndSecurityHardeningTest {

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

    private suspend fun seedBaseFamily(
        childABalance: Long = 500L,
        childASaved: Long = 100L,
        childAGive: Long = 200L,
        parentMatchPercent: Int = 0
    ): Pair<ChildProfile, ChildProfile> {
        val pinHash = PinSecurityManager.hashSecret("4829")
        val recHash = PinSecurityManager.hashSecret("ABCD1234")
        val now = 1_700_000_000_000L
        parentDb.dao().upsertSettings(
            FamilySettings(
                id = "primary",
                familyName = "The Taylors",
                parentPin = "",
                pinHash = pinHash.hashBase64,
                pinSalt = pinHash.saltBase64,
                recoveryCodeHash = recHash.hashBase64,
                recoveryCodeSalt = recHash.saltBase64,
                biometricUnlockEnabled = true,
                pointsPerPound = 100L,
                parentMatchPercent = parentMatchPercent,
                onboarded = true,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            ).toEntity()
        )
        val childA = ChildProfile(
            id = "child_maya",
            name = "Maya",
            initial = "M",
            balancePence = childABalance,
            pointsBalance = childABalance,
            savedGoalPence = childASaved,
            giveBalancePence = childAGive,
            ageMode = ChildAgeMode.EARNER.name,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        val childB = ChildProfile(
            id = "child_noah",
            name = "Noah",
            initial = "N",
            balancePence = 1200L,
            pointsBalance = 1200L,
            savedGoalPence = 450L,
            ageMode = ChildAgeMode.TEEN.name,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        parentDb.dao().upsertChildren(listOf(childA.toEntity(), childB.toEntity()))
        parentDb.dao().upsertPairedDevice(
            PairedDevice(
                peerId = "peer_maya_phone",
                deviceName = "Maya's Phone",
                linkedChildId = childA.id,
                linkedChildName = childA.name,
                pairingToken = "secret_pair_token_xyz"
            ).toEntity()
        )
        return childA to childB
    }

    private suspend fun syncParentToChild(childId: String) {
        val scoped = parentRepo.createChildScopedVaultSnapshot(childId).getOrThrow()
        val roundTripped = VaultSnapshotSerializer.fromJson(VaultSnapshotSerializer.toJson(scoped)).getOrThrow()
        childRepo.mergePeerSyncSnapshot(
            incoming = roundTripped,
            asChildDevice = true,
            parentDeviceName = "Parent Hub",
            pairingToken = "secret_pair_token_xyz"
        ).getOrThrow()
    }

    private suspend fun syncChildToParent() {
        val childSnap = childRepo.createVaultSnapshot().getOrThrow()
        val roundTripped = VaultSnapshotSerializer.fromJson(VaultSnapshotSerializer.toJson(childSnap)).getOrThrow()
        parentRepo.mergePeerSyncSnapshot(
            incoming = roundTripped,
            asChildDevice = false,
            parentDeviceName = "Maya's Phone",
            pairingToken = "secret_pair_token_xyz"
        ).getOrThrow()
    }

    @Test
    fun twoDeviceSync_childRewardRedemptionAndCashoutReconcilesParentBalanceWithoutDoubleSpend(): Unit = runBlocking {
        val (maya, _) = seedBaseFamily(childABalance = 500L)
        val reward = RewardItem(
            id = "rew_movie",
            title = "Movie Night Pick",
            category = RewardCategory.PRIVILEGES.name,
            costPence = 300L,
            costPoints = 300L
        )
        parentDb.dao().upsertReward(reward.toEntity())

        // Initial pair & sync to Maya's phone
        syncParentToChild(maya.id)

        // Child redeems reward (-300p) and requests cashout (-150p) offline
        val childMaya = childDb.dao().getChildById(maya.id)!!.toDomain()
        childRepo.redeemReward(childMaya, reward, pointsPerPound = 100L).getOrThrow()
        val afterRewardMaya = childDb.dao().getChildById(maya.id)!!.toDomain()
        assertEquals(200L, afterRewardMaya.balancePence)
        childRepo.requestCashoutOrVoucher(afterRewardMaya, "Pocket Cash", 150L, pointsPerPound = 100L).getOrThrow()
        assertEquals(50L, childDb.dao().getChildById(maya.id)!!.balancePence)

        // Phase 1: Child -> Parent merge
        syncChildToParent()

        // Parent balance MUST be reconciled to 50p (500 - 300 - 150)
        val parentMaya = parentDb.dao().getChildById(maya.id)!!.toDomain()
        assertEquals(50L, parentMaya.balancePence)
        assertEquals(50L, parentMaya.pointsBalance)

        // Re-syncing the exact same child snapshot MUST be idempotent (no double deduction)
        syncChildToParent()
        assertEquals(50L, parentDb.dao().getChildById(maya.id)!!.balancePence)

        // Phase 2: Parent -> Child authoritative reply keeps balance at 50p
        syncParentToChild(maya.id)
        assertEquals(50L, childDb.dao().getChildById(maya.id)!!.balancePence)
    }

    @Test
    fun twoDeviceSync_concurrentOverdrawnRedemptionIsDeclinedNotDoubleSpent(): Unit = runBlocking {
        val (maya, _) = seedBaseFamily(childABalance = 300L)
        val reward = RewardItem(
            id = "rew_lego",
            title = "Mini Lego Pack",
            category = RewardCategory.TOYS.name,
            costPence = 250L,
            costPoints = 250L
        )
        parentDb.dao().upsertReward(reward.toEntity())
        syncParentToChild(maya.id)

        // Meanwhile on Parent Hub, parent records a £2.00 IRL spend -> Parent balance drops to 100p
        val parentSettings = parentDb.dao().getSettings()!!.toDomain()
        parentRepo.recordIrlCardSpend(
            childId = maya.id,
            itemTitle = "Bookshop",
            amountPence = 200L,
            allowAdvanceForShortfall = false,
            weeklyRepayPence = 0L,
            settings = parentSettings
        ).getOrThrow()
        assertEquals(100L, parentDb.dao().getChildById(maya.id)!!.balancePence)

        // Offline on Child Phone, Maya still saw 300p and tries to redeem 250p reward
        val childMaya = childDb.dao().getChildById(maya.id)!!.toDomain()
        childRepo.redeemReward(childMaya, reward, pointsPerPound = 100L).getOrThrow()

        // Sync Child -> Parent -> Child
        syncChildToParent()
        val parentAfter = parentDb.dao().getChildById(maya.id)!!.toDomain()
        assertEquals("Parent balance must stay 100p and never go negative", 100L, parentAfter.balancePence)
        val declinedTx = parentDb.dao().getAllTransactions().firstOrNull { it.type == TransactionType.REDEEM_REWARD.name }
        assertNotNull(declinedTx)
        assertEquals(TransactionStatus.REFUNDED.name, declinedTx!!.status)
        assertTrue(declinedTx.title.contains("Declined", ignoreCase = true))

        syncParentToChild(maya.id)
        assertEquals(100L, childDb.dao().getChildById(maya.id)!!.balancePence)
    }

    @Test
    fun twoDeviceSync_vaultTransferParentMatchAndGiveJarReconcileOnParentHub(): Unit = runBlocking {
        val (maya, _) = seedBaseFamily(
            childABalance = 400L,
            childASaved = 100L,
            childAGive = 200L,
            parentMatchPercent = 50
        )
        syncParentToChild(maya.id)

        val childSettings = childDb.dao().getSettings()!!.toDomain()
        val childMaya = childDb.dao().getChildById(maya.id)!!.toDomain()
        // Move 200p to Savings Vault (+100p parent match bonus) & donate 100p from Give Jar
        val matchBonus = childRepo.transferSavingsVault(childMaya, deltaToVaultPence = 200L, settings = childSettings).getOrThrow()
        assertEquals(100L, matchBonus)
        val afterVault = childDb.dao().getChildById(maya.id)!!.toDomain()
        childRepo.donateFromGiveJar(afterVault, "Animal Shelter", 100L).getOrThrow()

        // Sync to Parent Hub and verify all buckets reconcile cleanly
        syncChildToParent()
        val parentMaya = parentDb.dao().getChildById(maya.id)!!.toDomain()
        assertEquals(200L, parentMaya.balancePence)
        assertEquals(400L, parentMaya.savedGoalPence)
        assertEquals(100L, parentMaya.giveBalancePence)
        assertEquals(100L, parentMaya.totalDonatedPence)

        // Repeat sync must be idempotent
        syncChildToParent()
        val parentMayaAgain = parentDb.dao().getChildById(maya.id)!!.toDomain()
        assertEquals(200L, parentMayaAgain.balancePence)
        assertEquals(400L, parentMayaAgain.savedGoalPence)
        assertEquals(100L, parentMayaAgain.giveBalancePence)
        assertEquals(100L, parentMayaAgain.totalDonatedPence)
    }

    @Test
    fun twoDeviceSync_deletedChoreAndStandardNeverResurrectAfterSync(): Unit = runBlocking {
        val (maya, _) = seedBaseFamily()
        val baseTs = 1_700_000_000_000L
        val chore = ChoreJob(
            id = "chore_hoover",
            title = "Hoover Hallway",
            category = ChoreCategory.HOUSEHOLD.name,
            rewardPence = 150L,
            rewardPoints = 150L,
            rewardType = ChoreRewardType.MONEY.name,
            scheduleType = ChoreScheduleType.ONE_TIME.name,
            assignedChildId = maya.id,
            status = ChoreStatus.AVAILABLE.name,
            createdAtEpochMs = baseTs,
            updatedAtEpochMs = baseTs
        )
        val standard = DailyStandard(
            id = "std_make_bed",
            childId = maya.id,
            title = "Make Bed",
            period = StandardPeriod.MORNING.name,
            createdAtEpochMs = baseTs,
            updatedAtEpochMs = baseTs
        )
        parentDb.dao().upsertChore(chore.toEntity())
        parentDb.dao().upsertStandard(standard.toEntity())

        // Initial sync gives both items to Child Phone
        syncParentToChild(maya.id)
        assertNotNull(childDb.dao().getChoreById(chore.id))
        assertNotNull(childDb.dao().getStandardById(standard.id))

        // Parent Hub deletes both items (writes persistent tombstones)
        parentRepo.deleteChore(chore.id).getOrThrow()
        parentRepo.deleteStandard(standard.id).getOrThrow()
        assertEquals(null, parentDb.dao().getChoreById(chore.id))
        assertEquals(null, parentDb.dao().getStandardById(standard.id))

        // Child Phone still has old copies and syncs back to Parent Hub
        syncChildToParent()

        // Tombstones MUST prevent resurrection on Parent Hub
        assertEquals(null, parentDb.dao().getChoreById(chore.id))
        assertEquals(null, parentDb.dao().getStandardById(standard.id))

        // Parent Hub replies to Child Phone -> Child Phone removes both deleted items
        syncParentToChild(maya.id)
        assertEquals(null, childDb.dao().getChoreById(chore.id))
        assertEquals(null, childDb.dao().getStandardById(standard.id))
    }

    @Test
    fun twoDeviceSync_outOfOrderParentSnapshotDoesNotClobberNewerChildWork(): Unit = runBlocking {
        val (maya, _) = seedBaseFamily()
        val oldTs = 1_700_000_000_000L
        val chore = ChoreJob(
            id = "chore_dishes",
            title = "Unload Dishwasher",
            assignedChildId = maya.id,
            status = ChoreStatus.AVAILABLE.name,
            createdAtEpochMs = oldTs,
            updatedAtEpochMs = oldTs
        )
        val standard = DailyStandard(
            id = "std_teeth",
            childId = maya.id,
            title = "Brush Teeth",
            period = StandardPeriod.MORNING.name,
            completedToday = false,
            createdAtEpochMs = oldTs,
            updatedAtEpochMs = oldTs
        )
        parentDb.dao().upsertChore(chore.toEntity())
        parentDb.dao().upsertStandard(standard.toEntity())
        syncParentToChild(maya.id)

        // Parent creates a snapshot at an older timestamp BEFORE child does work
        val staleParentSnap = parentRepo.createChildScopedVaultSnapshot(maya.id).getOrThrow()
            .copy(exportedAtEpochMs = oldTs + 100L)

        // Child does work locally (current real clock >> oldTs)
        childRepo.updateChoreStatus(chore.id, ChoreStatus.AWAITING_APPROVAL, maya.id).getOrThrow()
        childRepo.verifyOrFlagStandard(
            standard = childDb.dao().getStandardById(standard.id)!!.toDomain(),
            completedToday = true,
            verifiedByParent = false,
            flaggedNote = ""
        ).getOrThrow()
        val newWishId = childRepo.saveWishItem(
            wishId = null,
            childId = maya.id,
            title = "Skateboard",
            targetPence = 3500L,
            category = WishCategory.SPORTS_OUTDOORS,
            notes = "",
            priority = 1,
            hasPhoto = false
        ).getOrThrow()

        // Child receives the stale parent snapshot out-of-order
        childRepo.mergePeerSyncSnapshot(
            incoming = staleParentSnap,
            asChildDevice = true,
            parentDeviceName = "Parent Hub",
            pairingToken = "secret_pair_token_xyz"
        ).getOrThrow()

        // Child's newer local work MUST survive!
        assertEquals(ChoreStatus.AWAITING_APPROVAL.name, childDb.dao().getChoreById(chore.id)!!.status)
        assertTrue(childDb.dao().getStandardById(standard.id)!!.completedToday)
        assertNotNull(childDb.dao().getWishItemById(newWishId))
    }

    @Test
    fun childScopedSnapshot_stripsParentCredentialsAndExcludesSiblings(): Unit = runBlocking {
        val (maya, noah) = seedBaseFamily()
        parentDb.dao().upsertStandard(
            DailyStandard(id = "std_maya", childId = maya.id, title = "Maya Reading").toEntity()
        )
        parentDb.dao().upsertStandard(
            DailyStandard(id = "std_noah", childId = noah.id, title = "Noah Maths").toEntity()
        )
        parentDb.dao().upsertTransaction(
            WalletTransaction(
                id = "tx_noah_secret",
                childId = noah.id,
                childName = noah.name,
                title = "Noah Bonus",
                type = TransactionType.EARN_BONUS.name,
                amountPence = 500L
            ).toEntity()
        )

        val scoped = parentRepo.createChildScopedVaultSnapshot(maya.id).getOrThrow()
        val json = VaultSnapshotSerializer.toJson(scoped)
        val parsed = VaultSnapshotSerializer.fromJson(json).getOrThrow()

        // Zero parent secrets or paired device lists leaked
        assertEquals("", parsed.settings.parentPin)
        assertEquals("", parsed.settings.pinHash)
        assertEquals("", parsed.settings.pinSalt)
        assertEquals("", parsed.settings.recoveryCodeHash)
        assertEquals("", parsed.settings.recoveryCodeSalt)
        assertEquals("", parsed.settings.pairedParentToken)
        assertFalse(parsed.settings.biometricUnlockEnabled)
        assertTrue(parsed.pairedDevices.isEmpty())

        // Zero sibling data leaked
        assertEquals(listOf(maya.id), parsed.children.map { it.id })
        assertEquals(listOf("std_maya"), parsed.standards.map { it.id })
        assertTrue(parsed.transactions.none { it.childId == noah.id })
        assertFalse(json.contains("Noah"))
        assertFalse(json.contains("secret_pair_token_xyz"))

        // After merging onto Child Phone, Parent Mode PIN gate reports clean message
        syncParentToChild(maya.id)
        val pinAttempt = childRepo.verifyParentPinAndTrackLockout("4829")
        assertTrue(pinAttempt.isFailure)
        assertTrue(
            pinAttempt.exceptionOrNull()?.message.orEmpty().contains("Parent Hub", ignoreCase = true)
        )
    }

    @Test
    fun vaultBackupCrypto_roundTripWrongPassphraseAndTamperDetection(): Unit = runBlocking {
        seedBaseFamily()
        val snap = parentRepo.createVaultSnapshot().getOrThrow()
        val plainJson = VaultSnapshotSerializer.toJson(snap)
        assertFalse(VaultBackupCrypto.isEncryptedVault(plainJson))

        val encrypted = VaultBackupCrypto.encrypt(plainJson, "tidy-family-2026").getOrThrow()
        assertTrue(VaultBackupCrypto.isEncryptedVault(encrypted))
        assertFalse("Plaintext child name must not appear in encrypted backup", encrypted.contains("Maya"))
        assertFalse("Plaintext family name must not appear in encrypted backup", encrypted.contains("The Taylors"))

        val decrypted = VaultBackupCrypto.decrypt(encrypted, "tidy-family-2026").getOrThrow()
        assertEquals(plainJson, decrypted)
        val restored = VaultSnapshotSerializer.fromJson(decrypted).getOrThrow()
        assertEquals("The Taylors", restored.settings.familyName)
        assertEquals(2, restored.children.size)

        // Wrong passphrase fails cleanly
        val wrongPass = VaultBackupCrypto.decrypt(encrypted, "wrong-passphrase")
        assertTrue(wrongPass.isFailure)
        assertTrue(
            wrongPass.exceptionOrNull()?.message.orEmpty().contains("Incorrect backup passphrase", ignoreCase = true)
        )

        // Tampered ciphertext fails GCM authentication
        val tampered = encrypted.replaceFirst("\"ciphertextB64\": \"", "\"ciphertextB64\": \"A")
        assertTrue(VaultBackupCrypto.decrypt(tampered, "tidy-family-2026").isFailure)
    }

    @Test
    fun googleDriveBackupClient_mapsCancellationAndRawCode16ToFriendlyMessage() {
        val rawCode16 = IllegalStateException("16: [16] Cancelled by user")
        assertEquals(
            GoogleDriveBackupClient.DRIVE_CANCELLED_MESSAGE,
            GoogleDriveBackupClient.mapFriendlyDriveError(rawCode16)
        )

        val apiCanceled = ApiException(Status(CommonStatusCodes.CANCELED, "Cancelled by user"))
        assertEquals(
            GoogleDriveBackupClient.DRIVE_CANCELLED_MESSAGE,
            GoogleDriveBackupClient.mapFriendlyDriveError(apiCanceled)
        )

        val apiNetwork = ApiException(Status(CommonStatusCodes.NETWORK_ERROR, "7: Network error"))
        val networkMsg = GoogleDriveBackupClient.mapFriendlyDriveError(apiNetwork)
        assertTrue(networkMsg.contains("internet", ignoreCase = true))
        assertFalse(networkMsg.contains("7:"))
    }
}
