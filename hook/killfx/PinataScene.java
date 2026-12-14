package hook.killfx;

/** The victim turns into a party piñata on balloons; blindfolded, you need three tries to burst it open. */
final class PinataScene extends Scene {
    private static final float POP = 0.6f, COME = 0.85f, MISS = 1.5f, ONE = 2.5f, TWO = 3.15f, WIND = 3.45f, THREE = 4.1f, END = 7.2f;
    private static final int[] PARTY = {0xFF4F9A, 0xFFC928, 0x2CC9B8, 0xFF7A2A, 0x7BD63A, 0x9A5CF0};
    private static final int[] SWEET = {0xFF3D6E, 0xFFB81F, 0x2BB8FF, 0x5ED63A, 0xB65CFF, 0xFF7A2A};
    private static final float HANG = 1.95f, BIG = 1.35f;
    private final Body hero;
    private final float roof;
    private final Body.Track swings = new Body.Track().to(0f, 0f, "ra 60 20 10 40; la 70 40 0 60")
        .to(1.15f, 0.25f, "t 8 50 0; h 0 -30 0; ra 70 -40 30 70; la 92 50 0 70; rl -18 0 10 14; ll 24 0 10 28; y -1.2")
        .to(MISS, 0.1f, "t 14 -60 0; h 0 40 0; ra 92 50 0 5; la 84 -10 10 40; rl -18 0 10 14; ll 24 0 10 28; y -1.2")
        .to(2.1f, 0.2f, "t 18 0 8; h 14 20 12; ra 20 0 30 20; la 40 0 50 20; rl 6 0 12 14; ll -4 0 12 14")
        .to(2.36f, 0.16f, "t 0 56 0; h 0 -40 0; ra 100 -50 30 80; la 110 50 0 80; rl -20 0 10 14; ll 26 0 10 30; y -1.4")
        .to(ONE, 0.08f, "t 12 -44 0; h 0 30 0; ra 95 34 0 4; la 88 0 10 40; rl -20 0 10 14; ll 26 0 10 30; y -1.4")
        .to(2.98f, 0.18f, "t 6 -64 0; h 0 46 0; ra 96 70 0 60; la 80 -20 30 80; rl -20 0 10 14; ll 26 0 10 30; y -1.4")
        .to(TWO, 0.08f, "t 10 46 0; h 0 -30 0; ra 92 -30 10 4; la 90 40 0 40; rl -20 0 10 14; ll 26 0 10 30; y -1.4")
        .to(3.85f, 0.32f, "t -16 72 0; h 6 -50 0; ra 150 -40 30 80; la 140 50 0 90; rl -30 0 12 30; ll 60 0 8 80; y -3")
        .to(THREE, 0.07f, "t 24 -66 0; h 0 44 0; ra 98 46 0 0; la 92 0 10 30; rl -32 0 10 10; ll 40 0 10 44; y -2.6")
        .to(4.75f, 0.25f, "h -16 0 0; ra 165 0 24 10; la 165 0 24 10; rl 0 0 8 0; ll 0 0 8 0");

    PinataScene(Place p) {
        super(p, 7.5f);
        this.hero = killer.copy();
        this.hero.gear = Body.BLINDFOLD;
        this.hero.bat = true;
        this.roof = Math.max(4.2f, Math.min(6.4f, ceiling - 0.9f));
    }

    @Override
    float speed() {
        float k = Math.min(seg(t, THREE - 0.1f, THREE - 0.02f), 1f - seg(t, THREE + 0.08f, THREE + 0.2f));
        return 1f - 0.65f * k;
    }

    /** Two paper cannons left and right. */
    private void cannon(float side) {
        float x = side * 4.4f, z = 1.2f, g = ground(x, z);
        sound("burst", 0.9f, 1.15f, x, 0.5f, z);
        real("entity.firework_rocket.large_blast", 0.8f, 1.1f, x, 0.5f, z);
        lamp(x, g + 1f, z, 0xFFE0A0, 1.5f, 8f, 0.3f);
        shake(0.3f);
        part(Fx.FLARE, true).at(x, g + 0.6f, z).size(2.2f, 0.4f).life(0.22f).spin(0f, 3f).color(0xFFFFFFFF, 0x80FFC060);
        for (int i = burst(150); i > 0; i--) {
            float v = rr(0.35f, 1f);
            part(Fx.WHITE, false).at(x, g + 0.5f, z).vel(-side * rr(1f, 8f) * v, rr(9f, 17f) * v, rr(-3.5f, 3.5f) * v).drag(1.7f).fall(5f).flutter().bounce(0f).size(rr(0.05f, 0.1f), 0.06f).spin(rr(0f, 6f), rr(-7f, 7f)).life(rr(1.8f, 3.2f)).color(Fx.a(1f, PARTY[i % 6]), Fx.a(1f, PARTY[(i + 2) % 6])).fadeIn(0.01f);
        }
        for (int i = burst(14); i > 0; i--) part(Fx.STREAK, false).at(x, g + 0.5f, z).vel(-side * rr(2f, 8f), rr(8f, 15f), rr(-3f, 3f)).drag(1.5f).fall(7f).stretch(0.16f).size(0.1f, 0.07f).life(rr(1f, 1.7f)).color(Fx.a(1f, PARTY[i % 6]), Fx.a(0.8f, PARTY[(i + 2) % 6]));
        for (int i = burst(10); i > 0; i--) smoke(x, g + 0.5f, z).vel(-side * rr(0f, 3f), rr(1f, 5f), rr(-1f, 1f)).drag(2.2f).size(0.3f, rr(0.9f, 1.5f)).life(rr(0.6f, 1.2f)).color(0xB0FFFFFF, 0x00E8E0F4);
    }

