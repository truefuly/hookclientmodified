package hook.feature;

import hook.Hook;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_1792;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_239;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_3965;
import net.minecraft.class_437;
import net.minecraft.class_746;

/**
 * Schematics: the files of the schematics folder on the left, the chosen one on the right in 3D (drag to turn, wheel
 * to zoom) or as a material list, and below it everything to place, turn and move it in the world.
 */
public final class SchematicScreen extends class_437 {
    private static String selected = "";
    private static SbSchematic.Data data;
    private static String error = "";
    private static boolean materials;

    private final UiScrollbar bar = new UiScrollbar(), matBar = new UiScrollbar();
    private final Map<String, float[]> anims = new HashMap<>();
    private final List<float[]> hits = new ArrayList<>();
    private final List<Runnable> actions = new ArrayList<>();
    private final float[] view = new float[4];
    private List<String> files = SbSchematic.files();
    private SbGhost.Preview preview;
    private SbSchematic.Data previewOf;
    private long last, pasteAsked;
    private float dt = 0.016f, yaw = 0.7f, pitch = 0.5f, zoom = 1.0f;
    private double pitchY, turnX;
    private boolean turning, inView;

    public SchematicScreen() {
        super((class_2561) class_2561.method_43473());
        SbSchematic s = SbSchematic.current();
        if (s != null && data != s.source) {
            selected = s.file;
            data = s.source;
            error = "";
        }
    }

    static void open() {
        class_310.method_1551().method_1507(new SchematicScreen());
    }

    void testSelect(String file, boolean mats) {
        if (!file.equals(selected)) this.select(file);
        materials = mats;
    }

    boolean testReady() {
        return this.preview != null && this.preview.percent() == 100;
    }

    private void select(String file) {
        selected = file;
        data = null;
        error = "";
        SbSchematic.read(file, (d, err) -> {
            if (!file.equals(selected)) return;
            data = d;
            error = err == null ? "" : err;
        });
    }

    // ------------------------------------------------------------------ layout helpers

    private float scale() {
        return Math.max(1.0f, class_310.method_1551().method_22683().method_4495());
    }

    private float u() {
        return Math.max(0.75f, class_310.method_1551().method_22683().method_4507() / 1080.0f);
    }

    private float d(float v) {
        return v * this.u();
    }

    private float anim(String key, float target, float speed) {
        float[] a = this.anims.computeIfAbsent(key, k -> new float[]{target});
        a[0] += (target - a[0]) * (1.0f - (float) Math.exp(-speed * this.dt));
        return a[0];
    }

    private static boolean inside(double x, double y, float rx, float ry, float rw, float rh) {
        return x >= rx && x < rx + rw && y >= ry && y < ry + rh;
    }

    private void hit(float x, float y, float w, float h, Runnable action) {
        this.hits.add(new float[]{x, y, w, h});
        this.actions.add(action);
    }

    private static String shortName(String file) {
        String n = file.substring(file.lastIndexOf('/') + 1);
        return n.substring(0, Math.max(1, n.lastIndexOf('.')));
    }

    // ------------------------------------------------------------------ rendering

