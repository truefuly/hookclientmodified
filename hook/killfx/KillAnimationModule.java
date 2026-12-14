package hook.killfx;

import hook.event.EventListener;
import hook.event.events.PacketReceiveEvent;
import hook.event.events.Render3DEvent;
import hook.event.events.TickEvent;
import hook.halloween.HalloweenSky;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BindSetting;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.utils.EncryptedString;
import hook.utils.RenderUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_243;
import net.minecraft.class_2663;
import net.minecraft.class_310;
import net.minecraft.class_3675;
import net.minecraft.class_638;
import net.minecraft.class_7439;
import net.minecraft.class_8143;

/** Plays a little animated scene with the person you just killed. Only you see it. */
public final class KillAnimationModule extends Module {
    public enum Order { Random, InTurn }

    public enum Kills { Mine, Everyone }

    public enum Detail { Low, Medium, High }

    private static KillAnimationModule instance;
    private static final long MEMORY = 15000L;
    private static final int MAX_SCENES = 3;

    /** One effect: its switch, its picture in the menu and what starts it. */
    public record Effect(BooleanSetting on, String picture, boolean big, java.util.function.Function<Scene.Place, Scene> make) {
    }

    private static Effect effect(String name, String picture, boolean big, java.util.function.Function<Scene.Place, Scene> make) {
        return new Effect(new BooleanSetting(EncryptedString.of(name), false), picture, big, make);
    }

    /** The big ones are little stories of about six seconds, the simple ones are over in two or three. */
    private final Effect[] effects = {
        effect("UFO Abduction", "ufo", true, UfoScene::new),
        effect("Kung Fu Finisher", "kungfu", true, KungFuScene::new),
        effect("Moon Rocket", "rocket", true, RocketScene::new),
        effect("Pinata Smash", "pinata", true, PinataScene::new),
        effect("Brick Break", "bricks", false, Quick.Bricks::new),
        effect("Glass Shatter", "glass", false, Quick.Glass::new),
        effect("Gravestone", "grave", false, Quick.Grave::new),
        effect("Stardust", "stardust", false, Quick.Stardust::new),
        effect("Black Hole", "hole", false, Quick.Hole::new),
        effect("Lightning Strike", "thunder", false, Quick.Thunder::new)};
    private final ModeSetting<Order> order = new ModeSetting<Order>(EncryptedString.of("Order"), Order.Random, Order.class);
    private final ModeSetting<Kills> kills = new ModeSetting<Kills>(EncryptedString.of("Whose Kills"), Kills.Mine, Kills.class);
    private final BooleanSetting mobs = new BooleanSetting(EncryptedString.of("Mobs Too"), false);
    private final NumberSetting volume = new NumberSetting(EncryptedString.of("Volume"), 0.0, 100.0, 80.0, 5.0);
    /** Only for tests: how it looks without the detailed models. */
    private static final boolean PLAIN = Boolean.getBoolean("hook.killfx.plain");
    private final ModeSetting<Detail> detail = new ModeSetting<Detail>(EncryptedString.of("Detail"), Detail.High, Detail.class);
    private final BooleanSetting hideBody = new BooleanSetting(EncryptedString.of("Hide Dead Body"), true);
    private final BooleanSetting shake = new BooleanSetting(EncryptedString.of("Camera Shake"), true);
    private final BindSetting preview = new BindSetting(EncryptedString.of("Preview Key"), -1, false);

    private final Fx fx = new Fx();
    private final List<Scene> scenes = new ArrayList<>();
    private final Random rnd = new Random();
    private int last = -1;
    private long frame;
    private class_638 world;
    private boolean previewDown;

    /** Who was hurt lately: entity id -> who did it and when. */
    private record Hurt(int by, long when) {
    }

    private final Map<Integer, Hurt> hurt = new HashMap<>();
    /** Deaths that already got their scene, so one death never counts twice. */
    private final Map<Integer, Long> done = new HashMap<>();
    /** Bodies that stay hidden while their scene plays. */
    private final Map<Integer, Long> hidden = new HashMap<>();
    private final ConcurrentLinkedQueue<Object> packets = new ConcurrentLinkedQueue<>();

