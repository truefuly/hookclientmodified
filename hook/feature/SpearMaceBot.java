package hook.feature;

import hook.module.setting.BooleanSetting;
import hook.module.setting.NumberSetting;
import java.util.Locale;
import net.minecraft.class_1701;
import net.minecraft.class_1297;
import net.minecraft.class_2338;
import net.minecraft.class_1268;
import net.minecraft.class_1304;
import net.minecraft.class_1657;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_238;
import net.minecraft.class_243;

/**
 * Fights with spear and mace the way the best do: up with a wind charge, across with the lunge of the spear, down with the
 * mace. The item in the hand before the hit decides reach and cooldown (attribute swap), an axe takes a shield away one tick
 * before the mace lands (stun slam), and a wind charge right above the ground saves a miss and is the next jump at once.
 */
public final class SpearMaceBot extends FightBase {
    private final BooleanSetting winds = flag("Wind Charges", true, "Jumps up with wind charges before a smash, and lands softly with them");
    private final BooleanSetting lunges = flag("Spear Lunge", true, "Dashes to the enemy with a Lunge spear. Every dash costs food");
    private final BooleanSetting slams = flag("Stun Slam", true, "Takes a shield away with the axe a moment before the mace hits");
    private final BooleanSetting catches = flag("Pearl Catch", true, "Throws a pearl up and a wind charge after it to get much higher");
    private final BooleanSetting dodges = flag("Dodge Smashes", true, "Dashes out from under an enemy who comes down with a mace");
    private final NumberSetting early = num("Reaction Time", 0, 6, 1, 1, "Ticks between seeing a chance and using it");

    static double n(String name, double value) {
        return Double.parseDouble(System.getProperty("hook.mace." + name, String.valueOf(value)));
    }

    private static final double JUMPAT = n("jumpat", 1), PITCH = n("pitch", 88), SOFT = n("soft", 5.5), CATCH = n("catch", 1), FARLUNGE = n("farlunge", 7.0), FLEE = n("flee", 1), FIX = n("fix", 1), SHOW = n("show", 10), EARLY = n("early", 0.42), GUARD = n("guard", 1), CARTS = n("carts", 1);
    private int windAt = -100, lungeAt = -100, smashAt = -100, stunAt = -100, backTo = -1, catchStep, catchAt = -400, chanceAt = -1;
    private boolean launching, saving, spent;
    private double fallBase;
    private double top;
    int blocksDone, smashes, lungeCount, launches, saves, stuns, catchCount;
    double fallenBest;

    public SpearMaceBot() {
        super("Spear Mace Bot", "Fights with mace, spear and wind charges: launches, dashes, smashes and stun slams", "mace");
        this.topic("Fight", this.range, this.winds, this.lunges, this.catches, this.slams, this.dodges);
        this.topic("Staying Alive", this.totems, this.eatAt, this.pearls, this.mend);
        this.tuning("Fine Tuning", this.strafe, this.hand, this.early);
        this.tuning("Targets", this.mobs, this.friends);
        this.settingsDone();
    }

    static boolean mace(class_1799 s) {
        return s.method_31574(class_1802.field_49814);
    }

    static boolean wind(class_1799 s) {
        return s.method_31574(class_1802.field_49098);
    }

    @Override
    void begin() {
        this.windAt = this.lungeAt = this.smashAt = this.stunAt = -100;
        this.backTo = -1;
        this.catchStep = 0;
        this.launching = this.saving = false;
    }

    @Override
    boolean busy() {
        if (FIX > 0 && this.bareHand()) return this.saving || this.catchStep > 0; // no totem: that comes first, even in the air
        return this.launching || this.saving || this.catchStep > 0 || !this.me.method_24828();
    }

    // ------------------------------------------------------------------ numbers

    private boolean air() {
        return !this.me.method_24828() && !this.me.method_5799() && !this.me.method_6101();
    }

    /** Blocks of air under the feet, 40 = no ground in sight. */
    private double below() {
        class_2338 p = class_2338.method_49637(this.me.method_23317(), this.me.method_23318() + 0.01, this.me.method_23321());
        for (int i = 0; i < 40; i++) if (!WalkPath.open(this.world, p.method_10087(i))) return this.me.method_23318() - (p.method_10264() - i + 1);
        return 40.0;
    }

