package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandRose
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// ═════════════════════════════════════════════════════════════════════════════
// 1. GLOBAL TIME-RANGE BAR & KPI SUMMARY STRIP
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun AnalyticsTimeRangeBar(
    selectedRange: AnalyticsTimeRange,
    onSelectRange: (AnalyticsTimeRange) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    CompactChromeScope(maxFontScale = 1.18f) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
            modifier = modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnalyticsTimeRange.values().forEach { range ->
                    val active = range == selectedRange
                    val bg by animateColorAsState(
                        targetValue = if (active) accentColor else Color.Transparent,
                        label = "range_bg"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "range_fg"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .clickable { onSelectRange(range) }
                            .defaultMinSize(minHeight = 36.dp)
                            .padding(vertical = 6.dp)
                            .testTag("analytics_range_${range.shortLabel.lowercase()}")
                    ) {
                        Text(
                            text = range.shortLabel,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = fg,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AnalyticsKpiGrid(
    items: List<AnalyticsKpiItem>,
    modifier: Modifier = Modifier
) {
    val isLargeFont = LocalIsLargeFont.current
    val columns = if (isLargeFont) 1 else 2
    val rows = remember(items, columns) { items.chunked(columns) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { kpi ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        border = BorderStroke(1.dp, kpi.accent.copy(alpha = 0.22f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            kpi.accent.copy(alpha = 0.08f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .padding(horizontal = 13.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = kpi.label.uppercase(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                SectionIconBadge(
                                    icon = kpi.icon,
                                    tint = kpi.accent,
                                    size = 26.dp,
                                    isActive = true
                                )
                            }
                            AutoFitText(
                                text = kpi.value,
                                maxFontSize = 20.sp,
                                minFontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!kpi.deltaText.isNullOrBlank()) {
                                val deltaColor = when (kpi.deltaPositive) {
                                    true -> BrandGreen
                                    false -> BrandRose
                                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = deltaColor.copy(alpha = 0.13f)
                                ) {
                                    Text(
                                        text = kpi.deltaText,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = deltaColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                if (columns == 2 && rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 2. UNIFIED CHART CARD SHELL, MODE TOGGLE & EMPTY STATE
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun AnalyticsChartCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    insightText: String,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    selectedCallout: String? = null,
    onClearCallout: (() -> Unit)? = null,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionIconBadge(
                    icon = icon,
                    tint = accent,
                    size = 36.dp,
                    isActive = true
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!badgeText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accent.copy(alpha = 0.13f)
                            ) {
                                Text(
                                    text = badgeText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (headerAction != null) {
                    headerAction()
                }
            }

            // Interactive inspection callout bar
            AnimatedContent(
                targetState = selectedCallout,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                label = "chart_callout"
            ) { callout ->
                if (!callout.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.13f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Text(
                                text = callout,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (onClearCallout != null) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear selection",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onClearCallout() }
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Tap any data point to inspect exact values",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        )
                    }
                }
            }

            // Chart body
            content()

            // Plain-English Insight Footer Pill
            if (insightText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(0.8.dp, accent.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Insight",
                            tint = accent,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(15.dp)
                        )
                        Text(
                            text = insightText,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AnalyticsSegmentedToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            options.forEachIndexed { idx, label ->
                val active = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) accent else Color.Transparent)
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = label,
                        fontSize = 10.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun AnalyticsEmptyChartState(
    icon: ImageVector,
    accent: Color,
    title: String,
    tip: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
            .padding(vertical = 22.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionIconBadge(icon = icon, tint = accent, size = 42.dp, isActive = false)
        Text(
            text = title,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = tip,
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp
        )
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 3. INTERACTIVE AREA / LINE CHART (TAP & DRAG SCRUBBING)
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun InteractiveAreaLineChart(
    points: List<ChartSeriesPoint>,
    lineColor: Color,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 188.dp,
    valueFormatter: (Float) -> String = { it.roundToInt().toString() },
    referenceBand: ClosedFloatingPointRange<Float>? = null,
    referenceLine: Float? = null,
    allowNegative: Boolean = false
) {
    if (points.isEmpty()) return

    val progress = remember(points) { Animatable(0f) }
    LaunchedEffect(points) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(550, easing = FastOutSlowInEasing))
    }

    val rawMin = points.minOf { it.value }
    val rawMax = points.maxOf { it.value }
    val minVal = remember(rawMin, allowNegative, referenceLine, referenceBand) {
        val floor = if (allowNegative) min(0f, rawMin) else 0f
        val refMin = listOfNotNull(referenceLine, referenceBand?.start).minOrNull() ?: floor
        min(floor, min(rawMin, refMin))
    }
    val maxVal = remember(rawMax, minVal, referenceLine, referenceBand) {
        val refMax = listOfNotNull(referenceLine, referenceBand?.endInclusive).maxOrNull() ?: rawMax
        val hi = max(rawMax, refMax)
        if (hi <= minVal) minVal + 1f else hi * 1.12f
    }
    val rangeSpan = max(0.001f, maxVal - minVal)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Y-axis labels
            Column(
                modifier = Modifier
                    .width(44.dp)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(valueFormatter(maxVal), fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text(valueFormatter((maxVal + minVal) / 2f), fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text(valueFormatter(minVal), fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Spacer(modifier = Modifier.width(6.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val padX = 12.dp.toPx()
                            val usableW = max(1f, size.width - padX * 2f)
                            val idx = if (points.size == 1) 0 else {
                                (((offset.x - padX) / usableW) * (points.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, points.lastIndex)
                            }
                            onSelectIndex(if (selectedIndex == idx) null else idx)
                        }
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures { change, _ ->
                            val padX = 12.dp.toPx()
                            val usableW = max(1f, size.width - padX * 2f)
                            val idx = if (points.size == 1) 0 else {
                                (((change.position.x - padX) / usableW) * (points.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, points.lastIndex)
                            }
                            onSelectIndex(idx)
                        }
                    }
            ) {
                val padX = 12.dp.toPx()
                val padTop = 12.dp.toPx()
                val padBottom = 10.dp.toPx()
                val chartW = max(1f, size.width - padX * 2f)
                val chartH = max(1f, size.height - padTop - padBottom)

                fun yFor(v: Float): Float {
                    val norm = ((v - minVal) / rangeSpan).coerceIn(0f, 1f)
                    return padTop + chartH * (1f - norm)
                }

                // Horizontal grid lines
                for (g in 0..2) {
                    val y = padTop + chartH * (g / 2f)
                    drawLine(
                        color = gridColor,
                        start = Offset(padX, y),
                        end = Offset(size.width - padX, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    )
                }

                // Optional reference band (e.g., 7h-8h sleep zone)
                if (referenceBand != null) {
                    val topY = yFor(referenceBand.endInclusive)
                    val botY = yFor(referenceBand.start)
                    drawRect(
                        color = BrandGreen.copy(alpha = 0.09f),
                        topLeft = Offset(padX, topY),
                        size = Size(chartW, max(2f, botY - topY))
                    )
                }

                // Optional reference dashed line (e.g. target or zero line)
                if (referenceLine != null) {
                    val refY = yFor(referenceLine)
                    drawLine(
                        color = lineColor.copy(alpha = 0.45f),
                        start = Offset(padX, refY),
                        end = Offset(size.width - padX, refY),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
                    )
                }

                val coords = points.mapIndexed { idx, pt ->
                    val x = if (points.size == 1) padX + chartW / 2f
                    else padX + chartW * (idx.toFloat() / points.lastIndex.toFloat())
                    val animatedVal = minVal + (pt.value - minVal) * progress.value
                    Offset(x, yFor(animatedVal))
                }

                // Smooth bezier stroke & gradient fill
                if (coords.size >= 2) {
                    val strokePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 0 until coords.lastIndex) {
                            val p0 = coords[i]
                            val p1 = coords[i + 1]
                            val midX = (p0.x + p1.x) / 2f
                            cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                        }
                    }
                    val baselineY = if (allowNegative && minVal < 0f && maxVal > 0f) yFor(0f) else padTop + chartH
                    val fillPath = Path().apply {
                        addPath(strokePath)
                        lineTo(coords.last().x, baselineY)
                        lineTo(coords.first().x, baselineY)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.01f)),
                            startY = padTop,
                            endY = padTop + chartH
                        )
                    )
                    drawPath(
                        path = strokePath,
                        color = lineColor,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // Vertical selection guide & dots
                coords.forEachIndexed { idx, pt ->
                    val isSel = selectedIndex == idx
                    if (isSel) {
                        drawLine(
                            color = lineColor.copy(alpha = 0.45f),
                            start = Offset(pt.x, padTop),
                            end = Offset(pt.x, padTop + chartH),
                            strokeWidth = 1.4.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                        )
                        drawCircle(color = lineColor.copy(alpha = 0.22f), radius = 10.dp.toPx(), center = pt)
                    }
                    if (isSel || points.size <= 12) {
                        drawCircle(color = surfaceColor, radius = if (isSel) 5.5.dp.toPx() else 3.8.dp.toPx(), center = pt)
                        drawCircle(color = lineColor, radius = if (isSel) 4.dp.toPx() else 2.5.dp.toPx(), center = pt)
                    }
                }
            }
        }

        // X-axis labels row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 50.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val step = max(1, (points.size / 6f).roundToInt())
            points.forEachIndexed { idx, pt ->
                if (idx == 0 || idx == points.lastIndex || idx % step == 0) {
                    Text(
                        text = pt.label,
                        fontSize = 9.5.sp,
                        fontWeight = if (selectedIndex == idx) FontWeight.Bold else FontWeight.Medium,
                        color = if (selectedIndex == idx) lineColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 4. INTERACTIVE MULTI-LINE CHART (e.g. Vitals BP Systolic/Diastolic)
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun InteractiveMultiLineChart(
    labels: List<String>,
    series: List<MultiSeriesLine>,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 185.dp,
    valueFormatter: (Float) -> String = { it.roundToInt().toString() }
) {
    if (labels.isEmpty() || series.isEmpty()) return
    val allVals = series.flatMap { it.values }
    if (allVals.isEmpty()) return

    val minVal = (allVals.minOrNull() ?: 0f) * 0.9f
    val maxVal = max(minVal + 1f, (allVals.maxOrNull() ?: 1f) * 1.1f)
    val span = max(0.001f, maxVal - minVal)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Legend pills
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            series.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(s.color))
                    Text(s.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().height(height)) {
            Column(
                modifier = Modifier.width(40.dp).fillMaxHeight().padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(valueFormatter(maxVal), fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(valueFormatter((maxVal + minVal) / 2f), fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(valueFormatter(minVal), fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(labels) {
                        detectTapGestures { offset ->
                            val padX = 12.dp.toPx()
                            val usableW = max(1f, size.width - padX * 2f)
                            val idx = if (labels.size == 1) 0 else {
                                (((offset.x - padX) / usableW) * (labels.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, labels.lastIndex)
                            }
                            onSelectIndex(if (selectedIndex == idx) null else idx)
                        }
                    }
            ) {
                val padX = 12.dp.toPx()
                val padTop = 10.dp.toPx()
                val padBottom = 10.dp.toPx()
                val chartW = max(1f, size.width - padX * 2f)
                val chartH = max(1f, size.height - padTop - padBottom)
                fun yFor(v: Float) = padTop + chartH * (1f - ((v - minVal) / span).coerceIn(0f, 1f))

                for (g in 0..2) {
                    val y = padTop + chartH * (g / 2f)
                    drawLine(gridColor, Offset(padX, y), Offset(size.width - padX, y), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                }

                series.forEach { s ->
                    val coords = s.values.mapIndexed { idx, v ->
                        val x = if (labels.size == 1) padX + chartW / 2f else padX + chartW * (idx.toFloat() / labels.lastIndex)
                        Offset(x, yFor(v))
                    }
                    if (coords.size >= 2) {
                        val path = Path().apply {
                            moveTo(coords.first().x, coords.first().y)
                            for (i in 0 until coords.lastIndex) {
                                val midX = (coords[i].x + coords[i + 1].x) / 2f
                                cubicTo(midX, coords[i].y, midX, coords[i + 1].y, coords[i + 1].x, coords[i + 1].y)
                            }
                        }
                        drawPath(path, s.color, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round))
                    }
                    coords.forEachIndexed { idx, pt ->
                        val isSel = selectedIndex == idx
                        if (isSel) {
                            drawCircle(s.color.copy(alpha = 0.22f), 9.dp.toPx(), pt)
                        }
                        drawCircle(surfaceColor, if (isSel) 5.dp.toPx() else 3.2.dp.toPx(), pt)
                        drawCircle(s.color, if (isSel) 3.6.dp.toPx() else 2.2.dp.toPx(), pt)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 46.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val step = max(1, (labels.size / 5f).roundToInt())
            labels.forEachIndexed { idx, lbl ->
                if (idx == 0 || idx == labels.lastIndex || idx % step == 0) {
                    Text(lbl, fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 5. INTERACTIVE VERTICAL BAR CHART (SINGLE OR DIVERGING)
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun InteractiveVerticalBarChart(
    points: List<ChartSeriesPoint>,
    defaultBarColor: Color,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    goalLineValue: Float? = null,
    valueFormatter: (Float) -> String = { it.roundToInt().toString() }
) {
    if (points.isEmpty()) return

    val progress = remember(points) { Animatable(0f) }
    LaunchedEffect(points) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow))
    }

    val maxVal = max(
        points.maxOf { abs(it.value) },
        goalLineValue ?: 0f
    ).let { if (it <= 0f) 1f else it * 1.15f }
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth().height(height)) {
            Column(
                modifier = Modifier.width(42.dp).fillMaxHeight().padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(valueFormatter(maxVal), fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text(valueFormatter(maxVal / 2f), fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text("0", fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(6.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val slotW = size.width / max(1, points.size).toFloat()
                            val idx = (offset.x / slotW).toInt().coerceIn(0, points.lastIndex)
                            onSelectIndex(if (selectedIndex == idx) null else idx)
                        }
                    }
            ) {
                val padTop = 10.dp.toPx()
                val padBottom = 6.dp.toPx()
                val chartH = max(1f, size.height - padTop - padBottom)
                val slotW = size.width / max(1, points.size).toFloat()
                val barW = min(28.dp.toPx(), slotW * 0.58f)

                for (g in 0..2) {
                    val y = padTop + chartH * (g / 2f)
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                }

                if (goalLineValue != null && goalLineValue > 0f) {
                    val gy = padTop + chartH * (1f - (goalLineValue / maxVal).coerceIn(0f, 1f))
                    drawLine(
                        color = BrandGreen.copy(alpha = 0.65f),
                        start = Offset(0f, gy),
                        end = Offset(size.width, gy),
                        strokeWidth = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
                    )
                }

                points.forEachIndexed { idx, pt ->
                    val frac = (abs(pt.value) / maxVal).coerceIn(0f, 1f) * progress.value
                    val barH = max(if (pt.value != 0f) 4.dp.toPx() else 0f, chartH * frac)
                    val x = slotW * idx + (slotW - barW) / 2f
                    val y = padTop + chartH - barH
                    val baseColor = pt.color ?: defaultBarColor
                    val isSelected = selectedIndex == idx
                    val alpha = when {
                        selectedIndex == null -> 0.92f
                        isSelected -> 1f
                        else -> 0.34f
                    }
                    if (isSelected) {
                        drawRoundRect(
                            color = baseColor.copy(alpha = 0.12f),
                            topLeft = Offset(slotW * idx + 2.dp.toPx(), padTop),
                            size = Size(slotW - 4.dp.toPx(), chartH),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }
                    if (barH > 0f) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(baseColor.copy(alpha = alpha), baseColor.copy(alpha = alpha * 0.65f)),
                                startY = y,
                                endY = padTop + chartH
                            ),
                            topLeft = Offset(x, y),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
            }
        }

        // X-axis labels
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 48.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            val step = if (points.size <= 8) 1 else max(1, (points.size / 6f).roundToInt())
            points.forEachIndexed { idx, pt ->
                val show = idx == 0 || idx == points.lastIndex || idx % step == 0
                Text(
                    text = if (show) pt.label else "",
                    fontSize = 9.5.sp,
                    fontWeight = if (selectedIndex == idx) FontWeight.Bold else FontWeight.Medium,
                    color = if (selectedIndex == idx) (pt.color ?: defaultBarColor) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 6. INTERACTIVE GROUPED BAR CHART (e.g. Income vs Expense, Win vs Loss)
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun InteractiveGroupedBarChart(
    entries: List<GroupedBarEntry>,
    seriesNames: List<String>,
    seriesColors: List<Color>,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 182.dp,
    valueFormatter: (Float) -> String = { it.roundToInt().toString() }
) {
    if (entries.isEmpty() || seriesNames.isEmpty()) return

    val progress = remember(entries) { Animatable(0f) }
    LaunchedEffect(entries) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(520, easing = FastOutSlowInEasing))
    }

    val maxVal = entries.flatMap { it.values }.maxOrNull().let { if (it == null || it <= 0f) 1f else it * 1.15f }
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Legend row
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            seriesNames.forEachIndexed { i, name ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(seriesColors.getOrElse(i) { AnalyticsChartPalette.colorAt(i) }))
                    Text(name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().height(height)) {
            Column(
                modifier = Modifier.width(42.dp).fillMaxHeight().padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(valueFormatter(maxVal), fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text(valueFormatter(maxVal / 2f), fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text("0", fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(6.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(entries) {
                        detectTapGestures { offset ->
                            val slotW = size.width / max(1, entries.size).toFloat()
                            val idx = (offset.x / slotW).toInt().coerceIn(0, entries.lastIndex)
                            onSelectIndex(if (selectedIndex == idx) null else idx)
                        }
                    }
            ) {
                val padTop = 10.dp.toPx()
                val padBottom = 6.dp.toPx()
                val chartH = max(1f, size.height - padTop - padBottom)
                val slotW = size.width / max(1, entries.size).toFloat()
                val seriesCount = max(1, seriesNames.size)
                val groupW = min(36.dp.toPx(), slotW * 0.72f)
                val gap = 3.dp.toPx()
                val barW = max(3.dp.toPx(), (groupW - gap * (seriesCount - 1)) / seriesCount)

                for (g in 0..2) {
                    val y = padTop + chartH * (g / 2f)
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                }

                entries.forEachIndexed { idx, entry ->
                    val isSel = selectedIndex == idx
                    val alpha = if (selectedIndex == null || isSel) 0.95f else 0.34f
                    if (isSel) {
                        drawRoundRect(
                            color = seriesColors.first().copy(alpha = 0.10f),
                            topLeft = Offset(slotW * idx + 2.dp.toPx(), padTop),
                            size = Size(slotW - 4.dp.toPx(), chartH),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }
                    val startX = slotW * idx + (slotW - groupW) / 2f
                    entry.values.forEachIndexed { sIdx, v ->
                        val frac = (max(0f, v) / maxVal).coerceIn(0f, 1f) * progress.value
                        val barH = if (v > 0f) max(3.dp.toPx(), chartH * frac) else 0f
                        val x = startX + sIdx * (barW + gap)
                        val y = padTop + chartH - barH
                        val col = seriesColors.getOrElse(sIdx) { AnalyticsChartPalette.colorAt(sIdx) }
                        if (barH > 0f) {
                            drawRoundRect(
                                color = col.copy(alpha = alpha),
                                topLeft = Offset(x, y),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 48.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            val step = if (entries.size <= 7) 1 else max(1, (entries.size / 6f).roundToInt())
            entries.forEachIndexed { idx, entry ->
                val show = idx == 0 || idx == entries.lastIndex || idx % step == 0
                Text(
                    text = if (show) entry.label else "",
                    fontSize = 9.5.sp,
                    fontWeight = if (selectedIndex == idx) FontWeight.Bold else FontWeight.Medium,
                    color = if (selectedIndex == idx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 7. INTERACTIVE HORIZONTAL BAR CHART (RANKINGS, STACKED PROGRESS, DIVERGING)
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun InteractiveHorizontalBarChart(
    items: List<HorizontalBarItem>,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val globalMax = items.maxOf { max(it.maxValueOverride ?: (abs(it.value) + it.secondaryValue), 1f) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEachIndexed { idx, item ->
            val isSel = selectedIndex == idx
            val denominator = max(1f, item.maxValueOverride ?: globalMax)
            val primaryFrac = (abs(item.value) / denominator).coerceIn(0f, 1f)
            val secondaryFrac = (item.secondaryValue / denominator).coerceIn(0f, 1f - primaryFrac)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSel) item.color.copy(alpha = 0.10f) else Color.Transparent)
                    .clickable { onSelectIndex(if (isSel) null else idx) }
                    .padding(horizontal = if (isSel) 8.dp else 2.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.label,
                            fontSize = 12.5.sp,
                            fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.subtitle.isNotBlank()) {
                            Text(
                                text = item.subtitle,
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = item.formattedValue,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = item.color
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (primaryFrac > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(primaryFrac)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(item.color.copy(alpha = 0.85f), item.color)
                                        )
                                    )
                            )
                        }
                        if (secondaryFrac > 0f && item.secondaryColor != null) {
                            Spacer(modifier = Modifier.width(2.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(secondaryFrac / max(0.01f, 1f - primaryFrac))
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(item.secondaryColor.copy(alpha = 0.45f))
                            )
                        }
                    }
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 8. INTERACTIVE DONUT CHART (POLAR HIT-TESTING + ANIMATED CENTER READOUT)
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun InteractiveDonutChart(
    slices: List<DonutSliceItem>,
    centerTitle: String,
    centerValue: String,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    chartSize: Dp = 172.dp
) {
    val nonZero = remember(slices) { slices.filter { it.value > 0f } }
    if (nonZero.isEmpty()) return

    val total = remember(nonZero) { nonZero.sumOf { it.value.toDouble() }.toFloat().coerceAtLeast(0.001f) }
    val sweepProgress = remember(nonZero) { Animatable(0f) }
    LaunchedEffect(nonZero) {
        sweepProgress.snapTo(0f)
        sweepProgress.animateTo(1f, animationSpec = tween(600, easing = FastOutSlowInEasing))
    }

    val safeSelected = selectedIndex?.takeIf { it in nonZero.indices }
    val activeSlice = safeSelected?.let { nonZero[it] }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(chartSize)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(nonZero) {
                        detectTapGestures { offset ->
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            val dist = hypot(dx, dy)
                            val radius = min(cx, cy)
                            if (dist < radius * 0.35f || dist > radius * 1.05f) {
                                onSelectIndex(null)
                                return@detectTapGestures
                            }
                            var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                            if (angle < 0f) angle += 360f
                            var cursor = 0f
                            var found: Int? = null
                            nonZero.forEachIndexed { idx, slice ->
                                val sweep = (slice.value / total) * 360f
                                if (angle >= cursor && angle <= cursor + sweep) {
                                    found = idx
                                }
                                cursor += sweep
                            }
                            onSelectIndex(if (safeSelected == found) null else found)
                        }
                    }
            ) {
                val baseStroke = 24.dp.toPx()
                val activeStroke = 30.dp.toPx()
                val pad = activeStroke / 2f + 4.dp.toPx()
                val diameter = min(size.width, size.height) - pad * 2f
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)

                var startAngle = -90f
                val gapAngle = if (nonZero.size > 1) 2.2f else 0f
                nonZero.forEachIndexed { idx, slice ->
                    val rawSweep = (slice.value / total) * 360f * sweepProgress.value
                    val sweep = max(0.5f, rawSweep - gapAngle)
                    val isSel = safeSelected == idx
                    val alpha = if (safeSelected == null || isSel) 1f else 0.32f
                    drawArc(
                        color = slice.color.copy(alpha = alpha),
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(
                            width = if (isSel) activeStroke else baseStroke,
                            cap = StrokeCap.Butt
                        )
                    )
                    startAngle += rawSweep
                }
            }

            // Center readout swaps dynamically to selected slice
            CompactChromeScope(maxFontScale = 1.20f) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    Text(
                        text = activeSlice?.label ?: centerTitle,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = activeSlice?.color ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    AutoFitText(
                        text = activeSlice?.formattedValue ?: centerValue,
                        maxFontSize = 18.sp,
                        minFontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (activeSlice != null) {
                        val pct = ((activeSlice.value / total) * 100f).roundToInt()
                        Text(
                            text = "$pct% share",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = activeSlice.color,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Interactive tappable legend list
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            nonZero.take(8).forEachIndexed { idx, slice ->
                val isSel = safeSelected == idx
                val pct = ((slice.value / total) * 100f).roundToInt()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSel) slice.color.copy(alpha = 0.12f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                        )
                        .clickable { onSelectIndex(if (isSel) null else idx) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(slice.color)
                    )
                    Text(
                        text = slice.label,
                        fontSize = 12.sp,
                        fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = slice.formattedValue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = slice.color.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "$pct%",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = slice.color,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 9. INTERACTIVE ACTIVITY HEATMAP (7 ROWS x N WEEKS)
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun InteractiveActivityHeatmap(
    cells: List<HeatmapDayCell>,
    baseColor: Color,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (cells.isEmpty()) return
    val maxCount = max(1, cells.maxOf { it.count })
    val weeks = cells.chunked(7)
    val emptyTile = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val outlineColor = MaterialTheme.colorScheme.onSurface

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            weeks.forEachIndexed { wIdx, weekCells ->
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    weekCells.forEachIndexed { dIdx, cell ->
                        val flatIdx = wIdx * 7 + dIdx
                        val isSel = selectedIndex == flatIdx
                        val intensity = when {
                            cell.count <= 0 -> 0f
                            cell.count >= maxCount -> 1f
                            else -> 0.25f + 0.75f * (cell.count.toFloat() / maxCount.toFloat())
                        }
                        val fill = if (intensity == 0f) emptyTile else baseColor.copy(alpha = intensity)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(5.dp))
                                .background(fill)
                                .then(
                                    if (isSel) Modifier.border(1.8.dp, outlineColor, RoundedCornerShape(5.dp))
                                    else Modifier
                                )
                                .clickable { onSelectIndex(if (isSel) null else flatIdx) }
                        )
                    }
                }
            }
        }

        // Intensity legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${cells.first().displayLabel} – ${cells.last().displayLabel}",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Less", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(0f, 0.28f, 0.55f, 0.78f, 1f).forEach { alpha ->
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (alpha == 0f) emptyTile else baseColor.copy(alpha = alpha))
                    )
                }
                Text("More", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 10. INTERACTIVE RADIAL GAUGE ROW, LIFE BALANCE RADAR & QUADRANT SCATTER
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun InteractiveRadialGaugeRow(
    gauges: List<RadialGaugeItem>,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        gauges.forEachIndexed { idx, g ->
            val isSel = selectedIndex == idx
            Surface(
                onClick = { onSelectIndex(if (isSel) null else idx) },
                shape = RoundedCornerShape(16.dp),
                color = if (isSel) g.color.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                border = BorderStroke(if (isSel) 1.4.dp else 0.8.dp, if (isSel) g.color else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(62.dp)) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 6.5.dp.toPx()
                            val pad = stroke / 2f
                            val sz = Size(size.width - stroke, size.height - stroke)
                            drawArc(trackColor, -90f, 360f, false, Offset(pad, pad), sz, style = Stroke(stroke, cap = StrokeCap.Round))
                            drawArc(g.color, -90f, 360f * g.progress.coerceIn(0f, 1f), false, Offset(pad, pad), sz, style = Stroke(stroke, cap = StrokeCap.Round))
                        }
                        Text(
                            text = g.centerText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = g.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = g.subtitle,
                        fontSize = 9.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun InteractiveLifeRadarChart(
    axes: List<RadarAxisItem>,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 216.dp
) {
    if (axes.size < 3) return
    val primary = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(sizeDp)) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(axes) {
                        detectTapGestures { offset ->
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val r = min(cx, cy) * 0.78f
                            var closestIdx: Int? = null
                            var bestDist = Float.MAX_VALUE
                            axes.forEachIndexed { idx, axis ->
                                val angle = -PI / 2.0 + (2.0 * PI * idx / axes.size)
                                val vx = cx + (r * (axis.score / 100f).coerceIn(0.18f, 1f) * cos(angle)).toFloat()
                                val vy = cy + (r * (axis.score / 100f).coerceIn(0.18f, 1f) * sin(angle)).toFloat()
                                val d = hypot(offset.x - vx, offset.y - vy)
                                if (d < bestDist && d < 52.dp.toPx()) {
                                    bestDist = d
                                    closestIdx = idx
                                }
                            }
                            onSelectIndex(if (selectedIndex == closestIdx) null else closestIdx)
                        }
                    }
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = min(cx, cy) * 0.78f
                val n = axes.size

                // Concentric web rings
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { scale ->
                    val ringPath = Path()
                    for (i in 0 until n) {
                        val angle = -PI / 2.0 + (2.0 * PI * i / n)
                        val x = cx + (r * scale * cos(angle)).toFloat()
                        val y = cy + (r * scale * sin(angle)).toFloat()
                        if (i == 0) ringPath.moveTo(x, y) else ringPath.lineTo(x, y)
                    }
                    ringPath.close()
                    drawPath(ringPath, gridColor, style = Stroke(1.dp.toPx()))
                }

                // Spokes
                for (i in 0 until n) {
                    val angle = -PI / 2.0 + (2.0 * PI * i / n)
                    drawLine(
                        color = gridColor,
                        start = Offset(cx, cy),
                        end = Offset(cx + (r * cos(angle)).toFloat(), cy + (r * sin(angle)).toFloat()),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Data polygon
                val poly = Path()
                val vertices = axes.mapIndexed { i, axis ->
                    val angle = -PI / 2.0 + (2.0 * PI * i / n)
                    val frac = (axis.score / 100f).coerceIn(0.12f, 1f)
                    Offset(cx + (r * frac * cos(angle)).toFloat(), cy + (r * frac * sin(angle)).toFloat())
                }
                vertices.forEachIndexed { idx, pt ->
                    if (idx == 0) poly.moveTo(pt.x, pt.y) else poly.lineTo(pt.x, pt.y)
                }
                poly.close()
                drawPath(poly, primary.copy(alpha = 0.22f))
                drawPath(poly, primary, style = Stroke(2.4.dp.toPx(), join = StrokeJoin.Round))

                // Vertex dots
                vertices.forEachIndexed { idx, pt ->
                    val isSel = selectedIndex == idx
                    val col = axes[idx].color
                    if (isSel) {
                        drawCircle(col.copy(alpha = 0.25f), 11.dp.toPx(), pt)
                    }
                    drawCircle(surfaceColor, if (isSel) 5.5.dp.toPx() else 4.dp.toPx(), pt)
                    drawCircle(col, if (isSel) 4.2.dp.toPx() else 2.8.dp.toPx(), pt)
                }
            }
        }

        // Axis score chips (tappable)
        val rows = axes.chunked(3)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { rIdx, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEachIndexed { cIdx, axis ->
                        val flatIdx = rIdx * 3 + cIdx
                        val isSel = selectedIndex == flatIdx
                        Surface(
                            onClick = { onSelectIndex(if (isSel) null else flatIdx) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) axis.color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, if (isSel) axis.color else Color.Transparent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(axis.color))
                                Text(
                                    text = axis.label,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${axis.score.roundToInt()}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = axis.color
                                )
                            }
                        }
                    }
                    repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
fun InteractiveQuadrantScatterChart(
    points: List<QuadrantPoint>,
    xAxisLabel: String,
    yAxisLabel: String,
    quadrantLabels: List<String>, // [TopLeft, TopRight, BottomLeft, BottomRight]
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 192.dp
) {
    if (points.isEmpty()) return
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
        ) {
            // Quadrant corner labels
            if (quadrantLabels.size == 4) {
                Text(quadrantLabels[0], fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f), modifier = Modifier.align(Alignment.TopStart).padding(8.dp))
                Text(quadrantLabels[1], fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f), modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
                Text(quadrantLabels[2], fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f), modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
                Text(quadrantLabels[3], fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f), modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp))
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val pad = 20.dp.toPx()
                            val w = max(1f, size.width - pad * 2f)
                            val h = max(1f, size.height - pad * 2f)
                            var found: Int? = null
                            var best = Float.MAX_VALUE
                            points.forEachIndexed { idx, pt ->
                                val px = pad + pt.xFraction.coerceIn(0f, 1f) * w
                                val py = pad + (1f - pt.yFraction.coerceIn(0f, 1f)) * h
                                val d = hypot(offset.x - px, offset.y - py)
                                if (d < best && d < 32.dp.toPx()) {
                                    best = d
                                    found = idx
                                }
                            }
                            onSelectIndex(if (selectedIndex == found) null else found)
                        }
                    }
            ) {
                val pad = 20.dp.toPx()
                val w = max(1f, size.width - pad * 2f)
                val h = max(1f, size.height - pad * 2f)
                val midX = pad + w / 2f
                val midY = pad + h / 2f
                drawLine(gridColor, Offset(midX, pad), Offset(midX, size.height - pad), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                drawLine(gridColor, Offset(pad, midY), Offset(size.width - pad, midY), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))

                points.forEachIndexed { idx, pt ->
                    val px = pad + pt.xFraction.coerceIn(0f, 1f) * w
                    val py = pad + (1f - pt.yFraction.coerceIn(0f, 1f)) * h
                    val isSel = selectedIndex == idx
                    if (isSel) {
                        drawCircle(pt.color.copy(alpha = 0.25f), 14.dp.toPx(), Offset(px, py))
                    }
                    drawCircle(surfaceColor, if (isSel) 8.dp.toPx() else 6.5.dp.toPx(), Offset(px, py))
                    drawCircle(pt.color.copy(alpha = if (selectedIndex == null || isSel) 1f else 0.4f), if (isSel) 6.5.dp.toPx() else 5.dp.toPx(), Offset(px, py))
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("↑ $yAxisLabel", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$xAxisLabel →", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
