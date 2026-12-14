package hook.killfx;

import hook.event.EventListener;
import hook.event.events.Render3DEvent;
import hook.event.events.TickEvent;
import hook.halloween.HalloweenSky;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.RgbSetting;
import hook.module.setting.Setting;
import hook.utils.EncryptedString;
import hook.utils.RenderUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.class_10055;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_1944;
import net.minecraft.class_2338;
import net.minecraft.class_2394;
import net.minecraft.class_2398;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_4587;
import net.minecraft.class_5498;
import net.minecraft.class_591;
import net.minecraft.class_638;
import org.joml.Matrix4f;

/** Hats, crosshair, jump rings, hit particles and other things that only look nice. Only you see them. */
public final class VisualsModule extends Module {
    public enum Hat {
        NONE(null, 0), TOP_HAT("tophat", 0x8A2BE2), CROWN("crown", 0xC4162C), COWBOY("cowboy", 0xB03A2E), PARTY_HAT("party", 0xFF4FA0), WIZARD("wizard", 0x3B3FB8),
        PROPELLER_CAP("propeller", 0xE5342B), CHEF("chef", 0x2E7BE0), VIKING("viking", 0x8C2F1B), SOMBRERO("sombrero", 0xE8442E), RUBBER_DUCK("duck", 0xE5342B),
        HALO("halo", 0xFFE27A), CAT_EARS("cat", 0x2B2B33), GLOW_CONE("cone", 0x8F7BFF),
        FEDORA("fedora", 0x4A4038), BASEBALL_CAP("cap", 0x1F3A68), BEANIE("beanie", 0xB5343C), PIRATE("pirate", 0x1E1B1C),
        SANTA("santa", 0xC4141F), STRAW_HAT("straw", 0xC22A2A);

        public final String part;
        final int color;

        Hat(String part, int color) {
            this.part = part;
            this.color = color;
        }
    }

    public enum Wearer { Me, Friends, Everyone }

    public enum Who { Me, Everyone }

    public enum Crits { SPARKS, STARS, CRYSTALS, HEARTS, BUBBLES }

    private static VisualsModule instance;

    public final ModeSetting<Hat> hat = new ModeSetting<>(EncryptedString.of("Hat"), Hat.NONE, Hat.class);
    private final ModeSetting<Wearer> wearer = new ModeSetting<>(EncryptedString.of("Who Wears It"), Wearer.Me, Wearer.class);
    private final BooleanSetting ownColor = new BooleanSetting(EncryptedString.of("Own Hat Color"), false);
    private final RgbSetting hatColor = new RgbSetting(EncryptedString.of("Hat Color"), 0xFF8F7BFF);

    /** On from the start: it used to wait behind a second switch, so people turned the module on and saw nothing. */
    public final BooleanSetting crosshair = new BooleanSetting(EncryptedString.of("Own Crosshair"), true);
    public final ModeSetting<Crosshair.Style> crossStyle = new ModeSetting<>(EncryptedString.of("Crosshair Style"), Crosshair.Style.CROSS, Crosshair.Style.class);
    final RgbSetting crossColor = new RgbSetting(EncryptedString.of("Crosshair Color"), 0xFFFFFFFF);
    final NumberSetting crossSize = new NumberSetting(EncryptedString.of("Crosshair Size"), 1.0, 20.0, 6.0, 1.0);
    final NumberSetting crossGap = new NumberSetting(EncryptedString.of("Crosshair Gap"), 0.0, 12.0, 3.0, 1.0);
    final NumberSetting crossThick = new NumberSetting(EncryptedString.of("Crosshair Thickness"), 1.0, 8.0, 2.0, 1.0);
    final BooleanSetting crossOutline = new BooleanSetting(EncryptedString.of("Crosshair Outline"), true);
    final BooleanSetting crossDynamic = new BooleanSetting(EncryptedString.of("Moving Crosshair"), false);
    final BooleanSetting crossTarget = new BooleanSetting(EncryptedString.of("Color On Target"), true);
    final RgbSetting crossTargetColor = new RgbSetting(EncryptedString.of("Target Color"), 0xFFFF4D5E);
    final BooleanSetting crossCooldown = new BooleanSetting(EncryptedString.of("Cooldown Bar"), true);

    private final BooleanSetting rings = new BooleanSetting(EncryptedString.of("Jump Rings"), true);
    private final ModeSetting<Who> ringWho = new ModeSetting<>(EncryptedString.of("Rings For"), Who.Me, Who.class);
    private final NumberSetting ringSize = new NumberSetting(EncryptedString.of("Ring Size"), 0.5, 2.5, 1.0, 0.1);
    private final NumberSetting ringTime = new NumberSetting(EncryptedString.of("Ring Time"), 0.4, 2.5, 1.0, 0.1);

    private final BooleanSetting crits = new BooleanSetting(EncryptedString.of("Critical Particles"), true);
    private final ModeSetting<Crits> critStyle = new ModeSetting<>(EncryptedString.of("Particle Style"), Crits.SPARKS, Crits.class);
    private final NumberSetting critAmount = new NumberSetting(EncryptedString.of("Particle Amount"), 4.0, 40.0, 16.0, 1.0);
    private final BooleanSetting everyHit = new BooleanSetting(EncryptedString.of("Every Hit"), false);

    private final BooleanSetting trail = new BooleanSetting(EncryptedString.of("Trail"), false);
    private final NumberSetting trailTime = new NumberSetting(EncryptedString.of("Trail Length"), 0.2, 2.0, 0.7, 0.1);
    private final BooleanSetting target = new BooleanSetting(EncryptedString.of("Target Ring"), false);

