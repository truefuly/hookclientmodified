package hook.killfx;

/** A flying saucer swoops in, pulls the victim up its beam and shoots off into the sky. */
final class UfoScene extends Scene {
    private static final int BEAM = 0x6CFFD2, BLUE = 0x58B8FF;
    private static final float ON = 1.5f, LIFT = 2.05f, IN = 4.4f, OFF = 4.6f, GO = 5.15f, GONE = 5.8f;
    /** Size of the mother ship. */
    private static final float BIG = 1.5f;
    /** Moments the escorts fire. */
    private static final float[] SHOTS = {0.95f, 1.07f, 1.2f, 1.34f, 1.46f, 1.6f, 1.74f, 1.9f};
    private final float[] aimX = new float[SHOTS.length], aimZ = new float[SHOTS.length];
    private final float high;
    private final Body.Track look = new Body.Track().to(0f, 0f, "h 0 0 0")
        .to(0.45f, 0.2f, "h -10 45 0; ra 8 0 6 10; la 8 0 6 10").to(0.85f, 0.2f, "h -15 -45 0; ra 8 0 6 10; la 8 0 6 10")
        .to(1.3f, 0.25f, "h -62 0 0; t -10 0 0; ra 30 0 35 60; la 30 0 35 60; rl -6 0 6 0; ll 12 0 6 12")
        .to(1.75f, 0.2f, "h -70 0 0; t -14 0 0; ra 160 -20 30 35; la 160 -20 30 35; rl -14 0 10 5; ll 18 0 10 20");

    UfoScene(Place p) {
        super(p, 7.1f);
        this.high = Math.max(4.6f, Math.min(9.2f, ceiling - 3.4f));
        for (int i = 0; i < SHOTS.length; i++) {
            float a = i * 2.4f + 0.6f, r = 1.5f + (i % 3) * 0.75f;
            aimX[i] = cos(a) * r;
            aimZ[i] = sin(a) * r;
        }
    }

    private float sx, sy, sz;

    private void ship(float t) {
        float k = out3(seg(t, 0f, 1.55f)), far = 1f - k;
        sx = -15f * far + sin(k * PI) * 8f;
        sy = high + 24f * far * far + sin(k * PI) * 1.5f;
        sz = 36f * far;
        float calm = seg(t, 1.1f, 1.9f) * (1f - seg(t, GO - 0.1f, GO));
        sx += sin(t * 1.5f) * 0.28f * calm;
        sy += sin(t * 2.3f) * 0.2f * calm - smooth(seg(t, GO - 0.4f, GO)) * 0.9f;
        sz += cos(t * 1.9f) * 0.24f * calm;
        float z = in3(seg(t, GO, GONE));
        sx += 16f * z;
        sy += 62f * z;
        sz += 44f * z;
    }

    private float ex, ey, ez;

    /** Three small saucers: fly in with the big one, circle the victim and race off in different directions. */
    private void escort(int i, float t) {
        float in = out3(seg(t, 0.1f + i * 0.12f, 1.05f + i * 0.1f)), a = i * TAU / 3f + 0.7f + t * 0.9f, r = 4.6f + 0.4f * sin(t * 2f + i), go = in3(seg(t, GO - 0.25f + i * 0.09f, GO + 0.6f + i * 0.09f));
        float far = 1f - in, b = i * TAU / 3f + 0.4f;
        ex = cos(a) * r + (i - 1) * 14f * far + cos(b) * 60f * go;
        ey = Math.min(high - 0.6f, 3.6f + i * 0.45f) + 0.3f * sin(t * 3.1f + i * 2f) + 15f * far * far + 34f * go;
        ez = sin(a) * r + 34f * far + (Math.abs(sin(b)) + 0.5f) * 55f * go;
    }

    private void shoot(int i) {
        float x = aimX[i], z = aimZ[i], g = ground(x, z);
        escort(i % 3, t);
        sound("laser", 0.9f, rr(0.9f, 1.15f), ex, ey, ez);
        real("entity.generic.explode", 0.35f, rr(1.3f, 1.6f), x, 0f, z);
        impact(x, g + 0.2f, z, 1.1f, 0x7CFF6A);
        wave(x, 0f, z, 0.2f, 2.2f, 0.4f, Fx.SHOCK, 0x9CFF7A, true);
        chunks(x, z, 9, 5f);
        sparks(x, g + 0.2f, z, 16, 8f, 0xFFF0FFE0, 0xFF50FF30);
        for (int k = burst(9); k > 0; k--) {
            float a = rr(0f, TAU), v = rr(0.4f, 2f);
            smoke(x, g + 0.2f, z).vel(cos(a) * v, rr(1f, 4f), sin(a) * v).drag(2f).size(0.25f, rr(0.7f, 1.2f)).life(rr(0.7f, 1.4f)).color(0xB0605850, 0x00302C2A);
        }
    }

