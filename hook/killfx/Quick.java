package hook.killfx;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.class_2960;
import org.joml.Quaternionf;

/** The short effects: they start at once, stay where the body was and run in real time. */
abstract class Quick extends Scene {
    private static final float[][] EVEN = {{0f, 1f}, {99f, 1f}};

    Quick(Place p, float length) {
        super(p, length);
    }

    @Override
    final float longest() {
        return length;
    }

    @Override
    final float[][] tempo() {
        return EVEN;
    }

    /** A moment after the hit, knees just giving in. */
    static final String HURT = "h -14 6 4; t -6 4 2; ra 18 0 16 14; la 10 0 20 22; rl 6 0 3 8; ll -8 0 4 6";

    static float[] pose(String p) {
        return Body.pose(p);
    }

    // ------------------------------------------------------------------ the body in little pieces

    /** One small piece of the skin that flies on its own. */
    static final class Chip {
        class_2960 tex;
        int tint;
        /** Corners around its middle, and the middle itself. */
        final float[] c = new float[12];
        float x, y, z, hx, hy, hz, vx, vy, vz, wx, wy, wz, size, u0, v0, u1, v1, nx, ny, nz, free = 99f, seed;
        boolean down;
        final Quaternionf q = new Quaternionf();

        void spin(float dt) {
            q.integrate(dt, wx, wy, wz);
        }

        void draw(Fx f, float scale) {
            if (scale <= 0.01f) return;
            f.push();
            f.m.translate(x, y, z).rotate(q).scale(scale);
            f.face(tex, tint, c, u0, v0, u1, v1);
            f.pop();
        }
    }

    /** Cuts everything the body shows into pieces of about this size; triangles look like splinters. */
    final List<Chip> chips(Fx f, Body who, float[] pose, float size, boolean splinters) {
        List<Chip> out = new ArrayList<>();
        if (detail < 0.6f) size *= 1.5f;
        for (Fx.Face a : f.faces(who, pose)) {
            float[] c = a.c();
            float w = (float) Math.sqrt(sq(c[3] - c[0]) + sq(c[4] - c[1]) + sq(c[5] - c[2])), h = (float) Math.sqrt(sq(c[9] - c[0]) + sq(c[10] - c[1]) + sq(c[11] - c[2]));
            int n = Math.max(1, Math.round(w / size)), m = Math.max(1, Math.round(h / size));
            // inner crossings wander a little, so no two splinters are alike
            float[][] px = new float[n + 1][m + 1], py = new float[n + 1][m + 1];
            for (int i = 0; i <= n; i++) for (int j = 0; j <= m; j++) {
                px[i][j] = (i + (splinters && i > 0 && i < n ? rr(-0.38f, 0.38f) : 0f)) / n;
                py[i][j] = (j + (splinters && j > 0 && j < m ? rr(-0.38f, 0.38f) : 0f)) / m;
            }
            for (int i = 0; i < n; i++) for (int j = 0; j < m; j++) {
                float[] u = {px[i][j], px[i + 1][j], px[i + 1][j + 1], px[i][j + 1]}, v = {py[i][j], py[i + 1][j], py[i + 1][j + 1], py[i][j + 1]};
                if (splinters) {
                    out.add(chip(a, new float[]{u[0], u[1], u[2], u[2]}, new float[]{v[0], v[1], v[2], v[2]}));
                    out.add(chip(a, new float[]{u[0], u[0], u[2], u[3]}, new float[]{v[0], v[0], v[2], v[3]}));
                } else out.add(chip(a, u, v));
            }
        }
        return out;
    }

    private static float sq(float v) {
        return v * v;
    }

    private Chip chip(Fx.Face a, float[] u, float[] v) {
        Chip p = new Chip();
        p.tex = a.tex();
        p.tint = a.tint();
        float[] c = a.c();
        float minU = 1f, maxU = 0f, minV = 1f, maxV = 0f;
        for (int i = 0; i < 4; i++) {
            for (int k = 0; k < 3; k++) {
                float top = lerp(c[k], c[3 + k], u[i]), low = lerp(c[9 + k], c[6 + k], u[i]);
                // turned round: the body looks at the one who hit it
                p.c[i * 3 + k] = k == 1 ? lerp(top, low, v[i]) : -lerp(top, low, v[i]);
            }
            minU = Math.min(minU, u[i]);
            maxU = Math.max(maxU, u[i]);
            minV = Math.min(minV, v[i]);
            maxV = Math.max(maxV, v[i]);
        }
        p.u0 = lerp(a.u0(), a.u1(), minU);
        p.u1 = lerp(a.u0(), a.u1(), maxU);
        p.v0 = lerp(a.v0(), a.v1(), minV);
        p.v1 = lerp(a.v0(), a.v1(), maxV);
        for (int i = 0; i < 12; i += 3) {
            p.x += p.c[i] / 4f;
            p.y += p.c[i + 1] / 4f;
            p.z += p.c[i + 2] / 4f;
        }
        for (int i = 0; i < 12; i += 3) {
            p.c[i] -= p.x;
            p.c[i + 1] -= p.y;
            p.c[i + 2] -= p.z;
            p.size = Math.max(p.size, (float) Math.sqrt(sq(p.c[i]) + sq(p.c[i + 1]) + sq(p.c[i + 2])));
        }
        float ax = p.c[6] - p.c[0], ay = p.c[7] - p.c[1], az = p.c[8] - p.c[2], bx = p.c[9] - p.c[3], by = p.c[10] - p.c[4], bz = p.c[11] - p.c[5];
        float nx = az * by - ay * bz, ny = ax * bz - az * bx, nz = ay * bx - ax * by, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-9f;
        p.nx = nx / l;
        p.ny = ny / l;
        p.nz = nz / l;
        p.hx = p.x;
        p.hy = p.y;
        p.hz = p.z;
        p.seed = rnd.nextFloat();
        return p;
    }

    // ------------------------------------------------------------------ toy bricks

    /** The body turns into toy bricks, wobbles, and rattles down into a heap. */
    static final class Bricks extends Quick {
        private static final float SNAP = 0.22f, DROP = 0.62f, SWEEP = 2.75f;

        private static final class Piece {
            Body.Brick b;
            float x, y, z, vx, vy, vz, wx, wy, wz, start, still = -1f, seed;
            final Quaternionf q = new Quaternionf(), from = new Quaternionf(), flat = new Quaternionf();
        }

        private final List<Piece> pieces = new ArrayList<>(), heap = new ArrayList<>();
        private int clicks;

        Bricks(Place p) {
            super(p, 3.3f);
            for (Body.Brick b : victim.bricks()) {
                Piece s = new Piece();
                s.b = b;
                s.x = -b.x;
                s.y = b.y;
                s.z = -b.z;
                s.q.rotateY(PI);
                s.seed = rnd.nextFloat();
                // the legs slip away first, the rest comes down after them
                s.start = DROP + 0.035f * b.y + rr(0f, 0.05f);
                pieces.add(s);
            }
        }

