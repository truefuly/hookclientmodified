package hook.killfx;

/** A rocket is put together around the victim, counts down and takes them to a very surprised moon. */
final class RocketScene extends Scene {
    private static final float SEAT = 1.05f, THREE = 1.3f, TWO = 1.75f, ONE = 2.2f, FIRE = 2.65f, GO = 3.15f, MOON = 5.55f, AWAY = 7.6f, BOOST = 1.02f, DROP = GO + 1.05f;
    private static final float R = 0.62f, BIG = 1.45f, ZR = 2.5f, FOOT = 1.02f;
    /** Where the rocket hits the moon. */
    private final float HY, HZ;
    private float DY = 0.616f, DZ = 0.788f;
    private static final int WHITE = 0xF2F3F6, RED = 0xD8262C, STEEL = 0x8E97A6, GOLD = 0xFFD76A;
    private final float mx, my, mz, mr = 17f;
    private final Body astronaut;

    RocketScene(Place p) {
        super(p, 8.3f);
        this.mx = 0f;
        // below the clouds when the fight is high up
        float sky = 190f - (float) p.y();
        this.my = sky > -4f && sky < 62f ? Math.max(25f, sky - 18.5f) : 43f;
        this.mz = 50f;
        this.HY = my - 0.45f * 17f;
        this.HZ = mz - 0.893f * 17f;
        for (int i = 0; i < 12; i++) {
            // the way it flies in is the way it sticks in the ground
            float a = 1.9f * (HY - 16.4f * DY - FOOT), b = 3.1f * (HZ - 16.4f * DZ - ZR), l = (float) Math.sqrt(a * a + b * b);
            DY = 0.5f * (DY + a / l);
            DZ = 0.5f * (DZ + b / l);
        }
        this.astronaut = victim;
    }

    // where the rocket's foot is and how it leans
    private float ry, rz, lean, grown = 1f;

    private void rocket(float t) {
        float k = seg(t, GO, MOON);
        // up first, then bending towards the moon
        float up = (float) Math.pow(k, 1.9), over = (float) Math.pow(k, 3.1);
        grown = 1f + smooth(seg(k, 0.2f, 1f));
        float ey = HY - 8.2f * 2f * DY, ez = HZ - 8.2f * 2f * DZ;
        ry = FOOT + (ey - FOOT) * up;
        rz = ZR + (ez - ZR) * over;
        float q = Math.max(k, 0.01f), dy = 1.9f * (float) Math.pow(q, 0.9), dz = 3.1f * (float) Math.pow(q, 2.1);
        lean = k <= 0f ? 0f : (float) Math.atan2(dz * (ez - ZR), dy * (ey - FOOT));
        if (t > FIRE && t < GO) ry += 0.02f * sin(t * 80f);
    }

    private static final float[][] TEMPO = {{0f, 2.6f}, {1.1f, 2.4f}, {1.4f, 2.5f}, {2.5f, 2.5f}, {2.75f, 1.6f}, {3.3f, 1.7f}, {4.4f, 2.2f}, {5.3f, 1.9f}, {5.6f, 1.2f}, {6.2f, 1.6f}, {6.6f, 2.9f}, {7.4f, 2.9f}, {7.65f, 1.6f}, {8.3f, 1.8f}};

    @Override
    float[][] tempo() {
        return TEMPO;
    }

