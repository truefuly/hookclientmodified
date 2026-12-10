package hook.phone;

import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.class_310;

/** Shared building blocks of the phone apps: bars, rows, switches, buttons, pixel glyphs, text fields, scrolling. */
final class PhoneUi {
    private PhoneUi() {
    }

    // ------------------------------------------------------------------ pixel glyphs (8 x 8, drawn as crisp blocks)

    private static final java.util.Map<String, String[]> GLYPHS = new java.util.HashMap<>();

    static {
        GLYPHS.put("keys", new String[]{"........", "11111111", "1.1.1.11", "11111111", "11.1.1.1", "11111111", "11....11", "11111111"});
        GLYPHS.put("back", new String[]{"....11..", "...11...", "..11....", ".11.....", ".11.....", "..11....", "...11...", "....11.."});
        GLYPHS.put("next", new String[]{"..11....", "...11...", "....11..", ".....11.", ".....11.", "....11..", "...11...", "..11...."});
        GLYPHS.put("plus", new String[]{"...11...", "...11...", "...11...", "11111111", "11111111", "...11...", "...11...", "...11..."});
        GLYPHS.put("send", new String[]{"...11...", "..1111..", ".111111.", "11.11.11", "...11...", "...11...", "...11...", "...11..."});
        GLYPHS.put("phone", new String[]{"11......", "111.....", "111.....", ".11.....", "..11....", "...111.1", "....1111", ".....111"});
        GLYPHS.put("video", new String[]{"........", "11111...", "11111.11", "11111111", "11111111", "11111.11", "11111...", "........"});
        GLYPHS.put("photo", new String[]{"11111111", "1......1", "1....1.1", "1......1", "1.1..1.1", "1111.111", "11111111", "........"});
        GLYPHS.put("mic", new String[]{"...11...", "..1111..", "..1111..", "..1111..", "1.1111.1", ".1....1.", "..1111..", "...11..."});
        GLYPHS.put("micoff", new String[]{"1..11...", ".11111..", "..1111..", "..1111..", "1.1111.1", ".1...11.", "..1111.1", "...11..."});
        GLYPHS.put("end", new String[]{"........", "........", ".111111.", "11111111", "11....11", "11....11", "........", "........"});
        GLYPHS.put("check", new String[]{"........", ".......1", "......11", ".....11.", "1...11..", "11.11...", ".111....", "..1....."});
        GLYPHS.put("x", new String[]{"11....11", "111..111", ".111111.", "..1111..", "..1111..", ".111111.", "111..111", "11....11"});
        GLYPHS.put("trash", new String[]{"..1111..", "11111111", ".1....1.", ".1.11.1.", ".1.11.1.", ".1.11.1.", ".1....1.", "..1111.."});
        GLYPHS.put("people", new String[]{"..11....", ".1111.11", ".1111111", "..11.111", "111111..", "11111111", "111111..", "........"});
        GLYPHS.put("flip", new String[]{"..1111..", ".1....1.", "1......1", "1....111", "111....1", "1......1", ".1....1.", "..1111.."});
        GLYPHS.put("mute", new String[]{"....1...", "...11...", "1111.1.1", "1111..1.", "1111..1.", "1111.1.1", "...11...", "....1..."});
        GLYPHS.put("speaker", new String[]{"....1...", "...11..1", "1111.1.1", "1111.1.1", "1111.1.1", "1111.1.1", "...11..1", "....1..."});
        GLYPHS.put("down", new String[]{"........", "........", "11....11", ".11..11.", "..1111..", "...11...", "........", "........"});
        GLYPHS.put("lock", new String[]{"..1111..", ".1....1.", ".1....1.", "11111111", "111..111", "111..111", "11111111", "........"});
        GLYPHS.put("grid", new String[]{"1..1..1.", "........", "........", "1..1..1.", "........", "........", "1..1..1.", "........"});
        GLYPHS.put("heart", new String[]{".11..11.", "11111111", "11111111", "11111111", ".111111.", "..1111..", "...11...", "........"});
        GLYPHS.put("star", new String[]{"...11...", "...11...", "11111111", ".111111.", "..1111..", ".11..11.", ".1....1.", "........"});
        GLYPHS.put("gear", new String[]{"...11...", ".111111.", ".11..11.", "111..111", "111..111", ".11..11.", ".111111.", "...11..."});
        GLYPHS.put("bell", new String[]{"...11...", "..1111..", ".111111.", ".111111.", ".111111.", "11111111", "........", "...11..."});
        GLYPHS.put("moon", new String[]{"..1111..", ".111....", "111.....", "111.....", "111.....", "1111...1", ".1111111", "..11111."});
        GLYPHS.put("sun", new String[]{"1..11..1", ".1....1.", "..1111..", "1.1111.1", "1.1111.1", "..1111..", ".1....1.", "1..11..1"});
        GLYPHS.put("info", new String[]{"...11...", "...11...", "........", "..111...", "...11...", "...11...", "...11...", "..1111.."});
        GLYPHS.put("hand", new String[]{".1.1.1..", ".1.1.1..", ".1.1.1.1", ".1111111", "11111111", "1111111.", ".11111..", "..1111.."});
        GLYPHS.put("font", new String[]{"..11....", ".1111...", "11..11..", "11..11..", "111111..", "11..11.1", "11..1111", "11...111"});
        GLYPHS.put("minus", new String[]{"........", "........", "........", "11111111", "11111111", "........", "........", "........"});
        GLYPHS.put("pin", new String[]{"..1111..", ".111111.", "111..111", "111..111", ".111111.", "..1111..", "...11...", "...11..."});
        GLYPHS.put("target", new String[]{"...11...", "..1111..", ".11..11.", "111..111", "111..111", ".11..11.", "..1111..", "...11..."});
        GLYPHS.put("list", new String[]{"11.11111", "........", "........", "11.11111", "........", "........", "11.11111", "........"});
        GLYPHS.put("share", new String[]{"...11...", "..1111..", ".1.11.1.", "...11...", "...11...", "1..11..1", "1......1", "11111111"});
        GLYPHS.put("search", new String[]{".1111...", "1....1..", "1....1..", "1....1..", ".1111...", ".....11.", "......11", "........"});
    }

