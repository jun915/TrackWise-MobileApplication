package com.example.ui

import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandRose
import com.example.ui.theme.BrandViolet
import com.example.repository.TrackWiseRepository
import com.example.utils.TrackWiseUtils
import com.example.utils.SecurityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.max

class TrackWiseViewModel(
    application: Application,
    private val repository: TrackWiseRepository
) : AndroidViewModel(application) {

    // --- Session State ---
    private val _sessionUser = MutableStateFlow<UserEntity?>(null)
    val sessionUser: StateFlow<UserEntity?> = _sessionUser.asStateFlow()

    val isLoggedIn: Flow<Boolean> = _sessionUser.map { it != null }

    // --- Temporary Error/Success States ---
    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _successMessage = MutableStateFlow<String?>(null)
    val successMessage: StateFlow<String?> = _successMessage.asStateFlow()

    // --- Notification State ---
    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    private val _notificationNavigateTab = MutableStateFlow<String?>(null)
    val notificationNavigateTab: StateFlow<String?> = _notificationNavigateTab.asStateFlow()

    // --- Achievement & Streak Milestone Celebration Queue + Unified Mastery Board ---
    private val _celebrationQueue = MutableStateFlow<List<CelebrationEvent>>(emptyList())
    val celebrationQueue: StateFlow<List<CelebrationEvent>> = _celebrationQueue.asStateFlow()

    private val _allAchievements = MutableStateFlow<List<AchievementItemSpec>>(emptyList())
    val allAchievements: StateFlow<List<AchievementItemSpec>> = _allAchievements.asStateFlow()

    private val _achievementSignalVersion = MutableStateFlow(0L)

    @Volatile
    private var suppressCelebrationsUntilMs: Long = 0L

    private val celebrationLock = Any()

    private fun getCelebrationPrefs() =
        getApplication<Application>().getSharedPreferences("trackwise_celebrations", Context.MODE_PRIVATE)

    private fun getSignalPrefs() =
        getApplication<Application>().getSharedPreferences("trackwise_achievement_signals", Context.MODE_PRIVATE)

    private fun bumpAchievementSignals() {
        _achievementSignalVersion.value = _achievementSignalVersion.value + 1L
    }

    private fun readAchievementTelemetry(
        userId: String,
        tasbihZikars: List<TasbihZikarItem>
    ): AchievementTelemetry {
        val prefs = getSignalPrefs()
        val persistedTargets = prefs.getInt("tasbih_targets_$userId", 0)
        val completedHistoryTargets = tasbihZikars.sumOf { it.completedPeriodKeys.size }
        val customZikars = tasbihZikars.count { !it.isPreset }
        val persistedTaps = prefs.getInt("tasbih_taps_$userId", 0)
        val currentSessionTaps = tasbihZikars.sumOf { it.currentCount }
        return AchievementTelemetry(
            earlyBirdCount = prefs.getInt("early_bird_$userId", 0),
            nightOwlCount = prefs.getInt("night_owl_$userId", 0),
            midnightCount = prefs.getInt("midnight_$userId", 0),
            dawnDevoteeCount = prefs.getInt("dawn_devotee_$userId", 0),
            comeback3Count = prefs.getInt("comeback_3_$userId", 0),
            comeback7Count = prefs.getInt("comeback_7_$userId", 0),
            mindfulResumeCount = prefs.getInt("mindful_resume_$userId", 0),
            focusSessionsCompleted = prefs.getInt("focus_sessions_$userId", 0),
            focusMinutesCompleted = prefs.getInt("focus_minutes_$userId", 0),
            lateNightNotesCount = prefs.getInt("late_night_notes_$userId", 0),
            tasbihLifetimeTaps = maxOf(persistedTaps, currentSessionTaps),
            tasbihTargetsCompleted = maxOf(persistedTargets, completedHistoryTargets),
            tasbihCustomCount = customZikars,
            bestDailyPillarsCount = prefs.getInt("best_daily_pillars_$userId", 0),
            sameDayIncomeAndSavingsCount = prefs.getInt("same_day_income_savings_$userId", 0)
        )
    }

    data class FocusSessionRecord(
        val date: String, // YYYY-MM-DD
        val minutes: Int,
        val timestampMs: Long
    )

    data class AnalyticsTelemetry(
        val focusSessionsTotal: Int = 0,
        val focusMinutesTotal: Int = 0,
        val focusSessions: List<FocusSessionRecord> = emptyList(),
        val tasbihLifetimeTaps: Int = 0,
        val tasbihTargetsCompleted: Int = 0,
        val dailyTasbihTaps: Map<String, Int> = emptyMap()
    )

    private fun readFocusSessionRecords(userId: String): List<FocusSessionRecord> {
        if (userId.isBlank()) return emptyList()
        val raw = getSignalPrefs().getString("focus_history_json_$userId", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            val list = ArrayList<FocusSessionRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val d = obj.optString("d", "")
                val m = obj.optInt("m", 0)
                val ts = obj.optLong("t", 0L)
                if (d.isNotBlank() && m > 0) {
                    list.add(FocusSessionRecord(date = d, minutes = m, timestampMs = ts))
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun readDailyTasbihTaps(userId: String): Map<String, Int> {
        if (userId.isBlank()) return emptyMap()
        val raw = getSignalPrefs().getString("tasbih_daily_taps_json_$userId", "") ?: ""
        if (raw.isBlank()) return emptyMap()
        return try {
            val obj = org.json.JSONObject(raw)
            val map = LinkedHashMap<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optInt(k, 0)
                if (v > 0) map[k] = v
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun recordDailyPillar(userId: String, pillar: String) {
        if (userId.isBlank()) return
        val prefs = getSignalPrefs()
        val today = TrackWiseUtils.getTodayString()
        val dateKey = "pillars_date_$userId"
        val setKey = "pillars_set_$userId"
        val storedDate = prefs.getString(dateKey, "")
        val currentSet = if (storedDate == today) {
            (prefs.getStringSet(setKey, emptySet()) ?: emptySet()).toMutableSet()
        } else {
            mutableSetOf()
        }
        val added = currentSet.add(pillar)
        val prevBest = prefs.getInt("best_daily_pillars_$userId", 0)
        val newBest = maxOf(prevBest, currentSet.size)
        if (added || storedDate != today || newBest != prevBest) {
            prefs.edit()
                .putString(dateKey, today)
                .putStringSet(setKey, currentSet.toSet())
                .putInt("best_daily_pillars_$userId", newBest)
                .apply()
            bumpAchievementSignals()
        }
    }

    private fun recordTimeOfDayCompletion(userId: String, includeDawnDevotee: Boolean = true) {
        if (userId.isBlank()) return
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val today = TrackWiseUtils.getTodayString()
        val prefs = getSignalPrefs()
        val editor = prefs.edit()
        var changed = false

        if (includeDawnDevotee && hour in 4..5) {
            val lastKey = "dawn_devotee_last_$userId"
            if (prefs.getString(lastKey, "") != today) {
                editor.putString(lastKey, today)
                    .putInt("dawn_devotee_$userId", prefs.getInt("dawn_devotee_$userId", 0) + 1)
                changed = true
            }
        }
        if (hour < 7) {
            val lastKey = "early_bird_last_$userId"
            if (prefs.getString(lastKey, "") != today) {
                editor.putString(lastKey, today)
                    .putInt("early_bird_$userId", prefs.getInt("early_bird_$userId", 0) + 1)
                changed = true
            }
        }
        if (hour >= 22) {
            val lastKey = "night_owl_last_$userId"
            if (prefs.getString(lastKey, "") != today) {
                editor.putString(lastKey, today)
                    .putInt("night_owl_$userId", prefs.getInt("night_owl_$userId", 0) + 1)
                changed = true
            }
        }
        if (hour == 23) {
            val lastKey = "midnight_last_$userId"
            if (prefs.getString(lastKey, "") != today) {
                editor.putString(lastKey, today)
                    .putInt("midnight_$userId", prefs.getInt("midnight_$userId", 0) + 1)
                changed = true
            }
        }

        if (changed) {
            editor.apply()
            bumpAchievementSignals()
        }
    }

    private fun recordStreakComeback(
        userId: String,
        previousStreak: Int,
        previousMaxStreak: Int,
        newStreak: Int
    ) {
        if (userId.isBlank() || previousMaxStreak <= previousStreak) return
        val prefs = getSignalPrefs()
        val editor = prefs.edit()
        var changed = false
        if (previousStreak < 3 && newStreak >= 3) {
            editor.putInt("comeback_3_$userId", prefs.getInt("comeback_3_$userId", 0) + 1)
            changed = true
        }
        if (previousStreak < 7 && newStreak >= 7) {
            editor.putInt("comeback_7_$userId", prefs.getInt("comeback_7_$userId", 0) + 1)
            changed = true
        }
        if (changed) {
            editor.apply()
            bumpAchievementSignals()
        }
    }

    private fun recordMindfulResume(userId: String) {
        if (userId.isBlank()) return
        val prefs = getSignalPrefs()
        prefs.edit()
            .putInt("mindful_resume_$userId", prefs.getInt("mindful_resume_$userId", 0) + 1)
            .apply()
        bumpAchievementSignals()
    }

    private fun recordLateNightNote(userId: String) {
        if (userId.isBlank()) return
        val prefs = getSignalPrefs()
        prefs.edit()
            .putInt("late_night_notes_$userId", prefs.getInt("late_night_notes_$userId", 0) + 1)
            .apply()
        bumpAchievementSignals()
    }

    private fun recordTasbihTap(userId: String, reachedTarget: Boolean) {
        if (userId.isBlank()) return
        val prefs = getSignalPrefs()
        val today = TrackWiseUtils.getTodayString()
        val dailyObj = try {
            val raw = prefs.getString("tasbih_daily_taps_json_$userId", "") ?: ""
            if (raw.isNotBlank()) org.json.JSONObject(raw) else org.json.JSONObject()
        } catch (_: Exception) {
            org.json.JSONObject()
        }
        dailyObj.put(today, dailyObj.optInt(today, 0) + 1)
        val editor = prefs.edit()
            .putInt("tasbih_taps_$userId", prefs.getInt("tasbih_taps_$userId", 0) + 1)
            .putString("tasbih_daily_taps_json_$userId", dailyObj.toString())
        if (reachedTarget) {
            editor.putInt("tasbih_targets_$userId", prefs.getInt("tasbih_targets_$userId", 0) + 1)
        }
        editor.apply()
        bumpAchievementSignals()
    }

    fun recordFocusSessionCompleted(durationSeconds: Long) {
        val userId = _sessionUser.value?.id ?: return
        if (durationSeconds <= 0L) return
        val minutes = maxOf(1, (durationSeconds / 60L).toInt())
        val today = TrackWiseUtils.getTodayString()
        val nowMs = System.currentTimeMillis()
        val prefs = getSignalPrefs()
        val historyArr = try {
            val raw = prefs.getString("focus_history_json_$userId", "") ?: ""
            if (raw.isNotBlank()) org.json.JSONArray(raw) else org.json.JSONArray()
        } catch (_: Exception) {
            org.json.JSONArray()
        }
        historyArr.put(
            org.json.JSONObject()
                .put("d", today)
                .put("m", minutes)
                .put("t", nowMs)
        )
        // Keep last 400 sessions so preferences remain compact and fast
        val trimmedArr = if (historyArr.length() > 400) {
            val next = org.json.JSONArray()
            for (i in (historyArr.length() - 400) until historyArr.length()) {
                next.put(historyArr.get(i))
            }
            next
        } else historyArr
        prefs.edit()
            .putInt("focus_sessions_$userId", prefs.getInt("focus_sessions_$userId", 0) + 1)
            .putInt("focus_minutes_$userId", prefs.getInt("focus_minutes_$userId", 0) + minutes)
            .putString("focus_history_json_$userId", trimmedArr.toString())
            .apply()
        recordDailyPillar(userId, "focus")
        bumpAchievementSignals()
    }

    private fun getSeenCelebrationIds(userId: String): MutableSet<String> {
        val stored = getCelebrationPrefs().getStringSet("seen_ids_$userId", emptySet()) ?: emptySet()
        return stored.toMutableSet()
    }

    private fun saveSeenCelebrationIds(userId: String, ids: Set<String>) {
        getCelebrationPrefs().edit()
            .putStringSet("seen_ids_$userId", ids.toSet())
            .putBoolean("baseline_v2_seeded_$userId", true)
            .apply()
    }

    private fun isCelebrationBaselineSeeded(userId: String): Boolean {
        return getCelebrationPrefs().getBoolean("baseline_v2_seeded_$userId", false)
    }

    fun dismissCurrentCelebration() {
        synchronized(celebrationLock) {
            val current = _celebrationQueue.value
            if (current.isNotEmpty()) {
                _celebrationQueue.value = current.drop(1)
            }
        }
    }

    private fun enqueueCelebrations(userId: String, events: List<CelebrationEvent>) {
        if (events.isEmpty()) return
        if (System.currentTimeMillis() < suppressCelebrationsUntilMs) {
            synchronized(celebrationLock) {
                val seen = getSeenCelebrationIds(userId)
                seen.addAll(events.map { it.id })
                saveSeenCelebrationIds(userId, seen)
            }
            return
        }
        synchronized(celebrationLock) {
            val seen = getSeenCelebrationIds(userId)
            val queuedIds = _celebrationQueue.value.map { it.id }.toSet()
            val fresh = events.filter { it.id !in seen && it.id !in queuedIds }
            if (fresh.isEmpty()) return
            seen.addAll(fresh.map { it.id })
            saveSeenCelebrationIds(userId, seen)
            _celebrationQueue.value = _celebrationQueue.value + fresh
        }
    }

    private fun emitHabitStreakMilestones(
        userId: String,
        habitName: String,
        habitId: String,
        newMilestones: List<Int>
    ) {
        if (newMilestones.isEmpty()) return
        val events = newMilestones.sorted().map { days ->
            val spec = ALL_STANDARD_HABIT_BADGES.find { it.days == days }
            val tierLabel = (spec?.tier ?: "Milestone").uppercase(Locale.US)
            val accent = when {
                days >= 180 -> BrandRose
                days >= 60 -> BrandAmber
                days >= 14 -> BrandViolet
                else -> BrandOrange
            }
            CelebrationEvent(
                id = "streak:$habitId:$days",
                title = spec?.name ?: "$days-Day Streak",
                subtitle = "$days-day streak on $habitName${if (spec != null) " • ${spec.desc}" else ""}",
                tier = tierLabel,
                icon = Icons.Default.EmojiEvents,
                accentColor = accent,
                badgeMedal = spec?.medal,
                isStreakMilestone = true
            )
        }
        enqueueCelebrations(userId, events)
    }

    private data class CoreAchievementBatch(
        val tasks: List<TaskEntity>,
        val habits: List<HabitEntity>,
        val financeLogs: List<FinanceLogEntity>,
        val wishlist: List<WishItemEntity>,
        val birthdays: List<BirthdayEntity>
    )

    private data class AuxiliaryAchievementBatch(
        val friends: List<FriendConnectionEntity>,
        val alarms: List<AlarmEntity>,
        val waterLogs: List<WaterLogEntity>,
        val streakHistory: List<StreakHistoryEntity>,
        val weightEntries: List<WeightEntryEntity>
    )

    private data class WellnessAchievementBatch(
        val exerciseLogs: List<ExerciseLogEntity>,
        val sleepLogs: List<SleepLogEntity>,
        val vitalReadings: List<VitalReadingEntity>,
        val tabletReminders: List<TabletReminderEntity>
    )

    private data class LifeAchievementBatch(
        val stockTrades: List<StockTradeEntity>,
        val groceryItems: List<GroceryItemEntity>,
        val notebooks: List<NotebookEntity>,
        val notes: List<NoteEntity>,
        val netWorthItems: List<NetWorthItemEntity>
    )

    private data class RuntimeAchievementBatch(
        val badHabits: List<BadHabitSpec>,
        val tasbihZikars: List<TasbihZikarItem>,
        val todayScore: Int,
        val signalVersion: Long
    )

    private data class AchievementEvaluationSnapshot(
        val userId: String,
        val core: CoreAchievementBatch,
        val aux: AuxiliaryAchievementBatch,
        val wellness: WellnessAchievementBatch,
        val life: LifeAchievementBatch,
        val runtime: RuntimeAchievementBatch
    )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class, kotlinx.coroutines.FlowPreview::class)
    private fun startAchievementCelebrationObserver() {
        viewModelScope.launch(Dispatchers.IO) {
            _sessionUser.flatMapLatest { user ->
                if (user == null) {
                    _celebrationQueue.value = emptyList()
                    _allAchievements.value = emptyList()
                    flowOf<AchievementEvaluationSnapshot?>(null)
                } else {
                    val coreFlow = combine(
                        repository.getTasksFlow(user.id),
                        repository.getHabitsFlow(user.id),
                        repository.getFinanceLogsFlow(user.id),
                        repository.getWishlistFlow(user.id),
                        repository.getBirthdaysFlow(user.id)
                    ) { tasks, habits, financeLogs, wishlist, birthdays ->
                        CoreAchievementBatch(tasks, habits, financeLogs, wishlist, birthdays)
                    }
                    val auxFlow = combine(
                        repository.getFriendsFlow(user.id),
                        repository.getAlarmsFlow(user.id),
                        repository.getWaterLogsFlow(user.id),
                        repository.getStreakHistoryFlow(user.id),
                        repository.getWeightEntriesFlow(user.id)
                    ) { friends, alarms, waterLogs, streakHistory, weightEntries ->
                        AuxiliaryAchievementBatch(friends, alarms, waterLogs, streakHistory, weightEntries)
                    }
                    val wellnessFlow = combine(
                        repository.getExerciseLogsFlow(user.id),
                        repository.getSleepLogsFlow(user.id),
                        repository.getVitalsFlow(user.id),
                        repository.getTabletRemindersFlow(user.id)
                    ) { exerciseLogs, sleepLogs, vitalReadings, tabletReminders ->
                        WellnessAchievementBatch(exerciseLogs, sleepLogs, vitalReadings, tabletReminders)
                    }
                    val lifeFlow = combine(
                        repository.getStockTradesFlow(user.id),
                        repository.getGroceryItemsFlow(user.id),
                        repository.getNotebooksFlow(user.id),
                        repository.getAllNotesFlow(user.id),
                        repository.getNetWorthItemsFlow(user.id)
                    ) { stockTrades, groceryItems, notebooks, notes, netWorthItems ->
                        LifeAchievementBatch(stockTrades, groceryItems, notebooks, notes, netWorthItems)
                    }
                    val runtimeFlow = combine(
                        _badHabits,
                        _tasbihZikars,
                        todayScore,
                        _achievementSignalVersion
                    ) { badHabitsList, tasbihList, score, signalVer ->
                        RuntimeAchievementBatch(badHabitsList, tasbihList, score, signalVer)
                    }
                    combine(coreFlow, auxFlow, wellnessFlow, lifeFlow, runtimeFlow) { core, aux, wellness, life, runtime ->
                        AchievementEvaluationSnapshot(
                            userId = user.id,
                            core = core,
                            aux = aux,
                            wellness = wellness,
                            life = life,
                            runtime = runtime
                        )
                    }.distinctUntilChanged().debounce(750L)
                }
            }.collect { snapshot ->
                if (snapshot == null) return@collect
                evaluateAchievementsForCelebration(snapshot)
            }
        }
    }

    private val hydratedCelebrationUserIds = mutableSetOf<String>()

    private fun evaluateAchievementsForCelebration(snapshot: AchievementEvaluationSnapshot) {
        val userId = snapshot.userId
        val core = snapshot.core
        val aux = snapshot.aux
        val wellness = snapshot.wellness
        val life = snapshot.life
        val runtime = snapshot.runtime

        val seerahBookmarksCount = try {
            val seerahPrefs = getApplication<Application>().getSharedPreferences("seerah_preferences", Context.MODE_PRIVATE)
            (seerahPrefs.getStringSet("seerah_bookmarks", emptySet()) ?: emptySet()).size
        } catch (_: Exception) {
            0
        }

        val totalXP = aux.streakHistory.sumOf { it.score } + runtime.todayScore
        val userLevel = totalXP / 1000 + 1
        val financeNetWorth = core.financeLogs.filter { it.type == "income" || it.type == "savings" }.sumOf { it.amount } -
            core.financeLogs.filter { it.type == "expense" }.sumOf { it.amount }
        val itemsNetWorth = if (life.netWorthItems.isNotEmpty()) {
            life.netWorthItems.filter { it.type.equals("asset", ignoreCase = true) }.sumOf { it.amount } -
                life.netWorthItems.filter { it.type.equals("liability", ignoreCase = true) }.sumOf { it.amount }
        } else {
            Double.NEGATIVE_INFINITY
        }
        val netWorth = maxOf(financeNetWorth, itemsNetWorth)
        val telemetry = readAchievementTelemetry(userId, runtime.tasbihZikars)

        val systemAchievements = getAllSystemAchievements(
            allTasks = core.tasks,
            allHabits = core.habits,
            allFinanceLogs = core.financeLogs,
            allWishlist = core.wishlist,
            allBirthdays = core.birthdays,
            badHabits = runtime.badHabits,
            socialCircleSize = aux.friends.size,
            hasActiveAlarm = aux.alarms.any { it.isEnabled },
            alarmsCount = aux.alarms.size,
            waterLogs = aux.waterLogs,
            streakHistory = aux.streakHistory,
            userLevel = userLevel,
            totalXP = totalXP,
            bookmarkedSeerahCount = seerahBookmarksCount,
            weightEntriesCount = aux.weightEntries.size,
            netWorth = netWorth,
            exerciseLogs = wellness.exerciseLogs,
            sleepLogs = wellness.sleepLogs,
            vitalReadings = wellness.vitalReadings,
            tabletReminders = wellness.tabletReminders,
            stockTrades = life.stockTrades,
            groceryItems = life.groceryItems,
            notebooks = life.notebooks,
            notes = life.notes,
            netWorthItems = life.netWorthItems,
            telemetry = telemetry
        )

        // Publish unified Mastery Board (21 streak milestones + all system & secret achievements)
        _allAchievements.value = getAllMasteryBoardItems(core.habits, systemAchievements)

        val unlockedNow = systemAchievements.filter { it.progress >= it.target }

        // First hydrated snapshot for this user in this session (or first run on v2 taxonomy):
        // Silently baseline already-unlocked achievements and habit badges so existing users aren't flooded.
        val isFirstSessionHydration = synchronized(celebrationLock) {
            hydratedCelebrationUserIds.add(userId)
        }
        val shouldSilentlyBaseline = isFirstSessionHydration ||
            !isCelebrationBaselineSeeded(userId) ||
            System.currentTimeMillis() < suppressCelebrationsUntilMs

        if (shouldSilentlyBaseline) {
            synchronized(celebrationLock) {
                val seen = getSeenCelebrationIds(userId)
                unlockedNow.forEach { spec -> seen.add("ach:${spec.title}") }
                core.habits.forEach { habit ->
                    TrackWiseUtils.deserializeIntList(habit.badgesEarnedJson).forEach { milestone ->
                        seen.add("streak:${habit.id}:$milestone")
                    }
                }
                saveSeenCelebrationIds(userId, seen)
            }
            return
        }

        val newEvents = unlockedNow.map { spec ->
            CelebrationEvent(
                id = "ach:${spec.title}",
                title = spec.title,
                subtitle = spec.desc,
                tier = if (spec.isSecret) "SECRET • ${spec.tier}" else spec.tier,
                icon = spec.icon,
                accentColor = spec.iconColor,
                badgeMedal = spec.medal,
                isStreakMilestone = false
            )
        }
        enqueueCelebrations(userId, newEvents)
    }

    data class UndoActionState(
        val type: String, // "task" or "habit"
        val id: String,
        val title: String,
        val isCompleted: Boolean,
        val originalTask: TaskEntity? = null,
        val originalHabit: HabitEntity? = null,
        val timestamp: Long = System.currentTimeMillis()
    )

    private val _undoActionState = MutableStateFlow<UndoActionState?>(null)
    val undoActionState: StateFlow<UndoActionState?> = _undoActionState.asStateFlow()

    fun clearUndoAction() {
        _undoActionState.value = null
    }

    fun undoLastAction() {
        val state = _undoActionState.value ?: return
        _undoActionState.value = null
        viewModelScope.launch(Dispatchers.IO) {
            if (state.type == "task" && state.originalTask != null) {
                repository.insertTask(state.originalTask)
                triggerFakeSync()
            } else if (state.type == "habit" && state.originalHabit != null) {
                repository.insertHabit(state.originalHabit)
                triggerFakeSync()
            }
        }
    }

    fun setNotificationNavigateTab(tab: String?) {
        _notificationNavigateTab.value = tab
    }

    // --- Tasbih Quick Select Zikar State ---
    private val _tasbihZikars = MutableStateFlow<List<TasbihZikarItem>>(emptyList())
    val tasbihZikars: StateFlow<List<TasbihZikarItem>> = _tasbihZikars.asStateFlow()

    val analyticsTelemetry: StateFlow<AnalyticsTelemetry> = combine(
        _sessionUser,
        _achievementSignalVersion,
        _tasbihZikars
    ) { user, _, zikars ->
        val userId = user?.id.orEmpty()
        if (userId.isBlank()) {
            AnalyticsTelemetry()
        } else {
            val prefs = getSignalPrefs()
            val focusHistory = readFocusSessionRecords(userId)
            val focusSessionsTotal = maxOf(prefs.getInt("focus_sessions_$userId", 0), focusHistory.size)
            val focusMinutesTotal = maxOf(prefs.getInt("focus_minutes_$userId", 0), focusHistory.sumOf { it.minutes })
            val persistedTaps = prefs.getInt("tasbih_taps_$userId", 0)
            val currentSessionTaps = zikars.sumOf { it.currentCount }
            val persistedTargets = prefs.getInt("tasbih_targets_$userId", 0)
            val historyTargets = zikars.sumOf { it.completedPeriodKeys.size }
            AnalyticsTelemetry(
                focusSessionsTotal = focusSessionsTotal,
                focusMinutesTotal = focusMinutesTotal,
                focusSessions = focusHistory,
                tasbihLifetimeTaps = maxOf(persistedTaps, currentSessionTaps),
                tasbihTargetsCompleted = maxOf(persistedTargets, historyTargets),
                dailyTasbihTaps = readDailyTasbihTaps(userId)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AnalyticsTelemetry())

    private val _selectedTasbihZikarId = MutableStateFlow<String?>(null)
    val selectedTasbihZikarId: StateFlow<String?> = _selectedTasbihZikarId.asStateFlow()

    private val _pendingUtilitySubTab = MutableStateFlow<Int?>(null)
    val pendingUtilitySubTab: StateFlow<Int?> = _pendingUtilitySubTab.asStateFlow()

    fun setPendingUtilitySubTab(subTab: Int?) {
        _pendingUtilitySubTab.value = subTab
    }

    private val _pendingWidgetQuickAction = MutableStateFlow<String?>(null)
    val pendingWidgetQuickAction: StateFlow<String?> = _pendingWidgetQuickAction.asStateFlow()

    fun setPendingWidgetQuickAction(action: String?) {
        _pendingWidgetQuickAction.value = action
    }

    private val _pendingStockMarketTab = MutableStateFlow<Int?>(null)
    val pendingStockMarketTab: StateFlow<Int?> = _pendingStockMarketTab.asStateFlow()

    fun setPendingStockMarketTab(tab: Int?) {
        _pendingStockMarketTab.value = tab
    }

    private val _triggerAddWishlist = MutableStateFlow(false)
    val triggerAddWishlist: StateFlow<Boolean> = _triggerAddWishlist.asStateFlow()

    fun requestAddWishlist() {
        _triggerAddWishlist.value = true
    }

    fun consumeAddWishlist() {
        _triggerAddWishlist.value = false
    }

    private val _triggerAddGrocery = MutableStateFlow(false)
    val triggerAddGrocery: StateFlow<Boolean> = _triggerAddGrocery.asStateFlow()

    fun requestAddGrocery() {
        _triggerAddGrocery.value = true
    }

    fun consumeAddGrocery() {
        _triggerAddGrocery.value = false
    }

    private val _dashboardHiddenCards = MutableStateFlow<Set<String>>(loadDashboardHiddenCards())
    val dashboardHiddenCards: StateFlow<Set<String>> = _dashboardHiddenCards.asStateFlow()

    private fun loadDashboardHiddenCards(): Set<String> {
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        val uid = prefs.getString("saved_user_id", "guest") ?: "guest"
        return prefs.getStringSet("dashboard_hidden_cards_$uid", emptySet())?.toSet() ?: emptySet()
    }

    fun toggleDashboardCardVisibility(cardId: String) {
        val current = _dashboardHiddenCards.value.toMutableSet()
        if (current.contains(cardId)) current.remove(cardId) else current.add(cardId)
        _dashboardHiddenCards.value = current.toSet()
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        val uid = _sessionUser.value?.id ?: prefs.getString("saved_user_id", "guest") ?: "guest"
        prefs.edit().putStringSet("dashboard_hidden_cards_$uid", current.toSet()).apply()
    }

    fun resetDashboardCards() {
        _dashboardHiddenCards.value = emptySet()
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        val uid = _sessionUser.value?.id ?: prefs.getString("saved_user_id", "guest") ?: "guest"
        prefs.edit().remove("dashboard_hidden_cards_$uid").apply()
    }

    fun refreshTasbihZikarsForCurrentPeriod() {
        val ctx = getApplication<Application>().applicationContext
        val todayStr = TrackWiseUtils.getTodayString()
        val loaded = TasbihZikarStore.loadZikars(ctx, todayStr)
        _tasbihZikars.value = loaded
        val currentSel = _selectedTasbihZikarId.value ?: TasbihZikarStore.loadSelectedZikarId(ctx)
        if (currentSel != null && loaded.any { it.id == currentSel }) {
            _selectedTasbihZikarId.value = currentSel
        } else if (currentSel != null) {
            _selectedTasbihZikarId.value = null
        }
    }

    fun selectTasbihZikar(id: String?) {
        _selectedTasbihZikarId.value = id
        TasbihZikarStore.saveSelectedZikarId(getApplication<Application>().applicationContext, id)
    }

    fun addOrUpdateTasbihZikar(item: TasbihZikarItem) {
        val ctx = getApplication<Application>().applicationContext
        val todayStr = TrackWiseUtils.getTodayString()
        val normalized = TasbihZikarStore.normalizeForDate(item, todayStr)
        val current = _tasbihZikars.value.toMutableList()
        val idx = current.indexOfFirst { it.id == normalized.id }
        if (idx >= 0) {
            current[idx] = normalized
        } else {
            current.add(0, normalized)
        }
        _tasbihZikars.value = current
        TasbihZikarStore.saveZikars(ctx, current)
        com.example.receiver.NotificationSchedulerHelper.clearDedupKeysWithPrefix(ctx, "zikar-${normalized.id}-")
        com.example.receiver.NotificationSchedulerHelper.scheduleZikarReminder(ctx, normalized)
        selectTasbihZikar(normalized.id)
    }

    fun deleteTasbihZikar(id: String) {
        val ctx = getApplication<Application>().applicationContext
        val updated = _tasbihZikars.value.filterNot { it.id == id }
        _tasbihZikars.value = updated
        TasbihZikarStore.saveZikars(ctx, updated)
        com.example.receiver.NotificationSchedulerHelper.cancelZikarReminder(ctx, id)
        if (_selectedTasbihZikarId.value == id) {
            selectTasbihZikar(null)
        }
    }

    fun incrementTasbihZikar(id: String) {
        val ctx = getApplication<Application>().applicationContext
        val todayStr = TrackWiseUtils.getTodayString()
        var didIncrement = false
        var newlyReachedTarget = false
        val updated = _tasbihZikars.value.map { rawItem ->
            val item = TasbihZikarStore.normalizeForDate(rawItem, todayStr)
            if (item.id == id) {
                val safeTarget = item.targetCount.coerceAtLeast(1)
                val nextCount = (item.currentCount + 1).coerceAtMost(safeTarget)
                if (nextCount > item.currentCount) {
                    didIncrement = true
                }
                val periodKey = TasbihZikarStore.getCurrentPeriodKey(item, todayStr)
                val completedKeys = if (nextCount >= safeTarget && !item.completedPeriodKeys.contains(periodKey)) {
                    newlyReachedTarget = true
                    item.completedPeriodKeys + periodKey
                } else {
                    item.completedPeriodKeys
                }
                if (nextCount >= safeTarget) {
                    autoDismissZikarNotification(item.id)
                }
                item.copy(
                    currentCount = nextCount,
                    lastPeriodKey = periodKey,
                    completedPeriodKeys = completedKeys
                )
            } else {
                item
            }
        }
        _tasbihZikars.value = updated
        TasbihZikarStore.saveZikars(ctx, updated)
        val userId = _sessionUser.value?.id
        if (didIncrement && userId != null) {
            recordTasbihTap(userId, newlyReachedTarget)
            if (newlyReachedTarget) {
                recordDailyPillar(userId, "spiritual")
                recordTimeOfDayCompletion(userId, includeDawnDevotee = true)
            }
        }
    }

    fun decrementTasbihZikar(id: String) {
        val ctx = getApplication<Application>().applicationContext
        val todayStr = TrackWiseUtils.getTodayString()
        val updated = _tasbihZikars.value.map { rawItem ->
            val item = TasbihZikarStore.normalizeForDate(rawItem, todayStr)
            if (item.id == id && item.currentCount > 0) {
                val nextCount = item.currentCount - 1
                val periodKey = TasbihZikarStore.getCurrentPeriodKey(item, todayStr)
                val safeTarget = item.targetCount.coerceAtLeast(1)
                val completedKeys = if (nextCount < safeTarget) {
                    item.completedPeriodKeys.filterNot { it == periodKey }
                } else {
                    item.completedPeriodKeys
                }
                item.copy(
                    currentCount = nextCount,
                    lastPeriodKey = periodKey,
                    completedPeriodKeys = completedKeys
                )
            } else {
                item
            }
        }
        _tasbihZikars.value = updated
        TasbihZikarStore.saveZikars(ctx, updated)
    }

    fun resetTasbihZikar(id: String) {
        val ctx = getApplication<Application>().applicationContext
        val todayStr = TrackWiseUtils.getTodayString()
        val updated = _tasbihZikars.value.map { rawItem ->
            val item = TasbihZikarStore.normalizeForDate(rawItem, todayStr)
            if (item.id == id) {
                val periodKey = TasbihZikarStore.getCurrentPeriodKey(item, todayStr)
                item.copy(
                    currentCount = 0,
                    lastPeriodKey = periodKey,
                    completedPeriodKeys = item.completedPeriodKeys.filterNot { it == periodKey }
                )
            } else {
                item
            }
        }
        _tasbihZikars.value = updated
        TasbihZikarStore.saveZikars(ctx, updated)
    }

    private fun autoDismissZikarNotification(zikarId: String) {
        try {
            val context = getApplication<Application>().applicationContext
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                nm.activeNotifications.forEach { sbn ->
                    val notifZikarId = sbn.notification.extras.getString("zikar_id")
                    if (notifZikarId == zikarId) {
                        nm.cancel(sbn.id)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun addNotification(
        title: String,
        message: String,
        showSystem: Boolean = false,
        taskId: String? = null,
        tabletId: String? = null,
        canSnooze: Boolean = false
    ) {
        val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
        val timeStr = sdf.format(Date())
        val newNotification = AppNotification(
            id = "notif-${System.currentTimeMillis()}",
            title = title,
            message = message,
            timestamp = timeStr
        )
        _notifications.value = listOf(newNotification) + _notifications.value
        triggerNotificationVibration()
        if (showSystem) {
            showSystemNotification(title, message, taskId, tabletId, canSnooze)
        }
    }

    private fun showSystemNotification(
        title: String,
        message: String,
        taskId: String? = null,
        tabletId: String? = null,
        canSnooze: Boolean = false
    ) {
        try {
            val context = getApplication<Application>().applicationContext
            val targetTab = when {
                title.contains("Budget", ignoreCase = true) ||
                    title.contains("Finance", ignoreCase = true) ||
                    title.contains("Transaction", ignoreCase = true) ||
                    title.contains("Spent", ignoreCase = true) ||
                    title.contains("Savings", ignoreCase = true) ||
                    title.contains("Income", ignoreCase = true) -> "finance"
                title.contains("Task", ignoreCase = true) ||
                    title.contains("Habit", ignoreCase = true) -> "workspace"
                title.contains("Medication", ignoreCase = true) ||
                    title.contains("Tablet", ignoreCase = true) ||
                    title.contains("Health", ignoreCase = true) ||
                    title.contains("Weight", ignoreCase = true) ||
                    title.contains("Water", ignoreCase = true) ||
                    title.contains("Sleep", ignoreCase = true) -> "health"
                title.contains("Imported", ignoreCase = true) ||
                    title.contains("Exported", ignoreCase = true) ||
                    title.contains("Profile", ignoreCase = true) ||
                    title.contains("Session", ignoreCase = true) ||
                    title.contains("Backup", ignoreCase = true) -> "profile"
                title.contains("Help", ignoreCase = true) ||
                    title.contains("Guide", ignoreCase = true) -> "help"
                else -> "dashboard"
            }
            val targetSubTab = when {
                tabletId != null -> 4
                title.contains("Habit", ignoreCase = true) -> 1
                else -> 0
            }
            com.example.receiver.ReminderReceiver.showUserFriendlyNotification(
                context = context,
                title = title,
                message = message,
                targetTab = targetTab,
                targetSubTab = targetSubTab,
                passedNotificationId = System.currentTimeMillis().toInt(),
                channelCategory = com.example.receiver.ReminderReceiver.inferCategoryFromTitle(title),
                taskId = taskId,
                tabletId = tabletId,
                canSnooze = canSnooze
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun clearNotifications() {
        _notifications.value = emptyList()
    }

    private var widgetUpdateJob: kotlinx.coroutines.Job? = null

    fun updateAppWidget() {
        widgetUpdateJob?.cancel()
        widgetUpdateJob = viewModelScope.launch(Dispatchers.IO) {
            delay(500L)
            try {
                val context = getApplication<Application>().applicationContext
                com.example.widget.TrackWiseWidgetUpdater.refreshAllWidgets(context)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }


    // --- UI App Preferences ---
    private val _showEarlyToRiseSleepDialog = MutableStateFlow(false)
    val showEarlyToRiseSleepDialog: StateFlow<Boolean> = _showEarlyToRiseSleepDialog.asStateFlow()

    fun setShowEarlyToRiseSleepDialog(show: Boolean) {
        _showEarlyToRiseSleepDialog.value = show
    }

    private val _showSportExerciseDialog = MutableStateFlow(false)
    val showSportExerciseDialog: StateFlow<Boolean> = _showSportExerciseDialog.asStateFlow()

    private val _sportHabitCompletedName = MutableStateFlow("")
    val sportHabitCompletedName: StateFlow<String> = _sportHabitCompletedName.asStateFlow()

    fun setShowSportExerciseDialog(show: Boolean) {
        _showSportExerciseDialog.value = show
    }

    private val _pinnedFinanceLogIds = MutableStateFlow<List<String>>(emptyList())
    val pinnedFinanceLogIds: StateFlow<List<String>> = _pinnedFinanceLogIds.asStateFlow()

    fun togglePinFinanceLog(id: String) {
        _pinnedFinanceLogIds.value = if (_pinnedFinanceLogIds.value.contains(id)) {
            _pinnedFinanceLogIds.value - id
        } else {
            _pinnedFinanceLogIds.value + id
        }
    }

    private val _themeMode = MutableStateFlow("light") // "light", "dark", or "system"
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _amoledDarkEnabled = MutableStateFlow(false)
    val amoledDarkEnabled: StateFlow<Boolean> = _amoledDarkEnabled.asStateFlow()

    private val _dynamicColorEnabled = MutableStateFlow(false)
    val dynamicColorEnabled: StateFlow<Boolean> = _dynamicColorEnabled.asStateFlow()

    private val _taskSound = MutableStateFlow("Cute Sound")
    val taskSound: StateFlow<String> = _taskSound.asStateFlow()

    private val _taskSoundLabel = MutableStateFlow("")
    val taskSoundLabel: StateFlow<String> = _taskSoundLabel.asStateFlow()

    private val _alarmSound = MutableStateFlow("iPhone")
    val alarmSound: StateFlow<String> = _alarmSound.asStateFlow()

    private val _alarmSoundLabel = MutableStateFlow("")
    val alarmSoundLabel: StateFlow<String> = _alarmSoundLabel.asStateFlow()

    private val _medSound = MutableStateFlow("Notification")
    val medSound: StateFlow<String> = _medSound.asStateFlow()

    private val _medSoundLabel = MutableStateFlow("")
    val medSoundLabel: StateFlow<String> = _medSoundLabel.asStateFlow()

    private val _reminderSound = MutableStateFlow("Soft Notification")
    val reminderSound: StateFlow<String> = _reminderSound.asStateFlow()

    private val _reminderSoundLabel = MutableStateFlow("")
    val reminderSoundLabel: StateFlow<String> = _reminderSoundLabel.asStateFlow()

    private val _hapticPreset = MutableStateFlow("balanced") // "light", "balanced", "strong"
    val hapticPreset: StateFlow<String> = _hapticPreset.asStateFlow()

    private val _defaultTaskPriority = MutableStateFlow("medium") // "low", "medium", "high"
    val defaultTaskPriority: StateFlow<String> = _defaultTaskPriority.asStateFlow()

    private val _use24HourTime = MutableStateFlow(false)
    val use24HourTime: StateFlow<Boolean> = _use24HourTime.asStateFlow()

    private val _weekStartDay = MutableStateFlow("Monday") // "Monday", "Sunday", "Saturday"
    val weekStartDay: StateFlow<String> = _weekStartDay.asStateFlow()

    private val _vibrationEnabled = MutableStateFlow(true)
    val vibrationEnabled: StateFlow<Boolean> = _vibrationEnabled.asStateFlow()

    private val _vibrateOnTaskCompletion = MutableStateFlow(true)
    val vibrateOnTaskCompletion: StateFlow<Boolean> = _vibrateOnTaskCompletion.asStateFlow()

    private val _vibrateOnSwipe = MutableStateFlow(true)
    val vibrateOnSwipe: StateFlow<Boolean> = _vibrateOnSwipe.asStateFlow()

    private val _vibrateOnNotification = MutableStateFlow(true)
    val vibrateOnNotification: StateFlow<Boolean> = _vibrateOnNotification.asStateFlow()

    private val _quietHoursEnabled = MutableStateFlow(false)
    val quietHoursEnabled: StateFlow<Boolean> = _quietHoursEnabled.asStateFlow()

    private val _quietHoursStart = MutableStateFlow("22:00")
    val quietHoursStart: StateFlow<String> = _quietHoursStart.asStateFlow()

    private val _quietHoursEnd = MutableStateFlow("07:00")
    val quietHoursEnd: StateFlow<String> = _quietHoursEnd.asStateFlow()

    private val _quietHoursAllowMeds = MutableStateFlow(true)
    val quietHoursAllowMeds: StateFlow<Boolean> = _quietHoursAllowMeds.asStateFlow()

    private val _notificationSnoozeMinutes = MutableStateFlow(10)
    val notificationSnoozeMinutes: StateFlow<Int> = _notificationSnoozeMinutes.asStateFlow()

    private val _notificationHealth = MutableStateFlow(com.example.receiver.NotificationHealthStatus())
    val notificationHealth: StateFlow<com.example.receiver.NotificationHealthStatus> = _notificationHealth.asStateFlow()

    private val _hydrationReminderConfig = MutableStateFlow(com.example.receiver.HydrationReminderConfig())
    val hydrationReminderConfig: StateFlow<com.example.receiver.HydrationReminderConfig> = _hydrationReminderConfig.asStateFlow()

    private val _pendingImportPreview = MutableStateFlow<BackupImportPreview?>(null)
    val pendingImportPreview: StateFlow<BackupImportPreview?> = _pendingImportPreview.asStateFlow()

    private val _importSummaryResult = MutableStateFlow<BackupImportSummary?>(null)
    val importSummaryResult: StateFlow<BackupImportSummary?> = _importSummaryResult.asStateFlow()

    fun dismissImportPreview() {
        _pendingImportPreview.value = null
    }

    fun dismissImportSummary() {
        _importSummaryResult.value = null
    }

    private val _appThemeSelection = MutableStateFlow("Default Violet")
    val appThemeSelection: StateFlow<String> = _appThemeSelection.asStateFlow()

    private val _appBgType = MutableStateFlow("image") // "none", "color", "gradient", "image"
    val appBgType: StateFlow<String> = _appBgType.asStateFlow()

    private val _appBgColor = MutableStateFlow("Lavender & Amethyst")
    val appBgColor: StateFlow<String> = _appBgColor.asStateFlow()

    private val _appBgGradient = MutableStateFlow("Sunset Glow")
    val appBgGradient: StateFlow<String> = _appBgGradient.asStateFlow()

    private val _appBgImage = MutableStateFlow("https://images.unsplash.com/photo-1509042239860-f550ce710b93?w=800")
    val appBgImage: StateFlow<String> = _appBgImage.asStateFlow()

    private val _appBgCustomUri = MutableStateFlow("")
    val appBgCustomUri: StateFlow<String> = _appBgCustomUri.asStateFlow()

    private val _profileImageUri = MutableStateFlow<String?>(null)
    val profileImageUri: StateFlow<String?> = _profileImageUri.asStateFlow()

    private val _appFontSize = MutableStateFlow("Medium")
    val appFontSize: StateFlow<String> = _appFontSize.asStateFlow()

    private val _appFontStyle = MutableStateFlow("Default")
    val appFontStyle: StateFlow<String> = _appFontStyle.asStateFlow()

    private val _settingsPanelOpen = MutableStateFlow(false)
    val settingsPanelOpen: StateFlow<Boolean> = _settingsPanelOpen.asStateFlow()

    private val _selectedTaskFolder = MutableStateFlow<String?>(null)
    val selectedTaskFolder: StateFlow<String?> = _selectedTaskFolder.asStateFlow()

    private val _selectedTaskTag = MutableStateFlow<String?>(null)
    val selectedTaskTag: StateFlow<String?> = _selectedTaskTag.asStateFlow()

    private val _customFolders = MutableStateFlow<List<String>>(emptyList())
    val customFolders: StateFlow<List<String>> = _customFolders.asStateFlow()

    private val _customTags = MutableStateFlow<List<String>>(emptyList())
    val customTags: StateFlow<List<String>> = _customTags.asStateFlow()

    private val _deletedFolders = MutableStateFlow<List<String>>(emptyList())
    val deletedFolders: StateFlow<List<String>> = _deletedFolders.asStateFlow()

    private val _deletedTags = MutableStateFlow<List<String>>(emptyList())
    val deletedTags: StateFlow<List<String>> = _deletedTags.asStateFlow()

    data class BadHabitSpec(
        val id: String,
        val name: String,
        val avoidType: String = "Habit",
        val reminderTime: String = "",
        val tags: List<String> = emptyList(),
        val priority: String = "Medium",
        val isRecurring: Boolean = true,
        val eventDate: String = "",
        val costType: String = "Money",
        val costValue: String = "",
        val iconName: String = "Block",
        val avoidCount: Int = 0,
        val logs: List<String> = emptyList() // Timestamps of occurrences
    ) {
        val avoidedCount: Int get() = avoidCount
        val slippedCount: Int get() = logs.size
    }

    private val _badHabits = MutableStateFlow<List<BadHabitSpec>>(emptyList())
    val badHabits: StateFlow<List<BadHabitSpec>> = _badHabits
        .map { list ->
            list.sortedWith(compareBy<BadHabitSpec> { 
                it.reminderTime.ifBlank { "99:99" } 
            }.thenBy { it.name })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _habitBreakerViewState = MutableStateFlow("list") // "list", "gallery", "create"
    val habitBreakerViewState: StateFlow<String> = _habitBreakerViewState.asStateFlow()

    fun setHabitBreakerViewState(view: String) {
        _habitBreakerViewState.value = view
    }

    fun loadBadHabits() {
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        val jsonV2 = prefs.getString("bad_habits_json_v2", "") ?: ""
        if (jsonV2.isNotBlank()) {
            try {
                val array = org.json.JSONArray(jsonV2)
                val list = mutableListOf<BadHabitSpec>()
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val bhId = obj.getString("id")
                    val bhName = obj.getString("name")
                    val avoidType = obj.optString("avoidType", "Habit")
                    val reminderTime = obj.optString("reminderTime", "")
                    val tagsList = mutableListOf<String>()
                    if (obj.has("tags")) {
                        val tArr = obj.getJSONArray("tags")
                        for (j in 0 until tArr.length()) tagsList.add(tArr.getString(j))
                    }
                    val priority = obj.optString("priority", "Medium")
                    val isRecurring = obj.optBoolean("isRecurring", true)
                    val eventDate = obj.optString("eventDate", "")
                    val costType = obj.optString("costType", "Money")
                    val costValue = obj.optString("costValue", "")
                    val iconName = obj.optString("iconName", "Block")
                    val avoidCount = obj.optInt("avoidCount", 0)
                    val logsList = mutableListOf<String>()
                    if (obj.has("logs")) {
                        val lArr = obj.getJSONArray("logs")
                        for (j in 0 until lArr.length()) logsList.add(lArr.getString(j))
                    }
                    list.add(
                        BadHabitSpec(
                            id = bhId,
                            name = bhName,
                            avoidType = avoidType,
                            reminderTime = reminderTime,
                            tags = tagsList,
                            priority = priority,
                            isRecurring = isRecurring,
                            eventDate = eventDate,
                            costType = costType,
                            costValue = costValue,
                            iconName = iconName,
                            avoidCount = avoidCount,
                            logs = logsList
                        )
                    )
                }
                _badHabits.value = list
                return
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Fallback to legacy string or default list
        val listStr = prefs.getString("bad_habits_list", "") ?: ""
        if (listStr.isBlank()) {
            val defaultList = listOf(
                BadHabitSpec("lying", "Lying to others", avoidType = "Habit", tags = listOf("Social"), priority = "High"),
                BadHabitSpec("procrastination", "Procrastinating", avoidType = "Habit", tags = listOf("Productivity"), priority = "Medium"),
                BadHabitSpec("nail_biting", "Nail biting", avoidType = "Habit", tags = listOf("Health"), priority = "Low")
            )
            saveBadHabitsList(defaultList)
            _badHabits.value = defaultList
        } else {
            val list = listStr.split(",").mapNotNull { item ->
                val parts = item.split("|")
                if (parts.size >= 2) {
                    val id = parts[0]
                    val name = parts[1]
                    val logsStr = prefs.getString("bad_habit_logs_$id", "") ?: ""
                    val logs = if (logsStr.isNotBlank()) logsStr.split(";") else emptyList()
                    BadHabitSpec(id = id, name = name, logs = logs)
                } else null
            }
            _badHabits.value = list
            saveBadHabitsList(list)
        }
    }

    private fun saveBadHabitsList(list: List<BadHabitSpec>) {
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        val array = org.json.JSONArray()
        list.forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("name", item.name)
            obj.put("avoidType", item.avoidType)
            obj.put("reminderTime", item.reminderTime)
            val tagsArr = org.json.JSONArray()
            item.tags.forEach { t -> tagsArr.put(t) }
            obj.put("tags", tagsArr)
            obj.put("priority", item.priority)
            obj.put("isRecurring", item.isRecurring)
            obj.put("eventDate", item.eventDate)
            obj.put("costType", item.costType)
            obj.put("costValue", item.costValue)
            obj.put("iconName", item.iconName)
            obj.put("avoidCount", item.avoidCount)
            val logsArr = org.json.JSONArray()
            item.logs.forEach { l -> logsArr.put(l) }
            obj.put("logs", logsArr)
            array.put(obj)
        }
        prefs.edit().putString("bad_habits_json_v2", array.toString()).apply()
    }

    fun addBadHabit(
        name: String,
        avoidType: String = "Habit",
        reminderTime: String = "",
        tags: List<String> = emptyList(),
        priority: String = "Medium",
        isRecurring: Boolean = true,
        eventDate: String = "",
        costType: String = "Money",
        costValue: String = "",
        iconName: String = "Block"
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val id = "bad_habit_" + System.currentTimeMillis()
        val current = _badHabits.value.toMutableList()
        val newItem = BadHabitSpec(
            id = id,
            name = cleanName,
            avoidType = avoidType,
            reminderTime = reminderTime,
            tags = tags,
            priority = priority,
            isRecurring = isRecurring,
            eventDate = eventDate,
            costType = costType,
            costValue = costValue,
            iconName = iconName,
            logs = emptyList()
        )
        current.add(newItem)
        _badHabits.value = current
        saveBadHabitsList(current)
        addNotification("Item Added to Avoid List 🚫", "Now tracking '$cleanName'. Stay strong!")
    }

    fun updateBadHabit(
        id: String,
        name: String,
        avoidType: String = "Habit",
        reminderTime: String = "",
        tags: List<String> = emptyList(),
        priority: String = "Medium",
        isRecurring: Boolean = true,
        eventDate: String = "",
        costType: String = "Money",
        costValue: String = "",
        iconName: String = "Block"
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val current = _badHabits.value.map { item ->
            if (item.id == id) {
                item.copy(
                    name = cleanName,
                    avoidType = avoidType,
                    reminderTime = reminderTime,
                    tags = tags,
                    priority = priority,
                    isRecurring = isRecurring,
                    eventDate = eventDate,
                    costType = costType,
                    costValue = costValue,
                    iconName = iconName
                )
            } else item
        }
        _badHabits.value = current
        saveBadHabitsList(current)
        addNotification("Item Updated ✏️", "Updated '$cleanName' successfully.")
    }

    fun logBadHabitAvoidance(id: String) {
        var habitName = "Bad Habit"
        val current = _badHabits.value.map { item ->
            if (item.id == id) {
                habitName = item.name
                item.copy(avoidCount = item.avoidCount + 1)
            } else item
        }
        _badHabits.value = current
        saveBadHabitsList(current)
        addNotification("Successfully Avoided! ✨", "Maintained clean record for '$habitName'. Keep it up!")
    }

    fun logBadHabitOccurrence(id: String) {
        var habitName = "Bad Habit"
        val current = _badHabits.value.map { item ->
            if (item.id == id) {
                habitName = item.name
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                item.copy(logs = item.logs + timestamp)
            } else item
        }
        _badHabits.value = current
        saveBadHabitsList(current)
        addNotification("Slip-Up Logged ⚠️", "Logged occurrence for '$habitName'. Take a deep breath and regain focus.")
    }

    fun undoBadHabitAvoidance(id: String) {
        var habitName = "Bad Habit"
        val current = _badHabits.value.map { item ->
            if (item.id == id && item.avoidCount > 0) {
                habitName = item.name
                item.copy(avoidCount = item.avoidCount - 1)
            } else item
        }
        _badHabits.value = current
        saveBadHabitsList(current)
        addNotification("Undo Completed 🔄", "Reverted avoidance count for '$habitName'.")
    }

    fun undoBadHabitOccurrence(id: String) {
        var habitName = "Bad Habit"
        val current = _badHabits.value.map { item ->
            if (item.id == id && item.logs.isNotEmpty()) {
                habitName = item.name
                item.copy(logs = item.logs.dropLast(1))
            } else item
        }
        _badHabits.value = current
        saveBadHabitsList(current)
        addNotification("Undo Completed 🔄", "Removed last slip-up log for '$habitName'.")
    }

    fun removeBadHabit(id: String) {
        val current = _badHabits.value.filter { it.id != id }
        _badHabits.value = current
        saveBadHabitsList(current)
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        prefs.edit().remove("bad_habit_logs_$id").apply()
    }

    fun updateBadHabitIcon(id: String, newIconName: String) {
        val current = _badHabits.value.map { item ->
            if (item.id == id) {
                item.copy(iconName = newIconName)
            } else item
        }
        _badHabits.value = current
        saveBadHabitsList(current)
    }

    private fun getSharedPrefs(): android.content.SharedPreferences {
        return getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
    }

    private val _bottomBarTabIds = MutableStateFlow<List<String>>(loadBottomBarTabs())
    val bottomBarTabIds: StateFlow<List<String>> = _bottomBarTabIds.asStateFlow()

    private fun loadBottomBarTabs(): List<String> {
        val prefs = getSharedPrefs()
        val saved = prefs.getString("bottom_bar_tab_ids_v1", null)
        if (!saved.isNullOrBlank()) {
            val list = saved.split(",").map { it.trim() }.filter { it.isNotBlank() }
            if (list.isNotEmpty()) {
                val taken = list.take(4)
                if (taken.size in 2..4) return taken
            }
        }
        return listOf("dashboard", "tasks", "habits", "countdown")
    }

    fun setBottomBarTabs(tabs: List<String>) {
        val limited = tabs.take(4)
        if (limited.size in 2..4) {
            _bottomBarTabIds.value = limited
            getSharedPrefs().edit().putString("bottom_bar_tab_ids_v1", limited.joinToString(",")).apply()
        }
    }

    fun addTabToBottomBar(tabId: String) {
        val current = _bottomBarTabIds.value.toMutableList()
        if (!current.contains(tabId) && current.size < 4) {
            current.add(tabId)
            setBottomBarTabs(current)
        }
    }

    fun removeTabFromBottomBar(tabId: String) {
        val current = _bottomBarTabIds.value.toMutableList()
        if (current.contains(tabId) && current.size > 2) {
            current.remove(tabId)
            setBottomBarTabs(current)
        }
    }

    fun moveTabInBottomBar(fromIndex: Int, toIndex: Int) {
        val current = _bottomBarTabIds.value.toMutableList()
        if (fromIndex in current.indices && toIndex in current.indices && fromIndex != toIndex) {
            val item = current.removeAt(fromIndex)
            current.add(toIndex, item)
            setBottomBarTabs(current)
        }
    }

    fun toggleTabInBottomBar(tabId: String): Boolean {
        val current = _bottomBarTabIds.value.toMutableList()
        return if (current.contains(tabId)) {
            if (current.size > 2) {
                current.remove(tabId)
                setBottomBarTabs(current)
                true
            } else {
                false
            }
        } else {
            if (current.size < 4) {
                current.add(tabId)
                setBottomBarTabs(current)
                true
            } else {
                false
            }
        }
    }

    fun swapLastTabInBottomBar(newTabId: String) {
        val current = _bottomBarTabIds.value.toMutableList()
        if (current.contains(newTabId) || current.isEmpty()) return
        if (current.size < 4) {
            current.add(newTabId)
        } else {
            current[current.lastIndex] = newTabId
        }
        setBottomBarTabs(current)
    }

    fun resetBottomBarTabs() {
        setBottomBarTabs(listOf("dashboard", "tasks", "habits", "countdown"))
    }

    fun deleteFolderPermanently(folder: String) {
        val trimmed = folder.trim()
        if (!_deletedFolders.value.contains(trimmed)) {
            val newList = _deletedFolders.value + trimmed
            _deletedFolders.value = newList
            val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
            prefs.edit().putString("deleted_folders_list", newList.joinToString(",")).apply()
        }
        deleteCustomFolder(trimmed)
    }

    fun deleteTagPermanently(tag: String) {
        val cleanTag = tag.trim().removePrefix("#")
        if (!_deletedTags.value.contains(cleanTag)) {
            val newList = _deletedTags.value + cleanTag
            _deletedTags.value = newList
            val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
            prefs.edit().putString("deleted_tags_list", newList.joinToString(",")).apply()
        }
        deleteCustomTag(cleanTag)
    }

    fun addCustomFolder(folder: String) {
        val trimmed = folder.trim()
        if (trimmed.isNotEmpty() && !_customFolders.value.contains(trimmed)) {
            val newList = _customFolders.value + trimmed
            _customFolders.value = newList
            val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
            prefs.edit().putString("custom_folders_list", newList.joinToString(",")).apply()
        }
    }

    fun addCustomTag(tag: String) {
        val trimmed = tag.trim().removePrefix("#")
        if (trimmed.isNotEmpty() && !_customTags.value.contains(trimmed)) {
            val newList = _customTags.value + trimmed
            _customTags.value = newList
            val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
            prefs.edit().putString("custom_tags_list", newList.joinToString(",")).apply()
        }
    }

    fun deleteCustomFolder(folder: String) {
        val trimmed = folder.trim()
        val newList = _customFolders.value.filter { !it.equals(trimmed, ignoreCase = true) }
        _customFolders.value = newList
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        prefs.edit().putString("custom_folders_list", newList.joinToString(",")).apply()

        if (selectedTaskFolder.value.equals(trimmed, ignoreCase = true)) {
            _selectedTaskFolder.value = null
        }
        
        viewModelScope.launch(Dispatchers.IO) {
            allTasks.value.filter { it.project.equals(trimmed, ignoreCase = true) }.forEach { task ->
                updateTask(task.copy(project = "Inbox"))
            }
            allHabits.value.forEach { habit ->
                val sections = habit.section.split(",").map { it.trim() }.filter { !it.equals(trimmed, ignoreCase = true) }
                val newSec = if (sections.isEmpty()) "Inbox" else sections.joinToString(",")
                if (newSec != habit.section) {
                    updateHabit(habit.copy(section = newSec))
                }
            }
        }
    }

    fun deleteCustomTag(tag: String) {
        val cleanTag = tag.trim().removePrefix("#")
        val newList = _customTags.value.filter { !it.equals(cleanTag, ignoreCase = true) }
        _customTags.value = newList
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        prefs.edit().putString("custom_tags_list", newList.joinToString(",")).apply()

        if (selectedTaskTag.value.equals(cleanTag, ignoreCase = true)) {
            _selectedTaskTag.value = null
        }

        val tagWithHash = "#$cleanTag"
        viewModelScope.launch(Dispatchers.IO) {
            allTasks.value.forEach { task ->
                if (task.title.contains(tagWithHash, ignoreCase = true) ||
                    task.description.contains(tagWithHash, ignoreCase = true) ||
                    task.notes.contains(tagWithHash, ignoreCase = true)) {
                    val newTitle = task.title.replace(tagWithHash, "", ignoreCase = true).trim()
                    val newDesc = task.description.replace(tagWithHash, "", ignoreCase = true).trim()
                    val newNotes = task.notes.replace(tagWithHash, "", ignoreCase = true).trim()
                    updateTask(task.copy(title = if (newTitle.isEmpty()) "Task" else newTitle, description = newDesc, notes = newNotes))
                }
            }
            allHabits.value.forEach { habit ->
                if (habit.name.contains(tagWithHash, ignoreCase = true) ||
                    habit.notes.contains(tagWithHash, ignoreCase = true) ||
                    habit.category.contains(tagWithHash, ignoreCase = true)) {
                    val newName = habit.name.replace(tagWithHash, "", ignoreCase = true).trim()
                    val newNotes = habit.notes.replace(tagWithHash, "", ignoreCase = true).trim()
                    val newCat = habit.category.replace(tagWithHash, "", ignoreCase = true).trim()
                    updateHabit(habit.copy(name = if (newName.isEmpty()) "Habit" else newName, notes = newNotes, category = newCat))
                }
            }
        }
    }

    private val _calendarOverlay = MutableStateFlow("islamic") // "islamic", "none", "hindu"
    val calendarOverlay: StateFlow<String> = _calendarOverlay.asStateFlow()

    private val _autoBackupFrequency = MutableStateFlow("none") // "none", "hourly", "daily", "weekly"
    val autoBackupFrequency: StateFlow<String> = _autoBackupFrequency.asStateFlow()

    private val _lastAutoBackupTime = MutableStateFlow(0L)
    val lastAutoBackupTime: StateFlow<Long> = _lastAutoBackupTime.asStateFlow()

    // --- Google Drive & Android SAF Backup Integration ---
    val googleDriveBackupHelper by lazy { com.example.utils.GoogleDriveBackupHelper(getApplication()) }

    private val _googleDriveConnected = MutableStateFlow(false)
    val googleDriveConnected: StateFlow<Boolean> = _googleDriveConnected.asStateFlow()

    private val _googleDriveConnectedEmail = MutableStateFlow<String?>(null)
    val googleDriveConnectedEmail: StateFlow<String?> = _googleDriveConnectedEmail.asStateFlow()

    private val _googleDriveLastBackupStatus = MutableStateFlow("Not synced yet.")
    val googleDriveLastBackupStatus: StateFlow<String> = _googleDriveLastBackupStatus.asStateFlow()

    private val _googleDriveSyncing = MutableStateFlow(false)
    val googleDriveSyncing: StateFlow<Boolean> = _googleDriveSyncing.asStateFlow()

    private val _googleDriveCloudBackups = MutableStateFlow<List<com.example.utils.CloudBackupFile>>(emptyList())
    val googleDriveCloudBackups: StateFlow<List<com.example.utils.CloudBackupFile>> = _googleDriveCloudBackups.asStateFlow()

    private val _googleDriveClientId = MutableStateFlow("")
    val googleDriveClientId: StateFlow<String> = _googleDriveClientId.asStateFlow()

    private val _googleDriveHasClientId = MutableStateFlow(false)
    val googleDriveHasClientId: StateFlow<Boolean> = _googleDriveHasClientId.asStateFlow()

    private val _googleDriveSkipSmaller = MutableStateFlow(false)
    val googleDriveSkipSmaller: StateFlow<Boolean> = _googleDriveSkipSmaller.asStateFlow()

    private val _safLinkedFolderLabel = MutableStateFlow<String?>(null)
    val safLinkedFolderLabel: StateFlow<String?> = _safLinkedFolderLabel.asStateFlow()

    private val _safLastExportStatus = MutableStateFlow("No Google Drive / file export yet.")
    val safLastExportStatus: StateFlow<String> = _safLastExportStatus.asStateFlow()

    fun initGoogleDriveStatus() {
        _googleDriveConnected.value = googleDriveBackupHelper.isConnected()
        _googleDriveConnectedEmail.value = googleDriveBackupHelper.getConnectedAccountEmail()
        _googleDriveLastBackupStatus.value = googleDriveBackupHelper.getLastBackupStatus()
        _googleDriveClientId.value = googleDriveBackupHelper.getCustomClientId()
        _googleDriveHasClientId.value = googleDriveBackupHelper.hasValidClientId()
        _googleDriveSkipSmaller.value = googleDriveBackupHelper.isSkipSmallerBackupsEnabled()
        _safLinkedFolderLabel.value = googleDriveBackupHelper.getLinkedFolderLabel()
        _safLastExportStatus.value = googleDriveBackupHelper.getLastSafExportStatus()
        if (_googleDriveConnected.value) {
            refreshGoogleDriveCloudBackups()
        }
    }

    fun saveGoogleDriveClientId(clientId: String) {
        googleDriveBackupHelper.saveCustomClientId(clientId)
        _googleDriveClientId.value = googleDriveBackupHelper.getCustomClientId()
        _googleDriveHasClientId.value = googleDriveBackupHelper.hasValidClientId()
        _googleDriveLastBackupStatus.value = if (_googleDriveHasClientId.value) {
            "OAuth Client ID saved. Tap Connect via Browser to link your Google Drive."
        } else {
            "Cleared custom Client ID."
        }
    }

    fun setGoogleDriveSkipSmaller(enabled: Boolean) {
        googleDriveBackupHelper.setSkipSmallerBackupsEnabled(enabled)
        _googleDriveSkipSmaller.value = enabled
    }

    fun startGoogleDriveAuth(): Pair<Boolean, String> {
        val result = googleDriveBackupHelper.startExternalBrowserAuthFlow()
        _googleDriveLastBackupStatus.value = result.second
        return result
    }

    fun getGoogleDriveAuthUrl(): String {
        return googleDriveBackupHelper.generateAuthUrl() ?: ""
    }

    fun handleGoogleDriveAuthCode(code: String, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            _googleDriveSyncing.value = true
            val (success, msg) = googleDriveBackupHelper.exchangeCodeForTokens(code)
            val backups = if (success) googleDriveBackupHelper.listCloudBackups() else emptyList()
            viewModelScope.launch(Dispatchers.Main) {
                _googleDriveConnected.value = googleDriveBackupHelper.isConnected()
                _googleDriveConnectedEmail.value = googleDriveBackupHelper.getConnectedAccountEmail()
                _googleDriveLastBackupStatus.value = msg
                _googleDriveCloudBackups.value = backups
                _googleDriveSyncing.value = false
                onComplete(success)
            }
        }
    }

    fun disconnectGoogleDrive() {
        googleDriveBackupHelper.disconnect()
        _googleDriveConnected.value = false
        _googleDriveConnectedEmail.value = null
        _googleDriveCloudBackups.value = emptyList()
        _googleDriveLastBackupStatus.value = "Disconnected from Google Drive."
    }

    fun handleGoogleDriveRedirect(uri: android.net.Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _googleDriveSyncing.value = true
            val (success, msg) = googleDriveBackupHelper.handleRedirectUri(uri)
            val backups = if (success) googleDriveBackupHelper.listCloudBackups() else emptyList()
            viewModelScope.launch(Dispatchers.Main) {
                _googleDriveConnected.value = googleDriveBackupHelper.isConnected()
                _googleDriveConnectedEmail.value = googleDriveBackupHelper.getConnectedAccountEmail()
                _googleDriveLastBackupStatus.value = msg
                _googleDriveCloudBackups.value = backups
                _googleDriveSyncing.value = false
                if (success) {
                    _successMessage.value = msg
                } else {
                    _authError.value = msg
                }
            }
        }
    }

    fun refreshGoogleDriveCloudBackups() {
        if (!googleDriveBackupHelper.isConnected()) return
        viewModelScope.launch(Dispatchers.IO) {
            val list = googleDriveBackupHelper.listCloudBackups(limit = 10)
            _googleDriveCloudBackups.value = list
        }
    }

    fun restoreFromGoogleDriveBackup(file: com.example.utils.CloudBackupFile) {
        viewModelScope.launch(Dispatchers.IO) {
            _googleDriveSyncing.value = true
            _googleDriveLastBackupStatus.value = "Downloading ${file.name}..."
            val (success, contentOrErr) = googleDriveBackupHelper.downloadBackupContent(file.id)
            viewModelScope.launch(Dispatchers.Main) {
                _googleDriveSyncing.value = false
                if (success) {
                    _googleDriveLastBackupStatus.value = "Downloaded ${file.name}. Review & confirm restore."
                    prepareBackupImport(contentOrErr, sourceLabel = "Google Drive • ${file.name}")
                } else {
                    _googleDriveLastBackupStatus.value = contentOrErr
                    _authError.value = contentOrErr
                }
            }
        }
    }

    // --- Android Storage Access Framework (SAF) Google Drive / Files Save & Folder Link ---

    fun exportBackupToDocumentUri(uri: android.net.Uri) {
        val user = _sessionUser.value
        if (user == null) {
            _authError.value = "Please sign in before exporting a backup."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _isSyncing.value = true
            _syncMessage.value = "Saving backup..."
            val jsonStr = generateBackupJsonString(user)
            val (success, status) = googleDriveBackupHelper.writeBackupToDocumentUri(uri, jsonStr)
            viewModelScope.launch(Dispatchers.Main) {
                _isSyncing.value = false
                _safLastExportStatus.value = status
                if (success) {
                    _successMessage.value = status
                    addNotification("Backup Saved", status)
                } else {
                    _authError.value = status
                }
            }
        }
    }

    fun linkSafBackupFolder(treeUri: android.net.Uri) {
        val label = googleDriveBackupHelper.saveLinkedFolderUri(treeUri)
        _safLinkedFolderLabel.value = label
        _successMessage.value = "Linked backup folder: $label"
    }

    fun clearSafBackupFolder() {
        googleDriveBackupHelper.clearLinkedFolder()
        _safLinkedFolderLabel.value = null
    }

    fun quickExportToLinkedFolder() {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _isSyncing.value = true
            val jsonStr = generateBackupJsonString(user)
            val (success, status) = googleDriveBackupHelper.writeBackupToLinkedFolder(jsonStr)
            viewModelScope.launch(Dispatchers.Main) {
                _isSyncing.value = false
                _safLastExportStatus.value = status
                if (success) {
                    _successMessage.value = status
                    addNotification("Folder Backup Saved", status)
                } else {
                    _authError.value = status
                }
            }
        }
    }

    private val BACKUP_NOTIF_ID = 45982

    fun showBackupOngoingNotification() {
        try {
            val context = getApplication<Application>().applicationContext
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            val channelId = com.example.receiver.ReminderReceiver.ensureNotificationChannel(
                context,
                com.example.receiver.ReminderReceiver.CATEGORY_GENERAL
            )
            val iconId = context.resources.getIdentifier("ic_launcher", "mipmap", context.packageName)
            val smallIcon = if (iconId != 0) iconId else android.R.drawable.ic_dialog_info

            val builder = androidx.core.app.NotificationCompat.Builder(context, channelId)
                .setSmallIcon(smallIcon)
                .setContentTitle("Backing up...")
                .setContentText("Saving your TrackWise data securely...")
                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .setProgress(0, 0, true)
                .setAutoCancel(false)

            notificationManager.notify(BACKUP_NOTIF_ID, builder.build())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun dismissBackupOngoingAndShowCompleted(message: String) {
        try {
            val context = getApplication<Application>().applicationContext
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            notificationManager.cancel(BACKUP_NOTIF_ID)

            com.example.receiver.ReminderReceiver.showUserFriendlyNotification(
                context = context,
                title = "Backup Completed",
                message = message,
                targetTab = "profile",
                targetSubTab = 0,
                passedNotificationId = BACKUP_NOTIF_ID + 1,
                channelCategory = com.example.receiver.ReminderReceiver.CATEGORY_GENERAL,
                canSnooze = false,
                bypassQuietHours = true
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun performGoogleDriveBackupManual() {
        viewModelScope.launch(Dispatchers.IO) {
            _googleDriveSyncing.value = true
            viewModelScope.launch(Dispatchers.Main) {
                showBackupOngoingNotification()
            }
            val user = _sessionUser.value
            if (user != null) {
                val jsonStr = generateBackupJsonString(user)
                val (success, message) = googleDriveBackupHelper.performGoogleDriveBackup(
                    backupContent = jsonStr,
                    forceBackup = true
                )
                val backups = if (success) googleDriveBackupHelper.listCloudBackups() else _googleDriveCloudBackups.value
                viewModelScope.launch(Dispatchers.Main) {
                    _googleDriveLastBackupStatus.value = message
                    _googleDriveCloudBackups.value = backups
                    _googleDriveSyncing.value = false
                    dismissBackupOngoingAndShowCompleted(message)
                    if (success) _successMessage.value = message else _authError.value = message
                }
            } else {
                viewModelScope.launch(Dispatchers.Main) {
                    _googleDriveLastBackupStatus.value = "Failed: No user logged in."
                    _googleDriveSyncing.value = false
                    dismissBackupOngoingAndShowCompleted("Backup failed: No user logged in.")
                }
            }
        }
    }

    // --- Sync UI indicator state ---
    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow("Auto-saved offline data")
    val syncMessage: StateFlow<String> = _syncMessage.asStateFlow()

    // --- Habit Detail & Edit State ---
    private val _activeDetailHabit = MutableStateFlow<HabitEntity?>(null)
    val activeDetailHabit: StateFlow<HabitEntity?> = _activeDetailHabit.asStateFlow()

    private val _habitToEdit = MutableStateFlow<HabitEntity?>(null)
    val habitToEdit: StateFlow<HabitEntity?> = _habitToEdit.asStateFlow()

    fun setActiveDetailHabit(habit: HabitEntity?) {
        _activeDetailHabit.value = habit
    }

    fun setHabitToEdit(habit: HabitEntity?) {
        _habitToEdit.value = habit
        if (habit != null) {
            setWorkspaceSubTab(1) // Switch to Habit Sub-tab
            _showHabitCreationSheet.value = true // Open the Habit creation dialog as editing!
        }
    }

    // --- Dynamic Data Streams ---
    val allTasks: StateFlow<List<TaskEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getTasksFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHabits: StateFlow<List<HabitEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) {
                repository.getHabitsFlow(user.id).map { habits ->
                    habits.sortedWith(compareBy<HabitEntity> { 
                        val time = it.reminderTime ?: ""
                        if (time.isBlank()) "99:99" else time
                    }.thenBy { it.name })
                }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHabitsInSystem: StateFlow<List<HabitEntity>> = repository.getAllHabitsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBirthdays: StateFlow<List<BirthdayEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getBirthdaysFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allWishlist: StateFlow<List<WishItemEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getWishlistFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allStockTrades: StateFlow<List<com.example.data.StockTradeEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getStockTradesFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _trancheBaseCapitals = MutableStateFlow(loadTrancheBaseCapitals())
    val trancheBaseCapitals: StateFlow<Map<String, Double>> = _trancheBaseCapitals.asStateFlow()

    private fun loadTrancheBaseCapitals(): Map<String, Double> {
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        return DEFAULT_TRANCHE_IDS.associateWith { trancheId ->
            val raw = prefs.getString("stock_tranche_capital_$trancheId", null)?.toDoubleOrNull()
            if (raw != null && raw >= 1000.0) raw else DEFAULT_TRANCHE_CAPITAL
        }
    }

    fun updateTrancheBaseCapitals(newCapitals: Map<String, Double>) {
        val sanitized = DEFAULT_TRANCHE_IDS.associateWith { trancheId ->
            val candidate = newCapitals[trancheId] ?: _trancheBaseCapitals.value[trancheId] ?: DEFAULT_TRANCHE_CAPITAL
            candidate.coerceAtLeast(1000.0)
        }
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        val editor = prefs.edit()
        sanitized.forEach { (trancheId, amount) ->
            editor.putString("stock_tranche_capital_$trancheId", amount.toString())
        }
        editor.apply()
        _trancheBaseCapitals.value = sanitized
    }

    // --- Workspace Navigation & Grocery Check List State ---
    private val _workspaceSubTab = MutableStateFlow(0)
    val workspaceSubTab: StateFlow<Int> = _workspaceSubTab.asStateFlow()

    fun setWorkspaceSubTab(tabIndex: Int) {
        _workspaceSubTab.value = tabIndex
    }

    private val _triggerAddOccasion = MutableStateFlow<String?>(null)
    val triggerAddOccasion: StateFlow<String?> = _triggerAddOccasion.asStateFlow()

    fun triggerAddOccasion(category: String) {
        _triggerAddOccasion.value = category
    }

    fun clearTriggerAddOccasion() {
        _triggerAddOccasion.value = null
    }

    private val _healthSubTab = MutableStateFlow(0)
    val healthSubTab: StateFlow<Int> = _healthSubTab.asStateFlow()

    private val _showHealthOptionsOverlay = MutableStateFlow(false)
    val showHealthOptionsOverlay: StateFlow<Boolean> = _showHealthOptionsOverlay.asStateFlow()

    fun setShowHealthOptionsOverlay(show: Boolean) {
        _showHealthOptionsOverlay.value = show
    }

    fun setHealthSubTab(tabIndex: Int) {
        _healthSubTab.value = tabIndex
    }

    private val _socialSubTab = MutableStateFlow("friends")
    val socialSubTab: StateFlow<String> = _socialSubTab.asStateFlow()

    fun setSocialSubTab(tab: String) {
        _socialSubTab.value = tab
    }

    val allGroceryItems: StateFlow<List<GroceryItemEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getGroceryItemsFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val streakHistory: StateFlow<List<StreakHistoryEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getStreakHistoryFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weightEntries: StateFlow<List<WeightEntryEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getWeightEntriesFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vitalReadings: StateFlow<List<VitalReadingEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getVitalsFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val waterLogs: StateFlow<List<WaterLogEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getWaterLogsFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exerciseLogs: StateFlow<List<ExerciseLogEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getExerciseLogsFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val healthIssueLogs: StateFlow<List<HealthIssueLogEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getHealthIssueLogsFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tabletReminders: StateFlow<List<TabletReminderEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getTabletRemindersFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val periodCycles: StateFlow<List<PeriodCycleEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getPeriodCyclesFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFinanceLogs: StateFlow<List<FinanceLogEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getFinanceLogsFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allNetWorthItems: StateFlow<List<NetWorthItemEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getNetWorthItemsFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val friendConnections: StateFlow<List<FriendConnectionEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getFriendsFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAlarms: StateFlow<List<AlarmEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getAlarmsFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sleepLogs: StateFlow<List<SleepLogEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getSleepLogsFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userProfile: StateFlow<UserProfileEntity?> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getUserProfileFlow(user.id) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // --- Notebooks & Notes State ---
    val allNotebooks: StateFlow<List<NotebookEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getNotebooksFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allNotes: StateFlow<List<NoteEntity>> = _sessionUser
        .flatMapLatest { user ->
            if (user != null) repository.getAllNotesFlow(user.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedNotebook = MutableStateFlow<NotebookEntity?>(null)
    val selectedNotebook: StateFlow<NotebookEntity?> = _selectedNotebook.asStateFlow()

    fun selectNotebook(notebook: NotebookEntity?) {
        _selectedNotebook.value = notebook
    }

    val notesForSelectedNotebook: StateFlow<List<NoteEntity>> = combine(
        _sessionUser,
        _selectedNotebook
    ) { user, notebook ->
        Pair(user, notebook)
    }.flatMapLatest { (user, notebook) ->
        if (user != null && notebook != null) {
            repository.getNotesForNotebookFlow(notebook.id)
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeNoteToEdit = MutableStateFlow<NoteEntity?>(null)
    val activeNoteToEdit: StateFlow<NoteEntity?> = _activeNoteToEdit.asStateFlow()

    private val _notesViewMode = MutableStateFlow("grid") // "grid" or "list"
    val notesViewMode: StateFlow<String> = _notesViewMode.asStateFlow()

    fun setNotesViewMode(mode: String) {
        _notesViewMode.value = mode
    }

    fun openNoteToEdit(note: NoteEntity?) {
        _activeNoteToEdit.value = note
    }

    fun closeNoteEditor() {
        _activeNoteToEdit.value = null
    }

    private val _showCreateNotebookDialog = MutableStateFlow(false)
    val showCreateNotebookDialog: StateFlow<Boolean> = _showCreateNotebookDialog.asStateFlow()

    fun setShowCreateNotebookDialog(show: Boolean) {
        _showCreateNotebookDialog.value = show
    }

    private val _showNoteTemplatePicker = MutableStateFlow(false)
    val showNoteTemplatePicker: StateFlow<Boolean> = _showNoteTemplatePicker.asStateFlow()

    fun setShowNoteTemplatePicker(show: Boolean) {
        _showNoteTemplatePicker.value = show
    }

    private val _isNotesSpeedDialOpen = MutableStateFlow(false)
    val isNotesSpeedDialOpen: StateFlow<Boolean> = _isNotesSpeedDialOpen.asStateFlow()

    fun setNotesSpeedDialOpen(open: Boolean) {
        _isNotesSpeedDialOpen.value = open
    }

    fun toggleNotesSpeedDial() {
        _isNotesSpeedDialOpen.value = !_isNotesSpeedDialOpen.value
    }

    private val _isNotebookSearchActive = MutableStateFlow(false)
    val isNotebookSearchActive: StateFlow<Boolean> = _isNotebookSearchActive.asStateFlow()

    fun setNotebookSearchActive(active: Boolean) {
        _isNotebookSearchActive.value = active
    }

    fun toggleNotebookSearchActive() {
        _isNotebookSearchActive.value = !_isNotebookSearchActive.value
    }

    private val _isNoteSearchActive = MutableStateFlow(false)
    val isNoteSearchActive: StateFlow<Boolean> = _isNoteSearchActive.asStateFlow()

    fun setNoteSearchActive(active: Boolean) {
        _isNoteSearchActive.value = active
    }

    fun toggleNoteSearchActive() {
        _isNoteSearchActive.value = !_isNoteSearchActive.value
    }

    fun quickCreateNote(
        notebookId: String? = null,
        initialTitle: String = "",
        initialContent: String = "",
        cardColor: String = "#FFF59D"
    ) {
        val user = _sessionUser.value ?: return
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val targetNotebookId = notebookId
            ?: _selectedNotebook.value?.id
            ?: allNotebooks.value.firstOrNull()?.id

        if (targetNotebookId != null) {
            openNoteToEdit(
                NoteEntity(
                    id = UUID.randomUUID().toString(),
                    notebookId = targetNotebookId,
                    userId = user.id,
                    title = initialTitle,
                    content = initialContent,
                    cardColor = cardColor,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            // Auto-create a default notebook if user has none yet
            val defaultNb = NotebookEntity(
                id = "nb-default-${System.currentTimeMillis()}",
                userId = user.id,
                title = "My Notebook",
                coverPreset = "preset_1",
                coverColor = "#FF9800",
                createdAt = now,
                updatedAt = now
            )
            viewModelScope.launch(Dispatchers.IO) {
                repository.insertNotebook(defaultNb)
                openNoteToEdit(
                    NoteEntity(
                        id = UUID.randomUUID().toString(),
                        notebookId = defaultNb.id,
                        userId = user.id,
                        title = initialTitle,
                        content = initialContent,
                        cardColor = cardColor,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        }
    }

    fun createAndOpenNewNote() {
        quickCreateNote()
    }

    fun onMainFabClickInNotes() {
        toggleNotesSpeedDial()
    }

    fun createNotebook(title: String, coverPreset: String = "preset_1", coverColor: String = "#FF9800", customCoverUri: String? = null) {
        val user = _sessionUser.value ?: return
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val notebook = NotebookEntity(
            id = UUID.randomUUID().toString(),
            userId = user.id,
            title = if (title.isBlank()) "Untitled" else title,
            coverPreset = coverPreset,
            coverColor = coverColor,
            customCoverUri = customCoverUri,
            createdAt = now,
            updatedAt = now
        )
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertNotebook(notebook)
            selectNotebook(notebook)
            triggerFakeSync()
        }
    }

    fun updateNotebook(notebook: NotebookEntity) {
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertNotebook(notebook.copy(updatedAt = now))
            if (_selectedNotebook.value?.id == notebook.id) {
                _selectedNotebook.value = notebook
            }
            triggerFakeSync()
        }
    }

    fun deleteNotebook(notebookId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteNotebook(notebookId)
            if (_selectedNotebook.value?.id == notebookId) {
                _selectedNotebook.value = null
            }
            triggerFakeSync()
        }
    }

    fun createNote(notebookId: String, title: String, content: String, cardColor: String = "#FFF59D") {
        val user = _sessionUser.value ?: return
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val note = NoteEntity(
            id = UUID.randomUUID().toString(),
            notebookId = notebookId,
            userId = user.id,
            title = if (title.isBlank()) "Untitled" else title,
            content = content,
            cardColor = cardColor,
            createdAt = now,
            updatedAt = now
        )
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertNote(note)
            recordDailyPillar(user.id, "notes")
            if (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) >= 22) {
                recordLateNightNote(user.id)
            }
            triggerFakeSync()
        }
    }

    fun updateNote(note: NoteEntity) {
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val saved = note.copy(updatedAt = now)
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertNote(saved)
            val ctx = getApplication<Application>().applicationContext
            com.example.receiver.NotificationSchedulerHelper.clearDedupKeysWithPrefix(ctx, "note-${saved.id}-")
            com.example.receiver.NotificationSchedulerHelper.scheduleNoteReminder(ctx, saved)
            recordDailyPillar(note.userId, "notes")
            if (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) >= 22) {
                recordLateNightNote(note.userId)
            }
            triggerFakeSync()
        }
    }

    fun saveNoteSilently(note: NoteEntity) {
        if (note.title.isBlank() && note.content.isBlank() && note.reminderDate == null) return
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val saved = note.copy(updatedAt = now)
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertNote(saved)
            val ctx = getApplication<Application>().applicationContext
            com.example.receiver.NotificationSchedulerHelper.scheduleNoteReminder(ctx, saved)
            recordDailyPillar(note.userId, "notes")
            if (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) >= 22) {
                recordLateNightNote(note.userId)
            }
        }
    }

    fun moveNoteToNotebook(note: NoteEntity, targetNotebookId: String) {
        if (note.notebookId == targetNotebookId) return
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val moved = note.copy(notebookId = targetNotebookId, updatedAt = now)
        val targetName = allNotebooks.value.firstOrNull { it.id == targetNotebookId }?.title ?: "notebook"
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertNote(moved)
            if (_activeNoteToEdit.value?.id == moved.id) {
                _activeNoteToEdit.value = moved
            }
            _successMessage.value = "Moved note to \"$targetName\""
            triggerFakeSync()
        }
    }

    fun duplicateNote(note: NoteEntity, targetNotebookId: String = note.notebookId) {
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val baseTitle = note.title.ifBlank { "Untitled" }
        val copyTitle = if (baseTitle.endsWith("(Copy)")) baseTitle else "$baseTitle (Copy)"
        val duplicated = note.copy(
            id = UUID.randomUUID().toString(),
            notebookId = targetNotebookId,
            title = copyTitle,
            isPinned = false,
            reminderDate = null,
            reminderTime = null,
            createdAt = now,
            updatedAt = now
        )
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertNote(duplicated)
            recordDailyPillar(note.userId, "notes")
            _successMessage.value = "Duplicated \"$baseTitle\""
            triggerFakeSync()
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            com.example.receiver.NotificationSchedulerHelper.cancelNoteReminder(
                getApplication<Application>().applicationContext,
                noteId
            )
            repository.deleteNote(noteId)
            if (_activeNoteToEdit.value?.id == noteId) {
                _activeNoteToEdit.value = null
            }
            triggerFakeSync()
        }
    }

    fun ensureDefaultNotebookSeeded() {
        val user = _sessionUser.value ?: return
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_notebook_seed_${user.id}", Context.MODE_PRIVATE)
        if (prefs.getBoolean("seeded", false)) return
        if (allNotebooks.value.isEmpty()) {
            prefs.edit().putBoolean("seeded", true).apply()
            viewModelScope.launch(Dispatchers.IO) {
                val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
                val nb1 = NotebookEntity(
                    id = "nb-default-1",
                    userId = user.id,
                    title = "My Notebook",
                    coverPreset = "preset_1",
                    coverColor = "#FF9800",
                    createdAt = now,
                    updatedAt = now
                )
                val nb2 = NotebookEntity(
                    id = "nb-default-2",
                    userId = user.id,
                    title = "Notes",
                    coverPreset = "preset_2",
                    coverColor = "#E91E63",
                    createdAt = now,
                    updatedAt = now
                )
                repository.insertNotebook(nb1)
                repository.insertNotebook(nb2)

                // Add initial sample notes into "My Notebook" matching Screenshot 4
                val note1 = NoteEntity(
                    id = "note-default-1",
                    notebookId = nb1.id,
                    userId = user.id,
                    title = "Uujnbbb",
                    content = "This is your first rich text note! Tap to edit and add more content.",
                    cardColor = "#FFF59D", // yellow
                    createdAt = now,
                    updatedAt = now
                )
                val note2 = NoteEntity(
                    id = "note-default-2",
                    notebookId = nb1.id,
                    userId = user.id,
                    title = "Yjjjjj",
                    content = "Quick thoughts and ideas saved in your notebook.",
                    cardColor = "#FFCC80", // orange
                    createdAt = now,
                    updatedAt = now
                )
                repository.insertNote(note1)
                repository.insertNote(note2)
            }
        }
    }

    // --- Computed Score Stats ---
    private val corePointsFlow: Flow<Int> = combine(
        allTasks,
        allHabits,
        allWishlist,
        allGroceryItems,
        allBirthdays
    ) { tasks, habits, wishlist, groceries, birthdays ->
        val todayStr = TrackWiseUtils.getTodayString()
        if (todayStr < TrackWiseUtils.APP_LAUNCH_DATE) return@combine 0
        
        // 1. Dynamic Task Points (High: 50 pts, Medium: 30 pts, Low: 15 pts + early/late proportional bonus)
        val completedTasks = tasks.filter { TrackWiseUtils.shouldShowTaskOnDate(it, todayStr) && it.completed }
        val uncompletedTasks = tasks.filter { TrackWiseUtils.shouldShowTaskOnDate(it, todayStr) && !it.completed }
        
        val taskPointsCompleted = completedTasks.sumOf { 
            val base = when (it.priority.lowercase()) {
                "high" -> 50
                "medium" -> 30
                else -> 15
            }
            val daysDiff = try {
                val dDate = TrackWiseUtils.parseDate(it.deadline)
                val tDate = TrackWiseUtils.parseDate(todayStr)
                val diffMs = dDate.time - tDate.time
                (diffMs / (1000 * 60 * 60 * 24)).toInt()
            } catch (e: Exception) {
                0
            }
            if (daysDiff >= 0) {
                // Completed on time or early! Reward them based on how soon they did it
                val earlyBonus = (daysDiff * 5).coerceAtMost(30)
                base + 10 + earlyBonus
            } else {
                // Completed late. Give very less XP
                2
            }
        }
        // Left uncompleted tasks: 2 XP per active task for planning/committing
        val taskPointsUncompleted = uncompletedTasks.size * 2
        val taskPoints = taskPointsCompleted + taskPointsUncompleted
        
        // 2. Dynamic Habit Points: 10 pts per completion count, plus streak/early proportional bonuses
        val completedHabitsXP = habits.sumOf { habit ->
            val days = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
            val completionsToday = days.count { it == todayStr }
            if (completionsToday > 0) {
                val base = if (habit.isMultipleTimesPerDay) {
                    val compBase = completionsToday * 10
                    val compBonus = if (completionsToday >= habit.multipleTimesTarget) 15 else 0
                    compBase + compBonus
                } else {
                    20
                }
                // Consistency/Schedule streak bonus: reward them more if they kept the consistency schedule up soon
                val streakBonus = (habit.streak * 2).coerceAtMost(20)
                // Early-Bird/Scheduling Reward: completed early in the day (before noon)
                val calendar = Calendar.getInstance()
                val hour = calendar.get(Calendar.HOUR_OF_DAY)
                val earlyBirdBonus = if (hour < 12) 10 else 0
                
                base + streakBonus + earlyBirdBonus
            } else {
                0
            }
        }
        // Completed past habits (completed late via Missed folder) get very less XP (1 XP each)
        val completedPastHabitsXP = habits.sumOf { habit ->
            val days = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
            val pastCompletions = days.count { it != todayStr }
            pastCompletions * 1
        }
        // Left uncompleted habits: 1 XP per uncompleted habit for encouragement
        val uncompletedHabitsCount = habits.count { habit ->
            val days = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
            !days.contains(todayStr)
        }
        val habitPoints = completedHabitsXP + completedPastHabitsXP + (uncompletedHabitsCount * 1)

        // 3. Dynamic Wishlist Points: 100 points + soon purchase proportional rewards
        val completedWishXP = wishlist.filter { it.purchased }.sumOf { item ->
            val base = 100
            if (!item.reminderDate.isNullOrBlank()) {
                val daysDiff = try {
                    val rDate = TrackWiseUtils.parseDate(item.reminderDate)
                    val tDate = TrackWiseUtils.parseDate(todayStr)
                    val diffMs = rDate.time - tDate.time
                    (diffMs / (1000 * 60 * 60 * 24)).toInt()
                } catch (e: Exception) {
                    0
                }
                if (daysDiff >= 0) {
                    // Purchased on/before the reminder!
                    val soonBonus = (daysDiff * 3).coerceAtMost(40)
                    base + 20 + soonBonus
                } else {
                    // Purchased late relative to reminder. Give very less XP
                    5
                }
            } else {
                base
            }
        }
        // Left uncompleted wishlist items (still saving/hoping): 2 XP each
        val uncompletedWishCount = wishlist.count { !it.purchased }
        val wishPoints = completedWishXP + (uncompletedWishCount * 2)

        // 4. Dynamic Grocery Points: 10 points for each completed grocery item, 1 XP for uncompleted
        val completedGroceriesCount = groceries.count { it.completed }
        val uncompletedGroceriesCount = groceries.count { !it.completed }
        val groceryPoints = (completedGroceriesCount * 10) + (uncompletedGroceriesCount * 1)

        // 5. Dynamic Birthday Points: 150 points if celebrating a birthday today, 2 XP for anticipation
        val todayMMDD = todayStr.substring(5) // from YYYY-MM-DD to MM-DD
        val celebratedBirthdays = birthdays.count { it.date.endsWith(todayMMDD) }
        val upcomingBirthdays = birthdays.count { !it.date.endsWith(todayMMDD) }
        val birthdayPoints = (celebratedBirthdays * 150) + (upcomingBirthdays * 2)

        taskPoints + habitPoints + wishPoints + groceryPoints + birthdayPoints
    }

    private val healthPointsFlow: Flow<Int> = combine(
        combine(waterLogs, weightEntries, vitalReadings, exerciseLogs) { water, weight, vitals, exercise ->
            val todayStr = TrackWiseUtils.getTodayString()
            val todayWater = water.find { it.date == todayStr }
            
            // Water/Hydration: 3 XP per glass logged + 15 XP goal complete bonus (>=8 glasses). Left uncompleted: 1-2 XP baseline dynamic
            val glasses = todayWater?.glasses ?: 0
            val waterXP = if (glasses >= 8) {
                (glasses * 3) + 15
            } else if (glasses > 0) {
                (glasses * 3) + 2
            } else {
                1 // 1 XP dynamic baseline for uncompleted/0 glasses water
            }
            
            // Weight log: 5 XP completed. Left uncompleted: 1 XP baseline
            val weightXP = if (weight.any { it.date == todayStr }) 5 else 1
            
            // Vitals: 5 XP per logged. Left uncompleted: 1 XP baseline
            val todayVitals = vitals.filter { it.date == todayStr }
            val vitalsXP = if (todayVitals.isNotEmpty()) (todayVitals.size * 5) else 1
            
            // Exercise: 8 XP per logged. Left uncompleted: 1 XP baseline
            val todayExercise = exercise.filter { it.date == todayStr }
            val exerciseXP = if (todayExercise.isNotEmpty()) (todayExercise.size * 8) else 1
            
            waterXP + weightXP + vitalsXP + exerciseXP
        },
        combine(healthIssueLogs, tabletReminders, periodCycles) { symptoms, tablets, period ->
            val todayStr = TrackWiseUtils.getTodayString()
            
            // Symptoms/Logs: 4 XP completed. Left uncompleted: 1 XP baseline
            val todaySymptoms = symptoms.filter { it.date == todayStr }
            val symptomsXP = if (todaySymptoms.isNotEmpty()) (todaySymptoms.size * 4) else 1
            
            // Tablet reminders: 4 XP completed per tablet taken. Left uncompleted: 1 XP baseline per scheduled tablet not taken
            var completedTabletsToday = 0
            var completedTabletsPast = 0
            var uncompletedTablets = 0
            tablets.forEach { tablet ->
                val dates = TrackWiseUtils.deserializeStringList(tablet.completedDatesJson)
                if (dates.contains(todayStr)) {
                    completedTabletsToday++
                } else {
                    uncompletedTablets++
                }
                val pastCount = dates.count { it != todayStr }
                completedTabletsPast += pastCount
            }
            val tabletXP = (completedTabletsToday * 4) + (completedTabletsPast * 1) + (uncompletedTablets * 1)
            
            // Period: 5 XP completed (if cycle start date is today). Left uncompleted: 1 XP baseline
            val isPeriodToday = period.any { it.startDate == todayStr }
            val periodXP = if (isPeriodToday) 5 else 1
            
            symptomsXP + tabletXP + periodXP
        }
    ) { p1, p2 -> p1 + p2 }

    val todayScore: StateFlow<Int> = combine(
        corePointsFlow,
        allFinanceLogs,
        sleepLogs,
        healthPointsFlow
    ) { corePoints, finance, sleep, healthPoints ->
        val todayStr = TrackWiseUtils.getTodayString()
        if (todayStr < TrackWiseUtils.APP_LAUNCH_DATE) return@combine 0

        // 6. Dynamic Sleep Logging Points: 40 points if sleep is logged for today. Left uncompleted: 3 XP baseline
        val todaySleep = sleep.filter { it.date == todayStr }
        val sleepPoints = if (todaySleep.isNotEmpty()) (todaySleep.size * 40) else 3

        // 7. Dynamic Finance Logging Points: 25 points for each transaction logged today. Left uncompleted: 2 XP baseline
        val todayFinance = finance.filter { it.date == todayStr }
        val financePoints = if (todayFinance.isNotEmpty()) (todayFinance.size * 25) else 2
        
        val total = corePoints + sleepPoints + financePoints + healthPoints
        
        // Auto-save this updated score to Streak History in database background
        _sessionUser.value?.let { user ->
            viewModelScope.launch(Dispatchers.IO) {
                repository.updateStreakHistory(user.id, todayStr, total)
            }
        }
        
        total
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // --- Authentication Actions ---
    fun login(email: String, passwordRaw: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _authError.value = null
            try {
                val user = repository.login(email, passwordRaw)
                _sessionUser.value = user
                _themeMode.value = "light" // Default theme
                
                // Persist session
                val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
                prefs.edit().putString("saved_user_id", user.id).putLong("last_active_timestamp", System.currentTimeMillis()).apply()
            } catch (e: Exception) {
                _authError.value = e.message ?: "Authentication failed."
            }
        }
    }

    fun signUp(email: String, passwordRaw: String, fullName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _authError.value = null
            try {
                val user = repository.signUp(email, passwordRaw, fullName)
                _sessionUser.value = user
                
                // Persist session
                val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
                prefs.edit().putString("saved_user_id", user.id).putLong("last_active_timestamp", System.currentTimeMillis()).apply()
                
                addNotification("Account Created", "Welcome to TrackWise, ${user.fullName}!")
            } catch (e: Exception) {
                _authError.value = e.message ?: "Account creation failed."
            }
        }
    }

    val allUsers: StateFlow<List<com.example.data.UserEntity>> = repository.getAllUsersFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun switchAccount(userId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val user = repository.findUserById(userId)
            if (user != null) {
                _sessionUser.value = user
                val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
                prefs.edit().putString("saved_user_id", user.id).putLong("last_active_timestamp", System.currentTimeMillis()).apply()
                addNotification("Account Switched", "Switched to account: ${user.fullName}")
            }
        }
    }

    fun logout() {
        val user = _sessionUser.value
        _sessionUser.value = null
        _settingsPanelOpen.value = false
        
        // Clear persisted session
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        prefs.edit().remove("saved_user_id").apply()
        
        if (user != null) {
            addNotification("User Logged Out", "Logged out from account ${user.fullName}.")
        }
    }

    fun resetPassword(email: String, newPasswordRaw: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _authError.value = null
            _successMessage.value = null
            try {
                val user = repository.findUserByEmail(email)
                if (user == null) {
                    _authError.value = "Email address not found."
                } else {
                    val hashed = SecurityUtils.hashPassword(newPasswordRaw)
                    val updated = user.copy(passwordHash = hashed)
                    repository.updateUserProfile(updated)
                    _successMessage.value = "Password reset successfully! Please log in."
                    addNotification("Security Alert", "Password was reset for $email.", showSystem = true)
                }
            } catch (e: Exception) {
                _authError.value = e.message ?: "Failed to reset password."
            }
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun dismissSuccessMessage() {
        _successMessage.value = null
    }

    fun showSuccessMessage(message: String) {
        _successMessage.value = message
    }

    fun setAppFontSize(size: String) {
        _appFontSize.value = size
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        prefs.edit().putString("app_font_size", size).apply()
        com.example.widget.TrackWiseWidgetUpdater.refreshAllWidgets(getApplication())
    }

    fun setAppFontStyle(style: String) {
        _appFontStyle.value = style
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        prefs.edit().putString("app_font_style", style).apply()
    }

    fun changePassword(currentPasswordRaw: String, newPasswordRaw: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val user = _sessionUser.value
        if (user == null) {
            onError("No user logged in.")
            return
        }
        viewModelScope.launch(Dispatchers.Main) {
            try {
                val isSuccess = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    val hashedCurrent = SecurityUtils.hashPassword(currentPasswordRaw)
                    if (user.passwordHash != hashedCurrent) {
                        false
                    } else {
                        val newHashed = SecurityUtils.hashPassword(newPasswordRaw)
                        val updated = user.copy(passwordHash = newHashed)
                        repository.updateUserProfile(updated)
                        _sessionUser.value = updated
                        true
                    }
                }
                if (isSuccess) {
                    _successMessage.value = "Password changed successfully!"
                    addNotification("Security Update", "Your password has been changed successfully.", showSystem = true)
                    onSuccess()
                } else {
                    onError("Current password is incorrect.")
                }
            } catch (e: Exception) {
                onError(e.message ?: "Failed to change password.")
            }
        }
    }

    // --- Preferences Actions ---
    fun setThemeMode(mode: String) {
        _themeMode.value = mode
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        prefs.edit().putString("saved_theme_mode", mode).apply()
        updateAppWidget()
    }

    fun setProfileImageUri(uri: String?) {
        _profileImageUri.value = uri
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        prefs.edit().putString("profile_image_uri", uri).apply()
    }

    fun setCalendarOverlay(overlay: String) {
        _calendarOverlay.value = overlay
    }

    fun setSettingsPanelOpen(isOpen: Boolean) {
        _settingsPanelOpen.value = isOpen
    }

    fun setSelectedTaskFolder(folder: String?) {
        _selectedTaskFolder.value = folder
        _selectedTaskTag.value = null
    }

    fun setSelectedTaskTag(tag: String?) {
        _selectedTaskTag.value = tag
        _selectedTaskFolder.value = null
    }

    // --- User Profile Edit ---
    fun saveProfile(
        fullName: String,
        dob: String?,
        gender: String?,
        heightCm: Double?,
        weightKg: Double?,
        phone: String?,
        addressLine1: String?,
        addressLine2: String?,
        city: String?,
        state: String?,
        zipCode: String?,
        bloodType: String?,
        waterGoal: Int,
        conditions: String
    ) {
        val currentUser = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val updatedUser = currentUser.copy(
                fullName = fullName,
                dob = dob,
                gender = gender,
                heightCm = heightCm,
                weightKg = weightKg,
                phone = phone,
                addressLine1 = addressLine1,
                addressLine2 = addressLine2,
                city = city,
                state = state,
                zipCode = zipCode,
                bloodType = bloodType,
                waterGoalGlasses = waterGoal,
                enabledConditions = conditions
            )
            repository.updateUserProfile(updatedUser)
            _sessionUser.value = updatedUser
            _successMessage.value = "Profile saved successfully."
            triggerFakeSync()
        }
    }

    fun completeOnboarding(
        firstName: String,
        lastName: String,
        phone: String,
        gender: String,
        religion: String,
        dob: String
    ) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val fullNameStr = "$firstName $lastName".trim()
            val updatedUser = user.copy(
                fullName = fullNameStr,
                dob = dob,
                gender = gender,
                phone = phone,
                religion = religion
            )
            repository.updateUserProfile(updatedUser)
            _sessionUser.value = updatedUser

            // Detailed form update (UserProfileEntity)
            val existingProfile = repository.getUserProfile(user.id) ?: UserProfileEntity(userId = user.id)
            val updatedProfile = existingProfile.copy(
                firstName = firstName,
                lastName = lastName,
                dob = dob,
                gender = gender,
                mobileNumber = phone,
                emailAddress = user.email,
                religion = religion
            )
            repository.insertUserProfile(updatedProfile)

            _successMessage.value = "Onboarding completed successfully!"
            triggerFakeSync()
        }
    }

    // --- Tasks Actions ---
    // Task edit sheet integration
    private val _taskToEdit = MutableStateFlow<TaskEntity?>(null)
    val taskToEdit: StateFlow<TaskEntity?> = _taskToEdit.asStateFlow()

    private val _showCustomTaskSheet = MutableStateFlow(false)
    val showCustomTaskSheet: StateFlow<Boolean> = _showCustomTaskSheet.asStateFlow()

    private val _showHabitCreationSheet = MutableStateFlow(false)
    val showHabitCreationSheet: StateFlow<Boolean> = _showHabitCreationSheet.asStateFlow()

    private val _pendingCountUpPrompt = MutableStateFlow<BirthdayEntity?>(null)
    val pendingCountUpPrompt: StateFlow<BirthdayEntity?> = _pendingCountUpPrompt.asStateFlow()
    val promptedOccasionsInSession = mutableSetOf<String>()

    fun setPendingCountUpPrompt(bday: BirthdayEntity?) {
        _pendingCountUpPrompt.value = bday
    }

    private val _showAddFinanceSheet = MutableStateFlow(false)
    val showAddFinanceSheet: StateFlow<Boolean> = _showAddFinanceSheet.asStateFlow()

    private val _showNetWorthAddSheet = MutableStateFlow(false)
    val showNetWorthAddSheet: StateFlow<Boolean> = _showNetWorthAddSheet.asStateFlow()

    private val _netWorthPresetType = MutableStateFlow("asset")
    val netWorthPresetType: StateFlow<String> = _netWorthPresetType.asStateFlow()

    fun openNetWorthAddSheet(type: String = "asset") {
        _netWorthPresetType.value = type
        _showNetWorthAddSheet.value = true
    }

    fun closeNetWorthAddSheet() {
        _showNetWorthAddSheet.value = false
    }

    fun openAddFinanceSheet() {
        _showAddFinanceSheet.value = true
    }

    fun closeAddFinanceSheet() {
        _showAddFinanceSheet.value = false
    }

    fun openHabitCreationSheet() {
        _habitToEdit.value = null
        _showHabitCreationSheet.value = true
    }

    fun closeHabitCreationSheet() {
        _showHabitCreationSheet.value = false
        _habitToEdit.value = null
    }

    fun openAddTaskSheet() {
        _taskToEdit.value = null
        _showCustomTaskSheet.value = true
    }

    fun openEditTaskSheet(task: TaskEntity) {
        _taskToEdit.value = task
        _showCustomTaskSheet.value = true
    }

    fun closeCustomTaskSheet() {
        _showCustomTaskSheet.value = false
        _taskToEdit.value = null
    }

    private val _subtaskTargetTask = MutableStateFlow<TaskEntity?>(null)
    val subtaskTargetTask: StateFlow<TaskEntity?> = _subtaskTargetTask.asStateFlow()

    fun openAddSubtaskSheet(task: TaskEntity) {
        _subtaskTargetTask.value = task
    }

    fun closeAddSubtaskSheet() {
        _subtaskTargetTask.value = null
    }

    fun addTask(
        title: String,
        description: String,
        project: String,
        priority: String,
        points: Int,
        deadline: String,
        reminderTime: String?,
        repeatType: String = "none",
        customRepeatValue: Int = 1,
        customRepeatUnit: String = "days",
        customRepeatDaysOfWeek: String? = null,
        startDate: String? = null,
        endDate: String? = null,
        notes: String = "",
        dueTime: String? = null,
        reminderDate: String? = null,
        subtasksJson: String = "[]"
    ) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val taskPoints = when (priority.lowercase()) {
                "high" -> 50
                "medium" -> 30
                else -> 15
            }
            val effectiveRemTime = reminderTime?.takeIf { it.isNotBlank() } ?: dueTime?.takeIf { it.isNotBlank() }
            val effectiveRemindMe = !effectiveRemTime.isNullOrBlank()
            val effectiveRemDate = when {
                !effectiveRemindMe -> null
                !reminderDate.isNullOrBlank() -> reminderDate
                else -> "On the day (At time of event)"
            }
            val task = TaskEntity(
                id = "task-${System.currentTimeMillis()}",
                userId = user.id,
                title = title,
                description = description,
                project = project,
                priority = priority,
                deadline = deadline,
                completed = false,
                points = taskPoints,
                subtasksJson = subtasksJson,
                reminderTime = effectiveRemTime,
                repeatType = repeatType,
                customRepeatValue = customRepeatValue,
                customRepeatUnit = customRepeatUnit,
                customRepeatDaysOfWeek = customRepeatDaysOfWeek,
                startDate = startDate,
                endDate = endDate,
                notes = notes,
                dueTime = dueTime,
                remindMe = effectiveRemindMe,
                reminderDate = effectiveRemDate
            )
            repository.insertTask(task)
            val context = getApplication<Application>().applicationContext
            if (task.remindMe && !task.completed) {
                com.example.receiver.NotificationSchedulerHelper.clearDedupKeysWithPrefix(context, "task-${task.id}-")
                com.example.receiver.ReminderReceiver.scheduleTaskReminder(context, task)
            }
            triggerFakeSync()
        }
    }

    private fun autoDismissNotification(itemId: String, itemTitle: String? = null) {
        try {
            val context = getApplication<Application>().applicationContext
            val notifManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                val activeNotifs = notifManager.activeNotifications
                for (sbn in activeNotifs) {
                    val extras = sbn.notification.extras
                    val notifTaskId = extras.getString("task_id")
                    val notifHabitId = extras.getString("habit_id")
                    val notifTabletId = extras.getString("tablet_id")
                    val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString() ?: ""
                    val text = extras.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString() ?: ""
                    
                    val matchesId = (notifTaskId == itemId || notifHabitId == itemId || notifTabletId == itemId)
                    val matchesTitle = itemTitle != null && itemTitle.isNotBlank() && (
                        title.contains(itemTitle, ignoreCase = true) || text.contains(itemTitle, ignoreCase = true)
                    )
                    
                    if (matchesId || matchesTitle) {
                        if (sbn.tag != null) {
                            notifManager.cancel(sbn.tag, sbn.id)
                        } else {
                            notifManager.cancel(sbn.id)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Ignore
        }
    }

    fun toggleTaskCompletion(task: TaskEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val isCompletedNow = !task.completed
            val completedTimeStr = if (isCompletedNow) {
                java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
            } else {
                null
            }
            val updated = task.copy(
                completed = isCompletedNow,
                completedAt = completedTimeStr
            )
            repository.insertTask(updated)
            val context = getApplication<Application>().applicationContext
            if (updated.completed) {
                playTaskCompletionSound()
                autoDismissNotification(task.id, task.title)
                com.example.receiver.ReminderReceiver.cancelTaskReminder(context, task.id)
                recordDailyPillar(task.userId, "tasks")
                recordTimeOfDayCompletion(task.userId, includeDawnDevotee = false)
            } else if (updated.remindMe) {
                com.example.receiver.ReminderReceiver.scheduleTaskReminder(context, updated)
            }
            val newState = UndoActionState(
                type = "task",
                id = task.id,
                title = task.title,
                isCompleted = updated.completed,
                originalTask = task
            )
            _undoActionState.value = newState
            viewModelScope.launch {
                delay(5000)
                if (_undoActionState.value?.timestamp == newState.timestamp) {
                    _undoActionState.value = null
                }
            }
            triggerFakeSync()
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val context = getApplication<Application>().applicationContext
            com.example.receiver.ReminderReceiver.cancelTaskReminder(context, taskId)
            repository.deleteTask(taskId)
            triggerFakeSync()
        }
    }

    fun addSubTask(task: TaskEntity, subTitle: String, dueDate: String? = null, dueTime: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentSubTasks = TrackWiseUtils.deserializeSubTasks(task.subtasksJson).toMutableList()
            val newSub = SubTask(
                id = "sub-${System.currentTimeMillis()}",
                title = subTitle,
                completed = false,
                dueDate = dueDate,
                dueTime = dueTime
            )
            currentSubTasks.add(newSub)
            val updatedTask = task.copy(subtasksJson = TrackWiseUtils.serializeSubTasks(currentSubTasks))
            repository.insertTask(updatedTask)
            triggerFakeSync()
        }
    }

    fun toggleSubTask(task: TaskEntity, subId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            var playedSound = false
            val currentSubTasks = TrackWiseUtils.deserializeSubTasks(task.subtasksJson).map {
                if (it.id == subId) {
                    val nextVal = !it.completed
                    if (nextVal) playedSound = true
                    it.copy(completed = nextVal)
                } else it
            }
            val updatedTask = task.copy(subtasksJson = TrackWiseUtils.serializeSubTasks(currentSubTasks))
            repository.insertTask(updatedTask)
            if (playedSound) {
                playTaskCompletionSound()
            }
            triggerFakeSync()
        }
    }

    fun deleteSubTask(task: TaskEntity, subId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentSubTasks = TrackWiseUtils.deserializeSubTasks(task.subtasksJson).filter { it.id != subId }
            val updatedTask = task.copy(subtasksJson = TrackWiseUtils.serializeSubTasks(currentSubTasks))
            repository.insertTask(updatedTask)
            triggerFakeSync()
        }
    }

    // --- Habits Actions ---
    fun addHabit(
        name: String,
        category: String,
        isMultipleTimesPerDay: Boolean = false,
        multipleTimesTarget: Int = 1,
        isTimeBound: Boolean = false,
        timeBoundDuration: String? = null,
        repeatType: String = "none",
        customRepeatValue: Int = 1,
        customRepeatUnit: String = "days",
        customRepeatDaysOfWeek: String? = null,
        startDate: String? = null,
        endDate: String? = null,
        remindMe: Boolean = false,
        reminderDate: String? = null,
        reminderTime: String? = null,
        dueTime: String? = null,
        icon: String = "😊",
        quote: String = "",
        goalType: String = "Achieve it all",
        goalDays: String = "Forever",
        section: String = "Others",
        autoPopup: Boolean = false
    ) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val today = TrackWiseUtils.getTodayString()
            val finalStart = startDate ?: today
            val bgOptions = listOf("window", "fitness", "mindfulness", "study", "finance", "nature", "creativity", "rest", "nutrition")
            val selectedBg = when (category.lowercase()) {
                "fitness", "sports", "exercise" -> "fitness"
                "health", "nutrition", "diet" -> "nutrition"
                "mindfulness", "meditation" -> "mindfulness"
                "study", "learning", "education" -> "study"
                "finance", "money" -> "finance"
                "art", "creativity" -> "creativity"
                "sleep", "rest" -> "rest"
                "nature" -> "nature"
                else -> bgOptions.random()
            }
            val cleanSection = if (section.contains(",")) {
                val parts = section.split(",").map { it.trim() }.filter { it.isNotBlank() }
                val filtered = parts.filter { !it.equals("Others", ignoreCase = true) }
                if (filtered.isNotEmpty()) filtered.joinToString(",") else section
            } else section

            val habit = HabitEntity(
                id = "habit-${System.currentTimeMillis()}",
                userId = user.id,
                name = name,
                category = category,
                createdAt = finalStart,
                isMultipleTimesPerDay = isMultipleTimesPerDay,
                multipleTimesTarget = multipleTimesTarget,
                isTimeBound = isTimeBound,
                timeBoundDuration = timeBoundDuration,
                repeatType = repeatType,
                customRepeatValue = customRepeatValue,
                customRepeatUnit = customRepeatUnit,
                customRepeatDaysOfWeek = customRepeatDaysOfWeek,
                startDate = finalStart,
                endDate = endDate,
                remindMe = remindMe,
                reminderDate = reminderDate,
                reminderTime = reminderTime,
                dueTime = dueTime,
                icon = icon,
                quote = quote,
                goalType = goalType,
                goalDays = goalDays,
                section = cleanSection,
                autoPopup = autoPopup,
                backgroundImage = selectedBg
            )
            repository.insertHabit(habit)
            if (remindMe && !reminderTime.isNullOrBlank()) {
                try {
                    val context = getApplication<android.app.Application>().applicationContext
                    val notifiedPrefs = context.getSharedPreferences("notified_reminders", android.content.Context.MODE_PRIVATE)
                    val todayStr = TrackWiseUtils.getTodayString()
                    val rDate = reminderDate?.take(10) ?: todayStr
                    val currentTimeStr = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date())
                    val timesList = reminderTime.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    val editor = notifiedPrefs.edit()
                    timesList.forEach { timeItem ->
                        val rTime24 = com.example.receiver.ReminderReceiver.parseTo24HourTime(timeItem)
                        if (rDate == todayStr && rTime24 != null && rTime24 <= currentTimeStr) {
                            val key = "habit-${habit.id}-$rDate-$rTime24"
                            editor.putBoolean(key, true)
                        }
                    }
                    editor.apply()
                    com.example.receiver.ReminderReceiver.scheduleHabitReminder(context, habit)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            triggerFakeSync()
        }
    }

    fun toggleHabitToday(habit: HabitEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val todayStr = TrackWiseUtils.getTodayString()
            if (todayStr < TrackWiseUtils.APP_LAUNCH_DATE) return@launch
            
            val days = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson).toMutableList()
            if (days.contains(todayStr)) {
                days.remove(todayStr)
            } else {
                days.add(todayStr)
                playTaskCompletionSound()
                autoDismissNotification(habit.id, habit.name)
                if (habit.name.equals("Early to rise", ignoreCase = true)) {
                    _showEarlyToRiseSleepDialog.value = true
                }
                val cat = habit.category.lowercase()
                val name = habit.name.lowercase()
                val sec = habit.section.lowercase()
                if (cat.contains("sport") || cat.contains("fitness") || cat.contains("workout") || cat.contains("exercise") ||
                    sec.contains("sport") || sec.contains("fitness") ||
                    name.contains("workout") || name.contains("step") || name.contains("stretch") || name.contains("cycl") ||
                    name.contains("run") || name.contains("gym") || name.contains("sport") || name.contains("exercise")) {
                    _sportHabitCompletedName.value = habit.name
                    _showSportExerciseDialog.value = true
                }
            }
            
            // Recalculate streak
            val currentStreak = TrackWiseUtils.calculateHabitStreak(habit, days, todayStr)
            
            val maxStreak = max(habit.maxStreak, currentStreak)
            
            // Check & sync milestone badges (21-step ladder up to 1,000 days)
            val currentBadges = TrackWiseUtils.deserializeIntList(habit.badgesEarnedJson).toMutableList()
            val newlyEarnedMilestones = mutableListOf<Int>()
            HABIT_STREAK_MILESTONE_DAYS.forEach { milestone ->
                if (maxStreak >= milestone && !currentBadges.contains(milestone)) {
                    currentBadges.add(milestone)
                    newlyEarnedMilestones.add(milestone)
                }
            }
            
            val updated = habit.copy(
                daysCompletedJson = TrackWiseUtils.serializeStringList(days),
                streak = currentStreak,
                maxStreak = maxStreak,
                badgesEarnedJson = TrackWiseUtils.serializeIntList(currentBadges)
            )
            
            repository.insertHabit(updated)
            if (days.contains(todayStr)) {
                recordDailyPillar(habit.userId, "habits")
                recordTimeOfDayCompletion(habit.userId, includeDawnDevotee = true)
                recordStreakComeback(habit.userId, habit.streak, habit.maxStreak, currentStreak)
            }
            if (newlyEarnedMilestones.isNotEmpty()) {
                emitHabitStreakMilestones(
                    userId = habit.userId,
                    habitName = habit.name,
                    habitId = habit.id,
                    newMilestones = newlyEarnedMilestones
                )
            }
            val newState = UndoActionState(
                type = "habit",
                id = habit.id,
                title = habit.name,
                isCompleted = days.contains(todayStr),
                originalHabit = habit
            )
            _undoActionState.value = newState
            viewModelScope.launch {
                delay(5000)
                if (_undoActionState.value?.timestamp == newState.timestamp) {
                    _undoActionState.value = null
                }
            }
            triggerFakeSync()
        }
    }

    fun toggleHabitForPastDate(habit: HabitEntity, dateStr: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val todayStr = TrackWiseUtils.getTodayString()
            val originalDays = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
            val preservedStreak = minOf(
                habit.streak,
                TrackWiseUtils.calculateHabitStreak(habit, originalDays, todayStr)
            )
            val days = originalDays.toMutableList()
            if (days.contains(dateStr)) {
                days.remove(dateStr)
            } else {
                days.add(dateStr)
                playTaskCompletionSound()
            }
            // Streak in habit is lost if that habit is missed for the day;
            // marking a missed habit done in Missed Items does not restore a broken streak.
            val updated = habit.copy(
                daysCompletedJson = TrackWiseUtils.serializeStringList(days),
                streak = preservedStreak
            )
            repository.insertHabit(updated)
            triggerFakeSync()
        }
    }

    fun incrementHabitForPastDate(habit: HabitEntity, dateStr: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val todayStr = TrackWiseUtils.getTodayString()
            val originalDays = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
            val target = if (habit.isMultipleTimesPerDay) habit.multipleTimesTarget.coerceAtLeast(1) else 1
            if (originalDays.count { it == dateStr } >= target) return@launch

            val preservedStreak = minOf(
                habit.streak,
                TrackWiseUtils.calculateHabitStreak(habit, originalDays, todayStr)
            )
            val days = originalDays.toMutableList()
            days.add(dateStr)
            if (days.count { it == dateStr } >= target) {
                playTaskCompletionSound()
            }
            val updated = habit.copy(
                daysCompletedJson = TrackWiseUtils.serializeStringList(days),
                streak = preservedStreak
            )
            repository.insertHabit(updated)
            triggerFakeSync()
        }
    }

    fun decrementHabitForPastDate(habit: HabitEntity, dateStr: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val todayStr = TrackWiseUtils.getTodayString()
            val originalDays = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
            if (!originalDays.contains(dateStr)) return@launch

            val preservedStreak = minOf(
                habit.streak,
                TrackWiseUtils.calculateHabitStreak(habit, originalDays, todayStr)
            )
            val days = originalDays.toMutableList()
            days.remove(dateStr)
            val updated = habit.copy(
                daysCompletedJson = TrackWiseUtils.serializeStringList(days),
                streak = preservedStreak
            )
            repository.insertHabit(updated)
            triggerFakeSync()
        }
    }

    fun incrementHabitToday(habit: HabitEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val todayStr = TrackWiseUtils.getTodayString()
            if (todayStr < TrackWiseUtils.APP_LAUNCH_DATE) return@launch
            
            val days = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson).toMutableList()
            val target = if (habit.isMultipleTimesPerDay) habit.multipleTimesTarget.coerceAtLeast(1) else 1
            if (days.count { it == todayStr } >= target) return@launch

            days.add(todayStr)
            val goalReachedNow = TrackWiseUtils.isHabitCompletedOnDate(habit, days, todayStr)
            if (goalReachedNow) {
                playTaskCompletionSound()
                autoDismissNotification(habit.id, habit.name)
                if (habit.name.equals("Early to rise", ignoreCase = true)) {
                    _showEarlyToRiseSleepDialog.value = true
                }
                val cat = habit.category.lowercase()
                val name = habit.name.lowercase()
                val sec = habit.section.lowercase()
                if (cat.contains("sport") || cat.contains("fitness") || cat.contains("workout") || cat.contains("exercise") ||
                    sec.contains("sport") || sec.contains("fitness") ||
                    name.contains("workout") || name.contains("step") || name.contains("stretch") || name.contains("cycl") ||
                    name.contains("run") || name.contains("gym") || name.contains("sport") || name.contains("exercise")) {
                    _sportHabitCompletedName.value = habit.name
                    _showSportExerciseDialog.value = true
                }
            }
            
            // Recalculate streak (increases only when full goal is reached; starts from 0 if missed)
            val currentStreak = TrackWiseUtils.calculateHabitStreak(habit, days, todayStr)
            
            val maxStreak = max(habit.maxStreak, currentStreak)
            val currentBadges = TrackWiseUtils.deserializeIntList(habit.badgesEarnedJson).toMutableList()
            val newlyEarnedMilestones = mutableListOf<Int>()
            HABIT_STREAK_MILESTONE_DAYS.forEach { milestone ->
                if (maxStreak >= milestone && !currentBadges.contains(milestone)) {
                    currentBadges.add(milestone)
                    newlyEarnedMilestones.add(milestone)
                }
            }
            
            val updated = habit.copy(
                daysCompletedJson = TrackWiseUtils.serializeStringList(days),
                streak = currentStreak,
                maxStreak = maxStreak,
                badgesEarnedJson = TrackWiseUtils.serializeIntList(currentBadges)
            )
            repository.insertHabit(updated)
            if (goalReachedNow) {
                recordDailyPillar(habit.userId, "habits")
                recordTimeOfDayCompletion(habit.userId, includeDawnDevotee = true)
                recordStreakComeback(habit.userId, habit.streak, habit.maxStreak, currentStreak)
            }
            if (newlyEarnedMilestones.isNotEmpty()) {
                emitHabitStreakMilestones(
                    userId = habit.userId,
                    habitName = habit.name,
                    habitId = habit.id,
                    newMilestones = newlyEarnedMilestones
                )
            }
            triggerFakeSync()
        }
    }

    fun decrementHabitToday(habit: HabitEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val todayStr = TrackWiseUtils.getTodayString()
            if (todayStr < TrackWiseUtils.APP_LAUNCH_DATE) return@launch
            
            val days = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson).toMutableList()
            if (days.contains(todayStr)) {
                days.remove(todayStr)
            }
            
            // Recalculate streak
            val currentStreak = TrackWiseUtils.calculateHabitStreak(habit, days, todayStr)
            
            val maxStreak = max(habit.maxStreak, currentStreak)
            val currentBadges = TrackWiseUtils.deserializeIntList(habit.badgesEarnedJson).toMutableList()
            HABIT_STREAK_MILESTONE_DAYS.forEach { milestone ->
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
            repository.insertHabit(updated)
            triggerFakeSync()
        }
    }

    fun deleteHabit(habitId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteHabit(habitId)
            com.example.receiver.ReminderReceiver.cancelHabitReminder(
                getApplication<Application>().applicationContext,
                habitId
            )
            triggerFakeSync()
        }
    }

    // --- Birthdays Actions ---
    private fun formatOccasionName(name: String, category: String): String {
        val baseCategory = category.split("|")[0]
        var cleaned = name.trim()
        if (baseCategory.equals("Countdown", ignoreCase = true) || baseCategory.equals("Holiday", ignoreCase = true)) {
            val suffix = if (baseCategory.equals("Countdown", ignoreCase = true)) "Countdown" else "Holiday"
            if (cleaned.endsWith(suffix, ignoreCase = true)) {
                return cleaned
            }
            return "$cleaned $suffix"
        }
        val suffixes = listOf(
            "'s Birthday", "' Birthday", " Birthday",
            "'s Marriage Anniversary", "' Marriage Anniversary", " Marriage Anniversary",
            "'s Death Anniversary", "' Death Anniversary", " Death Anniversary"
        )
        for (suffix in suffixes) {
            if (cleaned.endsWith(suffix, ignoreCase = true)) {
                cleaned = cleaned.substring(0, cleaned.length - suffix.length).trim()
            }
        }
        if (cleaned.endsWith("'s", ignoreCase = true)) {
            cleaned = cleaned.substring(0, cleaned.length - 2).trim()
        } else if (cleaned.endsWith("'", ignoreCase = true)) {
            cleaned = cleaned.substring(0, cleaned.length - 1).trim()
        }
        
        val suffix = when (baseCategory) {
            "Marriage Anniversary" -> "Marriage Anniversary"
            "Death Anniversary" -> "Death Anniversary"
            else -> "Birthday"
        }
        return if (cleaned.endsWith("s", ignoreCase = true)) {
            "$cleaned' $suffix"
        } else {
            "$cleaned's $suffix"
        }
    }

    fun addBirthday(
        name: String,
        date: String,
        giftIdea: String?,
        category: String = "Others",
        remindMe: Boolean = false,
        reminderDate: String? = null,
        reminderTime: String? = null,
        customBgImage: String? = null,
        customTextColor: String? = null,
        customFontStyle: String? = null,
        reminderOptions: String? = null,
        repeatPattern: String? = null,
        countingMode: String? = null,
        customIcon: String? = null
    ) {
        val user = _sessionUser.value ?: return
        val finalName = formatOccasionName(name, category)
        viewModelScope.launch(Dispatchers.IO) {
            val birthday = BirthdayEntity(
                id = "birthday-${System.currentTimeMillis()}",
                userId = user.id,
                name = finalName,
                date = date,
                giftIdea = giftIdea,
                category = category,
                remindMe = remindMe,
                reminderDate = reminderDate,
                reminderTime = reminderTime,
                isPinned = false,
                customBgImage = customBgImage,
                customTextColor = customTextColor,
                customFontStyle = customFontStyle,
                reminderOptions = reminderOptions,
                repeatPattern = repeatPattern,
                countingMode = countingMode,
                customIcon = customIcon
            )
            repository.insertBirthday(birthday)
            val ctx = getApplication<Application>().applicationContext
            com.example.receiver.NotificationSchedulerHelper.scheduleOccasionReminder(ctx, birthday)
            triggerFakeSync()
        }
    }

    fun deleteBirthday(birthdayId: String) {
        removeOccasionChecklist(birthdayId)
        viewModelScope.launch(Dispatchers.IO) {
            com.example.receiver.NotificationSchedulerHelper.cancelOccasionReminder(
                getApplication<Application>().applicationContext,
                birthdayId
            )
            repository.deleteBirthday(birthdayId)
            triggerFakeSync()
        }
    }

    fun updateBirthday(birthday: BirthdayEntity) {
        val formattedName = formatOccasionName(birthday.name, birthday.category)
        viewModelScope.launch(Dispatchers.IO) {
            val saved = birthday.copy(name = formattedName)
            repository.insertBirthday(saved)
            val ctx = getApplication<Application>().applicationContext
            com.example.receiver.NotificationSchedulerHelper.clearDedupKeysWithPrefix(ctx, "bday-${saved.id}-")
            com.example.receiver.NotificationSchedulerHelper.scheduleOccasionReminder(ctx, saved)
            triggerFakeSync()
        }
    }

    fun loadCustomUserBirthdays() {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.clearBirthdaysForUser(user.id)
                val list = listOf(
                    Triple("Imran", "1988-07-07", "Family"),
                    Triple("Ashraf", "1993-07-14", "Family"),
                    Triple("Ayesha", "1983-07-31", "Family"),
                    Triple("Irfan", "1977-08-07", "Family"),
                    Triple("Rizwan", "1977-08-07", "Family"),
                    Triple("Homay", "1997-08-08", "Relative"),
                    Triple("Kashee", "1981-08-14", "Family"),
                    Triple("Sajjad", "08-17", "Relative"),
                    Triple("Athaul", "09-02", "Family"),
                    Triple("Asif Al", "1994-09-12", "Family"),
                    Triple("Saquib", "09-17", "Family"),
                    Triple("Zubair", "2009-09-18", "Family"),
                    Triple("Zeba", "2012-09-23", "Family"),
                    Triple("Triveni", "1997-10-08", "Relative"),
                    Triple("Ilyas", "2004-10-13", "Family"),
                    Triple("Shaba", "2001-10-14", "Family"),
                    Triple("Fazil", "1995-10-15", "Family"),
                    Triple("Vajee", "2008-10-15", "Family"),
                    Triple("Nasee", "2002-10-22", "Family"),
                    Triple("Roush", "2005-10-28", "Family"),
                    Triple("Thilak", "1997-11-01", "Relative"),
                    Triple("Sufiya", "11-27", "Family"),
                    Triple("Shabe", "1969-12-04", "Family"),
                    Triple("Masta", "1970-01-01", "Family"),
                    Triple("Faree", "1979-01-01", "Family"),
                    Triple("Moha", "1968-01-01", "Family"),
                    Triple("Triven", "01-04", "Relative"),
                    Triple("Saqui", "2013-01-04", "Family"),
                    Triple("Tahir", "01-21", "Family"),
                    Triple("Ziya", "1971-02-05", "Family"),
                    Triple("Shaik", "02-19", "Relative"),
                    Triple("Fahad", "02-23", "Relative"),
                    Triple("Rayan", "03-04", "Family"),
                    Triple("Janve", "03-20", "Relative"),
                    Triple("Janve", "1951-04-05", "Family"),
                    Triple("Fathi", "04-19", "Family"),
                    Triple("Akram", "1998-04-21", "Family"),
                    Triple("Sabe'e", "1998-05-04", "Family"),
                    Triple("Rahm", "1967-05-23", "Family"),
                    Triple("Shake", "1998-05-23", "Family"),
                    Triple("Parija", "1996-05-29", "Relative"),
                    Triple("Noor", "1975-06-02", "Family"),
                    Triple("Jurai", "1997-07-02", "Family"),
                    Triple("Nazee", "2004-07-02", "Family")
                )
                
                list.forEachIndexed { index, (name, date, rel) ->
                    val finalName = formatOccasionName(name, "Birthday|$rel")
                    val entity = BirthdayEntity(
                        id = "birthday-custom-$index-${System.currentTimeMillis()}",
                        userId = user.id,
                        name = finalName,
                        date = date,
                        giftIdea = null,
                        category = "Birthday|$rel"
                    )
                    repository.insertBirthday(entity)
                }
                
                viewModelScope.launch(Dispatchers.Main) {
                    _successMessage.value = "All existing birthdays removed & your 44 custom birthdays loaded!"
                }
                triggerFakeSync()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // --- Wishlist Actions ---
    fun addWishItem(
        title: String,
        price: Double,
        link: String?,
        priority: String,
        remindMe: Boolean = false,
        reminderDate: String? = null,
        reminderTime: String? = null
    ) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val item = WishItemEntity(
                id = "wish-${System.currentTimeMillis()}",
                userId = user.id,
                title = title,
                price = price,
                link = link,
                priority = priority,
                purchased = false,
                remindMe = remindMe,
                reminderDate = reminderDate,
                reminderTime = reminderTime
            )
            repository.insertWishItem(item)
            val ctx = getApplication<Application>().applicationContext
            com.example.receiver.NotificationSchedulerHelper.scheduleWishlistReminder(ctx, item)
            triggerFakeSync()
        }
    }

    fun toggleWishPurchased(item: WishItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = item.copy(purchased = !item.purchased)
            repository.insertWishItem(updated)
            val ctx = getApplication<Application>().applicationContext
            if (updated.purchased) {
                playTaskCompletionSound()
                autoDismissNotification(item.id, item.title)
                com.example.receiver.NotificationSchedulerHelper.cancelWishlistReminder(ctx, updated.id)
            } else {
                com.example.receiver.NotificationSchedulerHelper.scheduleWishlistReminder(ctx, updated)
            }
            triggerFakeSync()
        }
    }

    fun deleteWishItem(itemId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            com.example.receiver.NotificationSchedulerHelper.cancelWishlistReminder(
                getApplication<Application>().applicationContext,
                itemId
            )
            repository.deleteWishItem(itemId)
            triggerFakeSync()
        }
    }

    // --- Grocery List Actions ---
    fun addGroceryItem(
        name: String,
        quantity: String,
        category: String,
        price: Double? = null,
        priceUnit: String? = null,
        numericQuantity: Double? = null
    ) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val item = GroceryItemEntity(
                id = "grocery-${System.currentTimeMillis()}-${(1000..9999).random()}",
                userId = user.id,
                name = name,
                quantity = quantity,
                completed = false,
                category = category,
                price = price,
                priceUnit = priceUnit,
                numericQuantity = numericQuantity
            )
            repository.insertGroceryItem(item)
            triggerFakeSync()
        }
    }

    fun toggleGroceryItem(item: GroceryItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = item.copy(completed = !item.completed)
            repository.insertGroceryItem(updated)
            if (updated.completed) {
                playTaskCompletionSound()
            }
            triggerFakeSync()
        }
    }

    fun deleteGroceryItem(itemId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteGroceryItem(itemId)
            triggerFakeSync()
        }
    }

    fun clearCompletedGroceries() {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearCompletedGroceryItems(user.id)
            triggerFakeSync()
        }
    }

    // --- Tablet Reminder Actions ---
    fun addTabletReminder(tabletName: String, dosage: String, timeOfDay: String, scheduleType: String, notes: String?) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val reminder = TabletReminderEntity(
                id = "tablet-${System.currentTimeMillis()}-${(1000..9999).random()}",
                userId = user.id,
                tabletName = tabletName,
                dosage = dosage,
                timeOfDay = timeOfDay,
                scheduleType = scheduleType,
                notes = notes
            )
            repository.insertTabletReminder(reminder)
            com.example.receiver.ReminderReceiver.scheduleMedicineReminder(
                getApplication<Application>().applicationContext,
                reminder
            )
            triggerFakeSync()
        }
    }

    fun toggleTabletTaken(reminder: TabletReminderEntity, dateStr: String) {
        viewModelScope.launch(Dispatchers.IO) {
            // Deserialize JSON to list
            val list = try {
                val array = org.json.JSONArray(reminder.completedDatesJson)
                val res = mutableListOf<String>()
                for (i in 0 until array.length()) {
                    res.add(array.getString(i))
                }
                res
            } catch (e: Exception) {
                mutableListOf()
            }

            if (list.contains(dateStr)) {
                list.remove(dateStr)
            } else {
                list.add(dateStr)
                playTaskCompletionSound()
                autoDismissNotification(reminder.id, reminder.tabletName)
            }

            // Serialize back
            val jsonArray = org.json.JSONArray()
            list.forEach { jsonArray.put(it) }

            val updated = reminder.copy(completedDatesJson = jsonArray.toString())
            repository.insertTabletReminder(updated)
            com.example.receiver.ReminderReceiver.scheduleMedicineReminder(
                getApplication<Application>().applicationContext,
                updated
            )
            if (list.contains(dateStr)) {
                recordDailyPillar(reminder.userId, "health")
            }
            triggerFakeSync()
        }
    }

    fun deleteTabletReminder(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteTabletReminder(id)
            com.example.receiver.ReminderReceiver.cancelMedicineReminder(
                getApplication<Application>().applicationContext,
                id
            )
            triggerFakeSync()
        }
    }

    // --- Period Cycle Actions ---
    fun addPeriodCycle(startDate: String, durationDays: Int, cycleLengthDays: Int, symptoms: String, notes: String?) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val isDuplicate = periodCycles.value.any { it.startDate == startDate }
            if (isDuplicate) {
                _authError.value = "Only one period cycle can be logged for this start date!"
                return@launch
            }
            val cycle = PeriodCycleEntity(
                id = "period-${System.currentTimeMillis()}-${(1000..9999).random()}",
                userId = user.id,
                startDate = startDate,
                durationDays = durationDays,
                cycleLengthDays = cycleLengthDays,
                symptoms = symptoms,
                notes = notes
            )
            repository.insertPeriodCycle(cycle)
            triggerFakeSync()
        }
    }

    fun updatePeriodCycle(oldId: String, startDate: String, durationDays: Int, cycleLengthDays: Int, symptoms: String, notes: String?) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            repository.deletePeriodCycle(oldId)
            val cycle = PeriodCycleEntity(
                id = "period-${System.currentTimeMillis()}-${(1000..9999).random()}",
                userId = user.id,
                startDate = startDate,
                durationDays = durationDays,
                cycleLengthDays = cycleLengthDays,
                symptoms = symptoms,
                notes = notes
            )
            repository.insertPeriodCycle(cycle)
            triggerFakeSync()
        }
    }

    fun deletePeriodCycle(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deletePeriodCycle(id)
            triggerFakeSync()
        }
    }

    // --- Finance Actions ---
    fun addFinanceLog(
        type: String,
        category: String,
        title: String,
        amount: Double,
        notes: String?,
        date: String = TrackWiseUtils.getTodayString(),
        spendSource: String? = null
    ) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val log = FinanceLogEntity(
                id = "finance-${System.currentTimeMillis()}-${(1000..9999).random()}",
                userId = user.id,
                date = date,
                type = type,
                category = category,
                title = title,
                amount = amount,
                notes = notes,
                spendSource = spendSource
            )
            repository.insertFinanceLog(log)
            recordDailyPillar(user.id, "finance")

            // If it's a savings log, it automatically goes to Net Worth assets!
            if (type == "savings") {
                val assetName = category // e.g. "Mutual Funds", "Simple Savings in Account"
                val existing = repository.getNetWorthItemByName(user.id, assetName)
                if (existing != null) {
                    repository.insertNetWorthItem(existing.copy(amount = existing.amount + amount))
                } else {
                    repository.insertNetWorthItem(
                        NetWorthItemEntity(
                            id = "nw-${System.currentTimeMillis()}-${(1000..9999).random()}",
                            userId = user.id,
                            name = assetName,
                            type = "asset",
                            amount = amount
                        )
                    )
                }
            }

            // If it's an expense log, deduct from that asset if it's not Cash/Current Income!
            if (type == "expense") {
                val source = spendSource ?: "Cash / Current Income"
                if (source != "Cash / Cash / Current Income" && source != "Cash / Current Income" && source.isNotBlank()) {
                    val existing = repository.getNetWorthItemByName(user.id, source)
                    if (existing != null) {
                        repository.insertNetWorthItem(existing.copy(amount = existing.amount - amount))
                    } else {
                        repository.insertNetWorthItem(
                            NetWorthItemEntity(
                                id = "nw-${System.currentTimeMillis()}-${(1000..9999).random()}",
                                userId = user.id,
                                name = source,
                                type = "asset",
                                amount = -amount
                            )
                        )
                    }
                }
            }

            triggerFakeSync()
        }
    }

    fun deleteFinanceLog(id: String) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val log = repository.getFinanceLogById(id)
            if (log != null) {
                // Undo the net worth effect!
                if (log.type == "savings") {
                    val assetName = log.category
                    val existing = repository.getNetWorthItemByName(user.id, assetName)
                    if (existing != null) {
                        repository.insertNetWorthItem(existing.copy(amount = maxOf(0.0, existing.amount - log.amount)))
                    }
                } else if (log.type == "expense") {
                    val source = log.spendSource ?: "Cash / Current Income"
                    if (source != "Cash / Cash / Current Income" && source != "Cash / Current Income" && source.isNotBlank()) {
                        val existing = repository.getNetWorthItemByName(user.id, source)
                        if (existing != null) {
                            repository.insertNetWorthItem(existing.copy(amount = existing.amount + log.amount))
                        }
                    }
                }
                repository.deleteFinanceLog(id)
            }
            triggerFakeSync()
        }
    }

    fun updateFinanceDailyTarget(target: Double) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val existingProfile = repository.getUserProfile(user.id) ?: UserProfileEntity(user.id)
            val updated = existingProfile.copy(financeDailyTarget = target)
            repository.insertUserProfile(updated)
            triggerFakeSync()
        }
    }

    // --- Net Worth Specific Actions ---
    fun addNetWorthItem(name: String, type: String, amount: Double) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val trimmedName = name.trim()
            val existing = repository.getNetWorthItemByName(user.id, trimmedName)
            if (existing != null) {
                val updated = existing.copy(amount = existing.amount + amount)
                repository.insertNetWorthItem(updated)
            } else {
                val item = NetWorthItemEntity(
                    id = "nw-${System.currentTimeMillis()}-${(1000..9999).random()}",
                    userId = user.id,
                    name = trimmedName,
                    type = type.lowercase(),
                    amount = amount
                )
                repository.insertNetWorthItem(item)
            }
            triggerFakeSync()
        }
    }

    fun deleteNetWorthItem(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteNetWorthItem(id)
            triggerFakeSync()
        }
    }

    fun updateNetWorthItem(item: NetWorthItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertNetWorthItem(item)
            triggerFakeSync()
        }
    }

    private val _pinnedNetWorthIds = MutableStateFlow<List<String>>(emptyList())
    val pinnedNetWorthIds: StateFlow<List<String>> = _pinnedNetWorthIds.asStateFlow()

    fun togglePinNetWorthItem(id: String) {
        _pinnedNetWorthIds.value = if (_pinnedNetWorthIds.value.contains(id)) _pinnedNetWorthIds.value - id else _pinnedNetWorthIds.value + id
    }

    private val groceryPrefs: android.content.SharedPreferences by lazy {
        getApplication<Application>().getSharedPreferences("trackwise_grocery_hub", Context.MODE_PRIVATE)
    }

    private fun loadPinnedGroceryIds(): List<String> {
        val raw = groceryPrefs.getString("pinned_grocery_ids", "") ?: ""
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

    private val _pinnedGroceryIds = MutableStateFlow<List<String>>(loadPinnedGroceryIds())
    val pinnedGroceryIds: StateFlow<List<String>> = _pinnedGroceryIds.asStateFlow()

    fun togglePinGroceryItem(id: String) {
        val updated = if (_pinnedGroceryIds.value.contains(id)) {
            _pinnedGroceryIds.value - id
        } else {
            _pinnedGroceryIds.value + id
        }
        _pinnedGroceryIds.value = updated
        groceryPrefs.edit().putString("pinned_grocery_ids", updated.joinToString(",")).apply()
    }
    fun togglePinGrocery(id: String) = togglePinGroceryItem(id)

    private val _groceryTripBudget = MutableStateFlow(
        groceryPrefs.getFloat("trip_budget", 0f).toDouble().coerceAtLeast(0.0)
    )
    val groceryTripBudget: StateFlow<Double> = _groceryTripBudget.asStateFlow()

    fun setGroceryTripBudget(amount: Double) {
        val safe = amount.coerceAtLeast(0.0)
        _groceryTripBudget.value = safe
        groceryPrefs.edit().putFloat("trip_budget", safe.toFloat()).apply()
    }

    private fun loadGroceryStaples(): List<GroceryStaple> {
        val raw = groceryPrefs.getString("frequent_staples_json", null)
        return GroceryStapleDefaults.fromJson(raw) ?: GroceryStapleDefaults.defaultStaples()
    }

    private val _groceryStaples = MutableStateFlow<List<GroceryStaple>>(loadGroceryStaples())
    val groceryStaples: StateFlow<List<GroceryStaple>> = _groceryStaples.asStateFlow()

    fun addGroceryStaple(
        name: String,
        numericQuantity: Double = 1.0,
        unitShort: String = "pcs",
        aisleId: String = GroceryAisle.detectFromItemName(name).id,
        defaultPrice: Double? = null
    ) {
        val cleaned = name.trim()
        if (cleaned.isBlank()) return
        val existing = _groceryStaples.value
        val duplicateIdx = existing.indexOfFirst { it.name.equals(cleaned, ignoreCase = true) }
        val staple = GroceryStaple(
            id = if (duplicateIdx >= 0) existing[duplicateIdx].id else "staple-${System.currentTimeMillis()}-${(100..999).random()}",
            name = cleaned,
            numericQuantity = numericQuantity.coerceAtLeast(0.5),
            unitShort = unitShort.ifBlank { "pcs" },
            aisleId = GroceryAisle.fromCategory(aisleId).id,
            defaultPrice = defaultPrice?.takeIf { it > 0.0 }
        )
        val updated = if (duplicateIdx >= 0) {
            existing.toMutableList().apply { this[duplicateIdx] = staple }
        } else {
            listOf(staple) + existing
        }
        _groceryStaples.value = updated
        groceryPrefs.edit().putString("frequent_staples_json", GroceryStapleDefaults.toJson(updated)).apply()
    }

    fun deleteGroceryStaple(id: String) {
        val updated = _groceryStaples.value.filterNot { it.id == id }
        _groceryStaples.value = updated
        groceryPrefs.edit().putString("frequent_staples_json", GroceryStapleDefaults.toJson(updated)).apply()
    }

    fun resetDefaultGroceryStaples() {
        val defaults = GroceryStapleDefaults.defaultStaples()
        _groceryStaples.value = defaults
        groceryPrefs.edit().putString("frequent_staples_json", GroceryStapleDefaults.toJson(defaults)).apply()
    }

    fun stepGroceryItemQuantity(item: GroceryItemEntity, direction: Int) {
        val updated = stepGroceryQuantity(item, direction)
        updateGroceryItem(updated)
    }

    fun restockFromStaple(staple: GroceryStaple): String {
        val existing = allGroceryItems.value.firstOrNull {
            it.name.equals(staple.name, ignoreCase = true)
        }
        return when {
            existing == null -> {
                addGroceryItem(
                    name = staple.name,
                    quantity = staple.quantityLabel,
                    category = staple.aisle.id,
                    price = staple.defaultPrice,
                    priceUnit = priceUnitForShortLabel(staple.unitShort),
                    numericQuantity = staple.numericQuantity
                )
                "Added ${staple.name} (${staple.quantityLabel})"
            }
            existing.completed -> {
                updateGroceryItem(
                    existing.copy(
                        completed = false,
                        quantity = staple.quantityLabel,
                        numericQuantity = staple.numericQuantity,
                        priceUnit = existing.priceUnit ?: priceUnitForShortLabel(staple.unitShort),
                        price = existing.price ?: staple.defaultPrice
                    )
                )
                "Restocked ${staple.name}"
            }
            else -> {
                val stepped = stepGroceryQuantity(existing, +1)
                updateGroceryItem(stepped)
                "${staple.name} updated to ${stepped.quantity}"
            }
        }
    }

    fun logBoughtGroceriesToFinance(
        title: String,
        amount: Double,
        notes: String?,
        clearBoughtAfter: Boolean
    ) {
        if (amount <= 0.0) return
        addFinanceLog(
            type = "expense",
            category = "Groceries",
            title = title.ifBlank { "Grocery Shopping" },
            amount = amount,
            notes = notes?.takeIf { it.isNotBlank() }
        )
        if (clearBoughtAfter) {
            clearCompletedGroceries()
        }
    }

    private val _pinnedWishlistIds = MutableStateFlow<List<String>>(emptyList())
    val pinnedWishlistIds: StateFlow<List<String>> = _pinnedWishlistIds.asStateFlow()

    fun togglePinWishlistItem(id: String) {
        _pinnedWishlistIds.value = if (_pinnedWishlistIds.value.contains(id)) _pinnedWishlistIds.value - id else _pinnedWishlistIds.value + id
    }
    fun togglePinWishlist(id: String) = togglePinWishlistItem(id)

    private val _pinnedHabitBreakerIds = MutableStateFlow<List<String>>(emptyList())
    val pinnedHabitBreakerIds: StateFlow<List<String>> = _pinnedHabitBreakerIds.asStateFlow()

    fun togglePinHabitBreaker(id: String) {
        _pinnedHabitBreakerIds.value = if (_pinnedHabitBreakerIds.value.contains(id)) _pinnedHabitBreakerIds.value - id else _pinnedHabitBreakerIds.value + id
    }

    private val _pinnedBirthdayIds = MutableStateFlow<List<String>>(emptyList())
    val pinnedBirthdayIds: StateFlow<List<String>> = _pinnedBirthdayIds.asStateFlow()

    fun togglePinBirthday(id: String) {
        _pinnedBirthdayIds.value = if (_pinnedBirthdayIds.value.contains(id)) {
            _pinnedBirthdayIds.value - id
        } else {
            _pinnedBirthdayIds.value + id
        }
        val current = allBirthdays.value.find { it.id == id }
        if (current != null) {
            updateBirthday(current.copy(isPinned = !current.isPinned))
        }
    }

    private val _pinnedTaskIds = MutableStateFlow<List<String>>(emptyList())
    val pinnedTaskIds: StateFlow<List<String>> = _pinnedTaskIds.asStateFlow()
    fun togglePinTask(id: String) {
        _pinnedTaskIds.value = if (_pinnedTaskIds.value.contains(id)) _pinnedTaskIds.value - id else _pinnedTaskIds.value + id
    }

    private val _pinnedHabitIds = MutableStateFlow<List<String>>(emptyList())
    val pinnedHabitIds: StateFlow<List<String>> = _pinnedHabitIds.asStateFlow()
    fun togglePinHabit(id: String) {
        _pinnedHabitIds.value = if (_pinnedHabitIds.value.contains(id)) _pinnedHabitIds.value - id else _pinnedHabitIds.value + id
    }

    private val _pinnedOccasionIds = MutableStateFlow<List<String>>(emptyList())
    val pinnedOccasionIds: StateFlow<List<String>> = _pinnedOccasionIds.asStateFlow()
    fun togglePinOccasion(id: String) = togglePinBirthday(id)

    private val occasionHubPrefs by lazy {
        getApplication<Application>().getSharedPreferences("trackwise_occasions_hub", Context.MODE_PRIVATE)
    }

    private val _occasionChecklists = MutableStateFlow<Map<String, List<OccasionPrepTask>>>(
        OccasionChecklistCodec.decodeMap(
            getApplication<Application>()
                .getSharedPreferences("trackwise_occasions_hub", Context.MODE_PRIVATE)
                .getString("prep_checklists_json", null)
        )
    )
    val occasionChecklists: StateFlow<Map<String, List<OccasionPrepTask>>> = _occasionChecklists.asStateFlow()

    private fun persistOccasionChecklists(updated: Map<String, List<OccasionPrepTask>>) {
        _occasionChecklists.value = updated
        occasionHubPrefs.edit()
            .putString("prep_checklists_json", OccasionChecklistCodec.encodeMap(updated))
            .apply()
    }

    fun addOccasionPrepTask(occasionId: String, title: String) {
        val cleaned = title.trim()
        if (cleaned.isEmpty()) return
        val current = _occasionChecklists.value[occasionId].orEmpty()
        val newTask = OccasionPrepTask(
            id = "prep_${System.currentTimeMillis()}_${current.size}",
            title = cleaned,
            isDone = false
        )
        persistOccasionChecklists(_occasionChecklists.value + (occasionId to (current + newTask)))
    }

    fun toggleOccasionPrepTask(occasionId: String, taskId: String) {
        val current = _occasionChecklists.value[occasionId].orEmpty()
        if (current.isEmpty()) return
        val updatedList = current.map { if (it.id == taskId) it.copy(isDone = !it.isDone) else it }
        persistOccasionChecklists(_occasionChecklists.value + (occasionId to updatedList))
    }

    fun deleteOccasionPrepTask(occasionId: String, taskId: String) {
        val current = _occasionChecklists.value[occasionId].orEmpty()
        val updatedList = current.filterNot { it.id == taskId }
        val nextMap = if (updatedList.isEmpty()) {
            _occasionChecklists.value - occasionId
        } else {
            _occasionChecklists.value + (occasionId to updatedList)
        }
        persistOccasionChecklists(nextMap)
    }

    fun addStarterOccasionPrepTasks(occasionId: String, type: OccasionType) {
        val current = _occasionChecklists.value[occasionId].orEmpty()
        val existingTitles = current.map { it.title.lowercase() }.toSet()
        val starters = OccasionChecklistCodec.starterTasksFor(type)
            .filterNot { existingTitles.contains(it.lowercase()) }
            .mapIndexed { idx, label ->
                OccasionPrepTask(
                    id = "prep_${System.currentTimeMillis()}_$idx",
                    title = label,
                    isDone = false
                )
            }
        if (starters.isNotEmpty()) {
            persistOccasionChecklists(_occasionChecklists.value + (occasionId to (current + starters)))
        }
    }

    private fun removeOccasionChecklist(occasionId: String) {
        if (_occasionChecklists.value.containsKey(occasionId)) {
            persistOccasionChecklists(_occasionChecklists.value - occasionId)
        }
    }

    private val _pinnedHealthLogIds = MutableStateFlow<List<String>>(emptyList())
    val pinnedHealthLogIds: StateFlow<List<String>> = _pinnedHealthLogIds.asStateFlow()
    fun togglePinHealthLog(id: String) {
        val updated = if (_pinnedHealthLogIds.value.contains(id)) _pinnedHealthLogIds.value - id else _pinnedHealthLogIds.value + id
        _pinnedHealthLogIds.value = updated
        getSharedPrefs().edit().putString("pinned_health_log_ids", updated.joinToString(",")).apply()
    }

    private val _dismissedHabitIdsToday = MutableStateFlow<Set<String>>(emptySet())
    val dismissedHabitIdsToday: StateFlow<Set<String>> = _dismissedHabitIdsToday.asStateFlow()

    private val _dismissedHabitKeys = MutableStateFlow<Set<String>>(emptySet())
    val dismissedHabitKeys: StateFlow<Set<String>> = _dismissedHabitKeys.asStateFlow()

    fun getHabitPeriodKey(frequency: String): String {
        val cal = java.util.Calendar.getInstance()
        val year = cal.get(java.util.Calendar.YEAR)
        return when (frequency.lowercase(java.util.Locale.ROOT)) {
            "weekly" -> "$year-W${cal.get(java.util.Calendar.WEEK_OF_YEAR)}"
            "monthly" -> "$year-M${cal.get(java.util.Calendar.MONTH)}"
            "yearly" -> "$year"
            else -> "$year-D${cal.get(java.util.Calendar.DAY_OF_YEAR)}"
        }
    }

    fun dismissHabitForToday(habitId: String) {
        dismissHabitForCurrentPeriod(habitId, "daily")
    }

    fun dismissHabitForCurrentPeriod(habitId: String, frequency: String) {
        val periodKey = getHabitPeriodKey(frequency)
        _dismissedHabitKeys.value = _dismissedHabitKeys.value + "${habitId}_${periodKey}"
        _dismissedHabitIdsToday.value = _dismissedHabitIdsToday.value + habitId
    }

    fun isHabitDismissedForCurrentPeriod(habitId: String, frequency: String): Boolean {
        val periodKey = getHabitPeriodKey(frequency)
        return _dismissedHabitKeys.value.contains("${habitId}_${periodKey}")
    }

    private val _dismissedTaskIdsToday = MutableStateFlow<Set<String>>(emptySet())
    val dismissedTaskIdsToday: StateFlow<Set<String>> = _dismissedTaskIdsToday.asStateFlow()
    fun dismissTaskForToday(taskId: String) {
        _dismissedTaskIdsToday.value = _dismissedTaskIdsToday.value + taskId
    }

    fun populateDefaultNetWorthItemsIfEmpty() {
        val user = _sessionUser.value ?: return
        val prefs = getSharedPrefs()
        if (prefs.getBoolean("net_worth_defaults_populated", false)) {
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val existingList = repository.getNetWorthItems(user.id)
            if (existingList.isEmpty()) {
                val defaults = listOf(
                    NetWorthItemEntity("nw-def-cash", user.id, "Cash / Current Income", "asset", 10000.0),
                    NetWorthItemEntity("nw-def-ssa", user.id, "Simple Savings in Account", "asset", 50000.0),
                    NetWorthItemEntity("nw-def-mf", user.id, "Mutual Funds", "asset", 25000.0),
                    NetWorthItemEntity("nw-def-stocks", user.id, "Stocks", "asset", 15000.0),
                    NetWorthItemEntity("nw-def-ppf", user.id, "PPF", "asset", 0.0),
                    NetWorthItemEntity("nw-def-fd", user.id, "FD", "asset", 0.0),
                    NetWorthItemEntity("nw-def-rd", user.id, "RD", "asset", 0.0),
                    NetWorthItemEntity("nw-def-nps", user.id, "NPS", "asset", 0.0),
                    NetWorthItemEntity("nw-def-epf", user.id, "EPF", "asset", 0.0),
                    NetWorthItemEntity("nw-def-others", user.id, "Others", "asset", 0.0),
                    NetWorthItemEntity("nw-def-loan", user.id, "Home Loan", "loan", 100000.0),
                    NetWorthItemEntity("nw-def-cc", user.id, "Credit Card Outstanding", "liability", 5000.0)
                )
                defaults.forEach { repository.insertNetWorthItem(it) }
                prefs.edit().putBoolean("net_worth_defaults_populated", true).apply()
                triggerFakeSync()
            }
        }
    }

    // --- Water Log Actions ---
    fun adjustWaterLog(glassesDelta: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val user = _sessionUser.value ?: allUsers.value.firstOrNull()
            val userId = user?.id ?: "user-default-syed"
            val today = TrackWiseUtils.getTodayString()
            val currentLog = repository.getWaterLogForDate(userId, today)
            
            if (currentLog == null) {
                val initGlasses = max(0, glassesDelta)
                repository.insertWaterLog(
                    WaterLogEntity(
                        id = "${userId}_$today",
                        userId = userId,
                        date = today,
                        glasses = initGlasses,
                        goal = user?.waterGoalGlasses ?: 8
                    )
                )
            } else {
                val newGlasses = max(0, currentLog.glasses + glassesDelta)
                repository.insertWaterLog(currentLog.copy(glasses = newGlasses))
            }
            if (glassesDelta > 0) {
                recordDailyPillar(userId, "health")
            }
            triggerFakeSync()
        }
    }

    fun updateHealthGoals(heightCm: Double?, waterGoalGlasses: Int?) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val safeWaterGoal = waterGoalGlasses?.coerceIn(1, 30) ?: user.waterGoalGlasses
            val safeHeight = heightCm?.takeIf { it in 50.0..260.0 } ?: user.heightCm
            val updatedUser = user.copy(
                heightCm = safeHeight,
                waterGoalGlasses = safeWaterGoal
            )
            repository.updateUserProfile(updatedUser)
            _sessionUser.value = updatedUser

            if (safeHeight != null) {
                val existingProfile = repository.getUserProfile(user.id) ?: UserProfileEntity(userId = user.id)
                val formattedHeight = if (safeHeight % 1.0 == 0.0) "${safeHeight.toInt()} cm" else String.format(Locale.US, "%.1f cm", safeHeight)
                repository.insertUserProfile(existingProfile.copy(height = formattedHeight))
            }

            val today = TrackWiseUtils.getTodayString()
            val todayWater = repository.getWaterLogForDate(user.id, today)
            if (todayWater != null && todayWater.goal != safeWaterGoal) {
                repository.insertWaterLog(todayWater.copy(goal = safeWaterGoal))
            }
            _successMessage.value = "Health goals updated."
            triggerFakeSync()
        }
    }

    // --- Weight Log Actions ---
    fun logWeight(weight: Double, notes: String?, date: String? = null) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val finalDate = date ?: TrackWiseUtils.getTodayString()
            
            // Limit to one entry per day
            val isDuplicate = weightEntries.value.any { it.date == finalDate }
            if (isDuplicate) {
                _authError.value = "Only one weight entry is allowed per day!"
                return@launch
            }

            val time = SimpleDateFormat("hh:mm a", Locale.US).format(Date())
            val entry = WeightEntryEntity(
                id = "weight-${System.currentTimeMillis()}",
                userId = user.id,
                date = finalDate,
                time = time,
                weightKg = weight,
                notes = notes
            )
            repository.insertWeightEntry(entry)
            recordDailyPillar(user.id, "health")
            triggerFakeSync()
        }
    }

    fun deleteWeightEntry(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteWeightEntry(id)
            triggerFakeSync()
        }
    }

    // --- Vital Log Actions ---
    fun logVital(type: String, value: String, context: String?, notes: String?, date: String? = null, time: String? = null) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val finalDate = date ?: TrackWiseUtils.getTodayString()
            val finalTime = time ?: SimpleDateFormat("hh:mm a", Locale.US).format(Date())
            val entry = VitalReadingEntity(
                id = "vital-${System.currentTimeMillis()}",
                userId = user.id,
                type = type,
                date = finalDate,
                time = finalTime,
                value = value,
                context = context,
                notes = notes
            )
            repository.insertVitalReading(entry)
            recordDailyPillar(user.id, "health")
            triggerFakeSync()
        }
    }

    fun deleteVitalReading(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteVitalReading(id)
            triggerFakeSync()
        }
    }

    // --- Exercise Log Actions ---
    fun logExercise(type: String, duration: Int, completed: Boolean, notes: String?, date: String? = null) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val finalDate = date ?: TrackWiseUtils.getTodayString()
            val time = SimpleDateFormat("hh:mm a", Locale.US).format(Date())
            val entry = ExerciseLogEntity(
                id = "exercise-${System.currentTimeMillis()}",
                userId = user.id,
                date = finalDate,
                time = time,
                exerciseType = type,
                durationMinutes = duration,
                completed = completed,
                notes = notes
            )
            repository.insertExerciseLog(entry)
            recordDailyPillar(user.id, "health")
            triggerFakeSync()
        }
    }

    fun deleteExerciseLog(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteExerciseLog(id)
            triggerFakeSync()
        }
    }

    // --- Health Issue Log Actions ---
    fun logHealthIssue(issueId: String, issueName: String, severity: String, notes: String?, date: String? = null) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val finalDate = date ?: TrackWiseUtils.getTodayString()
            val time = SimpleDateFormat("hh:mm a", Locale.US).format(Date())
            val entry = HealthIssueLogEntity(
                id = "issue-${System.currentTimeMillis()}",
                userId = user.id,
                date = finalDate,
                time = time,
                issueId = issueId,
                issueName = issueName,
                severity = severity,
                notes = notes,
                resolved = false
            )
            repository.insertHealthIssueLog(entry)
            triggerFakeSync()
        }
    }

    fun toggleHealthIssueResolved(issue: HealthIssueLogEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = issue.copy(resolved = !issue.resolved)
            repository.insertHealthIssueLog(updated)
            triggerFakeSync()
        }
    }

    fun deleteHealthIssueLog(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteHealthIssueLog(id)
            triggerFakeSync()
        }
    }

    // --- Friend Actions ---
    fun addFriend(email: String) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _authError.value = null
            try {
                repository.addFriend(user.id, email)
                _successMessage.value = "Friend added successfully."
                triggerFakeSync()
            } catch (e: Exception) {
                _authError.value = e.message ?: "Failed to add friend."
            }
        }
    }

    fun removeFriend(friendUserId: String) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteFriend(user.id, friendUserId)
            triggerFakeSync()
        }
    }

    fun getAllUsersFlow(): Flow<List<UserEntity>> = repository.getAllUsersFlow()

    // --- Alarm Actions ---
    fun addAlarm(hour: Int, minute: Int, label: String, repeatDays: List<String>) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val alarmId = "alarm-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(4)}"
            val alarm = AlarmEntity(
                id = alarmId,
                userId = user.id,
                label = label.ifBlank { "Alarm" },
                hour = hour,
                minute = minute,
                isEnabled = true,
                repeatDaysJson = TrackWiseUtils.serializeStringList(repeatDays)
            )
            repository.insertAlarm(alarm)
            com.example.receiver.NotificationSchedulerHelper.scheduleAlarmReminder(
                getApplication<Application>().applicationContext,
                alarm
            )
            triggerFakeSync()
        }
    }

    fun toggleAlarm(alarm: AlarmEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = alarm.copy(isEnabled = !alarm.isEnabled, snoozeCount = 0)
            repository.insertAlarm(updated)
            val ctx = getApplication<Application>().applicationContext
            if (updated.isEnabled) {
                com.example.receiver.NotificationSchedulerHelper.clearDedupKeysWithPrefix(ctx, "alarm-${updated.id}-")
                com.example.receiver.NotificationSchedulerHelper.scheduleAlarmReminder(ctx, updated)
            } else {
                com.example.receiver.NotificationSchedulerHelper.cancelAlarmReminder(ctx, updated.id)
            }
            triggerFakeSync()
        }
    }

    fun deleteAlarm(alarmId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            com.example.receiver.NotificationSchedulerHelper.cancelAlarmReminder(
                getApplication<Application>().applicationContext,
                alarmId
            )
            repository.deleteAlarm(alarmId)
            triggerFakeSync()
        }
    }

    fun snoozeAlarm(alarm: AlarmEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            // Add 5 minutes to snooze
            var newMin = alarm.minute + 5
            var newHour = alarm.hour
            if (newMin >= 60) {
                newMin -= 60
                newHour = (newHour + 1) % 24
            }
            val updated = alarm.copy(
                hour = newHour,
                minute = newMin,
                snoozeCount = alarm.snoozeCount + 1
            )
            repository.insertAlarm(updated)
            val ctx = getApplication<Application>().applicationContext
            com.example.receiver.NotificationSchedulerHelper.clearDedupKeysWithPrefix(ctx, "alarm-${updated.id}-")
            com.example.receiver.NotificationSchedulerHelper.scheduleAlarmReminder(ctx, updated)
            triggerFakeSync()
        }
    }

    fun dismissAlarm(alarm: AlarmEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = alarm.copy(snoozeCount = 0)
            repository.insertAlarm(updated)
            val ctx = getApplication<Application>().applicationContext
            if (updated.isEnabled) {
                com.example.receiver.NotificationSchedulerHelper.scheduleAlarmReminder(ctx, updated)
            } else {
                com.example.receiver.NotificationSchedulerHelper.cancelAlarmReminder(ctx, updated.id)
            }
            triggerFakeSync()
        }
    }

    // --- Fake Sync Utility ---
    fun triggerFakeSync() {
        _isSyncing.value = false
        _syncMessage.value = "Auto-saved offline data"
        updateAppWidget()
    }

    // --- Sleep Tracker Actions ---
    fun addSleepLog(hoursSlept: Double, startTime: String, endTime: String, notes: String? = null, date: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val user = _sessionUser.value
            val userId = user?.id ?: "user-default-syed"
            val finalDate = date ?: TrackWiseUtils.getTodayString()
            
            val existing = sleepLogs.value.firstOrNull { it.date == finalDate }
            if (existing != null) {
                val updatedLog = existing.copy(
                    hoursSlept = hoursSlept,
                    startTime = startTime,
                    endTime = endTime,
                    notes = notes
                )
                repository.insertSleepLog(updatedLog)
                _successMessage.value = "Sleep entry updated for $finalDate."
            } else {
                val log = SleepLogEntity(
                    id = "sleep-${System.currentTimeMillis()}",
                    userId = userId,
                    date = finalDate,
                    hoursSlept = hoursSlept,
                    startTime = startTime,
                    endTime = endTime,
                    notes = notes
                )
                repository.insertSleepLog(log)
                _successMessage.value = "Sleep logged successfully."
            }
            recordDailyPillar(userId, "health")
            triggerFakeSync()
        }
    }

    fun deleteSleepLog(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteSleepLog(id)
            triggerFakeSync()
        }
    }

    // --- User Profile Actions ---
    fun saveDetailedProfile(profile: UserProfileEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertUserProfile(profile)
            _sessionUser.value?.let { user ->
                val updatedUser = user.copy(
                    religion = profile.religion,
                    gender = profile.gender,
                    dob = profile.dob,
                    phone = profile.mobileNumber,
                    fullName = "${profile.firstName} ${profile.lastName}".trim()
                )
                repository.updateUserProfile(updatedUser)
                _sessionUser.value = updatedUser
            }
            _successMessage.value = "Detailed profile saved successfully."
            triggerFakeSync()
        }
    }

    // --- Sound & Vibration Selection Actions ---
    private var isAlarmPlaying = false

    fun triggerLightVibration() {
        try {
            val context = getApplication<Application>().applicationContext
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
            }
            if (vibrator.hasVibrator()) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    vibrator.vibrate(android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_CLICK))
                } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    vibrator.vibrate(android.os.VibrationEffect.createOneShot(20L, 35))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(20L)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun triggerVibrationPattern(pattern: LongArray) {
        try {
            val context = getApplication<Application>().applicationContext
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
            }
            if (vibrator.hasVibrator()) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    vibrator.vibrate(android.os.VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(pattern, -1)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun scaleHapticDuration(ms: Long): Long = when (_hapticPreset.value) {
        "light" -> (ms * 0.55).toLong().coerceAtLeast(10L)
        "strong" -> (ms * 1.6).toLong().coerceAtMost(260L)
        else -> ms
    }

    fun setHapticPreset(preset: String) {
        val safe = preset.lowercase(Locale.ROOT).takeIf { it in listOf("light", "balanced", "strong") } ?: "balanced"
        _hapticPreset.value = safe
        val context = getApplication<Application>().applicationContext
        val prefs = context.getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        prefs.edit().putString("haptic_preset", safe).apply()
        if (_vibrationEnabled.value) {
            triggerVibrationPattern(
                longArrayOf(0, scaleHapticDuration(35), 40, scaleHapticDuration(55))
            )
        }
        com.example.receiver.ReminderReceiver.ensureAllNotificationChannels(context)
    }

    fun setAmoledDarkEnabled(enabled: Boolean) {
        _amoledDarkEnabled.value = enabled
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean("amoled_dark_enabled", enabled).apply()
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        _dynamicColorEnabled.value = enabled
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean("dynamic_color_enabled", enabled).apply()
    }

    fun setDefaultTaskPriority(priority: String) {
        val safe = priority.lowercase(Locale.ROOT).takeIf { it in listOf("low", "medium", "high") } ?: "medium"
        _defaultTaskPriority.value = safe
        getSharedPrefs().edit().putString("default_task_priority", safe).apply()
    }

    fun setUse24HourTime(enabled: Boolean) {
        _use24HourTime.value = enabled
        getSharedPrefs().edit().putBoolean("use_24_hour_time", enabled).apply()
    }

    fun setWeekStartDay(day: String) {
        val safe = day.takeIf { it in listOf("Monday", "Sunday", "Saturday") } ?: "Monday"
        _weekStartDay.value = safe
        getSharedPrefs().edit().putString("week_start_day", safe).apply()
    }

    fun triggerTaskCompletionVibration() {
        if (_vibrationEnabled.value && _vibrateOnTaskCompletion.value) {
            triggerVibrationPattern(longArrayOf(0, scaleHapticDuration(30), 40, scaleHapticDuration(50)))
        }
    }

    fun triggerSwipeVibration() {
        if (_vibrationEnabled.value && _vibrateOnSwipe.value) {
            if (_hapticPreset.value == "strong") {
                triggerVibrationPattern(longArrayOf(0, 45))
            } else {
                triggerLightVibration()
            }
        }
    }

    fun triggerNotificationVibration() {
        if (_vibrationEnabled.value && _vibrateOnNotification.value) {
            triggerVibrationPattern(longArrayOf(0, scaleHapticDuration(50), 40, scaleHapticDuration(60)))
        }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        _vibrationEnabled.value = enabled
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean("vibration_enabled", enabled).apply()
        if (enabled) triggerLightVibration()
    }

    fun setVibrateOnTaskCompletion(enabled: Boolean) {
        _vibrateOnTaskCompletion.value = enabled
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean("vibrate_on_task_completion", enabled).apply()
        if (enabled) triggerTaskCompletionVibration()
    }

    fun setVibrateOnSwipe(enabled: Boolean) {
        _vibrateOnSwipe.value = enabled
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean("vibrate_on_swipe", enabled).apply()
        if (enabled) triggerSwipeVibration()
    }

    fun setVibrateOnNotification(enabled: Boolean) {
        _vibrateOnNotification.value = enabled
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean("vibrate_on_notification", enabled).apply()
        if (enabled) triggerNotificationVibration()
    }

    private var currentMediaPlayer: android.media.MediaPlayer? = null
    private var alarmMediaPlayer: android.media.MediaPlayer? = null
    private val completionSoundPlayer by lazy { com.example.utils.SoundPreviewController(getApplication()) }

    private fun getSoundResourceId(sound: String): Int? {
        return com.example.utils.SoundStudioLibrary.getRawResId(sound)
    }

    fun playRawSound(resourceId: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                currentMediaPlayer?.stop()
                currentMediaPlayer?.release()
            } catch (e: Exception) {}
            try {
                val context = getApplication<Application>()
                currentMediaPlayer = android.media.MediaPlayer.create(context, resourceId).apply {
                    start()
                    setOnCompletionListener { mp ->
                        mp.release()
                        if (currentMediaPlayer == mp) {
                            currentMediaPlayer = null
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun playTaskCompletionSound() {
        triggerTaskCompletionVibration()
        val sound = _taskSound.value
        if (sound.equals("None", ignoreCase = true)) return
        completionSoundPlayer.play(sound, isAlarmStream = false)
    }

    fun playAlarmSound() {
        val sound = _alarmSound.value
        isAlarmPlaying = true
        val context = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                alarmMediaPlayer?.stop()
                alarmMediaPlayer?.release()
            } catch (e: Exception) {}
            try {
                val uri = com.example.utils.SoundStudioLibrary.resolveNotificationSoundUri(context, sound, isAlarm = true)
                    ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
                alarmMediaPlayer = android.media.MediaPlayer().apply {
                    setDataSource(context, uri)
                    isLooping = true
                    prepare()
                    start()
                }
            } catch (e: Exception) {
                try {
                    alarmMediaPlayer = android.media.MediaPlayer.create(context, com.example.R.raw.i_phone)?.apply {
                        isLooping = true
                        start()
                    }
                } catch (_: Exception) {}
            }
        }
    }

    fun stopAlarmSound() {
        isAlarmPlaying = false
        try {
            alarmMediaPlayer?.stop()
            alarmMediaPlayer?.release()
            alarmMediaPlayer = null
        } catch (e: Exception) {}
    }

    fun setChannelSound(
        channel: com.example.utils.SoundChannel,
        soundValue: String,
        customLabel: String = "",
        playPreview: Boolean = false
    ) {
        val context = getApplication<Application>().applicationContext
        val prefs = context.getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        when (channel) {
            com.example.utils.SoundChannel.ALARM -> {
                _alarmSound.value = soundValue
                _alarmSoundLabel.value = customLabel
            }
            com.example.utils.SoundChannel.MEDICATION -> {
                _medSound.value = soundValue
                _medSoundLabel.value = customLabel
            }
            com.example.utils.SoundChannel.REMINDER -> {
                _reminderSound.value = soundValue
                _reminderSoundLabel.value = customLabel
            }
            com.example.utils.SoundChannel.COMPLETION -> {
                _taskSound.value = soundValue
                _taskSoundLabel.value = customLabel
            }
        }
        prefs.edit()
            .putString(channel.prefSoundKey, soundValue)
            .putString(channel.prefLabelKey, customLabel)
            .apply()
        if (channel != com.example.utils.SoundChannel.COMPLETION) {
            com.example.receiver.ReminderReceiver.ensureAllNotificationChannels(context)
        }
        if (playPreview && !soundValue.equals("None", ignoreCase = true)) {
            completionSoundPlayer.play(
                toneValue = soundValue,
                isAlarmStream = (channel == com.example.utils.SoundChannel.ALARM)
            )
        }
    }

    fun setTaskSound(sound: String) {
        setChannelSound(com.example.utils.SoundChannel.COMPLETION, sound, playPreview = true)
    }

    fun setAlarmSound(sound: String) {
        setChannelSound(com.example.utils.SoundChannel.ALARM, sound, playPreview = true)
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        _quietHoursEnabled.value = enabled
        getSharedPrefs().edit().putBoolean(com.example.receiver.ReminderReceiver.PREF_QUIET_HOURS_ENABLED, enabled).apply()
    }

    fun setQuietHoursStart(time24: String) {
        val normalized = com.example.receiver.ReminderReceiver.parseTo24HourTime(time24) ?: return
        _quietHoursStart.value = normalized
        getSharedPrefs().edit().putString(com.example.receiver.ReminderReceiver.PREF_QUIET_HOURS_START, normalized).apply()
    }

    fun setQuietHoursEnd(time24: String) {
        val normalized = com.example.receiver.ReminderReceiver.parseTo24HourTime(time24) ?: return
        _quietHoursEnd.value = normalized
        getSharedPrefs().edit().putString(com.example.receiver.ReminderReceiver.PREF_QUIET_HOURS_END, normalized).apply()
    }

    fun setQuietHoursAllowMeds(allow: Boolean) {
        _quietHoursAllowMeds.value = allow
        getSharedPrefs().edit().putBoolean(com.example.receiver.ReminderReceiver.PREF_QUIET_HOURS_ALLOW_MEDS, allow).apply()
    }

    fun setNotificationSnoozeMinutes(minutes: Int) {
        val safe = minutes.coerceIn(5, 60)
        _notificationSnoozeMinutes.value = safe
        getSharedPrefs().edit().putInt(com.example.receiver.ReminderReceiver.PREF_SNOOZE_MINUTES, safe).apply()
    }

    fun sendTestNotification() {
        val context = getApplication<Application>().applicationContext
        val posted = com.example.receiver.ReminderReceiver.sendTestNotification(context)
        if (posted) {
            _successMessage.value = "Test notification sent! Check your notification shade."
        } else {
            _authError.value = "Unable to post notification. Please enable Notification permission in system settings."
        }
    }

    fun sendDelayedBackgroundTestAlarm() {
        val context = getApplication<Application>().applicationContext
        val scheduled = com.example.receiver.NotificationSchedulerHelper.scheduleDelayedTestAlarm(context, 5)
        if (scheduled) {
            _successMessage.value = "5-second background alarm scheduled! You can lock your phone or leave the app to verify delivery."
        } else {
            _authError.value = "Could not schedule background test alarm."
        }
    }

    fun refreshNotificationHealth() {
        val context = getApplication<Application>().applicationContext
        viewModelScope.launch(Dispatchers.IO) {
            val (total, bySection) = com.example.receiver.ReminderReceiver.rescheduleAllActiveRemindersDetailed(context)
            _notificationHealth.value = com.example.receiver.NotificationSchedulerHelper.inspectNotificationHealth(
                context = context,
                scheduledTotal = total,
                sectionSummary = bySection
            )
            _hydrationReminderConfig.value = com.example.receiver.NotificationSchedulerHelper.loadHydrationConfig(context)
        }
    }

    fun rescheduleAllNotificationsNow() {
        val context = getApplication<Application>().applicationContext
        viewModelScope.launch(Dispatchers.IO) {
            com.example.receiver.ReminderReceiver.ensureAllNotificationChannels(context)
            com.example.receiver.ReminderReceiver.scheduleBackgroundReminderAlarm(context)
            com.example.receiver.ReminderReceiver.scheduleMidnightClearAlarm(context)
            val (total, bySection) = com.example.receiver.ReminderReceiver.rescheduleAllActiveRemindersDetailed(context)
            com.example.receiver.ReminderReceiver.checkAndTriggerNotifications(context)
            _notificationHealth.value = com.example.receiver.NotificationSchedulerHelper.inspectNotificationHealth(
                context = context,
                scheduledTotal = total,
                sectionSummary = bySection
            )
            _successMessage.value = "Synced $total active alarms & reminders across all sections."
        }
    }

    fun updateHydrationReminderConfig(
        enabled: Boolean,
        intervalMinutes: Int = _hydrationReminderConfig.value.intervalMinutes,
        startTime: String = _hydrationReminderConfig.value.startTime,
        endTime: String = _hydrationReminderConfig.value.endTime
    ) {
        val context = getApplication<Application>().applicationContext
        val newConfig = com.example.receiver.HydrationReminderConfig(
            enabled = enabled,
            intervalMinutes = intervalMinutes.coerceIn(15, 240),
            startTime = startTime,
            endTime = endTime
        )
        com.example.receiver.NotificationSchedulerHelper.saveHydrationConfig(context, newConfig)
        _hydrationReminderConfig.value = newConfig
        val user = _sessionUser.value
        if (user != null) {
            viewModelScope.launch(Dispatchers.IO) {
                val todayStr = TrackWiseUtils.getTodayString().take(10)
                val existing = repository.getWaterLogForDate(user.id, todayStr)
                val updated = if (existing != null) {
                    existing.copy(
                        remindersEnabled = newConfig.enabled,
                        reminderIntervalMinutes = newConfig.intervalMinutes
                    )
                } else {
                    WaterLogEntity(
                        id = "${user.id}_$todayStr",
                        userId = user.id,
                        date = todayStr,
                        glasses = 0,
                        goal = user.waterGoalGlasses.coerceIn(1, 30),
                        remindersEnabled = newConfig.enabled,
                        reminderIntervalMinutes = newConfig.intervalMinutes
                    )
                }
                repository.insertWaterLog(updated)
            }
        }
        _successMessage.value = if (enabled) {
            "Hydration reminders active every ${newConfig.intervalMinutes}m (${newConfig.startTime}–${newConfig.endTime})."
        } else {
            "Hydration reminders paused."
        }
        refreshNotificationHealth()
    }

    // --- Different Theme Accent Action ---
    fun setAppThemeSelection(themeName: String) {
        _appThemeSelection.value = themeName
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        prefs.edit().putString("saved_theme_accent", themeName).apply()
        updateAppWidget()
    }

    fun setAppBgType(type: String) {
        _appBgType.value = type
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        prefs.edit().putString("app_bg_type", type).apply()
    }

    fun setAppBgColor(colorName: String) {
        _appBgColor.value = colorName
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        prefs.edit().putString("app_bg_color", colorName).apply()
    }

    fun setAppBgGradient(gradientName: String) {
        _appBgGradient.value = gradientName
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        prefs.edit().putString("app_bg_gradient", gradientName).apply()
    }

    fun setAppBgImage(imageUrl: String) {
        _appBgImage.value = imageUrl
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        prefs.edit().putString("app_bg_image", imageUrl).apply()
    }

    fun setAppBgCustomUri(uriStr: String) {
        _appBgCustomUri.value = uriStr
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        prefs.edit().putString("app_bg_custom_uri", uriStr).apply()
    }

    // --- Account Management ---
    fun deleteAccount() {
        _sessionUser.value = null
        _settingsPanelOpen.value = false
        
        // Clear persisted session
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        prefs.edit().remove("saved_user_id").apply()
        
        _successMessage.value = "Account deleted successfully."
    }

    fun clearAllData() {
        val user = _sessionUser.value ?: return
        _settingsPanelOpen.value = false
        
        // Reset in-memory state
        _customFolders.value = emptyList()
        _customTags.value = emptyList()
        _deletedFolders.value = emptyList()
        _selectedTaskFolder.value = null
        _selectedTaskTag.value = null
        _badHabits.value = emptyList()
        saveBadHabitsList(emptyList())
        _notifications.value = emptyList()

        // Clear preferences
        val prefs = getSharedPrefs()
        prefs.edit()
            .remove("custom_folders_list")
            .remove("custom_tags_list")
            .remove("deleted_folders_set")
            .remove("bad_habits_list_v1")
            .remove("bottom_bar_tab_ids_v1")
            .putBoolean("net_worth_defaults_populated", true)
            .apply()

        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.clearUserData(user.id)
                viewModelScope.launch(Dispatchers.Main) {
                    _successMessage.value = "All data, net worth logs, finance logs, habit runways, and detailed records cleared! Account remains active."
                }
                updateAppWidget()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun updateTask(task: TaskEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val effectiveRemTime = task.reminderTime?.takeIf { it.isNotBlank() } ?: task.dueTime?.takeIf { it.isNotBlank() }
            val taskToSave = if (!effectiveRemTime.isNullOrBlank() && !task.remindMe) {
                task.copy(
                    remindMe = true,
                    reminderTime = effectiveRemTime,
                    reminderDate = task.reminderDate?.takeIf { it.isNotBlank() } ?: "On the day (At time of event)"
                )
            } else if (effectiveRemTime.isNullOrBlank() && task.remindMe) {
                task.copy(remindMe = false, reminderTime = null, reminderDate = null)
            } else {
                task
            }
            repository.insertTask(taskToSave)
            val context = getApplication<Application>().applicationContext
            com.example.receiver.NotificationSchedulerHelper.clearDedupKeysWithPrefix(context, "task-${taskToSave.id}-")
            if (taskToSave.remindMe && !taskToSave.completed && !taskToSave.notes.contains("[ARCHIVED]")) {
                com.example.receiver.ReminderReceiver.scheduleTaskReminder(context, taskToSave)
            } else {
                com.example.receiver.ReminderReceiver.cancelTaskReminder(context, taskToSave.id)
            }
            triggerFakeSync()
        }
    }

    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertHabit(habit)
            if (_activeDetailHabit.value?.id == habit.id) {
                _activeDetailHabit.value = habit
            }
            if (habit.remindMe && !habit.reminderTime.isNullOrBlank()) {
                try {
                    val context = getApplication<android.app.Application>().applicationContext
                    val notifiedPrefs = context.getSharedPreferences("notified_reminders", android.content.Context.MODE_PRIVATE)
                    val todayStr = TrackWiseUtils.getTodayString()
                    val rDate = habit.reminderDate?.take(10) ?: todayStr
                    val currentTimeStr = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date())
                    val timesList = habit.reminderTime.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    val editor = notifiedPrefs.edit()
                    timesList.forEach { timeItem ->
                        val rTime24 = com.example.receiver.ReminderReceiver.parseTo24HourTime(timeItem)
                        if (rDate == todayStr && rTime24 != null && rTime24 <= currentTimeStr) {
                            val key = "habit-${habit.id}-$rDate-$rTime24"
                            editor.putBoolean(key, true)
                        }
                    }
                    editor.apply()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            com.example.receiver.ReminderReceiver.scheduleHabitReminder(
                getApplication<Application>().applicationContext,
                habit
            )
            triggerFakeSync()
        }
    }

    fun pauseHabit(habit: HabitEntity, startDate: String, durationDays: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val todayStr = TrackWiseUtils.getTodayString()
            val updatedNotes = TrackWiseUtils.withHabitPaused(
                notes = habit.notes,
                startDate = startDate,
                durationDays = durationDays,
                todayStr = todayStr
            )
            val days = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
            val draftHabit = habit.copy(notes = updatedNotes)
            val protectedStreak = TrackWiseUtils.calculateHabitStreak(draftHabit, days, todayStr)
            val updatedHabit = draftHabit.copy(
                streak = protectedStreak,
                maxStreak = maxOf(habit.maxStreak, protectedStreak)
            )
            repository.insertHabit(updatedHabit)
            if (_activeDetailHabit.value?.id == updatedHabit.id) {
                _activeDetailHabit.value = updatedHabit
            }

            // Dismiss any active mobile reminder notifications for this habit today if paused today
            if (TrackWiseUtils.isHabitPausedOnDate(updatedHabit, todayStr) && !updatedHabit.reminderTime.isNullOrBlank()) {
                try {
                    val context = getApplication<android.app.Application>().applicationContext
                    val notifManager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                    val timesList = updatedHabit.reminderTime.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    timesList.forEach { timeItem ->
                        val rTime24 = com.example.receiver.ReminderReceiver.parseTo24HourTime(timeItem)
                        if (rTime24 != null) {
                            val key = "habit-${updatedHabit.id}-$todayStr-$rTime24"
                            notifManager.cancel(key.hashCode())
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            triggerFakeSync()
        }
    }

    fun resumeHabit(habit: HabitEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val todayStr = TrackWiseUtils.getTodayString()
            val wasPaused = TrackWiseUtils.isHabitPausedOnDate(habit, todayStr)
            val updatedNotes = TrackWiseUtils.withHabitResumed(
                notes = habit.notes,
                todayStr = todayStr
            )
            val days = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
            val draftHabit = habit.copy(notes = updatedNotes)
            val recalculatedStreak = TrackWiseUtils.calculateHabitStreak(draftHabit, days, todayStr)
            val updatedHabit = draftHabit.copy(
                streak = recalculatedStreak,
                maxStreak = maxOf(habit.maxStreak, recalculatedStreak)
            )
            repository.insertHabit(updatedHabit)
            if (wasPaused) {
                recordMindfulResume(habit.userId)
            }
            if (_activeDetailHabit.value?.id == updatedHabit.id) {
                _activeDetailHabit.value = updatedHabit
            }

            // Prevent stale reminders from earlier today from bursting on early resume, while allowing future ones today
            if (updatedHabit.remindMe && !updatedHabit.reminderTime.isNullOrBlank()) {
                try {
                    val context = getApplication<android.app.Application>().applicationContext
                    val notifiedPrefs = context.getSharedPreferences("notified_reminders", android.content.Context.MODE_PRIVATE)
                    val currentTimeStr = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date())
                    val timesList = updatedHabit.reminderTime.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    val editor = notifiedPrefs.edit()
                    timesList.forEach { timeItem ->
                        val rTime24 = com.example.receiver.ReminderReceiver.parseTo24HourTime(timeItem)
                        if (rTime24 != null && rTime24 <= currentTimeStr) {
                            val key = "habit-${updatedHabit.id}-$todayStr-$rTime24"
                            editor.putBoolean(key, true)
                        }
                    }
                    editor.apply()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            triggerFakeSync()
        }
    }

    fun updateWishItem(item: WishItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertWishItem(item)
            val ctx = getApplication<Application>().applicationContext
            com.example.receiver.NotificationSchedulerHelper.clearDedupKeysWithPrefix(ctx, "wish-${item.id}-")
            com.example.receiver.NotificationSchedulerHelper.scheduleWishlistReminder(ctx, item)
            triggerFakeSync()
        }
    }

    fun insertStockTrade(trade: com.example.data.StockTradeEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertStockTrade(trade)
            val ctx = getApplication<Application>().applicationContext
            com.example.receiver.NotificationSchedulerHelper.rescheduleStockAlertsForTrades(ctx, listOf(trade))
            recordDailyPillar(trade.userId, "finance")
            triggerFakeSync()
        }
    }

    fun deleteStockTrade(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteStockTrade(id)
            triggerFakeSync()
        }
    }

    fun updateGroceryItem(item: GroceryItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertGroceryItem(item)
            triggerFakeSync()
        }
    }

    fun updateTabletReminder(reminder: TabletReminderEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertTabletReminder(reminder)
            val ctx = getApplication<Application>().applicationContext
            com.example.receiver.NotificationSchedulerHelper.clearDedupKeysWithPrefix(ctx, "tablet-${reminder.id}-")
            com.example.receiver.ReminderReceiver.scheduleMedicineReminder(ctx, reminder)
            triggerFakeSync()
        }
    }

    fun updateWeightEntry(entry: WeightEntryEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertWeightEntry(entry)
            triggerFakeSync()
        }
    }

    fun updateVitalReading(reading: VitalReadingEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertVitalReading(reading)
            triggerFakeSync()
        }
    }

    fun updateExerciseLog(log: ExerciseLogEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertExerciseLog(log)
            triggerFakeSync()
        }
    }

    fun updateHealthIssueLog(log: HealthIssueLogEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertHealthIssueLog(log)
            triggerFakeSync()
        }
    }

    fun updateSleepLog(log: SleepLogEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertSleepLog(log)
            triggerFakeSync()
        }
    }

    fun updateFinanceLog(log: FinanceLogEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertFinanceLog(log)
            triggerFakeSync()
        }
    }

    // --- Alarm Update Action ---
    fun updateAlarm(id: String, hour: Int, minute: Int, label: String, repeatDays: List<String>) {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val alarm = AlarmEntity(
                id = id,
                userId = user.id,
                label = label.ifBlank { "Alarm" },
                hour = hour,
                minute = minute,
                isEnabled = true,
                repeatDaysJson = TrackWiseUtils.serializeStringList(repeatDays)
            )
            repository.insertAlarm(alarm)
            val ctx = getApplication<Application>().applicationContext
            com.example.receiver.NotificationSchedulerHelper.clearDedupKeysWithPrefix(ctx, "alarm-${alarm.id}-")
            com.example.receiver.NotificationSchedulerHelper.scheduleAlarmReminder(ctx, alarm)
            triggerFakeSync()
            addNotification("Alarm Edited", "Alarm '${alarm.label}' was successfully updated.")
        }
    }

    private fun encodeUriToBase64IfNeeded(uriStr: String?): String? {
        if (uriStr.isNullOrBlank()) return null
        if (uriStr.startsWith("data:image/") || uriStr.startsWith("http://") || uriStr.startsWith("https://") || uriStr.startsWith("preset_")) {
            return uriStr
        }
        return try {
            val context = getApplication<Application>()
            val uri = android.net.Uri.parse(uriStr)
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: if (java.io.File(uriStr).exists()) java.io.FileInputStream(java.io.File(uriStr)) else null
            inputStream?.use { stream ->
                val bytes = stream.readBytes()
                if (bytes.isNotEmpty() && bytes.size < 15 * 1024 * 1024) {
                    "data:image/png;base64," + android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                } else uriStr
            } ?: uriStr
        } catch (e: Exception) {
            uriStr
        }
    }

    private fun decodeBase64ToImageFileIfNeeded(dataStr: String?): String? {
        if (dataStr.isNullOrBlank()) return null
        if (dataStr.startsWith("data:image/")) {
            return try {
                val context = getApplication<Application>()
                val commaIdx = dataStr.indexOf(",")
                if (commaIdx != -1) {
                    val base64Str = dataStr.substring(commaIdx + 1)
                    val bytes = android.util.Base64.decode(base64Str, android.util.Base64.DEFAULT)
                    val dir = java.io.File(context.filesDir, "backed_up_images")
                    if (!dir.exists()) dir.mkdirs()
                    val file = java.io.File(dir, "img_${java.util.UUID.randomUUID()}.png")
                    file.writeBytes(bytes)
                    android.net.Uri.fromFile(file).toString()
                } else dataStr
            } catch (e: Exception) {
                dataStr
            }
        }
        return dataStr
    }

    // --- Settings Panels Actions ---
    suspend fun generateBackupJsonString(user: UserEntity): String {
        val rootJson = org.json.JSONObject()
        rootJson.put("version", 2)
        
        // App Preferences & Customizations
        val prefsJson = org.json.JSONObject()
        prefsJson.put("saved_theme_mode", _themeMode.value)
        prefsJson.put("saved_theme_accent", _appThemeSelection.value)
        prefsJson.put("amoled_dark_enabled", _amoledDarkEnabled.value)
        prefsJson.put("dynamic_color_enabled", _dynamicColorEnabled.value)
        prefsJson.put("app_font_size", _appFontSize.value)
        prefsJson.put("app_font_style", _appFontStyle.value)
        prefsJson.put("app_bg_type", _appBgType.value)
        prefsJson.put("app_bg_color", _appBgColor.value)
        prefsJson.put("app_bg_gradient", _appBgGradient.value)
        prefsJson.put("app_bg_image", _appBgImage.value)
        prefsJson.put("app_bg_custom_uri", encodeUriToBase64IfNeeded(_appBgCustomUri.value) ?: "")
        prefsJson.put("profile_image_uri", encodeUriToBase64IfNeeded(_profileImageUri.value) ?: "")
        prefsJson.put("auto_backup_frequency", _autoBackupFrequency.value)
        prefsJson.put("custom_folders_list", _customFolders.value.joinToString(","))
        prefsJson.put("custom_tags_list", _customTags.value.joinToString(","))
        prefsJson.put("bottom_bar_tab_ids", _bottomBarTabIds.value.joinToString(","))
        prefsJson.put("deleted_folders_set", _deletedFolders.value.joinToString(","))
        prefsJson.put("deleted_tags_list", _deletedTags.value.joinToString(","))
        prefsJson.put("task_sound", _taskSound.value)
        prefsJson.put("task_sound_label", _taskSoundLabel.value)
        prefsJson.put("alarm_sound", _alarmSound.value)
        prefsJson.put("alarm_sound_label", _alarmSoundLabel.value)
        prefsJson.put("med_sound", _medSound.value)
        prefsJson.put("med_sound_label", _medSoundLabel.value)
        prefsJson.put("reminder_sound", _reminderSound.value)
        prefsJson.put("reminder_sound_label", _reminderSoundLabel.value)
        prefsJson.put("haptic_preset", _hapticPreset.value)
        prefsJson.put("default_task_priority", _defaultTaskPriority.value)
        prefsJson.put("use_24_hour_time", _use24HourTime.value)
        prefsJson.put("week_start_day", _weekStartDay.value)
        prefsJson.put("vibration_enabled", _vibrationEnabled.value)
        prefsJson.put("vibrate_on_task_completion", _vibrateOnTaskCompletion.value)
        prefsJson.put("vibrate_on_swipe", _vibrateOnSwipe.value)
        prefsJson.put("vibrate_on_notification", _vibrateOnNotification.value)
        prefsJson.put("quiet_hours_enabled", _quietHoursEnabled.value)
        prefsJson.put("quiet_hours_start", _quietHoursStart.value)
        prefsJson.put("quiet_hours_end", _quietHoursEnd.value)
        prefsJson.put("quiet_hours_allow_meds", _quietHoursAllowMeds.value)
        prefsJson.put("notification_snooze_minutes", _notificationSnoozeMinutes.value)
        val sessionPrefs = getApplication<Application>().getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)
        prefsJson.put("bad_habits_json_v2", sessionPrefs.getString("bad_habits_json_v2", "") ?: "")
        prefsJson.put("pinned_finance_log_ids", _pinnedFinanceLogIds.value.joinToString(","))
        prefsJson.put("pinned_health_log_ids", _pinnedHealthLogIds.value.joinToString(","))
        rootJson.put("appPreferences", prefsJson)

        // User info
        val userJson = org.json.JSONObject()
        userJson.put("id", user.id)
        userJson.put("email", user.email)
        userJson.put("fullName", user.fullName)
        userJson.put("dob", user.dob ?: "")
        userJson.put("gender", user.gender ?: "")
        userJson.put("heightCm", user.heightCm ?: 0.0)
        userJson.put("weightKg", user.weightKg ?: 0.0)
        userJson.put("phone", user.phone ?: "")
        userJson.put("addressLine1", user.addressLine1 ?: "")
        userJson.put("addressLine2", user.addressLine2 ?: "")
        userJson.put("city", user.city ?: "")
        userJson.put("state", user.state ?: "")
        userJson.put("zipCode", user.zipCode ?: "")
        userJson.put("bloodType", user.bloodType ?: "")
        userJson.put("waterGoalGlasses", user.waterGoalGlasses)
        userJson.put("enabledConditions", user.enabledConditions)
        userJson.put("religion", user.religion ?: "")
        rootJson.put("user", userJson)
        
        // Tasks
        val tasksArray = org.json.JSONArray()
        repository.getTasksFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("title", item.title)
            obj.put("description", item.description)
            obj.put("completed", item.completed)
            obj.put("deadline", item.deadline)
            obj.put("priority", item.priority)
            obj.put("project", item.project)
            obj.put("points", item.points)
            obj.put("subtasksJson", item.subtasksJson)
            obj.put("reminderTime", item.reminderTime ?: "")
            obj.put("repeatType", item.repeatType)
            obj.put("customRepeatValue", item.customRepeatValue)
            obj.put("customRepeatUnit", item.customRepeatUnit)
            obj.put("customRepeatDaysOfWeek", item.customRepeatDaysOfWeek ?: "")
            obj.put("startDate", item.startDate ?: "")
            obj.put("endDate", item.endDate ?: "")
            obj.put("notes", item.notes)
            obj.put("remindMe", item.remindMe)
            obj.put("reminderDate", item.reminderDate ?: "")
            obj.put("dueTime", item.dueTime ?: "")
            obj.put("completedAt", item.completedAt ?: "")
            tasksArray.put(obj)
        }
        rootJson.put("tasks", tasksArray)
        
        // Habits
        val habitsArray = org.json.JSONArray()
        repository.getHabitsFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("name", item.name)
            obj.put("daysCompletedJson", item.daysCompletedJson)
            obj.put("frequency", item.frequency)
            obj.put("category", item.category)
            obj.put("streak", item.streak)
            obj.put("maxStreak", item.maxStreak)
            obj.put("badgesEarnedJson", item.badgesEarnedJson)
            obj.put("createdAt", item.createdAt)
            obj.put("isMultipleTimesPerDay", item.isMultipleTimesPerDay)
            obj.put("multipleTimesTarget", item.multipleTimesTarget)
            obj.put("isTimeBound", item.isTimeBound)
            obj.put("timeBoundDuration", item.timeBoundDuration ?: "")
            obj.put("repeatType", item.repeatType)
            obj.put("customRepeatValue", item.customRepeatValue)
            obj.put("customRepeatUnit", item.customRepeatUnit)
            obj.put("customRepeatDaysOfWeek", item.customRepeatDaysOfWeek ?: "")
            obj.put("startDate", item.startDate ?: "")
            obj.put("endDate", item.endDate ?: "")
            obj.put("notes", item.notes)
            obj.put("remindMe", item.remindMe)
            obj.put("reminderDate", item.reminderDate ?: "")
            obj.put("reminderTime", item.reminderTime ?: "")
            obj.put("dueTime", item.dueTime ?: "")
            obj.put("icon", encodeUriToBase64IfNeeded(item.icon) ?: "😊")
            obj.put("quote", item.quote)
            obj.put("goalType", item.goalType)
            obj.put("goalDays", item.goalDays)
            obj.put("section", item.section)
            obj.put("autoPopup", item.autoPopup)
            obj.put("backgroundImage", encodeUriToBase64IfNeeded(item.backgroundImage) ?: "window")
            habitsArray.put(obj)
        }
        rootJson.put("habits", habitsArray)

        // Alarms
        val alarmsArray = org.json.JSONArray()
        repository.getAlarmsFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("label", item.label)
            obj.put("hour", item.hour)
            obj.put("minute", item.minute)
            obj.put("isEnabled", item.isEnabled)
            obj.put("repeatDaysJson", item.repeatDaysJson)
            obj.put("snoozeCount", item.snoozeCount)
            alarmsArray.put(obj)
        }
        rootJson.put("alarms", alarmsArray)

        // Water Logs
        val waterArray = org.json.JSONArray()
        repository.getWaterLogsFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("date", item.date)
            obj.put("glasses", item.glasses)
            obj.put("goal", item.goal)
            obj.put("remindersEnabled", item.remindersEnabled)
            obj.put("reminderIntervalMinutes", item.reminderIntervalMinutes)
            waterArray.put(obj)
        }
        rootJson.put("waterLogs", waterArray)

        // Vital Readings
        val vitalsArray = org.json.JSONArray()
        repository.getVitalsFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("type", item.type)
            obj.put("date", item.date)
            obj.put("time", item.time ?: "")
            obj.put("value", item.value)
            obj.put("context", item.context ?: "")
            obj.put("notes", item.notes ?: "")
            vitalsArray.put(obj)
        }
        rootJson.put("vitalReadings", vitalsArray)

        // Weight Entries
        val weightArray = org.json.JSONArray()
        repository.getWeightEntriesFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("date", item.date)
            obj.put("time", item.time ?: "")
            obj.put("weightKg", item.weightKg)
            obj.put("notes", item.notes ?: "")
            weightArray.put(obj)
        }
        rootJson.put("weightEntries", weightArray)

        // Sleep Logs
        val sleepArray = org.json.JSONArray()
        repository.getSleepLogsFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("date", item.date)
            obj.put("hoursSlept", item.hoursSlept)
            obj.put("startTime", item.startTime)
            obj.put("endTime", item.endTime)
            obj.put("notes", item.notes ?: "")
            sleepArray.put(obj)
        }
        rootJson.put("sleepLogs", sleepArray)

        // Profile
        repository.getUserProfileFlow(user.id).first()?.let { prof ->
            val obj = org.json.JSONObject()
            obj.put("userId", prof.userId)
            obj.put("firstName", prof.firstName)
            obj.put("middleName", prof.middleName)
            obj.put("lastName", prof.lastName)
            obj.put("dob", prof.dob)
            obj.put("gender", prof.gender)
            obj.put("maritalStatus", prof.maritalStatus)
            obj.put("nationality", prof.nationality)
            obj.put("nationalId", prof.nationalId)
            obj.put("bloodGroup", prof.bloodGroup)
            obj.put("residentialStreet", prof.residentialStreet)
            obj.put("residentialCity", prof.residentialCity)
            obj.put("residentialState", prof.residentialState)
            obj.put("residentialZip", prof.residentialZip)
            obj.put("residentialCountry", prof.residentialCountry)
            obj.put("permanentStreet", prof.permanentStreet)
            obj.put("permanentCity", prof.permanentCity)
            obj.put("permanentState", prof.permanentState)
            obj.put("permanentZip", prof.permanentZip)
            obj.put("permanentCountry", prof.permanentCountry)
            obj.put("permanentIsSame", prof.permanentIsSame)
            obj.put("mobileNumber", prof.mobileNumber)
            obj.put("alternatePhone", prof.alternatePhone)
            obj.put("emailAddress", prof.emailAddress)
            obj.put("emergencyName", prof.emergencyName)
            obj.put("emergencyRelationship", prof.emergencyRelationship)
            obj.put("emergencyPhone", prof.emergencyPhone)
            obj.put("alternateEmergencyPhone", prof.alternateEmergencyPhone)
            obj.put("height", prof.height)
            obj.put("weight", prof.weight)
            obj.put("primaryDoctor", prof.primaryDoctor)
            obj.put("medicalConditions", prof.medicalConditions)
            obj.put("currentMedications", prof.currentMedications)
            obj.put("allergies", prof.allergies)
            obj.put("dietaryRestrictions", prof.dietaryRestrictions)
            obj.put("vitalsHeight", prof.vitalsHeight)
            obj.put("vitalsWeight", prof.vitalsWeight)
            obj.put("vitalsBloodPressure", prof.vitalsBloodPressure)
            obj.put("vitalsHeartRate", prof.vitalsHeartRate)
            obj.put("vitalsBloodGroup", prof.vitalsBloodGroup)
            obj.put("religion", prof.religion)
            obj.put("financeDailyTarget", prof.financeDailyTarget)
            rootJson.put("profile", obj)
        }

        // Birthdays / Occasions
        val birthdaysArray = org.json.JSONArray()
        repository.getBirthdaysFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("name", item.name)
            obj.put("date", item.date)
            obj.put("giftIdea", item.giftIdea ?: "")
            obj.put("category", item.category)
            obj.put("remindMe", item.remindMe)
            obj.put("reminderDate", item.reminderDate ?: "")
            obj.put("reminderTime", item.reminderTime ?: "")
            obj.put("isPinned", item.isPinned)
            obj.put("customBgImage", encodeUriToBase64IfNeeded(item.customBgImage) ?: "")
            obj.put("customTextColor", item.customTextColor ?: "")
            obj.put("customFontStyle", item.customFontStyle ?: "")
            obj.put("reminderOptions", item.reminderOptions ?: "")
            obj.put("repeatPattern", item.repeatPattern ?: "")
            obj.put("countingMode", item.countingMode ?: "")
            obj.put("customIcon", item.customIcon ?: "")
            birthdaysArray.put(obj)
        }
        rootJson.put("birthdays", birthdaysArray)

        // Notebooks
        val notebooksArray = org.json.JSONArray()
        repository.getNotebooksFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("title", item.title)
            obj.put("coverPreset", item.coverPreset)
            obj.put("coverColor", item.coverColor)
            obj.put("customCoverUri", encodeUriToBase64IfNeeded(item.customCoverUri) ?: "")
            obj.put("createdAt", item.createdAt)
            obj.put("updatedAt", item.updatedAt)
            notebooksArray.put(obj)
        }
        rootJson.put("notebooks", notebooksArray)

        // Notes
        val notesArray = org.json.JSONArray()
        repository.getAllNotesFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("notebookId", item.notebookId)
            obj.put("title", item.title)
            obj.put("content", item.content)
            obj.put("cardColor", item.cardColor)
            obj.put("createdAt", item.createdAt)
            obj.put("updatedAt", item.updatedAt)
            obj.put("reminderDate", item.reminderDate ?: "")
            obj.put("reminderTime", item.reminderTime ?: "")
            obj.put("isPinned", item.isPinned)
            notesArray.put(obj)
        }
        rootJson.put("notes", notesArray)

        // Wishlist
        val wishlistArray = org.json.JSONArray()
        repository.getWishlistFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("title", item.title)
            obj.put("price", item.price)
            obj.put("link", item.link ?: "")
            obj.put("priority", item.priority)
            obj.put("purchased", item.purchased)
            obj.put("remindMe", item.remindMe)
            obj.put("reminderDate", item.reminderDate ?: "")
            obj.put("reminderTime", item.reminderTime ?: "")
            wishlistArray.put(obj)
        }
        rootJson.put("wishlist", wishlistArray)

        // Grocery Items
        val groceryArray = org.json.JSONArray()
        repository.getGroceryItemsFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("name", item.name)
            obj.put("quantity", item.quantity)
            obj.put("completed", item.completed)
            obj.put("category", item.category)
            obj.put("price", item.price ?: 0.0)
            obj.put("priceUnit", item.priceUnit ?: "")
            obj.put("numericQuantity", item.numericQuantity ?: 0.0)
            groceryArray.put(obj)
        }
        rootJson.put("groceryItems", groceryArray)

        // Streak History
        val streakHistoryArray = org.json.JSONArray()
        repository.getStreakHistoryFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("date", item.date)
            obj.put("score", item.score)
            streakHistoryArray.put(obj)
        }
        rootJson.put("streakHistory", streakHistoryArray)

        // Exercise Logs
        val exerciseArray = org.json.JSONArray()
        repository.getExerciseLogsFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("date", item.date)
            obj.put("time", item.time ?: "")
            obj.put("exerciseType", item.exerciseType)
            obj.put("durationMinutes", item.durationMinutes)
            obj.put("completed", item.completed)
            obj.put("notes", item.notes ?: "")
            exerciseArray.put(obj)
        }
        rootJson.put("exerciseLogs", exerciseArray)

        // Health Issue Logs
        val healthIssueArray = org.json.JSONArray()
        repository.getHealthIssueLogsFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("date", item.date)
            obj.put("time", item.time ?: "")
            obj.put("issueId", item.issueId)
            obj.put("issueName", item.issueName)
            obj.put("severity", item.severity)
            obj.put("notes", item.notes ?: "")
            obj.put("resolved", item.resolved)
            healthIssueArray.put(obj)
        }
        rootJson.put("healthIssueLogs", healthIssueArray)

        // Tablet Reminders
        val tabletArray = org.json.JSONArray()
        repository.getTabletRemindersFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("tabletName", item.tabletName)
            obj.put("dosage", item.dosage)
            obj.put("timeOfDay", item.timeOfDay)
            obj.put("scheduleType", item.scheduleType)
            obj.put("completedDatesJson", item.completedDatesJson)
            obj.put("notes", item.notes ?: "")
            tabletArray.put(obj)
        }
        rootJson.put("tabletReminders", tabletArray)

        // Period Cycles
        val periodArray = org.json.JSONArray()
        repository.getPeriodCyclesFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("startDate", item.startDate)
            obj.put("durationDays", item.durationDays)
            obj.put("cycleLengthDays", item.cycleLengthDays)
            obj.put("symptoms", item.symptoms)
            obj.put("notes", item.notes ?: "")
            periodArray.put(obj)
        }
        rootJson.put("periodCycles", periodArray)

        // Finance Logs
        val financeArray = org.json.JSONArray()
        repository.getFinanceLogsFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("date", item.date)
            obj.put("type", item.type)
            obj.put("category", item.category)
            obj.put("title", item.title)
            obj.put("amount", item.amount)
            obj.put("notes", item.notes ?: "")
            obj.put("spendSource", item.spendSource ?: "")
            financeArray.put(obj)
        }
        rootJson.put("financeLogs", financeArray)

        // Net Worth Items
        val netWorthArray = org.json.JSONArray()
        repository.getNetWorthItemsFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("name", item.name)
            obj.put("type", item.type)
            obj.put("amount", item.amount)
            netWorthArray.put(obj)
        }
        rootJson.put("netWorthItems", netWorthArray)

        // Friends
        val friendsArray = org.json.JSONArray()
        repository.getFriendsFlow(user.id).first().forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("id", item.id)
            obj.put("friendUserId", item.friendUserId)
            obj.put("displayName", item.displayName)
            obj.put("addedAt", item.addedAt)
            friendsArray.put(obj)
        }
        rootJson.put("friends", friendsArray)

        // Bad Habits
        val badHabitsArray = org.json.JSONArray()
        _badHabits.value.forEach { bh ->
            val obj = org.json.JSONObject()
            obj.put("id", bh.id)
            obj.put("name", bh.name)
            obj.put("avoidType", bh.avoidType)
            obj.put("reminderTime", bh.reminderTime)
            val tagsArr = org.json.JSONArray()
            bh.tags.forEach { t -> tagsArr.put(t) }
            obj.put("tags", tagsArr)
            obj.put("priority", bh.priority)
            obj.put("isRecurring", bh.isRecurring)
            obj.put("eventDate", bh.eventDate)
            obj.put("costType", bh.costType)
            obj.put("costValue", bh.costValue)
            val logsArr = org.json.JSONArray()
            bh.logs.forEach { l -> logsArr.put(l) }
            obj.put("logs", logsArr)
            badHabitsArray.put(obj)
        }
        rootJson.put("badHabits", badHabitsArray)

        // Stock Market Trades Backup
        val stockTradesArray = org.json.JSONArray()
        try {
            repository.getStockTradesFlow(user.id).first().forEach { item ->
                val obj = org.json.JSONObject()
                obj.put("id", item.id)
                obj.put("stockName", item.stockName)
                obj.put("quantity", item.quantity)
                obj.put("profit", item.profit)
                obj.put("loss", item.loss)
                obj.put("taxAmount", item.taxAmount)
                obj.put("netProfit", item.netProfit)
                obj.put("date", item.date)
                obj.put("trancheId", item.trancheId)
                obj.put("exchange", item.exchange)
                obj.put("buyPrice", item.buyPrice)
                obj.put("targetGainPercent", item.targetGainPercent)
                obj.put("stopLossPercent", item.stopLossPercent)
                obj.put("dematSettlementTime", item.dematSettlementTime)
                obj.put("eligibleSellTime", item.eligibleSellTime)
                obj.put("isClosed", item.isClosed)
                obj.put("sellPrice", item.sellPrice ?: org.json.JSONObject.NULL)
                obj.put("sellDate", item.sellDate ?: org.json.JSONObject.NULL)
                obj.put("exitReason", item.exitReason ?: org.json.JSONObject.NULL)
                obj.put("deductions", item.deductions ?: org.json.JSONObject.NULL)
                obj.put("fundsSettledTime", item.fundsSettledTime ?: org.json.JSONObject.NULL)
                obj.put("netRealizedPnL", item.netRealizedPnL ?: org.json.JSONObject.NULL)
                obj.put("isFundsSettled", item.isFundsSettled)
                stockTradesArray.put(obj)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        rootJson.put("stockTrades", stockTradesArray)

        try {
            rootJson.put("historicalLogs", generateHistoricalLogsJsonArray(user.id))
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Seerah Guide Bookmarks and Event Notes
        try {
            val seerahPrefs = getApplication<Application>().getSharedPreferences("seerah_preferences", android.content.Context.MODE_PRIVATE)
            val seerahJson = org.json.JSONObject()
            val bookmarksArr = org.json.JSONArray()
            val bookmarksSet = seerahPrefs.getStringSet("seerah_bookmarks", emptySet()) ?: emptySet()
            bookmarksSet.forEach { bookmarksArr.put(it) }
            seerahJson.put("bookmarks", bookmarksArr)

            val notesObj = org.json.JSONObject()
            seerahPrefs.all.forEach { (key, value) ->
                if (key.startsWith("note_") && value is String) {
                    notesObj.put(key, value)
                }
            }
            seerahJson.put("notes", notesObj)
            rootJson.put("seerahPreferences", seerahJson)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Tasbih Zikars & Progress (v2)
        try {
            val appCtx = getApplication<Application>().applicationContext
            rootJson.put("tasbihZikars", com.example.data.TasbihZikarStore.exportToJsonObject(appCtx))
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Custom Finance Categories (v2)
        try {
            val appCtx = getApplication<Application>().applicationContext
            rootJson.put("financeCategories", com.example.data.FinanceCategoryDefaults.exportToJsonObject(appCtx))
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Achievement Telemetry (v2)
        try {
            val sigPrefs = getSignalPrefs()
            val telJson = org.json.JSONObject().apply {
                put("early_bird", sigPrefs.getInt("early_bird_${user.id}", 0))
                put("night_owl", sigPrefs.getInt("night_owl_${user.id}", 0))
                put("midnight", sigPrefs.getInt("midnight_${user.id}", 0))
                put("dawn_devotee", sigPrefs.getInt("dawn_devotee_${user.id}", 0))
                put("comeback_3", sigPrefs.getInt("comeback_3_${user.id}", 0))
                put("comeback_7", sigPrefs.getInt("comeback_7_${user.id}", 0))
                put("mindful_resume", sigPrefs.getInt("mindful_resume_${user.id}", 0))
                put("focus_sessions", sigPrefs.getInt("focus_sessions_${user.id}", 0))
                put("focus_minutes", sigPrefs.getInt("focus_minutes_${user.id}", 0))
                put("late_night_notes", sigPrefs.getInt("late_night_notes_${user.id}", 0))
                put("tasbih_taps", sigPrefs.getInt("tasbih_taps_${user.id}", 0))
                put("tasbih_targets", sigPrefs.getInt("tasbih_targets_${user.id}", 0))
                put("best_daily_pillars", sigPrefs.getInt("best_daily_pillars_${user.id}", 0))
                put("same_day_income_savings", sigPrefs.getInt("same_day_income_savings_${user.id}", 0))
            }
            rootJson.put("achievementTelemetry", telJson)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return rootJson.toString(2)
    }

    suspend fun generateHistoricalLogsJsonArray(userId: String): org.json.JSONArray {
        val array = org.json.JSONArray()
        try {
            val tasks = repository.getTasksFlow(userId).first()
            val habits = repository.getHabitsFlow(userId).first()
            val badHabits = _badHabits.value
            val financeLogs = repository.getFinanceLogsFlow(userId).first()
            val sleepLogs = repository.getSleepLogsFlow(userId).first()
            val waterLogs = repository.getWaterLogsFlow(userId).first()
            val exerciseLogs = repository.getExerciseLogsFlow(userId).first()
            val weightEntries = repository.getWeightEntriesFlow(userId).first()
            val vitalReadings = repository.getVitalsFlow(userId).first()
            val healthIssueLogs = repository.getHealthIssueLogsFlow(userId).first()
            val tabletReminders = repository.getTabletRemindersFlow(userId).first()
            val notes = repository.getAllNotesFlow(userId).first()
            val birthdays = repository.getBirthdaysFlow(userId).first()
            val stockTrades = repository.getStockTradesFlow(userId).first()

            fun isRealDateLocal(ts: String?): Boolean {
                if (ts.isNullOrBlank()) return false
                val cleaned = ts.trim().uppercase()
                if (cleaned == "N/A" || cleaned == "-" || cleaned == "PENDING" || cleaned == "PENDING COMPLETION" || cleaned == "NOT COMPLETED" || cleaned == "ACTIVE GOAL (NO COMPLETIONS YET)" || cleaned == "ACTIVE DEFENSE (NO SLIPS)") {
                    return false
                }
                return cleaned.any { it.isDigit() }
            }

            val list = mutableListOf<org.json.JSONObject>()

            tasks.forEach { task ->
                val dueStr = if (task.deadline.isNotBlank()) {
                    "${task.deadline}${if (!task.dueTime.isNullOrBlank()) " ${task.dueTime}" else if (!task.reminderTime.isNullOrBlank()) " ${task.reminderTime}" else ""}".trim()
                } else "N/A"
                val detailsStr = buildString {
                    append("Status: ${if (task.completed) "COMPLETED" else "PENDING"}")
                    if (task.completed && !task.completedAt.isNullOrBlank()) {
                        append(" | Completed At: ${task.completedAt}")
                    }
                    append(" | Priority: ${task.priority.uppercase()}")
                    append(" | Points: ${task.points}")
                    append(" | Project/Folder: ${task.project.ifBlank { "General" }}")
                    append(" | Deadline: ${task.deadline.ifBlank { "N/A" }}")
                    if (!task.dueTime.isNullOrBlank()) append(" | Due Time: ${task.dueTime}")
                    if (!task.startDate.isNullOrBlank()) append(" | Start Date: ${task.startDate}")
                    if (!task.endDate.isNullOrBlank()) append(" | End Date: ${task.endDate}")
                    append(" | Recurrence: ${task.repeatType}")
                    if (task.repeatType == "custom") {
                        append(" (Every ${task.customRepeatValue} ${task.customRepeatUnit}")
                        if (!task.customRepeatDaysOfWeek.isNullOrBlank()) append(" on ${task.customRepeatDaysOfWeek}")
                        append(")")
                    }
                    append(" | Remind Me: ${if (task.remindMe) "YES" else "NO"}")
                    if (!task.reminderDate.isNullOrBlank()) append(" (Date: ${task.reminderDate})")
                    if (!task.reminderTime.isNullOrBlank()) append(" (Time: ${task.reminderTime})")
                    if (task.description.isNotBlank()) append(" | Description: ${task.description}")
                    if (task.notes.isNotBlank()) append(" | Notes: ${task.notes}")
                }
                val obj = org.json.JSONObject()
                obj.put("dateTime", if (task.completed) (task.completedAt ?: "${task.deadline} 00:00:00") else "Pending Completion")
                obj.put("activityName", task.title)
                obj.put("type", "Task")
                obj.put("dueDateTime", dueStr)
                obj.put("folderName", task.project.ifBlank { "General" })
                obj.put("streak", "-")
                obj.put("habitBreakerCostType", "-")
                obj.put("details", detailsStr)
                obj.put("sortTimestamp", if (task.completed) (task.completedAt ?: "${task.deadline} 00:00:00") else "")
                list.add(obj)
            }

            habits.forEach { habit ->
                val completedDays = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
                val dueStr = if (!habit.reminderTime.isNullOrBlank()) "Daily ${habit.reminderTime}" else habit.frequency
                val habitDetails = buildString {
                    append("Category: ${habit.category.ifBlank { "Wellness" }}")
                    append(" | Frequency: ${habit.frequency}")
                    append(" | Streak: ${habit.streak} Days (Max: ${habit.maxStreak}d)")
                    append(" | Goal Type: ${habit.goalType}")
                    append(" | Goal Days: ${habit.goalDays}")
                    append(" | Created At: ${habit.createdAt}")
                }
                if (completedDays.isNotEmpty()) {
                    completedDays.forEach { dateStr ->
                        val obj = org.json.JSONObject()
                        obj.put("dateTime", "$dateStr${if (!habit.reminderTime.isNullOrBlank()) " ${habit.reminderTime}" else ""}".trim())
                        obj.put("activityName", "${habit.name} (Completed)")
                        obj.put("type", "Habit: Completion")
                        obj.put("dueDateTime", dueStr)
                        obj.put("folderName", habit.category.ifBlank { "Wellness" })
                        obj.put("streak", "${habit.streak} Days (Max: ${habit.maxStreak}d)")
                        obj.put("habitBreakerCostType", "-")
                        obj.put("details", habitDetails)
                        obj.put("sortTimestamp", dateStr)
                        list.add(obj)
                    }
                } else {
                    val obj = org.json.JSONObject()
                    obj.put("dateTime", "Active Goal (No completions yet)")
                    obj.put("activityName", habit.name)
                    obj.put("type", "Habit: Active Goal")
                    obj.put("dueDateTime", dueStr)
                    obj.put("folderName", habit.category.ifBlank { "Wellness" })
                    obj.put("streak", "${habit.streak} Days (Max: ${habit.maxStreak}d)")
                    obj.put("habitBreakerCostType", "-")
                    obj.put("details", habitDetails)
                    obj.put("sortTimestamp", "")
                    list.add(obj)
                }
            }

            badHabits.forEach { breaker ->
                val costStr = "${breaker.costType}${if (breaker.costValue.isNotBlank()) " (${breaker.costValue})" else ""}"
                val surveillanceDue = if (breaker.reminderTime.isNotBlank()) "Surveillance: ${breaker.reminderTime}" else "Continuous"
                val breakerDetails = buildString {
                    append("Avoid Type: ${breaker.avoidType.ifBlank { "Habit Breaker" }}")
                    append(" | Priority: ${breaker.priority.uppercase()}")
                    append(" | Cost: $costStr")
                }
                if (breaker.logs.isNotEmpty()) {
                    breaker.logs.forEach { timestamp ->
                        val obj = org.json.JSONObject()
                        obj.put("dateTime", timestamp)
                        obj.put("activityName", "${breaker.name} (Slip-Up)")
                        obj.put("type", "Habit Breaker: Slip-Up")
                        obj.put("dueDateTime", surveillanceDue)
                        obj.put("folderName", breaker.avoidType.ifBlank { "Habit Breaker" })
                        obj.put("streak", "Clean: 0 Days")
                        obj.put("habitBreakerCostType", costStr)
                        obj.put("details", breakerDetails)
                        obj.put("sortTimestamp", timestamp)
                        list.add(obj)
                    }
                }
                val obj = org.json.JSONObject()
                obj.put("dateTime", "Active Defense (No Slips)")
                obj.put("activityName", breaker.name)
                obj.put("type", "Habit Breaker: Defense")
                obj.put("dueDateTime", surveillanceDue)
                obj.put("folderName", breaker.avoidType.ifBlank { "Habit Breaker" })
                obj.put("streak", "Avoided: ${breaker.avoidCount} times")
                obj.put("habitBreakerCostType", costStr)
                obj.put("details", breakerDetails)
                obj.put("sortTimestamp", "")
                list.add(obj)
            }

            financeLogs.forEach { log ->
                val amountFormatted = String.format(java.util.Locale.getDefault(), "%.2f", log.amount)
                val obj = org.json.JSONObject()
                obj.put("dateTime", log.date)
                obj.put("activityName", log.title.ifBlank { log.category })
                obj.put("type", "Finance: ${log.type.uppercase()}")
                obj.put("dueDateTime", "N/A")
                obj.put("folderName", log.category)
                obj.put("streak", "-")
                obj.put("habitBreakerCostType", "-")
                obj.put("details", "Type: ${log.type.uppercase()} | Category: ${log.category} | Amount: ₹$amountFormatted | Account: ${log.spendSource ?: ""}")
                obj.put("sortTimestamp", log.date)
                list.add(obj)
            }

            sleepLogs.forEach {
                val obj = org.json.JSONObject()
                obj.put("dateTime", "${it.date} ${it.startTime}")
                obj.put("activityName", "Sleep Session")
                obj.put("type", "Health: Sleep")
                obj.put("dueDateTime", "Wake: ${it.endTime}")
                obj.put("folderName", "Sleep & Recovery")
                obj.put("streak", "-")
                obj.put("habitBreakerCostType", "-")
                obj.put("details", "Sleep Date: ${it.date} | Duration: ${it.hoursSlept} hrs (${it.startTime} - ${it.endTime})")
                obj.put("sortTimestamp", it.date)
                list.add(obj)
            }

            waterLogs.forEach {
                val pct = (it.glasses.toFloat() / it.goal.coerceAtLeast(1) * 100).toInt()
                val obj = org.json.JSONObject()
                obj.put("dateTime", it.date)
                obj.put("activityName", "Water Hydration")
                obj.put("type", "Health: Water")
                obj.put("dueDateTime", "Goal: ${it.goal} glasses")
                obj.put("folderName", "Hydration")
                obj.put("streak", "-")
                obj.put("habitBreakerCostType", "-")
                obj.put("details", "Hydration Date: ${it.date} | Glasses Drank: ${it.glasses} / ${it.goal} glasses ($pct%)")
                obj.put("sortTimestamp", it.date)
                list.add(obj)
            }

            exerciseLogs.forEach {
                val obj = org.json.JSONObject()
                obj.put("dateTime", "${it.date}${if (!it.time.isNullOrBlank()) " ${it.time}" else ""}".trim())
                obj.put("activityName", it.exerciseType)
                obj.put("type", "Health: Exercise")
                obj.put("dueDateTime", "N/A")
                obj.put("folderName", "Fitness")
                obj.put("streak", "-")
                obj.put("habitBreakerCostType", "-")
                obj.put("details", "Exercise Date: ${it.date} | Type: ${it.exerciseType} | Duration: ${it.durationMinutes} mins | Completed: ${it.completed}")
                obj.put("sortTimestamp", it.date)
                list.add(obj)
            }

            weightEntries.forEach {
                val obj = org.json.JSONObject()
                obj.put("dateTime", "${it.date}${if (!it.time.isNullOrBlank()) " ${it.time}" else ""}".trim())
                obj.put("activityName", "Weight Measurement")
                obj.put("type", "Health: Weight")
                obj.put("dueDateTime", "N/A")
                obj.put("folderName", "Body Metrics")
                obj.put("streak", "-")
                obj.put("habitBreakerCostType", "-")
                obj.put("details", "Measurement Date: ${it.date} | Weight: ${it.weightKg} kg")
                obj.put("sortTimestamp", it.date)
                list.add(obj)
            }

            vitalReadings.forEach {
                val obj = org.json.JSONObject()
                obj.put("dateTime", "${it.date}${if (!it.time.isNullOrBlank()) " ${it.time}" else ""}".trim())
                obj.put("activityName", "Vital: ${it.type.uppercase()}")
                obj.put("type", "Health: Vital")
                obj.put("dueDateTime", "N/A")
                obj.put("folderName", "Clinical Readings")
                obj.put("streak", "-")
                obj.put("habitBreakerCostType", "-")
                obj.put("details", "Reading Date: ${it.date} | Type: ${it.type} | Value: ${it.value}")
                obj.put("sortTimestamp", it.date)
                list.add(obj)
            }

            healthIssueLogs.forEach {
                val obj = org.json.JSONObject()
                obj.put("dateTime", "${it.date}${if (!it.time.isNullOrBlank()) " ${it.time}" else ""}".trim())
                obj.put("activityName", it.issueName)
                obj.put("type", "Health: Issue")
                obj.put("dueDateTime", "N/A")
                obj.put("folderName", "Symptom Journal")
                obj.put("streak", "-")
                obj.put("habitBreakerCostType", "-")
                obj.put("details", "Date: ${it.date} | Issue: ${it.issueName} | Severity: ${it.severity.uppercase()}")
                obj.put("sortTimestamp", it.date)
                list.add(obj)
            }

            tabletReminders.forEach {
                val obj = org.json.JSONObject()
                obj.put("dateTime", "Daily ${it.timeOfDay}")
                obj.put("activityName", it.tabletName)
                obj.put("type", "Health: Medication")
                obj.put("dueDateTime", it.timeOfDay)
                obj.put("folderName", "Medication Tracker")
                obj.put("streak", "-")
                obj.put("habitBreakerCostType", "-")
                obj.put("details", "Medication Name: ${it.tabletName} | Dosage: ${it.dosage}")
                obj.put("sortTimestamp", "")
                list.add(obj)
            }

            notes.forEach { note ->
                val obj = org.json.JSONObject()
                obj.put("dateTime", note.updatedAt.ifBlank { note.createdAt })
                obj.put("activityName", note.title.ifBlank { "Untitled Note" })
                obj.put("type", "Note")
                obj.put("dueDateTime", "N/A")
                obj.put("folderName", "Notes")
                obj.put("streak", "-")
                obj.put("habitBreakerCostType", "-")
                obj.put("details", "Title: ${note.title} | Content length: ${note.content.length} chars")
                obj.put("sortTimestamp", note.updatedAt.ifBlank { note.createdAt })
                list.add(obj)
            }

            birthdays.forEach { occ ->
                val dueStr = "${occ.date}${if (!occ.reminderTime.isNullOrBlank()) " ${occ.reminderTime}" else ""}".trim()
                val obj = org.json.JSONObject()
                obj.put("dateTime", occ.date)
                obj.put("activityName", occ.name)
                obj.put("type", "Occasion / Milestone")
                obj.put("dueDateTime", dueStr)
                obj.put("folderName", occ.category.ifBlank { "Occasions" })
                obj.put("streak", "-")
                obj.put("habitBreakerCostType", "-")
                obj.put("details", "Name: ${occ.name} | Date: ${occ.date} | Category: ${occ.category}")
                obj.put("sortTimestamp", occ.date)
                list.add(obj)
            }

            stockTrades.forEach { trade ->
                val typeStr = if (trade.netProfit >= 0) "PROFIT" else "LOSS"
                val amountStr = if (trade.profit > 0) "Profit: ₹${trade.profit}" else if (trade.loss > 0) "Loss: ₹${trade.loss}" else "No change"
                val detailsStr = "Stock: ${trade.stockName} | Quantity: ${trade.quantity} | Net P&L: ₹${trade.netProfit} ($amountStr | Tax: ₹${trade.taxAmount}) | Date: ${trade.date}"
                val obj = org.json.JSONObject()
                obj.put("dateTime", trade.date)
                obj.put("activityName", "${trade.stockName} (${typeStr})")
                obj.put("type", "Stock Trade")
                obj.put("dueDateTime", "N/A")
                obj.put("folderName", "Stock Market")
                obj.put("streak", "-")
                obj.put("habitBreakerCostType", "-")
                obj.put("details", detailsStr)
                obj.put("sortTimestamp", trade.date)
                list.add(obj)
            }

            val sortedList = list.sortedWith { a, b ->
                val aTimestamp = a.optString("sortTimestamp", "")
                val bTimestamp = b.optString("sortTimestamp", "")
                val aHasDate = isRealDateLocal(aTimestamp)
                val bHasDate = isRealDateLocal(bTimestamp)
                when {
                    aHasDate && bHasDate -> bTimestamp.compareTo(aTimestamp)
                    aHasDate && !bHasDate -> -1
                    !aHasDate && bHasDate -> 1
                    else -> a.optString("activityName", "").compareTo(b.optString("activityName", ""))
                }
            }

            sortedList.forEach { array.put(it) }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return array
    }

    fun exportData() {
        val user = _sessionUser.value
        if (user == null) {
            _authError.value = "You must be logged in to export data."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _isSyncing.value = true
                _syncMessage.value = "Exporting data..."
                
                val jsonStr = generateBackupJsonString(user)
                
                // Write to cache file
                val file = java.io.File(getApplication<Application>().cacheDir, "trackwise_backup.json")
                file.writeText(jsonStr)
                
                // Copy to Clipboard as fallback
                val clipboard = getApplication<Application>().getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                val clip = android.content.ClipData.newPlainText("TrackWise Backup JSON", jsonStr)
                clipboard.setPrimaryClip(clip)

                // Save to downloads directory as well for easy access
                try {
                    val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                    if (downloadsDir.exists() || downloadsDir.mkdirs()) {
                        val pubFile = java.io.File(downloadsDir, "trackwise_backup.json")
                        pubFile.writeText(jsonStr)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                _isSyncing.value = false
                _successMessage.value = "Backup JSON saved to Downloads and copied to Clipboard!"
                addNotification("Data Exported", "Successfully created trackwise_backup.json and copied to clipboard.")
                
                // Trigger Share Intent dynamically so they can easily save or copy it
                try {
                    val uri = androidx.core.content.FileProvider.getUriForFile(
                        getApplication(),
                        "${getApplication<Application>().packageName}.fileprovider",
                        file
                    )
                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = android.content.Intent.createChooser(intent, "Export TrackWise Backup")
                    chooser.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    getApplication<Application>().startActivity(chooser)
                } catch (e: Exception) {
                    // Fallback handled beautifully
                    e.printStackTrace()
                }
                
            } catch (e: Exception) {
                _isSyncing.value = false
                _authError.value = "Export failed: ${e.message}"
            }
        }
    }

    fun updateAutoBackupFrequency(freq: String) {
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        prefs.edit().putString("auto_backup_frequency", freq).apply()
        _autoBackupFrequency.value = freq
        
        if (freq != "none") {
            checkAndPerformAutoBackup()
        }
    }

    fun checkAndPerformAutoBackup() {
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        val freq = prefs.getString("auto_backup_frequency", "none") ?: "none"
        if (freq == "none") return

        val lastBackup = prefs.getLong("last_auto_backup_time", 0L)
        val now = System.currentTimeMillis()
        val elapsedMs = now - lastBackup

        val thresholdMs = when (freq) {
            "hourly" -> 60 * 60 * 1000L
            "daily" -> 24 * 60 * 60 * 1000L
            "weekly" -> 7 * 24 * 60 * 60 * 1000L
            else -> Long.MAX_VALUE
        }

        if (elapsedMs >= thresholdMs) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    viewModelScope.launch(Dispatchers.Main) {
                        showBackupOngoingNotification()
                    }
                    val user = _sessionUser.value ?: run {
                        viewModelScope.launch(Dispatchers.Main) {
                            dismissBackupOngoingAndShowCompleted("Backup failed: No active user session.")
                        }
                        return@launch
                    }
                    val jsonStr = generateBackupJsonString(user)

                    // Write to cache file
                    val cacheFile = java.io.File(getApplication<Application>().cacheDir, "trackwise_backup.json")
                    cacheFile.writeText(jsonStr)

                    // Save to Downloads folder as auto-backup
                    val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                    if (downloadsDir.exists() || downloadsDir.mkdirs()) {
                        val pubFile = java.io.File(downloadsDir, "trackwise_auto_backup.json")
                        pubFile.writeText(jsonStr)
                    }

                    var driveMsg = "Successfully completed local storage backup!"
                    // Auto-Backup to Google Drive if connected
                    if (googleDriveBackupHelper.isConnected()) {
                        val (driveSuccess, dMsg) = googleDriveBackupHelper.performGoogleDriveBackup(jsonStr)
                        driveMsg = dMsg
                        viewModelScope.launch(Dispatchers.Main) {
                            _googleDriveLastBackupStatus.value = driveMsg
                        }
                    }

                    prefs.edit().putLong("last_auto_backup_time", now).apply()
                    _lastAutoBackupTime.value = now
                    
                    viewModelScope.launch(Dispatchers.Main) {
                        dismissBackupOngoingAndShowCompleted(driveMsg)
                    }
                    addNotification("Auto Backup Created", "Successfully completed automated data export to local storage.")
                } catch (e: Exception) {
                    e.printStackTrace()
                    viewModelScope.launch(Dispatchers.Main) {
                        dismissBackupOngoingAndShowCompleted("Backup failed: ${e.message}")
                    }
                }
            }
        }
    }

    fun prepareBackupImport(jsonContent: String, sourceLabel: String = "Pasted JSON") {
        val user = _sessionUser.value
        if (user == null) {
            _authError.value = "You must be logged in to import data."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val result = parseBackupPreview(jsonContent, sourceLabel)
            result.onSuccess { preview ->
                _pendingImportPreview.value = preview
            }.onFailure { err ->
                _authError.value = err.message ?: "Unable to read backup file."
            }
        }
    }

    fun prepareLocalBackupImport() {
        val user = _sessionUser.value
        if (user == null) {
            _authError.value = "You must be logged in to import data."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val cacheFile = java.io.File(getApplication<Application>().cacheDir, "trackwise_backup.json")
                val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                val pubFile = java.io.File(downloadsDir, "trackwise_backup.json")
                val chosen = when {
                    cacheFile.exists() -> cacheFile to "Cached Auto-Backup"
                    pubFile.exists() -> pubFile to "Downloads Backup"
                    else -> null
                }
                if (chosen == null) {
                    _authError.value = "No backup file found in Cache or Downloads."
                    return@launch
                }
                val content = chosen.first.readText()
                val result = parseBackupPreview(content, chosen.second)
                result.onSuccess { preview ->
                    _pendingImportPreview.value = preview
                }.onFailure { err ->
                    _authError.value = err.message ?: "Local backup file is invalid."
                }
            } catch (e: Exception) {
                _authError.value = "Local import failed: ${e.message}"
            }
        }
    }

    fun prepareBackupImportFromUri(uri: android.net.Uri) {
        val user = _sessionUser.value
        if (user == null) {
            _authError.value = "You must be logged in to import data."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val contentResolver = getApplication<Application>().contentResolver
                val jsonContent = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (jsonContent.isNullOrBlank()) {
                    _authError.value = "Could not read empty or invalid backup file."
                    return@launch
                }
                val result = parseBackupPreview(jsonContent, "Selected JSON File")
                result.onSuccess { preview ->
                    _pendingImportPreview.value = preview
                }.onFailure { err ->
                    _authError.value = err.message ?: "Invalid backup file."
                }
            } catch (e: Exception) {
                _authError.value = "Failed to load backup: ${e.message}"
            }
        }
    }

    fun confirmPendingImport() {
        val preview = _pendingImportPreview.value ?: return
        _pendingImportPreview.value = null
        importData(preview.rawJson)
    }

    fun importData(jsonContent: String) {
        val user = _sessionUser.value
        if (user == null) {
            _authError.value = "You must be logged in to import data."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val appContext = getApplication<Application>().applicationContext
                _isSyncing.value = true
                _syncMessage.value = "Validating and restoring backup..."
                // Suppress celebration popups while bulk backup data is being restored
                suppressCelebrationsUntilMs = System.currentTimeMillis() + 8000L

                val rootJson = org.json.JSONObject(jsonContent)
                val backupVersion = rootJson.optSafeInt("version", 1)
                val isLegacyV1 = backupVersion <= 1
                val todayStr = TrackWiseUtils.getTodayString()

                // Validate JSON root before wiping local database
                val previewCheck = parseBackupPreview(jsonContent)
                if (previewCheck.isFailure) {
                    _isSyncing.value = false
                    _authError.value = previewCheck.exceptionOrNull()?.message ?: "Invalid backup JSON."
                    return@launch
                }

                // Clear old database data first so restored backup replaces cleanly
                repository.clearUserData(user.id)

                val sharedPrefs = appContext.getSharedPreferences("trackwise_session", android.content.Context.MODE_PRIVATE)

                // 1. Restore App Preferences (without triggering auto-backup mid-import!)
                rootJson.optJSONObject("appPreferences")?.let { prefsObj ->
                    prefsObj.optNullableString("saved_theme_mode")?.let { setThemeMode(it) }
                    prefsObj.optNullableString("saved_theme_accent")?.let { setAppThemeSelection(it) }
                    if (prefsObj.has("amoled_dark_enabled") && !prefsObj.isNull("amoled_dark_enabled")) {
                        setAmoledDarkEnabled(prefsObj.optBoolean("amoled_dark_enabled", false))
                    }
                    if (prefsObj.has("dynamic_color_enabled") && !prefsObj.isNull("dynamic_color_enabled")) {
                        setDynamicColorEnabled(prefsObj.optBoolean("dynamic_color_enabled", false))
                    }
                    prefsObj.optNullableString("app_font_size")?.let { setAppFontSize(it) }
                    prefsObj.optNullableString("app_font_style")?.let { setAppFontStyle(it) }
                    prefsObj.optNullableString("app_bg_type")?.let { setAppBgType(it) }
                    prefsObj.optNullableString("app_bg_color")?.let { setAppBgColor(it) }
                    prefsObj.optNullableString("app_bg_gradient")?.let { setAppBgGradient(it) }
                    prefsObj.optNullableString("app_bg_image")?.let { setAppBgImage(it) }
                    prefsObj.optNullableString("app_bg_custom_uri")?.let {
                        setAppBgCustomUri(decodeBase64ToImageFileIfNeeded(it) ?: "")
                    }
                    prefsObj.optNullableString("profile_image_uri")?.let {
                        setProfileImageUri(decodeBase64ToImageFileIfNeeded(it)?.ifBlank { null })
                    }
                    // Save auto_backup_frequency directly without firing checkAndPerformAutoBackup() mid-import
                    prefsObj.optNullableString("auto_backup_frequency")?.let { freq ->
                        sharedPrefs.edit().putString("auto_backup_frequency", freq).apply()
                        _autoBackupFrequency.value = freq
                    }
                    prefsObj.optNullableString("custom_folders_list")?.let { raw ->
                        val folders = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                        _customFolders.value = folders
                        sharedPrefs.edit().putString("custom_folders_list", folders.joinToString(",")).apply()
                    }
                    prefsObj.optNullableString("custom_tags_list")?.let { raw ->
                        val tags = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                        _customTags.value = tags
                        sharedPrefs.edit().putString("custom_tags_list", tags.joinToString(",")).apply()
                    }
                    prefsObj.optNullableString("bottom_bar_tab_ids")?.let { raw ->
                        val tabs = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        if (tabs.size in 2..4) {
                            setBottomBarTabs(tabs)
                        }
                    }
                    prefsObj.optNullableString("task_sound")?.let { sound ->
                        setChannelSound(
                            com.example.utils.SoundChannel.COMPLETION,
                            sound,
                            prefsObj.optNullableString("task_sound_label") ?: "",
                            playPreview = false
                        )
                    }
                    prefsObj.optNullableString("alarm_sound")?.let { sound ->
                        setChannelSound(
                            com.example.utils.SoundChannel.ALARM,
                            sound,
                            prefsObj.optNullableString("alarm_sound_label") ?: "",
                            playPreview = false
                        )
                    }
                    prefsObj.optNullableString("med_sound")?.let { sound ->
                        setChannelSound(
                            com.example.utils.SoundChannel.MEDICATION,
                            sound,
                            prefsObj.optNullableString("med_sound_label") ?: "",
                            playPreview = false
                        )
                    }
                    prefsObj.optNullableString("reminder_sound")?.let { sound ->
                        setChannelSound(
                            com.example.utils.SoundChannel.REMINDER,
                            sound,
                            prefsObj.optNullableString("reminder_sound_label") ?: "",
                            playPreview = false
                        )
                    }
                    prefsObj.optNullableString("haptic_preset")?.let { setHapticPreset(it) }
                    prefsObj.optNullableString("default_task_priority")?.let { setDefaultTaskPriority(it) }
                    if (prefsObj.has("use_24_hour_time") && !prefsObj.isNull("use_24_hour_time")) {
                        setUse24HourTime(prefsObj.optBoolean("use_24_hour_time", false))
                    }
                    prefsObj.optNullableString("week_start_day")?.let { setWeekStartDay(it) }
                    if (prefsObj.has("vibration_enabled") && !prefsObj.isNull("vibration_enabled")) {
                        setVibrationEnabled(prefsObj.optBoolean("vibration_enabled", true))
                    }
                    if (prefsObj.has("vibrate_on_task_completion") && !prefsObj.isNull("vibrate_on_task_completion")) {
                        setVibrateOnTaskCompletion(prefsObj.optBoolean("vibrate_on_task_completion", true))
                    }
                    if (prefsObj.has("vibrate_on_swipe") && !prefsObj.isNull("vibrate_on_swipe")) {
                        setVibrateOnSwipe(prefsObj.optBoolean("vibrate_on_swipe", true))
                    }
                    if (prefsObj.has("vibrate_on_notification") && !prefsObj.isNull("vibrate_on_notification")) {
                        setVibrateOnNotification(prefsObj.optBoolean("vibrate_on_notification", true))
                    }
                    if (prefsObj.has("quiet_hours_enabled") && !prefsObj.isNull("quiet_hours_enabled")) {
                        setQuietHoursEnabled(prefsObj.optBoolean("quiet_hours_enabled", false))
                    }
                    prefsObj.optNullableString("quiet_hours_start")?.let { setQuietHoursStart(it) }
                    prefsObj.optNullableString("quiet_hours_end")?.let { setQuietHoursEnd(it) }
                    if (prefsObj.has("quiet_hours_allow_meds") && !prefsObj.isNull("quiet_hours_allow_meds")) {
                        setQuietHoursAllowMeds(prefsObj.optBoolean("quiet_hours_allow_meds", true))
                    }
                    if (prefsObj.has("notification_snooze_minutes") && !prefsObj.isNull("notification_snooze_minutes")) {
                        setNotificationSnoozeMinutes(prefsObj.optSafeInt("notification_snooze_minutes", 10))
                    }

                    val editor = sharedPrefs.edit()
                    prefsObj.optNullableString("deleted_folders_set")?.let { folders ->
                        _deletedFolders.value = folders.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        editor.putString("deleted_folders_list", folders)
                    }
                    prefsObj.optNullableString("deleted_tags_list")?.let { tags ->
                        _deletedTags.value = tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        editor.putString("deleted_tags_list", tags)
                    }
                    prefsObj.optNullableString("bad_habits_json_v2")?.let { bh ->
                        editor.putString("bad_habits_json_v2", bh)
                    }
                    prefsObj.optNullableString("pinned_finance_log_ids")?.let { pinned ->
                        val list = pinned.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        _pinnedFinanceLogIds.value = list
                        editor.putString("pinned_finance_log_ids", pinned)
                    }
                    prefsObj.optNullableString("pinned_health_log_ids")?.let { pinned ->
                        val list = pinned.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        _pinnedHealthLogIds.value = list
                        editor.putString("pinned_health_log_ids", pinned)
                    }
                    editor.apply()
                    loadBadHabits()
                }

                // 2. Restore User Info (ignore 0.0 placeholder height/weight)
                var workingUser: UserEntity = user
                rootJson.optJSONObject("user")?.let { uObj ->
                    val importedHeight = uObj.optNullableDouble("heightCm")?.takeIf { it > 0.0 }
                    val importedWeight = uObj.optNullableDouble("weightKg")?.takeIf { it > 0.0 }
                    val importedWaterGoal = uObj.optSafeInt("waterGoalGlasses", workingUser.waterGoalGlasses).coerceIn(1, 30)
                    workingUser = workingUser.copy(
                        dob = uObj.optNullableString("dob") ?: workingUser.dob,
                        gender = uObj.optNullableString("gender") ?: workingUser.gender,
                        heightCm = importedHeight ?: workingUser.heightCm,
                        weightKg = importedWeight ?: workingUser.weightKg,
                        phone = uObj.optNullableString("phone") ?: workingUser.phone,
                        addressLine1 = uObj.optNullableString("addressLine1") ?: workingUser.addressLine1,
                        addressLine2 = uObj.optNullableString("addressLine2") ?: workingUser.addressLine2,
                        city = uObj.optNullableString("city") ?: workingUser.city,
                        state = uObj.optNullableString("state") ?: workingUser.state,
                        zipCode = uObj.optNullableString("zipCode") ?: workingUser.zipCode,
                        bloodType = uObj.optNullableString("bloodType") ?: workingUser.bloodType,
                        waterGoalGlasses = importedWaterGoal,
                        enabledConditions = uObj.optCleanString("enabledConditions", workingUser.enabledConditions),
                        religion = uObj.optNullableString("religion") ?: workingUser.religion
                    )
                    repository.updateUserProfile(workingUser)
                    _sessionUser.value = workingUser
                }

                // Track counts for post-import summary & recalculation
                var tasksCount = 0
                var habitsCount = 0
                var habitsRecalculated = 0
                var healthLogsCount = 0
                var medicationsCount = 0
                var financeLogsCount = 0
                var notesCount = 0
                var occasionsCount = 0
                var wishlistCount = 0
                var stockTradesCount = 0
                var tasbihCount = 0

                val restoredTasks = mutableListOf<TaskEntity>()
                val restoredHabits = mutableListOf<HabitEntity>()
                val restoredFinanceLogs = mutableListOf<FinanceLogEntity>()
                val restoredWaterLogs = mutableListOf<WaterLogEntity>()
                val restoredWeightEntries = mutableListOf<WeightEntryEntity>()
                val restoredSleepLogs = mutableListOf<SleepLogEntity>()
                val restoredExerciseLogs = mutableListOf<ExerciseLogEntity>()
                val restoredVitals = mutableListOf<VitalReadingEntity>()
                val restoredNotes = mutableListOf<NoteEntity>()

                // 3. Restore Tasks
                rootJson.optJSONArray("tasks")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optNullableString("id") ?: "task-imp-${System.currentTimeMillis()}-$i"
                        val title = obj.optCleanString("title", "Untitled Task")
                        val entity = TaskEntity(
                            id = id,
                            userId = user.id,
                            title = title,
                            description = obj.optCleanString("description", ""),
                            project = obj.optCleanString("project", "Inbox"),
                            priority = obj.optCleanString("priority", "medium"),
                            deadline = obj.optCleanString("deadline", todayStr),
                            completed = obj.optBoolean("completed", false),
                            points = obj.optSafeInt("points", 10),
                            subtasksJson = obj.optCleanString("subtasksJson", "[]"),
                            reminderTime = obj.optNullableString("reminderTime"),
                            repeatType = obj.optCleanString("repeatType", "none"),
                            customRepeatValue = obj.optSafeInt("customRepeatValue", 1).coerceAtLeast(1),
                            customRepeatUnit = obj.optCleanString("customRepeatUnit", "days"),
                            customRepeatDaysOfWeek = obj.optNullableString("customRepeatDaysOfWeek"),
                            startDate = obj.optNullableString("startDate"),
                            endDate = obj.optNullableString("endDate"),
                            notes = obj.optCleanString("notes", ""),
                            remindMe = obj.optBoolean("remindMe", false),
                            reminderDate = obj.optNullableString("reminderDate"),
                            dueTime = obj.optNullableString("dueTime"),
                            completedAt = obj.optNullableString("completedAt")
                        )
                        repository.insertTask(entity)
                        restoredTasks.add(entity)
                        tasksCount++
                    }
                }

                // 4. Restore Habits & Recalculate Streaks + All New Milestone Badges (1..1000 days)
                rootJson.optJSONArray("habits")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optNullableString("id") ?: "habit-imp-${System.currentTimeMillis()}-$i"
                        val name = obj.optCleanString("name", "Habit")
                        val daysJson = obj.optCleanString("daysCompletedJson", "[]")
                        val draft = HabitEntity(
                            id = id,
                            userId = user.id,
                            name = name,
                            category = obj.optCleanString("category", "Wellness"),
                            frequency = obj.optCleanString("frequency", "daily"),
                            daysCompletedJson = daysJson,
                            streak = obj.optSafeInt("streak", 0),
                            maxStreak = obj.optSafeInt("maxStreak", 0),
                            badgesEarnedJson = obj.optCleanString("badgesEarnedJson", "[]"),
                            createdAt = obj.optCleanString("createdAt", todayStr),
                            isMultipleTimesPerDay = obj.optBoolean("isMultipleTimesPerDay", false),
                            multipleTimesTarget = obj.optSafeInt("multipleTimesTarget", 1).coerceAtLeast(1),
                            isTimeBound = obj.optBoolean("isTimeBound", false),
                            timeBoundDuration = obj.optNullableString("timeBoundDuration"),
                            repeatType = obj.optCleanString("repeatType", "none"),
                            customRepeatValue = obj.optSafeInt("customRepeatValue", 1).coerceAtLeast(1),
                            customRepeatUnit = obj.optCleanString("customRepeatUnit", "days"),
                            customRepeatDaysOfWeek = obj.optNullableString("customRepeatDaysOfWeek"),
                            startDate = obj.optNullableString("startDate"),
                            endDate = obj.optNullableString("endDate"),
                            notes = obj.optCleanString("notes", ""),
                            remindMe = obj.optBoolean("remindMe", false),
                            reminderDate = obj.optNullableString("reminderDate"),
                            reminderTime = obj.optNullableString("reminderTime"),
                            dueTime = obj.optNullableString("dueTime"),
                            icon = decodeBase64ToImageFileIfNeeded(obj.optCleanString("icon", "😊")) ?: "😊",
                            quote = obj.optCleanString("quote", ""),
                            goalType = obj.optCleanString("goalType", "Achieve it all"),
                            goalDays = obj.optCleanString("goalDays", "Forever"),
                            section = obj.optCleanString("section", "Others"),
                            autoPopup = obj.optBoolean("autoPopup", false),
                            backgroundImage = decodeBase64ToImageFileIfNeeded(obj.optCleanString("backgroundImage", "window")) ?: "window"
                        )
                        val completedDates = TrackWiseUtils.deserializeStringList(daysJson)
                        val computedStreak = TrackWiseUtils.calculateHabitStreak(draft, completedDates, todayStr)
                        val bestStreak = maxOf(draft.maxStreak, computedStreak)
                        val existingBadges = TrackWiseUtils.deserializeIntList(draft.badgesEarnedJson).toMutableSet()
                        HABIT_STREAK_MILESTONE_DAYS.forEach { milestone ->
                            if (bestStreak >= milestone) existingBadges.add(milestone)
                        }
                        val finalized = draft.copy(
                            streak = computedStreak,
                            maxStreak = bestStreak,
                            badgesEarnedJson = TrackWiseUtils.serializeIntList(existingBadges.sorted())
                        )
                        repository.insertHabit(finalized)
                        restoredHabits.add(finalized)
                        habitsCount++
                        habitsRecalculated++
                    }
                }

                // 5. Restore Alarms
                rootJson.optJSONArray("alarms")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = AlarmEntity(
                            id = obj.optNullableString("id") ?: "alarm-imp-$i",
                            userId = user.id,
                            label = obj.optCleanString("label", "Alarm"),
                            hour = obj.optSafeInt("hour", 7).coerceIn(0, 23),
                            minute = obj.optSafeInt("minute", 0).coerceIn(0, 59),
                            isEnabled = obj.optBoolean("isEnabled", false),
                            repeatDaysJson = obj.optCleanString("repeatDaysJson", "[]"),
                            snoozeCount = obj.optSafeInt("snoozeCount", 0)
                        )
                        repository.insertAlarm(entity)
                    }
                }

                // 6. Restore Water Logs
                rootJson.optJSONArray("waterLogs")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = WaterLogEntity(
                            id = obj.optNullableString("id") ?: "water-imp-$i",
                            userId = user.id,
                            date = obj.optCleanString("date", todayStr),
                            glasses = obj.optSafeInt("glasses", 0).coerceAtLeast(0),
                            goal = obj.optSafeInt("goal", workingUser.waterGoalGlasses).coerceIn(1, 30),
                            remindersEnabled = obj.optBoolean("remindersEnabled", false),
                            reminderIntervalMinutes = obj.optSafeInt("reminderIntervalMinutes", 60).coerceAtLeast(15)
                        )
                        repository.insertWaterLog(entity)
                        restoredWaterLogs.add(entity)
                        healthLogsCount++
                    }
                }

                // 7. Restore Vital Readings
                rootJson.optJSONArray("vitalReadings")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = VitalReadingEntity(
                            id = obj.optNullableString("id") ?: "vital-imp-$i",
                            userId = user.id,
                            type = obj.optCleanString("type", "bp"),
                            date = obj.optCleanString("date", todayStr),
                            time = obj.optNullableString("time"),
                            value = obj.optCleanString("value", ""),
                            context = obj.optNullableString("context"),
                            notes = obj.optNullableString("notes")
                        )
                        repository.insertVitalReading(entity)
                        restoredVitals.add(entity)
                        healthLogsCount++
                    }
                }

                // 8. Restore Weight Entries
                rootJson.optJSONArray("weightEntries")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = WeightEntryEntity(
                            id = obj.optNullableString("id") ?: "weight-imp-$i",
                            userId = user.id,
                            date = obj.optCleanString("date", todayStr),
                            time = obj.optNullableString("time"),
                            weightKg = obj.optSafeDouble("weightKg", 0.0),
                            notes = obj.optNullableString("notes")
                        )
                        if (entity.weightKg > 0.0) {
                            repository.insertWeightEntry(entity)
                            restoredWeightEntries.add(entity)
                            healthLogsCount++
                        }
                    }
                }

                // 9. Restore Sleep Logs
                rootJson.optJSONArray("sleepLogs")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = SleepLogEntity(
                            id = obj.optNullableString("id") ?: "sleep-imp-$i",
                            userId = user.id,
                            date = obj.optCleanString("date", todayStr),
                            hoursSlept = obj.optSafeDouble("hoursSlept", 0.0),
                            startTime = obj.optCleanString("startTime", "22:30"),
                            endTime = obj.optCleanString("endTime", "06:30"),
                            notes = obj.optNullableString("notes")
                        )
                        repository.insertSleepLog(entity)
                        restoredSleepLogs.add(entity)
                        healthLogsCount++
                    }
                }

                // 10. Restore Profile & Sync Height/Weight with UserEntity
                rootJson.optJSONObject("profile")?.let { obj ->
                    val entity = UserProfileEntity(
                        userId = user.id,
                        firstName = obj.optCleanString("firstName", ""),
                        middleName = obj.optCleanString("middleName", ""),
                        lastName = obj.optCleanString("lastName", ""),
                        dob = obj.optCleanString("dob", ""),
                        gender = obj.optCleanString("gender", "Prefer not to say"),
                        maritalStatus = obj.optCleanString("maritalStatus", "Single"),
                        nationality = obj.optCleanString("nationality", ""),
                        nationalId = obj.optCleanString("nationalId", ""),
                        bloodGroup = obj.optCleanString("bloodGroup", "O+"),
                        residentialStreet = obj.optCleanString("residentialStreet", ""),
                        residentialCity = obj.optCleanString("residentialCity", ""),
                        residentialState = obj.optCleanString("residentialState", ""),
                        residentialZip = obj.optCleanString("residentialZip", ""),
                        residentialCountry = obj.optCleanString("residentialCountry", ""),
                        permanentStreet = obj.optCleanString("permanentStreet", ""),
                        permanentCity = obj.optCleanString("permanentCity", ""),
                        permanentState = obj.optCleanString("permanentState", ""),
                        permanentZip = obj.optCleanString("permanentZip", ""),
                        permanentCountry = obj.optCleanString("permanentCountry", ""),
                        permanentIsSame = obj.optBoolean("permanentIsSame", true),
                        mobileNumber = obj.optCleanString("mobileNumber", ""),
                        alternatePhone = obj.optCleanString("alternatePhone", ""),
                        emailAddress = obj.optCleanString("emailAddress", ""),
                        emergencyName = obj.optCleanString("emergencyName", ""),
                        emergencyRelationship = obj.optCleanString("emergencyRelationship", ""),
                        emergencyPhone = obj.optCleanString("emergencyPhone", ""),
                        alternateEmergencyPhone = obj.optCleanString("alternateEmergencyPhone", ""),
                        height = obj.optCleanString("height", ""),
                        weight = obj.optCleanString("weight", ""),
                        primaryDoctor = obj.optCleanString("primaryDoctor", ""),
                        medicalConditions = obj.optCleanString("medicalConditions", ""),
                        currentMedications = obj.optCleanString("currentMedications", ""),
                        allergies = obj.optCleanString("allergies", ""),
                        dietaryRestrictions = obj.optCleanString("dietaryRestrictions", ""),
                        vitalsHeight = obj.optCleanString("vitalsHeight", ""),
                        vitalsWeight = obj.optCleanString("vitalsWeight", ""),
                        vitalsBloodPressure = obj.optCleanString("vitalsBloodPressure", ""),
                        vitalsHeartRate = obj.optCleanString("vitalsHeartRate", ""),
                        vitalsBloodGroup = obj.optCleanString("vitalsBloodGroup", ""),
                        religion = obj.optCleanString("religion", "Others"),
                        financeDailyTarget = obj.optSafeDouble("financeDailyTarget", 30000.0)
                    )
                    repository.insertUserProfile(entity)

                    // Sync valid height/weight from Profile into UserEntity if UserEntity missed them
                    val profileHeight = (entity.height.toDoubleOrNull() ?: entity.vitalsHeight.toDoubleOrNull())?.takeIf { it > 0.0 }
                    val profileWeight = (entity.weight.toDoubleOrNull() ?: entity.vitalsWeight.toDoubleOrNull())?.takeIf { it > 0.0 }
                    val latestLoggedWeight = restoredWeightEntries.maxByOrNull { "${it.date} ${it.time ?: ""}" }?.weightKg?.takeIf { it > 0.0 }
                    val todayWaterGoal = restoredWaterLogs.firstOrNull { it.date.take(10) == todayStr.take(10) }?.goal?.takeIf { it > 0 }
                    val syncedUser = workingUser.copy(
                        heightCm = workingUser.heightCm?.takeIf { it > 0.0 } ?: profileHeight,
                        weightKg = latestLoggedWeight ?: workingUser.weightKg?.takeIf { it > 0.0 } ?: profileWeight,
                        waterGoalGlasses = todayWaterGoal ?: workingUser.waterGoalGlasses
                    )
                    if (syncedUser != workingUser) {
                        workingUser = syncedUser
                        repository.updateUserProfile(workingUser)
                        _sessionUser.value = workingUser
                    }
                } ?: run {
                    // Even without a profile object, sync latest weight and today's water goal onto UserEntity
                    val latestLoggedWeight = restoredWeightEntries.maxByOrNull { "${it.date} ${it.time ?: ""}" }?.weightKg?.takeIf { it > 0.0 }
                    val todayWaterGoal = restoredWaterLogs.firstOrNull { it.date.take(10) == todayStr.take(10) }?.goal?.takeIf { it > 0 }
                    val syncedUser = workingUser.copy(
                        weightKg = latestLoggedWeight ?: workingUser.weightKg,
                        waterGoalGlasses = todayWaterGoal ?: workingUser.waterGoalGlasses
                    )
                    if (syncedUser != workingUser) {
                        workingUser = syncedUser
                        repository.updateUserProfile(workingUser)
                        _sessionUser.value = workingUser
                    }
                }

                // 11. Restore Birthdays / Occasions
                rootJson.optJSONArray("birthdays")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = BirthdayEntity(
                            id = obj.optNullableString("id") ?: "bday-imp-$i",
                            userId = user.id,
                            name = obj.optCleanString("name", "Occasion"),
                            date = obj.optCleanString("date", todayStr),
                            giftIdea = obj.optNullableString("giftIdea"),
                            category = obj.optCleanString("category", "Others"),
                            remindMe = obj.optBoolean("remindMe", false),
                            reminderDate = obj.optNullableString("reminderDate"),
                            reminderTime = obj.optNullableString("reminderTime"),
                            isPinned = obj.optBoolean("isPinned", false),
                            customBgImage = decodeBase64ToImageFileIfNeeded(obj.optNullableString("customBgImage")),
                            customTextColor = obj.optNullableString("customTextColor"),
                            customFontStyle = obj.optNullableString("customFontStyle"),
                            reminderOptions = obj.optNullableString("reminderOptions"),
                            repeatPattern = obj.optNullableString("repeatPattern"),
                            countingMode = obj.optNullableString("countingMode"),
                            customIcon = obj.optNullableString("customIcon")
                        )
                        repository.insertBirthday(entity)
                        occasionsCount++
                    }
                }

                // 12. Restore Notebooks
                rootJson.optJSONArray("notebooks")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = NotebookEntity(
                            id = obj.optNullableString("id") ?: "nb-imp-$i",
                            userId = user.id,
                            title = obj.optCleanString("title", "Notebook"),
                            coverPreset = obj.optCleanString("coverPreset", "preset_1"),
                            coverColor = obj.optCleanString("coverColor", "#FF9800"),
                            customCoverUri = decodeBase64ToImageFileIfNeeded(obj.optNullableString("customCoverUri")),
                            createdAt = obj.optCleanString("createdAt", todayStr),
                            updatedAt = obj.optCleanString("updatedAt", todayStr)
                        )
                        repository.insertNotebook(entity)
                    }
                }

                // 13. Restore Notes
                rootJson.optJSONArray("notes")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = NoteEntity(
                            id = obj.optNullableString("id") ?: "note-imp-$i",
                            notebookId = obj.optCleanString("notebookId", ""),
                            userId = user.id,
                            title = obj.optCleanString("title", "Untitled Note"),
                            content = obj.optCleanString("content", ""),
                            cardColor = obj.optCleanString("cardColor", "#FFF59D"),
                            createdAt = obj.optCleanString("createdAt", todayStr),
                            updatedAt = obj.optCleanString("updatedAt", todayStr),
                            reminderDate = obj.optNullableString("reminderDate"),
                            reminderTime = obj.optNullableString("reminderTime"),
                            isPinned = obj.optBoolean("isPinned", false)
                        )
                        repository.insertNote(entity)
                        restoredNotes.add(entity)
                        notesCount++
                    }
                }

                // 14. Restore Wishlist
                rootJson.optJSONArray("wishlist")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = WishItemEntity(
                            id = obj.optNullableString("id") ?: "wish-imp-$i",
                            userId = user.id,
                            title = obj.optCleanString("title", "Wishlist Item"),
                            price = obj.optSafeDouble("price", 0.0),
                            link = obj.optNullableString("link"),
                            priority = obj.optCleanString("priority", "medium"),
                            purchased = obj.optBoolean("purchased", false),
                            remindMe = obj.optBoolean("remindMe", false),
                            reminderDate = obj.optNullableString("reminderDate"),
                            reminderTime = obj.optNullableString("reminderTime")
                        )
                        repository.insertWishItem(entity)
                        wishlistCount++
                    }
                }

                // 15. Restore Grocery Items
                rootJson.optJSONArray("groceryItems")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = GroceryItemEntity(
                            id = obj.optNullableString("id") ?: "groc-imp-$i",
                            userId = user.id,
                            name = obj.optCleanString("name", "Item"),
                            quantity = obj.optCleanString("quantity", "1"),
                            completed = obj.optBoolean("completed", false),
                            category = obj.optCleanString("category", "Other"),
                            price = obj.optNullableDouble("price"),
                            priceUnit = obj.optNullableString("priceUnit"),
                            numericQuantity = obj.optNullableDouble("numericQuantity")
                        )
                        repository.insertGroceryItem(entity)
                    }
                }

                // 16. Restore Streak History
                rootJson.optJSONArray("streakHistory")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = StreakHistoryEntity(
                            id = obj.optNullableString("id") ?: "sh-imp-$i",
                            userId = user.id,
                            date = obj.optCleanString("date", todayStr),
                            score = obj.optSafeInt("score", 0)
                        )
                        repository.insertStreakHistory(entity)
                    }
                }

                // 17. Restore Exercise Logs
                rootJson.optJSONArray("exerciseLogs")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = ExerciseLogEntity(
                            id = obj.optNullableString("id") ?: "ex-imp-$i",
                            userId = user.id,
                            date = obj.optCleanString("date", todayStr),
                            time = obj.optNullableString("time"),
                            exerciseType = obj.optCleanString("exerciseType", "Workout"),
                            durationMinutes = obj.optSafeInt("durationMinutes", 0),
                            completed = obj.optBoolean("completed", false),
                            notes = obj.optNullableString("notes")
                        )
                        repository.insertExerciseLog(entity)
                        restoredExerciseLogs.add(entity)
                        healthLogsCount++
                    }
                }

                // 18. Restore Health Issue Logs
                rootJson.optJSONArray("healthIssueLogs")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = HealthIssueLogEntity(
                            id = obj.optNullableString("id") ?: "hi-imp-$i",
                            userId = user.id,
                            date = obj.optCleanString("date", todayStr),
                            time = obj.optNullableString("time"),
                            issueId = obj.optCleanString("issueId", "other"),
                            issueName = obj.optCleanString("issueName", "Symptom"),
                            severity = obj.optCleanString("severity", "mild"),
                            notes = obj.optNullableString("notes"),
                            resolved = obj.optBoolean("resolved", false)
                        )
                        repository.insertHealthIssueLog(entity)
                        healthLogsCount++
                    }
                }

                // 19. Restore Medications / Tablet Reminders
                rootJson.optJSONArray("tabletReminders")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = TabletReminderEntity(
                            id = obj.optNullableString("id") ?: "tablet-imp-$i",
                            userId = user.id,
                            tabletName = obj.optCleanString("tabletName", "Medication"),
                            dosage = obj.optCleanString("dosage", ""),
                            timeOfDay = obj.optCleanString("timeOfDay", "09:00 AM"),
                            scheduleType = obj.optCleanString("scheduleType", "Daily"),
                            completedDatesJson = obj.optCleanString("completedDatesJson", "[]"),
                            notes = obj.optNullableString("notes")
                        )
                        repository.insertTabletReminder(entity)
                        medicationsCount++
                    }
                }

                // 20. Restore Period Cycles
                rootJson.optJSONArray("periodCycles")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = PeriodCycleEntity(
                            id = obj.optNullableString("id") ?: "period-imp-$i",
                            userId = user.id,
                            startDate = obj.optCleanString("startDate", todayStr),
                            durationDays = obj.optSafeInt("durationDays", 5),
                            cycleLengthDays = obj.optSafeInt("cycleLengthDays", 28),
                            symptoms = obj.optCleanString("symptoms", ""),
                            notes = obj.optNullableString("notes")
                        )
                        repository.insertPeriodCycle(entity)
                        healthLogsCount++
                    }
                }

                // 21. Restore Finance Logs
                rootJson.optJSONArray("financeLogs")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = FinanceLogEntity(
                            id = obj.optNullableString("id") ?: "fin-imp-$i",
                            userId = user.id,
                            date = obj.optCleanString("date", todayStr),
                            type = obj.optCleanString("type", "expense"),
                            category = obj.optCleanString("category", "Others"),
                            title = obj.optCleanString("title", ""),
                            amount = obj.optSafeDouble("amount", 0.0),
                            notes = obj.optNullableString("notes"),
                            spendSource = obj.optNullableString("spendSource")
                        )
                        repository.insertFinanceLog(entity)
                        restoredFinanceLogs.add(entity)
                        financeLogsCount++
                    }
                }

                // 22. Restore Net Worth Items
                rootJson.optJSONArray("netWorthItems")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = NetWorthItemEntity(
                            id = obj.optNullableString("id") ?: "nw-imp-$i",
                            userId = user.id,
                            name = obj.optCleanString("name", "Asset"),
                            type = obj.optCleanString("type", "asset"),
                            amount = obj.optSafeDouble("amount", 0.0)
                        )
                        repository.insertNetWorthItem(entity)
                    }
                }

                // 23. Restore Friends
                rootJson.optJSONArray("friends")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = FriendConnectionEntity(
                            id = obj.optNullableString("id") ?: "friend-imp-$i",
                            userId = user.id,
                            friendUserId = obj.optCleanString("friendUserId", ""),
                            displayName = obj.optCleanString("displayName", "Friend"),
                            addedAt = obj.optCleanString("addedAt", todayStr)
                        )
                        repository.insertFriend(entity)
                    }
                }

                // 24. Restore Bad Habits
                rootJson.optJSONArray("badHabits")?.let { array ->
                    val restoredBadHabits = mutableListOf<BadHabitSpec>()
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val tagsList = mutableListOf<String>()
                        obj.optJSONArray("tags")?.let { tArr ->
                            for (j in 0 until tArr.length()) {
                                val t = tArr.optString(j, "").takeIf { it.isNotBlank() && it != "null" }
                                if (t != null) tagsList.add(t)
                            }
                        }
                        val bhLogs = mutableListOf<String>()
                        obj.optJSONArray("logs")?.let { logsArr ->
                            for (j in 0 until logsArr.length()) {
                                val l = logsArr.optString(j, "").takeIf { it.isNotBlank() && it != "null" }
                                if (l != null) bhLogs.add(l)
                            }
                        }
                        restoredBadHabits.add(
                            BadHabitSpec(
                                id = obj.optNullableString("id") ?: "bh-imp-$i",
                                name = obj.optCleanString("name", "Habit Breaker"),
                                avoidType = obj.optCleanString("avoidType", "Habit"),
                                reminderTime = obj.optCleanString("reminderTime", ""),
                                tags = tagsList,
                                priority = obj.optCleanString("priority", "Medium"),
                                isRecurring = obj.optBoolean("isRecurring", true),
                                eventDate = obj.optCleanString("eventDate", ""),
                                costType = obj.optCleanString("costType", "Money"),
                                costValue = obj.optCleanString("costValue", ""),
                                logs = bhLogs
                            )
                        )
                    }
                    _badHabits.value = restoredBadHabits
                    saveBadHabitsList(restoredBadHabits)
                }

                // 25. Restore Stock Trades
                rootJson.optJSONArray("stockTrades")?.let { array ->
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val entity = com.example.data.StockTradeEntity(
                            id = obj.optNullableString("id") ?: "stock-imp-$i",
                            userId = user.id,
                            stockName = obj.optCleanString("stockName", "STOCK"),
                            quantity = obj.optSafeInt("quantity", 0),
                            profit = obj.optSafeDouble("profit", 0.0),
                            loss = obj.optSafeDouble("loss", 0.0),
                            taxAmount = obj.optSafeDouble("taxAmount", 0.0),
                            netProfit = obj.optSafeDouble("netProfit", 0.0),
                            date = obj.optCleanString("date", todayStr),
                            trancheId = obj.optCleanString("trancheId", "Tranche 1"),
                            exchange = obj.optCleanString("exchange", "NSE"),
                            buyPrice = obj.optSafeDouble("buyPrice", 0.0),
                            targetGainPercent = obj.optSafeDouble("targetGainPercent", 2.0),
                            stopLossPercent = obj.optSafeDouble("stopLossPercent", 1.0),
                            dematSettlementTime = obj.optNullableLong("dematSettlementTime") ?: 0L,
                            eligibleSellTime = obj.optNullableLong("eligibleSellTime") ?: 0L,
                            isClosed = obj.optBoolean("isClosed", false),
                            sellPrice = obj.optNullableDouble("sellPrice"),
                            sellDate = obj.optNullableString("sellDate"),
                            exitReason = obj.optNullableString("exitReason"),
                            deductions = obj.optNullableDouble("deductions"),
                            fundsSettledTime = obj.optNullableLong("fundsSettledTime"),
                            netRealizedPnL = obj.optNullableDouble("netRealizedPnL"),
                            isFundsSettled = obj.optBoolean("isFundsSettled", false)
                        )
                        repository.insertStockTrade(entity)
                        stockTradesCount++
                    }
                }

                // 26. Restore Seerah Preferences
                try {
                    rootJson.optJSONObject("seerahPreferences")?.let { seerahJson ->
                        val seerahPrefs = appContext.getSharedPreferences("seerah_preferences", android.content.Context.MODE_PRIVATE)
                        val edit = seerahPrefs.edit()
                        seerahJson.optJSONArray("bookmarks")?.let { bookmarksArr ->
                            val bookmarksSet = mutableSetOf<String>()
                            for (j in 0 until bookmarksArr.length()) {
                                val v = bookmarksArr.optString(j, "").takeIf { it.isNotBlank() && it != "null" }
                                if (v != null) bookmarksSet.add(v)
                            }
                            edit.putStringSet("seerah_bookmarks", bookmarksSet)
                        }
                        seerahJson.optJSONObject("notes")?.let { notesObj ->
                            notesObj.keys().forEach { k ->
                                notesObj.optNullableString(k)?.let { v -> edit.putString(k, v) }
                            }
                        }
                        edit.apply()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                // 27. Restore Tasbih Zikars (v2)
                rootJson.optJSONObject("tasbihZikars")?.let { tasbihObj ->
                    tasbihCount = com.example.data.TasbihZikarStore.importFromJsonObject(appContext, tasbihObj)
                    refreshTasbihZikarsForCurrentPeriod()
                }

                // 28. Restore Custom Finance Categories (v2)
                rootJson.optJSONObject("financeCategories")?.let { finCatObj ->
                    com.example.data.FinanceCategoryDefaults.importFromJsonObject(appContext, finCatObj)
                }

                // 29. Restore or Backfill Achievement Telemetry
                val sigPrefs = getSignalPrefs()
                val sigEdit = sigPrefs.edit()
                val telJson = rootJson.optJSONObject("achievementTelemetry")
                if (telJson != null) {
                    sigEdit.putInt("early_bird_${user.id}", telJson.optSafeInt("early_bird", 0))
                    sigEdit.putInt("night_owl_${user.id}", telJson.optSafeInt("night_owl", 0))
                    sigEdit.putInt("midnight_${user.id}", telJson.optSafeInt("midnight", 0))
                    sigEdit.putInt("dawn_devotee_${user.id}", telJson.optSafeInt("dawn_devotee", 0))
                    sigEdit.putInt("comeback_3_${user.id}", telJson.optSafeInt("comeback_3", 0))
                    sigEdit.putInt("comeback_7_${user.id}", telJson.optSafeInt("comeback_7", 0))
                    sigEdit.putInt("mindful_resume_${user.id}", telJson.optSafeInt("mindful_resume", 0))
                    sigEdit.putInt("focus_sessions_${user.id}", telJson.optSafeInt("focus_sessions", 0))
                    sigEdit.putInt("focus_minutes_${user.id}", telJson.optSafeInt("focus_minutes", 0))
                    sigEdit.putInt("late_night_notes_${user.id}", telJson.optSafeInt("late_night_notes", 0))
                    sigEdit.putInt("tasbih_taps_${user.id}", telJson.optSafeInt("tasbih_taps", 0))
                    sigEdit.putInt("tasbih_targets_${user.id}", telJson.optSafeInt("tasbih_targets", 0))
                    sigEdit.putInt("best_daily_pillars_${user.id}", telJson.optSafeInt("best_daily_pillars", 0))
                    sigEdit.putInt("same_day_income_savings_${user.id}", telJson.optSafeInt("same_day_income_savings", 0))
                } else {
                    // Legacy v1 backfill: compute same-day income+savings & best daily pillars from restored records
                    val incomeDates = restoredFinanceLogs.filter { it.type.equals("income", true) }.map { it.date.take(10) }.toSet()
                    val savingsDates = restoredFinanceLogs.filter { it.type.equals("savings", true) }.map { it.date.take(10) }.toSet()
                    val sameDayCount = incomeDates.intersect(savingsDates).size

                    val pillarsByDate = mutableMapOf<String, MutableSet<String>>()
                    restoredTasks.filter { it.completed }.forEach { t ->
                        val d = (t.completedAt ?: t.deadline).take(10)
                        if (d.length == 10) pillarsByDate.getOrPut(d) { mutableSetOf() }.add("task")
                    }
                    restoredHabits.forEach { h ->
                        TrackWiseUtils.deserializeStringList(h.daysCompletedJson).forEach { d ->
                            if (d.length >= 10) pillarsByDate.getOrPut(d.take(10)) { mutableSetOf() }.add("habit")
                        }
                    }
                    (restoredWaterLogs.map { it.date } + restoredWeightEntries.map { it.date } +
                        restoredSleepLogs.map { it.date } + restoredExerciseLogs.map { it.date } +
                        restoredVitals.map { it.date }).forEach { d ->
                        if (d.length >= 10) pillarsByDate.getOrPut(d.take(10)) { mutableSetOf() }.add("health")
                    }
                    restoredFinanceLogs.forEach { f ->
                        if (f.date.length >= 10) pillarsByDate.getOrPut(f.date.take(10)) { mutableSetOf() }.add("finance")
                    }
                    restoredNotes.forEach { n ->
                        if (n.createdAt.length >= 10) pillarsByDate.getOrPut(n.createdAt.take(10)) { mutableSetOf() }.add("notes")
                    }
                    val bestPillars = pillarsByDate.values.maxOfOrNull { it.size } ?: 0
                    sigEdit.putInt("same_day_income_savings_${user.id}", maxOf(sigPrefs.getInt("same_day_income_savings_${user.id}", 0), sameDayCount))
                    sigEdit.putInt("best_daily_pillars_${user.id}", maxOf(sigPrefs.getInt("best_daily_pillars_${user.id}", 0), bestPillars))
                }
                sigEdit.apply()

                getSharedPrefs().edit().putBoolean("net_worth_defaults_populated", true).apply()
                suppressCelebrationsUntilMs = System.currentTimeMillis() + 4000L

                // 30. Clear stale notified cache & Reschedule ALL active reminders (Tasks, Habits, Meds)
                com.example.receiver.ReminderReceiver.clearTodayNotifiedCache(appContext)
                com.example.receiver.ReminderReceiver.ensureAllNotificationChannels(appContext)
                val remindersRescheduled = com.example.receiver.ReminderReceiver.rescheduleAllActiveRemindersSuspend(appContext)
                com.example.receiver.ReminderReceiver.scheduleBackgroundReminderAlarm(appContext)
                com.example.receiver.ReminderReceiver.scheduleMidnightClearAlarm(appContext)

                // Trigger achievements & widgets refresh
                bumpAchievementSignals()
                updateAppWidget()
                delay(350)
                val unlockedBadgesCount = _allAchievements.value.count { it.progress >= it.target }

                val highlights = mutableListOf<String>()
                if (isLegacyV1) {
                    highlights.add("Upgraded from legacy v1 backup format seamlessly.")
                }
                if (habitsRecalculated > 0) {
                    highlights.add("Recalculated streaks & milestone badges for $habitsRecalculated habits.")
                }
                highlights.add("Rescheduled $remindersRescheduled active reminders & alarms.")
                highlights.add("Synced Health profile, hydration goals, and $unlockedBadgesCount unlocked badges.")

                _isSyncing.value = false
                _importSummaryResult.value = BackupImportSummary(
                    backupVersion = backupVersion,
                    isLegacyV1 = isLegacyV1,
                    tasksRestored = tasksCount,
                    habitsRestored = habitsCount,
                    healthLogsRestored = healthLogsCount,
                    medicationsRestored = medicationsCount,
                    financeLogsRestored = financeLogsCount,
                    notesRestored = notesCount,
                    occasionsRestored = occasionsCount,
                    wishlistRestored = wishlistCount,
                    stockTradesRestored = stockTradesCount,
                    tasbihRestored = tasbihCount,
                    remindersRescheduled = remindersRescheduled,
                    streaksRecalculated = habitsRecalculated,
                    unlockedBadgesCount = unlockedBadgesCount,
                    migrationHighlights = highlights
                )
                _successMessage.value = "Backup restored! $remindersRescheduled reminders rescheduled."
                addNotification("Data Imported", "All your backup data has been restored and reminders rescheduled.")
                triggerFakeSync()
            } catch (e: Exception) {
                e.printStackTrace()
                _isSyncing.value = false
                _authError.value = "Import failed: ${e.message}"
            }
        }
    }

    fun importData() {
        prepareLocalBackupImport()
    }

    fun importDataFromUri(uri: android.net.Uri) {
        prepareBackupImportFromUri(uri)
    }

    fun syncDeviceState() {
        viewModelScope.launch(Dispatchers.Main) {
            _isSyncing.value = true
            _syncMessage.value = "Refreshing..."
            kotlinx.coroutines.delay(250L)
            _isSyncing.value = false
            _syncMessage.value = "Auto-saved offline data"
        }
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun startWidgetAutoUpdateObserver() {
        viewModelScope.launch(Dispatchers.IO) {
            combine(allTasks, allHabits, allFinanceLogs, waterLogs, sessionUser) { _, _, _, _, _ -> Unit }
                .debounce(1500L)
                .collect {
                    updateAppWidget()
                }
        }
    }

    init {
        // Persistent Session & Monthly Re-login Check (on the 28th)
        val prefs = getApplication<Application>().getSharedPreferences("trackwise_session", Context.MODE_PRIVATE)
        val savedUserId = prefs.getString("saved_user_id", null)
        val dayOfMonth = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        
        // Restore theme preferences
        val savedThemeMode = prefs.getString("saved_theme_mode", "light") ?: "light"
        val savedThemeAccent = prefs.getString("saved_theme_accent", "Default Violet") ?: "Default Violet"
        _themeMode.value = if (savedThemeMode == "auto") "system" else savedThemeMode
        _appThemeSelection.value = savedThemeAccent
        _amoledDarkEnabled.value = prefs.getBoolean("amoled_dark_enabled", false)
        _dynamicColorEnabled.value = prefs.getBoolean("dynamic_color_enabled", false)
        _appFontSize.value = prefs.getString("app_font_size", "Medium") ?: "Medium"
        _appFontStyle.value = prefs.getString("app_font_style", "Default") ?: "Default"
        _defaultTaskPriority.value = prefs.getString("default_task_priority", "medium") ?: "medium"
        _use24HourTime.value = prefs.getBoolean("use_24_hour_time", false)
        _weekStartDay.value = prefs.getString("week_start_day", "Monday") ?: "Monday"

        // Restore background preferences
        _appBgType.value = prefs.getString("app_bg_type", "gradient") ?: "gradient"
        _appBgColor.value = prefs.getString("app_bg_color", "Lavender & Amethyst") ?: "Lavender & Amethyst"
        _appBgGradient.value = prefs.getString("app_bg_gradient", "Sunset Glow") ?: "Sunset Glow"
        _appBgImage.value = prefs.getString("app_bg_image", "https://images.unsplash.com/photo-1557683316-973673baf926?w=800") ?: "https://images.unsplash.com/photo-1557683316-973673baf926?w=800"
        _appBgCustomUri.value = prefs.getString("app_bg_custom_uri", "") ?: ""
        _profileImageUri.value = prefs.getString("profile_image_uri", null)

        // Restore auto-backup preferences
        val savedBackupFreq = prefs.getString("auto_backup_frequency", "none") ?: "none"
        val savedLastBackupTime = prefs.getLong("last_auto_backup_time", 0L)
        _autoBackupFrequency.value = savedBackupFreq
        _lastAutoBackupTime.value = savedLastBackupTime
        viewModelScope.launch(Dispatchers.IO) {
            initGoogleDriveStatus()
            loadBadHabits()
            refreshTasbihZikarsForCurrentPeriod()
            com.example.receiver.ReminderReceiver.ensureAllNotificationChannels(getApplication<Application>().applicationContext)
        }

        // Restore custom folders and tags
        val customFoldersStr = prefs.getString("custom_folders_list", "") ?: ""
        if (customFoldersStr.isNotBlank()) {
            _customFolders.value = customFoldersStr.split(",")
        }
        val customTagsStr = prefs.getString("custom_tags_list", "") ?: ""
        if (customTagsStr.isNotBlank()) {
            _customTags.value = customTagsStr.split(",")
        }
        val deletedFoldersStr = prefs.getString("deleted_folders_list", "") ?: ""
        if (deletedFoldersStr.isNotBlank()) {
            _deletedFolders.value = deletedFoldersStr.split(",")
        }
        val deletedTagsStr = prefs.getString("deleted_tags_list", "") ?: ""
        if (deletedTagsStr.isNotBlank()) {
            _deletedTags.value = deletedTagsStr.split(",")
        }
        _taskSound.value = prefs.getString("task_sound", "Cute Sound") ?: "Cute Sound"
        _taskSoundLabel.value = prefs.getString("task_sound_label", "") ?: ""
        _alarmSound.value = prefs.getString("alarm_sound", "iPhone") ?: "iPhone"
        _alarmSoundLabel.value = prefs.getString("alarm_sound_label", "") ?: ""
        _medSound.value = prefs.getString("med_sound", "Notification") ?: "Notification"
        _medSoundLabel.value = prefs.getString("med_sound_label", "") ?: ""
        _reminderSound.value = prefs.getString("reminder_sound", "Soft Notification") ?: "Soft Notification"
        _reminderSoundLabel.value = prefs.getString("reminder_sound_label", "") ?: ""
        _hapticPreset.value = prefs.getString("haptic_preset", "balanced") ?: "balanced"
        _vibrationEnabled.value = prefs.getBoolean("vibration_enabled", true)
        _vibrateOnTaskCompletion.value = prefs.getBoolean("vibrate_on_task_completion", true)
        _vibrateOnSwipe.value = prefs.getBoolean("vibrate_on_swipe", true)
        _vibrateOnNotification.value = prefs.getBoolean("vibrate_on_notification", true)
        _quietHoursEnabled.value = prefs.getBoolean(com.example.receiver.ReminderReceiver.PREF_QUIET_HOURS_ENABLED, false)
        _quietHoursStart.value = prefs.getString(com.example.receiver.ReminderReceiver.PREF_QUIET_HOURS_START, "22:00") ?: "22:00"
        _quietHoursEnd.value = prefs.getString(com.example.receiver.ReminderReceiver.PREF_QUIET_HOURS_END, "07:00") ?: "07:00"
        _quietHoursAllowMeds.value = prefs.getBoolean(com.example.receiver.ReminderReceiver.PREF_QUIET_HOURS_ALLOW_MEDS, true)
        _notificationSnoozeMinutes.value = prefs.getInt(com.example.receiver.ReminderReceiver.PREF_SNOOZE_MINUTES, 10).coerceIn(5, 60)
        _hydrationReminderConfig.value = com.example.receiver.NotificationSchedulerHelper.loadHydrationConfig(application)
        _notificationHealth.value = com.example.receiver.NotificationSchedulerHelper.inspectNotificationHealth(application)
        val savedPinnedHealth = prefs.getString("pinned_health_log_ids", "") ?: ""
        if (savedPinnedHealth.isNotBlank()) {
            _pinnedHealthLogIds.value = savedPinnedHealth.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }
        val savedPinnedFinance = prefs.getString("pinned_finance_log_ids", "") ?: ""
        if (savedPinnedFinance.isNotBlank()) {
            _pinnedFinanceLogIds.value = savedPinnedFinance.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }
        startAchievementCelebrationObserver()
        
        if (savedUserId != null) {
            val lastActiveTime = prefs.getLong("last_active_timestamp", System.currentTimeMillis())
            val thirtyDaysMs = 30L * 24 * 60 * 60 * 1000L
            if (lastActiveTime > 0L && (System.currentTimeMillis() - lastActiveTime) > thirtyDaysMs) {
                prefs.edit().remove("saved_user_id").apply()
                _authError.value = "Session expired due to 30 days of inactivity. Please log in again."
            } else {
                prefs.edit().putLong("last_active_timestamp", System.currentTimeMillis()).apply()
                viewModelScope.launch(Dispatchers.IO) {
                    val user = repository.findUserById(savedUserId)
                    if (user != null) {
                        _sessionUser.value = user
                        delay(2000)
                        checkAndPerformAutoBackup()
                    }
                }
            }
        }

        // Start background auto-backup checking loop
        viewModelScope.launch(Dispatchers.IO) {
            delay(15000) // 15s initial warm-up delay
            while (true) {
                if (_sessionUser.value != null) {
                    checkAndPerformAutoBackup()
                }
                delay(60000) // check every minute
            }
        }

        // Unified foreground reminder checking loop — delegates to ReminderReceiver so notifications never duplicate
        viewModelScope.launch(Dispatchers.IO) {
            delay(15000) // Initial warm-up delay
            var lastDateChecked = TrackWiseUtils.getTodayString().take(10)
            while (true) {
                try {
                    val appCtx = getApplication<Application>().applicationContext
                    val todayStr = TrackWiseUtils.getTodayString().take(10)
                    if (todayStr != lastDateChecked) {
                        lastDateChecked = todayStr
                        com.example.receiver.ReminderReceiver.clearNotificationsIfNewDay(appCtx)
                        verifyAndResetHabitStreaks()
                        refreshTasbihZikarsForCurrentPeriod()
                        com.example.receiver.ReminderReceiver.rescheduleAllActiveRemindersSuspend(appCtx)
                    }
                    com.example.receiver.ReminderReceiver.checkAndTriggerNotifications(appCtx)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                delay(60000) // check every minute (exact alarms handle precise triggers)
            }
        }

        startWidgetAutoUpdateObserver()

        // Periodically/On start check and reset habit streaks if missed yesterday
        viewModelScope.launch(Dispatchers.IO) {
            sessionUser.collect { user ->
                if (user != null) {
                    verifyAndResetHabitStreaks()
                }
            }
        }

        // Countdown check on startup/changes
        viewModelScope.launch {
            allBirthdays.collect { birthdays ->
                val user = _sessionUser.value
                if (user != null && birthdays.isNotEmpty()) {
                    val todayStr = TrackWiseUtils.getTodayString()
                    birthdays.forEach { bday ->
                        if (bday.countingMode == "Count Down") {
                            // Calculate raw days until (without capping at 0)
                            val rawDays = TrackWiseUtils.getRawDaysUntil(bday)
                            if (rawDays <= 0) {
                                // 1. Trigger mobile notification if not already sent today
                                val prefs = getApplication<android.app.Application>().getSharedPreferences("trackwise_occasions_notif", android.content.Context.MODE_PRIVATE)
                                val notifKey = "notified_${bday.id}_$todayStr"
                                if (!prefs.getBoolean(notifKey, false)) {
                                    prefs.edit().putBoolean(notifKey, true).apply()
                                    addNotification(
                                        title = "Countdown Reached! 🎉",
                                        message = "Occasion '${bday.name}' has reached its deadline!",
                                        showSystem = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun verifyAndResetHabitStreaks() {
        val user = _sessionUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val todayStr = TrackWiseUtils.getTodayString()
            try {
                val habitsList = repository.getHabitsDirectly(user.id)
                var changed = false
                habitsList.forEach { habit ->
                    val completedDates = TrackWiseUtils.deserializeStringList(habit.daysCompletedJson)
                    val computedStreak = TrackWiseUtils.calculateHabitStreak(habit, completedDates, todayStr)
                    if (computedStreak != habit.streak) {
                        val updated = habit.copy(streak = computedStreak)
                        repository.insertHabit(updated)
                        changed = true
                    }
                }
                if (changed) {
                    triggerFakeSync()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}

data class AppNotification(
    val id: String,
    val title: String,
    val message: String,
    val timestamp: String,
    val isRead: Boolean = false
)
