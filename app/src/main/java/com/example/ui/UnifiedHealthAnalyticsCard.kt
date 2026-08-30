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

            // Interactive Multi-Line Canvas with Touch and Hold / Hover support
            val onSurfaceColor = MaterialTheme.colorScheme.onSurface
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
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
                        .padding(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 28.dp)
                ) {
                    val w = size.width
                    val h = size.height

                    if (datesList.isEmpty()) return@Canvas

                    val stepX = if (datesList.size > 1) w / (datesList.size - 1) else w

                    // Draw Horizontal Grid lines (0%, 25%, 50%, 75%, 100%)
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

                    // For each active series, compute normalized points and draw multi-line path
                    activeSeriesList.forEach { series ->
                        // Gather values across dates
                        val rawValues = datesList.map { date ->
                            series.dailyValues[date]
                        }

                        // Determine normalization range
                        val nonNullValues = rawValues.filterNotNull()
                        val minVal = if (nonNullValues.isNotEmpty()) nonNullValues.minOrNull() ?: 0.0 else 0.0
                        val maxVal = if (nonNullValues.isNotEmpty()) nonNullValues.maxOrNull() ?: series.targetOrNormal else series.targetOrNormal
                        val effectiveMin = if (minVal == maxVal) (minVal * 0.8).coerceAtLeast(0.0) else minVal
                        val effectiveMax = if (minVal == maxVal) (maxVal * 1.2).coerceAtLeast(1.0) else maxVal
                        val range = max(0.0001, effectiveMax - effectiveMin)

                        // Build Points list (x, y)
                        val points = mutableListOf<Offset?>()
                        for (idx in datesList.indices) {
                            val v = rawValues[idx]
                            if (v != null) {
                                val normY = ((v - effectiveMin) / range).toFloat().coerceIn(0f, 1f)
                                val x = idx * stepX
                                val y = h * (1f - normY) // Invert Y coordinate
                                points.add(Offset(x, y))
                            } else {
                                points.add(null)
                            }
                        }

                        // Draw Path segments connecting non-null points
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

                                // Soft area wash
                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            series.color.copy(alpha = 0.12f),
                                            series.color.copy(alpha = 0.01f)
                                        )
                                    )
                                )
                            }

                            // Draw the line stroke
                            drawPath(
                                path = strokePath,
                                color = series.color,
                                style = Stroke(
                                    width = 3.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        // Draw glowing dots for each recorded data point
                        points.forEachIndexed { _, pt ->
                            if (pt != null) {
                                // Outer halo
                                drawCircle(
                                    color = series.color.copy(alpha = 0.25f),
                                    radius = 6.dp.toPx(),
                                    center = pt
                                )
                                // Inner dot
                                drawCircle(
                                    color = series.color,
                                    radius = 3.5.dp.toPx(),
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
                        .padding(horizontal = 14.dp, vertical = 4.dp),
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
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f)),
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

                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(82.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = series.color.copy(alpha = 0.08f)),
                                border = androidx.compose.foundation.BorderStroke(1.dp, series.color.copy(alpha = 0.25f))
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
