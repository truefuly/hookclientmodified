package hook.feature;

import java.util.Random;

/**
 * The limited "Merry Christmas" theme: a snowy village at night under northern lights behind the menu (its tree, windows
 * and lamps glow, smoke rises, snow falls, Santa flies by now and then), snow with icicles on every panel, fairy
 * lights, a fir branch with a bow and a Santa hat on the logo. The pictures are our own (textures/gui/christmas).
 * Everything is scaled by the theme amount (0..1), so it fades in and out with theme switches.
 */
final class ChristmasDecor {
    private static final int FLAKES = 130, CRYSTALS = 16;
    private final float[][] flakes = new float[FLAKES + CRYSTALS][8];
    private final Random rnd = new Random(1225);
    private boolean seeded;
    private float shown, sleigh = 0.0f, nextSleigh = 6.0f;

    /** Size of the scene picture and where its lights are. */
    private static final float SW = 1920f, SH = 1080f;
    private static final int[][] TREE = {{1619, 590}, {1606, 630}, {1659, 641}, {1606, 684}, {1656, 688}, {1578, 719}, {1623, 731}, {1668, 728}, {1568, 764}, {1613, 776},
            {1652, 775}, {1697, 769}, {1569, 811}, {1613, 818}, {1656, 821}, {1696, 814}, {1548, 851}, {1592, 861}, {1632, 867}, {1679, 863}, {1720, 858}, {1551, 901},
            {1593, 906}, {1635, 909}, {1678, 909}, {1719, 903}, {1525, 940}, {1563, 947}, {1608, 952}, {1650, 956}, {1688, 953}, {1730, 948}};
    private static final int[][] WINDOWS = {{249, 953, 60}, {353, 953, 60}, {299, 882, 46}, {640, 838, 26}, {682, 838, 26}, {924, 842, 26}, {966, 842, 26}, {1044, 854, 24}, {1087, 854, 24}, {783, 823, 24}, {822, 823, 24}, {548, 832, 90}};
    /** Chimneys: x, y, size. */
    private static final float[][] SMOKE = {{344, 816, 1f}, {965, 781, 0.45f}, {677, 779, 0.45f}};

    /** Light colours: gold, red, green, ice blue. */
    private static final int[][] BULBS = {{255, 207, 112}, {255, 95, 95}, {111, 220, 140}, {114, 183, 255}};
    /** The bulbs on the pictures of the main panel and the sidebar (units from the panel's corner, colour). */
    private static final float[][] MAIN = {{49.5f, 14f, 0}, {88.5f, 13.6f, 1}, {127.5f, 12.4f, 2}, {166.5f, 14f, 3}, {205.5f, 13.6f, 0}, {244.5f, 12.4f, 1}, {283.5f, 14f, 2}, {322.5f, 13.5f, 3},
            {361.5f, 12.5f, 0}, {400.5f, 14f, 1}, {439.5f, 13.5f, 2}, {478.5f, 12.5f, 3}, {517.5f, 13.9f, 0}, {556.5f, 13.5f, 1}, {595.5f, 12.5f, 2}, {634.5f, 13.9f, 3}};
    private static final float[][] SIDE = {{111.5f, 14f, 0}, {142.5f, 13.6f, 1}, {173.5f, 12.4f, 2}, {204.5f, 14f, 3}};

    /** December or the first days of January: the limited window in which the theme is offered. */
    static boolean season() {
        java.time.LocalDate d = java.time.LocalDate.now();
        return d.getMonthValue() == 12 || d.getMonthValue() == 1 && d.getDayOfMonth() <= 6;
    }

    private void seed() {
        for (int i = 0; i < this.flakes.length; i++) {
            float[] f = this.flakes[i];
            float depth = this.rnd.nextFloat();                 // 0 = far away, 1 = close
            f[0] = this.rnd.nextFloat();
            f[1] = this.rnd.nextFloat();
            f[2] = i < FLAKES ? 0.7f + depth * depth * 2.1f : 7f + depth * 9f;
            f[3] = 0.022f + depth * 0.06f;                      // fall speed (screens per second)
            f[4] = this.rnd.nextFloat() * 100f;                 // phase
            f[5] = 0.3f + depth * 0.6f;                         // brightness
            f[6] = 0.5f + this.rnd.nextFloat() * 0.9f;          // sway speed
            f[7] = this.rnd.nextInt(4);
        }
        this.seeded = true;
    }