    /** Swing angle of the hanging donkey, pushed by every hit. */
    private float swing(float t) {
        float a = 0.08f * sin(t * 2.4f);
        a -= 0.5f * kick(t, MISS - 0.12f, 1.1f);
        a += 0.85f * kick(t, ONE, 1.5f);
        a -= 0.95f * kick(t, TWO, 1.5f);
        return a;
    }

    private static float kick(float t, float from, float fade) {
        float k = t - from;
        return k <= 0f ? 0f : (float) Math.exp(-k * fade) * sin(k * 7.2f) * Math.min(1f, k * 12f);
    }

    private static final float[][] TEMPO = {{0f, 1.9f}, {0.85f, 2f}, {1.2f, 2.8f}, {2.2f, 2.7f}, {2.5f, 1.5f}, {2.75f, 2f}, {3.1f, 1.5f}, {3.45f, 2f}, {4f, 1.4f}, {4.7f, 1.2f}, {5.4f, 1.6f}, {6.2f, 2.8f}, {7.5f, 2.8f}};

    @Override
    float[][] tempo() {
        return TEMPO;
    }

    @Override
    void update(float dt) {
        if (at(0.02f)) sound("inflate", 0.9f, 1f, 0f, 1f, 0f);
        if (at(POP)) {
            sound("burst", 0.6f, 1.5f, 0f, 1.5f, 0f);
            sound("fiesta", 0.95f, 1f, 0f, 2f, 0f);
            confetti(0f, 1.4f, 0f, 60, 5f);
            for (int i = burst(20); i > 0; i--) {
                float a = rr(0f, TAU), v = rr(0.6f, 3f);
                smoke(0f, rr(0.6f, 2f), 0f).vel(cos(a) * v, rr(-0.5f, 1.5f), sin(a) * v).drag(2.4f).size(0.4f, rr(0.9f, 1.4f)).life(rr(0.4f, 0.8f)).color(0xD0FFF0F8, 0x00FFC8E0);
            }
            part(Fx.RAYS, true).at(0f, 1.5f, 0.3f).size(1f, 3.6f).life(0.5f).spin(0f, 2f).color(0xC0FFE27A, 0x00FF5A9A);
        }
        if (at(THREE + 0.12f)) {
            cannon(1f);
            cannon(-1f);
        }
        if (at(4.95f)) cannon(1f);
        if (at(5.25f)) cannon(-1f);
        if (at(THREE + 0.15f)) sound("cheer", 0.9f, 1f, 0f, 2f, 0f);
        if (at(WIND)) sound("riser", 0.8f, 1f, 0f, 1.5f, 0f);
        if (at(COME)) puff(hx(), 1f, hz(), 16);
        if (during(POP, 3.4f)) for (int i = count(7f, dt); i > 0; i--)
            part(Fx.NOTE, false).at(rr(-1.6f, 1.6f), rr(1.4f, 2.6f), rr(-0.5f, 1f)).vel(rr(-0.4f, 0.4f), rr(0.8f, 1.5f), 0f).size(0.16f, 0.24f).spin(rr(-0.4f, 0.4f), rr(-1f, 1f)).life(1.1f).color(Fx.a(1f, PARTY[rnd.nextInt(6)]), Fx.a(0.6f, 0xFFFFFF));
        if (at(MISS - 0.06f)) {
            sound("whoosh", 1f, 0.75f, 0f, 1f, 0f);
            sound("partyhorn", 0.5f, 0.8f, 0f, 1f, 0f);
        }
        if (at(ONE - 0.07f) || at(TWO - 0.07f) || at(THREE - 0.07f)) sound("whoosh", 1f, 0.9f, 0f, 1f, 0f);
        if (at(ONE)) whack(Fx.WHACK, 1.3f, 10);
        if (at(TWO)) whack(Fx.BONK, -1.3f, 16);
        if (during(ONE, THREE)) for (int i = count(7f, dt); i > 0; i--) sweet(0f, HANG, 0f, 1.6f, 1.5f);
        if (at(WIND)) sound("charge", 0.7f, 1f, 0f, 1f, -1f);
        if (during(WIND + 0.1f, THREE)) for (int i = count(80f, dt); i > 0; i--) {
            float a = rr(0f, TAU), e = rr(-1f, 1f), r = rr(0.9f, 1.9f);
            part(Fx.FLARE, true).at(hx() - 0.3f + cos(a) * r, 2f + e * r * 0.7f, hz() + sin(a) * r).vel(-cos(a) * r * 4f, -e * r * 2.8f, -sin(a) * r * 4f).size(0.16f, 0.03f).life(0.24f).color(Fx.a(0.3f, 0xFFD23A), 0xFFFFFFFF);
        }
        if (at(THREE)) burstOpen();
        // the fountain keeps pumping for a moment
        if (during(THREE + 0.05f, THREE + 1.15f)) {
            float k = 1f - seg(t, THREE, THREE + 1.15f);
            for (int i = count(75f * k, dt); i > 0; i--) sweet(0f, 0.6f, 0f, 2.8f, 9.5f);
            for (int i = count(190f * k, dt); i > 0; i--) paper(0f, 0.8f, 0f, 3.2f, 10.5f);
        }
        if (at(4.45f) || at(4.75f) || at(4.95f) || at(5.15f) || at(5.4f) || at(5.6f) || at(5.85f)) {
            float x = rr(-4f, 4f), y = Math.min(ceiling - 1f, rr(5f, 7.5f)), z = rr(1f, 5f), hue = rnd.nextFloat();
            play(net.minecraft.class_3417.field_15188, 0.8f, rr(0.9f, 1.3f), x, y, z);
            lamp(x, y, z, Fx.hue(hue, 0.6f, 1f), 1.3f, 13f, 0.5f);
            if (t > 4.6f && t < 4.9f) sound("partyhorn", 0.6f, 1.1f, 0f, 1f, 0f);
            firework(x, y, z, hue);
        }
        if (during(THREE + 0.3f, 6.2f)) for (int i = count(26f, dt); i > 0; i--) {
            // streamers and paper rain
            part(Fx.WHITE, false).at(rr(-3.5f, 3.5f), Math.min(ceiling, rr(4f, 6f)), rr(-2.5f, 3.5f)).vel(rr(-0.5f, 0.5f), -1.2f, rr(-0.5f, 0.5f)).fall(0.6f).drag(0.6f).flutter().bounce(0f).size(0.07f, 0.07f).spin(rr(0f, 6f), rr(-6f, 6f)).life(rr(1.8f, 2.6f)).color(Fx.a(1f, PARTY[rnd.nextInt(6)]), -1);
        }
        for (int i = 0; i < 3; i++) if (at(headBounce(i))) {
            sound("bonk", 0.45f / (i + 1f), 1.2f + i * 0.25f, headX(t), 0f, 1.2f);
            dustRing(headX(t), 1.2f, 5, 1.6f, 0.2f, 0xE8E0D0);
        }
        if (at(END - 0.35f)) {
            puff(hx(), 1f, hz(), 24);
            sound("poof", 0.8f, 1.1f, hx(), 1f, hz());
        }
        if (at(6.6f)) puff(headX(t), 0.4f, 1.2f, 10);
    }