    private boolean roof(int blocks) {
        class_2338 p = class_2338.method_49637(this.me.method_23317(), this.me.method_23318() + 2.1, this.me.method_23321());
        for (int i = 0; i < blocks; i++) if (!WalkPath.open(this.world, p.method_10086(i))) return true;
        return false;
    }

    /** Ticks until these feet come down to that height, 60 = not soon. */
    private int fallsTo(double y) {
        double v = this.me.method_18798().field_1351, at = this.me.method_23318();
        for (int i = 0; i < 60; i++) {
            if (at <= y && v <= 0.0) return i;
            v = (v - 0.08) * 0.98;
            at += v;
        }
        return 60;
    }

    /** Where we are over the ground in t ticks when nobody touches the keys. */
    private class_243 drifts(int t) {
        class_243 v = this.me.method_18798();
        double k = (1.0 - Math.pow(0.91, t)) / 0.09;
        return new class_243(this.me.method_23317() + v.field_1352 * k, 0.0, this.me.method_23321() + v.field_1350 * k);
    }

    private double fallen() {
        // a mace hit takes the fall away on the server; here it goes on counting
        if (this.spent) {
            if (this.me.method_18798().field_1351 >= 0.0 || this.me.method_24828()) this.fallBase = this.me.field_6017;
            if (this.me.method_24828()) this.spent = false;
        }
        return Math.max(0.0, this.me.field_6017 - (this.spent ? this.fallBase : 0.0));
    }

    /** The mace for this fall: Density from high up, Breach for a short one. */
    private int maceSlot(double fallen) {
        int best = -1;
        double most = -1.0;
        int armor = 0;
        for (class_1304 s : new class_1304[]{class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166}) if (!this.foe.method_6118(s).method_7960()) armor += 5;
        for (int i = 0; i < 9; i++) {
            class_1799 s = this.item(i);
            if (!mace(s)) continue;
            double hit = 6.0 + (fallen > 1.5 ? Math.min(3.0, fallen) * 4.0 + clamp(fallen - 3.0, 0.0, 5.0) * 2.0 + Math.max(0.0, fallen - 8.0) + level(s, "density") * 0.5 * fallen : 0.0);
            hit *= 1.5;
            double kept = clamp(armor - hit / 5.0, armor / 5.0, 20.0) / 25.0 - level(s, "breach") * 0.15;
            // throwing us up again is worth a little damage
            double v = hit * (1.0 - Math.max(0.0, kept)) * (1.0 + 0.12 * level(s, "wind_burst"));
            if (v > most) {
                most = v;
                best = i;
            }
        }
        return best;
    }

    private boolean windReady() {
        int s = this.bar(SpearMaceBot::wind);
        return this.winds.getValue() && s >= 0 && !this.cools(this.item(s));
    }

    /** The spear can only jab when the hand is loaded: with a wind charge in it that takes five ticks, with a sword thirteen. */
    private boolean lungeReady() {
        int s = this.bar(x -> spear(x) && level(x, "lunge") > 0);
        return this.lunges.getValue() && s >= 0 && this.me.method_7344().method_7586() > 6 && !this.me.method_5799() && this.now - this.lungeAt > 7
            && this.me.method_7261(0.0F) >= 1.0F && this.now - this.switchedAt >= 1;
    }

    private double lungePower() {
        int s = this.bar(x -> spear(x) && level(x, "lunge") > 0);
        return s < 0 ? 0.0 : 0.458 * level(this.item(s), "lunge");
    }

    /** What the hand holds between two hits. */
    private void ready() {
        this.ready(99);
    }

