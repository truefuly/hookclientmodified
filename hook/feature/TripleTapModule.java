package hook.feature;

import hook.event.EventListener;
import hook.event.events.PreItemUseEvent;
import hook.event.events.TickEvent;
import hook.manager.Friends;
import hook.mixin.ItemUseCooldownAccessor;
import hook.mixin.KeyBindingAccessor;
import hook.mixin.MinecraftClientAccessor;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.NumberSetting;
import hook.utils.EncryptedString;
import hook.utils.InventoryUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_1267;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_1511;
import net.minecraft.class_1657;
import net.minecraft.class_1792;
import net.minecraft.class_1802;
import net.minecraft.class_1893;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_2561;
import net.minecraft.class_2680;
import net.minecraft.class_304;
import net.minecraft.class_3489;
import net.minecraft.class_3675;
import net.minecraft.class_3959;
import net.minecraft.class_3965;
import net.minecraft.class_3966;
import net.minecraft.class_5134;
import net.minecraft.class_640;
import net.minecraft.class_746;
import org.lwjgl.glfw.GLFW;

/**
 * The triple tap of crystal fights, started with a key: hits the enemy, pops them with a crystal while they are in the
 * air, puts new obsidian where they fly to and blows two more crystals there. Then it switches itself off.
 *
 * For every crystal it works out where the enemy will be when it goes off and takes the block that does the most damage
 * there. A crystal right after a hit only does what it has more than the hit, and half a second after the last full hit
 * the next one counts in full again, so the crystals go off exactly then.
 */
public final class TripleTapModule extends Module {
    private static TripleTapModule instance;

    private enum Stage { ARMED, BASE, CRYSTAL, BLOW }

    /** A block for a crystal. click = where obsidian goes on, null when the block is already there. */
    private record Plan(class_2338 base, class_3965 click, double damage, double self, double score) {
    }

    /** Something this module did to the enemy that may not be seen yet. */
    private record Push(double tick, class_243 by, boolean lifts) {
    }

    private final NumberSetting speed = NumberSetting.speed(8.0);
    private final NumberSetting patience = new NumberSetting(EncryptedString.of("Wait For Shot"), 2.0, 30.0, 10.0, 1.0).getValue(EncryptedString.of("Seconds it waits for a good moment before it gives up"));
    private final BooleanSetting hitFirst = new BooleanSetting(EncryptedString.of("Start With Hit"), true).setDescription(EncryptedString.of("Hits the enemy into the air first. Off: starts with the first crystal"));
    private final BooleanSetting follow = new BooleanSetting(EncryptedString.of("Follow Enemy"), true).setDescription(EncryptedString.of("Runs after the enemy during the combo so they stay in reach"));
    private final BooleanSetting finish = new BooleanSetting(EncryptedString.of("Finish Off"), true).setDescription(EncryptedString.of("Keeps going with up to four more crystals until the enemy is dead"));
    private final BooleanSetting safe = new BooleanSetting(EncryptedString.of("Protect Yourself"), true).setDescription(EncryptedString.of("Leaves out crystals that would kill you"));
    private final BooleanSetting friends = Friends.setting(true, "Never does it to your friends");

    private Stage stage = Stage.ARMED;
    private class_1309 target;
    private Plan plan;
    private class_2338 base;
    private long hitAt, armedAt, startedAt, stageAt, triedAt, nextFull, crystalAt;
    private int obsidian, tick, blown, landed, startSlot, misses;
    private float flickMs = 36;
    /** The crystal goes down before the hit. */
    private boolean prepare;
    private boolean swapped, mine, walking, jumping;
    /** Until then you step back, because the crystal would hurt you more than them. */
    private long backUntil;
    /** The last thing that hurt them was only the weapon: a crystal counts (nearly) in full right away. */
    private boolean early;
    /** They stand on the ground and have to be hit into the air again. */
    private boolean lift;
    private int unmoved, stuck, hits, runUp, pushSeen = -1;
    private long lastFrame, frameTime;
    /** Where the enemy was on the server, one entry per tick, newest first. */
    private final List<class_243> path = new ArrayList<>();
    private Push push;
    private float lastHealth;
    private boolean hadTotem;
    private final List<Integer> open = new ArrayList<>();
    // the flick that is going on
    private Object flickTo;
    private long flickAt;
    private float flickYaw, flickPitch;

    /** Hidden test: also takes the dummies of the test and uses this ping. */
    static boolean testDummies;
    static int testPing = -1;
    static final List<String> LOG = new ArrayList<>();

    public TripleTapModule() {
        super(EncryptedString.of("Triple Tap"), EncryptedString.of("Press its key next to an enemy: hit, pop, new obsidian, two more crystals. Then it turns itself off"), -1, Category.COMBAT);
        this.addSettings(this.speed, this.patience, this.hitFirst, this.follow, this.finish, this.safe, this.friends);
        instance = this;
    }

    private static long now() {
        return System.nanoTime() / 1000000L;
    }

    @Override
    public void onEnable() {
        super.onEnable();
        reset();
        armedAt = now();
        LOG.clear();
        if (mc.field_1724 == null) return;
        startSlot = mc.field_1724.method_31548().method_67532();
        // already in the hand for a while, as far as the game knows
        chargeSlot = startSlot;
        chargeFrom = mc.field_1724.method_7261(0f) > 0.91f ? now() - 2000 : now();
        if (slot(class_1802.field_8301) < 0 || slot(class_1802.field_8281) < 0) {
            end("needs end crystals and obsidian in your hotbar");
            return;
        }
        say("waiting for a good shot");
    }

    @Override
    public void onDisable() {
        stopWalking();
        if (mc.field_1724 != null && mc.field_1761 != null && (swapped || stage != Stage.ARMED)) InventoryUtil.swap(startSlot);
        reset();
        super.onDisable();
    }

    private void reset() {
        stage = Stage.ARMED;
        target = null;
        plan = null;
        base = null;
        push = null;
        flickTo = null;
        path.clear();
        open.clear();
        pops.set(0);
        obsidian = blown = landed = misses = hits = runUp = unmoved = stuck = 0;
        early = lift = false;
        nextFull = startedAt = stageAt = triedAt = crystalAt = backUntil = hitAt = 0;
        mine = swapped = prepare = false;
    }

    private void end(String why) {
        say(why);
        LOG.add("end: " + why);
        if (isEnabled()) toggle(false);
    }

    private void say(String what) {
        if (mc.field_1705 != null) mc.field_1705.method_1758(class_2561.method_43470("Triple Tap: " + what), false);
    }

    private String why = "";
    private int noted;

    private void note(String s) {
        if (!testDummies || tick - noted < 3 && tick >= noted) return;
        noted = tick;
        if (LOG.size() < 90) LOG.add(s);
    }

    /** Blow this one up whatever it does, it stands in the way. */
    private boolean clear;

    private void go(Stage s) {
        clear = false;
        stage = s;
        stageAt = now();
        triedAt = 0;
        flickTo = null;
    }

    // ------------------------------------------------------------------ the world in numbers

