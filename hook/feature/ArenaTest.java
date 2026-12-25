package hook.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Tests only: 150 different crystal fights, mixed from six grounds, ten kinds of enemy, three speeds and nine kits. */
final class ArenaTest {
    static final int COUNT = 150;
    private static final String[] GROUND = {"meadow", "craters", "pit", "hills", "bedrock", "hardfloor"};
    static final String[] FOE = {"rush", "crit", "space", "select", "jump", "still", "circle", "flee", "shield", "pearl"};
    private static final String[] SKILL = {"slow", "hard", "spam"};
    private static final String[] KIT = {"full", "noshield", "noanchor", "nopearl", "noapple", "diamond", "kb2", "few", "mixedup"};

    record Fight(String name, int ground, String foe, int skill, String kit, int totems) {
        String text() {
            return GROUND[this.ground - 1] + " " + this.foe + " " + SKILL[this.skill] + " " + this.kit;
        }
    }

    private static final Fight[] ALL = make();
    /** Somebody with wings and a mace. */
    private static final Fight[] WINGS = {new Fight("duelcpvpe01", 1, "elytra", 0, "full", 6), new Fight("duelcpvpe02", 1, "elytra", 0, "noshield", 6), new Fight("duelcpvpe03", 4, "elytra", 0, "full", 6),
        new Fight("duelcpvpe04", 2, "elytra", 0, "diamond", 6), new Fight("duelcpvpe05", 5, "elytra", 0, "nopearl", 6), new Fight("duelcpvpe06", 4, "elytra", 0, "noanchor", 6),
        new Fight("duelcpvpe07", 1, "windmace", 0, "full", 6), new Fight("duelcpvpe08", 1, "windmace", 0, "noshield", 6), new Fight("duelcpvpe09", 4, "windmace", 0, "full", 6)};
    /** The fight that runs now, or null in the other tests. */
    static volatile Fight now;

    private ArenaTest() {
    }

    // every value of every kind comes up equally often, the mixture is the same in every run
    private static Fight[] make() {
        Fight[] out = new Fight[COUNT];
        int[] g = deck(6, 1), f = deck(10, 2), s = deck(3, 3), k = deck(9, 4);
        for (int i = 0; i < COUNT; i++) out[i] = new Fight(String.format("duelcpvpa%03d", i + 1), g[i] + 1, FOE[f[i]], s[i], KIT[k[i]], KIT[k[i]].equals("few") ? 3 : 6);
        return out;
    }

    private static int[] deck(int kinds, long seed) {
        int[] d = new int[COUNT];
        for (int i = 0; i < COUNT; i++) d[i] = i % kinds;
        Random r = new Random(seed * 7919);
        for (int i = COUNT - 1; i > 0; i--) { int j = r.nextInt(i + 1), t = d[i]; d[i] = d[j]; d[j] = t; }
        return d;
    }

    static Fight of(String label) {
        for (Fight f : ALL) if (f.name.equals(label)) return f;
        for (Fight f : WINGS) if (f.name.equals(label)) return f;
        return null;
    }

    private static String armor(String who, String metal) {
        String out = "";
        String[][] parts = {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}};
        for (String[] p : parts) out += "|item replace entity " + who + " armor." + p[0] + " with " + metal + "_" + p[1] + "[enchantments={" + (p[0].equals("legs") ? "blast_protection" : "protection") + ":4,unbreaking:3}]";
        return out.substring(1);
    }

    static List<String> names() {
        List<String> out = new ArrayList<>();
        for (Fight f : ALL) out.add(f.name);
        for (Fight f : WINGS) out.add(f.name);
        return out;
    }

    static String[] scene(String label) {
        Fight f = of(label);
        String kit = f.kit, metal = kit.equals("diamond") ? "diamond" : "netherite";
        List<String> c = new ArrayList<>(List.of("playerspawn SlamBot at 0.5 200 12.5|gamemode survival SlamBot|clear @s|clear SlamBot|kill @e[type=!player]|difficulty normal|gamerule natural_health_regeneration true"));
        c.add("attribute @s max_health base set 20|attribute SlamBot max_health base set 20|effect clear @s|effect clear SlamBot|effect give @s instant_health 1 20|effect give SlamBot instant_health 1 20");
        c.add(armor("@s", metal) + "|" + armor("SlamBot", metal));
        c.add("item replace entity SlamBot hotbar.0 with diamond_sword[enchantments={sharpness:5},unbreakable={}]|forceload add -48 -48 48 48|GROUND" + f.ground);
        c.add("fill -45 200 -45 -45 219 45 barrier|fill 45 200 -45 45 219 45 barrier|fill -45 200 -45 45 219 -45 barrier|fill -45 200 45 45 219 45 barrier");
        String sword = "netherite_sword[enchantments={sharpness:5,knockback:" + (kit.equals("kb2") ? 2 : 1) + "}]";
        List<String> bar = new ArrayList<>(List.of(sword, "obsidian 64", "end_crystal 64"));
        if (!kit.equals("nopearl")) bar.add("ender_pearl 16");
        if (!kit.equals("noapple")) bar.add("golden_apple 32");
        if (!kit.equals("noanchor")) { bar.add("respawn_anchor 16"); bar.add("glowstone 64"); }
        if (!kit.equals("noshield") && !kit.equals("kb2") && !kit.equals("few")) bar.add(f.foe.equals("elytra") || f.foe.equals("windmace") ? "shield[enchantments={unbreaking:3}]" : "shield");
        if (kit.equals("mixedup")) java.util.Collections.shuffle(bar, new Random(5));
        while (bar.size() > 8) bar.remove(bar.size() - 1);
        for (int i = 0; i < bar.size(); i++) c.add("item replace entity @s hotbar." + i + " with " + bar.get(i));
        c.add("item replace entity @s hotbar.8 with totem_of_undying|item replace entity @s weapon.offhand with totem_of_undying");
        for (int i = 0; i < f.totems - 2; i++) c.add("item replace entity @s inventory." + i + " with totem_of_undying");
        c.add("item replace entity @s inventory.20 with end_crystal 64|item replace entity @s inventory.21 with obsidian 64");
        int y = f.ground == 3 ? 192 : f.ground == 4 ? 206 : 200;
        c.add("tp @s 0.5 " + y + (f.ground == 3 ? " 1.5" : " 0.5") + " 0 0|tp SlamBot 0.5 " + y + (f.ground == 3 ? " 11.5" : " 12.5") + " 180 0|item replace entity SlamBot weapon.offhand with totem_of_undying");
        return c.toArray(new String[0]);
    }
}