    private void puff(float x, float y, float z, int n) {
        for (int i = burst(n); i > 0; i--) {
            float a = rr(0f, TAU), v = rr(0.5f, 2.6f);
            smoke(x, y + rr(-0.7f, 0.7f), z).vel(cos(a) * v, rr(-0.2f, 1.2f), sin(a) * v).drag(2.6f).size(0.35f, rr(0.8f, 1.3f)).life(rr(0.35f, 0.65f)).color(0xD8FFFFFF, 0x00E8E0F4);
        }
    }

    private void whack(int word, float x, int sweets) {
        float a = swing(t);
        sound("bonk", 1f, 1f, 0f, 1.5f, 0f);
        sound("punch", 0.8f, 1.2f, 0f, 1.5f, 0f);
        real("entity.player.attack.crit", 0.9f, 0.8f, 0f, 1.5f, 0f);
        shake(0.2f);
        impact(x * 0.35f, HANG, -0.4f, 2.2f, 0xFFD23A);
        word(word, x, 3f, -0.7f, 0.78f, 0.6f);
        for (int i = burst(sweets); i > 0; i--) sweet(0f, HANG, 0f, 4f, 3f);
        confetti(0f, HANG, 0f, 45, 6f);
        part(Fx.STAR, false).at(x * 0.4f, HANG + 0.3f, -0.4f).vel(x * 2f, 3f, -1f).fall(7f).size(0.3f, 0.1f).spin(a, 6f).life(0.8f);
    }

    private void burstOpen() {
        sound("burst", 1f, 1f, 0f, 1.5f, 0f);
        sound("bighit", 0.9f, 1.1f, 0f, 1.5f, 0f);
        sound("boom", 1f, 1.25f, 0f, 1.5f, 0f);
        shake(0.9f);
        shock(0f, HANG, 0f, 12f, 0.06f, 0.6f);
        lamp(0f, HANG, 0f, 0xFFD080, 2.2f, 16f, 0.6f);
        Word w = word(Fx.FIESTA, 0f, 4f, -0.6f, 1.25f, 1.8f);
        w.rise = 0.7f;
        impact(0f, HANG, 0f, 4f, 0xFFE27A);
        wave(0f, 0f, 0f, 0.5f, 11f, 0.7f, Fx.SHOCK, 0xFF7AB8, true);
        wave(0f, HANG, 0f, 0.4f, 5f, 0.5f, Fx.RING, 0x7AE8FF, false);
        part(Fx.RAYS, true).at(0f, HANG, 0.4f).size(3f, 9f).life(0.8f).spin(0f, 1.8f).color(0xD0FFE27A, 0x00FF5A9A);
        for (int i = burst(110); i > 0; i--) sweet(0f, HANG, 0f, 9f, 10f);
        confetti(0f, HANG, 0f, 480, 15f);
        // scraps of the donkey
        for (int i = burst(40); i > 0; i--) {
            float a = rr(0f, TAU), v = rr(2f, 8f);
            Bit b = bit(Bit.CUBE, cos(a) * 0.3f, HANG + rr(-0.3f, 0.3f), sin(a) * 0.5f, cos(a) * v, rr(2f, 9f), sin(a) * v, rr(0.1f, 0.24f), PARTY[i % 6], rr(1.6f, 2.8f)).look("donkey.scrap", 0.12f);
            b.size *= 2.1f;
            b.fall = 12f;
        }
        // legs, ears and the tail fly off in one piece
        for (int i = 0; i < 7; i++) {
            float a = i * TAU / 7f + rr(-0.3f, 0.3f), v = rr(3f, 6f);
            Bit b = bit(Bit.LOLLI, cos(a) * 0.4f, HANG + rr(-0.5f, 0.4f), sin(a) * 0.6f, cos(a) * v, rr(5f, 10f), sin(a) * v, BIG, 0xFFFFFF, rr(2.2f, 3f)).look(i < 4 ? "donkey.leg" : i < 6 ? "donkey.ear" : "donkey.tail", i < 4 ? 0.13f : 0.05f);
            b.fall = 15f;
        }
        for (int i = burst(26); i > 0; i--) {
            float a = rr(0f, TAU), v = rr(5f, 11f);
            part(Fx.STREAK, false).at(0f, HANG, 0f).vel(cos(a) * v, rr(3f, 9f), sin(a) * v).drag(1.8f).fall(7f).stretch(0.16f).size(0.09f, 0.07f).life(rr(0.9f, 1.5f)).color(Fx.a(1f, PARTY[i % 6]), Fx.a(0.8f, PARTY[(i + 2) % 6]));
        }
    }

