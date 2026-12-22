package hook.feature;

import hook.event.EventListener;
import hook.event.events.TickEvent;
import hook.manager.Friends;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.NumberSetting;
import hook.utils.BlockUtil;
import hook.utils.EncryptedString;
import hook.utils.InventoryUtil;
import net.minecraft.class_1657;
import net.minecraft.class_1802;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_2561;
import net.minecraft.class_2680;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_304;
import net.minecraft.class_3959;
import net.minecraft.class_3965;
import net.minecraft.class_746;

/**
 * Press the hotbar key of your cobwebs: one web goes on the ground at the enemy's feet (a little ahead of a moving
 * one), then the item you held comes back. Only spots in normal reach that you can see are used, and only on a solid
 * block, never in the air. Runs before vanilla uses the key press.
 */
public final class AutoWebModule extends Module {
    private final NumberSetting predict = new NumberSetting(EncryptedString.of("Prediction"), -1.0, 10.0, -1.0, 1.0).getValue(EncryptedString.of("Ticks ahead of a moving enemy. -1 = auto (from their speed and your ping), 0 = exactly at their feet"));
    private final NumberSetting angle = new NumberSetting(EncryptedString.of("Aim Angle"), 10.0, 180.0, 60.0, 5.0).getValue(EncryptedString.of("How far from your crosshair the enemy may be, in degrees"));
    private final NumberSetting back = new NumberSetting(EncryptedString.of("Switch Back Delay"), 0.0, 10.0, 1.0, 1.0).getValue(EncryptedString.of("Ticks before your previous item comes back"));
    private final BooleanSetting ignoreFriends = Friends.setting(true, "Never webs players on your friends list");
    private final BooleanSetting flick = new BooleanSetting(EncryptedString.of("Flick"), true).setDescription(EncryptedString.of("Your camera quickly turns to the web spot like a hand would, places, and turns back"));
    private final BooleanSetting messages = new BooleanSetting(EncryptedString.of("Messages"), true).setDescription(EncryptedString.of("Tells you above the hotbar why no web was placed"));

    /** A key press keeps trying this many ticks for a good spot, so a moment too early still works. */
    private static final int TRY_TICKS = 6;

    private final java.util.Map<Integer, double[]> speed = new java.util.HashMap<>();
    private int lastAge = -1;
    private int tryTicks;
    private int webSlot = -1;
    private String why;
    private int returnSlot = -1;
    private int ticks;
    /** A flick in progress: the spot to web and the view to go back to. */
    private final CartHuman.Turner turner = new CartHuman.Turner();
    private int flickTicks;
    private class_3965 flickSpot;
    private float flickYaw, flickPitch;
    private int flickSelected;

    public AutoWebModule() {
        super(EncryptedString.of("Auto Web"), EncryptedString.of("Press your cobweb's hotbar key: webs the enemy's feet, then swaps back"), -1, Category.COMBAT);
        this.addSettings(this.ignoreFriends, this.predict, this.flick, this.angle, this.back, this.messages);
        this.moreSettings(this.angle, this.back, this.messages);
    }

    @Override
    public void onDisable() {
        this.flickSpot = null;
        this.turner.stop();
        this.restore();
        this.tryTicks = 0;
        this.speed.clear();
        super.onDisable();
    }

