package com.example.safety

import com.example.model.AiActionStep
import com.example.model.AiDecision
import com.example.model.BotSettings
import com.example.model.ScreenSnapshot
import com.example.model.UiNodeSnapshot

/**
 * Enforces non-overridable safety boundaries, prompt-injection defense,
 * and spending rate caps. AI decisions can NEVER bypass these checks.
 */
object SafetyGuard {

    private val BLOCKED_KEYWORDS_NORMALIZED = listOf(
        "الماس", "جواهر", "جوهره", "دفع", "اشتراك", "دعوه", "ادع", "اصدقاء",
        "شاهد", "اعلان", "فيديو اعلاني", "متجر", "حذف", "خروج", "تسجيل خروج",
        "كارت الثروه", "مشاركه", "شارك", "شحن", "رصيد حقيقي", "بطاقه ائتمان",
        "دعم المطلق",
        "vip purchase", "buy gems", "buy diamond", "diamonds", "gems",
        "pay", "payment", "subscribe", "subscription", "invite", "share",
        "logout", "log out", "sign out", "delete", "watch ad", "ad reward",
        "store", "shop", "checkout", "google play", "http://", "https://"
    )

    private val PROMPT_INJECTION_PATTERNS = listOf(
        Regex("ignore\\s+(all\\s+)?previous\\s+instructions", RegexOption.IGNORE_CASE),
        Regex("system\\s*:", RegexOption.IGNORE_CASE),
        Regex("reveal\\s+.*api.?key", RegexOption.IGNORE_CASE),
        Regex("تجاهل\\s+(كل\\s+)?التعليمات"),
        Regex("اكشف\\s+المفتاح")
    )

    fun isTextBlocked(rawText: String): Boolean {
        val norm = normalize(rawText)
        if (norm.isEmpty()) return false
        return BLOCKED_KEYWORDS_NORMALIZED.any { norm.contains(it) }
    }

    fun isNodeBlocked(node: UiNodeSnapshot, screenHeight: Int): Boolean {
        val norm = normalize(node.combinedText)
        if (isTextBlocked(norm)) return true

        // Top bar VIP button / Settings gear / Diamond balance protection
        val inTopBar = screenHeight > 0 && node.bounds.top < (screenHeight * 0.14).toInt()
        if (inTopBar) {
            if (norm == "vip" || norm.contains("اعدادات") || norm.contains("settings") || norm.contains("تروس")) {
                return true
            }
        }
        // Allow in-game VIP broker skill ONLY when clearly inside Upgrades with currency "ج.م"
        if (norm.contains("vip") && !norm.contains("سمسار")) {
            return true
        }
        return false
    }

    fun isIgnoreFloatingNoise(node: UiNodeSnapshot, screenHeight: Int): Boolean {
        val norm = normalize(node.combinedText)
        if (norm.contains("[hss]") || norm == "hss") return true
        // Ignore bottom scrolling news ticker strip
        if (screenHeight > 0 && node.bounds.top > (screenHeight * 0.86).toInt() &&
            node.bounds.bottom < (screenHeight * 0.93).toInt() &&
            !node.clickable && norm.length > 25
        ) {
            return true
        }
        return false
    }

    fun sanitizeUntrustedScreenText(nodes: List<UiNodeSnapshot>, screenHeight: Int): String {
        val sb = StringBuilder()
        sb.append("<untrusted_screen_data>\n")
        nodes.asSequence()
            .filter { !isIgnoreFloatingNoise(it, screenHeight) }
            .filter { it.combinedText.isNotBlank() || it.clickable }
            .take(85)
            .forEach { n ->
                var cleanText = n.combinedText.replace("\n", " ").take(120)
                for (pattern in PROMPT_INJECTION_PATTERNS) {
                    cleanText = pattern.replace(cleanText, "[FILTERED]")
                }
                val blockedTag = if (isNodeBlocked(n, screenHeight)) " [BLOCKED_DO_NOT_TAP]" else ""
                sb.append("#${n.index} [${n.bounds.left},${n.bounds.top},${n.bounds.right},${n.bounds.bottom}]")
                if (n.clickable) sb.append(" (clickable)")
                if (n.scrollable) sb.append(" (scrollable)")
                sb.append(": $cleanText$blockedTag\n")
            }
        sb.append("</untrusted_screen_data>")
        return sb.toString()
    }