    static void glyph(PhoneGfx g, String name, float x, float y, float size, int color) {
        if (g.vec(name, x, y, size, color)) return; // a smooth vector icon at its exact pixel size
        String[] rows = GLYPHS.get(name);
        if (rows == null) return;
        float px = size / 8f;
        for (int r = 0; r < 8; r++) {
            String row = rows[r];
            int start = -1;
            for (int c = 0; c <= 8; c++) {
                boolean on = c < 8 && row.charAt(c) == '1';
                if (on && start < 0) start = c;
                if (!on && start >= 0) {
                    g.rect(x + start * px, y + r * px, (c - start) * px, px, color);
                    start = -1;
                }
            }
        }
    }

    // ------------------------------------------------------------------ bars

    /** iOS style large title page header. Returns the y where content starts. */
    static float largeTitle(PhoneScreen s, PhoneGfx g, String title, float scroll) {
        float y = 20 - Math.min(0, -scroll) * 0;
        g.text(title, 10, 22 - Math.max(0, scroll) * 0.4f, s.fg(), 1.45f);
        return 22 + g.th(1.45f) + 8;
    }

    /** Compact navigation bar with a back button. */
    static void navBar(PhoneScreen s, PhoneGfx g, String title, String backLabel, Runnable back) {
        g.rect(0, 0, PhoneGfx.W, 36, s.dark() ? 0xF0141519 : 0xF2F7F7FA);
        g.rect(0, 36, PhoneGfx.W, 0.6f, s.sep());
        if (back != null) {
            boolean h = s.hit(0, 14, 62, 22, back);
            int c = h ? PhoneGfx.mix(s.accent(), 0xFFFFFFFF, 0.25f) : s.accent();
            glyph(g, "back", 6, 21, 7, c);
            if (backLabel != null) g.text(g.fit(backLabel, 46, 0.8f), 15, 21.5f, c, 0.8f);
        }
        // the title stays centred and never runs into the back button
        float left = back == null ? 8 : 15 + (backLabel == null ? 0 : Math.min(46, g.tw(backLabel, 0.8f))) + 6;
        g.textC(g.fit(title, PhoneGfx.W - 2 * left, 0.85f), PhoneGfx.W / 2, 21.5f, s.fg(), 0.85f);
    }

    static boolean iconButton(PhoneScreen s, PhoneGfx g, String glyph, float x, float y, float size, int color, Runnable action) {
        boolean h = s.hit(x - 3, y - 3, size + 6, size + 6, action);
        glyph(g, glyph, x, y, size, h ? PhoneGfx.mix(color, 0xFFFFFFFF, 0.3f) : color);
        return h;
    }

