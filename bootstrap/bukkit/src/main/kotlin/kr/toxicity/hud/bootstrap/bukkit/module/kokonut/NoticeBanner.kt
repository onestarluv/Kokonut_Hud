package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import java.util.Properties

/** 공지 배너 글꼴(notice_font)의 글자 폭과 줄바꿈. 폭은 GUI px, 한글은 모두 8. */
class NoticeFont(private val widths: Map<Int, Int>) {
    fun width(codepoint: Int): Int? = when (codepoint) {
        ' '.code -> widths[NBSP.code] // 그릴 때 [NBSP]로 바꾼다
        in 0xAC00..0xD7A3 -> 8
        else -> widths[codepoint]
    }

    fun width(text: String): Int = text.codePoints().map { width(it) ?: 0 }.sum()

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

        fun load(): NoticeFont {
            val properties = Properties()
            NoticeFont::class.java.getResourceAsStream("/notice-widths.properties")!!.use(properties::load)
            return NoticeFont(properties.entries.associate { (k, v) -> k.toString().toInt(16) to v.toString().toInt() })
        }
    }
}

/** 화면에 띄울 공지 하나. [type] 1 공지 · 2 경고, [panel] = 줄 수 × 10 + 바탕 폭 단계(1~3). */
class NoticePanel(val type: Int, val title: String, val lines: List<String>, textWidth: Int) {
    val panel: Int = lines.size * 10 + SIZES.indexOfFirst { textWidth <= it }.let { if (it < 0) SIZES.size else it + 1 }

    /** HUD 글자는 MiniMessage로 해석되므로 태그로 읽히지 않게 막는다. */
    fun line(index: Int): String = lines.getOrNull(index)?.replace("\\", "\\\\")?.replace("<", "\\<")?.replace(' ', NoticeFont.NBSP) ?: ""

    companion object {
        /** 바탕 폭 128·192·256에 들어가는 글자 폭. */
        val SIZES = intArrayOf(84, 148, 212)
        const val MAX_LINES = 3
    }
}

/** 공지는 겹치지 않고 차례로 보인다. 메인 스레드가 [show]로 넣고, 렌더링 스레드는 [visible]만 읽는다. */
class NoticeQueue(private val font: NoticeFont) {
    private class Entry(val panel: NoticePanel, val from: Long, val until: Long)

    @Volatile
    private var entries: List<Entry> = emptyList()

    /** @param type Core 공지 종류 키. 시스템 알림은 자주 오므로 채팅에만 남긴다. */
    fun show(type: String, message: String, now: Long) {
        val (kind, title) = when (type) {
            "notice" -> 1 to "공지"
            "alert" -> 2 to "경고"
            else -> return
        }
        val lines = font.wrap(message, NoticePanel.SIZES.last(), NoticePanel.MAX_LINES)
        if (lines.isEmpty()) return
        val waiting = entries.filter { now < it.until }
        if (waiting.size >= MAX_WAITING) return // 채팅에는 그대로 남아 있다
        val from = waiting.lastOrNull()?.until ?: now
        val length = (4_000L + lines.sumOf(String::length) * 70L).coerceIn(5_000L, 10_000L)
        entries = waiting + Entry(NoticePanel(kind, title, lines, lines.maxOf(font::width)), from, from + length)
    }

    fun visible(now: Long): NoticePanel? = entries.firstOrNull { now >= it.from && now < it.until }?.panel

    companion object {
        const val MAX_WAITING = 5
    }
}
