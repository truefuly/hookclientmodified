package hook.feature;

import com.corz.client.utils.TripStats;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_1109;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_1792;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_3414;
import net.minecraft.class_3417;
import net.minecraft.class_437;
import net.minecraft.class_442;
import net.minecraft.class_500;
import net.minecraft.class_7923;

/** What the Elytra Pilot shows after it landed and logged off, in the look of the client menu and its theme. */
public final class BotArrivalScreen extends class_437 {
    private static final class_3414 VOICE = class_3414.method_47908(class_2960.method_60655("hook", "bots.arrived"));

    private record Fact(class_1792 item, String name, String value) { }

    private final class_437 before;
    private final TripStats trip;
    private final List<Fact> facts = new ArrayList<>();
    private final float[][] hits = new float[2][4];
    private final float[] hover = new float[2];
    private long openedAt, last, closingAt;
    private int next;

    public BotArrivalScreen(class_437 before, TripStats trip) {
        super(class_2561.method_43470(trip.formatTripDestination()));
        this.before = before;
        this.trip = trip;
        fact("elytra", "Distance flown", trip.formatFlownBlocks());
        fact("clock", "Flight time", trip.formatSeconds());
        fact("feather", "Average speed", trip.formatSecondsFlown());
        fact("sugar", "Top speed", trip.formatBpsSpeed());
        fact("firework_rocket", "Rockets used", String.valueOf(trip.rocketsUsed()));
        fact("experience_bottle", "XP bottles used", String.valueOf(trip.xpUsed()));
        fact("campfire", "Pit stops", String.valueOf(trip.pitStops()));
        fact("emerald", trip.purchases() > 0 ? "Spent in " + trip.purchases() + (trip.purchases() == 1 ? " buy" : " buys") : "Spent", trip.formatSpent());
    }

    private void fact(String item, String name, String value) {
        this.facts.add(new Fact(class_7923.field_41178.method_63535(class_2960.method_60656(item)), name, value));
    }

    private static float scale() { return Math.max(1.0f, class_310.method_1551().method_22683().method_4495()); }

    /** 0 to 1 between two moments after opening, in ms. */
    private float at(float from, float to) { return UiEasing.out(UiEasing.clamp((BotToasts.ms(this.openedAt) - from) / (to - from), 0, 1)); }

    /** Dark or white, whatever can be read on the theme color. */
    private static int onAccent(int c) {
        float lum = 0.299f * (c >> 16 & 255) + 0.587f * (c >> 8 & 255) + 0.114f * (c & 255);
        return lum > 150 ? 0xFF14151A : 0xFFFFFFFF;
    }

    @Override
    public void method_25394(class_332 ctx, int mouseX, int mouseY, float delta) {
        class_310 mc = class_310.method_1551();
        long now = System.nanoTime();
        if (this.openedAt == 0) {
            this.openedAt = now;
            mc.method_1483().method_4873(this.trip.success() ? class_1109.method_4757(VOICE, 1.0f, 0.8f) : class_1109.method_4757(class_3417.field_14561, 1.0f, 1.0f));
        }
        float dt = this.last == 0 ? 0.016f : Math.min(0.1f, (now - this.last) / 1.0e9f), out = this.closingAt == 0 ? 0f : UiEasing.clamp(BotToasts.ms(this.closingAt) / 130f, 0, 1);
        this.last = now;
        if (out >= 1f) {
            leave();
            return;
        }
        float s = scale();
        int sw = mc.method_22683().method_4489(), sh = mc.method_22683().method_4506();
        ctx.method_51448().pushMatrix();
        ctx.method_51448().scale(1.0f / s, 1.0f / s);
        try {
            MinecraftUiRenderer ui = new MinecraftUiRenderer(ctx, s);
            // no world behind any more: solid theme color first
            ui.gradient(0, 0, sw, sh, UiPalette.bgTop(1f), UiPalette.bgBottom(1f));
            UiTheme.backdrop(ui, sw, sh, 1f);
            float u = Math.min(UiTheme.unit(sw, sh), (sh - 24) / 800f), pw = 640 * u, ph = 764 * u, vis = at(0, 260) * (1f - out * out), zoom = 0.95f + 0.05f * vis;
            float px = (sw - pw) / 2f, py = (sh - ph) / 2f;
            ui.pushAlpha(vis);
            ui.pushTransform(sw / 2f * (1 - zoom), sh / 2f * (1 - zoom) + 14 * u * (1 - vis), zoom);
            panel(ui, px, py, pw, ph, u, mouseX * s, mouseY * s, dt);
            ui.popTransform();
            ui.popAlpha();
        } finally {
            ctx.method_51448().popMatrix();
        }
    }

