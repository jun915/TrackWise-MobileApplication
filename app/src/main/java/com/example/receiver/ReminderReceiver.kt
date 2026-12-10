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

        // 1. System boot / package update / time change / exact-alarm grant -> restore alarms & recover missed alerts
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        ) {
            clearNotificationsIfNewDay(context)
            ensureAllNotificationChannels(context)
            scheduleMidnightClearAlarm(context)
            scheduleBackgroundReminderAlarm(context)
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    rescheduleAllActiveRemindersSuspend(context)
                    checkAndTriggerNotifications(context)
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    pendingResult.finish()
                }
            }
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

        // 5b. Exact Note reminder wakeup
        if (action == ACTION_NOTE_REMINDER) {
            val noteId = intent.getStringExtra("note_id")
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TrackWise:NoteReminderWakeLock")
                wakeLock?.acquire(10000L)
                try {
                    val database = TrackWiseDatabase.getDatabase(context)
                    val dao = database.trackWiseDao()
                    val sharedPrefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                    val userId = sharedPrefs.getString("saved_user_id", null) ?: dao.getAllUsers().firstOrNull()?.id
                    if (userId != null && noteId != null) {
                        val note = dao.getAllNotesForUserFlow(userId).first().firstOrNull { it.id == noteId }
                        if (note != null) {
                            val rDate = note.reminderDate?.take(10) ?: TrackWiseUtils.getTodayString().take(10)
                            val rTime24 = parseTo24HourTime(note.reminderTime) ?: "09:00"
                            val key = "note-${note.id}-$rDate-$rTime24"
                            val notifiedPrefs = context.getSharedPreferences(NOTIFIED_PREFS, Context.MODE_PRIVATE)
                            if (!notifiedPrefs.getBoolean(key, false)) {
                                notifiedPrefs.edit().putBoolean(key, true).apply()
                                showUserFriendlyNotification(
                                    context = context,
                                    title = "Note Reminder: ${note.title.ifBlank { "Untitled Note" }}",
                                    message = if (note.content.isNotBlank()) note.content.take(140) else "You have a note reminder scheduled now.",
                                    targetTab = "notes",
                                    targetSubTab = 0,
                                    passedNotificationId = key.hashCode(),
                                    channelCategory = CATEGORY_GENERAL,
                                    canSnooze = true
                                )
                            }
                        }
                    }
                    checkAndTriggerNotifications(context)
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    if (wakeLock?.isHeld == true) { try { wakeLock.release() } catch (_: Exception) {} }
                    scheduleBackgroundReminderAlarm(context)
                    pendingResult.finish()
                }
            }
            return
        }

        // 5c. Exact Wishlist reminder wakeup
        if (action == ACTION_WISHLIST_REMINDER) {
            val wishId = intent.getStringExtra("wish_id")
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TrackWise:WishlistReminderWakeLock")
                wakeLock?.acquire(10000L)
                try {
                    val database = TrackWiseDatabase.getDatabase(context)
                    val dao = database.trackWiseDao()
                    val sharedPrefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                    val userId = sharedPrefs.getString("saved_user_id", null) ?: dao.getAllUsers().firstOrNull()?.id
                    if (userId != null && wishId != null) {
                        val item = dao.getWishlistForUserFlow(userId).first().firstOrNull { it.id == wishId }
                        if (item != null && item.remindMe && !item.purchased) {
                            val rDate = item.reminderDate?.take(10) ?: TrackWiseUtils.getTodayString().take(10)
                            val rTime24 = parseTo24HourTime(item.reminderTime) ?: "09:00"
                            val key = "wish-${item.id}-$rDate-$rTime24"
                            val notifiedPrefs = context.getSharedPreferences(NOTIFIED_PREFS, Context.MODE_PRIVATE)
                            if (!notifiedPrefs.getBoolean(key, false)) {
                                notifiedPrefs.edit().putBoolean(key, true).apply()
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
                    checkAndTriggerNotifications(context)
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    if (wakeLock?.isHeld == true) { try { wakeLock.release() } catch (_: Exception) {} }
                    scheduleBackgroundReminderAlarm(context)
                    pendingResult.finish()
                }
            }
            return
        }

        // 5d. Exact Occasion / Birthday reminder wakeup
        if (action == ACTION_OCCASION_REMINDER) {
            val bdayId = intent.getStringExtra("birthday_id")
            val optionLabel = intent.getStringExtra("option_label") ?: "On the day (09:00)"
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TrackWise:OccasionReminderWakeLock")
                wakeLock?.acquire(10000L)
                try {
                    val database = TrackWiseDatabase.getDatabase(context)
                    val dao = database.trackWiseDao()
                    val sharedPrefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                    val userId = sharedPrefs.getString("saved_user_id", null) ?: dao.getAllUsers().firstOrNull()?.id
                    if (userId != null && bdayId != null) {
                        val bday = dao.getBirthdaysForUserFlow(userId).first().firstOrNull { it.id == bdayId }
                        if (bday != null && bday.remindMe) {
                            val todayStr = TrackWiseUtils.getTodayString().take(10)
                            val optionKey = optionLabel.replace(" ", "_").lowercase(Locale.US)
                            val key = "bday-${bday.id}-$todayStr-$optionKey"
                            val notifiedPrefs = context.getSharedPreferences(NOTIFIED_PREFS, Context.MODE_PRIVATE)
                            if (!notifiedPrefs.getBoolean(key, false)) {
                                notifiedPrefs.edit().putBoolean(key, true).apply()
                                val cleanGift = bday.giftIdea?.takeIf { it.isNotBlank() && it != "null" }
                                showUserFriendlyNotification(
                                    context = context,
                                    title = "Occasion Reminder: ${bday.name}",
                                    message = "${bday.category.split("|").getOrNull(0) ?: "Occasion"} • $optionLabel • Date: ${bday.date}${if (cleanGift != null) "\nGift Idea: $cleanGift" else ""}",
                                    targetTab = "workspace",
                                    targetSubTab = 3,
                                    passedNotificationId = key.hashCode(),
                                    channelCategory = CATEGORY_GENERAL,
                                    isOccasion = true,
                                    canSnooze = false
                                )
                            }
                            NotificationSchedulerHelper.scheduleOccasionReminder(context, bday)
                        }
                    }
                    checkAndTriggerNotifications(context)
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    if (wakeLock?.isHeld == true) { try { wakeLock.release() } catch (_: Exception) {} }
                    scheduleBackgroundReminderAlarm(context)
                    pendingResult.finish()
                }
            }
            return
        }

        // 5e. Exact Clock Alarm wakeup (bypasses Quiet Hours, dedicated Alarm channel + Snooze/Dismiss)
        if (action == ACTION_ALARM_REMINDER) {
            val alarmId = intent.getStringExtra("alarm_id")
            val isSnoozedAlarm = intent.getBooleanExtra("is_snoozed_alarm", false)
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TrackWise:ClockAlarmWakeLock")
                wakeLock?.acquire(15000L)
                try {
                    val database = TrackWiseDatabase.getDatabase(context)
                    val dao = database.trackWiseDao()
                    val sharedPrefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                    val userId = sharedPrefs.getString("saved_user_id", null) ?: dao.getAllUsers().firstOrNull()?.id
                    if (userId != null && alarmId != null) {
                        val alarm = dao.getAlarmsForUserFlow(userId).first().firstOrNull { it.id == alarmId }
                        if (alarm != null && alarm.isEnabled) {
                            val todayStr = TrackWiseUtils.getTodayString().take(10)
                            val time24 = String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute)
                            val key = if (isSnoozedAlarm) {
                                "alarm-${alarm.id}-snooze-${System.currentTimeMillis() / 60000L}"
                            } else {
                                "alarm-${alarm.id}-$todayStr-$time24"
                            }
                            val notifiedPrefs = context.getSharedPreferences(NOTIFIED_PREFS, Context.MODE_PRIVATE)
                            if (isSnoozedAlarm || !notifiedPrefs.getBoolean(key, false)) {
                                notifiedPrefs.edit().putBoolean(key, true).apply()
                                val h12 = if (alarm.hour % 12 == 0) 12 else alarm.hour % 12
                                val amPm = if (alarm.hour >= 12) "PM" else "AM"
                                val formattedTime = String.format(Locale.US, "%02d:%02d %s", h12, alarm.minute, amPm)
                                val alarmTitle = if (isSnoozedAlarm) {
                                    "Alarm (Snoozed): ${alarm.label}"
                                } else {
                                    "Alarm: ${alarm.label}"
                                }
                                showAlarmNotification(
                                    context = context,
                                    alarmId = alarm.id,
                                    title = alarmTitle,
                                    message = "Scheduled for $formattedTime • Tap Dismiss or Snooze (5m)",
                                    passedNotificationId = ("alarm_notif_" + alarm.id).hashCode()
                                )
                            }
                            val repeatDays = TrackWiseUtils.deserializeStringList(alarm.repeatDaysJson)
                            if (repeatDays.isNotEmpty()) {
                                NotificationSchedulerHelper.scheduleAlarmReminder(context, alarm)
                            }
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    if (wakeLock?.isHeld == true) { try { wakeLock.release() } catch (_: Exception) {} }
                    pendingResult.finish()
                }
            }
            return
        }

        // 5f. Alarm Snooze (5m)
        if (action == ACTION_ALARM_SNOOZE) {
            val notifId = intent.getIntExtra("notification_id", -1)
            val alarmId = intent.getStringExtra("alarm_id")
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (notifId != -1) nm.cancel(notifId)
            if (alarmId != null) {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
                    setAction(ACTION_ALARM_REMINDER)
                    putExtra("alarm_id", alarmId)
                    putExtra("is_snoozed_alarm", true)
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                } else PendingIntent.FLAG_UPDATE_CURRENT
                val pi = PendingIntent.getBroadcast(context, ("alarm_snooze_" + alarmId).hashCode(), snoozeIntent, flags)
                scheduleExactOrFallback(alarmManager, System.currentTimeMillis() + 5 * 60_000L, pi)
            }
            return
        }

        // 5g. Alarm Dismiss
        if (action == ACTION_ALARM_DISMISS) {
            val notifId = intent.getIntExtra("notification_id", -1)
            val alarmId = intent.getStringExtra("alarm_id")
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (notifId != -1) nm.cancel(notifId)
            if (alarmId != null) {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val database = TrackWiseDatabase.getDatabase(context)
                        val dao = database.trackWiseDao()
                        val sharedPrefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                        val userId = sharedPrefs.getString("saved_user_id", null) ?: dao.getAllUsers().firstOrNull()?.id
                        if (userId != null) {
                            val alarm = dao.getAlarmsForUserFlow(userId).first().firstOrNull { it.id == alarmId }
                            if (alarm != null) {
                                val repeatDays = TrackWiseUtils.deserializeStringList(alarm.repeatDaysJson)
                                val updated = if (repeatDays.isEmpty()) {
                                    alarm.copy(isEnabled = false, snoozeCount = 0)
                                } else {
                                    alarm.copy(snoozeCount = 0)
                                }
                                dao.insertAlarm(updated)
                                if (updated.isEnabled) {
                                    NotificationSchedulerHelper.scheduleAlarmReminder(context, updated)
                                } else {
                                    NotificationSchedulerHelper.cancelAlarmReminder(context, updated.id)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            return
        }

        // 5h. Exact Tasbih / Zikar reminder wakeup
        if (action == ACTION_ZIKAR_REMINDER) {
            val zikarId = intent.getStringExtra("zikar_id")
            val triggerTime = intent.getStringExtra("trigger_time")
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TrackWise:ZikarReminderWakeLock")
                wakeLock?.acquire(10000L)
                try {
                    val todayStr = TrackWiseUtils.getTodayString().take(10)
                    val zikars = TasbihZikarStore.loadZikars(context, todayStr)
                    val zikar = zikars.firstOrNull { it.id == zikarId }
                    if (zikar != null && zikar.remindMe) {
                        val isDueToday = TasbihZikarStore.shouldShowZikarOnDate(zikar, todayStr)
                        val periodKey = TasbihZikarStore.getCurrentPeriodKey(zikar, todayStr)
                        if (isDueToday && !zikar.isCompletedForPeriod(periodKey)) {
                            val rTime24 = triggerTime ?: parseTo24HourTime(zikar.reminderTime?.split(",")?.firstOrNull()) ?: "09:00"
                            val key = "zikar-${zikar.id}-$todayStr-$rTime24"
                            val notifiedPrefs = context.getSharedPreferences(NOTIFIED_PREFS, Context.MODE_PRIVATE)
                            if (!notifiedPrefs.getBoolean(key, false)) {
                                notifiedPrefs.edit().putBoolean(key, true).apply()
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
                        NotificationSchedulerHelper.scheduleZikarReminder(context, zikar)
                    }
                    checkAndTriggerNotifications(context)
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    if (wakeLock?.isHeld == true) { try { wakeLock.release() } catch (_: Exception) {} }
                    scheduleBackgroundReminderAlarm(context)
                    pendingResult.finish()
                }
            }
            return
        }

        // 5i. Exact Hydration / Water intake reminder wakeup
        if (action == ACTION_WATER_REMINDER) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TrackWise:WaterReminderWakeLock")
                wakeLock?.acquire(10000L)
                try {
                    val config = NotificationSchedulerHelper.loadHydrationConfig(context)
                    if (config.enabled) {
                        val database = TrackWiseDatabase.getDatabase(context)
                        val dao = database.trackWiseDao()
                        val sharedPrefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                        val userId = sharedPrefs.getString("saved_user_id", null) ?: dao.getAllUsers().firstOrNull()?.id
                        val todayStr = TrackWiseUtils.getTodayString().take(10)
                        val user = userId?.let { dao.getUserById(it) }
                        val waterLog = userId?.let { dao.getWaterLogForDate(it, todayStr) }
                        val glasses = waterLog?.glasses ?: 0
                        val goal = waterLog?.goal ?: (user?.waterGoalGlasses ?: 8)
                        if (glasses < goal) {
                            val remaining = (goal - glasses).coerceAtLeast(1)
                            showWaterReminderNotification(
                                context = context,
                                glasses = glasses,
                                goal = goal,
                                remaining = remaining
                            )
                        }
                        NotificationSchedulerHelper.scheduleWaterReminder(context)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    if (wakeLock?.isHeld == true) { try { wakeLock.release() } catch (_: Exception) {} }
                    pendingResult.finish()
                }
            }
            return
        }

        // 5j. One-tap +1 Glass from Water Notification Shade
        if (action == ACTION_WATER_ADD_GLASS) {
            val notifId = intent.getIntExtra("notification_id", -1)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (notifId != -1) nm.cancel(notifId)
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val database = TrackWiseDatabase.getDatabase(context)
                    val dao = database.trackWiseDao()
                    val sharedPrefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                    val userId = sharedPrefs.getString("saved_user_id", null) ?: dao.getAllUsers().firstOrNull()?.id
                    if (userId != null) {
                        val todayStr = TrackWiseUtils.getTodayString().take(10)
                        val user = dao.getUserById(userId)
                        val config = NotificationSchedulerHelper.loadHydrationConfig(context)
                        val existing = dao.getWaterLogForDate(userId, todayStr)
                        val goal = existing?.goal ?: (user?.waterGoalGlasses ?: 8)
                        val updated = if (existing != null) {
                            existing.copy(glasses = existing.glasses + 1)
                        } else {
                            com.example.data.WaterLogEntity(
                                id = "${userId}_$todayStr",
                                userId = userId,
                                date = todayStr,
                                glasses = 1,
                                goal = goal,
                                remindersEnabled = config.enabled,
                                reminderIntervalMinutes = config.intervalMinutes
                            )
                        }
                        dao.insertWaterLog(updated)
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

        // 5k. Real Background AlarmManager Test (5s delayed)
        if (action == ACTION_TEST_BACKGROUND_ALARM) {
            val delaySec = intent.getIntExtra("delay_seconds", 5)
            showUserFriendlyNotification(
                context = context,
                title = "Background Alarm Verified",
                message = "Your ${delaySec}s scheduled background alarm fired on time! Tasks and section alerts are working properly.",
                targetTab = "settings",
                targetSubTab = 0,
                passedNotificationId = 987655,
                channelCategory = CATEGORY_TASKS,
                canSnooze = true,
                bypassQuietHours = true
            )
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
        const val ACTION_NOTE_REMINDER = "com.example.action.NOTE_REMINDER"
        const val ACTION_WISHLIST_REMINDER = "com.example.action.WISHLIST_REMINDER"
        const val ACTION_OCCASION_REMINDER = "com.example.action.OCCASION_REMINDER"
        const val ACTION_ALARM_REMINDER = "com.example.action.ALARM_REMINDER"
        const val ACTION_ALARM_SNOOZE = "com.example.action.ALARM_SNOOZE"
        const val ACTION_ALARM_DISMISS = "com.example.action.ALARM_DISMISS"
        const val ACTION_ZIKAR_REMINDER = "com.example.action.ZIKAR_REMINDER"
        const val ACTION_WATER_REMINDER = "com.example.action.WATER_REMINDER"
        const val ACTION_WATER_ADD_GLASS = "com.example.action.WATER_ADD_GLASS"
        const val ACTION_TEST_BACKGROUND_ALARM = "com.example.action.TEST_BACKGROUND_ALARM"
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
        const val CATEGORY_ALARMS = "alarms"
        const val CATEGORY_GENERAL = "general"

        /** Deliver missed reminders within a 2-hour catch-up grace window after Doze or reboot. */
        const val MISSED_TRIGGER_WINDOW_MS = 2 * 60 * 60 * 1000L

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

        private fun getSoundPrefForCategory(prefs: android.content.SharedPreferences, category: String): String {
            val fallback = prefs.getString("alarm_sound", "iPhone") ?: "iPhone"
            return when (category) {
                CATEGORY_ALARMS -> fallback
                CATEGORY_MEDICATIONS -> prefs.getString("med_sound", null)?.takeIf { it.isNotBlank() } ?: fallback
                else -> prefs.getString("reminder_sound", null)?.takeIf { it.isNotBlank() } ?: fallback
            }
        }

        private fun getVibrationPatternForCategory(prefs: android.content.SharedPreferences, category: String): LongArray {
            val preset = prefs.getString("haptic_preset", "balanced") ?: "balanced"
            if (category == CATEGORY_ALARMS) {
                return when (preset) {
                    "light" -> longArrayOf(0, 220, 180, 220, 180, 220)
                    "strong" -> longArrayOf(0, 550, 180, 550, 180, 550)
                    else -> longArrayOf(0, 400, 200, 400, 200, 400)
                }
            }
            return when (preset) {
                "light" -> longArrayOf(0, 70, 50, 70)
                "strong" -> longArrayOf(0, 220, 80, 220)
                else -> longArrayOf(0, 120, 60, 120)
            }
        }

        fun resolveChannelId(context: Context, category: String): String {
            val prefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
            val soundVal = getSoundPrefForCategory(prefs, category)
            val suffix = com.example.utils.SoundStudioLibrary.buildChannelSuffix(soundVal)
            return "trackwise_ch_${category}_${suffix}_v3"
        }

        private fun channelMetadata(category: String): Pair<String, String> = when (category) {
            CATEGORY_TASKS -> "Tasks & Deadlines" to "Task due dates, reminders, and follow-ups"
            CATEGORY_HABITS -> "Habits & Zikar" to "Daily habit check-ins, streaks, and Tasbih reminders"
            CATEGORY_HEALTH -> "Health & Hydration" to "Water intake, sleep, wellness, and health alerts"
            CATEGORY_MEDICATIONS -> "Medications & Doses" to "Scheduled medicine and supplement reminders"
            CATEGORY_ALARMS -> "Alarms" to "High-priority clock alarms and wake-up alerts"
            else -> "Notes, Occasions & Market" to "Notes, wishlist, birthdays, stock settlement, and app updates"
        }

        fun ensureNotificationChannel(context: Context, category: String): String {
            val channelId = resolveChannelId(context, category)
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (notificationManager.getNotificationChannel(channelId) == null) {
                    val prefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                    val soundVal = getSoundPrefForCategory(prefs, category)
                    val isAlarm = category == CATEGORY_ALARMS
                    val soundUri = com.example.utils.SoundStudioLibrary.resolveNotificationSoundUri(context, soundVal, isAlarm)
                    val vibrationAllowed = prefs.getBoolean("vibration_enabled", true) &&
                        prefs.getBoolean("vibrate_on_notification", true)
                    val (displayName, desc) = channelMetadata(category)
                    val importance = NotificationManager.IMPORTANCE_HIGH

                    val channel = NotificationChannel(channelId, displayName, importance).apply {
                        description = desc
                        enableVibration(vibrationAllowed || isAlarm)
                        if (vibrationAllowed || isAlarm) {
                            vibrationPattern = getVibrationPatternForCategory(prefs, category)
                        }
                        if (isAlarm) {
                            setBypassDnd(true)
                        }
                        if (soundUri != null) {
                            val usage = if (isAlarm) {
                                AudioAttributes.USAGE_ALARM
                            } else {
                                AudioAttributes.USAGE_NOTIFICATION
                            }
                            val audioAttributes = AudioAttributes.Builder()
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .setUsage(usage)
                                .build()
                            setSound(soundUri, audioAttributes)
                        } else if (isAlarm) {
                            val defaultAlarmUri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
                            val audioAttributes = AudioAttributes.Builder()
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .setUsage(AudioAttributes.USAGE_ALARM)
                                .build()
                            setSound(defaultAlarmUri, audioAttributes)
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
                CATEGORY_ALARMS,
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

            val smallIcon = com.example.R.drawable.ic_stat_trackwise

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
            val soundVal = getSoundPrefForCategory(sharedPrefs, channelCategory)
            val soundUri = com.example.utils.SoundStudioLibrary.resolveNotificationSoundUri(
                context,
                soundVal,
                channelCategory == CATEGORY_ALARMS
            )
            val vibrationAllowed = sharedPrefs.getBoolean("vibration_enabled", true) &&
                sharedPrefs.getBoolean("vibrate_on_notification", true)

            val priority = NotificationCompat.PRIORITY_HIGH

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
                builder.setVibrate(getVibrationPatternForCategory(sharedPrefs, channelCategory))
            } else {
                builder.setVibrate(longArrayOf(0L))
            }

            if (soundUri != null) {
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

        fun showAlarmNotification(
            context: Context,
            alarmId: String,
            title: String,
            message: String,
            passedNotificationId: Int
        ): Boolean {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = ensureNotificationChannel(context, CATEGORY_ALARMS)
            val notificationId = (passedNotificationId and 0x7FFFFFFF).coerceAtLeast(1)
            val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else PendingIntent.FLAG_UPDATE_CURRENT

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("target_tab", "workspace")
                putExtra("target_sub_tab", 4)
                putExtra("target_utility_tab", 0)
            }
            val contentPi = PendingIntent.getActivity(context, notificationId, openIntent, piFlags)

            val dismissIntent = Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_ALARM_DISMISS
                putExtra("notification_id", notificationId)
                putExtra("alarm_id", alarmId)
            }
            val dismissPi = PendingIntent.getBroadcast(context, (notificationId and 0x0FFFFFFF) + 4000, dismissIntent, piFlags)

            val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_ALARM_SNOOZE
                putExtra("notification_id", notificationId)
                putExtra("alarm_id", alarmId)
            }
            val snoozePi = PendingIntent.getBroadcast(context, (notificationId and 0x0FFFFFFF) + 5000, snoozeIntent, piFlags)

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(com.example.R.drawable.ic_stat_trackwise)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(contentPi)
                .addAction(0, "Dismiss", dismissPi)
                .addAction(0, "Snooze (5m)", snoozePi)

            return try {
                notificationManager.notify(notificationId, builder.build())
                true
            } catch (se: SecurityException) {
                se.printStackTrace()
                false
            }
        }

        fun showWaterReminderNotification(
            context: Context,
            glasses: Int,
            goal: Int,
            remaining: Int
        ): Boolean {
            if (isSuppressedByQuietHours(context, CATEGORY_HEALTH)) return false
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = ensureNotificationChannel(context, CATEGORY_HEALTH)
            val notificationId = 77101
            val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else PendingIntent.FLAG_UPDATE_CURRENT

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("target_tab", "health")
                putExtra("target_sub_tab", 0)
            }
            val contentPi = PendingIntent.getActivity(context, notificationId, openIntent, piFlags)

            val addGlassIntent = Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_WATER_ADD_GLASS
                putExtra("notification_id", notificationId)
            }
            val addGlassPi = PendingIntent.getBroadcast(context, 77102, addGlassIntent, piFlags)

            val title = "Hydration Reminder"
            val msg = "Time for a glass of water! Today: $glasses/$goal glasses ($remaining left)."
            val snoozeMin = getSnoozeMinutes(context)
            val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_NOTIFICATION_SNOOZE
                putExtra("notification_id", notificationId)
                putExtra("title", title)
                putExtra("message", msg)
                putExtra("target_tab", "health")
                putExtra("target_sub_tab", 0)
                putExtra("channel_category", CATEGORY_HEALTH)
            }
            val snoozePi = PendingIntent.getBroadcast(context, 77103, snoozeIntent, piFlags)

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(com.example.R.drawable.ic_stat_trackwise)
                .setContentTitle(title)
                .setContentText(msg)
                .setStyle(NotificationCompat.BigTextStyle().bigText(msg))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentPi)
                .addAction(0, "+1 Glass", addGlassPi)
                .addAction(0, "Snooze (${snoozeMin}m)", snoozePi)

            return try {
                notificationManager.notify(notificationId, builder.build())
                true
            } catch (se: SecurityException) {
                se.printStackTrace()
                false
            }
        }

        fun sendTestNotification(context: Context): Boolean {
            val snoozeMin = getSnoozeMinutes(context)
            return showUserFriendlyNotification(
                context = context,
                title = "TrackWise Test Notification",
                message = "Alerts are working smoothly! Swipe away normally or tap Snooze (${snoozeMin}m) to test snoozing.",
                targetTab = "dashboard",
                targetSubTab = 0,
                passedNotificationId = 987654,
                channelCategory = CATEGORY_TASKS,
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
            val triggerWindowMs = MISSED_TRIGGER_WINDOW_MS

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

            // 8. Clock Alarms missed within 2-hour catch-up window
            try {
                val alarms = dao.getAlarmsForUserFlow(userId).first()
                val todayDayAbbr = SimpleDateFormat("EEE", Locale.US).format(Date()).take(3).lowercase(Locale.US)
                alarms.forEach { alarm ->
                    if (alarm.isEnabled) {
                        val repeatDays = TrackWiseUtils.deserializeStringList(alarm.repeatDaysJson)
                            .map { it.trim().take(3).lowercase(Locale.US) }
                            .filter { it.isNotBlank() }
                        if (repeatDays.isEmpty() || repeatDays.contains(todayDayAbbr)) {
                            val time24 = String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute)
                            val triggerMillis = try { sdfFull.parse("$todayStr $time24")?.time } catch (_: Exception) { null }
                            if (triggerMillis != null) {
                                val key = "alarm-${alarm.id}-$todayStr-$time24"
                                if (!notifiedPrefs.getBoolean(key, false) && now >= triggerMillis) {
                                    notifiedPrefs.edit().putBoolean(key, true).apply()
                                    if (now - triggerMillis <= triggerWindowMs) {
                                        val h12 = if (alarm.hour % 12 == 0) 12 else alarm.hour % 12
                                        val amPm = if (alarm.hour >= 12) "PM" else "AM"
                                        val formattedTime = String.format(Locale.US, "%02d:%02d %s", h12, alarm.minute, amPm)
                                        showAlarmNotification(
                                            context = context,
                                            alarmId = alarm.id,
                                            title = "Alarm: ${alarm.label}",
                                            message = "Scheduled for $formattedTime • Tap Dismiss or Snooze (5m)",
                                            passedNotificationId = ("alarm_notif_" + alarm.id).hashCode()
                                        )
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
            com.example.widget.TrackWiseWidgetUpdater.refreshAllWidgets(context)
        }

        fun scheduleExactOrFallback(alarmManager: AlarmManager?, triggerAt: Long, pendingIntent: PendingIntent) {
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

        private fun nextTaskTrigger(context: Context, task: TaskEntity): Pair<ReminderTrigger, Long>? {
            if (!task.remindMe || task.completed || task.notes.contains("[ARCHIVED]")) return null
            val triggers = calculateTaskReminderTriggers(task)
            val sdfFull = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            val now = System.currentTimeMillis()
            val notifiedPrefs = context.getSharedPreferences(NOTIFIED_PREFS, Context.MODE_PRIVATE)
            return triggers.mapNotNull { trigger ->
                val ms = try {
                    sdfFull.parse("${trigger.triggerDate} ${trigger.triggerTime24}")?.time
                } catch (e: Exception) { null }
                if (ms == null) return@mapNotNull null
                val key = taskDedupKey(task.id, trigger.optionLabel, trigger.triggerDate, trigger.triggerTime24)
                if (notifiedPrefs.getBoolean(key, false)) return@mapNotNull null
                when {
                    ms > now -> trigger to ms
                    // Current-minute or recently missed within 2 hours -> fire right away
                    now - ms <= MISSED_TRIGGER_WINDOW_MS -> trigger to (now + 2_000L)
                    else -> null
                }
            }.minByOrNull { it.second }
        }

        fun scheduleTaskReminder(context: Context, task: TaskEntity): Boolean {
            if (!task.remindMe || task.completed || task.notes.contains("[ARCHIVED]")) {
                cancelTaskReminder(context, task.id)
                return false
            }
            val next = nextTaskTrigger(context, task) ?: run {
                cancelTaskReminder(context, task.id)
                return false
            }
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

        suspend fun rescheduleAllActiveRemindersDetailed(context: Context): Pair<Int, Map<String, Int>> {
            val sectionCounts = linkedMapOf(
                "Tasks" to 0,
                "Habits" to 0,
                "Medications" to 0,
                "Notes" to 0,
                "Wishlist" to 0,
                "Occasions" to 0,
                "Alarms" to 0,
                "Tasbih" to 0,
                "Stocks" to 0,
                "Hydration" to 0
            )
            try {
                ensureAllNotificationChannels(context)
                val database = TrackWiseDatabase.getDatabase(context)
                val dao = database.trackWiseDao()
                val users = dao.getAllUsers()
                for (user in users) {
                    val tasks = dao.getTasksForUser(user.id)
                    for (task in tasks) {
                        if (task.remindMe && !task.completed && !task.notes.contains("[ARCHIVED]")) {
                            if (scheduleTaskReminder(context, task)) {
                                sectionCounts["Tasks"] = (sectionCounts["Tasks"] ?: 0) + 1
                            }
                        }
                    }
                    val habits = dao.getHabitsForUser(user.id)
                    for (habit in habits) {
                        if (habit.remindMe && !habit.reminderTime.isNullOrBlank()) {
                            if (scheduleHabitReminder(context, habit)) {
                                sectionCounts["Habits"] = (sectionCounts["Habits"] ?: 0) + 1
                            }
                        }
                    }
                    val tablets = dao.getTabletRemindersForUserFlow(user.id).first()
                    for (tablet in tablets) {
                        if (scheduleMedicineReminder(context, tablet)) {
                            sectionCounts["Medications"] = (sectionCounts["Medications"] ?: 0) + 1
                        }
                    }
                    val notes = dao.getAllNotesForUserFlow(user.id).first()
                    for (note in notes) {
                        if (!note.reminderDate.isNullOrBlank() && !note.reminderTime.isNullOrBlank()) {
                            if (NotificationSchedulerHelper.scheduleNoteReminder(context, note)) {
                                sectionCounts["Notes"] = (sectionCounts["Notes"] ?: 0) + 1
                            }
                        }
                    }
                    val wishlist = dao.getWishlistForUserFlow(user.id).first()
                    for (wish in wishlist) {
                        if (wish.remindMe && !wish.purchased) {
                            if (NotificationSchedulerHelper.scheduleWishlistReminder(context, wish)) {
                                sectionCounts["Wishlist"] = (sectionCounts["Wishlist"] ?: 0) + 1
                            }
                        }
                    }
                    val birthdays = dao.getBirthdaysForUserFlow(user.id).first()
                    for (bday in birthdays) {
                        if (bday.remindMe) {
                            if (NotificationSchedulerHelper.scheduleOccasionReminder(context, bday)) {
                                sectionCounts["Occasions"] = (sectionCounts["Occasions"] ?: 0) + 1
                            }
                        }
                    }
                    val alarms = dao.getAlarmsForUserFlow(user.id).first()
                    for (alarm in alarms) {
                        if (alarm.isEnabled) {
                            if (NotificationSchedulerHelper.scheduleAlarmReminder(context, alarm)) {
                                sectionCounts["Alarms"] = (sectionCounts["Alarms"] ?: 0) + 1
                            }
                        }
                    }
                    val trades = dao.getStockTradesForUser(user.id)
                    val stockCount = NotificationSchedulerHelper.rescheduleStockAlertsForTrades(context, trades)
                    sectionCounts["Stocks"] = (sectionCounts["Stocks"] ?: 0) + stockCount
                }

                val todayStr = TrackWiseUtils.getTodayString().take(10)
                val zikars = TasbihZikarStore.loadZikars(context, todayStr)
                for (zikar in zikars) {
                    if (zikar.remindMe && !zikar.reminderTime.isNullOrBlank()) {
                        if (NotificationSchedulerHelper.scheduleZikarReminder(context, zikar)) {
                            sectionCounts["Tasbih"] = (sectionCounts["Tasbih"] ?: 0) + 1
                        }
                    }
                }

                if (NotificationSchedulerHelper.scheduleWaterReminder(context)) {
                    sectionCounts["Hydration"] = 1
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            val total = sectionCounts.values.sum()
            return total to sectionCounts
        }

        suspend fun rescheduleAllActiveRemindersSuspend(context: Context): Int {
            return rescheduleAllActiveRemindersDetailed(context).first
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

private fun resolveEffectiveTaskDeadline(task: TaskEntity): String {
    val todayStr = TrackWiseUtils.getTodayString().take(10)
    val baseDeadline = if (task.deadline.length >= 10) task.deadline.take(10) else todayStr
    val repeat = task.repeatType.trim().lowercase(Locale.US)
    if (repeat.isBlank() || repeat == "none" || baseDeadline >= todayStr) {
        return baseDeadline
    }
    val sdfDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val startCal = Calendar.getInstance()
    val todayCal = Calendar.getInstance()
    try {
        startCal.time = sdfDate.parse(baseDeadline) ?: return todayStr
        todayCal.time = sdfDate.parse(todayStr) ?: return todayStr
    } catch (_: Exception) {
        return todayStr
    }
    val endLimit = task.endDate?.take(10)?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }

    when (repeat) {
        "daily" -> {
            startCal.time = todayCal.time
        }
        "weekdays" -> {
            startCal.time = todayCal.time
            while (startCal.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
                startCal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
            ) {
                startCal.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        "weekly" -> {
            while (sdfDate.format(startCal.time) < todayStr) {
                startCal.add(Calendar.DAY_OF_YEAR, 7)
            }
        }
        "monthly" -> {
            while (sdfDate.format(startCal.time) < todayStr) {
                startCal.add(Calendar.MONTH, 1)
            }
        }
        "yearly" -> {
            while (sdfDate.format(startCal.time) < todayStr) {
                startCal.add(Calendar.YEAR, 1)
            }
        }
        else -> {
            val step = task.customRepeatValue.coerceAtLeast(1)
            var guard = 0
            while (sdfDate.format(startCal.time) < todayStr && guard < 1000) {
                guard++
                when (task.customRepeatUnit.lowercase(Locale.US)) {
                    "weeks" -> startCal.add(Calendar.WEEK_OF_YEAR, step)
                    "months" -> startCal.add(Calendar.MONTH, step)
                    "years" -> startCal.add(Calendar.YEAR, step)
                    else -> startCal.add(Calendar.DAY_OF_YEAR, step)
                }
            }
        }
    }
    val resolved = sdfDate.format(startCal.time)
    if (endLimit != null && resolved > endLimit) return baseDeadline
    return resolved
}

fun calculateTaskReminderTriggers(task: TaskEntity): List<ReminderTrigger> {
    val triggers = mutableListOf<ReminderTrigger>()
    val deadline = resolveEffectiveTaskDeadline(task)
    val rTimeStr = task.reminderTime?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        ?: task.dueTime?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        ?: "09:00"

    val sdfFull = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    val sdfDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val sdfTime = SimpleDateFormat("HH:mm", Locale.US)

    val baseTime24 = ReminderReceiver.parseTo24HourTime(rTimeStr) ?: "09:00"
    val baseDateTime = try {
        sdfFull.parse("$deadline $baseTime24")
    } catch (e: Exception) {
        null
    }

    val rawOptionsStr = task.reminderDate?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        ?: "On the day (At time of event)"
    val optionsList = rawOptionsStr.split(",")
        .map { it.trim() }
        .filter { it.isNotBlank() && !it.equals("None", ignoreCase = true) && !it.equals("null", ignoreCase = true) }

    val optionsToProcess = if (optionsList.isEmpty()) listOf("On the day (At time of event)") else optionsList

    optionsToProcess.forEach { opt ->
        val dateMatch = Regex("\\d{4}-\\d{2}-\\d{2}").find(opt)
        if (dateMatch != null) {
            val inlineTime = opt.substringAfter(dateMatch.value).trim()
            val customTime24 = ReminderReceiver.parseTo24HourTime(inlineTime) ?: baseTime24
            triggers.add(ReminderTrigger(dateMatch.value, customTime24, "Custom"))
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
                // Exact time of event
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

    return triggers.distinctBy { "${it.triggerDate}_${it.triggerTime24}_${it.optionLabel}" }
}
