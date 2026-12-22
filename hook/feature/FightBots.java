package hook.feature;

import hook.manager.Friends;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.Setting;
import hook.utils.EncryptedString;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_9334;
import net.minecraft.class_3489;
import net.minecraft.class_3532;
import net.minecraft.class_1268;
import net.minecraft.class_1294;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_1511;
import net.minecraft.class_1569;
import net.minecraft.class_1657;
import net.minecraft.class_1713;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_238;
import net.minecraft.class_3965;
import net.minecraft.class_239;
import net.minecraft.class_243;

/** The bots that fight on their own: Crystal, Sword, Mace, UHC and SMP. */
public final class FightBots {
    private FightBots() {
    }

    /** Shared: who to fight, running after them, hitting at the right moment, staying alive. */
    abstract static class Fighter extends Bot {
        public enum Choose { Closest, LowestHealth }

        final ModeSetting<Choose> choose = new ModeSetting<>(EncryptedString.of("Target"), Choose.Closest, Choose.class).setDescription(EncryptedString.of("Who it fights first"));
        final NumberSetting chase = num("Chase Range", 4, 64, 24, 1, "How far away a target may be");
        final NumberSetting range = num("Hit Range", 2, 6, 3, 0.1, "From how close it hits. 3 is what the game allows without a longer reach");
        final BooleanSetting mobs = flag("Fight Mobs", false, "Also hostile mobs, good for practice");
        final BooleanSetting friends = Friends.setting(true, "Never fights players on your friends list");
        final BooleanSetting strafe = flag("Strafe", true, "Moves left and right around the target");
        final BooleanSetting crits = flag("Crits", true, "Jumps and hits on the way down for more damage");
        final NumberSetting reaction = num("Reaction Time", 0, 500, 100, 10, "Milliseconds before it hits somebody who just came into reach");
        final BooleanSetting apples = flag("Golden Apples", true, "Eats golden apples when you are low");
        final NumberSetting low = num("Eat At Health", 1, 19, 10, 1, "Eats and heals at this much health");
        final BooleanSetting totem = flag("Keep A Totem", true, "Always a totem in your offhand");
        final Random dice = new Random();
        class_1309 foe;
        int turnAt, side = 1, inReach, hits, lastHit = -100;

        Fighter(String name, String text, net.minecraft.class_1792 tile) {
            super(name, text, tile, true);
            this.stopHealth.getValue(0.0);
        }

        final void fight(Setting... own) {
            List<Setting> l = new ArrayList<>(List.of(this.choose, this.chase, this.range));
            l.addAll(Arrays.asList(own));
            l.addAll(List.of(this.apples, this.low, this.totem, this.mobs, this.friends, this.strafe, this.crits, this.reaction));
            this.settings(l.toArray(new Setting[0]));
            this.hideAdvanced(this.strafe, this.crits, this.reaction);
        }

        String testState() { return this.hits + " hits, " + this.doing; }

        @Override
        int saveTool() { return 0; }

        @Override
        void begin() {
            this.foe = null;
            this.hits = this.applesLeft = 0;
            this.ateAt = this.ranAt = -100;
            this.healing = false;
        }

        private boolean okay(class_1297 e) {
            if (!(e instanceof class_1309 l) || e == this.me || !l.method_5805() || l.method_31481()) return false;
            if (e instanceof class_1657 p) return !p.method_68878() && !p.method_7325() && !Friends.skip(this.friends, p) && dist(spot(e), spot(this.me)) <= this.chase.getValue();
            return this.mobs.getValue() && e instanceof class_1569 && dist(spot(e), spot(this.me)) <= this.chase.getValue();
        }

        private void choose() {
            class_1309 best = null;
            double least = 1.0e9;
            for (class_1297 e : this.world.method_18112()) {
                if (!this.okay(e)) continue;
                class_1309 l = (class_1309) e;
                double v = this.choose.isMode(Choose.LowestHealth) ? l.method_6032() * 10 + dist(spot(l), spot(this.me)) * 0.1 : dist(spot(l), spot(this.me));
                if (l == this.foe) v -= 2; // no jumping between two
                if (v < least) { least = v; best = l; }
            }
            this.foe = best;
        }

        double gap() {
            class_238 b = this.foe.method_5829();
            class_243 e = this.eye();
            return dist(e, new class_243(Math.max(b.field_1323, Math.min(b.field_1320, e.field_1352)), Math.max(b.field_1322, Math.min(b.field_1325, e.field_1351)), Math.max(b.field_1321, Math.min(b.field_1324, e.field_1350))));
        }

