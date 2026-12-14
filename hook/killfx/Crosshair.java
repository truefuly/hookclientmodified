package hook.killfx;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_310;
import net.minecraft.class_332;

/** Draws crosshairs pixel by pixel at the real screen size, so they are sharp at every GUI scale. */
public final class Crosshair {
    public enum Style { CROSS, CROSS_DOT, DOT, CIRCLE, CIRCLE_DOT, T_SHAPE, DIAGONAL, ARROW, CORNERS }

    /** Row of equal pixels: from x to x, y, how solid, and whether it belongs to the dark outline. */
    public record Run(int x0, int x1, int y, int alpha, boolean outline) {
    }

    private record Key(Style style, int size, int gap, int thick, boolean outline) {
    }

    private static final Map<Key, List<Run>> CACHE = new HashMap<>();

    private Crosshair() {
    }

    private static boolean inside(Key k, float x, float y) {
        float h = k.thick / 2f, r = k.gap + k.size, ax = Math.abs(x), ay = Math.abs(y);
        return switch (k.style) {
            case CROSS -> ax <= h && ay >= k.gap && ay <= r || ay <= h && ax >= k.gap && ax <= r;
            case CROSS_DOT -> ax <= h && ay <= h || ax <= h && ay >= k.gap + h && ay <= r + h || ay <= h && ax >= k.gap + h && ax <= r + h;
            case DOT -> x * x + y * y <= (h + k.size * 0.25f) * (h + k.size * 0.25f);
            case CIRCLE -> ring(x, y, r, h);
            case CIRCLE_DOT -> ring(x, y, r, h) || x * x + y * y <= (h + 0.35f) * (h + 0.35f);
            case T_SHAPE -> ax <= h && y >= k.gap && y <= r || ay <= h && ax >= k.gap && ax <= r;
            case DIAGONAL -> {
                float u = Math.abs(x + y) * 0.70710677f, v = Math.abs(x - y) * 0.70710677f;
                yield u <= h && v >= k.gap && v <= r || v <= h && u >= k.gap && u <= r;
            }
            case ARROW -> {
                // two legs going down from the middle
                float t = Math.max(0f, Math.min(r, (ax + y) * 0.5f)), dx = ax - t, dy = y - t;
                yield dx * dx + dy * dy <= h * h;
            }
            case CORNERS -> Math.max(ax, ay) <= r && Math.max(ax, ay) >= r - k.thick && Math.min(ax, ay) >= r - Math.max(k.thick + 1f, k.size * 0.8f);
        };
    }

    private static boolean ring(float x, float y, float r, float h) {
        float d = (float) Math.sqrt(x * x + y * y);
        return Math.abs(d - r) <= h;
    }

    public static List<Run> runs(Style style, int size, int gap, int thick, boolean outline) {
        Key k = new Key(style, size, gap, thick, outline);
        List<Run> done = CACHE.get(k);
        if (done != null) return done;
        if (CACHE.size() > 300) CACHE.clear();
        int reach = size + gap + thick + 3, n = reach * 2 + 1;
        float off = thick % 2 == 0 ? 0f : 0.5f;
        float[] full = new float[n * n];
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            int c = 0;
            for (int s = 0; s < 16; s++) if (inside(k, x - reach + (s % 4 + 0.5f) / 4f - off, y - reach + (s / 4 + 0.5f) / 4f - off)) c++;
            full[y * n + x] = c / 16f;
        }
        List<Run> out = new ArrayList<>();
        if (outline) {
            float[] dark = new float[n * n];
            for (int y = 1; y < n - 1; y++) for (int x = 1; x < n - 1; x++) {
                float m = 0f;
                for (int d = 0; d < 9; d++) m = Math.max(m, full[(y + d / 3 - 1) * n + x + d % 3 - 1]);
                dark[y * n + x] = m * 0.62f;
            }
            collect(out, dark, n, reach, true);
        }
        collect(out, full, n, reach, false);
        CACHE.put(k, out);
        return out;
    }

    private static void collect(List<Run> out, float[] map, int n, int reach, boolean outline) {
        for (int y = 0; y < n; y++) for (int x = 0; x < n; ) {
            int a = Math.round(map[y * n + x] * 255f), from = x++;
            while (x < n && Math.round(map[y * n + x] * 255f) == a) x++;
            if (a > 3) out.add(new Run(from - reach, x - reach, y - reach, a, outline));
        }
    }

    // ------------------------------------------------------------------ in the game

    private static float spread, spreadBefore, hit, hitBefore;

    /** Wider while you move or swing; redder while you aim at someone. */
    static void tick(VisualsModule v) {
        class_310 mc = class_310.method_1551();
        var me = mc.field_1724;
        spreadBefore = spread;
        hitBefore = hit;
        double dx = me.method_23317() - me.field_6014, dz = me.method_23321() - me.field_5969;
        float want = (float) Math.min(1.0, Math.sqrt(dx * dx + dz * dz) * 2.6) * 0.65f + (me.method_24828() ? 0f : 0.35f);
        spread += (want - spread) * 0.45f;
        class_1297 aim = mc.field_1692;
        hit += ((aim instanceof class_1309 l && !l.method_29504() ? 1f : 0f) - hit) * 0.6f;
    }

    static void draw(class_332 ctx, VisualsModule v) {
        class_310 mc = class_310.method_1551();
        float tick = mc.method_61966().method_60637(true), open = v.crossDynamic.getValue() ? spreadBefore + (spread - spreadBefore) * tick : 0f, red = v.crossTarget.getValue() ? hitBefore + (hit - hitBefore) * tick : 0f;
        int w = mc.method_22683().method_4489(), h = mc.method_22683().method_4506(), k = Math.max(1, Math.round(h / 1080f));
        // as big as the normal crosshair, so nobody has to search for it
        float big = Math.max(1f, h / 1080f) * 1.5f;
        float scale = 1f / mc.method_22683().method_4495();
        int rgb = Fx.mix(v.crossColor.getArgb(), v.crossTargetColor.getArgb(), red) & 0xFFFFFF;
        var pose = ctx.method_51448();
        pose.pushMatrix();
        pose.scale(scale, scale);
        int cx = w / 2, cy = h / 2, size = Math.round(v.crossSize.getIntValue() * big), gap = Math.round((v.crossGap.getIntValue() + open * 5f) * big), thick = Math.max(1, Math.round(v.crossThick.getIntValue() * big));
        for (Run r : runs((Style) v.crossStyle.getValue(), size, gap, thick, v.crossOutline.getValue()))
            ctx.method_25294(cx + r.x0, cy + r.y, cx + r.x1, cy + r.y + 1, r.alpha << 24 | (r.outline ? 0x08080A : rgb));
        float ready = v.crossCooldown.getValue() ? mc.field_1724.method_7261(tick) : 1f;
        if (ready < 0.999f) {
            int half = 11 * k, top = cy + size + gap + thick + 5 * k, tall = 2 * k;
            ctx.method_25294(cx - half - 1, top - 1, cx + half + 1, top + tall + 1, 0x70080810);
            ctx.method_25294(cx - half, top, cx - half + Math.round(half * 2 * ready), top + tall, 0xFF000000 | rgb);
        }
        pose.popMatrix();
    }
}
