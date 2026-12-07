package com.example.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.*
import com.example.ui.theme.*
import com.example.utils.TrackWiseUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class AchievementCategory(
    val label: String,
    val icon: ImageVector,
    val accentColor: Color
) {
    STREAKS("Streaks", Icons.Default.LocalFireDepartment, BrandOrange),
    HABITS("Habits", Icons.Default.Repeat, BrandViolet),
    TASKS_FOCUS("Tasks & Focus", Icons.Default.CheckCircle, BrandGreen),
    WELLNESS("Wellness", Icons.Default.Favorite, BrandRose),
    FINANCE_STOCKS("Finance & Stocks", Icons.Default.TrendingUp, BrandAmber),
    SPIRITUAL("Spiritual", Icons.Default.AutoAwesome, BrandCyan),
    LIFE_NOTES("Life & Notes", Icons.Default.Book, BrandPink),
    SECRET("Secret", Icons.Default.HelpOutline, BrandIndigo)
}

data class BadgeSpec(
    val days: Int,
    val name: String,
    val medal: String,
    val tier: String,
    val desc: String
) {
    val description: String get() = desc
}

/**
 * Extended 21-step Streak Milestone Ladder spanning Day 1 to Day 1,000 across 5 mastery tiers.
 */
val ALL_STANDARD_HABIT_BADGES = listOf(
    // Launchpad (Bronze)
    BadgeSpec(1, "First Spark", "🥉", "Common", "Ignited day one of a new rhythm."),
    BadgeSpec(2, "Double Beat", "🥉", "Common", "Showed up two consecutive days."),
    BadgeSpec(3, "Three-Day Rhythm", "🥉", "Common", "Moved past the hardest early hump."),
    BadgeSpec(5, "Workweek Flow", "🥉", "Rare", "Five consecutive days of steady focus."),
    BadgeSpec(7, "Full Circle Week", "🥉", "Rare", "Completed one unbroken week."),
    // Builder (Silver)
    BadgeSpec(10, "Double-Digit Drive", "🥈", "Rare", "Ten straight days of showing up."),
    BadgeSpec(14, "Fortnight Anchor", "🥈", "Epic", "Two full weeks locked into your routine."),
    BadgeSpec(21, "Neural Pathway", "🥈", "Epic", "Three weeks wiring a lasting habit."),
    BadgeSpec(30, "Lunar Mastery", "🥈", "Epic", "One complete month without breaking stride."),
    BadgeSpec(45, "Mid-Season Momentum", "🥈", "Epic", "Forty-five days of calm, steady cadence."),
    // Master (Gold)
    BadgeSpec(60, "Twin Moons", "🥇", "Legendary", "Two full months of unshakable discipline."),
    BadgeSpec(75, "Diamond Discipline", "🥇", "Legendary", "Seventy-five days of resolute craft."),
    BadgeSpec(90, "Seasonal Sovereign", "🥇", "Legendary", "A full quarter of daily mastery."),
    BadgeSpec(100, "Centurion of Focus", "🥇", "Legendary", "Reached the iconic 100-day summit."),
    BadgeSpec(150, "Five-Month Beacon", "🥇", "Legendary", "One hundred fifty days shining steady."),
    // Legend (Platinum)
    BadgeSpec(180, "Half-Year Horizon", "💎", "Mythic", "Six unbroken months of commitment."),
    BadgeSpec(250, "Quarter-Millennium", "💎", "Mythic", "Two hundred fifty days of consistency."),
    BadgeSpec(365, "Solar Orbit", "💎", "Mythic", "One complete year around the sun."),
    // Eternal (Crown)
    BadgeSpec(500, "Half-Millennium Sage", "👑", "Mythic", "Five hundred days living your craft."),
    BadgeSpec(730, "Twin-Year Luminary", "👑", "Mythic", "Two full years of unbroken devotion."),
    BadgeSpec(1000, "Millennium Immortal", "👑", "Mythic", "One thousand straight days — a lifelong legacy.")
)

val HABIT_STREAK_MILESTONE_DAYS: List<Int> = ALL_STANDARD_HABIT_BADGES.map { it.days }

data class AchievementTelemetry(
    val earlyBirdCount: Int = 0,
    val nightOwlCount: Int = 0,
    val midnightCount: Int = 0,
    val dawnDevoteeCount: Int = 0,
    val comeback3Count: Int = 0,
    val comeback7Count: Int = 0,
    val mindfulResumeCount: Int = 0,
    val focusSessionsCompleted: Int = 0,
    val focusMinutesCompleted: Int = 0,
    val lateNightNotesCount: Int = 0,
    val tasbihLifetimeTaps: Int = 0,
    val tasbihTargetsCompleted: Int = 0,
    val tasbihCustomCount: Int = 0,
    val bestDailyPillarsCount: Int = 0,
    val sameDayIncomeAndSavingsCount: Int = 0
)

data class AchievementItemSpec(
    val title: String,
    val desc: String,
    val progress: Int,
    val target: Int,
    val icon: ImageVector,
    val iconColor: Color,
    val tier: String = "EPIC",
    val isBadge: Boolean = false,
    val category: AchievementCategory = AchievementCategory.HABITS,
    val isSecret: Boolean = false,
    val secretHint: String = "",
    val medal: String? = null
)

/**
 * Evaluates Perfect Days (100% of due habits completed on days with >= 2 scheduled habits)
 * across the last 60 days so historical consistency counts automatically.
 */
private fun computePerfectDayMetrics(allHabits: List<HabitEntity>): Pair<Int, Int> {
    if (allHabits.size < 2) return 0 to 0
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val completedByHabit = allHabits.associate { it.id to TrackWiseUtils.deserializeStringList(it.daysCompletedJson) }
    var totalPerfect = 0
    var currentStreak = 0
    var bestStreak = 0
    val cal = Calendar.getInstance()
    val dates = (0 until 60).map { offset ->
        val c = cal.clone() as Calendar
        c.add(Calendar.DAY_OF_YEAR, -offset)
        sdf.format(c.time)
    }.reversed()

    for (dateStr in dates) {
        val scheduled = allHabits.filter { TrackWiseUtils.shouldShowHabitOnDate(it, dateStr) }
        if (scheduled.size >= 2) {
            val allDone = scheduled.all { habit ->
                TrackWiseUtils.isHabitCompletedOnDate(habit, completedByHabit[habit.id].orEmpty(), dateStr)
            }
            if (allDone) {
                totalPerfect++
                currentStreak++
                if (currentStreak > bestStreak) bestStreak = currentStreak
            } else {
                currentStreak = 0
            }
        }
    }
    return totalPerfect to bestStreak
}

