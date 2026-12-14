package hook.feature;

import hook.module.ext.ClientModule;
import hook.module.ext.ModuleCategory;
import hook.module.ext.ModuleRegistry;
import hook.module.ext.setting.ActionSetting;
import hook.module.ext.setting.BooleanSetting;
import hook.module.ext.setting.ColorSetting;
import hook.module.ext.setting.ModeSetting;
import hook.module.ext.setting.NumberSetting;
import hook.module.ext.setting.Setting;
import hook.sky.SkyLook;
import hook.sky.SkyPaint;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_12076;
import net.minecraft.class_1937;
import net.minecraft.class_2874;
import net.minecraft.class_310;
import net.minecraft.class_4184;
import net.minecraft.class_638;
import org.joml.Vector3fc;
import org.joml.Vector4f;

/** Replaces the whole sky, day and night, with a picked one or with one made in the editor. */
@Environment(value = EnvType.CLIENT)
public final class CustomSkysModule extends ClientModule {
    public static final String OWN = "My Sky";
    private static final String[] BODIES = {"None", "Sun", "Moon", "Planet"};

    private final ModeSetting sky;
    private final BooleanSetting light, clouds, end;
    private final ActionSetting edit, random;
    // the editor
    private final ColorSetting top, middle, horizon, bodyColor, glowColor, galaxyA, galaxyB, auroraA, auroraB, cloudColor;
    private final NumberSetting middleAt, size, around, height, glow, stars, starSize, meteors, turn, galaxy, aurora, cloudAmount, worldLight;
    private final ModeSetting body;
    private final BooleanSetting followTime;

    private final SkyPaint paint = new SkyPaint();

    public CustomSkysModule() {
        super("custom-skys", "Custom Skys", "Your own sky, by day and by night.", ModuleCategory.VISUALS);
        List<String> names = new ArrayList<>();
        for (SkyLook.Preset p : SkyLook.Preset.values()) names.add(p.title);
        names.add(OWN);
        this.sky = this.addSetting("sky", new ModeSetting("Sky", names.get(0), names.toArray(new String[0])));
        this.light = this.addSetting("sky-light", new BooleanSetting("Light From The Sky", true));
        this.clouds = this.addSetting("block-clouds", new BooleanSetting("Block Clouds", false));
        this.end = this.addSetting("sky-end", new BooleanSetting("Also In The End", true));
        this.edit = this.addSetting("edit", new ActionSetting("Edit This Sky", this::editCurrent));
        this.random = this.addSetting("random", new ActionSetting("Surprise Me", this::surprise));

        SkyLook d = new SkyLook();
        this.top = this.addSetting("e-top", new ColorSetting("Top Color", 0xFF241B5E));
        this.middle = this.addSetting("e-middle", new ColorSetting("Middle Color", 0xFF8A4FB0));
        this.horizon = this.addSetting("e-horizon", new ColorSetting("Horizon Color", 0xFFFF9EB5));
        this.middleAt = number("e-middle-at", "Middle Height", 10, 90, 38, 1);
        this.body = this.addSetting("e-body", new ModeSetting("In The Sky", "Sun", BODIES));
        this.bodyColor = this.addSetting("e-body-color", new ColorSetting("Sun / Moon Color", 0xFFFFE9D6));
        this.size = number("e-size", "Sun / Moon Size", 1, 25, 6, 0.5f);
        this.around = number("e-around", "Direction", 0, 360, 100, 1);
        this.height = number("e-height", "Height", -5, 90, 16, 1);
        this.followTime = this.addSetting("e-time", new BooleanSetting("Moves With Time", false));
        this.glowColor = this.addSetting("e-glow-color", new ColorSetting("Glow Color", 0xFFFF9A6B));
        this.glow = number("e-glow", "Glow", 0, 200, 90, 5);
        this.stars = number("e-stars", "Stars", 0, 200, 60, 5);
        this.starSize = number("e-star-size", "Star Size", 50, 250, 100, 5);
        this.meteors = number("e-meteors", "Shooting Stars", 0, 100, 40, 5);
        this.turn = number("e-turn", "Turning Speed", 0, 100, 10, 5);
        this.galaxy = number("e-galaxy", "Galaxy", 0, 150, 40, 5);
        this.galaxyA = this.addSetting("e-galaxy-a", new ColorSetting("Galaxy Color", 0xFF000000 | d.galaxyA));
        this.galaxyB = this.addSetting("e-galaxy-b", new ColorSetting("Second Galaxy Color", 0xFF000000 | d.galaxyB));
        this.aurora = number("e-aurora", "Northern Lights", 0, 150, 0, 5);
        this.auroraA = this.addSetting("e-aurora-a", new ColorSetting("Lights Color", 0xFF000000 | d.auroraA));
        this.auroraB = this.addSetting("e-aurora-b", new ColorSetting("Second Lights Color", 0xFF000000 | d.auroraB));
        this.cloudAmount = number("e-clouds", "Painted Clouds", 0, 100, 35, 5);
        this.cloudColor = this.addSetting("e-cloud-color", new ColorSetting("Cloud Color", 0xFFFFD3DC));
        this.worldLight = number("e-light", "World Brightness", 20, 100, 80, 5);

        for (Setting s : editor()) s.visibleWhen(this::own);
        this.bodyColor.visibleWhen(() -> own() && !this.body.is("None"));
        this.size.visibleWhen(() -> own() && !this.body.is("None"));
        this.height.visibleWhen(() -> own() && !this.followTime.get());
        this.around.visibleWhen(() -> own() && !this.followTime.get());
        this.galaxyA.visibleWhen(() -> own() && this.galaxy.get() > 0);
        this.galaxyB.visibleWhen(() -> own() && this.galaxy.get() > 0);
        this.auroraA.visibleWhen(() -> own() && this.aurora.get() > 0);
        this.auroraB.visibleWhen(() -> own() && this.aurora.get() > 0);
        this.cloudColor.visibleWhen(() -> own() && this.cloudAmount.get() > 0);
        this.worldLight.visibleWhen(() -> own() && this.light.get());
        this.edit.visibleWhen(() -> !own());
        this.random.visibleWhen(this::own);
    }

