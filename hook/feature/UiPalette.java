package hook.feature;

import java.awt.Color;

/** The color themes of the client. Configs store the index, so new ones go to the end. */
public enum UiPalette {
    Zinc("Zinc", 0xA1A1AA, 0x71717A, 0x09090B, 0x18181B, -1, false),
    Light("Light", 0x111111, 0x444444, 0xF5F5F5, 0xEBEBEB, 0xE8E8E8, true),
    Royal("Royal", 0x9B6BFF, 0xF2C14E, 0x0E0918, 0x1A1229, 0xF2C14E, false),
    Ocean("Ocean", 0x4DB8FF, 0x2672B0, 0x05080C, 0x0C131C, -1, false),
    Rose("Rose", 0xFF6B9A, 0xC63869, 0x0B0609, 0x150D11, -1, false),
    Aqua("Aqua", 0x29E8D0, 0x17927E, 0x030908, 0x0A1612, -1, false),
    BlackAndGold("Black & Gold", 0xF5C542, 0xB8860B, 0x0A0907, 0x15130F, 0xFFB800, false),
    Blood("Blood", 0xFF2244, 0xAB0D23, 0x0A0305, 0x150408, -1, false),
    Chroma("Chroma", 0xFF5C8A, 0xC2346A, 0x07070A, 0x111118, -1, false),
    SakuraBloom("Sakura Bloom", 0xE8457C, 0xF28AB0, 0xFFF7FA, 0xFDEFF4, 0xFF5C99, true),
    TokyoNight("Tokyo Night", 0x7AA2F7, 0x3D59A1, 0x0B0E17, 0x161B26, -1, false),
    Clear("Clear", 0xDCE6FF, 0xC4D6FF, 0x1A1D26, 0x15171D, 0xC4D6FF, false);

    private static final int SIZE = 26, GLASS = 6, TOP = 9, BOTTOM = 12, LOGO = 15, LIGHT = 18, CLEAR = 21, OWN = 22;
    private static final UiPalette[] SHOWN = {Clear, Zinc, Light, TokyoNight, Ocean, Aqua, Royal, Rose, SakuraBloom, Blood, BlackAndGold, Chroma};
    private static UiPalette target;
    private static float[] from, cached;
    private static long changedAt, cachedAt = Long.MIN_VALUE;
    /** The menu is being drawn: only there the light themes are really light, everything over the game stays dark. */
    private static boolean menu;

    private final String label;
    private final int own, second, back, panel, glow;
    private final boolean bright;

    UiPalette(String label, int accent, int second, int back, int panel, int glow, boolean bright) {
        this.label = label;
        this.own = accent;
        this.second = second;
        this.back = back;
        this.panel = panel;
        this.glow = glow;
        this.bright = bright;
    }

    /** The colors as drawn on dark. Light themes are turned around at the very end, see {@link #paint}. */
    private float[] vector() {
        float[] v = new float[SIZE];
        int glass = this.bright ? turn(this.panel) : this.panel, back = this.bright ? turn(this.back) : this.back;
        put(v, 0, this.bright ? this.glow : this.own);
        put(v, 3, this.glow >= 0 ? this.glow : mix(this.own, this.second, 0.35f));
        put(v, GLASS, glass);
        put(v, TOP, mix(back, this.own, this == Clear ? 0f : 0.06f));
        put(v, BOTTOM, this == Clear ? 0x05060A : back);
        put(v, LOGO, this.bright ? this.glow : this == Clear ? 0xB9CCFF : this.own);
        v[LIGHT] = this == Light ? 0.5f : 1f;
        v[CLEAR] = this == Clear ? 1f : 0f;
        put(v, OWN, this.own);
        return v;
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int c = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | c;
    }

    private static void put(float[] v, int at, int c) {
        v[at] = c >> 16 & 255;
        v[at + 1] = c >> 8 & 255;
        v[at + 2] = c & 255;
    }

    /** Same tint, light turned into dark and back. */
    private static int turn(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, d = 255 - Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
        return c & 0xFF000000 | r + d << 16 | g + d << 8 | b + d;
    }

    /** Called around the drawing of the menu. */
    static void menu(boolean on) {
        menu = on && selected().bright;
    }

    /** The last step before a color is drawn: in a light menu greys change sides, real colors stay what they are. */
    static int paint(int c) {
        if (!menu) return c;
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        int strong = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
        if (strong >= 70) return c;
        int t = turn(c);
        if (strong > 24) t = c & 0xFF000000 | mix(t & 0xFFFFFF, c & 0xFFFFFF, (strong - 24) / 46f);
        // thin white veils and lines need more strength on white than on black
        int a = c >>> 24;
        return a < 60 && strong <= 24 ? Math.min(255, a * 5 / 4) << 24 | t & 0xFFFFFF : t;
    }

