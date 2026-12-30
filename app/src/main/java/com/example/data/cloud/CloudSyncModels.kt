package com.example.data.cloud

import androidx.annotation.Keep
import com.example.data.BehaviorNotice
import com.example.data.BehaviorPreset
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.IssueLogItem
import com.example.data.PerkProposal
import com.example.data.RewardItem
import com.example.data.SpotCheckItem
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.WalletTransaction
import com.example.data.WishListItem
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.security.SecureRandom

enum class CloudSyncStatus(val label: String) {
    LOCAL_ONLY("Local Only"),
    SIGNING_IN("Signing In…"),
    SYNCING("Syncing…"),
    SYNCED("Synced"),
    OFFLINE_QUEUED("Offline · Queued"),
    DISCONNECTED("Disconnected"),
    ERROR("Sync Issue")
}

enum class CloudResetOutcome {
    LOCAL_ONLY,
    DELETED_CLOUD_HOUSEHOLD,
    UNLINKED_COPARENT_DEVICE
}

sealed interface ResetHouseholdUiState {
    data object Idle : ResetHouseholdUiState
    data class InProgress(val message: String) : ResetHouseholdUiState
    data class Error(val message: String) : ResetHouseholdUiState
}

data class CloudInvite(
    val code: String = "",
    val householdId: String = "",
    val householdName: String = "",
    val role: String = "parent",
    val linkedChildId: String = "",
    val linkedChildName: String = "",
    val expiresAtEpochMs: Long = 0L,
    val redeemed: Boolean = false
) {
    val qrPayload: String get() = "${InviteTokenPolicy.INVITE_URI_PREFIX}$code"
    val shareLink: String get() = "${InviteTokenPolicy.INVITE_URI_PREFIX}$code"
    val isHighEntropyToken: Boolean get() = InviteTokenPolicy.isHighEntropyToken(code)
    fun isExpiredAt(nowEpochMs: Long = System.currentTimeMillis()): Boolean =
        expiresAtEpochMs <= 0L || nowEpochMs >= expiresAtEpochMs
}

/**
 * High-entropy single-use Cloud Sync invite token policy and validation helpers.
 *
 * Security model & remaining backend requirements:
 * - New invites ALWAYS use a 24-character CSPRNG token from an unambiguous 58-char alphabet
 *   (~140.6 bits of entropy, 58^24 keyspace) in both QR payloads and share links, eliminating
 *   online guessing attacks against guessable 6-digit codes.
 * - Legacy 6-digit codes remain accepted only during redemption/revocation of pre-existing,
 *   unexpired invites created before upgrade (`firestore.rules` blocks creating new 6-digit docs).
 * - Remaining backend hardening required for production defense-in-depth (cannot be enforced by
 *   Firestore Security Rules alone without Cloud Functions):
 *     1. Move invite lookup & redemption into an authenticated, rate-limited Cloud Function
 *        (`redeemHouseholdInvite`) with per-UID/per-IP throttling and backoff, then tighten
 *        `invites/{code}` `allow get` to `isHouseholdParent(existing().householdId)` only.
 *     2. Enforce Firebase App Check (Play Integrity) across Firestore and Cloud Functions so
 *        automated scripts cannot probe `/invites/{code}` directly.
 */
object InviteTokenPolicy {
    const val INVITE_URI_PREFIX = "tidypay://join/"
    const val TOKEN_LENGTH = 24
    const val MIN_HIGH_ENTROPY_TOKEN_LENGTH = 20
    const val MAX_TOKEN_LENGTH = 64
    const val INVITE_TTL_MS = 15L * 60L * 1000L
    const val MAX_ALLOWED_INVITE_TTL_MS = 16L * 60L * 1000L

    // Unambiguous Base58 alphabet (no 0/O/I/l confusion, 100% URL-safe & Firestore doc-ID valid)
    const val TOKEN_ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"

    private val HIGH_ENTROPY_REGEX = Regex("^[A-Za-z0-9_\\-]{20,64}$")
    private val LEGACY_SIX_DIGIT_REGEX = Regex("^[0-9]{6}$")
    private val ALL_DIGITS_REGEX = Regex("^[0-9]+$")

    fun generateToken(random: SecureRandom = SecureRandom()): String {
        while (true) {
            val sb = StringBuilder(TOKEN_LENGTH)
            for (i in 0 until TOKEN_LENGTH) {
                sb.append(TOKEN_ALPHABET[random.nextInt(TOKEN_ALPHABET.length)])
            }
            val candidate = sb.toString()
            if (!ALL_DIGITS_REGEX.matches(candidate)) {
                return candidate
            }
        }
    }

