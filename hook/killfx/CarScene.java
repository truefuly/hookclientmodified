package hook.killfx;

import java.util.ArrayList;
import java.util.List;

/** You come racing in with a red convertible, send the victim flying, drift around and drive over them on the way out. */
final class CarScene extends Scene {
    private static final float HIT = 1.4f, STOP = 2.75f, LAND = 3f, GO = 3.65f, OVER = 4.1f, GONE = 5f, LANE = 0.5f;
    private static final int RED = 0xD61F26, DARK = 0x17181C, CHROME = 0xC6CCD6;
    /** +1 = comes from the left side of the killer. */
    private final float side, from, stop, land, rest;
    private final Body driver;
    private final List<float[]> marks = new ArrayList<>();
    /** Spots of the tracks that burn after the start. */
    private final List<float[]> fire = new ArrayList<>();
    private final float[] lastRear = new float[4], lastFire = new float[2];
    private boolean skidding;
    private final Body.Track fear;

    CarScene(Place p) {
        super(p, 7f);
        // it comes from the side, a bit from behind, and leaves away from you: so all of it stays in view
        float c = cos(LANE), s = sin(LANE);
        float left = freeAlong(-c, -s, 32f) + 0.6f * freeAlong(c, s, 14f), right = freeAlong(c, -s, 32f) + 0.6f * freeAlong(-c, s, 14f);
        this.side = left > right ? 1f : left < right ? -1f : rnd.nextBoolean() ? 1f : -1f;
        turnTo(p.yaw() - this.side * LANE);
        float back = freeAlong(-this.side, 0f, 32f), ahead = freeAlong(this.side, 0f, 16f);
        this.from = Math.max(13f, Math.min(30f, back - 1f));
        this.stop = Math.max(2.8f, Math.min(4.6f, ahead - 5f));
        this.land = this.stop + 3.4f;
        this.rest = this.land + 1.2f;
        this.driver = killer.copy();
        int d = (int) side;
        this.fear = new Body.Track().to(0f, 0f, "h 0 0 0").to(0.5f, 0.16f, "h -4 " + 78 * d + " 0; ra 10 0 8 15; la 10 0 8 15")
            .to(0.8f, 0.14f, "h -8 " + 70 * d + " 0; t -6 " + 12 * d + " 0; ra 120 -20 45 60; la 120 -20 45 60; rl 14 0 10 25; ll -10 0 10 5; y -1")
            .to(1.15f, 0.18f, "h -14 " + 60 * d + " 0; t -14 " + 20 * d + " " + 8 * d + "; ra 165 -10 30 20; la 165 -10 30 20; rl 30 0 14 60; ll -16 0 14 30; y -1.5");
    }

    @Override
    float speed() {
        // the moment of the hit in slow motion
        float k = Math.min(seg(t, HIT - 0.06f, HIT), 1f - seg(t, HIT + 0.2f, HIT + 0.34f));
        return 1f - 0.65f * k;
    }

    // car: way along its lane, sideways slide, turn, nose up
    private static final float BIG = 1.2f, S = 1.3f;
    private float u, w, turn, nose;

    private void car(float t) {
        w = 0f;
        turn = 0f;
        nose = 0f;
        if (t < HIT) {
            float k = t / HIT;
            u = lerp(-from, -3.2f, (float) Math.pow(k, 1.25));
            nose = -0.03f;
            w = 0.35f * sin(t * 9f) * (1f - k);
        } else if (t < GO) {
            float k = out3(seg(t, HIT, STOP));
            u = lerp(-3.2f, stop, k);
            // drift: the tail comes round, then a burnout back into the lane
            turn = -2.9f * smooth(seg(t, HIT + 0.25f, STOP)) - (TAU - 2.9f) * smooth(seg(t, STOP + 0.15f, GO - 0.02f));
            w = 1.3f * sin(PI * seg(t, HIT + 0.2f, GO));
            nose = 0.13f * sin(PI * seg(t, HIT, HIT + 0.5f)) - 0.05f * seg(t, STOP, GO);
        } else {
            float k = seg(t, GO, GONE);
            u = stop + 34f * in2(k) + 5f * k;
            nose = -0.24f * sin(PI * seg(t, GO, GO + 0.75f));
        }
    }

    private float flyU, flyY, flyTurn;

    private void flight(float t) {
        float top = Math.max(2f, Math.min(8.6f, ceiling - 2.2f));
        if (t < LAND) {
            float k = seg(t, HIT, LAND);
            flyU = land * k;
            flyY = top * 4f * k * (1f - k) + 0.1f;
            flyTurn = k * (TAU * 4.25f);
        } else {
            float a = seg(t, LAND, LAND + 0.38f), b = seg(t, LAND + 0.38f, LAND + 0.6f);
            flyU = land + (rest - land) * (0.75f * a + 0.25f * b);
            flyY = 3.4f * a * (1f - a) + 1f * b * (1f - b);
            flyTurn = TAU * 4.25f + TAU * smooth(a);
        }
    }

    private float x(float u) {
        return side * u;
    }

    private static final float[][] TEMPO = {{0f, 2.2f}, {0.9f, 1.9f}, {1.3f, 1.3f}, {1.9f, 1.3f}, {2.4f, 1.8f}, {3.5f, 1.8f}, {3.9f, 1.3f}, {4.4f, 1.4f}, {5.2f, 2f}, {7f, 2.8f}};

    @Override
    float[][] tempo() {
        return TEMPO;
    }

