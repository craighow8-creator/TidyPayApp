package com.example

/**
 * Single source of truth for core user-facing terminology across Onboarding,
 * Child View, Admin/Parent View, modals, snackbars, and widgets.
 *
 * Always reference these constants instead of hardcoding labels so terminology
 * stays 100% consistent across every role and surface.
 */
object TidyTerms {
    // Rewards (replaces legacy "Perk", "Perks", "Gaming Perks", and conflicting "Reward Packs")
    const val TERM_REWARD = "Reward"
    const val TERM_REWARDS = "Rewards"
    const val TERM_REWARD_LOWER = "reward"
    const val TERM_REWARDS_LOWER = "rewards"
    const val TERM_SUGGEST_REWARD = "Suggest a Reward"
    const val TERM_REWARD_IDEA = "Reward Idea"
    const val TERM_REWARD_IDEAS = "Your Reward Ideas"
    const val TERM_REWARD_SUGGESTIONS = "Reward Suggestions"
    const val TERM_STARTER_REWARDS = "Starter Rewards"
    const val TERM_SCREEN_GAMING_REWARDS = "Screen & Gaming Rewards"
    const val TERM_APPROVE_REWARD = "Approve Reward for Shop"
    const val TERM_ADD_REWARD_TO_SHOP = "Add Reward to Shop"
    const val TERM_ALL_REWARDS = "All Rewards"
    const val TERM_SHOW_ALL_REWARDS = "Show All Rewards"

    // Daily Standards (replaces mixed "Habits" / "Daily Habits" / "Starter Habits")
    const val TERM_DAILY_STANDARD = "Daily Standard"
    const val TERM_DAILY_STANDARDS = "Daily Standards"
    const val TERM_DAILY_STANDARD_LOWER = "daily standard"
    const val TERM_DAILY_STANDARDS_LOWER = "daily standards"
    const val TERM_STANDARD = "Standard"
    const val TERM_STANDARDS = "Standards"
    const val TERM_STANDARDS_LOWER = "standards"

    // Available Balance (replaces mixed "Spendable Balance" / "Spendable")
    const val TERM_AVAILABLE_BALANCE = "Available Balance"
    const val TERM_AVAILABLE_BALANCE_LOWER = "available balance"
    const val TERM_AVAILABLE_SHORT = "Available"

    // Standards History (replaces mixed "Calendar History")
    const val TERM_STANDARDS_HISTORY = "Standards History"
    const val TERM_STANDARDS_HISTORY_LOWER = "standards history"
}
