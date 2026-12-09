package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import java.util.Locale
import kotlin.math.pow

@Composable
fun HealthScreen(
    viewModel: TrackWiseViewModel,
    modifier: Modifier = Modifier
) {
    val currentUser by viewModel.sessionUser.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()
    val waterLogs by viewModel.waterLogs.collectAsState()
    val weightEntries by viewModel.weightEntries.collectAsState()
    val vitalReadings by viewModel.vitalReadings.collectAsState()
    val exerciseLogs by viewModel.exerciseLogs.collectAsState()
    val healthIssueLogs by viewModel.healthIssueLogs.collectAsState()
    val sleepLogs by viewModel.sleepLogs.collectAsState()
    val tabletReminders by viewModel.tabletReminders.collectAsState()
    val periodCycles by viewModel.periodCycles.collectAsState()
    val pinnedHealthLogIds by viewModel.pinnedHealthLogIds.collectAsState()
    val activeSubTab by viewModel.healthSubTab.collectAsState()

    val isWoman = remember(currentUser, userProfile) {
        val g = (userProfile?.gender ?: currentUser?.gender ?: "").lowercase(Locale.US).trim()
        g == "female" || g == "woman" || g == "women" || g == "girl"
    }

    val availableTabs = remember(isWoman) { getAvailableHealthTabs(isWoman) }
    val currentTab = remember(activeSubTab, availableTabs) {
        availableTabs.find { it.index == activeSubTab } ?: HealthTab.OVERVIEW
    }
    val hydrationConfig by viewModel.hydrationReminderConfig.collectAsState()

    LaunchedEffect(availableTabs, activeSubTab) {
        if (availableTabs.none { it.index == activeSubTab }) {
            viewModel.setHealthSubTab(HealthTab.OVERVIEW.index)
        }
    }

    // Back press on any secondary Health tab returns cleanly to Daily Overview
    BackHandler(enabled = currentTab != HealthTab.OVERVIEW) {
        viewModel.setHealthSubTab(HealthTab.OVERVIEW.index)
    }

    // Active quick-log / edit bottom sheet
    var activeSheet by remember { mutableStateOf<HealthSheetRequest?>(null) }

    // Dynamic BMI & Health Goal metrics
    val heightCm = remember(userProfile, currentUser) {
        val rawHeight = userProfile?.height ?: ""
        val fromProfile = rawHeight.replace("cm", "", ignoreCase = true).trim().toDoubleOrNull()
        fromProfile ?: currentUser?.heightCm ?: 0.0
    }
    val weightKg = remember(weightEntries, userProfile, currentUser) {
        val latest = weightEntries.sortedByDescending { it.date }.firstOrNull()
        val rawWeight = userProfile?.weight ?: ""
        val fromProfile = rawWeight.replace("kg", "", ignoreCase = true).trim().toDoubleOrNull()
        latest?.weightKg ?: fromProfile ?: currentUser?.weightKg ?: 0.0
    }
    val bmi = remember(heightCm, weightKg) {
        if (heightCm > 50.0 && weightKg > 20.0) {
            weightKg / (heightCm / 100.0).pow(2)
        } else 0.0
    }
    val defaultWaterGoal = (currentUser?.waterGoalGlasses ?: 8).coerceIn(1, 30)

    val wellnessSummary = remember(
        waterLogs, defaultWaterGoal, sleepLogs, exerciseLogs, tabletReminders, vitalReadings, weightEntries, healthIssueLogs
    ) {
        computeDailyWellnessSummary(
            waterLogs = waterLogs,
            defaultWaterGoal = defaultWaterGoal,
            sleepLogs = sleepLogs,
            exerciseLogs = exerciseLogs,
            tabletReminders = tabletReminders,
            vitalReadings = vitalReadings,
            weightEntries = weightEntries,
            healthIssueLogs = healthIssueLogs
        )
    }

    val healthTips = remember(bmi, waterLogs, vitalReadings, exerciseLogs, healthIssueLogs, sleepLogs) {
        evaluateHealthTips(
            bmi = bmi,
            waterLogs = waterLogs,
            vitals = vitalReadings,
            exercises = exerciseLogs,
            issues = healthIssueLogs,
            sleepLogs = sleepLogs
        )
    }

    val focusManager = LocalFocusManager.current
    val contentListState = rememberLazyListState()
    val pillRowState = rememberLazyListState()

    LaunchedEffect(contentListState.isScrollInProgress) {
        if (contentListState.isScrollInProgress) {
            focusManager.clearFocus()
        }
    }

    LaunchedEffect(currentTab, availableTabs) {
        val idx = availableTabs.indexOf(currentTab).coerceAtLeast(0)
        pillRowState.animateScrollToItem(idx)
        contentListState.scrollToItem(0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Scrollable Pill Tab Navigation Strip
        Surface(
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyRow(
                state = pillRowState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(availableTabs) { _, tab ->
                    val isSelected = tab == currentTab
                    Surface(
                        onClick = { viewModel.setHealthSubTab(tab.index) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) tab.accent else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) tab.accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .testTag("health_tab_${tab.name.lowercase(Locale.US)}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (isSelected) Color.White else tab.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = tab.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

        // Active Health Module Body
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { focusManager.clearFocus() },
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = contentListState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                when (currentTab) {
                    HealthTab.OVERVIEW -> {
                        item(key = "health_overview") {
                            HealthOverviewDashboard(
                                summary = wellnessSummary,
                                tips = healthTips,
                                bmi = bmi,
                                weightKg = weightKg,
                                heightCm = heightCm,
                                isWoman = isWoman,
                                vitalReadings = vitalReadings,
                                exerciseLogs = exerciseLogs,
                                sleepLogs = sleepLogs,
                                healthIssueLogs = healthIssueLogs,
                                tabletReminders = tabletReminders,
                                periodCycles = periodCycles,
                                onAdjustWater = { delta -> viewModel.adjustWaterLog(delta) },
                                onToggleMedicine = { rem, dateStr -> viewModel.toggleTabletTaken(rem, dateStr) },
                                onOpenSheet = { req -> activeSheet = req },
                                onJumpToTab = { tab -> viewModel.setHealthSubTab(tab.index) },
                                hydrationConfig = hydrationConfig,
                                onUpdateHydrationReminder = { enabled, intervalMins ->
                                    viewModel.updateHydrationReminderConfig(
                                        enabled = enabled,
                                        intervalMinutes = intervalMins
                                    )
                                }
                            )
                        }
                    }

                    HealthTab.VITALS -> {
                        item(key = "health_vitals") {
                            VitalsAndWeightModule(
                                bmi = bmi,
                                weightKg = weightKg,
                                heightCm = heightCm,
                                weightEntries = weightEntries,
                                vitalReadings = vitalReadings,
                                pinnedIds = pinnedHealthLogIds,
                                onTogglePin = { id -> viewModel.togglePinHealthLog(id) },
                                onDeleteWeight = { id -> viewModel.deleteWeightEntry(id) },
                                onDeleteVital = { id -> viewModel.deleteVitalReading(id) },
                                onOpenSheet = { req -> activeSheet = req }
                            )
                        }
                    }

                    HealthTab.EXERCISE -> {
                        item(key = "health_exercise") {
                            ExerciseModule(
                                exerciseLogs = exerciseLogs,
                                pinnedIds = pinnedHealthLogIds,
                                onTogglePin = { id -> viewModel.togglePinHealthLog(id) },
                                onDeleteExercise = { id -> viewModel.deleteExerciseLog(id) },
                                onOpenSheet = { req -> activeSheet = req }
                            )
                        }
                    }

                    HealthTab.SLEEP -> {
                        item(key = "health_sleep") {
                            SleepModule(
                                sleepLogs = sleepLogs,
                                pinnedIds = pinnedHealthLogIds,
                                onTogglePin = { id -> viewModel.togglePinHealthLog(id) },
                                onDeleteSleep = { id -> viewModel.deleteSleepLog(id) },
                                onOpenSheet = { req -> activeSheet = req }
                            )
                        }
                    }

                    HealthTab.MEDICINE -> {
                        item(key = "health_medicine") {
                            MedicineModule(
                                reminders = tabletReminders,
                                onToggleTaken = { rem, dateStr -> viewModel.toggleTabletTaken(rem, dateStr) },
                                onDeleteReminder = { id -> viewModel.deleteTabletReminder(id) },
                                onOpenSheet = { req -> activeSheet = req }
                            )
                        }
                    }

                    HealthTab.SYMPTOMS -> {
                        item(key = "health_symptoms") {
                            SymptomsModule(
                                issues = healthIssueLogs,
                                pinnedIds = pinnedHealthLogIds,
                                onTogglePin = { id -> viewModel.togglePinHealthLog(id) },
                                onToggleResolved = { issue -> viewModel.toggleHealthIssueResolved(issue) },
                                onDeleteIssue = { id -> viewModel.deleteHealthIssueLog(id) },
                                onOpenSheet = { req -> activeSheet = req }
                            )
                        }
                    }

                    HealthTab.TRENDS -> {
                        item(key = "health_trends_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Health Trends & Analytics",
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Compare hydration, weight, sleep, exercise, and vitals over time.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                    )
                                }
                                var showQuickLogMenu by remember { mutableStateOf(false) }
                                Box {
                                    FilledTonalButton(
                                        onClick = { showQuickLogMenu = true },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.testTag("trends_quick_log_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Log health metric", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Log", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    AppThemedDropdownMenu(
                                        expanded = showQuickLogMenu,
                                        onDismissRequest = { showQuickLogMenu = false },
                                        minWidth = 232.dp
                                    ) {
                                        AppThemedDropdownItem(
                                            text = "Water (+1 Glass)",
                                            subtitle = "Quick hydration log",
                                            leadingIcon = AppSectionIcons.Hydration,
                                            leadingIconTint = BrandCyan,
                                            onClick = {
                                                showQuickLogMenu = false
                                                viewModel.adjustWaterLog(1)
                                            }
                                        )
                                        AppThemedDropdownItem(
                                            text = "Log Sleep",
                                            subtitle = "Duration & sleep quality",
                                            leadingIcon = AppSectionIcons.HealthSleep,
                                            leadingIconTint = BrandIndigo,
                                            onClick = {
                                                showQuickLogMenu = false
                                                activeSheet = HealthSheetRequest.Sleep()
                                            }
                                        )
                                        AppThemedDropdownItem(
                                            text = "Log Workout",
                                            subtitle = "Activity & calories burned",
                                            leadingIcon = AppSectionIcons.HealthExercise,
                                            leadingIconTint = BrandOrange,
                                            onClick = {
                                                showQuickLogMenu = false
                                                activeSheet = HealthSheetRequest.Exercise()
                                            }
                                        )
                                        AppThemedDropdownItem(
                                            text = "Log Weight",
                                            subtitle = "Body mass & trend",
                                            leadingIcon = AppSectionIcons.HealthWeight,
                                            leadingIconTint = BrandViolet,
                                            onClick = {
                                                showQuickLogMenu = false
                                                activeSheet = HealthSheetRequest.Weight()
                                            }
                                        )
                                        AppThemedDropdownItem(
                                            text = "Log Vital",
                                            subtitle = "BP, Blood Sugar, or Waist",
                                            leadingIcon = AppSectionIcons.HealthVitals,
                                            leadingIconTint = BrandRose,
                                            onClick = {
                                                showQuickLogMenu = false
                                                activeSheet = HealthSheetRequest.Vital()
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "health_trends_insights") {
                            CollapsibleHealthInsightsBanner(tips = healthTips)
                        }

                        item(key = "health_trends_graph") {
                            UnifiedHealthAnalyticsCard(
                                weightLogs = weightEntries,
                                waterLogs = waterLogs,
                                sleepLogs = sleepLogs,
                                exerciseLogs = exerciseLogs,
                                vitalReadings = vitalReadings,
                                modifier = Modifier.fillMaxWidth(),
                                cardTitle = "Unified Health Trends"
                            )
                        }
                    }

                    HealthTab.CYCLE -> {
                        if (isWoman) {
                            item(key = "health_cycle") {
                                PeriodCycleModule(
                                    cycles = periodCycles,
                                    onDeleteCycle = { id -> viewModel.deletePeriodCycle(id) },
                                    onOpenSheet = { req -> activeSheet = req }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Quick-Log & Edit Bottom Sheets
    when (val req = activeSheet) {
        HealthSheetRequest.EditGoals -> {
            HealthGoalsEditSheet(
                currentHeightCm = heightCm,
                currentWaterGoal = wellnessSummary.waterGoal,
                onSave = { newHeight, newGoal ->
                    viewModel.updateHealthGoals(heightCm = newHeight, waterGoalGlasses = newGoal)
                },
                onDismiss = { activeSheet = null }
            )
        }

        is HealthSheetRequest.Weight -> {
            WeightLogSheet(
                editing = req.editing,
                onSaveNew = { kg, date, notes ->
                    viewModel.logWeight(weight = kg, notes = notes, date = date)
                },
                onSaveEdit = { updated ->
                    viewModel.updateWeightEntry(updated)
                },
                onDismiss = { activeSheet = null }
            )
        }

        is HealthSheetRequest.Vital -> {
            VitalLogSheet(
                initialType = req.initialType,
                editing = req.editing,
                onSaveNew = { type, value, context, notes, date, time ->
                    viewModel.logVital(
                        type = type,
                        value = value,
                        context = context,
                        notes = notes,
                        date = date,
                        time = time
                    )
                },
                onSaveEdit = { updated ->
                    viewModel.updateVitalReading(updated)
                },
                onDismiss = { activeSheet = null }
            )
        }

        is HealthSheetRequest.Exercise -> {
            ExerciseLogSheet(
                editing = req.editing,
                onSaveNew = { type, duration, completed, notes, date ->
                    viewModel.logExercise(
                        type = type,
                        duration = duration,
                        completed = completed,
                        notes = notes,
                        date = date
                    )
                },
                onSaveEdit = { updated ->
                    viewModel.updateExerciseLog(updated)
                },
                onDismiss = { activeSheet = null }
            )
        }

        is HealthSheetRequest.Sleep -> {
            SleepLogSheet(
                editing = req.editing,
                onSaveNew = { hours, startTime, endTime, notes, date ->
                    viewModel.addSleepLog(
                        hoursSlept = hours,
                        startTime = startTime,
                        endTime = endTime,
                        notes = notes,
                        date = date
                    )
                },
                onSaveEdit = { updated ->
                    viewModel.updateSleepLog(updated)
                },
                onDismiss = { activeSheet = null }
            )
        }

        is HealthSheetRequest.Symptom -> {
            SymptomLogSheet(
                editing = req.editing,
                onSaveNew = { issueId, issueName, severity, notes, date ->
                    viewModel.logHealthIssue(
                        issueId = issueId,
                        issueName = issueName,
                        severity = severity,
                        notes = notes,
                        date = date
                    )
                },
                onSaveEdit = { updated ->
                    viewModel.updateHealthIssueLog(updated)
                },
                onDismiss = { activeSheet = null }
            )
        }

        is HealthSheetRequest.Medicine -> {
            MedicineLogSheet(
                editing = req.editing,
                onSaveNew = { name, dosage, timeOfDay, scheduleType, notes ->
                    viewModel.addTabletReminder(
                        tabletName = name,
                        dosage = dosage,
                        timeOfDay = timeOfDay,
                        scheduleType = scheduleType,
                        notes = notes
                    )
                },
                onSaveEdit = { updated ->
                    viewModel.updateTabletReminder(updated)
                },
                onDismiss = { activeSheet = null }
            )
        }

        is HealthSheetRequest.PeriodCycle -> {
            PeriodCycleSheet(
                editing = req.editing,
                onSaveNew = { startDate, durationDays, cycleLengthDays, symptoms, notes ->
                    viewModel.addPeriodCycle(
                        startDate = startDate,
                        durationDays = durationDays,
                        cycleLengthDays = cycleLengthDays,
                        symptoms = symptoms,
                        notes = notes
                    )
                },
                onSaveEdit = { oldId, startDate, durationDays, cycleLengthDays, symptoms, notes ->
                    viewModel.updatePeriodCycle(
                        oldId = oldId,
                        startDate = startDate,
                        durationDays = durationDays,
                        cycleLengthDays = cycleLengthDays,
                        symptoms = symptoms,
                        notes = notes
                    )
                },
                onDismiss = { activeSheet = null }
            )
        }

        null -> Unit
    }
}
