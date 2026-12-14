package hook.killfx;

import org.joml.Matrix4f;

/** You, with headband and belt, finish the victim with a full martial arts combo. */
final class KungFuScene extends Scene {
    private static final float STOP = 0.42f, HIYA = 0.62f, COMBO = 1.2f, WIND = 2.2f, UPPER = 2.62f, AIR = 3.1f, SLAM = 3.95f, DOWN = 4.1f, HERO = 4.45f, BOOM = 5.7f, GONE = 6.25f;
    /** Moments of the fast hits. */
    private static final float[] HITS = {1.2f, 1.34f, 1.47f, 1.59f, 1.69f, 1.78f, 1.86f, 1.94f, 2.01f, 2.08f};
    private static final float[] KICKS = {3.18f, 3.36f, 3.54f};
    private static final int FIRE = 0xFFB03A, CHI = 0x5AC8FF;
    private final Body hero;
    private final float top, planted;

    private static final String GUARD = "t 10 -28 0; h -6 24 0; ra 62 30 8 95; la 82 8 4 62; rl -22 0 9 18; ll 34 0 8 38; y -1.6",
        CRANE = "h 0 0 0; ra 35 0 128 35; la 35 0 128 35; rl 96 -6 0 112; ll -2 0 0 5; y 0.5",
        JAB_R = "t 12 36 0; h -8 -32 0; ra 92 8 0 0; la 70 25 4 118; rl -30 0 10 12; ll 36 0 8 40; y -2",
        JAB_L = "t 12 -36 0; h -8 32 0; la 92 8 0 0; ra 70 25 4 118; rl -30 0 10 12; ll 36 0 8 40; y -2",
        CROUCH = "t 34 46 0; h -26 -36 0; ra -18 10 14 105; la 62 20 4 100; rl -34 0 10 58; ll 62 0 10 84; y -4.6",
        UPPERCUT = "t -14 -26 0; h -24 10 0; ra 172 4 4 14; la -24 0 26 40; rl -14 0 4 8; ll 26 0 4 52; y 1.5",
        SPIN = "t -16 0 24; h 0 20 0; ra 30 0 62 50; la 40 0 70 40; rl 12 0 8 112; ll 92 0 12 0",
        AXE_UP = "t -18 0 0; h 14 0 0; ra -10 0 58 40; la -10 0 58 40; rl 158 0 0 0; ll -12 0 4 74",
        AXE_DOWN = "t 38 0 0; h -10 0 0; ra -40 0 50 20; la -40 0 50 20; rl 34 0 0 0; ll -24 0 4 88",
        LANDING = "t 48 14 0; h -44 0 0; ra 62 8 6 0; la -72 0 34 8; rl 104 0 12 128; ll -18 0 16 92; y -6.2",
        PROUD = "t -5 0 0; h -10 0 0; ra 44 52 2 96; la 40 52 2 100; rl 0 0 8 0; ll 0 0 8 0",
        BOW = "t 52 0 0; h 12 0 0; ra 62 40 0 92; la 62 40 0 92; rl -3 0 1 0; ll -3 0 1 0";

    private final Body.Track moves = new Body.Track().to(0f, 0f, "t 46 0 0; h -34 0 0; ra -62 0 12 8; la -62 0 12 8; rl 52 0 4 60; ll -34 0 4 40; y -3.5")
        .to(STOP, 0.12f, GUARD).to(HIYA + 0.04f, 0.16f, CRANE).to(1.16f, 0.12f, GUARD)
        .to(1.2f, 0.06f, JAB_R).to(1.34f, 0.08f, JAB_L).to(1.47f, 0.08f, "t 4 -44 12; h 0 34 0; ra 50 0 30 90; la 62 10 20 90; rl 64 10 34 4; ll -8 0 4 24; y -1").to(1.59f, 0.07f, JAB_R).to(1.69f, 0.06f, JAB_L).to(1.78f, 0.05f, JAB_R)
        .to(1.86f, 0.05f, JAB_L).to(1.94f, 0.05f, JAB_R).to(2.01f, 0.05f, JAB_L).to(2.08f, 0.05f, JAB_R)
        .to(WIND + 0.12f, 0.12f, CROUCH).to(UPPER, 0.07f, UPPERCUT).to(AIR, 0.16f, SPIN).to(3.74f, 0.14f, AXE_UP).to(SLAM, 0.06f, AXE_DOWN)
        .to(HERO, 0.14f, LANDING).to(4.98f, 0.28f, PROUD).to(5.3f, 0.2f, BOW).to(5.55f, 0.2f, PROUD);
    private final Body.Track hurt = new Body.Track().to(0f, 0f, "h 0 0 0")
        .to(0.5f, 0.2f, "h -6 0 0; t -8 0 0; ra 74 22 10 92; la 74 22 10 92; rl 10 0 8 14; ll -14 0 8 10; y -0.6").to(1.1f, 0.25f, "h 8 0 0; t 14 0 0; ra 96 34 4 118; la 96 34 4 118; rl 18 0 2 34; ll 10 0 2 22; y -1.6");