    private final RgbSetting first = new RgbSetting(EncryptedString.of("Main Color"), 0xFF8F7BFF);
    private final RgbSetting second = new RgbSetting(EncryptedString.of("Second Color"), 0xFF38D6FF);
    private final BooleanSetting rainbow = new BooleanSetting(EncryptedString.of("Rainbow"), false);

    private final Fx fx = new Fx();
    private final Random rnd = new Random();
    private class_638 world;
    private long frame;
    private float clock, day = 1f, bright = 1f;

    public VisualsModule() {
        super(EncryptedString.of("Visuals"), EncryptedString.of("Hats, crosshair, jump rings and hit particles"), -1, Category.VISUALS);
        this.addSettings(this.hat, this.wearer, this.ownColor, this.hatColor, this.crosshair, this.crossStyle, this.crossColor, this.crossSize, this.crossGap, this.crossThick, this.crossOutline, this.crossDynamic,
            this.crossTarget, this.crossTargetColor, this.crossCooldown, this.rings, this.ringWho, this.ringSize, this.ringTime, this.crits, this.critStyle, this.critAmount, this.everyHit,
            this.trail, this.trailTime, this.target, this.first, this.second, this.rainbow);
        show(() -> worn() != Hat.NONE, this.wearer, this.ownColor);
        show(() -> worn() != Hat.NONE && this.ownColor.getValue(), this.hatColor);
        show(this.crosshair::getValue, this.crossColor, this.crossSize, this.crossGap, this.crossThick, this.crossOutline, this.crossDynamic, this.crossTarget, this.crossCooldown);
        show(() -> this.crosshair.getValue() && this.crossTarget.getValue(), this.crossTargetColor);
        show(this.rings::getValue, this.ringWho, this.ringSize, this.ringTime);
        show(this.crits::getValue, this.critStyle);
        show(() -> this.crits.getValue() || this.everyHit.getValue(), this.critAmount);
        show(this.trail::getValue, this.trailTime);
        show(() -> !this.rainbow.getValue(), this.first, this.second);
        instance = this;
    }

    private static void show(java.util.function.BooleanSupplier when, Setting... what) {
        for (Setting s : what) hook.module.setting.SettingVisibility.set(s, when);
    }

    /** The settings page, part by part: a headline followed by its settings. */
    public List<Object> page() {
        List<Object> out = new ArrayList<>();
        section(out, "Hats", this.hat, this.wearer, this.ownColor, this.hatColor);
        section(out, "Crosshair", this.crosshair, this.crossStyle, this.crossColor, this.crossSize, this.crossGap, this.crossThick, this.crossOutline, this.crossDynamic, this.crossTarget, this.crossTargetColor, this.crossCooldown);
        section(out, "Jump Rings", this.rings, this.ringWho, this.ringSize, this.ringTime);
        section(out, "Hit Particles", this.crits, this.critStyle, this.everyHit, this.critAmount);
        section(out, "Trail and Target", this.trail, this.trailTime, this.target);
        section(out, "Colors", this.rainbow, this.first, this.second);
        out.add("Key");
        for (Setting s : this.getSettings()) if (!this.grouped.contains(s) && hook.module.setting.SettingVisibility.visible(s)) out.add(s);
        return out;
    }

    private final java.util.Set<Setting> grouped = new java.util.HashSet<>();

    private void section(List<Object> out, String title, Setting... what) {
        out.add(title);
        this.grouped.addAll(List.of(what));
        for (Setting s : what) if (hook.module.setting.SettingVisibility.visible(s)) out.add(s);
    }

    public Hat worn() {
        return (Hat) this.hat.getValue();
    }

    public static VisualsModule get() {
        return instance;
    }

    private static boolean on() {
        return instance != null && instance.isEnabled();
    }

    @Override
    public void onEnable() {
        Fx.warmUp();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        clear();
        super.onDisable();
    }

    private void clear() {
        ringList.clear();
        dots.clear();
        steps.clear();
        wake.clear();
        heads.clear();
        hatLift.clear();
        marked = null;
        markFade = 0f;
    }

    // ------------------------------------------------------------------ colours

    /** The module's colour at a place of a pattern that repeats after 1. */
    private int tone(float at) {
        if (this.rainbow.getValue()) return Fx.hue(at + this.clock * 0.18f, 0.62f, 1f);
        float k = 0.5f + 0.5f * (float) Math.sin((at + this.clock * 0.22f) * Math.PI * 2);
        return Fx.mix(this.first.getArgb(), this.second.getArgb(), k) & 0xFFFFFF;
    }

    private static float smooth(float t) {
        t = t < 0f ? 0f : Math.min(t, 1f);
        return t * t * (3f - 2f * t);
    }

    // ------------------------------------------------------------------ crosshair

    /** True while the own crosshair takes the place of the normal one. */
    public static boolean ownCrosshair() {
        return on() && instance.crosshair.getValue() && class_310.method_1551().field_1724 != null;
    }

    /**
     * Draws the own crosshair after the whole HUD: no other mod that moves, hides or covers the normal one can take it
     * away, and it is there in every camera view. Only F1 hides it, together with everything else.
     */
    public static void crosshair(net.minecraft.class_332 ctx) {
        class_310 mc = class_310.method_1551();
        if (!ownCrosshair() || mc.field_1690.field_1842 || mc.method_18506() != null) return;
        ctx.method_71048();
        Crosshair.draw(ctx, instance);
    }