    private NumberSetting number(String id, String name, float min, float max, float value, float step) {
        return this.addSetting(id, new NumberSetting(name, value, min, max).step(step));
    }

    private Setting[] editor() {
        return new Setting[]{top, middle, horizon, middleAt, body, bodyColor, size, around, height, followTime, glowColor, glow, stars, starSize, meteors, turn, galaxy, galaxyA, galaxyB, aurora, auroraA, auroraB, cloudAmount, cloudColor, worldLight};
    }

    /** The settings page part by part: headlines, settings, and the marks "cards" and "view" for the pictures. */
    public List<Object> page() {
        List<Object> out = new ArrayList<>(List.of("Skies", "cards"));
        section(out, null, this.edit, this.light, this.clouds, this.end);
        if (own()) {
            out.add("Sky Editor");
            out.add("view");
            section(out, null, this.random);
            section(out, "Colors", this.top, this.middle, this.horizon, this.middleAt);
            section(out, "Sun, Moon or Planet", this.body, this.bodyColor, this.size, this.around, this.height, this.followTime, this.glow, this.glowColor);
            section(out, "Stars", this.stars, this.starSize, this.meteors, this.turn);
            section(out, "Galaxy", this.galaxy, this.galaxyA, this.galaxyB);
            section(out, "Northern Lights", this.aurora, this.auroraA, this.auroraB);
            section(out, "Clouds", this.cloudAmount, this.cloudColor);
            if (this.worldLight.isVisible()) section(out, "World", this.worldLight);
        }
        java.util.Set<Object> known = new java.util.HashSet<>(out);
        for (Setting s : this.extSettings()) known.add(s.hook());
        out.add("Key");
        for (hook.module.setting.Setting s : this.getSettings()) if (!known.contains(s) && hook.module.setting.SettingVisibility.visible(s)) out.add(s);
        return out;
    }

    private static void section(List<Object> out, String title, Setting... what) {
        if (title != null) out.add(title);
        for (Setting s : what) if (s.isVisible()) out.add(s.hook());
    }

    public static CustomSkysModule get() {
        CustomSkysModule m = ModuleRegistry.get(CustomSkysModule.class);
        return m != null && m.isEnabled() ? m : null;
    }

    private boolean own() {
        return this.sky.is(OWN);
    }

    public boolean picked(String name) {
        return this.sky.is(name);
    }

    public void pick(String name) {
        this.sky.set(name);
    }

    @Override
    public void onDisable() {
        this.paint.reset();
    }

    // ------------------------------------------------------------------ looks

    /** The sky that is picked right now. */
    public SkyLook look() {
        for (SkyLook.Preset p : SkyLook.Preset.values()) if (this.sky.is(p.title)) return p.look;
        return mine();
    }

