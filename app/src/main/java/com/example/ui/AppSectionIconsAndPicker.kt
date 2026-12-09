package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Single source of truth for unique section iconography across TrackWise.
 * Zero duplicate icons across navigation tabs, drawer links, dashboard cards,
 * health sub-tabs, and speed-dial actions.
 */
object AppSectionIcons {
    val Dashboard: ImageVector get() = AppCustomGlyphs.DashboardBento
    val Notes: ImageVector get() = AppCustomGlyphs.NotesFountain
    val Tasks: ImageVector get() = AppCustomGlyphs.TasksCheckBox
    val Habits: ImageVector get() = AppCustomGlyphs.HabitsStreak
    val Countdown: ImageVector get() = AppCustomGlyphs.CountdownHourglass
    val HabitBreaker: ImageVector get() = AppCustomGlyphs.HabitBreakerChain
    val Finance: ImageVector get() = AppCustomGlyphs.FinanceBanknote
    val NetWorth: ImageVector get() = AppCustomGlyphs.NetWorthVault
    val Wishlist: ImageVector get() = AppCustomGlyphs.WishlistGift
    val Focus: ImageVector get() = AppCustomGlyphs.FocusTarget
    val Grocery: ImageVector get() = AppCustomGlyphs.GroceryBasket
    val Health: ImageVector get() = AppCustomGlyphs.HealthPulseHeart
    val Calendar: ImageVector get() = AppCustomGlyphs.CalendarGrid
    val Social: ImageVector get() = AppCustomGlyphs.SocialTrophy
    val StockMarket: ImageVector get() = AppCustomGlyphs.StockCandlesticks
    val MissedItems: ImageVector get() = AppCustomGlyphs.MissedClockAlert
    val Analytics: ImageVector get() = AppCustomGlyphs.AnalyticsPulseBars
    val Archive: ImageVector get() = AppCustomGlyphs.ArchiveSealed
    val Folders: ImageVector get() = AppCustomGlyphs.FoldersStack
    val Settings: ImageVector get() = AppCustomGlyphs.SettingsSliders
    val Tasbih: ImageVector get() = AppCustomGlyphs.TasbihBeads
    val Seerah: ImageVector get() = AppCustomGlyphs.SeerahManuscript
    val Alarms: ImageVector get() = AppCustomGlyphs.AlarmTwinBell
    val Hydration: ImageVector get() = AppCustomGlyphs.HydrationDroplet
    val Medicine: ImageVector get() = AppCustomGlyphs.MedicineCapsule
    val Cycle: ImageVector get() = AppCustomGlyphs.CycleBlossom
    val MoreTools: ImageVector get() = Icons.Rounded.Widgets

    // Unique Health Sub-Tab icons
    val HealthOverview: ImageVector get() = AppCustomGlyphs.HealthPulseHeart
    val HealthVitals: ImageVector get() = Icons.Rounded.MonitorHeart
    val HealthExercise: ImageVector get() = Icons.Rounded.DirectionsRun
    val HealthSleep: ImageVector get() = Icons.Rounded.NightsStay
    val HealthMedicine: ImageVector get() = AppCustomGlyphs.MedicineCapsule
    val HealthSymptoms: ImageVector get() = Icons.Rounded.Healing
    val HealthTrends: ImageVector get() = Icons.Rounded.Timeline
    val HealthCycle: ImageVector get() = AppCustomGlyphs.CycleBlossom
    val HealthWeight: ImageVector get() = Icons.Rounded.MonitorWeight
}

/**
 * Reusable modern rounded tinted squircle badge housing a unique section icon.
 */