    /** @param due ticks until the next hit: the hand needs a few of them to be loaded */
    private void ready(int due) {
        if (this.now - this.lungeAt <= 1 || this.now - this.smashAt <= 1 || this.now == this.stunAt) return;
        if (SHOW > 0) {
            if (this.showing() && (due > 7 || this.now - this.smashAt < 6)) return;
            // a long way down: the mace is loaded by itself until then
            int m = due < 60 ? this.maceSlot(Math.max(3.0, this.fallen())) : -1;
            if (m >= 0 && this.held() == m && this.me.method_7261(due - 1.0F) >= 0.97F) return;
            if (m >= 0 && this.held() != m && due > 35 && this.flat() < 4.0) {
                this.slot(m);
                return;
            }
            // flying towards them: the spear is in the hand and loads for the dash
            int spear = this.bar(x -> spear(x) && level(x, "lunge") > 0);
            if (due < 60 && due > 8 && spear >= 0 && this.lunges.getValue() && this.me.method_7344().method_7586() > 6 && this.now - this.lungeAt > 7) {
                if (this.held() == spear ? this.me.method_7261(due - 7.0F) >= 1.0F : due > 30 && this.flat() > 3.0) {
                    this.slot(spear);
                    return;
                }
            }
        }
        int s = this.bar(SpearMaceBot::wind);
        if (s < 0) s = this.bar(FightBase::sword);
        if (s >= 0) this.slot(s);
    }

    private int showUntil;

    /** Mace or spear stays in the hand for a moment after it was used, like with everybody. */
    private boolean showing() {
        return SHOW > 0 && this.now < this.showUntil;
    }

    /** Slot key and click in the same tick, the previous item's cooldown counts. */
    private void lunge() {
        int back = this.held();
        this.slot(this.bar(x -> spear(x) && level(x, "lunge") > 0));
        ((hook.mixin.MinecraftClientAccessor) this.mc).invokeDoAttack();
        this.lungeAt = this.now;
        this.backTo = SHOW > 0 ? -1 : back;
        this.showUntil = this.now + (int) (SHOW * 1.6);
        this.lungeCount++;
        this.log(String.format(Locale.ROOT, "lunge pitch %.0f food %d move %.2f", this.me.method_36455(), this.me.method_7344().method_7586(), this.me.method_18798().method_37267()));
    }

    // ------------------------------------------------------------------ the fight

    @Override
    void fight() {
        this.stock();
        if (this.backTo >= 0 && this.now > this.lungeAt) {
            this.slot(this.backTo);
            this.backTo = -1;
        }
        if (LOG && n("trace", 0) > 0) this.log(String.format(Locale.ROOT, "y %.2f vy %.2f vx %.2f fall %.1f ground %b flat %.1f", this.me.method_23318(), this.me.method_18798().field_1351, this.me.method_18798().method_37267(), this.me.field_6017, this.me.method_24828(), this.flat()));
        if (this.air()) this.top = Math.max(this.top, this.me.method_23318());
        boolean air = this.air();
        if (!air) {
            this.saving = false;
            if (this.now - this.windAt > 3) this.launching = false;
        }
        double life = this.life(), gap = this.gap();
        if (this.catching()) return;
        if (FIX > 0 && air) {
            boolean strikes = this.fallen() > 2.0 && this.flat() < 3.5 && this.me.method_18798().field_1351 < 0.0;
            if (this.bareHand() && !strikes && this.totem()) return;
            if (!strikes && !this.saving && (FIX < 2 && this.now - this.poppedAt < 40 && life < 11.0 || life < 5.0) && gap < (FIX < 2 ? 13.0 : 9.0)) {
                this.doing = "Getting away";
                if (this.pearlAway(this.away())) return;
            }
        }
        if (air && this.fallen() > 1.0 || air && this.now - this.windAt < 40 && this.me.method_18798().field_1351 > -0.2 && this.top > 0) {
            this.stopEating();
            this.sky();
            return;
        }
        if (CARTS > 0 && this.cartNear()) return;
        // on the ground, or a small hop
        if (this.now - this.poppedAt < 60 || life <= this.eatAt.getValue()) {
            if (this.totem()) return;
            if (this.escape(gap)) return;
        } else if (this.totem()) return;
        if (this.dodge()) return;
        if (this.eating || life <= this.eatAt.getValue() && (!this.regenerates() || FIX > 0 && this.me.method_6067() < 1.0F) || this.me.method_7344().method_7586() <= (FIX == 1 && gap > 8.0 ? 13 : FIX > 1 && gap > 9.0 ? 10 : 8)) {
            boolean calm = gap > 4.5 || this.now - this.poppedAt > 200 && life > 8;
            if ((calm || this.eating) && this.eat(true)) {
                this.doing = "Eating";
                this.watch(0.3, 0.9, 99);
                double way = gap < 9.0 ? this.away() : this.yawTo(this.foe.method_73189()) + 90.0 * this.circling();
                if (this.safe(way, 2.0, 3)) this.go(way, false);
                return;
            }
        }
        if (this.mendArmor()) return;
        this.floor(gap);
    }