    /** The sky from the editor. */
    public SkyLook mine() {
        SkyLook l = new SkyLook();
        l.top = this.top.rgb();
        l.middle = this.middle.rgb();
        l.horizon = this.horizon.rgb();
        l.middleAt = this.middleAt.get() / 100f;
        for (int i = 0; i < BODIES.length; i++) if (this.body.is(BODIES[i])) l.kind = i;
        l.body = this.bodyColor.rgb();
        l.size = this.size.get();
        l.around = this.around.get();
        l.height = this.height.get();
        l.glow = this.glowColor.rgb();
        l.glowAmount = this.glow.get() / 100f;
        l.stars = this.stars.get() / 100f;
        l.starSize = this.starSize.get() / 100f;
        l.meteors = this.meteors.get() / 100f;
        l.turn = this.turn.get() / 50f;
        l.galaxy = this.galaxy.get() / 100f;
        l.galaxyA = this.galaxyA.rgb();
        l.galaxyB = this.galaxyB.rgb();
        l.aurora = this.aurora.get() / 100f;
        l.auroraA = this.auroraA.rgb();
        l.auroraB = this.auroraB.rgb();
        l.clouds = this.cloudAmount.get() / 100f;
        l.cloud = this.cloudColor.rgb();
        l.light = this.worldLight.get() / 100f;
        return l;
    }

    private void take(SkyLook l) {
        this.top.setArgb(0xFF000000 | l.top);
        this.middle.setArgb(0xFF000000 | l.middle);
        this.horizon.setArgb(0xFF000000 | l.horizon);
        this.middleAt.set(l.middleAt * 100f);
        this.body.set(BODIES[l.kind]);
        this.bodyColor.setArgb(0xFF000000 | l.body);
        this.size.set(l.size);
        this.around.set(l.around);
        this.height.set(l.height);
        this.glowColor.setArgb(0xFF000000 | l.glow);
        this.glow.set(l.glowAmount * 100f);
        this.stars.set(l.stars * 100f);
        this.starSize.set(l.starSize * 100f);
        this.meteors.set(l.meteors * 100f);
        this.turn.set(l.turn * 50f);
        this.galaxy.set(l.galaxy * 100f);
        this.galaxyA.setArgb(0xFF000000 | l.galaxyA);
        this.galaxyB.setArgb(0xFF000000 | l.galaxyB);
        this.aurora.set(l.aurora * 100f);
        this.auroraA.setArgb(0xFF000000 | l.auroraA);
        this.auroraB.setArgb(0xFF000000 | l.auroraB);
        this.cloudAmount.set(l.clouds * 100f);
        this.cloudColor.setArgb(0xFF000000 | l.cloud);
        this.worldLight.set(l.light * 100f);
        this.followTime.set(false);
    }

    /** Takes the picked sky over into the editor. */
    private void editCurrent() {
        if (own()) return;
        take(look());
        this.sky.set(OWN);
    }

    private final Random dice = new Random();

    /** Rolls a new sky whose colours fit together. */
    private void surprise() {
        take(SkyPaint.random(this.dice));
    }

    /** Puts the sun where you clicked in the picture. */
    public void place(float around, float height) {
        this.followTime.set(false);
        this.around.set((around % 360f + 360f) % 360f);
        this.height.set(height);
    }

    // ------------------------------------------------------------------ the game

    /** The game collects what its sky looks like this frame. */
    public void extract(class_638 world, float tick, class_12076 state) {
        this.paint.update(look(), own() && this.followTime.get() ? state.field_63091 : Float.NaN);
    }

    /** Paints the sky; false = it does not work here, the normal one stays. */
    public boolean paint() {
        return this.paint.world();
    }

    public boolean endSky() {
        if (!this.end.get()) return false;
        this.paint.update(look(), Float.NaN);
        return this.paint.world();
    }

    private boolean here(class_638 world) {
        return world != null && (world.method_8597().comp_5220() == class_2874.class_12326.field_64386 || world.method_27983() == class_1937.field_25181 && this.end.get());
    }

    public void fog(class_4184 camera, class_638 world, Vector4f out) {
        if (!this.paint.works() || !here(world)) return;
        Vector3fc look = camera.method_19335();
        int c = this.paint.horizon(look.x(), look.z());
        out.x = (c >> 16 & 255) / 255f;
        out.y = (c >> 8 & 255) / 255f;
        out.z = (c & 255) / 255f;
    }

    /** Colour of the block clouds, 0 = not shown. */
    public int clouds(int color) {
        class_638 w = class_310.method_1551().field_1687;
        if (!this.paint.works() || !here(w)) return color;
        return this.clouds.get() ? color & 0xFF000000 | this.paint.cloudTint() : 0;
    }

    public boolean hidesClouds() {
        return this.paint.works() && !this.clouds.get() && here(class_310.method_1551().field_1687);
    }

    /** Strength of the light that comes from the sky. */
    public static float skyLight(float normal) {
        CustomSkysModule m = get();
        return m == null || !m.light.get() || !m.paint.works() || !m.here(class_310.method_1551().field_1687) ? normal : m.paint.light();
    }

    /** Colour of that light. */
    public static org.joml.Vector3fc skyLight(org.joml.Vector3fc normal) {
        CustomSkysModule m = get();
        return m == null || !m.light.get() || !m.paint.works() || !m.here(class_310.method_1551().field_1687) ? normal : m.paint.lightColor();
    }
}
