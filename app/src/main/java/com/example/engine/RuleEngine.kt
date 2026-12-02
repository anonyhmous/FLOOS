package com.example.engine

import com.example.data.local.ExperimentArmEntity
import com.example.data.repository.BotRepository
import com.example.model.AssetCandidate
import com.example.model.BotSettings
import com.example.model.DetectedScreen
import com.example.model.GameTab
import com.example.model.ParsedGameState
import com.example.model.ScreenSnapshot
import com.example.model.UpgradeCandidate
import com.example.parser.ArabicNumberParser
import com.example.safety.SafetyGuard
import com.example.safety.SpendingGuard
import kotlin.math.abs

sealed class PlannedBotAction {
    data class TapBurst(val centerX: Int, val centerY: Int, val count: Int, val intervalMs: Long) : PlannedBotAction()
    data class TapPoint(val x: Int, val y: Int, val label: String, val expectedSpend: Double = 0.0, val category: String = "نقر") : PlannedBotAction()
    data class Swipe(val startX: Int, val startY: Int, val endX: Int, val endY: Int, val label: String) : PlannedBotAction()
    data class SwitchTab(val tab: GameTab, val x: Int, val y: Int) : PlannedBotAction()
    data object Back : PlannedBotAction()
    data class ConsultAi(val reason: String, val needScreenshot: Boolean) : PlannedBotAction()
    data class IdleWait(val ms: Long, val reason: String) : PlannedBotAction()
}