    private void sweet(float x, float y, float z, float wide, float up) {
        float a = rr(0f, TAU), v = wide * rr(0.25f, 1f);
        int r = rnd.nextInt(18), kind = r < 6 ? Bit.CANDY : r < 8 ? Bit.LOLLI : r < 10 ? Bit.COIN : r < 11 ? Bit.TACO : r < 12 ? Bit.INGOT : r < 13 ? Bit.GIFT : r < 15 ? Bit.DONUT : Bit.BEAR;
        float size = switch (kind) {
            case Bit.CANDY -> rr(0.24f, 0.4f);
            case Bit.LOLLI -> 0.32f;
            case Bit.COIN -> 0.26f;
            case Bit.TACO -> 0.42f;
            case Bit.INGOT -> 0.28f;
            case Bit.GIFT -> 0.34f;
            case Bit.DONUT, Bit.BEAR -> 0.36f;
            default -> 0.22f;
        };
        bit(kind, x + cos(a) * 0.15f, y, z + sin(a) * 0.15f, cos(a) * v, up * rr(0.45f, 1.1f), sin(a) * v, size, kind == Bit.INGOT ? rnd.nextBoolean() ? 0xFFCB2E : 0x57E8DC : SWEET[rnd.nextInt(6)], Math.max(0.8f, 6.9f - t) * rr(0.82f, 1f));
    }

    private void confetti(float x, float y, float z, int n, float speed) {
        for (int i = burst(n); i > 0; i--) paper(x, y, z, speed, speed * 0.8f);
    }

    private void paper(float x, float y, float z, float wide, float up) {
        float a = rr(0f, TAU), v = wide * rr(0.15f, 1f);
        part(Fx.WHITE, false).at(x + cos(a) * 0.2f, y + rr(-0.3f, 0.3f), z + sin(a) * 0.2f).vel(cos(a) * v, up * rr(0.1f, 1f), sin(a) * v).drag(2f).fall(4.6f).flutter().bounce(0f).size(rr(0.045f, 0.085f), 0.05f)
            .spin(rr(0f, 6f), rr(-7f, 7f)).life(rr(1.6f, 3f)).color(Fx.a(1f, PARTY[rnd.nextInt(6)]), Fx.a(1f, PARTY[rnd.nextInt(6)])).fadeIn(0.01f);
    }

    private void firework(float x, float y, float z, float hue) {
        int c = Fx.hue(hue, 0.6f, 1f), c2 = Fx.hue(hue + 0.14f, 0.8f, 1f);
        part(Fx.GLOW, true).at(x, y, z).size(4f, 1.5f).life(0.3f).color(0xFFFFFFFF, Fx.a(0.2f, c)).fadeIn(0.02f);
        for (int i = burst(80); i > 0; i--) {
            float a = rr(0f, TAU), e = (float) Math.asin(rr(-1f, 1f)), v = rr(7f, 10.5f);
            part(Fx.STREAK, true).at(x, y, z).vel(cos(a) * cos(e) * v, sin(e) * v, sin(a) * cos(e) * v).drag(1.9f).fall(2.5f).stretch(0.12f).size(0.09f, 0.03f).life(rr(0.7f, 1.1f)).color(Fx.a(1f, c), Fx.a(0.8f, c2));
        }
    }

    private float hx() {
        return -0.35f;
    }

    private float hz() {
        return -2f;
    }

    private static float headBounce(int i) {
        return THREE + (i == 0 ? 1.15f : i == 1 ? 1.65f : 1.95f);
    }

    private float headX(float t) {
        return 1.9f * seg(t, THREE, THREE + 1.15f) + 0.9f * seg(t, THREE + 1.15f, THREE + 1.65f) + 0.8f * out3(seg(t, THREE + 1.65f, THREE + 2.5f));
    }

    private float headY(float t) {
        float a = seg(t, THREE, headBounce(0)), b = seg(t, headBounce(0), headBounce(1)), c = seg(t, headBounce(1), headBounce(2));
        float high = Math.min(5f, ceiling - 2.5f);
        if (a < 1f) return HANG * (1f - a) + 4f * Math.max(1f, high - 0.7f) * a * (1f - a);
        return 4f * 0.75f * b * (1f - b) + 4f * 0.2f * c * (1f - c);
    }