        private class_243 was, pace = new class_243(0, 0, 0);

        /** Where they will be when the hit arrives. */
        class_243 chestOf(class_1309 l) { return new class_243(l.method_23317() + this.pace.field_1352, l.method_23318() + l.method_5751() * 0.7, l.method_23321() + this.pace.field_1350); }

        /** Blocks per tick over the ground. */
        double paceOf() { return Math.hypot(this.pace.field_1352, this.pace.field_1350); }

        private void track(class_1309 before) {
            class_243 at = this.foe == null ? null : spot(this.foe);
            boolean same = at != null && this.was != null && before == this.foe && dist(at, this.was) < 2;
            this.pace = same ? new class_243(this.pace.field_1352 * 0.5 + (at.field_1352 - this.was.field_1352) * 0.5, 0, this.pace.field_1350 * 0.5 + (at.field_1350 - this.was.field_1350) * 0.5) : new class_243(0, 0, 0);
            this.was = at;
        }

        static boolean sword(class_1799 s) { return s.method_31573(class_3489.field_42611); }

        static boolean axe(class_1799 s) { return s.method_31573(class_3489.field_42612); }

        static boolean blade(class_1799 s) { return sword(s) || axe(s) || is(s, class_1802.field_49814) || is(s, class_1802.field_8547); }

        /** Sword before axe before anything. */
        boolean weapon() { return this.hold(Fighter::sword) || this.hold(Fighter::axe) || this.hold(Fighter::blade) || true; }

        static boolean apple(class_1799 s) {
            return is(s, class_1802.field_8463) || is(s, class_1802.field_8367);
        }

        double life() { return this.me.method_6032() + this.me.method_6067(); }

        private boolean healing;
        private int applesLeft, ateAt = -100, ranAt = -100;

        /** Extra ways to heal, true while busy. */
        boolean heal() { return false; }

        @Override
        void work() {
            class_1309 before = this.foe;
            if (this.foe != null && !this.okay(this.foe)) this.foe = null;
            if (this.foe == null || this.now % 10 == 0) this.choose();
            this.track(before);
            if (this.totem.getValue()) this.offhand(class_1802.field_8288);
            int stock = this.count(Fighter::apple);
            // one apple at a time: its protection only helps when we hit back while it lasts
            if (stock < this.applesLeft) { this.healing = false; this.ateAt = this.now; }
            this.applesLeft = stock;
            if (this.life() <= this.low.getValue() && this.now - this.ateAt > (this.life() <= 5 ? 20 : 60)) this.healing = true;
            if (this.life() >= Math.min(this.me.method_6063(), this.low.getValue() + 4)) this.healing = false;
            if (this.healing) {
                if (this.heal()) return;
                if (this.apples.getValue() && this.has(Fighter::apple)) {
                    this.doing = "Healing";
                    // very low and somebody on us: a sprint away first, else the hits are faster than the apple
                    if (this.foe != null && this.life() <= 7 && this.gap() < 4 && this.now - this.ranAt > 90) this.ranAt = this.now;
                    if (this.foe != null && this.now - this.ranAt < 22 && !this.me.method_6115()) {
                        float away = this.yawTo(this.chestOf(this.foe)) + 180;
                        for (int a = 25; a <= 125 && !this.safe(away, 6); a += 25) if (this.safe(away + a, 6)) away += a; else if (this.safe(away - a, 6)) away -= a;
                        this.turn(away, 5, 90);
                        this.fwd = this.safe(this.me.method_36454(), 2.5);
                        this.run = this.fwd;
                        // a sprint jump carries four blocks: only with ground behind it
                        this.jump = this.ground() && this.fwd && this.safe(this.me.method_36454(), 6);
                        return;
                    }
                    if (this.foe != null) {
                        this.lookAt(this.chestOf(this.foe), 30);
                        this.back = this.gap() < 6 && this.safe(this.me.method_36454() + 180);
                    }
                    this.consume(Fighter::apple);
                    return;
                }
            }
            if (this.foe == null) {
                this.doing = "Waiting for somebody to fight";
                this.idle();
                return;
            }
            this.doing = "Fighting " + this.foe.method_5477().getString() + ", " + Math.max(1, Math.round(this.foe.method_6032())) + " health";
            this.battle();
        }