@Composable
fun SectionIconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = (size.value * 0.54f).dp,
    cornerRadius: Dp = (size.value * 0.30f).dp,
    isActive: Boolean = false,
    contentDescription: String? = null
) {
    val bgColor by animateColorAsState(
        targetValue = if (isActive) tint.copy(alpha = 0.22f) else tint.copy(alpha = 0.13f),
        label = "badge_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) tint.copy(alpha = 0.55f) else tint.copy(alpha = 0.20f),
        label = "badge_border"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgColor)
            .border(if (isActive) 1.3.dp else 0.8.dp, borderColor, RoundedCornerShape(cornerRadius))
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

enum class IconPickerDomain(val title: String) {
    HABITS("Habits"),
    HABIT_BREAKER("Habit Breaker"),
    OCCASIONS("Occasions & Countdowns"),
    FINANCE("Finance Categories"),
    GENERAL("General")
}

data class CuratedVectorIcon(
    val key: String,
    val label: String,
    val category: String,
    val vector: ImageVector,
    val keywords: String = ""
)

/**
 * Curated, domain-specific modern rounded vector icon library.
 * Keys use "vec:<name>" for newly selected items; legacy keys & emojis are seamlessly supported.
 */
object CuratedIconCatalog {

    val habitIcons: List<CuratedVectorIcon> = listOf(
        // Fitness & Movement
        CuratedVectorIcon("vec:habit_run", "Run", "Fitness", Icons.Rounded.DirectionsRun, "jog cardio sprint exercise"),
        CuratedVectorIcon("vec:habit_gym", "Workout", "Fitness", Icons.Rounded.FitnessCenter, "weights strength lift gym"),
        CuratedVectorIcon("vec:habit_walk", "Walk", "Fitness", Icons.Rounded.DirectionsWalk, "steps stroll outdoor"),
        CuratedVectorIcon("vec:habit_bike", "Cycle", "Fitness", Icons.Rounded.DirectionsBike, "bike cycling ride"),
        CuratedVectorIcon("vec:habit_swim", "Swim", "Fitness", Icons.Rounded.Pool, "pool water lap"),
        CuratedVectorIcon("vec:habit_yoga", "Stretch", "Fitness", Icons.Rounded.SelfImprovement, "yoga meditate breathe calm"),
        // Mindfulness & Faith
        CuratedVectorIcon("vec:habit_prayer", "Prayer", "Faith", AppCustomGlyphs.TasbihBeads, "tasbih zikar salah dua faith"),
        CuratedVectorIcon("vec:habit_seerah", "Study Deen", "Faith", AppCustomGlyphs.SeerahManuscript, "quran quranic reading book"),
        CuratedVectorIcon("vec:habit_gratitude", "Gratitude", "Faith", Icons.Rounded.VolunteerActivism, "charity kind thankfulness"),
        CuratedVectorIcon("vec:habit_journal", "Journal", "Mindful", Icons.Rounded.EditNote, "write diary reflect notes"),
        CuratedVectorIcon("vec:habit_breath", "Breathe", "Mindful", Icons.Rounded.Air, "calm mindfulness lungs"),
        CuratedVectorIcon("vec:habit_sun", "Early Rise", "Mindful", Icons.Rounded.WbSunny, "morning sunrise wake"),
        // Nutrition & Wellness
        CuratedVectorIcon("vec:habit_water", "Hydrate", "Wellness", AppCustomGlyphs.HydrationDroplet, "water drink glass"),
        CuratedVectorIcon("vec:habit_sleep", "Sleep", "Wellness", Icons.Rounded.NightsStay, "bedtime rest night"),
        CuratedVectorIcon("vec:habit_healthy_food", "Clean Eat", "Wellness", Icons.Rounded.Eco, "salad vegan greens diet"),
        CuratedVectorIcon("vec:habit_vitamins", "Vitamins", "Wellness", AppCustomGlyphs.MedicineCapsule, "pills supplements health"),
        CuratedVectorIcon("vec:habit_heart", "Cardio", "Wellness", AppCustomGlyphs.HealthPulseHeart, "vitals pulse health"),
        CuratedVectorIcon("vec:habit_skincare", "Self-Care", "Wellness", Icons.Rounded.Spa, "skincare relax grooming"),
        // Learning & Career
        CuratedVectorIcon("vec:habit_read", "Read", "Growth", Icons.Rounded.MenuBook, "books study literature"),
        CuratedVectorIcon("vec:habit_code", "Code", "Growth", Icons.Rounded.Code, "programming dev build"),
        CuratedVectorIcon("vec:habit_language", "Language", "Growth", Icons.Rounded.Translate, "vocab speak learn"),
        CuratedVectorIcon("vec:habit_music", "Practice", "Growth", Icons.Rounded.MusicNote, "instrument audio"),
        CuratedVectorIcon("vec:habit_art", "Create", "Growth", Icons.Rounded.Brush, "paint draw design sketch"),
        CuratedVectorIcon("vec:habit_study", "Study", "Growth", Icons.Rounded.School, "course exam degree"),
        // Productivity & Money
        CuratedVectorIcon("vec:habit_focus", "Deep Work", "Focus", AppCustomGlyphs.FocusTarget, "pomodoro concentrate"),
        CuratedVectorIcon("vec:habit_plan", "Plan Day", "Focus", AppCustomGlyphs.TasksCheckBox, "checklist organize"),
        CuratedVectorIcon("vec:habit_save", "Save Money", "Focus", Icons.Rounded.Savings, "budget finance wealth"),
        CuratedVectorIcon("vec:habit_clean", "Tidy Up", "Focus", Icons.Rounded.CleaningServices, "clean room desk"),
        CuratedVectorIcon("vec:habit_inbox", "Zero Inbox", "Focus", Icons.Rounded.MarkEmailRead, "email messages"),
        CuratedVectorIcon("vec:habit_streak", "Streak", "Focus", AppCustomGlyphs.HabitsStreak, "fire flame daily")
    )

    val habitBreakerIcons: List<CuratedVectorIcon> = listOf(
        // Digital Detox
        CuratedVectorIcon("vec:break_phone", "No Phone", "Digital", Icons.Rounded.PhonelinkOff, "screen scroll doomscroll"),
        CuratedVectorIcon("vec:break_social", "Social Detox", "Digital", Icons.Rounded.DoNotDisturbOn, "instagram tiktok media"),
        CuratedVectorIcon("vec:break_gaming", "Less Gaming", "Digital", Icons.Rounded.VideogameAssetOff, "games console"),
        CuratedVectorIcon("vec:break_tv", "No Binge", "Digital", Icons.Rounded.TvOff, "netflix youtube screen"),
        CuratedVectorIcon("vec:break_notif", "Mute Noise", "Digital", Icons.Rounded.NotificationsOff, "distraction alerts"),
        // Cravings & Health
        CuratedVectorIcon("vec:break_smoke", "Smoke Free", "Cravings", Icons.Rounded.SmokeFree, "cigarette vape nicotine"),
        CuratedVectorIcon("vec:break_junk", "No Junk", "Cravings", Icons.Rounded.NoFood, "fast food snacks binge"),
        CuratedVectorIcon("vec:break_sugar", "No Sugar", "Cravings", Icons.Rounded.NoDrinks, "soda sweets dessert"),
        CuratedVectorIcon("vec:break_caffeine", "Less Coffee", "Cravings", Icons.Rounded.LocalCafe, "caffeine energy drink"),
        CuratedVectorIcon("vec:break_alcohol", "Sober", "Cravings", Icons.Rounded.Liquor, "alcohol drink bar"),
        // Time & Discipline
        CuratedVectorIcon("vec:break_procrast", "No Delay", "Time", Icons.Rounded.HourglassDisabled, "procrastination lazy"),
        CuratedVectorIcon("vec:break_snooze", "No Snooze", "Time", Icons.Rounded.AlarmOff, "oversleep alarm late"),
        CuratedVectorIcon("vec:break_late_night", "No Late Stay", "Time", Icons.Rounded.BedtimeOff, "insomnia sleep late"),
        CuratedVectorIcon("vec:break_chain", "Break Chain", "Time", AppCustomGlyphs.HabitBreakerChain, "quit addiction free"),
        // Spending & Mind
        CuratedVectorIcon("vec:break_spend", "No Impulse", "Spending", Icons.Rounded.MoneyOff, "shopping buy overspend"),
        CuratedVectorIcon("vec:break_card", "Freeze Card", "Spending", Icons.Rounded.CreditCardOff, "debt shopping cart"),
        CuratedVectorIcon("vec:break_anger", "Stay Calm", "Mind", Icons.Rounded.SentimentDissatisfied, "anger stress argument"),
        CuratedVectorIcon("vec:break_gossip", "Kind Speech", "Mind", Icons.Rounded.VoiceOverOff, "gossip lying argue"),
        CuratedVectorIcon("vec:break_overthink", "Clear Mind", "Mind", Icons.Rounded.Psychology, "overthinking anxiety compare"),
        CuratedVectorIcon("vec:break_toxic", "Boundaries", "Mind", Icons.Rounded.PersonOff, "toxic people avoid"),
        CuratedVectorIcon("vec:break_shield", "Guardrails", "Mind", Icons.Rounded.GppGood, "shield protect trigger"),
        CuratedVectorIcon("vec:break_event", "Skip Risk", "Mind", Icons.Rounded.EventBusy, "avoid event place"),
        CuratedVectorIcon("vec:break_place", "Avoid Spot", "Mind", Icons.Rounded.WrongLocation, "place trigger location"),
        CuratedVectorIcon("vec:break_spark", "Trigger", "Mind", Icons.Rounded.Bolt, "urge impulse craving")
    )

    val occasionIcons: List<CuratedVectorIcon> = listOf(
        // Celebrations
        CuratedVectorIcon("vec:occ_birthday", "Birthday", "Celebration", Icons.Rounded.Cake, "cake bday party"),
        CuratedVectorIcon("vec:occ_party", "Celebration", "Celebration", Icons.Rounded.Celebration, "confetti event fun"),
        CuratedVectorIcon("vec:occ_gift", "Gift Day", "Celebration", AppCustomGlyphs.WishlistGift, "present surprise"),
        CuratedVectorIcon("vec:occ_star", "Special Day", "Celebration", Icons.Rounded.AutoAwesome, "sparkle highlight"),
        // Relationships
        CuratedVectorIcon("vec:occ_anniversary", "Anniversary", "Love", Icons.Rounded.Favorite, "love wedding couple"),
        CuratedVectorIcon("vec:occ_ring", "Wedding", "Love", Icons.Rounded.Diamond, "engagement nikah ring"),
        CuratedVectorIcon("vec:occ_family", "Family", "Love", Icons.Rounded.Diversity3, "parents reunion"),
        CuratedVectorIcon("vec:occ_baby", "New Arrival", "Love", Icons.Rounded.ChildFriendly, "baby birth kids"),
        // Travel & Adventure
        CuratedVectorIcon("vec:occ_flight", "Flight", "Travel", Icons.Rounded.FlightTakeoff, "trip vacation airport"),
        CuratedVectorIcon("vec:occ_beach", "Vacation", "Travel", Icons.Rounded.BeachAccess, "holiday resort summer"),
        CuratedVectorIcon("vec:occ_mountain", "Adventure", "Travel", Icons.Rounded.Landscape, "hike camp mountain"),
        CuratedVectorIcon("vec:occ_roadtrip", "Road Trip", "Travel", Icons.Rounded.DirectionsCar, "drive journey"),
        // Milestones & Career
        CuratedVectorIcon("vec:occ_grad", "Graduation", "Milestone", Icons.Rounded.School, "exam degree college"),
        CuratedVectorIcon("vec:occ_trophy", "Goal Date", "Milestone", AppCustomGlyphs.SocialTrophy, "achievement win"),
        CuratedVectorIcon("vec:occ_work", "Launch", "Milestone", Icons.Rounded.RocketLaunch, "project job deadline"),
        CuratedVectorIcon("vec:occ_home", "Move In", "Milestone", Icons.Rounded.HomeWork, "house keys closing"),
        CuratedVectorIcon("vec:occ_timer", "Countdown", "Milestone", AppCustomGlyphs.CountdownHourglass, "deadline due"),
        // Faith & Culture
        CuratedVectorIcon("vec:occ_eid", "Eid / Crescent", "Faith", Icons.Rounded.NightsStay, "ramadan hijri islamic"),
        CuratedVectorIcon("vec:occ_mosque", "Sacred Day", "Faith", Icons.Rounded.Mosque, "hajj umrah jummah"),
        CuratedVectorIcon("vec:occ_ticket", "Concert", "Events", Icons.Rounded.ConfirmationNumber, "show match movie"),
        CuratedVectorIcon("vec:occ_dinner", "Dinner", "Events", Icons.Rounded.Restaurant, "feast gathering"),
        CuratedVectorIcon("vec:occ_health", "Checkup", "Events", Icons.Rounded.LocalHospital, "doctor appointment")
    )

    val financeIcons: List<CuratedVectorIcon> = listOf(
        // Spending
        CuratedVectorIcon("vec:fin_food", "Dining", "Daily", Icons.Rounded.Restaurant, "food lunch dinner"),
        CuratedVectorIcon("vec:fin_grocery", "Groceries", "Daily", AppCustomGlyphs.GroceryBasket, "market vegetables"),
        CuratedVectorIcon("vec:fin_coffee", "Snacks", "Daily", Icons.Rounded.Fastfood, "cafe coffee snacks"),
        CuratedVectorIcon("vec:fin_shopping", "Shopping", "Daily", Icons.Rounded.ShoppingBag, "mall retail buy"),
        CuratedVectorIcon("vec:fin_clothing", "Apparel", "Daily", Icons.Rounded.Checkroom, "clothes fashion"),
        CuratedVectorIcon("vec:fin_health", "Medical", "Daily", AppCustomGlyphs.MedicineCapsule, "pharmacy doctor"),
        // Bills & Home
        CuratedVectorIcon("vec:fin_housing", "Housing", "Bills", Icons.Rounded.HomeWork, "rent mortgage"),
        CuratedVectorIcon("vec:fin_utilities", "Utilities", "Bills", Icons.Rounded.ElectricBolt, "electricity water bill"),
        CuratedVectorIcon("vec:fin_phone", "Telecom", "Bills", Icons.Rounded.Smartphone, "internet mobile wifi"),
        CuratedVectorIcon("vec:fin_repairs", "Repairs", "Bills", Icons.Rounded.Handyman, "maintenance tools"),
        CuratedVectorIcon("vec:fin_education", "Education", "Bills", Icons.Rounded.School, "tuition books fees"),
        CuratedVectorIcon("vec:fin_subs", "Subscriptions", "Bills", Icons.Rounded.Subscriptions, "recurring streaming"),
        // Transport & Lifestyle
        CuratedVectorIcon("vec:fin_car", "Auto & Fuel", "Travel", Icons.Rounded.DirectionsCar, "petrol gas vehicle"),
        CuratedVectorIcon("vec:fin_transit", "Transit", "Travel", Icons.Rounded.DirectionsBus, "metro train cab"),
        CuratedVectorIcon("vec:fin_flight", "Travel", "Travel", Icons.Rounded.Flight, "holiday flights"),
        CuratedVectorIcon("vec:fin_fun", "Leisure", "Travel", Icons.Rounded.SportsEsports, "movies games fun"),
        CuratedVectorIcon("vec:fin_gifts", "Gifts", "Travel", AppCustomGlyphs.WishlistGift, "presents charity"),
        CuratedVectorIcon("vec:fin_charity", "Donations", "Travel", Icons.Rounded.VolunteerActivism, "zakat sadaqah"),
        // Income & Wealth
        CuratedVectorIcon("vec:fin_salary", "Salary", "Wealth", Icons.Rounded.Work, "paycheck income"),
        CuratedVectorIcon("vec:fin_bonus", "Bonus", "Wealth", Icons.Rounded.WorkspacePremium, "reward commission"),
        CuratedVectorIcon("vec:fin_stocks", "Stocks", "Wealth", AppCustomGlyphs.StockCandlesticks, "equity trading shares"),
        CuratedVectorIcon("vec:fin_savings", "Savings", "Wealth", Icons.Rounded.Savings, "piggy reserve"),
        CuratedVectorIcon("vec:fin_vault", "Fixed Deposit", "Wealth", AppCustomGlyphs.NetWorthVault, "bank fd rd"),
        CuratedVectorIcon("vec:fin_gold", "Gold / Metal", "Wealth", Icons.Rounded.Diamond, "gold silver bullion"),
        CuratedVectorIcon("vec:fin_crypto", "Crypto", "Wealth", Icons.Rounded.CurrencyBitcoin, "bitcoin digital"),
        CuratedVectorIcon("vec:fin_property", "Real Estate", "Wealth", Icons.Rounded.Apartment, "property land"),
        CuratedVectorIcon("vec:fin_shield", "Insurance", "Wealth", Icons.Rounded.VerifiedUser, "emergency lic protect"),
        CuratedVectorIcon("vec:fin_cash", "Cashflow", "Wealth", AppCustomGlyphs.FinanceBanknote, "cash money wallet")
    )

    private val allByKey: Map<String, ImageVector> by lazy {
        (habitIcons + habitBreakerIcons + occasionIcons + financeIcons).associate { it.key to it.vector }
    }

    fun iconsForDomain(domain: IconPickerDomain): List<CuratedVectorIcon> = when (domain) {
        IconPickerDomain.HABITS -> habitIcons
        IconPickerDomain.HABIT_BREAKER -> habitBreakerIcons
        IconPickerDomain.OCCASIONS -> occasionIcons
        IconPickerDomain.FINANCE -> financeIcons
        IconPickerDomain.GENERAL -> habitIcons + occasionIcons
    }

    fun resolveVectorOrNull(key: String?): ImageVector? {
        if (key.isNullOrBlank()) return null
        val trimmed = key.trim()
        allByKey[trimmed]?.let { return it }
        // Support legacy icon names cleanly
        return when (trimmed.lowercase()) {
            "smokefree", "smoke" -> Icons.Rounded.SmokeFree
            "nofood", "food" -> Icons.Rounded.NoFood
            "phonelinkoff", "phone" -> Icons.Rounded.PhonelinkOff
            "warning" -> Icons.Rounded.WarningAmber
            "personoff", "person" -> Icons.Rounded.PersonOff
            "eventbusy", "event" -> Icons.Rounded.EventBusy
            "place" -> Icons.Rounded.WrongLocation
            "localbar", "bar", "drink" -> Icons.Rounded.Liquor
            "sentimentverydissatisfied", "mood" -> Icons.Rounded.SentimentDissatisfied
            "hourglassdisabled", "time" -> Icons.Rounded.HourglassDisabled
            "bedtime", "sleep" -> Icons.Rounded.NightsStay
            "attachmoney", "money" -> Icons.Rounded.MoneyOff
            "shield" -> Icons.Rounded.GppGood
            "autoawesome", "sparkle" -> Icons.Rounded.AutoAwesome
            "block" -> AppCustomGlyphs.HabitBreakerChain
            "cake", "birthday" -> Icons.Rounded.Cake
            "favorite", "heart", "anniversary" -> Icons.Rounded.Favorite
            "flight", "travel" -> Icons.Rounded.FlightTakeoff
            "celebration", "party" -> Icons.Rounded.Celebration
            "school", "graduation" -> Icons.Rounded.School
            "star", "target" -> AppCustomGlyphs.FocusTarget
            "fire", "flame", "streak" -> AppCustomGlyphs.HabitsStreak
            else -> null
        }
    }

    fun isEmojiString(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("vec:")) return false
        return trimmed.any { ch ->
            val type = Character.getType(ch)
            type == Character.SURROGATE.toInt() ||
                type == Character.OTHER_SYMBOL.toInt() ||
                ch.code > 0x2600
        }
    }
}

