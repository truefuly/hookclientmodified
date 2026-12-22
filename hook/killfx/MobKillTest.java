package hook.killfx;

import net.minecraft.class_310;
import net.minecraft.class_746;

/** Test only (-Dhook.carttest.only=mobkill): every mob once, pictures of some, then real kills. */
public final class MobKillTest {
    private static final int STEP = System.getProperty("hook.mobs") != null ? 1 : 3;
    private static final String[] SHOW = part();
    /** hook.part=0/3 takes the first third, so three games can share the work. */
    private static String[] part() {
        if (System.getProperty("hook.mobs") != null) return System.getProperty("hook.mobs").split(",");
        String[] all = new java.util.TreeSet<>(MobKill.known()).toArray(new String[0]), cut = System.getProperty("hook.part", "0/1").split("/");
        int i = Integer.parseInt(cut[0]), n = Integer.parseInt(cut[1]), each = (all.length + n - 1) / n;
        return java.util.Arrays.copyOfRange(all, Math.min(all.length, i * each), Math.min(all.length, (i + 1) * each));
    }

    private static int clock, show, shot, ok, bad, row = -1;
    private static final java.util.List<MobKill> playing = new java.util.ArrayList<>();
    private static java.util.Iterator<String> rest;

    private static void shot(class_310 mc, String name) { net.minecraft.class_318.method_22690(mc.field_1697, name + ".png", mc.method_1522(), 1, m -> { }); }

    private static float[] size(String id) {
        var t = net.minecraft.class_7923.field_41177.method_63535(net.minecraft.class_2960.method_60656(id)).method_18386();
        return new float[]{t.comp_2185(), t.comp_2186()};
    }

