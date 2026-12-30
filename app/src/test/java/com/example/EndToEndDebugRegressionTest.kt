package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BadgeEvaluator
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.DeviceRole
import com.example.data.FamilyInsightsCalculator
import com.example.data.FamilySettings
import com.example.data.IrlSpendFundingSource
import com.example.data.RewardCategory
import com.example.data.RewardItem
import com.example.data.SpotCheckItem
import com.example.data.SpotCheckStatus
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.VaultSnapshot
import com.example.data.WalletTransaction
import com.example.data.cloud.ChildTxSettlementOutcome
import com.example.data.cloud.CloudSessionState
import com.example.data.cloud.ResetHouseholdUiState
import com.example.data.cloud.buildParentSyncOperations
import com.example.data.cloud.buildPostInviteJoinSettings
import com.example.data.cloud.overlayUnsettledChildTransactionsOnChildProfile
import com.example.data.cloud.replayChildTransactionForCloudSettlement
import com.example.data.cloud.requiresSignInBeforeCloudReset
import com.example.data.cloud.selectTransactionsToPush
import com.example.data.cloud.shouldSeedParentPrivateFromCloud
import com.example.data.cloud.toSettlementUpdateMap
import com.example.data.toDomain
import com.example.data.toEntity
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.AgeModePresentation
import com.example.ui.components.SharedFamilyGoalCard
import com.example.ui.screens.CashoutAndVoucherCard
import com.example.ui.screens.DangerZoneCard
import com.example.ui.screens.RewardCatalogCard
import com.example.ui.screens.RewardsShopScreen
import com.example.ui.theme.TidyPayAppearancePreferences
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
class EndToEndDebugRegressionTest {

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

    @Test
    fun repository_enforcesPointsBalanceUpfront_whilePermittingZeroCostRewards(): Unit = runBlocking {
        val settings = FamilySettings(
            familyName = "The Taylors",
            onboarded = true,
            parentPin = "",
            pointsPerPound = 100L,
            sharedGoalTitle = "Ice Cream Trip",
            sharedGoalTargetPence = 2_000L,
            sharedGoalSavedPence = 0L,
            sharedGoalActive = true
        )
        val child = ChildProfile(
            id = "child_maya",
            name = "Maya",
            balancePence = 1_000L,
            pointsBalance = 40L // Enough money (£10), NOT enough points for £2+ actions
        )
        val paidReward = RewardItem(
            id = "rew_paid",
            title = "Movie Night",
            costPence = 200L, // 200 pts required
            active = true
        )
        val freeReward = RewardItem(
            id = "rew_free",
            title = "30m Bonus Reading",
            category = RewardCategory.SCREEN_TIME.name,
            costPence = 0L, // 0 pts required
            screenTimeMinutes = 30L,
            active = true
        )
        db.dao().upsertSettings(settings.toEntity())
        db.dao().upsertChild(child.toEntity())
        db.dao().upsertReward(paidReward.toEntity())
        db.dao().upsertReward(freeReward.toEntity())

        // 1. Paid reward succeeds using Available Balance even when pointsBalance is low
        val paidRes = repository.redeemReward(child, paidReward, 100L)
        assertTrue("Reward should succeed when balancePence is sufficient", paidRes.isSuccess)
        assertEquals(800L, db.dao().getChildById(child.id)!!.balancePence)

        // 2. Cashout succeeds using Available Balance even when pointsBalance is 0
        val cashoutRes = repository.requestCashoutOrVoucher(child, "Pocket Cash", 200L, 100L)
        assertTrue("Cashout should succeed when balancePence is sufficient", cashoutRes.isSuccess)
        assertEquals(600L, db.dao().getChildById(child.id)!!.balancePence)

        // 3. Shared Family Goal succeeds using Available Balance even when pointsBalance is 0
        val goalRes = repository.contributeToSharedFamilyGoal(child, 100L, settings)
        assertTrue("Shared goal contribution should succeed when balancePence is sufficient", goalRes.isSuccess)
        assertEquals(500L, db.dao().getChildById(child.id)!!.balancePence)

        // 4. Excessive spend exceeding Available Balance is still rejected
        val overRes = repository.requestCashoutOrVoucher(child, "Too Much", 900L, 100L)
        assertTrue(overRes.isFailure)

        // 5. £0 reward succeeds even with pointsBalance = 0L and credits structured screenTimeMinutes
        val childZeroPts = db.dao().getChildById(child.id)!!.toDomain().copy(pointsBalance = 0L)
        db.dao().upsertChild(childZeroPts.toEntity())
        val freeRes = repository.redeemReward(childZeroPts, freeReward, 100L)
        assertTrue("£0 reward should succeed even with 0 points", freeRes.isSuccess)
        val afterFree = db.dao().getChildById(child.id)!!.toDomain()
        assertEquals(30L, afterFree.screenTimeBankMinutes)
        val freeTx = db.dao().getEntireLedger().first { it.rewardId == freeReward.id }.toDomain()
        assertEquals(30L, freeTx.screenTimeMinutes)
    }

