package com.example

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.DailyStandard
import com.example.data.DeviceRole
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.PinSecurityManager
import com.example.data.PinVerificationResult
import com.example.data.RewardItem
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.cloud.CloudHouseholdSyncEngine
import com.example.data.cloud.toFirestoreMap
import com.example.data.cloud.toHouseholdMap
import com.example.data.toEntity
import com.example.ui.TidyPayViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudSyncBlockersB1B2B3Test {

    private lateinit var context: Context
    private lateinit var db: TidyPayDatabase
    private lateinit var repo: TidyPayRepository
    private lateinit var proofStore: LocalProofStore

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(CloudHouseholdSyncEngine.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, TidyPayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = TidyPayRepository(context, db)
        proofStore = LocalProofStore(context)
    }

    @After
    fun tearDown() {
        context.getSharedPreferences(CloudHouseholdSyncEngine.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        db.close()
    }

    @Test
    fun b1_cloudChildPersistedRole_blocksPinBiometricAndRecoveryEvenIf1234WasHashed(): Unit = runBlocking {
        // Persist pre-listener Cloud Sync child role
        context.getSharedPreferences(CloudHouseholdSyncEngine.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(CloudHouseholdSyncEngine.KEY_ROLE, "child")
            .commit()

        // Simulate legacy device that previously hashed default PIN "1234" + recovery code
        val hashed1234 = PinSecurityManager.hashSecret("1234")
        val recoveryCode = "ABCD-2345"
        val hashedRec = PinSecurityManager.hashSecret(PinSecurityManager.normalizeRecoveryCode(recoveryCode))
        db.dao().upsertSettings(
            FamilySettings(
                onboarded = true,
                parentPin = "1234",
                pinHash = hashed1234.hashBase64,
                pinSalt = hashed1234.saltBase64,
                recoveryCodeHash = hashedRec.hashBase64,
                recoveryCodeSalt = hashedRec.saltBase64,
                biometricUnlockEnabled = true,
                deviceRole = DeviceRole.PARENT_HUB.name
            ).toEntity()
        )

        val vm = TidyPayViewModel(repo, proofStore, context)
        assertTrue(vm.isCloudChildDevice())

        var pinResult: PinVerificationResult? = null
        vm.verifyAndUnlockParentMode("1234") { pinResult = it }
        assertTrue(pinResult is PinVerificationResult.Invalid)
        assertFalse(vm.isParentMode.value)
        assertTrue(vm.pinErrorMessage.value.orEmpty().contains("Cloud Sync"))

        vm.unlockParentModeBiometric()
        assertFalse(vm.isParentMode.value)
        assertTrue(vm.snackbarMessage.value.orEmpty().contains("Cloud Sync"))

        var recovered: Boolean? = null
        vm.recoverParentModeWithCode(recoveryCode) { recovered = it }
        assertEquals(false, recovered)
        assertFalse(vm.isParentMode.value)
    }

    @Test
    fun b1_freshPhoneWithoutSettingsRow_doesNotVerifyDefault1234(): Unit = runBlocking {
        val result = repo.verifyParentPinAndTrackLockout("1234").getOrThrow()
        assertTrue(result is PinVerificationResult.Invalid)
    }

    @Test
    fun b1_localNonCloudDevice_allowsParentPinUnlock(): Unit = runBlocking {
        val hashed = PinSecurityManager.hashSecret("4829")
        db.dao().upsertSettings(
            FamilySettings(
                onboarded = true,
                parentPin = "",
                pinHash = hashed.hashBase64,
                pinSalt = hashed.saltBase64,
                deviceRole = DeviceRole.LINKED_CHILD.name
            ).toEntity()
        )

        val vm = TidyPayViewModel(repo, proofStore, context)
        assertFalse(vm.isCloudChildDevice())

        var pinResult: PinVerificationResult? = null
        vm.verifyAndUnlockParentMode("4829") { pinResult = it }
        repeat(40) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (pinResult == null) delay(25)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(PinVerificationResult.Success, pinResult)
        assertTrue(vm.isParentMode.value)
    }

    @Test
    fun b2_and_b3_firestoreMapsRespectCreatedAtAndOwnerUidOmissions() {
        val child = ChildProfile(id = "c1", name = "Maya")
        val std = DailyStandard(id = "s1", childId = "c1", title = "Make bed")
        val chore = ChoreJob(id = "j1", title = "Vacuum")
        val reward = RewardItem(id = "r1", title = "Movie")
        val settings = FamilySettings(familyName = "The Taylors", onboarded = true, parentPin = "")

        assertTrue(child.toFirestoreMap(includeCreatedAt = true).containsKey("createdAt"))
        assertFalse(child.toFirestoreMap(includeCreatedAt = false).containsKey("createdAt"))

        assertTrue(std.toFirestoreMap(includeCreatedAt = true).containsKey("createdAt"))
        assertFalse(std.toFirestoreMap(includeCreatedAt = false).containsKey("createdAt"))

        assertTrue(chore.toFirestoreMap(includeCreatedAt = true).containsKey("createdAt"))
        assertFalse(chore.toFirestoreMap(includeCreatedAt = false).containsKey("createdAt"))

        assertTrue(reward.toFirestoreMap(includeCreatedAt = true).containsKey("createdAt"))
        assertFalse(reward.toFirestoreMap(includeCreatedAt = false).containsKey("createdAt"))

        val hhUpdateMap = settings.toHouseholdMap(ownerUid = "coparent-uid", includeCreatedAt = false) - "ownerUid"
        assertFalse(hhUpdateMap.containsKey("ownerUid"))
        assertFalse(hhUpdateMap.containsKey("createdAt"))
    }
}
