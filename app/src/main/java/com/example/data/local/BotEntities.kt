package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "screen_memory",
    indices = [Index(value = ["screenSignature"], unique = true)]
)
data class ScreenMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val screenSignature: String,
    val pageName: String,
    val actionJson: String,
    val reasoningShort: String,
    val attempts: Int = 1,
    val successes: Int = 0,
    val avgCashDelta: Double = 0.0,
    val avgIncomeDelta: Double = 0.0,
    val confidenceScore: Double = 0.5,
    val lastUsedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "asset_prices",
    indices = [Index(value = ["symbol", "timestamp"])]
)
data class AssetPriceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val symbol: String,
    val isGoldOrCurrency: Boolean,
    val price: Double,
    val changePct: Double,
    val confidencePct: Double,
    val forecastText: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "lessons_learned")
data class LessonLearnedEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val lessonText: String,
    val impactScore: Double = 1.0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "experiment_arms")
data class ExperimentArmEntity(
    @PrimaryKey val armId: String,
    val armName: String,
    val tapRateMultiplier: Float,
    val paybackHorizonSec: Double,
    val dipThresholdPct: Float,
    val takeProfitPct: Float,
    val stopLossPct: Float,
    val skillBudgetPct: Float,
    val cycles: Int = 0,
    val totalProfitPerMin: Double = 0.0,
    val avgProfitPerMin: Double = 0.0,
    val lastTestedAt: Long = 0L
)

@Entity(
    tableName = "bot_logs",
    indices = [Index(value = ["timestamp"])]
)
data class BotLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val level: String,
    val category: String,
    val title: String,
    val detail: String,
    val cashDelta: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "decision_outcomes",
    indices = [Index(value = ["timestamp"])]
)
data class DecisionOutcomeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actionType: String,
    val targetLabel: String,
    val stage: Int,
    val cashBefore: Double,
    val cashAfter: Double,
    val incomeBefore: Double,
    val incomeAfter: Double,
    val profitPerMin: Double,
    val timestamp: Long = System.currentTimeMillis()
)
