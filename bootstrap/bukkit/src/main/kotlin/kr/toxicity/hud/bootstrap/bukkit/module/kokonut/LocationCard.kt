package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

/** 입장 알림 카드: 화면 왼쪽 끝의 하늘색 선, 큰 제목, 구조물이 있으면 아래에 작은 하늘색 글자. */
class LocationCard(place: Place) {
    val title: String
    val subtitle: String
    val panel: String

    init {
        val name = titleFont.wrap(place.title, MAX_TEXT, 1).firstOrNull() ?: ""
        val structure = place.subtitle?.let { textFont.wrap(it, MAX_TEXT, 1).firstOrNull() }
        title = titleFont.draw(name)
        subtitle = structure?.let(textFont::draw) ?: ""
        val text = maxOf(titleFont.width(name), structure?.let(textFont::width) ?: 0)
        panel = if (text == 0) "" else HudPanel.draw(if (structure == null) 0 else 1, text + PADDING, HudPanel.ACCENT, closed = false)
    }

    private companion object {
        const val MAX_TEXT = 200
        const val PADDING = 68 // 글자 왼쪽 8 + 옅어지는 오른쪽. 끝 조각(64)과 선(2)보다 넓어야 한다
        val titleFont by lazy(NoticeFont::loadTitle)
        val textFont by lazy(NoticeFont::load)
    }
}