    private static final float[][] TEMPO = {{0f, 1.9f}, {0.9f, 1.5f}, {1.9f, 1.4f}, {2.6f, 2f}, {4.1f, 2f}, {4.6f, 1.4f}, {5.2f, 1.1f}, {5.9f, 1.2f}, {7.1f, 1.8f}};

    @Override
    float[][] tempo() {
        return TEMPO;
    }

    @Override
    void update(float dt) {
        ship(t);
        for (int i = 0; i < SHOTS.length; i++) if (at(SHOTS[i])) shoot(i);
        if (at(0.02f)) {
            sound("ufo_hum", 0.9f, 1f, 0f, high, 0f);
            sound("ufo_arrive", 1f, 1f, 0f, high, 2f);
            real("entity.lightning_bolt.thunder", 0.5f, 0.7f, 0f, high, 3f);
        }
        if (t < 1.4f) shaking = Math.max(shaking, 0.36f * seg(t, 0f, 0.5f) * (1f - seg(t, 0.9f, 1.4f)));
        if (at(0.95f)) {
            // it brakes hard over the spot
            dustRing(0f, 0f, 30, 7f, 0.5f, Fx.mix(groundRgb, 0xE8E0D0, 0.6f));
            shock(sx, sy, sz, 9f, 0.03f, 0.5f);
        }
        if (at(ON)) {
            real("block.beacon.activate", 0.9f, 1.3f, 0f, 2f, 0f);
            lamp(0f, 1.5f, 0f, BEAM, 2f, 14f, 0.5f);
            shake(0.35f);
        }
        if (during(ON, OFF) && (int) (t * 9f) != (int) (before * 9f) && rnd.nextInt(3) != 0) {
            sound("zap", 0.45f, rr(0.8f, 1.4f), 0f, 1f, 0f);
            lamp(rr(-2f, 2f), 1f, rr(-2f, 2f), 0xBFF0FF, 0.9f, 7f, 0.12f);
        }
        if (at(ON - 0.05f)) sound("ufo_beam", 0.9f, 1f, 0f, 1f, 0f);
        if (at(IN - 0.05f)) {
            sound("ufo_gulp", 1f, 1f, 0f, high, 0f);
            impact(sx, sy - 1.1f, sz, 2.4f, BEAM);
            wave(sx, sy - 0.6f, sz, 0.6f, 5f, 0.6f, Fx.RING, BEAM, false);
            for (int i = burst(40); i > 0; i--) {
                float a = rr(0f, TAU), v = rr(2f, 6f);
                part(Fx.FLARE, true).at(sx, sy - 0.7f, sz).vel(cos(a) * v, rr(-2f, 1f), sin(a) * v).drag(2f).size(0.22f, 0.02f).life(rr(0.5f, 1f)).color(0xFFFFFFFF, Fx.a(0.6f, BEAM)).flicker(26f);
            }
        }
        if (at(GO - 0.05f)) {
            sound("ufo_zip", 1f, 1f, 0f, high, 0f);
            sound("boom", 1f, 1.15f, 0f, high, 0f);
            wave(sx, sy, sz, 1f, 14f, 0.6f, Fx.SHOCK, BLUE, false);
            wave(0f, 0f, 0f, 1f, 11f, 0.7f, Fx.SHOCK, BEAM, true);
            shock(sx, sy, sz, 16f, 0.06f, 0.7f);
            lamp(sx, sy, sz, 0xBFE4FF, 2.6f, 22f, 0.5f);
            shake(0.8f);
            chunks(0f, 0f, 22, 6f);
            for (int i = burst(60); i > 0; i--) {
                // air tears into lines where it was
                float a = rr(0f, TAU), r = rr(0.5f, 5f), v = rr(10f, 30f);
                part(Fx.STREAK, true).at(sx + cos(a) * r, sy + rr(-1f, 1f), sz + sin(a) * r).vel(16f / 77f * v, 62f / 77f * v, 44f / 77f * v).drag(1.2f).stretch(0.16f).size(0.09f, 0.02f).life(rr(0.3f, 0.7f)).color(0xFFFFFFFF, Fx.a(0.5f, i % 2 == 0 ? BEAM : BLUE));
            }
            dustRing(0f, 0f, 40, 10f, 0.6f, Fx.mix(groundRgb, 0xE8E0D0, 0.6f));
        }
        if (at(IN)) hush("ufo_beam");
        if (at(GONE)) {
            hush("ufo_hum");
            sound("twinkle", 0.6f, 1.15f, 0f, 14f, 8f);
            sound("boom", 0.7f, 0.8f, 0f, 14f, 8f);
            lamp(0f, 14f, 8f, 0xCFE8FF, 1.2f, 34f, 0.45f);
            part(Fx.FLARE, true).at(sx, sy, sz).size(13f, 0.5f).life(0.8f).spin(0f, 1.6f).color(0xFFFFFFFF, Fx.a(0.8f, BEAM)).fadeIn(0.1f);
            part(Fx.GLOW, true).at(sx, sy, sz).size(12f, 1f).life(0.6f).color(0xFFFFFFFF, Fx.a(0.2f, BLUE));
        }
        // glowing wake while it flies fast
        if (t < 1.2f || t > GO && t < GONE) {
            for (int i = count(150f, dt); i > 0; i--) {
                float k = rnd.nextFloat();
                ship(t - dt * k);
                part(Fx.GLOW, true).at(sx + rr(-3f, 3f), sy + rr(-0.4f, 0.3f), sz + rr(-3f, 3f)).size(0.85f, 0.08f).life(rr(0.35f, 0.8f)).color(Fx.a(0.7f, i % 2 == 0 ? BEAM : BLUE), Fx.a(0f, 0x7A5CFF));
            }
            ship(t);
        }
        if (during(ON + 0.1f, OFF)) {
            // light motes spiral up the beam
            for (int i = count(120f, dt); i > 0; i--) {
                float a = rr(0f, TAU), r = rr(0.5f, 3.2f), v = rr(3.4f, 6.5f);
                part(rnd.nextInt(4) == 0 ? Fx.FLARE : Fx.SPARK, true).at(cos(a) * r, rr(0f, 0.6f), sin(a) * r).vel(-sin(a) * 3.2f - cos(a) * r * 0.4f, v, cos(a) * 3.2f - sin(a) * r * 0.4f).swirl(3.4f)
                    .size(rr(0.05f, 0.14f), 0.02f).life((high - 0.6f) / v).color(0xFFFFFFFF, Fx.a(0.9f, i % 3 == 0 ? BLUE : BEAM)).flicker(21f);
            }
            // dust is sucked in and whirls around
            for (int i = count(62f, dt); i > 0; i--) {
                float a = rr(0f, TAU), r = rr(2.8f, 5f), g = ground(cos(a) * r, sin(a) * r);
                int c = Fx.mix(groundRgb, 0xCFE8DC, rr(0.35f, 0.7f));
                smoke(cos(a) * r, g + rr(0.1f, 0.3f), sin(a) * r).vel(-sin(a) * 5.5f - cos(a) * 2f, rr(0.2f, 1.1f), cos(a) * 5.5f - sin(a) * 2f).swirl(2.3f).drag(0.9f).size(0.22f, rr(0.5f, 0.9f)).life(rr(0.7f, 1.3f)).color(Fx.a(0.5f, c), Fx.a(0f, c));
            }
        }
        if (t > ON + 0.2f && t < OFF && (int) (t * 2.6f) != (int) (before * 2.6f)) wave(0f, 0f, 0f, 5f, 0.8f, 0.7f, Fx.RING, BEAM, true);
    }