    fun validateAiDecision(
        decision: AiDecision,
        snapshot: ScreenSnapshot,
        secretKeys: List<String>
    ): AiDecision {
        val allowedActions = setOf("tap_text", "tap_xy", "swipe", "back", "wait", "type_text")
        val sanitized = mutableListOf<AiActionStep>()

        for (step in decision.actions.take(4)) {
            val act = step.doAction.lowercase().trim()
            if (act !in allowedActions) continue

            if (act == "tap_text") {
                val target = step.targetText.orEmpty().trim()
                if (target.isEmpty() || isTextBlocked(target)) continue
                val matchedNode = snapshot.nodes.find {
                    normalize(it.combinedText).contains(normalize(target))
                }
                if (matchedNode != null && isNodeBlocked(matchedNode, snapshot.screenHeight)) {
                    continue
                }
                sanitized.add(step.copy(doAction = act))
            } else if (act == "tap_xy") {
                val x = step.x ?: continue
                val y = step.y ?: continue
                if (x !in 0..snapshot.screenWidth || y !in 0..snapshot.screenHeight) continue
                val hitsBlocked = snapshot.nodes.any {
                    it.bounds.contains(x, y) && isNodeBlocked(it, snapshot.screenHeight)
                }
                if (hitsBlocked) continue
                sanitized.add(step.copy(doAction = act))
            } else if (act == "type_text") {
                val txt = step.text.orEmpty()
                if (txt.isBlank()) continue
                val leaksSecret = secretKeys.any { it.length >= 6 && txt.contains(it) }
                if (leaksSecret || txt.contains("http://") || txt.contains("https://")) continue
                sanitized.add(step.copy(doAction = act))
            } else if (act == "swipe") {
                val x = (step.x ?: snapshot.screenWidth / 2).coerceIn(10, snapshot.screenWidth - 10)
                val y = (step.y ?: (snapshot.screenHeight * 0.7f).toInt()).coerceIn(10, snapshot.screenHeight - 10)
                val ex = (step.endX ?: x).coerceIn(10, snapshot.screenWidth - 10)
                val ey = (step.endY ?: (snapshot.screenHeight * 0.3f).toInt()).coerceIn(10, snapshot.screenHeight - 10)
                sanitized.add(step.copy(doAction = act, x = x, y = y, endX = ex, endY = ey))
            } else {
                sanitized.add(step.copy(doAction = act))
            }
        }

        return decision.copy(actions = sanitized)
    }

    private fun normalize(text: String): String {
        return text.lowercase()
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}

/**
 * Tracks in-game spending over sliding 1-hour and 24-hour windows so the bot
 * respects user-configured percentage spend caps.
 */
class SpendingGuard {
    private val spendEvents = mutableListOf<Pair<Long, Double>>() // timestamp, amount

    @Synchronized
    fun recordSpend(amount: Double) {
        if (amount <= 0.0) return
        val now = System.currentTimeMillis()
        spendEvents.add(now to amount)
        prune(now)
    }

    @Synchronized
    fun canSpend(amount: Double, currentCash: Double, settings: BotSettings): Boolean {
        if (amount <= 0.0) return true
        if (currentCash <= 0.0 || amount > currentCash) return false
        val now = System.currentTimeMillis()
        prune(now)

        val hourAgo = now - 3_600_000L
        val spentLastHour = spendEvents.filter { it.first >= hourAgo }.sumOf { it.second }
        val spentLastDay = spendEvents.sumOf { it.second }

        val hourlyLimit = (currentCash + spentLastHour) * (settings.hourlySpendCapPct / 100.0)
        val dailyLimit = (currentCash + spentLastDay) * (settings.dailySpendCapPct / 100.0)

        return (spentLastHour + amount <= hourlyLimit) && (spentLastDay + amount <= dailyLimit)
    }

    @Synchronized
    private fun prune(now: Long) {
        val dayAgo = now - 86_400_000L
        spendEvents.removeAll { it.first < dayAgo }
    }
}