    @Override
    void update(float dt) {
        rocket(t);
        int dust = Fx.mix(groundRgb, 0xE8E4DC, 0.65f);
        if (at(0.01f)) {
            sound("steam", 0.6f, 0.7f, 0f, 0f, ZR);
            dustRing(0f, ZR, 18, 4f, 0.4f, dust);
        }
        for (int i = 0; i < 3; i++) if (at(0.45f + i * 0.2f)) {
            sound("clank", 1f, 0.8f + i * 0.2f, 0f, 1f + i, ZR);
            real("block.anvil.land", 0.45f, 0.6f + i * 0.15f, 0f, 1f, ZR);
            shake(0.32f);
            float y = FOOT + (i == 0 ? 0.1f : i == 1 ? 3f : 5.8f);
            lamp(0f, y, ZR - 1.4f, 0xFFD090, 1f, 7f, 0.2f);
            for (int k = burst(26); k > 0; k--) {
                float a = rr(0f, TAU);
                spark(cos(a) * 0.85f, y, ZR + sin(a) * 0.85f).vel(cos(a) * rr(2f, 6f), rr(-1f, 3f), sin(a) * rr(2f, 6f));
            }
            wave(0f, y, ZR, 0.7f, 2.6f, 0.25f, Fx.RING, 0xFFF0C0, false);
            if (i == 0) dustRing(0f, ZR, 16, 4.5f, 0.35f, dust);
        }
        if (at(BOOST)) {
            sound("clank", 1f, 0.7f, 0f, 2f, ZR);
            shake(0.3f);
            for (int e = -1; e <= 1; e += 2) for (int k = burst(22); k > 0; k--) spark(e * 0.9f, FOOT + (k % 2 == 0 ? 0.85f : 3.45f), ZR).vel(e * rr(0f, 4f), rr(-1f, 3f), rr(-4f, 4f));
        }
        if (at(DROP)) {
            sound("clank", 0.6f, 1.2f, 0f, 5f, 4f);
            rocket(t);
            for (int e = -1; e <= 1; e += 2) for (int k = burst(14); k > 0; k--) smoke(e * 1.2f, ry + rr(0f, 4f), rz).vel(e * rr(2f, 6f), rr(-3f, 1f), rr(-2f, 2f)).drag(2f).size(0.3f, rr(0.9f, 1.6f)).life(rr(0.5f, 1f)).color(0xC0FFFFFF, 0x00E0E4EC);
        }
        // frost breaks off the tanks when the engines shake it
        if (during(FIRE, GO + 0.3f)) for (int i = count(60f, dt); i > 0; i--) {
            float a = rr(0f, TAU);
            bit(Bit.SHARD, cos(a) * 0.85f, ry + rr(1.5f, 5.5f), rz + sin(a) * 0.85f, cos(a) * 1.5f, rr(-3f, 0f), sin(a) * 1.5f, rr(0.05f, 0.14f), 0xF2FAFF, rr(0.8f, 1.5f));
        }
        if (during(0f, 0.6f)) for (int i = count(90f, dt); i > 0; i--) {
            float a = rr(0f, TAU);
            smoke(cos(a) * rr(1.5f, 2.6f), Math.max(-1f, ground(0f, ZR)) + 0.1f, ZR + sin(a) * rr(1.5f, 2.3f)).vel(cos(a) * 1.5f, rr(0.4f, 1.6f), sin(a) * 1.5f).drag(1.8f).size(0.3f, rr(0.9f, 1.6f)).life(rr(0.6f, 1.1f)).color(Fx.a(0.6f, dust), Fx.a(0f, dust));
        }
        if (at(SEAT)) {
            sound("clank", 0.7f, 1.6f, 0f, 1.5f, 0f);
            shake(0.2f);
            part(Fx.FLARE, true).at(0f, 2.9f, 0f).size(1f, 0.2f).life(0.3f).spin(0f, 4f);
        }
        if (at(THREE)) count(Fx.THREE, false);
        if (at(TWO)) count(Fx.TWO, false);
        if (at(ONE)) count(Fx.ONE, false);
        if (at(FIRE)) {
            Word w = word(Fx.LIFTOFF, 0f, 4.2f, -0.8f, 1f, 1.1f);
            w.rise = 0.4f;
            sound("count_go", 0.7f, 1f, 0f, 1f, 0f);
            sound("rocket", 1f, 1f, 0f, 1f, ZR);
            sound("boom", 1f, 0.85f, 0f, 1f, ZR);
            real("entity.generic.explode", 0.8f, 0.6f, 0f, 1f, ZR);
            fireball(0f, 0.7f, ZR, 1.5f);
            wave(0f, 0f, ZR, 0.8f, 13f, 0.8f, Fx.SHOCK, 0xFFC070, true);
            part(Fx.GLOW, true).at(0f, 0.6f, ZR).size(5f, 2f).life(0.4f).color(0xFFFFF0C0, 0x60FF7A20).fadeIn(0.02f);
            chunks(0f, ZR, 46, 9f);
        }
        if (during(FIRE, MOON)) shaking = Math.max(shaking, 0.62f * (1f - seg(t, GO + 0.2f, GO + 1.6f)));
        if (at(GO)) {
            sound("scream", 0.9f, 1f, 0f, 3f, 0f);
            shock(0f, 1f, ZR, 14f, 0.05f, 0.8f);
        }
        // rings of pressed air while it breaks through the sound barrier
        if (during(GO + 0.3f, GO + 1.5f) && (int) (t * 7f) != (int) (before * 7f)) wave(0f, ry + 2f, rz, 1f, 5f, 0.5f, Fx.RING, 0xE8F4FF, false);
        if (at(GO + 0.75f)) {
            sound("boom", 0.9f, 1.3f, 0f, 6f, 3f);
            shock(0f, ry + 3f, rz, 18f, 0.05f, 0.7f);
            wave(0f, ry + 3f, rz, 1f, 12f, 0.5f, Fx.SHOCK, 0xFFFFFF, false);
        }
        // steam from the vents before ignition
        if (during(SEAT, FIRE)) for (int i = count(46f, dt); i > 0; i--) {
            float e = rnd.nextBoolean() ? 1f : -1f;
            smoke(e * 1f, rr(1.6f, 2f), ZR).vel(e * rr(1.5f, 4f), rr(-0.2f, 0.7f), rr(-0.7f, 0.7f)).drag(2.2f).size(0.16f, rr(0.6f, 1f)).life(rr(0.5f, 1f)).color(0x90FFFFFF, 0x00F0F4FF);
        }
        // clouds rolling over the ground
        if (during(FIRE, GO + 0.55f)) for (int i = count(210f, dt); i > 0; i--) {
            float a = rr(0f, TAU), v = rr(5f, 15f), g = Math.max(-1f, ground(0f, ZR));
            smoke(cos(a) * 0.5f, g + rr(0.1f, 0.5f), ZR + sin(a) * 0.5f).vel(cos(a) * v, rr(0.2f, 1.8f), sin(a) * v).drag(1.9f).size(0.6f, rr(1.8f, 3.6f)).life(rr(1f, 2.2f)).color(0xC8F0ECE6, 0x00B8B4B0);
        }
        if (during(FIRE, MOON)) {
            float nx = 0f, ny = ry - 0.1f, nz = rz, s = sin(lean), c = cos(lean);
            float speed = t > GO ? 8f : 11f;
            for (int i = count(150f, dt); i > 0; i--) {
                float k = rnd.nextFloat(), px = rr(-0.34f, 0.34f), v = speed * rr(0.6f, 1.2f);
                part(Fx.FLAME, true).at(nx + px, ny, nz + rr(-0.22f, 0.22f)).vel(px * 3f, -c * v, -s * v).drag(2.4f).size(rr(0.55f, 0.95f), 0.15f).spin(rr(0f, 6f), rr(-4f, 4f)).life(rr(0.2f, 0.5f)).color(0xFFFFF4C0, 0xA0FF4A10);
            }
            // the trail that stays in the sky
            if (t > GO) for (int i = count(95f, dt); i > 0; i--) {
                float b = t - rnd.nextFloat() * dt;
                rocket(b);
                smoke(rr(-0.2f, 0.2f), ry - 0.7f, rz + rr(-0.2f, 0.2f)).vel(rr(-0.7f, 0.7f), rr(-2.2f, -0.6f), rr(-0.7f, 0.7f)).drag(1.2f).size(0.6f, rr(1.6f, 2.9f)).life(rr(1.5f, 2.8f)).color(0xC0F6F2EE, 0x00C8C8D0);
            }
            rocket(t);
            for (int i = count(40f, dt); i > 0; i--) spark(0f, ry, rz).vel(rr(-4f, 4f), rr(-12f, -4f), rr(-4f, 4f)).life(rr(0.4f, 1f));
        }
        if (at(3.5f)) sound("twinkle", 0.5f, 0.8f, 0f, 12f, 8f);
        if (at(MOON)) hush("rocket", "steam", "scream");
        if (at(MOON)) arrive();
        if (during(MOON, AWAY)) for (int i = count(36f, dt); i > 0; i--) {
            float a = rr(0f, TAU), e = rr(-1.2f, 1.4f), r = mr * rr(1.1f, 1.8f);
            part(i % 3 == 0 ? Fx.MOON : i % 3 == 1 ? Fx.STAR : Fx.FLARE, i % 3 == 2).at(mx + cos(a) * cos(e) * r, my + sin(e) * r, mz + sin(a) * cos(e) * r).vel(0f, rr(-0.8f, 0.8f), 0f)
                .size(rr(0.4f, 0.8f), 0.1f).spin(rr(-0.5f, 0.5f), rr(-1.5f, 1.5f)).life(rr(0.7f, 1.4f)).fadeIn(0.25f);
        }
        if (at(6.15f) || at(6.55f) || at(6.95f)) {
            float a = rr(0f, TAU);
            firework(mx + cos(a) * 15f, my + rr(0f, 6f), mz - 3f, rnd.nextFloat());
        }
        if (at(AWAY)) {
            sound("twinkle", 0.7f, 1.2f, 0f, 14f, 8f);
            for (int i = burst(70); i > 0; i--) {
                float a = rr(0f, TAU), e = (float) Math.asin(rr(-1f, 1f)), v = rr(3f, 13f);
                part(i % 2 == 0 ? Fx.STAR : Fx.FLARE, i % 2 != 0).at(mx, my, mz).vel(cos(a) * cos(e) * v, sin(e) * v, sin(a) * cos(e) * v).drag(1.4f).size(rr(0.5f, 1f), 0.1f).spin(rr(0f, 6f), rr(-4f, 4f)).life(rr(0.4f, 0.7f));
            }
        }
    }

