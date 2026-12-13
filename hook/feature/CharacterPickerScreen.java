package hook.feature;

import hook.Hook;
import java.util.ArrayList;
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
 * Character picker: every 3D character as a card on the left, your own player wearing the hovered (or chosen) one
 * on the right, big and turnable by dragging. Detail and the two display toggles sit under the preview.
 */
public final class CharacterPickerScreen extends class_437 {
    private final Character3dModule module;
    private final UiScrollbar bar = new UiScrollbar();
    private final Map<String, float[]> anims = new HashMap<>();
    private final List<float[]> hits = new ArrayList<>();
    private final List<Runnable> actions = new ArrayList<>();
    private final float[] previewBox = new float[4];
    private long last;
    private float dt = 0.016f;
    /** The chosen card: null is the default Minecraft skin. */
    private CharacterDefinition chosen;
    private CharacterDefinition hovered;
    private boolean hoveringDefault;
    private float yaw = 0.35f, yawShown = 0.35f;
    private boolean turning;
    private double turnX;
    private long lastClick;
    private Object lastClicked;

    public CharacterPickerScreen(Character3dModule module) {
        super((class_2561) class_2561.method_43473());
        this.module = module;
        Character3dHelper.refresh();
        this.chosen = module.isEnabled() ? Character3dHelper.byName(module.characterChoice().get()) : null;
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

    private CharacterDetailLevel level() {
        return CharacterDetailLevel.byLabel(this.module.detailSetting().get());
    }

    private boolean wearing(CharacterDefinition def) {
        return this.module.isEnabled() && def != null && def.name().equals(this.module.characterChoice().get());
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
            ui.text("Characters", px + this.d(26), py + this.d(22), this.d(20), 1, UiRenderer.white(0.96f));
            ui.text("Hover a character to try it on  ·  click to choose  ·  drag the preview to turn it", px + this.d(26), py + this.d(48), this.d(11), 0, UiRenderer.white(0.5f));

            List<CharacterDefinition> all = Character3dHelper.all();
            float listW = this.d(330);
            float lx = px + this.d(26), ly = py + this.d(80), lh = ph - this.d(80) - this.d(26) - this.d(36) - this.d(16);
            this.hovered = null;
            this.hoveringDefault = false;

            // ---- list
            float cardH = this.d(58), step = this.d(64);
            float content = (all.size() + 1) * step;
            this.bar.update(lh, content, this.dt);
            ui.pushClip(lx - this.d(2), ly, listW + this.d(4), lh);
            float ry = ly - this.bar.pos;
            boolean inList = inside(mx, my, lx, ly, listW, lh);
            // the default skin first
            if (ry + cardH > ly && ry < ly + lh) {
                boolean hot = inList && inside(mx, my, lx, ry, listW - this.d(12), cardH);
                if (hot) this.hoveringDefault = true;
                this.card(ui, lx, ry, listW - this.d(12), cardH, "Default Skin", "Your normal Minecraft skin", this.chosen == null, !this.module.isEnabled(), hot, "default");
                this.hit(lx, Math.max(ry, ly), listW - this.d(12), Math.min(ry + cardH, ly + lh) - Math.max(ry, ly), () -> this.choose(null));
            }
            ry += step;
            for (CharacterDefinition def : all) {
                if (ry + cardH > ly && ry < ly + lh) {
                    boolean hot = inList && inside(mx, my, lx, ry, listW - this.d(12), cardH);
                    if (hot) this.hovered = def;
                    boolean builtIn = Character3dHelper.isBuiltIn(def);
                    this.card(ui, lx, ry, listW - this.d(12), cardH, def.name(), builtIn ? "Built-in" : "Your model", def == this.chosen, this.wearing(def), hot, def.id());
                    float top = Math.max(ry, ly), bottom = Math.min(ry + cardH, ly + lh);
                    this.hit(lx, top, listW - this.d(12), bottom - top, () -> this.choose(def));
                }
                ry += step;
            }
            ui.popClip();
            this.bar.draw(ui, lx + listW - this.d(1), ly, lh, this.u(), mx, my, this.dt);

            // ---- preview
            float vx = lx + listW + this.d(22), vy = ly, vw = px + pw - this.d(26) - vx, vh = lh - this.d(110);
            this.previewBox[0] = vx;
            this.previewBox[1] = vy;
            this.previewBox[2] = vw;
            this.previewBox[3] = vh;
            ui.round(vx, vy, vw, vh, this.d(16), UiRenderer.argb(0.6f, 6, 7, 10));
            ui.outline(vx, vy, vw, vh, this.d(16), Math.max(1.0f, this.u()), UiRenderer.white(0.05f));
            CharacterDefinition shown = this.hovered != null ? this.hovered : this.hoveringDefault ? null : this.chosen;
            Character3dModule.preview(shown == null ? Character3dModule.PREVIEW_DEFAULT : shown);
            class_746 player = mc.field_1724;
            String title = shown == null ? "Default Skin" : shown.name();
            if (player == null) {
                ui.textCentered("Join a world to see the preview", vx + vw / 2.0f, vy + vh / 2.0f, this.d(14), 1, UiRenderer.white(0.4f));
            } else {
                this.yawShown += (this.yaw - this.yawShown) * (1.0f - (float) Math.exp(-14.0f * this.dt));
                float modelH = vh * 0.72f;
                float feetY = vy + vh - this.d(34);
                float cx = vx + vw / 2.0f;
                // floor shadow
                ui.round(cx - modelH * 0.22f, feetY - this.d(6), modelH * 0.44f, this.d(12), this.d(6), UiRenderer.argb(0.35f, 0, 0, 0));
                int x1 = Math.round((cx - modelH * 0.45f) / s), x2 = Math.round((cx + modelH * 0.45f) / s);
                int y1 = Math.round((feetY - modelH) / s), y2 = Math.round(feetY / s);
                try {
                    this.drawTurned(ctx, x1, y1, x2, y2, modelH / s / 2.05f, this.yawShown, player);
                } catch (Throwable ignored) {
                }
                if (shown != null) {
                    int st = CharacterModelCache.state(shown, this.level());
                    if (st != 1) {
                        String msg = st == 2 ? "This model couldn't be loaded" : !hook.manager.CharacterStore.ready(shown.id()) ? hook.manager.CharacterStore.status(shown.id()) : "Preparing " + shown.name() + "…";
                        float tw = ui.textWidth(msg, this.d(12), 1) + this.d(24);
                        ui.round(cx - tw / 2.0f, vy + this.d(16), tw, this.d(28), this.d(10), UiRenderer.argb(0.9f, 20, 21, 26));
                        ui.textCentered(msg, cx, vy + this.d(23), this.d(12), 1, st == 2 ? UiRenderer.argb(1.0f, 255, 120, 120) : UiRenderer.white(0.85f));
                    }
                }
                ui.text("Drag to turn", vx + vw - this.d(16) - ui.textWidth("Drag to turn", this.d(10.5f), 0), vy + vh - this.d(24), this.d(10.5f), 0, UiRenderer.white(0.3f));
            }
            ui.text(title, vx + this.d(18), vy + this.d(16), this.d(17), 1, UiRenderer.white(0.95f));

            // ---- options under the preview
            float oy = vy + vh + this.d(16);
            ui.text("Detail", vx, oy + this.d(10), this.d(12), 1, UiRenderer.white(0.55f));
            float segX = vx + this.d(64), segW = this.d(90);
            List<String> levels = this.module.detailSetting().modes();
            for (int i = 0; i < levels.size(); i++) {
                String lv = levels.get(i);
                boolean on = lv.equals(this.module.detailSetting().get());
                float a = this.anim("lv" + i, on ? 1 : 0, 14);
                float bx = segX + i * segW;
                ui.round(bx + this.d(2), oy, segW - this.d(4), this.d(34), this.d(11), UiEasing.mix(UiRenderer.white(0.05f), UiPalette.accent(0.85f), a));
                ui.textCentered(lv, bx + segW / 2.0f, oy + this.d(10), this.d(13), 1, on ? UiRenderer.argb(0.95f, 14, 15, 19) : UiRenderer.white(0.85f));
                this.hit(bx, oy, segW, this.d(34), () -> { this.module.detailSetting().set(lv); UiAudio.play(UiAudio.Cue.TAB); });
            }
            float tW = (vw - this.d(12)) / 2.0f;
            float ty = oy + this.d(48);
            this.toggle(ui, mx, my, vx, ty, tW, "Show Held Items", this.module.heldItemsSetting().get(), () -> this.module.heldItemsSetting().set(!this.module.heldItemsSetting().get()));
            this.toggle(ui, mx, my, vx + tW + this.d(12), ty, tW, "Show Others' Characters", this.module.showOthersSetting().get(), () -> this.module.showOthersSetting().set(!this.module.showOthersSetting().get()));

            // ---- footer
            float by = py + ph - this.d(26) - this.d(36), bh = this.d(36);
            this.button(ui, mx, my, lx, by, this.d(150), bh, "Open Folder", false, true, this.module::openCharactersFolder);
            this.button(ui, mx, my, lx + this.d(160), by, this.d(110), bh, "Refresh", false, true, () -> { this.module.refreshList(); UiAudio.play(UiAudio.Cue.TAB); });
            ui.text(all.size() + " characters  ·  drop .glb files into the folder", lx + this.d(286), by + this.d(12), this.d(11), 0, UiRenderer.white(0.4f));
            float rw = this.d(130);
            boolean same = this.chosen == null ? !this.module.isEnabled() : this.wearing(this.chosen);
            this.button(ui, mx, my, px + pw - this.d(26) - rw, by, rw, bh, same ? "Done" : "Wear", true, true, this::apply);
            this.button(ui, mx, my, px + pw - this.d(26) - rw * 2 - this.d(10), by, rw, bh, "Cancel", false, true, this::close);
        } finally {
            ctx.method_51448().popMatrix();
        }
    }

