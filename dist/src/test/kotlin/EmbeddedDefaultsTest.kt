import org.yaml.snakeyaml.Yaml
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.assertEquals
import javax.imageio.ImageIO

class EmbeddedDefaultsTest {
    private fun yaml(path: String): Map<String, Any> =
        javaClass.getResourceAsStream("/$path")!!.use { Yaml().load(it) }

    @Test fun defaultHudExistsAndLayoutIsBundled() {
        val config = yaml("config.yml")
        val huds = yaml("default/huds/default-hud.yml")
        for (name in config["default-hud"] as List<*>) assertTrue(name in huds)
        assertTrue(yaml("default/layouts/default-layout.yml").isNotEmpty())
        assertTrue(yaml("default/images/default-image.yml").isNotEmpty())
        assertEquals("Nexo/pack/external_packs/Kokonut_HUD", config["build-folder-location"])
    }

    @Test fun currencyHudReferencesBundledImagesAndFont() {
        val images = yaml("default/images/default-image.yml")
        val layout = yaml("default/layouts/default-layout.yml")["currency_bar"] as Map<*, *>
        val fonts = yaml("default/texts/currency-font.yml")
        for (entry in (layout["images"] as Map<*, *>).values) {
            val image = images[(entry as Map<*, *>)["name"]] as Map<*, *>
            assertTrue(javaClass.getResource("/default/assets/${image["file"]}") != null, "missing ${image["file"]}")
        }
        val patterns = (layout["texts"] as Map<*, *>).values.map { (it as Map<*, *>)["pattern"] }
        assertEquals(listOf("[currency_silver]", "[currency_gold]", "[currency_kokonut]"), patterns)
        for (entry in (layout["texts"] as Map<*, *>).values) assertTrue((entry as Map<*, *>)["name"] in fonts)

        val font = fonts["currency_font"] as Map<*, *>
        assertEquals("bitmap", font["type"])
        val atlas = (font["chars"] as Map<*, *>)["balance"] as Map<*, *>
        val glyphs = (atlas["codepoints"] as List<*>).single() as String
        val bitmap = javaClass.getResourceAsStream("/default/assets/${atlas["file"]}")!!.use { ImageIO.read(it) }
        assertEquals("0123456789,.-", glyphs)
        assertEquals(8, bitmap.height)
        val cellWidth = bitmap.width / glyphs.length
        assertEquals(bitmap.width, cellWidth * glyphs.length)
        for (index in glyphs.indices) {
            assertTrue((0 until bitmap.height).any { row ->
                (0 until cellWidth).any { column -> bitmap.getRGB(index * cellWidth + column, row) ushr 24 != 0 }
            }, "missing glyph ${glyphs[index]}")
        }
    }

    @Test fun currencyBandKeepsPixelArtSharpAndVisible() {
        // Pixel art only stays even at whole-number scales; the text shader drops pixels under 10 % alpha, which would eat the fade's end.
        val layout = yaml("default/layouts/default-layout.yml")["currency_bar"] as Map<*, *>
        val entry = (layout["images"] as Map<*, *>).values.single() as Map<*, *>
        assertEquals(1.0, (entry["scale"] as Number).toDouble(), "band scale")
        val band = currencyBand()
        assertEquals(190, band.width); assertEquals(15, band.height)
        for (x in 0 until band.width) for (y in 0 until band.height) assertTrue(band.getRGB(x, y) ushr 24 >= 26, "invisible pixel at $x, $y")
        // The HUD starts at the screen's left edge.
        val hud = ((yaml("default/huds/default-hud.yml")["currency_hud"] as Map<*, *>)["layouts"] as Map<*, *>).values.single() as Map<*, *>
        assertEquals(0, (hud["pixel"] as Map<*, *>)["x"])
    }

    private fun currencyBand() = javaClass.getResourceAsStream(
        "/default/assets/${(yaml("default/images/default-image.yml")["currency_band"] as Map<*, *>)["file"]}")!!.use { ImageIO.read(it) }

