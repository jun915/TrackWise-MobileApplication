package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

data class ContextualFabAction(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val onClick: () -> Unit
)

data class ContextualFabConfig(
    val sectionLabel: String,
    val sectionAccent: Color,
    val actions: List<ContextualFabAction>
)

/**
 * Non-overlapping docked '+' quick-action floater button that lives neatly alongside
 * the BottomNavigationBar inside Scaffold.bottomBar, ensuring zero overlap with cards,
 * lists, buttons, or bottom controls on every screen in TrackWise.
 */
@Composable
fun DockedQuickActionFab(
    isOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (isOpen) 45f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "fab_rotation"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(54.dp)
            .shadow(elevation = if (isOpen) 10.dp else 6.dp, shape = CircleShape)
            .clip(CircleShape)
            .background(
                if (isOpen) {
                    Brush.linearGradient(colors = listOf(BrandRose, BrandViolet))
                } else {
                    Brush.linearGradient(colors = listOf(BrandViolet, BrandCyan))
                }
            )
            .border(
                width = 1.5.dp,
                color = Color.White.copy(alpha = 0.28f),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .testTag("floating_add_button")
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = if (isOpen) "Close quick actions" else "Quick actions",
            tint = Color.White,
            modifier = Modifier
                .size(26.dp)
                .rotate(rotation)
        )
    }
}

/**
 * Contextual Quick-Action sheet anchored cleanly above the bottom dock when '+' is tapped.
 * Displays rich, section-aware options for every screen in TrackWise and adapts smoothly
 * to large accessibility text sizes.
 */