fun getAllSystemAchievements(
    allTasks: List<TaskEntity>,
    allHabits: List<HabitEntity>,
    allFinanceLogs: List<FinanceLogEntity>,
    allWishlist: List<WishItemEntity>,
    allBirthdays: List<BirthdayEntity>,
    badHabits: List<TrackWiseViewModel.BadHabitSpec>,
    socialCircleSize: Int,
    hasActiveAlarm: Boolean,
    alarmsCount: Int,
    waterLogs: List<WaterLogEntity>,
    streakHistory: List<StreakHistoryEntity>,
    userLevel: Int,
    totalXP: Int,
    bookmarkedSeerahCount: Int = 0,
    weightEntriesCount: Int = 0,
    netWorth: Double = 0.0,
    exerciseLogs: List<ExerciseLogEntity> = emptyList(),
    sleepLogs: List<SleepLogEntity> = emptyList(),
    vitalReadings: List<VitalReadingEntity> = emptyList(),
    tabletReminders: List<TabletReminderEntity> = emptyList(),
    stockTrades: List<StockTradeEntity> = emptyList(),
    groceryItems: List<GroceryItemEntity> = emptyList(),
    notebooks: List<NotebookEntity> = emptyList(),
    notes: List<NoteEntity> = emptyList(),
    netWorthItems: List<NetWorthItemEntity> = emptyList(),
    telemetry: AchievementTelemetry = AchievementTelemetry()
): List<AchievementItemSpec> {
    val completedTasksCount = allTasks.count { it.completed }
    val highPriorityCompletedCount = allTasks.count { it.completed && it.priority.lowercase(Locale.ROOT) == "high" }
    val maxHabitStreak = allHabits.maxOfOrNull { it.maxStreak } ?: 0
    val totalHabitCheckIns = allHabits.sumOf { TrackWiseUtils.deserializeStringList(it.daysCompletedJson).distinct().size }
    val multiTargetHabitsCompletedDays = allHabits.filter { it.isMultipleTimesPerDay }.sumOf { habit ->
        val days = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
        val target = habit.multipleTimesTarget.coerceAtLeast(1)
        days.groupBy { it }.count { it.value.size >= target }
    }
    val habitsAt7dStreak = allHabits.count { it.streak >= 7 }
    val habitsAt14dStreak = allHabits.count { it.streak >= 14 }
    val habitsAt30dStreak = allHabits.count { it.streak >= 30 }
    val (perfectDaysTotal, perfectDaysBestStreak) = computePerfectDayMetrics(allHabits)

    val earnedHabitBadgesCount = allHabits.flatMap {
        TrackWiseUtils.deserializeIntList(it.badgesEarnedJson)
    }.distinct().size

    val totalWaterGlasses = waterLogs.sumOf { it.glasses }
    val waterGoalDays = waterLogs.count { it.goal > 0 && it.glasses >= it.goal }
    val totalExerciseSessions = exerciseLogs.size
    val totalExerciseMinutes = exerciseLogs.sumOf { it.durationMinutes }
    val totalSleepLogs = sleepLogs.size
    val restfulSleepNights = sleepLogs.count { it.hoursSlept >= 7.0 }
    val totalVitalReadings = vitalReadings.size
    val totalTabletDosesTaken = tabletReminders.sumOf { TrackWiseUtils.deserializeStringList(it.completedDatesJson).size }

    val totalIncomeAmount = allFinanceLogs.filter { it.type == "income" }.sumOf { it.amount }
    val totalExpenseCount = allFinanceLogs.count { it.type == "expense" }
    val totalSavingsAmount = allFinanceLogs.filter { it.type == "savings" }.sumOf { it.amount }
    val totalSavingsEntries = allFinanceLogs.count { it.type == "savings" }
    val closedProfitableTrades = stockTrades.count { (it.netRealizedPnL ?: it.netProfit) > 0.0 }
    val sameDayIncomeAndSavings = run {
        val incomeDates = allFinanceLogs.filter { it.type == "income" }.map { it.date.take(10) }.toSet()
        val savingsDates = allFinanceLogs.filter { it.type == "savings" }.map { it.date.take(10) }.toSet()
        maxOf(incomeDates.intersect(savingsDates).size, telemetry.sameDayIncomeAndSavingsCount)
    }

    val purchasedWishlistCount = allWishlist.count { it.purchased }
    val highValWishlistPurchased = allWishlist.count { it.purchased && it.price >= 10000 }
    val completedGroceriesCount = groceryItems.count { it.completed }
    val totalBadHabitLogs = badHabits.sumOf { it.logs.size }
    val wellnessHabitsCount = allHabits.count {
        val c = it.category.lowercase(Locale.ROOT)
        c.contains("wellness") || c.contains("health") || c.contains("fitness")
    }
    val learningHabitsCount = allHabits.count {
        val c = it.category.lowercase(Locale.ROOT)
        c.contains("learning") || c.contains("mind") || c.contains("study")
    }
    val workHabitsCount = allHabits.count {
        val c = it.category.lowercase(Locale.ROOT)
        c.contains("work") || c.contains("productivity") || c.contains("career")
    }
    val distinctHabitCategories = allHabits.map { it.category.trim().lowercase(Locale.ROOT) }.filter { it.isNotBlank() }.distinct().size

    return listOf(
        // ============================================================
        // 1. STREAKS & CONSISTENCY COMBOS
        // ============================================================
        AchievementItemSpec(
            title = "First Flame",
            desc = "Complete your first habit check-in and start a streak.",
            progress = if (maxHabitStreak > 0) 1 else 0,
            target = 1,
            icon = Icons.Default.LocalFireDepartment,
            iconColor = BrandOrange,
            tier = "COMMON",
            category = AchievementCategory.STREAKS
        ),
        AchievementItemSpec(
            title = "Dual Momentum",
            desc = "Maintain 2 different habits at a 7-day active streak simultaneously.",
            progress = habitsAt7dStreak,
            target = 2,
            icon = Icons.Default.Bolt,
            iconColor = BrandCyan,
            tier = "RARE",
            category = AchievementCategory.STREAKS
        ),
        AchievementItemSpec(
            title = "Harmonic Trio",
            desc = "Hold 3 different habits on active 7-day streaks at the same time.",
            progress = habitsAt7dStreak,
            target = 3,
            icon = Icons.Default.AutoAwesome,
            iconColor = BrandViolet,
            tier = "EPIC",
            category = AchievementCategory.STREAKS
        ),
        AchievementItemSpec(
            title = "Symphony of Discipline",
            desc = "Keep 5 different habits at active 14-day streaks together.",
            progress = habitsAt14dStreak,
            target = 5,
            icon = Icons.Default.WorkspacePremium,
            iconColor = BrandAmber,
            tier = "LEGENDARY",
            category = AchievementCategory.STREAKS
        ),
        AchievementItemSpec(
            title = "Unstoppable Constellation",
            desc = "Sustain 3 habits simultaneously at 30-day active streaks.",
            progress = habitsAt30dStreak,
            target = 3,
            icon = Icons.Default.EmojiEvents,
            iconColor = BrandRose,
            tier = "MYTHIC",
            category = AchievementCategory.STREAKS
        ),
        AchievementItemSpec(
            title = "Clean Sweep",
            desc = "Achieve your first Perfect Day by finishing every scheduled habit.",
            progress = perfectDaysTotal,
            target = 1,
            icon = Icons.Default.Verified,
            iconColor = BrandGreen,
            tier = "COMMON",
            category = AchievementCategory.STREAKS
        ),
        AchievementItemSpec(
            title = "Golden Week",
            desc = "Complete 7 total Perfect Days with 100% habit follow-through.",
            progress = perfectDaysTotal,
            target = 7,
            icon = Icons.Default.Star,
            iconColor = BrandAmber,
            tier = "EPIC",
            category = AchievementCategory.STREAKS
        ),
        AchievementItemSpec(
            title = "Flawless Fortnight",
            desc = "String together 14 consecutive Perfect Days across all due habits.",
            progress = perfectDaysBestStreak,
            target = 14,
            icon = Icons.Default.Diamond,
            iconColor = BrandRose,
            tier = "MYTHIC",
            category = AchievementCategory.STREAKS
        ),
        AchievementItemSpec(
            title = "Second Wind",
            desc = "Bounce back after a missed day and rebuild a 3-day streak.",
            progress = telemetry.comeback3Count,
            target = 1,
            icon = Icons.Default.Refresh,
            iconColor = BrandCyan,
            tier = "RARE",
            category = AchievementCategory.STREAKS
        ),
        AchievementItemSpec(
            title = "Phoenix Rising",
            desc = "Recover from a broken streak and climb all the way back to 7 days.",
            progress = telemetry.comeback7Count,
            target = 1,
            icon = Icons.Default.Whatshot,
            iconColor = BrandOrange,
            tier = "EPIC",
            category = AchievementCategory.STREAKS
        ),
        AchievementItemSpec(
            title = "Milestone Collector",
            desc = "Unlock 6 distinct streak milestone badges across your habits.",
            progress = earnedHabitBadgesCount,
            target = 6,
            icon = Icons.Default.MilitaryTech,
            iconColor = BrandViolet,
            tier = "EPIC",
            category = AchievementCategory.STREAKS
        ),
        AchievementItemSpec(
            title = "Hall of Milestones",
            desc = "Unlock 12 distinct streak milestone badges on your journey.",
            progress = earnedHabitBadgesCount,
            target = 12,
            icon = Icons.Default.WorkspacePremium,
            iconColor = BrandAmber,
            tier = "LEGENDARY",
            category = AchievementCategory.STREAKS
        ),
        AchievementItemSpec(
            title = "Chronicle of Consistency",
            desc = "Record 100 total days in your daily activity streak history.",
            progress = streakHistory.size,
            target = 100,
            icon = Icons.Default.DateRange,
            iconColor = BrandViolet,
            tier = "LEGENDARY",
            category = AchievementCategory.STREAKS
        ),
        AchievementItemSpec(
            title = "Yearlong Devotion",
            desc = "Accumulate 365 total days of recorded streak history.",
            progress = streakHistory.size,
            target = 365,
            icon = Icons.Default.CalendarMonth,
            iconColor = BrandRose,
            tier = "MYTHIC",
            category = AchievementCategory.STREAKS
        ),

        // ============================================================
        // 2. HABITS & DAILY BALANCE
        // ============================================================
        AchievementItemSpec(
            title = "Life Designer",
            desc = "Create 3 active habits to shape your daily rhythm.",
            progress = allHabits.size,
            target = 3,
            icon = Icons.Default.Repeat,
            iconColor = BrandViolet,
            tier = "COMMON",
            category = AchievementCategory.HABITS
        ),
        AchievementItemSpec(
            title = "Routine Curator",
            desc = "Build a structured rhythm with 5 active habits.",
            progress = allHabits.size,
            target = 5,
            icon = Icons.Default.Shield,
            iconColor = BrandAmber,
            tier = "RARE",
            category = AchievementCategory.HABITS
        ),
        AchievementItemSpec(
            title = "Master of Cadence",
            desc = "Orchestrate 10 active habits across your lifestyle.",
            progress = allHabits.size,
            target = 10,
            icon = Icons.Default.WorkspacePremium,
            iconColor = BrandCyan,
            tier = "LEGENDARY",
            category = AchievementCategory.HABITS
        ),
        AchievementItemSpec(
            title = "Well-Rounded Life",
            desc = "Track habits across at least 3 distinct life categories.",
            progress = distinctHabitCategories,
            target = 3,
            icon = Icons.Default.Category,
            iconColor = BrandGreen,
            tier = "RARE",
            category = AchievementCategory.HABITS
        ),
        AchievementItemSpec(
            title = "Steady Footsteps",
            desc = "Log 50 total habit check-in days across all habits.",
            progress = totalHabitCheckIns,
            target = 50,
            icon = Icons.Default.DirectionsWalk,
            iconColor = BrandCyan,
            tier = "RARE",
            category = AchievementCategory.HABITS
        ),
        AchievementItemSpec(
            title = "Habit Virtuoso",
            desc = "Accumulate 250 total habit check-in days.",
            progress = totalHabitCheckIns,
            target = 250,
            icon = Icons.Default.Star,
            iconColor = BrandViolet,
            tier = "LEGENDARY",
            category = AchievementCategory.HABITS
        ),
        AchievementItemSpec(
            title = "Thousand-Day Footprint",
            desc = "Log 1,000 total habit check-in days across your lifetime.",
            progress = totalHabitCheckIns,
            target = 1000,
            icon = Icons.Default.EmojiEvents,
            iconColor = BrandAmber,
            tier = "MYTHIC",
            category = AchievementCategory.HABITS
        ),
        AchievementItemSpec(
            title = "Daily Precision",
            desc = "Reach the full daily count target on a multi-step habit 10 times.",
            progress = multiTargetHabitsCompletedDays,
            target = 10,
            icon = Icons.Default.TrackChanges,
            iconColor = BrandOrange,
            tier = "EPIC",
            category = AchievementCategory.HABITS
        ),
        AchievementItemSpec(
            title = "Wellness Pillar",
            desc = "Nurture 3 wellness or health-focused habits.",
            progress = wellnessHabitsCount,
            target = 3,
            icon = Icons.Default.FavoriteBorder,
            iconColor = BrandRose,
            tier = "RARE",
            category = AchievementCategory.HABITS
        ),
        AchievementItemSpec(
            title = "Lifelong Learner",
            desc = "Cultivate 3 learning, study, or mindset habits.",
            progress = learningHabitsCount,
            target = 3,
            icon = Icons.Default.Psychology,
            iconColor = BrandViolet,
            tier = "RARE",
            category = AchievementCategory.HABITS
        ),
        AchievementItemSpec(
            title = "Craft & Career",
            desc = "Track 3 work or productivity habits consistently.",
            progress = workHabitsCount,
            target = 3,
            icon = Icons.Default.Build,
            iconColor = BrandCyan,
            tier = "RARE",
            category = AchievementCategory.HABITS
        ),
        AchievementItemSpec(
            title = "Rising Mastery",
            desc = "Reach Level 10 on your personal mastery journey.",
            progress = userLevel,
            target = 10,
            icon = Icons.Default.ArrowUpward,
            iconColor = BrandCyan,
            tier = "EPIC",
            category = AchievementCategory.HABITS
        ),
        AchievementItemSpec(
            title = "Sovereign Milestone",
            desc = "Reach Level 25 and unlock Prestige territory.",
            progress = userLevel,
            target = 25,
            icon = Icons.Default.EmojiEvents,
            iconColor = BrandAmber,
            tier = "LEGENDARY",
            category = AchievementCategory.HABITS
        ),
        AchievementItemSpec(
            title = "Ascended Legend",
            desc = "Reach Level 50 and enter infinite Prestige ranks.",
            progress = userLevel,
            target = 50,
            icon = Icons.Default.Diamond,
            iconColor = BrandRose,
            tier = "MYTHIC",
            category = AchievementCategory.HABITS
        ),
        AchievementItemSpec(
            title = "XP Luminary",
            desc = "Earn 5,000 total XP points through consistent daily action.",
            progress = totalXP,
            target = 5000,
            icon = Icons.Default.AutoAwesome,
            iconColor = BrandPink,
            tier = "LEGENDARY",
            category = AchievementCategory.HABITS
        ),

        // ============================================================
        // 3. TASKS & FOCUS
        // ============================================================
        AchievementItemSpec(
            title = "First Stride",
            desc = "Complete 3 tasks and build execution momentum.",
            progress = completedTasksCount,
            target = 3,
            icon = Icons.Default.CheckCircle,
            iconColor = BrandGreen,
            tier = "COMMON",
            category = AchievementCategory.TASKS_FOCUS
        ),
        AchievementItemSpec(
            title = "Steady Executor",
            desc = "Complete 10 tasks smoothly and reliably.",
            progress = completedTasksCount,
            target = 10,
            icon = Icons.Default.TaskAlt,
            iconColor = BrandCyan,
            tier = "RARE",
            category = AchievementCategory.TASKS_FOCUS
        ),
        AchievementItemSpec(
            title = "Task Virtuoso",
            desc = "Complete 25 distinct tasks across your projects.",
            progress = completedTasksCount,
            target = 25,
            icon = Icons.Default.PrecisionManufacturing,
            iconColor = BrandViolet,
            tier = "EPIC",
            category = AchievementCategory.TASKS_FOCUS
        ),
        AchievementItemSpec(
            title = "Momentum Director",
            desc = "Complete 50 tasks to master your workflow.",
            progress = completedTasksCount,
            target = 50,
            icon = Icons.Default.MilitaryTech,
            iconColor = BrandAmber,
            tier = "LEGENDARY",
            category = AchievementCategory.TASKS_FOCUS
        ),
        AchievementItemSpec(
            title = "Century of Action",
            desc = "Complete 100 tasks with unwavering focus.",
            progress = completedTasksCount,
            target = 100,
            icon = Icons.Default.WorkspacePremium,
            iconColor = BrandGreen,
            tier = "LEGENDARY",
            category = AchievementCategory.TASKS_FOCUS
        ),
        AchievementItemSpec(
            title = "Legacy Executor",
            desc = "Complete 500 tasks — an extraordinary record of follow-through.",
            progress = completedTasksCount,
            target = 500,
            icon = Icons.Default.EmojiEvents,
            iconColor = BrandRose,
            tier = "MYTHIC",
            category = AchievementCategory.TASKS_FOCUS
        ),
        AchievementItemSpec(
            title = "Clarity Under Pressure",
            desc = "Complete your first high-priority task.",
            progress = highPriorityCompletedCount,
            target = 1,
            icon = Icons.Default.ElectricBolt,
            iconColor = BrandRose,
            tier = "COMMON",
            category = AchievementCategory.TASKS_FOCUS
        ),
        AchievementItemSpec(
            title = "Priority Virtuoso",
            desc = "Complete 10 high-priority tasks when it matters most.",
            progress = highPriorityCompletedCount,
            target = 10,
            icon = Icons.Default.Bolt,
            iconColor = BrandViolet,
            tier = "EPIC",
            category = AchievementCategory.TASKS_FOCUS
        ),
        AchievementItemSpec(
            title = "Decisive Leader",
            desc = "Conquer 30 high-priority tasks with calm precision.",
            progress = highPriorityCompletedCount,
            target = 30,
            icon = Icons.Default.Diamond,
            iconColor = BrandAmber,
            tier = "MYTHIC",
            category = AchievementCategory.TASKS_FOCUS
        ),
        AchievementItemSpec(
            title = "Thoughtful Planner",
            desc = "Organize 15 planned tasks in your workspace.",
            progress = allTasks.size,
            target = 15,
            icon = Icons.Default.EditCalendar,
            iconColor = BrandCyan,
            tier = "RARE",
            category = AchievementCategory.TASKS_FOCUS
        ),
        AchievementItemSpec(
            title = "Visionary Architect",
            desc = "Map out 100 tasks across your personal roadmap.",
            progress = allTasks.size,
            target = 100,
            icon = Icons.Default.Architecture,
            iconColor = BrandViolet,
            tier = "LEGENDARY",
            category = AchievementCategory.TASKS_FOCUS
        ),
        AchievementItemSpec(
            title = "Deep Work Initiate",
            desc = "Finish your first complete Focus Timer session.",
            progress = telemetry.focusSessionsCompleted,
            target = 1,
            icon = Icons.Default.Timer,
            iconColor = BrandIndigo,
            tier = "COMMON",
            category = AchievementCategory.TASKS_FOCUS
        ),
        AchievementItemSpec(
            title = "Flow State Devotee",
            desc = "Complete 10 uninterrupted Focus Timer sessions.",
            progress = telemetry.focusSessionsCompleted,
            target = 10,
            icon = Icons.Default.HourglassFull,
            iconColor = BrandViolet,
            tier = "EPIC",
            category = AchievementCategory.TASKS_FOCUS
        ),
        AchievementItemSpec(
            title = "Hours of Deep Focus",
            desc = "Accumulate 300 minutes (5 hours) inside the Focus Timer.",
            progress = telemetry.focusMinutesCompleted,
            target = 300,
            icon = Icons.Default.Psychology,
            iconColor = BrandAmber,
            tier = "LEGENDARY",
            category = AchievementCategory.TASKS_FOCUS
        ),

        // ============================================================
        // 4. WELLNESS & HEALTH
        // ============================================================
        AchievementItemSpec(
            title = "First Sip",
            desc = "Log your first glass of water for mindful hydration.",
            progress = totalWaterGlasses,
            target = 1,
            icon = Icons.Default.WaterDrop,
            iconColor = BrandCyan,
            tier = "COMMON",
            category = AchievementCategory.WELLNESS
        ),
        AchievementItemSpec(
            title = "Hydration Harmony",
            desc = "Meet your daily water target on 7 separate days.",
            progress = waterGoalDays,
            target = 7,
            icon = Icons.Default.Opacity,
            iconColor = BrandCyan,
            tier = "RARE",
            category = AchievementCategory.WELLNESS
        ),
        AchievementItemSpec(
            title = "Pure Vitality",
            desc = "Log 100 total glasses of water.",
            progress = totalWaterGlasses,
            target = 100,
            icon = Icons.Default.InvertColors,
            iconColor = BrandViolet,
            tier = "EPIC",
            category = AchievementCategory.WELLNESS
        ),
        AchievementItemSpec(
            title = "Ocean of Wellness",
            desc = "Log 1,000 total glasses of water on your wellness journey.",
            progress = totalWaterGlasses,
            target = 1000,
            icon = Icons.Default.Water,
            iconColor = BrandIndigo,
            tier = "MYTHIC",
            category = AchievementCategory.WELLNESS
        ),
        AchievementItemSpec(
            title = "Restful Night",
            desc = "Log your first night of sleep tracking.",
            progress = totalSleepLogs,
            target = 1,
            icon = Icons.Default.Bedtime,
            iconColor = BrandIndigo,
            tier = "COMMON",
            category = AchievementCategory.WELLNESS
        ),
        AchievementItemSpec(
            title = "Sleep Guardian",
            desc = "Record 7 restful nights with 7+ hours of sleep.",
            progress = restfulSleepNights,
            target = 7,
            icon = Icons.Default.NightsStay,
            iconColor = BrandViolet,
            tier = "RARE",
            category = AchievementCategory.WELLNESS
        ),
        AchievementItemSpec(
            title = "Circadian Mastery",
            desc = "Log 30 nights of sleep to understand your recovery rhythm.",
            progress = totalSleepLogs,
            target = 30,
            icon = Icons.Default.Brightness3,
            iconColor = BrandAmber,
            tier = "LEGENDARY",
            category = AchievementCategory.WELLNESS
        ),
        AchievementItemSpec(
            title = "Movement Spark",
            desc = "Record your first completed workout session.",
            progress = totalExerciseSessions,
            target = 1,
            icon = Icons.Default.FitnessCenter,
            iconColor = BrandGreen,
            tier = "COMMON",
            category = AchievementCategory.WELLNESS
        ),
        AchievementItemSpec(
            title = "Active Rhythm",
            desc = "Log 10 completed workout sessions.",
            progress = totalExerciseSessions,
            target = 10,
            icon = Icons.Default.DirectionsRun,
            iconColor = BrandOrange,
            tier = "RARE",
            category = AchievementCategory.WELLNESS
        ),
        AchievementItemSpec(
            title = "Endurance Voyager",
            desc = "Log 300 total minutes of exercise.",
            progress = totalExerciseMinutes,
            target = 300,
            icon = Icons.Default.Timer,
            iconColor = BrandViolet,
            tier = "EPIC",
            category = AchievementCategory.WELLNESS
        ),
        AchievementItemSpec(
            title = "Peak Conditioning",
            desc = "Accumulate 1,200 minutes (20 hours) of dedicated movement.",
            progress = totalExerciseMinutes,
            target = 1200,
            icon = Icons.Default.EmojiEvents,
            iconColor = BrandRose,
            tier = "MYTHIC",
            category = AchievementCategory.WELLNESS
        ),
        AchievementItemSpec(
            title = "Steady Scale",
            desc = "Track 10 weight entries to stay mindful of your trend.",
            progress = weightEntriesCount,
            target = 10,
            icon = Icons.Default.MonitorWeight,
            iconColor = BrandRose,
            tier = "RARE",
            category = AchievementCategory.WELLNESS
        ),
        AchievementItemSpec(
            title = "Vitality Watcher",
            desc = "Record 10 vital readings (blood pressure or blood sugar).",
            progress = totalVitalReadings,
            target = 10,
            icon = Icons.Default.MonitorHeart,
            iconColor = BrandRose,
            tier = "EPIC",
            category = AchievementCategory.WELLNESS
        ),
        AchievementItemSpec(
            title = "Consistent Care",
            desc = "Check off 14 scheduled medicine or tablet doses on time.",
            progress = totalTabletDosesTaken,
            target = 14,
            icon = Icons.Default.Medication,
            iconColor = BrandGreen,
            tier = "EPIC",
            category = AchievementCategory.WELLNESS
        ),

        // ============================================================
        // 5. FINANCE & STOCK MARKET
        // ============================================================
        AchievementItemSpec(
            title = "First Savings Seed",
            desc = "Record your first dedicated savings log.",
            progress = totalSavingsEntries,
            target = 1,
            icon = Icons.Default.Savings,
            iconColor = BrandGreen,
            tier = "COMMON",
            category = AchievementCategory.FINANCE_STOCKS
        ),
        AchievementItemSpec(
            title = "Mindful Spender",
            desc = "Track 25 expense transactions to bring clarity to spending.",
            progress = totalExpenseCount,
            target = 25,
            icon = Icons.Default.ReceiptLong,
            iconColor = BrandViolet,
            tier = "RARE",
            category = AchievementCategory.FINANCE_STOCKS
        ),
        AchievementItemSpec(
            title = "Budget Clarifier",
            desc = "Record 100 individual expense logs with consistent awareness.",
            progress = totalExpenseCount,
            target = 100,
            icon = Icons.Default.Assessment,
            iconColor = BrandOrange,
            tier = "EPIC",
            category = AchievementCategory.FINANCE_STOCKS
        ),
        AchievementItemSpec(
            title = "Reserve Builder",
            desc = "Accumulate ₹50,000 in recorded savings.",
            progress = totalSavingsAmount.toInt(),
            target = 50000,
            icon = Icons.Default.AccountBalanceWallet,
            iconColor = BrandAmber,
            tier = "LEGENDARY",
            category = AchievementCategory.FINANCE_STOCKS
        ),
        AchievementItemSpec(
            title = "Prosperity Steward",
            desc = "Accumulate ₹1,00,000 in recorded income.",
            progress = totalIncomeAmount.toInt(),
            target = 100000,
            icon = Icons.Default.AttachMoney,
            iconColor = BrandGreen,
            tier = "LEGENDARY",
            category = AchievementCategory.FINANCE_STOCKS
        ),
        AchievementItemSpec(
            title = "Abundance Architect",
            desc = "Build a recorded Net Worth of ₹2,00,000.",
            progress = netWorth.toInt().coerceAtLeast(0),
            target = 200000,
            icon = Icons.Default.AccountBalance,
            iconColor = BrandPink,
            tier = "MYTHIC",
            category = AchievementCategory.FINANCE_STOCKS
        ),
        AchievementItemSpec(
            title = "Wealth Horizon",
            desc = "Reach a recorded Net Worth of ₹5,00,000.",
            progress = netWorth.toInt().coerceAtLeast(0),
            target = 500000,
            icon = Icons.Default.Diamond,
            iconColor = BrandAmber,
            tier = "MYTHIC",
            category = AchievementCategory.FINANCE_STOCKS
        ),
        AchievementItemSpec(
            title = "Balance Sheet Clarity",
            desc = "Track 5 distinct assets or liabilities in your Net Worth.",
            progress = netWorthItems.size,
            target = 5,
            icon = Icons.Default.PieChart,
            iconColor = BrandCyan,
            tier = "RARE",
            category = AchievementCategory.FINANCE_STOCKS
        ),
        AchievementItemSpec(
            title = "Market Observer",
            desc = "Log your first stock market trade.",
            progress = stockTrades.size,
            target = 1,
            icon = Icons.Default.ShowChart,
            iconColor = BrandGreen,
            tier = "COMMON",
            category = AchievementCategory.FINANCE_STOCKS
        ),
        AchievementItemSpec(
            title = "Green Close",
            desc = "Log 5 profitable stock trades with net positive returns.",
            progress = closedProfitableTrades,
            target = 5,
            icon = Icons.Default.TrendingUp,
            iconColor = BrandGreen,
            tier = "EPIC",
            category = AchievementCategory.FINANCE_STOCKS
        ),
        AchievementItemSpec(
            title = "Portfolio Strategist",
            desc = "Record 25 stock trades with disciplined tracking.",
            progress = stockTrades.size,
            target = 25,
            icon = Icons.Default.CandlestickChart,
            iconColor = BrandAmber,
            tier = "LEGENDARY",
            category = AchievementCategory.FINANCE_STOCKS
        ),

        // ============================================================
        // 6. SPIRITUAL & REFLECTION (TASBIH, ZIKAR & SEERAH)
        // ============================================================
        AchievementItemSpec(
            title = "Heart in Remembrance",
            desc = "Complete your first scheduled Tasbih Zikar target.",
            progress = telemetry.tasbihTargetsCompleted,
            target = 1,
            icon = Icons.Default.AutoAwesome,
            iconColor = BrandCyan,
            tier = "COMMON",
            category = AchievementCategory.SPIRITUAL
        ),
        AchievementItemSpec(
            title = "Personal Devotion",
            desc = "Add your own custom Arabic or Urdu Zikar tile to Tasbih.",
            progress = telemetry.tasbihCustomCount,
            target = 1,
            icon = Icons.Default.Favorite,
            iconColor = BrandViolet,
            tier = "RARE",
            category = AchievementCategory.SPIRITUAL
        ),
        AchievementItemSpec(
            title = "Hundredfold Dhikr",
            desc = "Tap 100 lifetime counts on your Tasbih counter.",
            progress = telemetry.tasbihLifetimeTaps,
            target = 100,
            icon = Icons.Default.TouchApp,
            iconColor = BrandGreen,
            tier = "RARE",
            category = AchievementCategory.SPIRITUAL
        ),
        AchievementItemSpec(
            title = "Thousandfold Serenity",
            desc = "Reach 1,000 lifetime Tasbih counts in remembrance.",
            progress = telemetry.tasbihLifetimeTaps,
            target = 1000,
            icon = Icons.Default.Spa,
            iconColor = BrandViolet,
            tier = "EPIC",
            category = AchievementCategory.SPIRITUAL
        ),
        AchievementItemSpec(
            title = "Steadfast Adhkar",
            desc = "Complete 15 scheduled Zikar targets across your routine.",
            progress = telemetry.tasbihTargetsCompleted,
            target = 15,
            icon = Icons.Default.Verified,
            iconColor = BrandAmber,
            tier = "LEGENDARY",
            category = AchievementCategory.SPIRITUAL
        ),
        AchievementItemSpec(
            title = "Luminous Remembrance",
            desc = "Accumulate 5,000 lifetime Tasbih counts.",
            progress = telemetry.tasbihLifetimeTaps,
            target = 5000,
            icon = Icons.Default.EmojiEvents,
            iconColor = BrandAmber,
            tier = "MYTHIC",
            category = AchievementCategory.SPIRITUAL
        ),
        AchievementItemSpec(
            title = "Seerah Seeker",
            desc = "Bookmark 5 Seerah historical events to reflect upon.",
            progress = bookmarkedSeerahCount,
            target = 5,
            icon = Icons.Default.MenuBook,
            iconColor = BrandCyan,
            tier = "RARE",
            category = AchievementCategory.SPIRITUAL
        ),
        AchievementItemSpec(
            title = "Scholar of Seerah",
            desc = "Bookmark 15 Seerah events to deepen your knowledge.",
            progress = bookmarkedSeerahCount,
            target = 15,
            icon = Icons.Default.AutoStories,
            iconColor = BrandAmber,
            tier = "LEGENDARY",
            category = AchievementCategory.SPIRITUAL
        ),

        // ============================================================
        // 7. LIFE, NOTES & COMMUNITY
        // ============================================================
        AchievementItemSpec(
            title = "First Thought",
            desc = "Capture your first note inside a personal notebook.",
            progress = notes.size,
            target = 1,
            icon = Icons.Default.EditNote,
            iconColor = BrandOrange,
            tier = "COMMON",
            category = AchievementCategory.LIFE_NOTES
        ),
        AchievementItemSpec(
            title = "Idea Collector",
            desc = "Write 15 notes to preserve your thoughts and insights.",
            progress = notes.size,
            target = 15,
            icon = Icons.Default.Book,
            iconColor = BrandViolet,
            tier = "RARE",
            category = AchievementCategory.LIFE_NOTES
        ),
        AchievementItemSpec(
            title = "Personal Library",
            desc = "Organize 5 distinct notebooks with 30+ captured notes.",
            progress = if (notebooks.size >= 5) notes.size else minOf(notes.size, 29),
            target = 30,
            icon = Icons.Default.LibraryBooks,
            iconColor = BrandAmber,
            tier = "LEGENDARY",
            category = AchievementCategory.LIFE_NOTES
        ),
        AchievementItemSpec(
            title = "Smart Shopper",
            desc = "Check off 15 items from your Grocery List.",
            progress = completedGroceriesCount,
            target = 15,
            icon = Icons.Default.ShoppingCart,
            iconColor = BrandGreen,
            tier = "RARE",
            category = AchievementCategory.LIFE_NOTES
        ),
        AchievementItemSpec(
            title = "Dream Fulfiller",
            desc = "Purchase 5 items you saved on your Wishlist.",
            progress = purchasedWishlistCount,
            target = 5,
            icon = Icons.Default.ShoppingBag,
            iconColor = BrandPink,
            tier = "EPIC",
            category = AchievementCategory.LIFE_NOTES
        ),
        AchievementItemSpec(
            title = "Milestone Reward",
            desc = "Fulfill a major Wishlist goal worth ₹10,000 or more.",
            progress = highValWishlistPurchased,
            target = 1,
            icon = Icons.Default.CardGiftcard,
            iconColor = BrandOrange,
            tier = "EPIC",
            category = AchievementCategory.LIFE_NOTES
        ),
        AchievementItemSpec(
            title = "Memory Keeper",
            desc = "Track 10 birthdays, anniversaries, or countdown occasions.",
            progress = allBirthdays.size,
            target = 10,
            icon = Icons.Default.Celebration,
            iconColor = BrandPink,
            tier = "RARE",
            category = AchievementCategory.LIFE_NOTES
        ),
        AchievementItemSpec(
            title = "Dawn Riser",
            desc = "Set up at least one active alarm to anchor your mornings.",
            progress = if (hasActiveAlarm) 1 else 0,
            target = 1,
            icon = Icons.Default.Alarm,
            iconColor = BrandAmber,
            tier = "COMMON",
            category = AchievementCategory.LIFE_NOTES
        ),
        AchievementItemSpec(
            title = "Timekeeper",
            desc = "Configure 3 custom alarms for your daily transitions.",
            progress = alarmsCount,
            target = 3,
            icon = Icons.Default.AlarmOn,
            iconColor = BrandViolet,
            tier = "RARE",
            category = AchievementCategory.LIFE_NOTES
        ),
        AchievementItemSpec(
            title = "Accountability Circle",
            desc = "Connect with 3 friends to inspire each other.",
            progress = socialCircleSize,
            target = 3,
            icon = Icons.Default.Group,
            iconColor = BrandCyan,
            tier = "RARE",
            category = AchievementCategory.LIFE_NOTES
        ),
        AchievementItemSpec(
            title = "Community Beacon",
            desc = "Grow your encouragement circle to 10 connected friends.",
            progress = socialCircleSize,
            target = 10,
            icon = Icons.Default.Groups,
            iconColor = BrandAmber,
            tier = "LEGENDARY",
            category = AchievementCategory.LIFE_NOTES
        ),
        AchievementItemSpec(
            title = "Honest Mirror",
            desc = "Track 2 habits you want to break with honest self-awareness.",
            progress = badHabits.size,
            target = 2,
            icon = Icons.Default.Visibility,
            iconColor = BrandGreen,
            tier = "COMMON",
            category = AchievementCategory.LIFE_NOTES
        ),
        AchievementItemSpec(
            title = "Chain Breaker",
            desc = "Log 5 honest reflections in Habit Breaker to build mastery.",
            progress = totalBadHabitLogs,
            target = 5,
            icon = Icons.Default.LinkOff,
            iconColor = BrandRose,
            tier = "EPIC",
            category = AchievementCategory.LIFE_NOTES
        ),

        // ============================================================
        // 8. SECRET MYSTERY BADGES (MASKED UNTIL UNLOCKED!)
        // ============================================================
        AchievementItemSpec(
            title = "Dawn Devotee",
            desc = "Completed a habit or Tasbih target in the quiet hours between 4:00 AM and 6:00 AM.",
            progress = telemetry.dawnDevoteeCount,
            target = 1,
            icon = Icons.Default.WbTwilight,
            iconColor = BrandAmber,
            tier = "EPIC",
            category = AchievementCategory.SECRET,
            isSecret = true,
            secretHint = "Rise before the sun and complete a habit or Zikar in the quiet dawn."
        ),
        AchievementItemSpec(
            title = "Early Bird Rhythm",
            desc = "Logged 5 morning completions before 7:00 AM.",
            progress = telemetry.earlyBirdCount,
            target = 5,
            icon = Icons.Default.WbSunny,
            iconColor = BrandOrange,
            tier = "LEGENDARY",
            category = AchievementCategory.SECRET,
            isSecret = true,
            secretHint = "Start five separate mornings ahead of the crowd."
        ),
        AchievementItemSpec(
            title = "Night Owl Finisher",
            desc = "Stayed committed and completed a task or habit after 10:00 PM.",
            progress = telemetry.nightOwlCount,
            target = 1,
            icon = Icons.Default.DarkMode,
            iconColor = BrandIndigo,
            tier = "RARE",
            category = AchievementCategory.SECRET,
            isSecret = true,
            secretHint = "Keep your promise even when the city winds down at night."
        ),
        AchievementItemSpec(
            title = "Eleventh-Hour Spark",
            desc = "Finished a task or habit during the final hour of the day (11:00–11:59 PM).",
            progress = telemetry.midnightCount,
            target = 1,
            icon = Icons.Default.AutoFixHigh,
            iconColor = BrandViolet,
            tier = "EPIC",
            category = AchievementCategory.SECRET,
            isSecret = true,
            secretHint = "Refuse to let the day close before midnight strikes."
        ),
        AchievementItemSpec(
            title = "Mindful Return",
            desc = "Paused a habit responsibly to protect your streak and resumed it cleanly.",
            progress = telemetry.mindfulResumeCount,
            target = 1,
            icon = Icons.Default.PauseCircle,
            iconColor = BrandViolet,
            tier = "RARE",
            category = AchievementCategory.SECRET,
            isSecret = true,
            secretHint = "Rest with intention, protect your progress, and return stronger."
        ),
        AchievementItemSpec(
            title = "Full-Spectrum Day",
            desc = "Logged progress across 4 different TrackWise pillars in a single day.",
            progress = telemetry.bestDailyPillarsCount,
            target = 4,
            icon = Icons.Default.Hub,
            iconColor = BrandCyan,
            tier = "LEGENDARY",
            category = AchievementCategory.SECRET,
            isSecret = true,
            secretHint = "Bring balance across four different areas of life before midnight."
        ),
        AchievementItemSpec(
            title = "Quiet Scribe",
            desc = "Captured a thoughtful note after 10:00 PM.",
            progress = telemetry.lateNightNotesCount,
            target = 1,
            icon = Icons.Default.Create,
            iconColor = BrandPink,
            tier = "RARE",
            category = AchievementCategory.SECRET,
            isSecret = true,
            secretHint = "Put pen to page after the evening grows quiet."
        ),
        AchievementItemSpec(
            title = "Balanced Ledger",
            desc = "Recorded both income and dedicated savings on the very same day.",
            progress = sameDayIncomeAndSavings,
            target = 1,
            icon = Icons.Default.Balance,
            iconColor = BrandGreen,
            tier = "EPIC",
            category = AchievementCategory.SECRET,
            isSecret = true,
            secretHint = "Pay yourself first on the same day abundance arrives."
        )
    )
}