    /**
     * Normalizes raw manual input, pasted share links, or QR deep-link URIs (`tidypay://join/<token>`).
     */
    fun normalizeInviteInput(raw: String): String {
        val trimmed = raw.trim()
        val idx = trimmed.indexOf(INVITE_URI_PREFIX, ignoreCase = true)
        val extracted = if (idx >= 0) {
            trimmed.substring(idx + INVITE_URI_PREFIX.length)
        } else {
            trimmed
        }
        return extracted
            .substringBefore('?')
            .substringBefore('#')
            .trim()
            .trim('/')
            .filter { !it.isWhitespace() }
            .take(MAX_TOKEN_LENGTH)
    }

    fun isHighEntropyToken(token: String): Boolean =
        HIGH_ENTROPY_REGEX.matches(token) && !ALL_DIGITS_REGEX.matches(token)

    fun isLegacySixDigitCode(token: String): Boolean =
        LEGACY_SIX_DIGIT_REGEX.matches(token)

    fun isAcceptableRedeemToken(token: String): Boolean =
        isHighEntropyToken(token) || isLegacySixDigitCode(token)

    fun buildShareMessage(invite: CloudInvite): String {
        val targetLabel = if (invite.role == "child") {
            "your ${invite.linkedChildName.ifBlank { "child" }} TidyPay profile"
        } else {
            "the ${invite.householdName.ifBlank { "family" }} TidyPay household"
        }
        return "Join $targetLabel in TidyPay (single-use link, expires in 15 min):\n" +
            "${invite.shareLink}\n\n" +
            "Or paste invite token: ${invite.code}"
    }

    fun validateCreationExpiryBounds(
        nowEpochMs: Long,
        expiresAtEpochMs: Long
    ): Boolean {
        val ttl = expiresAtEpochMs - nowEpochMs
        return ttl in 1L..MAX_ALLOWED_INVITE_TTL_MS
    }
}

data class InviteDocumentSnapshotData(
    val exists: Boolean,
    val token: String,
    val householdId: String = "",
    val householdName: String = "",
    val role: String = "parent",
    val linkedChildId: String = "",
    val redeemed: Boolean = false,
    val redeemedByUid: String = "",
    val createdAtEpochMs: Long? = null,
    val expiresAtEpochMs: Long? = null,
    val redeemedAtEpochMs: Long? = null
)

sealed interface InviteValidationOutcome {
    data class Valid(val data: InviteDocumentSnapshotData) : InviteValidationOutcome
    data class Invalid(val reason: String) : InviteValidationOutcome
}

/**
 * Pure validator enforcing token format, single-use replay rejection, and strict expiry bounds
 * (`expiresAt > now`, `expiresAt <= now + 16m`, and `0 < expiresAt - createdAt <= 16m`) before redemption.
 */
fun validateInviteDocumentForRedemption(
    invite: InviteDocumentSnapshotData,
    nowEpochMs: Long
): InviteValidationOutcome {
    if (!InviteTokenPolicy.isAcceptableRedeemToken(invite.token)) {
        return InviteValidationOutcome.Invalid("Enter a valid invite link or token from your parent's Admin HQ.")
    }
    if (!invite.exists) {
        return InviteValidationOutcome.Invalid("Invite token not found or already revoked.")
    }
    if (invite.redeemed || invite.redeemedByUid.isNotBlank() || invite.redeemedAtEpochMs != null) {
        return InviteValidationOutcome.Invalid("That invite has already been used.")
    }
    val expiresAt = invite.expiresAtEpochMs
        ?: return InviteValidationOutcome.Invalid("That invite is missing an expiry time. Ask a parent for a new invite.")
    if (expiresAt <= nowEpochMs) {
        return InviteValidationOutcome.Invalid("That invite has expired. Ask a parent for a new invite.")
    }
    if (expiresAt - nowEpochMs > InviteTokenPolicy.MAX_ALLOWED_INVITE_TTL_MS) {
        return InviteValidationOutcome.Invalid("That invite has an invalid expiry window. Ask a parent for a new invite.")
    }
    val createdAt = invite.createdAtEpochMs
    if (createdAt != null) {
        val ttlFromCreation = expiresAt - createdAt
        if (ttlFromCreation <= 0L || ttlFromCreation > InviteTokenPolicy.MAX_ALLOWED_INVITE_TTL_MS) {
            return InviteValidationOutcome.Invalid("That invite exceeded its allowed expiry window. Ask a parent for a new invite.")
        }
    }
    if (invite.householdId.isBlank()) {
        return InviteValidationOutcome.Invalid("That invite is missing household details. Ask a parent for a new invite.")
    }
    if (invite.role !in setOf("parent", "child")) {
        return InviteValidationOutcome.Invalid("That invite has an unrecognized role.")
    }
    if (invite.role == "child" && invite.linkedChildId.isBlank()) {
        return InviteValidationOutcome.Invalid("That child invite is missing its linked profile.")
    }
    return InviteValidationOutcome.Valid(invite)
}

