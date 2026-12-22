package hook.feature;

import net.minecraft.class_310;
import net.minecraft.class_746;
import net.minecraft.class_3222;
import net.minecraft.class_1297;
import net.minecraft.class_1309;

/** Test only (-Dhook.carttest.only=aura): Kill Aura against mobs and a player bot. */
final class AuraTest {
    /** name, mob, places (dx dz), item, settings, hits wanted at least, at most, how many different ones. */
    private record Run(String name, String mob, String places, String item, String settings, int least, int most, int many) {
    }

    private static final Run[] RUNS = {
        new Run("players only", "zombie", "0 -3", "diamond_sword", "", 0, 0, 0),
        new Run("behind me", "zombie", "0 -3", "diamond_sword", "Monsters=true", 6, 9, 1),
        new Run("only on hit", "zombie", "0 -3", "diamond_sword", "Monsters=true Rotate=OnHit", 6, 9, 1),
        new Run("no rotation", "zombie", "0 -3", "diamond_sword", "Monsters=true Rotate=None", 6, 9, 1),
        new Run("axe pace", "zombie", "0 -3", "diamond_axe", "Monsters=true", 3, 5, 1),
        new Run("stick in hand", "zombie", "0 -3", "stick", "Monsters=true", 0, 0, 0),
        new Run("stick, all items", "zombie", "0 -3", "stick", "Monsters=true Holding=All", 6, 26, 1),
        new Run("three at once", "zombie", "0 -3,3 0,-3 0", "diamond_sword", "Monsters=true Max_Targets=3", 6, 9, 3),
        new Run("one of three", "zombie", "0 -3,3 0,-3 0", "diamond_sword", "Monsters=true", 6, 9, 1),
        new Run("too far", "zombie", "0 -6", "diamond_sword", "Monsters=true", 0, 0, 0),
        new Run("wall, far", "zombie", "0 -4.6", "diamond_sword", "Monsters=true wall", 0, 0, 0),
        new Run("wall, near", "zombie", "0 -3", "diamond_sword", "Monsters=true wall", 6, 9, 1),
        new Run("calm enderman", "enderman", "0 -3", "diamond_sword", "Monsters=true", 0, 0, 0),
        new Run("cow", "cow", "0 -3", "diamond_sword", "Monsters=true", 0, 0, 0),
        new Run("cow allowed", "cow", "0 -3", "diamond_sword", "Other_Mobs=true", 6, 9, 1),
        new Run("spear", "zombie", "0 -3", "diamond_spear", "Monsters=true", 2, 9, 1),
        new Run("custom delay", "zombie", "0 -3", "diamond_sword", "Monsters=true Custom_Delay=true Hit_Delay=20", 4, 5, 1),
        new Run("auto switch", "zombie", "0 -3", "stick", "Monsters=true Auto_Switch=true Swap_Back=true second", 4, 6, 1),
        new Run("behind, view 90", "zombie", "0 -3", "diamond_sword", "Monsters=true Field_Of_View=90", 0, 0, 0),
        new Run("in front, view 90", "zombie", "0 3", "diamond_sword", "Monsters=true Field_Of_View=90", 6, 9, 1),
        new Run("crits", "zombie", "0 -3", "diamond_sword", "Monsters=true Prefer_Crits=true", 6, 9, 1),
        new Run("bot", "bot", "0 -3", "diamond_sword", "", 6, 9, 1),
        new Run("bot shield ignore", "bot", "0 -3", "diamond_sword", "Shield_Mode=Ignore shield", 0, 0, 0),
        new Run("bot shield break", "bot", "0 -3", "diamond_sword", "Shield_Mode=Break Auto_Switch=true shield second", 2, 9, 1),
    };
    private static int clock, run, at, ok, hits, turnedServer;
    private static float yaw, pitch;
    private static boolean viewMoved;
    private static final java.util.Map<Integer, Float> health = new java.util.HashMap<>();
    private static final java.util.Set<Integer> hurt = new java.util.HashSet<>();
    private static int again;
    private static volatile float serverYaw;
    private static final StringBuilder when = new StringBuilder();

