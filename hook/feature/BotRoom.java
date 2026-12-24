package hook.feature;

import hook.module.Module;
import hook.module.setting.BindSetting;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ButtonSetting;
import hook.module.setting.ChoiceSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.Setting;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import net.minecraft.class_10055;
import net.minecraft.class_10444;
import net.minecraft.class_12079;
import net.minecraft.class_1306;
import net.minecraft.class_1299;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_572;
import net.minecraft.class_7920;
import net.minecraft.class_811;
import net.minecraft.class_8685;

/** The Bots tab: all bots as a column of items on the left, the picked one as a figure in the middle, its settings on the right. */
final class BotRoom {
    /** How a bot looks: skin file, the item that stands for it, what it holds, and what kind it is. */
    record Look(String skin, class_1792 icon, class_1792 right, class_1792 left, int kind) {
    }

    private static final String[] KINDS = {"PvP bot", "Work bot", "Scout bot"};
    private static final Map<String, Look> LOOKS = new java.util.LinkedHashMap<>();

    static {
        LOOKS.put("Crystal PvP Bot", new Look("crystal", class_1802.field_8301, class_1802.field_8301, class_1802.field_8288, 0));
        LOOKS.put("Sword PvP Bot", new Look("sword", class_1802.field_22022, class_1802.field_22022, class_1802.field_8463, 0));
        LOOKS.put("Spear Mace Bot", new Look("mace", class_1802.field_49814, class_1802.field_49814, class_1802.field_49098, 0));
        LOOKS.put("Cart Bot", new Look("cart", class_1802.field_8069, class_1802.field_8399, class_1802.field_8069, 0));
        LOOKS.put("Auto Builder", new Look("builder", class_1802.field_16482, class_1802.field_20390, class_1802.field_16482, 1));
        LOOKS.put("Auto Area Miner", new Look("miner", class_1802.field_22024, class_1802.field_22024, null, 1));
        LOOKS.put("Auto Villager Trade", new Look("villager", class_1802.field_8687, class_1802.field_8687, class_1802.field_8598, 1));
        LOOKS.put("Auto Auction Flipper", new Look("auction", class_1802.field_8695, class_1802.field_8695, class_1802.field_8407, 1));
        LOOKS.put("Spawner Protect", new Look("spawner", class_1802.field_8849, class_1802.field_22024, class_1802.field_8849, 1));
        LOOKS.put("Auto TPA Here", new Look("tpa", class_1802.field_8634, class_1802.field_8634, null, 1));
        LOOKS.put("Auto Elytra Finder", new Look("elytra", class_1802.field_8833, class_1802.field_22022, class_1802.field_8833, 2));
        LOOKS.put("Auto Elytra Pilot", new Look("pilot", class_1802.field_8639, class_1802.field_8639, class_1802.field_8895, 2));
        LOOKS.put("RTP Base Alert", new Look("radar", class_1802.field_38747, class_1802.field_38747, class_1802.field_27070, 2));
        LOOKS.put("Anchor Hunter", new Look("anchor", class_1802.field_23141, class_1802.field_22024, class_1802.field_23141, 2));
    }

    private static final Look PLAIN = new Look("sword", class_1802.field_8866, null, null, 1);

    private final HookUiController c;
    private Module bot;
    private float since;
    private float turn = 0.45f, spin, grab, seen;
    private boolean held;
    private final Map<Module, Float> places = new HashMap<>();

    BotRoom(HookUiController c) {
        this.c = c;
    }

    static boolean isBot(Module m) {
        return m instanceof ClientBots.Bot || m instanceof FightBase;
    }

    private static Look look(Module m) {
        return LOOKS.getOrDefault(m.getName().toString(), PLAIN);
    }

    /** All bots in the order of the column: fighters first. */
    static List<Module> sorted(List<Module> all) {
        List<Module> out = new ArrayList<>(all);
        List<String> names = new ArrayList<>(LOOKS.keySet());
        out.sort(java.util.Comparator.comparingInt((Module m) -> look(m).kind).thenComparingInt(m -> {
            int i = names.indexOf(m.getName().toString());
            return i < 0 ? 99 : i;
        }));
        return out;
    }

