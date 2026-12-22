package hook.feature;

import hook.event.EventListener;
import hook.event.events.Render2DEvent;
import hook.event.events.Render3DEvent;
import hook.event.events.TickEvent;
import hook.manager.Friends;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.Setting;
import hook.utils.EncryptedString;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.class_465;
import net.minecraft.class_638;
import net.minecraft.class_746;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_9334;
import net.minecraft.class_3417;
import net.minecraft.class_3532;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1542;
import net.minecraft.class_1657;
import net.minecraft.class_1707;
import net.minecraft.class_1713;
import net.minecraft.class_1733;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_3959;
import net.minecraft.class_3719;
import net.minecraft.class_2586;
import net.minecraft.class_2595;
import net.minecraft.class_2680;
import net.minecraft.class_2818;
import net.minecraft.class_2826;
import net.minecraft.class_3965;
import net.minecraft.class_239;
import net.minecraft.class_243;

/**
 * What every bot shares: looking, walking (on SbPath), mining, eating, chests and the line that says what it does.
 * Bots that move you run one at a time; leaving the world or dying always ends them.
 */
public abstract class Bot extends Module implements hook.module.NewFeature {
    enum Walk { THERE, ON_WAY, NONE }

    private static Bot driver;
    private static int minedAt = -100;

    final boolean drives;
    final class_1792 tile;
    String doing = "Starting";
    class_746 me;
    class_638 world;
    int now;
    private int lastAge = -1;
    private boolean fresh;

    final NumberSetting stopHealth = this.num("Stop At Health", 0, 20, 6, 1, "Turns the bot off when you have this much health left. 0 = never");
    final BooleanSetting stopPlayers = this.flag("Stop Near Players", false, "Turns the bot off when a player who is not your friend comes within 40 blocks");
    final BooleanSetting autoEat = this.flag("Eat", true, "Eats food from your inventory when you get hungry");
    final BooleanSetting showStatus = this.flag("Show Status", true, "Shows at the top of the screen what the bot is doing");

    Bot(String name, String description, class_1792 tile, boolean drives) {
        super(EncryptedString.of(name), EncryptedString.of(description), -1, Category.BOTS);
        this.tile = tile;
        this.drives = drives;
    }

    static NumberSetting num(String name, double min, double max, double value, double step, String text) {
        NumberSetting n = new NumberSetting(EncryptedString.of(name), min, max, value, step);
        n.setDescription(EncryptedString.of(text));
        return n;
    }

    static BooleanSetting flag(String name, boolean on, String text) {
        return new BooleanSetting(EncryptedString.of(name), on).setDescription(EncryptedString.of(text));
    }

    /** Own settings first, the shared ones behind "More Settings". */
    final void settings(Setting... own) {
        this.addSettings(own);
        List<Setting> more = new ArrayList<>();
        if (this.drives) more.addAll(List.of(this.stopHealth, this.stopPlayers));
        if (this.eats()) more.add(this.autoEat);
        if (this.drives) more.add(this.showStatus);
        if (more.isEmpty()) return;
        this.addSettings(more.toArray(new Setting[0]));
        this.moreSettings(more.toArray(new Setting[0]));
    }

    boolean eats() {
        return this.drives;
    }

    /** First tick after switching on. */
    void begin() {
    }

    abstract void work();

    void paint(BaseFinder.Draw d) {
    }

    boolean paints() {
        return false;
    }

    /** For the menu: what a running bot does, null when it is off. */
    String live() { return this.isEnabled() && this.drives ? this.doing : null; }

    @Override
    public void onEnable() {
        this.fresh = true;
        this.lastAge = -1; // the clock runs on: "how long ago" stays right after switching off and on
        this.doing = "Starting";
        if (this.drives) {
            if (driver != null && driver != this && driver.isEnabled()) driver.toggle();
            driver = this;
            Module builder = hook.Hook.INSTANCE.getModuleManager() == null ? null : hook.Hook.INSTANCE.getModuleManager().getModuleByClass(SchematicBuilderModule.class);
            if (builder != null && builder.isEnabled()) builder.toggle();
        }
        super.onEnable();
    }

    @Override
    public void onDisable() {
        this.steering = false;
        this.letGo();
        this.path = null;
        if (driver == this) driver = null;
        super.onDisable();
    }

    /** Ends the bot and says why. */
    void quit(String why) {
        this.say(why);
        if (this.me != null) this.me.method_5783(class_3417.field_14627, 0.7f, 0.8f);
        if (this.isEnabled()) this.toggle();
    }

    void say(String text) {
        BaseFinder.chat(String.valueOf(this.getName()), text);
    }

