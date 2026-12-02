package com.example.model

enum class BotStatus(val arabicLabel: String) {
    RUNNING("يعمل الآن"),
    PAUSED("متوقف مؤقتاً"),
    WAITING_FOR_GAME("بانتظار فتح اللعبة"),
    DRY_RUN("وضع المحاكاة (Dry-Run)"),
    STOPPED("متوقف")
}

enum class GameTab(val arabicLabel: String) {
    HOME("الضغط"),
    UPGRADES("الترقيات"),
    MARKETS("الأسواق"),
    COMPANIES("الشركات"),
    COMMUNITY("المجتمع")
}

enum class DetectedScreen(val arabicLabel: String) {
    HOME("الشاشة الرئيسية - الضغط"),
    UPGRADES("الترقيات والمشاريع"),
    MARKETS_GOLD("مكتب الذهب والعملات"),
    MARKETS_BANK("البنك والقروض"),
    COMPANIES_STOCKS("البورصة العالمية"),
    COMPANIES_PLAYERS("شركات اللاعبين"),
    COMMUNITY("المجتمع والمتصدرون"),
    TASKS_OR_REWARDS("المهام أو الهدايا والعجلة"),
    AUCTION("المزاد الإمبراطوري"),
    POPUP_OR_EVENT("نافذة أو حدث طارئ"),
    OUTSIDE_GAME("خارج اللعبة"),
    UNKNOWN("شاشة غير معروفة")
}

enum class AiProviderType(val displayName: String) {
    GEMINI("Google Gemini (الافتراضي)"),
    CLAUDE("Anthropic Claude"),
    OFF("إيقاف الذكاء (قواعد فقط)")
}

enum class RiskLevel(val arabicLabel: String, val multiplier: Double) {
    CONSERVATIVE("متحفظ", 0.65),
    BALANCED("متوازن", 1.0),
    AGGRESSIVE("هجومي", 1.4)
}

enum class LogLevel(val arabicLabel: String) {
    SUCCESS("نجاح"),
    INFO("معلومة"),
    WARN("تحذير"),
    ERROR("خطأ"),
    AI("ذكاء اصطناعي"),
    DRY_RUN("محاكاة"),
    TRADE("تداول")
}

data class UiRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    fun contains(x: Int, y: Int): Boolean = x in left..right && y in top..bottom
}

data class UiNodeSnapshot(
    val index: Int,
    val viewId: String,
    val className: String,
    val text: String,
    val contentDesc: String,
    val bounds: UiRect,
    val clickable: Boolean,
    val scrollable: Boolean,
    val enabled: Boolean
) {
    val combinedText: String
        get() = listOf(text, contentDesc).filter { it.isNotBlank() }.joinToString(" ").trim()
    val centerX: Int get() = bounds.centerX
    val centerY: Int get() = bounds.centerY
}

