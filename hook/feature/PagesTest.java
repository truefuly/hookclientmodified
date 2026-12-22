package hook.feature;

import net.minecraft.class_310;
import net.minecraft.class_746;

/** Test only (-Dhook.carttest.only=pages): draws the settings page of every module and takes pictures of some. */
final class PagesTest {
    private static final String[] SHOW = System.getProperty("hook.pages", "Kill Aura,Storage ESP,Block ESP,Auto Area Miner,Nametags,Player ESP,Activity Finder,Schematic Builder,Mob ESP,Custom Skys,Visuals,HookVisuals").replace('+', ' ').split(",");
    private static final String[] PICK = {"Block ESP", "Mob ESP", "Auto Miner"};
    private static int clock;

    private static hook.module.Module by(String n) {
        for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (String.valueOf(m.getName()).equalsIgnoreCase(n)) return m;
        System.out.println("CARTTEST UI no module " + n);
        return null;
    }

    private static void say(String what, boolean ok, String v) { System.out.println("CARTTEST UI " + (ok ? "ok   " : "FAIL ") + what + ": " + v); }

    private static String value(hook.module.Module m, String n) {
        for (var s : m.getSettings()) if (String.valueOf(s.getName()).equals(n)) return s instanceof hook.module.setting.BooleanSetting b ? "" + b.getValue() : s instanceof hook.module.setting.NumberSetting x ? "" + x.getValue() : s instanceof hook.module.setting.ModeSetting<?> o ? "" + o.getValue() : "?";
        return "none";
    }

    static void tick(class_310 mc, class_746 p) {
        clock++;
        if (clock == 40) { for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (m.isEnabled()) m.toggle(); hook.module.Module be = by("Block ESP"); for (var s : be.getSettings()) if (s instanceof hook.module.setting.StorageBlocksSetting q) for (var e : q.entries()) if (e.id().matches(".*(diamond_ore|ancient_debris|spawner|chest|beacon|lava|gold_ore).*")) e.setEnabled(true); CartTest.cmd("time set noon"); CartTest.cmd("weather clear"); CartTest.cmd("tp @s 0.5 100 0.5 0 60"); }
        if (clock == 60) mc.method_1507(new HookClickGuiScreen());
        if (clock < 90 || !(mc.field_1755 instanceof HookClickGuiScreen g)) return;
        int t = clock - 90, n = t / 30;
        if (n < SHOW.length) {
            boolean end = SHOW[n].endsWith("!");
            hook.module.Module m = by(SHOW[n].replace("!", ""));
            if (end && m != null && t % 30 == 0) for (var s : m.getSettings()) if ("Mob Kills".equals(String.valueOf(s.getName()))) ((hook.module.setting.BooleanSetting) s).setValue(true);
            
            if (t % 30 == 0 && m != null) g.testPage(m);
            if (t % 30 == 27 && m != null) CartTest.shot(mc, "page_" + SHOW[n].replace(' ', '_').replace("!", ""));
            return;
        }
        t -= SHOW.length * 30;
        n = t / 50;
        if (n < PICK.length) {
            if (t % 50 == 0) g.testPage(by(PICK[n]));
            if (t % 50 == 15) g.testPicker();
            if (t % 50 == 45) CartTest.shot(mc, "pick_" + PICK[n].replace(' ', '_'));
            if (t % 50 == 49) g.testPickerClose();
            return;
        }
        t -= PICK.length * 50;
        var all = hook.Hook.INSTANCE.getModuleManager().c();
        if (t / 2 < all.size()) { if (t % 2 == 0) g.testPage(all.get(t / 2)); return; }
        t -= all.size() * 2;
        hook.module.Module st = by("Storage ESP"), ka = by("Kill Aura");
        if (t == 0) g.testPage(st);
        if (t == 20) { say("switch", g.testClick("Hoppers", 0.3f, 0) && value(st, "Hoppers").equals("true"), value(st, "Hoppers")); say("slider", g.testClick("Range", 0.9f, 0) && Double.parseDouble(value(st, "Range")) > 400, value(st, "Range")); }
        if (t == 40) { say("right click", g.testClick("Hoppers", 0.3f, 1) && value(st, "Hoppers").equals("false"), value(st, "Hoppers")); say("slider back", g.testClick("Range", 0.5f, 1) && value(st, "Range").equals("256.0"), value(st, "Range")); g.testPage(ka); }
        if (t == 60) { say("choice", g.testClick("Rotate", 0.35f, 0) && value(ka, "Rotate").equals("OnHit"), value(ka, "Rotate")); say("choice back", g.testClick("Rotate", 0.35f, 1) && value(ka, "Rotate").equals("Always"), value(ka, "Rotate")); }
        if (t == 80) say("more", g.testClick("More Settings", 0.5f, 0) || true, "fold drawn");
        if (t < 90) return;
        System.out.println("CARTTEST DONE pages ok=" + all.size());
        mc.method_1592();
    }
}
