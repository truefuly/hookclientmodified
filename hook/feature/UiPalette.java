/*
 * Decompiled with CFR 0.152.
 */
package hook.feature;

import hook.module.modules.client.Hook;
import java.awt.Color;

public enum UiPalette {
    Black(15527409, 0xFFFFFF, 1.0f, 1316121, 1579293, 131587, 0xFFFFFF, 9343126),
    White(0xFFFFFF, 0xFFFFFF, 1.9f, 0x33353C, 3816516, 657932, 0xFFFFFF, 14277860),
    Purple(12166143, 10585343, 1.45f, 1578026, 2825546, 328459, 0xFFFFFF, 10255359),
    Ocean(8571135, 5941503, 1.4f, 1120806, 1388623, 132620, 0xFFFFFF, 6140671),
    Rose(16753606, 16742572, 1.35f, 2233372, 4528175, 656134, 0xFFFFFF, 16745137),
    Mint(9302732, 5234092, 1.3f, 0x111F1B, 1391923, 133640, 0xFFFFFF, 5956276),
    Amber(16763786, 16754002, 1.3f, 0x211A11, 4599834, 656898, 0xFFFFFF, 16756318),
    Crimson(0xFF8A8A, 0xFF5A5A, 1.3f, 2233108, 4659483, 656131, 0xFFFFFF, 0xFF6464),
    Halloween(15964750, 9725680, 1.25f, 1708568, 2757680, 656389, 16761470, 10706687),
    Hook(5231013, 5231013, 0.6f, 1316379, 1777188, 723983, 0xFFFFFF, 10134450),
    // dark mode: plain matte black background (no gradient, lights or particles), soft grey accent
    MatteBlack(0xD9D9DC, 0xFFFFFF, 0.0f, 0x141415, 0x0B0B0C, 0x0B0B0C, 0xFFFFFF, 0x8C8C90),
    // see-through glass: panels and backdrop let the game shine through
    Clear(0xDCE6FF, 0xC4D6FF, 1.0f, 0x15171D, 0x1A1D26, 0x05060A, 0xFFFFFF, 0xB9CCFF),
    // light mode: plain soft white background, solid graphite panels so the text stays readable
    MatteWhite(0xF4F4F6, 0xFFFFFF, 0.0f, 0x26272D, 0xE7E8EC, 0xE7E8EC, 0xFFFFFF, 0x9A9BA3),
    // your own colors (Accent, Background, Panels, Glow in the client settings)
    Custom(0x7C9CFF, 0x7C9CFF, 1.3f, 0x151826, 0x161A2A, 0x07080D, 0xFFFFFF, 0x7C9CFF),
    // limited edition (December to 6 January): a starry winter night, candy red and warm window light
    Christmas(0xFF5A63, 0xFFD27A, 0.8f, 0x0D1830, 0x0E2347, 0x050A1A, 0xFFFFFF, 0xFF5A63);

    /** Order of the theme tiles (the enum order is fixed: configs store the index). */
    private static final UiPalette[] SHOWN_ALL = {Christmas, Clear, Black, White, Purple, Ocean, Rose, Mint, Amber, Crimson, MatteBlack, MatteWhite, Custom};

    private static final int SIZE = 27;
    private static final long BLEND_NS = 700000000L;
    private static UiPalette target;
    private static float[] from;
    private static long changedAt;
    private static float[] cached;
    private static long cachedAt;
    final int accent;
    final int light;
    final float lightAmount;
    final int glass;
    final int bgTop;
    final int bgBottom;
    final int logoTop;
    final int logoBottom;

    private UiPalette(int nullxx, int nullxxx, float nullxxxx, int nullxxxxx, int nullxxxxxx, int nullxxxxxxx, int nullxxxxxxxx, int nullxxxxxxxxx) {
        this.accent = nullxx;
        this.light = nullxxx;
        this.lightAmount = nullxxxx;
        this.glass = nullxxxxx;
        this.bgTop = nullxxxxxx;
        this.bgBottom = nullxxxxxxx;
        this.logoTop = nullxxxxxxxx;
        this.logoBottom = nullxxxxxxxxx;
    }

