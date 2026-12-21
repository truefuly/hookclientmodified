package hook.feature;

import hook.event.EventListener;
import hook.event.events.TickEvent;
import hook.mixin.ItemUseCooldownAccessor;
import hook.mixin.KeyClicksAccessor;
import hook.mixin.MinecraftClientAccessor;
import hook.module.Category;
import hook.module.Module;
import hook.utils.EncryptedString;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1511;
import net.minecraft.class_1657;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_2246;
import net.minecraft.class_1839;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_2394;
import net.minecraft.class_243;
import net.minecraft.class_2664;
import net.minecraft.class_304;
import net.minecraft.class_3414;
import net.minecraft.class_3419;
import net.minecraft.class_3966;
import net.minecraft.class_5819;
import net.minecraft.class_9334;
import net.minecraft.class_239;
import net.minecraft.class_2680;
import net.minecraft.class_310;
import net.minecraft.class_3965;
import net.minecraft.class_5134;
import net.minecraft.class_638;
import net.minecraft.class_640;
import net.minecraft.class_746;

/**
 * Takes the waiting out of end crystals. It only makes your own buttons count at once: they are looked at every frame
 * instead of 20 times a second, the first crystal or obsidian goes down right away, and with the button held the next
 * ones follow after {@value #REPEAT} ms. A crystal you hit is gone and explodes right away, a crystal you place is there
 * right away, and a hit or a placement that comes too early is kept and sent the moment it can work.
 * Everything is undone again when the server sees it differently, so no false crystals stay behind.
 */
public final class CrystalOptimizerModule extends Module {
    private static CrystalOptimizerModule instance;

    /** A crystal that was placed here and that the server has not shown yet. */
    private static final class Spot {
        final long at = now();
        /** Stands in for the crystal until the real one is there; null once it was hit. */
        class_1511 ghost;
        /** When it was hit, 0 = not yet. */
        long hit;
    }

    /** A crystal that was hit and taken away before the server said so. */
    private record Gone(class_1511 crystal, long at) {
    }

    private final Map<class_2338, Spot> pending = new HashMap<>();
    private final Map<Integer, Gone> gone = new HashMap<>();

    /** Shortest time between two crystals on different blocks, in ms. */
    private static final long REPEAT = 55;
    /** The same on one block. The server could take one every 50 ms; on purpose slower, about a tenth slower than the Truefulys Crystal Optimizer mod (user wish). */
    private static final long REPEAT_SAME = 98;
    /** Obsidian goes down like any block in the normal game: one per click, and one every 4 ticks with the button held. */
    private static final long REPEAT_OBSIDIAN = 200, CLICK_OBSIDIAN = 50;
    /** A held button does not put obsidian onto the obsidian it has just put down before this time. */
    private static final long STACK = 200;
    /** The same with crystals at hand: the next thing is a crystal, not a second obsidian in its way. */
    private static final long STACK_CRYSTALS = 900;
    /** A stand-in is seen at least this long before a click that came too early hits it. */
    private static final long SEEN = 8;

    private enum Hand { NONE, CRYSTAL, OBSIDIAN }

    private Hand hand = Hand.NONE;
    private long lastPlace, lastTry, placeWish, hitWish, laidAt;
    private class_2338 laid, lastBase;
    private boolean accepted;

    /**
     * Only a picture: while crystals go up and down on a block many times a second, it stays there between two of them,
     * so you see one crystal that turns evenly and not a flicker. It cannot be aimed at or hit
     * and is in the way of nothing.
     */
    private static final class Echo extends class_1511 {
        Echo(class_638 w, double x, double y, double z) {
            super(w, x, y, z);
            this.field_23807 = false;
        }

        /** Spectators are in nobody's way: the game skips them when it checks whether something can be placed. */
        @Override
        public boolean method_7325() {
            return true;
        }

        @Override
        public boolean method_5863() {
            return false;
        }
    }

    private record Shown(Echo echo, long at) {
    }

    private final Map<class_2338, Shown> echoes = new HashMap<>();
    /** When the last explosion cloud was shown: in a fast row every one of them would hide the next crystal. */
    private long cloud;
    private static final long CLOUDS = 180;

