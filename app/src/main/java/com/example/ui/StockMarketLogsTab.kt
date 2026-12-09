package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StockTradeEntity
import com.example.ui.theme.*
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class TradeLogFilter(val label: String) {
    ALL("All"),
    OPEN("Open"),
    CLOSED("Closed"),
    WINS("Wins"),
    LOSSES("Losses")
}

@Composable
fun TradeLogsTab(
    viewModel: TrackWiseViewModel,
    trades: List<StockTradeEntity>,
    nowMillis: Long,
    decimalFormat: DecimalFormat,
    onEditBuy: (StockTradeEntity) -> Unit = {},
    onEditSell: (StockTradeEntity) -> Unit = {},
    onQuickSell: (StockTradeEntity) -> Unit = {},
    onNavigateToBuy: () -> Unit = {},
    onTradeDeleted: (String) -> Unit = {}
) {
    var logsSubTab by remember { mutableStateOf(0) } // 0: Day, 1: Month, 2: Year
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(TradeLogFilter.ALL) }
    var pendingDeleteTrade by remember { mutableStateOf<StockTradeEntity?>(null) }
    val companyMap = remember { indianStocks.toMap() }

    val filteredTrades = remember(trades, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase(Locale.US)
        trades.filter { trade ->
            val pnl = trade.netRealizedPnL ?: trade.netProfit
            val matchesFilter = when (activeFilter) {
                TradeLogFilter.ALL -> true
                TradeLogFilter.OPEN -> !trade.isClosed
                TradeLogFilter.CLOSED -> trade.isClosed
                TradeLogFilter.WINS -> trade.isClosed && pnl > 0.0
                TradeLogFilter.LOSSES -> trade.isClosed && pnl < 0.0
            }
            val matchesQuery = if (q.isEmpty()) true else {
                val company = companyMap[trade.stockName.uppercase(Locale.US)] ?: ""
                trade.stockName.lowercase(Locale.US).contains(q) ||
                    company.lowercase(Locale.US).contains(q) ||
                    trade.trancheId.lowercase(Locale.US).contains(q) ||
                    (trade.exitReason?.lowercase(Locale.US)?.contains(q) == true) ||
                    trade.date.contains(q)
            }
            matchesFilter && matchesQuery
        }.sortedWith(compareByDescending<StockTradeEntity> { it.date }.thenByDescending { it.sellDate ?: "" })
    }

    val openCount = remember(trades) { trades.count { !it.isClosed } }
    val closedCount = remember(trades) { trades.count { it.isClosed } }
    val winsCount = remember(trades) { trades.count { it.isClosed && (it.netRealizedPnL ?: it.netProfit) > 0.0 } }
    val lossesCount = remember(trades) { trades.count { it.isClosed && (it.netRealizedPnL ?: it.netProfit) < 0.0 } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Day / Month / Year Segmented Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                .padding(4.dp)
        ) {
            listOf("Day", "Month", "Year").forEachIndexed { index, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (logsSubTab == index) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { logsSubTab = index }
                        .padding(vertical = 9.dp)
                        .testTag("logs_period_${label.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (logsSubTab == index) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (trades.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "No trade logs yet",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Use the Buy tab to log your first NSE or BSE delivery trade with automated T+1/T+2 tracking.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onNavigateToBuy,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("logs_empty_buy_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Log First Trade", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search stock, tranche, or exit reason...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(19.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("logs_search_input")
            )

            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TradeLogFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        TradeLogFilter.ALL -> trades.size
                        TradeLogFilter.OPEN -> openCount
                        TradeLogFilter.CLOSED -> closedCount
                        TradeLogFilter.WINS -> winsCount
                        TradeLogFilter.LOSSES -> lossesCount
                    }
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = {
                            Text(
                                text = "${filter.label} ($count)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        modifier = Modifier.testTag("logs_filter_${filter.name.lowercase()}")
                    )
                }
            }

            // Filtered Summary Strip
            if (filteredTrades.isNotEmpty()) {
                val closedFiltered = filteredTrades.filter { it.isClosed }
                val filteredNet = closedFiltered.sumOf { it.netRealizedPnL ?: it.netProfit }
                val filteredCharges = closedFiltered.sumOf { it.deductions ?: it.taxAmount }
                val netColor = if (filteredNet >= 0.0) BrandGreen else BrandRose

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${filteredTrades.size} trade${if (filteredTrades.size == 1) "" else "s"} • Fees ₹${decimalFormat.format(filteredCharges)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Net ${formatSignedCurrency(filteredNet, decimalFormat)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = netColor
                        )
                    }
                }
            }

            if (filteredTrades.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No matching trades found",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = {
                            searchQuery = ""
                            activeFilter = TradeLogFilter.ALL
                        }) {
                            Text("Reset Search & Filters", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.weight(1f)) {
                    when (logsSubTab) {
                        0 -> DailyTradeCardsList(
                            trades = filteredTrades,
                            nowMillis = nowMillis,
                            decimalFormat = decimalFormat,
                            onEditBuy = onEditBuy,
                            onEditSell = onEditSell,
                            onQuickSell = onQuickSell,
                            onRequestDelete = { pendingDeleteTrade = it }
                        )
                        1 -> ExpandablePeriodLogsList(
                            trades = filteredTrades,
                            isYearly = false,
                            nowMillis = nowMillis,
                            decimalFormat = decimalFormat,
                            onEditBuy = onEditBuy,
                            onEditSell = onEditSell,
                            onQuickSell = onQuickSell,
                            onRequestDelete = { pendingDeleteTrade = it }
                        )
                        2 -> ExpandablePeriodLogsList(
                            trades = filteredTrades,
                            isYearly = true,
                            nowMillis = nowMillis,
                            decimalFormat = decimalFormat,
                            onEditBuy = onEditBuy,
                            onEditSell = onEditSell,
                            onQuickSell = onQuickSell,
                            onRequestDelete = { pendingDeleteTrade = it }
                        )
                    }
                }
            }
        }
    }

    // Delete Confirmation Dialog
    pendingDeleteTrade?.let { trade ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTrade = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = BrandRose
                )
            },
            title = {
                Text(
                    text = "Delete Trade Log?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Remove ${trade.stockName} (${trade.trancheId}) logged on ${trade.date}? This will immediately recalculate your tranche balance and portfolio stats."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteStockTrade(trade.id)
                        onTradeDeleted("Deleted ${trade.stockName} (${trade.trancheId})")
                        pendingDeleteTrade = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandRose),
                    modifier = Modifier.testTag("confirm_delete_trade_btn")
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTrade = null }) {
                    Text("Cancel", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun DailyTradeCardsList(
    trades: List<StockTradeEntity>,
    nowMillis: Long,
    decimalFormat: DecimalFormat,
    onEditBuy: (StockTradeEntity) -> Unit,
    onEditSell: (StockTradeEntity) -> Unit,
    onQuickSell: (StockTradeEntity) -> Unit,
    onRequestDelete: (StockTradeEntity) -> Unit
) {
    val grouped = remember(trades) {
        trades.groupBy { it.date }.toList().sortedByDescending { it.first }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = rememberSafeBottomPadding(extraBottom = 24.dp, liftWithKeyboard = false))
    ) {
        grouped.forEach { (date, dailyTrades) ->
            item(key = "header_$date") {
                val dailyClosedNet = dailyTrades.filter { it.isClosed }.sumOf { it.netRealizedPnL ?: it.netProfit }
                val hasClosed = dailyTrades.any { it.isClosed }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = date,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = "${dailyTrades.size} trade${if (dailyTrades.size == 1) "" else "s"}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (hasClosed) {
                        val col = if (dailyClosedNet >= 0.0) BrandGreen else BrandRose
                        Text(
                            text = "Day Net: ${formatSignedCurrency(dailyClosedNet, decimalFormat)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = col
                        )
                    }
                }
            }

            items(dailyTrades, key = { it.id }) { trade ->
                TradeLogItemCard(
                    trade = trade,
                    nowMillis = nowMillis,
                    decimalFormat = decimalFormat,
                    onEditBuy = onEditBuy,
                    onEditSell = onEditSell,
                    onQuickSell = onQuickSell,
                    onRequestDelete = onRequestDelete
                )
            }
        }
    }
}

