package com.example.data

import java.util.Locale

enum class ScreenTimeSessionState {
    IDLE,
    RUNNING,
    PAUSED,
    FINISHED
}

/**
 * Pure deterministic engine for the Screen-Time & Privilege Token Bank.
 * Computes live countdown state, bank adjustments, pause/resume/end+refund transitions,
 * and smart minute extraction for screen-time rewards.
 */
object ScreenTimeBankEngine {

    const val MAX_BANK_MINUTES = 600L // 10 hours cap
    const val MIN_SESSION_MINUTES = 5L

    val DEFAULT_SESSION_LABELS = listOf(
        "Gaming",
        "Tablet / iPad",
        "TV / Movie",
        "Later Bedtime"
    )

    private val MINUTES_REGEX = Regex("""(\d+)\s*(?:min|mins|minute|minutes|m)\b""", RegexOption.IGNORE_CASE)
    private val HOURS_REGEX = Regex("""(\d+)\s*(?:hr|hrs|hour|hours|h)\b""", RegexOption.IGNORE_CASE)

    fun effectiveRemainingSeconds(
        child: ChildProfile,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Long {
        if (child.activeScreenSessionRemainingSeconds <= 0L) return 0L
        if (child.activeScreenSessionStartedEpochMs <= 0L) {
            return child.activeScreenSessionRemainingSeconds
        }
        val elapsedSec = ((nowEpochMs - child.activeScreenSessionStartedEpochMs).coerceAtLeast(0L)) / 1000L
        return (child.activeScreenSessionRemainingSeconds - elapsedSec).coerceAtLeast(0L)
    }

    fun sessionState(
        child: ChildProfile,
        nowEpochMs: Long = System.currentTimeMillis()
    ): ScreenTimeSessionState {
        if (!child.hasScreenTimeSession) return ScreenTimeSessionState.IDLE
        val rem = effectiveRemainingSeconds(child, nowEpochMs)
        return when {
            child.activeScreenSessionStartedEpochMs > 0L && rem > 0L -> ScreenTimeSessionState.RUNNING
            child.activeScreenSessionStartedEpochMs > 0L && rem == 0L -> ScreenTimeSessionState.FINISHED
            rem > 0L -> ScreenTimeSessionState.PAUSED
            else -> ScreenTimeSessionState.IDLE
        }
    }

    fun sessionProgressFraction(
        child: ChildProfile,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Float {
        val total = child.activeScreenSessionTotalSeconds
        if (total <= 0L) return 0f
        val rem = effectiveRemainingSeconds(child, nowEpochMs)
        return (rem.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    fun formatMinutesLabel(minutes: Long): String {
        val safe = minutes.coerceAtLeast(0L)
        val hrs = safe / 60L
        val mins = safe % 60L
        return when {
            hrs > 0L && mins > 0L -> "${hrs}h ${mins}m"
            hrs > 0L -> "${hrs}h"
            else -> "${mins}m"
        }
    }

    fun formatCountdown(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hrs = safe / 3600L
        val mins = (safe % 3600L) / 60L
        val secs = safe % 60L
        return if (hrs > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    /**
     * Resolves how many screen-time minutes a reward should credit into the child's bank.
     * Uses explicit [RewardItem.screenTimeMinutes] when set, otherwise parses hints like "30 mins Gaming"
     * for SCREEN_TIME category rewards so starter-pack perks work automatically.
     */
    fun resolveRewardBankMinutes(reward: RewardItem): Long {
        if (reward.screenTimeMinutes > 0L) return reward.screenTimeMinutes.coerceAtMost(MAX_BANK_MINUTES)
        if (reward.categoryEnum != RewardCategory.SCREEN_TIME) return 0L
        return extractMinutesHintFromTitle(reward.title)
    }

    fun extractMinutesHintFromTitle(title: String): Long {
        val minMatch = MINUTES_REGEX.find(title)
        if (minMatch != null) {
            val mins = minMatch.groupValues[1].toLongOrNull() ?: 0L
            if (mins > 0L) return mins.coerceAtMost(MAX_BANK_MINUTES)
        }
        val hrMatch = HOURS_REGEX.find(title)
        if (hrMatch != null) {
            val hrs = hrMatch.groupValues[1].toLongOrNull() ?: 0L
            if (hrs > 0L) return (hrs * 60L).coerceAtMost(MAX_BANK_MINUTES)
        }
        return 0L
    }

    fun computeAdjustBank(
        child: ChildProfile,
        deltaMinutes: Long,
        nowEpochMs: Long = System.currentTimeMillis()
    ): ChildProfile {
        val nextBank = (child.screenTimeBankMinutes + deltaMinutes).coerceIn(0L, MAX_BANK_MINUTES)
        return child.copy(
            screenTimeBankMinutes = nextBank,
            updatedAtEpochMs = nowEpochMs
        )
    }

    fun computeStartSession(
        child: ChildProfile,
        minutesToUse: Long,
        label: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Result<ChildProfile> = runCatching {
        require(sessionState(child, nowEpochMs) == ScreenTimeSessionState.IDLE) {
            "Finish or cancel the active session before starting a new one."
        }
        require(minutesToUse >= MIN_SESSION_MINUTES) {
            "Choose at least $MIN_SESSION_MINUTES minutes for a session."
        }
        require(minutesToUse <= child.screenTimeBankMinutes) {
            "${child.name} only has ${formatMinutesLabel(child.screenTimeBankMinutes)} banked."
        }
        val cleanLabel = label.trim().ifBlank { "Screen Time" }.take(32)
        val totalSeconds = minutesToUse * 60L
        child.copy(
            screenTimeBankMinutes = (child.screenTimeBankMinutes - minutesToUse).coerceAtLeast(0L),
            activeScreenSessionLabel = cleanLabel,
            activeScreenSessionTotalSeconds = totalSeconds,
            activeScreenSessionRemainingSeconds = totalSeconds,
            activeScreenSessionStartedEpochMs = nowEpochMs,
            updatedAtEpochMs = nowEpochMs
        )
    }

    fun computePauseSession(
        child: ChildProfile,
        nowEpochMs: Long = System.currentTimeMillis()
    ): ChildProfile {
        val rem = effectiveRemainingSeconds(child, nowEpochMs)
        if (rem <= 0L) return computeEndSession(child, refundUnusedMinutes = false, nowEpochMs = nowEpochMs).first
        return child.copy(
            activeScreenSessionRemainingSeconds = rem,
            activeScreenSessionStartedEpochMs = 0L,
            updatedAtEpochMs = nowEpochMs
        )
    }

    fun computeResumeSession(
        child: ChildProfile,
        nowEpochMs: Long = System.currentTimeMillis()
    ): ChildProfile {
        if (child.activeScreenSessionRemainingSeconds <= 0L) return child
        return child.copy(
            activeScreenSessionStartedEpochMs = nowEpochMs,
            updatedAtEpochMs = nowEpochMs
        )
    }

    /**
     * Ends an active or paused session. When [refundUnusedMinutes] is true,
     * returns full remaining minutes back into [ChildProfile.screenTimeBankMinutes].
     * Returns updated child profile and refunded minutes count.
     */
    fun computeEndSession(
        child: ChildProfile,
        refundUnusedMinutes: Boolean,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Pair<ChildProfile, Long> {
        val remSecs = effectiveRemainingSeconds(child, nowEpochMs)
        val refundedMins = if (refundUnusedMinutes) (remSecs / 60L) else 0L
        val nextBank = (child.screenTimeBankMinutes + refundedMins).coerceIn(0L, MAX_BANK_MINUTES)
        val updated = child.copy(
            screenTimeBankMinutes = nextBank,
            activeScreenSessionLabel = "",
            activeScreenSessionTotalSeconds = 0L,
            activeScreenSessionRemainingSeconds = 0L,
            activeScreenSessionStartedEpochMs = 0L,
            updatedAtEpochMs = nowEpochMs
        )
        return updated to refundedMins
    }
}
