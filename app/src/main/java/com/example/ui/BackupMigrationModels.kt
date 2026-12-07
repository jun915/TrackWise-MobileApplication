package com.example.ui

import org.json.JSONArray
import org.json.JSONObject

data class BackupImportPreview(
    val rawJson: String,
    val backupVersion: Int,
    val isLegacyV1: Boolean,
    val sourceLabel: String,
    val accountName: String,
    val accountEmail: String,
    val tasksCount: Int,
    val habitsCount: Int,
    val healthLogsCount: Int,
    val medicationsCount: Int,
    val financeLogsCount: Int,
    val notesCount: Int,
    val notebooksCount: Int,
    val occasionsCount: Int,
    val wishlistCount: Int,
    val stockTradesCount: Int,
    val badHabitsCount: Int,
    val tasbihCount: Int,
    val hasPreferences: Boolean,
    val hasProfile: Boolean,
    val migrationNotes: List<String>
) {
    val totalItems: Int
        get() = tasksCount + habitsCount + healthLogsCount + medicationsCount +
            financeLogsCount + notesCount + notebooksCount + occasionsCount +
            wishlistCount + stockTradesCount + badHabitsCount + tasbihCount
}

data class BackupImportSummary(
    val backupVersion: Int,
    val isLegacyV1: Boolean,
    val tasksRestored: Int,
    val habitsRestored: Int,
    val healthLogsRestored: Int,
    val medicationsRestored: Int,
    val financeLogsRestored: Int,
    val notesRestored: Int,
    val occasionsRestored: Int,
    val wishlistRestored: Int,
    val stockTradesRestored: Int,
    val tasbihRestored: Int,
    val remindersRescheduled: Int,
    val streaksRecalculated: Int,
    val unlockedBadgesCount: Int,
    val migrationHighlights: List<String>
) {
    val totalRestored: Int
        get() = tasksRestored + habitsRestored + healthLogsRestored + medicationsRestored +
            financeLogsRestored + notesRestored + occasionsRestored + wishlistRestored +
            stockTradesRestored + tasbihRestored
}

// Null-safe JSON parsing helpers to prevent Android's JSONObject.getString() from returning literal "null"
fun JSONObject.optNullableString(key: String): String? {
    if (!has(key) || isNull(key)) return null
    val value = optString(key, "").trim()
    if (value.isEmpty() || value.equals("null", ignoreCase = true)) return null
    return value
}

fun JSONObject.optCleanString(key: String, default: String = ""): String {
    return optNullableString(key) ?: default
}

fun JSONObject.optSafeDouble(key: String, default: Double = 0.0): Double {
    if (!has(key) || isNull(key)) return default
    val v = optDouble(key, Double.NaN)
    return if (v.isNaN() || v.isInfinite()) default else v
}

fun JSONObject.optNullableDouble(key: String): Double? {
    if (!has(key) || isNull(key)) return null
    val v = optDouble(key, Double.NaN)
    return if (v.isNaN() || v.isInfinite()) null else v
}

fun JSONObject.optSafeInt(key: String, default: Int = 0): Int {
    if (!has(key) || isNull(key)) return default
    return optInt(key, default)
}

fun JSONObject.optNullableLong(key: String): Long? {
    if (!has(key) || isNull(key)) return null
    return try {
        getLong(key)
    } catch (_: Exception) {
        null
    }
}

fun parseBackupPreview(jsonContent: String, sourceLabel: String = "Backup File"): Result<BackupImportPreview> {
    return try {
        val trimmed = jsonContent.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("The selected backup file is empty."))
        }
        val root = JSONObject(trimmed)

        val knownKeys = listOf(
            "version", "user", "tasks", "habits", "waterLogs", "vitalReadings",
            "weightEntries", "sleepLogs", "exerciseLogs", "healthIssueLogs",
            "tabletReminders", "periodCycles", "financeLogs", "netWorthItems",
            "notes", "notebooks", "birthdays", "wishlist", "groceryItems",
            "stockTrades", "badHabits", "appPreferences", "profile", "tasbihZikars"
        )
        if (knownKeys.none { root.has(it) }) {
            return Result.failure(IllegalArgumentException("This file does not look like a valid TrackWise backup."))
        }

        val version = root.optSafeInt("version", 1)
        val isLegacyV1 = version <= 1

        val userObj = root.optJSONObject("user")
        val profileObj = root.optJSONObject("profile")
        val accountName = userObj?.optNullableString("fullName")
            ?: listOfNotNull(
                profileObj?.optNullableString("firstName"),
                profileObj?.optNullableString("lastName")
            ).joinToString(" ").ifBlank { "TrackWise Account" }
        val accountEmail = userObj?.optNullableString("email")
            ?: profileObj?.optNullableString("emailAddress")
            ?: ""

        fun arrLen(key: String): Int = root.optJSONArray(key)?.length() ?: 0

        val tasksCount = arrLen("tasks")
        val habitsCount = arrLen("habits")
        val healthLogsCount = arrLen("waterLogs") + arrLen("vitalReadings") +
            arrLen("weightEntries") + arrLen("sleepLogs") +
            arrLen("exerciseLogs") + arrLen("healthIssueLogs") + arrLen("periodCycles")
        val medicationsCount = arrLen("tabletReminders")
        val financeLogsCount = arrLen("financeLogs") + arrLen("netWorthItems") + arrLen("groceryItems")
        val notesCount = arrLen("notes")
        val notebooksCount = arrLen("notebooks")
        val occasionsCount = arrLen("birthdays")
        val wishlistCount = arrLen("wishlist")
        val stockTradesCount = arrLen("stockTrades")
        val badHabitsCount = arrLen("badHabits")
        val tasbihCount = root.optJSONObject("tasbihZikars")?.optJSONArray("items")?.length() ?: 0

        val migrationNotes = mutableListOf<String>()
        if (isLegacyV1) {
            migrationNotes.add("Older v1 backup detected — all legacy records will migrate seamlessly into the new Health & Achievement format.")
            migrationNotes.add("Habit streaks, levels, and new milestone badges (up to 1000 days) will be recalculated automatically.")
        }
        migrationNotes.add("All restored Task, Habit, and Medication reminders will be rescheduled automatically.")

        Result.success(
            BackupImportPreview(
                rawJson = trimmed,
                backupVersion = version,
                isLegacyV1 = isLegacyV1,
                sourceLabel = sourceLabel,
                accountName = accountName,
                accountEmail = accountEmail,
                tasksCount = tasksCount,
                habitsCount = habitsCount,
                healthLogsCount = healthLogsCount,
                medicationsCount = medicationsCount,
                financeLogsCount = financeLogsCount,
                notesCount = notesCount,
                notebooksCount = notebooksCount,
                occasionsCount = occasionsCount,
                wishlistCount = wishlistCount,
                stockTradesCount = stockTradesCount,
                badHabitsCount = badHabitsCount,
                tasbihCount = tasbihCount,
                hasPreferences = root.optJSONObject("appPreferences") != null,
                hasProfile = profileObj != null,
                migrationNotes = migrationNotes
            )
        )
    } catch (e: Exception) {
        Result.failure(IllegalArgumentException("Invalid JSON backup file: ${e.message ?: "Unable to parse"}"))
    }
}