data class CloudMemberInfo(
    val uid: String = "",
    val role: String = "parent",
    val linkedChildId: String = "",
    val displayName: String = ""
)

data class CloudSessionState(
    val isSignedIn: Boolean = false,
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val householdId: String = "",
    val householdName: String = "",
    val role: String = "parent",
    val linkedChildId: String = "",
    val isHouseholdOwner: Boolean = false,
    val syncStatus: CloudSyncStatus = CloudSyncStatus.LOCAL_ONLY,
    val pendingWritesCount: Int = 0,
    val lastSyncedEpochMs: Long = 0L,
    val memberCount: Int = 0,
    val members: List<CloudMemberInfo> = emptyList(),
    val activeInvite: CloudInvite? = null,
    val statusMessage: String? = null,
    val isBusy: Boolean = false,
    val migrationProgress: String? = null,
    val hasPreviousCloudLink: Boolean = false,
    val wasHouseholdOwnerBeforeSignOut: Boolean = false
) {
    val isLinkedToHousehold: Boolean get() = isSignedIn && householdId.isNotBlank()
    val isCloudChildDevice: Boolean get() = isLinkedToHousehold && role == "child" && linkedChildId.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class FsUserLink(
    val householdId: String = "",
    val role: String = "parent",
    val linkedChildId: String = "",
    val displayName: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsMember(
    @DocumentId val id: String = "",
    val uid: String = "",
    val role: String = "parent",
    val linkedChildId: String = "",
    val displayName: String = "",
    val inviteCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsInvite(
    @DocumentId val code: String = "",
    val householdId: String = "",
    val householdName: String = "",
    val role: String = "parent",
    val linkedChildId: String = "",
    val createdByUid: String = "",
    val redeemed: Boolean = false,
    val redeemedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    val redeemedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsTransaction(
    @DocumentId val id: String = "",
    val childId: String = "",
    val childName: String = "",
    val title: String = "",
    val type: String = TransactionType.EARN_CHORE.name,
    val amountPence: Long = 0L,
    val pointsDelta: Long = 0L,
    val status: String = TransactionStatus.COMPLETED.name,
    val rewardId: String = "",
    val spendCategory: String = "OTHER",
    val screenTimeMinutes: Long = 0L,
    val createdByUid: String = "",
    val createdAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toDomain(): WalletTransaction = WalletTransaction(
        id = id,
        childId = childId,
        childName = childName,
        title = title,
        type = type,
        amountPence = amountPence,
        pointsDelta = pointsDelta,
        status = status,
        rewardId = rewardId,
        spendCategory = spendCategory,
        screenTimeMinutes = screenTimeMinutes.coerceIn(0L, 1440L),
        createdAtEpochMs = createdAtEpochMs.takeIf { it > 0L } ?: (createdAt?.toDate()?.time ?: System.currentTimeMillis()),
        updatedAtEpochMs = createdAtEpochMs.takeIf { it > 0L } ?: (createdAt?.toDate()?.time ?: System.currentTimeMillis())
    )
}

@Keep
@IgnoreExtraProperties
data class FsChore(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "HOUSEHOLD",
    val rewardPence: Long = 0L,
    val rewardPoints: Long = 0L,
    val rewardType: String = "MONEY",
    val durationMins: Long = 15L,
    val capLabel: String = "Daily cap: 1x",
    val scheduleType: String = "ONE_TIME",
    val dueDateEpochMs: Long = 0L,
    val assignedChildId: String = "",
    val claimedByChildId: String = "",
    val status: String = "AVAILABLE",
    val steps: List<String> = emptyList(),
    val cooldownHours: Long = 0L,
    val cooldownUntilEpochMs: Long = 0L,
    val lastApprovedBy: String = "",
    val rejectedReason: String = "",
    val hasBeforePhoto: Boolean = false,
    val hasAfterPhoto: Boolean = false,
    val qualityBonusAwarded: Boolean = false,
    val timerStartedEpochMs: Long = 0L,
    val timerRemainingSeconds: Long = 0L,
    val rotationChildIds: List<String> = emptyList(),
    val rotationCursor: Int = 0,
    val screenTimeMinutes: Long = 0L,
    @get:PropertyName("kidProposal") @PropertyName("kidProposal")
    val isKidProposal: Boolean = false,
    val proposedByChildId: String = "",
    val activeDaysMask: Int = 127,
    val updatedAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- Map Serializers (never include @DocumentId "id", always filter nulls, always use serverTimestamp) ---

internal fun FamilySettings.toHouseholdMap(ownerUid: String, includeCreatedAt: Boolean): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
        "familyName" to familyName.ifBlank { "My Family" }.take(60),
        "ownerUid" to ownerUid,
        "currencySymbol" to currencySymbol.ifBlank { "£" }.take(4),
        "pointsPerPound" to pointsPerPound.coerceIn(1L, 1000L),
        "weeklyBudgetPence" to weeklyBudgetPence.coerceIn(100L, 1_000_000L),
        "standardsUnlockDays" to standardsUnlockDays.coerceIn(1L, 7L),
        "payoutSchedule" to payoutSchedule,
        "lastDailyResetDate" to lastDailyResetDate.take(20),
        "lastWeeklyResetKey" to lastWeeklyResetKey.take(20),
        "lastInterestWeekKey" to lastInterestWeekKey.take(20),
        "lastAllowanceWeekKey" to lastAllowanceWeekKey.take(20),
        "lastAutoPaydayPeriodKey" to lastAutoPaydayPeriodKey.take(20),
        "schoolCalendarRegionId" to schoolCalendarRegionId.take(64),
        "customInsetDates" to customInsetDates.take(40),
        "spendSplitPct" to spendSplitPct.coerceIn(0, 100),
        "saveSplitPct" to saveSplitPct.coerceIn(0, 100),
        "giveSplitPct" to giveSplitPct.coerceIn(0, 100),
        "savingsInterestRateBps" to savingsInterestRateBps.coerceIn(0, 5000),
        "parentMatchPercent" to parentMatchPercent.coerceIn(0, 500),
        "sharedGoalTitle" to sharedGoalTitle.take(80),
        "sharedGoalTargetPence" to sharedGoalTargetPence.coerceIn(0L, 10_000_000L),
        "sharedGoalSavedPence" to sharedGoalSavedPence.coerceIn(0L, 10_000_000L),
        "sharedGoalActive" to sharedGoalActive,
        "sharedGoalResetEpochMs" to sharedGoalResetEpochMs.coerceAtLeast(0L),
        "allowanceEnabled" to allowanceEnabled,
        "weeklyAllowancePence" to weeklyAllowancePence.coerceIn(0L, 1_000_000L),
        "allowanceRequiresStandards" to allowanceRequiresStandards,
        "streakBonusPence" to streakBonusPence.coerceIn(0L, 1_000_000L),
        "completedPaydaysCount" to completedPaydaysCount.coerceAtLeast(0),
        "autoPaydayEnabled" to autoPaydayEnabled,
        "autoPaydayDayOfWeek" to autoPaydayDayOfWeek.coerceIn(1, 7),
        "autoPaydayHour" to autoPaydayHour.coerceIn(0, 23),
        "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (includeCreatedAt) map["createdAt"] = FieldValue.serverTimestamp()
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
}

internal fun FamilySettings.toHouseholdUpdateMap(): Map<String, Any> =
    toHouseholdMap(ownerUid = "", includeCreatedAt = false) - "ownerUid"

internal fun FamilySettings.toParentPrivateMap(): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
        "pinHash" to pinHash.take(256),
        "pinSalt" to pinSalt.take(256),
        "recoveryCodeHash" to recoveryCodeHash.take(256),
        "recoveryCodeSalt" to recoveryCodeSalt.take(256),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
}

internal fun FamilySettings.toParentPrivateSignature(): String =
    "$pinHash|$pinSalt|$recoveryCodeHash|$recoveryCodeSalt"

internal fun ChildProfile.toFirestoreMap(includeCreatedAt: Boolean): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
        "name" to name.ifBlank { "Child" }.take(40),
        "initial" to displayInitial.take(4),
        "avatarColorHex" to avatarColorHex.ifBlank { "#4F46E5" }.take(9),
        "balancePence" to balancePence,
        "pointsBalance" to pointsBalance,
        "weeklyEarnedPence" to weeklyEarnedPence,
        "savedGoalPence" to savedGoalPence,
        "savingsGoalName" to savingsGoalName.take(60),
        "savingsGoalTargetPence" to savingsGoalTargetPence,
        "personalBestPence" to personalBestPence,
        "currentStreakDays" to currentStreakDays,
        "excellentCount" to excellentCount,
        "excusedToday" to excusedToday,
        "weekCompletedDays" to weekCompletedDays.take(14),
        "completedDateKeys" to completedDateKeys.take(400),
        "giveBalancePence" to giveBalancePence,
        "ageMode" to ageMode,
        "totalInterestEarnedPence" to totalInterestEarnedPence,
        "totalDonatedPence" to totalDonatedPence,
        "earnedBadgeIds" to earnedBadgeIds.take(100),
        "screenTimeBankMinutes" to screenTimeBankMinutes,
        "activeScreenSessionLabel" to activeScreenSessionLabel.take(80),
        "activeScreenSessionTotalSeconds" to activeScreenSessionTotalSeconds,
        "activeScreenSessionRemainingSeconds" to activeScreenSessionRemainingSeconds,
        "activeScreenSessionStartedEpochMs" to activeScreenSessionStartedEpochMs,
        "advanceOwedPence" to advanceOwedPence,
        "advanceWeeklyRepayPence" to advanceWeeklyRepayPence,
        "allowancePaused" to allowancePaused,
        "allowancePauseReason" to allowancePauseReason.take(120),
        "sickFreezeUntilIsoDate" to sickFreezeUntilIsoDate.take(20),
        "excusedDateKeys" to excusedDateKeys.take(400),
        "groundedUntilEpochMs" to groundedUntilEpochMs,
        "groundedReason" to groundedReason.take(120),
        "groundedLockRewards" to groundedLockRewards,
        "groundedLockScreenTime" to groundedLockScreenTime,
        "customWeeklyAllowancePence" to customWeeklyAllowancePence,
        "morningStartMinute" to morningStartMinute,
        "afterSchoolStartMinute" to afterSchoolStartMinute,
        "eveningStartMinute" to eveningStartMinute,
        "auditBlockedDateKey" to auditBlockedDateKey.take(20),
        "auditBlockedReason" to auditBlockedReason.take(160),
        "auditBlockedItemId" to auditBlockedItemId.take(128),
        "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (includeCreatedAt) map["createdAt"] = FieldValue.serverTimestamp()
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
}

internal fun ChildProfile.toSettlementUpdateMap(): Map<String, Any> = mapOf(
    "balancePence" to balancePence,
    "pointsBalance" to pointsBalance,
    "savedGoalPence" to savedGoalPence,
    "giveBalancePence" to giveBalancePence,
    "totalDonatedPence" to totalDonatedPence,
    "screenTimeBankMinutes" to screenTimeBankMinutes,
    "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun DailyStandard.toFirestoreMap(includeCreatedAt: Boolean): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
        "childId" to childId,
        "title" to title.ifBlank { "Daily Standard" }.take(80),
        "description" to description.take(300),
        "period" to period,
        "steps" to steps.take(20),
        "schoolOnly" to schoolOnly,
        "sharedTeam" to sharedTeam,
        "inProgressToday" to inProgressToday,
        "completedToday" to completedToday,
        "verifiedByParent" to verifiedByParent,
        "flaggedNote" to flaggedNote.take(200),
        "rewardPence" to rewardPence.coerceIn(0L, 100_000L),
        "sortOrder" to sortOrder.coerceIn(0L, 10_000L),
        "activeDaysMask" to activeDaysMask.coerceIn(0, 127),
        "requiresPhotoProof" to requiresPhotoProof,
        "auditStatus" to auditStatus,
        "auditNote" to auditNote.take(240),
        "auditBeforeCapturedAtMs" to auditBeforeCapturedAtMs.coerceAtLeast(0L),
        "auditAfterCapturedAtMs" to auditAfterCapturedAtMs.coerceAtLeast(0L),
        "auditLoggedAtMs" to auditLoggedAtMs.coerceAtLeast(0L),
        "auditDateKey" to auditDateKey.take(20),
        "auditPrevCompleted" to auditPrevCompleted,
        "auditBeforeThumbId" to auditBeforeThumbId.take(128),
        "auditAfterThumbId" to auditAfterThumbId.take(128),
        "progressDateKey" to progressDateKey.take(20),
        "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (includeCreatedAt) map["createdAt"] = FieldValue.serverTimestamp()
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
}

internal fun ChoreJob.toFirestoreMap(includeCreatedAt: Boolean): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
        "title" to title.ifBlank { "Chore" }.take(100),
        "description" to description.take(400),
        "category" to category,
        "rewardPence" to rewardPence.coerceIn(0L, 1_000_000L),
        "rewardPoints" to rewardPoints.coerceIn(0L, 1_000_000L),
        "rewardType" to rewardType,
        "durationMins" to durationMins.coerceIn(1L, 480L),
        "capLabel" to capLabel.take(60),
        "scheduleType" to scheduleType,
        "dueDateEpochMs" to dueDateEpochMs.coerceAtLeast(0L),
        "assignedChildId" to assignedChildId,
        "claimedByChildId" to claimedByChildId,
        "status" to status,
        "steps" to steps.take(20),
        "cooldownHours" to cooldownHours.coerceIn(0L, 720L),
        "cooldownUntilEpochMs" to cooldownUntilEpochMs.coerceAtLeast(0L),
        "lastApprovedBy" to lastApprovedBy.take(80),
        "rejectedReason" to rejectedReason.take(200),
        "hasBeforePhoto" to hasBeforePhoto,
        "hasAfterPhoto" to hasAfterPhoto,
        "qualityBonusAwarded" to qualityBonusAwarded,
        "timerStartedEpochMs" to timerStartedEpochMs.coerceAtLeast(0L),
        "timerRemainingSeconds" to timerRemainingSeconds.coerceIn(0L, 86_400L),
        "rotationChildIds" to rotationChildIds.take(12),
        "rotationCursor" to rotationCursor.coerceIn(0, 1000),
        "screenTimeMinutes" to screenTimeMinutes.coerceIn(0L, 1440L),
        "kidProposal" to isKidProposal,
        "proposedByChildId" to proposedByChildId,
        "activeDaysMask" to activeDaysMask.coerceIn(0, 127),
        "requiresPhotoProof" to requiresPhotoProof,
        "auditStatus" to auditStatus,
        "auditNote" to auditNote.take(240),
        "auditBeforeCapturedAtMs" to auditBeforeCapturedAtMs.coerceAtLeast(0L),
        "auditAfterCapturedAtMs" to auditAfterCapturedAtMs.coerceAtLeast(0L),
        "auditLoggedAtMs" to auditLoggedAtMs.coerceAtLeast(0L),
        "auditDateKey" to auditDateKey.take(20),
        "auditPrevStatus" to auditPrevStatus.take(40),
        "auditBeforeThumbId" to auditBeforeThumbId.take(128),
        "auditAfterThumbId" to auditAfterThumbId.take(128),
        "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (includeCreatedAt) map["createdAt"] = FieldValue.serverTimestamp()
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
}

data class AuditPhotoSyncRecord(
    val photoId: String,
    val itemType: String,
    val itemId: String,
    val childId: String,
    val slot: String,
    val capturedAtEpochMs: Long,
    val jpegBase64: String
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "photoId" to photoId.take(128),
        "itemType" to if (itemType == "chore") "chore" else "standard",
        "itemId" to itemId.take(128),
        "childId" to childId.take(128),
        "slot" to if (slot == "after") "after" else "before",
        "capturedAtEpochMs" to capturedAtEpochMs.coerceAtLeast(1L),
        "jpegBase64" to jpegBase64.take(88_000),
        "createdAt" to FieldValue.serverTimestamp()
    )
}

