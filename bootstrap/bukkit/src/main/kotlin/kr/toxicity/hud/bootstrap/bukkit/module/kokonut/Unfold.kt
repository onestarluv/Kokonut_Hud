package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import kr.toxicity.hud.api.player.HudPlayer
import org.bukkit.entity.Player
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** 셰이더가 칠하는 색. 순서가 곧 셰이더의 번호다. */
enum class Tint(val color: String) { WHITE("#FFFFFF"), ACCENT("#8FD3FF"), ORANGE("#F59A23"), RED("#FF8F86") }

/** 글자마다 다르게 움직인다. 순서가 곧 셰이더의 번호다. */
enum class Part {
    /** 오른쪽 끝이 부드러운 판. 펼쳐진 만큼만 보인다. */
    PANEL,
    /** 펼쳐지는 끝을 따라 움직이는 선. */
    EDGE,
    /** 판이 거의 펼쳐졌을 때 나타나는 글. */
    TEXT,
    /** 양쪽에 선이 있는 판. */
    CLOSED_PANEL,
}

/**
 * 한 화면에 그릴 펼침 상태. HUD는 초당 10번만 갱신되므로 시작 틱만 보내고, 움직임은 리소스팩 글자 셰이더
 * (`shaders/betterhud_26_3/text.vsh` Unfold)가 게임 프레임마다 계산한다.
 *
 * 글자 색 24비트: 시작 틱(1000으로 나눈 나머지, [STEADY]면 멈춘 상태) 10 · 닫는 중 1 · [Tint] 2 · 판의 펼침 거리 9 · [Part] 2.
 * 그림자는 불투명도 254로 구분한다. 레이아웃에 `properties: [unfold]`가 있어야 셰이더가 코드로 읽는다.
 */
data class Unfold(val start: Int, val closing: Boolean) {
    /** @param reach 펼침이 시작되는 곳에서 판 끝까지의 거리(px) */
    fun color(part: Part, tint: Tint, reach: Int): String {
        require(reach in 0..511) { "panel too wide: $reach" }
        val red = start shr 2
        val green = (start and 3 shl 6) or (if (closing) 32 else 0) or (tint.ordinal shl 3) or (reach shr 6)
        val blue = (part.ordinal shl 6) or (reach and 63)
        return "#%02X%02X%02X".format(red, green, blue)
    }

    /** 이미 [NoticeFont.draw]를 거친 글자에 색과 그림자를 입힌다. */
    fun text(text: String, tint: Tint, reach: Int): String {
        if (text.isEmpty()) return ""
        val color = color(Part.TEXT, tint, reach)
        return "<color:$color><shadow:${color}FE>$text</shadow></color>"
    }

    companion object {
        const val STEADY = 1023
        const val CLOCK = 1000
        val OPEN = Unfold(STEADY, false)
    }
}

/**
 * 플레이어마다 펼치기·접기를 시작한 틱을 기억한다. 렌더링 스레드에서만 부른다.
 *
 * 클라이언트 시계가 멈추거나 월드가 바뀌어도 가려진 채 남지 않도록, 펼친 뒤 [OPEN_MILLIS]가 지나면 멈춘 상태를 보낸다.
 */
class UnfoldClock {
    private class Seen(val card: Any, val tick: Long, val at: Long) {
        @Volatile
        var closeTick: Long? = null
    }

    private val seen = ConcurrentHashMap<UUID, Seen>()

    /** @param card 같은 것이 이어지는 동안은 다시 펼치지 않는다 */
    fun state(player: UUID, card: Any, now: Long, closeAt: Long, tick: Long): Unfold {
        val seen = seen.compute(player) { _, last -> last?.takeIf { it.card === card } ?: Seen(card, tick + 1, now) }!!
        if (now >= closeAt) {
            val start = seen.closeTick ?: (tick + 1).also { seen.closeTick = it }
            return at(if (jumped(start, tick)) tick - Unfold.CLOCK / 2 else start, true)
        }
        if (now - seen.at >= OPEN_MILLIS || jumped(seen.tick, tick)) return Unfold.OPEN
        return at(seen.tick, false)
    }

    fun forget(player: UUID) {
        seen.remove(player)
    }

    private fun jumped(start: Long, tick: Long) = tick - start !in -1L..MAX_TICKS

    private fun at(tick: Long, closing: Boolean) = Unfold(Math.floorMod(tick, Unfold.CLOCK), closing)

    companion object {
        const val OPEN_MILLIS = 1_000L

        /** 사라지기 이만큼 전에 접기 시작한다: 접는 0.3초 + HUD 갱신 간격. */
        const val CLOSE_MILLIS = 450L
        private const val MAX_TICKS = 60L
    }
}

/** 이 플레이어의 클라이언트 셰이더가 쓰는 시계(월드의 게임 시간). */
internal fun HudPlayer.gameTick(): Long = (handle() as? Player)?.world?.gameTime ?: 0
