@file:OptIn(ExperimentalLayoutApi::class)

package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.theme.*
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Health Metric Series descriptor for Unified Health Trends
 */
data class HealthMetricSeries(
    val id: String,
    val name: String,
    val emoji: String,
    val icon: ImageVector,
    val unit: String,
    val shortUnit: String,
    val color: Color,
    val dailyValues: Map<String, Double>, // yyyy-MM-dd -> primary raw value
    val secondaryDailyValues: Map<String, Double> = emptyMap(), // e.g. Diastolic BP
    val targetOrNormal: Double = 0.0,
    val healthyMin: Double? = null,
    val healthyMax: Double? = null,
    val healthyRangeLabel: String = "",
    val isVolumeMetric: Boolean = false // Water, Sleep, Exercise render as bars on 7D
)

/**
 * Clinical and dynamic metric bounds covering the full Y-axis
 */
data class MetricRange(
    val minVal: Double,
    val maxVal: Double
) {
    val span: Double get() = max(0.001, maxVal - minVal)
    fun normalize(v: Double): Float = ((v - minVal) / span).toFloat().coerceIn(0f, 1f)
    fun valueAtRatio(r: Double): Double = minVal + r * span
}

fun formatYValue(value: Double): String {
    return when {
        value >= 100.0 -> value.toInt().toString()
        abs(value) < 0.001 -> "0"
        value % 1.0 == 0.0 -> value.toInt().toString()
        else -> DecimalFormat("#.#").format(value)
    }
}

private fun formatStatValue(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else DecimalFormat("#.#").format(value)
}

fun computeMetricRange(series: HealthMetricSeries, dates: List<String>): MetricRange {
    val primaryVals = dates.mapNotNull { series.dailyValues[it] }
    val secondaryVals = dates.mapNotNull { series.secondaryDailyValues[it] }
    val allVals = primaryVals + secondaryVals
    val dataMin = allVals.minOrNull()
    val dataMax = allVals.maxOrNull()

    val (floor, ceil) = when (series.id) {
        "water" -> {
            val top = max(series.targetOrNormal + 2.0, (dataMax ?: series.targetOrNormal) + 1.0)
            0.0 to top
        }
        "sleep" -> {
            val top = max(10.0, (dataMax ?: 8.0) + 1.5)
            0.0 to top
        }
        "exercise" -> {
            val rawTop = max(45.0, (dataMax ?: 30.0) + 10.0)
            val roundedTop = (((rawTop + 14.0) / 15.0).toInt() * 15.0).coerceAtLeast(60.0)
            0.0 to roundedTop
        }
        "weight" -> {
            if (dataMin != null && dataMax != null) {
                val pad = max(2.5, (dataMax - dataMin) * 0.25)
                val low = max(20.0, (dataMin - pad).toInt().toDouble())
                val high = (dataMax + pad + 1.0).toInt().toDouble()
                low to max(low + 6.0, high)
            } else {
                50.0 to 90.0
            }
        }
        "sugar" -> {
            if (dataMin != null && dataMax != null) {
                val low = max(40.0, min(65.0, (dataMin - 15.0).toInt().toDouble()))
                val high = max(145.0, (dataMax + 15.0).toInt().toDouble())
                low to max(low + 40.0, high)
            } else {
                60.0 to 160.0
            }
        }
        "bp" -> {
            if (dataMin != null && dataMax != null) {
                val low = max(50.0, min(65.0, (dataMin - 10.0).toInt().toDouble()))
                val high = max(135.0, (dataMax + 15.0).toInt().toDouble())
                low to max(low + 40.0, high)
            } else {
                60.0 to 150.0
            }
        }
        "waist" -> {
            if (dataMin != null && dataMax != null) {
                val low = max(18.0, (dataMin - 2.5).toInt().toDouble())
                val high = (dataMax + 3.0).toInt().toDouble()
                low to max(low + 6.0, high)
            } else {
                24.0 to 44.0
            }
        }
        else -> {
            val low = dataMin ?: 0.0
            val high = dataMax ?: max(1.0, series.targetOrNormal)
            val effectiveMin = if (low == high) (low * 0.8).coerceAtLeast(0.0) else low
            val effectiveMax = if (low == high) (high * 1.2).coerceAtLeast(1.0) else high
            effectiveMin to effectiveMax
        }
    }
    return MetricRange(floor, ceil)
}

private data class SeriesPeriodStats(
    val count: Int,
    val avg: Double?,
    val minVal: Double?,
    val minDate: String?,
    val maxVal: Double?,
    val maxDate: String?,
    val latestVal: Double?,
    val latestSecondaryVal: Double?,
    val latestDate: String?,
    val delta: Double?, // second-half avg minus first-half avg (or latest - first)
    val inTargetCount: Int,
    val totalLoggedDays: Int
)

private fun computeSeriesPeriodStats(
    series: HealthMetricSeries,
    dates: List<String>
): SeriesPeriodStats {
    val entries = dates.mapNotNull { d -> series.dailyValues[d]?.let { d to it } }
    if (entries.isEmpty()) {
        val fallbackLatest = series.dailyValues.entries.sortedBy { it.key }.lastOrNull()
        val fallbackSec = fallbackLatest?.key?.let { series.secondaryDailyValues[it] }
        return SeriesPeriodStats(
            count = 0,
            avg = null,
            minVal = null,
            minDate = null,
            maxVal = null,
            maxDate = null,
            latestVal = fallbackLatest?.value,
            latestSecondaryVal = fallbackSec,
            latestDate = fallbackLatest?.key,
            delta = null,
            inTargetCount = 0,
            totalLoggedDays = 0
        )
    }

    val avg = entries.map { it.second }.average()
    val minEntry = entries.minByOrNull { it.second }
    val maxEntry = entries.maxByOrNull { it.second }
    val latestEntry = entries.last()
    val latestSec = series.secondaryDailyValues[latestEntry.first]

    val delta = if (entries.size >= 4) {
        val mid = entries.size / 2
        val firstAvg = entries.take(mid).map { it.second }.average()
        val secondAvg = entries.drop(mid).map { it.second }.average()
        secondAvg - firstAvg
    } else if (entries.size >= 2) {
        entries.last().second - entries.first().second
    } else null

    val inTarget = entries.count { (_, v) ->
        when {
            series.healthyMin != null && series.healthyMax != null -> v in series.healthyMin..series.healthyMax
            series.healthyMin != null -> v >= series.healthyMin
            series.healthyMax != null -> v <= series.healthyMax
            series.targetOrNormal > 0.0 -> v >= series.targetOrNormal
            else -> false
        }
    }

    return SeriesPeriodStats(
        count = entries.size,
        avg = avg,
        minVal = minEntry?.second,
        minDate = minEntry?.first,
        maxVal = maxEntry?.second,
        maxDate = maxEntry?.first,
        latestVal = latestEntry.second,
        latestSecondaryVal = latestSec,
        latestDate = latestEntry.first,
        delta = delta,
        inTargetCount = inTarget,
        totalLoggedDays = entries.size
    )
}