data class RemoteCompletionEvent(
    val itemId: String,
    val childId: String,
    val title: String,
    val isStandard: Boolean,
    val detailLabel: String
)

data class RemoteChildActionEvent(
    val itemId: String,
    val childId: String,
    val itemType: String, // "standard" | "chore" | "reward"
    val title: String,
    val alertKind: String, // TidyPayWidgetDeepLink.ALERT_*
    val note: String = ""
)

internal fun RewardItem.toFirestoreMap(includeCreatedAt: Boolean): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
        "title" to title.ifBlank { "Reward" }.take(80),
        "description" to description.take(300),
        "category" to category,
        "costPence" to costPence.coerceIn(0L, 10_000_000L),
        "costPoints" to costPoints.coerceIn(0L, 10_000_000L),
        "iconKey" to iconKey.take(40),
        "active" to active,
        "screenTimeMinutes" to screenTimeMinutes.coerceIn(0L, 1440L),
        "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (includeCreatedAt) map["createdAt"] = FieldValue.serverTimestamp()
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
}

internal fun WalletTransaction.toAppendOnlyFirestoreMap(createdByUid: String): Map<String, Any> {
    val safeCreatedAt = createdAtEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis()
    val map = mutableMapOf<String, Any?>(
        "childId" to childId,
        "childName" to childName.take(60),
        "title" to title.ifBlank { "Transaction" }.take(120),
        "type" to type,
        "amountPence" to amountPence.coerceIn(-10_000_000L, 10_000_000L),
        "pointsDelta" to pointsDelta.coerceIn(-10_000_000L, 10_000_000L),
        "status" to status,
        "rewardId" to rewardId,
        "spendCategory" to spendCategory.take(40),
        "createdByUid" to createdByUid,
        "createdAtEpochMs" to safeCreatedAt,
        "createdAt" to FieldValue.serverTimestamp()
    )
    if (screenTimeMinutes > 0L) {
        map["screenTimeMinutes"] = screenTimeMinutes.coerceIn(0L, 1440L)
    }
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
}

