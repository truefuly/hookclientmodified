package hook.feature;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_310;
import net.minecraft.class_332;

/** The small announcements of the bots at the bottom right, in the look of the client menu and its theme. */
final class BotToasts implements com.corz.client.gui.DisabledEnabled.Painter {
    private static final long STAY = 2600;

    private static final class Toast {
        final String title, text;
        final boolean good;
        final long born = System.nanoTime();
        long touched = this.born, closing;
        float y = Float.NaN;

        Toast(String title, String text, boolean good) {
            this.title = title == null ? "" : title;
            this.text = text == null ? "" : text;
            this.good = good;
        }
    }

    private final List<Toast> toasts = new ArrayList<>();
    private long last;

    static float ms(long since) { return (System.nanoTime() - since) / 1.0e6f; }

    /** Good news in the theme color, problems in soft red. */
    static int tone(boolean good, float alpha) { return good ? UiPalette.accent(alpha) : UiRenderer.argb(alpha, 255, 107, 112); }

    @Override
    public void show(String title, String text, boolean good) {
        Toast t = new Toast(title, text, good);
        int open = 0;
        for (Toast o : this.toasts) {
            if (o.closing != 0) continue;
            if (o.good == good && o.title.equals(t.title) && o.text.equals(t.text)) {
                o.touched = System.nanoTime();
                return;
            }
            open++;
        }
        if (open >= 4) for (Toast o : this.toasts) if (o.closing == 0) { o.closing = System.nanoTime(); break; }
        this.toasts.add(t);
    }

    @Override
    public void render(class_332 ctx) {
        if (this.toasts.isEmpty() || AntiScreenshareModule.CLEAN_PASS) return;
        AntiScreenshareModule.drew(false);
        this.toasts.removeIf(t -> t.closing != 0 && ms(t.closing) > 180f);
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - this.last) / 1.0e9f);
        this.last = now;
        class_310 mc = class_310.method_1551();
        float s = mc.method_22683().method_4495();
        int sw = mc.method_22683().method_4489(), sh = mc.method_22683().method_4506();
        float u = UiTheme.unit(sw, sh) * 1.12f;
        ctx.method_51448().pushMatrix();
        ctx.method_51448().scale(1.0f / s, 1.0f / s);
        try {
            MinecraftUiRenderer ui = new MinecraftUiRenderer(ctx, s);
            float bottom = sh - 18 * u, h = 62 * u;
            for (int i = this.toasts.size() - 1; i >= 0; i--) {
                Toast t = this.toasts.get(i);
                if (t.closing == 0 && ms(t.touched) > STAY) t.closing = now;
                float out = t.closing == 0 ? 0f : UiEasing.clamp(ms(t.closing) / 180f, 0, 1);
                float in = UiEasing.out(UiEasing.clamp(ms(t.born) / 260f, 0, 1)), vis = in * (1f - out * out);
                float want = bottom - h;
                t.y = Float.isNaN(t.y) ? want : t.y + (want - t.y) * (1f - (float) Math.exp(-16f * dt));
                draw(ui, t, sw - 18 * u + 26 * u * (1f - in) + 14 * u * out, t.y, h, u, vis);
                bottom -= (h + 10 * u) * (1f - out);
            }
        } finally {
            ctx.method_51448().popMatrix();
        }
    }

    private static void draw(UiRenderer ui, Toast t, float right, float y, float h, float u, float vis) {
        String title = ui.ellipsize(t.title, 330 * u, 15.5f * u, 1), text = ui.ellipsize(t.text, 330 * u, 13 * u, 0);
        float w = Math.max(240 * u, 74 * u + Math.max(ui.textWidth(title, 15.5f * u, 1), ui.textWidth(text, 13 * u, 0)) + 20 * u);
        float x = right - w, r = 17 * u;
        ui.pushAlpha(vis);
        ui.round(x, y, w, h, r, UiPalette.glass(0.55f)); // the world behind is bright, unlike behind the menu
        UiTheme.glass(ui, x, y, w, h, r, u, 1.7f);
        ui.outline(x, y, w, h, r, Math.max(1f, u), tone(t.good, 0.16f));
        float tile = 38 * u, tx = x + 13 * u, ty = y + (h - tile) / 2f, is = 19 * u;
        ui.glow(tx + tile / 2f, ty + tile / 2f, 26 * u, tone(t.good, 0.13f));
        ui.round(tx, ty, tile, tile, 12 * u, tone(t.good, 0.13f));
        ui.outline(tx, ty, tile, tile, 12 * u, Math.max(1f, u * 0.9f), tone(t.good, 0.22f));
        ui.icon(t.good ? UiIcon.CHECK : UiIcon.CLOSE, tx + (tile - is) / 2f, ty + (tile - is) / 2f, is, tone(t.good, 1f));
        float px = tx + tile + 14 * u;
        if (text.isEmpty()) ui.text(title, px, y + (h - 15.5f * u) / 2f - u, 15.5f * u, 1, UiTheme.TEXT);
        else {
            ui.text(title, px, y + 12 * u, 15.5f * u, 1, UiTheme.TEXT);
            ui.text(text, px, y + 33 * u, 13 * u, 0, UiTheme.SUB);
        }
        // time left
        float left = 1f - UiEasing.clamp(ms(t.touched) / STAY, 0, 1), full = w - 2 * r;
        ui.rect(x + r, y + h - 2.5f * u, full, Math.max(1f, 1.5f * u), UiRenderer.white(0.06f));
        ui.rect(x + r, y + h - 2.5f * u, full * left, Math.max(1f, 1.5f * u), tone(t.good, 0.8f));
        ui.popAlpha();
    }
}