    @EventListener
    public void onTick(TickEvent event) {
        class_746 p = this.mc.field_1724;
        if (p == null || this.mc.field_1687 == null || this.mc.field_1761 == null) {
            // never walks off by itself after joining somewhere
            if (this.drives && this.isEnabled()) this.toggle();
            return;
        }
        if (p.field_6012 == this.lastAge) return; // the event comes twice per tick
        this.lastAge = p.field_6012;
        this.me = p;
        this.world = this.mc.field_1687;
        this.now++;
        if (this.drives && !p.method_5805()) {
            this.quit("You died, the bot is off");
            return;
        }
        this.fwd = this.back = this.left = this.right = this.jump = this.sneak = this.run = this.use = false;
        if (this.fresh) {
            this.fresh = false;
            this.failedKey = null;
            this.avoid.clear();
            this.chest = null;
            this.unloading = false;
            this.eating = false;
            this.fullChests.clear();
            this.path = null;
            this.breakOut = this.rescues = this.pause = 0;
            this.anchorSpot = null;
            this.begin();
            if (!this.isEnabled()) return;
        }
        if (this.drives) {
            if (this.stopHealth.getValue() > 0 && p.method_6032() <= this.stopHealth.getValue()) {
                this.quit("Low health, the bot is off");
                return;
            }
            if (this.stopPlayers.getValue()) {
                class_1657 near = this.stranger(40);
                if (near != null) {
                    this.quit(near.method_5820() + " is close, the bot is off");
                    return;
                }
            }
            // you opened an inventory yourself: hands off until it is closed
            if (this.mc.field_1755 instanceof class_465 && !this.ownScreen()) {
                this.doing = "Waiting until you close the inventory";
                this.letGo();
                return;
            }
            if (this.eats() && this.hungry()) {
                this.doing = "Eating";
                this.press();
                return;
            }
        }
        if (this.drives && this.breakOut > 0) {
            // backs off sideways for a moment, the way is planned again after it
            this.breakOut--;
            this.back = this.breakOut > 8;
            this.fwd = !this.back;
            this.left = this.rescues % 2 == 0;
            this.right = !this.left;
            this.jump = this.wet() || this.breakOut % 6 == 0;
            this.press();
            return;
        }
        this.work();
        if (this.isEnabled() && this.drives) {
            this.guard();
            this.press();
        }
    }

    private class_243 anchorSpot;
    private int anchorAt, breakOut, rescues;

    /** Wants to walk but stays on the same spot for 5 seconds: backs off, and keeps away from what blocked it. */
    private void guard() {
        class_243 p = spot(this.me);
        boolean tries = this.path != null || this.fwd;
        if (!tries || this.anchorSpot == null || dist(p, this.anchorSpot) > 1.5 || this.me.field_6012 - minedAt < 20) {
            if (this.anchorSpot != null && dist(p, this.anchorSpot) > 6) this.rescues = 0;
            this.anchorSpot = p;
            this.anchorAt = this.now;
            return;
        }
        if (this.now - this.anchorAt < 100 || !this.gets(p)) return;
        this.anchorAt = this.now;
        this.rescues++;
        if (this.path != null) this.again(this.path.get(Math.min(this.step, this.path.size() - 1)).pos());
        this.breakOut = 16;
        this.letGo();
    }

    /** Standing on the spot is not always wrong (a fight): bots can say no. */
    boolean gets(class_243 p) { return true; }

    /** A screen the bot opened. */
    boolean ownScreen() {
        return this.unloading;
    }

    @EventListener
    public void onRender3D(Render3DEvent event) {
        if (this.drives && this.me != null) this.glide();
        if (!this.paints() || this.me == null || this.mc.field_1687 == null) return;
        BaseFinder.Draw d = new BaseFinder.Draw();
        this.paint(d);
        d.render(event, true);
    }

    @EventListener
    public void onRender2D(Render2DEvent event) {
        if (!this.drives || !this.showStatus.getValue() || this.mc.field_1724 == null || this.mc.field_1690.field_1842) return;
        net.minecraft.class_1041 w = this.mc.method_22683();
        float gui = Math.max(1.0f, (float) w.method_4495()), u = Math.max(0.75f, w.method_4506() / 1080.0f);
        event.context.method_51448().pushMatrix();
        event.context.method_51448().scale(1.0f / gui, 1.0f / gui);
        try {
            MinecraftUiRenderer ui = new MinecraftUiRenderer(event.context, gui);
            String name = String.valueOf(this.getName());
            float nw = ui.textWidth(name, 15 * u, 1), tw = ui.textWidth(this.doing, 13 * u, 0), h = 40 * u, all = 46 * u + nw + 12 * u + tw + 18 * u;
            float x = (w.method_4489() - all) / 2, y = 16 * u;
            ui.round(x, y, all, h, 14 * u, 0xC80C0D11);
            ui.outline(x, y, all, h, 14 * u, Math.max(1.0f, u), UiPalette.accent(0.45f));
            ui.item(this.tile, x + 12 * u, y + 8 * u, 24 * u);
            ui.text(name, x + 46 * u, y + 12 * u, 15 * u, 1, 0xFFFFFFFF);
            ui.text(this.doing, x + 58 * u + nw, y + 13.5f * u, 13 * u, 0, 0xB8FFFFFF);
        } finally {
            event.context.method_51448().popMatrix();
        }
    }

    // ------------------------------------------------------------------ keys

    boolean fwd, back, left, right, jump, sneak, run, use;
    private boolean held;

