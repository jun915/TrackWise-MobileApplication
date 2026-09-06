package com.example.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StockTradeEntity
import com.example.receiver.ReminderReceiver
import com.example.ui.theme.*
import com.example.utils.TrackWiseUtils
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.floor

data class TrancheState(
    val trancheId: String,
    val status: String, // "CASH_AVAILABLE", "AWAITING_DEMAT_SETTLEMENT", "FUNDS_SETTLING", "ELIGIBLE_FOR_SELL"
    val stockSymbol: String?,
    val buyPrice: Double?,
    val quantity: Int?,
    val currentValue: Double?,
    val netPnL: Double?,
    val balance: Double,
    val activeTrade: StockTradeEntity?,
    val dematSettlementTime: Long?,
    val eligibleSellTime: Long?,
    val fundsSettledTime: Long?
)

fun isTradingDay(cal: Calendar): Boolean {
    val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
    if (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY) {
        return false
    }
    val month = cal.get(Calendar.MONTH) + 1
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val year = cal.get(Calendar.YEAR)
    val dateStr = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    
    val holidays = setOf(
        "2026-01-26", // Republic Day
        "2026-03-06", // Mahashivratri
        "2026-03-14", // Holi
        "2026-04-03", // Good Friday
        "2026-04-14", // Dr. Ambedkar Jayanti
        "2026-05-01", // Maharashtra Day
        "2026-05-27", // Id-ul-Zuha (Bakri Id)
        "2026-07-28", // Moharram
        "2026-08-15", // Independence Day
        "2026-09-17", // Ganesh Chaturthi
        "2026-10-02", // Mahatma Gandhi Jayanti
        "2026-10-23", // Dussehra
        "2026-11-12", // Diwali
        "2026-11-27", // Guru Nanak Jayanti
        "2026-12-25"  // Christmas
    )
    return !holidays.contains(dateStr)
}

fun addTradingDays(startDate: Date, days: Int): Date {
    val cal = Calendar.getInstance()
    cal.time = startDate
    var count = 0
    while (count < days) {
        cal.add(Calendar.DAY_OF_YEAR, 1)
        if (isTradingDay(cal)) {
            count++
        }
    }
    return cal.time
}

fun scheduleStockAlert(context: Context, title: String, message: String, triggerTimeMillis: Long) {
    if (triggerTimeMillis <= System.currentTimeMillis()) return
    
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, ReminderReceiver::class.java).apply {
        action = "com.example.action.TRIGGER_STOCK_ALERT"
        putExtra("title", title)
        putExtra("message", message)
        putExtra("notification_id", (triggerTimeMillis % Integer.MAX_VALUE).toInt())
    }
    
    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    } else {
        PendingIntent.FLAG_UPDATE_CURRENT
    }
    
    val pendingIntent = PendingIntent.getBroadcast(
        context, 
        (triggerTimeMillis % Integer.MAX_VALUE).toInt(), 
        intent, 
        flags
    )
    
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTimeMillis, pendingIntent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTimeMillis, pendingIntent)
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

fun getTrancheState(trancheId: String, trades: List<StockTradeEntity>): TrancheState {
    val trancheTrades = trades.filter { it.trancheId == trancheId }
    val activeTrade = trancheTrades.firstOrNull { !it.isClosed }
    val closedTrades = trancheTrades.filter { it.isClosed }
    
    val totalClosedPnL = closedTrades.sumOf { it.netRealizedPnL ?: 0.0 }
    val currentBalance = 10000.0 + totalClosedPnL
    val currentTime = System.currentTimeMillis()
    
    if (activeTrade != null) {
        val isEligibleSell = currentTime >= activeTrade.eligibleSellTime
        val status = if (isEligibleSell) "ELIGIBLE_FOR_SELL" else "AWAITING_DEMAT_SETTLEMENT"
        
        return TrancheState(
            trancheId = trancheId,
            status = status,
            stockSymbol = activeTrade.stockName,
            buyPrice = activeTrade.buyPrice,
            quantity = activeTrade.quantity,
            currentValue = activeTrade.buyPrice * activeTrade.quantity,
            netPnL = null,
            balance = currentBalance,
            activeTrade = activeTrade,
            dematSettlementTime = activeTrade.dematSettlementTime,
            eligibleSellTime = activeTrade.eligibleSellTime,
            fundsSettledTime = null
        )
    } else {
        val lastClosedTrade = closedTrades.maxByOrNull { it.fundsSettledTime ?: 0L }
        if (lastClosedTrade != null && lastClosedTrade.fundsSettledTime != null && currentTime < lastClosedTrade.fundsSettledTime) {
            return TrancheState(
                trancheId = trancheId,
                status = "FUNDS_SETTLING",
                stockSymbol = lastClosedTrade.stockName,
                buyPrice = lastClosedTrade.buyPrice,
                quantity = lastClosedTrade.quantity,
                currentValue = null,
                netPnL = lastClosedTrade.netRealizedPnL,
                balance = currentBalance - (lastClosedTrade.netRealizedPnL ?: 0.0),
                activeTrade = null,
                dematSettlementTime = null,
                eligibleSellTime = null,
                fundsSettledTime = lastClosedTrade.fundsSettledTime
            )
        } else {
            return TrancheState(
                trancheId = trancheId,
                status = "CASH_AVAILABLE",
                stockSymbol = null,
                buyPrice = null,
                quantity = null,
                currentValue = null,
                netPnL = null,
                balance = currentBalance,
                activeTrade = null,
                dematSettlementTime = null,
                eligibleSellTime = null,
                fundsSettledTime = null
            )
        }
    }
}

