package hook.feature;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.class_1268;
import net.minecraft.class_1304;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_1937;
import net.minecraft.class_2338;
import net.minecraft.class_2415;
import net.minecraft.class_243;
import net.minecraft.class_2470;
import net.minecraft.class_2680;
import net.minecraft.class_310;
import net.minecraft.class_3499;
import net.minecraft.class_745;
import net.minecraft.class_746;

/** -Dhook.carttest.only=ownsb: own schematics without Litematica: reading, turning, hologram, screen, paste, every build mode. */
final class SbOwnTest {
    private static final int X = 5000, Y = -60, Z = 5000;
    private static int stage, at, ok, all, start, shots;
    private static boolean busy;
    private static SbSchematic.Data house;
    private static SchematicScreen screen;
    private static class_745 mate;
    private static final java.util.Set<Long> mateSeen = new java.util.HashSet<>();
    private static int mateNear, mateFar;
    private static float walked;

    private static void check(String name, boolean good, String info) {
        all++;
        if (good) ok++;
        System.out.println("CARTTEST OWNSB " + (good ? "ok   " : "FAIL ") + name + " " + info);
    }

    private static void next() {
        stage++;
        at = 0;
    }

    private static SchematicBuilderModule sb() {
        return SchematicBuilderModule.instance;
    }

    private static void clear() {
        for (int y = Y; y <= Y + 20; y++) CartTest.cmd("fill " + (X - 10) + " " + y + " " + (Z - 10) + " " + (X + 30) + " " + y + " " + (Z + 30) + " air");
        CartTest.cmd("fill " + (X - 10) + " -61 " + (Z - 10) + " " + (X + 30) + " -61 " + (Z + 30) + " grass_block");
        CartTest.cmd("kill @e[type=item]");
    }