    /** The village with its lights and the snowfall, drawn behind the panels. */
    void background(UiRenderer ui, int sw, int sh, float time, float dt, float amount, float u) {
        if (amount <= 0.003f) return;
        if (!this.seeded) seed();
        UiTextureData scene = UiImageCache.art("christmas/scene.jpg", 0, 0);
        this.shown = scene == null ? 0f : Math.min(1f, this.shown + dt / 0.35f);
        float over = sh * 0.04f; // the menu may shake a little: no empty border
        float s = Math.max((sw + 2 * over) / SW, (sh + over) / SH);
        float ox = (sw - SW * s) / 2f, oy = sh + over * 0.5f - SH * s; // the snow always sits at the bottom
        ui.pushAlpha(amount * this.shown);
        if (scene != null) {
            ui.texture(scene, ox, oy, SW * s, SH * s, -1);
            life(ui, ox, oy, s, time, dt);
        }
        ui.popAlpha();
        ui.pushAlpha(amount);
        // the wind: slow gusts that push all flakes the same way
        float wind = (float) (Math.sin(time * 0.13) * 0.6 + Math.sin(time * 0.31 + 1.2) * 0.4) * 0.022f;
        UiTextureData crystals = UiImageCache.art("christmas/flakes.png", 0, 0);
        for (int i = 0; i < this.flakes.length; i++) {
            float[] f = this.flakes[i];
            boolean crystal = i >= FLAKES;
            f[1] += f[3] * (crystal ? 0.55f : 1f) * dt;
            f[0] += (wind * (0.4f + f[5]) + (float) Math.sin(time * f[6] + f[4]) * 0.011f) * dt;
            if (f[1] > 1.04f) {
                f[1] = -0.04f;
                f[0] = this.rnd.nextFloat();
            }
            if (f[0] < -0.03f) f[0] = 1.03f;
            else if (f[0] > 1.03f) f[0] = -0.03f;
            float x = f[0] * sw, y = f[1] * sh, r = f[2] * Math.max(0.8f, u * 1.25f);
            if (!crystal) {
                if (f[5] > 0.6f) ui.glow(x, y, r * 3.6f, UiRenderer.white(0.10f * f[5]));
                ui.circle(x, y, r, UiRenderer.white(0.8f * f[5]));
            } else if (crystals != null) {
                // it turns in the wind: the width swings like a spinning coin
                float turn = 0.55f + 0.45f * Math.abs((float) Math.cos(time * 0.5f * f[6] + f[4]));
                ui.textureRegion(crystals, x - r * turn, y - r, 2 * r * turn, 2 * r, 128 * (int) f[7], 0, 128, 128, UiRenderer.white(0.5f * f[5]));
            }
        }
        ui.popAlpha();
    }

    /** Everything that moves in the scene. */
    private void life(UiRenderer ui, float ox, float oy, float s, float time, float dt) {
        // northern lights breathe
        float b = 0.5f + 0.5f * (float) Math.sin(time * 0.23f), b2 = 0.5f + 0.5f * (float) Math.sin(time * 0.17f + 2f);
        ui.glow(ox + (560 + 120 * b2) * s, oy + 300 * s, 420 * s, UiRenderer.argb(0.07f * b, 70, 240, 180));
        ui.glow(ox + (1240 - 140 * b) * s, oy + 260 * s, 440 * s, UiRenderer.argb(0.07f * b2, 90, 190, 255));
        ui.glow(ox + 900 * s, oy + 130 * s, 460 * s, UiRenderer.argb(0.05f * (1 - b), 150, 90, 255));
        sleigh(ui, ox, oy, s, dt);
        for (float[] c : SMOKE) for (int k = 0; k < 9; k++) {
            float t = (time * 0.055f + k / 9f) % 1f, a = (float) Math.sin(Math.PI * Math.min(1f, t * 1.15f)) * 0.10f;
            ui.glow(ox + (c[0] + ((float) Math.sin(t * 5f + time * 0.3f) * 14f + t * 60f) * c[2]) * s, oy + (c[1] - t * 190f * c[2]) * s, (12f + t * 40f) * c[2] * s, UiRenderer.argb(a, 190, 205, 232));
        }
        for (int i = 0; i < WINDOWS.length; i++) {
            int[] w = WINDOWS[i];
            float f = 0.72f + 0.16f * (float) Math.sin(time * 3.1f + i * 2.2f) + 0.12f * (float) Math.sin(time * 7.3f + i * 5f); // candle light
            ui.glow(ox + w[0] * s, oy + w[1] * s, w[2] * 1.5f * s, UiRenderer.argb(0.20f * f, 255, 180, 90));
        }
        for (int i = 0; i < TREE.length; i++) {
            float tw = (float) Math.pow(0.5 + 0.5 * Math.sin(time * (1.1 + i % 5 * 0.23) + i * 2.4), 2.0);
            int[] c = BULBS[i % BULBS.length];
            ui.glow(ox + TREE[i][0] * s, oy + TREE[i][1] * s, 26 * s, UiRenderer.argb(0.6f * tw, c[0], c[1], c[2]));
            ui.circle(ox + TREE[i][0] * s, oy + TREE[i][1] * s, 2.6f * s, UiRenderer.argb(0.85f * tw, 255, 246, 226));
        }
        float st = 0.65f + 0.35f * (float) Math.sin(time * 1.7f);
        ui.glow(ox + 1640 * s, oy + 512 * s, 130 * s, UiRenderer.argb(0.30f * st, 255, 222, 140));
    }