    @Override
    void draw(Fx f) {
        ship(t);
        float beam = out3(seg(t, ON, ON + 0.45f)) * (1f - seg(t, OFF - 0.12f, OFF + 0.12f));
        float flick = 0.86f + 0.14f * sin(t * 43f) * sin(t * 17f);
        if (beam > 0.01f) {
            f.light(sx * 0.5f, high * 0.4f, sz * 0.5f, BEAM, 1f * beam * flick, 11f);
            f.light(0f, 0.9f, 0f, BEAM, 0.5f * beam, 6f);
        }
        f.light(sx, sy - 2f, sz, BLUE, 0.7f, 9f);

        // the ground lights up
        if (beam > 0.01f) {
            decal(f, true, 0f, 0f, 5f * beam, 0f, Fx.GLOW, Fx.a(0.4f * beam * flick, BEAM));
            decal(f, true, 0f, 0f, 3.3f, t * 1.4f, Fx.TECH, Fx.a(0.75f * beam, BEAM));
            decal(f, true, 0f, 0f, 3.8f, -t * 2.6f, Fx.SWIRL, Fx.a(0.4f * beam, 0xBFFFF0));
        }
        // the crop circle that stays behind
        if (t > OFF) decal(f, true, 0f, 0f, 3.3f, OFF * 1.4f, Fx.TECH, Fx.a(0.65f * (1f - seg(t, GONE + 0.2f, 7f)), BEAM));
        if (beam > 0.3f) for (int i = 0; i < 3; i++) {
            float a = i * TAU / 3f + (int) (t * 7f) * 1.3f, r = 3f + sin(a * 5f);
            if (((int) (t * 14f) + i) % 3 == 0) continue;
            float gx = cos(a) * r, gz = sin(a) * r;
            bolt(f, sx + cos(a) * 3f, sy - 0.5f, sz + sin(a) * 3f, gx, ground(gx, gz) + 0.05f, gz, 0.035f, 1.1f, 0x9CE8FF, beam, i);
        }
        for (int i = 0; i < SHOTS.length; i++) {
            float k = seg(t, SHOTS[i] - 0.1f, SHOTS[i] + 0.05f);
            if (k <= 0f || k >= 1f) continue;
            escort(i % 3, SHOTS[i] - 0.1f);
            float g = ground(aimX[i], aimZ[i]), a = in2(k), b = Math.min(1f, a + 0.45f);
            float x0 = lerp(ex, aimX[i], a), y0 = lerp(ey, g, a), z0 = lerp(ez, aimZ[i], a), x1 = lerp(ex, aimX[i], b), y1 = lerp(ey, g, b), z1 = lerp(ez, aimZ[i], b);
            f.streak(true, x0, y0, z0, x1, y1, z1, 0.5f, 0.5f, Fx.GLOW, 0xC050FF40, 0xC050FF40, false);
            f.beam(x0, y0, z0, x1, y1, z1, 0.07f, 0xFFF0FFE0);
            f.light(x1, y1, z1, 0x60FF50, 1f, 6f);
        }
        if (t < GO + 0.9f) for (int i = 0; i < 3; i++) small(f, i);
        beam(f, beam, flick);
        stones(f, beam);
        victim(f);
        if (t < GONE) saucer(f);
    }