    /** {matching, wanted} */
    private static int[] compare(class_310 mc, SbSchematic s, boolean exact) {
        int good = 0, n = 0, told = 0;
        int[] b = s.box();
        for (int x = b[0]; x <= b[3]; x++) for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) {
            class_2338 p = new class_2338(x, y, z);
            class_2680 want = s.method_8320(p), have = mc.field_1687.method_8320(p);
            if (want.method_26215()) continue;
            n++;
            if (exact ? want == have : SbWorld.matches(want, have)) good++;
            else if (told++ < 6) System.out.println("CARTTEST OWNSB   differs " + p.method_23854() + " want " + want + " have " + have);
        }
        return new int[]{good, n};
    }

    private static void materials(SbSchematic.Data d) {
        CartTest.cmd("clear @s");
        for (Map.Entry<class_1792, Integer> e : d.materials().entrySet()) CartTest.cmd("give @s " + net.minecraft.class_7923.field_41178.method_10221(e.getKey()) + " " + (e.getValue() + 3));
        for (String t : new String[]{"cobblestone 40", "diamond_pickaxe", "diamond_axe", "diamond_shovel"}) CartTest.cmd("give @s " + t);
    }

    private static boolean same(SbSchematic.Data a, SbSchematic.Data b) {
        if (a == null || b == null || a.sx != b.sx || a.sy != b.sy || a.sz != b.sz) return false;
        for (int x = 0; x < a.sx; x++) for (int y = 0; y < a.sy; y++) for (int z = 0; z < a.sz; z++) if (a.at(x, y, z) != b.at(x, y, z)) return false;
        return true;
    }

    private static void files() throws Exception {
        Path f = SbSchematic.folder().resolve("hooktest");
        for (String n : new String[]{"plains_small_house_1", "plains_medium_house_1"}) {
            SbSchematic.Data a = SbSchematic.parse(f.resolve(n + ".nbt"));
            check(n + " nbt", a.blocks > 50 && a.unknown == 0, a.sx + "x" + a.sy + "x" + a.sz + " blocks=" + a.blocks + " unknown=" + a.unknown);
            check(n + " schem v2", same(a, SbSchematic.parse(f.resolve(n + "_v2.schem"))), "");
            check(n + " schem v3", same(a, SbSchematic.parse(f.resolve(n + "_v3.schem"))), "");
            if (house == null) house = a;
        }
        // turning and mirroring: the same result as the game's own structure placing
        int bad = 0;
        class_2470[] rots = {class_2470.field_11467, class_2470.field_11463, class_2470.field_11464, class_2470.field_11465};
        class_2415[] mirs = {class_2415.field_11302, class_2415.field_11300, class_2415.field_11301};
        for (int r = 0; r < 4; r++) for (int m = 0; m < 3; m++) {
            SbSchematic.Data t = house.turned(r, m);
            class_2338 c = class_3499.method_15168(new class_2338(house.sx - 1, 0, house.sz - 1), mirs[m], rots[r], class_2338.field_10980);
            int ox = Math.min(0, c.method_10263()), oz = Math.min(0, c.method_10260());
            for (int x = 0; x < house.sx; x++) for (int y = 0; y < house.sy; y++) for (int z = 0; z < house.sz; z++) {
                class_2338 q = class_3499.method_15168(new class_2338(x, y, z), mirs[m], rots[r], class_2338.field_10980);
                if (t.at(q.method_10263() - ox, y, q.method_10260() - oz) != house.at(x, y, z).method_26185(mirs[m]).method_26186(rots[r])) bad++;
            }
        }
        check("12 rotations and mirrors", bad == 0, "wrong=" + bad);
    }

    /** A file written by Litematica itself, with blocks that need every palette width case, must read back the same. */
    private static void litematica(class_310 mc) throws Exception {
        class_2338 a = new class_2338(X, Y, Z), b = a.method_10069(8, 6, 8);
        Object area = Class.forName("fi.dy.masa.litematica.selection.AreaSelection").getConstructor().newInstance();
        Class<?> boxC = Class.forName("fi.dy.masa.litematica.selection.Box");
        // corners the "wrong" way round: the region gets negative sizes
        area.getClass().getMethod("addSubRegionBox", boxC, boolean.class).invoke(area, boxC.getConstructor(class_2338.class, class_2338.class, String.class).newInstance(b, a, "main"), false);
        area.getClass().getMethod("setName", String.class).invoke(area, "hooktest");
        area.getClass().getMethod("setExplicitOrigin", class_2338.class).invoke(area, a);
        Class<?> info = Class.forName("fi.dy.masa.litematica.schematic.LitematicaSchematic$SchematicSaveInfo");
        Class<?> isc = Class.forName("fi.dy.masa.malilib.interfaces.IStringConsumer");
        Object sink = Proxy.newProxyInstance(isc.getClassLoader(), new Class<?>[]{isc}, (o, m, x) -> null);
        Class<?> ls = Class.forName("fi.dy.masa.litematica.schematic.LitematicaSchematic");
        Object sch = ls.getMethod("createFromWorld", class_1937.class, area.getClass(), info, String.class, isc).invoke(null, mc.field_1687, area, info.getConstructor(boolean.class, boolean.class).newInstance(false, false), "test", sink);
        Path f = SbSchematic.folder().resolve("hooktest").resolve("from_litematica.litematic");
        Files.deleteIfExists(f);
        ls.getMethod("writeToFile", Path.class, String.class, boolean.class).invoke(sch, f.getParent(), "from_litematica", true);
        SbSchematic s = SbSchematic.at(SbSchematic.parse(f), "x", X, Y, Z, 0, 0, 0);
        int[] c = compare(mc, s, true);
        check("file written by Litematica", c[0] == c[1] && c[1] > 60, c[0] + "/" + c[1] + " exact, palette " + s.data.palette.length);
    }

    private static void build(class_310 mc, String mode, boolean team) {
        sb().testMode(mode, team);
        if (!sb().isEnabled()) sb().toggle(true);
        start = at;
    }

    private static boolean finished() {
        SchematicBuilderModule.Progress p = SchematicBuilderModule.progress();
        if (p != null && (at - start) % 200 == 0) System.out.println("CARTTEST OWNSB   t=" + (at - start) / 20 + "s " + p.done() + "/" + p.total() + " [" + p.state() + "] " + sb().testStatus() + " fps=" + class_310.method_1551().method_47599());
        return p != null && p.state().startsWith("Finished");
    }

    private static final String BENCH = System.getProperty("hook.sb.bench");

    /** -Dhook.sb.bench=<file>: only builds that schematic as fast as it can. */
    private static boolean bench(class_310 mc, class_746 p) throws Exception {
        if (at == 1) {
            house = SbSchematic.parse(SbSchematic.folder().resolve("hooktest").resolve(BENCH));
            for (String c : new String[]{"gamemode survival", "time set noon", "weather clear", "difficulty peaceful", "effect give @s resistance infinite 4 true", "effect give @s saturation infinite 0 true", "tp @s " + (X - 3) + " -60 " + (Z - 3)}) CartTest.cmd(c);
        }
        if (at == 40) { clear(); materials(house); }
        if (at == 80) { SbSchematic.place(SbSchematic.at(house, "hooktest/" + BENCH, X + 1, Y, Z + 1, 1, 0, 0)); }
        if (at == 90) build(mc, "Full Auto", false);
        if (at > 120 && finished() || at > 8400) {
            int[] c = compare(mc, SbSchematic.current(), false);
            System.out.println("CARTTEST BENCH " + BENCH + " " + c[0] + "/" + c[1] + " in " + (at - 90) / 20 + "s" + sb().testTimes());
            System.out.println("CARTTEST DONE");
            sb().setEnabled(false);
            SbSchematic.remove();
            mc.method_1592();
            return true;
        }
        return false;
    }

    static boolean tick(class_310 mc, class_746 p, int clock) {
        if (clock < 100) return false;
        if (BENCH != null) {
            at++;
            try {
                return bench(mc, p);
            } catch (Exception e) {
                e.printStackTrace();
                return true;
            }
        }
        at++;
        try {
            return run(mc, p);
        } catch (Throwable t) {
            check("stage " + stage, false, String.valueOf(t));
            t.printStackTrace();
            next();
            return false;
        }
    }

    private static boolean run(class_310 mc, class_746 p) throws Exception {
        if (stage == 0 && at == 1 && sb().isEnabled()) sb().toggle(false);
        if (stage == 0 && at == 1 && System.getProperty("hook.sb.from") != null) { // only from that stage on
            for (String c : new String[]{"gamemode survival", "time set noon", "weather clear", "difficulty peaceful", "effect give @s resistance infinite 4 true", "effect give @s saturation infinite 0 true", "tp @s " + (X - 3) + " -60 " + (Z - 3)}) CartTest.cmd(c);
            house = SbSchematic.parse(SbSchematic.folder().resolve("hooktest").resolve("plains_small_house_1.nbt"));
            SbSchematic.place(SbSchematic.at(house, "hooktest/plains_small_house_1.nbt", X + 1, Y, Z + 1, 1, 0, 0));
            sb().setEnabled(false);
            stage = Integer.getInteger("hook.sb.from");
            at = -60;
        }
        switch (stage) {
            case 0 -> {
                if (at == 1) {
                    CartTest.cmd("gamemode creative");
                    CartTest.cmd("time set noon");
                    CartTest.cmd("weather clear");
                    CartTest.cmd("difficulty peaceful");
                    CartTest.cmd("effect give @s resistance infinite 4 true");
                    CartTest.cmd("effect give @s saturation infinite 0 true");
                    CartTest.cmd("tp @s " + (X - 6) + " -60 " + (Z - 6) + " -45 10");
                }
                if (at == 40) clear();
                if (at == 50) {
                    files();
                    String[] kinds = {"stone", "oak_stairs[facing=east,half=top]", "oak_log[axis=x]", "observer[facing=up]", "oak_fence[north=true]", "lantern[hanging=true]", "glass", "bricks", "gold_block", "iron_block",
                        "white_wool", "red_wool", "blue_wool", "lime_wool", "cyan_wool", "smooth_stone_slab[type=double]", "smooth_stone_slab[type=top]", "furnace[facing=west]", "barrel[facing=up]", "chest[facing=south]"};
                    for (int i = 0; i < 81; i++) CartTest.cmd("setblock " + (X + i % 9) + " " + (Y + i % 7) + " " + (Z + i / 9) + " " + kinds[i % kinds.length]);
                }
                if (at == 80) { litematica(mc); clear(); next(); }
            }
            case 1 -> { // the screen
                if (at == 20) {
                    mc.method_1507(screen = new SchematicScreen());
                    screen.testSelect("hooktest/plains_medium_house_1.nbt", false);
                }
                if (at == 80) { check("3D view drawn", screen.testReady(), ""); CartTest.shot(mc, "own_screen_3d"); }
                if (at == 84) screen.testSelect("hooktest/plains_small_house_1.nbt", false);
                if (at == 110) {
                    SbSchematic.place(SbSchematic.at(house, "hooktest/plains_small_house_1.nbt", X + 1, Y, Z + 1, 1, 0, 0));
                    screen.testSelect("hooktest/plains_small_house_1.nbt", true);
                }
                if (at == 150) CartTest.shot(mc, "own_screen_materials");
                if (at == 154) mc.method_1507(null);
                if (at == 200) {
                    int n = house.blocks;
                    check("hologram sees everything missing", SbGhost.missing() == n && SbGhost.wrong() == 0, "missing=" + SbGhost.missing() + " of " + n);
                    CartTest.shot(mc, "own_hologram");
                }
                if (at == 204) { CartTest.cmd("setblock " + (X + 3) + " " + Y + " " + (Z + 3) + " diamond_block"); CartTest.cmd("setblock " + (X + 1) + " " + Y + " " + (Z + 1) + " diamond_block"); }
                if (at == 260) { check("wrong blocks are found", SbGhost.wrong() >= 1, "wrong=" + SbGhost.wrong()); CartTest.shot(mc, "own_hologram_wrong"); SbSchematic.place(SbSchematic.current().withLayers(3)); }
                if (at == 300) { CartTest.shot(mc, "own_hologram_layers"); SbSchematic.place(SbSchematic.current().withLayers(0)); next(); }
            }
            case 2 -> { // paste
                if (at == 1) clear();
                if (at == 30) SbPaste.start();
                if (at == 70) {
                    int[] c = compare(mc, SbSchematic.current(), true);
                    check("paste", c[0] == c[1], c[0] + "/" + c[1]);
                    check("hologram empty when built", SbGhost.missing() == 0 && SbGhost.wrong() == 0, "missing=" + SbGhost.missing() + " wrong=" + SbGhost.wrong());
                    CartTest.cmd("gamemode survival");
                    materials(house);
                    next();
                }
            }
            case 3 -> { // take down
                if (at == 20) build(mc, "Take Down", false);
                if (at > 60 && finished() || at > 3600) {
                    int left = compare(mc, SbSchematic.current(), false)[0];
                    check("take down", finished(), "blocks left=" + left + " after " + (at - 20) / 20 + "s");
                    CartTest.shot(mc, "own_takedown");
                    sb().setEnabled(false);
                    next();
                }
            }
            case 4 -> { // build it, with a teammate standing on the far side
                if (at == 1) { clear(); materials(house); CartTest.cmd("tp @s " + (X - 3) + " -60 " + (Z - 3)); }
                if (at == 40) {
                    mate = new class_745(mc.field_1687, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "MateTest"));
                    mate.method_5808(X + 8.5, Y, Z + 8.5, 0, 0);
                    mc.field_1687.method_53875(mate);
                    sb().testMates("MateTest");
                    build(mc, "Full Auto", true);
                }
                if (at == 41) { mateSeen.clear(); mateNear = mateFar = 0; }
                if (at > 41 && at <= 240) {
                    int[] b = SbSchematic.current().box();
                    for (int x = b[0]; x <= b[3]; x++) for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) {
                        class_2338 q = new class_2338(x, y, z);
                        if (mc.field_1687.method_8320(q).method_26215() || !mateSeen.add(q.method_10063())) continue;
                        class_243 c = class_243.method_24953(q);
                        if (p.method_5707(c) <= mate.method_5707(c) + 1.5) mateNear++; else mateFar++;
                    }
                }
                if (at == 240) check("team: only blocks nearer to us than to the teammate", mateNear > 15 && mateFar <= 1, "ours=" + mateNear + " teammate's=" + mateFar);
                if (at > 100 && finished() || at > 4200) {
                    int[] c = compare(mc, SbSchematic.current(), false);
                    check("full auto build without Litematica", c[0] == c[1], c[0] + "/" + c[1] + " after " + (at - 40) / 20 + "s");
                    CartTest.shot(mc, "own_built");
                    sb().setEnabled(false);
                    mate.method_31745(net.minecraft.class_1297.class_5529.field_26999);
                    next();
                }
            }
            case 5 -> { // assist: we "walk" (teleport), it places
                if (at == 1) { clear(); materials(house); CartTest.cmd("tp @s " + (X + 3) + " -60 " + (Z - 1)); }
                if (at == 40) { mc.field_1690.field_1913.method_23481(true); build(mc, "Assist", false); }
                if (at == 42) { check("assist leaves your keys alone", mc.field_1690.field_1913.method_1434(), ""); mc.field_1690.field_1913.method_23481(false); }
                // once around the house, like you would walk
                if (at == 120) CartTest.cmd("tp @s " + (X + 9) + " -60 " + (Z + 3));
                if (at == 200) CartTest.cmd("tp @s " + (X + 9) + " -60 " + (Z + 7));
                if (at == 280) CartTest.cmd("tp @s " + (X + 4) + " -60 " + (Z + 9));
                if (at == 350) CartTest.cmd("tp @s " + (X - 1) + " -60 " + (Z + 4));
                if (at > 45 && at < 420) walked = Math.max(walked, (float) new class_243(p.method_23317(), p.method_23318(), p.method_23321()).method_1022(new class_243(p.field_6014, p.field_6036, p.field_5969)));
                if (at == 420) {
                    int[] c = compare(mc, SbSchematic.current(), false);
                    check("assist places what is in reach", c[0] >= 12 && walked < 0.3f, c[0] + " blocks placed, moved " + walked);
                    CartTest.shot(mc, "own_assist");
                    sb().testMode("Pick Block", false);
                }
                if (at == 425) { // look at a missing block: it has to come into the hand
                    int[] b = SbSchematic.current().box();
                    CartTest.cmd("tp @s " + (b[3] + 2.5) + " -60 " + (b[5] - 0.5) + " 90 45");
                }
                if (at == 480) {
                    class_1799 held = p.method_6047();
                    check("pick block", house.materials().containsKey(held.method_7909()), "held=" + held + " state=" + SchematicBuilderModule.progress().state());
                    sb().setEnabled(false);
                    next();
                }
            }
            case 6 -> { // the position comes back after a restart
                if (at == 1) { SbSchematic.worldTick("somewhere else"); check("other world has none", SbSchematic.current() == null, ""); }
                if (at == 40) {
                    SbSchematic s = SbSchematic.current();
                    check("placement comes back", s != null && s.x == X + 1 && s.rot == 1, s == null ? "none" : s.signature());
                    SbSchematic.remove();
                    next();
                }
            }
            case 7 -> { // Stun Slam: axe, then the mace after the set time
                MaceSwapModule mm = (MaceSwapModule) hook.Hook.INSTANCE.getModuleManager().getModuleByClass(MaceSwapModule.class);
                if (at == 1) {
                    CartTest.cmd("clear @s");
                    CartTest.cmd("item replace entity @s hotbar.0 with diamond_sword");
                    CartTest.cmd("item replace entity @s hotbar.1 with diamond_axe");
                    CartTest.cmd("item replace entity @s hotbar.2 with mace");
                    if (!mm.isEnabled()) mm.setEnabled(true);
                }
                if (at >= 30 && at <= 130 && at % 20 == 10) {
                    class_745 t = new class_745(mc.field_1687, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "SlamTest"));
                    t.method_5808(p.method_23317() + 1, p.method_23318(), p.method_23321(), 0, 0);
                    t.method_5673(class_1304.field_6173, new class_1799(class_1802.field_8255));
                    t.method_6019(class_1268.field_5808);
                    var flags = net.minecraft.class_1309.class.getDeclaredField("field_6257");
                    flags.setAccessible(true);
                    @SuppressWarnings("unchecked") var key = (net.minecraft.class_2940<Byte>) flags.get(null);
                    t.method_5841().method_12778(key, (byte) 1);
                    mc.field_1687.method_53875(t);
                    p.field_6017 = 8.0;
                    p.method_24830(false);
                    mc.field_1692 = t;
                    System.out.println("CARTTEST STUNSLAM shielding=" + ShieldBreakerModule.isShielding(t) + " smash=" + net.minecraft.class_9362.method_58659(p));
                    mm.onAttack(new hook.event.events.AttackEvent());
                    System.out.println("CARTTEST STUNSLAM slot after axe " + p.method_31548().method_67532());
                    mate = t;
                }
                if (at > 40 && at % 20 == 4 && mate != null) mate.method_31745(net.minecraft.class_1297.class_5529.field_26999);
                if (at == 140) {
                    mm.setEnabled(false);
                    clear();
                }
                if (at == 170) {
                    System.out.println("CARTTEST DONE ok=" + ok + "/" + all);
                    mc.method_1592();
                    return true;
                }
            }
            default -> {
            }
        }
        return false;
    }
}
