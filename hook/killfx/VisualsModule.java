package hook.killfx;

import hook.event.EventListener;
import hook.event.events.Render3DEvent;
import hook.event.events.TickEvent;
import hook.killfx.look.Attach;
import hook.killfx.look.Builder;
import hook.killfx.look.Cosmetic;
import hook.killfx.look.aura.AuraParams;
import hook.killfx.look.aura.AuraReact;
import hook.killfx.look.aura.CircleParams;
import hook.killfx.look.aura.ElementParams;
import hook.killfx.look.aura.ElementStyle;
import hook.killfx.look.aura.EnergySphere;
import hook.killfx.look.aura.LightningArcs;
import hook.killfx.look.aura.LightningParams;
import hook.killfx.look.aura.OrbitStyle;
import hook.killfx.look.aura.RuneCircle;
import hook.killfx.look.aura.SphereParams;
import hook.killfx.look.fx.HitFx;
import hook.killfx.look.fx.TotemFx;
import hook.killfx.look.fx.TrailFx;
import hook.killfx.look.fx.VertexSink;
import hook.killfx.look.hats.ChinaHatCosmetic;
import hook.killfx.look.hats.HatParams;
import hook.killfx.look.hats.HatStyle;
import hook.killfx.look.target.TargetParams;
import hook.killfx.look.target.TargetStyle;
import hook.killfx.look.wings.WingBuilder;
import hook.killfx.look.wings.WingStyle;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.RgbSetting;
import hook.module.setting.Setting;
import hook.module.setting.SettingVisibility;
import hook.utils.EncryptedString;
import hook.utils.RenderUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.class_10055;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_4050;
import net.minecraft.class_4587;
import net.minecraft.class_5498;
import net.minecraft.class_591;
import net.minecraft.class_638;
import org.joml.Matrix4f;

/** Wings, headwear, auras, target markers, jump circles, totem pops, trails and hit effects. Only you see them. */
public final class VisualsModule extends Module {
    // the order inside each list is saved in configs: add new ones only at the end
    public enum Wing { NONE, ANGEL, DRAGON, BUTTERFLY, PHOENIX, CRYSTAL, CYBER, FAIRY }

    public enum Head { NONE, CONE_HAT, CAT_EARS, FOX_EARS, BUNNY_EARS, BEAR_EARS, DEMON_HORNS, STAG_ANTLERS, REINDEER_ANTLERS, UNICORN_HORN, VIKING_HORNS, CLASSIC_RING, DOUBLE_RING, THORN_HALO, ORBITING_ORBS, RUNIC_HALO,
        ROYAL_CROWN, SPIKED_CROWN, LAUREL_WREATH, TIARA, FLAME_CROWN, ICE_CROWN, FLOATING_CROWN }

    public enum Aura { NONE, SHARDS, SWORDS, ORBS, RUNES, RINGS, ENERGY_SPHERE, LIGHTNING, RUNE_CIRCLE, FLAME, FROST, VOID, SAKURA, STORM }

    public enum Mark { NONE, CORNER_BRACKETS, HEX_SHIELD, ROTATING_DIAMOND, LOCK_ON, ORBITING_TRIANGLES, SPINNING_RING, LIGHT_PILLAR, HOLOGRAM_SCAN, SOUL_FLAME }

    public enum Jump { NONE, RIPPLE, SHOCKWAVE, RUNE, BLOOM, CORONA, VORTEX, SPECTRUM }

    public enum Totem { NONE, ASCENSION, SHOCKWAVE, HALO_BURST, RUNE_CIRCLE, SUPERNOVA, SOUL_SPIRAL }

    public enum Trail { NONE, SMOKE, WIND, EMBERS, FROST, STARDUST, WISPS, FOOTPRINTS }

    public enum Hit { NONE, SLASH, CROSS_SLASH, IMPACT_STAR, SHOCKWAVE, SHATTER, THUNDER, INK_SPLASH, CRIT_BURST }

    public enum Wearer { Me, Friends, Everyone }

    /** The parts of the settings page. */
    public enum Part { Wings, Headwear, Aura, Trail, Jump, Hit, Target, Totem }

    private static VisualsModule instance;