    private String foeName() {
        return this.foe.method_5477().getString();
    }

    // ------------------------------------------------------------------ on the ground

    private void floor(double gap) {
        double flat = this.flat(), up = this.foe.method_23318() - this.me.method_23318();
        boolean sky = !this.roof(6), canWind = this.windReady() && sky && this.bar(SpearMaceBot::mace) >= 0;
        this.top = 0;
        if (this.launching && this.now - this.windAt > 3) this.launching = false;
        // runs after them from far away: sprint, jump, dash
        if (flat > 17.0 || !this.sees() && flat > 4.0) {
            this.doing = "Going to " + this.foeName();
            int spear = this.bar(x -> spear(x) && level(x, "lunge") > 0);
            if (SHOW > 0 && this.lunges.getValue() && spear >= 0 && this.me.method_7344().method_7586() > 14) this.slot(spear); // it loads while running
            else this.ready();
            double yaw = this.yawTo(this.foe.method_73189());
            boolean dash = flat > 20.0 && this.sees() && this.lungeReady() && this.me.method_7344().method_7586() > 14 && this.free(yaw, 9.0);
            if (dash) this.look(yaw, 2.0, 0.7);
            else this.lookAlong(yaw, 6.0);
            this.walkTo(this.foe.method_73189(), 2.0, true);
            if (dash) {
                this.fwd = this.run = true;
                this.left = this.right = this.back = false;
                this.jump = this.me.method_24828();
                if (!this.me.method_24828() && this.me.method_18798().field_1351 > 0.0 && this.off(yaw, 2.0) < 5.0) this.lunge();
            } else if (this.free(yaw, 6.0) && this.me.method_24828() && this.me.method_5624() && this.dice.nextInt(5) == 0) this.jump = true;
            return;
        }
        this.doing = "Fighting " + this.foeName() + ", " + Math.max(1, Math.round(this.foe.method_6032())) + " health";
        // a pearl straight up gets twice as high: worth it against somebody with full health who stands still enough
        if (canWind && CATCH > 0 && this.catches.getValue() && this.now - this.catchAt > 260 && flat > 4.0 && flat < 13.0 && !this.roof(18) && this.life() > 12 && this.amount(FightBase::pearl) > 3
            && this.bar(FightBase::pearl) >= 0 && !this.cools(this.item(this.bar(FightBase::pearl))) && !this.pearlFlies() && this.dice.nextInt(12) == 0) {
            this.catchStep = 1;
            this.catchAt = this.now;
            this.catching();
            return;
        }
        if ((canWind || this.launching && this.now - this.windAt <= 3) && flat < 17.0 && up < 6.0) {
            this.launch(flat);
            return;
        }
        // the wind charge loads: keep them busy with the sword, or stay out of the way
        this.melee(gap);
    }

    private void launch(double flat) {
        this.launching = true;
        double yaw = this.yawTo(this.foe.method_73189());
        if (SHOW > 0 && (this.now - this.smashAt <= 5 || this.now - this.lungeAt <= 5)) { // the hit first, then the eyes go down
            this.watch(0.45, 0.9, 99);
            this.hover(3.4, false);
            return;
        }
        this.take(SpearMaceBot::wind);
        // a little behind the feet pushes forward
        double pitch = flat > 3.0 ? PITCH : 89.0;
        this.look(yaw + (flat > 3.0 ? 180.0 * 0 : 0), pitch, 1.35);
        if (flat > 2.0 && this.safe(yaw, 2.5, 3)) {
            this.fwd = true;
            this.run = true;
        }
        if (this.windAt > 0 && this.now - this.windAt <= 3) {
            if (this.now - this.windAt == (int) JUMPAT) this.jump = true;
            return;
        }
        if (this.me.method_36455() > 72.0 && this.now > this.switchedAt && this.me.method_24828() && wind(this.me.method_6047())) {
            if (JUMPAT <= 0) this.jump = true;
            this.useHeld(class_1268.field_5808);
            this.windAt = this.now;
            this.top = this.me.method_23318();
            this.launches++;
            this.log(String.format(Locale.ROOT, "launch flat %.1f", flat));
        }
    }