    private void press() {
        var o = this.mc.field_1690;
        o.field_1894.method_23481(this.fwd);
        o.field_1881.method_23481(this.back);
        o.field_1913.method_23481(this.left);
        o.field_1849.method_23481(this.right);
        o.field_1903.method_23481(this.jump);
        o.field_1832.method_23481(this.sneak);
        o.field_1867.method_23481(this.run);
        o.field_1904.method_23481(this.use);
        this.held = true;
    }

    void letGo() {
        if (!this.held) return;
        this.fwd = this.back = this.left = this.right = this.jump = this.sneak = this.run = this.use = false;
        this.press();
        this.held = false;
    }

    /** Vanilla stops mining when the attack key is not held: not while a bot mines. */
    public static boolean ownsBreaking() {
        Bot b = driver;
        return b != null && b.isEnabled() && b.me != null && b.me.field_6012 - minedAt <= 1 && b.me.field_6012 >= minedAt;
    }

    // ------------------------------------------------------------------ small helpers

    static int bx(class_2338 p) { return p.method_10263(); }

    static int by(class_2338 p) { return p.method_10264(); }

    static int bz(class_2338 p) { return p.method_10260(); }

    static long keyOf(class_2338 p) { return p.method_10063(); }

    static class_243 mid(class_2338 p) { return new class_243(bx(p) + 0.5, by(p) + 0.5, bz(p) + 0.5); }

    static class_2338 at(double x, double y, double z) { return class_2338.method_49637(x, y, z); }

    static class_2338 shift(class_2338 p, int x, int y, int z) { return p.method_10069(x, y, z); }

    static class_2338 side(class_2338 p, class_2350 d) { return p.method_10093(d); }

    static double dist(class_243 a, class_243 b) { return Math.sqrt((a.field_1352 - b.field_1352) * (a.field_1352 - b.field_1352) + (a.field_1351 - b.field_1351) * (a.field_1351 - b.field_1351) + (a.field_1350 - b.field_1350) * (a.field_1350 - b.field_1350)); }

    static class_243 spot(class_1297 e) { return new class_243(e.method_23317(), e.method_23318(), e.method_23321()); }

    static String xyz(class_2338 p) { return bx(p) + " " + by(p) + " " + bz(p); }

    static boolean is(class_1799 s, class_1792 i) { return s.method_31574(i); }

    static boolean blank(class_1799 s) { return s.method_7960(); }

    static int amount(class_1799 s) { return s.method_7947(); }

    static String idOf(class_2680 s) { return SbFix.id(s.method_26204()); }

    static String idOf(class_1799 s) { return net.minecraft.class_7923.field_41178.method_10221(s.method_7909()).method_12832(); }

    static int lifeLeft(class_1799 s) { return s.method_7936() - s.method_7919(); }

    class_243 eye() { return this.me.method_33571(); }

    /** The eyes of a player standing on a spot. */
    static class_243 eyeAt(class_2338 feet) { return new class_243(bx(feet) + 0.5, by(feet) + 1.62, bz(feet) + 0.5); }

    class_2338 feet() { return at(this.me.method_23317(), this.me.method_23318() + 0.01, this.me.method_23321()); }

    private class_2338 here() { return this.feet(); }

    class_2680 see(class_2338 p) { return this.world.method_8320(p); }

    boolean ground() { return this.me.method_24828(); }

    boolean wet() { return this.me.method_5799(); }

    class_1657 stranger(double range) {
        class_1657 best = null;
        double least = range;
        for (class_1297 e : this.world.method_18112()) {
            if (!(e instanceof class_1657 o) || o == this.me || o.method_7325() || Friends.is(o)) continue;
            double d = dist(spot(o), spot(this.me));
            if (d < least) { least = d; best = o; }
        }
        return best;
    }

    // ------------------------------------------------------------------ looking

    int climbs;
    private float goalYaw, goalPitch, speedYaw, speedPitch, pull = 28, bow, span = 1;
    private long frameAt;
    private boolean steering;
    private int steerAt;
    private final java.util.Random hand = new java.util.Random();

    /**
     * Says where to look, the camera glides there every frame. True once it already looked there when the tick began
     * (the server knows it then). most: how quick, 18 = calm, 90 = snappy.
     */
    boolean turn(float yaw, float pitch, float most) {
        float dy = class_3532.method_15393(yaw - this.me.method_36454()), dp = Math.max(-90.0f, Math.min(90.0f, pitch)) - this.me.method_36455();
        double len = Math.hypot(dy, dp);
        float jumped = Math.abs(class_3532.method_15393(yaw - this.goalYaw)) + Math.abs(pitch - this.goalPitch);
        if (!this.steering || jumped > 15) {
            // a new place to look at: a hand draws a slightly bent line there
            this.span = Math.max(1, Math.abs(dy));
            this.bow = Math.abs(dy) < 12 ? 0 : (this.hand.nextFloat() - 0.5f) * Math.min(9, Math.abs(dy) * 0.12f);
        }
        if (!this.steering) {
            this.speedYaw = this.speedPitch = 0;
            this.frameAt = System.nanoTime();
        }
        this.goalYaw = yaw;
        this.goalPitch = Math.max(-90.0f, Math.min(90.0f, pitch));
        this.pull = Math.max(9, Math.min(48, most * 0.7f));
        this.steering = true;
        this.steerAt = this.now;
        // few frames: the tick moves the camera itself
        if (System.nanoTime() - this.frameAt > 30_000_000L) this.glide();
        return len < 3.0;
    }

