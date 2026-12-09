package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.StockTradeEntity
import com.example.ui.theme.*
import java.text.DecimalFormat
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun StockOverviewTab(
    tranches: List<TrancheState>,
    stats: StockPortfolioStats,
    baseCapitals: Map<String, Double>,
    nowMillis: Long,
    decimalFormat: DecimalFormat,
    onBuyFromTranche: (TrancheState) -> Unit,
    onSellTrade: (StockTradeEntity) -> Unit,
    onEditBuyTrade: (StockTradeEntity) -> Unit,
    onOpenCalculator: () -> Unit,
    onUpdateCapitals: (Map<String, Double>) -> Unit
) {
    var showCapitalSettings by remember { mutableStateOf(false) }
    var inspectedTranche by remember { mutableStateOf<TrancheState?>(null) }
    val compactFormat = remember { DecimalFormat("#,##0") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Portfolio Hero KPI Card
        PortfolioHeroCard(
            stats = stats,
            tranches = tranches,
            decimalFormat = decimalFormat,
            compactFormat = compactFormat,
            onOpenCapitalSettings = { showCapitalSettings = true }
        )

        // 2. Interactive 5-Tranche Desk
        TrancheDeskSection(
            tranches = tranches,
            nowMillis = nowMillis,
            decimalFormat = decimalFormat,
            compactFormat = compactFormat,
            onTrancheTap = { tranche ->
                when (tranche.status) {
                    "CASH_AVAILABLE" -> onBuyFromTranche(tranche)
                    "ELIGIBLE_FOR_SELL" -> tranche.activeTrade?.let { onSellTrade(it) }
                    else -> inspectedTranche = tranche
                }
            },
            onEditCapital = { showCapitalSettings = true }
        )

        // 3. Interactive Cumulative Equity Curve Card
        EquityCurveCard(
            stats = stats,
            decimalFormat = decimalFormat,
            onOpenCalculator = onOpenCalculator
        )

        // 4. Top & Bottom Stock Performers Card
        if (stats.stockLeaderboard.isNotEmpty()) {
            TopStocksPerformanceCard(
                leaderboard = stats.stockLeaderboard,
                decimalFormat = decimalFormat
            )
        }

        SafeBottomSpacer(extraBottom = 24.dp, liftWithKeyboard = false)
    }

    if (showCapitalSettings) {
        TrancheCapitalSettingsDialog(
            currentCapitals = baseCapitals,
            onDismiss = { showCapitalSettings = false },
            onSave = { updated ->
                onUpdateCapitals(updated)
                showCapitalSettings = false
            }
        )
    }

    inspectedTranche?.let { tranche ->
        TrancheSettlementDetailDialog(
            tranche = tranche,
            nowMillis = nowMillis,
            decimalFormat = decimalFormat,
            onDismiss = { inspectedTranche = null },
            onEditBuy = { trade ->
                inspectedTranche = null
                onEditBuyTrade(trade)
            },
            onSellNow = { trade ->
                inspectedTranche = null
                onSellTrade(trade)
            }
        )
    }
}

