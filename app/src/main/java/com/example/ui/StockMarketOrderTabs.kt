package com.example.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import com.example.data.StockTradeEntity
import com.example.ui.theme.*
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.floor

@Composable
fun InteractiveTrancheStatusStrip(
    tranches: List<TrancheState>,
    nowMillis: Long,
    selectedTrancheId: String? = null,
    onTrancheClick: (TrancheState) -> Unit
) {
    val compactFormat = remember { DecimalFormat("#,##0") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tap a Tranche to Switch",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "${tranches.count { it.status == "CASH_AVAILABLE" }} cash ready • ${tranches.count { it.status == "ELIGIBLE_FOR_SELL" }} sellable",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            tranches.forEach { tranche ->
                val isSelected = selectedTrancheId == tranche.trancheId
                val (statusText, accentColor) = when (tranche.status) {
                    "CASH_AVAILABLE" -> "Cash Ready" to BrandGreen
                    "AWAITING_DEMAT_SETTLEMENT" -> "T+1 Clearing" to BrandOrange
                    "ELIGIBLE_FOR_SELL" -> "Eligible Sell" to BrandViolet
                    "FUNDS_SETTLING" -> "Settling" to BrandCyan
                    else -> tranche.status to MaterialTheme.colorScheme.primary
                }

                Card(
                    onClick = { onTrancheClick(tranche) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) accentColor.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .width(156.dp)
                        .border(
                            width = if (isSelected) 1.8.dp else 1.dp,
                            color = if (isSelected) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tranche.trancheId,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = accentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accentColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = statusText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        if (tranche.status == "CASH_AVAILABLE") {
                            Text(
                                text = "₹${compactFormat.format(tranche.balance)}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Ready to buy",
                                fontSize = 10.sp,
                                color = BrandGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Text(
                                text = tranche.stockSymbol ?: "",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subText = when (tranche.status) {
                                "AWAITING_DEMAT_SETTLEMENT" -> "T+2 in ${formatCountdown(tranche.eligibleSellTime ?: 0L, nowMillis)}"
                                "FUNDS_SETTLING" -> "Clears in ${formatCountdown(tranche.fundsSettledTime ?: 0L, nowMillis)}"
                                "ELIGIBLE_FOR_SELL" -> "₹${compactFormat.format(tranche.currentValue ?: tranche.balance)} • Sell"
                                else -> "₹${compactFormat.format(tranche.balance)}"
                            }
                            Text(
                                text = subText,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StockCalculatorTab(
    tranches: List<TrancheState>,
    decimalFormat: DecimalFormat,
    currentPriceStr: String,
    onCurrentPriceChange: (String) -> Unit,
    amountAvailableStr: String,
    onAmountAvailableChange: (String) -> Unit,
    targetSellingPercentStr: String,
    onTargetSellingPercentChange: (String) -> Unit,
    stopLossPercentStr: String,
    onStopLossPercentChange: (String) -> Unit,
    estimatedChargesStr: String,
    onEstimatedChargesChange: (String) -> Unit,
    onSendToBuy: (BuyOrderDraft) -> Unit
) {
    val compactFormat = remember { DecimalFormat("#,##0") }
    val availableTranches = remember(tranches) { tranches.filter { it.status == "CASH_AVAILABLE" } }
    var pickedTrancheId by remember(availableTranches) {
        mutableStateOf(availableTranches.firstOrNull()?.trancheId ?: "")
    }

    val currentPrice = currentPriceStr.toDoubleOrNull() ?: 0.0
    val amountAvailable = amountAvailableStr.toDoubleOrNull() ?: 0.0
    val targetPercent = targetSellingPercentStr.toDoubleOrNull() ?: 3.0
    val stopLossPercent = stopLossPercentStr.toDoubleOrNull() ?: 1.5
    val estimatedCharges = estimatedChargesStr.toDoubleOrNull() ?: 50.0

    // Calculations
    val stocksCanBuy = if (currentPrice > 0.0) floor(amountAvailable / currentPrice).toInt() else 0
    val totalBuyingPrice = stocksCanBuy * currentPrice
    val unusedCash = (amountAvailable - totalBuyingPrice).coerceAtLeast(0.0)
    val stopLossDeltaPerShare = currentPrice * (stopLossPercent / 100.0)
    val stopLossPricePerShare = (currentPrice - stopLossDeltaPerShare).coerceAtLeast(0.0)
    val grossLossRisk = stocksCanBuy * stopLossDeltaPerShare
    val netLossRisk = if (stocksCanBuy > 0) grossLossRisk + estimatedCharges else 0.0
    val sellingPricePerStock = currentPrice * (1.0 + (targetPercent / 100.0))
    val totalSellingPrice = stocksCanBuy * sellingPricePerStock
    val grossProfitExpected = totalSellingPrice - totalBuyingPrice
    val netProfitExpected = if (stocksCanBuy > 0) grossProfitExpected - estimatedCharges else 0.0
    val breakEvenPrice = if (stocksCanBuy > 0) currentPrice + (estimatedCharges / stocksCanBuy) else 0.0
    val rrRatio = if (stopLossPercent > 0.0) targetPercent / stopLossPercent else 0.0
    val rrRewardWeight = (rrRatio / (1.0 + rrRatio)).toFloat().coerceIn(0.15f, 0.85f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Quick Tranche Capital Selector Chips
        if (availableTranches.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Quick Load Available Tranche Balance",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableTranches.forEach { tranche ->
                        val isPicked = pickedTrancheId == tranche.trancheId &&
                            (amountAvailableStr.toDoubleOrNull()?.toLong() == tranche.balance.toLong())
                        FilterChip(
                            selected = isPicked,
                            onClick = {
                                pickedTrancheId = tranche.trancheId
                                onAmountAvailableChange(
                                    if (tranche.balance % 1.0 == 0.0) tranche.balance.toLong().toString()
                                    else DecimalFormat("0.00").format(tranche.balance)
                                )
                            },
                            label = {
                                Text(
                                    text = "${tranche.trancheId} • ₹${compactFormat.format(tranche.balance)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        )
                    }
                }
            }
        }

        // Inputs Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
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
                    text = "Position Sizing Inputs",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = currentPriceStr,
                        onValueChange = onCurrentPriceChange,
                        label = { Text("Stock Price (₹)") },
                        placeholder = { Text("e.g. 245.50") },
                        leadingIcon = { Icon(Icons.Default.CurrencyRupee, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("calc_price_input"),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = amountAvailableStr,
                        onValueChange = onAmountAvailableChange,
                        label = { Text("Capital (₹)") },
                        placeholder = { Text("10000") },
                        leadingIcon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("calc_capital_input"),
                        singleLine = true
                    )
                }

                // Target / Stop Loss quick strategy presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Presets:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf("2% / 1%" to ("2.0" to "1.0"), "3% / 1.5%" to ("3.0" to "1.5"), "5% / 2%" to ("5.0" to "2.0")).forEach { (label, pair) ->
                        val active = targetSellingPercentStr == pair.first && stopLossPercentStr == pair.second
                        AssistChip(
                            onClick = {
                                onTargetSellingPercentChange(pair.first)
                                onStopLossPercentChange(pair.second)
                            },
                            label = { Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = targetSellingPercentStr,
                        onValueChange = onTargetSellingPercentChange,
                        label = { Text("Target (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = stopLossPercentStr,
                        onValueChange = onStopLossPercentChange,
                        label = { Text("Stop Loss (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = estimatedChargesStr,
                        onValueChange = onEstimatedChargesChange,
                        label = { Text("Fees (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.9f),
                        singleLine = true
                    )
                }
            }
        }

        // Projections & Risk-Reward Card
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
            ),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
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
                            text = "Stocks You Can Buy",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                        Text(
                            text = "$stocksCanBuy shares",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Break-Even Price",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        )
                        Text(
                            text = if (stocksCanBuy > 0) "₹${decimalFormat.format(breakEvenPrice)}" else "—",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Unused: ₹${decimalFormat.format(unusedCash)}",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Risk-to-Reward Visual Ratio Bar
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Risk : Reward Ratio",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val rrQualityColor = when {
                                rrRatio >= 2.0 -> BrandGreen
                                rrRatio >= 1.5 -> BrandAmber
                                else -> BrandRose
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = rrQualityColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "1 : ${DecimalFormat("0.00").format(rrRatio)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = rrQualityColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight((1f - rrRewardWeight).coerceAtLeast(0.1f))
                                    .fillMaxHeight()
                                    .background(BrandRose)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Box(
                                modifier = Modifier
                                    .weight(rrRewardWeight.coerceAtLeast(0.1f))
                                    .fillMaxHeight()
                                    .background(BrandGreen)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Risk -${stopLossPercent}%", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BrandRose)
                            Text("Target +${targetPercent}%", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BrandGreen)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f))

                // Buy / Sell / Risk 3-Row Breakdown
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Buying Price", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${decimalFormat.format(currentPrice)}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Total Buying Cost", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${decimalFormat.format(totalBuyingPrice)}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Target Selling Price", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${decimalFormat.format(sellingPricePerStock)}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Net Profit (after ₹${compactFormat.format(estimatedCharges)} fees)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = formatSignedCurrency(netProfitExpected, decimalFormat),
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            color = if (netProfitExpected >= 0) BrandGreen else BrandRose
                        )
                        if (stocksCanBuy > 0) {
                            Text(
                                text = "Gross +₹${decimalFormat.format(grossProfitExpected)}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Stop Loss Price", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${decimalFormat.format(stopLossPricePerShare)}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Max Loss Risk (incl. fees)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "-₹${decimalFormat.format(netLossRisk)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = BrandRose
                        )
                    }
                }

                // One-Tap Send to Buy Order CTA
                Button(
                    onClick = {
                        onSendToBuy(
                            BuyOrderDraft(
                                trancheId = pickedTrancheId.ifBlank { availableTranches.firstOrNull()?.trancheId ?: "" },
                                buyPrice = currentPrice,
                                quantity = stocksCanBuy,
                                targetGainPercent = targetPercent,
                                stopLossPercent = stopLossPercent
                            )
                        )
                    },
                    enabled = currentPrice > 0.0 && stocksCanBuy > 0,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("calc_send_to_buy_button")
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Use in Buy Order", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }

        SafeBottomSpacer(extraBottom = 24.dp, liftWithKeyboard = true)
    }
}

@Composable
fun BuyStockTab(
    viewModel: TrackWiseViewModel,
    tranches: List<TrancheState>,
    nowMillis: Long,
    editingTrade: StockTradeEntity? = null,
    draft: BuyOrderDraft? = null,
    onCancelEdit: () -> Unit = {},
    onSelectSellTrade: (StockTradeEntity) -> Unit = {},
    onBuySuccess: (String) -> Unit
) {
    val context = LocalContext.current
    val availableTranches = remember(tranches, editingTrade) {
        if (editingTrade != null) {
            tranches.filter { it.status == "CASH_AVAILABLE" || it.trancheId == editingTrade.trancheId }
        } else {
            tranches.filter { it.status == "CASH_AVAILABLE" }
        }
    }

    var selectedTrancheId by remember(editingTrade, draft?.requestToken) {
        mutableStateOf(
            editingTrade?.trancheId
                ?: draft?.trancheId?.takeIf { id -> availableTranches.any { it.trancheId == id } }
                ?: availableTranches.firstOrNull()?.trancheId
                ?: ""
        )
    }
    LaunchedEffect(availableTranches, editingTrade) {
        if (editingTrade == null && selectedTrancheId.isEmpty() && availableTranches.isNotEmpty()) {
            selectedTrancheId = availableTranches.first().trancheId
        }
    }

    var stockSymbol by remember(editingTrade, draft?.requestToken) {
        mutableStateOf(editingTrade?.stockName ?: draft?.stockSymbol ?: "RELIANCE")
    }
    var selectedExchange by remember(editingTrade) { mutableStateOf(editingTrade?.exchange ?: "NSE") }
    var buyPriceStr by remember(editingTrade, draft?.requestToken) {
        mutableStateOf(
            editingTrade?.buyPrice?.toString()
                ?: draft?.buyPrice?.let { DecimalFormat("0.##").format(it) }
                ?: ""
        )
    }
    var quantityStr by remember(editingTrade, draft?.requestToken) {
        mutableStateOf(
            editingTrade?.quantity?.toString()
                ?: draft?.quantity?.toString()
                ?: ""
        )
    }
    var targetGainPercentStr by remember(editingTrade, draft?.requestToken) {
        mutableStateOf(
            editingTrade?.targetGainPercent?.toString()
                ?: draft?.targetGainPercent?.toString()
                ?: "3.0"
        )
    }
    var stopLossPercentStr by remember(editingTrade, draft?.requestToken) {
        mutableStateOf(
            editingTrade?.stopLossPercent?.toString()
                ?: draft?.stopLossPercent?.toString()
                ?: "1.5"
        )
    }

    var buyDateTime by remember(editingTrade) {
        mutableStateOf(
            if (editingTrade?.date != null) {
                try {
                    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(editingTrade.date) ?: Date()
                } catch (_: Exception) {
                    Date()
                }
            } else {
                Date()
            }
        )
    }
    val dateFormatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    val moneyFormat = remember { DecimalFormat("#,##0.00") }

    var showStockDropdown by remember { mutableStateOf(false) }
    var showTrancheDropdown by remember { mutableStateOf(false) }

    val selectedTranche = tranches.firstOrNull { it.trancheId == selectedTrancheId }
    val availableBalance = selectedTranche?.balance ?: DEFAULT_TRANCHE_CAPITAL
    val buyPrice = buyPriceStr.toDoubleOrNull() ?: 0.0
    val quantity = quantityStr.toIntOrNull() ?: 0
    val targetGainPercent = targetGainPercentStr.toDoubleOrNull() ?: 3.0
    val stopLossPercent = stopLossPercentStr.toDoubleOrNull() ?: 1.5

    val maxAffordableQty = if (buyPrice > 0.0) floor(availableBalance / buyPrice).toInt() else 0
    val totalInvestment = buyPrice * quantity
    val remainingCash = availableBalance - totalInvestment
    val targetPrice = buyPrice * (1.0 + (targetGainPercent / 100.0))
    val stopLossPrice = buyPrice * (1.0 - (stopLossPercent / 100.0))
    val expectedProfit = totalInvestment * (targetGainPercent / 100.0)
    val maxLoss = totalInvestment * (stopLossPercent / 100.0)
    val previewDematMillis = remember(buyDateTime) { computeDematSettlementMillis(buyDateTime) }
    val previewEligibleMillis = remember(buyDateTime) { computeEligibleSellMillis(buyDateTime) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (editingTrade != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Editing Buy Position",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${editingTrade.stockName} (${editingTrade.trancheId})",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                        )
                    }
                    IconButton(onClick = onCancelEdit) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cancel Edit",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        InteractiveTrancheStatusStrip(
            tranches = tranches,
            nowMillis = nowMillis,
            selectedTrancheId = selectedTrancheId,
            onTrancheClick = { clicked ->
                when (clicked.status) {
                    "CASH_AVAILABLE" -> selectedTrancheId = clicked.trancheId
                    "ELIGIBLE_FOR_SELL" -> clicked.activeTrade?.let { onSelectSellTrade(it) }
                    else -> if (editingTrade?.trancheId == clicked.trancheId) selectedTrancheId = clicked.trancheId
                }
            }
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(18.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (editingTrade != null) "Modify Buy Order" else "Buy Order Entry",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    // NSE / BSE Segmented Toggle
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf("NSE", "BSE").forEach { ex ->
                            val active = selectedExchange == ex
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .clickable { selectedExchange = ex }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = ex,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (availableTranches.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BrandRose.copy(alpha = 0.1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BrandRose.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            text = "No tranches have cash available right now. Exit an eligible position or wait for T+1 settlement to unlock capital.",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandRose,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    // Tranche Selector (Themed Bottom Sheet)
                    AppDropdownTriggerField(
                        label = "Capital Tranche",
                        valueText = selectedTranche?.trancheId ?: selectedTrancheId,
                        subtitle = selectedTranche?.let { "₹${moneyFormat.format(it.balance)} available" },
                        badgeText = "CASH READY",
                        leadingIcon = AppSectionIcons.Finance,
                        leadingIconTint = BrandGreen,
                        expanded = showTrancheDropdown,
                        onClick = { showTrancheDropdown = true },
                        modifier = Modifier.fillMaxWidth().testTag("buy_tranche_selector")
                    )
                    AppThemedSelectorSheet(
                        visible = showTrancheDropdown,
                        title = "Select Capital Tranche",
                        subtitle = "Choose a cash-ready tranche for this Buy order",
                        headerIcon = AppSectionIcons.Finance,
                        headerIconTint = BrandGreen,
                        options = availableTranches.map { tranche ->
                            AppDropdownOption(
                                value = tranche.trancheId,
                                label = tranche.trancheId,
                                subtitle = "Available cash balance",
                                badgeText = "₹${moneyFormat.format(tranche.balance)}",
                                badgeColor = BrandGreen,
                                icon = AppSectionIcons.Finance,
                                iconTint = BrandGreen
                            )
                        },
                        selectedValue = selectedTrancheId,
                        onSelect = { selectedTrancheId = it },
                        onDismiss = { showTrancheDropdown = false },
                        showSearch = availableTranches.size >= 6,
                        searchPlaceholder = "Search tranche..."
                    )

                    // Stock Ticker Searchable Field + Browse Sheet
                    var showStockBrowseSheet by remember { mutableStateOf(false) }
                    Box {
                        OutlinedTextField(
                            value = stockSymbol,
                            onValueChange = {
                                stockSymbol = it.uppercase(Locale.US)
                                showStockDropdown = true
                            },
                            label = { Text("Stock Symbol / Ticker") },
                            placeholder = { Text("Search NSE/BSE stock...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = AppSectionIcons.StockMarket,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (stockSymbol.isNotEmpty()) {
                                        IconButton(onClick = {
                                            stockSymbol = ""
                                            showStockDropdown = true
                                        }) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear symbol", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(onClick = {
                                        showStockDropdown = false
                                        showStockBrowseSheet = true
                                    }) {
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = "Browse stocks")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("buy_symbol_input"),
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true
                        )
                        AppThemedDropdownMenu(
                            expanded = showStockDropdown,
                            onDismissRequest = { showStockDropdown = false },
                            properties = PopupProperties(focusable = false),
                            minWidth = 260.dp,
                            modifier = Modifier.heightIn(max = 280.dp)
                        ) {
                            val filtered = indianStocks.filter {
                                it.first.contains(stockSymbol, ignoreCase = true) ||
                                    it.second.contains(stockSymbol, ignoreCase = true)
                            }
                            (filtered.ifEmpty { indianStocks }).take(10).forEach { (symbol, name) ->
                                AppThemedDropdownItem(
                                    text = symbol,
                                    subtitle = name,
                                    leadingIcon = AppSectionIcons.StockMarket,
                                    leadingIconTint = MaterialTheme.colorScheme.primary,
                                    selected = stockSymbol.equals(symbol, ignoreCase = true),
                                    onClick = {
                                        stockSymbol = symbol
                                        showStockDropdown = false
                                    }
                                )
                            }
                        }
                    }
                    AppThemedSelectorSheet(
                        visible = showStockBrowseSheet,
                        title = "Select Stock Ticker",
                        subtitle = "Search NSE/BSE stocks by ticker or company name",
                        headerIcon = AppSectionIcons.StockMarket,
                        headerIconTint = MaterialTheme.colorScheme.primary,
                        options = indianStocks.map { (symbol, name) ->
                            AppDropdownOption(
                                value = symbol,
                                label = symbol,
                                subtitle = name,
                                icon = AppSectionIcons.StockMarket,
                                iconTint = MaterialTheme.colorScheme.primary,
                                searchKeywords = "$symbol $name"
                            )
                        },
                        selectedValue = stockSymbol,
                        onSelect = { stockSymbol = it },
                        onDismiss = { showStockBrowseSheet = false },
                        showSearch = true,
                        searchPlaceholder = "Search ticker or company..."
                    )

                    // Buy Date & Time Picker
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
                            leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { triggerDatePickerBuy() }
                        )
                    }

                    // Buy Price + Quantity with Auto-Fill Max Shares
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = buyPriceStr,
                            onValueChange = { buyPriceStr = it },
                            label = { Text("Buy Price (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("buy_price_input"),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = quantityStr,
                            onValueChange = { quantityStr = it },
                            label = { Text("Quantity") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            trailingIcon = {
                                if (maxAffordableQty > 0) {
                                    TextButton(
                                        onClick = { quantityStr = maxAffordableQty.toString() },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("buy_max_shares_btn")
                                    ) {
                                        Text(
                                            text = "MAX ($maxAffordableQty)",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.15f).testTag("buy_qty_input"),
                            singleLine = true
                        )
                    }

                    // Budget feedback notice when investment exceeds tranche balance
                    if (totalInvestment > availableBalance && editingTrade == null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = BrandAmber.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = BrandAmber, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Exceeds $selectedTrancheId balance by ₹${moneyFormat.format(totalInvestment - availableBalance)}. Tap MAX ($maxAffordableQty) to fit.",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandAmber
                                )
                            }
                        }
                    }

                    // Target Gain % & Stop Loss %
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = targetGainPercentStr,
                            onValueChange = { targetGainPercentStr = it },
                            label = { Text("Target Gain %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = stopLossPercentStr,
                            onValueChange = { stopLossPercentStr = it },
                            label = { Text("Stop Loss %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }

                    // Order & Settlement Timeline Preview
                    if (buyPrice > 0.0 && quantity > 0) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Total Investment", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("₹${moneyFormat.format(totalInvestment)}", fontWeight = FontWeight.Black, fontSize = 13.sp)
                                }
                                if (remainingCash >= 0.0) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Cash Left in Tranche", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("₹${moneyFormat.format(remainingCash)}", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Target (+${targetGainPercent}%)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("₹${moneyFormat.format(targetPrice)} (+₹${moneyFormat.format(expectedProfit)})", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = BrandGreen)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Stop Loss (-${stopLossPercent}%)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("₹${moneyFormat.format(stopLossPrice)} (-₹${moneyFormat.format(maxLoss)})", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = BrandRose)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("T+1 Demat Alert", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatIstTimestamp(previewDematMillis), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = BrandOrange)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("T+2 Sell Eligible", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatIstTimestamp(previewEligibleMillis), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = BrandViolet)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (selectedTrancheId.isEmpty() || stockSymbol.isBlank() || buyPrice <= 0.0 || quantity <= 0) {
                                return@Button
                            }
                            val dematSettlementTime = computeDematSettlementMillis(buyDateTime)
                            val eligibleSellTime = computeEligibleSellMillis(buyDateTime)

                            val trade = if (editingTrade != null) {
                                editingTrade.copy(
                                    stockName = stockSymbol.trim(),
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
                                    stockName = stockSymbol.trim(),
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
                                val t1Message = "${trade.stockName} (${trade.trancheId}) has settled into Demat. Set your GTT Target (₹${df.format(targetPrice)}) and Stop Loss (₹${df.format(stopLossPrice)})."
                                scheduleStockAlert(context, "Settlement Confirmed", t1Message, dematSettlementTime)

                                val t2AlertMillis = eligibleSellTime - (15L * 60_000L) // 9:00 AM IST
                                val t2Message = "${trade.stockName} is now legally and Islamically eligible for market exit."
                                scheduleStockAlert(context, "Sell Eligibility Active", t2Message, t2AlertMillis)
                            }

                            onBuySuccess(
                                if (editingTrade != null) "Updated ${trade.stockName} buy order"
                                else "Logged Buy: ${trade.quantity} ${trade.stockName} in ${trade.trancheId}"
                            )
                        },
                        enabled = selectedTrancheId.isNotEmpty() && stockSymbol.isNotBlank() && buyPrice > 0.0 && quantity > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("submit_buy_order_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (editingTrade != null) "Save Buy Changes" else "Submit Buy Order",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        SafeBottomSpacer(extraBottom = 24.dp, liftWithKeyboard = true)
    }
}

@Composable
fun SellStockTab(
    viewModel: TrackWiseViewModel,
    tranches: List<TrancheState>,
    trades: List<StockTradeEntity>,
    nowMillis: Long,
    editingTrade: StockTradeEntity? = null,
    preselectedTradeId: String? = null,
    onCancelEdit: () -> Unit = {},
    onSelectBuyTranche: (TrancheState) -> Unit = {},
    onSellSuccess: (String) -> Unit
) {
    val context = LocalContext.current
    val activeTrades = remember(trades, editingTrade) {
        if (editingTrade != null) {
            trades.filter { !it.isClosed || it.id == editingTrade.id }
        } else {
            trades.filter { !it.isClosed }
        }
    }

    var selectedTradeId by remember(editingTrade, preselectedTradeId) {
        mutableStateOf(
            editingTrade?.id
                ?: preselectedTradeId?.takeIf { id -> activeTrades.any { it.id == id } }
                ?: activeTrades.firstOrNull { nowMillis >= it.eligibleSellTime }?.id
                ?: activeTrades.firstOrNull()?.id
                ?: ""
        )
    }

    LaunchedEffect(activeTrades, editingTrade) {
        if (editingTrade == null && activeTrades.none { it.id == selectedTradeId } && activeTrades.isNotEmpty()) {
            selectedTradeId = activeTrades.firstOrNull { nowMillis >= it.eligibleSellTime }?.id ?: activeTrades.first().id
        }
    }

    val selectedTrade = activeTrades.find { it.id == selectedTradeId }
    val moneyFormat = remember { DecimalFormat("#,##0.00") }
    val plainPriceFormat = remember { DecimalFormat("0.00") }

    var sellPriceStr by remember(editingTrade, selectedTrade?.id) {
        mutableStateOf(
            if (editingTrade != null && editingTrade.id == selectedTrade?.id) {
                editingTrade.sellPrice?.toString() ?: ""
            } else {
                ""
            }
        )
    }

    val dynamicReasons = remember(selectedTrade?.id, selectedTrade?.targetGainPercent, selectedTrade?.stopLossPercent) {
        val tgt = selectedTrade?.targetGainPercent ?: 3.0
        val sl = selectedTrade?.stopLossPercent ?: 1.5
        listOf(
            "Target Hit (+${tgt}%)",
            "Stop Loss Hit (-${sl}%)",
            "Break-Even Exit",
            "Technical Exit / Trailing Stop",
            "Time-based Exit"
        )
    }

    var exitReason by remember(editingTrade, selectedTrade?.id) {
        mutableStateOf(
            if (editingTrade != null && editingTrade.id == selectedTrade?.id && !editingTrade.exitReason.isNullOrBlank()) {
                editingTrade.exitReason
            } else {
                dynamicReasons.first()
            }
        )
    }

    var deductionsStr by remember(editingTrade, selectedTrade?.id) {
        mutableStateOf(
            if (editingTrade != null && editingTrade.id == selectedTrade?.id) {
                editingTrade.deductions?.toString() ?: editingTrade.taxAmount.toString()
            } else {
                "50.00"
            }
        )
    }

    var sellDateTime by remember(editingTrade) {
        mutableStateOf(
            if (editingTrade?.sellDate != null) {
                try {
                    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).parse(editingTrade.sellDate) ?: Date()
                } catch (_: Exception) {
                    Date()
                }
            } else {
                Date()
            }
        )
    }

    val dateFormatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    var showHoldingDropdown by remember { mutableStateOf(false) }
    var showReasonDropdown by remember { mutableStateOf(false) }
    var showSellPriceSuggestions by remember { mutableStateOf(false) }

    val sellPrice = sellPriceStr.toDoubleOrNull() ?: 0.0
    val deductions = deductionsStr.toDoubleOrNull() ?: 50.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (editingTrade != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Editing Sell Execution",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${editingTrade.stockName} (${editingTrade.trancheId})",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                        )
                    }
                    IconButton(onClick = onCancelEdit) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cancel Edit",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        InteractiveTrancheStatusStrip(
            tranches = tranches,
            nowMillis = nowMillis,
            selectedTrancheId = selectedTrade?.trancheId,
            onTrancheClick = { clicked ->
                when (clicked.status) {
                    "ELIGIBLE_FOR_SELL", "AWAITING_DEMAT_SETTLEMENT" -> clicked.activeTrade?.let { selectedTradeId = it.id }
                    "CASH_AVAILABLE" -> onSelectBuyTranche(clicked)
                }
            }
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(18.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (editingTrade != null) "Modify Sell Order" else "Sell / Exit Execution",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                if (activeTrades.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
                            Text(
                                text = "No open positions to sell",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tap any Cash Ready tranche above to open a new Buy position.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    // Holding Selector (Themed Bottom Sheet)
                    AppDropdownTriggerField(
                        label = "Holding to Exit",
                        valueText = selectedTrade?.let { "${it.trancheId}: ${it.stockName}" } ?: "Select Holding",
                        subtitle = selectedTrade?.let { "${it.quantity} shares @ ₹${moneyFormat.format(it.buyPrice)}" },
                        badgeText = selectedTrade?.let { if (nowMillis >= it.eligibleSellTime) "READY" else "T+1" },
                        leadingIcon = AppSectionIcons.StockMarket,
                        leadingIconTint = if (selectedTrade != null && nowMillis >= selectedTrade.eligibleSellTime) BrandGreen else BrandOrange,
                        expanded = showHoldingDropdown,
                        onClick = { showHoldingDropdown = true },
                        modifier = Modifier.fillMaxWidth().testTag("sell_holding_selector")
                    )
                    AppThemedSelectorSheet(
                        visible = showHoldingDropdown,
                        title = "Select Holding to Exit",
                        subtitle = "Active positions across your capital tranches",
                        headerIcon = AppSectionIcons.StockMarket,
                        headerIconTint = MaterialTheme.colorScheme.primary,
                        options = activeTrades.map { trade ->
                            val ready = nowMillis >= trade.eligibleSellTime
                            AppDropdownOption(
                                value = trade.id,
                                label = "${trade.trancheId}: ${trade.stockName}",
                                subtitle = if (ready) {
                                    "${trade.quantity} shares @ ₹${moneyFormat.format(trade.buyPrice)} • Eligible for Sell"
                                } else {
                                    "${trade.quantity} shares • T+1 Clearing (${formatCountdown(trade.eligibleSellTime, nowMillis)})"
                                },
                                badgeText = if (ready) "READY" else "LOCKED",
                                badgeColor = if (ready) BrandGreen else BrandOrange,
                                icon = AppSectionIcons.StockMarket,
                                iconTint = if (ready) BrandGreen else BrandOrange,
                                searchKeywords = "${trade.trancheId} ${trade.stockName}"
                            )
                        },
                        selectedValue = selectedTradeId,
                        onSelect = { selectedTradeId = it },
                        onDismiss = { showHoldingDropdown = false },
                        showSearch = activeTrades.size >= 5,
                        searchPlaceholder = "Search holding or tranche..."
                    )

                    if (selectedTrade != null) {
                        val heldDays = calculateHoldingDays(selectedTrade.date)
                        val investedCapital = selectedTrade.buyPrice * selectedTrade.quantity

                        // Holding Context Strip
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Buy ₹${moneyFormat.format(selectedTrade.buyPrice)} × ${selectedTrade.quantity}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text("Bought ${selectedTrade.date} • Held ${heldDays}d", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Invested", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("₹${moneyFormat.format(investedCapital)}", fontSize = 13.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }

                        val isSettled = editingTrade != null || nowMillis >= selectedTrade.eligibleSellTime

                        if (!isSettled) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = BrandOrange.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, BrandOrange.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.LockClock, contentDescription = null, tint = BrandOrange)
                                        Text(
                                            text = "T+1 Clearing Lock Active",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = BrandOrange
                                        )
                                    }
                                    Text(
                                        text = "Shares are settling into your Demat account. Sell unlocks in ${formatCountdown(selectedTrade.eligibleSellTime, nowMillis)} (${formatIstTimestamp(selectedTrade.eligibleSellTime)}) to maintain delivery possession.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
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
                                    leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clickable { triggerDatePickerSell() }
                                )
                            }

                            val targetSuggestion = selectedTrade.buyPrice * (1.0 + (selectedTrade.targetGainPercent / 100.0))
                            val stopLossSuggestion = selectedTrade.buyPrice * (1.0 - (selectedTrade.stopLossPercent / 100.0))
                            val breakEvenSuggestion = if (selectedTrade.quantity > 0) {
                                selectedTrade.buyPrice + (deductions / selectedTrade.quantity)
                            } else selectedTrade.buyPrice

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
                                            Icon(Icons.Default.Lightbulb, contentDescription = "Price suggestions", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("sell_price_input"),
                                    singleLine = true
                                )

                                AppThemedDropdownMenu(
                                    expanded = showSellPriceSuggestions,
                                    onDismissRequest = { showSellPriceSuggestions = false },
                                    properties = PopupProperties(focusable = false),
                                    minWidth = 250.dp
                                ) {
                                    AppThemedDropdownItem(
                                        text = "Target Price",
                                        subtitle = "₹${plainPriceFormat.format(targetSuggestion)}",
                                        badgeText = "+${selectedTrade.targetGainPercent}%",
                                        badgeColor = BrandGreen,
                                        leadingIcon = Icons.Default.TrendingUp,
                                        leadingIconTint = BrandGreen,
                                        onClick = {
                                            sellPriceStr = plainPriceFormat.format(targetSuggestion)
                                            exitReason = dynamicReasons[0]
                                            showSellPriceSuggestions = false
                                        }
                                    )
                                    AppThemedDropdownItem(
                                        text = "Break-Even",
                                        subtitle = "₹${plainPriceFormat.format(breakEvenSuggestion)} (incl. fees)",
                                        badgeText = "0%",
                                        badgeColor = MaterialTheme.colorScheme.primary,
                                        leadingIcon = Icons.Default.Balance,
                                        leadingIconTint = MaterialTheme.colorScheme.primary,
                                        onClick = {
                                            sellPriceStr = plainPriceFormat.format(breakEvenSuggestion)
                                            exitReason = dynamicReasons[2]
                                            showSellPriceSuggestions = false
                                        }
                                    )
                                    AppThemedDropdownItem(
                                        text = "Stop Loss",
                                        subtitle = "₹${plainPriceFormat.format(stopLossSuggestion)}",
                                        badgeText = "-${selectedTrade.stopLossPercent}%",
                                        badgeColor = BrandRose,
                                        leadingIcon = Icons.Default.TrendingDown,
                                        leadingIconTint = BrandRose,
                                        onClick = {
                                            sellPriceStr = plainPriceFormat.format(stopLossSuggestion)
                                            exitReason = dynamicReasons[1]
                                            showSellPriceSuggestions = false
                                        }
                                    )
                                }
                            }

                            // One-Tap Sell Price Quick-Fill Chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AssistChip(
                                    onClick = {
                                        sellPriceStr = plainPriceFormat.format(targetSuggestion)
                                        exitReason = dynamicReasons[0]
                                    },
                                    label = {
                                        Text("Target ₹${plainPriceFormat.format(targetSuggestion)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BrandGreen)
                                    },
                                    modifier = Modifier.testTag("sell_quick_target_chip")
                                )
                                AssistChip(
                                    onClick = {
                                        sellPriceStr = plainPriceFormat.format(breakEvenSuggestion)
                                        exitReason = dynamicReasons[2]
                                    },
                                    label = {
                                        Text("Break-Even ₹${plainPriceFormat.format(breakEvenSuggestion)}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    },
                                    modifier = Modifier.testTag("sell_quick_breakeven_chip")
                                )
                                AssistChip(
                                    onClick = {
                                        sellPriceStr = plainPriceFormat.format(stopLossSuggestion)
                                        exitReason = dynamicReasons[1]
                                    },
                                    label = {
                                        Text("SL ₹${plainPriceFormat.format(stopLossSuggestion)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BrandRose)
                                    },
                                    modifier = Modifier.testTag("sell_quick_sl_chip")
                                )
                            }

                            // Exit Reason Selector
                            Box {
                                AppDropdownTriggerField(
                                    label = "Exit Reason",
                                    valueText = exitReason,
                                    leadingIcon = when {
                                        exitReason.contains("Target", ignoreCase = true) -> Icons.Default.TrendingUp
                                        exitReason.contains("Stop", ignoreCase = true) -> Icons.Default.TrendingDown
                                        else -> AppSectionIcons.StockMarket
                                    },
                                    leadingIconTint = when {
                                        exitReason.contains("Target", ignoreCase = true) -> BrandGreen
                                        exitReason.contains("Stop", ignoreCase = true) -> BrandRose
                                        else -> MaterialTheme.colorScheme.primary
                                    },
                                    expanded = showReasonDropdown,
                                    onClick = { showReasonDropdown = true },
                                    modifier = Modifier.fillMaxWidth().testTag("sell_exit_reason_selector")
                                )
                                AppThemedOptionsMenu(
                                    expanded = showReasonDropdown,
                                    onDismissRequest = { showReasonDropdown = false },
                                    options = dynamicReasons.map { reason ->
                                        val isTarget = reason.contains("Target", ignoreCase = true)
                                        val isStop = reason.contains("Stop", ignoreCase = true)
                                        AppDropdownOption(
                                            value = reason,
                                            label = reason,
                                            icon = when {
                                                isTarget -> Icons.Default.TrendingUp
                                                isStop -> Icons.Default.TrendingDown
                                                else -> AppSectionIcons.StockMarket
                                            },
                                            iconTint = when {
                                                isTarget -> BrandGreen
                                                isStop -> BrandRose
                                                else -> MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    },
                                    selectedValue = exitReason,
                                    onSelect = { exitReason = it },
                                    minWidth = 240.dp
                                )
                            }

                            // Brokerage & Statutory Deductions + Quick Chips
                            OutlinedTextField(
                                value = deductionsStr,
                                onValueChange = { deductionsStr = it },
                                label = { Text("Brokerage & Statutory Deductions (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("25", "50", "75", "100").forEach { fee ->
                                    FilterChip(
                                        selected = deductionsStr == fee || deductionsStr == "$fee.00",
                                        onClick = { deductionsStr = "$fee.00" },
                                        label = { Text("₹$fee", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Live Realized P&L Preview
                            if (sellPrice > 0.0) {
                                val grossPnL = (sellPrice - selectedTrade.buyPrice) * selectedTrade.quantity
                                val netPnL = grossPnL - deductions
                                val netReturnPercent = if (investedCapital > 0.0) (netPnL / investedCapital) * 100.0 else 0.0
                                val profitColor = if (netPnL >= 0.0) BrandGreen else BrandRose

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = profitColor.copy(alpha = 0.08f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, profitColor.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Gross P&L", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(formatSignedCurrency(grossPnL, moneyFormat), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (grossPnL >= 0) BrandGreen else BrandRose)
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Deductions", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("-₹${moneyFormat.format(deductions)}", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                        }
                                        HorizontalDivider(color = profitColor.copy(alpha = 0.16f))
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Net Realized P&L", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                            Text(formatSignedCurrency(netPnL, moneyFormat), fontWeight = FontWeight.Black, fontSize = 15.sp, color = profitColor)
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Net Return", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                text = "${if (netReturnPercent >= 0) "+" else ""}${DecimalFormat("0.00").format(netReturnPercent)}%",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = profitColor
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (sellPrice <= 0.0) return@Button

                                    val grossPnL = (sellPrice - selectedTrade.buyPrice) * selectedTrade.quantity
                                    val netPnL = grossPnL - deductions
                                    val fundsSettledTime = computeFundsSettledMillis(sellDateTime)

                                    val closedTrade = selectedTrade.copy(
                                        profit = if (netPnL >= 0.0) netPnL else 0.0,
                                        loss = if (netPnL < 0.0) -netPnL else 0.0,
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
                                        val trancheNow = tranches.firstOrNull { it.trancheId == selectedTrade.trancheId }
                                        val replenishedCapital = (trancheNow?.balance ?: DEFAULT_TRANCHE_CAPITAL) + netPnL
                                        val df = DecimalFormat("#,##0.00")
                                        val replenishMessage = "${selectedTrade.trancheId} capital (₹${df.format(replenishedCapital)}) has cleared. Ready to deploy into a new setup."
                                        scheduleStockAlert(context, "Capital Replenished", replenishMessage, fundsSettledTime)
                                    }

                                    onSellSuccess(
                                        if (editingTrade != null) "Updated ${selectedTrade.stockName} exit"
                                        else "Closed ${selectedTrade.stockName}: ${formatSignedCurrency(netPnL, moneyFormat)}"
                                    )
                                },
                                enabled = sellPrice > 0.0 && (editingTrade != null || sellDateTime.time >= selectedTrade.eligibleSellTime),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("submit_sell_order_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = if (editingTrade != null) "Save Sell Changes" else "Execute Sell Order",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        SafeBottomSpacer(extraBottom = 24.dp, liftWithKeyboard = true)
    }
}