/**
 * Combines the 21 extended Habit Streak Milestone badges (1d -> 1,000d) with all categorized
 * system and secret achievements so Dashboard, Social, and ViewModel share one single source of truth.
 */
fun getAllMasteryBoardItems(
    allHabits: List<HabitEntity>,
    systemAchievements: List<AchievementItemSpec>
): List<AchievementItemSpec> {
    val maxStreak = allHabits.maxOfOrNull { it.maxStreak } ?: 0
    val earnedBadgeDays = allHabits.flatMap {
        TrackWiseUtils.deserializeIntList(it.badgesEarnedJson)
    }.toSet()

    val streakBadges = ALL_STANDARD_HABIT_BADGES.map { spec ->
        val effectiveProgress = if (earnedBadgeDays.contains(spec.days)) maxOf(maxStreak, spec.days) else maxStreak
        val iconColor = when (spec.tier.uppercase(Locale.US)) {
            "MYTHIC" -> BrandRose
            "LEGENDARY" -> BrandAmber
            "EPIC" -> BrandViolet
            "RARE" -> BrandCyan
            else -> BrandGreen
        }
        AchievementItemSpec(
            title = "${spec.name} (${spec.days}d)",
            desc = spec.desc,
            progress = effectiveProgress,
            target = spec.days,
            icon = if (spec.days >= 180) Icons.Default.EmojiEvents else Icons.Default.MilitaryTech,
            iconColor = iconColor,
            tier = spec.tier.uppercase(Locale.US),
            isBadge = true,
            category = AchievementCategory.STREAKS,
            medal = spec.medal
        )
    }
    return streakBadges + systemAchievements
}

