package hook.phone;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.class_310;

/**
 * Poppins for the phone (Settings > Display > Font). Glyphs are drawn with Java2D at the exact pixel size they show at,
 * into one atlas per size, and put on screen 1:1: smooth letters, no scaling blur.
 */
final class PhoneFont {
    private PhoneFont() {
    }

    private static final String[] FILES = {"/assets/hook/phone/fonts/Poppins-Medium.ttf", "/assets/hook/phone/fonts/Poppins-SemiBold.ttf"};
    private static final Font[] BASE = new Font[2];
    private static final boolean[] FAILED = new boolean[2];
    private static final Map<Integer, Atlas> ATLASES = new HashMap<>();
    private static final FontRenderContext FRC = new FontRenderContext(null, true, true);
    /** Letters every atlas starts with (others are added when they first show up). */
    private static final String COMMON;

    static {
        StringBuilder b = new StringBuilder();
        for (char c = ' '; c <= '~'; c++) b.append(c);
        b.append("…·•—–°×÷→←✓äöüÄÖÜßéèàçñ€£");
        COMMON = b.toString();
    }

    static boolean available() {
        return base(false) != null;
    }

    static Font base(boolean bold) {
        int i = bold ? 1 : 0;
        if (BASE[i] == null && !FAILED[i]) {
            try (InputStream in = PhoneFont.class.getResourceAsStream(FILES[i])) {
                if (in == null) throw new IllegalStateException("missing " + FILES[i]);
                BASE[i] = Font.createFont(Font.TRUETYPE_FONT, in);
            } catch (Throwable t) {
                FAILED[i] = true;
            }
        }
        return BASE[i];
    }

    record Glyph(int u, int v, int w, int h, int ox, int oy, float adv) {}

    static final class Atlas {
        final int px;
        final boolean bold;
        final Font font, fallback;
        final Map<Character, Glyph> glyphs = new HashMap<>();
        BufferedImage img;
        int penX = 1, penY = 1, rowH;
        PhoneGfx.Tex tex;
        boolean dirty = true;
        int version;
        long usedAt = System.currentTimeMillis();

        Atlas(int px, boolean bold) {
            this.px = px;
            this.bold = bold;
            this.font = base(bold).deriveFont((float) px);
            this.fallback = new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, px);
            int side = px > 40 ? 1024 : 512;
            this.img = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
            for (int i = 0; i < COMMON.length(); i++) glyph(COMMON.charAt(i));
        }

        Glyph glyph(char c) {
            Glyph g = this.glyphs.get(c);
            if (g != null) return g;
            Font f = this.font.canDisplay(c) ? this.font : this.fallback;
            GlyphVector gv = f.createGlyphVector(FRC, new char[]{c});
            float adv = gv.getGlyphMetrics(0).getAdvanceX();
            Rectangle r = gv.getPixelBounds(FRC, 0f, 0f);
            if (r.width <= 0 || r.height <= 0) {
                g = new Glyph(0, 0, 0, 0, 0, 0, adv);
                this.glyphs.put(c, g);
                return g;
            }
            int w = r.width + 2, h = r.height + 2;
            if (this.penX + w + 1 > this.img.getWidth()) {
                this.penX = 1;
                this.penY += this.rowH + 1;
                this.rowH = 0;
            }
            if (this.penY + h + 1 > this.img.getHeight()) {
                // full: twice as tall, keep what is there
                BufferedImage bigger = new BufferedImage(this.img.getWidth(), this.img.getHeight() * 2, BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = bigger.createGraphics();
                gg.drawImage(this.img, 0, 0, null);
                gg.dispose();
                this.img = bigger;
            }
            Graphics2D gr = this.img.createGraphics();
            gr.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            gr.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            gr.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            gr.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            gr.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            gr.setColor(Color.WHITE);
            gr.drawGlyphVector(gv, this.penX - r.x + 1, this.penY - r.y + 1);
            gr.dispose();
            g = new Glyph(this.penX, this.penY, w, h, r.x - 1, r.y - 1, adv);
            this.penX += w + 1;
            this.rowH = Math.max(this.rowH, h);
            this.glyphs.put(c, g);
            this.dirty = true;
            return g;
        }

        float width(String s) {
            float w = 0;
            for (int i = 0; i < s.length(); i++) w += glyph(s.charAt(i)).adv;
            return w;
        }

        /** The texture, uploaded again when letters were added (rare: the common ones are there from the start). */
        PhoneGfx.Tex tex() {
            if (this.dirty || this.tex == null) {
                this.dirty = false;
                // a little gamma so thin strokes keep their weight on dark backgrounds
                BufferedImage up = new BufferedImage(this.img.getWidth(), this.img.getHeight(), BufferedImage.TYPE_INT_ARGB);
                int[] px = this.img.getRGB(0, 0, this.img.getWidth(), this.img.getHeight(), null, 0, this.img.getWidth());
                for (int i = 0; i < px.length; i++) {
                    int a = px[i] >>> 24;
                    if (a != 0) px[i] = (int) Math.round(Math.pow(a / 255.0, 0.85) * 255.0) << 24 | 0xFFFFFF;
                }
                up.setRGB(0, 0, up.getWidth(), up.getHeight(), px, 0, up.getWidth());
                PhoneGfx.Tex old = this.tex;
                this.tex = PhoneGfx.upload("phone_font/" + (this.bold ? "b" : "m") + this.px + "_" + (this.version++), up, false);
                if (old != null) class_310.method_1551().method_1531().method_4615(old.id());
            }
            return this.tex;
        }
    }

    private static int calls;

    /** Sizes not shown for a minute (the phone was smaller or bigger then) give their memory back. */
    private static void sweep() {
        long now = System.currentTimeMillis();
        ATLASES.values().removeIf(a -> {
            if (now - a.usedAt < 60_000L) return false;
            if (a.tex != null) class_310.method_1551().method_1531().method_4615(a.tex.id());
            return true;
        });
    }

    static Atlas atlas(int px, boolean bold) {
        int p = Math.max(5, Math.min(120, px));
        if (++calls % 2000 == 0) sweep();
        Atlas a = ATLASES.computeIfAbsent(p << 1 | (bold ? 1 : 0), k -> new Atlas(p, bold));
        a.usedAt = System.currentTimeMillis();
        return a;
    }
}