    /** Draw the next things in exactly the given colors (pictures of colors); hand the result back to {@link #restore}. */
    static boolean exact() {
        boolean was = menu;
        menu = false;
        return was;
    }

    static void restore(boolean was) {
        menu = was;
    }

    /** In the order of the settings page. */
    public static UiPalette[] shown() {
        return SHOWN;
    }

    public static UiPalette selected() {
        try {
            return hook.module.modules.client.Hook.theme.getValue() instanceof UiPalette p ? p : Zinc;
        } catch (Throwable t) {
            return Zinc;
        }
    }

    private static float[] now() {
        long time = System.nanoTime();
        if (cached != null && time - cachedAt < 3_000_000L) return cached;
        UiPalette p = selected();
        if (target == null) {
            target = p;
            from = p.vector();
            changedAt = time - 700_000_000L;
        } else if (p != target) {
            from = cached != null ? cached : target.vector();
            target = p;
            changedAt = time;
        } else if (cached != null && p != Chroma && time - changedAt > 720_000_000L && cachedAt - changedAt > 710_000_000L) {
            cachedAt = time;
            return cached;
        }
        float k = Math.min(1f, (time - changedAt) / 7.0e8f);
        k = k * k * (3f - 2f * k);
        float[] to = p.vector(), out = new float[SIZE];
        if (p == Chroma) {
            int a = rainbow(time, 0f, 0.95f, 0.68f), b = rainbow(time, 0.07f, 0.8f, 0.46f);
            put(to, 0, a);
            put(to, 3, b);
            put(to, LOGO, a);
            put(to, OWN, a);
        }
        for (int i = 0; i < SIZE; i++) out[i] = from[i] + (to[i] - from[i]) * k;
        cached = out;
        cachedAt = time;
        return out;
    }

    /** Once around all colors in twelve seconds. */
    private static int rainbow(long time, float shift, float s, float l) {
        float h = (time / 1_000_000L % 12_000L) / 12_000f + shift, v = l + s * Math.min(l, 1f - l);
        return Color.HSBtoRGB(h, 2f * (1f - l / v), v) & 0xFFFFFF;
    }

    private static int rgb(float[] v, int at, float alpha) {
        int a = Math.round(Math.max(0f, Math.min(1f, alpha)) * 255f);
        return a << 24 | Math.round(v[at]) << 16 | Math.round(v[at + 1]) << 8 | Math.round(v[at + 2]);
    }

    public static int accent(float alpha) {
        float[] v = now();
        return menu ? paintBack(rgb(v, OWN, alpha)) : rgb(v, 0, alpha);
    }

    /** So that {@link #paint} gives exactly this color. */
    private static int paintBack(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) >= 70 ? c : turn(c);
    }

    public static int light(float alpha) {
        return rgb(now(), 3, alpha);
    }

    public static int glass(float alpha) {
        float[] v = now();
        // Clear lets the game shine through, light panels need to be fuller to be read
        float a = alpha * (1f - 0.45f * v[CLEAR]);
        return rgb(v, GLASS, Math.min(1f, a * (menu ? 1.5f : 1f + 0.28f * (1f - v[CLEAR]))));
    }

    /** 1 while the Clear theme is selected (blends during theme switches): lighter backdrop, see-through panels. */
    public static float clear() {
        return now()[CLEAR];
    }

    /** The darkest color of the theme. */
    public static int matteColor(float alpha) {
        return rgb(now(), BOTTOM, alpha);
    }

    public static int bgTop(float alpha) {
        return rgb(now(), TOP, alpha);
    }

    public static int bgBottom(float alpha) {
        return rgb(now(), BOTTOM, alpha);
    }

    public static int logoTop(float alpha) {
        return Math.round(Math.max(0f, Math.min(1f, alpha)) * 255f) << 24 | 0xFFFFFF;
    }

    public static int logoBottom(float alpha) {
        return menu ? accent(alpha) : rgb(now(), LOGO, alpha);
    }

    public static float lightAmount() {
        return now()[LIGHT];
    }

    public static Color accentColor(int alpha) {
        int c = accent(1f);
        return new Color(c >> 16 & 255, c >> 8 & 255, c & 255, Math.max(0, Math.min(255, alpha)));
    }

    /** Name shown on the theme tile. */
    public String label() {
        return this.label;
    }

    boolean bright() {
        return this.bright;
    }

    public int previewAccent() {
        return 0xFF000000 | (this == Chroma ? rainbow(System.nanoTime(), 0f, 0.95f, 0.68f) : this.own);
    }

    public int previewLight() {
        return 0xFF000000 | (this.glow >= 0 ? this.glow : this.second);
    }

    int previewBack() {
        return 0xFF000000 | this.back;
    }

    int previewPanel() {
        return 0xFF000000 | this.panel;
    }
}
