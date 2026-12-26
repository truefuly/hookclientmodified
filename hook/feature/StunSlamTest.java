package hook.feature;

import net.minecraft.class_1269;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_243;
import net.minecraft.class_304;
import net.minecraft.class_310;
import net.minecraft.class_3222;
import net.minecraft.class_3675;
import net.minecraft.class_746;

/** Test only (-Dhook.carttest.only=stunslam): real clicks on a server side bot with a shield, at many fall speeds and delays. */
final class StunSlamTest {
    /** height over the bot's head, extra speed down, click ticks early (0 = once in reach), slow falling. */
    private record Fall(String name, double height, double speed, int early, boolean slow, int away) {
        Fall(String name, double height, double speed, int early, boolean slow) {
            this(name, height, speed, early, slow, 0);
        }
    }

    private static long awayAt, startedAt;

    private static final Fall[] FALLS = {
        new Fall("2 blocks", 2.2, 0, 0, false), new Fall("4 blocks", 4, 0, 0, false), new Fall("10 blocks", 10, 0, 0, false),
        new Fall("30 blocks", 30, 0, 0, false), new Fall("80 blocks", 80, 0, 0, false), new Fall("2.5 per tick", 25, 2.5, 0, false),
        new Fall("3.2 per tick", 25, 3.2, 0, false), new Fall("3.8 per tick", 25, 3.8, 0, false), new Fall("3.8 per tick, other step", 27, 3.8, 1, false),
        new Fall("3.8 per tick, third step", 28.5, 3.8, 1, false), new Fall("slow falling", 5, 0, 0, true),
        new Fall("10 blocks, 2 ticks early", 10, 0, 2, false), new Fall("30 blocks, 2 early", 30, 0, 2, false), new Fall("80 blocks, 3 early", 80, 0, 3, false),
        // the view after the axe hit. 1: far away and stays there, 2: away sideways, 3: away for a tick and back, 4: only shakes a little
        new Fall("4 blocks, looks away", 4, 0, 0, false, 1), new Fall("10 blocks, looks away", 10, 0, 0, false, 1), new Fall("30 blocks, looks away", 30, 0, 0, false, 1),
        new Fall("4 blocks, looks sideways", 4, 0, 0, false, 2), new Fall("10 blocks, looks sideways", 10, 0, 0, false, 2),
        new Fall("4 blocks, away and back", 4, 0, 0, false, 3), new Fall("10 blocks, away and back", 10, 0, 0, false, 3),
        new Fall("4 blocks, small shake", 4, 0, 0, false, 4), new Fall("10 blocks, small shake", 10, 0, 0, false, 4),
        new Fall("3.8 per tick, 2 early", 25, 3.8, 2, false), new Fall("3.8 per tick, 4 early", 27, 3.8, 4, false),
    };
    private static final double[][] DELAYS = {{0, 0}, {0.5, 0.9}, {1.2, 1.9}, {2.5, 3.5}, {5, 5}, {0, 5}};
    private static int clock, run, at, ok, clickedAt;
    private static boolean clicked;
    private static double speedAtClick, fallSeen;
    private static volatile float health, lowest;
    private static volatile boolean shieldDown, blocking;
    private static volatile double serverFall, bestFall;