    private void beam(Fx f, float on, float flick) {
        if (on <= 0.01f) return;
        float top = sy - 0.62f * BIG, low = lerp(top - 0.4f, -0.1f, out3(seg(t, ON, ON + 0.4f))), wide = 3.5f * (0.35f + 0.65f * on);
        f.push();
        // from the ship to the spot on the ground, even while it wobbles
        f.m.mul(new org.joml.Matrix4f(1f, 0f, 0f, 0f, sx / top, 1f, sz / top, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f));
        f.cone(true, wide, low, 1.25f, top, 40, Fx.a(0.09f * on * flick, BEAM), Fx.a(0.3f * on, BEAM), t * 0.9f, 0.65f);
        f.cone(true, wide * 0.72f, low, 0.9f, top, 32, Fx.a(0.05f * on, 0xA8FFE8), Fx.a(0.17f * on * flick, BEAM), -t * 1.5f, 0.5f);
        f.cone(true, wide * 0.36f, low, 0.45f, top, 24, Fx.a(0.03f * on * flick, 0xE0FFF6), Fx.a(0.13f * on, 0xE0FFF6), t * 2f, 0f);
        // rings of light climbing up
        for (int i = 0; i < 7; i++) {
            float k = (t * 0.75f + i / 7f) % 1f, y = lerp(low, top, k), r = lerp(wide, 1.25f, k);
            f.flat(true, 0f, y, 0f, r * 1.2f, t * 2f + i, Fx.RING, Fx.a(0.6f * on * sin(k * PI), i % 2 == 0 ? BEAM : 0xBFE8FF), false);
        }
        f.pop();
    }

