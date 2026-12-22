package hook.feature;

import hook.utils.InventoryUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_1297;
import net.minecraft.class_1268;
import net.minecraft.class_1657;
import net.minecraft.class_1701;
import net.minecraft.class_243;
import net.minecraft.class_310;

/**
 * Developer self-test (only with -Dhook.carttest): runs Xbow Cart and Bow Cart in a singleplayer world from many
 * distances / directions and reads the integrated server to see whether the TNT minecart really blew up instantly.
 */
public final class CartTest {
    static final boolean ENABLED = System.getProperty("hook.carttest") != null;

    private static final String ONLY = System.getProperty("hook.carttest.only");
    private record Trial(String kind, int dist, float yaw, int height) {}

    private static final List<Trial> TRIALS = new ArrayList<>();
    static {
        float[] yaws = {0, 45, 90, 180, -30, -135};
        for (String k : new String[]{"xbow", "bowflame", "bowquick", "bownorm", "bowup", "xbowmob", "bowmob"})
            for (int d : new int[]{2, 3, 4})
                for (float y : yaws)
                    for (int h : k.equals("bowflame") ? new int[]{0, 1, 3} : k.equals("xbow") ? new int[]{0, 1} : new int[]{0})
                        if ((k.equals("xbow") || k.equals("bowflame") || k.equals("bowquick") || k.endsWith("mob") || d == 3) && (!k.endsWith("mob") || h == 0) && (!k.equals("bowup") || y == 0) && (ONLY == null || java.util.Arrays.asList(ONLY.split(",")).contains(k))) TRIALS.add(new Trial(k, d, y, h));
    }

    private static int lastAge = -1, clock, trial = -1, phase;
    private static int ok, total;
    static volatile String lastFail;
    static volatile int explosions;

    // server observation
    private static volatile int cartSeenAt = -1, cartGoneAt = -1;
    private static volatile boolean cartNow;
    static volatile String planInfo, fireResult, stepLog;
    static volatile net.minecraft.class_2338 planFire;
    static volatile net.minecraft.class_2338 planRail;
    private static volatile boolean railGone, railWas, railNow;
    private static volatile boolean arrowSeen, arrowBurning, fireSeen, railSeen;