internal fun SpotCheckItem.toFirestoreMap(includeCreatedAt: Boolean): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
        "childId" to childId,
        "childName" to childName.take(60),
        "room" to room.ifBlank { "Bedroom" }.take(60),
        "status" to status,
        "note" to note.take(240),
        "photoCount" to photoCount.coerceIn(0L, 20L),
        "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (includeCreatedAt) map["createdAt"] = FieldValue.serverTimestamp()
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
}

internal fun IssueLogItem.toFirestoreMap(includeCreatedAt: Boolean): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
        "childId" to childId,
        "childName" to childName.take(60),
        "title" to title.ifBlank { "Issue" }.take(100),
        "notes" to notes.take(300),
        "deductionPence" to deductionPence.coerceIn(0L, 1_000_000L),
        "appealStatus" to appealStatus,
        "appealNote" to appealNote.take(300),
        "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (includeCreatedAt) map["createdAt"] = FieldValue.serverTimestamp()
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
}

internal fun BehaviorPreset.toFirestoreMap(includeCreatedAt: Boolean): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
        "label" to label.ifBlank { "Preset" }.take(80),
        "amountPence" to amountPence.coerceIn(0L, 1_000_000L),
        "positive" to positive,
        "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (includeCreatedAt) map["createdAt"] = FieldValue.serverTimestamp()
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
}

