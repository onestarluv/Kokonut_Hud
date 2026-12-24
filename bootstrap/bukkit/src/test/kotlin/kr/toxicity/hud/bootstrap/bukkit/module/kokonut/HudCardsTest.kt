package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import net.kyori.adventure.text.Component
import java.awt.Rectangle
import java.awt.image.BufferedImage
import java.io.File
import java.util.UUID
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The location card, the notice card and the system message, drawn from the bundled pictures. */
class HudCardsTest {
    private val font = NoticeFont.load()
    private val player = UUID(0, 1)

    private fun location(place: Place, unfold: Unfold = Unfold.OPEN) = place.card.run { mapOf("location_panel" to panel(unfold), "location_title" to title(unfold), "location_subtitle" to subtitle(unfold)) }

    private fun notice(type: String, text: String, unfold: Unfold = Unfold.OPEN) = NoticeQueue(font).apply { show(type, text, 0) }.visible(0)!!.panel.let {
        mapOf("notice_panel" to it.panel(unfold), "notice_title" to it.title(unfold)) + (0..2).associate { line -> "notice_line${line + 1}" to it.line(line, unfold) }
    }

    private fun system(text: String, unfold: Unfold = Unfold.OPEN) = SystemMessages(font).apply { show(player, text, 0) }.visible(player, 0)!!.panel.let {
        mapOf("system_panel" to it.panel(unfold)) + (0..3).associate { slot -> "system_line${slot + 1}" to it.line(slot, unfold) }
    }

    /** Every text stays on its panel with room to spare; returns the panel. */
    private fun check(drawn: List<HudScreen.Drawn>): Rectangle {
        val panel = drawn.first().ink!!
        for (text in drawn.drop(1)) {
            val ink = text.ink ?: continue
            assertTrue(Rectangle(panel.x + 6, panel.y + 1, panel.width - 12, panel.height - 2).contains(ink), "${text.name}: $ink on $panel")
        }
        return panel
    }

    @Test fun locationCardFitsItsNameAndTouchesTheLeftEdge() {
        for (place in listOf(Place("강"), Place("에고 아일랜드", region = true), Place("가나다라마바사아자차카타", region = true),
            Place("a", region = true), Place("숲", "폐허가 된 차원문"), Place("very_long_region_id_that_never_ends_at_all", region = true))) {
            val panel = check(HudScreen(480, 270).draw("location_hud", location(place)))
            assertEquals(0, panel.x); assertEquals(28, panel.y)
            assertEquals(if (place.subtitle == null) 20 else 31, panel.height)
        }
        assertEquals("", Place("🎉").card.panel(Unfold.OPEN))
    }

    @Test fun noticeLinesShareTheirLeftEdge() {
        for (text in listOf("점검", "잠시 후 서버 점검이 시작됩니다.", "5분 뒤 재시작합니다.\n안전한 곳으로 이동해 주세요.", "가".repeat(200))) {
            val drawn = HudScreen(480, 270).draw("notice_hud", notice("notice", text))
            val panel = check(drawn)
            for (line in drawn.filter { it.width > 0 }) {
                assertEquals(drawn[0].width, line.width, line.name)
                assertEquals(drawn[0].left, line.left, line.name)
            }
            assertTrue(panel.width % 2 == 0 && panel.x == 240 - panel.width / 2, "centred: $panel")
        }
    }

    @Test fun systemMessageGrowsUpwardsToFourLines() {
        val texts = listOf("비어 있는 포획망입니다.", "첫 줄\n둘째 줄", "하나\n둘\n셋", "하나\n둘\n셋\n넷", "가".repeat(300))
        for ((text, lines) in texts.zip(listOf(1, 2, 3, 4, 4))) {
            val drawn = HudScreen(480, 270).draw("system_hud", system(text))
            val panel = check(drawn)
            assertEquals(6 + 10 * lines, panel.height)
            assertEquals(210, panel.y + panel.height, "stands on the action bar's place")
            assertEquals(lines, drawn.drop(1).count { it.ink != null })
            assertTrue(drawn.filter { it.width > 0 }.all { it.width == drawn[0].width })
        }
    }

    @Test fun cardsNeverOverlapEvenOnTheSmallestScreen() {
        val screen = HudScreen(320, 240)
        val areas = listOf(Rectangle(0, 4, 190, 15), // currency band
            check(screen.draw("location_hud", location(Place("가나다라마바사아자차카타", "폐허가 된 차원문")))),
            check(screen.draw("notice_hud", notice("alert", "가".repeat(200)))),
            check(screen.draw("system_hud", system("가".repeat(300)))))
        for (a in areas) for (b in areas) if (a !== b) assertFalse(a.intersects(b), "$a $b")
        assertTrue(areas.last().y + areas.last().height <= 240 - 49, "above the armour row")
    }