    /** Bits of ground that float up with the victim. */
    private void stones(Fx f, float on) {
        if (on <= 0.01f) return;
        for (int i = 0; i < 26; i++) {
            float start = LIFT - 0.4f + i * 0.085f, k = seg(t, start, start + 1.7f);
            if (k <= 0f || k >= 1f) continue;
            float a = i * 2.4f + t * (2.2f + i % 3), r = lerp(1.2f + (i % 5) * 0.42f, 0.4f, k), s = 2f * (0.09f + (i % 4) * 0.05f) * Math.min(1f, (1f - k) * 4f) * Math.min(1f, k * 8f);
            f.push();
            f.m.translate(cos(a) * r, 0.1f + in2(k) * (high - 1.1f), sin(a) * r).rotateXYZ(t * 3f + i, t * 2f, i).scale(s);
            if (soil != null) f.block(soil);
            else f.box(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, groundRgb);
            f.pop();
        }
    }

    private void victim(Fx f) {
        if (t >= IN + 0.05f) return;
        float k = seg(t, LIFT, IN), lift = smooth(k) * (0.35f + 0.65f * k) * (high - 1.3f), small = 1f - 0.8f * smooth(seg(k, 0.5f, 1f));
        float warp = 1f + 0.3f * sin(k * 23f) * seg(k, 0.3f, 0.7f) + 0.7f * seg(k, 0.8f, 1f);
        float[] pose = Body.mix(look.get(t), Body.flail(t, 1f), seg(t, LIFT, LIFT + 0.4f));
        float spin = PI + 16f * k * k * k + 2f * k, shiver = t > ON && t < LIFT ? 0.025f * sin(t * 60f) : 0f;
        f.push();
        f.m.translate(lerp(0f, sx, k) + shiver, lift + 0.12f * sin(t * 5f) * seg(k, 0f, 0.1f), lerp(0f, sz, k)).rotateY(spin).translate(0f, 0.95f * small, 0f).rotateZ(0.35f * sin(t * 3.1f) * seg(k, 0f, 0.25f)).rotateX(-0.5f * seg(k, 0f, 0.4f) * sin(t * 2.3f))
            .scale(small / (float) Math.sqrt(warp), small * warp, small / (float) Math.sqrt(warp)).translate(0f, -0.95f, 0f);
        f.flash = 0.75f * seg(k, 0.75f, 1f);
        victim.draw(f, pose);
        f.flash = 0f;
        f.pop();
        if (k > 0f) f.glow(lerp(0f, sx, k), lift + small, lerp(0f, sz, k), 1.7f * small, Fx.a(0.35f * k, BEAM));
    }