    public static void tick(class_310 mc, class_746 p) {
        clock++;
        KillAnimationModule m = KillAnimationModule.get();
        if (clock == 30) {
            for (String c : new String[]{"gamemode creative", "difficulty normal", "gamerule spawn_mobs false", "weather clear", "time set 5000", "gamerule mob_drops false", "kill @e[type=!player]", "fill -24 149 -24 24 150 24 grass_block", "fill -24 151 -24 24 160 24 air", "fill -24 161 -24 24 170 24 air", "tp @s 0.5 152.4 -5.5 0 14"}) hook.feature.CartTest.cmd(c);
            p.method_31549().field_7479 = true;
            for (hook.module.Module o : hook.Hook.INSTANCE.getModuleManager().c()) if (o.isEnabled()) o.toggle(false);
            m.toggle(true);
            m.testMobs(true);
        }
        if (clock < 80) return;
        mc.field_1690.field_1842 = true;
        if (show < SHOW.length) {
            // three mobs side by side, four pictures of each row
            if (row < 0) {
                m.testMobs(false);
                hook.feature.CartTest.cmd("tp @e[type=!player] 0.5 -300 0.5");
                hook.feature.CartTest.cmd("fill -24 151 -24 24 152 24 air");
                for (int i = 0; i < Math.min(3, STEP) && show + i < SHOW.length; i++) hook.feature.CartTest.cmd("summon " + SHOW[show + i] + " " + (STEP == 1 ? 0.5 : 4.5 - i * 4) + " " + (MobKill.test(SHOW[show + i]).air() ? 152 : 151) + " 0.5 {NoAI:1b,Silent:1b,NoGravity:1b,Rotation:[200f,0f],Size:1}");
                boolean big = MobKill.test(SHOW[show]).rank() == MobKill.Rank.BOSS;
                hook.feature.CartTest.cmd("tp @s 0.5 " + (big ? 154 : 152) + " " + (SHOW[show].equals("ender_dragon") ? -15 : big ? -8 : -5) + " 0 " + (big ? 8 : 6));
                row = 0;
            }
            row++;
            if (row == 24) { m.testMobs(true); playing.clear(); for (Scene o : m.scenes()) o.over = true; m.scenes().clear(); System.out.println("CARTTEST KILL row " + show / STEP + " fps " + mc.method_47599()); for (net.minecraft.class_1297 e : mc.field_1687.method_18112()) if (e instanceof net.minecraft.class_1309 l && e != p && !l.method_29504() && e.method_23318() > 100) playing.add(m.testMob(l)); shot = 0; }
            if (row > 24 && !playing.isEmpty()) {
                float[] when = MobKill.test(SHOW[show]).rank() == MobKill.Rank.BOSS ? SHOW[show].equals("ender_dragon") ? new float[]{1.6f, 2.35f, 2.8f, 4f} : new float[]{0.7f, 1.25f, 1.5f, 2.6f} : new float[]{0.18f, 0.4f, 0.62f, 0.9f};
                if (shot < 4 && playing.get(0).t >= when[shot]) shot(mc, "mob_" + System.getProperty("hook.part", "0").charAt(0) + show / STEP + "_" + shot++);
                if (playing.stream().allMatch(k -> k.over || !m.scenes().contains(k))) { row = -1; show += STEP; }
            } else if (row > 60) { System.out.println("CARTTEST KILL nothing for " + SHOW[show]); row = -1; show += STEP; }
            return;
        }
        // all the others: only that nothing breaks
        if (rest == null) for (var t : net.minecraft.class_7923.field_41177) { String id = net.minecraft.class_7923.field_41177.method_10221(t).method_12832(); if (t.method_5891() != net.minecraft.class_1311.field_17715 && !MobKill.known().contains(id)) System.out.println("CARTTEST KILL no look for " + id); }
        if (rest == null) for (String id : MobKill.known()) {
            MobKill.Look l = MobKill.test(id);
            if (net.minecraft.class_7923.field_41177.method_10223(net.minecraft.class_2960.method_60656(id)).isEmpty()) System.out.println("CARTTEST KILL no such mob " + id);
            if (net.minecraft.class_7923.field_41172.method_10223(net.minecraft.class_2960.method_60656(l.sound())).isEmpty()) System.out.println("CARTTEST KILL no such sound " + l.sound());
            for (String w : l.things()) { String n = w.replaceAll("[*:].*", ""); if (mc.method_1478().method_14486(net.minecraft.class_2960.method_60656("textures/" + (n.startsWith("#") ? "block/" + n.substring(1) : "item/" + n) + ".png")).isEmpty()) System.out.println("CARTTEST KILL no such picture " + n); }
        }
        if (rest == null) rest = new java.util.TreeSet<>(MobKill.known()).iterator();
        if (rest.hasNext()) {
            String id = rest.next();
            try { float[] s = size(id); m.playMob(MobKill.test(id), id, 0.5, 152, 0.5, 0f, s[0], s[1]); ok++; } catch (Throwable t) { bad++; System.out.println("CARTTEST KILL broken " + id + " " + t); }
            clock = 1000;
            return;
        }
        // real kills: the player hits until they are dead
        if (clock == 1060) {
            m.scenes().clear();
            seen.clear();
            for (String c : new String[]{"gamemode survival", "effect give @s resistance infinite 5 true", "tp @s 0.5 151 -2.2 0 10", "give @s netherite_sword"}) hook.feature.CartTest.cmd(c);
            summon("cow");
        }
        if (clock == 1100) { want("cow, animals on", 1); summon("zombie"); }
        if (clock == 1140) { want("zombie", 1); m.testAnimals(false); summon("sheep"); }
        if (clock == 1180) { want("sheep, animals off", 0); m.testAnimals(true); m.testMobs(false); summon("witch"); }
        if (clock == 1220) { want("witch, all mobs off", 0); m.testMobs(true); summon("enderman"); }
        if (clock == 1260) { want("enderman", 1); m.testMobs(true); hook.feature.CartTest.cmd("gamemode creative"); hook.feature.CartTest.cmd("tp @s 0.5 154 -11.5 0 0"); hook.feature.CartTest.cmd("summon ender_dragon 0.5 156 0.5 {Health:5f,NoAI:1b,Tags:[\"mk\"]}"); }
        if (clock > 1070 && clock < 1260 && clock % 12 == 0) for (net.minecraft.class_1297 e : mc.field_1687.method_18112()) if (e instanceof net.minecraft.class_1309 l && e != p && !l.method_29504() && e.method_5739(p) < 4f) mc.field_1761.method_2918(p, e);
        for (Scene s : m.scenes()) if (s instanceof MobKill) seen.add(s);
        if (clock == 1300) for (net.minecraft.class_1297 e : mc.field_1687.method_18112()) if (e instanceof net.minecraft.class_1510 d) { KillAnimationModule.onAttack(d.method_5690()[0]); hook.feature.CartTest.cmd("damage @e[type=ender_dragon,limit=1] 500 player_attack by @s"); }
        if (clock == 1302) hook.feature.CartTest.cmd("data merge entity @e[type=ender_dragon,limit=1] {Health:0f}");
        if (clock > 1302 && clock < 1380 && (clock - 1302) % 16 == 0) shot(mc, "mob_real_" + (clock - 1302) / 16);
        if (clock == 1384) { want("dragon, hit on a part", 1); hook.feature.CartTest.cmd("kill @e[type=!player]"); m.scenes().clear(); }
        // cost: a farm of twelve at once, then the dragon
        if (clock == 1420) { zero(); for (int i = 0; i < 12; i++) { float[] s = size("zombie"); m.playMob(MobKill.test("zombie"), "zombie", -5 + i, 151, 0.5, 0f, s[0], s[1]); } }
        if (clock == 1458) { cost("12 zombies", m); m.scenes().clear(); zero(); float[] s = size("ender_dragon"); m.playMob(MobKill.test("ender_dragon"), "ender_dragon", 0.5, 153, 0.5, 0f, s[0], s[1]); }
        if (clock == 1620) { cost("dragon", m); m.testMobs(false); System.out.println("CARTTEST DONE mobkill known " + ok + " broken " + bad); mc.method_1592(); }
    }

    private static final java.util.Set<Scene> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    private static void summon(String id) { hook.feature.CartTest.cmd("kill @e[type=!player]"); hook.feature.CartTest.cmd("summon " + id + " 0.5 151 0.2 {NoAI:1b,Tags:[\"mk\"]}"); hook.feature.CartTest.cmd("attribute @e[tag=mk,limit=1] max_health base set 1"); }

    private static void want(String what, int n) { System.out.println("CARTTEST KILL " + (seen.size() == n ? "ok   " : "WRONG ") + what + ": " + seen.size() + " of " + n); seen.clear(); KillAnimationModule.get().scenes().clear(); }

    private static void zero() { KillAnimationModule.cost = 0; KillAnimationModule.frames = 0; KillAnimationModule.quads = 0; }

    private static void cost(String what, KillAnimationModule m) { System.out.println(String.format(java.util.Locale.ROOT, "CARTTEST KILL cost %s: %.2f ms a frame, %d frames, most quads %d", what, KillAnimationModule.cost / 1.0e6 / Math.max(1, KillAnimationModule.frames), KillAnimationModule.frames, KillAnimationModule.quads)); }
}