    @Override
    public void method_25394(class_332 ctx, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        this.dt = this.last == 0L ? 0.016f : Math.min(0.1f, (now - this.last) / 1.0E9f);
        this.last = now;
        this.hits.clear();
        this.actions.clear();
        float s = this.scale();
        double mx = mouseX * s, my = mouseY * s;
        class_310 mc = class_310.method_1551();
        int sw = mc.method_22683().method_4489(), sh = mc.method_22683().method_4506();
        ctx.method_51448().pushMatrix();
        ctx.method_51448().scale(1.0f / s, 1.0f / s);
        try {
            MinecraftUiRenderer ui = new MinecraftUiRenderer(ctx, s);
            SbSchematic placed = SbSchematic.current();
            ui.rect(0, 0, sw, sh, UiRenderer.argb(0.45f, 0, 0, 0));
            float pw = Math.min(sw - this.d(60), this.d(1180)), ph = Math.min(sh - this.d(40), this.d(800));
            float px = (sw - pw) / 2.0f, py = (sh - ph) / 2.0f, pad = this.d(26);
            ui.shadow(px, py, pw, ph, this.d(22), this.d(30), UiRenderer.argb(0.45f, 0, 0, 0));
            ui.round(px, py, pw, ph, this.d(22), UiEasing.mix(UiPalette.glass(0.97f), UiRenderer.argb(0.97f, 14, 15, 19), 0.5f));
            ui.outline(px, py, pw, ph, this.d(22), Math.max(1.0f, this.u()), UiRenderer.white(0.08f));
            ui.text("Schematics", px + pad, py + this.d(22), this.d(20), 1, UiRenderer.white(0.96f));
            ui.text("Put .litematic, .schem or .nbt files into the schematics folder, pick one and place it in the world", px + pad, py + this.d(48), this.d(11), 0, UiRenderer.white(0.5f));

            float lx = px + pad, ly = py + this.d(80), lw = this.d(320), by = py + ph - pad - this.d(36), lh = by - this.d(16) - ly;
            this.fileList(ui, mx, my, lx, ly, lw, lh, placed);
            this.button(ui, mx, my, lx, by, this.d(155), "Open Folder", false, true, () -> net.minecraft.class_156.method_668().method_60932(SbSchematic.folder()));
            this.button(ui, mx, my, lx + this.d(165), by, this.d(155), "Refresh", false, true, () -> this.files = SbSchematic.files());

            // ---- right side: 3D or materials
            float vx = lx + lw + this.d(22), vw = px + pw - pad - vx, vy = ly, controls = this.d(132), vh = by - this.d(16) - controls - vy;
            ui.round(vx, vy, vw, vh, this.d(16), UiRenderer.argb(0.6f, 6, 7, 10));
            SbSchematic.Data d = data;
            this.view[0] = vx;
            this.view[1] = vy;
            this.view[2] = vw;
            this.view[3] = vh;
            this.inView = inside(mx, my, vx, vy, vw, vh);
            if (d == null) {
                String msg = !error.isEmpty() ? "Can't open it: " + error : !SbSchematic.loading().isEmpty() ? "Opening " + shortName(SbSchematic.loading()) + "…" : this.files.isEmpty() ? "No schematics in the folder yet" : "Pick a schematic on the left";
                ui.textCentered(msg, vx + vw / 2.0f, vy + vh / 2.0f, this.d(14), 1, error.isEmpty() ? UiRenderer.white(0.4f) : UiRenderer.argb(1.0f, 255, 120, 120));
            } else {
                if (materials) this.materialList(ui, mx, my, vx, vy + this.d(56), vw, vh - this.d(56), d, placed);
                else this.picture(ui, vx, vy, vw, vh, d);
                ui.text(ui.ellipsize(d.name, vw - this.d(260), this.d(17), 1), vx + this.d(18), vy + this.d(13), this.d(17), 1, UiRenderer.white(0.95f));
                ui.text(d.sx + " x " + d.sy + " x " + d.sz + "  ·  " + String.format(Locale.ROOT, "%,d", d.blocks) + " blocks" + (d.unknown > 0 ? "  ·  " + d.unknown + " kinds of blocks this version doesn't know are left out" : ""),
                    vx + this.d(18), vy + this.d(36), this.d(11), 0, UiRenderer.white(0.5f));
            }
            float tw = this.d(100);
            this.tab(ui, mx, my, vx + vw - tw * 2 - this.d(14), vy + this.d(12), tw, "3D View", !materials, () -> materials = false);
            this.tab(ui, mx, my, vx + vw - tw - this.d(10), vy + this.d(12), tw, "Materials", materials, () -> materials = true);

            this.controls(ui, mx, my, vx, vy + vh + this.d(16), vw, placed, d);
            SchematicBuilderModule m = SchematicBuilderModule.instance;
            float bw = this.d(150), bx = px + pw - pad - bw;
            if (m != null && placed != null)
                this.button(ui, mx, my, bx, by, bw, m.isEnabled() ? "Stop Building" : "Start Building", true, true, () -> {
                    m.toggle(!m.isEnabled());
                    if (m.isEnabled()) class_310.method_1551().method_1507(null);
                });
            this.button(ui, mx, my, bx - this.d(120), by, this.d(110), "Close", false, true, this::close);
            if (placed != null) {
                String t = SbGhost.missing() == 0 && SbGhost.wrong() == 0 ? "Placed: " + placed.data.name : "Still missing here: " + String.format(Locale.ROOT, "%,d", SbGhost.missing()) + (SbGhost.wrong() > 0 ? "  ·  wrong: " + SbGhost.wrong() : "");
                ui.text(ui.ellipsize(t, bx - this.d(140) - vx, this.d(12), 1), vx, by + this.d(12), this.d(12), 1, UiRenderer.white(0.6f));
            }
        } finally {
            ctx.method_51448().popMatrix();
        }
    }

