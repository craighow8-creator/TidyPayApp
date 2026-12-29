package com.example.data

import org.json.JSONArray
import org.json.JSONObject

data class VaultSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val settings: FamilySettings,
    val children: List<ChildProfile>,
    val standards: List<DailyStandard>,
    val chores: List<ChoreJob>,
    val rewards: List<RewardItem>,
    val transactions: List<WalletTransaction>,
    val spotChecks: List<SpotCheckItem>,
    val issues: List<IssueLogItem>,
    val behaviorPresets: List<BehaviorPreset>,
    val notices: List<BehaviorNotice>,
    val pairedDevices: List<PairedDevice> = emptyList(),
    val wishItems: List<WishListItem> = emptyList(),
    val perkProposals: List<PerkProposal> = emptyList(),
    val proofBlobs: Map<String, String> = emptyMap(),
    val tombstones: List<SyncTombstone> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 13
    }
}

/**
 * Deterministic, dependency-free JSON serializer for TidyPay's local-first vault.
 * Used for:
 *  1) Opt-in Google Drive hidden appDataFolder backups
 *  2) Portable local file export/import via Android Storage Access Framework
 *  3) Peer-to-peer family sync envelopes over Android Nearby Connections
 */
object VaultSnapshotSerializer {

    private const val MAX_ITEMS_PER_COLLECTION = 1000

    fun toJson(snapshot: VaultSnapshot): String {
        val root = JSONObject().apply {
            put("app", "TidyPay")
            put("schemaVersion", snapshot.schemaVersion)
            put("exportedAtEpochMs", snapshot.exportedAtEpochMs)
            put("settings", settingsToJson(snapshot.settings))
            put("children", JSONArray().apply { snapshot.children.forEach { put(childToJson(it)) } })
            put("standards", JSONArray().apply { snapshot.standards.forEach { put(standardToJson(it)) } })
            put("chores", JSONArray().apply { snapshot.chores.forEach { put(choreToJson(it)) } })
            put("rewards", JSONArray().apply { snapshot.rewards.forEach { put(rewardToJson(it)) } })
            put("transactions", JSONArray().apply { snapshot.transactions.forEach { put(txToJson(it)) } })
            put("spotChecks", JSONArray().apply { snapshot.spotChecks.forEach { put(spotToJson(it)) } })
            put("issues", JSONArray().apply { snapshot.issues.forEach { put(issueToJson(it)) } })
            put("behaviorPresets", JSONArray().apply { snapshot.behaviorPresets.forEach { put(presetToJson(it)) } })
            put("notices", JSONArray().apply { snapshot.notices.forEach { put(noticeToJson(it)) } })
            put("pairedDevices", JSONArray().apply { snapshot.pairedDevices.forEach { put(pairedToJson(it)) } })
            put("wishItems", JSONArray().apply { snapshot.wishItems.forEach { put(wishToJson(it)) } })
            put("perkProposals", JSONArray().apply { snapshot.perkProposals.forEach { put(perkProposalToJson(it)) } })
            if (snapshot.tombstones.isNotEmpty()) {
                put("tombstones", JSONArray().apply { snapshot.tombstones.forEach { put(tombstoneToJson(it)) } })
            }
            if (snapshot.proofBlobs.isNotEmpty()) {
                val blobsObj = JSONObject()
                snapshot.proofBlobs.entries.take(48).forEach { (k, v) ->
                    if (k.isNotBlank() && v.isNotBlank()) blobsObj.put(k, v)
                }
                put("proofBlobs", blobsObj)
            }
        }
        return root.toString(2)
    }

    /**
     * Removes parent PIN/recovery hashes and device pairing tokens from snapshots
     * written to unencrypted local JSON exports or Google Drive backups.
     */
    fun stripSensitiveCredentials(snapshot: VaultSnapshot): VaultSnapshot = snapshot.copy(
        settings = snapshot.settings.copy(
            parentPin = "",
            pinHash = "",
            pinSalt = "",
            recoveryCodeHash = "",
            recoveryCodeSalt = "",
            pairedParentToken = ""
        ),
        pairedDevices = snapshot.pairedDevices.map { it.copy(pairingToken = "") }
    )

    /**
     * Produces a least-privilege, child-scoped snapshot for P2P sync to a linked child device:
     *  - Strips all Parent Mode credentials (PIN, PIN hash/salt, recovery hash/salt, lockout state)
     *  - Strips paired device lists and pairing tokens belonging to other devices
     *  - Filters profiles, standards, chores, transactions, spot checks, issues, notices, wishes,
     *    and perk proposals strictly to [childId] (plus open/unassigned household chores).
     */
    fun redactForChildDevice(snapshot: VaultSnapshot, childId: String): VaultSnapshot {
        val cleanChildId = childId.trim()
        val sanitizedSettings = snapshot.settings.copy(
            parentPin = "",
            pinHash = "",
            pinSalt = "",
            recoveryCodeHash = "",
            recoveryCodeSalt = "",
            failedPinAttempts = 0,
            pinLockoutUntilEpochMs = 0L,
            biometricUnlockEnabled = false,
            pairedParentToken = "",
            cloudBackupEnabled = false,
            cloudBackupAutoSync = false,
            lastCloudBackupEpochMs = 0L,
            lastLocalExportEpochMs = 0L,
            lastAutoPaydayBatchJson = ""
        )
        if (cleanChildId.isBlank()) {
            return snapshot.copy(
                settings = sanitizedSettings,
                pairedDevices = emptyList()
            )
        }
        return snapshot.copy(
            settings = sanitizedSettings,
            children = snapshot.children.filter { it.id == cleanChildId },
            standards = snapshot.standards.filter { it.childId == cleanChildId },
            chores = snapshot.chores.filter { chore ->
                chore.assignedChildId.isBlank() ||
                    chore.assignedChildId == cleanChildId ||
                    chore.claimedByChildId == cleanChildId ||
                    chore.proposedByChildId == cleanChildId ||
                    cleanChildId in chore.rotationChildIds
            },
            transactions = snapshot.transactions.filter { it.childId == cleanChildId },
            spotChecks = snapshot.spotChecks.filter { it.childId == cleanChildId },
            issues = snapshot.issues.filter { it.childId == cleanChildId },
            notices = snapshot.notices.filter { it.childId == cleanChildId },
            pairedDevices = emptyList(),
            wishItems = snapshot.wishItems.filter { it.childId == cleanChildId },
            perkProposals = snapshot.perkProposals.filter { it.childId == cleanChildId },
            tombstones = snapshot.tombstones.filter { t ->
                t.entityType != SyncEntityType.CHILD || t.entityId == cleanChildId
            }
        )
    }

