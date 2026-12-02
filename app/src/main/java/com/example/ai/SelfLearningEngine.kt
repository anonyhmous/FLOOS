package com.example.ai

import com.example.data.local.ExperimentArmEntity
import com.example.data.repository.BotRepository
import com.example.data.repository.SettingsRepository
import com.example.model.BotSettings
import com.example.model.LogLevel
import com.example.parser.ArabicNumberParser
import org.json.JSONObject
import kotlin.random.Random

/**
 * Coordinates multi-armed bandit parameter experiments, periodic AI strategy review,
 * and stage-aware play-style adaptation (stages 1..35).
 */
class SelfLearningEngine(
    private val botRepository: BotRepository,
    private val settingsRepository: SettingsRepository,
    private val aiRouter: AiRouter
) {
    private var currentArm: ExperimentArmEntity? = null

    suspend fun getActiveArm(enableExperiments: Boolean): ExperimentArmEntity {
        val arms = botRepository.ensureDefaultExperimentArms()
        if (!enableExperiments) {
            return arms.first().also { currentArm = it }
        }
        val existing = currentArm
        if (existing != null) return existing

        // Epsilon-greedy selection (20% explore least-tested arm, 80% exploit best avgProfitPerMin)
        val chosen = if (Random.nextDouble() < 0.20) {
            arms.minByOrNull { it.cycles } ?: arms.first()
        } else {
            val tested = arms.filter { it.cycles > 0 }
            if (tested.size < arms.size) {
                arms.firstOrNull { it.cycles == 0 } ?: arms.first()
            } else {
                tested.maxByOrNull { it.avgProfitPerMin } ?: arms.first()
            }
        }
        currentArm = chosen
        return chosen
    }

    suspend fun rotateAndScoreArm(cycleProfitPerMin: Double, enableExperiments: Boolean): ExperimentArmEntity {
        val active = getActiveArm(enableExperiments)
        if (cycleProfitPerMin >= 0.0) {
            botRepository.updateExperimentArmOutcome(active.armId, cycleProfitPerMin)
        }
        currentArm = null
        return getActiveArm(enableExperiments)
    }

    fun stageGuidanceHint(stage: Int, hasCashTax: Boolean, hypePct: Double): String {
        return buildString {
            when {
                stage in 1..6 -> append("مرحلة مبكرة ($stage/35): الأولوية لتقوية الضغطة وشهادات العائد السريعة.")
                stage in 7..16 -> append("مرحلة التوسع ($stage/35): وازن بين المشاريع السلبية، مهارة النقر الذكي، وحماية الكاش بالذهب.")
                stage >= 17 -> append("مرحلة متقدمة ($stage/35): ركّز على الصناديق الكبرى وتداول البورصة العالمية والمزاد الإمبراطوري بحذر.")
                else -> append("توازن ديناميكي بين الضغط والمشاريع والأسواق.")
            }
            if (hasCashTax) append(" تنبيه: ضريبة السيولة نشطة — لا تترك كاشاً كبيراً معطلاً.")
            if (hypePct >= 75.0) append(" حماس الضغط مرتفع (${hypePct.toInt()}%) — استغل نافذة الضربات الذهبية.")
        }
    }

    suspend fun runPeriodicReviewIfDue(settings: BotSettings, force: Boolean = false): String? {
        val now = System.currentTimeMillis()
        val lastReview = settingsRepository.getLastReviewAt()
        val intervalMs = settings.aiReviewIntervalMinutes * 60_000L
        if (!force && now - lastReview < intervalMs) return null

        settingsRepository.setLastReviewAt(now)
        val report = botRepository.buildDailyReport()
        val arms = botRepository.ensureDefaultExperimentArms()
        val recentPrices = botRepository.getRecentAssetPrices().take(20)
        val lessons = botRepository.getTopLessons(5)

        val summaryPrompt = buildString {
            appendLine("مراجعة دورية لأداء بوت إمبراطورية الجنيه:")
            appendLine("- متوسط الربح/ساعة: ${ArabicNumberParser.formatCompactArabic(report.profitPerHour)}")
            appendLine("- أفضل قرار: ${report.bestDecision}")
            appendLine("- أسوأ قرار: ${report.worstDecision}")
            appendLine("- نتائج تجارب الاستراتيجية:")
            arms.forEach {
                appendLine("  * ${it.armName}: دورات=${it.cycles}، متوسط ربح/دقيقة=${ArabicNumberParser.formatCompactArabic(it.avgProfitPerMin)}")
            }
            if (recentPrices.isNotEmpty()) {
                appendLine("- أحدث الأسعار:")
                recentPrices.take(8).forEach {
                    appendLine("  * ${it.symbol}: ${ArabicNumberParser.formatCompactArabic(it.price)} (${it.changePct}%) ثقة ${it.confidencePct.toInt()}%")
                }
            }
            if (lessons.isNotEmpty()) {
                appendLine("- الدروس السابقة:")
                lessons.forEach { appendLine("  * ${it.lessonText}") }
            }
            appendLine("""
                أعد JSON فقط يحتوي على:
                {
                  "lesson": "درس عملي مختصر بالعربية لتحسين الربح",
                  "category": "ترقيات|أسواق|ضغط|عام",
                  "adjust_take_profit_pct": ${settings.takeProfitPct},
                  "adjust_stop_loss_pct": ${settings.stopLossPct},
                  "adjust_dip_buy_pct": ${settings.dipBuyThresholdPct}
                }
            """.trimIndent())
        }

        val sysPrompt = "أنت محلل كمي للعبة إمبراطورية الجنيه. أعد JSON فقط وابقِ أي تعديلات ضمن حدود آمنة."
        val res = aiRouter.requestRawJson(settings, sysPrompt, summaryPrompt)
        if (res.isFailure) return null

        return runCatching {
            val raw = res.getOrThrow()
            val start = raw.indexOf('{')
            val end = raw.lastIndexOf('}')
            val obj = JSONObject(if (start >= 0 && end > start) raw.substring(start, end + 1) else raw)
            val lesson = obj.optString("lesson").trim()
            val category = obj.optString("category", "عام").trim()
            if (lesson.isNotBlank()) {
                botRepository.addLesson(category, lesson, impactScore = 1.2)
            }
            // Apply bounded nudges only within hard bounds
            val newTp = obj.optDouble("adjust_take_profit_pct", settings.takeProfitPct.toDouble())
                .toFloat().coerceIn(5f, 35f)
            val newSl = obj.optDouble("adjust_stop_loss_pct", settings.stopLossPct.toDouble())
                .toFloat().coerceIn(3f, 20f)
            val newDip = obj.optDouble("adjust_dip_buy_pct", settings.dipBuyThresholdPct.toDouble())
                .toFloat().coerceIn(1f, 12f)

            settingsRepository.updateSettings {
                it.copy(
                    takeProfitPct = newTp,
                    stopLossPct = newSl,
                    dipBuyThresholdPct = newDip
                )
            }
            botRepository.log(
                LogLevel.AI,
                "مراجعة AI",
                "تم استخلاص درس جديد وضبط المؤشرات",
                lesson.ifBlank { "تم تحديث معايير التداول ضمن الحدود الآمنة" }
            )
            lesson
        }.getOrNull()
    }
}
