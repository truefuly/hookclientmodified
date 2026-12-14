package hook.feature;

import hook.event.EventListener;
import hook.event.events.Render3DEvent;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.NumberSetting;
import hook.utils.EncryptedString;
import hook.utils.RenderUtils;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_12392;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1531;
import net.minecraft.class_1657;
import net.minecraft.class_1747;
import net.minecraft.class_1755;
import net.minecraft.class_1774;
import net.minecraft.class_1786;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1808;
import net.minecraft.class_238;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_3532;
import net.minecraft.class_3489;
import net.minecraft.class_3965;
import net.minecraft.class_3966;
import net.minecraft.class_4184;
import net.minecraft.class_4587;

/**
 * HitBox: looking slightly beside somebody still counts as looking at them, also when they stand behind a block or in
 * cobwebs. Only people whose real body is in reach are picked, so every swing it helps with can really land.
 */
public final class HitboxModule extends Module {
    private static HitboxModule instance;

    private final NumberSetting expand = new NumberSetting(EncryptedString.of("Expand"), 0.0, 2.0, 0.5, 0.05).getValue(EncryptedString.of("How many blocks the hitboxes grow to every side"));
    private final BooleanSetting mobs = new BooleanSetting(EncryptedString.of("Mobs Too"), false);
    private final BooleanSetting show = new BooleanSetting(EncryptedString.of("Show Grown Box"), false);
    private final BooleanSetting ignoreFriends = hook.manager.Friends.setting(true, "Your friends keep their normal hitbox");

    public HitboxModule() {
        super(EncryptedString.of("HitBox"), EncryptedString.of("Makes other players easier to hit by growing their hitbox. Also behind blocks and in cobwebs, as long as they are in reach"), -1, Category.COMBAT);
        this.mobs.setDescription(EncryptedString.of("Also grows mobs and animals, not only players"));
        this.show.setDescription(EncryptedString.of("Draws the grown box: green = in reach, white = too far away"));
        this.addSettings(this.expand, this.mobs, this.show, this.ignoreFriends);
        instance = this;
    }

    void testExpand(double v) {
        this.expand.getValue(v);
    }

    private boolean wanted(class_1297 e, class_1297 me) {
        if (e == me || !(e instanceof class_1309 l) || !l.method_5805() || e.method_7325() || !e.method_5863() || e.method_5794(me)) return false;
        if (!(e instanceof class_1657) && (!this.mobs.getValue() || e instanceof class_1531)) return false;
        return !hook.manager.Friends.skip(this.ignoreFriends, e);
    }

    /** What the crosshair is on ({@code hit} = what the game found), or a player it only just misses. */
    public static class_239 pick(class_1657 me, class_1297 camera, float tick, class_239 hit) {
        HitboxModule m = instance;
        if (m == null || !m.isEnabled() || camera != me || hit instanceof class_3966) return hit;
        double grow = m.expand.getValue();
        if (grow <= 0.0) return hit;
        class_243 eye = me.method_5836(tick), look = me.method_5828(tick);
        double wall = Double.MAX_VALUE;
        if (hit instanceof class_3965 && hit.method_17783() == class_239.class_240.field_1332) {
            if (placesThings(me.method_6047())) return hit; // building beside somebody has to keep working
            if (digs(me.method_6047())) wall = hit.method_17784().method_1025(eye); // and so has digging to them
        }
        double[] r = reach(me);
        class_243 end = eye.method_1019(look.method_1021(r[1]));
        class_1297 best = null;
        class_243 at = null;
        double bestAngle = -2.0;
        for (class_1297 e : me.method_73183().method_8333(me, new class_238(eye, eye).method_1014(r[1] + 1.0), x -> m.wanted(x, me))) {
            class_238 box = e.method_5829(), big = box.method_1014(grow);
            if (!big.method_1006(eye)) {
                class_243 in = big.method_992(eye, end).orElse(null);
                if (in == null || in.method_1025(eye) > wall) continue;
            }
            class_243 spot = reachable(box, eye, r);
            if (spot == null) continue;
            double angle = spot.method_1020(eye).method_1029().method_1026(look); // the one closest to the crosshair
            if (angle > bestAngle) { bestAngle = angle; best = e; at = spot; }
        }
        return best == null ? hit : new class_3966(best, at);
    }

    /** Nearest and farthest distance the held weapon hits at (spears have their own). */
    private static double[] reach(class_1657 me) {
        double far = me.method_55755(), near = 0.0;
        class_12392 range = me.method_6047().method_58694(net.minecraft.class_9334.field_64680);
        if (range != null) {
            near = range.method_76732(me);
            far = range.method_76739(me);
        }
        return new double[]{near, far};
    }

    /** The nearest spot on the real body if it is in reach, or null. Blocks in between do not matter. */
    private static class_243 reachable(class_238 box, class_243 eye, double[] r) {
        class_243 near = new class_243(class_3532.method_15350(eye.field_1352, box.field_1323, box.field_1320), class_3532.method_15350(eye.field_1351, box.field_1322, box.field_1325), class_3532.method_15350(eye.field_1350, box.field_1321, box.field_1324));
        double d = near.method_1022(eye);
        return d > r[1] || d < r[0] ? null : near;
    }

    private static boolean digs(class_1799 s) {
        return s.method_31573(class_3489.field_42614) || s.method_31573(class_3489.field_42615);
    }

    /** Blocks, crystals, minecarts, buckets, flint and steel: what you use on blocks. */
    private static boolean placesThings(class_1799 s) {
        class_1792 i = s.method_7909();
        return i instanceof class_1747 || i instanceof class_1774 || i instanceof class_1808 || i instanceof class_1755 || i instanceof class_1786;
    }

    @EventListener
    public void onRender3D(Render3DEvent event) {
        class_310 mc = this.mc;
        if (!this.show.getValue() || mc.field_1687 == null || mc.field_1724 == null) return;
        class_4184 camera = RenderUtils.getCamera();
        if (camera == null) return;
        float tick = camera.method_55437();
        double grow = this.expand.getValue();
        class_243 eye = mc.field_1724.method_5836(tick);
        double[] r = reach(mc.field_1724);
        List<RenderUtils.ColoredLine> lines = new ArrayList<>();
        for (class_1297 e : mc.field_1687.method_18112()) {
            if (!this.wanted(e, mc.field_1724) || e.method_5767()) continue;
            class_243 pos = e.method_30950(tick);
            if (pos.method_1025(eye) > 16 * 16) continue;
            boolean in = reachable(e.method_5829(), eye, r) != null;
            class_238 b = e.method_5829().method_997(pos.method_1020(new class_243(e.method_23317(), e.method_23318(), e.method_23321()))).method_1014(grow);
            RenderUtils.addBoxOutline(lines, b.field_1323, b.field_1322, b.field_1321, b.field_1320, b.field_1325, b.field_1324, in ? new Color(110, 235, 130, 230) : new Color(255, 255, 255, 120), 1.5f);
        }
        if (lines.isEmpty()) return;
        class_4587 matrices = event.matrixStack;
        matrices.method_22903();
        RenderUtils.applyCameraTransform(matrices, camera);
        RenderUtils.renderLines(matrices, lines, false);
        matrices.method_22909();
    }
}
