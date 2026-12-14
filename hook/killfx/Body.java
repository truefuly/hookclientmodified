package hook.killfx;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.class_10192;
import net.minecraft.class_1299;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_1799;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_742;
import net.minecraft.class_7920;
import net.minecraft.class_8685;
import net.minecraft.class_9282;
import net.minecraft.class_9334;

/**
 * A player as a puppet: the real skin and armour on a body with elbows and knees that can take any pose.
 * Feet at 0,0,0, looking towards +Z, one block is one unit.
 */
final class Body {
    private static final float D = (float) Math.PI / 180f, PX = 0.9375f / 16f;
    static final int NONE = 0, HEADBAND = 1, PARTY_HAT = 2, BLINDFOLD = 3, SPACE_HELMET = 4;

    private static final Studio.Style PLAIN = new Studio.Style();

    class_2960 skin;
    boolean slim, legacy;
    float texH = 64f;
    /** Armour pictures: helmet, chest, legs, boots (null = not worn) and their dye. */
    final class_2960[] armor = new class_2960[4];
    final int[] dye = {0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF};
    int gear;
    String name = "";
    /** Cross eyes. */
    boolean dizzy;
    boolean bat;
    float time;

    static Body of(class_1309 who) {
        Body b = new Body();
        b.name = who.method_5477().getString();
        if (who instanceof class_742 p) {
            class_8685 s = p.method_52814();
            b.skin = s.comp_1626().comp_3627();
            b.slim = s.comp_1629() == class_7920.field_41122;
        } else {
            class_1299<?> type = who.method_5864();
            b.legacy = true;
            if (type == class_1299.field_6051) b.skin = mc("zombie/zombie");
            else if (type == class_1299.field_6071) b.skin = mc("zombie/husk");
            else if (type == class_1299.field_6123) b.skin = mc("zombie/drowned");
            else {
                b.skin = class_2960.method_60655("hook", "textures/killfx/dummy.png");
                b.legacy = false;
            }
        }
        class_1304[] slots = {class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166};
        for (int i = 0; i < 4; i++) {
            try {
                class_1799 item = who.method_6118(slots[i]);
                class_10192 eq = item.method_7960() ? null : (class_10192) item.method_58694(class_9334.field_54196);
                if (eq == null || eq.comp_3174() != slots[i] || eq.comp_3176().isEmpty()) continue;
                class_2960 id = eq.comp_3176().get().method_29177();
                if (id.method_12832().equals("elytra")) continue;
                class_2960 tex = class_2960.method_60655(id.method_12836(), "textures/entity/equipment/" + (i == 2 ? "humanoid_leggings/" : "humanoid/") + id.method_12832() + ".png");
                if (class_310.method_1551().method_1478().method_14486(tex).isEmpty()) continue;
                b.armor[i] = tex;
                if (id.method_12832().equals("leather")) b.dye[i] = class_9282.method_57470(item, 0xA06540) & 0xFFFFFF;
            } catch (Throwable ignored) {
                // unknown armour: the body just goes without it
            }
        }
        return b;
    }

    private static class_2960 mc(String name) {
        return class_2960.method_60655("minecraft", "textures/entity/" + name + ".png");
    }

    Body copy() {
        Body b = new Body();
        b.skin = skin;
        b.name = name;
        b.slim = slim;
        b.legacy = legacy;
        b.texH = texH;
        System.arraycopy(armor, 0, b.armor, 0, 4);
        System.arraycopy(dye, 0, b.dye, 0, 4);
        return b;
    }

    /** The same person without armour. */
    Body bare() {
        Body b = copy();
        java.util.Arrays.fill(b.armor, null);
        return b;
    }

    // ------------------------------------------------------------------ poses

    /** head p y r, torso p y r, right arm p y r elbow, left arm p y r elbow, right leg p y r knee, left leg p y r knee, hip height in px */
    static final int SIZE = 23;
    private static final Map<String, float[]> PARSED = new HashMap<>();

