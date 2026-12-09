package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

private enum class HelpCategory(val label: String) {
    ALL("All"),
    GETTING_STARTED("Getting Started"),
    PRODUCTIVITY("Productivity"),
    WEALTH("Wealth & Markets"),
    WELLNESS("Wellness & Faith"),
    PERSONALIZE("Personalize")
}

private data class GuideSection(
    val heading: String,
    val bullets: List<String>
)

private data class ChapterSpec(
    val id: String,
    val number: Int,
    val title: String,
    val subtitle: String,
    val category: HelpCategory,
    val icon: ImageVector,
    val color: Color,
    val overview: String,
    val sections: List<GuideSection>,
    val proTip: String
)

private val HELP_CHAPTERS = listOf(
    ChapterSpec(
        id = "bento_dashboard",
        number = 1,
        title = "Bento Dashboard Command Center",
        subtitle = "Interactive bento cards, Attention Now strip, Quick-Add & inline controls",
        category = HelpCategory.GETTING_STARTED,
        icon = Icons.Default.Dashboard,
        color = BrandViolet,
        overview = "Your Dashboard brings every part of TrackWise together into one clean, interactive bento grid—so you can inspect your day and take action without bouncing between screens.",
        sections = listOf(
            GuideSection(
                heading = "Hero Readiness & Attention Now",
                bullets = listOf(
                    "The Hero Card combines your greeting, Gregorian & Urdu (Hijri) date, XP level bar, and daily completion progress in one place.",
                    "The Attention Now strip automatically highlights urgent items: overdue tasks, due medicine doses, and stock alerts.",
                    "The slim Badges banner celebrates unlocked streaks and opens your full Achievements showcase in one tap."
                )
            ),
            GuideSection(
                heading = "Interactive Cards & Inline Controls",
                bullets = listOf(
                    "Check off today's Tasks, Daily Habits (with live streak counters), and Medicine doses right inside the Dashboard.",
                    "Tap +1 on the Health Pulse card to log a glass of water, or tap the Focus & Tasbih card to increment Zikar directly.",
                    "Switch timeframes inline (Today, 7D, Month) on the compact Money & Markets tile to compare cash flow and Stock P&L.",
                    "Keep Pinned Notes and upcoming 30-day Occasions countdowns visible at a glance."
                )
            ),
            GuideSection(
                heading = "Customize What You See",
                bullets = listOf(
                    "Tap the Tune / Customize icon on the Dashboard to show or hide individual bento cards.",
                    "Use the top Quick-Add bar for instant 1-tap creation of Tasks, Expenses, Habits, or Notes."
                )
            )
        ),
        proTip = "Hide cards you rarely use from the Dashboard customizer to keep your daily command center focused and lightning fast."
    ),
    ChapterSpec(
        id = "quick_actions_bottom_bar",
        number = 2,
        title = "Smart '+' Button & Custom Bottom Bar",
        subtitle = "Section-aware quick actions docked cleanly with zero overlap + easy tab pinning",
        category = HelpCategory.GETTING_STARTED,
        icon = Icons.Default.AddCircle,
        color = BrandCyan,
        overview = "TrackWise places the '+' Quick Action button neatly beside your bottom navigation bar (and in the top toolbar on tablets) so it never covers cards, lists, toggles, or buttons on any screen.",
        sections = listOf(
            GuideSection(
                heading = "Contextual '+' Quick Actions Everywhere",
                bullets = listOf(
                    "Every section has its own tailored '+' menu—from logging Buy/Sell trades in Stock Market to adding Birthdays in Occasions, starting Focus/Tasbih timers, or switching Health tabs.",
                    "Inside Notes, '+' adapts automatically depending on whether you are browsing Notebooks or working inside a specific Notebook.",
                    "Tap outside the menu or press Back to dismiss it smoothly."
                )
            ),
            GuideSection(
                heading = "Redesigned Customize Bottom Bar",
                bullets = listOf(
                    "Open More -> tap the Customize button (or choose 'Customize Bottom Bar' from '+' in Settings/Help).",
                    "See a Live Bar Preview showing your 2 to 4 pinned tabs, the More drawer, and the docked '+' button.",
                    "Use the Left/Right arrows in the Pinned Order list to reorder tabs, tap × to unpin, or tap Reset to restore defaults.",
                    "Tap any categorized tile below to pin it instantly—if all 4 slots are full, tapping a new tile cleanly swaps slot #4."
                )
            )
        ),
        proTip = "Pin your 4 most-visited tools (like Dashboard, Tasks, Finance, and Notes) and leave the rest organized one tap away in More."
    ),
    ChapterSpec(
        id = "home_widgets",
        number = 3,
        title = "7 Interactive Home Screen Widgets",
        subtitle = "One-tap checklists, water, meds, Tasbih, finance, stocks, occasions & analytics",
        category = HelpCategory.GETTING_STARTED,
        icon = Icons.Default.Widgets,
        color = BrandIndigo,
        overview = "Add TrackWise widgets directly to your Android home screen to view live metrics and log actions without even opening the app. All 7 widgets automatically sync with your dark/light theme and text size.",
        sections = listOf(
            GuideSection(
                heading = "Available Home Screen Widgets",
                bullets = listOf(
                    "1. Daily Summary (Today Overview): Live tasks, habits, water, mood, Urdu Hijri date, and quick-add shortcuts.",
                    "2. 6-Tab Analytics Hub: Switch between Tasks, Habits, Finance, Health, Focus, and Stocks right on your home screen.",
                    "3. Tasks & Habits Checklist: Check off pending tasks and daily habits with a single tap.",
                    "4. Hydration, Health & Medicine: Log +1 glass of water or mark a scheduled medicine dose taken in one tap.",
                    "5. Money & Stock P&L Snapshot: Monitor monthly income, expenses, savings, and active portfolio P&L.",
                    "6. Upcoming Occasions & Quick Notes: View 30-day countdowns and pinned notes with instant add buttons.",
                    "7. Tasbih Counter & Focus Launcher: Tap to count Zikar directly on the widget or launch your Focus timer."
                )
            ),
            GuideSection(
                heading = "How to Add Widgets",
                bullets = listOf(
                    "Long-press an empty space on your Android home screen and choose Widgets.",
                    "Scroll to TrackWise, pick any of the 7 rounded cards, and drag it onto your home screen.",
                    "Resize freely—every widget reflows cleanly even with large accessibility font sizes."
                )
            )
        ),
        proTip = "Place the Tasks & Habits Checklist and Hydration & Meds widgets on your main screen so routine check-ins take less than a second."
    ),
    ChapterSpec(
        id = "tasks_workspace",
        number = 4,
        title = "Tasks, Subtasks, Folders & Hashtags",
        subtitle = "Priority matrix, reminders, folders, #tags & 10-day Missed Items catch-up",
        category = HelpCategory.PRODUCTIVITY,
        icon = Icons.Default.Assignment,
        color = BrandViolet,
        overview = "Capture everything from quick errands to multi-step projects with priorities, due dates, reminders, and clean organization tools.",
        sections = listOf(
            GuideSection(
                heading = "Priorities, Subtasks & Reminders",
                bullets = listOf(
                    "Assign High, Medium, or Low priority to visually rank urgent work.",
                    "Break larger objectives into individual subtasks with automatic progress tracking.",
                    "Attach exact due dates, reminder notifications, and optional recurrence."
                )
            ),
            GuideSection(
                heading = "Folders, Hashtags (#) & Missed Items",
                bullets = listOf(
                    "Group related tasks and habits inside custom Folders (Work, Personal, Study, etc.).",
                    "Add #hashtags to cross-filter items across different folders from the Hashtags explorer.",
                    "Forgot to check something off yesterday? Open Missed Items to review and catch up on undone tasks and habits from the past 10 days."
                )
            )
        ),
        proTip = "Use the '+' button inside Tasks to jump straight to Folders, Hashtags, or Missed Items without leaving your flow."
    ),
    ChapterSpec(
        id = "habits_and_breaker",
        number = 5,
        title = "Daily Habits, Streaks & Habit Breaker",
        subtitle = "Flexible schedules, milestone badges & urge shield for breaking bad habits",
        category = HelpCategory.PRODUCTIVITY,
        icon = Icons.Default.Repeat,
        color = BrandPink,
        overview = "Build positive routines while actively dismantling unhelpful habits—all backed by real-time streak tracking and gamified milestones.",
        sections = listOf(
            GuideSection(
                heading = "Smart Streaks & Custom Repeats",
                bullets = listOf(
                    "Choose Daily, Weekdays (weekends don't break your streak), or Custom repeat intervals (every N days, weeks, or months).",
                    "Tap any habit card to inspect its full history calendar, compliance percentage, and longest streak.",
                    "Earn milestone badges at 3, 7, 15, and 30+ consecutive days to keep momentum high."
                )
            ),
            GuideSection(
                heading = "Habit Breaker Shield",
                bullets = listOf(
                    "Track habits you want to quit (such as doomscrolling, junk food, or smoking) from presets or custom entries.",
                    "Log clean days, monitor urges, and see estimated money, time, and wellbeing saved.",
                    "Feeling a strong urge? Tap '+' inside Habit Breaker to launch a Focus Shield session immediately."
                )
            )
        ),
        proTip = "Start with 2–3 keystone habits first. Once they reach a 15-day streak, add new routines gradually."
    ),
    ChapterSpec(
        id = "focus_alarms_tasbih",
        number = 6,
        title = "Focus Timer, Alarms & Tasbih / Zikar",
        subtitle = "Deep-work Pomodoro blocks, alarms, stopwatch & daily Zikar counter",
        category = HelpCategory.WELLNESS,
        icon = Icons.Default.Timer,
        color = BrandIndigo,
        overview = "The Focus suite brings together distraction-free productivity timers, reliable alarms, a lap stopwatch, and a peaceful digital Tasbih counter.",
        sections = listOf(
            GuideSection(
                heading = "Deep Focus Timer",
                bullets = listOf(
                    "Run classic 25-minute Pomodoro sessions or set custom deep-work durations.",
                    "Completed focus minutes are automatically saved to your Dashboard and Analytics."
                )
            ),
            GuideSection(
                heading = "Alarms & Stopwatch",
                bullets = listOf(
                    "Schedule repeating wake-up or routine alarms with clear on/off toggles.",
                    "Use the precision stopwatch with lap splits for workouts, reading, or timed drills."
                )
            ),
            GuideSection(
                heading = "Tasbih & Zikar Counter",
                bullets = listOf(
                    "Select built-in Zikar phrases or create your own with custom daily targets (such as 33, 99, or 100).",
                    "Tap anywhere on the counter—or directly from the Dashboard card or Tasbih Home Widget—to log taps with daily reset tracking."
                )
            )
        ),
        proTip = "Use the '+' button inside Focus to switch instantly between Focus Timer, Alarms, and Tasbih or capture a task for your session."
    ),
    ChapterSpec(
        id = "finance_ledger",
        number = 7,
        title = "Finance Ledger, Budgets & Reports",
        subtitle = "Expenses, income, savings, accounts, Finance Calendar & spending trends",
        category = HelpCategory.WEALTH,
        icon = Icons.Default.AccountBalanceWallet,
        color = BrandOrange,
        overview = "Stay on top of every rupee or dollar with a clean cash-flow ledger, multi-account balances, monthly budgets, and visual spending breakdowns.",
        sections = listOf(
            GuideSection(
                heading = "Fast Transaction Logging",
                bullets = listOf(
                    "Tap '+' in Finance to jump directly to Log Expense, Log Income, or Log Savings Transfer.",
                    "Organize transactions by category, payment account/card, date, and optional notes.",
                    "Track your monthly budget limits with clear visual progress bars."
                )
            ),
            GuideSection(
                heading = "Reports, Calendar & Search",
                bullets = listOf(
                    "Open Spending Reports to analyze top categories, savings rates, and cash-flow comparisons.",
                    "Switch to Finance Calendar to inspect exact daily inflows and outflows on any date.",
                    "Use Transaction Search to locate specific bills, merchants, or notes in seconds."
                )
            )
        ),
        proTip = "Set your preferred currency symbol in Settings so Finance, Net Worth, Stock Market, and Home Widgets all format consistently."
    ),
    ChapterSpec(
        id = "stock_market",
        number = 8,
        title = "Stock Market Portfolio & T+1 Tracker",
        subtitle = "Buy/Sell execution logs, position size calculator, brokerage & net P&L",
        category = HelpCategory.WEALTH,
        icon = Icons.Default.ShowChart,
        color = BrandGreen,
        overview = "Track equity holdings, plan trades responsibly, and keep exact Profit & Loss records—including automatic T+1/T+2 delivery settlement awareness.",
        sections = listOf(
            GuideSection(
                heading = "5 Dedicated Market Tabs",
                bullets = listOf(
                    "Overview: Live portfolio summary showing invested value, realized P&L, win rate, and open positions.",
                    "Calculator: Estimate optimal share quantity, brokerage impact, target profit, and stop-loss before entering a trade.",
                    "Buy & Sell Orders: Record entries and exits with share price, quantity, brokerage, and trade notes.",
                    "Trade Logs: Full chronological audit trail of executed orders and net P&L."
                )
            ),
            GuideSection(
                heading = "Settlement & Quick Access",
                bullets = listOf(
                    "TrackWise tracks settlement dates so you always know which holdings are eligible for delivery exits.",
                    "Tap '+' anywhere inside Stock Market to jump straight to Log Buy, Log Sell, Calculator, or Trade Logs."
                )
            )
        ),
        proTip = "Add the Money & Stock P&L Home Widget to monitor realized gains alongside monthly cash flow at a glance."
    ),
    ChapterSpec(
        id = "net_worth_wishlist_grocery",
        number = 9,
        title = "Net Worth, Wishlist & Grocery List",
        subtitle = "Assets, liabilities, loans/EMIs, intentional shopping & household groceries",
        category = HelpCategory.WEALTH,
        icon = Icons.Default.AccountBalance,
        color = BrandPink,
        overview = "Complement your daily budget with big-picture wealth tracking and mindful shopping lists.",
        sections = listOf(
            GuideSection(
                heading = "Net Worth Ledger",
                bullets = listOf(
                    "Record Assets (bank balances, investments, gold, property), Liabilities (credit cards, payables), and Loans/EMIs.",
                    "View your calculated Net Worth (`Total Assets - Total Liabilities & Loans`) updated automatically."
                )
            ),
            GuideSection(
                heading = "Intentional Wishlist & Smart Grocery List",
                bullets = listOf(
                    "Wishlist: Save items you plan to buy with target prices, priority tags, and links to curb impulse spending.",
                    "Grocery List: Organize household items by category with quantities, check off items in-store, and log your grocery bill to Finance via '+'."
                )
            )
        ),
        proTip = "Use the '+' button on Wishlist or Grocery List to add an item immediately or log your completed purchase straight into Finance."
    ),
    ChapterSpec(
        id = "health_wellness",
        number = 10,
        title = "Health, Hydration, Medicines & Sleep",
        subtitle = "Daily water ring, medicine reminders, sleep logs, BMI & optional cycle tracker",
        category = HelpCategory.WELLNESS,
        icon = Icons.Default.Favorite,
        color = BrandRose,
        overview = "Monitor the daily habits that fuel your energy—hydration, medication adherence, sleep quality, body metrics, and mood.",
        sections = listOf(
            GuideSection(
                heading = "Hydration & Medicine Doses",
                bullets = listOf(
                    "Customize your daily water glass goal and log glasses from Health, Dashboard, the '+' menu, or the Home Widget.",
                    "Schedule recurring Medicines with dosage notes and time-of-day alerts; mark doses taken in one tap."
                )
            ),
            GuideSection(
                heading = "Sleep, Weight & Women's Wellness",
                bullets = listOf(
                    "Log nightly sleep hours and energy levels—completing an 'Early to rise' habit even prompts quick sleep logging.",
                    "Track weight trends, height, and automatic BMI calculations over time.",
                    "When Female is selected in Profile, an optional Cycle tracker tab appears automatically inside Health."
                )
            )
        ),
        proTip = "Tap '+' inside Health to instantly log +1 glass of water or jump straight to any Health sub-tab."
    ),
    ChapterSpec(
        id = "notes_occasions",
        number = 11,
        title = "Notes Studio & Occasions Countdowns",
        subtitle = "Custom cover notebooks, templates, checklists, birthdays & milestones",
        category = HelpCategory.PRODUCTIVITY,
        icon = Icons.Default.Book,
        color = BrandAmber,
        overview = "Organize long-form ideas, meeting notes, and daily journals alongside important family dates and milestone countdowns.",
        sections = listOf(
            GuideSection(
                heading = "Notebooks, Templates & Pinning",
                bullets = listOf(
                    "Group notes inside Notebooks with custom cover presets, colors, or your own photo covers.",
                    "Start faster with built-in templates (Daily Journal, Meeting Notes, Checklist, Study Sheet) from the '+' menu.",
                    "Pin important notes so they stay at the top and surface on your Dashboard and Occasions & Notes Home Widget.",
                    "Switch effortlessly between Grid View and List View, or search across all notebooks."
                )
            ),
            GuideSection(
                heading = "Occasions & Countdowns",
                bullets = listOf(
                    "Track Birthdays, Marriage Anniversaries, Memorials, Holidays, and custom Countdown events.",
                    "When a Countdown finishes, TrackWise offers to convert it into Count-Up mode so you can track time elapsed since your milestone."
                )
            )
        ),
        proTip = "Pin your weekly priorities or travel checklist note so it appears right on your Dashboard and Home Screen Widget."
    ),
    ChapterSpec(
        id = "calendar_seerah_faith",
        number = 12,
        title = "Multi-Faith Calendar, Seerah & 99 Names",
        subtitle = "Gregorian, Subcontinent Urdu (Hijri) dates, Hindu Tithi & Prophetic history",
        category = HelpCategory.WELLNESS,
        icon = Icons.Default.CalendarMonth,
        color = BrandGreen,
        overview = "See your tasks, occasions, and spiritual calendar together—complete with Subcontinent Urdu (Hijri) dates, Hindu Tithi overlays, and Seerah study.",
        sections = listOf(
            GuideSection(
                heading = "Unified Multi-Faith Calendar",
                bullets = listOf(
                    "Toggle between Standard, Islamic Urdu (Hijri), and Hindu Tithi overlays directly from the Calendar or its '+' quick menu.",
                    "Subcontinent Hijri lunar dates stay aligned across your Dashboard header, Calendar grid, Workspace, and Home Widgets.",
                    "Tap any date to inspect scheduled tasks, habits, and occasions for that day."
                )
            ),
            GuideSection(
                heading = "Seerah Explorer & 99 Names of Allah",
                bullets = listOf(
                    "Explore key Prophetic milestones organized by Hijri month inside the Seerah timeline.",
                    "Reflect on the 99 Names of Allah with meanings and save personal study reflections straight to Notes via '+'."
                )
            )
        ),
        proTip = "When reading Seerah, tap '+' to switch directly to the Islamic Urdu Calendar, open Tasbih & Zikar, or start a study note."
    ),
    ChapterSpec(
        id = "adaptive_text_themes",
        number = 13,
        title = "Adaptive Text Size, Themes & Wallpapers",
        subtitle = "5 in-app Text Size presets, auto-reflow layouts, dark mode & custom backgrounds",
        category = HelpCategory.PERSONALIZE,
        icon = Icons.Default.FormatSize,
        color = BrandCyan,
        overview = "Personalize TrackWise to match your eyes and style without ever breaking a single screen or home widget.",
        sections = listOf(
            GuideSection(
                heading = "Adaptive Text Size & Accessibility",
                bullets = listOf(
                    "Open Settings -> Appearance -> Text Size to pick from 5 presets (Small, Normal, Large, Extra Large, Huge) with a live preview card.",
                    "Works seamlessly alongside Android's system Font Size setting.",
                    "At larger text sizes, side-by-side bento cards automatically stack into a clean single column, big numbers auto-fit without clipping, and dense tab/chip bars scroll smoothly."
                )
            ),
            GuideSection(
                heading = "Themes & Custom Wallpapers",
                bullets = listOf(
                    "Switch between System, Light, and Dark modes plus curated accent color palettes.",
                    "Apply subtle built-in gradients or choose a personal wallpaper from your photo picker with readability contrast controls."
                )
            )
        ),
        proTip = "Even at Extra Large or Huge text sizes, TrackWise keeps navigation bars crisp and prevents buttons or metrics from overflowing."
    ),
    ChapterSpec(
        id = "analytics_social_backup",
        number = 14,
        title = "Analytics, Social XP & Encrypted Backup",
        subtitle = "Cross-domain charts, level milestones, Archive Vault & full JSON restore",
        category = HelpCategory.PERSONALIZE,
        icon = Icons.Default.BarChart,
        color = BrandViolet,
        overview = "Measure long-term progress across every pillar of your life while keeping complete ownership of your data.",
        sections = listOf(
            GuideSection(
                heading = "Analytics Center & Gamified XP",
                bullets = listOf(
                    "Inspect completion velocity, habit consistency, cash-flow trends, wellness averages, and Habit Breaker savings in Analytics.",
                    "Earn XP from tasks, habits, and milestones to level up and celebrate achievements in Friends & Social.",
                    "Review completed history and retired habits anytime inside the Archive Vault."
                )
            ),
            GuideSection(
                heading = "Backup, Export & Restore",
                bullets = listOf(
                    "All records are stored locally on your device for speed and privacy.",
                    "Export a complete `.json` backup from Settings -> Data & Backup anytime before switching phones.",
                    "Restore cleanly by picking a `.json` file or pasting backup JSON—TrackWise previews the records before importing."
                )
            )
        ),
        proTip = "Create a monthly JSON backup from Settings so years of habits, notes, finance logs, and stock trades stay safely archived."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(
    onBack: () -> Unit,
    userEmail: String? = null,
    modifier: Modifier = Modifier
) {
    var selectedChapterId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(HelpCategory.ALL) }

    val selectedChapter = remember(selectedChapterId) {
        HELP_CHAPTERS.find { it.id == selectedChapterId }
    }

    val filteredChapters = remember(searchQuery, selectedCategory) {
        val query = searchQuery.trim().lowercase()
        HELP_CHAPTERS.filter { chapter ->
            val categoryMatch = selectedCategory == HelpCategory.ALL || chapter.category == selectedCategory
            if (!categoryMatch) return@filter false
            if (query.isEmpty()) return@filter true
            chapter.title.lowercase().contains(query) ||
                chapter.subtitle.lowercase().contains(query) ||
                chapter.overview.lowercase().contains(query) ||
                chapter.proTip.lowercase().contains(query) ||
                chapter.sections.any { sec ->
                    sec.heading.lowercase().contains(query) ||
                        sec.bullets.any { it.lowercase().contains(query) }
                }
        }
    }

    BackHandler(enabled = selectedChapter != null) {
        selectedChapterId = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = {
                    if (selectedChapter != null) {
                        selectedChapterId = null
                    } else {
                        onBack()
                    }
                },
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .testTag("help_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (selectedChapter != null) "Back to Guidebook Index" else "Go Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (selectedChapter != null) {
                        "CHAPTER ${selectedChapter.number} OF ${HELP_CHAPTERS.size}"
                    } else {
                        "USER GUIDEBOOK"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = selectedChapter?.color ?: BrandViolet,
                    letterSpacing = 1.2.sp
                )
                AutoFitText(
                    text = selectedChapter?.title ?: "How TrackWise Works",
                    maxFontSize = 20.sp,
                    minFontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        if (selectedChapter == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                // Hero Guidebook Banner
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        BrandViolet.copy(alpha = 0.16f),
                                        BrandCyan.copy(alpha = 0.12f)
                                    )
                                ),
                                shape = RoundedCornerShape(22.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = BrandViolet.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(22.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Brush.linearGradient(listOf(BrandViolet, BrandCyan))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "TrackWise Guidebook",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "TrackWise Guidebook • v3.0",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${HELP_CHAPTERS.size} up-to-date chapters covering Bento Dashboard, 7 Home Widgets, Stocks, Tasbih & Accessibility",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 16.sp
                                    )
                                }
                            }

                            if (!userEmail.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VerifiedUser,
                                            contentDescription = null,
                                            tint = BrandGreen,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Signed in as $userEmail",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Search Bar
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Search features (widgets, stocks, tasbih, bottom bar...)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search guidebook",
                                tint = BrandViolet
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear search"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BrandViolet,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("help_search_input")
                    )
                }

                // Category Filter Chips
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(HelpCategory.entries) { category ->
                            val isSelected = selectedCategory == category
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategory = category },
                                label = {
                                    Text(
                                        text = category.label,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandViolet.copy(alpha = 0.18f),
                                    selectedLabelColor = BrandViolet
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                                    selectedBorderColor = BrandViolet.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier.testTag("help_category_${category.name.lowercase()}")
                            )
                        }
                    }
                }

                // Empty Search State
                if (filteredChapters.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SearchOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "No matching chapters found",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(
                                    onClick = {
                                        searchQuery = ""
                                        selectedCategory = HelpCategory.ALL
                                    }
                                ) {
                                    Text("Show All Chapters", color = BrandViolet, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    items(filteredChapters, key = { it.id }) { chapter ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)
                            ),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, chapter.color.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedChapterId = chapter.id }
                                .testTag("help_chapter_${chapter.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(chapter.color.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = chapter.icon,
                                        contentDescription = chapter.title,
                                        tint = chapter.color,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = chapter.color.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "#${chapter.number}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = chapter.color,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                        Text(
                                            text = chapter.category.label,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = chapter.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = chapter.subtitle,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 16.sp
                                    )
                                }

                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Open chapter",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Chapter Detail Reader View
            val currentIndex = HELP_CHAPTERS.indexOfFirst { it.id == selectedChapter.id }
            val previousChapter = if (currentIndex > 0) HELP_CHAPTERS[currentIndex - 1] else null
            val nextChapter = if (currentIndex in 0 until HELP_CHAPTERS.lastIndex) HELP_CHAPTERS[currentIndex + 1] else null

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                // Overview Hero Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = selectedChapter.color.copy(alpha = 0.10f)
                        ),
                        border = BorderStroke(1.dp, selectedChapter.color.copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(selectedChapter.color.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = selectedChapter.icon,
                                        contentDescription = selectedChapter.title,
                                        tint = selectedChapter.color,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedChapter.category.label.uppercase(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = selectedChapter.color,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        text = selectedChapter.subtitle,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                            Text(
                                text = selectedChapter.overview,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Structured Sections
                items(selectedChapter.sections) { section ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = section.heading,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = selectedChapter.color
                            )
                            section.bullets.forEach { bullet ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 7.dp)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(selectedChapter.color)
                                    )
                                    Text(
                                        text = bullet,
                                        fontSize = 13.5.sp,
                                        lineHeight = 20.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Pro Tip Callout
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = BrandAmber.copy(alpha = 0.12f)
                        ),
                        border = BorderStroke(1.dp, BrandAmber.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = "Pro Tip",
                                tint = BrandAmber,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(20.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "PRO TIP",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = BrandAmber,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = selectedChapter.proTip,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Previous / Next Chapter Navigation
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (previousChapter != null) {
                            OutlinedButton(
                                onClick = { selectedChapterId = previousChapter.id },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("help_prev_chapter")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Prev",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                        if (nextChapter != null) {
                            Button(
                                onClick = { selectedChapterId = nextChapter.id },
                                colors = ButtonDefaults.buttonColors(containerColor = selectedChapter.color),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("help_next_chapter")
                            ) {
                                Text(
                                    text = "Next Chapter",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            Button(
                                onClick = { selectedChapterId = null },
                                colors = ButtonDefaults.buttonColors(containerColor = BrandViolet),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("help_all_chapters")
                            ) {
                                Text("Back to Index", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
