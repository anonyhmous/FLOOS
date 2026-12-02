package com.example.parser

import com.example.model.AssetCandidate
import com.example.model.DailyTaskSummary
import com.example.model.DetectedScreen
import com.example.model.GameTab
import com.example.model.ParsedGameState
import com.example.model.ScreenSnapshot
import com.example.model.UiNodeSnapshot
import com.example.model.UiRect
import com.example.model.UpgradeCandidate
import com.example.safety.SafetyGuard
import kotlin.math.abs

object GameScreenParser {

    private val KNOWN_SYMBOLS = listOf(
        "GOLD 24K", "الذهب", "ذهب", "EUR", "USD", "SAR", "BYTC", "APEX",
        "APLX", "MCRS", "GOGL", "AMZNX", "METO", "TSLO", "NVDO", "TSMX"
    )

    fun parse(snapshot: ScreenSnapshot): ParsedGameState {
        val nodes = snapshot.nodes.filter {
            !SafetyGuard.isIgnoreFloatingNoise(it, snapshot.screenHeight)
        }
        val tabBounds = detectBottomTabs(nodes, snapshot.screenHeight)
        val screen = detectScreen(nodes, snapshot.screenHeight)
        val dismissX = findDismissX(nodes)
        val scrollable = nodes.firstOrNull { it.scrollable }?.bounds

        val cashBalance = extractCashBalance(nodes)
        val passiveIncome = extractPassiveIncome(nodes)
        val tapGain = extractTapGain(nodes)
        val (stageNum, stageTotal, stagePct) = extractStageInfo(nodes)
        val hypePct = extractHypePct(nodes)
        val cashTaxWarning = nodes.any {
            val n = ArabicNumberParser.normalizeArabic(it.combinedText)
            n.contains("ضريبه كاش") || n.contains("السيوله الماليه") || n.contains("ضريبه السيوله")
        }
        val nextTierText = nodes.firstOrNull {
            ArabicNumberParser.normalizeArabic(it.combinedText).contains("الفئه التاليه")
        }?.combinedText

        val tapBtn = findTapButtonBounds(nodes)
        val giftsBtn = findNodeBoundsByKeywords(nodes, listOf("الهدايا والعجله", "الهدايا", "العجله"))
        val auctionBannerVisible = nodes.any {
            ArabicNumberParser.normalizeArabic(it.combinedText).contains("المزاد الامبراطوري")
        }
        val auctionEnterBounds = if (auctionBannerVisible) {
            findNodeBoundsByKeywords(nodes, listOf("دخول"))
        } else null

        val dailyTasks = extractDailyTaskSummary(nodes)
        val upgrades = if (screen == DetectedScreen.UPGRADES) {
            parseUpgradeCards(nodes, snapshot.screenHeight)
        } else emptyList()

        val assets = if (screen == DetectedScreen.MARKETS_GOLD || screen == DetectedScreen.COMPANIES_STOCKS) {
            parseAssetCards(nodes, isGoldTab = screen == DetectedScreen.MARKETS_GOLD)
        } else emptyList()

        return ParsedGameState(
            detectedScreen = screen,
            cashBalance = cashBalance,
            passiveIncomePerSec = passiveIncome,
            tapGain = tapGain,
            stageNumber = stageNum,
            stageTotal = stageTotal,
            stageProgressPct = stagePct,
            hypePct = hypePct,
            hasCashTaxWarning = cashTaxWarning,
            nextTierText = nextTierText,
            tapButtonBounds = tapBtn,
            giftsButtonBounds = giftsBtn,
            auctionEnterBounds = auctionEnterBounds,
            auctionBannerVisible = auctionBannerVisible,
            dailyTaskSummary = dailyTasks,
            upgradeCandidates = upgrades,
            assetCandidates = assets,
            tabBounds = tabBounds,
            dismissXBounds = dismissX,
            scrollableBounds = scrollable
        )
    }

