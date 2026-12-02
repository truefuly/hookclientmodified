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
    private final NumberSetting predict = new NumberSetting(EncryptedString.of("Prediction"), 0.0, 10.0, 3.0, 1.0).getValue(EncryptedString.of("How far ahead of a moving enemy the web goes, in ticks. 0 = exactly at their feet"));
    private final NumberSetting angle = new NumberSetting(EncryptedString.of("Aim Angle"), 10.0, 180.0, 60.0, 5.0).getValue(EncryptedString.of("How far from your crosshair the enemy may be, in degrees"));
    private final NumberSetting back = new NumberSetting(EncryptedString.of("Switch Back Delay"), 0.0, 10.0, 1.0, 1.0).getValue(EncryptedString.of("Ticks before your previous item comes back"));
    private final BooleanSetting ignoreFriends = Friends.setting(true, "Never webs players on your friends list");
    private final BooleanSetting messages = new BooleanSetting(EncryptedString.of("Messages"), true).setDescription(EncryptedString.of("Tells you above the hotbar why no web was placed"));

    private int returnSlot = -1;
    private int ticks;

    public AutoWebModule() {
        super(EncryptedString.of("Auto Web"), EncryptedString.of("Press your cobweb's hotbar key: webs the enemy's feet, then swaps back"), -1, Category.COMBAT);
        this.addSettings(this.ignoreFriends, this.predict, this.angle, this.back, this.messages);
        this.moreSettings(this.angle, this.back, this.messages);
    }

    @Override
    public void onDisable() {
        this.restore();
        super.onDisable();
    }

    @EventListener
    public void onTick(TickEvent event) {
        class_746 p = this.mc.field_1724;
        if (p == null || this.mc.field_1687 == null || this.mc.field_1761 == null) {
            this.returnSlot = -1;
            return;
        }
        if (this.returnSlot >= 0 && --this.ticks <= 0) this.restore();
        if (this.returnSlot >= 0 || this.mc.field_1755 != null || p.method_7325() || !p.method_5805()) return;
        int selected = p.method_31548().method_67532();
        class_304[] keys = this.mc.field_1690.field_1852;
        for (int slot = 0; slot < 9; slot++) {
            if (p.method_31548().method_5438(slot).method_7909() != class_1802.field_8786 || !keys[slot].method_1436()) continue;
            while (keys[slot].method_1436()) {
                // several presses in one tick are one web
            }
            InventoryUtil.swap(slot);
            class_3965 spot = this.plan(p);
            // nothing to web: the key just selects the cobweb like always
            if (spot == null) return;
            BlockUtil.interactWithBlock(spot, true);
            if (slot == selected) return;
            this.returnSlot = selected;
            this.ticks = this.back.getIntValue();
            if (this.ticks == 0) this.restore();
            return;
        }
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
        // where they will be: their movement over the last tick, carried on; shorter lead when that spot is no good
        double vx = best.method_23317() - best.field_6014, vz = best.method_23321() - best.field_5969;
        boolean webbed = false;
        for (int t = this.predict.getIntValue(); t >= 0; t--) {
            class_2338 feet = class_2338.method_49637(best.method_23317() + vx * t, best.method_23318() + 0.2, best.method_23321() + vz * t);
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
        if (this.messages.getValue()) this.mc.field_1724.method_7353(class_2561.method_43470("§7Auto Web: " + why), true);
        return null;
    }
}
