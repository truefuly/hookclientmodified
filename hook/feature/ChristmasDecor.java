package hook.feature;

import java.util.Random;

/**
 * Decorations of the limited "Merry Christmas" theme: snow falling over the menu, a soft snowdrift along the bottom,
 * snow caps and twinkling fairy lights on the panels and a little Christmas tree next to the logo. Everything is
 * scaled by the theme amount (0..1), so it fades in and out with theme switches.
 */
final class ChristmasDecor {
    private static final int FLAKES = 110;
    private final float[][] flakes = new float[FLAKES][6];
    private final Random rnd = new Random(1225);
    private boolean seeded;

    /** Light colours along the wire: red, gold, green, ice blue. */
    private static final int[][] BULBS = {{255, 76, 76}, {255, 205, 90}, {80, 220, 120}, {120, 190, 255}};

    /** December or the first days of January: the limited window in which the theme is offered. */
    static boolean season() {
        java.time.LocalDate d = java.time.LocalDate.now();
        return d.getMonthValue() == 12 || d.getMonthValue() == 1 && d.getDayOfMonth() <= 6;
    }

    private void seed() {
        for (float[] f : this.flakes) {
            f[0] = this.rnd.nextFloat();
            f[1] = this.rnd.nextFloat();
            f[2] = 0.5f + this.rnd.nextFloat() * 1.8f;         // size
            f[3] = 0.025f + this.rnd.nextFloat() * 0.05f;       // fall speed (screens per second)
            f[4] = this.rnd.nextFloat() * 100f;                 // phase
            f[5] = 0.35f + this.rnd.nextFloat() * 0.65f;        // brightness (depth)
        }
        this.seeded = true;
    }

    /** Snowfall and the drift, drawn behind the panels. */
    void background(UiRenderer ui, int sw, int sh, float time, float dt, float amount, float u) {
        if (amount <= 0.003f) return;
        if (!this.seeded) seed();
        ui.pushAlpha(amount);
        // a cold blue glow from the top, like a winter night
        ui.glow(sw * 0.5f, -sh * 0.15f, Math.max(sw, sh) * 0.7f, UiRenderer.argb(0.07f, 150, 190, 255));
        for (float[] f : this.flakes) {
            f[1] += f[3] * f[5] * dt;
            f[0] += (float) Math.sin(time * 0.6f + f[4]) * 0.012f * dt;
            if (f[1] > 1.04f) {
                f[1] = -0.04f;
                f[0] = this.rnd.nextFloat();
            }
            if (f[0] < -0.03f) f[0] = 1.03f;
            else if (f[0] > 1.03f) f[0] = -0.03f;
            float x = f[0] * sw, y = f[1] * sh, r = f[2] * Math.max(1f, u * 1.4f);
            ui.glow(x, y, r * 4.5f, UiRenderer.white(0.05f * f[5]));
            ui.circle(x, y, r, UiRenderer.white(0.55f * f[5]));
        }
        // the drift: soft white hills along the bottom of the screen
        float base = sh - 18 * u;
        ui.gradient(0, base - 30 * u, sw, 30 * u, UiRenderer.white(0f), UiRenderer.white(0.05f));
        for (int i = 0; i < 9; i++) {
            float cx = sw * (i / 8f) + (float) Math.sin(i * 2.3) * 40 * u;
            float rr = (70 + 40 * (float) Math.abs(Math.sin(i * 1.7))) * u;
            ui.glow(cx, base + rr * 0.5f, rr * 1.4f, UiRenderer.white(0.06f));
        }
        ui.rect(0, base + 8 * u, sw, sh - base, UiRenderer.white(0.05f));
        ui.popAlpha();
    }