    private double ping() {
        if (testPing >= 0) return testPing / 50.0;
        class_640 tab = mc.method_1562() == null ? null : mc.method_1562().method_2871(mc.field_1724.method_5667());
        return tab == null ? 0 : Math.min(400, tab.method_2959()) / 50.0;
    }

    private class_243 eye() {
        return mc.field_1724.method_33571();
    }

    private int slot(class_1792 item) {
        for (int i = 0; i < 9; i++) if (mc.field_1724.method_31548().method_5438(i).method_31574(item)) return i;
        return -1;
    }

    private int weapon() {
        var inv = mc.field_1724.method_31548();
        if (inv.method_5438(inv.method_67532()).method_31573(class_3489.field_42611)) return inv.method_67532();
        for (int i = 0; i < 9; i++) if (inv.method_5438(i).method_31573(class_3489.field_42611)) return i;
        for (int i = 0; i < 9; i++) if (inv.method_5438(i).method_31573(class_3489.field_42612)) return i;
        return inv.method_67532();
    }

    private static double health(class_1309 e) {
        return e.method_6032() + e.method_6067();
    }

    private static boolean totem(class_1309 e) {
        return e.method_6118(class_1304.field_6171).method_31574(class_1802.field_8288) || e.method_6118(class_1304.field_6173).method_31574(class_1802.field_8288);
    }

    private static class_238 box(class_1309 e, class_243 at) {
        double w = e.method_17681() / 2.0;
        return new class_238(at.field_1352 - w, at.field_1351, at.field_1350 - w, at.field_1352 + w, at.field_1351 + e.method_17682(), at.field_1350 + w);
    }

    private class_3965 clip(class_243 from, class_243 to, boolean outline) {
        return mc.field_1687.method_17742(new class_3959(from, to, outline ? class_3959.class_3960.field_17559 : class_3959.class_3960.field_17558, class_3959.class_242.field_1348, (class_1297) mc.field_1724));
    }

    private boolean isBase(class_2338 at) {
        class_2680 s = mc.field_1687.method_8320(at);
        return s.method_27852(class_2246.field_10540) || s.method_27852(class_2246.field_9987);
    }

    /** Where the explosion on this block starts. */
    private static class_243 center(class_2338 base) {
        return new class_243(base.method_10263() + 0.5, base.method_10264() + 1.0, base.method_10260() + 0.5);
    }

    private static class_238 crystalBox(class_2338 base) {
        class_243 c = center(base);
        return new class_238(c.field_1352 - 1, c.field_1351, c.field_1350 - 1, c.field_1352 + 1, c.field_1351 + 2, c.field_1350 + 1);
    }

    /** How much of a body the explosion sees. planned = obsidian that is not there yet but will be. */
    private double seen(class_243 boom, class_238 body, class_2338 planned) {
        class_238 block = planned == null ? null : new class_238(planned.method_10263(), planned.method_10264(), planned.method_10260(), planned.method_10263() + 1.0, planned.method_10264() + 0.999, planned.method_10260() + 1.0);
        int free = 0, all = 0;
        for (int y = 0; y <= 4; y++) for (int x = 0; x <= 1; x++) for (int z = 0; z <= 1; z++) {
            class_243 from = new class_243(body.field_1323 + (body.field_1320 - body.field_1323) * (0.05 + 0.9 * x), body.field_1322 + (body.field_1325 - body.field_1322) * (0.01 + y * 0.24), body.field_1321 + (body.field_1324 - body.field_1321) * (0.05 + 0.9 * z));
            all++;
            if (block != null && block.method_992(from, boom).isPresent()) continue;
            if (clip(from, boom, false).method_17783() == class_239.class_240.field_1333) free++;
        }
        return (double) free / all;
    }

    private static final class_1304[] ARMOR = {class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166};

    private static int level(class_1309 e, class_1304 s, net.minecraft.class_5321<net.minecraft.class_1887> which) {
        for (var m : e.method_6118(s).method_58657().method_57539()) if (m.getKey().method_40225(which)) return m.getIntValue();
        return 0;
    }

    private static int protection(class_1309 e) {
        int sum = 0;
        for (class_1304 s : ARMOR) sum += level(e, s, class_1893.field_9111) + 2 * level(e, s, class_1893.field_9107);
        return Math.min(20, sum);
    }

    // the server keeps how well somebody stands against pushes to itself, so it comes from what they wear

    private static int netherite(class_1309 e) {
        int n = 0;
        if (e.method_6118(class_1304.field_6169).method_31574(class_1802.field_22027)) n++;
        if (e.method_6118(class_1304.field_6174).method_31574(class_1802.field_22028)) n++;
        if (e.method_6118(class_1304.field_6172).method_31574(class_1802.field_22029)) n++;
        if (e.method_6118(class_1304.field_6166).method_31574(class_1802.field_22030)) n++;
        return n;
    }

    private static int blastProtection(class_1309 e) {
        int sum = 0;
        for (class_1304 s : ARMOR) sum += level(e, s, class_1893.field_9107);
        return sum;
    }

    /** Hearts times two a crystal takes from somebody who stands there. */
    private double damage(class_1309 e, class_243 at, class_2338 base, class_2338 planned) {
        class_243 boom = center(base);
        double far = at.method_1022(boom) / 12.0;
        if (far >= 1.0) return 0;
        double hit = (1.0 - far) * seen(boom, box(e, at), planned), d = (hit * hit + hit) / 2.0 * 84.0 + 1.0;
        if (hit <= 0) return 0;
        class_1267 level = mc.field_1687.method_8407();
        if (e instanceof class_1657) d = level == class_1267.field_5801 ? 0 : level == class_1267.field_5805 ? Math.min(d / 2 + 1, d) : level == class_1267.field_5807 ? d * 1.5 : d;
        double armor = e.method_45325(class_5134.field_23724), tough = e.method_45325(class_5134.field_23725);
        d *= 1.0 - Math.max(armor * 0.2, Math.min(20.0, armor - d / (2.0 + tough / 4.0))) / 25.0;
        return d * (1.0 - protection(e) / 25.0);
    }

    /** What an explosion adds to somebody's speed. */
    private class_243 blast(class_1309 e, class_243 at, class_2338 base) {
        class_243 boom = center(base), d = at.method_1031(0, e.method_5751(), 0).method_1020(boom);
        double far = at.method_1022(boom) / 12.0;
        if (far >= 1.0 || d.method_1027() < 1e-6) return class_243.field_1353;
        return d.method_1029().method_1021((1.0 - far) * seen(boom, box(e, at), null) * (1.0 - Math.min(1.0, 0.15 * blastProtection(e))));
    }

    // ------------------------------------------------------------------ where the enemy will be

    private static class_243 known(class_1309 e) {
        class_243 at = e.method_43389().method_60933();
        return at.method_1022(e.method_73189()) > 4.0 ? e.method_73189() : at;
    }

    /** Place of the enemy on the server when something sent in that many ticks gets there. */
    private class_243 later(double ticks) {
        return later(ticks, push);
    }