    private final ModeSetting<Part> part = new ModeSetting<>(EncryptedString.of("Show Styles For"), Part.Wings, Part.class);
    public final ModeSetting<Wing> wings = new ModeSetting<>(EncryptedString.of("Wings"), Wing.NONE, Wing.class);
    public final ModeSetting<Head> headwear = new ModeSetting<>(EncryptedString.of("Headwear"), Head.NONE, Head.class);
    public final ModeSetting<Aura> aura = new ModeSetting<>(EncryptedString.of("Aura"), Aura.NONE, Aura.class);
    public final ModeSetting<Trail> trail = new ModeSetting<>(EncryptedString.of("Trail Style"), Trail.NONE, Trail.class);
    public final ModeSetting<Jump> jump = new ModeSetting<>(EncryptedString.of("Jump Circle"), Jump.RIPPLE, Jump.class);
    public final ModeSetting<Hit> hit = new ModeSetting<>(EncryptedString.of("Hit Effect"), Hit.IMPACT_STAR, Hit.class);
    public final ModeSetting<Mark> mark = new ModeSetting<>(EncryptedString.of("Target Marker"), Mark.CORNER_BRACKETS, Mark.class);
    public final ModeSetting<Totem> totem = new ModeSetting<>(EncryptedString.of("Totem Pop"), Totem.ASCENSION, Totem.class);

    private final NumberSetting wingSize = size("Wing Size"), headSize = size("Headwear Size"), auraSize = size("Aura Size"), jumpSize = size("Circle Size"), hitSize = size("Hit Size"), totemSize = size("Totem Size");
    private final NumberSetting flap = new NumberSetting(EncryptedString.of("Flap Speed"), 0.0, 3.0, 1.0, 0.1);
    private final BooleanSetting auraFirst = new BooleanSetting(EncryptedString.of("Aura In First Person"), false);
    private final NumberSetting trailTime = new NumberSetting(EncryptedString.of("Trail Time"), 0.3, 3.0, 1.0, 0.1), trailAmount = new NumberSetting(EncryptedString.of("Trail Amount"), 0.3, 2.0, 1.0, 0.1);
    private final BooleanSetting landing = new BooleanSetting(EncryptedString.of("Also On Landing"), true), onlyCrits = new BooleanSetting(EncryptedString.of("Only Critical Hits"), false);
    private final ModeSetting<Wearer> wearer = new ModeSetting<>(EncryptedString.of("Who Gets It"), Wearer.Me, Wearer.class);

    private final BooleanSetting natural = new BooleanSetting(EncryptedString.of("Natural Colors"), true), rainbow = new BooleanSetting(EncryptedString.of("Rainbow"), false);
    private final RgbSetting first = new RgbSetting(EncryptedString.of("Main Color"), 0xFF8F7BFF), second = new RgbSetting(EncryptedString.of("Second Color"), 0xFF38D6FF);
    private final NumberSetting opacity = new NumberSetting(EncryptedString.of("Opacity"), 20.0, 100.0, 100.0, 5.0);

    private final LookFx fx = new LookFx();
    private class_638 world;
    private long frame;
    private double clock;

    private static NumberSetting size(String name) {
        return new NumberSetting(EncryptedString.of(name), 0.5, 2.0, 1.0, 0.1);
    }

    public VisualsModule() {
        super(EncryptedString.of("Visuals"), EncryptedString.of("Wings, headwear, auras, trails, jump circles and hit effects"), -1, Category.VISUALS);
        this.addSettings(this.part, this.wings, this.wingSize, this.flap, this.headwear, this.headSize, this.aura, this.auraSize, this.auraFirst, this.trail, this.trailTime, this.trailAmount,
            this.jump, this.jumpSize, this.landing, this.hit, this.hitSize, this.onlyCrits, this.mark, this.totem, this.totemSize, this.wearer, this.natural, this.rainbow, this.first, this.second, this.opacity);
        show(this.wings, this.wingSize, this.flap);
        show(this.headwear, this.headSize);
        show(this.aura, this.auraSize, this.auraFirst);
        show(this.trail, this.trailTime, this.trailAmount);
        show(this.jump, this.jumpSize, this.landing);
        show(this.hit, this.hitSize, this.onlyCrits);
        show(this.totem, this.totemSize);
        for (Setting s : new Setting[]{this.first, this.second}) SettingVisibility.set(s, () -> !this.rainbow.getValue());
        instance = this;
    }

    private static void show(ModeSetting<?> when, Setting... what) {
        for (Setting s : what) SettingVisibility.set(s, () -> when.getModeIndex() > 0);
    }

    /** The style list a part of the page shows. */
    private ModeSetting<?> styles(Part p) {
        return switch (p) {
            case Wings -> this.wings;
            case Headwear -> this.headwear;
            case Aura -> this.aura;
            case Trail -> this.trail;
            case Jump -> this.jump;
            case Hit -> this.hit;
            case Target -> this.mark;
            case Totem -> this.totem;
        };
    }

