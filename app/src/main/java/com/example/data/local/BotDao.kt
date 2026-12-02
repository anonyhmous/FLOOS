package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BotDao {

    // Screen Memory
    @Query("SELECT * FROM screen_memory WHERE screenSignature = :signature LIMIT 1")
    suspend fun getMemoryBySignature(signature: String): ScreenMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(memory: ScreenMemoryEntity)

    @Query("SELECT COUNT(*) FROM screen_memory")
    fun observeMemoryCount(): Flow<Int>

    @Query("SELECT * FROM screen_memory ORDER BY lastUsedAt DESC LIMIT 50")
    suspend fun getRecentMemories(): List<ScreenMemoryEntity>

    @Query("DELETE FROM screen_memory")
    suspend fun clearScreenMemory()

    // Asset Price History
    @Insert
    suspend fun insertAssetPrice(price: AssetPriceEntity)

    @Query("SELECT * FROM asset_prices WHERE symbol = :symbol ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentPricesForAsset(symbol: String, limit: Int = 30): List<AssetPriceEntity>

    @Query("SELECT * FROM asset_prices ORDER BY timestamp DESC LIMIT 80")
    suspend fun getRecentAssetPrices(): List<AssetPriceEntity>

    @Query("DELETE FROM asset_prices WHERE timestamp < :cutoff")
    suspend fun pruneOldAssetPrices(cutoff: Long)

    // Lessons Learned
    @Insert
    suspend fun insertLesson(lesson: LessonLearnedEntity)

    @Query("SELECT * FROM lessons_learned ORDER BY createdAt DESC LIMIT 50")
    fun observeLessons(): Flow<List<LessonLearnedEntity>>

    @Query("SELECT * FROM lessons_learned ORDER BY impactScore DESC, createdAt DESC LIMIT :limit")
    suspend fun getTopLessons(limit: Int = 10): List<LessonLearnedEntity>

    @Query("DELETE FROM lessons_learned")
    suspend fun clearLessons()

    // Experiment Arms (Bandit)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExperimentArms(arms: List<ExperimentArmEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExperimentArm(arm: ExperimentArmEntity)

    @Query("SELECT * FROM experiment_arms")
    suspend fun getAllExperimentArms(): List<ExperimentArmEntity>

    @Query("SELECT * FROM experiment_arms ORDER BY avgProfitPerMin DESC")
    fun observeExperimentArms(): Flow<List<ExperimentArmEntity>>

    // Logs
    @Insert
    suspend fun insertLog(log: BotLogEntity)

    @Query("SELECT * FROM bot_logs ORDER BY timestamp DESC LIMIT 300")
    fun observeLogs(): Flow<List<BotLogEntity>>

    @Query("SELECT * FROM bot_logs ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecentLogs(limit: Int): Flow<List<BotLogEntity>>

    @Query("DELETE FROM bot_logs")
    suspend fun clearLogs()

    @Query("DELETE FROM bot_logs WHERE id NOT IN (SELECT id FROM bot_logs ORDER BY timestamp DESC LIMIT 500)")
    suspend fun trimOldLogs()

    // Decision Outcomes
    @Insert
    suspend fun insertOutcome(outcome: DecisionOutcomeEntity)

    @Query("SELECT * FROM decision_outcomes WHERE timestamp >= :since ORDER BY timestamp DESC")
    suspend fun getOutcomesSince(since: Long): List<DecisionOutcomeEntity>

    @Query("SELECT * FROM decision_outcomes ORDER BY timestamp DESC LIMIT 100")
    fun observeRecentOutcomes(): Flow<List<DecisionOutcomeEntity>>

    @Query("DELETE FROM decision_outcomes")
    suspend fun clearOutcomes()
}
