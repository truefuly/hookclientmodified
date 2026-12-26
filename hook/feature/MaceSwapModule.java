package hook.feature;

import hook.event.EventListener;
import hook.event.events.AttackEvent;
import hook.event.events.Render3DEvent;
import hook.event.events.TickEvent;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.MinMaxSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.utils.EnchantmentUtil;
import hook.utils.EncryptedString;
import hook.utils.InventoryUtil;
import net.minecraft.class_124;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1294;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_1893;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_2561;
import net.minecraft.class_746;
import net.minecraft.class_9362;

/**
 * Mace Swap with the Silent Client "Stun Slam": one left click while falling far enough for a smash swaps
 * to the preferred mace and hits. With Stun Slam on, a shielding target first gets the axe (shield disable),
 * then the mace follows up. The mace always lands before the fall ends, whatever the fall speed and delay are,
 * and a click that comes a moment too early in a fast fall waits for the target. Ground hits stay vanilla unless "Only Smash Hits" is off.
 */
public final class MaceSwapModule extends Module {
    private final hook.module.setting.NumberSetting speed = hook.module.setting.NumberSetting.speed(9.0);
    public enum Preferred { Density, Breach, WindBurst }

    private final ModeSetting<Preferred> preferred = new ModeSetting<>(EncryptedString.of("Preferred Mace"), Preferred.Density, Preferred.class);
    private final BooleanSetting onlySmash = new BooleanSetting(EncryptedString.of("Only Smash Hits"), true).setDescription(EncryptedString.of("Only swap while falling fast enough for a mace smash"));
    private final BooleanSetting onlyPlayers = new BooleanSetting(EncryptedString.of("Only Players"), false);
    private final BooleanSetting stunSlam = new BooleanSetting(EncryptedString.of("Stun Slam"), true).setDescription(EncryptedString.of("Shielding target: axe hit to disable the shield, then the mace slam"));
    /** Time between the axe hit and the mace hit in game ticks (1 tick = 50 ms), rolled anew for every slam; fractions work, it is checked every frame. */
    private final MinMaxSetting stunDelay = new MinMaxSetting(EncryptedString.of("Axe To Mace Delay"), 0.0, 5.0, 0.05, 1.2, 1.9);
    private final NumberSetting holdTime = (NumberSetting) new NumberSetting(EncryptedString.of("Mace Hold Time"), 1.0, 10.0, 3.0, 1.0).setDescription(EncryptedString.of("Ticks the mace stays selected after the hit"));
    private final BooleanSetting switchBack = new BooleanSetting(EncryptedString.of("Switch Back"), true);
    private final BooleanSetting messages = new BooleanSetting(EncryptedString.of("Status Messages"), true).setDescription(EncryptedString.of("Shows what happened in the action bar"));

    private static boolean maceFollowUp;
    private static MaceSwapModule instance;
    /** True while this module sends its own stun slam hits (axe and mace). */
    private static boolean slamming;
    private class_1297 slamTarget;
    private int slamTicks = -1;
    /** A shielding target right below that was clicked before it came into reach. */
    private class_1309 armed;
    private int armedTicks;
    /** System.nanoTime() at which the mace hit goes out. */
    private long slamAt;
    private int slamOriginal = -1;
    private int returnSlot = -1;
    private int returnTicks;
    private final BooleanSetting ignoreFriends = hook.manager.Friends.setting(true, "Does not swap when you hit a friend");

    public MaceSwapModule() {
        super(EncryptedString.of("Mace Swap"), EncryptedString.of("Swaps to your mace for smash hits, with optional Stun Slam against shields"), -1, Category.COMBAT);
        this.holdTime.follow(this.speed, 2, 8);
        this.stunDelay.setDescription(EncryptedString.of("Stun Slam: ticks between the axe hit and the mace hit, from - to (1 tick = 50 ms). Every slam picks a new random time in between, and the mace comes earlier if you would land first"));
        this.addSettings(this.preferred, this.onlySmash, this.onlyPlayers, this.ignoreFriends, this.stunSlam, this.stunDelay, this.speed, this.switchBack, this.messages);
        hook.module.setting.SettingVisibility.set(this.stunDelay, this.stunSlam::getValue);
        this.moreSettings(this.messages);
        instance = this;
    }