    private void count(int word, boolean last) {
        Word w = word(word, 0f, 3.9f, -0.8f, 1.3f, 0.42f);
        shake(0.22f);
        lamp(0f, 2f, -0.5f, 0xFFB050, 0.9f, 9f, 0.3f);
        w.rise = 0f;
        w.rot = 0f;
        sound("count", 0.7f, 1f, 0f, 1f, 0f);
        part(Fx.RING, true).at(0f, 3.9f, -0.75f).size(0.6f, 2.2f).life(0.36f).color(0xE0FFC050, 0x00FF5A1A);
        wave(0f, 0f, ZR, 0.8f, 3.4f, 0.4f, Fx.TECH, 0xFFB040, true);
    }

    private void arrive() {
        float y = HY, z = HZ;
        sound("bighit", 0.9f, 0.8f, 0f, 14f, 10f);
        sound("boom", 1f, 0.7f, 0f, 10f, 8f);
        shake(0.6f);
        lamp(0f, 22f, 16f, 0xFFE0A0, 1.1f, 60f, 0.6f);
        shock(mx, y, z, 26f, 0.05f, 0.9f);
        for (int i = burst(26); i > 0; i--) {
            float a = rr(0f, TAU), v = rr(4f, 14f);
            bit(Bit.CUBE, mx, y, z, cos(a) * v, rr(0f, 14f), -rr(2f, 12f), rr(0.4f, 1.1f), i % 2 == 0 ? 0xC9C6BE : 0x8F8B84, rr(1.2f, 2.2f)).look("debris.rock" + i % 2, 0.4f);
        }
        sound("twinkle", 1f, 1f, 0f, 14f, 10f);
        Word w = word(Fx.MOONWORD, mx, my - mr - 1.5f, mz - 12f, 8f, 1.9f);
        w.rise = 0.6f;
        wave(mx, y, z, 1f, 14f, 0.8f, Fx.SHOCK, GOLD, false);
        wave(mx, y, z, 1f, 9f, 0.6f, Fx.RING, 0xFFFFFF, false);
        part(Fx.FLARE, true).at(mx, y, z - 1f).size(9f, 14f).life(0.35f).spin(0f, 2f).color(0xFFFFFFFF, 0x40FFD76A).fadeIn(0.02f);
        for (int i = burst(130); i > 0; i--) {
            float a = rr(0f, TAU), e = rr(-1.4f, 1f), v = rr(5f, 20f);
            int kind = i % 4;
            part(kind == 0 ? Fx.STAR : kind == 1 ? Fx.MOON : kind == 2 ? Fx.FLARE : Fx.SPARK, kind >= 2).at(mx, y, z).vel(cos(a) * cos(e) * v, sin(e) * v, sin(a) * cos(e) * v - 3f).drag(1.5f).fall(1.5f)
                .size(rr(0.45f, 1f), 0.1f).spin(rr(0f, 6f), rr(-5f, 5f)).life(rr(0.9f, 2f)).color(kind < 2 ? -1 : 0xFFFFFFFF, kind < 2 ? -1 : Fx.a(0.9f, GOLD));
        }
        for (int i = burst(26); i > 0; i--) {
            float a = rr(0f, TAU), v = rr(2f, 7f);
            smoke(mx, y, z).vel(cos(a) * v, sin(a) * v, rr(-5f, 0f)).drag(1.3f).size(1f, rr(2.4f, 4f)).life(rr(0.9f, 1.8f)).color(0xB0FFF6D8, 0x00E8DCB8);
        }
    }

    private void firework(float x, float y, float z, float hue) {
        play(net.minecraft.class_3417.field_15188, 0.7f, rr(0.9f, 1.2f), x * 0.3f, 12f, 10f);
        int c = Fx.hue(hue, 0.6f, 1f), c2 = Fx.hue(hue + 0.12f, 0.8f, 1f);
        part(Fx.GLOW, true).at(x, y, z).size(5f, 2f).life(0.3f).color(0xFFFFFFFF, Fx.a(0.2f, c)).fadeIn(0.02f);
        for (int i = burst(60); i > 0; i--) {
            float a = rr(0f, TAU), e = (float) Math.asin(rr(-1f, 1f)), v = rr(7f, 10f);
            part(Fx.STREAK, true).at(x, y, z).vel(cos(a) * cos(e) * v, sin(e) * v, sin(a) * cos(e) * v).drag(1.7f).fall(2.5f).stretch(0.14f).size(0.16f, 0.05f).life(rr(0.8f, 1.2f)).color(Fx.a(1f, c), Fx.a(0.8f, c2));
        }
    }