    fun fromJson(raw: String): Result<VaultSnapshot> = runCatching {
        require(raw.isNotBlank() && raw.length <= 8_000_000) { "Backup file is empty or exceeds size limit." }
        val root = JSONObject(raw)
        val app = root.optString("app", "")
        require(app == "TidyPay") { "This file is not a valid TidyPay vault backup." }
        val schemaVersion = root.optInt("schemaVersion", -1)
        require(schemaVersion in 1..VaultSnapshot.CURRENT_SCHEMA_VERSION) {
            "Unsupported TidyPay backup version ($schemaVersion)."
        }

        val settingsObj = root.optJSONObject("settings")
            ?: throw IllegalArgumentException("Backup is missing household settings.")

        val parsedProofBlobs = LinkedHashMap<String, String>()
        val blobsObj = root.optJSONObject("proofBlobs")
        if (blobsObj != null) {
            val keys = blobsObj.keys()
            while (keys.hasNext() && parsedProofBlobs.size < 48) {
                val key = keys.next()
                val value = blobsObj.optString(key, "")
                if (key.isNotBlank() && value.isNotBlank()) {
                    parsedProofBlobs[key] = value
                }
            }
        }

        VaultSnapshot(
            schemaVersion = schemaVersion,
            exportedAtEpochMs = root.optLong("exportedAtEpochMs", System.currentTimeMillis()),
            settings = jsonToSettings(settingsObj),
            children = parseArray(root.optJSONArray("children"), ::jsonToChild),
            standards = parseArray(root.optJSONArray("standards"), ::jsonToStandard),
            chores = parseArray(root.optJSONArray("chores"), ::jsonToChore),
            rewards = parseArray(root.optJSONArray("rewards"), ::jsonToReward),
            transactions = parseArray(root.optJSONArray("transactions"), ::jsonToTx),
            spotChecks = parseArray(root.optJSONArray("spotChecks"), ::jsonToSpot),
            issues = parseArray(root.optJSONArray("issues"), ::jsonToIssue),
            behaviorPresets = parseArray(root.optJSONArray("behaviorPresets"), ::jsonToPreset),
            notices = parseArray(root.optJSONArray("notices"), ::jsonToNotice),
            pairedDevices = parseArray(root.optJSONArray("pairedDevices"), ::jsonToPaired),
            wishItems = parseArray(root.optJSONArray("wishItems"), ::jsonToWish),
            perkProposals = parseArray(root.optJSONArray("perkProposals"), ::jsonToPerkProposal),
            proofBlobs = parsedProofBlobs,
            tombstones = parseArray(root.optJSONArray("tombstones"), ::jsonToTombstone)
                .filter { it.entityType.isNotBlank() && it.entityId.isNotBlank() }
        )
    }

    private fun <T> parseArray(arr: JSONArray?, mapper: (JSONObject) -> T): List<T> {
        if (arr == null) return emptyList()
        val count = arr.length().coerceAtMost(MAX_ITEMS_PER_COLLECTION)
        val out = ArrayList<T>(count)
        for (i in 0 until count) {
            val obj = arr.optJSONObject(i) ?: continue
            out.add(mapper(obj))
        }
        return out
    }

    private fun stringListToJson(list: List<String>): JSONArray =
        JSONArray().apply { list.forEach { put(it) } }