    private void fileList(UiRenderer ui, double mx, double my, float x, float y, float w, float h, SbSchematic placed) {
        float row = this.d(52), step = this.d(58), cw = w - this.d(12);
        this.bar.update(h, this.files.size() * step, this.dt);
        ui.pushClip(x - this.d(2), y, w + this.d(4), h);
        float ry = y - this.bar.pos;
        boolean in = inside(mx, my, x, y, w, h);
        for (String f : this.files) {
            if (ry + row > y && ry < y + h) {
                float hv = this.anim("f:" + f, in && inside(mx, my, x, ry, cw, row) ? 1 : 0, 16), sel = this.anim("s:" + f, f.equals(selected) ? 1 : 0, 14);
                ui.round(x, ry, cw, row, this.d(12), UiEasing.mix(UiRenderer.white(0.035f + 0.04f * hv), UiPalette.accent(0.22f), sel));
                if (sel > 0.01f) ui.outline(x, ry, cw, row, this.d(12), Math.max(1.0f, this.u() * 1.5f), UiPalette.accent(0.85f * sel));
                boolean here = placed != null && placed.file.equals(f);
                ui.text(ui.ellipsize(shortName(f), cw - this.d(here ? 96 : 28), this.d(14), 1), x + this.d(14), ry + this.d(9), this.d(14), 1, UiRenderer.white(0.95f));
                int slash = f.lastIndexOf('/');
                ui.text(ui.ellipsize((slash < 0 ? "" : f.substring(0, slash) + "  ·  ") + f.substring(f.lastIndexOf('.') + 1), cw - this.d(28), this.d(11), 0), x + this.d(14), ry + this.d(29), this.d(11), 0, UiRenderer.white(0.45f));
                if (here) {
                    float bw = this.d(56), bh = this.d(20);
                    ui.round(x + cw - bw - this.d(12), ry + (row - bh) / 2.0f, bw, bh, bh / 2.0f, UiRenderer.argb(0.9f, 70, 200, 120));
                    ui.textCentered("Placed", x + cw - bw / 2.0f - this.d(12), ry + (row - bh) / 2.0f + this.d(4), this.d(10.5f), 1, UiRenderer.argb(0.95f, 14, 15, 19));
                }
                float top = Math.max(ry, y), bottom = Math.min(ry + row, y + h);
                this.hit(x, top, cw, bottom - top, () -> this.select(f));
            }
            ry += step;
        }
        ui.popClip();
        this.bar.draw(ui, x + w - this.d(1), y, h, this.u(), mx, my, this.dt);
    }

    private void picture(MinecraftUiRenderer ui, float x, float y, float w, float h, SbSchematic.Data d) {
        if (this.previewOf != d) {
            if (this.preview != null) this.preview.close();
            this.preview = new SbGhost.Preview(d);
            this.previewOf = d;
            this.zoom = 1.0f;
        }
        int iw = Math.round(w), ih = Math.round(h);
        try {
            class_2960 tex = this.preview.render(iw, ih, this.yaw, this.pitch, this.zoom);
            ui.targetPicture(tex, Math.round(x), Math.round(y), iw, ih);
        } catch (Throwable t) {
            if (System.getProperty("hook.carttest") != null) t.printStackTrace();
            ui.textCentered("The 3D view doesn't work here", x + w / 2.0f, y + h / 2.0f, this.d(14), 1, UiRenderer.white(0.4f));
        }
        int p = this.preview.percent();
        String hint = p < 100 ? "Drawing " + p + "%" : "Drag to turn  ·  wheel to zoom";
        ui.text(hint, x + w - this.d(16) - ui.textWidth(hint, this.d(10.5f), 0), y + h - this.d(24), this.d(10.5f), 0, UiRenderer.white(0.35f));
    }