    @Override
    void update(float dt) {
        car(t);
        float cx = x(u), cg = ground(cx, w);
        if (at(0.01f)) sound("car_come", 1f, 1f, x(-from * 0.4f), 1f, 0f);
        if (t < HIT) shaking = Math.max(shaking, 0.3f * seg(t, 0.5f, HIT));
        if (at(0.55f)) sound("scream", 0.75f, 1.05f, 0f, 1.6f, 0f);
        if (at(1.02f)) sound("car_skid", 0.6f, 1.25f, x(-3f), 0.5f, 0f);
        if (at(0.3f)) {
            sound("car_horn", 0.9f, 1f, x(-from * 0.5f), 1f, 0f);
            Word b = word(Fx.BEEP, x(-2.4f), 2.8f, 1.2f, 0.55f, 0.85f);
            b.rise = 0.3f;
        }
        if (at(HIT)) hush("car_come", "car_horn", "scream");
        if (at(HIT)) hit();
        if (at(HIT + 0.3f)) sound("car_skid", 0.85f, 1f, x(3f), 0.5f, 0f);
        if (at(STOP + 0.15f)) sound("car_rev", 1f, 1f, x(stop), 0.5f, 0f);
        if (at(GO - 0.35f)) sound("car_horn", 0.55f, 1.12f, x(stop), 1f, 0f);
        if (at(LAND)) {
            flight(t);
            sound("punch", 1f, 0.7f, x(land), 0f, 0f);
            sound("boom", 0.8f, 1.2f, x(land), 0f, 0f);
            sound("rubble", 0.9f, 1f, x(land), 0f, 0f);
            crater(x(land), 0f, 1.7f, 2.6f);
            shock(x(land), 0.3f, 0f, 6f, 0.03f, 0.45f);
            wave(x(land), 0f, 0f, 0.4f, 5f, 0.5f, Fx.SHOCK, 0xFFE8C8, true);
            shake(0.5f);
            dustRing(x(land), 0f, 34, 7f, 0.55f, Fx.mix(groundRgb, 0xE0D8C8, 0.6f));
            chunks(x(land), 0f, 26, 6f);
        }
        if (at(LAND + 0.38f)) dustRing(x(rest - 0.5f), 0f, 9, 2.8f, 0.3f, Fx.mix(groundRgb, 0xE0D8C8, 0.6f));
        if (at(OVER)) {
            sound("splat", 1f, 1f, x(rest), 0f, 0f);
            real("block.slime_block.break", 1f, 0.6f, x(rest), 0f, 0f);
            shake(0.35f);
            word(Fx.SPLAT, x(rest), 2f, -0.6f, 0.7f, 1.1f);
            impact(x(rest), 0.5f, 0f, 1f, 0xFF9AD0);
            dustRing(x(rest), 0f, 16, 5f, 0.35f, Fx.mix(groundRgb, 0xE0D8C8, 0.6f));
        }
        if (at(GONE - 0.12f)) {
            // gone in a flash, only the burning tracks stay
            sound("boom", 0.9f, 1f, x(u) * 0.4f, 1f, w);
            sound("ufo_zip", 0.5f, 1.3f, x(u) * 0.4f, 1f, w);
            fireball(x(u), cg + 0.8f, w, 0.9f);
            part(Fx.FLARE, true).at(x(u), cg + 0.8f, w).size(6f, 0.2f).life(0.5f).spin(0f, 3f).color(0xFFFFFFFF, 0x80A0D8FF);
            for (int i = burst(40); i > 0; i--) part(Fx.STREAK, true).at(x(u), cg + rr(0.2f, 1.6f), w + rr(-1f, 1f)).vel(side * rr(12f, 34f), rr(-1f, 3f), rr(-2f, 2f)).drag(2f).stretch(0.1f).size(0.08f, 0.02f).life(rr(0.3f, 0.6f)).color(0xFFFFFFFF, 0x8060B8FF);
        }
        if (during(GO + 0.1f, 6.3f) && !fire.isEmpty()) {
            // flames run along the tracks
            float k = 1f - seg(t, 5.2f, 6.3f);
            for (int i = count(340f * k, dt); i > 0; i--) {
                float[] s = fire.get(rnd.nextInt(fire.size()));
                part(Fx.FLAME, true).at(s[0] + rr(-0.1f, 0.1f), ground(s[0], s[1]) + 0.12f, s[1] + rr(-0.1f, 0.1f)).vel(rr(-0.3f, 0.3f), rr(0.9f, 2.6f), rr(-0.3f, 0.3f)).size(rr(0.28f, 0.5f), 0.05f).spin(rr(0f, 6f), rr(-3f, 3f)).life(rr(0.25f, 0.55f)).color(0xFFFFE8A0, 0x80FF3A08);
                if (i % 5 == 0) smoke(s[0], ground(s[0], s[1]) + 0.5f, s[1]).vel(0f, rr(0.8f, 1.8f), 0f).size(0.2f, rr(0.7f, 1.1f)).life(rr(0.8f, 1.5f)).color(0x80403C3A, 0x00201E1E);
            }
        }
        if (at(GO + 0.2f)) sound("fire", 0.9f, 1f, x(stop + 3f), 0.3f, w);
        if (at(5.1f)) {
            sound("poof", 0.7f, 1.2f, x(rest), 0.5f, 0f);
            for (int i = burst(20); i > 0; i--) {
                float a = rr(0f, TAU), v = rr(0.6f, 2.6f);
                smoke(x(rest), 0.25f, 0f).vel(cos(a) * v, rr(0.4f, 2.2f), sin(a) * v).drag(2.4f).size(0.3f, rr(0.7f, 1.2f)).life(rr(0.6f, 1.1f)).color(0xC0FFFFFF, 0x00DDE6F4);
            }
        }
        if (at(5.35f)) sound("twinkle", 0.5f, 1.3f, x(rest), 2f, 0f);

        boolean moving = t < GONE - 0.05f;
        // wheels: dust while racing, thick smoke and black marks while sliding
        boolean slide = during(HIT + 0.02f, GO + 0.45f);
        float yawNow = heading();
        float rx = -sin(yawNow) * 1.7f, rz = -cos(yawNow) * 1.7f, sxn = cos(yawNow) * 1.26f, szn = -sin(yawNow) * 1.26f;
        if (moving) {
            for (int i = count(slide ? 190f : 100f, dt); i > 0; i--) {
                int e = rnd.nextBoolean() ? 1 : -1;
                float px = cx + rx + sxn * e, pz = w + rz + szn * e, v = slide ? rr(0.5f, 2f) : rr(2f, 5f);
                int c = slide ? 0xE6E6EA : Fx.mix(groundRgb, 0xE8E0D0, 0.55f);
                smoke(px + rr(-0.2f, 0.2f), ground(px, pz) + 0.15f, pz + rr(-0.2f, 0.2f)).vel(-sin(yawNow) * v + rr(-0.8f, 0.8f), rr(0.3f, 1.6f), -cos(yawNow) * v + rr(-0.8f, 0.8f)).drag(1.5f)
                    .size(0.28f, rr(1f, slide ? 2.5f : 1.5f)).life(rr(0.6f, slide ? 1.7f : 1f)).color(Fx.a(slide ? 0.6f : 0.42f, c), Fx.a(0f, c));
            }
            if (t < HIT || t > GO) for (int i = count(45f, dt); i > 0; i--) flame(cx + rx * 1.55f + sxn * (rnd.nextBoolean() ? 0.5f : -0.5f), cg + 0.36f, w + rz * 1.55f, yawNow);
        }
        if (t > GO && moving) {
            float bx = cx + rx, bz = w + rz;
            int n = Math.min(12, 1 + (int) (Math.abs(bx - lastFire[0]) / 0.3f));
            if (fire.isEmpty()) n = 1;
            for (int i = 1; i <= n; i++) for (int e = -1; e <= 1; e += 2) fire.add(new float[]{lerp(n == 1 ? bx : lastFire[0], bx, i / (float) n) + sxn * e, lerp(n == 1 ? bz : lastFire[1], bz, i / (float) n) + szn * e});
            lastFire[0] = bx;
            lastFire[1] = bz;
        }
        if (slide && moving) {
            float[] now = {cx + rx + sxn, w + rz + szn, cx + rx - sxn, w + rz - szn};
            if (skidding) {
                float d = Math.abs(now[0] - lastRear[0]) + Math.abs(now[1] - lastRear[1]);
                if (d > 0.3f) {
                    if (marks.size() < 130) for (int e = 0; e < 4; e += 2) marks.add(new float[]{lastRear[e], lastRear[e + 1], now[e], now[e + 1]});
                    System.arraycopy(now, 0, lastRear, 0, 4);
                }
            } else System.arraycopy(now, 0, lastRear, 0, 4);
            skidding = true;
        } else skidding = false;

        // the victim leaves a trail through the air
        if (during(HIT, LAND)) {
            flight(t);
            for (int i = count(60f, dt); i > 0; i--) {
                part(rnd.nextInt(3) == 0 ? Fx.STAR : Fx.SPARK, rnd.nextInt(3) != 0).at(x(flyU) + rr(-0.3f, 0.3f), flyY + 0.9f + rr(-0.4f, 0.4f), rr(-0.3f, 0.3f)).vel(rr(-0.5f, 0.5f), rr(-0.5f, 0.5f), rr(-0.5f, 0.5f))
                    .size(0.14f, 0.02f).spin(rr(0f, 6f), rr(-5f, 5f)).life(rr(0.4f, 0.8f)).color(0xFFFFF0B0, 0xA0FF8A30);
                if (i % 2 == 0) smoke(x(flyU), flyY + 0.9f, 0f).size(0.2f, 0.65f).life(0.7f).color(0x70FFFFFF, 0x00E0E0E8);
            }
        }
    }