val indianStocks = listOf(
    "RELIANCE" to "Reliance Industries Ltd.",
    "TCS" to "Tata Consultancy Services Ltd.",
    "HDFCBANK" to "HDFC Bank Ltd.",
    "INFY" to "Infosys Ltd.",
    "ICICIBANK" to "ICICI Bank Ltd.",
    "HINDUNILVR" to "Hindustan Unilever Ltd.",
    "ITC" to "ITC Ltd.",
    "SBIN" to "State Bank of India",
    "BHARTIARTL" to "Bharti Airtel Ltd.",
    "L&T" to "Larsen & Toubro Ltd.",
    "BAJFINANCE" to "Bajaj Finance Ltd.",
    "KOTAKBANK" to "Kotak Mahindra Bank Ltd.",
    "HCLTECH" to "HCL Technologies Ltd.",
    "AXISBANK" to "Axis Bank Ltd.",
    "ASIANPAINT" to "Asian Paints Ltd.",
    "MARUTI" to "Maruti Suzuki India Ltd.",
    "SUNPHARMA" to "Sun Pharmaceutical Industries Ltd.",
    "TITAN" to "Titan Company Ltd.",
    "ULTRACEMCO" to "UltraTech Cement Ltd.",
    "WIPRO" to "Wipro Ltd.",
    "NTPC" to "NTPC Ltd.",
    "ONGC" to "Oil & Natural Gas Corporation Ltd.",
    "ADANIENT" to "Adani Enterprises Ltd.",
    "ADANIPORTS" to "Adani Ports & SEZ Ltd.",
    "JSWSTEEL" to "JSW Steel Ltd.",
    "POWERGRID" to "Power Grid Corporation of India Ltd.",
    "TATASTEEL" to "Tata Steel Ltd.",
    "TATAMOTORS" to "Tata Motors Ltd.",
    "M&M" to "Mahindra & Mahindra Ltd.",
    "INDUSINDBK" to "IndusInd Bank Ltd.",
    "BAJAJFINSV" to "Bajaj Finserv Ltd.",
    "NESTLEIND" to "Nestle India Ltd.",
    "GRASIM" to "Grasim Industries Ltd.",
    "HINDALCO" to "Hindalco Industries Ltd.",
    "TECHM" to "Tech Mahindra Ltd.",
    "CIPLA" to "Cipla Ltd.",
    "EICHERMOT" to "Eicher Motors Ltd.",
    "BRITANNIA" to "Britannia Industries Ltd.",
    "BPCL" to "Bharat Petroleum Corporation Ltd.",
    "COALINDIA" to "Coal India Ltd.",
    "APOLLOHOSP" to "Apollo Hospitals Enterprise Ltd.",
    "DIVISLAB" to "Divi's Laboratories Ltd.",
    "HEROMOTOCO" to "Hero MotoCorp Ltd.",
    "BAJAJ-AUTO" to "Bajaj Auto Ltd.",
    "DRREDDY" to "Dr. Reddy's Laboratories Ltd.",
    "SBILIFE" to "SBI Life Insurance Company Ltd.",
    "HDFCLIFE" to "HDFC Life Insurance Company Ltd.",
    "TATAPOWER" to "Tata Power Co. Ltd.",
    "IRFC" to "Indian Railway Finance Corp",
    "IREDA" to "Indian Renewable Energy Development Agency",
    "JIOFIN" to "Jio Financial Services",
    "ZOMATO" to "Zomato Ltd.",
    "PAYTM" to "One97 Communications Ltd. (Paytm)",
    "HAL" to "Hindustan Aeronautics Ltd.",
    "BEL" to "Bharat Electronics Ltd.",
    "NHPC" to "NHPC Ltd.",
    "SJVN" to "SJVN Ltd.",
    "IRCTC" to "Indian Railway Catering & Tourism Corp",
    "PFC" to "Power Finance Corporation",
    "REC" to "REC Ltd.",
    "MRF" to "MRF Ltd.",
    "TATACOMM" to "Tata Communications Ltd.",
    "TATACONSUM" to "Tata Consumer Products Ltd.",
    "RVNL" to "Rail Vikas Nigam Ltd.",
    "IRCON" to "Ircon International Ltd."
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockMarketScreen(
    viewModel: TrackWiseViewModel,
    onBack: () -> Unit = {}
) {
    var activeTab by remember { mutableStateOf(0) } // 0: Calculator, 1: Buy, 2: Sell, 3: Logs
    var editingBuyTrade by remember { mutableStateOf<StockTradeEntity?>(null) }
    var editingSellTrade by remember { mutableStateOf<StockTradeEntity?>(null) }
    val decimalFormat = remember { DecimalFormat("#,##0.00") }

    // Hoisted Calculator State to prevent clearing when switching tabs
    var currentPriceStr by rememberSaveable { mutableStateOf("") }
    var amountAvailableStr by rememberSaveable { mutableStateOf("10000") }
    var targetSellingPercentStr by rememberSaveable { mutableStateOf("3.0") }
    var stopLossPercentStr by rememberSaveable { mutableStateOf("1.5") }

    Scaffold { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = (paddingValues.calculateTopPadding() - 16.dp).coerceAtLeast(0.dp),
                    bottom = paddingValues.calculateBottomPadding(),
                    start = paddingValues.calculateStartPadding(LayoutDirection.Ltr),
                    end = paddingValues.calculateEndPadding(LayoutDirection.Ltr)
                )
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Main Top Tabs matching the Rest of the App's Segmented Style
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Calculator", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                    icon = { Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Buy", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                    icon = { Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = { Text("Sell", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                    icon = { Icon(Icons.Default.TrendingDown, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = activeTab == 3,
                    onClick = { activeTab = 3 },
                    text = { Text("Logs", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                    icon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (activeTab) {
                    0 -> StockCalculatorTab(
                        decimalFormat = decimalFormat,
                        currentPriceStr = currentPriceStr,
                        onCurrentPriceChange = { currentPriceStr = it },
                        amountAvailableStr = amountAvailableStr,
                        onAmountAvailableChange = { amountAvailableStr = it },
                        targetSellingPercentStr = targetSellingPercentStr,
                        onTargetSellingPercentChange = { targetSellingPercentStr = it },
                        stopLossPercentStr = stopLossPercentStr,
                        onStopLossPercentChange = { stopLossPercentStr = it }
                    )
                    1 -> BuyStockTab(
                        viewModel = viewModel,
                        editingTrade = editingBuyTrade,
                        onCancelEdit = { editingBuyTrade = null }
                    ) {
                        editingBuyTrade = null
                        activeTab = 3
                    }
                    2 -> SellStockTab(
                        viewModel = viewModel,
                        editingTrade = editingSellTrade,
                        onCancelEdit = { editingSellTrade = null }
                    ) {
                        editingSellTrade = null
                        activeTab = 3
                    }
                    3 -> TradeLogsTab(
                        viewModel = viewModel,
                        decimalFormat = decimalFormat,
                        onEditBuy = { trade ->
                            editingBuyTrade = trade
                            editingSellTrade = null
                            activeTab = 1
                        },
                        onEditSell = { trade ->
                            editingSellTrade = trade
                            editingBuyTrade = null
                            activeTab = 2
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun StockCalculatorTab(
    decimalFormat: DecimalFormat,
    currentPriceStr: String,
    onCurrentPriceChange: (String) -> Unit,
    amountAvailableStr: String,
    onAmountAvailableChange: (String) -> Unit,
    targetSellingPercentStr: String,
    onTargetSellingPercentChange: (String) -> Unit,
    stopLossPercentStr: String,
    onStopLossPercentChange: (String) -> Unit
) {
    val currentPrice = currentPriceStr.toDoubleOrNull() ?: 0.0
    val amountAvailable = amountAvailableStr.toDoubleOrNull() ?: 0.0
    val targetPercent = targetSellingPercentStr.toDoubleOrNull() ?: 3.0
    val stopLossPercent = stopLossPercentStr.toDoubleOrNull() ?: 1.5

    // Calculation Logic
    val stocksCanBuy = if (currentPrice > 0) floor(amountAvailable / currentPrice).toInt() else 0
    val totalBuyingPrice = stocksCanBuy * currentPrice
    val stopLossValue = currentPrice * (stopLossPercent / 100.0)
    val totalLossRisk = stocksCanBuy * stopLossValue
    val sellingPricePerStock = currentPrice * (1.0 + (targetPercent / 100.0))
    val totalSellingPrice = stocksCanBuy * sellingPricePerStock
    val totalProfitExpected = totalSellingPrice - totalBuyingPrice

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Form Fields Container Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Calculator Inputs 📊",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = currentPriceStr,
                    onValueChange = onCurrentPriceChange,
                    label = { Text("Current Stock Price (₹)") },
                    placeholder = { Text("e.g. 150.0") },
                    leadingIcon = { Icon(Icons.Default.CurrencyRupee, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = amountAvailableStr,
                    onValueChange = onAmountAvailableChange,
                    label = { Text("Amount Available (₹)") },
                    placeholder = { Text("e.g. 10000.0") },
                    leadingIcon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = targetSellingPercentStr,
                        onValueChange = onTargetSellingPercentChange,
                        label = { Text("Target Selling (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = stopLossPercentStr,
                        onValueChange = onStopLossPercentChange,
                        label = { Text("Stop Loss (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }
        }

        // Calculations Results Card
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Projections & Metrics ⚡",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )

                // Stocks to Buy
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Stocks You Can Buy",
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                    Text(
                        text = "$stocksCanBuy",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Divider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f))

                // Buying Details
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Buying Price (Per Stock)",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        Text(
                            text = "₹${decimalFormat.format(currentPrice)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Total Buying Price",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        Text(
                            text = "₹${decimalFormat.format(totalBuyingPrice)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Divider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f))

                // Selling Details
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Selling Price (Per Stock)",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        Text(
                            text = "₹${decimalFormat.format(sellingPricePerStock)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Expected Profit",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        Text(
                            text = "+₹${decimalFormat.format(totalProfitExpected)}",
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                            color = BrandGreen
                        )
                    }
                }

                Divider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f))

                // Risk Details
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Stop Loss Per Stock",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        Text(
                            text = "₹${decimalFormat.format(currentPrice - stopLossValue)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Max Loss Risk",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        Text(
                            text = "-₹${decimalFormat.format(totalLossRisk)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = BrandRose
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TrancheStatusDashboard(trades: List<StockTradeEntity>) {
    val tranches = remember(trades) {
        listOf("Tranche 1", "Tranche 2", "Tranche 3", "Tranche 4", "Tranche 5").map { id ->
            getTrancheState(id, trades)
        }
    }
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Tranche Status Summary Dashboard 🏢",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            tranches.forEach { tranche ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .width(160.dp)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = tranche.trancheId,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        
                        val (statusText, statusBg, statusTextCol) = when (tranche.status) {
                            "CASH_AVAILABLE" -> Triple("Cash Available", BrandGreen.copy(alpha = 0.12f), BrandGreen)
                            "AWAITING_DEMAT_SETTLEMENT" -> Triple("T+1 Clearing", BrandOrange.copy(alpha = 0.12f), BrandOrange)
                            "ELIGIBLE_FOR_SELL" -> Triple("Eligible Sell", BrandViolet.copy(alpha = 0.12f), BrandViolet)
                            "FUNDS_SETTLING" -> Triple("Funds Settling", MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), MaterialTheme.colorScheme.primary)
                            else -> Triple(tranche.status, Color.Gray.copy(alpha = 0.12f), Color.Gray)
                        }
                        
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(statusBg)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = statusText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = statusTextCol
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(2.dp))
                        
                        if (tranche.status == "CASH_AVAILABLE") {
                            Text(
                                text = "Balance: ₹${DecimalFormat("#,##0").format(tranche.balance)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.Gray
                            )
                        } else {
                            Text(
                                text = "Stock: ${tranche.stockSymbol ?: ""}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Value: ₹${DecimalFormat("#,##0").format(tranche.currentValue ?: tranche.balance)}",
                                fontSize = 10.sp,
                                color = Color.Gray
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BuyStockTab(
    viewModel: TrackWiseViewModel,
    editingTrade: StockTradeEntity? = null,
    onCancelEdit: () -> Unit = {},
    onBuySuccess: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val stockTrades by viewModel.allStockTrades.collectAsState()
    
    val allTranches = remember(stockTrades) {
        listOf("Tranche 1", "Tranche 2", "Tranche 3", "Tranche 4", "Tranche 5").map { id ->
            getTrancheState(id, stockTrades)
        }
    }
    val availableTranches = allTranches.filter { it.status == "CASH_AVAILABLE" }
    
    var selectedTrancheId by remember(editingTrade) { mutableStateOf(editingTrade?.trancheId ?: "") }
    LaunchedEffect(availableTranches, editingTrade) {
        if (editingTrade == null && selectedTrancheId.isEmpty() && availableTranches.isNotEmpty()) {
            selectedTrancheId = availableTranches.first().trancheId
        }
    }
    
    var stockSymbol by remember(editingTrade) { mutableStateOf(editingTrade?.stockName ?: "RELIANCE") }
    var selectedExchange by remember(editingTrade) { mutableStateOf(editingTrade?.exchange ?: "NSE") }
    var buyPriceStr by remember(editingTrade) { mutableStateOf(editingTrade?.buyPrice?.toString() ?: "") }
    var quantityStr by remember(editingTrade) { mutableStateOf(editingTrade?.quantity?.toString() ?: "") }
    var targetGainPercentStr by remember(editingTrade) { mutableStateOf(editingTrade?.targetGainPercent?.toString() ?: "3.0") }
    var stopLossPercentStr by remember(editingTrade) { mutableStateOf(editingTrade?.stopLossPercent?.toString() ?: "1.5") }
    
    var buyDateTime by remember(editingTrade) { 
        mutableStateOf(
            if (editingTrade?.date != null) {
                try {
                    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(editingTrade.date) ?: Date()
                } catch (e: Exception) { Date() }
            } else Date()
        )
    }
    val dateFormatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    
    var showStockDropdown by remember { mutableStateOf(false) }
    var showExchangeDropdown by remember { mutableStateOf(false) }
    var showTrancheDropdown by remember { mutableStateOf(false) }
    
    val buyPrice = buyPriceStr.toDoubleOrNull() ?: 0.0
    val quantity = quantityStr.toIntOrNull() ?: 0
    val targetGainPercent = targetGainPercentStr.toDoubleOrNull() ?: 3.0
    val stopLossPercent = stopLossPercentStr.toDoubleOrNull() ?: 1.5
    
    val totalInvestment = buyPrice * quantity
    val targetPrice = buyPrice * (1.0 + (targetGainPercent / 100.0))
    val stopLossPrice = buyPrice * (1.0 - (stopLossPercent / 100.0))
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (editingTrade != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Editing Buy Position ✏️",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Modifying details for ${editingTrade.stockName} (${editingTrade.trancheId})",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                    }
                    IconButton(onClick = onCancelEdit) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cancel Edit",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        TrancheStatusDashboard(trades = stockTrades)
        
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Buy Order Entry Form 🚀",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                
                if (availableTranches.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(BrandRose.copy(alpha = 0.1f))
                            .border(1.dp, BrandRose.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "❌ No Tranches Available!\nAll 5 tranches are fully occupied or settling funds. Please exit an active position or wait for settlement to unlock capital.",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandRose,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Box {
                        OutlinedTextField(
                            value = selectedTrancheId,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Select Tranche") },
                            trailingIcon = {
                                IconButton(onClick = { showTrancheDropdown = true }) {
                                    Icon(Icons.Default.ArrowDropDown, null)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { showTrancheDropdown = true }
                        )
                        DropdownMenu(
                            expanded = showTrancheDropdown,
                            onDismissRequest = { showTrancheDropdown = false }
                        ) {
                            availableTranches.forEach { tranche ->
                                DropdownMenuItem(
                                    text = { Text(tranche.trancheId) },
                                    onClick = {
                                        selectedTrancheId = tranche.trancheId
                                        showTrancheDropdown = false
                                    }
                                )
                            }
                        }
                    }
                    
                    Box {
                        OutlinedTextField(
                            value = stockSymbol,
                            onValueChange = {
                                stockSymbol = it.uppercase()
                                showStockDropdown = true
                            },
                            label = { Text("Stock Symbol / Ticker") },
                            trailingIcon = {
                                IconButton(onClick = { showStockDropdown = true }) {
                                    Icon(Icons.Default.ArrowDropDown, null)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )
                        DropdownMenu(
                            expanded = showStockDropdown,
                            onDismissRequest = { showStockDropdown = false },
                            properties = androidx.compose.ui.window.PopupProperties(focusable = false),
                            modifier = Modifier.heightIn(max = 240.dp)
                        ) {
                            val filtered = indianStocks.filter { 
                                it.first.contains(stockSymbol, ignoreCase = true) || 
                                it.second.contains(stockSymbol, ignoreCase = true) 
                            }
                            (filtered.ifEmpty { indianStocks }).take(10).forEach { (symbol, name) ->
                                DropdownMenuItem(
                                    text = { Text("$symbol - $name") },
                                    onClick = {
                                        stockSymbol = symbol
                                        showStockDropdown = false
                                    }
                                )
                            }
                        }
                    }
                    
                    Box {
                        OutlinedTextField(
                            value = selectedExchange,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Exchange") },
                            trailingIcon = {
                                IconButton(onClick = { showExchangeDropdown = true }) {
                                    Icon(Icons.Default.ArrowDropDown, null)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { showExchangeDropdown = true }
                        )
                        DropdownMenu(
                            expanded = showExchangeDropdown,
                            onDismissRequest = { showExchangeDropdown = false }
                        ) {
                            listOf("NSE", "BSE").forEach { ex ->
                                DropdownMenuItem(
                                    text = { Text(ex) },
                                    onClick = {
                                        selectedExchange = ex
                                        showExchangeDropdown = false
                                    }
                                )
                            }
                        }
                    }
                    
                    val triggerDatePickerBuy = {
                        val calendar = Calendar.getInstance()
                        calendar.time = buyDateTime
                        DatePickerDialog(context, { _, year, month, day ->
                            calendar.set(Calendar.YEAR, year)
                            calendar.set(Calendar.MONTH, month)
                            calendar.set(Calendar.DAY_OF_MONTH, day)
                            TimePickerDialog(context, { _, hour, minute ->
                                calendar.set(Calendar.HOUR_OF_DAY, hour)
                                calendar.set(Calendar.MINUTE, minute)
                                buyDateTime = calendar.time
                            }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
                        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = dateFormatter.format(buyDateTime),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Buy Date & Time") },
                            leadingIcon = { 
                                Icon(
                                    imageVector = Icons.Default.CalendarToday, 
                                    contentDescription = null
                                ) 
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { triggerDatePickerBuy() }
                        )
                    }
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = buyPriceStr,
                            onValueChange = { buyPriceStr = it },
                            label = { Text("Buy Price (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = quantityStr,
                            onValueChange = { quantityStr = it },
                            label = { Text("Quantity") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = targetGainPercentStr,
                            onValueChange = { targetGainPercentStr = it },
                            label = { Text("Target Gain %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = stopLossPercentStr,
                            onValueChange = { stopLossPercentStr = it },
                            label = { Text("Stop Loss %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    
                    if (buyPrice > 0 && quantity > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.05f))
                                .padding(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Total Investment:", fontSize = 12.sp, color = Color.Gray)
                                    Text("₹${DecimalFormat("#,##0.00").format(totalInvestment)}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Target Price (+${targetGainPercent}%):", fontSize = 12.sp, color = Color.Gray)
                                    Text("₹${DecimalFormat("#,##0.00").format(targetPrice)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = BrandGreen)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Stop Loss Price (-${stopLossPercent}%):", fontSize = 12.sp, color = Color.Gray)
                                    Text("₹${DecimalFormat("#,##0.00").format(stopLossPrice)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = BrandRose)
                                }
                            }
                        }
                    }
                    
                    Button(
                        onClick = {
                            if (selectedTrancheId.isEmpty() || stockSymbol.isBlank() || buyPrice <= 0 || quantity <= 0) {
                                return@Button
                            }
                            
                            val t1SettledDay = addTradingDays(buyDateTime, 1)
                            val calT1 = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
                                time = t1SettledDay
                                set(Calendar.HOUR_OF_DAY, 18)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            val dematSettlementTime = calT1.timeInMillis

                             val t2EligibleDay = addTradingDays(buyDateTime, 2)
                            val calT2 = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
                                time = t2EligibleDay
                                set(Calendar.HOUR_OF_DAY, 9)
                                set(Calendar.MINUTE, 15)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            val eligibleSellTime = calT2.timeInMillis
                            
                            val trade = if (editingTrade != null) {
                                editingTrade.copy(
                                    stockName = stockSymbol,
                                    quantity = quantity,
                                    buyPrice = buyPrice,
                                    targetGainPercent = targetGainPercent,
                                    stopLossPercent = stopLossPercent,
                                    date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(buyDateTime),
                                    trancheId = selectedTrancheId,
                                    exchange = selectedExchange,
                                    dematSettlementTime = dematSettlementTime,
                                    eligibleSellTime = eligibleSellTime
                                )
                            } else {
                                StockTradeEntity(
                                    id = UUID.randomUUID().toString(),
                                    userId = viewModel.sessionUser.value?.id ?: "guest",
                                    stockName = stockSymbol,
                                    quantity = quantity,
                                    profit = 0.0,
                                    loss = 0.0,
                                    taxAmount = 0.0,
                                    netProfit = 0.0,
                                    date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(buyDateTime),
                                    trancheId = selectedTrancheId,
                                    exchange = selectedExchange,
                                    buyPrice = buyPrice,
                                    targetGainPercent = targetGainPercent,
                                    stopLossPercent = stopLossPercent,
                                    dematSettlementTime = dematSettlementTime,
                                    eligibleSellTime = eligibleSellTime,
                                    isClosed = false
                                )
                            }
                            
                            viewModel.insertStockTrade(trade)
                            
                            if (editingTrade == null) {
                                val df = DecimalFormat("0.00")
                                val t1Message = "$stockSymbol (Tranche $selectedTrancheId) has successfully settled into Demat. You may now set your GTT Target (₹${df.format(targetPrice)}) and Stop Loss (₹${df.format(stopLossPrice)})."
                                scheduleStockAlert(context, "Settlement Confirmed 📦", t1Message, dematSettlementTime)

                                val calT2_9am = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
                                    time = t2EligibleDay
                                    set(Calendar.HOUR_OF_DAY, 9)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                val t2Message = "$stockSymbol is now legally and Islamically eligible for market exit."
                                scheduleStockAlert(context, "Sell Eligibility Active 📈", t2Message, calT2_9am.timeInMillis)
                            }
                            
                            onBuySuccess()
                        },
                        enabled = selectedTrancheId.isNotEmpty() && stockSymbol.isNotBlank() && buyPrice > 0 && quantity > 0,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(if (editingTrade != null) "Save Changes" else "Submit Buy Order", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun SellStockTab(
    viewModel: TrackWiseViewModel,
    editingTrade: StockTradeEntity? = null,
    onCancelEdit: () -> Unit = {},
    onSellSuccess: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val stockTrades by viewModel.allStockTrades.collectAsState()
    
    val activeTrades = remember(stockTrades, editingTrade) {
        if (editingTrade != null) {
            stockTrades.filter { !it.isClosed || it.id == editingTrade.id }
        } else {
            stockTrades.filter { !it.isClosed }
        }
    }
    var selectedTradeId by remember(editingTrade) { mutableStateOf(editingTrade?.id ?: "") }
    
    LaunchedEffect(activeTrades, editingTrade) {
        if (editingTrade == null && selectedTradeId.isEmpty() && activeTrades.isNotEmpty()) {
            selectedTradeId = activeTrades.first().id
        }
    }
    
    val selectedTrade = activeTrades.find { it.id == selectedTradeId }
    
    var sellPriceStr by remember(editingTrade) { mutableStateOf(editingTrade?.sellPrice?.toString() ?: "") }
    var exitReason by remember(editingTrade) { mutableStateOf(editingTrade?.exitReason ?: "Target Hit (+2%)") }
    var deductionsStr by remember(editingTrade) { mutableStateOf(editingTrade?.deductions?.toString() ?: "50.00") }
    var sellDateTime by remember(editingTrade) { 
        mutableStateOf(
            if (editingTrade?.sellDate != null) {
                try {
                    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).parse(editingTrade.sellDate) ?: Date()
                } catch (e: Exception) { Date() }
            } else Date()
        )
    }
    val dateFormatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    
    var showHoldingDropdown by remember { mutableStateOf(false) }
    var showReasonDropdown by remember { mutableStateOf(false) }
    
    val sellPrice = sellPriceStr.toDoubleOrNull() ?: 0.0
    val deductions = deductionsStr.toDoubleOrNull() ?: 50.00
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (editingTrade != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Editing Sell Position ✏️",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Modifying details for ${editingTrade.stockName} (${editingTrade.trancheId})",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                    }
                    IconButton(onClick = onCancelEdit) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cancel Edit",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        TrancheStatusDashboard(trades = stockTrades)
        
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Sell / Exit Execution Form 📉",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                
                if (activeTrades.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No open active trading positions.",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.Gray
                        )
                    }
                } else {
                    Box {
                        OutlinedTextField(
                            value = selectedTrade?.let { "${it.trancheId}: ${it.stockName} (${it.quantity} shares)" } ?: "Select Holding",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Select Holding to Exit") },
                            trailingIcon = {
                                IconButton(onClick = { showHoldingDropdown = true }) {
                                    Icon(Icons.Default.ArrowDropDown, null)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { showHoldingDropdown = true }
                        )
                        DropdownMenu(
                            expanded = showHoldingDropdown,
                            onDismissRequest = { showHoldingDropdown = false }
                        ) {
                            activeTrades.forEach { trade ->
                                DropdownMenuItem(
                                    text = { Text("${trade.trancheId}: ${trade.stockName} (${trade.quantity} shares at ₹${trade.buyPrice})") },
                                    onClick = {
                                        selectedTradeId = trade.id
                                        showHoldingDropdown = false
                                    }
                                )
                            }
                        }
                    }
                    
                    if (selectedTrade != null) {
                        val currentTime = System.currentTimeMillis()
                        val isSettled = currentTime >= selectedTrade.eligibleSellTime
                        
                        if (!isSettled) {
                            val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BrandRose.copy(alpha = 0.12f))
                                    .border(1.dp, BrandRose.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "⚠️ Shares are currently in T+1 clearing. Eligible for sale on ${format.format(Date(selectedTrade.eligibleSellTime))} to satisfy Demat delivery possession.",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandRose
                                )
                            }
                        } else {
                            val triggerDatePickerSell = {
                                val calendar = Calendar.getInstance()
                                calendar.time = sellDateTime
                                DatePickerDialog(context, { _, year, month, day ->
                                    calendar.set(Calendar.YEAR, year)
                                    calendar.set(Calendar.MONTH, month)
                                    calendar.set(Calendar.DAY_OF_MONTH, day)
                                    TimePickerDialog(context, { _, hour, minute ->
                                        calendar.set(Calendar.HOUR_OF_DAY, hour)
                                        calendar.set(Calendar.MINUTE, minute)
                                        sellDateTime = calendar.time
                                    }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
                                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
                            }

                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = dateFormatter.format(sellDateTime),
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Sell Date & Time") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.CalendarToday,
                                            contentDescription = null
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clickable { triggerDatePickerSell() }
                                )
                            }
                            
                            var showSellPriceSuggestions by remember { mutableStateOf(false) }
                            val targetSuggestion = selectedTrade.buyPrice * (1.0 + (selectedTrade.targetGainPercent / 100.0))
                            val stopLossSuggestion = selectedTrade.buyPrice * (1.0 - (selectedTrade.stopLossPercent / 100.0))

                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = sellPriceStr,
                                    onValueChange = { 
                                        sellPriceStr = it
                                        showSellPriceSuggestions = false
                                    },
                                    label = { Text("Sell Price per Share (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    trailingIcon = {
                                        IconButton(onClick = { showSellPriceSuggestions = !showSellPriceSuggestions }) {
                                            Icon(Icons.Default.Lightbulb, "Suggestions", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                
                                DropdownMenu(
                                    expanded = showSellPriceSuggestions,
                                    onDismissRequest = { showSellPriceSuggestions = false },
                                    properties = androidx.compose.ui.window.PopupProperties(focusable = false)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Target Hit (+${selectedTrade.targetGainPercent}%): ₹${DecimalFormat("0.00").format(targetSuggestion)}") },
                                        onClick = {
                                            sellPriceStr = DecimalFormat("0.00").format(targetSuggestion)
                                            showSellPriceSuggestions = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Stop Loss Hit (-${selectedTrade.stopLossPercent}%): ₹${DecimalFormat("0.00").format(stopLossSuggestion)}") },
                                        onClick = {
                                            sellPriceStr = DecimalFormat("0.00").format(stopLossSuggestion)
                                            showSellPriceSuggestions = false
                                        }
                                    )
                                }
                            }
                            
                            Box {
                                OutlinedTextField(
                                    value = exitReason,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Exit Reason") },
                                    trailingIcon = {
                                        IconButton(onClick = { showReasonDropdown = true }) {
                                            Icon(Icons.Default.ArrowDropDown, null)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clickable { showReasonDropdown = true }
                                )
                                DropdownMenu(
                                    expanded = showReasonDropdown,
                                    onDismissRequest = { showReasonDropdown = false }
                                ) {
                                    listOf(
                                        "Target Hit (+2%)",
                                        "Stop Loss Hit (-1%)",
                                        "Technical Exit / Trailing Stop",
                                        "Time-based Exit"
                                    ).forEach { r ->
                                        DropdownMenuItem(
                                            text = { Text(r) },
                                            onClick = {
                                                exitReason = r
                                                showReasonDropdown = false
                                            }
                                        )
                                    }
                                }
                            }
                            
                            OutlinedTextField(
                                value = deductionsStr,
                                onValueChange = { deductionsStr = it },
                                label = { Text("Brokerage & Statutory Deductions (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            
                            if (sellPrice > 0) {
                                val totalInvestment = selectedTrade.buyPrice * selectedTrade.quantity
                                val grossPnL = (sellPrice - selectedTrade.buyPrice) * selectedTrade.quantity
                                val netPnL = grossPnL - deductions
                                val netReturnPercent = (netPnL / totalInvestment) * 100.0
                                val profitColor = if (netPnL >= 0) BrandGreen else BrandRose
                                
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(profitColor.copy(alpha = 0.05f))
                                        .padding(12.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Gross P&L:", fontSize = 12.sp, color = Color.Gray)
                                            Text("₹${DecimalFormat("#,##0.00").format(grossPnL)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = profitColor)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Net Realized P&L:", fontSize = 12.sp, color = Color.Gray)
                                            Text("₹${DecimalFormat("#,##0.00").format(netPnL)}", fontWeight = FontWeight.Black, fontSize = 13.sp, color = profitColor)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Net Return %:", fontSize = 12.sp, color = Color.Gray)
                                            Text("${if (netReturnPercent >= 0) "+" else ""}${DecimalFormat("0.00").format(netReturnPercent)}%", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = profitColor)
                                        }
                                    }
                                }
                            }
                            
                             Button(
                                onClick = {
                                    if (sellPrice <= 0) return@Button
                                    
                                    val grossPnL = (sellPrice - selectedTrade.buyPrice) * selectedTrade.quantity
                                    val netPnL = grossPnL - deductions
                                    
                                    val t1FundsDay = addTradingDays(sellDateTime, 1)
                                    val calFunds = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
                                        time = t1FundsDay
                                        set(Calendar.HOUR_OF_DAY, 9)
                                        set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    val fundsSettledTime = calFunds.timeInMillis
                                    
                                    val closedTrade = selectedTrade.copy(
                                        profit = if (netPnL >= 0) netPnL else 0.0,
                                        loss = if (netPnL < 0) -netPnL else 0.0,
                                        taxAmount = deductions,
                                        netProfit = netPnL,
                                        isClosed = true,
                                        sellPrice = sellPrice,
                                        sellDate = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(sellDateTime),
                                        exitReason = exitReason,
                                        deductions = deductions,
                                        fundsSettledTime = fundsSettledTime,
                                        netRealizedPnL = netPnL
                                    )
                                    
                                    viewModel.insertStockTrade(closedTrade)
                                    
                                    if (editingTrade == null) {
                                        val df = DecimalFormat("0.00")
                                        val replenishMessage = "Tranche ${selectedTrade.trancheId} capital (₹${df.format(10000.0 + netPnL)}) has cleared. Ready to deploy into a new setup."
                                        scheduleStockAlert(context, "Capital Replenished 💰", replenishMessage, fundsSettledTime)
                                    }
                                    
                                    onSellSuccess()
                                },
                                enabled = sellPrice > 0 && (editingTrade != null || sellDateTime.time >= selectedTrade.eligibleSellTime),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(if (editingTrade != null) "Save Changes" else "Execute Sell Order", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// Wrapper for legacy LogTradeTab
@Composable
fun LogTradeTab(
    viewModel: TrackWiseViewModel,
    onSaveSuccess: () -> Unit
) {
    // Legacy placeholder
}

@Composable
fun TradeLogsTab(
    viewModel: TrackWiseViewModel,
    decimalFormat: DecimalFormat,
    onEditBuy: (StockTradeEntity) -> Unit = {},
    onEditSell: (StockTradeEntity) -> Unit = {}
) {
    val stockTrades by viewModel.allStockTrades.collectAsState()
    var logsSubTab by remember { mutableStateOf(0) } // 0: Day, 1: Month, 2: Year

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Day / Month / Year Sub-tab selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                .padding(4.dp)
        ) {
            listOf("Day", "Month", "Year").forEachIndexed { index, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (logsSubTab == index) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { logsSubTab = index }
                        .padding(vertical = 8.dp),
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

        if (stockTrades.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "No saved trades yet 📈",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                    Text(
                        text = "Use the 'Log Trade' tab to add your logs",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    )
                }
            }
        } else {
            // Group and Aggregate trades based on Sub-tab
            when (logsSubTab) {
                0 -> DailyLogsGroup(
                    trades = stockTrades,
                    viewModel = viewModel,
                    decimalFormat = decimalFormat,
                    onEditBuy = onEditBuy,
                    onEditSell = onEditSell
                )
                1 -> MonthlyLogsGroup(stockTrades, decimalFormat)
                2 -> YearlyLogsGroup(stockTrades, decimalFormat)
            }
        }
    }
}

@Composable
fun DailyLogsGroup(
    trades: List<StockTradeEntity>,
    viewModel: TrackWiseViewModel,
    decimalFormat: DecimalFormat,
    onEditBuy: (StockTradeEntity) -> Unit = {},
    onEditSell: (StockTradeEntity) -> Unit = {}
) {
    val grouped = remember(trades) {
        trades.groupBy { it.date }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        grouped.forEach { (date, dailyTrades) ->
            item {
                val netProfit = dailyTrades.sumOf { it.netProfit }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        // Date Header & Daily Aggregate
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = date,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Net: " + if (netProfit >= 0) "+₹${decimalFormat.format(netProfit)}" else "-₹${decimalFormat.format(kotlin.math.abs(netProfit))}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (netProfit >= 0) BrandGreen else BrandRose
                            )
                        }

                        Divider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

                        // Table Headers
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                                .padding(vertical = 4.dp, horizontal = 4.dp)
                        ) {
                            Text(text = "Stock", modifier = Modifier.weight(1.5f), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Text(text = "Qty", modifier = Modifier.weight(0.8f), fontWeight = FontWeight.Bold, fontSize = 11.sp, textAlign = TextAlign.Center)
                            Text(text = "Profit/Loss", modifier = Modifier.weight(1.5f), fontWeight = FontWeight.Bold, fontSize = 11.sp, textAlign = TextAlign.End)
                            Text(text = "Tax", modifier = Modifier.weight(0.9f), fontWeight = FontWeight.Bold, fontSize = 11.sp, textAlign = TextAlign.End)
                            Text(text = "", modifier = Modifier.width(55.dp)) // for actions
                        }

                        // Daily Individual Items Rows
                        dailyTrades.forEachIndexed { idx, trade ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1.5f)) {
                                        Text(
                                            text = trade.stockName,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                        if (trade.trancheId != null) {
                                            Text(
                                                text = if (trade.isClosed) "Closed: ${trade.trancheId}" else "OPEN: ${trade.trancheId}",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (trade.isClosed) Color.Gray else BrandOrange
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${trade.quantity}",
                                        modifier = Modifier.weight(0.8f),
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    if (!trade.isClosed) {
                                        Text(
                                            text = "Buy: ₹${decimalFormat.format(trade.buyPrice)}",
                                            modifier = Modifier.weight(1.5f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            textAlign = TextAlign.End
                                        )
                                    } else {
                                        val displayValue = trade.netProfit
                                        Text(
                                            text = if (displayValue >= 0) "+₹${decimalFormat.format(displayValue)}" else "-₹${decimalFormat.format(kotlin.math.abs(displayValue))}",
                                            modifier = Modifier.weight(1.5f),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (displayValue >= 0) BrandGreen else BrandRose,
                                            textAlign = TextAlign.End
                                        )
                                    }
                                    Text(
                                        text = "₹${decimalFormat.format(trade.taxAmount)}",
                                        modifier = Modifier.weight(0.9f),
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.End
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.width(55.dp)
                                    ) {
                                        IconButton(
                                            onClick = { 
                                                if (trade.isClosed) {
                                                    onEditSell(trade)
                                                } else {
                                                    onEditBuy(trade)
                                                }
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit",
                                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteStockTrade(trade.id) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete",
                                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                // Target & SL parameters sub-box with expected profit & max loss risk
                                val tgtPrice = trade.buyPrice * (1.0 + (trade.targetGainPercent / 100.0))
                                val slPrice = trade.buyPrice * (1.0 - (trade.stopLossPercent / 100.0))
                                val expPft = trade.buyPrice * trade.quantity * (trade.targetGainPercent / 100.0)
                                val maxLoss = trade.buyPrice * trade.quantity * (trade.stopLossPercent / 100.0)

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 4.dp, end = 4.dp, bottom = 4.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                                        .border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.05f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .padding(8.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "🎯 Target: ₹${decimalFormat.format(tgtPrice)} (+${trade.targetGainPercent}%)",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = BrandGreen
                                            )
                                            Text(
                                                text = "🛡️ Stop Loss: ₹${decimalFormat.format(slPrice)} (-${trade.stopLossPercent}%)",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = BrandRose
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "💰 Exp. Profit: ₹${decimalFormat.format(expPft)}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "⚠️ Max Loss Risk: ₹${decimalFormat.format(maxLoss)}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = BrandRose
                                            )
                                        }
                                    }
                                }

                                if (idx < dailyTrades.size - 1) {
                                    Divider(
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.06f)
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

@Composable
fun MonthlyLogsGroup(
    trades: List<StockTradeEntity>,
    decimalFormat: DecimalFormat
) {
    val grouped = remember(trades) {
        trades.groupBy {
            if (it.date.length >= 7) it.date.substring(0, 7) else "Unknown" // YYYY-MM
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        grouped.forEach { (yearMonth, monthlyTrades) ->
            item {
                val totalProfit = monthlyTrades.sumOf { it.profit }
                val totalLoss = monthlyTrades.sumOf { it.loss }
                val totalTax = monthlyTrades.sumOf { it.taxAmount }
                val netProfit = monthlyTrades.sumOf { it.netProfit }

                val formattedLabel = remember(yearMonth) {
                    try {
                        val sdfIn = SimpleDateFormat("yyyy-MM", Locale.US)
                        val sdfOut = SimpleDateFormat("MMMM yyyy", Locale.US)
                        sdfOut.format(sdfIn.parse(yearMonth) ?: Date())
                    } catch (e: Exception) {
                        yearMonth
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = formattedLabel,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Divider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(text = "Total Profits logged", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                Text(text = "₹${decimalFormat.format(totalProfit)}", color = BrandGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            Column {
                                Text(text = "Total Losses logged", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                Text(text = "₹${decimalFormat.format(totalLoss)}", color = BrandRose, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(text = "Taxes & Fees Paid", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                Text(text = "₹${decimalFormat.format(totalTax)}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (netProfit >= 0) BrandGreen.copy(alpha = 0.1f) else BrandRose.copy(alpha = 0.1f))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Net Month Balance", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                text = if (netProfit >= 0) "+₹${decimalFormat.format(netProfit)}" else "-₹${decimalFormat.format(kotlin.math.abs(netProfit))}",
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                color = if (netProfit >= 0) BrandGreen else BrandRose
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun YearlyLogsGroup(
    trades: List<StockTradeEntity>,
    decimalFormat: DecimalFormat
) {
    val grouped = remember(trades) {
        trades.groupBy {
            if (it.date.length >= 4) it.date.substring(0, 4) else "Unknown" // YYYY
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        grouped.forEach { (year, yearlyTrades) ->
            item {
                val totalProfit = yearlyTrades.sumOf { it.profit }
                val totalLoss = yearlyTrades.sumOf { it.loss }
                val totalTax = yearlyTrades.sumOf { it.taxAmount }
                val netProfit = yearlyTrades.sumOf { it.netProfit }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Year $year",
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Divider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(text = "Yearly Profits", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                Text(text = "₹${decimalFormat.format(totalProfit)}", color = BrandGreen, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                            Column {
                                Text(text = "Yearly Losses", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                Text(text = "₹${decimalFormat.format(totalLoss)}", color = BrandRose, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(text = "Yearly Taxes", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                Text(text = "₹${decimalFormat.format(totalTax)}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (netProfit >= 0) BrandGreen.copy(alpha = 0.12f) else BrandRose.copy(alpha = 0.12f))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Net Year Performance", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(
                                text = if (netProfit >= 0) "+₹${decimalFormat.format(netProfit)}" else "-₹${decimalFormat.format(kotlin.math.abs(netProfit))}",
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp,
                                color = if (netProfit >= 0) BrandGreen else BrandRose
                            )
                        }
                    }
                }
            }
        }
    }
}