    @EventListener
    public void onTick(TickEvent event) {
        class_746 p = this.mc.field_1724;
        if (p == null || this.mc.field_1687 == null || this.mc.field_1761 == null) {
            this.returnSlot = -1;
            this.tryTicks = 0;
            this.flickSpot = null;
            this.turner.stop();
            this.speed.clear();
            return;
        }
        // the tick event comes twice per game tick: timers count once, the key is read both times (before vanilla takes it)
        boolean fresh = p.field_6012 != this.lastAge;
        this.lastAge = p.field_6012;
        if (fresh) this.track(p);
        if (this.flickSpot != null) {
            if (!fresh) return;
            this.turner.tickFallback(p);
            // the enemy ran on while the view turned: go for the better spot
            class_3965 better = this.plan(p);
            if (better != null && !better.method_17777().equals(this.flickSpot.method_17777())) this.flickSpot = better;
            float[] to = this.view(p, this.flickSpot);
            this.turner.retarget(to[0], to[1]);
            double left = this.turner.dist(p);
            if (left > 1.0 && ++this.flickTicks < 10) return;
            if (left < 6.0 && p.method_31548().method_5438(this.webSlot).method_7909() == class_1802.field_8786 && p.method_5805()) this.place(this.flickSpot, this.flickSelected);
            this.flickSpot = null;
            // and back, unless you move the mouse yourself
            this.flickTicks = 0;
            this.turner.aim(p, this.flickYaw, this.flickPitch, 130.0, true);
            return;
        }
        if (fresh && this.turner.active()) {
            this.turner.tickFallback(p);
            if (++this.flickTicks > 12 || this.turner.dist(p) < 0.05) this.turner.stop();
        }
        if (fresh && this.returnSlot >= 0 && --this.ticks <= 0) this.restore();
        if (this.returnSlot >= 0 || this.mc.field_1755 != null || p.method_7325() || !p.method_5805()) {
            this.tryTicks = 0;
            return;
        }
        int selected = p.method_31548().method_67532();
        class_304[] keys = this.mc.field_1690.field_1852;
        for (int slot = 0; slot < 9; slot++) {
            if (p.method_31548().method_5438(slot).method_7909() != class_1802.field_8786 || !keys[slot].method_1436()) continue;
            while (keys[slot].method_1436()) {
                // several presses in one tick are one web
            }
            this.webSlot = slot;
            this.tryTicks = TRY_TICKS;
            break;
        }
        if (this.tryTicks <= 0) return;
        if (p.method_31548().method_5438(this.webSlot).method_7909() != class_1802.field_8786) {
            this.tryTicks = 0;
            return;
        }
        // the spot first, the swap second: the hand only changes when a web is really placed
        class_3965 spot = this.plan(p);
        if (spot == null) {
            if (fresh && --this.tryTicks == 0) {
                // nothing to web: the key just selects the cobweb like always
                InventoryUtil.swap(this.webSlot);
                if (this.messages.getValue()) p.method_7353(class_2561.method_43470("§7Auto Web: " + this.why), true);
            }
            return;
        }
        this.tryTicks = 0;
        if (this.flick.getValue()) {
            // turn to the spot at the speed of a hand, place once the crosshair is there
            this.flickSpot = spot;
            this.flickYaw = p.method_36454();
            this.flickPitch = p.method_36455();
            this.flickSelected = selected;
            this.flickTicks = 0;
            float[] to = this.view(p, spot);
            this.turner.aim(p, to[0], to[1], 130.0, false);
            return;
        }
        this.place(spot, selected);
    }

    /** The view from here to where the web is clicked. */
    private float[] view(class_746 p, class_3965 spot) {
        class_243 d = spot.method_17784().method_1020(p.method_33571());
        double h = Math.sqrt(d.field_1352 * d.field_1352 + d.field_1350 * d.field_1350);
        return new float[]{(float) Math.toDegrees(Math.atan2(d.field_1350, d.field_1352)) - 90.0f, (float) -Math.toDegrees(Math.atan2(d.field_1351, h))};
    }

    @EventListener
    public void onFrame(hook.event.events.Render3DEvent event) {
        if (this.turner.active() && this.mc.field_1724 != null) this.turner.frame(this.mc.field_1724);
    }

    private void place(class_3965 spot, int selected) {
        InventoryUtil.swap(this.webSlot);
        BlockUtil.interactWithBlock(spot, true);
        if (this.webSlot == selected) return;
        this.returnSlot = selected;
        this.ticks = this.back.getIntValue();
        if (this.ticks == 0) this.restore();
    }

    /** Averages every player's movement over the last ticks, so one jittery tick does not throw the prediction off. */
    private void track(class_746 p) {
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (class_1657 e : this.mc.field_1687.method_18456()) {
            if (e == p || p.method_5739(e) > 16.0f) continue;
            seen.add(e.method_5628());
            double x = e.method_23317(), z = e.method_23321();
            // average x / z movement per tick, then the position of the last tick
            double[] v = this.speed.get(e.method_5628());
            if (v == null) {
                this.speed.put(e.method_5628(), new double[]{0.0, 0.0, x, z});
                continue;
            }
            double dx = x - v[2], dz = z - v[3];
            v[2] = x;
            v[3] = z;
            // a teleport or an ender pearl is not running speed
            if (dx * dx + dz * dz > 4.0) dx = dz = 0.0;
            // a sudden turn is taken over fast, small jitter is smoothed out
            double turn = (dx - v[0]) * (dx - v[0]) + (dz - v[1]) * (dz - v[1]);
            double k = turn > 0.01 ? 0.75 : 0.45;
            v[0] += (dx - v[0]) * k;
            v[1] += (dz - v[1]) * k;
        }
        this.speed.keySet().retainAll(seen);
    }

    private void restore() {
        if (this.mc.field_1724 != null && this.returnSlot >= 0) InventoryUtil.swap(this.returnSlot);
        this.returnSlot = -1;
    }

