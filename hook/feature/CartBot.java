package hook.feature;

import hook.module.setting.BooleanSetting;
import hook.module.setting.ChoiceSetting;
import hook.module.setting.NumberSetting;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_5134;
import net.minecraft.class_1701;
import net.minecraft.class_1713;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_3959;
import net.minecraft.class_2480;
import net.minecraft.class_2680;
import net.minecraft.class_238;
import net.minecraft.class_3965;
import net.minecraft.class_239;
import net.minecraft.class_243;

/**
 * Fights with TNT minecarts. Looks for the spot where a blast hurts the enemy much and us little, and gets it done with a
 * crossbow (rail, fire, cart, shot) or with a flame bow (shot first, rail and cart while the arrow flies).
 */
public final class CartBot extends FightBase {
    private final ChoiceSetting kit = new ChoiceSetting("Kit", "Automatic", List.of("Automatic", "Crossbow", "Bow"));
    private final BooleanSetting doubles = flag("Double Carts", true, "With the bow: two carts on one rail when the first one takes the totem");
    private final BooleanSetting melee = flag("Sword Hits", true, "Knocks people back with the sword who come too close, and carts them while they fly");
    private final BooleanSetting parry = flag("Break Their Carts", true, "Hits the other player's cart before it blows up");
    private final BooleanSetting webs = flag("Cobwebs", true, "Webs people at the right moment, then carts them or lands critical hits, and cuts itself free");
    private final BooleanSetting shots = flag("Bow Shots", true, "A single full shot when they eat, run or hang in a cobweb far away");
    private final BooleanSetting cover = flag("Use Cover", true, "Prefers spots where a block takes most of your own blast");
    private final BooleanSetting shulkers = flag("Restock From Shulkers", true, "Gets away, puts a shulker box down and fills up on carts, rails, arrows, apples and totems");
    private final NumberSetting safety = num("Safety", 0, 3, 1, 0.1, "How much your own damage counts. Higher = fewer risky carts");

    static double n(String name, double value) {
        return Double.parseDouble(System.getProperty("hook.cartbot." + name, String.valueOf(value)));
    }

    /** Steps aside to see a spot; clicks only what is in sight; what a bow cart really does. */
    private static final double FLYA = n("flya", 3), FLYB = n("flyb", 4), RAILFIRST = n("railfirst", 0), READY = n("ready", 1), CARTFIRST = n("cartfirst", 1), GUARD = n("guard", 1), EVEN = n("even", 5), SERVER = n("server", 0), FILL = n("fill", 1), FILLCOST = n("fillcost", 0.8), CHAIN = n("chain", 0), CHAINLIFE = n("chainlife", 8), CHAINFAR = n("chainfar", 9), PEEK = n("peek", 1), SIGHT = n("sight", 1), REAL = n("real", 1);
    private static final double KEEP = n("keep", 3.8), DEAR = n("dear", 0.9), DEARSHOT = n("dearshot", 1.15), PRESS = n("press", 12.0), SWAP = n("swap", 1), LEAST = n("least", 4.0), DRAW = n("draw", 5), FAST = n("fast", 2.3), NEARCOVER = n("nearcover", 3.0), FLICK = n("flick", 3.2), BAR = n("bar", 0), LEAD = n("lead", 6), SPREAD = n("spread", 1.0), AIR = n("air", 3), COVERED = n("covered", 0.6), PAUSE = n("pause", 60), REST = n("rest", 24), DUEL = n("duel", 3), WINDOW = n("window", 30), BLADE = n("blade", 60), MIX = n("mix", 1), CRIT = n("crit", 1), WEB = n("web", 1), SNIPE = n("snipe", 1), SAVE = n("save", 1), SETMIN = n("setmin", 200), PRESSPOP = n("presspop", 60), MELEE = n("melee", 1), XPLUS = n("xplus", 2.5), LOADFAR = n("loadfar", 0), SETLONG = n("setlong", 800), TWOX = n("twox", 1), KEEN = n("keen", 1.5), RESET = n("reset", 1), SETBACK = n("setback", 160), BOWS = n("bows", 1), SURE = n("sure", 1);

    int crits, trapped, sniped, cut, sets, stepped, duels, shelters, swaps, again, moved, carts, covered, blown, bows, doubled, parried, restocks, kits;

    public CartBot() {
        super("Cart Bot", "Fights with TNT minecarts, sword, cobwebs and bow, whatever fits the moment, and restocks itself", "crossbow");
        this.kit.setDescription("Automatic switches between crossbow, bow and cobwebs in the middle of the fight");
        this.topic("Fight", this.range, this.kit, this.doubles, this.melee, this.webs, this.shots, this.parry);
        this.topic("Staying Alive", this.totems, this.eatAt, this.cover, this.pearls, this.mend);
        this.topic("Supplies", this.shulkers);
        this.tuning("Fine Tuning", this.strafe, this.hand, this.safety);
        this.tuning("Targets", this.mobs, this.friends);
        this.settingsDone();
    }

    // ------------------------------------------------------------------ items

    static boolean cart(class_1799 s) {
        return s.method_31574(class_1802.field_8069);
    }

    static boolean xbow(class_1799 s) {
        return s.method_31574(class_1802.field_8399);
    }

    static boolean loaded(class_1799 s) {
        return xbow(s) && CartPlanner.loadedCrossbow(s);
    }

    static boolean bow(class_1799 s) {
        return s.method_31574(class_1802.field_8102) && level(s, "flame") > 0;
    }

    static boolean web(class_1799 s) {
        return s.method_31574(class_1802.field_8786);
    }

    static boolean flint(class_1799 s) {
        return s.method_31574(class_1802.field_8884);
    }

    static boolean rail(class_1799 s) {
        return CartPlanner.isRail(s);
    }

    static boolean arrow(class_1799 s) {
        return id(s).endsWith("arrow");
    }

    static boolean block(class_1799 s) {
        String n = id(s);
        return n.equals("cobblestone") || n.equals("end_stone") || n.equals("obsidian") || n.equals("dirt") || n.endsWith("_planks") || n.equals("stone") || n.equals("cobbled_deepslate");
    }

    /** A shulker box with carts in it. */
    private boolean supply(class_1799 s) {
        if (!id(s).endsWith("shulker_box")) return false;
        var c = s.method_58694(net.minecraft.class_9334.field_49622);
        if (c == null) return false;
        for (class_1799 i : c.method_59714()) if (cart(i)) return true;
        return false;
    }

    // ------------------------------------------------------------------ damage

    /** What a blast of this power leaves after armor and enchantments. */
    static double damage(class_1309 who, double far, double seen, double power) {
        double g = power * 2.0, d = far / g;
        if (d >= 1.0 || seen <= 0.0) return 0.0;
        double e = (1.0 - d) * seen, raw = (e * e + e) / 2.0 * 7.0 * g + 1.0;
        double armor = who.method_45325(class_5134.field_23724), hard = who.method_45325(class_5134.field_23725);
        double left = raw * (1.0 - clamp(armor - raw / (2.0 + hard / 4.0), armor * 0.2, 20.0) / 25.0);
        int points = 0;
        for (class_1304 s : new class_1304[]{class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166}) {
            class_1799 a = who.method_6118(s);
            points += level(a, "protection") > 0 && level(a, "blast_protection") == 0 ? level(a, "protection") : 0;
            points += level(a, "blast_protection") * 2;
        }
        return left * (1.0 - Math.min(20, points) / 25.0);
    }

    /** How much of that body the blast reaches, blocks in between take the rest. */
    private double seen(class_243 blast, class_238 b) {
        return this.seen(blast, b, null);
    }

    private double seen(class_243 blast, class_238 b, class_238 wall) {
        int hit = 0, all = 0;
        for (double x = 0.05; x < 1.0; x += 0.45) for (double y = 0.02; y < 1.0; y += 0.24) for (double z = 0.05; z < 1.0; z += 0.45) {
            all++;
            class_243 p = new class_243(b.field_1323 + (b.field_1320 - b.field_1323) * x, b.field_1322 + (b.field_1325 - b.field_1322) * y, b.field_1321 + (b.field_1324 - b.field_1321) * z);
            if ((wall == null || wall.method_992(p, blast).isEmpty()) && this.clip(p, blast).method_17783() == class_239.class_240.field_1333) hit++;
        }
        return (double) hit / all;
    }

    static double flatTo(class_243 blast, class_243 feet) {
        return blast.method_1022(feet);
    }

    // ------------------------------------------------------------------ the plan

    private CartPlanner.Plan plan;
    private double planGain, planCost, planWorth;
    private boolean planDouble;
    private String why = "";
    /** The block between the cart and us, with the fire on top of it; the shot goes over it out of a jump. */
    private class_2338 wall, planWall;
    /** No ground where the cart belongs: this face gets a block first, the rail comes on top of it. */
    private Step planBase;

    private class_243 blastOf(class_2338 r) {
        return new class_243(r.method_10263() + 0.5, r.method_10264() + 0.0625, r.method_10260() + 0.5);
    }

    private record Spot(class_2338 cell, double worth) {
    }

    private static final int LOWAT = (int) n("low", 8);

    /** Where the eyes will be when the clicks come: out of a jump they are lower by then. */
    private class_243 lowEye() {
        class_243 e = this.eye();
        if (LOWAT <= 0 || this.me.method_24828()) return e;
        double floor = -999.0, y = this.me.method_23318(), v = this.me.method_18798().field_1351, least = y;
        for (double x : new double[]{-0.29, 0.29}) for (double z : new double[]{-0.29, 0.29}) {
            class_243 from = new class_243(this.me.method_23317() + x, y + 0.01, this.me.method_23321() + z);
            class_3965 h = this.clip(from, new class_243(from.field_1352, from.field_1351 - 8.0, from.field_1350));
            if (h.method_17783() == class_239.class_240.field_1332) floor = Math.max(floor, h.method_17784().field_1351);
        }
        for (int i = 0; i < LOWAT; i++) {
            y = Math.max(floor, y + v);
            v = (v - 0.08) * 0.98;
            least = Math.min(least, y);
        }
        return new class_243(e.field_1352, e.field_1351 + least - this.me.method_23318(), e.field_1350);
    }

    /** The server has a running enemy so many ticks ahead of the picture. */
    private static final double FRONT = n("front", 0);
    private static final double BOWNEAR = n("bownear", 0), COVERFAR = n("coverfar", 99);

    private static final int STEPS = (int) n("steps", 1);

    /** The way there over the real ground: up a step, down a ledge, and no further than a wall. */
    private class_243 walks(class_243 to) {
        if (STEPS <= 0) return to;
        class_243 from = this.foe.method_73189(), last = from;
        double dx = to.field_1352 - from.field_1352, dz = to.field_1350 - from.field_1350, way = Math.sqrt(dx * dx + dz * dz), y = from.field_1351;
        boolean air = this.foeAir > 0;
        if (way < 0.05) return to;
        int n = (int) Math.ceil(way / 0.35);
        for (int i = 1; i <= n; i++) {
            double x = from.field_1352 + dx * i / n, z = from.field_1350 + dz * i / n;
            if (air) y = from.field_1351 + (to.field_1351 - from.field_1351) * i / n;
            class_2338 b = class_2338.method_49637(x + dx / way * 0.3, y + 0.1, z + dz / way * 0.3);
            if (!WalkPath.open(this.world, b)) { // a step: up on it, a wall: it ends here
                if (!WalkPath.open(this.world, b.method_10084()) || !WalkPath.open(this.world, b.method_10086(2))) return last;
                y = b.method_10264() + 1.0;
            } else if (!air) {
                class_2338 q = class_2338.method_49637(x, y + 0.1, z);
                int down = 0;
                while (down < 3 && WalkPath.open(this.world, q.method_10086(-1 - down))) down++;
                if (down > 0) y = q.method_10264() - down;
            }
            last = new class_243(x, y, z);
        }
        return last;
    }

    /** Nobody gets out of the way in the air: so many ticks longer than usual the cart may wait where they come down. 0 = off. */
    private static final double LANDS = n("lands", 8), LANDSEEN = n("landseen", 3), RETREAT = n("retreat", 4.0);
    private int foundLand, landAt = -1000, landings;
    private boolean lands;

    /** Ticks until somebody in the air is back on the ground, 0 = they are not in the air by then or it takes too long. */
    private int landing(int from, int most) {
        if (LANDS <= 0 || this.foeAir <= 0) return 0;
        class_243 last = this.later(from - 1);
        for (int k = from; k <= most; k++) {
            class_243 p = this.later(k);
            if (p.field_1351 == last.field_1351) return k == from ? 0 : k;
            last = p;
        }
        return 0;
    }

    /** Down to the ground right below. */
    private class_243 onto(class_243 p) {
        class_2338 q = class_2338.method_49637(p.field_1352, p.field_1351 + 0.01, p.field_1350);
        for (int i = 0; i < 3 && WalkPath.open(this.world, q.method_10074()); i++) q = q.method_10074();
        return new class_243(p.field_1352, q.method_10264(), p.field_1350);
    }

    /** How much of a cart's worth hangs on the enemy doing something else: stopping halfway or running on. */
    private static final double DOUBT = n("doubt", 0.5);

    /** What the cart does on average when they slow down or run on instead of standing where we expect them. */
    private double doubted(double gain, class_243 c, class_243 foe, class_243 far, class_238 wall, double power) {
        if (DOUBT <= 0) return gain;
        class_243 half = this.walks(foe.method_1019(this.foe.method_73189()).method_1021(0.5));
        if (foe.method_1022(this.foe.method_73189()) < 0.4) return gain;
        double a = damage(this.foe, flatTo(c, half), this.seen(c, this.boxAt(half), wall), power), b = damage(this.foe, flatTo(c, far), this.seen(c, this.boxAt(far), wall), power);
        return (1.0 - DOUBT) * gain + DOUBT * 0.5 * (a + b);
    }