    @Override
    void draw(Fx f) {
        rocket(t);
        boolean burns = during(FIRE, MOON);
        if (burns) {
            float k = seg(t, FIRE, FIRE + 0.15f) * (0.9f + 0.1f * sin(t * 60f));
            f.light(0f, ry - 0.8f, rz - 0.6f, 0xFFA040, 1.9f * k, 16f);
            float near = 1f - seg(ry, 1f, 11f);
            decal(f, true, 0f, ZR, 7f, 0f, Fx.GLOW, Fx.a(0.4f * k * near, 0xFF9A3A));
        }
        if (t > FIRE + 0.2f) decal(f, false, 0f, ZR, 3.4f, 0.4f, Fx.SHADOW, Fx.a(0.9f * (1f - seg(t, 7f, 8.2f)), 0xFFFFFF));
        if (f.models) {
            realPad(f);
            realMoon(f);
        } else {
            pad(f);
            moon(f);
        }
        if (t < SEAT) {
            // waits, then gets lifted onto the rocket
            float k = seg(t, 0.82f, SEAT);
            float[] p = Body.mix(Body.pose("h -30 0 0; ra 8 0 10 14; la 8 0 10 14"), Body.pose("h -20 0 0; ra 150 0 30 30; la 150 0 30 30; rl 24 0 8 40; ll -10 0 8 20"), seg(t, 0.2f, 0.5f));
            stand(f, victim, 0f, (FOOT + 0.95f) * smooth(k) + 0.9f * sin(PI * k), 0.02f * sin(t * 50f) + (ZR - 1f) * smooth(k), PI, p);
        }
        if (t > 0.2f && t < AWAY + 0.2f) {
            if (f.models) realShip(f);
            else ship(f);
        }
    }

    // ------------------------------------------------------------------ the real models

    private final Studio.Style plain = new Studio.Style(), lamps = new Studio.Style(), rock = new Studio.Style();

    private static Model.Part at(String model, String name) {
        return Studio.part(model, name);
    }

    /** Steel table with the trench for the fire, clamps, lamps and the tower with its arms; comes out of the ground. */
    private void realPad(Fx f) {
        float away = in2(seg(t, 5.1f, 6f)), in = outBack(seg(t, 0f, 0.42f)), tall = out3(seg(t, 0.04f, 0.62f));
        if (away >= 1f) return;
        float g = Math.max(-1f, ground(0f, ZR));
        f.push();
        f.m.translate(0f, g, ZR);
        float lampOn = t < 0.5f ? 0f : 1f, beat = 0.5f + 0.5f * sin(t * 13f);
        if (lampOn > 0f && away < 0.2f) {
            f.light(-2.3f, 1.9f, -1.6f, 0xFFF1D6, 0.7f, 6f);
            f.light(2.3f, 2.5f, 1.8f, 0xFFF1D6, 0.5f, 6f);
            f.light(2f, 5.7f, 0f, 0xFF3020, 0.5f * beat, 4f);
        }
        f.push();
        f.m.translate(0f, -3.2f * (1f - in) - 3.5f * away, 0f);
        f.model(at("pad", "pad"), plain);
        f.model(at("pad", "flood"), lamps.glow(0.3f + 6f * lampOn));
        for (int e = 0; e < 2; e++) {
            float lx = e == 0 ? -2.3f : 2.3f, lz = e == 0 ? -1.8f : 1.8f, ly = e == 0 ? 1.74f : 2.34f;
            f.glow(lx, ly, lz, 0.7f, Fx.a(0.5f * lampOn, 0xFFF4DC));
        }
        // the clamps let go just before it lifts off
        float free = outBack(seg(t, GO - 0.14f, GO + 0.02f)), grip = 1f - outBack(seg(t, 0.5f, 0.62f));
        for (int i = 0; i < 4; i++) {
            f.push();
            f.m.rotateY(PI / 4f + 0.28f + i * PI / 2f).translate(1.31f, 1.28f, 0f).rotateZ(-1.15f * Math.max(free, grip));
            f.model(at("pad", "hook"), plain);
            f.pop();
        }
        f.pop();
        f.push();
        f.m.translate(0f, -14f * (1f - tall) - 14f * away, 0f);
        if (t > FIRE && t < GO + 0.6f) f.m.translate(0.02f * sin(t * 71f), 0f, 0.02f * sin(t * 63f));
        f.model(at("pad", "tower"), plain);
        f.model(at("pad", "beacon"), lamps.glow(1f + 7f * beat));
        f.glow(2.71f, 5.65f, 0.02f, 0.7f, Fx.a(0.7f * beat, 0xFF3A24));
        f.glow(2.71f, 8.45f, 0.02f, 0.7f, Fx.a(0.7f * beat, 0xFF3A24));
        f.glow(3.35f, 13.5f, 0.5f, 0.9f, Fx.a(0.8f * beat, 0xFF3A24));
        for (int i = 1; i < 3; i++) {
            float close = outBack(seg(t, 0.86f + i * 0.05f, 1.04f + i * 0.05f)), open = smooth(seg(t, FIRE - 0.3f + i * 0.12f, GO - 0.1f + i * 0.1f));
            f.push();
            f.m.translate(2.83f, i == 1 ? 6.2f : 8.2f, 0.15f).rotateY(1.9f * Math.max(1f - close, open));
            f.model(at("pad", "arm" + i), plain);
            f.pop();
        }
        f.pop();
        f.pop();
    }