    private void panel(UiRenderer ui, float x, float y, float w, float h, float u, double mx, double my, float dt) {
        boolean good = this.trip.success();
        float cx = x + w / 2f, pad = 36 * u;
        UiTheme.glass(ui, x, y, w, h, 26 * u, u, 2.1f);
        // whose client this is
        float logo = 26 * u, brand = 17 * u, bw = logo + 10 * u + ui.textWidth("HookVisuals", brand, 1);
        ui.imageGradient("logo", cx - bw / 2f, y + 24 * u, logo, UiPalette.accent(1f), UiPalette.light(1f));
        ui.text("HookVisuals", cx - bw / 2f + logo + 10 * u, y + 27 * u, brand, 1, UiTheme.TEXT);

        float my0 = y + 122 * u, r = 42 * u * UiEasing.clamp(at(90, 420), 0.01f, 1), ring = (BotToasts.ms(this.openedAt) - 260) / 900f;
        if (ring > 0 && ring < 1) ui.outline(cx - r - 40 * u * ring, my0 - r - 40 * u * ring, 2 * r + 80 * u * ring, 2 * r + 80 * u * ring, r + 40 * u * ring, Math.max(1f, 2 * u), BotToasts.tone(good, 0.5f * (1 - ring) * (1 - ring)));
        ui.glow(cx, my0, r * 2.3f, BotToasts.tone(good, 0.16f + 0.05f * (float) Math.sin(UiTheme.time() * 2f)));
        ui.round(cx - r, my0 - r, 2 * r, 2 * r, r, BotToasts.tone(good, 1f));
        float is = r * 0.95f;
        ui.pushAlpha(at(300, 480));
        ui.icon(good ? UiIcon.CHECK : UiIcon.CLOSE, cx - is / 2f, my0 - is / 2f, is, onAccent(BotToasts.tone(good, 1f)));
        ui.popAlpha();

        ui.pushAlpha(at(160, 420));
        ui.textCentered(this.trip.formatTripDestination(), cx, y + 184 * u, 25 * u, 1, UiTheme.TEXT);
        String a = good ? "Landed at " : "Stopped at ", b = this.trip.formatLand(), c = this.trip.dimension().isEmpty() ? "" : "  in " + this.trip.dimension();
        float ts = 14.5f * u, tw = ui.textWidth(a, ts, 0) + ui.textWidth(b, ts, 1) + ui.textWidth(c, ts, 0), tx = cx - tw / 2f, ty = y + 220 * u;
        tx += ui.text(a, tx, ty, ts, 0, UiTheme.SUB);
        tx += ui.text(b, tx, ty, ts, 1, UiTheme.TEXT);
        ui.text(c, tx, ty, ts, 0, UiTheme.SUB);
        String more = !good && !this.trip.reason().isEmpty() ? this.trip.reason() : good && this.trip.isFlag() ? this.trip.formatText() + ", logged off safely" : "Logged off safely";
        ui.textCentered(ui.ellipsize(more, w - 2 * pad, ts, 0), cx, y + 242 * u, ts, 0, good ? UiTheme.SUB : BotToasts.tone(false, 0.95f));
        ui.popAlpha();

        route(ui, x + pad + 12 * u, x + w - pad - 12 * u, y + 300 * u, u, good);

        ui.rect(x + pad, y + 362 * u, w - 2 * pad, Math.max(1f, u), UiRenderer.white(0.06f));
        float gap = 10 * u, cw = (w - 2 * pad - gap) / 2f, ch = 60 * u;
        for (int i = 0; i < this.facts.size(); i++) {
            Fact f = this.facts.get(i);
            float k = at(260 + 45 * (i / 2), 520 + 45 * (i / 2)), fx = x + pad + (i % 2) * (cw + gap), fy = y + 378 * u + (i / 2) * (ch + gap) + 8 * u * (1 - k), tile = 38 * u;
            ui.pushAlpha(k);
            UiTheme.card(ui, fx, fy, cw, ch, 16 * u, 0f, 0f, u);
            ui.round(fx + 11 * u, fy + 11 * u, tile, tile, 12 * u, UiPalette.accent(0.1f));
            if (k > 0.5f) ui.item(f.item, fx + 18 * u, fy + 18 * u, 24 * u);
            ui.text(f.name, fx + 62 * u, fy + 12 * u, 12.5f * u, 0, UiTheme.SUB);
            ui.text(ui.ellipsize(f.value, cw - 74 * u, 16 * u, 1), fx + 62 * u, fy + 30 * u, 16 * u, 1, UiTheme.TEXT);
            ui.popAlpha();
        }

        float by = y + 664 * u, bh = 46 * u;
        ui.pushAlpha(at(460, 720));
        for (int i = 0; i < 2; i++) {
            float bx = x + pad + i * (cw + gap);
            this.hits[i] = new float[]{bx, by, cw, bh};
            boolean hot = mx >= bx && mx < bx + cw && my >= by && my < by + bh;
            this.hover[i] += ((hot ? 1 : 0) - this.hover[i]) * (1f - (float) Math.exp(-16f * dt));
            if (i == 0) UiTheme.card(ui, bx, by, cw, bh, 15 * u, this.hover[i], 0f, u);
            else {
                ui.shadow(bx, by, cw, bh, 15 * u, 16 * u, UiPalette.accent(0.1f + 0.12f * this.hover[i]));
                ui.round(bx, by, cw, bh, 15 * u, UiEasing.mix(UiPalette.accent(0.92f), UiPalette.accent(1f), this.hover[i]));
            }
            ui.textCentered(i == 0 ? "Title Screen" : "Server List", bx + cw / 2f, by + (bh - 16 * u) / 2f - u, 16 * u, 1, i == 0 ? UiTheme.TEXT : onAccent(UiPalette.accent(1f)));
        }
        ui.textCentered("Thank you for using HookVisuals", cx, y + 727 * u, 13 * u, 0, UiTheme.FAINT);
        ui.popAlpha();
    }