    private fun jsonToStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val count = arr.length().coerceAtMost(200)
        return (0 until count).mapNotNull { i ->
            val s = arr.optString(i, "")
            if (s.isNotBlank()) s else null
        }
    }

    private fun settingsToJson(s: FamilySettings) = JSONObject().apply {
        put("id", s.id)
        put("familyName", s.familyName)
        // Security: never export plaintext parentPin in backups or sync snapshots.
        put("pinHash", s.pinHash)
        put("pinSalt", s.pinSalt)
        put("recoveryCodeHash", s.recoveryCodeHash)
        put("recoveryCodeSalt", s.recoveryCodeSalt)
        put("biometricUnlockEnabled", s.biometricUnlockEnabled)
        put("currencySymbol", s.currencySymbol)
        put("pointsPerPound", s.pointsPerPound)
        put("weeklyBudgetPence", s.weeklyBudgetPence)
        put("standardsUnlockDays", s.standardsUnlockDays)
        put("payoutSchedule", s.payoutSchedule)
        put("spendSplitPct", s.spendSplitPct)
        put("saveSplitPct", s.saveSplitPct)
        put("giveSplitPct", s.giveSplitPct)
        put("savingsInterestRateBps", s.savingsInterestRateBps)
        put("parentMatchPercent", s.parentMatchPercent)
        put("lastInterestWeekKey", s.lastInterestWeekKey)
        put("lastDailyResetDate", s.lastDailyResetDate)
        put("lastWeeklyResetKey", s.lastWeeklyResetKey)
        put("remindersEnabled", s.remindersEnabled)
        put("morningReminderHour", s.morningReminderHour)
        put("eveningReminderHour", s.eveningReminderHour)
        put("paydayReminderEnabled", s.paydayReminderEnabled)
        put("approvalAlertsEnabled", s.approvalAlertsEnabled)
        put("dueSoonAlertsEnabled", s.dueSoonAlertsEnabled)
        put("quietHoursEnabled", s.quietHoursEnabled)
        put("quietStartHour", s.quietStartHour)
        put("quietEndHour", s.quietEndHour)
        put("mutedReminderChildIds", stringListToJson(s.mutedReminderChildIds))
        put("schoolCalendarRegionId", s.schoolCalendarRegionId)
        put("customInsetDates", stringListToJson(s.customInsetDates))
        put("cloudBackupEnabled", s.cloudBackupEnabled)
        put("cloudBackupAutoSync", s.cloudBackupAutoSync)
        put("lastCloudBackupEpochMs", s.lastCloudBackupEpochMs)
        put("lastLocalExportEpochMs", s.lastLocalExportEpochMs)
        put("deviceRole", s.deviceRole)
        put("pairedParentToken", s.pairedParentToken)
        put("pairedParentName", s.pairedParentName)
        put("sharedGoalTitle", s.sharedGoalTitle)
        put("sharedGoalTargetPence", s.sharedGoalTargetPence)
        put("sharedGoalSavedPence", s.sharedGoalSavedPence)
        put("sharedGoalActive", s.sharedGoalActive)
        put("sharedGoalResetEpochMs", s.sharedGoalResetEpochMs)
        put("allowanceEnabled", s.allowanceEnabled)
        put("weeklyAllowancePence", s.weeklyAllowancePence)
        put("allowanceRequiresStandards", s.allowanceRequiresStandards)
        put("streakBonusPence", s.streakBonusPence)
        put("lastAllowanceWeekKey", s.lastAllowanceWeekKey)
        put("completedPaydaysCount", s.completedPaydaysCount)
        put("lastReviewPromptEpochMs", s.lastReviewPromptEpochMs)
        put("autoPaydayEnabled", s.autoPaydayEnabled)
        put("autoPaydayDayOfWeek", s.autoPaydayDayOfWeek)
        put("autoPaydayHour", s.autoPaydayHour)
        put("lastAutoPaydayPeriodKey", s.lastAutoPaydayPeriodKey)
        put("lastAutoPaydayBatchJson", s.lastAutoPaydayBatchJson)
        put("simpleModeEnabled", s.simpleModeEnabled)
        put("onboarded", s.onboarded)
        put("createdAtEpochMs", s.createdAtEpochMs)
        put("updatedAtEpochMs", s.updatedAtEpochMs)
    }

    private fun jsonToSettings(o: JSONObject): FamilySettings {
        val rawPinHash = o.optString("pinHash", "")
        val rawPinSalt = o.optString("pinSalt", "")
        val legacyPin = if (rawPinHash.isBlank()) o.optString("parentPin", "") else ""
        val (safeSpend, safeSave, safeGive) = BucketSplitCalculator.normalizedSplit(
            o.optInt("spendSplitPct", 100),
            o.optInt("saveSplitPct", 0),
            o.optInt("giveSplitPct", 0)
        )
        return FamilySettings(
            id = o.optString("id", "primary").ifBlank { "primary" },
            familyName = o.optString("familyName", ""),
            parentPin = legacyPin,
            pinHash = rawPinHash,
            pinSalt = rawPinSalt,
            recoveryCodeHash = o.optString("recoveryCodeHash", ""),
            recoveryCodeSalt = o.optString("recoveryCodeSalt", ""),
            biometricUnlockEnabled = o.optBoolean("biometricUnlockEnabled", false),
            currencySymbol = o.optString("currencySymbol", "£").ifBlank { "£" },
            pointsPerPound = o.optLong("pointsPerPound", 100L).coerceIn(1L, 1000L),
            weeklyBudgetPence = o.optLong("weeklyBudgetPence", 2000L).coerceAtLeast(100L),
            standardsUnlockDays = o.optLong("standardsUnlockDays", 5L).coerceIn(1L, 7L),
            payoutSchedule = o.optString("payoutSchedule", PayoutSchedule.WEEKLY_FRIDAY.name),
            spendSplitPct = safeSpend,
            saveSplitPct = safeSave,
            giveSplitPct = safeGive,
            savingsInterestRateBps = o.optInt("savingsInterestRateBps", 0).coerceIn(0, BucketSplitCalculator.MAX_INTEREST_BPS),
            parentMatchPercent = o.optInt("parentMatchPercent", 0).coerceIn(0, 100),
            lastInterestWeekKey = o.optString("lastInterestWeekKey", ""),
            lastDailyResetDate = o.optString("lastDailyResetDate", ""),
            lastWeeklyResetKey = o.optString("lastWeeklyResetKey", ""),
            remindersEnabled = o.optBoolean("remindersEnabled", false),
            morningReminderHour = o.optLong("morningReminderHour", 8L).coerceIn(5L, 11L),
            eveningReminderHour = o.optLong("eveningReminderHour", 19L).coerceIn(15L, 22L),
            paydayReminderEnabled = o.optBoolean("paydayReminderEnabled", false),
            approvalAlertsEnabled = o.optBoolean("approvalAlertsEnabled", true),
            dueSoonAlertsEnabled = o.optBoolean("dueSoonAlertsEnabled", false),
            quietHoursEnabled = o.optBoolean("quietHoursEnabled", false),
            quietStartHour = o.optLong("quietStartHour", 21L).coerceIn(18L, 23L),
            quietEndHour = o.optLong("quietEndHour", 7L).coerceIn(5L, 10L),
            mutedReminderChildIds = jsonToStringList(o.optJSONArray("mutedReminderChildIds")),
            schoolCalendarRegionId = o.optString("schoolCalendarRegionId", SchoolCalendarRegistry.DEFAULT_REGION_ID),
            customInsetDates = jsonToStringList(o.optJSONArray("customInsetDates")),
            cloudBackupEnabled = o.optBoolean("cloudBackupEnabled", false),
            cloudBackupAutoSync = o.optBoolean("cloudBackupAutoSync", true),
            lastCloudBackupEpochMs = o.optLong("lastCloudBackupEpochMs", 0L),
            lastLocalExportEpochMs = o.optLong("lastLocalExportEpochMs", 0L),
            deviceRole = o.optString("deviceRole", DeviceRole.PARENT_HUB.name),
            pairedParentToken = o.optString("pairedParentToken", ""),
            pairedParentName = o.optString("pairedParentName", ""),
            sharedGoalTitle = o.optString("sharedGoalTitle", ""),
            sharedGoalTargetPence = o.optLong("sharedGoalTargetPence", 0L).coerceAtLeast(0L),
            sharedGoalSavedPence = o.optLong("sharedGoalSavedPence", 0L).coerceAtLeast(0L),
            sharedGoalActive = o.optBoolean("sharedGoalActive", false),
            sharedGoalResetEpochMs = o.optLong("sharedGoalResetEpochMs", 0L).coerceAtLeast(0L),
            allowanceEnabled = o.optBoolean("allowanceEnabled", false),
            weeklyAllowancePence = o.optLong("weeklyAllowancePence", 0L).coerceAtLeast(0L),
            allowanceRequiresStandards = o.optBoolean("allowanceRequiresStandards", true),
            streakBonusPence = o.optLong("streakBonusPence", 0L).coerceAtLeast(0L),
            lastAllowanceWeekKey = o.optString("lastAllowanceWeekKey", ""),
            completedPaydaysCount = o.optInt("completedPaydaysCount", 0).coerceAtLeast(0),
            lastReviewPromptEpochMs = o.optLong("lastReviewPromptEpochMs", 0L).coerceAtLeast(0L),
            autoPaydayEnabled = o.optBoolean("autoPaydayEnabled", false),
            autoPaydayDayOfWeek = o.optInt("autoPaydayDayOfWeek", 6).coerceIn(1, 7),
            autoPaydayHour = o.optInt("autoPaydayHour", 9).coerceIn(0, 23),
            lastAutoPaydayPeriodKey = o.optString("lastAutoPaydayPeriodKey", ""),
            lastAutoPaydayBatchJson = o.optString("lastAutoPaydayBatchJson", ""),
            simpleModeEnabled = o.optBoolean("simpleModeEnabled", false),
            onboarded = o.optBoolean("onboarded", true),
            createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
            updatedAtEpochMs = o.optLong("updatedAtEpochMs", System.currentTimeMillis())
        )
    }

    private fun childToJson(c: ChildProfile) = JSONObject().apply {
        put("id", c.id)
        put("name", c.name)
        put("initial", c.displayInitial)
        put("avatarColorHex", c.avatarColorHex)
        put("balancePence", c.balancePence)
        put("pointsBalance", c.pointsBalance)
        put("weeklyEarnedPence", c.weeklyEarnedPence)
        put("savedGoalPence", c.savedGoalPence)
        put("savingsGoalName", c.savingsGoalName)
        put("savingsGoalTargetPence", c.savingsGoalTargetPence)
        put("personalBestPence", c.personalBestPence)
        put("currentStreakDays", c.currentStreakDays)
        put("excellentCount", c.excellentCount)
        put("excusedToday", c.excusedToday)
        put("weekCompletedDays", stringListToJson(c.weekCompletedDays))
        put("completedDateKeys", stringListToJson(c.completedDateKeys))
        put("giveBalancePence", c.giveBalancePence)
        put("ageMode", c.ageMode)
        put("totalInterestEarnedPence", c.totalInterestEarnedPence)
        put("totalDonatedPence", c.totalDonatedPence)
        put("earnedBadgeIds", stringListToJson(c.earnedBadgeIds))
        put("screenTimeBankMinutes", c.screenTimeBankMinutes)
        put("activeScreenSessionLabel", c.activeScreenSessionLabel)
        put("activeScreenSessionTotalSeconds", c.activeScreenSessionTotalSeconds)
        put("activeScreenSessionRemainingSeconds", c.activeScreenSessionRemainingSeconds)
        put("activeScreenSessionStartedEpochMs", c.activeScreenSessionStartedEpochMs)
        put("advanceOwedPence", c.advanceOwedPence)
        put("advanceWeeklyRepayPence", c.advanceWeeklyRepayPence)
        put("allowancePaused", c.allowancePaused)
        put("allowancePauseReason", c.allowancePauseReason)
        put("sickFreezeUntilIsoDate", c.sickFreezeUntilIsoDate)
        put("excusedDateKeys", stringListToJson(c.excusedDateKeys))
        put("groundedUntilEpochMs", c.groundedUntilEpochMs)
        put("groundedReason", c.groundedReason)
        put("groundedLockRewards", c.groundedLockRewards)
        put("groundedLockScreenTime", c.groundedLockScreenTime)
        put("customWeeklyAllowancePence", c.customWeeklyAllowancePence)
        put("morningStartMinute", c.morningStartMinute)
        put("afterSchoolStartMinute", c.afterSchoolStartMinute)
        put("eveningStartMinute", c.eveningStartMinute)
        put("auditBlockedDateKey", c.auditBlockedDateKey)
        put("auditBlockedReason", c.auditBlockedReason)
        put("auditBlockedItemId", c.auditBlockedItemId)
        put("createdAtEpochMs", c.createdAtEpochMs)
        put("updatedAtEpochMs", c.updatedAtEpochMs)
    }

    private fun jsonToChild(o: JSONObject) = ChildProfile(
        id = o.optString("id"),
        name = o.optString("name"),
        initial = o.optString("initial"),
        avatarColorHex = o.optString("avatarColorHex", "#1A46A0"),
        balancePence = o.optLong("balancePence", 0L),
        pointsBalance = o.optLong("pointsBalance", 0L),
        weeklyEarnedPence = o.optLong("weeklyEarnedPence", 0L),
        savedGoalPence = o.optLong("savedGoalPence", 0L),
        savingsGoalName = o.optString("savingsGoalName", ""),
        savingsGoalTargetPence = o.optLong("savingsGoalTargetPence", 2000L),
        personalBestPence = o.optLong("personalBestPence", 0L),
        currentStreakDays = o.optLong("currentStreakDays", 0L),
        excellentCount = o.optLong("excellentCount", 0L),
        excusedToday = o.optBoolean("excusedToday", false),
        weekCompletedDays = jsonToStringList(o.optJSONArray("weekCompletedDays")),
        completedDateKeys = jsonToStringList(o.optJSONArray("completedDateKeys")),
        giveBalancePence = o.optLong("giveBalancePence", 0L).coerceAtLeast(0L),
        ageMode = ChildAgeMode.fromRaw(o.optString("ageMode", ChildAgeMode.EARNER.name)).name,
        totalInterestEarnedPence = o.optLong("totalInterestEarnedPence", 0L).coerceAtLeast(0L),
        totalDonatedPence = o.optLong("totalDonatedPence", 0L).coerceAtLeast(0L),
        earnedBadgeIds = jsonToStringList(o.optJSONArray("earnedBadgeIds")),
        screenTimeBankMinutes = o.optLong("screenTimeBankMinutes", 0L).coerceAtLeast(0L),
        activeScreenSessionLabel = o.optString("activeScreenSessionLabel", ""),
        activeScreenSessionTotalSeconds = o.optLong("activeScreenSessionTotalSeconds", 0L).coerceAtLeast(0L),
        activeScreenSessionRemainingSeconds = o.optLong("activeScreenSessionRemainingSeconds", 0L).coerceAtLeast(0L),
        activeScreenSessionStartedEpochMs = o.optLong("activeScreenSessionStartedEpochMs", 0L).coerceAtLeast(0L),
        advanceOwedPence = o.optLong("advanceOwedPence", 0L).coerceAtLeast(0L),
        advanceWeeklyRepayPence = o.optLong("advanceWeeklyRepayPence", 0L).coerceAtLeast(0L),
        allowancePaused = o.optBoolean("allowancePaused", false),
        allowancePauseReason = o.optString("allowancePauseReason", ""),
        sickFreezeUntilIsoDate = o.optString("sickFreezeUntilIsoDate", ""),
        excusedDateKeys = jsonToStringList(o.optJSONArray("excusedDateKeys")),
        groundedUntilEpochMs = o.optLong("groundedUntilEpochMs", 0L).coerceAtLeast(0L),
        groundedReason = o.optString("groundedReason", ""),
        groundedLockRewards = o.optBoolean("groundedLockRewards", true),
        groundedLockScreenTime = o.optBoolean("groundedLockScreenTime", true),
        customWeeklyAllowancePence = o.optLong("customWeeklyAllowancePence", -1L).let { if (it < -1L) -1L else it },
        morningStartMinute = o.optInt("morningStartMinute", StandardTimeWindowEngine.USE_AGE_DEFAULT)
            .let { if (it < -1) -1 else it },
        afterSchoolStartMinute = o.optInt("afterSchoolStartMinute", StandardTimeWindowEngine.USE_AGE_DEFAULT)
            .let { if (it < -1) -1 else it },
        eveningStartMinute = o.optInt("eveningStartMinute", StandardTimeWindowEngine.USE_AGE_DEFAULT)
            .let { if (it < -1) -1 else it },
        auditBlockedDateKey = o.optString("auditBlockedDateKey", ""),
        auditBlockedReason = o.optString("auditBlockedReason", ""),
        auditBlockedItemId = o.optString("auditBlockedItemId", ""),
        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
        updatedAtEpochMs = o.optLong("updatedAtEpochMs", System.currentTimeMillis())
    )

    private fun standardToJson(s: DailyStandard) = JSONObject().apply {
        put("id", s.id)
        put("childId", s.childId)
        put("title", s.title)
        put("description", s.description)
        put("period", s.period)
        put("steps", stringListToJson(s.steps))
        put("schoolOnly", s.schoolOnly)
        put("sharedTeam", s.sharedTeam)
        put("inProgressToday", s.inProgressToday)
        put("completedToday", s.completedToday)
        put("verifiedByParent", s.verifiedByParent)
        put("flaggedNote", s.flaggedNote)
        put("rewardPence", s.rewardPence)
        put("sortOrder", s.sortOrder)
        put("activeDaysMask", WeekdayScheduleMask.normalize(s.activeDaysMask))
        put("requiresPhotoProof", s.requiresPhotoProof)
        put("auditStatus", s.auditStatus)
        put("auditNote", s.auditNote)
        put("auditBeforeCapturedAtMs", s.auditBeforeCapturedAtMs)
        put("auditAfterCapturedAtMs", s.auditAfterCapturedAtMs)
        put("auditLoggedAtMs", s.auditLoggedAtMs)
        put("auditDateKey", s.auditDateKey)
        put("auditPrevCompleted", s.auditPrevCompleted)
        put("auditBeforeThumbId", s.auditBeforeThumbId)
        put("auditAfterThumbId", s.auditAfterThumbId)
        put("progressDateKey", s.progressDateKey)
        put("createdAtEpochMs", s.createdAtEpochMs)
        put("updatedAtEpochMs", s.updatedAtEpochMs)
    }

    private fun jsonToStandard(o: JSONObject) = DailyStandard(
        id = o.optString("id"),
        childId = o.optString("childId"),
        title = o.optString("title"),
        description = o.optString("description"),
        period = o.optString("period", StandardPeriod.MORNING.name),
        steps = jsonToStringList(o.optJSONArray("steps")),
        schoolOnly = o.optBoolean("schoolOnly", false),
        sharedTeam = o.optBoolean("sharedTeam", false),
        inProgressToday = o.optBoolean("inProgressToday", false),
        completedToday = o.optBoolean("completedToday", false),
        verifiedByParent = o.optBoolean("verifiedByParent", false),
        flaggedNote = o.optString("flaggedNote", ""),
        rewardPence = o.optLong("rewardPence", 50L),
        sortOrder = o.optLong("sortOrder", 0L),
        activeDaysMask = WeekdayScheduleMask.normalize(o.optInt("activeDaysMask", WeekdayScheduleMask.ALL_DAYS)),
        requiresPhotoProof = o.optBoolean("requiresPhotoProof", false),
        auditStatus = AuditStatus.fromRaw(o.optString("auditStatus", AuditStatus.NONE.name)).name,
        auditNote = o.optString("auditNote", ""),
        auditBeforeCapturedAtMs = o.optLong("auditBeforeCapturedAtMs", 0L).coerceAtLeast(0L),
        auditAfterCapturedAtMs = o.optLong("auditAfterCapturedAtMs", 0L).coerceAtLeast(0L),
        auditLoggedAtMs = o.optLong("auditLoggedAtMs", 0L).coerceAtLeast(0L),
        auditDateKey = o.optString("auditDateKey", ""),
        auditPrevCompleted = o.optBoolean("auditPrevCompleted", false),
        auditBeforeThumbId = o.optString("auditBeforeThumbId", ""),
        auditAfterThumbId = o.optString("auditAfterThumbId", ""),
        progressDateKey = o.optString("progressDateKey", ""),
        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
        updatedAtEpochMs = o.optLong("updatedAtEpochMs", System.currentTimeMillis())
    )

    private fun choreToJson(c: ChoreJob) = JSONObject().apply {
        put("id", c.id)
        put("title", c.title)
        put("description", c.description)
        put("category", c.category)
        put("rewardPence", c.rewardPence)
        put("rewardPoints", c.rewardPoints)
        put("rewardType", c.rewardType)
        put("durationMins", c.durationMins)
        put("capLabel", c.capLabel)
        put("scheduleType", c.scheduleType)
        put("dueDateEpochMs", c.dueDateEpochMs)
        put("assignedChildId", c.assignedChildId)
        put("claimedByChildId", c.claimedByChildId)
        put("status", c.status)
        put("steps", stringListToJson(c.steps))
        put("cooldownHours", c.cooldownHours)
        put("cooldownUntilEpochMs", c.cooldownUntilEpochMs)
        put("lastApprovedBy", c.lastApprovedBy)
        put("rejectedReason", c.rejectedReason)
        put("hasBeforePhoto", c.hasBeforePhoto)
        put("hasAfterPhoto", c.hasAfterPhoto)
        put("qualityBonusAwarded", c.qualityBonusAwarded)
        put("timerStartedEpochMs", c.timerStartedEpochMs)
        put("timerRemainingSeconds", c.timerRemainingSeconds)
        put("rotationChildIds", stringListToJson(c.rotationChildIds))
        put("rotationCursor", c.rotationCursor)
        put("screenTimeMinutes", c.screenTimeMinutes)
        put("isKidProposal", c.isKidProposal)
        put("proposedByChildId", c.proposedByChildId)
        put("activeDaysMask", WeekdayScheduleMask.normalize(c.activeDaysMask))
        put("requiresPhotoProof", c.requiresPhotoProof)
        put("auditStatus", c.auditStatus)
        put("auditNote", c.auditNote)
        put("auditBeforeCapturedAtMs", c.auditBeforeCapturedAtMs)
        put("auditAfterCapturedAtMs", c.auditAfterCapturedAtMs)
        put("auditLoggedAtMs", c.auditLoggedAtMs)
        put("auditDateKey", c.auditDateKey)
        put("auditPrevStatus", c.auditPrevStatus)
        put("auditBeforeThumbId", c.auditBeforeThumbId)
        put("auditAfterThumbId", c.auditAfterThumbId)
        put("createdAtEpochMs", c.createdAtEpochMs)
        put("updatedAtEpochMs", c.updatedAtEpochMs)
    }

    private fun jsonToChore(o: JSONObject) = ChoreJob(
        id = o.optString("id"),
        title = o.optString("title"),
        description = o.optString("description"),
        category = o.optString("category", ChoreCategory.HOUSEHOLD.name),
        rewardPence = o.optLong("rewardPence", 100L),
        rewardPoints = o.optLong("rewardPoints", 100L),
        rewardType = o.optString("rewardType", ChoreRewardType.MONEY.name),
        durationMins = o.optLong("durationMins", 15L),
        capLabel = o.optString("capLabel", ""),
        scheduleType = o.optString("scheduleType", ChoreScheduleType.ONE_TIME.name),
        dueDateEpochMs = o.optLong("dueDateEpochMs", 0L),
        assignedChildId = o.optString("assignedChildId", ""),
        claimedByChildId = o.optString("claimedByChildId", ""),
        status = o.optString("status", ChoreStatus.AVAILABLE.name),
        steps = jsonToStringList(o.optJSONArray("steps")),
        cooldownHours = o.optLong("cooldownHours", 0L),
        cooldownUntilEpochMs = o.optLong("cooldownUntilEpochMs", 0L),
        lastApprovedBy = o.optString("lastApprovedBy", ""),
        rejectedReason = o.optString("rejectedReason", ""),
        hasBeforePhoto = o.optBoolean("hasBeforePhoto", false),
        hasAfterPhoto = o.optBoolean("hasAfterPhoto", false),
        qualityBonusAwarded = o.optBoolean("qualityBonusAwarded", false),
        timerStartedEpochMs = o.optLong("timerStartedEpochMs", 0L).coerceAtLeast(0L),
        timerRemainingSeconds = o.optLong("timerRemainingSeconds", 0L).coerceAtLeast(0L),
        rotationChildIds = jsonToStringList(o.optJSONArray("rotationChildIds")),
        rotationCursor = o.optInt("rotationCursor", 0).coerceAtLeast(0),
        screenTimeMinutes = o.optLong("screenTimeMinutes", 0L).coerceAtLeast(0L),
        isKidProposal = o.optBoolean("isKidProposal", false),
        proposedByChildId = o.optString("proposedByChildId", ""),
        activeDaysMask = WeekdayScheduleMask.normalize(o.optInt("activeDaysMask", WeekdayScheduleMask.ALL_DAYS)),
        requiresPhotoProof = o.optBoolean("requiresPhotoProof", false),
        auditStatus = AuditStatus.fromRaw(o.optString("auditStatus", AuditStatus.NONE.name)).name,
        auditNote = o.optString("auditNote", ""),
        auditBeforeCapturedAtMs = o.optLong("auditBeforeCapturedAtMs", 0L).coerceAtLeast(0L),
        auditAfterCapturedAtMs = o.optLong("auditAfterCapturedAtMs", 0L).coerceAtLeast(0L),
        auditLoggedAtMs = o.optLong("auditLoggedAtMs", 0L).coerceAtLeast(0L),
        auditDateKey = o.optString("auditDateKey", ""),
        auditPrevStatus = o.optString("auditPrevStatus", ""),
        auditBeforeThumbId = o.optString("auditBeforeThumbId", ""),
        auditAfterThumbId = o.optString("auditAfterThumbId", ""),
        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
        updatedAtEpochMs = o.optLong("updatedAtEpochMs", System.currentTimeMillis())
    )

    private fun rewardToJson(r: RewardItem) = JSONObject().apply {
        put("id", r.id)
        put("title", r.title)
        put("description", r.description)
        put("category", r.category)
        put("costPence", r.costPence)
        put("costPoints", r.costPoints)
        put("iconKey", r.iconKey)
        put("active", r.active)
        put("screenTimeMinutes", r.screenTimeMinutes)
        put("createdAtEpochMs", r.createdAtEpochMs)
        put("updatedAtEpochMs", r.updatedAtEpochMs)
    }

    private fun jsonToReward(o: JSONObject) = RewardItem(
        id = o.optString("id"),
        title = o.optString("title"),
        description = o.optString("description"),
        category = o.optString("category", RewardCategory.SCREEN_TIME.name),
        costPence = o.optLong("costPence", 200L),
        costPoints = o.optLong("costPoints", 200L),
        iconKey = o.optString("iconKey", "tv"),
        active = o.optBoolean("active", true),
        screenTimeMinutes = o.optLong("screenTimeMinutes", 0L).coerceAtLeast(0L),
        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
        updatedAtEpochMs = o.optLong("updatedAtEpochMs", System.currentTimeMillis())
    )

    private fun txToJson(t: WalletTransaction) = JSONObject().apply {
        put("id", t.id)
        put("childId", t.childId)
        put("childName", t.childName)
        put("title", t.title)
        put("type", t.type)
        put("amountPence", t.amountPence)
        put("pointsDelta", t.pointsDelta)
        put("status", t.status)
        put("rewardId", t.rewardId)
        put("spendCategory", SpendCategory.fromRaw(t.spendCategory).name)
        put("screenTimeMinutes", t.screenTimeMinutes)
        put("createdAtEpochMs", t.createdAtEpochMs)
        put("updatedAtEpochMs", t.updatedAtEpochMs)
    }

    private fun jsonToTx(o: JSONObject) = WalletTransaction(
        id = o.optString("id"),
        childId = o.optString("childId"),
        childName = o.optString("childName"),
        title = o.optString("title"),
        type = o.optString("type", TransactionType.EARN_CHORE.name),
        amountPence = o.optLong("amountPence", 0L),
        pointsDelta = o.optLong("pointsDelta", 0L),
        status = o.optString("status", TransactionStatus.COMPLETED.name),
        rewardId = o.optString("rewardId", ""),
        spendCategory = SpendCategory.fromRaw(o.optString("spendCategory", SpendCategory.OTHER.name)).name,
        screenTimeMinutes = o.optLong("screenTimeMinutes", 0L),
        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
        updatedAtEpochMs = o.optLong("updatedAtEpochMs", System.currentTimeMillis())
    )

    private fun spotToJson(s: SpotCheckItem) = JSONObject().apply {
        put("id", s.id)
        put("childId", s.childId)
        put("childName", s.childName)
        put("room", s.room)
        put("status", s.status)
        put("note", s.note)
        put("photoCount", s.photoCount)
        put("createdAtEpochMs", s.createdAtEpochMs)
        put("updatedAtEpochMs", s.updatedAtEpochMs)
    }

    private fun jsonToSpot(o: JSONObject) = SpotCheckItem(
        id = o.optString("id"),
        childId = o.optString("childId"),
        childName = o.optString("childName"),
        room = o.optString("room", "Bedroom"),
        status = o.optString("status", SpotCheckStatus.REQUESTED.name),
        note = o.optString("note", ""),
        photoCount = o.optLong("photoCount", 0L),
        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
        updatedAtEpochMs = o.optLong("updatedAtEpochMs", System.currentTimeMillis())
    )

    private fun issueToJson(i: IssueLogItem) = JSONObject().apply {
        put("id", i.id)
        put("childId", i.childId)
        put("childName", i.childName)
        put("title", i.title)
        put("notes", i.notes)
        put("deductionPence", i.deductionPence)
        put("appealStatus", i.appealStatus)
        put("appealNote", i.appealNote)
        put("createdAtEpochMs", i.createdAtEpochMs)
        put("updatedAtEpochMs", i.updatedAtEpochMs)
    }

    private fun jsonToIssue(o: JSONObject) = IssueLogItem(
        id = o.optString("id"),
        childId = o.optString("childId"),
        childName = o.optString("childName"),
        title = o.optString("title"),
        notes = o.optString("notes", ""),
        deductionPence = o.optLong("deductionPence", 0L),
        appealStatus = o.optString("appealStatus", AppealStatus.NONE.name),
        appealNote = o.optString("appealNote", ""),
        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
        updatedAtEpochMs = o.optLong("updatedAtEpochMs", System.currentTimeMillis())
    )

    private fun presetToJson(p: BehaviorPreset) = JSONObject().apply {
        put("id", p.id)
        put("label", p.label)
        put("amountPence", p.amountPence)
        put("positive", p.positive)
        put("createdAtEpochMs", p.createdAtEpochMs)
        put("updatedAtEpochMs", p.updatedAtEpochMs)
    }

    private fun jsonToPreset(o: JSONObject) = BehaviorPreset(
        id = o.optString("id"),
        label = o.optString("label"),
        amountPence = o.optLong("amountPence", 50L),
        positive = o.optBoolean("positive", true),
        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
        updatedAtEpochMs = o.optLong("updatedAtEpochMs", System.currentTimeMillis())
    )

    private fun noticeToJson(n: BehaviorNotice) = JSONObject().apply {
        put("id", n.id)
        put("childId", n.childId)
        put("label", n.label)
        put("amountPence", n.amountPence)
        put("dismissed", n.dismissed)
        put("createdAtEpochMs", n.createdAtEpochMs)
        put("updatedAtEpochMs", n.updatedAtEpochMs)
    }

    private fun jsonToNotice(o: JSONObject) = BehaviorNotice(
        id = o.optString("id"),
        childId = o.optString("childId"),
        label = o.optString("label"),
        amountPence = o.optLong("amountPence", 0L),
        dismissed = o.optBoolean("dismissed", false),
        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
        updatedAtEpochMs = o.optLong("updatedAtEpochMs", System.currentTimeMillis())
    )

    private fun pairedToJson(p: PairedDevice) = JSONObject().apply {
        put("peerId", p.peerId)
        put("deviceName", p.deviceName)
        put("linkedChildId", p.linkedChildId)
        put("linkedChildName", p.linkedChildName)
        put("pairingToken", p.pairingToken)
        put("lastSyncedEpochMs", p.lastSyncedEpochMs)
        put("remoteResetArmed", p.remoteResetArmed)
        put("lastRemoteResetEpochMs", p.lastRemoteResetEpochMs)
        put("createdAtEpochMs", p.createdAtEpochMs)
        put("updatedAtEpochMs", p.updatedAtEpochMs)
    }

    private fun jsonToPaired(o: JSONObject) = PairedDevice(
        peerId = o.optString("peerId"),
        deviceName = o.optString("deviceName"),
        linkedChildId = o.optString("linkedChildId"),
        linkedChildName = o.optString("linkedChildName"),
        pairingToken = o.optString("pairingToken"),
        lastSyncedEpochMs = o.optLong("lastSyncedEpochMs", 0L),
        remoteResetArmed = o.optBoolean("remoteResetArmed", false),
        lastRemoteResetEpochMs = o.optLong("lastRemoteResetEpochMs", 0L),
        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
        updatedAtEpochMs = o.optLong("updatedAtEpochMs", System.currentTimeMillis())
    )

    private fun wishToJson(w: WishListItem) = JSONObject().apply {
        put("id", w.id)
        put("childId", w.childId)
        put("title", w.title)
        put("targetPence", w.targetPence)
        put("category", w.category)
        put("notes", w.notes)
        put("priority", w.priority)
        put("hasPhoto", w.hasPhoto)
        put("purchased", w.purchased)
        put("createdAtEpochMs", w.createdAtEpochMs)
        put("updatedAtEpochMs", w.updatedAtEpochMs)
    }

    private fun jsonToWish(o: JSONObject) = WishListItem(
        id = o.optString("id"),
        childId = o.optString("childId"),
        title = o.optString("title"),
        targetPence = o.optLong("targetPence", 1000L),
        category = o.optString("category", WishCategory.TOYS_GAMES.name),
        notes = o.optString("notes", ""),
        priority = o.optInt("priority", 1),
        hasPhoto = o.optBoolean("hasPhoto", false),
        purchased = o.optBoolean("purchased", false),
        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
        updatedAtEpochMs = o.optLong("updatedAtEpochMs", System.currentTimeMillis())
    )

    private fun perkProposalToJson(p: PerkProposal) = JSONObject().apply {
        put("id", p.id)
        put("childId", p.childId)
        put("childName", p.childName)
        put("title", p.title)
        put("category", p.category)
        put("suggestedCostPence", p.suggestedCostPence)
        put("note", p.note)
        put("status", p.status)
        put("createdAtEpochMs", p.createdAtEpochMs)
        put("updatedAtEpochMs", p.updatedAtEpochMs)
    }

    private fun jsonToPerkProposal(o: JSONObject) = PerkProposal(
        id = o.optString("id"),
        childId = o.optString("childId"),
        childName = o.optString("childName"),
        title = o.optString("title"),
        category = RewardCategory.fromRaw(o.optString("category", RewardCategory.TREATS.name)).name,
        suggestedCostPence = o.optLong("suggestedCostPence", 200L).coerceAtLeast(0L),
        note = o.optString("note", ""),
        status = PerkProposalStatus.fromRaw(o.optString("status", PerkProposalStatus.PENDING.name)).name,
        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
        updatedAtEpochMs = o.optLong("updatedAtEpochMs", System.currentTimeMillis())
    )

    private fun tombstoneToJson(t: SyncTombstone) = JSONObject().apply {
        put("entityType", t.entityType)
        put("entityId", t.entityId)
        put("deletedAtEpochMs", t.deletedAtEpochMs)
    }

    private fun jsonToTombstone(o: JSONObject) = SyncTombstone(
        entityType = o.optString("entityType", ""),
        entityId = o.optString("entityId", ""),
        deletedAtEpochMs = o.optLong("deletedAtEpochMs", 0L).coerceAtLeast(0L)
    )
}