    /**
     * Pose from text, in degrees: "h 10 0 0; t 20 0 0; ra 90 0 0 30; la ...; rl ...; ll ...; y -3". Missing parts hang straight.
     * Head and torso: forward, turn, tilt. Arms: raise forward, turn inwards, spread out, bend the elbow. Legs: kick forward, turn, spread, bend the knee.
     */
    static float[] pose(String text) {
        return PARSED.computeIfAbsent(text, k -> {
            float[] p = new float[SIZE];
            for (String part : k.split(";")) {
                String[] w = part.trim().split("\\s+");
                if (w[0].isEmpty()) continue;
                int at = switch (w[0]) {
                    case "h" -> 0;
                    case "t" -> 3;
                    case "ra" -> 6;
                    case "la" -> 10;
                    case "rl" -> 14;
                    case "ll" -> 18;
                    case "y" -> 22;
                    default -> throw new IllegalArgumentException(k);
                };
                for (int i = 1; i < w.length; i++) p[at + i - 1] = Float.parseFloat(w[i]);
            }
            return p;
        });
    }

    static float[] mix(float[] a, float[] b, float k) {
        if (k <= 0f) return a;
        float[] o = new float[SIZE];
        for (int i = 0; i < SIZE; i++) o[i] = a[i] + (b[i] - a[i]) * k;
        return o;
    }

    /** Poses on a time line; in between they blend, quick at first (snappy) or evenly. */
    static final class Track {
        private final java.util.List<Object[]> keys = new java.util.ArrayList<>();

        /** Reaches this pose at the given time, starting to move {@code lead} seconds before. */
        Track to(float time, float lead, String pose) {
            keys.add(new Object[]{time, lead, pose(pose)});
            return this;
        }

        float[] get(float t) {
            float[] cur = (float[]) keys.get(0)[2];
            for (int i = 1; i < keys.size(); i++) {
                float at = (float) keys.get(i)[0], lead = (float) keys.get(i)[1];
                if (t < at - lead) break;
                cur = mix(cur, (float[]) keys.get(i)[2], Scene.out3(Scene.seg(t, at - lead, at)));
            }
            return cur;
        }
    }

    /** Arms and legs flailing in the air. */
    static float[] flail(float t, float amount) {
        float[] p = new float[SIZE];
        float a = amount;
        p[0] = -12 * a + 18 * a * Scene.sin(t * 9f);
        p[1] = 25 * a * Scene.sin(t * 7.3f);
        p[3] = 10 * a * Scene.sin(t * 6f);
        p[6] = 150 * a + 50 * a * Scene.sin(t * 13f);
        p[8] = 25 * a + 15 * a * Scene.cos(t * 11f);
        p[9] = 30 * a + 30 * a * Scene.sin(t * 15f);
        p[10] = 150 * a + 50 * a * Scene.sin(t * 13f + 2.4f);
        p[12] = 25 * a + 15 * a * Scene.cos(t * 12f + 1f);
        p[13] = 30 * a + 30 * a * Scene.sin(t * 14f + 1f);
        p[14] = 45 * a * Scene.sin(t * 12f);
        p[16] = 10 * a;
        p[17] = 35 * a + 30 * a * Scene.sin(t * 12f + 1f);
        p[18] = 45 * a * Scene.sin(t * 12f + 3.1f);
        p[20] = 10 * a;
        p[21] = 35 * a + 30 * a * Scene.sin(t * 12f + 4.1f);
        return p;
    }

    // ------------------------------------------------------------------ drawing

    private Fx f;