    private fun detectScreen(nodes: List<UiNodeSnapshot>, screenHeight: Int): DetectedScreen {
        val allNorm = nodes.joinToString(" | ") { ArabicNumberParser.normalizeArabic(it.combinedText) }
        return when {
            allNorm.contains("اضغط للربح") || allNorm.contains("الرصيد النقدي") || allNorm.contains("حماس الضغط") ->
                DetectedScreen.HOME
            allNorm.contains("البورصه العالميه") || allNorm.contains("aplx") || allNorm.contains("mcrs") ->
                DetectedScreen.COMPANIES_STOCKS
            allNorm.contains("شركات اللاعبين") ->
                DetectedScreen.COMPANIES_PLAYERS
            allNorm.contains("مكتب الذهب والعملات") || allNorm.contains("الذهب والعملات") ||
                (allNorm.contains("gold") && allNorm.contains("eur")) ->
                DetectedScreen.MARKETS_GOLD
            allNorm.contains("البنك والقروض") || (allNorm.contains("قرض") && allNorm.contains("فائده")) ->
                DetectedScreen.MARKETS_BANK
            allNorm.contains("الترقيات والمشاريع") || allNorm.contains("المتاح فقط") ||
                allNorm.contains("تطوير قوه الضغط") || allNorm.contains("مكتمل max") ->
                DetectedScreen.UPGRADES
            allNorm.contains("المتصدرين") && (allNorm.contains("اقوي اللاعبين") || allNorm.contains("المشاهير")) ->
                DetectedScreen.COMMUNITY
            allNorm.contains("المزاد الامبراطوري") && !allNorm.contains("اضغط للربح") ->
                DetectedScreen.AUCTION
            allNorm.contains("عجله الحظ") || allNorm.contains("استلام الهديه") || allNorm.contains("تدوير مجاني") ->
                DetectedScreen.TASKS_OR_REWARDS
            nodes.any {
                val t = ArabicNumberParser.normalizeArabic(it.combinedText)
                (t == "×" || t == "اغلاق" || t == "حسنا" || t == "موافق" || t == "استلام") &&
                    it.bounds.top > screenHeight * 0.15
            } -> DetectedScreen.POPUP_OR_EVENT
            else -> DetectedScreen.UNKNOWN
        }
    }

    private fun detectBottomTabs(nodes: List<UiNodeSnapshot>, screenHeight: Int): Map<GameTab, UiRect> {
        val minTop = (screenHeight * 0.84).toInt()
        val bottomNodes = nodes.filter { it.bounds.top >= minTop && it.combinedText.isNotBlank() }
        val map = mutableMapOf<GameTab, UiRect>()
        for (tab in GameTab.entries) {
            val kw = ArabicNumberParser.normalizeArabic(tab.arabicLabel)
            val match = bottomNodes.firstOrNull {
                ArabicNumberParser.normalizeArabic(it.combinedText).contains(kw)
            }
            if (match != null) {
                map[tab] = match.bounds
            }
        }
        return map
    }

    private fun extractCashBalance(nodes: List<UiNodeSnapshot>): Double? {
        val paired = ArabicNumberParser.parseNodesWithProximity(nodes)
        val labelNode = nodes.firstOrNull {
            ArabicNumberParser.normalizeArabic(it.combinedText).contains("الرصيد النقدي")
        }
        if (labelNode != null) {
            val inlineVal = ArabicNumberParser.parseNumber(labelNode.combinedText)
            if (inlineVal != null && inlineVal > 0) return inlineVal
            val near = paired.filter { (n, v) ->
                v >= 0 && n.bounds.top >= labelNode.bounds.top - 40 &&
                    n.bounds.top <= labelNode.bounds.bottom + 220 &&
                    !ArabicNumberParser.normalizeArabic(n.combinedText).contains("/ث") &&
                    !ArabicNumberParser.normalizeArabic(n.combinedText).contains("الفئه")
            }.maxByOrNull { it.second }
            if (near != null) return near.second
        }
        return null
    }

    private fun extractPassiveIncome(nodes: List<UiNodeSnapshot>): Double? {
        val rateNode = nodes.firstOrNull {
            val n = ArabicNumberParser.normalizeArabic(it.combinedText)
            n.contains("/ث") || n.contains("في الثانيه")
        } ?: return null
        val paired = ArabicNumberParser.parseNodesWithProximity(nodes)
        return paired.firstOrNull { it.first.index == rateNode.index }?.second
            ?: ArabicNumberParser.parseNumber(rateNode.combinedText)
    }

