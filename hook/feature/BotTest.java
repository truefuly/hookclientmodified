package hook.feature;

import java.util.function.BooleanSupplier;
import net.minecraft.class_310;
import net.minecraft.class_746;
import net.minecraft.class_2338;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_1802;

/** Test only (-Dhook.carttest.only=bots, -Dhook.bots.runs=regex): every bot does its job once in a small scene. */
final class BotTest {
    private record Run(String label, Class<?> kind, int most, String[] scene, Runnable before, BooleanSupplier good) {
    }

    private static int clock, run = -1, at, ok, done, lifeMin;
    private static float foeStart, foeNow;
    private static String last = "";
    private static class_746 me;
    private static final class_310 MC = class_310.method_1551();

    private static <T> T mod(Class<T> c) { for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (c.isInstance(m)) return c.cast(m); return null; }

    private static String block(int x, int y, int z) { return Bot.idOf(MC.field_1687.method_8320(new class_2338(x, y, z))); }

    private static int blocks(int x1, int y1, int z1, int x2, int y2, int z2, String end) {
        int n = 0;
        for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) if (block(x, y, z).endsWith(end)) n++;
        return n;
    }

    private static int have(String id) {
        int n = 0;
        for (int i = 0; i < 36; i++) if (Bot.idOf(me.method_31548().method_5438(i)).equals(id)) n += Bot.amount(me.method_31548().method_5438(i));
        return n;
    }

    private static void on(hook.module.Module m, String name, boolean v) {
        for (var s : m.getSettings()) if (s instanceof hook.module.setting.BooleanSetting b && String.valueOf(s.getName()).equals(name)) b.setValue(v);
    }

    private static class_1309 foe() {
        for (class_1297 e : MC.field_1687.method_18112()) if (e instanceof class_1657 p && p != me) return p;
        for (class_1297 e : MC.field_1687.method_18112()) if (e instanceof class_1309 l && l != me) return l;
        return null;
    }

    private static float hurt() { return foeStart - foeNow; }

    private static String[] fight(String... more) {
        String[] base = {"tp @s 0.5 200 0.5 0 0", "player SlamBot stop", "clear SlamBot", "tp SlamBot 0.5 200 12.5 180 0", "attribute SlamBot max_health base set 1024", "attribute SlamBot knockback_resistance base set 0", "effect give SlamBot instant_health 1 20",
            "item replace entity @s hotbar.0 with diamond_sword", "item replace entity @s hotbar.1 with golden_apple 8", "item replace entity @s hotbar.8 with diamond_axe", "item replace entity @s armor.chest with netherite_chestplate[enchantments={protection:4}]"};
        String[] out = java.util.Arrays.copyOf(base, base.length + more.length);
        System.arraycopy(more, 0, out, base.length, more.length);
        return out;
    }

    private static final Run[] RUNS = {
        new Run("area", WorkBots.AreaMiner.class, 1500, new String[]{"fill -2 200 4 2 203 8 stone", "fill 0 201 5 1 202 6 dirt", "item replace entity @s hotbar.0 with diamond_pickaxe", "item replace entity @s hotbar.1 with diamond_shovel"},
            () -> mod(WorkBots.AreaMiner.class).testArea(new class_2338(-2, 200, 4), new class_2338(2, 203, 8)), () -> blocks(-2, 200, 4, 2, 203, 8, "air") == 100),
        new Run("pit", WorkBots.AreaMiner.class, 1500, new String[]{"fill -3 195 3 3 199 9 stone", "item replace entity @s hotbar.0 with diamond_pickaxe", "item replace entity @s hotbar.1 with diamond_shovel", "item replace entity @s hotbar.2 with cobblestone 32"},
            () -> mod(WorkBots.AreaMiner.class).testArea(new class_2338(-1, 196, 4), new class_2338(2, 199, 7)), () -> blocks(-1, 196, 4, 2, 199, 7, "air") == 64),
        new Run("chest", WorkBots.AreaMiner.class, 900, new String[]{"fill -1 200 4 1 201 5 stone", "setblock 6 200 2 chest", "setblock -6 200 2 barrel", "item replace entity @s hotbar.0 with diamond_pickaxe", "FILL"},
            () -> mod(WorkBots.AreaMiner.class).testArea(new class_2338(-1, 200, 4), new class_2338(1, 201, 5)), () -> blocks(-1, 200, 4, 1, 201, 5, "air") == 12 && have("gravel") == 0),
        new Run("ore", WorkBots.OreMiner.class, 1200, new String[]{"fill -4 200 4 4 204 12 stone", "setblock 0 201 4 diamond_ore", "setblock 1 201 4 diamond_ore", "setblock 2 200 12 deepslate_diamond_ore", "setblock 4 202 8 emerald_ore", "setblock 0 202 8 diamond_ore", "item replace entity @s hotbar.0 with diamond_pickaxe"},
            () -> on(mod(WorkBots.OreMiner.class), "Only Visible Ores", false), () -> blocks(-4, 200, 4, 4, 204, 12, "_ore") == 0 && have("diamond") >= 3),
        new Run("climb", WorkBots.OreMiner.class, 900, new String[]{"setblock 2 209 5 diamond_ore", "setblock -4 206 9 diamond_ore", "setblock 6 212 10 diamond_ore", "item replace entity @s hotbar.0 with diamond_pickaxe", "item replace entity @s hotbar.1 with cobblestone 64"},
            null, () -> block(2, 209, 5).equals("air") && block(-4, 206, 9).equals("air") && block(6, 212, 10).equals("air")),
        new Run("hole", WorkBots.OreMiner.class, 900, new String[]{"fill -3 195 -3 3 198 3 stone", "fill 0 196 0 0 199 0 air", "tp @s 0.5 196 0.5", "setblock 6 200 6 diamond_ore", "setblock 6 199 6 stone", "item replace entity @s hotbar.0 with diamond_pickaxe"}, null, () -> block(6, 200, 6).equals("air")),
        new Run("moat", WorkBots.OreMiner.class, 900, new String[]{"fill -12 199 4 12 199 7 water", "fill -12 198 3 12 198 8 stone", "fill -3 199 14 3 199 18 lava", "fill -3 198 14 3 198 18 stone", "setblock 0 200 20 diamond_ore", "setblock -4 200 16 gold_ore", "item replace entity @s hotbar.0 with diamond_pickaxe"}, null, () -> block(0, 200, 20).equals("air") && block(-4, 200, 16).equals("air")),
        new Run("lava", WorkBots.OreMiner.class, 1100, new String[]{"fill -10 200 2 10 207 34 stone", "fill -1 200 10 1 202 12 lava", "fill -2 200 20 0 201 21 lava", "item replace entity @s hotbar.0 with diamond_pickaxe"}, null, () -> me.method_23321() > 24),
        new Run("duel", FightBots.SwordBot.class, 500, fight("difficulty normal", "item replace entity SlamBot weapon.mainhand with iron_sword", "player SlamBot attack interval 13", "player SlamBot move forward", "player SlamBot sprint"), null, () -> hurt() > 90),
        new Run("duel smp", FightBots.SmpBot.class, 700, fight("difficulty normal", "item replace entity SlamBot weapon.mainhand with diamond_axe", "player SlamBot attack interval 22", "player SlamBot move forward", "item replace entity @s hotbar.3 with splash_potion[potion_contents={potion:strong_healing}]", "item replace entity @s hotbar.4 with splash_potion[potion_contents={potion:strong_healing}]"), null, () -> hurt() > 50),
        new Run("run", WorkBots.OreMiner.class, 170, new String[]{"setblock 16 200 26 diamond_ore", "fill 5 200 9 5 203 9 dark_oak_log", "fill 9 200 14 9 203 14 dark_oak_log", "fill 11 200 20 11 203 20 dark_oak_log", "item replace entity @s hotbar.0 with diamond_pickaxe"}, () -> mod(WorkBots.OreMiner.class).testRange(64), () -> Math.hypot(me.method_23317() - 16.5, me.method_23321() - 26.5) < 5),
        new Run("tunnel", WorkBots.OreMiner.class, 500, new String[]{"fill -8 200 2 8 207 40 stone", "item replace entity @s hotbar.0 with diamond_pickaxe"}, null, () -> me.method_23321() > 12),
        new Run("tree", WorkBots.TreeFarmer.class, 1300, new String[]{"fill -8 199 -8 8 199 14 grass_block", "place feature oak 0 200 6", "place feature birch 5 200 9", "item replace entity @s hotbar.0 with diamond_axe", "item replace entity @s hotbar.1 with oak_sapling 4", "item replace entity @s hotbar.2 with birch_sapling 4"},
            null, () -> blocks(-8, 200, -4, 12, 212, 15, "_log") == 0 && block(0, 200, 6).equals("oak_sapling") && block(5, 200, 9).equals("birch_sapling") && have("oak_log") >= 3),
        new Run("trader", WorkBots.VillagerTrader.class, 700, new String[]{"summon villager 5.5 200 6.5 {NoAI:1b,VillagerData:{profession:farmer,level:2,type:plains},Offers:{Recipes:[{buy:{id:wheat,count:20},sell:{id:emerald,count:1},maxUses:16,uses:0,rewardExp:1b,xp:1,priceMultiplier:0.05f}]}}",
            "summon villager -5.5 200 6.5 {NoAI:1b,VillagerData:{profession:farmer,level:2,type:plains},Offers:{Recipes:[{buy:{id:carrot,count:22},sell:{id:emerald,count:1},maxUses:16,uses:0,rewardExp:1b,xp:1,priceMultiplier:0.05f}]}}",
            "item replace entity @s hotbar.0 with wheat 64", "item replace entity @s hotbar.1 with wheat 64", "item replace entity @s hotbar.2 with carrot 64"}, null, () -> have("emerald") >= 8),
        new Run("alert", ScoutBots.BaseAlert.class, 100, new String[]{"tp SlamBot 0.5 200 30.5 180 0"}, null, () -> mod(ScoutBots.BaseAlert.class).testAlerts() == 1),
        new Run("anchor", ScoutBots.AnchorHunter.class, 200, new String[]{"setblock 4 200 9 respawn_anchor[charges=2]", "setblock -4 200 9 respawn_anchor", "setblock -6 200 6 red_bed[part=foot,facing=north]", "setblock -6 200 5 red_bed[part=head,facing=north]"}, null, () -> mod(ScoutBots.AnchorHunter.class).testFound() >= 3),
        new Run("sword", FightBots.SwordBot.class, 400, fight(), null, () -> hurt() > 60),
        new Run("sword wall", FightBots.SwordBot.class, 500, fight("fill -8 200 6 8 202 6 stone", "fill 7 200 6 7 202 6 air"), null, () -> hurt() > 40),
        new Run("sword mob", FightBots.SwordBot.class, 500, new String[]{"item replace entity @s hotbar.0 with diamond_sword", "difficulty normal", "summon zombie 4.5 200 8.5 {IsBaby:0b}", "tp SlamBot 0.5 200 -400"}, () -> on(mod(FightBots.SwordBot.class), "Fight Mobs", true), () -> foe() == null),
        new Run("mace", FightBots.MaceBot.class, 400, fight("item replace entity @s hotbar.2 with mace", "item replace entity @s hotbar.3 with wind_charge 64"), null, () -> hurt() > 80),
        new Run("uhc", FightBots.UhcBot.class, 400, fight("item replace entity @s hotbar.2 with fishing_rod", "item replace entity @s hotbar.3 with lava_bucket", "item replace entity @s hotbar.4 with water_bucket"), null, () -> hurt() > 60 && have("lava_bucket") + have("water_bucket") == 2),
        new Run("smp", FightBots.SmpBot.class, 400, fight("clear @s netherite_chestplate", "item replace entity @s hotbar.2 with netherite_helmet[enchantments={protection:4}]", "item replace entity @s hotbar.3 with splash_potion[potion_contents={potion:strength}]", "item replace entity @s hotbar.4 with splash_potion[potion_contents={potion:healing}]", "item replace entity @s hotbar.5 with ender_pearl 4"), null,
            () -> hurt() > 60 && !Bot.blank(me.method_6118(class_1304.field_6169)) && have("splash_potion") <= 1),
        new Run("crystal", FightBots.CrystalBot.class, 400, fight("difficulty normal", "fill -8 199 -8 8 199 20 bedrock", "item replace entity @s hotbar.2 with end_crystal 64", "item replace entity @s hotbar.3 with obsidian 64", "item replace entity @s inventory.0 with totem_of_undying", "item replace entity @s armor.head with netherite_helmet[enchantments={protection:4}]", "item replace entity @s armor.legs with netherite_leggings[enchantments={protection:4}]", "item replace entity @s armor.feet with netherite_boots[enchantments={protection:4}]"), null,
            () -> hurt() > 100 && Bot.is(me.method_6079(), class_1802.field_8288)),
        new Run("crystal obsidian", FightBots.CrystalBot.class, 400, fight("difficulty normal", "item replace entity @s hotbar.2 with end_crystal 64", "item replace entity @s hotbar.3 with obsidian 64", "item replace entity @s armor.head with netherite_helmet[enchantments={protection:4}]", "item replace entity @s armor.legs with netherite_leggings[enchantments={protection:4}]", "item replace entity @s armor.feet with netherite_boots[enchantments={protection:4}]"), null, () -> hurt() > 60),
        new Run("pilot", ScoutBots.ElytraPilot.class, 1500, new String[]{"item replace entity @s armor.chest with elytra", "item replace entity @s hotbar.0 with firework_rocket 64", "fill 30 180 10 60 230 14 stone", "fill 60 180 15 64 215 60 stone"}, () -> mod(ScoutBots.ElytraPilot.class).testTarget(250, 180),
            () -> !mod(ScoutBots.ElytraPilot.class).isEnabled() && Math.hypot(me.method_23317() - 250, me.method_23321() - 180) < 40 && me.method_24828()),
        new Run("finder", ScoutBots.ElytraFinder.class, 300, new String[]{"execute in the_end run tp @s 300.5 100 300.5", "WAIT", "fill 296 99 296 304 99 304 end_stone", "effect give @s slow_falling 4", "effect give @s resistance 4 4", "tp @s 300.5 100 300.5", "setblock 330 104 330 end_stone", "setblock 330 104 331 dragon_wall_head[facing=south]", "setblock 300 101 320 end_stone", "summon item_frame 300 101 319 {Facing:2b,Item:{id:elytra,count:1}}", "gamemode survival"}, null, () -> mod(ScoutBots.ElytraFinder.class).testFound() == 1),
    };

    private static String state(Object m) {
        try {
            for (Class<?> c = m.getClass(); c != null; c = c.getSuperclass()) for (var x : c.getDeclaredMethods()) if (x.getName().equals("testState")) { x.setAccessible(true); return String.valueOf(x.invoke(m)); }
        } catch (Throwable ignored) { }
        return m instanceof Bot b ? b.doing : "";
    }

    private static int ui;

    /** Every tab of the menu, a running bot and a settings page. */
    private static boolean pictures(class_310 mc) {
        ui++;
        hook.module.Category[] tabs = hook.module.Category.values();
        if (ui == 1) { mod(FightBots.SwordBot.class).toggle(); mod(ScoutBots.BaseAlert.class).toggle(); mc.method_1507(new HookClickGuiScreen()); }
        int n = (ui - 5) / 30;
        if (ui >= 5 && n < tabs.length && mc.field_1755 instanceof HookClickGuiScreen g) {
            if ((ui - 5) % 30 == 0) g.testTab(tabs[n]);
            if ((ui - 5) % 30 == 27) CartTest.shot(mc, "bots_tab_" + tabs[n]);
        }
        int k = ui - 5 - 30 * tabs.length;
        if (k == 0 && mc.field_1755 instanceof HookClickGuiScreen g) g.testPage(mod(WorkBots.AreaMiner.class));
        if (k == 27) CartTest.shot(mc, "bots_page");
        if (k == 29) { mc.method_1507(null); }
        if (k == 40) CartTest.shot(mc, "bots_status");
        if (k == 42) { mod(FightBots.SwordBot.class).toggle(); mod(ScoutBots.BaseAlert.class).toggle(); }
        return k > 45;
    }

    static void tick(class_310 mc, class_746 p) {
        me = p;
        clock++;
        if (clock == 40) {
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (m.isEnabled()) m.toggle();
            for (String c : new String[]{"gamemode creative", "difficulty peaceful", "time set day", "gamerule spawn_mobs false", "gamerule tnt_explodes true", "gamerule block_explosion_drop_decay false", "effect clear @s", "tp @s 0.5 202 0.5 0 0"}) CartTest.cmd(c);
        }
        if (clock == 80) for (String c : new String[]{"fill -20 199 -20 20 199 45 smooth_stone", "playerspawn SlamBot at 0.5 200 40.5"}) CartTest.cmd(c);
        if (clock == 120) CartTest.cmd("gamemode survival SlamBot");
        if (clock < 140) return;
        if (run < 0) { run = 0; at = 0; }
        String only = System.getProperty("hook.bots.runs", ".*").replace('_', ' ');
        while (at == 0 && run < RUNS.length && !RUNS[run].label.matches(only)) run++;
        if (run >= RUNS.length) {
            if (run == 999) return;
            if (only.contains("ui") && !pictures(mc)) return;
            for (String c : new String[]{"execute in overworld run tp @s 0.5 202 0.5", "player SlamBot kill", "kill @e[type=!player]", "fill -20 195 -20 20 203 45 air", "fill -20 204 -20 20 212 45 air", "effect clear @s", "clear @s", "difficulty peaceful", "gamerule spawn_mobs true", "gamemode creative"}) CartTest.cmd(c);
            System.out.println("CARTTEST DONE bots ok=" + ok + "/" + done);
            run = 999;
            mc.method_1592();
            return;
        }
        if (run == 999) return;
        Run r = RUNS[run];
        hook.module.Module m = (hook.module.Module) mod(r.kind);
        at++;
        if (at == 1) for (String c : new String[]{"execute in overworld run tp @s 0.5 200 0.5 0 0", "gamemode survival", "gamemode survival SlamBot", "difficulty peaceful", "player SlamBot stop", "kill @e[type=!player]", "clear @s", "effect clear @s", "attribute @s max_health base set 20", "effect give @s instant_health 1 20", "effect give @s saturation 1 20", "tp SlamBot 0.5 200 40.5 180 0"}) CartTest.cmd(c);
        if (at == 3) for (String c : new String[]{"fill -20 195 -20 20 198 45 air", "fill -20 199 -20 20 199 45 smooth_stone", "fill -20 200 -20 20 207 12 air", "fill -20 200 13 20 207 45 air", "fill -20 208 -20 20 215 12 air", "fill -20 208 13 20 215 45 air", "kill @e[type=item]"}) CartTest.cmd(c);
        if (at == 8) {
            int wait = 0;
            for (String c : r.scene) {
                if (c.equals("WAIT")) { wait = 1; continue; }
                if (wait == 1) continue;
                if (c.equals("FILL")) { for (int i = 0; i < 27; i++) CartTest.cmd("item replace entity @s inventory." + i + " with gravel 64"); for (int i = 1; i < 9; i++) CartTest.cmd("item replace entity @s hotbar." + i + " with gravel 64"); }
                else CartTest.cmd(c);
            }
        }
        int start = 40;
        for (String c : r.scene) if (c.equals("WAIT")) start = 160;
        if (start == 160 && at == 9) CartTest.cmd("gamemode creative");
        if (start == 160 && at == 110) {
            boolean go = false;
            for (String c : r.scene) { if (go) CartTest.cmd("execute in the_end run " + c); if (c.equals("WAIT")) go = true; }
        }
        // the other one keeps coming at us
        if (r.label.startsWith("duel") && at % 4 == 0) CartTest.cmd(String.format(java.util.Locale.ROOT, "player SlamBot look at %.2f %.2f %.2f", p.method_23317(), p.method_23318() + 1.2, p.method_23321()));
        if (at < start) return;
        if (at == start) {
            for (var s : m.getSettings()) if (s instanceof hook.module.setting.BooleanSetting b) b.setValue(b.getDefaultValue());
            if (r.before != null) r.before.run();
            class_1309 f = foe();
            foeStart = foeNow = f == null ? 0 : f.method_6032();
            lifeMin = 100;
            Bot.camFrames = 0;
            Bot.camMost = 0;
            System.out.println("CARTTEST BOT   " + r.label + " starts, logs " + blocks(-8, 200, -4, 12, 212, 15, "_log") + ", foe " + (f == null ? "none" : f.method_5820() + (f instanceof class_1657 o && o.method_68878() ? " creative" : "") + " " + Math.round(f.method_23321())));
            m.toggle();
            return;
        }
        class_1309 f = foe();
        if (f != null) foeNow = f.method_6032();
        lifeMin = Math.min(lifeMin, Math.round(p.method_6032()));
        String now = m.isEnabled() ? state(m) : "off";
        if (Boolean.getBoolean("hook.bots.log") && (at - start) % 20 == 0) System.out.println("CARTTEST BOT   " + r.label + " " + (at - start) + ": " + now + " at " + String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", p.method_23317(), p.method_23318(), p.method_23321()) + " " + (m instanceof Bot b ? b.debug() : "") + (m instanceof ScoutBots.AnchorHunter a ? " found " + a.testFound() + " bed " + block(-6, 200, 5) + " " + block(4, 200, 9) + " " + block(-4, 200, 9) : "") + " hold " + Bot.idOf(p.method_6047()) + " head " + Bot.idOf(p.method_6118(class_1304.field_6169)) + " splash " + have("splash_potion") + " strong " + p.method_6059(net.minecraft.class_1294.field_5910));
        if (m.isEnabled()) last = now;
        if (at - start == 60 || at - start == 200) CartTest.shot(mc, "bot_" + r.label.replace(' ', '_') + "_" + (at - start));
        boolean good = at - start > 20 && r.good.getAsBoolean();
        if (!good && at - start < r.most && (p.method_5805())) return;
        if (m.isEnabled()) m.toggle();
        if (!p.method_5805()) p.method_7331();
        done++;
        if (good) ok++;
        System.out.println("CARTTEST BOT " + (good ? "ok   " : "FAIL ") + r.label + " after " + (at - start) / 20.0 + " s: " + last + ", camera " + Bot.camFrames + " moves, biggest " + Math.round(Bot.camMost) + ", foe lost " + Math.round(hurt()) + ", least own health " + lifeMin + ", at " + String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", p.method_23317(), p.method_23318(), p.method_23321()));
        at = 0;
        run++;
    }
}
