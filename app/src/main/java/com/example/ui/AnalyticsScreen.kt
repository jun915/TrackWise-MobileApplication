package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun AnimatedTileContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = LinearOutSlowInEasing),
        label = "tile_alpha"
    )
    val offsetY by animateDpAsState(
        targetValue = if (visible) 0.dp else 10.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "tile_offset"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer(alpha = alpha, translationY = offsetY.value)
    ) {
        content()
    }
}

/**
 * Redesigned TrackWise Analytics Hub:
 * - 13 dedicated tabs: Overview Hub + 12 section dashboards (Finance, Stocks, Tasks, Habits,
 *   Habit Breaker, Health, Focus, Notes, Occasions, Wishlist, Groceries, Tasbih).
 * - Global time-range selector (7D / 30D / 3M / 1Y / All) syncing all time-series charts & deltas.
 * - Unified interactive tap-to-inspect Compose Canvas charts + plain-English insight notes.
 */
@Composable
fun AnalyticsScreen(
    viewModel: TrackWiseViewModel,
    modifier: Modifier = Modifier
) {
    val habits by viewModel.allHabits.collectAsState()
    val badHabits by viewModel.badHabits.collectAsState()
    val tasks by viewModel.allTasks.collectAsState()
    val weightLogs by viewModel.weightEntries.collectAsState()
    val vitals by viewModel.vitalReadings.collectAsState()
    val waterLogs by viewModel.waterLogs.collectAsState()
    val exerciseLogs by viewModel.exerciseLogs.collectAsState()
    val sleepLogs by viewModel.sleepLogs.collectAsState()
    val healthIssues by viewModel.healthIssueLogs.collectAsState()
    val financeLogs by viewModel.allFinanceLogs.collectAsState()
    val netWorthItems by viewModel.allNetWorthItems.collectAsState()
    val wishlist by viewModel.allWishlist.collectAsState()
    val groceries by viewModel.allGroceryItems.collectAsState()
    val stockTrades by viewModel.allStockTrades.collectAsState()
    val notes by viewModel.allNotes.collectAsState()
    val notebooks by viewModel.allNotebooks.collectAsState()
    val birthdays by viewModel.allBirthdays.collectAsState()
    val tasbihZikars by viewModel.tasbihZikars.collectAsState()
    val telemetry by viewModel.analyticsTelemetry.collectAsState()
    val currentUser by viewModel.sessionUser.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()
    val periodCycles by viewModel.periodCycles.collectAsState()
    val tabletReminders by viewModel.tabletReminders.collectAsState()

    val isFemale = remember(currentUser, userProfile) {
        val g = (userProfile?.gender ?: currentUser?.gender ?: "").lowercase().trim()
        g == "female" || g == "woman" || g == "women" || g == "girl"
    }

    val tabs = remember { AnalyticsSectionTab.values().toList() }
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val tabRowState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var selectedRange by rememberSaveable { mutableStateOf(AnalyticsTimeRange.D30) }

    // Optional Exact-Month audit controls for Finance (defaults to live current calendar month/year)
    val nowCal = remember { Calendar.getInstance() }
    var financeAuditExactMonth by rememberSaveable { mutableStateOf(false) }
    var financeAuditYear by rememberSaveable { mutableStateOf(nowCal.get(Calendar.YEAR)) }
    var financeAuditMonth by rememberSaveable { mutableStateOf(nowCal.get(Calendar.MONTH) + 1) }

    val activeTab = tabs[pagerState.currentPage]

    // Auto-scroll section tab strip when user swipes pager
    LaunchedEffect(pagerState.currentPage) {
        tabRowState.animateScrollToItem(index = (pagerState.currentPage - 1).coerceAtLeast(0))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
    ) {
        // 1. Scrollable Modern Section Tab Strip with Unique Section Icon Badges
        LazyRow(
            state = tabRowState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(tabs, key = { _, tab -> tab.id }) { index, tab ->
                val isSelected = pagerState.currentPage == index
                val pillBg by animateColorAsState(
                    targetValue = if (isSelected) tab.accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                    label = "tab_pill_bg"
                )
                val borderCol by animateColorAsState(
                    targetValue = if (isSelected) tab.accent.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f),
                    label = "tab_pill_border"
                )

                Surface(
                    onClick = {
                        coroutineScope.launch { pagerState.animateScrollToPage(index) }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = pillBg,
                    border = BorderStroke(if (isSelected) 1.3.dp else 0.8.dp, borderCol),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 42.dp)
                        .testTag("analytics_tab_${tab.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        SectionIconBadge(
                            icon = tab.icon,
                            tint = if (isSelected) tab.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            size = 24.dp,
                            isActive = isSelected
                        )
                        Text(
                            text = tab.label,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (isSelected) tab.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 2. Global Time Range Bar (shared across all time-bound charts)
        val showRangeBar = activeTab != AnalyticsSectionTab.OCCASIONS &&
            activeTab != AnalyticsSectionTab.WISHLIST &&
            activeTab != AnalyticsSectionTab.GROCERIES
        if (showRangeBar) {
            AnalyticsTimeRangeBar(
                selectedRange = selectedRange,
                onSelectRange = { selectedRange = it },
                accentColor = activeTab.accent,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // 3. Swipable Section Dashboards
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            val tab = tabs[page]
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 10.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (tab) {
                    AnalyticsSectionTab.OVERVIEW -> overviewAnalyticsItems(
                        range = selectedRange,
                        tasks = tasks,
                        habits = habits,
                        badHabits = badHabits,
                        financeLogs = financeLogs,
                        netWorthItems = netWorthItems,
                        stockTrades = stockTrades,
                        waterLogs = waterLogs,
                        sleepLogs = sleepLogs,
                        exerciseLogs = exerciseLogs,
                        notes = notes,
                        birthdays = birthdays,
                        wishlist = wishlist,
                        groceries = groceries,
                        tasbihZikars = tasbihZikars,
                        telemetry = telemetry,
                        onJumpToTab = { target ->
                            val idx = tabs.indexOf(target)
                            if (idx >= 0) {
                                coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                            }
                        }
                    )

                    AnalyticsSectionTab.FINANCE -> financeAnalyticsItems(
                        range = selectedRange,
                        financeLogs = financeLogs,
                        netWorthItems = netWorthItems,
                        auditExactMonth = financeAuditExactMonth,
                        onToggleAuditExactMonth = { financeAuditExactMonth = it },
                        selectedMonth = financeAuditMonth,
                        onSelectMonth = { financeAuditMonth = it },
                        selectedYear = financeAuditYear,
                        onSelectYear = { financeAuditYear = it }
                    )

                    AnalyticsSectionTab.STOCKS -> stocksAnalyticsItems(
                        range = selectedRange,
                        stockTrades = stockTrades
                    )

                    AnalyticsSectionTab.TASKS -> tasksAnalyticsItems(
                        range = selectedRange,
                        tasks = tasks
                    )

                    AnalyticsSectionTab.HABITS -> habitsAnalyticsItems(
                        range = selectedRange,
                        habits = habits
                    )

                    AnalyticsSectionTab.HABIT_BREAKER -> habitBreakerAnalyticsItems(
                        range = selectedRange,
                        badHabits = badHabits
                    )

                    AnalyticsSectionTab.HEALTH -> healthAnalyticsItems(
                        range = selectedRange,
                        weightLogs = weightLogs,
                        waterLogs = waterLogs,
                        sleepLogs = sleepLogs,
                        exerciseLogs = exerciseLogs,
                        vitals = vitals,
                        healthIssues = healthIssues,
                        tabletReminders = tabletReminders,
                        periodCycles = periodCycles,
                        isFemale = isFemale
                    )

                    AnalyticsSectionTab.FOCUS -> focusAnalyticsItems(
                        range = selectedRange,
                        telemetry = telemetry
                    )

                    AnalyticsSectionTab.NOTES -> notesAnalyticsItems(
                        range = selectedRange,
                        notes = notes,
                        notebooks = notebooks
                    )

                    AnalyticsSectionTab.OCCASIONS -> occasionsAnalyticsItems(
                        birthdays = birthdays
                    )

                    AnalyticsSectionTab.WISHLIST -> wishlistAnalyticsItems(
                        wishlist = wishlist
                    )

                    AnalyticsSectionTab.GROCERIES -> groceriesAnalyticsItems(
                        groceries = groceries
                    )

                    AnalyticsSectionTab.TASBIH -> tasbihAnalyticsItems(
                        range = selectedRange,
                        tasbihZikars = tasbihZikars,
                        telemetry = telemetry
                    )
                }
            }
        }
    }
}