    /** The bot that was open last. */
    Module last(List<Module> all) {
        return this.bot != null && all.contains(this.bot) ? this.bot : sorted(all).get(0);
    }

    /** The next bot up or down. */
    Module next(List<Module> all, Module now, int step) {
        List<Module> l = sorted(all);
        return l.get(Math.max(0, Math.min(l.size() - 1, l.indexOf(now) + step)));
    }

    void release() {
        this.held = false;
    }

    private static float line(HookUiController c) {
        return Math.max(1.0f, c.u * 0.9f);
    }

    // ------------------------------------------------------------------ the page

    /** scroll = {now, target}, rect gets the settings area. Returns how far the settings can scroll. */
    float draw(UiRenderer r, Module m, List<Module> all, float x, float y, float w, float h, float[] scroll, float[] rect, boolean live, float shown) {
        HookUiController c = this.c;
        if (m != this.bot) {
            if (this.bot != null) this.places.put(this.bot, scroll[1]);
            this.bot = m;
            this.since = 0.0f;
            this.turn = 0.45f;
            this.spin = 0.0f;
            scroll[0] = scroll[1] = this.places.getOrDefault(m, 0.0f);
        }
        if (shown < 0.9f) this.since = Math.min(this.since, 0.0f); // the figure comes in once the page stands
        else this.since += c.dt();
        float pad = c.d(12.0f), top = y + pad, high = h - pad * 2, rail = c.d(54.0f), stage = c.d(232.0f), gap = c.d(8.0f);
        float sx = x + pad + rail + gap, ix = sx + stage + gap, iw = x + w - pad - ix;
        for (float[] p : new float[][]{{x + pad, rail}, {sx, stage}, {ix, iw}}) {
            r.round(p[0], top, p[1], high, c.d(16.0f), UiRenderer.argb(0.16f, 0, 0, 0));
            r.outline(p[0], top, p[1], high, c.d(16.0f), line(c), UiRenderer.white(0.05f));
        }
        this.stage(r, m, sx, top, stage, high, live, shown);
        float max = this.settings(r, m, ix, top, iw, high, scroll, rect, live);
        this.rail(r, m, sorted(all), x + pad, top, rail, high, live);
        return max;
    }

    // ------------------------------------------------------------------ the column of bots