internal fun BehaviorNotice.toFirestoreMap(includeCreatedAt: Boolean): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
        "childId" to childId,
        "label" to label.ifBlank { "Update" }.take(120),
        "amountPence" to amountPence.coerceIn(-1_000_000L, 1_000_000L),
        "dismissed" to dismissed,
        "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (includeCreatedAt) map["createdAt"] = FieldValue.serverTimestamp()
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
}

internal fun WishListItem.toFirestoreMap(includeCreatedAt: Boolean): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
        "childId" to childId,
        "title" to title.ifBlank { "Wish" }.take(80),
        "targetPence" to targetPence.coerceIn(0L, 10_000_000L),
        "category" to category.take(40),
        "notes" to notes.take(240),
        "priority" to priority.coerceIn(0, 100),
        "hasPhoto" to hasPhoto,
        "purchased" to purchased,
        "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (includeCreatedAt) map["createdAt"] = FieldValue.serverTimestamp()
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
}

internal fun PerkProposal.toFirestoreMap(includeCreatedAt: Boolean): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
        "childId" to childId,
        "childName" to childName.take(60),
        "title" to title.ifBlank { "Idea" }.take(80),
        "note" to note.take(240),
        "suggestedCostPence" to suggestedCostPence.coerceIn(0L, 10_000_000L),
        "status" to status,
        "category" to category.take(40),
        "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    if (includeCreatedAt) map["createdAt"] = FieldValue.serverTimestamp()
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
}