    KungFuScene(Place p) {
        super(p, 7f);
        this.hero = killer.copy();
        this.hero.gear = Body.HEADBAND;
        this.top = Math.max(1.6f, Math.min(2.9f, ceiling - 2.6f));
        this.planted = Math.max(1.4f, Math.min(3f, freeAlong(0f, 1f, 5f) - 1f));
    }

    @Override
    float speed() {
        float a = Math.min(seg(t, UPPER - 0.1f, UPPER - 0.02f), 1f - seg(t, UPPER + 0.1f, UPPER + 0.2f));
        float b = Math.min(seg(t, SLAM - 0.12f, SLAM - 0.04f), 1f - seg(t, SLAM + 0.04f, SLAM + 0.12f));
        return 1f - 0.68f * Math.max(a, b);
    }

    /** How visible the giant spirit is that fights along behind the victim. */
    private float spirit(float t) {
        return ceiling < 7f ? 0f : Math.min(seg(t, HIYA, HIYA + 0.25f), 1f - seg(t, DOWN + 0.1f, DOWN + 0.5f));
    }

    private Spirit.Path flight;
    private static final Studio.Style PLAIN = new Studio.Style();

    /** The dragon winds up round the uppercut, turns over in the sky and dives into the ground with the victim. */
    private void dragon(Fx f) {
        if (!f.models || ceiling < 10f || t < WIND - 0.05f || t > 5f) return;
        if (flight == null) {
            float[][] p = new float[15][];
            float low = ground(0f, 2.8f), r = 2.15f, cz = 1.05f;
            p[0] = new float[]{1.2f, low - 5f, cz + 1.4f};
            for (int i = 0; i < 11; i++) {
                float a = 0.35f + i * 0.76f;
                p[i + 1] = new float[]{sin(a) * r, low - 0.6f + i * 0.78f + (i > 8 ? (i - 8) * 0.15f : 0f), cz + cos(a) * r};
            }
            p[12] = new float[]{1.1f, low + 8.6f, planted * 0.5f + 1.2f};
            p[13] = new float[]{0f, 3.2f, planted + 0.15f};
            p[14] = new float[]{0f, -6f, planted};
            flight = new Spirit.Path(p);
        }
        float size = 0.95f, down = flight.length - 6f + 0.6f;
        float head = t < SLAM ? lerp(3.4f, down - 8.2f, (float) Math.pow(seg(t, WIND, SLAM), 0.82f)) : t < DOWN ? lerp(down - 8.2f, down, in2(seg(t, SLAM, DOWN))) : down + (t - DOWN) * 21f;
        float hot = seg(t, SLAM - 0.1f, SLAM + 0.05f), k = 1f - seg(t, 4.7f, 5f);
        Studio.Style st = new Studio.Style().tint(Fx.mix(0x2496FF, 0xFF7A14, hot));
        st.time = t;
        st.alpha = k;
        f.spirit(piece("dragon.dragon"), st, Spirit.dragon(flight, head, size, t, 0.14f + 0.16f * sin(t * 13f)));
        org.joml.Vector3f h = flight.get(head + 0.9f);
        int c = Fx.mix(CHI, FIRE, hot);
        if (t < DOWN) {
            f.light(h.x, h.y, h.z, c, 0.9f, 7f);
            f.glow(h.x, h.y, h.z, 2.2f, Fx.a(0.4f, c));
        }
        for (int i = 1; i < 5; i++) {
            org.joml.Vector3f q = flight.get(head - i * 2.6f);
            f.glow(q.x, q.y, q.z, 2.2f, Fx.a(0.09f * k, c));
        }
    }

    private static final float[][] POSTS = {{-3.5f, 0.4f}, {3.5f, 0.4f}, {-4.4f, 4.2f}, {4.4f, 4.2f}};
    private Boolean gate;