    private void realShip(Fx f) {
        boolean stuck = t >= MOON;
        float g = t < GO ? Math.max(-1f, ground(0f, ZR)) : 0f;
        f.push();
        if (stuck) {
            float shake = outElastic(seg(t, MOON, MOON + 1f)), gone = 1f - smooth(seg(t, AWAY - 0.1f, AWAY + 0.15f));
            f.m.translate(0f, ry, rz).rotateX(lean + 0.12f * (1f - shake)).scale(grown * gone);
        } else f.m.translate(0f, ry + g, rz).rotateX(lean).scale(grown);
        float roll = t > GO ? 0.5f * smooth(seg(t, GO, GO + 0.8f)) * sin((t - GO) * 2.2f) : 0f;
        f.m.rotateY(roll);
        boolean burns = during(FIRE, MOON);
        for (int i = 0; i < 3; i++) {
            float land = 0.45f + i * 0.2f, k = seg(t, land - 0.28f, land);
            if (k <= 0f) continue;
            float hit = t > land ? 0.05f * (1f - outElastic(seg(t, land, land + 0.5f))) : 0f;
            f.push();
            f.m.translate(0f, (1f - in2(k)) * 13f + (i == 1 ? 3f : i == 2 ? 5.8f : 0f), 0f).rotateY((1f - k) * 3f).scale(1f + hit, 1f - hit, 1f + hit);
            f.model(at("rocket", i == 0 ? "lower" : i == 1 ? "upper" : "capsule"), plain);
            if (i == 2) {
                float on = sin(t * 16f) > 0f ? 1f : 0.1f;
                f.m.translate(0f, 4.1f, 0f);
                f.model(at("rocket", "tip"), lamps.glow(0.5f + 8f * on));
                if (!stuck) f.glow(0f, 0.02f, 0f, 0.6f, Fx.a(on * 0.8f, 0xFF4030));
            }
            f.pop();
        }
        // the two boosters: lock on from the sides, burn out and fall off on the way
        float k = seg(t, BOOST - 0.25f, BOOST), off = Math.max(0f, t - DROP);
        if (k > 0f && off < 1.5f) for (int e = -1; e <= 1; e += 2) {
            f.push();
            f.m.translate(e * (1.3f + 2.4f * (1f - in2(k))), 0.25f + 11f * (1f - in2(k)), 0f);
            if (off > 0f) f.m.translate(e * (2.2f * off + 2.5f * off * off), -5f * off * off, -0.6f * off).rotateZ(-e * (0.7f * off + 1.1f * off * off)).rotateY(e * off).scale(1f - smooth(seg(off, 1.1f, 1.5f)));
            f.model(at("rocket", e > 0 ? "boostR" : "boostL"), plain);
            if (burns && off < 0.35f) jet(f, 0f, -0.42f, 0f, 0.23f, (1f - off / 0.35f) * (t > GO ? 1.25f : 0.8f), e);
            f.pop();
        }
        if (t >= SEAT) {
            astronaut.gear = Body.SPACE_HELMET;
            float scared = t < FIRE ? 0.25f : 0.7f;
            f.push();
            f.m.translate(0f, 0.95f, -1f).rotateY(PI);
            float[] p = Body.mix(Body.pose("ra 12 0 24 10; la 12 0 24 10; rl 4 0 5 6; ll 4 0 5 6"), Body.flail(t * 1.1f, 1f), stuck ? 0.15f : scared).clone();
            if (stuck) {
                p = Body.pose("h -8 0 0; ra 160 0 " + Math.round(30 + 20 * sin(t * 12f)) + " 15; la 20 0 20 60").clone();
            } else if (t > GO) {
                p[0] = -24f;
                p[6] = 20f + 14f * sin(t * 30f);
                p[10] = 20f + 14f * cos(t * 31f);
                p[14] = 12f * sin(t * 26f);
                p[18] = 12f * cos(t * 25f);
            } else p[1] = 35f * sin(t * 9f);
            astronaut.draw(f, p);
            f.pop();
            float tight = outBack(seg(t, SEAT, SEAT + 0.22f));
            for (int i = 0; i < 2; i++) {
                f.push();
                f.m.translate(0f, i == 0 ? 1.52f : 2.06f, 0f).scale(1.6f - 0.6f * tight, 1f, 1.6f - 0.6f * tight);
                f.model(at("space", "strap"), plain);
                f.pop();
            }
        }
        if (burns) {
            float big = t > GO ? 1.3f : 0.55f + 0.45f * seg(t, FIRE, GO);
            jet(f, 0f, -0.46f, 0f, 0.2f, big, 0);
            for (int i = 0; i < 4; i++) jet(f, 0.43f * cos(i * PI / 2f), -0.46f, 0.43f * sin(i * PI / 2f), 0.2f, big, i + 1);
            f.glow(0f, -0.9f, 0f, 2.6f * big, Fx.a(0.7f, 0xFF9A40));
        }
        f.pop();
    }

    /** Fire out of one bell: hot and blue at the rim, with the bright knots of a real engine. */
    private void jet(Fx f, float x, float y, float z, float r, float big, int seed) {
        float k = outBack(seg(t, FIRE, FIRE + 0.3f)), wob = 1f + 0.12f * sin(t * 61f + seed * 2.1f), l = 4.6f * big * k * wob;
        if (k <= 0f) return;
        f.push();
        f.m.translate(x, y, z);
        f.cone(true, 0.04f, -l, r * 1.35f, 0f, 16, 0x00FF4A10, Fx.a(0.6f, 0xFF7A20), t * 5f, 0.3f);
        f.cone(true, 0.03f, -l * 0.7f, r * 1.05f, 0f, 16, 0x00FFA030, Fx.a(0.8f, 0xFFC060), -t * 7f, 0.2f);
        f.cone(true, 0.02f, -l * 0.42f, r * 0.8f, 0.02f, 14, 0x00FFF0C0, 0xFFFFF8E8, t * 9f, 0.1f);
        f.cone(true, r * 1.1f, -0.35f * big, r, 0.02f, 16, 0x003060FF, Fx.a(0.7f, 0x70A8FF), 0f, 0f);
        for (int i = 0; i < 4; i++) f.glow(0f, -0.35f - i * 0.5f * big * wob, 0f, (0.42f - i * 0.07f) * k * r * 5f, Fx.a(0.6f, 0xFFF2D0));
        f.pop();
    }

