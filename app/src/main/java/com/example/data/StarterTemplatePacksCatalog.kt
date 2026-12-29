package com.example.data

data class ChoreTemplate(
    val id: String,
    val title: String,
    val description: String,
    val category: ChoreCategory,
    val rewardPence: Long,
    val estimatedMinutes: Long,
    val scheduleType: ChoreScheduleType = ChoreScheduleType.WEEKLY,
    val steps: List<String> = emptyList(),
    val targetAgeMode: ChildAgeMode? = null
)

data class ChorePack(
    val id: String,
    val title: String,
    val subtitle: String,
    val recommendedAgeMode: ChildAgeMode?,
    val badgeLabel: String,
    val items: List<ChoreTemplate>
)

data class RewardTemplate(
    val id: String,
    val title: String,
    val description: String,
    val category: RewardCategory,
    val costPence: Long,
    val iconName: String = "star"
)

data class RewardPack(
    val id: String,
    val title: String,
    val subtitle: String,
    val badgeLabel: String,
    val items: List<RewardTemplate>
)

data class TemplateImportSummary(
    val addedCount: Int,
    val skippedDuplicateCount: Int
)

/**
 * Curated, 100% opt-in age-calibrated Starter Chore & Reward Template Packs.
 * Never auto-seeded without explicit parent consent; deduplicated case-insensitively on import.
 */
object StarterTemplatePacksCatalog {