    /** The place the fight happens: a temple gate, lanterns and a gong grow out of the ground. */
    private void temple(Fx f) {
        if (!f.models) return;
        float end = in2(seg(t, GONE - 0.1f, GONE + 0.55f));
        float quake = (float) Math.exp(-Math.max(0f, t - DOWN) * 2.2f) * (t > DOWN ? 1f : 0f);
        if (gate == null) gate = ceiling > 9.5f && freeAlong(0f, 1f, planted + 8.5f) > planted + 7.5f;
        if (gate) {
            float z = planted + 6.6f, up = out3(seg(t, 0.04f, 0.62f)) - end, g = Math.min(ground(-3.3f, z), Math.min(ground(3.3f, z), ground(0f, z)));
            if (up > 0.01f) {
                f.push();
                f.m.translate(0.03f * quake * sin(t * 47f), Math.max(-2f, g) + 0.1f - 9.4f * (1f - up), z).rotateY(PI).rotateZ(0.012f * quake * sin(t * 31f));
                f.model(piece("temple.gate"), PLAIN);
                f.pop();
            }
        }
        for (int i = 0; i < POSTS.length; i++) {
            float x = POSTS[i][0], z = POSTS[i][1], g = Math.max(-2f, ground(x, z)), up = out3(seg(t, 0.02f + i * 0.04f, 0.4f + i * 0.04f)) - end;
            if (up < 0.01f) continue;
            decal(f, false, x, z, 0.5f, 0f, Fx.SHADOW, Fx.a(0.5f * up, 0xFFFFFF));
            f.push();
            f.m.translate(x, g - 3.4f * (1f - up), z).rotateY(x > 0f ? PI : 0f);
            f.model(piece("temple.post"), PLAIN);
            float swing = 0.07f * sin(t * 2.6f + i) + 0.4f * quake * sin(t * 9f + i * 2f) + 0.22f * (float) Math.exp(-t * 2f) * sin(t * 11f);
            f.m.translate(0.62f, 2.78f, 0f).rotateZ(swing).rotateX(swing * 0.6f).rotateY(x > 0f ? 0f : PI);
            f.model(piece("temple.lantern"), LIT);
            f.glow(0f, -0.42f, 0f, 1.1f, Fx.a(0.3f, 0xFF5A2A));
            f.pop();
            if (i < 2) f.light(x * 0.82f, g + 2.2f * up, z, 0xFF6A30, 0.45f, 4.5f);
            else f.spot(x * 0.82f, g + 2.2f * up, z, 0xFF6A30, 0.7f, 5f);
        }
        float x = 2.7f, z = planted + 1.9f, g = Math.max(-2f, ground(x, z)), up = out3(seg(t, 0f, 0.34f)) - end;
        if (up > 0.01f) {
            float hit = 0f;
            for (float at : new float[]{0.05f, 4.75f}) if (t > at) hit += (float) Math.exp(-(t - at) * 1.7f) * sin((t - at) * 8.5f);
            decal(f, false, x, z, 1.1f, 0f, Fx.SHADOW, Fx.a(0.55f * up, 0xFFFFFF));
            f.push();
            f.m.translate(x, g - 3f * (1f - up), z).rotateY(PI - 0.32f);
            f.model(piece("temple.frame"), PLAIN);
            f.m.translate(0f, 2.42f, 0f).rotateX(0.42f * hit + 0.25f * quake * sin(t * 8f)).translate(0f, -0.97f, 0f);
            f.model(piece("temple.gong"), PLAIN);
            f.pop();
        }
    }

    private static final Studio.Style LIT = new Studio.Style().glow(2.4f);

    /** Giant grandmaster of light, fighting along with you. */
    private void master(Fx f, float k, float s, float jump, float z, float[] p, int c) {
        Studio.Style st = new Studio.Style().tint(Fx.mix(0xFF8418, 0x2E9CFF, seg(t, WIND, WIND + 0.2f)));
        st.alpha = k;
        st.time = t;
        f.push();
        f.m.translate(0f, Math.max(-1f, ground(0f, Math.min(z, planted))) + jump - 1.2f * (1f - smooth(k)), z).rotateY(PI).scale(s);
        f.spirit(piece("monk.monk"), st, Spirit.monk(p));
        f.pop();
    }

    private void spirit(Fx f) {
        float k = spirit(t);
        if (k <= 0.01f) return;
        float s = 4.1f * (0.85f + 0.15f * k), z = planted + 4.2f, jump = t > UPPER && t < SLAM ? 0.9f * smooth(seg(t, UPPER, AIR)) : t >= SLAM ? 0.9f * (1f - in2(seg(t, SLAM, DOWN))) : 0f;
        float[] p = t < UPPER ? moves.get(t) : t < SLAM ? Body.mix(Body.pose("t -16 30 0; h 10 0 0; ra 178 0 18 30; la 60 20 20 80; rl -14 0 14 10; ll 20 0 14 30"), Body.pose("t -22 40 0; h 14 0 0; ra 196 0 10 60; la 70 20 20 80; rl -14 0 14 10; ll 20 0 14 30"), seg(t, AIR, SLAM))
            : Body.mix(Body.pose("t -22 40 0; h 14 0 0; ra 196 0 10 60; la 70 20 20 80; rl -14 0 14 10; ll 20 0 14 30"), Body.pose("t 44 -24 0; h -22 0 0; ra 62 0 6 0; la -30 0 30 40; rl -24 0 12 12; ll 48 0 12 46; y -3"), in2(seg(t, SLAM, DOWN)));
        int c = t > WIND ? CHI : FIRE;
        if (f.models) master(f, k, s, jump, z, p, c);
        else {
        f.push();
        f.m.translate(0f, Math.max(-1f, ground(0f, Math.min(z, planted))) + jump, z).rotateY(PI).scale(s);
        f.aura = t > WIND ? 0x66C8FF : 0xFFB63A;
        f.auraK = 0.6f;
        f.ghost = (0.5f + 0.06f * sin(t * 19f)) * k;
        float b = f.bright;
        f.bright = 1f;
        hero.draw(f, p);
        f.bright = b;
        f.auraK = 0f;
        f.ghost = 1f;
        f.pop();
        }
        f.sprite(true, 0f, 4.4f + jump, z + 1f, 7.5f, 7.5f, t * 0.7f, Fx.RAYS, Fx.a((f.models ? 0.1f : 0.22f) * k, c), false);
        f.glow(0f, 4f + jump, z + 0.8f, 6.5f, Fx.a((f.models ? 0.07f : 0.16f) * k, c));
        f.light(0f, 3.4f, z - 2f, c, 0.55f * k, 13f);
    }

    private float hx, hy, hz, hyaw;