    /** The real moon, with the hole you leave in it and the flag. */
    private void realMoon(Fx f) {
        float k = outBack(seg(t, 3.2f, 3.9f)) * (1f - in2(seg(t, AWAY - 0.12f, AWAY + 0.12f)));
        if (k <= 0.01f) return;
        float jolt = t > MOON ? 0.5f * (1f - outElastic(seg(t, MOON, MOON + 0.9f))) : 0f, b = f.bright, d = f.day;
        f.glow(mx, my, mz + 2f, mr * 2.1f * k, Fx.a(0.2f, 0xDCE6FF));
        f.sprite(true, mx, my, mz + 3f, mr * 2.7f * k, mr * 2.7f * k, t * 0.05f, Fx.RAYS, Fx.a(0.12f, 0xFFF4D8), false);
        f.bright = 0.9f;
        f.day = 0.6f;
        f.spot(mx - 16f, my - 18f, mz - 48f, 0xFFF6E6, 2.6f, 130f);
        f.push();
        f.m.translate(mx, my + jolt, mz + jolt).scale(k);
        f.push();
        f.m.rotateX(-0.71f).scale(mr);
        f.model(at("moon", "ball"), plain);
        f.pop();
        if (t > MOON) {
            f.push();
            f.m.translate(0f, HY - my, HZ - mz).rotateX(-2.038f).scale(3.4f * outBack(seg(t, MOON, MOON + 0.25f)));
            f.model(at("space", "crater"), rock.tint(0xD0CCC6));
            f.pop();
            float up = outBack(seg(t, MOON + 0.45f, MOON + 0.75f));
            if (up > 0f) {
                f.push();
                f.m.translate(-0.36f * mr, -0.26f * mr, -0.885f * mr).rotateX(-0.6f).rotateY(0.15f * sin(t * 2.2f)).scale(2.8f * up);
                f.model(at("space", "flag"), plain);
                f.pop();
            }
        }
        f.pop();
        // a satellite on its round
        float s = seg(t, 3.5f, 7.8f);
        if (s > 0f && s < 1f) {
            f.push();
            f.m.translate(lerp(26f, -24f, s), my - 10f + 5f * sin(s * PI), 24f).rotateY(0.5f + t * 0.4f).rotateZ(0.3f).rotateX(0.3f).scale(1.3f * sin(PI * Math.min(1f, Math.min(s, 1f - s) * 8f) / 2f));
            f.model(at("space", "satellite"), plain);
            f.pop();
        }
        f.bright = b;
        f.day = d;
    }

    private void pad(Fx f) {
        float k = outBack(seg(t, 0f, 0.28f)) * (1f - smooth(seg(t, 5.2f, 5.8f)));
        if (k <= 0.01f) return;
        float g = Math.max(-1f, ground(0f, ZR));
        f.push();
        f.m.translate(0f, g + 0.4f * k, ZR).scale(k * 1.4f, k, k * 1.4f);
        f.box(-1.45f, 0f, -1.45f, 1.45f, 0.16f, 1.45f, 0x3A4049, 0.4f, 0f);
        for (int e = 0; e < 4; e++) {
            f.push();
            f.m.rotateY(e * PI / 2f);
            for (int i = 0; i < 10; i++) f.box(-1.45f + i * 0.29f, 0.02f, 1.44f, -1.45f + (i + 1) * 0.29f, 0.14f, 1.47f, i % 2 == 0 ? 0xFFC21A : 0x191A1D, 0.2f, 0.1f);
            f.box(-1.4f, 0.16f, 1.25f, -1.25f, 0.5f, 1.4f, STEEL, 0.7f, 0f);
            float on = during(THREE, GO) ? 0.5f + 0.5f * sin(t * 14f + e * 1.6f) : 0.25f;
            f.ball(-1.32f, 0.56f, 1.32f, 0.09f, Fx.mix(0x401008, 0xFF4020, on), 5, 0.3f, on);
            f.glow(-1.32f, 0.56f, 1.32f, 0.6f * on, Fx.a(0.8f, 0xFF4020));
            f.pop();
        }
        f.push();
        f.m.translate(0f, 0.17f, 0f);
        f.tube(0.95f, 0f, 0.95f, 0.02f, 26, 0x24282F, 0.2f, 0f);
        f.pop();
        // launch tower that swings away
        float open = smooth(seg(t, FIRE - 0.1f, GO)) * 1.25f;
        f.push();
        f.m.translate(1.6f, 0f, 0.3f).rotateZ(-open * 0.55f).scale(0.8f, 1.35f, 0.8f);
        for (int e = 0; e < 4; e++) f.box((e & 1) * 0.5f - 0.03f, 0f, (e >> 1) * 0.5f - 0.03f, (e & 1) * 0.5f + 0.03f, 4.6f, (e >> 1) * 0.5f + 0.03f, 0xC2402A, 0.4f, 0f);
        for (int i = 0; i < 8; i++) {
            float y = i * 0.57f;
            f.bar(0f, y, 0f, 0.5f, y + 0.57f, 0f, 0.02f, 0xC2402A, 0.3f, 0f);
            f.bar(0.5f, y, 0.5f, 0f, y + 0.57f, 0.5f, 0.02f, 0xC2402A, 0.3f, 0f);
            f.bar(0f, y, 0.5f, 0f, y + 0.57f, 0f, 0.02f, 0xC2402A, 0.3f, 0f);
        }
        f.box(-1.1f + open * 0.8f, 3.3f, 0.12f, 0f, 3.45f, 0.38f, 0xD9DDE3, 0.4f, 0f);
        f.box(-1.1f + open * 0.8f, 2f, 0.12f, 0f, 2.15f, 0.38f, 0xD9DDE3, 0.4f, 0f);
        f.pop();
        f.pop();
    }