    /** One frame of a soft spring: starts and ends slowly, never swings past the target. */
    private void glide() {
        long t = System.nanoTime();
        float dt = Math.min(0.1f, (t - this.frameAt) / 1.0e9f);
        this.frameAt = t;
        if (!this.steering || dt <= 0 || this.mc.field_1724 != this.me || this.me == null) return;
        if (this.now - this.steerAt > 2) { this.steering = false; return; }
        float before = this.me.method_36454();
        float off = -class_3532.method_15393(this.goalYaw - this.me.method_36454());
        float aim = Math.max(-90, Math.min(90, this.goalPitch + this.bow * Math.min(1, Math.abs(off) / this.span)));
        float e = (float) Math.exp(-this.pull * dt), up = this.me.method_36455() - aim;
        float k = (this.speedYaw + this.pull * off) * dt, q = (this.speedPitch + this.pull * up) * dt;
        this.speedYaw = (this.speedYaw - this.pull * k) * e;
        this.speedPitch = (this.speedPitch - this.pull * q) * e;
        this.me.method_36456(this.me.method_36454() - off + (off + k) * e);
        this.me.method_36457(Math.max(-90, Math.min(90, aim + (up + q) * e)));
        camFrames++;
        camMost = Math.max(camMost, Math.abs(this.me.method_36454() - before));
    }

    /** Self-test: how many camera moves and the biggest one. */
    static int camFrames;
    static float camMost;

    float yawTo(class_243 v) { return (float) Math.toDegrees(Math.atan2(v.field_1350 - this.me.method_23321(), v.field_1352 - this.me.method_23317())) - 90.0f; }

    float pitchTo(class_243 v) {
        class_243 e = this.eye();
        return (float) -Math.toDegrees(Math.atan2(v.field_1351 - e.field_1351, Math.hypot(v.field_1352 - e.field_1352, v.field_1350 - e.field_1350)));
    }

    boolean lookAt(class_243 v, float most) { return this.turn(this.yawTo(v), this.pitchTo(v), most); }

    private static final double[][] POINTS = {{0.5, 0.5, 0.5}, {0.5, 0.95, 0.5}, {0.5, 0.05, 0.5}, {0.05, 0.5, 0.5}, {0.95, 0.5, 0.5}, {0.5, 0.5, 0.05}, {0.5, 0.5, 0.95},
        {0.1, 0.9, 0.1}, {0.9, 0.9, 0.9}, {0.1, 0.9, 0.9}, {0.9, 0.9, 0.1}};

    class_3965 ray(class_243 from, class_243 to) {
        return this.world.method_17742(new class_3959(from, to, class_3959.class_3960.field_17559, class_3959.class_242.field_1348, this.me));
    }

    /** A point of the block that is in view and in reach from there, or null. */
    class_3965 sight(class_243 eye, class_2338 p) {
        if (dist(eye, mid(p)) > 5.2) return null;
        for (double[] o : POINTS) {
            class_243 to = new class_243(bx(p) + o[0], by(p) + o[1], bz(p) + o[2]);
            class_3965 h = this.ray(eye, to);
            if (h.method_17783() == class_239.class_240.field_1332 && h.method_17777().equals(p) && dist(eye, h.method_17784()) <= 4.4) return h;
        }
        return null;
    }

    // ------------------------------------------------------------------ hands

    /** Takes such an item into the hand, from the inventory too. True when it is held. */
    boolean hold(Predicate<class_1799> want) {
        var inv = this.me.method_31548();
        if (want.test(this.me.method_6047())) return true;
        for (int i = 0; i < 9; i++) if (want.test(inv.method_5438(i))) {
            inv.method_61496(i);
            return true;
        }
        for (int i = 9; i < 36; i++) if (want.test(inv.method_5438(i))) {
            if (this.me.field_7512 != this.me.field_7498) return false;
            int free = inv.method_67532();
            for (int k = 0; k < 9; k++) if (blank(inv.method_5438(k))) { free = k; break; }
            this.click(i, free, class_1713.field_7791);
            inv.method_61496(free);
            return want.test(this.me.method_6047());
        }
        return false;
    }

    void click(int slot, int button, class_1713 type) {
        this.mc.field_1761.method_2906(this.me.field_7512.field_7763, slot, button, type, this.me);
    }

    int count(Predicate<class_1799> want) {
        int n = 0;
        for (int i = 0; i < 36; i++) if (want.test(this.me.method_31548().method_5438(i))) n += amount(this.me.method_31548().method_5438(i));
        return n + (want.test(this.me.method_6079()) ? amount(this.me.method_6079()) : 0);
    }

    boolean has(Predicate<class_1799> want) { return this.count(want) > 0; }

