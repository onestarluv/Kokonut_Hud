package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import kr.gomsv.kokonutCore.api.skill.SkillProgress
import kr.gomsv.kokonutCore.api.skill.SkillRules
import kr.gomsv.kokonutCore.api.skill.SkillType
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

    private fun system(text: String, unfold: Unfold = Unfold.OPEN, warning: Boolean = false) = SystemMessages(font).apply { show(player, text, 0, warning) }.visible(player, 0)!!.panel.let {
        mapOf("system_panel" to it.panel(unfold), "system_warning" to it.warningPanel(unfold), "system_sign" to it.sign(unfold)) + (0..3).associate { slot -> "system_line${slot + 1}" to it.line(slot, unfold) }
    }

    /** Gains in one moment, drawn in the slots they get. */
    private fun skill(vararg gains: Triple<SkillType, Long, SkillProgress>) = SkillCards(font).run {
        for ((skill, gained, progress) in gains) gain(player, skill, gained, progress, 0)
        (0..<SkillCards.SLOTS).flatMap { slot ->
            val card = visible(player, slot, 0)?.card
            listOf("panel" to card?.panel(Unfold.OPEN), "bar" to card?.bar(Unfold.OPEN), "name" to card?.name(Unfold.OPEN),
                "gain" to card?.gain(Unfold.OPEN)).map { (name, text) -> "skill_$name${slot + 1}" to (text ?: "") }
        }.toMap()
    }

    /** [part] of the way through [level]. */
    private fun at(level: Int, part: Double, promoted: Int = SkillRules.MAX_LEVEL) = SkillProgress(SkillRules.xpToReach(level).let {
        if (level == SkillRules.MAX_LEVEL) it else it + ((SkillRules.xpToReach(level + 1) - it) * part).toLong()
    }, promoted, null, null, setOf())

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

    @Test fun warningHasItsSignBesideTheText() {
        val texts = listOf("이 지역의 동물은 잡을 수 없습니다.", "과일이 열리는 특별한 나무입니다!\n한 번 더 부수면 나무가 베어집니다.", "하나\n둘\n셋", "가".repeat(300))
        for ((text, lines) in texts.zip(listOf(1, 2, 3, 4))) {
            val values = system(text, warning = true)
            assertEquals("", values["system_panel"])
            val drawn = HudScreen(320, 240).draw("system_hud", values).filter { it.width > 0 }
            val panel = check(drawn)
            assertEquals(6 + 10 * lines, panel.height); assertEquals(180, panel.y + panel.height)
            assertTrue(drawn.all { it.width == drawn[0].width })
            val sign = drawn[1].ink!!
            assertEquals(Rectangle(panel.x + 9, panel.y + (panel.height - 10) / 2, 12, 10), sign)
            assertEquals(lines, drawn.size - 2)
            for (line in drawn.drop(2)) assertTrue(line.ink!!.x >= sign.x + sign.width + 4, "$sign ${line.ink}")
        }
        val plain = system("안내입니다.")
        assertEquals("", plain["system_warning"]); assertEquals("", plain["system_sign"])
    }

    @Test fun onlyTextAfterTheFirstBreakOfAWarningIsRed() {
        fun red(text: String, warning: Boolean) = system(text, warning = warning).let { values ->
            (1..4).map { values.getValue("system_line$it") }.filter { it.isNotEmpty() }.map { Unfold.OPEN.color(Part.TEXT, Tint.RED, 0).substring(0, 4) in it }
        }
        assertEquals(listOf(false, true), red("하나\n둘", true))
        assertEquals(listOf(false, false, true), red("가".repeat(40) + "\n둘", true)) // the first part wraps
        assertEquals(listOf(false, true), red("🎉\n하나\n둘", true))
        assertEquals(listOf(false, false), red("하나\n둘", false))
    }

    @Test fun aWarningUnfoldsAgainOverAPlainMessage() {
        val messages = SystemMessages(font)
        messages.show(player, "안내", 0)
        val plain = messages.visible(player, 0)!!.card
        messages.show(player, "경고", 500, warning = true)
        val warning = messages.visible(player, 500)!!.card
        assertTrue(plain !== warning)
        messages.show(player, "다른 경고", 1_000, warning = true)
        assertTrue(warning === messages.visible(player, 1_000)!!.card)
    }

    @Test fun skillCardHoldsItsTextAndFillsItsBar() {
        val waiting = at(50, 0.0, promoted = 0).also { assertTrue(it.promotionPending()) }
        for (type in SkillType.entries) for ((gained, progress) in listOf(3L to at(1, 0.0), 999_999L to at(SkillRules.MAX_LEVEL - 1, 0.999),
            5L to at(SkillRules.MAX_LEVEL, 0.0), 0L to waiting)) {
            val drawn = HudScreen(480, 270).draw("skill_hud", skill(Triple(type, gained, progress))).filter { it.width > 0 }
            val panel = check(drawn)
            assertEquals(Rectangle(0, 112, panel.width, 19), panel)
            val (bar, name, gain) = drawn.drop(1).map { it.ink!! }
            assertEquals(SkillCard.CONTENT, bar.width)
            assertTrue(name.x + name.width + 4 <= gain.x, "$name $gain")
            assertTrue(maxOf(name.y + name.height, gain.y + gain.height) <= bar.y, "$name $gain $bar")
            assertTrue(gain.x + gain.width <= bar.x + bar.width)
        }
    }

    @Test fun skillGainsAddUpWhileTheCardIsOpen() {
        val cards = SkillCards(font)
        fun gain(type: SkillType, now: Long) = cards.gain(player, type, 5, at(3, 0.5), now)
        gain(SkillType.MINING, 0)
        val first = cards.visible(player, 0, 0)!!
        gain(SkillType.MINING, 3_000)
        val second = cards.visible(player, 0, 3_000)!!
        assertEquals(10, second.gained); assertTrue(first.key === second.key)
        gain(SkillType.FISHING, 3_100) // the free slot
        assertEquals(SkillType.FISHING, cards.visible(player, 1, 3_100)!!.skill)
        gain(SkillType.FARMING, 3_200) // no free slot: the older one
        assertEquals(SkillType.FARMING, cards.visible(player, 0, 3_200)!!.skill)
        gain(SkillType.FARMING, 6_500) // already closing: a new card
        assertEquals(5, cards.visible(player, 0, 6_500)!!.gained)
        assertNull(cards.visible(player, 1, 6_600)); assertNull(cards.visible(player, 0, 10_000))
        cards.forget(player); assertNull(cards.visible(player, 0, 6_500))
    }

    @Test fun cardsNeverOverlapEvenOnTheSmallestScreen() {
        val screen = HudScreen(320, 240)
        val areas = listOf(Rectangle(0, 4, 190, 15), // currency band
            check(screen.draw("location_hud", location(Place("가나다라마바사아자차카타", "폐허가 된 차원문")))),
            check(screen.draw("notice_hud", notice("alert", "가".repeat(200)))),
            check(screen.draw("skill_hud", skill(Triple(SkillType.MINING, 10, at(12, 0.6)))).filter { it.width > 0 }),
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

    private fun mine(clock: MineCard, vararg mates: MineCard) = (0..MineCards.MATES).flatMap { slot ->
        val card = (listOf(clock) + mates).getOrNull(slot); val name = if (slot == 0) "clock" else "mate$slot"
        listOf("panel" to card?.panel, "label" to card?.label, "value" to card?.value, "bar" to card?.bar).map { (part, text) -> "mine_${name}_$part" to (text ?: "") }
    }.toMap()

    private val mineCards = MineCards(font)
    private fun clock(floor: String = "74층", theme: String = "얼음", left: Long = 754_000, paused: Boolean = false) = mineCards.clock(floor, theme, left, 900_000, paused)

    @Test fun mineCardsHoldTheirTextAndStayAboveTheSkillCard() {
        val names = listOf("알렉스", "가나다라마바사아", "ABCDEFGHIJKLMNOP", "_")
        for (floor in listOf("지하 1층", "2층", "150층")) for (theme in listOf("돌", "구리 기계소", "창백한 뿌리", "공명 수정동")) for (left in listOf(0L, 900_000L, 5_999_000L))
            for (name in names) for (away in listOf(null, "공통 층", "150층", "지하 1층")) for (health in listOf(0.0, 0.4, 7.0, 20.0, 1024.0)) {
                val mate = mineCards.mate("a", name, health, maxOf(20.0, health), away)
                val drawn = HudScreen(320, 240).draw("mine_status_hud", mine(clock(floor, theme, left, paused = name == "_"), mate, mate, mate))
                for ((slot, card) in drawn.chunked(4).withIndex()) {
                    val panel = check(card)
                    assertEquals(Rectangle(0, 28 + if (slot == 0) 0 else 1 + 20 * slot, MineCards.WIDTH, 19), panel)
                    val (bar, label, value) = card.drop(1).map { it.ink!! }
                    assertTrue(label.x + label.width < value.x, "$floor $theme $name $away $health: $label $value")
                    assertTrue(maxOf(label.y + label.height, value.y + value.height) <= bar.y)
                    assertEquals(104, bar.x + bar.width); assertTrue(value.x + value.width <= 104)
                }
                assertTrue(drawn.mapNotNull { it.ink }.all { it.y + it.height <= 112 })
            }
    }

    @Test fun mineHeadsSitInTheirCards() {
        val mate = mineCards.mate("a", "알렉스", 20.0, 20.0, null)
        val cards = HudScreen(480, 270).draw("mine_status_hud", mine(clock(), mate, mate, mate)).chunked(4).drop(1)
        val heads = HudScreen(480, 270).heads("mine_status_hud")
        assertEquals(listOf("mine_mate1_head", "mine_mate2_head", "mine_mate3_head"), heads.keys.toList())
        for ((card, head) in cards.zip(heads.values)) {
            assertTrue(card[0].ink!!.contains(head), "$head")
            for (part in card.drop(1)) assertTrue(head.x + head.width < part.ink!!.x)
        }
    }

    @Test fun mineColoursFollowTheStates() {
        assertTrue(MineColor.WHITE in clock().value && MineColor.BLUE in clock().bar)
        assertTrue(MineColor.PINK in clock(left = 600_000).value && MineColor.PINK !in clock(left = 600_001).bar)
        assertTrue(MineColor.RED in clock(left = 180_000).value && MineColor.PINK in clock(left = 180_001).value)
        val paused = clock(left = 60_000, paused = true)
        assertTrue("멈춤" in paused.label && "얼음" !in paused.label && MineColor.BLUE in paused.value)
        fun mate(health: Double, away: String? = null) = mineCards.mate("a", "알렉스", health, 20.0, away)
        assertTrue(MineColor.GREEN in mate(8.1).bar && MineColor.RED in mate(8.0).bar)
        assertTrue(MineColor.GOLD in mate(20.0, "71층").value && "71층" in mate(20.0, "71층").value)
        assertTrue(mate(0.0).down && "쓰러짐" in mate(0.0, "71층").value)
    }

    @Test fun onlyTheExpectedMineValueIsRead() {
        val mate = UUID(0, 2)
        val state = MineState.of(arrayOf<Any>("74층", "얼음", 5L, 9L, true, mapOf(mate to "71층")))!!
        assertEquals(mapOf(mate to "71층"), state.mates); assertTrue(state.paused)
        assertNull(MineState.of(null)); assertNull(MineState.of("74층")); assertNull(MineState.of(arrayOf<Any>("74층", "얼음", 5, 9L, true, mapOf(mate to "71층"))))
    }

    private data class Card(val set: Int, val id: Int, val hud: String, val values: Map<String, String>)

    /** Not a check: -Dhud.preview=<folder> writes transparent pictures for tools/hud_preview.py. */
    @Test fun preview() {
        val folder = File(System.getProperty("hud.preview") ?: "build/hud-preview").apply { mkdirs() }
        fun save(name: String, draw: HudScreen.() -> Unit) = ImageIO.write(HudScreen(480, 270).apply(draw).image, "png", File(folder, "$name.png"))
        save("1") {
            draw("location_hud", location(Place("에고 아일랜드", region = true)))
            draw("notice_hud", notice("notice", "잠시 후 서버 점검이 시작됩니다."))
            draw("skill_hud", skill(Triple(SkillType.MINING, 30, at(12, 0.6))))
            draw("system_hud", system("이 지역의 동물은 잡을 수 없습니다."))
        }
        save("2") {
            draw("location_hud", location(Place("평원", "약탈자 전초기지")))
            draw("notice_hud", notice("alert", "5분 뒤 서버가 재시작됩니다.\n안전한 곳으로 이동해 주세요."))
            draw("system_hud", system("근처 6칸에 다른 과수가 있어 심을 수 없습니다.\n과수끼리는 10칸 이상 띄워 주세요.\n복숭아, 오렌지, 레몬, 키위 나무가\n모두 과수에 들어갑니다."))
            draw("skill_hud", skill(Triple(SkillType.PROCESSING, 15, at(27, 0.35)), Triple(SkillType.FISHING, 0, at(50, 0.0, promoted = 0))))
        }
        save("3") { draw("system_hud", system("과일이 열리는 특별한 나무입니다!\n한 번 더 부수면 나무가 베어집니다.", warning = true)) }
        save("4") { draw("system_hud", system("이 지역의 동물은 잡을 수 없습니다.", warning = true)) }
        save("5") {
            val mates = arrayOf(mineCards.mate("a", "알렉스", 20.0, 20.0, null), mineCards.mate("b", "카이", 7.0, 20.0, null), mineCards.mate("c", "아리", 13.0, 20.0, "71층"))
            draw("mine_status_hud", mine(clock(), *mates))
            draw("skill_hud", skill(Triple(SkillType.MINING, 30, at(12, 0.6))))
        }
        for ((index, clock) in listOf(clock(left = 598_000), clock(left = 161_000), clock(paused = true), clock("150층", "창백한 뿌리")).withIndex())
            save("mine-clock-${index + 1}") { draw("mine_status_hud", mine(clock, mineCards.mate("a", "카이", 0.0, 20.0, null))) }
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
