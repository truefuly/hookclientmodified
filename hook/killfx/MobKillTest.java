package hook.killfx;

import net.minecraft.class_310;
import net.minecraft.class_746;

/** Test only (-Dhook.carttest.only=mobkill): every mob once, pictures of some, then real kills. */
public final class MobKillTest {
    private static final String[] SHOW = System.getProperty("hook.mobs") != null ? System.getProperty("hook.mobs").split(",") : new String[]{"cow", "sheep", "chicken", "villager", "zombie", "skeleton", "creeper", "spider", "enderman", "slime", "blaze", "witch", "piglin", "iron_golem", "evoker", "elder_guardian", "warden", "wither", "ender_dragon"};
    private static final float[][] AT = new float[SHOW.length][];
    private static int clock, show, shot, ok, bad;
    private static MobKill now;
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
            for (String c : new String[]{"gamemode creative", "difficulty normal", "gamerule spawn_mobs false", "weather clear", "time set 13500", "kill @e[type=!player]", "fill -24 149 -24 24 150 24 grass_block", "fill -24 151 -24 24 160 24 air", "fill -24 161 -24 24 170 24 air", "tp @s 0.5 152.4 -5.5 0 14"}) hook.feature.CartTest.cmd(c);
            p.method_31549().field_7479 = true;
            for (hook.module.Module o : hook.Hook.INSTANCE.getModuleManager().c()) if (o.isEnabled()) o.toggle(false);
            m.toggle(true);
            m.testMobs(true);
        }
        if (clock < 80) return;
        mc.field_1690.field_1842 = true;
        if (show < SHOW.length) {
            String id = SHOW[show];
            boolean boss = java.util.Set.of("elder_guardian", "warden", "wither", "ender_dragon").contains(id);
            if (now == null) {
                var look = MobKill.known().contains(id) ? MobKill.test(id) : null;
                float[] s = size(id);
                if (boss) hook.feature.CartTest.cmd("tp @s 0.5 154 -11.5 0 10");
                if (id.equals("ender_dragon")) hook.feature.CartTest.cmd("tp @s 0.5 154 -19.5 0 4");
                now = m.playMob(look, id, 0.5, look.air() ? 152.5 : 151, 0.5, 0f, s[0], s[1]);
                shot = 0;
                AT[show] = id.equals("ender_dragon") ? new float[]{2.5f, 5.25f, 6.2f} : boss ? new float[]{1.6f, id.equals("elder_guardian") ? 2.6f : 3.1f, id.equals("elder_guardian") ? 3f : 4.2f} : id.equals("creeper") || id.equals("enderman") ? new float[]{0.35f, 0.68f} : new float[]{0.28f, 0.7f};
                return;
            }
            if (shot < AT[show].length && now.t >= AT[show][shot]) shot(mc, "mob_" + id + "_" + shot++);
            if (now.over || !m.scenes().contains(now)) { now = null; show++; }
            return;
        }
        // all the others: only that nothing breaks
        if (rest == null) for (var t : net.minecraft.class_7923.field_41177) { String id = net.minecraft.class_7923.field_41177.method_10221(t).method_12832(); if (t.method_5891() != net.minecraft.class_1311.field_17715 && !MobKill.known().contains(id)) System.out.println("CARTTEST KILL no look for " + id); }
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
        if (clock == 1345) { shot(mc, "mob_real_dragon"); want("dragon, hit on a part", 1); hook.feature.CartTest.cmd("kill @e[type=!player]"); m.scenes().clear(); }
        // cost: a farm of twelve at once, then the dragon
        if (clock == 1400) { zero(); for (int i = 0; i < 12; i++) { float[] s = size("zombie"); m.playMob(MobKill.test("zombie"), "zombie", -5 + i, 151, 0.5, 0f, s[0], s[1]); } }
        if (clock == 1438) { cost("12 zombies", m); m.scenes().clear(); zero(); float[] s = size("ender_dragon"); m.playMob(MobKill.test("ender_dragon"), "ender_dragon", 0.5, 153, 0.5, 0f, s[0], s[1]); }
        if (clock == 1600) { cost("dragon", m); m.testMobs(false); System.out.println("CARTTEST DONE mobkill known " + ok + " broken " + bad); mc.method_1592(); }
    }

    private static final java.util.Set<Scene> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    private static void summon(String id) { hook.feature.CartTest.cmd("kill @e[type=!player]"); hook.feature.CartTest.cmd("summon " + id + " 0.5 151 0.2 {NoAI:1b,Tags:[\"mk\"]}"); hook.feature.CartTest.cmd("attribute @e[tag=mk,limit=1] max_health base set 1"); }

    private static void want(String what, int n) { System.out.println("CARTTEST KILL " + (seen.size() == n ? "ok   " : "WRONG ") + what + ": " + seen.size() + " of " + n); seen.clear(); KillAnimationModule.get().scenes().clear(); }

    private static void zero() { KillAnimationModule.cost = 0; KillAnimationModule.frames = 0; KillAnimationModule.quads = 0; }

    private static void cost(String what, KillAnimationModule m) { System.out.println(String.format(java.util.Locale.ROOT, "CARTTEST KILL cost %s: %.2f ms a frame, %d frames, most quads %d", what, KillAnimationModule.cost / 1.0e6 / Math.max(1, KillAnimationModule.frames), KillAnimationModule.frames, KillAnimationModule.quads)); }
}
