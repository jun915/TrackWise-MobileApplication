package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.data.TrackWiseDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FinanceStocksWidgetProvider : AppWidgetProvider() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        scope.launch {
            try {
                for (id in appWidgetIds) {
                    renderWidget(context, appWidgetManager, id)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            val pendingResult = goAsync()
            scope.launch {
                try {
                    val manager = AppWidgetManager.getInstance(context)
                    val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
                        ?: manager.getAppWidgetIds(ComponentName(context, FinanceStocksWidgetProvider::class.java))
                    for (id in ids) {
                        renderWidget(context, manager, id)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private suspend fun renderWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
        try {
            val dao = TrackWiseDatabase.getDatabase(context).trackWiseDao()
            val userId = TrackWiseWidgetKit.resolveActiveUserId(context, dao)
            val palette = TrackWiseWidgetKit.resolveTheme(context)
            val now = Date()
            val currentMonthStr = SimpleDateFormat("yyyy-MM", Locale.US).format(now)
            val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.US).format(now)

            val views = RemoteViews(context.packageName, R.layout.widget_finance_stocks_layout)
            views.setInt(R.id.widget_finance_root, "setBackgroundResource", palette.cardBgRes)
            views.setInt(R.id.tile_cash_flow, "setBackgroundResource", palette.tileBgRes)
            views.setInt(R.id.tile_stock_pulse, "setBackgroundResource", palette.tileBgRes)
            views.setTextColor(R.id.txt_finance_header, palette.textPrimary)
            views.setTextColor(R.id.txt_finance_month, palette.textSecondary)
            views.setTextViewText(R.id.txt_finance_month, monthLabel)
            views.setTextColor(R.id.lbl_cashflow, palette.textMuted)
            views.setTextColor(R.id.lbl_stocks, palette.textMuted)
            views.setTextColor(R.id.txt_cashflow_split, palette.textSecondary)
            views.setTextColor(R.id.txt_stocks_open, palette.textSecondary)

            TrackWiseWidgetKit.applySafeTextSizes(
                context, views,
                R.id.txt_finance_header to 13f,
                R.id.txt_finance_month to 10f,
                R.id.btn_fin_add_expense to 10f,
                R.id.btn_fin_open_stocks to 10f,
                R.id.lbl_cashflow to 9f,
                R.id.txt_cashflow_net to 17f,
                R.id.txt_cashflow_split to 10f,
                R.id.lbl_stocks to 9f,
                R.id.txt_stocks_pnl to 17f,
                R.id.txt_stocks_open to 10f,
                R.id.txt_stocks_settlement to 9f
            )

            views.setImageViewBitmap(
                R.id.img_finance_badge,
                TrackWiseWidgetGraphics.drawHeaderBadge("finance", TrackWiseWidgetKit.adjustAlpha(palette.emerald, 0.2f), palette.emerald)
            )

            // Monthly Finance Cash Flow
            val monthLogs = dao.getFinanceLogsForUser(userId).filter { it.date.startsWith(currentMonthStr) }
            val income = monthLogs.filter { it.type == "income" }.sumOf { it.amount }
            val expense = monthLogs.filter { it.type == "expense" }.sumOf { it.amount }
            val savings = monthLogs.filter { it.type == "savings" }.sumOf { it.amount }
            val net = income - (expense + savings)

            views.setTextViewText(R.id.txt_cashflow_net, TrackWiseWidgetKit.formatCurrencyCompact(net))
            views.setTextColor(R.id.txt_cashflow_net, if (net >= 0) palette.emerald else palette.rose)
            views.setTextViewText(
                R.id.txt_cashflow_split,
                "In ${TrackWiseWidgetKit.formatCurrencyCompact(income)} • Out ${TrackWiseWidgetKit.formatCurrencyCompact(expense)}"
            )
            views.setImageViewBitmap(
                R.id.img_cashflow_bar,
                TrackWiseWidgetGraphics.drawStackedBar(
                    segments = listOf(
                        income.toFloat() to palette.emerald,
                        expense.toFloat() to palette.rose,
                        savings.toFloat() to palette.violet
                    ),
                    trackColor = palette.ringTrack
                )
            )

            // Stock Market P&L & Settlements
            val trades = dao.getStockTradesForUser(userId)
            val totalPnL = trades.sumOf { it.netRealizedPnL ?: it.netProfit }
            val openHoldings = trades.count { !it.isClosed }
            val nowMs = System.currentTimeMillis()
            val pendingT1 = trades.count { !it.isClosed && it.dematSettlementTime > nowMs }
            val pendingT2 = trades.count { it.isClosed && !it.isFundsSettled && (it.fundsSettledTime ?: 0L) > nowMs }

            views.setTextViewText(
                R.id.txt_stocks_pnl,
                TrackWiseWidgetKit.formatCurrencyCompact(totalPnL, includeSign = true)
            )
            views.setTextColor(R.id.txt_stocks_pnl, if (totalPnL >= 0) palette.emerald else palette.rose)
            views.setTextViewText(R.id.txt_stocks_open, "$openHoldings open • ${trades.size} trades")

            if (pendingT1 > 0 || pendingT2 > 0) {
                views.setViewVisibility(R.id.txt_stocks_settlement, View.VISIBLE)
                val label = when {
                    pendingT1 > 0 && pendingT2 > 0 -> "$pendingT1 T+1 • $pendingT2 T+2"
                    pendingT1 > 0 -> "$pendingT1 T+1 pending"
                    else -> "$pendingT2 T+2 pending"
                }
                views.setTextViewText(R.id.txt_stocks_settlement, label)
            } else {
                views.setViewVisibility(R.id.txt_stocks_settlement, View.GONE)
            }

            // Button styles & Deep Links
            views.setInt(R.id.btn_fin_add_expense, "setBackgroundResource", palette.accentPillRes)
            views.setTextColor(R.id.btn_fin_add_expense, Color.WHITE)
            views.setInt(R.id.btn_fin_open_stocks, "setBackgroundResource", palette.pillBgRes)
            views.setTextColor(R.id.btn_fin_open_stocks, palette.textPrimary)

            views.setOnClickPendingIntent(
                R.id.widget_finance_root,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 6101, "finance")
            )
            views.setOnClickPendingIntent(
                R.id.tile_cash_flow,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 6102, "finance")
            )
            views.setOnClickPendingIntent(
                R.id.tile_stock_pulse,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(context, 6103, "stock_market")
            )
            views.setOnClickPendingIntent(
                R.id.btn_fin_add_expense,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(
                    context, 6104, "finance", quickAction = TrackWiseWidgetKit.QUICK_ADD_EXPENSE
                )
            )
            views.setOnClickPendingIntent(
                R.id.btn_fin_open_stocks,
                TrackWiseWidgetKit.createDeepLinkPendingIntent(
                    context, 6105, "stock_market", quickAction = TrackWiseWidgetKit.QUICK_ADD_TRADE
                )
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
