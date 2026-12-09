package com.example.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.*
import org.json.JSONArray
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Shared global time-range filter across all Analytics tabs.
 */
enum class AnalyticsTimeRange(val shortLabel: String, val fullLabel: String, val days: Int?) {
    D7("7D", "Last 7 Days", 7),
    D30("30D", "Last 30 Days", 30),
    M3("3M", "Last 3 Months", 90),
    Y1("1Y", "Last 12 Months", 365),
    ALL("All", "All Time", null)
}

/**
 * All 13 Analytics sections: Overview hub + 12 dedicated section tabs.
 */
enum class AnalyticsSectionTab(
    val id: String,
    val label: String,
    val accent: Color
) {
    OVERVIEW("overview", "Overview", BrandViolet),
    FINANCE("finance", "Finance", BrandGreen),
    STOCKS("stocks", "Stocks", BrandCyan),
    TASKS("tasks", "Tasks", BrandIndigo),
    HABITS("habits", "Habits", BrandCyan),
    HABIT_BREAKER("habit_breaker", "Breaker", BrandRose),
    HEALTH("health", "Health", Color(0xFFE11D48)),
    FOCUS("focus", "Focus", BrandViolet),
    NOTES("notes", "Notes", BrandAmber),
    OCCASIONS("occasions", "Occasions", BrandPink),
    WISHLIST("wishlist", "Wishlist", BrandOrange),
    GROCERIES("groceries", "Groceries", BrandGreen),
    TASBIH("tasbih", "Tasbih", Color(0xFF10B981));

    val icon: ImageVector
        get() = when (this) {
            OVERVIEW -> AppSectionIcons.Analytics
            FINANCE -> AppSectionIcons.Finance
            STOCKS -> AppSectionIcons.StockMarket
            TASKS -> AppSectionIcons.Tasks
            HABITS -> AppSectionIcons.Habits
            HABIT_BREAKER -> AppSectionIcons.HabitBreaker
            HEALTH -> AppSectionIcons.Health
            FOCUS -> AppSectionIcons.Focus
            NOTES -> AppSectionIcons.Notes
            OCCASIONS -> AppSectionIcons.Countdown
            WISHLIST -> AppSectionIcons.Wishlist
            GROCERIES -> AppSectionIcons.Grocery
            TASBIH -> AppSectionIcons.Tasbih
        }
}

data class AnalyticsKpiItem(
    val label: String,
    val value: String,
    val deltaText: String? = null,
    val deltaPositive: Boolean? = null, // true = green, false = rose, null = neutral
    val accent: Color,
    val icon: ImageVector
)

data class ChartSeriesPoint(
    val label: String,
    val value: Float,
    val fullLabel: String = label,
    val detail: String = "",
    val color: Color? = null
)

data class MultiSeriesLine(
    val name: String,
    val color: Color,
    val values: List<Float>
)

data class GroupedBarEntry(
    val label: String,
    val fullLabel: String = label,
    val values: List<Float>,
    val detail: String = ""
)

data class HorizontalBarItem(
    val label: String,
    val value: Float,
    val formattedValue: String,
    val color: Color,
    val subtitle: String = "",
    val secondaryValue: Float = 0f,
    val secondaryColor: Color? = null,
    val maxValueOverride: Float? = null
)

data class DonutSliceItem(
    val label: String,
    val value: Float,
    val formattedValue: String,
    val color: Color,
    val subtitle: String = ""
)

data class HeatmapDayCell(
    val dateKey: String, // YYYY-MM-DD
    val displayLabel: String, // e.g. "Dec 8"
    val count: Int,
    val detail: String = ""
)

data class QuadrantPoint(
    val label: String,
    val xFraction: Float, // 0f..1f
    val yFraction: Float, // 0f..1f
    val color: Color,
    val detail: String
)

data class RadialGaugeItem(
    val label: String,
    val progress: Float, // 0f..1f
    val centerText: String,
    val subtitle: String,
    val color: Color,
    val detail: String = subtitle
)

data class RadarAxisItem(
    val label: String,
    val score: Float, // 0f..100f
    val color: Color,
    val tab: AnalyticsSectionTab,
    val summaryText: String
)

object AnalyticsChartPalette {
    val vibrant = listOf(
        BrandViolet,
        BrandCyan,
        BrandGreen,
        BrandOrange,
        BrandPink,
        BrandAmber,
        BrandIndigo,
        BrandRose
    )

    fun colorAt(index: Int): Color = vibrant[abs(index) % vibrant.size]
}

/**
 * Pure Kotlin date, time-window, delta, and formatting utilities for Analytics.
 */
object AnalyticsHelpers {
    private val isoFormat get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val shortDayFormat get() = SimpleDateFormat("EEE", Locale.US)
    private val monthDayFormat get() = SimpleDateFormat("MMM d", Locale.US)
    private val shortMonthFormat get() = SimpleDateFormat("MMM", Locale.US)
    private val compactMoneyFmt get() = DecimalFormat("#,##0")
    private val oneDecimalFmt get() = DecimalFormat("#,##0.#")

