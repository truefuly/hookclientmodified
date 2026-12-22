package hook.killfx;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.class_1109;
import net.minecraft.class_1113;
import net.minecraft.class_1922;
import net.minecraft.class_1944;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_265;
import net.minecraft.class_2680;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_3414;
import net.minecraft.class_3419;
import net.minecraft.class_5819;
import net.minecraft.class_638;

/**
 * One kill animation while it plays. Its own space: 0,0,0 is where the victim stood, +Z points away from the killer,
 * +X to the side, units are blocks. Subclasses move things in {@link #update} and draw them in {@link #draw}.
 */
abstract class Scene {
    static final float PI = (float) Math.PI, TAU = PI * 2f;

    final Random rnd = new Random();
    final double ox, oy, oz;
    final float length;
    float yaw;
    final Body victim, killer;
    /** Scene time now and one step ago, in seconds. */
    float t, before;
    float detail = 1f, volume = 1f;
    /** How far it is open above the victim and the colour of the ground there. */
    float ceiling = 64f;
    int groundRgb = 0x7A6A50;
    /** No scene takes longer than this, in real seconds. */
    static final float LONGEST = 6.4f;
    private float pace;
    boolean over;
    private float bright = 1f, day = 1f;
    Fx.Ground soil;
    private float cos, sin;

    Scene(Place p, float length) {
        this.ox = p.x;
        this.oy = p.y;
        this.oz = p.z;
        this.yaw = p.yaw;
        this.victim = p.victim;
        this.killer = p.killer;
        this.length = length;
        turnTo(p.yaw);
        surroundings();
    }

    /** Turns the whole scene; only before it starts. */
    final void turnTo(float yaw) {
        this.yaw = yaw;
        this.cos = (float) Math.cos(yaw);
        this.sin = (float) Math.sin(yaw);
        heights.clear();
    }

    /** Where and with whom a scene plays. */
    record Place(double x, double y, double z, float yaw, Body victim, Body killer) {
    }

    abstract void update(float dt);

    abstract void draw(Fx f);

    /** 1 = normal speed, less = slow motion. */
    float speed() {
        return 1f;
    }

    final boolean tick(float real) {
        if (pace == 0f) pace = pace();
        final float dt = real * speed() * quick(this.t) * pace;
        this.before = this.t;
        this.t += dt;
        update(dt);
        for (int i = parts.size() - 1; i >= 0; i--) {
            if (!parts.get(i).step(this, dt)) {
                int last = parts.size() - 1;
                parts.set(i, parts.get(last));
                parts.remove(last);
            }
        }
        bits.removeIf(b -> !b.step(this, dt));
        waves.removeIf(w -> (w.age += dt) >= w.life);
        words.removeIf(w -> (w.age += dt) >= w.life);
        lamps.removeIf(l -> (l[7] += dt) >= l[6]);
        shocks.removeIf(l -> (l[6] += dt) >= l[5]);
        craters.removeIf(c -> (c.age += dt) >= c.life);
        shaking = Math.max(0f, shaking - real * 1.9f);
        this.over = this.t >= this.length;
        return !this.over;
    }

    /** {scene time, speed} in rising order: quick where things only get ready, calm where it hits. */
    abstract float[][] tempo();

    /** Real seconds from start to end. */
    float longest() {
        return LONGEST;
    }

    private float quick(float t) {
        float[][] k = tempo();
        for (int i = 1; i < k.length; i++) if (t < k[i][0]) return lerp(k[i - 1][1], k[i][1], (t - k[i - 1][0]) / (k[i][0] - k[i - 1][0]));
        return k[k.length - 1][1];
    }

    /** The factor that makes the whole scene, slow motion included, last exactly {@link #LONGEST}. */
    private float pace() {
        final float now = this.t, step = 0.01f;
        float sum = 0f;
        for (this.t = 0f; this.t < this.length; this.t += step) sum += step / (speed() * quick(this.t));
        this.t = now;
        return sum / longest();
    }

    final void render(Fx f, double camX, double camY, double camZ) {
        f.scene(ox - camX, oy - camY, oz - camZ, yaw, bright, day);
        f.land = groundRgb;
        this.cx = camX;
        this.cy = camY;
        this.cz = camZ;
        for (float[] l : lamps) {
            float k = 1f - l[7] / l[6];
            f.light(l[0], l[1], l[2], Float.floatToRawIntBits(l[3]), l[4] * k * k, l[5]);
        }
        for (float[] l : shocks) {
            float k = l[6] / l[5], r = l[3] * out3(k);
            f.shock(l[0], l[1], l[2], r, 0.3f + 0.28f * r, l[4] * (1f - k) * (1f - k));
        }
        for (Crater c : craters) c.draw(f, this);
        draw(f);
        for (int i = 0; i < bits.size(); i++) bits.get(i).draw(f, this);
        piles.forEach((part, copies) -> {
            if (!copies.isEmpty()) f.crowd(part, DYED, copies);
            copies.clear();
        });
        drawWaves(f);
        drawParts(f);
        for (Word w : words) {
            float a = w.age / w.life, pop = outBack(seg(w.age, 0f, 0.16f)) * (1f + 0.12f * a);
            f.word(w.id, w.x, w.y + a * w.rise, w.z, w.size * 1.18f * pop, w.rot + 0.05f * sin(w.age * 22f) * (1f - a), 1f - seg(a, 0.72f, 1f));
        }
    }

    private double cx, cy, cz;

    private void surroundings() {
        class_638 w = class_310.method_1551().field_1687;
        if (w == null) return;
        class_2338 at = class_2338.method_49637(ox, oy + 1.0, oz);
        float sky = w.method_8314(class_1944.field_9284, at) / 15f, block = w.method_8314(class_1944.field_9282, at) / 15f;
        double h = Math.cos((w.method_8532() % 24000L - 6000L) / 24000.0 * Math.PI * 2);
        float day = (float) Math.max(0.0, Math.min(1.0, h * 2.2 + 0.55));
        this.day = day * sky;
        float least = ((net.minecraft.class_2874) w.method_40134().comp_349()).comp_642() ? 0.6f : 0.65f;
        bright = Math.max(least, Math.max(sky * (0.34f + 0.66f * day), block * 0.92f));
        int free = 0;
        while (free < 64 && clear(w, ox, oy + 1.5 + free, oz)) free++;
        ceiling = free + 1.5f;
        class_2338 below = class_2338.method_49637(ox, oy - 0.2, oz);
        int col = w.method_8320(below).method_26205((class_1922) w, below).field_16011;
        if (col != 0) groundRgb = col;
        // grass: the dust is earth, not green
        if ((groundRgb >> 8 & 255) > (groundRgb >> 16 & 255) && (groundRgb >> 8 & 255) > (groundRgb & 255)) groundRgb = 0x8A6A4A;
        try {
            soil = pictures(w, below);
        } catch (Throwable ignored) {
            // plain cubes instead
        }
    }

