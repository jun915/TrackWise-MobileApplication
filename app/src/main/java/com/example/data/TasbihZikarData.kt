package com.example.data

import android.content.Context
import com.example.utils.TrackWiseUtils
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class TasbihZikarItem(
    val id: String,
    val title: String,
    val zikarText: String,
    val targetCount: Int = 33,
    val currentCount: Int = 0,
    val lastPeriodKey: String = "",
    val completedPeriodKeys: List<String> = emptyList(),
    val repeatType: String = "daily", // "daily", "weekdays", "weekly", "monthly", "yearly", "custom"
    val customRepeatValue: Int = 1,
    val customRepeatUnit: String = "days", // "days", "weeks", "months", "years"
    val customRepeatDaysOfWeek: String? = null, // Comma-separated "Sun,Mon,..."
    val startDate: String = TrackWiseUtils.getTodayString(),
    val remindMe: Boolean = false,
    val reminderTime: String? = null, // Comma-separated e.g. "07:00 AM, 09:00 PM"
    val isPreset: Boolean = false
) {
    fun displayTitle(): String {
        if (title.isNotBlank()) return title.trim()
        val firstLine = zikarText.trim().lineSequence().firstOrNull()?.trim().orEmpty()
        return if (firstLine.length > 26) firstLine.take(26) + "…" else firstLine.ifBlank { "Zikar" }
    }

    fun isCompletedForPeriod(periodKey: String): Boolean {
        val safeTarget = targetCount.coerceAtLeast(1)
        return (lastPeriodKey == periodKey && currentCount >= safeTarget) || completedPeriodKeys.contains(periodKey)
    }
}

object TasbihZikarStore {
    private const val PREFS_NAME = "trackwise_tasbih_zikar"
    private const val KEY_ZIKAR_LIST = "zikar_list_json"
    private const val KEY_SELECTED_ID = "selected_zikar_id"

    fun defaultPresets(todayStr: String = TrackWiseUtils.getTodayString()): List<TasbihZikarItem> {
        return listOf(
            TasbihZikarItem(
                id = "preset_subhanallah",
                title = "SubhanAllah",
                zikarText = "سُبْحَانَ اللّٰهِ",
                targetCount = 33,
                lastPeriodKey = todayStr,
                repeatType = "daily",
                startDate = todayStr,
                isPreset = true
            ),
            TasbihZikarItem(
                id = "preset_alhamdulillah",
                title = "Alhamdulillah",
                zikarText = "اَلْحَمْدُ لِلّٰهِ",
                targetCount = 33,
                lastPeriodKey = todayStr,
                repeatType = "daily",
                startDate = todayStr,
                isPreset = true
            ),
            TasbihZikarItem(
                id = "preset_allahuakbar",
                title = "Allahu Akbar",
                zikarText = "اَللّٰهُ أَكْبَرُ",
                targetCount = 34,
                lastPeriodKey = todayStr,
                repeatType = "daily",
                startDate = todayStr,
                isPreset = true
            ),
            TasbihZikarItem(
                id = "preset_astaghfirullah",
                title = "Astaghfirullah",
                zikarText = "أَسْتَغْفِرُ اللّٰهَ الْعَظِيمَ وَأَتُوبُ إِلَيْهِ",
                targetCount = 100,
                lastPeriodKey = todayStr,
                repeatType = "daily",
                startDate = todayStr,
                isPreset = true
            ),
            TasbihZikarItem(
                id = "preset_durood",
                title = "Durood Sharif",
                zikarText = "اَللّٰهُمَّ صَلِّ عَلٰى مُحَمَّدٍ وَّعَلٰى آلِ مُحَمَّدٍ",
                targetCount = 100,
                lastPeriodKey = todayStr,
                repeatType = "daily",
                startDate = todayStr,
                isPreset = true
            ),
            TasbihZikarItem(
                id = "preset_tahlil",
                title = "La ilaha illallah",
                zikarText = "لَا إِلٰهَ إِلَّا اللّٰهُ وَحْدَهُ لَا شَرِيكَ لَهُ",
                targetCount = 100,
                lastPeriodKey = todayStr,
                repeatType = "daily",
                startDate = todayStr,
                isPreset = true
            )
        )
    }