    /** The way flown: draws itself from the start to the goal. */
    private void route(UiRenderer ui, float x0, float x1, float y, float u, boolean good) {
        float k = UiEasing.clamp((BotToasts.ms(this.openedAt) - 360) / 760f, 0, 1);
        k = k * k * (3 - 2 * k);
        int n = Math.max(40, Math.round((x1 - x0) / Math.max(1.5f, 2f * u)));
        for (int i = 0; i <= n * k; i++) {
            float t = i / (float) n;
            if (!good && i / 6 % 2 == 1) continue; // stopped on the way: dashed
            ui.circle(x0 + (x1 - x0) * t, y + bend(t) * u, 1.7f * u, UiEasing.mix(UiPalette.light(0.35f), BotToasts.tone(good, 1f), t));
        }
        ui.circle(x0, y + bend(0) * u, 5 * u, UiPalette.light(0.9f));
        float ex = x0 + (x1 - x0) * k, ey = y + bend(k) * u, p = 0.5f + 0.5f * (float) Math.sin(UiTheme.time() * 2.4f);
        ui.glow(ex, ey, (18 + 5 * p) * u, BotToasts.tone(good, 0.3f));
        ui.circle(ex, ey, 8 * u, BotToasts.tone(good, 1f));
        ui.circle(ex, ey, 3.2f * u, onAccent(BotToasts.tone(good, 1f)));
        float ty = y + 34 * u;
        ui.text("Start", x0 - 4 * u, ty, 13 * u, 0, UiTheme.SUB);
        ui.textCentered(this.trip.formatFlownBlocks(), (x0 + x1) / 2f, ty, 13 * u, 0, UiTheme.SUB);
        ui.textRight(ui.ellipsize(this.trip.formatDestinationLand(), 220 * u, 13 * u, 1), x1 + 6 * u, ty, 13 * u, 1, UiTheme.TEXT);
    }

    private static float bend(float t) { return 6f - 14f * (float) Math.sin(t * Math.PI * 1.75f) * (1f - 0.45f * t) - 6f * t; }

    private void close(int where) {
        if (this.closingAt != 0) return;
        this.next = where;
        this.closingAt = System.nanoTime();
        UiAudio.play(UiAudio.Cue.CONFIRM);
    }

    private void leave() {
        class_437 title = this.before instanceof class_442 ? this.before : new class_442();
        class_310.method_1551().method_1507(this.next == 1 ? this.before instanceof class_500 ? this.before : new class_500(title) : this.next == 0 ? new class_442() : this.before != null ? this.before : title);
    }

    @Override
    public void method_25420(class_332 ctx, int mouseX, int mouseY, float delta) {
    }

    @Override
    public boolean method_25402(class_11909 click, boolean doubled) {
        if (click.method_74245() != 0) return true;
        double x = click.comp_4798() * scale(), y = click.comp_4799() * scale();
        for (int i = 0; i < 2; i++) {
            float[] r = this.hits[i];
            if (x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3]) close(i);
        }
        return true;
    }

    @Override
    public boolean method_25404(class_11908 key) {
        int code = key.comp_4795();
        if (code == 256) close(2);
        else if (code == 257 || code == 335) close(1);
        return true;
    }

    @Override
    public void method_25419() {
        close(2);
    }

    @Override
    public boolean method_25421() {
        return false;
    }
}