    fun startOfTodayMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun parseDateMillis(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        // Support YYYY-MM-DD, YYYY-MM-DD HH:MM:SS, ISO timestamps
        val prefix = if (trimmed.length >= 10 && trimmed[4] == '-' && trimmed[7] == '-') {
            trimmed.substring(0, 10)
        } else {
            trimmed
        }
        return try {
            isoFormat.parse(prefix)?.time
        } catch (_: Exception) {
            // Try epoch millis string
            trimmed.toLongOrNull()
        }
    }

    fun toDateKey(millis: Long): String = isoFormat.format(Date(millis))

    fun toMonthDayLabel(millis: Long): String = monthDayFormat.format(Date(millis))

    fun toWeekdayLabel(millis: Long): String = shortDayFormat.format(Date(millis))

    fun toShortMonthLabel(millis: Long): String = shortMonthFormat.format(Date(millis))

    fun isInRange(dateStr: String?, range: AnalyticsTimeRange): Boolean {
        val days = range.days ?: return true
        val ms = parseDateMillis(dateStr) ?: return false
        val todayEnd = startOfTodayMillis() + 86_400_000L - 1L
        val start = startOfTodayMillis() - (days - 1).toLong() * 86_400_000L
        return ms in start..todayEnd
    }

    fun isInPreviousRange(dateStr: String?, range: AnalyticsTimeRange): Boolean {
        val days = range.days ?: return false
        val ms = parseDateMillis(dateStr) ?: return false
        val currentStart = startOfTodayMillis() - (days - 1).toLong() * 86_400_000L
        val prevEnd = currentStart - 1L
        val prevStart = currentStart - days.toLong() * 86_400_000L
        return ms in prevStart..prevEnd
    }

    /**
     * Generates chronological date keys covering the last [days] ending today.
     */
    fun lastNDaysKeys(days: Int): List<Pair<String, Long>> {
        val todayMs = startOfTodayMillis()
        val result = ArrayList<Pair<String, Long>>(days)
        for (i in (days - 1) downTo 0) {
            val ms = todayMs - i.toLong() * 86_400_000L
            result.add(toDateKey(ms) to ms)
        }
        return result
    }

    /**
     * Aggregates daily map values into clean readable buckets depending on [range]:
     * - 7D -> 7 daily buckets
     * - 30D -> 10 buckets (3-day bins) or 7-15 clean bins
     * - 3M -> 12 weekly buckets
     * - 1Y / ALL -> 12 monthly buckets
     */
    fun aggregateDailyMapToBuckets(
        dailyValues: Map<String, Float>,
        range: AnalyticsTimeRange,
        averageMode: Boolean = false
    ): List<ChartSeriesPoint> {
        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return when (range) {
            AnalyticsTimeRange.D7 -> {
                lastNDaysKeys(7).map { (key, ms) ->
                    val v = dailyValues[key] ?: 0f
                    ChartSeriesPoint(
                        label = toWeekdayLabel(ms),
                        value = v,
                        fullLabel = toMonthDayLabel(ms)
                    )
                }
            }
            AnalyticsTimeRange.D30 -> {
                // 10 buckets of 3 days each for clean, readable mobile bars/lines
                val all30 = lastNDaysKeys(30)
                (0 until 10).map { binIdx ->
                    val slice = all30.subList(binIdx * 3, (binIdx + 1) * 3)
                    val vals = slice.mapNotNull { (k, _) -> dailyValues[k] }
                    val v = if (averageMode) {
                        if (vals.isEmpty()) 0f else vals.average().toFloat()
                    } else {
                        vals.sum()
                    }
                    val firstLabel = toMonthDayLabel(slice.first().second)
                    val lastLabel = toMonthDayLabel(slice.last().second)
                    ChartSeriesPoint(
                        label = SimpleDateFormat("d/M", Locale.US).format(Date(slice.last().second)),
                        value = v,
                        fullLabel = "$firstLabel – $lastLabel"
                    )
                }
            }
            AnalyticsTimeRange.M3 -> {
                // 12 weekly buckets (84 days)
                val all84 = lastNDaysKeys(84)
                (0 until 12).map { w ->
                    val slice = all84.subList(w * 7, (w + 1) * 7)
                    val vals = slice.mapNotNull { (k, _) -> dailyValues[k] }
                    val v = if (averageMode) {
                        if (vals.isEmpty()) 0f else vals.average().toFloat()
                    } else {
                        vals.sum()
                    }
                    ChartSeriesPoint(
                        label = "W${w + 1}",
                        value = v,
                        fullLabel = "${toMonthDayLabel(slice.first().second)} – ${toMonthDayLabel(slice.last().second)}"
                    )
                }
            }
            AnalyticsTimeRange.Y1, AnalyticsTimeRange.ALL -> {
                // Last 12 calendar months
                val months = (11 downTo 0).map { offset ->
                    val c = (todayCal.clone() as Calendar).apply {
                        set(Calendar.DAY_OF_MONTH, 1)
                        add(Calendar.MONTH, -offset)
                    }
                    val ym = SimpleDateFormat("yyyy-MM", Locale.US).format(c.time)
                    val shortLbl = shortMonthFormat.format(c.time)
                    val fullLbl = SimpleDateFormat("MMM yyyy", Locale.US).format(c.time)
                    val matching = dailyValues.entries.filter { it.key.startsWith(ym) }.map { it.value }
                    val v = if (averageMode) {
                        if (matching.isEmpty()) 0f else matching.average().toFloat()
                    } else {
                        matching.sum()
                    }
                    ChartSeriesPoint(label = shortLbl, value = v, fullLabel = fullLbl)
                }
                months
            }
        }
    }

