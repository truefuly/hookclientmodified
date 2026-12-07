package hook.feature;

import hook.Hook;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ModeSetting;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_437;
import net.minecraft.class_746;

/**
 * Live nametag editor: your own player with its tag in the middle, click any part of the tag to turn it on or off.
 * The side panel switches between the client and the vanilla look, lists every part as a toggle, and has undo/reset.
 */
public final class NametagConfigScreen extends class_437 {
    private final NametagsModule module;
    private final Deque<double[]> history = new ArrayDeque<>();
    private final double[] start;
    private final Map<String, float[]> anims = new HashMap<>();
    private final List<float[]> hits = new ArrayList<>();
    private final List<Runnable> actions = new ArrayList<>();
    private long last;
    private float dt = 0.016f;

    public NametagConfigScreen(NametagsModule module) {
        super((class_2561) class_2561.method_43473());
        this.module = module;
        this.start = this.snapshot();
    }

    // ------------------------------------------------------------------ settings

    private BooleanSetting bool(String key) {
        return (BooleanSetting) this.module.setting(key);
    }

    @SuppressWarnings("unchecked")
    private ModeSetting<?> mode(String key) {
        return (ModeSetting<?>) this.module.setting(key);
    }

    private static final String[] BOOLS = {"estimate", "ping", "distance", "gameMode", "equipment", "durability"};

    private hook.module.setting.NumberSetting num(String key) {
        return (hook.module.setting.NumberSetting) this.module.setting(key);
    }

    private double[] snapshot() {
        double[] s = new double[4 + BOOLS.length];
        s[2 + BOOLS.length] = this.num("size").getValue();
        s[3 + BOOLS.length] = this.num("background").getValue();
        s[0] = this.mode("style").getModeIndex();
        s[1] = this.mode("health").getModeIndex();
        for (int i = 0; i < BOOLS.length; i++) s[2 + i] = this.bool(BOOLS[i]).getValue() ? 1 : 0;
        return s;
    }

    private void apply(double[] s) {
        this.mode("style").setModeIndex((int) s[0]);
        this.mode("health").setModeIndex((int) s[1]);
        this.num("size").getValue(s[2 + BOOLS.length]);
        this.num("background").getValue(s[3 + BOOLS.length]);
        for (int i = 0; i < BOOLS.length; i++) this.bool(BOOLS[i]).setValue(s[2 + i] != 0);
    }

    /** Every change goes through here so it can be undone. */
    private void change(Runnable r) {
        this.history.push(this.snapshot());
        if (this.history.size() > 64) this.history.removeLast();
        r.run();
        UiAudio.play(UiAudio.Cue.TAB);
    }

    private void undo() {
        if (!this.history.isEmpty()) this.apply(this.history.pop());
    }

    // health mode: Off, Number, Bar, Both; the number and the bar toggle independently
    private void toggleNumber() {
        int m = this.mode("health").getModeIndex();
        this.mode("health").setModeIndex(new int[]{1, 0, 3, 2}[m]);
    }

    private void toggleBar() {
        int m = this.mode("health").getModeIndex();
        this.mode("health").setModeIndex(new int[]{2, 3, 0, 1}[m]);
    }

    private boolean numberOn() {
        int m = this.mode("health").getModeIndex();
        return m == 1 || m == 3;
    }

    private boolean barOn() {
        int m = this.mode("health").getModeIndex();
        return m == 2 || m == 3;
    }