    void draw(Fx f, float[] p) {
        this.f = f;
        f.push();
        f.m.scale(PX).translate(0f, p[22], 0f);
        leg(p, 14, -1f);
        leg(p, 18, 1f);
        // everything above the hip turns with the torso
        f.m.translate(0f, 12f, 0f).rotateY(p[4] * D).rotateX(p[3] * D).rotateZ(p[5] * D);
        part(skin, 0xFFFFFF, 16, 16, 8, 12, 4, -4f, 0f, -2f, 0f, 0, 12, false);
        if (!legacy) part(skin, 0xFFFFFF, 16, 32, 8, 12, 4, -4f, 0f, -2f, 0.25f, 0, 12, false);
        if (armor[2] != null) wear(2, 16, 16, 8, 12, 4, -4f, 0f, -2f, 0.45f, 0, 12, false);
        if (armor[1] != null) wear(1, 16, 16, 8, 12, 4, -4f, 0f, -2f, 0.95f, 0, 12, false);
        // after-images are only the see-through skin
        if (gear == HEADBAND && f.ghost > 0.99f) {
            f.box(-4.3f, 0.2f, -2.35f, 4.3f, 2.1f, 2.35f, 0x15151A);
            f.box(-1.1f, 0f, 2.3f, 1.1f, 2.3f, 2.9f, 0x1E1E25);
            f.push();
            f.m.translate(-0.7f, 1f, 2.6f).rotateZ(-0.25f).rotateX(-0.15f + 0.2f * Scene.sin(time * 7f));
            f.box(-0.7f, -5f, -0.12f, 0.7f, 0f, 0.12f, 0x15151A);
            f.pop();
        }
        arm(p, 6, -1f);
        arm(p, 10, 1f);
        f.push();
        f.m.translate(0f, 12f, 0f).rotateY(p[1] * D).rotateX(p[0] * D).rotateZ(p[2] * D);
        head();
        f.pop();
        f.pop();
    }

    /** Only the head, its neck at 0,0,0. */
    void drawHead(Fx f) {
        this.f = f;
        f.push();
        f.m.scale(PX);
        head();
        f.pop();
    }

    private void head() {
        part(skin, 0xFFFFFF, 0, 0, 8, 8, 8, -4f, 0f, -4f, 0f, 0, 8, false);
        part(skin, 0xFFFFFF, 32, 0, 8, 8, 8, -4f, 0f, -4f, 0.5f, 0, 8, false);
        if (armor[0] != null) wear(0, 0, 0, 8, 8, 8, -4f, 0f, -4f, 1f, 0, 8, false);
        float front = armor[0] != null ? 5.1f : 4.6f;
        if (f.ghost < 0.99f) return;
        if (dizzy) {
            for (int e = -1; e <= 1; e += 2) {
                f.box(e * 2f - 1.5f, 2.2f, front - 0.2f, e * 2f + 1.5f, 5.2f, front, 0xFFFFFF, 0f, 0.4f);
                for (int d = -1; d <= 1; d += 2) f.bar(e * 2f - 1.1f, 3.7f - 1.1f * d, front + 0.1f, e * 2f + 1.1f, 3.7f + 1.1f * d, front + 0.1f, 0.28f, 0x101014, 0f, 0f);
            }
            // tongue out
            f.box(-0.2f, -0.6f, front - 0.4f, 1.4f, 1.2f, front + 0.25f, 0xE8607A);
        }
        switch (gear) {
            case HEADBAND -> {
                float w = armor[0] != null ? 5.2f : 4.75f;
                f.box(-w, 4.9f, -w, w, 6.6f, w, 0xD4202A, 0.1f, 0.15f);
                f.box(-0.9f, 5.1f, w, 0.9f, 6.4f, w + 0.15f, 0xFFF2D0, 0f, 0.3f);
                for (int k = 0; k < 2; k++) {
                    f.push();
                    f.m.translate(k == 0 ? -0.7f : 0.7f, 5.7f, -w).rotateY((k == 0 ? 0.3f : -0.35f) + 0.15f * Scene.sin(time * 5f + k));
                    // ribbon in four waving pieces
                    for (int i = 0; i < 4; i++) {
                        f.m.rotateX((i == 0 ? -0.55f : -0.12f) + 0.32f * Scene.sin(time * 9f - i * 1.1f + k * 1.7f));
                        f.box(-0.75f, -0.1f, -2.4f, 0.75f, 0.1f, 0.1f, 0xC01822, 0.1f, 0.15f);
                        f.m.translate(0f, 0f, -2.3f);
                    }
                    f.pop();
                }
            }
            case PARTY_HAT, BLINDFOLD -> {
                if (gear == BLINDFOLD) {
                    f.box(-4.8f, 2.6f, -4.8f, 4.8f, 5.2f, 4.8f, 0xF4F0E4);
                    f.box(-0.9f, 2.9f, -5.8f, 0.9f, 4.7f, -4.7f, 0xE4DECB);
                }
                f.push();
                f.m.translate(0f, armor[0] != null ? 8.9f : 8.3f, 0f).rotateZ(0.12f);
                if (f.models) {
                    f.m.scale(7.4f);
                    f.model(Scene.piece("party.hat"), PLAIN);
                    f.pop();
                    return;
                }
                f.lathe(new float[]{0f, 3f, 0.2f}, new float[]{0f, 0f, 6.6f}, 18, (i, j) -> Fx.hue((j / 3) / 6f, 0.72f, 1f), 0.25f, 0.15f);
                f.ball(0f, 6.8f, 0f, 0.95f, 0xFFF04A, 6, 0.2f, 0.4f);
                f.pop();
            }
            case SPACE_HELMET -> {
                if (f.models) {
                    f.model(Scene.piece("party.helm"), PLAIN);
                    f.model(Scene.piece("party.visor"), PLAIN);
                    return;
                }
                f.box(-5.4f, -1.2f, -5.4f, 5.4f, 0.4f, 5.4f, 0xE8ECF2, 0.6f, 0f);
                f.box(-5.9f, 1.5f, -1.6f, -5.1f, 5f, 1.6f, 0xD8382C, 0.5f, 0f);
                f.box(5.1f, 1.5f, -1.6f, 5.9f, 5f, 1.6f, 0xD8382C, 0.5f, 0f);
                f.bar(5.5f, 4.5f, 0f, 5.5f, 9.5f, 0f, 0.18f, 0xB8BEC8, 0.6f, 0f);
                f.ball(5.5f, 9.9f, 0f, 0.6f, 0xFF3B30, 4, 0.4f, 0.7f);
                glassBall(5.9f, 4.2f);
            }
            default -> {
            }
        }
    }

