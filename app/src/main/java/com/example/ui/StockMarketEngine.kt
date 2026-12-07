package com.example.ui

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.StockTradeEntity
import com.example.receiver.ReminderReceiver
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs
import kotlin.math.max

val DEFAULT_TRANCHE_IDS = listOf(
    "Tranche 1",
    "Tranche 2",
    "Tranche 3",
    "Tranche 4",
    "Tranche 5"
)

const val DEFAULT_TRANCHE_CAPITAL = 10000.0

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
    val fundsSettledTime: Long?,
    val startingCapital: Double = DEFAULT_TRANCHE_CAPITAL,
    val realizedPnLTotal: Double = 0.0,
    val closedTradeCount: Int = 0,
    val lastClosedTrade: StockTradeEntity? = null
) {
    val targetPrice: Double?
        get() = activeTrade?.let { it.buyPrice * (1.0 + it.targetGainPercent / 100.0) }

    val stopLossPrice: Double?
        get() = activeTrade?.let { it.buyPrice * (1.0 - it.stopLossPercent / 100.0) }

    val expectedProfit: Double?
        get() = activeTrade?.let { it.buyPrice * it.quantity * (it.targetGainPercent / 100.0) }

    val maxLossRisk: Double?
        get() = activeTrade?.let { it.buyPrice * it.quantity * (it.stopLossPercent / 100.0) }
}

data class BuyOrderDraft(
    val trancheId: String = "",
    val stockSymbol: String? = null,
    val buyPrice: Double? = null,
    val quantity: Int? = null,
    val targetGainPercent: Double? = null,
    val stopLossPercent: Double? = null,
    val requestToken: Long = System.currentTimeMillis()
)

data class EquityCurvePoint(
    val tradeId: String,
    val stockSymbol: String,
    val dateLabel: String,
    val tradePnL: Double,
    val cumulativePnL: Double
)

data class StockSymbolPerformance(
    val symbol: String,
    val companyName: String?,
    val totalTrades: Int,
    val closedTrades: Int,
    val wins: Int,
    val netPnL: Double,
    val totalCharges: Double
) {
    val winRatePercent: Double
        get() = if (closedTrades > 0) (wins.toDouble() / closedTrades) * 100.0 else 0.0
}