    val CHORE_PACKS: List<ChorePack> = listOf(
        ChorePack(
            id = "pack_chore_explorer",
            title = "Little Helpers",
            subtitle = "Short, confidence-building jobs for younger kids",
            recommendedAgeMode = ChildAgeMode.EXPLORER,
            badgeLabel = "Ages 4–7",
            items = listOf(
                ChoreTemplate(
                    id = "tpl_toy_patrol",
                    title = "5-Minute Toy Patrol",
                    description = "Put scattered toys and books neatly back into their baskets.",
                    category = ChoreCategory.HOUSEHOLD,
                    rewardPence = 30L,
                    estimatedMinutes = 5L,
                    scheduleType = ChoreScheduleType.DAILY,
                    steps = listOf("Collect toys off the floor", "Place books upright on the shelf")
                ),
                ChoreTemplate(
                    id = "tpl_table_helper",
                    title = "Set the Dinner Table",
                    description = "Place napkins, forks, and cups around the table before mealtime.",
                    category = ChoreCategory.HOUSEHOLD,
                    rewardPence = 40L,
                    estimatedMinutes = 5L,
                    scheduleType = ChoreScheduleType.DAILY,
                    steps = listOf("Wipe placemats clean", "Set cutlery and cups for everyone")
                ),
                ChoreTemplate(
                    id = "tpl_water_plants",
                    title = "Water Indoor Plants",
                    description = "Give house plants a gentle drink without overfilling saucers.",
                    category = ChoreCategory.OUTDOOR,
                    rewardPence = 50L,
                    estimatedMinutes = 8L,
                    scheduleType = ChoreScheduleType.WEEKLY,
                    steps = listOf("Fill watering can halfway", "Water each plant slowly at the soil")
                ),
                ChoreTemplate(
                    id = "tpl_match_socks",
                    title = "Match Clean Socks",
                    description = "Pair up clean socks from the laundry basket and fold them together.",
                    category = ChoreCategory.HOUSEHOLD,
                    rewardPence = 40L,
                    estimatedMinutes = 10L,
                    scheduleType = ChoreScheduleType.WEEKLY,
                    steps = listOf("Sort socks by colour", "Fold matching pairs neatly")
                )
            )
        ),
        ChorePack(
            id = "pack_chore_earner",
            title = "Junior Earners",
            subtitle = "Everyday household jobs with clear steps and fair pay",
            recommendedAgeMode = ChildAgeMode.EARNER,
            badgeLabel = "Ages 8–11",
            items = listOf(
                ChoreTemplate(
                    id = "tpl_empty_dishwasher",
                    title = "Empty Dishwasher",
                    description = "Put away clean plates, bowls, mugs, and cutlery safely.",
                    category = ChoreCategory.HOUSEHOLD,
                    rewardPence = 100L,
                    estimatedMinutes = 10L,
                    scheduleType = ChoreScheduleType.DAILY,
                    steps = listOf("Wash hands first", "Start with bottom rack plates & cutlery", "Put away top rack cups & bowls")
                ),
                ChoreTemplate(
                    id = "tpl_vacuum_lounge",
                    title = "Vacuum Living Room",
                    description = "Tidy floor clutter and vacuum rugs, edges, and walkways.",
                    category = ChoreCategory.DEEP_CLEAN,
                    rewardPence = 150L,
                    estimatedMinutes = 15L,
                    scheduleType = ChoreScheduleType.WEEKLY,
                    steps = listOf("Pick up items from the floor", "Vacuum under coffee table and corners", "Put vacuum away neatly")
                ),
                ChoreTemplate(
                    id = "tpl_feed_pet",
                    title = "Feed & Refresh Pet Bowls",
                    description = "Measure pet food and refill fresh drinking water.",
                    category = ChoreCategory.HOUSEHOLD,
                    rewardPence = 75L,
                    estimatedMinutes = 5L,
                    scheduleType = ChoreScheduleType.DAILY,
                    steps = listOf("Rinse water bowl and refill fresh", "Serve the right scoop of food")
                ),
                ChoreTemplate(
                    id = "tpl_wipe_counters",
                    title = "Wipe Kitchen Counters",
                    description = "Clear crumbs and wipe worktops and dining table clean.",
                    category = ChoreCategory.HOUSEHOLD,
                    rewardPence = 100L,
                    estimatedMinutes = 10L,
                    scheduleType = ChoreScheduleType.DAILY,
                    steps = listOf("Put condiments away", "Wipe surfaces with a damp cloth", "Dry with a clean towel")
                ),
                ChoreTemplate(
                    id = "tpl_reading_sprint",
                    title = "20-Minute Reading Sprint",
                    description = "Read a chapter book independently without distractions.",
                    category = ChoreCategory.LEARNING,
                    rewardPence = 75L,
                    estimatedMinutes = 20L,
                    scheduleType = ChoreScheduleType.DAILY,
                    steps = listOf("Pick a quiet reading spot", "Read for 20 focused minutes", "Share one favourite part with a parent")
                )
            )
        ),
        ChorePack(
            id = "pack_chore_teen",
            title = "Teen Independence",
            subtitle = "Higher-value responsibility jobs that build real life skills",
            recommendedAgeMode = ChildAgeMode.TEEN,
            badgeLabel = "Ages 12–16",
            items = listOf(
                ChoreTemplate(
                    id = "tpl_cook_family_meal",
                    title = "Cook a Family Dinner",
                    description = "Plan, prepare, and serve a balanced dinner for the household.",
                    category = ChoreCategory.HOUSEHOLD,
                    rewardPence = 400L,
                    estimatedMinutes = 35L,
                    scheduleType = ChoreScheduleType.WEEKLY,
                    steps = listOf("Confirm recipe & ingredients", "Cook safely and on time", "Rinse prep pans and clear workspace")
                ),
                ChoreTemplate(
                    id = "tpl_wash_car",
                    title = "Wash & Vacuum Family Car",
                    description = "Wash exterior bodywork, rinse, dry, and clear cabin rubbish.",
                    category = ChoreCategory.OUTDOOR,
                    rewardPence = 500L,
                    estimatedMinutes = 30L,
                    scheduleType = ChoreScheduleType.WEEKLY,
                    steps = listOf("Clear rubbish & mats from inside", "Wash exterior top-to-bottom", "Rinse and wipe windows streak-free")
                ),
                ChoreTemplate(
                    id = "tpl_bathroom_clean",
                    title = "Deep Clean Bathroom",
                    description = "Clean sink, mirror, shower glass, and swap out fresh towels.",
                    category = ChoreCategory.DEEP_CLEAN,
                    rewardPence = 300L,
                    estimatedMinutes = 20L,
                    scheduleType = ChoreScheduleType.WEEKLY,
                    steps = listOf("Wipe mirror & sink taps", "Scrub bath/shower tray", "Empty bin and hang fresh towels")
                ),
                ChoreTemplate(
                    id = "tpl_laundry_cycle",
                    title = "Run & Fold Full Laundry Load",
                    description = "Sort, wash, dry/hang, and fold a full household load.",
                    category = ChoreCategory.HOUSEHOLD,
                    rewardPence = 250L,
                    estimatedMinutes = 20L,
                    scheduleType = ChoreScheduleType.WEEKLY,
                    steps = listOf("Separate lights and darks", "Hang or dry promptly", "Fold and stack by family member")
                )
            )
        ),
        ChorePack(
            id = "pack_chore_weekend",
            title = "Weekend Reset",
            subtitle = "Quick Saturday/Sunday jobs anyone in the family can claim",
            recommendedAgeMode = null,
            badgeLabel = "All Ages",
            items = listOf(
                ChoreTemplate(
                    id = "tpl_bins_recycling",
                    title = "Bins & Recycling Run",
                    description = "Empty indoor bins, replace liners, and sort recycling outside.",
                    category = ChoreCategory.OUTDOOR,
                    rewardPence = 100L,
                    estimatedMinutes = 10L,
                    scheduleType = ChoreScheduleType.WEEKLY,
                    steps = listOf("Empty bedroom & bathroom bins", "Put fresh liners in", "Place sorted bags in outdoor bins")
                ),
                ChoreTemplate(
                    id = "tpl_shoe_hallway",
                    title = "Organise Hallway & Shoes",
                    description = "Line up shoes, hang coats, and clear school bags from the doorway.",
                    category = ChoreCategory.HOUSEHOLD,
                    rewardPence = 75L,
                    estimatedMinutes = 8L,
                    scheduleType = ChoreScheduleType.WEEKLY,
                    steps = listOf("Pair up all shoes on the rack", "Hang coats and scarves on hooks")
                ),
                ChoreTemplate(
                    id = "tpl_bedroom_reset",
                    title = "Full Bedroom Reset",
                    description = "Fresh sheets, tidy desk, and clear floor ready for Monday.",
                    category = ChoreCategory.DEEP_CLEAN,
                    rewardPence = 150L,
                    estimatedMinutes = 15L,
                    scheduleType = ChoreScheduleType.WEEKLY,
                    steps = listOf("Clear desk & bedside table", "Put dirty clothes in hamper", "Tidy shelves and vacuum floor")
                )
            )
        )
    )

