package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NoticeBannerTest {
    private val font = NoticeFont.load()

    @Test fun shortNoticeIsOneLineOnTheNarrowPanel() {
        val queue = NoticeQueue(font)
        queue.show("notice", "서버 점검 안내", 0)
        val panel = queue.visible(0)!!
        assertEquals(listOf("서버 점검 안내"), panel.lines)
        assertEquals("공지", panel.title)
        assertEquals(11, panel.panel)
        assertEquals("", panel.line(1))
        assertEquals("서버\u00A0점검\u00A0안내", panel.line(0))
        assertEquals(6 * 8 + 2 * 2, font.width(panel.lines[0]))
        assertNull(queue.visible(60_000))
    }

    @Test fun longNoticeWrapsByWordsAndEndsWithAnEllipsis() {
        val lines = font.wrap("새로운 업데이트가 적용되었습니다 ".repeat(12), 212, 3)
        assertEquals(3, lines.size)
        assertTrue(lines.all { font.width(it) <= 212 })
        assertTrue(lines.last().endsWith("…"))
        assertTrue(lines.first().split(' ').all { it in setOf("새로운", "업데이트가", "적용되었습니다") })
        assertTrue(font.wrap("가".repeat(60), 212, 3).let { it.joinToString("") == "가".repeat(60) })
    }

    @Test fun lineBreaksStayAndUnknownGlyphsAreDropped() {
        assertEquals(listOf("첫 줄", "둘째 줄"), font.wrap("첫 줄 🎉\n\n둘째 줄", 212, 3))
        assertEquals(emptyList(), font.wrap("🎉", 212, 3))
    }

    @Test fun systemMessagesStayInChat() {
        val queue = NoticeQueue(font)
        queue.show("system", "전설 물고기를 낚았습니다", 0)
        assertNull(queue.visible(0))
    }

    @Test fun noticesFollowEachOther() {
        val queue = NoticeQueue(font)
        queue.show("notice", "하나", 0)
        queue.show("alert", "둘", 1_000)
        assertEquals("하나", queue.visible(4_999)!!.line(0))
        assertEquals("둘", queue.visible(5_000)!!.line(0))
        assertEquals(2, queue.visible(5_000)!!.type)
        assertNull(queue.visible(10_000))
    }

    @Test fun tagsAreShownAsText() {
        assertEquals("\\<red>a\\\\b", NoticePanel(1, "공지", listOf("<red>a\\b"), 10).line(0))
    }
}
