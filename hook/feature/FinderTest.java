package hook.feature;

import net.minecraft.class_310;
import net.minecraft.class_746;
import net.minecraft.class_2338;
import net.minecraft.class_2622;
import net.minecraft.class_2246;
import net.minecraft.class_2627;

/** Test only (-Dhook.carttest.only=finder): a hidden base, single clues, natural structures and the age of chunks. */
final class FinderTest {
    private static int clock, ok, all, far;
    private static long fpsAt;

    private static <T> T mod(Class<T> c) { for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (c.isInstance(m)) return c.cast(m); return null; }

    private static void check(String name, boolean good, String what) {
        all++;
        if (good) ok++;
        System.out.println("CARTTEST FIND " + (good ? "ok   " : "FAIL ") + name + ": " + what);
    }

    private static void run(String... l) { for (String c : l) CartTest.cmd(c); }

    private static String ages(class_746 p) {
        int o = 0, n = 0, u = 0, cx = (int) Math.floor(p.method_23317()) >> 4, cz = (int) Math.floor(p.method_23321()) >> 4;
        for (int x = cx - 6; x <= cx + 6; x++) for (int z = cz - 6; z <= cz + 6; z++) { int a = BaseSense.ageOf(x, z); if (a < 0) o++; else if (a > 0) n++; else u++; }
        far = o * 1000 + n;
        return "visited " + o + ", new " + n + ", unknown " + u + ", last packed " + BaseSense.lastPacked;
    }

    private static String bases(int least) {
        StringBuilder b = new StringBuilder();
        for (FinderModules.Base x : FinderModules.bases()) if (x.sure() >= least) { b.append((int) x.px()).append(',').append((int) x.py()).append(',').append((int) x.pz()).append(" ").append(x.sure()).append("% ("); for (FinderModules.Clue c : x.clues()) b.append(c.points()).append(' ').append(c.why()).append("; "); b.append(") | "); }
        return b.toString();
    }

