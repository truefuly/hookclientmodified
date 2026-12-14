package hook.feature;

import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import java.util.concurrent.TimeUnit;
import net.minecraft.class_1297;
import net.minecraft.class_1511;
import net.minecraft.class_1802;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_304;
import net.minecraft.class_310;
import net.minecraft.class_3218;
import net.minecraft.class_3675;
import net.minecraft.class_746;

/** Developer self-test: crystals and anchors with made-up ping, clicked like a person would. */
final class PvpTest {
    private static int clock, run = -1, since, explosions;
    private static volatile int ping;
    private static boolean wired;
    private static final java.util.Set<Integer> seen = new java.util.HashSet<>();
    private static volatile int placed, left;
    private static volatile boolean anchorThere, anchorCharged;
    private static int goneAt, placedAt;

    /** crystal runs: ping, module on. */
    private static final int[][] CRYSTAL = {{0, 0}, {0, 1}, {60, 0}, {60, 1}, {150, 0}, {150, 1}, {60, 2}, {60, 3}, {0, -4}, {0, 4}, {60, -4}, {60, 4}, {150, 4}, {60, -5}, {0, 5}, {60, 5}, {150, 5}};
    private static final String[] ANCHOR = {"speed 10 totem", "speed 8 totem", "speed 5 totem", "speed 1 totem", "speed 8 no-totem", "speed 8 anchor-mode", "speed 8 inventory-glowstone", "speed 10 totem ping", "speed 8 no-glowstone", "speed 8 standing"};