    private void materialList(UiRenderer ui, double mx, double my, float x, float y, float w, float h, SbSchematic.Data d, SbSchematic placed) {
        Map<class_1792, Integer> need = d.materials(), done = placed != null && placed.source == d ? SbGhost.placedItems() : Map.of();
        SchematicBuilderModule m = SchematicBuilderModule.instance;
        float[] cols = {w - this.d(360), w - this.d(280), w - this.d(200), w - this.d(120), w - this.d(32)};
        String[] heads = {"Needed", "Placed", "Carried", "Stored", "Missing"};
        for (int i = 0; i < 5; i++) ui.textRight(heads[i], x + cols[i], y + this.d(4), this.d(11), 1, UiRenderer.white(0.45f));
        float ly = y + this.d(26), lh = h - this.d(34), row = this.d(34);
        this.matBar.update(lh, need.size() * row, this.dt);
        ui.pushClip(x, ly, w, lh);
        float ry = ly - this.matBar.pos;
        for (Map.Entry<class_1792, Integer> e : need.entrySet()) {
            if (ry + row > ly && ry < ly + lh) {
                class_1792 it = e.getKey();
                int carried = m == null ? 0 : m.carried(it), stored = m == null ? 0 : m.stored(it), put = Math.min(done.getOrDefault(it, 0), e.getValue());
                int miss = Math.max(0, e.getValue() - put - carried - stored);
                ui.item(it, x + this.d(18), ry + this.d(5), this.d(24));
                ui.text(ui.ellipsize(it.method_63680().getString(), cols[0] - this.d(130), this.d(13), 1), x + this.d(54), ry + this.d(10), this.d(13), 1, UiRenderer.white(0.9f));
                int[] v = {e.getValue(), put, carried, stored, miss};
                for (int i = 0; i < 5; i++)
                    ui.textRight(String.format(Locale.ROOT, "%,d", v[i]), x + cols[i], ry + this.d(10), this.d(13), i == 4 ? 1 : 0,
                        i == 4 ? miss > 0 ? UiRenderer.argb(1.0f, 255, 130, 120) : UiRenderer.argb(1.0f, 110, 220, 150) : UiRenderer.white(v[i] == 0 ? 0.3f : 0.8f));
            }
            ry += row;
        }
        ui.popClip();
        this.matBar.draw(ui, x + w - this.d(12), ly, lh, this.u(), mx, my, this.dt);
    }

    private void controls(UiRenderer ui, double mx, double my, float x, float y, float w, SbSchematic s, SbSchematic.Data d) {
        class_746 pl = class_310.method_1551().field_1724;
        boolean world = pl != null;
        float gap = this.d(8), h = this.d(36), c4 = (w - gap * 3) / 4.0f;
        boolean same = s != null && s.source == d;
        this.button(ui, mx, my, x, y, c4, same ? "Move To Me" : "Place Here", !same, world && d != null, () -> this.put(d, null));
        this.button(ui, mx, my, x + (c4 + gap), y, c4, "Where I Look", false, world && d != null, () -> {
            class_239 hit = pl.method_5745(100.0, 1.0f, false);
            if (hit instanceof class_3965 b && hit.method_17783() == class_239.class_240.field_1332) this.put(d, b.method_17777().method_10093(b.method_17780()));
        });
        boolean sure = System.currentTimeMillis() < this.pasteAsked + 3000L;
        boolean can = s != null && SbPaste.possible();
        this.button(ui, mx, my, x + (c4 + gap) * 2, y, c4, SbPaste.running() ? "Pasting…" : sure ? "Click Again To Paste" : "Paste (Creative)", false, can && !SbPaste.running(), () -> {
            if (System.currentTimeMillis() < this.pasteAsked + 3000L) {
                this.pasteAsked = 0;
                SbPaste.start();
            } else this.pasteAsked = System.currentTimeMillis();
        });
        this.button(ui, mx, my, x + (c4 + gap) * 3, y, c4, "Remove", false, s != null, SbSchematic::remove);

        float y2 = y + h + gap, c5 = (w - gap * 2) / 3.0f;
        boolean on = s != null;
        this.stepper(ui, mx, my, x, y2, c5, "X", on ? "" + s.x : "-", on, n -> this.move(n, 0, 0));
        this.stepper(ui, mx, my, x + c5 + gap, y2, c5, "Y", on ? "" + s.y : "-", on, n -> this.move(0, n, 0));
        this.stepper(ui, mx, my, x + (c5 + gap) * 2, y2, c5, "Z", on ? "" + s.z : "-", on, n -> this.move(0, 0, n));
        float y3 = y2 + h + gap;
        this.stepper(ui, mx, my, x, y3, c5, "Turn", on ? s.rot * 90 + "°" : "-", on, n -> SbSchematic.place(SbSchematic.current().turned(s.rot + (n > 0 ? 1 : 3), s.mirror)));
        this.stepper(ui, mx, my, x + c5 + gap, y3, c5, "Mirror", on ? SbSchematic.MIRROR_NAMES[s.mirror] : "-", on, n -> SbSchematic.place(SbSchematic.current().turned(s.rot, Math.floorMod(s.mirror + (n > 0 ? 1 : -1), 3))));
        this.stepper(ui, mx, my, x + (c5 + gap) * 2, y3, c5, "Layers", on ? s.layers == 0 ? "All" : s.layers + " / " + s.data.sy : "-", on, n -> {
            int v = s.layers == 0 ? n > 0 ? n : s.data.sy + n : s.layers + n;
            SbSchematic.place(s.withLayers(v <= 0 || v >= s.data.sy ? 0 : v));
        });
    }