    /** Keeps a full stack type in the offhand (totem, shield). */
    void offhand(class_1792 item) {
        if (is(this.me.method_6079(), item) || this.me.field_7512 != this.me.field_7498) return;
        for (int i = 0; i < 36; i++) if (is(this.me.method_31548().method_5438(i), item)) {
            this.click(i < 9 ? i + 36 : i, 40, class_1713.field_7791);
            return;
        }
    }

    /** Uses the held item in the air. */
    void useHeld() {
        this.mc.field_1761.method_2919(this.me, class_1268.field_5808);
        this.me.method_6104(class_1268.field_5808);
    }

    /** Holds right click with the item until it is used up. */
    boolean consume(Predicate<class_1799> what) {
        if (!this.hold(what)) return false;
        if (!this.me.method_6115()) this.mc.field_1761.method_2919(this.me, class_1268.field_5808);
        this.use = true;
        return true;
    }

    /** Clicks the held item (or the bare block) onto a face of a block. */
    void clickBlock(class_2338 on, class_2350 face, class_1268 hand) {
        class_243 m = mid(on);
        class_243 p = new class_243(m.field_1352 + face.method_10148() * 0.5, m.field_1351 + face.method_10164() * 0.5, m.field_1350 + face.method_10165() * 0.5);
        if (this.mc.field_1761.method_2896(this.me, hand, new class_3965(p, face, on, false)).method_23665()) this.me.method_6104(hand);
    }

    private static final Set<String> BAD_FOOD = Set.of("rotten_flesh", "spider_eye", "poisonous_potato", "pufferfish", "chorus_fruit", "suspicious_stew", "chicken", "golden_apple", "enchanted_golden_apple");

    static boolean meal(class_1799 s) { return !blank(s) && s.method_57826(class_9334.field_50075) && !BAD_FOOD.contains(idOf(s)); }

    private boolean eating;

    private boolean hungry() {
        if (!this.autoEat.getValue()) return false;
        int food = this.me.method_7344().method_7586();
        if (food <= 13) this.eating = true;
        if (food >= 19 || !this.has(Bot::meal)) this.eating = false;
        if (!this.eating || !this.ground() || this.me.field_7512 != this.me.field_7498) return false;
        return this.consume(Bot::meal);
    }

    // ------------------------------------------------------------------ mining

    boolean minable(class_2338 p) {
        class_2680 s = this.see(p);
        return !s.method_26215() && s.method_26227().method_15769() && s.method_26214(this.world, p) >= 0 && !s.method_31709();
    }

    private int pause;

    /** Tools with this many uses left are not used up. */
    int saveTool() { return 8; }

    /** Takes the fastest tool. False when the block needs one we do not have. */
    boolean takeTool(class_2680 s) {
        int best = -1;
        float fast = 1.0f;
        boolean must = s.method_29291(), okay = !must;
        for (int i = 0; i < 36; i++) {
            class_1799 t = this.me.method_31548().method_5438(i);
            if (blank(t) || t.method_7963() && lifeLeft(t) <= this.saveTool()) continue;
            boolean fits = !must || t.method_7951(s);
            float v = t.method_7924(s) + (fits ? 0 : -100);
            if (v > fast + 0.01f || v > fast - 0.01f && i == this.me.method_31548().method_67532()) { fast = v; best = i; }
            if (fits && must && v > 0) okay = true;
        }
        if (best >= 0) {
            class_1799 want = this.me.method_31548().method_5438(best);
            this.hold(x -> x == want);
        }
        return okay;
    }

    /** 1 = gone, 0 = working on it, -1 = not in view or reach, -2 = no tool for it. */
    int mine(class_2338 p) {
        if (!this.minable(p)) return 1;
        class_3965 h = this.sight(this.eye(), p);
        if (h == null) return -1;
        if (!this.takeTool(this.see(p))) return -2;
        boolean aimed = this.lookAt(h.method_17784(), 60.0f);
        if (this.pause > 0) {
            // the game's short wait after every block runs while the camera is on its way
            this.pause--;
            this.mc.field_1761.method_2902(p, h.method_17780());
            minedAt = this.me.field_6012;
            return 0;
        }
        if (!aimed) return 0;
        boolean slow = this.see(p).method_26165(this.me, this.world, p) < 1.0f;
        this.mc.field_1761.method_2902(p, h.method_17780());
        this.me.method_6104(class_1268.field_5808);
        minedAt = this.me.field_6012;
        if (this.minable(p)) return 0;
        this.pause = slow ? 5 : 0;
        return 1;
    }

    // ------------------------------------------------------------------ walking

    private List<SbPath.Step> path;
    private int step, stuckFor, failedUntil;
    private double closest;
    private Object pathKey, failedKey;
    private final Map<Long, Integer> avoid = new HashMap<>();

    private static final Set<String> FILL = Set.of("cobblestone", "cobbled_deepslate", "dirt", "netherrack", "stone", "deepslate", "tuff", "andesite", "diorite", "granite", "end_stone", "blackstone", "basalt");

    static boolean filler(class_1799 s) { return !blank(s) && FILL.contains(idOf(s)); }

    /** May the way go through this block? */
    boolean mayDig(class_2338 p) { return true; }