    private void flame(float x, float y, float z, float yaw) {
        part(Fx.FLAME, true).at(x, y, z).vel(-sin(yaw) * rr(3f, 7f), rr(0f, 0.7f), -cos(yaw) * rr(3f, 7f)).drag(3f).size(0.2f, 0.05f).life(rr(0.12f, 0.28f)).spin(rr(0f, 6f), 5f).color(0xFFFFF2B0, 0xC0FF4A10);
    }

    private void hit() {
        sound("car_crash", 1f, 1f, 0f, 0.8f, 0f);
        sound("boom", 1f, 0.95f, 0f, 1f, 0f);
        real("block.glass.break", 1f, 0.7f, 0f, 1f, 0f);
        real("block.anvil.land", 0.7f, 0.55f, 0f, 1f, 0f);
        sound("scream", 0.9f, 0.85f, x(2f), 4f, 0f);
        shake(1f);
        shock(0f, 1f, 0f, 11f, 0.06f, 0.6f);
        lamp(x(-0.5f), 1.2f, 0f, 0xFFD890, 1.7f, 13f, 0.35f);
        chunks(0f, 0f, 18, 6f);
        word(Fx.CRASH, x(0.6f), 3.1f, -0.8f, 0.95f, 0.75f);
        impact(x(-0.2f), 1f, 0f, 3f, 0xFFD060);
        wave(0f, 0f, 0f, 0.5f, 9f, 0.6f, Fx.SHOCK, 0xFFE0A0, true);
        sparks(x(-0.2f), 0.8f, 0f, 120, 16f, 0xFFFFF0C0, 0xFFFF6A1A);
        for (int i = burst(60); i > 0; i--) bit(Bit.SHARD, x(rr(-0.6f, 0.2f)), rr(0.5f, 1.3f), rr(-0.9f, 0.9f), side * rr(2f, 11f), rr(2f, 8f), rr(-5f, 5f), rr(0.1f, 0.24f), 0xBFE4FF, rr(1.2f, 2.4f));
        for (int i = 0; i < 7; i++) bit(Bit.PANEL, x(-0.3f), 0.7f, rr(-0.7f, 0.7f), side * rr(3f, 11f), rr(5f, 11f), rr(-6f, 6f), rr(0.35f, 0.8f), i % 2 == 0 ? RED : CHROME, rr(2f, 3f)).look(i % 3 == 1 ? "debris.strip" : "debris.panel", 0.14f).trail = 1 + i % 2;
        for (int i = burst(26); i > 0; i--) bit(Bit.CAP, x(-0.3f), rr(0.4f, 1f), rr(-0.8f, 0.8f), side * rr(2f, 10f), rr(3f, 9f), rr(-6f, 6f), rr(0.07f, 0.15f), CHROME, rr(1.6f, 2.8f)).look(i % 5 == 0 ? "debris.spring" : i % 2 == 0 ? "debris.nut" : "debris.lamp", 0.2f);
        Bit cap = bit(Bit.CAP, x(-0.5f), 0.5f, -0.9f, side * 7f, 5f, -2.6f, 0.62f, CHROME, 3.2f);
        cap.spring = 0.62f;
        for (int i = burst(18); i > 0; i--) {
            float a = rr(0f, TAU), v = rr(1.5f, 5f);
            smoke(x(-0.4f), rr(0.4f, 1.2f), 0f).vel(cos(a) * v, rr(0.5f, 3f), sin(a) * v).drag(2.5f).size(0.4f, rr(1f, 1.8f)).life(rr(0.6f, 1.2f)).color(0xA0B8B8C0, 0x00909098);
        }
    }