        @Override
        boolean gets(class_243 p) { return this.foe == null || this.gap() > 5; }

        void idle() {
        }

        abstract void battle();

        /** Ground (or a small step) in that direction, no lava. */
        boolean safe(float yaw) { return this.safe(yaw, 1.7); }

        boolean safe(float yaw, double far) {
            double a = Math.toRadians(yaw);
            for (double d = 0.6; d < far; d += 0.5) {
                class_2338 p = at(this.me.method_23317() - Math.sin(a) * d, this.me.method_23318() + 0.1, this.me.method_23321() + Math.cos(a) * d);
                boolean floor = false;
                for (int i = 0; i <= 3; i++) {
                    class_2338 q = shift(p, 0, -i, 0);
                    if (SbWorld.lava(this.see(q))) return false;
                    if (!SbWorld.passable(this.world, q)) { floor = true; break; }
                }
                if (!floor) return false;
            }
            return true;
        }

        /** Runs up to the target and stays at this distance, looking at it. */
        void close(double keep) {
            class_243 c = this.chestOf(this.foe);
            double gap = this.gap(), up = this.foe.method_23318() - this.me.method_23318();
            boolean view = this.me.method_6057(this.foe);
            float yaw = this.yawTo(c);
            if (gap > keep + 4 || !view || Math.abs(up) > 1.6 && this.foe.method_24828()) {
                class_2338 t = at(this.foe.method_23317(), this.foe.method_23318() + 0.1, this.foe.method_23321());
                Object key = "foe" + this.foe.method_5628() + (bx(t) >> 1) + "," + (by(t) >> 1) + "," + (bz(t) >> 1);
                Walk w = this.walk(key, f -> dist(mid(f), mid(t)) < Math.max(1.6, keep) && dist(mid(f), mid(t)) < 3, t, false, true);
                if (w == Walk.ON_WAY) return;
            }
            this.lookAt(c, 60);
            if (!this.ground() && !this.wet() && gap < keep) return;
            if (gap > keep - 0.3) {
                this.fwd = this.safe(yaw) || !this.ground();
                this.run = this.me.method_7344().method_7586() > 6;
                // a block in the way
                if (this.me.field_5976 && this.ground()) this.jump = true;
            } else if (gap < keep - 1.2) this.back = this.safe(yaw + 180);
            if (this.strafe.getValue() && gap < keep + 2.5) {
                if (this.now >= this.turnAt) { this.side = -this.side; this.turnAt = this.now + 8 + this.dice.nextInt(16); }
                if (!this.safe(yaw + 90 * this.side)) this.side = -this.side;
                if (this.safe(yaw + 90 * this.side)) { this.right = this.side > 0; this.left = this.side < 0; }
            }
        }

        boolean charged() { return this.me.method_7261(0.5f) >= 0.95f; }

        boolean aimed(double most) {
            class_243 c = this.chestOf(this.foe);
            return Math.abs(class_3532.method_15393(this.yawTo(c) - this.me.method_36454())) < most && Math.abs(this.pitchTo(c) - this.me.method_36455()) < most;
        }

        void hit() {
            this.mc.field_1761.method_2918(this.me, this.foe);
            this.me.method_6104(class_1268.field_5808);
            this.hits++;
            this.lastHit = this.now;
        }

        /** Hits as soon as it is worth it. */
        void strike(boolean crit) {
            boolean reach = this.gap() <= this.range.getValue() && this.me.method_6057(this.foe);
            this.inReach = reach ? this.inReach + 1 : 0;
            if (!reach || this.inReach * 50 <= this.reaction.getValue()) return;
            boolean falling = !this.ground() && this.me.field_6017 > 0 && !this.wet();
            // somebody running by or away is gone before we land: hit now
            boolean fleeting = this.paceOf() > 0.16 && this.gap() > 1.2 || this.gap() > this.range.getValue() - 0.35;
            if (crit && this.crits.getValue() && !this.wet() && !fleeting) {
                float wait = this.me.method_7261(9.0f);
                if (this.ground() && wait >= 1.0f && this.now - this.lastHit > 5) { this.jump = true; return; }
                // rising: wait for the way down
                if (!this.ground() && !falling) return;
                if (falling) this.run = false;
            }
            if (!this.charged() || !this.aimed(this.gap() < 1.5 ? 30 : 16)) return;
            if (falling && this.me.method_5624()) { this.me.method_5728(false); return; } // a sprinting hit is never a crit
            this.hit();
        }