    /** What the block under the victim looks like, so broken pieces are pieces of it. */
    private static Fx.Ground pictures(class_638 w, class_2338 at) {
        class_2680 state = w.method_8320(at);
        if (state.method_26215()) return null;
        class_310 mc = class_310.method_1551();
        var model = mc.method_1541().method_3349(state);
        Fx.Ground g = new Fx.Ground();
        var parts = model.method_68512(class_5819.method_43049(7L));
        for (class_2350 d : class_2350.values()) {
            net.minecraft.class_1058 pic = model.method_68511();
            int tint = 0xFFFFFF;
            out:
            for (var part : parts) for (var q : part.method_68509(d)) {
                pic = q.comp_3724();
                if (q.comp_3722() >= 0) tint = mc.method_1505().method_1697(state, w, at, q.comp_3722()) & 0xFFFFFF;
                break out;
            }
            int i = d.ordinal();
            g.sprite[i] = pic;
            g.uv[i] = new float[]{pic.method_4594(), pic.method_4593(), pic.method_4577(), pic.method_4575()};
            g.tint[i] = tint;
        }
        return g;
    }

    static boolean clear(class_638 w, double x, double y, double z) {
        class_2338 p = class_2338.method_49637(x, y, z);
        return w.method_8320(p).method_26220((class_1922) w, p).method_1110();
    }

    /** Free blocks from the victim along a direction in scene space, at knee and chest height. */
    float freeAlong(float dx, float dz, float max) {
        class_638 w = class_310.method_1551().field_1687;
        if (w == null) return max;
        for (float d = 0.5f; d < max; d += 0.5f)
            for (float h : new float[]{0.7f, 1.4f}) if (!clear(w, wx(dx * d, dz * d), oy + Math.max(-1f, ground(dx * d, dz * d)) + h, wz(dx * d, dz * d))) return d;
        return max;
    }

    final double wx(float x, float z) {
        return ox + x * cos + z * sin;
    }

    final double wz(float x, float z) {
        return oz - x * sin + z * cos;
    }

    // ------------------------------------------------------------------ ground

    private final Map<Long, Float> heights = new HashMap<>();
    private long heightsAt;

    /** Height of the ground at a spot (scene space), following steps and slabs. */
    final float ground(float x, float z) {
        return column((int) Math.floor(wx(x, z)), (int) Math.floor(wz(x, z)));
    }

    private float column(int bx, int bz) {
        // blocks can change while it plays
        long now = (long) (t * 2f);
        if (now != heightsAt) {
            heights.clear();
            heightsAt = now;
        }
        return heights.computeIfAbsent((long) bx << 32 | bz & 0xFFFFFFFFL, k -> {
            class_638 w = class_310.method_1551().field_1687;
            if (w == null) return 0f;
            int base = (int) Math.floor(oy + 0.001);
            for (int y = base + 1; y >= base - 6; y--) {
                class_2338 p = new class_2338(bx, y, bz);
                class_2680 st = w.method_8320(p);
                if (st.method_26215()) continue;
                class_265 shape = st.method_26220((class_1922) w, p);
                if (shape.method_1110()) continue;
                float top = (float) (y + shape.method_1105(class_2350.class_2351.field_11052) - oy);
                if (top <= 1.3f) return top;
            }
            return -6f;
        });
    }

    /** Picture lying on the ground, cut along the blocks so it follows steps. */
    final void decal(Fx f, boolean glow, float x, float z, float size, float rot, int cell, int argb) {
        float c = (float) Math.cos(rot) * size, s = (float) Math.sin(rot) * size;
        decal(f, glow, x - c + s, z - s - c, 2f * c, 2f * s, -2f * s, 2f * c, cell, argb);
    }

    private final float[] poly = new float[64], cut = new float[64];

    /** Same for any parallelogram: corner, first side (picture left to right), second side (top to bottom). */
    final void decal(Fx f, boolean glow, float x0, float z0, float ax, float az, float bx, float bz, int cell, int argb) {
        if ((argb >>> 24) < 2) return;
        float det = ax * bz - az * bx;
        if (Math.abs(det) < 1e-6f) return;
        double p0x = wx(x0, z0), p0z = wz(x0, z0);
        double vax = ax * cos + az * sin, vaz = -ax * sin + az * cos, vbx = bx * cos + bz * sin, vbz = -bx * sin + bz * cos;
        double d = vax * vbz - vaz * vbx;
        double[] qx = {p0x, p0x + vax, p0x + vax + vbx, p0x + vbx}, qz = {p0z, p0z + vaz, p0z + vaz + vbz, p0z + vbz};
        double minX = Math.min(Math.min(qx[0], qx[1]), Math.min(qx[2], qx[3])), maxX = Math.max(Math.max(qx[0], qx[1]), Math.max(qx[2], qx[3]));
        double minZ = Math.min(Math.min(qz[0], qz[1]), Math.min(qz[2], qz[3])), maxZ = Math.max(Math.max(qz[0], qz[1]), Math.max(qz[2], qz[3]));
        for (int gx = (int) Math.floor(minX); gx <= (int) Math.floor(maxX); gx++)
            for (int gz = (int) Math.floor(minZ); gz <= (int) Math.floor(maxZ); gz++) {
                float h = column(gx, gz);
                if (h < -5f || h > 1.15f) continue;
                int n = 4;
                for (int i = 0; i < 4; i++) {
                    poly[i * 2] = (float) (qx[i] - gx);
                    poly[i * 2 + 1] = (float) (qz[i] - gz);
                }
                n = clip(n, 0, 0f, 1f);
                n = clip(n, 0, 1f, -1f);
                n = clip(n, 1, 0f, 1f);
                n = clip(n, 1, 1f, -1f);
                if (n < 3) continue;
                float py = (float) (oy + h + 0.012 - cy);
                for (int i = 1; i + 1 < n; i += 2) {
                    int[] k = {0, i, i + 1, Math.min(i + 2, n - 1)};
                    for (int j : k) {
                        double px = poly[j * 2] + gx, pz = poly[j * 2 + 1] + gz, rx = px - p0x, rz = pz - p0z;
                        float u = (float) ((rx * vbz - rz * vbx) / d), v = (float) ((vax * rz - vaz * rx) / d);
                        f.groundVertex(glow, (float) (px - cx), py, (float) (pz - cz), cell, Math.max(0f, Math.min(1f, u)), Math.max(0f, Math.min(1f, v)), argb);
                    }
                }
            }
    }