    /**
     * One tick of walking to a spot. {@code key} names the goal: the way is planned again when it changes.
     * dig: may break blocks in the way and climb on its own blocks. part: also go as near as it gets.
     */
    Walk walk(Object key, Predicate<class_2338> goal, class_2338 hint, boolean dig, boolean part) {
        if ((this.ground() || this.wet()) && goal.test(this.feet())) {
            this.path = null;
            return Walk.THERE;
        }
        if (this.path == null || !key.equals(this.pathKey) || this.step >= this.path.size()) {
            if (key.equals(this.failedKey) && this.now < this.failedUntil) return Walk.NONE;
            if (!this.ground() && !this.wet()) return Walk.ON_WAY;
            SbPath.Rules r = new SbPath.Rules();
            r.scaffold = false;
            r.breakObstacles = dig;
            r.partial = part;
            r.stairs = dig;
            r.mayBreak = this::mayDig;
            boolean blocks = dig && this.has(Bot::filler);
            r.mayBuildPillar = p -> blocks;
            this.avoid.values().removeIf(t -> t < this.now);
            r.avoid = new HashSet<>(this.avoid.keySet());
            this.path = SbPath.find(this.world, this.feet(), goal, hint, r);
            this.pathKey = key;
            this.step = 0;
            this.stuckFor = 0;
            this.closest = 1.0e9;
            if (this.path == null) {
                this.failedKey = key;
                this.failedUntil = this.now + 60;
                return Walk.NONE;
            }
            if (this.path.isEmpty()) {
                this.path = null;
                return Walk.THERE;
            }
        }
        this.follow();
        return Walk.ON_WAY;
    }

    private String lastWalk = "";

    /** Self-test. */
    String debug() { return (this.path == null ? "no way" : this.step + "/" + this.path.size() + " " + this.path.get(Math.min(this.step, this.path.size() - 1)).pos().method_23854() + " stuck " + this.stuckFor) + " key " + this.pathKey + " failed " + this.failedKey + this.lastWalk; }

    /** In the middle of a jump or a climb: that comes first, everything else would let us fall again. */
    boolean climbing() {
        if (this.path == null || this.step >= this.path.size()) return false;
        if (this.path.get(this.step).move() != SbPath.Move.PILLAR && (this.ground() || this.wet())) return false;
        this.follow();
        return true;
    }

    boolean walking() { return this.path != null; }

    private void again(class_2338 bad) {
        this.avoid.put(keyOf(bad), this.now + 600);
        this.path = null;
    }

    /** A straight run to there, at any angle: floor all the way, the whole body fits, no lava close. */
    private boolean clearRun(double x, double z, int y) {
        double dx = x - this.me.method_23317(), dz = z - this.me.method_23321(), far = Math.hypot(dx, dz);
        int steps = (int) Math.ceil(far / 0.25);
        long lastOk = Long.MIN_VALUE;
        for (int i = 0; i <= steps; i++) {
            double px = this.me.method_23317() + dx * i / steps, pz = this.me.method_23321() + dz * i / steps;
            class_2338 c = at(px, y + 0.01, pz);
            if (keyOf(c) != lastOk) {
                if (!SbWorld.floor(this.world, side(c, class_2350.field_11033)) || SbWorld.nearLava(this.world, c) || SbWorld.water(this.see(c)) || SbWorld.door(this.see(c))) return false;
                lastOk = keyOf(c);
            }
            for (int k = 0; k < 4; k++) {
                class_2338 q = at(px + (k < 2 ? 0.36 : -0.36), y + 0.01, pz + (k % 2 == 0 ? 0.36 : -0.36));
                if (!SbWorld.passable(this.world, q) || !SbWorld.passable(this.world, side(q, class_2350.field_11036))) return false;
            }
        }
        return true;
    }

    /** Skips every step that a straight line makes needless: runs across the blocks, not along them. */
    private void cutCorners() {
        if (!this.ground() || this.wet() || this.now % 2 != 0) return;
        int y = by(this.feet()), end = this.step;
        for (int k = this.step; k < this.path.size() && k < this.step + 40; k++) {
            SbPath.Step s = this.path.get(k);
            if (s.move() != SbPath.Move.WALK || by(s.pos()) != y || !s.breaks().isEmpty()) break;
            end = k;
        }
        for (int k = end; k > this.step; k--) {
            class_2338 p = this.path.get(k).pos();
            if (!this.clearRun(bx(p) + 0.5, bz(p) + 0.5, y)) continue;
            this.step = k;
            this.closest = 1.0e9;
            this.stuckFor = 0;
            return;
        }
    }

