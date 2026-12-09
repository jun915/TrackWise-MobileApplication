package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StockTradeEntity
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import java.text.DecimalFormat

private data class StockTabSpec(
    val index: Int,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
    val badgeAccent: Color? = null
)

@Composable
fun StockMarketScreen(
    viewModel: TrackWiseViewModel,
    onBack: () -> Unit = {}
) {
    // 0: Overview, 1: Calculator, 2: Buy, 3: Sell, 4: Logs
    var activeTab by rememberSaveable { mutableStateOf(0) }
    val pendingStockTab by viewModel.pendingStockMarketTab.collectAsState()
    LaunchedEffect(pendingStockTab) {
        pendingStockTab?.let { target ->
            activeTab = target.coerceIn(0, 4)
            viewModel.setPendingStockMarketTab(null)
        }
    }
    var editingBuyTrade by remember { mutableStateOf<StockTradeEntity?>(null) }
    var editingSellTrade by remember { mutableStateOf<StockTradeEntity?>(null) }
    var buyDraft by remember { mutableStateOf<BuyOrderDraft?>(null) }
    var preselectedSellTradeId by remember { mutableStateOf<String?>(null) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

    val decimalFormat = remember { DecimalFormat("#,##0.00") }
    val stockTrades by viewModel.allStockTrades.collectAsState()
    val baseCapitals by viewModel.trancheBaseCapitals.collectAsState()

    // Live 60s ticker to keep T+1 / T+2 settlement countdowns and eligibility states live
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            delay(2800L)
            feedbackBanner = null
        }
    }

    val tranches = remember(stockTrades, baseCapitals, nowMillis) {
        DEFAULT_TRANCHE_IDS.map { id ->
            getTrancheState(
                trancheId = id,
                trades = stockTrades,
                baseCapital = baseCapitals[id] ?: DEFAULT_TRANCHE_CAPITAL,
                currentTime = nowMillis
            )
        }
    }

    val portfolioStats = remember(stockTrades, baseCapitals, nowMillis) {
        calculatePortfolioStats(stockTrades, baseCapitals, nowMillis)
    }

    // Hoisted Calculator State so values persist across tab switches
    var currentPriceStr by rememberSaveable { mutableStateOf("") }
    var amountAvailableStr by rememberSaveable { mutableStateOf("10000") }
    var targetSellingPercentStr by rememberSaveable { mutableStateOf("3.0") }
    var stopLossPercentStr by rememberSaveable { mutableStateOf("1.5") }
    var estimatedChargesStr by rememberSaveable { mutableStateOf("50") }

    val tabs = remember(portfolioStats.eligibleToSellCount, stockTrades.size) {
        listOf(
            StockTabSpec(0, "Overview", Icons.Default.Dashboard),
            StockTabSpec(1, "Calculator", Icons.Default.Calculate),
            StockTabSpec(2, "Buy", Icons.Default.TrendingUp),
            StockTabSpec(
                index = 3,
                label = "Sell",
                icon = Icons.Default.TrendingDown,
                badgeCount = portfolioStats.eligibleToSellCount,
                badgeAccent = BrandViolet
            ),
            StockTabSpec(
                index = 4,
                label = "Logs",
                icon = Icons.Default.History,
                badgeCount = stockTrades.size,
                badgeAccent = null
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Scrollable Pill Tab Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        val isSelected = activeTab == tab.index
                        val bgColor = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
                        }
                        val fgColor = if (isSelected) {
                            Color.White
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        Row(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(bgColor)
                                .clickable { activeTab = tab.index }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("stock_tab_${tab.label.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = fgColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = tab.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = fgColor
                            )
                            if (tab.badgeCount > 0) {
                                val badgeBg = if (isSelected) {
                                    Color.White.copy(alpha = 0.24f)
                                } else {
                                    (tab.badgeAccent ?: MaterialTheme.colorScheme.primary).copy(alpha = 0.16f)
                                }
                                val badgeFg = if (isSelected) {
                                    Color.White
                                } else {
                                    tab.badgeAccent ?: MaterialTheme.colorScheme.primary
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(badgeBg)
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${tab.badgeCount}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        color = badgeFg
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "stock_tab_transition"
                ) { tabIdx ->
                    when (tabIdx) {
                        0 -> StockOverviewTab(
                            tranches = tranches,
                            stats = portfolioStats,
                            baseCapitals = baseCapitals,
                            nowMillis = nowMillis,
                            decimalFormat = decimalFormat,
                            onBuyFromTranche = { tranche ->
                                editingBuyTrade = null
                                buyDraft = BuyOrderDraft(trancheId = tranche.trancheId)
                                activeTab = 2
                            },
                            onSellTrade = { trade ->
                                editingSellTrade = null
                                preselectedSellTradeId = trade.id
                                activeTab = 3
                            },
                            onEditBuyTrade = { trade ->
                                editingBuyTrade = trade
                                editingSellTrade = null
                                activeTab = 2
                            },
                            onOpenCalculator = { activeTab = 1 },
                            onUpdateCapitals = { updated ->
                                viewModel.updateTrancheBaseCapitals(updated)
                                feedbackBanner = "Tranche capitals updated"
                            }
                        )

                        1 -> StockCalculatorTab(
                            tranches = tranches,
                            decimalFormat = decimalFormat,
                            currentPriceStr = currentPriceStr,
                            onCurrentPriceChange = { currentPriceStr = it },
                            amountAvailableStr = amountAvailableStr,
                            onAmountAvailableChange = { amountAvailableStr = it },
                            targetSellingPercentStr = targetSellingPercentStr,
                            onTargetSellingPercentChange = { targetSellingPercentStr = it },
                            stopLossPercentStr = stopLossPercentStr,
                            onStopLossPercentChange = { stopLossPercentStr = it },
                            estimatedChargesStr = estimatedChargesStr,
                            onEstimatedChargesChange = { estimatedChargesStr = it },
                            onSendToBuy = { draft ->
                                editingBuyTrade = null
                                buyDraft = draft
                                activeTab = 2
                                feedbackBanner = "Pre-filled Buy form from Calculator"
                            }
                        )

                        2 -> BuyStockTab(
                            viewModel = viewModel,
                            tranches = tranches,
                            nowMillis = nowMillis,
                            editingTrade = editingBuyTrade,
                            draft = buyDraft,
                            onCancelEdit = { editingBuyTrade = null },
                            onSelectSellTrade = { trade ->
                                editingSellTrade = null
                                preselectedSellTradeId = trade.id
                                activeTab = 3
                            },
                            onBuySuccess = { msg ->
                                editingBuyTrade = null
                                buyDraft = null
                                feedbackBanner = msg
                                activeTab = 0
                            }
                        )

                        3 -> SellStockTab(
                            viewModel = viewModel,
                            tranches = tranches,
                            trades = stockTrades,
                            nowMillis = nowMillis,
                            editingTrade = editingSellTrade,
                            preselectedTradeId = preselectedSellTradeId,
                            onCancelEdit = { editingSellTrade = null },
                            onSelectBuyTranche = { tranche ->
                                editingBuyTrade = null
                                buyDraft = BuyOrderDraft(trancheId = tranche.trancheId)
                                activeTab = 2
                            },
                            onSellSuccess = { msg ->
                                editingSellTrade = null
                                preselectedSellTradeId = null
                                feedbackBanner = msg
                                activeTab = 4
                            }
                        )

                        4 -> TradeLogsTab(
                            viewModel = viewModel,
                            trades = stockTrades,
                            nowMillis = nowMillis,
                            decimalFormat = decimalFormat,
                            onEditBuy = { trade ->
                                editingBuyTrade = trade
                                editingSellTrade = null
                                activeTab = 2
                            },
                            onEditSell = { trade ->
                                editingSellTrade = trade
                                editingBuyTrade = null
                                activeTab = 3
                            },
                            onQuickSell = { trade ->
                                editingSellTrade = null
                                preselectedSellTradeId = trade.id
                                activeTab = 3
                            },
                            onNavigateToBuy = {
                                editingBuyTrade = null
                                activeTab = 2
                            },
                            onTradeDeleted = { msg ->
                                feedbackBanner = msg
                            }
                        )
                    }
                }
            }
        }

        // Transient Feedback Toast Pill cleanly above bottom bar
        AnimatedVisibility(
            visible = feedbackBanner != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 8.dp,
                modifier = Modifier.border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(14.dp)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = BrandGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = feedbackBanner ?: "",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// Wrapper preserved for legacy compatibility
@Composable
fun LogTradeTab(
    viewModel: TrackWiseViewModel,
    onSaveSuccess: () -> Unit
) {
    // Legacy placeholder
}