@Composable
private fun PortfolioHeroCard(
    stats: StockPortfolioStats,
    tranches: List<TrancheState>,
    decimalFormat: DecimalFormat,
    compactFormat: DecimalFormat,
    onOpenCapitalSettings: () -> Unit
) {
    val isPositive = stats.totalNetRealizedPnL >= 0.0
    val pnlAccent = if (isPositive) BrandGreen else BrandRose
    val readyCount = tranches.count { it.status == "CASH_AVAILABLE" }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.09f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "TOTAL PORTFOLIO CAPITAL",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "₹${decimalFormat.format(stats.totalCurrentCapital)}",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = pnlAccent.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPositive) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                                    contentDescription = null,
                                    tint = pnlAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${formatSignedCurrency(stats.totalNetRealizedPnL, decimalFormat)} (${if (stats.overallRoiPercent >= 0) "+" else ""}${DecimalFormat("0.00").format(stats.overallRoiPercent)}%)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pnlAccent
                                )
                            }
                        }
                        Text(
                            text = "Net P&L",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                FilledTonalIconButton(
                    onClick = onOpenCapitalSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("stock_capital_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Customize tranche capital",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // 2x2 KPI Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PortfolioKpiTile(
                    label = "Win Rate",
                    value = if (stats.closedTradeCount > 0) "${stats.winRatePercent.roundToInt()}%" else "—",
                    subtitle = "${stats.winCount}W • ${stats.lossCount}L (${stats.closedTradeCount} closed)",
                    accent = if (stats.winRatePercent >= 50.0) BrandGreen else BrandAmber,
                    modifier = Modifier.weight(1f)
                )
                PortfolioKpiTile(
                    label = "Available Cash",
                    value = "₹${compactFormat.format(stats.cashAvailable)}",
                    subtitle = "$readyCount of ${tranches.size} tranches ready",
                    accent = BrandGreen,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PortfolioKpiTile(
                    label = "Deployed Capital",
                    value = "₹${compactFormat.format(stats.capitalDeployed)}",
                    subtitle = "${stats.openTradeCount} open • ${stats.eligibleToSellCount} sellable",
                    accent = BrandViolet,
                    modifier = Modifier.weight(1f)
                )
                PortfolioKpiTile(
                    label = "Charges & Taxes",
                    value = "₹${decimalFormat.format(stats.totalChargesPaid)}",
                    subtitle = if (stats.fundsSettling > 0.0) "₹${compactFormat.format(stats.fundsSettling)} settling" else "All-time deductions",
                    accent = BrandOrange,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PortfolioKpiTile(
    label: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        modifier = modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f),
            shape = RoundedCornerShape(14.dp)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TrancheDeskSection(
    tranches: List<TrancheState>,
    nowMillis: Long,
    decimalFormat: DecimalFormat,
    compactFormat: DecimalFormat,
    onTrancheTap: (TrancheState) -> Unit,
    onEditCapital: () -> Unit
) {
    val readyCount = tranches.count { it.status == "CASH_AVAILABLE" }
    val clearingCount = tranches.count { it.status == "AWAITING_DEMAT_SETTLEMENT" }
    val sellableCount = tranches.count { it.status == "ELIGIBLE_FOR_SELL" }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "5-Tranche Capital Desk",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$readyCount Ready • $clearingCount T+1 Clearing • $sellableCount Sellable",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onEditCapital,
                modifier = Modifier.testTag("tranche_edit_capital_text_btn")
            ) {
                Text("Edit Capital", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        tranches.forEach { tranche ->
            InteractiveTrancheDeskCard(
                tranche = tranche,
                nowMillis = nowMillis,
                decimalFormat = decimalFormat,
                compactFormat = compactFormat,
                onClick = { onTrancheTap(tranche) }
            )
        }
    }
}

@Composable
private fun InteractiveTrancheDeskCard(
    tranche: TrancheState,
    nowMillis: Long,
    decimalFormat: DecimalFormat,
    compactFormat: DecimalFormat,
    onClick: () -> Unit
) {
    val (statusLabel, accentColor, actionLabel) = when (tranche.status) {
        "CASH_AVAILABLE" -> Triple("Cash Ready", BrandGreen, "Tap to Buy")
        "AWAITING_DEMAT_SETTLEMENT" -> Triple("T+1 Clearing", BrandOrange, "View Timer")
        "ELIGIBLE_FOR_SELL" -> Triple("Eligible to Sell", BrandViolet, "Sell Now")
        "FUNDS_SETTLING" -> Triple("Funds Settling", BrandCyan, "View Timer")
        else -> Triple(tranche.status, MaterialTheme.colorScheme.primary, "Inspect")
    }

    val countdownText = when (tranche.status) {
        "AWAITING_DEMAT_SETTLEMENT" -> {
            val dematTime = tranche.dematSettlementTime ?: 0L
            val sellTime = tranche.eligibleSellTime ?: 0L
            if (nowMillis < dematTime) {
                "Demat T+1 in ${formatCountdown(dematTime, nowMillis)}"
            } else {
                "Sell T+2 in ${formatCountdown(sellTime, nowMillis)}"
            }
        }
        "FUNDS_SETTLING" -> {
            val fundsTime = tranche.fundsSettledTime ?: 0L
            "Funds clear in ${formatCountdown(fundsTime, nowMillis)}"
        }
        "ELIGIBLE_FOR_SELL" -> {
            val heldDays = tranche.activeTrade?.let { calculateHoldingDays(it.date) } ?: 0
            "Held ${heldDays}d • Ready for exit"
        }
        else -> "Base ₹${compactFormat.format(tranche.startingCapital)}"
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = accentColor.copy(alpha = 0.25f),
                shape = RoundedCornerShape(16.dp)
            )
            .testTag("tranche_card_${tranche.trancheId.lowercase().replace(" ", "_")}")
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            // Left semantic accent stripe
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Top Row: Tranche Name + Status Badge + Action Hint
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tranche.trancheId,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accentColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = statusLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = actionLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Body Details
                when (tranche.status) {
                    "CASH_AVAILABLE" -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = "₹${decimalFormat.format(tranche.balance)}",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = countdownText,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (tranche.closedTradeCount > 0) {
                                val deltaColor = if (tranche.realizedPnLTotal >= 0) BrandGreen else BrandRose
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatSignedCurrency(tranche.realizedPnLTotal, decimalFormat),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = deltaColor
                                    )
                                    Text(
                                        text = "${tranche.closedTradeCount} closed trade${if (tranche.closedTradeCount == 1) "" else "s"}",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    "AWAITING_DEMAT_SETTLEMENT", "ELIGIBLE_FOR_SELL" -> {
                        val trade = tranche.activeTrade
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${tranche.stockSymbol ?: ""} • ${tranche.quantity ?: 0} qty",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Buy ₹${decimalFormat.format(tranche.buyPrice ?: 0.0)} • ${trade?.exchange ?: "NSE"}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "₹${decimalFormat.format(tranche.currentValue ?: 0.0)}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (tranche.targetPrice != null && tranche.stopLossPrice != null) {
                                    Text(
                                        text = "T: ₹${compactFormat.format(tranche.targetPrice!!)}  SL: ₹${compactFormat.format(tranche.stopLossPrice!!)}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Live Timer Pill
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accentColor.copy(alpha = 0.09f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (tranche.status == "ELIGIBLE_FOR_SELL") Icons.Default.CheckCircle else Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = countdownText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )
                            }
                        }
                    }

                    "FUNDS_SETTLING" -> {
                        val pnl = tranche.netPnL ?: 0.0
                        val pnlCol = if (pnl >= 0) BrandGreen else BrandRose
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Exited ${tranche.stockSymbol ?: ""}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Settling ₹${decimalFormat.format(tranche.balance)}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = formatSignedCurrency(pnl, decimalFormat),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = pnlCol
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = BrandCyan.copy(alpha = 0.1f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = BrandCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = countdownText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandCyan
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EquityCurveCard(
    stats: StockPortfolioStats,
    decimalFormat: DecimalFormat,
    onOpenCalculator: () -> Unit
) {
    val curve = stats.equityCurve
    var selectedIndex by remember(curve) { mutableStateOf(curve.lastIndex.coerceAtLeast(-1)) }
    val selectedPoint = if (selectedIndex in curve.indices) curve[selectedIndex] else null
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Cumulative Equity Curve",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (curve.isEmpty()) "Close your first trade to unlock curve" else "Tap or drag chart to inspect trades",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (curve.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = BrandGreen.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "Peak +₹${DecimalFormat("#,##0").format(stats.peakEquity)}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandGreen,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        if (stats.maxDrawdown > 0.0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = BrandRose.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = "DD -₹${DecimalFormat("#,##0").format(stats.maxDrawdown)}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandRose,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (curve.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShowChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "No closed trades plotted yet",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Plan a setup in Calculator and close trades to track your cumulative P&L curve.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = onOpenCalculator,
                            modifier = Modifier.testTag("equity_empty_open_calc_btn")
                        ) {
                            Text("Open Calculator", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                // Selected trade point callout
                if (selectedPoint != null) {
                    val ptColor = if (selectedPoint.tradePnL >= 0) BrandGreen else BrandRose
                    val cumColor = if (selectedPoint.cumulativePnL >= 0) BrandGreen else BrandRose
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${selectedPoint.stockSymbol} • ${selectedPoint.dateLabel}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Trade #${selectedIndex + 1}: ${formatSignedCurrency(selectedPoint.tradePnL, decimalFormat)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ptColor
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Cumulative",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatSignedCurrency(selectedPoint.cumulativePnL, decimalFormat),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black,
                                    color = cumColor
                                )
                            }
                        }
                    }
                }

                // Canvas Equity Chart
                val finalPositive = (curve.lastOrNull()?.cumulativePnL ?: 0.0) >= 0.0
                val lineColor = if (finalPositive) BrandGreen else BrandRose
                val values = remember(curve) { listOf(0.0) + curve.map { it.cumulativePnL } }
                val minVal = remember(values) { values.minOrNull() ?: 0.0 }
                val maxVal = remember(values) { values.maxOrNull() ?: 0.0 }
                val span = remember(minVal, maxVal) {
                    val raw = maxVal - minVal
                    if (raw < 1.0) 100.0 else raw
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                        .pointerInput(curve) {
                            detectTapGestures { offset ->
                                if (curve.isNotEmpty() && size.width > 0) {
                                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    val idx = (frac * curve.size).roundToInt().coerceIn(1, curve.size) - 1
                                    selectedIndex = idx
                                }
                            }
                        }
                        .pointerInput(curve) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                if (curve.isNotEmpty() && size.width > 0) {
                                    val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    val idx = (frac * curve.size).roundToInt().coerceIn(1, curve.size) - 1
                                    selectedIndex = idx
                                }
                            }
                        }
                ) {
                    val padH = 12.dp.toPx()
                    val padV = 14.dp.toPx()
                    val plotW = (size.width - padH * 2f).coerceAtLeast(1f)
                    val plotH = (size.height - padV * 2f).coerceAtLeast(1f)

                    fun yFor(v: Double): Float {
                        val norm = ((v - minVal) / span).toFloat().coerceIn(0f, 1f)
                        return padV + plotH * (1f - norm)
                    }

                    // Dashed ₹0 Baseline
                    val zeroY = yFor(0.0)
                    drawLine(
                        color = outlineColor,
                        start = Offset(padH, zeroY),
                        end = Offset(size.width - padH, zeroY),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )

                    val stepX = if (values.size > 1) plotW / (values.size - 1).toFloat() else plotW
                    val points = values.mapIndexed { idx, v ->
                        Offset(padH + idx * stepX, yFor(v))
                    }

                    // Gradient area fill
                    val fillPath = Path().apply {
                        moveTo(points.first().x, zeroY)
                        points.forEach { lineTo(it.x, it.y) }
                        lineTo(points.last().x, zeroY)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f)),
                            startY = padV,
                            endY = size.height - padV
                        )
                    )

                    // Curve stroke
                    val strokePath = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        for (i in 1 until points.size) {
                            lineTo(points[i].x, points[i].y)
                        }
                    }
                    drawPath(
                        path = strokePath,
                        color = lineColor,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Data nodes (skipping initial 0 origin for inspection alignment)
                    for (i in 1 until points.size) {
                        val pt = points[i]
                        val isSel = (i - 1) == selectedIndex
                        if (isSel) {
                            drawLine(
                                color = lineColor.copy(alpha = 0.4f),
                                start = Offset(pt.x, padV),
                                end = Offset(pt.x, size.height - padV),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawCircle(color = lineColor.copy(alpha = 0.22f), radius = 10.dp.toPx(), center = pt)
                            drawCircle(color = surfaceColor, radius = 5.5.dp.toPx(), center = pt)
                            drawCircle(color = lineColor, radius = 4.dp.toPx(), center = pt)
                        } else if (points.size <= 20) {
                            drawCircle(color = surfaceColor, radius = 3.5.dp.toPx(), center = pt)
                            drawCircle(color = lineColor, radius = 2.3.dp.toPx(), center = pt)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopStocksPerformanceCard(
    leaderboard: List<StockSymbolPerformance>,
    decimalFormat: DecimalFormat
) {
    val closedOnly = remember(leaderboard) { leaderboard.filter { it.closedTrades > 0 } }
    val bestStock = closedOnly.firstOrNull()
    val worstStock = closedOnly.lastOrNull()?.takeIf { closedOnly.size > 1 && it.netPnL < (bestStock?.netPnL ?: 0.0) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Stock Performance Highlights",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (bestStock != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BrandGreen.copy(alpha = 0.1f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text("TOP PERFORMER", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = BrandGreen)
                            Text(bestStock.symbol, fontSize = 14.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                text = formatSignedCurrency(bestStock.netPnL, decimalFormat),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (bestStock.netPnL >= 0) BrandGreen else BrandRose
                            )
                            Text(
                                text = "${bestStock.closedTrades} closed • ${bestStock.winRatePercent.roundToInt()}% win",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (worstStock != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BrandRose.copy(alpha = 0.1f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text("NEEDS REVIEW", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = BrandRose)
                                Text(worstStock.symbol, fontSize = 14.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    text = formatSignedCurrency(worstStock.netPnL, decimalFormat),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (worstStock.netPnL >= 0) BrandGreen else BrandRose
                                )
                                Text(
                                    text = "${worstStock.closedTrades} closed • ${worstStock.winRatePercent.roundToInt()}% win",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Top tickers breakdown
            leaderboard.take(5).forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.symbol,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${item.totalTrades} trade${if (item.totalTrades == 1) "" else "s"}" +
                                if (item.closedTrades > 0) " • ${item.winRatePercent.roundToInt()}% win rate" else " • Open position",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (item.closedTrades > 0) {
                        val col = if (item.netPnL >= 0) BrandGreen else BrandRose
                        Text(
                            text = formatSignedCurrency(item.netPnL, decimalFormat),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = col
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = BrandOrange.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Active",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandOrange,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                if (idx < minOf(leaderboard.size, 5) - 1) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
                }
            }
        }
    }
}

@Composable
private fun TrancheSettlementDetailDialog(
    tranche: TrancheState,
    nowMillis: Long,
    decimalFormat: DecimalFormat,
    onDismiss: () -> Unit,
    onEditBuy: (StockTradeEntity) -> Unit,
    onSellNow: (StockTradeEntity) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .safeBottomActionBarPadding(extraBottom = 8.dp, liftWithKeyboard = false)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${tranche.trancheId} Settlement Timeline",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = tranche.stockSymbol ?: "Capital Clearing",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                if (tranche.status == "AWAITING_DEMAT_SETTLEMENT" && tranche.activeTrade != null) {
                    val trade = tranche.activeTrade
                    val dematDone = nowMillis >= trade.dematSettlementTime
                    val sellDone = nowMillis >= trade.eligibleSellTime

                    SettlementMilestoneRow(
                        title = "T+1 Demat Settlement (Set GTT)",
                        timeText = formatIstTimestamp(trade.dematSettlementTime),
                        countdown = if (dematDone) "Completed" else formatCountdown(trade.dematSettlementTime, nowMillis),
                        isCompleted = dematDone,
                        accent = BrandOrange
                    )
                    SettlementMilestoneRow(
                        title = "T+2 Eligible for Market Exit",
                        timeText = formatIstTimestamp(trade.eligibleSellTime),
                        countdown = if (sellDone) "Eligible Now" else formatCountdown(trade.eligibleSellTime, nowMillis),
                        isCompleted = sellDone,
                        accent = BrandViolet
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("GTT Reference Levels", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Target (+${trade.targetGainPercent}%)", fontSize = 12.sp, color = BrandGreen)
                                Text("₹${decimalFormat.format(tranche.targetPrice ?: 0.0)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandGreen)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Stop Loss (-${trade.stopLossPercent}%)", fontSize = 12.sp, color = BrandRose)
                                Text("₹${decimalFormat.format(tranche.stopLossPrice ?: 0.0)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandRose)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onEditBuy(trade) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit Buy", fontWeight = FontWeight.Bold)
                        }
                        if (sellDone) {
                            Button(
                                onClick = { onSellNow(trade) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Sell Now", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else if (tranche.status == "FUNDS_SETTLING") {
                    val fundsTime = tranche.fundsSettledTime ?: 0L
                    SettlementMilestoneRow(
                        title = "T+1 Capital Replenishment",
                        timeText = formatIstTimestamp(fundsTime),
                        countdown = formatCountdown(fundsTime, nowMillis),
                        isCompleted = nowMillis >= fundsTime,
                        accent = BrandCyan
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BrandCyan.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Capital Becoming Available", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("₹${decimalFormat.format(tranche.balance)}", fontSize = 15.sp, fontWeight = FontWeight.Black, color = BrandCyan)
                        }
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("Got It", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettlementMilestoneRow(
    title: String,
    timeText: String,
    countdown: String,
    isCompleted: Boolean,
    accent: Color
) {
    val activeColor = if (isCompleted) BrandGreen else accent
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = activeColor.copy(alpha = 0.09f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.Schedule,
                contentDescription = null,
                tint = activeColor,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(timeText, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = countdown,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = activeColor
            )
        }
    }
}

@Composable
fun TrancheCapitalSettingsDialog(
    currentCapitals: Map<String, Double>,
    onDismiss: () -> Unit,
    onSave: (Map<String, Double>) -> Unit
) {
    val inputs = remember(currentCapitals) {
        mutableStateMapOf<String, String>().apply {
            DEFAULT_TRANCHE_IDS.forEach { id ->
                val value = currentCapitals[id] ?: DEFAULT_TRANCHE_CAPITAL
                put(id, if (value % 1.0 == 0.0) value.toLong().toString() else value.toString())
            }
        }
    }
    var uniformStr by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .safeBottomActionBarPadding(extraBottom = 8.dp, liftWithKeyboard = true)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Customize Tranche Capital",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "Set starting capital for each tranche (min ₹1,000)",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // Quick Apply All Presets
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Quick Apply to All 5 Tranches",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("10K" to 10000L, "25K" to 25000L, "50K" to 50000L, "1L" to 100000L).forEach { (label, amount) ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    uniformStr = amount.toString()
                                    DEFAULT_TRANCHE_IDS.forEach { id -> inputs[id] = amount.toString() }
                                },
                                label = { Text("₹$label", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = uniformStr,
                            onValueChange = { uniformStr = it },
                            label = { Text("Custom amount for all (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                val parsed = uniformStr.toDoubleOrNull()
                                if (parsed != null && parsed >= 1000.0) {
                                    DEFAULT_TRANCHE_IDS.forEach { id ->
                                        inputs[id] = if (parsed % 1.0 == 0.0) parsed.toLong().toString() else parsed.toString()
                                    }
                                }
                            },
                            modifier = Modifier.heightIn(min = 52.dp)
                        ) {
                            Text("Apply", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))

                DEFAULT_TRANCHE_IDS.forEach { id ->
                    OutlinedTextField(
                        value = inputs[id] ?: "",
                        onValueChange = { inputs[id] = it },
                        label = { Text("$id Starting Capital (₹)") },
                        leadingIcon = { Icon(Icons.Default.CurrencyRupee, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                val parsedMap = DEFAULT_TRANCHE_IDS.associateWith { id ->
                    inputs[id]?.toDoubleOrNull() ?: 0.0
                }
                val isValid = parsedMap.values.all { it >= 1000.0 }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onSave(parsedMap) },
                        enabled = isValid,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("save_tranche_capitals_btn")
                    ) {
                        Text("Save Capital", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