    private class_243 later(double ticks, Push by) {
        class_243 at = path.isEmpty() ? known(target) : path.get(0);
        // places come every second or third tick: how old the last one is counts as much as how fast they went
        int same = 1;
        while (same < path.size() && path.get(same).method_1025(at) < 1e-8) same++;
        class_243 v = class_243.field_1353;
        int age = 0;
        boolean ground = onGround(at);
        if (same < path.size() && same <= 4) {
            class_243 before = path.get(same);
            int until = same + 1;
            while (until < path.size() && path.get(until).method_1025(before) < 1e-8) until++;
            int span = until >= path.size() || until - same > 3 ? 2 : until - same;
            v = at.method_1020(before).method_1021(1.0 / span);
            if (v.method_1033() > 3) v = class_243.field_1353;
            else {
                age = same - 1;
                // the middle speed of those ticks, gravity went on since
                if (!ground) v = v.method_1031(0, -0.04 * (span - 1) - 0.08, 0);
            }
        }
        double seenAfter = 0;
        if (by != null) {
            if (by != push || pushSeen < 0) seenAfter = Math.max(1, by.tick + ping() + 1 - tick + age);
            else if (tick - pushSeen < 2) seenAfter = 1;
        }
        int all = (int) Math.round(ticks + ping()) + age;
        return drift(at, v, ground, all, by, seenAfter);
    }

    /** Speed at the end of the last prediction. */
    private class_243 endSpeed = class_243.field_1353;

    /** Flies on like a player without keys; the push comes in after so many ticks. */
    private class_243 drift(class_243 at, class_243 v, boolean ground, int all, Push by, double seenAfter) {
        for (int i = 0; i < Math.min(40, all); i++) {
            if (by != null && seenAfter > 0 && i == (int) Math.max(0, Math.round(seenAfter - 1))) {
                v = by.lifts && ground ? new class_243(v.field_1352 / 2 + by.by.field_1352, Math.min(0.4, v.field_1351 / 2 + by.by.field_1351), v.field_1350 / 2 + by.by.field_1350) : v.method_1019(by.lifts ? by.by.method_18805(1, 0, 1) : by.by);
                if (v.field_1351 > 0) ground = false;
            }
            if (ground) v = new class_243(v.field_1352, 0, v.field_1350);
            class_243 flat = at.method_1031(v.field_1352, 0, v.field_1350);
            if (v.method_37268() > 1e-6) {
                class_243 reach = flat.method_1019(new class_243(v.field_1352, 0, v.field_1350).method_1029().method_1021(0.3));
                if (clip(at.method_1031(0, 0.6, 0), reach.method_1031(0, 0.6, 0), false).method_17783() == class_239.class_240.field_1332) {
                    flat = at;
                    v = new class_243(0, v.field_1351, 0);
                }
            }
            at = flat;
            if (!ground) {
                class_3965 c = clip(at.method_1031(0, 0.05, 0), at.method_1031(0, v.field_1351, 0), false);
                if (v.field_1351 < 0 && c.method_17783() == class_239.class_240.field_1332) {
                    at = new class_243(at.field_1352, c.method_17784().field_1351, at.field_1350);
                    ground = true;
                } else at = at.method_1031(0, v.field_1351, 0);
                v = new class_243(v.field_1352 * 0.91, (v.field_1351 - 0.08) * 0.98, v.field_1350 * 0.91);
            } else if (!onGround(at)) {
                ground = false;
                v = new class_243(v.field_1352, -0.08, v.field_1350);
            }
        }
        endSpeed = v;
        return at;
    }

    private boolean onGround(class_243 at) {
        for (double x : new double[]{-0.29, 0.29}) for (double z : new double[]{-0.29, 0.29})
            if (clip(at.method_1031(x, 0.1, z), at.method_1031(x, -0.06, z), false).method_17783() == class_239.class_240.field_1332) return true;
        return false;
    }

    // ------------------------------------------------------------------ the best block

    /** Best block for a crystal that goes off in that many ticks. */
    private Plan best(double ticks, Push by, boolean more) {
        class_243 then = later(ticks, by), speed = endSpeed, soon = later(Math.min(ticks, 1), by);
        return best(then, speed, box(target, soon), box(target, later(Math.max(0, ticks - 2), by)), more);
    }

    /** Best block when they come down first and are hit up again: the crystal already stands there then. */
    private Plan prepared() {
        class_243 down = later(Math.max(3, (nextFull - now()) / 50.0 + 2), push);
        if (!onGround(down)) return null;
        class_243 away = down.method_1020(mc.field_1724.method_73189()).method_18805(1, 0, 1);
        if (away.method_1027() < 0.01) return null;
        double h = 0.7 * (1.0 - 0.1 * netherite(target));
        away = away.method_1029().method_1021(h);
        class_243 then = drift(down, new class_243(away.field_1352, Math.min(0.4, h), away.field_1350), false, 4, null, 0), speed = endSpeed;
        return best(then, speed, box(target, later(1)), box(target, down).method_1014(0.1), landed + 1 < 3);
    }

    private Plan best(class_243 then, class_243 speed, class_238 now, class_238 end, boolean more) {
        class_746 p = mc.field_1724;
        class_243 eye = eye();
        class_2338 mid = class_2338.method_49638(then);
        double hp = health(p);
        boolean spare = totem(p);
        record Raw(class_2338 at, boolean there, double far) {
        }
        List<Raw> raw = new ArrayList<>();
        for (int x = -3; x <= 3; x++) for (int y = -3; y <= 2; y++) for (int z = -3; z <= 3; z++) {
            class_2338 at = mid.method_10069(x, y, z);
            class_243 boom = center(at);
            if (crystalBox(at).method_49271(eye) > 2.9 * 2.9 || boom.method_1022(eye) > 4.6) continue;
            boolean there = isBase(at);
            if (!there && !mc.field_1687.method_8320(at).method_45474()) continue;
            if (!mc.field_1687.method_8320(at.method_10084()).method_26215()) continue;
            raw.add(new Raw(at, there, boom.method_1022(then) + (there ? 0 : 0.15)));
        }
        raw.sort((a, b) -> Double.compare(a.far, b.far));
        Plan best = null;
        int looked = 0, nofit = 0, noside = 0, far = 0, weak = 0;
        for (Raw r : raw) {
            if (looked >= 22) break;
            if (!fits(r.at, r.there, now, end)) {
                nofit++;
                continue;
            }
            class_3965 click = null;
            if (!r.there) {
                click = support(r.at);
                if (click == null) {
                    noside++;
                    continue;
                }
            }
            if (!reachable(r.at, r.there)) {
                far++;
                continue;
            }
            looked++;
            double d = damage(target, then, r.at, r.there ? null : r.at);
            if (d < (rooted() ? 0.5 : 2)) {
                weak++;
                continue;
            }
            double s = damage(p, p.method_73189(), r.at, r.there ? null : r.at);
            boolean deadly = s * 1.15 + 0.5 >= hp;
            if (deadly && safe.getValue()) continue;
            if (s > 6 && safe.getValue() && (s > 10 || d < health(target) || totem(target))) continue;
            double score = d - s * 0.5 - (deadly && !spare ? 14 : 0) - (r.there ? 0 : obsidian >= 2 ? 4 : 1);
            // not another block every moment
            if (plan != null && plan.base.equals(r.at)) score += 1.5;
            if (follow.getValue() && between(r.at, then)) score -= 3;
            if (more && blown == 1) {
                // the second block carries two crystals: the third has to hit them as well after the second threw them up
                class_243 next = drift(then, speed.method_1019(blast(target, then, r.at)), false, 10, null, 0);
                boolean down = onGround(next);
                // once down they get hit up again first
                double d3 = damage(target, down ? next.method_1031(0, 1, 0) : next, r.at, r.there ? null : r.at) * (down ? 0.8 : 1);
                score += Math.min(d3, 14) * 0.8 - 3.0 * Math.max(0, next.method_1022(p.method_73189()) - 3.6);
            } else if (more) {
                // the next crystal has to reach them too: better up and towards you than far away
                class_243 fly = blast(target, then, r.at), next = then.method_1031(fly.field_1352 * 6, 0, fly.field_1350 * 6);
                score -= 3.0 * Math.max(0, next.method_1022(p.method_73189()) - 3.2);
            }
            if (best == null || score > best.score) best = new Plan(r.at, click, d, s, score);
        }
        if (testDummies) why = raw.size() + " raw, " + nofit + " no room, " + noside + " no side, " + far + " not reachable, " + weak + " weak, then " + then + " eye " + eye;
        return best;
    }

