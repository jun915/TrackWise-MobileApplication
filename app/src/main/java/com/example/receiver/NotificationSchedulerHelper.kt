package com.example.receiver

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.AlarmEntity
import com.example.data.BirthdayEntity
import com.example.data.NoteEntity
import com.example.data.StockTradeEntity
import com.example.data.TasbihZikarItem
import com.example.data.TasbihZikarStore
import com.example.data.WishItemEntity
import com.example.utils.TrackWiseUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class NotificationHealthStatus(
    val postNotificationGranted: Boolean = true,
    val systemNotificationsEnabled: Boolean = true,
    val exactAlarmsAllowed: Boolean = true,
    val batteryUnrestricted: Boolean = true,
    val quietHoursActiveNow: Boolean = false,
    val quietHoursEnabled: Boolean = false,
    val scheduledTotal: Int = 0,
    val sectionSummary: Map<String, Int> = emptyMap()
) {
    val notificationsReady: Boolean get() = postNotificationGranted && systemNotificationsEnabled
    val allHealthy: Boolean get() = notificationsReady && exactAlarmsAllowed && batteryUnrestricted
}

data class HydrationReminderConfig(
    val enabled: Boolean = false,
    val intervalMinutes: Int = 60,
    val startTime: String = "08:00",
    val endTime: String = "21:00"
)

object NotificationSchedulerHelper {
    private const val SESSION_PREFS = "trackwise_session"
    private const val NOTIFIED_PREFS = "notified_reminders"

    const val PREF_WATER_REMINDERS_ENABLED = "water_reminders_enabled"
    const val PREF_WATER_INTERVAL_MINS = "water_reminder_interval_mins"
    const val PREF_WATER_START_TIME = "water_reminder_start_time"
    const val PREF_WATER_END_TIME = "water_reminder_end_time"

    private fun pendingIntentFlags(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    } else {
        PendingIntent.FLAG_UPDATE_CURRENT
    }

    fun inspectNotificationHealth(
        context: Context,
        scheduledTotal: Int = 0,
        sectionSummary: Map<String, Int> = emptyMap()
    ): NotificationHealthStatus {
        val postGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val systemEnabled = try {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        } catch (_: Exception) {
            true
        }

        val exactAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                am?.canScheduleExactAlarms() ?: true
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }

