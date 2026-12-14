package hook.killfx;

import hook.feature.CartTest;
import hook.feature.HookClickGuiScreen;
import hook.module.Module;
import net.minecraft.class_2398;
import net.minecraft.class_310;
import net.minecraft.class_437;
import net.minecraft.class_5498;
import net.minecraft.class_745;
import net.minecraft.class_746;

/** Hidden test: takes pictures of everything the Visuals module can show, and of its settings page. */
public final class VisualsTest {
    private static final int[] CLOSE = {1, 2, 3, 5, 8, 9, 14, 15, 16, 17, 18, 19};
    private static final String[] WHO = System.getProperty("hook.vis.who", "tung,spongebob,batman,skibidi,neighbor,banana").split(",");
    private static int clock;
    private static class_745 fake;

    private static void shot(class_310 mc, String name) {
        net.minecraft.class_318.method_22690(mc.field_1697, name + ".png", mc.method_1522(), 1, m -> {
        });
    }

    private static void set(String name, Object value) {
        for (hook.module.setting.Setting s : VisualsModule.get().getSettings()) {
            if (!name.equals(String.valueOf(s.getName()))) continue;
            if (s instanceof hook.module.setting.BooleanSetting b) b.setValue((Boolean) value);
            else if (s instanceof hook.module.setting.ModeSetting<?> m) m.setModeIndex((Integer) value);
        }
    }