    private void hero(float t) {
        hx = 0f;
        hyaw = 0f;
        if (t < UPPER - 0.02f) {
            hz = lerp(-4.6f, -1.25f, out3(seg(t, 0f, STOP))) + 0.3f * seg(t, COMBO - 0.06f, COMBO) + 0.1f * smooth(seg(t, WIND, UPPER));
            hx = 0.18f * sin(t * 31f) * (t > COMBO && t < WIND ? 1f : 0f);
            hy = 0f;
            return;
        }
        float rise = out3(seg(t, UPPER, AIR)), fall = in2(seg(t, SLAM + 0.02f, HERO - 0.02f));
        hy = (top + 0.1f) * rise * (1f - fall) + 0.35f * sin(PI * seg(t, 3.6f, SLAM));
        hz = lerp(-0.85f, -0.95f, rise) + 0.5f * seg(t, 3.6f, SLAM) + (planted - 1.5f) * 0.25f * fall;
        hyaw = TAU * 3f * seg(t, AIR - 0.12f, 3.66f) * (t < 3.7f ? 1f : 0f);
        if (t > 4.62f) hyaw = PI * smooth(seg(t, 4.66f, 4.98f));
    }

    private static final float[][] TEMPO = {{0f, 2.2f}, {0.6f, 1.9f}, {1.15f, 1.5f}, {2.1f, 1.3f}, {2.4f, 1.7f}, {2.6f, 1.2f}, {3.2f, 1.2f}, {3.8f, 1.3f}, {4.3f, 1.2f}, {4.7f, 2.8f}, {5.5f, 2.8f}, {5.75f, 1.4f}, {6.3f, 1.7f}, {7f, 2.4f}};

    @Override
    float[][] tempo() {
        return TEMPO;
    }