    static void tick(class_310 mc, class_746 p) {
        clock++;
        MaceSwapModule mm = (MaceSwapModule) hook.Hook.INSTANCE.getModuleManager().getModuleByClass(MaceSwapModule.class);
        if (clock == 40) {
            for (var s : mm.getSettings()) if (s instanceof hook.module.setting.MinMaxSetting m) {
                double lo = 9, hi = 0;
                java.util.Set<Double> rolls = new java.util.HashSet<>();
                for (int i = 0; i < 1000; i++) {
                    double r = m.getRandomDoubleInRange();
                    rolls.add(r);
                    lo = Math.min(lo, r);
                    hi = Math.max(hi, r);
                }
                System.out.println("CARTTEST STUNSLAM loaded range " + m.getCurrentMin() + " to " + m.getCurrentMax() + ", 1000 rolls: " + rolls.size() + " different, " + lo + " to " + hi);
            }
            for (String c : new String[]{"gamemode survival", "difficulty peaceful", "time set noon", "weather clear", "tp @s 0.5 202 0.8 180 90"}) CartTest.cmd(c);
        }
        if (clock == 100) {
            for (String c : new String[]{"fill -6 199 -6 6 199 6 stone", "fill -6 200 -6 6 210 6 air", "clear @s", "item replace entity @s hotbar.0 with diamond_sword",
                "item replace entity @s hotbar.1 with diamond_axe", "item replace entity @s hotbar.2 with mace",
                "attribute @s fall_damage_multiplier base set 0", "attribute @s max_health base set 1024", "effect give @s instant_health 1 20",
                "tp @s 0.5 202 0.8 180 90", "playerspawn SlamBot at 0.5 200 0.5"}) CartTest.cmd(c);
            mm.toggle(true);
        }
        if (clock == 150) {
            CartTest.cmd("clear SlamBot");
            CartTest.cmd("gamemode survival SlamBot");
            CartTest.cmd("team add slamtest");
            CartTest.cmd("team modify slamtest collisionRule never");
            CartTest.cmd("team join slamtest @a");
            CartTest.cmd("attribute SlamBot max_health base set 1024");
            CartTest.cmd("attribute SlamBot knockback_resistance base set 1");
            CartTest.cmd("item replace entity SlamBot weapon.offhand with shield[unbreakable={}]");
        }
        if (clock < 200) return;
        if (run >= 0 && run < Integer.getInteger("hook.slam.from", 0)) run = Integer.getInteger("hook.slam.from", 0);
        if (run >= Math.min(FALLS.length * DELAYS.length, Integer.getInteger("hook.slam.max", 999))) {
            CartTest.cmd("player SlamBot kill");
            CartTest.cmd("team remove slamtest");
            for (String c : new String[]{"attribute @s fall_damage_multiplier base reset", "attribute @s max_health base reset", "clear @s",
                "fill -6 199 -6 6 210 6 air", "gamemode creative"}) CartTest.cmd(c);
            System.out.println("CARTTEST STUNSLAM ok=" + ok + "/" + run);
            run = -30;
            mc.method_1507(new HookClickGuiScreen());
            return;
        }
        if (run < 0) {
            run++;
            if (run == -25 && mc.field_1755 instanceof HookClickGuiScreen gui) gui.testPage(mm);
            if (run == -2) CartTest.shot(mc, "stunslam");
            if (run == -1) {
                System.out.println("CARTTEST DONE stunslam");
                run = -100000;
                mc.method_1592();
            }
            return;
        }
        Fall f = FALLS[run / DELAYS.length];
        double[] d = DELAYS[run % DELAYS.length];
        at++;
        if (run == 0 && at == 1 && mc.method_1576().method_3760().method_14566("SlamBot") == null) {
            System.out.println("CARTTEST DONE stunslam, no bot");
            run = Integer.MIN_VALUE;
            mc.method_1592();
            return;
        }
        if (at == 1) {
            for (var s : mm.getSettings()) if (s instanceof hook.module.setting.MinMaxSetting m) {
                m.setCurrentMin(d[0]);
                m.setCurrentMax(d[1]);
            }
            clicked = false;
            awayAt = 0L;
            startedAt = System.nanoTime();
            p.method_31548().method_61496(0);
            CartTest.cmd("effect clear @s");
            CartTest.cmd("tp @s 0.5 200 5.5");
            CartTest.cmd("player SlamBot stop");
            CartTest.cmd("tp SlamBot 0.5 200 0.5 0 0");
            mc.method_1576().execute(() -> {
                class_3222 b = mc.method_1576().method_3760().method_14566("SlamBot");
                if (b == null) return;
                b.method_7357().method_62835(new class_1799(class_1802.field_8255), 0);
                b.method_6033(1024);
                try {
                    // damage left over from the run before would be taken off this hit
                    var last = net.minecraft.class_1309.class.getDeclaredField("field_6253");
                    last.setAccessible(true);
                    last.setFloat(b, 0);
                } catch (ReflectiveOperationException e) {
                    System.out.println("CARTTEST STUNSLAM " + e);
                }
            });
        }
        if (at == 4) CartTest.cmd("player SlamBot use continuous");
        if (at == 12) {
            CartTest.cmd("tp @s 0.5 " + (201.8 + f.height) + " 0.6 180 90");
            if (f.slow) CartTest.cmd("effect give @s slow_falling 30");
        }
        if (at == 15) {
            mc.method_1576().execute(() -> {
                class_3222 b = mc.method_1576().method_3760().method_14566("SlamBot");
                blocking = b != null && b.method_6039();
                health = lowest = b == null ? -1 : b.method_6032();
                shieldDown = false;
                bestFall = 0;
            });
        }
        if (at == 15 && f.speed > 0) p.method_18800(0, -f.speed, 0);
        if (at > 12 && at <= 14 && f.speed > 0) p.method_18800(0, 0, 0);
        if (at < 16) return;
        boolean gone = clicked && at > clickedAt && (f.away == 1 || f.away == 2 || f.away == 3 && at <= clickedAt + 1);
        if (gone && awayAt == 0L) awayAt = System.nanoTime();
        p.method_36457(gone ? f.away == 1 ? -30.0F : 25.0F : f.away == 4 && clicked && (at & 1) == 0 ? hook.utils.MouseTurn.down(p) - 3.9F : hook.utils.MouseTurn.down(p));
        mc.method_1576().execute(() -> {
            class_3222 b = mc.method_1576().method_3760().method_14566("SlamBot");
            if (b == null) return;
            if (Integer.getInteger("hook.slam.max", 999) < 20 && clicked && at <= clickedAt + 6) {
                class_3222 me = mc.method_1576().method_3760().method_14566("LoaderTest");
                System.out.println("CARTTEST STUNSLAM server y=" + me.method_23318() + " z=" + me.method_23321() + " fall=" + me.field_6017 + " hand=" + me.method_6047() + " wear=" + me.method_6047().method_7919()
                    + " ground=" + me.method_24828() + " | bot " + b.method_23318() + " z=" + b.method_23321() + " yaw=" + b.method_36454() + " hp=" + b.method_6032() + " blocking=" + b.method_6039() + " hurt=" + b.field_6008 + " effects=" + b.method_6026().size());
            }
            lowest = Math.min(lowest, b.method_6032());
            shieldDown |= b.method_7357().method_7904(new class_1799(class_1802.field_8255));
        });
        class_243 v = p.method_18798();
        if (!clicked) {
            // eye height over the head after the next moves; the click is handled before this tick's move
            double eye = p.method_23320() - 201.8, ahead = 0;
            for (int i = 0; i < f.early; i++) ahead += -v.field_1351;
            boolean last = eye + v.field_1351 < 1.62 - 1.8 + 0.01;
            if (eye - ahead <= 3.0 + Math.min(1.0, -v.field_1351) || last) {
                clicked = true;
                clickedAt = at;
                speedAtClick = -v.field_1351;
                fallSeen = p.field_6017;
                class_304.method_1420(class_3675.class_307.field_1672.method_1447(0));
            }
        }
        if (clicked && at == clickedAt + 2 && run < 12) System.out.println("CARTTEST STUNSLAM look at=" + mc.field_1692 + " on=" + mm.isEnabled() + " screen=" + mc.field_1755 + " using=" + p.method_6115()
            + " shielding=" + (mc.field_1692 instanceof net.minecraft.class_1309 t && ShieldBreakerModule.isShielding(t)) + " slot=" + p.method_31548().method_67532() + " busy=" + MaceSwapModule.isBusy() + " y=" + p.method_23318() + " ground=" + p.method_24828());
        if (clicked && at > clickedAt + 14 || at > 220) {
            float damage = health - lowest;
            // a smash adds 4 a block for the first 3 blocks, 2 for the next 5, then 1
            double h = Math.max(1.5, fallSeen), want = 4 * Math.min(3, h) + 2 * Math.max(0, Math.min(5, h - 3)) + Math.max(0, h - 8);
            // with slow falling the game never allows a smash: then nothing may happen but the plain click
            boolean good = f.slow ? blocking && !shieldDown && damage == 0 : blocking && shieldDown && damage >= want * 0.95;
            // turned away before the mace went out: only the axe may have hit
            if (f.away == 1 || f.away == 2) good = blocking && shieldDown && (MaceSwapModule.maceSentAt < awayAt ? damage < want * 0.95 : false) || MaceSwapModule.maceSentAt > startedAt && MaceSwapModule.maceSentAt < awayAt;
            if (f.away == 3) good = blocking && shieldDown; // back in time or not, both are right as long as no hit goes out while the view is away
            if (good) ok++;
            if (f.away > 0) System.out.println("CARTTEST STUNSLAM view " + f.away + ": mace " + (MaceSwapModule.maceSentAt < startedAt ? "never" : awayAt == 0L ? "with the view on it" : (MaceSwapModule.maceSentAt - awayAt) / 1000000L + " ms after looking away") + ", damage " + damage + " a full smash " + want);
            System.out.println("CARTTEST STUNSLAM " + (good ? "ok   " : "FAIL ") + f.name + " | delay " + d[0] + "-" + d[1] + " | speed " + String.format(java.util.Locale.ROOT, "%.2f", speedAtClick)
                    + " fall " + String.format(java.util.Locale.ROOT, "%.1f", fallSeen) + " | blocked=" + blocking + " shieldBroken=" + shieldDown + " damage=" + damage + " wanted>=" + String.format(java.util.Locale.ROOT, "%.1f", want));
            run++;
            at = 0;
        }
    }
}