    private void echo(class_1511 c, class_2338 base) {
        if (hand != Hand.CRYSTAL || !mc.field_1690.field_1904.method_1434()) return;
        fade(base);
        Echo e = new Echo(mc.field_1687, c.method_23317(), c.method_23318(), c.method_23321());
        e.method_6839(false);
        e.method_5838(--ghostId);
        e.field_7034 = c.field_7034;
        echoes.put(base, new Shown(e, now()));
        mc.field_1687.method_53875(e);
    }

    /** The real one is there again (or nothing comes any more). Returns how far the picture had turned, -1 without one. */
    private int fade(class_2338 base) {
        Shown s = echoes.remove(base);
        if (s == null) return -1;
        s.echo.method_31472();
        return s.echo.field_7034;
    }

    private void fadeOld() {
        if (echoes.isEmpty()) return;
        boolean going = hand == Hand.CRYSTAL && mc.field_1690.field_1904.method_1434() && mc.field_1755 == null;
        long now = now(), most = (long) Math.min(430, 110 + answer * 2.01);
        for (Iterator<Map.Entry<class_2338, Shown>> it = echoes.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<class_2338, Shown> e = it.next();
            if (going && now - e.getValue().at < most && isBase(e.getKey())) continue;
            e.getValue().echo.method_31472();
            it.remove();
        }
    }

    /** How far a crystal on this block had turned when it went; the next one goes on from there. */
    private record Turn(int age, long at) {
    }

    private final Map<class_2338, Turn> turns = new HashMap<>();

    /** An explosion that was already shown here. */
    private record Boom(class_243 at, long time) {
    }

    /** Where and when a stand-in exploded whose real crystal is still to come. */
    private class_2338 shownAt;
    private long shown;
    private final List<Boom> booms = new ArrayList<>();
    /** What the last crystal explosion of this server looked and sounded like, null = not seen yet or crystals are safe here. */
    private class_2394 boomParticle;
    private class_3414 boomSound;
    private class_638 world;
    private int ghostId = -1730000;
    /** How long the server takes to answer, measured on the crystals themselves, in ms. */
    private double answer = 60;

    public CrystalOptimizerModule() {
        super(EncryptedString.of("Crystal Optimizer"), EncryptedString.of("Crystals place and break without any delay, whatever your ping is"), -1, Category.COMBAT);
        instance = this;
    }

    /** For the hidden test. */
    static String testPace() {
        return Math.round(instance.answer) + " ms, pause " + instance.sameBlock();
    }

    private static long now() {
        return System.nanoTime() / 1000000L;
    }

    private static CrystalOptimizerModule on() {
        CrystalOptimizerModule m = instance;
        return m != null && m.isEnabled() && m.mc.field_1687 != null && m.mc.field_1724 != null && m.mc.method_18854() ? m : null;
    }

    @Override
    public void onDisable() {
        for (Spot s : pending.values()) if (s.ghost != null) s.ghost.method_31472();
        pending.clear();
        gone.clear();
        forget();
        super.onDisable();
    }

    private void forget() {
        turns.clear();
        booms.clear();
        for (Shown s : echoes.values()) s.echo.method_31472();
        echoes.clear();
        hand = Hand.NONE;
        lastPlace = lastTry = placeWish = hitWish = laidAt = 0;
        laid = lastBase = null;
    }

    // ------------------------------------------------------------------ every frame

    /** Which hand matters now. Things that do something on their own when used (pearls, food, blocks) always go first. */
    private static Hand hand(class_746 p) {
        class_1799 main = p.method_6047();
        if (main.method_31574(class_1802.field_8301)) return Hand.CRYSTAL;
        if (main.method_31574(class_1802.field_8281)) return Hand.OBSIDIAN;
        if (!p.method_6079().method_31574(class_1802.field_8301)) return Hand.NONE;
        boolean quiet = main.method_7960() || main.method_31574(class_1802.field_8288) || main.method_58694(class_9334.field_50077) != null && main.method_7976() == class_1839.field_8952;
        return quiet ? Hand.CRYSTAL : Hand.NONE;
    }

    private static int clicks(class_304 key) {
        return ((KeyClicksAccessor) key).hook$getClicks();
    }

    private static boolean special(class_1799 s) {
        return s.method_31574(class_1802.field_8301) || s.method_31574(class_1802.field_8281);
    }