    @Override
    void update(float dt) {
        hero(t);
        if (at(0.01f)) {
            sound("whoosh", 1f, 0.8f, 0f, 1f, -2f);
            sound("gong", 0.9f, 1f, 0f, 1f, 0f);
        }
        if (t < STOP) for (int i = count(110f, dt); i > 0; i--) {
            int c = Fx.mix(groundRgb, 0xE8E0D0, 0.6f);
            smoke(hx + rr(-0.3f, 0.3f), ground(hx, hz) + 0.12f, hz).vel(rr(-1f, 1f), rr(0.2f, 1.2f), rr(-1.5f, 0.5f)).drag(2f).size(0.2f, rr(0.7f, 1.2f)).life(rr(0.5f, 0.9f)).color(Fx.a(0.55f, c), Fx.a(0f, c));
        }
        if (at(0.03f)) {
            // the place rises out of the ground
            sound("rubble", 0.8f, 0.8f, 0f, 0f, 2f);
            for (float[] p : POSTS) dustRing(p[0], p[1], 8, 2.2f, 0.28f, Fx.mix(groundRgb, 0xE8E0D0, 0.5f));
            dustRing(2.7f, planted + 1.9f, 12, 2.6f, 0.3f, Fx.mix(groundRgb, 0xE8E0D0, 0.5f));
            if (ceiling > 9.5f) for (int s = -1; s <= 1; s += 2) for (float x : new float[]{3.3f, 5f}) dustRing(s * x, planted + 6.6f, 14, 3.4f, 0.5f, Fx.mix(groundRgb, 0xE8E0D0, 0.5f));
        }
        if (at(STOP)) {
            dustRing(0f, -1.2f, 18, 4f, 0.35f, Fx.mix(groundRgb, 0xE8E0D0, 0.6f));
            wave(0f, 0f, 0f, 0.6f, 5f, 0.6f, Fx.SHOCK, FIRE, true);
        }
        if (at(HIYA)) {
            Word w = word(Fx.HIYA, 0f, 3f, -0.6f, 0.72f, 0.75f);
            w.rise = 0.2f;
            sound("whoosh", 0.8f, 1.4f, 0f, 1f, -1f);
            sound("charge", 0.45f, 1.6f, 0f, 1f, -1f);
            part(Fx.RAYS, true).at(0f, 1.25f, -1.25f).size(1.2f, 3.6f).life(0.55f).spin(0f, 1.6f).color(Fx.a(0.8f, FIRE), Fx.a(0f, 0xFF5A1A));
        }
        // aura of the crane stance
        if (during(HIYA, 1.16f) || during(WIND, UPPER)) for (int i = count(90f, dt); i > 0; i--) {
            float a = rr(0f, TAU), r = rr(0.3f, 0.75f);
            part(Fx.FLAME, true).at(hx + cos(a) * r, rr(0f, 0.9f), hz + sin(a) * r).vel(0f, rr(1.6f, 3.6f), 0f).size(0.3f, 0.04f).life(rr(0.3f, 0.6f)).spin(rr(0f, 6f), rr(-3f, 3f)).color(Fx.a(0.5f, t > 2f ? CHI : 0xFFD070), Fx.a(0.2f, t > 2f ? 0x3A5AFF : 0xFF4A10));
        }
        // the spirit burns
        if (spirit(t) > 0.2f) for (int i = count(95f, dt); i > 0; i--) {
            float z = planted + 4.2f;
            part(Fx.FLAME, true).at(rr(-2.6f, 2.6f), rr(0f, 7f), z + rr(-0.8f, 0.8f)).vel(rr(-0.3f, 0.3f), rr(3f, 7f), 0f).size(rr(0.5f, 1f), 0.08f).spin(rr(0f, 6f), rr(-2f, 2f)).life(rr(0.35f, 0.7f)).color(Fx.a(0.34f, t > WIND ? CHI : 0xFFD070), Fx.a(0f, t > WIND ? 0x3A5AFF : 0xFF4A10));
        }
        if (at(HIYA)) {
            sound("yell", 1f, 1f, 0f, 1.6f, -1f);
            sound("boom", 0.8f, 1.1f, 0f, 2f, 3f);
            shake(0.4f);
            shock(0f, 3f, planted + 4f, 11f, 0.03f, 0.6f);
            lamp(0f, 3f, planted + 2f, FIRE, 1.6f, 16f, 0.5f);
            wave(0f, 0f, 0f, 1f, 9f, 0.6f, Fx.SHOCK, FIRE, true);
        }
        if (at(COMBO)) sound("combo", 0.6f, 1f, 0f, 1f, 0f);
        for (int i = 0; i < HITS.length; i++) if (at(HITS[i])) quickHit(i);
        if (at(WIND)) sound("charge", 0.8f, 1.15f, 0f, 1f, -1f);
        if (during(WIND, UPPER)) for (int i = count(120f, dt); i > 0; i--) {
            // power gathers in the fist
            float a = rr(0f, TAU), e = rr(-1f, 1f), r = rr(1f, 2f);
            part(Fx.SPARK, true).at(-0.4f + cos(a) * r, 0.75f + e * r * 0.7f, -1.2f + sin(a) * r).vel(-cos(a) * r * 4f, -e * r * 2.8f, -sin(a) * r * 4f).size(0.09f, 0.02f).life(0.24f).color(Fx.a(0.2f, CHI), 0xFFFFFFFF);
        }
        if (at(UPPER)) {
            sound("bighit", 1f, 1.1f, 0f, 1f, 0f);
            sound("boom", 1f, 1.2f, 0f, 1f, 0f);
            sound("whoosh", 1f, 0.7f, 0f, 1f, 0f);
            sound("yell", 0.8f, 1.25f, 0f, 1.6f, -1f);
            real("entity.lightning_bolt.impact", 0.8f, 1.2f, 0f, 1f, 0f);
            impact(0f, 1.6f, -0.3f, 3.2f, CHI);
            crater(0f, 0f, 1.9f, 3.2f);
            shake(0.75f);
            shock(0f, 1.6f, 0f, 9f, 0.05f, 0.5f);
            lamp(0f, 2f, 0f, CHI, 2.2f, 14f, 0.5f);
            wave(0f, 0f, 0f, 0.6f, 9f, 0.6f, Fx.SHOCK, CHI, true);
            word(Fx.POW, 1.5f, 2.6f, -0.8f, 0.85f, 0.7f);
            dustRing(0f, -0.4f, 40, 9f, 0.6f, Fx.mix(groundRgb, 0xE8E0D0, 0.6f));
            chunks(0f, 0f, 30, 8f);
            sparks(0f, 1.6f, -0.3f, 40, 11f, 0xFFFFFFFF, Fx.a(1f, CHI));
        }
        if (during(UPPER, AIR)) for (int i = count(110f, dt); i > 0; i--) {
            float a = t * 24f + i * 2f;
            part(Fx.SPARK, true).at(cos(a) * 0.5f, victimY(t) + rr(-0.2f, 0.8f), sin(a) * 0.5f).vel(cos(a) * 2f, rr(-3f, -1f), sin(a) * 2f).size(0.13f, 0.02f).life(0.5f).color(0xFFFFFFFF, Fx.a(0.8f, CHI));
        }
        for (int i = 0; i < KICKS.length; i++) if (at(KICKS[i])) {
            float y = top + 0.9f;
            sound("punch", 1f, 0.85f + i * 0.14f, 0f, y, 0f);
            sound("whoosh", 0.9f, 1.1f + i * 0.15f, 0f, y, 0f);
            shake(0.3f);
            impact(0f, y + rr(-0.2f, 0.3f), -0.1f, 2f, i == 1 ? 0xFF5A3A : FIRE);
            sparks(0f, y, 0f, 22, 9f, 0xFFFFF0C0, 0xFFFF6A1A);
            word(i == 0 ? Fx.BAM : i == 1 ? Fx.WHACK : Fx.BONK, i % 2 == 0 ? -1.7f : 1.7f, y + 0.5f + i * 0.25f, -0.9f, 0.62f, 0.5f);
        }
        if (at(SLAM)) {
            sound("bighit", 1f, 0.9f, 0f, top, 0f);
            impact(0f, top + 0.8f, 0.2f, 3.4f, 0xFF6A2A);
            sound("yell", 0.9f, 0.85f, 0f, top, 0f);
            shake(0.5f);
            sparks(0f, top + 0.8f, 0.2f, 45, 12f, 0xFFFFF0C0, 0xFFFF4A10);
        }
        if (during(SLAM, DOWN)) for (int i = count(260f, dt); i > 0; i--) {
            float k = rnd.nextFloat() * seg(t, SLAM, DOWN);
            part(Fx.FLAME, true).at(rr(-0.25f, 0.25f), lerp(top + 0.6f, 0.4f, k), lerp(0.1f, planted, k) + rr(-0.25f, 0.25f)).vel(rr(-0.6f, 0.6f), rr(0f, 2f), rr(-0.6f, 0.6f)).size(0.45f, 0.05f).spin(rr(0f, 6f), 4f).life(rr(0.2f, 0.5f)).color(0xE0FFF0B0, 0x80FF4A10);
        }
        if (at(DOWN)) {
            float g = ground(0f, planted);
            sound("bighit", 1f, 0.72f, 0f, 0f, planted);
            sound("boom", 1f, 0.8f, 0f, 0f, planted);
            sound("rubble", 1f, 0.9f, 0f, 0f, planted);
            real("entity.generic.explode", 0.8f, 0.6f, 0f, 0f, planted);
            impact(0f, g + 0.4f, planted, 3.6f, 0xFFD080);
            crater(0f, planted, 3.4f, 2.7f);
            shake(1f);
            shock(0f, g + 0.5f, planted, 15f, 0.06f, 0.7f);
            lamp(0f, g + 1.5f, planted, 0xFFC890, 2f, 15f, 0.5f);
            wave(0f, 0f, planted, 0.8f, 13f, 0.8f, Fx.SHOCK, 0xFFE0B0, true);
            wave(0f, 0f, planted, 0.5f, 5f, 0.9f, Fx.RING, 0xFFFFFF, true);
            dustRing(0f, planted, 70, 12f, 0.8f, Fx.mix(groundRgb, 0xE8E0D0, 0.5f));
            chunks(0f, planted, 70, 10f);
            for (int i = burst(34); i > 0; i--) smoke(rr(-0.7f, 0.7f), g + 0.2f, planted + rr(-0.5f, 0.5f)).vel(rr(-1.2f, 1.2f), rr(3f, 13f), rr(-1.2f, 1.2f)).drag(2.2f).size(0.5f, rr(1.3f, 2.4f)).life(rr(0.8f, 1.5f)).color(Fx.a(0.6f, Fx.mix(groundRgb, 0xE8E0D0, 0.4f)), Fx.a(0f, groundRgb));
        }
        if (at(HERO)) {
            sound("punch", 1f, 0.6f, 0f, 0f, hz);
            shake(0.35f);
            dustRing(0f, hz, 26, 5.5f, 0.42f, Fx.mix(groundRgb, 0xE8E0D0, 0.6f));
            wave(0f, 0f, hz, 0.3f, 4f, 0.5f, Fx.SHOCK, 0xFFFFFF, true);
            chunks(0f, hz, 10, 3.5f);
        }
        if (at(4.75f)) {
            Word w = word(Fx.KO, 0f, 3.4f, planted + 0.3f, 1.1f, 1.5f);
            w.rise = 0.15f;
            sound("gong", 0.8f, 1.35f, 0f, 1f, planted);
        }
        if (at(BOOM)) boom();
        if (at(GONE)) {
            sound("poof", 1f, 1f, hx, 1f, hz);
            for (int i = burst(34); i > 0; i--) {
                float a = rr(0f, TAU), v = rr(0.4f, 3f);
                smoke(hx, rr(0.2f, 1.7f), hz).vel(cos(a) * v, rr(-0.2f, 1.2f), sin(a) * v).drag(2.6f).size(0.45f, rr(1f, 1.6f)).life(rr(0.45f, 0.75f)).color(0xE0F2F2FA, 0x00B8B8D0);
            }
            for (int i = 0; i < 10; i++) part(Fx.STAR, false).at(hx, 1f, hz).vel(rr(-4f, 4f), rr(1f, 5f), rr(-4f, 4f)).fall(8f).size(0.16f, 0.04f).spin(rr(0f, 6f), rr(-8f, 8f)).life(0.7f);
        }
    }

