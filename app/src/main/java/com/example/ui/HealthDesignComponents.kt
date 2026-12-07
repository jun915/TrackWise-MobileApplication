package com.example.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.theme.*
import com.example.utils.TrackWiseUtils
import java.text.SimpleDateFormat
import java.util.*

enum class HealthTab(
    val index: Int,
    val label: String,
    val icon: ImageVector,
    val accent: Color
) {
    OVERVIEW(0, "Overview", Icons.Default.Dashboard, BrandViolet),
    VITALS(1, "Vitals & Weight", Icons.Default.MonitorHeart, BrandRose),
    EXERCISE(2, "Exercise", Icons.Default.DirectionsRun, BrandOrange),
    SLEEP(3, "Sleep", Icons.Default.Bedtime, BrandIndigo),
    MEDICINE(4, "Medicine", Icons.Default.Medication, BrandGreen),
    SYMPTOMS(5, "Symptoms", Icons.Default.HealthAndSafety, BrandAmber),
    TRENDS(6, "Trends", Icons.Default.ShowChart, BrandCyan),
    CYCLE(7, "Cycle", Icons.Default.Favorite, BrandPink)
}

fun getAvailableHealthTabs(isWoman: Boolean): List<HealthTab> =
    if (isWoman) HealthTab.entries else HealthTab.entries.filter { it != HealthTab.CYCLE }

data class HealthTip(
    val title: String,
    val message: String,
    val level: String, // "good", "caution", "alert", "info"
    val suggestion: String? = null
)

data class DailyWellnessSummary(
    val score: Int,
    val statusLabel: String,
    val subtitle: String,
    val waterGlasses: Int,
    val waterGoal: Int,
    val todaySleepHours: Double?,
    val todayExerciseMinutes: Int,
    val medsTakenToday: Int,
    val medsTotalToday: Int
)