internal val CHILD_ALLOWED_TX_TYPES: Set<String> = setOf(
    "REDEEM_REWARD",
    "CASHOUT_REQUEST",
    "VAULT_TRANSFER",
    "CHARITY_GIFT",
    "FAMILY_GOAL_CONTRIBUTION",
    "SCREEN_TIME_USED"
)

internal fun ChildProfile.toChildAllowedUpdateMap(): Map<String, Any> = mapOf(
    "activeScreenSessionLabel" to activeScreenSessionLabel.take(80),
    "activeScreenSessionTotalSeconds" to activeScreenSessionTotalSeconds.coerceAtLeast(0L),
    "activeScreenSessionRemainingSeconds" to activeScreenSessionRemainingSeconds.coerceAtLeast(0L),
    "activeScreenSessionStartedEpochMs" to activeScreenSessionStartedEpochMs.coerceAtLeast(0L),
    "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun DailyStandard.toChildAllowedUpdateMap(): Map<String, Any> = mapOf(
    "inProgressToday" to inProgressToday,
    "completedToday" to completedToday,
    "flaggedNote" to flaggedNote.take(200),
    "progressDateKey" to progressDateKey.take(20),
    "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun ChoreJob.toChildAllowedUpdateMap(): Map<String, Any> = mapOf(
    "claimedByChildId" to claimedByChildId,
    "status" to status,
    "timerStartedEpochMs" to timerStartedEpochMs.coerceAtLeast(0L),
    "timerRemainingSeconds" to timerRemainingSeconds.coerceIn(0L, 86_400L),
    "hasBeforePhoto" to hasBeforePhoto,
    "hasAfterPhoto" to hasAfterPhoto,
    "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun SpotCheckItem.toChildAllowedUpdateMap(): Map<String, Any> = mapOf(
    "status" to status,
    "note" to note.take(240),
    "photoCount" to photoCount.coerceIn(0L, 20L),
    "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun IssueLogItem.toChildAllowedUpdateMap(): Map<String, Any> = mapOf(
    "appealStatus" to appealStatus,
    "appealNote" to appealNote.take(300),
    "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun BehaviorNotice.toChildAllowedUpdateMap(): Map<String, Any> = mapOf(
    "dismissed" to dismissed,
    "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
    "updatedAt" to FieldValue.serverTimestamp()
)

/**
 * Deterministic ID builders for append-only ledger writes so simultaneous
 * approvals from two parents collide cleanly instead of double-paying.
 */
object LedgerTransactionIds {
    fun choreApproval(choreId: String, periodKey: String): String =
        "tx_chore_${sanitize(choreId)}_${sanitize(periodKey)}"

