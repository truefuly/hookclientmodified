package hook.feature;

import net.minecraft.class_310;
import net.minecraft.class_746;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1802;

/** Test only (-Dhook.carttest.only=trigger): Trigger Bot against a player bot, Auto Clicker's rhythm, Auto Totem at low health. */
final class ExtrasTest {
    /** name, item, shield up, settings, hits in 10 s at least, at most. */
    private record Run(String name, String item, boolean shield, String settings, int least, int most) {
    }

    private static final Run[] RUNS = {
        new Run("plain", "diamond_sword", false, "", 11, 15),
        new Run("exact timing", "diamond_sword", false, "Natural Timing=false", 13, 16),
        new Run("shield up", "diamond_sword", true, "", 0, 0),
        new Run("shield up, allowed", "diamond_sword", true, "Skip Shields=false", 0, 0),
        new Run("shield up, axe", "diamond_axe", true, "", 5, 10),
        new Run("vertical aim", "diamond_sword", false, "Vertical Aim=true", 11, 15),
    };
    private static int clock, lastAge = -1, run, at, ok, hits, swings, all;
    private static float health;
    private static final StringBuilder when = new StringBuilder();
    static int clicks;
    private static int before;
    private static final java.util.Map<Integer, Integer> PER = new java.util.TreeMap<>();

    private static void set(hook.module.Module m, String name, String value) {
        for (var s : m.getSettings()) {
            if (!String.valueOf(s.getName()).equals(name)) continue;
            if (s instanceof hook.module.setting.BooleanSetting b) b.setValue(Boolean.parseBoolean(value));
            if (s instanceof hook.module.setting.NumberSetting x) x.getValue(Double.parseDouble(value));
        }
    }

    private static <T extends hook.module.Module> hook.module.Module get(Class<T> c) {
        return hook.Hook.INSTANCE.getModuleManager().getModuleByClass(c);
    }

    private static void done(boolean good, String text) {
        all++;
        if (good) ok++;
        System.out.println("CARTTEST DONE " + (good ? "ok   " : "FAIL ") + text);
    }

    static void tick(class_310 mc, class_746 p) {
        if (p.field_6012 == lastAge) return;
        lastAge = p.field_6012;
        clock++;
        if (clock == 20) {
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (m.isEnabled()) m.toggle();
            for (String c : new String[]{"gamemode survival", "difficulty normal", "gamerule spawn_mobs false", "tp @s 0.5 202 0.5 0 0"}) CartTest.cmd(c);
        }
        if (clock == 40) for (String c : new String[]{"fill -8 199 -8 8 199 8 stone", "fill -8 200 -8 8 206 8 air", "kill @e[type=!player]", "clear @s", "tp @s 0.5 200 0.5 0 0", "attribute @s max_health base set 20", "playerspawn SlamBot at 0.5 200 3.0"}) CartTest.cmd(c);
        if (clock == 65) for (String c : new String[]{"gamemode survival SlamBot", "attribute SlamBot max_health base set 1024", "attribute SlamBot knockback_resistance base set 1"}) CartTest.cmd(c);
        if (clock < 80) return;
        at++;
        if (run < RUNS.length) fight(mc, p, RUNS[run]);
        else if (run == RUNS.length) clicker();
        else totem(mc, p);
    }

    private static void fight(class_310 mc, class_746 p, Run r) {
        hook.module.Module m = get(TriggerBotModule.class);
        if (at == 1) {
            for (String c : new String[]{"player SlamBot stop", "tp SlamBot 0.5 200 3.0 180 0", "tp @s 0.5 200 0.5 0 25", "item replace entity @s hotbar.0 with " + r.item + "[unbreakable={}]", "item replace entity SlamBot weapon.offhand with " + (r.shield ? "shield[unbreakable={}]" : "air"), "effect give SlamBot instant_health 1 20"}) CartTest.cmd(c);
            p.method_31548().method_61496(0);
        }
        if (at == 5 && r.shield) CartTest.cmd("player SlamBot use continuous");
        if (at == 25) {
            for (String s : new String[]{"Vertical Aim=false", "Natural Timing=true", "Skip Shields=true", "Only Crit=false"}) set(m, s.split("=")[0], s.split("=")[1]);
            if (!r.settings.isEmpty()) set(m, r.settings.split("=")[0], r.settings.split("=")[1]);
            hits = swings = 0;
            when.setLength(0);
            m.toggle();
        }
        if (at >= 25 && at < 225) {
            for (class_1297 e : mc.field_1687.method_18112()) if (e instanceof class_1309 l && e != p) {
                if (at > 25 && l.method_6032() < health) hits++;
                health = l.method_6032();
            }
            float charge = p.method_7261(0f);
            if (at > 25 && charge < last) {
                swings++;
                when.append(at - 25).append(' ');
            }
            last = charge;
        }
        if (at < 225) return;
        m.toggle();
        boolean good = r.name.equals("shield up, allowed") ? swings > 5 : r.shield && r.least == 0 ? swings == 0 : hits >= r.least && hits <= r.most || r.item.endsWith("axe") && swings >= 5;
        if (r.settings.startsWith("Vertical")) good &= p.method_36455() < 10f;
        done(good, "trigger " + r.name + ": " + hits + " hits, " + swings + " swings, pitch " + p.method_36455() + ", at " + when);
        run++;
        at = 0;
    }

    private static float last;

    private static void clicker() {
        hook.module.Module m = get(AutoClickerModule.class);
        if (at == 1) {
            CartTest.cmd("tp SlamBot 7.5 200 7.5 0 0");
            set(m, "Left Clicks", "10");
        }
        if (at == 20) {
            clicks = before = 0;
            m.toggle();
        }
        if (at > 20) {
            PER.merge(clicks - before, 1, Integer::sum);
            before = clicks;
        }
        if (at < 420) return;
        m.toggle();
        // the pace drifts on purpose, about 7 % over 20 s
        done(clicks > 160 && clicks < 240, "clicker 10 per second: " + clicks + " clicks in 20 s, clicks per tick " + PER);
        run++;
        at = 0;
    }

    private static void totem(class_310 mc, class_746 p) {
        hook.module.Module m = get(AutoTotemModule.class);
        if (at == 1) {
            for (String c : new String[]{"clear @s", "effect give @s instant_health 1 5", "item replace entity @s inventory.13 with totem_of_undying", "item replace entity @s weapon.offhand with shield"}) CartTest.cmd(c);
            set(m, "Only When Low", "true");
            set(m, "Below Health", "10");
        }
        if (at == 15) m.toggle();
        if (at == 45) {
            done(p.method_6079().method_31574(class_1802.field_8255), "totem: shield stays at " + p.method_6032() + " health");
            CartTest.cmd("damage @s 13 minecraft:generic");
        }
        if (at > 45 && at < 75 && at % 4 == 0) System.out.println("CARTTEST TOTEM low " + at + ": health " + p.method_6032() + " +" + p.method_6067() + " off hand " + p.method_6079() + " way " + AutoTotemModule.lastWay);
        if (at == 75) {
            done(p.method_6079().method_31574(class_1802.field_8288), "totem: taken at " + p.method_6032() + " health");
            set(m, "Only When Low", "false");
            m.toggle();
            for (String c : new String[]{"player SlamBot kill", "fill -8 199 -8 8 206 8 air", "clear @s", "gamerule spawn_mobs true", "gamemode creative"}) CartTest.cmd(c);
            System.out.println("CARTTEST DONE trigger ok=" + ok + "/" + all);
            mc.method_1592();
        }
    }
}
