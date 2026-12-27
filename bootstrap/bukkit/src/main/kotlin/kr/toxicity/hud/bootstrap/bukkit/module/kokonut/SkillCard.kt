package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import kr.gomsv.kokonutCore.api.skill.SkillProgress
import kr.gomsv.kokonutCore.api.skill.SkillType
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** 숙련도 카드 한 장: 왼쪽에 이름과 레벨, 오른쪽에 얻은 경험치, 아래에 다음 레벨까지의 막대. */
class SkillCard(private val font: NoticeFont, skill: SkillType, private val gained: Long, progress: SkillProgress) {
    private val waits = progress.promotionPending()
    private val name = "${skill.label()} Lv.${progress.level()}"
    private val tint = if (waits) Tint.ORANGE else Tint.ACCENT
    private val filled = progress.xpNeed().let { need ->
        if (waits || need <= 0) CONTENT else (progress.xpInLevel() * CONTENT / need).toInt().coerceIn(0, CONTENT)
    }

    fun panel(unfold: Unfold): String = HudPanel.draw(0, WIDTH, tint, closed = false, centered = false, unfold)
    fun name(unfold: Unfold): String = unfold.text(font.draw(name), Tint.WHITE, WIDTH)

    /** 막대 오른쪽 끝에 맞춘다. */
    fun gain(unfold: Unfold): String {
        val text = if (waits) "승급 대기" else "+%,d".format(gained)
        val width = font.width(text)
        return HudPanel.place(unfold.text(font.draw(text), tint, WIDTH), width, CONTENT - width, CONTENT)
    }

    fun bar(unfold: Unfold): String = HudPanel.gauge(CONTENT, filled, tint, WIDTH, unfold)

    companion object {
        const val CONTENT = 96
        const val WIDTH = 140
    }
}

/**
 * 플레이어마다 카드 두 칸. 떠 있는 숙련도가 또 오르면 그 칸에서 얻은 양을 더하고, 다른 숙련도는 빈 칸이나 더 오래된 칸에 뜬다.
 * 서버 스레드가 [gain]으로 넣고 렌더링 스레드는 [visible]만 읽는다.
 */
class SkillCards(private val font: NoticeFont) {
    /** @property key 이어지는 동안 같다: 판을 다시 펼치지 않는다 */
    class Entry(val skill: SkillType, val gained: Long, val card: SkillCard, val until: Long, val key: Any)

    private val entries = ConcurrentHashMap<UUID, List<Entry?>>()

    fun gain(player: UUID, skill: SkillType, gained: Long, progress: SkillProgress, now: Long) {
        entries.compute(player) { _, last ->
            val slots = (last ?: listOf(null, null)).map { entry -> entry?.takeIf { now < it.until } }
            val same = slots.indexOfFirst { it?.skill == skill }
            val slot = if (same >= 0) same else slots.indices.minBy { slots[it]?.until ?: 0 }
            val open = slots[slot]?.takeIf { same >= 0 && now < it.until - UnfoldClock.CLOSE_MILLIS }
            val total = gained + (open?.gained ?: 0)
            val entry = Entry(skill, total, SkillCard(font, skill, total, progress), now + SHOW_MILLIS, open?.key ?: Any())
            slots.mapIndexed { index, old -> if (index == slot) entry else old }
        }
    }

    fun visible(player: UUID, slot: Int, now: Long): Entry? = entries[player]?.get(slot)?.takeIf { now < it.until }

    fun forget(player: UUID) {
        entries.remove(player)
    }

    companion object {
        const val SLOTS = 2
        const val SHOW_MILLIS = 3_500L
    }
}
