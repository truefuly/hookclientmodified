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
import net.minecraft.class_5903;
import net.minecraft.class_5904;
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
    private final BooleanSetting mobs = new BooleanSetting(EncryptedString.of("Mob Kills"), false).setDescription(EncryptedString.of("Every mob has its own quick kill animation, the rarer or harder it is the better"));
    private final BooleanSetting animals = new BooleanSetting(EncryptedString.of("Animals"), true).setDescription(EncryptedString.of("Small and simple ones for cows, sheep, villagers and other peaceful mobs"));
    private final BooleanSetting monsters = new BooleanSetting(EncryptedString.of("Monsters"), true).setDescription(EncryptedString.of("Zombies, creepers, endermen, golems, ravagers and all other fighters"));
    private final BooleanSetting bosses = new BooleanSetting(EncryptedString.of("Bosses"), true).setDescription(EncryptedString.of("Ender Dragon, Wither, Warden and Elder Guardian get a whole finale"));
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

    /** Who was hurt lately: entity id -> who did it and when. Keeps the one who was hurt, the world may not. */
    private static final class Hurt {
        final class_1309 who;
        final int by;
        final long when;
        /** Since when they are gone, and where you stood then. */
        long out;
        double x, z;
        /** When they last lost health, also by falling or burning after your hit. */
        long sore;
        /** You were the one who was moved away: what happens to them later is not your kill. */
        boolean moot;

        Hurt(class_1309 who, int by, long when) {
            this.who = who;
            this.by = by;
            this.when = when;
            this.sore = when;
        }
    }

    private final Map<Integer, Hurt> hurt = new HashMap<>();
    /** Deaths that already got their scene, so one death never counts twice. */
    private final Map<Integer, Long> done = new HashMap<>();
    /** Bodies that stay hidden while their scene plays. */
    private final Map<Integer, Long> hidden = new HashMap<>();
    private final ConcurrentLinkedQueue<Object> packets = new ConcurrentLinkedQueue<>();

    public KillAnimationModule() {
        super(EncryptedString.of("Kill Animation"), EncryptedString.of("Plays a cool animation where a player or mob you killed was standing"), -1, Category.VISUALS);
        for (Effect e : this.effects) this.addSettings(e.on);
        this.addSettings(this.order, this.kills, this.mobs, this.animals, this.monsters, this.bosses, this.volume, this.detail, this.shake, this.hideBody, this.preview);
        this.moreSettings(this.detail, this.shake, this.hideBody);
        for (BooleanSetting b : new BooleanSetting[]{this.animals, this.monsters, this.bosses}) hook.module.setting.SettingVisibility.set(b, this.mobs::getValue);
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
        seen.clear();
        hurtMe = 0L;
        done.clear();
        hidden.clear();
        bodies.clear();
        packets.clear();
    }

    // ------------------------------------------------------------------ who died

    /** The local player attacks an entity. */
    public static void onAttack(class_1297 target) {
        KillAnimationModule m = instance;
        // you hit a wing or the head of the dragon, never the dragon itself
        if (target instanceof net.minecraft.class_1508 part) target = part.field_7007;
        if (m == null || !m.isEnabled() || m.mc.field_1724 == null || !(target instanceof class_1309 who)) return;
        m.hurt.put(target.method_5628(), new Hurt(who, m.mc.field_1724.method_5628(), System.currentTimeMillis()));
    }

    /** True while the scene of this dead body plays. */
    public static boolean hides(class_1297 entity) {
        KillAnimationModule m = instance;
        if (m == null || m.hidden.isEmpty() && m.bodies.isEmpty() || !(entity instanceof class_1309 who)) return false;
        MobKill body = m.bodies.get(entity.method_5628());
        if (!who.method_29504() && (body == null || !body.testing)) return false;
        if (body != null) return body.bodyGone();
        Long until = m.hidden.get(entity.method_5628());
        return until != null && until > System.currentTimeMillis();
    }

    /** The real bodies of dead mobs while their scene plays, and how they are drawn right now. */
    private final Map<Integer, MobKill> bodies = new HashMap<>();
    private static final Map<net.minecraft.class_10042, MobKill> posed = new java.util.WeakHashMap<>();

    /** Render step 1: a dying mob keeps its colours and does not just fall over. */
    public static void bodyState(class_1309 who, net.minecraft.class_10042 state) {
        KillAnimationModule m = instance;
        if (!posed.isEmpty()) posed.remove(state);
        if (m == null || m.bodies.isEmpty()) return;
        MobKill k = m.bodies.get(who.method_5628());
        if (k == null || !who.method_29504() && !k.testing) return;
        state.field_53449 = 0f;
        state.field_53460 = false;
        posed.put(state, k);
    }

    /** Render step 2: its own way to go. */
    public static void bodyPose(net.minecraft.class_10042 state, net.minecraft.class_4587 matrices) {
        if (posed.isEmpty()) return;
        MobKill k = posed.get(state);
        if (k != null && !k.pose(matrices, state.field_53446)) matrices.method_22905(0f, 0f, 0f);
    }

    @EventListener
    public void onPacket(PacketReceiveEvent event) {
        // network thread: only collect
        collect(event.packet);
    }

    private void collect(Object packet) {
        if (packet instanceof net.minecraft.class_8038<?> b) for (Object p : b.method_48324()) collect(p);
        else if (packet instanceof class_5904 || packet instanceof class_5903) this.packets.add(packet);
        else if (packet instanceof class_8143 || packet instanceof class_2663 e && e.method_11470() == 3 || packet instanceof class_7439) this.packets.add(packet);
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
        remember(w, now);
        Object p;
        while ((p = this.packets.poll()) != null) {
            if (p instanceof class_8143 d) {
                if (d.comp_1267() == me.method_5628()) this.hurtMe = now;
                else if (d.comp_1269() < 0) {
                    // a fall, lava and the like: still the fight of the last one who hit them
                    Hurt h = this.hurt.get(d.comp_1267());
                    if (h != null) h.sore = now;
                }
                else if (d.comp_1269() != d.comp_1267() && w.method_8469(d.comp_1269()) instanceof class_1309) {
                    // the one who was hit may already be gone again
                    class_1309 who = w.method_8469(d.comp_1267()) instanceof class_1309 l ? l : this.seen.containsKey(d.comp_1267()) ? this.seen.get(d.comp_1267()).who : null;
                    if (who != null) this.hurt.put(d.comp_1267(), new Hurt(who, d.comp_1269(), now));
                }
            } else if (p instanceof class_2663 e) {
                if (e.method_11469(w) instanceof class_1309 who) died(who, now);
            } else if (p instanceof class_7439 c) chat(c.comp_763().getString(), now);
            else if (p instanceof class_5904 c) chat(c.comp_2281().getString(), now);
            else if (p instanceof class_5903 c) chat(c.comp_2280().getString(), now);
        }
        List<class_1309> gone = new ArrayList<>(0);
        for (Iterator<Map.Entry<Integer, Hurt>> it = this.hurt.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Hurt> e = it.next();
            if (now - e.getValue().when > memory(e.getValue())) it.remove();
            else if (!this.done.containsKey(e.getKey()) && (e.getValue().who.method_29504() || takenAway(e.getKey(), e.getValue(), w, now))) {
                gone.add(e.getValue().who);
            }
        }
        for (class_1309 who : gone) {
            died(who, now);
            this.hurt.remove(who.method_5628());
        }
        this.done.values().removeIf(t -> t < now);
        this.hidden.values().removeIf(t -> t < now);
        // a dead body can still be around for a moment after its scene
        this.bodies.values().removeIf(k -> k.over && now - k.born > 14000L);

        int key = this.preview.getValue();
        boolean down = key > 0 && this.mc.field_1755 == null && class_3675.method_15987(this.mc.method_22683(), key);
        if (down && !this.previewDown) showcase();
        this.previewDown = down;
    }

    /** The dragon first flies back to its portal before it dies, that can take a while. */
    private static long memory(Hurt h) {
        return h.who instanceof net.minecraft.class_1510 ? 90000L : MEMORY;
    }

    /** The switches for mobs, a part of their own on the page. */
    public java.util.List<hook.module.setting.Setting> mobSettings() {
        return java.util.List.of(this.mobs, this.animals, this.monsters, this.bosses);
    }

    private void died(class_1309 who, long now) {
        Hurt h = this.hurt.get(who.method_5628());
        var me = this.mc.field_1724;
        boolean mine = h != null && h.by == me.method_5628() && now - h.when < memory(h);
        died(who, mine, h == null ? null : this.mc.field_1687.method_8469(h.by), now);
    }

    private void died(class_1309 who, boolean mine, class_1297 by, long now) {
        var me = this.mc.field_1724;
        if (who == me || this.done.containsKey(who.method_5628())) return;
        boolean mob = !(who instanceof class_1657);
        if (mob && !wants(MobKill.lookOf(who).rank())) return;
        if (!mine && this.kills.getValue() == Kills.Mine) return;
        this.done.put(who.method_5628(), now + 4000L);
        this.hurt.remove(who.method_5628());
        if (mob) {
            startMob(who, !mine && by instanceof class_1309 k ? k : me, now);
            return;
        }
        Seen s = this.seen.remove(who.method_5628());
        start(next(), who, s == null ? Body.of(who) : s.body, !mine && by instanceof class_1309 k ? k : me, now);
    }

    /** A player near you, remembered for a moment after the server took them away: their last place, skin and armour. */
    private static final class Seen {
        class_1657 who;
        Body body;
        long drawn, last;
    }

    private final Map<Integer, Seen> seen = new HashMap<>();

    private void remember(class_638 w, long now) {
        for (class_1657 p : w.method_18456()) {
            if (p == this.mc.field_1724) continue;
            Seen s = this.seen.computeIfAbsent(p.method_5628(), id -> new Seen());
            s.last = now;
            // the look only matters for people in a fight, and it hardly changes
            if (s.who != p || s.body == null || now - s.drawn > 1000L && this.hurt.containsKey(p.method_5628())) {
                s.who = p;
                s.body = Body.of(p);
                s.drawn = now;
            }
        }
        this.seen.values().removeIf(s -> now - s.last > 4000L);
    }

    /** Whoever falls, burns or drowns this soon after your last hit is your kill, even when they are just taken away. */
    private static final long FIGHT = 3500L;

    /** When somebody hurt you last, and whether you are the one who is out. */
    private long hurtMe;

    /**
     * Arenas take the loser away (or make them a spectator) in the same moment, nobody is ever seen dying. When that
     * happens soon after your hit, it was your kill.
     */
    private boolean takenAway(int id, Hurt h, class_638 w, long now) {
        var me = this.mc.field_1724;
        if (h.by != me.method_5628() || !(h.who instanceof class_1657 who) || !me.method_5805() || me.method_7325()) return false;
        class_1297 there = w.method_8469(id);
        boolean out = there == null || there == who && who.method_7325();
        if (!out) {
            h.out = 0L;
            return false;
        }
        if (h.out == 0L) {
            h.out = now;
            h.x = me.method_23317();
            h.z = me.method_23321();
        }
        double dx = me.method_23317() - h.x, dz = me.method_23321() - h.z;
        if (dx * dx + dz * dz > 12 * 12 && now - h.out < 1500L) h.moot = true;
        if (h.moot || h.out - h.when > FIGHT && h.out - h.sore > 1000L || who.method_5858(me) > 48 * 48) return false;
        // a moment later, in case it was you who was moved
        return now - h.out >= 150L;
    }

    private static final java.util.regex.Pattern DEATH = java.util.regex.Pattern.compile(
        "slain|killed|kill|shot|blown|blew|died|dead|death|eliminated|defeated|finished|destroyed|murdered|beaten|fell|obliterated|smashed|impaled|speared|pummeled|getötet|☠|⚔|✖|✘", java.util.regex.Pattern.CASE_INSENSITIVE);
    /** Right before the second name: the first one is the one who died. */
    private static final java.util.regex.Pattern BY = java.util.regex.Pattern.compile("(^|\\W)(by|von|durch|par|por|escape|escaping|fighting)(\\W.{0,20})?$");
    /** How the game and servers write about a death without a killer. */
    private static final java.util.regex.Pattern ALONE = java.util.regex.Pattern.compile(
        "[\\s\\])☠]*(has |hat |ist )?(died|fell|hit the ground|experienced kinetic|burned|went up in flames|walked into|tried to swim|discovered the floor|drowned|suffocated|was squashed|was pricked|starved|froze|withered|blew up|was blown up|was killed$|was slain$|was killed[.!]|left the confines|didn't want to live|gestorben|starb|fiel|☠).*");
    private static final java.util.regex.Pattern OTHERS = java.util.regex.Pattern.compile("\\W(by|von|durch|escape|escaping|fighting)\\W+\\w");
    private static final String[] ME = {"you", "du", "dich", "dir"};

    /** Servers where nobody really dies (arenas) only write it in the chat or as a title: both names and a death word. */
    private void chat(String text, long now) {
        if (text.length() > 200 || this.seen.isEmpty()) return;
        var me = this.mc.field_1724;
        String low = text.toLowerCase(Locale.ROOT), my = me.method_5477().getString().toLowerCase(Locale.ROOT);
        if (low.contains(my + ":") || low.contains("<")) return;
        boolean named = find(low, my) >= 0;
        if (!named && alone(low, now)) return;
        if (!DEATH.matcher(text).find()) return;
        if (!named) {
            my = null;
            for (String w : ME) if (find(low, w) >= 0) {
                my = w;
                break;
            }
            if (my == null) return;
        }
        for (Seen s : this.seen.values()) {
            String name = s.who.method_5477().getString().toLowerCase(Locale.ROOT);
            if (name.length() < 3 || !has(low, name) || low.contains(name + ":")) continue;
            int theirs = find(low, name), mine = find(low, my);
            boolean first = theirs < mine;
            String between = first ? low.substring(theirs + name.length(), mine) : low.substring(Math.min(low.length(), mine + my.length()), Math.max(theirs, Math.min(low.length(), mine + my.length())));
            boolean by = BY.matcher(between).find();
            if (first != by) {
                // "you were killed by them" and "them ☠ you": only the second can still be yours, when you hit last
                Hurt h = this.hurt.get(s.who.method_5628());
                if (!first || !named || h == null || h.by != me.method_5628() || now - h.when > 3000L || this.hurtMe > h.when || !me.method_5805() || between.matches(".*[a-zäöü]{3}.*")) continue;
            }
            died(s.who, true, me, now);
            return;
        }
    }

    /** "Them fell from a high place": nobody else did it, and you hit them last. */
    private boolean alone(String low, long now) {
        for (Hurt h : this.hurt.values()) {
            if (h.by != this.mc.field_1724.method_5628() || now - h.when > 8000L || !(h.who instanceof class_1657)) continue;
            String name = h.who.method_5477().getString().toLowerCase(Locale.ROOT);
            int i = find(low, name);
            if (name.length() < 3 || i < 0 || i > 24 || low.contains(name + ":")) continue;
            String rest = low.substring(i + name.length());
            if (OTHERS.matcher(rest).find()) {
                // somebody else got the kill
                if (DEATH.matcher(rest).find() && rest.matches("[\\s\\])]*(was|got|wurde) .*")) {
                    this.hurt.remove(h.who.method_5628());
                    return true;
                }
                continue;
            }
            if (!ALONE.matcher(rest).matches()) continue;
            died(h.who, now);
            return true;
        }
        return false;
    }

    private static boolean has(String text, String name) {
        return find(text, name) >= 0;
    }

    private static int find(String text, String name) {
        int i = text.indexOf(name);
        while (i >= 0) {
            int end = i + name.length();
            if ((i == 0 || !word(text.charAt(i - 1))) && (end == text.length() || !word(text.charAt(end)))) return i;
            i = text.indexOf(name, i + 1);
        }
        return -1;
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

    private boolean wants(MobKill.Rank r) {
        return this.mobs.getValue() && (r == MobKill.Rank.ANIMAL || r == MobKill.Rank.RARE ? this.animals : r == MobKill.Rank.BOSS ? this.bosses : this.monsters).getValue();
    }

    private void startMob(class_1309 victim, class_1309 killer, long now) {
        MobKill.Look look = MobKill.lookOf(victim);
        double x = victim.method_23317(), y = victim.method_23318(), z = victim.method_23321();
        if (!look.air()) y = floor(x, y, z);
        MobKill s = playMob(look, MobKill.idOf(victim), x, y, z, (float) Math.atan2(x - killer.method_23317(), z - killer.method_23321()), victim.method_17681(), victim.method_17682());
        if (this.hideBody.getValue()) this.bodies.put(victim.method_5628(), s);
    }

    MobKill playMob(MobKill.Look look, String id, double x, double y, double z, float yaw, float wide, float high) {
        MobKill s = new MobKill(new Scene.Place(x, y, z, yaw, null, null), look, id, wide, high);
        int busy = 0;
        for (Scene o : this.scenes) if (o instanceof MobKill) busy++;
        // a whole farm at once: fewer pieces each, and never more than ten
        s.detail = (this.detail.getValue() == Detail.Low ? 0.4f : this.detail.getValue() == Detail.Medium ? 0.7f : 1f) / (look.rank() == MobKill.Rank.BOSS ? 1f : 1f + busy * 0.3f);
        s.volume = (float) (this.volume.getValue() / 100.0) / (1f + busy * 0.4f);
        if (busy >= 10) for (int i = 0; i < this.scenes.size(); i++) if (this.scenes.get(i) instanceof MobKill m && m.length < 3f) { this.scenes.remove(i).over = true; break; }
        this.scenes.add(s);
        return s;
    }

    private void start(int effect, class_1309 victim, Body body, class_1309 killer, long now) {
        if (effect < 0) return;
        double dx = victim.method_23317() - killer.method_23317(), dz = victim.method_23321() - killer.method_23321();
        float yaw = dx * dx + dz * dz < 0.04 ? (float) Math.toRadians(-killer.method_36454()) : (float) Math.atan2(dx, dz);
        play(effect, victim.method_23317(), floor(victim.method_23317(), victim.method_23318(), victim.method_23321()), victim.method_23321(), yaw, body, Body.of(killer));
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
        int big = 0;
        for (Scene o : this.scenes) if (!(o instanceof MobKill)) big++;
        if (big >= MAX_SCENES) for (int i = 0; i < this.scenes.size(); i++) if (!(this.scenes.get(i) instanceof MobKill)) { this.scenes.remove(i).over = true; break; }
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

    void testAnimals(boolean on) {
        this.animals.setValue(on);
    }

    /** Tests only: plays it on a mob that still stands there. */
    MobKill testMob(class_1309 who) {
        startMob(who, this.mc.field_1724, System.currentTimeMillis());
        MobKill k = (MobKill) this.scenes.get(this.scenes.size() - 1);
        k.testing = true;
        return k;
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