        /** Behind a shield towards us. */
        boolean shielded() {
            if (!(this.foe instanceof class_1657) || !ShieldBreakerModule.isShielding(this.foe)) return false;
            double yaw = Math.toRadians(this.foe.method_5791());
            return (this.me.method_23317() - this.foe.method_23317()) * -Math.sin(yaw) + (this.me.method_23321() - this.foe.method_23321()) * Math.cos(yaw) > 0.0;
        }
    }

    // =================================================================== Sword Bot
    public static final class SwordBot extends Fighter {
        private final BooleanSetting shield = flag("Use Shield", false, "Blocks with a shield between the hits (it takes the place of the totem)");
        private final BooleanSetting axes = flag("Break Shields", true, "Takes an axe when the target blocks");

        public SwordBot() {
            super("Sword Bot", "Runs up to players and fights them with your sword", class_1802.field_8802);
            this.fight(this.shield, this.axes);
        }

        @Override
        void battle() {
            if (this.shield.getValue()) this.offhand(class_1802.field_8255);
            boolean blocks = this.axes.getValue() && this.shielded() && this.has(Fighter::axe);
            if (blocks) this.hold(Fighter::axe); else this.weapon();
            this.close(this.range.getValue() - 0.4);
            boolean rest = this.shield.getValue() && this.gap() < 5 && !this.charged() && is(this.me.method_6079(), class_1802.field_8255) && this.me.method_7261(4.0f) < 0.9f;
            if (rest) {
                if (!this.me.method_6115()) this.mc.field_1761.method_2919(this.me, class_1268.field_5810);
                this.use = true;
                return;
            }
            if (this.me.method_6115()) this.mc.field_1761.method_2897(this.me);
            this.strike(!blocks);
        }
    }

    // =================================================================== Mace Bot
    public static final class MaceBot extends Fighter {
        private final BooleanSetting winds = flag("Wind Charges", true, "Throws a wind charge at the ground to fly up before the smash");
        private final NumberSetting fall = num("Smash From", 1.5, 20, 2, 0.5, "Blocks it must fall before it hits with the mace");
        private final BooleanSetting save = flag("Soft Landing", true, "Throws a wind charge before the ground when the smash missed");
        private int threw = -100;
        private boolean smashed;

        public MaceBot() {
            super("Mace Bot", "Flies up with wind charges and smashes players with the mace", class_1802.field_49814);
            this.fight(this.winds, this.fall, this.save);
            this.crits.setValue(false);
        }

        private static boolean wind(class_1799 s) { return is(s, class_1802.field_49098); }

        @Override
        void battle() {
            double gap = this.gap(), fallen = this.me.field_6017;
            if (this.ground() || this.me.method_18798().field_1351 > 0) this.smashed = false;
            boolean mace = this.has(s -> is(s, class_1802.field_49814)), up = !this.ground() && !this.wet();
            if (up && this.now - this.threw < 80) {
                // in the air: over the target, mace ready for the way down
                class_243 c = this.chestOf(this.foe);
                this.hold(s -> is(s, class_1802.field_49814));
                this.lookAt(c, 60);
                double flat = Math.hypot(c.field_1352 - this.me.method_23317(), c.field_1350 - this.me.method_23321());
                this.fwd = flat > 0.8;
                this.run = flat > 3;
                if (this.smashed) return;
                // as late as possible: every block it falls makes the smash stronger
                boolean lastCall = gap <= 2.0 || this.me.method_23318() + this.me.method_18798().field_1351 < this.foe.method_23318() + 1.5;
                if (fallen >= this.fall.getValue() && gap <= this.range.getValue() && lastCall && this.aimed(35)) { this.hit(); this.smashed = true; return; }
                if (this.save.getValue() && fallen > 5 && this.has(MaceBot::wind) && this.me.method_18798().field_1351 < -0.6 && gap > this.range.getValue() + 1) {
                    class_3965 h = this.ray(this.eye(), new class_243(this.me.method_23317(), this.me.method_23318() - 5, this.me.method_23321()));
                    if (h.method_17783() == class_239.class_240.field_1332) {
                        this.me.method_36457(90);
                        if (this.hold(MaceBot::wind)) { this.useHeld(); this.threw = this.now; }
                    }
                }
                return;
            }
            class_2338 head = shift(this.feet(), 0, 2, 0);
            boolean sky = true;
            for (int i = 0; i < 6; i++) sky &= SbWorld.passable(this.world, shift(head, 0, i, 0));
            if (mace && this.winds.getValue() && sky && gap < 5 && this.ground() && this.has(MaceBot::wind) && this.now - this.threw > 14) {
                if (!this.hold(MaceBot::wind)) return;
                // jump and throw it at our own feet
                if (this.turn(this.yawTo(this.chestOf(this.foe)), 88, 90) && this.me.method_7357().method_7904(this.me.method_6047()) == false) {
                    this.jump = true;
                    this.useHeld();
                    this.threw = this.now;
                }
                return;
            }
            if (!mace || !this.hold(Fighter::sword)) this.weapon();
            this.close(mace && this.has(MaceBot::wind) && this.winds.getValue() ? 2.0 : this.range.getValue() - 0.4);
            this.strike(true);
        }
    }

