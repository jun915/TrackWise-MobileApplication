package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.max
import kotlin.math.min

/**
 * Health Metric Series descriptor for Unified Multi-Line Chart
 */
data class HealthMetricSeries(
    val id: String,
    val name: String,
    val emoji: String,
    val unit: String,
    val color: Color,
    val dailyValues: Map<String, Double>, // yyyy-MM-dd -> raw value
    val targetOrNormal: Double = 0.0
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
        value == 0.0 -> "0"
        value % 1.0 == 0.0 -> value.toInt().toString()
        else -> DecimalFormat("#.#").format(value)
    }
}

fun computeMetricRange(series: HealthMetricSeries, dates: List<String>): MetricRange {
    val values = dates.mapNotNull { series.dailyValues[it] }
    val dataMin = values.minOrNull()
    val dataMax = values.maxOrNull()

    val (floor, ceil) = when (series.id) {
        "water" -> {
            val top = max(10.0, (dataMax ?: 8.0) + 1.0)
            Pair(0.0, top)
        }
        "sleep" -> {
            val top = max(10.0, (dataMax ?: 8.0) + 1.0)
            Pair(0.0, top)
        }
        "exercise" -> {
            val top = max(60.0, (((dataMax ?: 45.0) + 14) / 15).toInt() * 15.0)
            Pair(0.0, top)
        }
        "weight" -> {
            if (dataMin != null && dataMax != null) {
                val low = max(20.0, (dataMin - 5.0).toInt().toDouble())
                val high = (dataMax + 5.0).toInt().toDouble()
                Pair(low, max(low + 10.0, high))
            } else {
                Pair(50.0, 90.0)
            }
        }
        "sugar" -> {
            if (dataMin != null && dataMax != null) {
                val low = max(40.0, (dataMin - 15.0).toInt().toDouble())
                val high = (dataMax + 15.0).toInt().toDouble()
                Pair(low, max(low + 30.0, high))
            } else {
                Pair(60.0, 160.0)
            }
        }
        "bp" -> {
            if (dataMin != null && dataMax != null) {
                val low = max(60.0, (dataMin - 15.0).toInt().toDouble())
                val high = (dataMax + 15.0).toInt().toDouble()
                Pair(low, max(low + 30.0, high))
            } else {
                Pair(80.0, 160.0)
            }
        }
        "waist" -> {
            if (dataMin != null && dataMax != null) {
                val low = max(18.0, (dataMin - 3.0).toInt().toDouble())
                val high = (dataMax + 3.0).toInt().toDouble()
                Pair(low, max(low + 8.0, high))
            } else {
                Pair(24.0, 44.0)
            }
        }
        else -> {
            val low = dataMin ?: 0.0
            val high = dataMax ?: series.targetOrNormal
            val effectiveMin = if (low == high) (low * 0.8).coerceAtLeast(0.0) else low
            val effectiveMax = if (low == high) (high * 1.2).coerceAtLeast(1.0) else high
            Pair(effectiveMin, effectiveMax)
        }
    }
    return MetricRange(floor, ceil)
}

