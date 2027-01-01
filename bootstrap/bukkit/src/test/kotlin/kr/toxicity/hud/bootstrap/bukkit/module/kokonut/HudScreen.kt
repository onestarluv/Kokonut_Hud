package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import org.yaml.snakeyaml.Yaml
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import kotlin.math.roundToInt

/**
 * Draws a text layout the way BetterHud and the client do, from the bundled yml and pictures: glyph advance = ink width x
 * scale + 1, `<shift>` tags, whole elements centred by their width. [SCALE] picture pixels are one GUI pixel.
 */
class HudScreen(val width: Int, val height: Int, private val origin: Boolean = false) {
    class Glyph(val image: BufferedImage, val advance: Int)
    /** One glyph as the client sends it to the graphics card: [x] and [y] from the layout's anchor, [argb] the vertex colour. */
    class Quad(val image: BufferedImage, val x: Int, val y: Int, val scale: Double, val argb: Int)
    class Drawn(val name: String, val left: Int, val width: Int, val ink: java.awt.Rectangle?)

    val image = BufferedImage(width * SCALE, height * SCALE, BufferedImage.TYPE_INT_ARGB)

    /** Set to collect the glyphs for tools/UnfoldPreview.java instead of painting them. */
    var quads: MutableList<Quad>? = null

    fun draw(hud: String, values: Map<String, String>): List<Drawn> {
        val entry = ((huds[hud] as Map<*, *>)["layouts"] as Map<*, *>).values.single() as Map<*, *>
        val gui = entry["gui"] as Map<*, *>; val pixel = entry["pixel"] as Map<*, *>
        val x = (if (origin) 0 else width * (gui["x"] as Int) / 100) + pixel["x"] as Int
        val y = (if (origin) 0 else height * (gui["y"] as Int) / 100) + pixel["y"] as Int
        val layout = layouts[entry["name"]] as Map<*, *>
        return (layout["texts"] as Map<*, *>).values.map { it as Map<*, *> }.map { text ->
            val pattern = (text["pattern"] as String).removeSurrounding("[", "]")
            drawText(pattern, values.getValue(pattern), text, x + text["x"] as Int, y + text["y"] as Int, layout["align"] == "center")
        }
    }

    /** The heads of a layout: where each is placed and its size, by its `follow`. */
    fun heads(hud: String): Map<String, java.awt.Rectangle> {
        val entry = ((huds[hud] as Map<*, *>)["layouts"] as Map<*, *>).values.single() as Map<*, *>
        val pixel = entry["pixel"] as Map<*, *>
        return ((layouts[entry["name"]] as Map<*, *>)["heads"] as Map<*, *>).values.map { it as Map<*, *> }.associate { head ->
            val size = 8 * ((headImages[head["name"]] as Map<*, *>)["pixel"] as Int)
            head["follow"] as String to java.awt.Rectangle(pixel["x"] as Int + head["x"] as Int, pixel["y"] as Int + head["y"] as Int, size, size)
        }
    }

    private fun drawText(name: String, value: String, text: Map<*, *>, x: Int, y: Int, center: Boolean): Drawn {
        val scale = (text["scale"] as Number).toDouble()
        val coded = "unfold" in (text["properties"] as? List<*> ?: emptyList<Any>())
        val glyphs = ArrayList<Triple<Glyph, Int, Int>>()
        var cursor = 0
        var color = (text["color"] as String).drop(1).toInt(16)
        val base = color
        var i = 0
        while (i < value.length) {
            if (value[i] == '<') {
                val tag = value.substring(i + 1, value.indexOf('>', i))
                when {
                    tag.startsWith("shift:") -> cursor += tag.drop(6).toInt()
                    tag.startsWith("color:#") -> color = tag.drop(7).toInt(16)
                    tag == "/color" -> color = base
                    tag.startsWith("shadow:#") -> check(tag == "shadow:#%06XFE".format(color)) { tag }
                    tag == "/shadow" -> {}
                    else -> error("unknown tag $tag")
                }
                i += tag.length + 2
                continue
            }
            if (value[i] == '\\') i++
            val glyph = glyph(text["name"] as String, value[i++], scale)
            glyphs += Triple(glyph, cursor, if (quads == null && coded) steady(color) else color)
            cursor += glyph.advance
        }
        val left = if (center) x - cursor / 2 else x
        val shadow = (text["outline"] as? String)?.toLong(16)?.toInt()
        quads?.let {
            for ((glyph, at, code) in glyphs) {
                if (shadow != null) it += Quad(glyph.image, left + at + 1, y + 1, scale, 0xFE shl 24 or code)
                it += Quad(glyph.image, left + at, y, scale, 0xFF shl 24 or code)
            }
            return Drawn(name, left, cursor, null)
        }
        var ink: java.awt.Rectangle? = null
        if (shadow != null) for ((glyph, at, _) in glyphs) paint(glyph.image, left + at + 1, y + 1, scale, shadow and 0xFFFFFF)
        for ((glyph, at, tint) in glyphs) paint(glyph.image, left + at, y, scale, tint)?.let { ink = ink?.union(it) ?: it }
        return Drawn(name, left, cursor, ink)
    }