    private fun extractTapGain(nodes: List<UiNodeSnapshot>): Double? {
        val tapGainNode = nodes.firstOrNull {
            val n = ArabicNumberParser.normalizeArabic(it.combinedText)
            n.contains("للضغطه") || n.contains("لكل ضغطه")
        } ?: return null
        return ArabicNumberParser.parseNumber(tapGainNode.combinedText)
    }

    private fun extractStageInfo(nodes: List<UiNodeSnapshot>): Triple<Int?, Int?, Double?> {
        val stageNode = nodes.firstOrNull {
            val n = ArabicNumberParser.normalizeArabic(it.combinedText)
            n.contains("المرحله") && n.contains("/")
        } ?: return Triple(null, null, null)

        val norm = ArabicNumberParser.normalizeArabic(stageNode.combinedText)
        val match = Regex("""(\d+)\s*/\s*(\d+)""").find(norm)
        val stage = match?.groupValues?.getOrNull(1)?.toIntOrNull()
        val total = match?.groupValues?.getOrNull(2)?.toIntOrNull()
        val pct = ArabicNumberParser.parsePercentage(norm)
        return Triple(stage, total, pct)
    }

    private fun extractHypePct(nodes: List<UiNodeSnapshot>): Double? {
        val label = nodes.firstOrNull {
            ArabicNumberParser.normalizeArabic(it.combinedText).contains("حماس الضغط")
        } ?: return null
        val inline = ArabicNumberParser.parsePercentage(label.combinedText)
        if (inline != null) return inline
        val nearby = nodes.firstOrNull {
            abs(it.centerY - label.centerY) <= 100 &&
                it.combinedText.contains("%") || it.combinedText.contains("٪")
        }
        return nearby?.let { ArabicNumberParser.parsePercentage(it.combinedText) }
    }

    private fun extractDailyTaskSummary(nodes: List<UiNodeSnapshot>): DailyTaskSummary? {
        val taskHeader = nodes.firstOrNull {
            val n = ArabicNumberParser.normalizeArabic(it.combinedText)
            n.contains("مكتمل") && n.contains("/5")
        }
        val chestNode = nodes.firstOrNull {
            val n = ArabicNumberParser.normalizeArabic(it.combinedText)
            n.contains("صندوق") && n.contains("/5")
        }
        if (taskHeader == null && chestNode == null) return null

        val match = Regex("""(\d+)\s*/\s*5""").find(
            ArabicNumberParser.normalizeArabic((taskHeader ?: chestNode)!!.combinedText)
        )
        val completed = match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val chestReady = chestNode != null && completed >= 5

        val lbBounds = findNodeBoundsByKeywords(nodes, listOf("المتصدرين"))
        val clanBounds = findNodeBoundsByKeywords(nodes, listOf("الكلانات"))
        return DailyTaskSummary(
            completedCount = completed,
            totalCount = 5,
            chestReady = chestReady,
            chestBounds = chestNode?.bounds,
            leaderboardButtonBounds = lbBounds,
            clanButtonBounds = clanBounds
        )
    }

    private fun findTapButtonBounds(nodes: List<UiNodeSnapshot>): UiRect? {
        val exact = nodes.firstOrNull {
            ArabicNumberParser.normalizeArabic(it.combinedText).contains("اضغط للربح")
        }
        if (exact != null) return exact.bounds
        return nodes.firstOrNull {
            it.clickable && ArabicNumberParser.normalizeArabic(it.combinedText).contains("اضغط")
        }?.bounds
    }

    private fun findDismissX(nodes: List<UiNodeSnapshot>): UiRect? {
        return nodes.firstOrNull {
            val t = ArabicNumberParser.normalizeArabic(it.combinedText)
            t == "×" || t == "x" || t == "اغلاق" || t == "تجاهل"
        }?.bounds
    }

    private fun findNodeBoundsByKeywords(
        nodes: List<UiNodeSnapshot>,
        keywords: List<String>
    ): UiRect? {
        for (kw in keywords) {
            val normKw = ArabicNumberParser.normalizeArabic(kw)
            val node = nodes.firstOrNull {
                val n = ArabicNumberParser.normalizeArabic(it.combinedText)
                n.contains(normKw) && !SafetyGuard.isNodeBlocked(it, 2400)
            }
            if (node != null) return node.bounds
        }
        return null
    }