        @Override
        void update(float dt) {
            if (at(0.01f)) real("block.scaffolding.place", 1f, 1.5f, 0f, 1f, 0f);
            if (at(SNAP)) {
                for (int i = 0; i < 3; i++) real("block.scaffolding.place", 0.8f, 1.2f + i * 0.3f, 0f, 0.5f + i * 0.5f, 0f);
                sound("poof", 0.4f, 1.6f, 0f, 1f, 0f);
                part(Fx.FLARE, true).at(0f, 1f, 0f).size(0.5f, 2.2f).life(0.18f).color(0xB0FFFFFF, 0x00FFE27A).fadeIn(0.02f);
            }
            if (at(DROP)) sound("bonk", 0.7f, 1.25f, 0f, 0.5f, 0f);
            for (Piece s : pieces) {
                if (t < s.start) continue;
                if (s.still >= 0f) {
                    float k = smooth(seg(t, s.still, s.still + 0.1f));
                    s.from.slerp(s.flat, k, s.q);
                    continue;
                }
                if (s.vy == 0f) {
                    float a = rr(0f, TAU), v = rr(0.5f, 1.9f);
                    s.vx = cos(a) * v + s.x * 1.6f;
                    s.vz = sin(a) * v + 0.45f;
                    s.vy = rr(-0.4f, 0.9f);
                    s.wx = rr(-7f, 7f);
                    s.wy = rr(-5f, 5f);
                    s.wz = rr(-7f, 7f);
                }
                s.vy -= 19f * dt;
                s.x += s.vx * dt;
                s.y += s.vy * dt;
                s.z += s.vz * dt;
                s.q.integrate(dt, s.wx, s.wy, s.wz);
                float low = ground(s.x, s.z);
                if (low < -5f) continue;
                final float floor = low;
                // a heap, not a tower: only bricks that lie low carry others
                for (Piece o : heap) if (o.y + o.b.hy < floor + 0.36f && Math.abs(o.x - s.x) < o.b.hx + s.b.hx * 0.7f && Math.abs(o.z - s.z) < o.b.hz + s.b.hz * 0.7f) low = Math.max(low, o.y + o.b.hy);
                low += s.b.hy;
                if (s.y > low || s.vy > 0f) continue;
                s.y = low;
                if (s.vy < -2.2f) {
                    if (clicks++ % 2 == 0) real(clicks % 4 == 0 ? "block.scaffolding.place" : "block.scaffolding.hit", Math.min(1f, -s.vy * 0.13f), rr(1.3f, 2f), s.x, 0f, s.z);
                    s.vy *= -0.34f;
                    s.vx *= 0.65f;
                    s.vz *= 0.65f;
                    s.wx = rr(-6f, 6f);
                    s.wz = rr(-6f, 6f);
                } else {
                    s.still = t;
                    s.from.set(s.q);
                    s.flat.identity().rotateY((float) Math.atan2(2f * (s.q.w * s.q.y + s.q.x * s.q.z), 1f - 2f * (s.q.x * s.q.x + s.q.y * s.q.y)));
                    heap.add(s);
                }
            }
            if (at(SWEEP)) {
                sound("poof", 0.8f, 1.3f, 0f, 0.3f, 0f);
                for (Piece s : pieces) if (s.seed < 0.6f) smoke(s.x, s.y, s.z).vel(rr(-0.4f, 0.4f), rr(0.6f, 1.6f), rr(-0.4f, 0.4f)).drag(2f).size(0.14f, 0.4f).life(rr(0.35f, 0.6f)).color(0x90FFFFFF, 0x00FFFFFF);
            }
        }

        @Override
        void draw(Fx f) {
            if (t < SNAP) {
                f.flash = 0.75f * in2(seg(t, 0.02f, SNAP));
                stand(f, victim, 0f, 0f, 0f, PI, Body.mix(pose(HURT), pose(""), smooth(seg(t, 0f, 0.12f))));
                f.flash = 0f;
                return;
            }
            float g = Math.max(-1f, ground(0f, 0f)), pop = 1f + 0.05f * (1f - outBack(seg(t, SNAP, SNAP + 0.22f))), sway = 0.07f * sin((t - SNAP) * 24f) * seg(t, SNAP + 0.1f, DROP);
            f.flash = 0.7f * (1f - seg(t, SNAP, SNAP + 0.14f));
            for (Piece s : pieces) {
                float k = 1f - in2(seg(t, SWEEP + s.seed * 0.25f, SWEEP + 0.2f + s.seed * 0.25f));
                if (k <= 0.01f) continue;
                f.push();
                if (t < s.start) f.m.translate(s.x * pop + sway * s.y * 0.8f, g + s.y * pop, s.z * pop).rotateZ(-sway * 0.7f);
                else f.m.translate(s.x, s.y, s.z);
                f.m.rotate(s.q);
                f.m.scale(k * 0.985f);
                s.b.draw(f);
                f.pop();
            }
            f.flash = 0f;
            float a = 0.5f * seg(t, DROP, DROP + 0.3f) * (1f - seg(t, SWEEP, SWEEP + 0.3f));
            decal(f, false, 0f, 0f, 1.2f, 0f, Fx.SHADOW, Fx.a(a, 0xFFFFFF));
        }
    }

    // ------------------------------------------------------------------ glass

    /** Frozen into glass, three cracks, gone in a thousand splinters. */
    static final class Glass extends Quick {
        private static final float BANG = 0.5f;
        private List<Chip> chips;
        private float tinkle;

        Glass(Place p) {
            super(p, 2.7f);
        }

        @Override
        void update(float dt) {
            if (at(0.01f)) {
                real("block.amethyst_block.chime", 1f, 1.6f, 0f, 1f, 0f);
                real("block.glass.hit", 1f, 0.7f, 0f, 1f, 0f);
            }
            for (int i = 0; i < 3; i++) if (at(0.14f + i * 0.12f)) {
                real("block.glass.hit", 1f, 1f + i * 0.3f, 0f, 1.2f, 0f);
                real("block.calcite.break", 0.6f, 1.6f, 0f, 1.2f, 0f);
                for (int k = burst(7); k > 0; k--) part(Fx.SPARK, true).at(rr(-0.3f, 0.3f), rr(0.5f, 1.6f), rr(-0.25f, 0.25f)).vel(rr(-1.4f, 1.4f), rr(0f, 2f), rr(-1.4f, 0.4f)).fall(6f).size(0.05f, 0.01f).life(0.35f).color(0xFFFFFFFF, 0x80A8E4FF);
            }
            if (at(BANG)) {
                real("block.glass.break", 1f, 0.8f, 0f, 1f, 0f);
                real("block.glass.break", 1f, 1.25f, 0f, 1f, 0f);
                sound("bighit", 0.5f, 1.5f, 0f, 1f, 0f);
                impact(0f, 1.1f, 0f, 0.9f, 0xCFF0FF);
                for (int i = burst(90); i > 0; i--) {
                    float a = rr(0f, TAU), e = rr(-0.5f, 1.3f), v = rr(1f, 7f);
                    part(Fx.SPARK, true).at(0f, rr(0.4f, 1.7f), 0f).vel(cos(a) * cos(e) * v, sin(e) * v, sin(a) * cos(e) * v + 1.2f).drag(1.2f).fall(9f).bounce(0.4f).size(0.045f, 0.015f).flicker(rr(15f, 30f)).life(rr(0.6f, 1.5f)).color(0xFFFFFFFF, 0xB0A8E4FF);
                }
            }
            if (chips == null || t < BANG) return;
            for (Chip c : chips) {
                if (c.down) continue;
                c.vy -= 12.5f * dt;
                c.x += c.vx * dt;
                c.y += c.vy * dt;
                c.z += c.vz * dt;
                c.spin(dt);
                if (c.vy > 0f) continue;
                float g = ground(c.x, c.z) + 0.02f;
                if (c.y > g || g < -5f) continue;
                c.y = g;
                if (c.vy < -3f) {
                    if (t - tinkle > 0.045f) {
                        tinkle = t;
                        real(rnd.nextBoolean() ? "block.glass.hit" : "block.amethyst_cluster.hit", 0.35f, rr(1.5f, 2f), c.x, 0f, c.z);
                    }
                    c.vy *= -0.28f;
                    c.vx *= 0.5f;
                    c.vz *= 0.5f;
                } else {
                    // comes to rest flat on the ground
                    c.down = true;
                    c.q.rotationTo(new org.joml.Vector3f(c.nx, c.ny, c.nz), new org.joml.Vector3f(0f, c.seed > 0.5f ? 1f : -1f, 0f));
                    c.q.rotateLocalY(c.seed * 40f);
                }
            }
        }