    @Override
    void draw(Fx f) {
        if (t > THREE && t < THREE + 1f) f.light(0f, 1.6f, 0f, 0xFFD890, 1.2f * (1f - seg(t, THREE, THREE + 1f)), 8f);
        // coloured party lights wander over the ground
        if (t > POP) for (int i = 0; i < 3; i++) {
            float a = t * (1.6f + i * 0.35f) + i * TAU / 3f, on = seg(t, POP, POP + 0.2f) * (1f - seg(t, 6.4f, END)) * (0.75f + 0.25f * sin(t * 12f + i * 2f));
            f.light(cos(a) * 3.6f, 1.5f, sin(a) * 3f + 0.5f, Fx.hue(t * 0.22f + i / 3f, 0.85f, 1f), 0.85f * on, 5.5f);
        }
        if (t < POP) {
            // blown up like a balloon
            float k = smooth(seg(t, 0.02f, POP)), wob = sin(t * 34f) * 0.07f * k, fat = 1f + 0.75f * k;
            decal(f, false, 0f, 0f, 0.6f + 0.3f * k, 0f, Fx.SHADOW, 0x90FFFFFF);
            f.push();
            f.m.translate(0f, 0.75f * k * k, 0f).rotateY(PI).rotateZ(0.14f * sin(t * 19f) * k).translate(0f, 0.95f, 0f).scale(fat + wob, 1f + 0.12f * k - wob, fat - wob).translate(0f, -0.95f, 0f);
            f.flash = 0.8f * seg(t, POP - 0.08f, POP);
            victim.draw(f, Body.mix(Body.pose("h 0 0 0"), Body.pose("h -20 0 0; ra 10 0 78 0; la 10 0 78 0; rl 0 0 26 0; ll 0 0 26 0"), Math.min(1f, k * 1.6f)));
            f.flash = 0f;
            f.pop();
        } else if (t < THREE) donkey(f);
        balloons(f);
        if (t > THREE && t < 6.62f) {
            float x = headX(t), roll = -(x / 0.24f) * 0.5f - 9f * (1f - seg(t, THREE, THREE + 1.2f));
            float g = Math.max(-1f, ground(x, 1.2f)) * seg(t, THREE + 0.5f, THREE + 1.1f);
            decal(f, false, x, 1.2f, 0.4f, 0f, Fx.SHADOW, Fx.a(0.7f / (1f + headY(t)), 0xFFFFFF));
            victim.gear = Body.PARTY_HAT;
            victim.dizzy = true;
            boolean rest = t > THREE + 2.45f;
            f.push();
            f.m.translate(x, g + headY(t) + 0.26f, 1.2f * seg(t, THREE, THREE + 0.5f)).rotateY(PI).rotateZ(rest ? 0.18f * sin(t * 5f) * (1f - seg(t, 6f, 6.6f)) : -roll).translate(0f, -0.26f, 0f);
            victim.drawHead(f);
            f.pop();
            if (rest) dizzyStars(f, x, g + 0.95f, 1.2f, 0.4f);
        }
        if (t > COME && t < END - 0.3f) hero(f);
        if (f.models) party(f);
    }

    private static final float[][] POLES = {{-5.4f, -0.6f}, {-3.5f, 3.6f}, {3.5f, 3.6f}, {5.4f, -0.6f}};
    private static final Studio.Style PLAIN = new Studio.Style();

    /** The garden party round it: poles with strings of lights and pennants, balloons and two confetti cannons. */
    private void party(Fx f) {
        float high = Math.min(5.18f, ceiling - 0.6f), end = 1f - seg(t, END - 0.45f, END - 0.1f);
        float[][] tops = new float[4][];
        float[] ups = new float[4];
        for (int i = 0; i < 4; i++) {
            float x = POLES[i][0], z = POLES[i][1], g = Math.max(-2f, ground(x, z)), up = ups[i] = outBack(seg(t, 0.3f + i * 0.07f, 0.75f + i * 0.07f)) * end;
            tops[i] = new float[]{x, g + (high - 0.25f) * up, z};
            if (up < 0.02f) continue;
            decal(f, false, x, z, 0.5f, 0f, Fx.SHADOW, 0x70FFFFFF);
            f.push();
            f.m.translate(x, g, z).rotateY(i * 1.3f).rotateZ((1f - seg(t, 0.3f + i * 0.07f, 1.2f)) * 0.12f * sin(t * 22f)).scale(Math.min(1f, up * 1.5f), high / 5.18f * up, Math.min(1f, up * 1.5f));
            f.model(piece("party.pole"), PLAIN);
            f.pop();
            // three balloons tied to each pole
            for (int k = 0; k < 3; k++) {
                float a = k * TAU / 3f + i, s = 0.52f * outBack(seg(t, 0.75f + i * 0.07f + k * 0.06f, 1.15f + i * 0.07f + k * 0.06f)) * end;
                if (s > 0.02f) balloon(f, x + cos(a) * 0.3f + 0.05f * sin(t * 1.9f + k + i), tops[i][1] + 0.5f + (k == 0 ? 0.36f : 0f) + 0.05f * sin(t * 2.3f + k * 2f), z + sin(a) * 0.3f, s, PARTY[(i * 2 + k) % 6], x, tops[i][1] - 0.2f, z);
            }
        }
        for (int i = 0; i < 3; i++) if (Math.min(ups[i], ups[i + 1]) > 0.5f) string(f, tops[i], tops[i + 1], i, Math.min(1f, (Math.min(ups[i], ups[i + 1]) - 0.5f) * 2f));
        for (int s = -1; s <= 1; s += 2) {
            float in = outBack(seg(t, WIND - 0.15f, WIND + 0.2f)) * (1f - seg(t, 6f, 6.4f));
            if (in < 0.02f) continue;
            float x = s * 4.4f, z = 1.2f, g = Math.max(-2f, ground(x, z)), back = 0f;
            for (float shot : new float[]{THREE + 0.12f, s > 0 ? 4.95f : 5.25f}) if (t > shot) back += Math.exp(-(t - shot) * 7f) * Math.min(1f, (t - shot) * 30f);
            decal(f, false, x, z, 0.7f, 0f, Fx.SHADOW, 0x80FFFFFF);
            f.push();
            f.m.translate(x, g + 0.45f * in, z).rotateY(PI).rotateZ(-s * (0.3f + 0.12f * back)).translate(0f, -0.2f * back, 0f).scale(in * (1f + 0.12f * back), in * (1f - 0.22f * back), in * (1f + 0.12f * back));
            f.model(piece("party.cannon"), PLAIN);
            f.pop();
        }
    }