    private void melee(double gap) {
        this.launching = false;
        if (this.showing()) { // the mace is still down: step aside
            this.watch(0.45, 0.9, 99);
            this.hover(3.4, false);
            return;
        }
        boolean shield = this.blocks();
        int s = shield ? this.bar(FightBase::axe) : this.bar(FightBase::sword);
        if (s < 0) s = this.bar(FightBase::sword);
        if (s < 0) s = this.bar(FightBase::axe);
        if (s >= 0) this.slot(s);
        this.watch(0.45, 0.9, this.armDue(gap));
        this.hover(2.6, true);
        float load = this.me.method_7261(0.5F);
        if (load > 0.94F && this.crosshair(3.0, 0.0) <= 3.0 && this.now > this.switchedAt) {
            this.hit(this.foe);
            if (shield) this.stunAt = this.now;
        }
    }

    // ------------------------------------------------------------------ in the air

    private void sky() {
        class_243 v = this.me.method_18798();
        double fallen = this.fallen(), below = this.below();
        int t = this.fallsTo(this.foe.method_23318() + 1.2);
        class_243 there = this.later(Math.min(t, 14)), mine = this.drifts(Math.min(t, 30));
        double dx = there.field_1352 - mine.field_1352, dz = there.field_1350 - mine.field_1350, miss = Math.hypot(dx, dz);
        double far = near(this.eye(), this.boxAt(this.later(1)));
        this.doing = "Fighting " + this.foeName() + " from above";

        // the shield went down one tick ago: now the mace
        if (this.now == this.stunAt + 1 && fallen > 1.5) {
            if (this.smash(fallen, 3.0)) return;
        }
        // steering: over their head
        double yaw = this.yawTo(there), want = Math.toDegrees(Math.atan2(there.field_1350 - mine.field_1350, there.field_1352 - mine.field_1352)) - 90.0;
        boolean quiet = t <= 5 && v.field_1351 < 0.0; // a sprinting hit is never a critical one
        if (miss > 0.35) this.go(want, !quiet);
        if (quiet && this.me.method_5624()) this.me.method_5728(false);

        boolean falls = v.field_1351 < 0.0;
        // nothing to hit any more and the ground comes: wind charge right above it
        int land = this.fallsTo(this.me.method_23318() - below);
        double hurts = fallen + below - 3.0;
        boolean overThem = this.flat() < 3.2 && this.me.method_23318() > this.foe.method_23318() - 0.5;
        boolean gone = falls && (t == 0 && far > 3.0 || miss > 3.4 && !this.lungeReady() && t < 7) || falls && this.me.method_23318() + 1.6 < this.foe.method_23318() - 2.0;
        if ((gone || this.saving) && hurts > SOFT && this.windReady() && !(overThem && far < 4.0 && !this.saving)) {
            this.saving = true;
            this.take(SpearMaceBot::wind);
            this.look(this.me.method_36454(), 88.0, 1.4);
            this.doing = "Landing softly";
            if (this.me.method_36455() > 75.0 && below < 1.2 + Math.abs(v.field_1351) * 1.6 && this.now > this.switchedAt) {
                this.useHeld(class_1268.field_5808);
                this.windAt = this.now;
                this.saving = false;
                this.saves++;
                this.log(String.format(Locale.ROOT, "saves the landing, fallen %.1f below %.1f", fallen, below));
            }
            return;
        }
        this.saving = false;

        // too far to the side for the keys: the spear pulls us there
        double steer = 0.0;
        for (int i = 1; i < t; i++) steer += 0.0225 * (1.0 - Math.pow(0.91, i)) / 0.09;
        // the dash empties the hand: a hit less than eight ticks later is only half a hit
        boolean time = t >= 8 || miss > 3.2 && t > 3;
        if (miss > Math.max(1.6, steer + 0.9) && time && this.lungeReady() && v.field_1351 < (SHOW > 0 ? EARLY : 0.06) && this.now - this.windAt > 2) {
            double k = (1.0 - Math.pow(0.91, t)) / 0.09, need = miss / Math.max(1.0, k), power = this.lungePower();
            double down = Math.toDegrees(Math.acos(Math.min(1.0, need / power)));
            down = Math.min(down, 66.0);
            this.look(want, down, 1.3);
            if (this.bar(SpearMaceBot::wind) >= 0 && this.now - this.hitAt > 3) this.ready();
            if (this.off(want, down) < 5.0) this.lunge();
            return;
        }

        // down on them
        class_238 box = this.boxAt(this.later(1));
        this.watch(0.55, 0.95, Math.min(t, 40));
        this.ready(t);
        if (!falls || fallen <= 1.5) {
            // on the way up past them: the sword or the spear may still hit
            return;
        }
        if (this.me.method_7261(0.5F) < 0.92F && fallen < 14.0 && far > 1.2 && land > 2 && near(this.eye().method_1031(0.0, v.field_1351 * 1.1, 0.0), box) < 2.7) return; // half loaded: one more tick
        double here = this.crosshair(3.0, 0.0);
        if (here > 3.0) {
            this.chanceAt = -1;
            return;
        }
        if (this.chanceAt < 0) this.chanceAt = this.now;
        class_243 e = this.eye().method_1031(v.field_1352 * 0.91, (v.field_1351 - 0.08) * 0.98, v.field_1350 * 0.91);
        double next = near(e, this.boxAt(this.later(2)));
        boolean last = next > 2.75 || next >= here - 0.05 || here < 1.9 || land <= 2 || this.foeAir > 0 && here < 2.6;
        if (!last || this.now - this.smashAt < 10 && fallen < 3.0) return;
        if (this.blocks() && this.slams.getValue()) {
            int a = this.bar(FightBase::axe);
            if (a >= 0 && land > 1) {
                this.slot(a);
                this.hit(this.foe);
                this.stunAt = this.now;
                this.stuns++;
                this.log("stun");
                return;
            }
        }
        this.smash(fallen, 3.0);
    }