    private float[] vector() {
        float[] var1 = new float[27];
        int accent = this.accent, light = this.light, glass = this.glass, top = this.bgTop, bottom = this.bgBottom, logo = this.logoBottom;
        if (this == Custom) {
            accent = custom(hook.module.modules.client.Hook.customAccent, accent);
            light = custom(hook.module.modules.client.Hook.customGlow, light);
            glass = custom(hook.module.modules.client.Hook.customPanels, glass);
            int bg = custom(hook.module.modules.client.Hook.customBackground, top);
            top = mixRgb(bg, accent, 0.08f);
            bottom = mixRgb(bg, 0x000000, 0.55f);
            logo = accent;
        }
        UiPalette.put(var1, 0, accent);
        UiPalette.put(var1, 3, light);
        UiPalette.put(var1, 6, glass);
        UiPalette.put(var1, 9, top);
        UiPalette.put(var1, 12, bottom);
        UiPalette.put(var1, 15, this.logoTop);
        UiPalette.put(var1, 18, logo);
        var1[21] = this.lightAmount;
        var1[22] = this == Halloween ? 1.0f : 0.0f;
        var1[23] = this == MatteBlack || this == MatteWhite ? 1.0f : 0.0f;
        var1[24] = this == Clear ? 1.0f : 0.0f;
        var1[25] = this == MatteWhite ? 1.0f : 0.0f;
        var1[26] = this == Christmas ? 1.0f : 0.0f;
        return var1;
    }

    private static int custom(hook.module.setting.RgbSetting setting, int fallback) {
        try {
            return setting.getArgb() & 0xFFFFFF;
        } catch (Throwable t) {
            return fallback;
        }
    }

    private static int mixRgb(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return r << 16 | g << 8 | bl;
    }

    private static void put(float[] var0, int var1, int var2) {
        var0[var1] = var2 >> 16 & 0xFF;
        var0[var1 + 1] = var2 >> 8 & 0xFF;
        var0[var1 + 2] = var2 & 0xFF;
    }

    /** Themes offered in the settings (Halloween is retired; it stays in the enum because configs store the index). */
    public static UiPalette[] shown() {
        // the limited Christmas theme is only offered in its season
        if (ChristmasDecor.season()) return SHOWN_ALL.clone();
        return java.util.Arrays.stream(SHOWN_ALL).filter(p -> p != Christmas).toArray(UiPalette[]::new);
    }

    /** Limited editions get a badge on their tile. */
    public boolean limited() {
        return this == Christmas;
    }

    public static UiPalette selected() {
        try {
            UiPalette var1;
            Enum<UiPalette> enum_ = hook.module.modules.client.Hook.theme.getValue();
            // the Halloween theme is retired: anyone still on it gets the default look
            // Halloween and the old Hook theme are retired: anyone still on them gets Black
            if (enum_ == Christmas && !ChristmasDecor.season()) return Black; // the limited edition ended
            return enum_ instanceof UiPalette && enum_ != Halloween && enum_ != Hook ? (var1 = (UiPalette)enum_) : Black;
        }
        catch (Throwable var2) {
            return Black;
        }
    }

    private static float[] now() {
        long var0 = System.nanoTime();
        if (var0 == cachedAt && cached != null) {
            return cached;
        }
        UiPalette var2 = UiPalette.selected();
        if (target == null) {
            target = var2;
            from = var2.vector();
            changedAt = var0 - 700000000L;
        } else if (var2 != target) {
            from = cached != null ? (float[])cached.clone() : target.vector();
            target = var2;
            changedAt = var0;
        }
        float var3 = Math.min(1.0f, (float)(var0 - changedAt) / 7.0E8f);
        float var4 = var3 * var3 * (3.0f - 2.0f * var3);
        float[] var5 = target.vector();
        float[] var6 = new float[27];
        for (int var7 = 0; var7 < 27; ++var7) {
            var6[var7] = from[var7] + (var5[var7] - from[var7]) * var4;
        }
        cached = var6;
        cachedAt = var0;
        return var6;
    }