private fun formatShortDate(dateKey: String?): String {
    if (dateKey.isNullOrBlank()) return ""
    return try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
        if (parsed != null) SimpleDateFormat("MMM d", Locale.US).format(parsed) else dateKey
    } catch (_: Exception) {
        dateKey
    }
}

private fun formatFullDate(dateKey: String): String {
    return try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
        if (parsed != null) SimpleDateFormat("EEE, MMM d", Locale.US).format(parsed) else dateKey
    } catch (_: Exception) {
        dateKey
    }
}

private fun buildTrendTakeaway(
    series: HealthMetricSeries,
    stats: SeriesPeriodStats,
    daysCount: Int
): String {
    if (stats.count == 0 || stats.avg == null) {
        return "No ${series.name.lowercase(Locale.US)} logs recorded in the last $daysCount days. Log a reading to see live trends and insights."
    }

    val avgStr = "${formatStatValue(stats.avg)} ${series.unit}"
    val trendClause = stats.delta?.let { d ->
        val threshold = when (series.id) {
            "weight", "waist" -> 0.2
            "sleep", "water" -> 0.3
            "exercise" -> 3.0
            else -> 2.0
        }
        when {
            d > threshold -> "trending up by +${formatStatValue(d)} ${series.shortUnit}"
            d < -threshold -> "trending down by ${formatStatValue(d)} ${series.shortUnit}"
            else -> "holding steady"
        }
    } ?: "building your baseline"

    val targetClause = when (series.id) {
        "water", "exercise", "sleep" -> {
            "Hit your target on ${stats.inTargetCount} of ${stats.totalLoggedDays} logged day${if (stats.totalLoggedDays == 1) "" else "s"}."
        }
        "sugar", "bp" -> {
            val pct = if (stats.totalLoggedDays > 0) (stats.inTargetCount * 100) / stats.totalLoggedDays else 0
            "$pct% of readings stayed within the healthy range."
        }
        else -> {
            val peakStr = stats.maxVal?.let { formatStatValue(it) } ?: "--"
            val lowStr = stats.minVal?.let { formatStatValue(it) } ?: "--"
            "Range spanned $lowStr to $peakStr ${series.shortUnit}."
        }
    }

    return "Averaged $avgStr over $daysCount days, $trendClause. $targetClause"
}

