@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.theme.*
import com.example.utils.TrackWiseUtils
import java.text.SimpleDateFormat
import java.util.*

sealed interface HealthSheetRequest {
    data object EditGoals : HealthSheetRequest
    data class Weight(val editing: WeightEntryEntity? = null) : HealthSheetRequest
    data class Vital(val initialType: String = "blood_sugar", val editing: VitalReadingEntity? = null) : HealthSheetRequest
    data class Exercise(val editing: ExerciseLogEntity? = null) : HealthSheetRequest
    data class Sleep(val editing: SleepLogEntity? = null) : HealthSheetRequest
    data class Symptom(val editing: HealthIssueLogEntity? = null) : HealthSheetRequest
    data class Medicine(val editing: TabletReminderEntity? = null) : HealthSheetRequest
    data class PeriodCycle(val editing: PeriodCycleEntity? = null) : HealthSheetRequest
}

@Composable
private fun HealthModalSheetContainer(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { focusManager.clearFocus() }
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close sheet")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

            content()

            SafeBottomSpacer(extraBottom = 20.dp)
        }
    }
}

// ==========================================
// 1. INLINE HEIGHT & HYDRATION GOALS SHEET
// ==========================================

@Composable
fun HealthGoalsEditSheet(
    currentHeightCm: Double,
    currentWaterGoal: Int,
    onSave: (heightCm: Double?, waterGoal: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var heightInput by remember {
        mutableStateOf(if (currentHeightCm > 0) String.format(Locale.US, "%.1f", currentHeightCm).removeSuffix(".0") else "")
    }
    var waterGoal by remember { mutableStateOf(currentWaterGoal.coerceIn(1, 30)) }
    var showError by remember { mutableStateOf(false) }

    val parsedHeight = heightInput.trim().toDoubleOrNull()
    val heightError = if (heightInput.isNotBlank() && (parsedHeight == null || parsedHeight < 50.0 || parsedHeight > 260.0)) {
        "Enter height between 50 and 260 cm"
    } else null

    HealthModalSheetContainer(
        title = "Health Goals & Profile",
        subtitle = "Adjust height for accurate BMI and set your daily hydration target.",
        icon = Icons.Default.Tune,
        accentColor = BrandViolet,
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = heightInput,
            onValueChange = { heightInput = it },
            label = { Text("Height (cm)") },
            placeholder = { Text("e.g., 172") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = showError && heightError != null,
            supportingText = {
                if (showError && heightError != null) Text(heightError, color = MaterialTheme.colorScheme.error)
                else Text("Used to calculate your BMI gauge automatically.")
            },
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("goals_height_input")
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = BrandCyan.copy(alpha = 0.08f)),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, BrandCyan.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Daily Water Goal",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$waterGoal glasses (~${String.format(Locale.US, "%.1f", waterGoal * 0.25)} L / day)",
                        fontSize = 12.sp,
                        color = BrandCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = { if (waterGoal > 1) waterGoal-- },
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("goals_water_minus")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease water goal")
                    }
                    Text(
                        text = "$waterGoal",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FilledTonalIconButton(
                        onClick = { if (waterGoal < 30) waterGoal++ },
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("goals_water_plus")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Increase water goal")
                    }
                }
            }
        }

        Button(
            onClick = {
                if (heightError != null) {
                    showError = true
                } else {
                    onSave(parsedHeight, waterGoal)
                    onDismiss()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = BrandViolet),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("goals_save_button")
        ) {
            Text("Save Goals", fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

// ==========================================
// 2. WEIGHT LOG SHEET (ADD & EDIT)
// ==========================================

@Composable
fun WeightLogSheet(
    editing: WeightEntryEntity? = null,
    onSaveNew: (weightKg: Double, date: String, notes: String?) -> Unit,
    onSaveEdit: (WeightEntryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var weightInput by remember(editing) { mutableStateOf(editing?.weightKg?.toString() ?: "") }
    var dateInput by remember(editing) { mutableStateOf(editing?.date ?: TrackWiseUtils.getTodayString()) }
    var notesInput by remember(editing) { mutableStateOf(editing?.notes ?: "") }
    var showError by remember { mutableStateOf(false) }

    val parsed = weightInput.trim().toDoubleOrNull()
    val errorText = when {
        weightInput.isBlank() -> "Weight is required"
        parsed == null -> "Enter a valid number"
        parsed < 20.0 || parsed > 300.0 -> "Weight must be between 20 and 300 kg"
        else -> null
    }

    HealthModalSheetContainer(
        title = if (editing == null) "Log Weight" else "Edit Weight Entry",
        subtitle = "Track body weight trends and keep BMI accurate.",
        icon = Icons.Default.MonitorWeight,
        accentColor = BrandViolet,
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = weightInput,
            onValueChange = { weightInput = it },
            label = { Text("Weight (kg) *") },
            placeholder = { Text("e.g., 70.5") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = showError && errorText != null,
            supportingText = {
                if (showError && errorText != null) Text(errorText, color = MaterialTheme.colorScheme.error)
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sheet_weight_input")
        )

        HealthDatePickerField(
            dateStr = dateInput,
            label = "Date",
            onDateSelected = { dateInput = it },
            tintColor = BrandViolet,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = notesInput,
            onValueChange = { notesInput = it },
            label = { Text("Notes (optional)") },
            placeholder = { Text("Morning weigh-in, post-workout...") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (errorText != null || parsed == null) {
                    showError = true
                } else {
                    if (editing != null) {
                        onSaveEdit(
                            editing.copy(
                                weightKg = parsed,
                                date = dateInput,
                                notes = notesInput.ifBlank { null }
                            )
                        )
                    } else {
                        onSaveNew(parsed, dateInput, notesInput.ifBlank { null })
                    }
                    onDismiss()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = BrandViolet),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("sheet_weight_save")
        ) {
            Text(if (editing == null) "Save Weight" else "Update Weight", fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

// ==========================================
// 3. VITAL READING SHEET (SUGAR / BP / WAIST)
// ==========================================

@Composable
fun VitalLogSheet(
    initialType: String = "blood_sugar",
    editing: VitalReadingEntity? = null,
    onSaveNew: (type: String, value: String, context: String?, notes: String?, date: String, time: String) -> Unit,
    onSaveEdit: (VitalReadingEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var vitalType by remember(editing, initialType) { mutableStateOf(editing?.type ?: initialType) }
    var valueInput by remember(editing) { mutableStateOf(editing?.value ?: "") }
    var contextInput by remember(editing, initialType) {
        mutableStateOf(
            editing?.context ?: when (editing?.type ?: initialType) {
                "blood_pressure" -> "resting"
                "waist" -> "inches"
                else -> "fasting"
            }
        )
    }
    var dateInput by remember(editing) { mutableStateOf(editing?.date ?: TrackWiseUtils.getTodayString()) }
    var timeInput by remember(editing) {
        mutableStateOf(
            editing?.time ?: SimpleDateFormat("hh:mm a", Locale.US).format(Date())
        )
    }
    var notesInput by remember(editing) { mutableStateOf(editing?.notes ?: "") }
    var showError by remember { mutableStateOf(false) }

    val valueError: String? = when (vitalType) {
        "blood_sugar" -> {
            val n = valueInput.trim().toDoubleOrNull()
            when {
                valueInput.isBlank() -> "Blood sugar value is required"
                n == null || n < 20.0 || n > 600.0 -> "Enter value between 20 and 600 mg/dL"
                else -> null
            }
        }
        "blood_pressure" -> {
            val parts = valueInput.trim().split("/")
            val sys = parts.getOrNull(0)?.trim()?.toIntOrNull()
            val dia = parts.getOrNull(1)?.trim()?.toIntOrNull()
            when {
                valueInput.isBlank() -> "Blood pressure is required (e.g., 120/80)"
                parts.size != 2 || sys == null || dia == null -> "Use Systolic/Diastolic format (e.g., 120/80)"
                sys !in 60..260 || dia !in 30..160 -> "Enter realistic systolic/diastolic values"
                else -> null
            }
        }
        else -> {
            val n = valueInput.trim().toDoubleOrNull()
            when {
                valueInput.isBlank() -> "Waist measurement is required"
                n == null || n < 15.0 || n > 200.0 -> "Enter a valid measurement"
                else -> null
            }
        }
    }

    val liveEval: ClinicalRangeEval? = remember(vitalType, valueInput, contextInput) {
        when (vitalType) {
            "blood_sugar" -> evaluateBloodSugar(valueInput.trim(), contextInput)
            "blood_pressure" -> evaluateBloodPressure(valueInput.trim())
            else -> null
        }
    }

    HealthModalSheetContainer(
        title = if (editing == null) "Log Vital Reading" else "Edit Vital Reading",
        subtitle = "Blood sugar, blood pressure, or waist measurement with instant range check.",
        icon = Icons.Default.MonitorHeart,
        accentColor = BrandRose,
        onDismiss = onDismiss
    ) {
        if (editing == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "blood_sugar" to "Blood Sugar",
                    "blood_pressure" to "Blood Pressure",
                    "waist" to "Waist"
                ).forEach { (key, label) ->
                    val isSel = vitalType == key
                    FilterChip(
                        selected = isSel,
                        onClick = {
                            vitalType = key
                            valueInput = ""
                            showError = false
                            contextInput = when (key) {
                                "blood_pressure" -> "resting"
                                "waist" -> "inches"
                                else -> "fasting"
                            }
                        },
                        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandRose,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        OutlinedTextField(
            value = valueInput,
            onValueChange = { valueInput = it },
            label = {
                Text(
                    when (vitalType) {
                        "blood_sugar" -> "Blood Sugar (mg/dL) *"
                        "blood_pressure" -> "Blood Pressure (e.g., 120/80) *"
                        else -> "Waist (${if (contextInput == "cm") "cm" else "inches"}) *"
                    }
                )
            },
            placeholder = {
                Text(
                    when (vitalType) {
                        "blood_sugar" -> "e.g., 95"
                        "blood_pressure" -> "e.g., 118/76"
                        else -> if (contextInput == "cm") "e.g., 82.5" else "e.g., 32.5"
                    }
                )
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = if (vitalType == "blood_pressure") KeyboardType.Text else KeyboardType.Decimal
            ),
            isError = showError && valueError != null,
            supportingText = {
                if (showError && valueError != null) Text(valueError, color = MaterialTheme.colorScheme.error)
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sheet_vital_value_input")
        )

        // Context chips
        val contextOptions = when (vitalType) {
            "blood_sugar" -> listOf("fasting" to "Fasting", "post_meal" to "Post-Meal", "random" to "Random")
            "blood_pressure" -> listOf("resting" to "Resting", "morning" to "Morning", "evening" to "Evening", "after_exercise" to "After Exercise")
            else -> listOf("inches" to "Inches (in)", "cm" to "Centimeters (cm)")
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (vitalType == "waist") "Unit" else "Reading Context",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                contextOptions.forEach { (key, label) ->
                    FilterChip(
                        selected = contextInput == key,
                        onClick = { contextInput = key },
                        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandCyan,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        // Live preview range badge
        if (liveEval != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = liveEval.color.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, liveEval.color.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Instant Range: ${liveEval.label}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = liveEval.color
                    )
                    Text(
                        text = liveEval.detail,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HealthDatePickerField(
                dateStr = dateInput,
                label = "Date",
                onDateSelected = { dateInput = it },
                tintColor = BrandRose,
                modifier = Modifier.weight(1f)
            )
            HealthTimePickerField(
                timeStr = timeInput,
                label = "Time",
                onTimeSelected = { timeInput = it },
                tintColor = BrandRose,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = notesInput,
            onValueChange = { notesInput = it },
            label = { Text("Notes (optional)") },
            placeholder = { Text("Before breakfast, seated 5 min...") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (valueError != null) {
                    showError = true
                } else {
                    if (editing != null) {
                        onSaveEdit(
                            editing.copy(
                                value = valueInput.trim(),
                                context = contextInput,
                                date = dateInput,
                                time = timeInput,
                                notes = notesInput.ifBlank { null }
                            )
                        )
                    } else {
                        onSaveNew(vitalType, valueInput.trim(), contextInput, notesInput.ifBlank { null }, dateInput, timeInput)
                    }
                    onDismiss()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = BrandRose),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("sheet_vital_save")
        ) {
            Text(if (editing == null) "Save Vital" else "Update Vital", fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

// ==========================================
// 4. EXERCISE LOG SHEET
// ==========================================

@Composable
fun ExerciseLogSheet(
    editing: ExerciseLogEntity? = null,
    onSaveNew: (type: String, durationMinutes: Int, completed: Boolean, notes: String?, date: String) -> Unit,
    onSaveEdit: (ExerciseLogEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val presets = listOf("Walking", "Running", "Strength", "Yoga", "Cycling", "Swimming", "HIIT", "Stretching")
    var typeInput by remember(editing) { mutableStateOf(editing?.exerciseType ?: "Walking") }
    var durationInput by remember(editing) { mutableStateOf(editing?.durationMinutes?.toString() ?: "30") }
    var dateInput by remember(editing) { mutableStateOf(editing?.date ?: TrackWiseUtils.getTodayString()) }
    var completed by remember(editing) { mutableStateOf(editing?.completed ?: true) }
    var notesInput by remember(editing) { mutableStateOf(editing?.notes ?: "") }
    var showError by remember { mutableStateOf(false) }

    val parsedDuration = durationInput.trim().toIntOrNull()
    val durationError = when {
        durationInput.isBlank() -> "Duration is required"
        parsedDuration == null || parsedDuration <= 0 || parsedDuration > 600 -> "Enter minutes between 1 and 600"
        else -> null
    }

    HealthModalSheetContainer(
        title = if (editing == null) "Log Workout" else "Edit Workout",
        subtitle = "Record active minutes to fuel your wellness score.",
        icon = Icons.Default.DirectionsRun,
        accentColor = BrandOrange,
        onDismiss = onDismiss
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { preset ->
                FilterChip(
                    selected = typeInput.equals(preset, ignoreCase = true),
                    onClick = { typeInput = preset },
                    label = { Text(preset, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BrandOrange,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        OutlinedTextField(
            value = typeInput,
            onValueChange = { typeInput = it },
            label = { Text("Activity Type *") },
            placeholder = { Text("e.g., Brisk Walk, Gym, Tennis") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sheet_exercise_type")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = durationInput,
                onValueChange = { durationInput = it },
                label = { Text("Duration (min) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = showError && durationError != null,
                supportingText = {
                    if (showError && durationError != null) Text(durationError, color = MaterialTheme.colorScheme.error)
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("sheet_exercise_duration")
            )
            HealthDatePickerField(
                dateStr = dateInput,
                label = "Date",
                onDateSelected = { dateInput = it },
                tintColor = BrandOrange,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Mark workout completed",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Switch(
                checked = completed,
                onCheckedChange = { completed = it }
            )
        }

        OutlinedTextField(
            value = notesInput,
            onValueChange = { notesInput = it },
            label = { Text("Notes (optional)") },
            placeholder = { Text("Distance, energy level, sets...") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (typeInput.isBlank() || durationError != null || parsedDuration == null) {
                    showError = true
                } else {
                    if (editing != null) {
                        onSaveEdit(
                            editing.copy(
                                exerciseType = typeInput.trim(),
                                durationMinutes = parsedDuration,
                                completed = completed,
                                date = dateInput,
                                notes = notesInput.ifBlank { null }
                            )
                        )
                    } else {
                        onSaveNew(typeInput.trim(), parsedDuration, completed, notesInput.ifBlank { null }, dateInput)
                    }
                    onDismiss()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = BrandOrange),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("sheet_exercise_save")
        ) {
            Text(if (editing == null) "Save Workout" else "Update Workout", fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

// ==========================================
// 5. SLEEP LOG SHEET
// ==========================================

@Composable
fun SleepLogSheet(
    editing: SleepLogEntity? = null,
    onSaveNew: (hoursSlept: Double, startTime: String, endTime: String, notes: String?, date: String) -> Unit,
    onSaveEdit: (SleepLogEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var startTime by remember(editing) { mutableStateOf(editing?.startTime ?: "11:00 PM") }
    var endTime by remember(editing) { mutableStateOf(editing?.endTime ?: "07:00 AM") }
    var hoursInput by remember(editing) {
        mutableStateOf(
            if (editing != null) String.format(Locale.US, "%.1f", editing.hoursSlept)
            else String.format(Locale.US, "%.1f", calculateHoursDifference("11:00 PM", "07:00 AM"))
        )
    }
    var dateInput by remember(editing) { mutableStateOf(editing?.date ?: TrackWiseUtils.getTodayString()) }
    var notesInput by remember(editing) { mutableStateOf(editing?.notes ?: "") }
    var showError by remember { mutableStateOf(false) }

    val parsedHours = hoursInput.trim().toDoubleOrNull()
    val hoursError = when {
        hoursInput.isBlank() -> "Sleep hours required"
        parsedHours == null || parsedHours <= 0.0 || parsedHours > 24.0 -> "Enter hours between 0.5 and 24"
        else -> null
    }

    HealthModalSheetContainer(
        title = if (editing == null) "Log Sleep" else "Edit Sleep Entry",
        subtitle = "Pick bedtime & wake time — duration calculates automatically.",
        icon = Icons.Default.Bedtime,
        accentColor = BrandIndigo,
        onDismiss = onDismiss
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HealthTimePickerField(
                timeStr = startTime,
                label = "Bedtime",
                onTimeSelected = {
                    startTime = it
                    hoursInput = String.format(Locale.US, "%.1f", calculateHoursDifference(startTime, endTime))
                },
                tintColor = BrandIndigo,
                modifier = Modifier.weight(1f)
            )
            HealthTimePickerField(
                timeStr = endTime,
                label = "Wake Up",
                onTimeSelected = {
                    endTime = it
                    hoursInput = String.format(Locale.US, "%.1f", calculateHoursDifference(startTime, endTime))
                },
                tintColor = BrandIndigo,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = hoursInput,
                onValueChange = { hoursInput = it },
                label = { Text("Total Hours *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = showError && hoursError != null,
                supportingText = {
                    if (showError && hoursError != null) Text(hoursError, color = MaterialTheme.colorScheme.error)
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("sheet_sleep_hours")
            )
            HealthDatePickerField(
                dateStr = dateInput,
                label = "Date",
                onDateSelected = { dateInput = it },
                tintColor = BrandIndigo,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = notesInput,
            onValueChange = { notesInput = it },
            label = { Text("Sleep Quality / Notes (optional)") },
            placeholder = { Text("Deep sleep, woke up refreshed...") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (hoursError != null || parsedHours == null) {
                    showError = true
                } else {
                    if (editing != null) {
                        onSaveEdit(
                            editing.copy(
                                hoursSlept = parsedHours,
                                startTime = startTime,
                                endTime = endTime,
                                date = dateInput,
                                notes = notesInput.ifBlank { null }
                            )
                        )
                    } else {
                        onSaveNew(parsedHours, startTime, endTime, notesInput.ifBlank { null }, dateInput)
                    }
                    onDismiss()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("sheet_sleep_save")
        ) {
            Text(if (editing == null) "Save Sleep" else "Update Sleep", fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

// ==========================================
// 6. SYMPTOM LOG SHEET
// ==========================================

@Composable
fun SymptomLogSheet(
    editing: HealthIssueLogEntity? = null,
    onSaveNew: (issueId: String, issueName: String, severity: String, notes: String?, date: String) -> Unit,
    onSaveEdit: (HealthIssueLogEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val commonSymptoms = listOf("Headache", "Fatigue", "Fever", "Cough", "Back Pain", "Allergy", "Stomach Ache", "Dizziness")
    var symptomName by remember(editing) { mutableStateOf(editing?.issueName ?: "") }
    var severity by remember(editing) { mutableStateOf(editing?.severity ?: "mild") }
    var dateInput by remember(editing) { mutableStateOf(editing?.date ?: TrackWiseUtils.getTodayString()) }
    var notesInput by remember(editing) { mutableStateOf(editing?.notes ?: "") }
    var showError by remember { mutableStateOf(false) }

    HealthModalSheetContainer(
        title = if (editing == null) "Log Symptom" else "Edit Symptom",
        subtitle = "Track discomfort, severity, and recovery progress.",
        icon = Icons.Default.HealthAndSafety,
        accentColor = BrandAmber,
        onDismiss = onDismiss
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            commonSymptoms.forEach { preset ->
                FilterChip(
                    selected = symptomName.equals(preset, ignoreCase = true),
                    onClick = { symptomName = preset },
                    label = { Text(preset, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BrandAmber,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        OutlinedTextField(
            value = symptomName,
            onValueChange = { symptomName = it },
            label = { Text("Symptom Name *") },
            placeholder = { Text("e.g., Migraine, Sore throat") },
            isError = showError && symptomName.isBlank(),
            supportingText = {
                if (showError && symptomName.isBlank()) Text("Symptom name is required", color = MaterialTheme.colorScheme.error)
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sheet_symptom_name")
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Severity",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple("mild", "Mild", BrandGreen),
                    Triple("moderate", "Moderate", BrandAmber),
                    Triple("severe", "Severe", BrandRose)
                ).forEach { (key, label, col) ->
                    FilterChip(
                        selected = severity.equals(key, ignoreCase = true),
                        onClick = { severity = key },
                        label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = col,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        HealthDatePickerField(
            dateStr = dateInput,
            label = "Date",
            onDateSelected = { dateInput = it },
            tintColor = BrandAmber,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = notesInput,
            onValueChange = { notesInput = it },
            label = { Text("Notes / Triggers (optional)") },
            placeholder = { Text("Started after lunch, took rest...") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (symptomName.isBlank()) {
                    showError = true
                } else {
                    if (editing != null) {
                        onSaveEdit(
                            editing.copy(
                                issueName = symptomName.trim(),
                                severity = severity,
                                date = dateInput,
                                notes = notesInput.ifBlank { null }
                            )
                        )
                    } else {
                        val slug = symptomName.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")
                        onSaveNew(slug, symptomName.trim(), severity, notesInput.ifBlank { null }, dateInput)
                    }
                    onDismiss()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = BrandAmber),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("sheet_symptom_save")
        ) {
            Text(if (editing == null) "Save Symptom" else "Update Symptom", fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

// ==========================================
// 7. MEDICINE REMINDER SHEET
// ==========================================

@Composable
fun MedicineLogSheet(
    editing: TabletReminderEntity? = null,
    onSaveNew: (name: String, dosage: String, timeOfDay: String, scheduleType: String, notes: String?) -> Unit,
    onSaveEdit: (TabletReminderEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(editing) { mutableStateOf(editing?.tabletName ?: "") }
    var dosage by remember(editing) { mutableStateOf(editing?.dosage ?: "") }
    var timeOfDay by remember(editing) { mutableStateOf(editing?.timeOfDay ?: "08:00 AM") }
    var scheduleType by remember(editing) { mutableStateOf(editing?.scheduleType ?: "Daily") }
    var notes by remember(editing) { mutableStateOf(editing?.notes ?: "") }
    var showError by remember { mutableStateOf(false) }

    HealthModalSheetContainer(
        title = if (editing == null) "Add Medication" else "Edit Medication",
        subtitle = "Schedule daily tablets or supplements with one-tap check-offs.",
        icon = Icons.Default.Medication,
        accentColor = BrandGreen,
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Medication Name *") },
            placeholder = { Text("e.g., Vitamin D3, Metformin") },
            isError = showError && name.isBlank(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sheet_med_name")
        )

        OutlinedTextField(
            value = dosage,
            onValueChange = { dosage = it },
            label = { Text("Dosage *") },
            placeholder = { Text("e.g., 1 tablet, 500mg, 5 ml") },
            isError = showError && dosage.isBlank(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sheet_med_dosage")
        )

        HealthTimePickerField(
            timeStr = timeOfDay,
            label = "Scheduled Time",
            onTimeSelected = { timeOfDay = it },
            tintColor = BrandGreen,
            modifier = Modifier.fillMaxWidth()
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Schedule",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Daily", "Twice Daily", "Weekly", "As Needed").forEach { sched ->
                    FilterChip(
                        selected = scheduleType.equals(sched, ignoreCase = true),
                        onClick = { scheduleType = sched },
                        label = { Text(sched, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandGreen,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Instructions / Notes (optional)") },
            placeholder = { Text("Take after breakfast with water") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (name.isBlank() || dosage.isBlank()) {
                    showError = true
                } else {
                    if (editing != null) {
                        onSaveEdit(
                            editing.copy(
                                tabletName = name.trim(),
                                dosage = dosage.trim(),
                                timeOfDay = timeOfDay,
                                scheduleType = scheduleType,
                                notes = notes.ifBlank { null }
                            )
                        )
                    } else {
                        onSaveNew(name.trim(), dosage.trim(), timeOfDay, scheduleType, notes.ifBlank { null })
                    }
                    onDismiss()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("sheet_med_save")
        ) {
            Text(if (editing == null) "Save Medication" else "Update Medication", fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

// ==========================================
// 8. PERIOD CYCLE SHEET
// ==========================================

@Composable
fun PeriodCycleSheet(
    editing: PeriodCycleEntity? = null,
    onSaveNew: (startDate: String, durationDays: Int, cycleLengthDays: Int, symptoms: String, notes: String?) -> Unit,
    onSaveEdit: (oldId: String, startDate: String, durationDays: Int, cycleLengthDays: Int, symptoms: String, notes: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val symptomOptions = listOf("Cramps", "Headache", "Fatigue", "Bloating", "Mood Swings", "Backache", "Cravings", "Tender")
    var startDate by remember(editing) { mutableStateOf(editing?.startDate ?: TrackWiseUtils.getTodayString()) }
    var durationStr by remember(editing) { mutableStateOf(editing?.durationDays?.toString() ?: "5") }
    var cycleLengthStr by remember(editing) { mutableStateOf(editing?.cycleLengthDays?.toString() ?: "28") }
    val selectedSymptoms = remember(editing) {
        mutableStateListOf<String>().apply {
            editing?.symptoms?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.let { addAll(it) }
        }
    }
    var notes by remember(editing) { mutableStateOf(editing?.notes ?: "") }
    var showError by remember { mutableStateOf(false) }

    val durInt = durationStr.trim().toIntOrNull()
    val cycInt = cycleLengthStr.trim().toIntOrNull()
    val valid = durInt != null && durInt in 1..15 && cycInt != null && cycInt in 15..60

    HealthModalSheetContainer(
        title = if (editing == null) "Log Period Cycle" else "Edit Period Cycle",
        subtitle = "Private on-device cycle tracking and fertility window predictions.",
        icon = Icons.Default.Favorite,
        accentColor = BrandPink,
        onDismiss = onDismiss
    ) {
        HealthDatePickerField(
            dateStr = startDate,
            label = "Cycle Start Date *",
            onDateSelected = { startDate = it },
            tintColor = BrandPink,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = durationStr,
                onValueChange = { durationStr = it },
                label = { Text("Period Days *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = showError && (durInt == null || durInt !in 1..15),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = cycleLengthStr,
                onValueChange = { cycleLengthStr = it },
                label = { Text("Cycle Length *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = showError && (cycInt == null || cycInt !in 15..60),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Symptoms (optional)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                symptomOptions.forEach { sym ->
                    val isSel = selectedSymptoms.contains(sym)
                    FilterChip(
                        selected = isSel,
                        onClick = {
                            if (isSel) selectedSymptoms.remove(sym) else selectedSymptoms.add(sym)
                        },
                        label = { Text(sym, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandPink,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (optional)") },
            placeholder = { Text("Flow intensity, mood, energy...") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (!valid || durInt == null || cycInt == null) {
                    showError = true
                } else {
                    val symptomsJoined = selectedSymptoms.joinToString(", ")
                    if (editing != null) {
                        onSaveEdit(editing.id, startDate, durInt, cycInt, symptomsJoined, notes.ifBlank { null })
                    } else {
                        onSaveNew(startDate, durInt, cycInt, symptomsJoined, notes.ifBlank { null })
                    }
                    onDismiss()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = BrandPink),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("sheet_period_save")
        ) {
            Text(if (editing == null) "Save Cycle" else "Update Cycle", fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}