    @Test fun locationBannerIsCentredAndSwitchesByLineCount() {
        val images = yaml("default/images/default-image.yml")
        val layouts = yaml("default/layouts/default-layout.yml")
        val hud = yaml("default/huds/default-hud.yml")["location_hud"] as Map<*, *>
        for (entry in (hud["layouts"] as Map<*, *>).values.map { it as Map<*, *> }) {
            assertEquals(50, ((entry["gui"] as Map<*, *>)["x"] as Number).toInt(), "banner sits at the top centre")
        }
        for ((name, lines, height) in listOf(Triple("location_banner", "1", 20), Triple("location_banner_tall", "2", 34))) {
            val layout = layouts[name] as Map<*, *>
            assertEquals("center", layout["offset"]); assertEquals("center", layout["align"])
            val condition = (layout["conditions"] as Map<*, *>).values.single() as Map<*, *>
            assertEquals("location_lines", condition["first"]); assertEquals(lines, condition["second"])
            val image = (layout["images"] as Map<*, *>).values.single() as Map<*, *>
            val file = (images[image["name"]] as Map<*, *>)["file"]
            val bitmap = javaClass.getResourceAsStream("/default/assets/$file")!!.use { ImageIO.read(it) }
            assertEquals(176, bitmap.width); assertEquals(height, bitmap.height)
            val texts = (layout["texts"] as Map<*, *>).values.map { it as Map<*, *> }
            assertEquals(lines.toInt(), texts.size)
            for (text in texts) {
                assertTrue((text["y"] as Number).toInt() + 8 < height - 3, "text stays on the plate")
                assertEquals("location_font", text["name"], "the currency font has no Hangul glyphs")
            }
        }
        val font = yaml("default/texts/location-font.yml")["location_font"] as Map<*, *>
        assertTrue("korean" in font["include"] as List<*>, "banner names are Korean")
        assertTrue(javaClass.getResource("/default/fonts/${font["file"]}") != null, "Galmuri is bundled")
        assertEquals(10, font["scale"], "Galmuri11 is only pixel-exact on its 10 px grid")
    }

    @Test fun widestBalancesStopBeforeTheNextIcon() {
        val texts = ((yaml("default/layouts/default-layout.yml")["currency_bar"] as Map<*, *>)["texts"] as Map<*, *>).values.map { it as Map<*, *> }
        val atlas = javaClass.getResourceAsStream("/default/assets/currency/balance.png")!!.use { ImageIO.read(it) }
        val glyphs = "0123456789,.-"; val cell = atlas.width / glyphs.length
        fun width(value: String) = value.sumOf { char ->
            val left = glyphs.indexOf(char) * cell
            (0 until cell).last { x -> (0 until atlas.height).any { y -> atlas.getRGB(left + x, y) ushr 24 != 0 } } + 2
        }
        val band = currencyBand()
        val icons = listOf(7, 84, 134) // tools/HudChips.java ICON_X
        val widest = listOf("888,888.88", "8,888", "8,888")
        for ((index, text) in texts.withIndex()) {
            val x = text["x"] as Int; val y = text["y"] as Int
            assertEquals(icons[index] + 13, x, "the balance follows its icon")
            assertTrue(y >= 2 && y + atlas.height + 1 <= band.height - 2, "digits and shadow stay inside the band")
            assertTrue(x + width(widest[index]) + 1 < (icons.getOrNull(index + 1) ?: band.width), "${text["pattern"]} reaches the next icon")
            assertEquals("#FFFFFF", text["color"]); assertEquals("FF15181C", text["outline"], "drop shadow")
        }
    }

    @Test fun fishingAuraGaugeFitsItsFrame() {
        val images = yaml("default/images/default-image.yml")
        val layout = yaml("default/layouts/default-layout.yml")["fishing_aura_gauge"] as Map<*, *>
        val frame = (images["fishing_aura_frame"] as Map<*, *>)["file"]
        val fill = images["fishing_aura_fill"] as Map<*, *>
        assertEquals("listener", fill["type"])
        val frameImage = javaClass.getResourceAsStream("/default/assets/$frame")!!.use { ImageIO.read(it) }
        val fillImage = javaClass.getResourceAsStream("/default/assets/${fill["file"]}")!!.use { ImageIO.read(it) }
        assertEquals(13, frameImage.width) // 세로 게이지 두께
        assertEquals("up", fill["split-type"])
        assertEquals(fillImage.height, fill["split"])
        val fillEntry = (layout["images"] as Map<*, *>).values.map { it as Map<*, *> }.single { it["name"] == "fishing_aura_fill" }
        val x = fillEntry["x"] as Int; val y = fillEntry["y"] as Int
        assertTrue(x + fillImage.width <= frameImage.width - 2 && y + fillImage.height <= frameImage.height - 2, "fill inside the frame")
        assertTrue("fishing_aura_hud" in yaml("default/huds/default-hud.yml"))
    }

