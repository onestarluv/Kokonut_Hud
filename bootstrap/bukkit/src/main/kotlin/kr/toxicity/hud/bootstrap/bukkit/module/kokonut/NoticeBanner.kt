package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import java.util.Properties

/** HUD 글꼴(notice_font)의 글자 폭과 줄바꿈. 폭은 GUI px이고 한글은 모두 [hangul], 띄어쓰기는 빈 글자 [spaces]개. */
class NoticeFont(private val widths: Map<Int, Int>, private val hangul: Int, private val spaces: Int) {
    fun width(codepoint: Int): Int? = when (codepoint) {
        ' '.code -> widths.getValue(NBSP.code) * spaces // 그릴 때 [NBSP]로 바꾼다
        in 0xAC00..0xD7A3 -> hangul
        else -> widths[codepoint]
    }

    fun width(text: String): Int = text.codePoints().map { width(it) ?: 0 }.sum()

    /** HUD 글자는 MiniMessage로 해석되므로 태그로 읽히지 않게 막는다. */
    fun draw(text: String): String =
        text.replace("\\", "\\\\").replace("<", "\\<").replace(" ", NBSP.toString().repeat(spaces))

    /** 글꼴에 없는 글자(이모지·한자)는 네모로 보이므로 뺀다. */
    private fun drawable(text: String): String = buildString {
        text.codePoints().forEach { if (width(it) != null) appendCodePoint(it) }
    }.trim().replace(Regex(" +"), " ")

    /** 단어 단위로 [maxWidth]에 맞게 나눈다. [maxLines]를 넘으면 마지막 줄을 "…"로 끝낸다. */
    fun wrap(text: String, maxWidth: Int, maxLines: Int): List<String> {
        val lines = ArrayList<String>()
        for (paragraph in text.lines().map(::drawable).filter(String::isNotEmpty)) {
            var line = ""
            for (word in paragraph.split(' ')) {
                val joined = if (line.isEmpty()) word else "$line $word"
                if (width(joined) <= maxWidth) {
                    line = joined
                    continue
                }
                if (line.isNotEmpty()) lines += line
                line = ""
                word.codePoints().forEach { // 한 줄보다 긴 단어는 글자 단위로
                    val char = String(Character.toChars(it))
                    if (width(line + char) > maxWidth) {
                        lines += line
                        line = ""
                    }
                    line += char
                }
            }
            if (line.isNotEmpty()) lines += line
        }
        if (lines.size <= maxLines) return lines
        var last = lines[maxLines - 1]
        while (last.isNotEmpty() && width("$last…") > maxWidth) last = last.substring(0, last.offsetByCodePoints(last.length, -1))
        return lines.take(maxLines - 1) + "${last.trimEnd()}…"
    }

    companion object {
        /** 채팅과 같은 2px 띄어쓰기(notice_font의 빈 글자). BetterHud 기본 띄어쓰기는 4px로 고정이다. */
        const val NBSP = '\u00A0'

        /** 채팅과 같은 크기(scale 0.75). */
        fun load(): NoticeFont = NoticeFont(widths("/notice-widths.properties"), 8, 1)

        /** 원래 크기(scale 1.0): 입장 알림 제목. */
        fun loadTitle(): NoticeFont = NoticeFont(widths("/title-widths.properties"), 10, 2)

        private fun widths(resource: String): Map<Int, Int> {
            val properties = Properties()
            NoticeFont::class.java.getResourceAsStream(resource)!!.use(properties::load)
            return properties.entries.associate { (k, v) -> k.toString().toInt(16) to v.toString().toInt() }
        }
    }
}

/** 화면에 띄울 공지 카드 하나: 왼쪽 색 선, 제목, 최대 3줄. 글자는 모두 왼쪽 정렬이다. */
class NoticePanel(private val font: NoticeFont, private val kind: String, private val tint: Tint, private val lines: List<String>) {
    private val width = (maxOf(font.width(kind), lines.maxOf(font::width)) + LEFT + RIGHT).coerceAtLeast(MIN_WIDTH).let { it + it % 2 }

    fun panel(unfold: Unfold): String = HudPanel.draw(lines.size - 1, width, tint, closed = false, centered = true, unfold)
    fun title(unfold: Unfold): String = place(kind, tint, unfold)
    fun line(index: Int, unfold: Unfold): String = lines.getOrNull(index)?.let { place(it, Tint.WHITE, unfold) } ?: ""

    private fun place(text: String, tint: Tint, unfold: Unfold) =
        HudPanel.place(unfold.text(font.draw(text), tint, HudPanel.reach(width, true)), font.width(text), LEFT, width)

    companion object {
        const val MAX_TEXT = 212
        const val MAX_LINES = 3
        private const val LEFT = 9
        private const val RIGHT = 25
        private const val MIN_WIDTH = 100
    }
}

/** 공지는 겹치지 않고 차례로 보인다. 메인 스레드가 [show]로 넣고, 렌더링 스레드는 [visible]만 읽는다. */
class NoticeQueue(private val font: NoticeFont) {
    class Entry(val panel: NoticePanel, val from: Long, val until: Long)

    @Volatile
    private var entries: List<Entry> = emptyList()

    /** @param type Core 공지 종류 키. 시스템 알림은 자주 오므로 채팅에만 남긴다. */
    fun show(type: String, message: String, now: Long) {
        val (kind, tint) = when (type) {
            "notice" -> "공지" to Tint.ORANGE
            "alert" -> "경고" to Tint.RED
            else -> return
        }
        val lines = font.wrap(message, NoticePanel.MAX_TEXT, NoticePanel.MAX_LINES)
        if (lines.isEmpty()) return
        val waiting = entries.filter { now < it.until }
        if (waiting.size >= MAX_WAITING) return // 채팅에는 그대로 남아 있다
        val from = waiting.lastOrNull()?.until ?: now
        val length = (4_000L + lines.sumOf(String::length) * 70L).coerceIn(5_000L, 10_000L)
        entries = waiting + Entry(NoticePanel(font, kind, tint, lines), from, from + length)
    }

    fun visible(now: Long): Entry? = entries.firstOrNull { now >= it.from && now < it.until }

    companion object {
        const val MAX_WAITING = 5
    }
}
