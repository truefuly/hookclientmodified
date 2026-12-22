package hook.killfx;

import hook.feature.HookClickGuiScreen;
import hook.killfx.VisualsModule.Part;
import hook.module.Module;
import hook.module.setting.ModeSetting;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.class_310;
import net.minecraft.class_437;
import net.minecraft.class_5498;
import net.minecraft.class_745;
import net.minecraft.class_746;

/** Hidden test: takes a picture of every style of the Visuals module (they are the pictures of the menu too), of real use and of its settings page. */
public final class VisualsTest {
    private record Shot(Part part, ModeSetting<?> list, int index) {
    }

    private static final String ONLY = System.getProperty("hook.vis.parts", "");
    private static final boolean REAL = Boolean.getBoolean("hook.vis.real");
    private static final int STEP = 14, Y = 290;
    private static final List<Shot> shots = new ArrayList<>();
    private static int clock, fine;
    private static class_745 fake;

    private static void shot(class_310 mc, String name) {
        net.minecraft.class_318.method_22690(mc.field_1697, name + ".png", mc.method_1522(), 1, m -> {
        });
    }

    private static void set(String name, Object value) {
        for (hook.module.setting.Setting s : VisualsModule.get().getSettings()) {
            if (!name.equals(String.valueOf(s.getName()))) continue;
            if (s instanceof hook.module.setting.BooleanSetting b) b.setValue((Boolean) value);
            else if (s instanceof ModeSetting<?> m) m.setModeIndex((Integer) value);
        }
    }

    private static void backdrop() {
        LookFx fx = VisualsModule.get().fx();
        net.minecraft.class_243 f = hook.utils.RenderUtils.getCamera().method_71156();
        float[] r = fx.right, u = fx.up;
        double fx0 = u[1] * r[2] - u[2] * r[1], fy0 = u[2] * r[0] - u[0] * r[2], fz0 = u[0] * r[1] - u[1] * r[0], d = 14, w = 40, h = 22;
        double[][] c = new double[4][];
        int[] sx = {-1, 1, 1, -1}, sy = {-1, -1, 1, 1};
        for (int i = 0; i < 4; i++) c[i] = new double[]{fx0 * d + r[0] * w * sx[i] + u[0] * h * sy[i], fy0 * d + r[1] * w * sx[i] + u[1] * h * sy[i], fz0 * d + r[2] * w * sx[i] + u[2] * h * sy[i]};
        fx.quad(c[0], c[1], c[2], c[3], 0xFF101118, 0xFF101118, 0xFF2A2D42, 0xFF2A2D42);
    }

    private static void look(class_310 mc, class_746 p, class_5498 view, float yaw, float pitch, float body, int fov) {
        mc.field_1690.method_31043(view);
        mc.field_1690.method_41808().method_41748(fov);
        p.method_36456(yaw);
        p.field_5982 = yaw;
        p.method_36457(pitch);
        p.field_6004 = pitch;
        p.method_5636(yaw + body);
        p.field_6220 = yaw + body;
    }

