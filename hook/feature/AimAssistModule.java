package hook.feature;

import hook.event.EventListener;
import hook.event.events.Render3DEvent;
import hook.manager.Friends;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.utils.EncryptedString;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1531;
import net.minecraft.class_1657;
import net.minecraft.class_1792;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_3489;
import net.minecraft.class_3532;
import net.minecraft.class_746;

/**
 * Helps your crosshair onto an enemy. The pull is a soft spring on the real camera: it eases in, gets weaker the closer
 * you are and is off while you are on the hitbox, so it never locks. Moving the mouse away from the enemy wins.
 */
public final class AimAssistModule extends Module {
    public enum AimAt { Body, Head, Nearest }

    public enum When { Always, HoldingAttack }

    private final NumberSetting strength = new NumberSetting(EncryptedString.of("Strength"), 1.0, 10.0, 4.0, 1.0).getValue(EncryptedString.of("How strongly the camera is pulled: 1 = barely noticeable, 5 = strong, 10 = extremely strong. Never faster than a hand can be"));
    private final NumberSetting range = new NumberSetting(EncryptedString.of("Range"), 2.0, 8.0, 4.5, 0.1).getValue(EncryptedString.of("Only helps with enemies closer than this (blocks)"));
    private final NumberSetting angle = new NumberSetting(EncryptedString.of("Aim Angle"), 5.0, 120.0, 40.0, 5.0).getValue(EncryptedString.of("How far from your crosshair the enemy may be, in degrees"));
    private final ModeSetting<AimAt> aimAt = new ModeSetting<AimAt>(EncryptedString.of("Aim At"), AimAt.Nearest, AimAt.class).setDescription(EncryptedString.of("Nearest: the closest part of the enemy to your crosshair"));
    private final ModeSetting<When> when = new ModeSetting<When>(EncryptedString.of("When"), When.Always, When.class).setDescription(EncryptedString.of("Always, or only while you hold left click"));
    private final BooleanSetting weaponsOnly = new BooleanSetting(EncryptedString.of("Weapons Only"), true).setDescription(EncryptedString.of("Only while you hold a sword, axe, mace or spear"));
    private final BooleanSetting playersOnly = new BooleanSetting(EncryptedString.of("Players Only"), true).setDescription(EncryptedString.of("Ignores mobs and animals"));
    private final BooleanSetting ignoreFriends = Friends.setting(true, "Never helps you aim at players on your friends list");
    private final BooleanSetting vertical = new BooleanSetting(EncryptedString.of("Vertical"), true).setDescription(EncryptedString.of("Also helps up and down, not only left and right"));
    private final BooleanSetting fightOnly = new BooleanSetting(EncryptedString.of("Fight Target Only"), true).setDescription(EncryptedString.of("Only helps with the enemy you are hitting (the last one you hit in the past 4 seconds)"));
    private final BooleanSetting reachable = new BooleanSetting(EncryptedString.of("Reachable Only"), true).setDescription(EncryptedString.of("Skips enemies behind walls, stuck in cobwebs or out of hit range"));
    private final BooleanSetting yield = new BooleanSetting(EncryptedString.of("Mouse Wins"), true).setDescription(EncryptedString.of("Lets go while you move the mouse away from the enemy"));

    /** Share of the missing way it makes per second, at strength 1 and 10. */
    private static final double PULL_LOW = 0.4, PULL_HIGH = 40.0;

    private final hook.utils.MouseTurn.Rest rest = new hook.utils.MouseTurn.Rest();
    private class_1309 target, fight;
    private int fightAge = -1000;
    private double speedYaw, speedPitch;
    private float ease, letGo, lastYaw, lastPitch;
    private long lastNanos;

    public AimAssistModule() {
        super(EncryptedString.of("Aim Assist"), EncryptedString.of("Softly pulls your crosshair towards an enemy, without locking on"), -1, Category.COMBAT);
        this.addSettings(this.strength, this.fightOnly, this.reachable, this.range, this.angle, this.playersOnly, this.ignoreFriends, this.weaponsOnly, this.when, this.aimAt, this.vertical, this.yield);
        this.moreSettings(this.when, this.aimAt, this.vertical, this.yield);
    }

    @Override
    public void onDisable() {
        this.target = null;
        this.lastNanos = 0L;
        super.onDisable();
    }

