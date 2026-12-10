package com.example.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import com.example.data.BirthdayEntity
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandPink
import com.example.ui.theme.BrandRose
import com.example.ui.theme.BrandViolet
import com.example.utils.TrackWiseUtils
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

enum class OccasionType(
    val storedCategory: String,
    val label: String,
    val shortLabel: String,
    val icon: ImageVector,
    val tint: Color,
    val defaultThemeId: String,
    val defaultCountingMode: String = "Count Down",
    val aliases: List<String> = emptyList()
) {
    BIRTHDAY(
        storedCategory = "Birthday",
        label = "Birthday",
        shortLabel = "Birthday",
        icon = Icons.Rounded.Cake,
        tint = BrandRose,
        defaultThemeId = "rose_gold",
        aliases = listOf("Birthday", "Birthdays")
    ),
    ANNIVERSARY(
        storedCategory = "Marriage Anniversary",
        label = "Anniversary",
        shortLabel = "Anniversary",
        icon = Icons.Rounded.Favorite,
        tint = BrandAmber,
        defaultThemeId = "warm_amber",
        aliases = listOf("Marriage Anniversary", "Anniversary", "Wedding Anniversary")
    ),
    EVENT(
        storedCategory = "Countdown",
        label = "Event & Trip",
        shortLabel = "Event",
        icon = Icons.Rounded.FlightTakeoff,
        tint = BrandIndigo,
        defaultThemeId = "midnight_indigo",
        aliases = listOf("Countdown", "Event", "Trip", "Vacation", "Graduation")
    ),
    HOLIDAY(
        storedCategory = "Holiday",
        label = "Holiday & Festival",
        shortLabel = "Holiday",
        icon = Icons.Rounded.Celebration,
        tint = BrandGreen,
        defaultThemeId = "emerald_mint",
        aliases = listOf("Holiday", "Holidays", "Festival")
    ),
    REMEMBRANCE(
        storedCategory = "Death Anniversary",
        label = "Remembrance",
        shortLabel = "Remembrance",
        icon = Icons.Rounded.LocalFlorist,
        tint = BrandViolet,
        defaultThemeId = "royal_violet",
        aliases = listOf("Death Anniversary", "Remembrance", "Memorial")
    ),
    CUSTOM(
        storedCategory = "Others",
        label = "Custom Milestone",
        shortLabel = "Custom",
        icon = Icons.Rounded.Event,
        tint = BrandCyan,
        defaultThemeId = "ocean_breeze",
        aliases = listOf("Others", "Other", "Custom", "Milestone", "")
    );

    companion object {
        fun fromRaw(raw: String?): OccasionType {
            val base = raw?.split("|")?.getOrNull(0)?.trim().orEmpty()
            if (base.isBlank()) return CUSTOM
            return entries.firstOrNull { type ->
                type.storedCategory.equals(base, ignoreCase = true) ||
                    type.label.equals(base, ignoreCase = true) ||
                    type.aliases.any { it.equals(base, ignoreCase = true) }
            } ?: CUSTOM
        }
    }
}

enum class OccasionRelationship(
    val storedValue: String,
    val label: String,
    val tint: Color
) {
    FAMILY("Family", "Family", BrandRose),
    PARTNER("Partner", "Partner", BrandPink),
    FRIENDS("Friends", "Friends", BrandIndigo),
    WORK("Work", "Work", BrandCyan),
    OTHER("Others", "Other", BrandAmber);

    companion object {
        fun fromRaw(raw: String?): OccasionRelationship {
            val cleaned = raw?.trim().orEmpty()
            return when {
                cleaned.equals("Family", ignoreCase = true) || cleaned.equals("Relative", ignoreCase = true) -> FAMILY
                cleaned.equals("Partner", ignoreCase = true) || cleaned.equals("Spouse", ignoreCase = true) || cleaned.equals("Love", ignoreCase = true) -> PARTNER
                cleaned.equals("Friends", ignoreCase = true) || cleaned.equals("Friend", ignoreCase = true) -> FRIENDS
                cleaned.equals("Work", ignoreCase = true) || cleaned.equals("Colleague", ignoreCase = true) || cleaned.equals("Office", ignoreCase = true) -> WORK
                else -> OTHER
            }
        }
    }
}

