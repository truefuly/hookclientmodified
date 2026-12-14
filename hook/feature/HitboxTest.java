package hook.feature;

import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_3966;
import net.minecraft.class_745;

/** Test only (-Dhook.carttest.only=hitbox): what the crosshair picks beside a player with and without the HitBox module. */
final class HitboxTest {
    private static int clock;
    private static class_745 fake;

    private record Case(String name, double dist, double side, double expand, String item, String wall, boolean want) {
    }

    // player box half width 0.3; dist = middle to middle
    private static final Case[] CASES = {
        new Case("off, 0.3 beside", 2.5, 0.6, -1, "diamond_sword", "air", false),
        new Case("0.5, straight at it", 2.5, 0.0, 0.5, "diamond_sword", "air", true),
        new Case("0.5, 0.3 beside", 2.5, 0.6, 0.5, "diamond_sword", "air", true),
        new Case("0.5, 0.45 beside", 2.5, 0.75, 0.5, "diamond_sword", "air", true),
        new Case("0.5, 0.7 beside", 2.5, 1.0, 0.5, "diamond_sword", "air", false),
        new Case("0.5, real body out of reach", 3.6, 0.6, 0.5, "diamond_sword", "air", false),
        new Case("1.0, 0.8 beside", 2.0, 1.1, 1.0, "diamond_sword", "air", true),
        new Case("1.5, 1.3 beside", 2.0, 1.6, 1.5, "diamond_sword", "air", true),
        new Case("2.0, 1.8 beside", 1.5, 2.1, 2.0, "diamond_sword", "air", true),
        new Case("0.5, behind a wall", 2.5, 0.6, 0.5, "diamond_sword", "stone", true),
        new Case("0.5, straight behind a wall", 2.5, 0.0, 0.5, "diamond_sword", "stone", true),
        new Case("0.5, behind a wall, crystal in hand", 2.5, 0.0, 0.5, "end_crystal", "stone", false),
        new Case("0.5, behind a wall, pickaxe", 2.5, 0.0, 0.5, "diamond_pickaxe", "stone", false),
        new Case("0.5, behind a wall, too far", 3.8, 0.0, 0.5, "diamond_sword", "stone", false),
        new Case("0.5, in cobwebs", 2.0, 0.0, 0.5, "diamond_sword", "cobweb", true),
        new Case("0.5, in cobwebs, 0.4 beside", 2.0, 0.7, 0.5, "diamond_sword", "cobweb", true),
        new Case("0.5, reach limit, real 2.9", 3.2, 0.6, 0.5, "diamond_sword", "air", true),
        new Case("0.5, spear, 0.4 beside", 3.0, 0.7, 0.5, "diamond_spear", "air", true),
        new Case("0.5, spear, straight at it", 3.0, 0.0, 0.5, "diamond_spear", "air", true),
    };

    static void tick(class_310 mc, net.minecraft.class_746 p) {
        clock++;
        HitboxModule hb = (HitboxModule) hook.Hook.INSTANCE.getModuleManager().getModuleByClass(HitboxModule.class);
        if (clock == 40) {
            for (String c : new String[]{"gamemode survival", "difficulty peaceful", "time set noon", "weather clear", "fill -8 150 -6 8 150 12 stone", "fill -8 151 -6 8 156 12 air", "tp @s 0.5 151 0.5 0 0"}) CartTest.cmd(c);
        }
        if (clock < 100) return;
        int i = (clock - 100) / 30, at = (clock - 100) % 30;
        if (i >= CASES.length) {
            System.out.println("CARTTEST DONE hitbox");
            mc.method_1592();
            return;
        }
        Case c = CASES[i];
        if (at == 0) {
            if (fake != null) fake.method_31745(net.minecraft.class_1297.class_5529.field_26999);
            fake = new class_745(mc.field_1687, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "HitTest"));
            fake.method_5808(0.5 + c.side, 151.0, 0.5 + c.dist, 180.0f, 0.0f);
            mc.field_1687.method_53875(fake);
            CartTest.cmd("item replace entity @s weapon.mainhand with " + c.item);
            CartTest.cmd("fill -2 151 2 2 153 2 " + c.wall);
            hb.toggle(c.expand >= 0);
            if (c.expand >= 0) hb.testExpand(c.expand);
        }
        p.method_36456(0.0f);
        p.method_36457(8.0f);
        if (at == 27) {
            var t = mc.field_1765;
            boolean hit = t instanceof class_3966 e && e.method_17782() == fake;
            double real = Math.sqrt(fake.method_5829().method_49271(p.method_33571()));
            System.out.println("CARTTEST HITBOX " + (hit == c.want ? "ok   " : "FAIL ") + c.name + ": picked=" + hit + " wanted=" + c.want + " real distance=" + String.format(java.util.Locale.ROOT, "%.2f", real)
                + " target=" + (t == null ? "none" : t.method_17783() + " " + String.format(java.util.Locale.ROOT, "%.2f", t.method_17784().method_1022(p.method_33571()))));
        }
    }
}