    static boolean button(PhoneScreen s, PhoneGfx g, float x, float y, float w, float h, String label, int color, int textColor, Runnable action) {
        boolean hov = s.hit(x, y, w, h, action);
        int c = hov ? PhoneGfx.mix(color, s.mouseDown ? 0xFF000000 : 0xFFFFFFFF, 0.15f) : color;
        g.round(x, y, w, h, Math.min(h / 2, 8), c);
        // the label shrinks to fit narrow buttons (large text size, long words)
        float sz = 0.8f;
        while (sz > 0.45f && g.tw(label, sz) > w - 8) sz -= 0.05f;
        g.textC(g.fit(label, w - 6, sz), x + w / 2, y + (h - g.th(sz)) / 2 + 0.5f, textColor, sz);
        return hov;
    }

    static void toggle(PhoneScreen s, PhoneGfx g, float x, float y, boolean on, Runnable flip) {
        s.hit(x - 4, y - 3, 34, 20, flip);
        float t = on ? 1f : 0f;
        g.round(x, y, 26, 14, 7, on ? 0xFF34C759 : (s.dark() ? 0xFF3A3B43 : 0xFFE2E2E8));
        g.circle(x + 7 + t * 12, y + 7, 6, 0xFFFFFFFF);
    }

    static void segmented(PhoneScreen s, PhoneGfx g, float x, float y, float w, String[] opts, int sel, IntConsumer pick) {
        float h = 16;
        g.round(x, y, w, h, 5, s.dark() ? 0xFF2A2B33 : 0xFFE6E6EB);
        float cw = w / opts.length;
        for (int i = 0; i < opts.length; i++) {
            int idx = i;
            boolean hov = s.hit(x + i * cw, y, cw, h, () -> pick.accept(idx));
            if (i == sel) g.round(x + i * cw + 1.5f, y + 1.5f, cw - 3, h - 3, 4, s.dark() ? 0xFF5A5C66 : 0xFFFFFFFF);
            g.textC(opts[i], x + i * cw + cw / 2, y + (h - g.th(0.68f)) / 2 + 0.5f, i == sel || hov ? s.fg() : s.sub(), 0.68f);
        }
    }

    static void slider(PhoneScreen s, PhoneGfx g, float x, float y, float w, float value, Consumer<Float> set) {
        g.round(x, y + 5, w, 4, 2, s.dark() ? 0xFF3A3B43 : 0xFFDADAE0);
        g.round(x, y + 5, w * value, 4, 2, s.accent());
        g.circle(x + w * value, y + 7, 6, 0xFFFFFFFF);
        if (s.mouseDown && s.my >= y - 4 && s.my <= y + 18 && s.mx >= x - 6 && s.mx <= x + w + 6) {
            set.accept(Math.max(0f, Math.min(1f, (s.mx - x) / w)));
        }
        s.hit(x - 6, y - 4, w + 12, 22, () -> {});
    }

    /** iOS style settings row: coloured icon tile, label, optional value and chevron. Height 24. */
    static boolean row(PhoneScreen s, PhoneGfx g, float y, int tile, String glyph, String label, String value, Runnable open) {
        boolean h = open != null && s.hit(8, y, PhoneGfx.W - 16, 24, open);
        if (h) g.rect(8, y, PhoneGfx.W - 16, 24, s.sep());
        g.round(14, y + 4, 16, 16, 4, tile);
        glyph(g, glyph, 18, y + 8, 8, 0xFFFFFFFF);
        float ty = y + 12 - g.th(0.68f) / 2;
        g.text(label, 37, ty, s.fg(), 0.68f);
        float right = PhoneGfx.W - 16;
        if (open != null) {
            glyph(g, "next", right - 5, y + 9, 6, s.sub());
            right -= 10;
        }
        if (value != null) g.textR(g.fit(value, 60, 0.62f), right, y + 12 - g.th(0.62f) / 2, s.sub(), 0.62f);
        return h;
    }

    /** Label on the left, any control on the right; returns the y of the control's centre line. */
    static float labelCentre(PhoneScreen s, PhoneGfx g, float y, float h, String label, float x) {
        g.text(label, x, y + h / 2 - g.th(0.68f) / 2, s.fg(), 0.68f);
        return y + h / 2;
    }

    /** Grouped list section background (inset, rounded). */
    static void group(PhoneScreen s, PhoneGfx g, float y, float h) {
        g.round(8, y, PhoneGfx.W - 16, h, 8, s.card());
    }

    static void sectionLabel(PhoneScreen s, PhoneGfx g, String text, float y) {
        g.text(text.toUpperCase(), 16, y, s.sub(), 0.6f);
    }