@Composable
private fun TradeLogItemCard(
    trade: StockTradeEntity,
    nowMillis: Long,
    decimalFormat: DecimalFormat,
    onEditBuy: (StockTradeEntity) -> Unit,
    onEditSell: (StockTradeEntity) -> Unit,
    onQuickSell: (StockTradeEntity) -> Unit,
    onRequestDelete: (StockTradeEntity) -> Unit
) {
    val netPnL = trade.netRealizedPnL ?: trade.netProfit
    val invested = trade.buyPrice * trade.quantity
    val roiPercent = if (invested > 0.0) (netPnL / invested) * 100.0 else 0.0
    val isEligibleSell = !trade.isClosed && nowMillis >= trade.eligibleSellTime
    val charges = trade.deductions ?: trade.taxAmount

    val (statusLabel, statusColor) = when {
        trade.isClosed && netPnL >= 0.0 -> "Closed • Win" to BrandGreen
        trade.isClosed -> "Closed • Loss" to BrandRose
        isEligibleSell -> "Ready to Sell" to BrandViolet
        else -> "T+1 Clearing" to BrandOrange
    }

    val tgtPrice = trade.buyPrice * (1.0 + (trade.targetGainPercent / 100.0))
    val slPrice = trade.buyPrice * (1.0 - (trade.stopLossPercent / 100.0))
    val expProfit = invested * (trade.targetGainPercent / 100.0)
    val maxLoss = invested * (trade.stopLossPercent / 100.0)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = statusColor.copy(alpha = 0.22f),
                shape = RoundedCornerShape(16.dp)
            )
            .testTag("trade_log_card_${trade.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row: Symbol + Exchange + Tranche + Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = trade.stockName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = trade.exchange,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = trade.trancheId,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = statusLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Price & Outcome Metrics Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (trade.isClosed && trade.sellPrice != null) {
                        Text(
                            text = "₹${decimalFormat.format(trade.buyPrice)}  →  ₹${decimalFormat.format(trade.sellPrice)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            text = "Buy ₹${decimalFormat.format(trade.buyPrice)} × ${trade.quantity} shares",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = if (trade.isClosed) {
                            "${trade.quantity} qty • Invested ₹${decimalFormat.format(invested)} • Fees ₹${decimalFormat.format(charges)}"
                        } else {
                            "Invested ₹${decimalFormat.format(invested)} • " +
                                if (isEligibleSell) "Eligible for exit" else "Sell in ${formatCountdown(trade.eligibleSellTime, nowMillis)}"
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (trade.isClosed) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatSignedCurrency(netPnL, decimalFormat),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            color = statusColor
                        )
                        Text(
                            text = "${if (roiPercent >= 0) "+" else ""}${DecimalFormat("0.00").format(roiPercent)}% ROI",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                }
            }

            // Target / SL / Exit Reason Sub-card
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "Tgt ₹${decimalFormat.format(tgtPrice)} (+${trade.targetGainPercent}%)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandGreen
                        )
                        Text(
                            text = "SL ₹${decimalFormat.format(slPrice)} (-${trade.stopLossPercent}%)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandRose
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "Exp. Profit ₹${decimalFormat.format(expProfit)}",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Max Risk ₹${decimalFormat.format(maxLoss)}",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (trade.isClosed && !trade.exitReason.isNullOrBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = "Exit: ${trade.exitReason}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!trade.sellDate.isNullOrBlank()) {
                                Text(
                                    text = trade.sellDate.take(10),
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Action Row (Quick Sell + Edit + Safe Delete)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEligibleSell) {
                    Button(
                        onClick = { onQuickSell(trade) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandViolet),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("log_quick_sell_btn_${trade.id}")
                    ) {
                        Icon(Icons.Default.Sell, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Quick Sell", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = { if (trade.isClosed) onEditSell(trade) else onEditBuy(trade) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .testTag("log_edit_btn_${trade.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (trade.isClosed) "Edit Sell" else "Edit Buy", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                IconButton(
                    onClick = { onRequestDelete(trade) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("log_delete_btn_${trade.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete trade",
                        tint = BrandRose
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandablePeriodLogsList(
    trades: List<StockTradeEntity>,
    isYearly: Boolean,
    nowMillis: Long,
    decimalFormat: DecimalFormat,
    onEditBuy: (StockTradeEntity) -> Unit,
    onEditSell: (StockTradeEntity) -> Unit,
    onQuickSell: (StockTradeEntity) -> Unit,
    onRequestDelete: (StockTradeEntity) -> Unit
) {
    val grouped = remember(trades, isYearly) {
        trades.groupBy {
            val len = if (isYearly) 4 else 7
            if (it.date.length >= len) it.date.substring(0, len) else "Unknown"
        }.toList().sortedByDescending { it.first }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = rememberSafeBottomPadding(extraBottom = 24.dp, liftWithKeyboard = false))
    ) {
        items(grouped, key = { it.first }) { (periodKey, periodTrades) ->
            var expanded by remember(periodKey) { mutableStateOf(false) }

            val closedTrades = periodTrades.filter { it.isClosed }
            val openTrades = periodTrades.filter { !it.isClosed }
            val wins = closedTrades.count { (it.netRealizedPnL ?: it.netProfit) > 0.0 }
            val winRate = if (closedTrades.isNotEmpty()) (wins.toDouble() / closedTrades.size) * 100.0 else 0.0
            val totalProfit = closedTrades.sumOf {
                val v = it.netRealizedPnL ?: it.netProfit
                if (v > 0.0) v else 0.0
            }
            val totalLoss = closedTrades.sumOf {
                val v = it.netRealizedPnL ?: it.netProfit
                if (v < 0.0) abs(v) else 0.0
            }
            val totalTax = closedTrades.sumOf { it.deductions ?: it.taxAmount }
            val netProfit = closedTrades.sumOf { it.netRealizedPnL ?: it.netProfit }
            val bestStockEntry = closedTrades
                .groupBy { it.stockName }
                .mapValues { (_, list) -> list.sumOf { it.netRealizedPnL ?: it.netProfit } }
                .maxByOrNull { it.value }

            val formattedTitle = remember(periodKey, isYearly) {
                if (isYearly) {
                    "Year $periodKey"
                } else {
                    try {
                        val sdfIn = SimpleDateFormat("yyyy-MM", Locale.US)
                        val sdfOut = SimpleDateFormat("MMMM yyyy", Locale.US)
                        sdfOut.format(sdfIn.parse(periodKey) ?: Date())
                    } catch (_: Exception) {
                        periodKey
                    }
                }
            }

            Card(
                onClick = { expanded = !expanded },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = formattedTitle,
                                fontWeight = FontWeight.Black,
                                fontSize = if (isYearly) 18.sp else 16.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${closedTrades.size} closed • ${openTrades.size} open",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (closedTrades.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = (if (winRate >= 50.0) BrandGreen else BrandAmber).copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "${winRate.roundToInt()}% Win",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (winRate >= 50.0) BrandGreen else BrandAmber,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (expanded) "Collapse" else "Expand",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Win Rate Bar
                    if (closedTrades.isNotEmpty()) {
                        LinearProgressIndicator(
                            progress = { (winRate / 100.0).toFloat().coerceIn(0f, 1f) },
                            color = if (winRate >= 50.0) BrandGreen else BrandAmber,
                            trackColor = BrandRose.copy(alpha = 0.2f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    }

                    // Profit / Loss / Fees Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Profits", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("₹${decimalFormat.format(totalProfit)}", color = BrandGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Column {
                            Text("Losses", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("₹${decimalFormat.format(totalLoss)}", color = BrandRose, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Charges & Tax", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("₹${decimalFormat.format(totalTax)}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }

                    // Best Stock Highlight
                    if (bestStockEntry != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Top Stock", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${bestStockEntry.key} (${formatSignedCurrency(bestStockEntry.value, decimalFormat)})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (bestStockEntry.value >= 0) BrandGreen else BrandRose
                            )
                        }
                    }

                    // Net Period Performance Banner
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (netProfit >= 0.0) BrandGreen.copy(alpha = 0.12f) else BrandRose.copy(alpha = 0.12f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isYearly) "Net Year Performance" else "Net Month Balance",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = formatSignedCurrency(netProfit, decimalFormat),
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            color = if (netProfit >= 0.0) BrandGreen else BrandRose
                        )
                    }

                    // Expandable Trades List
                    AnimatedVisibility(visible = expanded) {
                        Column(
                            modifier = Modifier.padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                            periodTrades.forEach { trade ->
                                TradeLogItemCard(
                                    trade = trade,
                                    nowMillis = nowMillis,
                                    decimalFormat = decimalFormat,
                                    onEditBuy = onEditBuy,
                                    onEditSell = onEditSell,
                                    onQuickSell = onQuickSell,
                                    onRequestDelete = onRequestDelete
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
