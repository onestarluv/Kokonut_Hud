import kr.toxicity.hud.util.*
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.minimessage.tag.Tag
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
import kotlin.test.Test
import kotlin.test.assertEquals

/** The HUD panels (bootstrap HudPanel) rely on `<shift:n>` and `<color:..>` being measured exactly inside one text element. */
class PanelTextWidthTest {
    private val space = Key.key("test:space")
    private val mini = MiniMessage.builder().tags(TagResolver.resolver(TagResolver.standard(), TagResolver.resolver("shift") { queue, _ ->
        val shift = queue.pop().value().toInt().toSpaceComponent()
        Tag.selfClosingInserting(shift.component.font(space))
    })).build()

    @Test fun shiftsAndColoursKeepTheWidth() {
        val glyphs = mapOf('A'.code to 2, 'B'.code to 64, 'C'.code to 32, 'I'.code to 64, '가'.code to 7)
        fun width(text: String) = (mini.deserialize(text) as Component).split(SplitOption(Int.MAX_VALUE, 0, false)) { (style, code) ->
            if (style.font() == space) code - 0xD0000 else glyphs.getValue(code) + 1
        }.single().width
        assertEquals(2 + 64 + 32 + 64, width("<color:#8FD3FF>A</color><shift:-1>B<shift:-1>C<shift:-1>I<shift:-1>"))
        assertEquals(162, width("<shift:9>가가가<shift:129>"))
        assertEquals(162, width("<shift:9><color:#F59A23>가가가</color><shift:129>"))
        assertEquals(162, width("<shift:9><color:#F59A23><shadow:#F59A23FE>가가가</shadow></color><shift:129>"))
    }

    /** The shader tells a shadow by its opacity (254), and the layout's own shadow colour must not replace the code. */
    @Test fun shadowCodeOverridesTheLayoutsShadow() {
        val glyphs = mini.deserialize("<color:#F59A23><shadow:#F59A23FE>가</shadow></color>")
        val text = (glyphs as Component).split(SplitOption(Int.MAX_VALUE, 0, false)) { 8 }.single().shadow(0xFF0A1118.toInt())
        val found = ArrayList<Int?>()
        fun walk(part: Component, shadow: Int?) {
            val own = part.shadowColor()?.value() ?: shadow
            if (part is net.kyori.adventure.text.TextComponent && part.content().isNotEmpty()) found += own
            part.children().forEach { walk(it, own) }
        }
        walk(text.component.build().compact(), null)
        assertEquals(listOf<Int?>(0xFEF59A23.toInt()), found)
    }
}