    private void click(String id) {
        switch (id) {
            case "health" -> this.change(this::toggleNumber);
            case "bar" -> this.change(this::toggleBar);
            case "estimate" -> this.change(() -> this.bool("estimate").toggle());
            case "ping" -> this.change(() -> this.bool("ping").toggle());
            case "distance" -> this.change(() -> this.bool("distance").toggle());
            case "gamemode" -> this.change(() -> this.bool("gameMode").toggle());
            case "equipment" -> this.change(() -> this.bool("equipment").toggle());
            case "durability" -> this.change(() -> this.bool("durability").toggle());
            default -> {
            }
        }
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
            ui.rect(0, 0, sw, sh, UiRenderer.argb(0.45f, 0, 0, 0));
            float pw = Math.min(sw - this.d(80), this.d(1060)), ph = Math.min(sh - this.d(40), this.d(740));
            float px = (sw - pw) / 2.0f, py = (sh - ph) / 2.0f;
            ui.shadow(px, py, pw, ph, this.d(22), this.d(30), UiRenderer.argb(0.45f, 0, 0, 0));
            ui.round(px, py, pw, ph, this.d(22), UiEasing.mix(UiPalette.glass(0.97f), UiRenderer.argb(0.97f, 14, 15, 19), 0.5f));
            ui.outline(px, py, pw, ph, this.d(22), Math.max(1.0f, this.u()), UiRenderer.white(0.08f));
            ui.text("Tag Studio", px + this.d(26), py + this.d(22), this.d(20), 1, UiRenderer.white(0.96f));
            ui.text("Click any part of the tag to turn it on or off  ·  faded parts are off", px + this.d(26), py + this.d(48), this.d(11), 0, UiRenderer.white(0.5f));

            // preview
            float side = this.d(300);
            float vx = px + this.d(26), vy = py + this.d(80), vw = pw - side - this.d(70), vh = ph - this.d(106);
            ui.round(vx, vy, vw, vh, this.d(16), UiRenderer.argb(0.6f, 6, 7, 10));
            ui.outline(vx, vy, vw, vh, this.d(16), Math.max(1.0f, this.u()), UiRenderer.white(0.05f));
            class_746 player = mc.field_1724;
            if (player == null) {
                ui.textCentered("Join a world to see the preview", vx + vw / 2.0f, vy + vh / 2.0f, this.d(14), 1, UiRenderer.white(0.4f));
            } else {
                // the player model, then the tag above its head
                float modelH = vh * 0.5f;
                float feetY = vy + vh - this.d(40);
                int x1 = Math.round((vx + vw / 2.0f - modelH * 0.4f) / s), x2 = Math.round((vx + vw / 2.0f + modelH * 0.4f) / s);
                int y1 = Math.round((feetY - modelH) / s), y2 = Math.round(feetY / s);
                try {
                    net.minecraft.class_490.method_2486(ctx, x1, y1, x2, y2, Math.max(1, Math.round(modelH / s / 2.1f)), 0.0625f, (float) mouseX, (float) mouseY, player);
                } catch (Throwable ignored) {
                }
                this.module.preview = true;
                this.module.previewScale = this.d(4.4f) / s;
                this.module.regions.clear();
                try {
                    this.module.drawTag(ctx, ui, s, new NametagsModule.Tag(player, 6.0, vx + vw / 2.0f, feetY - modelH - this.d(18), 1.0f));
                } finally {
                    this.module.preview = false;
                }
                String hovered = null;
                for (Object[] r : this.module.regions) {
                    String id = (String) r[0];
                    if (id.equals("name") || id.equals("background")) continue;
                    float[] b = (float[]) r[1];
                    if (inside(mx, my, b[0], b[1], b[2], b[3])) hovered = id;
                    this.hit(b[0], b[1], b[2], b[3], () -> this.click(id));
                }
                if (hovered != null) {
                    for (Object[] r : this.module.regions) {
                        if (!hovered.equals(r[0])) continue;
                        float[] b = (float[]) r[1];
                        ui.outline(b[0] - this.d(3), b[1] - this.d(3), b[2] + this.d(6), b[3] + this.d(6), this.d(5), Math.max(1.0f, this.u() * 1.5f), UiPalette.accent(0.9f));
                    }
                    String tip = label(hovered);
                    float tw = ui.textWidth(tip, this.d(12), 1) + this.d(20);
                    float ttx = (float) Math.min(mx + this.d(14), sw - tw - this.d(6)), tty = (float) my + this.d(16);
                    ui.round(ttx, tty, tw, this.d(26), this.d(9), UiRenderer.argb(0.95f, 20, 21, 26));
                    ui.text(tip, ttx + this.d(10), tty + this.d(6), this.d(12), 1, UiRenderer.white(0.95f));
                }
            }

            // side panel
            float sx = px + pw - side - this.d(26), sy = vy;
            ui.text("Style", sx, sy, this.d(12), 1, UiRenderer.white(0.55f));
            sy += this.d(22);
            float segW = side / 2.0f;
            for (int i = 0; i < 2; i++) {
                int idx = i;
                boolean on = this.mode("style").getModeIndex() == i;
                float a = this.anim("style" + i, on ? 1 : 0, 14);
                float bx = sx + i * segW;
                ui.round(bx + (i == 0 ? 0 : this.d(3)), sy, segW - this.d(3), this.d(34), this.d(11), UiEasing.mix(UiRenderer.white(0.05f), UiPalette.accent(0.85f), a));
                ui.textCentered(i == 0 ? "Client" : "Vanilla", bx + segW / 2.0f, sy + this.d(10), this.d(13), 1, on ? UiRenderer.argb(0.95f, 14, 15, 19) : UiRenderer.white(0.85f));
                this.hit(bx, sy, segW, this.d(34), () -> { if (this.mode("style").getModeIndex() != idx) this.change(() -> this.mode("style").setModeIndex(idx)); });
            }
            sy += this.d(52);
            ui.text("Show", sx, sy, this.d(12), 1, UiRenderer.white(0.55f));
            sy += this.d(22);
            sy = this.toggle(ui, mx, my, sx, sy, side, "Health Number", this.numberOn(), () -> this.change(this::toggleNumber));
            sy = this.toggle(ui, mx, my, sx, sy, side, "Health Bar", this.barOn(), () -> this.change(this::toggleBar));
            sy = this.toggle(ui, mx, my, sx, sy, side, "Estimated Health", this.bool("estimate").getValue(), () -> this.click("estimate"));
            sy = this.toggle(ui, mx, my, sx, sy, side, "Ping", this.bool("ping").getValue(), () -> this.click("ping"));
            sy = this.toggle(ui, mx, my, sx, sy, side, "Distance", this.bool("distance").getValue(), () -> this.click("distance"));
            sy = this.toggle(ui, mx, my, sx, sy, side, "Game Mode", this.bool("gameMode").getValue(), () -> this.click("gamemode"));
            sy = this.toggle(ui, mx, my, sx, sy, side, "Armor & Items", this.bool("equipment").getValue(), () -> this.click("equipment"));
            sy = this.toggle(ui, mx, my, sx, sy, side, "Durability", this.bool("durability").getValue(), () -> this.change(() -> this.bool("durability").toggle()));
            sy += this.d(8);
            sy = this.stepper(ui, mx, my, sx, sy, side, "Size", "size", 10.0);
            this.stepper(ui, mx, my, sx, sy, side, "Background", "background", 10.0);

            // footer
            float by = py + ph - this.d(26) - this.d(36), bh = this.d(36);
            float bw = (side - this.d(20)) / 3.0f;
            this.button(ui, mx, my, sx, by, bw, bh, "Undo", false, !this.history.isEmpty(), this::undo);
            this.button(ui, mx, my, sx + bw + this.d(10), by, bw, bh, "Reset", false, true, () -> this.change(() -> this.apply(this.start)));
            this.button(ui, mx, my, sx + 2 * (bw + this.d(10)), by, bw, bh, "Done", true, true, this::close);
        } finally {
            ctx.method_51448().popMatrix();
        }
    }

    private static String label(String id) {
        return switch (id) {
            case "health" -> "Health number";
            case "bar" -> "Health bar";
            case "estimate" -> "Estimated health (fake-health servers)";
            case "ping" -> "Ping";
            case "distance" -> "Distance";
            case "gamemode" -> "Game mode";
            case "equipment" -> "Armor & held items";
            case "durability" -> "Durability bars";
            default -> id;
        };
    }

    private float toggle(UiRenderer ui, double mx, double my, float x, float y, float w, String text, boolean on, Runnable action) {
        float h = this.d(36);
        boolean hot = inside(mx, my, x, y, w, h);
        float hv = this.anim("h:" + text, hot ? 1 : 0, 16), a = this.anim("t:" + text, on ? 1 : 0, 14);
        ui.round(x, y, w, h, this.d(11), UiRenderer.white(0.03f + 0.04f * hv));
        ui.text(text, x + this.d(14), y + this.d(11), this.d(13), 1, UiRenderer.white(0.6f + 0.35f * a));
        float tw = this.d(34), th = this.d(18), tx = x + w - tw - this.d(12), ty = y + (h - th) / 2.0f;
        ui.round(tx, ty, tw, th, th / 2.0f, UiEasing.mix(UiRenderer.white(0.12f), UiPalette.accent(0.9f), a));
        ui.circle(tx + th / 2.0f + (tw - th) * a, ty + th / 2.0f, th / 2.0f - this.d(3), UiRenderer.white(0.95f));
        this.hit(x, y, w, h, action);
        return y + h + this.d(6);
    }

    private float stepper(UiRenderer ui, double mx, double my, float x, float y, float w, String text, String key, double step) {
        hook.module.setting.NumberSetting n = this.num(key);
        float h = this.d(36);
        ui.round(x, y, w, h, this.d(11), UiRenderer.white(0.03f));
        ui.text(text, x + this.d(14), y + this.d(11), this.d(13), 1, UiRenderer.white(0.9f));
        float bw = this.d(26), bx = x + w - this.d(12) - bw * 2 - this.d(54);
        String val = Math.round(n.getValue()) + "%";
        for (int i = 0; i < 2; i++) {
            float fx = i == 0 ? bx : bx + bw + this.d(54);
            boolean hot = inside(mx, my, fx, y + this.d(5), bw, bw);
            ui.round(fx, y + this.d(5), bw, bw, this.d(8), UiRenderer.white(hot ? 0.14f : 0.07f));
            ui.textCentered(i == 0 ? "-" : "+", fx + bw / 2.0f, y + this.d(10), this.d(14), 1, UiRenderer.white(0.9f));
            double d = i == 0 ? -step : step;
            this.hit(fx, y + this.d(5), bw, bw, () -> this.change(() -> n.getValue(Math.max(n.getMin(), Math.min(n.getMax(), n.getValue() + d)))));
        }
        ui.textCentered(val, bx + bw + this.d(27), y + this.d(11), this.d(13), 1, UiRenderer.white(0.9f));
        return y + h + this.d(6);
    }

    private void button(UiRenderer ui, double mx, double my, float x, float y, float w, float h, String text, boolean primary, boolean enabled, Runnable action) {
        boolean hot = enabled && inside(mx, my, x, y, w, h);
        float a = this.anim("b:" + text, hot ? 1 : 0, 14);
        ui.round(x, y, w, h, this.d(12), primary ? UiEasing.mix(UiPalette.accent(0.85f), UiPalette.accent(1.0f), a) : UiRenderer.white((enabled ? 0.06f : 0.03f) + 0.05f * a));
        ui.textCentered(text, x + w / 2.0f, y + (h - this.d(13)) / 2.0f - this.d(1), this.d(13), 1, primary ? UiRenderer.argb(0.95f, 14, 15, 19) : UiRenderer.white(enabled ? 0.9f : 0.35f));
        if (enabled) this.hit(x, y, w, h, action);
    }

    // ------------------------------------------------------------------ input

    private void close() {
        Hook.INSTANCE.getSettingsManager().saveNow();
        class_310.method_1551().method_1507((class_437) Hook.INSTANCE.GUI);
    }

    @Override
    public boolean method_25402(class_11909 click, boolean doubled) {
        if (click.method_74245() != 0) return false;
        float s = this.scale();
        double mx = click.comp_4798() * s, my = click.comp_4799() * s;
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            float[] r = this.hits.get(i);
            if (inside(mx, my, r[0], r[1], r[2], r[3])) {
                this.actions.get(i).run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean method_25404(class_11908 key) {
        int k = key.comp_4795();
        if (k == 256 || k == 257 || k == 335) {
            this.close();
            return true;
        }
        if (k == 90 && (key.comp_4797() & 2) != 0) { // ctrl+z
            this.undo();
            return true;
        }
        return false;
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