    private void glassBall(float r, float y) {
        int seg = 18, rings = 8;
        for (int i = 0; i < rings; i++) {
            float a0 = -1.0f + i * 2.57f / rings, a1 = -1.0f + (i + 1) * 2.57f / rings;
            for (int j = 0; j < seg; j++) {
                float b0 = j * Scene.TAU / seg, b1 = (j + 1) * Scene.TAU / seg;
                float c0 = Scene.cos(a0) * r, c1 = Scene.cos(a1) * r, y0 = y + Scene.sin(a0) * r, y1 = y + Scene.sin(a1) * r;
                int shine = Fx.a(0.13f + (i > 5 && j > 9 && j < 13 ? 0.45f : 0f), 0xCFEBFF);
                f.sheet(false, new float[]{Scene.cos(b0) * c0, y0, Scene.sin(b0) * c0, Scene.cos(b1) * c0, y0, Scene.sin(b1) * c0, Scene.cos(b1) * c1, y1, Scene.sin(b1) * c1, Scene.cos(b0) * c1, y1, Scene.sin(b0) * c1},
                    Fx.WHITE, shine, shine, true);
            }
        }
    }

    /** side -1 = right arm (at -X), 1 = left arm. */
    private void arm(float[] p, int i, float side) {
        int w = slim ? 3 : 4;
        boolean right = side < 0f, mirror = !right && legacy;
        f.push();
        f.m.translate(side * 5f, 10f, 0f).rotateY(-side * p[i + 1] * D).rotateX(-p[i] * D).rotateZ(side * p[i + 2] * D);
        float x = right ? 1f - w : -1f;
        int u = right || legacy ? 40 : 32, v = right || legacy ? 16 : 48, ou = right ? 40 : 48, ov = right ? 32 : 48;
        for (int half = 0; half < 2; half++) {
            if (half == 1) {
                // the forearm hangs on the elbow
                f.m.translate(0f, -4f, 0f).rotateX(-p[i + 3] * D).translate(0f, 4f, 0f);
            }
            int from = half == 0 ? 0 : 5, to = half == 0 ? 7 : 12;
            float in = half == 0 ? 0f : -0.02f;
            part(skin, 0xFFFFFF, u, v, w, 12, 4, x, -10f, -2f, in, from, to, mirror);
            if (!legacy) part(skin, 0xFFFFFF, ou, ov, w, 12, 4, x, -10f, -2f, 0.25f + in, from, to, false);
            if (armor[1] != null) wear(1, 40, 16, 4, 12, 4, right ? -3f : -1f, -10f, -2f, 0.9f + in, from, to, !right);
        }
        if (bat && right && f.ghost > 0.99f) {
            f.push();
            f.m.translate(x + w / 2f, -9f, 0f).rotateX(Scene.PI / 2f);
            if (f.models) {
                f.m.translate(0f, -4f, 0f).scale(34f, 27f, 34f);
                f.model(Scene.piece("party.bat"), PLAIN);
            } else
            f.lathe(new float[]{0f, 0.95f, 0.95f, 0.55f, 0.6f, 1.25f, 1.75f, 1.8f, 1.2f, 0f}, new float[]{-4f, -4f, -3.2f, -2.8f, 3f, 10f, 17f, 20.5f, 21.8f, 22f}, 14,
                (a, j) -> a >= 2 && a <= 3 ? ((j + a) & 1) == 0 ? 0xD4202A : 0xF4F0E4 : a == 5 ? 0xB97A3C : 0xCB8B48, 0.35f, 0f);
            f.pop();
        }
        f.pop();
    }

