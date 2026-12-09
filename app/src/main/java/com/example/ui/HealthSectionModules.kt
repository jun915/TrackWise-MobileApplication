@file:OptIn(ExperimentalLayoutApi::class)

package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.theme.*
import com.example.utils.TrackWiseUtils
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

// ==========================================
// SHARED MODULE HEADER
// ==========================================

@Composable
private fun HealthModuleHeader(
    title: String,
    subtitle: String,
    accentColor: Color,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    primaryTestTag: String,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    secondaryTestTag: String? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            if (secondaryActionLabel == null) {
                Button(
                    onClick = onPrimaryAction,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag(primaryTestTag)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(primaryActionLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        if (secondaryActionLabel != null && onSecondaryAction != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPrimaryAction,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .testTag(primaryTestTag)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(primaryActionLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                OutlinedButton(
                    onClick = onSecondaryAction,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .let { if (secondaryTestTag != null) it.testTag(secondaryTestTag) else it }
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = accentColor)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(secondaryActionLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
                }
            }
        }
    }
}

// ==========================================
// 1. DAILY OVERVIEW DASHBOARD
// ==========================================

@Composable
fun HealthOverviewDashboard(
    summary: DailyWellnessSummary,
    tips: List<HealthTip>,
    bmi: Double,
    weightKg: Double,
    heightCm: Double,
    isWoman: Boolean,
    vitalReadings: List<VitalReadingEntity>,
    exerciseLogs: List<ExerciseLogEntity>,
    sleepLogs: List<SleepLogEntity>,
    healthIssueLogs: List<HealthIssueLogEntity>,
    tabletReminders: List<TabletReminderEntity>,
    periodCycles: List<PeriodCycleEntity>,
    onAdjustWater: (Int) -> Unit,
    onToggleMedicine: (TabletReminderEntity, String) -> Unit,
    onOpenSheet: (HealthSheetRequest) -> Unit,
    onJumpToTab: (HealthTab) -> Unit,
    hydrationConfig: com.example.receiver.HydrationReminderConfig = com.example.receiver.HydrationReminderConfig(),
    onUpdateHydrationReminder: (Boolean, Int) -> Unit = { _, _ -> }
) {
    val today = remember { TrackWiseUtils.getTodayString() }

    val latestBp = remember(vitalReadings) {
        vitalReadings.filter { it.type == "blood_pressure" }.sortedByDescending { it.date }.firstOrNull()
    }
    val latestSugar = remember(vitalReadings) {
        vitalReadings.filter { it.type == "blood_sugar" }.sortedByDescending { it.date }.firstOrNull()
    }

    val weekAgoStr = remember {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }
    val weeklyExerciseMin = remember(exerciseLogs, weekAgoStr) {
        exerciseLogs.filter { it.date >= weekAgoStr }.sumOf { it.durationMinutes }
    }
    val weeklySleepAvg = remember(sleepLogs, weekAgoStr) {
        val recent = sleepLogs.filter { it.date >= weekAgoStr }
        if (recent.isEmpty()) null else recent.map { it.hoursSlept }.average()
    }
    val activeSymptomsCount = remember(healthIssueLogs) { healthIssueLogs.count { !it.resolved } }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Daily Wellness Score Hero
        DailyWellnessScoreHero(
            summary = summary,
            bmi = bmi,
            onEditGoals = { onOpenSheet(HealthSheetRequest.EditGoals) },
            onJumpToTab = onJumpToTab
        )

        // 2. Collapsible Smart Health Insights Banner
        CollapsibleHealthInsightsBanner(tips = tips)

        // 3. One-Tap Hydration Card
        HydrationQuickCard(
            glasses = summary.waterGlasses,
            goal = summary.waterGoal,
            onAdjustWater = onAdjustWater,
            onEditGoal = { onOpenSheet(HealthSheetRequest.EditGoals) },
            hydrationConfig = hydrationConfig,
            onUpdateHydrationReminder = onUpdateHydrationReminder
        )

        // 4. Quick-Log Action Dock
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "QUICK LOG",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                letterSpacing = 1.sp
            )
            val quickActions = remember(isWoman) {
                buildList {
                    add(Triple("Weight", Icons.Default.MonitorWeight, BrandViolet) to HealthSheetRequest.Weight())
                    add(Triple("Vital", Icons.Default.MonitorHeart, BrandRose) to HealthSheetRequest.Vital())
                    add(Triple("Workout", Icons.Default.DirectionsRun, BrandOrange) to HealthSheetRequest.Exercise())
                    add(Triple("Sleep", Icons.Default.Bedtime, BrandIndigo) to HealthSheetRequest.Sleep())
                    add(Triple("Symptom", Icons.Default.HealthAndSafety, BrandAmber) to HealthSheetRequest.Symptom())
                    add(Triple("Medicine", Icons.Default.Medication, BrandGreen) to HealthSheetRequest.Medicine())
                    if (isWoman) {
                        add(Triple("Cycle", Icons.Default.Favorite, BrandPink) to HealthSheetRequest.PeriodCycle())
                    }
                }
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(quickActions) { (meta, request) ->
                    val (label, icon, color) = meta
                    Surface(
                        onClick = { onOpenSheet(request) },
                        shape = RoundedCornerShape(14.dp),
                        color = color.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, color.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("quick_log_${label.lowercase(Locale.US)}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = "Log $label",
                                tint = color,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "+ $label",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 5. Today's Medications Inline Check-Off Card
        OverviewMedicationsCard(
            reminders = tabletReminders,
            today = today,
            takenCount = summary.medsTakenToday,
            totalCount = summary.medsTotalToday,
            onToggleTaken = { rem -> onToggleMedicine(rem, today) },
            onAddMed = { onOpenSheet(HealthSheetRequest.Medicine()) },
            onOpenMedicineTab = { onJumpToTab(HealthTab.MEDICINE) }
        )

        // 6. Clinical Range Gauges Snapshot (BMI + BP + Sugar)
        BmiRangeGaugeCard(
            bmi = bmi,
            weightKg = weightKg,
            heightCm = heightCm,
            onEditGoals = { onOpenSheet(HealthSheetRequest.EditGoals) },
            onLogWeight = { onOpenSheet(HealthSheetRequest.Weight()) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VitalRangeGaugeMiniCard(
                title = "Blood Pressure",
                valueText = latestBp?.value ?: "--",
                unitText = "mmHg",
                eval = latestBp?.let { evaluateBloodPressure(it.value) },
                segmentColors = listOf(BrandGreen, BrandAmber, BrandOrange, BrandRose),
                emptyPrompt = "Tap to log systolic / diastolic",
                accentColor = BrandRose,
                icon = Icons.Default.Favorite,
                onQuickLog = { onOpenSheet(HealthSheetRequest.Vital(initialType = "blood_pressure")) },
                modifier = Modifier.weight(1f)
            )
            VitalRangeGaugeMiniCard(
                title = "Blood Sugar",
                valueText = latestSugar?.value ?: "--",
                unitText = "mg/dL",
                eval = latestSugar?.let { evaluateBloodSugar(it.value, it.context) },
                segmentColors = listOf(BrandCyan, BrandGreen, BrandAmber, BrandRose),
                emptyPrompt = "Tap to log fasting or post-meal",
                accentColor = BrandCyan,
                icon = Icons.Default.Bloodtype,
                onQuickLog = { onOpenSheet(HealthSheetRequest.Vital(initialType = "blood_sugar")) },
                modifier = Modifier.weight(1f)
            )
        }

        // 7. Pillar Navigation Summary Grid
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "HEALTH PILLARS",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                letterSpacing = 1.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PillarOverviewTile(
                    title = "Exercise",
                    metric = "$weeklyExerciseMin min",
                    caption = "Last 7 days",
                    icon = Icons.Default.DirectionsRun,
                    accent = BrandOrange,
                    onClick = { onJumpToTab(HealthTab.EXERCISE) },
                    modifier = Modifier.weight(1f)
                )
                PillarOverviewTile(
                    title = "Sleep",
                    metric = weeklySleepAvg?.let { "${String.format(Locale.US, "%.1f", it)} hrs" } ?: "--",
                    caption = "7-day avg",
                    icon = Icons.Default.Bedtime,
                    accent = BrandIndigo,
                    onClick = { onJumpToTab(HealthTab.SLEEP) },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PillarOverviewTile(
                    title = "Symptoms",
                    metric = if (activeSymptomsCount == 0) "All Clear" else "$activeSymptomsCount Active",
                    caption = "${healthIssueLogs.size} total logged",
                    icon = Icons.Default.HealthAndSafety,
                    accent = BrandAmber,
                    onClick = { onJumpToTab(HealthTab.SYMPTOMS) },
                    modifier = Modifier.weight(1f)
                )
                PillarOverviewTile(
                    title = "Health Trends",
                    metric = "Analytics",
                    caption = "7 / 30 / 90 day graphs",
                    icon = Icons.Default.ShowChart,
                    accent = BrandCyan,
                    onClick = { onJumpToTab(HealthTab.TRENDS) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (isWoman) {
                val cyclePred = remember(periodCycles) { computeCyclePrediction(periodCycles) }
                Surface(
                    onClick = { onJumpToTab(HealthTab.CYCLE) },
                    shape = RoundedCornerShape(18.dp),
                    color = BrandPink.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, BrandPink.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(BrandPink.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Favorite, contentDescription = "Cycle Tracker", tint = BrandPink, modifier = Modifier.size(20.dp))
                            }
                            Column {
                                Text("Cycle & Fertility", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    text = cyclePred?.let {
                                        if (it.daysUntilNextPeriod > 0) "Next period in ${it.daysUntilNextPeriod} days (${it.nextPeriodDateStr})"
                                        else "Expected around ${it.nextPeriodDateStr}"
                                    } ?: "Log your cycle to unlock private predictions",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                            }
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = BrandPink)
                    }
                }
            }
        }
    }
}

@Composable
private fun HydrationQuickCard(
    glasses: Int,
    goal: Int,
    onAdjustWater: (Int) -> Unit,
    onEditGoal: () -> Unit,
    hydrationConfig: com.example.receiver.HydrationReminderConfig = com.example.receiver.HydrationReminderConfig(),
    onUpdateHydrationReminder: (Boolean, Int) -> Unit = { _, _ -> }
) {
    val safeGoal = goal.coerceAtLeast(1)
    val rawProgress = (glasses.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
    val animProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "hydration_bar"
    )
    val goalReached = glasses >= safeGoal

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, BrandCyan.copy(alpha = if (goalReached) 0.45f else 0.24f)),
        modifier = Modifier.fillMaxWidth()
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(BrandCyan.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.WaterDrop, contentDescription = "Hydration", tint = BrandCyan, modifier = Modifier.size(21.dp))
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Daily Hydration",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (goalReached) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = BrandGreen.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "GOAL MET",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = BrandGreen,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "$glasses of $safeGoal glasses (~${String.format(Locale.US, "%.2f", glasses * 0.25)} L)",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                }

                IconButton(
                    onClick = onEditGoal,
                    modifier = Modifier.testTag("hydration_edit_goal_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Edit daily hydration goal",
                        tint = BrandCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { animProgress },
                color = if (goalReached) BrandGreen else BrandCyan,
                trackColor = BrandCyan.copy(alpha = 0.14f),
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = { onAdjustWater(-1) },
                    enabled = glasses > 0,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("water_minus_button")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Remove one glass", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("-1", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { onAdjustWater(1) },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandCyan),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("water_plus_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add one glass", tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Drink +1 Glass (250 ml)", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

            // Hydration Mobile Notification Controls
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (hydrationConfig.enabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                            contentDescription = "Hydration reminders",
                            tint = if (hydrationConfig.enabled) BrandCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Hydration Reminders",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (hydrationConfig.enabled) {
                                    "Every ${hydrationConfig.intervalMinutes}m • ${hydrationConfig.startTime}–${hydrationConfig.endTime} (stops at goal)"
                                } else {
                                    "Auto-pauses when daily goal is reached"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                            )
                        }
                    }
                    Switch(
                        checked = hydrationConfig.enabled,
                        onCheckedChange = { enabled ->
                            onUpdateHydrationReminder(enabled, hydrationConfig.intervalMinutes)
                        },
                        modifier = Modifier.testTag("hydration_reminder_toggle")
                    )
                }

                AnimatedVisibility(visible = hydrationConfig.enabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(30 to "30m", 60 to "1 hr", 90 to "1.5 hr", 120 to "2 hr").forEach { (mins, label) ->
                            val selected = hydrationConfig.intervalMinutes == mins
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateHydrationReminder(true, mins) },
                                label = {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hydration_interval_${mins}_chip")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewMedicationsCard(
    reminders: List<TabletReminderEntity>,
    today: String,
    takenCount: Int,
    totalCount: Int,
    onToggleTaken: (TabletReminderEntity) -> Unit,
    onAddMed: () -> Unit,
    onOpenMedicineTab: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, BrandGreen.copy(alpha = 0.24f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Medication, contentDescription = null, tint = BrandGreen, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Today's Medications",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (totalCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = BrandGreen.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "$takenCount/$totalCount",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = BrandGreen,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                TextButton(
                    onClick = if (reminders.isEmpty()) onAddMed else onOpenMedicineTab,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (reminders.isEmpty()) "+ Add" else "Manage",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandGreen
                    )
                }
            }

            if (reminders.isEmpty()) {
                Text(
                    text = "No medications scheduled yet. Add daily vitamins or prescriptions for one-tap tracking.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    lineHeight = 16.sp
                )
            } else {
                reminders.take(3).forEach { rem ->
                    val isTaken = remember(rem.completedDatesJson, today) {
                        parseTabletCompletedDates(rem.completedDatesJson).contains(today)
                    }
                    Surface(
                        onClick = { onToggleTaken(rem) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isTaken) BrandGreen.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, if (isTaken) BrandGreen.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("overview_med_toggle_${rem.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isTaken) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = if (isTaken) "Taken" else "Mark taken",
                                    tint = if (isTaken) BrandGreen else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = rem.tabletName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = if (isTaken) TextDecoration.LineThrough else TextDecoration.None,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isTaken) 0.6f else 1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${rem.dosage} • ${rem.timeOfDay}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                }
                            }
                            Text(
                                text = if (isTaken) "Taken" else "Take",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isTaken) BrandGreen else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                if (reminders.size > 3) {
                    Text(
                        text = "+${reminders.size - 3} more in Medicine tab",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandGreen,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}

@Composable
private fun PillarOverviewTile(
    title: String,
    metric: String,
    caption: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(18.dp))
                }
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Column {
                Text(
                    text = metric,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Text(
                    text = caption,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )
            }
        }
    }
}

// ==========================================
// 2. VITALS & WEIGHT MODULE
// ==========================================

private sealed interface UnifiedVitalHistoryItem {
    val id: String
    val date: String

    data class WeightItem(val entry: WeightEntryEntity) : UnifiedVitalHistoryItem {
        override val id: String get() = entry.id
        override val date: String get() = entry.date
    }

    data class VitalItem(val reading: VitalReadingEntity) : UnifiedVitalHistoryItem {
        override val id: String get() = reading.id
        override val date: String get() = reading.date
    }
}

@Composable
fun VitalsAndWeightModule(
    bmi: Double,
    weightKg: Double,
    heightCm: Double,
    weightEntries: List<WeightEntryEntity>,
    vitalReadings: List<VitalReadingEntity>,
    pinnedIds: List<String>,
    onTogglePin: (String) -> Unit,
    onDeleteWeight: (String) -> Unit,
    onDeleteVital: (String) -> Unit,
    onOpenSheet: (HealthSheetRequest) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("all") }

    val latestBp = remember(vitalReadings) {
        vitalReadings.filter { it.type == "blood_pressure" }.sortedByDescending { it.date }.firstOrNull()
    }
    val latestSugar = remember(vitalReadings) {
        vitalReadings.filter { it.type == "blood_sugar" }.sortedByDescending { it.date }.firstOrNull()
    }
    val latestWaist = remember(vitalReadings) {
        vitalReadings.filter { it.type == "waist" }.sortedByDescending { it.date }.firstOrNull()
    }

    val groupedHistory = remember(weightEntries, vitalReadings, pinnedIds, searchQuery, selectedFilter) {
        val combined = mutableListOf<UnifiedVitalHistoryItem>()
        if (selectedFilter == "all" || selectedFilter == "weight") {
            weightEntries.forEach { combined.add(UnifiedVitalHistoryItem.WeightItem(it)) }
        }
        vitalReadings.forEach { reading ->
            if (selectedFilter == "all" || selectedFilter == reading.type) {
                combined.add(UnifiedVitalHistoryItem.VitalItem(reading))
            }
        }
        val q = searchQuery.trim().lowercase(Locale.US)
        val filtered = if (q.isEmpty()) combined else combined.filter { item ->
            when (item) {
                is UnifiedVitalHistoryItem.WeightItem -> {
                    "weight".contains(q) ||
                        item.entry.weightKg.toString().contains(q) ||
                        item.entry.date.contains(q) ||
                        (item.entry.notes?.lowercase(Locale.US)?.contains(q) == true)
                }
                is UnifiedVitalHistoryItem.VitalItem -> {
                    item.reading.type.replace("_", " ").contains(q) ||
                        item.reading.value.lowercase(Locale.US).contains(q) ||
                        (item.reading.context?.lowercase(Locale.US)?.contains(q) == true) ||
                        item.reading.date.contains(q) ||
                        (item.reading.notes?.lowercase(Locale.US)?.contains(q) == true)
                }
            }
        }
        groupHealthLogsByDate(
            items = filtered,
            pinnedIds = pinnedIds,
            dateSelector = { it.date },
            idSelector = { it.id }
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HealthModuleHeader(
            title = "Vitals & Body Metrics",
            subtitle = "Live clinical ranges for BMI, blood pressure, glucose, and waist.",
            accentColor = BrandRose,
            primaryActionLabel = "Log Vital",
            onPrimaryAction = { onOpenSheet(HealthSheetRequest.Vital()) },
            primaryTestTag = "vitals_add_vital_button",
            secondaryActionLabel = "Log Weight",
            onSecondaryAction = { onOpenSheet(HealthSheetRequest.Weight()) },
            secondaryTestTag = "vitals_add_weight_button"
        )

        BmiRangeGaugeCard(
            bmi = bmi,
            weightKg = weightKg,
            heightCm = heightCm,
            onEditGoals = { onOpenSheet(HealthSheetRequest.EditGoals) },
            onLogWeight = { onOpenSheet(HealthSheetRequest.Weight()) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VitalRangeGaugeMiniCard(
                title = "Blood Pressure",
                valueText = latestBp?.value ?: "--",
                unitText = "mmHg",
                eval = latestBp?.let { evaluateBloodPressure(it.value) },
                segmentColors = listOf(BrandGreen, BrandAmber, BrandOrange, BrandRose),
                emptyPrompt = "Tap to log reading",
                accentColor = BrandRose,
                icon = Icons.Default.Favorite,
                onQuickLog = { onOpenSheet(HealthSheetRequest.Vital(initialType = "blood_pressure")) },
                modifier = Modifier.weight(1f)
            )
            VitalRangeGaugeMiniCard(
                title = "Blood Sugar",
                valueText = latestSugar?.value ?: "--",
                unitText = "mg/dL",
                eval = latestSugar?.let { evaluateBloodSugar(it.value, it.context) },
                segmentColors = listOf(BrandCyan, BrandGreen, BrandAmber, BrandRose),
                emptyPrompt = "Tap to log reading",
                accentColor = BrandCyan,
                icon = Icons.Default.Bloodtype,
                onQuickLog = { onOpenSheet(HealthSheetRequest.Vital(initialType = "blood_sugar")) },
                modifier = Modifier.weight(1f)
            )
        }

        if (latestWaist != null) {
            Surface(
                onClick = { onOpenSheet(HealthSheetRequest.Vital(initialType = "waist")) },
                shape = RoundedCornerShape(14.dp),
                color = BrandViolet.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, BrandViolet.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Straighten, contentDescription = "Waist", tint = BrandViolet, modifier = Modifier.size(18.dp))
                        Text("Latest Waist", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(
                        text = "${latestWaist.value} ${latestWaist.context ?: "in"} • ${latestWaist.date}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = BrandViolet
                    )
                }
            }
        }

        HealthSearchAndFilterBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search weight, glucose, BP, or notes...",
            filters = listOf(
                "all" to "All",
                "weight" to "Weight",
                "blood_sugar" to "Blood Sugar",
                "blood_pressure" to "Blood Pressure",
                "waist" to "Waist"
            ),
            selectedFilter = selectedFilter,
            onFilterSelected = { selectedFilter = it },
            accentColor = BrandRose,
            testTagPrefix = "vitals"
        )

        if (groupedHistory.isEmpty()) {
            HealthEmptyStateCard(
                icon = Icons.Default.MonitorHeart,
                accentColor = BrandRose,
                title = if (searchQuery.isNotBlank()) "No matching readings" else "No vitals or weight logged yet",
                subtitle = "Record weight, blood pressure, blood sugar, or waist measurements to track your health ranges.",
                actionLabel = "Log First Vital",
                onAction = { onOpenSheet(HealthSheetRequest.Vital()) },
                testTag = "vitals_empty_add"
            )
        } else {
            groupedHistory.forEach { section ->
                HealthDateGroupHeader(title = section.header, count = section.items.size)
                section.items.forEach { item ->
                    val isPinned = pinnedIds.contains(item.id)
                    when (item) {
                        is UnifiedVitalHistoryItem.WeightItem -> {
                            WeightHistoryRowCard(
                                entry = item.entry,
                                isPinned = isPinned,
                                onEdit = { onOpenSheet(HealthSheetRequest.Weight(editing = item.entry)) },
                                onTogglePin = { onTogglePin(item.entry.id) },
                                onDelete = { onDeleteWeight(item.entry.id) }
                            )
                        }
                        is UnifiedVitalHistoryItem.VitalItem -> {
                            VitalHistoryRowCard(
                                reading = item.reading,
                                isPinned = isPinned,
                                onEdit = { onOpenSheet(HealthSheetRequest.Vital(initialType = item.reading.type, editing = item.reading)) },
                                onTogglePin = { onTogglePin(item.reading.id) },
                                onDelete = { onDeleteVital(item.reading.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeightHistoryRowCard(
    entry: WeightEntryEntity,
    isPinned: Boolean,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (isPinned) BrandAmber.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(BrandViolet.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.MonitorWeight, contentDescription = "Weight", tint = BrandViolet, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${String.format(Locale.US, "%.1f", entry.weightKg)} kg",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text("Weight", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = BrandViolet)
                    if (isPinned) {
                        Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = BrandAmber, modifier = Modifier.size(13.dp))
                    }
                }
                Text(
                    text = entry.date,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )
                if (!entry.notes.isNullOrBlank()) {
                    Text(
                        text = entry.notes,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Weight entry options")
                }
                if (menuOpen) {
                    HealthLogItemOptionsDialog(
                        title = "${entry.weightKg} kg (${entry.date})",
                        isPinned = isPinned,
                        onEdit = onEdit,
                        onTogglePin = onTogglePin,
                        onDelete = onDelete,
                        onDismiss = { menuOpen = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun VitalHistoryRowCard(
    reading: VitalReadingEntity,
    isPinned: Boolean,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    val (label, unit, icon, color, eval) = when (reading.type) {
        "blood_pressure" -> Quintuple(
            "Blood Pressure",
            "mmHg",
            Icons.Default.Favorite,
            BrandRose,
            evaluateBloodPressure(reading.value)
        )
        "blood_sugar" -> Quintuple(
            "Blood Sugar",
            "mg/dL",
            Icons.Default.Bloodtype,
            BrandCyan,
            evaluateBloodSugar(reading.value, reading.context)
        )
        else -> Quintuple(
            "Waist",
            reading.context ?: "in",
            Icons.Default.Straighten,
            BrandViolet,
            null
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (isPinned) BrandAmber.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${reading.value} $unit",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (eval != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = eval.color.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = eval.label,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = eval.color,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (isPinned) {
                        Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = BrandAmber, modifier = Modifier.size(13.dp))
                    }
                }
                val contextLabel = reading.context?.replace("_", " ")?.replaceFirstChar { it.uppercase() }
                val metaParts = listOfNotNull(label, contextLabel, reading.date, reading.time).joinToString(" • ")
                Text(
                    text = metaParts,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!reading.notes.isNullOrBlank()) {
                    Text(
                        text = reading.notes,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Vital entry options")
                }
                if (menuOpen) {
                    HealthLogItemOptionsDialog(
                        title = "$label ${reading.value} $unit",
                        isPinned = isPinned,
                        onEdit = onEdit,
                        onTogglePin = onTogglePin,
                        onDelete = onDelete,
                        onDismiss = { menuOpen = false }
                    )
                }
            }
        }
    }
}

private data class Quintuple<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)

// ==========================================
// 3. EXERCISE MODULE
// ==========================================

@Composable
fun ExerciseModule(
    exerciseLogs: List<ExerciseLogEntity>,
    pinnedIds: List<String>,
    onTogglePin: (String) -> Unit,
    onDeleteExercise: (String) -> Unit,
    onOpenSheet: (HealthSheetRequest) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("all") }

    val weekAgoStr = remember {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }
    val weeklyLogs = remember(exerciseLogs, weekAgoStr) { exerciseLogs.filter { it.date >= weekAgoStr } }
    val weeklyMinutes = remember(weeklyLogs) { weeklyLogs.sumOf { it.durationMinutes } }
    val weeklySessions = weeklyLogs.size
    val weeklyTarget = 150
    val weeklyProgress by animateFloatAsState(
        targetValue = (weeklyMinutes.toFloat() / weeklyTarget.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(550),
        label = "exercise_weekly_bar"
    )

    val groupedLogs = remember(exerciseLogs, pinnedIds, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase(Locale.US)
        val filtered = exerciseLogs.filter { log ->
            val matchesFilter = when (selectedFilter) {
                "all" -> true
                "Other" -> !listOf("Walking", "Running", "Strength", "Yoga", "Cycling").any {
                    log.exerciseType.equals(it, ignoreCase = true)
                }
                else -> log.exerciseType.equals(selectedFilter, ignoreCase = true)
            }
            val matchesSearch = q.isEmpty() ||
                log.exerciseType.lowercase(Locale.US).contains(q) ||
                log.date.contains(q) ||
                (log.notes?.lowercase(Locale.US)?.contains(q) == true)
            matchesFilter && matchesSearch
        }
        groupHealthLogsByDate(filtered, pinnedIds, { it.date }, { it.id })
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HealthModuleHeader(
            title = "Exercise & Activity",
            subtitle = "Track workouts and stay active toward 150 weekly minutes.",
            accentColor = BrandOrange,
            primaryActionLabel = "Log Workout",
            onPrimaryAction = { onOpenSheet(HealthSheetRequest.Exercise()) },
            primaryTestTag = "exercise_add_button"
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, BrandOrange.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "7-DAY ACTIVE MINUTES",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandOrange,
                            letterSpacing = 0.8.sp
                        )
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "$weeklyMinutes",
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "/ $weeklyTarget min",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BrandOrange.copy(alpha = 0.12f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("$weeklySessions", fontSize = 16.sp, fontWeight = FontWeight.Black, color = BrandOrange)
                            Text("Sessions", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { weeklyProgress },
                    color = if (weeklyMinutes >= weeklyTarget) BrandGreen else BrandOrange,
                    trackColor = BrandOrange.copy(alpha = 0.14f),
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
        }

        HealthSearchAndFilterBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search workouts, dates, or notes...",
            filters = listOf(
                "all" to "All",
                "Walking" to "Walking",
                "Running" to "Running",
                "Strength" to "Strength",
                "Yoga" to "Yoga",
                "Cycling" to "Cycling",
                "Other" to "Other"
            ),
            selectedFilter = selectedFilter,
            onFilterSelected = { selectedFilter = it },
            accentColor = BrandOrange,
            testTagPrefix = "exercise"
        )

        if (groupedLogs.isEmpty()) {
            HealthEmptyStateCard(
                icon = Icons.Default.DirectionsRun,
                accentColor = BrandOrange,
                title = if (searchQuery.isNotBlank()) "No matching workouts" else "No workouts logged yet",
                subtitle = "Log a quick walk, run, yoga session, or gym workout to build momentum.",
                actionLabel = "Log First Workout",
                onAction = { onOpenSheet(HealthSheetRequest.Exercise()) },
                testTag = "exercise_empty_add"
            )
        } else {
            groupedLogs.forEach { section ->
                HealthDateGroupHeader(title = section.header, count = section.items.size)
                section.items.forEach { log ->
                    val isPinned = pinnedIds.contains(log.id)
                    var menuOpen by remember { mutableStateOf(false) }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, if (isPinned) BrandAmber.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(BrandOrange.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.DirectionsRun, contentDescription = log.exerciseType, tint = BrandOrange, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = log.exerciseType,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = BrandOrange.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = "${log.durationMinutes} min",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = BrandOrange,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (isPinned) {
                                        Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = BrandAmber, modifier = Modifier.size(13.dp))
                                    }
                                }
                                Text(
                                    text = "${log.date} • ${if (log.completed) "Completed" else "Planned"}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                                if (!log.notes.isNullOrBlank()) {
                                    Text(
                                        text = log.notes,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Workout options")
                                }
                                if (menuOpen) {
                                    HealthLogItemOptionsDialog(
                                        title = "${log.exerciseType} (${log.durationMinutes} min)",
                                        isPinned = isPinned,
                                        onEdit = { onOpenSheet(HealthSheetRequest.Exercise(editing = log)) },
                                        onTogglePin = { onTogglePin(log.id) },
                                        onDelete = { onDeleteExercise(log.id) },
                                        onDismiss = { menuOpen = false }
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

// ==========================================
// 4. SLEEP MODULE
// ==========================================

@Composable
fun SleepModule(
    sleepLogs: List<SleepLogEntity>,
    pinnedIds: List<String>,
    onTogglePin: (String) -> Unit,
    onDeleteSleep: (String) -> Unit,
    onOpenSheet: (HealthSheetRequest) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("all") }

    val weekAgoStr = remember {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }
    val weeklySleep = remember(sleepLogs, weekAgoStr) { sleepLogs.filter { it.date >= weekAgoStr } }
    val avgHours = remember(weeklySleep) { if (weeklySleep.isEmpty()) 0.0 else weeklySleep.map { it.hoursSlept }.average() }
    val latestSleep = remember(sleepLogs) { sleepLogs.sortedByDescending { it.date }.firstOrNull() }

    val groupedLogs = remember(sleepLogs, pinnedIds, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase(Locale.US)
        val filtered = sleepLogs.filter { log ->
            val matchesFilter = when (selectedFilter) {
                "optimal" -> log.hoursSlept >= 7.0
                "fair" -> log.hoursSlept >= 6.0 && log.hoursSlept < 7.0
                "short" -> log.hoursSlept < 6.0
                else -> true
            }
            val matchesSearch = q.isEmpty() ||
                log.date.contains(q) ||
                log.startTime.lowercase(Locale.US).contains(q) ||
                log.endTime.lowercase(Locale.US).contains(q) ||
                (log.notes?.lowercase(Locale.US)?.contains(q) == true)
            matchesFilter && matchesSearch
        }
        groupHealthLogsByDate(filtered, pinnedIds, { it.date }, { it.id })
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HealthModuleHeader(
            title = "Sleep & Recovery",
            subtitle = "Monitor nightly rest windows and 7-day sleep consistency.",
            accentColor = BrandIndigo,
            primaryActionLabel = "Log Sleep",
            onPrimaryAction = { onOpenSheet(HealthSheetRequest.Sleep()) },
            primaryTestTag = "sleep_add_button"
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, BrandIndigo.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "7-DAY AVERAGE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = BrandIndigo,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = if (avgHours > 0) "${String.format(Locale.US, "%.1f", avgHours)} hrs" else "--",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = latestSleep?.let { "Last: ${it.startTime} → ${it.endTime}" } ?: "Target: 7.0 – 9.0 hrs / night",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }

                val (qLabel, qColor) = when {
                    avgHours <= 0.0 -> "No Data" to BrandIndigo
                    avgHours >= 7.0 -> "Optimal" to BrandGreen
                    avgHours >= 6.0 -> "Fair" to BrandAmber
                    else -> "Short" to BrandRose
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = qColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = qLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = qColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        HealthSearchAndFilterBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search sleep notes, times, or dates...",
            filters = listOf(
                "all" to "All",
                "optimal" to "Optimal (7h+)",
                "fair" to "Fair (6–7h)",
                "short" to "Short (<6h)"
            ),
            selectedFilter = selectedFilter,
            onFilterSelected = { selectedFilter = it },
            accentColor = BrandIndigo,
            testTagPrefix = "sleep"
        )

        if (groupedLogs.isEmpty()) {
            HealthEmptyStateCard(
                icon = Icons.Default.Bedtime,
                accentColor = BrandIndigo,
                title = if (searchQuery.isNotBlank()) "No matching sleep logs" else "No sleep logged yet",
                subtitle = "Log bedtime and wake time to track recovery and sleep trends.",
                actionLabel = "Log First Night",
                onAction = { onOpenSheet(HealthSheetRequest.Sleep()) },
                testTag = "sleep_empty_add"
            )
        } else {
            groupedLogs.forEach { section ->
                HealthDateGroupHeader(title = section.header, count = section.items.size)
                section.items.forEach { log ->
                    val isPinned = pinnedIds.contains(log.id)
                    var menuOpen by remember { mutableStateOf(false) }
                    val (badgeText, badgeColor) = when {
                        log.hoursSlept >= 7.0 -> "Optimal" to BrandGreen
                        log.hoursSlept >= 6.0 -> "Fair" to BrandAmber
                        else -> "Short" to BrandRose
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, if (isPinned) BrandAmber.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(BrandIndigo.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Bedtime, contentDescription = "Sleep", tint = BrandIndigo, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", log.hoursSlept)} hrs",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(shape = RoundedCornerShape(6.dp), color = badgeColor.copy(alpha = 0.14f)) {
                                        Text(
                                            text = badgeText,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (isPinned) {
                                        Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = BrandAmber, modifier = Modifier.size(13.dp))
                                    }
                                }
                                Text(
                                    text = "${log.startTime} → ${log.endTime} • ${log.date}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                                if (!log.notes.isNullOrBlank()) {
                                    Text(
                                        text = log.notes,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Sleep log options")
                                }
                                if (menuOpen) {
                                    HealthLogItemOptionsDialog(
                                        title = "${String.format(Locale.US, "%.1f", log.hoursSlept)} hrs (${log.date})",
                                        isPinned = isPinned,
                                        onEdit = { onOpenSheet(HealthSheetRequest.Sleep(editing = log)) },
                                        onTogglePin = { onTogglePin(log.id) },
                                        onDelete = { onDeleteSleep(log.id) },
                                        onDismiss = { menuOpen = false }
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

// ==========================================
// 5. MEDICINE MODULE
// ==========================================

@Composable
fun MedicineModule(
    reminders: List<TabletReminderEntity>,
    onToggleTaken: (TabletReminderEntity, String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onOpenSheet: (HealthSheetRequest) -> Unit
) {
    val today = remember { TrackWiseUtils.getTodayString() }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("all") }

    val scheduledMeds = remember(reminders) { reminders.filter { !it.scheduleType.equals("As Needed", ignoreCase = true) } }
    val takenScheduled = remember(scheduledMeds, today) {
        scheduledMeds.count { parseTabletCompletedDates(it.completedDatesJson).contains(today) }
    }
    val adherenceProgress by animateFloatAsState(
        targetValue = if (scheduledMeds.isEmpty()) 0f else (takenScheduled.toFloat() / scheduledMeds.size.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(500),
        label = "med_adherence"
    )

    val filteredReminders = remember(reminders, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase(Locale.US)
        reminders.filter { rem ->
            val matchesFilter = selectedFilter == "all" || rem.scheduleType.equals(selectedFilter, ignoreCase = true)
            val matchesSearch = q.isEmpty() ||
                rem.tabletName.lowercase(Locale.US).contains(q) ||
                rem.dosage.lowercase(Locale.US).contains(q) ||
                (rem.notes?.lowercase(Locale.US)?.contains(q) == true)
            matchesFilter && matchesSearch
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HealthModuleHeader(
            title = "Medicine & Supplements",
            subtitle = "One-tap daily dose check-offs with clear schedules.",
            accentColor = BrandGreen,
            primaryActionLabel = "Add Med",
            onPrimaryAction = { onOpenSheet(HealthSheetRequest.Medicine()) },
            primaryTestTag = "medicine_add_button"
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, BrandGreen.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "TODAY'S ADHERENCE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandGreen,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = if (scheduledMeds.isEmpty()) "No scheduled doses" else "$takenScheduled of ${scheduledMeds.size} doses taken",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BrandGreen.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (scheduledMeds.isEmpty()) "--" else "${((takenScheduled * 100) / scheduledMeds.size)}%",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            color = BrandGreen,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { adherenceProgress },
                    color = BrandGreen,
                    trackColor = BrandGreen.copy(alpha = 0.14f),
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
        }

        HealthSearchAndFilterBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search medication name, dosage, or instructions...",
            filters = listOf(
                "all" to "All",
                "Daily" to "Daily",
                "Twice Daily" to "Twice Daily",
                "Weekly" to "Weekly",
                "As Needed" to "As Needed"
            ),
            selectedFilter = selectedFilter,
            onFilterSelected = { selectedFilter = it },
            accentColor = BrandGreen,
            testTagPrefix = "medicine"
        )

        if (filteredReminders.isEmpty()) {
            HealthEmptyStateCard(
                icon = Icons.Default.Medication,
                accentColor = BrandGreen,
                title = if (searchQuery.isNotBlank()) "No matching medications" else "No medications added yet",
                subtitle = "Keep prescriptions and supplements organized with one-tap daily check-offs.",
                actionLabel = "Add First Medication",
                onAction = { onOpenSheet(HealthSheetRequest.Medicine()) },
                testTag = "medicine_empty_add"
            )
        } else {
            filteredReminders.forEach { rem ->
                val completedDates = remember(rem.completedDatesJson) { parseTabletCompletedDates(rem.completedDatesJson) }
                val isTakenToday = completedDates.contains(today)
                var menuOpen by remember { mutableStateOf(false) }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isTakenToday) BrandGreen.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(BrandGreen.copy(alpha = if (isTakenToday) 0.2f else 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isTakenToday) Icons.Default.CheckCircle else Icons.Default.Medication,
                                        contentDescription = rem.tabletName,
                                        tint = BrandGreen,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = rem.tabletName,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${rem.dosage} • ${rem.timeOfDay}",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                    )
                                }
                            }
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Medication options")
                                }
                                if (menuOpen) {
                                    HealthLogItemOptionsDialog(
                                        title = rem.tabletName,
                                        showPinOption = false,
                                        onEdit = { onOpenSheet(HealthSheetRequest.Medicine(editing = rem)) },
                                        onDelete = { onDeleteReminder(rem.id) },
                                        onDismiss = { menuOpen = false }
                                    )
                                }
                            }
                        }

                        if (!rem.notes.isNullOrBlank()) {
                            Text(
                                text = rem.notes,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = BrandGreen.copy(alpha = 0.1f)
                                ) {
                                    Text(
                                        text = rem.scheduleType,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandGreen,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ) {
                                    Text(
                                        text = "${completedDates.size} logged",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = { onToggleTaken(rem, today) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isTakenToday) BrandGreen else MaterialTheme.colorScheme.primary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("med_take_toggle_${rem.id}")
                            ) {
                                Icon(
                                    imageVector = if (isTakenToday) Icons.Default.Check else Icons.Default.Done,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isTakenToday) "Taken Today" else "Mark Taken",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 6. SYMPTOMS MODULE
// ==========================================

@Composable
fun SymptomsModule(
    issues: List<HealthIssueLogEntity>,
    pinnedIds: List<String>,
    onTogglePin: (String) -> Unit,
    onToggleResolved: (HealthIssueLogEntity) -> Unit,
    onDeleteIssue: (String) -> Unit,
    onOpenSheet: (HealthSheetRequest) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("all") }

    val activeCount = remember(issues) { issues.count { !it.resolved } }
    val resolvedCount = remember(issues) { issues.count { it.resolved } }

    val groupedIssues = remember(issues, pinnedIds, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase(Locale.US)
        val filtered = issues.filter { issue ->
            val matchesFilter = when (selectedFilter) {
                "active" -> !issue.resolved
                "resolved" -> issue.resolved
                else -> true
            }
            val matchesSearch = q.isEmpty() ||
                issue.issueName.lowercase(Locale.US).contains(q) ||
                issue.severity.lowercase(Locale.US).contains(q) ||
                issue.date.contains(q) ||
                (issue.notes?.lowercase(Locale.US)?.contains(q) == true)
            matchesFilter && matchesSearch
        }
        groupHealthLogsByDate(filtered, pinnedIds, { it.date }, { it.id })
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HealthModuleHeader(
            title = "Symptom Tracker",
            subtitle = "Log symptoms, severity levels, and one-tap recovery resolution.",
            accentColor = BrandAmber,
            primaryActionLabel = "Log Symptom",
            onPrimaryAction = { onOpenSheet(HealthSheetRequest.Symptom()) },
            primaryTestTag = "symptom_add_button"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = BrandAmber.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, BrandAmber.copy(alpha = 0.25f)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("$activeCount", fontSize = 22.sp, fontWeight = FontWeight.Black, color = BrandAmber)
                    Text("Active Symptoms", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                }
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = BrandGreen.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, BrandGreen.copy(alpha = 0.25f)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("$resolvedCount", fontSize = 22.sp, fontWeight = FontWeight.Black, color = BrandGreen)
                    Text("Resolved", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                }
            }
        }

        HealthSearchAndFilterBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search symptoms, severity, or triggers...",
            filters = listOf(
                "all" to "All (${issues.size})",
                "active" to "Active ($activeCount)",
                "resolved" to "Resolved ($resolvedCount)"
            ),
            selectedFilter = selectedFilter,
            onFilterSelected = { selectedFilter = it },
            accentColor = BrandAmber,
            testTagPrefix = "symptoms"
        )

        if (groupedIssues.isEmpty()) {
            HealthEmptyStateCard(
                icon = Icons.Default.HealthAndSafety,
                accentColor = BrandAmber,
                title = if (searchQuery.isNotBlank()) "No matching symptoms" else "Feeling good — no symptoms logged",
                subtitle = "Whenever discomfort pops up, log it here to spot triggers and recovery timelines.",
                actionLabel = "Log a Symptom",
                onAction = { onOpenSheet(HealthSheetRequest.Symptom()) },
                testTag = "symptoms_empty_add"
            )
        } else {
            groupedIssues.forEach { section ->
                HealthDateGroupHeader(title = section.header, count = section.items.size)
                section.items.forEach { issue ->
                    val isPinned = pinnedIds.contains(issue.id)
                    var menuOpen by remember { mutableStateOf(false) }
                    val sevColor = when (issue.severity.lowercase(Locale.US)) {
                        "severe" -> BrandRose
                        "moderate" -> BrandAmber
                        else -> BrandGreen
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isPinned) BrandAmber.copy(alpha = 0.45f)
                            else if (!issue.resolved) sevColor.copy(alpha = 0.28f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = issue.issueName,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textDecoration = if (issue.resolved) TextDecoration.LineThrough else TextDecoration.None,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (issue.resolved) 0.6f else 1f)
                                    )
                                    Surface(shape = RoundedCornerShape(6.dp), color = sevColor.copy(alpha = 0.14f)) {
                                        Text(
                                            text = issue.severity.uppercase(Locale.US),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = sevColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (isPinned) {
                                        Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = BrandAmber, modifier = Modifier.size(13.dp))
                                    }
                                }
                                Box {
                                    IconButton(onClick = { menuOpen = true }) {
                                        Icon(Icons.Default.MoreVert, contentDescription = "Symptom options")
                                    }
                                    if (menuOpen) {
                                        HealthLogItemOptionsDialog(
                                            title = issue.issueName,
                                            isPinned = isPinned,
                                            onEdit = { onOpenSheet(HealthSheetRequest.Symptom(editing = issue)) },
                                            onTogglePin = { onTogglePin(issue.id) },
                                            onDelete = { onDeleteIssue(issue.id) },
                                            onDismiss = { menuOpen = false }
                                        )
                                    }
                                }
                            }

                            if (!issue.notes.isNullOrBlank()) {
                                Text(
                                    text = issue.notes,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = issue.date,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                                )
                                FilledTonalButton(
                                    onClick = { onToggleResolved(issue) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("symptom_resolve_${issue.id}")
                                ) {
                                    Icon(
                                        imageVector = if (issue.resolved) Icons.Default.Replay else Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = if (issue.resolved) MaterialTheme.colorScheme.onSurface else BrandGreen,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (issue.resolved) "Reopen" else "Mark Resolved",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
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

// ==========================================
// 7. PERIOD & CYCLE MODULE (FEMALE PROFILES)
// ==========================================

private data class CyclePredictionSummary(
    val nextPeriodDateStr: String,
    val daysUntilNextPeriod: Int,
    val ovulationDateStr: String,
    val isInFertileWindow: Boolean,
    val avgCycleLength: Int,
    val avgDurationDays: Int
)

private fun computeCyclePrediction(cycles: List<PeriodCycleEntity>): CyclePredictionSummary? {
    val latest = cycles.sortedByDescending { it.startDate }.firstOrNull() ?: return null
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val displaySdf = SimpleDateFormat("MMM d", Locale.US)
        val startDate = sdf.parse(latest.startDate) ?: return null

        val avgCycle = cycles.map { it.cycleLengthDays }.average().toInt().coerceIn(20, 45)
        val avgDuration = cycles.map { it.durationDays }.average().toInt().coerceIn(2, 12)

        val nextCal = Calendar.getInstance().apply {
            time = startDate
            add(Calendar.DAY_OF_YEAR, avgCycle)
        }
        val ovulCal = Calendar.getInstance().apply {
            time = nextCal.time
            add(Calendar.DAY_OF_YEAR, -14)
        }
        val fertileStartCal = Calendar.getInstance().apply {
            time = ovulCal.time
            add(Calendar.DAY_OF_YEAR, -5)
        }
        val fertileEndCal = Calendar.getInstance().apply {
            time = ovulCal.time
            add(Calendar.DAY_OF_YEAR, 1)
        }

        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val diffMillis = nextCal.timeInMillis - todayCal.timeInMillis
        val daysUntil = TimeUnit.MILLISECONDS.toDays(diffMillis).toInt()
        val inFertile = !todayCal.before(fertileStartCal) && !todayCal.after(fertileEndCal)

        CyclePredictionSummary(
            nextPeriodDateStr = displaySdf.format(nextCal.time),
            daysUntilNextPeriod = daysUntil,
            ovulationDateStr = displaySdf.format(ovulCal.time),
            isInFertileWindow = inFertile,
            avgCycleLength = avgCycle,
            avgDurationDays = avgDuration
        )
    } catch (_: Exception) {
        null
    }
}

@Composable
fun PeriodCycleModule(
    cycles: List<PeriodCycleEntity>,
    onDeleteCycle: (String) -> Unit,
    onOpenSheet: (HealthSheetRequest) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val prediction = remember(cycles) { computeCyclePrediction(cycles) }

    val filteredCycles = remember(cycles, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        cycles.sortedByDescending { it.startDate }.filter { c ->
            q.isEmpty() ||
                c.startDate.contains(q) ||
                c.symptoms.lowercase(Locale.US).contains(q) ||
                (c.notes?.lowercase(Locale.US)?.contains(q) == true)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HealthModuleHeader(
            title = "Cycle & Fertility",
            subtitle = "Private on-device period tracking, cycle predictions, and symptoms.",
            accentColor = BrandPink,
            primaryActionLabel = "Log Period",
            onPrimaryAction = { onOpenSheet(HealthSheetRequest.PeriodCycle()) },
            primaryTestTag = "period_add_button"
        )

        if (prediction != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BrandPink.copy(alpha = 0.1f)),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, BrandPink.copy(alpha = 0.28f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "NEXT PERIOD",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandPink,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = when {
                                prediction.daysUntilNextPeriod > 0 -> "In ${prediction.daysUntilNextPeriod} days"
                                prediction.daysUntilNextPeriod == 0 -> "Expected Today"
                                else -> "${-prediction.daysUntilNextPeriod}d overdue"
                            },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Est. ${prediction.nextPeriodDateStr}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (prediction.isInFertileWindow) BrandViolet.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, BrandViolet.copy(alpha = 0.28f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "OVULATION",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandViolet,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = if (prediction.isInFertileWindow) "Fertile Window" else prediction.ovulationDateStr,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Avg ${prediction.avgCycleLength}d cycle • ${prediction.avgDurationDays}d flow",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        HealthSearchAndFilterBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search cycle dates, symptoms, or notes...",
            accentColor = BrandPink,
            testTagPrefix = "period"
        )

        if (filteredCycles.isEmpty()) {
            HealthEmptyStateCard(
                icon = Icons.Default.Favorite,
                accentColor = BrandPink,
                title = if (searchQuery.isNotBlank()) "No matching cycles" else "No cycles logged yet",
                subtitle = "Log your latest cycle start date to unlock private next-period and ovulation estimates.",
                actionLabel = "Log First Cycle",
                onAction = { onOpenSheet(HealthSheetRequest.PeriodCycle()) },
                testTag = "period_empty_add"
            )
        } else {
            filteredCycles.forEach { cycle ->
                var menuOpen by remember { mutableStateOf(false) }
                val symptomList = remember(cycle.symptoms) {
                    cycle.symptoms.split(",").map { it.trim() }.filter { it.isNotBlank() }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, BrandPink.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(BrandPink.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Favorite, contentDescription = null, tint = BrandPink, modifier = Modifier.size(18.dp))
                                }
                                Column {
                                    Text(
                                        text = "Started ${cycle.startDate}",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${cycle.durationDays} days flow • ${cycle.cycleLengthDays}-day cycle",
                                        fontSize = 12.sp,
                                        color = BrandPink,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Cycle options")
                                }
                                if (menuOpen) {
                                    HealthLogItemOptionsDialog(
                                        title = "Cycle (${cycle.startDate})",
                                        showPinOption = false,
                                        onEdit = { onOpenSheet(HealthSheetRequest.PeriodCycle(editing = cycle)) },
                                        onDelete = { onDeleteCycle(cycle.id) },
                                        onDismiss = { menuOpen = false }
                                    )
                                }
                            }
                        }

                        if (symptomList.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                symptomList.forEach { sym ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = BrandPink.copy(alpha = 0.1f)
                                    ) {
                                        Text(
                                            text = sym,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandPink,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (!cycle.notes.isNullOrBlank()) {
                            Text(
                                text = cycle.notes,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }
        }
    }
}
