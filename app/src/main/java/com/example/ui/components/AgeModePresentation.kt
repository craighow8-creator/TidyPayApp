package com.example.ui.components

import com.example.data.ChildAgeMode

/**
 * Centralized per-child adaptive presentation profile so Explorer (4–7), Earner (8–11),
 * and Teen (12–16) modes meaningfully tailor language, visual density, and financial detail
 * across Home, Extra Chores, and Savings & Buckets.
 */
data class AgeModePresentation(
    val mode: ChildAgeMode,
    // Home Dashboard
    val homeGreetingSubtitle: String,
    val balanceLabel: String,
    val focusSectionTitle: String,
    val standardsScreenTitle: String,
    val suggestRewardHeadline: String,
    val showCapMathOnHero: Boolean,
    val showFinancialTelemetryPill: Boolean,
    val showEncouragingExplorerBanner: Boolean,
    // Extra Chores
    val choresScreenTitle: String,
    val choresSubtitle: String,
    val claimJobLabel: String,
    val markJobDoneLabel: String,
    val timerHeadline: String,
    val showEfficiencyRateChip: Boolean,
    // Savings & Buckets
    val bucketsTitle: String,
    val spendBucketLabel: String,
    val saveBucketLabel: String,
    val giveBucketLabel: String,
    val sharedGoalHeading: String,
    val showExactYieldRates: Boolean,
    val showSplitPercentBadges: Boolean
) {
    companion object {
        fun forMode(mode: ChildAgeMode): AgeModePresentation = when (mode) {
            ChildAgeMode.EXPLORER -> AgeModePresentation(
                mode = mode,
                homeGreetingSubtitle = "Ready for today's adventures?",
                balanceLabel = com.example.TidyTerms.TERM_AVAILABLE_BALANCE,
                focusSectionTitle = "Today's Quests",
                standardsScreenTitle = "Today's Quests",
                suggestRewardHeadline = "Got a fun reward idea?",
                showCapMathOnHero = false,
                showFinancialTelemetryPill = false,
                showEncouragingExplorerBanner = true,
                choresScreenTitle = "Fun Bonus Jobs",
                choresSubtitle = "Pick a helper job to earn extra coins!",
                claimJobLabel = "Let's Go!",
                markJobDoneLabel = "All Done!",
                timerHeadline = "Beat the Clock!",
                showEfficiencyRateChip = false,
                bucketsTitle = "My 3 Money Jars",
                spendBucketLabel = "Spend Jar",
                saveBucketLabel = "Save Jar",
                giveBucketLabel = "Share Jar",
                sharedGoalHeading = "Family Team Goal",
                showExactYieldRates = false,
                showSplitPercentBadges = false
            )
            ChildAgeMode.EARNER -> AgeModePresentation(
                mode = mode,
                homeGreetingSubtitle = "Keep your streak glowing today!",
                balanceLabel = com.example.TidyTerms.TERM_AVAILABLE_BALANCE,
                focusSectionTitle = "Today's Focus",
                standardsScreenTitle = com.example.TidyTerms.TERM_DAILY_STANDARDS,
                suggestRewardHeadline = "Have a reward idea?",
                showCapMathOnHero = true,
                showFinancialTelemetryPill = false,
                showEncouragingExplorerBanner = false,
                choresScreenTitle = "Extra Chores",
                choresSubtitle = "Claim bonus jobs to boost your weekly pay.",
                claimJobLabel = "Claim Job",
                markJobDoneLabel = "Mark Done",
                timerHeadline = "Focus Timer",
                showEfficiencyRateChip = false,
                bucketsTitle = "Money Buckets",
                spendBucketLabel = "Spend",
                saveBucketLabel = "Save Vault",
                giveBucketLabel = "Give Jar",
                sharedGoalHeading = "Shared Family Goal",
                showExactYieldRates = true,
                showSplitPercentBadges = true
            )
            ChildAgeMode.TEEN -> AgeModePresentation(
                mode = mode,
                homeGreetingSubtitle = "Weekly earnings & vault snapshot",
                balanceLabel = com.example.TidyTerms.TERM_AVAILABLE_BALANCE,
                focusSectionTitle = com.example.TidyTerms.TERM_DAILY_STANDARDS,
                standardsScreenTitle = "Daily Routine",
                suggestRewardHeadline = "Request a custom reward",
                showCapMathOnHero = true,
                showFinancialTelemetryPill = true,
                showEncouragingExplorerBanner = false,
                choresScreenTitle = "Job Board",
                choresSubtitle = "Higher-value tasks ranked by time & payout.",
                claimJobLabel = "Accept Job",
                markJobDoneLabel = "Submit Work",
                timerHeadline = "Session Timer",
                showEfficiencyRateChip = true,
                bucketsTitle = "Portfolio & Buckets",
                spendBucketLabel = "Liquid Spend",
                saveBucketLabel = "Savings Vault",
                giveBucketLabel = "Impact & Give",
                sharedGoalHeading = "Family Goal Pool",
                showExactYieldRates = true,
                showSplitPercentBadges = true
            )
        }
    }
}