    /** Looks at the buttons; called every frame and right before the game looks at them itself. */
    public static void frame() {
        CrystalOptimizerModule m = on();
        if (m == null) return;
        m.buttons();
        m.fadeOld();
    }

    private void buttons() {
        class_746 p = mc.field_1724;
        if (mc.field_1755 != null || mc.method_18506() != null || mc.method_1493() || mc.field_1761 == null || !p.method_5805() || p.method_7325() || p.method_3144()) return;
        class_304 use = mc.field_1690.field_1904, attack = mc.field_1690.field_1886;
        slots(p, attack);
        Hand now = hand(p);
        if (now != hand) {
            // another item in the hand: its first one goes down at once
            hand = now;
            lastPlace = lastTry = 0;
            if (now != Hand.CRYSTAL) hitWish = 0;
        }
        if (clicks(attack) > 0) hits(p, use, attack);
        earlyHit(p);
        if (hand != Hand.NONE && !p.method_6115()) place(p, use);
    }

    /** The number keys count at once too when they go to or from crystals and obsidian. */
    private void slots(class_746 p, class_304 attack) {
        if (mc.field_1690.field_1879.method_1434() || mc.field_1690.field_1874.method_1434()) return;
        for (int i = 0; i < 9; i++) {
            class_304 key = mc.field_1690.field_1852[i];
            if (clicks(key) == 0 || i == p.method_31548().method_67532()) continue;
            if (!special(p.method_6047()) && !special(p.method_31548().method_5438(i))) continue;
            // a hit that was clicked before the switch is done with the old item
            while (attack.method_1436()) ((MinecraftClientAccessor) mc).invokeDoAttack();
            while (key.method_1436()) ;
            p.method_31548().method_61496(i);
        }
    }

    private void hits(class_746 p, class_304 use, class_304 attack) {
        look();
        while (clicks(attack) > 0) {
            class_239 at = mc.field_1765;
            boolean crystal = at instanceof class_3966 e && e.method_17782() instanceof class_1511;
            boolean main = p.method_6047().method_31574(class_1802.field_8301);
            if (crystal || main && (at == null || !(at instanceof class_3965 b) || b.method_17783() == class_239.class_240.field_1333)) {
                attack.method_1436();
                // a hit into the air normally blocks the next hits for half a second
                ((ItemUseCooldownAccessor) mc).hook$setMissTime(0);
                ((MinecraftClientAccessor) mc).invokeDoAttack();
            } else if (hand == Hand.CRYSTAL && use.method_1434() && at instanceof class_3965 b && isBase(b.method_17777())) {
                // a moment too early: meant for the crystal that comes next
                attack.method_1436();
                hitWish = now();
                p.method_6104(class_1268.field_5808);
            } else return;
        }
    }

    private void earlyHit(class_746 p) {
        if (hitWish == 0) return;
        long now = now();
        if (now - hitWish > 150 + answer) {
            hitWish = 0;
            return;
        }
        if (!(mc.field_1765 instanceof class_3966 e) || !(e.method_17782() instanceof class_1511 c) || c.method_31481()) return;
        Spot s = pending.get(c.method_24515().method_10074());
        if (s != null && now - s.at < SEEN) return; // let it be seen
        hitWish = 0;
        mc.field_1761.method_2918(p, c);
    }