enum class OccasionTimelineBucket(
    val title: String,
    val subtitle: String,
    val accent: Color
) {
    PINNED("Pinned Highlights", "Saved at the top for quick access", BrandAmber),
    TODAY("Happening Today", "Time to celebrate right now", BrandRose),
    THIS_WEEK("This Week", "Coming up within 7 days", BrandOrange),
    THIS_MONTH("This Month", "Next 8 to 30 days", BrandIndigo),
    LATER("Coming Up Later", "More than a month away", BrandCyan),
    COUNT_UP("Count-Up Milestones", "Tracking days since special dates", BrandViolet)
}

data class ParsedOccasionCategory(
    val type: OccasionType,
    val relationship: OccasionRelationship,
    val calendarType: String // "Gregorian" or "Urdu"
)

fun parseOccasionCategory(raw: String?): ParsedOccasionCategory {
    val parts = raw.orEmpty().split("|")
    val type = OccasionType.fromRaw(parts.getOrNull(0))
    val relationship = OccasionRelationship.fromRaw(parts.getOrNull(1))
    val cal = if (parts.getOrNull(2).equals("Urdu", ignoreCase = true)) "Urdu" else "Gregorian"
    return ParsedOccasionCategory(type, relationship, cal)
}

fun encodeOccasionCategory(
    type: OccasionType,
    relationship: OccasionRelationship,
    calendarType: String = "Gregorian"
): String {
    return if (calendarType.equals("Urdu", ignoreCase = true)) {
        "${type.storedCategory}|${relationship.storedValue}|Urdu"
    } else {
        "${type.storedCategory}|${relationship.storedValue}"
    }
}

fun stripOccasionSuffix(rawName: String): String {
    var cleaned = rawName.trim()
    val suffixes = listOf(
        "'s Birthday", "' Birthday", " Birthday",
        "'s Marriage Anniversary", "' Marriage Anniversary", " Marriage Anniversary",
        "'s Death Anniversary", "' Death Anniversary", " Death Anniversary",
        "'s Anniversary", " Anniversary"
    )
    for (suffix in suffixes) {
        if (cleaned.endsWith(suffix, ignoreCase = true)) {
            cleaned = cleaned.substring(0, cleaned.length - suffix.length).trim()
        }
    }
    return cleaned.removeSuffix("'s").removeSuffix("'").trim().ifBlank { rawName.trim() }
}

data class OccasionCardTheme(
    val id: String,
    val name: String,
    val colors: List<Color>,
    val accent: Color
) {
    val storageKey: String get() = "grad:$id"
}

val OccasionCardThemes = listOf(
    OccasionCardTheme(
        id = "rose_gold",
        name = "Rose Gold",
        colors = listOf(Color(0xFF9F1239), Color(0xFFE11D48), Color(0xFFFB7185)),
        accent = Color(0xFFFFE4E6)
    ),
    OccasionCardTheme(
        id = "warm_amber",
        name = "Golden Hour",
        colors = listOf(Color(0xFF92400E), Color(0xFFD97706), Color(0xFFF59E0B)),
        accent = Color(0xFFFEF3C7)
    ),
    OccasionCardTheme(
        id = "midnight_indigo",
        name = "Midnight Indigo",
        colors = listOf(Color(0xFF1E1B4B), Color(0xFF4338CA), Color(0xFF6366F1)),
        accent = Color(0xFFE0E7FF)
    ),
    OccasionCardTheme(
        id = "emerald_mint",
        name = "Emerald Mint",
        colors = listOf(Color(0xFF064E3B), Color(0xFF059669), Color(0xFF10B981)),
        accent = Color(0xFFD1FAE5)
    ),
    OccasionCardTheme(
        id = "royal_violet",
        name = "Royal Violet",
        colors = listOf(Color(0xFF3B0764), Color(0xFF7E22CE), Color(0xFFA855F7)),
        accent = Color(0xFFF3E8FF)
    ),
    OccasionCardTheme(
        id = "sunset_coral",
        name = "Sunset Coral",
        colors = listOf(Color(0xFF9A3412), Color(0xFFEA580C), Color(0xFFF43F5E)),
        accent = Color(0xFFFFEDD5)
    ),
    OccasionCardTheme(
        id = "ocean_breeze",
        name = "Ocean Breeze",
        colors = listOf(Color(0xFF0C4A6E), Color(0xFF0284C7), Color(0xFF06B6D4)),
        accent = Color(0xFFE0F2FE)
    ),
    OccasionCardTheme(
        id = "crimson_velvet",
        name = "Crimson Velvet",
        colors = listOf(Color(0xFF4C0519), Color(0xFF881337), Color(0xFFBE185D)),
        accent = Color(0xFFFCE7F3)
    )
)