    private void saucer(Fx f) {
        float ax = sx, ay = sy, az = sz, e = 0.03f;
        ship(t + e);
        float vx = (sx - ax) / e, vy = (sy - ay) / e, vz = (sz - az) / e;
        ship(t);
        float bankX = Math.max(-0.75f, Math.min(0.75f, vz * 0.022f)), bankZ = Math.max(-0.75f, Math.min(0.75f, -vx * 0.026f));
        float gulp = outElastic(seg(t, IN, IN + 0.7f)), fat = t > IN && t < IN + 0.7f ? 1f + 0.22f * (1f - gulp) : 1f, fast = seg(t, GO, GONE);
        f.push();
        f.m.translate(sx, sy, sz).rotateX(bankX + 0.07f * sin(t * 2.6f)).rotateZ(bankZ + 0.08f * sin(t * 2.1f + 1f)).scale(BIG * fat * (1f - 0.45f * fast), BIG * (2f - fat) * (1f + 1.6f * fast), BIG * fat * (1f - 0.45f * fast));

        // pilot and dome stand still, the hull turns under them
        pilot(f);
        f.push();
        f.m.rotateY(t * 1.5f);
        f.lathe(new float[]{0.86f, 1.02f, 1.55f, 2.75f, 3.12f}, new float[]{-0.6f, -0.52f, -0.44f, -0.16f, -0.04f}, 48,
            (i, j) -> i == 0 ? 0x3A4250 : (j / 4 + i & 1) == 0 ? 0x8E99AC : 0x7B869A, 0.9f, 0.04f);
        f.lathe(new float[]{3.12f, 3.26f, 3.26f, 3.12f}, new float[]{-0.04f, 0f, 0.1f, 0.14f}, 48, 0x2C3340, 0.8f, 0f);
        f.lathe(new float[]{3.12f, 2.7f, 1.9f, 1.42f, 1.3f}, new float[]{0.14f, 0.26f, 0.46f, 0.62f, 0.74f}, 48,
            (i, j) -> j % 6 == 0 && i < 3 ? 0x5A6578 : i == 1 ? 0xB9C4D6 : i == 3 ? 0x39414F : 0xA5B1C4, 1f, 0.04f);
        // chasing lights on the rim
        int n = 16;
        for (int i = 0; i < n; i++) {
            float a = i * TAU / n, x = cos(a) * 3.2f, z = sin(a) * 3.2f, on = 0.3f + 0.7f * Math.max(0f, sin(a * 3f - t * 13f));
            int c = t > IN ? Fx.hue(0.33f, 0.75f, 1f) : Fx.hue((i % 4) * 0.25f + 0.02f, 0.75f, 1f);
            f.ball(x, 0.05f, z, 0.13f, Fx.mix(0x20242C, c, on), 5, 0.4f, on);
            f.glow(x * 1.03f, 0.05f, z * 1.03f, 0.3f + 0.6f * on, Fx.a(0.75f * on, c));
        }
        for (int i = 0; i < 3; i++) {
            float a = i * TAU / 3f, x = cos(a) * 1.95f, z = sin(a) * 1.95f;
            f.ball(x, -0.4f, z, 0.42f, 0.3f, 0.42f, (p, q) -> 0xFFB03A, 7, 0.6f, 0.75f);
            f.glow(x, -0.62f, z, 0.95f, Fx.a(0.5f + 0.2f * sin(t * 9f + i), 0xFFA030));
        }
        f.pop();

        // emitter
        float beam = seg(t, ON - 0.5f, ON) * (1f - seg(t, OFF, OFF + 0.3f));
        f.push();
        f.m.translate(0f, -0.61f, 0f);
        f.tube(0.86f, 0f, 0.86f, 0.05f, 30, Fx.mix(0x2A4A48, 0xD8FFF4, beam), 0.3f, 0.3f + 0.7f * beam);
        f.pop();
        f.glow(0f, -0.75f, 0f, 1f + 1.5f * beam, Fx.a(0.35f + 0.6f * beam, BEAM));

        // dome: glass over the pilot, a ring at its foot and an antenna
        f.lathe(new float[]{1.36f, 1.4f, 1.32f}, new float[]{0.64f, 0.74f, 0.84f}, 32, 0xD9A441, 1f, 0.05f);
        for (int i = 0; i < 7; i++) {
            float a0 = i * PI / 14f, a1 = (i + 1) * PI / 14f;
            for (int j = 0; j < 24; j++) {
                float b0 = j * TAU / 24f, b1 = (j + 1) * TAU / 24f, r0 = cos(a0) * 1.3f, r1 = cos(a1) * 1.3f, y0 = 0.8f + sin(a0) * 1.22f, y1 = 0.8f + sin(a1) * 1.22f;
                int c = Fx.a(0.15f + (i == 4 && j > 14 && j < 19 ? 0.5f : 0f) + 0.1f * (i == 0 ? 1 : 0), 0xA8F0FF);
                f.sheet(false, new float[]{cos(b0) * r0, y0, sin(b0) * r0, cos(b1) * r0, y0, sin(b1) * r0, cos(b1) * r1, y1, sin(b1) * r1, cos(b0) * r1, y1, sin(b0) * r1}, Fx.WHITE, c, c, true);
            }
        }
        f.bar(0f, 2f, 0f, 0f, 2.6f, 0f, 0.025f, 0xC8D0DC, 0.8f, 0f);
        float blink = sin(t * 10f) > 0.2f ? 1f : 0.2f;
        f.ball(0f, 2.66f, 0f, 0.09f, Fx.mix(0x401010, 0xFF3A30, blink), 5, 0.3f, blink);
        f.glow(0f, 2.66f, 0f, 0.6f, Fx.a(0.8f * blink, 0xFF3A30));
        f.pop();
    }

