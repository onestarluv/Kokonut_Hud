package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class UnfoldTest {
    private val player = UUID(0, 1)

    @Test fun codeKeepsEveryValue() {
        for (start in listOf(0, 1, 723, 999, Unfold.STEADY)) for (closing in listOf(false, true)) for (part in Part.entries)
            for (tint in Tint.entries) for (reach in listOf(0, 13, 63, 64, 268, 511)) {
                val code = Unfold(start, closing).color(part, tint, reach).drop(1).toInt(16)
                val r = code shr 16; val g = code shr 8 and 255; val b = code and 255 // as text.vsh reads it
                assertEquals(start, (r shl 2) or (g shr 6))
                assertEquals(closing, g and 32 != 0)
                assertEquals(tint.ordinal, g shr 3 and 3)
                assertEquals(part.ordinal, b shr 6)
                assertEquals(reach, (g and 7 shl 6) or (b and 63))
            }
    }

    /** Kokonut_UI moves glyphs of the colours (180, 192, 192..207) by a pixel (stretch_quads.glsl coreRim). */
    @Test fun panelsNeverUseTheMenusRimColours() {
        val tick = Unfold(723, false)
        val texts = listOf("가", "첫 줄\n둘째").map { text -> SystemMessages(NoticeFont.load()).apply { show(player, text, 0) }.visible(player, 0)!!.panel }
        for (panel in texts.map { it.panel(tick) + it.line(3, tick) } + Place("강").card.run { panel(tick) + title(tick) })
            assertTrue(Regex("#B4C0C[0-9A-F]").find(panel) == null, panel)
    }

    @Test fun opensOnceThenStaysThenCloses() {
        val clock = UnfoldClock(); val card = Any()
        fun state(now: Long) = clock.state(player, card, now, 5_550, 23_990 + now / 50)
        assertEquals(Unfold(991, false), state(0))
        assertEquals(Unfold(991, false), state(900))
        assertSame(Unfold.OPEN, state(1_000))
        assertSame(Unfold.OPEN, state(5_549))
        assertEquals(Unfold(102, true), state(5_550))
        assertEquals(Unfold(102, true), state(5_900))
        assertEquals(Unfold(200, false), clock.state(player, Any(), 6_000, 9_000, 24_199))
    }

    @Test fun aJumpingClockNeverHidesThePanel() {
        val clock = UnfoldClock(); val card = Any()
        clock.state(player, card, 0, 5_000, 100)
        assertSame(Unfold.OPEN, clock.state(player, card, 100, 5_000, 90_000)) // another world
        clock.state(player, card, 5_000, 5_000, 90_100)
        assertEquals(Unfold(Math.floorMod(103L - 500, 1000), true), clock.state(player, card, 5_100, 5_000, 103)) // stays shut
    }

    @Test fun aMessageOnScreenChangesWithoutOpeningAgain() {
        val messages = SystemMessages(NoticeFont.load())
        messages.show(player, "하나", 0)
        val first = messages.visible(player, 0)!!
        messages.show(player, "둘", 1_000)
        assertSame(first.card, messages.visible(player, 1_000)!!.card)
        messages.show(player, "셋", 3_700) // the second one is folding up already
        assertNotEquals(first.card, messages.visible(player, 3_700)!!.card)
    }

    @Test fun theShaderPaintsTheSameColours() {
        val shader = UnfoldTest::class.java.getResource("/shaders/betterhud_26_3/text.vsh")!!.readText()
        for (tint in Tint.entries.drop(1)) {
            val rgb = tint.color.drop(1).chunked(2).joinToString(", ") { "${it.toInt(16)}.0" }
            assertTrue("tint == ${tint.ordinal}) paint = vec3($rgb);" in shader, tint.name)
        }
    }
}