    private fun parseUpgradeCards(
        nodes: List<UiNodeSnapshot>,
        screenHeight: Int
    ): List<UpgradeCandidate> {
        val bodyNodes = nodes.filter {
            it.bounds.top > (screenHeight * 0.22).toInt() &&
                it.bounds.bottom < (screenHeight * 0.85).toInt() &&
                it.combinedText.isNotBlank()
        }.sortedBy { it.bounds.top }

        if (bodyNodes.isEmpty()) return emptyList()

        // Group nodes into vertical card bands separated by > 95px vertical gap
        val cards = mutableListOf<MutableList<UiNodeSnapshot>>()
        for (node in bodyNodes) {
            val lastCard = cards.lastOrNull()
            if (lastCard == null || node.bounds.top - lastCard.maxOf { it.bounds.bottom } > 85) {
                cards.add(mutableListOf(node))
            } else {
                lastCard.add(node)
            }
        }

        val out = mutableListOf<UpgradeCandidate>()
        for (cardNodes in cards) {
            val joined = cardNodes.joinToString(" | ") { it.combinedText }
            val normJoined = ArabicNumberParser.normalizeArabic(joined)
            if (normJoined.length < 6) continue

            val isLocked = normJoined.contains("مقفول") || normJoined.contains("يفتح عند")
            val isMaxed = normJoined.contains("مكتمل max") || normJoined.contains("max")

            val pairedNumbers = ArabicNumberParser.parseNodesWithProximity(cardNodes)
            val priceNodePair = pairedNumbers.firstOrNull { (n, v) ->
                val t = ArabicNumberParser.normalizeArabic(n.combinedText)
                v > 0 && !t.contains("/ث") && !t.contains("للضغطه") && !t.contains("يفتح عند")
            }
            val price = priceNodePair?.second ?: continue

            var gainPerSec = 0.0
            var gainPerTap = 0.0
            for (n in cardNodes) {
                val t = ArabicNumberParser.normalizeArabic(n.combinedText)
                if (t.contains("/ث") || t.contains("في الثانيه")) {
                    gainPerSec = ArabicNumberParser.parseNumber(t) ?: gainPerSec
                } else if (t.contains("للضغطه") || t.contains("قوه الضغط") || t.contains("per tap")) {
                    gainPerTap = ArabicNumberParser.parseNumber(t) ?: gainPerTap
                }
            }

            val levelMatch = Regex("""(\d+)\s*/\s*(\d+)""").find(normJoined)
            val curLvl = levelMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
            val maxLvl = levelMatch?.groupValues?.getOrNull(2)?.toIntOrNull()
            val isSkill = curLvl != null && maxLvl != null && (
                normJoined.contains("بوت النقر") ||
                    normJoined.contains("ضربات الحظ") ||
                    normJoined.contains("مبرد حماس") ||
                    normJoined.contains("سمسار") ||
                    normJoined.contains("رادار البورصه") ||
                    normJoined.contains("مهاره")
                )

            val title = cardNodes.firstOrNull { it.combinedText.length >= 4 }?.combinedText ?: "ترقية"
            val tapTarget = priceNodePair.first
            if (SafetyGuard.isNodeBlocked(tapTarget, screenHeight)) continue

            out.add(
                UpgradeCandidate(
                    title = title,
                    description = joined.take(120),
                    price = price,
                    gainPerSec = gainPerSec,
                    gainPerTap = gainPerTap,
                    currentLevel = curLvl,
                    maxLevel = maxLvl,
                    isSkill = isSkill,
                    isLocked = isLocked,
                    isMaxed = isMaxed,
                    tapPointX = tapTarget.centerX,
                    tapPointY = tapTarget.centerY
                )
            )
        }
        return out
    }