/**
 * Renders any stored icon identifier:
 * 1) New curated "vec:..." keys -> crisp modern rounded vector icon
 * 2) Legacy string keys -> upgraded unique rounded vector icon
 * 3) Previously saved emojis -> rendered gracefully for 100% backward compatibility
 */
@Composable
fun AppSmartIcon(
    iconKey: String?,
    fallbackVector: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    contentDescription: String? = null
) {
    val clean = iconKey?.trim().orEmpty()
    val resolvedVector = remember(clean) { CuratedIconCatalog.resolveVectorOrNull(clean) }

    when {
        resolvedVector != null -> {
            Icon(
                imageVector = resolvedVector,
                contentDescription = contentDescription,
                tint = tint,
                modifier = modifier.size(size)
            )
        }
        CuratedIconCatalog.isEmojiString(clean) -> {
            Box(
                modifier = modifier.size(size),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = clean,
                    fontSize = (size.value * 0.82f).sp,
                    textAlign = TextAlign.Center
                )
            }
        }
        else -> {
            Icon(
                imageVector = fallbackVector,
                contentDescription = contentDescription,
                tint = tint,
                modifier = modifier.size(size)
            )
        }
    }
}

/**
 * Curated, searchable, category-filtered modern rounded vector icon picker tailored per section.
 */