    /** A sagging string with a light or a pennant every hand's breadth. */
    private void string(Fx f, float[] a, float[] b, int n, float k) {
        float[] o = null;
        int steps = 22;
        for (int i = 0; i <= steps; i++) {
            float q = i / (float) steps, x = a[0] + (b[0] - a[0]) * q, z = a[2] + (b[2] - a[2]) * q, sag = 4f * q * (1f - q), sway = 0.05f * sin(t * 2.1f + q * 5f + n) * sag;
            // it swings when the piñata blows up
            sway += 0.28f * sag * kick(t, THREE, 2.2f);
            float y = a[1] + (b[1] - a[1]) * q - 0.75f * sag * k;
            z += sway;
            if (o != null) f.bar(o[0], o[1], o[2], x, y, z, 0.014f, 0x22242A, 0f, 0f);
            o = new float[]{x, y, z};
            if (i == 0 || i == steps) continue;
            f.push();
            f.m.translate(x, y, z).rotateY((float) -Math.atan2(b[2] - a[2], b[0] - a[0])).rotateX(sway * 2.5f + (i % 2 == 0 ? 0.25f * sin(t * 5f + i) : 0f));
            if (i % 2 == 0) pile(f, "party.flag", PARTY[(i / 2 + n) % 6]);
            else {
                int c = PARTY[(i / 2 + n * 2) % 6];
                float on = 0.35f + 0.65f * Math.max(0f, sin(t * 9f - i * 1.4f + n));
                f.m.translate(0f, -0.04f, 0f).scale(1.5f);
                pile(f, "party.socket", 0xFFFFFF);
                pile(f, "party.bulb", Fx.mix(0x302820, Fx.mix(c, 0xFFFFFF, 0.25f), on));
                f.glow(0f, -0.12f, 0f, 0.34f, Fx.a(0.55f * on * k, c));
            }
            f.pop();
        }
    }

    /** A shiny balloon on its string. */
    private void balloon(Fx f, float x, float y, float z, float s, int rgb, float fx, float fy, float fz) {
        f.bar(fx, fy, fz, x, y - s * 0.6f, z, 0.008f, 0xF4F0E6, 0f, 0.1f);
        f.push();
        f.m.translate(x, y, z).rotateZ((fx - x) * 0.6f).rotateX((z - fz) * 0.6f).scale(s);
        pile(f, "party.balloon", rgb);
        f.pop();
    }

    private void hero(Fx f) {
        hero.time = t;
        float g = Math.max(-1f, ground(hx(), hz()));
        // the missed swing spins you round twice
        float spin = -TAU * 2f * out3(seg(t, MISS - 0.04f, MISS + 0.62f)), full = -TAU * out3(seg(t, THREE, THREE + 0.5f));
        float hop = t > 4.6f ? 0.42f * Math.abs(sin((t - 4.6f) * 7.5f)) : 0f, sway = during(1.9f, 2.25f) ? 0.14f * sin(t * 18f) : 0f;
        float[] p = swings.get(t);
        if (t > 4.75f) {
            p = p.clone();
            p[8] = 24f + 20f * sin(t * 15f);
            p[12] = 24f - 20f * sin(t * 15f);
            p[17] = p[21] = 45f * Math.max(0f, cos((t - 4.6f) * 15f));
            hero.gear = Body.PARTY_HAT;
        }
        decal(f, false, hx(), hz(), 0.55f, 0f, Fx.SHADOW, 0x88FFFFFF);
        f.push();
        f.m.translate(hx() + sway, g + hop, hz()).rotateY(spin + full).rotateZ(sway);
        hero.draw(f, p);
        f.pop();
        for (float hit : new float[]{MISS, ONE, TWO, THREE}) {
            float k = seg(t, hit - 0.1f, hit + 0.16f);
            if (k <= 0f || k >= 1f) continue;
            f.push();
            f.m.translate(hx(), 1.3f, hz()).rotateZ(hit == TWO ? -0.3f : 0.22f);
            float dir = hit == TWO ? -1f : 1f;
            f.flat(true, 0f, 0f, 0f, 2f, 1.2f + dir * (k * 3.4f - 1.7f), Fx.SLASH, Fx.a(0.9f * (1f - k), hit == THREE ? 0xFFD23A : 0xFFFFFF), true);
            f.pop();
        }
        if (during(WIND, THREE)) f.glow(hx() - 0.5f, 2.2f, hz() - 0.3f, 1.5f * seg(t, WIND, THREE), Fx.a(0.7f, 0xFFD23A));
    }

    private void balloons(Fx f) {
        if (t < POP || t > 6f) return;
        float free = t > THREE ? in2(t - THREE) * 5.5f + (t - THREE) * 1.5f : 0f, in = outBack(seg(t, POP, POP + 0.35f)), a = t < THREE ? swing(t) : 0f;
        float out = 1f - seg(t, 5.5f, 5.95f);
        int[] cs = {0xF2323F, 0xFFC61F, 0x2F8CFF, 0x4ECB3A, 0xD65CF2};
        for (int i = 0; i < 5; i++) {
            float an = i * TAU / 5f + 0.3f, r = 0.42f + free * 0.16f, x = cos(an) * r + a * 0.35f + 0.06f * sin(t * 2f + i), z = sin(an) * r + 0.06f * cos(t * 1.7f + i), y = roof - 0.55f + (i % 2) * 0.28f + free * (1f + i * 0.07f) + 0.07f * sin(t * 2.7f + i * 2f);
            float s = 0.33f * in * out;
            if (s < 0.02f) continue;
            float bx = t < THREE ? sin(a) * 0.4f : x * 0.7f, by = t < THREE ? HANG + 0.95f : y - 1.5f, bz = t < THREE ? 0f : z * 0.7f;
            final int c = cs[i];
            if (f.models) {
                balloon(f, x, y, z, s * 2.2f, c, bx, by, bz);
                continue;
            }
            f.bar(bx, by, bz, x, y - s * 1.2f, z, 0.011f, 0xF4F0E6, 0f, 0.1f);
            f.ball(x, y, z, s, s * 1.22f, s, (p, q) -> c, 11, 0.9f, 0.12f);
            f.push();
            f.m.translate(x, y - s * 1.28f, z).scale(s * 0.3f);
            f.lathe(new float[]{0.5f, 0.1f, 0f}, new float[]{-0.3f, 0.35f, 0.4f}, 8, c, 0.3f, 0.1f);
            f.pop();
        }
    }