    private void leg(float[] p, int i, float side) {
        boolean right = side < 0f, mirror = !right && legacy;
        f.push();
        f.m.translate(side * 1.95f, 12f, 0f).rotateY(-side * p[i + 1] * D).rotateX(-p[i] * D).rotateZ(side * p[i + 2] * D);
        int u = right || legacy ? 0 : 16, v = right || legacy ? 16 : 48, ou = 0, ov = right ? 32 : 48;
        for (int half = 0; half < 2; half++) {
            if (half == 1) f.m.translate(0f, -6f, 0f).rotateX(p[i + 3] * D).translate(0f, 6f, 0f);
            int from = half == 0 ? 0 : 5, to = half == 0 ? 7 : 12;
            float in = half == 0 ? 0f : -0.02f;
            part(skin, 0xFFFFFF, u, v, 4, 12, 4, -2f, -12f, -2f, in, from, to, mirror);
            if (!legacy) part(skin, 0xFFFFFF, ou, ov, 4, 12, 4, -2f, -12f, -2f, 0.25f + in, from, to, false);
            if (armor[2] != null) wear(2, 0, 16, 4, 12, 4, -2f, -12f, -2f, 0.4f + in, from, to, !right);
            if (armor[3] != null) wear(3, 0, 16, 4, 12, 4, -2f, -12f, -2f, 0.9f + in, from, to, !right);
        }
        f.pop();
    }

    private void wear(int slot, int u, int v, int w, int h, int d, float x, float y, float z, float grow, int from, int to, boolean mirror) {
        float old = texH;
        texH = 32f;
        part(armor[slot], dye[slot], u, v, w, h, d, x, y, z, grow, from, to, mirror);
        texH = old;
    }

    /** Width, height, depth and place of every box in px, and where its picture starts: skin, second layer, armour. */
    private record Part(int w, int h, int d, float x, float y, float z, int u, int v, int ou, int ov, int au, int av, boolean flip, int... slots) {
    }

    private Part[] parts() {
        int a = slim ? 3 : 4;
        boolean l = legacy;
        return new Part[]{
            new Part(8, 8, 8, -4f, 24f, -4f, 0, 0, 32, 0, 0, 0, false, 0),
            new Part(8, 12, 4, -4f, 12f, -2f, 16, 16, 16, 32, 16, 16, false, 1, 2),
            new Part(a, 12, 4, -4f - a, 12f, -2f, 40, 16, 40, 32, 40, 16, false, 1),
            new Part(a, 12, 4, 4f, 12f, -2f, l ? 40 : 32, l ? 16 : 48, 48, 48, 40, 16, true, 1),
            new Part(4, 12, 4, -4f, 0f, -2f, 0, 16, 0, 32, 0, 16, false, 2, 3),
            new Part(4, 12, 4, 0f, 0f, -2f, l ? 0 : 16, l ? 16 : 48, 0, 48, 0, 16, true, 2, 3)};
    }

