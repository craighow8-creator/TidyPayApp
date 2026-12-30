package com.example

import android.content.Context
import android.database.sqlite.SQLiteOpenHelper
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuditStatus
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.RepositoryAuditOverrideAction
import com.example.data.RewardItem
import com.example.data.RolloverCalculator
import com.example.data.StandardPeriod
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayEconomics
import com.example.data.TidyPayRepository
import com.example.data.TransactionType
import com.example.data.VaultSnapshot
import com.example.data.VaultSnapshotSerializer
import com.example.data.toDomain
import com.example.data.toEntity
import com.example.notifications.SmartReminderEngine
import com.example.ui.TidyPayDashboardData
import com.example.ui.screens.DailyStandardsScreen
import com.example.ui.screens.EarnMoneyScreen
import com.example.ui.screens.ParentModeScreen
import com.example.ui.theme.TidyPayTheme
import kotlinx.coroutines.runBlocking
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
class AuditAndVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun sampleChild(
        id: String = "c_maya",
        name: String = "Maya",
        balancePence: Long = 1000L,
        pointsBalance: Long = 1000L,
        screenTimeBankMinutes: Long = 60L,
        currentStreakDays: Long = 4L,
        weekCompletedDays: List<String> = listOf("MON", "TUE", "WED", "THU", "FRI"),
        completedDateKeys: List<String> = emptyList()
    ) = ChildProfile(
        id = id,
        name = name,
        initial = name.first().uppercase(),
        avatarColorHex = "#5B4FE9",
        balancePence = balancePence,
        pointsBalance = pointsBalance,
        screenTimeBankMinutes = screenTimeBankMinutes,
        currentStreakDays = currentStreakDays,
        weekCompletedDays = weekCompletedDays,
        completedDateKeys = completedDateKeys
    )

    private fun sampleDashboard(
        child: ChildProfile = sampleChild(),
        standards: List<DailyStandard> = emptyList(),
        chores: List<ChoreJob> = emptyList(),
        todayIsoDate: String = "2026-12-28",
        todayDayCode: String = "MON"
    ) = TidyPayDashboardData(
        settings = FamilySettings(onboarded = true, familyName = "Patel"),
        children = listOf(child),
        activeChild = child,
        standards = standards,
        chores = chores,
        rewards = emptyList(),
        transactions = emptyList(),
        spotChecks = emptyList(),
        issues = emptyList(),
        behaviorPresets = emptyList(),
        notices = emptyList(),
        todayDayCode = todayDayCode,
        todayIsoDate = todayIsoDate,
        isPaydayDay = false
    )

    @Test
    fun migration16To17_preservesExistingRows_andDefaultsAuditAndPhotoProofColumns() = runBlocking {
        val refDbName = "ref_v17_${System.nanoTime()}.db"
        val v16DbName = "legacy_v16_${System.nanoTime()}.db"

        val refDb = Room.databaseBuilder(context, TidyPayDatabase::class.java, refDbName)
            .allowMainThreadQueries()
            .build()
        val tableDdls = mutableListOf<Pair<String, String>>()
        val indexDdls = mutableListOf<String>()
        val sqlDb = refDb.openHelper.writableDatabase
        sqlDb.query("SELECT name, type, sql FROM sqlite_master WHERE sql IS NOT NULL AND name NOT LIKE 'sqlite_%' AND name != 'android_metadata' AND name != 'room_master_table'")
            .use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(0)
                    val type = cursor.getString(1)
                    val ddl = cursor.getString(2)
                    if (type == "table") tableDdls.add(name to ddl)
                    else if (type == "index") indexDdls.add(ddl)
                }
            }

        val childCols = mutableListOf<String>()
        sqlDb.query("PRAGMA table_info(children)").use { c ->
            while (c.moveToNext()) childCols.add(c.getString(c.getColumnIndexOrThrow("name")))
        }
        val stdCols = mutableListOf<String>()
        sqlDb.query("PRAGMA table_info(daily_standards)").use { c ->
            while (c.moveToNext()) stdCols.add(c.getString(c.getColumnIndexOrThrow("name")))
        }
        val choreCols = mutableListOf<String>()
        sqlDb.query("PRAGMA table_info(chores)").use { c ->
            while (c.moveToNext()) choreCols.add(c.getString(c.getColumnIndexOrThrow("name")))
        }
        refDb.close()

        val v17ChildAdded = setOf("auditBlockedDateKey", "auditBlockedReason", "auditBlockedItemId")
        val v17StdAdded = setOf(
            "requiresPhotoProof", "auditStatus", "auditNote",
            "auditBeforeCapturedAtMs", "auditAfterCapturedAtMs",
            "auditLoggedAtMs", "auditDateKey", "auditPrevCompleted",
            "auditBeforeThumbId", "auditAfterThumbId", "progressDateKey"
        )
        val v17ChoreAdded = setOf(
            "requiresPhotoProof", "auditStatus", "auditNote",
            "auditBeforeCapturedAtMs", "auditAfterCapturedAtMs",
            "auditLoggedAtMs", "auditDateKey", "auditPrevStatus",
            "auditBeforeThumbId", "auditAfterThumbId"
        )

        fun stripColumns(ddl: String, colsToStrip: Set<String>): String {
            val openIdx = ddl.indexOf('(')
            val closeIdx = ddl.lastIndexOf(')')
            if (openIdx < 0 || closeIdx <= openIdx) return ddl
            val prefix = ddl.substring(0, openIdx + 1)
            val suffix = ddl.substring(closeIdx)
            val body = ddl.substring(openIdx + 1, closeIdx)
            val kept = body.split(",").map { it.trim() }.filter { part ->
                val colName = part.substringBefore(' ').trim('`', '"')
                colName !in colsToStrip
            }
            return prefix + kept.joinToString(", ") + suffix
        }

        val helper = object : SQLiteOpenHelper(context, v16DbName, null, 16) {
            override fun onCreate(db: android.database.sqlite.SQLiteDatabase) {
                tableDdls.forEach { (name, rawSql) ->
                    val sql = when (name) {
                        "children" -> stripColumns(rawSql, v17ChildAdded)
                        "daily_standards" -> stripColumns(rawSql, v17StdAdded)
                        "chores" -> stripColumns(rawSql, v17ChoreAdded)
                        else -> rawSql
                    }
                    db.execSQL(sql)
                }
                indexDdls.forEach { db.execSQL(it) }
            }

            override fun onUpgrade(db: android.database.sqlite.SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }

        var migratedDb: TidyPayDatabase? = null
        try {
            val v16 = helper.writableDatabase
            val legacyChildCols = childCols.filterNot { it in v17ChildAdded }
            val legacyChildVals: List<Any?> = legacyChildCols.map { col ->
                when (col) {
                    "id" -> "c_legacy"
                    "name" -> "Leo"
                    "initial" -> "L"
                    "avatarColorHex" -> "#5B4FE9"
                    "balancePence" -> 750L
                    "pointsBalance" -> 750L
                    "ageMode" -> "JUNIOR"
                    "payoutMode" -> "MANUAL"
                    "weekCompletedDays" -> "MON,TUE"
                    "excusedDayKey", "sickFreezeDateKey", "allowancePauseReason", "groundedReason",
                    "activeScreenSessionLabel", "goalTitle", "customAllowanceLabel" -> ""
                    else -> 0L
                }
            }
            v16.execSQL(
                "INSERT INTO children (${legacyChildCols.joinToString(",")}) VALUES (${legacyChildCols.joinToString(",") { "?" }})",
                legacyChildVals.toTypedArray()
            )

            val legacyStdCols = stdCols.filterNot { it in v17StdAdded }
            val legacyStdVals: List<Any?> = legacyStdCols.map { col ->
                when (col) {
                    "id" -> "std_legacy"
                    "childId" -> "c_legacy"
                    "title" -> "Make Bed"
                    "description", "flaggedNote", "lastCompletedDate", "stepsJson" -> ""
                    "period" -> StandardPeriod.MORNING.name
                    "activeDaysMask" -> 127
                    "completedToday" -> 1L
                    else -> 0L
                }
            }
            v16.execSQL(
                "INSERT INTO daily_standards (${legacyStdCols.joinToString(",")}) VALUES (${legacyStdCols.joinToString(",") { "?" }})",
                legacyStdVals.toTypedArray()
            )

            val legacyChoreCols = choreCols.filterNot { it in v17ChoreAdded }
            val legacyChoreVals: List<Any?> = legacyChoreCols.map { col ->
                when (col) {
                    "id" -> "ch_legacy"
                    "title" -> "Empty Dishwasher"
                    "description", "claimedByChildId", "assignedChildId", "lastCompletedByChildId",
                    "lastFeedbackNote", "stepsJson", "rotationChildIds", "proposedByChildId",
                    "capabilityTag" -> ""
                    "category" -> "KITCHEN"
                    "rewardType" -> "CASH"
                    "scheduleType" -> "ANYTIME"
                    "status" -> ChoreStatus.AWAITING_APPROVAL.name
                    "rewardPence" -> 200L
                    "activeDaysMask" -> 127
                    else -> 0L
                }
            }
            v16.execSQL(
                "INSERT INTO chores (${legacyChoreCols.joinToString(",")}) VALUES (${legacyChoreCols.joinToString(",") { "?" }})",
                legacyChoreVals.toTypedArray()
            )
            v16.close()
            helper.close()

            migratedDb = Room.databaseBuilder(context, TidyPayDatabase::class.java, v16DbName)
                .addMigrations(TidyPayDatabase.MIGRATION_16_17, TidyPayDatabase.MIGRATION_17_18)
                .allowMainThreadQueries()
                .build()

            val child = migratedDb.dao().getChildById("c_legacy")!!.toDomain()
            assertEquals("Leo", child.name)
            assertEquals(750L, child.balancePence)
            assertEquals("", child.auditBlockedDateKey)
            assertEquals("", child.auditBlockedReason)
            assertEquals("", child.auditBlockedItemId)

            val std = migratedDb.dao().getStandardById("std_legacy")!!.toDomain()
            assertEquals("Make Bed", std.title)
            assertTrue(std.completedToday)
            assertFalse(std.requiresPhotoProof)
            assertEquals(AuditStatus.NONE, std.auditStatusEnum)
            assertFalse(std.auditPrevCompleted)

            val chore = migratedDb.dao().getChoreById("ch_legacy")!!.toDomain()
            assertEquals("Empty Dishwasher", chore.title)
            assertEquals(ChoreStatus.AWAITING_APPROVAL, chore.statusEnum)
            assertFalse(chore.requiresPhotoProof)
            assertEquals(AuditStatus.NONE, chore.auditStatusEnum)
            assertEquals("", chore.auditPrevStatus)
        } finally {
            migratedDb?.close()
            try {
                helper.close()
            } catch (_: Exception) {
            }
            context.deleteDatabase(refDbName)
            context.deleteDatabase(v16DbName)
        }
    }

    @Test
    fun vaultSnapshotSerializer_roundTripsAuditAndPhotoProofFields() {
        val child = sampleChild().copy(
            auditBlockedDateKey = "2026-12-28",
            auditBlockedReason = "Floor still dusty",
            auditBlockedItemId = "std_1"
        )
        val std = DailyStandard(
            id = "std_1",
            childId = child.id,
            title = "Tidy Bedroom",
            requiresPhotoProof = true,
            auditStatus = AuditStatus.FAILED.name,
            auditNote = "Items left under bed",
            auditBeforeCapturedAtMs = 1_750_000_000_000L,
            auditAfterCapturedAtMs = 1_750_000_060_000L,
            auditLoggedAtMs = 1_750_000_065_000L,
            auditDateKey = "2026-12-28",
            auditPrevCompleted = true,
            auditBeforeThumbId = "audit_standard_std_1_before",
            auditAfterThumbId = "audit_standard_std_1_after"
        )
        val chore = ChoreJob(
            id = "ch_1",
            title = "Wipe Counters",
            requiresPhotoProof = true,
            auditStatus = AuditStatus.FAILED.name,
            auditNote = "Sticky patch",
            auditBeforeCapturedAtMs = 1_750_000_100_000L,
            auditAfterCapturedAtMs = 1_750_000_160_000L,
            auditLoggedAtMs = 1_750_000_165_000L,
            auditDateKey = "2026-12-28",
            auditPrevStatus = ChoreStatus.AWAITING_APPROVAL.name,
            auditBeforeThumbId = "audit_chore_ch_1_before",
            auditAfterThumbId = "audit_chore_ch_1_after"
        )

        val json = VaultSnapshotSerializer.toJson(
            VaultSnapshot(
                exportedAtEpochMs = 1_750_000_200_000L,
                settings = FamilySettings(onboarded = true, familyName = "Patel"),
                children = listOf(child),
                standards = listOf(std),
                chores = listOf(chore),
                rewards = emptyList(),
                transactions = emptyList(),
                spotChecks = emptyList(),
                issues = emptyList(),
                behaviorPresets = emptyList(),
                notices = emptyList()
            )
        )
        val restored = VaultSnapshotSerializer.fromJson(json).getOrThrow()
        assertEquals("2026-12-28", restored.children.single().auditBlockedDateKey)
        assertEquals("Floor still dusty", restored.children.single().auditBlockedReason)
        assertEquals("std_1", restored.children.single().auditBlockedItemId)
        val rStd = restored.standards.single()
        assertTrue(rStd.requiresPhotoProof)
        assertEquals(AuditStatus.FAILED, rStd.auditStatusEnum)
        assertEquals("audit_standard_std_1_before", rStd.auditBeforeThumbId)
        assertTrue(rStd.auditPrevCompleted)
        val rChore = restored.chores.single()
        assertTrue(rChore.requiresPhotoProof)
        assertEquals(AuditStatus.FAILED, rChore.auditStatusEnum)
        assertEquals(ChoreStatus.AWAITING_APPROVAL.name, rChore.auditPrevStatus)
    }

    @Test
    fun smartReminderEngine_buildsStandardCompletedAlertCopy() {
        val copy = SmartReminderEngine.buildStandardCompletedAlert(
            childName = "Maya",
            standardTitle = "Brush Teeth",
            periodLabel = "MORNING"
        )
        assertEquals("Awaiting Sign-Off: Maya", copy.title)
        assertTrue(copy.body.contains("Brush Teeth"))
        assertTrue(copy.body.contains("Morning"))
        assertTrue(copy.body.contains("Admin HQ"))
    }

    @Test
    fun adminHqInbox_showsAwaitingSignOffInsteadOfAllCaughtUp() {
        val child = sampleChild()
        val unverifiedDoneStd = DailyStandard(
            id = "std_brush",
            childId = child.id,
            title = "Brush Teeth",
            period = StandardPeriod.MORNING.name,
            completedToday = true,
            verifiedByParent = false
        )
        val data = sampleDashboard(child = child, standards = listOf(unverifiedDoneStd))
        val proofStore = LocalProofStore(context)

        composeRule.setContent {
            TidyPayTheme {
                ParentModeScreen(
                    data = data,
                    deviceOwnerChildId = child.id,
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

        composeRule.onNodeWithTag("inbox_awaiting_signoff_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("inbox_awaiting_signoff_badge").assertIsDisplayed()
        composeRule.onAllNodesWithText("All caught up").assertCountEquals(0)
        // Verify redesigned Admin HQ top bar removed helper text, keeps Lock, and Family houses View as child
        composeRule.onAllNodesWithText("Or long-press avatar").assertCountEquals(0)
        composeRule.onNodeWithTag("exit_parent_mode_button").assertIsDisplayed()
        composeRule.onNodeWithTag("parent_tab_family").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_view_as_child_button").assertIsDisplayed()
    }

    @Test
    fun dailyStandardsAndEarnMoneyScreens_haveNoGalleryUploadButtons() {
        val child = sampleChild()
        val std = DailyStandard(
            id = "std_1",
            childId = child.id,
            title = "Make Bed",
            requiresPhotoProof = true
        )
        val chore = ChoreJob(
            id = "ch_1",
            title = "Vacuum Lounge",
            status = ChoreStatus.CLAIMED.name,
            claimedByChildId = child.id,
            assignedChildId = child.id,
            requiresPhotoProof = true
        )
        val data = sampleDashboard(child = child, standards = listOf(std), chores = listOf(chore))
        val proofStore = LocalProofStore(context)

        composeRule.setContent {
            TidyPayTheme {
                DailyStandardsScreen(
                    data = data,
                    canEdit = true,
                    proofStore = proofStore,
                    proofVersion = 0,
                    onProofUpdated = {},
                    onBack = {},
                    onToggleStandard = {},
                    onCompleteAllToday = {}
                )
            }
        }
        composeRule.onAllNodesWithText("Gallery").assertCountEquals(0)
        composeRule.onAllNodesWithText("Pick").assertCountEquals(0)
    }

    @Test
    fun earnMoneyScreen_hasNoGalleryUploadButtons() {
        val child = sampleChild()
        val chore = ChoreJob(
            id = "ch_1",
            title = "Vacuum Lounge",
            status = ChoreStatus.CLAIMED.name,
            claimedByChildId = child.id,
            assignedChildId = child.id,
            requiresPhotoProof = true
        )
        val data = sampleDashboard(child = child, chores = listOf(chore))
        val proofStore = LocalProofStore(context)

        composeRule.setContent {
            TidyPayTheme {
                EarnMoneyScreen(
                    data = data,
                    canEditActiveChild = true,
                    proofStore = proofStore,
                    proofVersion = 0,
                    onBackClick = {},
                    onClaimChore = {},
                    onReleaseChore = {},
                    onSubmitChoreForApproval = {},
                    onChorePhotoAttached = { _, _ -> }
                )
            }
        }
        composeRule.onAllNodesWithText("Gallery").assertCountEquals(0)
        composeRule.onAllNodesWithText("Pick").assertCountEquals(0)
    }

    @Test
    fun auditFailure_blocksRewardsCashoutAndScreenTime_andAdminOverrideRestoresWithIdempotentBonus() = runBlocking {
        val dbName = "audit_flow_${System.nanoTime()}.db"
        val db = Room.databaseBuilder(context, TidyPayDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = TidyPayRepository(context, db)
            val todayIso = RolloverCalculator.formatIsoDateKey(System.currentTimeMillis())
            val todayDayCode = TidyPayEconomics.computeTodayDayCode()
            val child = sampleChild(
                id = "c_maya",
                balancePence = 1000L,
                pointsBalance = 1000L,
                screenTimeBankMinutes = 60L,
                currentStreakDays = 3L,
                weekCompletedDays = listOf(todayDayCode),
                completedDateKeys = listOf(todayIso)
            )
            val std = DailyStandard(
                id = "std_room",
                childId = child.id,
                title = "Tidy Room",
                completedToday = true,
                verifiedByParent = true,
                requiresPhotoProof = true
            )
            val reward = RewardItem(
                id = "rew_treat",
                title = "Ice Cream",
                costPence = 200L,
                costPoints = 200L
            )
            db.dao().upsertChild(child.toEntity())
            db.dao().upsertStandard(std.toEntity())
            db.dao().upsertReward(reward.toEntity())

            // 1. Log audit failure with live Before/After timestamps
            val failResult = repo.logStandardAuditFailure(
                standardId = std.id,
                note = "Clothes shoved under bed",
                beforeCapturedAtMs = 1_750_000_000_000L,
                afterCapturedAtMs = 1_750_000_060_000L,
                beforeThumbId = "audit_standard_std_room_before",
                afterThumbId = "audit_standard_std_room_after",
                todayIso = todayIso,
                todayDayCode = todayDayCode
            )
            assertTrue(failResult.isSuccess)

            val blockedChild = db.dao().getChildById(child.id)!!.toDomain()
            assertTrue(blockedChild.isAuditBlockedOn(todayIso))
            assertFalse(blockedChild.weekCompletedDays.contains(todayDayCode))
            assertEquals(2L, blockedChild.currentStreakDays)
            val failedStd = db.dao().getStandardById(std.id)!!.toDomain()
            assertEquals(AuditStatus.FAILED, failedStd.auditStatusEnum)
            assertFalse(failedStd.completedToday)
            assertTrue(failedStd.auditPrevCompleted)

            // 2. Hard unlock block rejects Rewards, cashouts, and screen-time sessions
            assertTrue(repo.redeemReward(blockedChild, reward, 100L).isFailure)
            assertTrue(repo.requestCashoutOrVoucher(blockedChild, "Cashout", 200L, 100L).isFailure)
            assertTrue(repo.startScreenTimeSession(blockedChild.id, 15L, "Tablet").isFailure)

            // 3. Admin Override with ISSUE_BONUS restores streak, Star Day, unlock, and credits deterministic bonus once
            val override1 = repo.overrideAuditFailure(
                itemType = "standard",
                itemId = std.id,
                action = RepositoryAuditOverrideAction.ISSUE_BONUS,
                bonusPence = 100L,
                bonusPoints = 50L,
                note = "Great recovery",
                todayIso = todayIso,
                todayDayCode = todayDayCode
            )
            assertTrue(override1.isSuccess)

            val restoredChild = db.dao().getChildById(child.id)!!.toDomain()
            assertFalse(restoredChild.isAuditBlockedOn(todayIso))
            assertTrue(restoredChild.weekCompletedDays.contains(todayDayCode))
            assertEquals(3L, restoredChild.currentStreakDays)
            assertEquals(1100L, restoredChild.balancePence)
            assertEquals(1050L, restoredChild.pointsBalance)

            // Re-running the same ISSUE_BONUS override must not double-credit the bonus transaction
            val override2 = repo.overrideAuditFailure(
                itemType = "standard",
                itemId = std.id,
                action = RepositoryAuditOverrideAction.ISSUE_BONUS,
                bonusPence = 100L,
                bonusPoints = 50L,
                note = "Duplicate tap",
                todayIso = todayIso,
                todayDayCode = todayDayCode
            )
            assertTrue(override2.isSuccess)
            val afterDupChild = db.dao().getChildById(child.id)!!.toDomain()
            assertEquals(1100L, afterDupChild.balancePence)
            assertEquals(1050L, afterDupChild.pointsBalance)
            val bonusTxs = db.dao().getEntireLedger().filter {
                it.type == TransactionType.BEHAVIOR_BONUS.name || it.type == TransactionType.EARN_BONUS.name || it.title.contains("Override Bonus")
            }
            assertEquals(1, bonusTxs.size)

            // 4. Rewards & screen-time unlock work again immediately
            assertTrue(repo.redeemReward(afterDupChild, reward, 100L).isSuccess)
            assertTrue(repo.startScreenTimeSession(afterDupChild.id, 15L, "Tablet").isSuccess)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }
}