    /** Snow on top of a panel and a string of twinkling lights hanging just below its top edge. */
    void panel(UiRenderer ui, float x, float y, float w, float h, float r, float u, float time, float amount, float seed) {
        if (amount <= 0.003f) return;
        ui.pushAlpha(amount);
        // snow caps: a few soft lumps sitting on the top edge
        int lumps = Math.max(3, Math.round(w / (46 * u)));
        for (int i = 0; i < lumps; i++) {
            float t = (i + 0.5f) / lumps;
            float lw = (26 + 18 * (float) Math.abs(Math.sin(i * 1.9 + seed))) * u;
            float lx = x + r * 0.6f + (w - r * 1.2f) * t - lw / 2;
            float lh = (6 + 3 * (float) Math.abs(Math.cos(i * 2.7 + seed))) * u;
            lx = Math.max(x + r * 0.5f, Math.min(x + w - r * 0.5f - lw, lx));
            ui.round(lx, y - lh * 0.55f, lw, lh, lh / 2, UiRenderer.argb(0.92f, 245, 248, 255));
            ui.rect(lx + lw * 0.2f, y - lh * 0.55f + Math.max(1f, u), lw * 0.6f, Math.max(1f, u), UiRenderer.white(0.9f));
        }
        // the wire: drooping arcs between hooks, with a bulb in each arc
        int hooks = Math.max(3, Math.round(w / (64 * u)));
        float seg = (w - 2 * r) / hooks;
        float wy = y + 7 * u;
        for (int i = 0; i < hooks; i++) {
            float x0 = x + r + seg * i;
            int steps = 14;
            for (int k = 0; k < steps; k++) {
                float a = k / (float) steps, b = (k + 1) / (float) steps;
                float ya = wy + 4 * u * (float) Math.sin(Math.PI * a), yb = wy + 4 * u * (float) Math.sin(Math.PI * b);
                float xa = x0 + seg * a;
                ui.rect(xa, Math.min(ya, yb), seg / steps + 0.5f, Math.max(1f, u * 0.9f) + Math.abs(yb - ya), UiRenderer.argb(0.5f, 30, 40, 34));
            }
            int[] c = BULBS[(i + (int) (seed * 7)) % BULBS.length];
            float tw = 0.55f + 0.45f * (float) Math.sin(time * (1.6f + (i % 3) * 0.5f) + i * 1.7f + seed);
            float bx = x0 + seg / 2, by = wy + 4 * u + 3.5f * u;
            ui.glow(bx, by, 11 * u, UiRenderer.argb(0.22f * tw, c[0], c[1], c[2]));
            ui.rect(bx - 1.2f * u, by - 3.6f * u, 2.4f * u, 1.6f * u, UiRenderer.argb(0.9f, 70, 74, 70));
            ui.round(bx - 2.4f * u, by - 2.2f * u, 4.8f * u, 6f * u, 2.4f * u, UiRenderer.argb(0.65f + 0.35f * tw, c[0], c[1], c[2]));
            ui.circle(bx - 0.8f * u, by - 0.4f * u, 0.9f * u, UiRenderer.white(0.6f * tw));
        }
        ui.popAlpha();
    }

    /** A small Christmas tree with a glowing star (next to the logo). */
    static void tree(UiRenderer ui, float x, float y, float size, float time, float amount) {
        if (amount <= 0.003f) return;
        ui.pushAlpha(amount);
        float cx = x + size / 2;
        int green = UiRenderer.argb(1f, 46, 160, 92), dark = UiRenderer.argb(1f, 30, 118, 66);
        float[][] tiers = {{0.38f, 0.30f}, {0.62f, 0.52f}, {0.86f, 0.74f}};
        for (float[] t : tiers) {
            float tw = size * t[0], ty = y + size * t[1] - size * 0.2f;
            ui.round(cx - tw / 2, ty, tw, size * 0.22f, size * 0.11f, dark);
            ui.round(cx - tw / 2 + size * 0.03f, ty, tw - size * 0.06f, size * 0.17f, size * 0.085f, green);
        }
        ui.rect(cx - size * 0.06f, y + size * 0.76f, size * 0.12f, size * 0.16f, UiRenderer.argb(1f, 120, 80, 50));
        // baubles
        int[][] cols = {{255, 76, 76}, {255, 205, 90}, {120, 190, 255}};
        float[][] at = {{-0.16f, 0.38f}, {0.14f, 0.55f}, {-0.05f, 0.62f}, {0.2f, 0.36f}, {-0.24f, 0.6f}};
        for (int i = 0; i < at.length; i++) {
            int[] c = cols[i % cols.length];
            float tw = 0.6f + 0.4f * (float) Math.sin(time * 2.2f + i * 1.3f);
            ui.circle(cx + at[i][0] * size, y + at[i][1] * size, size * 0.045f, UiRenderer.argb(0.7f + 0.3f * tw, c[0], c[1], c[2]));
        }
        float st = 0.7f + 0.3f * (float) Math.sin(time * 3f);
        ui.glow(cx, y + size * 0.06f, size * 0.32f, UiRenderer.argb(0.3f * st, 255, 215, 110));
        ui.circle(cx, y + size * 0.06f, size * 0.07f, UiRenderer.argb(1f, 255, 220, 120));
        ui.popAlpha();
    }

    /** Tile preview: a few snowflakes and a tiny light string over the theme's preview card. */
    static void preview(UiRenderer ui, float x, float y, float w, float h, float u, float time) {
        Random r = new Random(7);
        for (int i = 0; i < 16; i++) {
            float fx = x + r.nextFloat() * w, fy = y + ((r.nextFloat() + time * (0.04f + r.nextFloat() * 0.05f)) % 1f) * h;
            ui.circle(fx, fy, (0.6f + r.nextFloat()) * Math.max(1f, u), UiRenderer.white(0.7f));
        }
        for (int i = 0; i < 5; i++) {
            int[] c = BULBS[i % BULBS.length];
            float tw = 0.6f + 0.4f * (float) Math.sin(time * 2f + i * 1.4f);
            float bx = x + w * (0.12f + i * 0.19f), by = y + 6 * u + 2 * u * (float) Math.sin(i * 1.3);
            ui.glow(bx, by, 6 * u, UiRenderer.argb(0.25f * tw, c[0], c[1], c[2]));
            ui.circle(bx, by, 1.8f * u, UiRenderer.argb(0.95f, c[0], c[1], c[2]));
        }
    }
}