    /**
     * Builds a 10-week (70-day) activity heatmap ending today.
     */
    fun buildHeatmapCells(
        dailyCounts: Map<String, Int>,
        weeks: Int = 10,
        unitSingular: String = "entry",
        unitPlural: String = "entries"
    ): List<HeatmapDayCell> {
        val totalDays = weeks * 7
        return lastNDaysKeys(totalDays).map { (key, ms) ->
            val count = dailyCounts[key] ?: 0
            val label = toMonthDayLabel(ms)
            val detail = if (count == 0) "$label • No activity"
            else "$label • $count ${if (count == 1) unitSingular else unitPlural}"
            HeatmapDayCell(dateKey = key, displayLabel = label, count = count, detail = detail)
        }
    }

    fun formatDelta(current: Double, previous: Double, higherIsBetter: Boolean = true): Pair<String?, Boolean?> {
        if (previous <= 0.0 && current <= 0.0) return null to null
        if (previous <= 0.0 && current > 0.0) return "+100% new" to higherIsBetter
        val pct = ((current - previous) / abs(previous)) * 100.0
        val rounded = pct.roundToInt()
        if (rounded == 0) return "0% vs prev" to null
        val sign = if (rounded > 0) "+" else ""
        val positive = if (higherIsBetter) rounded > 0 else rounded < 0
        return "${sign}${rounded}% vs prev" to positive
    }

    fun formatMoney(amount: Double, symbol: String = "₹"): String {
        val sign = if (amount < 0) "-" else ""
        val absVal = abs(amount)
        return when {
            absVal >= 10_000_000.0 -> "${sign}${symbol}${oneDecimalFmt.format(absVal / 10_000_000.0)}Cr"
            absVal >= 100_000.0 -> "${sign}${symbol}${oneDecimalFmt.format(absVal / 100_000.0)}L"
            absVal >= 1_000.0 -> "${sign}${symbol}${oneDecimalFmt.format(absVal / 1_000.0)}K"
            else -> "${sign}${symbol}${compactMoneyFmt.format(absVal)}"
        }
    }

    fun formatMoneyFull(amount: Double, symbol: String = "₹"): String {
        val sign = if (amount < 0) "-" else ""
        return "${sign}${symbol}${compactMoneyFmt.format(abs(amount))}"
    }

    fun formatMinutes(minutes: Int): String {
        return when {
            minutes <= 0 -> "0m"
            minutes < 60 -> "${minutes}m"
            minutes % 60 == 0 -> "${minutes / 60}h"
            else -> "${minutes / 60}h ${minutes % 60}m"
        }
    }

    fun parseJsonStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i -> arr.optString(i, "") }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Computes days remaining until the next upcoming occurrence of a birthday/occasion date
     * (handles both YYYY-MM-DD and MM-DD formats).
     */
    fun daysUntilNextOccasion(dateStr: String): Int? {
        val clean = dateStr.trim()
        val parts = clean.split("-")
        val month: Int
        val day: Int
        when (parts.size) {
            3 -> {
                month = parts[1].toIntOrNull() ?: return null
                day = parts[2].take(2).toIntOrNull() ?: return null
            }
            2 -> {
                month = parts[0].toIntOrNull() ?: return null
                day = parts[1].take(2).toIntOrNull() ?: return null
            }
            else -> return null
        }
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val target = Calendar.getInstance().apply {
            set(Calendar.YEAR, today.get(Calendar.YEAR))
            set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, day.coerceIn(1, 31))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.before(today)) {
            target.add(Calendar.YEAR, 1)
        }
        return ((target.timeInMillis - today.timeInMillis) / 86_400_000L).toInt()
    }

    fun extractMonthNumber(dateStr: String): Int? {
        val parts = dateStr.trim().split("-")
        return when (parts.size) {
            3 -> parts[1].toIntOrNull()?.takeIf { it in 1..12 }
            2 -> parts[0].toIntOrNull()?.takeIf { it in 1..12 }
            else -> null
        }
    }
}