fun resolveOccasionTheme(customBgImage: String?, type: OccasionType): OccasionCardTheme {
    if (!customBgImage.isNullOrBlank() && customBgImage.startsWith("grad:")) {
        val id = customBgImage.removePrefix("grad:")
        OccasionCardThemes.firstOrNull { it.id == id }?.let { return it }
    }
    return OccasionCardThemes.firstOrNull { it.id == type.defaultThemeId } ?: OccasionCardThemes.first()
}

fun isScenicImageUrl(customBgImage: String?): Boolean {
    return !customBgImage.isNullOrBlank() &&
        (customBgImage.startsWith("http://") || customBgImage.startsWith("https://"))
}

fun resolveOccasionFontFamily(fontStyle: String?): FontFamily {
    return when (fontStyle?.trim()) {
        "Serif" -> FontFamily.Serif
        "Monospace" -> FontFamily.Monospace
        "Cursive" -> FontFamily.Cursive
        else -> FontFamily.SansSerif
    }
}

val OccasionFontStyles = listOf("Default", "Serif", "Monospace", "Cursive")

data class OccasionQuickTemplate(
    val id: String,
    val label: String,
    val subtitle: String,
    val type: OccasionType,
    val relationship: OccasionRelationship,
    val countingMode: String = "Count Down",
    val defaultReminders: Set<String> = setOf("On the day (9AM)", "1 day early (9AM)"),
    val nameHint: String
)

val OccasionQuickTemplates = listOf(
    OccasionQuickTemplate(
        id = "tpl_birthday",
        label = "Birthday",
        subtitle = "With age & wishes",
        type = OccasionType.BIRTHDAY,
        relationship = OccasionRelationship.FAMILY,
        defaultReminders = setOf("On the day (9AM)", "1 day early (9AM)", "1 week early"),
        nameHint = "e.g. Mom, Sarah"
    ),
    OccasionQuickTemplate(
        id = "tpl_anniversary",
        label = "Anniversary",
        subtitle = "Milestone years",
        type = OccasionType.ANNIVERSARY,
        relationship = OccasionRelationship.PARTNER,
        defaultReminders = setOf("On the day (9AM)", "3 days early (9AM)", "1 week early"),
        nameHint = "e.g. Parents, Our Wedding"
    ),
    OccasionQuickTemplate(
        id = "tpl_trip",
        label = "Trip / Event",
        subtitle = "Countdown day",
        type = OccasionType.EVENT,
        relationship = OccasionRelationship.FRIENDS,
        defaultReminders = setOf("On the day (9AM)", "1 day early (9AM)"),
        nameHint = "e.g. Goa Trip, Concert"
    ),
    OccasionQuickTemplate(
        id = "tpl_holiday",
        label = "Holiday",
        subtitle = "Festival & break",
        type = OccasionType.HOLIDAY,
        relationship = OccasionRelationship.FAMILY,
        defaultReminders = setOf("On the day (9AM)", "2 days early (9AM)"),
        nameHint = "e.g. Eid, Diwali, New Year"
    ),
    OccasionQuickTemplate(
        id = "tpl_countup",
        label = "Days Since",
        subtitle = "Count-up tracker",
        type = OccasionType.CUSTOM,
        relationship = OccasionRelationship.OTHER,
        countingMode = "Count Up",
        defaultReminders = setOf("On the day (9AM)"),
        nameHint = "e.g. First Day at Job, Moved Home"
    ),
    OccasionQuickTemplate(
        id = "tpl_remembrance",
        label = "Remembrance",
        subtitle = "Loving memory",
        type = OccasionType.REMEMBRANCE,
        relationship = OccasionRelationship.FAMILY,
        defaultReminders = setOf("On the day (9AM)", "1 day early (9AM)"),
        nameHint = "e.g. Grandfather"
    )
)

