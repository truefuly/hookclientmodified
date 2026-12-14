package hook.sky;

/** Everything that makes up one sky. Colours are 0xRRGGBB, angles degrees, amounts 0..1 (a little more is fine). */
public final class SkyLook {
    public static final int NONE = 0, SUN = 1, MOON = 2, PLANET = 3;

    public int top = 0x1F6FD0, middle = 0x5AA9EE, horizon = 0xCFE9FB, glow = 0xFFF1CF, body = 0xFFF6DC, cloud = 0xFFFFFF, galaxyA = 0x7A4DFF, galaxyB = 0xFF5FA8, auroraA = 0x2BFFA0, auroraB = 0x8A5CFF;
    public int kind = SUN;
    /** How high the middle colour sits, 0.1 low .. 0.9 high. */
    public float middleAt = 0.4f;
    public float glowAmount = 0.8f, size = 4f, around = 130f, height = 45f;
    public float stars, starSize = 1f, galaxy, aurora, clouds, meteors, turn;
    /** How bright the world below is. */
    public float light = 1f;

    static SkyLook of(int top, int middle, int horizon) {
        SkyLook l = new SkyLook();
        l.top = top;
        l.middle = middle;
        l.horizon = horizon;
        return l;
    }

    SkyLook body(int kind, int color, float size, float around, float height) {
        this.kind = kind;
        this.body = color;
        this.size = size;
        this.around = around;
        this.height = height;
        return this;
    }

    SkyLook glow(int color, float amount) {
        this.glow = color;
        this.glowAmount = amount;
        return this;
    }

    SkyLook stars(float amount, float size) {
        this.stars = amount;
        this.starSize = size;
        return this;
    }

    SkyLook galaxy(float amount, int a, int b) {
        this.galaxy = amount;
        this.galaxyA = a;
        this.galaxyB = b;
        return this;
    }

    SkyLook aurora(float amount, int a, int b) {
        this.aurora = amount;
        this.auroraA = a;
        this.auroraB = b;
        return this;
    }

    SkyLook clouds(float amount, int color) {
        this.clouds = amount;
        this.cloud = color;
        return this;
    }

    SkyLook extra(float middleAt, float meteors, float turn, float light) {
        this.middleAt = middleAt;
        this.meteors = meteors;
        this.turn = turn;
        this.light = light;
        return this;
    }

    /** The skies you can pick, in the order of the menu. */
    public enum Preset {
        CLEAR_DAY("Clear Day", of(0x1C66C8, 0x4FA0EA, 0xCDE8FB).body(SUN, 0xFFF4D6, 3.6f, 125f, 42f).glow(0xFFEFC8, 0.75f).clouds(0.46f, 0xFFFFFF).extra(0.42f, 0f, 0f, 1f)),
        GOLDEN_HOUR("Golden Hour", of(0x2E3A86, 0xD9688F, 0xFFB266).body(SUN, 0xFFE3A6, 5.5f, 90f, 6.5f).glow(0xFF8B3D, 1.25f).stars(0.18f, 1f).clouds(0.5f, 0xFFB596).extra(0.34f, 0f, 0f, 0.86f)),
        COTTON_CANDY("Cotton Candy", of(0x6F9CF0, 0xC6A2F2, 0xFFC4E0).body(SUN, 0xFFF3FA, 4.5f, 60f, 24f).glow(0xFFE0F0, 0.6f).stars(0.2f, 1.1f).clouds(0.68f, 0xFFE4F4).extra(0.4f, 0f, 0f, 1f)),
        NORTHERN_LIGHTS("Northern Lights", of(0x040A1C, 0x0A2036, 0x1B4453).body(MOON, 0xE6F0FF, 3.2f, 150f, 34f).glow(0x8FE3E8, 0.4f).stars(0.9f, 1f).galaxy(0.22f, 0x4E7BD8, 0x2FB8A8).aurora(1f, 0x2BFFA0, 0x8A5CFF).extra(0.36f, 0.35f, 0.35f, 0.48f)),
        DEEP_SPACE("Deep Space", of(0x030309, 0x090820, 0x1B1339).body(PLANET, 0xE2B487, 8f, 100f, 30f).glow(0xB58CFF, 0.35f).stars(1.2f, 1.1f).galaxy(1f, 0x7A4DFF, 0xFF5FA8).extra(0.4f, 1f, 0.6f, 0.45f)),
        BLOOD_MOON("Blood Moon", of(0x0A0206, 0x2B0910, 0x84201D).body(MOON, 0xFF8E62, 11f, 110f, 24f).glow(0xFF3A2C, 0.7f).stars(0.5f, 1f).clouds(0.4f, 0x7A2422).extra(0.36f, 0f, 0.2f, 0.45f));

        public final String title;
        public final SkyLook look;

        Preset(String title, SkyLook look) {
            this.title = title;
            this.look = look;
        }
    }

    // ------------------------------------------------------------------ numbers for the painter

    /** Colours and amounts in the order the shader wants them. */
    static final int NUMBERS = 48;

    void write(float[] v) {
        rgb(v, 0, top, stars);
        rgb(v, 4, middle, starSize);
        rgb(v, 8, horizon, middleAt);
        rgb(v, 12, glow, glowAmount);
        double a = Math.toRadians(around), h = Math.toRadians(height);
        v[16] = (float) (Math.sin(a) * Math.cos(h));
        v[17] = (float) Math.sin(h);
        v[18] = (float) (-Math.cos(a) * Math.cos(h));
        v[19] = (float) Math.toRadians(size);
        rgb(v, 20, body, kind);
        rgb(v, 24, cloud, clouds);
        rgb(v, 28, galaxyA, galaxy);
        rgb(v, 32, galaxyB, turn);
        rgb(v, 36, auroraA, aurora);
        rgb(v, 40, auroraB, meteors);
        v[44] = light;
    }

    private static void rgb(float[] v, int at, int c, float fourth) {
        v[at] = (c >> 16 & 255) / 255f;
        v[at + 1] = (c >> 8 & 255) / 255f;
        v[at + 2] = (c & 255) / 255f;
        v[at + 3] = fourth;
    }
}