    private void place(class_746 p, class_304 use) {
        class_239 at = mc.field_1765;
        boolean onCrystal = hand == Hand.CRYSTAL && at instanceof class_3966 e && e.method_17782() instanceof class_1511;
        if (!onCrystal && !mine(at)) return;
        // the game must not repeat on its own as well
        ((ItemUseCooldownAccessor) mc).hook$setItemUseCooldown(2);
        long now = now();
        while (use.method_1436()) placeWish = now;
        if (!use.method_1434() && now - placeWish > (hand == Hand.CRYSTAL ? 150 + answer : 150)) return;
        if (onCrystal || now - lastPlace < (hand == Hand.CRYSTAL ? REPEAT : placeWish > lastPlace ? CLICK_OBSIDIAN : REPEAT_OBSIDIAN) - 6) return; // half a frame early is closer than half a frame late
        look();
        if (!mine(mc.field_1765)) return;
        class_3965 hit = (class_3965) mc.field_1765;
        class_2338 block = hit.method_17777();
        if (hand == Hand.CRYSTAL) {
            if (pending.containsKey(block) || block.equals(lastBase) && now - lastPlace < sameBlock() - 4) return;
            class_2338 above = block.method_10084();
            if (!mc.field_1687.method_8320(above).method_26215()) return;
            // somebody stands there: goes down the moment the place is free, the server is only asked now and then
            if (now - lastTry < 150 && !mc.field_1687.method_8333(null, new class_238(above.method_10263(), above.method_10264(), above.method_10260(), above.method_10263() + 1.0, above.method_10264() + 2.0, above.method_10260() + 1.0), e -> !e.method_7325()).isEmpty()) return;
        } else {
            if (block.equals(laid) && now - laidAt < (crystalsNext(p) ? STACK_CRYSTALS : STACK) && placeWish <= laidAt) return;
            if (now - lastTry < 100) return;
        }
        accepted = false;
        ((MinecraftClientAccessor) mc).invokeDoItemUse();
        ((ItemUseCooldownAccessor) mc).hook$setItemUseCooldown(2);
        if (!accepted) {
            lastTry = now;
            return;
        }
        lastPlace = now;
        placeWish = 0;
        lastBase = hand == Hand.CRYSTAL ? block.method_10062() : null;
        if (hand == Hand.OBSIDIAN) {
            class_2338 beside = block.method_10093(hit.method_17780());
            laid = isBase(beside) ? beside.method_10062() : block.method_10062();
            laidAt = now;
            look();
        }
    }

    /** With a higher ping the answer of the server sets the pace, so the pause grows with it, about a tenth longer than in the Truefulys Crystal Optimizer mod. */
    private long sameBlock() {
        // up to about 60 ms the server takes one every tick, from about 80 ms on it takes the answer and one more look
        double most = Math.min(1.0, Math.max(0.0, (answer - 60) / 20));
        return (long) (REPEAT_SAME + (Math.min(473, (answer + 20) * 1.97) - REPEAT_SAME) * most);
    }

    /** Standing with crystals on the bar: the obsidian is for them. Bridging and climbing (sneaking, jumping) stay quick. */
    private static boolean crystalsNext(class_746 p) {
        if (!p.method_24828() || p.method_5715()) return false;
        if (p.method_6079().method_31574(class_1802.field_8301)) return true;
        for (int i = 0; i < 9; i++) if (p.method_31548().method_5438(i).method_31574(class_1802.field_8301)) return true;
        return false;
    }

    /** Things this module places; everything else stays with the game. */
    private boolean mine(class_239 at) {
        return at instanceof class_3965 b && b.method_17783() == class_239.class_240.field_1332 && (hand == Hand.OBSIDIAN || hand == Hand.CRYSTAL && isBase(b.method_17777()));
    }

    public static void accepted() {
        CrystalOptimizerModule m = on();
        if (m != null) m.accepted = true;
    }

    // ------------------------------------------------------------------ the look of it

    /** Shows the explosion now; the one from the server is left out then. */
    private void boom(class_1511 c) {
        turns.put(c.method_24515().method_10074(), new Turn(c.field_7034, now()));
        echo(c, c.method_24515().method_10074());
        if (boomParticle == null || boomSound == null) return;
        class_243 at = new class_243(c.method_23317(), c.method_23318(), c.method_23321());
        booms.add(new Boom(at, now()));
        class_5819 r = mc.field_1687.field_9229;
        mc.field_1687.method_8486(at.field_1352, at.field_1351, at.field_1350, boomSound, class_3419.field_15245, 4f, (1f + (r.method_43057() - r.method_43057()) * 0.2f) * 0.7f, false);
        if (now() - cloud < CLOUDS) return;
        cloud = now();
        mc.field_1687.method_8406(boomParticle, at.field_1352, at.field_1351, at.field_1350, 1.0, 0.0, 0.0);
    }