    private void quickHit(int i) {
        boolean right = i % 2 == 0;
        float x = (right ? -0.12f : 0.12f) + rr(-0.15f, 0.15f), y = i == 2 ? 0.8f : rr(1.15f, 1.65f), z = -0.28f;
        sound("punch", 0.85f, 1.05f + i * 0.07f, 0f, 1f, 0f);
        if (i < 4) sound("whoosh", 0.7f, 1.3f + i * 0.1f, 0f, 1f, 0f);
        impact(x, y, z, 1.15f + i * 0.06f, i % 3 == 0 ? FIRE : i % 3 == 1 ? 0xFF6A3A : 0xFFE86A);
        sparks(x, y, z, 14, 9f, 0xFFFFF0C0, 0xFFFF7A1A);
        for (int k = burst(2); k > 0; k--) smoke(x, y, z + 0.4f).vel(rr(-1f, 1f), rr(-0.3f, 1f), rr(1f, 3.5f)).drag(3f).size(0.18f, 0.55f).life(0.45f).color(0x90FFFFFF, 0x00E0E0E0);
        if (i == 0 || i == 2 || i == 4 || i == 7) word(i == 0 ? Fx.POW : i == 2 ? Fx.BAM : i == 4 ? Fx.BONK : Fx.WHACK, (right ? -1f : 1f) * rr(1.1f, 1.6f) * (i == 2 ? -1f : 1f), rr(1.7f, 2.7f), -0.7f, 0.44f, 0.42f);
    }