    /** True while a stun slam / mace hit is running or the mace is still held: Shield Breaker stays out of it. */
    public static boolean isBusy() {
        MaceSwapModule m = instance;
        return maceFollowUp || slamming || m != null && m.isEnabled() && (m.slamTarget != null || m.armed != null || m.returnSlot >= 0);
    }

    /** True when this hit will be handled as a mace hit (mace module on, mace in hotbar, falling for a smash). */
    public static boolean handlesAirHit() {
        MaceSwapModule m = instance;
        if (m == null || !m.isEnabled() || m.mc.field_1724 == null) return false;
        if (m.findMace() < 0) return false;
        return !m.onlySmash.getValue() || class_9362.method_58659(m.mc.field_1724);
    }

    /** True while a smash hit may be wanted: No Fall must not end the fall then. */
    public static boolean needsFall() {
        MaceSwapModule m = instance;
        return m != null && m.isEnabled() && m.mc.field_1724 != null && m.findMace() >= 0;
    }

    /** Hands a pending switch-back slot over to another module (so only one of them swaps back). */
    public static int takeReturnSlot() {
        MaceSwapModule m = instance;
        if (m == null || m.returnSlot < 0) return -1;
        int slot = m.returnSlot;
        m.returnSlot = -1;
        return slot;
    }

    /** True while the mace hit of a stun slam is being sent (Shield Breaker must not swap to the axe then). */
    public static boolean isMaceFollowUp() {
        return maceFollowUp;
    }

    @Override
    public void onEnable() {
        this.reset();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        if (this.slamTarget != null && this.mc.field_1724 != null && this.switchBack.getValue() && this.slamOriginal >= 0) {
            InventoryUtil.swap(this.slamOriginal);
        }
        this.reset();
        super.onDisable();
    }

    private void reset() {
        this.slamTarget = null;
        this.armed = null;
        this.slamTicks = -1;
        this.slamOriginal = -1;
        this.returnSlot = -1;
        this.returnTicks = 0;
    }

    @EventListener
    public void onAttack(AttackEvent event) {
        class_746 player = this.mc.field_1724;
        if (player == null || this.mc.field_1761 == null || this.mc.field_1755 != null) {
            return;
        }
        if (this.slamTarget != null || this.armed != null) {
            event.cancel();
            return;
        }
        class_1297 aimed = this.mc.field_1692;
        if (!(aimed instanceof class_1309 target) || aimed == player || !target.method_5805()) {
            this.armed = this.upcoming(player);
            if (this.armed != null) {
                this.armedTicks = 0;
                event.cancel();
            }
            return;
        }
        if (this.onlyPlayers.getValue() && !(target instanceof class_1657)) {
            return;
        }
        if (hook.manager.Friends.skip(this.ignoreFriends, target)) return;
        this.strike(player, target, event);
    }

    /** Hits the target with the mace, or with the axe first if it is shielding. {@code event} is null when no click is behind it right now. */
    private void strike(class_746 player, class_1309 target, AttackEvent event) {
        boolean smash = class_9362.method_58659(player);
        int axe = this.stunSlam.getValue() && ShieldBreakerModule.isShielding(target) ? ShieldBreakerModule.findAxeSlot() : -1;
        // a slam may start a little early: the axe does not need the fall, only the mace does
        if (this.onlySmash.getValue() && !smash && !(axe >= 0 && this.willSmash(player))) {
            return;
        }
        int mace = this.findMace();
        if (mace < 0) {
            if (smash) this.message("No mace in hotbar", class_124.field_1061);
            return;
        }
        int selected = player.method_31548().method_67532();
        int breakerOriginal = ShieldBreakerModule.takeOver();
        int original = this.returnSlot >= 0 ? this.returnSlot : breakerOriginal >= 0 ? breakerOriginal : selected;
        this.returnSlot = -1;

        if (axe >= 0) {
            if (event != null) event.cancel();
            InventoryUtil.swap(axe);
            slamming = true;
            try {
                this.attack(target);
            } finally {
                slamming = false;
            }
            // the mace slam follows after a new random time out of "Axe To Mace Delay"
            this.slamTarget = target;
            this.slamTicks = 0;
            this.lookedAway = 0L;
            this.slamAt = System.nanoTime() + Math.round(this.stunDelay.getRandomDoubleInRange() * 50_000_000.0);
            this.slamOriginal = original;
            return;
        }
        if (event == null) {
            InventoryUtil.swap(mace);
            this.maceAttack(target);
        } else if (mace != selected) {
            // vanilla's attack right after this syncs the new slot and hits with the mace
            InventoryUtil.swap(mace);
        }
        if (smash) this.message(this.maceName(mace) + " slam", class_124.field_1075);
        this.queueReturn(original);
    }