data class ScreenSnapshot(
    val packageName: String,
    val screenWidth: Int,
    val screenHeight: Int,
    val nodes: List<UiNodeSnapshot>,
    val signatureHash: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class UpgradeCandidate(
    val title: String,
    val description: String,
    val price: Double,
    val gainPerSec: Double,
    val gainPerTap: Double,
    val currentLevel: Int?,
    val maxLevel: Int?,
    val isSkill: Boolean,
    val isLocked: Boolean,
    val isMaxed: Boolean,
    val tapPointX: Int,
    val tapPointY: Int
) {
    fun paybackSeconds(effectiveTapsPerSec: Double): Double {
        val equivalentPerSec = gainPerSec + (gainPerTap * effectiveTapsPerSec.coerceAtLeast(1.0))
        if (equivalentPerSec <= 0.0) return Double.POSITIVE_INFINITY
        return price / equivalentPerSec
    }
}

data class AssetCandidate(
    val symbol: String,
    val isGoldOrCurrency: Boolean,
    val price: Double,
    val changePct: Double,
    val forecastText: String,
    val confidencePct: Double,
    val ownedUnits: Double,
    val marketValue: Double,
    val netProfitPct: Double,
    val isLocked: Boolean,
    val buy10Point: Pair<Int, Int>?,
    val buy25Point: Pair<Int, Int>?,
    val sell50Point: Pair<Int, Int>?,
    val sellAllPoint: Pair<Int, Int>?,
    val convertToGoldPoint: Pair<Int, Int>?
)

data class DailyTaskSummary(
    val completedCount: Int,
    val totalCount: Int,
    val chestReady: Boolean,
    val chestBounds: UiRect?,
    val leaderboardButtonBounds: UiRect?,
    val clanButtonBounds: UiRect?
)

data class ParsedGameState(
    val detectedScreen: DetectedScreen,
    val cashBalance: Double?,
    val passiveIncomePerSec: Double?,
    val tapGain: Double?,
    val stageNumber: Int?,
    val stageTotal: Int?,
    val stageProgressPct: Double?,
    val hypePct: Double?,
    val hasCashTaxWarning: Boolean,
    val nextTierText: String?,
    val tapButtonBounds: UiRect?,
    val giftsButtonBounds: UiRect?,
    val auctionEnterBounds: UiRect?,
    val auctionBannerVisible: Boolean,
    val dailyTaskSummary: DailyTaskSummary?,
    val upgradeCandidates: List<UpgradeCandidate>,
    val assetCandidates: List<AssetCandidate>,
    val tabBounds: Map<GameTab, UiRect>,
    val dismissXBounds: UiRect?,
    val scrollableBounds: UiRect?
)

data class BotSettings(
    val dryRun: Boolean = false,
    val allowedPackages: Set<String> = DEFAULT_ALLOWED_PACKAGES,
    val enableTapping: Boolean = true,
    val enableUpgrades: Boolean = true,
    val enableSkills: Boolean = true,
    val enableGoldTrading: Boolean = true,
    val enableStockTrading: Boolean = true,
    val enableDailyTasks: Boolean = true,
    val enableGiftsWheel: Boolean = true,
    val enableAuction: Boolean = false,
    val enableBankExploration: Boolean = true,
    val enableClanDonation: Boolean = false,
    val tapRatePerSec: Float = 8.0f,
    val hourlySpendCapPct: Float = 65.0f,
    val dailySpendCapPct: Float = 90.0f,
    val skillMaxSpendPct: Float = 25.0f,
    val takeProfitPct: Float = 14.0f,
    val stopLossPct: Float = 7.5f,
    val dipBuyThresholdPct: Float = 3.5f,
    val marketCheckIntervalSec: Int = 45,
    val auctionMaxSpendPct: Float = 10.0f,
    val clanDonationCapPct: Float = 2.0f,
    val riskLevel: RiskLevel = RiskLevel.BALANCED,
    val aiProvider: AiProviderType = AiProviderType.GEMINI,
    val geminiModel: String = "gemini-3.5-flash-lite",
    val claudeModel: String = "claude-3-5-haiku-latest",
    val aiDailyBudget: Int = 120,
    val aiMonthlyBudget: Int = 2500,
    val aiReviewIntervalMinutes: Int = 20,
    val enableSelfLearningExperiments: Boolean = true,
    val targetExp: Int = 12,
    val aggressiveMode: Boolean = true
) {
    companion object {
        val DEFAULT_ALLOWED_PACKAGES = setOf(
            "org.chromium.webapk",
            "com.android.chrome",
            "com.sec.android.app.sbrowser",
            "com.brave.browser",
            "com.opera.browser",
            "org.mozilla.firefox",
            "com.microsoft.emmx"
        )
    }
}

data class ProfitPoint(
    val timestamp: Long,
    val cash: Double,
    val profitPerMinute: Double
)

data class DailyReportSummary(
    val totalProfit: Double = 0.0,
    val profitPerHour: Double = 0.0,
    val bestDecision: String = "لا توجد بيانات كافية بعد",
    val worstDecision: String = "لا توجد بيانات كافية بعد",
    val cyclesCompleted: Int = 0
)

data class BotRuntimeState(
    val isRunning: Boolean = false,
    val isAccessibilityConnected: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val status: BotStatus = BotStatus.STOPPED,
    val currentPackage: String = "",
    val detectedScreen: DetectedScreen = DetectedScreen.OUTSIDE_GAME,
    val currentCash: Double = 0.0,
    val incomePerSec: Double = 0.0,
    val sessionStartCash: Double? = null,
    val sessionProfit: Double = 0.0,
    val profitPerMinute: Double = 0.0,
    val stageNumber: Int = 0,
    val stageTotal: Int = 35,
    val hypePct: Double = 0.0,
    val cashTaxWarning: Boolean = false,
    val lastActionSummary: String = "جاهز للتشغيل",
    val activeExperimentArm: String = "المتوازن الافتراضي",
    val aiCallsToday: Int = 0,
    val aiCallsMonth: Int = 0,
    val memoryHitRatePct: Int = 0,
    val learnedScreensCount: Int = 0,
    val profitHistory: List<ProfitPoint> = emptyList(),
    val dailyReport: DailyReportSummary = DailyReportSummary(),
    val targetProgressPct: Int = 0,
    val targetEtaText: String = ""
)

data class AiActionStep(
    val doAction: String,
    val targetText: String? = null,
    val x: Int? = null,
    val y: Int? = null,
    val endX: Int? = null,
    val endY: Int? = null,
    val text: String? = null,
    val waitMs: Long? = null
)

data class AiDecision(
    val page: String,
    val reasoningShort: String,
    val confidence: Double,
    val actions: List<AiActionStep>,
    val fromCache: Boolean = false,
    val providerUsed: String = "rules"
)
