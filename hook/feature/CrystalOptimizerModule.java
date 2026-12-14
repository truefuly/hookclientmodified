package hook.feature;

import hook.event.EventListener;
import hook.event.events.TickEvent;
import hook.mixin.ItemUseCooldownAccessor;
import hook.module.Category;
import hook.module.Module;
import hook.utils.EncryptedString;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1511;
import net.minecraft.class_1657;
import net.minecraft.class_1747;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_239;
import net.minecraft.class_2680;
import net.minecraft.class_310;
import net.minecraft.class_3965;
import net.minecraft.class_5134;
import net.minecraft.class_638;
import net.minecraft.class_640;
import net.minecraft.class_746;

/**
 * Takes the waiting out of end crystals. It never clicks for you, it only makes your own clicks count at once:
 * a crystal you hit is gone right away and its block is free in the same tick, a crystal you place is there right away,
 * and a hit or a placement that comes before the server has answered is kept and sent the moment it can work.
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
        /** The player also wants the next one on the same block. */
        boolean again;
    }

    /** A crystal that was hit and taken away before the server said so. */
    private record Gone(class_1511 crystal, long at) {
    }

    private final Map<class_2338, Spot> pending = new HashMap<>();
    private final Map<Integer, Gone> gone = new HashMap<>();
    private class_638 world;
    private int ghostId = -1730000;
    /** How long the server takes to answer, measured on the crystals themselves, in ms. */
    private double answer = 60;

    public CrystalOptimizerModule() {
        super(EncryptedString.of("Crystal Optimizer"), EncryptedString.of("Crystals place and break without any delay, whatever your ping is"), -1, Category.COMBAT);
        instance = this;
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
        super.onDisable();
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
        if (s == null) return false;
        s.again = s.hit != 0;
        return true;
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
        m.answer += (Math.min(1000, now() - s.at) - m.answer) * 0.3;
        if (s.ghost != null) {
            real.field_7034 = s.ghost.field_7034;
            s.ghost.method_31472();
            m.look();
        }
        class_746 p = m.mc.field_1724;
        if (s.hit == 0 || now() - s.hit > 900 || m.mc.field_1755 != null || !p.method_5805() || !p.method_56094(real, 0.0)) return;
        // the hit that came too early
        m.mc.field_1761.method_2918(p, real);
        p.method_6104(class_1268.field_5808);
        if (!s.again && !m.mc.field_1690.field_1904.method_1434()) return;
        class_1268 hand = holds(p, class_1268.field_5808) ? class_1268.field_5808 : class_1268.field_5810;
        if (!holds(p, hand) || p.method_6115() || !(m.mc.field_1765 instanceof class_3965 at) || at.method_17783() != class_239.class_240.field_1332 || !m.isBase(at.method_17777())) return;
        if (m.mc.field_1761.method_2896(p, hand, at).method_23665()) p.method_6104(hand);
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
        ((ItemUseCooldownAccessor) mc).hook$setItemUseCooldown(0);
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
                if (s.ghost != null) s.ghost.method_31472();
            }
            // it is still there for the server: bring it back
            for (Iterator<Gone> it = gone.values().iterator(); it.hasNext(); ) {
                Gone g = it.next();
                if (now - g.at <= patience) continue;
                it.remove();
                int id = g.crystal.method_5628();
                if (mc.field_1687.method_8469(id) != null) continue;
                class_1511 back = new class_1511(mc.field_1687, g.crystal.method_23317(), g.crystal.method_23318(), g.crystal.method_23321());
                back.method_5838(id);
                back.method_5826(g.crystal.method_5667());
                back.method_6839(g.crystal.method_6836());
                back.method_6837(g.crystal.method_6838());
                back.field_7034 = g.crystal.field_7034;
                mc.field_1687.method_53875(back);
            }
        }
        class_1799 main = p.method_6047();
        boolean crystal = main.method_31574(class_1802.field_8301);
        if (!crystal && (!p.method_6079().method_31574(class_1802.field_8301) || main.method_7909() instanceof class_1747)) return;
        // a hit into the air normally blocks the next hits for half a second
        if (crystal) ((ItemUseCooldownAccessor) mc).hook$setMissTime(0);
        // and every placement waits 4 ticks; also right after placing the obsidian
        if (mc.field_1765 instanceof class_3965 at && at.method_17783() == class_239.class_240.field_1332 && isBase(at.method_17777())) ((ItemUseCooldownAccessor) mc).hook$setItemUseCooldown(0);
    }
}