    // =================================================================== UHC Bot
    public static final class UhcBot extends Fighter {
        private final BooleanSetting rod = flag("Fishing Rod", true, "Hooks the target while you run up to it");
        private final BooleanSetting lava = flag("Lava", true, "Pours lava at the feet of the target and takes it back");
        private final BooleanSetting water = flag("Water", true, "Puts you out with a water bucket and takes it back");
        private final BooleanSetting heads = flag("Golden Heads", true, "Uses golden heads (player heads in most UHC modes) to heal");
        private int rodAt = -100, lavaAt = -400, headAt = -200, wetAt = -100;
        private class_2338 poured;
        private boolean pouredLava;

        public UhcBot() {
            super("UHC Bot", "Fights the UHC way with sword, rod, lava, water and golden heads", class_1802.field_8463);
            this.fight(this.rod, this.lava, this.water, this.heads);
        }

        @Override
        void begin() {
            super.begin();
            this.poured = null;
        }

        @Override
        boolean heal() {
            if (!this.heads.getValue() || this.now - this.headAt < 100 || !this.has(s -> is(s, class_1802.field_8575))) return false;
            this.doing = "Using a golden head";
            if (this.hold(s -> is(s, class_1802.field_8575))) { this.useHeld(); this.headAt = this.now; }
            return true;
        }

        /** Empties a bucket onto the ground at a spot. */
        private boolean pour(class_2338 ground, boolean hot) {
            if (!this.hold(s -> is(s, hot ? class_1802.field_8187 : class_1802.field_8705))) return true;
            class_243 top = new class_243(bx(ground) + 0.5, by(ground) + 1.0, bz(ground) + 0.5);
            class_3965 h = this.ray(this.eye(), new class_243(top.field_1352, top.field_1351 - 0.05, top.field_1350));
            if (h.method_17783() != class_239.class_240.field_1332 || !h.method_17777().equals(ground)) return false;
            if (this.lookAt(top, 90)) {
                this.useHeld();
                this.poured = side(ground, class_2350.field_11036);
                this.pouredLava = hot;
                if (hot) this.lavaAt = this.now; else this.wetAt = this.now;
            }
            return true;
        }

        private boolean takeBack() {
            if (this.poured == null) return false;
            int at = this.pouredLava ? this.lavaAt : this.wetAt;
            if (this.now - at < (this.pouredLava ? 12 : 8)) return false;
            if (this.now - at > 80 || dist(this.eye(), mid(this.poured)) > 4.4 || !(this.pouredLava ? SbWorld.lava(this.see(this.poured)) : SbWorld.water(this.see(this.poured)))) { this.poured = null; return false; }
            if (!this.hold(s -> is(s, class_1802.field_8550))) { this.poured = null; return false; }
            if (this.lookAt(mid(this.poured), 90)) this.useHeld();
            return true;
        }

        private boolean putOut() {
            if (!this.water.getValue() || !this.me.method_5809() || this.wet() || !this.ground() || this.now - this.wetAt < 60 || !this.has(s -> is(s, class_1802.field_8705)) || this.world.method_27983() == net.minecraft.class_1937.field_25180) return false;
            this.doing = "Putting out the fire";
            return this.pour(side(this.feet(), class_2350.field_11033), false);
        }

        @Override
        void idle() {
            if (!this.takeBack()) this.putOut();
        }