    val REWARD_PACKS: List<RewardPack> = listOf(
        RewardPack(
            id = "pack_reward_screen",
            title = com.example.TidyTerms.TERM_SCREEN_GAMING_REWARDS,
            subtitle = "Popular digital rewards with clear parent approval",
            badgeLabel = "Most Popular",
            items = listOf(
                RewardTemplate(
                    id = "tpl_rw_screen_30",
                    title = "Extra 30 Mins Screen Time",
                    description = "Redeem for 30 bonus minutes on tablet, console, or TV.",
                    category = RewardCategory.SCREEN_TIME,
                    costPence = 150L,
                    iconName = "tv"
                ),
                RewardTemplate(
                    id = "tpl_rw_movie_pick",
                    title = "Family Movie Night Pick",
                    description = "You choose the movie and snacks for Friday or Saturday night.",
                    category = RewardCategory.SCREEN_TIME,
                    costPence = 200L,
                    iconName = "movie"
                ),
                RewardTemplate(
                    id = "tpl_rw_coop_game",
                    title = "Co-op Gaming with Parent",
                    description = "45 minutes of uninterrupted multiplayer gaming together.",
                    category = RewardCategory.SCREEN_TIME,
                    costPence = 250L,
                    iconName = "sports_esports"
                )
            )
        ),
        RewardPack(
            id = "pack_reward_family",
            title = "Family Outings & Quality Time",
            subtitle = "Zero-screen experiences kids love saving toward",
            badgeLabel = "Family Favourites",
            items = listOf(
                RewardTemplate(
                    id = "tpl_rw_dinner_pick",
                    title = "Choose Tonight's Dinner",
                    description = "Pick the family meal or takeaway for one evening this week.",
                    category = RewardCategory.PRIVILEGES,
                    costPence = 250L,
                    iconName = "restaurant"
                ),
                RewardTemplate(
                    id = "tpl_rw_stay_up_late",
                    title = "Stay Up 30 Mins Late",
                    description = "Weekend bedtime pass for 30 extra minutes before lights out.",
                    category = RewardCategory.PRIVILEGES,
                    costPence = 200L,
                    iconName = "bedtime"
                ),
                RewardTemplate(
                    id = "tpl_rw_ice_cream_trip",
                    title = "Park & Ice Cream Outing",
                    description = "Special weekend trip to the park plus an ice cream treat.",
                    category = RewardCategory.OUTINGS,
                    costPence = 400L,
                    iconName = "icecream"
                )
            )
        ),
        RewardPack(
            id = "pack_reward_treats",
            title = "Treats & Everyday Privileges",
            subtitle = "Small, attainable ${com.example.TidyTerms.TERM_REWARDS_LOWER} to keep momentum high",
            badgeLabel = "Quick Wins",
            items = listOf(
                RewardTemplate(
                    id = "tpl_rw_dessert_upgrade",
                    title = "Special Dessert Treat",
                    description = "Pick a bakery treat or special dessert after dinner.",
                    category = RewardCategory.TREATS,
                    costPence = 150L,
                    iconName = "cake"
                ),
                RewardTemplate(
                    id = "tpl_rw_car_dj",
                    title = "Car DJ for a Week",
                    description = "You control the music playlist on every family car ride.",
                    category = RewardCategory.PRIVILEGES,
                    costPence = 100L,
                    iconName = "music_note"
                ),
                RewardTemplate(
                    id = "tpl_rw_toy_voucher",
                    title = "Toy / Book Shop Contribution",
                    description = "Redeem toward a new book, Lego set, or hobby item.",
                    category = RewardCategory.TOYS,
                    costPence = 500L,
                    iconName = "toys"
                )
            )
        )
    )

    fun chorePackForAgeMode(ageMode: ChildAgeMode): ChorePack {
        return CHORE_PACKS.firstOrNull { it.recommendedAgeMode == ageMode }
            ?: CHORE_PACKS.first()
    }

    fun recommendedChorePackFor(ageModes: List<ChildAgeMode>): ChorePack {
        val primary = ageModes.firstOrNull() ?: ChildAgeMode.EARNER
        return chorePackForAgeMode(primary)
    }
}
