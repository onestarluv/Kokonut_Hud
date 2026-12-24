import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;

import static org.lwjgl.opengl.GL33C.*;

/**
 * The HUD's opening and closing, drawn by the real 26.3 text shader on this computer's graphics card, without the game.
 *
 * UnfoldPreview &lt;old.zip&gt; &lt;new.zip&gt; &lt;client jar&gt; &lt;glyph folder&gt; &lt;output folder&gt; [background.png]
 *   zips: a server pack and what compose_text_shader.py made of it; glyph folder: bootstrap/bukkit/build/hud-preview/glyphs.
 * 1. Ordinary glyphs, in the GUI and in every old HUD layout: the new shader must not change a pixel.
 * 2. When a card stands still or has just finished opening every frame must be the same picture; a closed one must be gone.
 * 3. Writes unfold-1.mp4 and unfold-2.mp4 (60 frames a second; needs ffmpeg) and unfold-frames.png.
 *
 * Helpers come from Kokonut_UI/tools/SmithyFxPreview.java; run in Kokonut_UI with its class path (see there).
 */
public class UnfoldPreview {
    record Glyph(int set, int state, SmithyFxPreview.Quad quad) { }

    static final int W = 480, H = 270, ZOOM = 4;
    static BufferedImage back;

    public static void main(String[] args) throws Exception {
        GLFW.glfwInit();
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, 0);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
        GLFW.glfwMakeContextCurrent(GLFW.glfwCreateWindow(64, 64, "", 0, 0));
        GL.createCapabilities();
        glBindVertexArray(glGenVertexArrays());
        SmithyFxPreview.vbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, SmithyFxPreview.vbo);
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 24, 0);
        glVertexAttribPointer(1, 4, GL_UNSIGNED_BYTE, true, 24, 12);
        glVertexAttribPointer(2, 2, GL_FLOAT, false, 24, 16);
        for (int i = 0; i < 3; i++) { glEnableVertexAttribArray(i); SmithyFxPreview.blocks[i] = glGenBuffers(); }
        int before = program(args[0], args[2]), after = program(args[1], args[2]);
        Path out = Path.of(args[4]);
        Files.createDirectories(out);
        if (args.length > 5) back = ImageIO.read(new File(args[5]));

        boolean ok = before > 0 && after > 0 && same(before, after);
        List<Glyph> glyphs = new ArrayList<>();
        Map<String, SmithyFxPreview.Texture> textures = new HashMap<>();
        for (String line : Files.readAllLines(Path.of(args[3], "quads.txt"))) {
            String[] s = line.split(" ");
            var t = textures.computeIfAbsent(s[7] + " " + s[5], k -> {
                try { return SmithyFxPreview.texture(ImageIO.read(new File(args[3], s[7] + ".png")), 7, 9, Float.parseFloat(s[5]), 256, 256); }
                catch (IOException e) { throw new UncheckedIOException(e); }
            });
            glyphs.add(new Glyph(Integer.parseInt(s[0]), Integer.parseInt(s[1]), new SmithyFxPreview.Quad(t, hudX(Integer.parseInt(s[3])),
                    hudY(Integer.parseInt(s[2]), Integer.parseInt(s[4])), (int) Long.parseLong(s[6], 16))));
        }
        for (int set = 1; set <= 2; set++) {
            byte[] still = shot(after, glyphs, set, 1, 500, 1), empty = shot(after, List.of(), set, 1, 0, 1);
            ok &= report("set " + set + " stands still", Arrays.equals(still, shot(after, glyphs, set, 1, 23_999.9f, 1)));
            ok &= report("set " + set + " opened = still", Arrays.equals(still, shot(after, glyphs, set, 0, 108, 1)) && Arrays.equals(still, shot(after, glyphs, set, 0, 119, 1)));
            ok &= report("set " + set + " starts from nothing, also with a late clock", Arrays.equals(empty, shot(after, glyphs, set, 0, 100, 1)) && Arrays.equals(empty, shot(after, glyphs, set, 0, 97, 1)));
            ok &= report("set " + set + " closing begins = still", Arrays.equals(still, shot(after, glyphs, set, 2, 200, 1)) && Arrays.equals(still, shot(after, glyphs, set, 2, 198, 1)));
            ok &= report("set " + set + " closed = nothing", Arrays.equals(empty, shot(after, glyphs, set, 2, 206, 1)) && Arrays.equals(empty, shot(after, glyphs, set, 2, 260, 1)));
            ok &= report("set " + set + " survives the day's end", Arrays.equals(shot(after, glyphs, set, 0, 103, 1), shot(after, glyphs, set, 0, 23_103, 1)));
        }
        video(after, glyphs, out);
        System.out.println(ok ? "ALL GOOD" : "PROBLEMS, see above");
        System.exit(ok ? 0 : 1);
    }

    static float hudX(int x) { return W * 0.5f + x; }

    static float hudY(int id, int y) { return ((id + (1 << 10)) << 13) + 4095 + 10 + y; }

    static boolean report(String what, boolean ok) {
        System.out.println("  " + what + ": " + (ok ? "yes" : "NO"));
        return ok;
    }

    static int program(String zip, String client) throws Exception {
        var vanilla = SmithyFxPreview.zip(new ZipFile(client), "");
        var ours = SmithyFxPreview.folder(SmithyFxPreview.PACK);
        var shaders = SmithyFxPreview.zip(new ZipFile(zip), "betterhud_26_3/");
        String base = "assets/minecraft/shaders/core/text.";
        return SmithyFxPreview.program(SmithyFxPreview.define(SmithyFxPreview.expand(shaders.read(base + "vsh"), ours, vanilla), "IS_GUI"),
                SmithyFxPreview.define(SmithyFxPreview.expand(shaders.read(base + "fsh"), ours, vanilla), "IS_GUI"), zip, false);
    }

    static boolean same(int before, int after) {
        Random random = new Random(11);
        int different = 0, drawn = 0;
        for (int round = 0; round < 120; round++) {
            List<Glyph> quads = new ArrayList<>();
            float time = random.nextInt(24_000);
            for (int i = 0; i < 12; i++) {
                var q = SmithyFxPreview.sample(random, 7, W, H, 0);
                quads.add(new Glyph(1, 1, random.nextInt(3) == 0 ? q : new SmithyFxPreview.Quad(q.t, hudX(random.nextInt(200) - 90),
                        hudY(1 + random.nextInt(8), random.nextInt(200) - 90), q.argb)));
            }
            byte[] a = shot(before, quads, 1, 1, time, 1), b = shot(after, quads, 1, 1, time, 1), none = shot(after, List.of(), 1, 1, time, 1);
            for (int i = 0; i < a.length; i++) { if (a[i] != b[i]) different++; if (a[i] != none[i]) drawn++; }
            for (Glyph g : quads) glDeleteTextures(g.quad.texture);
        }
        System.out.println("other HUDs and GUI text: " + drawn + " values drawn, " + different + " differ from the old shader");
        return different == 0 && drawn > 100_000;
    }

    static final Map<Integer, Integer> TARGETS = new HashMap<>();

    static byte[] shot(int program, List<Glyph> glyphs, int set, int state, float ticks, int zoom) {
        int target = TARGETS.computeIfAbsent(zoom, z -> SmithyFxPreview.target(W * z, H * z));
        glBindFramebuffer(GL_FRAMEBUFFER, target);
        glViewport(0, 0, W * zoom, H * zoom);
        glClearColor(0.36f, 0.45f, 0.34f, 1);
        glClear(GL_COLOR_BUFFER_BIT);
        if (back != null && zoom > 1) {
            if (backTexture == null) backTexture = SmithyFxPreview.texture(back, 0, 0, 1, back.getWidth(), back.getHeight());
            glBindFramebuffer(GL_READ_FRAMEBUFFER, backFrame());
            glBlitFramebuffer(0, back.getHeight(), back.getWidth(), 0, 0, 0, W * zoom, H * zoom, GL_COLOR_BUFFER_BIT, GL_LINEAR);
            glBindFramebuffer(GL_FRAMEBUFFER, target);
        }
        for (Glyph g : glyphs) if (g.set == set && g.state == state) SmithyFxPreview.draw(program, g.quad, W, H, ticks / 24_000f);
        ByteBuffer pixels = BufferUtils.createByteBuffer(W * H * zoom * zoom * 4);
        glReadPixels(0, 0, W * zoom, H * zoom, GL_RGBA, GL_UNSIGNED_BYTE, pixels);
        byte[] bytes = new byte[pixels.capacity()];
        pixels.get(bytes);
        return bytes;
    }

    static SmithyFxPreview.Texture backTexture;
    static int backFrame;

    static int backFrame() {
        if (backFrame == 0) {
            backFrame = glGenFramebuffers();
            glBindFramebuffer(GL_READ_FRAMEBUFFER, backFrame);
            glFramebufferTexture2D(GL_READ_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, backTexture.id(), 0);
        }
        return backFrame;
    }

    /** Opens at 0.3 s, closes at 2 s, gone until 2.8 s; and a sheet of single frames. */
    static void video(int program, List<Glyph> glyphs, Path out) throws Exception {
        int w = W * ZOOM, h = H * ZOOM;
        float[] stills = {101, 102.5f, 104, 106, 108, 200, 202, 203.5f, 205};
        BufferedImage sheet = new BufferedImage(w * 3 / 2, h * 3 / 2, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < stills.length; i++) {
            BufferedImage frame = image(shot(program, glyphs, 2, stills[i] < 200 ? 0 : 2, stills[i], ZOOM), w, h);
            sheet.createGraphics().drawImage(frame.getScaledInstance(w / 2, h / 2, java.awt.Image.SCALE_AREA_AVERAGING), i % 3 * w / 2, i / 3 * h / 2, null);
        }
        ImageIO.write(sheet, "png", out.resolve("unfold-frames.png").toFile());
        for (int set = 1; set <= 2; set++) {
            Process p = new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", w + "x" + h, "-r", "60", "-i", "-",
                    "-vf", "vflip", "-c:v", "libx264", "-crf", "14", "-pix_fmt", "yuv420p", out.resolve("unfold-" + set + ".mp4").toString()).inheritIO().redirectInput(ProcessBuilder.Redirect.PIPE).start();
            try (OutputStream pipe = p.getOutputStream()) {
                for (int f = 0; f < 168; f++) {
                    float tick = f / 3f;
                    boolean closing = tick >= 40;
                    pipe.write(shot(program, glyphs, set, closing ? 2 : tick < 26 ? 0 : 1, closing ? 160 + tick : 94 + tick, ZOOM));
                }
            }
            p.waitFor();
        }
    }

    static BufferedImage image(byte[] b, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = ((h - 1 - y) * w + x) * 4;
            img.setRGB(x, y, (b[i] & 255) << 16 | (b[i + 1] & 255) << 8 | b[i + 2] & 255);
        }
        return img;
    }
}