    private void boom() {
        float g = ground(0f, planted);
        sound("boom", 1f, 0.9f, 0f, 1f, planted);
        sound("bighit", 1f, 0.6f, 0f, 1f, planted);
        sound("fire", 0.7f, 1.2f, 0f, 1f, planted);
        real("entity.generic.explode", 1f, 0.8f, 0f, 1f, planted);
        fireball(0f, g + 0.8f, planted, 1.9f);
        chunks(0f, planted, 44, 11f);
    }

    private float victimY(float t) {
        return top * out3(seg(t, UPPER, AIR)) + 0.12f * sin(t * 6f) * seg(t, AIR, AIR + 0.1f);
    }

    @Override
    void draw(Fx f) {
        hero(t);
        float crack = 1f - seg(t, 6.2f, 6.9f);
        if (t > DOWN) {
            decal(f, false, 0f, planted, 2.6f, 0.7f, Fx.CRACK, Fx.a(0.95f * crack, 0xFFFFFF));
            decal(f, false, 0f, planted, 1.1f, 0f, Fx.SHADOW, Fx.a(0.8f * crack, 0xFFFFFF));
        }
        if (during(WIND, UPPER)) f.light(-0.3f, 0.8f, -0.9f, CHI, 1.3f * seg(t, WIND, UPPER), 5f);
        if (during(HIYA, 1.2f)) f.light(0f, 1f, -1.6f, 0xFFA030, 0.8f, 5f);
        if (during(BOOM, BOOM + 0.5f)) f.light(0f, 1.2f, planted, 0xFFA040, 2f * (1f - seg(t, BOOM, BOOM + 0.5f)), 10f);
        temple(f);
        spirit(f);
        dragon(f);
        // pillar of power under the uppercut
        float pillar = seg(t, UPPER, UPPER + 0.05f) * (1f - seg(t, UPPER + 0.12f, UPPER + 0.5f));
        if (pillar > 0.01f) {
            float up = Math.min(ceiling, 13f), wide = 1.5f * (0.5f + 0.5f * pillar);
            f.cone(true, wide, 0f, wide * 0.7f, up, 28, Fx.a(0.6f * pillar, CHI), Fx.a(0f, CHI), t * 6f, 0.5f);
            f.cone(true, wide * 0.5f, 0f, wide * 0.35f, up, 22, Fx.a(0.7f * pillar, 0xFFFFFF), Fx.a(0f, 0xE0F6FF), -t * 8f, 0.2f);
            for (int i = 0; i < 4; i++) bolt(f, sin(i * 1.7f) * 0.8f, 0f, cos(i * 1.7f) * 0.8f, sin(i * 2.3f + 1f) * 2.6f, up * 0.6f, cos(i * 2.3f + 1f) * 2.6f, 0.04f, 1.3f, CHI, pillar, i);
        }
        drawVictim(f);
        if (t < GONE + 0.06f) drawHero(f);
        // a speeding background while the fists fly
        if (during(COMBO, WIND)) f.sprite(true, 0f, 1.3f, 0.6f, 3.4f, 3.4f, (int) (t * 24f) * 1.3f, Fx.SPEED, 0x50FFFFFF, false);
    }

    private void drawVictim(Fx f) {
        if (t >= BOOM + 0.05f) return;
        if (t < UPPER) {
            float hit = 0f, sideways = 0f;
            for (int i = 0; i < HITS.length; i++) {
                float k = t - HITS[i];
                if (k >= 0f && k < 0.2f) {
                    hit = Math.max(hit, 1f - k / 0.2f);
                    sideways = (i % 2 == 0 ? 1f : -1f) * hit;
                }
            }
            victim.dizzy = t > 1.6f;
            float[] p = Body.mix(hurt.get(t), Body.pose("h -34 0 0; t -16 0 0; ra 40 0 40 30; la 40 0 40 30; rl 14 0 8 20; ll -8 0 8 12; y -1"), seg(t, COMBO, COMBO + 0.1f)).clone();
            p[0] -= 22f * hit;
            p[1] += 45f * sideways;
            p[4] += 24f * sideways;
            p[3] -= 10f * hit;
            p[6] += 30f * sin(t * 40f) * hit;
            p[10] += 30f * cos(t * 37f) * hit;
            f.flash = 0.55f * Math.max(0f, hit - 0.55f) / 0.45f;
            stand(f, victim, 0.06f * sideways + 0.012f * sin(t * 60f) * seg(t, 0.6f, 1f), 0f, 0.16f * hit + 0.1f * seg(t, COMBO, WIND), PI, p);
            f.flash = 0f;
            if (t > WIND) dizzyStars(f, 0f, 2.15f, 0.1f, 0.42f);
            return;
        }
        if (t < DOWN) {
            float k = in2(seg(t, SLAM, DOWN)), y = lerp(victimY(Math.min(t, SLAM)), 0.2f, k), z = lerp(0.1f, planted, k);
            float turn = TAU * 1.5f * out3(seg(t, UPPER, AIR + 0.2f)), twist = t > AIR ? TAU * 2.2f * seg(t, AIR, 3.75f) : 0f;
            float flip = t > SLAM ? PI * smooth(seg(t, SLAM, DOWN)) : 0f, kick = 0f;
            for (float h : KICKS) if (t >= h && t < h + 0.14f) kick = 1f - (t - h) / 0.14f;
            f.push();
            f.m.translate(0.14f * kick, y + 0.95f, z + 0.18f * kick).rotateY(PI + twist).rotateX(-turn * 2f + flip).translate(0f, -0.95f, 0f);
            f.flash = Math.max(0.7f * kick, 0.9f * (1f - seg(t, UPPER, UPPER + 0.07f)));
            victim.draw(f, Body.flail(t * 1.3f, 1f));
            f.flash = 0f;
            f.pop();
            return;
        }
        // head first in the ground, legs still kicking
        float g = ground(0f, planted), shake = 1f - seg(t, DOWN, DOWN + 0.5f), kick = 1f - 0.65f * seg(t, 4.9f, 5.5f);
        float a = t * 12f;
        float[] p = Body.pose("ra 0 0 20 0").clone();
        p[14] = 34f * sin(a) * kick;
        p[17] = (34f + 30f * cos(a)) * kick;
        p[18] = -34f * sin(a) * kick;
        p[21] = (34f - 30f * cos(a)) * kick;
        p[16] = p[20] = 12f;
        f.push();
        f.m.translate(0f, g + 1.12f + 0.07f * shake * sin(t * 50f), planted).rotateZ(0.12f * sin(t * 6f) * kick + 0.1f).rotateX(PI - 0.12f).rotateY(0.4f);
        victim.draw(f, p);
        f.pop();
        dizzyStars(f, 0f, g + 1.5f, planted, 0.62f);
    }