    /** The settings page: one part at a time, then what counts for all of them. */
    public List<Object> page() {
        List<Object> out = new ArrayList<>();
        Part p = (Part) this.part.getValue();
        out.add("Styles");
        out.add(this.part);
        out.add(styles(p));
        Setting[] own = switch (p) {
            case Wings -> new Setting[]{this.wingSize, this.flap, this.wearer};
            case Headwear -> new Setting[]{this.headSize, this.wearer};
            case Aura -> new Setting[]{this.auraSize, this.auraFirst, this.wearer};
            case Trail -> new Setting[]{this.trailTime, this.trailAmount, this.wearer};
            case Jump -> new Setting[]{this.jumpSize, this.landing, this.wearer};
            case Hit -> new Setting[]{this.hitSize, this.onlyCrits};
            case Target -> new Setting[0];
            case Totem -> new Setting[]{this.totemSize};
        };
        if (own.length > 0 && styles(p).getModeIndex() > 0) {
            out.add(p == Part.Hit ? "Hit Effect" : p == Part.Jump ? "Jump Circle" : p == Part.Totem ? "Totem Pop" : p.name());
            for (Setting s : own) if (SettingVisibility.visible(s)) out.add(s);
        }
        out.add("Colors");
        for (Setting s : new Setting[]{this.natural, this.rainbow, this.first, this.second, this.opacity}) if (SettingVisibility.visible(s)) out.add(s);
        Set<Setting> known = new HashSet<>(List.of(this.part, this.wearer, this.wingSize, this.flap, this.headSize, this.auraSize, this.auraFirst, this.trailTime, this.trailAmount, this.jumpSize, this.landing, this.hitSize,
            this.onlyCrits, this.totemSize, this.natural, this.rainbow, this.first, this.second, this.opacity));
        for (Part q : Part.values()) known.add(styles(q));
        out.add("Key");
        for (Setting s : this.getSettings()) if (!known.contains(s) && SettingVisibility.visible(s)) out.add(s);
        return out;
    }

    /** True when this setting is a list of styles that has a picture for each. */
    public boolean pictured(Object s) {
        for (Part p : Part.values()) if (styles(p) == s) return true;
        return false;
    }

    /** Name of the picture of a style: part and name in small letters. */
    public String picture(ModeSetting<?> list, int index) {
        for (Part p : Part.values()) if (styles(p) == list) return "look/" + p.name().toLowerCase(java.util.Locale.ROOT) + "_" + String.valueOf(list.getPossibleValues().get(index)).toLowerCase(java.util.Locale.ROOT) + ".jpg";
        return "";
    }

    /** A click on a style: takes it, or takes it off when it is on already. */
    public void pick(ModeSetting<?> list, int index) {
        list.setModeIndex(this.isEnabled() && list.getModeIndex() == index ? 0 : index);
        if (list.getModeIndex() > 0) picked(list);
    }

    /** Somebody picks something on the settings page: then it has to be seen, so the module goes on. */
    public static void picked(Setting s) {
        VisualsModule v = instance;
        if (v == null || v.isEnabled() || !v.getSettings().contains(s)) return;
        v.toggle();
    }

    public static VisualsModule get() {
        return instance;
    }

    private static boolean on() {
        return instance != null && instance.isEnabled();
    }

    @Override
    public void onDisable() {
        clear();
        super.onDisable();
    }

    private void clear() {
        this.mounts.clear();
        this.moves.clear();
        this.steps.clear();
        this.circles.clear();
        this.pops.clear();
        this.hits.clear();
        this.emitters.clear();
        this.trails.clear();
        this.marked = null;
        this.markFade = 0f;
    }

    // ------------------------------------------------------------------ colours

    private int main() {
        return this.rainbow.getValue() ? Fx.hue((float) (this.clock * 0.12 % 1.0), 0.62f, 1f) & 0xFFFFFF : this.first.getArgb() & 0xFFFFFF;
    }

    private int other() {
        return this.rainbow.getValue() ? Fx.hue((float) ((this.clock * 0.12 + 0.28) % 1.0), 0.62f, 1f) & 0xFFFFFF : this.second.getArgb() & 0xFFFFFF;
    }

    private boolean own() {
        return this.natural.getValue() && !this.rainbow.getValue();
    }