    /** Would this block stand in your way to them? */
    private boolean between(class_2338 at, class_243 them) {
        class_243 me = mc.field_1724.method_73189(), way = them.method_1020(me).method_18805(1, 0, 1), to = center(at).method_1020(me).method_18805(1, 0, 1);
        double len = way.method_1033();
        if (len < 0.5 || at.method_10264() < me.field_1351 - 0.5) return false;
        double along = to.method_1026(way) / len;
        return along > 0 && along < len - 0.3 && to.method_1020(way.method_1021(along / len)).method_1033() < 0.95;
    }

    /** Is there room for the block and the crystal? */
    private boolean fits(class_2338 at, boolean there, class_238 a, class_238 b) {
        class_238 crystal = new class_238(at.method_10263(), at.method_10264() + 1.0, at.method_10260(), at.method_10263() + 1.0, at.method_10264() + 3.0, at.method_10260() + 1.0);
        class_238 block = new class_238(at.method_10263(), at.method_10264(), at.method_10260(), at.method_10263() + 1.0, at.method_10264() + 1.0, at.method_10260() + 1.0);
        if (crystal.method_994(a) || crystal.method_994(b) || !there && block.method_994(a)) return false;
        for (class_1297 e : mc.field_1687.method_18112()) {
            if (e == target || e.method_7325() || e.method_31481() || CrystalOptimizerModule.isGhost(e)) continue;
            if (e instanceof class_1511 c && c.method_24515().method_10074().equals(at)) continue;
            class_238 o = e.method_5829();
            if (crystal.method_994(o) || !there && e.method_5863() && block.method_994(o)) return false;
        }
        return true;
    }

    /** The side of a block next to it that can be clicked to put obsidian there. */
    private class_3965 support(class_2338 at) {
        class_3965 best = null;
        double most = -2;
        class_243 look = direction(mc.field_1724.method_36454(), mc.field_1724.method_36455());
        for (class_2350 d : class_2350.values()) {
            class_2338 on = at.method_10093(d);
            class_2680 s = mc.field_1687.method_8320(on);
            if (s.method_45474() || s.method_26220(mc.field_1687, on).method_1110()) continue;
            class_3965 hit = side(on, d.method_10153(), look);
            if (hit == null) continue;
            double near = hit.method_17784().method_1020(eye()).method_1029().method_1026(look);
            if (near > most) {
                most = near;
                best = hit;
            }
        }
        return best;
    }

    /** A point on this side of the block that can be seen and reached. face null = any side. */
    private class_3965 side(class_2338 on, class_2350 face, class_243 look) {
        class_3965 best = null;
        double most = -2;
        class_243 eye = eye();
        for (class_2350 f : class_2350.values()) {
            if (face != null && f != face) continue;
            for (double a : new double[]{0.5, 0.2, 0.8}) for (double b : new double[]{0.5, 0.2, 0.8}) {
                double x = f.method_10148() == 0 ? a : f.method_10148() > 0 ? 1 : 0, y = f.method_10164() == 0 ? f.method_10148() == 0 ? b : a : f.method_10164() > 0 ? 1 : 0, z = f.method_10165() == 0 ? b : f.method_10165() > 0 ? 1 : 0;
                if (f.method_10148() != 0) {
                    y = a;
                    z = b;
                } else if (f.method_10164() != 0) {
                    x = a;
                    z = b;
                } else {
                    x = a;
                    y = b;
                }
                class_243 at = new class_243(on.method_10263() + x, on.method_10264() + y, on.method_10260() + z), d = at.method_1020(eye);
                if ((d.field_1352 * f.method_10148() + d.field_1351 * f.method_10164() + d.field_1350 * f.method_10165()) >= 0 || d.method_1033() > mc.field_1724.method_55754() - 0.05) continue;
                if (!(ray(d.method_1029()) instanceof class_3965 h) || h.method_17783() != class_239.class_240.field_1332 || !h.method_17777().equals(on) || h.method_17780() != f) continue;
                double near = d.method_1029().method_1026(look);
                if (near > most) {
                    most = near;
                    best = h;
                }
            }
        }
        return best;
    }

    /** Could the block be clicked and the crystal on it be hit from here? */
    private boolean reachable(class_2338 at, boolean there) {
        if (there && side(at, null, direction(mc.field_1724.method_36454(), mc.field_1724.method_36455())) == null) return false;
        class_243 eye = eye();
        for (double y : new double[]{0.4, 1.0, 1.6}) if (clip(eye, center(at).method_1031(0, y, 0), false).method_17783() == class_239.class_240.field_1333) return true;
        return false;
    }

    // ------------------------------------------------------------------ the crosshair

    private static class_243 direction(float yaw, float pitch) {
        double y = Math.toRadians(yaw), x = Math.toRadians(pitch), c = Math.cos(x);
        return new class_243(-Math.sin(y) * c, -Math.sin(x), Math.cos(y) * c);
    }

    /** What a look in this direction meets, with the real sizes of everything. */
    private class_239 ray(class_243 dir) {
        class_746 p = mc.field_1724;
        class_243 eye = eye(), far = eye.method_1019(dir.method_1021(p.method_55754()));
        class_3965 block = clip(eye, far, true);
        double most = block.method_17783() == class_239.class_240.field_1333 ? p.method_55754() : block.method_17784().method_1022(eye);
        class_1297 hit = null;
        class_243 at = null;
        for (class_1297 e : mc.field_1687.method_18112()) {
            if (e == p || !e.method_5863() || e.method_7325() || e.method_5858(p) > 100) continue;
            class_238 b = e.method_5829().method_1014(e.method_5871());
            class_243 in = b.method_1006(eye) ? eye : b.method_992(eye, far).orElse(null);
            if (in == null || in.method_1022(eye) >= most) continue;
            most = in.method_1022(eye);
            hit = e;
            at = in;
        }
        return hit == null ? block : new class_3966(hit, at);
    }

