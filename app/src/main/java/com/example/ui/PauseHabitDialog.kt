package com.example.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.HabitEntity
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandViolet
import com.example.utils.TrackWiseUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PauseHabitDialog(
    habit: HabitEntity,
    isCompletedToday: Boolean,
    onDismiss: () -> Unit,
    onConfirmPause: (startDate: String, durationDays: Int) -> Unit,
    onResumeNow: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val todayStr = remember { TrackWiseUtils.getTodayString() }
    val tomorrowStr = remember(todayStr) { TrackWiseUtils.addDaysToDate(todayStr, 1) }
    val existingPause = remember(habit.notes, todayStr) {
        TrackWiseUtils.getActiveOrUpcomingPauseInfo(habit, todayStr)
    }

    var startTomorrow by remember(existingPause, isCompletedToday) {
        mutableStateOf(
            when {
                existingPause != null -> existingPause.isFutureStart
                isCompletedToday -> true
                else -> false
            }
        )
    }
    var daysInput by remember(existingPause) {
        mutableStateOf((existingPause?.remainingDays ?: 3).toString())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val activeStartDate = if (startTomorrow) tomorrowStr else todayStr
    val parsedDays = (daysInput.toIntOrNull() ?: 0).coerceIn(0, 365)
    val effectiveDays = if (parsedDays >= 1) parsedDays else 1
    val endDateStr = remember(activeStartDate, effectiveDays) {
        TrackWiseUtils.addDaysToDate(activeStartDate, effectiveDays - 1)
    }
    val resumeDateStr = remember(activeStartDate, effectiveDays) {
        TrackWiseUtils.addDaysToDate(activeStartDate, effectiveDays)
    }

    val openResumeDatePicker = {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val initialCal = Calendar.getInstance().apply {
            time = try { sdf.parse(resumeDateStr) ?: time } catch (e: Exception) { time }
        }
        val minResumeDateStr = TrackWiseUtils.addDaysToDate(activeStartDate, 1)
        val minCal = Calendar.getInstance().apply {
            time = try { sdf.parse(minResumeDateStr) ?: time } catch (e: Exception) { time }
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val maxResumeDateStr = TrackWiseUtils.addDaysToDate(activeStartDate, 365)
        val maxCal = Calendar.getInstance().apply {
            time = try { sdf.parse(maxResumeDateStr) ?: time } catch (e: Exception) { time }
        }

        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val pickedCal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, dayOfMonth)
                }
                val pickedDateStr = sdf.format(pickedCal.time)
                val diff = TrackWiseUtils.daysBetweenDates(activeStartDate, pickedDateStr).coerceIn(1, 365)
                daysInput = diff.toString()
                validationError = null
            },
            initialCal.get(Calendar.YEAR),
            initialCal.get(Calendar.MONTH),
            initialCal.get(Calendar.DAY_OF_MONTH)
        ).apply {
            datePicker.minDate = minCal.timeInMillis
            datePicker.maxDate = maxCal.timeInMillis
        }.show()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ConfigureEdgeToEdgeDialogWindow()

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .safeTopStatusBarPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("pause_habit_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                        Text(
                            text = if (existingPause != null) "Edit Habit Pause" else "Pause Habit",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.size(48.dp))
                    }
                }

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Habit Identity & Streak Protection Banner
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = BrandViolet.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, BrandViolet.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(BrandViolet.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PauseCircle,
                                    contentDescription = null,
                                    tint = BrandViolet,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = habit.name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (habit.streak > 0) {
                                        "Your ${habit.streak}-day streak stays protected, reminders are muted, and paused days won't count as missed."
                                    } else {
                                        "Reminders will be muted and paused days won't appear in Missed Items."
                                    },
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }

                    // Start Pause Toggle (Today vs Tomorrow)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Start Pause",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val todaySelected = !startTomorrow
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (todaySelected) BrandViolet else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (todaySelected) 1.5.dp else 1.dp,
                                    color = if (todaySelected) BrandViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { startTomorrow = false }
                                    .testTag("pause_start_today_chip")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Today",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (todaySelected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = TrackWiseUtils.formatShortDisplayDate(todayStr),
                                        fontSize = 11.sp,
                                        color = if (todaySelected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                }
                            }

                            val tomorrowSelected = startTomorrow
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (tomorrowSelected) BrandViolet else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (tomorrowSelected) 1.5.dp else 1.dp,
                                    color = if (tomorrowSelected) BrandViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { startTomorrow = true }
                                    .testTag("pause_start_tomorrow_chip")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Tomorrow",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (tomorrowSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = TrackWiseUtils.formatShortDisplayDate(tomorrowStr),
                                        fontSize = 11.sp,
                                        color = if (tomorrowSelected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }
                        if (isCompletedToday) {
                            Text(
                                text = "You already completed this habit today — starting tomorrow keeps today's check-in counted.",
                                fontSize = 11.sp,
                                color = BrandGreen,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Quick Day Presets
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "How many days?",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val quickOptions = listOf(1, 3, 7, 14, 30)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            quickOptions.forEach { days ->
                                val isSelected = parsedDays == days
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        daysInput = days.toString()
                                        validationError = null
                                    },
                                    label = {
                                        Text(
                                            text = if (days == 1) "1 day" else "$days days",
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BrandViolet.copy(alpha = 0.16f),
                                        selectedLabelColor = BrandViolet
                                    ),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("pause_quick_days_$days")
                                )
                            }
                        }
                    }

                    // Custom Days Input
                    OutlinedTextField(
                        value = daysInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(3)
                            daysInput = digits
                            validationError = null
                        },
                        label = { Text("Custom Number of Days (1 - 365)") },
                        placeholder = { Text("Enter days, e.g. 5") },
                        leadingIcon = {
                            Icon(Icons.Default.CalendarViewDay, contentDescription = null, tint = BrandViolet)
                        },
                        suffix = {
                            Text(
                                text = if (parsedDays == 1) "day" else "days",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BrandViolet,
                            focusedLabelColor = BrandViolet
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pause_custom_days_input")
                    )

                    // Calendar Resume Date Picker
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Or Pick Auto-Resume Date",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { openResumeDatePicker() }
                                .testTag("pause_resume_date_picker")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.EventAvailable,
                                        contentDescription = "Pick resume date",
                                        tint = BrandViolet
                                    )
                                    Column {
                                        Text(
                                            text = "Auto-resumes on",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = TrackWiseUtils.formatFullDisplayDate(resumeDateStr),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.EditCalendar,
                                    contentDescription = "Change date",
                                    tint = BrandViolet,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Live Summary Card
                    if (parsedDays >= 1) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = BrandAmber.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, BrandAmber.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = BrandOrange,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Pause Summary",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                val windowText = if (effectiveDays == 1) {
                                    TrackWiseUtils.formatShortDisplayDate(activeStartDate)
                                } else {
                                    "${TrackWiseUtils.formatShortDisplayDate(activeStartDate)} – ${TrackWiseUtils.formatShortDisplayDate(endDateStr)}"
                                }
                                Text(
                                    text = "Paused for $effectiveDays ${if (effectiveDays == 1) "day" else "days"} ($windowText)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Auto-resumes ${TrackWiseUtils.formatShortDisplayDate(resumeDateStr)} • Reminders muted • Streak protected • Skips Missed Items",
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }

                    if (existingPause != null && onResumeNow != null) {
                        OutlinedButton(
                            onClick = onResumeNow,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BrandGreen.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("pause_dialog_resume_now_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Resume Habit Right Now", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (validationError != null) {
                        Text(
                            text = validationError!!,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Bottom Docked Action Bar (16dp above system nav bar & glides above keyboard)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                                .safeBottomActionBarPadding(extraBottom = APP_SAFE_BOTTOM_GAP, liftWithKeyboard = true),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("pause_habit_cancel_button")
                            ) {
                                Text("Cancel", fontWeight = FontWeight.SemiBold)
                            }

                            Button(
                                onClick = {
                                    val days = daysInput.toIntOrNull() ?: 0
                                    if (days < 1 || days > 365) {
                                        validationError = "Please enter a pause duration between 1 and 365 days."
                                        return@Button
                                    }
                                    onConfirmPause(activeStartDate, days)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BrandViolet),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1.5f)
                                    .heightIn(min = 48.dp)
                                    .testTag("pause_habit_confirm_button")
                            ) {
                                Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (existingPause != null) "Update Pause" else "Pause Habit",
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
