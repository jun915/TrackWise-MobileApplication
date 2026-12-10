package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.util.TypedValue
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.TasbihZikarStore
import com.example.data.TrackWiseDao
import com.example.data.TrackWiseDatabase
import com.example.data.WaterLogEntity
import com.example.utils.TrackWiseUtils
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class WidgetThemePalette(
    val isDark: Boolean,
    val accentName: String,
    val accent: Int,
    val accentSecondary: Int,
    val accentSoftBg: Int,
    val cardBgRes: Int,
    val tileBgRes: Int,
    val pillBgRes: Int,
    val accentPillRes: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textMuted: Int,
    val divider: Int,
    val ringTrack: Int,
    val emerald: Int = Color.parseColor("#10B981"),
    val rose: Int = Color.parseColor("#F43F5E"),
    val sky: Int = Color.parseColor("#0EA5E9"),
    val amber: Int = Color.parseColor("#F59E0B"),
    val violet: Int = Color.parseColor("#8B5CF6")
)

object TrackWiseWidgetKit {

    const val SESSION_PREFS = "trackwise_session"
    const val SIGNAL_PREFS = "trackwise_achievement_signals"
    const val WIDGET_STATE_PREFS = "trackwise_widget_ui_state"

    const val EXTRA_TARGET_TAB = "target_tab"
    const val EXTRA_TARGET_SUB_TAB = "target_sub_tab"
    const val EXTRA_TARGET_UTILITY_TAB = "target_utility_tab"
    const val EXTRA_QUICK_ACTION = "widget_quick_action"
    const val EXTRA_ZIKAR_ID = "zikar_id"

    const val QUICK_ADD_TASK = "add_task"
    const val QUICK_ADD_HABIT = "add_habit"
    const val QUICK_ADD_EXPENSE = "add_expense"
    const val QUICK_ADD_TRADE = "add_trade"
    const val QUICK_ADD_NOTE = "add_note"
    const val QUICK_ADD_OCCASION = "add_occasion"
    const val QUICK_OPEN_FOCUS = "open_focus_timer"
    const val QUICK_OPEN_TASBIH = "open_tasbih"