    private class_3965 plan(class_746 p) {
        class_243 eye = p.method_33571();
        class_243 look = p.method_5828(1.0f);
        class_1657 best = null;
        double bestAngle = this.angle.getValue();
        for (class_1657 e : this.mc.field_1687.method_18456()) {
            if (e == p || !e.method_5805() || e.method_7325() || e.method_68878() || p.method_5739(e) > 6.0f || Friends.skip(this.ignoreFriends, e)) continue;
            class_243 to = new class_243(e.method_23317() - eye.field_1352, e.method_23318() + e.method_17682() * 0.5 - eye.field_1351, e.method_23321() - eye.field_1350);
            double len = to.method_1033();
            double a = len < 0.01 ? 0.0 : Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, to.method_1026(look) / len))));
            if (a > bestAngle) continue;
            bestAngle = a;
            best = e;
        }
        if (best == null) return this.fail("no enemy in reach");
        // where they will be: their averaged movement, carried on; shorter lead when that spot is no good
        double[] v = this.speed.getOrDefault(best.method_5628(), new double[4]);
        double vx = v[0], vz = v[1];
        int lead = this.predict.getIntValue();
        if (lead < 0) {
            // auto: your ping both ways plus the tick until the server places it, longer for a fast enemy
            net.minecraft.class_640 me = this.mc.method_1562() == null ? null : this.mc.method_1562().method_2871(p.method_5667());
            int ping = me == null ? 50 : Math.max(0, me.method_2959());
            lead = Math.min(10, 1 + Math.round(ping / 50.0f));
            if (vx * vx + vz * vz < 0.0004) lead = 0;
        }
        // walk the path tick by tick: a wall stops them, so the web never lands behind it
        // the enemy you are fighting just got hit: your knockback throws them away from you, slowing down like on the ground
        double kx = 0.0, kz = 0.0;
        if (best.field_6235 >= 6 && (this.mc.field_1692 == best || p.method_5739(best) <= 4.0f)) {
            double ax = best.method_23317() - p.method_23317(), az = best.method_23321() - p.method_23321();
            double len = Math.max(0.01, Math.sqrt(ax * ax + az * az));
            double push = p.method_5624() ? 0.75 : 0.4;
            // part of the knockback is already in their measured speed
            kx = ax / len * push * (best.field_6235 / 10.0) - vx * 0.5;
            kz = az / len * push * (best.field_6235 / 10.0) - vz * 0.5;
            if (lead < 2) lead = Math.max(lead, 2);
        }
        double[] px = new double[lead + 1], pz = new double[lead + 1];
        double cx = best.method_23317(), cz = best.method_23321(), fy = best.method_23318() + 0.2;
        boolean wall = this.atWall(cx, fy, cz);
        px[0] = cx; pz[0] = cz;
        for (int t = 1; t <= lead; t++) {
            double nx = cx + vx + kx, nz = cz + vz + kz;
            kx *= 0.6;
            kz *= 0.6;
            if (!this.free(nx, fy, cz)) { vx = 0.0; kx = 0.0; wall = true; } else cx = nx;
            if (!this.free(cx, fy, nz)) { vz = 0.0; kz = 0.0; wall = true; } else cz = nz;
            px[t] = cx; pz[t] = cz;
        }
        // flying into a wall or standing at one: a head web holds them in place, it hangs on the wall at head height
        if (wall) {
            class_3965 head = this.headWeb(p, eye, px[lead], fy, pz[lead]);
            if (head == null && lead > 0) head = this.headWeb(p, eye, best.method_23317(), fy, best.method_23321());
            if (head != null) return head;
        }
        boolean webbed = false;
        for (int t = lead; t >= 0; t--) {
            class_2338 feet = class_2338.method_49637(px[t], fy, pz[t]);
            // a jumping enemy: the web still goes on the ground, at most 2 blocks below
            for (int down = 0; down <= 2; down++) {
                class_2338 cell = feet.method_10087(down);
                class_2680 state = this.mc.field_1687.method_8320(cell);
                if (state.method_27852(net.minecraft.class_2246.field_10343)) {
                    webbed = true;
                    break;
                }
                if (!state.method_45474()) break;
                class_2338 ground = cell.method_10074();
                class_2680 g = this.mc.field_1687.method_8320(ground);
                if (!g.method_26206(this.mc.field_1687, ground, class_2350.field_11036)) continue;
                // anything you can open or use would take the click instead
                if (this.mc.field_1687.method_8321(ground) != null && !p.method_5715()) break;
                class_3965 hit = this.visible(p, eye, ground);
                if (hit != null) return hit;
                break;
            }
        }
        return this.fail(webbed ? "enemy is already webbed" : "no free ground in reach at the enemy's feet");
    }

    private boolean free(double x, double y, double z) {
        // the body is about 0.6 wide: check its edge, at the feet and at head height
        return this.mc.field_1687.method_8320(class_2338.method_49637(x, y, z)).method_45474()
                && this.mc.field_1687.method_8320(class_2338.method_49637(x, y + 1.0, z)).method_45474();
    }

    private boolean atWall(double x, double y, double z) {
        for (double[] d : new double[][]{{0.4, 0}, {-0.4, 0}, {0, 0.4}, {0, -0.4}}) {
            if (!this.free(x + d[0], y, z + d[1])) return true;
        }
        return false;
    }

    /** A cobweb in the block at the enemy's head, placed against the wall (or ceiling) next to it. */
    private class_3965 headWeb(class_746 p, class_243 eye, double x, double y, double z) {
        class_2338 head = class_2338.method_49637(x, y + 1.0, z);
        class_2680 here = this.mc.field_1687.method_8320(head);
        if (here.method_27852(net.minecraft.class_2246.field_10343) || !here.method_45474()) return null;
        double reach = p.method_55754();
        for (class_2350 side : new class_2350[]{class_2350.field_11043, class_2350.field_11035, class_2350.field_11034, class_2350.field_11039, class_2350.field_11036}) {
            class_2338 wall = head.method_10093(side);
            class_2350 face = side.method_10153();
            if (!this.mc.field_1687.method_8320(wall).method_26206(this.mc.field_1687, wall, face)) continue;
            if (this.mc.field_1687.method_8321(wall) != null && !p.method_5715()) continue;
            for (double[] o : new double[][]{{0.5, 0.5}, {0.3, 0.3}, {0.7, 0.7}, {0.3, 0.7}, {0.7, 0.3}}) {
                // the point on the wall's face that looks at the head block
                double fx = head.method_10263() + 0.5 + side.method_10148() * 0.5, fy = head.method_10264() + 0.5 + side.method_10164() * 0.5, fz = head.method_10260() + 0.5 + side.method_10165() * 0.5;
                if (side.method_10166() != class_2350.class_2351.field_11048) fx = head.method_10263() + o[0];
                if (side.method_10166() != class_2350.class_2351.field_11052) fy = head.method_10264() + o[1];
                if (side.method_10166() != class_2350.class_2351.field_11051) fz = head.method_10260() + (side.method_10166() == class_2350.class_2351.field_11052 ? o[1] : o[0]);
                class_243 to = new class_243(fx, fy, fz);
                class_243 dir = to.method_1020(eye);
                if (dir.method_1033() > reach) continue;
                class_243 end = eye.method_1019(dir.method_1021(1.0 + 0.01 / Math.max(0.1, dir.method_1033())));
                class_3965 hit = this.mc.field_1687.method_17742(new class_3959(eye, end, class_3959.class_3960.field_17559, class_3959.class_242.field_1348, p));
                if (hit.method_17783() == class_239.class_240.field_1332 && hit.method_17777().equals(wall) && hit.method_17780() == face) return hit;
            }
        }
        return null;
    }

    /** A point on the block's top you can really see and reach. */
    private class_3965 visible(class_746 p, class_243 eye, class_2338 ground) {
        double reach = p.method_55754();
        double[][] points = {{0.5, 0.5}, {0.3, 0.5}, {0.7, 0.5}, {0.5, 0.3}, {0.5, 0.7}, {0.1, 0.1}, {0.9, 0.1}, {0.1, 0.9}, {0.9, 0.9}};
        for (double[] o : points) {
            class_243 to = new class_243(ground.method_10263() + o[0], ground.method_10264() + 1.0, ground.method_10260() + o[1]);
            class_243 dir = to.method_1020(eye);
            if (dir.method_1033() > reach) continue;
            // a hair past the surface so the ray really meets it
            class_243 end = eye.method_1019(dir.method_1021(1.0 + 0.01 / Math.max(0.1, dir.method_1033())));
            class_3965 hit = this.mc.field_1687.method_17742(new class_3959(eye, end, class_3959.class_3960.field_17559, class_3959.class_242.field_1348, p));
            if (hit.method_17783() != class_239.class_240.field_1332) continue;
            // clicking a replaceable plant on the ground puts the web into its place too
            boolean top = hit.method_17777().equals(ground) && hit.method_17780() == class_2350.field_11036;
            boolean plant = hit.method_17777().equals(ground.method_10084());
            if (top || plant) return hit;
        }
        return null;
    }

    private class_3965 fail(String why) {
        this.why = why;
        return null;
    }
}