data class OccasionReminderPreset(
    val token: String,
    val shortLabel: String
)

val OccasionReminderPresets = listOf(
    OccasionReminderPreset("On the day (9AM)", "On the day"),
    OccasionReminderPreset("1 day early (9AM)", "1 day early"),
    OccasionReminderPreset("2 days early (9AM)", "2 days early"),
    OccasionReminderPreset("3 days early (9AM)", "3 days early"),
    OccasionReminderPreset("1 week early", "1 week early")
)

data class OccasionPrepTask(
    val id: String,
    val title: String,
    val isDone: Boolean = false
)

object OccasionChecklistCodec {
    fun starterTasksFor(type: OccasionType): List<String> = when (type) {
        OccasionType.BIRTHDAY -> listOf("Pick a thoughtful gift", "Order cake or treat", "Write birthday wish card")
        OccasionType.ANNIVERSARY -> listOf("Choose anniversary gift", "Book dinner or outing", "Write heartfelt note")
        OccasionType.EVENT -> listOf("Confirm tickets & itinerary", "Pack essentials", "Set travel reminder")
        OccasionType.HOLIDAY -> listOf("Plan family gathering", "Buy festive supplies", "Send holiday greetings")
        OccasionType.REMEMBRANCE -> listOf("Arrange flowers or prayer", "Check in with family")
        OccasionType.CUSTOM -> listOf("Confirm date & time", "Prepare checklist items")
    }

    fun encodeMap(map: Map<String, List<OccasionPrepTask>>): String {
        val root = JSONObject()
        map.forEach { (occasionId, tasks) ->
            val arr = JSONArray()
            tasks.forEach { t ->
                arr.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("isDone", t.isDone)
                    }
                )
            }
            root.put(occasionId, arr)
        }
        return root.toString()
    }

    fun decodeMap(raw: String?): Map<String, List<OccasionPrepTask>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, List<OccasionPrepTask>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val arr = root.optJSONArray(key) ?: continue
                val items = mutableListOf<OccasionPrepTask>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title", "").trim()
                    if (title.isBlank()) continue
                    items.add(
                        OccasionPrepTask(
                            id = obj.optString("id", "prep_${key}_$i"),
                            title = title,
                            isDone = obj.optBoolean("isDone", false)
                        )
                    )
                }
                if (items.isNotEmpty()) {
                    result[key] = items
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }
}

data class OccasionCountdownInfo(
    val parsedCategory: ParsedOccasionCategory,
    val cleanPersonName: String,
    val daysValue: Int,
    val rawDays: Int,
    val isCountUp: Boolean,
    val isToday: Boolean,
    val milestoneBadge: String?, // e.g. "Turning 28" or "5th Year"
    val formattedDate: String,
    val monthsPart: Int,
    val weeksPart: Int,
    val remainingDaysPart: Int,
    val shortBadgeText: String,
    val bucket: OccasionTimelineBucket
)

private fun ordinalSuffix(number: Int): String {
    val mod100 = number % 100
    return if (mod100 in 11..13) {
        "${number}th"
    } else {
        when (number % 10) {
            1 -> "${number}st"
            2 -> "${number}nd"
            3 -> "${number}rd"
            else -> "${number}th"
        }
    }
}