    /** Like the inventory player, but turned all the way around by the drag angle (radians). */
    private void drawTurned(class_332 ctx, int x1, int y1, int x2, int y2, float size, float turn, class_746 player) {
        net.minecraft.class_10017 state = class_310.method_1551().method_1561().method_3953(player).method_62425(player, 1.0f);
        state.field_61820 = 15728880;
        state.field_61823.clear();
        state.field_61821 = 0;
        if (state instanceof net.minecraft.class_10042 living) {
            living.field_53446 = 180.0f;
            living.field_53447 = 0.0f;
            living.field_53448 = 0.0f;
            living.field_53451 = 0.0f;
            state.field_53329 = state.field_53329 / living.field_53453;
            state.field_53330 = state.field_53330 / living.field_53453;
            living.field_53453 = 1.0f;
        }
        org.joml.Quaternionf rot = new org.joml.Quaternionf().rotateZ((float) Math.PI).rotateY(turn);
        org.joml.Quaternionf cam = new org.joml.Quaternionf();
        org.joml.Vector3f off = new org.joml.Vector3f(0.0f, state.field_53330 / 2.0f + 0.0625f, 0.0f);
        ctx.method_70856(state, size, off, rot, cam, x1, y1, x2, y2);
    }

    private void card(UiRenderer ui, float x, float y, float w, float h, String name, String sub, boolean selected, boolean worn, boolean hot, String key) {
        float hv = this.anim("hc:" + key, hot ? 1 : 0, 16), sel = this.anim("sc:" + key, selected ? 1 : 0, 14);
        ui.round(x, y, w, h, this.d(13), UiEasing.mix(UiRenderer.white(0.035f + 0.04f * hv), UiPalette.accent(0.22f), sel));
        if (sel > 0.01f) ui.outline(x, y, w, h, this.d(13), Math.max(1.0f, this.u() * 1.5f), UiPalette.accent(0.85f * sel));
        // a round badge with the first letter
        float r = this.d(18);
        ui.circle(x + this.d(14) + r, y + h / 2.0f, r, UiEasing.mix(UiRenderer.white(0.08f), UiPalette.accent(0.9f), sel));
        String letter = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
        ui.textCentered(letter, x + this.d(14) + r, y + h / 2.0f - this.d(8), this.d(15), 1, sel > 0.5f ? UiRenderer.argb(0.95f, 14, 15, 19) : UiRenderer.white(0.9f));
        float tx = x + this.d(14) + r * 2 + this.d(12);
        float maxW = w - (tx - x) - this.d(14) - (worn ? this.d(70) : 0);
        ui.text(ui.ellipsize(name, maxW, this.d(14), 1), tx, y + this.d(12), this.d(14), 1, UiRenderer.white(0.95f));
        ui.text(sub, tx, y + this.d(32), this.d(11), 0, UiRenderer.white(0.45f));
        if (worn) {
            float bw = this.d(62), bh = this.d(20);
            ui.round(x + w - bw - this.d(12), y + (h - bh) / 2.0f, bw, bh, bh / 2.0f, UiRenderer.argb(0.9f, 70, 200, 120));
            ui.textCentered("Wearing", x + w - bw / 2.0f - this.d(12), y + (h - bh) / 2.0f + this.d(4), this.d(10.5f), 1, UiRenderer.argb(0.95f, 14, 15, 19));
        }
    }