    private static void set(hook.module.Module m, String name, String value) {
        for (var s : m.getSettings()) {
            String n = String.valueOf(s.getName());
            if (!n.equals(name) && !(name.equals("Holding") && n.equals("Attack When Holding"))) continue;
            if (s instanceof hook.module.setting.BooleanSetting b) b.setValue(Boolean.parseBoolean(value));
            if (s instanceof hook.module.setting.NumberSetting x) x.getValue(Double.parseDouble(value));
            if (s instanceof hook.module.setting.ModeSetting<?> x) for (int i = 0; i < x.getPossibleValues().size(); i++) if (x.getPossibleValues().get(i).name().equals(value)) x.setModeIndex(i);
        }
    }

    static void tick(class_310 mc, class_746 p) {
        clock++;
        hook.module.Module aura = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(KillAuraModule.class);
        if (clock == 40) {
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (m.isEnabled()) m.toggle();
            for (String c : new String[]{"gamemode survival", "difficulty normal", "time set midnight", "gamerule spawn_mobs false", "effect clear @s", "tp @s 0.5 202 0.5 0 0"}) CartTest.cmd(c);
        }
        if (clock == 80) for (String c : new String[]{"fill -8 199 -8 8 199 8 stone", "fill -8 200 -8 8 206 8 air", "kill @e[type=!player]", "clear @s", "tp @s 0.5 200 0.5 0 0", "attribute @s max_health base set 1024", "effect give @s resistance infinite 255 true", "playerspawn SlamBot at 0.5 200 7.5"}) CartTest.cmd(c);
        if (clock == 130) for (String c : new String[]{"gamemode survival SlamBot", "attribute SlamBot max_health base set 1024", "attribute SlamBot knockback_resistance base set 1"}) CartTest.cmd(c);
        if (clock < 160) return;
        if (run >= RUNS.length) return;
        Run r = RUNS[run];
        if (at == 0 && !r.name.matches(System.getProperty("hook.aura.runs", ".*").replace('_', ' '))) { if (++run == RUNS.length) { System.out.println("CARTTEST DONE aura part ok=" + ok); mc.method_1592(); } return; }
        boolean bot = r.mob.equals("bot");
        at++;
        if (at == 1) {
            CartTest.cmd("kill @e[type=!player]");
            CartTest.cmd("fill -8 200 -8 8 206 8 air");
            CartTest.cmd("tp @s 0.5 200 0.5 0 0");
            CartTest.cmd("clear @s");
            CartTest.cmd("item replace entity @s hotbar.0 with " + r.item + "[unbreakable={}]");
            if (r.settings.contains("second")) { CartTest.cmd("item replace entity @s hotbar.4 with diamond_axe"); CartTest.cmd("item replace entity @s hotbar.5 with wooden_sword"); }
            CartTest.cmd("player SlamBot stop");
            CartTest.cmd("tp SlamBot " + (bot ? "0.5 200 -2.5 0 0" : "7.5 200 7.5 0 0"));
            CartTest.cmd("item replace entity SlamBot weapon.offhand with " + (r.settings.contains("shield") ? "shield[unbreakable={}]" : "air"));
            CartTest.cmd("effect give SlamBot instant_health 1 20");
            p.method_31548().method_61496(0);
        }
        if (at == 5) {
            if (r.settings.contains("wall")) CartTest.cmd("fill -3 200 -1 3 205 -1 stone");
            if (!bot) for (String at : r.places.split(",")) {
                String[] d = at.split(" ");
                CartTest.cmd("summon " + r.mob + " " + (0.5 + Double.parseDouble(d[0])) + " 200 " + (0.5 + Double.parseDouble(d[1])) + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:1024f,attributes:[{id:\"max_health\",base:1024},{id:\"knockback_resistance\",base:1}]}");
            }
            if (r.settings.contains("shield")) CartTest.cmd("player SlamBot use continuous");
        }
        if (at == 25) {
            for (String s : new String[]{"Players=true", "Monsters=false", "Other Mobs=false", "Rotate=Always", "Holding=Weapons", "Max Targets=1", "Custom Delay=false", "Auto Switch=false", "Swap Back=false", "Shield Mode=Break", "Field Of View=360", "Prefer Crits=false"}) set(aura, s.split("=")[0], s.split("=")[1]);
            for (String s : r.settings.split(" ")) if (s.contains("=")) set(aura, s.split("=")[0].replace('_', ' '), s.split("=")[1]);
            health.clear();
            hurt.clear();
            hits = turnedServer = 0;
            yaw = p.method_36454();
            pitch = p.method_36455();
            viewMoved = false;
            aura.toggle();
        }
        if (r.settings.contains("shield") && at >= 6 && at < 30) for (net.minecraft.class_1297 e : mc.field_1687.method_18112()) if (e instanceof net.minecraft.class_1657 b && b != p)
            when.append(at).append(b.method_6115() ? "u" : "-").append(b.method_6039() ? "b" : "-").append(Math.round(b.method_5791())).append(' ');
        if (at > 25) {
            boolean any = false;
            for (class_1297 e : mc.field_1687.method_18112()) {
                if (!(e instanceof class_1309 l) || e == p) continue;
                Float before = health.put(e.method_5628(), l.method_6032());
                if (before == null || l.method_6032() >= before) continue;
                hurt.add(e.method_5628());
                any = true;
            }
            if (any) { hits++; when.append(at - 25).append(' '); }
            if (Math.abs(net.minecraft.class_3532.method_15393(p.method_36454() - yaw)) > 0.01f || Math.abs(p.method_36455() - pitch) > 0.01f) { if (!viewMoved) System.out.println("CARTTEST AURA moved at " + at + " yaw " + yaw + ">" + p.method_36454() + " pitch " + pitch + ">" + p.method_36455()); viewMoved = true; }
            mc.method_1576().execute(() -> { class_3222 s = mc.method_1576().method_3760().method_14566(p.method_5820()); if (s != null) serverYaw = s.method_36454(); });
            if (Math.abs(net.minecraft.class_3532.method_15393(serverYaw - yaw)) > 60) turnedServer++;
        }
        if (at < 125) return;
        aura.toggle();
        int slot = p.method_31548().method_67532();
        boolean good = hits >= r.least && hits <= r.most && hurt.size() == r.many && !viewMoved && (!r.settings.contains("Swap_Back") || slot == 0);
        if (r.name.equals("behind me")) good &= turnedServer > 80;
        if (r.name.equals("no rotation") || r.name.equals("too far")) good &= turnedServer <= 2; // the first look is still the one of the run before
        if (good) ok++;
        System.out.println("CARTTEST AURA " + (good ? "ok   " : "FAIL ") + r.name + ": " + hits + " hits in 5 s on " + hurt.size() + ", server saw us turned " + turnedServer + " of 100 ticks, own view moved " + viewMoved + ", slot " + slot + ", " + KillAuraModule.testState() + ", at " + when);
        at = 0;
        when.setLength(0);
        if (++again < Integer.getInteger("hook.aura.times", 1)) { run--; } else again = 0;
        if (++run == RUNS.length) {
            for (String c : new String[]{"player SlamBot kill", "kill @e[type=!player]", "fill -8 199 -8 8 206 8 air", "effect clear @s", "attribute @s max_health base reset", "clear @s", "difficulty peaceful", "gamerule spawn_mobs true", "gamemode creative"}) CartTest.cmd(c);
            System.out.println("CARTTEST DONE aura ok=" + ok + "/" + run);
            run = 1000;
            mc.method_1592();
        }
    }
}