    /** Point of a box that can be hit from here, null when something is in the way. */
    private class_243 pointOn(class_1297 e) {
        class_238 b = e.method_5829();
        class_243 eye = eye(), best = null, look = direction(mc.field_1724.method_36454(), mc.field_1724.method_36455());
        double most = -2, reach = mc.field_1724.method_55755();
        for (double y : new double[]{0.5, 0.7, 0.3, 0.9, 0.1}) for (double x : new double[]{0.5, 0.2, 0.8}) for (double z : new double[]{0.5, 0.2, 0.8}) {
            class_243 at = new class_243(b.field_1323 + (b.field_1320 - b.field_1323) * x, b.field_1322 + (b.field_1325 - b.field_1322) * y, b.field_1321 + (b.field_1324 - b.field_1321) * z), d = at.method_1020(eye).method_1029();
            if (!(ray(d) instanceof class_3966 h) || h.method_17782() != e || h.method_17784().method_1022(eye) > reach - 0.02) continue;
            double near = d.method_1026(look);
            if (near > most) {
                most = near;
                best = at;
            }
        }
        return best;
    }

    /** Turns the view towards a point; a new goal starts a new flick. True once it looks there. */
    private boolean flick(Object goal, class_243 at) {
        class_746 p = mc.field_1724;
        class_243 d = at.method_1020(eye());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.field_1352, d.field_1350)), pitch = (float) -Math.toDegrees(Math.atan2(d.field_1351, Math.sqrt(d.field_1352 * d.field_1352 + d.field_1350 * d.field_1350)));
        long now = now();
        if (!goal.equals(flickTo)) {
            flickTo = goal;
            flickAt = now;
            flickYaw = p.method_36454();
            flickPitch = p.method_36455();
            // a hand needs longer for a wide turn than for a small one
            double turn = Math.hypot(wrap(yaw - flickYaw), pitch - flickPitch);
            flickMs = (float) ((11 - speed.getIntValue()) * 12 * Math.max(0.55, Math.min(1.5, 0.5 + turn / 75)));
            // the fastest a hand can do: about 1800 degrees a second in the middle of a wide flick
            flickMs = (float) Math.max(flickMs, 30 + turn * 0.85);
        }
        float way = Math.min(1f, (now - flickAt + Math.max(4, frameTime)) / flickMs);
        // starts and lands softly, without a corner in the movement
        float ease = way * way * way * (way * (way * 6f - 15f) + 10f);
        turn(flickYaw + wrap(yaw - flickYaw) * ease, flickPitch + (pitch - flickPitch) * ease);
        return way >= 1f;
    }

    private static float wrap(float a) {
        a %= 360f;
        return a >= 180f ? a - 360f : a < -180f ? a + 360f : a;
    }

    /** Like the mouse does it: the picture between two ticks turns with it. */
    private void turn(float yaw, float pitch) {
        class_746 p = mc.field_1724;
        // only whole mouse steps
        float[] to = hook.utils.MouseTurn.near(p, yaw, pitch);
        float dy = to[0] - p.method_36454(), dp = to[1] - p.method_36455();
        p.method_36456(p.method_36454() + dy);
        p.method_36457(Math.max(-90f, Math.min(90f, p.method_36455() + dp)));
        p.field_5982 += dy;
        p.field_6004 += dp;
    }

    private class_239 look() {
        class_239 at = ray(direction(mc.field_1724.method_36454(), mc.field_1724.method_36455()));
        mc.field_1765 = at;
        mc.field_1692 = at instanceof class_3966 e ? e.method_17782() : null;
        return at;
    }

    private void use() {
        mine = true;
        try {
            ((MinecraftClientAccessor) mc).invokeDoItemUse();
        } finally {
            mine = false;
        }
        ((ItemUseCooldownAccessor) mc).hook$setItemUseCooldown(4);
    }

    private void attack() {
        ((ItemUseCooldownAccessor) mc).hook$setMissTime(0);
        ((MinecraftClientAccessor) mc).invokeDoAttack();
        chargeFrom = now();
        chargeSlot = mc.field_1724.method_31548().method_67532();
    }

    // ------------------------------------------------------------------ every tick

    /** Your own buttons wait while the combo runs. */
    @EventListener
    public void onPreUse(PreItemUseEvent event) {
        if (stage != Stage.ARMED && !mine) event.cancel();
    }

    private boolean good(class_1297 e) {
        if (!(e instanceof class_1657) && !(testDummies && e instanceof net.minecraft.class_11890)) return false;
        if (e == mc.field_1724 || !e.method_5805() || e.method_7325() || Friends.skip(friends, e)) return false;
        return !(e instanceof class_1657 w) || !w.method_31549().field_7477;
    }

    /** The enemy you look at most, not too far away. */
    private class_1309 pick() {
        class_1309 best = null;
        double least = 1e9;
        class_243 look = direction(mc.field_1724.method_36454(), mc.field_1724.method_36455());
        for (class_1297 e : mc.field_1687.method_18112()) {
            if (!(e instanceof class_1309 l) || !good(e)) continue;
            class_243 d = e.method_5829().method_1005().method_1020(eye());
            double far = d.method_1033();
            if (far > 7) continue;
            double v = far + Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, d.method_1029().method_1026(look))))) * 0.04;
            if (v < least) {
                least = v;
                best = l;
            }
        }
        return best;
    }

    @EventListener
    public void onTick(TickEvent event) {
        class_746 p = mc.field_1724;
        if (p == null || mc.field_1687 == null || !p.method_5805()) {
            if (isEnabled()) toggle(false);
            return;
        }
        if (p.field_6012 == tick) return; // the event comes twice a tick
        tick = p.field_6012;
        if (stage == Stage.ARMED) {
            class_1309 t = pick();
            if (t != target) {
                target = t;
                path.clear();
            }
            if (now() - armedAt > patience.getValue() * 1000) {
                end("no good shot");
                return;
            }
        } else {
            if (target == null || target.method_31481() || !target.method_5805()) {
                end(blown > 0 ? "done, enemy down" : "enemy is gone");
                return;
            }
            judge();
            if (!isEnabled()) return;
        }
        if (target == null) return;
        path.add(0, known(target));
        if (path.size() > 12) path.remove(path.size() - 1);
        if (push != null && pushSeen < 0 && path.size() > 1 && tick - push.tick > ping() * 0.6) {
            class_243 moved = path.get(0).method_1020(path.get(1));
            if (push.by.field_1351 > 0.1 ? moved.field_1351 > push.by.field_1351 * 0.4 : moved.method_1026(push.by) > push.by.method_1027() * 0.4) {
                pushSeen = tick;
                unmoved = 0;
            }
        }
        if (push != null && (pushSeen < 0 ? tick - push.tick > ping() + 5 : tick - pushSeen > 6)) {
            if (pushSeen < 0 && push.lifts) unmoved++;
            push = null;
        }
        if (stage == Stage.ARMED) ready();
        else if (stage == Stage.BLOW) lift = !rooted() && hits < 9 && now() > nextFull && damage(target, later(0), base, null) < enough() && onGround(path.get(0));
        else if (stage == Stage.BASE) {
            // the crystal has to come back from the server before it can be blown up
            if (prepare) {
                plan = best(4, hitPush(0.7), true);
                lift = plan == null;
                return;
            }
            double wait = Math.max(2 + ping(), early ? 0 : (nextFull - now()) / 50.0);
            plan = best(wait, push, landed + 1 < 3);
            // on the ground the obsidian shields most of them: one more hit to get them up first
            boolean weak = plan == null || plan.damage < enough();
            // falling fast: it has to be worth it a tick later too
            if (!weak && !early && !rooted() && damage(target, later(wait + 1), plan.base, plan.click == null ? null : plan.base) < enough() * 0.75) weak = true;
            if (weak && !early && !rooted() && hits < 9 && ping() >= 4) {
                Plan next = prepared();
                if (next != null && next.damage >= enough() && !between(next.base, later(1))) {
                    plan = next;
                    weak = false;
                }
            }
            lift = weak && !rooted() && hits < 9 && (!early || now() > nextFull);
            // nothing for a weak one while they are in the air: it would only protect them
            if (weak && early && !rooted() && plan != null && plan.damage < enough() * 0.6) plan = null;
            if (testDummies && !early) note("next " + (plan == null ? "none" : Math.round(plan.damage) + " of " + Math.round(enough())) + " lift " + lift + " full in " + (nextFull - now()) + " charged " + (now() - chargeFrom) + " them " + path.get(0) + " then " + later(wait));
        }
    }

    /** Do they stand there and can be hit up? Not while the last damage still protects them. */
    private boolean liftable() {
        return hits < 9 && now() > nextFull + 10 && onGround(path.get(0)) && onGround(later(0)) && !target.method_6039() && !rooted()
            && target.method_5829().method_49271(eye()) < Math.pow(mc.field_1724.method_55755() - 0.05, 2);
    }

    /** Damage that is worth a crystal: a good one, or the one that finishes them. */
    private double enough() {
        return Math.min(totem(target) ? 8.5 : 7, health(target) * 1.2 + 1.5);
    }

    /** When the weapon in the hand started to charge, and the slot it is in. */
    private long chargeFrom;
    private int chargeSlot = -1;

    private void watchHand() {
        int s = mc.field_1724.method_31548().method_67532();
        if (s == chargeSlot) return;
        chargeSlot = s;
        chargeFrom = now();
    }

    /**
     * Counted here: after a change of items the game goes on with the speed of the old one until the server answers, and
     * shows a sword as charged long before it is.
     */
    private boolean charged(long soon) {
        watchHand();
        boolean axe = mc.field_1724.method_6047().method_31573(class_3489.field_42612);
        return now() - chargeFrom + soon >= (axe ? 1000 : 590) && (soon > 0 || mc.field_1724.method_7261(0f) > 0.91f);
    }

    /** The weapon is charged and you sprint, or that does not work out. */
    private boolean swing() {
        class_746 p = mc.field_1724;
        if (testDummies) note("swing charge " + (now() - chargeFrom) + " sprint " + p.method_5624() + " far " + Math.sqrt(target.method_5829().method_49271(eye())) + " grounds " + onGround(path.get(0)) + onGround(later(0)) + " after " + (now() - nextFull) + " me " + p.method_73189() + " them " + target.method_73189() + " wall " + p.field_5976);
        if (!liftable()) return false;
        if (!charged(0)) return false;
        return p.method_5624() || !follow.getValue() || now() - nextFull > 500;
    }

    /** No hit moves them. */
    private boolean rooted() {
        return unmoved >= 2;
    }

    private final java.util.concurrent.atomic.AtomicInteger pops = new java.util.concurrent.atomic.AtomicInteger();

    @EventListener
    public void onPacket(hook.event.events.PacketReceiveEvent event) {
        if (stage == Stage.ARMED) return;
        if (event.packet instanceof net.minecraft.class_2663 e && e.method_11470() == 35) {
            class_1309 t = target;
            if (t != null && mc.field_1687 != null && e.method_11469(mc.field_1687) == t) pops.incrementAndGet();
        }
    }

    /** Did the crystals do something, and is it over? */
    private void judge() {
        float hp = (float) health(target);
        boolean has = totem(target);
        boolean hurt = hp < lastHealth - 0.01f || hadTotem && !has || target.field_6008 >= 19 && !open.isEmpty() && tick - open.get(0) >= ping() * 0.8;
        lastHealth = hp;
        hadTotem = has;
        if (hurt && !open.isEmpty()) {
            open.remove(0);
            landed++;
            LOG.add("landed " + landed);
        }
        open.removeIf(t -> tick - t > ping() + 6);
        // three crystals are the triple tap; more only when they did not pop twice, or to finish them off without a totem
        int most = !finish.getValue() ? 3 : !has ? 7 : pops.get() >= 2 ? 3 : 6;
        if (landed >= most || blown >= 10) end("done, " + pops.get() + (pops.get() == 1 ? " pop" : " pops"));
        else if (now() - Math.max(startedAt, Math.max(crystalAt, hitAt)) > 4000 || now() - startedAt > 15000) end("enemy got away");
    }

    /** Is this the moment to start? */
    private void ready() {
        if (!startNow()) stopWalking();
    }

    /** True while it runs up to the enemy for the hit. */
    private boolean startNow() {
        class_746 p = mc.field_1724;
        int w = weapon();
        if (hitFirst.getValue() && target.method_5858(p) < 36 && p.method_31548().method_67532() != w) {
            InventoryUtil.swap(w);
            swapped = true;
        }
        plan = null;
        if (target.method_6039()) return false; // a shield takes the first crystal
        double far = Math.sqrt(target.method_5829().method_49271(eye()));
        boolean near = hitFirst.getValue() && far < p.method_55755() - 0.15;
        if (hitFirst.getValue() && !near && (far > 4 || now() - armedAt < 700)) return false;
        if (near && !charged(0)) return false;
        // only a hit out of a sprint lifts somebody in full netherite high enough
        if (near && follow.getValue() && !p.method_5624() && p.method_24828() && runUp < 12) {
            // too close to run: a step back first
            if (far < 1.3 && runUp < 6) backUntil = now() + 120;
            runUp++;
            if (now() < backUntil) {
                stopWalking();
                mc.field_1690.field_1881.method_23481(true);
                walking = true;
            } else press();
            return true;
        }
        Push by = near ? hitPush() : null;
        Plan b = best(3 + ping(), by, true);
        if (testDummies) LOG.add("ready me " + p.method_73189() + " sprint " + p.method_5624() + " far " + far + " plan " + b + " then " + later(3 + ping(), by));
        if (near && ping() >= 3.5 && (b == null || b.damage < 9)) {
            // the answer takes so long that they would be down again: the crystal first, the hit when it stands
            Plan first = best(4, hitPush(0.7), true);
            if (first != null && first.damage >= Math.min(8, health(target) * 0.6)) {
                prepare = true;
                plan = first;
                begin();
                return false;
            }
        }
        if (b == null || b.damage < Math.min(8, health(target) * 0.6)) return near && walking && far > 1.6 && p.method_5624();
        plan = b;
        if (!near) begin();
        return near && walking;
    }

    private Push hitPush() {
        return hitPush(mc.field_1724.method_5624() ? 0.7 : 0.4);
    }

    private Push hitPush(double power) {
        class_746 p = mc.field_1724;
        double hold = 1.0 - 0.1 * netherite(target), yaw = Math.toRadians(p.method_36454());
        class_243 away = target.method_73189().method_1020(p.method_73189()).method_18805(1, 0, 1);
        away = away.method_1027() < 1e-4 ? new class_243(-Math.sin(yaw), 0, Math.cos(yaw)) : away.method_1029();
        double h = power * hold;
        return new Push(tick, new class_243(away.field_1352 * h, h, away.field_1350 * h), true);
    }

    private void begin() {
        startedAt = now();
        lastHealth = (float) health(target);
        hadTotem = totem(target);
        go(Stage.BASE);
    }

    // ------------------------------------------------------------------ every frame

    public static void frame() {
        TripleTapModule m = instance;
        if (m == null || !m.isEnabled()) return;
        if (m.mc.field_1724 == null || m.mc.field_1687 == null || m.mc.field_1761 == null || m.target == null || m.mc.field_1755 != null || m.mc.method_1493()) {
            m.stopWalking();
            return;
        }
        long now = now();
        if (now > m.lastFrame) {
            m.frameTime = Math.min(100, now - m.lastFrame);
            m.lastFrame = now;
        }
        // obsidian and its crystal go down in one go, also with few frames
        for (int i = 0; i < 3; i++) {
            Stage was = m.stage;
            m.watchHand();
            m.run();
            m.watchHand();
            if (!m.isEnabled() || m.target == null || m.stage == was || m.stage == Stage.BASE) break;
        }
    }

    private void run() {
        class_746 p = mc.field_1724;
        if (!target.method_5805()) return;
        if (stage != Stage.ARMED) {
            class_304 use = mc.field_1690.field_1904, attack = mc.field_1690.field_1886;
            while (use.method_1436()) ;
            while (attack.method_1436()) ;
            attack.method_23481(false);
            walk();
        }
        switch (stage) {
            case ARMED -> {
                if (plan == null) return;
                if (!hit()) return;
                begin();
            }
            case BASE -> {
                long now = now();
                if (lift) {
                    InventoryUtil.swap(weapon());
                    if (swing()) {
                        if (hit()) {
                            lift = false;
                            plan = null;
                        } else if (look() instanceof class_3966 h && h.method_17782() instanceof class_1511 c && now - nextFull > 100) {
                            // a left over crystal stands between you: that one first
                            base = c.method_24515().method_10074();
                            go(Stage.BLOW);
                            clear = true;
                        }
                    } else flick("hit", target.method_5829().method_1005());
                    return;
                }
                if (plan == null) {
                    if (testDummies) note("no block, next full in " + (nextFull - now) + " why " + why);
                    // keep the eyes on them until the next block is known
                    flick("watch", target.method_5829().method_1005());
                    return;
                }
                base = plan.base;
                if (plan.click == null || isBase(base)) {
                    go(Stage.CRYSTAL);
                    return;
                }
                int s = slot(class_1802.field_8281);
                if (s < 0) {
                    end("no obsidian left");
                    return;
                }
                InventoryUtil.swap(s);
                class_3965 click = plan.click;
                flick(click.method_17777() + "" + click.method_17780(), click.method_17784());
                if (testDummies) note("aims at " + click.method_17777().method_23854() + " " + click.method_17780() + " sees " + look().method_17783() + " " + look().method_17784() + " fits " + fits(base, false, target.method_5829(), target.method_5829()));
                if (now - triedAt < 60 || !(look() instanceof class_3965 h) || h.method_17783() != class_239.class_240.field_1332 || !h.method_17777().method_10093(h.method_17780()).equals(base) || !fits(base, false, target.method_5829(), target.method_5829())) return;
                triedAt = now;
                use();
                if (isBase(base)) {
                    obsidian++;
                    LOG.add("obsidian " + base.method_23854() + " for " + Math.round(plan.damage));
                    go(Stage.CRYSTAL);
                }
            }
            case CRYSTAL -> {
                long now = now();
                if (crystal() != null) {
                    go(Stage.BLOW);
                    return;
                }
                if (!isBase(base) || now - stageAt > 450 + ping() * 50 || triedAt == 0 && now - stageAt > 100 && !fits(base, true, target.method_5829(), target.method_5829())) {
                    LOG.add("crystal did not fit");
                    go(Stage.BASE);
                    return;
                }
                int s = slot(class_1802.field_8301);
                if (s < 0) {
                    end("no crystals left");
                    return;
                }
                InventoryUtil.swap(s);
                class_3965 at = side(base, null, direction(p.method_36454(), p.method_36455()));
                if (at == null) {
                    if (now - stageAt > 150) go(Stage.BASE);
                    return;
                }
                flick("on " + base, at.method_17784());
                // sent once, then the server gets time to answer
                if (now - triedAt < 60 + ping() * 50 || !(look() instanceof class_3965 h) || h.method_17783() != class_239.class_240.field_1332 || !h.method_17777().equals(base)) return;
                triedAt = now;
                use();
            }
            case BLOW -> {
                long now = now();
                class_1511 c = crystal();
                if (c == null) {
                    go(Stage.BASE); // somebody else blew it up
                    return;
                }
                // the weapon charges while the crystal waits, in case they have to be hit up once more
                InventoryUtil.swap(weapon());
                class_243 at = pointOn(c);
                // the crystal itself can be in the way of the hit: then it goes first
                if (lift && !clear && (now - stageAt < 250 || pointOn(target) != null)) {
                    InventoryUtil.swap(weapon());
                    if (swing()) {
                        if (hit()) lift = false;
                    } else flick("hit", target.method_5829().method_1005());
                    return;
                }
                if (at == null) {
                    if (now - stageAt > 500) go(Stage.BASE);
                    return;
                }
                flick(c, at);
                if (!early && now < nextFull) return;
                if (!(look() instanceof class_3966 h) || h.method_17782() != c) return;
                double d = damage(target, later(0), base, null), most = d;
                long waited = now - Math.max(stageAt, early ? hitAt : nextFull);
                // they are still on the way up: at the top it does the most
                if (waited < 450 + ping() * 50) for (int i = 1; i <= 6; i++) most = Math.max(most, damage(target, later(i), base, null));
                if (testDummies) note("blow " + Math.round(d) + " of " + Math.round(most) + " at " + later(0) + " waited " + waited);
                if (!clear && most > d * 1.04 + 0.2) return;
                // a weak one only protects them from the next: rather hit them up again as soon as they are down
                if (!clear && most < enough() * (early ? 0.7 : 1) && !rooted() && hits < 9 && waited < 1200 && target.method_5858(p) < 14) return;
                // after a second without a chance it goes off anyway, so the way is free again
                if (d < (rooted() ? 0.5 : 2) && waited < 1000 && !clear) {
                    // they are somewhere else by now: another block
                    boolean way = liftable() && pointOn(target) == null;
                    if (!way && (waited > 200 || liftable())) {
                        misses++;
                        if (misses < 4) {
                            plan = null;
                            go(Stage.BASE);
                        }
                    }
                    if (!way && misses < 4) return;
                }
                double own = damage(p, p.method_73189(), base, null);
                boolean deadly = own * 1.15 + 0.5 >= health(p);
                if (safe.getValue() && (deadly || own > 6 && (own > 10 || d < health(target) || totem(target)))) {
                    if (testDummies) note("too dangerous " + own);
                    backUntil = now + 150;
                    if (now - stageAt > 1500) {
                        // another block, further away from you
                        go(Stage.BASE);
                    }
                    return;
                }
                class_243 fly = blast(target, later(0), base);
                attack();
                // back to the weapon at once, so it is charged again for the next hit
                InventoryUtil.swap(weapon());
                blown++;
                prepare = false;
                misses = 0;
                open.add(tick);
                push = new Push(tick, fly, false);
                pushSeen = -1;
                nextFull = now + 515;
                early = false;
                LOG.add("crystal " + blown + " at " + (now - startedAt) + " ms for " + Math.round(d) + " own " + Math.round(own) + " of " + health(p) + " me " + p.method_73189() + " base " + base.method_23854() + " known " + path.get(0) + " then " + later(0) + " v " + (path.size() > 1 ? path.get(0).method_1020(path.get(1)) : "") + (path.size() > 2 ? path.get(1).method_1020(path.get(2)) : "") + " fly " + fly);
                crystalAt = now;
                plan = null;
                go(Stage.BASE);
            }
        }
    }

    /** Flicks to the enemy and hits them with what is in the hand. */
    private boolean hit() {
        class_243 at = pointOn(target);
        if (at == null) return false;
        flick("hit", at);
        if (!(look() instanceof class_3966 h) || h.method_17782() != target || h.method_17784().method_1022(eye()) > mc.field_1724.method_55755()) return false;
        Push by = hitPush();
        attack();
        hits++;
        prepare = false;
        LOG.add("hit me " + mc.field_1724.method_73189() + " them " + target.method_73189() + (startedAt == 0 ? "" : " at " + (now() - startedAt) + " ms") + (by.by.field_1351 > 0.3 ? "" : " low"));
        push = by;
        pushSeen = -1;
        early = true;
        hitAt = now();
        nextFull = hitAt + 515;
        return true;
    }

    private class_1511 crystal() {
        for (class_1297 e : mc.field_1687.method_18112())
            if (e instanceof class_1511 c && !c.method_31481() && c.method_5863() && !c.method_7325() && c.method_24515().method_10074().equals(base)) return c;
        return null;
    }

    // ------------------------------------------------------------------ the feet

    /** Towards the enemy while they get out of reach. */
    private void walk() {
        if (!follow.getValue()) return;
        class_746 p = mc.field_1724;
        class_243 d = later(2).method_1020(p.method_73189()), n = target.method_73189().method_1020(p.method_73189());
        double then = Math.sqrt(d.method_37268()), now = Math.sqrt(n.method_37268()), run = p.method_18798().method_1026(n) / Math.max(0.1, now);
        float off = Math.abs(wrap((float) Math.toDegrees(Math.atan2(-n.field_1352, n.field_1350)) - p.method_36454()));
        // two and a half blocks is a good place: in reach, and not too much of your own crystals
        boolean go = then - run * 3 > 2.7 && now > 2.0 && off < 60, back = then + run * 2 < 1.9 && off < 60;
        // a hit out of a sprint comes next
        if (lift && charged(150) && now > 1.2 && off < 60) go = true;
        if (now() < backUntil) {
            go = false;
            back = true;
        }
        if (go && !safeStep(n.method_1021(1 / Math.max(0.1, now)))) go = false;
        if (back && !safeStep(n.method_1021(-1 / Math.max(0.1, now)))) back = false;
        if (go) press();
        else if (back) {
            stopWalking();
            mc.field_1690.field_1881.method_23481(true);
            walking = true;
        } else stopWalking();
        // over the obsidian that stands in the way
        stuck = go && p.field_5976 && p.method_24828() ? stuck + 1 : 0;
        boolean jump = stuck > 5;
        if (jump || jumping) {
            mc.field_1690.field_1903.method_23481(jump || held(mc.field_1690.field_1903));
            jumping = jump;
        }
    }

    /** No step down a cliff, into lava or into the void. */
    private boolean safeStep(class_243 way) {
        class_746 p = mc.field_1724;
        for (double s : new double[]{0.7, 1.6}) {
            class_243 at = p.method_73189().method_1031(way.field_1352 * s, 0.5, way.field_1350 * s);
            class_3965 down = mc.field_1687.method_17742(new class_3959(at, at.method_1031(0, -4, 0), class_3959.class_3960.field_17558, class_3959.class_242.field_1347, (class_1297) p));
            if (down.method_17783() != class_239.class_240.field_1332) return false;
            if (mc.field_1687.method_8316(down.method_17777()).method_15767(net.minecraft.class_3486.field_15518)) return false;
        }
        return true;
    }

    private void press() {
        if (!held(mc.field_1690.field_1881)) mc.field_1690.field_1881.method_23481(false);
        mc.field_1690.field_1894.method_23481(true);
        mc.field_1690.field_1867.method_23481(true);
        walking = true;
    }

    private void stopWalking() {
        if (jumping) {
            jumping = false;
            mc.field_1690.field_1903.method_23481(held(mc.field_1690.field_1903));
        }
        if (!walking) return;
        walking = false;
        for (class_304 k : new class_304[]{mc.field_1690.field_1894, mc.field_1690.field_1867, mc.field_1690.field_1881}) k.method_23481(held(k));
    }

    private boolean held(class_304 k) {
        class_3675.class_306 key = ((KeyBindingAccessor) k).getBoundKey();
        int code = key.method_1444();
        if (code < 0) return false;
        long window = mc.method_22683().method_4490();
        return key.method_1442() == class_3675.class_307.field_1672 ? GLFW.glfwGetMouseButton(window, code) == GLFW.GLFW_PRESS : key.method_1442() == class_3675.class_307.field_1668 && GLFW.glfwGetKey(window, code) == GLFW.GLFW_PRESS;
    }
}