    private void follow() {
        this.cutCorners();
        SbPath.Step s = this.path.get(this.step);
        class_2338 to = s.pos();
        for (class_2338 b : s.breaks()) {
            if (SbWorld.passable(this.world, b)) continue;
            int r = this.mine(b);
            if (r == 1 || r < 0) {
                // only seen from closer: step up to it once, then look for another way
                if (++this.stuckFor > 25) this.again(to);
                else if (dist(mid(b), this.eye()) > 2.0) { this.turn(this.yawTo(mid(b)), 20, 40); this.fwd = true; }
            }
            return;
        }
        double dx = bx(to) + 0.5 - this.me.method_23317(), dz = bz(to) + 0.5 - this.me.method_23321(), flat = Math.hypot(dx, dz), up = by(to) - this.me.method_23318();
        boolean firm = this.ground() || this.wet(), last = this.step == this.path.size() - 1;
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;

        if (s.move() == SbPath.Move.PILLAR) {
            class_2338 under = side(to, class_2350.field_11033);
            boolean open = this.see(under).method_45474();
            if (!open && this.ground() && Math.abs(up) < 0.6) { this.nextStep(); return; }
            if (!this.hold(Bot::filler)) { this.again(to); return; }
            class_243 v = this.me.method_18798();
            // first onto the middle of the block and standing still, else the jump drifts off it
            if (flat > 0.28 && this.ground()) { this.turn(yaw, 60, 60); this.fwd = Math.abs(class_3532.method_15393(yaw - this.me.method_36454())) < 40; this.sneak = true; this.climbs++; this.watch(flat, to); return; }
            this.turn(this.goalYaw, 89, 90);
            boolean down = this.me.method_36455() > 80;
            this.jump = this.ground() && down && open && Math.hypot(v.field_1352, v.field_1350) < 0.03;
            if (open && down && this.me.method_23318() > by(under) + 1.0) this.clickBlock(side(under, class_2350.field_11033), class_2350.field_11036, class_1268.field_5808);
            this.watch(Math.abs(up), to);
            return;
        }
        if (flat < (last ? 0.35 : 0.55) && Math.abs(up) < 0.75 && firm) { this.nextStep(); return; }
        // the wrong height: slipped off or could not get up
        if (firm && !this.wet() && up > 1.3) { this.again(to); return; }
        class_2680 door = this.see(to);
        if (SbWorld.door(door) && !SbWorld.doorOpen(door) && flat < 2.0) {
            if (this.lookAt(mid(to), 45) && this.now % 6 == 0) this.clickBlock(to, class_2350.field_11036, class_1268.field_5808);
            return;
        }
        // eyes wander a little while walking
        this.turn(yaw + (float) (Math.sin(this.now * 0.07) * 2.0 + Math.sin(this.now * 0.19) * 0.8), 12 + (float) Math.sin(this.now * 0.05) * 5, 32);
        float off = Math.abs(class_3532.method_15393(yaw - this.me.method_36454()));
        this.fwd = off < 50;
        this.jump = this.wet() ? up > -0.3 : s.move() == SbPath.Move.UP && this.ground() && flat < 1.5 && up > 0.4 && off < 30;
        this.run = (flat > 2.2 || !last && this.path.size() - this.step > 2) && off < 20 && s.move() != SbPath.Move.DOWN && this.me.method_7344().method_7586() > 6;
        this.watch(flat + Math.abs(up), to);
    }

    private void nextStep() {
        this.step++;
        this.stuckFor = 0;
        this.closest = 1.0e9;
        if (this.step >= this.path.size()) this.path = null;
    }

    private void watch(double far, class_2338 to) {
        if (far < this.closest - 0.05) {
            this.closest = far;
            this.stuckFor = 0;
        } else if (++this.stuckFor == 20) this.jump = true;
        else if (this.stuckFor > 40) this.again(to);
    }

    /** Walks until the block is in view and in reach, true when it is. */
    Walk reach(class_2338 b, boolean dig) {
        return this.walk(b, f -> dist(eyeAt(f), mid(b)) < 4.9 && !f.equals(b) && this.sight(eyeAt(f), b) != null, b, dig, false);
    }

    /** Collects drops lying around. True while it still walks to one. */
    boolean collect(double range, Predicate<class_1799> want) {
        class_1542 best = null;
        double least = range;
        for (class_1297 e : this.world.method_18112()) {
            if (!(e instanceof class_1542 i) || !want.test(i.method_6983()) || this.lost.contains(i.method_5628())) continue;
            double d = dist(spot(i), spot(this.me));
            if (d < least) { least = d; best = i; }
        }
        if (best == null) return false;
        class_1542 it = best;
        class_2338 p = at(it.method_23317(), it.method_23318() + 0.1, it.method_23321());
        Walk w = this.walk("item" + it.method_5628() + p.hashCode(), f -> Math.abs(bx(f) - bx(p)) + Math.abs(bz(f) - bz(p)) <= 0 && Math.abs(by(f) - by(p)) <= 1, p, true, false);
        // standing on it and still there, or nine seconds on the way: not worth it
        if (this.lastItem != it.method_5628()) { this.lastItem = it.method_5628(); this.itemSince = this.now; }
        if (w == Walk.NONE || this.now - this.itemSince > 180 || w == Walk.THERE && ++this.waited > 30) {
            this.lost.add(it.method_5628());
            this.waited = 0;
        }
        return true;
    }

    private final Set<Integer> lost = new HashSet<>();
    private int waited, lastItem = -1, itemSince;

    // ------------------------------------------------------------------ chests

