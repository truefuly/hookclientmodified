package hook.feature;

import hook.event.EventListener;
import hook.event.events.Render3DEvent;
import hook.event.events.TickEvent;
import hook.manager.Friends;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BindSetting;
import hook.module.setting.BooleanSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.Setting;
import hook.utils.MouseTurn;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import net.minecraft.class_638;
import net.minecraft.class_746;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_7923;
import net.minecraft.class_2846;
import net.minecraft.class_1268;
import net.minecraft.class_1294;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_1569;
import net.minecraft.class_1657;
import net.minecraft.class_1713;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_3959;
import net.minecraft.class_2680;
import net.minecraft.class_238;
import net.minecraft.class_3965;
import net.minecraft.class_239;
import net.minecraft.class_243;

/** What the Spear Mace Bot and the Cart Bot share: the enemy, a hand on the mouse, walking like a person, the inventory and staying alive. */
public abstract class FightBase extends Module {
    static final List<FightBase> ALL = new ArrayList<>();
    static final boolean LOG = Boolean.getBoolean("hook.duel.log");
    private static final boolean WHO = Boolean.getBoolean("hook.fight.who");
    final transient UiGlyph tile;
    private final transient Map<Setting, String> topics = new LinkedHashMap<>();
    private transient List<Setting> tuning = new ArrayList<>();
    private transient BooleanSetting more;

    final NumberSetting range = num("Fight Range", 8, 96, 48, 1, "How far away he looks for somebody to fight. He keeps after a player he is already fighting.");
    final BooleanSetting strafe = flag("Strafe", true, "Goes left and right in short bursts, like a person does");
    final BooleanSetting mobs = flag("Fight Mobs", false, "Also hostile mobs, good for practice");
    final BooleanSetting friends = Friends.setting(true, "Never fights players on your friends list");
    final NumberSetting eatAt = num("Golden Apple At", 4, 19, 13, 1, "Eats a golden apple at this much health");
    final BooleanSetting totems = flag("Keep A Totem", true, "Always a totem in your offhand, and one more ready in the hotbar");
    final BooleanSetting pearls = flag("Ender Pearls", true, "Pearls away when it gets dangerous, and to players who run");
    final BooleanSetting mend = flag("Mend Armor", true, "Repairs your armor with XP bottles when nobody is close");
    final NumberSetting hand = num("Mouse Speed", 40, 200, 110, 5, "How fast the camera turns. 110 is a quick player");

    class_746 me;
    class_638 world;
    class_1309 foe;
    int now;
    String doing = "Starting";
    final Random dice = new Random();
    private int lastAge = -1;
    private boolean stale;

    FightBase(String name, String text, String glyph) {
        super(name, text, -1, Category.BOTS);
        this.tile = UiGlyph.of(glyph);
        ALL.add(this);
    }

    static NumberSetting num(String name, double min, double max, double value, double step, String text) {
        NumberSetting n = new NumberSetting(name, min, max, value, step);
        n.setDescription(text);
        return n;
    }

    static BooleanSetting flag(String name, boolean on, String text) {
        return new BooleanSetting(name, on).setDescription(text);
    }

    // ------------------------------------------------------------------ the page in the menu

    final void topic(String title, Setting... list) {
        for (Setting s : list) {
            this.topics.put(s, title);
            this.addSetting(s);
        }
    }

    final void tuning(String title, Setting... list) {
        this.topic(title, list);
        this.tuning.addAll(List.of(list));
    }

    final void settingsDone() {
        this.more = this.moreSettings(this.tuning.toArray(new Setting[0]));
    }

    List<Object> page(List<Object> items) {
        Map<String, List<Setting>> main = new LinkedHashMap<>(), extra = new LinkedHashMap<>();
        for (Object o : items) {
            if (!(o instanceof Setting s) || s == this.more || s instanceof BindSetting k && k.isModuleKey()) continue;
            (this.tuning.contains(s) ? extra : main).computeIfAbsent(this.topics.getOrDefault(s, "Main"), k -> new ArrayList<>()).add(s);
        }
        List<Object> out = new ArrayList<>();
        main.forEach((title, list) -> out.add(new SettingTiles.Group(title, list, null, 0)));
        out.add(new SettingTiles.Group("More", List.of(), this.more, this.tuning.size()));
        extra.forEach((title, list) -> out.add(new SettingTiles.Group(title, list, null, 0)));
        return out;
    }

    /** For the menu: what it does right now. */
    String live() {
        return this.isEnabled() ? this.doing : null;
    }

    public static boolean anyOn() {
        for (FightBase b : ALL) if (b.isEnabled()) return true;
        return false;
    }

    /** One of them has an enemy in front of it. */
    public static boolean fighting() {
        for (FightBase b : ALL) if (b.isEnabled() && b.foe != null) return true;
        return false;
    }

    // ------------------------------------------------------------------ every tick

    /** First tick after switching on. */
    void begin() {
    }

    abstract void fight();

    /** Nobody to fight. */
    void rest() {
    }

    /** The bot stands in the middle of something that must not be broken off for an apple or the inventory. */
    boolean busy() {
        return false;
    }

    @Override
    public void onEnable() {
        this.lastAge = -1;
        this.me = null;
        this.doing = "Starting";
        for (FightBase b : ALL) if (b != this && b.isEnabled()) b.toggle();
        ClientBots.stopFighters();
        if (this.mc.field_1724 == null) this.stale = true; // saved as on: never starts by itself
        super.onEnable();
    }

    @Override
    public void onDisable() {
        this.letGo();
        this.looking = false;
        if (this.bagScreen != null && this.mc.field_1755 == this.bagScreen && this.mc.field_1724 != null) this.mc.field_1724.method_7346();
        this.bagScreen = null;
        this.jobs.clear();
        super.onDisable();
    }

    @EventListener
    public void onTick(TickEvent event) {
        if (this.stale) {
            this.stale = false;
            if (this.isEnabled()) this.toggle();
            return;
        }
        class_746 p = this.mc.field_1724;
        if (p == null || this.mc.field_1687 == null || this.mc.field_1761 == null) {
            if (this.isEnabled() && this.me != null) this.toggle(); // never fights by itself after joining somewhere
            return;
        }
        if (p.field_6012 == this.lastAge) return; // the event comes twice per tick
        this.lastAge = p.field_6012;
        boolean fresh = this.me != p;
        this.me = p;
        this.world = this.mc.field_1687;
        this.now++;
        this.wound = fresh ? 0.0 : this.wound * 0.97 + wrap(p.method_36454() - this.woundYaw);
        this.woundYaw = p.method_36454();
        this.fwd = this.back = this.left = this.right = this.jump = this.sneak = this.run = this.use = false;
        if (fresh) {
            this.foe = null;
            this.lastSeen = null;
            this.sawAt = -1000;
            this.jobs.clear();
            this.bagScreen = null;
            this.looking = false;
            this.eating = false;
            this.begin();
        }
        if (!p.method_5805()) {
            this.doing = "You died";
            this.letGo();
            return;
        }
        if (this.mc.field_1755 != null && this.mc.field_1755 != this.bagScreen && this.mc.field_1755 instanceof net.minecraft.class_465 && !this.ownScreen()) {
            this.doing = "Waiting until you close the inventory";
            this.letGo();
            return;
        }
        this.count();
        this.choose();
        this.track();
        this.watchPops();
        this.countLooks();
        if (this.bag()) { // hands on the inventory: no keys
            this.press();
            return;
        }
        if (this.foe == null) {
            this.doing = "Waiting for somebody to fight";
            if (!this.totem() && !this.eat(this.life() < 18) && !this.mendArmor()) this.rest();
        } else {
            if (LOG && this.foe != null) {
                double far = Math.max(0.5, this.flat()), wide = Math.toDegrees(Math.atan(0.3 / far));
                System.out.println(String.format(java.util.Locale.ROOT, "CARTTEST LOOKS %d OWN %.2f %.2f", this.now, this.me.method_36454(), this.me.method_36455()));
                System.out.println(String.format(java.util.Locale.ROOT, "CARTTEST EYES off %.1f wide %.1f high %.1f far %.1f soon %b pitch %.0f ground %b gone %b real %.0f dy %.1f doing %s", wrap(this.yawTo(this.foe.method_73189()) - this.me.method_36454()), wide, this.me.method_36455() - this.pitchTo(this.foe.method_73189().method_1031(0.0, 1.2, 0.0)), far, false, this.me.method_36455(), this.me.method_24828(), this.hidden() != null, this.off(this.foe.method_5829().method_1005()), this.foe.method_23318() - this.me.method_23318(), this.doing.replaceAll("[0-9].*|SlamBot.?|LoaderTest.?", "").trim()));
            }
            this.fight();
        }
        if (this.isEnabled()) this.press();
    }

    String testState() {
        return "";
    }

    boolean ownScreen() {
        return false;
    }

    void log(String text) {
        if (LOG) System.out.println("CARTTEST FB " + this.now + " " + text);
    }

    // ------------------------------------------------------------------ keys

    boolean fwd, back, left, right, jump, sneak, run, use;
    private boolean held;

    /** Ticks a key is held at least, the way fingers do it: no taps of a twentieth of a second, and one side goes up before the other comes down. */
    static final int FINGERS = Integer.getInteger("hook.fight.fingers", 2);
    int fingers = FINGERS;
    private final boolean[] keyDown = new boolean[4];
    private final int[] keyAt = new int[4];