        @Override
        void battle() {
            if (this.takeBack() || this.putOut()) return;
            double gap = this.gap();
            if (this.lava.getValue() && this.now - this.lavaAt > 300 && gap < 3.4 && gap > 1.3 && this.foe.method_24828() && !this.foe.method_5799() && this.has(s -> is(s, class_1802.field_8187))) {
                class_2338 under = at(this.foe.method_23317(), this.foe.method_23318() - 0.5, this.foe.method_23321());
                if (!under.equals(side(this.feet(), class_2350.field_11033)) && this.see(side(under, class_2350.field_11036)).method_45474() && this.pour(under, true)) return;
            }
            if (this.rod.getValue() && gap > 4.5 && gap < 10 && this.now - this.rodAt > 30 && this.me.method_6057(this.foe) && this.has(s -> is(s, class_1802.field_8378))) {
                if (this.hold(s -> is(s, class_1802.field_8378))) {
                    // a bit above, the hook falls
                    class_243 c = this.chestOf(this.foe);
                    this.fwd = true;
                    if (this.lookAt(new class_243(c.field_1352, c.field_1351 + gap * 0.08, c.field_1350), 60)) { this.useHeld(); this.rodAt = this.now; }
                }
                return;
            }
            // let the hook fly for a moment before the sword comes back
            if (this.now - this.rodAt < 7) { this.lookAt(this.chestOf(this.foe), 40); this.fwd = this.safe(this.me.method_36454()); this.run = true; return; }
            if (this.shielded() && this.hold(Fighter::axe)) { this.close(this.range.getValue() - 0.4); this.strike(false); return; }
            this.weapon();
            this.close(this.range.getValue() - 0.4);
            this.strike(true);
        }
    }

    // =================================================================== SMP Bot
    public static final class SmpBot extends Fighter {
        private final BooleanSetting potions = flag("Potions", true, "Throws healing potions, and strength and speed before a fight");
        private final BooleanSetting pearl = flag("Pearl Away", true, "Throws an ender pearl away from the target when you are very low");
        private final NumberSetting flee = num("Flee At Health", 1, 15, 5, 1, "Pearls away at this much health");
        private final BooleanSetting armor = flag("Auto Armour", true, "Puts armour from your inventory on when a slot is empty");
        private final BooleanSetting axes = flag("Break Shields", true, "Takes an axe when the target blocks");
        private int threw = -100, fled = -400;

        public SmpBot() {
            super("SMP Bot", "Fights like on SMP servers: sword, axe, potions, pearls and armour", class_1802.field_22028);
            this.fight(this.potions, this.pearl, this.flee, this.armor, this.axes);
        }

        private static boolean splash(class_1799 s, String... kinds) {
            if (!is(s, class_1802.field_8436)) return false;
            var c = s.method_58694(class_9334.field_49651);
            if (c == null || c.comp_2378().isEmpty()) return false;
            String id = c.comp_2378().get().method_55840();
            for (String k : kinds) if (id.endsWith(k)) return true;
            return false;
        }

        private static boolean health(class_1799 s) { return splash(s, "healing"); }

        /** Down at our own feet. */
        private boolean throwDown(Predicate<class_1799> what) {
            if (this.now - this.threw < 12 || !this.hold(what)) return false;
            if (this.turn(this.me.method_36454(), 88, 90)) { this.useHeld(); this.threw = this.now; }
            return true;
        }

        @Override
        boolean heal() {
            if (this.potions.getValue() && this.now - this.threw >= 12 && this.has(SmpBot::health)) {
                this.doing = "Throwing a healing potion";
                return this.throwDown(SmpBot::health);
            }
            return false;
        }

        private void dress() {
            if (!this.armor.getValue() || this.now % 10 != 0 || this.me.field_7512 != this.me.field_7498) return;
            class_1304[] slots = {class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166};
            for (class_1304 s : slots) {
                if (!blank(this.me.method_6118(s))) continue;
                for (int i = 0; i < 36; i++) {
                    class_1799 t = this.me.method_31548().method_5438(i);
                    var e = t.method_58694(class_9334.field_54196);
                    if (e == null || e.comp_3174() != s || !t.method_7963()) continue;
                    this.click(i < 9 ? i + 36 : i, 0, class_1713.field_7794);
                    return;
                }
            }
        }

        @Override
        void idle() { this.dress(); }

