import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Builds the currency HUD's band: a dark strip fading out to the right with a light-blue edge, and the three currency
 * icons on it. Drawn at its final size (HUD scale 1.0) so every pixel stays square.
 *
 * java tools/HudChips.java art/icons common-resources/default/assets/currency common-resources/default/fonts/galmuri11.ttf
 * reads silver_hud.png, gold_hud.png (8 x 8), kokonut_mini.png (9 x 9, picture in its bottom right 8 x 8)
 * -> bar.png (190 x 15), balance.png (digits)
 *
 * Each icon sits in the bottom right corner of a 9 x 9 cell, so all three share their height and the gap to the digits.
 * The balances start 13 px after their cell (layout currency_bar). The text shader drops pixels under 10 % alpha, so the
 * fade stops above that.
 */
public class HudChips {
    static final int ICON = 9, WIDTH = 190, HEIGHT = 15, ICON_Y = 3;
    static final String[] FILES = {"silver_hud", "gold_hud", "kokonut_mini"};
    static final int[] ICON_X = {7, 84, 134};
    static final int SHADE = 0x0A1118, ACCENT = 0xFF8FD3FF;
    static final double LEFT_ALPHA = 0.66, RIGHT_ALPHA = 0.12;

    public static void main(String[] args) throws Exception {
        File icons = new File(args[0]), out = new File(args[1]);
        out.mkdirs();
        BufferedImage bar = band();
        for (int i = 0; i < FILES.length; i++) {
            BufferedImage icon = ImageIO.read(new File(icons, FILES[i] + ".png"));
            int left = ICON_X[i] + ICON - icon.getWidth(), top = ICON_Y + ICON - icon.getHeight();
            if (icon.getWidth() > ICON || icon.getHeight() > ICON) throw new IllegalArgumentException(FILES[i] + " must fit 9x9");
            for (int y = 0; y < icon.getHeight(); y++)
                for (int x = 0; x < icon.getWidth(); x++)
                    if ((icon.getRGB(x, y) >>> 24) != 0) bar.setRGB(left + x, top + y, icon.getRGB(x, y));
        }
        ImageIO.write(bar, "png", new File(out, "bar.png"));
        if (args.length > 2) {
            Font font = Font.createFont(Font.TRUETYPE_FONT, new File(args[2])).deriveFont(10f);
            ImageIO.write(balanceFont(font), "png", new File(out, "balance.png"));
        }
        System.out.println("bar -> " + out);
    }

    static BufferedImage band() {
        BufferedImage img = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < WIDTH; x++) {
            double alpha = LEFT_ALPHA + (RIGHT_ALPHA - LEFT_ALPHA) * x / (WIDTH - 1);
            int argb = x < 2 ? ACCENT : (int) Math.round(255 * alpha) << 24 | SHADE;
            for (int y = 0; y < HEIGHT; y++) img.setRGB(x, y, argb);
        }
        return img;
    }

    static BufferedImage balanceFont(Font font) {
        // Drop two repeated rows from the native 9px digits. Keep the baseline and the comma tail.
        int[] rows = {1, 2, 4, 5, 6, 8, 9, 10};
        String glyphs = "0123456789,.-";
        int cellWidth = 6;
        BufferedImage atlas = new BufferedImage(cellWidth * glyphs.length(), rows.length,
                BufferedImage.TYPE_INT_ARGB);
        FontRenderContext context = new FontRenderContext(null, true, true);
        for (int i = 0; i < glyphs.length(); i++) {
            char[] glyph = {glyphs.charAt(i)};
            BufferedImage nativeGlyph = new BufferedImage(10, 14, BufferedImage.TYPE_INT_ARGB);
            var graphics = nativeGlyph.createGraphics();
            graphics.setColor(Color.WHITE);
            graphics.fill(font.createGlyphVector(context, glyph).getOutline(0, 10));
            graphics.dispose();

            int left = nativeGlyph.getWidth();
            int right = -1;
            for (int row : rows) {
                for (int x = 0; x < nativeGlyph.getWidth(); x++) {
                    if ((nativeGlyph.getRGB(x, row) >>> 24) != 0) {
                        left = Math.min(left, x);
                        right = Math.max(right, x);
                    }
                }
            }
            if (left > right || right - left >= cellWidth) {
                throw new IllegalStateException("Unexpected glyph width: " + glyph[0]);
            }
            for (int y = 0; y < rows.length; y++) {
                for (int x = left; x <= right; x++) {
                    atlas.setRGB(i * cellWidth + x - left, y, nativeGlyph.getRGB(x, rows[y]));
                }
            }
        }
        return atlas;
    }
}