    private void fingers() {
        boolean[] want = {this.fwd, this.back, this.left, this.right};
        if (FINGERS > 0 && this.foe != null && this.me.method_5805()) {
            boolean kept = false;
            for (int i = 0; i < 4; i++) {
                if (want[i] == this.keyDown[i]) continue;
                int t = this.now - this.keyAt[i];
                if (t >= 0 && t < (this.keyDown[i] ? this.fingers : 1)) {
                    want[i] = this.keyDown[i];
                    kept = true;
                }
            }
            for (int i = 0; i < 4; i++) if (want[i] && want[i ^ 1]) { // the one that is down already stays
                if (this.keyDown[i]) want[i ^ 1] = false;
                else want[i] = false;
            }
            if (kept && this.me.method_24828() && (want[0] || want[1] || want[2] || want[3])) { // never over an edge for it
                int f = (want[0] ? 1 : 0) - (want[1] ? 1 : 0), r = (want[3] ? 1 : 0) - (want[2] ? 1 : 0);
                if ((f != 0 || r != 0) && !this.safe(this.me.method_36454() + Math.toDegrees(Math.atan2(r, f)), 1.0, 3)) want = new boolean[]{this.fwd, this.back, this.left, this.right};
            }
        }
        for (int i = 0; i < 4; i++) if (want[i] != this.keyDown[i]) {
            this.keyDown[i] = want[i];
            this.keyAt[i] = this.now;
        }
        this.fwd = want[0];
        this.back = want[1];
        this.left = want[2];
        this.right = want[3];
        if (!this.fwd) this.run = false;
        if (LOG && this.foe != null) {
            String k = (this.fwd ? "W" : "") + (this.back ? "S" : "") + (this.left ? "A" : "") + (this.right ? "D" : "") + (this.jump ? "J" : "");
            System.out.println(String.format(java.util.Locale.ROOT, "CARTTEST KEYS %d %s d %.1f", this.now, k.isEmpty() ? "-" : k, this.flat()));
        }
    }

    private void press() {
        if (this.me != null) this.fingers();
        var o = this.mc.field_1690;
        o.field_1894.method_23481(this.fwd);
        o.field_1881.method_23481(this.back);
        o.field_1913.method_23481(this.left);
        o.field_1849.method_23481(this.right);
        o.field_1903.method_23481(this.jump);
        o.field_1832.method_23481(this.sneak);
        o.field_1867.method_23481(this.run);
        o.field_1904.method_23481(this.use);
        if (this.behind()) { // the game itself ignores this key behind an open screen
            if (!this.use && this.me != null && this.me.method_6115()) this.mc.field_1761.method_2897(this.me);
            else if (this.use && !this.me.method_6115() && this.now % 4 == 0) this.useHeld(class_1268.field_5808);
        }
        this.held = true;
    }

    /** Are you in the chat, in the pause menu or in one of our screens while the bot fights on? */
    boolean behind() {
        return this.mc.field_1755 != null && this.mc.field_1755 != this.bagScreen && hookbots.BotScreens.harmless(this.mc.field_1755);
    }

    void letGo() {
        if (!this.held) return;
        this.fwd = this.back = this.left = this.right = this.jump = this.sneak = this.run = this.use = false;
        this.press();
        this.held = false;
    }

    // ------------------------------------------------------------------ the enemy

    private static final double KEEPS = Double.parseDouble(System.getProperty("hook.fight.keeps", "96"));

    private boolean okay(class_1297 e) {
        if (!(e instanceof class_1309 l) || e == this.me || !l.method_5805() || l.method_31481() || e.method_5739(this.me) > (e == this.foe ? Math.max(this.range.getValue(), KEEPS) : this.range.getValue())) return false; // whoever he fights already does not get away with one pearl
        if (e instanceof class_1657 p) {
            if (p.method_68878() || p.method_7325() || Friends.skip(this.friends, p)) return false;
            return !(p.method_5767() && this.bare(p));
        }
        return this.mobs.getValue() && e instanceof class_1569;
    }

    private boolean bare(class_1309 p) {
        for (class_1304 s : new class_1304[]{class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166}) if (!p.method_6118(s).method_7960()) return false;
        return true;
    }

    private void choose() {
        if (this.foe != null && !this.okay(this.foe)) this.foe = null;
        if (this.foe != null && this.now % 10 != 0) return;
        class_1309 best = null;
        double least = 1.0e9;
        for (class_1297 e : this.world.method_18112()) {
            if (!this.okay(e)) continue;
            double d = e.method_5739(this.me) - (e == this.foe ? 3.0 : 0.0) + (e instanceof class_1657 ? 0.0 : 6.0);
            if (d < least) {
                least = d;
                best = (class_1309) e;
            }
        }
        this.foe = best;
    }

    private int trackedId = -1;
    private final class_243[] trail = new class_243[12];
    /** Blocks per tick, a little smoothed, and the last step alone. */
    class_243 foeMove = class_243.field_1353, foeStep = class_243.field_1353;
    int foeAir;

    private void track() {
        if (this.foe == null) {
            this.trackedId = -1;
            return;
        }
        class_243 at = this.foe.method_73189();
        if (this.trackedId != this.foe.method_5628()) {
            this.trackedId = this.foe.method_5628();
            java.util.Arrays.fill(this.trail, at);
            this.foeMove = this.foeStep = class_243.field_1353;
            this.foeAir = 0;
        }
        System.arraycopy(this.trail, 0, this.trail, 1, this.trail.length - 1);
        this.trail[0] = at;
        this.foeStep = at.method_1020(this.trail[1]);
        if (this.foeStep.method_1033() > 4.0) { // a pearl
            java.util.Arrays.fill(this.trail, at);
            this.foeStep = this.foeMove = class_243.field_1353;
            return;
        }
        this.foeMove = this.foeMove.method_1021(0.5).method_1019(this.foeStep.method_1021(0.5));
        this.foeAir = this.foe.method_24828() ? 0 : this.foeAir + 1;
    }

    private static final double BRAKE = Double.parseDouble(System.getProperty("hook.fight.brake", "0"));

    /** Where their feet are in this many ticks. */
    class_243 later(int ticks) {
        class_243 p = this.foe.method_73189();
        double x = this.foeMove.field_1352, z = this.foeMove.field_1350, y = this.foeAir > 0 ? this.foeStep.field_1351 : 0.0, px = p.field_1352, py = p.field_1351, pz = p.field_1350;
        double keep = this.foeAir > 0 ? 0.93 : 0.97;
        for (int i = 0; i < ticks; i++) {
            px += x;
            pz += z;
            double fast = Math.hypot(x, z), slower = this.foeAir == 0 && BRAKE > 0.0 && fast > 0.3 ? (0.3 + (fast - 0.3) * BRAKE) / fast : 1.0; // nobody runs faster than that: the rest is a dash, and the ground takes it away
            x *= keep * slower;
            z *= keep * slower;
            if (this.foeAir > 0) {
                y = (y - 0.08) * 0.98;
                double ny = py + y;
                if (y < 0.0 && !WalkPath.open(this.world, class_2338.method_49637(px, ny, pz))) y = 0.0;
                else py = ny;
            }
        }
        return new class_243(px, py, pz);
    }

    class_238 boxAt(class_243 feet) {
        return this.foe.method_5829().method_997(feet.method_1020(this.foe.method_73189()));
    }

    /** Cobweb this body hangs in, null = none. */
    class_2338 webOn(class_1309 who) {
        class_238 b = who.method_5829();
        for (int y = (int) Math.floor(b.field_1322 + 0.01); y <= (int) Math.floor(b.field_1325 - 0.01); y++) for (int x = (int) Math.floor(b.field_1323 + 0.01); x <= (int) Math.floor(b.field_1320 - 0.01); x++) for (int z = (int) Math.floor(b.field_1321 + 0.01); z <= (int) Math.floor(b.field_1324 - 0.01); z++) {
            class_2338 p = new class_2338(x, y, z);
            if (this.world.method_8320(p).method_27852(net.minecraft.class_2246.field_10343)) return p;
        }
        return null;
    }

    private static long digAt;

    /** A bot breaks a block right now: the game must not stop it because the mouse button is up. */
    public static boolean digs() {
        return System.nanoTime() - digAt < 150_000_000L;
    }

    void dig(class_2338 p, class_2350 side) {
        digAt = System.nanoTime();
        if (this.mc.field_1761.method_2902(p, side)) this.me.method_6104(class_1268.field_5808);
    }

    /** When the enemy lost a totem the last time. */
    int foePopAt = -1000;
    private int foeTotems;

    private void watchPops() {
        int n = this.foe == null ? 0 : (totem(this.foe.method_6079()) ? 1 : 0) + (totem(this.foe.method_6047()) ? 1 : 0);
        if (this.foe != null && n < this.foeTotems && this.foe.method_6032() < 4.0F) {
            this.foePopAt = this.now;
            this.log("they popped");
        }
        this.foeTotems = n;
    }

    class_243 eye() {
        return this.me.method_33571();
    }

    static double near(class_243 from, class_238 b) {
        double x = Math.max(0.0, Math.max(b.field_1323 - from.field_1352, from.field_1352 - b.field_1320)), y = Math.max(0.0, Math.max(b.field_1322 - from.field_1351, from.field_1351 - b.field_1325)), z = Math.max(0.0, Math.max(b.field_1321 - from.field_1350, from.field_1350 - b.field_1324));
        return Math.sqrt(x * x + y * y + z * z);
    }

    double gap() {
        return near(this.eye(), this.foe.method_5829());
    }

    double flat() {
        return Math.hypot(this.foe.method_23317() - this.me.method_23317(), this.foe.method_23321() - this.me.method_23321());
    }