    /** The colour the shader paints for a code of [Unfold.OPEN]. */
    private fun steady(code: Int): Int {
        check(code shr 14 == Unfold.STEADY && code and 0x2000 == 0) { "not a steady unfold code: %06X".format(code) }
        return if (code shr 6 and 3 == Part.CLOSED_PANEL.ordinal) 0xFFFFFF else Tint.entries[code shr 11 and 3].color.drop(1).toInt(16)
    }

    /** @return painted area in GUI pixels, rounded outwards */
    private fun paint(glyph: BufferedImage, x: Int, y: Int, scale: Double, tint: Int): java.awt.Rectangle? {
        var x0 = Int.MAX_VALUE; var y0 = Int.MAX_VALUE; var x1 = -1; var y1 = -1
        val dot = (scale * SCALE).roundToInt()
        for (v in 0 until glyph.height * dot) for (u in 0 until glyph.width * dot) {
            val source = glyph.getRGB(u / dot, v / dot)
            val alpha = source ushr 24
            if (alpha < 26) continue // the text shader's discard
            val px = x * SCALE + u; val py = y * SCALE + v
            check(px in 0 until image.width && py in 0 until image.height) { "off screen: $px, $py" }
            x0 = minOf(x0, px); y0 = minOf(y0, py); x1 = maxOf(x1, px); y1 = maxOf(y1, py)
            val under = image.getRGB(px, py)
            fun mix(bit: Int): Int {
                val over = (source shr bit and 255) * (tint shr bit and 255) / 255
                return (over * alpha + (under shr bit and 255) * (255 - alpha)) / 255 shl bit
            }
            image.setRGB(px, py, (maxOf(alpha, under ushr 24) shl 24) or mix(16) or mix(8) or mix(0))
        }
        if (x1 < 0) return null
        return java.awt.Rectangle(x0 / SCALE, y0 / SCALE, x1 / SCALE - x0 / SCALE + 1, y1 / SCALE - y0 / SCALE + 1)
    }

    companion object {
        const val SCALE = 4
        private fun yaml(path: String): Map<String, Any> = HudScreen::class.java.getResourceAsStream("/default/$path")!!.use { Yaml().load(it) }
        private val huds = yaml("huds/default-hud.yml")
        private val layouts = yaml("layouts/default-layout.yml")
        private val headImages = yaml("heads/mine-heads.yml")
        private val fonts = yaml("texts/panel-font.yml") + yaml("texts/notice-font.yml")
        private val cells = HashMap<Pair<String, Char>, BufferedImage>()

        init {
            for ((font, section) in fonts) for (sheet in ((section as Map<*, *>)["chars"] as Map<*, *>).values.map { it as Map<*, *> }) {
                val bitmap = HudScreen::class.java.getResourceAsStream("/default/assets/${sheet["file"]}")!!.use(ImageIO::read)
                val rows = (sheet["codepoints"] as List<*>).map { it as String }
                val w = bitmap.width / rows[0].length; val h = bitmap.height / rows.size
                for ((r, row) in rows.withIndex()) for ((c, char) in row.withIndex()) cells[font to char] = bitmap.getSubimage(c * w, r * h, w, h)
            }
        }

        private fun glyph(font: String, char: Char, scale: Double): Glyph {
            val cell = cells[font to char] ?: error("no glyph '$char' in $font")
            val ink = (cell.width - 1 downTo 0).first { x -> (0 until cell.height).any { cell.getRGB(x, it) ushr 24 != 0 } } + 1
            return Glyph(cell.getSubimage(0, 0, ink, cell.height), (ink * scale).roundToInt() + 1)
        }
    }
}