    private static int rgb(float[] var0, int var1, float var2) {
        int var3 = Math.round(Math.max(0.0f, Math.min(1.0f, var2)) * 255.0f);
        return var3 << 24 | Math.round(var0[var1]) << 16 | Math.round(var0[var1 + 1]) << 8 | Math.round(var0[var1 + 2]);
    }

    public static int accent(float var0) {
        return UiPalette.rgb(UiPalette.now(), 0, var0);
    }

    public static int light(float var0) {
        return UiPalette.rgb(UiPalette.now(), 3, var0);
    }

    public static int glass(float var0) {
        float[] v = UiPalette.now();
        // Clear: more see-through; Matte White: solid panels on the white background
        float a = var0 * (1.0f - 0.45f * v[24]);
        a = a + (Math.min(1.0f, var0 * 1.6f) - a) * v[25];
        // Christmas: the bright snow behind the panels must not shine through the text
        a = a + (Math.min(1.0f, var0 * 1.42f) - a) * v[26];
        return UiPalette.rgb(v, 6, a);
    }

    /** 1 while the Clear theme is selected (blends during theme switches): lighter backdrop, see-through panels. */
    public static float clear() {
        return UiPalette.now()[24];
    }

    /** 1 while Matte White is selected. */
    public static float lightMode() {
        return UiPalette.now()[25];
    }

    /** The matte background color (Matte Black / Matte White). */
    public static int matteColor(float alpha) {
        return UiPalette.rgb(UiPalette.now(), 12, alpha);
    }

    public static int bgTop(float var0) {
        return UiPalette.rgb(UiPalette.now(), 9, var0);
    }

    public static int bgBottom(float var0) {
        return UiPalette.rgb(UiPalette.now(), 12, var0);
    }

    public static int logoTop(float var0) {
        return UiPalette.rgb(UiPalette.now(), 15, var0);
    }

    public static int logoBottom(float var0) {
        return UiPalette.rgb(UiPalette.now(), 18, var0);
    }

    /** 1 while the limited Merry Christmas theme is selected (blends during theme switches). */
    public static float christmas() {
        return UiPalette.now()[26];
    }

    public static float halloween() {
        return UiPalette.now()[22];
    }

    /** 1 while the Matte Black theme is selected (blends during theme switches): solid black backdrop, no lights. */
    public static float matte() {
        return UiPalette.now()[23];
    }

    /** Name shown on the theme tile. */
    public String label() {
        return switch (this) {
            case MatteBlack -> "Matte Black";
            case MatteWhite -> "Matte White";
            case Christmas -> "Merry Christmas";
            default -> this.name();
        };
    }

    public static float lightAmount() {
        return UiPalette.now()[21];
    }

    public static Color accentColor(int var0) {
        float[] var1 = UiPalette.now();
        return new Color(Math.round(var1[0]), Math.round(var1[1]), Math.round(var1[2]), Math.max(0, Math.min(255, var0)));
    }

    public int previewAccent() {
        if (this == Custom) return 0xFF000000 | custom(hook.module.modules.client.Hook.customAccent, this.accent);
        return 0xFF000000 | this.accent;
    }

    public int previewLight() {
        if (this == Custom) return 0xFF000000 | custom(hook.module.modules.client.Hook.customGlow, this.light);
        return 0xFF000000 | this.light;
    }

    public int previewTop() {
        if (this == Custom) return 0xFF000000 | custom(hook.module.modules.client.Hook.customBackground, this.bgTop);
        return 0xFF000000 | this.bgTop;
    }

    public int previewLogo() {
        if (this == Custom) return 0xFF000000 | custom(hook.module.modules.client.Hook.customAccent, this.logoBottom);
        return 0xFF000000 | this.logoBottom;
    }

    static {
        cachedAt = -1L;
    }
}