    public static void tick(class_310 mc, class_746 p) {
        clock++;
        VisualsModule v = VisualsModule.get();
        if (clock == 30) {
            for (String c : new String[]{"gamemode survival", "difficulty peaceful", "gamerule advance_time false", "weather clear", "time set " + System.getProperty("hook.vis.time", "3000"), "fill -24 149 -24 24 150 24 grass_block", "fill -24 151 -24 24 170 24 air", "tp @s 0.5 151 0.5 0 10"}) CartTest.cmd(c);
            for (Module o : hook.Hook.INSTANCE.getModuleManager().c()) if (o.isEnabled()) o.toggle(false);
            v.toggle(true);
            // particles at the lowest level: the own ones have to show anyway
            mc.field_1690.method_42475().method_41748(net.minecraft.class_4066.field_18199);
        }
        if (clock < 90) return;
        if (clock < 250) mc.field_1690.field_1842 = true;
        else if (clock == 250) mc.field_1690.field_1842 = false;
        VisualsModule.Hat[] hats = VisualsModule.Hat.values();
        int c = clock - 90;
        if (c == 0) {
            mc.field_1690.method_31043(class_5498.field_26666);
            mc.field_1690.method_41808().method_41748(40);
        }
        int hat = c / 8 + 1;
        if (hat < hats.length) {
            if (c % 8 == 0) {
                set("Hat", hat);
                p.method_36456(hat % 2 == 0 ? -25f : 25f);
                p.method_36457(12f);
            }
            if (c % 8 == 7) shot(mc, "vis_hat" + String.format("%02d", hat));
            return;
        }
        c -= (hats.length - 1) * 8 + 8;
        // close up, to judge the surfaces
        if (c >= 0 && c < CLOSE.length * 8) {
            if (c % 8 == 0) {
                set("Hat", CLOSE[c / 8]);
                mc.field_1690.method_41808().method_41748(30);
                p.method_36456(20f);
                p.method_36457(16f);
            }
            if (c % 8 == 7) shot(mc, "vis_near" + String.format("%02d", CLOSE[c / 8]));
            return;
        }
        c -= CLOSE.length * 8;
        // hats on 3D characters
        if (c >= 0 && c < WHO.length * 240) {
            int w = c / 240, t = c % 240 - 140;
            if (t == -140) {
                mc.field_1690.method_41808().method_41748(55);
                set("Own Crosshair", true);
                mc.field_1690.field_1842 = false;
                hook.feature.Character3dModule.testWear(WHO[w]);
            }
            if (t == 60 || t == 72 || t == 84) {
                set("Hat", t == 60 ? 1 : t == 72 ? 2 : 17);
                p.method_36456(t == 72 ? -150f : 25f);
                p.method_36457(t == 84 ? 30f : 10f);
            }
            if (t == 71 || t == 83 || t == 95) shot(mc, "vis_char" + w + "_" + t);
            return;
        }
        c -= WHO.length * 240;
        if (c == 0) {
            hook.feature.Character3dModule.testWear(null);
            set("Hat", 1);
            mc.field_1690.method_31043(class_5498.field_26665);
            mc.field_1690.method_41808().method_41748(70);
            p.method_36456(0f);
            p.method_36457(38f);
        }
        if (c == 4) p.method_6043();
        if (c == 6 || c == 8 || c == 11 || c == 14 || c == 17 || c == 19 || c == 21 || c == 24 || c == 28 || c == 34) shot(mc, "vis_jump" + String.format("%02d", c));
        // fighting, with the target ring and the trail
        if (c == 40) {
            mc.field_1690.method_31043(class_5498.field_26664);
            p.method_36457(4f);
            fake = new class_745(mc.field_1687, new com.mojang.authlib.GameProfile(java.util.UUID.fromString("00000000-0000-0000-0000-000000000007"), "Victim"));
            fake.method_5808(0.5, 151, 3.6, 180f, 0f);
            fake.method_5847(180f);
            fake.method_5636(180f);
            mc.field_1687.method_53875(fake);
            set("Own Crosshair", false);
        }
        if (c == 42) shot(mc, "vis_normal_crosshair");
        if (c == 43) {
            set("Target Ring", true);
            set("Own Crosshair", true);
        }
        for (int k = 0; k < 5; k++) {
            int at = c - 44 - k * 16;
            if (at == 0) {
                set("Particle Style", k);
                mc.field_1713.method_3061(fake, class_2398.field_11205);
                mc.field_1713.method_3061(fake, class_2398.field_11208);
                VisualsModule.onAttack(fake);
            }
            if (at == 1 || at == 4 || at == 8 || at == 12) shot(mc, "vis_crit" + k + "_" + String.format("%02d", at));
        }
        if (c == 126) {
            set("Trail", true);
            set("Rainbow", Boolean.getBoolean("hook.vis.rainbow"));
            mc.field_1690.method_31043(class_5498.field_26666);
            p.method_36456(40f);
            p.method_36457(10f);
        }
        if (c > 126 && c < 146) {
            p.method_18800(-Math.sin(Math.toRadians(130)) * 0.3, p.method_18798().field_1351, Math.cos(Math.toRadians(130)) * 0.3);
            if (c == 130) p.method_6043();
            if (c % 4 == 1) shot(mc, "vis_trail" + c);
        }
        int pg = c - 150;
        if (pg == 0) {
            mc.field_1690.method_31043(class_5498.field_26664);
            mc.method_1507((class_437) new HookClickGuiScreen());
        }
        if (pg == 10 && mc.field_1755 instanceof HookClickGuiScreen g) g.testPage(v);
        if (pg == 30) shot(mc, "vis_page0");
        if (pg > 30 && pg < 100 && pg % 10 == 1 && mc.field_1755 instanceof HookClickGuiScreen g) g.testPageScroll((pg / 10 - 2) / 7f);
        if (pg > 30 && pg < 100 && pg % 10 == 9) shot(mc, "vis_page" + pg / 10);
        if (pg == 100 && mc.field_1755 instanceof HookClickGuiScreen g) g.testPage(KillAnimationModule.get());
        if (pg == 101 && mc.field_1755 instanceof HookClickGuiScreen g) g.testPageScroll(0f);
        if (pg == 120) shot(mc, "vis_kill0");
        if (pg == 121 && mc.field_1755 instanceof HookClickGuiScreen g) g.testPageScroll(0.5f);
        if (pg == 130) shot(mc, "vis_kill1");
        if (pg == 131 && mc.field_1755 instanceof HookClickGuiScreen g) g.testPageScroll();
        if (pg == 140) shot(mc, "vis_kill2");
        if (pg == 150) {
            System.out.println("CARTTEST VISUALS done quads " + VisualsModule.shown + " ready " + Fx.ready() + " models " + Fx.modelsReady() + " fps " + mc.method_47599());
            System.out.println("CARTTEST DONE ok=1/1");
            mc.method_1592();
        }
    }
}