    @EventListener
    public void onTick(TickEvent event) {
        class_746 player = this.mc.field_1724;
        if (player == null) {
            this.reset();
            return;
        }
        if (this.returnSlot >= 0) {
            if (this.returnTicks > 0) {
                --this.returnTicks;
            } else {
                if (player.method_31548().method_67532() != this.returnSlot) InventoryUtil.swap(this.returnSlot);
                this.returnSlot = -1;
            }
        }
        // both run before this tick's move goes out, so the server still counts the fall
        if (this.slamTarget != null) ++this.slamTicks;
        if (this.armed != null) this.tryArmed(player, true);
        this.fireSlam(true);
    }

    @EventListener
    public void onFrame(Render3DEvent event) {
        if (this.armed != null && this.mc.field_1724 != null) this.tryArmed(this.mc.field_1724, false);
        this.fireSlam(false);
    }

    /** The speed one tick later, as vanilla slows and pulls it. */
    private static class_243 nextSpeed(class_746 player, class_243 v) {
        double gravity = player.method_56989();
        if (v.field_1351 <= 0.0 && player.method_6059(class_1294.field_5906)) gravity = Math.min(gravity, 0.01);
        return new class_243(v.field_1352 * 0.91, (v.field_1351 - gravity) * 0.98, v.field_1350 * 0.91);
    }

    /** True when a move down by {@code v} ends the fall (ground, or a liquid). */
    private boolean lands(class_746 player, class_238 box, class_243 v) {
        if (v.field_1351 >= 0.0) return false;
        class_238 way = box.method_1012(0.0, v.field_1351, 0.0);
        return !this.mc.field_1687.method_8587(player, way) || this.mc.field_1687.method_22345(way);
    }

    /** True if the fall gets long enough for a smash before it ends. */
    private boolean willSmash(class_746 player) {
        if (player.method_24828() || player.method_6128() || player.method_5799()) return false;
        // the game never counts a fall with these two
        if (player.method_6059(class_1294.field_5906) || player.method_6059(class_1294.field_5902)) return false;
        class_238 box = player.method_5829();
        class_243 v = player.method_18798();
        double fall = player.field_6017;
        for (int i = 0; i < 10; ++i) {
            if (fall > 1.5) return true;
            if (this.lands(player, box, v)) return false;
            if (v.field_1351 < 0.0) fall -= v.field_1351;
            box = box.method_997(v);
            v = nextSpeed(player, v);
        }
        return false;
    }

    private static double distance(class_243 eye, class_1297 target) {
        return Math.sqrt(target.method_5829().method_49271(eye));
    }

    /** Is the target under the crosshair somewhere on the way from {@code eye} along {@code move}? */
    private static boolean meets(class_243 eye, class_243 move, class_243 look, double reach, class_238 box) {
        for (int i = 0; i <= 8; ++i) {
            class_243 from = eye.method_1019(move.method_1021(i / 8.0));
            if (box.method_1006(from) || box.method_992(from, from.method_1019(look.method_1021(reach))).isPresent()) return true;
        }
        return false;
    }

    /** The shielding target the player is falling onto and will have in reach within the next ticks, or null. */
    private class_1309 upcoming(class_746 player) {
        if (!this.stunSlam.getValue() || player.method_24828() || player.method_18798().field_1351 > -0.4 || player.method_6128()) return null;
        if (this.findMace() < 0 || ShieldBreakerModule.findAxeSlot() < 0 || !class_9362.method_58659(player) && !this.willSmash(player)) return null;
        class_243 v = player.method_18798();
        class_243 look = player.method_5828(1.0f);
        double reach = player.method_55755();
        java.util.List<class_1309> near = this.mc.field_1687.method_8390(class_1309.class, player.method_5829().method_1012(v.field_1352 * 8, v.field_1351 * 8, v.field_1350 * 8).method_1014(5.0), t ->
                t != player && t.method_5805() && ShieldBreakerModule.isShielding(t) && (!this.onlyPlayers.getValue() || t instanceof class_1657)
                && !hook.manager.Friends.skip(this.ignoreFriends, t) && player.method_6057(t));
        if (near.isEmpty()) return null;
        class_238 box = player.method_5829();
        class_243 eye = player.method_33571();
        for (int i = 0; i < 6; ++i) {
            for (class_1309 t : near) if (meets(eye, v, look, reach, t.method_5829().method_1014(0.1))) return t;
            if (this.lands(player, box, v)) return null;
            box = box.method_997(v);
            eye = eye.method_1019(v);
            v = nextSpeed(player, v);
        }
        return null;
    }