    fun resolveTheme(context: Context): WidgetThemePalette {
        val prefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
        val themeMode = prefs.getString("saved_theme_mode", "light") ?: "light"
        val isDark = when (themeMode.lowercase(Locale.US)) {
            "dark" -> true
            "light" -> false
            "auto" -> {
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                hour < 6 || hour >= 18
            }
            else -> {
                val nightMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                nightMode == Configuration.UI_MODE_NIGHT_YES
            }
        }

        val accentName = prefs.getString("saved_theme_accent", "Default Violet") ?: "Default Violet"
        val (accent, secondary, pillRes) = when (accentName) {
            "Ocean Blue", "Ocean Slate" -> Triple(Color.parseColor("#0EA5E9"), Color.parseColor("#6366F1"), R.drawable.widget_accent_ocean)
            "Forest Green", "Emerald Forest" -> Triple(Color.parseColor("#10B981"), Color.parseColor("#14B8A6"), R.drawable.widget_accent_forest)
            "Sunset Orange", "Sunset Terracotta" -> Triple(Color.parseColor("#F97316"), Color.parseColor("#F59E0B"), R.drawable.widget_accent_sunset)
            "Crimson Red", "Crimson Velvet" -> Triple(Color.parseColor("#EF4444"), Color.parseColor("#EC4899"), R.drawable.widget_accent_crimson)
            "Midnight Indigo" -> Triple(Color.parseColor("#4F46E5"), Color.parseColor("#38BDF8"), R.drawable.widget_accent_ocean)
            "Golden Amber" -> Triple(Color.parseColor("#D97706"), Color.parseColor("#F59E0B"), R.drawable.widget_accent_sunset)
            "Rose Quartz" -> Triple(Color.parseColor("#DB2777"), Color.parseColor("#F43F5E"), R.drawable.widget_accent_crimson)
            else -> Triple(Color.parseColor("#7C3AED"), Color.parseColor("#0EA5E9"), R.drawable.widget_accent_violet)
        }

        val accentSoft = adjustAlpha(accent, if (isDark) 0.24f else 0.14f)
        return WidgetThemePalette(
            isDark = isDark,
            accentName = accentName,
            accent = accent,
            accentSecondary = secondary,
            accentSoftBg = accentSoft,
            cardBgRes = if (isDark) R.drawable.widget_background_dark else R.drawable.widget_background_light,
            tileBgRes = if (isDark) R.drawable.widget_tile_dark else R.drawable.widget_tile_light,
            pillBgRes = if (isDark) R.drawable.widget_pill_dark else R.drawable.widget_pill_light,
            accentPillRes = pillRes,
            textPrimary = if (isDark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A"),
            textSecondary = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B"),
            textMuted = if (isDark) Color.parseColor("#64748B") else Color.parseColor("#94A3B8"),
            divider = if (isDark) Color.parseColor("#273549") else Color.parseColor("#E2E8F0"),
            ringTrack = if (isDark) Color.parseColor("#334155") else Color.parseColor("#E2E8F0")
        )
    }

    /**
     * Resolves a safe widget font scale combining Android system accessibility fontScale
     * and TrackWise's in-app Text Size preset, gently capped to [0.90f..1.18f] so
     * Home Screen widgets scale for readability without ever clipping inside launcher bounds.
     */
    fun resolveSafeWidgetFontScale(context: Context): Float {
        val systemScale = context.resources.configuration.fontScale.coerceAtLeast(0.85f)
        val prefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
        val preset = prefs.getString("app_font_size", "Standard") ?: "Standard"
        val appFactor = when (preset.trim().lowercase(Locale.US)) {
            "small" -> 0.92f
            "large" -> 1.08f
            "extra large", "xlarge" -> 1.14f
            "huge" -> 1.18f
            else -> 1.0f
        }
        return (systemScale * appFactor).coerceIn(0.90f, 1.18f)
    }

    /**
     * Applies capped DP-based text sizes to RemoteViews TextViews so extreme system font scales
     * (e.g. 150%-200%) stay crisp and unclipped across API 24-36.
     */
    fun applySafeTextSizes(context: Context, views: RemoteViews, vararg idToBaseSp: Pair<Int, Float>) {
        val scale = resolveSafeWidgetFontScale(context)
        for ((viewId, baseSp) in idToBaseSp) {
            views.setTextViewTextSize(viewId, TypedValue.COMPLEX_UNIT_DIP, baseSp * scale)
        }
    }

    suspend fun resolveActiveUserId(context: Context, dao: TrackWiseDao): String {
        val prefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
        val saved = prefs.getString("saved_user_id", null)
        if (!saved.isNullOrBlank()) return saved
        return dao.getAllUsers().firstOrNull()?.id ?: "guest"
    }

    fun formatCurrencyCompact(amount: Double, symbol: String = "₹", includeSign: Boolean = false): String {
        val sign = when {
            amount < 0 -> "-"
            includeSign && amount > 0 -> "+"
            else -> ""
        }
        val a = abs(amount)
        return when {
            a >= 10_000_000.0 -> String.format(Locale.US, "%s%s%.1fCr", sign, symbol, a / 10_000_000.0)
            a >= 100_000.0 -> String.format(Locale.US, "%s%s%.1fL", sign, symbol, a / 100_000.0)
            a >= 10_000.0 -> String.format(Locale.US, "%s%s%.1fk", sign, symbol, a / 1_000.0)
            else -> String.format(Locale.US, "%s%s%,d", sign, symbol, a.roundToInt())
        }
    }

    fun adjustAlpha(color: Int, factor: Float): Int {
        val alpha = (255 * factor).roundToInt().coerceIn(0, 255)
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    fun createDeepLinkPendingIntent(
        context: Context,
        requestCode: Int,
        targetTab: String,
        targetSubTab: Int = -1,
        targetUtilityTab: Int = -1,
        quickAction: String? = null,
        zikarId: String? = null
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_TARGET_TAB, targetTab)
            if (targetSubTab != -1) putExtra(EXTRA_TARGET_SUB_TAB, targetSubTab)
            if (targetUtilityTab != -1) putExtra(EXTRA_TARGET_UTILITY_TAB, targetUtilityTab)
            if (!quickAction.isNullOrBlank()) putExtra(EXTRA_QUICK_ACTION, quickAction)
            if (!zikarId.isNullOrBlank()) putExtra(EXTRA_ZIKAR_ID, zikarId)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getActivity(context, requestCode, intent, flags)
    }

    fun createBroadcastPendingIntent(
        context: Context,
        receiverClass: Class<out AppWidgetProvider>,
        action: String,
        requestCode: Int,
        extras: (Intent.() -> Unit)? = null
    ): PendingIntent {
        val intent = Intent(context, receiverClass).apply {
            this.action = action
            extras?.invoke(this)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getBroadcast(context, requestCode, intent, flags)
    }

    // --- Interactive Home Screen Data Mutations ---

    suspend fun toggleTaskCompleted(context: Context, taskId: String) {
        val dao = TrackWiseDatabase.getDatabase(context).trackWiseDao()
        val userId = resolveActiveUserId(context, dao)
        val task = dao.getTasksForUser(userId).find { it.id == taskId } ?: return
        val newCompleted = !task.completed
        val completedAt = if (newCompleted) {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        } else {
            null
        }
        dao.insertTask(task.copy(completed = newCompleted, completedAt = completedAt))
    }

    suspend fun toggleHabitCompletedToday(context: Context, habitId: String) {
        val dao = TrackWiseDatabase.getDatabase(context).trackWiseDao()
        val userId = resolveActiveUserId(context, dao)
        val habit = dao.getHabitsForUser(userId).find { it.id == habitId } ?: return
        val today = TrackWiseUtils.getTodayString()
        val dates = mutableListOf<String>()
        try {
            val arr = JSONArray(habit.daysCompletedJson)
            for (i in 0 until arr.length()) {
                val d = arr.optString(i, "")
                if (d.isNotBlank()) dates.add(d)
            }
        } catch (_: Exception) {
        }
        if (dates.contains(today)) {
            dates.removeAll { it == today }
        } else {
            dates.add(today)
        }
        val sortedUnique = dates.distinct().sorted()
        val newArr = JSONArray()
        sortedUnique.forEach { newArr.put(it) }

        // Recalculate consecutive streak ending today or yesterday
        val streak = computeHabitStreak(sortedUnique, today)
        val maxStreak = maxOf(habit.maxStreak, streak)
        dao.insertHabit(
            habit.copy(
                daysCompletedJson = newArr.toString(),
                streak = streak,
                maxStreak = maxStreak
            )
        )
    }

    private fun computeHabitStreak(sortedDates: List<String>, today: String): Int {
        if (sortedDates.isEmpty()) return 0
        val set = sortedDates.toSet()
        val cal = Calendar.getInstance()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        if (!set.contains(today)) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        var count = 0
        while (count < 3650) {
            val d = fmt.format(cal.time)
            if (set.contains(d)) {
                count++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return count
    }

    suspend fun adjustWaterToday(context: Context, delta: Int) {
        val dao = TrackWiseDatabase.getDatabase(context).trackWiseDao()
        val userId = resolveActiveUserId(context, dao)
        val today = TrackWiseUtils.getTodayString()
        val existing = dao.getWaterLogForDate(userId, today)
        val userGoal = dao.getUserById(userId)?.waterGoalGlasses?.coerceAtLeast(1) ?: 8
        val currentGlasses = existing?.glasses ?: 0
        val updatedGlasses = (currentGlasses + delta).coerceIn(0, 24)
        val entity = existing?.copy(glasses = updatedGlasses) ?: WaterLogEntity(
            id = "${userId}_$today",
            userId = userId,
            date = today,
            glasses = updatedGlasses,
            goal = userGoal
        )
        dao.insertWaterLog(entity)
    }

    suspend fun markMedicineTakenToday(context: Context, reminderId: String) {
        val dao = TrackWiseDatabase.getDatabase(context).trackWiseDao()
        val userId = resolveActiveUserId(context, dao)
        val all = dao.getTabletRemindersForUserFlow(userId).first()
        val target = all.find { it.id == reminderId } ?: return
        val today = TrackWiseUtils.getTodayString()
        val dates = mutableListOf<String>()
        try {
            val arr = JSONArray(target.completedDatesJson)
            for (i in 0 until arr.length()) {
                val d = arr.optString(i, "")
                if (d.isNotBlank()) dates.add(d)
            }
        } catch (_: Exception) {
        }
        if (!dates.contains(today)) {
            dates.add(today)
        }
        val arr = JSONArray()
        dates.distinct().takeLast(90).forEach { arr.put(it) }
        dao.insertTabletReminder(target.copy(completedDatesJson = arr.toString()))
    }

    suspend fun incrementActiveTasbih(context: Context) {
        val dao = TrackWiseDatabase.getDatabase(context).trackWiseDao()
        val userId = resolveActiveUserId(context, dao)
        val today = TrackWiseUtils.getTodayString()
        val items = TasbihZikarStore.loadZikars(context, today)
        if (items.isEmpty()) return
        val selectedId = TasbihZikarStore.loadSelectedZikarId(context)
        val idx = items.indexOfFirst { it.id == selectedId }.takeIf { it >= 0 } ?: 0
        val current = items[idx]
        val safeTarget = current.targetCount.coerceAtLeast(1)
        val periodKey = TasbihZikarStore.getCurrentPeriodKey(current, today)
        val nextCount = if (current.currentCount >= safeTarget) 1 else current.currentCount + 1
        val reachedTarget = nextCount == safeTarget
        val updatedCompleted = if (reachedTarget && !current.completedPeriodKeys.contains(periodKey)) {
            current.completedPeriodKeys + periodKey
        } else {
            current.completedPeriodKeys
        }
        val updatedList = items.toMutableList()
        updatedList[idx] = current.copy(
            currentCount = nextCount,
            lastPeriodKey = periodKey,
            completedPeriodKeys = updatedCompleted
        )
        TasbihZikarStore.saveZikars(context, updatedList)
        TasbihZikarStore.saveSelectedZikarId(context, current.id)

        // Sync with Analytics daily tasbih telemetry
        val signalPrefs = context.getSharedPreferences(SIGNAL_PREFS, Context.MODE_PRIVATE)
        val dailyObj = try {
            val raw = signalPrefs.getString("tasbih_daily_taps_json_$userId", "") ?: ""
            if (raw.isNotBlank()) JSONObject(raw) else JSONObject()
        } catch (_: Exception) {
            JSONObject()
        }
        dailyObj.put(today, dailyObj.optInt(today, 0) + 1)
        val editor = signalPrefs.edit()
            .putInt("tasbih_taps_$userId", signalPrefs.getInt("tasbih_taps_$userId", 0) + 1)
            .putString("tasbih_daily_taps_json_$userId", dailyObj.toString())
        if (reachedTarget) {
            editor.putInt("tasbih_targets_$userId", signalPrefs.getInt("tasbih_targets_$userId", 0) + 1)
        }
        editor.apply()
    }

    fun cycleSelectedTasbih(context: Context, step: Int) {
        val today = TrackWiseUtils.getTodayString()
        val items = TasbihZikarStore.loadZikars(context, today)
        if (items.isEmpty()) return
        val selectedId = TasbihZikarStore.loadSelectedZikarId(context)
        val currentIdx = items.indexOfFirst { it.id == selectedId }.takeIf { it >= 0 } ?: 0
        val nextIdx = ((currentIdx + step) % items.size + items.size) % items.size
        TasbihZikarStore.saveSelectedZikarId(context, items[nextIdx].id)
    }

    fun readTodayFocusStats(context: Context, userId: String): Pair<Int, Int> {
        val today = TrackWiseUtils.getTodayString()
        val prefs = context.getSharedPreferences(SIGNAL_PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString("focus_history_json_$userId", "") ?: ""
        if (raw.isBlank()) return 0 to 0
        return try {
            val arr = JSONArray(raw)
            var mins = 0
            var count = 0
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (obj.optString("d", "") == today) {
                    val m = obj.optInt("m", 0)
                    if (m > 0) {
                        mins += m
                        count++
                    }
                }
            }
            mins to count
        } catch (_: Exception) {
            0 to 0
        }
    }

    fun readLast7DaysFocusMinutes(context: Context, userId: String): List<Pair<String, Int>> {
        val prefs = context.getSharedPreferences(SIGNAL_PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString("focus_history_json_$userId", "") ?: ""
        val byDate = mutableMapOf<String, Int>()
        if (raw.isNotBlank()) {
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val d = obj.optString("d", "")
                    val m = obj.optInt("m", 0)
                    if (d.isNotBlank() && m > 0) {
                        byDate[d] = (byDate[d] ?: 0) + m
                    }
                }
            } catch (_: Exception) {
            }
        }
        val dayLabels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return (6 downTo 0).map { offset ->
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            val key = fmt.format(cal.time)
            val lbl = dayLabels[(cal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
            lbl to (byDate[key] ?: 0)
        }
    }

    fun readTodayTasbihTaps(context: Context, userId: String): Int {
        val today = TrackWiseUtils.getTodayString()
        val prefs = context.getSharedPreferences(SIGNAL_PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString("tasbih_daily_taps_json_$userId", "") ?: ""
        if (raw.isBlank()) return 0
        return try {
            JSONObject(raw).optInt(today, 0)
        } catch (_: Exception) {
            0
        }
    }
}

object TrackWiseWidgetUpdater {
    private val allProviders: List<Class<out AppWidgetProvider>> = listOf(
        TrackWiseWidgetProvider::class.java,
        TrackWiseAnalyticsWidgetProvider::class.java,
        TasksHabitsWidgetProvider::class.java,
        HydrationHealthWidgetProvider::class.java,
        FinanceStocksWidgetProvider::class.java,
        OccasionsNotesWidgetProvider::class.java,
        TasbihFocusWidgetProvider::class.java
    )

    fun refreshAllWidgets(context: Context) {
        try {
            val manager = AppWidgetManager.getInstance(context)
            allProviders.forEach { providerClass ->
                val ids = manager.getAppWidgetIds(ComponentName(context, providerClass))
                if (ids != null && ids.isNotEmpty()) {
                    val intent = Intent(context, providerClass).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    context.sendBroadcast(intent)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

object TrackWiseWidgetGraphics {

    fun drawProgressRing(
        progress: Float,
        centerText: String,
        subText: String? = null,
        ringColor: Int,
        trackColor: Int,
        textColor: Int,
        subTextColor: Int,
        sizePx: Int = 180,
        strokePx: Float = 16f
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pad = strokePx / 2f + 6f
        val oval = RectF(pad, pad, sizePx - pad, sizePx - pad)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = trackColor
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(oval, 0f, 360f, false, trackPaint)

        val clamped = progress.coerceIn(0f, 1f)
        if (clamped > 0.005f) {
            val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ringColor
                style = Paint.Style.STROKE
                strokeWidth = strokePx
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawArc(oval, -90f, clamped * 360f, false, sweepPaint)
        }

        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = if (centerText.length > 4) sizePx * 0.20f else sizePx * 0.25f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        if (subText.isNullOrBlank()) {
            val baseline = cy - (mainPaint.descent() + mainPaint.ascent()) / 2f
            canvas.drawText(centerText, cx, baseline, mainPaint)
        } else {
            canvas.drawText(centerText, cx, cy + sizePx * 0.02f, mainPaint)
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = subTextColor
                textSize = sizePx * 0.13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(subText, cx, cy + sizePx * 0.20f, subPaint)
        }

        return bitmap
    }

    fun drawStackedBar(
        segments: List<Pair<Float, Int>>,
        trackColor: Int,
        widthPx: Int = 520,
        heightPx: Int = 24
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = heightPx / 2f

        val clipPath = Path().apply {
            addRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), radius, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackColor }
        canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), bgPaint)

        val total = segments.sumOf { it.first.coerceAtLeast(0f).toDouble() }.toFloat()
        if (total > 0f) {
            var left = 0f
            val segPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            segments.forEachIndexed { index, (value, color) ->
                if (value > 0f) {
                    val segWidth = (value / total) * widthPx
                    segPaint.color = color
                    val gap = if (index < segments.lastIndex) 4f else 0f
                    canvas.drawRect(left, 0f, (left + segWidth - gap).coerceAtLeast(left), heightPx.toFloat(), segPaint)
                    left += segWidth
                }
            }
        }
        canvas.restore()
        return bitmap
    }

    fun drawCheckbox(
        checked: Boolean,
        accentColor: Int,
        borderColor: Int,
        sizePx: Int = 64
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val r = sizePx * 0.39f

        if (checked) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                style = Paint.Style.FILL
            }
            canvas.drawCircle(cx, cy, r, fillPaint)

            val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = sizePx * 0.10f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val p = Path().apply {
                moveTo(cx - r * 0.42f, cy + r * 0.02f)
                lineTo(cx - r * 0.10f, cy + r * 0.34f)
                lineTo(cx + r * 0.46f, cy - r * 0.30f)
            }
            canvas.drawPath(p, checkPaint)
        } else {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = borderColor
                style = Paint.Style.STROKE
                strokeWidth = sizePx * 0.08f
            }
            canvas.drawCircle(cx, cy, r, strokePaint)
        }
        return bitmap
    }

    /**
     * Draws a crisp modern rounded-square vector-style icon badge for widget headers.
     * Kinds: "overview", "analytics", "checklist", "hydration", "finance", "occasions", "tasbih", "refresh"
     */
    fun drawHeaderBadge(
        kind: String,
        bgColor: Int,
        fgColor: Int,
        sizePx: Int = 72
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        val corner = sizePx * 0.28f
        canvas.drawRoundRect(RectF(2f, 2f, sizePx - 2f, sizePx - 2f), corner, corner, bgPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.08f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            style = Paint.Style.FILL
        }

        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val u = sizePx / 24f

        when (kind) {
            "overview" -> {
                // 4-tile bento grid
                val r = 2.4f * u
                canvas.drawRoundRect(RectF(5.5f * u, 5.5f * u, 11f * u, 11f * u), r, r, fillPaint)
                canvas.drawRoundRect(RectF(13f * u, 5.5f * u, 18.5f * u, 11f * u), r, r, strokePaint)
                canvas.drawRoundRect(RectF(5.5f * u, 13f * u, 11f * u, 18.5f * u), r, r, strokePaint)
                canvas.drawRoundRect(RectF(13f * u, 13f * u, 18.5f * u, 18.5f * u), r, r, fillPaint)
            }
            "analytics" -> {
                // Ascending bar chart
                canvas.drawRoundRect(RectF(5.5f * u, 13f * u, 8.8f * u, 18.5f * u), 1.4f * u, 1.4f * u, fillPaint)
                canvas.drawRoundRect(RectF(10.3f * u, 9.5f * u, 13.6f * u, 18.5f * u), 1.4f * u, 1.4f * u, fillPaint)
                canvas.drawRoundRect(RectF(15.1f * u, 5.8f * u, 18.4f * u, 18.5f * u), 1.4f * u, 1.4f * u, fillPaint)
            }
            "checklist" -> {
                val p = Path().apply {
                    moveTo(6.5f * u, 12.2f * u)
                    lineTo(10.2f * u, 15.8f * u)
                    lineTo(17.8f * u, 8.2f * u)
                }
                canvas.drawPath(p, strokePaint)
            }
            "hydration" -> {
                // Water droplet
                val p = Path().apply {
                    moveTo(cx, 5.5f * u)
                    cubicTo(16.5f * u, 11f * u, 18f * u, 14.5f * u, cx, 18.5f * u)
                    cubicTo(6f * u, 14.5f * u, 7.5f * u, 11f * u, cx, 5.5f * u)
                    close()
                }
                canvas.drawPath(p, fillPaint)
            }
            "finance" -> {
                // Rising trend line with dot
                val p = Path().apply {
                    moveTo(5.5f * u, 16.5f * u)
                    lineTo(10f * u, 12f * u)
                    lineTo(13.2f * u, 14.5f * u)
                    lineTo(18.5f * u, 7.5f * u)
                }
                canvas.drawPath(p, strokePaint)
                canvas.drawCircle(18.5f * u, 7.5f * u, 2f * u, fillPaint)
            }
            "occasions" -> {
                // Calendar frame with star/dot
                canvas.drawRoundRect(RectF(5.5f * u, 7.5f * u, 18.5f * u, 18.5f * u), 2.2f * u, 2.2f * u, strokePaint)
                canvas.drawLine(9f * u, 5.5f * u, 9f * u, 8.5f * u, strokePaint)
                canvas.drawLine(15f * u, 5.5f * u, 15f * u, 8.5f * u, strokePaint)
                canvas.drawCircle(cx, 13.5f * u, 2.2f * u, fillPaint)
            }
            "tasbih" -> {
                // Circular prayer beads ring
                val ringR = 5.8f * u
                for (i in 0 until 8) {
                    val angle = Math.toRadians((i * 45).toDouble())
                    val bx = cx + (cos(angle) * ringR).toFloat()
                    val by = cy + (sin(angle) * ringR).toFloat()
                    canvas.drawCircle(bx, by, 1.55f * u, fillPaint)
                }
            }
            "refresh" -> {
                val oval = RectF(6.5f * u, 6.5f * u, 17.5f * u, 17.5f * u)
                canvas.drawArc(oval, -50f, 290f, false, strokePaint)
                canvas.drawCircle(16.8f * u, 8.5f * u, 1.7f * u, fillPaint)
            }
        }
        return bitmap
    }

    fun drawModernBarChart(
        labels: List<String>,
        values: List<Float>,
        maxValue: Float,
        barColors: List<Int>,
        isDark: Boolean,
        valueFormatter: (Float) -> String,
        highlightIndex: Int = -1
    ): Bitmap {
        val width = 680
        val height = 250
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.parseColor("#273549") else Color.parseColor("#E2E8F0")
            strokeWidth = 2f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 23f
            color = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val topY = 42f
        val baselineY = height - 48f
        val chartH = baselineY - topY

        // 3 subtle horizontal guide lines
        for (i in 0..2) {
            val y = topY + i * (chartH / 2f)
            canvas.drawLine(24f, y, width - 24f, y, gridPaint)
        }

        val count = labels.size
        if (count == 0) return bitmap

        val slotW = (width - 48f) / count
        val barW = (slotW * 0.52f).coerceIn(22f, 68f)
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val safeMax = maxValue.coerceAtLeast(1f)

        for (i in 0 until count) {
            val cx = 24f + i * slotW + slotW / 2f
            val v = values.getOrElse(i) { 0f }.coerceAtLeast(0f)
            val frac = (v / safeMax).coerceIn(0.06f, 1f)
            val barH = frac * (chartH - 12f)
            val barTop = baselineY - barH

            val color = barColors.getOrElse(i) { Color.parseColor("#7C3AED") }
            val alphaColor = if (highlightIndex >= 0 && i != highlightIndex) {
                TrackWiseWidgetKit.adjustAlpha(color, 0.72f)
            } else {
                color
            }

            barPaint.shader = LinearGradient(
                cx, barTop, cx, baselineY,
                alphaColor,
                TrackWiseWidgetKit.adjustAlpha(alphaColor, 0.65f),
                Shader.TileMode.CLAMP
            )
            val rect = RectF(cx - barW / 2f, barTop, cx + barW / 2f, baselineY)
            canvas.drawRoundRect(rect, 14f, 14f, barPaint)

            valPaint.color = if (i == highlightIndex) color else (if (isDark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A"))
            canvas.drawText(valueFormatter(v), cx, (barTop - 10f).coerceAtLeast(24f), valPaint)

            val shortLabel = if (labels[i].length > 8) labels[i].take(7) + "…" else labels[i]
            labelPaint.color = if (i == highlightIndex) color else (if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B"))
            canvas.drawText(shortLabel, cx, height - 14f, labelPaint)
        }
        return bitmap
    }

    fun drawAreaSparkline(
        labels: List<String>,
        values: List<Float>,
        lineColor: Int,
        isDark: Boolean,
        valueFormatter: (Float) -> String
    ): Bitmap {
        val width = 680
        val height = 250
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val count = labels.size
        if (count == 0) return bitmap

        val topY = 44f
        val baselineY = height - 48f
        val chartH = baselineY - topY
        val startX = 48f
        val endX = width - 48f
        val stepX = if (count > 1) (endX - startX) / (count - 1) else 0f
        val maxVal = (values.maxOrNull() ?: 10f).coerceAtLeast(10f)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.parseColor("#273549") else Color.parseColor("#E2E8F0")
            strokeWidth = 2f
        }
        for (i in 0..2) {
            val y = topY + i * (chartH / 2f)
            canvas.drawLine(24f, y, width - 24f, y, gridPaint)
        }

        val pts = (0 until count).map { i ->
            val v = values.getOrElse(i) { 0f }.coerceAtLeast(0f)
            val x = startX + i * stepX
            val y = baselineY - ((v / maxVal).coerceIn(0f, 1f) * (chartH - 12f))
            PointF(x, y)
        }

        if (pts.size >= 2) {
            val strokePath = Path()
            val fillPath = Path()
            strokePath.moveTo(pts[0].x, pts[0].y)
            fillPath.moveTo(pts[0].x, baselineY)
            fillPath.lineTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val curr = pts[i]
                val midX = (prev.x + curr.x) / 2f
                strokePath.cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                fillPath.cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
            fillPath.lineTo(pts.last().x, baselineY)
            fillPath.close()

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                shader = LinearGradient(
                    0f, topY, 0f, baselineY,
                    TrackWiseWidgetKit.adjustAlpha(lineColor, 0.34f),
                    TrackWiseWidgetKit.adjustAlpha(lineColor, 0.02f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(fillPath, fillPaint)

            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = lineColor
                style = Paint.Style.STROKE
                strokeWidth = 6f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            canvas.drawPath(strokePath, strokePaint)
        }

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lineColor; style = Paint.Style.FILL }
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 22f
            color = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 20f
            color = if (isDark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        pts.forEachIndexed { i, pt ->
            val isLast = i == pts.lastIndex
            canvas.drawCircle(pt.x, pt.y, if (isLast) 9f else 6.5f, dotPaint)
            canvas.drawCircle(pt.x, pt.y, if (isLast) 4f else 2.8f, corePaint)
            val v = values.getOrElse(i) { 0f }
            if (v > 0f || isLast) {
                canvas.drawText(valueFormatter(v), pt.x, (pt.y - 14f).coerceAtLeast(24f), valPaint)
            }
            labelPaint.color = if (isLast) lineColor else (if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B"))
            canvas.drawText(labels[i], pt.x, height - 14f, labelPaint)
        }
        return bitmap
    }
}
