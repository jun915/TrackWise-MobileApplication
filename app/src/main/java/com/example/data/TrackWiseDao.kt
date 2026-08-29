package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackWiseDao {

    // --- Users ---
    @Query("SELECT * FROM users")
    fun getAllUsersFlow(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE id = :userId")
    suspend fun getUserById(userId: String): UserEntity?

    @Query("SELECT * FROM users WHERE email = :email")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users")
    suspend fun getAllUsers(): List<UserEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    // --- Tasks ---
    @Query("SELECT * FROM tasks WHERE userId = :userId")
    fun getTasksForUserFlow(userId: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE userId = :userId")
    suspend fun getTasksForUser(userId: String): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: String)

    // --- Habits ---
    @Query("SELECT * FROM habits WHERE userId = :userId")
    fun getHabitsForUserFlow(userId: String): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE userId = :userId")
    suspend fun getHabitsForUser(userId: String): List<HabitEntity>

    @Query("SELECT * FROM habits")
    fun getAllHabitsFlow(): Flow<List<HabitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :habitId")
    suspend fun deleteHabitById(habitId: String)

    // --- Birthdays ---
    @Query("SELECT * FROM birthdays WHERE userId = :userId")
    fun getBirthdaysForUserFlow(userId: String): Flow<List<BirthdayEntity>>

    @Query("SELECT * FROM birthdays WHERE userId = :userId")
    suspend fun getBirthdaysForUser(userId: String): List<BirthdayEntity>

    @Query("SELECT * FROM birthdays")
    suspend fun getAllBirthdays(): List<BirthdayEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBirthday(birthday: BirthdayEntity)

    @Query("DELETE FROM birthdays WHERE id = :birthdayId")
    suspend fun deleteBirthdayById(birthdayId: String)

    // --- Wishlist ---
    @Query("SELECT * FROM wishlist WHERE userId = :userId")
    fun getWishlistForUserFlow(userId: String): Flow<List<WishItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWishItem(item: WishItemEntity)

    @Query("DELETE FROM wishlist WHERE id = :itemId")
    suspend fun deleteWishItemById(itemId: String)

    // --- Streak History ---
    @Query("SELECT * FROM streak_history WHERE userId = :userId ORDER BY date DESC LIMIT 7")
    fun getStreakHistoryForUserFlow(userId: String): Flow<List<StreakHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStreakHistory(history: StreakHistoryEntity)

    @Query("DELETE FROM streak_history WHERE id = :id")
    suspend fun deleteStreakHistoryById(id: String)

    // --- Weight Entries ---
    @Query("SELECT * FROM weight_entries WHERE userId = :userId ORDER BY date DESC, time DESC")
    fun getWeightEntriesForUserFlow(userId: String): Flow<List<WeightEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeightEntry(entry: WeightEntryEntity)

    @Query("DELETE FROM weight_entries WHERE id = :id")
    suspend fun deleteWeightEntryById(id: String)

    // --- Vital Readings ---
    @Query("SELECT * FROM vital_readings WHERE userId = :userId ORDER BY date DESC, time DESC")
    fun getVitalReadingsForUserFlow(userId: String): Flow<List<VitalReadingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVitalReading(reading: VitalReadingEntity)

    @Query("DELETE FROM vital_readings WHERE id = :id")
    suspend fun deleteVitalReadingById(id: String)

    // --- Water Logs ---
    @Query("SELECT * FROM water_logs WHERE userId = :userId ORDER BY date DESC")
    fun getWaterLogsForUserFlow(userId: String): Flow<List<WaterLogEntity>>

    @Query("SELECT * FROM water_logs WHERE userId = :userId AND date = :date")
    suspend fun getWaterLogForDate(userId: String, date: String): WaterLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWaterLog(waterLog: WaterLogEntity)

    // --- Exercise Logs ---
    @Query("SELECT * FROM exercise_logs WHERE userId = :userId ORDER BY date DESC, time DESC")
    fun getExerciseLogsForUserFlow(userId: String): Flow<List<ExerciseLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExerciseLog(log: ExerciseLogEntity)

    @Query("DELETE FROM exercise_logs WHERE id = :id")
    suspend fun deleteExerciseLogById(id: String)

    // --- Health Issue Logs ---
    @Query("SELECT * FROM health_issue_logs WHERE userId = :userId ORDER BY date DESC, time DESC")
    fun getHealthIssueLogsForUserFlow(userId: String): Flow<List<HealthIssueLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHealthIssueLog(log: HealthIssueLogEntity)

    @Query("DELETE FROM health_issue_logs WHERE id = :id")
    suspend fun deleteHealthIssueLogById(id: String)

    // --- Friend Connections ---
    @Query("SELECT * FROM friend_connections WHERE userId = :userId")
    fun getFriendsForUserFlow(userId: String): Flow<List<FriendConnectionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFriend(friend: FriendConnectionEntity)

    @Query("DELETE FROM friend_connections WHERE id = :id")
    suspend fun deleteFriendById(id: String)

    // --- Alarms ---
    @Query("SELECT * FROM alarms WHERE userId = :userId ORDER BY hour ASC, minute ASC")
    fun getAlarmsForUserFlow(userId: String): Flow<List<AlarmEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarm(alarm: AlarmEntity)

    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun deleteAlarmById(id: String)

    // --- Sleep Logs ---
    @Query("SELECT * FROM sleep_logs WHERE userId = :userId ORDER BY date DESC")
    fun getSleepLogsForUserFlow(userId: String): Flow<List<SleepLogEntity>>

    @Query("SELECT * FROM sleep_logs WHERE userId = :userId ORDER BY date DESC")
    suspend fun getSleepLogsForUser(userId: String): List<SleepLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSleepLog(log: SleepLogEntity)

    @Query("DELETE FROM sleep_logs WHERE id = :id")
    suspend fun deleteSleepLogById(id: String)

    // --- User Profiles ---
    @Query("SELECT * FROM user_profiles WHERE userId = :userId")
    suspend fun getUserProfile(userId: String): UserProfileEntity?

    @Query("SELECT * FROM user_profiles WHERE userId = :userId")
    fun getUserProfileFlow(userId: String): Flow<UserProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserProfile(profile: UserProfileEntity)

    // --- Grocery Items ---
    @Query("SELECT * FROM grocery_items WHERE userId = :userId")
    fun getGroceryItemsForUserFlow(userId: String): Flow<List<GroceryItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroceryItem(item: GroceryItemEntity)

    @Query("DELETE FROM grocery_items WHERE id = :id")
    suspend fun deleteGroceryItemById(id: String)

    @Query("DELETE FROM grocery_items WHERE userId = :userId AND completed = 1")
    suspend fun clearCompletedGroceryItems(userId: String)

    // --- Tablet Reminders ---
    @Query("SELECT * FROM tablet_reminders WHERE userId = :userId")
    fun getTabletRemindersForUserFlow(userId: String): Flow<List<TabletReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTabletReminder(reminder: TabletReminderEntity)

    @Query("DELETE FROM tablet_reminders WHERE id = :id")
    suspend fun deleteTabletReminderById(id: String)

    // --- Period Cycles ---
    @Query("SELECT * FROM period_cycles WHERE userId = :userId ORDER BY startDate DESC")
    fun getPeriodCyclesForUserFlow(userId: String): Flow<List<PeriodCycleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPeriodCycle(cycle: PeriodCycleEntity)

    @Query("DELETE FROM period_cycles WHERE id = :id")
    suspend fun deletePeriodCycleById(id: String)

    // --- Finance Logs ---
    @Query("SELECT * FROM finance_logs WHERE userId = :userId ORDER BY date DESC, id DESC")
    fun getFinanceLogsForUserFlow(userId: String): Flow<List<FinanceLogEntity>>

    @Query("SELECT * FROM finance_logs WHERE userId = :userId")
    suspend fun getFinanceLogsForUser(userId: String): List<FinanceLogEntity>

    @Query("SELECT * FROM water_logs WHERE userId = :userId")
    suspend fun getWaterLogsForUser(userId: String): List<WaterLogEntity>

    @Query("SELECT * FROM exercise_logs WHERE userId = :userId")
    suspend fun getExerciseLogsForUser(userId: String): List<ExerciseLogEntity>

    @Query("SELECT * FROM weight_entries WHERE userId = :userId")
    suspend fun getWeightEntriesForUser(userId: String): List<WeightEntryEntity>

    @Query("SELECT * FROM vital_readings WHERE userId = :userId")
    suspend fun getVitalReadingsForUser(userId: String): List<VitalReadingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinanceLog(log: FinanceLogEntity)

    @Query("DELETE FROM finance_logs WHERE id = :id")
    suspend fun deleteFinanceLogById(id: String)

    @Query("SELECT * FROM finance_logs WHERE id = :id LIMIT 1")
    suspend fun getFinanceLogById(id: String): FinanceLogEntity?

    @Transaction
    suspend fun clearUserData(userId: String) {
        clearTasksForUser(userId)
        clearHabitsForUser(userId)
        clearBirthdaysForUser(userId)
        clearWishItemsForUser(userId)
        clearStreakHistoryForUser(userId)
        clearWeightEntriesForUser(userId)
        clearVitalReadingsForUser(userId)
        clearWaterLogsForUser(userId)
        clearExerciseLogsForUser(userId)
        clearHealthIssueLogsForUser(userId)
        clearFriendConnectionsForUser(userId)
        clearAlarmsForUser(userId)
        clearSleepLogsForUser(userId)
        clearGroceryItemsForUser(userId)
        clearTabletRemindersForUser(userId)
        clearPeriodCyclesForUser(userId)
        clearFinanceLogsForUser(userId)
        clearNetWorthItemsForUser(userId)
        clearNotebooksForUser(userId)
        clearNotesForUser(userId)
        clearStockTradesForUser(userId)
    }

    @Query("DELETE FROM net_worth_items WHERE userId = :userId")
    suspend fun clearNetWorthItemsForUser(userId: String)

    @Query("DELETE FROM tasks WHERE userId = :userId")
    suspend fun clearTasksForUser(userId: String)

    @Query("DELETE FROM habits WHERE userId = :userId")
    suspend fun clearHabitsForUser(userId: String)

    @Query("DELETE FROM birthdays WHERE userId = :userId")
    suspend fun clearBirthdaysForUser(userId: String)

    @Query("DELETE FROM wishlist WHERE userId = :userId")
    suspend fun clearWishItemsForUser(userId: String)

    @Query("DELETE FROM streak_history WHERE userId = :userId")
    suspend fun clearStreakHistoryForUser(userId: String)

    @Query("DELETE FROM weight_entries WHERE userId = :userId")
    suspend fun clearWeightEntriesForUser(userId: String)

    @Query("DELETE FROM vital_readings WHERE userId = :userId")
    suspend fun clearVitalReadingsForUser(userId: String)

    @Query("DELETE FROM water_logs WHERE userId = :userId")
    suspend fun clearWaterLogsForUser(userId: String)

    @Query("DELETE FROM exercise_logs WHERE userId = :userId")
    suspend fun clearExerciseLogsForUser(userId: String)

    @Query("DELETE FROM health_issue_logs WHERE userId = :userId")
    suspend fun clearHealthIssueLogsForUser(userId: String)

    @Query("DELETE FROM friend_connections WHERE userId = :userId")
    suspend fun clearFriendConnectionsForUser(userId: String)

    @Query("DELETE FROM alarms WHERE userId = :userId")
    suspend fun clearAlarmsForUser(userId: String)

    @Query("DELETE FROM sleep_logs WHERE userId = :userId")
    suspend fun clearSleepLogsForUser(userId: String)

    @Query("DELETE FROM grocery_items WHERE userId = :userId")
    suspend fun clearGroceryItemsForUser(userId: String)

    @Query("DELETE FROM tablet_reminders WHERE userId = :userId")
    suspend fun clearTabletRemindersForUser(userId: String)

    @Query("DELETE FROM period_cycles WHERE userId = :userId")
    suspend fun clearPeriodCyclesForUser(userId: String)

    @Query("DELETE FROM finance_logs WHERE userId = :userId")
    suspend fun clearFinanceLogsForUser(userId: String)

    // --- Net Worth Items ---
    @Query("SELECT * FROM net_worth_items WHERE userId = :userId")
    fun getNetWorthItemsFlow(userId: String): kotlinx.coroutines.flow.Flow<List<NetWorthItemEntity>>

    @Query("SELECT * FROM net_worth_items WHERE userId = :userId")
    suspend fun getNetWorthItems(userId: String): List<NetWorthItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNetWorthItem(item: NetWorthItemEntity)

    @Query("DELETE FROM net_worth_items WHERE id = :id")
    suspend fun deleteNetWorthItemById(id: String)

    @Query("UPDATE net_worth_items SET amount = amount + :delta WHERE name = :name AND userId = :userId")
    suspend fun updateNetWorthItemAmount(userId: String, name: String, delta: Double)

    @Query("SELECT * FROM net_worth_items WHERE name = :name AND userId = :userId LIMIT 1")
    suspend fun getNetWorthItemByName(userId: String, name: String): NetWorthItemEntity?

    // --- Notebooks ---
    @Query("SELECT * FROM notebooks WHERE userId = :userId ORDER BY updatedAt DESC")
    fun getNotebooksForUserFlow(userId: String): Flow<List<NotebookEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotebook(notebook: NotebookEntity)

    @Query("DELETE FROM notebooks WHERE id = :notebookId")
    suspend fun deleteNotebookById(notebookId: String)

    // --- Notes ---
    @Query("SELECT * FROM notes WHERE notebookId = :notebookId ORDER BY isPinned DESC, updatedAt DESC")
    fun getNotesForNotebookFlow(notebookId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE userId = :userId ORDER BY updatedAt DESC")
    fun getAllNotesForUserFlow(userId: String): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: String)

    @Query("DELETE FROM notes WHERE notebookId = :notebookId")
    suspend fun deleteNotesByNotebookId(notebookId: String)

    @Query("DELETE FROM notebooks WHERE userId = :userId")
    suspend fun clearNotebooksForUser(userId: String)

    @Query("DELETE FROM notes WHERE userId = :userId")
    suspend fun clearNotesForUser(userId: String)

    // --- Stock Market ---
    @Query("SELECT * FROM stock_trades WHERE userId = :userId ORDER BY date DESC")
    fun getStockTradesForUserFlow(userId: String): kotlinx.coroutines.flow.Flow<List<StockTradeEntity>>

    @Query("SELECT * FROM stock_trades WHERE userId = :userId ORDER BY date DESC")
    suspend fun getStockTradesForUser(userId: String): List<StockTradeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockTrade(trade: StockTradeEntity)

    @Query("DELETE FROM stock_trades WHERE id = :id")
    suspend fun deleteStockTradeById(id: String)

    @Query("DELETE FROM stock_trades WHERE userId = :userId")
    suspend fun clearStockTradesForUser(userId: String)
}