    private void move(int dx, int dy, int dz) {
        SbSchematic s = SbSchematic.current();
        if (s != null) SbSchematic.place(s.moved(s.x + dx, s.y + dy, s.z + dz));
    }

    /** In front of you, or with its middle at {@code at}. */
    private void put(SbSchematic.Data d, class_2338 at) {
        class_746 pl = class_310.method_1551().field_1724;
        if (pl == null || d == null) return;
        SbSchematic old = SbSchematic.current();
        boolean same = old != null && old.source == d;
        SbSchematic s = SbSchematic.at(d, selected, 0, 0, 0, same ? old.rot : 0, same ? old.mirror : 0, same ? old.layers : 0);
        class_2338 p = at;
        if (p == null) {
            class_2350 f = pl.method_5735();
            class_2338 feet = class_2338.method_49637(pl.method_23317(), pl.method_23318() + 0.01, pl.method_23321());
            p = feet.method_10069(f.method_10148() * (s.data.sx / 2 + 2), 0, f.method_10165() * (s.data.sz / 2 + 2));
        }
        SbSchematic.place(s.moved(p.method_10263() - s.data.sx / 2, p.method_10264(), p.method_10260() - s.data.sz / 2));
        UiAudio.play(UiAudio.Cue.CONFIRM);
    }

    private interface Step {
        void by(int n);
    }

    /** "X  -  12  +": one block per click, ten with Shift. */
    private void stepper(UiRenderer ui, double mx, double my, float x, float y, float w, String name, String value, boolean on, Step step) {
        float h = this.d(36), b = this.d(36);
        ui.round(x, y, w, h, this.d(11), UiRenderer.white(on ? 0.04f : 0.02f));
        ui.text(name, x + this.d(12), y + this.d(11), this.d(12), 1, UiRenderer.white(on ? 0.5f : 0.25f));
        float bx = x + w - b * 2 - this.d(96);
        for (int i = 0; i < 2; i++) {
            float ax = i == 0 ? bx : x + w - b;
            float hv = this.anim("st" + name + i, on && inside(mx, my, ax, y, b, h) ? 1 : 0, 16);
            ui.round(ax + this.d(3), y + this.d(3), b - this.d(6), h - this.d(6), this.d(9), UiRenderer.white((on ? 0.06f : 0.03f) + 0.08f * hv));
            ui.textCentered(i == 0 ? "-" : "+", ax + b / 2.0f, y + this.d(9), this.d(15), 1, UiRenderer.white(on ? 0.9f : 0.3f));
            int dir = i == 0 ? -1 : 1;
            if (on) this.hit(ax, y, b, h, () -> {
                step.by(dir * (net.minecraft.class_3675.method_15987(class_310.method_1551().method_22683(), 340) ? 10 : 1));
                UiAudio.play(UiAudio.Cue.TAB);
            });
        }
        ui.textCentered(value, (bx + b + x + w - b) / 2.0f, y + this.d(11), this.d(13), 1, UiRenderer.white(on ? 0.95f : 0.3f));
    }