    /** Somebody picks something on the settings page: then it has to be seen, so the module goes on. */
    public static void picked(Setting s) {
        VisualsModule v = instance;
        if (v == null || v.isEnabled() || !v.getSettings().contains(s)) return;
        v.toggle();
    }

    /** For the menu: what a style looks like with the current size, and its colour. */
    public List<Crosshair.Run> runs(Crosshair.Style style) {
        return Crosshair.runs(style, this.crossSize.getIntValue(), this.crossGap.getIntValue(), this.crossThick.getIntValue(), this.crossOutline.getValue());
    }

    public int crossRgb() {
        return this.crossColor.getArgb() & 0xFFFFFF;
    }

    // ------------------------------------------------------------------ hats

    /** True while the players of the world are being drawn (not the one in the inventory). */
    private static boolean collecting;

    /** fit: 0 = a normal head, otherwise how wide the head of a 3D character is compared to one. */
    private record Head(Matrix4f at, int id, boolean helmet, float fit) {
    }

    private final List<Head> heads = new ArrayList<>();
    /** How far a hat is off the head (it lifts while you fall) and how fast that changes. */
    private final Map<Integer, float[]> hatLift = new HashMap<>();

    public static void collect(boolean start) {
        collecting = start;
        if (start && instance != null) instance.heads.clear();
    }

    /** True when a hat is drawn for this player. */
    public static boolean wears(class_10055 state) {
        VisualsModule v = instance;
        if (!collecting || v == null || !v.isEnabled() || v.worn() == Hat.NONE || state.field_53333 || v.mc.field_1687 == null || v.heads.size() >= 60) return false;
        if (!(v.mc.field_1687.method_8469(state.field_53528) instanceof class_1657 who)) return false;
        return who == v.mc.field_1724 || v.wearer.getValue() == Wearer.Everyone || v.wearer.getValue() == Wearer.Friends && hook.manager.Friends.is(who);
    }

    /** The same for somebody who wears a 3D character: the middle of the top of its head, y up, one block is one unit. */
    public static void head(class_10055 state, Matrix4f top, float fit) {
        instance.heads.add(new Head(top, state.field_53528, false, fit));
    }

    /** A player gets drawn: remembers where the head is. */
    public static void head(class_10055 state, class_591 model, class_4587 matrices) {
        VisualsModule v = instance;
        if (!wears(state)) return;
        class_1657 who = (class_1657) v.mc.field_1687.method_8469(state.field_53528);
        matrices.method_22903();
        model.method_62110(state);
        model.method_63512().method_22703(matrices);
        model.field_3398.method_22703(matrices);
        v.heads.add(new Head(new Matrix4f(matrices.method_23760().method_23761()), state.field_53528, !who.method_6118(class_1304.field_6169).method_7960(), 0f));
        matrices.method_22909();
    }

    private final Studio.Style hatStyle = new Studio.Style().dye();

    private void hats(float dt) {
        Hat h = worn();
        for (Head head : this.heads) {
            class_1297 who = this.mc.field_1687.method_8469(head.id);
            float[] lift = this.hatLift.computeIfAbsent(head.id, k -> new float[3]);
            if (who != null) {
                float fall = who.method_24828() ? 0f : (float) Math.max(0.0, Math.min(0.2, (who.field_6036 - who.method_23318() - 0.25) * 0.22));
                for (float left = dt; left > 0f; left -= 0.01f) {
                    float d = Math.min(left, 0.01f);
                    lift[1] += ((fall - lift[0]) * 190f - lift[1] * 17f) * d;
                    lift[0] += lift[1] * d;
                    if (lift[0] < 0f) {
                        lift[0] = 0f;
                        lift[1] *= -0.3f;
                    }
                }
                double dx = who.method_23317() - who.field_6014, dz = who.method_23321() - who.field_5969;
                lift[2] += dt * (2.5f + 60f * (float) Math.min(0.8, Math.sqrt(dx * dx + dz * dz)) + lift[0] * 160f);
            }
            // its own light from where you look, so the front is never dark
            float hx = head.at.m30(), hy = head.at.m31(), hz = head.at.m32(), far = Math.max(0.5f, (float) Math.sqrt(hx * hx + hy * hy + hz * hz));
            fx.scene(hx, hy, hz, 0f, this.bright, this.day);
            fx.light(-hx / far * 1.5f, -hy / far * 1.5f + 0.9f, -hz / far * 1.5f, 0xFFF6E8, 1.15f * (0.35f + 0.65f * this.bright), 4.5f);
            fx.push();
            Matrix4f m = fx.m;
            m.set(head.at);
            if (head.fit == 0f) m.translate(0f, -0.5f, 0f).scale(1f, -1f, -1f);
            float size = head.fit > 0f ? head.fit * 1.04f : head.helmet ? 1.18f : 1.06f;
            m.translate(0f, (head.helmet ? 0.065f : h == Hat.RUBBER_DUCK ? 0.012f : 0.026f) + lift[0] * (h == Hat.CAT_EARS ? 0.2f : 1f), 0f).scale(size);
            int color = this.ownColor.getValue() ? this.hatColor.getArgb() & 0xFFFFFF : h == Hat.GLOW_CONE ? -1 : h.color;
            hatStyle.tint(color).glow(h == Hat.HALO ? 2.2f : 1f);
            if (h == Hat.GLOW_CONE) cone(color);
            else {
                if (h == Hat.HALO) {
                    m.translate(0f, 0.035f * (float) Math.sin(this.clock * 2.1f), 0f).rotateX(0.1f);
                    fx.sprite(true, 0f, 0.2f, 0f, 0.46f, 0.46f, 0f, Fx.GLOW, Fx.a(0.28f, color), true);
                } else if (h == Hat.RUBBER_DUCK) m.rotateZ((float) Math.sin(this.clock * 2.4f) * 0.04f);
                fx.model(Studio.part("hats", h.part), hatStyle);
                if (h == Hat.PROPELLER_CAP) {
                    m.translate(0f, 0.262f, 0f).rotateY(lift[2] * 3f);
                    fx.model(Studio.part("hats", "blades"), hatStyle);
                }
            }
            fx.pop();
        }
        if (this.hatLift.size() > 80) this.hatLift.clear();
    }

