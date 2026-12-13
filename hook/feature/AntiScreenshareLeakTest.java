package hook.feature;

import java.awt.image.BufferedImage;
import java.io.File;
import net.minecraft.class_310;

/** Test only (-Dhook.carttest.only=leak): every client visual on, then the frame recorders get is compared with the plain game. */
public final class AntiScreenshareLeakTest {
    public static final boolean ON = "leak".equals(System.getProperty("hook.carttest.only"));
    private static String want;
    private static int clock;
    private static boolean waited;

    private static String wantFull;
    /** The normal frame (your own view) was just drawn. */
    public static void fullDone() {
        if (wantFull == null) return;
        CartTest.shot(class_310.method_1551(), wantFull);
        wantFull = null;
    }

    /** The clean frame was just drawn into the main target. */
    public static void cleanDone() {
        if (want == null) return;
        CartTest.shot(class_310.method_1551(), want);
        want = null;
    }

    private static void modules(boolean on) {
        for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) {
            if (m instanceof AntiScreenshareModule || m instanceof FreecamModule || m instanceof FreelookModule || m instanceof SeedCrackerModule) continue;
            if (on && m instanceof SchematicBuilderModule) continue;
            boolean mine = m.getCategory() == hook.module.Category.RENDER || m.getCategory() == hook.module.Category.VISUALS || m.getCategory() == hook.module.Category.DONUT || m instanceof HudModule;
            try {
                if (on ? mine && !m.isEnabled() : m.isEnabled()) m.toggle(on);
            } catch (Throwable t) {
                System.out.println("CARTTEST LEAK " + m.getName() + " " + t);
            }
        }
    }

    static void tick(class_310 mc, net.minecraft.class_746 p) {
        clock++;
        if (clock == 1 && !waited) { waited = true; clock = -300; } // popups of other mods fade first
        if (clock == 60) {
            for (String c : new String[]{"gamemode creative", "time set noon", "gamerule doDaylightCycle false", "gamerule advance_time false", "weather clear", "kill @e[type=!player]", "fill -16 150 -6 16 150 30 stone", "fill -16 151 -6 16 162 30 air",
                "setblock -4 151 8 chest", "setblock 3 151 9 barrel", "setblock 0 151 12 spawner", "setblock 5 151 12 ender_chest", "summon zombie -2 151 9 {NoAI:1b,Silent:1b,PersistenceRequired:1b}", "summon cow 2 151 7 {NoAI:1b,Silent:1b,PersistenceRequired:1b}",
                "clear @s", "item replace entity @s hotbar.0 with diamond_sword", "tp @s 0.5 152 -2 0 12"}) CartTest.cmd(c);
            p.method_31548().method_61496(0);
            modules(false);
        }
        if (clock == 200) mc.field_1705.method_1743().method_1808(true);
        if (clock == 205) CartTest.shot(mc, "leak_base");
        if (clock == 206) mc.field_1690.method_31043(net.minecraft.class_5498.field_26665);
        if (clock == 225) CartTest.shot(mc, "leak_base3");
        if (clock == 226) {
            mc.field_1690.method_31043(net.minecraft.class_5498.field_26664);
            modules(true);
            AntiScreenshareModule.instance.toggle(true);
        }
        if (clock >= 226 && clock % 20 == 0) {
            p.method_7353(net.minecraft.class_2561.method_43470("[Hook] client message " + clock), false);
            p.method_7353(net.minecraft.class_2561.method_43470("[Hook] action bar"), true);
        }
        if (clock == 330) { want = "leak_play"; }
        if (clock == 333) wantFull = "leak_mine";
        if (clock == 335) mc.method_1507(hook.Hook.INSTANCE.GUI);
        if (clock == 365) wantFull = "leak_minegui";
        if (clock == 432) wantFull = "leak_minefree";
        if (clock == 370) want = "leak_gui";
        if (clock == 375) mc.method_1507(null);
        if (clock == 380) mc.field_1690.method_31043(net.minecraft.class_5498.field_26665);
        if (clock == 400) want = "leak_third";
        if (clock == 405) mc.field_1690.method_31043(net.minecraft.class_5498.field_26664);
        if (clock == 410) for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (m instanceof FreecamModule f) {
            if (!f.isEnabled()) f.toggle(true);
            System.out.println("CARTTEST LEAK freecam on=" + f.isEnabled());
        }
        if (clock > 412 && clock < 430) mc.field_1690.field_1894.method_23481(true);
        if (clock == 430) mc.field_1690.field_1894.method_23481(false);
        if (clock == 440) want = "leak_freecam";
        if (clock == 431) for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (m instanceof FreecamModule) System.out.println("CARTTEST LEAK freecam later on=" + m.isEnabled());
        if (clock == 441) System.out.println("CARTTEST LEAK player z=" + p.method_23321() + " camera z=" + mc.field_1773.method_19418().method_71156().field_1350);
        if (clock == 445) { modules(false); AntiScreenshareModule.instance.toggle(false); for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (m instanceof FreecamModule) m.toggle(false); mc.field_1705.method_1743().method_1808(true); }
        if (clock == 530) CartTest.shot(mc, "leak_base2");
        if (clock == 560) {
            System.out.println("CARTTEST LEAK status=" + AntiScreenshareModule.status + " active=" + AntiScreenshareModule.active() + " missed=" + want + " fps=" + mc.method_47599());
            compare(mc, "leak_base", "leak_play");
            compare(mc, "leak_base", "leak_gui");
            compare(mc, "leak_base3", "leak_third");
            compare(mc, "leak_base2", "leak_freecam");
            compare(mc, "leak_base", "leak_mine");
            System.out.println("CARTTEST DONE leak");
            mc.method_1592();
        }
    }

    private static void compare(class_310 mc, String a, String b) {
        try {
            File dir = new File(mc.field_1697, "screenshots");
            BufferedImage x = javax.imageio.ImageIO.read(new File(dir, a + ".png")), y = javax.imageio.ImageIO.read(new File(dir, b + ".png"));
            int w = Math.min(x.getWidth(), y.getWidth()), h = Math.min(x.getHeight(), y.getHeight()), n = 0, x0 = w, y0 = h, x1 = -1, y1 = -1;
            BufferedImage d = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) {
                int p = x.getRGB(i, j), q = y.getRGB(i, j);
                int diff = Math.max(Math.abs((p >> 16 & 255) - (q >> 16 & 255)), Math.max(Math.abs((p >> 8 & 255) - (q >> 8 & 255)), Math.abs((p & 255) - (q & 255))));
                if (diff <= 6) continue;
                n++;
                d.setRGB(i, j, 0xFFFFFF);
                x0 = Math.min(x0, i); y0 = Math.min(y0, j); x1 = Math.max(x1, i); y1 = Math.max(y1, j);
            }
            javax.imageio.ImageIO.write(d, "png", new File(dir, "diff_" + b + ".png"));
            System.out.println("CARTTEST LEAK " + b + " differs in " + n + " pixels (" + String.format("%.2f", 100.0 * n / (w * h)) + "%) box " + x0 + "," + y0 + " - " + x1 + "," + y1);
        } catch (Throwable t) {
            System.out.println("CARTTEST LEAK " + b + " " + t);
        }
    }
}