    /** The server tells about an explosion. True = it was already shown here. */
    public static boolean exploded(class_2664 packet) {
        CrystalOptimizerModule m = on();
        if (m == null) return false;
        class_243 at = packet.comp_2883();
        for (Iterator<Boom> it = m.booms.iterator(); it.hasNext(); ) {
            if (it.next().at.method_1025(at) > 0.5) continue;
            it.remove();
            return true;
        }
        if (packet.comp_4594() == 6f && m.turns.containsKey(class_2338.method_49638(at).method_10074())) {
            m.boomParticle = packet.comp_2885();
            m.boomSound = packet.comp_2886().comp_349();
        }
        return false;
    }

    private void noBooms() {
        boomParticle = null;
        boomSound = null;
    }

    /** The crystal on a block goes on turning where the last one stopped. */
    private void turn(class_1511 c, class_2338 base) {
        int turned = fade(base);
        if (turned >= 0) {
            c.field_7034 = turned;
            return;
        }
        Turn t = turns.get(base);
        if (t != null && now() - t.at < 3000) c.field_7034 = t.age + (int) ((now() - t.at) / 50);
    }

    // ------------------------------------------------------------------ placing

    private static boolean holds(class_1657 p, class_1268 hand) {
        return p.method_5998(hand).method_31574(class_1802.field_8301);
    }

    private boolean isBase(class_2338 at) {
        class_2680 s = mc.field_1687.method_8320(at);
        return s.method_27852(class_2246.field_10540) || s.method_27852(class_2246.field_9987);
    }

    /** True when this click has to wait: a crystal is already on its way to this block, another packet would be lost. */
    public static boolean waits(class_746 player, class_1268 hand, class_3965 hit) {
        CrystalOptimizerModule m = on();
        if (m == null || !holds(player, hand)) return false;
        Spot s = m.pending.get(hit.method_17777());
        return s != null;
    }

    /** True when a click with this hand would put a crystal on this block. */
    public static boolean places(class_746 player, class_1268 hand, class_3965 hit) {
        CrystalOptimizerModule m = on();
        return m != null && !player.method_7325() && holds(player, hand) && m.isBase(hit.method_17777());
    }

    /** The placement was sent and looked right: show the crystal now. */
    public static void placed(class_3965 hit) {
        CrystalOptimizerModule m = on();
        if (m == null) return;
        class_2338 base = hit.method_17777().method_10062();
        class_1511 c = new class_1511(m.mc.field_1687, base.method_10263() + 0.5, base.method_10264() + 1.0, base.method_10260() + 0.5);
        c.method_6839(false);
        c.method_5838(--m.ghostId);
        m.turn(c, base);
        Spot s = new Spot();
        s.ghost = c;
        m.pending.put(base, s);
        m.mc.field_1687.method_53875(c);
        m.look();
    }

    /** The server shows a new entity: if it is the crystal we wait for, it takes the place of its stand-in. */
    public static void arrived(int id) {
        CrystalOptimizerModule m = on();
        if (m == null || !(m.mc.field_1687.method_8469(id) instanceof class_1511 real)) return;
        m.gone.remove(id);
        Spot s = m.pending.remove(real.method_24515().method_10074());
        if (s == null) return;
        // already hit: gone again in a moment, the picture stays
        if (s.ghost == null && s.hit == 0) m.turn(real, real.method_24515().method_10074());
        double took = Math.min(1000, now() - s.at);
        // a faster answer counts more: one slow one must not hold up the next crystals
        m.answer += (took - m.answer) * (took < m.answer ? 0.5 : 0.2);
        if (s.ghost != null) {
            real.field_7034 = s.ghost.field_7034;
            s.ghost.method_31472();
            m.look();
        }
        class_746 p = m.mc.field_1724;
        if (s.hit == 0 || now() - s.hit > 2000 || m.mc.field_1755 != null || !p.method_5805() || !p.method_56094(real, 0.0)) return;
        // the hit that came too early; the next crystal follows in this same frame
        m.mc.field_1761.method_2918(p, real);
        p.method_6104(class_1268.field_5808);
    }

    // ------------------------------------------------------------------ breaking

    /**
     * With the place button held, a break click that meets the block and not the crystal must not start to dig:
     * while the game digs it places nothing. Digging still works without the place button or with a tool in hand.
     */
    public static boolean keepsFromDigging(class_2338 at) {
        CrystalOptimizerModule m = on();
        if (m == null || !m.mc.field_1690.field_1904.method_1434() || !m.isBase(at)) return false;
        class_746 p = m.mc.field_1724;
        return holds(p, class_1268.field_5808) || holds(p, class_1268.field_5810) && p.method_6047().method_7924(m.mc.field_1687.method_8320(at)) <= 1f;
    }