@OptIn(ExperimentalLayoutApi::class)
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
    var selectedTimeframe by rememberSaveable { mutableStateOf("7 Days") } // "7 Days", "30 Days", "90 Days"
    val timeframes = listOf("7 Days", "30 Days", "90 Days")

    // Date range calculation
    val calendar = Calendar.getInstance()
    val sdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val displaySdf = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val daySdf = remember { SimpleDateFormat("EEE", Locale.getDefault()) }

    val daysCount = when (selectedTimeframe) {
        "7 Days" -> 7
        "30 Days" -> 30
        "90 Days" -> 90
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

    // Process datasets into daily aggregates
    val waterDaily = remember(waterLogs, datesList) {
        val map = mutableMapOf<String, Double>()
        waterLogs.forEach { log ->
            val dateKey = log.date.take(10)
            map[dateKey] = (map[dateKey] ?: 0.0) + log.glasses.toDouble()
        }
        map
    }

    val weightDaily = remember(weightLogs, datesList) {
        val map = mutableMapOf<String, Double>()
        // If multiple in a day, take the last one
        weightLogs.sortedBy { it.date }.forEach { entry ->
            val dateKey = entry.date.take(10)
            map[dateKey] = entry.weightKg
        }
        map
    }

    val sleepDaily = remember(sleepLogs, datesList) {
        val map = mutableMapOf<String, Double>()
        sleepLogs.forEach { log ->
            val dateKey = log.date.take(10)
            map[dateKey] = (map[dateKey] ?: 0.0) + log.hoursSlept
        }
        map
    }

    val exerciseDaily = remember(exerciseLogs, datesList) {
        val map = mutableMapOf<String, Double>()
        exerciseLogs.forEach { log ->
            val dateKey = log.date.take(10)
            map[dateKey] = (map[dateKey] ?: 0.0) + log.durationMinutes.toDouble()
        }
        map
    }

    val bloodSugarDaily = remember(vitalReadings, datesList) {
        val map = mutableMapOf<String, Double>()
        vitalReadings.filter { it.type.lowercase().contains("sugar") || it.type.lowercase().contains("glucose") }
            .sortedBy { it.date }
            .forEach { reading ->
                val dateKey = reading.date.take(10)
                reading.value.toDoubleOrNull()?.let {
                    map[dateKey] = it
                }
            }
        map
    }

    val bloodPressureDaily = remember(vitalReadings, datesList) {
        val map = mutableMapOf<String, Double>()
        vitalReadings.filter { it.type.lowercase().contains("pressure") || it.type.lowercase().contains("bp") }
            .sortedBy { it.date }
            .forEach { reading ->
                val dateKey = reading.date.take(10)
                // If format is "120/80", extract systolic
                val systolic = reading.value.split("/").firstOrNull()?.trim()?.toDoubleOrNull() ?: reading.value.toDoubleOrNull()
                if (systolic != null) {
                    map[dateKey] = systolic
                }
            }
        map
    }

    val waistDaily = remember(vitalReadings, datesList) {
        val map = mutableMapOf<String, Double>()
        vitalReadings.filter { it.type.lowercase().contains("waist") }
            .sortedBy { it.date }
            .forEach { reading ->
                val dateKey = reading.date.take(10)
                reading.value.toDoubleOrNull()?.let {
                    map[dateKey] = it
                }
            }
        map
    }

    // Build metric series list
    val allSeries = remember(waterDaily, weightDaily, sleepDaily, exerciseDaily, bloodSugarDaily, bloodPressureDaily, waistDaily) {
        listOf(
            HealthMetricSeries(
                id = "water",
                name = "Water",
                emoji = "💧",
                unit = "glasses",
                color = Color(0xFF0284C7), // Sky Blue
                dailyValues = waterDaily,
                targetOrNormal = 8.0
            ),
            HealthMetricSeries(
                id = "weight",
                name = "Weight",
                emoji = "⚖️",
                unit = "kg",
                color = Color(0xFF6366F1), // Indigo
                dailyValues = weightDaily,
                targetOrNormal = 70.0
            ),
            HealthMetricSeries(
                id = "sleep",
                name = "Sleep",
                emoji = "😴",
                unit = "hrs",
                color = Color(0xFFF59E0B), // Amber
                dailyValues = sleepDaily,
                targetOrNormal = 8.0
            ),
            HealthMetricSeries(
                id = "exercise",
                name = "Exercise",
                emoji = "🏃",
                unit = "mins",
                color = Color(0xFF10B981), // Emerald Green
                dailyValues = exerciseDaily,
                targetOrNormal = 45.0
            ),
            HealthMetricSeries(
                id = "sugar",
                name = "Blood Sugar",
                emoji = "🩸",
                unit = "mg/dL",
                color = Color(0xFFE11D48), // Rose Red
                dailyValues = bloodSugarDaily,
                targetOrNormal = 100.0
            ),
            HealthMetricSeries(
                id = "bp",
                name = "Systolic BP",
                emoji = "🩺",
                unit = "mmHg",
                color = Color(0xFF8B5CF6), // Purple
                dailyValues = bloodPressureDaily,
                targetOrNormal = 120.0
            ),
            HealthMetricSeries(
                id = "waist",
                name = "Waist",
                emoji = "📏",
                unit = "in",
                color = Color(0xFFEC4899), // Bright Pink
                dailyValues = waistDaily,
                targetOrNormal = 32.0
            )
        )
    }

    // Active metric toggle set (persisted across scroll via rememberSaveable)
    var selectedMetricIdsList by rememberSaveable {
        mutableStateOf(listOf("water", "weight", "sleep", "exercise", "sugar", "bp", "waist"))
    }

    val selectedMetricIds = remember(selectedMetricIdsList) {
        selectedMetricIdsList.toSet()
    }

    val activeSeriesList = remember(allSeries, selectedMetricIds) {
        allSeries.filter { selectedMetricIds.contains(it.id) }
    }

    // Y-Axis parameter focus: "all" or specific metric ID (e.g. "water", "weight", etc.)
    var focusedMetricId by rememberSaveable { mutableStateOf("all") }

    // Precalculate clinical/data bounds covering the whole Y-axis for each series
    val allRanges = remember(allSeries, datesList) {
        allSeries.associate { it.id to computeMetricRange(it, datesList) }
    }

    val focusedSeries = remember(focusedMetricId, allSeries) {
        allSeries.find { it.id == focusedMetricId }
    }

    // Touch scrubber state (index of hovered date)
    var hoveredDateIndex by remember { mutableStateOf<Int?>(null) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                RoundedCornerShape(20.dp)
            ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row: Title & Timeframe Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShowChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = cardTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "All health parameters combined in one chart",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Timeframe Segmented Switcher & Quick All Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Timeframe buttons
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    timeframes.forEach { tf ->
                        val isSelected = selectedTimeframe == tf
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { selectedTimeframe = tf }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tf,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Toggle All Button
                TextButton(
                    onClick = {
                        selectedMetricIdsList = if (selectedMetricIds.size == allSeries.size) {
                            listOf(allSeries.first().id)
                        } else {
                            allSeries.map { it.id }
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (selectedMetricIds.size == allSeries.size) "Deselect All" else "Select All",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Metric Toggle Filter Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                allSeries.forEach { series ->
                    val isChecked = selectedMetricIds.contains(series.id)
                    val dataPointsCount = series.dailyValues.count { datesList.contains(it.key) }

                    FilterChip(
                        selected = isChecked,
                        onClick = {
                            selectedMetricIdsList = if (isChecked) {
                                if (selectedMetricIdsList.size > 1) selectedMetricIdsList.filter { it != series.id } else selectedMetricIdsList
                            } else {
                                selectedMetricIdsList + series.id
                            }
                        },
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isChecked) series.color else Color.Gray)
                                )
                                Text(
                                    text = "${series.emoji} ${series.name}",
                                    fontSize = 11.sp,
                                    fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Normal
                                )
                                if (dataPointsCount > 0) {
                                    Text(
                                        text = "($dataPointsCount)",
                                        fontSize = 10.sp,
                                        color = if (isChecked) series.color else Color.Gray
                                    )
                                }
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = series.color.copy(alpha = 0.15f),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isChecked,
                            borderColor = if (isChecked) series.color.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                            selectedBorderColor = series.color,
                            borderWidth = if (isChecked) 1.5.dp else 1.dp
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // Y-Axis Parameter Scale Selector & Mode Banner
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        Icon(
                            imageVector = Icons.Default.SwapVert,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Y-Axis Scale Mode:",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Active mode badge
                    val activeLabel = if (focusedMetricId == "all" || focusedSeries == null) {
                        "Covering All Parameters (%)"
                    } else {
                        "Covering ${focusedSeries.name} (${focusedSeries.unit})"
                    }
                    val badgeColor = if (focusedMetricId == "all" || focusedSeries == null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        focusedSeries.color
                    }
                    Text(
                        text = activeLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor
                    )
                }

                // Horizontal scroll chips to choose which parameter scale to cover in the Y-axis
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isAllActive = focusedMetricId == "all"
                    FilterChip(
                        selected = isAllActive,
                        onClick = { focusedMetricId = "all" },
                        label = {
                            Text(
                                text = "📊 All Parameters (%)",
                                fontSize = 11.sp,
                                fontWeight = if (isAllActive) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        shape = RoundedCornerShape(10.dp)
                    )

                    allSeries.forEach { series ->
                        val isFocused = focusedMetricId == series.id
                        val r = allRanges[series.id]
                        val rangeText = if (r != null) " (${formatYValue(r.minVal)}-${formatYValue(r.maxVal)} ${series.unit.take(3)})" else ""

                        FilterChip(
                            selected = isFocused,
                            onClick = {
                                focusedMetricId = if (isFocused) "all" else series.id
                                if (!selectedMetricIds.contains(series.id)) {
                                    selectedMetricIdsList = selectedMetricIdsList + series.id
                                }
                            },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(series.color)
                                    )
                                    Text(
                                        text = "${series.emoji} ${series.name}$rangeText",
                                        fontSize = 11.sp,
                                        fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = series.color.copy(alpha = 0.18f),
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isFocused,
                                borderColor = if (isFocused) series.color else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                                selectedBorderColor = series.color,
                                borderWidth = if (isFocused) 1.5.dp else 1.dp
                            ),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }
            }

            // Interactive Multi-Line Canvas with Dedicated Full Y-Axis
            val onSurfaceColor = MaterialTheme.colorScheme.onSurface
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(245.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 14.dp, bottom = 10.dp, start = 2.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1. DEDICATED Y-AXIS COLUMN (Left - compact width to maximize graph canvas space)
                    val yAxisWidth = if (focusedMetricId == "all" || focusedSeries == null) 30.dp else 42.dp
                    Column(
                        modifier = Modifier
                            .width(yAxisWidth)
                            .fillMaxHeight()
                            .padding(bottom = 24.dp) // Space for bottom date labels
                            .clickable {
                                // Tapping Y-axis cycles through active parameters and "all"
                                val order = listOf("all") + activeSeriesList.map { it.id }
                                val nextIdx = (order.indexOf(focusedMetricId) + 1) % order.size
                                focusedMetricId = order[nextIdx]
                            },
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        val levels = listOf(1.0, 0.75, 0.50, 0.25, 0.0)
                        levels.forEachIndexed { idx, ratio ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                val labelText: String
                                val labelColor: Color
                                val labelWeight: FontWeight

                                if (focusedMetricId == "all" || focusedSeries == null) {
                                    labelText = when (ratio) {
                                        1.0 -> "100%"
                                        0.75 -> "75%"
                                        0.50 -> "50%"
                                        0.25 -> "25%"
                                        else -> "0%"
                                    }
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                                    labelWeight = if (ratio == 1.0 || ratio == 0.0) FontWeight.Bold else FontWeight.Medium
                                } else {
                                    val r = allRanges[focusedSeries.id] ?: MetricRange(0.0, 100.0)
                                    val v = r.valueAtRatio(ratio)
                                    val unitTag = if (idx == 0) " ${focusedSeries.unit.take(3)}" else ""
                                    labelText = "${formatYValue(v)}$unitTag"
                                    labelColor = focusedSeries.color
                                    labelWeight = FontWeight.Bold
                                }

                                Text(
                                    text = labelText,
                                    fontSize = 8.sp,
                                    fontWeight = labelWeight,
                                    color = labelColor,
                                    textAlign = TextAlign.End,
                                    maxLines = 1
                                )

                                // Tick marker connecting to gridline
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(1.dp)
                                        .background(labelColor.copy(alpha = 0.5f))
                                )
                            }
                        }
                    }

                    // 2. MAIN GRAPH CANVAS & DATE TICKS AREA (Right - Expanded Width)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pointerInput(datesList.size) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pointer = event.changes.firstOrNull()
                                        if (pointer != null) {
                                            if (pointer.pressed) {
                                                val stepX = size.width / max(1, datesList.size - 1)
                                                val index = (pointer.position.x / stepX).toInt().coerceIn(0, datesList.size - 1)
                                                hoveredDateIndex = index
                                            } else {
                                                hoveredDateIndex = null
                                            }
                                        } else {
                                            hoveredDateIndex = null
                                        }
                                    }
                                }
                            }
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 26.dp)
                        ) {
                            val w = size.width
                            val h = size.height

                            if (datesList.isEmpty()) return@Canvas

                            val stepX = if (datesList.size > 1) w / (datesList.size - 1) else w

                            // Draw Y-Axis vertical baseline line
                            drawLine(
                                color = Color.Gray.copy(alpha = 0.25f),
                                start = Offset(0f, 0f),
                                end = Offset(0f, h),
                                strokeWidth = 1.2.dp.toPx()
                            )

                            // Draw Horizontal Grid lines (100%, 75%, 50%, 25%, 0%)
                            val gridLines = 4
                            for (i in 0..gridLines) {
                                val y = h * (i / gridLines.toFloat())
                                drawLine(
                                    color = Color.Gray.copy(alpha = 0.15f),
                                    start = Offset(0f, y),
                                    end = Offset(w, y),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }

                            // If a metric is focused, draw its clinical target/normal dashed reference line
                            if (focusedSeries != null && focusedSeries.targetOrNormal > 0.0) {
                                val r = allRanges[focusedSeries.id] ?: MetricRange(0.0, 100.0)
                                if (focusedSeries.targetOrNormal >= r.minVal && focusedSeries.targetOrNormal <= r.maxVal) {
                                    val targetNormY = r.normalize(focusedSeries.targetOrNormal)
                                    val targetY = h * (1f - targetNormY)
                                    drawLine(
                                        color = focusedSeries.color.copy(alpha = 0.75f),
                                        start = Offset(0f, targetY),
                                        end = Offset(w, targetY),
                                        strokeWidth = 1.5.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                    )
                                }
                            }

                            // Draw lines for each active series
                            activeSeriesList.forEach { series ->
                                val isFocused = focusedMetricId == series.id
                                val isAll = focusedMetricId == "all"
                                val range = allRanges[series.id] ?: MetricRange(0.0, 100.0)

                                // Build Points list (x, y)
                                val points = mutableListOf<Offset?>()
                                for (idx in datesList.indices) {
                                    val dateKey = datesList[idx]
                                    val v = series.dailyValues[dateKey]
                                    if (v != null) {
                                        val normY = range.normalize(v)
                                        val x = idx * stepX
                                        val y = h * (1f - normY)
                                        points.add(Offset(x, y))
                                    } else {
                                        points.add(null)
                                    }
                                }

                                val validPoints = points.filterNotNull()
                                if (validPoints.size >= 2) {
                                    val strokePath = Path()
                                    val fillPath = Path()

                                    var isFirst = true
                                    var firstPoint: Offset? = null
                                    var lastPoint: Offset? = null

                                    for (i in 0 until points.size) {
                                        val pt = points[i]
                                        if (pt != null) {
                                            if (isFirst) {
                                                strokePath.moveTo(pt.x, pt.y)
                                                fillPath.moveTo(pt.x, h)
                                                fillPath.lineTo(pt.x, pt.y)
                                                firstPoint = pt
                                                isFirst = false
                                            } else {
                                                val prev = lastPoint ?: pt
                                                val midX = (prev.x + pt.x) / 2f
                                                strokePath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                                                fillPath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                                            }
                                            lastPoint = pt
                                        }
                                    }

                                    if (lastPoint != null && firstPoint != null) {
                                        fillPath.lineTo(lastPoint.x, h)
                                        fillPath.close()

                                        val fillAlpha = if (isFocused) 0.22f else if (isAll) 0.10f else 0.03f
                                        drawPath(
                                            path = fillPath,
                                            brush = Brush.verticalGradient(
                                                colors = listOf(
                                                    series.color.copy(alpha = fillAlpha),
                                                    series.color.copy(alpha = 0.01f)
                                                )
                                            )
                                        )
                                    }

                                    // Line stroke
                                    val strokeWidth = if (isFocused) 3.5.dp.toPx() else if (isAll) 2.6.dp.toPx() else 1.8.dp.toPx()
                                    val lineAlpha = if (isFocused) 1f else if (isAll) 0.9f else 0.35f
                                    drawPath(
                                        path = strokePath,
                                        color = series.color.copy(alpha = lineAlpha),
                                        style = Stroke(
                                            width = strokeWidth,
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }

                                // Glowing dots for recorded data points
                                points.forEachIndexed { _, pt ->
                                    if (pt != null) {
                                        val dotAlpha = if (isFocused) 1f else if (isAll) 0.9f else 0.4f
                                        if (isFocused) {
                                            drawCircle(
                                                color = series.color.copy(alpha = 0.35f),
                                                radius = 7.dp.toPx(),
                                                center = pt
                                            )
                                        }
                                        drawCircle(
                                            color = series.color.copy(alpha = dotAlpha),
                                            radius = if (isFocused) 4.dp.toPx() else 3.dp.toPx(),
                                            center = pt
                                        )
                                        drawCircle(
                                            color = Color.White,
                                            radius = 1.5.dp.toPx(),
                                            center = pt
                                        )
                                    }
                                }
                            }

                            // Scrubber vertical line if hovered
                            hoveredDateIndex?.let { hIdx ->
                                if (hIdx in datesList.indices) {
                                    val hX = hIdx * stepX
                                    drawLine(
                                        color = onSurfaceColor.copy(alpha = 0.6f),
                                        start = Offset(hX, 0f),
                                        end = Offset(hX, h),
                                        strokeWidth = 1.5.dp.toPx()
                                    )
                                }
                            }
                        }

                        // Date ticks along the bottom
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val labelInterval = when {
                                datesList.size <= 7 -> 1
                                datesList.size <= 30 -> 5
                                else -> 15
                            }

                            datesList.forEachIndexed { index, dateStr ->
                                if (index == 0 || index == datesList.size - 1 || index % labelInterval == 0) {
                                    val cal = Calendar.getInstance()
                                    try {
                                        sdf.parse(dateStr)?.let { cal.time = it }
                                    } catch (_: Exception) {}

                                    val label = if (daysCount <= 7) {
                                        daySdf.format(cal.time)
                                    } else {
                                        displaySdf.format(cal.time)
                                    }

                                    Text(
                                        text = label,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (hoveredDateIndex == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }

                        // Tooltip Overlay for Hovered / Tapped Date
                        hoveredDateIndex?.let { hIdx ->
                            if (hIdx in datesList.indices) {
                                val dateKey = datesList[hIdx]
                                var displayDate = dateKey
                                try {
                                    sdf.parse(dateKey)?.let { displayDate = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(it) }
                                } catch (_: Exception) {}

                                Card(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 4.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.94f)),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = displayDate,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            color = MaterialTheme.colorScheme.inverseOnSurface
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            activeSeriesList.forEach { s ->
                                                val v = s.dailyValues[dateKey]
                                                val formatted = if (v != null) {
                                                    val df = DecimalFormat("#.#")
                                                    "${df.format(v)} ${s.unit}"
                                                } else "--"

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(s.color)
                                                    )
                                                    Text(
                                                        text = "${s.emoji} $formatted",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.inverseOnSurface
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
            }

            // Whole Parameters Y-Axis Range Coverage Ledger
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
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
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Y-Axis Parameter Ranges Coverage",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Tap row to scale Y-axis",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Table Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Parameter", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.3f))
                        Text("0% (Base)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(0.9f))
                        Text("50% (Mid)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(0.9f))
                        Text("100% (Peak)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        Text("Target", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), thickness = 0.8.dp)

                    // Rows for each active parameter
                    activeSeriesList.forEach { series ->
                        val isFocused = focusedMetricId == series.id
                        val r = allRanges[series.id] ?: MetricRange(0.0, 100.0)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isFocused) series.color.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable {
                                    focusedMetricId = if (isFocused) "all" else series.id
                                }
                                .padding(horizontal = 4.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Parameter Name & Emoji
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(series.color)
                                )
                                Text(
                                    text = "${series.emoji} ${series.name}",
                                    fontSize = 11.sp,
                                    fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isFocused) series.color else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }

                            // 0% Floor
                            Text(
                                text = "${formatYValue(r.minVal)} ${series.unit.take(3)}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.9f),
                                maxLines = 1
                            )

                            // 50% Mid
                            Text(
                                text = "${formatYValue(r.valueAtRatio(0.5))}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.9f),
                                maxLines = 1
                            )

                            // 100% Peak
                            Text(
                                text = "${formatYValue(r.maxVal)} ${series.unit.take(3)}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = series.color,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                                maxLines = 1
                            )

                            // Target
                            Text(
                                text = if (series.targetOrNormal > 0) "${formatYValue(series.targetOrNormal)}" else "—",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.9f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Metric Summary Cards Row - Uniform size for all active indicators
            Text(
                text = "Active Health Indicators Overview",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val columns = 3
            val rows = activeSeriesList.chunked(columns)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { series ->
                            val valuesInPeriod = datesList.mapNotNull { series.dailyValues[it] }
                            val latestValue = series.dailyValues.entries.sortedBy { it.key }.lastOrNull()?.value
                            val avgValue = if (valuesInPeriod.isNotEmpty()) valuesInPeriod.average() else null
                            val df = DecimalFormat("#.##")
                            val isFocused = focusedMetricId == series.id

                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(82.dp)
                                    .clickable {
                                        focusedMetricId = if (focusedMetricId == series.id) "all" else series.id
                                    },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isFocused) series.color.copy(alpha = 0.16f) else series.color.copy(alpha = 0.08f)
                                ),
                                border = androidx.compose.foundation.BorderStroke(
                                    if (isFocused) 1.5.dp else 1.dp,
                                    if (isFocused) series.color else series.color.copy(alpha = 0.25f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(text = series.emoji, fontSize = 12.sp)
                                        Text(
                                            text = series.name,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = series.color,
                                            maxLines = 1
                                        )
                                    }
                                    Text(
                                        text = if (latestValue != null) "${df.format(latestValue)} ${series.unit}" else "No Log",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = if (avgValue != null) "Avg: ${df.format(avgValue)} ${series.unit}" else "No Avg",
                                        fontSize = 9.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        // Fill remaining spaces in row with empty Spacers to keep items exact same width
                        for (k in rowItems.size until columns) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