    fun paydayPayout(childId: String, periodKey: String): String =
        "tx_payday_${sanitize(childId)}_${sanitize(periodKey)}"

    fun allowance(childId: String, weekKey: String): String =
        "tx_allow_${sanitize(childId)}_${sanitize(weekKey)}"

    fun interest(childId: String, weekKey: String): String =
        "tx_int_${sanitize(childId)}_${sanitize(weekKey)}"

    fun advanceRepayment(childId: String, periodKey: String): String =
        "tx_repay_${sanitize(childId)}_${sanitize(periodKey)}"

    fun paydayUndo(childId: String, periodKey: String): String =
        "tx_payday_undo_${sanitize(childId)}_${sanitize(periodKey)}"

    fun paydayUndoIou(childId: String, periodKey: String): String =
        "tx_payday_undo_iou_${sanitize(childId)}_${sanitize(periodKey)}"

    fun parentMatchForVaultTransfer(vaultTxId: String): String =
        "tx_match_${sanitize(vaultTxId, maxLen = 64)}"

    private fun sanitize(raw: String, maxLen: Int = 48): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(maxLen)
}

/**
 * Recomputes each child's spendable balance and points strictly from the
 * append-only transaction ledger so concurrent parent approvals never drift.
 */
fun recomputeBalancesFromLedger(
    children: List<ChildProfile>,
    transactions: List<WalletTransaction>
): List<ChildProfile> {
    if (transactions.isEmpty()) return children
    val byChild = transactions.groupBy { it.childId }
    return children.map { child ->
        val txs = byChild[child.id] ?: return@map child
        val spendable = txs.sumOf { tx ->
            if (tx.statusEnum == TransactionStatus.REFUNDED) 0L else tx.amountPence
        }
        val points = txs.sumOf { tx ->
            if (tx.statusEnum == TransactionStatus.REFUNDED) 0L else tx.pointsDelta
        }
        child.copy(
            balancePence = spendable.coerceAtLeast(0L),
            pointsBalance = points.coerceAtLeast(0L)
        )
    }
}

/**
 * Formats the post-join confirmation message so linked child devices announce
 * their child profile name or child role instead of defaulting to Parent.
 */
fun formatCloudJoinMessage(invite: CloudInvite): String = when {
    invite.role == "child" && invite.linkedChildName.isNotBlank() ->
        "Joined household as ${invite.linkedChildName}."
    invite.role == "child" ->
        "Joined household as a linked child device."
    else ->
        "Joined household as Parent."
}

/**
 * Maps raw SDK / Firestore / Auth exceptions into calm, user-facing Cloud Sync messages
 * without exposing raw status codes or backend product names.
 */
fun mapFriendlyCloudSyncError(
    error: Throwable?,
    fallback: String = "Cloud Sync couldn't finish that right now. Please try again."
): String {
    if (error == null) return fallback
    val msg = error.message.orEmpty()
    val upper = msg.uppercase()
    val className = error.javaClass.simpleName
    val looksRawSdk = upper.contains("PERMISSION_DENIED") ||
        upper.contains("UNAVAILABLE") ||
        upper.contains("DEADLINE_EXCEEDED") ||
        upper.contains("UNAUTHENTICATED") ||
        upper.contains("ABORTED") ||
        upper.contains("RESOURCE_EXHAUSTED") ||
        upper.contains("INTERNAL") ||
        upper.contains("FIREBASE") ||
        upper.contains("FIRESTORE") ||
        upper.contains("GRPC") ||
        upper.contains("CREDENTIAL") ||
        upper.contains("GOOGLEID") ||
        upper.contains("DEVELOPER_ERROR") ||
        className.contains("Firebase", ignoreCase = true) ||
        className.contains("Credential", ignoreCase = true)

    return when {
        upper.contains("PERMISSION_DENIED") ->
            "Cloud Sync couldn't save that change because this device doesn't have permission. Try signing in again."
        upper.contains("UNAUTHENTICATED") ->
            "Your Google sign-in expired. Sign in again to keep using Cloud Sync."
        upper.contains("UNAVAILABLE") || upper.contains("NETWORK") || upper.contains("FAILED TO CONNECT") || upper.contains("UNABLE TO RESOLVE HOST") ->
            "Cloud Sync couldn't connect. Check your internet connection and try again."
        upper.contains("DEADLINE_EXCEEDED") || upper.contains("TIMED OUT") ->
            "Cloud Sync timed out. Check your internet connection and try again."
        upper.contains("NOT_FOUND") ->
            "That Cloud Sync household or invite could not be found."
        upper.contains("NO CREDENTIAL") || upper.contains("NO_CREDENTIAL") ->
            "No Google account was available on this device. Add a Google account in Android Settings and try again."
        !looksRawSdk && msg.isNotBlank() -> msg
        else -> fallback
    }
}