        /** White cracks running out from one point, on both sides of the body. */
        private void cracks(Fx f, float x, float y, float size, int seed) {
            Random q = new Random(seed);
            for (int r = 0; r < 7; r++) {
                float a = (r + q.nextFloat() * 0.7f) * TAU / 7f, px = x, py = y, l = size * (0.55f + 0.6f * q.nextFloat());
                for (int n = 0; n < 4; n++) {
                    a += (q.nextFloat() - 0.5f) * 1.1f;
                    float nx = px + cos(a) * l / 4f, ny = py + sin(a) * l / 4f, w = 0.009f - n * 0.0017f;
                    for (int s = -1; s <= 1; s += 2) f.beam(px, py, s * 0.2f, nx, ny, s * 0.2f, w, 0xF0F4FCFF);
                    px = nx;
                    py = ny;
                }
            }
        }

        private void shatter(Fx f) {
            chips = chips(f, victim, pose(HURT), 0.15f, true);
            float g = Math.max(-1f, ground(0f, 0f));
            for (Chip c : chips) {
                // away from the chest, and on in the direction of the blow
                float dx = c.x, dy = c.y - 1.1f, dz = c.z + 0.25f, l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) + 0.12f, v = rr(1.6f, 4.8f) / (0.6f + l);
                c.vx = dx / l * v + rr(-0.7f, 0.7f);
                c.vy = dy / l * v + rr(0.4f, 2.6f);
                c.vz = dz / l * v + rr(0f, 1.4f);
                c.wx = rr(-13f, 13f);
                c.wy = rr(-13f, 13f);
                c.wz = rr(-13f, 13f);
                c.y += g;
            }
        }