    private static void wire(class_310 mc) {
        try {
            for (var f : net.minecraft.class_2535.class.getDeclaredFields()) if (f.getType() == Channel.class) {
                f.setAccessible(true);
                Channel c = (Channel) f.get(mc.method_1562().method_48296());
                c.pipeline().addBefore("packet_handler", "hook_test_lag", new ChannelDuplexHandler() {
                    @Override
                    public void channelRead(ChannelHandlerContext ctx, Object msg) {
                        ctx.executor().schedule(() -> ctx.fireChannelRead(msg), ping / 2, TimeUnit.MILLISECONDS);
                    }

                    @Override
                    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
                        ctx.executor().schedule(() -> { ctx.writeAndFlush(msg, promise); }, ping / 2, TimeUnit.MILLISECONDS);
                    }
                });
            }
            wired = true;
        } catch (Throwable t) {
            System.out.println("CARTTEST PVP no lag: " + t);
        }
    }

    private static void module(Class<? extends hook.module.Module> c, boolean on) {
        hook.module.Module m = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(c);
        if (m.isEnabled() != on) m.toggle();
    }

    private static void set(String name, Object value) {
        for (var s : hook.Hook.INSTANCE.getModuleManager().getModuleByClass(AnchorMacroModule.class).getSettings()) {
            if (!name.contentEquals(s.getName())) continue;
            if (s instanceof hook.module.setting.NumberSetting n) n.getValue((double) value);
            if (s instanceof hook.module.setting.BooleanSetting b) b.setValue((boolean) value);
            if (s instanceof hook.module.setting.ModeSetting<?> m) m.setModeIndex((int) value);
        }
    }

    private static void click(int button) {
        class_304.method_1420(class_3675.class_307.field_1672.method_1447(button));
    }

    static void tick(class_310 mc, class_746 p) {
        clock++;
        if (clock == 20) {
            for (hook.module.Module o : hook.Hook.INSTANCE.getModuleManager().c()) if (o.isEnabled()) o.toggle();
            for (String c : new String[]{"gamemode survival", "difficulty normal", "gamerule spawn_mobs false", "time set noon", "effect give @s resistance infinite 255 true", "effect give @s saturation infinite 10 true", "attribute @s explosion_knockback_resistance base set 1", "attribute @s knockback_resistance base set 1",
                "kill @e[type=!player]", "fill -6 149 -6 6 150 6 bedrock", "fill -6 151 -6 6 156 6 air", "clear @s"}) CartTest.cmd(c);
            if (!wired) wire(mc);
        }
        if (clock < 80) return;
        if (run < 0) begin(0);
        since++;
        if (run < CRYSTAL.length) crystal(mc, p, CRYSTAL[run]);
        else if (run < CRYSTAL.length + ANCHOR.length) anchor(mc, p, ANCHOR[run - CRYSTAL.length]);
        else if (since == 5) {
            System.out.println("CARTTEST DONE pvp");
            CartTest.cmd("attribute @s explosion_knockback_resistance base reset");
            CartTest.cmd("attribute @s knockback_resistance base reset");
            CartTest.cmd("effect clear @s");
            CartTest.cmd("gamemode creative");
        } else if (since == 20) mc.method_1592();
    }

    private static void begin(int r) {
        run = r;
        since = 0;
    }

    private static void server(class_310 mc, java.util.function.Consumer<class_3218> what) {
        mc.method_1576().execute(() -> what.accept(mc.method_1576().method_30002()));
    }

    private static int count(Iterable<class_1297> all) {
        int n = 0;
        for (class_1297 e : all) if (e instanceof class_1511) n++;
        return n;
    }

    /** 4 = spams the left button 14 times a second like a hand does, 5 = 40 times a second; below 0 the same with the module off; 1 = module on, 2 = the server never lets the crystal in, 3 = weakness (hits do nothing). */
    private static void crystal(class_310 mc, class_746 p, int[] r) {
        if (since == 1) {
            ping = 0;
            module(CrystalOptimizerModule.class, r[1] > 0);
            module(AnchorMacroModule.class, false);
            CartTest.cmd("kill @e[type=end_crystal]");
            CartTest.cmd("effect clear @s weakness");
            CartTest.cmd("item replace entity @s hotbar.0 with end_crystal 64");
            CartTest.cmd("setblock 0 151 3 obsidian");
            CartTest.cmd("setblock 0 153 3 air");
            CartTest.cmd("tp @s 0.5 151 0.5 0 0");
            if (r[1] == 3) CartTest.cmd("effect give @s weakness infinite 5 true");
            p.method_31548().method_61496(0);
        }
        if (since == 20) {
            ping = r[0];
            if (r[1] == 2) {
                // only the server knows about this block
                server(mc, w -> w.method_8652(new class_2338(0, 152, 3), class_2246.field_10499.method_9564(), 0));
            }
        }
        if (since < 30) return;
        p.method_36456(0f);
        p.method_36457(13.5f);
        if (since < 130) {
            // holds the right button, taps the left one 10 times a second
            mc.field_1690.field_1904.method_23481(true);
            int how = Math.abs(r[1]);
            if (how < 4) {
                if (since % 2 == 0) click(0);
            } else {
                // a real button is also down for a while, that is when the game would start to dig
                boolean down = how == 5 || since % 10 != 2 && since % 10 != 5 && since % 10 != 8;
                mc.field_1690.field_1886.method_23481(down);
                if (down) click(0);
                if (how == 5) click(0);
            }
            if (since == 125 && r[1] >= 2) System.out.println("CARTTEST PVP during, crystals shown " + count(mc.field_1687.method_18112()));
            return;
        }
        mc.field_1690.field_1904.method_23481(false);
        mc.field_1690.field_1886.method_23481(false);
        if (since == 190) {
            int client = count(mc.field_1687.method_18112());
            server(mc, w -> {
                int used = 64 - mc.method_1576().method_3760().method_14571().get(0).method_31548().method_5438(0).method_7947();
                int srv = count(w.method_27909());
                System.out.println("CARTTEST PVP crystal ping " + r[0] + " mode " + r[1] + ": placed " + used + " in 5 s, left server " + srv + " client " + client + (srv == client ? " ok" : " DIFFERENT"));
                w.method_8652(new class_2338(0, 152, 3), class_2246.field_10124.method_9564(), 3);
            });
        }
        if (since == 200) begin(run + 1);
    }

    private static void anchor(class_310 mc, class_746 p, String what) {
        class_2338 at = new class_2338(0, 151, 2);
        if (since == 1) {
            ping = 0;
            module(CrystalOptimizerModule.class, false);
            module(AnchorMacroModule.class, true);
            for (String c : new String[]{"kill @e[type=!player]", "effect clear @s weakness", "fill -6 149 -6 6 150 6 bedrock", "fill -6 151 -6 6 156 6 air", "clear @s", "tp @s 0.5 151 0.5 0 0", "item replace entity @s hotbar.2 with respawn_anchor " + (what.contains("no-totem") ? 1 : 5)}) CartTest.cmd(c);
            if (what.contains("inventory-g")) CartTest.cmd("item replace entity @s inventory.4 with glowstone 10");
            else if (!what.contains("no-glow")) CartTest.cmd("item replace entity @s hotbar.4 with glowstone 10");
            if (!what.contains("no-totem")) CartTest.cmd("item replace entity @s hotbar.7 with totem_of_undying");
            if (what.contains("standing")) CartTest.cmd("setblock 0 151 2 respawn_anchor");
            p.method_31548().method_61496(2);
            set("Speed", Double.parseDouble(what.split(" ")[1]));
            set("Blow Up With", what.contains("anchor-mode") ? 1 : 0);
            set("Standing Anchors Too", what.contains("standing"));
            goneAt = -1;
            anchorThere = anchorCharged = false;
        }
        p.method_36456(0f);
        p.method_36457(34f);
        if (since < 30) return;
        if (since == 30) {
            ping = what.contains("ping") ? 100 : 0;
            click(1);
            return;
        }
        boolean now = mc.field_1687.method_8320(at).method_27852(class_2246.field_23152);
        if (now) anchorThere = true;
        if (anchorThere && !now && goneAt < 0) goneAt = since - 31;
        if (since == 75) {
            var inv = p.method_31548();
            int glow = 0, anchors = 0;
            for (int i = 0; i < 36; i++) {
                if (inv.method_5438(i).method_31574(class_1802.field_8801)) glow += inv.method_5438(i).method_7947();
                if (inv.method_5438(i).method_31574(class_1802.field_23141)) anchors += inv.method_5438(i).method_7947();
            }
            System.out.println("CARTTEST PVP anchor [" + what + "] blown after " + goneAt + " ticks, slot " + (inv.method_67532() + 1) + ", glowstone " + glow + ", anchors " + anchors + ", inv glowstone back " + inv.method_5438(13).method_31574(class_1802.field_8801));
            begin(run + 1);
        }
    }
}