    static void tick() {
        class_310 mc = class_310.method_1551();
        var p = mc.field_1724;
        if (p == null || mc.method_1576() == null) return;
        if (p.field_6012 == lastAge || phase == 99) return;
        lastAge = p.field_6012;
        clock++;
        if ("slime".equals(ONLY)) { slime(mc, p); return; }
        if ("creative".equals(ONLY)) { creative(mc, p); return; }
        if ("basefinder".equals(ONLY)) { basefinder(mc, p); return; }
        if ("basehunt".equals(ONLY)) { basehunt(mc, p); return; }
        if ("fog".equals(ONLY)) { fog(mc, p); return; }
        if ("hud".equals(ONLY)) { hud(mc, p); return; }
        if ("armor".equals(ONLY)) { armor(mc, p); return; }
        if ("matte".equals(ONLY)) { matte(mc, p); return; }
        if ("extras".equals(ONLY)) { extras(mc, p); return; }
        if ("character".equals(ONLY)) { character(mc, p); return; }
        if ("autominer".equals(ONLY)) { autominer(mc, p); return; }
        if ("esp".equals(ONLY)) { esp(mc, p); return; }
        if (AntiScreenshareLeakTest.ON) { AntiScreenshareLeakTest.tick(mc, p); return; }
        if ("killfx".equals(ONLY)) { hook.killfx.KillFxTest.tick(mc, p); return; }
        if ("visuals".equals(ONLY)) { hook.killfx.VisualsTest.tick(mc, p); return; }
        if ("totem".equals(ONLY)) { TotemTest.tick(mc, p); return; }
        if ("tripletap".equals(ONLY)) { TripleTapTest.tick(mc, p); return; }
        if ("fly".equals(ONLY)) { FlyTest.tick(mc, p); return; }
        if ("bots".equals(ONLY)) { BotTest.tick(mc, p); return; }
        if ("aura".equals(ONLY)) { AuraTest.tick(mc, p); return; }
        if ("pvp".equals(ONLY)) { PvpTest.tick(mc, p); return; }
        if ("stunslam".equals(ONLY)) { StunSlamTest.tick(mc, p); return; }
        if ("hitbox".equals(ONLY)) { HitboxTest.tick(mc, p); return; }
        if ("esplook".equals(ONLY)) { espLook(mc, p); return; }
        if ("xbowhl".equals(ONLY)) { xbowHighlight(mc, p); return; }
        if ("blockesp".equals(ONLY)) { blockEsp(mc, p); return; }
        if ("lightesp".equals(ONLY)) { lightEsp(mc, p); return; }
        if ("lightspot".equals(ONLY)) { lightSpot(mc, p); return; }
        if ("phone".equals(ONLY)) { hook.manager.HookUsers.start(); phone(mc, p); return; }
        if ("guiscroll".equals(ONLY)) { guiScroll(mc, p); return; }
        if ("aim".equals(ONLY)) { aim(mc, p); return; }
        if ("badge".equals(ONLY)) { badge(mc, p); return; }
        if ("nametags".equals(ONLY)) { nametags(mc, p); return; }
        if ("picker".equals(ONLY)) { picker(mc, p); return; }
        if ("themes".equals(ONLY)) { themes(mc, p); return; }
        if ("lobby".equals(ONLY)) { lobby(mc); return; }
        if ("friends".equals(ONLY)) { friends(mc, p); return; }
        if ("settingsdump".equals(ONLY)) { settingsDump(mc); return; }
        if ("sky".equals(ONLY)) { sky(mc, p); return; }
        if ("newchunks".equals(ONLY)) { newChunks(mc, p); return; }
        if ("builder".equals(ONLY)) { builder(mc, p); return; }
        if ("ownsb".equals(ONLY)) { if (SbOwnTest.tick(mc, p, clock)) phase = 99; return; }
        if ("seedcracker".equals(ONLY)) { seedcracker(mc, p); return; }
        if (clock == 100) {
            cmd("gamemode creative");
            cmd("effect give @s resistance infinite 255 true");
            cmd("time set day");
            cmd("gamerule doFireTick false");
            cmd("gamerule tnt_explodes " + !Boolean.getBoolean("hook.carttest.notnt")); // the world remembers it
            phase = 0;
            return;
        }
        if (clock < 140) return;
        if (phase == 0) {
            trial++;
            if (trial >= TRIALS.size()) {
                System.out.println("CARTTEST DONE ok=" + ok + "/" + total);
                mc.method_1592();
                phase = 99;
                return;
            }
            Trial t = TRIALS.get(trial);
            cmd("kill @e[type=!player]");
            cmd("fill -10 151 -10 10 158 10 air");
            cmd("fill -10 150 -10 10 150 10 obsidian");
            cmd("item replace entity @s hotbar.0 with crossbow[charged_projectiles=[{id:\"minecraft:arrow\",count:1}]]");
            cmd("item replace entity @s hotbar.1 with rail 64");
            cmd("item replace entity @s hotbar.2 with tnt_minecart 1");
            cmd(t.kind.equals("bow") ? "item replace entity @s hotbar.3 with flint_and_steel" : t.kind.startsWith("xbow") ? "item replace entity @s hotbar.3 with flint_and_steel" : "item replace entity @s hotbar.3 with air");
            cmd(t.kind.equals("bownorm") ? "item replace entity @s hotbar.4 with bow" : "item replace entity @s hotbar.4 with bow[enchantments={flame:1}]");
            cmd("item replace entity @s inventory.0 with arrow 64");
            cmd("item replace entity @s hotbar.5 with cobblestone 64");
            double r = Math.toRadians(t.yaw);
            int tx = (int) Math.floor(0.5 - Math.sin(r) * t.dist), tz = (int) Math.floor(0.5 + Math.cos(r) * t.dist);
            if (t.height >= 1) cmd("setblock " + tx + " 151 " + tz + " obsidian");
            // an enemy standing right on the spot (rails and carts can go under / next to players in vanilla)
            if (t.kind.endsWith("mob")) cmd("summon zombie " + (tx + 0.5) + " 151 " + (tz + 0.5) + " {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
            cmd("tp @s 0.5 151 0.5 " + t.yaw + " 0");
            phase = 1;
            clock = 140;
            return;
        }
        Trial t = TRIALS.get(trial);
        if (phase == 1 && clock >= 140 + 25) {
            double r = Math.toRadians(t.yaw);
            int tx = (int) Math.floor(0.5 - Math.sin(r) * t.dist), tz = (int) Math.floor(0.5 + Math.cos(r) * t.dist);
            // bow at a raised spot: aim where the cart will stand (that's where you'd aim to hit it)
            // h=3: raised block too, but aimed exactly at its top centre
            double up = t.kind.startsWith("bow") && t.height == 1 ? 0.45 : 0.0;
            class_243 target = new class_243(tx + 0.5, 151 + Math.min(t.height, 1) + up, tz + 0.5);
            float[] a = CartPlanner.aimAt(p.method_33571(), target);
            p.method_36456(a[0]);
            p.method_36457(t.kind.equals("bowup") ? -60.0f : a[1]);
            lastFail = null;
            planInfo = null;
            stepLog = null;
            planRail = null;
            explosions = 0;
            planFire = null;
            fireResult = null;
            mc.method_1576().execute(CartTest::resetObserve);
            if (t.kind.startsWith("xbow")) {
                InventoryUtil.swap(0);
                phase = 2; // let the crosshair update for a tick
            } else {
                InventoryUtil.swap(4);
                mc.field_1690.field_1904.method_23481(true);
                mc.field_1761.method_2919((class_1657) p, class_1268.field_5808);
                phase = 3;
            }
            clock = 200;
            return;
        }
        if (phase == 2 || phase == 3) mc.method_1576().execute(CartTest::observe);
        if (phase == 2 && clock >= 202) {
            XbowCartModule m = XbowCartModule.instance;
            boolean handled = m != null && m.tryStart();
            if (!handled) lastFail = "not handled (crosshair " + mc.field_1765 + ")";
            phase = 4;
            clock = 300;
            return;
        }
        if (phase == 3) {
            // keep aiming while drawing; release after 22 ticks (full power) - quick shots right at the vanilla minimum
            if (clock >= 200 + (t.kind.equals("bowquick") ? 3 : 22)) {
                mc.field_1690.field_1904.method_23481(false); // vanilla releases the bow next input pass
                phase = 4;
                clock = 300;
            }
            return;
        }
        if (phase == 4) {
            mc.method_1576().execute(CartTest::observe);
            if (clock >= 300 + (t.kind.startsWith("xbow") ? 90 : 30)) {
                String res;
                if (explosions > 0 && (cartSeenAt < 0 || cartGoneAt >= 0 && cartGoneAt - cartSeenAt <= 6)) res = "BOOM";
                else if (shotAt >= 0 && cartGoneAt >= 0 && cartGoneAt - shotAt <= 6) res = "BOOM(shot+" + (cartGoneAt - shotAt) + "t, seq " + (shotAt - startAt) + "t)";
                else if (cartSeenAt < 0) res = "NOCART";
                else if (cartGoneAt >= 0 && cartGoneAt - cartSeenAt <= 6) res = "BOOM(" + (cartGoneAt - cartSeenAt) + "t)";
                else if (cartGoneAt >= 0) res = "LATE(" + (cartGoneAt - cartSeenAt) + "t)";
                else res = "MISS";
                total++;
                boolean expectNothing = t.kind.equals("bownorm") || t.kind.equals("bowup");
                if (expectNothing) res = (cartSeenAt < 0 && explosions == 0 && planInfo == null ? "NOTHING(ok)" : "PLACED(bad) " + res);
                if (res.startsWith("BOOM") || res.startsWith("NOTHING")) ok++;
                System.out.println("CARTTEST " + t.kind + " d=" + t.dist + " yaw=" + t.yaw + " h=" + t.height + " -> " + res + " steps[" + stepLog + "]" + (lastFail != null ? " fail=" + lastFail : "") + " arrow=" + arrowSeen + " burning=" + arrowBurning + " fire=" + fireSeen + " plan=" + planInfo + " fireUse=" + fireResult + " railGone=" + railGone);
                phase = 0;
                clock = 140;
            }
        }
    }

    private static volatile int shotAt = -1, startAt = -1;

    /** Xbow Cart fired the crossbow (humanized sequence): explosion is measured from here. */
    static void shot() {
        var server = class_310.method_1551().method_1576();
        if (server != null) server.execute(() -> shotAt = server.method_3780());
    }

    private static void resetObserve() {
        shotAt = -1;
        startAt = class_310.method_1551().method_1576().method_3780();
        cartSeenAt = -1;
        cartGoneAt = -1;
        cartNow = false;
        arrowSeen = arrowBurning = fireSeen = railSeen = false;
        railGone = railWas = false;
    }

    private static void observe() {
        var server = class_310.method_1551().method_1576();
        if (server == null) return;
        boolean any = false;
        var lvl = server.method_30002();
        for (class_1297 e : lvl.method_27909()) {
            if (e instanceof class_1701) any = true;
            if (e instanceof net.minecraft.class_1665) { arrowSeen = true; if (e.method_5809()) arrowBurning = true; }
        }
        var pr = planRail;
        if (pr != null) {
            boolean isRail = lvl.method_8320(pr).method_26204() instanceof net.minecraft.class_2241;
            railNow = isRail;
            if (isRail) railWas = true;
            else if (railWas) railGone = true;
        }
        var pf = planFire;
        if (pf != null && lvl.method_8320(pf).method_26204() instanceof net.minecraft.class_4770) fireSeen = true;
        int now = server.method_3780();
        if (any && cartSeenAt < 0) cartSeenAt = now;
        if (!any && cartSeenAt >= 0 && cartGoneAt < 0) cartGoneAt = now;
        cartNow = any;
    }

    /** -Dhook.carttest.only=slime: Slime Chunks module from above, plus a check of the formula against the seed. */
    private static void slime(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 100) {
            cmd("gamemode spectator");
            cmd("time set day");
            cmd("tp @s 8 152 40 0 35");
            hook.module.Module m = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(SlimeChunkModule.class);
            if (m != null && !m.isEnabled()) m.setEnabled(true);
        }
        if (clock == 140) {
            long seed = mc.method_1576().method_30002().method_8412();
            StringBuilder sb = new StringBuilder();
            int n = 0;
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) if (SlimeChunkModule.isSlimeChunk(seed, x, z)) { n++; if (sb.length() < 300) sb.append(x).append(',').append(z).append(' '); }
            System.out.println("CARTTEST SLIME seed=" + seed + " count=" + n + "/169 chunks: " + sb);
            System.out.println("CARTTEST SLIME ref seed0 (0,0)=" + SlimeChunkModule.isSlimeChunk(0L, 0, 0) + " seed12345 list=" + refList(12345L));
        }
        if (clock == 170) net.minecraft.class_318.method_22690(mc.field_1697, "slime_top.png", mc.method_1522(), 1, msg -> {});
        if (clock == 190) { System.out.println("CARTTEST DONE ok=1/1"); mc.method_1592(); phase = 99; }
    }

    /** -Dhook.carttest.only=creative: fly in creative straight into an obsidian wall with Fly Through on. */
    private static void creative(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 100) {
            cmd("gamemode creative");
            cmd("time set day");
            cmd("fill -3 150 3 3 156 9 obsidian");
            cmd("tp @s 0.5 152 0.5 0 0");
            hook.module.Module m = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(CreativeModule.class);
            if (m != null && !m.isEnabled()) m.setEnabled(true);
        }
        if (clock == 120) { p.method_31549().field_7479 = true; p.method_7355(); }
        if (clock >= 125 && clock < 175) {
            p.method_31549().field_7479 = true;
            p.method_18800(0.0, 0.0, 0.25); // fly south into the wall (z 3..9)
        }
        if (clock == 150) net.minecraft.class_318.method_22690(mc.field_1697, "creative_inside.png", mc.method_1522(), 1, msg -> {});
        if (clock == 150 || clock == 180 || clock == 200) {
            var sp = mc.method_1576().method_3760().method_14602(p.method_5667());
            System.out.println("CARTTEST CREATIVE t=" + clock + " client z=" + String.format("%.2f", p.method_23321()) + " server z=" + (sp == null ? "?" : String.format("%.2f", sp.method_23321())) + " noPhysics=" + p.field_5960 + " flySpeed=" + p.method_31549().method_7252());
        }
        if (clock == 210) { System.out.println("CARTTEST DONE ok=1/1"); mc.method_1592(); phase = 99; }
    }

    /**
     * -Dhook.carttest.only=basefinder: a fake base, real vanilla structures (village, trial chambers, igloo, temples,
     * swamp hut, outpost, shipwreck, ruined portal, mineshaft), grown kelp and a grown geode; then what got flagged.
     */
    private static final String[][] STRUCTS = {{"village_plains", "-110", "20"}, {"trial_chambers", "20", "-120"}, {"igloo", "130", "20"},
        {"desert_pyramid", "130", "130"}, {"swamp_hut", "-110", "130"}, {"pillager_outpost", "20", "150"}, {"jungle_pyramid", "-110", "-110"},
        {"shipwreck", "130", "-110"}, {"ruined_portal", "150", "-20"}, {"mineshaft", "-150", "-20"}, {"village_desert", "-20", "-170"}};

    private static void basefinder(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 100) {
            cmd("gamemode creative");
            cmd("time set day");
            cmd("kill @e[type=!player]");
            for (String[] st : STRUCTS) cmd("place structure minecraft:" + st[0] + " " + st[1] + " 70 " + st[2]);
            // kelp: 6 grown (age 25) in one chunk, 6 fresh (age 21) in another
            cmd("fill -40 40 -40 -1 61 -25 stone");
            cmd("fill -39 41 -39 -2 61 -26 water");
            for (int i = 0; i < 6; i++) {
                cmd("fill " + (-38 + i) + " 41 -30 " + (-38 + i) + " 54 -30 kelp_plant");
                cmd("setblock " + (-38 + i) + " 55 -30 kelp[age=25]");
                cmd("fill " + (-14 + i) + " 41 -30 " + (-14 + i) + " 54 -30 kelp_plant");
                cmd("setblock " + (-14 + i) + " 55 -30 kelp[age=21]");
            }
            // amethyst: grown geode (8 clusters, 1 bud) and a fresh one (2 clusters, 6 buds)
            cmd("fill 58 28 -42 100 28 -38 amethyst_block");
            for (int i = 0; i < 8; i++) cmd("setblock " + (58 + i) + " 29 -40 amethyst_cluster[facing=up]");
            cmd("setblock 66 29 -40 small_amethyst_bud[facing=up]");
            for (int i = 0; i < 8; i++) cmd("setblock " + (90 + i) + " 29 -40 " + (i < 2 ? "amethyst_cluster" : "medium_amethyst_bud") + "[facing=up]");
            cmd("fill 30 0 30 45 40 45 stone");
            cmd("fill 31 20 38 44 21 38 air"); // straight 1x2 tunnel, 14 long
            cmd("fill 34 25 34 38 27 36 air");
            cmd("setblock 36 25 35 torch");
            cmd("setblock 35 25 35 torch");
            cmd("setblock 37 25 35 torch");
            cmd("fill 40 151 40 46 151 46 oak_planks");
            cmd("setblock 40 152 40 crafting_table");
            cmd("setblock 41 152 40 furnace");
            cmd("setblock 42 152 40 red_bed[part=foot,facing=north]");
            cmd("setblock 42 152 39 red_bed[part=head,facing=north]");
            cmd("setblock 43 152 40 anvil");
            cmd("setblock 44 152 40 enchanting_table");
            for (int i = 0; i < 6; i++) cmd("setblock " + (40 + i) + " 152 42 chest");
            cmd("setblock 40 152 44 shulker_box");
            cmd("setblock 41 152 44 barrel");
            cmd("setblock 45 152 45 oak_sign{front_text:{messages:['\"Base of\"','\"Tester\"','\"\"','\"\"']}}");
            cmd("fill 50 152 40 50 156 43 obsidian");
            cmd("fill 50 153 41 50 155 42 nether_portal[axis=z]");
            for (int i = 0; i < 12; i++) cmd("summon cow " + (60 + (i % 4)) + " 152 " + (40 + i / 4));
            cmd("summon item_frame 45 153 46 {Facing:2}");
            cmd("summon wolf 44 152 44 {Owner:[I;0,0,0,1]}");
            cmd("tp @s 20 160 20 -45 30");
            for (Class<?> c : new Class<?>[]{BaseHuntModules.SusChunks.class, BaseHuntModules.BlockEntityEsp.class, BaseFinderModules.NewChunks.class,
                    BaseFinderModules.KelpEsp.class, BaseFinderModules.AmethystEsp.class, BaseFinderModules.Growth.class, BaseFinderModules.Light.class, BaseFinderModules.Portals.class, 
                    BaseFinderModules.EntityClues.class, BaseHuntModules.TunnelBases.class, NoFogModule.class}) {
                @SuppressWarnings("unchecked") hook.module.Module m = hook.Hook.INSTANCE.getModuleManager().getModuleByClass((Class) c);
                if (m != null && !m.isEnabled()) m.setEnabled(true);
            }
        }
        if (clock == 460) {
            hook.module.ModuleManager mm = hook.Hook.INSTANCE.getModuleManager();
            BaseFinderModules.KelpEsp kelp = (BaseFinderModules.KelpEsp) mm.getModuleByClass(BaseFinderModules.KelpEsp.class);
            BaseFinderModules.AmethystEsp ame = (BaseFinderModules.AmethystEsp) mm.getModuleByClass(BaseFinderModules.AmethystEsp.class);
            int chunks = 0, settled = 0;
            StringBuilder bases = new StringBuilder(), kelps = new StringBuilder(), ames = new StringBuilder(), tunnels = new StringBuilder(), stor = new StringBuilder(), lights = new StringBuilder(), signs = new StringBuilder();
            for (BaseFinder.ChunkData cd : BaseFinder.all()) {
                chunks++;
                if (BaseFinder.settled(cd)) settled++;
                if (BaseFinder.settled(cd) && BaseFinder.baseScore(cd) >= 10) {
                    java.util.TreeMap<String, Integer> types = new java.util.TreeMap<>();
                    for (int k : new int[]{BaseFinder.BASE, BaseFinder.STORAGE, BaseFinder.LIGHT})
                        for (net.minecraft.class_2338 q : cd.hits[k]) types.merge(BaseFinder.id(mc.field_1687.method_8320(q).method_26204()), 1, Integer::sum);
                    bases.append(cd.cx).append(',').append(cd.cz).append("(score ").append(cd.score).append(' ').append(types).append(" zone=").append(BaseFinder.naturalZone(cd.cx, cd.cz)).append(") ");
                }
                if (kelp.grown(cd)) kelps.append(cd.cx).append(',').append(cd.cz).append(' ');
                if (ame.grown(cd)) ames.append(cd.cx).append(',').append(cd.cz).append(' ');
                if (cd.count(BaseFinder.TUNNEL) >= 4 && BaseFinder.settled(cd) && !BaseFinder.natural(cd)) tunnels.append(cd.cx).append(',').append(cd.cz).append(' ');
                int sc = BaseFinder.finds(cd, BaseFinder.STORAGE, BaseFinder.STORAGE_W).size();
                if (sc > 0) stor.append(cd.cx).append(',').append(cd.cz).append('=').append(sc).append(' ');
                int lc = BaseFinder.finds(cd, BaseFinder.LIGHT, BaseFinder.LIGHT_W).size();
                if (lc > 0) lights.append(cd.cx).append(',').append(cd.cz).append('=').append(lc).append(' ');
                if (cd.count(BaseFinder.SIGN) > 0 && BaseFinder.settled(cd) && !BaseFinder.natural(cd)) signs.append(cd.cx).append(',').append(cd.cz).append(' ');
            }
            System.out.println("CARTTEST BASEFINDER chunks=" + chunks + " settled=" + settled);
            System.out.println("CARTTEST BASEFINDER bases: " + bases + " (expect 2,2)");
            System.out.println("CARTTEST BASEFINDER storage: " + stor);
            System.out.println("CARTTEST BASEFINDER light: " + lights);
            System.out.println("CARTTEST BASEFINDER signs: " + signs);
            System.out.println("CARTTEST BASEFINDER kelp: " + kelps + " (expect -3,-2)");
            System.out.println("CARTTEST BASEFINDER amethyst: " + ames + " (expect 3,-3)");
            System.out.println("CARTTEST BASEFINDER tunnels: " + tunnels + " (expect 2,2)");
            for (String[] st : STRUCTS) {
                int cx = Integer.parseInt(st[1]) >> 4, cz = Integer.parseInt(st[2]) >> 4;
                int raw = 0;
                for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                    BaseFinder.ChunkData n = BaseFinder.get(cx + dx, cz + dz);
                    if (n != null) raw += n.count(BaseFinder.BASE_W) + n.count(BaseFinder.STORAGE_W) + n.count(BaseFinder.LIGHT_W) + n.count(BaseFinder.BASE) + n.count(BaseFinder.STORAGE);
                }
                System.out.println("CARTTEST BASEFINDER struct " + st[0] + " zone=" + BaseFinder.naturalZone(cx, cz) + " scanned=" + (BaseFinder.get(cx, cz) != null) + " playerLookingBlocksAround=" + raw);
            }
        }
        if (clock == 465) net.minecraft.class_318.method_22690(mc.field_1697, "basefinder.png", mc.method_1522(), 1, msg -> {});
        if (clock == 480) { System.out.println("CARTTEST DONE ok=1/1"); mc.method_1592(); phase = 99; }
    }

    private static int huntFrames;
    private static long huntSince;

    /** -Dhook.carttest.only=basehunt: the area finders against a hidden base, a furnished room, dug shafts and real structures. */
    private static void basehunt(class_310 mc, net.minecraft.class_746 p) {
        hook.module.ModuleManager mm = hook.Hook.INSTANCE.getModuleManager();
        Class<?>[] all = {BaseHuntModules.SusChunks.class, BaseHuntModules.CaveAnalyzer.class, BaseHuntModules.BlockEntityEsp.class, BaseHuntModules.ClusterEsp.class, BaseHuntModules.TunnelBases.class,
            BaseHuntModules.MediaBases.class, BaseHuntModules.HoleEsp.class, BaseHuntModules.SpawnerBeam.class, BaseHuntModules.Radar.class};
        if (clock == 100) {
            cmd("gamemode creative");
            cmd("time set day");
            cmd("kill @e[type=!player]");
            for (String[] st : STRUCTS) cmd("place structure minecraft:" + st[0] + " " + st[1] + " 70 " + st[2]);
            // underground: a 24 long tunnel into a room with a hidden base
            for (int y = 0; y < 46; y += 12) cmd("fill 24 " + y + " 24 79 " + Math.min(45, y + 11) + " 47 stone");
            cmd("fill 26 20 30 50 21 30 air");
            cmd("fill 51 20 27 58 23 34 air");
            for (int i = 0; i < 5; i++) cmd("setblock " + (52 + i) + " 20 27 chest");
            cmd("setblock 52 20 34 furnace");
            cmd("setblock 53 20 34 enchanting_table");
            cmd("setblock 54 20 34 anvil");
            cmd("setblock 57 20 34 torch");
            cmd("setblock 57 20 28 torch");
            // a 1x1 shaft, 15 deep, and a staircase with 10 steps
            cmd("fill 70 31 40 70 45 40 air");
            for (int i = 0; i < 10; i++) cmd("fill " + (62 + i) + " " + (40 - i) + " 26 " + (62 + i) + " " + (42 - i) + " 26 air");
            // a furnished room up high
            cmd("fill 84 150 50 94 150 56 oak_planks");
            cmd("setblock 86 151 51 jukebox");
            cmd("setblock 87 151 51 note_block");
            cmd("setblock 88 151 51 bookshelf");
            cmd("setblock 89 151 51 lectern");
            cmd("setblock 90 151 51 flower_pot");
            cmd("setblock 86 151 54 white_banner");
            for (int i = 0; i < 3; i++) cmd("setblock " + (-60 + i) + " 151 60 spawner{SpawnData:{entity:{id:\"minecraft:skeleton\"}}}");
            cmd("tp @s 10 165 10 -60 35");
            cmd("effect give @s night_vision infinite 0 true");
            for (Class<?> c : new Class<?>[]{BaseFinderModules.NewChunks.class, BaseFinderModules.KelpEsp.class, BaseFinderModules.AmethystEsp.class,
                    BaseFinderModules.Growth.class, BaseFinderModules.Light.class, BaseFinderModules.Portals.class, BaseFinderModules.EntityClues.class}) {
                @SuppressWarnings("unchecked") hook.module.Module m = mm.getModuleByClass((Class) c);
                if (m != null && m.isEnabled()) m.setEnabled(false);
            }
        }
        if (clock == 300 || clock == 500 || clock == 700) huntSince = System.nanoTime();
        if (clock == 400) System.out.println("CARTTEST HUNT fps without=" + mc.method_47599());
        if (clock == 401) for (Class<?> c : all) {
            @SuppressWarnings("unchecked") hook.module.Module m = mm.getModuleByClass((Class) c);
            if (m == null) System.out.println("CARTTEST HUNT MISSING " + c);
            else if (!m.isEnabled()) m.setEnabled(true);
        }
        if (clock == 900) {
            BaseHuntModules.SusChunks sus = (BaseHuntModules.SusChunks) mm.getModuleByClass(BaseHuntModules.SusChunks.class);
            BaseHuntModules.CaveAnalyzer cave = (BaseHuntModules.CaveAnalyzer) mm.getModuleByClass(BaseHuntModules.CaveAnalyzer.class);
            BaseHuntModules.ClusterEsp clu = (BaseHuntModules.ClusterEsp) mm.getModuleByClass(BaseHuntModules.ClusterEsp.class);
            StringBuilder a = new StringBuilder(), b = new StringBuilder(), c = new StringBuilder();
            for (java.util.Map.Entry<Long, Integer> e : sus.testFound().entrySet()) {
                int cx = net.minecraft.class_1923.method_8325(e.getKey()), cz = net.minecraft.class_1923.method_8332(e.getKey());
                a.append(cx).append(',').append(cz).append('=').append(e.getValue()).append(" (").append(BaseHuntModules.chunkRating(cx, cz).why()).append(") ");
            }
            for (BaseFinder.ChunkData cd : BaseFinder.all()) if (cave.shown(cd)) b.append(cd.cx).append(',').append(cd.cz).append(cave.base(cd) ? " BASE " : " visited ").append(BaseHuntModules.caveRating(cd.cx, cd.cz)).append("; ");
            for (double[] d : clu.testFound()) c.append((int) d[6]).append(" at ").append((int) d[0]).append(',').append((int) d[1]).append(',').append((int) d[2]).append("; ");
            System.out.println("CARTTEST HUNT fps with all=" + mc.method_47599());
            System.out.println("CARTTEST HUNT sus: " + a);
            System.out.println("CARTTEST HUNT cave: " + b + " (expect 3,1)");
            System.out.println("CARTTEST HUNT clusters: " + c);
            System.out.println("CARTTEST HUNT entities: " + ((BaseHuntModules.BlockEntityEsp) mm.getModuleByClass(BaseHuntModules.BlockEntityEsp.class)).count());
            System.out.println("CARTTEST HUNT tunnel bases: " + ((BaseHuntModules.TunnelBases) mm.getModuleByClass(BaseHuntModules.TunnelBases.class)).testFound() + " (expect around 52,20,27)");
            System.out.println("CARTTEST HUNT media: " + ((BaseHuntModules.MediaBases) mm.getModuleByClass(BaseHuntModules.MediaBases.class)).testFound() + " (expect around 86,151,51)");
            System.out.println("CARTTEST HUNT holes: " + ((BaseHuntModules.HoleEsp) mm.getModuleByClass(BaseHuntModules.HoleEsp.class)).testFound() + " (expect shaft 70,31,40 x15 and stairs 62,40,26 x10)");
            System.out.println("CARTTEST HUNT spawners: " + ((BaseHuntModules.SpawnerBeam) mm.getModuleByClass(BaseHuntModules.SpawnerBeam.class)).labels + " (expect 3x Skeleton Spawner at -60,151,60)");
            shot(mc, "hunt_base");
        }
        if (clock == 905) { cmd("tp @s 78 156 46 -50 25"); }
        if (clock == 925) shot(mc, "hunt_room");
        if (clock == 927) { cmd("tp @s 45 60 30 -60 60"); }
        if (clock == 960) shot(mc, "hunt_down");
        if (clock == 965) { HookClickGuiScreen g = new HookClickGuiScreen(); mc.method_1507(g); g.testTab(hook.module.Category.DONUT); }
        if (clock == 1000) shot(mc, "hunt_gui");
        if (clock == 1005) {
            for (Class<?> c : all) { @SuppressWarnings("unchecked") hook.module.Module m = mm.getModuleByClass((Class) c); if (m != null) m.setEnabled(false); }
            System.out.println("CARTTEST DONE ok=1/1");
            mc.method_1592();
            phase = 99;
        }
    }

    /** -Dhook.carttest.only=fog: under water and in lava, No Fog off/on with the user's "Custom 0%/10%" config. */
    private static void fog(class_310 mc, net.minecraft.class_746 p) {
        NoFogModule nf = (NoFogModule) hook.Hook.INSTANCE.getModuleManager().getModuleByClass(NoFogModule.class);
        if (clock == 100) {
            cmd("gamemode creative");
            cmd("time set noon");
            cmd("weather clear");
            cmd("effect give @s fire_resistance infinite 0 true");
            cmd("effect give @s water_breathing infinite 0 true");
            for (int b = 0; b < 2; b++) {
                int z = b * 30;
                cmd("fill 0 99 " + (z - 7) + " 81 113 " + (z + 7) + " glass hollow");
                cmd("fill 1 100 " + (z - 6) + " 80 112 " + (z + 6) + " " + (b == 0 ? "water" : "lava"));
                String[] col = {"red", "orange", "yellow", "lime", "cyan", "blue", "purple"};
                for (int i = 0; i < 7; i++) cmd("fill " + (10 + i * 10) + " 100 " + (z + 2 - (i % 2) * 6) + " " + (10 + i * 10) + " 110 " + (z + 4 - (i % 2) * 6) + " " + col[i] + "_concrete");
            }
            nf.testConfig(1, 0.0, 10.0);
            if (nf.isEnabled()) nf.setEnabled(false);
            cmd("tp @s 2 105 0 -90 0"); cmd("clear @s");
        }
        if (clock == 140 || clock == 225) mc.field_1705.method_1743().method_1808(false);
        if (clock == 150) shot(mc, "fog_water_off");
        if (clock == 155) nf.setEnabled(true);
        if (clock == 175) shot(mc, "fog_water_on");
        if (clock == 180) { nf.setEnabled(false); cmd("tp @s 2 105 30 -90 0"); }
        if (clock == 230) shot(mc, "fog_lava_off");
        if (clock == 235) nf.setEnabled(true);
        if (clock == 255) shot(mc, "fog_lava_on");
        if (clock == 260) System.out.println("CARTTEST FOG medium=" + mc.field_1773.method_19418().method_19334() + " enabled=" + nf.isEnabled());
        if (clock == 270) { System.out.println("CARTTEST DONE ok=1/1"); mc.method_1592(); phase = 99; }
    }

    /**
     * -Dhook.carttest.only=autominer: Auto Miner in survival. Stone with Efficiency V netherite + Haste II breaks in one
     * hit (should reach ~25 cycles a second, never more); cobblestone needs a few ticks per block.
     */
    private static void autominer(class_310 mc, net.minecraft.class_746 p) {
        AutoMinerModule am = (AutoMinerModule) hook.Hook.INSTANCE.getModuleManager().getModuleByClass(AutoMinerModule.class);
        int k = clock - 100;
        if (k == 0) {
            hook.module.Module sbm = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(SchematicBuilderModule.class);
            if (sbm != null && sbm.isEnabled()) sbm.setEnabled(false);
            cmd("gamemode survival");
            cmd("time set noon");
            cmd("fill -4 150 -4 4 156 6 air");
            cmd("fill -4 150 -4 4 150 6 stone");
            cmd("tp @s 0.5 151 0.5 0 38.7");
            cmd("clear @s");
            cmd("item replace entity @s weapon.mainhand with netherite_pickaxe[enchantments={efficiency:5}]");
            cmd("item replace entity @s weapon.offhand with stone 64");
            cmd("give @s stone 640");
            cmd("give @s cobblestone 640");
            cmd("effect give @s haste infinite 1 true");
            cmd("scoreboard objectives add amstone minecraft.mined:minecraft.stone");
            cmd("scoreboard objectives add amcobble minecraft.mined:minecraft.cobblestone");
            cmd("scoreboard players set @s amstone 0");
            cmd("scoreboard players set @s amcobble 0");
        }
        if (k == 20) {
            am.testBlock(net.minecraft.class_1802.field_20391);
            if (!am.isEnabled()) am.setEnabled(true);
            am.cycles = 0;
        }
        if (k == 120) {
            System.out.println("CARTTEST AM stone cycles=" + am.cycles + " in 5s (" + am.cycles / 5.0 + "/s)");
            cmd("scoreboard players get @s amstone");
            shot(mc, "am_stone");
            am.setEnabled(false);
        }
        if (k == 130) {
            cmd("setblock 0 151 2 air");
            cmd("item replace entity @s weapon.offhand with cobblestone 64");
            am.testBlock(net.minecraft.class_1802.field_20412);
            am.setEnabled(true);
            am.cycles = 0;
        }
        if (k == 230) {
            System.out.println("CARTTEST AM cobble cycles=" + am.cycles + " in 5s (" + am.cycles / 5.0 + "/s)");
            cmd("scoreboard players get @s amcobble");
            am.setEnabled(false);
        }
        if (k == 240) {
            System.out.println("CARTTEST DONE ok=1/1");
            mc.method_1592();
            phase = 99;
        }
    }

    /** -Dhook.carttest.only=character: 3D Character, each built-in character from the front, side and back (F5). */
    private static void character(class_310 mc, net.minecraft.class_746 p) {
        String[] names = System.getProperty("hook.char.names", String.join(",", Character3dHelper.names())).split(",");
        if (clock == 100) {
            cmd("gamemode creative");
            cmd("time set noon");
            cmd("weather clear");
            cmd("tp @s 0 151 0 0 0");
            cmd("effect give @s night_vision infinite 0");
            hook.module.Module sbm = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(SchematicBuilderModule.class);
            if (sbm != null && sbm.isEnabled()) sbm.setEnabled(false);
            hook.module.Module hud = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(HudModule.class);
            if (hud != null && hud.isEnabled()) hud.setEnabled(false);
            Character3dHelper.refresh();
            System.out.println("CARTTEST CHAR names " + Character3dHelper.names());
            mc.field_1690.method_31043(net.minecraft.class_5498.field_26666);
            mc.field_1690.field_1842 = true;
        }
        int step = clock - 120;
        if (step < 0) return;
        int c = step / 160;
        int k = step % 160;
        if (c >= names.length) {
            mc.field_1690.field_1842 = false;
            System.out.println("CARTTEST DONE ok=1/1");
            mc.method_1592();
            phase = 99;
            return;
        }
        Character3dModule m = hook.module.ext.ModuleRegistry.get(Character3dModule.class);
        if (k == 0) {
            for (hook.module.ext.setting.Setting st : m.extSettings()) if (st instanceof hook.module.ext.setting.ModeSetting ms && ms.modes().contains(names[c])) ms.set(names[c]);
            if (!m.isEnabled()) m.toggle(true);
            System.out.println("CARTTEST CHAR show " + names[c]);
        }
        String tag = names[c].replaceAll("[^A-Za-z0-9]", "").toLowerCase();
        if (k == 10) { p.method_36456(0f); p.method_36457(0f); }
        if (k == 90) shot(mc, "char_" + tag + "_front");
        if (k == 91) { charFov = (Integer) mc.field_1690.method_41808().method_41753(); mc.field_1690.method_41808().method_41748(30); p.method_36457(-6f); }
        if (k == 94) shot(mc, "char_" + tag + "_face");
        if (k == 95) { mc.field_1690.method_41808().method_41748(charFov); p.method_36457(0f); p.method_36456(90f); }
        if (k == 115) shot(mc, "char_" + tag + "_side");
        if (k == 120) { p.method_36456(150f); p.method_36457(-20f); }
        if (k == 140) shot(mc, "char_" + tag + "_back");
    }

    private static int charFov = 70;

    /** -Dhook.carttest.only=hud: HUD editor with grid, every vanilla part framed, window resize keeps anchors. */
    /** -Dhook.carttest.only=extras: Auto Respawn after /kill, the music bar despite an old HIDE entry, Auto Reconnect countdown. */
    private static void extras(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 100) {
            cmd("gamemode survival");
            cmd("time set noon");
            cmd("tp @s 0 200 0");
            hook.module.Module hud = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(HudModule.class);
            if (hud != null && !hud.isEnabled()) hud.setEnabled(true);
            hook.module.Module ar = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(AutoRespawnModule.class);
            if (ar != null && !ar.isEnabled()) ar.setEnabled(true);
            hook.module.Module rc = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(AutoReconnectModule.class);
            if (rc != null && !rc.isEnabled()) rc.setEnabled(true);
            com.spotifyclient.ModSettings.enableHudLyrics = true;
        }
        if (clock == 110) cmd("kill @s");
        if (clock >= 111 && clock <= 160 && (clock % 10 == 0)) System.out.println("CARTTEST RESPAWN t=" + clock + " dead=" + p.method_29504() + " screen=" + (mc.field_1755 == null ? "none" : mc.field_1755.getClass().getSimpleName()) + " hp=" + p.method_6032());
        if (clock == 170) {
            System.out.println("CARTTEST MUSIC bounds " + java.util.Arrays.toString(HudModule.instance.editor().boundsOf(HudLayoutEditor.HudSection.MUSIC_BAR)));
            shot(mc, "extras_music");
        }
        if (clock == 180) {
            AutoReconnectModule.testServer("Unreachable Test", "127.0.0.1:1");
            phase = 99; // the world may pause behind the screen: report by wall clock from here on
            Thread t = new Thread(() -> {
                try {
                    mc.execute(() -> { mc.method_72099(); mc.method_1507(new net.minecraft.class_419(new net.minecraft.class_442(), net.minecraft.class_2561.method_43470("Test"), net.minecraft.class_2561.method_43470("Kicked for the test"))); }); // from this thread: queued, so it runs outside the world tick
                    for (int i = 1; i <= 18; i++) {
                        Thread.sleep(1000L);
                        final int sec = i;
                        mc.execute(() -> {
                            System.out.println("CARTTEST RECONNECT s=" + sec + " screen=" + (mc.field_1755 == null ? "none" : mc.field_1755.getClass().getSimpleName()) + " tries=" + AutoReconnectModule.testTries());
                            if (sec == 2) shot(mc, "extras_reconnect");
                        });
                    }
                    mc.execute(() -> {
                        AutoReconnectModule.testCancel();
                        System.out.println("CARTTEST DONE extras");
                        mc.method_1592();
                    });
                } catch (InterruptedException ignored) {
                }
            }, "carttest-reconnect");
            t.setDaemon(true);
            t.start();
        }
    }

    private static Enum<UiPalette> matteBefore;

    /** -Dhook.carttest.only=matte: the client menu and its settings page with the Matte Black theme. */
    private static void matte(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 100) {
            matteBefore = hook.module.modules.client.Hook.theme.getValue();
            hook.module.modules.client.Hook.theme.setMode(UiPalette.MatteBlack);
            mc.method_1507(new HookClickGuiScreen());
        }
        if (clock == 130) shot(mc, "matte_menu");
        if (clock == 132 && mc.field_1755 instanceof HookClickGuiScreen gui) gui.testPage(hook.Hook.INSTANCE.getModuleManager().getModuleByClass(hook.module.modules.client.Hook.class));
        if (clock == 160) shot(mc, "matte_settings");
        if (clock == 165) {
            if (matteBefore != null) hook.module.modules.client.Hook.theme.setMode(matteBefore);
            mc.method_1507(null);
            System.out.println("CARTTEST DONE matte");
            mc.method_1592();
            phase = 99;
        }
    }

    /** -Dhook.carttest.only=armor: Armor HUD next to the hotbar, horizontal and vertical with held items. */
    private static void armor(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 100) {
            cmd("gamemode survival");
            cmd("time set noon");
            cmd("weather clear");
            cmd("tp @s 0 200 0");
            cmd("effect give @s slow_falling infinite 0");
            cmd("item replace entity @s armor.head with netherite_helmet[damage=20]");
            cmd("item replace entity @s armor.chest with diamond_chestplate[damage=300]");
            cmd("item replace entity @s armor.legs with iron_leggings[damage=210]");
            cmd("item replace entity @s armor.feet with diamond_boots[damage=410]");
            cmd("item replace entity @s weapon.mainhand with netherite_sword[damage=700]");
            cmd("item replace entity @s weapon.offhand with totem_of_undying");
            hook.module.Module hud = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(HudModule.class);
            if (hud != null && !hud.isEnabled()) hud.setEnabled(true);
            hook.module.Module am = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(ArmorHudModule.class);
            if (am != null && !am.isEnabled()) am.setEnabled(true);
            ArmorHudModule.testSet(false, false);
        }
        if (clock == 115) mc.field_1705.method_1743().method_1808(false);
        if (clock == 120) { System.out.println("CARTTEST ARMOR bounds " + java.util.Arrays.toString(HudModule.instance.editor().boundsOf(HudLayoutEditor.HudSection.ARMOR))); shot(mc, "armor_row"); }
        if (clock == 125) ArmorHudModule.testSet(true, true);
        if (clock == 140) { System.out.println("CARTTEST ARMOR bounds2 " + java.util.Arrays.toString(HudModule.instance.editor().boundsOf(HudLayoutEditor.HudSection.ARMOR))); shot(mc, "armor_vertical"); }
        if (clock == 145) { ArmorHudModule.testSet(false, true); cmd("item replace entity @s armor.head with air"); }
        if (clock == 160) shot(mc, "armor_hands");
        if (clock == 170) {
            ArmorHudModule.testSet(false, false);
            System.out.println("CARTTEST DONE armor");
            mc.method_1592();
            phase = 99;
        }
    }

    private static void hud(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 100) {
            cmd("gamemode survival");
            cmd("time set noon");
            cmd("weather clear");
            cmd("tp @s 0 200 0");
            cmd("effect clear @s");
            cmd("effect give @s speed 95 1");
            cmd("effect give @s strength 8 0");
            cmd("effect give @s night_vision infinite 0");
            cmd("effect give @s slow_falling infinite 0");
            hook.module.Module hud = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(HudModule.class);
            if (hud != null && !hud.isEnabled()) hud.setEnabled(true);
            hook.module.Module sbm = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(SchematicBuilderModule.class);
            if (sbm != null && sbm.isEnabled()) sbm.setEnabled(false);
            hook.module.Module et = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(EffectTimerModule.class);
            if (et != null && !et.isEnabled()) et.setEnabled(true);
            com.spotifyclient.ModSettings.enableHudLyrics = true;
            com.spotifyclient.ModSettings.hudLyricsStyle = 0;
        }
        if (clock == 115) mc.field_1705.method_1743().method_1808(false);
        if (clock == 118) shot(mc, "hud_play_effects");
        if (clock == 125) mc.method_1507(new net.minecraft.class_408("", false));
        if (clock == 135) {
            float[] bc = HudModule.instance.editor().editorButtonCenter();
            System.out.println("CARTTEST CLICK " + (bc == null ? "-1 -1" : (int) bc[0] + " " + (int) bc[1]) + " editing=" + HudLayoutEditor.editing);
            shot(mc, "hud_chat_button");
        }
        if (clock == 165) {
            System.out.println("CARTTEST EDITING " + HudLayoutEditor.editing);
            // window-pixel centers for the script to scroll on (real mouse wheel messages to the test window)
            float[] mb = HudModule.instance.editor().boundsOf(HudLayoutEditor.HudSection.MUSIC_BAR);
            float[] et = HudModule.instance.editor().boundsOf(HudLayoutEditor.HudSection.EFFECT_TIMER);
            System.out.println("CARTTEST SCROLLAT " + (mb == null ? "-1 -1" : (int) (mb[0] + mb[2] / 2) + " " + (int) (mb[1] + mb[3] / 2))
                    + " " + (et == null ? "-1 -1" : (int) (et[0] + et[2] / 2) + " " + (int) (et[1] + et[3] / 2)));
            report(mc, "before");
            shot(mc, "hud_editor_before");
        }
        if (clock == 250) {
            System.out.println("CARTTEST SCALES wheel music=" + HudModule.instance.editor().scaleOf(HudLayoutEditor.HudSection.MUSIC_BAR)
                    + " effects=" + HudModule.instance.editor().scaleOf(HudLayoutEditor.HudSection.EFFECT_TIMER));
            float[] eh = HudModule.instance.editor().handleOf(HudLayoutEditor.HudSection.EFFECT_TIMER);
            float[] sh = HudModule.instance.editor().handleOf(VanillaHud.Part.SCOREBOARD);
            System.out.println("CARTTEST DRAG " + (eh == null ? "-1 -1" : (int) eh[0] + " " + (int) eh[1]) + " " + (sh == null ? "-1 -1" : (int) sh[0] + " " + (int) sh[1]));
        }
        if (clock == 330) {
            System.out.println("CARTTEST SCALES drag effects=" + HudModule.instance.editor().scaleOf(HudLayoutEditor.HudSection.EFFECT_TIMER)
                    + " scoreboard=" + VanillaHud.state(VanillaHud.Part.SCOREBOARD).scale);
            report(mc, "big");
            shot(mc, "hud_editor_big");
        }
        if (clock == 335) org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.method_22683().method_4490(), 1000, 620);
        if (clock == 370) { report(mc, "small"); shot(mc, "hud_editor_small"); }
        if (clock == 380) mc.method_1507(null);
        if (clock == 395) { shot(mc, "hud_play_small"); System.out.println("CARTTEST EDITING after close " + HudLayoutEditor.editing); hudSnap = hudBounds(); }
        // content changes (more effects, a far teleport for longer coordinates) must not move any other element
        if (clock == 396) {
            cmd("effect give @s haste 60 1");
            cmd("effect give @s jump_boost 60 1");
            cmd("effect give @s fire_resistance 60 0");
            cmd("effect give @s water_breathing 60 0");
            cmd("tp @s 1234567 200 -7654321");
        }
        if (clock == 425) {
            java.util.Map<String, float[]> now = hudBounds();
            int moved = 0;
            StringBuilder sb = new StringBuilder("CARTTEST HUD stable");
            for (var e : hudSnap.entrySet()) {
                float[] a = e.getValue(), b = now.get(e.getKey());
                if (b == null) continue;
                // the edge it is anchored to may hold while it grows: compare the corner nearest to its anchor
                boolean right = a[0] + a[2] / 2 > mc.method_22683().method_4489() / 2.0f, bottom = a[1] + a[3] / 2 > mc.method_22683().method_4506() / 2.0f;
                float sw2 = mc.method_22683().method_4489() / 2.0f;
                boolean centered = Math.abs(a[0] + a[2] / 2 - sw2) < 3 && Math.abs(b[0] + b[2] / 2 - sw2) < 3;
                float ax = centered ? a[0] + a[2] / 2 : right ? a[0] + a[2] : a[0], bx = centered ? b[0] + b[2] / 2 : right ? b[0] + b[2] : b[0];
                float ay = bottom ? a[1] + a[3] : a[1], by = bottom ? b[1] + b[3] : b[1];
                boolean ok = Math.abs(ax - bx) < 1.5f && Math.abs(ay - by) < 1.5f;
                if (!ok) moved++;
                sb.append(String.format(java.util.Locale.ROOT, " | %s %.0f,%.0f->%.0f,%.0f %s", e.getKey(), ax, ay, bx, by, ok ? "ok" : "MOVED"));
            }
            System.out.println(sb);
            hudStable = moved == 0;
            // HUD module off: the chat button must still be there
            hook.module.Module hud = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(HudModule.class);
            if (hud != null && hud.isEnabled()) hud.setEnabled(false);
            mc.method_1507(new net.minecraft.class_408("", false));
        }
        if (clock == 445) {
            float[] bc = HudModule.instance.editor().editorButtonCenter();
            hudButtonOff = bc != null;
            System.out.println("CARTTEST HUD off, chat button " + (hudButtonOff ? "shown" : "MISSING"));
            shot(mc, "hud_off_chat_button");
            // Undo: a full reset can be stepped back to exactly the layout before it
            HudLayoutEditor ed = HudModule.instance.editor();
            String before = ed.layoutText();
            ed.resetLayout();
            String reset = ed.layoutText();
            ed.undoLast();
            String after = ed.layoutText();
            hudUndo = before.equals(after);
            System.out.println("CARTTEST HUD undo " + (hudUndo ? "ok" : "FAILED") + " resetChanged=" + !before.equals(reset));
        }
        if (clock == 450) {
            mc.method_1507(null);
            hook.module.Module hud = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(HudModule.class);
            if (hud != null && !hud.isEnabled()) hud.setEnabled(true);
            System.out.println("CARTTEST DONE ok=" + (hudStable && hudButtonOff && hudUndo ? 1 : 0) + "/1");
            mc.method_1592();
            phase = 99;
        }
    }

    private static boolean hudStable, hudButtonOff, hudUndo;

    private static final hook.module.Category[] ESP_TABS = hook.module.Category.values();

    /** -Dhook.carttest.only=sky: Custom Skys at noon, sunset and midnight. */
    private static void sky(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 100) {
            cmd("gamemode creative");
            cmd("weather clear");
            cmd("gamerule doDaylightCycle false");
            cmd("tp @s 0 200 0 0 -35");
            CustomSkysModule m = hook.module.ext.ModuleRegistry.get(CustomSkysModule.class);
            if (m != null && !m.isEnabled()) m.toggle(true);
            for (hook.module.Module mm : hook.Hook.INSTANCE.getModuleManager().c())
                if (mm instanceof SchematicBuilderModule && mm.isEnabled()) mm.setEnabled(false);
            System.out.println("CARTTEST SKY start enabled=" + (m != null && m.isEnabled()));
        }
        CustomSkysModule sky = hook.module.ext.ModuleRegistry.get(CustomSkysModule.class);
        hook.sky.SkyLook.Preset[] all = hook.sky.SkyLook.Preset.values();
        int c = clock - 110, n = c / 40;
        if (c < 0) return;
        mc.field_1690.field_1842 = c < all.length * 40;
        if (n < all.length) {
            hook.sky.SkyLook l = all[n].look;
            if (c % 40 == 0) {
                sky.pick(all[n].title);
                // always the wrong time of day, the sky must not care
                cmd(l.light > 0.8f ? "time set midnight" : "time set noon");
                cmd("tp @s 0 160 0 " + ((l.around + 180.0f + 14.0f) % 360.0f) + " -" + Math.max(8, Math.min(40, (int) (l.height * 0.7f))));
            }
            if (c % 40 == 32) shot(mc, "sky_" + n + "a");
            if (c % 40 == 33) cmd("tp @s 0 160 0 " + ((l.around + 180.0f + 170.0f) % 360.0f) + " -24");
            if (c % 40 == 39) shot(mc, "sky_" + n + "b");
            return;
        }
        c -= all.length * 40;
        if (c == 2) System.out.println("CARTTEST SKY fps " + mc.method_47599());
        if (c == 2) sky.pick(CustomSkysModule.OWN);
        if (c == 4) mc.method_1507(new HookClickGuiScreen());
        if (mc.field_1755 instanceof HookClickGuiScreen g) {
            if (c == 14) g.testPage(sky);
            if (c == 40) shot(mc, "sky_page0");
            if (c == 41) g.testPageScroll(0.3f);
            if (c == 55) shot(mc, "sky_page1");
            if (c == 56) g.testPageScroll(0.6f);
            if (c == 70) shot(mc, "sky_page2");
            if (c == 71) g.testPageScroll(1f);
            if (c == 85) shot(mc, "sky_page3");
        }
        if (c == 88) { mc.method_1507(null); mc.field_1690.method_42524().method_41748(260); mc.field_1690.method_42433().method_41748(false); }
        for (int k = 0; k < 8; k++) {
            int at = c - 90 - k * 40;
            if (at == 0) { if (k == 7) { if (sky.isEnabled()) sky.toggle(false); } else { if (!sky.isEnabled()) sky.toggle(true); sky.pick(k < all.length ? all[k].title : CustomSkysModule.OWN); } }
            if (at == 39) System.out.println("CARTTEST SKY speed " + (k == 7 ? "off" : k < all.length ? all[k].title : "own") + " " + mc.method_47599());
        }
        if (c == 411) { sky.toggle(true); sky.pick(all[4].title); mc.field_1690.field_1842 = true; cmd("execute in minecraft:the_end run tp @s 3000 120 3000 115 -25"); }
        if (c == 470) shot(mc, "sky_end");
        if (c == 471) cmd("execute in minecraft:the_nether run tp @s 0 80 0 90 0");
        if (c == 520) { shot(mc, "sky_nether"); cmd("execute in minecraft:overworld run tp @s 0 160 0"); }
        if (c == 560) { System.out.println("CARTTEST DONE ok=1/1"); mc.method_1592(); phase = 99; }
    }

    /** -Dhook.carttest.only=esp:Player ESP / Mob ESP on a mob zoo, then every click GUI tab with its sections. */
    /** -Dhook.carttest.only=blockesp: how fast Block ESP sees placed and mined blocks. */
    private static void blockEsp(class_310 mc, net.minecraft.class_746 p) {
        BlockEspModule m = (BlockEspModule) hook.Hook.INSTANCE.getModuleManager().getModuleByClass(BlockEspModule.class);
        if (clock == 100) {
            cmd("gamemode creative");
            cmd("tp @s 0 151 0");
            cmd("fill -3 148 -3 3 150 3 stone");
            m.testSelect("minecraft:diamond_ore");
            if (!m.isEnabled()) m.setEnabled(true);
        }
        if (clock == 140) System.out.println("CARTTEST BLOCKESP before=" + m.testCount());
        if (clock == 150) { cmd("setblock 1 150 1 diamond_ore"); cmd("setblock 2 150 1 diamond_ore"); }
        if (clock > 150 && clock <= 200 && clock % 2 == 0) System.out.println("CARTTEST BLOCKESP placed t=" + (clock - 150) + " count=" + m.testCount());
        if (clock == 210) cmd("setblock 1 150 1 air");
        if (clock > 210 && clock <= 240 && clock % 2 == 0) System.out.println("CARTTEST BLOCKESP mined t=" + (clock - 210) + " count=" + m.testCount());
        if (clock == 245) { System.out.println("CARTTEST DONE blockesp"); mc.method_1592(); phase = 99; }
    }

    /** -Dhook.carttest.only=guiscroll: every tab scrolled to the bottom, the client settings page, then config sharing. */
    private static void guiScroll(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 120) mc.method_1507(new HookClickGuiScreen());
        int t = (clock - 150) / 30;
        hook.module.Category[] tabs = hook.module.Category.values();
        if (clock >= 150 && t < tabs.length && mc.field_1755 instanceof HookClickGuiScreen gui) {
            if ((clock - 150) % 30 == 0) gui.testTab(tabs[t]);
            if ((clock - 150) % 30 == 5) gui.testScrollEnd();
            if ((clock - 150) % 30 == 25) shot(mc, "scroll_" + tabs[t].name());
        }
        int pg = clock - (150 + 30 * tabs.length);
        if (pg == 0 && mc.field_1755 instanceof HookClickGuiScreen gui) gui.testPage(hook.Hook.INSTANCE.getModuleManager().getModuleByClass(hook.module.modules.client.Hook.class));
        if (pg == 25) shot(mc, "scroll_settings");
        if (pg == 30) {
            // a friend's code in the clipboard, then the config menu
            String code = hook.Hook.INSTANCE.getSettingsManager().configs().copyCurrentCode("Friend's PvP config");
            mc.field_1774.method_1455(code);
            System.out.println("CARTTEST CONFIG codeLength=" + code.length() + " peek=" + hook.manager.ConfigLibrary.peekName(code));
            if (mc.field_1755 instanceof HookClickGuiScreen gui) gui.testConfigs();
        }
        if (pg == 60) shot(mc, "scroll_configs");
        if (pg == 65) { System.out.println("CARTTEST DONE guiscroll"); mc.method_1592(); phase = 99; }
    }
    /**
     * -Dhook.carttest.only=lightesp: three sealed rooms. A: torch (player) -> lit. B: lava only (natural) -> not lit.
     * C: tuff bricks + lit copper bulbs (trial chamber look) -> structure, ignored.
     */
    private static void lightEsp(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 100) {
            cmd("gamemode creative");
            // far from the test world's village and dungeons
            cmd("tp @s 8000 170 8000");
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) {
                if (m instanceof BaseFinderModules.Light && !m.isEnabled()) m.setEnabled(true);
                if (m instanceof SchematicBuilderModule && m.isEnabled()) m.setEnabled(false);
            }
        }
        if (clock == 180) {
            // A at chunk (502,500), B at chunk (505,500), C at chunk (494,500)
            cmd("fill 8034 140 8002 8042 146 8010 stone hollow");
            cmd("setblock 8038 141 8006 torch");
            cmd("fill 8082 140 8002 8090 146 8010 stone hollow");
            cmd("setblock 8086 141 8006 lava");
            cmd("fill 7904 140 8002 7912 146 8010 tuff_bricks hollow");
            cmd("setblock 7908 141 8006 waxed_copper_bulb[lit=true]");
            cmd("setblock 7908 145 8006 waxed_copper_bulb[lit=true]");
        }
        if (clock == 400) {
            int[][] cs = {{502, 500}, {505, 500}, {494, 500}};
            String[] names = {"torchRoom", "lavaRoom", "trialRoom"};
            for (int i = 0; i < 3; i++) {
                BaseFinder.ChunkData cd = BaseFinder.get(cs[i][0], cs[i][1]);
                if (cd == null) { System.out.println("CARTTEST LIGHT " + names[i] + " no data"); continue; }
                boolean lit = BaseFinder.litByPlayer(cd, 6, 8);
                System.out.println("CARTTEST LIGHT " + names[i] + " litSpotsRaw=" + cd.hits[BaseFinder.LIT_CAVE].size() + " lit=" + lit + " unexplained=" + cd.litSpots.size()
                    + " peak=" + (cd.litPeak == null ? "-" : cd.litPeak.method_10263() + "," + cd.litPeak.method_10264() + "," + cd.litPeak.method_10260() + " L" + cd.litPeakLevel)
                    + " natural=" + BaseFinder.naturalZone(cd.cx, cd.cz) + " lights=" + BaseFinder.finds(cd, BaseFinder.LIGHT, BaseFinder.LIGHT_W).size());
            }
        }
        if (clock == 405) { System.out.println("CARTTEST DONE lightesp"); mc.method_1592(); phase = 99; }
    }

    /** -Dhook.carttest.only=phone -Dhookphone.selftest=folder: goes through the whole phone by itself, saves pictures and quits. */
    private static void phone(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 5) {
            cmd("gamemode creative");
            cmd("time set 6000");
            cmd("weather clear");
        }
        hook.phone.PhoneModule.selfTest(mc);
    }

    /** -Dhook.carttest.only=lightspot: Light ESP spawn spots + numbers in a dark room with one torch, and Spawner Beam. */
    private static void lightSpot(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 100) {
            cmd("gamemode creative");
            cmd("tp @s 9000 170 9000");
            cmd("time set midnight");
            cmd("weather clear");
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) {
                if ((m instanceof BaseFinderModules.Light || m instanceof BaseHuntModules.SpawnerBeam) && !m.isEnabled()) m.setEnabled(true);
                if (m instanceof SchematicBuilderModule && m.isEnabled()) m.setEnabled(false);
            }
        }
        if (clock == 170) {
            cmd("fill 8985 150 8985 9015 150 9015 stone");
            cmd("fill 8985 151 8985 9015 160 9015 air");
            cmd("fill 8992 151 8992 9002 155 9002 stone hollow");
            cmd("setblock 8994 152 8994 torch");
            cmd("setblock 9040 151 9000 spawner{Delay:300}");
            cmd("setblock 9040 151 9010 spawner");
            cmd("tp @s 8999.5 152 8999.5 135 40");
        }
        if (clock == 260) {
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) {
                if (m instanceof BaseFinderModules.Light l) System.out.println("CARTTEST LIGHTSPOT room " + l.testSpots());
                if (m instanceof BaseHuntModules.SpawnerBeam sp) System.out.println("CARTTEST SPAWNERS " + sp.testSeen());
            }
            shot(mc, "light_room");
        }
        if (clock == 280) cmd("tp @s 9000.5 151 8987.5 0 30");
        if (clock == 350) {
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c())
                if (m instanceof BaseFinderModules.Light l) System.out.println("CARTTEST LIGHTSPOT outside " + l.testSpots());
            shot(mc, "light_outside");
        }
        if (clock == 365) { System.out.println("CARTTEST DONE lightspot"); mc.method_1592(); phase = 99; }
    }

    /** -Dhook.carttest.only=esplook: the new ESP looks (glow players + mobs, item frames, soft storage, merged blocks). */
    private static void espLook(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 100) {
            cmd("gamemode creative");
            cmd("time set noon");
            cmd("weather clear");
            cmd("fill -12 150 -4 12 150 24 grass_block");
            cmd("fill -12 151 -4 12 162 24 air");
            cmd("fill -3 151 6 3 152 6 stone");
            cmd("fill 4 151 9 6 151 9 stone");
            cmd("setblock 5 152 9 stone");
            cmd("setblock -5 151 5 chest[facing=south,type=right]");
            cmd("setblock -4 151 5 chest[facing=south,type=left]");
            cmd("setblock -7 151 7 barrel");
            cmd("summon zombie -1 151 10 {NoAI:1b,PersistenceRequired:1b}");
            cmd("summon cow 2 151 12 {NoAI:1b,PersistenceRequired:1b}");
            cmd("summon item 1 151 3 {Item:{id:\"minecraft:diamond\",count:3},PickupDelay:32767}");
            cmd("summon item -2 151 4 {Item:{id:\"minecraft:gold_ingot\",count:12},PickupDelay:32767}");
            cmd("summon item 3 151 5 {Item:{id:\"minecraft:emerald\",count:1},PickupDelay:32767}");
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) {
                boolean on = m instanceof PlayerEspModule || m instanceof MobEspModule || m instanceof ItemEspModule || m instanceof TunnelEspModule || m instanceof BaseHuntModules.BlockEntityEsp;
                if (on && !m.isEnabled()) m.setEnabled(true);
                if (m instanceof SchematicBuilderModule && m.isEnabled()) m.setEnabled(false);
                // the test world's chests count as "natural" (weak finds); show them anyway
                if (m instanceof BaseHuntModules.BlockEntityEsp) for (hook.module.setting.Setting st : m.getSettings()) if (st instanceof hook.module.setting.BooleanSetting b && "Show Natural".contentEquals(st.getName())) b.setValue(true);
            }
        }
        if (clock == 120) {
            PlayerEspModule.testBots = true;
            net.minecraft.class_745 fake = new net.minecraft.class_745(mc.field_1687, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "EspTest"));
            fake.method_5808(0.5, 151.0, 8.0, 180.0f, 0.0f);
            mc.field_1687.method_53875(fake);
        }
        if (clock == 130) cmd("tp @s 0.5 152.5 -2 0 25");
        if (clock == 199 || clock == 330) {
            BaseFinder.ChunkData cd = BaseFinder.get(-1, 0);
            System.out.println("CARTTEST STORAGE t=" + clock + " cd=" + (cd != null) + (cd == null ? "" : " hits=" + cd.hits[BaseFinder.STORAGE].size() + "/" + cd.hits[BaseFinder.STORAGE_W].size() + " settled=" + BaseFinder.settled(cd)));
        }
        if (clock == 200) shot(mc, "look_all");
        if (clock == 201) for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (m instanceof TunnelEspModule && m.isEnabled()) m.setEnabled(false);
        if (clock == 210) shot(mc, "look_ents");
        if (clock == 335) shot(mc, "look_late");
        if (clock == 340) { System.out.println("CARTTEST DONE esplook"); mc.method_1592(); phase = 99; }
    }

    /** -Dhook.carttest.only=xbowhl: Xbow Cart's outline while holding a loaded crossbow and looking at the ground. */
    private static void xbowHighlight(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 100) {
            cmd("gamemode survival");
            cmd("time set noon");
            cmd("weather clear");
            cmd("fill -8 150 -4 8 150 12 stone");
            cmd("fill -8 151 -4 8 158 12 air");
            cmd("clear @s");
            cmd("item replace entity @s hotbar.0 with crossbow[charged_projectiles=[{id:\"minecraft:arrow\",count:1}]]");
            cmd("item replace entity @s hotbar.1 with rail 16");
            cmd("item replace entity @s hotbar.2 with tnt_minecart");
            cmd("item replace entity @s hotbar.3 with flint_and_steel");
            cmd("tp @s 0.5 151 0.5 0 40");
            p.method_31548().method_61496(0);
            mc.field_1690.method_31043(net.minecraft.class_5498.field_26664);
        }
        if (clock == 150) { System.out.println("CARTTEST XBOWHL preview=" + (XbowCartModule.instance == null ? "-" : XbowCartModule.instance.testPreview())); shot(mc, "xbow_highlight"); }
        if (clock == 170) { System.out.println("CARTTEST DONE xbowhl"); mc.method_1592(); phase = 99; }
    }

    private static void esp(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 100) {
            cmd("gamemode creative");
            cmd("difficulty easy");
            cmd("time set midnight");
            cmd("weather clear");
            cmd("tp @s 0 151 0 0 25");
            cmd("fill -12 150 -2 12 150 30 stone");
            cmd("fill -12 151 -2 12 160 30 air");
            cmd("effect give @s night_vision infinite 0");
            String[] mobs = {"zombie", "skeleton", "creeper", "cow", "sheep", "villager", "enderman", "squid", "armor_stand", "iron_golem"};
            for (int i = 0; i < mobs.length; i++)
                cmd("summon " + mobs[i] + " " + (-9 + i * 2) + " 151 " + (9 + (i % 2) * 4) + " {NoAI:1b,PersistenceRequired:1b}");
            cmd("summon wolf 0 151 18 {NoAI:1b,Owner:[I;0,0,0,1]}");
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) {
                if (m instanceof PlayerEspModule) { if (!m.isEnabled()) m.setEnabled(true); }
                if ((m instanceof MobEspModule || m instanceof SchematicBuilderModule) && m.isEnabled()) m.setEnabled(false);
            }
            // a wall with two fake players behind it: Glow must show them through the wall
            cmd("fill -6 151 5 6 156 5 stone");
        }
        if (clock == 120) {
            PlayerEspModule.testBots = true;
            for (int i = 0; i < 2; i++) {
                net.minecraft.class_745 fake = new net.minecraft.class_745(mc.field_1687, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "EspTest" + i));
                fake.method_5808(-2.0 + i * 4.0, 151.0, 8.0, 180.0f, 0.0f);
                mc.field_1687.method_53875(fake);
            }
        }
        if (clock == 130) cmd("tp @s 0 151 0 0 25");
        if (clock == 140) shot(mc, "esp_glow");
        if (clock == 141) ((PlayerEspModule) hook.Hook.INSTANCE.getModuleManager().getModuleByClass(PlayerEspModule.class)).testMode(PlayerEspModule.Mode.Box);
        if (clock == 148) shot(mc, "esp_box");
        if (clock == 149) ((PlayerEspModule) hook.Hook.INSTANCE.getModuleManager().getModuleByClass(PlayerEspModule.class)).testMode(PlayerEspModule.Mode.Glow);
        if (clock == 150) mc.field_1705.method_1743().method_1808(false);
        if (clock == 160) {
            StringBuilder sb = new StringBuilder("CARTTEST MOBS");
            for (net.minecraft.class_1297 e : mc.field_1687.method_18112()) {
                Object g = MobEspModule.groupOf(e);
                if (g != null && !(e instanceof net.minecraft.class_1657)) sb.append(' ').append(e.method_5864().method_5897().getString()).append('=').append(g);
            }
            System.out.println(sb);
            shot(mc, "sb_esp_world");
        }
        if (clock == 170) {
            StringBuilder sb = new StringBuilder("CARTTEST LAYOUT");
            hook.module.Category last = null;
            String sub = null;
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) {
                if (m.getCategory() != last) { sb.append(" | TAB ").append(m.getCategory().name); last = m.getCategory(); sub = null; }
                if (!m.getSub().equals(sub)) { sb.append(" / ").append(m.getSub()).append(':'); sub = m.getSub(); }
                sb.append(' ').append(m.getName()).append(',');
            }
            System.out.println(sb);
            mc.method_1507(new HookClickGuiScreen());
        }
        int t = (clock - 200) / 25;
        if (clock >= 200 && (clock - 200) % 25 == 0 && t < ESP_TABS.length && mc.field_1755 instanceof HookClickGuiScreen gui) gui.testTab(ESP_TABS[t]);
        if (clock >= 200 && (clock - 200) % 25 == 20 && t < ESP_TABS.length) shot(mc, "sb_tab_" + ESP_TABS[t].name());
        int pg = clock - (200 + 25 * ESP_TABS.length + 10);
        hook.module.Module nt = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(NametagsModule.class);
        if (pg == 0 && mc.field_1755 instanceof HookClickGuiScreen gui) gui.testPage(nt);
        if (pg == 20) shot(mc, "page_simple");
        if (pg == 22) for (hook.module.setting.Setting st : nt.getSettings()) if (st instanceof hook.module.setting.BooleanSetting b && "More Settings".contentEquals(st.getName())) b.setValue(true);
        if (pg == 40) shot(mc, "page_more");
        if (pg == 42) for (hook.module.setting.Setting st : nt.getSettings()) if (st instanceof hook.module.setting.BooleanSetting b && "More Settings".contentEquals(st.getName())) b.setValue(false);
        if (pg == 45) { System.out.println("CARTTEST DONE ok=1/1"); mc.method_1592(); phase = 99; }
    }

    private static final boolean HOUSE = "house".equals(System.getProperty("hook.sb.scene"));
    private static net.minecraft.class_2338 sbOrigin, sbChest;
    private static Object sbSchematic;
    private static int sbLastPct = -1;

    /** -Dhook.carttest.only=builder: Schematic Builder builds a Litematica schematic in survival, part of it from a chest. */
    private static void builder(class_310 mc, net.minecraft.class_746 p) {
        SchematicBuilderModule sb = (SchematicBuilderModule) hook.Hook.INSTANCE.getModuleManager().getModuleByClass(SchematicBuilderModule.class);
        int bx = 3000, bz = 3000;
        if (clock == 100) {
            cmd("gamemode survival");
            cmd("time set noon");
            cmd("weather clear");
            cmd("gamerule doDaylightCycle false");
            cmd("clear @s");
            cmd("effect give @s resistance infinite 4 true");
            cmd("effect give @s saturation infinite 0 true");
            cmd("tp @s " + bx + " -60 " + bz + " 0 20");
        }
        if (clock == 140) {
            // a clean flat test area (old test runs may have left blocks)
            // vanilla /fill is limited to 32768 blocks: clear layer by layer
            for (int y = -60; y <= -40; y++) cmd("fill " + (bx - 8) + " " + y + " " + (bz - 8) + " " + (bx + 24) + " " + y + " " + (bz + 24) + " air");
            cmd("fill " + (bx - 6) + " -61 " + (bz - 6) + " " + (bx + 40) + " -61 " + (bz + 40) + " grass_block");
            cmd("kill @e[type=item]");
        }
        if (clock == 150) {
            // a small test build: floor, log pillars + a log beam, stairs in 4 directions, top / bottom slabs,
            // an observer facing up, a piston facing west and a 9 high tower (needs climbing)
            int ox = bx + 4, oy = -60, oz = bz + 4;
            if (HOUSE) {
                // a plain house like players really build: floor, plank walls with log corners, windows, a door, a stair roof
                cmd("fill " + ox + " " + oy + " " + oz + " " + (ox + 10) + " " + oy + " " + (oz + 10) + " stone_bricks");
                cmd("fill " + ox + " " + (oy + 1) + " " + oz + " " + (ox + 10) + " " + (oy + 4) + " " + (oz + 10) + " oak_planks hollow");
                for (int[] c : new int[][]{{0, 0}, {10, 0}, {0, 10}, {10, 10}}) cmd("fill " + (ox + c[0]) + " " + (oy + 1) + " " + (oz + c[1]) + " " + (ox + c[0]) + " " + (oy + 4) + " " + (oz + c[1]) + " oak_log[axis=y]");
                cmd("fill " + (ox + 1) + " " + (oy + 1) + " " + (oz + 1) + " " + (ox + 9) + " " + (oy + 4) + " " + (oz + 9) + " air");
                for (int k : new int[]{2, 3, 7, 8}) {
                    cmd("setblock " + (ox + k) + " " + (oy + 2) + " " + oz + " glass");
                    cmd("setblock " + (ox + k) + " " + (oy + 2) + " " + (oz + 10) + " glass");
                    cmd("setblock " + ox + " " + (oy + 2) + " " + (oz + k) + " glass");
                    cmd("setblock " + (ox + 10) + " " + (oy + 2) + " " + (oz + k) + " glass");
                }
                cmd("setblock " + (ox + 5) + " " + (oy + 1) + " " + oz + " oak_door[facing=south,half=lower]");
                cmd("setblock " + (ox + 5) + " " + (oy + 2) + " " + oz + " oak_door[facing=south,half=upper]");
                for (int r = 0; r <= 5; r++) {
                    int y = oy + 5 + r;
                    if (r == 5) { cmd("fill " + (ox + 5) + " " + y + " " + oz + " " + (ox + 5) + " " + y + " " + (oz + 10) + " oak_slab[type=bottom]"); break; }
                    cmd("fill " + (ox + r) + " " + y + " " + oz + " " + (ox + r) + " " + y + " " + (oz + 10) + " spruce_stairs[facing=east]");
                    cmd("fill " + (ox + 10 - r) + " " + y + " " + oz + " " + (ox + 10 - r) + " " + y + " " + (oz + 10) + " spruce_stairs[facing=west]");
                    if (r > 0) {
                        cmd("fill " + (ox + r) + " " + (y - 1) + " " + oz + " " + (ox + 10 - r) + " " + (y - 1) + " " + oz + " oak_planks");
                        cmd("fill " + (ox + r) + " " + (y - 1) + " " + (oz + 10) + " " + (ox + 10 - r) + " " + (y - 1) + " " + (oz + 10) + " oak_planks");
                    }
                }
            } else {
            cmd("fill " + ox + " " + oy + " " + oz + " " + (ox + 6) + " " + oy + " " + (oz + 6) + " stone_bricks");
            for (int[] c : new int[][]{{0, 0}, {6, 0}, {0, 6}, {6, 6}}) cmd("fill " + (ox + c[0]) + " " + (oy + 1) + " " + (oz + c[1]) + " " + (ox + c[0]) + " " + (oy + 4) + " " + (oz + c[1]) + " oak_log[axis=y]");
            cmd("fill " + (ox + 1) + " " + (oy + 4) + " " + oz + " " + (ox + 5) + " " + (oy + 4) + " " + oz + " oak_log[axis=x]");
            cmd("setblock " + (ox + 2) + " " + (oy + 1) + " " + (oz + 2) + " oak_stairs[facing=north]");
            cmd("setblock " + (ox + 4) + " " + (oy + 1) + " " + (oz + 2) + " oak_stairs[facing=east]");
            cmd("setblock " + (ox + 2) + " " + (oy + 1) + " " + (oz + 4) + " oak_stairs[facing=south]");
            cmd("setblock " + (ox + 4) + " " + (oy + 1) + " " + (oz + 4) + " oak_stairs[facing=west]");
            cmd("setblock " + (ox + 3) + " " + (oy + 1) + " " + (oz + 1) + " smooth_stone_slab[type=top]");
            cmd("setblock " + (ox + 3) + " " + (oy + 1) + " " + (oz + 5) + " smooth_stone_slab[type=bottom]");
            cmd("setblock " + (ox + 1) + " " + (oy + 1) + " " + (oz + 3) + " observer[facing=up]");
            cmd("setblock " + (ox + 5) + " " + (oy + 1) + " " + (oz + 3) + " piston[facing=west]");
            cmd("fill " + (ox + 3) + " " + (oy + 1) + " " + (oz + 3) + " " + (ox + 3) + " " + (oy + 9) + " " + (oz + 3) + " bricks");
            // blocks whose direction depends on where you stand and what you click
            String[][] more = {
                    {"1", "1", "1", "stone_bricks"},
                    {"2", "1", "1", "hopper[facing=west]"},
                    {"3", "2", "2", "oak_stairs[facing=south,half=top]"},
                    {"2", "3", "3", "wall_torch[facing=west]"},
                    {"3", "5", "2", "stone_button[face=wall,facing=north]"},
                    {"1", "2", "6", "oak_trapdoor[facing=east,half=top]"},
                    {"4", "1", "5", "furnace[facing=east]"},
                    {"6", "3", "1", "dispenser[facing=down]"},
                    {"6", "1", "3", "lever[face=wall,facing=east]"},
                    {"6", "1", "5", "oak_log[axis=z]"},
                    // a little water basin (farms): the source has to be placed with a bucket, last
                    {"4", "1", "1", "stone_bricks"},
                    {"6", "1", "1", "stone_bricks"},
                    {"5", "1", "0", "stone_bricks"},
                    {"5", "1", "2", "sand"},
                    // farm plants: kelp in the basin (water first, then the kelp), sugar cane beside it, a cactus
                    {"5", "1", "1", "kelp"},
                    {"5", "2", "2", "sugar_cane"},
                    {"5", "3", "2", "sugar_cane"},
                    {"4", "1", "6", "sand"},
                    {"4", "2", "6", "cactus"},
                    // rotated by the look direction (16 steps) and a sign that opens its editor
                    {"3", "1", "4", "oak_sign[rotation=6]"},
                    {"1", "1", "2", "skeleton_skull[rotation=10]"},
                    {"5", "1", "4", "white_banner[rotation=12]"},
                    // states that need a click, a second item or a tool
                    {"1", "1", "4", "smooth_stone_slab[type=double]"},
                    {"2", "1", "5", "repeater[facing=north,delay=3]"},
                    {"4", "1", "3", "comparator[facing=west,mode=subtract]"},
                    {"1", "1", "5", "note_block[note=5]"},
                    {"0", "1", "2", "candle[candles=3]"},
                    {"0", "1", "4", "farmland"},
                    {"0", "2", "4", "wheat"},
                    {"6", "1", "2", "stripped_oak_log[axis=x]"},
                    {"2", "1", "6", "oak_trapdoor[facing=south,half=bottom,open=true]"},
                    // a short rail track (each rail first lies north-south on its own and must turn east-west);
                    // its one extra item type also leaves the inventory full, so the shulker box needs room made
                    // (x 1-2 stay free: the skull's rotation can only be clicked from there)
                    {"3", "1", "0", "rail[shape=east_west]"},
                    {"4", "1", "0", "rail[shape=east_west]"},
            };
            for (String[] b : more) cmd("setblock " + (ox + Integer.parseInt(b[0])) + " " + (oy + Integer.parseInt(b[1])) + " " + (oz + Integer.parseInt(b[2])) + " " + b[3]);
            }
        }
        if (clock == 170) {
            try {
                sbOrigin = new net.minecraft.class_2338(bx + 4, -60, bz + 4);
                Class<?> as = Class.forName("fi.dy.masa.litematica.selection.AreaSelection");
                Object area = as.getConstructor().newInstance();
                Class<?> boxC = Class.forName("fi.dy.masa.litematica.selection.Box");
                Object box = boxC.getConstructor(net.minecraft.class_2338.class, net.minecraft.class_2338.class, String.class).newInstance(sbOrigin, HOUSE ? sbOrigin.method_10069(10, 10, 10) : sbOrigin.method_10069(6, 9, 6), "main");
                as.getMethod("addSubRegionBox", boxC, boolean.class).invoke(area, box, false);
                as.getMethod("setName", String.class).invoke(area, "sbtest");
                as.getMethod("setExplicitOrigin", net.minecraft.class_2338.class).invoke(area, sbOrigin);
                Class<?> info = Class.forName("fi.dy.masa.litematica.schematic.LitematicaSchematic$SchematicSaveInfo");
                Object si = info.getConstructor(boolean.class, boolean.class).newInstance(false, false);
                Class<?> isc = Class.forName("fi.dy.masa.malilib.interfaces.IStringConsumer");
                Object sink = java.lang.reflect.Proxy.newProxyInstance(isc.getClassLoader(), new Class<?>[]{isc}, (o, m, a) -> null);
                Class<?> ls = Class.forName("fi.dy.masa.litematica.schematic.LitematicaSchematic");
                sbSchematic = ls.getMethod("createFromWorld", net.minecraft.class_1937.class, as, info, String.class, isc).invoke(null, mc.field_1687, area, si, "test", sink);
                System.out.println("CARTTEST SB schematic captured " + sbSchematic);
            } catch (Throwable t) {
                System.out.println("CARTTEST SB capture failed " + t);
            }
        }
        if (clock == 180) {
            cmd("fill " + (bx + 4) + " -60 " + (bz + 4) + " " + (bx + 14) + " -49 " + (bz + 14) + " air");
            cmd("kill @e[type=item]");
        }
        if (clock == 200 && sbSchematic != null) {
            try {
                Class<?> plc = Class.forName("fi.dy.masa.litematica.schematic.placement.SchematicPlacement");
                Object pl = plc.getMethod("createFor", sbSchematic.getClass(), net.minecraft.class_2338.class, String.class, boolean.class, boolean.class).invoke(null, sbSchematic, sbOrigin, "sbtest", true, true);
                Object mgr = Class.forName("fi.dy.masa.litematica.data.DataManager").getMethod("getSchematicPlacementManager").invoke(null);
                mgr.getClass().getMethod("addSchematicPlacement", plc, boolean.class).invoke(mgr, pl, false);
                mgr.getClass().getMethod("setSelectedSchematicPlacement", plc).invoke(mgr, pl);
                System.out.println("CARTTEST SB placement loaded at " + sbOrigin.method_23854() + " box=" + java.util.Arrays.toString(SbLitematica.box(pl)) + " total=" + SbLitematica.totalBlocks(pl));
            } catch (Throwable t) {
                System.out.println("CARTTEST SB load failed " + t);
            }
        }
        if (clock == 260) {
            // materials: everything in the inventory except the most used block, which waits in a marked chest
            Object pl = SbLitematica.placement(p.method_23317(), p.method_23318(), p.method_23321());
            int[] b = pl == null ? null : SbLitematica.box(pl);
            net.minecraft.class_1937 sw = SbLitematica.world();
            java.util.Map<net.minecraft.class_1792, Integer> need = new java.util.LinkedHashMap<>();
            if (b != null && sw != null) for (int x = b[0]; x <= b[3]; x++) for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) {
                net.minecraft.class_2680 st = sw.method_8320(new net.minecraft.class_2338(x, y, z));
                if (st.method_26215() || SbWorld.secondaryPart(st)) continue;
                String bid = SbFix.id(st.method_26204());
                if (bid.equals("farmland")) { need.merge(SchematicBuilderModule.itemById("dirt"), 1, Integer::sum); continue; }
                if (bid.startsWith("stripped_")) { need.merge(SchematicBuilderModule.itemById(bid.substring(9)), 1, Integer::sum); continue; }
                net.minecraft.class_1792 it = st.method_26204().method_8389();
                if (it instanceof net.minecraft.class_1747) need.merge(it, 1, Integer::sum);
            }
            net.minecraft.class_1792 most = null;
            for (var e : need.entrySet()) if (most == null || e.getValue() > need.get(most)) most = e.getKey();
            StringBuilder sb2 = new StringBuilder();
            for (var e : need.entrySet()) {
                String id = net.minecraft.class_7923.field_41178.method_10221(e.getKey()).toString();
                sb2.append(id).append('=').append(e.getValue()).append(' ');
                // the logs only come packed in a shulker box: it has to set it down, take them out and pick it up again
                if (id.equals("minecraft:oak_log")) cmd("give @s shulker_box[container=[{slot:0,item:{id:\"minecraft:oak_log\",count:" + (e.getValue() + 2) + "}}]]");
                else if (e.getKey() != most) cmd("give @s " + id + " " + (e.getValue() + 2));
            }
            cmd("give @s cobblestone 10");
            // only an empty bucket: it has to fill it at the little pool next to the build
            cmd("give @s bucket 1");
            cmd("setblock " + (bx - 2) + " -61 " + (bz + 6) + " water");
            cmd("setblock " + (bx - 2) + " -61 " + (bz + 7) + " water");
            cmd("give @s bread 8");
            cmd("give @s diamond_pickaxe");
            cmd("give @s diamond_shovel");
            cmd("give @s diamond_axe");
            cmd("give @s diamond_hoe");
            cmd("give @s diamond_sword");
            cmd("give @s torch 16");
            sbChest = new net.minecraft.class_2338(bx - 3, -60, bz);
            cmd("setblock " + sbChest.method_10263() + " -60 " + sbChest.method_10260() + " chest");
            if (most != null) {
                String id = net.minecraft.class_7923.field_41178.method_10221(most).toString();
                int left = need.get(most) + 2, slot = 0;
                while (left > 0 && slot < 20) { int n = Math.min(64, left); cmd("item replace block " + sbChest.method_10263() + " -60 " + sbChest.method_10260() + " container." + slot++ + " with " + id + " " + n); left -= n; }
            }
            cmd("item replace block " + sbChest.method_10263() + " -60 " + sbChest.method_10260() + " container.25 with cobblestone 64");
            cmd("item replace block " + sbChest.method_10263() + " -60 " + sbChest.method_10260() + " container.26 with cobblestone 64");
            System.out.println("CARTTEST SB materials " + sb2 + "| in chest: " + (most == null ? "-" : net.minecraft.class_7923.field_41178.method_10221(most)));
        }
        if (clock == 300 && sb != null && !sb.isEnabled()) sb.setEnabled(true);
        if (clock == 302 && sb != null) { sb.testMarkStorage(sbChest); sb.testLightUp(); }
        // the pause menu (made non-pausing like on a server) open for the first minute (chest trip included): it must keep building
        if (clock == 340) {
            sbMenuDone = SchematicBuilderModule.progress() == null ? 0 : SchematicBuilderModule.progress().done();
            mc.method_1507(new net.minecraft.class_433(true) {
                @Override
                public boolean method_25421() { return false; }

                @Override
                public void method_25432() {
                    super.method_25432();
                    System.out.println("CARTTEST SB menu removed by:");
                    for (StackTraceElement e : Thread.currentThread().getStackTrace()) System.out.println("CARTTEST SB   at " + e);
                }
            });
            System.out.println("CARTTEST SB menu opened done=" + sbMenuDone);
        }
        if (clock > 340 && clock < 300 + 20 * 60 && clock % 20 == 0) {
            String sn = mc.field_1755 == null ? "none" : mc.field_1755 instanceof net.minecraft.class_433 ? "pause" : mc.field_1755.getClass().getSimpleName();
            if (clock % 100 == 0) System.out.println("CARTTEST SB menu screen=" + sn);
        }
        // get hungry mid-build: it has to stop, eat and go on
        if (clock == 300 + 20 * 70) { cmd("difficulty easy"); cmd("effect clear @s saturation"); cmd("effect give @s hunger 8 250 true"); }
        if (clock == 300 + 20 * 110) { cmd("effect give @s saturation infinite 0 true"); cmd("difficulty peaceful"); }
        // a zombie walks up mid-build: it has to fight it off
        if (clock == 300 + 20 * 130) { cmd("difficulty easy"); cmd("summon zombie ~3 ~ ~ {PersistenceRequired:1b}"); System.out.println("CARTTEST SB zombie summoned"); }
        if (clock == 300 + 20 * 150) {
            int z = mc.field_1687.method_8390(net.minecraft.class_1309.class, p.method_5829().method_1014(30), e -> BaseFinder.entityId(e).equals("zombie") && e.method_5805()).size();
            System.out.println("CARTTEST SB zombies alive after 20s: " + z);
            cmd("difficulty peaceful");
        }
        if (clock == 300 + 20 * 60) {
            int d = SchematicBuilderModule.progress() == null ? 0 : SchematicBuilderModule.progress().done();
            System.out.println("CARTTEST SB menu closed placedWhileOpen=" + (d - sbMenuDone) + " screen=" + (mc.field_1755 == null ? "none" : mc.field_1755.getClass().getSimpleName()));
            mc.method_1507(null);
        }
        if (clock > 300 && sb != null && clock % 100 == 0) {
            SchematicBuilderModule.Progress pr = SchematicBuilderModule.progress();
            System.out.println("CARTTEST SB t=" + (clock - 300) / 20 + "s fps=" + mc.method_47599() + " " + (pr == null ? "-" : String.format(java.util.Locale.ROOT, "%d/%d %.1f%% eta=[%s] state=[%s]", pr.done(), pr.total(), pr.percent(), pr.eta(), pr.state()))
                    + " | " + sb.testStatus() + " pos=" + p.method_24515().method_23854() + " hp=" + p.method_6032() + " food=" + p.method_7344().method_7586());
            int pct = pr == null ? 0 : (int) pr.percent();
            if ((clock - 300) % 2000 == 0 || pct >= 100 && sbLastPct < 100) System.out.println("CARTTEST SB time" + sb.testTimes());
            if (clock == 700 || clock == 1500 || clock == 2600 || pct >= 100 && sbLastPct < 100) shot(mc, "sb_" + (clock - 300) / 20);
            sbLastPct = pct;
            if (pr != null && pr.state().startsWith("Finished") || clock > 300 + 20 * (HOUSE ? 1200 : 540)) {
                shot(mc, "sb_end");
                // every block of the schematic: is it really what was wanted (states included)?
                Object plc = SbLitematica.placement(p.method_23317(), p.method_23318(), p.method_23321());
                int[] bb = plc == null ? null : SbLitematica.box(plc);
                net.minecraft.class_1937 sw = SbLitematica.world();
                int bad = 0, all = 0;
                if (bb != null && sw != null) for (int x = bb[0]; x <= bb[3]; x++) for (int y = bb[1]; y <= bb[4]; y++) for (int z = bb[2]; z <= bb[5]; z++) {
                    net.minecraft.class_2338 q = new net.minecraft.class_2338(x, y, z);
                    net.minecraft.class_2680 want = sw.method_8320(q), have = mc.field_1687.method_8320(q);
                    if (want.method_26215()) continue;
                    all++;
                    // rails: the track must also run the right way (the builder doesn't set it, the neighbours do)
                    boolean railOk = true;
                    for (var prop : want.method_28501()) {
                        if (!prop.method_11899().equals("shape") || !have.method_28498(prop)) continue;
                        if (!want.method_11654(prop).equals(have.method_11654(prop))) railOk = false;
                    }
                    if (railOk && SbWorld.matches(want, have) || want.method_26204() == net.minecraft.class_2246.field_10382 && have.method_26204() == want.method_26204()) continue;
                    bad++;
                    System.out.println("CARTTEST SB check BAD " + q.method_23854() + " want " + want + " have " + have);
                }
                System.out.println("CARTTEST SB check " + (all - bad) + "/" + all + " exact");
                System.out.println("CARTTEST SB time" + sb.testTimes());
                int boxes = 0;
                for (int i = 0; i < 36; i++) if (p.method_31548().method_5438(i).method_7909() == net.minecraft.class_1802.field_8545) boxes++;
                System.out.println("CARTTEST SB shulker boxes in inventory at the end: " + boxes);
                int torches = 0;
                if (bb != null) for (int x = bb[0] - 8; x <= bb[3] + 8; x++) for (int z = bb[2] - 8; z <= bb[5] + 8; z++) for (int y = bb[1] - 3; y <= bb[1] + 2; y++) {
                    if (x >= bb[0] && x <= bb[3] && z >= bb[2] && z <= bb[5]) continue;
                    if (mc.field_1687.method_8320(new net.minecraft.class_2338(x, y, z)).method_26204() == net.minecraft.class_2246.field_10336) torches++;
                }
                System.out.println("CARTTEST SB torches around the build: " + torches);
                SbAcTest.report();
                System.out.println("CARTTEST DONE ok=" + (pr != null && pr.state().startsWith("Finished") ? 1 : 0) + "/1");
                sb.setEnabled(false);
                mc.method_1592();
                phase = 99;
            }
        }
    }

    private static int ncX;
    private static int sbMenuDone;

    /** -Dhook.carttest.only=newchunks: fly into never-generated land (should be red), then back home (green). */
    private static void newChunks(class_310 mc, net.minecraft.class_746 p) {
        BaseFinderModules.NewChunks nc = (BaseFinderModules.NewChunks) hook.Hook.INSTANCE.getModuleManager().getModuleByClass(BaseFinderModules.NewChunks.class);
        if (clock == 100) {
            cmd("gamemode spectator");
            cmd("time set noon");
            cmd("weather clear");
            if (nc != null && !nc.isEnabled()) nc.setEnabled(true);
            ncX = 200_000 + (int) (System.currentTimeMillis() % 500_000L);
            cmd("tp @s " + ncX + " -25 0 0 35");
        }
        // the test world is superflat (no natural liquid): pour water in 8 chunks of the just-generated land
        if (clock == 200) for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) if (i != 0 || j != 0)
            cmd("setblock " + (ncX + i * 64 + 8) + " -60 " + (j * 64 + 8) + " water");
        if (clock == 700) { ncReport(mc, nc, "fresh"); shot(mc, "nc_fresh"); }
        if (clock == 710) cmd("tp @s 0 -25 0 0 35");
        if (clock == 1300) { ncReport(mc, nc, "home"); shot(mc, "nc_home"); }
        if (clock == 1310) cmd("tp @s " + ncX + " -25 0 0 35");
        if (clock == 1900) { ncReport(mc, nc, "revisit"); shot(mc, "nc_revisit"); }
        if (clock == 1920) { System.out.println("CARTTEST DONE ok=1/1"); mc.method_1592(); phase = 99; }
    }

    private static void ncReport(class_310 mc, BaseFinderModules.NewChunks nc, String tag) {
        int pcx = (int) Math.floor(mc.field_1724.method_23317()) >> 4, pcz = (int) Math.floor(mc.field_1724.method_23321()) >> 4;
        int n = 0, o = 0, u = 0;
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
            Boolean b = nc.stateOf(pcx + x, pcz + z);
            if (b == null) u++; else if (b) n++; else o++;
        }
        System.out.println("CARTTEST NC " + tag + " near(17x17): new=" + n + " old=" + o + " unknown=" + u + " | total new=" + nc.count(true) + " old=" + nc.count(false));
    }

    private static java.util.Map<String, float[]> hudSnap = new java.util.HashMap<>();

    private static java.util.Map<String, float[]> hudBounds() {
        java.util.Map<String, float[]> m = new java.util.LinkedHashMap<>();
        for (HudLayoutEditor.HudSection s : HudLayoutEditor.HudSection.values()) {
            float[] b = HudModule.instance.editor().boundsOf(s);
            if (b != null) m.put(s.name(), b.clone());
        }
        return m;
    }

    private static void report(class_310 mc, String tag) {
        StringBuilder sb = new StringBuilder("CARTTEST HUD " + tag + " gui=" + mc.method_22683().method_4486() + "x" + mc.method_22683().method_4502());
        for (VanillaHud.Part part : VanillaHud.Part.values()) {
            float[] r = VanillaHud.rect(part);
            sb.append(" | ").append(part.name()).append(r == null ? "=null" : String.format(java.util.Locale.ROOT, "=%.0f,%.0f %.0fx%.0f%s", r[0], r[1], r[2], r[3], VanillaHud.preview(part) ? " preview" : ""));
        }
        com.spotifyclient.hud.Draggable bar = com.spotifyclient.hud.DragSystem.get().byId("lyricsbar");
        if (bar != null) sb.append(String.format(java.util.Locale.ROOT, " | lyricsbar center=%.1f screenCenter=%.1f w=%.1f",
                bar.drag().targetX() + bar.width() / 2.0f, com.spotifyclient.hud.HudSpace.width() / 2.0f, bar.width()));
        System.out.println(sb);
    }

    static void shot(class_310 mc, String name) {
        System.out.println("CARTTEST FOG shot " + name + " medium=" + mc.field_1773.method_19418().method_19334());
        net.minecraft.class_318.method_22690(mc.field_1697, name + ".png", mc.method_1522(), 1, msg -> {});
    }

    private static String refList(long seed) {
        StringBuilder sb = new StringBuilder();
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) if (SlimeChunkModule.isSlimeChunk(seed, x, z)) sb.append(x).append(',').append(z).append(' ');
        return sb.toString();
    }

    // ------------------------------------------------------------------ seed cracker
    private static final java.util.List<int[]> SC_FOUND = new java.util.concurrent.CopyOnWriteArrayList<>(); // type index, chunk x, chunk z
    private static volatile boolean scLocated;
    private static int scVisit, scNext, scEndAt = -1, scAddedAt = -1, scPhase2 = -1;
    private static final String[] SC_SETS = {"desert_pyramids", "jungle_temples", "swamp_huts", "villages", "pillager_outposts", "ocean_monuments", "shipwrecks", "igloos", "ruined_portals"};
    private static final String[] SC_IDS = {"desert_pyramid", "jungle_temple", "swamp_hut", "village", "outpost", "monument", "shipwreck", "igloo", "ruined_portal"};
    private static final String[] SC_PLACE = {"desert_pyramid", "jungle_pyramid", "swamp_hut", "", "", "monument", "shipwreck", "igloo", "ruined_portal"};
    private static final int[] SC_VISIT = {0, 1, 2, 6, 7, 8};
    private static int scAuto;
    private static volatile String scDirect;

    /**
     * -Dhook.carttest.only=seedcracker: the test world is flat, so the chunks where this seed puts temples / huts /
     * villages... are taken from the game's own placement code, three temples are built there with /place structure and
     * must be found by the client on its own, the End pillars are read, then the rest is added and the crack must give the
     * server's own seed. A second crack with temples only (no pillars) runs straight after.
     */
    private static void seedcracker(class_310 mc, net.minecraft.class_746 p) {
        var server = mc.method_1576();
        if (clock == 100) {
            cmd("gamemode spectator");
            cmd("time set day");
            hook.module.Module m = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(SeedCrackerModule.class);
            if (m != null && !m.isEnabled()) m.setEnabled(true);
            server.execute(() -> {
                var level = server.method_30002();
                long seed = level.method_8412();
                net.minecraft.class_2378<net.minecraft.class_7059> sets = level.method_30349().method_30530(net.minecraft.class_7924.field_41248);
                for (int ti = 0; ti < SC_SETS.length; ti++) {
                    var pl = (net.minecraft.class_6872) sets.method_63535(net.minecraft.class_2960.method_60656(SC_SETS[ti])).comp_511();
                    int sp = pl.method_41632();
                    for (int rx = -1; rx <= 1; rx++) {
                        for (int rz = -1; rz <= 1; rz++) {
                            var c = pl.method_40169(seed, rx * sp, rz * sp);
                            if (ti == 4 && !pl.method_56575(c.field_9181, c.field_9180, seed)) continue;
                            SC_FOUND.add(new int[]{ti, c.field_9181, c.field_9180});
                        }
                    }
                }
                System.out.println("CARTTEST SEED placement chunks " + SC_FOUND.size());
                scLocated = true;
            });
        }
        if (clock == 110) {
            long seed = server.method_30002().method_8412();
            long h = SeedCracker.hashSeed(SeedCracker.sha(), seed);
            SeedCracker.debugTruth = seed;
            StructureMatcher.debug = true;
            System.out.println("CARTTEST SEED real seed=" + seed + " myHash=" + h + " fast=" + SeedCracker.hashFast(seed, new int[64]) + " guava=" + com.google.common.hash.Hashing.sha256().hashLong(seed).asLong() + " module " + SeedCrackerModule.testState());
        }
        // build one of each temple kind at its real chunk and let the client find it
        if (scLocated && scVisit < SC_VISIT.length && clock >= scNext && clock > 120) {
            int[] f = null;
            for (int[] g : SC_FOUND) if (g[0] == SC_VISIT[scVisit]) { f = g; break; }
            int x = f[1] * 16 + 8, z = f[2] * 16 + 8;
            cmd("tp @s " + x + " 0 " + z);
            System.out.println("CARTTEST SEED visiting " + SC_IDS[f[0]] + " chunk " + f[1] + " " + f[2]);
            final int[] ff = f;
            scNext = clock + 260;
            scVisit++;
            new Thread(() -> {
                try { Thread.sleep(3000); } catch (InterruptedException ignored) { }
                mc.execute(() -> { cmd("place structure minecraft:" + SC_PLACE[ff[0]] + " " + x + " -60 " + z); SeedCrackerModule.testRescan(); });
                try { Thread.sleep(5000); } catch (InterruptedException ignored) { }
                mc.execute(SeedCrackerModule::testRescan);
            }).start();
        }
        if (scVisit == SC_VISIT.length && clock >= scNext && scEndAt < 0) {
            System.out.println("CARTTEST SEED after visits: auto found " + SeedCrackerModule.testObs());
            int good = 0;
            for (int vi : SC_VISIT) {
                int[] f = null;
                for (int[] g : SC_FOUND) if (g[0] == vi) { f = g; break; }
                boolean hit = false, wrong = false;
                for (SeedCracker.Obs o : SeedCrackerModule.testObs()) {
                    if (!o.type.id().equals(SC_IDS[vi])) continue;
                    if (o.cx == f[1] && o.cz == f[2]) hit = true;
                    // anything else of this kind must be a real placement chunk too (stale temples of older tests are dropped below)
                    else if (vi >= 5 && SC_FOUND.stream().noneMatch(g -> g[0] == vi && g[1] == o.cx && g[2] == o.cz)) {
                        // the basefinder test placed one of each by hand at fixed spots: finding those exactly is right too
                        boolean other = false;
                        for (String[] st : STRUCTS) if (st[0].equals(SC_IDS[vi]) && (Integer.parseInt(st[1]) >> 4) == o.cx && (Integer.parseInt(st[2]) >> 4) == o.cz) other = true;
                        if (!other) wrong = true;
                        else System.out.println("CARTTEST SEED AUTO " + SC_IDS[vi] + " also found the basefinder one exactly at chunk " + o.cx + " " + o.cz);
                    }
                }
                if (hit && !wrong) good++;
                System.out.println("CARTTEST SEED AUTO " + SC_IDS[vi] + " " + (hit ? "OK" : "MISS") + (wrong ? " +WRONG" : "") + " at chunk " + f[1] + " " + f[2]);
            }
            scAuto = good;
            // the flat test world also holds temples an older test built anywhere: those fit no seed, drop them
            SeedCrackerModule.testRetain(o -> SC_FOUND.stream().anyMatch(f -> SC_IDS[f[0]].equals(o.type.id()) && f[1] == o.cx && f[2] == o.cz));
            System.out.println("CARTTEST SEED kept " + SeedCrackerModule.testObs());
            cmd("execute in minecraft:the_end run tp @s 0 120 0");
            scEndAt = clock;
        }
        if (scEndAt > 0 && clock == scEndAt + 300) {
            System.out.println("CARTTEST SEED in the end: " + SeedCrackerModule.testState());
            int[] last = null;
            for (int[] g : SC_FOUND) if (g[0] == 2) { last = g; break; }
            cmd("execute in minecraft:overworld run tp @s " + (last[1] * 16 + 8) + " 0 " + (last[2] * 16 + 8));
        }
        if (scEndAt > 0 && clock == scEndAt + 360) {
            // the rest by hand, like ".seed add" would: two of each temple kind, two villages a chunk off (radius 1), an outpost, a monument
            int[] per = new int[SC_SETS.length];
            for (int[] f : SC_FOUND) {
                int lim = f[0] <= 3 ? 2 : f[0] <= 5 ? 1 : 0;
                if (per[f[0]]++ >= lim) continue;
                int off = f[0] == 3 ? 1 : 0;
                SeedCrackerModule.testAdd(new SeedCracker.Obs(SeedCracker.TYPES.get(SC_IDS[f[0]]), f[1] + off, f[2] - off, f[0] >= 3 ? 1 : 0, false));
            }
            SeedCrackerModule.testRetain(o -> SC_FOUND.stream().anyMatch(f -> SC_IDS[f[0]].equals(o.type.id()) && Math.abs(f[1] - o.cx) <= 1 && Math.abs(f[2] - o.cz) <= 1));
            scAddedAt = clock;
            System.out.println("CARTTEST SEED all added: " + SeedCrackerModule.testState());
        }
        if (scAddedAt > 0 && scPhase2 < 0 && (clock - scAddedAt) % 100 == 0) {
            Long got = SeedCrackerModule.crackedSeed();
            long real = server.method_30002().method_8412();
            System.out.println("CARTTEST SEED t+" + (clock - scAddedAt) / 20 + "s " + SeedCrackerModule.testState());
            if (got != null || clock - scAddedAt > 20 * 240) {
                System.out.println("CARTTEST SEED RESULT1 " + (got != null && got == real ? "OK" : "FAIL") + " cracked=" + got + " real=" + real);
                scPhase2 = clock;
                // second: five temples only, no pillars (the low-20-bit path), straight on the math
                java.util.List<SeedCracker.Obs> five = new java.util.ArrayList<>();
                int[] per2 = new int[3];
                for (int[] f : SC_FOUND) if (f[0] <= 2 && five.size() < 8 && per2[f[0]]++ < 3) five.add(new SeedCracker.Obs(SeedCracker.TYPES.get(SC_IDS[f[0]]), f[1], f[2], 0, false));
                long h = SeedCracker.hashSeed(SeedCracker.sha(), real);
                new Thread(() -> {
                    long t0 = System.currentTimeMillis();
                    SeedCracker.Result r = new SeedCracker.Result();
                    SeedCracker.run(five, null, h, Math.max(1, Runtime.getRuntime().availableProcessors() - 1), r, new java.util.concurrent.atomic.AtomicBoolean(), s -> System.out.println("CARTTEST SEED direct: " + s));
                    scDirect = (r.seed != null && r.seed == real ? "OK" : "FAIL") + " seed=" + r.seed + " err=" + r.error + " in " + (System.currentTimeMillis() - t0) + " ms, ready said " + SeedCracker.ready(five, null, h);
                }).start();
            }
        }
        if (scPhase2 > 0 && (scDirect != null || clock - scPhase2 > 20 * 240)) {
            Long got = SeedCrackerModule.crackedSeed();
            long real = server.method_30002().method_8412();
            boolean ok1 = got != null && got == real, ok2 = scDirect != null && scDirect.startsWith("OK");
            System.out.println("CARTTEST SEED RESULT2 " + scDirect);
            System.out.println("CARTTEST DONE ok=" + ((ok1 ? 1 : 0) + (ok2 ? 1 : 0) + (scAuto == SC_VISIT.length ? 1 : 0)) + "/3 auto=" + scAuto + "/" + SC_VISIT.length);
            mc.method_1592();
            phase = 99;
        }
    }

    public static void cmd(String c) {
        class_310 mc = class_310.method_1551();
        if (mc.method_1562() != null) mc.method_1562().method_45730(c);
    }

    /** -Dhook.carttest.only=settingsdump: writes every module and setting (with description) to settings-dump.txt. */
    private static void settingsDump(net.minecraft.class_310 mc) {
        StringBuilder sb = new StringBuilder();
        for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) {
            sb.append("## ").append(m.getName()).append(" | ").append(m.getDescription()).append((char) 10);
            for (Object o : m.getSettings()) {
                hook.module.setting.Setting st = (hook.module.setting.Setting) o;
                sb.append(hook.module.setting.SettingVisibility.visible(st) ? "  + " : "  - ")
                  .append(st.getName()).append(" [").append(st.getClass().getSimpleName().replace("Setting", "")).append("] : ")
                  .append(st.getDescription()).append((char) 10);
            }
        }
        try { java.nio.file.Files.writeString(java.nio.file.Path.of("settings-dump.txt"), sb); } catch (Exception e) { e.printStackTrace(); }
        System.out.println("CARTTEST DONE settingsdump");
        mc.method_1592();
        phase = 99;
    }

    private static net.minecraft.class_745 friendFake;

    /** -Dhook.carttest.only=friends: friends list, middle click, Trigger Bot / Never Hit, Auto Web, the friends page. */
    private static void friends(class_310 mc, net.minecraft.class_746 p) {
        hook.module.Module tb = null, web = null;
        for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) {
            if (m instanceof TriggerBotModule) tb = m;
            if (m instanceof AutoWebModule) web = m;
        }
        if (clock == 100) {
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (m.isEnabled() && !(m instanceof hook.module.modules.client.Hook)) m.setEnabled(false);
            cmd("gamemode survival");
            cmd("fill -6 149 -6 6 149 10 stone");
            cmd("fill -6 150 -6 6 154 10 air");
            cmd("tp @s 0.5 150 0.5 0 10");
            cmd("clear @s");
            cmd("item replace entity @s hotbar.0 with diamond_sword");
            cmd("item replace entity @s hotbar.1 with cobweb 16");
            for (hook.manager.Friends.Friend x : hook.manager.Friends.all()) hook.manager.Friends.remove(x.name());
        }
        if (clock == 130) {
            friendFake = new net.minecraft.class_745(mc.field_1687, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "EspTest"));
            friendFake.method_5808(0.5, 150.0, 3.0, 180.0f, 0.0f);
            mc.field_1687.method_53875(friendFake);
            p.method_31548().method_61496(0);
        }
        if (clock == 140 || clock == 145) {
            System.out.println("CARTTEST FRIENDS aimed=" + mc.field_1692);
            hook.manager.EventManager.b(new hook.event.events.MouseButtonEvent(2, 0L, 1));
            System.out.println("CARTTEST FRIENDS middle click -> friend=" + hook.manager.Friends.is(friendFake) + " (want " + (clock == 140) + ")");
        }
        if (clock == 150) hook.manager.Friends.add("EspTest", null);
        if (clock == 151) {
            System.out.println("CARTTEST FRIENDS add own name: " + hook.manager.Friends.add(mc.method_1548().method_1676(), null) + " | bad: " + hook.manager.Friends.add("a b", null) + " | twice: " + hook.manager.Friends.add("esptest", null));
            tb.setEnabled(true);
        }
        if (clock == 175) {
            System.out.println("CARTTEST FRIENDS triggerbot friend: charge=" + p.method_7261(0.5f) + " (want 1.0, no hit)");
            hook.manager.Friends.remove("EspTest");
        }
        if (clock >= 176 && clock <= 180) System.out.println("CARTTEST FRIENDS triggerbot enemy: charge=" + p.method_7261(0.5f) + " (want a drop)");
        if (clock == 181) tb.setEnabled(false);
        if (clock == 190) {
            hook.manager.Friends.add("EspTest", null);
            web.setEnabled(true);
            webKey(mc);
        }
        if (clock == 196) {
            System.out.println("CARTTEST WEB friend: webs=" + webs(mc) + " (want 0) slot=" + p.method_31548().method_67532());
            hook.manager.Friends.remove("EspTest");
            p.method_31548().method_61496(0);
            webKey(mc);
        }
        if (clock == 206) {
            System.out.println("CARTTEST WEB enemy: webs=" + webs(mc) + " (want 1 at 0 150 3 or 2) slot=" + p.method_31548().method_67532() + " (want 0)");
            cmd("fill -6 150 -6 6 154 10 air");
            friendFake.method_5808(0.5, 151.1, 3.0, 180.0f, 0.0f);
        }
        if (clock == 215) webKey(mc);
        if (clock == 222) {
            System.out.println("CARTTEST WEB jumping enemy: webs=" + webs(mc) + " (want y=150)");
            cmd("fill -6 150 -6 6 154 10 air");
            friendFake.method_5808(0.5, 154.0, 3.0, 180.0f, 0.0f);
        }
        if (clock == 230) webKey(mc);
        if (clock == 237) System.out.println("CARTTEST WEB high in the air: webs=" + webs(mc) + " (want none) " + p.method_31548().method_67532());
        if (clock == 238) {
            p.method_31548().method_61496(0);
            friendFake.method_5808(-1.6, 150.0, 3.0, 180.0f, 0.0f);
        }
        if (clock > 238 && clock < 252) {
            friendFake.field_6014 = friendFake.method_23317();
            friendFake.method_5814(friendFake.method_23317() + 0.25, 150.0, 3.0);
        }
        if (clock == 246) {
            System.out.println("CARTTEST WEB runner pressed at x=" + friendFake.method_23317());
            webKey(mc);
        }
        if (clock == 252) {
            System.out.println("CARTTEST WEB runner: webs=" + webs(mc) + " (want x=1, ahead of the press spot) slot=" + p.method_31548().method_67532() + " (want 0)");
            for (int i = 0; i < 14; i++) hook.manager.Friends.add("Buddy_" + i, null);
            HookClickGuiScreen g = new HookClickGuiScreen();
            mc.method_1507(g);
        }
        if (clock == 268 && mc.field_1755 instanceof HookClickGuiScreen g) g.testPage(hook.Hook.INSTANCE.getModuleManager().getModuleByClass(hook.module.modules.client.Hook.class));
        if (clock == 270 && mc.field_1755 instanceof HookClickGuiScreen g) g.testPageScroll();
        if (clock == 290) shot(mc, "fr_settings");
        if (clock == 292 && mc.field_1755 instanceof HookClickGuiScreen g) g.openFriends();
        if (clock == 320) shot(mc, "fr_page");
        if (clock == 325) {
            for (hook.manager.Friends.Friend x : hook.manager.Friends.all()) hook.manager.Friends.remove(x.name());
            System.out.println("CARTTEST DONE friends");
            mc.method_1592();
            phase = 99;
        }
    }

    private static void webKey(class_310 mc) {
        net.minecraft.class_304.method_1420(net.minecraft.class_3675.method_15981(mc.field_1690.field_1852[1].method_1428()));
    }

    private static String webs(class_310 mc) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (net.minecraft.class_2338 b : net.minecraft.class_2338.method_10097(new net.minecraft.class_2338(-6, 150, -6), new net.minecraft.class_2338(6, 157, 10))) {
            if (!mc.field_1687.method_8320(b).method_27852(net.minecraft.class_2246.field_10343)) continue;
            n++;
            sb.append(" ").append(b.method_23854());
        }
        return n + sb.toString();
    }

    /** -Dhook.carttest.only=aim: Aim Assist - pulls onto an enemy, leaves friends / far / behind walls alone, lets go. */
    private static void aim(class_310 mc, net.minecraft.class_746 p) {
        hook.module.Module aa = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(AimAssistModule.class);
        if (clock == 100) {
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (m.isEnabled() && !(m instanceof hook.module.modules.client.Hook)) m.setEnabled(false);
            cmd("gamemode survival");
            cmd("fill -6 149 -6 6 149 10 stone");
            cmd("fill -6 150 -6 6 154 10 air");
            cmd("tp @s 0.5 150 0.5 25 -20");
            cmd("clear @s");
            cmd("item replace entity @s hotbar.0 with diamond_sword");
            p.method_31548().method_61496(0);
        }
        if (clock == 130) {
            friendFake = new net.minecraft.class_745(mc.field_1687, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "EspTest"));
            friendFake.method_5808(0.5, 150.0, 3.5, 180.0f, 0.0f);
            mc.field_1687.method_53875(friendFake);
            hook.manager.Friends.add("EspTest", null);
            aa.setEnabled(true);
        }
        if (clock == 160) {
            System.out.println("CARTTEST AIM friend: yaw=" + p.method_36454() + " pitch=" + p.method_36455() + " (want 25 -20)");
            hook.manager.Friends.remove("EspTest");
        }
        if (clock > 160 && clock <= 200 && clock % 4 == 0) System.out.println("CARTTEST AIM enemy t=" + (clock - 160) + " yaw=" + p.method_36454() + " pitch=" + p.method_36455() + " on=" + mc.field_1692);
        if (clock == 200) { p.method_36456(-3.0f); p.method_36457(5.0f); }
        if (clock == 215) System.out.println("CARTTEST AIM on hitbox: yaw=" + p.method_36454() + " pitch=" + p.method_36455() + " (want -3 5, free)");
        if (clock >= 216 && clock < 226) p.method_5872(4.0 / 0.15, 0.0);
        if (clock == 226) System.out.println("CARTTEST AIM dragged 40 degrees away: yaw=" + p.method_36454() + " (want about 37)");
        if (clock == 226) { cmd("fill -3 150 2 3 153 2 stone"); p.method_36456(25.0f); }
        if (clock == 228) p.method_36456(25.0f);
        if (clock == 250) {
            System.out.println("CARTTEST AIM behind wall: yaw=" + p.method_36454() + " (want 25)");
            cmd("fill -3 150 2 3 153 2 air");
            friendFake.method_5808(0.5, 150.0, 8.5, 180.0f, 0.0f);
        }
        if (clock == 256) p.method_36456(25.0f);
        if (clock == 280) {
            System.out.println("CARTTEST AIM too far: yaw=" + p.method_36454() + " (want 25)");
            System.out.println("CARTTEST DONE aim");
            mc.method_1592();
            phase = 99;
        }
    }

    /** -Dhook.carttest.only=badge: HK icon on a name tag (a fake player with your own UUID) and in the tab list. */
    private static void badge(class_310 mc, net.minecraft.class_746 p) {
        if (clock == 100) {
            cmd("time set day");
            cmd("tp @s 0.5 150 0.5 0 0");
            cmd("fill -4 149 -4 4 149 8 stone");
            cmd("fill -4 150 -4 4 154 8 air");
        }
        if (clock == 120) {
            friendFake = new net.minecraft.class_745(mc.field_1687, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "BadgeTest"));
            hook.manager.HookUsers.testCharacter(friendFake.method_5667(), "tung_sahur");
            friendFake.method_5808(0.5, 150.0, 3.5, 180.0f, 0.0f);
            mc.field_1687.method_53875(friendFake);
        }
        if (clock == 150) shot(mc, "badge_tag");
        if (clock == 154) mc.field_1690.method_31043(net.minecraft.class_5498.field_26666);
        if (clock == 166) shot(mc, "badge_self");
        if (clock == 167) mc.field_1690.field_1907.method_23481(true);
        if (clock == 170) { shot(mc, "badge_tab"); mc.field_1690.field_1907.method_23481(false); }
        if (clock == 152 && mc.method_1562() != null) {
            net.minecraft.class_640 me = mc.method_1562().method_2871(p.method_5667());
            String tab = me == null ? "none" : mc.field_1705.method_1750().method_1918(me).getString();
            System.out.println("CARTTEST BADGE tab name starts with icon=" + tab.startsWith("") + " text=" + tab.replace("", "[HK]"));
        }
        if (clock == 176) {
            System.out.println("CARTTEST DONE badge uses=" + hook.manager.HookUsers.uses(p.method_5667()));
            mc.method_1592();
            phase = 99;
        }
    }

    private static CharacterPickerScreen pickerScreen;

    /** -Dhook.carttest.only=picker: the character picker with a few characters chosen, then wearing one. */
    private static void picker(class_310 mc, net.minecraft.class_746 p) {
        Character3dModule cm = (Character3dModule) hook.Hook.INSTANCE.getModuleManager().getModuleByClass(Character3dModule.class);
        if (clock == 100) {
            cmd("time set day");
            cmd("tp @s 0.5 150 0.5 0 0");
            cmd("fill -4 149 -4 4 149 8 stone");
            cmd("fill -4 150 -4 4 154 8 air");
            cm.setEnabled(false);
            pickerScreen = new CharacterPickerScreen(cm);
            mc.method_1507(pickerScreen);
        }
        if (clock == 130) shot(mc, "picker_default");
        if (clock == 132) pickerScreen.testChoose(Character3dHelper.byName("Batman"), 0.35f);
        if (clock == 200) shot(mc, "picker_batman");
        if (clock == 202) pickerScreen.testChoose(Character3dHelper.byName("Tung Tung Tung Sahur"), 2.4f);
        if (clock == 270) shot(mc, "picker_tung_turned");
        if (clock == 272) pickerScreen.testApply();
        if (clock == 290) shot(mc, "picker_after_apply");
        if (clock == 292) mc.method_1507(new CharacterPickerScreen(cm));
        if (clock == 310) shot(mc, "picker_reopen_wearing");
        if (clock == 312) {
            System.out.println("CARTTEST DONE picker worn=" + cm.isEnabled() + " " + cm.characterChoice().get());
            mc.method_1592();
            phase = 99;
        }
    }

    /** -Dhook.carttest.only=nametags: client and vanilla nametag styles, then the configurator. */
    private static void nametags(class_310 mc, net.minecraft.class_746 p) {
        NametagsModule nt = (NametagsModule) hook.Hook.INSTANCE.getModuleManager().getModuleByClass(NametagsModule.class);
        if (clock == 100) {
            cmd("time set day");
            cmd("tp @s 0.5 150 0.5 0 0");
            cmd("fill -4 149 -4 4 149 8 stone");
            cmd("fill -4 150 -4 4 154 8 air");
            nt.setEnabled(true);
            ((hook.module.setting.ModeSetting<?>) nt.setting("style")).setModeIndex(0);
        }
        if (clock == 120) {
            friendFake = new net.minecraft.class_745(mc.field_1687, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TagTest"));
            friendFake.method_5673(net.minecraft.class_1304.field_6169, new net.minecraft.class_1799(net.minecraft.class_1802.field_8805));
            friendFake.method_5673(net.minecraft.class_1304.field_6173, new net.minecraft.class_1799(net.minecraft.class_1802.field_8802));
            friendFake.method_5808(0.5, 150.0, 4.0, 180.0f, 0.0f);
            mc.field_1687.method_53875(friendFake);
        }
        if (clock == 150) shot(mc, "nt_client");
        if (clock == 152) ((hook.module.setting.ModeSetting<?>) nt.setting("style")).setModeIndex(1);
        if (clock == 162) shot(mc, "nt_vanilla");
        if (clock == 164) mc.method_1507(new NametagConfigScreen(nt));
        if (clock == 180) shot(mc, "nt_config_vanilla");
        if (clock == 182) { ((hook.module.setting.ModeSetting<?>) nt.setting("style")).setModeIndex(0); ((hook.module.setting.BooleanSetting) nt.setting("ping")).setValue(false); }
        if (clock == 198) shot(mc, "nt_config_client");
        if (clock == 200) {
            ((hook.module.setting.BooleanSetting) nt.setting("ping")).setValue(true);
            mc.method_1507(null);
            hook.manager.HookUsers.testCharacter(friendFake.method_5667(), "tung_sahur");
            PlayerEspModule.testBots = true;
            hook.Hook.INSTANCE.getModuleManager().getModuleByClass(PlayerEspModule.class).setEnabled(true);
            hook.Hook.INSTANCE.getModuleManager().getModuleByClass(Character3dModule.class).setEnabled(true);
        }
        if (clock == 260) shot(mc, "nt_esp_tung");
        if (clock == 262) {
            PlayerEspModule.testBots = false;
            hook.Hook.INSTANCE.getModuleManager().getModuleByClass(PlayerEspModule.class).setEnabled(false);
            System.out.println("CARTTEST DONE nametags");
            mc.method_1592();
            phase = 99;
        }
    }

    /** -Dhook.carttest.only=themes: the client settings page in Clear, Matte White and Custom (with its colors). */
    private static void themes(class_310 mc, net.minecraft.class_746 p) {
        hook.module.Module client = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(hook.module.modules.client.Hook.class);
        if (clock == 100) mc.method_1507(new HookClickGuiScreen());
        if (clock == 125 && mc.field_1755 instanceof HookClickGuiScreen g) g.testPage(client);
        String[] names = System.getProperty("hook.themes") != null ? System.getProperty("hook.themes").split(",") : new String[]{"Clear", "MatteWhite", "Custom", "MatteBlack"};
        for (int i = 0; i < names.length; i++) {
            int at = 140 + i * 40;
            if (clock == at) hook.module.modules.client.Hook.theme.setModeIndex(UiPalette.valueOf(names[i]).ordinal());
            if (clock == at + 30) shot(mc, "theme_" + names[i]);
        }
        if (clock == 305) {
            System.out.println("CARTTEST DONE themes selected=" + UiPalette.selected());
            hook.module.modules.client.Hook.theme.setModeIndex(UiPalette.Black.ordinal());
            mc.method_1592();
            phase = 99;
        }
    }

    /** -Dhook.carttest.only=lobby: the title screen in every lobby theme (End several times for the dragon). */
    private static void lobby(class_310 mc) {
        LobbyTheme[] order = {LobbyTheme.HookVisualsDark, LobbyTheme.HookVisualsLight, LobbyTheme.OverworldCastle, LobbyTheme.OverworldCaves, LobbyTheme.Nether, LobbyTheme.Winter, LobbyTheme.End};
        if (clock == 100) mc.method_1507(new net.minecraft.class_442());
        for (int i = 0; i < order.length; i++) {
            int at = 110 + i * 30;
            if (clock == at) hook.module.modules.client.Hook.lobbyTheme.setModeIndex(order[i].ordinal());
            if (clock == at + 25) shot(mc, "lobby_" + order[i].name());
        }
        int end = 110 + order.length * 30;
        float[] angles = {1.2f, 1.9f, 4.4f, 5.6f};
        for (int k = 1; k <= 4; k++) {
            if (clock == end + k * 40 - 5) MenuBackground.testDragon = angles[k - 1];
            if (clock == end + k * 40) shot(mc, "lobby_End_" + k);
        }
        if (clock == end + 200) MenuBackground.testDragon = -1.0f;
        if (clock == end + 210) {
            System.out.println("CARTTEST DONE lobby");
            hook.module.modules.client.Hook.lobbyTheme.setModeIndex(LobbyTheme.OverworldCastle.ordinal());
            mc.method_1592();
            phase = 99;
        }
    }
}
