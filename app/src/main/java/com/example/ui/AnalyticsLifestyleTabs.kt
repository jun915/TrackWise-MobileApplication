package com.example.ui

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import com.example.data.*
import com.example.ui.theme.*
import com.example.utils.TrackWiseUtils
import java.util.Calendar
import kotlin.math.max
import kotlin.math.roundToInt

// ═════════════════════════════════════════════════════════════════════════════
// 8. FOCUS & DEEP WORK ANALYTICS TAB
// ═════════════════════════════════════════════════════════════════════════════

fun LazyListScope.focusAnalyticsItems(
    range: AnalyticsTimeRange,
    telemetry: TrackWiseViewModel.AnalyticsTelemetry
) {
    val sessionsCur = telemetry.focusSessions.filter { AnalyticsHelpers.isInRange(it.date, range) }
    val sessionsPrev = telemetry.focusSessions.filter { AnalyticsHelpers.isInPreviousRange(it.date, range) }

    // 1. Top KPI Strip
    item(key = "focus_kpis") {
        val minsCur = if (range == AnalyticsTimeRange.ALL) max(telemetry.focusMinutesTotal, sessionsCur.sumOf { it.minutes })
        else sessionsCur.sumOf { it.minutes }
        val minsPrev = sessionsPrev.sumOf { it.minutes }
        val countCur = if (range == AnalyticsTimeRange.ALL) max(telemetry.focusSessionsTotal, sessionsCur.size)
        else sessionsCur.size
        val countPrev = sessionsPrev.size
        val avgLen = if (countCur == 0) 0 else (minsCur.toDouble() / countCur).roundToInt()
        val activeDays = sessionsCur.map { it.date }.distinct().size
        val (minDelta, minPos) = AnalyticsHelpers.formatDelta(minsCur.toDouble(), minsPrev.toDouble())
        val (cntDelta, cntPos) = AnalyticsHelpers.formatDelta(countCur.toDouble(), countPrev.toDouble())

        AnalyticsKpiGrid(
            items = listOf(
                AnalyticsKpiItem("Focus Time", AnalyticsHelpers.formatMinutes(minsCur), minDelta ?: range.shortLabel, minPos, BrandViolet, AppSectionIcons.Focus),
                AnalyticsKpiItem("Sessions", "$countCur", cntDelta ?: "Completed", cntPos, BrandCyan, Icons.Rounded.Timer),
                AnalyticsKpiItem("Avg Session", AnalyticsHelpers.formatMinutes(avgLen), if (avgLen >= 25) "Deep work" else "Pomodoro", if (avgLen >= 25) true else null, BrandGreen, Icons.Rounded.AvTimer),
                AnalyticsKpiItem("Focus Days", "$activeDays", "Distinct days", null, BrandOrange, AppSectionIcons.Calendar)
            )
        )
    }

    // 2. Daily Deep-Work Minutes Bar Chart
    item(key = "focus_daily_bars") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val dailyMap = remember(sessionsCur) {
            sessionsCur.groupBy { it.date }.mapValues { it.value.sumOf { s -> s.minutes }.toFloat() }
        }
        val points = remember(dailyMap, range) {
            AnalyticsHelpers.aggregateDailyMapToBuckets(dailyMap, range).map { pt ->
                pt.copy(detail = "${AnalyticsHelpers.formatMinutes(pt.value.roundToInt())} focused")
            }
        }
        val peak = points.maxByOrNull { it.value }

        AnalyticsChartCard(
            title = "Deep-Work Minutes",
            subtitle = "Focus time logged across ${range.fullLabel}",
            icon = AppSectionIcons.Focus,
            accent = BrandViolet,
            selectedCallout = selectedIdx?.let { points.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (peak != null && peak.value > 0f) {
                "Your strongest focus stretch was ${peak.fullLabel} with ${AnalyticsHelpers.formatMinutes(peak.value.roundToInt())} of deep work."
            } else if (telemetry.focusSessionsTotal > 0) {
                "You have ${telemetry.focusSessionsTotal} lifetime session(s) (${AnalyticsHelpers.formatMinutes(telemetry.focusMinutesTotal)}). Future sessions will automatically plot day-by-day here."
            } else "Complete a Focus timer session to start plotting your daily deep-work trend."
        ) {
            if (points.all { it.value <= 0f }) {
                AnalyticsEmptyChartState(AppSectionIcons.Focus, BrandViolet, "No dated focus logs in range", "Finish a session in Focus / Timer to populate your daily deep-work bars.")
            } else {
                InteractiveVerticalBarChart(
                    points = points,
                    defaultBarColor = BrandViolet,
                    selectedIndex = selectedIdx,
                    onSelectIndex = { selectedIdx = it },
                    valueFormatter = { "${it.roundToInt()}m" }
                )
            }
        }
    }

    // 3. Cumulative Focus Hours Area Curve
    item(key = "focus_cumulative") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val dailyMap = remember(sessionsCur) {
            sessionsCur.groupBy { it.date }.mapValues { it.value.sumOf { s -> s.minutes }.toFloat() }
        }
        val cumPoints = remember(dailyMap, range) {
            var running = 0f
            AnalyticsHelpers.aggregateDailyMapToBuckets(dailyMap, range).map { pt ->
                running += pt.value
                pt.copy(
                    value = running / 60f,
                    detail = "${AnalyticsHelpers.formatMinutes(running.roundToInt())} cumulative"
                )
            }
        }
        val totalHrs = cumPoints.lastOrNull()?.value ?: 0f

        AnalyticsChartCard(
            title = "Cumulative Focus Growth",
            subtitle = "Running total of deep-work hours over ${range.fullLabel}",
            icon = Icons.Rounded.TrendingUp,
            accent = BrandCyan,
            selectedCallout = selectedIdx?.let { cumPoints.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (totalHrs > 0f) {
                "You accumulated ${AnalyticsHelpers.formatMinutes((totalHrs * 60f).roundToInt())} of uninterrupted focus in this window."
            } else "Each finished focus timer compounds your cumulative deep-work curve."
        ) {
            if (totalHrs <= 0f) {
                AnalyticsEmptyChartState(Icons.Rounded.TrendingUp, BrandCyan, "No focus hours accumulated yet", "Run a Pomodoro or custom timer in Focus to watch your curve rise.")
            } else {
                InteractiveAreaLineChart(
                    points = cumPoints,
                    lineColor = BrandCyan,
                    selectedIndex = selectedIdx,
                    onSelectIndex = { selectedIdx = it },
                    valueFormatter = { String.format(java.util.Locale.US, "%.1fh", it) }
                )
            }
        }
    }

    // 4. Session Length Distribution Donut + Weekly Rhythm
    item(key = "focus_session_mix") {
        var selectedSlice by remember { mutableStateOf<Int?>(null) }
        val shortCnt = sessionsCur.count { it.minutes < 20 }
        val stdCnt = sessionsCur.count { it.minutes in 20..45 }
        val deepCnt = sessionsCur.count { it.minutes > 45 }
        val slices = listOf(
            DonutSliceItem("Sprint (<20m)", shortCnt.toFloat(), "$shortCnt sessions", BrandAmber),
            DonutSliceItem("Standard (20–45m)", stdCnt.toFloat(), "$stdCnt sessions", BrandViolet),
            DonutSliceItem("Deep Work (45m+)", deepCnt.toFloat(), "$deepCnt sessions", BrandGreen)
        ).filter { it.value > 0f }

        AnalyticsChartCard(
            title = "Session Length Distribution",
            subtitle = "Balance between quick sprints and deep-work blocks",
            icon = Icons.Rounded.DonutLarge,
            accent = BrandGreen,
            selectedCallout = selectedSlice?.let { slices.getOrNull(it)?.let { s -> "${s.label}: ${s.formattedValue}" } },
            onClearCallout = { selectedSlice = null },
            insightText = if (slices.isNotEmpty()) {
                val top = slices.maxByOrNull { it.value }
                "Most sessions fall in ${top?.label ?: "Standard"} (${top?.formattedValue})."
            } else "Complete focus blocks of varying lengths to see your session depth mix."
        ) {
            if (slices.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.DonutLarge, BrandGreen, "No session breakdown yet", "Complete timers to categorize your sprints vs deep-work sessions.")
            } else {
                InteractiveDonutChart(slices = slices, centerTitle = "Sessions", centerValue = "${sessionsCur.size}", selectedIndex = selectedSlice, onSelectIndex = { selectedSlice = it })
            }
        }
    }

    item(key = "focus_weekday_rhythm") {
        var selectedDay by remember { mutableStateOf<Int?>(null) }
        val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val dayPoints = remember(sessionsCur) {
            val mins = FloatArray(7)
            sessionsCur.forEach { s ->
                val ms = AnalyticsHelpers.parseDateMillis(s.date) ?: return@forEach
                val dow = Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.DAY_OF_WEEK)
                val idx = when (dow) {
                    Calendar.MONDAY -> 0; Calendar.TUESDAY -> 1; Calendar.WEDNESDAY -> 2
                    Calendar.THURSDAY -> 3; Calendar.FRIDAY -> 4; Calendar.SATURDAY -> 5; else -> 6
                }
                mins[idx] += s.minutes.toFloat()
            }
            labels.mapIndexed { i, lbl ->
                ChartSeriesPoint(lbl, mins[i], lbl, "${AnalyticsHelpers.formatMinutes(mins[i].roundToInt())} focused", BrandViolet)
            }
        }
        val bestDay = dayPoints.maxByOrNull { it.value }

        AnalyticsChartCard(
            title = "Weekly Focus Rhythm",
            subtitle = "Which weekdays you concentrate best",
            icon = Icons.Rounded.CalendarViewWeek,
            accent = BrandOrange,
            selectedCallout = selectedDay?.let { dayPoints.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.detail}" } },
            onClearCallout = { selectedDay = null },
            insightText = if (bestDay != null && bestDay.value > 0f) {
                "${bestDay.fullLabel} is your highest-focus weekday (${bestDay.detail})."
            } else "Complete focus sessions across the week to uncover your peak concentration days."
        ) {
            if (dayPoints.all { it.value <= 0f }) {
                AnalyticsEmptyChartState(Icons.Rounded.CalendarViewWeek, BrandOrange, "No weekday pattern yet", "Log focus sessions across different days to map your weekly rhythm.")
            } else {
                InteractiveVerticalBarChart(points = dayPoints, defaultBarColor = BrandOrange, selectedIndex = selectedDay, onSelectIndex = { selectedDay = it }, valueFormatter = { "${it.roundToInt()}m" })
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 9. NOTES & NOTEBOOKS ANALYTICS TAB
// ═════════════════════════════════════════════════════════════════════════════

fun LazyListScope.notesAnalyticsItems(
    range: AnalyticsTimeRange,
    notes: List<NoteEntity>,
    notebooks: List<NotebookEntity>
) {
    val notesCur = notes.filter { AnalyticsHelpers.isInRange(it.updatedAt.ifBlank { it.createdAt }, range) }
    val notesPrev = notes.filter { AnalyticsHelpers.isInPreviousRange(it.updatedAt.ifBlank { it.createdAt }, range) }

    // 1. KPI Strip
    item(key = "notes_kpis") {
        val (nDelta, nPos) = AnalyticsHelpers.formatDelta(notesCur.size.toDouble(), notesPrev.size.toDouble())
        val pinnedCount = notes.count { it.isPinned }
        val reminderCount = notes.count { !it.reminderDate.isNullOrBlank() }

        AnalyticsKpiGrid(
            items = listOf(
                AnalyticsKpiItem("Total Notes", "${notes.size}", "${notesCur.size} in ${range.shortLabel}", nPos, BrandAmber, AppSectionIcons.Notes),
                AnalyticsKpiItem("Activity", "${notesCur.size}", nDelta ?: "Created/edited", nPos, BrandViolet, Icons.Rounded.EditNote),
                AnalyticsKpiItem("Notebooks", "${notebooks.size}", "$pinnedCount pinned", null, BrandCyan, Icons.Rounded.Book),
                AnalyticsKpiItem("Reminders", "$reminderCount", "Scheduled notes", null, BrandGreen, Icons.Rounded.NotificationsActive)
            )
        )
    }

    // 2. Writing Activity Trend Bar Chart
    item(key = "notes_activity_bars") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val dailyMap = remember(notesCur) {
            notesCur.mapNotNull { n ->
                AnalyticsHelpers.parseDateMillis(n.updatedAt.ifBlank { n.createdAt })?.let { AnalyticsHelpers.toDateKey(it) }
            }.groupingBy { it }.eachCount().mapValues { it.value.toFloat() }
        }
        val points = remember(dailyMap, range) {
            AnalyticsHelpers.aggregateDailyMapToBuckets(dailyMap, range).map { it.copy(detail = "${it.value.roundToInt()} note(s) updated") }
        }
        val peak = points.maxByOrNull { it.value }

        AnalyticsChartCard(
            title = "Writing & Capture Activity",
            subtitle = "Notes created or updated across ${range.fullLabel}",
            icon = AppSectionIcons.Notes,
            accent = BrandAmber,
            selectedCallout = selectedIdx?.let { points.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (peak != null && peak.value > 0f) {
                "Most active writing stretch was ${peak.fullLabel} with ${peak.value.roundToInt()} note(s) captured or updated."
            } else "Create or edit notes to track your knowledge capture cadence."
        ) {
            if (points.all { it.value <= 0f }) {
                AnalyticsEmptyChartState(AppSectionIcons.Notes, BrandAmber, "No writing activity in range", "Write a note or widen your time range to see capture trends.")
            } else {
                InteractiveVerticalBarChart(points = points, defaultBarColor = BrandAmber, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }

    // 3. Notes per Notebook Donut Chart
    item(key = "notes_per_notebook") {
        var selectedSlice by remember { mutableStateOf<Int?>(null) }
        val nbById = remember(notebooks) { notebooks.associateBy { it.id } }
        val slices = remember(notes, nbById) {
            notes.groupBy { it.notebookId }
                .entries.sortedByDescending { it.value.size }
                .take(8)
                .mapIndexed { idx, (nbId, list) ->
                    val nb = nbById[nbId]
                    val col = nb?.coverColor?.let { hex ->
                        try { Color(android.graphics.Color.parseColor(hex)) } catch (_: Exception) { null }
                    } ?: AnalyticsChartPalette.colorAt(idx)
                    DonutSliceItem(nb?.title ?: "General", list.size.toFloat(), "${list.size} notes", col)
                }
        }

        AnalyticsChartCard(
            title = "Notes per Notebook",
            subtitle = "Distribution across your notebooks",
            icon = Icons.Rounded.Book,
            accent = BrandViolet,
            selectedCallout = selectedSlice?.let { slices.getOrNull(it)?.let { s -> "${s.label}: ${s.formattedValue}" } },
            onClearCallout = { selectedSlice = null },
            insightText = if (slices.isNotEmpty()) {
                "${slices.first().label} holds the largest collection with ${slices.first().formattedValue}."
            } else "Create notebooks to group ideas, meeting notes, and journals."
        ) {
            if (slices.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.Book, BrandViolet, "No notes yet", "Add notes in the Notes section to see notebook distribution.")
            } else {
                InteractiveDonutChart(slices = slices, centerTitle = "Notes", centerValue = "${notes.size}", selectedIndex = selectedSlice, onSelectIndex = { selectedSlice = it })
            }
        }
    }

    // 4. Note Content Mix & Word Depth Bars
    item(key = "notes_content_mix") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val total = max(1, notes.size)
        val checklistNotes = notes.count { it.content.contains("- [ ]") || it.content.contains("- [x]") }
        val markdownNotes = notes.count { it.content.contains("# ") || it.content.contains("**") || it.content.contains("- ") }
        val reminderNotes = notes.count { !it.reminderDate.isNullOrBlank() }
        val pinnedNotes = notes.count { it.isPinned }
        val items = listOf(
            HorizontalBarItem("Rich Formatting / Lists", markdownNotes.toFloat(), "$markdownNotes", BrandViolet, "${((markdownNotes * 100f) / total).roundToInt()}% of notes", maxValueOverride = total.toFloat()),
            HorizontalBarItem("Checklists", checklistNotes.toFloat(), "$checklistNotes", BrandGreen, "${((checklistNotes * 100f) / total).roundToInt()}% of notes", maxValueOverride = total.toFloat()),
            HorizontalBarItem("Pinned Highlights", pinnedNotes.toFloat(), "$pinnedNotes", BrandAmber, "${((pinnedNotes * 100f) / total).roundToInt()}% of notes", maxValueOverride = total.toFloat()),
            HorizontalBarItem("With Reminders", reminderNotes.toFloat(), "$reminderNotes", BrandCyan, "${((reminderNotes * 100f) / total).roundToInt()}% of notes", maxValueOverride = total.toFloat())
        )

        AnalyticsChartCard(
            title = "Note Feature Usage",
            subtitle = "How you structure and organize your notes",
            icon = Icons.Rounded.Checklist,
            accent = BrandCyan,
            selectedCallout = selectedIdx?.let { items.getOrNull(it)?.let { i -> "${i.label}: ${i.formattedValue} (${i.subtitle})" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (notes.isNotEmpty()) {
                val totalWords = notes.sumOf { it.content.trim().split(Regex("\\s+")).count { w -> w.isNotBlank() } }
                "Your library contains ~$totalWords words across ${notes.size} note(s), averaging ${totalWords / total} words per note."
            } else "Use checklists, pins, and reminders in Notes to turn thoughts into actions."
        ) {
            if (notes.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.Checklist, BrandCyan, "No notes to analyze", "Add a note to inspect structure and word volume.")
            } else {
                InteractiveHorizontalBarChart(items = items, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 10. OCCASIONS & COUNTDOWNS ANALYTICS TAB
// ═════════════════════════════════════════════════════════════════════════════

fun LazyListScope.occasionsAnalyticsItems(
    birthdays: List<BirthdayEntity>
) {
    val withDays = birthdays.mapNotNull { b -> AnalyticsHelpers.daysUntilNextOccasion(b.date)?.let { b to it } }
    val upcoming30 = withDays.count { it.second <= 30 }
    val nextUp = withDays.minByOrNull { it.second }

    // 1. KPI Strip
    item(key = "occasions_kpis") {
        val reminded = birthdays.count { it.remindMe }
        val repeating = birthdays.count { !it.repeatPattern.isNullOrBlank() && !it.repeatPattern.equals("none", true) }
        AnalyticsKpiGrid(
            items = listOf(
                AnalyticsKpiItem("Upcoming 30D", "$upcoming30", nextUp?.let { "${it.first.name} in ${it.second}d" } ?: "None soon", if (upcoming30 > 0) true else null, BrandPink, AppSectionIcons.Countdown),
                AnalyticsKpiItem("Total Saved", "${birthdays.size}", "${birthdays.map { it.category }.distinct().size} categories", null, BrandViolet, Icons.Rounded.Celebration),
                AnalyticsKpiItem("Alerts Active", "$reminded", "${if (birthdays.isEmpty()) 0 else (reminded * 100) / birthdays.size}% covered", if (reminded == birthdays.size && birthdays.isNotEmpty()) true else null, BrandGreen, Icons.Rounded.NotificationsActive),
                AnalyticsKpiItem("Repeating", "$repeating", "Auto-rolling", null, BrandCyan, Icons.Rounded.Repeat)
            )
        )
    }

    // 2. 12-Month Occasions Timeline Bar Chart
    item(key = "occasions_monthly_bars") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val currentMonth = remember { Calendar.getInstance().get(Calendar.MONTH) + 1 }
        val shortMonths = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val points = remember(birthdays, currentMonth) {
            val counts = IntArray(12)
            birthdays.forEach { b ->
                val m = AnalyticsHelpers.extractMonthNumber(b.date) ?: return@forEach
                counts[m - 1]++
            }
            shortMonths.mapIndexed { i, lbl ->
                val isCur = (i + 1) == currentMonth
                ChartSeriesPoint(
                    label = lbl,
                    value = counts[i].toFloat(),
                    fullLabel = lbl + if (isCur) " (This Month)" else "",
                    detail = "${counts[i]} occasion${if (counts[i] == 1) "" else "s"}",
                    color = if (isCur) BrandPink else BrandViolet
                )
            }
        }
        val busiest = points.maxByOrNull { it.value }

        AnalyticsChartCard(
            title = "12-Month Occasions Calendar",
            subtitle = "Annual distribution with the current month highlighted",
            icon = AppSectionIcons.Calendar,
            accent = BrandPink,
            selectedCallout = selectedIdx?.let { points.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (busiest != null && busiest.value > 0f) {
                "${busiest.label} is your busiest celebration month with ${busiest.value.roundToInt()} saved occasion(s)."
            } else "Save birthdays, anniversaries, and milestones to map your celebration year."
        ) {
            if (birthdays.isEmpty()) {
                AnalyticsEmptyChartState(AppSectionIcons.Countdown, BrandPink, "No occasions saved", "Add birthdays or countdowns to visualize your 12-month timeline.")
            } else {
                InteractiveVerticalBarChart(points = points, defaultBarColor = BrandViolet, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }

    // 3. Category Distribution Donut + Proximity Funnel
    item(key = "occasions_category_donut") {
        var selectedSlice by remember { mutableStateOf<Int?>(null) }
        val slices = remember(birthdays) {
            birthdays.groupBy { it.category.ifBlank { "Others" } }
                .entries.sortedByDescending { it.value.size }
                .mapIndexed { idx, (cat, list) ->
                    DonutSliceItem(cat, list.size.toFloat(), "${list.size} events", AnalyticsChartPalette.colorAt(idx + 4))
                }
        }

        AnalyticsChartCard(
            title = "Occasion Categories",
            subtitle = "Mix of birthdays, anniversaries, and custom milestones",
            icon = Icons.Rounded.Celebration,
            accent = BrandViolet,
            selectedCallout = selectedSlice?.let { slices.getOrNull(it)?.let { s -> "${s.label}: ${s.formattedValue}" } },
            onClearCallout = { selectedSlice = null },
            insightText = if (slices.isNotEmpty()) {
                "${slices.first().label} accounts for ${((slices.first().value / max(1, birthdays.size)) * 100f).roundToInt()}% of your saved countdowns."
            } else "Categorize countdowns to organize personal vs family events."
        ) {
            if (slices.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.Celebration, BrandViolet, "No categories yet", "Add occasions to see your event breakdown.")
            } else {
                InteractiveDonutChart(slices = slices, centerTitle = "Events", centerValue = "${birthdays.size}", selectedIndex = selectedSlice, onSelectIndex = { selectedSlice = it })
            }
        }
    }

    item(key = "occasions_proximity_readiness") {
        var selectedBar by remember { mutableStateOf<Int?>(null) }
        val w1 = withDays.count { it.second <= 7 }
        val w2 = withDays.count { it.second in 8..30 }
        val w3 = withDays.count { it.second in 31..90 }
        val w4 = withDays.count { it.second > 90 }
        val items = listOf(
            HorizontalBarItem("Next 7 Days", w1.toFloat(), "$w1", BrandRose, "Immediate prep"),
            HorizontalBarItem("8–30 Days", w2.toFloat(), "$w2", BrandOrange, "Coming up soon"),
            HorizontalBarItem("1–3 Months", w3.toFloat(), "$w3", BrandCyan, "Plan ahead"),
            HorizontalBarItem("3+ Months Away", w4.toFloat(), "$w4", BrandViolet, "Later this year")
        )
        var selectedGauge by remember { mutableStateOf<Int?>(null) }
        val total = max(1, birthdays.size)
        val gauges = listOf(
            RadialGaugeItem("Alerts", birthdays.count { it.remindMe }.toFloat() / total, "${(birthdays.count { it.remindMe } * 100) / total}%", "Reminded", BrandGreen),
            RadialGaugeItem("Gift Ideas", birthdays.count { !it.giftIdea.isNullOrBlank() }.toFloat() / total, "${(birthdays.count { !it.giftIdea.isNullOrBlank() } * 100) / total}%", "Planned", BrandPink),
            RadialGaugeItem("Pinned", birthdays.count { it.isPinned }.toFloat() / total, "${(birthdays.count { it.isPinned } * 100) / total}%", "Featured", BrandAmber)
        )

        AnalyticsChartCard(
            title = "Countdown Proximity & Readiness",
            subtitle = "Upcoming horizon plus alert and gift-idea preparedness",
            icon = Icons.Rounded.HourglassTop,
            accent = BrandOrange,
            selectedCallout = selectedBar?.let { items.getOrNull(it)?.let { i -> "${i.label}: ${i.formattedValue} occasion(s)" } }
                ?: selectedGauge?.let { gauges.getOrNull(it)?.let { g -> "${g.label}: ${g.centerText} (${g.subtitle})" } },
            onClearCallout = { selectedBar = null; selectedGauge = null },
            insightText = if (nextUp != null) {
                "Next celebration is ${nextUp.first.name} in ${nextUp.second} day${if (nextUp.second == 1) "" else "s"}${if (!nextUp.first.giftIdea.isNullOrBlank()) " — gift idea ready!" else " — consider adding a gift note."}"
            } else "Add upcoming dates to stay prepared ahead of every milestone."
        ) {
            if (birthdays.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.HourglassTop, BrandOrange, "No countdowns yet", "Add occasions to track countdown windows and readiness.")
            } else {
                InteractiveHorizontalBarChart(items = items, selectedIndex = selectedBar, onSelectIndex = { selectedBar = it; selectedGauge = null })
                InteractiveRadialGaugeRow(gauges = gauges, selectedIndex = selectedGauge, onSelectIndex = { selectedGauge = it; selectedBar = null })
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 11. WISHLIST ANALYTICS TAB
// ═════════════════════════════════════════════════════════════════════════════

fun LazyListScope.wishlistAnalyticsItems(
    wishlist: List<WishItemEntity>
) {
    val purchased = wishlist.filter { it.purchased }
    val pending = wishlist.filter { !it.purchased }
    val totalVal = wishlist.sumOf { it.price }
    val purchasedVal = purchased.sumOf { it.price }
    val pendingVal = pending.sumOf { it.price }

    // 1. KPI Strip
    item(key = "wishlist_kpis") {
        val pct = if (wishlist.isEmpty()) 0 else ((purchased.size.toDouble() / wishlist.size) * 100.0).roundToInt()
        val highPending = pending.count { it.priority.equals("high", true) }
        AnalyticsKpiGrid(
            items = listOf(
                AnalyticsKpiItem("Fulfilled", "$pct%", "${purchased.size}/${wishlist.size} items", if (pct >= 50) true else null, BrandGreen, AppSectionIcons.Wishlist),
                AnalyticsKpiItem("Pending Value", AnalyticsHelpers.formatMoney(pendingVal), "${pending.size} waiting", null, BrandOrange, Icons.Rounded.ShoppingBag),
                AnalyticsKpiItem("Purchased", AnalyticsHelpers.formatMoney(purchasedVal), "Budget realized", if (purchasedVal > 0) true else null, BrandCyan, Icons.Rounded.CheckCircle),
                AnalyticsKpiItem("High Priority", "$highPending", "Top pending wishes", null, BrandRose, Icons.Rounded.PriorityHigh)
            )
        )
    }

    // 2. Purchased vs Pending Donut (Toggle: Value vs Count)
    item(key = "wishlist_status_donut") {
        var mode by remember { mutableStateOf(0) } // 0 = Value, 1 = Items
        var selectedSlice by remember { mutableStateOf<Int?>(null) }
        val slices = if (mode == 0) {
            listOf(
                DonutSliceItem("Purchased", purchasedVal.toFloat(), AnalyticsHelpers.formatMoney(purchasedVal), BrandGreen),
                DonutSliceItem("Pending", pendingVal.toFloat(), AnalyticsHelpers.formatMoney(pendingVal), BrandOrange)
            ).filter { it.value > 0f }
        } else {
            listOf(
                DonutSliceItem("Purchased", purchased.size.toFloat(), "${purchased.size} items", BrandGreen),
                DonutSliceItem("Pending", pending.size.toFloat(), "${pending.size} items", BrandOrange)
            ).filter { it.value > 0f }
        }

        AnalyticsChartCard(
            title = "Wishlist Fulfillment Split",
            subtitle = if (mode == 0) "Realized vs pending wishlist budget" else "Purchased vs pending item count",
            icon = AppSectionIcons.Wishlist,
            accent = BrandOrange,
            headerAction = {
                AnalyticsSegmentedToggle(listOf("Value", "Items"), mode, { mode = it; selectedSlice = null }, BrandOrange)
            },
            selectedCallout = selectedSlice?.let { slices.getOrNull(it)?.let { s -> "${s.label}: ${s.formattedValue}" } },
            onClearCallout = { selectedSlice = null },
            insightText = if (wishlist.isNotEmpty()) {
                val valPct = if (totalVal > 0) ((purchasedVal / totalVal) * 100.0).roundToInt() else 0
                "You've realized $valPct% of your total wishlist value (${AnalyticsHelpers.formatMoneyFull(purchasedVal)} of ${AnalyticsHelpers.formatMoneyFull(totalVal)})."
            } else "Add items with target prices to track wishlist savings goals."
        ) {
            if (slices.isEmpty()) {
                AnalyticsEmptyChartState(AppSectionIcons.Wishlist, BrandOrange, "Wishlist is empty", "Add goals or purchases in Wishlist to visualize budget progress.")
            } else {
                InteractiveDonutChart(
                    slices = slices,
                    centerTitle = if (mode == 0) "Total" else "Items",
                    centerValue = if (mode == 0) AnalyticsHelpers.formatMoney(totalVal) else "${wishlist.size}",
                    selectedIndex = selectedSlice,
                    onSelectIndex = { selectedSlice = it }
                )
            }
        }
    }

    // 3. Price Tier Distribution Bar Chart
    item(key = "wishlist_price_tiers") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val t1 = wishlist.count { it.price < 1000.0 }
        val t2 = wishlist.count { it.price in 1000.0..4999.99 }
        val t3 = wishlist.count { it.price in 5000.0..19999.99 }
        val t4 = wishlist.count { it.price >= 20000.0 }
        val points = listOf(
            ChartSeriesPoint("<₹1K", t1.toFloat(), "Budget (<₹1,000)", "$t1 items", BrandGreen),
            ChartSeriesPoint("₹1K–5K", t2.toFloat(), "Mid Tier (₹1K–5K)", "$t2 items", BrandCyan),
            ChartSeriesPoint("₹5K–20K", t3.toFloat(), "Premium (₹5K–20K)", "$t3 items", BrandViolet),
            ChartSeriesPoint("₹20K+", t4.toFloat(), "Luxury (₹20K+)", "$t4 items", BrandOrange)
        )

        AnalyticsChartCard(
            title = "Price Tier Distribution",
            subtitle = "How your wishes cluster across budget brackets",
            icon = Icons.Rounded.BarChart,
            accent = BrandCyan,
            selectedCallout = selectedIdx?.let { points.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (wishlist.isNotEmpty()) {
                val avgPrice = totalVal / wishlist.size
                "Average wishlist item costs ${AnalyticsHelpers.formatMoneyFull(avgPrice)} across ${wishlist.size} saved goal(s)."
            } else "Prices help break big goals into achievable tiers."
        ) {
            if (wishlist.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.BarChart, BrandCyan, "No priced items", "Add wishlist items with prices to see tier clustering.")
            } else {
                InteractiveVerticalBarChart(points = points, defaultBarColor = BrandCyan, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }

    // 4. Priority vs Price Interactive Quadrant Scatter Chart
    item(key = "wishlist_quadrant") {
        var selectedPt by remember { mutableStateOf<Int?>(null) }
        val maxPrice = max(1.0, pending.maxOfOrNull { it.price } ?: 1.0)
        val qPoints = remember(pending, maxPrice) {
            pending.take(18).mapIndexed { idx, w ->
                val yBase = when (w.priority.lowercase()) {
                    "high" -> 0.82f
                    "medium" -> 0.50f
                    else -> 0.18f
                }
                val jitter = ((idx % 3) - 1) * 0.05f
                val xFrac = (w.price / maxPrice).toFloat().coerceIn(0.06f, 0.94f)
                val col = when (w.priority.lowercase()) {
                    "high" -> BrandRose
                    "medium" -> BrandAmber
                    else -> BrandCyan
                }
                QuadrantPoint(
                    label = w.title,
                    xFraction = xFrac,
                    yFraction = (yBase + jitter).coerceIn(0.08f, 0.92f),
                    color = col,
                    detail = "${w.title} • ${AnalyticsHelpers.formatMoneyFull(w.price)} (${w.priority.replaceFirstChar { it.uppercase() }} priority)"
                )
            }
        }

        AnalyticsChartCard(
            title = "Priority vs Price Quadrant",
            subtitle = "Top-left items are high-priority quick wins",
            icon = Icons.Rounded.ScatterPlot,
            accent = BrandViolet,
            selectedCallout = selectedPt?.let { qPoints.getOrNull(it)?.detail },
            onClearCallout = { selectedPt = null },
            insightText = if (qPoints.isNotEmpty()) {
                val quickWins = qPoints.count { it.yFraction >= 0.6f && it.xFraction <= 0.5f }
                "$quickWins pending item(s) sit in the Quick Wins zone (high priority & lower cost)—tap any dot to inspect."
            } else "Pending wishlist items map onto this matrix so you can decide what to buy next."
        ) {
            if (qPoints.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.ScatterPlot, BrandViolet, "No pending items to map", "All caught up—or add new pending wishes to plot priority vs cost.")
            } else {
                InteractiveQuadrantScatterChart(
                    points = qPoints,
                    xAxisLabel = "Price",
                    yAxisLabel = "Priority",
                    quadrantLabels = listOf("Quick Wins", "Big Goals", "Nice-to-Have", "Someday"),
                    selectedIndex = selectedPt,
                    onSelectIndex = { selectedPt = it }
                )
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 12. GROCERIES ANALYTICS TAB
// ═════════════════════════════════════════════════════════════════════════════

fun LazyListScope.groceriesAnalyticsItems(
    groceries: List<GroceryItemEntity>
) {
    fun estCost(g: GroceryItemEntity): Double = (g.price ?: 0.0) * (g.numericQuantity ?: 1.0)

    val totalCost = groceries.sumOf { estCost(it) }
    val checkedCost = groceries.filter { it.completed }.sumOf { estCost(it) }
    val checkedCount = groceries.count { it.completed }
    val progressPct = if (groceries.isEmpty()) 0 else ((checkedCount.toDouble() / groceries.size) * 100.0).roundToInt()

    // 1. KPI Strip
    item(key = "grocery_kpis") {
        val topCat = groceries.groupBy { it.category.ifBlank { "Other" } }.maxByOrNull { it.value.size }?.key ?: "--"
        AnalyticsKpiGrid(
            items = listOf(
                AnalyticsKpiItem("Basket Done", "$progressPct%", "$checkedCount/${groceries.size} checked", if (progressPct >= 75) true else null, BrandGreen, AppSectionIcons.Grocery),
                AnalyticsKpiItem("Est. Spend", AnalyticsHelpers.formatMoney(totalCost), "${AnalyticsHelpers.formatMoney(checkedCost)} in cart", null, BrandCyan, AppSectionIcons.Finance),
                AnalyticsKpiItem("Pending", "${groceries.size - checkedCount}", "Still to pick up", null, BrandOrange, Icons.Rounded.ShoppingBasket),
                AnalyticsKpiItem("Top Aisle", topCat, "${groceries.map { it.category }.distinct().size} categories", null, BrandViolet, Icons.Rounded.Category)
            )
        )
    }

    // 2. Category Breakdown Donut (Cost vs Items Toggle)
    item(key = "grocery_category_donut") {
        var mode by remember { mutableStateOf(0) } // 0 = Cost, 1 = Items
        var selectedSlice by remember { mutableStateOf<Int?>(null) }
        val useCost = mode == 0 && totalCost > 0.0
        val slices = remember(groceries, useCost) {
            groceries.groupBy { it.category.ifBlank { "Other" } }
                .mapValues { (_, list) -> if (useCost) list.sumOf { estCost(it) } else list.size.toDouble() }
                .entries.filter { it.value > 0.0 }
                .sortedByDescending { it.value }
                .take(8)
                .mapIndexed { idx, (cat, v) ->
                    DonutSliceItem(
                        label = cat,
                        value = v.toFloat(),
                        formattedValue = if (useCost) AnalyticsHelpers.formatMoney(v) else "${v.roundToInt()} items",
                        color = AnalyticsChartPalette.colorAt(idx)
                    )
                }
        }

        AnalyticsChartCard(
            title = "Grocery Category Mix",
            subtitle = if (useCost) "Estimated spend by grocery aisle" else "Item count per category",
            icon = AppSectionIcons.Grocery,
            accent = BrandGreen,
            headerAction = {
                AnalyticsSegmentedToggle(listOf("Cost", "Items"), mode, { mode = it; selectedSlice = null }, BrandGreen)
            },
            selectedCallout = selectedSlice?.let { slices.getOrNull(it)?.let { s -> "${s.label}: ${s.formattedValue}" } },
            onClearCallout = { selectedSlice = null },
            insightText = if (slices.isNotEmpty()) {
                "${slices.first().label} takes the top spot (${slices.first().formattedValue})."
            } else "Add items to your Grocery list to see category spend and item distribution."
        ) {
            if (slices.isEmpty()) {
                AnalyticsEmptyChartState(AppSectionIcons.Grocery, BrandGreen, "Grocery list is empty", "Add groceries with categories and optional prices to inspect spend.")
            } else {
                InteractiveDonutChart(
                    slices = slices,
                    centerTitle = if (useCost) "Est. Spend" else "Items",
                    centerValue = if (useCost) AnalyticsHelpers.formatMoney(totalCost) else "${groceries.size}",
                    selectedIndex = selectedSlice,
                    onSelectIndex = { selectedSlice = it }
                )
            }
        }
    }

    // 3. Basket Readiness Radial Gauges + Top Cost Items
    item(key = "grocery_readiness_top") {
        var selectedGauge by remember { mutableStateOf<Int?>(null) }
        val total = max(1, groceries.size)
        val pricedCnt = groceries.count { (it.price ?: 0.0) > 0.0 }
        val gauges = listOf(
            RadialGaugeItem("Checked", checkedCount.toFloat() / total, "$progressPct%", "$checkedCount/$total", BrandGreen),
            RadialGaugeItem("Priced", pricedCnt.toFloat() / total, "${(pricedCnt * 100) / total}%", "$pricedCnt items", BrandCyan),
            RadialGaugeItem("Cart Value", if (totalCost <= 0.0) 0f else (checkedCost / totalCost).toFloat(), "${if (totalCost <= 0) 0 else ((checkedCost / totalCost) * 100).roundToInt()}%", AnalyticsHelpers.formatMoney(checkedCost), BrandViolet)
        )

        AnalyticsChartCard(
            title = "Shopping Progress Rings",
            subtitle = "Completion, price tracking, and cart budget coverage",
            icon = Icons.Rounded.ShoppingCartCheckout,
            accent = BrandCyan,
            selectedCallout = selectedGauge?.let { gauges.getOrNull(it)?.let { g -> "${g.label}: ${g.centerText} (${g.subtitle})" } },
            onClearCallout = { selectedGauge = null },
            insightText = if (groceries.isNotEmpty()) {
                val remCost = totalCost - checkedCost
                if (remCost > 0) "${AnalyticsHelpers.formatMoneyFull(remCost)} estimated remaining across ${groceries.size - checkedCount} unchecked item(s)."
                else "Every item on your list is accounted for!"
            } else "Check items off while shopping to track cart progress live."
        ) {
            InteractiveRadialGaugeRow(gauges = gauges, selectedIndex = selectedGauge, onSelectIndex = { selectedGauge = it })
        }
    }

    item(key = "grocery_highest_items") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val items = remember(groceries) {
            groceries.sortedByDescending { estCost(it) }
                .take(7)
                .mapIndexed { idx, g ->
                    val c = estCost(g)
                    HorizontalBarItem(
                        label = g.name,
                        value = if (c > 0) c.toFloat() else (g.numericQuantity ?: 1.0).toFloat(),
                        formattedValue = if (c > 0) AnalyticsHelpers.formatMoneyFull(c) else "Qty ${g.quantity}",
                        subtitle = "${g.category} • ${if (g.completed) "Checked" else "Pending"}",
                        color = if (g.completed) BrandGreen else AnalyticsChartPalette.colorAt(idx)
                    )
                }
        }

        AnalyticsChartCard(
            title = "Top Grocery Line Items",
            subtitle = "Highest-value items in your current list",
            icon = Icons.Rounded.Receipt,
            accent = BrandOrange,
            selectedCallout = selectedIdx?.let { items.getOrNull(it)?.let { i -> "${i.label}: ${i.formattedValue} (${i.subtitle})" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (items.isNotEmpty()) {
                "${items.first().label} is your biggest grocery line item (${items.first().formattedValue})."
            } else "Add prices to grocery items to spot your biggest basket drivers."
        ) {
            if (items.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.Receipt, BrandOrange, "No grocery items", "Add grocery items to rank your top basket costs.")
            } else {
                InteractiveHorizontalBarChart(items = items, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 13. TASBIH & ZIKAR ANALYTICS TAB
// ═════════════════════════════════════════════════════════════════════════════

fun LazyListScope.tasbihAnalyticsItems(
    range: AnalyticsTimeRange,
    tasbihZikars: List<TasbihZikarItem>,
    telemetry: TrackWiseViewModel.AnalyticsTelemetry
) {
    val todayKey = TrackWiseUtils.getTodayString()
    val completedToday = tasbihZikars.count { it.isCompletedForPeriod(todayKey) }
    val todayPct = if (tasbihZikars.isEmpty()) 0 else ((completedToday.toDouble() / tasbihZikars.size) * 100.0).roundToInt()

    // 1. KPI Strip
    item(key = "tasbih_kpis") {
        val tapsCur = telemetry.dailyTasbihTaps.entries.filter { AnalyticsHelpers.isInRange(it.key, range) }.sumOf { it.value }
        val tapsPrev = telemetry.dailyTasbihTaps.entries.filter { AnalyticsHelpers.isInPreviousRange(it.key, range) }.sumOf { it.value }
        val (tapDelta, tapPos) = AnalyticsHelpers.formatDelta(tapsCur.toDouble(), tapsPrev.toDouble())
        val displayTaps = if (range == AnalyticsTimeRange.ALL) max(telemetry.tasbihLifetimeTaps, tapsCur) else max(tapsCur, if (todayKey in telemetry.dailyTasbihTaps) 0 else tasbihZikars.sumOf { it.currentCount })

        AnalyticsKpiGrid(
            items = listOf(
                AnalyticsKpiItem("Tasbih Taps", "$displayTaps", tapDelta ?: "Lifetime ${telemetry.tasbihLifetimeTaps}", tapPos, Color(0xFF10B981), AppSectionIcons.Tasbih),
                AnalyticsKpiItem("Targets Hit", "${telemetry.tasbihTargetsCompleted}", "Completed cycles", if (telemetry.tasbihTargetsCompleted > 0) true else null, BrandCyan, Icons.Rounded.Verified),
                AnalyticsKpiItem("Today's Goals", "$todayPct%", "$completedToday/${tasbihZikars.size} Zikars", if (todayPct == 100 && tasbihZikars.isNotEmpty()) true else null, BrandViolet, Icons.Rounded.TaskAlt),
                AnalyticsKpiItem("Active Zikars", "${tasbihZikars.size}", "${tasbihZikars.count { !it.isPreset }} custom", null, BrandAmber, Icons.Rounded.Bookmarks)
            )
        )
    }

    // 2. Daily Zikar Consistency Heatmap
    item(key = "tasbih_heatmap") {
        var selectedCell by remember { mutableStateOf<Int?>(null) }
        val cells = remember(tasbihZikars, telemetry.dailyTasbihTaps) {
            val counts = mutableMapOf<String, Int>()
            tasbihZikars.forEach { z ->
                z.completedPeriodKeys.forEach { key ->
                    if (key.length == 10 && key[4] == '-' && key[7] == '-') {
                        counts[key] = (counts[key] ?: 0) + 1
                    }
                }
            }
            telemetry.dailyTasbihTaps.forEach { (d, taps) ->
                if (taps > 0) {
                    counts[d] = max(counts[d] ?: 0, max(1, taps / 33))
                }
            }
            AnalyticsHelpers.buildHeatmapCells(counts, weeks = 10, unitSingular = "Zikar round", unitPlural = "Zikar rounds")
        }
        val activeDays = cells.count { it.count > 0 }

        AnalyticsChartCard(
            title = "Zikar Consistency Heatmap",
            subtitle = "Daily remembrance activity across the last 70 days",
            icon = AppSectionIcons.Tasbih,
            accent = Color(0xFF10B981),
            badgeText = "$activeDays/70d",
            selectedCallout = selectedCell?.let { cells.getOrNull(it)?.detail },
            onClearCallout = { selectedCell = null },
            insightText = if (activeDays > 0) {
                "You maintained Zikar remembrance on $activeDays of the last 70 days."
            } else "Complete a Zikar round in Tasbih to begin building your spiritual consistency grid."
        ) {
            InteractiveActivityHeatmap(cells = cells, baseColor = Color(0xFF10B981), selectedIndex = selectedCell, onSelectIndex = { selectedCell = it })
        }
    }

    // 3. Zikar Progress Horizontal Target Bars
    item(key = "tasbih_zikar_progress") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val items = remember(tasbihZikars) {
            tasbihZikars.take(8).mapIndexed { idx, z ->
                val target = max(1, z.targetCount)
                val pct = minOf(100, ((z.currentCount.toFloat() / target) * 100f).roundToInt())
                HorizontalBarItem(
                    label = z.displayTitle(),
                    value = minOf(z.currentCount, target).toFloat(),
                    maxValueOverride = target.toFloat(),
                    formattedValue = "${z.currentCount}/$target ($pct%)",
                    subtitle = "${z.repeatType.replaceFirstChar { it.uppercase() }} • ${z.completedPeriodKeys.size} completed periods",
                    color = if (z.currentCount >= target) Color(0xFF10B981) else AnalyticsChartPalette.colorAt(idx)
                )
            }
        }

        AnalyticsChartCard(
            title = "Zikar Target Progress",
            subtitle = "Current count against target for each Zikar",
            icon = Icons.Rounded.TrackChanges,
            accent = BrandCyan,
            selectedCallout = selectedIdx?.let { items.getOrNull(it)?.let { i -> "${i.label}: ${i.formattedValue} — ${i.subtitle}" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (tasbihZikars.isNotEmpty()) {
                "$completedToday of ${tasbihZikars.size} Zikar(s) have already reached their target for today."
            } else "Add custom or preset Zikars in Tasbih to monitor daily progress."
        ) {
            if (items.isEmpty()) {
                AnalyticsEmptyChartState(AppSectionIcons.Tasbih, BrandCyan, "No Zikars configured", "Open Tasbih to select or create your daily Zikars.")
            } else {
                InteractiveHorizontalBarChart(items = items, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }

    // 4. Daily Taps Trend Area Chart + Schedule Mix Donut
    item(key = "tasbih_taps_trend") {
        var selectedIdx by remember { mutableStateOf<Int?>(null) }
        val dailyMap = remember(telemetry.dailyTasbihTaps) {
            telemetry.dailyTasbihTaps.mapValues { it.value.toFloat() }
        }
        val points = remember(dailyMap, range) {
            AnalyticsHelpers.aggregateDailyMapToBuckets(dailyMap, range).map { it.copy(detail = "${it.value.roundToInt()} taps") }
        }
        val peak = points.maxByOrNull { it.value }

        AnalyticsChartCard(
            title = "Daily Tasbih Tap Trend",
            subtitle = "Beads counted across ${range.fullLabel}",
            icon = Icons.Rounded.ShowChart,
            accent = BrandViolet,
            selectedCallout = selectedIdx?.let { points.getOrNull(it)?.let { p -> "${p.fullLabel}: ${p.detail}" } },
            onClearCallout = { selectedIdx = null },
            insightText = if (peak != null && peak.value > 0f) {
                "Highest count was ${peak.value.roundToInt()} taps during ${peak.fullLabel}."
            } else "Tap the Tasbih counter to chart your daily count momentum over time."
        ) {
            if (points.all { it.value <= 0f }) {
                AnalyticsEmptyChartState(Icons.Rounded.ShowChart, BrandViolet, "No dated taps yet", "Count beads in Tasbih to populate your live trend curve.")
            } else {
                InteractiveAreaLineChart(points = points, lineColor = BrandViolet, selectedIndex = selectedIdx, onSelectIndex = { selectedIdx = it })
            }
        }
    }

    item(key = "tasbih_schedule_donut") {
        var selectedSlice by remember { mutableStateOf<Int?>(null) }
        val slices = remember(tasbihZikars) {
            tasbihZikars.groupBy { it.repeatType.replaceFirstChar { c -> c.uppercase() } }
                .entries.sortedByDescending { it.value.size }
                .mapIndexed { idx, (sched, list) ->
                    DonutSliceItem(sched, list.size.toFloat(), "${list.size} Zikars", AnalyticsChartPalette.colorAt(idx + 2))
                }
        }

        AnalyticsChartCard(
            title = "Zikar Schedule Mix",
            subtitle = "Daily vs weekly and custom recurrence rhythms",
            icon = Icons.Rounded.DonutLarge,
            accent = BrandAmber,
            selectedCallout = selectedSlice?.let { slices.getOrNull(it)?.let { s -> "${s.label}: ${s.formattedValue}" } },
            onClearCallout = { selectedSlice = null },
            insightText = if (slices.isNotEmpty()) {
                "Most of your Zikars follow a ${slices.first().label} schedule (${slices.first().formattedValue})."
            } else "Customize Zikar repeat schedules to match your daily routine."
        ) {
            if (slices.isEmpty()) {
                AnalyticsEmptyChartState(Icons.Rounded.DonutLarge, BrandAmber, "No Zikars yet", "Add Zikars in Tasbih to see your schedule distribution.")
            } else {
                InteractiveDonutChart(slices = slices, centerTitle = "Zikars", centerValue = "${tasbihZikars.size}", selectedIndex = selectedSlice, onSelectIndex = { selectedSlice = it })
            }
        }
    }
}