    private boolean smash(double fallen, double reach) {
        int m = this.maceSlot(fallen);
        if (m < 0 || this.crosshair(reach, 0.0) > reach) return false;
        float before = this.foe.method_6032();
        this.slot(m);
        this.hit(this.foe);
        this.smashAt = this.now;
        this.showUntil = this.now + (int) (SHOW * 1.4);
        this.chanceAt = -1;
        this.smashes++;
        this.spent = true;
        this.fallBase = this.me.field_6017;
        this.fallenBest = Math.max(this.fallenBest, fallen);
        this.log(String.format(Locale.ROOT, "smash fallen %.1f health %.1f sprint %b", fallen, before, this.me.method_5624()));
        return true;
    }

    // ------------------------------------------------------------------ pearl catch

    /** Straight up: pearl, a tick later the wind charge. Where they meet we are, and the burst throws us higher still. */
    private boolean catching() {
        if (this.catchStep == 0) return false;
        this.doing = "Pearl catch";
        if (this.now - this.catchAt > 40) {
            this.catchStep = 0;
            return false;
        }
        double yaw = this.me.method_36454();
        switch (this.catchStep) {
            case 1 -> {
                this.take(FightBase::pearl);
                this.look(yaw, -88.0, 1.3);
                if (this.me.method_36455() < -80.0 && this.now > this.switchedAt) {
                    this.useHeld(class_1268.field_5808);
                    this.pearledAt = this.now;
                    this.take(SpearMaceBot::wind);
                    this.catchStep = 2;
                }
            }
            case 2 -> {
                this.look(yaw, -88.0, 1.3);
                this.useHeld(class_1268.field_5808);
                this.windAt = this.now;
                this.catchCount++;
                this.catchStep = 3;
                this.log("pearl catch");
            }
            default -> {
                this.watch(0.3, 0.9, 99);
                if (!this.me.method_24828() && this.now - this.windAt > 1) {
                    this.top = this.me.method_23318();
                    this.catchStep = 0;
                } else if (this.now - this.windAt > 25) this.catchStep = 0;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ out of danger

    /** Somebody comes down on us: when and how near. */
    private int danger() {
        if (this.foeAir < 3 || this.foe.method_23318() < this.me.method_23318() + 1.5) return 99;
        for (int t = 1; t <= 14; t++) {
            class_243 p = this.later(t);
            if (p.field_1351 < this.me.method_23318() + 2.4) return Math.hypot(p.field_1352 - this.me.method_23317(), p.field_1350 - this.me.method_23321()) < 4.0 ? t : 99;
        }
        return 99;
    }

    private class_1297 cart;
    private int cartSeen, cartsBroken;

    /** A TNT cart next to us: one hit with a loaded arm breaks it. Out of reach, away from it. */
    private boolean cartNear() {
        class_1297 near = null;
        double best = 5.0;
        for (class_1297 e : this.world.method_18112()) {
            if (!(e instanceof class_1701) || e.method_31481()) continue;
            double d = e.method_73189().method_1022(this.me.method_73189());
            if (d < best) {
                best = d;
                near = e;
            }
        }
        if (near == null) {
            this.cart = null;
            return false;
        }
        if (near != this.cart) {
            this.cart = near;
            this.cartSeen = this.now;
        }
        if (this.now - this.cartSeen < 2 || this.now - this.cartSeen > 20) return false; // nobody reacts at once, and an old one is just there
        this.doing = "Breaking their cart";
        this.stopEating();
        class_238 b = near.method_5829();
        if (near(this.eye(), b) < 2.95) {
            int blade = this.bar(FightBase::sword);
            if (this.me.method_7261(0.5F) <= 0.6F && blade >= 0) this.slot(blade);
            class_243 aim = this.aimAt(b, 0.3, 0.9), e = this.eye();
            this.look(this.yawTo(aim), this.pitchTo(aim), 1.6);
            class_243 to = e.method_1019(dir(this.me.method_36454(), this.me.method_36455()).method_1021(3.0));
            if (b.method_992(e, to).isPresent()) {
                if (blade >= 0 && this.held() != blade) this.slot(blade);
                this.hit(near);
                this.cartsBroken++;
                this.log("breaks their cart");
            }
            return true;
        }
        double way = this.yawTo(near.method_73189()) + 180.0;
        for (double a : new double[]{0.0, 45.0, -45.0, 90.0, -90.0}) if (this.safe(way + a, 3.0, 3)) {
            this.go(way + a, true);
            break;
        }
        this.watch(0.3, 0.9, 99);
        if (this.me.method_24828()) this.jump = true;
        return true;
    }

    private boolean dodge() {
        if (!this.dodges.getValue()) return false;
        int t = this.danger();
        if (t > 9) return false;
        int shield = GUARD > 0 ? this.bar(s -> id(s).equals("shield")) : -1;
        if (shield >= 0 && !this.cools(this.item(shield)) && (t > 3 || this.held() == shield)) { // up with it, eyes on the one who comes down
            this.doing = "Blocking the smash";
            this.stopEating();
            this.slot(shield);
            this.watch(0.2, 0.9, t);
            if (this.now > this.switchedAt) this.use = true;
            if (this.safe(this.away(), 1.5, 3)) this.go(this.away(), false);
            if (this.use && this.held() == shield && t == 1) this.blocksDone++;
            return true;
        }
        this.doing = "Dodging";
        double yaw = this.yawTo(this.foe.method_73189()), best = yaw + 180.0;
        // under them and out behind their back is the way they can follow least
        for (double a : new double[]{0.0, 60.0, -60.0, 100.0, -100.0, 180.0}) if (this.free(yaw + a, 6.0)) {
            best = yaw + a;
            break;
        }
        this.stopEating();
        this.look(best, 3.0, 1.4);
        this.ready();
        this.go(best, true);
        if (t <= 6 && this.lungeReady() && this.off(best, 3.0) < 14.0) this.lunge();
        return true;
    }

    private boolean bareHand() {
        return this.totems.getValue() && this.me != null && !totem(this.me.method_6079()) && this.amount(FightBase::totem) > 0;
    }

    private class_243 refuge;
    private int refugeAt = -100, refugeTry;

    /** A pearl to solid ground far from them. One place is looked at per try, so it costs nothing. */
    private boolean pearlAway(double way) {
        if (this.now - this.pearledAt < 25 || this.pearlFlies() || this.bar(FightBase::pearl) < 0) return false;
        if (this.refuge == null || this.now - this.refugeAt > 10) {
            this.refuge = null;
            this.refugeAt = this.now;
            for (int k = 0; k < 9 && this.refuge == null; k++) {
                int c = this.refugeTry++ % 9;
                class_243 d = dir(way + (c % 3 == 0 ? 0.0 : c % 3 == 1 ? 35.0 : -35.0), 0.0);
                double far = 24.0 - 6.0 * (c / 3), x = this.me.method_23317() + d.field_1352 * far, z = this.me.method_23321() + d.field_1350 * far;
                class_2338 p = class_2338.method_49637(x, this.me.method_23318() + 5.0, z);
                for (int i = 0; i < 14; i++) if (WalkPath.stand(this.world, p.method_10087(i))) {
                    this.refuge = new class_243(x, p.method_10264() - i, z);
                    break;
                }
            }
        }
        if (this.refuge == null) return false;
        if (this.pearlTo(this.refuge)) return true;
        this.refuge = null;
        return false;
    }

    /** Low or just popped with them close: gets away first, the apple comes after it. */
    private boolean escape(double gap) {
        // somebody high above is far away and still the one who smashes next
        boolean above = FLEE > 0 && this.foeAir >= 2 && this.foe.method_23318() > this.me.method_23318() + 1.5 && this.flat() < 13.0;
        if (gap > 7.0 && !above || this.life() > (FLEE > 0 ? 11.0 : 9.0)) return false;
        double way = this.away();
        this.doing = "Getting away";
        if (this.now - this.poppedAt < 40 || this.life() < 6.0) {
            class_243 d = dir(way, 0.0);
            class_243 to = new class_243(this.me.method_23317() + d.field_1352 * 18.0, this.me.method_23318(), this.me.method_23321() + d.field_1350 * 18.0);
            if (FLEE <= 0 && this.pearlTo(to)) return true;
        }
        if (FLEE > 0 && this.pearlAway(way)) return true;
        if (above && this.danger() <= 9) return false; // too late to run: aside
        this.ready();
        this.look(way, 3.0, 1.3);
        this.go(way, true);
        if (this.me.method_24828() && this.me.method_5624()) this.jump = true;
        if (this.lungeReady() && this.off(way, 3.0) < 8.0 && gap < 5.0) this.lunge();
        return gap < 5.0 || above;
    }

    /** What the hotbar needs for this fight, brought there while nobody is close. */
    private void stock() {
        if (this.now % 5 != 0 || this.bagBusy() || this.busy() || this.eating || this.gap() < 6.0 && this.now - this.poppedAt < 100) return;
        this.need(SpearMaceBot::mace, false);
        this.need(FightBase::spear, false);
        this.need(SpearMaceBot::wind, false);
        this.need(FightBase::sword, false);
        this.need(FightBase::apple, false);
        this.need(FightBase::axe, false);
        if (this.pearls.getValue()) this.need(FightBase::pearl, false);
        if (this.totems.getValue()) this.need(FightBase::totem, true);
    }

    private void need(java.util.function.Predicate<class_1799> want, boolean second) {
        if (this.bagBusy() || this.bar(want) >= 0) return;
        int bag = this.find(want);
        if (bag < 9) return;
        int to = -1;
        for (int i = 0; i < 9 && to < 0; i++) if (this.item(i).method_7960()) to = i;
        for (int i = 8; i >= 0 && to < 0; i--) {
            class_1799 s = this.item(i);
            if (!mace(s) && !spear(s) && !wind(s) && !sword(s) && !apple(s) && !axe(s) && !pearl(s) && !totem(s)) to = i;
        }
        if (to >= 0) this.move(bag, to, false);
    }

    @Override
    String testState() {
        return String.format(Locale.ROOT, "broken carts %d blocks %d launches %d lunges %d smashes %d (best fall %.1f) stuns %d saves %d catches %d", this.cartsBroken, this.blocksDone, this.launches, this.lungeCount, this.smashes, this.fallenBest, this.stuns, this.saves, this.catchCount);
    }
}