    static void tick(class_310 mc, class_746 p) {
        clock++;
        if (clock == 40) {
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (m.isEnabled()) m.toggle();
            run("gamemode creative", "difficulty peaceful", "time set day", "gamerule spawn_mobs false", "kill @e[type=!player]", "tp @s 3010 80 3036 0 60", "effect give @s night_vision infinite 0 true");
        }
        if (clock == 100) {
            for (int y = 0; y < 46; y += 12) run("fill 3024 " + y + " 3024 3079 " + Math.min(45, y + 11) + " 3047 stone");
        }
        if (clock == 110) {
            run("fill 3026 20 3030 3050 21 3030 air", "fill 3051 20 3027 3058 23 3034 air", "setblock 3052 20 3034 furnace", "setblock 3053 20 3034 enchanting_table", "setblock 3054 20 3034 anvil", "setblock 3057 20 3034 torch", "setblock 3057 20 3028 torch",
                "fill 3070 25 3040 3070 45 3040 air", "setblock 3030 10 3040 deepslate[axis=x]", "setblock 3031 10 3040 deepslate[axis=z]", "setblock 3033 10 3040 deepslate");
            for (int i = 0; i < 5; i++) run("setblock " + (3052 + i) + " 20 3027 chest");
            // far away from it, each clue alone
            run("fill 3150 100 3036 3158 100 3044 stone", "fill 3151 101 3037 3151 105 3041 obsidian", "fill 3151 102 3038 3151 104 3040 nether_portal[axis=z]");
            run("setblock 3010 100 3160 spawner{SpawnData:{entity:{id:\"minecraft:skeleton\"}}}", "setblock 3012 100 3160 torch");
            run("fill 2900 99 3030 2910 99 3040 grass_block");
            for (int i = 0; i < 12; i++) run("summon cow " + (2902 + i % 4) + " 100 " + (3032 + i / 4) + " {NoAI:1b,Silent:1b}");
            run("playerspawn SlamBot at 3010 101 2990");
            run("fill 3005 100 2985 3015 100 2995 stone", "setblock 3010 101 2992 chest");
        }
        if (clock == 120) for (Class<?> c : new Class<?>[]{FinderModules.Bases.class, FinderModules.BaseMap.class, FinderModules.Stashes.class, FinderModules.HiddenOnes.class, FinderModules.Activity.class, FinderModules.Visited.class, FinderModules.Lights.class, FinderModules.Tunnels.class, FinderModules.Placed.class, FinderModules.Growth.class, FinderModules.Farms.class, FinderModules.Spawners.class, FinderModules.Portals.class, FinderModules.Storage.class}) {
            hook.module.Module m = (hook.module.Module) mod(c);
            for (var s : m.getSettings()) if (s instanceof hook.module.setting.BooleanSetting b && String.valueOf(s.getName()).equals("Hide Visible Players")) b.setValue(false);
            m.toggle();
        }
        if (clock == 160) run("gamemode survival SlamBot", "tp SlamBot 3010.5 101 2990.5 0 20");
        if (clock == 200) run("player SlamBot look at 3010.5 101.6 2992.4", "player SlamBot use once");
        if (clock == 180) {
            // what an anti x-ray server does: tells about a shulker where it shows stone
            class_2338 q = new class_2338(3040, 30, 3040);
            class_2627 b = new class_2627(q, class_2246.field_10603.method_9564());
            b.method_31662(mc.field_1687);
            BaseSense.packet(class_2622.method_38585(b));
        }
        if (clock == 235) run("tp @s 2996 46 2998 -60 20");
        if (clock == 260) {
            check("hidden", mod(FinderModules.HiddenOnes.class).testCount() == 1, mod(FinderModules.HiddenOnes.class).testCount() + " found");
            check("activity", mod(FinderModules.Activity.class).testCount() >= 1, mod(FinderModules.Activity.class).testCount() + " signals");
            check("stash", mod(FinderModules.Stashes.class).testGroups() >= 1, mod(FinderModules.Stashes.class).testGroups() + " groups");
            check("lamps", mod(FinderModules.Lights.class).testLamps() >= 2, mod(FinderModules.Lights.class).testLamps() + " lamps, " + mod(FinderModules.Lights.class).testOdd() + " odd");
            check("tunnel", mod(FinderModules.Tunnels.class).testRuns() >= 1, mod(FinderModules.Tunnels.class).testRuns() + " runs");
            check("shaft", mod(FinderModules.Tunnels.class).testShafts() == 1, mod(FinderModules.Tunnels.class).testShafts() + " shafts");
            check("placed", mod(FinderModules.Placed.class).testCount() >= 3, mod(FinderModules.Placed.class).testCount() + " blocks");
            check("farm", mod(FinderModules.Farms.class).testNames().contains("Animal pen"), mod(FinderModules.Farms.class).testNames());
            check("spawner", mod(FinderModules.Spawners.class).testCount() == 1 && mod(FinderModules.Spawners.class).testUsed() == 1, mod(FinderModules.Spawners.class).testCount() + " found, " + mod(FinderModules.Spawners.class).testUsed() + " used");
            check("portal", mod(FinderModules.Portals.class).testCount() == 9, mod(FinderModules.Portals.class).testCount() + " blocks");
            check("storage", mod(FinderModules.Storage.class).testCount() >= 6, mod(FinderModules.Storage.class).testCount() + " containers");
            String b = bases(55);
            boolean near = false;
            for (FinderModules.Base x : FinderModules.bases()) if (x.sure() >= 55 && Math.hypot(x.px() - 3054, x.pz() - 3031) < 12 && Math.abs(x.py() - 20) < 6) near = true;
            check("base", near, b + " fps " + mc.method_47599());
            StringBuilder ms = new StringBuilder();
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (m instanceof FinderModules.Find x && m.isEnabled()) ms.append(m.getName()).append(String.format(java.util.Locale.ROOT, " %.2f, ", x.spent));
            System.out.println("CARTTEST FIND ms per tick: " + ms);
            CartTest.shot(mc, "find_base");
        }
        // torches whose blocks the server hides: only their light is left
        if (clock == 265) for (int x : new int[]{3057}) for (int z : new int[]{3034, 3028}) mc.field_1687.method_8652(new class_2338(x, 20, z), class_2246.field_10124.method_9564(), 16 | 2);
        // natural structures far away: none of them may look like a base
        if (clock == 300) {
            run("tp @s 6000 130 6000 0 90", "forceload add 5880 5880 6120 6120");
        }
        if (clock == 360) { int i = 0; for (String s : new String[]{"village_plains", "trial_chambers", "stronghold", "mineshaft", "pillager_outpost", "desert_pyramid", "jungle_pyramid", "igloo", "ancient_city", "mansion", "monument", "trail_ruins"}) { run("place structure " + s + " " + (5900 + (i % 4) * 66) + " 70 " + (5900 + i / 4 * 100)); i++; } run("kill @e[type=item]"); }
        if (clock == 760) {
            int zones = 0, soft = 0;
            for (BaseFinder.ChunkData cd : BaseFinder.all()) { if (BaseFinder.natural(cd)) zones++; soft += cd.count(BaseFinder.STORAGE_W) + cd.count(BaseFinder.BASE_W) + cd.count(BaseFinder.LIGHT_W); }
            System.out.println("CARTTEST FIND structure chunks " + zones + ", blocks in them that look like a player's " + soft);
            String b = bases(55);
            check("structures", b.isEmpty(), b.isEmpty() ? "nothing marked" : b);
            System.out.println("CARTTEST FIND weak hints there: " + bases(25));
            run("forceload remove all", "execute in the_nether run tp @s " + (far = 40_000 + (int) (System.currentTimeMillis() % 900_000L)) + " 80 0");
        }
        if (clock == 1060) { String a = ages(p); check("new chunks", far % 1000 > 100 && far / 1000 < 8, a); fpsAt = (long) p.method_23317(); run("tp @s " + (fpsAt + 3000) + " 80 0"); }
        if (clock == 1360) run("save-all flush", "tp @s " + fpsAt + " 80 0");
        if (clock == 1600) { String a = ages(p); check("visited chunks", far / 1000 > 100, a); CartTest.shot(mc, "find_ages"); }
        if (clock == 1620) {
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (m.isEnabled()) m.toggle();
            run("execute in overworld run tp @s 0.5 202 0.5", "player SlamBot kill", "kill @e[type=!player]", "effect clear @s", "gamerule spawn_mobs true");
        }
        if (clock == 1650) { System.out.println("CARTTEST DONE finder ok=" + ok + "/" + all); mc.method_1592(); }
    }
}