    private static float[] rgb(int c) {
        return new float[]{(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f};
    }

    private float strength() {
        return (float) this.opacity.getValue() / 100f;
    }

    // ------------------------------------------------------------------ where heads and backs are

    /** True while the players of the world are being drawn (not the one in the inventory). */
    private static boolean collecting;

    /** Where things sit on a player that was drawn this frame: head and back in camera space, back is null for 3D characters. */
    private record Mount(Matrix4f head, Matrix4f back, int id, boolean helmet, float fit) {
    }

    private final List<Mount> mounts = new ArrayList<>();

    public static void collect(boolean start) {
        collecting = start;
        if (start && instance != null) instance.mounts.clear();
    }

    /** True when this player gets wings or something on the head. */
    public static boolean wears(class_10055 state) {
        VisualsModule v = instance;
        if (!collecting || v == null || !v.isEnabled() || v.wings.getModeIndex() <= 0 && v.headwear.getModeIndex() <= 0 || state.field_53333 || v.mc.field_1687 == null || v.mounts.size() >= 60) return false;
        return v.mc.field_1687.method_8469(state.field_53528) instanceof class_1657 who && v.wants(who);
    }

    private boolean wants(class_1657 who) {
        return who == this.mc.field_1724 || this.wearer.getValue() == Wearer.Everyone || this.wearer.getValue() == Wearer.Friends && hook.manager.Friends.is(who);
    }

    /** The same for somebody who wears a 3D character: the middle of the top of its head, y up, one block is one unit. */
    public static void head(class_10055 state, Matrix4f top, float fit) {
        instance.mounts.add(new Mount(top, null, state.field_53528, false, fit));
    }

    /** A player gets drawn: remembers where head and back are. */
    public static void head(class_10055 state, class_591 model, class_4587 matrices) {
        VisualsModule v = instance;
        if (!wears(state)) return;
        class_1657 who = (class_1657) v.mc.field_1687.method_8469(state.field_53528);
        model.method_62110(state);
        matrices.method_22903();
        model.method_63512().method_22703(matrices);
        matrices.method_22903();
        model.field_3391.method_22703(matrices);
        Matrix4f back = new Matrix4f(matrices.method_23760().method_23761());
        matrices.method_22909();
        model.field_3398.method_22703(matrices);
        Matrix4f head = new Matrix4f(matrices.method_23760().method_23761()).translate(0f, -0.5f, 0f).scale(1f, -1f, -1f);
        matrices.method_22909();
        v.mounts.add(new Mount(head, back, state.field_53528, !who.method_6118(class_1304.field_6169).method_7960(), 0f));
    }

    /** The place of a matrix with y up and z to the front as a frame, without its size. */
    private static Attach.Frame frame(Matrix4f m) {
        double l = Math.max(1e-5, Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02()));
        return new Attach.Frame(m.m30(), m.m31(), m.m32(), -m.m00() / l, -m.m01() / l, -m.m02() / l, m.m10() / l, m.m11() / l, m.m12() / l, m.m20() / l, m.m21() / l, m.m22() / l);
    }