    public KillAnimationModule() {
        super(EncryptedString.of("Kill Animation"), EncryptedString.of("Plays a cool animation where a player you killed was standing"), -1, Category.VISUALS);
        for (Effect e : this.effects) this.addSettings(e.on);
        this.addSettings(this.order, this.kills, this.mobs, this.volume, this.detail, this.shake, this.hideBody, this.preview);
        this.moreSettings(this.detail, this.shake, this.hideBody);
        instance = this;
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
        for (Scene s : scenes) s.over = true;
        scenes.clear();
        hurt.clear();
        done.clear();
        hidden.clear();
        packets.clear();
    }

    // ------------------------------------------------------------------ who died

    /** The local player attacks an entity. */
    public static void onAttack(class_1297 target) {
        KillAnimationModule m = instance;
        if (m == null || !m.isEnabled() || m.mc.field_1724 == null || !(target instanceof class_1309)) return;
        m.hurt.put(target.method_5628(), new Hurt(m.mc.field_1724.method_5628(), System.currentTimeMillis()));
    }

    /** True while the scene of this dead body plays. */
    public static boolean hides(class_1297 entity) {
        KillAnimationModule m = instance;
        if (m == null || m.hidden.isEmpty() || !(entity instanceof class_1309 who) || !who.method_29504()) return false;
        Long until = m.hidden.get(entity.method_5628());
        return until != null && until > System.currentTimeMillis();
    }

    @EventListener
    public void onPacket(PacketReceiveEvent event) {
        // network thread: only collect
        if (event.packet instanceof class_8143 || event.packet instanceof class_2663 e && e.method_11470() == 3 || event.packet instanceof class_7439 c && !c.comp_906()) this.packets.add(event.packet);
    }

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
        long now = System.currentTimeMillis();
        Object p;
        while ((p = this.packets.poll()) != null) {
            if (p instanceof class_8143 d) {
                if (d.comp_1269() != d.comp_1267() && w.method_8469(d.comp_1269()) instanceof class_1309) this.hurt.put(d.comp_1267(), new Hurt(d.comp_1269(), now));
            } else if (p instanceof class_2663 e) {
                if (e.method_11469(w) instanceof class_1309 who) died(who, now);
            } else if (p instanceof class_7439 c) chat(c.comp_763().getString(), now);
        }
        for (Iterator<Map.Entry<Integer, Hurt>> it = this.hurt.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Hurt> e = it.next();
            if (now - e.getValue().when > MEMORY) it.remove();
            else if (w.method_8469(e.getKey()) instanceof class_1309 who && who.method_29504() && !this.done.containsKey(e.getKey())) {
                died(who, now);
                break;
            }
        }
        this.done.values().removeIf(t -> t < now);
        this.hidden.values().removeIf(t -> t < now);