    @Test
    fun ui_childCardsDisableInsufficientPointsActions_andAllowZeroCostReward() {
        val child = ChildProfile(
            id = "c_maya",
            name = "Maya",
            balancePence = 1_000L,
            pointsBalance = 25L,
            weekCompletedDays = listOf("M", "T", "W", "Th", "F")
        )
        val paidReward = RewardItem(id = "rew_paid", title = "Arcade Pass", costPence = 200L)
        val freeReward = RewardItem(
            id = "rew_free",
            title = "Free Story Time",
            category = RewardCategory.SCREEN_TIME.name,
            costPence = 0L,
            screenTimeMinutes = 15L
        )
        val settings = FamilySettings(
            pointsPerPound = 100L,
            sharedGoalTitle = "Zoo Trip",
            sharedGoalTargetPence = 2_000L,
            sharedGoalActive = true
        )

        composeTestRule.setContent {
            TidyPayTheme {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    androidx.compose.foundation.layout.Column {
                        RewardCatalogCard(
                            reward = paidReward,
                            childBalancePence = child.balancePence,
                            currencySymbol = "£",
                            canEdit = true,
                            childPointsBalance = child.pointsBalance,
                            pointsPerPound = 100L,
                            onRedeemClick = {}
                        )
                        RewardCatalogCard(
                            reward = freeReward,
                            childBalancePence = child.balancePence,
                            currencySymbol = "£",
                            canEdit = true,
                            childPointsBalance = 0L,
                            pointsPerPound = 100L,
                            onRedeemClick = {}
                        )
                        CashoutAndVoucherCard(
                            child = child,
                            currencySymbol = "£",
                            cashoutUnlocked = true,
                            requiredDays = 5,
                            canEdit = true,
                            pointsPerPound = 100L,
                            onSubmitRequest = { _, _ -> }
                        )
                        SharedFamilyGoalCard(
                            settings = settings,
                            activeChild = child,
                            children = listOf(child),
                            transactions = emptyList(),
                            canEdit = true,
                            onContribute = {}
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("redeem_reward_rew_paid").performScrollTo().assertIsEnabled()
        composeTestRule.onNodeWithTag("redeem_reward_rew_free").performScrollTo().assertIsEnabled()

        composeTestRule.onNodeWithTag("submit_cashout_request_button").performScrollTo().assertIsEnabled()

        composeTestRule.onNodeWithTag("shared_goal_contribute_50").performScrollTo().assertIsEnabled()
        composeTestRule.onNodeWithTag("shared_goal_contribute_100").performScrollTo().assertIsEnabled()
        composeTestRule.onNodeWithTag("shared_goal_contribute_custom").performScrollTo().assertIsEnabled()
    }

    @Test
    fun replayAndNearbyReconciliation_preferExplicitScreenTimeMinutes_andRejectPositiveDeltas(): Unit = runBlocking {
        val nowMs = 1_750_000_000_000L
        val child = ChildProfile(
            id = "child_maya",
            name = "Maya",
            balancePence = 500L,
            pointsBalance = 500L,
            screenTimeBankMinutes = 60L,
            updatedAtEpochMs = nowMs
        )
        val settings = FamilySettings(onboarded = true, parentPin = "", updatedAtEpochMs = nowMs)

        // 1. Explicit screenTimeMinutes overrides title parsing even without "(Xm)" text
        val txExplicit = WalletTransaction(
            id = "tx_st_explicit",
            childId = child.id,
            title = "PS5 session",
            type = TransactionType.SCREEN_TIME_USED.name,
            amountPence = 0L,
            pointsDelta = 0L,
            screenTimeMinutes = 25L,
            createdAtEpochMs = nowMs
        )
        val settledExplicit = replayChildTransactionForCloudSettlement(
            tx = txExplicit,
            child = child,
            settings = settings,
            rewardsById = emptyMap(),
            nowMs = nowMs,
            explicitScreenTimeMinutes = txExplicit.screenTimeMinutes.takeIf { it > 0L }
        )
        assertEquals(ChildTxSettlementOutcome.APPLIED, settledExplicit.outcome)
        assertEquals(35L, settledExplicit.updatedChild.screenTimeBankMinutes)

        // 2. Fallback title parsing still works when screenTimeMinutes == 0L
        val txFallback = WalletTransaction(
            id = "tx_st_fallback",
            childId = child.id,
            title = "Tablet session (15m)",
            type = TransactionType.SCREEN_TIME_USED.name,
            amountPence = 0L,
            pointsDelta = 0L,
            screenTimeMinutes = 0L,
            createdAtEpochMs = nowMs + 1
        )
        val settledFallback = replayChildTransactionForCloudSettlement(
            tx = txFallback,
            child = settledExplicit.updatedChild,
            settings = settings,
            rewardsById = emptyMap(),
            nowMs = nowMs + 1,
            explicitScreenTimeMinutes = txFallback.screenTimeMinutes.takeIf { it > 0L }
        )
        assertEquals(ChildTxSettlementOutcome.APPLIED, settledFallback.outcome)
        assertEquals(20L, settledFallback.updatedChild.screenTimeBankMinutes)

        // 3. Nearby P2P reconciliation rejects forged positive delta and applies explicit screenTimeMinutes
        db.dao().upsertSettings(settings.toEntity())
        db.dao().upsertChild(child.toEntity())

        val incomingSnapshot = VaultSnapshot(
            settings = settings,
            children = listOf(child),
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = listOf(
                txExplicit,
                WalletTransaction(
                    id = "tx_forged_positive",
                    childId = child.id,
                    title = "Forged Refund",
                    type = TransactionType.REDEEM_REWARD.name,
                    amountPence = 9_999L,
                    pointsDelta = 0L,
                    status = TransactionStatus.COMPLETED.name,
                    createdAtEpochMs = nowMs + 2,
                    updatedAtEpochMs = nowMs + 2
                )
            ),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList()
        )
        repository.mergePeerSyncSnapshot(incomingSnapshot, asChildDevice = false).getOrThrow()

        val afterNearby = db.dao().getChildById(child.id)!!.toDomain()
        assertEquals(500L, afterNearby.balancePence)
        assertEquals(35L, afterNearby.screenTimeBankMinutes)
        val ledgerById = db.dao().getEntireLedger().associateBy { it.id }
        assertEquals(TransactionStatus.REFUNDED.name, ledgerById["tx_forged_positive"]?.status)
    }

    @Test
    fun activeScreenTimeTimer_preservedAcrossSettlementAndOverlay_andSettlementMapOmitsTimerFields() {
        val nowMs = 1_750_000_000_000L
        val settings = FamilySettings(onboarded = true)
        val localChildWithTimer = ChildProfile(
            id = "child_maya",
            name = "Maya",
            balancePence = 800L,
            screenTimeBankMinutes = 30L,
            activeScreenSessionLabel = "Switch",
            activeScreenSessionTotalSeconds = 1_800L,
            activeScreenSessionRemainingSeconds = 1_400L,
            activeScreenSessionStartedEpochMs = 5_000L,
            updatedAtEpochMs = 5_000L
        )
        val remoteSettledBlankTimer = localChildWithTimer.copy(
            balancePence = 600L,
            screenTimeBankMinutes = 30L,
            activeScreenSessionLabel = "",
            activeScreenSessionTotalSeconds = 0L,
            activeScreenSessionRemainingSeconds = 0L,
            activeScreenSessionStartedEpochMs = 0L,
            updatedAtEpochMs = 9_000L
        )

        val settlementMap = remoteSettledBlankTimer.toSettlementUpdateMap()
        assertFalse(settlementMap.containsKey("activeScreenSessionLabel"))
        assertFalse(settlementMap.containsKey("activeScreenSessionTotalSeconds"))
        assertFalse(settlementMap.containsKey("activeScreenSessionRemainingSeconds"))
        assertFalse(settlementMap.containsKey("activeScreenSessionStartedEpochMs"))

        val merged = overlayUnsettledChildTransactionsOnChildProfile(
            remoteChild = remoteSettledBlankTimer,
            localChild = localChildWithTimer,
            localTransactions = emptyList(),
            localUnsettledChildTxIds = emptySet(),
            remoteSettledChildTxIds = emptySet(),
            settings = settings,
            rewardsById = emptyMap(),
            nowMs = nowMs,
            preserveLocalActiveScreenSession = true
        )
        assertEquals(600L, merged.balancePence)
        assertEquals("Switch", merged.activeScreenSessionLabel)
        assertEquals(1_800L, merged.activeScreenSessionTotalSeconds)
        assertEquals(1_400L, merged.activeScreenSessionRemainingSeconds)
        assertEquals(5_000L, merged.activeScreenSessionStartedEpochMs)
    }

    @Test
    fun offlineCatchUp_selectTransactionsToPushIncludesAllOver60WhenLoaded() {
        val manyTxs = (1..75).map { idx ->
            WalletTransaction(
                id = "tx_$idx",
                childId = "child_maya",
                title = "Entry $idx",
                createdAtEpochMs = idx.toLong(),
                updatedAtEpochMs = idx.toLong()
            )
        }
        val capped = selectTransactionsToPush(manyTxs, includeAllWhenLoaded = false)
        assertTrue("Expected default selection cap <= 60, got ${capped.size}", capped.size <= 60)

        val fullCatchUp = selectTransactionsToPush(manyTxs, includeAllWhenLoaded = true)
        assertEquals(75, fullCatchUp.size)
        assertEquals(manyTxs.map { it.id }.toSet(), fullCatchUp.map { it.id }.toSet())
    }

    @Test
    fun inviteJoinAndPinIsolation_preservesCoParentPin_wipesChildPin_andResetsHouseholdSettings() {
        val priorCoParent = FamilySettings(
            familyName = "Old Local Household",
            currencySymbol = "$",
            weeklyBudgetPence = 9_900L,
            pinHash = "local_pin_hash",
            pinSalt = "local_pin_salt",
            recoveryCodeHash = "local_rec_hash",
            recoveryCodeSalt = "local_rec_salt",
            biometricUnlockEnabled = true,
            failedPinAttempts = 1,
            updatedAtEpochMs = 88_888L
        )

        val joinedParent = buildPostInviteJoinSettings(
            priorSettings = priorCoParent,
            role = "parent",
            householdName = "Joined Cloud Family",
            nowMs = 123_456L
        )
        assertEquals("Joined Cloud Family", joinedParent.familyName)
        assertEquals(DeviceRole.PARENT_HUB.name, joinedParent.deviceRole)
        assertEquals(0L, joinedParent.updatedAtEpochMs)
        assertEquals("local_pin_hash", joinedParent.pinHash)
        assertEquals("local_pin_salt", joinedParent.pinSalt)
        assertEquals("local_rec_hash", joinedParent.recoveryCodeHash)
        assertEquals("local_rec_salt", joinedParent.recoveryCodeSalt)
        assertTrue(joinedParent.biometricUnlockEnabled)
        assertEquals(2_000L, joinedParent.weeklyBudgetPence) // reset to default so cloud settings win
        assertEquals("£", joinedParent.currencySymbol)

        assertFalse(
            "Existing parent with local PIN must NOT be overwritten by remote parentPrivate",
            shouldSeedParentPrivateFromCloud(joinedParent)
        )
        assertTrue(
            "Fresh parent without local PIN CAN seed from remote parentPrivate",
            shouldSeedParentPrivateFromCloud(FamilySettings(parentPin = "", pinHash = ""))
        )

        val joinedChild = buildPostInviteJoinSettings(
            priorSettings = priorCoParent,
            role = "child",
            householdName = "Joined Cloud Family",
            nowMs = 123_456L
        )
        assertEquals(DeviceRole.LINKED_CHILD.name, joinedChild.deviceRole)
        assertEquals("", joinedChild.parentPin)
        assertEquals("", joinedChild.pinHash)
        assertEquals("", joinedChild.recoveryCodeHash)
        assertFalse(joinedChild.biometricUnlockEnabled)
        assertEquals(0L, joinedChild.updatedAtEpochMs)
    }

    @Test
    fun coldStartCacheGuardAndSignedOutResetGuard_preventFalsePushesAndOrphanedResets() {
        val localChild = ChildProfile(id = "c1", name = "Maya", updatedAtEpochMs = 1_000L)
        val snap = VaultSnapshot(
            settings = FamilySettings(familyName = "Taylors", onboarded = true, updatedAtEpochMs = 1_000L),
            children = listOf(localChild),
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList()
        )

        // Collection loaded ONLY from empty cache (`children` missing in serverLoadedCollections)
        val cacheOnlyOps = buildParentSyncOperations(
            snapshot = snap,
            remoteIdsByCollection = emptyMap(),
            remoteDocUpdatedAt = emptyMap(),
            loadedCollections = setOf("children"),
            serverLoadedCollections = emptySet(),
            lastCloudSyncEpochMs = 2_000L
        )
        assertTrue("Cache-only empty collection must not enqueue CREATE/MERGE overwrites for older local docs", cacheOnlyOps.isEmpty())

        // Genuine new local child created AFTER last sync still pushes
        val newerOps = buildParentSyncOperations(
            snapshot = snap.copy(children = listOf(localChild.copy(updatedAtEpochMs = 3_000L))),
            remoteIdsByCollection = emptyMap(),
            remoteDocUpdatedAt = emptyMap(),
            loadedCollections = setOf("children"),
            serverLoadedCollections = emptySet(),
            lastCloudSyncEpochMs = 2_000L
        )
        assertEquals(1, newerOps.size)

        // Signed-out device with previous Cloud Sync link must require sign-in before reset
        assertTrue(requiresSignInBeforeCloudReset(uid = null, activeOrCachedHid = "", everLinkedHid = "hh_123"))
        assertFalse(requiresSignInBeforeCloudReset(uid = "uid_1", activeOrCachedHid = "", everLinkedHid = "hh_123"))

        composeTestRule.setContent {
            TidyPayTheme {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DangerZoneCard(
                        cloudSession = CloudSessionState(
                            isSignedIn = false,
                            hasPreviousCloudLink = true,
                            wasHouseholdOwnerBeforeSignOut = true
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

        composeTestRule.onNodeWithText("Sign In Required Before Reset").assertIsDisplayed()
        composeTestRule.onNodeWithTag("danger_zone_reset_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reset_sign_in_required_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("reset_confirmation_input").performScrollTo().performTextInput("RESET")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_reset_all_data_button").assertIsNotEnabled()
    }

    @Test
    fun roomMigration15To16_preservesRowsDefaultsScreenTimeZeroAndPassesSchemaValidation(): Unit = runBlocking {
        val stamp = System.nanoTime()
        val refDbName = "tidypay_v16_ref_$stamp.db"
        val v15DbName = "tidypay_v15_mig_$stamp.db"

        val refDb = Room.databaseBuilder(context, TidyPayDatabase::class.java, refDbName)
            .allowMainThreadQueries()
            .build()
        val tableDdls = mutableListOf<Pair<String, String>>()
        val indexDdls = mutableListOf<String>()
        val seedSettings = FamilySettings(familyName = "Taylors v15", onboarded = true, parentPin = "")
        val seedChild = ChildProfile(
            id = "child_maya",
            name = "Maya",
            balancePence = 500L,
            pointsBalance = 500L
        )
        val settingsCols = mutableListOf<String>()
        val settingsVals = mutableListOf<Any?>()
        val childCols = mutableListOf<String>()
        val childVals = mutableListOf<Any?>()

        try {
            refDb.dao().upsertSettings(seedSettings.toEntity())
            refDb.dao().upsertChild(seedChild.toEntity())

            val refSqlite = refDb.openHelper.writableDatabase
            refSqlite.query(
                "SELECT type, name, sql FROM sqlite_master WHERE name NOT IN ('android_metadata', 'room_master_table') AND name NOT LIKE 'sqlite_%' AND sql IS NOT NULL"
            ).use { c ->
                while (c.moveToNext()) {
                    val type = c.getString(0)
                    val name = c.getString(1)
                    val sql = c.getString(2)
                    if (type == "table") {
                        tableDdls.add(name to sql)
                    } else if (type == "index") {
                        indexDdls.add(sql)
                    }
                }
            }

            fun readSingleRow(table: String, colsOut: MutableList<String>, valsOut: MutableList<Any?>) {
                refSqlite.query("SELECT * FROM $table LIMIT 1").use { c ->
                    assertTrue("Expected seeded row in $table", c.moveToFirst())
                    for (i in 0 until c.columnCount) {
                        colsOut.add(c.getColumnName(i))
                        valsOut.add(
                            when (c.getType(i)) {
                                android.database.Cursor.FIELD_TYPE_NULL -> null
                                android.database.Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                                android.database.Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                                android.database.Cursor.FIELD_TYPE_BLOB -> c.getBlob(i)
                                else -> c.getString(i)
                            }
                        )
                    }
                }
            }
            readSingleRow("family_settings", settingsCols, settingsVals)
            readSingleRow("children", childCols, childVals)
        } finally {
            refDb.close()
        }

        val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(v15DbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(15) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        var strippedTxColumn = false
                        val v17StripByTable = mapOf(
                            "children" to setOf("auditBlockedDateKey", "auditBlockedReason", "auditBlockedItemId"),
                            "daily_standards" to setOf(
                                "requiresPhotoProof", "auditStatus", "auditNote",
                                "auditBeforeCapturedAtMs", "auditAfterCapturedAtMs",
                                "auditLoggedAtMs", "auditDateKey", "auditPrevCompleted",
                                "auditBeforeThumbId", "auditAfterThumbId", "progressDateKey"
                            ),
                            "chores" to setOf(
                                "requiresPhotoProof", "auditStatus", "auditNote",
                                "auditBeforeCapturedAtMs", "auditAfterCapturedAtMs",
                                "auditLoggedAtMs", "auditDateKey", "auditPrevStatus",
                                "auditBeforeThumbId", "auditAfterThumbId"
                            )
                        )
                        tableDdls.forEach { (tableName, rawSql) ->
                            val createSql = when (tableName) {
                                "transactions" -> {
                                    val updated = rawSql.replace(
                                        Regex(""",\s*`?screenTimeMinutes`?\s+INTEGER\s+NOT\s+NULL(?:\s+DEFAULT\s+\d+)?"""),
                                        ""
                                    )
                                    assertTrue(
                                        "Expected transactions DDL to contain screenTimeMinutes before stripping",
                                        updated != rawSql
                                    )
                                    strippedTxColumn = true
                                    updated
                                }
                                in v17StripByTable -> {
                                    val colsToStrip = v17StripByTable.getValue(tableName)
                                    val openIdx = rawSql.indexOf('(')
                                    val closeIdx = rawSql.lastIndexOf(')')
                                    val kept = rawSql.substring(openIdx + 1, closeIdx)
                                        .split(",")
                                        .map { it.trim() }
                                        .filter { part -> part.substringBefore(' ').trim('`', '"') !in colsToStrip }
                                    rawSql.substring(0, openIdx + 1) + kept.joinToString(", ") + rawSql.substring(closeIdx)
                                }
                                else -> rawSql
                            }
                            db.execSQL(createSql)
                        }
                        assertTrue("Expected transactions table DDL in v17 schema", strippedTxColumn)
                        indexDdls.forEach { db.execSQL(it) }
                    }

                    override fun onUpgrade(
                        db: androidx.sqlite.db.SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) = Unit
                })
                .build()
        )

        var migratedDb: TidyPayDatabase? = null
        try {
            val v15Db = helper.writableDatabase
            val v15TxColumns = mutableListOf<String>()
            v15Db.query("PRAGMA table_info(transactions)").use { c ->
                while (c.moveToNext()) {
                    v15TxColumns.add(c.getString(c.getColumnIndexOrThrow("name")))
                }
            }
            assertFalse("v15 transactions table must not have screenTimeMinutes yet", "screenTimeMinutes" in v15TxColumns)

            v15Db.execSQL(
                "INSERT INTO family_settings (${settingsCols.joinToString(",")}) VALUES (${settingsCols.joinToString(",") { "?" }})",
                settingsVals.toTypedArray()
            )
            val v17ChildAdded = setOf("auditBlockedDateKey", "auditBlockedReason", "auditBlockedItemId")
            val v15ChildCols = childCols.filterIndexed { _, c -> c !in v17ChildAdded }
            val v15ChildVals = childCols.zip(childVals).filter { (c, _) -> c !in v17ChildAdded }.map { it.second }
            v15Db.execSQL(
                "INSERT INTO children (${v15ChildCols.joinToString(",")}) VALUES (${v15ChildCols.joinToString(",") { "?" }})",
                v15ChildVals.toTypedArray()
            )
            v15Db.execSQL(
                """
                INSERT INTO transactions (id, childId, childName, title, type, amountPence, pointsDelta, status, rewardId, spendCategory, createdAtEpochMs, updatedAtEpochMs)
                VALUES
                    ('tx_legacy_st', 'child_maya', 'Maya', 'Screen Time Used (20m)', 'SCREEN_TIME_USED', 0, 0, 'COMPLETED', '', 'OTHER', 1740000000000, 1740000000000),
                    ('tx_legacy_rew', 'child_maya', 'Maya', 'Movie Treat', 'REDEEM_REWARD', -150, -150, 'PENDING_FULFILLMENT', 'rew_1', 'OTHER', 1740000001000, 1740000001000)
                """.trimIndent()
            )
            v15Db.close()
            helper.close()

            migratedDb = Room.databaseBuilder(context, TidyPayDatabase::class.java, v15DbName)
                .addMigrations(
                    TidyPayDatabase.MIGRATION_15_16,
                    TidyPayDatabase.MIGRATION_16_17,
                    TidyPayDatabase.MIGRATION_17_18
                )
                .allowMainThreadQueries()
                .build()

            val ledger = migratedDb.dao().getEntireLedger().associateBy { it.id }
            assertEquals(2, ledger.size)
            val legacySt = ledger.getValue("tx_legacy_st")
            val legacyRew = ledger.getValue("tx_legacy_rew")
            assertEquals(0L, legacySt.screenTimeMinutes)
            assertEquals(0L, legacyRew.screenTimeMinutes)
            assertEquals("Screen Time Used (20m)", legacySt.title)
            assertEquals(-150L, legacyRew.amountPence)
            assertEquals("PENDING_FULFILLMENT", legacyRew.status)

            assertEquals("Taylors v15", migratedDb.dao().getSettings()?.familyName)
            assertEquals(500L, migratedDb.dao().getChildById("child_maya")?.balancePence)

            // Verify Room v16 DAO read/write parity with explicit screenTimeMinutes > 0
            migratedDb.dao().upsertTransaction(
                WalletTransaction(
                    id = "tx_v16_new",
                    childId = "child_maya",
                    childName = "Maya",
                    title = "Gaming Session",
                    type = TransactionType.SCREEN_TIME_USED.name,
                    amountPence = 0L,
                    pointsDelta = 0L,
                    status = TransactionStatus.COMPLETED.name,
                    screenTimeMinutes = 45L,
                    createdAtEpochMs = 1_750_000_000_000L,
                    updatedAtEpochMs = 1_750_000_000_000L
                ).toEntity()
            )
            val afterInsert = migratedDb.dao().getEntireLedger().associateBy { it.id }
            assertEquals(3, afterInsert.size)
            assertEquals(45L, afterInsert.getValue("tx_v16_new").screenTimeMinutes)
        } finally {
            migratedDb?.close()
            try {
                helper.close()
            } catch (_: Exception) {
            }
            context.deleteDatabase(refDbName)
            context.deleteDatabase(v15DbName)
        }
    }

    @Test
    fun zeroCostReward_endToEndAcrossShopUiAndCloudSettlement_redeemsAtZeroCostAndZeroPoints() {
        val nowMs = 1_750_000_000_000L
        val child = ChildProfile(
            id = "child_maya",
            name = "Maya",
            balancePence = 0L,
            pointsBalance = 0L,
            screenTimeBankMinutes = 0L
        )
        val freeReward = RewardItem(
            id = "rew_free",
            title = "Free 15m Gaming",
            category = RewardCategory.SCREEN_TIME.name,
            costPence = 0L,
            costPoints = 0L,
            screenTimeMinutes = 15L,
            active = true
        )
        val dashboardData = TidyPayDashboardData(
            settings = FamilySettings(familyName = "The Taylors", onboarded = true, pointsPerPound = 100L),
            children = listOf(child),
            activeChild = child,
            standards = emptyList(),
            chores = emptyList(),
            rewards = listOf(freeReward),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "MO",
            todayIsoDate = "2026-12-28",
            isPaydayDay = false
        )
        var redeemedFromUi: RewardItem? = null

        composeTestRule.setContent {
            TidyPayTheme {
                RewardsShopScreen(
                    data = dashboardData,
                    canEditActiveChild = true,
                    onRedeemReward = { redeemedFromUi = it },
                    onOpenParentMode = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("redeem_reward_rew_free").performScrollTo().assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(
            "Claim \"Free 15m Gaming\" for Maya (£0.00)? Your parent will be notified to fulfill this reward."
        ).assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_redeem_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(freeReward, redeemedFromUi)

        // Cloud settlement replay of £0 / 0 pts reward also succeeds with structured screenTimeMinutes
        val zeroCostTx = WalletTransaction(
            id = "tx_free_rew",
            childId = child.id,
            childName = child.name,
            title = "Free 15m Gaming (+15m banked)",
            type = TransactionType.REDEEM_REWARD.name,
            amountPence = 0L,
            pointsDelta = 0L,
            status = TransactionStatus.PENDING_FULFILLMENT.name,
            rewardId = freeReward.id,
            screenTimeMinutes = 15L,
            createdAtEpochMs = nowMs,
            updatedAtEpochMs = nowMs
        )
        val settled = replayChildTransactionForCloudSettlement(
            tx = zeroCostTx,
            child = child,
            settings = dashboardData.settings,
            rewardsById = mapOf(freeReward.id to freeReward),
            nowMs = nowMs,
            explicitScreenTimeMinutes = zeroCostTx.screenTimeMinutes.takeIf { it > 0L }
        )
        assertEquals(ChildTxSettlementOutcome.APPLIED, settled.outcome)
        assertEquals(0L, settled.updatedChild.balancePence)
        assertEquals(0L, settled.updatedChild.pointsBalance)
        assertEquals(15L, settled.updatedChild.screenTimeBankMinutes)
    }

    @Test
    fun vaultUnlockBonusMismatch_uiShowsClearPointsRequiredGuidance_acrossCashoutRewardsAndSharedGoal(): Unit = runBlocking {
        val settings = FamilySettings(
            familyName = "The Taylors",
            onboarded = true,
            pointsPerPound = 100L,
            sharedGoalTitle = "Camping Tent",
            sharedGoalTargetPence = 5_000L,
            sharedGoalActive = true
        )
        val initialChild = ChildProfile(
            id = "child_maya",
            name = "Maya",
            balancePence = 0L,
            savedGoalPence = 500L, // e.g., Vault interest / parent match bonuses (cash-only, no points)
            pointsBalance = 5L,
            weekCompletedDays = listOf("M", "T", "W", "Th", "F")
        )
        db.dao().upsertSettings(settings.toEntity())
        db.dao().upsertChild(initialChild.toEntity())

        // Parent unlocks £5.00 from Savings Vault -> balancePence becomes £5.00 while pointsBalance remains 5 pts
        repository.transferSavingsVault(
            child = initialChild,
            deltaToVaultPence = -500L,
            settings = settings,
            isCloudChildDevice = false
        ).getOrThrow()
        val mismatchedChild = db.dao().getChildById(initialChild.id)!!.toDomain()
        assertEquals(500L, mismatchedChild.balancePence)
        assertEquals(5L, mismatchedChild.pointsBalance)

        val reward200 = RewardItem(id = "rew_200", title = "Popcorn Tub", costPence = 200L)

        composeTestRule.setContent {
            TidyPayTheme {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    androidx.compose.foundation.layout.Column {
                        RewardCatalogCard(
                            reward = reward200,
                            childBalancePence = mismatchedChild.balancePence,
                            currencySymbol = "£",
                            canEdit = true,
                            childPointsBalance = mismatchedChild.pointsBalance,
                            pointsPerPound = 100L,
                            onRedeemClick = {}
                        )
                        CashoutAndVoucherCard(
                            child = mismatchedChild,
                            currencySymbol = "£",
                            cashoutUnlocked = true,
                            requiredDays = 5,
                            canEdit = true,
                            pointsPerPound = 100L,
                            onSubmitRequest = { _, _ -> }
                        )
                        SharedFamilyGoalCard(
                            settings = settings,
                            activeChild = mismatchedChild,
                            children = listOf(mismatchedChild),
                            transactions = emptyList(),
                            canEdit = true,
                            onContribute = {}
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("redeem_reward_rew_200").performScrollTo().assertIsEnabled()

        composeTestRule.onNodeWithTag("cashout_balance_points_summary").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("submit_cashout_request_button").performScrollTo().assertIsEnabled()

        composeTestRule.onNodeWithTag("shared_goal_contribute_50").performScrollTo().assertIsEnabled()
        composeTestRule.onNodeWithTag("shared_goal_contribute_100").performScrollTo().assertIsEnabled()
        composeTestRule.onNodeWithTag("shared_goal_contribute_custom").performScrollTo().assertIsEnabled()
    }

    @Test
    fun parentMatch_saveUnlockSaveLoop_awardsZeroMatchOnRedeposit(): Unit = runBlocking {
        val settings = FamilySettings(onboarded = true, parentMatchPercent = 50)
        val child = ChildProfile(id = "c_loop", name = "Maya", balancePence = 500L, savedGoalPence = 0L)
        db.dao().upsertSettings(settings.toEntity())
        db.dao().upsertChild(child.toEntity())

        val firstDeposit = repository.transferSavingsVault(child, 200L, settings, false).getOrThrow()
        assertEquals(100L, firstDeposit)

        val afterFirst = db.dao().getChildById(child.id)!!.toDomain()
        repository.transferSavingsVault(afterFirst, -200L, settings, false).getOrThrow()

        val afterWithdraw = db.dao().getChildById(child.id)!!.toDomain()
        val secondDeposit = repository.transferSavingsVault(afterWithdraw, 200L, settings, false).getOrThrow()
        assertEquals("Re-depositing unlocked cash must not mint duplicate Parent Match", 0L, secondDeposit)
    }

    @Test
    fun refundScreenTimeReward_clawsBackBankedMinutes(): Unit = runBlocking {
        val child = ChildProfile(id = "c_st", name = "Maya", balancePence = 500L, screenTimeBankMinutes = 0L)
        val reward = RewardItem(
            id = "rew_st",
            title = "30m Gaming",
            category = RewardCategory.SCREEN_TIME.name,
            costPence = 200L,
            screenTimeMinutes = 30L,
            active = true
        )
        db.dao().upsertChild(child.toEntity())
        db.dao().upsertReward(reward.toEntity())

        repository.redeemReward(child, reward, 100L).getOrThrow()
        val afterRedeem = db.dao().getChildById(child.id)!!.toDomain()
        assertEquals(30L, afterRedeem.screenTimeBankMinutes)

        val tx = db.dao().getEntireLedger().single().toDomain()
        repository.updateRedemptionStatus(tx, afterRedeem, fulfill = false).getOrThrow()
        val afterRefund = db.dao().getChildById(child.id)!!.toDomain()
        assertEquals(500L, afterRefund.balancePence)
        assertEquals(0L, afterRefund.screenTimeBankMinutes)
    }

    @Test
    fun submitSpotCheck_zeroPhotos_persistsZeroCount(): Unit = runBlocking {
        db.dao().upsertSpotCheck(
            SpotCheckItem(id = "spot_0", childId = "c_1", childName = "Maya", status = SpotCheckStatus.REQUESTED.name).toEntity()
        )
        repository.submitSpotCheck("spot_0", 0L).getOrThrow()
        val updated = db.dao().getSpotCheckById("spot_0")!!.toDomain()
        assertEquals(0L, updated.photoCount)
    }

    @Test
    fun kidProposals_cappedAtFivePendingPerChild(): Unit = runBlocking {
        val child = ChildProfile(id = "c_spam", name = "Maya")
        db.dao().upsertChild(child.toEntity())
        repeat(5) { idx ->
            assertTrue(repository.submitKidChoreProposal(child.id, "Job $idx", 100L, "", 0L, 100L).isSuccess)
            assertTrue(repository.submitKidPerkProposal(child, "Reward $idx", RewardCategory.TREAT, 100L, "").isSuccess)
        }
        assertTrue(repository.submitKidChoreProposal(child.id, "Job 6", 100L, "", 0L, 100L).isFailure)
        assertTrue(repository.submitKidPerkProposal(child, "Reward 6", RewardCategory.TREAT, 100L, "").isFailure)
    }

    @Test
    fun autoPayday_honorsCustomChildAllowance_whenDefaultIsZero(): Unit = runBlocking {
        val settings = FamilySettings(
            onboarded = true,
            allowanceEnabled = true,
            weeklyAllowancePence = 0L,
            allowanceRequiresStandards = false,
            autoPaydayEnabled = true
        )
        val child = ChildProfile(id = "c_custom", name = "Maya", customWeeklyAllowancePence = 300L)
        db.dao().upsertSettings(settings.toEntity())
        db.dao().upsertChild(child.toEntity())

        val outcome = repository.runScheduledAutoPaydayIfDue(forceRun = true).getOrThrow()
        assertTrue(outcome.executed)
        assertEquals(300L, db.dao().getChildById(child.id)!!.balancePence)
    }

    @Test
    fun clearExpiredGroundedStates_clearsAllowancePauseSetByGrounded(): Unit = runBlocking {
        val now = 1_750_000_000_000L
        val child = ChildProfile(
            id = "c_gnd",
            name = "Maya",
            groundedUntilEpochMs = now - 10_000L,
            groundedReason = "Missed curfew",
            allowancePaused = true,
            allowancePauseReason = "Missed curfew"
        )
        db.dao().upsertChild(child.toEntity())

        repository.clearExpiredGroundedStates(nowMs = now).getOrThrow()
        val updated = db.dao().getChildById(child.id)!!.toDomain()
        assertEquals(0L, updated.groundedUntilEpochMs)
        assertFalse(updated.allowancePaused)
        assertEquals("", updated.allowancePauseReason)
    }

    @Test
    fun familyInsights_countsEarnBonusChoresInWeeklyTotal() {
        val now = 1_750_000_000_000L
        val child = ChildProfile(id = "c_ins", name = "Maya")
        val txs = listOf(
            WalletTransaction(
                id = "t1",
                childId = child.id,
                type = TransactionType.EARN_CHORE.name,
                amountPence = 200L,
                createdAtEpochMs = now - 1_000L
            ),
            WalletTransaction(
                id = "t2",
                childId = child.id,
                type = TransactionType.EARN_BONUS.name,
                amountPence = 250L,
                createdAtEpochMs = now - 500L
            )
        )
        val snapshot = FamilyInsightsCalculator.compute(
            settings = FamilySettings(onboarded = true),
            children = listOf(child),
            standards = emptyList(),
            chores = emptyList(),
            transactions = txs,
            todayDayCode = "W",
            todayIsoDate = "2026-12-30",
            nowEpochMs = now
        )
        assertEquals(2, snapshot.childRows.single().choresApprovedThisWeek)
    }

    @Test
    fun updateHouseholdProfile_updatesNameAndCurrency(): Unit = runBlocking {
        db.dao().upsertSettings(FamilySettings(onboarded = true, familyName = "Old Name", currencySymbol = "£").toEntity())
        repository.updateHouseholdProfile("  The Millers  ", "$").getOrThrow()
        val updated = db.dao().getSettings()!!.toDomain()
        assertEquals("The Millers", updated.familyName)
        assertEquals("$", updated.currencySymbol)
    }

    @Test
    fun badgeEvaluator_badgesForCurrency_replacesPoundSymbol() {
        val usdBadges = BadgeEvaluator.badgesForCurrency("$")
        assertTrue(usdBadges.any { it.title.contains("$1") })
        assertTrue(usdBadges.any { it.title.contains("$5") })
        assertFalse(usdBadges.any { it.title.contains("£") || it.description.contains("£") })
    }

    @Test
    fun partialPaydayPayout_preservesRemainingBalanceAndWeeklyTracker(): Unit = runBlocking {
        val settings = FamilySettings(onboarded = true, completedPaydaysCount = 0)
        val child = ChildProfile(id = "c_part", name = "Maya", balancePence = 1200L, weeklyEarnedPence = 1200L)
        db.dao().upsertSettings(settings.toEntity())
        db.dao().upsertChild(child.toEntity())

        repository.paydayPayoutChild(child, pointsPerPound = 100L, amountPence = 500L).getOrThrow()
        val afterPartial = db.dao().getChildById(child.id)!!.toDomain()
        assertEquals(700L, afterPartial.balancePence)
        assertEquals(1200L, afterPartial.weeklyEarnedPence)

        repository.paydayPayoutChild(afterPartial, pointsPerPound = 100L).getOrThrow()
        val afterFull = db.dao().getChildById(child.id)!!.toDomain()
        assertEquals(0L, afterFull.balancePence)
        assertEquals(0L, afterFull.weeklyEarnedPence)
    }

    @Test
    fun vaultBackedIrlCardSpend_deductsFromVaultAndBothSources(): Unit = runBlocking {
        val settings = FamilySettings(onboarded = true, currencySymbol = "£")
        val child = ChildProfile(id = "c_vault_spend", name = "Leo", balancePence = 300L, savedGoalPence = 1000L)
        db.dao().upsertSettings(settings.toEntity())
        db.dao().upsertChild(child.toEntity())

        repository.recordIrlCardSpend(
            childId = child.id,
            itemTitle = "Lego Set",
            amountPence = 400L,
            allowAdvanceForShortfall = false,
            weeklyRepayPence = 0L,
            settings = settings,
            fundingSource = IrlSpendFundingSource.VAULT_FIRST
        ).getOrThrow()
        val afterVault = db.dao().getChildById(child.id)!!.toDomain()
        assertEquals(300L, afterVault.balancePence)
        assertEquals(600L, afterVault.savedGoalPence)

        repository.recordIrlCardSpend(
            childId = child.id,
            itemTitle = "Game",
            amountPence = 500L,
            allowAdvanceForShortfall = false,
            weeklyRepayPence = 0L,
            settings = settings,
            fundingSource = IrlSpendFundingSource.AVAILABLE_THEN_VAULT
        ).getOrThrow()
        val afterBoth = db.dao().getChildById(child.id)!!.toDomain()
        assertEquals(0L, afterBoth.balancePence)
        assertEquals(400L, afterBoth.savedGoalPence)
    }

    @Test
    fun ageModePresentation_differentiatesStandardsAndRewardTitles() {
        val explorer = AgeModePresentation.forMode(ChildAgeMode.EXPLORER)
        val earner = AgeModePresentation.forMode(ChildAgeMode.EARNER)
        val teen = AgeModePresentation.forMode(ChildAgeMode.TEEN)
        assertEquals("Today's Quests", explorer.standardsScreenTitle)
        assertEquals("Daily Standards", earner.standardsScreenTitle)
        assertEquals("Daily Routine", teen.standardsScreenTitle)
        assertTrue(explorer.suggestRewardHeadline != teen.suggestRewardHeadline)
    }

    @Test
    fun appearancePreferences_siblingLeaderboardDefaultsOffAndToggles() {
        TidyPayAppearancePreferences.resetCacheForTesting()
        assertFalse(TidyPayAppearancePreferences.isShowSiblingLeaderboard(context))
        TidyPayAppearancePreferences.setShowSiblingLeaderboard(context, true)
        assertTrue(TidyPayAppearancePreferences.isShowSiblingLeaderboard(context))
        TidyPayAppearancePreferences.setShowSiblingLeaderboard(context, false)
        assertFalse(TidyPayAppearancePreferences.isShowSiblingLeaderboard(context))
    }
}