    @EventListener
    public void onFrame(Render3DEvent event) {
        long now = System.nanoTime();
        // a hitch must not become one big jump
        float dt = this.lastNanos == 0L ? 0.0f : Math.min(0.05f, (now - this.lastNanos) / 1.0e9f);
        this.lastNanos = now;
        class_746 p = this.mc.field_1724;
        if (p == null || this.mc.field_1687 == null || dt <= 0.0f || !this.ready(p)) {
            this.target = null;
            return;
        }
        // remember who you are fighting: the enemy under your crosshair when you click
        if (this.mc.field_1690.field_1886.method_1434() && this.mc.field_1692 instanceof class_1309 hit && hit != p) {
            this.fight = hit;
            this.fightAge = p.field_6012;
        }
        float yaw = p.method_36454(), pitch = p.method_36455();
        // a freelook / perspective mod turns the camera on its own: never pull then
        net.minecraft.class_4184 cam = this.mc.field_1773.method_19418();
        if (Math.abs(class_3532.method_15393(cam.method_19330() - yaw)) > 0.5f || Math.abs(cam.method_19329() - pitch) > 0.5f) {
            this.target = null;
            this.lastYaw = yaw;
            this.lastPitch = pitch;
            return;
        }
        float mouseYaw = class_3532.method_15393(yaw - this.lastYaw), mousePitch = pitch - this.lastPitch;
        this.lastYaw = yaw;
        this.lastPitch = pitch;

        float tick = event.tickDelta;
        class_243 eye = p.method_5836(tick);
        class_1309 next = this.pick(p, eye, tick, yaw, pitch);
        if (next != this.target) {
            this.target = next;
            this.still();
            this.ease = 0.0f;
            this.letGo = 0.0f;
        }
        if (next == null) return;

        float[] off = this.offset(next, eye, tick, yaw, pitch);
        float dy = off[0], dp = this.vertical.getValue() ? off[1] : 0.0f;
        float r = this.strength.getFloatValue(), part = Math.max(0.0f, Math.min(1.0f, (r - 1.0f) / 9.0f));
        // your own movement away from the enemy: let go, come back slowly; the stronger, the more it takes and the sooner it is back
        if (this.yield.getValue() && mouseYaw * dy + mousePitch * dp < 0.0f && Math.abs(mouseYaw) + Math.abs(mousePitch) > (4.0f + 170.0f * part * part) * dt) this.letGo = 0.15f - 0.11f * part;
        else this.letGo = Math.max(0.0f, this.letGo - dt);
        if (this.letGo > 0.0f) {
            this.still();
            this.ease = 0.0f;
            return;
        }
        this.ease = Math.min(1.0f, this.ease + dt * (6.0f + 24.0f * part));
        // from hardly there to stuck to them; even the strongest is not faster than a quick flick of a hand
        double pull = Math.min(PULL_LOW + (PULL_HIGH - PULL_LOW) * Math.pow(part, 1.25), 0.72 / dt) * this.ease, most = 10.0 + 1390.0 * Math.pow(part, 0.9);
        // never quite the same strength
        double t = now / 1.0e9;
        pull *= 1.0 + 0.08 * Math.sin(t * 2.3) + 0.05 * Math.sin(t * 7.1);
        double wantYaw = dy * pull, wantPitch = dp * pull * 0.7, fast = Math.hypot(wantYaw, wantPitch);
        if (fast > most) {
            wantYaw *= most / fast;
            wantPitch *= most / fast;
        }
        // a hand has to build up its speed and to slow down again
        double build = 1.0 - Math.exp(-(30.0 + 60.0 * part) * dt);
        this.speedYaw += (wantYaw - this.speedYaw) * build;
        this.speedPitch += (wantPitch - this.speedPitch) * build;
        if (dy == 0.0f && Math.abs(this.speedYaw) < 1.0) this.speedYaw = 0.0;
        if (dp == 0.0f && Math.abs(this.speedPitch) < 1.0) this.speedPitch = 0.0;
        // whole mouse steps, what is too small now is kept for the next frame
        hook.utils.MouseTurn.by(p, this.speedYaw * dt, this.speedPitch * dt, this.rest);
        this.lastYaw = p.method_36454();
        this.lastPitch = p.method_36455();
    }

    private void still() {
        this.rest.clear();
        this.speedYaw = this.speedPitch = 0.0;
    }

    private boolean ready(class_746 p) {
        if (this.mc.field_1755 != null || this.mc.method_1560() != p || !p.method_5805() || p.method_7325() || p.method_6115()) return false;
        if (this.on(FreecamModule.class) || this.on(FreelookModule.class)) return false;
        if (this.when.getValue() == When.HoldingAttack && !this.mc.field_1690.field_1886.method_1434()) return false;
        if (!this.weaponsOnly.getValue()) return true;
        class_1792 held = p.method_6047().method_7909();
        return held.method_40131().method_40220(class_3489.field_48305);
    }

    private boolean on(Class<? extends Module> type) {
        Module m = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(type);
        return m != null && m.isEnabled();
    }

    private boolean allowed(class_746 p, class_1309 e) {
        if (e == p || !e.method_5805() || e instanceof class_1531 || e.method_5767()) return false;
        if (p.method_5739(e) > this.range.getValue()) return false;
        if (this.fightOnly.getValue() && (e != this.fight || p.field_6012 - this.fightAge > 80)) return false;
        if (this.reachable.getValue() && !this.reachable(p, e)) return false;
        if (e instanceof class_1657 other) {
            if (other.method_7325() || other.method_68878() || Friends.skip(this.ignoreFriends, e)) return false;
        } else if (this.playersOnly.getValue()) return false;
        return p.method_6057(e);
    }