    @Test fun systemMessageIsReplacedAndTimesOut() {
        val messages = SystemMessages(font)
        assertFalse(messages.show(player, "🎉", 0))
        assertTrue(messages.show(player, "하나", 0))
        assertNotNull(messages.visible(player, 2_999)); assertNull(messages.visible(player, 3_000))
        assertNull(messages.visible(UUID(0, 2), 0))
        messages.show(player, "가".repeat(300), 10_000)
        assertNotNull(messages.visible(player, 17_000)); assertNull(messages.visible(player, 18_000))
    }

    @Test fun systemMessageYieldsToALaterActionBar() {
        val messages = SystemMessages(font)
        messages.show(player, "하나", 1_000)
        messages.yieldToActionBar(player, 1_010) // sent before the message, delivered after it
        assertNotNull(messages.visible(player, 1_010))
        messages.yieldToActionBar(player, 1_500)
        assertNull(messages.visible(player, 1_500))
    }

    @Test fun onlyTextTheServerCanReadIsDrawn() {
        assertEquals("포획 성공: 소", SystemMessages.plain(Component.text("포획 성공: ").append(Component.translatable("entity.minecraft.cow"))))
        assertNull(SystemMessages.plain(Component.text("재료: ").append(Component.translatable("item.minecraft.wheat"))))
        assertNull(SystemMessages.plain(Component.keybind("key.sneak")))
        assertEquals("첫 줄\n둘째 줄", SystemMessages.plain(Component.text("첫 줄").append(Component.newline()).append(Component.text("둘째 줄"))))
    }

    private data class Card(val set: Int, val id: Int, val hud: String, val values: Map<String, String>)

    /** Not a check: -Dhud.preview=<folder> writes transparent pictures for tools/hud_preview.py. */
    @Test fun preview() {
        val folder = File(System.getProperty("hud.preview") ?: "build/hud-preview").apply { mkdirs() }
        fun save(name: String, draw: HudScreen.() -> Unit) = ImageIO.write(HudScreen(480, 270).apply(draw).image, "png", File(folder, "$name.png"))
        save("1") {
            draw("location_hud", location(Place("에고 아일랜드", region = true)))
            draw("notice_hud", notice("notice", "잠시 후 서버 점검이 시작됩니다."))
            draw("system_hud", system("이 지역의 동물은 잡을 수 없습니다."))
        }
        save("2") {
            draw("location_hud", location(Place("평원", "약탈자 전초기지")))
            draw("notice_hud", notice("alert", "5분 뒤 서버가 재시작됩니다.\n안전한 곳으로 이동해 주세요."))
            draw("system_hud", system("근처 6칸에 다른 과수가 있어 심을 수 없습니다.\n과수끼리는 10칸 이상 띄워 주세요.\n복숭아, 오렌지, 레몬, 키위 나무가\n모두 과수에 들어갑니다."))
        }
        // Glyphs for tools/UnfoldPreview.java: opening from tick 100, still, closing from tick 200.
        val pictures = LinkedHashMap<BufferedImage, Int>()
        val lines = ArrayList<String>()
        for ((state, unfold) in listOf(Unfold(100, false), Unfold.OPEN, Unfold(200, true)).withIndex()) for ((set, id, hud, values) in listOf(
            Card(1, 101, "location_hud", location(Place("에고 아일랜드", region = true), unfold)),
            Card(1, 102, "notice_hud", notice("notice", "잠시 후 서버 점검이 시작됩니다.", unfold)),
            Card(1, 103, "system_hud", system("이 지역의 동물은 잡을 수 없습니다.", unfold)),
            Card(2, 101, "location_hud", location(Place("평원", "약탈자 전초기지"), unfold)),
            Card(2, 102, "notice_hud", notice("alert", "5분 뒤 서버가 재시작됩니다.\n안전한 곳으로 이동해 주세요.", unfold)),
            Card(2, 103, "system_hud", system("근처 6칸에 다른 과수가 있어 심을 수 없습니다.\n과수끼리는 10칸 이상 띄워 주세요.", unfold)))) {
            val quads = ArrayList<HudScreen.Quad>()
            HudScreen(1, 1, origin = true).apply { this.quads = quads }.draw(hud, values)
            for (q in quads) lines += "$set $state $id ${q.x} ${q.y} ${q.scale} ${"%08X".format(q.argb)} ${pictures.getOrPut(q.image) { pictures.size }}"
        }
        File(folder, "glyphs").apply { deleteRecursively(); mkdirs() }.let { glyphs ->
            for ((picture, index) in pictures) ImageIO.write(BufferedImage(picture.width, picture.height, BufferedImage.TYPE_INT_ARGB).apply {
                createGraphics().drawImage(picture, 0, 0, null)
            }, "png", File(glyphs, "$index.png"))
            File(glyphs, "quads.txt").writeText(lines.joinToString("\n"))
        }
    }
}