        int key = this.preview.getValue();
        boolean down = key > 0 && this.mc.field_1755 == null && class_3675.method_15987(this.mc.method_22683(), key);
        if (down && !this.previewDown) showcase();
        this.previewDown = down;
    }

    private void died(class_1309 who, long now) {
        var me = this.mc.field_1724;
        if (who == me || this.done.containsKey(who.method_5628())) return;
        if (!(who instanceof class_1657) && !this.mobs.getValue()) return;
        Hurt h = this.hurt.get(who.method_5628());
        boolean mine = h != null && h.by == me.method_5628() && now - h.when < MEMORY;
        if (!mine && this.kills.getValue() == Kills.Mine) return;
        class_1297 by = h == null ? null : this.mc.field_1687.method_8469(h.by);
        this.done.put(who.method_5628(), now + 4000L);
        this.hurt.remove(who.method_5628());
        start(next(), who, by instanceof class_1309 k ? k : me, now);
    }

    private static final java.util.regex.Pattern DEATH = java.util.regex.Pattern.compile(
        "slain|killed|kill|shot|blown|blew|died|dead|death|eliminated|defeated|finished|destroyed|murdered|beaten|fell|obliterated|getötet|☠|⚔|✖|✘", java.util.regex.Pattern.CASE_INSENSITIVE);

    /** Servers where nobody really dies (arenas) only write it in the chat: both names and a death word. */
    private void chat(String text, long now) {
        if (text.length() > 200 || this.hurt.isEmpty()) return;
        var me = this.mc.field_1724;
        String low = text.toLowerCase(Locale.ROOT), my = me.method_5477().getString().toLowerCase(Locale.ROOT);
        if (!DEATH.matcher(text).find() || !has(low, my) || low.contains(my + ":") || low.contains("<")) return;
        for (Map.Entry<Integer, Hurt> e : this.hurt.entrySet()) {
            if (e.getValue().by != me.method_5628() || now - e.getValue().when > MEMORY) continue;
            if (!(this.mc.field_1687.method_8469(e.getKey()) instanceof class_1657 who) || who == me) continue;
            String name = who.method_5477().getString().toLowerCase(Locale.ROOT);
            if (name.length() < 3 || !has(low, name) || low.contains(name + ":")) continue;
            died(who, now);
            return;
        }
    }

    private static boolean has(String text, String name) {
        int i = text.indexOf(name);
        while (i >= 0) {
            int end = i + name.length();
            if ((i == 0 || !word(text.charAt(i - 1))) && (end == text.length() || !word(text.charAt(end)))) return true;
            i = text.indexOf(name, i + 1);
        }
        return false;
    }

    private static boolean word(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    // ------------------------------------------------------------------ start a scene

    /** Which of the switched on effects comes next, -1 when all are off. */
    private int next() {
        int on = 0;
        for (Effect e : this.effects) if (e.on.getValue()) on++;
        if (on == 0) return -1;
        int pick = this.last;
        do {
            pick = this.order.getValue() == Order.InTurn ? (pick + 1) % this.effects.length : this.rnd.nextInt(this.effects.length);
        } while (!this.effects[pick].on.getValue() || on > 1 && pick == this.last);
        return this.last = pick;
    }

    private void start(int effect, class_1309 victim, class_1309 killer, long now) {
        if (effect < 0) return;
        double dx = victim.method_23317() - killer.method_23317(), dz = victim.method_23321() - killer.method_23321();
        float yaw = dx * dx + dz * dz < 0.04 ? (float) Math.toRadians(-killer.method_36454()) : (float) Math.atan2(dx, dz);
        play(effect, victim.method_23317(), floor(victim.method_23317(), victim.method_23318(), victim.method_23321()), victim.method_23321(), yaw, Body.of(victim), Body.of(killer));
        if (this.hideBody.getValue()) this.hidden.put(victim.method_5628(), now + 5000L);
    }

    /** Where feet would touch down: people often die in the air. */
    private double floor(double x, double y, double z) {
        for (int i = 0; i < 14; i++) {
            double at = Math.floor(y + 0.01) - i;
            net.minecraft.class_2338 p = net.minecraft.class_2338.method_49637(x, at + 0.001, z);
            net.minecraft.class_265 shape = this.mc.field_1687.method_8320(p).method_26220((net.minecraft.class_1922) this.mc.field_1687, p);
            if (shape.method_1110()) continue;
            double top = at + shape.method_1105(net.minecraft.class_2350.class_2351.field_11052);
            if (top <= y + 0.6) return top;
        }
        return y;
    }

    Scene play(int effect, double x, double y, double z, float yaw, Body victim, Body killer) {
        Scene.Place p = new Scene.Place(x, y, z, yaw, victim, killer);
        Scene s = this.effects[effect].make.apply(p);
        s.detail = this.detail.getValue() == Detail.Low ? 0.4f : this.detail.getValue() == Detail.Medium ? 0.7f : 1f;
        s.volume = (float) (this.volume.getValue() / 100.0);
        if (this.scenes.size() >= MAX_SCENES) this.scenes.remove(0).over = true;
        this.scenes.add(s);
        return s;
    }

    /** Shows the next effect in front of you, with yourself as the victim. */
    private void showcase() {
        var me = this.mc.field_1724;
        int effect = next();
        if (effect < 0) return;
        double a = Math.toRadians(me.method_36454()), x = me.method_23317() - Math.sin(a) * 6, z = me.method_23321() + Math.cos(a) * 6;
        for (Scene s : this.scenes) s.over = true;
        this.scenes.clear();
        play(effect, x, floor(x, me.method_23318() + 1, z), z, (float) -a, Body.of(me), Body.of(me));
    }

    // ------------------------------------------------------------------ every frame

    private float trembling;
    private final float[] tremor = new float[2];

    /** How far the picture is off right now (yaw, pitch in degrees); null when it is still. Your aim does not move. */
    public static float[] shaking() {
        KillAnimationModule m = instance;
        if (m == null || m.scenes.isEmpty() || m.trembling < 0.02f || !m.isEnabled() || !m.shake.getValue()) return null;
        float a = m.trembling * m.trembling * 2.1f;
        double t = System.nanoTime() / 1.0e9;
        m.tremor[0] = a * (float) (Math.sin(t * 71) * 0.6 + Math.sin(t * 113 + 1) * 0.4);
        m.tremor[1] = a * (float) (Math.sin(t * 83 + 2) * 0.6 + Math.sin(t * 127 + 4) * 0.4);
        return m.tremor;
    }

    void testMobs(boolean on) {
        this.mobs.setValue(on);
    }

    /** Tests only: slows everything down. */
    static float testSpeed = 1f;
    static long cost;
    static int frames, quads;

    static KillAnimationModule get() {
        return instance;
    }

    /** All effects, in the order of the menu. */
    public Effect[] effects() {
        return this.effects;
    }

    public static boolean isEffect(Object setting) {
        if (instance != null) for (Effect e : instance.effects) if (e.on == setting) return true;
        return false;
    }

    List<Scene> scenes() {
        return this.scenes;
    }

    Fx fx() {
        return this.fx;
    }

    @EventListener
    public void onRender(Render3DEvent event) {
        Fx.warmUp();
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - this.frame) / 1.0e9f) * testSpeed;
        this.frame = now;
        if (this.scenes.isEmpty() || this.mc.field_1687 == null || !Fx.ready() || !HalloweenSky.hasMatrices()) return;
        long from = System.nanoTime();
        if (this.mc.method_1493()) dt = 0f;
        // even steps, so it looks the same at 30 and at 300 fps
        int steps = Math.max(1, (int) Math.ceil(dt / 0.02f));
        for (int i = this.scenes.size() - 1; i >= 0; i--) {
            boolean alive = true;
            if (dt > 0f) for (int k = 0; k < steps && alive; k++) alive = this.scenes.get(i).tick(dt / steps);
            if (!alive) this.scenes.remove(i);
        }
        class_243 cam = RenderUtils.getCamera().method_71156();
        Fx.wantWorld = Fx.wantModels = this.detail.getValue() != Detail.Low && !PLAIN;
        this.fx.begin();
        this.trembling = 0f;
        for (Scene s : this.scenes) {
            double dx = s.ox - cam.field_1352, dy = s.oy - cam.field_1351, dz = s.oz - cam.field_1350;
            this.trembling = Math.max(this.trembling, s.shaking * (float) Math.max(0.0, 1.0 - Math.sqrt(dx * dx + dy * dy + dz * dz) / 28.0));
            if (dx * dx + dy * dy + dz * dz < 160 * 160) s.render(this.fx, cam.field_1352, cam.field_1351, cam.field_1350);
        }
        this.fx.end();
        cost += System.nanoTime() - from;
        frames++;
        quads = Math.max(quads, this.fx.quads);
    }
}