@Composable
fun CuratedSectionIconPicker(
    domain: IconPickerDomain,
    selectedIcon: String,
    onIconSelected: (String) -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    externalSearchQuery: String = "",
    showInternalSearch: Boolean = true,
    modifier: Modifier = Modifier
) {
    val domainIcons = remember(domain) { CuratedIconCatalog.iconsForDomain(domain) }
    val categories = remember(domainIcons) {
        listOf("All") + domainIcons.map { it.category }.distinct()
    }
    var selectedCategory by remember(domain) { mutableStateOf("All") }
    var internalQuery by remember(domain) { mutableStateOf("") }

    val effectiveQuery = (if (externalSearchQuery.isNotBlank()) externalSearchQuery else internalQuery).trim().lowercase()

    val filteredIcons = remember(domainIcons, selectedCategory, effectiveQuery) {
        domainIcons.filter { spec ->
            val catMatch = selectedCategory == "All" || spec.category == selectedCategory
            val queryMatch = effectiveQuery.isBlank() ||
                spec.label.lowercase().contains(effectiveQuery) ||
                spec.category.lowercase().contains(effectiveQuery) ||
                spec.keywords.lowercase().contains(effectiveQuery)
            catMatch && queryMatch
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showInternalSearch) {
            OutlinedTextField(
                value = internalQuery,
                onValueChange = { internalQuery = it },
                placeholder = {
                    Text(
                        "Search ${domain.title.lowercase()} icons...",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search icons",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (internalQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { internalQuery = "" },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear icon search",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.20f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("curated_icon_search_${domain.name.lowercase()}")
            )
        }

        // Category pills
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(categories) { cat ->
                val active = selectedCategory == cat
                Surface(
                    onClick = { selectedCategory = cat },
                    shape = RoundedCornerShape(20.dp),
                    color = if (active) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        width = if (active) 1.2.dp else 0.8.dp,
                        color = if (active) accentColor.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                    ),
                    modifier = Modifier.testTag("icon_cat_${cat.lowercase()}")
                ) {
                    Text(
                        text = cat,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (filteredIcons.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching icons found",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            // Horizontal 3-row modern rounded badge grid with label below each icon
            val columns = remember(filteredIcons) { filteredIcons.chunked(3) }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(226.dp)
            ) {
                items(columns) { colIcons ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        colIcons.forEach { spec ->
                            val isSelected = selectedIcon == spec.key
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .width(68.dp)
                                    .height(68.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) accentColor.copy(alpha = 0.18f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                    )
                                    .border(
                                        width = if (isSelected) 1.6.dp else 0.8.dp,
                                        color = if (isSelected) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onIconSelected(spec.key) }
                                    .padding(horizontal = 4.dp, vertical = 5.dp)
                                    .testTag("icon_pick_${spec.key.removePrefix("vec:")}")
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (isSelected) accentColor.copy(alpha = 0.22f)
                                                else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = spec.vector,
                                            contentDescription = spec.label,
                                            tint = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(13.dp)
                                                .offset(x = 3.dp, y = (-3).dp)
                                                .clip(CircleShape)
                                                .background(accentColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(9.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = spec.label,
                                    fontSize = 9.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