fun parseTabletCompletedDates(json: String): List<String> {
    return try {
        val arr = org.json.JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                add(arr.getString(i))
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

fun computeDailyWellnessSummary(
    waterLogs: List<WaterLogEntity>,
    defaultWaterGoal: Int,
    sleepLogs: List<SleepLogEntity>,
    exerciseLogs: List<ExerciseLogEntity>,
    tabletReminders: List<TabletReminderEntity>,
    vitalReadings: List<VitalReadingEntity>,
    weightEntries: List<WeightEntryEntity>,
    healthIssueLogs: List<HealthIssueLogEntity>
): DailyWellnessSummary {
    val today = TrackWiseUtils.getTodayString()
    val todayWater = waterLogs.find { it.date == today }
    val glasses = todayWater?.glasses ?: 0
    val goal = (todayWater?.goal ?: defaultWaterGoal).coerceAtLeast(1)

    val todaySleep = sleepLogs.firstOrNull { it.date == today }?.hoursSlept
        ?: sleepLogs.sortedByDescending { it.date }.firstOrNull()?.takeIf { isYesterday(it.date) }?.hoursSlept

    val todayExerciseMin = exerciseLogs
        .filter { it.date == today }
        .sumOf { it.durationMinutes }

    val dailyMeds = tabletReminders.filter { !it.scheduleType.equals("As Needed", ignoreCase = true) }
    val medsTotal = dailyMeds.size
    val medsTaken = dailyMeds.count { parseTabletCompletedDates(it.completedDatesJson).contains(today) }

    val loggedVitalOrWeightToday = vitalReadings.any { it.date == today } || weightEntries.any { it.date == today }
    val unresolvedCount = healthIssueLogs.count { !it.resolved }

    // Score breakdown (max 100)
    val waterPts = ((glasses.toFloat() / goal.toFloat()).coerceIn(0f, 1f) * 25f).toInt()
    val sleepPts = when {
        todaySleep == null -> 0
        todaySleep >= 7.0 -> 25
        todaySleep >= 6.0 -> 18
        else -> 10
    }
    val exercisePts = when {
        todayExerciseMin >= 30 -> 20
        todayExerciseMin >= 15 -> 14
        todayExerciseMin > 0 -> 8
        else -> 0
    }
    val medsPts = if (medsTotal == 0) 15 else ((medsTaken.toFloat() / medsTotal.toFloat()).coerceIn(0f, 1f) * 15f).toInt()
    val checkInPts = when {
        loggedVitalOrWeightToday && unresolvedCount == 0 -> 15
        loggedVitalOrWeightToday -> 10
        unresolvedCount == 0 -> 8
        else -> 4
    }

    val total = (waterPts + sleepPts + exercisePts + medsPts + checkInPts).coerceIn(0, 100)
    val (label, sub) = when {
        total >= 85 -> "Thriving Today" to "Hydration, rest, and daily care are locked in."
        total >= 65 -> "Strong Rhythm" to "Great momentum — finish your remaining check-ins."
        total >= 40 -> "Building Pace" to "A few quick logs will lift your wellness score."
        else -> "Fresh Start" to "Tap a quick action below to kick off today's care."
    }

    return DailyWellnessSummary(
        score = total,
        statusLabel = label,
        subtitle = sub,
        waterGlasses = glasses,
        waterGoal = goal,
        todaySleepHours = todaySleep,
        todayExerciseMinutes = todayExerciseMin,
        medsTakenToday = medsTaken,
        medsTotalToday = medsTotal
    )
}

private fun isYesterday(dateStr: String): Boolean {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -1)
    val yest = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    return dateStr == yest
}

fun evaluateHealthTips(
    bmi: Double,
    waterLogs: List<WaterLogEntity>,
    vitals: List<VitalReadingEntity>,
    exercises: List<ExerciseLogEntity>,
    issues: List<HealthIssueLogEntity>,
    sleepLogs: List<SleepLogEntity> = emptyList()
): List<HealthTip> {
    val tips = mutableListOf<HealthTip>()

    if (bmi > 0.0) {
        when {
            bmi < 18.5 -> tips.add(
                HealthTip(
                    "Underweight BMI (${String.format(Locale.US, "%.1f", bmi)})",
                    "Your BMI is below 18.5. Nutrient-dense meals with lean protein can support steady energy.",
                    "alert",
                    "Consider discussing healthy weight targets with a nutritionist."
                )
            )
            bmi < 25.0 -> tips.add(
                HealthTip(
                    "Healthy BMI Range",
                    "Your weight and height are well balanced at BMI ${String.format(Locale.US, "%.1f", bmi)}.",
                    "good",
                    "Keep up your balanced movement and hydration."
                )
            )
            bmi < 30.0 -> tips.add(
                HealthTip(
                    "Elevated BMI (${String.format(Locale.US, "%.1f", bmi)})",
                    "BMI is in the overweight band (25.0 – 29.9). Consistent brisk walks support heart health.",
                    "caution",
                    "Aim for 20–30 active minutes most days."
                )
            )
            else -> tips.add(
                HealthTip(
                    "High BMI Alert (${String.format(Locale.US, "%.1f", bmi)})",
                    "Your BMI is 30 or above. Small daily activity and nutrition wins build lasting change.",
                    "alert",
                    "Consult a healthcare professional for a tailored plan."
                )
            )
        }
    }

    val todayWater = waterLogs.find { it.date == TrackWiseUtils.getTodayString() }
    if (todayWater != null && todayWater.goal > 0) {
        val ratio = todayWater.glasses.toFloat() / todayWater.goal.toFloat()
        if (ratio < 0.5f) {
            tips.add(
                HealthTip(
                    "Hydration Below Halfway",
                    "You've logged ${todayWater.glasses}/${todayWater.goal} glasses today.",
                    "caution",
                    "Drink a glass of water now to boost focus."
                )
            )
        } else if (todayWater.glasses >= todayWater.goal) {
            tips.add(
                HealthTip(
                    "Daily Hydration Goal Met",
                    "Awesome consistency — you reached ${todayWater.glasses}/${todayWater.goal} glasses today.",
                    "good"
                )
            )
        }
    }

    val latestSugar = vitals.filter { it.type == "blood_sugar" }.sortedByDescending { it.date }.firstOrNull()
    if (latestSugar != null) {
        val valInt = latestSugar.value.toDoubleOrNull()?.toInt()
        if (valInt != null) {
            val isFasting = latestSugar.context.equals("fasting", ignoreCase = true)
            if (isFasting) {
                when {
                    valInt < 70 -> tips.add(HealthTip("Low Fasting Glucose", "Fasting sugar is $valInt mg/dL (below 70).", "alert", "Take fast-acting carbs if symptomatic and recheck."))
                    valInt in 70..99 -> tips.add(HealthTip("Optimal Fasting Glucose", "Fasting blood sugar of $valInt mg/dL is in the ideal range.", "good"))
                    valInt in 100..125 -> tips.add(HealthTip("Elevated Fasting Glucose", "Fasting sugar ($valInt mg/dL) sits in the borderline range.", "caution", "Watch refined carbs and recheck regularly."))
                    else -> tips.add(HealthTip("High Fasting Glucose", "Fasting sugar of $valInt mg/dL is above target.", "alert", "Share your recent readings with your physician."))
                }
            } else {
                when {
                    valInt < 70 -> tips.add(HealthTip("Low Blood Sugar", "Blood sugar reading of $valInt mg/dL is low.", "alert", "Have a quick snack and monitor closely."))
                    valInt <= 140 -> tips.add(HealthTip("Healthy Post-Meal Sugar", "Reading of $valInt mg/dL is within normal range.", "good"))
                    valInt <= 199 -> tips.add(HealthTip("Borderline Post-Meal Sugar", "Reading of $valInt mg/dL is mildly elevated.", "caution", "A 10-minute post-meal walk helps smooth glucose spikes."))
                    else -> tips.add(HealthTip("High Blood Sugar", "Reading of $valInt mg/dL is high.", "alert", "Consult your doctor if elevated readings persist."))
                }
            }
        }
    }

    val latestBp = vitals.filter { it.type == "blood_pressure" }.sortedByDescending { it.date }.firstOrNull()
    if (latestBp != null) {
        val bpEval = evaluateBloodPressure(latestBp.value)
        if (bpEval != null) {
            when (bpEval.bandIndex) {
                0 -> tips.add(HealthTip("Normal Blood Pressure", "Latest reading ${latestBp.value} mmHg is in the normal band.", "good"))
                1 -> tips.add(HealthTip("Elevated Blood Pressure", "Latest reading ${latestBp.value} mmHg is slightly elevated.", "caution", "Prioritize calm breathing, sleep, and lower sodium."))
                else -> tips.add(HealthTip("High Blood Pressure (${bpEval.label})", "Latest reading ${latestBp.value} mmHg needs attention.", "alert", "Rest 5 minutes and re-measure; consult a clinician if repeated."))
            }
        }
    }

    val latestSleep = sleepLogs.sortedByDescending { it.date }.firstOrNull()
    if (latestSleep != null && latestSleep.hoursSlept < 6.0) {
        tips.add(
            HealthTip(
                "Short Sleep Recovery",
                "Last logged sleep was ${String.format(Locale.US, "%.1f", latestSleep.hoursSlept)} hrs.",
                "caution",
                "Aim for an earlier wind-down tonight for 7–8 hours of recovery."
            )
        )
    }

    val unresolvedIssues = issues.filter { !it.resolved }
    if (unresolvedIssues.isNotEmpty()) {
        tips.add(
            HealthTip(
                "${unresolvedIssues.size} Active Symptom${if (unresolvedIssues.size > 1) "s" else ""}",
                "Unresolved symptoms are being tracked in your Symptom Log.",
                "caution",
                "Rest, hydrate, and mark symptoms resolved once they clear."
            )
        )
    }

    return tips
}

// ==========================================
// CLINICAL RANGE EVALUATORS & COLOR GAUGES
// ==========================================

data class ClinicalRangeEval(
    val label: String,
    val detail: String,
    val color: Color,
    val fraction: Float, // 0f..1f position on gauge
    val bandIndex: Int
)

fun evaluateBmiRange(bmi: Double): ClinicalRangeEval {
    val clamped = bmi.coerceIn(14.0, 38.0)
    val fraction = ((clamped - 14.0) / 24.0).toFloat().coerceIn(0f, 1f)
    return when {
        bmi < 18.5 -> ClinicalRangeEval("Underweight", "Target: 18.5 – 24.9", BrandCyan, fraction, 0)
        bmi < 25.0 -> ClinicalRangeEval("Healthy", "Ideal range: 18.5 – 24.9", BrandGreen, fraction, 1)
        bmi < 30.0 -> ClinicalRangeEval("Overweight", "Borderline: 25.0 – 29.9", BrandAmber, fraction, 2)
        else -> ClinicalRangeEval("Obese", "High band: 30.0+", BrandRose, fraction, 3)
    }
}

fun evaluateBloodPressure(value: String): ClinicalRangeEval? {
    val parts = value.split("/")
    val sys = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: return null
    val dia = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 80
    val fraction = ((sys - 90).toFloat() / 80f).coerceIn(0f, 1f)
    return when {
        sys < 120 && dia < 80 -> ClinicalRangeEval("Normal", "Ideal <120 / <80 mmHg", BrandGreen, fraction, 0)
        sys in 120..129 && dia < 80 -> ClinicalRangeEval("Elevated", "120–129 / <80 mmHg", BrandAmber, fraction, 1)
        sys in 130..139 || dia in 80..89 -> ClinicalRangeEval("High • Stage 1", "130–139 or 80–89 mmHg", BrandOrange, fraction, 2)
        else -> ClinicalRangeEval("High • Stage 2", "140+ or 90+ mmHg", BrandRose, fraction, 3)
    }
}

fun evaluateBloodSugar(value: String, context: String?): ClinicalRangeEval? {
    val mg = value.toDoubleOrNull() ?: return null
    val isFasting = context.equals("fasting", ignoreCase = true)
    return if (isFasting) {
        val fraction = ((mg - 50.0) / 130.0).toFloat().coerceIn(0f, 1f)
        when {
            mg < 70 -> ClinicalRangeEval("Low", "Fasting target: 70 – 99 mg/dL", BrandCyan, fraction, 0)
            mg <= 99 -> ClinicalRangeEval("Normal", "Fasting target: 70 – 99 mg/dL", BrandGreen, fraction, 1)
            mg <= 125 -> ClinicalRangeEval("Elevated", "Fasting borderline: 100 – 125", BrandAmber, fraction, 2)
            else -> ClinicalRangeEval("High", "Fasting high: 126+ mg/dL", BrandRose, fraction, 3)
        }
    } else {
        val fraction = ((mg - 50.0) / 190.0).toFloat().coerceIn(0f, 1f)
        when {
            mg < 70 -> ClinicalRangeEval("Low", "Post-meal target: <140 mg/dL", BrandCyan, fraction, 0)
            mg <= 140 -> ClinicalRangeEval("Normal", "Post-meal target: <140 mg/dL", BrandGreen, fraction, 1)
            mg <= 199 -> ClinicalRangeEval("Elevated", "Borderline: 141 – 199 mg/dL", BrandAmber, fraction, 2)
            else -> ClinicalRangeEval("High", "High: 200+ mg/dL", BrandRose, fraction, 3)
        }
    }
}

@Composable
fun RangeSpectrumBar(
    fraction: Float,
    markerColor: Color,
    segmentColors: List<Color>,
    modifier: Modifier = Modifier
) {
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0.02f, 0.98f),
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "range_marker"
    )
    val surfaceBg = MaterialTheme.colorScheme.surface
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(18.dp)
    ) {
        val barHeight = 8.dp.toPx()
        val topY = (size.height - barHeight) / 2f
        val gap = 3.dp.toPx()
        val count = segmentColors.size.coerceAtLeast(1)
        val segWidth = (size.width - gap * (count - 1)) / count
        val radius = CornerRadius(barHeight / 2f, barHeight / 2f)

        segmentColors.forEachIndexed { idx, color ->
            val left = idx * (segWidth + gap)
            drawRoundRect(
                color = color.copy(alpha = 0.85f),
                topLeft = Offset(left, topY),
                size = Size(segWidth, barHeight),
                cornerRadius = radius
            )
        }

        val cx = size.width * animatedFraction
        val cy = size.height / 2f
        drawCircle(color = surfaceBg, radius = 8.dp.toPx(), center = Offset(cx, cy))
        drawCircle(color = markerColor, radius = 5.5.dp.toPx(), center = Offset(cx, cy))
    }
}

