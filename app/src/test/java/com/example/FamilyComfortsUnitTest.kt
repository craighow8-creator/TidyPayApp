package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.ChoreCategory
import com.example.data.ChoreJob
import com.example.data.ChoreRewardType
import com.example.data.ChoreScheduleType
import com.example.data.ChoreStatus
import com.example.data.FamilyGoalAndAllowanceEngine
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.OnboardingChildDraft
import com.example.data.PayoutSchedule
import com.example.data.StandardPeriod
import com.example.data.StandardTaskState
import com.example.data.StarterStandardTemplate
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.TransactionType
import com.example.data.VaultSnapshot
import com.example.data.VaultSnapshotSerializer
import com.example.notifications.ReminderScheduleConfig
import com.example.notifications.SmartNotificationCopy
import com.example.notifications.SmartReminderEngine
import com.example.notifications.TidyPayReminderManager
import com.example.ui.TidyPayViewModel
import com.example.ui.components.pickFairSpinnerWinnerIndex
import com.example.ui.theme.ParentLockTimeout
import com.example.ui.theme.TidyPayAppearancePreferences
import com.example.widget.TidyPayWidgetDeepLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FamilyComfortsUnitTest {

    private lateinit var context: Context
    private lateinit var db: TidyPayDatabase
    private lateinit var repo: TidyPayRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TidyPayAppearancePreferences.resetCacheForTesting()
        db = TidyPayDatabase.getInstance(context)
        runBlocking(Dispatchers.IO) { db.clearAllTables() }
        repo = TidyPayRepository(context)
    }

    @Test
    fun `allowance engine respects paused children and deducts weekly IOU repayment`() {
        val settings = FamilySettings(
            id = "primary",
            weeklyAllowancePence = 500L,
            streakBonusPence = 100L,
            standardsUnlockDays = 5L,
            allowanceRequiresStandards = true
        )
        val pausedChild = ChildProfile(
            id = "c_paused",
            name = "Sam",
            weekCompletedDays = listOf("M", "T", "W", "Th", "F", "Sa", "Su"),
            currentStreakDays = 7L,
            allowancePaused = true,
            allowancePauseReason = "Holiday week"
        )
        val iouChild = ChildProfile(
            id = "c_iou",
            name = "Alex",
            weekCompletedDays = listOf("M", "T", "W", "Th", "F", "Sa", "Su"),
            currentStreakDays = 7L,
            advanceOwedPence = 450L,
            advanceWeeklyRepayPence = 200L
        )

        val decisions = FamilyGoalAndAllowanceEngine.computeWeeklyAllowanceDecisions(
            settings = settings,
            children = listOf(pausedChild, iouChild)
        )

        val pausedDecision = decisions.first { it.childId == "c_paused" }
        assertTrue(pausedDecision.paused)
        assertFalse(pausedDecision.qualified)
        assertEquals(0L, pausedDecision.totalPence)
        assertEquals("Holiday week", pausedDecision.reason)

        val iouDecision = decisions.first { it.childId == "c_iou" }
        assertFalse(iouDecision.paused)
        assertTrue(iouDecision.qualified)
        assertEquals(600L, iouDecision.totalPence) // 500 base + 100 streak bonus
        assertEquals(200L, iouDecision.advanceRepaymentPence)
        assertEquals(400L, iouDecision.netCreditPence)
    }

    @Test
    fun `fair turn spinner avoids repeating last winner in fair mode`() {
        val participants = listOf("c1", "c2", "c3")
        val rng = Random(42)
        repeat(50) {
            val idx = pickFairSpinnerWinnerIndex(
                participantIds = participants,
                lastWinnerId = "c2",
                fairMode = true,
                random = rng
            )
            assertTrue(idx in participants.indices)
            assertFalse("Expected fair mode not to repeat c2", participants[idx] == "c2")
        }
        assertEquals(
            0,
            pickFairSpinnerWinnerIndex(
                participantIds = listOf("only_child"),
                lastWinnerId = "only_child",
                fairMode = true,
                random = rng
            )
        )
    }

    @Test
    fun `vault snapshot serializer supports v10 roundtrip and v9 fallback defaults`() {
        val child = ChildProfile(
            id = "c1",
            name = "Leo",
            advanceOwedPence = 350L,
            advanceWeeklyRepayPence = 150L,
            allowancePaused = true,
            allowancePauseReason = "Camp week"
        )
        val proposal = ChoreJob(
            id = "ch1",
            title = "Sweep Patio",
            status = ChoreStatus.PROPOSED.name,
            isKidProposal = true,
            proposedByChildId = "c1"
        )
        val snapshot = VaultSnapshot(
            schemaVersion = VaultSnapshot.CURRENT_SCHEMA_VERSION,
            settings = FamilySettings(id = "primary", familyName = "Taylor Family"),
            children = listOf(child),
            standards = emptyList(),
            chores = listOf(proposal),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList()
        )
        val json = VaultSnapshotSerializer.toJson(snapshot)
        val decoded = VaultSnapshotSerializer.fromJson(json).getOrThrow()
        assertEquals(VaultSnapshot.CURRENT_SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(350L, decoded.children.first().advanceOwedPence)
        assertEquals(150L, decoded.children.first().advanceWeeklyRepayPence)
        assertTrue(decoded.children.first().allowancePaused)
        assertEquals("Camp week", decoded.children.first().allowancePauseReason)
        assertTrue(decoded.chores.first().isKidProposal)
        assertEquals("c1", decoded.chores.first().proposedByChildId)

        // Simulate a v9 payload lacking the v10 fields
        val v9Json = json
            .replace("\"schemaVersion\": ${VaultSnapshot.CURRENT_SCHEMA_VERSION}", "\"schemaVersion\": 9")
            .replace(Regex("\"advanceOwedPence\":[^,]+,"), "")
            .replace(Regex("\"allowancePaused\":[^,]+,"), "")
            .replace(Regex("\"isKidProposal\":[^,]+,"), "")
        val decodedV9 = VaultSnapshotSerializer.fromJson(v9Json).getOrThrow()
        assertEquals(0L, decodedV9.children.first().advanceOwedPence)
        assertFalse(decodedV9.children.first().allowancePaused)
        assertFalse(decodedV9.chores.first().isKidProposal)
    }

    @Test
    fun `irl card spend gift money proposals bulk signoff ious and sibling copying persist cleanly`() = runBlocking {
        withContext(Dispatchers.IO) {
            repo.completeOnboarding(
                familyName = "Taylor Family",
                parentPin = "2468",
                currencySymbol = "£",
                payoutSchedule = PayoutSchedule.WEEKLY_FRIDAY,
                weeklyBudgetPence = 2000L,
                standardsUnlockDays = 5L,
                pointsPerPound = 100L,
                childrenDrafts = listOf(
                    OnboardingChildDraft(name = "Alex", avatarColorHex = "#1A46A0", ageMode = ChildAgeMode.EARNER),
                    OnboardingChildDraft(name = "Sam", avatarColorHex = "#249F65", ageMode = ChildAgeMode.EXPLORER)
                ),
                selectedStarterStandards = listOf(
                    StarterStandardTemplate(
                        id = "tpl_teeth",
                        title = "Brush Teeth",
                        description = "Morning & evening",
                        period = StandardPeriod.EVENING,
                        steps = listOf("Brush 2 mins"),
                        rewardPence = 50L
                    )
                )
            ).getOrThrow()

            val settings = repo.observeFamilySettings().first()!!.copy(
                spendSplitPct = 80,
                saveSplitPct = 20,
                giveSplitPct = 0
            )
            val children = repo.observeChildren().first()
            val alex = children.first { it.name == "Alex" }
            val sam = children.first { it.name == "Sam" }

            // 1. Gift money (bucket split = true, excluded from weekly cap)
            repo.recordGiftMoney(
                childId = alex.id,
                giverOrOccasion = "Tooth Fairy",
                amountPence = 500L,
                applyBucketSplit = true,
                settings = settings
            ).getOrThrow()
            var updatedAlex = repo.observeChildren().first().first { it.id == alex.id }
            assertEquals(400L, updatedAlex.balancePence)
            assertEquals(100L, updatedAlex.savedGoalPence)
            assertEquals(0L, updatedAlex.weeklyEarnedPence)

            // 2. IRL card spend exceeding Spend balance: fails when IOU cover is off
            val denied = repo.recordIrlCardSpend(
                childId = alex.id,
                itemTitle = "Book Fair",
                amountPence = 600L,
                allowAdvanceForShortfall = false,
                weeklyRepayPence = 100L,
                settings = settings
            )
            assertTrue(denied.isFailure)

            // With IOU cover enabled, deducts Spend (400) and moves 200 shortfall to advanceOwedPence
            val spendOutcome = repo.recordIrlCardSpend(
                childId = alex.id,
                itemTitle = "Book Fair",
                amountPence = 600L,
                allowAdvanceForShortfall = true,
                weeklyRepayPence = 100L,
                settings = settings
            ).getOrThrow()
            assertEquals(400L, spendOutcome.spendDeductedPence)
            assertEquals(200L, spendOutcome.advanceShortfallPence)
            updatedAlex = repo.observeChildren().first().first { it.id == alex.id }
            assertEquals(0L, updatedAlex.balancePence)
            assertEquals(200L, updatedAlex.advanceOwedPence)

            // Forgive 100p and pause allowance
            repo.forgiveOrReduceAdvanceIou(alex.id, 100L).getOrThrow()
            repo.setChildAllowancePause(alex.id, true, "School camp").getOrThrow()
            updatedAlex = repo.observeChildren().first().first { it.id == alex.id }
            assertEquals(100L, updatedAlex.advanceOwedPence)
            assertTrue(updatedAlex.allowancePaused)
            assertEquals("School camp", updatedAlex.allowancePauseReason)

            // 3. Kid-proposed chore: accept + decline paths
            val acceptedId = repo.submitKidChoreProposal(
                childId = alex.id,
                title = "Wash Dad's Car",
                suggestedPence = 300L,
                description = "With sponge and bucket",
                screenTimeMinutes = 15L,
                pointsPerPound = 100L
            ).getOrThrow()
            val declinedId = repo.submitKidChoreProposal(
                childId = sam.id,
                title = "Eat Ice Cream",
                suggestedPence = 100L,
                description = "",
                screenTimeMinutes = 0L,
                pointsPerPound = 100L
            ).getOrThrow()

            val proposedList = repo.observeChores().first().filter { it.statusEnum == ChoreStatus.PROPOSED }
            assertEquals(2, proposedList.size)

            repo.reviewKidChoreProposal(
                choreId = acceptedId,
                accept = true,
                finalPence = 250L,
                finalScreenTimeMinutes = 10L,
                assignOpenToAll = false,
                declineNote = "",
                pointsPerPound = 100L
            ).getOrThrow()
            repo.reviewKidChoreProposal(
                choreId = declinedId,
                accept = false,
                finalPence = 0L,
                finalScreenTimeMinutes = 0L,
                assignOpenToAll = false,
                declineNote = "Nice try!",
                pointsPerPound = 100L
            ).getOrThrow()

            val choresAfterReview = repo.observeChores().first()
            val acceptedChore = choresAfterReview.first { it.id == acceptedId }
            assertEquals(ChoreStatus.AVAILABLE, acceptedChore.statusEnum)
            assertEquals(250L, acceptedChore.rewardPence)
            assertFalse(acceptedChore.isKidProposal)
            assertTrue(choresAfterReview.none { it.id == declinedId })
            assertTrue(repo.observeNotices().first().any { it.childId == sam.id && it.label.contains("Nice try!") })

            // 4. Duplicate chore & copy standard across siblings
            val dupCount = repo.duplicateChoreToSiblings(acceptedId, listOf(sam.id)).getOrThrow()
            assertEquals(1, dupCount)
            val stdCopyCount = repo.copyStandardToSiblings(
                title = "Pack School Bag",
                description = "Check water bottle",
                period = StandardPeriod.EVENING,
                steps = listOf("Zip pocket"),
                schoolOnly = true,
                sharedTeam = false,
                rewardPence = 25L,
                sortOrder = 5L,
                targetChildIds = listOf(alex.id, sam.id)
            ).getOrThrow()
            assertEquals(2, stdCopyCount)

            // 5. 1-Tap Bulk Evening Sign-Off
            val signOffSummary = repo.bulkEveningSignOff(
                childIds = setOf(alex.id, sam.id),
                periodFilter = StandardPeriod.EVENING,
                approvePendingChores = true,
                todayDayCode = "M",
                settings = settings
            ).getOrThrow()
            assertTrue(signOffSummary.childrenUpdated == 2)
            assertTrue(signOffSummary.standardsSignedOff >= 4)
            assertTrue(repo.observeStandards().first().all { it.completedToday && it.verifiedByParent })

            // 6. Standard state undo restoration helper
            val alexStd = repo.observeStandards().first().first { it.childId == alex.id }
            repo.restoreStandardStates(listOf(alexStd.id to StandardTaskState.NOT_STARTED)).getOrThrow()
            val restoredStd = repo.observeStandards().first().first { it.id == alexStd.id }
            assertFalse(restoredStd.completedToday)
            assertFalse(restoredStd.inProgressToday)

            // Verify Gift & Card Spend transactions were persisted
            val txs = repo.observeTransactions().first()
            assertTrue(txs.any { it.typeEnum == TransactionType.GIFT_MONEY && it.title == "Tooth Fairy" })
            assertTrue(txs.any { it.typeEnum == TransactionType.IRL_CARD_SPEND })
        }
    }

    @Test
    fun `parent lock policy enforces every launch 5 min and 15 min timeouts`() {
        val vm = TidyPayViewModel(repo, LocalProofStore(context), context)
        vm.unlockParentModeBiometric()
        assertTrue(vm.isParentMode.value)
        assertFalse(vm.isParentLockGateVisible.value)

        // Every launch policy locks immediately on return from background and raises Parent Lock Gate
        TidyPayAppearancePreferences.setParentLockTimeout(context, ParentLockTimeout.EVERY_LAUNCH)
        vm.onAppMovedToBackground(1_000L)
        assertTrue(vm.onAppReturnedToForeground(1_100L))
        assertFalse(vm.isParentMode.value)
        assertTrue(vm.isParentLockGateVisible.value)

        // 5-minute policy stays unlocked under 5 min and locks at >= 5 min
        vm.unlockParentModeBiometric()
        TidyPayAppearancePreferences.setParentLockTimeout(context, ParentLockTimeout.FIVE_MINUTES)
        vm.onAppMovedToBackground(10_000L)
        assertFalse(vm.onAppReturnedToForeground(250_000L)) // 4m elapsed
        assertTrue(vm.isParentMode.value)
        assertFalse(vm.isParentLockGateVisible.value)

        vm.onAppMovedToBackground(100_000L)
        assertTrue(vm.onAppReturnedToForeground(410_000L)) // 5m 10s elapsed
        assertFalse(vm.isParentMode.value)
        assertTrue(vm.isParentLockGateVisible.value)

        // 15-minute policy stays unlocked under 15 min and locks at >= 15 min
        vm.unlockParentModeBiometric()
        TidyPayAppearancePreferences.setParentLockTimeout(context, ParentLockTimeout.FIFTEEN_MINUTES)
        vm.onAppMovedToBackground(1_000L)
        assertFalse(vm.onAppReturnedToForeground(601_000L)) // 10m elapsed
        assertTrue(vm.isParentMode.value)

        vm.onAppMovedToBackground(1_000L)
        assertTrue(vm.onAppReturnedToForeground(910_000L)) // 15m 9s elapsed
        assertFalse(vm.isParentMode.value)
        assertTrue(vm.isParentLockGateVisible.value)
    }

    @Test
    fun `notification deep links and chore proposal alert copy wire destination extras`() {
        val app = context.applicationContext as Application
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        TidyPayReminderManager.saveAndApplySchedule(
            context,
            ReminderScheduleConfig(
                enabled = true,
                approvalAlertsEnabled = true,
                quietHoursEnabled = false
            )
        )

        val proposalCopy = SmartReminderEngine.buildChoreProposalAlert(
            childName = "Alex",
            choreTitle = "Clean Garage",
            suggestedPence = 350L,
            currencySymbol = "£"
        )
        assertTrue(proposalCopy.title.contains("Alex"))
        assertTrue(proposalCopy.body.contains("Clean Garage"))

        val posted = TidyPayReminderManager.postApprovalAlertIfEnabled(
            context = context,
            childId = "c_alex",
            copy = proposalCopy,
            notificationId = 5501,
            currentHourOfDay = 14
        )
        assertTrue(posted)

        TidyPayReminderManager.postReminderNotification(
            context = context,
            notificationId = TidyPayReminderManager.NOTIF_ID_MORNING,
            title = "Morning Check-In",
            body = "Ready to go",
            destination = TidyPayWidgetDeepLink.DEST_STANDARDS
        )

        val nm = context.getSystemService(NotificationManager::class.java)
        val shadowNm = Shadows.shadowOf(nm)
        val approvalNotif = shadowNm.getNotification(5501)
        assertNotNull(approvalNotif)
        val approvalShadowPi = Shadows.shadowOf(approvalNotif.contentIntent)
        assertEquals(
            TidyPayWidgetDeepLink.DEST_ADMIN,
            approvalShadowPi.savedIntent.getStringExtra(TidyPayWidgetDeepLink.EXTRA_DESTINATION)
        )
        assertEquals(
            "c_alex",
            approvalShadowPi.savedIntent.getStringExtra(TidyPayWidgetDeepLink.EXTRA_CHILD_ID)
        )

        val morningNotif = shadowNm.getNotification(TidyPayReminderManager.NOTIF_ID_MORNING)
        assertNotNull(morningNotif)
        val morningShadowPi = Shadows.shadowOf(morningNotif.contentIntent)
        assertEquals(
            TidyPayWidgetDeepLink.DEST_STANDARDS,
            morningShadowPi.savedIntent.getStringExtra(TidyPayWidgetDeepLink.EXTRA_DESTINATION)
        )
    }

    @Test
    fun `actionable undo restores standard task state`() = runBlocking {
        withContext(Dispatchers.IO) {
            repo.completeOnboarding(
                familyName = "Taylor Family",
                parentPin = "2468",
                currencySymbol = "£",
                payoutSchedule = PayoutSchedule.WEEKLY_FRIDAY,
                weeklyBudgetPence = 2000L,
                standardsUnlockDays = 5L,
                pointsPerPound = 100L,
                childrenDrafts = listOf(OnboardingChildDraft(name = "Alex", avatarColorHex = "#1A46A0", ageMode = ChildAgeMode.EARNER)),
                selectedStarterStandards = listOf(
                    StarterStandardTemplate(
                        id = "tpl_bed",
                        title = "Make Bed",
                        description = "Tidy pillows",
                        period = StandardPeriod.MORNING,
                        steps = listOf("Straighten duvet"),
                        rewardPence = 50L
                    )
                )
            ).getOrThrow()
        }

        val vm = TidyPayViewModel(repo, LocalProofStore(context), context)
        val std = repo.observeStandards().first().first()
        assertFalse(std.completedToday)

        vm.setStandardState(std, StandardTaskState.COMPLETED, listOf(std))
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        // Wait briefly for IO coroutine to commit
        repeat(20) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (vm.pendingUndoAction.value != null) return@repeat
            Thread.sleep(25)
        }
        assertNotNull(vm.pendingUndoAction.value)
        assertTrue(repo.observeStandards().first().first().completedToday)

        vm.executePendingUndo()
        repeat(20) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (vm.pendingUndoAction.value == null && !repo.observeStandards().first().first().completedToday) {
                return@repeat
            }
            Thread.sleep(25)
        }
        assertNull(vm.pendingUndoAction.value)
        assertFalse(repo.observeStandards().first().first().completedToday)
    }
}
