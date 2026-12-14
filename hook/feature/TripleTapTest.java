package hook.feature;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_1802;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_746;

/** Hidden test: triple taps dummies that take damage, fly and pop totems like players, with made-up ping. */
final class TripleTapTest {
    private record Case(String name, int ping, int armor, int totems, double run, double dist, String extra) {
    }

    private static final Case[] CASES = {
        new Case("stands, 1 totem", 0, 2, 1, 0, 2.6, ""),
        new Case("stands, 1 totem", 60, 2, 1, 0, 2.6, ""),
        new Case("stands, 1 totem", 150, 2, 1, 0, 2.6, ""),
        new Case("stands, many totems", 60, 2, 9, 0, 2.6, ""),
        new Case("runs away, 1 totem", 60, 2, 1, 0.1, 2.4, ""),
        new Case("strafes, 1 totem", 60, 2, 1, -0.1, 2.6, ""),
        new Case("strafes, 1 totem", 150, 2, 1, -0.1, 2.6, ""),
        new Case("diamond, 1 totem", 60, 1, 1, 0, 2.6, ""),
        new Case("no totem", 60, 2, 0, 0, 2.6, ""),
        new Case("optimizer on", 60, 2, 1, 0, 2.6, "optimizer"),
        new Case("slow speed 3", 60, 2, 1, 0, 2.6, "slow"),
        new Case("start in the air", 60, 2, 1, 0, 3.0, "high"),
        new Case("wall behind", 60, 2, 1, 0, 2.6, "wall"),
        new Case("grass around", 60, 2, 1, 0, 2.6, "grass"),
        new Case("no knockback", 60, 3, 1, 0, 2.6, ""),
        new Case("out of reach, walks in", 60, 2, 1, -9, 6.5, "late"),
        new Case("nobody there", 0, 2, 1, 0, 30, "none"),
        new Case("no crystals", 0, 2, 1, 0, 2.6, "empty"),
        new Case("jumps all the time", 60, 2, 1, 0, 2.6, "jump"),
        new Case("runs at you", 60, 2, 1, 0, 3.2, "rush"),
        new Case("in a pit", 60, 2, 1, 0, 2.6, "pit"),
        new Case("low roof", 60, 2, 1, 0, 2.6, "roof"),
        new Case("obsidian floor", 60, 2, 1, 0, 2.6, "obby"),
        new Case("jittery ping", 90, 2, 1, -0.1, 2.6, "jitter"),
        new Case("prot 4 only", 60, 4, 1, 0, 2.6, ""),
        new Case("ping 250", 250, 2, 1, 0, 2.6, ""),
        new Case("two totems", 0, 2, 9, 0, 2.6, ""),
        new Case("two totems", 60, 2, 9, 0, 2.6, ""),
        new Case("two totems", 150, 2, 9, 0, 2.6, ""),
        new Case("two totems prot 4", 60, 4, 9, 0, 2.6, ""),
        new Case("two totems diamond", 60, 1, 9, 0, 2.6, ""),
        new Case("two totems strafes", 60, 2, 9, -0.1, 2.6, ""),
        new Case("two totems iron", 60, 5, 9, 0, 2.6, ""),
        new Case("stairs up", 60, 2, 1, 0, 2.6, "hill"),
        new Case("moves at random", 60, 2, 1, 0, 2.6, "random"),
    };
    private static final String ONE = System.getProperty("hook.tt.case", "");
    private static final int LONG = 340;
    private static int clock, good, all, left, pops, crystals, obsidian;
    private static float worst, hp, own;
    private static class_1309 enemy;
    private static final List<String> LINE = new ArrayList<>();
    private static float yaw0;
    private static int offAt, killedAt, poppedAt;

    private static class_1309 find(class_310 mc) {
        for (net.minecraft.class_3218 w : mc.method_1576().method_3738()) for (class_1297 e : w.method_27909())
            if (e instanceof net.minecraft.class_11890 && e instanceof class_1309 l && !(e instanceof net.minecraft.class_1657) && e.method_5805()) return l;
        return null;
    }