    private void ship(Fx f) {
        boolean stuck = t >= MOON;
        float g = t < GO ? Math.max(-1f, ground(0f, ZR)) : 0f;
        f.push();
        if (stuck) {
            float shake = outElastic(seg(t, MOON, MOON + 1f)), gone = 1f - smooth(seg(t, AWAY - 0.1f, AWAY + 0.15f));
            f.m.translate(mx, ry, rz).rotateX(lean + 0.16f * (1f - shake)).scale(gone);
        } else f.m.translate(0f, ry + g, rz).rotateX(lean);
        float roll = t > GO ? 0.5f * smooth(seg(t, GO, GO + 0.8f)) * sin((t - GO) * 2.2f) : 0f;
        f.m.rotateY(roll);

        for (int i = 0; i < 3; i++) {
            // three pieces drop in one after the other and lock
            float land = 0.45f + i * 0.2f, k = seg(t, land - 0.28f, land);
            if (k <= 0f) continue;
            float fall = (1f - in2(k)) * 11f, bump = t > land ? 0.14f * (1f - outElastic(seg(t, land, land + 0.5f))) : 0f;
            f.push();
            f.m.translate(0f, fall + i * 1.5f * BIG, 0f).rotateY((1f - k) * 4f).scale(BIG * (1f + bump), BIG * (1f - bump), BIG * (1f + bump));
            if (i == 0) engine(f);
            else if (i == 1) hull(f);
            else nose(f);
            f.pop();
        }
        if (t >= SEAT) {
            // tied to the outside, facing you
            astronaut.gear = Body.SPACE_HELMET;
            float scared = t < FIRE ? 0.25f : 0.7f;
            f.push();
            f.m.translate(0f, 0.95f, -R * BIG - 0.2f).rotateY(PI);
            float[] p = Body.mix(Body.pose("ra 12 0 24 10; la 12 0 24 10; rl 4 0 5 6; ll 4 0 5 6"), Body.flail(t * 1.1f, 1f), stuck ? 0.15f : scared).clone();
            if (stuck) {
                p = Body.pose("h -8 0 0; ra 160 0 " + Math.round(30 + 20 * sin(t * 12f)) + " 15; la 20 0 20 60").clone();
            } else if (t > GO) {
                // pressed down by the speed
                p[0] = -24f;
                p[6] = 20f + 14f * sin(t * 30f);
                p[10] = 20f + 14f * cos(t * 31f);
                p[14] = 12f * sin(t * 26f);
                p[18] = 12f * cos(t * 25f);
            } else p[1] = 35f * sin(t * 9f);
            astronaut.draw(f, p);
            f.pop();
            for (float y : new float[]{1.55f, 2.05f}) rope(f, y);
        }
        if (during(FIRE, MOON)) plume(f);
        f.pop();
    }

    private void rope(Fx f, float y) {
        final float W = R * BIG;
        float tight = outBack(seg(t, SEAT, SEAT + 0.25f));
        float[][] c = {{-W - 0.04f, 0.1f}, {-0.66f, -W + 0.12f}, {-0.36f, -W - 0.42f}, {0.36f, -W - 0.42f}, {0.66f, -W + 0.12f}, {W + 0.04f, 0.1f}};
        for (int i = 0; i + 1 < c.length; i++) f.bar(c[i][0], y, c[i][1] * tight, c[i + 1][0], y + (i % 2 == 0 ? 0.04f : -0.04f), c[i + 1][1] * tight, 0.045f, 0xC9974F, 0.05f, 0f);
    }

    private void engine(Fx f) {
        f.lathe(new float[]{0.2f, 0.46f, 0.3f, 0.24f}, new float[]{0.16f, -0.32f, 0.1f, 0.2f}, 22, (i, j) -> i == 0 ? 0x2A1C18 : i == 1 ? 0x59616E : STEEL, 0.9f, during(FIRE, MOON) ? 0.25f : 0f);
        f.lathe(new float[]{0f, R, R, R, R}, new float[]{0.18f, 0.18f, 0.5f, 1.35f, 1.5f}, 28, (i, j) -> i == 1 ? RED : i == 3 ? 0x2C3038 : (j / 7 & 1) == 0 ? WHITE : 0xDDE0E6, 0.7f, 0.02f);
        // four fins
        for (int e = 0; e < 4; e++) {
            f.push();
            f.m.rotateY(e * PI / 2f + PI / 4f);
            f.wedge(R - 0.05f, R + 0.72f, -0.05f, 0.05f, -0.28f, R - 0.05f, R + 0.5f, -0.05f, 0.05f, 0.35f, RED, 0.8f, 0.02f);
            f.wedge(R - 0.05f, R + 0.5f, -0.05f, 0.05f, 0.35f, R - 0.05f, R + 0.02f, -0.03f, 0.03f, 1.25f, RED, 0.8f, 0.02f);
            f.box(R + 0.64f, -0.34f, -0.08f, R + 0.76f, 0.34f, 0.08f, 0xF0B52A, 0.7f, 0.05f);
            f.pop();
        }
    }

    private void hull(Fx f) {
        f.lathe(new float[]{R, R, R, R}, new float[]{0f, 0.2f, 1.3f, 1.5f}, 28, (i, j) -> i == 1 ? (j / 7 & 1) == 0 ? WHITE : 0xDDE0E6 : RED, 0.7f, 0.02f);
        for (int e = -1; e <= 1; e += 2) {
            f.push();
            f.m.rotateY(e * 0.95f).translate(0f, 0.9f, -R).rotateX(-PI / 2f);
            f.tube(0.2f, 0f, 0.2f, 0.06f, 16, 0xD9A441, 1f, 0f);
            f.tube(0.145f, 0.05f, 0.13f, 0.08f, 16, 0x9BE4FF, 1f, 0.65f);
            f.pop();
        }
        for (int i = 0; i < 14; i++) {
            float a = i * TAU / 14f;
            f.ball(cos(a) * R, 0.1f, sin(a) * R, 0.03f, 0xF6D9A0, 3, 0.8f, 0f);
            f.ball(cos(a) * R, 1.4f, sin(a) * R, 0.03f, 0xF6D9A0, 3, 0.8f, 0f);
        }
    }

    private void nose(Fx f) {
        f.lathe(new float[]{R, R, 0.6f, 0.52f, 0.38f, 0.18f, 0f}, new float[]{0f, 0.12f, 0.36f, 0.72f, 1.08f, 1.36f, 1.46f}, 28, (i, j) -> i < 1 ? 0x2C3038 : RED, 1f, 0.02f);
        f.bar(0f, 1.42f, 0f, 0f, 1.95f, 0f, 0.025f, STEEL, 0.8f, 0f);
        float on = sin(t * 16f) > 0f ? 1f : 0.2f;
        f.ball(0f, 1.98f, 0f, 0.07f, 0xFF4030, 5, 0.3f, on);
        f.glow(0f, 1.98f, 0f, 0.55f, Fx.a(on * 0.8f, 0xFF4030));
    }