    private static double length(Matrix4f m) {
        return Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02());
    }

    private static Attach.Subject subject(class_1657 p, float tick, class_243 cam) {
        class_243 at = p.method_30950(tick);
        class_4050 pose = p.method_18376();
        return new Attach.Subject(at.field_1352 - cam.field_1352, at.field_1351 - cam.field_1351, at.field_1350 - cam.field_1350, p.field_6220 + (p.field_6283 - p.field_6220) * tick, p.method_5705(tick), p.method_5695(tick), p.method_17682(),
            pose == class_4050.field_18081, pose == class_4050.field_18079, pose == class_4050.field_18077, 1.0);
    }

    // ------------------------------------------------------------------ headwear and wings

    private void headwear(Mount m, float a) {
        int style = this.headwear.getModeIndex();
        if (m.fit == 0f && this.mc.field_1687.method_8469(m.id) == null) return;
        double size = this.headSize.getValue() * (m.fit > 0f ? m.fit : length(m.head) / 0.9375) * (m.helmet ? 1.14 : 1.03);
        Builder b = new Builder(this.fx, main(), other(), a, this.clock, true);
        b.view = new double[3];
        b.frame(frame(m.head).shifted(0, m.helmet ? 0.05 : 0.004, 0), size);
        if (style == 1) {
            int[] ring = this.rainbow.getValue() ? new int[6] : new int[]{main() | 0xFF000000, other() | 0xFF000000, main() | 0xFF000000, other() | 0xFF000000};
            if (this.rainbow.getValue()) for (int i = 0; i < 6; i++) ring[i] = Fx.hue(i / 6f, 0.62f, 1f) | 0xFF000000;
            new ChinaHatCosmetic(new HatParams(ring, 0.95 * a, 0.45 * a, -0.2, 0.15, m.helmet, true)).build(b);
        } else HatStyle.values()[style - 2].create(new HatParams(new int[]{main() | 0xFF000000}, 1.0, 0.4, -0.2, 0.15, m.helmet, true)).build(b);
    }

    /** How somebody's wings and aura move right now. */
    private static final class Motion {
        double amp, phase, energy, turns, clock, x, z;
        boolean seen;
    }

    private final Map<Integer, Motion> moves = new HashMap<>();

    private void wings(Mount m, float a, float dt, float tick, class_243 cam) {
        if (!(this.mc.field_1687.method_8469(m.id) instanceof class_1657 p)) return;
        Motion w = this.moves.computeIfAbsent(p.method_5628(), k -> new Motion());
        double moved = Math.hypot(p.method_23317() - p.field_6014, p.method_23321() - p.field_5969), speed = this.flap.getValue(), amp, freq;
        boolean glide = p.method_18376() == class_4050.field_18077, swim = p.method_18376() == class_4050.field_18079, air = !p.method_24828();
        if (glide) {
            amp = 0.12 + Math.min(moved, 0.5) * 0.15;
            freq = 0.4 + Math.min(moved, 0.5) * 1.2;
        } else if (swim) {
            amp = 0.2 + Math.min(moved, 0.3) * 0.25;
            freq = 1.0 + Math.min(moved, 0.3) * 2.0;
        } else {
            amp = air ? 0.36 : 0.05 + Math.min(moved, 0.3) * 0.35;
            freq = air ? 2.3 : 0.7 + Math.min(moved, 0.3) * 3.0;
        }
        w.amp += (amp - w.amp) * Math.min(1.0, dt * 6.0);
        w.phase = (w.phase + dt * freq * speed * Math.PI * 2) % (Math.PI * 2000);
        double wave = speed <= 0.0 ? 0.0 : Math.sin(w.phase), roll = 0.1 + w.amp * wave, fold = Math.max(0.0, 0.18 - w.amp * 0.35 * (0.5 + 0.5 * wave));
        if (glide) {
            fold = Math.max(fold, 0.05);
            roll *= 0.6;
        }
        Attach.Frame at;
        double size = this.wingSize.getValue();
        if (m.back != null) {
            Matrix4f b = new Matrix4f(m.back).translate(0f, 0.3f, 0.155f).scale(1f, -1f, -1f);
            at = frame(b);
            size *= length(b) / 0.9375;
        } else at = Attach.BACK.frame(subject(p, tick, cam)).shifted(0, 0, -0.06);
        // the wings are built standing upright and then turned with the body
        double rx = at.rx, rz = at.rz, l = Math.hypot(rx, rz);
        if (l < 1e-4) {
            rx = -at.fz;
            rz = at.fx;
            l = Math.max(1e-6, Math.hypot(rx, rz));
        }
        rx /= l;
        rz /= l;
        double fx = rz, fz = -rx;
        double[] base = {at.ox, at.oy, at.oz};
        double[][] real = {{at.rx, at.ux, at.fx}, {at.ry, at.uy, at.fy}, {at.rz, at.uz, at.fz}}, up = {{rx, 0, rz}, {0, 1, 0}, {fx, 0, fz}};
        float[] turn = new float[9];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) turn[i * 3 + j] = (float) (real[i][0] * up[0][j] + real[i][1] * up[1][j] + real[i][2] * up[2][j]);
        this.fx.tilt(turn, base);
        WingStyle style = WingStyle.values()[this.wings.getModeIndex() - 1];
        WingBuilder b = new WingBuilder(this.fx, main(), other(), a, this.clock, true);
        for (int side = 0; side < 2; side++) {
            double s = side == 0 ? -1 : 1;
            b.frame(base, s * rx, s * rz, fx, fz, size * style.unit, roll, fold, side);
            style.build(b);
        }
        this.fx.tilt(null, null);
    }

    // ------------------------------------------------------------------ aura

    private void aura(class_1657 p, float a, float dt, float tick, class_243 cam) {
        Motion w = this.moves.computeIfAbsent(p.method_5628(), k -> new Motion());
        class_243 at = p.method_30950(tick);
        if (w.seen && dt > 0f) {
            double d = Math.hypot(at.field_1352 - w.x, at.field_1350 - w.z);
            if (d < 10) w.energy = AuraReact.follow(w.energy, AuraReact.energyFor(d / dt), dt);
        }
        w.seen = true;
        w.x = at.field_1352;
        w.z = at.field_1350;
        AuraReact.Reaction r = AuraReact.at(w.energy, 1.0);
        w.turns = (w.turns + dt * 0.25 * r.turn()) % 1000.0;
        w.clock = (w.clock + dt * r.clock()) % 3600.0;
        Aura kind = (Aura) this.aura.getValue();
        int c1 = main(), c2 = other();
        ElementStyle element = switch (kind) {
            case FLAME -> ElementStyle.FLAME;
            case FROST -> ElementStyle.FROST;
            case VOID -> ElementStyle.VOID;
            case SAKURA -> ElementStyle.SAKURA;
            case STORM -> ElementStyle.STORM;
            default -> null;
        };
        if (element != null && own()) {
            c1 = element.natural1;
            c2 = element.natural2;
        }
        Attach.Subject who = subject(p, tick, cam);
        Builder b = new Builder(this.fx, c1, c2, a, w.clock, true);
        b.view = new double[3];
        b.frame((element != null || kind == Aura.RUNE_CIRCLE ? Attach.FEET : Attach.CENTER).frame(who), this.auraSize.getValue());
        Cosmetic look = element != null ? element.create(new ElementParams(r.radius(), p.method_17682())) : switch (kind) {
            case SHARDS, SWORDS, ORBS, RUNES, RINGS -> OrbitStyle.values()[kind.ordinal() - 1].create(new AuraParams(5, r.radius(), w.turns, 0.25));
            case ENERGY_SPHERE -> new EnergySphere(new SphereParams(1.2, 3, List.of()));
            case LIGHTNING -> new LightningArcs(new LightningParams(6, 1.2 * r.reach(), 20.0, 600));
            default -> new RuneCircle(new CircleParams(1.5 * r.radius(), w.turns));
        };
        look.build(b);
    }

    // ------------------------------------------------------------------ jump circles

    private record Circle(double x, double y, double z, double at, float seed, float size) {
    }

    private final List<Circle> circles = new ArrayList<>();
    private int circleCount;

    /** What a player did on the last tick: on the ground, ticks in the air, highest point, last place. */
    private static final class Step {
        boolean ground = true;
        int air;
        double top, x, y, z;
        long seen;
    }

    private final Map<Integer, Step> steps = new HashMap<>();

    private void circle(double x, double y, double z, float size) {
        if (this.circles.size() > 40) this.circles.remove(0);
        this.circles.add(new Circle(x, y, z, this.clock, this.circleCount++ * 0.6180339f % 1f, size));
    }

    private void watch(class_1657 who, long now) {
        Step s = this.steps.get(who.method_5628());
        double x = who.method_23317(), y = who.method_23318(), z = who.method_23321();
        boolean ground = who.method_24828(), free = who.method_5799() || who.method_5765() || who.method_7325() || who.method_6128() || who.method_6101() || who.method_31549().field_7479 || who.method_5767();
        if (s == null || free || Math.abs(x - s.x) + Math.abs(z - s.z) > 8 || now - s.seen > 1000L) {
            if (s == null) this.steps.put(who.method_5628(), s = new Step());
            s.air = 0;
            s.top = y;
            if (free) ground = true;
        } else {
            if (s.ground && !ground && y - s.y > 0.15) circle(s.x, s.y, s.z, 1f);
            if (!ground) {
                s.air++;
                s.top = Math.max(s.top, y);
            } else {
                if (!s.ground && s.air > 3 && s.top - y > 0.3 && this.landing.getValue()) circle(x, y, z, 1f + 0.8f * (float) Math.min(1.0, (s.top - y) / 12.0));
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

    private static final double CIRCLE_TIME = 0.9;

    private void drawCircles(class_243 cam, float a) {
        this.circles.removeIf(c -> age(c.at, CIRCLE_TIME) > CIRCLE_TIME);
        VertexSink out = this.fx.effect(LookFx.JUMP);
        float[] c = rgb(main());
        for (Circle q : this.circles) {
            float t = (float) (age(q.at, CIRCLE_TIME) / CIRCLE_TIME), x = (float) (q.x - cam.field_1352), y = (float) (q.y - cam.field_1351) + 0.02f, z = (float) (q.z - cam.field_1350), e = 1.25f, s = 1.5f * e * q.size * (float) this.jumpSize.getValue();
            float[][] k = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};
            for (float[] i : k) out.v(x + i[0] * s, y, z + i[1] * s, i[0] * e, i[1] * e, c[0], c[1], c[2], a, t, q.seed);
        }
    }

    /** Tests only: a fixed place in the life of every effect, 0 to 1. */
    static double hold = -1;

    private double age(double since, double life) {
        return hold >= 0 ? hold * life : this.clock - since;
    }

    // ------------------------------------------------------------------ totem pops

    private record Pop(class_1297 who, double x, double y, double z, float height, double at, float seed) {
    }

    private final List<Pop> pops = new ArrayList<>();

    /** Somebody's totem was used up. */
    public static void onTotem(class_1297 who) {
        VisualsModule v = instance;
        if (!on() || who == null || v.totem.getModeIndex() <= 0) return;
        if (v.pops.size() > 24) v.pops.remove(0);
        v.pops.add(new Pop(who, who.method_23317(), who.method_23318(), who.method_23321(), who.method_17682(), v.clock, (float) Math.random() * 100f));
    }

    private void drawPops(class_243 cam, float a, float tick) {
        int style = this.totem.getModeIndex() - 1;
        float life = TotemFx.LIFE[style];
        this.pops.removeIf(p -> age(p.at, life) > life);
        boolean gold = own(), inside = this.mc.field_1690.method_31044() == class_5498.field_26664;
        for (Pop p : this.pops) {
            class_243 at = p.who.method_5805() && !p.who.method_31481() ? p.who.method_30950(tick) : new class_243(p.x, p.y, p.z);
            TotemFx.build(this.fx.effect(LookFx.TOTEM), style, (float) (at.field_1352 - cam.field_1352), (float) (at.field_1351 - cam.field_1351), (float) (at.field_1350 - cam.field_1350), p.height, (float) age(p.at, life), p.seed,
                (float) this.totemSize.getValue(), rgb(gold ? 0xFFD34D : main()), rgb(gold ? 0x6EE06A : other()), this.fx.right, this.fx.up, a * (inside && p.who == this.mc.field_1724 ? 0.45f : 1f));
        }
    }

    // ------------------------------------------------------------------ hits and the marker around the target

    private record Strike(double x, double y, double z, float[] dir, double at, float seed, boolean crit) {
    }

    private final List<Strike> hits = new ArrayList<>();
    private class_1309 marked;
    private long markedAt;
    private float markFade;
    private double markSince;

    /** You attack something. */
    public static void onAttack(class_1297 target) {
        VisualsModule v = instance;
        if (!on() || !(target instanceof class_1309 who) || v.mc.field_1724 == null) return;
        if (v.marked != who) v.markSince = v.clock;
        v.marked = who;
        v.markedAt = System.currentTimeMillis();
        if (v.hit.getModeIndex() > 0) v.strike(who);
    }

    private void strike(class_1309 who) {
        class_1657 me = this.mc.field_1724;
        boolean crit = me.field_6017 > 0 && !me.method_24828() && !me.method_5799() && !me.method_5765() && !me.method_6101();
        if (this.onlyCrits.getValue() && !crit) return;
        class_243 eye = me.method_33571();
        double x = who.method_23317(), y = who.method_23318() + who.method_17682() * 0.55, z = who.method_23321(), dx = x - eye.field_1352, dy = y - eye.field_1351, dz = z - eye.field_1350, l = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (l < 1e-4) return;
        dx /= l;
        dy /= l;
        dz /= l;
        double half = who.method_17681() * 0.5;
        if (this.hits.size() > 24) this.hits.remove(0);
        this.hits.add(new Strike(x - dx * half, y - dy * half * 0.5, z - dz * half, new float[]{(float) dx, (float) dy, (float) dz}, this.clock, (float) Math.random() * 100f, crit));
    }

    private void drawHits(class_243 cam, float a) {
        int style = this.hit.getModeIndex() - 1;
        float life = HitFx.LIFE[style];
        this.hits.removeIf(h -> age(h.at, life) > life);
        for (Strike h : this.hits) {
            double x = h.x - cam.field_1352, y = h.y - cam.field_1351, z = h.z - cam.field_1350, d = Math.sqrt(x * x + y * y + z * z), near = 1.0 - Math.min(0.35, d * 0.12) / Math.max(1e-4, d);
            HitFx.build(this.fx.effect(LookFx.HIT), style, (float) (x * near), (float) (y * near), (float) (z * near), h.dir, (float) age(h.at, life), h.seed, h.crit, (float) this.hitSize.getValue(), rgb(main()), rgb(other()), this.fx.right, this.fx.up, a);
        }
    }

    private void drawMark(class_243 cam, float a, float dt, float tick) {
        class_1309 who = this.marked;
        boolean alive = !who.method_29504() && !who.method_31481() && System.currentTimeMillis() - this.markedAt < 4000L && who.method_5858(this.mc.field_1724) < 400;
        this.markFade += ((alive ? 1f : 0f) - this.markFade) * Math.min(1f, dt * 8f);
        if (!alive && this.markFade < 0.02f) {
            this.marked = null;
            this.markFade = 0f;
            return;
        }
        TargetStyle style = TargetStyle.values()[this.mark.getModeIndex() - 1];
        int c1 = main(), c2 = other();
        if (style.natural1 != 0 && own()) {
            c1 = style.natural1;
            c2 = style.natural2;
        }
        class_243 at = who.method_30950(tick);
        Builder b = new Builder(this.fx, c1, c2, a * this.markFade, this.clock, true);
        b.view = new double[3];
        b.frame(Attach.CENTER.frame(Attach.Subject.standing(at.field_1352 - cam.field_1352, at.field_1351 - cam.field_1351, at.field_1350 - cam.field_1350, 0.0, who.method_17682())), 1.0);
        style.create(new TargetParams(who.method_17681(), who.method_17682(), this.clock * 0.4 % 1000.0, 0.4, hold >= 0 ? 10 : this.clock - this.markSince)).build(b);
    }

    // ------------------------------------------------------------------ trail

    private static final int[][] TRAIL_COLORS = {{0xB8BCC6, 0x8C93A6}, {0xE8F6FF, 0xA8D8FF}, {0xFF7A1E, 0xFFC94A}, {0xBFF2FF, 0xFFFFFF}, {0xFFE7A8, 0xB9A8FF}, {0x7CFFE8, 0xB07CFF}, {0x5CE1FF, 0xFF5CD1}};
    private final TrailFx trails = new TrailFx();
    private final Map<Integer, TrailFx.Emitter> emitters = new HashMap<>();

    private TrailFx.Params trailParams() {
        return new TrailFx.Params(this.trail.getModeIndex() - 1, this.trailAmount.getValue(), this.trailTime.getValue(), 1.0, 1.0, 1.0);
    }

    private void moveTrails(class_638 w, class_1657 me) {
        TrailFx.Params params = trailParams();
        this.trails.setCap((int) (1600 * this.trailAmount.getValue()));
        int[] own = TRAIL_COLORS[params.style()];
        float[] c1 = rgb(own() ? own[0] : main()), c2 = rgb(own() ? own[1] : other());
        Set<Integer> here = new HashSet<>();
        for (class_1657 p : w.method_18456()) {
            if (p.method_7325() || p.method_5767() || !wants(p) || p.method_5858(me) > 48 * 48) continue;
            here.add(p.method_5628());
            this.trails.move(this.emitters.computeIfAbsent(p.method_5628(), k -> new TrailFx.Emitter()), params, this.clock, p.method_23317(), p.method_23318(), p.method_23321(), p.method_17682(), p.method_24828(), c1, c2);
        }
        this.emitters.keySet().retainAll(here);
        this.trails.prune(this.clock);
    }

    // ------------------------------------------------------------------ every tick, every frame

    @EventListener
    public void onTick(TickEvent event) {
        class_1657 me = this.mc.field_1724;
        class_638 w = this.mc.field_1687;
        if (me == null || w == null) {
            clear();
            return;
        }
        if (w != this.world) {
            clear();
            this.world = w;
        }
        if (this.jump.getModeIndex() > 0) {
            long now = System.currentTimeMillis();
            for (class_1657 p : w.method_18456()) if (wants(p) && p.method_5858(me) < 48 * 48) watch(p, now);
            if (this.steps.size() > 200) this.steps.clear();
        }
        if (this.trail.getModeIndex() > 0) moveTrails(w, me);
        else if (!this.trails.particles.isEmpty()) this.trails.clear();
        if (this.moves.size() > 200) this.moves.clear();
    }

    /** Tests only. */
    static int shown;
    static Runnable behind;

    @EventListener
    public void onRender(Render3DEvent event) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - this.frame) / 1.0e9f);
        this.frame = now;
        if (this.mc.method_1493()) dt = 0f;
        this.clock += dt;
        class_1657 me = this.mc.field_1724;
        if (me == null || this.mc.field_1687 == null || !LookFx.ready()) return;
        boolean worn = !this.mounts.isEmpty(), auras = this.aura.getModeIndex() > 0, trailing = this.trail.getModeIndex() > 0 && !this.trails.particles.isEmpty();
        boolean marking = this.marked != null && this.mark.getModeIndex() > 0, jumping = this.jump.getModeIndex() > 0 && !this.circles.isEmpty(), popping = this.totem.getModeIndex() > 0 && !this.pops.isEmpty(), hitting = this.hit.getModeIndex() > 0 && !this.hits.isEmpty();
        if (!worn && !auras && !trailing && !marking && !jumping && !popping && !hitting && behind == null) return;
        class_243 cam = RenderUtils.getCamera().method_71156();
        float a = strength(), tick = event.tickDelta;
        this.fx.begin();
        if (behind != null) behind.run();
        if (worn) for (Mount m : this.mounts) {
            if (this.headwear.getModeIndex() > 0) headwear(m, a);
            if (this.wings.getModeIndex() > 0) wings(m, a, dt, tick, cam);
        }
        if (auras) {
            boolean inside = this.mc.field_1690.method_31044() == class_5498.field_26664 && this.mc.method_1560() == me;
            for (class_1657 p : this.mc.field_1687.method_18456()) {
                if (!wants(p) || p.method_7325() || p.method_5767() || p == me && inside && !this.auraFirst.getValue() || p.method_5858(me) > 48 * 48) continue;
                aura(p, a, dt, tick, cam);
            }
        }
        if (marking) drawMark(cam, a, dt, tick);
        if (jumping) drawCircles(cam, a);
        if (popping) drawPops(cam, a, tick);
        if (trailing) this.trails.emit(TrailFx.worldSink(this.fx.effect(LookFx.TRAIL)), this.clock, new double[]{cam.field_1352, cam.field_1351, cam.field_1350}, this.fx.right, this.fx.up, a * 0.9, 1.0, 1.0);
        if (hitting) drawHits(cam, a);
        this.fx.end((float) (this.clock % 3600.0), Math.max(0, this.jump.getModeIndex() - 1), other());
        shown = this.fx.quads;
    }

    /** Tests only. */
    void testCircle(double x, double y, double z) {
        circle(x, y, z, 1f);
    }

    /** Tests only. */
    void testClear() {
        clear();
    }

    /** Tests only. */
    LookFx fx() {
        return this.fx;
    }
}