        val batteryUnrestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
            } catch (_: Exception) {
                true
            }
        } else {
            true
        }

        val prefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
        val quietEnabled = prefs.getBoolean(ReminderReceiver.PREF_QUIET_HOURS_ENABLED, false)
        val quietActiveNow = ReminderReceiver.isSuppressedByQuietHours(context, ReminderReceiver.CATEGORY_TASKS)

        return NotificationHealthStatus(
            postNotificationGranted = postGranted,
            systemNotificationsEnabled = systemEnabled,
            exactAlarmsAllowed = exactAllowed,
            batteryUnrestricted = batteryUnrestricted,
            quietHoursActiveNow = quietActiveNow,
            quietHoursEnabled = quietEnabled,
            scheduledTotal = scheduledTotal,
            sectionSummary = sectionSummary
        )
    }

    fun loadHydrationConfig(context: Context): HydrationReminderConfig {
        val prefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
        return HydrationReminderConfig(
            enabled = prefs.getBoolean(PREF_WATER_REMINDERS_ENABLED, false),
            intervalMinutes = prefs.getInt(PREF_WATER_INTERVAL_MINS, 60).coerceIn(15, 240),
            startTime = prefs.getString(PREF_WATER_START_TIME, "08:00") ?: "08:00",
            endTime = prefs.getString(PREF_WATER_END_TIME, "21:00") ?: "21:00"
        )
    }

    fun saveHydrationConfig(context: Context, config: HydrationReminderConfig) {
        val prefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(PREF_WATER_REMINDERS_ENABLED, config.enabled)
            .putInt(PREF_WATER_INTERVAL_MINS, config.intervalMinutes.coerceIn(15, 240))
            .putString(PREF_WATER_START_TIME, ReminderReceiver.parseTo24HourTime(config.startTime) ?: "08:00")
            .putString(PREF_WATER_END_TIME, ReminderReceiver.parseTo24HourTime(config.endTime) ?: "21:00")
            .apply()
        if (config.enabled) {
            scheduleWaterReminder(context)
        } else {
            cancelWaterReminder(context)
        }
    }

    fun clearDedupKeysWithPrefix(context: Context, prefix: String) {
        try {
            val prefs = context.getSharedPreferences(NOTIFIED_PREFS, Context.MODE_PRIVATE)
            val allKeys = prefs.all.keys.filter { it.startsWith(prefix) }
            if (allKeys.isNotEmpty()) {
                val editor = prefs.edit()
                allKeys.forEach { editor.remove(it) }
                editor.apply()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // --- 1. Notes ---
    fun scheduleNoteReminder(context: Context, note: NoteEntity): Boolean {
        val rDate = note.reminderDate?.take(10)?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        val rTime24 = ReminderReceiver.parseTo24HourTime(note.reminderTime)
        if (rDate == null || rTime24 == null) {
            cancelNoteReminder(context, note.id)
            return false
        }
        val sdfFull = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val triggerMillis = try { sdfFull.parse("$rDate $rTime24")?.time } catch (_: Exception) { null } ?: return false
        val now = System.currentTimeMillis()
        if (triggerMillis <= now - ReminderReceiver.MISSED_TRIGGER_WINDOW_MS) {
            cancelNoteReminder(context, note.id)
            return false
        }
        val effectiveTrigger = if (triggerMillis <= now) now + 2_000L else triggerMillis
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_NOTE_REMINDER
            putExtra("note_id", note.id)
            putExtra("trigger_date", rDate)
            putExtra("trigger_time", rTime24)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ("note_" + note.id).hashCode(),
            intent,
            pendingIntentFlags()
        )
        ReminderReceiver.scheduleExactOrFallback(alarmManager, effectiveTrigger, pendingIntent)
        return true
    }

    fun cancelNoteReminder(context: Context, noteId: String) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_NOTE_REMINDER
                putExtra("note_id", noteId)
            }
            val pi = PendingIntent.getBroadcast(context, ("note_" + noteId).hashCode(), intent, pendingIntentFlags())
            alarmManager.cancel(pi)
            pi.cancel()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // --- 2. Wishlist ---
    fun scheduleWishlistReminder(context: Context, item: WishItemEntity): Boolean {
        if (!item.remindMe || item.purchased) {
            cancelWishlistReminder(context, item.id)
            return false
        }
        val rDate = item.reminderDate?.take(10)?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        val rTime24 = ReminderReceiver.parseTo24HourTime(item.reminderTime)
        if (rDate == null || rTime24 == null) {
            cancelWishlistReminder(context, item.id)
            return false
        }
        val sdfFull = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val triggerMillis = try { sdfFull.parse("$rDate $rTime24")?.time } catch (_: Exception) { null } ?: return false
        val now = System.currentTimeMillis()
        if (triggerMillis <= now - ReminderReceiver.MISSED_TRIGGER_WINDOW_MS) {
            cancelWishlistReminder(context, item.id)
            return false
        }
        val effectiveTrigger = if (triggerMillis <= now) now + 2_000L else triggerMillis
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_WISHLIST_REMINDER
            putExtra("wish_id", item.id)
            putExtra("trigger_date", rDate)
            putExtra("trigger_time", rTime24)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            ("wish_" + item.id).hashCode(),
            intent,
            pendingIntentFlags()
        )
        ReminderReceiver.scheduleExactOrFallback(alarmManager, effectiveTrigger, pi)
        return true
    }

    fun cancelWishlistReminder(context: Context, itemId: String) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_WISHLIST_REMINDER
                putExtra("wish_id", itemId)
            }
            val pi = PendingIntent.getBroadcast(context, ("wish_" + itemId).hashCode(), intent, pendingIntentFlags())
            alarmManager.cancel(pi)
            pi.cancel()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // --- 3. Occasions / Birthdays ---
    fun scheduleOccasionReminder(context: Context, bday: BirthdayEntity): Boolean {
        if (!bday.remindMe) {
            cancelOccasionReminder(context, bday.id)
            return false
        }
        val options = bday.reminderOptions
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() && !it.equals("None", ignoreCase = true) }
            ?: emptyList()
        val activeOptions = if (options.isEmpty()) listOf("On the day (09:00)") else options

        val daysUntil = TrackWiseUtils.getDaysUntil(bday)
        if (daysUntil < 0) return false

        val rTime24 = ReminderReceiver.parseTo24HourTime(bday.reminderTime) ?: "09:00"
        val timeParts = rTime24.split(":")
        val hour = timeParts.getOrNull(0)?.toIntOrNull() ?: 9
        val minute = timeParts.getOrNull(1)?.toIntOrNull() ?: 0

        val now = System.currentTimeMillis()
        var bestTrigger: Pair<String, Long>? = null

        activeOptions.forEach { opt ->
            val offsetDays = when {
                opt.contains("1 week", ignoreCase = true) -> 7
                opt.contains("3 days", ignoreCase = true) -> 3
                opt.contains("2 days", ignoreCase = true) -> 2
                opt.contains("1 day", ignoreCase = true) -> 1
                else -> 0
            }
            val triggerDaysFromToday = daysUntil - offsetDays
            if (triggerDaysFromToday >= 0) {
                val cal = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, triggerDaysFromToday)
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val ms = cal.timeInMillis
                if (ms > now - ReminderReceiver.MISSED_TRIGGER_WINDOW_MS) {
                    val effectiveMs = if (ms <= now) now + 2_000L else ms
                    if (bestTrigger == null || effectiveMs < bestTrigger!!.second) {
                        bestTrigger = opt to effectiveMs
                    }
                }
            }
        }

        val (bestOption, triggerMillis) = bestTrigger ?: run {
            cancelOccasionReminder(context, bday.id)
            return false
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_OCCASION_REMINDER
            putExtra("birthday_id", bday.id)
            putExtra("option_label", bestOption)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            ("bday_" + bday.id).hashCode(),
            intent,
            pendingIntentFlags()
        )
        ReminderReceiver.scheduleExactOrFallback(alarmManager, triggerMillis, pi)
        return true
    }

    fun cancelOccasionReminder(context: Context, bdayId: String) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_OCCASION_REMINDER
                putExtra("birthday_id", bdayId)
            }
            val pi = PendingIntent.getBroadcast(context, ("bday_" + bdayId).hashCode(), intent, pendingIntentFlags())
            alarmManager.cancel(pi)
            pi.cancel()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // --- 4. Alarms (Clock Alarms) ---
    fun computeNextAlarmTriggerMillis(alarm: AlarmEntity): Long? {
        if (!alarm.isEnabled) return null
        val repeatDays = TrackWiseUtils.deserializeStringList(alarm.repeatDaysJson)
            .map { it.trim().take(3).lowercase(Locale.US) }
            .filter { it.isNotBlank() }
            .toSet()

        val now = System.currentTimeMillis()
        for (dayOffset in 0..7) {
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.HOUR_OF_DAY, alarm.hour.coerceIn(0, 23))
                set(Calendar.MINUTE, alarm.minute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis <= now) continue
            if (repeatDays.isEmpty()) {
                return cal.timeInMillis
            }
            val dayName = SimpleDateFormat("EEE", Locale.US).format(cal.time).take(3).lowercase(Locale.US)
            if (repeatDays.contains(dayName)) {
                return cal.timeInMillis
            }
        }
        return null
    }

    fun scheduleAlarmReminder(context: Context, alarm: AlarmEntity): Boolean {
        if (!alarm.isEnabled) {
            cancelAlarmReminder(context, alarm.id)
            return false
        }
        val triggerMillis = computeNextAlarmTriggerMillis(alarm) ?: return false
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_ALARM_REMINDER
            putExtra("alarm_id", alarm.id)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            ("alarm_" + alarm.id).hashCode(),
            intent,
            pendingIntentFlags()
        )

        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                val showIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("target_tab", "workspace")
                    putExtra("target_sub_tab", 4)
                    putExtra("target_utility_tab", 0)
                }
                val showPi = PendingIntent.getActivity(
                    context,
                    ("alarm_show_" + alarm.id).hashCode(),
                    showIntent,
                    pendingIntentFlags()
                )
                alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerMillis, showPi), pi)
            } else {
                ReminderReceiver.scheduleExactOrFallback(alarmManager, triggerMillis, pi)
            }
        } catch (e: Exception) {
            ReminderReceiver.scheduleExactOrFallback(alarmManager, triggerMillis, pi)
        }
        return true
    }

    fun cancelAlarmReminder(context: Context, alarmId: String) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_ALARM_REMINDER
                putExtra("alarm_id", alarmId)
            }
            val pi = PendingIntent.getBroadcast(context, ("alarm_" + alarmId).hashCode(), intent, pendingIntentFlags())
            alarmManager.cancel(pi)
            pi.cancel()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // --- 5. Tasbih / Zikar ---
    fun scheduleZikarReminder(context: Context, zikar: TasbihZikarItem): Boolean {
        if (!zikar.remindMe || zikar.reminderTime.isNullOrBlank()) {
            cancelZikarReminder(context, zikar.id)
            return false
        }
        val timesList = zikar.reminderTime.split(",").map { it.trim() }.mapNotNull { ReminderReceiver.parseTo24HourTime(it) }.distinct()
        if (timesList.isEmpty()) {
            cancelZikarReminder(context, zikar.id)
            return false
        }
        val sdfFull = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sdfDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val now = System.currentTimeMillis()
        var bestPair: Pair<String, Long>? = null

        for (dayOffset in 0..7) {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
            val dateStr = sdfDate.format(cal.time)
            if (!TasbihZikarStore.shouldShowZikarOnDate(zikar, dateStr)) continue
            timesList.forEach { rTime24 ->
                val ms = try { sdfFull.parse("$dateStr $rTime24")?.time } catch (_: Exception) { null }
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
            action = ReminderReceiver.ACTION_ZIKAR_REMINDER
            putExtra("zikar_id", zikar.id)
            putExtra("trigger_time", nextTime24)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            ("zikar_" + zikar.id).hashCode(),
            intent,
            pendingIntentFlags()
        )
        ReminderReceiver.scheduleExactOrFallback(alarmManager, triggerMillis, pi)
        return true
    }

    fun cancelZikarReminder(context: Context, zikarId: String) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_ZIKAR_REMINDER
                putExtra("zikar_id", zikarId)
            }
            val pi = PendingIntent.getBroadcast(context, ("zikar_" + zikarId).hashCode(), intent, pendingIntentFlags())
            alarmManager.cancel(pi)
            pi.cancel()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // --- 6. Hydration / Water Intake ---
    fun computeNextWaterTriggerMillis(config: HydrationReminderConfig, nowMs: Long = System.currentTimeMillis()): Long? {
        if (!config.enabled) return null
        val startMin = parseMinutes(config.startTime) ?: (8 * 60)
        val endMin = parseMinutes(config.endTime) ?: (21 * 60)
        val interval = config.intervalMinutes.coerceIn(15, 240)

        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val nextSlotMin = if (nowMin < startMin) {
            startMin
        } else {
            val steps = ((nowMin - startMin) / interval) + 1
            startMin + steps * interval
        }

        val targetCal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (nextSlotMin <= endMin) {
            targetCal.set(Calendar.HOUR_OF_DAY, nextSlotMin / 60)
            targetCal.set(Calendar.MINUTE, nextSlotMin % 60)
        } else {
            targetCal.add(Calendar.DAY_OF_YEAR, 1)
            targetCal.set(Calendar.HOUR_OF_DAY, startMin / 60)
            targetCal.set(Calendar.MINUTE, startMin % 60)
        }
        return targetCal.timeInMillis
    }

    private fun parseMinutes(timeStr: String): Int? {
        val t24 = ReminderReceiver.parseTo24HourTime(timeStr) ?: return null
        val parts = t24.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
        return h * 60 + m
    }

    fun scheduleWaterReminder(context: Context): Boolean {
        val config = loadHydrationConfig(context)
        if (!config.enabled) {
            cancelWaterReminder(context)
            return false
        }
        val triggerMillis = computeNextWaterTriggerMillis(config) ?: return false
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_WATER_REMINDER
        }
        val pi = PendingIntent.getBroadcast(context, 77001, intent, pendingIntentFlags())
        ReminderReceiver.scheduleExactOrFallback(alarmManager, triggerMillis, pi)
        return true
    }

    fun cancelWaterReminder(context: Context) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_WATER_REMINDER
            }
            val pi = PendingIntent.getBroadcast(context, 77001, intent, pendingIntentFlags())
            alarmManager.cancel(pi)
            pi.cancel()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // --- 7. Stock Market T+1 / T+2 & Capital Replenish Recovery ---
    fun scheduleStockTradeAlert(
        context: Context,
        uniqueKey: String,
        title: String,
        message: String,
        triggerTimeMillis: Long
    ): Boolean {
        val now = System.currentTimeMillis()
        if (triggerTimeMillis <= now) return false
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val reqCode = ("stock_" + uniqueKey).hashCode()
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_STOCK_ALERT
            putExtra("title", title)
            putExtra("message", message)
            putExtra("notification_id", reqCode)
        }
        val pi = PendingIntent.getBroadcast(context, reqCode, intent, pendingIntentFlags())
        ReminderReceiver.scheduleExactOrFallback(alarmManager, triggerTimeMillis, pi)
        return true
    }

    fun rescheduleStockAlertsForTrades(context: Context, trades: List<StockTradeEntity>): Int {
        val now = System.currentTimeMillis()
        var count = 0
        trades.forEach { trade ->
            if (!trade.isClosed) {
                if (trade.dematSettlementTime > now) {
                    val msg = "${trade.trancheId} (${trade.stockName}): Demat settlement confirmed (T+1). Shares ready tomorrow at 9:15 AM."
                    if (scheduleStockTradeAlert(context, "${trade.id}_t1", "Settlement Confirmed", msg, trade.dematSettlementTime)) {
                        count++
                    }
                }
                if (trade.eligibleSellTime > now) {
                    val msg = "${trade.trancheId} (${trade.stockName}): Eligible to sell now! T+2 holding window unlocked."
                    if (scheduleStockTradeAlert(context, "${trade.id}_t2", "Sell Eligibility Active", msg, trade.eligibleSellTime)) {
                        count++
                    }
                }
            } else {
                val settled = trade.fundsSettledTime
                if (settled != null && settled > now) {
                    val msg = "${trade.trancheId}: Capital replenished from ${trade.stockName} sale. Ready for your next trade!"
                    if (scheduleStockTradeAlert(context, "${trade.id}_funds", "Capital Replenished", msg, settled)) {
                        count++
                    }
                }
            }
        }
        return count
    }

    // --- 8. 5-Second Real Background Alarm Test ---
    fun scheduleDelayedTestAlarm(context: Context, delaySeconds: Int = 5): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val triggerAt = System.currentTimeMillis() + delaySeconds * 1000L
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TEST_BACKGROUND_ALARM
            putExtra("delay_seconds", delaySeconds)
        }
        val pi = PendingIntent.getBroadcast(context, 77999, intent, pendingIntentFlags())
        ReminderReceiver.scheduleExactOrFallback(alarmManager, triggerAt, pi)
        return true
    }
}