    static class_243 dir(double yaw, double pitch) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch), c = Math.cos(p);
        return new class_243(-Math.sin(y) * c, -Math.sin(p), Math.cos(y) * c);
    }

    /** How far away the crosshair meets the enemy, 99 = not on them. */
    double crosshair(double reach, double wider) {
        class_243 e = this.eye(), to = e.method_1019(dir(this.me.method_36454(), this.me.method_36455()).method_1021(reach));
        class_238 b = this.foe.method_5829().method_1014(wider);
        class_243 at = b.method_1006(e) ? e : b.method_992(e, to).orElse(null);
        if (at == null || this.clip(e, at).method_17783() == class_239.class_240.field_1332) return 99.0;
        return e.method_1022(at);
    }

    class_3965 clip(class_243 from, class_243 to) {
        return this.world.method_17742(new class_3959(from, to, class_3959.class_3960.field_17558, class_3959.class_242.field_1348, this.me));
    }

    boolean sees() {
        class_243 e = this.eye();
        return this.clip(e, this.foe.method_33571()).method_17783() != class_239.class_240.field_1332 || this.clip(e, this.foe.method_73189().method_1031(0.0, 0.3, 0.0)).method_17783() != class_239.class_240.field_1332;
    }

    /** A shield up, and it covers us. */
    boolean blocks() {
        if (!this.foe.method_6039()) return false;
        class_243 look = dir(this.foe.method_5791(), 0.0);
        return (this.me.method_23317() - this.foe.method_23317()) * look.field_1352 + (this.me.method_23321() - this.foe.method_23321()) * look.field_1350 > 0.0;
    }

    // ------------------------------------------------------------------ the hand on the mouse

    final MouseTurn.Hand mouse = new MouseTurn.Hand(!"0".equals(System.getProperty("hook.fight.sure")));
    private final MouseTurn.Rest rest = new MouseTurn.Rest();
    private final hook.utils.NoSpin spin = new hook.utils.NoSpin();
    private double goalYaw, goalPitch, driftYaw, driftPitch;
    private boolean looking;
    private int lookAt = -10;
    private long frameAt, tickAt;

    void look(double yaw, double pitch) {
        this.look(yaw, pitch, 1.0);
    }

    /** Where to look from now on; the camera gets there frame by frame. */
    void look(double yaw, double pitch, double faster) {
        pitch = Math.max(-90.0, Math.min(90.0, pitch));
        boolean hurry = this.must;
        if (WHO) {
            StackTraceElement[] by = new Throwable().getStackTrace();
            StringBuilder who = new StringBuilder();
            for (int i = 1; i < Math.min(5, by.length); i++) who.append(' ').append(by[i].getLineNumber());
            this.log("WANTS " + this.now + " " + Math.round(wrap(yaw)) + " " + Math.round(pitch) + " x" + faster + " " + hurry + who);
        }
        if (this.keepsLooking(yaw, pitch)) return;
        double half = wrap(yaw - this.me.method_36454());
        // nearly half around, and he has just turned that way: back the way he came, not once around himself
        if (UNWIND > 0.0 && !hurry && Math.abs(half) > 128.0 && half * this.wound > 0.0 && Math.abs(this.wound + half) > 240.0) {
            this.backs++;
            yaw = wrap(this.me.method_36454() - Math.signum(half) * 130.0);
        }
        double dy = wrap(yaw - this.goalYaw), dp = pitch - this.goalPitch, jumped = Math.hypot(dy, dp), way = Math.hypot(wrap(yaw - this.me.method_36454()), pitch - this.me.method_36455());
        boolean fresh = !this.looking || this.now - this.lookAt > 2;
        double turn = wrap(yaw - this.me.method_36454());
        if (Math.abs(turn) * (STEER > 0.0 ? Math.cos(Math.toRadians(this.me.method_36455())) : 1.0) > 38.0) { // looking down, much yaw is only a small turn
            this.bigAt = this.now;
            this.bigTurn = turn;
        }
        if (fresh) {
            if (!this.mouse.flows()) {
                this.mouse.stop();
                this.rest.clear();
            }
            if (System.nanoTime() - this.frameAt > 60_000_000L) this.frameAt = System.nanoTime();
        }
        // rushing past: the same way as a tick ago, the hand is already moving and only keeps going
        boolean rushes = FOLLOW > 0.0 && !fresh && jumped >= 12.0 && jumped < 75.0 && this.jumpSize > 4.0 && dy * this.jumpYaw + dp * this.jumpPitch > 0.7 * jumped * this.jumpSize;
        this.jumpYaw = dy;
        this.jumpPitch = dp;
        this.jumpSize = jumped;
        if (fresh || jumped > 12.0 && !rushes) this.mouse.start(this.hand.getValue() * faster, way);
        // a target that moves: the hand goes along instead of running after it
        boolean follows = !fresh && (jumped < 12.0 || rushes);
        this.driftYaw = follows ? dy : 0.0;
        this.driftPitch = follows ? dp : 0.0;
        this.goalYaw = yaw;
        this.goalPitch = pitch;
        this.looking = true;
        this.lookAt = this.now;
        this.tickAt = System.nanoTime();
        if (System.nanoTime() - this.frameAt > 40_000_000L) this.glide(); // few frames: the tick moves the camera
    }

    /** So many ticks a half turn is stuck to before the next one the other way. 0 = none. */
    private static final int STICK = Integer.getInteger("hook.fight.stick", 13), STICKMOST = Integer.getInteger("hook.fight.stickmost", 9);
    /** The same for a look up or down. */
    private static final int STICKUP = Integer.getInteger("hook.fight.stickup", 1);
    /** Somebody high above or far below is only watched from the edge of the picture: the view does not go steeper than this for it. */
    private static final double LEVEL = Double.parseDouble(System.getProperty("hook.fight.level", "54"));
    /** This look can not wait: a hit is due, or something comes down on him. Counts for one call. */
    boolean must;
    private int stuckAt = -100, stuckFor;
    int stuck;

    /**
     * He has just turned around, and now he would turn again: nobody who knows what he does looks there and straight back. What was decided
     * is gone through with, and the next turn comes a moment later, unless it can not wait.
     */
    private boolean keepsLooking(double yaw, double pitch) {
        boolean urgent = this.must;
        this.must = false;
        if (STICK <= 0 || !this.sticks()) return false;
        double steep = Math.cos(Math.toRadians(Math.min(Math.abs(this.me.method_36455()), Math.abs(pitch)))), turn = Math.hypot(wrap(yaw - this.me.method_36454()) * steep, STICKUP > 0 ? pitch - this.me.method_36455() : 0.0);
        boolean other = this.looking && this.now - this.lookAt <= 2 && Math.hypot(wrap(yaw - this.goalYaw) * steep, STICKUP > 0 ? pitch - this.goalPitch : 0.0) > 70.0;
        if (!urgent && other && turn > 70.0 && this.now - this.stuckAt < STICK && this.stuckFor < STICKMOST) {
            this.stuckFor++;
            this.stuck++;
            this.lookAt = this.now;
            this.driftYaw = this.driftPitch = 0.0;
            this.tickAt = System.nanoTime();
            if (System.nanoTime() - this.frameAt > 40_000_000L) this.glide();
            return true;
        }
        if (turn > 70.0 && (other || !this.looking || this.now - this.lookAt > 2)) {
            this.stuckAt = this.now;
            this.stuckFor = 0;
        }
        return false;
    }

    /** Whether this bot goes through with a turn. */
    boolean sticks() {
        return false;
    }

    private static final double FOLLOW = Double.parseDouble(System.getProperty("hook.fight.follow", "1")), LEAD = Double.parseDouble(System.getProperty("hook.fight.lead", "0.8"));
    private double jumpYaw, jumpPitch, jumpSize;

    /** A quiet hand: looks around less and less far. */
    private static final boolean QUIET = !"0".equals(System.getProperty("hook.fight.quiet"));
    private static final double GAZE = Double.parseDouble(System.getProperty("hook.fight.gaze", "1"));
    private double restYaw, restPitch, slack = 8.0, waveA = Math.random() * 6.0, waveB = Math.random() * 6.0;
    private int gazeAt = -100, gazeNext;
    private double watchedYaw, bigTurn;
    private int bigAt = -100;

    /**
     * Eyes on them the way people do it: a look, then the view rests somewhere near while the hand does other things, then the next look.
     * Somebody high above or far below is seen from the corner of the eye. Only in the last moments before a hit the crosshair is on the body.
     *
     * @param due ticks until the crosshair has to be on them
     */
    /** Ticks the server is ahead of the picture: only for what the server itself aims, like a raised spear. */
    int ahead;

    /** How far they are from the eyes along the view, at the place where the server has them already. */
    double serverSees(double reach, int ticks) {
        class_243 e = this.eye(), to = e.method_1019(dir(this.me.method_36454(), this.me.method_36455()).method_1021(reach));
        class_238 b = this.boxAt(this.later(ticks));
        class_243 at = b.method_1006(e) ? e : b.method_992(e, to).orElse(null);
        return at == null || this.clip(e, at).method_17783() == class_239.class_240.field_1332 ? 99.0 : e.method_1022(at);
    }

    void watch(double lowest, double highest, int due) {
        if (due > 6 && this.runsOn()) { // the eyes stay where he runs
            this.fleeYaw = wrap(this.fleeYaw + clamp(wrap(this.away() - this.fleeYaw), -7.0, 7.0));
            this.lookAlong(this.fleeYaw, 5.0);
            return;
        }
        class_243 gone = this.hidden();
        class_238 box = this.boxAt(gone == null ? this.later(1 + this.ahead) : gone);
        class_243 landing = gone == null && due > 6 ? this.pearlGuess() : null;
        if (landing != null) box = this.boxAt(landing);
        if (gone != null || landing != null) due = 99;
        if (GAZE <= 0.0 || due <= 6) {
            this.gazeAt = -100;
            class_243 v = this.me.method_18798();
            if (LEAD > 0.0 && v.field_1351 < -0.35) box = box.method_997(v.method_1021(-LEAD)); // falling fast: where they are seen from a moment later
            class_243 at = this.aimAt(box, lowest, highest);
            this.must = true;
            this.look(this.shortWay(at, due), this.pitchTo(at), 1.0);
            return;
        }
        class_243 body = new class_243((box.field_1323 + box.field_1320) / 2, box.field_1322 + (box.field_1325 - box.field_1322) * 0.7, (box.field_1321 + box.field_1324) / 2);
        double yaw = this.shortWay(body, due), pitch = this.pitchTo(body), far = this.gap();
        boolean above = FIXED > 0.0 && !this.me.method_24828() && pitch > 0.0 && this.me.method_23318() > this.foe.method_23318() + 2.0; // from the air the eyes stay on them all the way down
        double level = above ? Math.max(LEVEL, Math.min(86.0, pitch - FIXED)) : LEVEL;
        if (level < 90.0 && Math.abs(pitch) > level) {
            if (Math.hypot(body.field_1352 - this.me.method_23317(), body.field_1350 - this.me.method_23321()) < 2.5 && Math.abs(wrap(yaw - this.me.method_36454())) > 25.0) yaw = this.me.method_36454(); // over the head: no turning around for it
            pitch = Math.signum(pitch) * level;
        } else if (Math.abs(pitch) > 14.0) pitch -= Math.signum(pitch) * Math.min(8.0, (Math.abs(pitch) - 14.0) * 0.4); // the horizon stays in the picture
        double beneath = Math.abs(pitch) > 40.0 ? 0.0 : this.eyesBelow() * clamp((far - 2.2) / 3.0, 0.0, 1.0);
        pitch += beneath;
        boolean steers = STEER > 0.0 && !Double.isNaN(this.steerYaw) && Math.abs(pitch) > 48.0;
        if (steers) yaw = this.steerYaw; // falling: the eyes are over them anyway, the view points to where we want to get
        this.steerYaw = Double.NaN;
        if (!steers) pitch = this.lazy(pitch, above ? Math.min(NOD, 6.0) : far < 3.0 ? NOD * 0.8 : NOD);
        double flatter = STEER > 0.0 ? Math.cos(Math.toRadians(this.me.method_36455())) : 1.0;
        double off = Math.hypot(wrap(yaw - this.me.method_36454()) * flatter, pitch - this.me.method_36455()), back = wrap(yaw - this.me.method_36454()) * flatter;
        if (steers && Math.abs(back) > 30.0 * flatter) off = Math.max(off, 22.0);
        if (CALM && this.now - this.bigAt < 9 && back * this.bigTurn < 0.0 && Math.abs(back) > 25.0) { // just turned here: nobody swings straight back again
            double pace = far < 5.0 ? 9.0 : 2.0; // close to them the eyes come back at once, only not in one jerk
            this.look(this.me.method_36454() + Math.signum(back) * Math.min(Math.abs(back) * 0.35, pace), this.me.method_36455() + clamp((pitch - this.me.method_36455()) * 0.3, -4.0, 4.0), far < 5.0 ? 0.9 : 0.5);
            return;
        }
        if (this.now - this.gazeAt > 3) { // nothing was watched until now: starts from where the view is
            this.restYaw = this.me.method_36454();
            this.restPitch = this.me.method_36455();
            this.watchedYaw = yaw;
            this.gazeNext = this.now + 1 + this.dice.nextInt(3);
        }
        this.gazeAt = this.now;
        if (off > this.slack * GAZE && this.now >= this.gazeNext || off > 21.0) {
            double lead = clamp(wrap(yaw - this.watchedYaw), -6.0, 6.0) * 2.0; // to where they are going
            this.restYaw = yaw + lead + this.dice.nextGaussian() * ((QUIET ? 0.9 : CALM ? 1.6 : 3.2) + beneath * 0.25);
            this.restPitch = clamp(pitch + this.dice.nextGaussian() * ((QUIET ? 1.1 : 2.4) + beneath * 0.12) + 1.5, -89.0, 89.0);
            this.slack = (far < 5.0 ? 6.0 : 5.0) + (QUIET ? 2.5 : 0.0) + this.dice.nextDouble() * 7.0;
            this.gazeNext = this.now + (QUIET ? 10 : CALM ? 8 : 5) + this.dice.nextInt(8);
        } else { // the hand goes along a little, never all the way
            this.restYaw += clamp(wrap(yaw - this.watchedYaw), -8.0, 8.0) * 0.4;
            this.restPitch += clamp(pitch - this.restPitch, -1.0, 1.0) * 0.12;
        }
        this.watchedYaw = yaw;
        // nothing is due: a wide look takes its time, the hand only hurries when there is a reason
        double wide = Math.hypot(wrap(this.restYaw - this.me.method_36454()) * flatter, this.restPitch - this.me.method_36455());
        this.look(this.restYaw, this.restPitch, EASE > 0.0 && wide > 20.0 ? Math.min(0.7, this.pace(wide, Math.min(due - 2.0, EASE * (4.0 + wide / 13.0)))) : 0.7);
    }

    /** Nothing to aim at: the head goes up or down only as far as it takes to have them in the picture, it does not nod after every step of theirs. 0 = off. */
    private static final double NOD = Double.parseDouble(System.getProperty("hook.fight.nod", "14"));

    private static final double FIXED = Double.parseDouble(System.getProperty("hook.fight.fixed", "0"));

    private double lazy(double pitch, double wide) {
        double now = this.me.method_36455();
        return NOD <= 0.0 || Math.abs(now) > 62.0 && FIXED <= 0.0 ? pitch : clamp(now, pitch - wide, pitch + wide);
    }

    private static final double EASE = Double.parseDouble(System.getProperty("hook.fight.ease", "1"));

    /** How fast the hand has to be to turn that far in so many ticks. */
    double pace(double way, double ticks) {
        return clamp(0.88 * (0.07 + 0.0155 * Math.sqrt(Math.max(0.0, way))) / (Math.max(1.0, ticks) * 0.05), 0.35, 1.25);
    }

    private static final double STEEP = Double.parseDouble(System.getProperty("hook.fight.steep", "1"));

    /** Right above or below them it takes no half turn to have them in the crosshair: only as far around as needed. */
    double shortWay(class_243 at, int due) {
        double yaw = this.yawTo(at);
        if (STEEP <= 0.0 || Math.abs(this.pitchTo(at)) < 58.0) return yaw;
        double flat = Math.hypot(at.field_1352 - this.me.method_23317(), at.field_1350 - this.me.method_23321()), turn = wrap(yaw - this.me.method_36454());
        double wide = flat < 0.2 ? 180.0 : Math.toDegrees(Math.asin(Math.min(1.0, 0.2 / flat)));
        double takes = STEEP > 1.0 ? 0.0 : Math.abs(turn) * 37.5 / this.mouse.top; // ticks the hand needs for it
        if (due > 3 + takes && flat < 1.8 && Math.abs(turn) > 16.0) return wrap(this.me.method_36454() + Math.signum(turn) * 16.0); // still high above: they are in the picture anyway, no spinning around their head
        return Math.abs(turn) <= wide ? this.me.method_36454() : wrap(yaw - Math.signum(turn) * wide);
    }

    /** Degrees below them where the eyes rest between two actions: on the ground in front of their feet, where the next block goes. */
    double eyesBelow() {
        return 0.0;
    }

    static final double STEER = Double.parseDouble(System.getProperty("hook.fight.steer", "0"));
    /** For one call of watch: looking down, the view turns that way. */
    double steerYaw = Double.NaN;

    private int pearlId = -1, pearlFor;
    private double missX, missZ;

    /** Their pearl is in the air: after a moment the eyes go over to about where it comes down. A guess, a block or so off. */
    private class_243 pearlGuess() {
        for (class_1297 e : this.world.method_18112()) {
            if (!(e instanceof net.minecraft.class_1684 p) || p.method_24921() != this.foe) continue;
            if (p.method_5628() != this.pearlId) {
                this.pearlId = p.method_5628();
                this.pearlFor = 0;
                this.missX = this.dice.nextGaussian() * 0.9;
                this.missZ = this.dice.nextGaussian() * 0.9;
            }
            if (++this.pearlFor < 6) return null;
            class_243 at = p.method_73189(), v = p.method_18798(), foe = this.foe.method_73189();
            for (int i = 0; i < 50; i++) {
                v = v.method_1031(0.0, -0.03, 0.0).method_1021(0.99);
                class_243 to = at.method_1019(v);
                class_3965 h = this.clip(at, to);
                if (h.method_17783() == class_239.class_240.field_1332) {
                    double k = clamp(1.0 - i / 24.0, 0.25, 1.0), wide = Math.min(1.0, i / 12.0);
                    class_243 land = h.method_17784();
                    return new class_243(foe.field_1352 + (land.field_1352 + this.missX * wide - foe.field_1352) * k, foe.field_1351 + (land.field_1351 - foe.field_1351) * k, foe.field_1350 + (land.field_1350 + this.missZ * wide - foe.field_1350) * k);
                }
                at = to;
            }
        }
        return null;
    }

    private static final boolean SIGHT = !"0".equals(System.getProperty("hook.fight.sight"));
    private class_243 lastSeen, guess;
    private int sawAt = -1000, guessUntil, sawTick = -1;
    private boolean inSight;

    /** Head, chest or feet can be seen from here. */
    private boolean visibleNow() {
        if (this.sawTick == this.now) return this.inSight;
        this.sawTick = this.now;
        class_238 b = this.foe.method_5829();
        double x = (b.field_1323 + b.field_1320) / 2, z = (b.field_1321 + b.field_1324) / 2, h = b.field_1325 - b.field_1322;
        this.inSight = false;
        for (double y : new double[]{0.9, 0.5, 0.1}) if (this.clip(this.eye(), new class_243(x, b.field_1322 + h * y, z)).method_17783() == class_239.class_240.field_1333) this.inSight = true;
        if (this.inSight) {
            this.sawAt = this.now;
            this.lastSeen = this.foe.method_73189();
            this.guess = null;
        }
        return this.inSight;
    }

    private int glanceAt = -1000;

    /** Somebody who walks looks where he walks; somebody who stands keeps his view. The point is as low as feet. */
    private class_243 ahead() {
        class_243 v = this.me.method_18798(), at = this.me.method_73189();
        double l = v.method_37267();
        if (l > 0.09) return at.method_1031(v.field_1352 / l * 7.0, 0.0, v.field_1350 / l * 7.0);
        double yaw = Math.toRadians(this.me.method_36454());
        return at.method_1031(-Math.sin(yaw) * 7.0, 0.0, Math.cos(yaw) * 7.0);
    }

    /** Eyes do not go through walls: where he was last seen, later about where the noise comes from. Null = in sight. */
    class_243 hidden() {
        if (!SIGHT || this.foe == null || this.visibleNow() || this.now - this.sawAt <= 3) return null;
        if (this.lastSeen != null && this.now - this.sawAt < 14) return this.lastSeen;
        if (this.now >= this.glanceAt + 13) this.glanceAt = this.now + 45 + this.dice.nextInt(50);
        if (this.now < this.glanceAt) return this.ahead(); // eyes on the own way, with a short look over now and then
        if (this.guess == null || this.now >= this.guessUntil) {
            double wide = Math.min(5.0, 0.8 + this.flat() * 0.28);
            this.guess = this.foe.method_73189().method_1031(this.dice.nextGaussian() * wide, 0.0, this.dice.nextGaussian() * wide);
            this.guessUntil = this.now + 22 + this.dice.nextInt(30);
        }
        return this.guess;
    }

    /** The view of somebody who runs somewhere: not on a rail, it swings a little. */
    void lookAlong(double yaw, double pitch) {
        pitch = this.lazy(pitch, NOD);
        double k = GAZE <= 0.0 ? 0.0 : GAZE;
        this.look(yaw + k * (4.5 * Math.sin(this.now * 0.061 + this.waveA) + 2.5 * Math.sin(this.now * 0.143 + this.waveB)), pitch + k * (2.6 * Math.sin(this.now * 0.047 + this.waveB) + 1.2 * Math.sin(this.now * 0.17 + this.waveA)), 0.5);
    }

    /** Ticks until the arm is ready and they are in reach. */
    int armDue(double gap) {
        double load = this.me.method_7261(0.5F), full = this.me.method_7279();
        return (int) Math.ceil(Math.max(Math.max(0.0, 0.94 - load) * full, (gap - 3.3) / 0.25));
    }

    private final java.util.Map<String, Integer> awayWhy = new java.util.TreeMap<>();
    private final java.util.Map<String, Integer> didWhat = new java.util.TreeMap<>();
    private String handWas = "";
    private int handSince;
    private int seenTicks, nearTicks, midTicks, maceTicks, spearTicks, shieldTicks;

    /** For tests: how often the crosshair is on them, and what the hand shows. */
    private void countLooks() {
        if (!LOG || this.foe == null || this.flat() > 25.0) return;
        this.seenTicks++;
        this.didWhat.merge(this.doing.replaceAll("[0-9].*|SlamBot.?|LoaderTest.?", "").trim(), 1, Integer::sum);
        double off = this.off(this.foe.method_5829().method_1005());
        if (off < 6.0) this.nearTicks++;
        else if (off < 20.0) this.midTicks++;
        else this.awayWhy.merge(this.doing.replaceAll("[0-9].*|SlamBot.?|LoaderTest.?", "").trim(), 1, Integer::sum);
        class_1799 s = this.me.method_6047();
        this.countDoubts(s);
        if (!id(s).equals(this.handWas)) {
            this.log("hand " + this.handWas + " for " + (this.now - this.handSince) + ", now " + id(s) + " | " + this.doing);
            this.handWas = id(s);
            this.handSince = this.now;
        }
        if (id(s).equals("mace")) this.maceTicks++;
        if (spear(s)) this.spearTicks++;
        if (id(s).equals("shield")) this.shieldTicks++;
    }

    private int handIdle, viewFlips, mindFlips, turnAt, usedAt, handCount;
    private double turnSum, yawWas;
    private String mindWas = "", mindBefore = "", turnFor = "";
    private int mindSince;

    /** For tests: an item taken into the hand and put away unused, a big turn that is taken back at once, a plan dropped after a moment. */
    private void countDoubts(class_1799 s) {
        if (this.me.field_6252 || this.me.method_6115() || s.method_7947() != this.handCount && id(s).equals(this.handWas)) this.usedAt = this.now;
        this.handCount = s.method_7947();
        if (!id(s).equals(this.handWas) && this.now - this.handSince <= 9 && this.usedAt < this.handSince && !this.handWas.isEmpty() && !this.handWas.endsWith("sword") && !this.handWas.equals("air")) {
            this.handIdle++;
            this.log("DOUBT hand " + this.handWas + " unused, " + this.doing);
        }
        String mind = this.doing.replaceAll("[0-9].*|SlamBot.?|LoaderTest.?", "").trim();
        if (!mind.equals(this.mindWas)) {
            if (mind.equals(this.mindBefore) && this.now - this.mindSince <= 6) {
                this.mindFlips++;
                this.log("DOUBT mind " + mind + " > " + this.mindWas + " > " + mind);
            }
            this.mindBefore = this.mindWas;
            this.mindWas = mind;
            this.mindSince = this.now;
        }
        double d = wrap(this.me.method_36454() - this.yawWas);
        this.yawWas = this.me.method_36454();
        if (Math.abs(d) < 1.0) return;
        if (d * this.turnSum >= 0.0) this.turnSum += d;
        else {
            if (Math.abs(this.turnSum) > 40.0) { // a big turn has ended: is it taken back?
                this.turnAt = this.now;
                this.turnBack = this.turnSum;
                this.turnFor = mind;
            }
            this.turnSum = d;
        }
        if (this.turnBack != 0.0 && this.now - this.turnAt > 12) this.turnBack = 0.0;
        if (this.turnBack * this.turnSum < 0.0 && Math.abs(this.turnSum) > 40.0) {
            this.viewFlips++;
            this.log("DOUBT view " + Math.round(this.turnBack) + " then " + Math.round(this.turnSum) + " " + this.turnFor + " > " + mind);
            this.turnBack = 0.0;
        }
    }

    private double turnBack;

    String looks() {
        double n = Math.max(1, this.seenTicks) / 100.0;
        String o = String.format(java.util.Locale.ROOT, "view on them %.0f%% near %.0f%% away %.0f%%, hand mace %.0f%% spear %.0f%% shield %.0f%%", this.nearTicks / n, this.midTicks / n, 100.0 - (this.nearTicks + this.midTicks) / n, this.maceTicks / n, this.spearTicks / n, this.shieldTicks / n) + String.format(java.util.Locale.ROOT, " doubts hand %d view %d mind %d", this.handIdle, this.viewFlips, this.mindFlips) + " away " + this.awayWhy + " did " + this.didWhat;
        this.handIdle = this.viewFlips = this.mindFlips = 0;
        this.didWhat.clear();
        this.awayWhy.clear();
        this.seenTicks = this.nearTicks = this.midTicks = this.maceTicks = this.spearTicks = this.shieldTicks = 0;
        return o;
    }

    void look(class_243 at) {
        this.look(this.yawTo(at), this.pitchTo(at), 1.0);
    }

    private void glide() {
        long t = System.nanoTime();
        double dt = Math.min(0.06, (t - this.frameAt) / 1.0e9);
        if (dt <= 0.0) return;
        this.frameAt = t;
        if (this.me == null || this.mc.field_1724 != this.me) return;
        if (this.looking && this.now - this.lookAt > 2) this.looking = false;
        if (!this.looking) {
            if (!this.mouse.flows()) return;
            double[] m = this.mouse.coast(dt);
            if (m[0] != 0.0 || m[1] != 0.0) this.spin.moved(this.now, MouseTurn.by(this.me, this.spin.may(this.now, m[0]), m[1], this.rest)[0]);
            this.frame(t);
            return;
        }
        double ahead = Math.min(1.0, (t - this.tickAt) / 5.0e7);
        double y = wrap(this.goalYaw + this.driftYaw * ahead - this.me.method_36454()), p = Math.max(-90.0, Math.min(90.0, this.goalPitch + this.driftPitch * ahead)) - this.me.method_36455();
        this.mouse.goesYaw = ahead < 1.0 ? this.driftYaw * 20.0 : 0.0;
        this.mouse.goesPitch = ahead < 1.0 ? this.driftPitch * 20.0 : 0.0;
        double[] m = this.mouse.move(y, p, dt);
        this.spin.moved(this.now, MouseTurn.by(this.me, this.spin.may(this.now, m[0]), m[1], this.rest)[0]);
        this.frame(t);
    }

    private static final boolean FRAMES = Boolean.getBoolean("hook.fight.frames");

    /** For tests: the view of every single frame. */
    private void frame(long t) {
        if (FRAMES) System.out.println(String.format(java.util.Locale.ROOT, "FRAME %.2f %.2f %.2f %.2f %.2f %d %s", t / 1.0e6, this.me.method_36454(), this.me.method_36455(), this.goalYaw, this.goalPitch, this.now, this.doing));
    }

    @EventListener
    public void onRender3D(Render3DEvent event) {
        this.glide();
        if (FightTest.VIDEO > 0) FightTest.frame();
    }

    static double wrap(double a) {
        a = (a + 180.0) % 360.0;
        return a < 0.0 ? a + 180.0 : a - 180.0;
    }

    double yawTo(class_243 v) {
        return Math.toDegrees(Math.atan2(v.field_1350 - this.me.method_23321(), v.field_1352 - this.me.method_23317())) - 90.0;
    }

    double pitchTo(class_243 v) {
        class_243 e = this.eye();
        return -Math.toDegrees(Math.atan2(v.field_1351 - e.field_1351, Math.hypot(v.field_1352 - e.field_1352, v.field_1350 - e.field_1350)));
    }

    /** Degrees between the view and that direction. */
    double off(double yaw, double pitch) {
        return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, dir(yaw, pitch).method_1026(dir(this.me.method_36454(), this.me.method_36455()))))));
    }

    double off(class_243 v) {
        return this.off(this.yawTo(v), this.pitchTo(v));
    }

    /** The point of a body the crosshair reaches with the least movement, not on its edge. */
    class_243 aimAt(class_238 b, double lowest, double highest) {
        class_243 e = this.eye(), d = dir(this.me.method_36454(), this.me.method_36455());
        double far = Math.hypot((b.field_1323 + b.field_1320) / 2 - e.field_1352, (b.field_1321 + b.field_1324) / 2 - e.field_1350), t = far / Math.max(0.05, Math.hypot(d.field_1352, d.field_1350)), h = b.field_1325 - b.field_1322, w = (b.field_1320 - b.field_1323) * 0.22;
        double cx = (b.field_1323 + b.field_1320) / 2, cz = (b.field_1321 + b.field_1324) / 2;
        double x = clamp(e.field_1352 + d.field_1352 * t, cx - w, cx + w), z = clamp(e.field_1350 + d.field_1350 * t, cz - w, cz + w), y = clamp(e.field_1351 + d.field_1351 * t, b.field_1322 + h * lowest, b.field_1322 + h * highest);
        return new class_243(x, y, z);
    }

    static double clamp(double v, double low, double high) {
        return Math.max(low, Math.min(high, v));
    }

    // ------------------------------------------------------------------ walking

    private int keyWay, keyWayAt = -100;

    /** Presses the keys that go this way in the world, whatever the view does. */
    void go(double yaw, boolean sprint) {
        if (this.webAhead(yaw) && this.webOn(this.me) == null) { // never by itself into a cobweb: around it
            double free = Double.NaN;
            for (double a : new double[]{45.0, -45.0, 80.0, -80.0}) if (!this.webAhead(yaw + a) && this.safe(yaw + a, 1.0, 3)) {
                free = yaw + a;
                break;
            }
            if (Double.isNaN(free)) {
                this.fwd = this.back = this.left = this.right = this.run = false;
                return;
            }
            yaw = free;
        }
        double turn = wrap(yaw - this.me.method_36454());
        int k = (int) Math.floorMod(Math.round(turn / 45.0), 8);
        if (FINGERS > 0 && k != this.keyWay && this.now - this.keyWayAt <= 2 && Math.abs(wrap(turn - this.keyWay * 45.0)) < 34.0) k = this.keyWay; // nearly the same way: the same keys
        this.keyWay = k;
        this.keyWayAt = this.now;
        this.fwd = k == 0 || k == 1 || k == 7;
        this.back = k >= 3 && k <= 5;
        this.right = k >= 1 && k <= 3;
        this.left = k >= 5 && k <= 7;
        this.run = sprint && this.fwd;
        if (this.me.field_5976 && this.me.method_24828()) this.jump = true;
    }

    private boolean webAhead(double yaw) {
        double a = Math.toRadians(yaw);
        for (double d = 0.5; d <= 1.0; d += 0.5) {
            class_2338 p = class_2338.method_49637(this.me.method_23317() - Math.sin(a) * d, this.me.method_23318() + 0.1, this.me.method_23321() + Math.cos(a) * d);
            if (this.world.method_8320(p).method_27852(net.minecraft.class_2246.field_10343) || this.world.method_8320(p.method_10084()).method_27852(net.minecraft.class_2246.field_10343)) return true;
        }
        return false;
    }

    /** Ground all the way (or a small drop) and nothing that burns. */
    boolean safe(double yaw, double far, int deep) {
        double a = Math.toRadians(yaw);
        for (double d = 0.5; d <= far; d += 0.5) {
            class_2338 p = class_2338.method_49637(this.me.method_23317() - Math.sin(a) * d, this.me.method_23318() + 0.1, this.me.method_23321() + Math.cos(a) * d);
            if (WalkPath.bad(this.world.method_8320(p))) return false;
            boolean ok = false;
            for (int i = 0; i <= deep; i++) {
                class_2680 s = this.world.method_8320(p.method_10087(i));
                if (WalkPath.bad(s)) return false;
                if (WalkPath.floor(this.world, p.method_10087(i))) {
                    ok = true;
                    break;
                }
            }
            if (!ok) return false;
        }
        return true;
    }

    /** Free to run there in a straight line: ground, and no wall higher than a step. */
    boolean free(double yaw, double far) {
        if (!this.safe(yaw, far, 3)) return false;
        double a = Math.toRadians(yaw);
        for (double d = 0.6; d <= far; d += 0.5) {
            class_2338 p = class_2338.method_49637(this.me.method_23317() - Math.sin(a) * d, this.me.method_23318() + 1.1, this.me.method_23321() + Math.cos(a) * d);
            if (!WalkPath.open(this.world, p) || !WalkPath.open(this.world, p.method_10084())) return false;
        }
        return true;
    }

    private final hook.bots.utils.ProWeave weave = new hook.bots.utils.ProWeave();
    private List<class_2338> path = List.of();
    private int pathAt = -100, step;
    private class_2338 pathGoal;

    /** Walks up to a spot the way people do: straight parts, short bursts to the side, around walls when there are some. */
    void walkTo(class_243 at, double keep, boolean sprint) {
        double yaw = this.yawTo(at), far = Math.hypot(at.field_1352 - this.me.method_23317(), at.field_1350 - this.me.method_23321());
        if (far <= keep && Math.abs(at.field_1351 - this.me.method_23318()) < 1.5) {
            this.path = List.of();
            return;
        }
        boolean open = Math.abs(at.field_1351 - this.me.method_23318()) < 2.5 && this.free(yaw, Math.min(far, 6.0));
        if (open) {
            this.path = List.of();
            int side = this.strafe.getValue() && far > keep + 0.8 ? this.weave.side(this.now, 0.5) : 0;
            if (side != 0 && !this.free(yaw + 45.0 * side, 2.5)) side = 0;
            this.go(yaw + 45.0 * side, sprint);
            return;
        }
        class_2338 goal = class_2338.method_49637(at.field_1352, at.field_1351 + 0.1, at.field_1350);
        if (this.path.isEmpty() || this.step >= this.path.size() || this.pathGoal == null || this.pathGoal.method_10262(goal) > 6.0 || this.now - this.pathAt > 60) {
            if (this.now - this.pathAt > 8 && this.me.method_24828()) {
                this.pathAt = this.now;
                this.pathGoal = goal;
                this.step = 0;
                this.path = WalkPath.find(this.world, class_2338.method_49637(this.me.method_23317(), this.me.method_23318() + 0.1, this.me.method_23321()), goal, Math.max(1.0, keep), 4);
            }
        }
        if (this.path.isEmpty() || this.step >= this.path.size()) {
            for (double a : new double[]{0.0, 40.0, -40.0, 75.0, -75.0}) if (a == 0.0 ? this.free(yaw, 1.2) && this.safe(yaw, 2.0, 5) : this.free(yaw + a, 2.0)) { // never straight against a wall
                this.go(yaw + a, sprint);
                break;
            }
            return;
        }
        class_2338 p = this.path.get(this.step);
        class_243 c = new class_243(p.method_10263() + 0.5, p.method_10264(), p.method_10260() + 0.5);
        // straight across the blocks where the ground allows it
        for (int k = Math.min(this.path.size() - 1, this.step + 8); k > this.step; k--) {
            class_2338 q = this.path.get(k);
            if (q.method_10264() != p.method_10264()) continue;
            class_243 v = new class_243(q.method_10263() + 0.5, q.method_10264(), q.method_10260() + 0.5);
            if (this.free(this.yawTo(v), Math.hypot(v.field_1352 - this.me.method_23317(), v.field_1350 - this.me.method_23321()))) {
                this.step = k;
                c = v;
                break;
            }
        }
        if (Math.hypot(c.field_1352 - this.me.method_23317(), c.field_1350 - this.me.method_23321()) < 0.55 && Math.abs(c.field_1351 - this.me.method_23318()) < 0.8) {
            this.step++;
            return;
        }
        this.go(this.yawTo(c), sprint);
        if (c.field_1351 > this.me.method_23318() + 0.5 && this.me.method_24828() && Math.hypot(c.field_1352 - this.me.method_23317(), c.field_1350 - this.me.method_23321()) < 1.4) this.jump = true;
    }

    private int circle = 1, circleAt;

    /** Around them, now this way, now that way. */
    int circling() {
        if (this.now >= this.circleAt) {
            this.circle = this.dice.nextInt(4) == 0 ? this.circle : -this.circle;
            this.circleAt = this.now + 7 + this.dice.nextInt(14);
        }
        return this.strafe.getValue() ? this.circle : 0;
    }

    /** Keeps this distance while the eyes stay on them. */
    void hover(double keep, boolean sprint) {
        double yaw = this.yawTo(this.foe.method_73189()), flat = this.flat();
        int side = this.circling(), step = flat > keep + 0.35 ? 1 : flat < keep - 0.35 ? -1 : 0;
        double way = step > 0 ? yaw + 45.0 * side : step < 0 ? yaw + 180.0 - 45.0 * side : yaw + 90.0 * side;
        if (step == 0 && side == 0) return;
        if (!this.safe(way, 1.6, 3)) {
            this.circle = -this.circle;
            way = step > 0 ? yaw : step < 0 ? yaw + 180.0 : yaw + 90.0 * this.circle;
            if (!this.safe(way, 1.6, 3)) return;
        }
        this.go(way, sprint && step > 0);
    }

    // ------------------------------------------------------------------ turning like somebody with a neck and one mouse

    /** 1 = the back is turned to them once and for a while or not at all, and what is behind him he does not see. */
    static final double NECK = Double.parseDouble(System.getProperty("hook.fight.neck", "1"));
    private double fleeYaw;
    private int fleeFrom = -1000, fleeTo = -1000;

    static final double ROOM = Double.parseDouble(System.getProperty("hook.fight.room", "3.8")); // nobody turns his back on somebody who can reach him

    /** He has turned around and runs. */
    boolean runs() {
        return NECK > 0.0 && this.now <= this.fleeTo;
    }

    double turnTo(double yaw) {
        return Math.abs(wrap(yaw - this.me.method_36454()));
    }

    /** That place is in front of him or beside him. */
    boolean inView(class_243 at, double most) {
        return NECK <= 0.0 || this.turnTo(this.yawTo(at)) < most;
    }

    /** From now on he looks where he runs. */
    void turned(double way, int ticks) {
        if (!this.runs()) this.fleeFrom = this.now;
        this.fleeYaw = way;
        this.fleeTo = this.now + ticks;
    }

    /** Away from them. When there is room the back is turned to them, once and for a while; else backwards, with the eyes on them. */
    void leave(double way, double pitch, double gap) {
        if (!this.runs()) {
            boolean ahead = this.turnTo(way) < 70.0;
            if (!ahead && (gap < ROOM || this.now - this.fleeTo < 140 || this.now - this.bigAt < 20)) {
                this.watch(0.3, 0.9, 99);
                double side = way + 40.0 * this.circling();
                this.go(this.safe(side, 2.0, 3) ? side : way, false);
                return;
            }
            this.turned(way, ahead ? 8 : 24 + this.dice.nextInt(12));
        }
        this.runOn(way, pitch);
    }

    /** Keeps running: the way bends, it never jumps. */
    void runOn(double way, double pitch) {
        this.fleeYaw = wrap(this.fleeYaw + clamp(wrap(way - this.fleeYaw), -7.0, 7.0));
        this.lookAlong(this.fleeYaw, pitch);
        this.go(this.fleeYaw, true);
        if (this.me.method_24828() && this.me.method_5624() && this.free(this.fleeYaw, 3.0)) this.jump = true;
    }

    /** Somebody hits him in the back, or stands in front of him again: he turns around. An apple at the mouth is finished on the run. */
    boolean running() {
        return this.runsOn();
    }

    private boolean runsOn() {
        if (!this.runs()) return false;
        int t = this.now - this.fleeFrom;
        if (t > 9 && this.me.field_6235 >= 8 && this.gap() < 4.5 || t > 5 && this.turnTo(this.yawTo(this.foe.method_73189())) < 60.0) {
            this.fleeTo = this.now - 1;
            return false;
        }
        if (this.eating && this.me.method_6115() && this.fleeTo - this.now < 2 && t < 46) this.fleeTo = this.now + 2;
        return true;
    }

    /** The best way away from them: ground under the feet, and not into a wall. */
    double away() {
        double back = this.yawTo(this.foe.method_73189()) + 180.0;
        // one way out, not a new one every moment
        if (CALM && this.now - this.awayAt <= 4 && this.now - this.awayFrom < 40 && Math.abs(wrap(this.awayYaw - back)) < 95.0 && this.free(this.awayYaw, 2.5)) {
            this.awayAt = this.now;
            return this.awayYaw;
        }
        this.awayYaw = this.wayOut(back);
        this.awayAt = this.awayFrom = this.now;
        return this.awayYaw;
    }

    static final boolean CALM = !"0".equals(System.getProperty("hook.fight.calm"));
    private double awayYaw;
    private int awayAt = -100, awayFrom = -100;

    private static final double UNWIND = Double.parseDouble(System.getProperty("hook.fight.unwind", "0.5"));
    private double wound, woundYaw;
    int backs;

    /** What it costs to turn that way: who has just turned around to the left turns back to the right, and not once around himself. */
    double winds(double way) {
        return UNWIND <= 0.0 || Math.abs(this.wound) < 80.0 ? 0.0 : UNWIND * Math.max(0.0, Math.abs(this.wound + wrap(way - this.me.method_36454())) - 190.0);
    }

    private double wayOut(double back) {
        if (UNWIND > 0.0 && Math.abs(this.wound) >= 80.0) {
            double best = 1.0e9, way = back;
            for (int a = -120; a <= 120; a += 20) {
                double cost = Math.abs(a) + this.winds(back + a);
                if (cost < best && this.free(back + a, 5.0)) {
                    best = cost;
                    way = back + a;
                }
            }
            return way;
        }
        for (int a = 0; a <= 120; a += 20) for (int s : new int[]{1, -1}) if (this.free(back + a * s, 5.0)) return back + a * s;
        return back;
    }

    // ------------------------------------------------------------------ items

    static String id(class_1799 s) {
        return class_7923.field_41178.method_10221(s.method_7909()).method_12832();
    }

    static boolean is(class_1799 s, class_1792 i) {
        return s.method_31574(i);
    }

    static boolean sword(class_1799 s) {
        return !s.method_7960() && id(s).endsWith("_sword");
    }

    static boolean axe(class_1799 s) {
        return !s.method_7960() && id(s).endsWith("_axe");
    }

    static boolean spear(class_1799 s) {
        return !s.method_7960() && id(s).endsWith("_spear");
    }

    static boolean apple(class_1799 s) {
        return s.method_31574(class_1802.field_8463) || s.method_31574(class_1802.field_8367);
    }

    static boolean pearl(class_1799 s) {
        return s.method_31574(class_1802.field_8634);
    }

    static boolean totem(class_1799 s) {
        return s.method_31574(class_1802.field_8288);
    }

    class_1799 item(int slot) {
        return this.me.method_31548().method_5438(slot);
    }

    int held() {
        return this.me.method_31548().method_67532();
    }

    /** Hotbar slot with such an item, -1 = none. */
    int bar(Predicate<class_1799> want) {
        if (want.test(this.me.method_6047())) return this.held();
        for (int i = 0; i < 9; i++) if (want.test(this.item(i))) return i;
        return -1;
    }

    /** Slot anywhere in the inventory, hotbar first. */
    int find(Predicate<class_1799> want) {
        int b = this.bar(want);
        for (int i = 9; i < 36 && b < 0; i++) if (want.test(this.item(i))) b = i;
        return b;
    }

    int amount(Predicate<class_1799> want) {
        int n = want.test(this.me.method_6079()) ? this.me.method_6079().method_7947() : 0;
        for (int i = 0; i < 36; i++) if (want.test(this.item(i))) n += this.item(i).method_7947();
        return n;
    }

    int switchedAt = -100;

    void slot(int i) {
        if (i < 0 || i > 8 || i == this.held()) return;
        this.me.method_31548().method_61496(i);
        this.switchedAt = this.now;
    }

    /** Takes it into the hand when it is in the hotbar. */
    boolean take(Predicate<class_1799> want) {
        int s = this.bar(want);
        if (s < 0) return false;
        this.slot(s);
        return true;
    }

    boolean cools(class_1799 s) {
        return this.me.method_7357().method_7904(s);
    }

    void useHeld(class_1268 h) {
        if (this.mc.field_1761.method_2919(this.me, h).method_23665()) this.me.method_6104(h);
    }

    void hit(class_1297 e) {
        this.mc.field_1761.method_2918(this.me, e);
        this.me.method_6104(class_1268.field_5808);
        this.hitAt = this.now;
    }

    int hitAt = -100;

    static int level(class_1799 s, String enchantment) {
        for (var e : s.method_58657().method_57539()) if (e.getKey().method_55840().endsWith(enchantment)) return e.getIntValue();
        return 0;
    }

    // ------------------------------------------------------------------ the inventory, one click after the other

    private record Job(int src, int dst) {
    }

    private final ArrayDeque<Job> jobs = new ArrayDeque<>();
    private hook.bots.utils.MouseInventoryScreen bagScreen;
    private int bagAt, bagShut;

    boolean bagBusy() {
        return this.bagScreen != null || !this.jobs.isEmpty();
    }

    /** Swaps a slot of the inventory with a hotbar slot (0-8) or the offhand (40), with the inventory open like everybody does it. */
    void move(int from, int to, boolean first) {
        Job j = new Job(from, to);
        if (this.jobs.contains(j) || this.jobs.size() > 5) return;
        if (first) this.jobs.addFirst(j);
        else this.jobs.addLast(j);
    }

    static int menuSlot(int inv) {
        return inv < 9 ? inv + 36 : inv;
    }

    void click(int slot, int button, class_1713 type) {
        this.mc.field_1761.method_2906(this.me.field_7512.field_7763, slot, button, type, this.me);
    }

    private boolean bag() {
        if (this.bagScreen != null && this.mc.field_1755 != this.bagScreen) this.bagScreen = null; // closed by you or by the server
        if (this.bagScreen == null) {
            boolean behind = this.behind();
            if (!this.jobs.isEmpty() && this.jobs.peek().dst == 40 && this.me.method_6115()) { // nothing is as urgent as the totem
                this.use = this.eating = false;
                this.mc.field_1761.method_2897(this.me);
            }
            if (this.jobs.isEmpty() || this.mc.field_1755 != null && !behind || this.busy() || this.me.method_6115() || this.now < this.bagShut) return false;
            if (behind) { // your screen stays open: the same clicks at the same speed, without showing the inventory
                Job j = this.jobs.poll();
                this.click(menuSlot(j.src), j.dst, class_1713.field_7791);
                this.log("moves " + j.src + " to " + j.dst + " behind your screen");
                this.bagShut = this.now + 3;
                return true;
            }
            this.bagScreen = new hook.bots.utils.MouseInventoryScreen(this.me, this);
            this.mc.method_1507(this.bagScreen);
            this.bagScreen.point(this.me.field_7498.method_7611(menuSlot(this.jobs.peek().src)));
            this.bagAt = this.now + 1 + this.dice.nextInt(2);
            return true;
        }
        if (this.now < this.bagAt) return true;
        Job j = this.jobs.poll();
        if (j == null) {
            this.me.method_7346();
            this.bagScreen = null;
            this.bagShut = this.now + 2;
            return false;
        }
        this.click(menuSlot(j.src), j.dst, class_1713.field_7791);
        this.log("moves " + j.src + " to " + j.dst);
        if (!this.jobs.isEmpty()) this.bagScreen.point(this.me.field_7498.method_7611(menuSlot(this.jobs.peek().src)));
        this.bagAt = this.now + 1 + (this.dice.nextInt(3) == 0 ? 1 : 0);
        return true;
    }

    // ------------------------------------------------------------------ staying alive

    double life() {
        return this.me.method_6032() + this.me.method_6067();
    }

    int poppedAt = -1000, totemReady;
    private int totemsBefore = -1;
    private boolean swapNext;

    private void count() {
        boolean bare = !totem(this.me.method_6079());
        int n = this.amount(FightBase::totem);
        if (this.totemsBefore > n && bare) {
            this.poppedAt = this.now;
            this.totemReady = this.now + 1 + this.dice.nextInt(3); // it takes a moment to see it
            this.log("popped, " + n + " left");
        }
        this.totemsBefore = n;
    }

    /** A totem back into the offhand. From the hotbar with the swap key, else out of the inventory. */
    boolean totem() {
        if (!this.totems.getValue()) return false;
        if (totem(this.me.method_6079())) {
            this.swapNext = false;
            return false;
        }
        if (this.now < this.totemReady || this.me.method_6115() && !this.eating) return false;
        int bar = -1;
        for (int i = 0; i < 9; i++) if (totem(this.item(i))) bar = i;
        if (bar >= 0) {
            if (this.held() != bar) {
                this.slot(bar);
                this.swapNext = true;
                return true;
            }
            this.mc.method_1562().method_52787(new class_2846(class_2846.class_2847.field_12969, class_2338.field_10980, class_2350.field_11033));
            this.totemReady = this.now + 6;
            this.swapNext = false;
            return true;
        }
        int bag = this.find(FightBase::totem);
        if (bag < 0) return false;
        this.move(bag, 40, true);
        return false;
    }

    boolean eating;
    private int ateAt = -200, applesBefore;

    /** Eats a golden apple to the end. True while busy with it. */
    boolean eat(boolean want) {
        int n = this.amount(FightBase::apple);
        if (this.eating && n < this.applesBefore) {
            this.eating = false;
            this.ateAt = this.now;
        }
        this.applesBefore = n;
        if (!this.eating) {
            if (!want || n == 0 || this.now - this.ateAt < (this.life() < 8 ? 15 : 60)) return false;
            this.eating = true;
        }
        if (this.bar(FightBase::apple) < 0) {
            this.eating = false;
            int bag = this.find(FightBase::apple);
            if (bag >= 0) this.move(bag, this.spare(), false);
            return false;
        }
        if (!this.take(FightBase::apple)) {
            this.eating = false;
            return false;
        }
        if (!this.me.method_6115()) this.mc.field_1761.method_2919(this.me, class_1268.field_5808);
        this.use = true;
        return true;
    }

    void stopEating() {
        if (this.eating && this.me.method_6115()) this.mc.field_1761.method_2897(this.me);
        this.eating = false;
    }

    private static final boolean POTS = !"0".equals(System.getProperty("hook.fight.pots"));
    private int potAt = -1000;
    int pots;

    /** A splash potion that helps and whose effect is not running. */
    private boolean helps(class_1799 s) {
        if (!s.method_31574(class_1802.field_8436)) return false;
        var in = s.method_58694(net.minecraft.class_9334.field_49651);
        if (in == null) return false;
        boolean any = false;
        for (net.minecraft.class_1293 e : in.method_57397()) {
            if (!((net.minecraft.class_1291) e.method_5579().comp_349()).method_5573() || this.me.method_6059(e.method_5579())) return false;
            any = true;
        }
        return any;
    }

    /** Splash potions on himself while there is room: all that are missing, one after the other. True while the hands are busy with it. */
    boolean potions(double gap, int danger) {
        if (!POTS || this.now - this.potAt < 4 || gap < (this.now - this.potAt < 30 ? 6.0 : 8.5) || danger < 99 || !this.me.method_24828() || this.me.method_6115()) return this.now - this.potAt < 4 && this.now > this.potAt && gap > 6.0;
        int slot = this.bar(this::helps);
        if (slot < 0) {
            int bag = this.find(this::helps);
            if (bag < 9) return false;
            this.move(bag, this.spare(), false);
            return true;
        }
        this.doing = "Throwing a potion";
        this.slot(slot);
        this.must = true;
        this.look(this.me.method_36454(), 82.0, 1.0);
        this.go(this.me.method_36454(), true);
        if (this.me.method_36455() > 74.0 && this.now > this.switchedAt && this.held() == slot) {
            this.useHeld(class_1268.field_5808);
            this.potAt = this.now;
            this.pots++;
            this.log("potion");
        }
        return true;
    }

    boolean regenerates() {
        return this.me.method_6059(class_1294.field_5924);
    }

    /** The hotbar slot whose item can go when something else is needed. */
    int spare() {
        for (int i = 0; i < 9; i++) if (this.item(i).method_7960()) return i;
        return 8;
    }

    private double worn() {
        double least = 1.0;
        for (class_1304 s : new class_1304[]{class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166}) {
            class_1799 a = this.me.method_6118(s);
            if (a.method_7963()) least = Math.min(least, 1.0 - (double) a.method_7919() / a.method_7936());
        }
        return least;
    }

    private boolean mending;

    /** XP bottles at your own feet until the armor is good again. */
    boolean mendArmor() {
        double w = this.mend.getValue() ? this.worn() : 1.0;
        if (w < 0.3) this.mending = true;
        if (w > 0.75 || this.amount(s -> s.method_31574(class_1802.field_8287)) == 0 || this.foe != null && this.gap() < 12.0) this.mending = false;
        if (!this.mending) return false;
        if (this.bar(s -> s.method_31574(class_1802.field_8287)) < 0) {
            this.move(this.find(s -> s.method_31574(class_1802.field_8287)), this.spare(), false);
            return true;
        }
        this.doing = "Mending armor";
        this.take(s -> s.method_31574(class_1802.field_8287));
        this.look(this.me.method_36454(), 86.0);
        if (this.me.method_36455() > 70.0 && this.now != this.switchedAt && this.now % 2 == 0) this.useHeld(class_1268.field_5808);
        return true;
    }

    // ------------------------------------------------------------------ pearls

    int pearledAt = -200;

    /** The view that lands a pearl there: {yaw, pitch}, null = no way. */
    double[] pearlAim(class_243 to) {
        double yaw = this.yawTo(to), best = 1.2;
        double[] out = null;
        for (double pitch = -78.0; pitch <= 75.0; pitch += 1.0) {
            class_243 p = this.eye().method_1031(0.0, -0.1, 0.0), v = dir(yaw, pitch).method_1021(1.5), m = this.me.method_18798();
            v = v.method_1031(m.field_1352, this.me.method_24828() ? 0.0 : m.field_1351, m.field_1350);
            for (int i = 0; i < 70; i++) {
                class_243 n = p.method_1019(v);
                class_3965 h = this.clip(p, n);
                if (h.method_17783() == class_239.class_240.field_1332) {
                    double miss = h.method_17784().method_1022(to);
                    if (miss < best) {
                        best = miss;
                        out = new double[]{yaw, pitch};
                    }
                    break;
                }
                p = n;
                v = v.method_1031(0.0, -0.03, 0.0).method_1021(0.99);
            }
        }
        return out;
    }

    boolean pearlFlies() {
        for (class_1297 e : this.world.method_18112()) if (e instanceof net.minecraft.class_1684 t && t.method_24921() == this.me) return true;
        return false;
    }

    /** Throws one there. True while busy with it. */
    boolean pearlTo(class_243 to) {
        if (!this.pearls.getValue() || this.now - this.pearledAt < 25 || this.pearlFlies() || this.bar(FightBase::pearl) < 0) return false;
        double[] a = this.pearlAim(to);
        if (a == null) return false;
        this.take(FightBase::pearl);
        if (this.cools(this.me.method_6047())) return false;
        this.must = true;
        this.look(a[0], a[1], 1.2);
        if (this.off(a[0], a[1]) < 2.5 && this.switchedAt != this.now) {
            this.useHeld(class_1268.field_5808);
            this.pearledAt = this.now;
            if (NECK > 0.0 && this.foe != null && Math.abs(wrap(a[0] - this.yawTo(this.foe.method_73189()))) > 80.0) this.turned(a[0], 12); // looks after it until he is there
            this.log("pearl");
        }
        return true;
    }
}