@Composable
fun UnifiedHealthAnalyticsCard(
    weightLogs: List<WeightEntryEntity>,
    waterLogs: List<WaterLogEntity>,
    sleepLogs: List<SleepLogEntity>,
    exerciseLogs: List<ExerciseLogEntity>,
    vitalReadings: List<VitalReadingEntity>,
    modifier: Modifier = Modifier,
    cardTitle: String = "Unified Health Analytics Line Graph"
) {
    var selectedTimeframe by rememberSaveable { mutableStateOf("7D") } // "7D", "30D", "90D"
    var viewMode by rememberSaveable { mutableStateOf("focus") } // "focus" or "compare"
    var showScaleLedger by rememberSaveable { mutableStateOf(false) }

    val sdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val displaySdf = remember { SimpleDateFormat("MMM d", Locale.US) }
    val daySdf = remember { SimpleDateFormat("EEE", Locale.US) }

    val daysCount = when (selectedTimeframe) {
        "30D" -> 30
        "90D" -> 90
        else -> 7
    }

    val datesList = remember(daysCount) {
        val list = mutableListOf<String>()
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -(daysCount - 1))
        for (i in 0 until daysCount) {
            list.add(sdf.format(cal.time))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        list
    }

    // Detect dynamic daily water goal from latest water log (fallback to 8)
    val effectiveWaterGoal = remember(waterLogs) {
        waterLogs.sortedByDescending { it.date }.firstOrNull()?.goal?.takeIf { it > 0 }?.toDouble() ?: 8.0
    }

    // Daily aggregates
    val waterDaily = remember(waterLogs) {
        val map = mutableMapOf<String, Double>()
        waterLogs.forEach { log ->
            val key = log.date.take(10)
            map[key] = (map[key] ?: 0.0) + log.glasses.toDouble()
        }
        map
    }

    val weightDaily = remember(weightLogs) {
        val map = mutableMapOf<String, Double>()
        weightLogs.sortedBy { it.date }.forEach { entry ->
            map[entry.date.take(10)] = entry.weightKg
        }
        map
    }

    val sleepDaily = remember(sleepLogs) {
        val map = mutableMapOf<String, Double>()
        sleepLogs.forEach { log ->
            val key = log.date.take(10)
            map[key] = (map[key] ?: 0.0) + log.hoursSlept
        }
        map
    }

    val exerciseDaily = remember(exerciseLogs) {
        val map = mutableMapOf<String, Double>()
        exerciseLogs.forEach { log ->
            val key = log.date.take(10)
            map[key] = (map[key] ?: 0.0) + log.durationMinutes.toDouble()
        }
        map
    }

    val bloodSugarDaily = remember(vitalReadings) {
        val map = mutableMapOf<String, Double>()
        vitalReadings.filter { it.type.lowercase(Locale.US).contains("sugar") || it.type.lowercase(Locale.US).contains("glucose") }
            .sortedBy { it.date }
            .forEach { reading ->
                reading.value.toDoubleOrNull()?.let { map[reading.date.take(10)] = it }
            }
        map
    }

    val bpSystolicDaily = remember(vitalReadings) {
        val map = mutableMapOf<String, Double>()
        vitalReadings.filter { it.type.lowercase(Locale.US).contains("pressure") || it.type.lowercase(Locale.US).contains("bp") }
            .sortedBy { it.date }
            .forEach { reading ->
                val sys = reading.value.split("/").firstOrNull()?.trim()?.toDoubleOrNull() ?: reading.value.toDoubleOrNull()
                if (sys != null) map[reading.date.take(10)] = sys
            }
        map
    }

    val bpDiastolicDaily = remember(vitalReadings) {
        val map = mutableMapOf<String, Double>()
        vitalReadings.filter { it.type.lowercase(Locale.US).contains("pressure") || it.type.lowercase(Locale.US).contains("bp") }
            .sortedBy { it.date }
            .forEach { reading ->
                val parts = reading.value.split("/")
                val dia = parts.getOrNull(1)?.trim()?.toDoubleOrNull()
                if (dia != null) map[reading.date.take(10)] = dia
            }
        map
    }

    val waistDaily = remember(vitalReadings) {
        val map = mutableMapOf<String, Double>()
        vitalReadings.filter { it.type.lowercase(Locale.US).contains("waist") }
            .sortedBy { it.date }
            .forEach { reading ->
                reading.value.toDoubleOrNull()?.let { map[reading.date.take(10)] = it }
            }
        map
    }

    val allSeries = remember(
        waterDaily, effectiveWaterGoal, weightDaily, sleepDaily, exerciseDaily,
        bloodSugarDaily, bpSystolicDaily, bpDiastolicDaily, waistDaily
    ) {
        listOf(
            HealthMetricSeries(
                id = "water",
                name = "Water",
                emoji = "💧",
                icon = Icons.Default.WaterDrop,
                unit = "glasses",
                shortUnit = "gl",
                color = BrandCyan,
                dailyValues = waterDaily,
                targetOrNormal = effectiveWaterGoal,
                healthyMin = effectiveWaterGoal,
                healthyMax = null,
                healthyRangeLabel = "Goal: ${formatYValue(effectiveWaterGoal)} glasses/day",
                isVolumeMetric = true
            ),
            HealthMetricSeries(
                id = "sleep",
                name = "Sleep",
                emoji = "😴",
                icon = Icons.Default.Bedtime,
                unit = "hrs",
                shortUnit = "h",
                color = BrandIndigo,
                dailyValues = sleepDaily,
                targetOrNormal = 8.0,
                healthyMin = 7.0,
                healthyMax = 9.0,
                healthyRangeLabel = "Optimal: 7 – 9 hrs",
                isVolumeMetric = true
            ),
            HealthMetricSeries(
                id = "exercise",
                name = "Exercise",
                emoji = "🏃",
                icon = Icons.Default.DirectionsRun,
                unit = "mins",
                shortUnit = "m",
                color = BrandOrange,
                dailyValues = exerciseDaily,
                targetOrNormal = 30.0,
                healthyMin = 30.0,
                healthyMax = null,
                healthyRangeLabel = "Target: 30+ min/day",
                isVolumeMetric = true
            ),
            HealthMetricSeries(
                id = "weight",
                name = "Weight",
                emoji = "⚖️",
                icon = Icons.Default.MonitorWeight,
                unit = "kg",
                shortUnit = "kg",
                color = BrandViolet,
                dailyValues = weightDaily,
                targetOrNormal = 0.0,
                healthyMin = null,
                healthyMax = null,
                healthyRangeLabel = "Body weight trend",
                isVolumeMetric = false
            ),
            HealthMetricSeries(
                id = "sugar",
                name = "Blood Sugar",
                emoji = "🩸",
                icon = Icons.Default.Bloodtype,
                unit = "mg/dL",
                shortUnit = "mg",
                color = BrandRose,
                dailyValues = bloodSugarDaily,
                targetOrNormal = 95.0,
                healthyMin = 70.0,
                healthyMax = 140.0,
                healthyRangeLabel = "Healthy: 70 – 140 mg/dL",
                isVolumeMetric = false
            ),
            HealthMetricSeries(
                id = "bp",
                name = "Blood Pressure",
                emoji = "🩺",
                icon = Icons.Default.Favorite,
                unit = "mmHg",
                shortUnit = "mmHg",
                color = BrandPink,
                dailyValues = bpSystolicDaily,
                secondaryDailyValues = bpDiastolicDaily,
                targetOrNormal = 120.0,
                healthyMin = 90.0,
                healthyMax = 120.0,
                healthyRangeLabel = "Normal: <120 / <80 mmHg",
                isVolumeMetric = false
            ),
            HealthMetricSeries(
                id = "waist",
                name = "Waist",
                emoji = "📏",
                icon = Icons.Default.Straighten,
                unit = "in",
                shortUnit = "in",
                color = BrandGreen,
                dailyValues = waistDaily,
                targetOrNormal = 0.0,
                healthyMin = null,
                healthyMax = null,
                healthyRangeLabel = "Waist trend",
                isVolumeMetric = false
            )
        )
    }

    // Default Focus Metric: auto-pick first metric that has data if initial hasn't been touched
    var focusedMetricId by rememberSaveable { mutableStateOf("") }
    val resolvedFocusedId = remember(focusedMetricId, allSeries) {
        if (focusedMetricId.isNotBlank() && allSeries.any { it.id == focusedMetricId }) {
            focusedMetricId
        } else {
            allSeries.firstOrNull { it.dailyValues.isNotEmpty() }?.id ?: "water"
        }
    }
    val focusedSeries = remember(resolvedFocusedId, allSeries) {
        allSeries.firstOrNull { it.id == resolvedFocusedId } ?: allSeries.first()
    }

    // Compare Mode selected metrics (default cleanly to 3 core daily habits instead of 7 spaghetti lines)
    var compareIdsList by rememberSaveable {
        mutableStateOf(listOf("water", "sleep", "exercise"))
    }
    val compareSeriesList = remember(allSeries, compareIdsList) {
        allSeries.filter { compareIdsList.contains(it.id) }.ifEmpty { listOf(allSeries.first()) }
    }

    val allRanges = remember(allSeries, datesList) {
        allSeries.associate { it.id to computeMetricRange(it, datesList) }
    }

    val allStats = remember(allSeries, datesList) {
        allSeries.associate { it.id to computeSeriesPeriodStats(it, datesList) }
    }

    // Sticky tapped / dragged date index (stays pinned after finger lift)
    var pinnedDateIndex by remember(daysCount, viewMode, resolvedFocusedId) { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ==========================================
        // MAIN INTERACTIVE CHART CARD
        // ==========================================
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(
                1.dp,
                if (viewMode == "focus") focusedSeries.color.copy(alpha = 0.28f)
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Top Control Strip: Focus/Compare Mode + 7D/30D/90D Timeframe
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Mode Segmented Pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf("focus" to "Focus", "compare" to "Compare").forEach { (modeKey, modeLabel) ->
                            val isSel = viewMode == modeKey
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .clickable { viewMode = modeKey }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                    .testTag("trends_mode_$modeKey"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = modeLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Timeframe Segmented Pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf("7D", "30D", "90D").forEach { tf ->
                            val isSel = selectedTimeframe == tf
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (isSel) {
                                            if (viewMode == "focus") focusedSeries.color else MaterialTheme.colorScheme.primary
                                        } else Color.Transparent
                                    )
                                    .clickable { selectedTimeframe = tf }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                    .testTag("trends_tf_$tf"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tf,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 2. Clean Single-Row Metric Selector
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(allSeries, key = { it.id }) { series ->
                        val countInPeriod = allStats[series.id]?.count ?: 0
                        val isSelected = if (viewMode == "focus") {
                            focusedSeries.id == series.id
                        } else {
                            compareIdsList.contains(series.id)
                        }

                        Surface(
                            onClick = {
                                if (viewMode == "focus") {
                                    focusedMetricId = series.id
                                } else {
                                    compareIdsList = if (isSelected) {
                                        if (compareIdsList.size > 1) compareIdsList.filter { it != series.id } else compareIdsList
                                    } else {
                                        (compareIdsList + series.id).takeLast(4)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) series.color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) series.color else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 38.dp)
                                .testTag("trends_metric_${series.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = series.icon,
                                    contentDescription = series.name,
                                    tint = if (isSelected) series.color else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = series.name,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (countInPeriod > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(series.color)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Hero Readout / Selected Day Inspector
                if (viewMode == "focus") {
                    val fStats = allStats[focusedSeries.id] ?: computeSeriesPeriodStats(focusedSeries, datesList)
                    FocusModeHeroHeader(
                        series = focusedSeries,
                        stats = fStats,
                        datesList = datesList,
                        pinnedDateIndex = pinnedDateIndex,
                        daysCount = daysCount,
                        onClearPin = { pinnedDateIndex = null }
                    )
                } else {
                    CompareModeHeader(
                        compareSeries = compareSeriesList,
                        datesList = datesList,
                        pinnedDateIndex = pinnedDateIndex,
                        onClearPin = { pinnedDateIndex = null }
                    )
                }

                // 4. Interactive Chart Canvas Box
                val activeSeriesForChart = if (viewMode == "focus") listOf(focusedSeries) else compareSeriesList
                val hasAnyDataInWindow = activeSeriesForChart.any { (allStats[it.id]?.count ?: 0) > 0 }

                InteractiveHealthChartCanvas(
                    viewMode = viewMode,
                    focusedSeries = focusedSeries,
                    compareSeriesList = compareSeriesList,
                    datesList = datesList,
                    daysCount = daysCount,
                    allRanges = allRanges,
                    pinnedDateIndex = pinnedDateIndex,
                    hasAnyDataInWindow = hasAnyDataInWindow,
                    sdf = sdf,
                    daySdf = daySdf,
                    displaySdf = displaySdf,
                    onSelectDateIndex = { idx -> pinnedDateIndex = idx }
                )

                // Helper interaction hint
                if (hasAnyDataInWindow) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (pinnedDateIndex != null) "Tap another day or drag to inspect" else "Tap or drag across chart to inspect any day",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                        if (viewMode == "focus" && focusedSeries.id == "bp" && focusedSeries.secondaryDailyValues.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LegendDot(color = focusedSeries.color, label = "Sys")
                                LegendDot(color = BrandViolet, label = "Dia")
                            }
                        } else if (viewMode == "focus" && focusedSeries.healthyRangeLabel.isNotBlank()) {
                            LegendDot(color = BrandGreen, label = "Target Zone")
                        }
                    }
                }

                // 5. Focus Mode: 4-Tile Stats Strip + Smart Takeaway
                if (viewMode == "focus") {
                    val fStats = allStats[focusedSeries.id] ?: computeSeriesPeriodStats(focusedSeries, datesList)
                    FocusStatsFourGrid(
                        series = focusedSeries,
                        stats = fStats,
                        daysCount = daysCount
                    )

                    // Plain-language Trend Takeaway Banner
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = focusedSeries.color.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, focusedSeries.color.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.TipsAndUpdates,
                                contentDescription = "Trend takeaway",
                                tint = focusedSeries.color,
                                modifier = Modifier
                                    .size(18.dp)
                                    .padding(top = 1.dp)
                            )
                            Text(
                                text = buildTrendTakeaway(focusedSeries, fStats, daysCount),
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                            )
                        }
                    }
                } else {
                    // Compare Mode: Collapsible Scale Reference Accordion
                    CollapsibleScaleReferenceCard(
                        compareSeries = compareSeriesList,
                        allRanges = allRanges,
                        expanded = showScaleLedger,
                        onToggle = { showScaleLedger = !showScaleLedger },
                        onFocusMetric = { id ->
                            focusedMetricId = id
                            viewMode = "focus"
                        }
                    )
                }
            }
        }

        // ==========================================
        // ALL-METRICS SPARKLINE OVERVIEW GRID
        // ==========================================
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ALL METRICS AT A GLANCE ($selectedTimeframe)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Tap any card to focus",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            allSeries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { series ->
                        val stats = allStats[series.id] ?: computeSeriesPeriodStats(series, datesList)
                        val range = allRanges[series.id] ?: MetricRange(0.0, 100.0)
                        val isFocused = viewMode == "focus" && focusedSeries.id == series.id

                        MetricSparklineCard(
                            series = series,
                            stats = stats,
                            datesList = datesList,
                            range = range,
                            isFocused = isFocused,
                            onClick = {
                                focusedMetricId = series.id
                                viewMode = "focus"
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FocusModeHeroHeader(
    series: HealthMetricSeries,
    stats: SeriesPeriodStats,
    datesList: List<String>,
    pinnedDateIndex: Int?,
    daysCount: Int,
    onClearPin: () -> Unit
) {
    val pinnedDate = pinnedDateIndex?.takeIf { it in datesList.indices }?.let { datesList[it] }
    val pinnedPrimary = pinnedDate?.let { series.dailyValues[it] }
    val pinnedSecondary = pinnedDate?.let { series.secondaryDailyValues[it] }

    val primaryDisplay = if (pinnedDate != null) {
        when {
            pinnedPrimary == null -> "No log"
            series.id == "bp" && pinnedSecondary != null -> "${pinnedPrimary.toInt()}/${pinnedSecondary.toInt()}"
            else -> formatStatValue(pinnedPrimary)
        }
    } else {
        val headlineVal = if (series.isVolumeMetric) stats.avg else stats.latestVal
        when {
            headlineVal == null -> "--"
            series.id == "bp" && stats.latestSecondaryVal != null -> "${headlineVal.toInt()}/${stats.latestSecondaryVal.toInt()}"
            else -> formatStatValue(headlineVal)
        }
    }

    val captionLabel = if (pinnedDate != null) {
        formatFullDate(pinnedDate)
    } else if (series.isVolumeMetric) {
        "$daysCount-Day Average • ${series.name}"
    } else {
        val latestDt = stats.latestDate?.let { " • ${formatShortDate(it)}" } ?: ""
        "Latest ${series.name}$latestDt"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = captionLabel,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (pinnedDate != null) series.color else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = primaryDisplay,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (primaryDisplay != "--" && primaryDisplay != "No log") {
                    Text(
                        text = series.unit,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            }
            if (series.healthyRangeLabel.isNotBlank()) {
                Text(
                    text = series.healthyRangeLabel,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (pinnedDate != null) {
                Surface(
                    onClick = onClearPin,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear selected date", modifier = Modifier.size(13.dp))
                        Text("Clear", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                stats.delta?.let { delta ->
                    val isUp = delta > 0.15
                    val isDown = delta < -0.15
                    // For sugar & BP, trending down toward normal is positive; for water/sleep/exercise, trending up is positive
                    val deltaColor = when {
                        !isUp && !isDown -> BrandCyan
                        series.id in listOf("water", "sleep", "exercise") -> if (isUp) BrandGreen else BrandAmber
                        series.id in listOf("sugar", "bp") -> if (isDown) BrandGreen else BrandAmber
                        else -> series.color
                    }
                    val arrow = when {
                        isUp -> "▲"
                        isDown -> "▼"
                        else -> "→"
                    }
                    val deltaText = if (!isUp && !isDown) {
                        "$arrow Steady"
                    } else {
                        val sign = if (delta > 0) "+" else ""
                        "$arrow $sign${formatStatValue(delta)} ${series.shortUnit}"
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = deltaColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = deltaText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = deltaColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (pinnedDate != null && pinnedPrimary != null) {
                val inRange = when {
                    series.healthyMin != null && series.healthyMax != null -> pinnedPrimary in series.healthyMin..series.healthyMax
                    series.healthyMin != null -> pinnedPrimary >= series.healthyMin
                    series.healthyMax != null -> pinnedPrimary <= series.healthyMax
                    else -> null
                }
                if (inRange != null) {
                    val col = if (inRange) BrandGreen else BrandAmber
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = col.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (inRange) "In Target" else "Outside Target",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = col,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareModeHeader(
    compareSeries: List<HealthMetricSeries>,
    datesList: List<String>,
    pinnedDateIndex: Int?,
    onClearPin: () -> Unit
) {
    val pinnedDate = pinnedDateIndex?.takeIf { it in datesList.indices }?.let { datesList[it] }

    if (pinnedDate != null) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatFullDate(pinnedDate),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        onClick = onClearPin,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Text(
                            text = "Clear",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    compareSeries.forEach { s ->
                        val v = s.dailyValues[pinnedDate]
                        val sec = s.secondaryDailyValues[pinnedDate]
                        val formatted = when {
                            v == null -> "--"
                            s.id == "bp" && sec != null -> "${v.toInt()}/${sec.toInt()} ${s.shortUnit}"
                            else -> "${formatStatValue(v)} ${s.shortUnit}"
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = s.color.copy(alpha = 0.14f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(s.color)
                                )
                                Text(
                                    text = "${s.name}: $formatted",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Comparing ${compareSeries.size} Metrics (Max 4)",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Each line is scaled to its own range (0–100%) so you can spot correlations across habits & vitals.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun InteractiveHealthChartCanvas(
    viewMode: String,
    focusedSeries: HealthMetricSeries,
    compareSeriesList: List<HealthMetricSeries>,
    datesList: List<String>,
    daysCount: Int,
    allRanges: Map<String, MetricRange>,
    pinnedDateIndex: Int?,
    hasAnyDataInWindow: Boolean,
    sdf: SimpleDateFormat,
    daySdf: SimpleDateFormat,
    displaySdf: SimpleDateFormat,
    onSelectDateIndex: (Int?) -> Unit
) {
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val surfaceColor = MaterialTheme.colorScheme.surface
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val isFocus = viewMode == "focus"
    val useBarChart = isFocus && focusedSeries.isVolumeMetric && daysCount <= 7

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(236.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 14.dp, bottom = 8.dp, start = 4.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Y-Axis Labels
            val yAxisWidth = if (isFocus) 42.dp else 32.dp
            Column(
                modifier = Modifier
                    .width(yAxisWidth)
                    .fillMaxHeight()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                val levels = listOf(1.0, 0.75, 0.50, 0.25, 0.0)
                val focusedRange = allRanges[focusedSeries.id] ?: MetricRange(0.0, 100.0)
                levels.forEach { ratio ->
                    val label = if (isFocus) {
                        formatYValue(focusedRange.valueAtRatio(ratio))
                    } else {
                        "${(ratio * 100).toInt()}%"
                    }
                    Text(
                        text = label,
                        fontSize = 9.sp,
                        fontWeight = if (ratio == 1.0 || ratio == 0.0) FontWeight.Bold else FontWeight.Medium,
                        color = if (isFocus) focusedSeries.color.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
            }

            // Right Interactive Plot Canvas + Bottom Date Axis
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(datesList.size, useBarChart) {
                        detectTapGestures { offset ->
                            if (datesList.isEmpty()) return@detectTapGestures
                            val idx = if (useBarChart) {
                                val slotW = size.width / datesList.size.toFloat()
                                (offset.x / slotW).toInt().coerceIn(0, datesList.lastIndex)
                            } else {
                                val stepX = if (datesList.size > 1) size.width / (datesList.size - 1).toFloat() else size.width.toFloat()
                                ((offset.x / stepX) + 0.5f).toInt().coerceIn(0, datesList.lastIndex)
                            }
                            onSelectDateIndex(if (pinnedDateIndex == idx) null else idx)
                        }
                    }
                    .pointerInput(datesList.size, useBarChart) {
                        detectHorizontalDragGestures { change, _ ->
                            if (datesList.isEmpty()) return@detectHorizontalDragGestures
                            val idx = if (useBarChart) {
                                val slotW = size.width / datesList.size.toFloat()
                                (change.position.x / slotW).toInt().coerceIn(0, datesList.lastIndex)
                            } else {
                                val stepX = if (datesList.size > 1) size.width / (datesList.size - 1).toFloat() else size.width.toFloat()
                                ((change.position.x / stepX) + 0.5f).toInt().coerceIn(0, datesList.lastIndex)
                            }
                            onSelectDateIndex(idx)
                        }
                    }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 24.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    if (datesList.isEmpty() || w <= 0f || h <= 0f) return@Canvas

                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

                    // 1. Horizontal subtle dashed gridlines
                    for (i in 0..4) {
                        val y = h * (i / 4f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (i == 4) null else dashEffect
                        )
                    }

                    // 2. Focus Mode: Shaded Healthy Band + Target Reference Line
                    if (isFocus) {
                        val range = allRanges[focusedSeries.id] ?: MetricRange(0.0, 100.0)
                        val hMin = focusedSeries.healthyMin
                        val hMax = focusedSeries.healthyMax

                        if (hMin != null && hMax != null) {
                            val topY = h * (1f - range.normalize(hMax))
                            val botY = h * (1f - range.normalize(hMin))
                            drawRect(
                                color = BrandGreen.copy(alpha = 0.09f),
                                topLeft = Offset(0f, min(topY, botY)),
                                size = Size(w, abs(botY - topY))
                            )
                        } else if (hMin != null) {
                            val lineY = h * (1f - range.normalize(hMin))
                            drawRect(
                                color = BrandGreen.copy(alpha = 0.07f),
                                topLeft = Offset(0f, 0f),
                                size = Size(w, lineY)
                            )
                        }

                        if (focusedSeries.targetOrNormal > 0.0 &&
                            focusedSeries.targetOrNormal >= range.minVal &&
                            focusedSeries.targetOrNormal <= range.maxVal
                        ) {
                            val targetY = h * (1f - range.normalize(focusedSeries.targetOrNormal))
                            drawLine(
                                color = BrandGreen.copy(alpha = 0.7f),
                                start = Offset(0f, targetY),
                                end = Offset(w, targetY),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                            )
                        }
                    }

                    // 3. Plot Data
                    if (useBarChart) {
                        val range = allRanges[focusedSeries.id] ?: MetricRange(0.0, 100.0)
                        val slotW = w / datesList.size.toFloat()
                        val barW = (slotW * 0.54f).coerceIn(14.dp.toPx(), 32.dp.toPx())

                        datesList.forEachIndexed { idx, dateKey ->
                            val centerX = slotW * idx + slotW / 2f
                            val isPinned = pinnedDateIndex == idx

                            if (isPinned) {
                                drawRoundRect(
                                    color = focusedSeries.color.copy(alpha = 0.1f),
                                    topLeft = Offset(slotW * idx + 2.dp.toPx(), 0f),
                                    size = Size(slotW - 4.dp.toPx(), h),
                                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                                )
                            }

                            val v = focusedSeries.dailyValues[dateKey]
                            if (v != null && v > 0.0) {
                                val norm = range.normalize(v).coerceAtLeast(0.04f)
                                val barH = h * norm
                                val topY = h - barH
                                val hitGoal = focusedSeries.targetOrNormal > 0.0 && v >= focusedSeries.targetOrNormal
                                val topColor = if (hitGoal) BrandGreen else focusedSeries.color

                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            topColor.copy(alpha = if (isPinned) 1f else 0.9f),
                                            focusedSeries.color.copy(alpha = if (isPinned) 0.55f else 0.35f)
                                        ),
                                        startY = topY,
                                        endY = h
                                    ),
                                    topLeft = Offset(centerX - barW / 2f, topY),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                )

                                if (isPinned) {
                                    drawCircle(color = surfaceColor, radius = 6.dp.toPx(), center = Offset(centerX, topY))
                                    drawCircle(color = topColor, radius = 4.dp.toPx(), center = Offset(centerX, topY))
                                }
                            } else {
                                // Subtle unlogged baseline pill
                                drawRoundRect(
                                    color = onSurfaceColor.copy(alpha = 0.08f),
                                    topLeft = Offset(centerX - barW / 2f, h - 4.dp.toPx()),
                                    size = Size(barW, 4.dp.toPx()),
                                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                )
                            }
                        }
                    } else {
                        // Line + Area Curve Chart (Focus Biometrics / 30D-90D / Compare Mode)
                        val stepX = if (datesList.size > 1) w / (datesList.size - 1).toFloat() else w / 2f
                        val seriesToDraw = if (isFocus) listOf(focusedSeries) else compareSeriesList

                        // Vertical scrubber guide line
                        pinnedDateIndex?.let { pIdx ->
                            if (pIdx in datesList.indices) {
                                val px = if (datesList.size > 1) pIdx * stepX else w / 2f
                                drawLine(
                                    color = onSurfaceColor.copy(alpha = 0.35f),
                                    start = Offset(px, 0f),
                                    end = Offset(px, h),
                                    strokeWidth = 1.5.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                                )
                            }
                        }

                        seriesToDraw.forEach { series ->
                            val range = allRanges[series.id] ?: MetricRange(0.0, 100.0)
                            val pts = datesList.mapIndexed { idx, key ->
                                series.dailyValues[key]?.let { v ->
                                    val x = if (datesList.size > 1) idx * stepX else w / 2f
                                    val y = h * (1f - range.normalize(v))
                                    idx to Offset(x, y)
                                }
                            }.filterNotNull()

                            // If Focus BP has Diastolic values, draw Diastolic curve + sys-to-dia pulse connector bars
                            if (isFocus && series.id == "bp" && series.secondaryDailyValues.isNotEmpty()) {
                                val diaPts = datesList.mapIndexed { idx, key ->
                                    series.secondaryDailyValues[key]?.let { v ->
                                        val x = if (datesList.size > 1) idx * stepX else w / 2f
                                        val y = h * (1f - range.normalize(v))
                                        idx to Offset(x, y)
                                    }
                                }.filterNotNull()

                                // Vertical systolic-diastolic connector lines
                                val sysMap = pts.toMap()
                                diaPts.forEach { (idx, dPt) ->
                                    sysMap[idx]?.let { sPt ->
                                        drawLine(
                                            color = BrandPink.copy(alpha = 0.25f),
                                            start = sPt,
                                            end = dPt,
                                            strokeWidth = 3.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                    }
                                }

                                if (diaPts.size >= 2) {
                                    val diaPath = Path()
                                    diaPts.forEachIndexed { i, (_, pt) ->
                                        if (i == 0) diaPath.moveTo(pt.x, pt.y)
                                        else {
                                            val prev = diaPts[i - 1].second
                                            val midX = (prev.x + pt.x) / 2f
                                            diaPath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                                        }
                                    }
                                    drawPath(
                                        path = diaPath,
                                        color = BrandViolet.copy(alpha = 0.85f),
                                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                }
                                diaPts.forEach { (idx, pt) ->
                                    val isPin = pinnedDateIndex == idx
                                    drawCircle(color = surfaceColor, radius = if (isPin) 5.5.dp.toPx() else 3.5.dp.toPx(), center = pt)
                                    drawCircle(color = BrandViolet, radius = if (isPin) 3.8.dp.toPx() else 2.2.dp.toPx(), center = pt)
                                }
                            }

                            if (pts.size >= 2) {
                                val strokePath = Path()
                                val fillPath = Path()
                                pts.forEachIndexed { i, (_, pt) ->
                                    if (i == 0) {
                                        strokePath.moveTo(pt.x, pt.y)
                                        fillPath.moveTo(pt.x, h)
                                        fillPath.lineTo(pt.x, pt.y)
                                    } else {
                                        val prev = pts[i - 1].second
                                        val midX = (prev.x + pt.x) / 2f
                                        strokePath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                                        fillPath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                                    }
                                }
                                fillPath.lineTo(pts.last().second.x, h)
                                fillPath.close()

                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            series.color.copy(alpha = if (isFocus) 0.24f else 0.08f),
                                            series.color.copy(alpha = 0.01f)
                                        )
                                    )
                                )
                                drawPath(
                                    path = strokePath,
                                    color = series.color,
                                    style = Stroke(
                                        width = if (isFocus) 3.dp.toPx() else 2.3.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }

                            // Data Point Nodes
                            pts.forEach { (idx, pt) ->
                                val isPin = pinnedDateIndex == idx
                                val showRegularDot = daysCount <= 30 || pts.size <= 16 || isPin
                                if (showRegularDot) {
                                    if (isPin) {
                                        drawCircle(color = series.color.copy(alpha = 0.24f), radius = 10.dp.toPx(), center = pt)
                                    }
                                    drawCircle(
                                        color = surfaceColor,
                                        radius = if (isPin) 6.dp.toPx() else 4.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = series.color,
                                        radius = if (isPin) 4.dp.toPx() else 2.6.dp.toPx(),
                                        center = pt
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Date Ticks Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = if (useBarChart) 0.dp else 2.dp, vertical = 2.dp),
                    horizontalArrangement = if (useBarChart) Arrangement.SpaceAround else Arrangement.SpaceBetween
                ) {
                    val labelInterval = when {
                        datesList.size <= 7 -> 1
                        datesList.size <= 30 -> 6
                        else -> 18
                    }
                    datesList.forEachIndexed { index, dateStr ->
                        val showLabel = useBarChart || index == 0 || index == datesList.lastIndex || index % labelInterval == 0
                        if (showLabel) {
                            val cal = Calendar.getInstance()
                            try {
                                sdf.parse(dateStr)?.let { cal.time = it }
                            } catch (_: Exception) {
                            }
                            val label = if (daysCount <= 7) daySdf.format(cal.time) else displaySdf.format(cal.time)
                            val isPinned = pinnedDateIndex == index
                            Text(
                                text = label,
                                fontSize = 9.sp,
                                fontWeight = if (isPinned) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isPinned) {
                                    if (isFocus) focusedSeries.color else MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                }
                            )
                        }
                    }
                }

                // Friendly Empty-State Overlay when no logs exist in the timeframe
                if (!hasAnyDataInWindow) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 16.dp, vertical = 24.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isFocus) focusedSeries.icon else Icons.Default.ShowChart,
                                contentDescription = null,
                                tint = if (isFocus) focusedSeries.color else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = if (isFocus) "No ${focusedSeries.name} logs in last $daysCount days" else "No data in last $daysCount days",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Try switching to 30D / 90D or log a new reading.",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusStatsFourGrid(
    series: HealthMetricSeries,
    stats: SeriesPeriodStats,
    daysCount: Int
) {
    val hasTarget = series.healthyMin != null || series.healthyMax != null || series.targetOrNormal > 0.0
    val goalMetricTitle = when {
        series.isVolumeMetric -> "Goal Hit"
        hasTarget -> "In Range"
        else -> "Logged"
    }
    val goalMetricVal = when {
        stats.totalLoggedDays == 0 -> "--"
        series.isVolumeMetric -> "${stats.inTargetCount}/${stats.totalLoggedDays}d"
        hasTarget -> "${(stats.inTargetCount * 100) / stats.totalLoggedDays}%"
        else -> "${stats.totalLoggedDays}d"
    }
    val goalMetricSub = when {
        stats.totalLoggedDays == 0 -> "No logs"
        series.isVolumeMetric -> "of $daysCount days"
        hasTarget -> "${stats.inTargetCount}/${stats.totalLoggedDays} logs"
        else -> "in ${daysCount}d"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TrendMiniStatTile(
            label = "Average",
            value = stats.avg?.let { formatStatValue(it) } ?: "--",
            sub = if (stats.avg != null) series.shortUnit else "No data",
            accent = series.color,
            modifier = Modifier.weight(1f)
        )
        TrendMiniStatTile(
            label = "Peak",
            value = stats.maxVal?.let { formatStatValue(it) } ?: "--",
            sub = formatShortDate(stats.maxDate).ifBlank { "--" },
            accent = BrandOrange,
            modifier = Modifier.weight(1f)
        )
        TrendMiniStatTile(
            label = "Low",
            value = stats.minVal?.let { formatStatValue(it) } ?: "--",
            sub = formatShortDate(stats.minDate).ifBlank { "--" },
            accent = BrandCyan,
            modifier = Modifier.weight(1f)
        )
        TrendMiniStatTile(
            label = goalMetricTitle,
            value = goalMetricVal,
            sub = goalMetricSub,
            accent = BrandGreen,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TrendMiniStatTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.18f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CollapsibleScaleReferenceCard(
    compareSeries: List<HealthMetricSeries>,
    allRanges: Map<String, MetricRange>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onFocusMetric: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Metric Scale Ranges (${compareSeries.size})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse scales" else "Expand scales",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                    compareSeries.forEach { series ->
                        val r = allRanges[series.id] ?: MetricRange(0.0, 100.0)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onFocusMetric(series.id) }
                                .padding(vertical = 5.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(series.color)
                                )
                                Text(
                                    text = series.name,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${formatYValue(r.minVal)} – ${formatYValue(r.maxVal)} ${series.shortUnit}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = series.color
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricSparklineCard(
    series: HealthMetricSeries,
    stats: SeriesPeriodStats,
    datesList: List<String>,
    range: MetricRange,
    isFocused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sparkPoints = remember(series.dailyValues, datesList, range) {
        datesList.mapIndexedNotNull { idx, key ->
            series.dailyValues[key]?.let { v ->
                val xFrac = if (datesList.size > 1) idx.toFloat() / (datesList.size - 1).toFloat() else 0.5f
                val yFrac = range.normalize(v)
                xFrac to yFrac
            }
        }
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isFocused) series.color.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (isFocused) 1.5.dp else 1.dp,
            color = if (isFocused) series.color else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
        ),
        modifier = modifier.testTag("sparkline_card_${series.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(series.color.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = series.icon,
                            contentDescription = series.name,
                            tint = series.color,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = series.name,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Latest Value & Mini Sparkline
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val valueStr = when {
                        stats.latestVal == null -> "--"
                        series.id == "bp" && stats.latestSecondaryVal != null -> "${stats.latestVal.toInt()}/${stats.latestSecondaryVal.toInt()}"
                        else -> formatStatValue(stats.latestVal)
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = valueStr,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        if (valueStr != "--") {
                            Text(
                                text = series.shortUnit,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = stats.avg?.let { "Avg ${formatStatValue(it)} ${series.shortUnit}" } ?: "No recent logs",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Inline Mini Sparkline Canvas
                Canvas(
                    modifier = Modifier
                        .width(52.dp)
                        .height(26.dp)
                ) {
                    if (sparkPoints.size >= 2) {
                        val path = Path()
                        sparkPoints.forEachIndexed { idx, (xf, yf) ->
                            val x = xf * size.width
                            val y = size.height * (1f - yf.coerceIn(0.08f, 0.92f))
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = series.color,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        val last = sparkPoints.last()
                        drawCircle(
                            color = series.color,
                            radius = 2.8.dp.toPx(),
                            center = Offset(last.first * size.width, size.height * (1f - last.second.coerceIn(0.08f, 0.92f)))
                        )
                    } else if (sparkPoints.size == 1) {
                        val pt = sparkPoints.first()
                        drawCircle(
                            color = series.color,
                            radius = 3.dp.toPx(),
                            center = Offset(size.width / 2f, size.height * (1f - pt.second.coerceIn(0.15f, 0.85f)))
                        )
                    } else {
                        drawLine(
                            color = series.color.copy(alpha = 0.25f),
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )
                    }
                }
            }
        }
    }
}