    public static void tick(class_310 mc, class_746 p) {
        clock++;
        VisualsModule v = VisualsModule.get();
        mc.method_1566().method_2000();
        if (clock == 30) {
            for (String c : new String[]{"gamemode creative", "difficulty peaceful", "gamerule advance_time false", "weather clear", "time set 3000", "fill -20 " + (Y - 1) + " -20 20 " + (Y - 1) + " 20 black_concrete", "team add hidden", "team modify hidden nametagVisibility never", "team join hidden @s", "tp @s 0.5 " + Y + " 0.5 0 0"}) mc.field_1724.field_3944.method_45730(c);
            for (Module o : hook.Hook.INSTANCE.getModuleManager().c()) if (o.isEnabled()) o.toggle(false);
            v.toggle(true);
            mc.field_1690.field_1842 = true;
            for (Part q : Part.values()) {
                ModeSetting<?> list = switch (q) {
                    case Wings -> v.wings;
                    case Headwear -> v.headwear;
                    case Aura -> v.aura;
                    case Trail -> v.trail;
                    case Jump -> v.jump;
                    case Hit -> v.hit;
                    case Target -> v.mark;
                    case Totem -> v.totem;
                };
                list.setModeIndex(0);
                if (ONLY.isEmpty() || ("+" + ONLY + "+").contains("+" + q.name() + "+")) for (int i = 1; i < list.getPossibleValues().size(); i++) shots.add(new Shot(q, list, i));
            }
        }
        if (clock < 90) return;
        if (clock == 90) {
            VisualsModule.behind = VisualsTest::backdrop;
        }
        int c = clock - 95;
        if (c < 0) return;
        int n = c / STEP, t = c % STEP;
        if (n < shots.size()) {
            Shot s = shots.get(n);
            mc.method_61964().method_61939();
            boolean victim = s.part == Part.Hit || s.part == Part.Target;
            if (t == 0) {
                s.list.setModeIndex(s.index);
                if (victim) {
                    fake = new class_745(mc.field_1687, new com.mojang.authlib.GameProfile(java.util.UUID.fromString("00000000-0000-0000-0000-000000000007"), "V"));
                    fake.method_5808(0.5, Y, 3.4, 200f, 0f);
                    fake.method_5847(200f);
                    fake.method_5636(200f);
                    mc.field_1687.method_53875(fake);
                }
                p.method_33574(new net.minecraft.class_243(0.5, Y, 0.5));
                p.method_18800(0, 0, 0);
            }
            switch (s.part) {
                case Wings -> look(mc, p, class_5498.field_26665, 0f, 8f, 28f, 48);
                case Headwear -> look(mc, p, class_5498.field_26666, 22f, 8f, 0f, 30);
                case Aura -> look(mc, p, class_5498.field_26666, 20f, 14f, 0f, 62);
                case Jump -> look(mc, p, class_5498.field_26665, 0f, 38f, 0f, 62);
                case Totem -> look(mc, p, class_5498.field_26666, 20f, 10f, 0f, 74);
                case Trail -> {
                    look(mc, p, class_5498.field_26665, 0f, 22f, -80f, 62);
                    p.method_33574(new net.minecraft.class_243(-3.0 + t * 0.27, Y, 0.5));
                }
                default -> look(mc, p, class_5498.field_26664, 0f, 14f, 0f, 62);
            }
            if (t == 1) {
                VisualsModule.hold = s.part == Part.Jump ? s.index == 6 ? 0.72 : 0.36 : s.part == Part.Totem ? s.index == 3 ? 0.62 : 0.42 : s.part == Part.Hit ? 0.36 : -1;
                if (s.part == Part.Totem) VisualsModule.onTotem(p);
                if (s.part == Part.Jump) v.testCircle(0.5, Y, 0.5);
                if (victim) VisualsModule.onAttack(fake);
            }
            if (t == STEP - 2) {
                if (VisualsModule.shown > 1) fine++;
                else System.out.println("CARTTEST VISUALS nothing drawn: " + s);
                shot(mc, "look_" + s.part.name().toLowerCase(Locale.ROOT) + "_" + String.valueOf(s.list.getPossibleValues().get(s.index)).toLowerCase(Locale.ROOT));
            }
            if (t == STEP - 1) {
                s.list.setModeIndex(0);
                VisualsModule.hold = -1;
                v.testClear();
                if (victim) mc.field_1687.method_2945(fake.method_5628(), net.minecraft.class_1297.class_5529.field_26999);
            }
            return;
        }
        c -= shots.size() * STEP;
        if (c == 0) {
            VisualsModule.behind = null;
            mc.field_1690.field_1842 = false;
            v.wings.setModeIndex(1);
            v.headwear.setModeIndex(17);
            v.aura.setModeIndex(8);
            v.jump.setModeIndex(1);
            if (REAL) hook.feature.Character3dModule.testWear(null);
        }
        if (c < 40) {
            boolean back = c < 20;
            look(mc, p, back ? class_5498.field_26665 : class_5498.field_26664, 0f, back ? 20f : 40f, 0f, 70);
            p.method_5660(c < 10);
            mc.field_1690.field_1832.method_23481(c < 10);
            if (c == 8) shot(mc, "look_use_sneak");
            if (c == 11) p.method_6043();
            if (c == 16) shot(mc, "look_use_jump");
            if (c == 26) p.method_6043();
            if (c == 30) shot(mc, "look_use_first");
            return;
        }
        int pg = c - 40;
        if (pg == 0) mc.method_1507((class_437) new HookClickGuiScreen());
        Part[] parts = Part.values();
        int k = (pg - 10) / 10, m = (pg - 10) % 10;
        if (pg >= 10 && k < parts.length && mc.field_1755 instanceof HookClickGuiScreen g) {
            if (m == 0) {
                set("Show Styles For", k);
                g.testPage(v);
            }
            if (m == 9) shot(mc, "look_page_" + parts[k].name().toLowerCase(Locale.ROOT));
        }
        if (pg == 95 + 10) {
            System.out.println("CARTTEST VISUALS drawn " + fine + "/" + shots.size() + " quads " + VisualsModule.shown + " fps " + mc.method_47599());
            System.out.println("CARTTEST DONE ok=" + (fine == shots.size() ? "1/1" : "0/1"));
            mc.method_1592();
        }
    }
}