@Composable
fun ContextualQuickActionsOverlay(
    visible: Boolean,
    config: ContextualFabConfig,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (visible) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.52f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 14.dp)
                .safeTopStatusBarPadding(extraTop = 76.dp)
                .safeBottomActionBarPadding(extraBottom = 94.dp, liftWithKeyboard = false)
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.2.dp,
                        color = config.sectionAccent.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .testTag("contextual_quick_actions_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "QUICK ACTIONS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = config.sectionAccent,
                                letterSpacing = 1.2.sp
                            )
                            Text(
                                text = config.sectionLabel,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .testTag("close_quick_actions_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close quick actions",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )

                    // Action cards
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        config.actions.forEach { action ->
                            Surface(
                                onClick = {
                                    onDismiss()
                                    action.onClick()
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                                border = BorderStroke(1.dp, action.accent.copy(alpha = 0.18f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .testTag("quick_action_${action.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(action.accent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = action.icon,
                                            contentDescription = action.title,
                                            tint = action.accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = action.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = action.subtitle,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Builds rich, user-friendly '+' quick-action options tailored to every single section
 * in TrackWise so tapping '+' always does something meaningful right where you are.
 */
fun buildContextualFabConfig(
    activeTab: String,
    activeSubTab: Int,
    isWoman: Boolean,
    hasSelectedNotebook: Boolean,
    notesViewMode: String,
    viewModel: TrackWiseViewModel,
    navigateTo: (String) -> Unit,
    onOpenFinanceAdd: (presetTab: String) -> Unit,
    onSetFinanceViewMode: (String) -> Unit,
    onStartFinanceSearch: () -> Unit,
    onOpenCustomizeBottomBar: () -> Unit
): ContextualFabConfig {
    return when {
        activeTab == "dashboard" -> ContextualFabConfig(
            sectionLabel = "Dashboard Command Center",
            sectionAccent = BrandViolet,
            actions = listOf(
                ContextualFabAction(
                    id = "dash_add_task",
                    title = "New Task",
                    subtitle = "Add a priority task with deadline or reminder",
                    icon = Icons.Default.AddTask,
                    accent = BrandViolet,
                    onClick = { viewModel.openAddTaskSheet() }
                ),
                ContextualFabAction(
                    id = "dash_add_expense",
                    title = "Log Expense or Income",
                    subtitle = "Record spending, income, or savings",
                    icon = Icons.Default.AttachMoney,
                    accent = BrandOrange,
                    onClick = {
                        navigateTo("finance")
                        onOpenFinanceAdd("expense")
                    }
                ),
                ContextualFabAction(
                    id = "dash_add_habit",
                    title = "Create Habit",
                    subtitle = "Build a daily or custom recurring routine",
                    icon = Icons.Default.Repeat,
                    accent = BrandPink,
                    onClick = {
                        navigateTo("habits")
                        viewModel.openHabitCreationSheet()
                    }
                ),
                ContextualFabAction(
                    id = "dash_quick_note",
                    title = "Quick Note",
                    subtitle = "Capture a thought or checklist immediately",
                    icon = Icons.Default.NoteAdd,
                    accent = BrandCyan,
                    onClick = {
                        navigateTo("notes")
                        viewModel.quickCreateNote()
                    }
                ),
                ContextualFabAction(
                    id = "dash_log_water",
                    title = "Log +1 Glass of Water",
                    subtitle = "Boost today's hydration progress in one tap",
                    icon = Icons.Default.WaterDrop,
                    accent = Color(0xFF0EA5E9),
                    onClick = { viewModel.adjustWaterLog(1) }
                ),
                ContextualFabAction(
                    id = "dash_add_occasion",
                    title = "Add Occasion or Countdown",
                    subtitle = "Track a birthday, anniversary, or milestone",
                    icon = Icons.Default.Cake,
                    accent = BrandAmber,
                    onClick = {
                        navigateTo("occasions")
                        viewModel.triggerAddOccasion("Birthday")
                    }
                )
            )
        )

        activeTab == "workspace" && activeSubTab == 0 -> ContextualFabConfig(
            sectionLabel = "Tasks Workspace",
            sectionAccent = BrandViolet,
            actions = listOf(
                ContextualFabAction(
                    id = "tasks_new",
                    title = "New Task",
                    subtitle = "Create a task with priority, subtasks & reminder",
                    icon = Icons.Default.AddTask,
                    accent = BrandViolet,
                    onClick = { viewModel.openAddTaskSheet() }
                ),
                ContextualFabAction(
                    id = "tasks_folders",
                    title = "Open Task Folders",
                    subtitle = "Organize tasks by Work, Personal, or custom groups",
                    icon = Icons.Default.Folder,
                    accent = BrandCyan,
                    onClick = { navigateTo("folders") }
                ),
                ContextualFabAction(
                    id = "tasks_tags",
                    title = "Browse Hashtags",
                    subtitle = "Filter tagged tasks and habits together",
                    icon = Icons.Default.Tag,
                    accent = BrandPink,
                    onClick = { navigateTo("tags") }
                ),
                ContextualFabAction(
                    id = "tasks_missed",
                    title = "Catch Up on Missed Tasks",
                    subtitle = "Review undone tasks from the last 10 days",
                    icon = Icons.Default.History,
                    accent = BrandRose,
                    onClick = { navigateTo("missed_items") }
                )
            )
        )

        activeTab == "workspace" && activeSubTab == 1 -> ContextualFabConfig(
            sectionLabel = "Daily Habits",
            sectionAccent = BrandPink,
            actions = listOf(
                ContextualFabAction(
                    id = "habits_new",
                    title = "Create New Habit",
                    subtitle = "Set schedule, streak goals & reminder times",
                    icon = Icons.Default.Repeat,
                    accent = BrandPink,
                    onClick = { viewModel.openHabitCreationSheet() }
                ),
                ContextualFabAction(
                    id = "habits_breaker",
                    title = "Break a Bad Habit",
                    subtitle = "Track urges, clean streaks & saved resources",
                    icon = Icons.Default.Block,
                    accent = BrandRose,
                    onClick = {
                        navigateTo("habit_breaker")
                        viewModel.setHabitBreakerViewState("gallery")
                    }
                ),
                ContextualFabAction(
                    id = "habits_tags",
                    title = "Habit Hashtags",
                    subtitle = "Group routines by #morning, #fitness & more",
                    icon = Icons.Default.Tag,
                    accent = BrandViolet,
                    onClick = { navigateTo("tags") }
                ),
                ContextualFabAction(
                    id = "habits_missed",
                    title = "Missed Habits Catch-Up",
                    subtitle = "Log past completions from the last 10 days",
                    icon = Icons.Default.History,
                    accent = BrandOrange,
                    onClick = { navigateTo("missed_items") }
                )
            )
        )

        activeTab == "workspace" && activeSubTab == 2 -> ContextualFabConfig(
            sectionLabel = "Intentional Wishlist",
            sectionAccent = BrandPink,
            actions = listOf(
                ContextualFabAction(
                    id = "wishlist_add",
                    title = "Add Wishlist Item",
                    subtitle = "Save price, priority, link & target budget",
                    icon = Icons.Default.CardGiftcard,
                    accent = BrandPink,
                    onClick = { viewModel.requestAddWishlist() }
                ),
                ContextualFabAction(
                    id = "wishlist_log_expense",
                    title = "Log Purchase Expense",
                    subtitle = "Record a completed shopping purchase in Finance",
                    icon = Icons.Default.ShoppingBag,
                    accent = BrandOrange,
                    onClick = {
                        navigateTo("finance")
                        onOpenFinanceAdd("expense")
                    }
                ),
                ContextualFabAction(
                    id = "wishlist_grocery",
                    title = "Switch to Grocery List",
                    subtitle = "Manage household shopping items",
                    icon = Icons.Default.ShoppingCart,
                    accent = BrandGreen,
                    onClick = { navigateTo("grocery") }
                )
            )
        )

        activeTab == "workspace" && activeSubTab == 3 -> ContextualFabConfig(
            sectionLabel = "Occasions & Countdowns",
            sectionAccent = BrandOrange,
            actions = listOf(
                ContextualFabAction(
                    id = "occ_birthday",
                    title = "Add Birthday",
                    subtitle = "Annual birthday countdown with reminders",
                    icon = Icons.Default.Cake,
                    accent = BrandAmber,
                    onClick = { viewModel.triggerAddOccasion("Birthday") }
                ),
                ContextualFabAction(
                    id = "occ_countdown",
                    title = "New Countdown Event",
                    subtitle = "Track days until a trip, exam, or launch",
                    icon = Icons.Default.HourglassEmpty,
                    accent = BrandCyan,
                    onClick = { viewModel.triggerAddOccasion("Countdown") }
                ),
                ContextualFabAction(
                    id = "occ_marriage",
                    title = "Marriage Anniversary",
                    subtitle = "Celebrate yearly wedding milestones",
                    icon = Icons.Default.Favorite,
                    accent = BrandPink,
                    onClick = { viewModel.triggerAddOccasion("Marriage Anniversary") }
                ),
                ContextualFabAction(
                    id = "occ_death",
                    title = "Memorial / Death Anniversary",
                    subtitle = "Remember loved ones with gentle alerts",
                    icon = Icons.Default.LocalFlorist,
                    accent = BrandViolet,
                    onClick = { viewModel.triggerAddOccasion("Death Anniversary") }
                ),
                ContextualFabAction(
                    id = "occ_holiday",
                    title = "Holiday or Custom Event",
                    subtitle = "Track cultural festivals or special dates",
                    icon = Icons.Default.Star,
                    accent = BrandGreen,
                    onClick = { viewModel.triggerAddOccasion("Holiday") }
                )
            )
        )

        activeTab == "workspace" && activeSubTab == 4 -> ContextualFabConfig(
            sectionLabel = "Focus, Alarms & Tasbih",
            sectionAccent = BrandIndigo,
            actions = listOf(
                ContextualFabAction(
                    id = "focus_timer",
                    title = "Deep Focus Timer",
                    subtitle = "Start a Pomodoro or custom focus block",
                    icon = Icons.Default.Timer,
                    accent = BrandIndigo,
                    onClick = { viewModel.setPendingUtilitySubTab(0) }
                ),
                ContextualFabAction(
                    id = "focus_alarms",
                    title = "Alarms & Stopwatch",
                    subtitle = "Manage wake-up alarms and split timers",
                    icon = Icons.Default.Alarm,
                    accent = BrandOrange,
                    onClick = { viewModel.setPendingUtilitySubTab(1) }
                ),
                ContextualFabAction(
                    id = "focus_tasbih",
                    title = "Tasbih & Zikar Counter",
                    subtitle = "Count daily Zikar with custom targets",
                    icon = Icons.Default.RadioButtonChecked,
                    accent = BrandGreen,
                    onClick = { viewModel.setPendingUtilitySubTab(2) }
                ),
                ContextualFabAction(
                    id = "focus_add_task",
                    title = "Add Task for This Session",
                    subtitle = "Capture an objective before starting focus",
                    icon = Icons.Default.AddTask,
                    accent = BrandViolet,
                    onClick = { viewModel.openAddTaskSheet() }
                )
            )
        )

        activeTab == "workspace" && activeSubTab == 5 -> ContextualFabConfig(
            sectionLabel = "Smart Grocery List",
            sectionAccent = BrandGreen,
            actions = listOf(
                ContextualFabAction(
                    id = "grocery_add",
                    title = "Add Grocery Item",
                    subtitle = "Add item with quantity, category & optional price",
                    icon = Icons.Default.AddShoppingCart,
                    accent = BrandGreen,
                    onClick = { viewModel.requestAddGrocery() }
                ),
                ContextualFabAction(
                    id = "grocery_log_spend",
                    title = "Log Grocery Expense",
                    subtitle = "Record your grocery bill in Finance",
                    icon = Icons.Default.ReceiptLong,
                    accent = BrandOrange,
                    onClick = {
                        navigateTo("finance")
                        onOpenFinanceAdd("expense")
                    }
                ),
                ContextualFabAction(
                    id = "grocery_wishlist",
                    title = "Open Wishlist",
                    subtitle = "Check saved items you plan to buy",
                    icon = Icons.Default.CardGiftcard,
                    accent = BrandPink,
                    onClick = { navigateTo("wishlist") }
                )
            )
        )

        activeTab == "finance" -> ContextualFabConfig(
            sectionLabel = "Finance & Cash Flow",
            sectionAccent = BrandOrange,
            actions = listOf(
                ContextualFabAction(
                    id = "fin_add_expense",
                    title = "Log Expense",
                    subtitle = "Record spending from any account or card",
                    icon = Icons.Default.TrendingDown,
                    accent = BrandRose,
                    onClick = { onOpenFinanceAdd("expense") }
                ),
                ContextualFabAction(
                    id = "fin_add_income",
                    title = "Log Income",
                    subtitle = "Add salary, freelance, or other earnings",
                    icon = Icons.Default.TrendingUp,
                    accent = BrandGreen,
                    onClick = { onOpenFinanceAdd("income") }
                ),
                ContextualFabAction(
                    id = "fin_add_savings",
                    title = "Log Savings Transfer",
                    subtitle = "Allocate funds to savings or investments",
                    icon = Icons.Default.Savings,
                    accent = BrandViolet,
                    onClick = { onOpenFinanceAdd("savings") }
                ),
                ContextualFabAction(
                    id = "fin_reports",
                    title = "Spending Reports",
                    subtitle = "Inspect category breakdowns & trends",
                    icon = Icons.Default.Assessment,
                    accent = Color(0xFF8B5CF6),
                    onClick = { onSetFinanceViewMode("reports") }
                ),
                ContextualFabAction(
                    id = "fin_calendar",
                    title = "Finance Calendar",
                    subtitle = "View daily inflows and outflows on calendar",
                    icon = Icons.Default.CalendarToday,
                    accent = BrandAmber,
                    onClick = { onSetFinanceViewMode("calendar") }
                ),
                ContextualFabAction(
                    id = "fin_search",
                    title = "Search Transactions",
                    subtitle = "Find entries by note, category, or amount",
                    icon = Icons.Default.Search,
                    accent = BrandCyan,
                    onClick = { onStartFinanceSearch() }
                )
            )
        )

        activeTab == "net_worth" -> ContextualFabConfig(
            sectionLabel = "Net Worth Ledger",
            sectionAccent = BrandPink,
            actions = listOf(
                ContextualFabAction(
                    id = "nw_asset",
                    title = "Add Asset",
                    subtitle = "Bank balance, investments, gold, or property",
                    icon = Icons.Default.TrendingUp,
                    accent = BrandGreen,
                    onClick = { viewModel.openNetWorthAddSheet("asset") }
                ),
                ContextualFabAction(
                    id = "nw_liability",
                    title = "Add Liability",
                    subtitle = "Credit card balances or payables",
                    icon = Icons.Default.TrendingDown,
                    accent = BrandRose,
                    onClick = { viewModel.openNetWorthAddSheet("liability") }
                ),
                ContextualFabAction(
                    id = "nw_loan",
                    title = "Add Loan / EMI",
                    subtitle = "Track mortgage, auto, or personal loans",
                    icon = Icons.Default.CreditCard,
                    accent = BrandAmber,
                    onClick = { viewModel.openNetWorthAddSheet("loan") }
                ),
                ContextualFabAction(
                    id = "nw_finance",
                    title = "Log Cash Transaction",
                    subtitle = "Jump to Finance ledger to add a transaction",
                    icon = Icons.Default.AccountBalanceWallet,
                    accent = BrandViolet,
                    onClick = {
                        navigateTo("finance")
                        onOpenFinanceAdd("expense")
                    }
                )
            )
        )

        activeTab == "stock_market" -> ContextualFabConfig(
            sectionLabel = "Stock Market & Trades",
            sectionAccent = BrandGreen,
            actions = listOf(
                ContextualFabAction(
                    id = "stock_buy",
                    title = "Log Buy Order",
                    subtitle = "Record a new equity purchase with T+1 tracking",
                    icon = Icons.Default.TrendingUp,
                    accent = BrandGreen,
                    onClick = { viewModel.setPendingStockMarketTab(2) }
                ),
                ContextualFabAction(
                    id = "stock_sell",
                    title = "Log Sell / Exit Trade",
                    subtitle = "Close an eligible holding and calculate net P&L",
                    icon = Icons.Default.TrendingDown,
                    accent = BrandRose,
                    onClick = { viewModel.setPendingStockMarketTab(3) }
                ),
                ContextualFabAction(
                    id = "stock_calc",
                    title = "Position Size Calculator",
                    subtitle = "Estimate quantity, target profit & stop-loss",
                    icon = Icons.Default.Calculate,
                    accent = BrandCyan,
                    onClick = { viewModel.setPendingStockMarketTab(1) }
                ),
                ContextualFabAction(
                    id = "stock_logs",
                    title = "Trade History & Logs",
                    subtitle = "Review past executions and settlement status",
                    icon = Icons.Default.History,
                    accent = BrandViolet,
                    onClick = { viewModel.setPendingStockMarketTab(4) }
                )
            )
        )

        activeTab == "health" -> ContextualFabConfig(
            sectionLabel = "Health & Wellness",
            sectionAccent = BrandRose,
            actions = buildList {
                add(
                    ContextualFabAction(
                        id = "health_water_plus",
                        title = "Log +1 Glass of Water",
                        subtitle = "Instantly add a glass to today's hydration ring",
                        icon = Icons.Default.WaterDrop,
                        accent = Color(0xFF0EA5E9),
                        onClick = { viewModel.adjustWaterLog(1) }
                    )
                )
                getAvailableHealthTabs(isWoman).forEach { tab ->
                    add(
                        ContextualFabAction(
                            id = "health_tab_${tab.index}",
                            title = tab.label,
                            subtitle = "Jump directly to ${tab.label.lowercase()} tracking",
                            icon = tab.icon,
                            accent = tab.accent,
                            onClick = { viewModel.setHealthSubTab(tab.index) }
                        )
                    )
                }
            }
        )

        activeTab == "notes" -> ContextualFabConfig(
            sectionLabel = if (hasSelectedNotebook) "Notebook Notes" else "Notebooks & Notes",
            sectionAccent = BrandOrange,
            actions = listOf(
                ContextualFabAction(
                    id = "notes_new",
                    title = if (hasSelectedNotebook) "New Note Here" else "Quick Note",
                    subtitle = "Open editor with rich formatting & checklists",
                    icon = Icons.Default.NoteAdd,
                    accent = BrandViolet,
                    onClick = { viewModel.quickCreateNote() }
                ),
                ContextualFabAction(
                    id = "notes_template",
                    title = "Start From Template",
                    subtitle = "Daily journal, meeting notes, or study sheet",
                    icon = Icons.Default.AutoAwesome,
                    accent = BrandAmber,
                    onClick = { viewModel.setShowNoteTemplatePicker(true) }
                ),
                ContextualFabAction(
                    id = "notes_notebook",
                    title = "Create Notebook",
                    subtitle = "Organize notes with custom covers & colors",
                    icon = Icons.Default.Book,
                    accent = BrandGreen,
                    onClick = { viewModel.setShowCreateNotebookDialog(true) }
                ),
                ContextualFabAction(
                    id = "notes_search",
                    title = if (hasSelectedNotebook) "Search Notes" else "Search Notebooks",
                    subtitle = "Find keywords or pinned entries fast",
                    icon = Icons.Default.Search,
                    accent = BrandCyan,
                    onClick = {
                        if (hasSelectedNotebook) viewModel.toggleNoteSearchActive()
                        else viewModel.toggleNotebookSearchActive()
                    }
                ),
                ContextualFabAction(
                    id = "notes_layout",
                    title = if (notesViewMode == "grid") "Switch to List View" else "Switch to Grid View",
                    subtitle = "Change how your notes shelf is displayed",
                    icon = if (notesViewMode == "grid") Icons.Default.ViewAgenda else Icons.Default.GridView,
                    accent = BrandPink,
                    onClick = {
                        viewModel.setNotesViewMode(if (notesViewMode == "grid") "list" else "grid")
                    }
                )
            )
        )

        activeTab == "calendar" -> ContextualFabConfig(
            sectionLabel = "Multi-Faith Calendar",
            sectionAccent = BrandViolet,
            actions = listOf(
                ContextualFabAction(
                    id = "cal_add_task",
                    title = "Add Scheduled Task",
                    subtitle = "Create a task with a due date and alert",
                    icon = Icons.Default.AddTask,
                    accent = BrandViolet,
                    onClick = { viewModel.openAddTaskSheet() }
                ),
                ContextualFabAction(
                    id = "cal_add_occasion",
                    title = "Add Birthday or Occasion",
                    subtitle = "Pin a celebration on your calendar",
                    icon = Icons.Default.Cake,
                    accent = BrandAmber,
                    onClick = {
                        navigateTo("occasions")
                        viewModel.triggerAddOccasion("Birthday")
                    }
                ),
                ContextualFabAction(
                    id = "cal_islamic",
                    title = "Islamic Urdu (Hijri) Overlay",
                    subtitle = "Show Hijri dates, Islamic events & Seerah links",
                    icon = Icons.Default.Mosque,
                    accent = BrandGreen,
                    onClick = { viewModel.setCalendarOverlay("islamic") }
                ),
                ContextualFabAction(
                    id = "cal_hindu",
                    title = "Hindu Tithi Overlay",
                    subtitle = "Display Vikram Samvat tithi and festivals",
                    icon = Icons.Default.AutoAwesome,
                    accent = BrandOrange,
                    onClick = { viewModel.setCalendarOverlay("hindu") }
                ),
                ContextualFabAction(
                    id = "cal_seerah",
                    title = "Explore Seerah Timeline",
                    subtitle = "Read Prophetic history for the current Hijri month",
                    icon = AppSectionIcons.Seerah,
                    accent = BrandCyan,
                    onClick = { navigateTo("seerah") }
                )
            )
        )

        activeTab == "habit_breaker" -> ContextualFabConfig(
            sectionLabel = "Habit Breaker Shield",
            sectionAccent = BrandRose,
            actions = listOf(
                ContextualFabAction(
                    id = "breaker_add",
                    title = "Add Habit to Break",
                    subtitle = "Choose from presets or define a custom habit",
                    icon = Icons.Default.AddCircleOutline,
                    accent = BrandRose,
                    onClick = { viewModel.setHabitBreakerViewState("gallery") }
                ),
                ContextualFabAction(
                    id = "breaker_focus",
                    title = "Start Focus Shield",
                    subtitle = "Redirect an urge into a productive focus timer",
                    icon = Icons.Default.Timer,
                    accent = BrandIndigo,
                    onClick = {
                        navigateTo("focus")
                        viewModel.setPendingUtilitySubTab(0)
                    }
                ),
                ContextualFabAction(
                    id = "breaker_analytics",
                    title = "View Preserved Resources",
                    subtitle = "See money, time, health & mood saved",
                    icon = AppSectionIcons.Analytics,
                    accent = BrandCyan,
                    onClick = { navigateTo("analytics") }
                )
            )
        )

        activeTab == "seerah" -> ContextualFabConfig(
            sectionLabel = "Seerah & Spiritual Study",
            sectionAccent = BrandGreen,
            actions = listOf(
                ContextualFabAction(
                    id = "seerah_calendar",
                    title = "Islamic Urdu Calendar",
                    subtitle = "Check today's Hijri date & monthly Islamic events",
                    icon = Icons.Default.Mosque,
                    accent = BrandGreen,
                    onClick = { navigateTo("hijri_calendar") }
                ),
                ContextualFabAction(
                    id = "seerah_tasbih",
                    title = "Open Tasbih & Zikar",
                    subtitle = "Continue your daily Zikar count",
                    icon = Icons.Default.RadioButtonChecked,
                    accent = BrandViolet,
                    onClick = {
                        navigateTo("focus")
                        viewModel.setPendingUtilitySubTab(2)
                    }
                ),
                ContextualFabAction(
                    id = "seerah_note",
                    title = "Write a Study Note",
                    subtitle = "Save reflections or lessons in Notes",
                    icon = Icons.Default.NoteAdd,
                    accent = BrandOrange,
                    onClick = {
                        navigateTo("notes")
                        viewModel.quickCreateNote()
                    }
                )
            )
        )

        activeTab == "analytics" -> ContextualFabConfig(
            sectionLabel = "Analytics Hub",
            sectionAccent = BrandCyan,
            actions = listOf(
                ContextualFabAction(
                    id = "ana_task",
                    title = "New Task",
                    subtitle = "Add a task to boost completion velocity",
                    icon = Icons.Default.AddTask,
                    accent = BrandViolet,
                    onClick = { viewModel.openAddTaskSheet() }
                ),
                ContextualFabAction(
                    id = "ana_expense",
                    title = "Log Finance Entry",
                    subtitle = "Update income, expenses & savings rate",
                    icon = Icons.Default.AttachMoney,
                    accent = BrandOrange,
                    onClick = {
                        navigateTo("finance")
                        onOpenFinanceAdd("expense")
                    }
                ),
                ContextualFabAction(
                    id = "ana_habit",
                    title = "Create Habit",
                    subtitle = "Start tracking a new consistency streak",
                    icon = Icons.Default.Repeat,
                    accent = BrandPink,
                    onClick = {
                        navigateTo("habits")
                        viewModel.openHabitCreationSheet()
                    }
                ),
                ContextualFabAction(
                    id = "ana_stocks",
                    title = "Open Stock Market",
                    subtitle = "Log a buy/sell trade or view holdings",
                    icon = Icons.Default.ShowChart,
                    accent = BrandGreen,
                    onClick = { navigateTo("stock_market") }
                )
            )
        )

        activeTab == "social" -> ContextualFabConfig(
            sectionLabel = "Friends & Achievements",
            sectionAccent = BrandOrange,
            actions = listOf(
                ContextualFabAction(
                    id = "social_task",
                    title = "Complete a New Task",
                    subtitle = "Earn XP toward your next level",
                    icon = Icons.Default.AddTask,
                    accent = BrandViolet,
                    onClick = { viewModel.openAddTaskSheet() }
                ),
                ContextualFabAction(
                    id = "social_habit",
                    title = "Build a New Habit",
                    subtitle = "Unlock streak badges and milestones",
                    icon = Icons.Default.EmojiEvents,
                    accent = BrandAmber,
                    onClick = {
                        navigateTo("habits")
                        viewModel.openHabitCreationSheet()
                    }
                ),
                ContextualFabAction(
                    id = "social_analytics",
                    title = "Open Analytics Center",
                    subtitle = "Inspect your full performance breakdown",
                    icon = AppSectionIcons.Analytics,
                    accent = BrandCyan,
                    onClick = { navigateTo("analytics") }
                )
            )
        )

        activeTab == "settings" || activeTab == "help" || activeTab == "profile" -> ContextualFabConfig(
            sectionLabel = when (activeTab) {
                "settings" -> "App Settings"
                "help" -> "How TrackWise Works"
                else -> "Your Profile"
            },
            sectionAccent = BrandViolet,
            actions = listOf(
                ContextualFabAction(
                    id = "util_customize_bar",
                    title = "Customize Bottom Bar",
                    subtitle = "Pin & reorder your favorite navigation tabs",
                    icon = Icons.Default.Tune,
                    accent = BrandViolet,
                    onClick = onOpenCustomizeBottomBar
                ),
                ContextualFabAction(
                    id = "util_add_task",
                    title = "New Task",
                    subtitle = "Quickly capture a to-do from anywhere",
                    icon = Icons.Default.AddTask,
                    accent = BrandCyan,
                    onClick = { viewModel.openAddTaskSheet() }
                ),
                ContextualFabAction(
                    id = "util_add_expense",
                    title = "Log Transaction",
                    subtitle = "Record an expense, income, or saving",
                    icon = Icons.Default.AttachMoney,
                    accent = BrandOrange,
                    onClick = {
                        navigateTo("finance")
                        onOpenFinanceAdd("expense")
                    }
                ),
                ContextualFabAction(
                    id = "util_dashboard",
                    title = "Back to Dashboard",
                    subtitle = "Return to your Bento Command Center",
                    icon = AppSectionIcons.Dashboard,
                    accent = BrandGreen,
                    onClick = { navigateTo("dashboard") }
                )
            )
        )

        activeTab == "folders" || activeTab == "tags" -> ContextualFabConfig(
            sectionLabel = if (activeTab == "folders") "Task & Habit Folders" else "Hashtags Explorer",
            sectionAccent = BrandCyan,
            actions = listOf(
                ContextualFabAction(
                    id = "org_task",
                    title = "New Task",
                    subtitle = "Create a task and assign it to a folder or #tag",
                    icon = Icons.Default.AddTask,
                    accent = BrandViolet,
                    onClick = { viewModel.openAddTaskSheet() }
                ),
                ContextualFabAction(
                    id = "org_habit",
                    title = "Create Habit",
                    subtitle = "Add a habit with custom folder or #tag labels",
                    icon = Icons.Default.Repeat,
                    accent = BrandPink,
                    onClick = {
                        navigateTo("habits")
                        viewModel.openHabitCreationSheet()
                    }
                ),
                ContextualFabAction(
                    id = "org_switch",
                    title = if (activeTab == "folders") "Switch to Hashtags (#)" else "Switch to Folders",
                    subtitle = if (activeTab == "folders") "Filter everything by hashtags" else "Browse organized folders",
                    icon = if (activeTab == "folders") Icons.Default.Tag else Icons.Default.Folder,
                    accent = BrandCyan,
                    onClick = { navigateTo(if (activeTab == "folders") "tags" else "folders") }
                ),
                ContextualFabAction(
                    id = "org_tasks_list",
                    title = "Open Tasks List",
                    subtitle = "Return to your active daily task checklist",
                    icon = AppSectionIcons.Tasks,
                    accent = BrandGreen,
                    onClick = { navigateTo("tasks") }
                )
            )
        )

        activeTab == "missed_items" || activeTab == "archive" -> ContextualFabConfig(
            sectionLabel = if (activeTab == "missed_items") "Missed Items Catch-Up" else "Archive Vault",
            sectionAccent = BrandRose,
            actions = listOf(
                ContextualFabAction(
                    id = "hist_task",
                    title = "Create Fresh Task",
                    subtitle = "Schedule a new task for today or upcoming days",
                    icon = Icons.Default.AddTask,
                    accent = BrandViolet,
                    onClick = { viewModel.openAddTaskSheet() }
                ),
                ContextualFabAction(
                    id = "hist_habit",
                    title = "Start New Habit",
                    subtitle = "Launch a sustainable daily routine",
                    icon = Icons.Default.Repeat,
                    accent = BrandPink,
                    onClick = {
                        navigateTo("habits")
                        viewModel.openHabitCreationSheet()
                    }
                ),
                ContextualFabAction(
                    id = "hist_switch",
                    title = if (activeTab == "missed_items") "Open Archive Vault" else "Check Missed Items",
                    subtitle = if (activeTab == "missed_items") "Inspect archived habits and completed history" else "Review undone items from the past 10 days",
                    icon = if (activeTab == "missed_items") Icons.Default.Inventory2 else Icons.Default.History,
                    accent = BrandOrange,
                    onClick = { navigateTo(if (activeTab == "missed_items") "archive" else "missed_items") }
                ),
                ContextualFabAction(
                    id = "hist_dashboard",
                    title = "Back to Dashboard",
                    subtitle = "Return to your Bento Command Center",
                    icon = AppSectionIcons.Dashboard,
                    accent = BrandGreen,
                    onClick = { navigateTo("dashboard") }
                )
            )
        )

        else -> ContextualFabConfig(
            sectionLabel = "Quick Create",
            sectionAccent = BrandViolet,
            actions = listOf(
                ContextualFabAction(
                    id = "gen_task",
                    title = "New Task",
                    subtitle = "Add a priority task or checklist",
                    icon = Icons.Default.AddTask,
                    accent = BrandViolet,
                    onClick = { viewModel.openAddTaskSheet() }
                ),
                ContextualFabAction(
                    id = "gen_habit",
                    title = "Create Habit",
                    subtitle = "Start a new daily or recurring habit",
                    icon = Icons.Default.Repeat,
                    accent = BrandPink,
                    onClick = {
                        navigateTo("habits")
                        viewModel.openHabitCreationSheet()
                    }
                ),
                ContextualFabAction(
                    id = "gen_finance",
                    title = "Log Transaction",
                    subtitle = "Add expense, income, or savings",
                    icon = Icons.Default.AttachMoney,
                    accent = BrandOrange,
                    onClick = {
                        navigateTo("finance")
                        onOpenFinanceAdd("expense")
                    }
                ),
                ContextualFabAction(
                    id = "gen_note",
                    title = "Quick Note",
                    subtitle = "Capture a note or checklist",
                    icon = Icons.Default.NoteAdd,
                    accent = BrandCyan,
                    onClick = {
                        navigateTo("notes")
                        viewModel.quickCreateNote()
                    }
                ),
                ContextualFabAction(
                    id = "gen_customize_bar",
                    title = "Customize Bottom Bar",
                    subtitle = "Pin & reorder your quick-access tabs",
                    icon = Icons.Default.Tune,
                    accent = BrandGreen,
                    onClick = onOpenCustomizeBottomBar
                )
            )
        )
    }
}