private val CORE_LEVEL_TITLES = listOf(
    "Novice Focused",          // 1
    "Spark Starter",           // 2
    "Rising Explorer",         // 3
    "Momentum Builder",        // 4
    "Habit Architect",         // 5
    "Focus Apprentice",        // 6
    "Routine Pathfinder",      // 7
    "Productivity Strategist", // 8
    "Consistency Knight",      // 9
    "Discipline Sentinel",     // 10
    "Rhythm Tactician",        // 11
    "Master Motivator",        // 12
    "Grandmaster Legend",      // 13
    "Iron Will Vanguard",      // 14
    "Peak Performer",          // 15
    "Momentum Commander",      // 16
    "Focus Alchemist",         // 17
    "Resilience Warden",       // 18
    "Mastery Virtuoso",        // 19
    "Apex Achiever",           // 20
    "Elite Trailblazer",       // 21
    "Steadfast Champion",      // 22
    "Zenith Tactician",        // 23
    "Vanguard Sovereign",      // 24
    "Legendary Sovereign",     // 25
    "Mythic Pathfinder",       // 26
    "Titan of Focus",          // 27
    "Unbroken Paragon",        // 28
    "Radiant Ascendant",       // 29
    "Supreme Luminary",        // 30
    "Starlight Voyager",       // 31
    "Obsidian Guardian",       // 32
    "Phoenix Strategist",      // 33
    "Celestial Architect",     // 34
    "Crown Conqueror",         // 35
    "Astral Maestro",          // 36
    "Vortex Visionary",        // 37
    "Solar Sentinel",          // 38
    "Aurora Commander",        // 39
    "Eternal Grandmaster",     // 40
    "Nebula Navigator",        // 41
    "Quantum Disciplinarian",  // 42
    "Imperial Vanguard",       // 43
    "Prism Sage",              // 44
    "Apex Immortal",           // 45
    "Eclipse Overlord",        // 46
    "Infinity Seeker",         // 47
    "Transcendent Oracle",     // 48
    "Sovereign of Time",       // 49
    "Mythic Emperor"           // 50
)