    private float heading() {
        return side * PI / 2f + side * turn;
    }

    @Override
    void draw(Fx f) {
        car(t);
        for (float[] s : marks) {
            float dx = s[2] - s[0], dz = s[3] - s[1], l = (float) Math.sqrt(dx * dx + dz * dz) + 1e-4f, nx = -dz / l * 0.14f, nz = dx / l * 0.14f;
            decal(f, false, s[0] - nx - dx * 0.04f, s[1] - nz - dz * 0.04f, 2f * nx, 2f * nz, dx * 1.08f, dz * 1.08f, Fx.TREAD, Fx.a(0.7f * (1f - seg(t, 5.6f, 6.8f)), 0xFFFFFF));
        }
        if (t < GONE) drawCar(f);
        drawVictim(f);
    }

    private void drawVictim(Fx f) {
        if (t < HIT) {
            float shiver = 0.02f * sin(t * 55f) * seg(t, 0.6f, 0.9f), jump = 0.25f * sin(PI * seg(t, 1.15f, HIT + 0.1f));
            decal(f, false, 0f, 0f, 0.6f, 0f, Fx.SHADOW, 0x90FFFFFF);
            stand(f, victim, shiver, jump, 0f, PI, fear.get(t));
            return;
        }
        if (t < OVER) {
            flight(t);
            decal(f, false, x(flyU), 0f, 0.7f, 0f, Fx.SHADOW, Fx.a(0.6f / (1f + flyY * 0.4f), 0xFFFFFF));
            victim.dizzy = true;
            boolean down = t > LAND + 0.55f;
            f.push();
            f.m.translate(x(flyU), flyY + ground(x(flyU), 0f) + (down ? 0.14f : 0.55f), 0f).rotateY(-side * PI / 2f + (down ? 0f : 0.5f * sin(t * 4f))).rotateX(-flyTurn - 0f).translate(0f, down ? -0.95f : -0.95f, 0f);
            f.flash = 0.8f * (1f - seg(t, HIT, HIT + 0.09f));
            victim.draw(f, down ? Body.pose("ra 20 0 70 10; la 30 0 80 20; rl 8 0 18 10; ll 0 0 14 0; h 0 20 0") : Body.flail(t * 1.2f, 1f));
            f.flash = 0f;
            f.pop();
            if (t > LAND + 0.5f) dizzyStars(f, x(flyU) - side * 0.9f, ground(x(flyU), 0f) + 0.75f, 0f, 0.5f);
            return;
        }
        float g = ground(x(rest), 0f);
        if (t < 5.1f) {
            // flat as a pancake, wobbling like jelly
            float k = outElastic(seg(t, OVER, OVER + 0.8f)), lift = seg(t, 4.75f, 5.1f);
            f.push();
            f.m.translate(x(rest), g + 0.03f + 0.25f * lift * Math.abs(sin(t * 20f)), 0f).rotateY(-side * PI / 2f).rotateX(0.06f * sin(t * 24f) * lift).scale(lerp(1f, 1.45f, k), lerp(1f, 0.09f, k), lerp(1f, 1.3f, k)).translate(0f, 0.14f, 0f).rotateX(-PI / 2f).translate(0f, -0.95f, 0f);
            victim.draw(f, Body.pose("ra 0 0 75 0; la 0 0 85 0; rl 0 0 22 0; ll 0 0 18 0"));
            f.pop();
            return;
        }
        // and off to heaven
        float k = seg(t, 5.1f, 6.95f), a = Math.min(1f, k * 6f) * (1f - seg(k, 0.65f, 1f));
        float y = g + 0.3f + 3.4f * smooth(k) * Math.min(1f, ceiling / 6f), px = x(rest) + 0.25f * sin(t * 4f);
        victim.dizzy = false;
        f.ghost = 0.62f * a;
        f.push();
        f.m.translate(px, y, 0f).rotateY(PI + 0.4f * sin(t * 2f)).rotateZ(0.12f * sin(t * 3f)).scale(0.85f);
        f.flash = 0.45f;
        f.bright = 1f;
        float flap = 14f * sin(t * 13f);
        Body bare = victim;
        bare.draw(f, Body.mix(Body.pose("h -14 0 0; ra 40 0 15 30; la 150 0 22 12; rl -8 0 4 18; ll 6 0 4 24"), Body.pose("h -14 0 0; ra 40 0 15 30; la 150 0 52 12; rl -14 0 4 18; ll 12 0 4 24"), 0.5f + 0.5f * sin(t * 12f)));
        f.flash = 0f;
        f.ghost = 1f;
        // halo and wings of light
        f.push();
        f.m.translate(0f, 2.12f, 0f).rotateX(0.2f);
        f.flat(true, 0f, 0f, 0f, 0.42f, 0f, Fx.RING, Fx.a(a, 0xFFE27A), true);
        f.flat(true, 0f, 0.01f, 0f, 0.46f, 0f, Fx.RING, Fx.a(a, 0xFFC93A), true);
        f.pop();
        for (int e = -1; e <= 1; e += 2) {
            f.push();
            f.m.translate(e * 0.12f, 1.25f, -0.2f).rotateY(e * (0.5f + flap * 0.02f));
            for (int i = 0; i < 4; i++) f.sheet(true, new float[]{0f, 0.1f - i * 0.07f, 0f, e * (0.95f - i * 0.17f), 0.55f - i * 0.2f, 0f, e * (0.9f - i * 0.17f), 0.3f - i * 0.2f, 0f, 0f, -0.06f - i * 0.07f, 0f}, Fx.WHITE, Fx.a(0.42f * a, 0xEAF4FF), Fx.a(0.2f * a, 0xBFD8FF), true);
            f.pop();
        }
        f.pop();
        f.glow(px, y + 1f, 0f, 1.8f, Fx.a(0.35f * a, 0xCFE2FF));
    }