    private void tab(UiRenderer ui, double mx, double my, float x, float y, float w, String text, boolean on, Runnable action) {
        float h = this.d(30), a = this.anim("tab" + text, on ? 1 : 0, 14), hv = this.anim("tabh" + text, inside(mx, my, x, y, w, h) ? 1 : 0, 14);
        ui.round(x, y, w - this.d(4), h, this.d(10), UiEasing.mix(UiRenderer.argb(0.85f, 34 + (int) (16 * hv), 36 + (int) (16 * hv), 44 + (int) (16 * hv)), UiPalette.accent(0.9f), a));
        ui.textCentered(text, x + (w - this.d(4)) / 2.0f, y + this.d(8), this.d(12), 1, on ? UiRenderer.argb(0.95f, 14, 15, 19) : UiRenderer.white(0.85f));
        this.hit(x, y, w, h, () -> { action.run(); UiAudio.play(UiAudio.Cue.TAB); });
    }

    private void button(UiRenderer ui, double mx, double my, float x, float y, float w, String text, boolean primary, boolean enabled, Runnable action) {
        float h = this.d(36), a = this.anim("b:" + text, enabled && inside(mx, my, x, y, w, h) ? 1 : 0, 14);
        boolean strong = primary && enabled;
        ui.round(x, y, w, h, this.d(12), strong ? UiEasing.mix(UiPalette.accent(0.85f), UiPalette.accent(1.0f), a) : UiRenderer.white((enabled ? 0.06f : 0.03f) + 0.05f * a));
        ui.textCentered(text, x + w / 2.0f, y + (h - this.d(13)) / 2.0f - this.d(1), this.d(13), 1, strong ? UiRenderer.argb(0.95f, 14, 15, 19) : UiRenderer.white(enabled ? 0.9f : 0.35f));
        if (enabled) this.hit(x, y, w, h, () -> { action.run(); UiAudio.play(UiAudio.Cue.TAB); });
    }

    // ------------------------------------------------------------------ input

    private void close() {
        Hook.INSTANCE.getSettingsManager().saveNow();
        class_310.method_1551().method_1507((class_437) Hook.INSTANCE.GUI);
    }

    @Override
    public void method_25432() {
        if (this.preview != null) this.preview.close();
        this.preview = null;
        this.previewOf = null;
        super.method_25432();
    }

    @Override
    public boolean method_25402(class_11909 click, boolean doubled) {
        if (click.method_74245() != 0) return false;
        float s = this.scale();
        double mx = click.comp_4798() * s, my = click.comp_4799() * s;
        if (this.bar.press(mx, my) || materials && this.matBar.press(mx, my)) return true;
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            float[] r = this.hits.get(i);
            if (inside(mx, my, r[0], r[1], r[2], r[3])) {
                this.actions.get(i).run();
                return true;
            }
        }
        if (!materials && inside(mx, my, this.view[0], this.view[1], this.view[2], this.view[3])) {
            this.turning = true;
            this.turnX = mx;
            this.pitchY = my;
            return true;
        }
        return false;
    }

    @Override
    public boolean method_25403(class_11909 click, double dx, double dy) {
        float s = this.scale();
        double x = click.comp_4798() * s, y = click.comp_4799() * s;
        if (this.bar.dragging()) this.bar.drag(y);
        else if (this.matBar.dragging()) this.matBar.drag(y);
        else if (this.turning) {
            this.yaw += (float) (x - this.turnX) / this.d(140);
            this.pitch = UiEasing.clamp(this.pitch + (float) (y - this.pitchY) / this.d(180), -1.5f, 1.5f);
            this.turnX = x;
            this.pitchY = y;
        } else return false;
        return true;
    }

    @Override
    public boolean method_25406(class_11909 click) {
        this.bar.release();
        this.matBar.release();
        this.turning = false;
        return true;
    }

    @Override
    public boolean method_25401(double x, double y, double h, double v) {
        if (!this.inView) this.bar.wheel((float) -v * this.d(70));
        else if (materials) this.matBar.wheel((float) -v * this.d(70));
        else this.zoom = UiEasing.clamp(this.zoom * (float) Math.pow(1.15, v), 0.4f, 6.0f);
        return true;
    }

    @Override
    public boolean method_25404(class_11908 key) {
        if (key.comp_4795() != 256) return false;
        this.close();
        return true;
    }

    @Override
    public void method_25420(class_332 ctx, int mouseX, int mouseY, float delta) {
    }

    @Override
    public boolean method_25422() {
        return false;
    }

    @Override
    public boolean method_25421() {
        return false;
    }
}