        @Override
        void battle() {
            this.dress();
            double gap = this.gap();
            if (this.pearl.getValue() && this.life() <= this.flee.getValue() && this.now - this.fled > 200 && gap < 12 && this.has(s -> is(s, class_1802.field_8634))) {
                this.doing = "Pearling away";
                if (this.hold(s -> is(s, class_1802.field_8634)) && this.turn(this.yawTo(this.chestOf(this.foe)) + 180, -28, 120)) { this.useHeld(); this.fled = this.now; }
                return;
            }
            // far enough away: get the health back first
            if (this.now - this.fled < 100 && this.life() < this.low.getValue()) { this.doing = "Recovering"; return; }
            if (this.potions.getValue() && gap > 6 && gap < 20) {
                if (!this.me.method_6059(class_1294.field_5910) && this.throwDown(s -> splash(s, "strength"))) return;
                if (!this.me.method_6059(class_1294.field_5904) && this.throwDown(s -> splash(s, "swiftness"))) return;
            }
            boolean blocks = this.axes.getValue() && this.shielded() && this.has(Fighter::axe);
            if (blocks) this.hold(Fighter::axe); else this.weapon();
            this.close(this.range.getValue() - 0.4);
            this.strike(!blocks);
        }
    }

    // =================================================================== Crystal Bot
    public static final class CrystalBot extends Fighter {
        private final BooleanSetting obsidian = flag("Place Obsidian", true, "Puts obsidian next to the target when there is no place for a crystal");
        private final NumberSetting placeWait = num("Place Delay", 0, 10, 1, 1, "Ticks between two crystals");
        private final NumberSetting breakWait = num("Break Delay", 0, 10, 1, 1, "Ticks between two hits on a crystal");
        private final NumberSetting ownDamage = num("Most Own Damage", 1, 20, 14, 1, "Never sets off a crystal that would hurt you more than this");
        private int placed = -100, broke = -100, blast;

        public CrystalBot() {
            super("Crystal Bot", "Fights with end crystals on its own: obsidian, crystals, totems and moving", class_1802.field_8301);
            this.fight(this.obsidian, this.placeWait, this.breakWait, this.ownDamage);
        }

        @Override
        String testState() { return this.blast + " crystals broken, " + super.testState(); }

        @Override
        void begin() {
            super.begin();
            this.blast = 0;
        }

        /** Damage of an explosion there: power 6, less with distance and behind blocks. */
        private double damage(class_243 boom, class_1309 to) {
            double far = dist(boom, spot(to)) / 12.0;
            if (far >= 1) return 0;
            int seen = 0, all = 0;
            class_238 b = to.method_5829();
            for (double x = 0; x <= 1; x += 0.5) for (double y = 0; y <= 1; y += 0.5) for (double z = 0; z <= 1; z += 0.5) {
                all++;
                class_243 p = new class_243(b.field_1323 + (b.field_1320 - b.field_1323) * x, b.field_1322 + (b.field_1325 - b.field_1322) * y, b.field_1321 + (b.field_1324 - b.field_1321) * z);
                class_3965 h = this.ray(p, boom);
                if (h.method_17783() == class_239.class_240.field_1333 || dist(h.method_17784(), boom) < 0.1) seen++;
            }
            double v = (1 - far) * seen / all;
            double raw = (v * v + v) / 2 * 7 * 12 + 1;
            double have = to.method_6096(), tough = to.method_45325(net.minecraft.class_5134.field_23725);
            double left = raw * (1 - Math.max(have * 0.2, Math.min(20, have - raw / (2 + tough / 4))) / 25);
            // protection takes 4 percent a level, blast protection 8, at most 80
            int shield = 0;
            for (class_1304 s : new class_1304[]{class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166}) for (var e : to.method_6118(s).method_58657().method_57539()) {
                String id = e.getKey().method_55840();
                shield += id.endsWith("blast_protection") ? 2 * e.getIntValue() : id.equals("minecraft:protection") ? e.getIntValue() : 0;
            }
            return left * (1 - Math.min(20, shield) / 25.0);
        }

        private boolean fine(class_243 boom) {
            double own = this.damage(boom, this.me);
            return own <= this.ownDamage.getValue() && (own < this.life() - 1 || is(this.me.method_6079(), class_1802.field_8288));
        }

        private boolean room(class_2338 base) {
            class_2338 up = side(base, class_2350.field_11036);
            if (!this.see(up).method_26215()) return false;
            class_238 space = new class_238(bx(up), by(up), bz(up), bx(up) + 1, by(up) + 2, bz(up) + 1);
            for (class_1297 e : this.world.method_18112()) if (e.method_5805() && e.method_5829().method_994(space)) return false;
            return true;
        }