    private final Studio.Style paint = new Studio.Style(), plain = new Studio.Style(), lamp = new Studio.Style(), glass = new Studio.Style();

    private static Model.Part metal(String name) {
        return Studio.part("car", name);
    }

    /** The real car; the matrix stands under its middle, in blocks * BIG. */
    private void drawModel(Fx f, float gone, boolean brake) {
        f.m.scale(S / BIG);
        // the front folds where the victim was
        float crash = t < HIT ? 0f : outBack(seg(t, HIT, HIT + 0.12f));
        paint.dent[0] = 0.12f;
        paint.dent[1] = 0.62f;
        paint.dent[2] = 2.35f;
        paint.dent[3] = crash > 0f ? 1.25f : 0f;
        paint.push[0] = 0f;
        paint.push[1] = 0.05f * crash;
        paint.push[2] = -0.42f * crash;
        f.model(metal("body"), paint);
        f.model(metal("glass"), glass);
        // the hood jumps open a bit and rattles
        float flap = t < HIT ? 0f : 0.3f * sin(PI * seg(t, HIT, HIT + 0.4f)) + 0.05f + 0.035f * Math.abs(sin(t * 23f)) * (during(HIT + 0.4f, STOP) || t > GO ? 1f : 0.2f);
        float[] d = paint.dent;
        for (String s : new String[]{"hood", "head"}) {
            f.push();
            f.m.translate(0f, 0.83f, 1.2f).rotateX(-flap);
            Studio.Style st = s.equals("head") ? lamp : paint;
            st.dent[0] = d[0];
            st.dent[1] = d[1] - 0.83f;
            st.dent[2] = d[2] - 1.2f;
            st.dent[3] = d[3];
            System.arraycopy(paint.push, 0, st.push, 0, 3);
            // one lamp flickers after the crash
            lamp.glow = t < HIT ? 7f : 4f + 3f * Math.signum(sin(t * 37f) + sin(t * 23f));
            f.model(metal(s), st);
            f.pop();
        }
        paint.dent[0] = 0.12f;
        paint.dent[1] = 0.62f;
        paint.dent[2] = 2.35f;
        lamp.dent[3] = 0f;
        lamp.glow = brake ? 9f : 1.4f;
        f.model(metal("brake"), lamp);
        boolean blink = t > HIT && (int) (t * 5f) % 2 == 0;
        Studio.Style amber = plain;
        amber.glow = blink ? 7f : 0.5f;
        f.model(metal("signal"), amber);
        for (int e = -1; e <= 1; e += 2) {
            // mirrors: torn off by the crash
            f.push();
            float k = Math.max(0f, t - HIT);
            f.m.translate(e * 1.15f, 0.85f, 0.75f);
            if (k > 0f) f.m.translate(e * 2.6f * k, 4.4f * k - 8.5f * k * k, 5f * k - 1.2f * k * k).rotateX(k * 11f).rotateZ(e * k * 7f);
            if (k < 0.75f) f.model(metal(e > 0 ? "mirrorL" : "mirrorR"), plain);
            f.pop();
        }
        // wheels
        boolean spin = during(STOP, GO + 0.4f);
        float steer = 0.7f * sin(t * 6f) * (during(HIT + 0.2f, GO) ? 0.75f : 0.2f), roll = u / (0.384f * S);
        for (int e = -1; e <= 1; e += 2)
            for (int r = -1; r <= 1; r += 2) {
                f.push();
                f.m.translate(e * 0.982f, 0.3838f, r > 0 ? 1.4857f : -1.3141f);
                if (r > 0) f.m.rotateY(steer).rotateZ(t > HIT && e > 0 ? 0.09f * sin(roll) : 0f);
                f.model(metal(e > 0 ? "padL" : "padR"), plain);
                f.m.rotateX(roll + (spin && r < 0 ? (t - STOP) * 46f : 0f));
                f.model(metal(e > 0 ? "wheelL" : "wheelR"), plain);
                f.pop();
            }
        f.push();
        f.m.translate(-0.006f, 0.655f, 0.969f).rotate(steer * 1.8f, 0f, 0.42f, -0.9f);
        f.model(metal("steer"), plain);
        f.pop();
        // you, in the seat in the middle
        f.push();
        f.m.translate(0f, -0.15f, 0.4f).scale(0.66f);
        boolean cheer = during(STOP, GO - 0.1f);
        driver.draw(f, Body.pose(cheer ? "y -1; h -8 20 0; t -6 0 0; ra 60 20 0 35; la 120 0 20 40; rl 85 0 4 20; ll 85 0 4 20" : "y -1; h " + (t < HIT ? "4" : "-6") + " 0 0; t 4 0 0; ra 78 10 0 10; la 78 10 0 10; rl 85 0 4 20; ll 85 0 4 20"));
        f.pop();
        if (t > HIT) f.sheet(false, new float[]{-0.55f, 1.15f, 0.2f, 0.4f, 1.15f, 0.2f, 0.5f, 0.95f, 1.25f, -0.6f, 0.95f, 1.25f}, Fx.CRACK, 0xE0FFFFFF, 0xE0FFFFFF, true);
        // beams of the headlamps
        for (int e = -1; e <= 1; e += 2) {
            float on = gone * (t > HIT && e > 0 ? lampFlicker() : 1f);
            f.push();
            f.m.translate(e * 0.72f, 0.6f, 2.1f).rotateX(PI / 2f + 0.05f);
            f.cone(true, 0.1f, 0.05f, 1.1f, 6f, 24, Fx.a(0.045f * on, 0xFFF2C8), Fx.a(0f, 0xFFF2C8), 0f, 0f);
            f.pop();
            f.glow(e * 0.72f, 0.6f, 2.14f, 0.55f, Fx.a(0.7f * on, 0xFFF0C0));
            f.sprite(true, e * 0.72f, 0.6f, 2.2f, 0.9f, 0.9f, 0.3f, Fx.FLARE, Fx.a(0.4f * on, 0xFFFFFF), false);
            f.glow(e * 0.55f, 0.72f, -1.9f, brake ? 0.8f : 0.3f, Fx.a((brake ? 0.8f : 0.3f) * gone, 0xFF2018));
            if (t < HIT || t > GO - 0.15f) {
                float l = (1.5f + 0.35f * sin(t * 90f + e)) * (t > GO ? 1.5f : 1f);
                f.push();
                f.m.translate(e * 0.42f, 0.3f, -1.93f).rotateX(-PI / 2f);
                f.cone(true, 0.12f, 0f, 0.02f, l, 16, Fx.a(0.9f, 0x4AA0FF), 0x00305AFF, t * 9f, 0.2f);
                f.cone(true, 0.06f, 0f, 0.01f, l * 0.6f, 12, 0xFFFFFFFF, 0x00A0E0FF, t * 9f, 0f);
                f.pop();
                f.glow(e * 0.42f, 0.3f, -2.05f, 0.7f, 0xC060B0FF);
                f.light(e * 0.42f, 0.4f, -2.5f, 0x60A8FF, 0.5f, 4.5f);
            }
        }
    }