    boolean unloading;
    class_2338 chest;
    private int chestWait, chestSlot = -1, chestLeft;
    private final Set<Long> fullChests = new HashSet<>();

    /** The nearest chest or barrel, null when there is none left with room. */
    class_2338 findChest(int range) {
        class_2338 best = null;
        double least = range;
        int cx = bx(this.feet()) >> 4, cz = bz(this.feet()) >> 4, r = (range >> 4) + 1;
        for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) for (class_2586 b : this.world.method_8497(x, z).method_12214().values()) {
            if (!(b instanceof class_2595 || b instanceof class_3719) || this.fullChests.contains(keyOf(b.method_11016()))) continue;
            double d = dist(mid(b.method_11016()), spot(this.me));
            if (d < least) { least = d; best = b.method_11016(); }
        }
        return best;
    }

    boolean packed() { return this.me.method_31548().method_7376() < 0; }

    /** What stays with you: tools, armour, food, building blocks for the way (one stack). */
    boolean keeps(class_1799 s) {
        return s.method_57826(class_9334.field_50072) || s.method_57826(class_9334.field_50075) || is(s, class_1802.field_8288) || is(s, class_1802.field_8639) || is(s, class_1802.field_8634);
    }

    /** Brings everything else to a chest. False = done or no chest with room left. */
    boolean unload() {
        this.unloading = true;
        var menu = this.me.field_7512;
        if (menu != this.me.field_7498) {
            this.doing = "Filling a chest";
            if (--this.chestWait > 0) return true;
            if (menu instanceof class_1707 || menu instanceof class_1733) {
                int size = menu.field_7761.size() - 36, fillers = 0;
                for (int i = size; i < size + 36; i++) {
                    class_1799 s = menu.field_7761.get(i).method_7677();
                    if (blank(s) || this.keeps(s) || filler(s) && fillers++ == 0) continue;
                    if (i == this.chestSlot && amount(s) == this.chestLeft) {
                        this.fullChests.add(keyOf(this.chest));
                        this.chest = null;
                        break;
                    }
                    this.chestSlot = i;
                    this.chestLeft = amount(s);
                    this.click(i, 0, class_1713.field_7794);
                    this.chestWait = 2;
                    return true;
                }
            }
            this.me.method_7346();
            this.chestSlot = -1;
            if (this.chest != null || this.findChest(48) == null) {
                this.unloading = false;
                return false;
            }
            return true;
        }
        if (this.chest == null) this.chest = this.findChest(48);
        if (this.chest == null) {
            this.unloading = false;
            return false;
        }
        this.doing = "Bringing items to the chest";
        Walk w = this.reach(this.chest, true);
        if (w == Walk.NONE) {
            this.fullChests.add(keyOf(this.chest));
            this.chest = null;
        } else if (w == Walk.THERE) {
            class_3965 h = this.sight(this.eye(), this.chest);
            if (h == null) return true;
            if (this.lookAt(h.method_17784(), 45) && --this.chestWait <= 0) {
                this.mc.field_1761.method_2896(this.me, class_1268.field_5808, h);
                this.chestWait = 12;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ searching blocks

    /** Looks through the loaded chunks around you, a few sections per tick. */
    final class Scan {
        final Predicate<class_2680> want;
        List<class_2338> hits = List.of();
        private List<class_2338> next = new ArrayList<>();
        private final ArrayDeque<int[]> todo = new ArrayDeque<>();
        private int restAt;
        boolean ready;

        Scan(Predicate<class_2680> want) { this.want = want; }

        void look(int range, int budget) {
            if (this.todo.isEmpty()) {
                if (Bot.this.now < this.restAt) return;
                class_2338 f = Bot.this.here();
                int r = (range >> 4) + 1, cx = bx(f) >> 4, cz = bz(f) >> 4;
                for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) for (int y = Bot.this.world.method_32891(); y <= Bot.this.world.method_31597(); y++)
                    if (Math.abs((y << 4) + 8 - by(f)) <= range + 8) this.todo.add(new int[]{x, y, z});
            }
            while (budget-- > 0 && !this.todo.isEmpty()) {
                int[] c = this.todo.poll();
                class_2818 chunk = Bot.this.world.method_8497(c[0], c[2]);
                class_2826 sec = chunk.method_12006()[c[1] - Bot.this.world.method_32891()];
                if (sec.method_38292() || !sec.method_19523(this.want)) continue;
                for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++)
                    if (this.want.test(sec.method_12254(x, y, z))) this.next.add(new class_2338((c[0] << 4) + x, (c[1] << 4) + y, (c[2] << 4) + z));
            }
            if (!this.todo.isEmpty()) return;
            this.hits = this.next;
            this.next = new ArrayList<>();
            this.ready = true;
            this.restAt = Bot.this.now + 20;
        }
    }

    /** The nearest of them that passes. */
    class_2338 nearest(List<class_2338> list, double range, Predicate<class_2338> okay) {
        class_2338 best = null;
        double least = range;
        class_243 from = spot(this.me);
        for (class_2338 p : list) {
            double d = dist(mid(p), from);
            if (d < least && okay.test(p)) { least = d; best = p; }
        }
        return best;
    }
}