private val PRESTIGE_PREFIXES = listOf(
    "Ascended",
    "Celestial",
    "Astral",
    "Radiant",
    "Sovereign",
    "Eternal",
    "Mythic",
    "Cosmic",
    "Immortal",
    "Transcendent"
)

private val PRESTIGE_ARCHETYPES = listOf(
    "Vanguard",
    "Architect",
    "Strategist",
    "Champion",
    "Sentinel",
    "Luminary",
    "Paragon",
    "Conqueror",
    "Maestro",
    "Overlord"
)

private fun toRomanNumeral(number: Int): String {
    if (number <= 0) return ""
    val numerals = listOf(
        1000 to "M", 900 to "CM", 500 to "D", 400 to "CD",
        100 to "C", 90 to "XC", 50 to "L", 40 to "XL",
        10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I"
    )
    var remaining = number
    val sb = StringBuilder()
    for ((value, symbol) in numerals) {
        while (remaining >= value) {
            sb.append(symbol)
            remaining -= value
        }
    }
    return sb.toString()
}

/**
 * Returns a unique, continuously evolving rank title for every level from Level 1 to infinity.
 * Levels 1–50 use dedicated handcrafted titles; Level 51+ progress infinitely through
 * Prestige prefixes, archetypes, and Roman numeral tiers so the title never freezes.
 */
fun getLevelTitle(level: Int): String {
    val safeLevel = level.coerceAtLeast(1)
    if (safeLevel <= CORE_LEVEL_TITLES.size) {
        return CORE_LEVEL_TITLES[safeLevel - 1]
    }
    val prestigeIndex = safeLevel - CORE_LEVEL_TITLES.size - 1
    val archetypeCount = PRESTIGE_ARCHETYPES.size
    val prefixCount = PRESTIGE_PREFIXES.size
    val cycleSize = archetypeCount * prefixCount // 100 distinct titles per Prestige tier

    val archetype = PRESTIGE_ARCHETYPES[prestigeIndex % archetypeCount]
    val prefix = PRESTIGE_PREFIXES[(prestigeIndex / archetypeCount) % prefixCount]
    val tierNumber = (prestigeIndex / cycleSize) + 1
    return "$prefix $archetype ${toRomanNumeral(tierNumber)}"
}