    @Test fun fishingMultiCastSkillSlotFitsItsFrame() {
        val images = yaml("default/images/default-image.yml")
        fun image(name: String) = javaClass.getResourceAsStream("/default/assets/${(images[name] as Map<*, *>)["file"]}")!!.use { ImageIO.read(it) }
        val frame = image("fishing_multicast_frame")
        val icon = image("fishing_multicast_icon")
        val cooldown = image("fishing_multicast_cooldown")
        assertEquals(16, icon.width); assertEquals(16, icon.height) // 스킬 아이콘은 16x16
        assertEquals(icon.width, cooldown.width); assertEquals(icon.height, cooldown.height)
        assertEquals(frame.width, image("fishing_multicast_reserved").width)
        val fill = images["fishing_multicast_cooldown"] as Map<*, *>
        assertEquals("listener", fill["type"]); assertEquals(cooldown.height, fill["split"])
        val layouts = yaml("default/layouts/default-layout.yml")
        for (name in listOf("fishing_multicast_skill", "fishing_multicast_skill_shifted")) {
            val entries = ((layouts[name] as Map<*, *>)["images"] as Map<*, *>).values.map { it as Map<*, *> }
            val iconEntry = entries.single { it["name"] == "fishing_multicast_icon" }
            val x = iconEntry["x"] as Int; val y = iconEntry["y"] as Int
            assertTrue(x >= 2 && y >= 2 && x + icon.width <= frame.width - 2 && y + icon.height <= frame.height - 2, "icon inside the frame")
        }
        assertTrue("fishing_multicast_hud" in yaml("default/huds/default-hud.yml"))
        assertTrue("multicast_font" in yaml("default/texts/multicast-font.yml"))
    }
    @Test fun enchantSkillSlotsUseTheMultiCastFrame() {
        val images = yaml("default/images/default-image.yml")
        fun image(name: String) = javaClass.getResourceAsStream("/default/assets/${(images[name] as Map<*, *>)["file"]}")!!.use { ImageIO.read(it) }
        for (skill in listOf("leap", "rush")) {
            val icon = image("enchant_${skill}_icon")
            assertEquals(16, icon.width); assertEquals(16, icon.height)
            assertEquals("enchant_${skill}_ratio",
                (((images["enchant_${skill}_cooldown"] as Map<*, *>)["setting"] as Map<*, *>)["listener"] as Map<*, *>)["value"])
        }
        val layouts = yaml("default/layouts/default-layout.yml")
        for (name in listOf("enchant_rush_skill", "enchant_leap_skill", "enchant_leap_skill_after_hand", "enchant_leap_skill_after_aura")) {
            assertTrue(name in layouts, name)
        }
        val hud = yaml("default/huds/default-hud.yml")["enchant_skill_hud"] as Map<*, *>
        assertEquals(4, (hud["layouts"] as Map<*, *>).size)
    }

    @Test fun noticeBannerPanelsHoldTheirText() {
        assertTrue("notice_hud" in yaml("config.yml")["default-hud"] as List<*>)
        val layout = yaml("default/layouts/default-layout.yml")["notice_banner"] as Map<*, *>
        val images = yaml("default/images/default-image.yml")
        val texts = (layout["texts"] as Map<*, *>).values.map { it as Map<*, *> }
        val panels = (layout["images"] as Map<*, *>).values.map { it as Map<*, *> }
        val values = panels.map { ((it["conditions"] as Map<*, *>).values.single() as Map<*, *>)["second"].toString().toInt() }
        assertEquals((1..3).flatMap { l -> (1..3).map { l * 10 + it } }, values)
        for ((image, value) in panels.zip(values)) {
            val bitmap = javaClass.getResourceAsStream("/default/assets/${(images[image["name"]] as Map<*, *>)["file"]}")!!.use { ImageIO.read(it) }
            assertEquals(listOf(128, 192, 256)[value % 10 - 1], bitmap.width)
            assertTrue((texts[value / 10]["y"] as Int) + 9 < bitmap.height - 3, "last line stays on the panel")
        }
        val font = yaml("default/texts/notice-font.yml")["notice_font"] as Map<*, *>
        for (sheet in (font["chars"] as Map<*, *>).values.map { it as Map<*, *> }) {
            val rows = (sheet["codepoints"] as List<*>).map { it.toString() }
            val bitmap = javaClass.getResourceAsStream("/default/assets/${sheet["file"]}")!!.use { ImageIO.read(it) }
            assertEquals(rows.size * 16, bitmap.height)
            assertEquals(1, rows.map(String::length).distinct().size)
            assertEquals(0, bitmap.width % rows.first().length)
        }
        for (text in texts) assertEquals(0.75, text["scale"], "16 rows x 0.75 = 12 px, so edges stay hard")
    }
}
