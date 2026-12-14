package hook.feature;

import net.minecraft.class_1802;
import net.minecraft.class_310;
import net.minecraft.class_490;
import net.minecraft.class_746;

/** Hidden test: takes the totem out of the off hand again and again and looks how the next one gets there. */
public final class TotemTest {
    private static int clock, good, all;
    private static boolean seen;
    private static final int[] SPEED = {8, 10, 1, 8, 8, 8};
    private static final String[] WHAT = {"main inventory", "hotbar", "slow", "inventory already open", "chat open", "walking"};

    private static final java.util.List<Integer> LAID = new java.util.ArrayList<>();
    private static int left;

    /** Holds obsidian against a floor and turns, so every block has a free place: ticks at which one went down. */
    private static void obsidian(class_310 mc, class_746 p, boolean on, int t) {
        if (t == 0) {
            for (String c : new String[]{"fill -9 149 -9 9 150 9 stone", "fill -9 151 -9 9 156 9 air", "clear @s", "tp @s 0.5 151 0.5 0 45", "item replace entity @s hotbar.0 with obsidian 64", "item replace entity @s hotbar.1 with end_crystal 64"}) CartTest.cmd(c);
            p.method_31548().method_61496(0);
            hook.Hook.INSTANCE.getModuleManager().getModuleByClass(CrystalOptimizerModule.class).toggle(on);
            LAID.clear();
            left = 64;
        }
        if (t < 30) return;
        p.method_36457(40f);
        p.method_36456((t - 30) * 5f);
        mc.field_1690.field_1904.method_23481(t < 100);
        if (t == 30) net.minecraft.class_304.method_1420(net.minecraft.class_3675.class_307.field_1672.method_1447(1));
        int now = p.method_31548().method_5438(0).method_7947();
        if (now < left) LAID.add(t - 30);
        left = now;
        if (t == 110) System.out.println("CARTTEST TOTEM obsidian held 3.5 s, optimizer " + on + ": " + (64 - now) + " placed, at ticks " + LAID);
    }

    public static void tick(class_310 mc, class_746 p) {
        clock++;
        hook.module.Module m = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(AutoTotemModule.class);
        if (clock == 20) for (hook.module.Module o : hook.Hook.INSTANCE.getModuleManager().c()) if (o.isEnabled()) o.toggle(false);
        int round = (clock - 40) / 60, t = (clock - 40) % 60;
        if (clock < 40) return;
        int ob = clock - 40 - WHAT.length * 60;
        if (ob >= 0 && ob < 240) {
            obsidian(mc, p, ob / 120 == 1, ob % 120);
            return;
        }
        if (ob == 240) {
            System.out.println("CARTTEST DONE ok=" + good + "/" + all);
            mc.method_1592();
            return;
        }
        if (round >= WHAT.length) return;
        if (t == 0) {
            mc.method_1507(null);
            for (String c : new String[]{"gamemode survival", "difficulty peaceful", "fill -9 149 -9 9 150 9 stone", "fill -9 151 -9 9 156 9 air", "clear @s", "tp @s 0.5 151 -6.5 0 0", "item replace entity @s " + (round == 1 ? "hotbar.5" : "inventory.13") + " with totem_of_undying", "item replace entity @s weapon.offhand with totem_of_undying"}) CartTest.cmd(c);
            for (hook.module.setting.Setting s : m.getSettings()) if ("Speed".equals(String.valueOf(s.getName()))) ((hook.module.setting.NumberSetting) s).getValue((double) SPEED[round]);
        }
        if (t == 15) {
            m.toggle(true);
            AutoTotemModule.lastWay = "none";
            AutoTotemModule.lastTook = -1;
            seen = false;
            if (round == 3) mc.method_1507(new class_490(p));
            if (round == 4) mc.method_1507(new net.minecraft.class_408("", false));
            if (round == 5) mc.field_1690.field_1894.method_23481(true);
        }
        if (t == 20) CartTest.cmd("item replace entity @s weapon.offhand with air");
        if (t > 20 && mc.field_1755 instanceof class_490) {
            if (!seen) net.minecraft.class_318.method_22690(mc.field_1697, "totem" + round + ".png", mc.method_1522(), 1, x -> {
            });
            seen = true;
        }
        if (t == 50) {
            boolean client = p.method_6079().method_31574(class_1802.field_8288), closed = round == 3 ? mc.field_1755 instanceof class_490 : round == 4 ? mc.field_1755 instanceof net.minecraft.class_408 : mc.field_1755 == null;
            boolean server = mc.method_1576().method_3760().method_14602(p.method_5667()).method_6079().method_31574(class_1802.field_8288);
            boolean ok = client && server && closed && AutoTotemModule.lastWay.equals(round == 4 ? "none" : "key");
            all++;
            if (ok) good++;
            System.out.println("CARTTEST TOTEM " + (ok ? "ok   " : "FAIL ") + WHAT[round] + " speed " + SPEED[round] + ": off hand client " + client + " server " + server + ", way " + AutoTotemModule.lastWay + " after " + AutoTotemModule.lastTook + " ms, screen right again " + closed + ", inventory seen at a tick " + seen);
            mc.field_1690.field_1894.method_23481(false);
            m.toggle(false);
        }
    }
}