    private void rail(UiRenderer r, Module m, List<Module> list, float x, float y, float w, float h, boolean live) {
        HookUiController c = this.c;
        int breaks = 0;
        for (int i = 1; i < list.size(); i++) if (look(list.get(i)).kind != look(list.get(i - 1)).kind) breaks++;
        float pad = c.d(8.0f), sep = c.d(11.0f), step = Math.min(c.d(46.0f), (h - pad * 2 - sep * breaks) / list.size()), size = Math.min(step - c.d(4.0f), w - c.d(14.0f));
        float cx = x + (w - size) / 2.0f, cy = y + pad;
        Module over = null;
        float overY = 0.0f, mark = 0.0f;
        for (int i = 0; i < list.size(); i++) {
            if (i > 0 && look(list.get(i)).kind != look(list.get(i - 1)).kind) {
                r.rect(cx + c.d(5.0f), cy + sep / 2.0f - c.d(2.0f), size - c.d(10.0f), line(c), UiRenderer.white(0.12f));
                cy += sep;
            }
            Module b = list.get(i);
            String key = "rail:" + b.getName();
            boolean hot = live && c.hot(x, cy, w, step);
            float a = c.an(key + ":h", hot ? 1.0f : 0.0f, 14.0f), s = c.an(key + ":s", b == m ? 1.0f : 0.0f, 12.0f), on = c.an(key + ":on", b.isEnabled() ? 1.0f : 0.0f, 12.0f);
            r.round(cx, cy, size, size, c.d(11.0f), UiEasing.mix(UiRenderer.white(0.035f + 0.05f * a), UiPalette.accent(0.18f), s));
            if (s > 0.01f) r.outline(cx, cy, size, size, c.d(11.0f), line(c), UiPalette.accent(0.45f * s));
            float pic = size * (0.6f + 0.05f * Math.max(a, s));
            r.item(look(b).icon, cx + (size - pic) / 2.0f, cy + (size - pic) / 2.0f, pic);
            if (on > 0.01f) {
                float d = c.d(4.0f) * on;
                r.circle(cx + size - c.d(3.0f), cy + c.d(3.0f), d + c.d(1.5f), UiRenderer.argb(0.9f, 18, 18, 22));
                r.circle(cx + size - c.d(3.0f), cy + c.d(3.0f), d, UiRenderer.argb(1.0f, 92, 224, 138));
            }
            if (b == m) mark = cy + size / 2.0f;
            if (hot) {
                over = b;
                overY = cy + size / 2.0f;
            }
            if (live) c.hit(x, cy, w, step, k -> {
                if (k == 1) c.toggleBot(b);
                else if (b != m) c.openBot(b);
            });
            cy += step;
        }
        float my = c.an("rail:mark", mark - y, 18.0f) + y, mh = c.d(20.0f);
        r.round(x, my - mh / 2.0f, c.d(3.0f), mh, c.d(1.5f), UiPalette.accent(1.0f));
        float tip = c.an("rail:tip", over != null && over != m ? 1.0f : 0.0f, 16.0f);
        if (over == null || over == m || tip < 0.02f) return;
        String t = over.getName().toString();
        float tw = r.textWidth(t, c.d(12.5f), 1) + c.d(24.0f), th = c.d(30.0f), tx = x + w + c.d(6.0f) - c.d(6.0f) * (1.0f - tip);
        r.pushAlpha(tip);
        r.shadow(tx, overY - th / 2.0f, tw, th, c.d(10.0f), c.d(12.0f), UiRenderer.argb(0.4f, 0, 0, 0));
        r.round(tx, overY - th / 2.0f, tw, th, c.d(10.0f), UiRenderer.argb(0.96f, 28, 29, 33));
        r.outline(tx, overY - th / 2.0f, tw, th, c.d(10.0f), line(c), UiRenderer.white(0.12f));
        r.text(t, tx + c.d(12.0f), overY - c.d(7.5f), c.d(12.5f), 1, HookUiController.TEXT);
        r.popAlpha();
    }

    // ------------------------------------------------------------------ the figure

    private static UiTextureData ring;