    /** A click that came too early in a fast fall: hits as soon as the crosshair is on the target. */
    private void tryArmed(class_746 player, boolean beforeMove) {
        class_1309 target = this.armed;
        if (beforeMove) ++this.armedTicks;
        if (this.armedTicks > 16 || this.slamTarget != null || this.mc.field_1755 != null || player.method_24828() || !target.method_5805() || target.method_31481()) {
            this.armed = null;
            return;
        }
        boolean hit = this.mc.field_1692 == target;
        if (!hit && beforeMove) {
            // the next move may carry us past it or onto the ground before a frame sees it
            class_243 v = player.method_18798();
            class_243 eye = player.method_33571();
            class_243 look = player.method_5828(1.0f);
            double reach = player.method_55755();
            class_238 box = target.method_5829();
            hit = meets(eye, v, look, reach, box) && distance(eye, target) < 5.9 && player.method_6057(target)
                    && (this.lands(player, player.method_5829(), v) || !meets(eye.method_1019(v), class_243.field_1353, look, reach, box));
        }
        if (!hit) return;
        this.armed = null;
        this.strike(player, target, null);
    }

    /** True when the coming move ends the fall or takes the target out of reach: the mace has to hit now. */
    private boolean lastChance(class_746 player, class_1297 target) {
        class_243 v = player.method_18798();
        if (this.lands(player, player.method_5829(), v)) return true;
        double reach = player.method_55755();
        class_243 eye = player.method_33571();
        return distance(eye, target) <= reach && distance(eye.method_1019(v), target) > reach;
    }

    /** How long the mace waits for a view that left the target, in ns (4 ticks). */
    private static final long LOOK_BACK = 200_000_000L;
    private long lookedAway;
    /** For the test: when the last mace hit of a stun slam went out. */
    static long maceSentAt;

    /** Is the crosshair on the target right now? Taken from the view of this very moment, along the way of the last move and, right before a move, of the coming one. */
    private boolean looksAt(class_746 player, class_1297 target, boolean beforeMove) {
        class_243 look = player.method_5828(1.0f);
        class_243 eye = player.method_33571();
        class_238 box = target.method_5829();
        class_243 came = new class_243(player.method_23317() - player.field_6014, player.method_23318() - player.field_6036, player.method_23321() - player.field_5969);
        class_238 before = box.method_989(target.field_6014 - target.method_23317(), target.field_6036 - target.method_23318(), target.field_5969 - target.method_23321());
        // the picture is between the last two ticks, so both places of the target count
        boolean on = faces(eye.method_1020(came), came, look, before) || faces(eye, beforeMove && !this.lands(player, player.method_5829(), player.method_18798()) ? player.method_18798() : class_243.field_1353, look, box);
        return on && player.method_6057(target);
    }

    /** Like meets, but the view has to really point at the body: not just cut a corner of a head right under the eyes, or anything from inside it. */
    private static boolean faces(class_243 eye, class_243 move, class_243 look, class_238 box) {
        for (int i = 0; i <= 8; ++i) {
            class_243 from = eye.method_1019(move.method_1021(i / 8.0)), to = from.method_1019(look.method_1021(6.0));
            class_243 in = box.method_1005().method_1020(from);
            boolean inside = box.method_1006(from), ahead = in.method_1033() < 0.05 || in.method_1026(look) > 0.64 * in.method_1033();
            if (inside && ahead) return true;
            if (inside) continue;
            java.util.Optional<class_243> front = box.method_992(from, to);
            if (front.isEmpty()) continue;
            if (ahead) return true;
            java.util.Optional<class_243> back = box.method_992(to, from);
            if (back.isPresent() && back.get().method_1022(front.get()) > 0.6) return true;
        }
        return false;
    }