    /** A brick of the standing body: middle and half size in blocks, and how to draw it around 0,0,0. */
    final class Brick {
        float x, y, z, hx, hy, hz;
        private Part p;
        private float[] lo, hi;

        void draw(Fx f) {
            Body.this.f = f;
            f.push();
            f.m.scale(PX);
            slice(skin, 0xFFFFFF, p.u, p.v, texH, 0f, p.flip && legacy, true);
            if (!legacy) slice(skin, 0xFFFFFF, p.ou, p.ov, 64f, 0.25f, false, false);
            for (int s : p.slots) if (armor[s] != null) slice(armor[s], dye[s], p.au, p.av, 32f, s == 2 ? 0.4f : 0.9f, p.flip, false);
            // the round stud, in the colour of the brick
            float r = 1.15f, h = 0.75f, top = hy / PX, u = tone(0), v = tone(1);
            for (int i = 0; i < 10; i++) {
                float a = i * Scene.TAU / 10f, b = (i + 1) * Scene.TAU / 10f, ax = Scene.cos(a) * r, az = Scene.sin(a) * r, bx = Scene.cos(b) * r, bz = Scene.sin(b) * r;
                f.face(skin, 0xFFFFFF, new float[]{bx, top + h, bz, ax, top + h, az, ax, top, az, bx, top, bz}, u, v, u, v);
                f.face(skin, 0xFFFFFF, new float[]{0f, top + h, 0f, ax, top + h, az, bx, top + h, bz, 0f, top + h, 0f}, u, v, u, v);
            }
            f.pop();
        }

        private float tone(int axis) {
            float mx = (lo[0] + hi[0]) / 2f, my = p.h - (lo[1] + hi[1]) / 2f;
            return axis == 0 ? (p.u + p.d + (float) Math.floor(mx) + 0.5f) / 64f : (p.v + p.d + (float) Math.floor(my) + 0.5f) / texH;
        }

        private void slice(class_2960 tex, int tint, int u, int v, float th, float grow, boolean mirror, boolean solid) {
            boolean l = lo[0] <= 0f, r = hi[0] >= p.w, b = lo[1] <= 0f, t = hi[1] >= p.h, k = lo[2] <= 0f, n = hi[2] >= p.d;
            float mx = (lo[0] + hi[0]) / 2f, my = (lo[1] + hi[1]) / 2f, mz = (lo[2] + hi[2]) / 2f;
            float x0 = lo[0] - mx - (l ? grow : 0f), x1 = hi[0] - mx + (r ? grow : 0f), y0 = lo[1] - my - (b ? grow : 0f), y1 = hi[1] - my + (t ? grow : 0f), z0 = lo[2] - mz - (k ? grow : 0f), z1 = hi[2] - mz + (n ? grow : 0f);
            float w = p.w, h = p.h, d = p.d, va = (v + d + h - hi[1]) / th, vb = (v + d + h - lo[1]) / th, tw = 64f, cu = tone(0), cv = tone(1);
            float a0 = mirror ? w - lo[0] : lo[0], a1 = mirror ? w - hi[0] : hi[0];
            // front, back, right (-x), left (+x), top, bottom
            if (n) f.face(tex, tint, new float[]{x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1}, (u + d + a0) / tw, va, (u + d + a1) / tw, vb);
            else if (solid) f.face(tex, tint, new float[]{x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1}, cu, cv, cu, cv);
            if (k) f.face(tex, tint, new float[]{x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0}, (u + 2 * d + w + w - a1) / tw, va, (u + 2 * d + w + w - a0) / tw, vb);
            else if (solid) f.face(tex, tint, new float[]{x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0}, cu, cv, cu, cv);
            float rs = mirror ? u + d + w : u, ls = mirror ? u : u + d + w;
            if (l) f.face(tex, tint, new float[]{x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0}, (mirror ? rs + d - lo[2] : rs + lo[2]) / tw, va, (mirror ? rs + d - hi[2] : rs + hi[2]) / tw, vb);
            else if (solid) f.face(tex, tint, new float[]{x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0}, cu, cv, cu, cv);
            if (r) f.face(tex, tint, new float[]{x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1}, (mirror ? ls + hi[2] : ls + d - hi[2]) / tw, va, (mirror ? ls + lo[2] : ls + d - lo[2]) / tw, vb);
            else if (solid) f.face(tex, tint, new float[]{x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1}, cu, cv, cu, cv);
            if (t) f.face(tex, tint, new float[]{x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1}, (u + d + a0) / tw, (v + lo[2]) / th, (u + d + a1) / tw, (v + hi[2]) / th);
            else if (solid) f.face(tex, tint, new float[]{x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1}, cu, cv, cu, cv);
            if (b) f.face(tex, tint, new float[]{x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0}, (u + d + w + a0) / tw, (v + hi[2]) / th, (u + d + w + a1) / tw, (v + lo[2]) / th);
            else if (solid) f.face(tex, tint, new float[]{x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0}, cu, cv, cu, cv);
        }
    }