    private fun parseAssetCards(
        nodes: List<UiNodeSnapshot>,
        isGoldTab: Boolean
    ): List<AssetCandidate> {
        val sorted = nodes.filter { it.combinedText.isNotBlank() }.sortedBy { it.bounds.top }
        val symbolNodes = sorted.filter { node ->
            val upper = node.combinedText.uppercase()
            val norm = ArabicNumberParser.normalizeArabic(node.combinedText)
            KNOWN_SYMBOLS.any { sym ->
                upper.contains(sym) || norm.contains(ArabicNumberParser.normalizeArabic(sym))
            }
        }
        if (symbolNodes.isEmpty()) return emptyList()

        val results = mutableListOf<AssetCandidate>()
        for (i in symbolNodes.indices) {
            val symNode = symbolNodes[i]
            val bandTop = symNode.bounds.top - 40
            val bandBottom = if (i + 1 < symbolNodes.size) {
                symbolNodes[i + 1].bounds.top - 25
            } else {
                symNode.bounds.bottom + 550
            }
            val blockNodes = sorted.filter { it.bounds.top in bandTop..bandBottom }
            val blockNorm = blockNodes.joinToString(" | ") { ArabicNumberParser.normalizeArabic(it.combinedText) }

            val symbolName = KNOWN_SYMBOLS.firstOrNull { sym ->
                symNode.combinedText.uppercase().contains(sym) ||
                    ArabicNumberParser.normalizeArabic(symNode.combinedText)
                        .contains(ArabicNumberParser.normalizeArabic(sym))
            } ?: symNode.combinedText.take(16)

            val isLocked = blockNorm.contains("مقفول") || blockNorm.contains("يفتح عند")
            val paired = ArabicNumberParser.parseNodesWithProximity(blockNodes)
            val priceVal = paired.firstOrNull { (n, v) ->
                val t = ArabicNumberParser.normalizeArabic(n.combinedText)
                v > 0 && (t.contains("ج.م") || t.contains("جرام") || !t.contains("%"))
            }?.second ?: 0.0

            val changePct = blockNodes.firstOrNull {
                val t = ArabicNumberParser.normalizeArabic(it.combinedText)
                t.contains("%") && !t.contains("ثقه") && !t.contains("تركز") && !t.contains("شراء") && !t.contains("بيع")
            }?.let { ArabicNumberParser.parsePercentage(it.combinedText) } ?: 0.0

            val forecastNode = blockNodes.firstOrNull {
                val t = ArabicNumberParser.normalizeArabic(it.combinedText)
                t.contains("توقع المحلل") || t.contains("ثقه") || t.contains("قاع") || t.contains("صعود")
            }
            val confidencePct = forecastNode?.let { ArabicNumberParser.parsePercentage(it.combinedText) } ?: 50.0

            val ownedVal = blockNodes.firstOrNull {
                val t = ArabicNumberParser.normalizeArabic(it.combinedText)
                t.contains("مملوك") || t.contains("اسهم") || t.contains("جرامات")
            }?.let { ArabicNumberParser.parseNumber(it.combinedText) } ?: 0.0

            val netProfitPct = blockNodes.firstOrNull {
                val t = ArabicNumberParser.normalizeArabic(it.combinedText)
                (t.contains("ربح") || t.contains("صافي")) && t.contains("%")
            }?.let { ArabicNumberParser.parsePercentage(it.combinedText) } ?: 0.0

            fun btnCenter(kw: String): Pair<Int, Int>? {
                val nkw = ArabicNumberParser.normalizeArabic(kw)
                val b = blockNodes.firstOrNull {
                    ArabicNumberParser.normalizeArabic(it.combinedText).contains(nkw)
                }
                return b?.let { it.centerX to it.centerY }
            }

            results.add(
                AssetCandidate(
                    symbol = symbolName,
                    isGoldOrCurrency = isGoldTab,
                    price = priceVal,
                    changePct = changePct,
                    forecastText = forecastNode?.combinedText.orEmpty(),
                    confidencePct = confidencePct,
                    ownedUnits = ownedVal,
                    marketValue = ownedVal * priceVal,
                    netProfitPct = netProfitPct,
                    isLocked = isLocked,
                    buy10Point = btnCenter("شراء 10%"),
                    buy25Point = btnCenter("شراء 25%"),
                    sell50Point = btnCenter("بيع 50%"),
                    sellAllPoint = btnCenter("بيع الكل") ?: btnCenter("بيع للجنيه"),
                    convertToGoldPoint = btnCenter("تحويل لذهب")
                )
            )
        }
        return results
    }
}
