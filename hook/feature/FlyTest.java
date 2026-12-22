package hook.feature;

import net.minecraft.class_310;
import net.minecraft.class_746;
import net.minecraft.class_3222;

/** Test only (-Dhook.carttest.only=fly): survival flight against the server's kick counter, then falls with every No Fall mode. */
final class FlyTest {
    private static final String[] RUNS = {"fly off", "Abilities", "Velocity", "Abilities nokick", "fall off 12", "fall Packet 12", "fall Packet 70", "fall Packet 200", "fall AirPlace 30", "fall WaterBucket 12", "fall WaterBucket 30", "fall mace 12", "fly down Packet", "fall deadly 12", "fall deadly 40"};
    private static int run, at, ok;
    private static volatile int worst;
    private static volatile float least, damage;
    private static boolean floating;
    private static int count;
    private static double lastY;
    private static double startX, startY, far, high;

    private static void mode(hook.module.Module m, String name) {
        for (var s : m.getSettings()) if (s instanceof hook.module.setting.ModeSetting<?> x && "Mode".contentEquals(s.getName())) for (int i = 0; i < x.getPossibleValues().size(); i++) if (x.getPossibleValues().get(i).name().equals(name)) x.setModeIndex(i);
    }

    private static void on(hook.module.Module m, boolean on) { if (m.isEnabled() != on) m.toggle(); }

    static void tick(class_310 mc, class_746 p) {
        if (run >= RUNS.length) return;
        if (mc.field_1755 instanceof net.minecraft.class_419) { System.out.println("CARTTEST FLY FAIL kicked in " + RUNS[run]); mc.method_1592(); return; }
        var mm = hook.Hook.INSTANCE.getModuleManager();
        hook.module.Module fly = mm.getModuleByClass(FlyModule.class), fall = mm.getModuleByClass(NoFallModule.class);
        String r = RUNS[run];
        String[] w = r.split(" ");
        boolean flight = !w[0].equals("fall"), down = r.startsWith("fly down");
        at++;
        if (at == 1) {
            for (hook.module.Module m : mm.c()) if (m.isEnabled()) m.toggle();
            for (String c : new String[]{"gamemode survival", "difficulty peaceful", "effect clear @s", "attribute @s fall_damage_multiplier base set 1", "attribute @s max_health base set 1024", "effect give @s instant_health 1 20", "clear @s", "fill 56 149 -4 64 150 4 stone", "fill 56 151 -4 64 190 4 air",
                "item replace entity @s hotbar.3 with " + (r.contains("Water") ? "water_bucket" : r.contains("Air") ? "cobblestone 64" : r.contains("mace") ? "mace" : "stick"), "tp @s 60.5 151 0.5 0 0"}) CartTest.cmd(c);
            p.method_31548().method_61496(r.contains("mace") ? 3 : 0);
        }
        if (at == 30) {
            worst = 0;
            mc.method_1576().execute(() -> { class_3222 s = mc.method_1576().method_3760().method_14571().getFirst(); float h = r.contains("deadly") ? 20 : 1024; s.method_6033(h); least = h; });
            CartTest.cmd("tp @s 60.5 " + (151 + (flight ? down ? 40 : 20 : Integer.parseInt(w[2]))) + " 0.5 0 0");
            if (flight && !r.equals("fly off")) { mode(fly, down ? "Abilities" : w[0]); on(fly, true); for (var s : fly.getSettings()) if (s instanceof hook.module.setting.BooleanSetting b && "Anti Kick".contentEquals(s.getName())) b.setValue(!r.contains("nokick")); }
            if (down || !flight && !w[1].equals("off")) { mode(fall, w[1].equals("mace") || w[1].equals("deadly") || down ? "Packet" : w[1]); for (var x : fall.getSettings()) if (x instanceof hook.module.setting.BooleanSetting b && "Only Deadly Falls".contentEquals(x.getName())) b.setValue(w[1].equals("deadly")); on(fall, true); }
        }
        if (at == 36) { floating = true; count = 0; lastY = FlyModule.sentY(); startX = p.method_23321(); startY = p.method_23318(); far = high = 0; }
        if (at > 36) {
            mc.method_1576().execute(() -> {
                class_3222 s = mc.method_1576().method_3760().method_14571().getFirst();
                least = Math.min(least, s.method_6032());
            });
            // the same rule the server kicks by: a step down of more than 0.03125 starts the count anew
            double sent = FlyModule.sentY();
            if (sent != lastY) floating = lastY - sent <= 0.03125 && !p.method_24828();
            lastY = sent;
            count = floating ? count + 1 : 0;
            worst = Math.max(worst, count);
            far = Math.max(far, Math.abs(p.method_23321() - startX));
            high = Math.max(high, p.method_23318() - startY);
        }
        if (flight && !down) {
            mc.field_1690.field_1894.method_23481(!r.contains("nokick") && at > 150 && at < 190);
            mc.field_1690.field_1903.method_23481(at > 200 && at < 220);
        }
        if (down) mc.field_1690.field_1832.method_23481(at > 50);
        if (at < (flight && !down ? 240 : 260)) return;
        mc.field_1690.field_1832.method_23481(false);
        float hurt = (r.contains("deadly") ? 20 : 1024) - least;
        boolean good = switch (r) {
            case "fly off", "fall off 12", "fall mace 12" -> hurt > 5;
            case "fall deadly 12", "fall deadly 40" -> hurt > 5 && hurt < 18;
            case "Abilities nokick" -> worst > 80;
            case "Abilities", "Velocity" -> hurt == 0 && worst < 40 && far > 10 && high > 3;
            default -> hurt == 0 && p.method_23318() < 190;
        };
        if (r.contains("Water")) good &= p.method_31548().method_5438(3).method_31574(net.minecraft.class_1802.field_8705);
        if (good) ok++;
        System.out.println("CARTTEST FLY " + (good ? "ok   " : "FAIL ") + r + ": damage " + hurt + ", floating counter at most " + worst + " of 80, forward " + String.format(java.util.Locale.ROOT, "%.1f, up %.1f, now at y %.2f", far, high, p.method_23318()) + ", hand " + p.method_31548().method_5438(3));
        on(fly, false);
        on(fall, false);
        at = 0;
        if (++run == RUNS.length) {
            System.out.println("CARTTEST DONE ok=" + ok + "/" + run);
            mc.method_1592();
        }
    }
}