    fun containsArabicOrUrdu(text: String): Boolean {
        return text.any { ch ->
            val code = ch.code
            (code in 0x0600..0x06FF) ||
                (code in 0x0750..0x077F) ||
                (code in 0x08A0..0x08FF) ||
                (code in 0xFB50..0xFDFF) ||
                (code in 0xFE70..0xFEFF)
        }
    }

    fun getCurrentPeriodKey(item: TasbihZikarItem, dateStr: String = TrackWiseUtils.getTodayString()): String {
        val cleanDate = dateStr.take(10)
        val parsed = TrackWiseUtils.parseDate(cleanDate)
        val cal = Calendar.getInstance().apply { time = parsed }

        return when (item.repeatType.lowercase(Locale.US)) {
            "weekly" -> {
                val customDays = item.customRepeatDaysOfWeek?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()
                if (customDays.size > 1) {
                    cleanDate
                } else {
                    val weekYear = cal.get(Calendar.YEAR)
                    val weekOfYear = cal.get(Calendar.WEEK_OF_YEAR)
                    String.format(Locale.US, "%04d-W%02d", weekYear, weekOfYear)
                }
            }
            "monthly" -> cleanDate.take(7)
            "yearly" -> cleanDate.take(4)
            "custom" -> {
                val customDays = item.customRepeatDaysOfWeek?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()
                if (customDays.isNotEmpty()) {
                    cleanDate
                } else {
                    val value = item.customRepeatValue.coerceAtLeast(1)
                    val start = TrackWiseUtils.parseDate(item.startDate.take(10))
                    val startCal = Calendar.getInstance().apply {
                        time = start
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val targetCal = Calendar.getInstance().apply {
                        time = parsed
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val diffDays = ((targetCal.timeInMillis - startCal.timeInMillis) / (1000L * 60 * 60 * 24)).toInt().coerceAtLeast(0)
                    when (item.customRepeatUnit.lowercase(Locale.US)) {
                        "days" -> "cD_${diffDays / value}"
                        "weeks" -> "cW_${diffDays / (value * 7)}"
                        "months" -> {
                            val diffMonths = (targetCal.get(Calendar.YEAR) - startCal.get(Calendar.YEAR)) * 12 +
                                (targetCal.get(Calendar.MONTH) - startCal.get(Calendar.MONTH))
                            "cM_${diffMonths.coerceAtLeast(0) / value}"
                        }
                        "years" -> {
                            val diffYears = (targetCal.get(Calendar.YEAR) - startCal.get(Calendar.YEAR)).coerceAtLeast(0)
                            "cY_${diffYears / value}"
                        }
                        else -> cleanDate
                    }
                }
            }
            else -> cleanDate // daily, weekdays, none
        }
    }

    fun shouldShowZikarOnDate(item: TasbihZikarItem, dateStr: String = TrackWiseUtils.getTodayString()): Boolean {
        val cleanDate = dateStr.take(10)
        val sDate = item.startDate.take(10)
        if (sDate.isNotBlank() && cleanDate < sDate) {
            return false
        }

        val date = TrackWiseUtils.parseDate(cleanDate)
        val created = TrackWiseUtils.parseDate(if (sDate.isNotBlank()) sDate else cleanDate)
        val cal = Calendar.getInstance().apply { time = date }
        val calCreated = Calendar.getInstance().apply { time = created }

        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val dayOfWeekStr = when (dayOfWeek) {
            Calendar.SUNDAY -> "Sun"
            Calendar.MONDAY -> "Mon"
            Calendar.TUESDAY -> "Tue"
            Calendar.WEDNESDAY -> "Wed"
            Calendar.THURSDAY -> "Thu"
            Calendar.FRIDAY -> "Fri"
            Calendar.SATURDAY -> "Sat"
            else -> ""
        }

        val customDaysList = item.customRepeatDaysOfWeek
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        if (customDaysList.isNotEmpty()) {
            val matches = customDaysList.any { day ->
                day.equals(dayOfWeekStr, ignoreCase = true) ||
                    dayOfWeekStr.equals(day.take(3), ignoreCase = true) ||
                    day.startsWith(dayOfWeekStr, ignoreCase = true)
            }
            if (!matches) return false
        }

        return when (item.repeatType.lowercase(Locale.US)) {
            "none" -> cleanDate == sDate
            "daily" -> true
            "weekdays" -> dayOfWeek in listOf(
                Calendar.MONDAY,
                Calendar.TUESDAY,
                Calendar.WEDNESDAY,
                Calendar.THURSDAY,
                Calendar.FRIDAY
            )
            "weekly" -> {
                if (customDaysList.isNotEmpty()) true
                else cal.get(Calendar.DAY_OF_WEEK) == calCreated.get(Calendar.DAY_OF_WEEK)
            }
            "monthly" -> {
                val targetDay = minOf(calCreated.get(Calendar.DAY_OF_MONTH), cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                cal.get(Calendar.DAY_OF_MONTH) == targetDay
            }
            "yearly" -> {
                val targetDay = minOf(calCreated.get(Calendar.DAY_OF_MONTH), cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                cal.get(Calendar.DAY_OF_MONTH) == targetDay && cal.get(Calendar.MONTH) == calCreated.get(Calendar.MONTH)
            }
            "custom" -> {
                val value = item.customRepeatValue.coerceAtLeast(1)
                val cal1 = Calendar.getInstance().apply {
                    time = created
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val cal2 = Calendar.getInstance().apply {
                    time = date
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val diffMs = cal2.timeInMillis - cal1.timeInMillis
                val diffDays = java.lang.Math.round(diffMs.toDouble() / (1000.0 * 60 * 60 * 24)).toInt()

                when (item.customRepeatUnit.lowercase(Locale.US)) {
                    "days" -> diffDays >= 0 && (diffDays % value == 0)
                    "weeks" -> {
                        val diffWeeks = diffDays / 7
                        if (customDaysList.isNotEmpty()) {
                            diffDays >= 0 && (diffWeeks % value == 0)
                        } else {
                            diffDays >= 0 && (diffWeeks % value == 0) &&
                                cal2.get(Calendar.DAY_OF_WEEK) == cal1.get(Calendar.DAY_OF_WEEK)
                        }
                    }
                    "months" -> {
                        val diffMonths = (cal2.get(Calendar.YEAR) - cal1.get(Calendar.YEAR)) * 12 +
                            (cal2.get(Calendar.MONTH) - cal1.get(Calendar.MONTH))
                        val targetDay = minOf(cal1.get(Calendar.DAY_OF_MONTH), cal2.getActualMaximum(Calendar.DAY_OF_MONTH))
                        diffMonths >= 0 && (diffMonths % value == 0) && cal2.get(Calendar.DAY_OF_MONTH) == targetDay
                    }
                    "years" -> {
                        val diffYears = cal2.get(Calendar.YEAR) - cal1.get(Calendar.YEAR)
                        val targetDay = minOf(cal1.get(Calendar.DAY_OF_MONTH), cal2.getActualMaximum(Calendar.DAY_OF_MONTH))
                        diffYears >= 0 && (diffYears % value == 0) &&
                            cal2.get(Calendar.MONTH) == cal1.get(Calendar.MONTH) &&
                            cal2.get(Calendar.DAY_OF_MONTH) == targetDay
                    }
                    else -> true
                }
            }
            else -> true
        }
    }

    fun normalizeForDate(item: TasbihZikarItem, todayStr: String = TrackWiseUtils.getTodayString()): TasbihZikarItem {
        val activePeriodKey = getCurrentPeriodKey(item, todayStr)
        return if (item.lastPeriodKey != activePeriodKey) {
            item.copy(
                currentCount = 0,
                lastPeriodKey = activePeriodKey
            )
        } else {
            item
        }
    }

    fun formatFrequencySummary(item: TasbihZikarItem): String {
        val days = item.customRepeatDaysOfWeek?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()
        return when (item.repeatType.lowercase(Locale.US)) {
            "daily" -> "Daily"
            "weekdays" -> "Weekdays"
            "weekly" -> if (days.isNotEmpty()) "Weekly (${days.joinToString(", ")})" else "Weekly"
            "monthly" -> "Monthly"
            "yearly" -> "Yearly"
            "custom" -> {
                val unit = if (item.customRepeatValue == 1) item.customRepeatUnit.removeSuffix("s") else item.customRepeatUnit
                val base = "Every ${item.customRepeatValue} $unit"
                if (days.isNotEmpty()) "$base (${days.joinToString(", ")})" else base
            }
            else -> "Daily"
        }
    }

    fun loadZikars(context: Context, todayStr: String = TrackWiseUtils.getTodayString()): List<TasbihZikarItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ZIKAR_LIST, null)
        if (raw.isNullOrBlank()) {
            val presets = defaultPresets(todayStr)
            saveZikars(context, presets)
            return presets
        }
        return try {
            val array = JSONArray(raw)
            val parsed = mutableListOf<TasbihZikarItem>()
            var needsSave = false
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val completedList = mutableListOf<String>()
                val compArr = obj.optJSONArray("completedPeriodKeys")
                if (compArr != null) {
                    for (j in 0 until compArr.length()) {
                        completedList.add(compArr.getString(j))
                    }
                }
                val item = TasbihZikarItem(
                    id = obj.getString("id"),
                    title = obj.optString("title", ""),
                    zikarText = obj.optString("zikarText", ""),
                    targetCount = obj.optInt("targetCount", 33).coerceAtLeast(1),
                    currentCount = obj.optInt("currentCount", 0).coerceAtLeast(0),
                    lastPeriodKey = obj.optString("lastPeriodKey", ""),
                    completedPeriodKeys = completedList,
                    repeatType = obj.optString("repeatType", "daily"),
                    customRepeatValue = obj.optInt("customRepeatValue", 1).coerceAtLeast(1),
                    customRepeatUnit = obj.optString("customRepeatUnit", "days"),
                    customRepeatDaysOfWeek = obj.optString("customRepeatDaysOfWeek", "").ifBlank { null },
                    startDate = obj.optString("startDate", todayStr),
                    remindMe = obj.optBoolean("remindMe", false),
                    reminderTime = obj.optString("reminderTime", "").ifBlank { null },
                    isPreset = obj.optBoolean("isPreset", false)
                )
                val normalized = normalizeForDate(item, todayStr)
                if (normalized != item) needsSave = true
                parsed.add(normalized)
            }
            if (needsSave) {
                saveZikars(context, parsed)
            }
            parsed
        } catch (e: Exception) {
            e.printStackTrace()
            val presets = defaultPresets(todayStr)
            saveZikars(context, presets)
            presets
        }
    }

    fun saveZikars(context: Context, items: List<TasbihZikarItem>) {
        try {
            val array = JSONArray()
            items.forEach { item ->
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("zikarText", item.zikarText)
                    put("targetCount", item.targetCount)
                    put("currentCount", item.currentCount)
                    put("lastPeriodKey", item.lastPeriodKey)
                    val compArr = JSONArray()
                    item.completedPeriodKeys.takeLast(60).forEach { compArr.put(it) }
                    put("completedPeriodKeys", compArr)
                    put("repeatType", item.repeatType)
                    put("customRepeatValue", item.customRepeatValue)
                    put("customRepeatUnit", item.customRepeatUnit)
                    put("customRepeatDaysOfWeek", item.customRepeatDaysOfWeek ?: "")
                    put("startDate", item.startDate)
                    put("remindMe", item.remindMe)
                    put("reminderTime", item.reminderTime ?: "")
                    put("isPreset", item.isPreset)
                }
                array.put(obj)
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ZIKAR_LIST, array.toString())
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun loadSelectedZikarId(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SELECTED_ID, null)
            ?.ifBlank { null }
    }

    fun saveSelectedZikarId(context: Context, id: String?) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SELECTED_ID, id ?: "")
            .apply()
    }

    fun exportToJsonObject(context: Context): JSONObject {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val items = loadZikars(context)
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("zikarText", item.zikarText)
                put("targetCount", item.targetCount)
                put("currentCount", item.currentCount)
                put("lastPeriodKey", item.lastPeriodKey)
                val compArr = JSONArray()
                item.completedPeriodKeys.takeLast(60).forEach { compArr.put(it) }
                put("completedPeriodKeys", compArr)
                put("repeatType", item.repeatType)
                put("customRepeatValue", item.customRepeatValue)
                put("customRepeatUnit", item.customRepeatUnit)
                put("customRepeatDaysOfWeek", item.customRepeatDaysOfWeek ?: "")
                put("startDate", item.startDate)
                put("remindMe", item.remindMe)
                put("reminderTime", item.reminderTime ?: "")
                put("isPreset", item.isPreset)
            }
            array.put(obj)
        }
        return JSONObject().apply {
            put("items", array)
            put("selectedZikarId", prefs.getString(KEY_SELECTED_ID, "") ?: "")
        }
    }

    fun importFromJsonObject(context: Context, jsonObj: JSONObject): Int {
        return try {
            val todayStr = TrackWiseUtils.getTodayString()
            val array = jsonObj.optJSONArray("items") ?: return 0
            val restored = mutableListOf<TasbihZikarItem>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").takeIf { it.isNotBlank() && it != "null" } ?: continue
                val completedList = mutableListOf<String>()
                val compArr = obj.optJSONArray("completedPeriodKeys")
                if (compArr != null) {
                    for (j in 0 until compArr.length()) {
                        val v = compArr.optString(j, "").takeIf { it.isNotBlank() && it != "null" }
                        if (v != null) completedList.add(v)
                    }
                }
                val item = TasbihZikarItem(
                    id = id,
                    title = obj.optString("title", "").takeUnless { it == "null" } ?: "",
                    zikarText = obj.optString("zikarText", "").takeUnless { it == "null" } ?: "",
                    targetCount = obj.optInt("targetCount", 33).coerceAtLeast(1),
                    currentCount = obj.optInt("currentCount", 0).coerceAtLeast(0),
                    lastPeriodKey = obj.optString("lastPeriodKey", "").takeUnless { it == "null" } ?: "",
                    completedPeriodKeys = completedList,
                    repeatType = obj.optString("repeatType", "daily").takeUnless { it == "null" } ?: "daily",
                    customRepeatValue = obj.optInt("customRepeatValue", 1).coerceAtLeast(1),
                    customRepeatUnit = obj.optString("customRepeatUnit", "days").takeUnless { it == "null" } ?: "days",
                    customRepeatDaysOfWeek = obj.optString("customRepeatDaysOfWeek", "").takeIf { it.isNotBlank() && it != "null" },
                    startDate = obj.optString("startDate", todayStr).takeIf { it.isNotBlank() && it != "null" } ?: todayStr,
                    remindMe = obj.optBoolean("remindMe", false),
                    reminderTime = obj.optString("reminderTime", "").takeIf { it.isNotBlank() && it != "null" },
                    isPreset = obj.optBoolean("isPreset", false)
                )
                restored.add(normalizeForDate(item, todayStr))
            }
            if (restored.isNotEmpty()) {
                saveZikars(context, restored)
                val sel = jsonObj.optString("selectedZikarId", "").takeIf { it.isNotBlank() && it != "null" }
                saveSelectedZikarId(context, sel)
            }
            restored.size
        } catch (e: Exception) {
            e.printStackTrace()
            0
        }
    }
}