    /** A flat ring with a soft edge, seen from the side it becomes the light on the floor. */
    private static UiTextureData ring() {
        if (ring == null) {
            int n = 256;
            float[] a = new float[n * n];
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
                double d = Math.hypot(x - n / 2.0 + 0.5, y - n / 2.0 + 0.5) / (n / 2.0);
                double outer = Math.exp(-Math.pow((d - 0.9) / 0.022, 2.0)), inner = 0.4 * Math.exp(-Math.pow((d - 0.66) / 0.02, 2.0)), fill = d < 0.9 ? 0.16 * d * d : 0.0;
                a[y * n + x] = (float) Math.min(1.0, outer + inner + fill);
            }
            ring = UiTextureData.fromCoverage("bot_ring", n, n, a);
        }
        return ring;
    }

    private void stage(UiRenderer r, Module m, float x, float y, float w, float h, boolean live, float shown) {
        HookUiController c = this.c;
        boolean on = m.isEnabled();
        Look look = look(m);
        float lit = c.an("stage:on", on ? 1.0f : 0.0f, 6.0f), beat = 0.5f + 0.5f * (float) Math.sin(c.time * 2.6f);
        float mid = x + w / 2.0f, floor = y + h * 0.77f, pad = c.d(16.0f);
        r.pushClip(x, y, w, h);
        r.glow(mid, y + h * 0.5f, w * 0.78f, UiPalette.accent(0.07f + 0.08f * lit));
        float rw = w * (0.8f + 0.02f * lit * beat), rh = rw * 0.3f;
        r.texture(ring(), mid - rw / 2.0f, floor - rh / 2.0f, rw, rh, UiPalette.accent(0.4f + 0.45f * lit + 0.1f * lit * beat));
        r.popClip();
        // turning it with the mouse, afterwards it comes to rest by itself
        if (live) c.hit(x, y, w, h, k -> {
            this.held = true;
            this.grab = (float) c.mx;
        });
        if (this.held) {
            float d = ((float) c.mx - this.grab) / c.d(70.0f);
            this.grab = (float) c.mx;
            this.turn -= d;
            this.spin = -d / Math.max(0.004f, c.dt());
        } else {
            this.turn += this.spin * c.dt();
            this.spin *= (float) Math.exp(-3.2f * c.dt());
        }
        float up = UiEasing.out(UiEasing.clamp((this.since - 0.05f) / 0.42f, 0.0f, 1.0f));
        if (up > 0.0f && r instanceof MinecraftUiRenderer g) {
            float high = h * 0.55f, bottom = floor + c.d(10.0f), from = bottom - (high + c.d(24.0f)) * up;
            r.pushClip(x, from, w, bottom + c.d(30.0f) - from);
            try {
                g.figure(this.state(look, on), x, y + c.d(30.0f), w, h - c.d(60.0f), high / 2.05f, floor, this.turn);
            } catch (Throwable t) {
                if (!broken) t.printStackTrace(System.err);
                broken = true;
            }
            r.popClip();
            if (up < 0.995f) {
                r.glow(mid, from, w * 0.35f, UiPalette.accent(0.25f * (1.0f - up)));
                r.rect(x + c.d(14.0f), from, w - c.d(28.0f), Math.max(1.0f, c.u * 1.4f), UiPalette.accent(0.85f * (1.0f - up * 0.6f)));
            }
        }
        // above and below: what kind it is, whether it runs, and what it does
        r.text(KINDS[look.kind], x + pad, y + c.d(14.0f), c.d(12.0f), 1, HookUiController.SUB);
        String state = on ? "Running" : "Off";
        r.textRight(state, x + w - pad, y + c.d(14.0f), c.d(12.0f), 1, UiEasing.mix(UiRenderer.white(0.4f), UiRenderer.argb(1.0f, 92, 224, 138), lit));
        if (lit > 0.01f) r.circle(x + w - pad - r.textWidth("Running", c.d(12.0f), 1) - c.d(9.0f), y + c.d(20.5f), c.d(3.0f), UiRenderer.argb((0.55f + 0.45f * beat) * lit, 92, 224, 138));
        String doing = m instanceof FightBase f && f.live() != null ? f.live() : on ? "At work" : "Waiting for you to switch it on";
        r.textCentered(r.ellipsize(doing, w - pad * 2, c.d(12.0f), 0), mid, y + h - c.d(50.0f), c.d(12.0f), 0, on ? HookUiController.TEXT : HookUiController.SUB);
        r.textCentered("Drag to turn", mid, y + h - c.d(29.0f), c.d(10.5f), 0, UiRenderer.white(0.26f));
    }

    private static boolean broken;
    private final class_10055 state = new class_10055();
    private Look dressed;
    private final Map<String, class_8685> skins = new HashMap<>();

    private class_10055 state(Look look, boolean on) {
        class_10055 s = this.state;
        float t = this.c.time * 20.0f;
        s.field_58171 = class_1299.field_6097;
        s.field_53528 = -4242;
        s.field_53328 = t;
        s.field_53329 = 0.6f;
        s.field_53330 = 1.8f;
        s.field_53331 = 1.62f;
        s.field_61820 = 15728880;
        s.field_53453 = 1.0f;
        s.field_53454 = 1.0f;
        s.field_53543 = s.field_53544 = s.field_53545 = s.field_53546 = s.field_53530 = s.field_53531 = true;
        s.field_55303 = class_1306.field_6183;
        s.field_53446 = 180.0f;
        s.field_53520 = this.skins.computeIfAbsent(look.skin, k -> {
            String path = "textures/bots/" + k + ".png";
            return class_8685.method_74884(new class_12079.class_10726(class_2960.method_60655("hook", "bots/" + k), class_2960.method_60655("hook", path)), null, null, class_7920.field_41123);
        });
        // looks around a little, on duty it is wide awake and swings now and then
        s.field_53447 = (float) (Math.sin(t * 0.021) * 9.0 + Math.sin(t * 0.0337) * 6.0) * (on ? 1.6f : 1.0f);
        s.field_53448 = (float) Math.sin(t * 0.027) * 4.0f + (on ? 0.0f : 5.0f);
        float swing = on ? (t % 46.0f) / 8.0f : 1.0f;
        s.field_63604 = swing < 1.0f ? swing : 0.0f;
        s.field_53408 = class_1306.field_6183;
        if (this.dressed != look) {
            this.dressed = look;
            s.field_63601 = hold(s.field_55305, look.right, class_811.field_4320);
            s.field_63602 = hold(s.field_55307, look.left, class_811.field_4323);
            s.field_55304 = look.right == null ? class_572.class_573.field_3409 : class_572.class_573.field_3410;
            s.field_55306 = look.left == null ? class_572.class_573.field_3409 : class_572.class_573.field_3410;
        }
        return s;
    }

    private static class_1799 hold(class_10444 to, class_1792 item, class_811 how) {
        class_1799 st = item == null ? class_1799.field_8037 : new class_1799(item);
        class_310.method_1551().method_65386().method_65598(to, st, how, null, null, 0);
        return st;
    }

    // ------------------------------------------------------------------ the settings

    private float settings(UiRenderer r, Module m, float x, float y, float w, float h, float[] scroll, float[] rect, boolean live) {
        HookUiController c = this.c;
        float in = UiEasing.out(UiEasing.clamp((this.since + 0.02f) / 0.26f, 0.0f, 1.0f)), pad = c.d(20.0f), left = x + pad, right = x + w - pad;
        if (live) c.hit(x, y, w, c.d(56.0f), b -> c.startDrag());
        // the switch and the reset button stay where they are, everything else slides in
        float tw = c.d(46.0f), th = c.d(25.0f), ty = y + c.d(20.0f);
        boolean hot = live && c.hot(right - tw, ty, tw, th);
        c.toggle(r, right - tw, ty, tw, th, c.an("room:on", m.isEnabled() ? 1.0f : 0.0f, 11.0f), c.an("room:toh", hot ? 1.0f : 0.0f, 15.0f));
        float rs = c.d(28.0f), rx = right - tw - c.d(12.0f) - rs, ry = ty + (th - rs) / 2.0f;
        boolean armed = c.resetArmed(m), rhot = live && c.hot(rx, ry, rs, rs);
        float ra = c.an("room:reset", rhot ? 1.0f : 0.0f, 15.0f);
        r.round(rx, ry, rs, rs, c.d(9.0f), armed ? UiRenderer.argb(0.4f + 0.2f * ra, 225, 70, 70) : UiRenderer.white(0.05f + 0.07f * ra));
        r.icon(UiIcon.RESET, rx + c.d(6.5f), ry + c.d(6.5f), c.d(15.0f), armed ? HookUiController.TEXT : UiRenderer.white(0.55f + 0.4f * ra));
        if (rhot) c.tip(armed ? "Click again to reset" : "Reset settings", rx + rs / 2.0f, ry - c.d(6.0f));
        r.pushAlpha(in);
        r.pushTransform(c.d(10.0f) * (1.0f - in), 0.0f, 1.0f);
        float room = rx - left - c.d(10.0f);
        r.text(r.ellipsize(m.getName().toString(), room, c.d(21.0f), 1), left, y + c.d(19.0f), c.d(21.0f), 1, HookUiController.TEXT);
        String text = m.getDescription() == null ? "" : m.getDescription().toString();
        float hy = y + c.d(51.0f);
        for (String l : HookUiController.wrap(r, text, w - pad * 2, c.d(12.0f))) {
            r.text(l, left, hy, c.d(12.0f), 0, HookUiController.SUB);
            hy += c.d(17.0f);
        }
        hy += c.d(9.0f);
        r.rect(left, hy, w - pad * 2, line(c), UiRenderer.white(0.07f));
        hy += c.d(6.0f);

        List<Object> rows = new ArrayList<>();
        for (Setting s : m.getSettings()) if (s instanceof BindSetting k && k.isModuleKey()) {
            rows.add(k);
            break;
        }
        List<Object> items = new ArrayList<>();
        for (Setting s : m.getSettings()) if (hook.module.setting.SettingVisibility.visible(s)) items.add(s);
        List<Object> groups = SettingTiles.arrange(m, items, o -> false);
        for (Object o : groups) if (o instanceof SettingTiles.Group g) {
            if (g.fold() != null) rows.add(g);
            else {
                if (g.title() != null && groups.size() > 1) rows.add(g.title());
                rows.addAll(g.list());
            }
        }
        float iw = w - pad * 2, vh = y + h - c.d(8.0f) - hy, total = c.d(10.0f);
        for (Object o : rows) total += this.height(r, o, iw);
        rect[0] = left;
        rect[1] = hy;
        rect[2] = iw;
        rect[3] = vh;
        float max = Math.max(0.0f, total - vh), at = c.scroll(scroll, max), ry2 = hy - at;
        r.pushClip(left - c.d(8.0f), hy, iw + c.d(16.0f), vh);
        c.hitClip = new float[]{left - c.d(8.0f), hy, iw + c.d(16.0f), vh};
        boolean ready = live && in > 0.9f;
        for (Object o : rows) {
            float rh = this.height(r, o, iw);
            if (ry2 + rh > hy - c.d(20.0f) && ry2 < hy + vh + c.d(20.0f)) this.row(r, m, o, left, ry2, iw, rh, ready);
            ry2 += rh;
        }
        c.hitClip = null;
        r.popClip();
        r.popTransform();
        r.popAlpha();
        c.scrollbar(r, x + w - c.d(9.0f), hy, vh, at, max, total, scroll);
        if (live) {
            c.hit(right - tw, ty, tw, th, b -> c.toggleBot(m));
            c.hit(rx, ry, rs, rs, b -> c.reset(m));
        }
        return max;
    }

    private final Map<Setting, SettingTiles.Group> alone = new java.util.WeakHashMap<>();

    private SettingTiles.Group tile(Setting s) {
        return this.alone.computeIfAbsent(s, k -> new SettingTiles.Group(null, List.of(k), null, 0));
    }

    private static boolean simple(Object o) {
        return o instanceof BooleanSetting || o instanceof NumberSetting || o instanceof ModeSetting<?> || o instanceof ChoiceSetting || o instanceof BindSetting || o instanceof ButtonSetting;
    }

    private float height(UiRenderer r, Object o, float w) {
        HookUiController c = this.c;
        if (o instanceof String) return c.d(38.0f);
        if (o instanceof SettingTiles.Group g) return c.tiles().height(r, g, w) + c.d(8.0f);
        if (o instanceof NumberSetting) return c.d(56.0f);
        return simple(o) ? c.d(38.0f) : c.tiles().height(r, this.tile((Setting) o), w) + c.d(8.0f);
    }

    private void row(UiRenderer r, Module m, Object o, float x, float y, float w, float h, boolean live) {
        HookUiController c = this.c;
        if (o instanceof String t) {
            r.text(t, x, y + c.d(17.0f), c.d(12.0f), 1, UiPalette.accent(0.95f));
            float tw = r.textWidth(t, c.d(12.0f), 1) + c.d(10.0f);
            r.rect(x + tw, y + c.d(24.0f), w - tw, line(c), UiRenderer.white(0.05f));
            return;
        }
        if (o instanceof SettingTiles.Group g) {
            c.tiles().draw(r, m, g, x, y + c.d(8.0f), w, live);
            return;
        }
        Setting st = (Setting) o;
        if (!simple(o)) {
            c.tiles().draw(r, m, this.tile(st), x, y + c.d(4.0f), w, live);
            return;
        }
        String key = "room:" + System.identityHashCode(st), name = o instanceof BindSetting k && k.isModuleKey() ? "Keybind" : SettingTiles.nameOf(st);
        c.tiles().spots.put(st, new float[]{x, y, w, h});
        boolean hot = live && c.hot(x - c.d(8.0f), y, w + c.d(16.0f), h);
        float a = c.an(key + ":h", hot ? 1.0f : 0.0f, 16.0f), mid = y + (st instanceof NumberSetting ? c.d(18.0f) : h / 2.0f);
        if (a > 0.01f) r.round(x - c.d(8.0f), y + c.d(1.0f), w + c.d(16.0f), h - c.d(2.0f), c.d(10.0f), UiRenderer.white(0.03f * a));
        c.flash(r, st, x - c.d(8.0f), y, w + c.d(16.0f), h);
        if (hot) c.explain(r, st, x, y, w, h);
        boolean moved = HookUiController.resettable(st) && HookUiController.changed(st);
        if (live && HookUiController.resettable(st)) c.hit(x - c.d(8.0f), y, w + c.d(16.0f), h, b -> { if (b == 1) c.resetTile(st); });
        float right = x + w, room = st instanceof ModeSetting<?> || st instanceof ChoiceSetting ? w - c.d(182.0f) : w - c.d(60.0f);
        float nw = r.text(r.ellipsize(name, room, c.d(13.5f), 1), x, mid - c.d(8.0f), c.d(13.5f), 1, UiEasing.mix(UiRenderer.white(0.82f), HookUiController.TEXT, a));
        float ch = c.an(key + ":c", moved ? 1.0f : 0.0f, 12.0f);
        if (ch > 0.01f) r.circle(x + nw + c.d(9.0f), mid, c.d(2.4f) * ch, UiPalette.accent(0.9f));
        if (st instanceof BooleanSetting b) {
            float s = c.d(22.0f), bx = right - s, by = mid - s / 2.0f, on = c.an(key + ":on", b.getValue() ? 1.0f : 0.0f, 16.0f);
            r.round(bx, by, s, s, c.d(7.0f), UiEasing.mix(UiRenderer.white(0.06f + 0.05f * a), UiPalette.accent(1.0f), on));
            if (on < 0.98f) r.outline(bx, by, s, s, c.d(7.0f), line(c), UiRenderer.white((0.14f + 0.12f * a) * (1.0f - on)));
            if (on > 0.02f) {
                float i = c.d(14.0f) * (0.6f + 0.4f * on);
                r.icon(UiIcon.CHECK, bx + (s - i) / 2.0f, by + (s - i) / 2.0f, i, HookUiController.INK & 0xFFFFFF | Math.round(255 * on) << 24);
            }
            if (live) c.hit(x - c.d(8.0f), y, w + c.d(16.0f), h, k -> {
                if (k == 1) {
                    c.resetTile(st);
                    return;
                }
                b.toggle();
                UiAudio.play(b.getValue() ? UiAudio.Cue.ON : UiAudio.Cue.OFF);
            });
        } else if (st instanceof NumberSetting n) {
            double span = n.getMax() - n.getMin();
            float pw = c.d(54.0f), ph = c.d(24.0f), sw = w - pw - c.d(20.0f), line = y + c.d(41.0f);
            String v = HookUiController.format(n.getValue(), n.getFormat());
            c.slider(r, n, x + c.d(2.0f), line, sw, c.an(key + ":v", span <= 0 ? 0.0f : (float) ((n.getValue() - n.getMin()) / span), 22.0f), -1.0f, c.sliding == n ? 1.0f : a);
            r.round(right - pw, line - ph / 2.0f, pw, ph, c.d(8.0f), UiRenderer.white(0.06f + 0.03f * a));
            r.textCentered(r.ellipsize(v, pw - c.d(8.0f), c.d(12.0f), 1), right - pw / 2.0f, line - c.d(7.0f), c.d(12.0f), 1, HookUiController.TEXT);
            if (live) c.hit(x - c.d(4.0f), y + c.d(28.0f), sw + c.d(12.0f), h - c.d(28.0f), k -> {
                if (k == 1) c.resetTile(st);
                else c.beginSlide(n, 0);
            });
        } else if (st instanceof ModeSetting<?> || st instanceof ChoiceSetting) {
            this.pick(r, st, key, right, mid, a, live);
        } else if (st instanceof BindSetting q) {
            c.tiles().key(r, q, m, right, mid, c.listening == q, live);
        } else if (st instanceof ButtonSetting q) {
            float press = c.an(key + ":press", 0.0f, 9.0f), i = c.d(16.0f);
            if (press > 0.01f) r.round(x - c.d(8.0f), y, w + c.d(16.0f), h, c.d(10.0f), UiPalette.accent(0.25f * press));
            r.icon(UiIcon.CHEVRON_RIGHT, right - i - c.d(3.0f) + c.d(2.0f) * a, mid - i / 2.0f, i, UiEasing.mix(UiRenderer.white(0.45f), UiPalette.accent(1.0f), a));
            if (live) c.hit(x - c.d(8.0f), y, w + c.d(16.0f), h, k -> {
                c.anims.put(key + ":press", new float[]{1.0f});
                UiAudio.play(UiAudio.Cue.CONFIRM);
                q.run();
            });
        }
    }

    /** The choice with an arrow on each side. */
    private void pick(UiRenderer r, Setting st, String key, float right, float mid, float a, boolean live) {
        HookUiController c = this.c;
        List<String> l = new ArrayList<>();
        if (st instanceof ModeSetting<?> m) for (Object o : m.getPossibleValues()) l.add(HookUiController.prettyEnum(String.valueOf(o)));
        else l.addAll(((ChoiceSetting) st).getModes());
        if (l.isEmpty()) return;
        int now = st instanceof ModeSetting<?> m ? m.getModeIndex() : ((ChoiceSetting) st).getIndex(), n = l.size();
        IntConsumer set = i -> {
            int v = Math.floorMod(i, n);
            if (st instanceof ModeSetting<?> m) m.setModeIndex(v);
            else ((ChoiceSetting) st).setIndex(v);
            c.anims.put(key + ":go", new float[]{i > now ? 1.0f : -1.0f});
            UiAudio.play(UiAudio.Cue.TICK);
        };
        float w = c.d(172.0f), h = c.d(29.0f), x = right - w, y = mid - h / 2.0f, ar = c.d(30.0f), i = c.d(14.0f), go = c.an(key + ":go", 0.0f, 16.0f);
        boolean lh = live && c.hot(x, y, w / 2.0f, h), rh = live && c.hot(x + w / 2.0f, y, w / 2.0f, h);
        float la = c.an(key + ":l", lh ? 1.0f : 0.0f, 16.0f), ra = c.an(key + ":r", rh ? 1.0f : 0.0f, 16.0f);
        r.round(x, y, w, h, c.d(9.0f), UiRenderer.white(0.055f + 0.025f * a));
        r.icon(UiIcon.CHEVRON_LEFT, x + (ar - i) / 2.0f - c.d(1.5f) * la, mid - i / 2.0f, i, UiEasing.mix(UiRenderer.white(0.5f), UiPalette.accent(1.0f), la));
        r.icon(UiIcon.CHEVRON_RIGHT, x + w - (ar + i) / 2.0f + c.d(1.5f) * ra, mid - i / 2.0f, i, UiEasing.mix(UiRenderer.white(0.5f), UiPalette.accent(1.0f), ra));
        r.pushAlpha(1.0f - Math.abs(go));
        r.textCentered(r.ellipsize(l.get(Math.max(0, Math.min(n - 1, now))), w - ar * 2, c.d(12.5f), 1), x + w / 2.0f + c.d(14.0f) * go, mid - c.d(7.5f), c.d(12.5f), 1, HookUiController.TEXT);
        r.popAlpha();
        if (!live) return;
        c.hit(x, y, w / 2.0f, h, k -> { if (k == 1) c.resetTile(st); else set.accept(now - 1); });
        c.hit(x + w / 2.0f, y, w / 2.0f, h, k -> { if (k == 1) c.resetTile(st); else set.accept(now + 1); });
    }
}