data class StockPortfolioStats(
    val totalStartingCapital: Double,
    val totalCurrentCapital: Double,
    val cashAvailable: Double,
    val capitalDeployed: Double,
    val fundsSettling: Double,
    val totalNetRealizedPnL: Double,
    val totalGrossProfit: Double,
    val totalGrossLoss: Double,
    val totalChargesPaid: Double,
    val overallRoiPercent: Double,
    val closedTradeCount: Int,
    val openTradeCount: Int,
    val eligibleToSellCount: Int,
    val winCount: Int,
    val lossCount: Int,
    val winRatePercent: Double,
    val avgWin: Double,
    val avgLoss: Double,
    val peakEquity: Double,
    val maxDrawdown: Double,
    val equityCurve: List<EquityCurvePoint>,
    val stockLeaderboard: List<StockSymbolPerformance>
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

fun computeDematSettlementMillis(buyDate: Date): Long {
    val t1SettledDay = addTradingDays(buyDate, 1)
    return Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
        time = t1SettledDay
        set(Calendar.HOUR_OF_DAY, 18)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

fun computeEligibleSellMillis(buyDate: Date): Long {
    val t2EligibleDay = addTradingDays(buyDate, 2)
    return Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
        time = t2EligibleDay
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 15)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

fun computeFundsSettledMillis(sellDate: Date): Long {
    val t1FundsDay = addTradingDays(sellDate, 1)
    return Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
        time = t1FundsDay
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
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

fun getTrancheState(
    trancheId: String,
    trades: List<StockTradeEntity>,
    baseCapital: Double = DEFAULT_TRANCHE_CAPITAL,
    currentTime: Long = System.currentTimeMillis()
): TrancheState {
    val trancheTrades = trades.filter { it.trancheId == trancheId }
    val activeTrade = trancheTrades.firstOrNull { !it.isClosed }
    val closedTrades = trancheTrades.filter { it.isClosed }

    val totalClosedPnL = closedTrades.sumOf { it.netRealizedPnL ?: it.netProfit }
    val currentBalance = baseCapital + totalClosedPnL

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
            fundsSettledTime = null,
            startingCapital = baseCapital,
            realizedPnLTotal = totalClosedPnL,
            closedTradeCount = closedTrades.size
        )
    } else {
        val lastClosedTrade = closedTrades.maxByOrNull { it.fundsSettledTime ?: 0L }
        if (lastClosedTrade != null && lastClosedTrade.fundsSettledTime != null && currentTime < lastClosedTrade.fundsSettledTime) {
            val pendingPnL = lastClosedTrade.netRealizedPnL ?: lastClosedTrade.netProfit
            return TrancheState(
                trancheId = trancheId,
                status = "FUNDS_SETTLING",
                stockSymbol = lastClosedTrade.stockName,
                buyPrice = lastClosedTrade.buyPrice,
                quantity = lastClosedTrade.quantity,
                currentValue = null,
                netPnL = pendingPnL,
                balance = currentBalance,
                activeTrade = null,
                dematSettlementTime = null,
                eligibleSellTime = null,
                fundsSettledTime = lastClosedTrade.fundsSettledTime,
                startingCapital = baseCapital,
                realizedPnLTotal = totalClosedPnL,
                closedTradeCount = closedTrades.size,
                lastClosedTrade = lastClosedTrade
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
                fundsSettledTime = null,
                startingCapital = baseCapital,
                realizedPnLTotal = totalClosedPnL,
                closedTradeCount = closedTrades.size,
                lastClosedTrade = lastClosedTrade
            )
        }
    }
}

fun calculatePortfolioStats(
    trades: List<StockTradeEntity>,
    baseCapitals: Map<String, Double>,
    currentTime: Long = System.currentTimeMillis()
): StockPortfolioStats {
    val tranches = DEFAULT_TRANCHE_IDS.map { id ->
        getTrancheState(id, trades, baseCapitals[id] ?: DEFAULT_TRANCHE_CAPITAL, currentTime)
    }

    val totalStartingCapital = tranches.sumOf { it.startingCapital }
    val cashAvailable = tranches.filter { it.status == "CASH_AVAILABLE" }.sumOf { it.balance }
    val capitalDeployed = tranches
        .filter { it.status == "AWAITING_DEMAT_SETTLEMENT" || it.status == "ELIGIBLE_FOR_SELL" }
        .sumOf { it.currentValue ?: 0.0 }
    val fundsSettling = tranches.filter { it.status == "FUNDS_SETTLING" }.sumOf { it.balance }

    val closedTrades = trades.filter { it.isClosed }
    val openTrades = trades.filter { !it.isClosed }
    val eligibleToSellCount = openTrades.count { currentTime >= it.eligibleSellTime }

    val totalNetRealizedPnL = closedTrades.sumOf { it.netRealizedPnL ?: it.netProfit }
    val totalCurrentCapital = totalStartingCapital + totalNetRealizedPnL
    val totalGrossProfit = closedTrades.sumOf {
        val pnl = it.netRealizedPnL ?: it.netProfit
        if (pnl > 0.0) pnl else 0.0
    }
    val totalGrossLoss = closedTrades.sumOf {
        val pnl = it.netRealizedPnL ?: it.netProfit
        if (pnl < 0.0) abs(pnl) else 0.0
    }
    val totalChargesPaid = closedTrades.sumOf { it.deductions ?: it.taxAmount }
    val overallRoiPercent = if (totalStartingCapital > 0.0) {
        (totalNetRealizedPnL / totalStartingCapital) * 100.0
    } else 0.0

    val winTrades = closedTrades.filter { (it.netRealizedPnL ?: it.netProfit) > 0.0 }
    val lossTrades = closedTrades.filter { (it.netRealizedPnL ?: it.netProfit) < 0.0 }
    val winRatePercent = if (closedTrades.isNotEmpty()) {
        (winTrades.size.toDouble() / closedTrades.size) * 100.0
    } else 0.0
    val avgWin = if (winTrades.isNotEmpty()) {
        winTrades.sumOf { it.netRealizedPnL ?: it.netProfit } / winTrades.size
    } else 0.0
    val avgLoss = if (lossTrades.isNotEmpty()) {
        lossTrades.sumOf { abs(it.netRealizedPnL ?: it.netProfit) } / lossTrades.size
    } else 0.0

    // Chronological equity curve across closed trades
    val sortedClosed = closedTrades.sortedBy { it.sellDate ?: it.date }
    var runningEquity = 0.0
    var peakEquity = 0.0
    var maxDrawdown = 0.0
    val curve = mutableListOf<EquityCurvePoint>()
    sortedClosed.forEach { trade ->
        val pnl = trade.netRealizedPnL ?: trade.netProfit
        runningEquity += pnl
        if (runningEquity > peakEquity) peakEquity = runningEquity
        val dd = peakEquity - runningEquity
        if (dd > maxDrawdown) maxDrawdown = dd
        val rawDate = (trade.sellDate ?: trade.date).take(10)
        curve.add(
            EquityCurvePoint(
                tradeId = trade.id,
                stockSymbol = trade.stockName,
                dateLabel = formatShortDateLabel(rawDate),
                tradePnL = pnl,
                cumulativePnL = runningEquity
            )
        )
    }

    val stockNameLookup = indianStocks.toMap()
    val leaderboard = trades.groupBy { it.stockName.uppercase(Locale.US) }.map { (sym, symTrades) ->
        val symClosed = symTrades.filter { it.isClosed }
        val symWins = symClosed.count { (it.netRealizedPnL ?: it.netProfit) > 0.0 }
        StockSymbolPerformance(
            symbol = sym,
            companyName = stockNameLookup[sym],
            totalTrades = symTrades.size,
            closedTrades = symClosed.size,
            wins = symWins,
            netPnL = symClosed.sumOf { it.netRealizedPnL ?: it.netProfit },
            totalCharges = symClosed.sumOf { it.deductions ?: it.taxAmount }
        )
    }.sortedWith(
        compareByDescending<StockSymbolPerformance> { it.netPnL }
            .thenByDescending { it.totalTrades }
    )

    return StockPortfolioStats(
        totalStartingCapital = totalStartingCapital,
        totalCurrentCapital = totalCurrentCapital,
        cashAvailable = cashAvailable,
        capitalDeployed = capitalDeployed,
        fundsSettling = fundsSettling,
        totalNetRealizedPnL = totalNetRealizedPnL,
        totalGrossProfit = totalGrossProfit,
        totalGrossLoss = totalGrossLoss,
        totalChargesPaid = totalChargesPaid,
        overallRoiPercent = overallRoiPercent,
        closedTradeCount = closedTrades.size,
        openTradeCount = openTrades.size,
        eligibleToSellCount = eligibleToSellCount,
        winCount = winTrades.size,
        lossCount = lossTrades.size,
        winRatePercent = winRatePercent,
        avgWin = avgWin,
        avgLoss = avgLoss,
        peakEquity = peakEquity,
        maxDrawdown = maxDrawdown,
        equityCurve = curve,
        stockLeaderboard = leaderboard
    )
}

fun formatCountdown(targetTimeMillis: Long, nowMillis: Long): String {
    val diff = targetTimeMillis - nowMillis
    if (diff <= 0L) return "Ready now"
    val totalMinutes = max(1L, diff / 60_000L)
    val days = totalMinutes / (60L * 24L)
    val hours = (totalMinutes % (60L * 24L)) / 60L
    val mins = totalMinutes % 60L
    return when {
        days > 0 -> "${days}d ${hours}h ${mins}m"
        hours > 0 -> "${hours}h ${mins}m"
        else -> "${mins}m"
    }
}

fun formatIstTimestamp(timeMillis: Long): String {
    if (timeMillis <= 0L) return "—"
    val sdf = SimpleDateFormat("EEE, dd MMM • hh:mm a", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Kolkata")
    }
    return "${sdf.format(Date(timeMillis))} IST"
}

fun formatShortDateLabel(yyyyMmDd: String): String {
    return try {
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outFmt = SimpleDateFormat("dd MMM", Locale.US)
        outFmt.format(inFmt.parse(yyyyMmDd) ?: return yyyyMmDd)
    } catch (_: Exception) {
        yyyyMmDd
    }
}

fun formatSignedCurrency(amount: Double, formatter: DecimalFormat = DecimalFormat("#,##0.00")): String {
    return if (amount >= 0.0) {
        "+₹${formatter.format(amount)}"
    } else {
        "-₹${formatter.format(abs(amount))}"
    }
}

fun calculateHoldingDays(buyDateStr: String, endDateStr: String? = null): Int {
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val start = sdf.parse(buyDateStr.take(10)) ?: return 0
        val end = if (!endDateStr.isNullOrBlank()) {
            sdf.parse(endDateStr.take(10)) ?: Date()
        } else {
            Date()
        }
        val diffDays = ((end.time - start.time) / (1000L * 60L * 60L * 24L)).toInt()
        max(0, diffDays)
    } catch (_: Exception) {
        0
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