    /** See-through cone in the module's colours with a fine bright edge. */
    private void cone(int own) {
        final int n = 48;
        final float r = 0.56f, low = -0.07f, top = 0.27f;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n;
            int ca = own >= 0 ? own : tone(i / (float) n), cb = own >= 0 ? own : tone((i + 1) / (float) n);
            float ax = (float) Math.cos(a) * r, az = (float) Math.sin(a) * r, bx = (float) Math.cos(b) * r, bz = (float) Math.sin(b) * r;
            fx.four(false, ax, low, az, Fx.a(0.62f, ca), bx, low, bz, Fx.a(0.62f, cb), 0f, top, 0f, Fx.a(0.3f, cb), 0f, top, 0f, Fx.a(0.3f, ca));
            float k = 0.975f;
            fx.four(true, ax, low, az, Fx.a(0.9f, ca), bx, low, bz, Fx.a(0.9f, cb), bx * k, low + 0.009f, bz * k, Fx.a(0.5f, cb), ax * k, low + 0.009f, az * k, Fx.a(0.5f, ca));
        }
    }

    // ------------------------------------------------------------------ jump rings

    private static final class Ring {
        double x, y, z;
        float age, life, size, strength, turn;
    }

    private final List<Ring> ringList = new ArrayList<>();

    /** What a player did on the last tick: on the ground, ticks in the air, highest point, last place. */
    private static final class Step {
        boolean ground = true;
        int air;
        double top, x, y, z;
        long seen;
    }

    private final Map<Integer, Step> steps = new HashMap<>();

    private void ring(double x, double y, double z, float size, float strength, float late) {
        if (this.ringList.size() > 60) this.ringList.remove(0);
        Ring r = new Ring();
        r.x = x;
        r.y = y;
        r.z = z;
        r.size = size * (float) this.ringSize.getValue();
        r.life = (float) this.ringTime.getValue() * (0.85f + 0.15f * size);
        r.age = -late;
        r.strength = strength;
        r.turn = rnd.nextFloat();
        this.ringList.add(r);
    }

    private void watch(class_1657 who, long now) {
        Step s = this.steps.get(who.method_5628());
        double x = who.method_23317(), y = who.method_23318(), z = who.method_23321();
        boolean ground = who.method_24828(), free = who.method_5799() || who.method_5765() || who.method_7325() || who.method_6128() || who.method_6101() || who.method_31549().field_7479 || who.method_5767();
        if (s == null || free || Math.abs(x - s.x) + Math.abs(z - s.z) > 8 || now - s.seen > 1000L) {
            if (s == null) this.steps.put(who.method_5628(), s = new Step());
            s.ground = true;
            s.air = 0;
            s.top = y;
            if (free) ground = true;
        } else {
            if (s.ground && !ground && y - s.y > 0.15) ring(s.x, s.y, s.z, 0.95f, 0.85f, 0f);
            if (!ground) {
                s.air++;
                s.top = Math.max(s.top, y);
            } else if (!s.ground && s.air > 2 && s.top - y > 0.3) {
                float far = (float) Math.min(1.0, (s.top - y) / 12.0);
                ring(x, y, z, 1.25f + 1.1f * far, 1f, 0f);
                ring(x, y, z, 0.8f + 0.7f * far, 0.6f, 0.13f);
            }
            if (ground) {
                s.air = 0;
                s.top = y;
            }
        }
        s.ground = ground;
        s.x = x;
        s.y = y;
        s.z = z;
        s.seen = now;
    }

    private void drawRings(float dt, class_243 cam) {
        for (int i = this.ringList.size() - 1; i >= 0; i--) {
            Ring r = this.ringList.get(i);
            r.age += dt;
            if (r.age >= r.life) {
                this.ringList.remove(i);
                continue;
            }
            if (r.age <= 0f) continue;
            float t = r.age / r.life, out = 1f - (float) Math.pow(1f - t, 3.2), rad = 0.22f + (0.95f * r.size - 0.22f) * out;
            // comes in over a moment, leaves slowly
            float a = r.strength * smooth(t / 0.16f) * (float) Math.pow(1f - smooth((t - 0.22f) / 0.78f), 1.15);
            fx.scene(r.x - cam.field_1352, r.y - cam.field_1351 + 0.022, r.z - cam.field_1350, 0f, bright, day);
            float w = 0.03f + 0.022f * r.size * (1f - t), soft = (0.2f + 0.34f * r.size) * (0.45f + 0.55f * out);
            band(false, Math.max(0f, rad - soft), rad - w * 0.5f, 0f, 0.34f * a, r.turn, 1f);
            band(false, rad - w, rad, 0f, 0.95f * a, r.turn, 1.15f);
            band(false, rad, rad + w, 0.95f * a, 0f, r.turn, 1.15f);
            band(true, rad - w * 2.2f, rad, 0f, 0.5f * a, r.turn, 1f);
            band(true, rad, rad + w * 4f, 0.5f * a, 0f, r.turn, 1f);
        }
    }

    /** Flat ring in the module's colours, with its own strength at both edges. */
    private void band(boolean glow, float r0, float r1, float a0, float a1, float turn, float light) {
        final int n = 72;
        float px = 1f, pz = 0f;
        int pc = shade(tone(turn), light);
        for (int i = 1; i <= n; i++) {
            float nx = (float) Math.cos(i * Math.PI * 2 / n), nz = (float) Math.sin(i * Math.PI * 2 / n);
            int nc = shade(tone(turn + i / (float) n), light);
            fx.four(glow, px * r0, 0f, pz * r0, Fx.a(a0, pc), nx * r0, 0f, nz * r0, Fx.a(a0, nc), nx * r1, 0f, nz * r1, Fx.a(a1, nc), px * r1, 0f, pz * r1, Fx.a(a1, pc));
            px = nx;
            pz = nz;
            pc = nc;
        }
    }

    private static int shade(int rgb, float light) {
        return light <= 1f ? rgb : Fx.mix(rgb, 0xFFFFFF, (light - 1f) * 1.6f) & 0xFFFFFF;
    }

    // ------------------------------------------------------------------ hit particles

    private static final class Dot {
        double x, y, z;
        float vx, vy, vz, age, life, size, rot, spin, tone, phase;
        int kind;
    }

    private final List<Dot> dots = new ArrayList<>();
    private final Map<Integer, Long> burstAt = new HashMap<>();

    /** The game wants to show its critical hit stars: true = shown here instead, also with particles switched off. */
    public static boolean crit(class_1297 target, class_2394 effect) {
        if (!on() || !instance.crits.getValue()) return false;
        if (effect == class_2398.field_11208) return true;
        if (effect != class_2398.field_11205) return false;
        instance.burst(target, 1f);
        return true;
    }

    /** You attack something. */
    public static void onAttack(class_1297 target) {
        if (!on() || !(target instanceof class_1309 who)) return;
        instance.marked = who;
        instance.markedAt = System.currentTimeMillis();
        if (instance.everyHit.getValue()) instance.burst(target, 0.55f);
    }

    private void burst(class_1297 target, float strength) {
        long now = System.currentTimeMillis();
        Long last = this.burstAt.get(target.method_5628());
        // the game and the server both tell about the same hit
        if (last != null && now - last < 180L && strength <= 1f && !(strength == 1f && this.lastStrength < 1f)) return;
        this.lastStrength = strength;
        this.burstAt.put(target.method_5628(), now);
        if (this.burstAt.size() > 100) this.burstAt.clear();
        int n = Math.round((float) this.critAmount.getValue() * strength), kind = this.critStyle.getModeIndex();
        double x = target.method_23317(), y = target.method_23318() + target.method_17682() * 0.62, z = target.method_23321();
        float w = target.method_17681() * 0.4f, from = rnd.nextFloat();
        for (int i = 0; i < n && this.dots.size() < 500; i++) {
            // spread evenly over a ball
            double up = 1.0 - 2.0 * (i + 0.5) / n, a = i * 2.39996 + from * 6.28, flat = Math.sqrt(1 - up * up);
            float dx = (float) (Math.cos(a) * flat), dy = (float) up * 0.8f + 0.25f, dz = (float) (Math.sin(a) * flat), v = (3.1f + 2.3f * rnd.nextFloat()) * (0.75f + 0.25f * strength);
            Dot d = new Dot();
            d.x = x + dx * w;
            d.y = y + dy * w * 0.6;
            d.z = z + dz * w;
            d.vx = dx * v;
            d.vy = dy * v;
            d.vz = dz * v;
            d.life = 0.55f + 0.4f * rnd.nextFloat();
            d.size = 0.75f + 0.5f * rnd.nextFloat();
            d.rot = rnd.nextFloat() * 6.28f;
            d.spin = (rnd.nextFloat() - 0.5f) * 7f;
            d.tone = from + i / (float) n * 0.6f;
            d.phase = rnd.nextFloat() * 6.28f;
            d.kind = kind;
            this.dots.add(d);
        }
        Dot flash = new Dot();
        flash.x = x;
        flash.y = y;
        flash.z = z;
        flash.life = 0.3f;
        flash.size = strength;
        flash.kind = -1;
        flash.tone = from;
        this.dots.add(flash);
    }

    private float lastStrength;

    private void drawDots(float dt, class_243 cam) {
        fx.scene(0, 0, 0, 0f, bright, day);
        for (int i = this.dots.size() - 1; i >= 0; i--) {
            Dot d = this.dots.get(i);
            d.age += dt;
            if (d.age >= d.life) {
                this.dots.remove(i);
                continue;
            }
            float t = d.age / d.life, px, py, pz;
            int rgb = tone(d.tone);
            if (d.kind < 0) {
                px = (float) (d.x - cam.field_1352);
                py = (float) (d.y - cam.field_1351);
                pz = (float) (d.z - cam.field_1350);
                float out = 1f - (1f - t) * (1f - t) * (1f - t);
                fx.particle(true, px, py, pz, 0.3f + 0.55f * out * d.size, 0f, 0f, 0f, 0f, Fx.RING, Fx.a(0.4f * (1f - t) * d.size, rgb));
                fx.particle(true, px, py, pz, 0.8f * d.size, 0f, 0f, 0f, 0f, Fx.GLOW, Fx.a(0.4f * (1f - t) * (1f - t), rgb));
                continue;
            }
            // shoots out, brakes and then floats
            float drag = (float) Math.exp(-5.2f * dt), path = dt <= 0f ? 0f : (1f - drag) / 5.2f;
            d.x += d.vx * path;
            d.y += d.vy * path + (d.kind == 4 || d.kind == 3 ? 0.35f : -0.28f) * dt * t * 2f;
            d.z += d.vz * path;
            d.vx *= drag;
            d.vy *= drag;
            d.vz *= drag;
            d.rot += d.spin * dt * (1f - 0.6f * t);
            px = (float) (d.x - cam.field_1352);
            py = (float) (d.y - cam.field_1351);
            pz = (float) (d.z - cam.field_1350);
            float a = smooth(t / 0.08f) * (1f - smooth((t - 0.5f) / 0.5f)), s = d.size * (1f - 0.45f * t * t);
            switch (d.kind) {
                case 0 -> {
                    float v = (float) Math.sqrt(d.vx * d.vx + d.vy * d.vy + d.vz * d.vz) + 1e-4f, len = Math.min(0.34f, 0.035f + v * 0.07f) / v;
                    fx.particle(true, px, py, pz, 0.15f * s, 0f, 0f, 0f, 0f, Fx.GLOW, Fx.a(0.55f * a, rgb));
                    fx.streak(false, px - d.vx * len, py - d.vy * len, pz - d.vz * len, px, py, pz, 0.004f, 0.021f * s, Fx.WHITE, Fx.a(0f, rgb), Fx.a(a, rgb), true);
                    fx.particle(false, px, py, pz, 0.034f * s, 0f, 0f, 0f, 0f, Fx.GLOW, Fx.a(a, shade(rgb, 1.45f)));
                }
                case 1 -> {
                    float pulse = 0.85f + 0.15f * (float) Math.sin(d.age * 16f + d.phase);
                    fx.particle(true, px, py, pz, 0.17f * s, 0f, 0f, 0f, 0f, Fx.GLOW, Fx.a(0.5f * a, rgb));
                    star(px, py, pz, 0.078f * s * pulse, d.rot, Fx.a(a, shade(rgb, 1.55f)), Fx.a(a, shade(rgb, 1.1f)));
                }
                case 2 -> crystal(px, py, pz, 0.062f * s * smooth(t / 0.1f) * (1f - smooth((t - 0.7f) / 0.3f)), d, rgb, a);
                case 3 -> {
                    float beat = 1f + 0.12f * (float) Math.sin(d.age * 13f + d.phase);
                    fx.particle(true, px, py, pz, 0.17f * s, 0f, 0f, 0f, 0f, Fx.GLOW, Fx.a(0.35f * a, rgb));
                    fx.particle(false, px, py, pz, 0.092f * s * beat, (float) Math.sin(d.rot) * 0.35f, 0f, 0f, 0f, Fx.HEART, Fx.a(a, shade(rgb, 1.1f)));
                }
                default -> {
                    float grow = 0.6f + 0.5f * smooth(t / 0.5f), o = 0.075f * s * grow;
                    fx.particle(false, px, py, pz, o, 0f, 0f, 0f, 0f, Fx.RING, Fx.a(0.9f * a, shade(rgb, 1.25f)));
                    fx.particle(true, px, py, pz, o * 1.1f, 0f, 0f, 0f, 0f, Fx.GLOW, Fx.a(0.28f * a, rgb));
                    fx.particle(true, px + fx.ux * o * 0.36f - fx.rx * o * 0.36f, py + fx.uy * o * 0.36f - fx.ry * o * 0.36f, pz + fx.uz * o * 0.36f - fx.rz * o * 0.36f, o * 0.26f, 0f, 0f, 0f, 0f, Fx.GLOW, Fx.a(0.9f * a, 0xFFFFFF));
                }
            }
        }
    }

    /** Five-pointed star facing you: bright middle, coloured tips. */
    private void star(float x, float y, float z, float s, float rot, int middle, int tip) {
        float lx = 0f, ly = 0f, lz = 0f;
        for (int i = 0; i <= 5; i++) {
            float a = rot + i * 1.2566371f, b = a - 0.62831855f, ax = (float) Math.cos(a) * s * 0.46f, ay = (float) Math.sin(a) * s * 0.46f, bx = (float) Math.cos(b) * s, by = (float) Math.sin(b) * s;
            float px = x + fx.rx * ax + fx.ux * ay, py = y + fx.ry * ax + fx.uy * ay, pz = z + fx.rz * ax + fx.uz * ay;
            if (i > 0) fx.four(false, x, y, z, middle, lx, ly, lz, tip, x + fx.rx * bx + fx.ux * by, y + fx.ry * bx + fx.uy * by, z + fx.rz * bx + fx.uz * by, tip, px, py, pz, tip);
            lx = px;
            ly = py;
            lz = pz;
        }
    }

    /** Small eight-sided gem that really turns. */
    private void crystal(float x, float y, float z, float s, Dot d, int rgb, float a) {
        if (s < 0.002f) return;
        fx.particle(true, x, y, z, s * 3f, 0f, 0f, 0f, 0f, Fx.GLOW, Fx.a(0.4f * a, rgb));
        fx.push();
        fx.m.translate(x, y, z).rotateY(d.rot * 1.6f).rotateX(d.rot);
        for (int i = 0; i < 4; i++) {
            double p = i * Math.PI / 2, q = p + Math.PI / 2;
            float ax = (float) Math.cos(p) * s * 0.62f, az = (float) Math.sin(p) * s * 0.62f, bx = (float) Math.cos(q) * s * 0.62f, bz = (float) Math.sin(q) * s * 0.62f;
            int c = shade(rgb, i % 2 == 0 ? 1.3f : 1.08f);
            fx.quad(ax, 0f, az, 0f, s * 1.5f, 0f, 0f, s * 1.5f, 0f, bx, 0f, bz, c, 0.7f, 0.65f);
            fx.quad(bx, 0f, bz, 0f, -s * 1.5f, 0f, 0f, -s * 1.5f, 0f, ax, 0f, az, shade(rgb, 1f), 0.7f, 0.5f);
        }
        fx.pop();
    }

    // ------------------------------------------------------------------ trail

    private record Past(double x, double y, double z, float h, float at) {
    }

    private final java.util.ArrayDeque<Past> wake = new java.util.ArrayDeque<>();

    private void drawTrail(class_243 cam, float tick) {
        var me = this.mc.field_1724;
        class_243 p = me.method_30950(tick);
        float life = (float) this.trailTime.getValue(), h = me.method_17682();
        Past last = this.wake.peekLast();
        if (last != null && Math.abs(last.x - p.field_1352) + Math.abs(last.y - p.field_1351) + Math.abs(last.z - p.field_1350) > 6) {
            this.wake.clear();
            last = null;
        }
        if (last == null || Math.abs(last.x - p.field_1352) + Math.abs(last.y - p.field_1351) + Math.abs(last.z - p.field_1350) > 0.05) this.wake.add(new Past(p.field_1352, p.field_1351, p.field_1350, h, this.clock));
        while (!this.wake.isEmpty() && this.clock - this.wake.peekFirst().at > life) this.wake.pollFirst();
        // in first person nothing may hang in front of the camera
        if (this.wake.size() < 2) return;
        fx.scene(0, 0, 0, 0f, bright, day);
        boolean inside = this.mc.field_1690.method_31044() == class_5498.field_26664;
        Past a = null;
        for (Past b : this.wake) {
            if (a != null) {
                float fa = fade(a, life, p, inside), fb = fade(b, life, p, inside);
                if (fa > 0.01f || fb > 0.01f) {
                    int ca = tone(a.at * 0.9f), cb = tone(b.at * 0.9f);
                    ribbon(false, a, b, cam, 0.06f, 0.5f, Fx.a(0.75f * fa, ca), Fx.a(0.75f * fb, cb), Fx.a(0.42f * fa, ca), Fx.a(0.42f * fb, cb));
                    ribbon(false, a, b, cam, 0.5f, 0.98f, Fx.a(0.42f * fa, ca), Fx.a(0.42f * fb, cb), Fx.a(0.08f * fa, ca), Fx.a(0.08f * fb, cb));
                    ribbon(true, a, b, cam, 0.05f, 0.075f, Fx.a(0.9f * fa, ca), Fx.a(0.9f * fb, cb), Fx.a(0.9f * fa, ca), Fx.a(0.9f * fb, cb));
                    ribbon(true, a, b, cam, 0.965f, 0.98f, Fx.a(0.5f * fa, ca), Fx.a(0.5f * fb, cb), Fx.a(0.5f * fa, ca), Fx.a(0.5f * fb, cb));
                }
            }
            a = b;
        }
    }

    private float fade(Past q, float life, class_243 me, boolean inside) {
        float k = 1f - (this.clock - q.at) / life;
        double dx = q.x - me.field_1352, dy = q.y - me.field_1351, dz = q.z - me.field_1350;
        float far = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        return smooth(k) * smooth((far - (inside ? 0.9f : 0.25f)) / 0.6f);
    }

    private void ribbon(boolean glow, Past a, Past b, class_243 cam, float low, float high, int la, int lb, int ha, int hb) {
        float ax = (float) (a.x - cam.field_1352), ay = (float) (a.y - cam.field_1351), az = (float) (a.z - cam.field_1350), bx = (float) (b.x - cam.field_1352), by = (float) (b.y - cam.field_1351), bz = (float) (b.z - cam.field_1350);
        fx.four(glow, ax, ay + a.h * low, az, la, bx, by + b.h * low, bz, lb, bx, by + b.h * high, bz, hb, ax, ay + a.h * high, az, ha);
    }

    // ------------------------------------------------------------------ target ring

    private class_1309 marked;
    private long markedAt;
    private float markFade, markSize;

    private void drawTarget(float dt, class_243 cam, float tick) {
        class_1309 who = this.marked;
        if (who == null) return;
        boolean alive = this.target.getValue() && !who.method_29504() && !who.method_31481() && System.currentTimeMillis() - this.markedAt < 4000L && who.method_5858(this.mc.field_1724) < 400;
        this.markFade += ((alive ? 1f : 0f) - this.markFade) * Math.min(1f, dt * 8f);
        if (!alive && this.markFade < 0.02f) {
            this.marked = null;
            this.markFade = 0f;
            return;
        }
        class_243 p = who.method_30950(tick);
        float h = who.method_17682(), r = who.method_17681() * 0.5f + 0.32f;
        this.markSize = this.markSize <= 0f ? r : this.markSize + (r - this.markSize) * Math.min(1f, dt * 10f);
        r = this.markSize * (1.25f - 0.25f * this.markFade);
        double turn = this.clock * 2.3;
        float up = 0.5f - 0.5f * (float) Math.cos(turn), speed = (float) Math.sin(turn), a = this.markFade;
        fx.scene(p.field_1352 - cam.field_1352, p.field_1351 - cam.field_1351, p.field_1350 - cam.field_1350, 0f, bright, day);
        float y = 0.05f + (h - 0.1f) * up, tail = -speed * 0.55f * Math.min(1f, h);
        final int n = 60;
        for (int i = 0; i < n; i++) {
            double p0 = i * Math.PI * 2 / n, p1 = (i + 1) * Math.PI * 2 / n;
            int c0 = tone(i / (float) n), c1 = tone((i + 1) / (float) n);
            float x0 = (float) Math.cos(p0) * r, z0 = (float) Math.sin(p0) * r, x1 = (float) Math.cos(p1) * r, z1 = (float) Math.sin(p1) * r;
            fx.four(false, x0, y, z0, Fx.a(0.5f * a, c0), x1, y, z1, Fx.a(0.5f * a, c1), x1, y + tail, z1, Fx.a(0f, c1), x0, y + tail, z0, Fx.a(0f, c0));
            fx.four(false, x0, y - 0.016f, z0, Fx.a(0.95f * a, shade(c0, 1.2f)), x1, y - 0.016f, z1, Fx.a(0.95f * a, shade(c1, 1.2f)), x1, y + 0.016f, z1, Fx.a(0.95f * a, shade(c1, 1.2f)), x0, y + 0.016f, z0, Fx.a(0.95f * a, shade(c0, 1.2f)));
            fx.four(true, x0, y - 0.07f, z0, Fx.a(0f, c0), x1, y - 0.07f, z1, Fx.a(0f, c1), x1, y, z1, Fx.a(0.6f * a, c1), x0, y, z0, Fx.a(0.6f * a, c0));
            fx.four(true, x0, y, z0, Fx.a(0.6f * a, c0), x1, y, z1, Fx.a(0.6f * a, c1), x1, y + 0.07f, z1, Fx.a(0f, c1), x0, y + 0.07f, z0, Fx.a(0f, c0));
        }
    }

    // ------------------------------------------------------------------ every tick, every frame

    @EventListener
    public void onTick(TickEvent event) {
        var me = this.mc.field_1724;
        class_638 w = this.mc.field_1687;
        if (me == null || w == null) {
            clear();
            return;
        }
        if (w != this.world) {
            clear();
            this.world = w;
        }
        Crosshair.tick(this);
        if (this.rings.getValue()) {
            long now = System.currentTimeMillis();
            if (this.ringWho.getValue() == Who.Me) watch(me, now);
            else for (class_1657 p : w.method_18456()) if (p == me || p.method_5858(me) < 48 * 48) watch(p, now);
            if (this.steps.size() > 200) this.steps.clear();
        }
        class_2338 at = class_2338.method_49637(me.method_23317(), me.method_23318() + 1.0, me.method_23321());
        float sky = w.method_8314(class_1944.field_9284, at) / 15f, block = w.method_8314(class_1944.field_9282, at) / 15f;
        double h = Math.cos((w.method_8532() % 24000L - 6000L) / 24000.0 * Math.PI * 2);
        float sun = (float) Math.max(0.0, Math.min(1.0, h * 2.2 + 0.55));
        this.day += (sun * sky - this.day) * 0.2f;
        this.bright += (Math.max(0.5f, Math.max(sky * (0.34f + 0.66f * sun), block * 0.92f)) - this.bright) * 0.2f;
    }

    /** Tests only. */
    static int shown;

    @EventListener
    public void onRender(Render3DEvent event) {
        Fx.warmUp();
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - this.frame) / 1.0e9f);
        this.frame = now;
        if (this.mc.method_1493()) dt = 0f;
        this.clock += dt;
        if (this.mc.field_1724 == null || this.mc.field_1687 == null || !Fx.ready() || !HalloweenSky.hasMatrices()) return;
        boolean trailing = this.trail.getValue() && !this.mc.field_1724.method_7325();
        if (!trailing) this.wake.clear();
        boolean hats = worn() != Hat.NONE && !this.heads.isEmpty();
        if (!hats && !trailing && this.ringList.isEmpty() && this.dots.isEmpty() && this.marked == null) return;
        class_243 cam = RenderUtils.getCamera().method_71156();
        Fx.wantWorld = false;
        Fx.wantModels = hats && worn() != Hat.GLOW_CONE;
        this.fx.begin();
        if (hats) {
            class_243 me = this.mc.field_1724.method_30950(event.tickDelta);
            this.fx.scene(me.field_1352 - cam.field_1352, me.field_1351 - cam.field_1351, me.field_1350 - cam.field_1350, 0f, this.bright, this.day);
            this.fx.land = 0x7A6A50;
            hats(dt);
        }
        drawRings(dt, cam);
        if (trailing) drawTrail(cam, event.tickDelta);
        drawTarget(dt, cam, event.tickDelta);
        if (!this.dots.isEmpty()) drawDots(dt, cam);
        this.fx.end();
        shown = this.fx.quads;
    }
}