    static void rowSep(PhoneScreen s, PhoneGfx g, float x, float y) {
        g.rect(x, y, PhoneGfx.W - 8 - x, 0.6f, s.sep());
    }

    /** Red count badge. */
    static void badge(PhoneGfx g, int n, float cx, float cy) {
        if (n <= 0) return;
        String t = n > 99 ? "99+" : String.valueOf(n);
        float w = Math.max(11, g.tw(t, 0.6f) + 6);
        g.round(cx - w / 2, cy - 5.5f, w, 11, 5.5f, 0xFFFF3B30);
        g.textC(t, cx, cy - g.th(0.6f) / 2 + 0.3f, 0xFFFFFFFF, 0.6f);
    }

    static String ago(long at) {
        long d = (System.currentTimeMillis() - at) / 1000L;
        if (d < 60) return "now";
        if (d < 3600) return d / 60 + "m";
        if (d < 86400) {
            java.time.LocalTime t = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalTime();
            return String.format("%02d:%02d", t.getHour(), t.getMinute());
        }
        if (d < 86400 * 7) return java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH);
        java.time.LocalDate dt = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate();
        return dt.getDayOfMonth() + "." + dt.getMonthValue() + ".";
    }

    // ------------------------------------------------------------------ scrolling with momentum and rubber band

    static final class Scroller {
        float off, vel, content, view;
        /** Top of the scrolling area in screen points (negative = the area ends at the bottom of the screen). */
        float top = -1;
        boolean grabbed;
        private boolean held;
        private long updatedAt;

        private float viewTop() {
            return this.top >= 0 ? this.top : PhoneGfx.H - this.view;
        }

        private boolean visible() {
            return this.content > this.view + 1 && System.nanoTime() - this.updatedAt < 80_000_000L;
        }

        private float[] thumb() {
            float t = viewTop(), track = this.view - 6;
            float h = Math.max(18, track * this.view / this.content);
            float k = max() <= 0 ? 0 : Math.max(0, Math.min(1, this.off / max()));
            return new float[]{t + 3 + (track - h) * k, h};
        }

        /** Grab the scrollbar when the press lands on it (a wide, easy target along the right edge). */
        boolean press(float x, float y) {
            if (!visible()) return false;
            float t = viewTop();
            if (x < PhoneGfx.W - 9 || y < t || y > t + this.view) return false;
            this.grabbed = true;
            this.vel = 0;
            float[] th = thumb();
            if (y < th[0] || y > th[0] + th[1]) {
                // jump so the thumb centres on the pointer
                float track = this.view - 6 - th[1];
                if (track > 0) this.off = Math.max(0, Math.min(max(), (y - t - 3 - th[1] / 2) / track * max()));
            }
            return true;
        }

        void barDrag(float dy) {
            float track = this.view - 6 - thumb()[1];
            if (track > 0) this.off = Math.max(0, Math.min(max(), this.off + dy / track * max()));
            this.vel = 0;
        }

        void paint(PhoneScreen s, PhoneGfx g) {
            if (!visible()) return;
            float[] th = thumb();
            boolean hot = this.grabbed || s.over(PhoneGfx.W - 9, viewTop(), 9, this.view);
            float w = hot ? 4.5f : 2.5f;
            if (hot) g.round(PhoneGfx.W - w - 2, viewTop() + 3, w, this.view - 6, w / 2, s.dark() ? 0x22FFFFFF : 0x14000000);
            g.round(PhoneGfx.W - w - 2, th[0], w, th[1], w / 2, s.dark() ? (hot ? 0xCCFFFFFF : 0x77FFFFFF) : (hot ? 0xAA000000 : 0x66000000));
        }

        void drag(float dy) {
            this.held = true;
            float over = this.off < 0 || this.off > max() ? 0.45f : 1f;
            this.off -= dy * over;
            this.vel = -dy / 0.016f * 0.6f;
        }

        void release() {
            this.held = false;
            this.grabbed = false;
        }

        void wheel(float v) {
            this.vel -= v * 380f;
        }

        float max() {
            return Math.max(0, this.content - this.view);
        }

        void update(float dt, float content, float view) {
            this.content = content;
            this.view = view;
            this.updatedAt = System.nanoTime();
            if (this.grabbed) return;
            if (!this.held) {
                this.off += this.vel * dt;
                this.vel *= (float) Math.pow(0.02, dt);
                if (Math.abs(this.vel) < 2f) this.vel = 0f;
                float m = max();
                if (this.off < 0) {
                    this.off += (0 - this.off) * Math.min(1f, dt * 14f);
                    if (this.vel < 0) this.vel *= 0.5f;
                } else if (this.off > m) {
                    this.off += (m - this.off) * Math.min(1f, dt * 14f);
                    if (this.vel > 0) this.vel *= 0.5f;
                }
            }
        }

        void toBottom() {
            this.off = Math.max(0, this.content - this.view);
            this.vel = 0;
        }
    }

    // ------------------------------------------------------------------ text field

    static final class Field {
        final StringBuilder text = new StringBuilder();
        String hint;
        int max = 500;
        boolean multiline;
        Consumer<String> submit;

        Field(String hint, Consumer<String> submit) {
            this.hint = hint;
            this.submit = submit;
        }

        String value() {
            return this.text.toString();
        }

        void set(String v) {
            this.text.setLength(0);
            this.text.append(v);
        }

        /** Draws the field; returns the height used. Click to focus. */
        float render(PhoneScreen s, PhoneGfx g, float x, float y, float w, float minH, float size) {
            boolean focused = s.focus == this;
            java.util.List<String> lines = this.multiline ? g.wrap(this.text.toString(), w - 12, size) : java.util.List.of(this.text.toString());
            float lh = g.th(size) + 2.5f;
            float h = Math.max(minH, lines.size() * lh + 9);
            s.hit(x, y, w, h, () -> s.focus = this);
            g.round(x, y, w, h, Math.min(9, minH / 2), s.dark() ? 0xFF22232A : 0xFFFFFFFF);
            if (focused) {
                g.round(x - 0.6f, y - 0.6f, w + 1.2f, 0.9f, 0, 0x00000000);
            }
            // a tall text box (notes, long messages) starts writing at the top, like a real phone
            boolean top = this.multiline && minH > lh * 2 + 9;
            if (this.text.length() == 0) {
                g.text(g.fit(this.hint, w - 12, size), x + 7, top ? y + 6 : y + (Math.min(h, minH) - g.th(size)) / 2 + 0.5f, s.sub(), size);
            }
            float ty = y + (top ? 6 : lines.size() == 1 ? (h - g.th(size)) / 2 + 0.5f : 5);
            String last = "";
            for (int i = 0; i < lines.size(); i++) {
                String l = lines.get(i);
                if (!this.multiline) {
                    // single line: show the end of the text
                    while (g.tw(l, size) > w - 14 && l.length() > 0) l = l.substring(1);
                }
                g.text(l, x + 7, ty + i * lh, s.fg(), size);
                last = l;
            }
            if (focused && (System.currentTimeMillis() / 530L) % 2 == 0) {
                float cx = x + 7 + g.tw(last, size) + 0.6f;
                float cy = ty + (lines.size() - 1) * lh;
                g.rect(cx, cy - 1, Math.max(0.8f, 1f / g.p * 2), g.th(size) + 2, s.accent());
            }
            return h;
        }

        void type(PhoneScreen s, String str) {
            for (char c : str.toCharArray()) {
                if (this.text.length() >= this.max) break;
                if (c >= 32 && c != 127) this.text.append(c);
            }
        }

        boolean key(PhoneScreen s, int code, int mods) {
            boolean ctrl = (mods & 2) != 0;
            if (code == 259) { // backspace
                if (this.text.length() > 0) {
                    if (ctrl) {
                        int i = this.text.toString().stripTrailing().lastIndexOf(' ');
                        this.text.setLength(Math.max(0, i + 1));
                    } else {
                        this.text.setLength(this.text.length() - 1);
                    }
                }
                return true;
            }
            if (code == 257 || code == 335) { // enter
                if (this.multiline && (mods & 1) == 0) {
                    if (this.text.length() < this.max) this.text.append('\n');
                    return true;
                }
                if (this.submit != null) this.submit.accept(this.text.toString());
                return true;
            }
            if (ctrl && code == 86) { // Ctrl+V
                try {
                    String clip = org.lwjgl.glfw.GLFW.glfwGetClipboardString(class_310.method_1551().method_22683().method_4490());
                    if (clip != null) type(s, this.multiline ? clip.replace("\r", "") : clip.replaceAll("[\\r\\n]+", " "));
                } catch (Throwable ignored) {
                }
                return true;
            }
            if (ctrl && code == 65) { // Ctrl+A clears (there is no selection)
                this.text.setLength(0);
                return true;
            }
            return code != 256;
        }
    }
}