fun formatOccasionDisplayDate(dateStr: String, calendarType: String): String {
    if (calendarType.equals("Urdu", ignoreCase = true)) {
        return try {
            val parts = dateStr.split("-")
            TrackWiseUtils.formatUrduDateString(dateStr, ignoreYear = parts.size == 2)
        } catch (_: Exception) {
            dateStr
        }
    }
    val parts = dateStr.split("-")
    return try {
        val cal = Calendar.getInstance()
        if (parts.size == 3) {
            val y = parts[0].toInt()
            val m = parts[1].toInt()
            val d = parts[2].toInt()
            cal.set(y, m - 1, d)
            SimpleDateFormat("dd MMM yyyy", Locale.US).format(cal.time)
        } else if (parts.size == 2) {
            val m = parts[0].toInt()
            val d = parts[1].toInt()
            cal.set(2024, m - 1, d)
            SimpleDateFormat("dd MMM", Locale.US).format(cal.time)
        } else {
            dateStr
        }
    } catch (_: Exception) {
        dateStr
    }
}

fun computeOccasionCountdownInfo(entity: BirthdayEntity): OccasionCountdownInfo {
    val parsed = parseOccasionCategory(entity.category)
    val isCountUp = entity.countingMode.equals("Count Up", ignoreCase = true)
    val rawDays = TrackWiseUtils.getRawDaysUntil(entity)
    val safeDays = if (isCountUp) rawDays.coerceAtLeast(0) else TrackWiseUtils.getDaysUntil(entity).coerceAtLeast(0)
    val isToday = !isCountUp && safeDays == 0 && rawDays >= 0

    // Turning age or anniversary milestone year (when YYYY-MM-DD is stored in Gregorian)
    val milestoneBadge: String? = run {
        val parts = entity.date.split("-")
        if (parts.size == 3 && parsed.calendarType == "Gregorian") {
            val startYear = parts[0].toIntOrNull()
            val month = parts[1].toIntOrNull()
            val day = parts[2].toIntOrNull()
            if (startYear != null && month != null && day != null && startYear in 1900..2100) {
                val today = Calendar.getInstance()
                val currentYear = today.get(Calendar.YEAR)
                val targetYear = if (isCountUp) {
                    currentYear
                } else {
                    val thisYearEvent = Calendar.getInstance().apply {
                        set(currentYear, month - 1, day, 0, 0, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val todayStart = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    if (thisYearEvent.timeInMillis < todayStart.timeInMillis) currentYear + 1 else currentYear
                }
                val diffYears = targetYear - startYear
                when {
                    diffYears <= 0 -> null
                    parsed.type == OccasionType.BIRTHDAY -> if (isToday) "Turns $diffYears Today" else "Turning $diffYears"
                    parsed.type == OccasionType.ANNIVERSARY -> "${ordinalSuffix(diffYears)} Anniversary"
                    parsed.type == OccasionType.REMEMBRANCE -> "${ordinalSuffix(diffYears)} Year"
                    isCountUp -> "$diffYears yr${if (diffYears == 1) "" else "s"} ago"
                    else -> null
                }
            } else null
        } else null
    }

    val absDays = abs(safeDays)
    val monthsPart = absDays / 30
    val remAfterMonths = absDays % 30
    val weeksPart = remAfterMonths / 7
    val remainingDaysPart = remAfterMonths % 7

    val shortBadgeText = when {
        isCountUp && absDays == 0 -> "Day 0"
        isCountUp -> "${absDays}d ago"
        isToday -> "TODAY"
        safeDays == 1 -> "Tomorrow"
        else -> "In ${safeDays}d"
    }

    val bucket = when {
        isCountUp -> OccasionTimelineBucket.COUNT_UP
        entity.isPinned -> OccasionTimelineBucket.PINNED
        isToday -> OccasionTimelineBucket.TODAY
        safeDays in 1..7 -> OccasionTimelineBucket.THIS_WEEK
        safeDays in 8..30 -> OccasionTimelineBucket.THIS_MONTH
        else -> OccasionTimelineBucket.LATER
    }

    return OccasionCountdownInfo(
        parsedCategory = parsed,
        cleanPersonName = stripOccasionSuffix(entity.name),
        daysValue = safeDays,
        rawDays = rawDays,
        isCountUp = isCountUp,
        isToday = isToday,
        milestoneBadge = milestoneBadge,
        formattedDate = formatOccasionDisplayDate(entity.date, parsed.calendarType),
        monthsPart = monthsPart,
        weeksPart = weeksPart,
        remainingDaysPart = remainingDaysPart,
        shortBadgeText = shortBadgeText,
        bucket = bucket
    )
}

enum class WishTone(val label: String) {
    WARM("Warm"),
    PLAYFUL("Playful"),
    HEARTFELT("Heartfelt"),
    SHORT("Short")
}

fun generateOccasionWishes(
    entity: BirthdayEntity,
    info: OccasionCountdownInfo
): Map<WishTone, String> {
    val name = info.cleanPersonName
    val milestone = info.milestoneBadge
    return when (info.parsedCategory.type) {
        OccasionType.BIRTHDAY -> {
            val ageText = milestone?.removePrefix("Turning ")?.removePrefix("Turns ")?.removeSuffix(" Today")?.trim()
            val agePrefix = if (!ageText.isNullOrBlank() && ageText.all { it.isDigit() }) {
                "${ordinalSuffix(ageText.toInt())} "
            } else ""
            mapOf(
                WishTone.WARM to "Happy ${agePrefix}Birthday, $name! Wishing you a wonderful year filled with good health, laughter, and moments that make you smile.",
                WishTone.PLAYFUL to "Happy ${agePrefix}Birthday, $name! Hope your day is packed with great cake, zero stress, and all your favorite people celebrating you!",
                WishTone.HEARTFELT to "Dearest $name, happy ${agePrefix}birthday! So grateful for everything you bring into our lives. May this new chapter bring you endless joy and peace.",
                WishTone.SHORT to "Happy ${agePrefix}Birthday, $name! Wishing you the very best year ahead!"
            )
        }
        OccasionType.ANNIVERSARY -> {
            val yrPrefix = milestone?.removeSuffix(" Anniversary")?.trim()?.let { "$it " } ?: ""
            mapOf(
                WishTone.WARM to "Happy ${yrPrefix}Anniversary, $name! Wishing you many more years of love, laughter, and beautiful memories together.",
                WishTone.PLAYFUL to "Happy ${yrPrefix}Anniversary, $name! Here's to another year of adventures, inside jokes, and being an unstoppable team!",
                WishTone.HEARTFELT to "Wishing you a deeply joyful ${yrPrefix}anniversary, $name. May your bond continue to grow stronger, warmer, and brighter every single year.",
                WishTone.SHORT to "Happy ${yrPrefix}Anniversary, $name! Wishing you endless happiness together."
            )
        }
        OccasionType.HOLIDAY -> mapOf(
            WishTone.WARM to "Warmest wishes for $name! May this celebration bring peace, joy, and bright moments to you and your loved ones.",
            WishTone.PLAYFUL to "Happy $name! Wishing you great food, happy vibes, and a truly unforgettable celebration!",
            WishTone.HEARTFELT to "Sending heartfelt blessings on $name. May your home be filled with gratitude, harmony, and cherished time with family.",
            WishTone.SHORT to "Wishing you a joyful and blessed $name!"
        )
        OccasionType.REMEMBRANCE -> mapOf(
            WishTone.WARM to "Thinking of $name today and keeping you and your family in my prayers. Their kindness and warmth are never forgotten.",
            WishTone.PLAYFUL to "Remembering $name today with gratitude for all the bright smiles and cherished stories they left with us.",
            WishTone.HEARTFELT to "In loving memory of $name. Holding you close in my thoughts and prayers today — may their soul rest in eternal peace.",
            WishTone.SHORT to "Remembering $name with love and prayers today."
        )
        else -> mapOf(
            WishTone.WARM to "Thinking of you on $name! Wishing you a truly memorable and joyful day ahead.",
            WishTone.PLAYFUL to "Countdown complete for $name! Hope it turns out even more amazing than planned!",
            WishTone.HEARTFELT to "Wishing you all the very best for $name. May this milestone mark the beginning of wonderful things ahead.",
            WishTone.SHORT to "All the best for $name! Enjoy every moment!"
        )
    }
}