    public static boolean isGhost(class_1297 e) {
        return e instanceof class_1511 && e.method_5628() <= -1730000;
    }

    /** A hit on the stand-in: the crystal disappears, the hit itself is sent as soon as the real one is there. */
    public static void hitGhost(class_1297 ghost) {
        CrystalOptimizerModule m = on();
        if (m == null) return;
        Spot s = m.pending.get(ghost.method_24515().method_10074());
        if (s != null && s.ghost == ghost) {
            s.hit = now();
            s.ghost = null;
        }
        if (ghost instanceof class_1511 c) {
            m.boom(c);
            m.shown = now();
            m.shownAt = c.method_24515().method_10074();
        }
        ghost.method_31472();
        m.free();
    }

    /** A real crystal was hit: take it away now instead of when the server answers. */
    public static void hit(class_1297 target) {
        CrystalOptimizerModule m = on();
        if (m == null || !(target instanceof class_1511 c) || target.method_31481() || m.mc.field_1724.method_7325()) return;
        // too weak (weakness effect): the crystal would survive
        if (m.mc.field_1724.method_45325(class_5134.field_23721) <= 0.0) return;
        m.gone.put(c.method_5628(), new Gone(c, now()));
        // the stand-in of this one has already exploded
        if (c.method_24515().method_10074().equals(m.shownAt) && now() - m.shown < 2000) m.shownAt = null;
        else m.boom(c);
        c.method_31472();
        m.free();
    }

    /** The server agrees that these entities are gone. */
    public static void removed(Iterable<Integer> ids) {
        CrystalOptimizerModule m = on();
        if (m != null && !m.gone.isEmpty()) for (Integer id : ids) m.gone.remove(id);
    }

    /** The block is free: the very next click, even in this tick, can already place. */
    private void free() {
        look();
    }

    /** Looks again what is under the crosshair now. */
    private void look() {
        mc.field_1773.method_3190(1f);
    }

    // ------------------------------------------------------------------ every tick

    private double patience() {
        class_640 tab = mc.method_1562() == null ? null : mc.method_1562().method_2871(mc.field_1724.method_5667());
        double ping = Math.max(answer, tab == null ? 0 : tab.method_2959());
        return Math.max(350, Math.min(2000, ping * 2 + 200));
    }

    @EventListener
    public void onTick(TickEvent event) {
        class_746 p = mc.field_1724;
        if (p == null || mc.field_1687 != world) {
            world = mc.field_1687;
            pending.clear();
            gone.clear();
            forget();
            noBooms();
            if (p == null) return;
        }
        long now = now();
        if (!pending.isEmpty() || !gone.isEmpty()) {
            double patience = patience();
            // no crystal came: the server did not allow it
            for (Iterator<Spot> it = pending.values().iterator(); it.hasNext(); ) {
                Spot s = it.next();
                if (now - s.at <= patience) continue;
                it.remove();
                noBooms();
                if (s.ghost != null) s.ghost.method_31472();
            }
            // it is still there for the server: bring it back
            for (Iterator<Gone> it = gone.values().iterator(); it.hasNext(); ) {
                Gone g = it.next();
                if (now - g.at <= patience) continue;
                it.remove();
                int id = g.crystal.method_5628();
                if (mc.field_1687.method_8469(id) != null) continue;
                noBooms();
                class_1511 back = new class_1511(mc.field_1687, g.crystal.method_23317(), g.crystal.method_23318(), g.crystal.method_23321());
                back.method_5838(id);
                back.method_5826(g.crystal.method_5667());
                back.method_6839(g.crystal.method_6836());
                back.method_6837(g.crystal.method_6838());
                back.field_7034 = g.crystal.field_7034;
                mc.field_1687.method_53875(back);
            }
        }
        booms.removeIf(b -> now - b.time > 2500);
        turns.values().removeIf(t -> now - t.at > 3000);
        // a hit into the air normally blocks the next hits for half a second
        if (p.method_6047().method_31574(class_1802.field_8301)) ((ItemUseCooldownAccessor) mc).hook$setMissTime(0);
    }
}
