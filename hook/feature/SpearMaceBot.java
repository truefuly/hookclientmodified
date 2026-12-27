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
import net.minecraft.class_239;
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

    private static final double JUMPAT = n("jumpat", 1), PITCH = n("pitch", 88), SOFT = n("soft", 5.5), CATCH = n("catch", 1), FARLUNGE = n("farlunge", 7.0), FLEE = n("flee", 1), FIX = n("fix", 1), SHOW = n("show", 10), EARLY = n("early", 0.6), GUARD = n("guard", 1), CARTS = n("carts", 1), LATCH = n("latch", 1), WISE = n("wise", 1), GROUND = n("ground", 1), ROUND = n("round", 0.5), FLAIR = n("flair", 1), DEEP = n("deep", 84), REACH = n("reach", 4.4), WEAK = n("weak", 2.8), CATCHGAP = n("catchgap", 60), COUNTER = n("counter", 1), PUNISH = n("punish", 1), UNDER = n("under", 0), CALM = n("calm", 1), CATCHFIX = n("catchfix", 1), AIREAT = n("aireat", 1), QUICK = n("quick", 1), COMMIT = n("commit", 1), HOP = n("hop", 1), STUNGAP = n("stungap", 2), BRACE = n("brace", 0), AXESHOW = n("axeshow", 6), LATE = n("late", 8), HIGH = n("high", 3.4), HANDY = n("handy", 1), AIRSLIP = n("airslip", 1), CATCHFAR = n("catchfar", 3.5), COUNTERAT = n("counterat", 13), GRAZE = n("graze", 1), SLIP = n("slip", 1), SLIPFROM = n("slipfrom", 16), SLIPKEEP = n("slipkeep", 0.7), SAVEAT = n("saveat", 2.2), TRACE = n("trace", 0), SHORT = n("short", 1.2), SAVELAND = n("saveland", 10), SAVETICK = n("savetick", 3), AGAIN = n("again", 0.5), AGAINLIFE = n("againlife", 9);
    private int windAt = -100, lungeAt = -100, smashAt = -100, stunAt = -100, backTo = -1, catchStep, catchAt = -400, chanceAt = -1;
    private boolean launching, saving, spent, flying;
    /** Ground rounds: until when, not before, when the enemy was up in the air last, smashes in a row that hit nothing. */
    private int roundUntil = -100, roundFrom, foeUpAt = -1000, missed, rounds, breaches, swapAt = -100, flairFrom = -100, flairFor = -1;
    private boolean flewUp, hitThisTime, critNext;
    private double fallBase;
    private double top;
    int blocksDone, smashes, lungeCount, launches, saves, stuns, catchCount, longs, counters, unders, caught, dashes;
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

    /** Top speed of the hand in degrees per second: half a turn in three tenths of a second. The look straight up for the pearl is a practised flick, a bit quicker. */
    private static final double TOP = n("top", 1100), CATCHTOP = n("catchtop", 1500);
    private static final int AIRKEYS = (int) n("airkeys", 1);

    @Override
    void begin() {
        this.mouse.top = TOP;
        this.windAt = this.lungeAt = this.smashAt = this.stunAt = -100;
        this.backTo = -1;
        this.higherAt = this.againFor = -100;
        this.catchStep = 0;
        this.launching = this.saving = this.flying = this.flewUp = false;
        this.poleUntil = this.roundUntil = this.swapAt = this.flairFrom = this.rushUntil = this.rushDash = -100;
        this.rushNext = 0;
        this.foeUpAt = -1000;
        this.missed = this.roundFrom = 0;
        this.comboSeen = this.comboLast = this.comboUntil = this.pearlInUntil = -100;
        this.foeHigh = -1000;
        this.comboNext = this.pearlInNext = this.comboHits = 0;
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
            if (this.me.field_6017 < this.fallBase) this.fallBase = 0.0; // a pearl has started a new fall
        }
        return Math.max(0.0, this.me.field_6017 - (this.spent ? this.fallBase : 0.0));
    }

    /** Damage of this item in the hand, without its enchantments. The server counts the item that was held a tick before. */
    private static double plain(class_1799 s) {
        if (WISE <= 0) return 6.0;
        String id = id(s);
        double more = id.startsWith("netherite") ? 1.0 : id.startsWith("iron") ? -1.0 : id.startsWith("stone") ? -2.0 : id.startsWith("wooden") || id.startsWith("golden") ? -3.0 : 0.0;
        return id.endsWith("_sword") ? 7.0 + more : id.endsWith("_axe") ? 9.0 + Math.max(0.0, more) : mace(s) ? 6.0 : spear(s) ? 4.0 + more : 1.0;
    }

    private int armor() {
        int armor = 0;
        for (class_1304 s : new class_1304[]{class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166}) if (!this.foe.method_6118(s).method_7960()) armor += 5;
        return armor;
    }

    /** What protection leaves of a hit. */
    private double guarded() {
        int all = 0;
        for (class_1304 s : new class_1304[]{class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166}) for (var e : this.foe.method_6118(s).method_58657().method_57539()) if (e.getKey().method_55840().endsWith(":protection")) all += e.getIntValue();
        return 1.0 - Math.min(20, all) / 25.0;
    }

    /** Health a hit with this mace takes: the fall counts from one and a half blocks on, Density makes every block of it count more, Breach goes through armor. */
    private double worth(class_1799 s, double base, double fallen, boolean crit) {
        double hit = base + (fallen > 1.5 ? Math.min(3.0, fallen) * 4.0 + clamp(fallen - 3.0, 0.0, 5.0) * 2.0 + Math.max(0.0, fallen - 8.0) + level(s, "density") * 0.5 * fallen : 0.0);
        if (crit) hit *= 1.5;
        int armor = this.armor();
        double kept = clamp(armor - hit / 5.0, armor / 5.0, 20.0) / 25.0 - level(s, "breach") * 0.15;
        return hit * (1.0 - Math.max(0.0, kept));
    }

    /** The mace for this fall: Density with Wind Burst for a real one, Breach for a short one. */
    private int maceSlot(double fallen) {
        int best = -1;
        double most = -1.0, base = plain(this.me.method_6047()), left = this.foe.method_6032() + this.foe.method_6067(), guarded = WISE > 0 ? this.guarded() : 1.0;
        for (int i = 0; i < 9; i++) {
            class_1799 s = this.item(i);
            if (!mace(s)) continue;
            double v = this.worth(s, base, fallen, true);
            // it throws us up again for the next smash, but only after a real fall, and that is worth nothing when this hit ends it
            if (WISE <= 0) v *= 1.0 + 0.12 * level(s, "wind_burst");
            else if (fallen > 1.5 && v * guarded < left) v *= 1.0 + 0.16 * level(s, "wind_burst");
            if (v > most) {
                most = v;
                best = i;
            }
        }
        return best;
    }

    /** On the ground: the loaded sword, and in the moment of the hit the Breach mace, which goes through armor. -1 = the sword is better. */
    /** What he fights with on the ground: the sword, and in a kit without one the axe. */
    private int blade() {
        int s = this.bar(FightBase::sword);
        return s >= 0 ? s : this.bar(FightBase::axe);
    }

    private int groundMace(boolean crit) {
        int blade = this.blade(), best = -1;
        if (GROUND <= 0 || blade < 0) return -1;
        class_1799 sword = this.item(blade);
        int armor = this.armor(), sharp = level(sword, "sharpness");
        double base = plain(sword), hit = base * (crit ? 1.5 : 1.0) + (sharp > 0 ? 0.5 + 0.5 * sharp : 0.0), most = hit * (1.0 - clamp(armor - hit / 5.0, armor / 5.0, 20.0) / 25.0) * 1.1;
        for (int i = 0; i < 9; i++) {
            class_1799 s = this.item(i);
            if (!mace(s) || level(s, "breach") <= 0) continue;
            double v = this.worth(s, base, 0.0, crit);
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

    // ------------------------------------------------------------------ the tick in which a smash is worth most

    private static final double CRIT = n("crit", 1), CRITSURE = n("critsure", 0.93), CRITFALL = n("critfall", 4.0);
    private double poleLoad;
    private int crits, waits, earlies;

    /** How loaded the server sees the hand in t ticks: it hears of a new item a tick later than we do, and of one that is held for a single tick only together with the hit. */
    private double counts(int t) {
        if (t == 0 && this.poleAt == this.switchedAt && this.now == this.poleAt + 1) return this.poleLoad;
        return this.me.method_7261(t - 0.5F);
    }

    /** From our eyes to them in t ticks. */
    private double at(int t) {
        class_243 e = this.eye(), v = this.me.method_18798();
        double y = v.field_1351, x = v.field_1352, z = v.field_1350;
        for (int i = 0; i < t; i++) {
            e = e.method_1031(x, y, z);
            y = (y - 0.08) * 0.98;
            x *= 0.91;
            z *= 0.91;
        }
        return near(e, this.boxAt(this.later(t)));
    }

    /** A critical one needs a loaded hand and more than one step of air under the feet. */
    private boolean critical(int land, int t) {
        return this.counts(t) > 0.9 && land - t >= 2;
    }

    /** Ticks until a hit is worth more than right now, 0 = now. */
    private int better(double reach, double fallen, int land) {
        int m = this.maceSlot(fallen), best = 0;
        if (m < 0) return 0;
        double base = plain(this.me.method_6047()), left = this.foe.method_6032() + this.foe.method_6067(), sure = this.foeAir > 0 ? CRITSURE - 0.07 : CRITSURE;
        double most = this.worth(this.item(m), base, fallen, this.critical(land, 0)), chance = 1.0, y = this.me.method_18798().field_1351, fall = fallen;
        if (most * this.guarded() > left * 1.3) return 0; // it is enough as it is
        for (int k = 1; k <= 4 && k < land; k++) {
            fall -= Math.min(0.0, y);
            y = (y - 0.08) * 0.98;
            chance *= sure;
            if (this.at(k) > reach - 0.2 - 0.05 * k) break;
            double v = this.worth(this.item(m), base, fall, this.critical(land, k)) * chance;
            if (v > most) {
                most = v;
                best = k;
            }
        }
        return best;
    }

    /** A long fall is so fast that three blocks of reach come too late for a critical hit: the spear, and the mace from further up. */
    private boolean fromFurther(double fallen, int land) {
        if (CRIT <= 0 || fallen < CRITFALL || land < 3 || this.me.method_7261(0.5F) <= 0.9F) return false;
        double next = this.at(1);
        if (LOG && land <= 3) this.log(String.format(Locale.ROOT, "from further up? down in %d, %.1f %.1f %.1f, aim %.1f", land, this.at(0), next, this.at(2), this.crosshair(REACH + 2.5, 0.1)));
        if (next > REACH - 0.2 || next < 2.1) return false;
        for (int k = 1; k < 5 && land - k >= 2; k++) if (this.at(k) < 2.5) return false; // there is a tick for it anyway
        return this.crosshair(REACH + 2.5, 0.1) < 90.0;
    }

    /** What the hand holds between two hits. */
    private void ready() {
        this.ready(99);
    }

    /** @param due ticks until the next hit: the hand needs a few of them to be loaded */
    private void ready(int due) {
        if (this.now - this.lungeAt <= (CRIT > 0 ? 0 : 1) || this.now - this.smashAt <= 1 || this.now == this.stunAt) return;
        if (CRIT > 0 && due <= 6 && this.me.method_7261(due - 0.5F) > 0.9F) return; // loaded in time: another item would start all over
        int pole = REACH > 3.0 && due < 60 && !this.saving ? this.bar(FightBase::spear) : -1;
        if (pole >= 0 && this.bar(SpearMaceBot::mace) >= 0) { // who aims with the spear reaches further, whatever hits in the end
            if (this.held() == pole ? this.me.method_7261(due - 1.0F) >= 0.93F || this.poleAt == this.switchedAt && this.now - this.poleAt <= 6 : this.steady && due > poleLoads(this.item(pole)) && due < 45) {
                this.slot(pole);
                return;
            }
        }
        if (SHOW > 0) {
            if (this.showing() && (due > (CRIT > 0 ? 9 : 7) || this.now - this.smashAt < 6)) return;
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
                if (SWIFT <= 0 && (this.held() == spear ? this.me.method_7261(due - 7.0F) >= 1.0F : due > 30 && this.flat() > 3.0)) {
                    this.slot(spear);
                    return;
                }
            }
        }
        int s = this.bar(SpearMaceBot::wind);
        if (WISE > 0 && due < 60 && !this.saving && this.bar(SpearMaceBot::mace) >= 0) { // the item held before the smash gives it its damage
            int blade = this.bar(FightBase::sword), axe = this.bar(FightBase::axe);
            for (int i : new int[]{axe, blade}) if (i >= 0 && this.held() == i && this.me.method_7261(due - 1.0F) >= 0.97F) return;
            if (this.flat() < 2.6 && this.now - this.lungeAt > 1) {
                if (axe >= 0 && due > 23 && due < 34) s = axe;
                else if (blade >= 0 && due > 14 && due < 34) s = blade;
            }
        }
        if (s < 0) s = this.bar(FightBase::sword);
        if (s >= 0) this.slot(s);
    }

    private int showUntil, poleAt = -1;
    /** The keys alone bring us over them, no dash is needed any more. */
    private boolean steady;

    /** Ticks until this spear is loaded. */
    private static double poleLoads(class_1799 s) {
        String id = id(s);
        return 1.0 + 0.93 * 20.0 * (id.startsWith("netherite") ? 1.15 : id.startsWith("diamond") ? 1.05 : id.startsWith("iron") || id.startsWith("golden") ? 0.95 : id.startsWith("copper") ? 0.85 : id.startsWith("stone") ? 0.75 : 0.65);
    }

    /** How far we hit: the aim still belongs to what was in the hand when it was taken. */
    private double reach() {
        return REACH > 3.0 && spear(this.me.method_6047()) && this.now > this.switchedAt ? REACH : 3.0;
    }

    /** Flying past them just out of reach: how near we get in the next ticks, seen from the eyes. */
    private double closest(int ticks) {
        class_243 e = this.eye(), v = this.me.method_18798();
        double best = 99.0, y = v.field_1351, x = v.field_1352, z = v.field_1350;
        for (int i = 1; i <= ticks; i++) {
            e = e.method_1031(x, y, z);
            y = (y - 0.08) * 0.98;
            x *= 0.91;
            z *= 0.91;
            best = Math.min(best, near(e, this.boxAt(this.later(i))));
        }
        return best;
    }

    /** Mace or spear stays in the hand for a moment after it was used, like with everybody. */
    private boolean showing() {
        return SHOW > 0 && this.now < this.showUntil;
    }

    /** Slot key and click in the same tick, the previous item's cooldown counts. */
    private void lunge() {
        int back = this.held();
        this.slot(this.bar(x -> spear(x) && level(x, "lunge") > 0));
        boolean early = this.me.method_75202(this.me.method_6047(), 0);
        boolean went = ((hook.mixin.MinecraftClientAccessor) this.mc).invokeDoAttack();
        if (FightBase.LOG) this.log("thrust " + (went ? "goes out" : "refused, " + (early ? "not loaded" : "locked after a miss")));
        this.lungeAt = this.now;
        this.backTo = SHOW > 0 ? -1 : back;
        // seen for not quite half a second, then the wind charge is back in the hand and loads
        this.showUntil = this.now + (int) (SWIFT > 0 ? LUNGESHOW : SHOW * 1.6);
        this.lungeCount++;
        this.log(String.format(Locale.ROOT, "lunge pitch %.0f food %d move %.2f", this.me.method_36455(), this.me.method_7344().method_7586(), this.me.method_18798().method_37267()));
    }

    private static final double SWIFT = n("swift", 1), LUNGESHOW = n("lungeshow", 8), RUSH = n("rush", 0.6), RUSHFROM = n("rushfrom", 6.0), RUSHGAP = n("rushgap", 24), KEEN = n("keen", 3.2), DASHLOOK = n("dashlook", 1.3), DASHFOOD = n("dashfood", 9);
    private int rushUntil = -100, rushNext, rushDash = -100;
    int rushes;

    /**
     * In over the ground: a sprint jump with the dash of the spear, and the wind charge right in front of them. Decided once and gone
     * through with; it only ends early when a mace comes down on us.
     */
    private boolean rush(double flat, double up) {
        if (SWIFT <= 0 || RUSH <= 0 || !this.lunges.getValue()) return false;
        double yaw = this.yawTo(this.later(4));
        if (this.now >= this.rushUntil) {
            if (this.now < this.rushNext || !this.me.method_24828() || flat < RUSHFROM || flat > 17.0 || up > 2.5 || up < -3.0 || this.danger() < 99 || this.life() < 8.0) return false;
            if (this.me.method_7344().method_7586() <= DASHFOOD || this.bar(x -> spear(x) && level(x, "lunge") > 0) < 0 || this.now - this.lungeAt < 8 || !this.sees() || !this.free(yaw, Math.min(flat - 2.0, 8.0))) return false;
            this.rushNext = this.now + (int) RUSHGAP + this.dice.nextInt(40);
            if (this.dice.nextDouble() > RUSH) return false;
            this.rushUntil = this.now + 30;
            this.rushDash = -100;
            this.rushes++;
            this.log(String.format(Locale.ROOT, "rush flat %.1f food %d", flat, this.me.method_7344().method_7586()));
        }
        boolean dashed = this.rushDash > 0;
        if (this.danger() < 14 || flat < 4.4 || dashed && this.me.method_24828() && this.now - this.rushDash > 3) { // there: the wind charge takes over
            this.rushUntil = -100;
            return false;
        }
        this.doing = "Rushing at " + this.foeName();
        if (!dashed || this.now - this.rushDash > (int) LUNGESHOW) this.take(SpearMaceBot::wind); // loads in five ticks, and it is needed right after
        if (dashed) this.watch(0.45, 0.9, 12);
        else this.look(yaw, 5.0, DASHLOOK);
        this.go(yaw, true);
        if (dashed) return true;
        boolean loaded = this.me.method_7261(1.0F) >= 1.0F && this.now - this.lungeAt > 7;
        if (this.off(yaw, 5.0) > 12.0 || !loaded) return true;
        // on the ground it is three blocks, out of a jump it carries them all the way
        if (this.me.method_24828() && flat > 8.5) {
            if (this.me.method_5624()) this.jump = true;
            return true;
        }
        if ((this.me.method_24828() || this.me.method_18798().field_1351 > -0.1) && this.off(yaw, 5.0) < (DASHLOOK > 1.0 ? 9.0 : 7.0) && this.lungeReady()) {
            this.lunge();
            this.rushDash = this.now;
        }
        return true;
    }

    // ------------------------------------------------------------------ the fight

    @Override
    void fight() {
        this.mouse.top = this.catchStep == 1 || this.catchStep == 2 ? CATCHTOP : TOP;
        class_243 place = this.me.method_73189();
        this.myStep = this.myPlace == null || place.method_1022(this.myPlace) > 5.0 ? class_243.field_1353 : place.method_1020(this.myPlace); // measured: the game itself has forgotten it by now
        this.myPlace = place;
        if (UPBACK > 0 && this.catchStep == 0 && this.now - this.windAt < 20 && this.now - this.catchThrown < 26 && Math.abs(this.me.method_36455()) > 60.0) this.must = true; // thrown: nobody keeps staring into the sky
        this.fingers = this.me.method_24828() ? FINGERS : Math.min(FINGERS, AIRKEYS); // short taps steer the fall
        this.stock();
        if (this.backTo >= 0 && this.now > this.lungeAt && this.now > this.swapAt + 2) {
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
        if (this.catching() || this.higher()) return;
        if (FIX > 0 && air) {
            boolean strikes = this.fallen() > 2.0 && this.flat() < 3.5 && this.me.method_18798().field_1351 < 0.0;
            if (this.bareHand() && !strikes && this.totem()) return;
            if (!strikes && !this.saving && (FIX < 2 && this.now - this.poppedAt < 40 && life < 11.0 || life < 5.0) && gap < (FIX < 2 ? 13.0 : 9.0)) {
                this.doing = "Getting away";
                if (this.pearlAway(this.away())) return;
            }
        }
        if (this.foe.method_23318() > this.me.method_23318() + 2.2 && this.foeAir > 5) this.foeUpAt = this.now;
        if (!air) {
            if (this.flying) this.landed(gap);
            this.flying = false;
        } else if (this.fallen() > (this.now < this.roundUntil ? 1.6 : COMMIT > 0 ? this.runs() && this.life() < 11.0 ? 3.0 : 1.35 : 1.0) || this.now - this.windAt < 40 && this.me.method_18798().field_1351 > -0.2 && this.top > 0 && (HOPS <= 0 || this.me.method_18798().field_1351 > 0.45 || this.below() > 1.4)) this.flying = true;
        else if (LATCH <= 0) this.flying = false;
        // a jump out of the way is still on the way: he goes through with it
        if (HOPS > 0 && this.flying && this.now - this.slipAt <= 2 && this.below() < 2.4 && this.foe.method_23318() > this.me.method_23318() + 1.0) this.flying = false;
        if (this.flying) {
            if (AIREAT <= 0) this.stopEating();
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
        if (this.eating || life <= this.eatAt.getValue() && (!this.regenerates() || FIX > 0 && this.me.method_6067() < 1.0F) || this.me.method_7344().method_7586() <= (FIX == 1 && gap > 8.0 ? 13 : FIX > 1 && gap > 9.0 ? 10 : 8) || this.breather(gap)) {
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
        if (this.potions(gap, this.danger())) return;
        this.floor(gap);
        this.flair(gap);
    }

    /** Down again: a smash that hit nothing counts, and it is decided whether the next moments belong to the ground. */
    private void landed(double gap) {
        if (this.flewUp) this.missed = this.hitThisTime ? 0 : this.missed + 1;
        this.flewUp = this.hitThisTime = false;
        if (GROUND <= 0 || this.now < this.roundFrom || gap > 4.5 || this.life() < 9.0 || this.groundMace(true) < 0) return;
        boolean stays = this.now - this.foeUpAt > 70 && this.foe.method_24828();
        if (!stays || this.missed < 2 && this.dice.nextDouble() > ROUND) return;
        this.roundUntil = this.now + 24 + this.dice.nextInt(26);
        this.roundFrom = this.roundUntil + 50 + this.dice.nextInt(60);
        this.missed = 0;
        this.rounds++;
        this.log("ground round");
    }

    /** They stay down and near: a few hits with the Breach mace before it goes up again. */
    private boolean round(double gap) {
        if (this.now >= this.roundUntil) return false;
        if (gap > 5.5 || this.life() < 7.0 || this.foe.method_23318() > this.me.method_23318() + 2.0) {
            this.roundUntil = this.now;
            return false;
        }
        return true;
    }

    /** They just lost a totem and nothing threatens us: two quick nods of the knees while the arm loads. */
    private void flair(double gap) {
        if (FLAIR <= 0) return;
        if (this.foePopAt != this.flairFor) {
            this.flairFor = this.foePopAt;
            this.flairFrom = this.now - this.foePopAt < 5 && this.dice.nextInt(5) < 3 ? this.now + 4 : -100;
        }
        int t = this.now - this.flairFrom;
        if (t < 0 || t > 40 || this.launching || !this.me.method_24828() || gap < 3.6 || this.life() < 10.0 || this.danger() < 99 || this.jump) return;
        if (t > 11) this.flairFrom = this.now; // starts when there is room for it
        t = this.now - this.flairFrom;
        this.sneak = t % 5 < 3;
        if (t == 11) this.flairFrom = -100;
    }

    private int foeEats, punishes;

    /** They hold an apple or a steak to their mouth: they cannot hit, block or launch for a moment. */
    private boolean theyEat() {
        boolean eats = this.foe.method_6115() && this.foe.method_6030().method_58694(net.minecraft.class_9334.field_50075) != null;
        this.foeEats = eats ? this.foeEats + 1 : 0;
        return PUNISH > 0 && this.foeEats > 3; // nobody sees it at once
    }

    @Override
    boolean sticks() {
        return true;
    }

    private String foeName() {
        return this.foe.method_5477().getString();
    }

    // ------------------------------------------------------------------ on the ground

    private void floor(double gap) {
        double flat = this.flat(), up = this.foe.method_23318() - this.me.method_23318();
        boolean sky = !this.roof(6), canWind = this.windReady() && sky && this.bar(SpearMaceBot::mace) >= 0;
        boolean open = this.theyEat();
        if (open && this.foeEats == 4) {
            this.punishes++;
            this.log(String.format(Locale.ROOT, "they eat, %.1f away", flat));
        }
        this.top = 0;
        if (up > 3.5 || this.foeStep.field_1351 > 0.7) this.foeHigh = this.now;
        if (this.launching && this.now - this.windAt > 3) this.launching = false;
        if (this.corner(flat, up)) return;
        if (this.hunt(flat, up, sky)) return;
        if (this.pearlIn(flat, up)) return;
        // runs after them from far away: sprint, jump, dash
        if (flat > 17.0 || !this.sees() && flat > 4.0) {
            this.doing = "Going to " + this.foeName();
            int spear = this.bar(x -> spear(x) && level(x, "lunge") > 0);
            if (SHOW > 0 && this.lunges.getValue() && spear >= 0 && this.me.method_7344().method_7586() > 14) this.slot(spear); // it loads while running
            else this.ready();
            double yaw = this.yawTo(this.foe.method_73189());
            boolean dash = (flat > 20.0 || (open || SWIFT > 0) && flat > 9.0) && this.sees() && this.lungeReady() && this.me.method_7344().method_7586() > (SWIFT > 0 ? 11 : 14) && this.free(yaw, 9.0);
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
        if (this.combo(gap)) return;
        if (this.rush(flat, up)) return;
        // a pearl straight up gets twice as high: worth it against somebody with full health who stands still enough
        if (canWind && this.now - this.catchAt > CATCHGAP + this.catchRest && flat > CATCHFAR && this.danger() >= 99 && up < 2.0 && flat < (CATCHGAP < 100 ? 17.0 : 14.0) && this.life() > 9.0 && this.canCatch() && this.dice.nextInt(CATCHGAP > 200 ? 12 : 4) == 0) {
            this.climbs = false;
            this.startCatch();
            return;
        }
        if (!open && this.round(gap)) {
            this.doing = "Ground fight with " + this.foeName();
            this.melee(gap);
            return;
        }
        if (this.poleRound(gap, up)) return;
        if ((canWind || this.launching && this.now - this.windAt <= 3) && flat < 17.0 && up < 6.0) {
            this.launch(flat);
            return;
        }
        // straight above us with a mace: a sword is no use now, and it would take the spear its load for the dash aside
        if (CALM > 0 && up > 4.0 && this.danger() < 99) {
            this.doing = "Watching " + this.foeName();
            this.ready();
            this.watch(0.3, 0.9, 99);
            double way = this.foeStep.method_37267() > 0.12 ? Math.toDegrees(Math.atan2(-this.foeStep.field_1350, -this.foeStep.field_1352)) - 90.0 : this.me.method_36454();
            if (this.safe(way, 2.5, 3)) this.go(way, true);
            return;
        }
        // the wind charge loads: keep them busy with the sword, or stay out of the way
        this.melee(gap);
    }

    /** The spear reaches further, but it does not help a view that is not on them: how far beside them it may still be, in blocks. 0 = never mind the view. */
    private static final double SIGHT = n("sight", 0.6);
    /** Ticks a hit begun with the spear goes before the soft landing. 0 = the landing breaks it off. */
    private static final int POLED = Integer.getInteger("hook.mace.poled", 2);
    /** How quickly the view goes up for a pearl of his own; more than a hand can do looks like a machine. */
    private static final double UPWARD = Double.parseDouble(System.getProperty("hook.mace.upward", "0.8"));
    private static final double VAIN = n("vain", 2.0), SOFTLY = n("softly", 1), COMBO = n("combo", 1), COMBOMAX = n("combomax", 4), COMBOSTART = n("combostart", 0.5), NEARLUNGE = n("nearlunge", 2.6), LANDPITCH = n("landpitch", 79), PEARLIN = n("pearlin", 1);
    private int foeHigh = -1000, comboSeen = -100, comboLast = -100, comboHits, comboUntil = -100, comboNext, combos, pearlInUntil = -100, pearlInNext, pearlIns;

    /** They have just been hit and stand within reach: the next hit follows before anything else. Ends when they hit back, get away or come from above. */
    private boolean combo(double gap) {
        boolean jumper = this.now - this.foeHigh < 200;
        if (COMBO <= 0) return false;
        if (this.hitAt != this.comboSeen) {
            this.comboSeen = this.hitAt;
            this.comboHits = this.now - this.comboLast < 34 ? this.comboHits + 1 : 1;
            this.comboLast = this.now;
            if (this.comboHits == 2) this.combos++;
        }
        boolean can = gap < 5.6 && this.foe.method_23318() < this.me.method_23318() + 1.9 && this.danger() >= 99 && this.life() > 7.0 && !this.blocks() && this.blade() >= 0;
        boolean goes = this.comboHits >= 1 && this.comboHits < COMBOMAX && this.now - this.comboLast < 28;
        if (this.me.field_6235 > 7 && goes && this.now - this.comboLast > 6) this.comboHits = (int) COMBOMAX; // they have hit back: something else now
        if (!goes && can && gap < 3.8 && this.foe.method_24828() && this.now >= this.comboNext) { // begins one
            boolean stays = !jumper; // no mace falls on him from somebody who keeps to the ground: here he may stay on them
            this.comboNext = this.now + (stays ? 34 : 60) + this.dice.nextInt(45);
            if (this.dice.nextDouble() < (stays ? 0.9 : COMBOSTART)) this.comboUntil = this.now + 26;
        }
        if (!can || !goes && this.now >= this.comboUntil) return false;
        this.doing = "Combo on " + this.foeName();
        this.critNext = false;
        double yaw = this.yawTo(this.foe.method_73189());
        if (goes && gap > 4.1 && this.now - this.comboLast > 5 && this.lungeReady() && this.me.method_7344().method_7586() > DASHFOOD && this.off(yaw, 4.0) < 14.0 && this.free(yaw, Math.min(gap, 4.0))) { // thrown out of reach: the spear brings him after them
            this.go(yaw, true);
            this.watch(0.4, 0.85, 1);
            this.lunge();
            this.log(String.format(Locale.ROOT, "combo goes on with the spear, %.1f away", gap));
            return true;
        }
        this.melee(gap);
        return true;
    }

    /** A pearl right at them: when they are weak, eat, or have run off. Decided once, then thrown. */
    private boolean pearlIn(double flat, double up) {
        if (PEARLIN <= 0 || !this.pearls.getValue()) return false;
        if (this.now >= this.pearlInUntil) {
            if (this.now < this.pearlInNext || flat < 11.0 || flat > 36.0 || Math.abs(up) > 7.0 || !this.sees() || !this.me.method_24828() || this.danger() < 99 || this.life() < 10.0 || this.foeAir > 6 || this.pearlFlies() || this.amount(FightBase::pearl) <= 5) return false;
            boolean weak = this.foe.method_6032() + this.foe.method_6067() < 9.0F || this.foeEats > 3;
            this.pearlInNext = this.now + 20;
            if (!weak && this.dice.nextDouble() > 0.14) return false;
            this.pearlInUntil = this.now + 14;
        }
        int thrown = this.pearledAt;
        class_243 there = this.later((int) Math.min(18.0, flat * 0.8));
        class_243 d = dir(this.yawTo(there), 0.0);
        this.doing = "Pearling to " + this.foeName();
        boolean on = this.pearlTo(there.method_1031(-d.field_1352 * 1.2, 0.0, -d.field_1350 * 1.2));
        this.go(this.yawTo(there), true);
        if (!on || this.pearledAt != thrown) {
            if (on) {
                this.pearlIns++;
                this.log(String.format(Locale.ROOT, "pearl at them, %.1f away", flat));
            }
            this.pearlInUntil = -100;
            this.pearlInNext = this.now + 170 + this.dice.nextInt(120);
        }
        return on;
    }

    private void launch(double flat) {
        this.launching = true;
        double yaw = this.yawTo(this.foe.method_73189());
        if (SHOW > 0 && (this.now - this.smashAt <= 5 || this.now - this.lungeAt <= 5)) { // the hit first, then the eyes go down
            this.watch(0.45, 0.9, 99);
            this.hover(3.4, false);
            return;
        }
        if (LATCH > 0 && !this.me.method_24828() && this.now - this.windAt > 3 && this.fallsTo(this.me.method_23318() - this.below()) > 4) { // a hop: the eyes stay up until the feet are nearly down
            this.watch(0.45, 0.9, 99);
            if (flat > 2.0 && this.safe(yaw, 2.5, 3)) this.go(yaw, true);
            this.ready();
            return;
        }
        this.take(SpearMaceBot::wind);
        this.must = true;
        this.look(yaw, LATCH > 0 ? DEEP : flat > 3.0 ? PITCH : 89.0, 1.2);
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
            this.flewUp = true;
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
        if (this.now - this.swapAt <= 2) { // the mace has just hit: it is seen for a moment
            this.watch(0.45, 0.9, 12);
            this.hover(3.3, false);
            return;
        }
        if (this.poleHit(gap, shield)) return;
        if (s >= 0) this.slot(s);
        float load = this.me.method_7261(0.5F);
        int through = shield ? -1 : this.groundMace(false);
        double to = this.yawTo(this.foe.method_73189());
        this.watch(0.45, 0.9, this.armDue(gap));
        if (through < 0 || GROUND <= 0) {
            this.hover(this.now < this.poleUntil ? 3.5 : 2.6, true);
            if (load > 0.94F && this.crosshair(3.0, 0.0) <= 3.0 && this.now > this.switchedAt) {
                this.hit(this.foe);
                if (shield) this.stunAt = this.now;
            }
            return;
        }
        // out of reach while the arm loads, then in: with a jump for the critical hit, or straight with the sprint
        if (!this.me.method_24828()) {
            boolean falls = this.me.method_18798().field_1351 < 0.12;
            if (gap > 2.2) this.go(to, !falls && gap > 3.0);
            if (falls && this.me.method_5624() && gap < 3.3) {
                this.run = false;
                this.me.method_5728(false);
            }
            if (load > 0.92F && this.me.field_6017 > 0.0 && !this.me.method_5624()) this.breach();
            return;
        }
        if (load > (this.critNext ? 0.42F : 0.7F) || gap > 3.4) {
            if (gap > 1.3 && this.safe(to, 1.6, 3)) this.go(to + (gap > 2.0 ? 20.0 * this.circling() : 0.0), true);
            if (this.critNext && load > 0.45F && gap < 3.3) {
                this.jump = true;
                return;
            }
        } else this.hover(3.3, false);
        if (load > 0.94F && !this.critNext) this.breach();
        else if (load > 0.99F && gap < 2.8 && this.now - this.hitAt > 22) this.breach(); // no waiting for the perfect hit
    }

    /** Sword loaded, mace in the hand for the hit itself. */
    private boolean breach() {
        if (this.now <= this.switchedAt || this.crosshair(3.0, 0.0) > 3.0) return false;
        boolean crit = !this.me.method_24828() && this.me.field_6017 > 0.0;
        int back = this.held(), m = this.groundMace(crit);
        if (m >= 0) {
            this.slot(m);
            this.swapAt = this.now;
            this.backTo = back;
            this.breaches++;
        }
        this.hit(this.foe);
        this.critNext = this.dice.nextDouble() < 0.7;
        this.log("breach " + (m >= 0) + " crit " + crit);
        return true;
    }

    // ------------------------------------------------------------------ in the air

    /** Not right on top of them but a step in front: they stay in sight all the way down, nobody turns around in the last moment. */
    private class_243 before(class_243 there) {
        double x = there.field_1352 - this.me.method_23317(), z = there.field_1350 - this.me.method_23321(), l = Math.hypot(x, z);
        if (l < 1.0) {
            class_243 f = dir(this.me.method_36454(), 0.0);
            x = f.field_1352;
            z = f.field_1350;
            l = Math.max(0.01, Math.hypot(x, z));
        }
        return there.method_1031(-x / l * SHORT, 0.0, -z / l * SHORT);
    }

    private void sky() {
        class_243 v = this.me.method_18798();
        double fallen = this.fallen(), below = this.below();
        int t = this.fallsTo(this.foe.method_23318() + 1.2);
        class_243 there = this.later(Math.min(t, 14)), mine = this.drifts(Math.min(t, 30));
        if (STUNGAP > 0 && this.foe.method_6039() && this.slams.getValue() && this.bar(FightBase::axe) >= 0) { // the axe takes a shield only from the front
            class_243 face = dir(this.foe.method_5791(), 0.0);
            there = there.method_1031(face.field_1352 * 0.85, 0.0, face.field_1350 * 0.85);
        } else if (SHORT > 0) there = this.before(there);
        double dx = there.field_1352 - mine.field_1352, dz = there.field_1350 - mine.field_1350, miss = Math.hypot(dx, dz);
        double far = near(this.eye(), this.boxAt(this.later(1)));
        if (this.foe.method_23318() > this.me.method_23318() + 3.5 && !this.me.method_24828() || this.foeStep.field_1351 > 0.7 && this.now - this.hitAt > 12) this.foeHigh = this.now;
        this.doing = "Fighting " + this.foeName() + " from above";
        if (TRACE > 0) this.log(String.format(Locale.ROOT, "SKY t %d miss %.1f far %.1f flat %.1f up %.1f vy %.2f fell %.1f below %.1f he %d vy %.2f load %.2f lunge %b vx %.2f run %b side %.0f", t, miss, far, this.flat(), this.me.method_23318() - this.foe.method_23318(), v.field_1351, fallen, below, this.foeAir, this.foeStep.field_1351, this.me.method_7261(0.5F), this.lungeReady(), Math.hypot(v.field_1352, v.field_1350), this.me.method_5624(), wrap(Math.toDegrees(Math.atan2(dz, dx)) - 90.0 - this.me.method_36454())));
        if (this.airMeal(t, v, fallen, dx, dz)) return;

        // the shield went down one tick ago: now the mace
        if (this.now > this.stunAt && this.now <= this.stunAt + (STUNGAP > 0 ? this.stunGap + 2 : 1) && fallen > 1.5) {
            this.watch(0.55, 0.95, 1);
            if (this.now < this.stunAt + this.stunGap && this.downIn() > 1) return; // the axe is seen for a moment, then the mace
            if (this.smash(fallen, 3.0)) {
                this.slams2++;
                return;
            }
            if (STUNGAP > 0) return;
        }
        if (this.airGuard(v, fallen)) return;
        // they are higher and come down on us: out of their line, a strike from below is worth nothing
        int due = UNDER > 0 ? this.danger() : 99;
        if (due <= 12 && this.foe.method_23318() > this.me.method_23318() + 2.6 && fallen < 5.0) {
            double way = this.away();
            this.doing = "Out from under them";
            this.steady = false;
            this.go(way, true);
            if (this.lungeReady() && this.now - this.windAt > 2 && due > 1) {
                this.must = due <= 9;
                this.look(way, 2.0, 1.3);
                if (this.off(way, 2.0) < 14.0) {
                    this.lunge();
                    this.unders++;
                }
            } else this.watch(0.3, 0.9, 99);
            return;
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
        // the spear is out for a hit from further away: that hit comes first, a tick later it is over either way
        boolean poled = POLED > 0 && this.now - this.poleAt <= POLED && this.closest(2) < REACH - 0.05 && land > 1;
        boolean gone = !poled && falls && (t == 0 && far > 3.0 || miss > 3.4 && !this.lungeReady() && t < 7) || falls && this.me.method_23318() + 1.6 < this.foe.method_23318() - 2.0;
        // too fast for axe and mace one after the other: off the ground with a wind charge, and down again more slowly
        boolean tight = STUNSAVE > 0 && falls && STUNGAP > 0 && !this.saving && land >= 3 && land <= SAVELAND && this.windReady() && this.slams.getValue() && this.blocks() && this.now - this.stunAt > 12 && this.bar(FightBase::axe) >= 0 && this.slamTime(v) == 0;
        if (tight) {
            this.bounces++;
            this.log(String.format(Locale.ROOT, "no time for axe and mace, bounces first: down in %d, vy %.2f", land, v.field_1351));
        } else if (this.saving && land > 4 && far < 3.6 && fallen > 1.7 && this.me.method_23318() > this.foe.method_23318() - 0.8) this.saving = false; // they are in reach again: first the hit
        if (tight || (gone && land <= SAVELAND || this.saving) && hurts > SOFT && this.windReady() && !(overThem && far < 4.0 && !this.saving)) {
            this.saving = true;
            this.take(SpearMaceBot::wind);
            this.must = true;
            this.look(this.me.method_36454(), LATCH > 0 ? LANDPITCH : 88.0, SOFTLY > 0 ? Math.max(0.5, this.pace(Math.abs(LANDPITCH - this.me.method_36455()), land - (SAVETICK > 0 ? SAVETICK + this.lag() : 2) - 0.5)) : 1.25);
            this.doing = "Landing softly";
            if (this.me.method_36455() > Math.min(75.0, LANDPITCH - 7.0) && (SAVETICK > 0 ? land <= SAVETICK + this.lag() : below < 1.2 + Math.abs(v.field_1351) * SAVEAT) && this.now > this.switchedAt) { // the charge needs its moment to the ground and back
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
        for (int i = 1; i < t; i++) steer += (STEER > 0.0 ? 0.0245 : 0.0225) * (1.0 - Math.pow(0.91, i)) / 0.09;
        // the dash empties the hand: a hit less than eight ticks later is only half a hit
        boolean time = t >= (CRIT > 0 ? 9 : 8) || miss > 3.2 && t > 3; // the hand has to be loaded again until the hit
        this.steady = miss <= Math.max(1.6, steer + 0.9) && v.field_1351 < 0.25;
        double least = Math.max(1.6, SWIFT > 0 && this.me.method_7344().method_7586() > DASHFOOD ? Math.min(steer + 0.9, KEEN) : steer + 0.9);
        boolean near = NEARLUNGE > 0.0 && this.flat() < NEARLUNGE && miss < 4.2; // nearly over them already: the keys do it, no spear needed
        if (miss > least && VAIN > 0.0) { // even with the spear he comes down too far away: the dash is worth nothing here
            double k = (1.0 - Math.pow(0.91, t)) / 0.09;
            if (miss - this.lungePower() * k > VAIN) near = true;
        }
        if (miss > least && !near && time && this.lungeReady() && v.field_1351 < (SHOW > 0 ? EARLY : 0.06) && this.now - this.windAt > 2) {
            double k = (1.0 - Math.pow(0.91, t)) / 0.09, need = miss / Math.max(1.0, k), power = this.lungePower();
            double down = Math.toDegrees(Math.acos(Math.min(1.0, need / power)));
            down = Math.min(down, SWIFT > 0 ? 74.0 : 66.0);
            this.must = true;
            this.look(want, down, 1.15);
            if (this.bar(SpearMaceBot::wind) >= 0 && this.now - this.hitAt > 3) this.ready();
            if (this.off(want, down) < 5.0) this.lunge();
            return;
        }

        // down on them
        class_238 box = this.boxAt(this.later(1));
        if (miss > 0.6) this.steerYaw = want;
        boolean poking = this.tapState == 1 && this.now - this.tapSeen <= 2 && this.now - this.tapHit > 20; // the spear gets there three ticks before the mace
        this.ahead = poking || this.tapState == 1 && this.now == this.tapHit ? this.lead() : 0;
        if (!poking || !this.poke(v)) this.watch(0.55, 0.95, poking ? Math.max(1, t - 3) : ABOVE > 0 && this.foe.method_23318() > this.me.method_23318() + 1.0 && this.near3() > 3.4 ? 99 : Math.min(t, 40)); // they are above us: nothing to hit there
        this.ahead = 0;
        if (this.twice(v, t, land, fallen)) return;
        if (this.tapState != 1) this.ready(t);
        boolean duel = FIRST > 0 && this.foeAir > 3 && this.foeStep.field_1351 < 0.3 && this.foe.method_23318() > this.me.method_23318() - 1.5; // both in the air: whoever hits first is thrown up again
        if (!falls || fallen <= (WEAK > 0 && !duel ? 1.7 : 1.5)) {
            // on the way up past them: the sword or the spear may still hit
            return;
        }
        double reach = this.reach();
        if (STUNGAP > 0 && this.stun(v, land)) return;
        if (CRIT <= 0 && this.me.method_7261(0.5F) < 0.92F && this.poleAt != this.switchedAt && fallen < 14.0 && far > 1.2 && land > 2 && near(this.eye().method_1031(0.0, v.field_1351 * 1.1, 0.0), box) < reach - 0.3) return; // half loaded: one more tick
        double here = this.crosshair(reach, 0.0);
        if (here > reach) {
            this.chanceAt = -1;
            int pole = REACH > 3.0 && reach < REACH ? this.bar(FightBase::spear) : -1;
            if (pole >= 0 && far < REACH + 1.6 && this.now > this.switchedAt && (SIGHT <= 0.0 || far > 2.95 && this.crosshair(REACH + 2.5, SIGHT) < 90.0)) { // three blocks will not do: the spear, and the mace a tick later
                double most = this.closest(5);
                boolean further = this.fromFurther(fallen, land);
                if (further || most > 2.85 && most < REACH - 0.1 && this.closest(1) < REACH + (CRIT > 0 ? -0.1 : 0.3)) {
                    float load = this.me.method_7261(0.5F);
                    if (CRIT > 0 && load <= 0.9F && land > 3 && this.at(2) < REACH - 0.3 && this.at(2) > 2.1) return; // a tick later it counts in full
                    this.poleLoad = load;
                    if (further) this.earlies++;
                    this.slot(pole);
                    this.poleAt = this.now;
                    this.log(String.format(Locale.ROOT, "spear for reach, %.1f now %.1f at best", far, most));
                }
            }
            return;
        }
        if (this.chanceAt < 0) this.chanceAt = this.now;
        class_243 e = this.eye().method_1031(v.field_1352 * 0.91, (v.field_1351 - 0.08) * 0.98, v.field_1350 * 0.91);
        double next = near(e, this.boxAt(this.later(2)));
        boolean last = next > reach - 0.25 || next >= here - 0.05 || here < 1.9 || land <= 2 || this.foeAir > 0 && (here < 2.6 || reach > 3.0);
        if (duel && !last && this.now - this.smashAt >= 10) {
            last = true;
            this.firsts++;
        }
        if (CRIT > 0 && !duel) {
            if (this.better(reach, fallen, land) > 0) {
                this.waits++;
                return;
            }
            last = true;
        }
        if (!last || this.now - this.smashAt < 10 && fallen < 3.0) return;
        // a short fall hardly hurts: the hit waits for more of it as long as they stay in reach
        if (!duel && fallen < WEAK && next < reach - 0.15 && land > 2 && this.foe.method_6032() + this.foe.method_6067() > 7.0F && !(this.foeAir > 2 && this.foeStep.field_1351 < v.field_1351 - 0.1)) return;
        if (STUNGAP <= 0 && this.blocks() && this.slams.getValue()) {
            int a = this.bar(FightBase::axe);
            if (a >= 0 && next > 2.9 && land > 2 && next < here) return; // the mace has to reach them a tick after the axe
            if (a >= 0 && land > 1) {
                this.slot(a);
                this.hit(this.foe);
                this.stunAt = this.now;
                this.stuns++;
                this.log("stun");
                return;
            }
        }
        this.smash(fallen, reach);
    }

    // ------------------------------------------------------------------ spear and mace in one fall

    private static final double DTAP = n("dtap", 1), DTAPSHOW = n("dtapshow", 0.45), DTAPSURE = n("dtapsure", 1.08), DTAPMIX = n("dtapmix", 0.95), DTAPFAST = n("dtapfast", 2.6), LEADS = n("leads", 4);
    /** 0 = not decided in this fall, 1 = spear first, then the mace, 2 = not this time. */
    private int tapState, tapSeen = -100, tapHit = -100;
    int taps, tapsDone;

    /** What is on the screen is a moment old: the way there and back, and the smoothing of their steps. */
    private int lead() {
        return LEADS <= 0 ? 0 : (int) LEADS + this.lag();
    }

    /** Ticks a message needs to the server and back. */
    private int lag() {
        var info = this.mc.method_1562() == null ? null : this.mc.method_1562().method_2871(this.me.method_5667());
        return info == null ? 0 : Math.min(5, info.method_2959() / 50);
    }

    /** Health the raised spear takes: only the speed towards them counts, never the item in the hand before. */
    private double pierces(class_1799 pole, double speed) {
        var k = pole.method_58694(net.minecraft.class_9334.field_63632);
        if (k == null) return 0.0;
        int sharp = level(pole, "sharpness"), armor = this.armor();
        double hit = 1.0 + Math.floor(Math.max(0.0, speed) * 20.0 * k.comp_4962()) + (sharp > 0 ? 0.5 + 0.5 * sharp : 0.0);
        return hit * (1.0 - clamp(armor - hit / 5.0, armor / 5.0, 20.0) / 25.0) * this.guarded();
    }

    private static final double POKEAT = n("pokeat", 9), POKEFAR = n("pokefar", 4.1), CHASEAIM = n("chaseaim", 1.8), CHASEON = n("chaseon", 1.4);

    /** The view the spear needs at the moment it gets to them: from where the eyes are then to where the server has them then. It stands still until the spear is in, instead of running after them. */
    private boolean poke(class_243 v) {
        if (POKEAT <= 0 || LEADS <= 0) return false;
        class_243 e = this.eye();
        double vy = v.field_1351;
        int lead = this.lead();
        for (int k = 0; k <= POKEAT; k++) {
            if (k > 0) {
                e = e.method_1031(v.field_1352 * 0.91, vy, v.field_1350 * 0.91);
                vy = (vy - 0.08) * 0.98;
            }
            class_238 b = this.boxAt(this.later(k + lead));
            double far = near(e, b);
            if (far > POKEFAR) continue;
            if (far < 1.2) return false; // right over them already
            class_243 to = new class_243((b.field_1323 + b.field_1320) / 2.0, b.field_1322 + (b.field_1325 - b.field_1322) * 0.72, (b.field_1321 + b.field_1324) / 2.0);
            class_243 at = this.eye().method_1019(to.method_1020(e));
            this.must = true;
            this.look(this.shortWay(at, k + 1), this.pitchTo(at), 1.0);
            return true;
        }
        return false;
    }

    /**
     * Down on them with the spear held out: it reaches them first and takes the totem, and the mace takes the next one two ticks later, before
     * anybody touches the ground. Decided once in a fall and gone through with; a raised shield belongs to the axe.
     */
    private static final double TAPBACK = n("tapback", 3.7), TAPBY = n("tapby", 17), TAPSTANDS = n("tapstands", 2), TAPNEAR = n("tapnear", 2.3), TAPSIDE = n("tapside", 2.6), TAPRUN = n("taprun", 0.26);

    private boolean twice(class_243 v, int t, int land, double fallen) {
        if (DTAP <= 0) return false;
        if (this.now - this.tapSeen > 2) this.tapState = 0;
        this.tapSeen = this.now;
        int pole = this.bar(FightBase::spear);
        if (pole < 0 || this.bar(SpearMaceBot::mace) < 0) return false;
        // a held spear needs ten ticks until it counts, but no charge
        if (this.tapState == 0 && this.steady && t <= TAPBY && t >= (this.held() == pole ? 11 : 12)) {
            double vy = v.field_1351;
            for (int i = 0; i < t; i++) vy = (vy - 0.08) * 0.98;
            double falls = this.me.method_23318() - this.foe.method_23318() + Math.max(0.0, v.field_1351) * 6.0 + fallen, hurts = this.pierces(this.item(pole), -vy * 0.95), left = this.foe.method_6032() + this.foe.method_6067();
            boolean pops = hurts * DTAPSURE >= left, shows = falls > 7.0 && this.dice.nextDouble() < DTAPSHOW;
            boolean likes = this.dice.nextDouble() < DTAPMIX;
            double beside = this.flat(), runs = this.foeStep.method_37267();
            boolean under = (TAPSIDE <= 0 || beside < TAPSIDE && runs < TAPRUN) && (TAPSTANDS <= 0 || this.foeAir <= TAPSTANDS); // who comes up to him is there before the spear counts. // the spear needs them below him: on somebody who runs, the mace alone is the better hit
            this.tapState = under && !this.foe.method_6039() && falls > 4.0 && -vy <= DTAPFAST && (pops && likes || shows) ? 1 : 2; // too fast, and there is no time for two hits
            if (this.tapState == 2) this.log(String.format(Locale.ROOT, "mace alone, down in %d, falls %.1f, spear would take %.1f of %.1f beside %.1f runs %.2f air %d", t, falls, hurts, left, beside, runs, this.foeAir));
            if (this.tapState == 1) {
                this.taps++;
                this.log(String.format(Locale.ROOT, "spear then mace, down in %d, spear takes %.1f of %.1f beside %.1f runs %.2f", t, hurts, left, beside, runs));
            }
        }
        if (this.tapState != 1) return false;
        if (this.blocks()) { // the axe first
            this.tapState = 2;
            return false;
        }
        this.doing = "Spear, then mace";
        if (this.held() != pole) this.slot(pole);
        double here = this.now - this.tapHit > 20 && LEADS > 0 ? this.serverSees(4.5, this.lead()) : this.crosshair(4.5, 0.0);
        if (this.now - this.tapHit > 20) {
            if (t <= 24 && this.now > this.switchedAt) this.use = true;
            boolean up = this.me.method_6115() && this.me.method_6048() >= 9;
            if (up && here >= 2.0 && here <= 4.45) {
                this.tapHit = this.now;
                this.log(String.format(Locale.ROOT, "spear in at %.1f, vy %.2f", here, v.field_1351));
            } else if (here < 2.0 && v.field_1351 < 0.0) { // too near for the spear: the mace alone
                this.tapState = 2;
                this.use = false;
                return false;
            }
            double close = near(this.eye(), this.boxAt(this.later(0)));
            if (TAPBACK > 0 && this.tapHit != this.now && v.field_1351 < 0.0 && close < (up ? TAPBACK : TAPNEAR) && this.now > this.switchedAt) { // past the tip of the spear and nothing hit: the mace takes over instead of falling by without a hit
                this.log(String.format(Locale.ROOT, "spear not in, the mace alone: close %.1f here %.1f up %b used %d vy %.2f down in %d off %.0f %.0f", close, here, up, this.me.method_6048(), v.field_1351, land, wrap(this.yawTo(this.foe.method_5829().method_1005()) - this.me.method_36454()), this.pitchTo(this.foe.method_5829().method_1005()) - this.me.method_36455()));
                this.tapState = 2;
                this.use = false;
                return false;
            }
            return v.field_1351 >= 0.0 || here > 3.0 || up;
        }
        // the spear is in: the hand lets go of it, and the mace follows
        int since = this.now - this.tapHit;
        boolean felt = this.foe.field_6235 > 0 || this.foe.field_6008 > 10;
        this.use = since <= 1 && !felt; // the server counts it a tick after we see it
        double next = near(this.eye().method_1031(v.field_1352 * 0.91, (v.field_1351 - 0.08) * 0.98, v.field_1350 * 0.91), this.boxAt(this.later(2)));
        boolean last = land <= 1 || next > 2.95 && here <= 3.0;
        if (CHASEAIM > 0) { // two ticks are left: the crosshair stays on them all the way in, it does not wait where the spear was aimed
            // seen from where he strikes, not from where he is: he comes down more than a block a tick
            double sx = v.field_1352 * 0.91 * CHASEON, sy = ((v.field_1351 - 0.08) * 0.98) * CHASEON, sz = v.field_1350 * 0.91 * CHASEON;
            class_243 at = this.aimAt(this.boxAt(this.later(2)).method_989(-sx, -sy, -sz), 0.35, 0.92);
            if (at != null) {
                this.must = true;
                this.look(this.shortWay(at, 1), this.pitchTo(at), CHASEAIM);
            }
            if (since >= 1 && felt) last = true; // it has already counted
        }
        if (TRACE > 0) {
            class_243 c = this.foe.method_5829().method_1005(), e = this.eye();
            this.log(String.format(Locale.ROOT, "TWICE since %d felt %b last %b here %.1f next %.1f land %d off yaw %.0f pitch %.0f vy %.2f", since, felt, last, here, next, land, wrap(Math.toDegrees(Math.atan2(c.field_1350 - e.field_1350, c.field_1352 - e.field_1352)) - 90.0 - this.me.method_36454()), this.pitchTo(c) - this.me.method_36455(), v.field_1351));
        }
        if (since < 2 && !last) return true;
        if (here <= 3.0 && fallen > 1.5 && this.smash(fallen, 3.0)) {
            this.tapsDone++;
            this.tapState = 2;
            this.log("mace " + since + " ticks after the spear");
            return true;
        }
        return here > 3.0 && land > 1;
    }

    private static final double STUNSAVE = n("stunsave", 1), STUNREACH = n("stunreach", 3.0);
    private int meals, stunGap = 1, slams2, bounces;

    /** How many ticks are left for the mace when the axe hits at the first chance of this fall; -1 = it does not get there. */
    private int slamTime(class_243 v) {
        class_243 e = this.eye();
        double vy = v.field_1351, left = this.below();
        int first = -1, n = 0;
        for (int k = 0; k <= 10; k++) {
            if (k > 0) {
                e = e.method_1031(v.field_1352 * 0.91, vy, v.field_1350 * 0.91);
                left += vy;
                vy = (vy - 0.08) * 0.98;
                if (left < 0.02) break;
            }
            boolean in = near(e, this.boxAt(this.later(k))) <= STUNREACH - 0.04;
            if (in && first >= 0) n++;
            else if (in) first = k;
            else if (first >= 0) break;
        }
        return first < 0 ? -1 : n;
    }

    private int downIn() {
        return this.fallsTo(this.me.method_23318() - this.below());
    }

    /** They hold a shield up: the axe comes out early enough to be seen, takes it away as soon as they are in reach, and the mace follows a moment later. */
    private boolean stun(class_243 v, int land) {
        int a = this.bar(FightBase::axe);
        if (a < 0 || !this.slams.getValue() || this.now - this.stunAt < 12) return false;
        boolean up = this.blocks();
        if (!up && !this.slamsAnyway(this.fallen())) return false;
        double here = this.crosshair(3.0, 0.0);
        class_243 e = this.eye(), face = dir(this.foe.method_5791(), 0.0);
        double vy = v.field_1351, far = near(e, this.foe.method_5829()), left = this.below(), front = (this.me.method_23317() - this.foe.method_23317()) * face.field_1352 + (this.me.method_23321() - this.foe.method_23321()) * face.field_1350;
        // where the eyes are in the next ticks: how long they stay in reach of the mace, and when the axe gets there
        int stays = 0, comes = far <= STUNREACH ? 0 : 99;
        for (int k = 1; k <= 8; k++) {
            e = e.method_1031(v.field_1352 * 0.91, vy, v.field_1350 * 0.91);
            left += vy;
            vy = (vy - 0.08) * 0.98;
            if (left < 0.02) break; // down: the fall is over and the mace worth nothing
            double d = near(e, this.boxAt(this.later(k)));
            if (comes == 99 && d <= STUNREACH) comes = k;
            if (comes == 0 && d <= STUNREACH && stays == k - 1) stays = k;
        }
        if (!up && (comes > 0 || here > 3.0 || stays < SHOWSTAYS)) return false; // only when it costs nothing: the reach of the spear and the mace come first
        if (comes > 0) { // not there yet: the axe is in the hand already
            if (comes > AXESHOW || this.poleAt == this.switchedAt && this.now - this.poleAt < 2) return comes <= 2;
            this.slot(a);
            return true;
        }
        if (this.held() != a) this.slot(a);
        if (here > 3.0 || up && front < 0.12 && stays > 0) {
            if (TRACE > 0) this.log(String.format(Locale.ROOT, "STUNWAIT eye %.2f far %.2f front %.2f stays %d down %d vy %.2f off %.0f %.0f", here, far, front, stays, land, v.field_1351, this.yawTo(this.foe.method_5829().method_1005()) - this.me.method_36454(), this.pitchTo(this.foe.method_5829().method_1005()) - this.me.method_36455()));
            return true; // front: right above them it would slip past the shield, a moment later we are in front
        }
        this.stunGap = (int) Math.max(1.0, Math.min(stays, STUNGAP + (this.dice.nextInt(3) == 0 ? 1 : 0)));
        this.hit(this.foe);
        this.stunAt = this.now;
        this.stuns++;
        this.log("stun, mace in " + this.stunGap + ", time for " + stays + ", down in " + land + String.format(Locale.ROOT, ", in front %.2f", front));
        return true;
    }

    /** They are on the way up or far off: time for an apple before they are back, even when only a few hearts are gone. */
    private boolean breather(double gap) {
        if (GRAZE <= 0 || this.regenerates() || this.me.method_6067() > 1.0F || this.me.method_6032() > (float) (this.me.method_6063() - 3.0)) return false;
        return gap > 14.0 && this.foe.method_24828() || this.backIn() > 36 && gap > 6.0;
    }

    /** Ticks until they are down at our height again. */
    private int backIn() {
        double y = this.foe.method_23318() - this.me.method_23318() - 2.0, vy = this.later(1).field_1351 - this.foe.method_23318();
        if (this.foeAir < 2 || y <= 0.0 && vy <= 0.0) return 0;
        int n = 0;
        while (n < 90 && (y > 0.0 || vy > 0.0)) {
            y += vy;
            vy = (vy - 0.08) * 0.98;
            n++;
        }
        return n;
    }

    /** Low: the way up is the calmest place to eat an apple. The mouth closes at once when a smash or a landing comes up. */
    private boolean airMeal(int t, class_243 v, double fallen, double dx, double dz) {
        if (AIREAT <= 0) return false;
        int land = this.fallsTo(this.me.method_23318() - this.below()), left = this.eating && this.me.method_6115() ? 32 - this.me.method_6048() : 33;
        boolean low = this.life() <= Math.min(GRAZE > 1 ? 16.0 : 12.0, this.eatAt.getValue() + (GRAZE > 1 ? 4.0 : 0.0)) && (!this.regenerates() || this.me.method_6067() < 1.0F);
        boolean strikes = v.field_1351 < 0.0 && fallen > 2.5 && t <= 5 && this.flat() < 4.0 && this.life() > 4.0;
        if (!this.eating && (!low || v.field_1351 < 0.2 || land < left - 6 || this.now - this.windAt < 3) || strikes || this.danger() < 9 || land < 7 && left > 5 && fallen > 6.0) {
            this.stopEating();
            return false;
        }
        boolean first = !this.eating;
        if (!this.eat(true)) {
            this.stopEating();
            return false;
        }
        if (first) {
            this.meals++;
            this.log("eats in the air, down in " + land);
        }
        this.doing = "Eating in the air";
        this.steady = false;
        this.watch(0.3, 0.9, 99);
        if (Math.hypot(dx, dz) > 0.5) this.go(this.flat() < 9.0 && this.life() < 7.0 ? this.away() : Math.toDegrees(Math.atan2(dz, dx)) - 90.0, false);
        return true;
    }

    private boolean smash(double fallen, double reach) {
        int m = this.maceSlot(fallen);
        if (m < 0 || this.crosshair(reach, 0.0) > reach) return false;
        float before = this.foe.method_6032(), load = this.me.method_7261(0.5F);
        double counts = this.counts(0);
        int land = this.downIn();
        if (counts > 0.9 && land >= 2) this.crits++;
        this.slot(m);
        this.hit(this.foe);
        this.smashAt = this.now;
        this.showUntil = this.now + (int) (SHOW * 1.4);
        this.chanceAt = -1;
        this.smashes++;
        this.hitThisTime = this.flewUp = true;
        this.spent = true;
        this.fallBase = this.me.field_6017;
        this.fallenBest = Math.max(this.fallenBest, fallen);
        if (reach > 3.0) this.longs++;
        this.log(String.format(Locale.ROOT, "smash fallen %.1f health %.1f sprint %b reach %.1f load %.2f counts %.2f land %d", fallen, before, this.me.method_5624(), this.gap(), load, counts, land));
        return true;
    }

    // ------------------------------------------------------------------ pearl catch

    private int catchRest;

    private int againFor = -100, agains, higherAt = -100;
    private double higherFrom;

    /** The hit has just thrown us up: a pearl straight up and a wind charge after it, and the next hit falls from twice as high. */
    private boolean higher() {
        class_243 v = this.me.method_18798();
        if (this.higherAt > 0) {
            if (this.now - this.higherAt > 13 + (this.catchWaits - 1) * WAITMORE || !this.pearlFlies() && this.now - this.higherAt > 2 || this.me.method_24828()) {
                this.log(String.format(Locale.ROOT, "higher: %.1f up after %d ticks, %.1f over them, vy %.2f", this.me.method_23318() - this.higherFrom, this.now - this.higherAt, this.me.method_23318() - this.foe.method_23318(), v.field_1351));
                this.higherAt = -100;
                this.top = this.me.method_23318();
                return false;
            }
            this.doing = "Pearl catch";
            this.steady = false;
            this.watch(0.3, 0.9, 99);
            if (this.flat() > 1.5) this.go(this.yawTo(this.foe.method_73189()), false);
            return true;
        }
        if (this.over(v)) {
            this.climbs = true;
            this.startCatch();
            return true;
        }
        if (AGAIN <= 0 || this.againFor == this.smashAt || this.now - this.smashAt < 2 || this.me.method_24828()) return false;
        if (this.now - this.smashAt > 6) {
            this.againFor = this.smashAt;
            return false;
        }
        if (v.field_1351 < 0.7) return false;
        this.againFor = this.smashAt;
        if (this.dice.nextDouble() > AGAIN || this.foe.method_6032() + this.foe.method_6067() < AGAINLIFE || this.life() < 6.0 || this.flat() > 12.0 || !this.windReady() || !this.canCatch()) return false;
        if (this.foe.method_23318() > this.me.method_23318() + 2.0 || this.lands(v.field_1351) < UPNEEDS) return false;
        this.agains++;
        this.log(String.format(Locale.ROOT, "goes higher, vy %.2f", v.field_1351));
        this.climbs = false;
        this.startCatch();
        return true;
    }

    private static final double STILL = n("still", 0.8);
    private static final double ABOVE = n("above", 1);

    private double near3() {
        return near(this.eye(), this.boxAt(this.later(1)));
    }

    private static final double UPBACK = n("upback", 1);
    private double catchWas, catchPitch = -88.0;

    private boolean canCatch() {
        int p = this.bar(FightBase::pearl);
        return CATCH > 0 && this.catches.getValue() && p >= 0 && this.amount(FightBase::pearl) > 3 && !this.cools(this.item(p)) && !this.pearlFlies() && !this.roof(18) && !this.onTop(OVERTIME);
    }

    private static final double CLIMB = n("climb", 1), FIRST = n("first", 1);
    private boolean climbs;
    private int climbed, firsts, climbAt = -100;

    private static final double UPNEEDS = n("upneeds", 0);

    /** Ticks until he is back on the ground, when nothing happens. */
    private int lands(double vy) {
        double y = 0.0, floor = -this.below();
        for (int t = 1; t < 40; t++) {
            y += vy;
            vy = (vy - 0.08) * 0.98;
            if (y <= floor) return t;
        }
        return 40;
    }

    /** How far something still goes up that moves that fast. */
    private static double rise(double vy) {
        double up = 0.0;
        for (int i = 0; i < 40 && vy > 0.0; i++) {
            up += vy;
            vy = (vy - 0.08) * 0.98;
        }
        return up;
    }

    private static final double HOPS = n("hops", 1), OVERTIME = n("overtime", 13), SLIPJUMP = n("slipjump", 1);

    /** They are above us, close enough to steer over here, and down at our height within that time. */
    private boolean onTop(double ticks) {
        if (ticks <= 0 || this.foeAir < 2 || this.foe.method_23318() < this.me.method_23318() + 1.5 || this.flat() > 8.0) return false;
        double y = this.me.method_23318() + 2.4 + Math.max(0.0, this.me.method_18798().field_1351) * 3.0;
        for (int t = 1; t <= ticks; t++) if (this.later(t + this.serverAhead()).field_1351 < y) return true;
        return false;
    }

    /** Both of us go up, and they a moment later: they would come down on us. Pearl and wind charge while still in the air, and we are far above them. */
    private boolean over(class_243 v) {
        if (CLIMB <= 0 || this.me.method_24828() || this.foeAir < 2 || this.now - this.climbAt < 40 || this.now - this.windAt < 6 || v.field_1351 > 0.75 || v.field_1351 < 0.0 || VARIES > 0 && this.below() < 2.2 || this.life() < 4.0) return false;
        if (this.onTop(OVERTIME) || this.lands(v.field_1351) < UPNEEDS) return false; // eleven ticks it takes: they would be here first
        double mine = this.me.method_23318() + rise(v.field_1351), theirs = this.foe.method_23318() + rise(this.foeStep.field_1351);
        if (theirs < mine + 0.5 || theirs > mine + 14.0 || this.flat() > 10.0 || !this.canCatch() || this.bar(SpearMaceBot::wind) < 0) return false;
        this.climbAt = this.now;
        this.climbed++;
        this.log(String.format(Locale.ROOT, "climbs over them, they get %.1f higher, vy %.2f", theirs - mine, v.field_1351));
        return true;
    }

    private double catchYaw;
    private static final double VARIES = n("varies", 1);
    private int catchWaits, catchThrown;

    /**
     * Ticks between the pearl and the wind charge. One: they meet after half a second and he is up quickly. Each one more: longer on the way and
     * higher up. Somebody close or about to come down leaves no time for it, somebody far away, eating or up there himself does.
     */
    private int catchPause(boolean air, double vy) {
        if (VARIES <= 0) return 1;
        // two or three ticks, 2.4 on average, never the same: at once looks like a machine
        if (CATCHTHIRD > 0) return (int) CATCHLEAST + (this.dice.nextDouble() < CATCHTHIRD ? 1 : 0);
        int least = (int) CATCHLEAST, most = (int) CATCHMOST;
        if (this.climbs || this.danger() < 18) most = Math.max(least, most - 1); // no time to lose
        if (air) most = this.dice.nextDouble() < 0.25 ? least + 1 : least; // he falls meanwhile: each tick more is three more until they meet
        return least + this.dice.nextInt(Math.max(1, most - least + 1));
    }

    private static final int WAITMORE = (int) n("waitmore", 5);
    private int upSince = -100, upWaits;
    private double upFrom, upTop;
    private static final double CATCHLEAST = n("catchleast", 2), CATCHMOST = n("catchmost", 3), CATCHTHIRD = n("catchthird", 0.4), CATCHLINE = n("catchline", 0.15), CATCHLAST = n("catchlast", 4), CATCHOFF = n("catchoff", 0.7);

    private void startCatch() {
        this.catchStep = 1;
        this.mouse.top = CATCHTOP;
        this.catchAt = this.now;
        double round = this.flat() > 1.5 ? wrap(this.yawTo(this.foe.method_73189()) - this.me.method_36454()) : 0.0;
        this.catchYaw = this.me.method_36454() + (Math.abs(round) < n("catchturn", 60) ? round : 0.0); // a bit to their side on the way up, a half turn would come too late
        class_243 moves = this.stepNow();
        if (CATCHLINE > 0 && !this.me.method_24828() && moves.method_37267() > 0.1) { // in the air he keeps drifting: looks along his way, then both go up in one line
            double along = wrap(Math.toDegrees(Math.atan2(moves.field_1350, moves.field_1352)) - 90.0 - this.me.method_36454());
            if (Math.abs(along) < 80.0) this.catchYaw = this.me.method_36454() + along;
        }
        this.catchRest = this.dice.nextInt((int) Math.max(8.0, Math.min(60.0, CATCHGAP * 0.43)));
        this.catching();
    }

    private static final double HELD = n("held", 1), MEETS = n("meets", 1);
    private class_243 pearlFrom, pearlFlies;

    /** How far the last step went: whatever is thrown takes that along. */
    private class_243 myStep = class_243.field_1353, myPlace;

    private class_243 stepNow() {
        return this.myStep;
    }

    /** Where the wind charge has to go to run into the pearl: he has walked on or stopped since then, so straight up again would pass it. */
    private double[] meets(double yaw) {
        if (this.pearlFrom == null) return null;
        int gone = this.now - this.catchThrown, left = Math.max(0, this.catchWaits - gone);
        boolean air = !this.me.method_24828();
        class_1297 seen = CATCHLINE > 0 && gone > 0 ? this.ownPearl() : null;
        if (seen != null) { // he sees it fly: aims at where it really is
            this.pearlFrom = seen.method_73189();
            this.pearlFlies = seen.method_18798();
        }
        class_243 p = this.pearlFrom, v = this.pearlFlies, on = this.stepNow(), e = air ? this.eye().method_1031(on.field_1352 * left * 0.95, on.field_1351 * left, on.field_1350 * left * 0.95) : this.eye().method_1031(on.field_1352 * left * 0.7, 0.0, on.field_1350 * left * 0.7);
        double slows = left > 0 ? Math.pow(air ? 0.91 : 0.55, left) : 1.0, ox = on.field_1352 * slows, oz = on.field_1350 * slows, oy = this.me.method_24828() ? 0.0 : on.field_1351;
        for (int i = 0; i < (seen != null ? left : gone + left); i++) {
            v = new class_243(v.field_1352 * 0.99, (v.field_1351 - 0.03) * 0.99, v.field_1350 * 0.99);
            p = p.method_1019(v);
        }
        for (int t = 1; t <= 30; t++) {
            v = new class_243(v.field_1352 * 0.99, (v.field_1351 - 0.03) * 0.99, v.field_1350 * 0.99);
            p = p.method_1019(v);
            double x = p.field_1352 - e.field_1352 - ox * t, y = p.field_1351 - e.field_1351 - oy * t, z = p.field_1350 - e.field_1350 - oz * t;
            if (y <= 0.5 || Math.sqrt(x * x + y * y + z * z) > 1.5 * t) continue;
            double r = Math.toRadians(yaw), ahead = -Math.sin(r) * x + Math.cos(r) * z, side = -Math.cos(r) * x - Math.sin(r) * z;
            double most = CATCHLINE > 0 && Math.hypot(ahead, side) > 0.3 ? 100.0 : 45.0; // straight up it is only a small way for the eyes
            double turn = Math.hypot(ahead, side) > 0.15 ? clamp(Math.toDegrees(Math.atan2(side, ahead)), -most, most) : 0.0, a = Math.toRadians(turn);
            return new double[]{wrap(yaw + turn), -clamp(90.0 - Math.toDegrees(Math.atan2(Math.max(0.0, ahead * Math.cos(a) + side * Math.sin(a)), y)), CATCHLINE > 0 ? 58.0 : 72.0, 90.0)};
        }
        return null;
    }

    private class_1297 ownPearl() {
        for (class_1297 e : this.world.method_18112()) if (e instanceof net.minecraft.class_1684 t && t.method_24921() == this.me && !e.method_31481() && e.field_6012 > 0) return e;
        return null;
    }

    /** How far beside the pearl a wind charge thrown right now would pass it. 9 = never gets there. */
    private double passes() {
        class_1297 seen = this.ownPearl();
        if (seen == null) return 9.0;
        class_243 p = seen.method_73189(), v = seen.method_18798(), on = this.stepNow(), c = this.eye();
        class_243 u = dir(this.me.method_36454(), this.me.method_36455()).method_1021(1.5).method_1031(on.field_1352, this.me.method_24828() ? 0.0 : on.field_1351, on.field_1350);
        for (int t = 1; t <= 34; t++) {
            v = new class_243(v.field_1352 * 0.99, (v.field_1351 - 0.03) * 0.99, v.field_1350 * 0.99);
            double before = p.field_1351 - c.field_1351;
            class_243 p0 = p, c0 = c;
            p = p.method_1019(v);
            c = c.method_1019(u);
            double after = p.field_1351 - c.field_1351;
            if (after > 0.0) continue;
            double k = before <= 0.0 ? 0.0 : before / (before - after);
            return Math.hypot(p0.field_1352 + (p.field_1352 - p0.field_1352) * k - c0.field_1352 - (c.field_1352 - c0.field_1352) * k, p0.field_1350 + (p.field_1350 - p0.field_1350) * k - c0.field_1350 - (c.field_1350 - c0.field_1350) * k);
        }
        return 9.0;
    }

    /** Straight up: pearl, a tick later the wind charge. Where they meet we are, and the burst throws us higher still. */
    private boolean catching() {
        if (TRACE > 1 && this.now - this.catchThrown < 26) for (class_1297 e : this.world.method_18112()) {
            if (e == this.me || e == this.foe || e.method_23318() < this.me.method_23318() + 1.0 || Math.hypot(e.method_23317() - this.me.method_23317(), e.method_23321() - this.me.method_23321()) > 5.0) continue;
            this.log(String.format(Locale.ROOT, "THROWN %d after %d x %.2f y %.2f z %.2f w %.2f", e.method_5628(), this.now - this.catchThrown, e.method_23317() - this.pearlFrom.field_1352, e.method_23318() - this.pearlFrom.field_1351, e.method_23321() - this.pearlFrom.field_1350, e.method_17681()));
        }
        if (this.now - this.upSince < 26) {
            this.upTop = Math.max(this.upTop, this.me.method_23318());
            if (this.now - this.upSince == 25) this.log(String.format(Locale.ROOT, "caught after %d ticks pause: %.1f up", this.upWaits, this.upTop - this.upFrom));
        }
        if (this.catchStep == 0) return false;
        this.doing = "Pearl catch";
        if (this.now - this.catchAt > 40) {
            this.catchStep = 0;
            return false;
        }
        double yaw = NECK > 0 ? this.catchYaw : this.me.method_36454();
        boolean air = (this.againFor == this.smashAt && this.now - this.smashAt < 20 || this.climbs) && !this.me.method_24828();
        if (air && this.catchStep == 1 && this.me.method_18798().field_1351 < (this.climbs ? -0.4 : 0.1)) { // too late, it would only cost the next hit
            this.catchStep = 0;
            return false;
        }
        if (HELD > 0 && this.catchStep != 2 && this.bareHand()) { // just popped: the totem goes back into the hand while the view goes up, not after the catch
            if (this.catchStep == 1) {
                this.must = true;
                this.look(yaw, -88.0, UPWARD);
            }
            if (this.totem()) return true;
        }
        switch (this.catchStep) {
            case 1 -> {
                this.take(FightBase::pearl);
                this.must = true;
                this.look(yaw, -88.0, UPWARD);
                // both have to leave at the same angle, or they pass each other far up
                boolean still = STILL <= 0 || this.me.method_36455() < -84.0 && Math.abs(this.me.method_36455() - this.catchWas) < STILL && this.now > this.catchAt;
                this.catchWas = this.me.method_36455();
                if (this.me.method_36455() < -80.0 && still && this.now > this.switchedAt && (!this.climbs || this.windReady())) {
                    this.useHeld(class_1268.field_5808);
                    this.catchPitch = this.me.method_36455();
                    this.catchThrown = this.now;
                    class_243 on = this.stepNow();
                    this.pearlFrom = this.eye().method_1031(0.0, -0.1, 0.0);
                    this.pearlFlies = dir(this.me.method_36454(), this.me.method_36455()).method_1021(1.5).method_1031(on.field_1352, this.me.method_24828() ? 0.0 : on.field_1351, on.field_1350);
                    this.catchWaits = this.catchPause(air, this.me.method_18798().field_1351);
                    this.pearledAt = this.now;
                    this.take(SpearMaceBot::wind);
                    this.catchStep = 2;
                }
            }
            case 2 -> {
                this.must = true;
                double[] meets = MEETS > 0 ? this.meets(yaw) : null;
                this.look(meets == null ? yaw : meets[0], meets != null ? meets[1] : STILL <= 0 ? -88.0 : this.catchPitch, UPWARD);
                int waited = this.now - this.catchThrown;
                if (waited < this.catchWaits) return true;
                double beside = this.passes();
                if (CATCHLINE > 0 && beside > CATCHLINE && beside < 9.0 && waited < CATCHLAST) return true; // not in line with it yet
                this.catchWaits = waited;
                if (CATCHLINE > 0 && beside > CATCHOFF && beside < 9.0) { // that would only waste it: on with the fight
                    this.log(String.format(Locale.ROOT, "lets the pearl go, %.2f beside", beside));
                    this.catchStep = 0;
                    this.windAt = Math.max(this.windAt, this.now - 6);
                    return false;
                }
                this.useHeld(class_1268.field_5808);
                this.windAt = this.now;
                this.catchCount++;
                this.upSince = this.now;
                this.upWaits = this.catchWaits;
                this.upFrom = this.upTop = this.me.method_23318();
                this.catchStep = air ? 0 : 3;
                if (air) {
                    this.higherAt = this.now;
                    this.higherFrom = this.me.method_23318();
                }
                this.log("pearl catch" + (air ? " in the air" : "") + String.format(Locale.ROOT, ", waits " + this.catchWaits + ", pitch %.1f then %.1f passes %.2f wants %.1f turn %.0f moves %.2f", this.catchPitch, this.me.method_36455(), beside, meets == null ? 0.0 : meets[1], meets == null ? 0.0 : wrap(meets[0] - this.me.method_36454()), this.stepNow().method_37267()));
            }
            default -> {
                this.watch(0.3, 0.9, 99);
                if (!this.me.method_24828() && this.now - this.windAt > 1) {
                    this.top = this.me.method_23318();
                    this.catchStep = 0;
                    this.caught++;
                } else if (this.now - this.windAt > (CATCHFIX > 0 ? 4 : 25)) { // no standing around until they meet
                    this.catchStep = 0;
                }
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ out of danger

    private static final double BEHIND = n("behind", 3);

    /** The picture shows somebody who falls where they were a moment ago: so many ticks further down the server has them. */
    private int serverAhead() {
        return BEHIND <= 0 ? 0 : (int) BEHIND + this.lag();
    }

    /** Somebody comes down on us: when and how near. */
    private int danger() {
        if (this.foeAir < 3 || this.foe.method_23318() < this.me.method_23318() + 1.5) return 99;
        int late = this.serverAhead();
        for (int t = 1; t <= 22 + late; t++) {
            class_243 p = this.later(t);
            if (p.field_1351 < this.me.method_23318() + HIGH) return Math.hypot(p.field_1352 - this.me.method_23317(), p.field_1350 - this.me.method_23321()) < 4.0 ? Math.max(1, t - late) : 99;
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
        if (near(this.eye(), b) < 2.95 && this.inView(near.method_73189(), 95.0)) {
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

    private static final double CLEARS = n("clears", 12);

    private boolean dodge() {
        if (!this.dodges.getValue()) return false;
        int t = this.danger();
        // far enough beside them: nobody runs on with his back to an enemy who can not get to him any more
        if (CLEARS > 0 && t > 5 && this.flat() > CLEARS && this.missBy(this.me.method_36454(), false, Math.min(t, 20)) > 5.5) return false;
        if (COUNTER > 0 && t >= COUNTERAT && t < 99 && this.foe.method_23318() - this.me.method_23318() < 9.0 && this.windReady() && this.now - this.catchAt > 25 && this.canCatch()) {
            this.stopEating();
            this.counters++;
            this.log("counter catch, they are down in " + t);
            this.startCatch();
            return true;
        }
        if (this.raise(t)) return true;
        if (SLIP > 0 && this.slip(t)) return true;
        if (this.brace(t)) return true;
        if (t > (UNDER > 0 ? 18 : 9)) return false;
        int shield = GUARD > 0 ? this.bar(s -> id(s).equals("shield")) : -1;
        if (shield >= 0 && t <= 9 && !this.cools(this.item(shield)) && (t > 3 || this.held() == shield)) { // up with it, eyes on the one who comes down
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
        double yaw = this.yawTo(this.foe.method_73189());
        if (UNDER > 0) { // against the way they fly: turning around in the air takes them longest; and the same way until it is over
            if (this.now - this.dodgeAt > 3) this.dodgeWay = this.foeStep.method_37267() > 0.12 ? Math.toDegrees(Math.atan2(-this.foeStep.field_1350, -this.foeStep.field_1352)) - 90.0 : this.me.method_36454();
            this.dodgeAt = this.now;
            yaw = this.dodgeWay;
        }
        double best = yaw + 180.0;
        // under them and out behind their back is the way they can follow least
        for (double a : new double[]{0.0, 60.0, -60.0, 100.0, -100.0, 180.0}) if (this.free(yaw + a, 6.0)) {
            best = yaw + a;
            break;
        }
        if (QUICK > 0) { // the dash goes where the eyes are already: only they have time for it. One way, until it is over
            if (this.now - this.dodgeAt > 3) {
                double now = this.me.method_36454();
                this.dodgeWay = now;
                for (double a : new double[]{0.0, 25.0, -25.0, 50.0, -50.0, 80.0, -80.0, 120.0, -120.0, 180.0}) if (this.free(now + a, 6.0)) {
                    this.dodgeWay = now + a;
                    break;
                }
            }
            this.dodgeAt = this.now;
            best = this.dodgeWay;
        }
        this.stopEating();
        this.must = t <= 9;
        this.look(best, 3.0, QUICK > 0 ? 1.4 : 1.2);
        this.handy();
        this.go(best, true);
        if (LOG && t <= 7) this.log(String.format(Locale.ROOT, "dodge due %d loaded %.2f off %.0f food %d since dash %d hand %s", t, this.me.method_7261(0.0F), this.off(best, 3.0), this.me.method_7344().method_7586(), this.now - this.lungeAt, id(this.me.method_6047())));
        // on the ground a dash is over after three blocks, in the air it carries fifteen: off the ground first, and late, so that they cannot follow
        boolean turned = this.off(best, 3.0) < 14.0 || QUICK > 0 && Math.abs(this.me.method_36455()) < 24.0 && Math.abs(wrap(best - this.me.method_36454())) < 25.0;
        if (HOP > 0 && this.me.method_24828()) {
            if (t <= LATE && t > 1 && turned && this.me.method_7261(1.0F) >= 1.0F && this.me.method_7344().method_7586() > 6 && this.now - this.lungeAt > 7) this.jump = true;
            if (t > 2) return true;
        }
        if (t <= (HOP > 0 ? LATE : UNDER > 0 ? 8 : 6) && this.lungeReady() && (this.off(best, 3.0) < 14.0 || QUICK > 0 && Math.abs(this.me.method_36455()) < 24.0 && Math.abs(wrap(best - this.me.method_36454())) < 25.0)) {
            this.lunge();
            this.dashes++;
        }
        return true;
    }

    /** For a dash any loaded hand will do, the spear comes into it only with the click: nothing is changed that would have to load again. */
    private void handy() {
        if (HANDY > 0 && this.now > this.switchedAt && this.me.method_7261(0.0F) >= 1.0F) return;
        this.ready();
    }

    /** Room to go there; in the air it does not matter how far down the ground is, as long as there is some. */
    private boolean clearWay(double way, double far) {
        return this.free(way, far) || AIRSLIP > 0 && !this.me.method_24828() && this.safe(way, far, 24);
    }

    private static final double SLIPSAFE = n("slipsafe", 2.0);
    private double slipWay, slipMiss;
    private int slipAt = -100, slips, slipKept;
    private boolean slipJump;

    /** How far they pass by at the closest while they are low enough to hit, if we run this way and they steer after us as well as anybody can in the air. */
    private double missBy(double way, boolean jump, int t) {
        double a = Math.toRadians(way), wx = -Math.sin(a), wz = Math.cos(a), sp = this.me.method_6029() * (this.me.method_5624() ? 1.0 : 1.3);
        class_243 at = this.me.method_73189(), v = this.me.method_18798();
        double x = at.field_1352, y = at.field_1351, z = at.field_1350, vx = v.field_1352, vy = v.field_1351, vz = v.field_1350, sx = 0, sz = 0, svx = 0, svz = 0, least = 9.0;
        boolean ground = this.me.method_24828();
        double floor = Math.floor(y + 0.01);
        int late = this.serverAhead();
        for (int k = 1; k <= t + 4; k++) {
            if (ground && jump) {
                vy = 0.42;
                vx += wx * 0.2;
                vz += wz * 0.2;
            }
            double push = ground ? sp * 0.98 : 0.0255;
            vx += wx * push;
            vz += wz * push;
            x += vx;
            z += vz;
            double hold = ground ? 0.546 : 0.91;
            vx *= hold;
            vz *= hold;
            if (!ground || jump) {
                y += vy;
                vy = (vy - 0.08) * 0.98;
                ground = false;
                if (y <= floor && vy < 0.0) {
                    y = floor;
                    ground = true;
                }
            }
            class_243 f = this.later(k + late);
            double fx = f.field_1352 + sx, fz = f.field_1350 + sz, dx = x - fx, dz = z - fz, d = Math.max(0.01, Math.hypot(dx, dz));
            svx = (svx + dx / d * 0.024) * 0.91;
            svz = (svz + dz / d * 0.024) * 0.91;
            sx += svx;
            sz += svz;
            double up = f.field_1351 - y;
            if (up > 4.4) continue;
            // eye to the nearest point of the body
            double ey = Math.max(0.0, f.field_1351 + 1.62 - (y + 1.8)), h = Math.max(0.0, d - 0.3);
            least = Math.min(least, Math.sqrt(h * h + ey * ey));
        }
        return least;
    }

    /** Somebody comes down on him: he runs where they can not follow. Keeps to his way as long as it is nearly as good as the best one, and turns once when they have bought it. */
    private boolean slip(int t) {
        if (t >= 99) {
            if (this.now - this.slipAt > 3 || this.foe.method_24828() || this.foe.method_23318() < this.me.method_23318() + 1.0) return false;
            t = 3; // nearly past him
        }
        if (t > SLIPFROM) return false;
        if (this.webOn(this.me) != null) return false;
        boolean going = this.now - this.slipAt <= 3;
        double best = -1.0, bestWay = this.slipWay;
        boolean bestJump = false;
        double view = this.me.method_36454();
        for (int i = 0; i < 16; i++) {
            double way = view + i * 22.5;
            if (!this.clearWay(way, 3.5)) continue;
            for (int j = 0; j < 2; j++) {
                if (j == 1 && (SLIPJUMP <= 0 || !this.me.method_24828() || this.me.method_7344().method_7586() <= 6)) continue;
                double by = this.missBy(way, j == 1, t);
                // a mace reaches three blocks: a way that is out of it is worth a turn of the head
                double m = Math.min(5.5, by) + SLIPSAFE * Math.max(0.0, Math.min(1.0, (by - 2.7) / 0.9)) - Math.abs(wrap(way - view)) / 180.0 * 0.5 - (NECK > 0 ? Math.max(0.0, Math.abs(wrap(way - view)) - 70.0) / 110.0 * 2.5 : 0.0) - this.winds(way) / 60.0;
                if (m > best) {
                    best = m;
                    bestWay = way;
                    bestJump = j == 1;
                }
            }
        }
        if (best < 0.0) {
            if (LOG) this.log("no way to slip, down in " + t);
            return false;
        }
        double kept = going && this.clearWay(this.slipWay, 2.5) ? this.missBy(this.slipWay, false, t) : -1.0;
        if (!going || kept < Math.min(3.6, best - (SLIPSAFE > 0 ? 1.0 : 0.0)) - SLIPKEEP && this.now - this.slipKept > 4) {
            if (!going) this.slips++;
            this.slipWay = wrap(bestWay);
            this.slipJump = bestJump;
            this.slipKept = this.now;
            this.slipMiss = best;
            if (LOG) this.log(String.format(Locale.ROOT, "slips %s, down in %d, turn %.0f jump %b, they miss by %.1f (kept %.1f)", going ? "again" : "away", t, wrap(bestWay - view), bestJump, this.missBy(bestWay, bestJump, t), kept));
        }
        this.slipAt = this.now;
        this.doing = "Dodging";
        this.stopEating();
        this.must = true; // no time to think about the last turn
        this.look(this.slipWay, 4.0, 1.4);
        this.handy();
        this.go(this.slipWay, true);
        boolean turned = this.off(this.slipWay, 4.0) < 14.0 || Math.abs(this.me.method_36455()) < 24.0 && Math.abs(wrap(this.slipWay - this.me.method_36454())) < 25.0;
        boolean dash = turned && this.me.method_7261(1.0F) >= 1.0F && this.me.method_7344().method_7586() > 6 && this.now - this.lungeAt > 7 && this.lunges.getValue();
        if (this.me.method_24828()) {
            if (dash ? t <= LATE && t > 1 : this.slipJump && turned && this.me.method_5624()) {
                this.jump = true;
                this.slipJump = false;
            }
            if (dash && t > 2) return true;
        }
        if (t <= LATE && turned && this.lungeReady()) {
            this.lunge();
            this.dashes++;
        }
        return true;
    }

    private int bracedAt = -100, braces;

    /** A raised spear hurts by how fast the two come together: who falls on it is hit first, from further away than a mace reaches. For the moments when no dash is possible. */
    private boolean brace(int t) {
        if (BRACE <= 0) return false;
        int pole = this.bar(FightBase::spear);
        boolean on = this.now - this.bracedAt <= 2;
        if (pole < 0 || t >= 99 && !on || this.foe.method_23318() < this.me.method_23318() + 1.5) return false;
        if (!on) {
            // it has to be up for eight ticks before it counts
            if (t < 9 || t > 14 || this.foe.method_23318() - this.me.method_23318() < 6.0) return false;
            boolean dash = this.lunges.getValue() && this.me.method_7344().method_7586() > 6 && this.me.method_24828() && (this.held() == pole ? this.me.method_7261((float) (t - LATE)) >= 1.0F : t - LATE >= 24) && this.free(this.me.method_36454(), 6.0);
            if (dash && BRACE < 2) return false;
            this.braces++;
            this.log("spear up, they are down in " + t);
        }
        this.bracedAt = this.now;
        this.doing = "Spear up";
        this.stopEating();
        this.slot(pole);
        this.watch(0.2, 0.75, 1);
        if (this.held() == pole && this.now > this.switchedAt) this.use = true;
        double way = this.foeStep.method_37267() > 0.12 ? Math.toDegrees(Math.atan2(-this.foeStep.field_1350, -this.foeStep.field_1352)) - 90.0 : this.away();
        if (this.safe(way, 1.5, 3)) this.go(way, false);
        return true;
    }

    private static final double AIRGUARD = n("airguard", 0);
    private int airGuardTill = -100, airGuards;

    /** They fall on him while he is in the air below them: aside with the spear, and when that is not possible the shield, until they are past. */
    private boolean airGuard(class_243 v, double fallen) {
        if (AIRGUARD <= 0 || !this.dodges.getValue()) return false;
        boolean on = this.now <= this.airGuardTill;
        double up = this.foe.method_23318() - this.me.method_23318();
        if (!on && (up < 2.4 || up > 16.0 || this.foeStep.field_1351 > -0.25 || this.flat() > 5.5)) return false;
        int due = 99; // when they are level with him: both of them move
        class_243 mine = null;
        for (int k = 1; k <= 14 && due == 99; k++) {
            class_243 p = this.later(k);
            mine = this.drifts(k);
            if (p.field_1351 - mine.field_1351 < HIGH) due = Math.hypot(p.field_1352 - mine.field_1352, p.field_1350 - mine.field_1350) < 4.2 ? k : 98;
        }
        if (!on && (due > 11 || due < 2)) return false;
        if (on && up < -0.5) {
            this.airGuardTill = -100;
            return false;
        }
        this.stopEating();
        double way = this.away();
        if (!on && this.lungeReady() && this.now - this.windAt > 2) {
            this.doing = "Out from under them";
            this.steady = false;
            this.must = due <= 6;
            this.look(way, 2.0, 1.3);
            this.go(way, true);
            if (this.off(way, 2.0) < 14.0) {
                this.lunge();
                this.unders++;
                this.log("aside in the air, they are down in " + due);
            }
            return true;
        }
        int shield = this.bar(s -> id(s).equals("shield"));
        if (shield < 0 || this.cools(this.item(shield)) || !on && due < 5) return false;
        if (!on) {
            this.airGuardTill = this.now + due + 2;
            this.airGuards++;
            this.log("shield in the air, they are down in " + due);
        }
        this.doing = "Blocking the smash";
        this.slot(shield);
        this.watch(0.2, 0.9, 1);
        if (this.now > this.switchedAt) this.use = true;
        this.go(way, false);
        return true;
    }

    private double dodgeWay;
    private int dodgeAt = -100;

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

    private static final double BRAVE = n("brave", 0), RAISES = n("raises", 0), SWAPS = n("swaps", 1), HUNTS = n("hunts", 1), SLAMSHOW = n("slamshow", 0.35), SHOWSTAYS = n("showstays", 2), POLELEAD = n("polelead", 1);
    private int braveUntil = -100, ranSeen = -100, ranFrom = -100, raiseSeen = -100, raised, swaps;
    private boolean raises;

    /** The shield against a smash: decided once for each time they come down, up early enough to count, with the eyes on them. */
    private boolean raise(int t) {
        if (RAISES <= 0 || t > 13) return false;
        int shield = this.bar(s -> id(s).equals("shield"));
        if (shield < 0 || this.cools(this.item(shield))) return false;
        if (this.now - this.raiseSeen > 12) this.raises = t >= 7 && this.dice.nextDouble() < RAISES;
        this.raiseSeen = this.now;
        if (!this.raises) return false;
        this.doing = "Blocking the smash";
        this.stopEating();
        this.slot(shield);
        this.watch(0.2, 0.9, Math.min(t, 6));
        if (this.now > this.switchedAt) this.use = true;
        if (this.safe(this.away(), 1.5, 3)) this.go(this.away(), false);
        if (this.use && t == 1) this.blocksDone++;
        return true;
    }

    private int swapHitAt = -100;

    /** Just out of reach of the loaded sword: the spear is swapped in for that one hit, its reach with the weight of the sword. Nobody needs that right in front of him. */
    private boolean poleHit(double gap, boolean shield) {
        if (SWAPS <= 0 || shield || gap < 2.6 || gap > 5.6) return false;
        int pole = this.bar(FightBase::spear), blade = this.blade();
        if (pole < 0 || blade < 0 || this.held() != blade || this.now <= this.switchedAt || this.now - this.swapHitAt < 18) return false;
        if (this.me.method_7344().method_7586() <= 8 || this.me.method_7261(0.0F) < 1.0F) return false; // the game refuses a thrust that is not fully loaded
        int lead = POLELEAD > 0 ? this.lead() : 0; // the server itself looks along the thrust: what counts is where it has them, not where they are seen
        this.ahead = lead;
        this.watch(0.45, 0.9, gap < 4.8 ? 2 : 5);
        this.ahead = 0;
        this.hover(this.now < this.poleUntil ? 3.5 : 2.6, true);
        double far = lead > 0 ? this.serverSees(4.35, lead) : this.crosshair(4.35, 0.0);
        if (lead > 0 && far > 4.35 && this.crosshair(3.0, 0.0) <= 3.0) far = 3.0; // near enough for the sword
        if (far > 3.0 && far <= 4.35) {
            this.lunge();
            this.backTo = blade;
            this.swapHitAt = this.now;
            this.swaps++;
            this.log(String.format(Locale.ROOT, "spear swap, hit from %.1f", far));
        } else if (far <= 3.0) this.hit(this.foe);
        return true;
    }

    private static final double POLES = n("poles", 0.5), POLEREST = n("polerest", 60);
    private int poleUntil = -100, poleNext, poleFrom, poleRounds;

    /** A short round for the spear swap: the sword loads a step out of their reach, then the spear reaches over the gap with its weight. Not when they are right in front of him, and not under a mace. */
    private boolean poleRound(double gap, double up) {
        boolean can = POLES > 0 && this.danger() >= 99 && this.life() > 7.0 && gap < 6.2 && up < 1.5 && up > -1.5 && !this.launching && this.sees() && !this.blocks() && this.me.method_7344().method_7586() > 8 && this.blade() >= 0 && this.bar(FightBase::spear) >= 0;
        if (this.now >= this.poleUntil) {
            if (!can || this.now < this.poleNext || gap < 2.4 || !this.me.method_24828()) return false;
            boolean soon = this.held() == this.blade() && this.me.method_7261(0.0F) > 0.4F;
            this.poleNext = this.now + (int) POLEREST + this.dice.nextInt(30);
            if (!soon && this.dice.nextDouble() > POLES) return false;
            this.poleFrom = this.now;
            this.poleUntil = this.now + (soon ? 14 : 24);
            this.poleRounds++;
        }
        if (!can || this.swapHitAt >= this.poleFrom) { // done: the wind charge takes over
            this.poleUntil = -100;
            return false;
        }
        this.doing = "Ground fight with " + this.foeName();
        this.melee(gap);
        return true;
    }

    private static final double CORNER = n("corner", 1);
    private int blind, cornerAt = -100, corners;
    private class_243 spot;

    /** A wall between them although they are close by: nobody fights through a wall, he goes to the nearest place that shows them again. */
    private boolean corner(double flat, double up) {
        this.blind = this.sees() ? 0 : this.blind + 1;
        if (CORNER <= 0 || this.blind < 4 || flat > 6.0 || up > 2.5 || this.danger() < 99 || this.life() < 5.0) {
            if (this.blind == 0) this.spot = null;
            return false;
        }
        if (this.spot == null || this.now - this.cornerAt > 10) {
            class_243 old = this.spot, eye = this.eye(), best = null, them = this.foe.method_33571();
            double toThem = this.yawTo(this.foe.method_73189()), least = 1.0E9;
            for (double r = 1.0; r <= 5.0; r += 0.8) for (int k = 0; k < 20; k++) {
                double yaw = k * 18.0, a = Math.toRadians(yaw), x = -Math.sin(a) * r, z = Math.cos(a) * r;
                double cost = r + Math.abs(wrap(yaw - toThem)) / 90.0 + (old != null ? Math.hypot(old.field_1352 - this.me.method_23317() - x, old.field_1350 - this.me.method_23321() - z) * 0.5 : 0.0);
                if (cost >= least || !this.free(yaw, r) || this.clip(eye.method_1031(x, 0.0, z), them).method_17783() == class_239.class_240.field_1332) continue;
                least = cost;
                best = this.me.method_73189().method_1031(x, 0.0, z);
            }
            if (this.spot == null && best != null) {
                this.corners++;
                this.log(String.format(Locale.ROOT, "around the corner, %.1f to go, they are %.1f away", Math.hypot(best.field_1352 - this.me.method_23317(), best.field_1350 - this.me.method_23321()), flat));
            }
            this.spot = best;
            this.cornerAt = this.now;
        }
        this.doing = "Around the corner to " + this.foeName();
        this.stopEating();
        this.ready();
        if (this.spot == null) { // no such place near by: the way there leads around the wall
            this.lookAlong(this.yawTo(this.foe.method_73189()), 5.0);
            this.walkTo(this.foe.method_73189(), 1.0, true);
            return true;
        }
        double yaw = this.yawTo(this.spot);
        this.lookAlong(yaw + wrap(this.yawTo(this.foe.method_73189()) - yaw) * 0.35, 4.0);
        this.go(yaw, Math.abs(wrap(yaw - this.me.method_36454())) < 45.0);
        return true;
    }

    private int highFor, goSeen = -100, goAt, aroundUntil = -100, huntAt = -100, hunts;
    private class_243 goFrom = class_243.field_1353;
    private boolean stuck;

    /** They stand somewhere up high, or a wall is in the way: a pearl after them, or up into the air. Nobody runs against a wall. */
    private boolean hunt(double flat, double up, boolean sky) {
        if (HUNTS <= 0) return false;
        this.highFor = up > 3.0 && this.foeAir < 3 ? this.highFor + 1 : 0;
        boolean wants = this.highFor > 0 || flat > 4.0 && !this.sees();
        if (!wants) {
            this.stuck = false;
            this.goSeen = -100;
            return false;
        }
        if (this.now - this.goSeen > 4) {
            this.goAt = this.now;
            this.goFrom = this.me.method_73189();
            this.stuck = false;
        } else if (this.now - this.goAt >= 14) {
            this.stuck = Math.hypot(this.me.method_23317() - this.goFrom.field_1352, this.me.method_23321() - this.goFrom.field_1350) < 1.4;
            this.goAt = this.now;
            this.goFrom = this.me.method_73189();
        }
        this.goSeen = this.now;
        if (this.danger() < 99 || this.life() < 5.0 || !(this.highFor > 7 || this.stuck)) return false;
        if (this.pearlFlies()) {
            this.doing = "Pearling to " + this.foeName();
            this.watch(0.3, 0.9, 99);
            return true;
        }
        int thrown = this.pearledAt;
        if (this.amount(FightBase::pearl) > 1 && this.pearlTo(this.foe.method_73189())) {
            this.doing = "Pearling to " + this.foeName();
            if (this.pearledAt != thrown) {
                this.hunts++;
                this.log(String.format(Locale.ROOT, "pearl after them, %.1f up, %.1f away", up, flat));
            }
            return true;
        }
        if (sky && this.me.method_24828() && flat < 16.0 && this.canCatch() && this.windReady() && this.now - this.catchAt > 45) {
            this.log(String.format(Locale.ROOT, "goes up after them, %.1f up, %.1f away", up, flat));
            this.climbs = false;
            this.startCatch();
            return true;
        }
        if (this.stuck) this.aroundUntil = this.now + 14;
        if (this.now < this.aroundUntil) { // along the wall until there is a way
            double yaw = this.yawTo(this.foe.method_73189());
            for (double a : new double[]{60.0, 90.0, 125.0}) for (int side : new int[]{this.circling(), -this.circling()}) if (this.free(yaw + a * side, 2.5)) {
                this.doing = "Going around to " + this.foeName();
                this.lookAlong(yaw + a * side, 4.0);
                this.go(yaw + a * side, true);
                return true;
            }
        }
        return false;
    }

    private int stunRoll = -100;
    private boolean stunStyle;

    /** They carry a shield and could raise it any moment, or simply because it looks good: axe and mace one after the other cost nothing. Decided once in a fall. */
    private boolean slamsAnyway(double fallen) {
        if (SLAMSHOW <= 0 || this.tapState == 1) return false;
        if (this.now - this.stunRoll > 3) {
            boolean has = id(this.foe.method_6047()).equals("shield") || id(this.foe.method_6079()).equals("shield");
            this.stunStyle = this.dice.nextDouble() < (has ? Math.max(SLAMSHOW, 0.6) : SLAMSHOW);
        }
        this.stunRoll = this.now;
        return this.stunStyle && fallen > 3.0;
    }

    /** Low or just popped with them close: gets away first, the apple comes after it. */
    private boolean escape(double gap) {
        // somebody high above is far away and still the one who smashes next
        boolean above = FLEE > 0 && this.foeAir >= 2 && this.foe.method_23318() > this.me.method_23318() + 1.5 && this.flat() < 13.0;
        boolean going = COMMIT > 0 && this.runs() && gap < 16.0 && this.life() < 15.0; // once on the run it goes on, also when they fall back
        if (!going && (gap > 7.0 && !above || this.life() > (FLEE > 0 ? 11.0 : 9.0))) return false;
        if (BRAVE > 0) { // with totems left nobody runs for long: a short way off, an apple, and back into them
            int spare = this.amount(FightBase::totem) + (totem(this.me.method_6079()) ? 1 : 0);
            if (!going && (this.now < this.braveUntil || this.life() > (spare >= 2 ? 5.0 : 9.0))) return false;
            if (this.now - this.ranSeen > 5) this.ranFrom = this.now;
            this.ranSeen = this.now;
            if (this.now - this.ranFrom > (spare >= 2 ? 34 : 60)) {
                this.braveUntil = this.now + 160;
                this.turned(this.me.method_36454(), -1);
                return false;
            }
        }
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
        if (NECK > 0) {
            this.leave(way, 3.0, gap);
            if (!this.runs()) return gap < 5.0 || above;
            if (COMMIT > 0) { // decided: he runs until it is over
                if (this.lungeReady() && this.off(way, 3.0) < 8.0 && gap < 7.0 && !this.me.method_24828()) this.lunge();
                return true;
            }
        } else {
            this.look(way, 3.0, 1.3);
            this.go(way, true);
            if (this.me.method_24828() && this.me.method_5624()) this.jump = true;
        }
        if (this.lungeReady() && this.off(way, 3.0) < 8.0 && gap < (HOP > 0 ? 7.0 : 5.0) && (HOP <= 0 || !this.me.method_24828())) this.lunge();
        return gap < 5.0 || above;
    }

    /** What the hotbar needs for this fight, brought there while nobody is close. */
    private void stock() {
        if (this.now % 5 != 0 || this.bagBusy() || this.busy() || this.eating || this.gap() < 6.0 && this.now - this.poppedAt < 100) return;
        if (WISE > 0) { // one for the air, one for the ground
            this.need(x -> mace(x) && (level(x, "density") > 0 || level(x, "wind_burst") > 0 && level(x, "breach") <= 0), false);
            this.need(x -> mace(x) && level(x, "breach") > 0, false);
        }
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
            if (GUARD > 0 && id(s).equals("shield")) continue;
            if (!mace(s) && !spear(s) && !wind(s) && !sword(s) && !apple(s) && !axe(s) && !pearl(s) && !totem(s)) to = i;
        }
        if (to >= 0) this.move(bag, to, false);
    }

    @Override
    String testState() {
        return String.format(Locale.ROOT, "swaps %d/%d raised %d hunts %d slips %d broken carts %d blocks %d launches %d lunges %d smashes %d long %d (best fall %.1f) stuns %d (%d) saves %d catches %d (%d) counters %d under %d dashes %d braces %d meals %d punish %d rounds %d breach hits %d missed %d", this.swaps, this.poleRounds, this.blocksDone, this.hunts, this.slips, this.cartsBroken, this.blocksDone, this.launches, this.lungeCount, this.smashes, this.longs, this.fallenBest, this.stuns, this.slams2, this.saves, this.catchCount, this.caught, this.counters, this.unders, this.dashes, this.braces, this.meals, this.punishes, this.rounds, this.breaches, this.missed);
    }
}