class RuleEngine(
    private val botRepository: BotRepository,
    private val spendingGuard: SpendingGuard
) {
    private var lastUpgradesVisitAt = 0L
    private var lastMarketsVisitAt = 0L
    private var lastStocksVisitAt = 0L
    private var lastGiftsVisitAt = 0L
    private var lastDailyTaskCheckAt = 0L
    private var competitorCheckedAt = 0L
    private var communityBackCount = 0
    private val assetCooldowns = mutableMapOf<String, Long>()
    private var upgradeScrollCount = 0

    suspend fun decideNextAction(
        snapshot: ScreenSnapshot,
        state: ParsedGameState,
        settings: BotSettings,
        arm: ExperimentArmEntity,
        knownCash: Double
    ): PlannedBotAction {
        val now = System.currentTimeMillis()
        val cash = state.cashBalance ?: knownCash

        // 1. Dismiss floating high-risk warning '×' or handle unknown popup
        if (state.detectedScreen == DetectedScreen.COMPANIES_STOCKS && state.dismissXBounds != null) {
            return PlannedBotAction.TapPoint(
                state.dismissXBounds.centerX,
                state.dismissXBounds.centerY,
                "إغلاق تنبيه المخاطر في البورصة"
            )
        }

        if (state.detectedScreen == DetectedScreen.POPUP_OR_EVENT || state.detectedScreen == DetectedScreen.UNKNOWN) {
            return PlannedBotAction.ConsultAi(
                reason = "شاشة أو نافذة غير مألوفة تتطلب فهماً ذكياً",
                needScreenshot = snapshot.nodes.count { it.combinedText.isNotBlank() } < 5
            )
        }

        // 2. Auction screen: only enter/bid if enabled and AI confirms positive EV within cap
        if (state.detectedScreen == DetectedScreen.AUCTION) {
            return if (settings.enableAuction) {
                PlannedBotAction.ConsultAi(
                    reason = "تقييم القيمة المتوقعة للمزاد الإمبراطوري ضمن سقف ${settings.auctionMaxSpendPct.toInt()}%",
                    needScreenshot = false
                )
            } else {
                navigateHomeOrBack(state)
            }
        }

        // 3. Bank & Loans screen: explore safely with AI before taking any loan
        if (state.detectedScreen == DetectedScreen.MARKETS_BANK) {
            return if (settings.enableBankExploration) {
                PlannedBotAction.ConsultAi(
                    reason = "دراسة شروط البنك والقروض والتأكد من صافي الفائدة ضمن حد المخاطرة",
                    needScreenshot = false
                )
            } else {
                navigateHomeOrBack(state)
            }
        }

        // 4. Tasks / Rewards / Wheel screen
        if (state.detectedScreen == DetectedScreen.TASKS_OR_REWARDS) {
            val safeClaimNode = snapshot.nodes.firstOrNull { node ->
                val norm = ArabicNumberParser.normalizeArabic(node.combinedText)
                val isClaim = norm.contains("تدوير مجاني") || norm.contains("لف مجاني") ||
                    norm.contains("استلام") || norm.contains("فتح الصندوق") || norm.contains("هديه مجانيه")
                isClaim && !SafetyGuard.isNodeBlocked(node, snapshot.screenHeight)
            }
            if (safeClaimNode != null) {
                return PlannedBotAction.TapPoint(
                    safeClaimNode.centerX,
                    safeClaimNode.centerY,
                    "استلام مكافأة أو لفة مجانية: ${safeClaimNode.combinedText.take(24)}"
                )
            }
            return PlannedBotAction.ConsultAi(
                reason = "التحقق من شاشة الهدايا والعجلة",
                needScreenshot = false
            )
        }

        // 5. Upgrades screen logic
        if (state.detectedScreen == DetectedScreen.UPGRADES) {
            return handleUpgradesScreen(state, settings, arm, cash)
        }

        // 6. Markets (Gold & Currencies) screen logic
        if (state.detectedScreen == DetectedScreen.MARKETS_GOLD) {
            return handleMarketsScreen(snapshot, state, settings, arm, cash, now)
        }

        // 7. Companies (Global Stocks) screen logic
        if (state.detectedScreen == DetectedScreen.COMPANIES_STOCKS) {
            return handleStocksScreen(snapshot, state, settings, arm, cash, now)
        }

        // 8. Community screen (only for the daily competitor-check task, once per 6 hours)
        if (state.detectedScreen == DetectedScreen.COMMUNITY) {
            val h = snapshot.screenHeight
            val editing = snapshot.nodes.any {
                it.className.contains("EditText") ||
                    ArabicNumberParser.normalizeArabic(it.combinedText).trim() == "حفظ"
            }
            if (editing) {
                if (communityBackCount < 1) {
                    communityBackCount++
                    return PlannedBotAction.Back
                }
                return navigateHomeOrBack(state)
            }
            communityBackCount = 0
            if (now - competitorCheckedAt < 21_600_000L) return navigateHomeOrBack(state)
            val row = snapshot.nodes
                .filter { n ->
                    n.bounds.top > h * 0.45 && n.bounds.top < h * 0.85 &&
                        ArabicNumberParser.normalizeArabic(n.combinedText).contains("الامبراطوريه") &&
                        !SafetyGuard.isNodeBlocked(n, h)
                }
                .minByOrNull { it.bounds.top }
            if (row != null) {
                competitorCheckedAt = now
                lastDailyTaskCheckAt = now
                return PlannedBotAction.TapPoint(
                    row.centerX,
                    row.centerY,
                    "فحص ملف منافس في المتصدرين للمهمة اليومية"
                )
            }
            return navigateHomeOrBack(state)
        }

        // 9. HOME screen orchestration
        if (state.detectedScreen == DetectedScreen.HOME) {
            // 9a. Daily tasks chest ready (5/5)
            val tasks = state.dailyTaskSummary
            if (settings.enableDailyTasks && tasks != null && tasks.chestReady && tasks.chestBounds != null) {
                return PlannedBotAction.TapPoint(
                    tasks.chestBounds.centerX,
                    tasks.chestBounds.centerY,
                    "فتح صندوق المهام اليومية 5/5"
                )
            }

            // 9b. Periodic Gifts / Wheel check (every 10 minutes)
            if (settings.enableGiftsWheel && state.giftsButtonBounds != null && now - lastGiftsVisitAt > 600_000L) {
                lastGiftsVisitAt = now
                return PlannedBotAction.TapPoint(
                    state.giftsButtonBounds.centerX,
                    state.giftsButtonBounds.centerY,
                    "فحص الهدايا والعجلة المجانية"
                )
            }

            // 9c. Daily Auction check (if visible & enabled)
            if (settings.enableAuction && state.auctionBannerVisible && state.auctionEnterBounds != null) {
                return PlannedBotAction.ConsultAi(
                    reason = "ظهور المزاد الإمبراطوري — تقييم الجدوى قبل الدخول",
                    needScreenshot = false
                )
            }

            // 9d. Check daily tasks leaderboard visit (every 15 mins if incomplete)
            if (settings.enableDailyTasks && tasks != null && tasks.completedCount < 5 &&
                tasks.leaderboardButtonBounds != null && now - lastDailyTaskCheckAt > 900_000L &&
                now - competitorCheckedAt > 21_600_000L
            ) {
                lastDailyTaskCheckAt = now
                return PlannedBotAction.TapPoint(
                    tasks.leaderboardButtonBounds.centerX,
                    tasks.leaderboardButtonBounds.centerY,
                    "فتح المتصدرين لإنجاز مهمة المنافس"
                )
            }

            // 9e. Cash-tax protection or scheduled Upgrades check
            val upgradeInterval = if (settings.aggressiveMode) 12_000L else if (state.hasCashTaxWarning) 15_000L else 35_000L
            if (settings.enableUpgrades && now - lastUpgradesVisitAt > upgradeInterval) {
                state.tabBounds[GameTab.UPGRADES]?.let { rect ->
                    lastUpgradesVisitAt = now
                    upgradeScrollCount = 0
                    return PlannedBotAction.SwitchTab(GameTab.UPGRADES, rect.centerX, rect.centerY)
                }
            }

            // 9f. Scheduled Gold/Currencies check
            val marketIntervalMs = (if (settings.aggressiveMode) minOf(settings.marketCheckIntervalSec, 25) else settings.marketCheckIntervalSec) * 1000L
            if (settings.enableGoldTrading && now - lastMarketsVisitAt > marketIntervalMs) {
                state.tabBounds[GameTab.MARKETS]?.let { rect ->
                    lastMarketsVisitAt = now
                    return PlannedBotAction.SwitchTab(GameTab.MARKETS, rect.centerX, rect.centerY)
                }
            }

            // 9g. Scheduled Stocks check
            if (settings.enableStockTrading && now - lastStocksVisitAt > (marketIntervalMs + 15_000L)) {
                state.tabBounds[GameTab.COMPANIES]?.let { rect ->
                    lastStocksVisitAt = now
                    return PlannedBotAction.SwitchTab(GameTab.COMPANIES, rect.centerX, rect.centerY)
                }
            }

            // 9h. Default high-speed tapping burst on Home
            if (settings.enableTapping && state.tapButtonBounds != null) {
                val baseTapRate = if (settings.aggressiveMode) maxOf(settings.tapRatePerSec, 10f) else settings.tapRatePerSec
                val effectiveRate = (baseTapRate * arm.tapRateMultiplier).coerceIn(1f, if (settings.aggressiveMode) 14f else 10f)
                val intervalMs = (1000f / effectiveRate).toLong().coerceIn(95L, 1000L)
                val burstCount = if ((state.hypePct ?: 0.0) >= 65.0) 14 else 10
                return PlannedBotAction.TapBurst(
                    centerX = state.tapButtonBounds.centerX,
                    centerY = state.tapButtonBounds.centerY,
                    count = burstCount,
                    intervalMs = intervalMs
                )
            }
        }

        return PlannedBotAction.IdleWait(800L, "مراقبة الشاشة الحالية")
    }

    private fun handleUpgradesScreen(
        state: ParsedGameState,
        settings: BotSettings,
        arm: ExperimentArmEntity,
        cash: Double
    ): PlannedBotAction {
        val effectiveTps = (settings.tapRatePerSec * arm.tapRateMultiplier).toDouble().coerceAtLeast(1.0)
        val cashBuffer = if (state.hasCashTaxWarning) cash * 0.05 else cash * 0.12
        val spendableCash = (cash - cashBuffer).coerceAtLeast(0.0)

        val affordable = state.upgradeCandidates
            .filter { !it.isLocked && !it.isMaxed && it.price > 0.0 && it.price <= spendableCash }
            .filter { cand ->
                if (cand.isSkill) {
                    settings.enableSkills && cand.price <= cash * (arm.skillBudgetPct / 100.0)
                } else {
                    cand.paybackSeconds(effectiveTps) <= arm.paybackHorizonSec * 4.0 || state.hasCashTaxWarning
                }
            }
            .filter { spendingGuard.canSpend(it.price, cash, settings) }

        val best: UpgradeCandidate? = affordable.minByOrNull { cand ->
            if (cand.isSkill) {
                // Prioritize smart skills early when within budget
                cand.price / (cash.coerceAtLeast(1.0)) * 50.0
            } else {
                cand.paybackSeconds(effectiveTps)
            }
        }

        if (best != null) {
            return PlannedBotAction.TapPoint(
                x = best.tapPointX,
                y = best.tapPointY,
                label = "شراء ترقية: ${best.title.take(28)} (${ArabicNumberParser.formatCompactArabic(best.price)})",
                expectedSpend = best.price,
                category = "ترقية"
            )
        }

        if (upgradeScrollCount < 2 && state.scrollableBounds != null) {
            upgradeScrollCount++
            val sb = state.scrollableBounds
            return PlannedBotAction.Swipe(
                startX = sb.centerX,
                startY = (sb.bottom - sb.height * 0.25f).toInt(),
                endX = sb.centerX,
                endY = (sb.top + sb.height * 0.25f).toInt(),
                label = "تمرير قائمة الترقيات للبحث عن فرص أفضل"
            )
        }

        return navigateHomeOrBack(state)
    }

    private suspend fun handleMarketsScreen(
        snapshot: ScreenSnapshot,
        state: ParsedGameState,
        settings: BotSettings,
        arm: ExperimentArmEntity,
        cash: Double,
        now: Long
    ): PlannedBotAction {
        return evaluateAndTradeAssets(
            assets = state.assetCandidates,
            state = state,
            settings = settings,
            arm = arm,
            cash = cash,
            now = now
        ) ?: navigateHomeOrBack(state)
    }

    private suspend fun handleStocksScreen(
        snapshot: ScreenSnapshot,
        state: ParsedGameState,
        settings: BotSettings,
        arm: ExperimentArmEntity,
        cash: Double,
        now: Long
    ): PlannedBotAction {
        return evaluateAndTradeAssets(
            assets = state.assetCandidates,
            state = state,
            settings = settings,
            arm = arm,
            cash = cash,
            now = now
        ) ?: navigateHomeOrBack(state)
    }

    private suspend fun evaluateAndTradeAssets(
        assets: List<AssetCandidate>,
        state: ParsedGameState,
        settings: BotSettings,
        arm: ExperimentArmEntity,
        cash: Double,
        now: Long
    ): PlannedBotAction? {
        for (asset in assets) {
            if (asset.price > 0) {
                botRepository.recordAssetPrice(
                    symbol = asset.symbol,
                    isGoldOrCurrency = asset.isGoldOrCurrency,
                    price = asset.price,
                    changePct = asset.changePct,
                    confidencePct = asset.confidencePct,
                    forecastText = asset.forecastText
                )
            }
        }

        val effectiveTp = (settings.takeProfitPct + arm.takeProfitPct) / 2.0
        val effectiveSl = (settings.stopLossPct + arm.stopLossPct) / 2.0
        val effectiveDip = ((settings.dipBuyThresholdPct + arm.dipThresholdPct) / 2.0) *
            (1.0 / settings.riskLevel.multiplier)

        for (asset in assets) {
            if (asset.isLocked) continue
            val lastTradeAt = assetCooldowns[asset.symbol] ?: 0L
            if (now - lastTradeAt < 60_000L) continue

            // Take-profit or Stop-loss check on owned holdings
            if (asset.ownedUnits > 0.0 || asset.marketValue > 0.0) {
                if (asset.netProfitPct >= effectiveTp) {
                    val btn = asset.sell50Point ?: asset.sellAllPoint
                    if (btn != null) {
                        assetCooldowns[asset.symbol] = now
                        return PlannedBotAction.TapPoint(
                            btn.first,
                            btn.second,
                            "جني أرباح ${asset.symbol} (+${String.format("%.1f", asset.netProfitPct)}%)",
                            category = "تداول"
                        )
                    }
                }
                if (asset.netProfitPct <= -effectiveSl) {
                    val btn = asset.sellAllPoint ?: asset.sell50Point
                    if (btn != null) {
                        assetCooldowns[asset.symbol] = now
                        return PlannedBotAction.TapPoint(
                            btn.first,
                            btn.second,
                            "وقف خسارة ${asset.symbol} (${String.format("%.1f", asset.netProfitPct)}%)",
                            category = "تداول"
                        )
                    }
                }
            }

            // Evaluate buy signals: rolling average dip + analyst bullish forecast + confidence
            val avgPrice = botRepository.getRollingAveragePrice(asset.symbol)
            val dipFromAvgPct = if (avgPrice != null && avgPrice > 0.0 && asset.price > 0.0) {
                ((avgPrice - asset.price) / avgPrice) * 100.0
            } else 0.0

            val normForecast = ArabicNumberParser.normalizeArabic(asset.forecastText)
            val bullishKeyword = normForecast.contains("قاع") || normForecast.contains("دخول تدريجي") ||
                normForecast.contains("صعود") || normForecast.contains("شراء")
            val bearishKeyword = normForecast.contains("قمه") || normForecast.contains("هبوط") ||
                normForecast.contains("تصحيح")

            val goodBuySignal = !bearishKeyword && (
                (bullishKeyword && asset.confidencePct >= 55.0) ||
                    dipFromAvgPct >= effectiveDip ||
                    asset.changePct <= -effectiveDip ||
                    (state.hasCashTaxWarning && asset.isGoldOrCurrency && asset.symbol.contains("GOLD", true))
                )

            // Concentration cap awareness: avoid buying if owned value already exceeds ~25% of cash+holdings
            val concentrationTooHigh = asset.marketValue > (cash + asset.marketValue) * 0.25

            if (goodBuySignal && !concentrationTooHigh && cash > 100.0) {
                val spendPct = if (asset.buy10Point != null && dipFromAvgPct < effectiveDip * 1.5) 0.10 else 0.25
                val estSpend = cash * spendPct
                if (spendingGuard.canSpend(estSpend, cash, settings)) {
                    val btn = if (spendPct <= 0.12) (asset.buy10Point ?: asset.buy25Point) else (asset.buy25Point ?: asset.buy10Point)
                    if (btn != null) {
                        assetCooldowns[asset.symbol] = now
                        return PlannedBotAction.TapPoint(
                            btn.first,
                            btn.second,
                            "شراء ${asset.symbol} (ثقة ${asset.confidencePct.toInt()}%، تراجع ${String.format("%.1f", abs(dipFromAvgPct))}%)",
                            expectedSpend = estSpend,
                            category = "تداول"
                        )
                    }
                }
            }
        }
        return null
    }

    private fun navigateHomeOrBack(state: ParsedGameState): PlannedBotAction {
        state.tabBounds[GameTab.HOME]?.let { rect ->
            return PlannedBotAction.SwitchTab(GameTab.HOME, rect.centerX, rect.centerY)
        }
        return PlannedBotAction.Back
    }
}