    private void toggle(UiRenderer ui, double mx, double my, float x, float y, float w, String text, boolean on, Runnable action) {
        float h = this.d(36);
        boolean hot = inside(mx, my, x, y, w, h);
        float hv = this.anim("h:" + text, hot ? 1 : 0, 16), a = this.anim("t:" + text, on ? 1 : 0, 14);
        ui.round(x, y, w, h, this.d(11), UiRenderer.white(0.03f + 0.04f * hv));
        ui.text(text, x + this.d(14), y + this.d(11), this.d(13), 1, UiRenderer.white(0.6f + 0.35f * a));
        float tw = this.d(34), th = this.d(18), tx = x + w - tw - this.d(12), ty = y + (h - th) / 2.0f;
        ui.round(tx, ty, tw, th, th / 2.0f, UiEasing.mix(UiRenderer.white(0.12f), UiPalette.accent(0.9f), a));
        ui.circle(tx + th / 2.0f + (tw - th) * a, ty + th / 2.0f, th / 2.0f - this.d(3), UiRenderer.white(0.95f));
        this.hit(x, y, w, h, () -> { action.run(); UiAudio.play(UiAudio.Cue.TAB); });
    }

    private void button(UiRenderer ui, double mx, double my, float x, float y, float w, float h, String text, boolean primary, boolean enabled, Runnable action) {
        boolean hot = enabled && inside(mx, my, x, y, w, h);
        float a = this.anim("b:" + text, hot ? 1 : 0, 14);
        ui.round(x, y, w, h, this.d(12), primary ? UiEasing.mix(UiPalette.accent(0.85f), UiPalette.accent(1.0f), a) : UiRenderer.white((enabled ? 0.06f : 0.03f) + 0.05f * a));
        ui.textCentered(text, x + w / 2.0f, y + (h - this.d(13)) / 2.0f - this.d(1), this.d(13), 1, primary ? UiRenderer.argb(0.95f, 14, 15, 19) : UiRenderer.white(enabled ? 0.9f : 0.35f));
        if (enabled) this.hit(x, y, w, h, action);
    }

