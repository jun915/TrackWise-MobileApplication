package com.example.receiver

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.HabitEntity
import com.example.data.TabletReminderEntity
import com.example.data.TaskEntity
import com.example.data.TasbihZikarStore
import com.example.data.TrackWiseDatabase
import com.example.utils.TrackWiseUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action

        // 1. System boot / package update / time change -> restore alarms & midnight clear
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            clearNotificationsIfNewDay(context)
            ensureAllNotificationChannels(context)
            scheduleMidnightClearAlarm(context)
            scheduleBackgroundReminderAlarm(context)
            rescheduleAllActiveReminders(context)
            return
        }

        // 2. Midnight reset
        if (action == ACTION_MIDNIGHT_CLEAR_NOTIFICATIONS) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancelAll()
            val todayStr = TrackWiseUtils.getTodayString().take(10)
            val clearPrefs = context.getSharedPreferences("trackwise_midnight_clear", Context.MODE_PRIVATE)
            clearPrefs.edit().putString("last_cleared_date", todayStr).apply()
            scheduleMidnightClearAlarm(context)

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    resetMissedHabitStreaksInBackground(context)
                    rescheduleAllActiveRemindersSuspend(context)
                    triggerWidgetUpdate(context)
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        // 3. Exact Task reminder wakeup
        if (action == ACTION_TASK_REMINDER) {
            val taskId = intent.getStringExtra("task_id")
            val optionLabel = intent.getStringExtra("option_label") ?: "On the day"
            val triggerDate = intent.getStringExtra("trigger_date")
            val triggerTime = intent.getStringExtra("trigger_time")
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TrackWise:TaskReminderWakeLock")
                wakeLock?.acquire(10000L)
                try {
                    val database = TrackWiseDatabase.getDatabase(context)
                    val dao = database.trackWiseDao()
                    val sharedPrefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                    val userId = sharedPrefs.getString("saved_user_id", null) ?: dao.getAllUsers().firstOrNull()?.id
                    if (userId != null && taskId != null) {
                        val task = dao.getTasksForUser(userId).firstOrNull { it.id == taskId }
                        if (task != null && task.remindMe && !task.completed && !task.notes.contains("[ARCHIVED]")) {
                            triggerTaskNotificationDirect(context, task, optionLabel, triggerDate, triggerTime)
                            // Schedule next upcoming trigger for multi-reminder tasks
                            scheduleTaskReminder(context, task)
                        }
                    }
                    checkAndTriggerNotifications(context)
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    if (wakeLock?.isHeld == true) {
                        try { wakeLock.release() } catch (_: Exception) {}
                    }
                    scheduleBackgroundReminderAlarm(context)
                    pendingResult.finish()
                }
            }
            return
        }

        // 4. Exact Habit reminder wakeup
        if (action == ACTION_HABIT_REMINDER) {
            val habitId = intent.getStringExtra("habit_id")
            val triggerTime = intent.getStringExtra("trigger_time")
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TrackWise:HabitReminderWakeLock")
                wakeLock?.acquire(10000L)
                try {
                    val database = TrackWiseDatabase.getDatabase(context)
                    val dao = database.trackWiseDao()
                    val sharedPrefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                    val userId = sharedPrefs.getString("saved_user_id", null) ?: dao.getAllUsers().firstOrNull()?.id
                    if (userId != null && habitId != null) {
                        val habit = dao.getHabitsForUser(userId).firstOrNull { it.id == habitId }
                        if (habit != null) {
                            triggerHabitNotificationDirect(context, habit, triggerTime)
                            scheduleHabitReminder(context, habit)
                        }
                    }
                    checkAndTriggerNotifications(context)
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    if (wakeLock?.isHeld == true) {
                        try { wakeLock.release() } catch (_: Exception) {}
                    }
                    scheduleBackgroundReminderAlarm(context)
                    pendingResult.finish()
                }
            }
            return
        }

        // 5. Exact Medicine reminder wakeup
        if (action == ACTION_MEDICINE_REMINDER) {
            val tabletId = intent.getStringExtra("tablet_id")
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TrackWise:MedicineReminderWakeLock")
                wakeLock?.acquire(10000L)
                try {
                    val database = TrackWiseDatabase.getDatabase(context)
                    val dao = database.trackWiseDao()
                    val sharedPrefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                    val userId = sharedPrefs.getString("saved_user_id", null) ?: dao.getAllUsers().firstOrNull()?.id
                    if (userId != null && tabletId != null) {
                        val tablet = dao.getTabletRemindersForUserFlow(userId).first().firstOrNull { it.id == tabletId }
                        if (tablet != null) {
                            triggerMedicineNotificationDirect(context, tablet)
                            scheduleMedicineReminder(context, tablet)
                        }
                    }
                    checkAndTriggerNotifications(context)
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    if (wakeLock?.isHeld == true) {
                        try { wakeLock.release() } catch (_: Exception) {}
                    }
                    scheduleBackgroundReminderAlarm(context)
                    pendingResult.finish()
                }
            }
            return
        }

        val notificationId = intent.getIntExtra("notification_id", -1)
        val notifManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Legacy swipe-dismiss actions: simply cancel cleanly (never re-post!)
        if (action == "com.example.action.NOTIFICATION_SWIPE_DISMISS" ||
            action == "com.example.action.NOTIFICATION_SWIPE_DISMISS_GOAL" ||
            action == "com.example.action.NOTIFICATION_SWIPE_DISMISS_BACKUP" ||
            action == ACTION_NOTIFICATION_DISMISS
        ) {
            if (notificationId != -1) {
                notifManager.cancel(notificationId)
            }
            return
        }

        // 6. Smart Snooze — preserves full deep-link, category, and one-tap actions
        if (action == ACTION_NOTIFICATION_SNOOZE) {
            if (notificationId != -1) {
                notifManager.cancel(notificationId)
            }
            val title = intent.getStringExtra("title") ?: "Snoozed Reminder"
            val message = intent.getStringExtra("message") ?: "Time to follow up on your reminder."
            val targetTab = intent.getStringExtra("target_tab") ?: "dashboard"
            val targetSubTab = intent.getIntExtra("target_sub_tab", 0)
            val targetUtilityTab = intent.getIntExtra("target_utility_tab", -1)
            val zikarId = intent.getStringExtra("zikar_id")
            val taskId = intent.getStringExtra("task_id")
            val habitId = intent.getStringExtra("habit_id")
            val tabletId = intent.getStringExtra("tablet_id")
            val channelCategory = intent.getStringExtra("channel_category") ?: CATEGORY_GENERAL
            val isOccasion = intent.getBooleanExtra("is_occasion", false)

            val snoozeMinutes = getSnoozeMinutes(context)
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
                setAction(ACTION_TRIGGER_SNOOZE)
                putExtra("title", title)
                putExtra("message", message)
                putExtra("notification_id", notificationId)
                putExtra("target_tab", targetTab)
                putExtra("target_sub_tab", targetSubTab)
                if (targetUtilityTab != -1) putExtra("target_utility_tab", targetUtilityTab)
                if (zikarId != null) putExtra("zikar_id", zikarId)
                if (taskId != null) putExtra("task_id", taskId)
                if (habitId != null) putExtra("habit_id", habitId)
                if (tabletId != null) putExtra("tablet_id", tabletId)
                putExtra("channel_category", channelCategory)
                putExtra("is_occasion", isOccasion)
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val requestCode = ((notificationId.takeIf { it != -1 } ?: title.hashCode()) and 0x0FFFFFFF) + 100000
            val pendingSnooze = PendingIntent.getBroadcast(context, requestCode, snoozeIntent, flags)

            val triggerTime = System.currentTimeMillis() + snoozeMinutes * 60_000L
            scheduleExactOrFallback(alarmManager, triggerTime, pendingSnooze)
            return
        }

        // 7. Trigger Snoozed Notification (checks if already completed before alerting)
        if (action == ACTION_TRIGGER_SNOOZE) {
            val rawTitle = intent.getStringExtra("title") ?: "Snoozed Reminder"
            val title = if (rawTitle.startsWith("Snoozed:")) rawTitle else "Snoozed: $rawTitle"
            val message = intent.getStringExtra("message") ?: "Time to follow up on your reminder."
            val originalId = intent.getIntExtra("notification_id", System.currentTimeMillis().toInt())
            val targetTab = intent.getStringExtra("target_tab") ?: "dashboard"
            val targetSubTab = intent.getIntExtra("target_sub_tab", 0)
            val targetUtilityTab = intent.getIntExtra("target_utility_tab", -1)
            val zikarId = intent.getStringExtra("zikar_id")
            val taskId = intent.getStringExtra("task_id")
            val habitId = intent.getStringExtra("habit_id")
            val tabletId = intent.getStringExtra("tablet_id")
            val channelCategory = intent.getStringExtra("channel_category") ?: CATEGORY_GENERAL
            val isOccasion = intent.getBooleanExtra("is_occasion", false)

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    if (isEntityAlreadyCompletedToday(context, taskId, habitId, tabletId)) {
                        return@launch
                    }
                    showUserFriendlyNotification(
                        context = context,
                        title = title,
                        message = message,
                        targetTab = targetTab,
                        targetSubTab = targetSubTab,
                        passedNotificationId = originalId,
                        channelCategory = channelCategory,
                        taskId = taskId,
                        tabletId = tabletId,
                        habitId = habitId,
                        isOccasion = isOccasion,
                        targetUtilityTab = targetUtilityTab,
                        zikarId = zikarId,
                        canSnooze = !isOccasion,
                        bypassQuietHours = true // User explicitly requested snooze
                    )
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        // 8. Stock alert
        if (action == ACTION_TRIGGER_STOCK_ALERT) {
            val title = intent.getStringExtra("title") ?: "Stock Market Update"
            val message = intent.getStringExtra("message") ?: "Your stock status has updated!"
            val originalId = intent.getIntExtra("notification_id", System.currentTimeMillis().toInt())

            showUserFriendlyNotification(
                context = context,
                title = title,
                message = message,
                targetTab = "stock_market",
                targetSubTab = 0,
                passedNotificationId = originalId,
                channelCategory = CATEGORY_GENERAL,
                canSnooze = false
            )
            return
        }

        // 9. One-tap Complete / Check In / Mark Taken
        if (action == ACTION_NOTIFICATION_COMPLETE) {
            if (notificationId != -1) {
                notifManager.cancel(notificationId)
            }
            val taskId = intent.getStringExtra("task_id")
            val tabletId = intent.getStringExtra("tablet_id")
            val habitId = intent.getStringExtra("habit_id")
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val database = TrackWiseDatabase.getDatabase(context)
                    val dao = database.trackWiseDao()

                    val sharedPrefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                    val userId = sharedPrefs.getString("saved_user_id", null) ?: dao.getAllUsers().firstOrNull()?.id

                    if (userId != null) {
                        if (taskId != null) {
                            val task = dao.getTasksForUser(userId).firstOrNull { it.id == taskId }
                            if (task != null && !task.completed) {
                                val completedTimestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                                dao.insertTask(task.copy(completed = true, completedAt = completedTimestamp))
                                cancelTaskReminder(context, task.id)
                            }
                        } else if (tabletId != null) {
                            val tablet = dao.getTabletRemindersForUserFlow(userId).first().firstOrNull { it.id == tabletId }
                            if (tablet != null) {
                                val todayStr = TrackWiseUtils.getTodayString().take(10)
                                val completedDates = parseJsonStringList(tablet.completedDatesJson).toMutableList()
                                if (!completedDates.contains(todayStr)) {
                                    completedDates.add(todayStr)
                                    val updatedJson = JSONArray(completedDates).toString()
                                    dao.insertTabletReminder(tablet.copy(completedDatesJson = updatedJson))
                                }
                            }
                        } else if (habitId != null) {
                            val habit = dao.getHabitsForUser(userId).firstOrNull { it.id == habitId }
                            if (habit != null) {
                                val todayStr = TrackWiseUtils.getTodayString()
                                val days = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson).toMutableList()
                                val target = if (habit.isMultipleTimesPerDay) habit.multipleTimesTarget.coerceAtLeast(1) else 1
                                if (days.count { it == todayStr } < target) {
                                    days.add(todayStr)
                                    val currentStreak = TrackWiseUtils.calculateHabitStreak(habit, days, todayStr)
                                    val maxStreak = maxOf(habit.maxStreak, currentStreak)

                                    val currentBadges = TrackWiseUtils.deserializeIntList(habit.badgesEarnedJson).toMutableList()
                                    com.example.ui.HABIT_STREAK_MILESTONE_DAYS.forEach { milestone ->
                                        if (maxStreak >= milestone && !currentBadges.contains(milestone)) {
                                            currentBadges.add(milestone)
                                        }
                                    }

                                    val updated = habit.copy(
                                        daysCompletedJson = TrackWiseUtils.serializeStringList(days),
                                        streak = currentStreak,
                                        maxStreak = maxStreak,
                                        badgesEarnedJson = TrackWiseUtils.serializeIntList(currentBadges)
                                    )
                                    dao.insertHabit(updated)
                                }
                            }
                        }
                        triggerWidgetUpdate(context)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        // 10. Periodic background check
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TrackWise:ReminderWakeLock")
            wakeLock?.acquire(10000L)
            try {
                triggerWidgetUpdate(context)
                checkAndTriggerNotifications(context)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (wakeLock?.isHeld == true) {
                    try { wakeLock.release() } catch (_: Exception) {}
                }
                scheduleBackgroundReminderAlarm(context)
                pendingResult.finish()
            }
        }
    }

    private suspend fun isEntityAlreadyCompletedToday(
        context: Context,
        taskId: String?,
        habitId: String?,
        tabletId: String?
    ): Boolean {
        if (taskId == null && habitId == null && tabletId == null) return false
        return try {
            val database = TrackWiseDatabase.getDatabase(context)
            val dao = database.trackWiseDao()
            val sharedPrefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
            val userId = sharedPrefs.getString("saved_user_id", null) ?: dao.getAllUsers().firstOrNull()?.id ?: return false
            val todayStr = TrackWiseUtils.getTodayString().take(10)

            when {
                taskId != null -> {
                    val task = dao.getTasksForUser(userId).firstOrNull { it.id == taskId }
                    task == null || task.completed || task.notes.contains("[ARCHIVED]")
                }
                habitId != null -> {
                    val habit = dao.getHabitsForUser(userId).firstOrNull { it.id == habitId } ?: return true
                    if (TrackWiseUtils.isHabitPausedOnDate(habit, todayStr)) return true
                    val completedDays = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
                    val target = if (habit.isMultipleTimesPerDay) habit.multipleTimesTarget.coerceAtLeast(1) else 1
                    completedDays.count { it == todayStr } >= target
                }
                tabletId != null -> {
                    val tablet = dao.getTabletRemindersForUserFlow(userId).first().firstOrNull { it.id == tabletId } ?: return true
                    parseJsonStringList(tablet.completedDatesJson).contains(todayStr)
                }
                else -> false
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun triggerTaskNotificationDirect(
        context: Context,
        task: TaskEntity,
        optionLabel: String,
        triggerDate: String?,
        triggerTime: String?
    ) {
        val todayStr = TrackWiseUtils.getTodayString().take(10)
        val resolvedDate = triggerDate ?: task.deadline.take(10).ifBlank { todayStr }
        val resolvedTime = triggerTime ?: parseTo24HourTime(task.reminderTime) ?: "09:00"
        val key = taskDedupKey(task.id, optionLabel, resolvedDate, resolvedTime)
        val notifiedPrefs = context.getSharedPreferences(NOTIFIED_PREFS, Context.MODE_PRIVATE)
        if (notifiedPrefs.getBoolean(key, false)) return
        notifiedPrefs.edit().putBoolean(key, true).apply()

        val notifTitle = if (optionLabel.equals("Custom", ignoreCase = true) ||
            optionLabel.equals("On the day", ignoreCase = true) ||
            optionLabel.equals("At time of event", ignoreCase = true)
        ) {
            "Task Reminder: ${task.title}"
        } else {
            "Task Reminder ($optionLabel): ${task.title}"
        }
        val details = buildString {
            append("${task.project.ifBlank { "General" }} • ${task.priority.uppercase()} priority")
            if (task.description.isNotBlank()) append("\n${task.description}")
        }

        showUserFriendlyNotification(
            context = context,
            title = notifTitle,
            message = details,
            targetTab = "workspace",
            targetSubTab = 0,
            passedNotificationId = key.hashCode(),
            channelCategory = CATEGORY_TASKS,
            taskId = task.id,
            canSnooze = true
        )
    }

    private fun triggerHabitNotificationDirect(
        context: Context,
        habit: HabitEntity,
        triggerTime: String?
    ) {
        val todayStr = TrackWiseUtils.getTodayString().take(10)
        if (!habit.remindMe || TrackWiseUtils.isHabitPausedOnDate(habit, todayStr)) return
        if (!TrackWiseUtils.shouldShowHabitOnDate(habit, todayStr)) return

        val completedDays = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
        val target = if (habit.isMultipleTimesPerDay) habit.multipleTimesTarget.coerceAtLeast(1) else 1
        if (completedDays.count { it == todayStr } >= target) return

        val rTime24 = triggerTime ?: parseTo24HourTime(habit.reminderTime?.split(",")?.firstOrNull()) ?: return
        val key = "habit-${habit.id}-$todayStr-$rTime24"
        val notifiedPrefs = context.getSharedPreferences(NOTIFIED_PREFS, Context.MODE_PRIVATE)
        if (notifiedPrefs.getBoolean(key, false)) return
        notifiedPrefs.edit().putBoolean(key, true).apply()

        val cleanHabitNotes = TrackWiseUtils.getCleanHabitNotes(habit.notes)
        val message = buildString {
            append("${habit.category} • ${habit.streak}-day streak")
            if (habit.quote.isNotBlank()) append("\n\"${habit.quote}\"")
            else if (cleanHabitNotes.isNotBlank()) append("\n$cleanHabitNotes")
        }

        showUserFriendlyNotification(
            context = context,
            title = "Habit: ${habit.name}",
            message = message,
            targetTab = "workspace",
            targetSubTab = 1,
            passedNotificationId = key.hashCode(),
            channelCategory = CATEGORY_HABITS,
            habitId = habit.id,
            canSnooze = true
        )
    }

    private fun triggerMedicineNotificationDirect(
        context: Context,
        tablet: TabletReminderEntity
    ) {
        val todayStr = TrackWiseUtils.getTodayString().take(10)
        val rTime24 = parseTo24HourTime(tablet.timeOfDay) ?: return
        val completedDates = parseJsonStringList(tablet.completedDatesJson)
        if (completedDates.contains(todayStr)) return

        val key = "tablet-${tablet.id}-$todayStr-$rTime24"
        val notifiedPrefs = context.getSharedPreferences(NOTIFIED_PREFS, Context.MODE_PRIVATE)
        if (notifiedPrefs.getBoolean(key, false)) return
        notifiedPrefs.edit().putBoolean(key, true).apply()

        val cleanNotes = tablet.notes?.trim().orEmpty()
        val message = buildString {
            append("Time to take ${tablet.tabletName}")
            if (tablet.dosage.isNotBlank()) append(" (${tablet.dosage})")
            if (cleanNotes.isNotBlank()) append("\n$cleanNotes")
        }

        showUserFriendlyNotification(
            context = context,
            title = "Medication Reminder: ${tablet.tabletName}",
            message = message,
            targetTab = "health",
            targetSubTab = 4, // HealthTab.MEDICINE.index
            passedNotificationId = key.hashCode(),
            channelCategory = CATEGORY_MEDICATIONS,
            tabletId = tablet.id,
            canSnooze = true
        )
    }

    companion object {
        const val ACTION_TASK_REMINDER = "com.example.action.TASK_REMINDER"
        const val ACTION_HABIT_REMINDER = "com.example.action.HABIT_REMINDER"
        const val ACTION_MEDICINE_REMINDER = "com.example.action.MEDICINE_REMINDER"
        const val ACTION_MIDNIGHT_CLEAR_NOTIFICATIONS = "com.example.action.MIDNIGHT_CLEAR_NOTIFICATIONS"
        const val ACTION_NOTIFICATION_COMPLETE = "com.example.action.NOTIFICATION_COMPLETE"
        const val ACTION_NOTIFICATION_SNOOZE = "com.example.action.NOTIFICATION_SNOOZE"
        const val ACTION_NOTIFICATION_DISMISS = "com.example.action.NOTIFICATION_DISMISS"
        const val ACTION_TRIGGER_SNOOZE = "com.example.action.TRIGGER_SNOOZE"
        const val ACTION_TRIGGER_STOCK_ALERT = "com.example.action.TRIGGER_STOCK_ALERT"

        const val CATEGORY_TASKS = "tasks"
        const val CATEGORY_HABITS = "habits"
        const val CATEGORY_HEALTH = "health"
        const val CATEGORY_MEDICATIONS = "medications"
        const val CATEGORY_GENERAL = "general"

        private const val SESSION_PREFS = "trackwise_session"
        private const val NOTIFIED_PREFS = "notified_reminders"

        const val PREF_QUIET_HOURS_ENABLED = "quiet_hours_enabled"
        const val PREF_QUIET_HOURS_START = "quiet_hours_start"
        const val PREF_QUIET_HOURS_END = "quiet_hours_end"
        const val PREF_QUIET_HOURS_ALLOW_MEDS = "quiet_hours_allow_meds"
        const val PREF_SNOOZE_MINUTES = "notification_snooze_minutes"

        fun getSnoozeMinutes(context: Context): Int {
            val prefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
            return prefs.getInt(PREF_SNOOZE_MINUTES, 10).coerceIn(5, 60)
        }

        fun isSuppressedByQuietHours(context: Context, channelCategory: String): Boolean {
            val prefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
            if (!prefs.getBoolean(PREF_QUIET_HOURS_ENABLED, false)) return false
            val allowMeds = prefs.getBoolean(PREF_QUIET_HOURS_ALLOW_MEDS, true)
            if (channelCategory == CATEGORY_MEDICATIONS && allowMeds) return false

            val startStr = prefs.getString(PREF_QUIET_HOURS_START, "22:00") ?: "22:00"
            val endStr = prefs.getString(PREF_QUIET_HOURS_END, "07:00") ?: "07:00"
            val startMin = parseMinutesOfDay(startStr) ?: (22 * 60)
            val endMin = parseMinutesOfDay(endStr) ?: (7 * 60)
            if (startMin == endMin) return false

            val now = Calendar.getInstance()
            val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            return if (startMin > endMin) {
                nowMin >= startMin || nowMin < endMin
            } else {
                nowMin >= startMin && nowMin < endMin
            }
        }

        private fun parseMinutesOfDay(timeStr: String): Int? {
            val time24 = parseTo24HourTime(timeStr) ?: return null
            val parts = time24.split(":")
            if (parts.size < 2) return null
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            return h * 60 + m
        }

        private fun getSoundRawId(soundName: String): Int = when (soundName) {
            "iPhone" -> com.example.R.raw.i_phone
            "Messages" -> com.example.R.raw.messages
            "Notification" -> com.example.R.raw.notification
            "Soft Notification" -> com.example.R.raw.soft_notification
            "Cute Sound" -> com.example.R.raw.cute_sound
            else -> 0
        }

        fun resolveChannelId(context: Context, category: String): String {
            val prefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
            val soundName = prefs.getString("alarm_sound", "iPhone") ?: "iPhone"
            val rawId = getSoundRawId(soundName)
            val suffix = if (rawId != 0 && soundName != "None") {
                soundName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_')
            } else {
                "silent"
            }
            return "trackwise_ch_${category}_$suffix"
        }

        private fun channelMetadata(category: String): Pair<String, String> = when (category) {
            CATEGORY_TASKS -> "Tasks & Deadlines" to "Task due dates, reminders, and follow-ups"
            CATEGORY_HABITS -> "Habits & Streaks" to "Daily habit check-ins and streak reminders"
            CATEGORY_HEALTH -> "Health & Wellness" to "Hydration, sleep, wellness, and health alerts"
            CATEGORY_MEDICATIONS -> "Medications & Doses" to "Scheduled medicine and supplement reminders"
            else -> "General & Backups" to "Occasions, notes, backups, and app updates"
        }

        fun ensureNotificationChannel(context: Context, category: String): String {
            val channelId = resolveChannelId(context, category)
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (notificationManager.getNotificationChannel(channelId) == null) {
                    val prefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                    val soundName = prefs.getString("alarm_sound", "iPhone") ?: "iPhone"
                    val rawId = getSoundRawId(soundName)
                    val vibrationAllowed = prefs.getBoolean("vibration_enabled", true) &&
                        prefs.getBoolean("vibrate_on_notification", true)
                    val (displayName, desc) = channelMetadata(category)
                    val importance = if (category == CATEGORY_GENERAL) {
                        NotificationManager.IMPORTANCE_DEFAULT
                    } else {
                        NotificationManager.IMPORTANCE_HIGH
                    }

                    val channel = NotificationChannel(channelId, displayName, importance).apply {
                        description = desc
                        enableVibration(vibrationAllowed)
                        if (vibrationAllowed) {
                            vibrationPattern = longArrayOf(0, 120, 60, 120)
                        }
                        if (rawId != 0 && soundName != "None") {
                            val soundUri = Uri.parse("android.resource://${context.packageName}/$rawId")
                            val audioAttributes = AudioAttributes.Builder()
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                                .build()
                            setSound(soundUri, audioAttributes)
                        } else {
                            setSound(null, null)
                        }
                    }
                    notificationManager.createNotificationChannel(channel)
                }
            }
            return channelId
        }

        fun ensureAllNotificationChannels(context: Context) {
            listOf(
                CATEGORY_TASKS,
                CATEGORY_HABITS,
                CATEGORY_HEALTH,
                CATEGORY_MEDICATIONS,
                CATEGORY_GENERAL
            ).forEach { ensureNotificationChannel(context, it) }
        }

        fun inferCategoryFromTitle(title: String): String = when {
            title.contains("Medication", ignoreCase = true) ||
                title.contains("Tablet", ignoreCase = true) ||
                title.contains("Medicine", ignoreCase = true) ||
                title.contains("Dose", ignoreCase = true) -> CATEGORY_MEDICATIONS
            title.contains("Task", ignoreCase = true) -> CATEGORY_TASKS
            title.contains("Habit", ignoreCase = true) ||
                title.contains("Zikar", ignoreCase = true) ||
                title.contains("Streak", ignoreCase = true) -> CATEGORY_HABITS
            title.contains("Health", ignoreCase = true) ||
                title.contains("Water", ignoreCase = true) ||
                title.contains("Weight", ignoreCase = true) ||
                title.contains("Sleep", ignoreCase = true) ||
                title.contains("Vital", ignoreCase = true) -> CATEGORY_HEALTH
            else -> CATEGORY_GENERAL
        }

        fun showUserFriendlyNotification(
            context: Context,
            title: String,
            message: String,
            targetTab: String = "dashboard",
            targetSubTab: Int = 0,
            passedNotificationId: Int = System.currentTimeMillis().toInt(),
            channelCategory: String = inferCategoryFromTitle(title),
            taskId: String? = null,
            tabletId: String? = null,
            habitId: String? = null,
            isOccasion: Boolean = false,
            targetUtilityTab: Int = -1,
            zikarId: String? = null,
            canSnooze: Boolean = false,
            bypassQuietHours: Boolean = false
        ): Boolean {
            if (!bypassQuietHours && isSuppressedByQuietHours(context, channelCategory)) {
                return false
            }

            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = ensureNotificationChannel(context, channelCategory)
            val notificationId = (passedNotificationId and 0x7FFFFFFF).coerceAtLeast(1)

            val iconId = context.resources.getIdentifier("ic_launcher", "mipmap", context.packageName)
            val smallIcon = if (iconId != 0) iconId else android.R.drawable.ic_dialog_info

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("target_tab", targetTab)
                putExtra("target_sub_tab", targetSubTab)
                if (targetUtilityTab != -1) putExtra("target_utility_tab", targetUtilityTab)
                if (zikarId != null) putExtra("zikar_id", zikarId)
            }

            val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }

            val contentPendingIntent = PendingIntent.getActivity(context, notificationId, openIntent, piFlags)

            val notifExtras = Bundle().apply {
                if (taskId != null) putString("task_id", taskId)
                if (tabletId != null) putString("tablet_id", tabletId)
                if (habitId != null) putString("habit_id", habitId)
                if (zikarId != null) putString("zikar_id", zikarId)
                putString("channel_category", channelCategory)
            }

            val sharedPrefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
            val soundName = sharedPrefs.getString("alarm_sound", "iPhone") ?: "iPhone"
            val rawId = getSoundRawId(soundName)
            val vibrationAllowed = sharedPrefs.getBoolean("vibration_enabled", true) &&
                sharedPrefs.getBoolean("vibrate_on_notification", true)

            val priority = if (channelCategory == CATEGORY_GENERAL) {
                NotificationCompat.PRIORITY_DEFAULT
            } else {
                NotificationCompat.PRIORITY_HIGH
            }

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(smallIcon)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(priority)
                .setAutoCancel(true)
                .setOngoing(false)
                .setOnlyAlertOnce(false)
                .addExtras(notifExtras)
                .setContentIntent(contentPendingIntent)

            if (vibrationAllowed) {
                builder.setVibrate(longArrayOf(0, 120, 60, 120))
            } else {
                builder.setVibrate(longArrayOf(0L))
            }

            if (rawId != 0 && soundName != "None") {
                val soundUri = Uri.parse("android.resource://${context.packageName}/$rawId")
                builder.setSound(soundUri)
            }

            // Contextual one-tap action button
            if (!isOccasion && (taskId != null || tabletId != null || habitId != null)) {
                val actionLabel = when {
                    tabletId != null -> "Mark Taken"
                    habitId != null -> "Check In"
                    else -> "Mark Done"
                }
                val completeIntent = Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_NOTIFICATION_COMPLETE
                    putExtra("notification_id", notificationId)
                    if (taskId != null) putExtra("task_id", taskId)
                    if (tabletId != null) putExtra("tablet_id", tabletId)
                    if (habitId != null) putExtra("habit_id", habitId)
                }
                val completePendingIntent = PendingIntent.getBroadcast(
                    context,
                    (notificationId and 0x0FFFFFFF) + 2000,
                    completeIntent,
                    piFlags
                )
                builder.addAction(0, actionLabel, completePendingIntent)
            }

            // Smart Snooze preserving all context
            if (canSnooze && !isOccasion) {
                val snoozeMin = getSnoozeMinutes(context)
                val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_NOTIFICATION_SNOOZE
                    putExtra("notification_id", notificationId)
                    putExtra("title", title)
                    putExtra("message", message)
                    putExtra("target_tab", targetTab)
                    putExtra("target_sub_tab", targetSubTab)
                    if (targetUtilityTab != -1) putExtra("target_utility_tab", targetUtilityTab)
                    if (zikarId != null) putExtra("zikar_id", zikarId)
                    if (taskId != null) putExtra("task_id", taskId)
                    if (habitId != null) putExtra("habit_id", habitId)
                    if (tabletId != null) putExtra("tablet_id", tabletId)
                    putExtra("channel_category", channelCategory)
                    putExtra("is_occasion", isOccasion)
                }
                val snoozePendingIntent = PendingIntent.getBroadcast(
                    context,
                    (notificationId and 0x0FFFFFFF) + 3000,
                    snoozeIntent,
                    piFlags
                )
                builder.addAction(0, "Snooze (${snoozeMin}m)", snoozePendingIntent)
            }

            try {
                notificationManager.notify(notificationId, builder.build())
            } catch (se: SecurityException) {
                se.printStackTrace()
                return false
            }

            if (vibrationAllowed) {
                try {
                    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                        vibratorManager?.defaultVibrator
                    } else {
                        @Suppress("DEPRECATION")
                        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    }
                    if (vibrator != null && vibrator.hasVibrator()) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            vibrator.vibrate(VibrationEffect.createOneShot(90, VibrationEffect.DEFAULT_AMPLITUDE))
                        } else {
                            @Suppress("DEPRECATION")
                            vibrator.vibrate(90)
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            return true
        }

        fun sendTestNotification(context: Context): Boolean {
            val snoozeMin = getSnoozeMinutes(context)
            return showUserFriendlyNotification(
                context = context,
                title = "TrackWise Test Notification",
                message = "Alerts are working smoothly! You can swipe this away normally or tap Snooze (${snoozeMin}m) to test snoozing.",
                targetTab = "dashboard",
                targetSubTab = 0,
                passedNotificationId = 987654,
                channelCategory = CATEGORY_GENERAL,
                canSnooze = true,
                bypassQuietHours = true
            )
        }

        suspend fun checkAndTriggerNotifications(context: Context) {
            clearNotificationsIfNewDay(context)

            val database = TrackWiseDatabase.getDatabase(context)
            val dao = database.trackWiseDao()

            val sharedPrefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
            val userId = sharedPrefs.getString("saved_user_id", null) ?: dao.getAllUsers().firstOrNull()?.id ?: return

            val todayStr = TrackWiseUtils.getTodayString().take(10)
            val notifiedPrefs = context.getSharedPreferences(NOTIFIED_PREFS, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val sdfFull = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            val triggerWindowMs = 15 * 60 * 1000L

            // 1. Tasks
            val tasks = dao.getTasksForUser(userId)
            tasks.forEach { task ->
                if (task.remindMe && !task.completed && !task.notes.contains("[ARCHIVED]")) {
                    val triggers = calculateTaskReminderTriggers(task)
                    triggers.forEach { trigger ->
                        val triggerMillis = try {
                            sdfFull.parse("${trigger.triggerDate} ${trigger.triggerTime24}")?.time
                        } catch (e: Exception) { null }

                        if (triggerMillis != null) {
                            val key = taskDedupKey(task.id, trigger.optionLabel, trigger.triggerDate, trigger.triggerTime24)
                            if (!notifiedPrefs.getBoolean(key, false) && now >= triggerMillis) {
                                notifiedPrefs.edit().putBoolean(key, true).apply()
                                if (now - triggerMillis <= triggerWindowMs) {
                                    val notifTitle = if (trigger.optionLabel.equals("Custom", ignoreCase = true) ||
                                        trigger.optionLabel.equals("On the day", ignoreCase = true) ||
                                        trigger.optionLabel.equals("At time of event", ignoreCase = true)
                                    ) {
                                        "Task Reminder: ${task.title}"
                                    } else {
                                        "Task Reminder (${trigger.optionLabel}): ${task.title}"
                                    }
                                    val details = buildString {
                                        append("${task.project.ifBlank { "General" }} • ${task.priority.uppercase()} priority")
                                        if (task.description.isNotBlank()) append("\n${task.description}")
                                    }
                                    showUserFriendlyNotification(
                                        context = context,
                                        title = notifTitle,
                                        message = details,
                                        targetTab = "workspace",
                                        targetSubTab = 0,
                                        passedNotificationId = key.hashCode(),
                                        channelCategory = CATEGORY_TASKS,
                                        taskId = task.id,
                                        canSnooze = true
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Habits
            val habits = dao.getHabitsForUser(userId)
            habits.forEach { habit ->
                if (habit.remindMe && !habit.reminderTime.isNullOrBlank() && !TrackWiseUtils.isHabitPausedOnDate(habit, todayStr)) {
                    val isDueToday = TrackWiseUtils.shouldShowHabitOnDate(habit, todayStr)
                    val completedDays = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
                    val target = if (habit.isMultipleTimesPerDay) habit.multipleTimesTarget.coerceAtLeast(1) else 1
                    val isCompletedToday = completedDays.count { it == todayStr } >= target
                    if (isDueToday && !isCompletedToday) {
                        val timesList = habit.reminderTime.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        timesList.forEach { timeItem ->
                            val rTime24 = parseTo24HourTime(timeItem)
                            if (rTime24 != null) {
                                val triggerMillis = try {
                                    sdfFull.parse("$todayStr $rTime24")?.time
                                } catch (e: Exception) { null }

                                if (triggerMillis != null) {
                                    val key = "habit-${habit.id}-$todayStr-$rTime24"
                                    if (!notifiedPrefs.getBoolean(key, false) && now >= triggerMillis) {
                                        notifiedPrefs.edit().putBoolean(key, true).apply()
                                        if (now - triggerMillis <= triggerWindowMs) {
                                            val cleanHabitNotes = TrackWiseUtils.getCleanHabitNotes(habit.notes)
                                            val msg = buildString {
                                                append("${habit.category} • ${habit.streak}-day streak")
                                                if (habit.quote.isNotBlank()) append("\n\"${habit.quote}\"")
                                                else if (cleanHabitNotes.isNotBlank()) append("\n$cleanHabitNotes")
                                            }
                                            showUserFriendlyNotification(
                                                context = context,
                                                title = "Habit: ${habit.name}",
                                                message = msg,
                                                targetTab = "workspace",
                                                targetSubTab = 1,
                                                passedNotificationId = key.hashCode(),
                                                channelCategory = CATEGORY_HABITS,
                                                habitId = habit.id,
                                                canSnooze = true
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Wishlist
            val wishlist = dao.getWishlistForUserFlow(userId).first()
            wishlist.forEach { item ->
                if (item.remindMe && !item.purchased) {
                    val rDate = item.reminderDate?.take(10)
                    val rTime24 = parseTo24HourTime(item.reminderTime)
                    if (!rDate.isNullOrBlank() && rTime24 != null) {
                        val triggerMillis = try {
                            sdfFull.parse("$rDate $rTime24")?.time
                        } catch (e: Exception) { null }

                        if (triggerMillis != null) {
                            val key = "wish-${item.id}-$rDate-$rTime24"
                            if (!notifiedPrefs.getBoolean(key, false) && now >= triggerMillis) {
                                notifiedPrefs.edit().putBoolean(key, true).apply()
                                if (now - triggerMillis <= triggerWindowMs) {
                                    showUserFriendlyNotification(
                                        context = context,
                                        title = "Wishlist Reminder: ${item.title}",
                                        message = "Price: ₹${item.price} • Priority: ${item.priority.uppercase()}${if (!item.link.isNullOrBlank()) " • Link available" else ""}",
                                        targetTab = "workspace",
                                        targetSubTab = 2,
                                        passedNotificationId = key.hashCode(),
                                        channelCategory = CATEGORY_GENERAL,
                                        canSnooze = true
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Occasions
            val birthdays = dao.getBirthdaysForUserFlow(userId).first()
            birthdays.forEach { bday ->
                if (bday.remindMe) {
                    val daysUntil = TrackWiseUtils.getDaysUntil(bday)
                    val options = bday.reminderOptions?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
                    val activeOptions = if (options.isEmpty() || options.contains("None")) emptyList() else options

                    activeOptions.forEach { option ->
                        val shouldTrigger = when (option) {
                            "On the day (09:00)" -> daysUntil == 0
                            "1 day early (09:00)" -> daysUntil == 1
                            "2 days early (09:00)" -> daysUntil == 2
                            "3 days early (09:00)" -> daysUntil == 3
                            "1 week early (09:00)" -> daysUntil == 7
                            else -> false
                        }
                        if (shouldTrigger) {
                            val triggerMillis = try {
                                sdfFull.parse("$todayStr 09:00")?.time
                            } catch (e: Exception) { null }

                            if (triggerMillis != null) {
                                val optionKey = option.replace(" ", "_").lowercase(Locale.US)
                                val key = "bday-${bday.id}-$todayStr-$optionKey"
                                if (!notifiedPrefs.getBoolean(key, false) && now >= triggerMillis) {
                                    notifiedPrefs.edit().putBoolean(key, true).apply()
                                    if (now - triggerMillis <= triggerWindowMs) {
                                        val cleanGift = bday.giftIdea?.takeIf { it.isNotBlank() && it != "null" }
                                        showUserFriendlyNotification(
                                            context = context,
                                            title = "Occasion Reminder: ${bday.name}",
                                            message = "${bday.category.split("|").getOrNull(0) ?: "Occasion"} • $option • Date: ${bday.date}${if (cleanGift != null) "\nGift Idea: $cleanGift" else ""}",
                                            targetTab = "workspace",
                                            targetSubTab = 3,
                                            passedNotificationId = key.hashCode(),
                                            channelCategory = CATEGORY_GENERAL,
                                            isOccasion = true,
                                            canSnooze = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Medications / Tablet Reminders
            val tabletReminders = dao.getTabletRemindersForUserFlow(userId).first()
            tabletReminders.forEach { tablet ->
                val rTime24 = parseTo24HourTime(tablet.timeOfDay) ?: return@forEach
                val triggerMillis = try {
                    sdfFull.parse("$todayStr $rTime24")?.time
                } catch (e: Exception) { null }

                if (triggerMillis != null) {
                    val completedDates = parseJsonStringList(tablet.completedDatesJson)
                    if (!completedDates.contains(todayStr)) {
                        val key = "tablet-${tablet.id}-$todayStr-$rTime24"
                        if (!notifiedPrefs.getBoolean(key, false) && now >= triggerMillis) {
                            notifiedPrefs.edit().putBoolean(key, true).apply()
                            if (now - triggerMillis <= triggerWindowMs) {
                                val cleanNotes = tablet.notes?.trim()?.takeIf { it.isNotBlank() && it != "null" }.orEmpty()
                                val msg = buildString {
                                    append("Time to take ${tablet.tabletName}")
                                    if (tablet.dosage.isNotBlank()) append(" (${tablet.dosage})")
                                    if (cleanNotes.isNotBlank()) append("\n$cleanNotes")
                                }
                                showUserFriendlyNotification(
                                    context = context,
                                    title = "Medication Reminder: ${tablet.tabletName}",
                                    message = msg,
                                    targetTab = "health",
                                    targetSubTab = 4, // HealthTab.MEDICINE.index
                                    passedNotificationId = key.hashCode(),
                                    channelCategory = CATEGORY_MEDICATIONS,
                                    tabletId = tablet.id,
                                    canSnooze = true
                                )
                            }
                        }
                    }
                }
            }

            // 6. Notes
            try {
                val notesList = dao.getAllNotesForUserFlow(userId).first()
                notesList.forEach { note ->
                    val rDate = note.reminderDate?.take(10)
                    val rTimeRaw = note.reminderTime?.trim() ?: ""
                    val rTime24 = parseTo24HourTime(rTimeRaw) ?: rTimeRaw
                    if (!rDate.isNullOrBlank() && rTime24.isNotBlank()) {
                        val triggerMillis = try {
                            sdfFull.parse("$rDate $rTime24")?.time
                        } catch (e: Exception) { null }

                        if (triggerMillis != null) {
                            val key = "note-${note.id}-$rDate-$rTime24"
                            if (!notifiedPrefs.getBoolean(key, false) && now >= triggerMillis) {
                                notifiedPrefs.edit().putBoolean(key, true).apply()
                                if (now - triggerMillis <= triggerWindowMs) {
                                    showUserFriendlyNotification(
                                        context = context,
                                        title = "Note Reminder: ${note.title}",
                                        message = if (note.content.isNotBlank()) note.content.take(140) else "You have a note reminder set for today.",
                                        targetTab = "notes",
                                        targetSubTab = 0,
                                        passedNotificationId = key.hashCode(),
                                        channelCategory = CATEGORY_GENERAL,
                                        canSnooze = true
                                    )
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            // 7. Tasbih Quick Select Zikar Reminders
            try {
                val zikars = TasbihZikarStore.loadZikars(context, todayStr)
                zikars.forEach { zikar ->
                    if (zikar.remindMe && !zikar.reminderTime.isNullOrBlank()) {
                        val isDueToday = TasbihZikarStore.shouldShowZikarOnDate(zikar, todayStr)
                        val periodKey = TasbihZikarStore.getCurrentPeriodKey(zikar, todayStr)
                        val isCompleted = zikar.isCompletedForPeriod(periodKey)
                        if (isDueToday && !isCompleted) {
                            val timesList = zikar.reminderTime.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                            timesList.forEach { timeItem ->
                                val rTime24 = parseTo24HourTime(timeItem)
                                if (rTime24 != null) {
                                    val triggerMillis = try {
                                        sdfFull.parse("$todayStr $rTime24")?.time
                                    } catch (e: Exception) { null }

                                    if (triggerMillis != null) {
                                        val key = "zikar-${zikar.id}-$todayStr-$rTime24"
                                        if (!notifiedPrefs.getBoolean(key, false) && now >= triggerMillis) {
                                            notifiedPrefs.edit().putBoolean(key, true).apply()
                                            if (now - triggerMillis <= triggerWindowMs) {
                                                val snippet = zikar.zikarText.trim().take(80)
                                                showUserFriendlyNotification(
                                                    context = context,
                                                    title = "Zikar Reminder: ${zikar.displayTitle()}",
                                                    message = "$snippet • ${zikar.currentCount}/${zikar.targetCount.coerceAtLeast(1)}",
                                                    targetTab = "workspace",
                                                    targetSubTab = 4,
                                                    passedNotificationId = key.hashCode(),
                                                    channelCategory = CATEGORY_HABITS,
                                                    targetUtilityTab = 2,
                                                    zikarId = zikar.id,
                                                    canSnooze = true
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        private fun taskDedupKey(taskId: String, optionLabel: String, triggerDate: String, triggerTime24: String): String {
            return "task-$taskId-$optionLabel-$triggerDate-$triggerTime24"
        }

        private fun parseJsonStringList(rawJson: String): List<String> {
            return try {
                val array = JSONArray(rawJson)
                val list = mutableListOf<String>()
                for (i in 0 until array.length()) {
                    list.add(array.getString(i))
                }
                list
            } catch (e: Exception) {
                emptyList()
            }
        }

        private fun triggerWidgetUpdate(context: Context) {
            try {
                val appWidgetManager = android.appwidget.AppWidgetManager.getInstance(context)

                val summaryIntent = Intent(context, com.example.widget.TrackWiseWidgetProvider::class.java).apply {
                    action = android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE
                }
                val summaryIds = appWidgetManager.getAppWidgetIds(
                    android.content.ComponentName(context, com.example.widget.TrackWiseWidgetProvider::class.java)
                )
                if (summaryIds != null && summaryIds.isNotEmpty()) {
                    summaryIntent.putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, summaryIds)
                    context.sendBroadcast(summaryIntent)
                }

                val analyticsIntent = Intent(context, com.example.widget.TrackWiseAnalyticsWidgetProvider::class.java).apply {
                    action = android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE
                }
                val analyticsIds = appWidgetManager.getAppWidgetIds(
                    android.content.ComponentName(context, com.example.widget.TrackWiseAnalyticsWidgetProvider::class.java)
                )
                if (analyticsIds != null && analyticsIds.isNotEmpty()) {
                    analyticsIntent.putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, analyticsIds)
                    context.sendBroadcast(analyticsIntent)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        private fun scheduleExactOrFallback(alarmManager: AlarmManager?, triggerAt: Long, pendingIntent: PendingIntent) {
            if (alarmManager == null) return
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                    } else {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                    }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    try {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                    } catch (se: SecurityException) {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                    }
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun clearNotificationsIfNewDay(context: Context) {
            try {
                val todayStr = TrackWiseUtils.getTodayString().take(10)
                val clearPrefs = context.getSharedPreferences("trackwise_midnight_clear", Context.MODE_PRIVATE)
                val lastCleared = clearPrefs.getString("last_cleared_date", null)
                if (lastCleared == null) {
                    clearPrefs.edit().putString("last_cleared_date", todayStr).apply()
                } else if (lastCleared != todayStr) {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.cancelAll()
                    clearPrefs.edit().putString("last_cleared_date", todayStr).apply()
                    scheduleMidnightClearAlarm(context)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun clearTodayNotifiedCache(context: Context) {
            try {
                context.getSharedPreferences(NOTIFIED_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .apply()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun scheduleMidnightClearAlarm(context: Context) {
            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val intent = Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_MIDNIGHT_CLEAR_NOTIFICATIONS
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pendingIntent = PendingIntent.getBroadcast(context, 998, intent, flags)

                val midnightCal = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                scheduleExactOrFallback(alarmManager, midnightCal.timeInMillis, pendingIntent)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        private suspend fun resetMissedHabitStreaksInBackground(context: Context) {
            try {
                val database = TrackWiseDatabase.getDatabase(context)
                val dao = database.trackWiseDao()
                val todayStr = TrackWiseUtils.getTodayString()
                val users = dao.getAllUsers()
                for (user in users) {
                    val habits = dao.getHabitsForUser(user.id)
                    for (habit in habits) {
                        val completedDates = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
                        val computedStreak = TrackWiseUtils.calculateHabitStreak(habit, completedDates, todayStr)
                        if (computedStreak != habit.streak) {
                            dao.insertHabit(habit.copy(streak = computedStreak))
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun parseTo24HourTime(timeStr: String?): String? {
            if (timeStr.isNullOrBlank()) return null
            val trimmed = timeStr.trim().replace("\u00A0", " ").replace("\u202F", " ")
            if (trimmed.equals("null", ignoreCase = true)) return null
            if (trimmed.matches(Regex("^\\d{1,2}:\\d{2}$"))) {
                val parts = trimmed.split(":")
                val h = parts[0].toIntOrNull() ?: return null
                val m = parts[1].toIntOrNull() ?: return null
                if (h in 0..23 && m in 0..59) {
                    return String.format(Locale.US, "%02d:%02d", h, m)
                }
                return null
            }
            return convertTo24Hour(trimmed)
        }

        private fun convertTo24Hour(time12: String): String? {
            val upperTime12 = time12.uppercase(Locale.US).trim().replace("\u00A0", " ").replace("\u202F", " ")
            val formats = listOf(
                "hh:mm a",
                "h:mm a",
                "hh:mma",
                "h:mma",
                "HH:mm",
                "H:mm",
                "HH:mm:ss"
            )
            for (fmt in formats) {
                try {
                    val sdf = SimpleDateFormat(fmt, Locale.US)
                    val date = sdf.parse(upperTime12)
                    if (date != null) {
                        return SimpleDateFormat("HH:mm", Locale.US).format(date)
                    }
                } catch (_: Exception) {
                    // Try next pattern
                }
            }
            return null
        }

        private fun nextTaskTrigger(task: TaskEntity): Pair<ReminderTrigger, Long>? {
            if (!task.remindMe || task.completed || task.notes.contains("[ARCHIVED]")) return null
            val triggers = calculateTaskReminderTriggers(task)
            val sdfFull = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            val now = System.currentTimeMillis()
            return triggers.mapNotNull { trigger ->
                val ms = try {
                    sdfFull.parse("${trigger.triggerDate} ${trigger.triggerTime24}")?.time
                } catch (e: Exception) { null }
                if (ms != null && ms > now) trigger to ms else null
            }.minByOrNull { it.second }
        }

        fun scheduleTaskReminder(context: Context, task: TaskEntity): Boolean {
            if (!task.remindMe || task.completed || task.notes.contains("[ARCHIVED]")) {
                cancelTaskReminder(context, task.id)
                return false
            }
            val next = nextTaskTrigger(task) ?: return false
            val (trigger, triggerMillis) = next

            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_TASK_REMINDER
                putExtra("task_id", task.id)
                putExtra("option_label", trigger.optionLabel)
                putExtra("trigger_date", trigger.triggerDate)
                putExtra("trigger_time", trigger.triggerTime24)
            }
            val requestCode = ("task_" + task.id).hashCode()
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)
            scheduleExactOrFallback(alarmManager, triggerMillis, pendingIntent)
            return true
        }

        fun cancelTaskReminder(context: Context, taskId: String) {
            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val intent = Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_TASK_REMINDER
                    putExtra("task_id", taskId)
                }
                val requestCode = ("task_" + taskId).hashCode()
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun scheduleHabitReminder(context: Context, habit: HabitEntity): Boolean {
            if (!habit.remindMe || habit.reminderTime.isNullOrBlank()) {
                cancelHabitReminder(context, habit.id)
                return false
            }
            val todayStr = TrackWiseUtils.getTodayString().take(10)
            if (TrackWiseUtils.isHabitPausedOnDate(habit, todayStr)) {
                cancelHabitReminder(context, habit.id)
                return false
            }
            val sdfFull = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            val sdfDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val now = System.currentTimeMillis()
            val timesList = habit.reminderTime.split(",").map { it.trim() }.mapNotNull { parseTo24HourTime(it) }.distinct()
            if (timesList.isEmpty()) return false

            var bestPair: Pair<String, Long>? = null
            // Look ahead today and tomorrow for the next valid firing time
            for (dayOffset in 0..1) {
                val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
                val dateStr = sdfDate.format(cal.time)
                if (!TrackWiseUtils.shouldShowHabitOnDate(habit, dateStr)) continue
                timesList.forEach { rTime24 ->
                    val ms = try {
                        sdfFull.parse("$dateStr $rTime24")?.time
                    } catch (e: Exception) { null }
                    if (ms != null && ms > now) {
                        if (bestPair == null || ms < bestPair!!.second) {
                            bestPair = rTime24 to ms
                        }
                    }
                }
                if (bestPair != null) break
            }

            val (nextTime24, triggerMillis) = bestPair ?: return false
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_HABIT_REMINDER
                putExtra("habit_id", habit.id)
                putExtra("trigger_time", nextTime24)
            }
            val requestCode = ("habit_" + habit.id).hashCode()
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)
            scheduleExactOrFallback(alarmManager, triggerMillis, pendingIntent)
            return true
        }

        fun cancelHabitReminder(context: Context, habitId: String) {
            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val intent = Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_HABIT_REMINDER
                    putExtra("habit_id", habitId)
                }
                val requestCode = ("habit_" + habitId).hashCode()
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun scheduleMedicineReminder(context: Context, tablet: TabletReminderEntity): Boolean {
            val rTime24 = parseTo24HourTime(tablet.timeOfDay) ?: return false
            val sdfFull = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            val sdfDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val now = System.currentTimeMillis()
            val todayStr = TrackWiseUtils.getTodayString().take(10)
            val completedToday = parseJsonStringList(tablet.completedDatesJson).contains(todayStr)

            val todayMillis = try { sdfFull.parse("$todayStr $rTime24")?.time } catch (e: Exception) { null }
            val triggerMillis = if (!completedToday && todayMillis != null && todayMillis > now) {
                todayMillis
            } else {
                val tomorrowCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
                val tomorrowStr = sdfDate.format(tomorrowCal.time)
                try { sdfFull.parse("$tomorrowStr $rTime24")?.time } catch (e: Exception) { null }
            } ?: return false

            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_MEDICINE_REMINDER
                putExtra("tablet_id", tablet.id)
            }
            val requestCode = ("tablet_" + tablet.id).hashCode()
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)
            scheduleExactOrFallback(alarmManager, triggerMillis, pendingIntent)
            return true
        }

        fun cancelMedicineReminder(context: Context, tabletId: String) {
            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val intent = Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_MEDICINE_REMINDER
                    putExtra("tablet_id", tabletId)
                }
                val requestCode = ("tablet_" + tabletId).hashCode()
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        suspend fun rescheduleAllActiveRemindersSuspend(context: Context): Int {
            var count = 0
            try {
                ensureAllNotificationChannels(context)
                val database = TrackWiseDatabase.getDatabase(context)
                val dao = database.trackWiseDao()
                val users = dao.getAllUsers()
                for (user in users) {
                    val tasks = dao.getTasksForUser(user.id)
                    for (task in tasks) {
                        if (task.remindMe && !task.completed && !task.notes.contains("[ARCHIVED]")) {
                            if (scheduleTaskReminder(context, task)) count++
                        }
                    }
                    val habits = dao.getHabitsForUser(user.id)
                    for (habit in habits) {
                        if (habit.remindMe && !habit.reminderTime.isNullOrBlank()) {
                            if (scheduleHabitReminder(context, habit)) count++
                        }
                    }
                    val tablets = dao.getTabletRemindersForUserFlow(user.id).first()
                    for (tablet in tablets) {
                        if (scheduleMedicineReminder(context, tablet)) count++
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            return count
        }

        fun rescheduleAllActiveReminders(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                rescheduleAllActiveRemindersSuspend(context)
            }
        }

        fun scheduleBackgroundReminderAlarm(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, ReminderReceiver::class.java)
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(context, 999, intent, flags)
            val triggerAt = System.currentTimeMillis() + 60_000L
            scheduleExactOrFallback(alarmManager, triggerAt, pendingIntent)
        }
    }
}

data class ReminderTrigger(
    val triggerDate: String,
    val triggerTime24: String,
    val optionLabel: String
)

fun calculateTaskReminderTriggers(task: TaskEntity): List<ReminderTrigger> {
    val triggers = mutableListOf<ReminderTrigger>()
    val deadline = if (task.deadline.length >= 10) task.deadline.take(10) else TrackWiseUtils.getTodayString().take(10)
    val rTimeStr = task.reminderTime ?: "09:00"

    val sdfFull = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    val sdfDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val sdfTime = SimpleDateFormat("HH:mm", Locale.US)

    val baseTime24 = ReminderReceiver.parseTo24HourTime(rTimeStr) ?: "09:00"
    val baseDateTime = try {
        sdfFull.parse("$deadline $baseTime24")
    } catch (e: Exception) {
        null
    }

    val rawOptionsStr = task.reminderDate ?: "On the day"
    val optionsList = rawOptionsStr.split(",").map { it.trim() }.filter { it.isNotBlank() && it != "None" && !it.equals("null", ignoreCase = true) }

    val optionsToProcess = if (optionsList.isEmpty()) listOf("On the day") else optionsList

    optionsToProcess.forEach { opt ->
        val dateMatch = Regex("\\d{4}-\\d{2}-\\d{2}").find(opt)
        if (dateMatch != null) {
            triggers.add(ReminderTrigger(dateMatch.value, baseTime24, "Custom"))
            return@forEach
        }
        if (baseDateTime == null) {
            triggers.add(ReminderTrigger(deadline, baseTime24, opt))
            return@forEach
        }
        val cal = Calendar.getInstance()
        cal.time = baseDateTime

        when {
            opt.contains("On the day", ignoreCase = true) || opt.contains("At time of event", ignoreCase = true) -> {
                // No offset
            }
            opt.contains("5 mins", ignoreCase = true) -> cal.add(Calendar.MINUTE, -5)
            opt.contains("15 mins", ignoreCase = true) -> cal.add(Calendar.MINUTE, -15)
            opt.contains("30 mins", ignoreCase = true) -> cal.add(Calendar.MINUTE, -30)
            opt.contains("1 hour", ignoreCase = true) -> cal.add(Calendar.MINUTE, -60)
            opt.contains("2 hours", ignoreCase = true) -> cal.add(Calendar.MINUTE, -120)
            opt.contains("1 day", ignoreCase = true) -> cal.add(Calendar.DAY_OF_YEAR, -1)
            opt.contains("2 days", ignoreCase = true) -> cal.add(Calendar.DAY_OF_YEAR, -2)
            opt.contains("3 days", ignoreCase = true) -> cal.add(Calendar.DAY_OF_YEAR, -3)
            opt.contains("1 week", ignoreCase = true) -> cal.add(Calendar.DAY_OF_YEAR, -7)
        }
        val tDate = sdfDate.format(cal.time)
        val tTime = sdfTime.format(cal.time)
        triggers.add(ReminderTrigger(tDate, tTime, opt))
    }

    return triggers
}
