package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

/**
 * 글자 폭에 꼭 맞는 HUD 판. tools/hud_panels.py가 만든 조각(왼쪽 선 2px, 바탕 64·32…1px, 옅어지는 끝 64px)을 글자처럼 이어 붙인다.
 * 글리프는 다음 글자까지 1px을 띄우므로 조각마다 `<shift:-1>`로 되돌린다.
 *
 * @param row 높이별 줄(그림의 줄 순서)
 * @param centered true면 가운데에서 양옆으로, 아니면 왼쪽 끝에서 오른쪽으로 펼쳐진다
 * @param closed true면 옅어지는 끝 대신 오른쪽에도 선을 그린다
 */
object HudPanel {
    private const val LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
    private val PIECES = intArrayOf(64, 32, 16, 8, 4, 2, 1)
    private const val COLUMNS = 9
    const val BAR = 2
    const val TAIL = 64

    /** 펼침이 시작되는 곳에서 판 끝까지. */
    fun reach(width: Int, centered: Boolean) = if (centered) width / 2 else width

    fun draw(row: Int, width: Int, tint: Tint, closed: Boolean, centered: Boolean, unfold: Unfold): String {
        val reach = reach(width, centered)
        val body = unfold.color(if (closed) Part.CLOSED_PANEL else Part.PANEL, if (closed) Tint.ACCENT else Tint.WHITE, reach) // 닫힌 판은 셰이더가 늘 흰색으로 칠한다. 0이면 Kokonut_UI의 테두리 색(coreRim)과 겹칠 수 있다
        val edge = unfold.color(if (centered) Part.EDGE else Part.PANEL, tint, reach)
        return draw(row, width, closed, edge, body)
    }

    /** 펼침 효과 없이 실제 색으로 그린 왼쪽 판. 레이아웃에 `unfold`가 없어야 한다. */
    fun draw(row: Int, width: Int, edge: String): String = draw(row, width, false, edge, "#FFFFFF")

    private fun draw(row: Int, width: Int, closed: Boolean, edge: String, body: String): String {
        val left = width - BAR - if (closed) BAR else TAIL
        require(left >= 0) { "panel too narrow: $width" }
        return buildString {
            fun piece(column: Int) = append(LETTERS[row * COLUMNS + column]).append("<shift:-1>")
            fun bar() {
                append("<color:$edge>")
                append(LETTERS[row * COLUMNS]).append("</color><shift:-1>")
            }
            bar()
            append("<color:$body>")
            pieces(left) { piece(it + 1) }
            if (!closed) piece(COLUMNS - 1)
            append("</color>")
            if (closed) bar()
        }
    }

    /** 진행 막대(높이 2px): 찬 만큼 [tint], 나머지는 옅은 흰색. [reach]는 막대가 놓인 판의 펼침 거리. */
    fun gauge(width: Int, filled: Int, tint: Tint, reach: Int, unfold: Unfold): String =
        gauge(width, filled, unfold.color(Part.PANEL, tint, reach), unfold.color(Part.PANEL, Tint.WHITE, reach))

    /** 펼침 효과 없이 실제 색으로 그린 막대. */
    fun gauge(width: Int, filled: Int, color: String): String = gauge(width, filled, color, "#FFFFFF")

    private fun gauge(width: Int, filled: Int, full: String, empty: String): String = buildString {
        for ((row, length, color) in listOf(Triple(0, filled, full), Triple(1, width - filled, empty))) {
            if (length == 0) continue
            append("<color:$color>")
            pieces(length) { append(LETTERS[row * PIECES.size + it]).append("<shift:-1>") }
            append("</color>")
        }
    }

    private inline fun pieces(width: Int, draw: (Int) -> Unit) {
        var left = width
        for ((index, size) in PIECES.withIndex()) while (left >= size) {
            draw(index)
            left -= size
        }
    }

    /**
     * 판과 폭이 같아지도록 양쪽을 띄운 글자. HUD는 요소마다 따로 가운데 정렬하므로, 폭이 모두 같아야 판과 글자가 어긋나지 않는다.
     * [text]는 이미 [NoticeFont.draw]를 거친 글자, [textWidth]는 그 폭.
     */
    fun place(text: String, textWidth: Int, left: Int, width: Int): String =
        if (text.isEmpty()) "" else "${shift(left)}$text${shift(width - left - textWidth)}"

    private fun shift(pixels: Int) = if (pixels == 0) "" else "<shift:$pixels>"
}
