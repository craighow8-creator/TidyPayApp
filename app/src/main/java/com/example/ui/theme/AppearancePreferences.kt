package com.example.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Device-local appearance preference controlling Light/Dark theming independently per phone or tablet.
 */
enum class ThemeMode(val label: String, val storageValue: String) {
    SYSTEM("System", "system"),
    LIGHT("Light", "light"),
    DARK("Dark", "dark");

    companion object {
        fun fromStorage(raw: String?): ThemeMode =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

/**
 * Device-local Admin HQ lock policy applied on cold launch, app switch, and inactivity.
 * Defaults to [EVERY_LAUNCH] so Admin HQ never opens unlocked without parent verification.
 */
enum class ParentLockTimeout(
    val label: String,
    val shortLabel: String,
    val storageValue: String,
    val timeoutMs: Long
) {
    EVERY_LAUNCH("Require biometrics or PIN on every launch & app switch", "Every launch", "every_launch", 0L),
    FIVE_MINUTES("Lock Admin HQ after 5 minutes of inactivity", "5 min", "five_minutes", 5L * 60_000L),
    FIFTEEN_MINUTES("Lock Admin HQ after 15 minutes of inactivity", "15 min", "fifteen_minutes", 15L * 60_000L);

    companion object {
        fun fromStorage(raw: String?): ParentLockTimeout = when (raw?.trim()?.lowercase()) {
            "every_launch", "immediate" -> EVERY_LAUNCH
            "five_minutes" -> FIVE_MINUTES
            "fifteen_minutes", "manual" -> FIFTEEN_MINUTES
            "two_minutes" -> EVERY_LAUNCH
            else -> EVERY_LAUNCH
        }
    }
}

object TidyPayAppearancePreferences {
    private const val PREFS_NAME = "tidypay_appearance_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_PARENT_LOCK_TIMEOUT = "parent_lock_timeout"
    private const val KEY_LAST_PARENT_ACTIVITY_EPOCH_MS = "last_parent_activity_epoch_ms"
    internal const val KEY_HOME_TUTORIAL_DISMISSED = "home_tutorial_dismissed"
    internal const val KEY_ADMIN_HQ_TUTORIAL_DISMISSED = "admin_hq_tutorial_dismissed"
    internal const val KEY_PAIRING_CARD_DISMISSED = "pairing_card_dismissed"
    internal const val KEY_PAIRING_NEXT_STEP_PENDING = "pairing_next_step_pending"
    internal const val KEY_SHOW_SIBLING_LEADERBOARD = "show_sibling_leaderboard"
    private const val LEGACY_KEY_HOME_TOUR_COMPLETED = "home_tour_completed"
    private const val LEGACY_KEY_ADMIN_TOUR_COMPLETED = "admin_tour_completed"

    @Volatile
    private var cachedFlow: MutableStateFlow<ThemeMode>? = null

    @Volatile
    private var cachedLockFlow: MutableStateFlow<ParentLockTimeout>? = null

    @Volatile
    private var cachedHomeTourFlow: MutableStateFlow<Boolean>? = null

    @Volatile
    private var cachedAdminTourFlow: MutableStateFlow<Boolean>? = null

    @Volatile
    private var cachedPairingCardDismissedFlow: MutableStateFlow<Boolean>? = null

    @Volatile
    private var cachedPairingNextStepPendingFlow: MutableStateFlow<Boolean>? = null

    @Volatile
    private var cachedShowSiblingLeaderboardFlow: MutableStateFlow<Boolean>? = null

    fun observe(context: Context): StateFlow<ThemeMode> {
        val existing = cachedFlow
        if (existing != null) return existing.asStateFlow()
        synchronized(this) {
            val doubleChecked = cachedFlow
            if (doubleChecked != null) return doubleChecked.asStateFlow()
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val initial = ThemeMode.fromStorage(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.storageValue))
            return MutableStateFlow(initial).also { cachedFlow = it }.asStateFlow()
        }
    }

    fun getThemeMode(context: Context): ThemeMode = observe(context).value

    fun setThemeMode(context: Context, mode: ThemeMode) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_THEME_MODE, mode.storageValue).apply()
        val flow = cachedFlow
        if (flow != null) {
            flow.value = mode
        } else {
            synchronized(this) {
                cachedFlow = MutableStateFlow(mode)
            }
        }
    }

    fun observeParentLockTimeout(context: Context): StateFlow<ParentLockTimeout> {
        val existing = cachedLockFlow
        if (existing != null) return existing.asStateFlow()
        synchronized(this) {
            val doubleChecked = cachedLockFlow
            if (doubleChecked != null) return doubleChecked.asStateFlow()
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val initial = ParentLockTimeout.fromStorage(
                prefs.getString(KEY_PARENT_LOCK_TIMEOUT, ParentLockTimeout.EVERY_LAUNCH.storageValue)
            )
            return MutableStateFlow(initial).also { cachedLockFlow = it }.asStateFlow()
        }
    }

    fun getParentLockTimeout(context: Context): ParentLockTimeout = observeParentLockTimeout(context).value

    fun setParentLockTimeout(context: Context, timeout: ParentLockTimeout) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_PARENT_LOCK_TIMEOUT, timeout.storageValue).apply()
        val flow = cachedLockFlow
        if (flow != null) {
            flow.value = timeout
        } else {
            synchronized(this) {
                cachedLockFlow = MutableStateFlow(timeout)
            }
        }
    }

    fun getLastParentActivityEpochMs(context: Context): Long {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_LAST_PARENT_ACTIVITY_EPOCH_MS, 0L)
    }

    fun recordParentActivity(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_LAST_PARENT_ACTIVITY_EPOCH_MS, nowMs).apply()
    }

    fun clearParentSession(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_LAST_PARENT_ACTIVITY_EPOCH_MS, 0L).apply()
    }

    /**
     * Pure deterministic check for whether Admin HQ must present the Parent Lock Gate.
     * - [ParentLockTimeout.EVERY_LAUNCH]: ALWAYS requires lock on launch/resume.
     * - Inactivity policies: requires lock when no active session exists or elapsed >= timeoutMs.
     */
    fun shouldRequireParentLock(
        policy: ParentLockTimeout,
        lastParentActivityEpochMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (policy == ParentLockTimeout.EVERY_LAUNCH) return true
        if (lastParentActivityEpochMs <= 0L) return true
        val elapsed = (nowMs - lastParentActivityEpochMs).coerceAtLeast(0L)
        return elapsed >= policy.timeoutMs
    }

    fun observeHomeTutorialDismissed(context: Context): StateFlow<Boolean> {
        val existing = cachedHomeTourFlow
        if (existing != null) return existing.asStateFlow()
        synchronized(this) {
            val doubleChecked = cachedHomeTourFlow
            if (doubleChecked != null) return doubleChecked.asStateFlow()
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val initial = if (prefs.contains(KEY_HOME_TUTORIAL_DISMISSED)) {
                prefs.getBoolean(KEY_HOME_TUTORIAL_DISMISSED, false)
            } else {
                prefs.getBoolean(LEGACY_KEY_HOME_TOUR_COMPLETED, false)
            }
            return MutableStateFlow(initial).also { cachedHomeTourFlow = it }.asStateFlow()
        }
    }

    fun isHomeTutorialDismissed(context: Context): Boolean = observeHomeTutorialDismissed(context).value

    fun setHomeTutorialDismissed(context: Context, dismissed: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_HOME_TUTORIAL_DISMISSED, dismissed)
            .putBoolean(LEGACY_KEY_HOME_TOUR_COMPLETED, dismissed)
            .apply()
        val flow = cachedHomeTourFlow
        if (flow != null) {
            flow.value = dismissed
        } else {
            synchronized(this) {
                cachedHomeTourFlow = MutableStateFlow(dismissed)
            }
        }
    }

    fun observeHomeTourCompleted(context: Context): StateFlow<Boolean> =
        observeHomeTutorialDismissed(context)

    fun isHomeTourCompleted(context: Context): Boolean =
        isHomeTutorialDismissed(context)

    fun setHomeTourCompleted(context: Context, completed: Boolean) =
        setHomeTutorialDismissed(context, completed)

    fun observeAdminHqTutorialDismissed(context: Context): StateFlow<Boolean> {
        val existing = cachedAdminTourFlow
        if (existing != null) return existing.asStateFlow()
        synchronized(this) {
            val doubleChecked = cachedAdminTourFlow
            if (doubleChecked != null) return doubleChecked.asStateFlow()
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val initial = if (prefs.contains(KEY_ADMIN_HQ_TUTORIAL_DISMISSED)) {
                prefs.getBoolean(KEY_ADMIN_HQ_TUTORIAL_DISMISSED, false)
            } else {
                prefs.getBoolean(LEGACY_KEY_ADMIN_TOUR_COMPLETED, false)
            }
            return MutableStateFlow(initial).also { cachedAdminTourFlow = it }.asStateFlow()
        }
    }

    fun isAdminHqTutorialDismissed(context: Context): Boolean = observeAdminHqTutorialDismissed(context).value

    fun setAdminHqTutorialDismissed(context: Context, dismissed: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_ADMIN_HQ_TUTORIAL_DISMISSED, dismissed)
            .putBoolean(LEGACY_KEY_ADMIN_TOUR_COMPLETED, dismissed)
            .apply()
        val flow = cachedAdminTourFlow
        if (flow != null) {
            flow.value = dismissed
        } else {
            synchronized(this) {
                cachedAdminTourFlow = MutableStateFlow(dismissed)
            }
        }
    }

    fun observeAdminTourCompleted(context: Context): StateFlow<Boolean> =
        observeAdminHqTutorialDismissed(context)

    fun isAdminTourCompleted(context: Context): Boolean =
        isAdminHqTutorialDismissed(context)

    fun setAdminTourCompleted(context: Context, completed: Boolean) =
        setAdminHqTutorialDismissed(context, completed)

    fun observePairingCardDismissed(context: Context): StateFlow<Boolean> {
        val existing = cachedPairingCardDismissedFlow
        if (existing != null) return existing.asStateFlow()
        synchronized(this) {
            val doubleChecked = cachedPairingCardDismissedFlow
            if (doubleChecked != null) return doubleChecked.asStateFlow()
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val initial = prefs.getBoolean(KEY_PAIRING_CARD_DISMISSED, false)
            return MutableStateFlow(initial).also { cachedPairingCardDismissedFlow = it }.asStateFlow()
        }
    }

    fun isPairingCardDismissed(context: Context): Boolean = observePairingCardDismissed(context).value

    fun setPairingCardDismissed(context: Context, dismissed: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit().putBoolean(KEY_PAIRING_CARD_DISMISSED, dismissed)
        if (dismissed) {
            editor.putBoolean(KEY_PAIRING_NEXT_STEP_PENDING, false)
        }
        editor.apply()
        val flow = cachedPairingCardDismissedFlow
        if (flow != null) {
            flow.value = dismissed
        } else {
            synchronized(this) {
                cachedPairingCardDismissedFlow = MutableStateFlow(dismissed)
            }
        }
        if (dismissed) {
            val pendingFlow = cachedPairingNextStepPendingFlow
            if (pendingFlow != null) {
                pendingFlow.value = false
            } else {
                synchronized(this) {
                    cachedPairingNextStepPendingFlow = MutableStateFlow(false)
                }
            }
        }
    }

    fun observePairingNextStepPending(context: Context): StateFlow<Boolean> {
        val existing = cachedPairingNextStepPendingFlow
        if (existing != null) return existing.asStateFlow()
        synchronized(this) {
            val doubleChecked = cachedPairingNextStepPendingFlow
            if (doubleChecked != null) return doubleChecked.asStateFlow()
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val initial = prefs.getBoolean(KEY_PAIRING_NEXT_STEP_PENDING, false)
            return MutableStateFlow(initial).also { cachedPairingNextStepPendingFlow = it }.asStateFlow()
        }
    }

    fun isPairingNextStepPending(context: Context): Boolean = observePairingNextStepPending(context).value

    fun setPairingNextStepPending(context: Context, pending: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_PAIRING_NEXT_STEP_PENDING, pending).apply()
        val flow = cachedPairingNextStepPendingFlow
        if (flow != null) {
            flow.value = pending
        } else {
            synchronized(this) {
                cachedPairingNextStepPendingFlow = MutableStateFlow(pending)
            }
        }
    }

    fun observeShowSiblingLeaderboard(context: Context): StateFlow<Boolean> {
        val existing = cachedShowSiblingLeaderboardFlow
        if (existing != null) return existing.asStateFlow()
        synchronized(this) {
            val doubleChecked = cachedShowSiblingLeaderboardFlow
            if (doubleChecked != null) return doubleChecked.asStateFlow()
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val initial = prefs.getBoolean(KEY_SHOW_SIBLING_LEADERBOARD, false)
            return MutableStateFlow(initial).also { cachedShowSiblingLeaderboardFlow = it }.asStateFlow()
        }
    }

    fun isShowSiblingLeaderboard(context: Context): Boolean = observeShowSiblingLeaderboard(context).value

    fun setShowSiblingLeaderboard(context: Context, show: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_SHOW_SIBLING_LEADERBOARD, show).apply()
        val flow = cachedShowSiblingLeaderboardFlow
        if (flow != null) {
            flow.value = show
        } else {
            synchronized(this) {
                cachedShowSiblingLeaderboardFlow = MutableStateFlow(show)
            }
        }
    }

    /**
     * Resets the in-memory cached flows (used by unit tests between cases).
     */
    internal fun resetCacheForTesting() {
        synchronized(this) {
            cachedFlow = null
            cachedLockFlow = null
            cachedHomeTourFlow = null
            cachedAdminTourFlow = null
            cachedPairingCardDismissedFlow = null
            cachedPairingNextStepPendingFlow = null
            cachedShowSiblingLeaderboardFlow = null
        }
    }
}
