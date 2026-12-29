package com.example

import android.content.Context
import android.database.sqlite.SQLiteOpenHelper
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuditStatus
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.DailyStandard
import com.example.data.DeviceRole
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.RolloverCalculator
import com.example.data.StandardPeriod
import com.example.data.StandardTaskState
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.cloud.CloudHouseholdSyncEngine
import com.example.data.cloud.mergeRemoteSnapshotSafely
import com.example.data.toDomain
import com.example.data.toEntity
import com.example.ui.ColdStartParentRoute
import com.example.ui.TidyPayViewModel
import com.example.ui.UiState
import com.example.ui.resolveColdStartParentMode
import com.example.ui.resolveColdStartRoute
import com.example.ui.theme.ParentLockTimeout
import com.example.ui.theme.TidyPayAppearancePreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
import java.util.UUID

/**
 * End-to-end regression tests for:
 * 1. Parent cold-start routing directly to Admin HQ (never flashing/landing on child dashboard).
 * 2. Stabilized single-emission startup state for Today's Focus on new-day rollover (no flicker).
 * 3. Clean date-keyed new-day reset (no yesterday completions leaking into today on parent or child).
 * 4. Completing & Parent-Audit verifying/overriding "Brush teeth & bedtime routine" with time-gates & Cloud Sync.
 * 5. Room v17 -> v18 migration preserving rows and defaulting progressDateKey = "".
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupRolloverAndSyncRegressionTest {

    private lateinit var context: Context
    private lateinit var db: TidyPayDatabase
    private lateinit var repo: TidyPayRepository
    private lateinit var proofStore: LocalProofStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(CloudHouseholdSyncEngine.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, TidyPayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = TidyPayRepository(context, db)
        proofStore = LocalProofStore(context)
        proofStore.setDeviceOwnerChildId("")
        proofStore.setLastSelectedChildId("")
        proofStore.setCloudDisconnected(false)
    }

    @After
    fun tearDown() {
        db.close()
        context.getSharedPreferences(CloudHouseholdSyncEngine.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private suspend fun awaitFirstSuccess(vm: TidyPayViewModel): UiState.Success<com.example.ui.TidyPayDashboardData> {
        return withTimeout(5_000L) {
            vm.uiState.first { state ->
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                state is UiState.Success
            } as UiState.Success
        }
    }

    @Test
    fun parentColdStart_routesDirectlyToParentLockGate_whileChildAndFreshDevicesStayOnChildFlow() = runBlocking {
        // Pure routing truth table
        val parentSettings = FamilySettings(onboarded = true, deviceRole = DeviceRole.PARENT_HUB.name)
        assertTrue(resolveColdStartParentMode(parentSettings, hasChildren = true, isCloudChildDevice = false, deviceOwnerChildId = ""))
        assertFalse(resolveColdStartParentMode(parentSettings, hasChildren = false, isCloudChildDevice = false, deviceOwnerChildId = ""))
        assertFalse(resolveColdStartParentMode(FamilySettings(onboarded = false), hasChildren = true, isCloudChildDevice = false, deviceOwnerChildId = ""))
        assertFalse(resolveColdStartParentMode(parentSettings, hasChildren = true, isCloudChildDevice = true, deviceOwnerChildId = ""))
        assertFalse(resolveColdStartParentMode(parentSettings.copy(deviceRole = DeviceRole.LINKED_CHILD.name), hasChildren = true, isCloudChildDevice = false, deviceOwnerChildId = ""))
        assertFalse(resolveColdStartParentMode(parentSettings, hasChildren = true, isCloudChildDevice = false, deviceOwnerChildId = "child_anna"))

        // Mandatory Parent Lock Gate cold-start routing
        assertEquals(
            ColdStartParentRoute.PARENT_LOCK_GATE,
            resolveColdStartRoute(
                settings = parentSettings,
                hasChildren = true,
                isCloudChildDevice = false,
                deviceOwnerChildId = "",
                lockPolicy = ParentLockTimeout.EVERY_LAUNCH,
                lastParentActivityEpochMs = System.currentTimeMillis()
            )
        )
        assertEquals(
            ColdStartParentRoute.ADMIN_HQ_UNLOCKED,
            resolveColdStartRoute(
                settings = parentSettings,
                hasChildren = true,
                isCloudChildDevice = false,
                deviceOwnerChildId = "",
                lockPolicy = ParentLockTimeout.FIVE_MINUTES,
                lastParentActivityEpochMs = 100_000L,
                nowMs = 160_000L
            )
        )
        assertEquals(
            ColdStartParentRoute.PARENT_LOCK_GATE,
            resolveColdStartRoute(
                settings = parentSettings,
                hasChildren = true,
                isCloudChildDevice = false,
                deviceOwnerChildId = "",
                lockPolicy = ParentLockTimeout.FIVE_MINUTES,
                lastParentActivityEpochMs = 100_000L,
                nowMs = 450_000L
            )
        )

        // Full ViewModel cold-start test: onboarded parent device with Anna launches into Parent Lock Gate (never Child Home, never unlocked Admin HQ)
        TidyPayAppearancePreferences.setParentLockTimeout(context, ParentLockTimeout.EVERY_LAUNCH)
        TidyPayAppearancePreferences.clearParentSession(context)
        val todayIso = RolloverCalculator.formatIsoDateKey()
        db.dao().upsertSettings(
            parentSettings.copy(
                familyName = "Anna's Family",
                lastDailyResetDate = todayIso,
                lastWeeklyResetKey = RolloverCalculator.formatIsoWeekKey()
            ).toEntity()
        )
        db.dao().upsertChild(
            ChildProfile(id = "child_anna", name = "Anna", initial = "A", ageMode = ChildAgeMode.EARNER.name).toEntity()
        )

        val vm = TidyPayViewModel(repo, proofStore, context)
        val firstSuccess = awaitFirstSuccess(vm)
        assertTrue("Parent device must present Parent Lock Gate on cold start", vm.isParentLockGateVisible.value)
        assertFalse("Parent device must NOT enter Admin HQ unlocked on cold start", vm.isParentMode.value)
        assertEquals("Anna", firstSuccess.data.activeChild?.name)

        // Unlocking opens Admin HQ cleanly
        vm.unlockParentModeBiometric()
        assertFalse(vm.isParentLockGateVisible.value)
        assertTrue(vm.isParentMode.value)

        // Parent explicitly taps "View as Anna" / "Hand Back" -> leaves Admin HQ & clears session
        vm.lockParentMode()
        assertFalse(vm.isParentMode.value)
        assertFalse(vm.isParentLockGateVisible.value)
    }

    @Test
    fun newDayRollover_stabilizesBeforeFirstSuccessEmission_withZeroStaleDoneFlicker() = runBlocking {
        val yesterdayIso = RolloverCalculator.formatYesterdayIsoDateKey()
        val yesterdayMs = System.currentTimeMillis() - 86_400_000L
        val todayIso = RolloverCalculator.formatIsoDateKey()

        db.dao().upsertSettings(
            FamilySettings(
                familyName = "Anna's Family",
                onboarded = true,
                deviceRole = DeviceRole.PARENT_HUB.name,
                lastDailyResetDate = yesterdayIso,
                lastWeeklyResetKey = RolloverCalculator.formatIsoWeekKey()
            ).toEntity()
        )
        db.dao().upsertChild(
            ChildProfile(
                id = "child_anna",
                name = "Anna",
                initial = "A",
                ageMode = ChildAgeMode.EARNER.name,
                weeklyEarnedPence = 0L,
                weekCompletedDays = emptyList()
            ).toEntity()
        )
        // Yesterday's standards still marked Done on disk before launch
        db.dao().upsertStandards(
            listOf(
                DailyStandard(
                    id = "std_bed",
                    childId = "child_anna",
                    title = "Make bed & tidy bedroom",
                    period = StandardPeriod.MORNING.name,
                    completedToday = true,
                    verifiedByParent = true,
                    sortOrder = 1L,
                    progressDateKey = yesterdayIso,
                    updatedAtEpochMs = yesterdayMs
                ).toEntity(),
                DailyStandard(
                    id = "std_plate",
                    childId = "child_anna",
                    title = "Clear plate & tidy living area",
                    period = StandardPeriod.AFTER_SCHOOL.name,
                    completedToday = true,
                    verifiedByParent = false,
                    sortOrder = 2L,
                    progressDateKey = yesterdayIso,
                    updatedAtEpochMs = yesterdayMs
                ).toEntity(),
                DailyStandard(
                    id = "std_teeth",
                    childId = "child_anna",
                    title = "Brush teeth & bedtime routine",
                    period = StandardPeriod.EVENING.name,
                    completedToday = false,
                    sortOrder = 3L,
                    progressDateKey = yesterdayIso,
                    updatedAtEpochMs = yesterdayMs
                ).toEntity()
            )
        )

        val vm = TidyPayViewModel(repo, proofStore, context)
        val observedSuccessEmissions = mutableListOf<List<Pair<String, Boolean>>>()
        val collector = launch {
            vm.uiState.collect { state ->
                if (state is UiState.Success) {
                    observedSuccessEmissions += state.data.standards.map { it.id to it.completedToday }
                }
            }
        }

        val firstSuccess = awaitFirstSuccess(vm)
        delay(250)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        collector.cancel()

        assertTrue("Expected at least one stabilized Success emission", observedSuccessEmissions.isNotEmpty())
        // Every single emitted Success snapshot (including the VERY FIRST one!) must show all tasks reset for today
        observedSuccessEmissions.forEach { snapshot ->
            assertEquals(
                listOf("std_bed" to false, "std_plate" to false, "std_teeth" to false),
                snapshot
            )
        }
        assertEquals(todayIso, firstSuccess.data.settings.lastDailyResetDate)
        assertTrue(firstSuccess.data.standards.all { !it.completedToday })
        val resetById = firstSuccess.data.standards.associateBy { it.id }
        assertEquals(todayIso, resetById["std_bed"]?.progressDateKey)
        assertEquals(todayIso, resetById["std_plate"]?.progressDateKey)
    }

    @Test
    fun childDeviceNewDay_andStaleRemoteDocs_neverLeakYesterdayCompletionsIntoToday() = runBlocking {
        val yesterdayIso = RolloverCalculator.formatYesterdayIsoDateKey()
        val todayIso = RolloverCalculator.formatIsoDateKey()
        val yesterdayMs = System.currentTimeMillis() - 86_400_000L

        // Verify pure normalization handles both explicit progressDateKey and legacy blank progressDateKey
        val explicitStale = DailyStandard(
            id = "s1", childId = "c1", title = "Make bed",
            completedToday = true, verifiedByParent = true,
            progressDateKey = yesterdayIso, updatedAtEpochMs = System.currentTimeMillis()
        )
        val legacyStale = DailyStandard(
            id = "s2", childId = "c1", title = "Clear plate",
            completedToday = true, progressDateKey = "",
            updatedAtEpochMs = yesterdayMs
        )
        val completedToday = DailyStandard(
            id = "s3", childId = "c1", title = "Brush teeth",
            completedToday = true, progressDateKey = todayIso,
            updatedAtEpochMs = System.currentTimeMillis()
        )

        assertFalse(explicitStale.normalizedForActiveDate(todayIso).completedToday)
        assertEquals(todayIso, explicitStale.normalizedForActiveDate(todayIso).progressDateKey)
        assertFalse(legacyStale.normalizedForActiveDate(todayIso).completedToday)
        assertTrue(completedToday.normalizedForActiveDate(todayIso).completedToday)

        // RolloverCalculator resets stale standards EVEN IF lastDailyResetDate already equals todayIso
        val sameDayPlan = RolloverCalculator.computeRolloverPlan(
            settings = FamilySettings(onboarded = true, lastDailyResetDate = todayIso, lastWeeklyResetKey = RolloverCalculator.formatIsoWeekKey()),
            children = listOf(ChildProfile(id = "c1", name = "Anna")),
            standards = listOf(explicitStale, legacyStale, completedToday),
            chores = emptyList(),
            todayDateKey = todayIso,
            yesterdayDateKey = yesterdayIso,
            currentWeekKey = RolloverCalculator.formatIsoWeekKey()
        )
        assertEquals(setOf("s1", "s2"), sameDayPlan.standardsToResetIds.toSet())

        // On a linked child device (which doesn't run parent rollover), uiState still normalizes yesterday's tasks cleanly
        db.dao().upsertSettings(
            FamilySettings(
                familyName = "Anna's Family",
                onboarded = true,
                deviceRole = DeviceRole.LINKED_CHILD.name,
                lastDailyResetDate = yesterdayIso
            ).toEntity()
        )
        db.dao().upsertChild(ChildProfile(id = "child_anna", name = "Anna", initial = "A").toEntity())
        db.dao().upsertStandards(
            listOf(
                explicitStale.copy(childId = "child_anna").toEntity(),
                legacyStale.copy(childId = "child_anna").toEntity()
            )
        )

        val childVm = TidyPayViewModel(repo, proofStore, context)
        val firstSuccess = awaitFirstSuccess(childVm)
        assertFalse("Linked child device must stay in child view", childVm.isParentMode.value)
        assertTrue(
            "Child device must never display yesterday's completed standards as Done today",
            firstSuccess.data.standards.all { !it.completedToday }
        )
    }

    @Test
    fun bedtimeRoutine_respectsChildTimeGate_butAllowsParentAuditVerifyAndOverrideWithoutReverting() = runBlocking {
        val todayIso = RolloverCalculator.formatIsoDateKey()
        val nowMs = System.currentTimeMillis()
        val child = ChildProfile(
            id = "child_anna",
            name = "Anna",
            initial = "A",
            ageMode = ChildAgeMode.EARNER.name,
            auditBlockedDateKey = todayIso,
            auditBlockedReason = "Teeth not brushed",
            auditBlockedItemId = "std_bedtime"
        )
        val bedtime = DailyStandard(
            id = "std_bedtime",
            childId = child.id,
            title = "Brush teeth & bedtime routine",
            period = StandardPeriod.EVENING.name,
            completedToday = false,
            auditStatus = AuditStatus.FAILED.name,
            auditNote = "Teeth not brushed",
            auditDateKey = todayIso,
            progressDateKey = todayIso,
            updatedAtEpochMs = nowMs + 60_000L // simulate remote clock slightly ahead
        )
        db.dao().upsertSettings(
            FamilySettings(
                familyName = "Anna's Family",
                onboarded = true,
                deviceRole = DeviceRole.PARENT_HUB.name,
                lastDailyResetDate = todayIso,
                lastWeeklyResetKey = RolloverCalculator.formatIsoWeekKey()
            ).toEntity()
        )
        db.dao().upsertChild(child.toEntity())
        db.dao().upsertStandard(bedtime.toEntity())

        val vm = TidyPayViewModel(repo, proofStore, context)
        awaitFirstSuccess(vm)

        // 1) At 14:00 (840m), EVENING bedtime routine is time-gated for child taps (surfaces message, doesn't silently flip)
        vm.refreshLocalClock(minuteOfDay = 14 * 60)
        delay(120)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        vm.setStandardState(bedtime, StandardTaskState.COMPLETED, listOf(bedtime))
        delay(120)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertFalse(db.dao().getStandardById(bedtime.id)!!.completedToday)
        assertTrue(
            "Expected time-gate inline message, got: ${vm.snackbarMessage.value}",
            vm.snackbarMessage.value.orEmpty().contains("Unlocks at", ignoreCase = true)
        )

        // 2) Even at 14:00, Parent Audit Verify checkmark ALWAYS works regardless of child time-gate
        //    AND clears AuditStatus.FAILED + child's auditBlockedDateKey!
        vm.verifyOrFlagStandard(
            standard = bedtime,
            completedToday = true,
            verifiedByParent = true,
            flaggedNote = ""
        )
        repeat(20) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (db.dao().getStandardById(bedtime.id)?.verifiedByParent == true) return@repeat
            delay(25)
        }
        val afterParentVerify = db.dao().getStandardById(bedtime.id)!!.toDomain()
        assertTrue("Parent verify must persist completedToday", afterParentVerify.completedToday)
        assertTrue("Parent verify must persist verifiedByParent", afterParentVerify.verifiedByParent)
        assertEquals(AuditStatus.OVERRIDDEN_APPROVED.name, afterParentVerify.auditStatus)
        assertEquals(todayIso, afterParentVerify.progressDateKey)
        assertTrue(afterParentVerify.updatedAtEpochMs > bedtime.updatedAtEpochMs)
        assertEquals("", db.dao().getChildById(child.id)!!.auditBlockedDateKey)

        // 3) Stale remote snapshot arrives with NOT_STARTED / FAILED -> must NOT revert Parent Verify
        val merged = mergeRemoteSnapshotSafely(
            collection = "standards",
            remoteItems = listOf(bedtime),
            localItems = listOf(afterParentVerify),
            remoteKnownIds = setOf(bedtime.id),
            remoteKnownUpdatedAt = mapOf("standards/${bedtime.id}" to bedtime.updatedAtEpochMs),
            lastCloudSyncEpochMs = bedtime.updatedAtEpochMs,
            pendingTombstones = emptyMap(),
            idOf = { it.id },
            updatedAtOf = { it.updatedAtEpochMs },
            canLocalCreateInCollection = true,
            canLocalUpdateItem = { true }
        )
        assertTrue(merged.single().completedToday)
        assertTrue(merged.single().verifiedByParent)
        assertEquals(AuditStatus.OVERRIDDEN_APPROVED.name, merged.single().auditStatus)

        // 4) At 20:00 (1200m), child can complete bedtime routine cleanly without reverting
        val freshNotStarted = afterParentVerify.copy(
            completedToday = false,
            inProgressToday = false,
            verifiedByParent = false,
            auditStatus = AuditStatus.NONE.name
        )
        db.dao().upsertStandard(freshNotStarted.toEntity())
        vm.refreshLocalClock(minuteOfDay = 20 * 60)
        delay(120)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        vm.setStandardState(freshNotStarted, StandardTaskState.COMPLETED, listOf(freshNotStarted))
        repeat(20) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (db.dao().getStandardById(bedtime.id)?.completedToday == true) return@repeat
            delay(25)
        }
        val afterChildComplete = db.dao().getStandardById(bedtime.id)!!.toDomain()
        assertTrue(afterChildComplete.completedToday)
        assertEquals(todayIso, afterChildComplete.progressDateKey)
    }

    @Test
    fun migration17To18_preservesDailyStandardsAndDefaultsProgressDateKeyEmpty() = runBlocking {
        val dbName = "tidypay_v17_migration_${UUID.randomUUID()}.db"
        context.deleteDatabase(dbName)

        // Capture current v18 DDL from an in-memory reference DB and strip progressDateKey to synthesize v17
        val refDb = Room.inMemoryDatabaseBuilder(context, TidyPayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val sqlDb = refDb.openHelper.writableDatabase
        val tableDdls = mutableListOf<Pair<String, String>>()
        val indexDdls = mutableListOf<String>()
        sqlDb.query("SELECT type, name, sql FROM sqlite_master WHERE sql IS NOT NULL AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%' AND name != 'room_master_table'").use { c ->
            while (c.moveToNext()) {
                val type = c.getString(0)
                val name = c.getString(1)
                val sql = c.getString(2)
                if (type == "table") tableDdls += name to sql else if (type == "index") indexDdls += sql
            }
        }
        val stdCols = mutableListOf<String>()
        sqlDb.query("PRAGMA table_info(daily_standards)").use { c ->
            while (c.moveToNext()) stdCols += c.getString(c.getColumnIndexOrThrow("name"))
        }
        refDb.close()

        fun stripColumn(ddl: String, colNameToStrip: String): String {
            val openIdx = ddl.indexOf('(')
            val closeIdx = ddl.lastIndexOf(')')
            val kept = ddl.substring(openIdx + 1, closeIdx)
                .split(",")
                .map { it.trim() }
                .filter { part -> part.substringBefore(' ').trim('`', '"') != colNameToStrip }
            return ddl.substring(0, openIdx + 1) + kept.joinToString(", ") + ddl.substring(closeIdx)
        }

        val helper = object : SQLiteOpenHelper(context, dbName, null, 17) {
            override fun onCreate(sDb: android.database.sqlite.SQLiteDatabase) {
                tableDdls.forEach { (name, rawSql) ->
                    val sql = if (name == "daily_standards") stripColumn(rawSql, "progressDateKey") else rawSql
                    sDb.execSQL(sql)
                }
                indexDdls.forEach { sDb.execSQL(it) }
            }

            override fun onUpgrade(sDb: android.database.sqlite.SQLiteDatabase, oldV: Int, newV: Int) = Unit
        }

        var migratedDb: TidyPayDatabase? = null
        try {
            val v17 = helper.writableDatabase
            val legacyStdCols = stdCols.filterNot { it == "progressDateKey" }
            val legacyStdVals: List<Any?> = legacyStdCols.map { col ->
                when (col) {
                    "id" -> "std_v17_bedtime"
                    "childId" -> "child_anna"
                    "title" -> "Brush teeth & bedtime routine"
                    "period" -> StandardPeriod.EVENING.name
                    "auditStatus" -> AuditStatus.NONE.name
                    "activeDaysMask" -> 127
                    "completedToday" -> 1L
                    "rewardPence" -> 50L
                    "description", "steps", "flaggedNote", "auditNote", "auditDateKey",
                    "auditBeforeThumbId", "auditAfterThumbId" -> ""
                    else -> 0L
                }
            }
            v17.execSQL(
                "INSERT INTO daily_standards (${legacyStdCols.joinToString(",")}) VALUES (${legacyStdCols.joinToString(",") { "?" }})",
                legacyStdVals.toTypedArray()
            )
            v17.close()
            helper.close()

            migratedDb = Room.databaseBuilder(context, TidyPayDatabase::class.java, dbName)
                .addMigrations(TidyPayDatabase.MIGRATION_17_18)
                .allowMainThreadQueries()
                .build()

            val migrated = migratedDb.dao().getStandardById("std_v17_bedtime")!!.toDomain()
            assertEquals("Brush teeth & bedtime routine", migrated.title)
            assertTrue(migrated.completedToday)
            assertEquals("", migrated.progressDateKey)
        } finally {
            migratedDb?.close()
            context.deleteDatabase(dbName)
        }
    }
}