        @Override
        void draw(Fx f) {
            f.aura = 0xD2F0FF;
            if (t < BANG) {
                float k = smooth(seg(t, 0f, 0.1f));
                f.auraK = 0.58f * k;
                f.ghost = 1f - 0.22f * k;
                float hum = seg(t, 0.36f, BANG) * 0.012f;
                stand(f, victim, hum * sin(t * 160f), 0f, hum * cos(t * 190f), PI, pose(HURT));
                f.auraK = 0f;
                f.ghost = 1f;
                // a light runs over the glass
                float s = seg(t, 0.03f, 0.34f), y = 1.95f * s;
                for (int i = -1; i <= 1; i += 2) f.sprite(true, 0f, y, i * 0.3f, 0.42f, 0.07f, 0.35f, Fx.GLOW, Fx.a(sin(s * PI), 0xFFFFFF), true);
                for (int i = 0; i < 3; i++) {
                    float c = out3(seg(t, 0.14f + i * 0.12f, 0.2f + i * 0.12f));
                    if (c > 0f) cracks(f, 0.07f * (i - 1), 1.36f - 0.36f * i, (0.26f + 0.12f * i) * c, i * 7 + 3);
                }
                return;
            }
            if (chips == null) shatter(f);
            for (Chip c : chips) {
                float gone = seg(t, 1.9f + c.seed * 0.5f, 2.2f + c.seed * 0.5f);
                if (gone >= 1f) continue;
                // splinters flash when they turn towards the light
                org.joml.Vector3f n = c.q.transform(new org.joml.Vector3f(c.nx, c.ny, c.nz));
                float s = Math.abs(n.x * 0.36f + n.y * 0.84f - n.z * 0.41f);
                s *= s * s;
                s *= s * s;
                f.auraK = 0.3f + 0.65f * s;
                f.ghost = (0.9f - 0.25f * c.seed) * (1f - gone);
                c.draw(f, 0.96f);
                if (s > 0.75f && !c.down) f.glow(c.x, c.y, c.z, 0.16f * s, Fx.a(0.7f * (1f - gone), 0xE8F8FF));
            }
            f.auraK = 0f;
            f.ghost = 1f;
        }
    }

    // ------------------------------------------------------------------ gravestone

    /** The ground takes the body, a gravestone with the name shoots up, candles light, a little ghost waves goodbye. */
    static final class Grave extends Quick {
        private static final float UP = 0.5f, NAME = 0.75f, LIT = 1.05f, SOUL = 1.2f, SINK = 5.1f;
        private static final class_2960 LETTERS = class_2960.method_60655("hook", "textures/killfx/names.png");
        private static final float[] WIDE = {0.20f, 0.21f, 0.31f, 0.52f, 0.46f, 0.62f, 0.52f, 0.16f, 0.27f, 0.26f, 0.30f, 0.44f, 0.19f, 0.28f, 0.19f, 0.28f, 0.49f, 0.28f, 0.43f, 0.42f, 0.50f, 0.42f, 0.46f, 0.45f, 0.47f, 0.46f, 0.19f, 0.19f, 0.44f, 0.44f, 0.44f, 0.42f, 0.75f, 0.55f, 0.56f, 0.52f, 0.59f, 0.48f, 0.46f, 0.56f, 0.59f, 0.23f, 0.39f, 0.53f, 0.44f, 0.69f, 0.59f, 0.61f, 0.52f, 0.61f, 0.53f, 0.46f, 0.45f, 0.56f, 0.54f, 0.84f, 0.52f, 0.48f, 0.48f, 0.27f, 0.28f, 0.27f, 0.43f, 0.36f, 0.43f, 0.44f, 0.50f, 0.42f, 0.50f, 0.45f, 0.27f, 0.51f, 0.50f, 0.22f, 0.23f, 0.48f, 0.22f, 0.76f, 0.50f, 0.47f, 0.50f, 0.50f, 0.31f, 0.38f, 0.30f, 0.49f, 0.43f, 0.67f, 0.42f, 0.43f, 0.39f, 0.28f, 0.23f, 0.28f, 0.44f};
        private static final float ROOM = 0.86f, BIGGEST = 0.21f;
        private static final Studio.Style PLAIN = new Studio.Style();
        private final Studio.Style fire = new Studio.Style();
        private final String name;
        private final Body soul;
        private final float size, width;
        private static final float[][] WICKS = {{-0.66f, 0.43f, 0.2f}, {-0.78f, 0.36f, 0.13f}, {0.68f, 0.42f, 0.16f}, {0.8f, 0.33f, 0.24f}, {0.6f, 0.52f, 0.09f}};

        Grave(Place p) {
            super(p, 5.8f);
            StringBuilder s = new StringBuilder();
            for (char c : victim.name.toCharArray()) if (c >= 32 && c < 127) s.append(c);
            String n = s.toString().trim();
            this.name = n.isEmpty() ? "Unknown" : n.length() > 24 ? n.substring(0, 23) + "." : n;
            float w = 0f;
            for (char c : name.toCharArray()) w += WIDE[c - 32];
            // as big as it can be and still inside the frame
            this.size = Math.min(BIGGEST, ROOM / w);
            this.width = w * size;
            this.soul = victim.bare();
        }

        @Override
        void update(float dt) {
            if (at(0.01f)) real("block.rooted_dirt.break", 1f, 0.7f, 0f, 0f, 0f);
            if (during(0.05f, 0.42f)) for (int i = count(40f, dt); i > 0; i--) {
                float a = rr(0f, TAU);
                bit(soil != null ? Bit.SOIL : Bit.CUBE, cos(a) * 0.4f, 0.1f, sin(a) * 0.4f, cos(a) * rr(0.5f, 1.8f), rr(1.5f, 4f), sin(a) * rr(0.5f, 1.8f), rr(0.06f, 0.13f), groundRgb, rr(0.6f, 1.1f));
            }
            if (at(UP)) {
                sound("bighit", 0.8f, 0.75f, 0f, 0f, 0f);
                sound("rubble", 0.8f, 1.1f, 0f, 0f, 0f);
                real("block.deepslate.place", 1f, 0.6f, 0f, 0.5f, 0f);
                chunks(0f, 0f, 22, 4.2f);
                dustRing(0f, 0f, 16, 3.2f, 0.5f, groundRgb);
                shake(0.35f);
            }
            for (int i = 0; i < name.length(); i++) if (at(NAME + i * 0.03f) && i % 2 == 0) real("block.grindstone.use", 0.18f, 1.9f, 0f, 0.6f, 0f);
            for (int i = 0; i < 5; i++) if (at(LIT + i * 0.07f)) real("item.flintandsteel.use", 0.35f, 1.3f + i * 0.1f, WICKS[i][0], 0.2f, -0.4f);
            if (at(SOUL)) {
                sound("twinkle", 0.45f, 0.8f, 0f, 1.5f, 0f);
                real("particle.soul_escape", 1f, 0.9f, 0f, 1f, 0f);
            }
            if (during(SOUL, SOUL + 2.2f)) for (int i = count(26f, dt); i > 0; i--)
                part(Fx.SPARK, true).at(rr(-0.25f, 0.25f), soulY() + rr(-0.1f, 0.6f), rr(0.1f, 0.4f)).vel(rr(-0.2f, 0.2f), rr(-0.5f, 0f), rr(-0.2f, 0.2f)).size(0.05f, 0.01f).life(rr(0.5f, 1f)).color(0xC0E8FAFF, 0x0090D8FF);
            if (during(0.8f, SINK)) for (int i = count(5f, dt); i > 0; i--)
                part(Fx.SMOKE + rnd.nextInt(4), false).at(rr(-1f, 1f), 0.1f, rr(-1.2f, 0.4f)).vel(rr(-0.15f, 0.15f), 0.05f, rr(-0.15f, 0.15f)).spin(rr(0f, 6f), rr(-0.3f, 0.3f)).size(0.35f, 0.7f).life(rr(1f, 1.8f)).color(0x30DCE8F0, 0x00DCE8F0).lit();
            if (at(SINK)) {
                sound("rubble", 0.5f, 1.2f, 0f, 0f, 0f);
                dustRing(0f, 0f, 10, 1.8f, 0.4f, groundRgb);
            }
        }

        private float soulY() {
            return 0.9f + 1.9f * out3(seg(t, SOUL, SOUL + 2.4f));
        }

        @Override
        void draw(Fx f) {
            float g = Math.max(-1f, ground(0f, 0f)), away = in2(seg(t, SINK, length - 0.05f));
            if (t < UP) {
                // straight down into the earth
                f.push();
                f.m.translate(0f, g - 2.1f * in2(seg(t, 0.08f, 0.46f)), 0f).rotateY(PI + 1.4f * in2(seg(t, 0.08f, 0.46f)));
                victim.draw(f, Body.mix(pose(HURT), pose("h -30; ra 168 0 14 10; la 168 0 14 10"), smooth(seg(t, 0f, 0.14f))));
                f.pop();
                decal(f, false, 0f, 0f, 0.9f * seg(t, 0f, 0.15f), 0f, Fx.SHADOW, 0xE0FFFFFF);
                return;
            }
            float rise = outBack(seg(t, UP, UP + 0.2f)), tilt = 0.06f * sin((t - UP) * 26f) * (1f - seg(t, UP, UP + 0.45f));
            f.push();
            // the name looks at the one who did it
            f.m.translate(0f, g - 1.75f * (1f - rise) - 1.8f * away, 0f).rotateY(PI).rotateX(tilt);
            decal(f, false, 0f, -0.3f, 1.5f, 0f, Fx.SHADOW, Fx.a(0.7f * (1f - away), 0xFFFFFF));
            if (f.models) {
                f.model(piece("grave.stone"), PLAIN);
                float up = -0.26f * (1f - out3(seg(t, UP + 0.08f, UP + 0.35f)));
                if (t > UP + 0.12f && away < 0.14f) {
                    f.push();
                    f.m.translate(0f, up + 1.75f * (1f - rise), 0f);
                    f.model(piece("grave.mound"), PLAIN);
                    f.pop();
                }
                if (rise > 0.9f && away < 0.13f) f.model(piece("grave.candles"), PLAIN);
            } else {
                f.box(-0.75f, 0f, -0.24f, 0.75f, 0.17f, 0.24f, 0x84878A);
                f.box(-0.6f, 0.17f, -0.14f, 0.6f, 1.2f, 0.118f, 0xA4A7A8);
                f.box(-0.48f, 1.2f, -0.14f, 0.48f, 1.42f, 0.118f, 0xA4A7A8);
            }
            letters(f);
            float lit = (1f - seg(t, SINK - 0.3f, SINK)) * (0.9f + 0.1f * sin(t * 23f) * sin(t * 9f));
            for (int i = 0; i < 5; i++) {
                float k = outBack(seg(t, LIT + i * 0.07f, LIT + 0.15f + i * 0.07f)) * lit;
                if (k <= 0.02f) continue;
                float[] w = WICKS[i];
                f.sprite(false, w[0], w[2] + 0.055f, w[1], 0.028f * k, 0.06f * k, 0f, Fx.DROP, 0xFFFFD98A, true);
                f.glow(w[0], w[2] + 0.05f, w[1], 0.2f * k, 0x90FFA640);
                f.glow(w[0], w[2] + 0.045f, w[1], 0.06f * k, 0xF0FFF0C0);
            }
            float all = seg(t, LIT, LIT + 0.4f) * lit;
            f.light(-0.7f, 0.4f, 0.5f, 0xFFA24A, 0.9f * all, 2.6f);
            f.light(0.7f, 0.4f, 0.55f, 0xFFA24A, 0.9f * all, 2.6f);
            f.pop();
            soul(f);
        }

        private void letters(Fx f) {
            float x = -width / 2f, y = 0.56f, h = size;
            for (int i = 0; i < name.length(); i++) {
                int c = name.charAt(i) - 32;
                float k = seg(t, NAME + i * 0.03f, NAME + 0.12f + i * 0.03f), w = WIDE[c] * h, hot = 1f - seg(t, NAME + i * 0.03f + 0.1f, NAME + i * 0.03f + 0.7f);
                if (k > 0f && c > 0) {
                    float u = (c % 16) / 16f, v = (c / 16) / 6f, l = 0.078f * h, cell = h, z = f.models ? 0.126f : 0.12f;
                    f.ghost = k;
                    f.face(LETTERS, 0xFFFFFF, new float[]{x - l, y + cell / 2f, z, x - l + cell, y + cell / 2f, z, x - l + cell, y - cell / 2f, z, x - l, y - cell / 2f, z}, u, v, u + 1f / 16f, v + 1f / 6f);
                    f.ghost = 1f;
                    if (hot > 0f) f.glow(x + w / 2f, y, z + 0.02f, h * 0.8f, Fx.a(0.5f * hot * k, 0xFFB45A));
                }
                x += w;
            }
        }

        private void soul(Fx f) {
            float k = seg(t, SOUL, SOUL + 0.3f) * (1f - smooth(seg(t, SOUL + 1.9f, SOUL + 2.6f)));
            if (k <= 0.01f) return;
            float y = soulY() + 0.05f * sin(t * 3f), x = 0.12f * sin(t * 2.1f);
            f.aura = 0xBFE8FF;
            f.auraK = 0.62f;
            f.ghost = 0.5f * k;
            f.push();
            f.m.translate(x, y, 0.15f).rotateY(PI + 0.25f * sin(t * 1.7f)).scale(0.62f);
            soul.draw(f, Body.mix(pose("h 6 0 8; ra 160 0 30 30; la 14 0 22 20; rl -6 0 2 24; ll -16 0 2 34"), pose("h 6 0 8; ra 160 0 -8 10; la 14 0 22 20; rl -10 0 2 30; ll -10 0 2 26"), 0.5f + 0.5f * sin(t * 9f)));
            f.auraK = 0f;
            f.ghost = 1f;
            f.m.translate(0f, 2.16f, 0f).rotateX(0.16f);
            f.flat(true, 0f, 0f, 0f, 0.3f, t, Fx.RING, Fx.a(0.95f * k, 0xFFE89A), true);
            f.flat(true, 0f, 0f, 0f, 0.36f, 0f, Fx.GLOW, Fx.a(0.35f * k, 0xFFE89A), false);
            f.pop();
            f.glow(x, y + 0.6f, 0.15f, 1f, Fx.a(0.22f * k, 0x9ADCFF));
        }
    }

    // ------------------------------------------------------------------ stardust

    /** A thin ring of light climbs up the body and turns it into stardust that winds up to a star and bursts softly. */
    static final class Stardust extends Quick {
        private static final float FROM = 0.12f, TO = 1.15f, BLOOM = 1.75f;
        private static final int A = 0x7CE8FF, B = 0xB98CFF, C = 0xFF9AD8;
        private List<Chip> chips;
        private float line = -0.1f, was = -0.1f;

        Stardust(Place p) {
            super(p, 3f);
        }

        private static int shade(float k) {
            return (k < 0.5f ? Fx.mix(A, B, k * 2f) : Fx.mix(B, C, k * 2f - 1f)) & 0xFFFFFF;
        }

        @Override
        void update(float dt) {
            was = line;
            line = -0.1f + 2.15f * smooth(seg(t, FROM, TO));
            if (at(0.01f)) {
                real("block.amethyst_block.resonate", 1f, 1.3f, 0f, 1f, 0f);
                sound("twinkle", 0.7f, 1.25f, 0f, 1f, 0f);
            }
            for (int i = 0; i < 6; i++) if (at(FROM + 0.05f + i * 0.17f)) real("block.amethyst_block.chime", 0.9f, 0.9f + i * 0.18f, 0f, 0.3f + i * 0.35f, 0f);
            float g = Math.max(-1f, ground(0f, 0f));
            if (chips != null) for (Chip c : chips) {
                if (c.hy > line || c.hy <= was) continue;
                int col = shade(clamp(c.hy / 1.9f));
                for (int i = count(1.6f / Math.max(1e-4f, dt), dt); i > 0; i--) {
                    float a = (float) Math.atan2(c.z, c.x), r = 0.25f + (float) Math.sqrt(c.x * c.x + c.z * c.z);
                    part(i % 5 == 0 ? Fx.FLARE : Fx.SPARK, i % 5 == 0 || rnd.nextInt(5) == 0).at(c.x, g + c.hy, c.z).vel(-sin(a) * 2.4f * r + c.nx * 0.8f, rr(0.5f, 2f), cos(a) * 2.4f * r + c.nz * 0.8f).swirl(-rr(2.4f, 3.6f)).drag(0.9f).fall(-0.9f).size(rr(0.05f, 0.1f), 0.012f).flicker(rr(8f, 18f)).life(rr(0.7f, 1.5f)).color(Fx.a(1f, Fx.mix(col, 0xFFFFFF, 0.12f)), Fx.a(0f, col));
                }
            }
            if (at(BLOOM)) {
                sound("ufo_zip", 0.35f, 1.6f, 0f, 2f, 0f);
                real("block.amethyst_cluster.break", 1f, 0.8f, 0f, 2f, 0f);
                real("entity.firework_rocket.twinkle", 0.7f, 1.2f, 0f, 2f, 0f);
                float y = g + 2.35f;
                wave(0f, y, 0f, 0.2f, 2f, 0.6f, Fx.RING, B, false);
                wave(0f, 0f, 0f, 0.4f, 4f, 0.9f, Fx.RING, A, true);
                lamp(0f, y, 0f, B, 1.4f, 8f, 0.7f);
                shock(0f, y, 0f, 3f, 0.018f, 0.5f);
                part(Fx.FLARE, true).at(0f, y, 0f).size(1.2f, 3f).life(0.35f).spin(0f, 1f).color(0xFFFFFFFF, Fx.a(0f, C)).fadeIn(0.02f);
                for (int i = burst(150); i > 0; i--) {
                    float a = rr(0f, TAU), e = (float) Math.asin(rr(-1f, 1f)), v = rr(2.6f, 3.6f), c = cos(e);
                    part(Fx.SPARK, i % 3 == 0).at(0f, y, 0f).vel(cos(a) * c * v, sin(e) * v, sin(a) * c * v).drag(2.6f).fall(0.7f).size(rr(0.05f, 0.1f), 0.015f).flicker(rr(10f, 20f)).life(rr(0.8f, 1.25f)).color(Fx.a(1f, Fx.mix(shade(rnd.nextFloat()), 0xFFFFFF, 0.1f)), Fx.a(0f, shade(rnd.nextFloat())));
                }
            }
        }

        @Override
        void draw(Fx f) {
            float g = Math.max(-1f, ground(0f, 0f));
            if (chips == null) chips = chips(f, victim, pose("h -22; t -6; ra -10 0 22 10; la -10 0 22 10; rl 4 0 4; ll -4 0 4"), 0.11f, false);
            float lift = 0.12f * smooth(seg(t, 0f, 0.5f));
            f.aura = 0xFFFFFF;
            for (Chip c : chips) {
                float d = c.hy - line;
                if (d < 0f) continue;
                // the last bit before the line already glows
                f.auraK = 0.92f * in2(1f - clamp(d / 0.34f));
                f.aura = Fx.mix(shade(clamp(c.hy / 1.9f)), 0xFFFFFF, 0.55f) & 0xFFFFFF;
                c.x = c.hx;
                c.z = c.hz;
                c.y = g + c.hy + lift;
                c.draw(f, 1f);
            }
            f.auraK = 0f;
            float on = seg(t, FROM, FROM + 0.15f) * (1f - seg(t, TO - 0.05f, TO + 0.2f));
            if (on > 0f) {
                int col = shade(clamp(line / 1.9f));
                f.push();
                f.m.translate(0f, g + line + lift, 0f);
                f.flat(true, 0f, 0f, 0f, 0.82f, t * 3f, Fx.RING, Fx.a(0.95f * on, Fx.mix(col, 0xFFFFFF, 0.5f)), true);
                f.flat(true, 0f, 0f, 0f, 1.05f, -t * 2f, Fx.GLOW, Fx.a(0.5f * on, col), true);
                f.pop();
                f.light(0f, g + line, 0f, col, 1.1f * on, 5f);
            }
            ribbons(f, g);
            float star = smooth(seg(t, TO - 0.35f, BLOOM)) * (1f - seg(t, BLOOM, BLOOM + 0.12f));
            if (star > 0f) {
                f.sprite(false, 0f, g + 2.35f, 0f, 0.7f * star, 0.7f * star, 0f, Fx.GLOW, Fx.a(0.75f, B), false);
                f.glow(0f, g + 2.35f, 0f, 0.3f * star, 0xFFFFFFFF);
                f.sprite(true, 0f, g + 2.35f, 0f, 0.9f * star, 0.9f * star, t * 0.8f, Fx.FLARE, 0xF0FFFFFF, true);
                f.light(0f, g + 2.35f, 0f, B, 1.2f * star, 6f);
            }
        }

        /** Two bands of light that wind round the body and run together in the star. */
        private void ribbons(Fx f, float g) {
            float head = seg(t, FROM, BLOOM), tail = seg(t, FROM + 0.5f, BLOOM + 0.1f);
            if (head <= 0f || tail >= 1f) return;
            for (int s = 0; s < 2; s++) {
                float px = 0f, py = 0f, pz = 0f, pa = 0f;
                for (int i = 0; i <= 46; i++) {
                    float k = lerp(tail, head, i / 46f), y = g + 2.35f * k, r = 0.72f * (float) Math.sqrt(Math.max(0f, 1f - k * k * k)), a = k * 9.5f + s * PI + t * 1.4f, x = cos(a) * r, z = sin(a) * r, w = i / 46f, op = 0.85f * sin(w * PI * 0.94f + 0.06f);
                    if (i > 0) {
                        int col = shade(clamp(k));
                        f.streak(false, px, py, pz, x, y, z, 0.06f, 0.06f, Fx.GLOW, Fx.a(pa * 0.7f, col), Fx.a(op * 0.7f, col), false);
                        f.beam(px, py, pz, x, y, z, 0.012f, Fx.a(op, Fx.mix(col, 0xFFFFFF, 0.35f)));
                    }
                    px = x;
                    py = y;
                    pz = z;
                    pa = op;
                }
            }
        }
    }

    // ------------------------------------------------------------------ black hole

    /** A black hole opens in the chest, pulls the body in piece by piece, and is gone with a flash. */
    static final class Hole extends Quick {
        private static final float OPEN = 0.1f, SHUT = 1.75f;
        private static final float Y = 1.15f;
        private List<Chip> chips;

        Hole(Place p) {
            super(p, 2.5f);
        }

        private float reach() {
            return outBack(seg(t, OPEN, OPEN + 0.3f)) * (1f - in3(seg(t, SHUT - 0.18f, SHUT))) * (1f + 0.35f * seg(t, 0.5f, SHUT - 0.2f));
        }

        @Override
        void update(float dt) {
            float g = Math.max(-1f, ground(0f, 0f));
            if (at(0.01f)) {
                sound("charge", 0.9f, 0.6f, 0f, 1f, 0f);
                real("block.portal.trigger", 0.5f, 1.5f, 0f, 1f, 0f);
                real("entity.warden.sonic_charge", 0.7f, 1.3f, 0f, 1f, 0f);
            }
            if (at(0.8f)) sound("riser", 0.7f, 0.8f, 0f, 1f, 0f);
            if (during(OPEN, SHUT - 0.15f)) {
                shake(0.12f);
                for (int i = count(90f, dt); i > 0; i--) {
                    float a = rr(0f, TAU), r = rr(1.6f, 2.8f), y = rr(-0.5f, 0.5f), v = rr(2.4f, 3.4f);
                    part(Fx.STREAK, true).at(cos(a) * r, g + Y + y, sin(a) * r).vel(-cos(a) * v - sin(a) * 2.6f, -y * 1.6f, -sin(a) * v + cos(a) * 2.6f).swirl(-1.6f).stretch(0.09f).size(0.035f, 0.01f).life(rr(0.35f, 0.6f)).color(0x00FFC88A, 0xFFB070FF);
                }
                for (int i = count(14f, dt); i > 0; i--) {
                    float a = rr(0f, TAU), r = rr(1.2f, 2f);
                    smoke(cos(a) * r, g + 0.15f, sin(a) * r).vel(-cos(a) * 2f, 1.2f, -sin(a) * 2f).size(0.3f, 0.05f).life(0.6f).color(Fx.a(0.5f, groundRgb), Fx.a(0.2f, groundRgb));
                }
            }
            if (chips != null) for (Chip c : chips) {
                if (t < c.free || c.down) continue;
                float dx = -c.x, dy = g + Y - c.y, dz = -c.z, d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-4f, pull = 15f / (0.35f + d);
                c.vx += (dx / d * pull - dz / d * 7f) * dt;
                c.vy += dy / d * pull * dt;
                c.vz += (dz / d * pull + dx / d * 7f) * dt;
                float k = (float) Math.exp(-1.7f * dt);
                c.vx *= k;
                c.vy *= k;
                c.vz *= k;
                c.x += c.vx * dt;
                c.y += c.vy * dt;
                c.z += c.vz * dt;
                c.spin(dt);
                if (d < 0.24f || t > SHUT - 0.04f) c.down = true;
            }
            if (at(SHUT)) {
                sound("boom", 0.8f, 1.3f, 0f, 1f, 0f);
                sound("ufo_gulp", 0.9f, 0.8f, 0f, 1f, 0f);
                shock(0f, g + Y, 0f, 6f, 0.06f, 0.5f);
                lamp(0f, g + Y, 0f, 0xC08AFF, 2.4f, 10f, 0.5f);
                shake(0.6f);
                wave(0f, g + Y, 0f, 0.2f, 3.2f, 0.45f, Fx.RING, 0xC9A0FF, false);
                wave(0f, 0f, 0f, 0.4f, 4.4f, 0.6f, Fx.SHOCK, 0x9A6AFF, true);
                part(Fx.FLARE, true).at(0f, g + Y, 0f).size(2f, 0.2f).life(0.4f).spin(0f, 2f).color(0xFFFFFFFF, 0x80B070FF).fadeIn(0.01f);
                part(Fx.GLOW, true).at(0f, g + Y, 0f).size(1.5f, 0.6f).life(0.28f).color(0xD0E8D0FF, 0x009A5AFF).fadeIn(0.01f);
                for (int i = burst(70); i > 0; i--) {
                    float a = rr(0f, TAU), e = rr(-1.2f, 1.2f), v = rr(3f, 9f);
                    part(Fx.STREAK, true).at(0f, g + Y, 0f).vel(cos(a) * cos(e) * v, sin(e) * v, sin(a) * cos(e) * v).drag(3f).stretch(0.07f).size(0.045f, 0.01f).life(rr(0.3f, 0.7f)).color(0xFFFFFFFF, 0x00A060FF);
                }
            }
        }

        @Override
        void draw(Fx f) {
            float g = Math.max(-1f, ground(0f, 0f)), r = reach();
            if (chips == null) {
                chips = chips(f, victim, pose("h 22; t 14; ra 40 10 16 40; la 40 10 16 40; rl 4 0 4 6; ll -4 0 4 8"), 0.12f, false);
                for (Chip c : chips) {
                    c.y = g + c.hy;
                    // what is close to the hole goes first
                    float d = (float) Math.sqrt(c.x * c.x + (c.hy - Y) * (c.hy - Y) + c.z * c.z);
                    c.free = 0.32f + d * 0.72f + c.seed * 0.12f;
                    c.wx = rr(-9f, 9f);
                    c.wy = rr(-9f, 9f);
                    c.wz = rr(-9f, 9f);
                    c.vx = c.nx * 1.3f;
                    c.vy = c.ny * 1.3f;
                    c.vz = c.nz * 1.3f;
                }
            }
            f.aura = 0x2A1240;
            for (Chip c : chips) {
                if (c.down) continue;
                float dx = c.x, dy = c.y - g - Y, dz = c.z, d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (t < c.free) {
                    // trembles, then tears off
                    float w = 0.015f * seg(t, c.free - 0.25f, c.free);
                    float x = c.x, z = c.z;
                    c.x += w * sin(t * 90f + c.seed * 50f);
                    c.z += w * cos(t * 80f + c.seed * 70f);
                    c.draw(f, 1f);
                    c.x = x;
                    c.z = z;
                    continue;
                }
                f.auraK = 0.8f * (1f - clamp((d - 0.2f) / 0.6f));
                c.draw(f, 0.35f + 0.65f * clamp(d / 0.8f));
            }
            f.auraK = 0f;
            if (r <= 0.01f) return;
            f.push();
            f.m.translate(0f, g + Y, 0f);
            f.sprite(false, 0f, 0f, 0f, 1f * r, 1f * r, 0f, Fx.GLOW, 0x905A20C0, false);
            f.shock(0f, 0f, 0f, 0.62f * r, 0.5f, 0.035f);
            f.ball(0f, 0f, 0f, 0.25f * r, 0x000000, 14, 0f, 1f);
            // bright edge where the light bends round
            f.sprite(true, 0f, 0f, 0f, 0.36f * r, 0.36f * r, t * 2f, Fx.RING, 0xF0FFD9A8, true);
            f.m.rotateZ(0.38f).rotateX(0.22f);
            for (int i = 0; i < 3; i++) f.flat(true, 0f, 0.008f * i, 0f, (0.62f + 0.2f * i) * r, -t * (7f - 1.7f * i) + i * 2f, i == 1 ? Fx.SPIRAL : Fx.SWIRL, Fx.a(0.9f - 0.22f * i, i == 0 ? 0xFFE2B0 : i == 1 ? 0xFF9A5A : 0xA86AFF), true);
            f.pop();
            f.light(0f, g + Y, 0f, 0xB070FF, 1.1f * r, 6f);
            decal(f, false, 0f, 0f, 1.7f * r, -t * 3f, Fx.SWIRL, 0x8C4A1E96);
        }
    }

    // ------------------------------------------------------------------ lightning

    /** Lightning out of the sky: the body shows its bones for a blink and falls to ash. */
    static final class Thunder extends Quick {
        private static final float[] HITS = {0.12f, 0.3f, 0.52f};
        private static final float ASH = 0.8f;
        private List<Chip> chips;

        Thunder(Place p) {
            super(p, 3f);
        }

        private float jolt() {
            float k = 0f;
            for (float h : HITS) if (t >= h) k = Math.max(k, 1f - seg(t, h, h + 0.2f));
            return k;
        }

        @Override
        void update(float dt) {
            float g = Math.max(-1f, ground(0f, 0f));
            for (int i = 0; i < HITS.length; i++) if (at(HITS[i])) {
                real("entity.lightning_bolt.impact", 1f, 1f + i * 0.12f, 0f, 1f, 0f);
                if (i != 1) real("entity.lightning_bolt.thunder", 0.8f, 1.2f, 0f, 2f, 0f);
                sound("zap", 1f, 0.8f + 0.2f * i, 0f, 1f, 0f);
                lamp(0f, g + 2f, 0f, 0xBFE0FF, 3f, 13f, 0.22f);
                shake(0.4f + 0.2f * i);
                shock(0f, g + 0.5f, 0f, 4f, 0.03f, 0.35f);
                wave(0f, 0f, 0f, 0.3f, 3.4f, 0.4f, Fx.SHOCK, 0xA8D4FF, true);
                sparks(0f, g + 0.2f, 0f, 26, 8f, 0xFFFFFFFF, 0xFF6AB4FF);
                part(Fx.FLARE, true).at(0f, g + 1.2f, 0f).size(2.2f, 3f).life(0.14f).spin(rr(0f, 3f), 0f).color(0xFFFFFFFF, 0x4070B8FF).fadeIn(0.01f);
            }
            if (at(HITS[2])) {
                sound("boom", 0.8f, 1.2f, 0f, 0f, 0f);
                crater(0f, 0f, 1.1f, 2.3f);
                chunks(0f, 0f, 14, 4.5f);
            }
            if (at(ASH)) {
                real("block.fire.extinguish", 0.6f, 0.8f, 0f, 1f, 0f);
                sound("poof", 0.7f, 0.8f, 0f, 1f, 0f);
            }
            if (during(HITS[2], 2.3f)) for (int i = count(16f, dt); i > 0; i--)
                smoke(rr(-0.35f, 0.35f), g + rr(0f, t < ASH + 0.4f ? 1.7f : 0.2f), rr(-0.3f, 0.3f)).vel(rr(-0.2f, 0.2f), rr(0.7f, 1.5f), rr(-0.2f, 0.2f)).size(0.16f, 0.55f).life(rr(0.8f, 1.4f)).color(0x90343230, 0x00343230);
            if (chips == null || t < ASH) return;
            for (Chip c : chips) {
                if (t < c.free) continue;
                c.vx += (sin(t * 5f + c.seed * 40f) * 1.3f + 0.3f) * dt;
                c.vz += cos(t * 4f + c.seed * 30f) * 1.3f * dt;
                c.vy += (c.seed < 0.35f ? 0.9f : -3.4f) * dt;
                float k = (float) Math.exp(-1.6f * dt);
                c.vx *= k;
                c.vy *= k;
                c.vz *= k;
                c.x += c.vx * dt;
                c.y = Math.max(g + 0.02f, c.y + c.vy * dt);
                c.z += c.vz * dt;
                c.spin(dt);
            }
        }

        @Override
        void draw(Fx f) {
            float g = Math.max(-1f, ground(0f, 0f)), k = jolt();
            if (k > 0.02f) {
                Random q = new Random((long) (t * 30f));
                float top = Math.min(ceiling - 0.2f, 22f);
                for (int i = 0; i < 2; i++) {
                    // several short jagged bolts in a row look better than one long one
                    float bx = 0f, by = 1.8f, bz = 0f;
                    for (int n = 0; by < top && n < 9; n++) {
                        float nx = bx + (q.nextFloat() - 0.5f) * 2.4f, ny = by + 2.6f, nz = bz + (q.nextFloat() - 0.5f) * 2.4f;
                        bolt(f, nx, g + ny, nz, bx, g + by, bz, 0.034f - 0.014f * i, 0.45f, i == 0 ? 0x9AD0FF : 0xB8A0FF, k, i * 31 + n);
                        bx = nx;
                        by = ny;
                        bz = nz;
                    }
                }
                for (int i = 0; i < 4; i++) {
                    float a = q.nextFloat() * TAU;
                    bolt(f, 0f, g + 0.3f + q.nextFloat() * 1.3f, 0f, cos(a) * 1.5f, g + 0.02f, sin(a) * 1.5f, 0.012f, 0.35f, 0x9AD0FF, k, 100 + i);
                }
            }
            float[] shock = pose("h -24 0 " + (int) (14f * sin(t * 70f)) + "; t -8; ra 70 0 62 30; la 70 0 62 30; rl 8 0 16 16; ll 8 0 16 16");
            if (t < ASH) {
                boolean bones = k > 0.15f && (int) (t * 26f) % 2 == 0;
                float burnt = seg(t, HITS[0], HITS[2] + 0.1f);
                // the bones shine through the body
                if (bones) skeleton(f, g + 0.1f * k);
                f.ghost = bones ? 0.34f : 1f;
                f.aura = bones ? 0x0A1430 : 0x14110F;
                f.auraK = bones ? 1f : 0.93f * burnt;
                f.flash = bones ? 0f : 0.8f * k * (1f - burnt);
                stand(f, victim, 0.03f * sin(t * 95f) * k, 0.1f * k, 0f, PI, t < HITS[0] ? pose(HURT) : shock);
                f.auraK = 0f;
                f.flash = 0f;
                f.ghost = 1f;
                return;
            }
            if (chips == null) {
                chips = chips(f, victim, pose("h 30; t 16; ra 10 0 8 10; la 10 0 8 10; rl 4 0 3 8; ll -4 0 3 6"), 0.12f, false);
                for (Chip c : chips) {
                    c.y = g + c.hy;
                    c.free = ASH + 0.06f + (1.95f - c.hy) * 0.36f + c.seed * 0.16f;
                    c.vx = rr(-0.3f, 0.3f);
                    c.vz = rr(-0.3f, 0.3f);
                    c.wx = rr(-4f, 4f);
                    c.wy = rr(-4f, 4f);
                    c.wz = rr(-4f, 4f);
                }
            }
            for (Chip c : chips) {
                float age = t - c.free, gone = clamp(age / (0.7f + 0.6f * c.seed));
                if (gone >= 1f) continue;
                // the edge still glows when it breaks off
                float ember = age > -0.12f && age < 0.35f ? 1f - Math.abs(age - 0.08f) / 0.27f : 0f;
                f.aura = ember > 0f ? Fx.mix(0x14110F, 0xFF7A2A, clamp(ember)) & 0xFFFFFF : 0x14110F;
                f.auraK = 0.95f;
                c.draw(f, 1f - gone * gone);
            }
            f.auraK = 0f;
        }

        /** Bright bones, seen for a blink. */
        private void skeleton(Fx f, float g) {
            int w = 0xF4FAFF;
            f.push();
            f.m.translate(0f, g, 0f).rotateX(-0.1f);
            f.box(-0.03f, 0.75f, -0.03f, 0.03f, 1.45f, 0.03f, w, 0f, 1f);
            for (int i = 0; i < 4; i++) f.box(-0.19f + i * 0.012f, 0.95f + i * 0.11f, -0.08f, 0.19f - i * 0.012f, 1f + i * 0.11f, 0.08f, w, 0f, 1f);
            f.box(-0.16f, 0.71f, -0.06f, 0.16f, 0.79f, 0.06f, w, 0f, 1f);
            for (int h = -1; h <= 1; h += 2) {
                f.bar(h * 0.11f, 0.72f, 0f, h * 0.21f, 0.04f, 0f, 0.035f, w, 0f, 1f);
                f.bar(h * 0.2f, 1.37f, 0f, h * 0.52f, 1.24f, 0f, 0.03f, w, 0f, 1f);
                f.bar(h * 0.52f, 1.24f, 0f, h * 0.74f, 1.46f, 0f, 0.028f, w, 0f, 1f);
            }
            f.box(-0.17f, 1.6f, -0.17f, 0.17f, 1.9f, 0.17f, w, 0f, 1f);
            f.box(-0.11f, 1.49f, -0.13f, 0.11f, 1.6f, 0.13f, w, 0f, 1f);
            for (int s = -1; s <= 1; s += 2) for (int h = -1; h <= 1; h += 2) f.box(h * 0.08f - 0.045f, 1.67f, s * 0.175f - 0.01f, h * 0.08f + 0.045f, 1.78f, s * 0.175f + 0.01f, 0x05070C, 0f, 1f);
            f.pop();
        }
    }
}
