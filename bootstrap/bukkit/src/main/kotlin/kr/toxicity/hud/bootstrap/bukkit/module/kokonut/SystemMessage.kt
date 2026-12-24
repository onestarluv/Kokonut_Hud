package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.TranslatableComponent
import java.util.Properties
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** 핫바 위 시스템 메시지: 양쪽에 하늘색 선이 있는 판, 가운데 정렬한 글 최대 4줄. 줄이 늘면 위로 자란다. */
class SystemPanel(private val font: NoticeFont, private val lines: List<String>) {
    private val width = (lines.maxOf(font::width) + PADDING).let { it + it % 2 }

    fun panel(unfold: Unfold): String = HudPanel.draw(lines.size - 1, width, Tint.ACCENT, closed = true, centered = true, unfold)

    /** [slot] 0(맨 위)~3(맨 아래). 한 줄이면 맨 아래 칸만 쓴다. */
    fun line(slot: Int, unfold: Unfold): String = lines.getOrNull(slot - (MAX_LINES - lines.size))?.let {
        val text = font.width(it)
        HudPanel.place(unfold.text(font.draw(it), Tint.WHITE, HudPanel.reach(width, true)), text, (width - text) / 2, width)
    } ?: ""

    companion object {
        const val MAX_TEXT = 212
        const val MAX_LINES = 4
        private const val PADDING = 24
    }
}

/** 플레이어마다 하나씩, 새 메시지가 앞의 것을 바꾼다. 서버 스레드가 [show]로 넣고 렌더링 스레드는 [visible]만 읽는다. */
class SystemMessages(private val font: NoticeFont) {
    /** @property card 떠 있는 동안 바뀐 메시지끼리 같다: 판을 다시 펼치지 않고 내용만 바꾼다 */
    class Entry(val panel: SystemPanel, val from: Long, val until: Long, val card: Any)

    private val entries = ConcurrentHashMap<UUID, Entry>()

    /** @return 그릴 글자가 없으면 false */
    fun show(player: UUID, message: String, now: Long): Boolean {
        val lines = font.wrap(message, SystemPanel.MAX_TEXT, SystemPanel.MAX_LINES)
        if (lines.isEmpty()) return false
        val length = (3_000L + (lines.sumOf(String::length) - 25).coerceAtLeast(0) * 60L).coerceAtMost(8_000L)
        entries.compute(player) { _, last ->
            val open = last != null && now < last.until - UnfoldClock.CLOSE_MILLIS
            Entry(SystemPanel(font, lines), now, now + length, if (open) last.card else Any())
        }
        return true
    }

    fun visible(player: UUID, now: Long): Entry? = entries[player]?.takeIf { now < it.until }

    /** 같은 자리에 액션바 글이 뜨면 물러난다. 이 메시지보다 먼저 보낸 액션바가 늦게 도착한 것일 수 있어 직후에는 무시한다. */
    fun yieldToActionBar(player: UUID, now: Long) {
        entries.computeIfPresent(player) { _, entry -> entry.takeIf { now - it.from < GRACE_MILLIS } }
    }

    fun forget(player: UUID) {
        entries.remove(player)
    }

    companion object {
        const val GRACE_MILLIS = 50L
        private val entityNames by lazy {
            Properties().apply {
                SystemMessages::class.java.getResourceAsStream("/entity-names.properties")!!.reader(Charsets.UTF_8).use(::load)
            }
        }

        /** 글자만 꺼낸다. 클라이언트만 번역할 수 있는 부분(모르는 번역 키·조작키 등)이 있으면 null. */
        fun plain(component: Component): String? {
            val own = when (component) {
                is TextComponent -> component.content()
                is TranslatableComponent -> component.takeIf { it.arguments().isEmpty() }
                    ?.let { entityNames.getProperty(it.key()) ?: it.fallback() }
                else -> null
            } ?: return null
            return component.children().fold(own) { text, child -> text + (plain(child) ?: return null) }
        }
    }
}