    /** Santa crosses the sky about once a minute, past the moon, with a trail of stardust. */
    private void sleigh(UiRenderer ui, float ox, float oy, float s, float dt) {
        this.nextSleigh -= dt;
        if (this.nextSleigh > 0f) return;
        UiTextureData tex = UiImageCache.art("christmas/sleigh.png", 0, 0);
        if (tex == null) return;
        this.sleigh += dt / 17f;
        if (this.sleigh >= 1f) {
            this.sleigh = 0f;
            this.nextSleigh = 45f + this.rnd.nextFloat() * 30f;
            return;
        }
        float w = 190f, h = w * 160f / 720f;
        for (int k = 34; k >= 0; k--) {
            float t = this.sleigh - k * 0.0042f, a = 1f - k / 35f;
            if (k > 0) {
                float tw = 0.5f + 0.5f * (float) Math.sin(this.sleigh * 260f + k * 2.1f);
                float px = ox + (sleighX(t) - w * 0.36f) * s, py = oy + (sleighY(t) + h * 0.28f + (float) Math.sin(k * 3.7f) * 7f + k * 0.35f) * s;
                ui.circle(px, py, (0.7f + 1.1f * tw) * a * s * 1.3f, UiRenderer.argb(0.75f * a * a * tw, 255, 226, 150));
                continue;
            }
            ui.glow(ox + sleighX(t) * s, oy + sleighY(t) * s, w * 0.7f * s, UiRenderer.argb(0.10f, 255, 220, 150));
            ui.texture(tex, ox + (sleighX(t) - w / 2) * s, oy + (sleighY(t) - h / 2) * s, w * s, h * s, -1);
        }
    }

    private static float sleighX(float t) {
        return -240f + t * (SW + 480f);
    }

    private static float sleighY(float t) {
        return 330f - 175f * t + (float) Math.sin(t * 16f) * 9f;
    }

    /** Snow, icicles and lights on the top edge of a panel (x, y = its corner, w = its width in menu units). */
    void panel(UiRenderer ui, String kind, float x, float y, float w, float u, float time, float amount) {
        if (amount <= 0.003f) return;
        float sc = ui.scale();
        int pw = Math.round((w + 80) * u * sc), ph = Math.round(130 * u * sc);
        UiTextureData tex = UiImageCache.art("christmas/cap_" + kind + ".png", pw, ph);
        if (tex == null) return;
        ui.pushAlpha(amount);
        ui.texture(tex, x - 40 * u, y - 60 * u, pw / sc, ph / sc, -1);
        float[][] bulbs = kind.equals("main") ? MAIN : kind.equals("side") ? SIDE : null;
        if (bulbs != null) for (int i = 0; i < bulbs.length; i++) {
            float[] b = bulbs[i];
            int[] c = BULBS[(int) b[2]];
            // a slow wave of light runs along the string
            float tw = 0.35f + 0.65f * (float) Math.pow(0.5 + 0.5 * Math.sin(time * 1.5 - i * 0.8), 1.6);
            ui.glow(x + b[0] * u, y + b[1] * u, 17 * u, UiRenderer.argb(0.42f * tw, c[0], c[1], c[2]));
            ui.glow(x + b[0] * u, y + b[1] * u, 5.5f * u, UiRenderer.argb(0.55f * tw, 255, 250, 235));
        }
        ui.popAlpha();
    }

    /** A Santa hat on the first letter of the logo (x, y = the text's corner). */
    static void hat(UiRenderer ui, float x, float y, float u, float amount) {
        if (amount <= 0.003f) return;
        int px = Math.max(8, Math.round(25 * u * ui.scale()));
        UiTextureData tex = UiImageCache.art("christmas/hat.png", px, px);
        if (tex == null) return;
        ui.pushAlpha(amount);
        ui.texture(tex, x - 9.5f * u, y - 18.5f * u, 25 * u, 25 * u, -1);
        ui.popAlpha();
    }

    /** Tile preview: the tree and the village under the stars with falling snow. */
    static void preview(UiRenderer ui, float x, float y, float w, float h, float u, float time) {
        UiTextureData scene = UiImageCache.art("christmas/scene.jpg", 960, 540);
        if (scene != null) {
            int rw = 620, rh = Math.min(300, Math.round(rw * h / w));
            ui.textureRegion(scene, x, y, w, h, 330, 436 - rh, rw, rh, -1);
        }
        Random r = new Random(7);
        for (int i = 0; i < 18; i++) {
            float fx = x + r.nextFloat() * w, fy = y + ((r.nextFloat() + time * (0.04f + r.nextFloat() * 0.05f)) % 1f) * h;
            ui.circle(fx, fy, (0.5f + r.nextFloat() * 0.9f) * Math.max(1f, u), UiRenderer.white(0.75f));
        }
    }
}