    private static String gear(int a) {
        String m = a == 1 ? "diamond" : a == 5 ? "iron" : "netherite", s = "";
        String[][] parts = {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}};
        for (String[] p : parts) s += (s.isEmpty() ? "" : ",") + p[0] + ":{id:\"" + m + "_" + p[1] + "\",components:{\"minecraft:enchantments\":{\"minecraft:" + (a != 4 && p[0].equals("legs") ? "blast_protection" : "protection") + "\":4}}}";
        return s;
    }

    static void tick(class_310 mc, class_746 p) {
        clock++;
        mc.method_61964().method_61939(); // not away from the keyboard: full frame rate
        TripleTapModule m = (TripleTapModule) hook.Hook.INSTANCE.getModuleManager().getModuleByClass(TripleTapModule.class);
        hook.module.Module opt = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(CrystalOptimizerModule.class);
        if (clock == 20) {
            for (hook.module.Module o : hook.Hook.INSTANCE.getModuleManager().c()) if (o.isEnabled()) o.toggle(false);
            PvpTest.wire(mc);
            TripleTapModule.testDummies = true;
        }
        if (clock < 60) return;
        int i = (clock - 60) / LONG, t = (clock - 60) % LONG;
        if (!ONE.isEmpty()) while (i < CASES.length && !java.util.Arrays.asList(ONE.split("_")).contains("" + i)) {
            clock += LONG;
            i++;
        }
        if (i >= CASES.length) {
            System.out.println("CARTTEST DONE ok=" + good + "/" + all);
            mc.method_1592();
            return;
        }
        Case c = CASES[i];
        if (t == 0) {
            PvpTest.ping = 0;
            for (String s : new String[]{"gamemode survival", "difficulty hard", "time set noon", "weather clear", "kill @e[type=!player]", "fill -16 150 -16 16 150 16 stone", "fill -16 151 -16 16 160 16 air", "clear @s", "effect clear @s", "tp @s 0.5 151 -2.5 0 10",
                "item replace entity @s hotbar.0 with netherite_sword", "item replace entity @s hotbar.1 with obsidian 64", "item replace entity @s hotbar.3 with golden_apple 5", "item replace entity @s weapon.offhand with totem_of_undying",
                "item replace entity @s armor.head with netherite_helmet[enchantments={protection:4}]", "item replace entity @s armor.chest with netherite_chestplate[enchantments={protection:4}]", "item replace entity @s armor.legs with netherite_leggings[enchantments={blast_protection:4}]", "item replace entity @s armor.feet with netherite_boots[enchantments={protection:4}]"}) CartTest.cmd(s);
            if (!c.extra.equals("empty")) CartTest.cmd("item replace entity @s hotbar.2 with end_crystal 64");
            if (c.extra.equals("wall")) CartTest.cmd("fill -3 151 1 4 154 1 stone");
            if (c.extra.equals("grass")) CartTest.cmd("fill -6 151 -6 6 151 6 short_grass");
            if (c.extra.equals("pit")) {
                CartTest.cmd("fill -16 151 -16 16 152 16 stone");
                CartTest.cmd("fill -3 151 -4 3 152 3 air");
            }
            if (c.extra.equals("roof")) CartTest.cmd("fill -16 154 -16 16 154 16 stone");
            if (c.extra.equals("obby")) CartTest.cmd("fill -16 150 -16 16 150 16 obsidian");
            if (c.extra.equals("hill")) for (int z = 1; z < 5; z++) CartTest.cmd("fill -6 151 " + z + " 6 " + (150 + z) + " " + z + " stone");
            enemy = null;
            mc.field_1690.field_1894.method_23481(false);
        }
        if (t == 10) {
            p.method_31548().method_61496(3);
            p.method_36456(c.extra.equals("none") ? 0f : 18f);
            p.method_36457(10f);
            CartTest.cmd("summon mannequin 0.5 " + (c.extra.equals("high") ? 157 : 151) + " " + (-2.5 + Math.min(c.dist, 14)) + " {Tags:[tt],equipment:{" + gear(c.armor) + (c.totems > 0 ? ",offhand:{id:\"totem_of_undying\"}" : "") + "}" + (c.armor == 3 ? ",attributes:[{id:\"knockback_resistance\",base:1.0}]" : "") + "}");
            opt.toggle(c.extra.equals("optimizer"));
            for (hook.module.setting.Setting s : m.getSettings()) {
                if ("Speed".equals(String.valueOf(s.getName()))) ((hook.module.setting.NumberSetting) s).getValue(c.extra.equals("slow") ? 3.0 : 8.0);
                if ("Wait For Shot".equals(String.valueOf(s.getName()))) ((hook.module.setting.NumberSetting) s).getValue(4.0);
            }
        }
        if (t == 5) {
            CartTest.cmd("effect give @s instant_health 1 10 true");
            CartTest.cmd("effect give @s saturation 1 10 true");
        }
        if (t == 28) {
            PvpTest.ping = c.ping;
            TripleTapModule.testPing = c.ping;
        }
        int start = c.extra.equals("high") ? 22 : 45;
        if (t < start) return;
        if (t == start) {
            enemy = find(mc);
            left = c.totems - 1;
            pops = poppedAt = 0;
            worst = p.method_6032();
            LINE.clear();
            offAt = killedAt = -1;
            yaw0 = p.method_36454();
            hp = enemy == null ? 0 : enemy.method_6032();
            m.toggle(true);
        }
        int at = (t - start) * 50;
        if (c.extra.equals("jitter")) PvpTest.ping = 60 + (t * 37 % 80);
        if (enemy != null && killedAt < 0) {
            class_1309 e = enemy;
            float now = e.method_6032() + e.method_6067();
            boolean popped = left >= 0 && t > poppedAt + 2 && e.method_6118(class_1304.field_6171).method_7960();
            if (now < hp - 0.05f || popped) LINE.add(at + "ms " + (popped ? "POP" : String.format(java.util.Locale.ROOT, "%.1f", hp) + ">" + String.format(java.util.Locale.ROOT, "%.1f", now)) + " y" + String.format(java.util.Locale.ROOT, "%.1f", e.method_23318() - 151));
            hp = now;
            if (e.method_23318() > 151.01) LINE.add("t" + at + " y" + String.format(java.util.Locale.ROOT, "%.2f", e.method_23318() - 151));
            if (popped) {
                pops++;
                poppedAt = t;
                if (left > 0) {
                    left--;
                    mc.method_1576().execute(() -> e.method_5673(class_1304.field_6171, new net.minecraft.class_1799(class_1802.field_8288)));
                } else left = -1;
            }
            if (!e.method_5805()) {
                killedAt = at;
                LINE.add(at + "ms DEAD");
            } else if (c.extra.equals("jump") || c.extra.equals("rush") || c.extra.equals("random")) {
                int tt = t;
                class_243 me = p.method_73189();
                mc.method_1576().execute(() -> {
                    if (!e.method_24828()) return;
                    class_243 v = e.method_18798(), to = me.method_1020(e.method_73189()).method_18805(1, 0, 1);
                    double a = (tt / 9) * 2.4;
                    if (c.extra.equals("jump")) e.method_18799(new class_243(v.field_1352, 0.42, v.field_1350));
                    else if (c.extra.equals("rush")) e.method_18799(to.method_1033() > 1.5 ? v.method_1019(to.method_1029().method_1021(0.1)) : v);
                    else e.method_18799(new class_243(v.field_1352 + Math.sin(a) * 0.1, tt % 23 == 0 ? 0.42 : v.field_1351, v.field_1350 + Math.cos(a) * 0.1));
                });
            } else if (c.run != 0 && t < start + 120 && (c.run < 0 || t > start + 14)) {
                int tt = t;
                mc.method_1576().execute(() -> {
                    if (!e.method_24828()) return;
                    class_243 v = e.method_18798();
                    if (c.run == -9) e.method_18799(v.method_1031(0, 0, tt > 70 && e.method_23321() > 0.2 ? -0.09 : 0));
                    else if (c.run > 0) e.method_18799(v.method_1031(0, 0, c.run));
                    else e.method_18799(v.method_1031(tt / 12 % 2 == 0 ? c.run : -c.run, 0, 0));
                });
            }
        }
        if (p.method_6032() < own - 0.2f) LINE.add(at + "ms ME " + String.format(java.util.Locale.ROOT, "%.1f", own) + ">" + String.format(java.util.Locale.ROOT, "%.1f", p.method_6032()));
        own = p.method_6032();
        worst = Math.min(worst, p.method_6032());
        if (offAt < 0 && !m.isEnabled()) offAt = at;
        if (System.getProperty("hook.tt.shots") != null && t % 4 == 1 && t < start + 48) net.minecraft.class_318.method_22690(mc.field_1697, "tt" + i + "_" + String.format("%03d", t) + ".png", mc.method_1522(), 1, x -> {
        });
        if (t == LONG - 2) {
            int placed = 64 - p.method_31548().method_5438(1).method_7947(), used = 64 - p.method_31548().method_5438(2).method_7947();
            long landed = TripleTapModule.LOG.stream().filter(s -> s.startsWith("landed")).count();
            boolean ok = offAt >= 0 && p.method_31548().method_67532() == 3 && !mc.field_1690.field_1894.method_1434() && switch (c.extra) {
                case "none" -> landed == 0;
                case "empty" -> offAt == 0;
                default -> killedAt >= 0 || landed >= 3;
            };
            all++;
            if (ok) good++;
            System.out.println("CARTTEST TT " + (ok ? "ok   " : "FAIL ") + i + " " + c.name + " ping " + c.ping + ": " + (killedAt >= 0 ? "KILLED after " + killedAt + " ms" : "alive") + ", pops " + pops + ", crystals " + used + ", obsidian " + placed + (pops >= 2 && used <= 3 ? " PERFECT" : "") + ", off after " + offAt + " ms, fps " + mc.method_47599() + ", slot " + p.method_31548().method_67532() + ", own health at worst " + worst + (p.method_6079().method_7960() ? " TOTEM USED" : ""));
            System.out.println("CARTTEST TT      server: " + LINE);
            System.out.println("CARTTEST TT      module: " + TripleTapModule.LOG);
            if (m.isEnabled()) m.toggle(false);
        }
    }
}