    private float lampFlicker() {
        return sin(t * 37f) + sin(t * 23f) > 0f ? 1f : 0.15f;
    }

    private void drawCar(Fx f) {
        float cx = x(u), ya = heading(), gone = 1f - seg(t, GONE - 0.14f, GONE);
        float fx = sin(ya), fz = cos(ya);
        float gf = ground(cx + fx * 1.4f, w + fz * 1.4f), gr = ground(cx - fx * 1.4f, w - fz * 1.4f);
        if (gf < -2f || gf - gr > 1.2f) gf = gr;
        if (gr < -2f) gr = gf;
        float over = 0.34f * sin(PI * seg(t, OVER - 0.1f, OVER + 0.06f)) + 0.26f * sin(PI * seg(t, OVER + 0.03f, OVER + 0.2f));
        float bump = (t < HIT ? 0.035f * Math.abs(sin(u * 1.7f)) : 0f) + over, lean = t > HIT && t < GO ? 0.11f * side * sin(PI * seg(t, HIT + 0.2f, GO)) : 0.02f * sin(t * 17f);
        float pitch = nose - (float) Math.atan2(gf - gr, 2.8f);
        boolean brake = during(HIT, GO - 0.25f);
        decal(f, false, cx - fx * 3.2f - fz * 1.75f, w - fz * 3.2f + fx * 1.75f, fz * 3.5f, -fx * 3.5f, fx * 6.4f, fz * 6.4f, Fx.SHADOW, Fx.a(0.7f * gone, 0xFFFFFF));
        f.push();
        f.m.translate(cx, (gf + gr) / 2f + bump, w).rotateY(ya).translate(0f, 0f, -1.7f).rotateX(pitch).translate(0f, 0f, 1.7f).rotateZ(lean).scale(gone * BIG);

        // lamps light the road
        for (int e = -1; e <= 1; e += 2) f.light(e * 0.6f, 1f, 5.4f, 0xFFF0C8, 0.85f, 7.5f);
        if (brake) f.light(0f, 0.7f, -3f, 0xFF2A20, 0.7f, 3.5f);

        if (f.models) {
            drawModel(f, gone, brake);
            f.pop();
            if (t < HIT + 0.4f || t > GO) decal(f, true, cx + fx * 6f, w + fz * 6f, 3f, 0f, Fx.GLOW, Fx.a(0.2f * gone, 0xFFF0C0));
            return;
        }
        float shine = 0.75f;
        // body
        f.box(-0.98f, 0.3f, -2.15f, 0.98f, 0.62f, 2.15f, RED, shine, 0.02f);
        f.wedge(-0.98f, 0.98f, 0.62f, 2.15f, 0.62f, -0.9f, 0.9f, 0.62f, 1.98f, 0.88f, RED, shine, 0.02f);
        f.wedge(-0.98f, 0.98f, -2.15f, -0.95f, 0.62f, -0.9f, 0.9f, -2.08f, -0.95f, 0.94f, RED, shine, 0.02f);
        f.box(-0.98f, 0.62f, -0.95f, -0.84f, 0.92f, 0.62f, RED, shine, 0.02f);
        f.box(0.84f, 0.62f, -0.95f, 0.98f, 0.92f, 0.62f, RED, shine, 0.02f);
        f.box(-1.0f, 0.24f, -1.1f, 1.0f, 0.34f, 1.1f, DARK);
        // racing stripes
        for (int e = -1; e <= 1; e += 2) {
            f.wedge(e * 0.24f - 0.11f, e * 0.24f + 0.11f, 0.64f, 2.16f, 0.64f, e * 0.22f - 0.1f, e * 0.22f + 0.1f, 0.64f, 2.0f, 0.892f, 0xF6F4EE, 0.5f, 0.04f);
            f.wedge(e * 0.24f - 0.11f, e * 0.24f + 0.11f, -2.16f, -0.96f, 0.64f, e * 0.22f - 0.1f, e * 0.22f + 0.1f, -2.1f, -0.96f, 0.952f, 0xF6F4EE, 0.5f, 0.04f);
            // flames painted on the sides
            for (int i = 0; i < 4; i++) f.box(e * 0.985f - 0.005f, 0.4f + i * 0.05f, 0.55f - i * 0.32f, e * 0.985f + 0.012f, 0.46f + i * 0.05f, 1.0f - i * 0.12f, i % 2 == 0 ? 0xFFB52A : 0xFF7A1A, 0.3f, 0.1f);
            // door line, handle, mirror
            f.box(e * 0.985f - 0.01f, 0.36f, 0.5f, e * 0.985f + 0.01f, 0.9f, 0.53f, 0x7A0E14);
            f.box(e * 0.99f - 0.015f, 0.72f, -0.5f, e * 0.99f + 0.025f, 0.76f, -0.26f, CHROME, 1f, 0f);
            f.box(e * 1.12f - 0.1f, 0.94f, 0.5f, e * 1.12f + 0.1f, 1.08f, 0.6f, RED, shine, 0f);
        }
        // seats, dashboard, driver
        f.box(-0.84f, 0.5f, -0.95f, 0.84f, 0.6f, 0.62f, 0x2A2420);
        for (int e = -1; e <= 1; e += 2) f.wedge(e * 0.42f - 0.3f, e * 0.42f + 0.3f, -0.86f, -0.62f, 0.55f, e * 0.42f - 0.26f, e * 0.42f + 0.26f, -0.95f, -0.75f, 1.22f, 0xE9DFC8, 0.15f, 0f);
        f.box(-0.84f, 0.78f, 0.36f, 0.84f, 0.92f, 0.64f, 0x1E1C1C);
        float steer = 0.7f * sin(t * 6f) * (during(HIT + 0.2f, GO) ? 1.6f : 0.35f);
        f.push();
        f.m.translate(0.42f, 0.95f, 0.22f).rotateX(-1.1f).rotateY(steer);
        for (int i = 0; i < 12; i++) f.bar(cos(i * TAU / 12f) * 0.19f, 0f, sin(i * TAU / 12f) * 0.19f, cos((i + 1) * TAU / 12f) * 0.19f, 0f, sin((i + 1) * TAU / 12f) * 0.19f, 0.022f, 0x141416, 0.4f, 0f);
        f.bar(-0.18f, 0f, 0f, 0.18f, 0f, 0f, 0.016f, CHROME, 0.8f, 0f);
        f.pop();
        f.push();
        f.m.translate(0.42f, 0.02f, -0.42f).scale(0.8f);
        boolean cheer = during(STOP, GO - 0.1f);
        driver.draw(f, Body.pose(cheer ? "y -1; h -8 20 0; t -6 0 0; ra 60 20 0 35; la 165 0 10 10; rl 85 0 4 70; ll 85 0 4 70" : "y -1; h " + (t < HIT ? "4" : "-6") + " 0 0; t 4 0 0; ra 62 14 0 30; la 62 14 0 30; rl 85 0 4 70; ll 85 0 4 70"));
        f.pop();
        // windscreen with frame
        f.bar(-0.82f, 0.9f, 0.6f, -0.7f, 1.36f, 0.28f, 0.03f, CHROME, 1f, 0f);
        f.bar(0.82f, 0.9f, 0.6f, 0.7f, 1.36f, 0.28f, 0.03f, CHROME, 1f, 0f);
        f.bar(-0.72f, 1.36f, 0.28f, 0.72f, 1.36f, 0.28f, 0.03f, CHROME, 1f, 0f);
        if (t < HIT || t > HIT) f.sheet(false, new float[]{-0.7f, 1.36f, 0.28f, 0.7f, 1.36f, 0.28f, 0.82f, 0.9f, 0.6f, -0.82f, 0.9f, 0.6f}, Fx.WHITE, 0x66D8F0FF, 0x2A9CC8E0, true);
        if (t > HIT) f.sheet(false, new float[]{-0.6f, 1.34f, 0.3f, 0.3f, 1.34f, 0.3f, 0.35f, 0.9f, 0.61f, -0.65f, 0.9f, 0.61f}, Fx.CRACK, 0xFFFFFFFF, 0xFFFFFFFF, true);
        // front: grille, bumper, lamps, plate
        f.box(-0.56f, 0.4f, 2.14f, 0.56f, 0.64f, 2.18f, 0x101114);
        for (int i = 0; i < 4; i++) f.box(-0.54f, 0.43f + i * 0.055f, 2.17f, 0.54f, 0.45f + i * 0.055f, 2.2f, CHROME, 1f, 0f);
        f.box(-1.02f, 0.22f, 2.1f, 1.02f, 0.36f, 2.32f, CHROME, 1f, 0f);
        f.box(-1.02f, 0.22f, -2.32f, 1.02f, 0.36f, -2.1f, CHROME, 1f, 0f);
        f.box(-0.26f, 0.4f, -2.2f, 0.26f, 0.56f, -2.15f, 0xF4EEDC, 0.2f, 0.1f);
        for (int e = -1; e <= 1; e += 2) {
            f.push();
            f.m.translate(e * 0.76f, 0.55f, 2.13f).rotateX(PI / 2f);
            f.tube(0.17f, 0f, 0.17f, 0.07f, 16, CHROME, 1f, 0f);
            f.tube(0.135f, 0.06f, 0.12f, 0.1f, 16, 0xFFF8DC, 0.4f, 1f);
            // light cone
            f.cone(true, 0.14f, 0.1f, 1.2f, 7f, 24, Fx.a(0.11f * gone, 0xFFF2C8), Fx.a(0f, 0xFFF2C8), 0f, 0f);
            f.pop();
            f.glow(e * 0.76f, 0.55f, 2.32f, 0.75f, Fx.a(0.85f * gone, 0xFFF0C0));
            f.sprite(true, e * 0.76f, 0.55f, 2.36f, 0.95f, 0.95f, 0.3f, Fx.FLARE, Fx.a(0.5f * gone, 0xFFFFFF), false);
            f.box(e * 0.72f - 0.2f, 0.66f, -2.19f, e * 0.72f + 0.2f, 0.8f, -2.12f, brake ? 0xFF2A22 : 0xA01414, 0.3f, brake ? 1f : 0.5f);
            f.glow(e * 0.72f, 0.73f, -2.26f, brake ? 0.85f : 0.4f, Fx.a(brake ? 0.9f : 0.5f, 0xFF2018));
            // exhaust
            f.push();
            f.m.translate(e * 0.5f, 0.28f, -2.16f).rotateX(-PI / 2f);
            f.tube(0.075f, 0f, 0.085f, 0.24f, 10, CHROME, 1f, 0f);
            f.pop();
            // nitro
            if (t < HIT || t > GO - 0.15f) {
                float l = (1.5f + 0.35f * sin(t * 90f + e)) * (t > GO ? 1.5f : 1f);
                f.push();
                f.m.translate(e * 0.5f, 0.28f, -2.4f).rotateX(-PI / 2f);
                f.cone(true, 0.13f, 0f, 0.02f, l, 12, Fx.a(0.9f, 0x4AA0FF), 0x00305AFF, t * 9f, 0.2f);
                f.cone(true, 0.07f, 0f, 0.01f, l * 0.6f, 10, 0xFFFFFFFF, 0x00A0E0FF, t * 9f, 0f);
                f.pop();
                f.glow(e * 0.5f, 0.28f, -2.55f, 0.75f, 0xC060B0FF);
                f.light(e * 0.5f, 0.4f, -2.9f, 0x60A8FF, 0.5f, 4.5f);
            }
            // spoiler posts
            f.box(e * 0.66f - 0.04f, 0.92f, -2.0f, e * 0.66f + 0.04f, 1.2f, -1.86f, DARK);
        }
        f.wedge(-0.98f, 0.98f, -2.2f, -1.72f, 1.18f, -0.98f, 0.98f, -2.24f, -1.74f, 1.26f, RED, shine, 0.02f);
        // engine block sticking out of the hood
        f.box(-0.26f, 0.84f, 1.0f, 0.26f, 1.02f, 1.5f, 0x3A3E46, 0.7f, 0f);
        f.box(-0.18f, 1.0f, 1.06f, 0.18f, 1.12f, 1.44f, CHROME, 1f, 0f);
        f.box(-0.13f, 1.02f, 1.43f, 0.13f, 1.1f, 1.46f, 0x08090A);
        // decal of light on the road
        float roll = u * 2.3f + (during(STOP, GO + 0.4f) ? t * 40f : 0f);
        for (int e = -1; e <= 1; e += 2)
            for (int r = -1; r <= 1; r += 2) {
                f.push();
                f.m.translate(e * 0.9f, 0.42f, r * 1.4f);
                if (r > 0) f.m.rotateY(steer * 0.4f);
                f.box(-0.12f + (e < 0 ? -0.02f : 0f), 0.2f, -0.5f, 0.12f, 0.5f, 0.5f, DARK);
                f.m.rotateZ(-e * PI / 2f).rotateY(-e * roll);
                f.tube(0.42f, -0.06f, 0.42f, 0.2f, 20, 0x16171A, 0.15f, 0f);
                f.lathe(new float[]{0f, 0.08f, 0.1f, 0.28f, 0.3f}, new float[]{0.25f, 0.25f, 0.215f, 0.205f, 0.19f}, 20, (i, j) -> i == 2 && j % 4 < 2 ? 0x2A2D33 : CHROME, 1f, 0f);
                f.pop();
            }
        f.pop();
        if (t < HIT + 0.4f || t > GO) decal(f, true, cx + fx * 6f, w + fz * 6f, 3f, 0f, Fx.GLOW, Fx.a(0.2f * gone, 0xFFF0C0));
    }
}
