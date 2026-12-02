package com.example

import com.example.model.AiActionStep
import com.example.model.AiDecision
import com.example.model.ScreenSnapshot
import com.example.model.UiNodeSnapshot
import com.example.model.UiRect
import com.example.parser.ArabicNumberParser
import com.example.safety.SafetyGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmperorBotUnitTests {

    @Test
    fun `parse Arabic-Indic digits and magnitudes accurately`() {
        assertEquals(34_000.0, ArabicNumberParser.parseNumber("ج.م ٣٤٫٠ ألف")!!, 0.1)
        assertEquals(380_000_000.0, ArabicNumberParser.parseNumber("380 مليون")!!, 1.0)
        assertEquals(1_020_000.0, ArabicNumberParser.parseNumber("مليون 1.02")!!, 1.0)
        assertEquals(1_161.0, ArabicNumberParser.parseNumber("ج.م 1٬161")!!, 0.1)
        assertEquals(5.5e15, ArabicNumberParser.parseNumber("5.5 كوادريليون")!!, 1e12)
        assertEquals(2.0e126, ArabicNumberParser.parseNumber("2 أونكوادراجينتيليون")!!, 1e123)
    }

    @Test
    fun `parse RTL percentage and separate-node proximity magnitudes`() {
        assertEquals(-4.5, ArabicNumberParser.parsePercentage("% 4.5 -")!!, 0.01)
        assertEquals(63.0, ArabicNumberParser.parsePercentage("٦٣٪")!!, 0.01)

        val nodes = listOf(
            UiNodeSnapshot(0, "", "TextView", "23.5", "", UiRect(100, 300, 200, 350), false, false, true),
            UiNodeSnapshot(1, "", "TextView", "ألف", "", UiRect(210, 300, 280, 350), false, false, true)
        )
        val parsed = ArabicNumberParser.parseNodesWithProximity(nodes)
        assertEquals(1, parsed.size)
        assertEquals(23_500.0, parsed[0].second, 0.1)
    }

    @Test
    fun `safety guard blocks diamonds, ads, invites, and prompt injection`() {
        assertTrue(SafetyGuard.isTextBlocked("شراء ألماس 100"))
        assertTrue(SafetyGuard.isTextBlocked("دعوة أصدقاء"))
        assertTrue(SafetyGuard.isTextBlocked("شاهد إعلان للمضاعفة"))
        assertTrue(SafetyGuard.isTextBlocked("كارت الثروة"))
        assertFalse(SafetyGuard.isTextBlocked("تطوير قوة الضغط 5×"))

        val snapshot = ScreenSnapshot(
            packageName = "com.android.chrome",
            screenWidth = 1080,
            screenHeight = 2400,
            nodes = listOf(
                UiNodeSnapshot(0, "", "Button", "شراء ألماس", "", UiRect(100, 100, 300, 200), true, false, true),
                UiNodeSnapshot(1, "", "Button", "استلام مجاني", "", UiRect(100, 800, 400, 900), true, false, true)
            ),
            signatureHash = "abc"
        )
        val decision = AiDecision(
            page = "popup",
            reasoningShort = "test",
            confidence = 0.9,
            actions = listOf(
                AiActionStep("tap_text", targetText = "شراء ألماس"),
                AiActionStep("tap_xy", x = 200, y = 150),
                AiActionStep("type_text", text = "SECRET_KEY_12345"),
                AiActionStep("tap_text", targetText = "استلام مجاني")
            )
        )
        val safe = SafetyGuard.validateAiDecision(decision, snapshot, listOf("SECRET_KEY_12345"))
        assertEquals(1, safe.actions.size)
        assertEquals("استلام مجاني", safe.actions[0].targetText)
    }
}