    private int clip(int n, int axis, float at, float side) {
        int out = 0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float a = (poly[i * 2 + axis] - at) * side, b = (poly[j * 2 + axis] - at) * side;
            if (a >= 0f) {
                cut[out * 2] = poly[i * 2];
                cut[out++ * 2 + 1] = poly[i * 2 + 1];
            }
            if (a >= 0f != b >= 0f) {
                float k = a / (a - b);
                cut[out * 2] = poly[i * 2] + (poly[j * 2] - poly[i * 2]) * k;
                cut[out++ * 2 + 1] = poly[i * 2 + 1] + (poly[j * 2 + 1] - poly[i * 2 + 1]) * k;
            }
        }
        System.arraycopy(cut, 0, poly, 0, out * 2);
        return out;
    }

    // ------------------------------------------------------------------ time and easing

    /** True in the one step in which the scene passes this moment. */
    final boolean at(float time) {
        return before <= time && t > time;
    }

    final boolean during(float from, float to) {
        return t >= from && t < to;
    }

    /** How many things to spawn this step at this rate per second. */
    final int count(float perSecond, float dt) {
        float n = perSecond * dt * detail;
        int k = (int) n;
        return rnd.nextFloat() < n - k ? k + 1 : k;
    }

    final int burst(int n) {
        return Math.max(1, Math.round(n * detail));
    }

    static float clamp(float v) {
        return v < 0f ? 0f : Math.min(v, 1f);
    }

    /** 0 before a, 1 after b, straight between. */
    static float seg(float t, float a, float b) {
        return clamp((t - a) / (b - a));
    }

    static float lerp(float a, float b, float k) {
        return a + (b - a) * k;
    }

    static float smooth(float k) {
        return k * k * (3f - 2f * k);
    }

    static float out3(float k) {
        k = 1f - k;
        return 1f - k * k * k;
    }

    static float in2(float k) {
        return k * k;
    }

    static float in3(float k) {
        return k * k * k;
    }

    static float outBack(float k) {
        k -= 1f;
        return 1f + 2.9f * k * k * k + 1.9f * k * k;
    }

    static float outElastic(float k) {
        return k <= 0f ? 0f : k >= 1f ? 1f : (float) (Math.pow(2, -9 * k) * Math.sin((k * 9 - 0.75) * TAU / 3) + 1);
    }

    static float outBounce(float k) {
        if (k < 1 / 2.75f) return 7.5625f * k * k;
        if (k < 2 / 2.75f) return 7.5625f * (k -= 1.5f / 2.75f) * k + 0.75f;
        if (k < 2.5 / 2.75) return 7.5625f * (k -= 2.25f / 2.75f) * k + 0.9375f;
        return 7.5625f * (k -= 2.625f / 2.75f) * k + 0.984375f;
    }

    static float sin(float a) {
        return (float) Math.sin(a);
    }

    static float cos(float a) {
        return (float) Math.cos(a);
    }

    final float rr(float a, float b) {
        return a + (b - a) * rnd.nextFloat();
    }

    // ------------------------------------------------------------------ sound

    /** One of the mod's own sounds (assets/hook/sounds.json). */
    final void sound(String name, float vol, float pitch, float x, float y, float z) {
        play(name, class_3414.method_47908(class_2960.method_60655("hook", "killfx." + name)), vol, pitch, x, y, z);
    }

    private final List<Noise> noises = new ArrayList<>();

    /** Fades these sounds out early. */
    final void hush(String... names) {
        for (Noise n : noises) for (String s : names) if (n.name.equals(s)) n.quiet = true;
    }

    final void play(class_3414 sound, float vol, float pitch, float x, float y, float z) {
        play("", sound, vol, pitch, x, y, z);
    }

    private void play(String name, class_3414 sound, float vol, float pitch, float x, float y, float z) {
        if (volume * vol <= 0.01f) return;
        try {
            Noise n = new Noise(this, name, sound, Math.min(1f, vol * volume), pitch, wx(x, z), oy + y, wz(x, z));
            noises.add(n);
            class_310.method_1551().method_1483().method_4873(n);
        } catch (Throwable ignored) {
            // a missing sound never stops the picture
        }
    }

    /** One of the game's own sounds, kept close enough to be heard. */
    final void real(String id, float vol, float pitch, float x, float y, float z) {
        play(class_3414.method_47908(class_2960.method_60656(id)), vol, pitch, Math.max(-5f, Math.min(5f, x * 0.5f)), Math.min(4f, y * 0.5f), Math.max(-3f, Math.min(5f, z * 0.5f)));
    }

    // ------------------------------------------------------------------ big effects

    private final List<float[]> lamps = new ArrayList<>(), shocks = new ArrayList<>();
    private final List<Crater> craters = new ArrayList<>();
    /** How hard the ground shakes now, 0..1. */
    float shaking;

    final void shake(float much) {
        shaking = Math.min(1f, Math.max(shaking, much) + 0.15f * much);
    }

    /** Short flash that lights up everything around. */
    final void lamp(float x, float y, float z, int rgb, float strength, float radius, float life) {
        lamps.add(new float[]{x, y, z, Float.intBitsToFloat(rgb & 0xFFFFFF), strength, radius, life, 0f});
    }

    /** Pressure wave that bends the air. */
    final void shock(float x, float y, float z, float radius, float strength, float life) {
        shocks.add(new float[]{x, y, z, radius, strength, life, 0f});
    }

    /** The ground breaks: blocks stand up around the spot and sink back later. */
    final void crater(float x, float z, float radius, float life) {
        Crater c = new Crater();
        c.x = x;
        c.z = z;
        c.r = radius;
        c.life = life;
        c.seed = rnd.nextInt(1000);
        craters.add(c);
    }

    static final class Crater {
        float x, z, r, life, age;
        int seed;

        void draw(Fx f, Scene s) {
            float sink = smooth(seg(age, life - 0.7f, life)), g0 = s.ground(x, z);
            s.decal(f, false, x, z, r * 1.9f, seed, Fx.CRACK, Fx.a(0.95f * (1f - sink), 0xFFFFFF));
            s.decal(f, false, x, z, r * 0.8f, 0f, Fx.SHADOW, Fx.a(0.75f * (1f - sink), 0xFFFFFF));
            Random q = new Random(seed);
            for (int ring = 0; ring < 3; ring++) {
                int n = Math.max(5, Math.round((6 + ring * 5) * Math.min(1.9f, r / 1.8f)));
                for (int i = 0; i < n; i++) {
                    float a = (i + q.nextFloat() * 0.5f) * TAU / n + ring, far = r * (0.46f + ring * 0.3f + q.nextFloat() * 0.12f), size = Math.min(0.62f, r * 0.3f) * (1f - ring * 0.14f) * (0.75f + 0.5f * q.nextFloat()), tilt = 0.45f + 0.5f * q.nextFloat(), roll = q.nextFloat() - 0.5f;
                    float k = outBack(seg(age, ring * 0.045f, ring * 0.045f + 0.13f)) * (1f - sink);
                    if (k <= 0.01f) continue;
                    float px = x + cos(a) * far, pz = z + sin(a) * far, g = s.ground(px, pz);
                    if (Math.abs(g - g0) > 1.2f) continue;
                    f.push();
                    f.m.translate(px, g + size * (-0.62f + 0.75f * k), pz).rotateY((float) Math.atan2(cos(a), sin(a)) + roll * 0.6f).rotateX(-tilt * k).rotateZ(roll * 0.7f).scale(size, size * 0.8f, size);
                    if (s.soil != null) f.block(s.soil);
                    else f.box(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, s.groundRgb);
                    f.pop();
                }
            }
        }
    }

    /** A real explosion: flash, pressure wave, fire that turns into black smoke, burning pieces. */
    final void fireball(float x, float y, float z, float s) {
        fireball(x, y, z, s, 0xFFB066, 0xFF6A20, 0xFFEBB0, 0xFF3404, 0x4A4440, 1);
    }

    /** The same blast out of any colour. */
    final void fireball(float x, float y, float z, float s, int rgb) {
        int dark = Fx.mix(rgb, 0x100C14, 0.55f);
        fireball(x, y, z, s, Fx.mix(rgb, 0xFFFFFF, 0.35f), rgb, Fx.mix(rgb, 0xFFFFFF, 0.75f), dark, Fx.mix(rgb, 0x141218, 0.82f), 2);
    }

    private void fireball(float x, float y, float z, float s, int warm, int rgb, int hot, int cold, int soot, int trail) {
        part(Fx.GLOW, true).at(x, y, z).size(s * 4f, s * 2f).life(0.2f).color(0xFFFFFFFF, Fx.a(0.5f, warm)).fadeIn(0.01f);
        part(Fx.FLARE, true).at(x, y, z).size(s * 3.2f, s * 4.5f).life(0.16f).spin(rr(0f, 3f), 2f).color(0xFFFFFFFF, Fx.a(0.25f, warm)).fadeIn(0.01f);
        lamp(x, y + 0.5f, z, warm, 2.6f, 6f + 5f * s, 0.55f);
        lamp(x, y + 1f, z, rgb, 1.2f, 5f + 4f * s, 1.3f);
        shock(x, y, z, 5f + 4f * s, 0.045f, 0.5f);
        wave(x, 0f, z, s, 5f * s + 2f, 0.55f, Fx.SHOCK, warm, true);
        shake(0.45f + 0.25f * s);
        for (int i = burst(Math.round(34 + 22 * s)); i > 0; i--) {
            float a = rr(0f, TAU), e = rr(-0.2f, 1.45f), v = rr(1.5f, 8f) * (0.5f + 0.5f * s), c = cos(e);
            part(Fx.FLAME, true).at(x, y, z).vel(cos(a) * c * v, sin(e) * v, sin(a) * c * v).drag(3.6f).size(s * rr(0.35f, 0.7f), s * rr(0.7f, 1.2f)).spin(rr(0f, 6f), rr(-2.5f, 2.5f)).life(rr(0.3f, 0.75f)).color(Fx.a(1f, hot), Fx.a(0.38f, cold)).fadeIn(0.02f);
        }
        for (int i = burst(Math.round(20 + 16 * s)); i > 0; i--) {
            float a = rr(0f, TAU), e = rr(-0.1f, 1.45f), v = rr(1f, 6.5f) * (0.5f + 0.5f * s), c = cos(e);
            smoke(x, y + 0.2f, z).vel(cos(a) * c * v, sin(e) * v + 1.6f, sin(a) * c * v).drag(2.1f).fall(-1.2f).size(s * 0.5f, s * rr(1.2f, 2.3f)).life(rr(1f, 2.1f)).color(Fx.a(0.88f, soot), 0x00181616).fadeIn(0.1f);
        }
        sparks(x, y, z, Math.round(30 + 20 * s), 9f + 4f * s, Fx.a(1f, hot), Fx.a(1f, rgb));
        for (int i = burst(Math.round(5 + 3 * s)); i > 0; i--) {
            float a = rr(0f, TAU), v = rr(3f, 8f);
            Bit b = bit(Bit.CUBE, x, y + 0.2f, z, cos(a) * v, rr(5f, 11f), sin(a) * v, rr(0.08f, 0.18f), 0x2A2018, rr(1.1f, 1.8f));
            b.trail = trail;
        }
    }

    /** Lightning between two points, jumps to a new shape many times a second. */
    final void bolt(Fx f, float x0, float y0, float z0, float x1, float y1, float z1, float wide, float wild, int rgb, float alpha, int seed) {
        if (alpha <= 0.01f) return;
        Random q = new Random((long) (t * 26f) * 7919L + seed);
        float px = x0, py = y0, pz = z0;
        int n = 9;
        for (int i = 1; i <= n; i++) {
            float k = i / (float) n, w = i == n ? 0f : wild;
            float nx = lerp(x0, x1, k) + (q.nextFloat() - 0.5f) * w, ny = lerp(y0, y1, k) + (q.nextFloat() - 0.5f) * w * 0.6f, nz = lerp(z0, z1, k) + (q.nextFloat() - 0.5f) * w;
            f.streak(true, px, py, pz, nx, ny, nz, wide * 5f, wide * 5f, Fx.GLOW, Fx.a(alpha * 0.45f, rgb), Fx.a(alpha * 0.45f, rgb), false);
            f.beam(px, py, pz, nx, ny, nz, wide, Fx.a(alpha, 0xFFFFFF));
            if (i < n && q.nextInt(3) == 0) f.beam(nx, ny, nz, nx + (q.nextFloat() - 0.5f) * wild * 2f, ny - q.nextFloat() * wild, nz + (q.nextFloat() - 0.5f) * wild * 2f, wide * 0.5f, Fx.a(alpha * 0.8f, rgb));
            px = nx;
            py = ny;
            pz = nz;
        }
        f.glow(x1, y1, z1, wide * 14f, Fx.a(alpha * 0.8f, rgb));
    }

    // ------------------------------------------------------------------ particles

    static final int MAX_PARTS = 2600;
    final List<Part> parts = new ArrayList<>();

    static final class Part {
        float x, y, z, vx, vy, vz, size0 = 0.2f, size1 = 0.2f, rot, spin, drag, fall, life = 1f, age, stretch, bounce = -1f, in = 0.08f, flicker, swirl;
        int cell, c0 = -1, c1 = -1;
        boolean glow, lit, flutter;

        Part at(float x, float y, float z) { this.x = x; this.y = y; this.z = z; return this; }

        Part vel(float x, float y, float z) { vx = x; vy = y; vz = z; return this; }

        Part size(float a, float b) { size0 = a; size1 = b; return this; }

        Part life(float l) { life = l; return this; }

        /** Colours at birth and at the end, with alpha. */
        Part color(int a, int b) { c0 = a; c1 = b; return this; }

        Part drag(float d) { drag = d; return this; }

        Part fall(float g) { fall = g; return this; }

        Part spin(float r, float s) { rot = r; spin = s; return this; }

        Part stretch(float s) { stretch = s; return this; }

        Part bounce(float b) { bounce = b; return this; }

        Part swirl(float s) { swirl = s; return this; }

        Part fadeIn(float k) { in = k; return this; }

        Part flicker(float f) { flicker = f; return this; }

        Part lit() { lit = true; return this; }

        Part flutter() { flutter = true; return this; }

        boolean step(Scene s, float dt) {
            if ((age += dt) >= life) return false;
            if (drag > 0f) {
                float k = (float) Math.exp(-drag * dt);
                vx *= k; vy *= k; vz *= k;
            }
            vy -= fall * dt;
            if (swirl != 0f) {
                float c = cos(swirl * dt), n = sin(swirl * dt), ax = vx * c - vz * n;
                vz = vx * n + vz * c;
                vx = ax;
            }
            if (flutter) {
                vx += sin(age * 7f + rot * 9f) * 5f * dt;
                vz += cos(age * 6f + rot * 7f) * 5f * dt;
            }
            x += vx * dt;
            y += vy * dt;
            z += vz * dt;
            rot += spin * dt;
            if (bounce >= 0f && vy < 0f) {
                float g = s.ground(x, z) + 0.03f;
                if (y < g && y > g - 1.2f) {
                    y = g;
                    vy = -vy * bounce;
                    vx *= 0.6f;
                    vz *= 0.6f;
                    spin *= 0.4f;
                    if (Math.abs(vy) < 0.4f) { vy = 0f; flutter = false; }
                }
            }
            return true;
        }
    }

    private static final Part SPARE = new Part();

    /** New particle; when too many are alive a dummy is returned that nobody sees. */
    final Part part(int cell, boolean glow) {
        Part p = parts.size() >= MAX_PARTS * detail ? SPARE : new Part();
        p.cell = cell;
        p.glow = glow;
        if (p != SPARE) parts.add(p);
        return p;
    }

    final Part smoke(float x, float y, float z) {
        return part(Fx.SMOKE + rnd.nextInt(4), false).at(x, y, z).spin(rnd.nextFloat() * TAU, rr(-0.8f, 0.8f)).lit();
    }

    final Part spark(float x, float y, float z) {
        return part(Fx.STREAK, true).at(x, y, z).stretch(0.06f).fall(14f).bounce(0.4f).size(0.05f, 0.02f).life(rr(0.35f, 0.9f)).color(0xFFFFE9A8, 0xFFFF5A14);
    }

    private Part[] order = new Part[256];
    private float[] depth = new float[256];

    private void drawParts(Fx f) {
        int n = 0;
        if (order.length < parts.size()) {
            order = new Part[parts.size() + 256];
            depth = new float[order.length];
        }
        for (int i = 0; i < parts.size(); i++) {
            Part p = parts.get(i);
            if (p.glow) drawPart(f, p);
            else order[n++] = p;
        }
        // see-through puffs from far to near
        final Fx g = f;
        java.util.Arrays.sort(order, 0, n, (a, b) -> Float.compare(dist(g, b), dist(g, a)));
        for (int i = 0; i < n; i++) drawPart(f, order[i]);
    }

    private static float dist(Fx f, Part p) {
        float x = f.tx(p.x, p.y, p.z), y = f.ty(p.x, p.y, p.z), z = f.tz(p.x, p.y, p.z);
        return x * x + y * y + z * z;
    }

    private static void drawPart(Fx f, Part p) {
        float k = p.age / p.life, fade = Math.min(1f, k / p.in) * Math.min(1f, (1f - k) * (p.lit ? 1.6f : 3f));
        if (p.flicker > 0f) fade *= 0.55f + 0.45f * sin(p.age * p.flicker + p.rot * 5f);
        int c = Fx.mix(p.c0, p.c1, k);
        c = c & 0xFFFFFF | (int) ((c >>> 24) * Math.max(0f, fade)) << 24;
        if ((c >>> 24) < 2) return;
        float px = f.tx(p.x, p.y, p.z), py = f.ty(p.x, p.y, p.z), pz = f.tz(p.x, p.y, p.z), size = lerp(p.size0, p.size1, p.lit ? out3(k) : k) * (p.lit || p.cell == Fx.FLAME ? 1.25f : 1f);
        if (p.lit) c = f.litSoft(c, px, py, pz);
        if (p.flutter || p.cell == Fx.WHITE) {
            // paper: turns and shows its edge
            float w = Math.abs(cos(p.age * 9f + p.rot * 4f));
            c = c & 0xFF000000 | Fx.mix(c, 0, 0.35f * (1f - w)) & 0xFFFFFF;
            f.sprite(p.glow, p.x, p.y, p.z, size, size * (0.25f + 0.75f * w), p.rot, p.cell, c, true);
            return;
        }
        if (p.stretch > 0f) {
            org.joml.Matrix4f m = f.m;
            float dx = (m.m00() * p.vx + m.m10() * p.vy + m.m20() * p.vz) * p.stretch, dy = (m.m01() * p.vx + m.m11() * p.vy + m.m21() * p.vz) * p.stretch, dz = (m.m02() * p.vx + m.m12() * p.vy + m.m22() * p.vz) * p.stretch;
            float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (l > 1e-4f) {
                float want = Math.max(size * 2f, Math.min(l, 2.5f)) / l;
                f.particle(p.glow, px, py, pz, size, 0f, dx * want, dy * want, dz * want, p.cell, c);
                return;
            }
        }
        f.particle(p.glow, px, py, pz, size, p.rot, 0f, 0f, 0f, p.cell, c);
    }

    // ------------------------------------------------------------------ ready-made bursts

    /** A body standing somewhere, following the ground. */
    final void stand(Fx f, Body who, float x, float y, float z, float turn, float[] pose) {
        f.push();
        f.m.translate(x, y + Math.max(-1f, ground(x, z)), z).rotateY(turn);
        who.draw(f, pose);
        f.pop();
    }

    /** Stars circling over a knocked out head. */
    final void dizzyStars(Fx f, float x, float y, float z, float r) {
        for (int i = 0; i < 5; i++) {
            float a = t * 4.5f + i * TAU / 5f;
            f.sprite(false, x + cos(a) * r, y + 0.08f * sin(t * 6f + i * 2f), z + sin(a) * r, 0.13f, 0.13f, t * 3f + i, Fx.STAR, 0xFFFFFFFF, true);
        }
    }

    /** Round cloud of dust rolling away over the ground. */
    final void dustRing(float x, float z, int n, float speed, float size, int rgb) {
        float g = ground(x, z);
        for (int i = burst(n); i > 0; i--) {
            float a = rnd.nextFloat() * TAU, v = speed * rr(0.7f, 1.15f);
            smoke(x + cos(a) * 0.3f, g + rr(0.1f, 0.35f), z + sin(a) * 0.3f).vel(cos(a) * v, rr(0.1f, 0.9f), sin(a) * v).drag(3.2f).size(size * 0.5f, size * rr(1.4f, 2.2f)).life(rr(0.7f, 1.4f)).color(Fx.a(0.62f, rgb), Fx.a(0f, rgb));
        }
    }

    final void sparks(float x, float y, float z, int n, float speed, int from, int to) {
        for (int i = burst(n); i > 0; i--) {
            float a = rnd.nextFloat() * TAU, e = rr(-0.5f, 1.3f), v = speed * rr(0.35f, 1f);
            spark(x, y, z).vel(cos(a) * cos(e) * v, sin(e) * v, sin(a) * cos(e) * v).color(from, to);
        }
    }

    /** Star-shaped flash with a ring: something got hit. */
    final void impact(float x, float y, float z, float size, int rgb) {
        float dim = Math.min(1f, 1f / (0.35f + size));
        part(Fx.FLARE, true).at(x, y, z).size(size * 1.4f, size * 1.9f).life(0.16f).spin(rnd.nextFloat() * 3f, 2f).color(Fx.a(dim, 0xFFFFFF), Fx.a(0.2f, rgb)).fadeIn(0.01f);
        part(Fx.GLOW, true).at(x, y, z).size(size * 1.3f, size * 0.6f).life(0.2f).color(Fx.a(dim * 0.9f, rgb), Fx.a(0f, rgb)).fadeIn(0.01f);
        part(Fx.SPEED, true).at(x, y, z).size(size * 0.8f, size * 2f).life(0.2f).spin(rnd.nextFloat() * 6f, 0f).color(0xD0FFFFFF, Fx.a(0f, rgb)).fadeIn(0.01f);
        wave(x, y, z, size * 0.2f, size * 2f, 0.28f, Fx.RING, rgb, false);
        lamp(x, y, z, rgb, 0.9f + 0.3f * size, 3f + 2.2f * size, 0.22f);
        if (size > 0.7f) shock(x, y, z, size * 2f, 0.014f + 0.01f * size, 0.3f);
        shake(0.13f * size);
    }

    /** Pieces of the block that was stood on. */
    final void chunks(float x, float z, int n, float speed) {
        float g = ground(x, z);
        for (int i = burst(n); i > 0; i--) {
            float a = rnd.nextFloat() * TAU, v = speed * rr(0.3f, 1f);
            bit(soil != null ? Bit.SOIL : Bit.CUBE, x + cos(a) * 0.4f, g + 0.2f, z + sin(a) * 0.4f, cos(a) * v, speed * rr(0.6f, 1.4f), sin(a) * v, rr(0.08f, 0.26f), Fx.mix(groundRgb, rnd.nextBoolean() ? 0 : 0xFFFFFF, rr(0f, 0.22f)), rr(0.9f, 1.9f));
        }
    }

    // ------------------------------------------------------------------ rings and words

    static final class Wave {
        float x, y, z, r0, r1, life, age;
        int cell, rgb;
        boolean flat;
    }

    static final class Word {
        int id;
        float x, y, z, size, rot, life, age, rise = 0.5f;
    }

    final List<Wave> waves = new ArrayList<>();
    final List<Word> words = new ArrayList<>();

    final void wave(float x, float y, float z, float r0, float r1, float life, int cell, int rgb, boolean flat) {
        Wave w = new Wave();
        w.x = x; w.y = y; w.z = z; w.r0 = r0; w.r1 = r1; w.life = life; w.cell = cell; w.rgb = rgb; w.flat = flat;
        waves.add(w);
    }

    final Word word(int id, float x, float y, float z, float size, float life) {
        Word w = new Word();
        w.id = id; w.x = x; w.y = y; w.z = z; w.size = size; w.life = life; w.rot = rr(-0.14f, 0.14f);
        words.add(w);
        return w;
    }

    private void drawWaves(Fx f) {
        for (Wave w : waves) {
            float k = w.age / w.life, r = lerp(w.r0, w.r1 * 1.25f, out3(k));
            int c = Fx.a((1f - k) * (1f - k) * 0.9f, w.rgb);
            if (w.flat) decal(f, true, w.x, w.z, r, w.age * 0.6f, w.cell, c);
            else f.sprite(true, w.x, w.y, w.z, r, r, 0f, w.cell, c, true);
        }
    }

    // ------------------------------------------------------------------ bouncing things

    final List<Bit> bits = new ArrayList<>();
    static final Studio.Style DYED = new Studio.Style().dye();
    private static final java.util.Map<String, Model.Part> PIECES = new java.util.HashMap<>();
    /** Things that look the same are drawn in one go. */
    private final java.util.Map<Model.Part, List<float[]>> piles = new java.util.LinkedHashMap<>();

    static Model.Part piece(String name) {
        return PIECES.computeIfAbsent(name, k -> Studio.part(k.substring(0, k.indexOf('.')), k.substring(k.indexOf('.') + 1)));
    }

    /** One more copy of this model where the matrix is now. */
    final void pile(Fx f, String name, int rgb) {
        piles.computeIfAbsent(piece(name), k -> new ArrayList<>()).add(f.copy(rgb));
    }

    final Bit bit(int kind, float x, float y, float z, float vx, float vy, float vz, float size, int rgb, float life) {
        Bit b = new Bit();
        b.kind = kind;
        b.x = x; b.y = y; b.z = z; b.vx = vx; b.vy = vy; b.vz = vz;
        b.size = size;
        b.rgb = rgb;
        b.life = life;
        b.rx = rnd.nextFloat() * TAU; b.ry = rnd.nextFloat() * TAU;
        b.sx = rr(-11f, 11f); b.sy = rr(-9f, 9f);
        if (bits.size() < 420) bits.add(b);
        return b;
    }

    static final class Bit {
        static final int CUBE = 0, SHARD = 1, CANDY = 2, LOLLI = 3, COIN = 4, TACO = 5, INGOT = 6, GIFT = 7, CAP = 8, PANEL = 9, SOIL = 10, DONUT = 11, BEAR = 12;
        /** Model of each kind, how high its middle lies at rest, and if it lies flat on its side. */
        private static final String[] LOOK = {null, "debris.shard", "party.candy", "party.lolli", "party.coin", "party.taco", "party.ingot", "party.gift", "debris.cap", "debris.panel", null, "party.donut", "party.bear"};
        private static final float[] REST = {0.5f, 0.17f, 0.33f, 0.1f, 0.09f, 0.28f, 0.2f, 0.5f, 0.06f, 0.14f, 0.5f, 0.16f, 0.26f};
        /** Its own model instead of the usual one for its kind. */
        String look;
        private float turnTo = Float.NaN;

        Bit look(String name, float rest) {
            look = name;
            this.rest = rest;
            return this;
        }

        private float rest = -1f;

        private String model() {
            return look != null ? look : LOOK[kind];
        }
        /** 1 = burns, 2 = smokes while it flies. */
        int trail;
        int kind, rgb, hits;
        float x, y, z, vx, vy, vz, rx, ry, sx, sy, size, life, age, fall = 19f, spring = 0.48f;

        boolean step(Scene s, float dt) {
            if ((age += dt) >= life) return false;
            vy -= fall * dt;
            x += vx * dt;
            y += vy * dt;
            z += vz * dt;
            rx += sx * dt;
            ry += sy * dt;
            if (trail > 0 && hits < 2) for (int i = s.count(55f, dt); i > 0; i--) {
                if (trail == 1) s.part(Fx.FLAME, true).at(x, y, z).vel(s.rr(-0.3f, 0.3f), s.rr(0f, 0.8f), s.rr(-0.3f, 0.3f)).size(size * 1.3f, 0.03f).spin(s.rr(0f, 6f), 2f).life(s.rr(0.2f, 0.4f)).color(0xFFFFE0A0, 0x80FF3A08);
                if (trail == 2 || i % 2 == 0) s.smoke(x, y, z).size(0.1f, s.rr(0.25f, 0.5f)).life(s.rr(0.5f, 1f)).color(0xA0605A56, 0x00282424);
            }
            float g = s.ground(x, z) + size * (hits == 0 ? 0.4f : rest >= 0f ? rest : REST[kind]);
            if (turnTo == turnTo) rx += (turnTo - rx) * Math.min(1f, dt * 12f);
            if (vy < 0f && y < g && y > g - 1.5f) {
                y = g;
                vy = -vy * spring;
                vx *= 0.68f;
                vz *= 0.68f;
                sx *= 0.6f;
                sy *= 0.6f;
                if (vy < 0.9f) {
                    vy = 0f;
                    vx *= 0.8f; vz *= 0.8f;
                    sx = sy = 0f;
                    // comes to rest on a side
                    if (turnTo != turnTo) turnTo = kind == LOLLI || kind == TACO || kind == BEAR ? (float) Math.floor(rx / PI) * PI + PI / 2f : model() != null && kind != GIFT && kind != INGOT ? Math.round(rx / PI) * PI : Math.round(rx / (PI / 2f)) * (PI / 2f);
                }
                hits++;
            }
            return true;
        }

        void draw(Fx f, Scene s) {
            float k = Math.min(1f, (life - age) / 0.3f) * Math.min(1f, age / 0.05f), r = size * smooth(k);
            // nothing in your face
            float px = f.tx(x, y, z), py = f.ty(x, y, z), pz = f.tz(x, y, z);
            r *= seg((float) Math.sqrt(px * px + py * py + pz * pz), 0.5f, 2f);
            if (!f.models && look != null) {
                // pieces that only exist as a detailed model
                if (kind == LOLLI) return;
                if (kind == CUBE) r *= 0.5f;
            }
            if (r < 0.004f) return;
            f.push();
            f.m.translate(x, y, z).rotateY(ry).rotateX(rx).scale(r);
            if (f.models && model() != null) {
                s.pile(f, model(), rgb);
                f.pop();
                return;
            }
            switch (kind) {
                case SHARD -> f.sheet(false, new float[]{-0.6f, 0f, -0.5f, 0.5f, 0f, -0.3f, 0.2f, 0f, 0.7f, -0.2f, 0f, 0.5f}, Fx.WHITE, Fx.a(0.6f, rgb), Fx.a(0.35f, 0xFFFFFF), true);
                case CANDY, DONUT, BEAR -> {
                    f.ball(0f, 0f, 0f, 0.42f, 0.42f, 0.5f, (i, j) -> (j / 2 & 1) == 0 ? rgb : 0xFFF6EE, 6, 0.5f, 0.12f);
                    f.wedge(-0.06f, 0.06f, 0.42f, 0.5f, -0.06f, -0.06f, 0.06f, 0.42f, 0.5f, 0.06f, rgb, 0f, 0.1f);
                    for (int e = -1; e <= 1; e += 2) {
                        f.quad(-0.05f, 0f, 0.44f * e, 0.05f, 0f, 0.44f * e, 0.36f, 0.12f, 0.86f * e, -0.36f, -0.12f, 0.86f * e, 0xFFF6EE, 0.2f, 0.15f);
                        f.quad(0f, -0.05f, 0.44f * e, 0f, 0.05f, 0.44f * e, 0.12f, 0.34f, 0.84f * e, -0.12f, -0.34f, 0.84f * e, rgb, 0.2f, 0.15f);
                    }
                }
                case LOLLI -> {
                    f.box(-0.05f, -1.1f, -0.05f, 0.05f, 0f, 0.05f, 0xFDFDF6);
                    f.push();
                    f.m.translate(0f, 0.3f, 0f).rotateX(PI / 2f);
                    f.lathe(new float[]{0f, 0.2f, 0.36f, 0.5f, 0.5f, 0.36f, 0.2f, 0f}, new float[]{-0.13f, -0.13f, -0.12f, -0.06f, 0.06f, 0.12f, 0.13f, 0.13f}, 16, (i, j) -> ((j + (i > 3 ? 7 - i : i) * 2) / 2 & 1) == 0 ? rgb : 0xFFFFFF, 0.6f, 0.1f);
                    f.pop();
                }
                case COIN -> {
                    f.tube(0.5f, -0.07f, 0.5f, 0.07f, 14, 0xFFC928, 0.9f, 0.2f);
                    f.tube(0.33f, -0.09f, 0.33f, 0.09f, 14, 0xFFE27A, 0.9f, 0.25f);
                }
                case TACO -> {
                    for (int e = -1; e <= 1; e += 2) {
                        for (int i = 0; i < 8; i++) {
                            float a0 = PI * i / 8f, a1 = PI * (i + 1) / 8f;
                            f.quad(0f, -0.32f, 0f, cos(a0) * 0.62f, -0.32f + sin(a0) * 0.75f, 0.24f * e * sin(a0), cos(a1) * 0.62f, -0.32f + sin(a1) * 0.75f, 0.24f * e * sin(a1), 0f, -0.32f, 0f, 0xE8B04A, 0.1f, 0.05f);
                        }
                    }
                    f.box(-0.42f, -0.16f, -0.1f, 0.42f, 0.16f, 0.1f, 0x7A4424);
                    f.box(-0.4f, 0.12f, -0.15f, 0.4f, 0.3f, 0.12f, 0x57B83A);
                    f.box(-0.3f, 0.24f, -0.07f, -0.1f, 0.42f, 0.13f, 0xE23B2E);
                    f.box(0.06f, 0.24f, -0.1f, 0.26f, 0.42f, 0.09f, 0xE23B2E);
                    f.box(-0.12f, 0.26f, -0.12f, 0.06f, 0.38f, 0.1f, 0xFFD84A);
                }
                case INGOT -> f.wedge(-0.6f, 0.6f, -0.3f, 0.3f, -0.2f, -0.48f, 0.48f, -0.2f, 0.2f, 0.2f, rgb, 0.9f, 0.15f);
                case GIFT -> {
                    f.box(-0.5f, -0.5f, -0.5f, 0.5f, 0.4f, 0.5f, rgb, 0.15f, 0.05f);
                    f.box(-0.55f, 0.28f, -0.55f, 0.55f, 0.52f, 0.55f, rgb, 0.15f, 0.12f);
                    f.box(-0.12f, -0.52f, -0.56f, 0.12f, 0.54f, 0.56f, 0xFFF3C8);
                    f.box(-0.56f, -0.52f, -0.12f, 0.56f, 0.54f, 0.12f, 0xFFF3C8);
                    f.wedge(-0.3f, 0f, -0.07f, 0.07f, 0.54f, -0.34f, -0.1f, -0.07f, 0.07f, 0.8f, 0xFFF3C8, 0f, 0.1f);
                    f.wedge(0f, 0.3f, -0.07f, 0.07f, 0.54f, 0.1f, 0.34f, -0.07f, 0.07f, 0.8f, 0xFFF3C8, 0f, 0.1f);
                }
                case CAP -> f.lathe(new float[]{0f, 0.2f, 0.45f, 0.5f, 0f}, new float[]{0.14f, 0.12f, 0.06f, -0.04f, -0.04f}, 12, (i, j) -> i == 1 && j % 3 == 0 ? 0x33363C : 0xC9CED6, 0.9f, 0f);
                case PANEL -> f.wedge(-0.8f, 0.8f, -0.35f, 0.3f, -0.05f, -0.75f, 0.7f, -0.3f, 0.35f, 0.07f, rgb, 0.5f, 0f);
                case SOIL -> f.block(s.soil);
                default -> f.box(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, rgb);
            }
            f.pop();
        }
    }
}
