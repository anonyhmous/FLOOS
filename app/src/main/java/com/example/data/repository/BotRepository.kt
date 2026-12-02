package com.example.data.repository

import com.example.data.local.AssetPriceEntity
import com.example.data.local.BotDao
import com.example.data.local.BotLogEntity
import com.example.data.local.DecisionOutcomeEntity
import com.example.data.local.ExperimentArmEntity
import com.example.data.local.LessonLearnedEntity
import com.example.data.local.ScreenMemoryEntity
import com.example.model.DailyReportSummary
import com.example.model.LogLevel
import com.example.parser.ArabicNumberParser
import kotlinx.coroutines.flow.Flow

class BotRepository(private val dao: BotDao) {

    val logsFlow: Flow<List<BotLogEntity>> = dao.observeLogs()
    val recentFiveLogsFlow: Flow<List<BotLogEntity>> = dao.observeRecentLogs(5)
    val lessonsFlow: Flow<List<LessonLearnedEntity>> = dao.observeLessons()
    val learnedCountFlow: Flow<Int> = dao.observeMemoryCount()
    val experimentArmsFlow: Flow<List<ExperimentArmEntity>> = dao.observeExperimentArms()
    val recentOutcomesFlow: Flow<List<DecisionOutcomeEntity>> = dao.observeRecentOutcomes()

    suspend fun log(
        level: LogLevel,
        category: String,
        title: String,
        detail: String,
        cashDelta: Double = 0.0
    ) {
        dao.insertLog(
            BotLogEntity(
                level = level.name,
                category = category,
                title = title,
                detail = detail,
                cashDelta = cashDelta
            )
        )
        dao.trimOldLogs()
    }

    suspend fun clearLogs() = dao.clearLogs()

    suspend fun getMemory(signature: String): ScreenMemoryEntity? =
        dao.getMemoryBySignature(signature)