    /** Looks for the best rail. Null = nothing good here now. */
    private CartPlanner.Plan search(boolean bow, int ticks) {
        // 620 bow carts counted: close to a moving enemy only every third one hits, and the sword does more in that time
        if (bow && this.gap() < BOWNEAR && Math.hypot(this.foeMove.field_1352, this.foeMove.field_1350) > 0.06) {
            this.why = "too close for the bow";
            return null;
        }
        int land = this.landing(ticks, ticks + (bow ? 2 : (int) LANDS));
        this.foundLand = land;
        class_243 foe = land > 0 ? this.onto(this.later(land)) : this.walks(this.later(ticks + (int) FRONT)), far = land > 0 ? foe : this.walks(this.later(ticks + (int) FRONT + 5)), eye = this.eye(), low = this.lowEye();
        class_238 them = this.boxAt(foe), mine = this.me.method_5829();
        double foeLife = this.foe.method_6032() + this.foe.method_6067(), power = bow ? REAL > 0 ? 4.0 + 0.75 * this.pull((int) DRAW) : 5.2 : 6.0;
        List<Spot> spots = new ArrayList<>();
        class_2338 at = class_2338.method_49637(foe.field_1352, foe.field_1351 + 0.1, foe.field_1350);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = -2; y <= 3; y++) {
            class_2338 r = at.method_10069(x, y, z);
            class_243 c = this.blastOf(r);
            double d = flatTo(c, foe), own = flatTo(c, this.me.method_73189());
            if (d > 3.6 || own < 1.2 || eye.method_1022(CartPlanner.nearTop(r, r.method_10264() + 0.0625, eye, 0.2)) > 4.45) continue;
            double w = damage(this.foe, d, 1.0, power) - 0.5 * damage(this.me, own, 1.0, power);
            spots.add(new Spot(r, w));
        }
        spots.sort((a, b) -> Double.compare(b.worth, a.worth));
        java.util.Map<String, Integer> why = new java.util.TreeMap<>();
        this.why = spots.isEmpty() ? "no spot" : "no gain";
        CartPlanner.Plan best = null;
        double most = -99.0;
        int looked = 0;
        boolean blocks = FILL > 0 && this.count(CartBot::block, 9) > 0;
        for (Spot s : spots) {
            if (looked >= 14) break;
            class_2338 r = s.cell;
            boolean old = CartPlanner.isRailBlock(r);
            Step base = null;
            if (!old && CartPlanner.free(r) && !CartPlanner.sturdyTop(r.method_10074()) && blocks && !mine.method_994(new class_238(r))) base = this.baseFor(r.method_10074(), them, mine, eye);
            if (!old && base == null && (!CartPlanner.free(r) || !CartPlanner.sturdyTop(r.method_10074())) || mine.method_994(new class_238(r))) {
                why.merge(!old && !CartPlanner.free(r) ? "taken" : !old && !CartPlanner.sturdyTop(r.method_10074()) ? "no ground" : "our feet", 1, Integer::sum);
                continue;
            }
            looked++;
            class_243 c = this.blastOf(r);
            double gain = damage(this.foe, flatTo(c, foe), this.seen(c, them, base == null ? null : new class_238(r.method_10074())), power), cost = damage(this.me, flatTo(c, this.me.method_73189()), this.cover.getValue() ? this.seen(c, mine, base == null ? null : new class_238(r.method_10074())) : 1.0, power + 1.2);
            if (gain < LEAST) {
                why.merge("small " + Math.round(gain), 1, Integer::sum);
                continue;
            }
            if (land <= 0) gain = this.doubted(gain, c, foe, far, base == null ? null : new class_238(r.method_10074()), power);
            if (gain < LEAST - 1.0) {
                why.merge("doubt", 1, Integer::sum);
                continue;
            }
            if (!this.cover.getValue() && cost > this.life() - 1.5 && (!totem(this.me.method_6079()) || gain < foeLife)) continue;
            class_2338 side = null;
            if (!bow && base == null && this.cover.getValue() && cost > 1.5 && (SURE <= 0 || this.now - this.noWalls > 160) && this.gap() < COVERFAR && (this.gap() > NEARCOVER || this.now - this.hitAt < 8)) {
                side = this.wallFor(r, c, them, mine);
                if (side != null) {
                    class_238 b = new class_238(side);
                    double g2 = damage(this.foe, flatTo(c, foe), this.seen(c, them, b), power), c2 = damage(this.me, flatTo(c, this.me.method_73189()), this.seen(c, mine.method_989(0.0, 0.8, 0.0), b), power + 1.2);
                    if (g2 < LEAST || c2 > cost - 1.5) side = null;
                    else if (OPEN > 0 && OPEN * this.trade(g2, c2, foeLife) < this.trade(gain, cost, foeLife)) side = null; // behind a block only one in five hits, in the open three in five
                    else {
                        gain = g2;
                        cost = c2;
                    }
                }
            }
            double w = Math.min(gain, foeLife + 3.0) * (gain >= foeLife ? 1.4 : 1.0) - cost * (bow && SURE > 0 ? this.bold(cost) ? 1.15 : BACK : 1.0) * this.safety.getValue() * (this.life() < 10.0 ? 1.3 : this.life() < 15.0 ? 0.8 : 0.55);
            if (DEAR > 0 && gain < foeLife && cost > (this.bold(cost) ? Math.max(DEAR, 1.1) : DEAR) * gain + Math.max(0.0, this.life() - foeLife) * 0.15) { // hurts us more than them
                why.merge("too dear", 1, Integer::sum);
                continue;
            }
            if (side != null) w *= (this.closing() || this.now - this.hurtAt < 25) && this.gap() < 3.6 ? 0.4 : COVERED;
            if (base != null) w -= FILLCOST;
            this.why = w <= 0.5 ? "bad trade" : this.why;
            if (w <= Math.max(0.5, most) || cost > this.life() - 1.5 && (!totem(this.me.method_6079()) || gain < foeLife)) continue;
            CartPlanner.Plan p = new CartPlanner.Plan();
            if (base == null) {
                if (!CartPlanner.prepareRail(p, r, null)) continue;
            } else {
                p.rail = r;
                p.railClick = new class_3965(CartPlanner.nearTop(r, r.method_10264(), eye, 0.2), class_2350.field_11036, r.method_10074(), false);
            }
            // the point that will be clicked has to be in sight
            class_243 click = CartPlanner.nearTop(r, r.method_10264() + 0.01, eye, 0.2);
            if (old) {
                class_3965 h = this.clip(eye, click);
                if (h.method_17783() == class_239.class_240.field_1332 && h.method_17784().method_1022(click) > 0.1) continue;
            } else if (base != null) {
                if (eye.field_1351 < r.method_10264() + 0.25) {
                    this.why = "not in sight";
                    continue;
                }
            } else if (this.visible(r.method_10074(), r.method_10264(), eye) == null) {
                this.why = "not in sight";
                continue;
            }
            if (LOWAT > 0 && (low.field_1351 < r.method_10264() + (base != null ? 0.45 : 0.3) || low.field_1351 < eye.field_1351 - 0.2 && (low.method_1022(click) > 4.45 || !old && base == null && this.visible(r.method_10074(), r.method_10264(), low) == null || base != null && this.onFace(base.cell, base.face, low) == null))) {
                this.why = "too low by then";
                continue;
            }
            if (old && this.between(them, eye, click)) {
                this.why = "body in the way";
                continue;
            }
            if (bow) {
                if (this.bowAim(r, this.flight(Math.max((int) DRAW, this.me.method_6048())), 2) == null) {
                    this.why = "no arrow way";
                    continue;
                }
            } else if (side != null) {
                p.fire = null;
            } else {
                class_243 start = new class_243(this.me.method_23317(), this.me.method_23320() - 0.1, this.me.method_23321());
                p.aim = CartPlanner.searchAim(start, CartPlanner.cartBox(r), t -> this.clear(t, them) && CartPlanner.chooseFire(p, t, false) && this.clicks(p, eye));
                if (p.aim == null) {
                    this.why = "no shot";
                    continue;
                }
            }
            most = w;
            best = p;
            this.planWall = side;
            this.planBase = base;
            this.planGain = gain;
            this.planWorth = w;
            this.planCost = cost;
            this.planDouble = gain >= foeLife - 1.0;
        }
        if (best == null && !why.isEmpty()) this.why += " " + why;
        return best;
    }

    private int sameKind, bases;

    /** The two weapons take turns, not strictly: after a bow cart mostly a crossbow one, and the other way round. */
    private static final double TURNS = n("turns", 1), BOLDLY = n("boldly", 1);
    private boolean turnX;
    private int turnSince = -1000;

    /** Health and a totem to spare: a cart nearly at his own feet is fine as long as it hurts them clearly and does not cost him the totem. */
    private boolean bold(double cost) {
        return BOLDLY > 0 && cost < this.life() - 5.0 && this.life() >= 12.0 && totem(this.me.method_6079()) && this.now - this.poppedAt > 60;
    }

    /** The face of a neighbour block, in sight and in reach, against which a block fills this cell. */
    private Step baseFor(class_2338 cell, class_238 them, class_238 mine, class_243 eye) {
        class_238 box = new class_238(cell);
        if (!CartPlanner.free(cell) || CartPlanner.isRailBlock(cell) || them.method_994(box) || mine.method_994(box)) return null;
        Step best = null;
        double least = 1.0e9;
        for (class_2350 f : class_2350.values()) {
            if (f == class_2350.field_11033) continue;
            class_2338 n = cell.method_10093(f.method_10153());
            if (CartPlanner.free(n) || CartPlanner.isRailBlock(n) || !this.world.method_8320(n).method_26234(this.world, n)) continue;
            class_243 at = this.onFace(n, f, eye);
            if (at == null) continue;
            double d = this.off(this.yawTo(at), this.pitchTo(at));
            if (d >= least) continue;
            least = d;
            best = new Step(CLICK, CartBot::block, n, f, 0.0);
        }
        return best;
    }

    /** A point on that side of the block the eyes really see. */
    private class_243 onFace(class_2338 n, class_2350 f, class_243 eye) {
        class_238 them = this.foe.method_5829();
        class_243 best = null;
        double least = 1.0e9;
        for (double a : new double[]{0.5, 0.25, 0.75}) for (double b : new double[]{0.5, 0.25, 0.75}) {
            double x = f.method_10148() != 0 ? 0.5 + 0.5 * f.method_10148() : a, y = f.method_10164() != 0 ? 0.5 + 0.5 * f.method_10164() : b, z = f.method_10165() != 0 ? 0.5 + 0.5 * f.method_10165() : f.method_10148() != 0 ? a : b;
            class_243 p = new class_243(n.method_10263() + x, n.method_10264() + y, n.method_10260() + z);
            if (eye.method_1022(p) > 4.4 || this.between(them, eye, p)) continue;
            double d = this.off(this.yawTo(p), this.pitchTo(p));
            if (d >= least) continue;
            class_3965 h = this.world.method_17742(new class_3959(eye, p.method_1019(p.method_1020(eye).method_1029().method_1021(0.06)), class_3959.class_3960.field_17559, class_3959.class_242.field_1348, this.me));
            if (h.method_17783() != class_239.class_240.field_1332 || !h.method_17777().equals(n) || h.method_17780() != f) continue;
            least = d;
            best = p;
        }
        return best;
    }

    private static final double OPEN = n("open", 0.4);

    /** What a crossbow cart is worth: their loss against ours. */
    private double trade(double gain, double cost, double foeLife) {
        return Math.min(gain, foeLife + 3.0) * (gain >= foeLife ? 1.4 : 1.0) - cost * this.safety.getValue() * (this.life() < 10.0 ? 1.3 : this.life() < 15.0 ? 0.8 : 0.55);
    }

    /** With both weapons at hand: which cart fits this moment? A crossbow cart hits hardest but needs time, a bow cart is there at once. */
    private CartPlanner.Plan pick(double gap) {
        if (!this.mixed) return this.search(this.bowKit, this.bowKit ? BOWLEAD : (int) LEAD);
        boolean wet = this.world.method_8520(this.me.method_24515().method_10086(2)) || this.world.method_8520(this.foe.method_24515().method_10086(2)), snare = this.webOn(this.foe) != null, air = !this.me.method_24828() && this.now - this.hurtAt < 9;
        CartPlanner.Plan x = !wet && this.xReady() && !air ? this.search(false, (int) LEAD) : null;
        double xw = this.planWorth, xg = this.planGain, xc = this.planCost;
        boolean xd = this.planDouble;
        int xl = this.foundLand;
        class_2338 wallX = this.planWall;
        Step baseX = this.planBase;
        CartPlanner.Plan b = this.bowReady() ? this.search(true, BOWLEAD) : null;
        if (x == null && b == null) return null;
        boolean turn = TURNS > 0 && this.xset && !wet;
        // it is the crossbow's turn and there is a moment to load it: the bow waits for a second
        if (turn && this.turnX && x == null && this.bar(CartBot::loaded) < 0 && this.bar(CartBot::xbow) >= 0 && !this.quick() && this.now - this.turnSince < 45 && this.loadsNow(gap) && this.planGain < this.foe.method_6032() + this.foe.method_6067()) return null;
        if (BOWS <= 0 && x == null && this.xset && !this.quick() && this.planGain < this.foe.method_6032() + this.foe.method_6067()) return null; // rather loads the crossbow
        double bw = this.planWorth;
        if (x != null && b != null && this.chained() && xg > 5.0) b = null;
        if (x != null && b != null) {
            xw += XPLUS + (this.closing() && gap > 3.4 ? 2.0 : 0.0) + (snare ? 2.0 : 0.0) - (this.now - this.hurtAt < 12 ? 3.0 : 0.0) - (this.bowKit ? 0.0 : 1.2 * Math.min(3, this.sameKind)) + this.dice.nextGaussian();
            if (BOWS > 0) xw -= (BOWS > 1 ? 2.0 : 0.3) * XPLUS - (this.bowKit ? 1.5 * Math.min(3, this.sameKind) : 0.0);
            bw += (gap < 3.2 ? 1.5 : 0.0) + (this.planDouble && this.doubles.getValue() && this.count(CartBot::cart, 9) > 1 ? 3.0 : 0.0) - (this.bowKit ? 1.2 * Math.min(3, this.sameKind) : 0.0) + this.dice.nextGaussian();
        }
        if (turn && x != null && b != null) {
            if (this.turnX) xw += 5.0;
            else bw += 2.0;
        }
        this.planBow = x == null || b != null && bw > xw;
        if (!this.planBow) {
            this.planWorth = xw;
            this.planGain = xg;
            this.planCost = xc;
            this.planDouble = xd;
            this.foundLand = xl;
            this.planWall = wallX;
            this.planBase = baseX;
            return x;
        }
        return b;
    }

    private boolean planBow;

    /** Room and time for the crossbow: they stand off a little, or fly back from the hit or the blast. */
    private boolean loadsNow(double gap) {
        return this.now - this.hurtAt > 6 && this.webOn(this.foe) == null && (gap > 4.2 || this.me.method_6115() && gap > 2.6 || TURNS > 0 && this.turnX && gap > 2.7 && (this.now - this.hitAt < 7 || this.now - this.boomAt < 16));
    }

    /** Loading a crossbow looks the same from afar, so look at what is in the hand. */
    private boolean eats() {
        class_1799 s = this.foe.method_6115() ? this.foe.method_6030() : null;
        return s != null && !s.method_7960() && !s.method_31574(class_1802.field_8399) && !s.method_31574(class_1802.field_8102) && !s.method_31574(class_1802.field_8255);
    }

    /** No time to load a crossbow: they hang in a web, eat, or have just thrown us into the air. */
    private boolean quick() {
        return this.webOn(this.foe) != null || this.eats() || !this.me.method_24828() && this.now - this.hurtAt < 9;
    }

    private boolean bowReady() {
        return this.bar(CartBot::bow) >= 0 && this.has(CartBot::arrow);
    }

    private boolean xReady() {
        return this.bar(CartBot::loaded) >= 0 && this.bar(CartBot::flint) >= 0;
    }

    private static final int BOWLEAD = (int) n("bowlead", 11);

    /** Fire and support block of this plan: is the face we have to click in sight? */
    private boolean clicks(CartPlanner.Plan p, class_243 eye) {
        if (SIGHT <= 0) return true;
        if (p.fire != null && p.supportClick == null && this.visible(p.fire.method_10074(), p.fire.method_10264(), eye) == null) return false;
        if (p.supportClick == null) return true;
        class_3965 h = this.clip(eye, p.supportClick.method_17784());
        return h.method_17783() != class_239.class_240.field_1332 || h.method_17777().equals(p.supportClick.method_17777()) || h.method_17784().method_1022(p.supportClick.method_17784()) < 0.12;
    }

    /** The cell next to the rail on our side, when a block there still lets an arrow over it out of a jump. */
    private class_2338 wallFor(class_2338 r, class_243 blast, class_238 them, class_238 mine) {
        class_243 eye = this.eye();
        double dx = this.me.method_23317() - blast.field_1352, dz = this.me.method_23321() - blast.field_1350;
        class_2350 a = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? class_2350.field_11034 : class_2350.field_11039) : (dz > 0 ? class_2350.field_11035 : class_2350.field_11043);
        class_2338 q = r.method_10093(a);
        boolean stands = CartPlanner.sturdyTop(q);
        if (!stands && (this.count(CartBot::block, 9) == 0 || !CartPlanner.free(q) || !CartPlanner.sturdyTop(q.method_10074()) || them.method_994(new class_238(q)))) return null;
        if (mine.method_994(new class_238(q).method_1014(0.1)) || !this.world.method_8320(q.method_10084()).method_26215() || eye.field_1351 < q.method_10264() + 1.15) return null;
        if (eye.method_1022(CartPlanner.nearTop(q, q.method_10264() + 1.0, eye, 0.2)) > 4.4 || !WalkPath.open(this.world, this.me.method_24515().method_10086(2))) return null;
        return this.over(r, q, 0.75) != null ? q : null;
    }

    /** The view that shoots over the block through the fire into the cart, from this much higher than now. */
    private double[] over(class_2338 r, class_2338 q, double higher) {
        class_243 start = new class_243(this.me.method_23317(), this.me.method_23320() - 0.1 + higher, this.me.method_23321());
        class_238 box = CartPlanner.cartBox(r), them = this.foe.method_5829();
        for (double y : new double[]{0.75, 0.55, 0.9, 0.35}) for (double x : new double[]{0.5, 0.3, 0.7}) for (double z : new double[]{0.5, 0.3, 0.7}) {
            float[] a = CartPlanner.aimAt(start, new class_243(box.field_1323 + (box.field_1320 - box.field_1323) * x, box.field_1322 + (box.field_1325 - box.field_1322) * y, box.field_1321 + (box.field_1324 - box.field_1321) * z));
            CartPlanner.Trace t = CartPlanner.trace(start, CartPlanner.dir(a[0], a[1]).method_1021(3.15), box);
            if (t.hitsCart && !CartPlanner.pathEnters(t, q) && t.depth.getOrDefault(q.method_10084(), 0.0) >= 0.1 && this.clear(t, them)) return new double[]{a[0], a[1]};
        }
        return null;
    }

    private boolean between(class_238 b, class_243 from, class_243 to) {
        return b.method_1006(from) || b.method_992(from, to).isPresent();
    }

    /** The arrow must not end in the enemy. */
    private boolean clear(CartPlanner.Trace t, class_238 them) {
        class_238 b = them.method_1014(0.3);
        for (class_243[] s : t.segs) if (this.between(b, s[0], s[1])) return false;
        if (this.now - this.webAt < 400) for (class_243[] s : t.segs) if (this.world.method_8320(class_2338.method_49637(s[1].field_1352, s[1].field_1351, s[1].field_1350)).method_27852(net.minecraft.class_2246.field_10343)) return false;
        return true;
    }

    // ------------------------------------------------------------------ doing it, one click after the other

    private static final int CLICK = 0, SHOOT = 1, LOOSE = 2;

    private record Step(int kind, Predicate<class_1799> item, class_2338 cell, class_2350 face, double top) {
    }

    private final List<Step> steps = new ArrayList<>();
    private int stepAt, stepSince, seqSince, backedAt = -1, cartSince, clickedCarts, lastShot = -100;
    private class_2338 rail;
    private final java.util.List<class_243> mine = new ArrayList<>();

    /** Measured in the test fight of a very good cart player: between two actions the crosshair is about nine degrees below the enemy, hardly ever on them. */
    private static final double BELOW = Double.parseDouble(System.getProperty("hook.cartbot.below", "9"));

    @Override
    double eyesBelow() {
        return BELOW;
    }

    @Override
    boolean busy() {
        return !this.steps.isEmpty() || this.stock > 0;
    }

    private void start(CartPlanner.Plan p, boolean bow) {
        if (this.mixed) {
            this.sameKind = bow == this.bowKit ? this.sameKind + 1 : 0;
            this.bowKit = bow;
            this.usedCarts++;
            this.turnX = bow ? this.dice.nextDouble() < 0.75 : this.dice.nextDouble() < 0.25;
            this.turnSince = this.now;
        }
        this.instead = false;
        this.lands = this.foundLand > 0;
        this.landAt = this.lands ? this.now + this.foundLand : -1000;
        if (this.lands) {
            this.landings++;
            this.log("they come down there in " + this.foundLand);
        }
        this.plan = p;
        this.rail = p.rail;
        this.wall = bow ? null : this.planWall;
        this.steps.clear();
        this.times = "";
        this.stepAt = 0;
        this.clickedCarts = 0;
        this.stepSince = this.seqSince = this.now;
        Step rail = new Step(CLICK, CartBot::rail, p.rail.method_10074(), class_2350.field_11036, 0.0), cart = new Step(CLICK, CartBot::cart, p.rail, null, 0.125);
        if (this.planBase != null && p.rail.method_10074().equals(this.planBase.cell.method_10093(this.planBase.face)) && !CartPlanner.sturdyTop(p.rail.method_10074())) {
            this.steps.add(this.planBase);
            this.bases++;
        }
        boolean two = bow && this.doubles.getValue() && this.planDouble && this.count(CartBot::cart, 9) >= 2;
        if (bow) {
            boolean slow = RAILFIRST > 0 || SURE > 1 || Math.hypot(this.foeMove.field_1352, this.foeMove.field_1350) < 0.13;
            if (slow && p.railClick != null) this.steps.add(rail); // time enough to lay the rail before drawing
            this.steps.add(new Step(LOOSE, CartBot::bow, null, null, 0.0));
            if (!slow && p.railClick != null) this.steps.add(rail);
            this.steps.add(cart);
            two &= slow || p.railClick == null; // the rail has to lie there before the arrow flies
            if (two) this.steps.add(cart);
        } else {
            if (p.railClick != null) this.steps.add(rail);
            if (this.wall != null) { // the block hides the rail, so the carts come first
                this.steps.add(cart);
                if (!CartPlanner.sturdyTop(this.wall)) this.steps.add(new Step(CLICK, CartBot::block, this.wall.method_10074(), class_2350.field_11036, 0.0));
                if (!CartPlanner.isFire(this.wall.method_10084())) this.steps.add(new Step(CLICK, CartBot::flint, this.wall, class_2350.field_11036, 0.0));
            } else if (p.supportClick != null) this.steps.add(new Step(CLICK, CartBot::block, p.supportClick.method_17777(), p.supportClick.method_17780(), 0.0));
            Step fire = p.fire == null ? null : new Step(CLICK, CartBot::flint, p.fire.method_10074(), class_2350.field_11036, 0.0);
            if (this.wall == null && fire != null && CARTFIRST <= 0) this.steps.add(fire);
            if (this.wall == null) this.steps.add(cart);
            if (this.wall == null && fire != null && CARTFIRST > 0) this.steps.add(fire); // rail and cart without moving the crosshair, then the fire in front of it
            this.steps.add(new Step(SHOOT, CartBot::loaded, null, null, 0.0));
        }
        if (two) this.doubled++;
        if (this.wall != null) this.covered++;
        this.log(String.format(Locale.ROOT, "%s gain %.1f cost %.1f gap %.1f%s%s", bow ? "bow cart" : this.wall != null ? "covered cart" : "xbow cart", this.planGain, this.planCost, this.gap(), two ? " double" : "", this.steps.get(0) == this.planBase ? " on a new block" : ""));
    }

    private int count(Predicate<class_1799> want, int slots) {
        int n = 0;
        for (int i = 0; i < slots; i++) if (want.test(this.item(i))) n += this.item(i).method_7947();
        return n;
    }

    private int failAt = -1000, fails, noWalls = -1000;

    private void drop(String why) {
        this.fails = this.now - this.failAt < 60 ? this.fails + 1 : 1;
        this.failAt = this.now;
        if (this.wall != null) this.noWalls = this.now;
        this.log("stops: " + why + " at step " + this.stepAt);
        this.steps.clear();
    }

    private class_1701 cartOn(class_2338 r) {
        for (class_1297 e : this.world.method_18112()) if (e instanceof class_1701 t && !t.method_31481() && t.method_73189().method_1022(this.blastOf(r)) < 1.2) return t;
        return null;
    }

    private String times = "";

    private void next() {
        this.times += " " + (this.now - this.stepSince);
        this.stepAt++;
        this.stepSince = this.now;
        if (this.stepAt >= this.steps.size()) this.steps.clear();
        else if (READY > 0) this.ready(this.steps.get(this.stepAt));
    }

    /** The next item is in the hand and the eyes are on their way while this click still lands. */
    private void ready(Step s) {
        if (s.kind == LOOSE) return;
        int slot = this.bar(s.kind == SHOOT ? CartBot::loaded : s.item);
        if (slot < 0) return;
        this.slot(slot);
        if (s.kind == SHOOT) {
            class_1701 c = this.cartOn(this.rail);
            double[] a = this.shotAim(c != null ? c.method_5829() : CartPlanner.cartBox(this.rail));
            if (a != null) this.look(a[0], a[1], FAST);
            return;
        }
        double y = s.face == null ? s.cell.method_10264() + s.top : s.cell.method_10264() + 1.0;
        class_243 at = s.face != null && s.face != class_2350.field_11036 ? this.onFace(s.cell, s.face, this.eye()) : this.visible(s.cell, y, this.eye(), class_3959.class_3960.field_17559);
        if (at != null) this.look(this.yawTo(at), this.pitchTo(at), this.bowKit ? FLICK : FAST);
    }

    private void perform() {
        Step s = this.steps.get(this.stepAt);
        int waited = this.now - this.stepSince;
        if (this.now - this.seqSince > 45) {
            this.drop("too slow");
            return;
        }
        // they have run past him and the rail is behind his back now: he turns to them, not to it
        if (this.clickedCarts == 0 && this.lastShot < this.seqSince && this.rail != null && !this.inView(this.blastOf(this.rail), 100.0)) {
            this.use = false;
            this.drop("behind him");
            this.watch(0.3, 0.9, 99);
            return;
        }
        // somebody broke the cart: no reason to go on
        if (this.clickedCarts > 0 && this.now - this.cartSince > 8 && this.cartOn(this.rail) == null) {
            this.drop("cart is gone");
            return;
        }
        // stays where the plan was made, a little sideways is fine
        double gap = this.flat();
        if (gap < 2.4) {
            double way = this.away();
            if (this.safe(way, 1.5, 2)) this.go(way, false);
        } else if (RETREAT > 0 && !this.bowKit && this.wall == null && this.planCost > 2.5 && this.rail != null) { // walks backwards out of the own blast while the hands work, as far as they still reach
            class_243 blast = this.blastOf(this.rail);
            double way = this.yawTo(blast) + 180.0;
            if ((s.kind == SHOOT || this.eye().method_1022(blast) < RETREAT) && this.safe(way, 1.2, 1)) this.go(way, false);
        }
        if (s.kind == CLICK) {
            this.place(s, waited);
            return;
        }
        if (s.kind == SHOOT) {
            this.shoot(waited);
            return;
        }
        // the bow: looks at the spot while it is drawn, and lets go when the arrow is just slow enough
        int drawn = this.me.method_6115() && bow(this.me.method_6030()) ? this.me.method_6048() : 0, clicks = this.steps.size() - 1 - this.stepAt;
        double more = FITS > 0 && !this.instead && drawn > DRAW && this.bowOff < 10.0 ? 3.0 : 0.0; // nearly there
        if (this.instead || drawn > DRAW + HOLDON + more || waited > 14 + Math.max(0.0, HOLDON - 3.0) + more) {
            if (!this.instead) this.log(String.format(Locale.ROOT, "no angle after %d, gap %.1f, %s, my ground %s", drawn, this.gap(), this.noAngle, this.me.method_24828()));
            // no way to the rail: the arrow is drawn, so it goes into them instead of back into the quiver
            double[] body = SURE > 0 && drawn >= 4 && drawn < 22 && this.sees() && !this.blocks() && this.now - this.seqSince < 40 ? this.arrowAim(this.pull(Math.max(drawn + 1, 6))) : null;
            if (body != null) {
                this.instead = this.use = true;
                this.doing = "Aiming the bow at " + this.name();
                this.look(body[0], body[1], FAST);
                if (this.off(body[0], body[1]) < 2.0) {
                    this.mc.field_1761.method_2897(this.me);
                    this.use = this.instead = false;
                    this.sniped++;
                    this.log("arrow into them, drawn " + drawn);
                    this.steps.clear();
                }
                return;
            }
            this.instead = false;
            this.cancel();
            this.drop("no bow angle");
            return;
        }
        if (drawn == 0) {
            this.bowOff = 99.0;
            if (this.take(CartBot::bow) && this.now != this.switchedAt) this.mc.field_1761.method_2919(this.me, class_1268.field_5808);
            this.use = true;
            return;
        }
        this.use = true;
        class_243 spot = this.blastOf(this.rail);
        // keeps the spot while it is good: eyes that jump between two spots never shoot
        boolean good = this.lands && this.foeAir > 0 && this.landing(1, 14) > 0 && this.bowAim(this.rail, this.flight(Math.max(drawn, (int) DRAW)), clicks) != null || this.bowAim(this.rail, this.flight(Math.max(drawn, (int) DRAW)), clicks) != null && damage(this.foe, flatTo(spot, this.later(6)), 1.0, 5.2) > LEAST + 1.0;
        if (clicks > 0 && !good) {
            CartPlanner.Plan p = this.search(true, Math.max(4, (int) DRAW - drawn + 5));
            if (p != null) {
                this.rail = p.rail;
                this.steps.clear();
                this.stepAt = 0;
                this.steps.add(s);
                if (p.railClick != null) this.steps.add(new Step(CLICK, CartBot::rail, p.rail.method_10074(), class_2350.field_11036, 0.0));
                this.steps.add(new Step(CLICK, CartBot::cart, p.rail, null, 0.125));
                clicks = this.steps.size() - 1;
            } else if (drawn > DRAW) {
                this.noAngle = "no plan: " + this.why.replaceAll("\\{.*", "");
                return;
            }
        }
        double[] a = this.bowAim(this.rail, this.flight(Math.max(drawn, (int) DRAW)), clicks);
        if (a == null) {
            this.noAngle = "no way to the rail";
            return;
        }
        this.bowOff = this.off(a[0], a[1]);
        this.noAngle = String.format(Locale.ROOT, "eyes %.0f off", this.bowOff);
        // not the perfect angle but a hit: that is what counts. The server still has the view of the tick before, so both have to do
        double yawNow = this.me.method_36454(), pitchNow = this.me.method_36455();
        int fits = FITS > 0 && drawn >= DRAW && this.bowOff >= 1.8 && this.bowOff < 14.0 ? Math.min(this.wouldHit(this.flight(drawn), clicks, yawNow, pitchNow), this.wouldHit(this.flight(drawn), clicks, this.yawBefore, this.pitchBefore)) : -1;
        this.yawBefore = yawNow;
        this.pitchBefore = pitchNow;
        this.look(a[0], a[1], FAST);
        // a shot in the middle of a jump goes wide: a moment later the feet are down
        if (LANDED > 0 && !this.me.method_24828() && drawn < DRAW + 3 && this.me.method_18798().field_1351 < 0.1 && this.clear(1.2)) return;
        if (this.lands && this.foeAir > 0 && drawn < DRAW + HOLDON) { // the arrow gets there when they do
            int left = this.landing(1, 14);
            if (left > LANDSEEN + (fits > 0 ? fits : a[2])) return;
        }
        if (drawn >= DRAW && (this.off(a[0], a[1]) < 1.8 || fits > 0)) {
            this.mc.field_1761.method_2897(this.me);
            this.use = false;
            this.bows++;
            this.sentSpeed = this.flight(drawn);
            this.lastShot = this.now;
            this.arrowAt = this.now + (fits > 0 ? fits : (int) a[2]);
            this.log(String.format(Locale.ROOT, "looses%s drawn %d arrow %d ticks, pitch %.0f, %d clicks%s", this.times, drawn, fits > 0 ? fits : (int) a[2], a[1], clicks, fits > 0 ? String.format(Locale.ROOT, " fits, %.1f off", this.bowOff) : ""));
            this.next();
            // the eyes go on to the rail at once
            if (!this.steps.isEmpty()) this.look(CartPlanner.nearTop(this.rail, this.rail.method_10264() + 0.01, this.eye(), 0.3));
        }
    }

    /** A point on top of that block the eyes really see, the one the crosshair is closest to. */
    private class_243 visible(class_2338 below, double y, class_243 eye) {
        return this.visible(below, y, eye, class_3959.class_3960.field_17558);
    }

    private class_243 visible(class_2338 below, double y, class_243 eye, class_3959.class_3960 kind) {
        class_238 them = this.foe.method_5829();
        class_243 best = null;
        double least = 1.0e9;
        for (double x = 0.18; x < 0.9; x += 0.16) for (double z = 0.18; z < 0.9; z += 0.16) {
            class_243 p = new class_243(below.method_10263() + x, y, below.method_10260() + z);
            if (eye.method_1022(p) > 4.45 || this.between(them, eye, p)) continue;
            double edge = Math.min(Math.min(x, 1.0 - x), Math.min(z, 1.0 - z)), d = this.off(this.yawTo(p), this.pitchTo(p)) + (edge < 0.3 ? 4.0 : 0.0);
            if (d >= least) continue;
            class_243 past = p.method_1019(p.method_1020(eye).method_1029().method_1021(0.06));
            class_3965 h = this.world.method_17742(new class_3959(eye, past, kind, class_3959.class_242.field_1348, this.me));
            if (h.method_17783() != class_239.class_240.field_1332 || !h.method_17777().equals(below) || h.method_17780() != class_2350.field_11036) continue;
            least = d;
            best = p;
        }
        return best;
    }

    /** Puts the bow down without a shot. */
    private void cancel() {
        this.use = false;
        int other = this.bar(CartBot::rail);
        if (other >= 0) this.slot(other);
    }

    private static final double BACK = n("back", 1.7), TWICE = n("twice", 8);
    private String waits = "";
    private int arrowAt = -100, replans, redraws;
    private boolean instead;
    private String noAngle = "";
    /** Ticks a drawn bow waits for a way to the rail, how long a flight may be before the cart is broken, and whether it waits for the feet to land. */
    private static final double HOLDON = n("holdon", 3), LONG = n("long", 10), LANDED = n("landed", 1);

    /** Is there ground this close below the feet? */
    private boolean clear(double far) {
        return !this.world.method_8587(this.me, this.me.method_5829().method_1012(0.0, -far, 0.0));
    }

    private void place(Step s, int waited) {
        // the arrow is down already: a cart now would only stand around. The rail lies there, so the bow is drawn again
        if (SURE > 0 && this.bowKit && this.lastShot >= this.seqSince && this.now > this.arrowAt - (RAILFIRST > 0 ? 2 : 1) && this.clickedCarts == 0 && s.item.test(new class_1799(class_1802.field_8069))) {
            if (this.redraws >= 2 || !CartPlanner.isRailBlock(this.rail)) {
                this.drop("too late for the arrow");
                return;
            }
            this.redraws++;
            this.log("too late, draws again: " + this.waits);
            this.waits = "";
            this.steps.clear();
            this.stepAt = 0;
            this.stepSince = this.seqSince = this.now;
            this.steps.add(new Step(LOOSE, CartBot::bow, null, null, 0.0));
            this.steps.add(new Step(CLICK, CartBot::cart, this.rail, null, 0.125));
            return;
        }
        int slot = this.bar(s.item);
        if (slot < 0) {
            this.drop("item gone");
            return;
        }
        this.slot(slot);
        double y = s.face == null ? s.cell.method_10264() + s.top : s.cell.method_10264() + 1.0;
        class_243 eye = this.eye(), aim;
        class_243 point = s.face != null && s.face != class_2350.field_11036 ? this.onFace(s.cell, s.face, eye) : this.visible(s.cell, y, eye, class_3959.class_3960.field_17559);
        if (point != null) aim = point;
        else if (s.face == null || s.face == class_2350.field_11036) aim = CartPlanner.nearTop(s.cell, y, eye, eye.field_1351 - y < 1.3 ? 0.5 : 0.35);
        else aim = new class_243(s.cell.method_10263() + 0.5 + s.face.method_10148() * 0.5, s.cell.method_10264() + 0.5, s.cell.method_10260() + 0.5 + s.face.method_10165() * 0.5);
        // thrown down into a crater: the spot is over his head now and nobody can click its top from below. The eyes stay on them, not on it
        if (this.clickedCarts == 0 && this.lastShot < this.seqSince && point == null && (s.face == null || s.face == class_2350.field_11036) && y > eye.field_1351 + 0.1 && this.me.method_18798().field_1351 < 0.1) {
            this.drop("over his head");
            this.watch(0.3, 0.9, 99);
            return;
        }
        this.look(this.yawTo(aim), this.pitchTo(aim), this.bowKit ? FLICK : FAST);
        class_239 hit = this.me.method_5745(4.5, 1.0F, false);
        boolean on = hit instanceof class_3965 b && b.method_17783() == class_239.class_240.field_1332 && b.method_17777().equals(s.cell) && (s.face == null || b.method_17780() == s.face);
        if (on && this.between(this.foe.method_5829(), eye, hit.method_17784())) on = false;
        if (on) {
            CartPlanner.useOn((class_3965) hit);
            if (s.item.test(new class_1799(class_1802.field_8069))) {
                this.clickedCarts++;
                this.mine.add(this.blastOf(this.rail));
                this.cartSince = this.now;
                this.carts++;
                if (this.bowKit) this.log("cart down " + (this.now - this.lastShot) + " after the shot");
            }
            this.next();
            this.waits = "";
        } else {
            if (LOG) this.waits += String.format(Locale.ROOT, " [%s off %.0f far %.1f%s]", hit instanceof class_3965 b && b.method_17783() == class_239.class_240.field_1332 ? b.method_17777().equals(s.cell) ? "side " + b.method_17780() : "block " + b.method_17777().method_23854() + " not " + s.cell.method_23854() : "air", this.off(this.yawTo(aim), this.pitchTo(aim)), eye.method_1022(aim), point == null ? " hidden" : "");
            // out of sight by now: another spot right away instead of staring at this one
            if (SURE > 0 && this.clickedCarts == 0 && (this.stepAt == 0 || TURNS > 0 && point == null && waited >= 3) && this.lastShot < this.seqSince && (point == null && waited >= 2 || waited >= 5) && this.replans < 3) {
                CartPlanner.Plan p = this.search(this.bowKit, this.bowKit ? 9 : (int) LEAD);
                if (p != null && !(p.rail.equals(this.rail) && waited < 5)) {
                    this.replans++;
                    int same = this.sameKind;
                    this.start(p, this.bowKit);
                    this.sameKind = same;
                    return;
                }
            }
            if (this.wall != null && s.cell.equals(this.wall) && this.me.method_24828() && waited >= 1) this.jump = true;
            boolean moves = PEEK > 0 && point == null && waited <= 9 && (s.face == null || s.face == class_2350.field_11036) && this.peek(s.cell, y, eye);
            if (waited > (point == null && !moves && !this.jump && this.me.method_24828() ? 4 : 11)) this.drop("cannot click " + s.cell.method_23854() + (hit instanceof class_3965 b ? " sees " + b.method_17777().method_23854() + b.method_17780() : ""));
        }
    }

    private int peeks;

    /** Something hides the spot: half a step to where it can be seen, or a jump when only the height is missing. */
    private boolean peek(class_2338 cell, double y, class_243 eye) {
        double best = 99.0, way = 0.0, now = this.yawTo(new class_243(cell.method_10263() + 0.5, y, cell.method_10260() + 0.5));
        for (double far : new double[]{0.45, 0.9}) {
            for (double a : new double[]{90.0, -90.0, 45.0, -45.0, 0.0, 135.0, -135.0}) {
                class_243 d = dir(now + a, 0.0), e = eye.method_1031(d.field_1352 * far, 0.0, d.field_1350 * far);
                double cost = far * 10.0 + Math.abs(a) * 0.02;
                if (cost >= best || !this.safe(now + a, 1.0, 2) || this.visible(cell, y, e, class_3959.class_3960.field_17559) == null) continue;
                best = cost;
                way = now + a;
            }
            if (best < 99.0) break;
        }
        if (best < 99.0) {
            this.peeks++;
            this.go(way, false);
            return true;
        }
        if (this.me.method_24828() && this.visible(cell, y, eye.method_1031(0.0, 1.0, 0.0), class_3959.class_3960.field_17559) != null) {
            this.peeks++;
            this.jump = true;
            return true;
        }
        return !this.me.method_24828();
    }

    /** Would a bolt with this view get through the fire into the cart, and past them? */
    private boolean flies(double yaw, double pitch, class_243 start, class_238 box, class_238 them) {
        CartPlanner.Trace t = CartPlanner.trace(start, CartPlanner.dir((float) yaw, (float) pitch).method_1021(3.15), box);
        return t.hitsCart && CartPlanner.passesFire(t) && this.clear(t, them);
    }

    /** How many of four slightly different bolts still work: no crossbow shoots perfectly straight. */
    private int sure(double yaw, double pitch, class_243 start, class_238 box, class_238 them) {
        int n = 0;
        for (int k = 0; k < 4; k++) if (this.flies(yaw + (k == 0 ? SPREAD : k == 1 ? -SPREAD : 0.0), pitch + (k == 2 ? SPREAD : k == 3 ? -SPREAD : 0.0), start, box, them)) n++;
        return n;
    }

    private static final double STEADY = n("steady", 1);

    /** In the air: the same view also has to work a tick earlier and a tick later, so he shoots near the top of the jump. */
    private boolean steady(double yaw, double pitch, class_243 start, class_238 box) {
        if (this.me.method_24828()) return true;
        class_243 v = this.me.method_18798();
        class_238 them = this.body();
        return this.flies(yaw, pitch, start.method_1031(v.field_1352, v.field_1351, v.field_1350), box, them) && this.flies(yaw, pitch, start.method_1031(-v.field_1352, -v.field_1351, -v.field_1350), box, them);
    }

    /** Where they are now and where they will be when the bolt comes by. */
    private class_238 body() {
        class_238 b = this.foe.method_5829();
        return b.method_991(this.boxAt(this.later(1)));
    }

    private double[] shotAim(class_238 box) {
        class_243 start = new class_243(this.me.method_23317(), this.me.method_23320() - 0.1, this.me.method_23321());
        class_238 them = this.body();
        double[] best = null;
        double least = 1.0e9;
        for (double x = 0.12; x < 0.95; x += 0.19) for (double y = 0.12; y < 0.95; y += 0.19) for (double z = 0.12; z < 0.95; z += 0.19) {
            float[] a = CartPlanner.aimAt(start, new class_243(box.field_1323 + (box.field_1320 - box.field_1323) * x, box.field_1322 + (box.field_1325 - box.field_1322) * y, box.field_1321 + (box.field_1324 - box.field_1321) * z));
            double d = this.off(a[0], a[1]);
            if (d >= least || !this.flies(a[0], a[1], start, box, them)) continue;
            d += 6.0 * (4 - this.sure(a[0], a[1], start, box, them));
            if (d >= least) continue;
            least = d;
            best = new double[]{a[0], a[1]};
        }
        return best;
    }

    private void shoot(int waited) {
        int slot = this.bar(CartBot::loaded);
        if (slot < 0) {
            this.drop("no loaded crossbow");
            return;
        }
        this.slot(slot);
        class_1701 c = this.cartOn(this.rail);
        class_238 box = c != null ? c.method_5829() : CartPlanner.cartBox(this.rail);
        if (c == null && this.now - this.cartSince > 8) {
            this.drop("cart is gone");
            return;
        }
        double[] a = this.shotAim(box);
        if (this.wall != null && this.me.method_24828()) {
            if (a == null && c != null) this.jump = true;
            double[] soon = a == null ? this.over(this.rail, this.wall, 0.8) : null;
            if (soon != null) {
                this.look(soon[0], soon[1], FAST);
                if (waited > 14) this.drop("no shot over the block");
                return;
            }
        }
        if (a == null) {
            if (waited > 12) this.drop("no shot");
            this.look(this.yawTo(box.method_1005()), this.pitchTo(box.method_1005()));
            return;
        }
        this.look(a[0], a[1], FAST);
        if (c == null || this.now == this.switchedAt) return;
        class_243 start = new class_243(this.me.method_23317(), this.me.method_23320() - 0.1, this.me.method_23321());
        double yaw = this.me.method_36454(), pitch = this.me.method_36455();
        boolean tight = STEADY > 0 && this.wall != null;
        if (!this.flies(yaw, pitch, start, box, this.body()) || this.sure(yaw, pitch, start, box, this.body()) < (tight ? 4 : this.me.method_24828() ? waited < 7 ? 3 : 1 : waited < 9 ? AIR : 1) || tight && !this.steady(yaw, pitch, start, box)) {
            if (tight && waited > 16) this.drop("no safe shot over the block");
            return;
        }
        class_243 blast = c.method_73189(), there = this.foe.method_73189();
        if (this.lands && this.foeAir > 0) { // still falling: the server has them a few ticks further down than the picture
            int left = this.landing(1, 20);
            if (left > LANDSEEN + 1 && waited < 14) return;
            there = left > 0 ? this.later((int) Math.min(left, LANDSEEN)) : there;
        }
        double gain = damage(this.foe, flatTo(blast, there), this.seen(blast, this.boxAt(there)), 6.0), cost = damage(this.me, flatTo(blast, this.me.method_73189()), this.seen(blast, this.me.method_5829()), 7.2);
        // they ran off or we would only hurt ourselves: a moment of patience, they often come back
        if ((gain < 3.0 || gain < 0.55 * this.planGain && this.closing() || cost > this.life() - 1.0) && waited < 14) {
            if (cost > 5.0) this.go(this.away(), false);
            return;
        }
        // too close to it ourselves: a step or two back while the crosshair stays on it, then the shot
        double left = this.foe.method_6032() + this.foe.method_6067();
        if (DEARSHOT > 0 && gain < left && cost > 4.0 && cost > DEARSHOT * gain) {
            if (waited < 12) {
                if (this.backedAt != this.seqSince) {
                    this.backedAt = this.seqSince;
                    this.log(String.format(Locale.ROOT, "steps back first, gain %.1f cost %.1f", gain, cost));
                }
                this.go(this.away(), false);
                return;
            }
            if (cost > 1.5 * gain) {
                this.drop("too dear");
                return;
            }
        }
        if (cost > this.life() - 1.0 || gain < 1.5) {
            this.drop("not worth it");
            return;
        }
        this.useHeld(class_1268.field_5808);
        this.lastShot = this.now;
        this.blown++;
        this.log(String.format(Locale.ROOT, "shot after %d ticks%s, gain %.1f cost %.1f | blast %.1f %.1f %.1f they %.1f %.1f %.1f seen %.2f, I %.1f %.1f %.1f seen %.2f", this.now - this.seqSince, this.times, gain, cost, blast.field_1352, blast.field_1351, blast.field_1350, this.foe.method_23317(), this.foe.method_23318(), this.foe.method_23321(), this.seen(blast, this.foe.method_5829()), this.me.method_23317(), this.me.method_23318(), this.me.method_23321(), this.seen(blast, this.me.method_5829())));
        this.next();
    }

    // ------------------------------------------------------------------ the bow

    /** Speed of the arrow after so many ticks of drawing. */
    private double pull(int ticks) {
        double f = ticks / 20.0;
        f = (f * f + f * 2.0) / 3.0;
        return Math.min(1.0, f) * 3.0;
    }

    /** The same as the server sees it: hook.cartbot.server ticks less than we do, none on average. */
    private double flight(int ticks) {
        return this.pull((int) Math.max(1, ticks - SERVER));
    }

    /** The view that brings the arrow to a cart on this rail, not before this many clicks are done. */
    private static final double FITS = n("fits", 1);
    private double bowOff = 99.0, yawBefore, pitchBefore;

    /** Ticks until an arrow let go with this view reaches the cart, also a little faster or slower; -1 = it does not. */
    private int wouldHit(double speed, int clicks, double yaw, double pitch) {
        if (speed < 0.5) return -1;
        class_238 box = CartPlanner.cartBox(this.rail).method_1011(0.07), them = this.foe.method_5829();
        class_243 start = new class_243(this.me.method_23317(), this.me.method_23320() - 0.1, this.me.method_23321()), m = this.me.method_60478();
        int ticks = -1;
        for (double k : new double[]{1.0, 0.86, 1.16}) {
            CartPlanner.Trace t = CartPlanner.trace(start, dir(yaw, pitch).method_1021(speed * k).method_1031(m.field_1352, this.me.method_24828() ? 0.0 : m.field_1351, m.field_1350), box);
            if (!t.hitsCart || !this.clear(t, them) || t.segs.size() < (clicks <= 0 ? 2 : clicks == 1 ? FLYA : FLYB) || t.segs.size() > LONG) return -1;
            if (ticks < 0) ticks = t.segs.size();
        }
        return ticks;
    }

    private double[] bowAim(class_2338 r, double speed, int clicks) {
        if (speed < 0.5) return null;
        class_238 box = CartPlanner.cartBox(r), them = this.foe.method_5829();
        class_243 start = new class_243(this.me.method_23317(), this.me.method_23320() - 0.1, this.me.method_23321()), c = box.method_1005(), m = this.me.method_60478();
        double[] best = null;
        double least = 1.0e9;
        double yaw = this.yawTo(c);
        for (double pitch = -75.0; pitch <= 60.0; pitch += 1.5) {
            double d = this.off(yaw, pitch);
            if (d >= least) continue;
            class_243 v = dir(yaw, pitch).method_1021(speed).method_1031(m.field_1352, this.me.method_24828() ? 0.0 : m.field_1351, m.field_1350);
            CartPlanner.Trace t = CartPlanner.trace(start, v, box);
            if (!t.hitsCart || t.segs.size() < (clicks <= 0 ? 2 : clicks == 1 ? FLYA : FLYB) || !this.clear(t, them)) continue;
            // a bow drawn this little shoots a fifth harder with every tick, and the server may count one more or less
            for (double k : new double[]{0.78, 1.27}) if (EVEN > 0) {
                CartPlanner.Trace o = CartPlanner.trace(start, dir(yaw, pitch).method_1021(speed * k).method_1031(m.field_1352, this.me.method_24828() ? 0.0 : m.field_1351, m.field_1350), box);
                if (!o.hitsCart || !this.clear(o, them)) d += k > 1.0 ? EVEN : EVEN * 0.4;
            }
            if (clicks > 1 && t.segs.size() <= FLYB) d += TWICE; // rail and cart in four ticks: often the arrow is faster
            if (LONG > 0 && t.segs.size() > LONG) d += 6.0 * (t.segs.size() - LONG); // the cart would stand there for them to break
            if (d >= least) continue;
            least = d;
            best = new double[]{yaw, pitch, t.segs.size()};
        }
        return best;
    }

    // ------------------------------------------------------------------ the kit in the hotbar

    private boolean bowKit;
    private int holed;
    private int kitSince = -1000;

    private boolean has(Predicate<class_1799> want) {
        return this.find(want) >= 0;
    }

    private void chooseKit() {
        boolean canBow = this.has(CartBot::bow) && this.has(CartBot::arrow), canX = this.has(CartBot::xbow) && this.has(CartBot::flint) && this.has(CartBot::arrow);
        boolean want = this.bowKit;
        this.mixed = MIX > 0 && canBow && canX && this.kit.getMode().equals("Automatic") && System.getProperty("hook.cartbot.kit") == null;
        if (this.mixed) {
            this.chooseSet();
            return;
        }
        if (System.getProperty("hook.cartbot.kit") != null) want = System.getProperty("hook.cartbot.kit").equals("bow");
        else if (this.kit.getMode().equals("Bow")) want = canBow;
        else if (this.kit.getMode().equals("Crossbow")) want = canBow && !canX;
        else if (!canX) want = canBow;
        else if (!canBow) want = false;
        else {
            // rain puts the fire out. In a hole a bow is quicker: no place for the fire is needed
            boolean wet = this.world.method_8520(this.me.method_24515().method_10086(2)) || this.foe != null && this.world.method_8520(this.foe.method_24515().method_10086(2));
            boolean hole = this.foe != null && this.deep(this.foe.method_24515()) >= 3;
            this.holed = hole && this.foe.method_23318() < this.me.method_23318() - 0.8 && this.gap() > 2.5 ? this.holed + 1 : 0;
            want = wet || this.holed > 20 || this.bowKit && hole;
        }
        if (want != this.bowKit && (this.now - this.kitSince > 160 || this.kitSince < 0)) {
            this.bowKit = want;
            this.kitSince = this.now;
            this.kits++;
            this.log("kit " + (want ? "bow" : "crossbow"));
        }
    }

    /** Crossbow and bow are both there. Two sets for the hotbar: crossbow and fire, or cobwebs and a second cart. The bow is in both. */
    private boolean mixed, xset = true;
    private int setSince = -1000, usedCarts;

    private void chooseSet() {
        int t = this.setSince < 0 ? 0 : this.now - this.setSince;
        boolean want = this.xset;
        if (this.foe != null) {
            boolean wet = this.world.method_8520(this.me.method_24515().method_10086(2)) || this.world.method_8520(this.foe.method_24515().method_10086(2)), hole = this.deep(this.foe.method_24515()) >= 3 && this.foe.method_23318() < this.me.method_23318() - 0.8;
            boolean calm = this.gap() > (TURNS > 0 ? 4.6 : 7.0) || this.setSince < 0;
            if (wet) want = false;
            else if (BOWS == 1) want = this.xset ? !(calm && (hole || t > (TURNS > 0 ? 700 : 260) && this.usedCarts >= 3 || t > (TURNS > 0 ? 1100 : 500))) : calm && !hole && (t > (TURNS > 0 ? 120 : 220) && this.usedCarts >= (TURNS > 0 ? 1 : 2) || t > (TURNS > 0 ? 260 : 400));
            else if (BOWS > 1) want = this.xset ? !(calm && (hole || t > SETBACK && this.usedCarts >= 2 || t > 500)) : calm && !hole && t > SETLONG && this.usedCarts >= 5; // the bow is the weapon, the crossbow a change now and then
            else if (this.xset) want = !(t > SETMIN && calm && (hole || t > SETLONG && this.usedCarts >= 3));
            else want = calm && (this.usedCarts >= 1 && !hole || t > SETBACK);
        }
        if (this.setSince < 0) this.setSince = this.now;
        if (want == this.xset) return;
        this.xset = want;
        this.setSince = this.now;
        this.usedCarts = 0;
        this.sets++;
        this.log("hotbar for " + (want ? "crossbow" : "cobwebs and double carts"));
    }

    /** Sides of this spot that are walls. */
    private int deep(class_2338 p) {
        int n = 0;
        for (class_2350 d : class_2350.class_2353.field_11062) if (!WalkPath.open(this.world, p.method_10093(d))) n++;
        return n;
    }

    private record Need(Predicate<class_1799> item, int many) {
    }

    private List<Need> needs() {
        List<Need> out = new ArrayList<>();
        if (this.mixed || this.pure()) {
            boolean w = this.webs.getValue() && WEB > 0;
            if (this.pure()) for (Predicate<class_1799> p : List.<Predicate<class_1799>>of(FightBase::sword, FightBase::apple, CartBot::anyBow, CartBot::web, FightBase::pearl, CartBot::block, FightBase::axe)) this.need(out, p, 1);
            else {
                this.need(out, FightBase::sword, 1);
                this.need(out, CartBot::cart, 1);
                this.need(out, CartBot::rail, 1);
                if (BOWS > 0 || !this.xset || TWOX <= 0) this.need(out, CartBot::bow, 1);
                this.need(out, FightBase::apple, 1);
                this.need(out, FightBase::pearl, 1);
                this.need(out, CartBot::block, 1);
                if (this.xset) {
                    this.need(out, CartBot::xbow, BOWS <= 0 && TWOX > 0 ? 2 : 1);
                    this.need(out, CartBot::flint, 1);
                } else {
                    if (w) this.need(out, CartBot::web, 1);
                    this.need(out, CartBot::cart, 2);
                }
            }
            return out;
        }
        out.add(new Need(CartBot::cart, 1));
        out.add(new Need(CartBot::rail, 1));
        if (this.bowKit) out.add(new Need(CartBot::bow, 1));
        else {
            out.add(new Need(CartBot::xbow, 1));
            out.add(new Need(CartBot::flint, 1));
        }
        out.add(new Need(FightBase::sword, 1));
        out.add(new Need(FightBase::apple, 1));
        out.add(new Need(FightBase::pearl, 1));
        // no bow in this kit, but a second crossbow: two shots one after the other are worth more than a second cart in the bar
        boolean twin = TWIN > 0 && !this.bowKit && this.amount(CartBot::xbow) >= 2;
        if (!twin && (this.bowKit || BAR != 1)) out.add(new Need(CartBot::cart, 2));
        if (twin || !this.bowKit && BAR != 0) out.add(new Need(CartBot::xbow, 2));
        if (this.bowKit || BAR != 2) out.add(new Need(CartBot::block, 1));
        return out;
    }

    private void need(List<Need> out, Predicate<class_1799> item, int many) {
        if (this.has(item)) out.add(new Need(item, many));
    }

    static boolean anyBow(class_1799 s) {
        return s.method_31574(class_1802.field_8102);
    }

    /** No carts at all: a fight with sword, bow and cobwebs. */
    private boolean pure() {
        if (this.pureAt != this.now) {
            this.pureAt = this.now;
            this.pureNow = this.amount(CartBot::cart) == 0 && (REGEAR > 0 || this.find(this::supply) < 0 && this.box == null);
        }
        return this.pureNow;
    }

    private int pureAt = -1;
    private boolean pureNow;

    /** Slots with something this fight needs in the hotbar: each kind only as often as it is needed. */
    private boolean[] kept() {
        boolean[] keep = new boolean[9];
        for (Need n : this.needs()) {
            int have = 0;
            for (int i = 0; i < 9; i++) if (n.item.test(this.item(i)) && have < n.many) {
                keep[i] = true;
                have++;
            }
        }
        return keep;
    }

    /** One missing thing from the inventory into the hotbar. The carts first, everybody grabs the next one right after a blast. */
    private boolean arrange() {
        if (this.bagBusy() || this.busy()) return false;
        boolean[] keep = this.kept();
        int moved = 0;
        boolean[] taken = new boolean[36];
        for (Need n : this.needs()) {
            int have = 0;
            for (int i = 0; i < 9; i++) if (n.item.test(this.item(i))) have++;
            if (have >= n.many) continue;
            int from = -1, to = -1;
            for (int i = 9; i < 36 && from < 0; i++) if (!taken[i] && n.item.test(this.item(i))) from = i;
            if (from < 0) continue;
            for (int i = 0; i < 9 && to < 0; i++) if (!keep[i] && this.item(i).method_7960()) to = i;
            for (int i = 0; i < 9 && to < 0; i++) if (!keep[i]) to = i;
            if (to < 0) continue;
            keep[to] = true;
            taken[from] = true;
            this.move(from, to, false);
            if (++moved >= 3) break;
        }
        return moved > 0;
    }

    // ------------------------------------------------------------------ the fight

    private int idle, strikeSince = -1, threatSince, pearlOut = -1000;
    private class_1297 threat;
    private final java.util.Map<Integer, Integer> spared = new java.util.HashMap<>();

    @Override
    void begin() {
        this.steps.clear();
        this.mine.clear();
        this.spared.clear();
        this.fresh = null;
        this.idle = this.freshNext = 0;
        this.strikeSince = this.fleeSince = this.lowSince = -1;
        this.stock = this.stockNext = 0;
        this.leaveSince = -100;
        this.threat = null;
        this.kitSince = -1000;
        this.lastShot = this.cartSince = -100;
        this.xset = BOWS <= 1;
        this.failAt = this.noWalls = -1000;
        this.fails = 0;
        this.climbUp = 0;
        this.setSince = -1000;
        this.usedCarts = this.sameKind = this.bowLinks = 0;
        this.moodUntil = -1;
        this.followUp = false;
        this.snare = null;
        this.webAt = this.cartsSeen = -1000;
        this.webNext = this.snipeNext = this.now + (int) ((40) * (MOODS <= 0 ? 1.0 : SNIPES[this.mood]));
        this.caught = this.snipeSince = -1;
        this.rails.clear();
    }

    @Override
    boolean ownScreen() {
        return this.stock > 0;
    }

    @Override
    void rest() {
        this.steps.clear();
        this.chooseKit();
        if (this.restock(99.0)) return;
        if (this.arrange()) return;
        this.load();
    }

    private int hurtAt = -100;

    private double sentSpeed;

    @Override
    void fight() {
        double gap = this.gap(), life = this.life();
        if (LOG && this.sentSpeed > 0.0 && this.now - this.lastShot <= 3) for (class_1297 e : this.world.method_18112()) if (e instanceof net.minecraft.class_1665 && e.field_6012 <= 3 && e.method_73189().method_1022(this.eye()) < 4.0) {
            this.log(String.format(Locale.ROOT, "arrow flies with %.2f after %d ticks, meant %.2f", e.method_18798().method_1033(), e.field_6012, this.sentSpeed));
            this.sentSpeed = 0.0;
        }
        if (this.me.field_6235 == 9 && gap < 4.5) this.hurtAt = this.now;
        double theirs = this.foe.method_6032() + this.foe.method_6067();
        if (this.now - this.boomAt > 60) this.links = 0;
        if (this.now - this.lastShot <= 16 && this.now - this.cartSince <= 20 && (this.theirLife - theirs > 1.5 || this.foePopAt == this.now) && this.now - this.boomAt > 8) {
            if (this.now - this.boomAt > 45) this.bowLinks = 0;
            this.boomAt = this.now;
            boolean popped = this.foePopAt == this.now || theirs < 6.0;
            this.followUp = FOLLOW > 0 && this.bowLinks < 2 && this.life() >= 9.0 && this.dice.nextDouble() < (popped ? 0.9 : 0.55) * (this.mood == 3 ? 0.6 : 1.0);
        }
        this.moods();
        this.theirLife = theirs;
        if (this.now - this.lastShot == 9 && this.rail != null && this.cartOn(this.rail) != null) this.log("missed the cart");
        this.chooseKit();
        if (this.stock > 0 && this.restock(gap)) return;
        if (SAVE > 0 && !totem(this.me.method_6079()) && !this.steps.isEmpty() && this.steps.size() - this.stepAt > 1 && this.find(FightBase::totem) >= 0) {
            this.use = false;
            this.drop("no totem in the hand");
        }
        if (!totem(this.me.method_6079()) && this.steps.isEmpty() && this.totem()) return;
        if (GUARD > 0 && this.guard(gap)) return;
        if (this.danger(gap)) return;
        // their rail comes down next to us while our own cart is not there yet: theirs will be first
        if (SURE > 0 && !this.steps.isEmpty() && this.clickedCarts == 0 && this.steps.get(this.stepAt).kind == CLICK && this.lastShot < this.seqSince && this.shooter() && this.offTheirRail(gap)) {
            this.use = false;
            this.drop("their cart comes first");
            return;
        }
        if (!this.steps.isEmpty()) {
            this.doing = this.bowKit ? "Bow cart on " + this.name() : "Crossbow cart on " + this.name();
            this.stopEating();
            this.perform();
            return;
        }
        if (this.totem()) {
            if (gap < 6.0) this.go(this.away(), true);
            return;
        }
        // the own cart is about to go off: a step back from it, nobody runs into his own blast
        if (SURE > 0 && BACK > 1.0 && this.rail != null && this.now - this.cartSince <= 7 && this.now - this.lastShot <= 10 && this.cartOn(this.rail) != null && flatTo(this.blastOf(this.rail), this.me.method_73189()) < 4.5) {
            double off = this.yawTo(this.blastOf(this.rail)) + 180.0;
            for (double a : new double[]{0.0, 45.0, -45.0, 90.0, -90.0}) if (this.safe(off + a, 1.8, 2)) {
                this.go(off + a, false);
                break;
            }
            this.watch(0.3, 0.8, 99);
            return;
        }
        if (this.freeSelf(gap)) return;
        if (this.escape(gap)) return;
        if (this.chain(gap)) return;
        if (this.snare != null && this.trap(gap)) return;
        if (this.snipeSince >= 0 && this.snipe(gap)) return;
        if (this.offTheirRail(gap)) return;
        if (this.eating || life <= this.eatBelow() && gap > 3.5 || this.me.method_6067() < 1.0F && gap > 9.0 || this.me.method_7344().method_7586() <= 7 && gap > 6.0) {
            if (this.eating && life > 9.0 && gap < 2.6 && !(SURE > 0 && this.bites() > 14)) this.stopEating();
            else if (this.shelter(gap)) return;
            else if (this.eat(true)) {
                this.doing = "Eating";
                this.watch(0.3, 0.9, 99);
                double way = gap < 8.0 ? this.away() : this.yawTo(this.foe.method_73189()) + 90.0 * this.circling();
                if (this.safe(way, 2.0, 3)) this.go(way, false);
                return;
            }
        }
        if (this.restock(gap)) return;
        if (gap > 14.0 && this.mendArmor()) return;
        if (this.potions(gap, this.theirCart == null ? 99 : 0)) return;
        if ((gap > 4.6 || this.count(CartBot::cart, 9) == 0 || this.now - this.cartSince < 12) && this.now - this.hitAt > 2 && this.arrange()) return;
        this.doing = "Fighting " + this.name() + ", " + Math.max(1, Math.round(this.foe.method_6032())) + " health";
        boolean pure = this.pure(), ready = !pure && (this.mixed ? this.xset ? this.xReady() || (BOWS > 0 || this.quick()) && this.bowReady() : this.bowReady() : this.bowKit ? this.bowReady() : this.bar(CartBot::loaded) >= 0);
        // too close: a sprint hit throws them back into the next cart. Between two carts it is a real sword fight
        boolean push = ready && !this.chained() && (BOWS <= 0 || !this.mixed || this.xset && this.xReady() || this.now - this.lastShot > 20 && this.closing());
        if (!push) this.strikeSince = -1;
        else if (this.melee.getValue() && (gap < 2.6 || this.closing() && gap < 3.6 || this.strikeSince >= 0 && gap < 3.6) && this.now - this.hitAt > 12) {
            if (this.strikeSince < 0) this.strikeSince = this.now;
            if (this.now - this.strikeSince < 18 && this.strike(gap)) return;
        } else this.strikeSince = -1;
        if (SURE > 0 && this.lowSince >= 0 && this.now - this.lowSince > 15 && this.climb()) return;
        if (this.relocate(gap)) return;
        // the last shot missed and the cart still stands: the next bolt gets it
        if (this.mixed && ready && this.rail != null && this.now - this.cartSince < 80) this.bowKit = this.bar(CartBot::loaded) < 0;
        if (ready && this.rail != null && this.now - this.lastShot > (this.bowKit ? 8 : 4) && this.now - this.cartSince < 80 && this.cartOn(this.rail) != null) {
            class_243 b = this.blastOf(this.rail);
            if (damage(this.foe, flatTo(b, this.foe.method_73189()), this.seen(b, this.foe.method_5829()), 6.0) > LEAST && (this.bowKit ? this.bowAim(this.rail, this.flight((int) DRAW), 0) != null : this.shotAim(this.cartOn(this.rail).method_5829()) != null)) {
                this.steps.clear();
                this.stepAt = 0;
                this.times = "";
                this.stepSince = this.seqSince = this.now;
                this.steps.add(this.bowKit ? new Step(LOOSE, CartBot::bow, null, null, 0.0) : new Step(SHOOT, CartBot::loaded, null, null, 0.0));
                this.again++;
                this.perform();
                return;
            }
        }
        if (this.trap(gap)) return;
        // about to be reached: the sword first, the cart when they fly
        boolean first = !this.chained() && this.webOn(this.foe) == null && this.melee.getValue() && ready && this.closing() && gap < 4.2 && this.now - this.hitAt > 12 && this.bar(FightBase::sword) >= 0;
        boolean again = SURE > 0 && this.now - this.failAt < 8 + 7 * Math.min(4, this.fails); // that spot did not work: something else first
        if (!first && !again && ready && gap < 6.5 && this.count(CartBot::cart, 9) > 0 && this.count(CartBot::rail, 9) > 0 && this.now - this.lastShot > (this.count(CartBot::cart, 9) > 0 ? 5 : 3)) {
            CartPlanner.Plan p = this.now % 2 == 0 || this.now - this.hitAt < 12 ? this.pick(gap) : null;
            if (p != null && !this.inView(this.blastOf(p.rail), 85.0)) p = null;
            if (p != null) {
                this.idle = 0;
                if (this.worth()) {
                    this.replans = this.redraws = 0;
                    this.start(p, this.mixed ? this.planBow : this.bowKit);
                    this.perform();
                    return;
                }
            } else this.idle++;
            if (this.now % 6 == 0) this.log(String.format(Locale.ROOT, "no plan: %s gap %.1f", this.why, gap));
            if (this.now % 60 == 0 && Boolean.getBoolean("hook.duel.log")) {
                StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "map me %.1f %.1f %.1f foe %.1f %.1f %.1f:", this.me.method_23317(), this.me.method_23318(), this.me.method_23321(), this.foe.method_23317(), this.foe.method_23318(), this.foe.method_23321()));
                class_2338 f = this.foe.method_24515();
                for (int z = -4; z <= 4; z++) {
                    sb.append(" /");
                    for (int x = -4; x <= 4; x++) {
                        int h = 3;
                        while (h > -6 && !CartPlanner.sturdyTop(f.method_10069(x, h - 1, z))) h--;
                        sb.append(' ').append(h);
                    }
                }
                this.log(sb.toString());
            }
        }
        if (this.melee.getValue() && gap < 3.1 && push && this.now - this.hitAt > 11 && !this.me.method_6115() && this.strike(gap)) return;
        // the pause after a cart is for the crossbow: the next one hits harder
        if (BOWS == 1 && this.mixed && this.xset && this.bar(CartBot::loaded) < 0 && this.loadsNow(gap) && this.load()) {
            this.doing = "Loading the crossbow";
            this.watch(0.3, 0.8, 99);
            if (gap < 4.0) this.go(this.away(), false);
            else this.hover(5.0, false);
            return;
        }
        // the sword is the weapon between two carts; the crossbow is loaded when they fly back or stand far away
        boolean blade = ready || DUEL > 1 && this.now - this.hitAt > 15 && this.now - this.lastShot < BLADE && !this.me.method_6115();
        if (DUEL > 0 && this.melee.getValue() && gap < (ready || pure ? PRESS : blade ? 6.0 : 3.6) && this.life() > (gap > 4.0 ? 9.0 : 5.0) && Math.abs(this.me.method_23318() - this.foe.method_23318()) < (DUEL > 1 ? 2.6 : 1.6) && this.opening(gap) && this.duel(gap)) return;
        if (this.snipe(gap)) return;
        if (this.climb()) return;
        if ((this.mixed ? this.xset && gap > (BOWS > 0 ? 6.0 : LOADFAR) || this.me.method_6115() : !this.bowKit) && this.load()) {
            this.doing = "Loading the crossbow";
            if (gap > 5.5) this.ahead = null;
            else if (this.now % 3 == 0) {
                CartPlanner.Plan p = this.count(CartBot::cart, 9) > 0 ? this.search(false, 10) : null;
                this.ahead = p == null ? null : CartPlanner.nearTop(p.rail, p.rail.method_10264(), this.eye(), 0.35);
            }
            if (this.ahead != null) this.look(this.ahead);
            else this.watch(0.3, 0.8, 99);
            if (gap < 3.5) this.go(this.away(), false);
            else this.hover(5.0, false);
            return;
        }
        this.approach(gap, ready);
    }

    private int boomAt = -1000, links, chains;

    private static final double FOLLOW = n("follow", 1), MOODS = n("moods", 1);
    private static final String[] MOOD = {"pressing", "sword fight", "traps", "patient"};
    private static final double[] PACE = {0.55, 1.5, 1.0, 1.25}, WEBS = {1.0, 1.3, 0.35, 0.8}, SNIPES = {1.3, 1.6, 1.0, 0.4};
    private int mood = 1, moodUntil = -1, bowLinks;
    private boolean followUp;
    int followed;

    /** Nobody fights the same way for a whole round: every ten seconds or so something else, never the same twice. */
    private void moods() {
        if (MOODS <= 0) return;
        if (this.now >= this.moodUntil || this.mood == 0 && this.life() < 8.0 || this.moodUntil - this.now > 400) {
            int to = this.dice.nextInt(3);
            if (to >= this.mood) to++;
            if (this.life() < 9.0 && to == 0) to = 3;
            if (this.now - this.foePopAt < 20 && this.life() > 12.0) to = 0; // they are weak now
            this.mood = to;
            this.moodUntil = this.now + 160 + this.dice.nextInt(160);
            this.log("now " + MOOD[to]);
        }
    }

    private double pace() {
        return MOODS <= 0 ? 1.0 : PACE[this.mood];
    }
    private double theirLife;

    /** Our cart has just hit them and there are not three in a row yet. */
    private boolean chained() {
        return CHAIN > 0 && this.mixed && this.xset && this.now - this.boomAt <= 45 && this.links < CHAIN && this.life() >= CHAINLIFE && totem(this.me.method_6079());
    }

    /** They fly from our cart: the crossbow is loaded right away, the next cart stands where they come down. */
    private boolean chain(double gap) {
        if (!this.chained() || gap > CHAINFAR || this.bar(CartBot::loaded) >= 0 || this.now - this.boomAt > 30) return false;
        if (this.count(CartBot::cart, 9) == 0 || this.count(CartBot::rail, 9) == 0 || this.bar(CartBot::flint) < 0 || this.world.method_8520(this.me.method_24515().method_10086(2))) return false;
        this.stopEating();
        boolean first = !this.me.method_6115();
        if (first && gap > 4.6 && this.me.method_24828()) this.jump = true; // on the way to them while the hands are busy
        if (!this.load()) return false;
        this.doing = "Loading the crossbow";
        if (this.now % 3 == 0) {
            CartPlanner.Plan p = this.search(false, 10);
            this.ahead = p == null ? null : CartPlanner.nearTop(p.rail, p.rail.method_10264(), this.eye(), 0.35);
        }
        if (this.ahead != null) this.look(this.ahead);
        else this.watch(0.3, 0.8, 99);
        double to = this.yawTo(this.later(8));
        if (gap > 4.0 && this.safe(to, 1.6, 3)) this.go(to, true);
        else if (gap < 2.6) this.go(this.away(), false);
        else this.hover(3.4, false);
        return true;
    }

    /** A cart is for the right moment: after a hit, when they eat, sit in a hole or have no totem in hand. Not one after the other. */
    private boolean worth() {
        if (DUEL <= 0) return true;
        int since = this.now - this.lastShot;
        if (this.chained() && since >= 10 && this.planGain > Math.max(5.0, LEAST)) {
            this.links++;
            this.chains++;
            this.log("next one right away, number " + (this.links + 1));
            return true;
        }
        double left = this.foe.method_6032() + this.foe.method_6067();
        if (this.followUp && this.mixed && this.planBow && this.now - this.boomAt <= 30 && this.life() >= 7.0 && totem(this.me.method_6079()) && this.planGain > Math.min(4.0, left - 0.5)) { // they fly from the first cart into the second one
            this.followUp = false;
            this.bowLinks++;
            this.followed++;
            this.log("second bow cart right away, " + (this.now - this.boomAt) + " ticks after the blast");
            return true;
        }
        if (this.planGain >= left - 0.5) return true; // takes the totem or the life
        boolean snare = this.webOn(this.foe) != null, popped = this.now - this.foePopAt < PRESSPOP && this.life() > 8.0;
        if ((snare || popped) && since >= (snare ? 6 : 12) && this.planGain > LEAST) return true; // they cannot get away, or have not recovered yet
        if (since < (BOWS > 0 && this.mixed && this.planBow ? 0.7 : 1.0) * REST * this.pace()) return false;
        if (this.mixed && this.planBow && !this.me.method_24828() && this.now - this.hurtAt < 9 && this.planGain > 5.0) return true; // in the air from their hit
        boolean open = this.now - this.hitAt < 14 || this.foe.method_6115() || !totem(this.foe.method_6079()) && !totem(this.foe.method_6047()) || this.me.method_23318() - this.foe.method_23318() > 1.5;
        return open && this.planGain > 5.0 || since > (BOWS > 0 && this.mixed && this.planBow ? 0.6 : 1.0) * PAUSE * this.pace();
    }

    /** The sword between the carts: in with a sprint hit, aside while the arm gets ready again, in again. */
    private int swingSide = 1;

    private boolean duel(double gap) {
        int sword = this.bar(FightBase::sword);
        if (sword < 0 || this.me.method_6115()) return false;
        class_2338 snare = this.webOn(this.foe);
        this.doing = "Sword fight with " + this.name();
        boolean shield = this.blocks();
        int hand = shield && this.bar(FightBase::axe) >= 0 ? this.bar(FightBase::axe) : sword;
        if (!shield && this.held() != sword && this.now - this.switchedAt >= 2) this.slot(sword);
        float arm = this.me.method_7261(0.5F);
        if (this.critNext && snare == null && this.now - this.hitAt > 24) this.critNext = false; // no waiting for the perfect hit
        boolean high = CRIT > 0 && (this.critNext || snare != null) && !shield && this.webOn(this.me) == null;
        double to = this.yawTo(this.foe.method_73189()), flat = this.flat(), least = snare != null ? 2.1 : 1.2;
        int due = this.armDue(gap);
        if (KEEN > 0 && due <= 9 && gap < 4.6) { // the swing is nearly ready and they are near: the hand stays with them
            class_243 p = this.aimAt(this.boxAt(this.later(1)), 0.45, 0.9);
            this.look(this.yawTo(p), this.pitchTo(p), KEEN);
        } else this.watch(0.45, 0.9, due);
        // hit just now while running at them: a jump in that moment eats most of the push
        if (RESET > 0 && this.now - this.hurtAt <= 1 && this.me.method_24828() && gap < 4.0 && snare == null && this.webOn(this.me) == null && this.dice.nextInt(5) > 0) {
            this.go(to, true);
            this.jump = true;
            this.ownJump = false;
        }
        if (LOG && arm > 0.93F) this.late.merge(gap > 3.0 ? "far" + (this.me.method_24828() ? "" : " air") : this.crosshair(3.0, 0.0) > 3.0 ? "aim" : !this.me.method_24828() ? "air" : high ? "jump" : !this.me.method_5624() ? "sprint" : "go", 1, Integer::sum);
        // up in the air, by a jump or by their hit: lets go of the sprint and hits on the way down
        if ((high || CRIT > 0 && arm > 0.6F && !shield && this.webOn(this.me) == null) && !this.me.method_24828()) {
            boolean falls = this.me.method_18798().field_1351 < 0.12;
            if (!this.ownJump && !falls && arm > 0.93F && this.held() == sword && this.now > this.switchedAt && this.crosshair(3.0, 0.0) <= 3.0) {
                this.hit(this.foe); // thrown up by them and still rising: being first counts more than a critical hit
                this.duels++;
                this.nextHit(snare != null);
                return true;
            }
            if (gap > 2.3 && (snare == null || flat > 2.4)) this.go(to, !falls && gap > 3.0);
            if (falls && this.me.method_5624() && gap < 3.2) {
                this.run = false;
                this.me.method_5728(false);
            }
            if (arm > 0.9F && this.me.field_6017 > 0.0 && !this.me.method_5624() && this.held() == sword && this.now > this.switchedAt && this.crosshair(3.0, 0.0) <= 3.0) {
                this.hit(this.foe);
                this.crits++;
                this.duels++;
                this.nextHit(snare != null);
            }
            return true;
        }
        if (arm > (high ? 0.4F : 0.72F) || gap > 3.4) {
            if (this.me.method_24828() && this.now - this.hurtAt < 12) this.ownJump = false;
            if (snare == null || flat > 3.2) this.walkTo(this.foe.method_73189(), 1.0, true);
            if (gap < 1.2) this.fwd = this.run = false;
            if (snare != null && flat < least) this.go(to + 180.0, false); // not into the web as well
            else if (snare != null && gap > 2.8) { // up to its edge, or around it to where the arm reaches
                double way = to;
                for (double a : new double[]{0.0, 45.0 * this.swingSide, -45.0 * this.swingSide, 80.0, -80.0}) if (this.safe(to + a, 0.9, 3)) {
                    way = to + a;
                    break;
                }
                this.go(way, false);
            }
            if (snare == null && gap < 3.2) { // no way around any more: straight in, a little to the side
                this.go(to + (gap > 1.8 ? 24.0 * this.swingSide : 0.0), gap > 1.2);
            }
            if (high && arm > 0.42F && gap < 3.3 && this.me.method_24828()) {
                this.jump = this.ownJump = true;
                return true;
            }
        } else this.hover(snare != null ? 2.7 : 3.3, false);
        if (arm > 0.93F && (this.held() == hand && this.now > this.switchedAt || shield) && this.crosshair(3.0, 0.0) <= 3.0 && (this.me.method_5624() || gap < 1.6 || arm > 0.99F)) {
            if (this.held() != hand) this.slot(hand);
            this.hit(this.foe);
            this.swingSide = this.dice.nextInt(3) - 1;
            this.duels++;
            this.nextHit(snare != null);
        }
        return true;
    }

    private boolean critNext, ownJump;
    private final java.util.Map<String, Integer> late = new java.util.TreeMap<>();

    /** The next hit: a critical one for the damage, or a sprint hit that throws them back when they put us under pressure. */
    private void nextHit(boolean snare) {
        boolean weak = this.foe.method_6032() < 9.0F || !totem(this.foe.method_6079());
        this.critNext = this.dice.nextDouble() < (snare ? 1.0 : weak ? 0.8 : this.now - this.hurtAt < 15 ? 0.5 : 0.65);
    }

    private double eatBelow() {
        double v = this.eatAt.getValue();
        if (SAVE <= 0) return v;
        return v + (this.amount(FightBase::totem) <= 1 ? 3.0 : 0.0) - (this.now - this.foePopAt < PRESSPOP && this.life() > 9.0 ? 3.0 : 0.0);
    }

    // ------------------------------------------------------------------ cobwebs

    private class_2338 snare;
    private int netSince, webAt = -1000, webNext, caught = -1;

    /** A cobweb under their feet: when they come down from a hit, eat, or run into us. True while placing it. */
    private boolean trap(double gap) {
        if (WEB <= 0 || !this.webs.getValue() || this.bar(CartBot::web) < 0) {
            this.snare = null;
            return false;
        }
        if (this.snare == null) {
            if (this.now < this.webNext || gap > 4.2 || !this.inView(this.foe.method_73189(), 60.0) || this.me.method_6115() && !this.eating || this.webOn(this.foe) != null || this.now == this.switchedAt) return false;
            int hit = this.now - this.hitAt;
            boolean lands = this.foeAir > 1 && this.foeStep.field_1351 < 0.1 && hit > 1 && hit < 16, eats = this.eats() && this.foe.method_24828(), comes = this.closing() && gap > 2.4 && (this.life() < 13.0 || this.now - this.poppedAt < 60);
            if (!lands && !eats && !comes) return false;
            class_243 spot = null;
            for (int k = lands ? 2 : 3; k <= 8 && spot == null; k++) {
                class_243 v = this.later(k);
                if (!lands || CartPlanner.sturdyTop(class_2338.method_49637(v.field_1352, v.field_1351 - 0.4, v.field_1350))) spot = v;
            }
            if (spot == null) return false;
            class_2338 q = class_2338.method_49637(spot.field_1352, spot.field_1351 + 0.2, spot.field_1350);
            if (!CartPlanner.free(q) || CartPlanner.isRailBlock(q) || !CartPlanner.sturdyTop(q.method_10074()) || this.me.method_5829().method_994(new class_238(q).method_1014(0.25)) || this.visible(q.method_10074(), q.method_10264(), this.eye()) == null) return false;
            this.snare = q;
            this.netSince = this.now;
        }
        int waited = this.now - this.netSince;
        if (waited > 7 || !CartPlanner.free(this.snare) || this.me.method_5829().method_994(new class_238(this.snare))) {
            this.snare = null;
            this.webNext = this.now + (int) ((25) * (MOODS <= 0 ? 1.0 : WEBS[this.mood]));
            return false;
        }
        this.doing = "Webbing " + this.name();
        this.stopEating();
        this.take(CartBot::web);
        class_243 aim = this.visible(this.snare.method_10074(), this.snare.method_10264(), this.eye());
        if (aim == null) aim = new class_243(this.snare.method_10263() + 0.5, this.snare.method_10264(), this.snare.method_10260() + 0.5);
        this.look(this.yawTo(aim), this.pitchTo(aim), FAST);
        if (gapTooClose(gap)) this.go(this.away(), false);
        class_239 h = this.me.method_5745(4.5, 1.0F, false);
        if (this.now > this.switchedAt && web(this.me.method_6047()) && h instanceof class_3965 b && b.method_17783() == class_239.class_240.field_1332 && b.method_17777().equals(this.snare.method_10074()) && b.method_17780() == class_2350.field_11036) {
            CartPlanner.useOn(b);
            this.trapped++;
            this.webAt = this.now;
            this.webNext = this.now + (int) ((90 + this.dice.nextInt(90)) * (MOODS <= 0 ? 1.0 : WEBS[this.mood]));
            this.log("web, gap " + Math.round(gap * 10.0) / 10.0);
            this.snare = null;
        }
        return true;
    }

    private static boolean gapTooClose(double gap) {
        return gap < 2.2;
    }

    /** We hang in a web: a hit when they are in reach, away with a pearl when it gets dangerous, else the sword cuts it. */
    private static final double FINISH = Double.parseDouble(System.getProperty("hook.cartbot.finish", "1"));
    private class_2338 cutting;
    private boolean climbing;

    private boolean freeSelf(double gap) {
        class_2338 w = this.webOn(this.me);
        if (w == null) {
            if (this.caught >= 0) this.cut++;
            this.caught = -1;
            this.cutting = null;
            return false;
        }
        if (this.caught < 0) this.caught = this.now;
        int t = this.now - this.caught;
        if (t < 3) return false; // nobody reacts at once
        this.doing = "Getting out of a cobweb";
        this.stopEating();
        int sword = this.bar(FightBase::sword);
        if (gap < 8.0 && (this.life() < 12.0 || this.shooter()) && this.now - this.pearledAt >= 25) {
            if (this.refuge == null || this.now - this.refugeAt > 12 && this.now - this.sweepAt > 1) {
                this.refugeAt = this.now;
                this.refuge = this.flatGround(9, 20, 6);
            }
            if (this.refuge != null && this.pearlTo(this.refuge)) return true;
        }
        if (sword >= 0 && this.held() != sword) this.slot(sword);
        // a cut that has begun is finished: every hit in between starts it all over again, and in the air it takes two seconds
        if (gap < 3.0 && !(FINISH > 0 && w.equals(this.cutting)) && this.me.method_7261(0.5F) > 0.85F) {
            this.watch(0.4, 0.9, 0);
            if (this.now > this.switchedAt && this.crosshair(3.0, 0.0) <= 3.0) {
                this.hit(this.foe);
                this.duels++;
            }
            return true;
        }
        class_243 c = new class_243(w.method_10263() + 0.5, w.method_10264() + 0.4, w.method_10260() + 0.5);
        this.look(this.me.method_36454(), this.eye().field_1351 > w.method_10264() + 1.0 ? 72.0 : 20.0, 1.2);
        if (this.me.method_6115()) this.mc.field_1761.method_2897(this.me);
        else if (this.now > this.switchedAt) {
            this.cutting = w;
            this.dig(w, class_2350.field_11036);
        }
        if (gap < 6.0) this.go(this.away(), false);
        return true;
    }

    // ------------------------------------------------------------------ a single arrow

    private int snipeSince = -1, snipeNext;

    /** One full shot at the right moment, never one after the other. */
    private boolean snipe(double gap) {
        if (SNIPE <= 0 || !this.shots.getValue()) return false;
        int slot = this.bar(CartBot::anyBow);
        int full = BOLDLY <= 0 || gap > 17.0 ? 20 : gap > 11.0 ? this.snipeFull : Math.min(this.snipeFull, 12);
        if (this.snipeSince < 0) {
            if (this.now < this.snipeNext || slot < 0 || !this.has(CartBot::arrow) || gap < 7.0 || gap > 30.0 || this.life() < 10.0 || this.me.method_6115() || !this.me.method_24828() || this.blocks() || !this.sees()) return false;
            boolean busy = this.eats() || this.webOn(this.foe) != null, off = !this.closing() && gap > 9.0, weak = this.foe.method_6032() < 9.0F;
            if (!busy && !off && !weak || this.closing() && gap < 10.0) return false;
            this.snipeSince = this.now;
            this.snipeFull = 11 + this.dice.nextInt(8);
        }
        int drawn = this.me.method_6115() && anyBow(this.me.method_6030()) ? this.me.method_6048() : 0;
        if (slot < 0 || gap < 4.8 || this.me.field_6235 == 9 || this.now - this.snipeSince > 40 || this.blocks() || !this.sees()) {
            this.snipeSince = -1;
            this.snipeNext = this.now + (int) ((50) * (MOODS <= 0 ? 1.0 : SNIPES[this.mood]));
            if (drawn > 0) this.cancel(); // puts it down without a shot
            return false;
        }
        this.doing = "Aiming the bow at " + this.name();
        this.slot(slot);
        this.use = this.now > this.switchedAt;
        if (drawn == 0 && this.use) this.mc.field_1761.method_2919(this.me, class_1268.field_5808);
        double[] a = this.arrowAim(this.pull(Math.max(drawn, full)));
        if (a == null) {
            this.watch(0.4, 0.9, 99);
            return true;
        }
        if (drawn > 7) this.look(a[0], a[1], 1.0);
        else this.watch(0.4, 0.9, 99);
        double way = this.yawTo(this.foe.method_73189()) + 90.0 * this.circling();
        if (this.safe(way, 1.6, 2)) this.go(way, false);
        if (drawn >= full && this.off(a[0], a[1]) < 1.3) {
            this.mc.field_1761.method_2897(this.me);
            this.use = false;
            this.sniped++;
            this.log(String.format(Locale.ROOT, "arrow at gap %.1f, flies %d ticks", gap, (int) a[2]));
            this.snipeSince = -1;
            this.snipeNext = this.now + (int) ((110 + this.dice.nextInt(130)) * (MOODS <= 0 ? 1.0 : SNIPES[this.mood]));
        }
        return true;
    }

    /** The view that brings a free arrow to where they will be: {yaw, pitch, ticks}. */
    private double[] arrowAim(double speed) {
        double[] best = null;
        double least = 0.7;
        int ticks = Math.max(1, (int) (this.gap() / speed));
        for (int round = 0; round < 2; round++) {
            class_243 at = this.later(Math.min(ticks, 14) + (int) FRONT);
            double ty = at.field_1351 + 1.1, far = Math.hypot(at.field_1352 - this.me.method_23317(), at.field_1350 - this.me.method_23321()), yaw = this.yawTo(at);
            best = null;
            least = 0.7;
            for (double pitch = -40.0; pitch <= 60.0; pitch += 0.4) {
                double c = Math.cos(Math.toRadians(pitch)) * speed, vy = -Math.sin(Math.toRadians(pitch)) * speed, x = 0.0, y = this.me.method_23320() - 0.1;
                for (int i = 1; i < 40; i++) {
                    if (x + c >= far) {
                        double miss = Math.abs(y + vy * (far - x) / c - ty);
                        if (miss < least) {
                            least = miss;
                            best = new double[]{yaw, pitch, i};
                        }
                        break;
                    }
                    x += c;
                    y += vy;
                    c *= 0.99;
                    vy = vy * 0.99 - 0.05;
                }
            }
            if (best == null) return null;
            ticks = (int) best[2];
        }
        return best;
    }

    // ------------------------------------------------------------------ their rail

    private final java.util.Map<class_2338, Integer> rails = new java.util.HashMap<>();
    private int cartsSeen = -1000;

    /** A rail that has just come down next to us is their next cart: a few steps away from it take most of the blast. */
    private boolean offTheirRail(double gap) {
        if (SAVE <= 0 || gap > 8.0) return false;
        class_2338 f = this.me.method_24515(), worst = null;
        double near = SURE > 0 && gap < 3.2 ? 1.7 : 2.5; // with them this close it would hit them just as hard
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = -2; y <= 1; y++) {
            class_2338 q = f.method_10069(x, y, z);
            if (!CartPlanner.isRailBlock(q)) {
                this.rails.remove(q);
                continue;
            }
            int age = this.now - this.rails.computeIfAbsent(q.method_10062(), k -> this.now);
            if (this.rail != null && q.equals(this.rail) || age < (SURE > 0 ? 1 : 2) || age > (SURE > 0 && this.shooter() ? 11 : 7)) continue;
            double d = this.blastOf(q).method_1022(this.me.method_73189());
            if (d < near) {
                near = d;
                worst = q;
            }
        }
        if (this.rails.size() > 200) this.rails.clear();
        if (worst == null) return false;
        double way = this.yawTo(this.blastOf(worst)) + 180.0;
        for (double a : new double[]{0.0, 40.0, -40.0, 80.0, -80.0}) if (this.safe(way + a, 2.5, 3)) {
            if (SURE > 0 && this.eating) this.eat(true); // the apple stays at the mouth
            else if (!this.me.method_6115()) this.take(FightBase::sword);
            this.watch(0.3, 0.8, 99);
            this.go(way + a, true);
            this.doing = "Stepping away from their rail";
            this.stepped++;
            return true;
        }
        return false;
    }

    /** How often a cart of theirs is broken with the sword although there is a way around it. */
    private static final double BREAKS = n("breaks", 0.12);
    private boolean breaks;
    private int pushed;
    private static final double TWIN = n("twin", 1);

    /** A block he has begun with is finished, also when a jump takes him off the ground meanwhile. */
    private static final double BEGUN = n("begun", 1);
    private static final double GUARDPACE = n("guardpace", 1.5);
    private class_2338 guarded, guardCell;
    private int guardAt = -100, guards;

    /** Their cart or rail is down and out of reach of the sword: a block right in front of it takes the blast. True while placing it. */
    private boolean guard(double gap) {
        if (!this.cover.getValue() || gap > 10.0 || !this.me.method_24828() && (BEGUN <= 0 || this.guardCell == null) || this.bar(CartBot::block) < 0 || this.webOn(this.me) != null) return false;
        if (this.clickedCarts > 0 && !this.steps.isEmpty()) return false; // our own is nearly there: it goes off first
        if (this.guardCell == null) {
            class_2338 f = this.me.method_24515(), rail = null;
            double most = 3.2;
            class_238 body = this.me.method_5829();
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) for (int y = -2; y <= 2; y++) {
                class_2338 q = f.method_10069(x, y, z);
                if (!CartPlanner.isRailBlock(q) || q.equals(this.rail) || q.equals(this.guarded) && this.now - this.guardAt < 60) continue;
                boolean cart = this.cartOn(q) != null;
                int age = this.now - this.rails.computeIfAbsent(q.method_10062(), k -> this.now);
                if (!cart && (age < 1 || age > 12)) continue;
                class_243 b = this.blastOf(q);
                if (BREAKS >= 1.0 && cart && near(this.eye(), CartPlanner.cartBox(q)) < 2.9) continue; // the sword is quicker
                double hurt = damage(this.me, b.method_1022(this.me.method_73189()), this.seen(b, body), 5.6);
                if (hurt > most) {
                    most = hurt;
                    rail = q.method_10062();
                }
            }
            if (rail == null) return false;
            class_243 b = this.blastOf(rail);
            double least = most * 0.55;
            class_2338 best = null;
            class_243 way = this.me.method_73189().method_1020(b);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0 || x * way.field_1352 + z * way.field_1350 <= 0.0) continue;
                class_2338 q = rail.method_10069(x, 0, z);
                class_238 w = new class_238(q);
                if (!this.inView(new class_243(q.method_10263() + 0.5, q.method_10264(), q.method_10260() + 0.5), 75.0) || !CartPlanner.free(q) || !CartPlanner.sturdyTop(q.method_10074()) || body.method_994(w) || this.foe.method_5829().method_994(w) || this.visible(q.method_10074(), q.method_10264(), this.eye()) == null) continue;
                double hurt = damage(this.me, b.method_1022(this.me.method_73189()), this.seen(b, body, w), 5.6);
                if (hurt < least) {
                    least = hurt;
                    best = q.method_10062();
                }
            }
            if (best == null) return false;
            this.guarded = rail;
            this.guardCell = best;
            this.guardAt = this.now;
        }
        if (this.now - this.guardAt > 10 || !CartPlanner.free(this.guardCell)) {
            this.guardCell = null;
            return false;
        }
        class_243 at = this.visible(this.guardCell.method_10074(), this.guardCell.method_10264(), this.eye());
        if (at == null) {
            this.guardCell = null;
            return false;
        }
        this.doing = "Blocking their cart";
        this.steps.clear();
        this.use = false;
        this.stopEating();
        this.take(CartBot::block);
        this.sweepGain = 12.0;
        this.sweepTop = 22.0;
        this.look(this.yawTo(at), this.pitchTo(at), GUARDPACE);
        this.sweepTop = 0.0;
        double back = this.yawTo(this.blastOf(this.guarded)) + 180.0;
        if (this.safe(back, 1.5, 2)) this.go(back, false);
        class_239 h = this.me.method_5745(4.5, 1.0F, false);
        if (this.now > this.switchedAt && block(this.me.method_6047()) && h instanceof class_3965 b && b.method_17783() == class_239.class_240.field_1332 && b.method_17777().equals(this.guardCell.method_10074()) && b.method_17780() == class_2350.field_11036) {
            CartPlanner.useOn(b);
            this.guards++;
            this.log("block in front of their cart after " + (this.now - this.guardAt));
            this.guardCell = null;
        }
        return true;
    }

    private class_2338 shelter;
    private int shelterAt = -100;

    /** A block between them and us before the apple. True while placing it. */
    private boolean shelter(double gap) {
        if (DUEL <= 0 || !this.cover.getValue() || !this.me.method_24828() || this.eating || gap < 3.5 || gap > 14.0 || this.bar(CartBot::block) < 0) return false;
        if (this.now - this.shelterAt > 60) {
            class_243 d = dir(this.yawTo(this.foe.method_73189()), 0.0);
            class_2338 q = class_2338.method_49637(this.me.method_23317() + d.field_1352 * 1.35, this.me.method_23318() + 0.1, this.me.method_23321() + d.field_1350 * 1.35);
            this.shelterAt = this.now;
            this.shelter = CartPlanner.free(q) && CartPlanner.sturdyTop(q.method_10074()) && !this.me.method_5829().method_994(new class_238(q)) ? q : null;
        }
        if (this.shelter == null || this.now - this.shelterAt > 9) return false;
        if (!CartPlanner.free(this.shelter)) {
            this.shelter = null;
            return false;
        }
        this.doing = "Taking cover";
        this.take(CartBot::block);
        this.look(new class_243(this.shelter.method_10263() + 0.5, this.shelter.method_10264(), this.shelter.method_10260() + 0.5));
        class_239 h = this.me.method_5745(4.5, 1.0F, false);
        if (this.now > this.switchedAt && block(this.me.method_6047()) && h instanceof class_3965 b && b.method_17783() == class_239.class_240.field_1332 && b.method_17777().equals(this.shelter.method_10074()) && b.method_17780() == class_2350.field_11036) {
            CartPlanner.useOn(b);
            this.shelters++;
            this.shelter = null;
        }
        return true;
    }

    private String name() {
        return this.foe.method_5477().getString();
    }

    private void approach(double gap, boolean ready) {
        this.doing = this.life() <= 9.0 ? "Keeping away from " + this.name() : "Closing in on " + this.name();
        double flat = this.flat();
        if (flat > 9.0 || !this.sees() && flat > 3.0) {
            class_243 gone = this.hidden();
            double yaw = this.yawTo(gone == null ? this.foe.method_73189() : gone);
            if (flat > 17.0 && this.sees() && this.life() > 14.0 && this.foe.method_24828() && this.now - this.pearlOut > 200) {
                class_243 d = this.me.method_73189().method_1020(this.foe.method_73189()).method_1029().method_1021(4.0);
                if (this.pearlTo(this.foe.method_73189().method_1031(d.field_1352, 0.0, d.field_1350))) {
                    if (this.pearledAt == this.now) this.pearlOut = this.now;
                    return;
                }
            }
            if (!this.me.method_6115() && apple(this.me.method_6047())) this.take(FightBase::sword); // the apple is eaten: nobody walks on with it in the hand
            this.lookAlong(yaw, 6.0);
            this.walkTo(this.foe.method_73189(), 3.0, !this.me.method_6115());
            if (this.run && flat > 12.0 && this.me.method_24828() && this.me.method_5624() && this.dice.nextInt(8) == 0 && this.free(yaw, 6.0)) this.jump = true;
            return;
        }
        this.watch(0.05, 0.6, 99);
        if (!this.me.method_6115() && !(DUEL <= 1 && ready && !this.bowKit && this.melee.getValue() && this.take(CartBot::loaded)) && (DUEL > 1 || !this.bowKit || gap > 7.5)) this.take(FightBase::sword);
        double keep = ready ? KEEP : 5.5, under = this.me.method_23318() - this.foe.method_23318();
        if (ready && under > 1.6 && this.foe.method_24828()) keep = 2.0; // up to the edge, the carts go down to them
        // a crater or a wall in between: around it, not against it
        if (flat > keep + 0.8 && !this.free(this.yawTo(this.foe.method_73189()), Math.min(flat - 1.0, 3.0))) this.walkTo(this.foe.method_73189(), keep, true);
        else this.hover(keep, true);
    }

    private class_243 fresh, ahead;
    private int snipeFull = 20;
    private int freshSince, freshNext;

    /** Craters everywhere and no place for a cart: takes the fight to flat ground, they follow anyway. */
    private boolean relocate(double gap) {
        if (this.fresh == null) {
            if (this.idle < (DUEL > 0 ? 140 : 18) || this.now < this.freshNext) return false;
            this.idle = 0;
            this.fresh = this.flatGround(7, 15, 20);
            this.freshSince = this.now;
            if (this.fresh == null) {
                this.freshNext = this.now + 40;
                return false;
            }
            this.moved++;
            this.log("moves the fight");
        }
        double far = Math.hypot(this.fresh.field_1352 - this.me.method_23317(), this.fresh.field_1350 - this.me.method_23321());
        if (far < 1.6 || this.now - this.freshSince > 70) {
            this.fresh = null;
            this.freshNext = this.now + 60;
            return false;
        }
        this.doing = "Moving to better ground";
        if (far > 7.0 && this.now - this.pearlOut > 240 && this.pearlTo(this.fresh)) {
            if (this.pearledAt == this.now) this.pearlOut = this.now;
            return true;
        }
        if (this.pearlFlies()) return true;
        double yaw = this.yawTo(this.fresh);
        this.lookAlong(yaw, 7.0);
        this.walkTo(this.fresh, 1.0, true);
        if (this.me.method_24828() && this.me.method_5624() && far > 4.0 && this.free(yaw, 4.0)) this.jump = true;
        return true;
    }

    private class_243 flatGround(int from, int to, int least) {
        double back = this.away();
        class_243 best = null;
        double most = -1.0e9;
        for (int a = 0; a < 360; a += 24) for (int far = from; far <= to; far += 2) {
            class_243 d = dir(back + a, 0.0);
            class_2338 p = class_2338.method_49637(this.me.method_23317() + d.field_1352 * far, this.me.method_23318() + 10.0, this.me.method_23321() + d.field_1350 * far);
            int down = 0;
            while (down < 16 && !WalkPath.stand(this.world, p.method_10087(down))) down++;
            if (down == 16) continue;
            class_2338 g = p.method_10087(down);
            int flat = 0;
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (CartPlanner.free(g.method_10069(x, 0, z)) && CartPlanner.sturdyTop(g.method_10069(x, -1, z))) flat++;
            if (flat < least) continue;
            double w = flat - far * 0.3 - Math.abs(a > 180 ? a - 360 : a) * 0.03 - (this.life() < 9.0 ? Math.abs(wrap(back + a - this.me.method_36454())) * 0.12 : 0.0); // no time: where he looks already
            if (w <= most) continue;
            most = w;
            best = new class_243(g.method_10263() + 0.5, g.method_10264(), g.method_10260() + 0.5);
        }
        return best;
    }

    /** They run at us. */
    private boolean closing() {
        class_243 d = this.me.method_73189().method_1020(this.foe.method_73189());
        double l = Math.max(0.1, Math.hypot(d.field_1352, d.field_1350));
        return (this.foeMove.field_1352 * d.field_1352 + this.foeMove.field_1350 * d.field_1350) / l > 0.12;
    }

    /** One hit with the sword, sprinting. */
    private boolean strike(double gap) {
        // a hand that has held something quick is ready at once: over to the sword and the hit in the same moment
        int sword = this.bar(FightBase::sword);
        if (sword < 0) return false;
        boolean quick = this.held() != sword && !sword(this.me.method_6047()) && this.now - this.switchedAt >= 5 && !this.me.method_6115();
        if (!quick && this.held() != sword) {
            if (this.now - this.switchedAt >= 5) this.slot(sword);
            else if (!sword(this.me.method_6047())) quick = true;
        }
        if (SURE > 0) this.doing = "Sword fight with " + this.name();
        this.watch(0.45, 0.9, this.armDue(gap));
        this.go(this.yawTo(this.foe.method_73189()), true);
        if (gap < 1.2) this.fwd = this.run = false;
        if (this.me.method_7261(0.5F) > 0.93F && (quick || this.now > this.switchedAt) && this.crosshair(3.0, 0.0) <= 3.0 && (this.me.method_5624() || gap < 1.6)) {
            if (quick) {
                this.slot(sword);
                this.swaps++;
            }
            this.hit(this.foe);
        }
        return true;
    }

    private void look(class_243 at, int none) {
        this.look(this.yawTo(at), this.pitchTo(at), 1.2);
    }

    /** Loads the crossbows. True while the hands are busy with it. */
    private boolean load() {
        if (this.bowKit && !this.mixed || !this.has(CartBot::arrow)) return false;
        boolean using = this.me.method_6115() && xbow(this.me.method_6030());
        if (using) {
            this.use = true;
            int full = 25 - 5 * level(this.me.method_6030(), "quick_charge");
            if (this.me.method_6048() >= full + 1) {
                this.use = false;
                this.mc.field_1761.method_2897(this.me);
                return false;
            }
            return true;
        }
        int slot = -1;
        for (int i = 0; i < 9; i++) if (xbow(this.item(i)) && !loaded(this.item(i))) slot = i;
        if (slot < 0) return false;
        // the second one is loaded only when there is time for it
        if (this.bar(CartBot::loaded) >= 0 && this.foe != null && this.gap() < (BAR != 0 ? 4.8 : 7.0)) return false;
        if (this.held() != slot) {
            this.slot(slot);
            return true;
        }
        this.mc.field_1761.method_2919(this.me, class_1268.field_5808);
        this.use = true;
        return true;
    }

    // ------------------------------------------------------------------ out of danger

    /** Their cart next to us: breaks it, or gets away from it. */
    /** They hold something that sets a cart off. */
    private boolean shooter() {
        class_1799 h = this.foe.method_6047();
        return xbow(h) || h.method_31574(class_1802.field_8102) || flint(h);
    }

    private class_1297 theirCart;
    private int theirShot = -100;

    /** Their next cart is on its way: rail, cart, fire or something to shoot is in the hand. */
    private boolean armed() {
        class_1799 h = this.foe.method_6047();
        return rail(h) || cart(h) || flint(h) || h.method_31574(class_1802.field_8102) || loaded(h);
    }

    /** The moments to go in with the sword: they have just used a cart, load, eat, or still fly from the last hit. Otherwise they only wait for us to come close. */
    private int bladeAt = -100, bladeFrom = -100, stayAt = -100;

    /** Going in or staying out is decided once and then kept for a moment. */
    private boolean opening(double gap) {
        if (SURE <= 0) return this.openingNow(gap);
        boolean runs = this.now - this.bladeAt <= 2, yes = this.openingNow(gap);
        if (runs && !yes) yes = this.now - this.bladeFrom < 14 && !this.armed() && gap < 6.0;
        if (!runs && yes && gap > 3.4) yes = this.now - this.stayAt > 10;
        if (yes) {
            if (!runs) this.bladeFrom = this.now;
            this.bladeAt = this.now;
        } else if (runs) this.stayAt = this.now;
        return yes;
    }

    private boolean openingNow(double gap) {
        if (DUEL < 3 || this.pure() || this.webOn(this.foe) != null || this.now - this.foePopAt < PRESSPOP && this.life() > 8.0) return true;
        if (MELEE > 0 && gap < 5.0 && this.now - this.lastShot < PAUSE && this.now - this.hurtAt > 6 && !this.armed()) return true; // between two carts the sword keeps them busy
        return gap < 3.3 || this.now - this.theirShot < WINDOW || this.now - this.lastShot < WINDOW - 6 || this.foe.method_6115() || this.now - this.hitAt < 26 && this.now - this.hurtAt > 12;
    }

    private boolean danger(double gap) {
        class_1297 worst = null;
        double most = 3.5;
        if (this.theirCart != null && this.theirCart.method_31481()) { // it went off: the next one takes them a moment
            this.theirShot = this.now;
            this.theirCart = null;
        }
        for (class_1297 e : this.world.method_18112()) {
            if (!(e instanceof class_1701 t) || t.method_31481()) continue;
            boolean own = this.rail != null && this.now - this.cartSince < 60 && t.method_73189().method_1022(this.blastOf(this.rail)) < 2.5;
            for (class_243 v : this.mine) if (v.method_1022(t.method_73189()) < 1.0 && !this.shooter()) own = true;
            if (!own && t.method_73189().method_1022(this.me.method_73189()) < 9.0) {
                this.theirCart = t;
                this.cartsSeen = this.now;
            }
            if (own || this.now < this.spared.getOrDefault(e.method_5628(), 0)) continue;
            double d = t.method_73189().method_1022(this.me.method_73189());
            if (d > 7.0) continue;
            double hurt = damage(this.me, d, this.seen(t.method_73189(), this.me.method_5829()), 6.5);
            if (hurt > most) {
                most = hurt;
                worst = t;
            }
        }
        if (worst == null) {
            this.threat = null;
            return false;
        }
        if (this.threat != worst) {
            this.threat = worst;
            this.threatSince = this.now;
            this.breaks = this.dice.nextDouble() < BREAKS || most >= this.life() - 0.5 && !totem(this.me.method_6079());
        }
        if (this.now - this.threatSince > 24) { // cannot be reached: lives with it
            this.spared.put(worst.method_5628(), this.now + 100);
            this.threat = null;
            return false;
        }
        if (this.now - this.threatSince < 2) return false; // nobody reacts at once
        this.stopEating();
        this.steps.clear();
        class_238 b = worst.method_5829();
        double far = near(this.eye(), b);
        boolean out = false;
        for (double a : new double[]{0.0, 45.0, -45.0, 90.0, -90.0}) out |= this.safe(this.yawTo(worst.method_73189()) + 180.0 + a, 3.0, 3);
        if (!this.breaks && out) {
            // no block fits: a sprint hit throws them out of reach of their own cart, otherwise he gets away from it
            this.doing = "Getting away from their cart";
            if (this.melee.getValue() && gap < 3.0 && this.now - this.hitAt > 11 && this.me.method_7261(0.5F) > 0.9F && this.inView(this.foe.method_73189(), 60.0) && this.strike(gap)) {
                if (this.hitAt == this.now) this.pushed++;
                return true;
            }
        } else this.doing = "Breaking their cart";
        if ((this.breaks || !out) && this.parry.getValue() && far < 3.0 && this.inView(worst.method_73189(), 95.0)) {
            if (this.me.method_6115()) this.mc.field_1761.method_2897(this.me);
            int blade = this.bar(FightBase::sword);
            boolean loaded = this.me.method_7261(0.5F) > 0.6F;
            if (SWAP <= 0 || !loaded) this.take(FightBase::sword);
            class_243 aim = this.aimAt(b, 0.3, 0.9);
            this.look(this.yawTo(aim), this.pitchTo(aim), 1.6);
            class_243 e = this.eye(), to = e.method_1019(dir(this.me.method_36454(), this.me.method_36455()).method_1021(3.0));
            if (b.method_992(e, to).isPresent() && !this.between(this.foe.method_5829(), e, b.method_992(e, to).get())) {
                if (blade >= 0 && this.held() != blade) this.slot(blade); // in the same moment: the arm is still loaded, one hit is enough
                this.hit(worst);
                this.parried++;
                this.log("breaks their cart");
            }
            return true;
        }
        class_243 c = worst.method_73189();
        double way = this.yawTo(c) + 180.0;
        for (double a : new double[]{0.0, 45.0, -45.0, 90.0, -90.0}) if (this.safe(way + a, 3.0, 3)) {
            this.go(way + a, true);
            break;
        }
        if (NECK > 0) this.watch(0.3, 0.9, 99); // behind him: nobody turns around for it, he gets away from it
        if (this.me.method_24828()) this.jump = true;
        return true;
    }

    private int fleeSince = -1, lowSince = -1, climbUp;

    /** Ticks this apple is already at the mouth. */
    private int bites() {
        return this.eating && this.me.method_6115() && apple(this.me.method_6030()) ? this.me.method_6048() : 0;
    }

    private double fleeGap;
    private class_243 refuge;
    private int refugeAt;

    private double sweepYaw, sweepPitch, sweepPace, sweepGain, sweepTop;
    private int sweepAt = -100;
    /** The most the camera should turn in one tick of a sweep. */
    private static final double SWEEPMOST = 23.0;

    /** A wide look like a hand does it: slow start, even middle, slow end, never more than the top pace in one tick. The way is planned from where the view was at the start. */
    private void sweep(double yaw, double pitch) {
        if (this.now - this.sweepAt > 1) {
            this.sweepYaw = this.me.method_36454();
            this.sweepPitch = this.me.method_36455();
            this.sweepPace = 0.0;
        }
        if (this.now != this.sweepAt) {
            double dy = wrap(yaw - this.sweepYaw), dp = Math.max(-90.0, Math.min(90.0, pitch)) - this.sweepPitch, left = Math.hypot(dy * Math.max(0.35, Math.cos(Math.toRadians(this.sweepPitch))), dp);
            // the camera runs one step ahead of the plan: if it is still behind, the plan waits for it, or it would catch up in one jerk
            double lead = left < 0.01 ? 0.0 : (wrap(this.sweepYaw - this.me.method_36454()) * Math.cos(Math.toRadians(this.sweepPitch)) * dy * Math.cos(Math.toRadians(this.sweepPitch)) + (this.sweepPitch - this.me.method_36455()) * dp) / left;
            double room = Math.max(1.0, (SWEEPMOST - lead) * 0.5);
            this.sweepPace = Math.min(Math.min(left, room), Math.min(Math.min(this.sweepPace + this.sweepGain, this.sweepTop), left * 0.5 + 2.0));
            double part = left < 0.01 ? 1.0 : this.sweepPace / left;
            this.sweepYaw += dy * part;
            this.sweepPitch += dp * part;
        }
        this.sweepAt = this.now;
        super.look(this.sweepYaw, this.sweepPitch, 1.0);
    }

    @Override
    void look(double yaw, double pitch, double faster) {
        if (this.sweepTop > 0.0) this.sweep(yaw, pitch);
        else super.look(yaw, pitch, faster);
    }

    /** The pearl leaves the hand only when the view has arrived, and the view gets there without a jerk. */
    @Override
    boolean pearlTo(class_243 to) {
        this.sweepGain = 7.0;
        this.sweepTop = 20.0;
        try {
            return super.pearlTo(to);
        } finally {
            this.sweepTop = 0.0;
        }
    }

    private class_243 climbTo;

    /** The edge to pearl to: rather one he nearly looks at than the one exactly behind him. */
    private class_243 climbSpot() {
        double way = this.away(), least = 1.0e9;
        class_243 best = null;
        for (double a = 0.0; a < 360.0; a += 30.0) {
            double cost = Math.abs(wrap(way + a - this.me.method_36454())) + (Math.abs(wrap(a)) > 90.0 && this.life() > 8.0 ? 70.0 : 0.0);
            if (cost >= least) continue;
            class_243 d = dir(way + a, 0.0);
            class_2338 p = class_2338.method_49637(this.me.method_23317() + d.field_1352 * 9.0, this.foe.method_23318() + 2.0, this.me.method_23321() + d.field_1350 * 9.0);
            for (int i = 0; i < 4; i++) if (WalkPath.stand(this.world, p.method_10087(i))) {
                class_243 v = new class_243(p.method_10263() + 0.5, p.method_10264() - i, p.method_10260() + 0.5);
                if (this.pearlAim(v) == null) break;
                least = cost;
                best = v;
                break;
            }
        }
        return best;
    }

    private double climbFeet, climbLook;
    private int climbSeen = -100;

    /** Out of a crater, when they stand on the edge above us. */
    private boolean climb() {
        // measured from where he jumped off: his own jump must not end it, or he looks down and up again without a block
        if (this.me.method_24828() || !this.climbing || Math.abs(this.me.method_23318() - this.climbFeet) > 1.4) this.climbFeet = this.me.method_23318();
        double up = this.foe.method_23318() - this.climbFeet;
        if (up < 1.5 || !this.me.method_24828() && this.lowSince < 0 || this.deep(class_2338.method_49637(this.me.method_23317(), this.climbFeet + 0.01, this.me.method_23321())) == 0 && up < 2.5) {
            this.lowSince = -1;
            this.climbing = false;
            return false;
        }
        if (this.lowSince < 0) this.lowSince = this.now;
        int t = this.now - this.lowSince;
        if (t < 15) return false;
        if (this.climbing && this.now - this.climbSeen > 2 && this.climbSeen > this.lowSince) { // a cart came in between: not straight back to the ground with the eyes, a moment for the fight first
            this.climbing = false;
            this.lowSince = this.now - 2;
            return false;
        }
        // they are already on the way down to us: no block for one tick and straight back to the sword
        if (FINISH > 0 && t >= 15 && !this.climbing && this.later(6).field_1351 - this.me.method_23318() < 1.5) return false;
        boolean starts = !this.climbing;
        this.climbing = true;
        this.doing = "Climbing out";
        if (SURE > 0 && starts) this.climbUp = this.now; // one way out: first the pearl, and if that finds no place, blocks until he is up
        if (SURE > 0 ? this.climbUp > 0 && this.now - this.climbUp < 24 : t % 40 < 25) {
            if (starts || this.climbTo == null) this.climbTo = this.climbSpot(); // one spot, kept while the view turns there
            if (this.climbTo != null && this.pearlTo(this.climbTo)) return true;
        }
        this.climbTo = null;
        this.climbUp = 0;
        int s = this.bar(CartBot::block);
        if (s < 0) return false;
        this.slot(s);
        // the eyes wander down in about eight ticks instead of dropping in two
        if (starts || this.now - this.climbSeen > 2) this.climbLook = this.me.method_36455();
        this.climbSeen = this.now;
        this.climbLook = Math.min(84.0, this.climbLook + 10.0);
        this.look(this.me.method_36454(), this.climbLook, 1.0);
        if (this.me.method_24828()) this.jump = this.me.method_36455() > 45.0F; // first the eyes, then the feet: no jerk down in the middle of the jump
        else if (this.me.method_18798().field_1351 < 0.12) {
            class_239 h = this.me.method_5745(4.5, 1.0F, false);
            if (h instanceof class_3965 b && b.method_17783() == class_239.class_240.field_1332 && b.method_17780() == class_2350.field_11036 && b.method_17777().method_10264() + 1.0 <= this.me.method_23318() - 0.98) CartPlanner.useOn(b);
        }
        return true;
    }

    private boolean escape(double gap) {
        boolean popped = this.now - this.poppedAt < 50, low = this.life() < 7.5;
        if (this.running()) { // turned around: runs on, and eats on the way
            boolean eats = (this.eating || this.life() < 14.0 || popped) && this.eat(true);
            this.doing = eats ? "Eating" : "Getting away";
            this.runOn(this.away(), 4.0);
            return true;
        }
        if (!popped && !low || gap > 11.0) {
            this.fleeSince = -1;
            return false;
        }
        if (this.fleeSince < 0) {
            this.fleeSince = this.now;
            this.fleeGap = gap;
        }
        if (this.now - this.fleeSince > 25 && gap < this.fleeGap + 3.0) { // they stay on us: eats in between the hits, and fights on
            if (this.now - this.fleeSince > 240) this.fleeSince = -1;
            if ((this.eating || this.life() < 9.0) && this.eat(true)) {
                this.doing = "Eating";
                this.watch(0.3, 0.9, 99);
                double back = this.away();
                if (this.safe(back, 1.5, 3)) this.go(back, false);
                return true;
            }
            return false;
        }
        if (SURE > 0 && this.bites() > 6 && this.eat(true)) { // begun is begun: the apple is finished on the way out
            this.doing = "Eating";
            this.watch(0.3, 0.9, 99);
            double back = this.away();
            if (this.safe(back, 1.5, 3)) this.go(back, false);
            return true;
        }
        if (this.closing() && gap < 4.2 && this.trap(gap)) return true;
        this.doing = "Getting away";
        double way = this.away();
        if (this.now - this.pearledAt >= 25 && !this.pearlFlies()) {
            if (this.refuge == null || this.now - this.refugeAt > 12 && this.now - this.sweepAt > 1) {
                this.refugeAt = this.now;
                this.refuge = this.flatGround(17, 25, 6);
                if (this.refuge == null) this.refuge = this.flatGround(9, 16, 6);
            }
            if (this.refuge != null && this.pearlTo(this.refuge)) return true;
        }
        if (gap > 7.0 && this.life() > 5.0 || SURE > 0 && gap > 6.0) return false;
        if (NECK > 0) {
            this.leave(way, 4.0, gap);
            if (!this.runs() && (this.eating || this.life() < 9.0) && this.eat(true)) this.doing = "Eating";
            return gap < 6.0;
        }
        this.look(way, 4.0, SURE > 0 ? 1.4 : FAST);
        this.go(way, true);
        if (this.me.method_24828() && this.me.method_5624()) this.jump = true;
        return gap < 6.0;
    }

    // ------------------------------------------------------------------ supplies

    private int stock, stockAt, stockNext, leaveSince = -100;
    private class_243 leaveTo;
    private class_2338 box;

    /** The box is still standing where we had to leave it. */
    private boolean backToBox(double gap) {
        if (this.box == null || !(this.world.method_8320(this.box).method_26204() instanceof class_2480)) return false;
        class_243 at = new class_243(this.box.method_10263() + 0.5, this.box.method_10264(), this.box.method_10260() + 0.5);
        double own = at.method_1022(this.me.method_73189()), theirs = this.foe == null ? 99.0 : at.method_1022(this.foe.method_73189());
        if (own > 40.0 || theirs < own + 2.0 && theirs < 9.0 || gap < 5.0) return false;
        if (own < 3.0) {
            this.stock = 2;
            this.stockAt = this.now;
            return true;
        }
        this.leaveSince = this.now; // looks again next tick
        this.leaveTo = null;
        this.doing = "Going back to the shulker box";
        double way = this.yawTo(at);
        this.look(way, 6.0);
        if (own > 14.0 && this.pearlTo(at)) return true;
        this.walkTo(at, 2.0, true);
        return true;
    }

    private static final double REGEAR = n("regear", 1);
    private int boxTries;

    /** Room for a box and its lid, and well clear of everybody who stands or runs there. */
    private boolean boxFits(class_2338 q) {
        if (!CartPlanner.free(q) || !WalkPath.open(this.world, q.method_10084()) || !CartPlanner.sturdyTop(q.method_10074())) return false;
        class_238 w = new class_238(q).method_1009(0.35, 0.0, 0.35);
        class_243 v = this.me.method_18798();
        class_238 b = this.me.method_5829();
        if (b.method_994(w) || b.method_989(v.field_1352 * 4.0, 0.0, v.field_1350 * 4.0).method_994(w)) return false;
        return this.foe == null || !this.foe.method_5829().method_994(w);
    }

    /** A step or two in front of him, where he looks anyway. */
    private class_2338 boxSpot() {
        class_2338 f = this.me.method_24515(), best = null;
        double least = 1.0e9;
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = -1; y <= 1; y++) {
            class_2338 q = f.method_10069(x, y, z);
            class_243 c = new class_243(q.method_10263() + 0.5, q.method_10264(), q.method_10260() + 0.5);
            double far = Math.hypot(c.field_1352 - this.me.method_23317(), c.field_1350 - this.me.method_23321());
            if (far < 1.6 || far > 3.2 || !this.boxFits(q) || this.visible(q.method_10074(), q.method_10264(), this.eye(), class_3959.class_3960.field_17559) == null) continue;
            double cost = Math.abs(wrap(this.yawTo(c) - this.me.method_36454())) / 20.0 + Math.abs(far - 2.2) * 2.0 + Math.abs(y) * 1.5;
            if (cost >= least) continue;
            least = cost;
            best = q.method_10062();
        }
        return best;
    }

    /** Shulker box down, carts out, and the box comes along again when there is time. */
    private boolean restock(double gap) {
        if (this.stock == 0) {
            boolean leaving = this.now - this.leaveSince < 70;
            if (this.behind()) return false; // the box would close your screen
            if (!this.shulkers.getValue() || !leaving && this.now % 10 != 0 || this.bagBusy() || this.now < this.stockNext) return false;
            if (this.amount(CartBot::cart) > (gap > 12.0 ? 6 : 1)) return false;
            int from = this.find(this::supply);
            if (from < 0) return this.backToBox(gap);
            if (from > 8) {
                boolean[] keep = this.kept();
                int to = 8;
                for (int i = 0; i < 9; i++) if (!keep[i]) to = i;
                this.move(from, to, false);
                return true;
            }
            if (gap < 9.0) {
                // first away from them: with a pearl, as far as the ground allows
                if (!leaving || this.leaveTo == null) {
                    this.leaveSince = this.now;
                    this.leaveTo = this.flatGround(15, 25, 9);
                    if (this.leaveTo == null) this.leaveTo = this.flatGround(9, 15, 9);
                    if (this.leaveTo != null) this.log("leaves to restock");
                }
                if (this.leaveTo == null) {
                    this.stockNext = this.now + 60;
                    return false;
                }
                this.doing = "Getting away to restock";
                if (this.pearlTo(this.leaveTo) || this.pearlFlies()) return true;
                double way = this.yawTo(this.leaveTo);
                if (gap < 3.0 && this.now - this.pearledAt > 25 && this.now - this.leaveSince > 30) return false; // no pearl: keeps fighting meanwhile
                this.look(way, 5.0);
                this.walkTo(this.leaveTo, 1.0, true);
                if (this.me.method_24828() && this.me.method_5624() && this.free(way, 4.0)) this.jump = true;
                return true;
            }
            this.leaveSince = -100;
            this.boxTries = 0;
            this.stock = 1;
            this.stockAt = this.now;
            this.box = null;
        }
        this.doing = "Restocking from a shulker box";
        int waited = this.now - this.stockAt;
        if (gap < 3.3 && this.stock < 2 || this.stock < 4 && gap < 4.0 && this.life() < 8.0 || this.stock == 3 && gap < 3.5 && this.count(CartBot::cart, 36) >= 6 || waited > 160 || this.stock == 4 && gap < 7.0) {
            if (this.mc.field_1755 instanceof net.minecraft.class_495) this.me.method_7346();
            this.log("stops restocking at " + this.stock);
            this.stock = 0;
            this.stockNext = this.now + 40;
            return false;
        }
        // thrown or pearled away from it: he goes on with the fight, and comes back when there is time
        if (REGEAR > 0 && this.stock > 1 && this.box != null && class_243.method_24953(this.box).method_1022(this.eye()) > 6.0) {
            if (this.mc.field_1755 instanceof net.minecraft.class_495) this.me.method_7346();
            this.log("away from the box at " + this.stock);
            this.stock = 0;
            this.stockNext = this.now + 20;
            return false;
        }
        switch (this.stock) {
            case 1 -> {
                int s = this.bar(this::supply);
                if (s < 0) {
                    this.stock = 0;
                    return false;
                }
                this.slot(s);
                if (this.box == null || !this.boxFits(this.box)) this.box = this.boxSpot();
                if (this.box == null) {
                    this.stock = 0;
                    this.stockNext = this.now + 30;
                    return false;
                }
                class_243 aim = this.visible(this.box.method_10074(), this.box.method_10264(), this.eye(), class_3959.class_3960.field_17559);
                if (aim == null) aim = new class_243(this.box.method_10263() + 0.5, this.box.method_10264(), this.box.method_10260() + 0.5);
                this.look(aim);
                // stands still first: a box in front of running feet ends up right inside them
                if (!this.me.method_24828() || this.me.method_18798().method_37267() > 0.06 || this.now <= this.switchedAt || !this.supply(this.me.method_6047())) return true;
                class_239 h = this.me.method_5745(4.5, 1.0F, false);
                if (h instanceof class_3965 b && b.method_17783() == class_239.class_240.field_1332 && b.method_17777().equals(this.box.method_10074()) && b.method_17780() == class_2350.field_11036) {
                    CartPlanner.useOn(b);
                    this.stock = 2;
                    this.stockAt = this.now;
                    this.log(String.format(Locale.ROOT, "shulker box down, %.1f from him", Math.hypot(this.box.method_10263() + 0.5 - this.me.method_23317(), this.box.method_10260() + 0.5 - this.me.method_23321())));
                }
            }
            case 2 -> {
                if (this.mc.field_1755 instanceof net.minecraft.class_495) {
                    this.stock = 3;
                    this.stockAt = this.now;
                    return true;
                }
                this.look(new class_243(this.box.method_10263() + 0.5, this.box.method_10264() + 0.6, this.box.method_10260() + 0.5));
                class_239 h = this.me.method_5745(4.5, 1.0F, false);
                if (waited > 0 && waited % 6 == 2 && h instanceof class_3965 b && b.method_17777().equals(this.box)) {
                    if (this.mc.field_1761.method_2896(this.me, class_1268.field_5808, b).method_23665()) this.me.method_6104(class_1268.field_5808);
                }
                boolean lies = this.world.method_8320(this.box).method_26204() instanceof class_2480;
                if (waited > 8 && !lies) { // the server did not take it: another spot
                    this.log("the box is not there, another spot");
                    this.box = null;
                    this.stock = ++this.boxTries > 3 ? 0 : 1;
                    this.stockAt = this.now;
                    if (this.stock == 0) this.stockNext = this.now + 80;
                } else if (waited > 40) this.stock = 0;
            }
            case 3 -> {
                if (!(this.mc.field_1755 instanceof net.minecraft.class_495)) {
                    this.stock = 4;
                    this.stockAt = this.now;
                    return true;
                }
                if (waited < 2) return true;
                int pick = -1, free = 0;
                for (int i = 0; i < 36; i++) if (this.item(i).method_7960()) free++;
                for (int i = 0; i < 27 && pick < 0; i++) {
                    class_1799 s = this.me.field_7512.method_7611(i).method_7677();
                    if (s.method_7960()) continue;
                    if (cart(s) && free > 2 || totem(s) && free > 1 && this.amount(FightBase::totem) < 6 || rail(s) && this.amount(CartBot::rail) < 24 && free > 0 || arrow(s) && this.amount(CartBot::arrow) < 24 && free > 0
                        || apple(s) && this.amount(FightBase::apple) < 12 && free > 0 || pearl(s) && this.amount(FightBase::pearl) < 6 && free > 0) pick = i;
                }
                if (pick >= 0) this.click(pick, 0, class_1713.field_7794);
                else {
                    this.me.method_7346();
                    this.restocks++;
                    this.log("restocked: " + this.amount(CartBot::cart) + " carts");
                    this.stock = 4;
                    this.stockAt = this.now;
                }
            }
            default -> {
                class_2680 st = this.world.method_8320(this.box);
                boolean there = st.method_26204() instanceof class_2480;
                if (!there) { // picks it up
                    class_1297 drop = null;
                    for (class_1297 e : this.world.method_18112()) if (e instanceof net.minecraft.class_1542 i && id(i.method_6983()).endsWith("shulker_box") && e.method_5739(this.me) < 5.0F) drop = e;
                    if (drop == null || waited > 100) {
                        this.stock = 0;
                        return false;
                    }
                    this.look(drop.method_73189());
                    this.walkTo(drop.method_73189(), 0.3, false);
                    return true;
                }
                int tool = this.bar(s -> id(s).endsWith("_pickaxe"));
                if (tool >= 0) this.slot(tool);
                this.look(new class_243(this.box.method_10263() + 0.5, this.box.method_10264() + 0.6, this.box.method_10260() + 0.5));
                class_239 h = this.me.method_5745(4.5, 1.0F, false);
                if (h instanceof class_3965 b && b.method_17777().equals(this.box)) {
                    this.dig(this.box, b.method_17780());
                }
            }
        }
        return true;
    }

    @Override
    String testState() {
        return String.format(Locale.ROOT, "duel hits %d crits %d webs %d cut %d arrows %d sets %d stepped %d shelters %d swaps %d peeks %d guards %d again %d moved %d carts %d (covered %d) xbow shots %d bow shots %d double %d parried %d restocked %d kits %d late %s", this.duels, this.crits, this.trapped, this.cut, this.sniped, this.sets, this.stepped, this.shelters, this.swaps, this.peeks, this.guards, this.again, this.moved, this.carts, this.covered, this.blown, this.bows, this.doubled, this.parried, this.restocks, this.kits, this.late);
    }
}