    private void donkey(Fx f) {
        float a = swing(t), in = outElastic(seg(t, POP, POP + 0.8f)), hurt = Math.max(1f - seg(t, ONE, ONE + 0.12f) * 1f, 0f) * (t >= ONE ? 1f : 0f) + (t >= TWO ? 1f - seg(t, TWO, TWO + 0.12f) : 0f);
        float shake = t > WIND ? 0.02f * sin(t * 70f) * seg(t, WIND, THREE) : 0f;
        decal(f, false, sin(a) * 0.8f, 0f, 0.95f, 0f, Fx.SHADOW, 0x80FFFFFF);
        f.push();
        f.m.translate(0f, HANG + 0.95f, 0f).rotateZ(a).rotateX(0.16f * sin(t * 2.1f) + 0.3f * a).rotateY(-PI / 2f + 0.5f * sin(t * 0.9f) + a * 0.9f).translate(shake, -0.95f, 0f);
        f.m.translate(0f, 0.95f, 0f).scale(BIG * (0.35f + 0.65f * in)).translate(0f, -0.95f, 0f);
        f.flash = Math.min(0.8f, hurt);
        if (f.models) {
            paperDonkey(f, a);
            f.flash = 0f;
            f.pop();
            return;
        }
        // rope round the belly
        f.bar(0f, 0.95f, 0f, 0f, 0.36f, 0f, 0.025f, 0xC9974F, 0f, 0f);
        // body in layers of fringed paper
        for (int i = 0; i < 6; i++) fringe(f, -0.36f, 0.36f, -0.62f, 0.62f, -0.36f + i * 0.125f, 0.125f, i);
        for (int e = 0; e < 4; e++) {
            float x = (e & 1) == 0 ? -0.22f : 0.22f, z = e < 2 ? -0.44f : 0.44f;
            f.push();
            f.m.translate(x, -0.34f, z).rotateX(0.35f * sin(t * 8f + e * 1.6f) * (0.35f + Math.abs(a)));
            for (int i = 0; i < 4; i++) fringe(f, -0.12f, 0.12f, -0.12f, 0.12f, -0.56f + i * 0.14f, 0.14f, i + e);
            f.box(-0.12f, -0.62f, -0.12f, 0.12f, -0.55f, 0.12f, 0x3A2C3A);
            f.pop();
        }
        // neck, mane and the victim's own head with donkey ears
        f.push();
        f.m.translate(0f, 0.26f, 0.52f).rotateX(0.5f);
        for (int i = 0; i < 3; i++) fringe(f, -0.19f, 0.19f, -0.2f, 0.2f, i * 0.13f, 0.13f, i + 2);
        f.m.translate(0f, 0.38f, 0.04f).rotateX(-0.5f).rotateZ(0.12f * sin(t * 5f)).rotateY(0.35f * sin(t * 3f));
        f.push();
        f.m.scale(1.3f);
        victim.dizzy = t > ONE;
        victim.gear = Body.NONE;
        victim.drawHead(f);
        f.pop();
        for (int e = -1; e <= 1; e += 2) {
            f.push();
            f.m.translate(e * 0.2f, 0.64f, -0.06f).rotateZ(-e * (0.3f + 0.14f * sin(t * 7f + e)));
            f.wedge(-0.09f, 0.09f, -0.05f, 0.05f, 0f, -0.03f, 0.03f, -0.03f, 0.03f, 0.46f, PARTY[e < 0 ? 0 : 2], 0f, 0.1f);
            f.box(-0.045f, 0.05f, 0.045f, 0.045f, 0.26f, 0.06f, 0xFFE0EC);
            f.pop();
        }
        f.pop();
        // tail
        f.push();
        f.m.translate(0f, 0.2f, -0.62f).rotateX(0.7f + 0.3f * sin(t * 9f)).rotateY(0.4f * sin(t * 11f));
        f.bar(0f, 0f, 0f, 0f, -0.42f, 0f, 0.035f, 0xFF7A2A, 0f, 0.1f);
        for (int i = 0; i < 6; i++) f.bar(0f, -0.4f, 0f, cos(i) * 0.1f, -0.64f, sin(i) * 0.1f, 0.022f, PARTY[i], 0f, 0.15f);
        f.pop();
        // it cracks open more with every hit
        int cracks = t > TWO ? 3 : t > ONE ? 1 : 0;
        for (int i = 0; i < cracks; i++) {
            f.bar(0.38f, 0.22f - i * 0.2f, -0.2f + i * 0.2f, 0.38f, 0.05f - i * 0.12f, 0.06f + i * 0.14f, 0.022f, 0xFFF6B0, 0f, 1f);
            f.bar(-0.38f, 0.2f - i * 0.2f, 0.24f - i * 0.2f, -0.38f, 0.04f - i * 0.12f, -0.04f - i * 0.1f, 0.022f, 0xFFF6B0, 0f, 1f);
            f.glow(0f, 0.1f - i * 0.1f, 0f, 1.1f, Fx.a(0.22f, 0xFFE27A));
        }
        f.flash = 0f;
        f.pop();
    }