    // ------------------------------------------------------------------ actions

    /** Tests only. */
    void testChoose(CharacterDefinition def, float turn) {
        this.chosen = def;
        this.yaw = turn;
    }

    void testApply() {
        this.apply();
    }

    private void choose(CharacterDefinition def) {
        long now = System.currentTimeMillis();
        Object key = def == null ? "default" : def;
        boolean doubled = key.equals(this.lastClicked) && now - this.lastClick < 350L;
        this.lastClick = now;
        this.lastClicked = key;
        this.chosen = def;
        UiAudio.play(UiAudio.Cue.TAB);
        if (doubled) this.apply();
    }

    /** Wears the chosen character (or turns the 3D character off for the default skin), then closes. */
    private void apply() {
        if (this.chosen == null) {
            if (this.module.isEnabled()) this.module.toggle(false);
        } else {
            this.module.characterChoice().set(this.chosen.name());
            if (!this.module.isEnabled()) this.module.toggle(true);
        }
        UiAudio.play(UiAudio.Cue.CONFIRM);
        this.close();
    }

    private void close() {
        Character3dModule.preview(null);
        Hook.INSTANCE.getSettingsManager().saveNow();
        class_310.method_1551().method_1507((class_437) Hook.INSTANCE.GUI);
    }

    @Override
    public void method_25432() {
        Character3dModule.preview(null);
        super.method_25432();
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean method_25402(class_11909 click, boolean doubled) {
        if (click.method_74245() != 0) return false;
        float s = this.scale();
        double mx = click.comp_4798() * s, my = click.comp_4799() * s;
        if (this.bar.press(mx, my)) return true;
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            float[] r = this.hits.get(i);
            if (inside(mx, my, r[0], r[1], r[2], r[3])) {
                this.actions.get(i).run();
                return true;
            }
        }
        if (inside(mx, my, this.previewBox[0], this.previewBox[1], this.previewBox[2], this.previewBox[3])) {
            this.turning = true;
            this.turnX = mx;
            return true;
        }
        return false;
    }

    @Override
    public boolean method_25403(class_11909 click, double dx, double dy) {
        float s = this.scale();
        if (this.bar.dragging()) {
            this.bar.drag(click.comp_4799() * s);
            return true;
        }
        if (this.turning) {
            double x = click.comp_4798() * s;
            this.yaw += (float) (x - this.turnX) / this.d(120);
            this.turnX = x;
            return true;
        }
        return false;
    }

    @Override
    public boolean method_25406(class_11909 click) {
        this.bar.release();
        this.turning = false;
        return true;
    }

    @Override
    public boolean method_25401(double x, double y, double h, double v) {
        this.bar.wheel((float) -v * this.d(70));
        return true;
    }

    @Override
    public boolean method_25404(class_11908 key) {
        int k = key.comp_4795();
        if (k == 256) {
            this.close();
            return true;
        }
        if (k == 257 || k == 335) {
            this.apply();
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