    private void small(Fx f, int i) {
        float e = 0.03f;
        escort(i, t);
        float ax = ex, ay = ey, az = ez;
        escort(i, t + e);
        float vx = (ex - ax) / e, vz = (ez - az) / e;
        int c = i == 0 ? 0x8CFF5A : i == 1 ? 0xFF5AC8 : 0xFFB84A;
        f.push();
        f.m.translate(ax, ay, az).rotateX(Math.max(-0.8f, Math.min(0.8f, vz * 0.035f))).rotateZ(Math.max(-0.8f, Math.min(0.8f, -vx * 0.035f))).rotateY(t * 3f);
        f.lathe(new float[]{0f, 0.3f, 0.95f, 1.1f}, new float[]{-0.22f, -0.2f, -0.06f, 0f}, 26, (p, q) -> (q / 2 & 1) == 0 ? 0x7C889C : 0x667186, 0.9f, 0.03f);
        f.lathe(new float[]{1.1f, 0.95f, 0.45f}, new float[]{0f, 0.08f, 0.22f}, 26, (p, q) -> 0xAEB9CC, 1f, 0.03f);
        f.ball(0f, 0.2f, 0f, 0.44f, 0.4f, 0.44f, (p, q) -> Fx.mix(0x203038, c, 0.55f), 9, 1f, 0.45f);
        for (int k = 0; k < 8; k++) {
            float a = k * TAU / 8f, on = 0.4f + 0.6f * Math.max(0f, sin(a * 2f - t * 18f));
            f.glow(cos(a) * 1.1f, 0.02f, sin(a) * 1.1f, 0.14f + 0.2f * on, Fx.a(0.9f * on, c));
        }
        f.glow(0f, -0.3f, 0f, 0.9f, Fx.a(0.6f, c));
        f.pop();
        f.light(ax, ay - 0.6f, az, c, 0.45f, 5f);
    }

    /** Little green driver: waves hello, cheers when the catch is in. */
    private void pilot(Fx f) {
        boolean happy = t > IN;
        float hop = happy ? Math.abs(sin(t * 11f)) * 0.13f : 0.02f * sin(t * 4f), tilt = 0.16f * sin(t * 3.4f);
        int skin = 0x7BE04A;
        f.light(0f, 1.2f, -0.7f, 0xBFFFE0, 0.7f, 2.2f);
        f.push();
        f.m.translate(0f, 0.72f + hop, 0f).rotateY(PI + 0.25f * sin(t * 1.7f));
        f.wedge(-0.2f, 0.2f, -0.13f, 0.13f, 0f, -0.13f, 0.13f, -0.1f, 0.1f, 0.42f, 0x8E5BE8, 0.2f, 0.1f);
        for (int e = -1; e <= 1; e += 2) {
            float up = happy || e > 0 ? 0.3f + 0.12f * sin(t * 15f + e) : -0.1f;
            f.bar(e * 0.14f, 0.36f, 0.02f, e * 0.36f, 0.36f + up, 0.12f, 0.045f, skin, 0.1f, 0.2f);
            f.ball(e * 0.37f, 0.4f + up, 0.13f, 0.075f, skin, 5, 0.1f, 0.2f);
        }
        f.m.translate(0f, 0.68f, 0f).rotateZ(tilt);
        f.ball(0f, 0f, 0f, 0.34f, 0.3f, 0.3f, (i, j) -> skin, 10, 0.25f, 0.2f);
        for (int e = -1; e <= 1; e += 2) {
            f.push();
            f.m.translate(e * 0.14f, 0f, 0.235f).rotateZ(e * -0.45f);
            f.ball(0f, 0f, 0f, 0.085f, 0.13f, 0.06f, (i, j) -> 0x0B0D12, 7, 1f, 0f);
            f.ball(0.02f, 0.05f, 0.05f, 0.022f, 0xFFFFFF, 4, 0f, 1f);
            f.pop();
            f.bar(e * 0.1f, 0.25f, 0f, e * 0.2f, 0.44f, 0f, 0.015f, skin, 0f, 0.2f);
            f.ball(e * 0.2f, 0.46f, 0f, 0.045f, 0xFFE24A, 4, 0.2f, 0.8f);
        }
        f.box(-0.07f, -0.17f, 0.22f, 0.07f, -0.145f - (happy ? 0.05f : 0f), 0.27f, 0x1C3A12);
        f.pop();
    }
}