    /** The real thing: thousands of paper strips on papier-mache. Every hit leaves a dent. */
    private void paperDonkey(Fx f, float a) {
        Studio.Style body = new Studio.Style();
        float one = seg(t, ONE - 0.01f, ONE + 0.04f), two = seg(t, TWO - 0.01f, TWO + 0.04f), side = t >= TWO ? -1f : 1f, k = t >= TWO ? two : one;
        if (k > 0f) {
            body.dent[0] = side * 0.36f;
            body.dent[1] = 0.05f;
            body.dent[2] = 0.1f;
            body.dent[3] = 0.42f;
            body.push[0] = -side * 0.17f * k;
        }
        // it swells before it bursts
        float full = seg(t, WIND + 0.2f, THREE);
        f.push();
        f.m.translate(0f, 0.95f, 0f).scale(0.8f, 0.5f, 0.8f).translate(0f, -0.9f, 0f);
        f.model(piece("party.rope"), PLAIN);
        f.pop();
        f.push();
        f.m.scale(1f + 0.12f * full, 1f + 0.08f * full, 1f + 0.06f * full);
        f.model(piece("donkey.body"), body);
        f.pop();
        for (int e = 0; e < 4; e++) {
            f.push();
            f.m.translate((e & 1) == 0 ? -0.19f : 0.19f, -0.26f, e < 2 ? -0.42f : 0.4f).rotateX(0.35f * sin(t * 8f + e * 1.6f) * (0.35f + Math.abs(a))).rotateY(e * 1.57f);
            f.model(piece("donkey.leg"), PLAIN);
            f.pop();
        }
        f.push();
        f.m.translate(0f, 0.2f, 0.5f).rotateX(0.5f);
        f.model(piece("donkey.neck"), PLAIN);
        f.m.translate(0f, 0.36f, 0.03f).rotateX(-0.5f).rotateZ(0.12f * sin(t * 5f)).rotateY(0.35f * sin(t * 3f));
        f.push();
        f.m.scale(1.3f);
        victim.dizzy = t > ONE;
        victim.gear = Body.NONE;
        victim.drawHead(f);
        f.pop();
        for (int e = -1; e <= 1; e += 2) {
            f.push();
            f.m.translate(e * 0.2f, 0.62f, -0.02f).rotateZ(-e * (0.3f + 0.14f * sin(t * 7f + e))).rotateY(-e * 0.3f);
            f.model(piece("donkey.ear"), PLAIN);
            f.pop();
        }
        f.pop();
        f.push();
        f.m.translate(0f, 0.16f, -0.66f).rotateX(0.7f + 0.3f * sin(t * 9f)).rotateY(0.4f * sin(t * 11f));
        f.model(piece("donkey.tail"), PLAIN);
        f.pop();
        // light breaks out of the cracks
        float lit = t > TWO ? 0.5f + 0.5f * full : t > ONE ? 0.25f : 0f;
        if (lit > 0f) {
            float beat = 0.7f + 0.3f * sin(t * 26f);
            for (int s = -1; s <= 1; s += 2) f.glow(s * 0.34f, 0.05f, 0.1f, 0.7f + full, Fx.a(0.55f * lit * beat, 0xFFE27A));
            f.spot(0f, 0f, -0.9f, 0xFFD070, 1.2f * lit * beat, 2.2f);
            for (int i = 0; i < 9; i++) {
                float an = i * 0.698f + t * 0.5f, l = (0.7f + 0.5f * sin(i * 2.4f + t * 9f)) * lit * (1f + full);
                f.sheet(true, new float[]{0f, 0.05f, 0f, 0f, 0.05f, 0f, 0f, 0.05f + sin(an + 0.07f) * l, cos(an + 0.07f) * l, 0f, 0.05f + sin(an - 0.07f) * l, cos(an - 0.07f) * l}, Fx.WHITE, Fx.a(0.5f * beat, 0xFFE89A), 0x00FFC040, true);
            }
        }
    }

    /** One row of crepe paper: a block with a ragged hem standing off a little. */
    private void fringe(Fx f, float x0, float x1, float z0, float z1, float y, float h, int row) {
        int c = PARTY[Math.floorMod(row, 6)], d = Fx.mix(c, 0, 0.16f);
        f.wedge(x0 - 0.03f, x1 + 0.03f, z0 - 0.03f, z1 + 0.03f, y, x0, x1, z0, z1, y + h, c, 0.05f, 0.1f);
        float step = 0.11f;
        int nx = Math.max(2, Math.round((x1 - x0) / step)), nz = Math.max(2, Math.round((z1 - z0) / step));
        float wx = (x1 - x0) / nx, wz = (z1 - z0) / nz, flap = 0.03f + 0.015f * sin(t * 9f + row);
        for (int i = 0; i < nx; i++) {
            float a = x0 + i * wx, b = a + wx;
            int col = i % 2 == 0 ? c : d;
            f.quad(a, y - 0.045f, z1 + 0.03f + flap, b, y - 0.045f, z1 + 0.03f + flap, b, y + 0.02f, z1 + 0.031f, a, y + 0.02f, z1 + 0.031f, col, 0f, 0.1f);
            f.quad(b, y - 0.045f, z0 - 0.03f - flap, a, y - 0.045f, z0 - 0.03f - flap, a, y + 0.02f, z0 - 0.031f, b, y + 0.02f, z0 - 0.031f, col, 0f, 0.1f);
        }
        for (int i = 0; i < nz; i++) {
            float a = z0 + i * wz, b = a + wz;
            int col = i % 2 == 0 ? c : d;
            f.quad(x1 + 0.03f + flap, y - 0.045f, b, x1 + 0.03f + flap, y - 0.045f, a, x1 + 0.031f, y + 0.02f, a, x1 + 0.031f, y + 0.02f, b, col, 0f, 0.1f);
            f.quad(x0 - 0.03f - flap, y - 0.045f, a, x0 - 0.03f - flap, y - 0.045f, b, x0 - 0.031f, y + 0.02f, b, x0 - 0.031f, y + 0.02f, a, col, 0f, 0.1f);
        }
    }
}