@Composable
fun BmiRangeGaugeCard(
    bmi: Double,
    weightKg: Double,
    heightCm: Double,
    onEditGoals: () -> Unit,
    onLogWeight: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasBmi = bmi > 0.0
    val eval = if (hasBmi) evaluateBmiRange(bmi) else null
    val accent = eval?.color ?: BrandViolet

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MonitorWeight,
                            contentDescription = "BMI Indicator",
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "BODY MASS INDEX",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            letterSpacing = 0.8.sp
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (hasBmi) String.format(Locale.US, "%.1f", bmi) else "--",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (eval != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = eval.color.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = eval.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = eval.color,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                FilledTonalIconButton(
                    onClick = onEditGoals,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("bmi_edit_height_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Edit height and water goal",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (hasBmi && eval != null) {
                RangeSpectrumBar(
                    fraction = eval.fraction,
                    markerColor = eval.color,
                    segmentColors = listOf(BrandCyan, BrandGreen, BrandAmber, BrandRose)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${String.format(Locale.US, "%.1f", weightKg)} kg • ${heightCm.toInt()} cm",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                    Text(
                        text = eval.detail,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Add your height & weight to unlock live BMI guidance.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = if (heightCm <= 50.0) onEditGoals else onLogWeight) {
                        Text(if (heightCm <= 50.0) "Set Height" else "Log Weight", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun VitalRangeGaugeMiniCard(
    title: String,
    valueText: String,
    unitText: String,
    eval: ClinicalRangeEval?,
    segmentColors: List<Color>,
    emptyPrompt: String,
    accentColor: Color,
    icon: ImageVector,
    onQuickLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = eval?.color ?: accentColor
    Card(
        onClick = onQuickLog,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, activeColor.copy(alpha = 0.22f)),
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
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = activeColor,
                    modifier = Modifier.size(18.dp)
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Text(
                        text = "+ Log",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }

            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )

            if (eval != null) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = valueText,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = unitText,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                RangeSpectrumBar(
                    fraction = eval.fraction,
                    markerColor = eval.color,
                    segmentColors = segmentColors
                )
            } else {
                Text(
                    text = emptyPrompt,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    lineHeight = 15.sp
                )
            }
        }
    }
}

// ==========================================
// DAILY WELLNESS SCORE HERO
// ==========================================

@Composable
fun DailyWellnessScoreHero(
    summary: DailyWellnessSummary,
    bmi: Double,
    onEditGoals: () -> Unit,
    onJumpToTab: (HealthTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedSweep by animateFloatAsState(
        targetValue = (summary.score / 100f).coerceIn(0f, 1f) * 270f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "wellness_ring"
    )
    val ringColor = when {
        summary.score >= 80 -> BrandGreen
        summary.score >= 55 -> MaterialTheme.colorScheme.primary
        summary.score >= 30 -> BrandAmber
        else -> BrandCyan
    }
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
    val heroBg = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
            MaterialTheme.colorScheme.surface
        )
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(heroBg)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Radial Wellness Score Ring
                Box(
                    modifier = Modifier.size(96.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 10.dp.toPx()
                        val inset = strokePx / 2f
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        drawArc(
                            color = trackColor,
                            startAngle = 135f,
                            sweepAngle = 270f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = 135f,
                            sweepAngle = animatedSweep.coerceAtLeast(6f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${summary.score}",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "SCORE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ringColor,
                            letterSpacing = 0.8.sp
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DAILY WELLNESS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                        Surface(
                            onClick = onEditGoals,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                            modifier = Modifier.testTag("hero_edit_goals_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Edit health goals",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Goals",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Text(
                        text = summary.statusLabel,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = summary.subtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                        lineHeight = 16.sp
                    )
                }
            }

            // 4 Quick-Stat Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroStatChip(
                    label = "Water",
                    value = "${summary.waterGlasses}/${summary.waterGoal}",
                    icon = Icons.Default.WaterDrop,
                    color = BrandCyan,
                    onClick = onEditGoals,
                    modifier = Modifier.weight(1f)
                )
                HeroStatChip(
                    label = "BMI",
                    value = if (bmi > 0) String.format(Locale.US, "%.1f", bmi) else "--",
                    icon = Icons.Default.MonitorWeight,
                    color = BrandViolet,
                    onClick = { onJumpToTab(HealthTab.VITALS) },
                    modifier = Modifier.weight(1f)
                )
                HeroStatChip(
                    label = "Sleep",
                    value = summary.todaySleepHours?.let { "${String.format(Locale.US, "%.1f", it)}h" } ?: "--",
                    icon = Icons.Default.Bedtime,
                    color = BrandIndigo,
                    onClick = { onJumpToTab(HealthTab.SLEEP) },
                    modifier = Modifier.weight(1f)
                )
                HeroStatChip(
                    label = "Meds",
                    value = if (summary.medsTotalToday > 0) "${summary.medsTakenToday}/${summary.medsTotalToday}" else "None",
                    icon = Icons.Default.Medication,
                    color = BrandGreen,
                    onClick = { onJumpToTab(HealthTab.MEDICINE) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroStatChip(
    label: String,
    value: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.22f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                maxLines = 1
            )
        }
    }
}

// ==========================================
// COLLAPSIBLE SMART HEALTH INSIGHTS BANNER
// ==========================================

@Composable
fun CollapsibleHealthInsightsBanner(
    tips: List<HealthTip>,
    modifier: Modifier = Modifier
) {
    if (tips.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }

    val alertCount = tips.count { it.level == "alert" }
    val cautionCount = tips.count { it.level == "caution" }
    val goodCount = tips.count { it.level == "good" }

    val bannerAccent = when {
        alertCount > 0 -> BrandRose
        cautionCount > 0 -> BrandAmber
        else -> BrandGreen
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, bannerAccent.copy(alpha = 0.3f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("health_insights_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(bannerAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                alertCount > 0 -> Icons.Default.Warning
                                cautionCount > 0 -> Icons.Default.TipsAndUpdates
                                else -> Icons.Default.Verified
                            },
                            contentDescription = "Smart Health Insights",
                            tint = bannerAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Smart Health Insights (${tips.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val summaryParts = buildList {
                            if (alertCount > 0) add("$alertCount Alert")
                            if (cautionCount > 0) add("$cautionCount Caution")
                            if (goodCount > 0) add("$goodCount Optimal")
                        }
                        Text(
                            text = summaryParts.joinToString(" • ").ifEmpty { "Tap to view daily wellness notes" },
                            fontSize = 11.sp,
                            color = bannerAccent,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse insights" else "Expand insights",
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                    tips.forEach { tip ->
                        val tipColor = when (tip.level) {
                            "alert" -> BrandRose
                            "caution" -> BrandAmber
                            "good" -> BrandGreen
                            else -> BrandCyan
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = tipColor.copy(alpha = 0.09f),
                            border = BorderStroke(1.dp, tipColor.copy(alpha = 0.22f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = tip.title,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = tipColor
                                )
                                Text(
                                    text = tip.message,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    lineHeight = 16.sp
                                )
                                if (!tip.suggestion.isNullOrBlank()) {
                                    Text(
                                        text = "Tip: ${tip.suggestion}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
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
// DATE GROUPING, SEARCH BAR & EMPTY STATE
// ==========================================

data class DateGroupedHealthSection<T>(
    val header: String,
    val items: List<T>
)

fun <T> groupHealthLogsByDate(
    items: List<T>,
    pinnedIds: List<String>,
    dateSelector: (T) -> String,
    idSelector: (T) -> String
): List<DateGroupedHealthSection<T>> {
    if (items.isEmpty()) return emptyList()
    val today = TrackWiseUtils.getTodayString()
    val cal = Calendar.getInstance()
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    cal.add(Calendar.DAY_OF_YEAR, -1)
    val yesterday = sdf.format(cal.time)
    cal.add(Calendar.DAY_OF_YEAR, -6)
    val weekAgo = sdf.format(cal.time)

    val pinned = items.filter { pinnedIds.contains(idSelector(it)) }.sortedByDescending(dateSelector)
    val unpinned = items.filterNot { pinnedIds.contains(idSelector(it)) }.sortedByDescending(dateSelector)

    val todayItems = mutableListOf<T>()
    val yesterdayItems = mutableListOf<T>()
    val weekItems = mutableListOf<T>()
    val earlierItems = mutableListOf<T>()

    unpinned.forEach { item ->
        val d = dateSelector(item).take(10)
        when {
            d == today -> todayItems.add(item)
            d == yesterday -> yesterdayItems.add(item)
            d >= weekAgo -> weekItems.add(item)
            else -> earlierItems.add(item)
        }
    }

    return buildList {
        if (pinned.isNotEmpty()) add(DateGroupedHealthSection("Pinned", pinned))
        if (todayItems.isNotEmpty()) add(DateGroupedHealthSection("Today", todayItems))
        if (yesterdayItems.isNotEmpty()) add(DateGroupedHealthSection("Yesterday", yesterdayItems))
        if (weekItems.isNotEmpty()) add(DateGroupedHealthSection("This Week", weekItems))
        if (earlierItems.isNotEmpty()) add(DateGroupedHealthSection("Earlier", earlierItems))
    }
}

@Composable
fun HealthSearchAndFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    filters: List<Pair<String, String>> = emptyList(),
    selectedFilter: String = "all",
    onFilterSelected: (String) -> Unit = {},
    accentColor: Color = BrandViolet,
    testTagPrefix: String = "health"
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = placeholder,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search history",
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_search_input")
        )

        if (filters.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(filters) { (key, label) ->
                    val isSel = selectedFilter == key
                    FilterChip(
                        selected = isSel,
                        onClick = { onFilterSelected(key) },
                        label = {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentColor,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("${testTagPrefix}_filter_$key")
                    )
                }
            }
        }
    }
}

@Composable
fun HealthDateGroupHeader(
    title: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(Locale.US),
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
            letterSpacing = 1.sp
        )
        Text(
            text = "$count",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
        )
    }
}

@Composable
fun HealthEmptyStateCard(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    testTag: String = "health_empty_action"
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag(testTag)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(actionLabel, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

// ==========================================
// SHARED OPTIONS MENU, DATE/TIME PICKERS
// ==========================================

@Composable
fun HealthLogItemOptionsDialog(
    title: String,
    isPinned: Boolean = false,
    showPinOption: Boolean = true,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit = {},
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = {
                showDeleteConfirm = false
                onDismiss()
            },
            title = { Text("Delete Entry?", fontWeight = FontWeight.Bold) },
            text = { Text("Remove \"$title\" from your health history? This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete()
                        showDeleteConfirm = false
                        onDismiss()
                    },
                    modifier = Modifier.testTag("health_confirm_delete")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDismiss()
                }) { Text("Cancel") }
            }
        )
    }

    DropdownMenu(
        expanded = !showDeleteConfirm,
        onDismissRequest = onDismiss
    ) {
        DropdownMenuItem(
            text = { Text("Edit Details") },
            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            onClick = {
                onDismiss()
                onEdit()
            }
        )
        if (showPinOption) {
            DropdownMenuItem(
                text = { Text(if (isPinned) "Unpin from Top" else "Pin to Top") },
                leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null, tint = BrandAmber) },
                onClick = {
                    onTogglePin()
                    onDismiss()
                }
            )
        }
        DropdownMenuItem(
            text = { Text("Delete Entry", color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            onClick = { showDeleteConfirm = true }
        )
    }
}

private fun parseTimeHourMinute(timeStr: String?): Pair<Int, Int> {
    if (timeStr.isNullOrBlank()) {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
    }
    val formats = listOf("hh:mm a", "h:mm a", "HH:mm", "H:mm")
    for (fmt in formats) {
        try {
            val d = SimpleDateFormat(fmt, Locale.US).parse(timeStr.trim())
            if (d != null) {
                val c = Calendar.getInstance().apply { time = d }
                return c.get(Calendar.HOUR_OF_DAY) to c.get(Calendar.MINUTE)
            }
        } catch (_: Exception) {
        }
    }
    return 8 to 0
}

fun calculateHoursDifference(start: String, end: String): Double {
    return try {
        val (hStart, mStart) = parseTimeHourMinute(start)
        val (hEnd, mEnd) = parseTimeHourMinute(end)
        var diffMin = (hEnd * 60 + mEnd) - (hStart * 60 + mStart)
        if (diffMin <= 0) diffMin += 24 * 60
        diffMin / 60.0
    } catch (_: Exception) {
        8.0
    }
}

@Composable
fun HealthDatePickerField(
    dateStr: String,
    label: String,
    onDateSelected: (String) -> Unit,
    tintColor: Color = BrandViolet,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cal = remember(dateStr) {
        Calendar.getInstance().apply {
            try {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateStr)?.let { time = it }
            } catch (_: Exception) {
            }
        }
    }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = dateStr,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            leadingIcon = {
                Icon(Icons.Default.CalendarToday, contentDescription = null, tint = tintColor, modifier = Modifier.size(18.dp))
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable {
                    DatePickerDialog(
                        context,
                        { _, year, month, dayOfMonth ->
                            onDateSelected(String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth))
                        },
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH),
                        cal.get(Calendar.DAY_OF_MONTH)
                    ).show()
                }
        )
    }
}

@Composable
fun HealthTimePickerField(
    timeStr: String,
    label: String,
    onTimeSelected: (String) -> Unit,
    tintColor: Color = BrandViolet,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val (initHour, initMinute) = remember(timeStr) { parseTimeHourMinute(timeStr) }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = timeStr,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            leadingIcon = {
                Icon(Icons.Default.AccessTime, contentDescription = null, tint = tintColor, modifier = Modifier.size(18.dp))
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable {
                    TimePickerDialog(
                        context,
                        { _, hourOfDay, minute ->
                            val c = Calendar.getInstance().apply {
                                set(Calendar.HOUR_OF_DAY, hourOfDay)
                                set(Calendar.MINUTE, minute)
                            }
                            val formatted = SimpleDateFormat("hh:mm a", Locale.US).format(c.time)
                            onTimeSelected(formatted)
                        },
                        initHour,
                        initMinute,
                        false
                    ).show()
                }
        )
    }
}