    suspend fun saveOrReinforceMemory(
        signature: String,
        pageName: String,
        actionJson: String,
        reasoningShort: String,
        succeeded: Boolean,
        cashDelta: Double,
        incomeDelta: Double
    ) {
        val existing = dao.getMemoryBySignature(signature)
        if (existing == null) {
            dao.upsertMemory(
                ScreenMemoryEntity(
                    screenSignature = signature,
                    pageName = pageName,
                    actionJson = actionJson,
                    reasoningShort = reasoningShort,
                    attempts = 1,
                    successes = if (succeeded) 1 else 0,
                    avgCashDelta = cashDelta,
                    avgIncomeDelta = incomeDelta,
                    confidenceScore = if (succeeded) 0.72 else 0.25,
                    lastUsedAt = System.currentTimeMillis()
                )
            )
        } else {
            val nextAttempts = existing.attempts + 1
            val nextSuccesses = existing.successes + if (succeeded) 1 else 0
            val nextCash = (existing.avgCashDelta * existing.attempts + cashDelta) / nextAttempts
            val nextIncome = (existing.avgIncomeDelta * existing.attempts + incomeDelta) / nextAttempts
            val rawSuccessRate = nextSuccesses.toDouble() / nextAttempts
            val score = (0.3 * existing.confidenceScore + 0.7 * rawSuccessRate).coerceIn(0.05, 0.99)
            dao.upsertMemory(
                existing.copy(
                    actionJson = if (succeeded || score >= existing.confidenceScore) actionJson else existing.actionJson,
                    reasoningShort = reasoningShort.ifBlank { existing.reasoningShort },
                    attempts = nextAttempts,
                    successes = nextSuccesses,
                    avgCashDelta = nextCash,
                    avgIncomeDelta = nextIncome,
                    confidenceScore = score,
                    lastUsedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun clearAllMemory() {
        dao.clearScreenMemory()
        dao.clearLessons()
        dao.clearOutcomes()
    }

    suspend fun recordAssetPrice(
        symbol: String,
        isGoldOrCurrency: Boolean,
        price: Double,
        changePct: Double,
        confidencePct: Double,
        forecastText: String
    ) {
        if (price <= 0.0) return
        dao.insertAssetPrice(
            AssetPriceEntity(
                symbol = symbol,
                isGoldOrCurrency = isGoldOrCurrency,
                price = price,
                changePct = changePct,
                confidencePct = confidencePct,
                forecastText = forecastText
            )
        )
        val sevenDaysAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        dao.pruneOldAssetPrices(sevenDaysAgo)
    }

    suspend fun getRollingAveragePrice(symbol: String): Double? {
        val recent = dao.getRecentPricesForAsset(symbol, 20)
        if (recent.size < 2) return null
        return recent.map { it.price }.average()
    }

    suspend fun getRecentAssetPrices(): List<AssetPriceEntity> = dao.getRecentAssetPrices()

    suspend fun addLesson(category: String, lessonText: String, impactScore: Double = 1.0) {
        if (lessonText.isBlank()) return
        dao.insertLesson(
            LessonLearnedEntity(
                category = category,
                lessonText = lessonText.trim(),
                impactScore = impactScore
            )
        )
    }

    suspend fun getTopLessons(limit: Int = 8): List<LessonLearnedEntity> = dao.getTopLessons(limit)

    suspend fun ensureDefaultExperimentArms(): List<ExperimentArmEntity> {
        val existing = dao.getAllExperimentArms()
        if (existing.isNotEmpty()) return existing
        val defaults = listOf(
            ExperimentArmEntity(
                armId = "balanced",
                armName = "متوازن (الافتراضي)",
                tapRateMultiplier = 1.0f,
                paybackHorizonSec = 180.0,
                dipThresholdPct = 3.5f,
                takeProfitPct = 14.0f,
                stopLossPct = 7.5f,
                skillBudgetPct = 25.0f
            ),
            ExperimentArmEntity(
                armId = "fast_tap_compound",
                armName = "ضغط سريع + عائد فوري",
                tapRateMultiplier = 1.15f,
                paybackHorizonSec = 90.0,
                dipThresholdPct = 2.5f,
                takeProfitPct = 10.0f,
                stopLossPct = 6.0f,
                skillBudgetPct = 30.0f
            ),
            ExperimentArmEntity(
                armId = "passive_gold_shield",
                armName = "مشاريع سلبية + تحوط ذهب",
                tapRateMultiplier = 0.85f,
                paybackHorizonSec = 320.0,
                dipThresholdPct = 4.5f,
                takeProfitPct = 18.0f,
                stopLossPct = 8.5f,
                skillBudgetPct = 20.0f
            ),
            ExperimentArmEntity(
                armId = "swing_trader",
                armName = "تداول نشط بالبورصة والذهب",
                tapRateMultiplier = 0.95f,
                paybackHorizonSec = 160.0,
                dipThresholdPct = 2.0f,
                takeProfitPct = 9.0f,
                stopLossPct = 5.5f,
                skillBudgetPct = 22.0f
            )
        )
        dao.upsertExperimentArms(defaults)
        return defaults
    }

    suspend fun updateExperimentArmOutcome(armId: String, profitPerMin: Double) {
        val arms = dao.getAllExperimentArms()
        val arm = arms.find { it.armId == armId } ?: return
        val nextCycles = arm.cycles + 1
        val nextTotal = arm.totalProfitPerMin + profitPerMin
        dao.upsertExperimentArm(
            arm.copy(
                cycles = nextCycles,
                totalProfitPerMin = nextTotal,
                avgProfitPerMin = nextTotal / nextCycles,
                lastTestedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun recordDecisionOutcome(
        actionType: String,
        targetLabel: String,
        stage: Int,
        cashBefore: Double,
        cashAfter: Double,
        incomeBefore: Double,
        incomeAfter: Double,
        profitPerMin: Double
    ) {
        dao.insertOutcome(
            DecisionOutcomeEntity(
                actionType = actionType,
                targetLabel = targetLabel,
                stage = stage,
                cashBefore = cashBefore,
                cashAfter = cashAfter,
                incomeBefore = incomeBefore,
                incomeAfter = incomeAfter,
                profitPerMin = profitPerMin
            )
        )
    }

    suspend fun buildDailyReport(): DailyReportSummary {
        val since24h = System.currentTimeMillis() - 24L * 60 * 60 * 1000
        val outcomes = dao.getOutcomesSince(since24h)
        if (outcomes.isEmpty()) return DailyReportSummary()

        val totalProfit = outcomes.sumOf { (it.cashAfter - it.cashBefore).coerceAtLeast(0.0) }
        val avgPerMin = outcomes.map { it.profitPerMin }.average().coerceAtLeast(0.0)
        val best = outcomes.maxByOrNull { (it.incomeAfter - it.incomeBefore) * 60.0 + (it.cashAfter - it.cashBefore) }
        val worst = outcomes.minByOrNull { (it.incomeAfter - it.incomeBefore) * 60.0 + (it.cashAfter - it.cashBefore) }

        val bestStr = best?.let {
            "${it.targetLabel} (+${ArabicNumberParser.formatCompactArabic((it.incomeAfter - it.incomeBefore).coerceAtLeast(0.0))}/ث)"
        } ?: "—"
        val worstStr = worst?.let {
            "${it.targetLabel} (${ArabicNumberParser.formatCompactArabic(it.cashAfter - it.cashBefore)})"
        } ?: "—"

        return DailyReportSummary(
            totalProfit = totalProfit,
            profitPerHour = avgPerMin * 60.0,
            bestDecision = bestStr,
            worstDecision = worstStr,
            cyclesCompleted = outcomes.size
        )
    }
}