    /** Sends the mace hit of a stun slam once its delay is over, or just before the fall ends. */
    private void fireSlam(boolean beforeMove) {
        class_746 player = this.mc.field_1724;
        if (this.slamTarget == null || player == null) return;
        boolean due = System.nanoTime() - this.slamAt >= 0;
        // due but not falling far enough yet: a slow fall gets a few more ticks
        if (due && !player.method_24828() && this.slamTicks < 30 && !class_9362.method_58659(player) && this.willSmash(player)) due = false;
        if (!due && !(beforeMove && !player.method_24828() && this.lastChance(player, this.slamTarget))) return;
        class_1297 target = this.slamTarget;
        int original = this.slamOriginal;
        // looked away for a moment and the fall is over by now: a mace without the fall is worth nothing
        boolean late = this.lookedAway != 0L && !class_9362.method_58659(player);
        if (late || !this.looksAt(player, target, beforeMove)) {
            // turned away since the axe hit: no mace. A short slip may still come back, after that the slam is over
            if (this.lookedAway == 0L) this.lookedAway = System.nanoTime();
            boolean over = late || player.method_24828() || System.nanoTime() - this.lookedAway > LOOK_BACK || target.method_31481() || !target.method_5805();
            if (!over) return;
            this.slamTarget = null;
            this.lookedAway = 0L;
            if (System.getProperty("hook.carttest") != null) System.out.println("CARTTEST STUNSLAM no mace, not looking at the target");
            if (this.switchBack.getValue() && original >= 0) InventoryUtil.swap(original);
            return;
        }
        this.slamTarget = null;
        this.lookedAway = 0L;
        int mace = this.findMace();
        if (target.method_31481() || !target.method_5805() || distance(player.method_33571(), target) > 5.9 || mace < 0 || this.mc.field_1761 == null) {
            if (this.switchBack.getValue() && original >= 0) InventoryUtil.swap(original);
            return;
        }
        if (System.getProperty("hook.carttest") != null) System.out.println("CARTTEST STUNSLAM mace hit " + (System.nanoTime() - this.slamAt) / 1.0E6 + " ms after the set delay");
        maceSentAt = System.nanoTime(); if (Boolean.getBoolean("hook.slam.see")) System.out.println("CARTTEST STUNSLAM sees from " + player.method_33571() + " look " + player.method_5828(1.0f) + " pitch " + player.method_36455() + " box " + target.method_5829() + " move " + player.method_18798() + " before " + beforeMove);
        InventoryUtil.swap(mace);
        this.maceAttack(target);
        this.message("Shield break + " + this.maceName(mace) + " slam", class_124.field_1075);
        this.queueReturn(original);
    }

    private void attack(class_1297 target) {
        this.mc.field_1761.method_2918(this.mc.field_1724, target);
        this.mc.field_1724.method_6104(class_1268.field_5808);
    }

    private void maceAttack(class_1297 target) {
        maceFollowUp = true;
        try {
            this.attack(target);
        } finally {
            maceFollowUp = false;
        }
    }

    private void queueReturn(int slot) {
        if (this.switchBack.getValue() && slot >= 0 && slot < 9) {
            this.returnSlot = slot;
            this.returnTicks = this.holdTime.getIntValue();
        }
    }

    private int findMace() {
        int fallback = -1;
        for (int slot = 0; slot < 9; ++slot) {
            class_1799 stack = this.mc.field_1724.method_31548().method_5438(slot);
            if (stack.method_7960() || stack.method_7909() != class_1802.field_49814) continue;
            if (fallback < 0) fallback = slot;
            if (this.hasPreferred(stack)) return slot;
        }
        return fallback;
    }

    private boolean hasPreferred(class_1799 stack) {
        return switch ((Preferred) this.preferred.getValue()) {
            case Density -> EnchantmentUtil.hasEnchantment(stack, class_1893.field_50157);
            case Breach -> EnchantmentUtil.hasEnchantment(stack, class_1893.field_50158);
            case WindBurst -> EnchantmentUtil.hasEnchantment(stack, class_1893.field_50159);
        };
    }

    private String maceName(int slot) {
        class_1799 stack = this.mc.field_1724.method_31548().method_5438(slot);
        if (!this.hasPreferred(stack)) return "Mace";
        return this.preferred.getValue() == Preferred.WindBurst ? "Wind Burst" : this.preferred.getValue().name();
    }

    private void message(String text, class_124 color) {
        if (this.messages.getValue() && this.mc.field_1724 != null) {
            this.mc.field_1724.method_7353(class_2561.method_43470(text).method_27692(color), true);
        }
    }
}