    /** The standing body cut into bricks of about 4 x 3 x 4 px, from the feet up. */
    java.util.List<Brick> bricks() {
        java.util.List<Brick> out = new java.util.ArrayList<>();
        for (Part p : parts()) {
            int nx = p.w > 4 ? 2 : 1, ny = p.h == 8 ? 3 : 4, nz = p.d > 4 ? 2 : 1;
            for (int j = 0; j < ny; j++) for (int i = 0; i < nx; i++) for (int k = 0; k < nz; k++) {
                Brick b = new Brick();
                b.p = p;
                b.lo = new float[]{i * p.w / (float) nx, j * p.h / (float) ny, k * p.d / (float) nz};
                b.hi = new float[]{(i + 1) * p.w / (float) nx, (j + 1) * p.h / (float) ny, (k + 1) * p.d / (float) nz};
                b.x = (p.x + (b.lo[0] + b.hi[0]) / 2f) * PX;
                b.y = (p.y + (b.lo[1] + b.hi[1]) / 2f) * PX;
                b.z = (p.z + (b.lo[2] + b.hi[2]) / 2f) * PX;
                b.hx = (b.hi[0] - b.lo[0]) / 2f * PX;
                b.hy = (b.hi[1] - b.lo[1]) / 2f * PX;
                b.hz = (b.hi[2] - b.lo[2]) / 2f * PX;
                out.add(b);
            }
        }
        return out;
    }

    /** A box of the skin layout; from..to cuts a slice out of its height (in px from the top). */
    private void part(class_2960 tex, int tint, int u, int v, int w, int h, int d, float x, float y, float z, float grow, int from, int to, boolean mirror) {
        float x0 = x - grow, x1 = x + w + grow, z0 = z - grow, z1 = z + d + grow;
        float y1 = y + h - from + (from == 0 ? grow : 0f), y0 = y + h - to - (to == h ? grow : 0f);
        float tw = 64f, va = (v + d + from) / texH, vb = (v + d + to) / texH;
        side(tex, tint, new float[]{x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1}, (u + d) / tw, va, (u + d + w) / tw, vb, mirror);
        side(tex, tint, new float[]{x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0}, (u + 2 * d + w) / tw, va, (u + 2 * d + 2 * w) / tw, vb, mirror);
        float[] r = {u / tw, (u + d) / tw}, l = {(u + d + w) / tw, (u + 2 * d + w) / tw};
        if (mirror) {
            float[] s = r;
            r = l;
            l = s;
        }
        side(tex, tint, new float[]{x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0}, r[0], va, r[1], vb, mirror);
        side(tex, tint, new float[]{x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1}, l[0], va, l[1], vb, mirror);
        if (from == 0) side(tex, tint, new float[]{x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1}, (u + d) / tw, v / texH, (u + d + w) / tw, (v + d) / texH, mirror);
        if (to == h) side(tex, tint, new float[]{x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0}, (u + d + w) / tw, v / texH, (u + d + 2 * w) / tw, (v + d) / texH, mirror);
    }

    private void side(class_2960 tex, int tint, float[] c, float u0, float v0, float u1, float v1, boolean mirror) {
        if (mirror) f.face(tex, tint, c, u1, v0, u0, v1);
        else f.face(tex, tint, c, u0, v0, u1, v1);
    }
}