    private void plume(Fx f) {
        f.push();
        f.m.scale(BIG);
        float k = outBack(seg(t, FIRE, FIRE + 0.3f)), big = t > GO ? 1.25f : 0.5f + 0.45f * seg(t, FIRE, GO);
        for (int i = 0; i < 3; i++) {
            float w = (0.46f - i * 0.12f) * (1f + 0.1f * sin(t * 70f + i * 2f)), l = (4.4f - i * 1.1f) * big * k * (1f + 0.14f * sin(t * 53f + i));
            int c = i == 0 ? 0xFF5A14 : i == 1 ? 0xFFAA32 : 0xFFF6D0;
            f.cone(true, 0.05f, -0.2f - l, w, -0.25f, 18, Fx.a(0f, c), Fx.a(0.85f, c), t * 5f, 0.3f);
        }
        f.glow(0f, -0.5f, 0f, 2.1f * k, Fx.a(0.85f, 0xFFA040));
        f.glow(0f, -0.35f, 0f, 0.9f * k, Fx.a(0.9f, 0xFFF4D0));
        for (int i = 0; i < 4; i++) f.glow(0f, -0.9f - i * 0.62f * big, 0f, (0.42f - i * 0.06f) * k, Fx.a(0.7f, 0xFFF0C0));
        f.pop();
    }

    /** Blocky-faced cheese moon with craters. */
    private void moon(Fx f) {
        float k = outBack(seg(t, 3.2f, 3.9f)) * (1f - in2(seg(t, AWAY - 0.12f, AWAY + 0.12f)));
        if (k <= 0.01f) return;
        boolean hit = t > MOON;
        float wob = hit ? 1f - outElastic(seg(t, MOON, MOON + 1.2f)) : 0f;
        f.sprite(true, mx, my, mz + 3f, mr * 3.2f * k, mr * 3.2f * k, t * 0.12f, Fx.RAYS, Fx.a(0.28f, GOLD), false);
        f.glow(mx, my, mz + 2f, mr * 2.4f * k, Fx.a(0.32f, 0xFFE9A8));
        f.push();
        f.m.translate(mx, my + 0.35f * sin(t * 1.6f), mz).rotateX(-0.62f).rotateZ(0.1f * sin(t * 1.3f)).scale(mr * k * (1f + 0.2f * wob), mr * k * (1f - 0.2f * wob), mr * k);
        f.bright = 1f;
        f.ball(0f, 0f, 0f, 1f, 1f, 1f, (i, j) -> (i * 7 + j * 5) % 11 == 0 ? 0xF0DC9A : 0xFBEBB2, 16, 0.05f, 0.45f);
        float[][] craters = {{-0.62f, 0.5f, 0.2f}, {0.55f, 0.66f, 0.15f}, {0.72f, -0.42f, 0.19f}, {-0.7f, -0.36f, 0.13f}, {0.05f, 0.84f, 0.11f}, {-0.2f, -0.82f, 0.16f}};
        for (float[] c : craters) {
            float z = -(float) Math.sqrt(Math.max(0f, 1f - c[0] * c[0] - c[1] * c[1]));
            f.push();
            f.m.rotateTowards(-c[0], -c[1], -z, 0f, 1f, 0f);
            f.m.translate(0f, 0f, -0.985f);
            f.ball(0f, 0f, 0f, c[2], c[2], 0.035f, (i, j) -> 0xDDC47E, 7, 0f, 0.35f);
            f.ball(0f, 0f, -0.012f, c[2] * 0.72f, c[2] * 0.72f, 0.035f, (i, j) -> 0xC9AE68, 7, 0f, 0.35f);
            f.pop();
        }
        // face: sleepy before, wide awake after
        for (int e = -1; e <= 1; e += 2) {
            float open = hit ? 1f : 0.16f;
            f.ball(e * 0.3f, 0.2f, -0.93f, 0.13f, 0.17f * Math.max(open, 0.35f), 0.06f, (i, j) -> hit ? 0xFFFFFF : 0xE3CC86, 9, 0.2f, 0.6f);
            f.ball(e * 0.3f + (hit ? 0.02f * sin(t * 20f) : 0f), 0.2f - (hit ? 0.04f : 0.02f), -0.985f, hit ? 0.06f : 0.11f, hit ? 0.085f : 0.018f, 0.03f, (i, j) -> 0x2A2233, 8, 0.6f, 0f);
            f.push();
            f.m.translate(e * 0.3f, hit ? 0.48f : 0.36f, -0.9f).rotateZ(e * (hit ? -0.3f : 0.16f));
            f.box(-0.13f, -0.02f, -0.05f, 0.13f, 0.03f, 0.02f, 0x8A6E3A);
            f.pop();
            f.ball(e * 0.52f, -0.06f, -0.86f, 0.11f, 0.07f, 0.03f, (i, j) -> 0xF7A58C, 7, 0f, 0.5f);
        }
        if (hit) f.ball(0f, -0.22f, -0.96f, 0.1f, 0.13f, 0.04f, (i, j) -> 0x5A2230, 9, 0f, 0.1f);
        else for (int i = 0; i < 6; i++) {
            float a = PI * (1.15f + i * 0.7f / 6f), b = PI * (1.15f + (i + 1) * 0.7f / 6f);
            f.bar(cos(a) * 0.2f, -0.06f + sin(a) * 0.16f, -0.985f, cos(b) * 0.2f, -0.06f + sin(b) * 0.16f, -0.985f, 0.016f, 0x2A2233, 0f, 0f);
        }
        f.pop();
        // snoring
        if (!hit && k > 0.9f) for (int i = 0; i < 3; i++) {
            float q = (t * 0.6f + i / 3f) % 1f;
            f.sprite(false, mx + mr * 0.7f + q * 3f, my + mr * 0.8f + q * 3f, mz - 2f, 0.5f + q * 0.5f, 0.5f + q * 0.5f, 0.3f * sin(t * 2f + i), Fx.NOTE, Fx.a(sin(q * PI), 0xFFFFFF), true);
        }
    }
}