    /** Can you actually hit them: in hit range, not stuck in a cobweb, and some part of them visible (no wall). */
    private boolean reachable(class_746 p, class_1309 e) {
        class_238 box = e.method_5829();
        net.minecraft.class_243 eye = p.method_33571();
        double reach = p.method_55754() + 0.5;
        // the closest point of their hitbox must be in reach
        double cx = class_3532.method_15350(eye.field_1352, box.field_1323, box.field_1320), cy = class_3532.method_15350(eye.field_1351, box.field_1322, box.field_1325), cz = class_3532.method_15350(eye.field_1350, box.field_1321, box.field_1324);
        if (eye.method_1025(new class_243(cx, cy, cz)) > reach * reach) return false;
        for (net.minecraft.class_2338 b : net.minecraft.class_2338.method_10094(net.minecraft.class_3532.method_15357(box.field_1323), net.minecraft.class_3532.method_15357(box.field_1322), net.minecraft.class_3532.method_15357(box.field_1321), net.minecraft.class_3532.method_15357(box.field_1320 - 1.0E-4), net.minecraft.class_3532.method_15357(box.field_1325 - 1.0E-4), net.minecraft.class_3532.method_15357(box.field_1324 - 1.0E-4))) {
            if (this.mc.field_1687.method_8320(b).method_27852(net.minecraft.class_2246.field_10343)) return false;
        }
        // a wall: at least one of head, body, feet or the closest point must be visible
        double mx = (box.field_1323 + box.field_1320) / 2, mz = (box.field_1321 + box.field_1324) / 2, h = box.field_1325 - box.field_1322;
        class_243[] pts = {new class_243(cx, cy, cz), new class_243(mx, box.field_1322 + h * 0.9, mz), new class_243(mx, box.field_1322 + h * 0.5, mz), new class_243(mx, box.field_1322 + h * 0.1, mz)};
        for (class_243 pt : pts) {
            net.minecraft.class_3965 hit = this.mc.field_1687.method_17742(new net.minecraft.class_3959(eye, pt, net.minecraft.class_3959.class_3960.field_17558, net.minecraft.class_3959.class_242.field_1348, p));
            if (hit.method_17783() == net.minecraft.class_239.class_240.field_1333) return true;
        }
        return false;
    }

    /** The enemy closest to the crosshair; the current one is kept unless another is clearly closer. */
    private class_1309 pick(class_746 p, class_243 eye, float tick, float yaw, float pitch) {
        class_1309 best = null;
        float bestScore = Float.MAX_VALUE;
        for (class_1297 entity : this.mc.field_1687.method_18112()) {
            if (!(entity instanceof class_1309 e) || !this.allowed(p, e)) continue;
            float[] off = this.offset(e, eye, tick, yaw, pitch);
            float a = (float) Math.sqrt(off[0] * off[0] + off[1] * off[1]);
            if (a > this.angle.getFloatValue()) continue;
            if (e == this.target) a *= 0.6f;
            if (a < bestScore) {
                bestScore = a;
                best = e;
            }
        }
        return best;
    }

    /** Degrees (yaw, pitch) still missing to the wanted part of the enemy; 0 while the crosshair is on it. */
    private float[] offset(class_1309 e, class_243 eye, float tick, float yaw, float pitch) {
        // lead a moving enemy by about one tick, so the crosshair stays on them instead of trailing behind
        class_243 pos = e.method_30950(tick).method_1031(e.method_23317() - e.field_6014, (e.method_23318() - e.field_6036) * 0.5, e.method_23321() - e.field_5969);
        class_238 b = e.method_5829();
        double half = (b.field_1320 - b.field_1323) * 0.5, h = b.field_1325 - b.field_1322;
        double dx = pos.field_1352 - eye.field_1352, dz = pos.field_1350 - eye.field_1350;
        double flat = Math.max(0.35, Math.sqrt(dx * dx + dz * dz));
        float dy = class_3532.method_15393((float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f - yaw);
        // free zone: 70 % of the hitbox width, so the crosshair moves freely on the enemy
        // the stronger the setting, the closer to the middle of the enemy it aims
        float free = (float) Math.toDegrees(Math.atan2(half * Math.max(0.15, 0.75 - 0.06 * this.strength.getFloatValue()), flat));
        dy = Math.abs(dy) <= free ? 0.0f : dy - Math.copySign(free, dy);
        double lowPart, highPart;
        switch ((AimAt) this.aimAt.getValue()) {
            case Head -> { lowPart = 0.82; highPart = 0.92; }
            case Body -> { lowPart = 0.48; highPart = 0.62; }
            default -> { lowPart = 0.15; highPart = 0.9; }
        }
        float up = (float) -Math.toDegrees(Math.atan2(pos.field_1351 + h * highPart - eye.field_1351, flat));
        float down = (float) -Math.toDegrees(Math.atan2(pos.field_1351 + h * lowPart - eye.field_1351, flat));
        float dp = pitch < up ? up - pitch : pitch > down ? down - pitch : 0.0f;
        return new float[]{dy, dp};
    }
}
