package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

/** 광산 카드의 선·막대·값 색. 펼침 효과([Unfold])를 쓰지 않으므로 셰이더 번호가 아닌 실제 색이다. */
internal object MineColor {
    const val WHITE = "#FFFFFF"
    const val BLUE = "#8FD3FF"
    const val PINK = "#FFAABE"
    const val RED = "#FF6B6B"
    const val GREEN = "#7ED978"
    const val GOLD = "#FFBE5A"
    const val GREY = "#A8B0B8"
}

/** 그릴 준비가 끝난 카드 한 장. 숙련도 카드와 같은 판을 쓴다. */
class MineCard(val panel: String, val label: String, val value: String, val bar: String, val head: String = "", val down: Boolean = false)

/** 에고광산 카드의 모양. 값만 받고 서버는 건드리지 않는다. */
class MineCards(private val font: NoticeFont) {
    /**
     * 지금 층과 남은 시간.
     * @param left 남은 밀리초
     * @param limit 막대가 가득 차는 밀리초
     */
    fun clock(floor: String, theme: String, left: Long, limit: Long, paused: Boolean): MineCard {
        val seconds = left.coerceAtLeast(0) / 1000
        val edge = when {
            paused -> MineColor.BLUE
            left <= RED_MILLIS -> MineColor.RED
            left <= PINK_MILLIS -> MineColor.PINK
            else -> MineColor.BLUE
        }
        val time = "%d:%02d".format(seconds / 60, seconds % 60)
        val note = if (paused) "멈춤" else theme
        val floorWidth = font.width(floor)
        val label = buildString {
            append(paint(floor, MineColor.WHITE))
            // 이름이 긴 층은 시간과 겹치지 않는 만큼만 보인다
            val fitted = fit(note, CONTENT - floorWidth - GAP * 2 - font.width(time))
            if (fitted.isNotEmpty()) append("<shift:$GAP>").append(paint(fitted, if (paused) MineColor.BLUE else MineColor.GREY))
        }
        return MineCard(
            panel(edge), label, right(time, if (edge == MineColor.BLUE && !paused) MineColor.WHITE else edge, CONTENT),
            gauge(CONTENT, if (limit <= 0) 0.0 else left.toDouble() / limit, edge),
        )
    }

    /**
     * 파티원 한 명.
     * @param account 머리를 찾을 계정 이름
     * @param away 다른 층이면 그 층, 같은 층이면 null
     */
    fun mate(account: String, name: String, health: Double, maxHealth: Double, away: String?): MineCard {
        val down = health <= 0
        val part = if (maxHealth <= 0) 0.0 else health / maxHealth
        val edge = if (down) MineColor.GREY else if (part <= LOW_HEALTH) MineColor.RED else MineColor.GREEN
        val value = if (down) "쓰러짐" else away ?: kotlin.math.ceil(health).toInt().toString()
        return MineCard(
            panel(edge), paint(fit(name, MATE_CONTENT - GAP - font.width(value)), if (down) MineColor.GREY else MineColor.WHITE),
            right(value, if (down) MineColor.GREY else if (away != null) MineColor.GOLD else edge, MATE_CONTENT),
            gauge(MATE_CONTENT, part, edge), account, down,
        )
    }

    private fun fit(text: String, width: Int): String = if (width < MIN_TEXT) "" else font.wrap(text, width, 1).firstOrNull().orEmpty()

    private fun paint(text: String, color: String) = if (text.isEmpty()) "" else "<color:$color>${font.draw(text)}</color>"

    private fun right(text: String, color: String, width: Int): String =
        font.width(text).let { HudPanel.place(paint(text, color), it, width - it, width) }

    private fun panel(edge: String) = HudPanel.draw(0, WIDTH, edge)

    /** 조금이라도 남아 있으면 1px은 보인다. */
    private fun gauge(width: Int, part: Double, color: String) =
        HudPanel.gauge(width, if (part <= 0) 0 else (part * width).toInt().coerceIn(1, width), color)

    companion object {
        const val WIDTH = SkillCard.WIDTH
        const val CONTENT = SkillCard.CONTENT
        /** 머리 오른쪽에 남는 폭. */
        const val MATE_CONTENT = 80
        const val MATES = 3
        const val PINK_MILLIS = 600_000L
        const val RED_MILLIS = 180_000L
        const val LOW_HEALTH = 0.4
        private const val GAP = 4
        private const val MIN_TEXT = 8
    }
}
