package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AiProviderType
import com.example.model.BotSettings
import com.example.model.RiskLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.botSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "emperor_bot_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DRY_RUN = booleanPreferencesKey("dry_run_v2")
        val ALLOWED_PACKAGES = stringSetPreferencesKey("allowed_packages")
        val ENABLE_TAPPING = booleanPreferencesKey("enable_tapping")
        val ENABLE_UPGRADES = booleanPreferencesKey("enable_upgrades")
        val ENABLE_SKILLS = booleanPreferencesKey("enable_skills")
        val ENABLE_GOLD = booleanPreferencesKey("enable_gold")
        val ENABLE_STOCKS = booleanPreferencesKey("enable_stocks")
        val ENABLE_DAILY_TASKS = booleanPreferencesKey("enable_daily_tasks")
        val ENABLE_GIFTS = booleanPreferencesKey("enable_gifts")
        val ENABLE_AUCTION = booleanPreferencesKey("enable_auction")
        val ENABLE_BANK = booleanPreferencesKey("enable_bank")
        val ENABLE_CLAN_DONATION = booleanPreferencesKey("enable_clan_donation")

        val TAP_RATE = floatPreferencesKey("tap_rate")
        val HOURLY_SPEND_CAP = floatPreferencesKey("hourly_spend_cap")
        val DAILY_SPEND_CAP = floatPreferencesKey("daily_spend_cap")
        val SKILL_SPEND_CAP = floatPreferencesKey("skill_spend_cap")
        val TAKE_PROFIT = floatPreferencesKey("take_profit")
        val STOP_LOSS = floatPreferencesKey("stop_loss")
        val DIP_BUY = floatPreferencesKey("dip_buy")
        val MARKET_INTERVAL = intPreferencesKey("market_interval")
        val TARGET_E = intPreferencesKey("target_exp")
        val AGGRESSIVE = booleanPreferencesKey("aggressive_mode")
        val AUCTION_CAP = floatPreferencesKey("auction_cap")
        val CLAN_CAP = floatPreferencesKey("clan_cap")
        val RISK_LEVEL = stringPreferencesKey("risk_level")

        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val CLAUDE_MODEL = stringPreferencesKey("claude_model")
        val AI_DAILY_BUDGET = intPreferencesKey("ai_daily_budget")
        val AI_MONTHLY_BUDGET = intPreferencesKey("ai_monthly_budget")
        val AI_REVIEW_INTERVAL = intPreferencesKey("ai_review_interval")
        val SELF_LEARNING = booleanPreferencesKey("self_learning")

        // Quota & spending counters
        val AI_DAY_KEY = stringPreferencesKey("ai_day_key")
        val AI_DAY_COUNT = intPreferencesKey("ai_day_count")
        val AI_MONTH_KEY = stringPreferencesKey("ai_month_key")
        val AI_MONTH_COUNT = intPreferencesKey("ai_month_count")
        val LAST_REVIEW_AT = longPreferencesKey("last_review_at")
    }

    val settingsFlow: Flow<BotSettings> = context.botSettingsDataStore.data.map { prefs ->
        BotSettings(
            dryRun = prefs[Keys.DRY_RUN] ?: false,
            allowedPackages = prefs[Keys.ALLOWED_PACKAGES] ?: BotSettings.DEFAULT_ALLOWED_PACKAGES,
            enableTapping = prefs[Keys.ENABLE_TAPPING] ?: true,
            enableUpgrades = prefs[Keys.ENABLE_UPGRADES] ?: true,
            enableSkills = prefs[Keys.ENABLE_SKILLS] ?: true,
            enableGoldTrading = prefs[Keys.ENABLE_GOLD] ?: true,
            enableStockTrading = prefs[Keys.ENABLE_STOCKS] ?: true,
            enableDailyTasks = prefs[Keys.ENABLE_DAILY_TASKS] ?: true,
            enableGiftsWheel = prefs[Keys.ENABLE_GIFTS] ?: true,
            enableAuction = prefs[Keys.ENABLE_AUCTION] ?: false,
            enableBankExploration = prefs[Keys.ENABLE_BANK] ?: true,
            enableClanDonation = prefs[Keys.ENABLE_CLAN_DONATION] ?: false,
            tapRatePerSec = prefs[Keys.TAP_RATE] ?: 8.0f,
            hourlySpendCapPct = prefs[Keys.HOURLY_SPEND_CAP] ?: 65.0f,
            dailySpendCapPct = prefs[Keys.DAILY_SPEND_CAP] ?: 90.0f,
            skillMaxSpendPct = prefs[Keys.SKILL_SPEND_CAP] ?: 25.0f,
            takeProfitPct = prefs[Keys.TAKE_PROFIT] ?: 14.0f,
            stopLossPct = prefs[Keys.STOP_LOSS] ?: 7.5f,
            dipBuyThresholdPct = prefs[Keys.DIP_BUY] ?: 3.5f,
            marketCheckIntervalSec = prefs[Keys.MARKET_INTERVAL] ?: 45,
            targetExp = prefs[Keys.TARGET_E] ?: 12,
            aggressiveMode = prefs[Keys.AGGRESSIVE] ?: true,
            auctionMaxSpendPct = prefs[Keys.AUCTION_CAP] ?: 10.0f,
            clanDonationCapPct = prefs[Keys.CLAN_CAP] ?: 2.0f,
            riskLevel = prefs[Keys.RISK_LEVEL]?.let { runCatching { RiskLevel.valueOf(it) }.getOrNull() }
                ?: RiskLevel.BALANCED,
            aiProvider = prefs[Keys.AI_PROVIDER]?.let { runCatching { AiProviderType.valueOf(it) }.getOrNull() }
                ?: AiProviderType.GEMINI,
            geminiModel = prefs[Keys.GEMINI_MODEL] ?: "gemini-3.5-flash-lite",
            claudeModel = prefs[Keys.CLAUDE_MODEL] ?: "claude-3-5-haiku-latest",
            aiDailyBudget = prefs[Keys.AI_DAILY_BUDGET] ?: 120,
            aiMonthlyBudget = prefs[Keys.AI_MONTHLY_BUDGET] ?: 2500,
            aiReviewIntervalMinutes = prefs[Keys.AI_REVIEW_INTERVAL] ?: 20,
            enableSelfLearningExperiments = prefs[Keys.SELF_LEARNING] ?: true
        )
    }

    suspend fun updateSettings(transform: (BotSettings) -> BotSettings) {
        val current = settingsFlow.first()
        val updated = transform(current)
        context.botSettingsDataStore.edit { prefs ->
            prefs[Keys.DRY_RUN] = updated.dryRun
            prefs[Keys.ALLOWED_PACKAGES] = updated.allowedPackages
            prefs[Keys.ENABLE_TAPPING] = updated.enableTapping
            prefs[Keys.ENABLE_UPGRADES] = updated.enableUpgrades
            prefs[Keys.ENABLE_SKILLS] = updated.enableSkills
            prefs[Keys.ENABLE_GOLD] = updated.enableGoldTrading
            prefs[Keys.ENABLE_STOCKS] = updated.enableStockTrading
            prefs[Keys.ENABLE_DAILY_TASKS] = updated.enableDailyTasks
            prefs[Keys.ENABLE_GIFTS] = updated.enableGiftsWheel
            prefs[Keys.ENABLE_AUCTION] = updated.enableAuction
            prefs[Keys.ENABLE_BANK] = updated.enableBankExploration
            prefs[Keys.ENABLE_CLAN_DONATION] = updated.enableClanDonation
            prefs[Keys.TAP_RATE] = updated.tapRatePerSec.coerceIn(1f, 10f)
            prefs[Keys.HOURLY_SPEND_CAP] = updated.hourlySpendCapPct.coerceIn(5f, 95f)
            prefs[Keys.DAILY_SPEND_CAP] = updated.dailySpendCapPct.coerceIn(10f, 100f)
            prefs[Keys.SKILL_SPEND_CAP] = updated.skillMaxSpendPct.coerceIn(5f, 60f)
            prefs[Keys.TAKE_PROFIT] = updated.takeProfitPct.coerceIn(2f, 60f)
            prefs[Keys.STOP_LOSS] = updated.stopLossPct.coerceIn(2f, 35f)
            prefs[Keys.DIP_BUY] = updated.dipBuyThresholdPct.coerceIn(0.5f, 25f)
            prefs[Keys.MARKET_INTERVAL] = updated.marketCheckIntervalSec.coerceIn(15, 300)
            prefs[Keys.TARGET_E] = updated.targetExp.coerceIn(7, 45)
            prefs[Keys.AGGRESSIVE] = updated.aggressiveMode
            prefs[Keys.AUCTION_CAP] = updated.auctionMaxSpendPct.coerceIn(1f, 35f)
            prefs[Keys.CLAN_CAP] = updated.clanDonationCapPct.coerceIn(0.5f, 15f)
            prefs[Keys.RISK_LEVEL] = updated.riskLevel.name
            prefs[Keys.AI_PROVIDER] = updated.aiProvider.name
            prefs[Keys.GEMINI_MODEL] = updated.geminiModel.ifBlank { "gemini-3.5-flash-lite" }
            prefs[Keys.CLAUDE_MODEL] = updated.claudeModel.ifBlank { "claude-3-5-haiku-latest" }
            prefs[Keys.AI_DAILY_BUDGET] = updated.aiDailyBudget.coerceIn(5, 2000)
            prefs[Keys.AI_MONTHLY_BUDGET] = updated.aiMonthlyBudget.coerceIn(20, 50000)
            prefs[Keys.AI_REVIEW_INTERVAL] = updated.aiReviewIntervalMinutes.coerceIn(5, 180)
            prefs[Keys.SELF_LEARNING] = updated.enableSelfLearningExperiments
        }
    }

    suspend fun getAiUsage(): Pair<Int, Int> {
        val prefs = context.botSettingsDataStore.data.first()
        val today = dayKey()
        val month = monthKey()
        val dayCount = if (prefs[Keys.AI_DAY_KEY] == today) prefs[Keys.AI_DAY_COUNT] ?: 0 else 0
        val monthCount = if (prefs[Keys.AI_MONTH_KEY] == month) prefs[Keys.AI_MONTH_COUNT] ?: 0 else 0
        return dayCount to monthCount
    }

    suspend fun recordAiCall(): Pair<Int, Int> {
        val today = dayKey()
        val month = monthKey()
        var dayCount = 0
        var monthCount = 0
        context.botSettingsDataStore.edit { prefs ->
            dayCount = (if (prefs[Keys.AI_DAY_KEY] == today) prefs[Keys.AI_DAY_COUNT] ?: 0 else 0) + 1
            monthCount = (if (prefs[Keys.AI_MONTH_KEY] == month) prefs[Keys.AI_MONTH_COUNT] ?: 0 else 0) + 1
            prefs[Keys.AI_DAY_KEY] = today
            prefs[Keys.AI_DAY_COUNT] = dayCount
            prefs[Keys.AI_MONTH_KEY] = month
            prefs[Keys.AI_MONTH_COUNT] = monthCount
        }
        return dayCount to monthCount
    }

    suspend fun getLastReviewAt(): Long {
        return context.botSettingsDataStore.data.first()[Keys.LAST_REVIEW_AT] ?: 0L
    }

    suspend fun setLastReviewAt(timestamp: Long) {
        context.botSettingsDataStore.edit { it[Keys.LAST_REVIEW_AT] = timestamp }
    }

    suspend fun exportSettingsJson(): String {
        val s = settingsFlow.first()
        return JSONObject().apply {
            put("dryRun", s.dryRun)
            put("allowedPackages", JSONArray(s.allowedPackages.toList()))
            put("enableTapping", s.enableTapping)
            put("enableUpgrades", s.enableUpgrades)
            put("enableSkills", s.enableSkills)
            put("enableGoldTrading", s.enableGoldTrading)
            put("enableStockTrading", s.enableStockTrading)
            put("enableDailyTasks", s.enableDailyTasks)
            put("enableGiftsWheel", s.enableGiftsWheel)
            put("enableAuction", s.enableAuction)
            put("enableBankExploration", s.enableBankExploration)
            put("enableClanDonation", s.enableClanDonation)
            put("tapRatePerSec", s.tapRatePerSec.toDouble())
            put("hourlySpendCapPct", s.hourlySpendCapPct.toDouble())
            put("dailySpendCapPct", s.dailySpendCapPct.toDouble())
            put("skillMaxSpendPct", s.skillMaxSpendPct.toDouble())
            put("takeProfitPct", s.takeProfitPct.toDouble())
            put("stopLossPct", s.stopLossPct.toDouble())
            put("dipBuyThresholdPct", s.dipBuyThresholdPct.toDouble())
            put("marketCheckIntervalSec", s.marketCheckIntervalSec)
            put("auctionMaxSpendPct", s.auctionMaxSpendPct.toDouble())
            put("clanDonationCapPct", s.clanDonationCapPct.toDouble())
            put("riskLevel", s.riskLevel.name)
            put("aiProvider", s.aiProvider.name)
            put("geminiModel", s.geminiModel)
            put("claudeModel", s.claudeModel)
            put("aiDailyBudget", s.aiDailyBudget)
            put("aiMonthlyBudget", s.aiMonthlyBudget)
            put("aiReviewIntervalMinutes", s.aiReviewIntervalMinutes)
            put("enableSelfLearningExperiments", s.enableSelfLearningExperiments)
        }.toString(2)
    }

    suspend fun importSettingsJson(jsonText: String): Result<Unit> = runCatching {
        val obj = JSONObject(jsonText)
        val pkgList = mutableSetOf<String>()
        val arr = obj.optJSONArray("allowedPackages")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val p = arr.optString(i).trim()
                if (p.isNotEmpty()) pkgList.add(p)
            }
        }
        updateSettings { cur ->
            cur.copy(
                dryRun = obj.optBoolean("dryRun", cur.dryRun),
                allowedPackages = if (pkgList.isNotEmpty()) pkgList else cur.allowedPackages,
                enableTapping = obj.optBoolean("enableTapping", cur.enableTapping),
                enableUpgrades = obj.optBoolean("enableUpgrades", cur.enableUpgrades),
                enableSkills = obj.optBoolean("enableSkills", cur.enableSkills),
                enableGoldTrading = obj.optBoolean("enableGoldTrading", cur.enableGoldTrading),
                enableStockTrading = obj.optBoolean("enableStockTrading", cur.enableStockTrading),
                enableDailyTasks = obj.optBoolean("enableDailyTasks", cur.enableDailyTasks),
                enableGiftsWheel = obj.optBoolean("enableGiftsWheel", cur.enableGiftsWheel),
                enableAuction = obj.optBoolean("enableAuction", cur.enableAuction),
                enableBankExploration = obj.optBoolean("enableBankExploration", cur.enableBankExploration),
                enableClanDonation = obj.optBoolean("enableClanDonation", cur.enableClanDonation),
                tapRatePerSec = obj.optDouble("tapRatePerSec", cur.tapRatePerSec.toDouble()).toFloat(),
                hourlySpendCapPct = obj.optDouble("hourlySpendCapPct", cur.hourlySpendCapPct.toDouble()).toFloat(),
                dailySpendCapPct = obj.optDouble("dailySpendCapPct", cur.dailySpendCapPct.toDouble()).toFloat(),
                skillMaxSpendPct = obj.optDouble("skillMaxSpendPct", cur.skillMaxSpendPct.toDouble()).toFloat(),
                takeProfitPct = obj.optDouble("takeProfitPct", cur.takeProfitPct.toDouble()).toFloat(),
                stopLossPct = obj.optDouble("stopLossPct", cur.stopLossPct.toDouble()).toFloat(),
                dipBuyThresholdPct = obj.optDouble("dipBuyThresholdPct", cur.dipBuyThresholdPct.toDouble()).toFloat(),
                marketCheckIntervalSec = obj.optInt("marketCheckIntervalSec", cur.marketCheckIntervalSec),
                auctionMaxSpendPct = obj.optDouble("auctionMaxSpendPct", cur.auctionMaxSpendPct.toDouble()).toFloat(),
                clanDonationCapPct = obj.optDouble("clanDonationCapPct", cur.clanDonationCapPct.toDouble()).toFloat(),
                riskLevel = runCatching { RiskLevel.valueOf(obj.optString("riskLevel")) }.getOrNull() ?: cur.riskLevel,
                aiProvider = runCatching { AiProviderType.valueOf(obj.optString("aiProvider")) }.getOrNull() ?: cur.aiProvider,
                geminiModel = obj.optString("geminiModel", cur.geminiModel),
                claudeModel = obj.optString("claudeModel", cur.claudeModel),
                aiDailyBudget = obj.optInt("aiDailyBudget", cur.aiDailyBudget),
                aiMonthlyBudget = obj.optInt("aiMonthlyBudget", cur.aiMonthlyBudget),
                aiReviewIntervalMinutes = obj.optInt("aiReviewIntervalMinutes", cur.aiReviewIntervalMinutes),
                enableSelfLearningExperiments = obj.optBoolean("enableSelfLearningExperiments", cur.enableSelfLearningExperiments)
            )
        }
    }

    private fun dayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun monthKey(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
}