        private static boolean stone(net.minecraft.class_2680 s) {
            String id = idOf(s);
            return id.equals("obsidian") || id.equals("bedrock");
        }

        private static boolean crystal(class_1799 s) { return is(s, class_1802.field_8301); }

        @Override
        void battle() {
            double gap = this.gap();
            boolean stocked = this.has(CrystalBot::crystal);
            if (!stocked) {
                // nothing left to blow up: the sword
                this.weapon();
                this.close(this.range.getValue() - 0.4);
                this.strike(true);
                return;
            }
            // 1. set off what stands there
            if (this.now - this.broke > this.breakWait.getIntValue()) {
                class_1511 best = null;
                double most = 1.5;
                for (class_1297 e : this.world.method_18112()) {
                    if (!(e instanceof class_1511 c) || !c.method_5805() || dist(this.eye(), new class_243(c.method_23317(), c.method_23318() + 0.9, c.method_23321())) > 3.9) continue;
                    double d = this.damage(spot(c), this.foe);
                    if (d > most && this.fine(spot(c))) { most = d; best = c; }
                }
                if (best != null) {
                    if (this.lookAt(new class_243(best.method_23317(), best.method_23318() + 0.9, best.method_23321()), 70)) {
                        this.mc.field_1761.method_2918(this.me, best);
                        this.me.method_6104(class_1268.field_5808);
                        this.broke = this.now;
                        this.blast++;
                    }
                    return;
                }
            }
            // 2. a new one where it hurts most
            if (this.now - this.placed > this.placeWait.getIntValue() && gap < 9) {
                class_2338 f = at(this.foe.method_23317(), this.foe.method_23318() + 0.1, this.foe.method_23321()), best = null, build = null;
                double most = -1.0e9, near = -1.0e9;
                for (int x = -3; x <= 3; x++) for (int y = -3; y <= 1; y++) for (int z = -3; z <= 3; z++) {
                    class_2338 p = shift(f, x, y, z);
                    if (dist(this.eye(), mid(p)) > 4.6) continue;
                    class_243 boom = new class_243(bx(p) + 0.5, by(p) + 1.0, bz(p) + 0.5);
                    if (stone(this.see(p))) {
                        if (!this.room(p) || this.sight(this.eye(), p) == null) continue;
                        double d = this.damage(boom, this.foe);
                        if (d > 3.0 && this.fine(boom) && d - this.damage(boom, this.me) * 0.8 > most) { most = d - this.damage(boom, this.me) * 0.8; best = p; }
                    } else if (y == -1 && this.obsidian.getValue() && this.minable(p) && this.room(p) && Math.max(Math.abs(x), Math.abs(z)) <= 2) {
                        // obsidian goes on top of the floor beside them, a crystal on that
                        class_2338 o = side(p, class_2350.field_11036);
                        class_243 b2 = new class_243(bx(o) + 0.5, by(o) + 1.0, bz(o) + 0.5);
                        double hurt = this.damage(b2, this.foe), d = hurt - this.damage(b2, this.me) * 0.8;
                        if (d > near && hurt > 5 && this.see(side(o, class_2350.field_11036)).method_26215() && this.sight(this.eye(), p) != null && dist(b2, spot(this.me)) > 2.2 && this.fine(b2)) { near = d; build = p; }
                    }
                }
                if (best != null) {
                    class_3965 h = this.sight(this.eye(), best);
                    if (this.hold(CrystalBot::crystal) && h != null && this.lookAt(h.method_17784(), 70)) {
                        this.mc.field_1761.method_2896(this.me, class_1268.field_5808, h);
                        this.me.method_6104(class_1268.field_5808);
                        this.placed = this.now;
                    }
                    return;
                }
                if (build != null && this.has(s -> is(s, class_1802.field_8281))) {
                    class_243 top = new class_243(bx(build) + 0.5, by(build) + 1.0, bz(build) + 0.5);
                    if (this.hold(s -> is(s, class_1802.field_8281)) && this.lookAt(top, 70)) {
                        this.clickBlock(build, class_2350.field_11036, class_1268.field_5808);
                        this.placed = this.now;
                    }
                    return;
                }
            }
            this.close(4.0);
        }
    }
}