    private void drawHero(Fx f) {
        hero.time = t;
        float[] p = moves.get(t);
        // the punches blur into many arms
        if (during(1.55f, WIND)) {
            for (int i = 0; i < 4; i++) {
                f.ghost = 0.34f;
                float[] q = Body.pose((i + (int) (t * 22f)) % 2 == 0 ? JAB_R : JAB_L).clone();
                q[6] += rr(-26f, 22f);
                q[7] += rr(-14f, 14f);
                q[10] += rr(-26f, 22f);
                q[11] += rr(-14f, 14f);
                stand(f, hero, hx + rr(-0.12f, 0.12f), 0f, hz + rr(-0.05f, 0.1f), 0f, q);
            }
            f.ghost = 1f;
        }
        // echoes of fast moves
        if (t < STOP + 0.1f || during(UPPER, AIR) || during(AIR, HERO)) {
            float now = t;
            for (int i = 3; i > 0; i--) {
                float b = now - i * 0.035f;
                if (b < 0f) continue;
                hero(b);
                f.ghost = 0.1f + 0.08f * (3 - i);
                place(f, b);
                hero.draw(f, moves.get(b));
                f.pop();
            }
            f.ghost = 1f;
            hero(now);
        }
        place(f, t);
        hero.draw(f, p);
        f.pop();
        if (during(WIND, UPPER + 0.1f)) {
            float k = seg(t, WIND, UPPER), y = t < UPPER ? 0.72f : 1.9f;
            f.glow(hx - 0.42f, y, hz + (t < UPPER ? -0.25f : 0.2f), 0.4f + 0.9f * k, Fx.a(0.9f, CHI));
            f.sprite(true, hx - 0.42f, y, hz, 0.7f * k, 0.7f * k, t * 7f, Fx.FLARE, 0xFFFFFFFF, false);
        }
        // wide arcs of the spinning kicks and the axe kick
        for (int i = 0; i < KICKS.length; i++) {
            float k = seg(t, KICKS[i] - 0.09f, KICKS[i] + 0.16f);
            if (k <= 0f || k >= 1f) continue;
            f.push();
            f.m.translate(0f, top + 0.95f, hz).rotateZ(i == 1 ? 0.35f : -0.25f);
            f.flat(true, 0f, 0f, 0f, 2.1f, -k * 5f + i, Fx.SLASH, Fx.a((1f - k), i == 1 ? 0xFF6A4A : 0xFFE08A), true);
            f.flat(true, 0f, 0.05f, 0f, 1.8f, -k * 5f + i - 0.3f, Fx.SLASH, Fx.a((1f - k) * 0.8f, 0xFFFFFF), true);
            f.pop();
        }
        float s = seg(t, SLAM - 0.08f, SLAM + 0.16f);
        if (s > 0f && s < 1f) {
            f.push();
            f.m.translate(0.05f, hy + 1f, hz + 0.2f).rotateZ(PI / 2f);
            f.flat(true, 0f, 0f, 0f, 2.4f, 1.6f - s * 3.4f, Fx.SLASH, Fx.a(1f - s, 0xFF9A3A), true);
            f.flat(true, 0f, 0.04f, 0f, 2.1f, 1.4f - s * 3.4f, Fx.SLASH, Fx.a(1f - s, 0xFFFFFF), true);
            f.pop();
        }
    }

    private void place(Fx f, float t) {
        float g = t < UPPER || t > HERO - 0.1f ? Math.max(-1f, ground(hx, hz)) : 0f;
        f.push();
        f.m.translate(hx, hy + g, hz).rotateY(hyaw);
    }
}
