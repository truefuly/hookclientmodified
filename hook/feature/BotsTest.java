package hook.feature;

import hook.bots.base.Module;
import hook.bots.base.ModuleRegistry;
import hook.bots.categories.bots.AutoBuilder;
import hook.bots.config.ConfigSetting;
import com.google.gson.JsonParser;
import hook.feature.HookClickGuiScreen;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_1792;
import net.minecraft.class_2338;
import net.minecraft.class_310;
import net.minecraft.class_318;
import net.minecraft.class_746;
import net.minecraft.class_7923;

/** Only with -Dhook.carttest.only=bots: tries every bot in a hidden single player world and prints CARTTEST lines. */
final class BotsTest {
    public static final boolean ON = Boolean.getBoolean("hookbots.test");
    private static final String RUNS = System.getProperty("hook.bots.runs", "").replace('_', ' ');
    private static class_310 mc;
    private static int clock, run, at, ok, done;
    private static int pops, slowest, totemsLeft, gap = -1, turns, still;
    private static float foeStart;
    private static boolean died;
    private static final List<String> SENT = new ArrayList<>();

    private record Run(String label, String bot, int most, String[] scene, String[][] settings, BooleanSupplier good) {
    }

    /** hook.bots.room=true: every bot once in its page, the switch, a check box, a choice, a slider, turning and the arrow keys. */
    private static boolean room() {
        if (!(mc.field_1755 instanceof HookClickGuiScreen g)) {
            if (ui > 60) say("UI room closes with Esc ok");
            return ui > 60;
        }
        if (ui == 2 && System.getProperty("hook.bots.theme") != null) hook.module.modules.client.Hook.theme.setMode(UiPalette.valueOf(System.getProperty("hook.bots.theme")));
        List<hook.module.Module> all = new ArrayList<>(ClientBots.BOTS);
        all.addAll(FightBase.ALL);
        int i = (ui - 40) / 24, t = (ui - 40) % 24;
        if (ui < 40) return false;
        if (i < all.size()) {
            if (t == 0) g.testPage(all.get(i));
            if (t == 6) shotIf(i == 0, "room_in");
            if (t == 22) shot("room_" + all.get(i).getName().toString().replace(' ', '_'));
            return false;
        }
        t = ui - 40 - all.size() * 24;
        hook.module.Module cart = FightBase.ALL.get(1);
        if (t == 0) g.testPage(cart);
        if (t == 20) check("box", cart, "Cobwebs", g.testClick("Cobwebs", 0.95f, 0), "false");
        if (t == 24) check("box back", cart, "Cobwebs", g.testClick("Cobwebs", 0.95f, 1), "true");
        if (t == 28) check("choice", cart, "Kit", g.testClick("Kit", 0.95f, 0), "Bow|Crossbow.*");
        if (t == 32) check("choice back", cart, "Kit", g.testClick("Kit", 0.7f, 0), "Automatic");
        if (t == 36) check("slider", cart, "Fight Range", g.testClick("Fight Range", 0.8f, 0), "(8|9)[0-9].*");
        if (t == 40) check("slider back", cart, "Fight Range", g.testClick("Fight Range", 0.5f, 1), "48.*");
        if (t == 44) g.testPageScroll();
        if (t == 60) shot("room_bottom");
        if (t == 62) { g.method_25404(new net.minecraft.class_11908(265, 0, 0)); }
        if (t == 84) shot("room_key_up");
        if (t == 86) { g.testClick("Fight Range", 0.5f, 5); g.testTab(hook.module.Category.COMBAT); }
        if (t == 100) shot("room_left");
        if (t == 102) g.testTab(hook.module.Category.BOTS);
        if (t == 125) shot("room_again");
        // the mouse: over the column, turning the figure, a click on another bot
        if (t == 127) mouse(618, 392);
        if (t == 140) shot("room_hover");
        if (t == 142) { mouse(740, 400); press(g, true); }
        if (t == 146) mouse(860, 400);
        if (t == 150) press(g, false);
        if (t == 175) shot("room_turned");
        if (t == 177) { mouse(618, 180); press(g, true); press(g, false); }
        if (t == 200) shot("room_clicked");
        if (t == 202) { cart.toggle(); g.testPage(cart); }
        if (t == 230) { shot("room_on"); cart.toggle(); }
        // pictures a second: this page against a plain tab
        if (t == 290) say("UI room fps " + mc.method_47599());
        if (t == 292) g.testTab(hook.module.Category.COMBAT);
        // nothing may stay behind when the page or the whole menu fades out
        if (t >= 292 && t <= 303) shot("fade_page_" + (t - 280));
        if (t >= 352 && t <= 359) shot("fade_menu_" + (t - 340));
        if (t == 350) say("UI tab fps " + mc.method_47599());
        if (t == 352) g.method_25404(new net.minecraft.class_11908(256, 0, 0));
        if (t == 370) say("UI room closes with Esc" + (mc.field_1755 == null ? " ok" : " FAIL"));
        return t > 372;
    }

    private static double mouseX, mouseY;

    /** Where the hidden window thinks its mouse is, in pixels. */
    private static void mouse(double x, double y) {
        try {
            for (String[] f : new String[][]{{"field_1795", "x"}, {"field_1794", "y"}}) {
                var q = net.minecraft.class_312.class.getDeclaredField(f[0]);
                q.setAccessible(true);
                q.setDouble(mc.field_1729, f[1].equals("x") ? x : y);
            }
        } catch (ReflectiveOperationException e) {
            say("UI room mouse FAIL " + e);
        }
        double s = mc.method_22683().method_4495();
        mouseX = x / s;
        mouseY = y / s;
    }

    private static void press(HookClickGuiScreen g, boolean down) {
        var e = new net.minecraft.class_11909(mouseX, mouseY, new net.minecraft.class_11910(0, 0));
        if (down) g.method_25402(e, false);
        else g.method_25406(e);
    }

    private static void shotIf(boolean yes, String name) {
        if (yes) shot(name);
    }

    private static void check(String what, hook.module.Module m, String name, boolean hit, String want) {
        String v = "";
        for (var s : m.getSettings()) if (name.equals(String.valueOf(s.getName()))) v = s instanceof hook.module.setting.BooleanSetting b ? String.valueOf(b.getValue()) : s instanceof hook.module.setting.NumberSetting n ? String.valueOf(n.getValue()) : s instanceof hook.module.setting.ModeSetting<?> k ? String.valueOf(k.getPossibleValues().get(k.getModeIndex())) : s instanceof hook.module.setting.ChoiceSetting q ? q.getModes().get(q.getIndex()) : "?";
        say("UI room " + what + (hit && v.matches(want) ? " ok " : " FAIL ") + v);
    }

    /** The crystal kits: anchors, or an axe against shields instead. */
    private static final String FIFTH = Boolean.getBoolean("hook.duel.axe") ? "netherite_axe" : "respawn_anchor 16";
    private static final boolean SHIELD = Boolean.parseBoolean(System.getProperty("hook.duel.shield", "true"));
    private static final String ARMOR = "item replace entity @s armor.head with netherite_helmet[enchantments={protection:4}]|item replace entity @s armor.chest with netherite_chestplate[enchantments={protection:4}]|item replace entity @s armor.legs with netherite_leggings[enchantments={" + (Boolean.parseBoolean(System.getProperty("hook.duel.blast", "true")) ? "blast_protection" : "protection") + ":4}]|item replace entity @s armor.feet with netherite_boots[enchantments={protection:4}]";
    private static final String FOE = "difficulty normal|tp SlamBot 0.5 200 12.5 180 0|attribute SlamBot max_health base set 1024|effect give SlamBot instant_health 1 20";

    // a block of stone between walls that must stay
    private static final String DIG = "fill -6 200 4 5 204 14 smooth_stone|fill -5 200 4 4 204 13 stone|effect give @s haste 600 1|item replace entity @s hotbar.0 with netherite_pickaxe[enchantments={efficiency:5}]|item replace entity @s hotbar.1 with cobblestone 64|attribute @s max_health base set 20";
    private static final String SHOVEL = "|item replace entity @s hotbar.2 with netherite_shovel[enchantments={efficiency:5}]";
    // sand and gravel in the rock and three layers of it on top, which come down while the bot is digging
    private static final String SAND = DIG + "|fill -5 205 4 4 207 13 gravel|fill -4 203 5 1 204 9 sand|fill 0 201 9 3 203 12 gravel|fill -5 202 11 -3 204 13 sand" + SHOVEL;
    // rock below, a cave through the middle of the area and a deep hole where its floor would be
    private static final String CAVE = "fill -8 190 2 7 199 16 stone|" + DIG + "|fill -3 200 7 2 203 10 air|fill -2 194 7 1 199 10 air|fill 2 201 4 4 202 7 air|fill -5 199 12 -4 197 13 air";
    // two storeys with both
    private static final String TALL = "fill -8 190 2 7 199 16 stone|fill -6 200 4 5 209 14 smooth_stone|fill -5 200 4 4 209 13 stone|fill -3 201 6 1 206 10 air|fill -4 207 5 2 208 12 gravel|fill 2 200 9 3 204 12 sand|fill -2 196 7 0 200 9 air|effect give @s haste 600 1|item replace entity @s hotbar.0 with netherite_pickaxe[enchantments={efficiency:5}]|item replace entity @s hotbar.1 with cobblestone 64|attribute @s max_health base set 20|tp @s 0.5 200 0.5 0 0" + SHOVEL;
    private static final String THREE = "|item replace entity @s hotbar.3 with netherite_pickaxe[custom_name=\"3x3 Drill\",enchantments={efficiency:5}]", FIVE = THREE.replace("3x3", "5x5");

    private static Run dig(String label, int most, String scene, int top, String tool) {
        return new Run(label, "AutoAreaMiner", most, s(scene), new String[][]{{"Corner 1", "\"-5 200 4\""}, {"Corner 2", "\"4 " + top + " 13\""}, {"Pickaxe", "\"" + tool + "\""}}, () -> dug(top));
    }

    private static int drill, hits;

    /** The test world has no drills, so what a server does is done here: the blocks around the broken one go too. */
    private static void drilled(class_2338 at) {
        hits++;
        String name = mc.field_1724.method_6047().method_7964().getString();
        drill = name.startsWith("3x3") ? 1 : name.startsWith("5x5") ? 2 : 0;
        if (drill == 0 || !(mc.field_1765 instanceof net.minecraft.class_3965 h)) return;
        var axis = h.method_17780().method_10166();
        int x = axis == net.minecraft.class_2350.class_2351.field_11048 ? 0 : drill, y = axis == net.minecraft.class_2350.class_2351.field_11052 ? 0 : drill, z = axis == net.minecraft.class_2350.class_2351.field_11051 ? 0 : drill;
        for (String b : new String[]{"stone", "smooth_stone", "sand", "gravel"}) cmd("fill " + (at.method_10263() - x) + " " + (at.method_10264() - y) + " " + (at.method_10260() - z) + " " + (at.method_10263() + x) + " " + (at.method_10264() + y) + " " + (at.method_10260() + z) + " air replace " + b);
    }

    private static String digLast = "";

    /** Tests: which blocks of the current row were left behind, and what the bot looks at. */
    private static void digLog(Module m) {
        class_746 p = mc.field_1724;
        StringBuilder left = new StringBuilder();
        int n = 0;
        for (class_2338 b : class_2338.method_10094(-5, 200, 4, 4, 209, 13)) if (!mc.field_1687.method_8320(b).method_26215() && n++ < 12) left.append(b.method_23854().replace(" ", "")).append(' ');
        String hit = mc.field_1765 instanceof net.minecraft.class_3965 h ? h.method_17783() + " " + h.method_17777().method_23854() : String.valueOf(mc.field_1765);
        String now = "  dig left " + n + (n <= 12 ? " " + left : "") + "| look " + hit + " yaw " + Math.round(p.method_36454()) + " pitch " + Math.round(p.method_36455()) + " held " + p.method_6047() + " key " + mc.field_1690.field_1886.method_1434() + " screen " + mc.field_1755;
        if (!now.equals(digLast)) say(now);
        digLast = now;
    }

    private static int calm, idleFor;

    /** Empty, and it stays empty: nothing more comes down. */
    private static boolean dug(int top) {
        calm = solid(-5, 200, 4, 4, top, 13) > 0 ? 0 : calm + 1;
        if (calm < 60) return false;
        calm = 0;
        say("  dug with " + hits + " hits, walls missing " + (11 * (top - 199) * 2 + 10 * (top - 199) - solid(-6, 200, 4, -6, top, 14) - solid(5, 200, 4, 5, top, 14) - solid(-5, 200, 14, 4, top, 14)));
        return true;
    }

    private static boolean dug() {
        if (solid(-5, 200, 4, 4, 204, 13) > 0) return false;
        say("  dug with " + hits + " hits, walls missing " + (55 + 55 + 60 - solid(-6, 200, 4, -6, 204, 14) - solid(5, 200, 4, 5, 204, 14) - solid(-6, 200, 14, 5, 204, 14)) + ", floor missing " + (100 - solid(-5, 199, 4, 4, 199, 13)));
        return true;
    }

    /** A real fight against another player, equal gear. */
    private static Run duel(String style) {
        String gear = "", sword = "diamond_sword[enchantments={sharpness:5,unbreaking:3}]";
        for (String who : new String[]{"@s", "SlamBot"}) {
            for (String[] a : new String[][]{{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}}) gear += "item replace entity " + who + " armor." + a[0] + " with diamond_" + a[1] + "[enchantments={protection:4},unbreakable={}]|";
            gear += "item replace entity " + who + " hotbar.0 with " + sword + "|attribute " + who + " max_health base set 1024|effect give " + who + " instant_health 1 20|";
        }
        if (style.equals("duelwalk")) return new Run(style, "SwordPvpBot", 3000, s("difficulty normal|gamerule natural_health_regeneration false|forceload add -48 -48 48 48", "GROUND4", "tp @s 0.5 206 0.5 0 0|tp SlamBot 0.5 206 14.5 180 0", gear.substring(0, gear.length() - 1)), null, SparringTest::done);
        return new Run(style, "SwordPvpBot", 3000, s("difficulty normal|gamerule natural_health_regeneration false|forceload add -48 -48 48 48|fill -45 199 -45 45 199 45 smooth_stone|fill -45 200 -45 -45 205 45 barrier|fill 45 200 -45 45 205 45 barrier|fill -45 200 -45 45 205 -45 barrier|fill -45 200 45 45 205 45 barrier|tp SlamBot 0.5 200 9.5 180 0", gear.substring(0, gear.length() - 1)), null, SparringTest::done);
    }

    private static Run[] ALL = {
        new Run("sword", "SwordPvpBot", 500, s(FOE, ARMOR, "item replace entity @s hotbar.0 with diamond_sword"), null, () -> hurt() > 50),
        new Run("duelcrystal", "CrystalPvpBot", 3000, s(FOE, ARMOR, ARMOR.replace("@s", "SlamBot"), "gamerule natural_health_regeneration false|attribute @s max_health base set 1024|effect give @s instant_health 1 20|item replace entity SlamBot hotbar.0 with diamond_sword[enchantments={sharpness:5},unbreakable={}]", "forceload add -48 -48 48 48", "fill -45 199 -45 45 199 45 bedrock", "fill -45 200 -45 -45 219 45 barrier", "fill 45 200 -45 45 219 45 barrier", "fill -45 200 -45 45 219 -45 barrier", "fill -45 200 45 45 219 45 barrier", "item replace entity @s hotbar.0 with netherite_sword", "item replace entity @s hotbar.1 with obsidian 64", "item replace entity @s hotbar.2 with end_crystal 64", "item replace entity @s hotbar.3 with ender_pearl 16", "item replace entity @s hotbar.4 with golden_apple 32", "item replace entity @s hotbar.5 with respawn_anchor 16", "item replace entity @s hotbar.6 with glowstone 64", "item replace entity @s hotbar.7 with totem_of_undying", "item replace entity @s weapon.offhand with totem_of_undying", "item replace entity @s inventory.0 with totem_of_undying"), null, SparringTest::done),
        new Run("duelcpvp1", "CrystalPvpBot", 3000, s("playerspawn SlamBot at 0.5 200 12.5|gamemode survival SlamBot|clear @s|clear SlamBot|kill @e[type=!player]", FOE, ARMOR, ARMOR.replace("@s", "SlamBot"), "gamerule natural_health_regeneration true|attribute @s max_health base set 20|attribute SlamBot max_health base set 20|effect give @s instant_health 1 20|item replace entity SlamBot hotbar.0 with diamond_sword[enchantments={sharpness:5},unbreakable={}]", "forceload add -48 -48 48 48", "GROUND1", "fill -45 200 -45 -45 219 45 barrier", "fill 45 200 -45 45 219 45 barrier", "fill -45 200 -45 45 219 -45 barrier", "fill -45 200 45 45 219 45 barrier", "item replace entity @s hotbar.0 with netherite_sword", "item replace entity @s hotbar.1 with obsidian 64", "item replace entity @s hotbar.2 with end_crystal 64", "item replace entity @s hotbar.3 with ender_pearl 16", "item replace entity @s hotbar.4 with golden_apple 32", "item replace entity @s hotbar.5 with " + FIFTH, "item replace entity @s hotbar.6 with glowstone 64", "" + (SHIELD ? "item replace entity @s hotbar.8 with totem_of_undying|item replace entity @s hotbar.7 with shield" : "item replace entity @s hotbar.7 with totem_of_undying") + "", "item replace entity @s weapon.offhand with totem_of_undying", "item replace entity @s inventory.0 with totem_of_undying", "item replace entity @s inventory.1 with totem_of_undying", "item replace entity @s inventory.2 with totem_of_undying", "item replace entity @s inventory.3 with totem_of_undying", "item replace entity @s inventory.4 with totem_of_undying", "item replace entity @s inventory.5 with totem_of_undying", "item replace entity @s inventory.6 with totem_of_undying", "item replace entity @s inventory.7 with totem_of_undying", "item replace entity @s inventory.8 with totem_of_undying", "item replace entity @s inventory.9 with totem_of_undying", "tp @s 0.5 200 0.5 0 0|tp SlamBot 0.5 200 12.5 180 0", "item replace entity SlamBot weapon.offhand with totem_of_undying"), null, SparringTest::done),
        new Run("duelcpvp2", "CrystalPvpBot", 3000, s("playerspawn SlamBot at 0.5 200 12.5|gamemode survival SlamBot|clear @s|clear SlamBot|kill @e[type=!player]", FOE, ARMOR, ARMOR.replace("@s", "SlamBot"), "gamerule natural_health_regeneration true|attribute @s max_health base set 20|attribute SlamBot max_health base set 20|effect give @s instant_health 1 20|item replace entity SlamBot hotbar.0 with diamond_sword[enchantments={sharpness:5},unbreakable={}]", "forceload add -48 -48 48 48", "GROUND2", "fill -45 200 -45 -45 219 45 barrier", "fill 45 200 -45 45 219 45 barrier", "fill -45 200 -45 45 219 -45 barrier", "fill -45 200 45 45 219 45 barrier", "item replace entity @s hotbar.0 with netherite_sword", "item replace entity @s hotbar.1 with obsidian 64", "item replace entity @s hotbar.2 with end_crystal 64", "item replace entity @s hotbar.3 with ender_pearl 16", "item replace entity @s hotbar.4 with golden_apple 32", "item replace entity @s hotbar.5 with " + FIFTH, "item replace entity @s hotbar.6 with glowstone 64", "" + (SHIELD ? "item replace entity @s hotbar.8 with totem_of_undying|item replace entity @s hotbar.7 with shield" : "item replace entity @s hotbar.7 with totem_of_undying") + "", "item replace entity @s weapon.offhand with totem_of_undying", "item replace entity @s inventory.0 with totem_of_undying", "item replace entity @s inventory.1 with totem_of_undying", "item replace entity @s inventory.2 with totem_of_undying", "item replace entity @s inventory.3 with totem_of_undying", "item replace entity @s inventory.4 with totem_of_undying", "item replace entity @s inventory.5 with totem_of_undying", "item replace entity @s inventory.6 with totem_of_undying", "item replace entity @s inventory.7 with totem_of_undying", "item replace entity @s inventory.8 with totem_of_undying", "item replace entity @s inventory.9 with totem_of_undying", "tp @s 0.5 200 0.5 0 0|tp SlamBot 0.5 200 12.5 180 0", "item replace entity SlamBot weapon.offhand with totem_of_undying"), null, SparringTest::done),
        new Run("duelcpvp3", "CrystalPvpBot", 3000, s("playerspawn SlamBot at 0.5 200 12.5|gamemode survival SlamBot|clear @s|clear SlamBot|kill @e[type=!player]", FOE, ARMOR, ARMOR.replace("@s", "SlamBot"), "gamerule natural_health_regeneration true|attribute @s max_health base set 20|attribute SlamBot max_health base set 20|effect give @s instant_health 1 20|item replace entity SlamBot hotbar.0 with diamond_sword[enchantments={sharpness:5},unbreakable={}]", "forceload add -48 -48 48 48", "GROUND3", "fill -45 200 -45 -45 219 45 barrier", "fill 45 200 -45 45 219 45 barrier", "fill -45 200 -45 45 219 -45 barrier", "fill -45 200 45 45 219 45 barrier", "item replace entity @s hotbar.0 with netherite_sword", "item replace entity @s hotbar.1 with obsidian 64", "item replace entity @s hotbar.2 with end_crystal 64", "item replace entity @s hotbar.3 with ender_pearl 16", "item replace entity @s hotbar.4 with golden_apple 32", "item replace entity @s hotbar.5 with " + FIFTH, "item replace entity @s hotbar.6 with glowstone 64", "" + (SHIELD ? "item replace entity @s hotbar.8 with totem_of_undying|item replace entity @s hotbar.7 with shield" : "item replace entity @s hotbar.7 with totem_of_undying") + "", "item replace entity @s weapon.offhand with totem_of_undying", "item replace entity @s inventory.0 with totem_of_undying", "item replace entity @s inventory.1 with totem_of_undying", "item replace entity @s inventory.2 with totem_of_undying", "item replace entity @s inventory.3 with totem_of_undying", "item replace entity @s inventory.4 with totem_of_undying", "item replace entity @s inventory.5 with totem_of_undying", "item replace entity @s inventory.6 with totem_of_undying", "item replace entity @s inventory.7 with totem_of_undying", "item replace entity @s inventory.8 with totem_of_undying", "item replace entity @s inventory.9 with totem_of_undying", "tp @s 0.5 192 1.5 0 0|tp SlamBot 0.5 192 11.5 180 0", "item replace entity SlamBot weapon.offhand with totem_of_undying"), null, SparringTest::done),
        new Run("duelcpvp4", "CrystalPvpBot", 3000, s("playerspawn SlamBot at 0.5 200 12.5|gamemode survival SlamBot|clear @s|clear SlamBot|kill @e[type=!player]", FOE, ARMOR, ARMOR.replace("@s", "SlamBot"), "gamerule natural_health_regeneration true|attribute @s max_health base set 20|attribute SlamBot max_health base set 20|effect give @s instant_health 1 20|item replace entity SlamBot hotbar.0 with diamond_sword[enchantments={sharpness:5},unbreakable={}]", "forceload add -48 -48 48 48", "GROUND4", "fill -45 200 -45 -45 219 45 barrier", "fill 45 200 -45 45 219 45 barrier", "fill -45 200 -45 45 219 -45 barrier", "fill -45 200 45 45 219 45 barrier", "item replace entity @s hotbar.0 with netherite_sword", "item replace entity @s hotbar.1 with obsidian 64", "item replace entity @s hotbar.2 with end_crystal 64", "item replace entity @s hotbar.3 with ender_pearl 16", "item replace entity @s hotbar.4 with golden_apple 32", "item replace entity @s hotbar.5 with " + FIFTH, "item replace entity @s hotbar.6 with glowstone 64", "" + (SHIELD ? "item replace entity @s hotbar.8 with totem_of_undying|item replace entity @s hotbar.7 with shield" : "item replace entity @s hotbar.7 with totem_of_undying") + "", "item replace entity @s weapon.offhand with totem_of_undying", "item replace entity @s inventory.0 with totem_of_undying", "item replace entity @s inventory.1 with totem_of_undying", "item replace entity @s inventory.2 with totem_of_undying", "item replace entity @s inventory.3 with totem_of_undying", "item replace entity @s inventory.4 with totem_of_undying", "item replace entity @s inventory.5 with totem_of_undying", "item replace entity @s inventory.6 with totem_of_undying", "item replace entity @s inventory.7 with totem_of_undying", "item replace entity @s inventory.8 with totem_of_undying", "item replace entity @s inventory.9 with totem_of_undying", "tp @s 0.5 206 0.5 0 0|tp SlamBot 0.5 206 12.5 180 0", "item replace entity SlamBot weapon.offhand with totem_of_undying"), null, SparringTest::done),
        duel("duelrush"), duel("duelcrit"), duel("duelspace"), duel("duelselect"), duel("duelmixed"), duel("duelwalk"),
        new Run("crystal", "CrystalPvpBot", 700, s(FOE, ARMOR, "fill -12 199 -8 12 199 24 bedrock", "item replace entity @s hotbar.0 with netherite_sword", "item replace entity @s hotbar.1 with obsidian 64", "item replace entity @s hotbar.2 with end_crystal 64", "item replace entity @s hotbar.3 with ender_pearl 16", "item replace entity @s hotbar.4 with golden_apple 32", "item replace entity @s hotbar.5 with respawn_anchor 16", "item replace entity @s hotbar.6 with glowstone 64", "item replace entity @s hotbar.7 with totem_of_undying", "item replace entity @s weapon.offhand with totem_of_undying", "item replace entity @s inventory.0 with totem_of_undying"), null, () -> hurt() > 60),
        // somebody 110 blocks away: he sees them and gets there
        new Run("far", "CrystalPvpBot", 1200, s(FOE, ARMOR, "forceload add -4 -4 4 130", "fill -4 199 -4 4 199 130 smooth_stone", "fill -4 200 13 4 205 130 air", "item replace entity @s hotbar.0 with netherite_sword|item replace entity @s hotbar.1 with obsidian 64|item replace entity @s hotbar.2 with end_crystal 64|item replace entity @s hotbar.3 with ender_pearl 16|item replace entity @s weapon.offhand with totem_of_undying", "tp @s 0.5 200 0.5 0 0|tp SlamBot 0.5 200 110.5 180 0"), null, () -> foe() != null && mc.field_1724.method_5739(foe()) < 5),
        // invisible: with armor an enemy, without armor nobody, also with a sword in the hand
        new Run("unseen", "CrystalPvpBot", 200, s(FOE, ARMOR, "effect give SlamBot invisibility 600 0 true|item replace entity SlamBot weapon.mainhand with diamond_sword", "item replace entity @s hotbar.0 with netherite_sword|item replace entity @s hotbar.1 with obsidian 64|item replace entity @s hotbar.2 with end_crystal 64|item replace entity @s hotbar.3 with ender_pearl 16|item replace entity @s weapon.offhand with totem_of_undying", "tp SlamBot 0.5 200 8.5 180 0"), null, () -> at > 230 && state(bot("CrystalPvpBot")).contains("target=null") && hurt() < 1),
        new Run("unseensword", "SwordPvpBot", 200, s(FOE, "effect give SlamBot invisibility 600 0 true|item replace entity SlamBot weapon.mainhand with diamond_sword", "item replace entity @s hotbar.0 with netherite_sword", "tp SlamBot 0.5 200 6.5 180 0"), null, () -> at > 230 && hurt() < 1),
        new Run("seenarmor", "CrystalPvpBot", 400, s(FOE, ARMOR, ARMOR.replace("@s", "SlamBot"), "item replace entity @s hotbar.0 with netherite_sword|item replace entity @s hotbar.1 with obsidian 64|item replace entity @s hotbar.2 with end_crystal 64|item replace entity @s hotbar.3 with ender_pearl 16|item replace entity @s weapon.offhand with totem_of_undying", "tp SlamBot 0.5 200 8.5 180 0"), null, () -> hurt() > 5),
        new Run("unseenarmor", "CrystalPvpBot", 400, s(FOE, ARMOR, ARMOR.replace("@s", "SlamBot"), "effect give SlamBot invisibility 600 0 true", "item replace entity @s hotbar.0 with netherite_sword|item replace entity @s hotbar.1 with obsidian 64|item replace entity @s hotbar.2 with end_crystal 64|item replace entity @s hotbar.3 with ender_pearl 16|item replace entity @s weapon.offhand with totem_of_undying", "tp SlamBot 0.5 200 8.5 180 0"), null, () -> hurt() > 5),
        new Run("loot", "CrystalPvpBot", 1000, s("difficulty normal|gamemode survival SlamBot|clear @s|clear SlamBot|kill @e[type=!player]|gamerule natural_health_regeneration true|attribute SlamBot max_health base set 20|fill -30 199 -30 30 199 30 smooth_stone|tp @s 0.5 200 0.5 0 0|tp SlamBot 0.5 200 9.5 180 0", ARMOR.replace("enchantments={", "damage=300,enchantments={mending:1,"), "item replace entity @s hotbar.0 with netherite_sword", "item replace entity @s hotbar.1 with obsidian 9", "item replace entity @s hotbar.2 with end_crystal 9", "item replace entity @s hotbar.3 with ender_pearl 4", "item replace entity @s hotbar.4 with golden_apple 4", "item replace entity @s hotbar.7 with shield", "item replace entity @s weapon.offhand with totem_of_undying", "item replace entity @s inventory.3 with totem_of_undying", "item replace entity @s inventory.8 with end_crystal 40", "item replace entity @s inventory.9 with obsidian 40", "item replace entity @s inventory.5 with experience_bottle 64", "item replace entity @s inventory.6 with experience_bottle 64", "item replace entity SlamBot inventory.0 with totem_of_undying", "item replace entity SlamBot inventory.1 with totem_of_undying", "item replace entity SlamBot inventory.2 with totem_of_undying", "item replace entity SlamBot inventory.3 with totem_of_undying", "item replace entity SlamBot inventory.4 with totem_of_undying", "item replace entity SlamBot inventory.5 with end_crystal 64", "item replace entity SlamBot inventory.6 with obsidian 64", "item replace entity SlamBot inventory.7 with golden_apple 16", "item replace entity SlamBot inventory.8 with ender_pearl 16", "item replace entity SlamBot inventory.9 with cobblestone 64"), null, BotsTest::looted),
        new Run("totem", "CrystalPvpBot", 700, s(FOE, ARMOR, "fill -12 199 -8 12 199 24 bedrock", "item replace entity @s hotbar.0 with netherite_sword", "item replace entity @s hotbar.1 with obsidian 64", "item replace entity @s hotbar.2 with end_crystal 64", "item replace entity @s weapon.offhand with totem_of_undying", "item replace entity @s hotbar.8 with totem_of_undying", "item replace entity @s inventory.0 with totem_of_undying", "item replace entity @s inventory.1 with totem_of_undying", "item replace entity @s inventory.2 with totem_of_undying", "item replace entity @s inventory.3 with totem_of_undying", "item replace entity @s inventory.4 with totem_of_undying", "item replace entity @s inventory.5 with totem_of_undying"), null, () -> pops >= 6 && gap < 0 && slowest <= 8),
        new Run("miner", "AutoAreaMiner", 2600, s("fill -2 200 4 2 202 8 stone", "item replace entity @s hotbar.0 with netherite_pickaxe[enchantments={efficiency:5}]", "item replace entity @s hotbar.1 with cobblestone 64"), new String[][]{{"Pickaxe", "\"Normal Pickaxe\""}, {"Corner 1", "\"-2 200 4\""}, {"Corner 2", "\"2 202 8\""}}, () -> solid(-2, 200, 4, 2, 202, 8) == 0),
        new Run("dighand", "AutoAreaMiner", 2600, s(DIG), new String[][]{{"Corner 1", "\"-5 200 4\""}, {"Corner 2", "\"4 204 13\""}, {"Pickaxe", "\"Normal Pickaxe\""}}, BotsTest::dug),
        new Run("digthree", "AutoAreaMiner", 1700, s(DIG + "|item replace entity @s hotbar.3 with netherite_pickaxe[custom_name=\"3x3 Drill\",enchantments={efficiency:5}]"), new String[][]{{"Corner 1", "\"-5 200 4\""}, {"Corner 2", "\"4 204 13\""}, {"Pickaxe", "\"3x3 Drill\""}}, BotsTest::dug),
        new Run("digfive", "AutoAreaMiner", 1700, s(DIG + "|item replace entity @s hotbar.3 with netherite_pickaxe[custom_name=\"5x5 Drill\",enchantments={efficiency:5}]"), new String[][]{{"Corner 1", "\"-5 200 4\""}, {"Corner 2", "\"4 204 13\""}, {"Pickaxe", "\"5x5 Drill\""}}, BotsTest::dug),
        dig("digsandhand", 7000, SAND, 204, "Normal Pickaxe"), dig("digsandthree", 5000, SAND + THREE, 204, "3x3 Drill"), dig("digsandfive", 5000, SAND + FIVE, 204, "5x5 Drill"),
        dig("digcavehand", 4000, CAVE, 204, "Normal Pickaxe"), dig("digcavethree", 3000, CAVE + THREE, 204, "3x3 Drill"), dig("digcavefive", 3000, CAVE + FIVE, 204, "5x5 Drill"),
        dig("digtallhand", 7000, TALL, 209, "Normal Pickaxe"), dig("digtallthree", 5000, TALL + THREE, 209, "3x3 Drill"), dig("digtallfive", 5000, TALL + FIVE, 209, "5x5 Drill"),
        new Run("pistons", "AutoBuilder", 2400, s("clear @s", "item replace entity @s hotbar.0 with cobblestone 64", "item replace entity @s hotbar.1 with oak_planks 64", "item replace entity @s hotbar.2 with dirt 64", "item replace entity @s hotbar.3 with piston 64", "item replace entity @s hotbar.4 with observer 64", "item replace entity @s hotbar.5 with dropper 64", "item replace entity @s hotbar.6 with dispenser 64", "tp @s 3.5 200 3.5 0 0", "BUILD"), null, () -> solid(-8, 200, -8, 16, 206, 16) >= 55),
        // a pond, a field with a water hole, a well and two waterlogged blocks (hook.bots.house=water.litematic); buckets: hook.bots.buckets
        new Run("water", "AutoBuilder", 3600, s("clear @s", "item replace entity @s hotbar.0 with cobblestone 64", "item replace entity @s hotbar.1 with oak_planks 64", "item replace entity @s hotbar.2 with dirt 64", "item replace entity @s hotbar.3 with cobblestone_stairs 8", "item replace entity @s hotbar.4 with cobblestone_slab 8", "item replace entity @s inventory.0 with cobblestone 64", "item replace entity @s inventory.1 with cobblestone 64", "give @s water_bucket " + Integer.getInteger("hook.bots.buckets", 8), "tp @s 3.5 200 3.5 0 0", "BUILD"), null, () -> water() >= 8 && solid(-8, 200, -8, 16, 206, 16) >= 134),
        // a whole farm out of chests (hook.bots.house=farm.litematic, hook.bots.farm=commands that fill the chests); at the end the world is written to farm_world.txt
        new Run("farm", "AutoBuilder", Integer.getInteger("hook.bots.farmticks", 24000), s("clear @s", "FARM", "item replace entity @s hotbar.0 with netherite_pickaxe[enchantments={efficiency:5}]", "item replace entity @s hotbar.1 with netherite_axe[enchantments={efficiency:5}]", "item replace entity @s hotbar.2 with netherite_shovel[enchantments={efficiency:5}]", "tp @s 1.5 200 0.5 0 0", "BUILD"), null, BotsTest::farmed),
        new Run("builder", "AutoBuilder", 1500, s("item replace entity @s hotbar.0 with cobblestone 64", "item replace entity @s hotbar.1 with oak_planks 64", "item replace entity @s hotbar.2 with dirt 64", "tp @s 3.5 200 3.5 0 0", "BUILD"), null, () -> solid(-8, 200, -8, 16, 206, 16) >= 55),
        // nothing on the player, everything in two chests: how it works on servers without an auction house
        new Run("chests", "AutoBuilder", 2400, s("clear @s", "setblock 3 200 -12 chest", "setblock 6 200 -12 barrel", "item replace block 3 200 -12 container.0 with cobblestone 64", "item replace block 3 200 -12 container.5 with dirt 64", "item replace block 6 200 -12 container.3 with oak_planks 64", "tp @s 3.5 200 3.5 0 0", "BUILD"), null, () -> solid(-8, 200, -8, 16, 206, 16) >= 55),
        new Run("villager", "VillagerTradeBot", 900, s("summon villager 0.5 200 3.5 {NoAI:1b,VillagerData:{profession:farmer,level:2,type:plains},Offers:{Recipes:[{buy:{id:wheat,count:20},sell:{id:emerald,count:1},maxUses:16,uses:0,rewardExp:1b,xp:1,priceMultiplier:0.05f}]}}", "item replace entity @s inventory.0 with wheat 64", "item replace entity @s inventory.1 with wheat 64", "TRADE"), null, () -> have("emerald") > 0),
        new Run("spawner", "SpawnerProtect", 500, s("setblock 0 200 3 spawner", "item replace entity @s hotbar.0 with netherite_pickaxe[enchantments={silk_touch:1,efficiency:5}]", "tp SlamBot 0.5 200 14.5 180 0"), null, () -> solid(0, 200, 3, 0, 200, 3) == 0),
        new Run("pilot", "AutoElytraPilot", 2400, s("spreadplayers 60 60 0 5 false @s", "item replace entity @s armor.chest with elytra", "item replace entity @s hotbar.0 with firework_rocket 64", "item replace entity @s hotbar.1 with firework_rocket 64"), new String[][]{{"Destination", "\"700 0\""}, {"Auto Buy Rockets", "false"}, {"Auto Mending", "false"}, {"Auto Buy XP Bottles", "false"}, {"Log Off On Arrival", "false"}}, () -> Math.hypot(mc.field_1724.method_23317() - 700, mc.field_1724.method_23321()) < 25 && mc.field_1724.method_24828()),
        new Run("finder", "AutoElytraFinder", 900, s("END", "item replace entity @s armor.chest with elytra", "item replace entity @s hotbar.0 with firework_rocket 64", "item replace entity @s hotbar.1 with firework_rocket 64", "item replace entity @s hotbar.2 with netherite_pickaxe"), new String[][]{{"Auto Mending", "false"}}, () -> mc.field_1724.method_6128() && Math.hypot(mc.field_1724.method_23317() - 1500, mc.field_1724.method_23321() - 1500) > 150),
    };

    private BotsTest() {
    }

    // the 150 fights of ArenaTest follow the others
    static {
        List<Run> more = new ArrayList<>(List.of(ALL));
        for (String n : ArenaTest.names()) more.add(new Run(n, "CrystalPvpBot", 3000, s(ArenaTest.scene(n)), null, SparringTest::done));
        ALL = more.toArray(new Run[0]);
    }

    private static String[] s(String... parts) {
        List<String> out = new ArrayList<>();
        for (String p : parts) for (String c : p.split("\\|")) if (!MirrorTest.HOST || !c.startsWith("playerspawn")) out.add(c);
        return out.toArray(new String[0]);
    }

    private static boolean sent(String word) {
        for (String c : SENT) if (c.equals(word) || c.startsWith(word + " ")) return true;
        return false;
    }

    private static void say(String t) {
        System.out.println("CARTTEST BOT " + t);
    }

    private static boolean own;
    private static float yaw0, turn0, jerk, jerkSum;

    /** Totem popped: how many ticks the off hand stays empty. Flying: how softly the view turns. */
    private static void watch(class_746 p, Run r, int t) {
        if (t == 1) hits = 0;
        if (t == 1) { pops = slowest = totemsLeft = 0; gap = -1; turns = still = 0; jerk = jerkSum = turn0 = 0; }
        if (r.label.equals("totem")) {
            boolean has = p.method_6079().method_31574(net.minecraft.class_1802.field_8288);
            int all = (int)has(net.minecraft.class_1802.field_8288);
            if (all < totemsLeft) { pops += totemsLeft - all; say("  popped in the " + (has ? "main" : "off") + " hand, " + pops); } // he often holds two, then the one in the main hand goes first
            totemsLeft = all;
            if (!has && gap < 0) gap = 0;
            else if (!has) gap++;
            else if (gap >= 0) { slowest = Math.max(slowest, gap + 1); say("  pop " + pops + " re-totem after " + (gap + 1) * 50 + " ms, left " + have("totem_of_undying") + ", slot 9 " + p.method_31548().method_5438(8)); gap = -1; }
            if (t % 50 == 30 && has) cmd("damage @s 1000 magic");
        }
        if (p.method_6128()) {
            float turn = net.minecraft.class_3532.method_15393(p.method_36454() - yaw0), change = Math.abs(turn - turn0);
            if (turns++ > 2) { jerk = Math.max(jerk, change); jerkSum += change; if (turn == 0) still++; }
            turn0 = turn;
            if (turns % 400 == 0) say(String.format(Locale.ROOT, "  view: biggest change of turn speed %.1f, average %.2f, perfectly still %d%%", jerk, jerkSum / turns, still * 100 / turns));
        }
        yaw0 = p.method_36454();
    }

    private static void cmd(String c) {
        own = true;
        if (mc.method_1562() != null) mc.method_1562().method_45730(c);
        own = false;
    }

    private static boolean gone;
    private static int goneId;
    private static double goneZ;
    private static int bottles, bottlesFrom, bottleTicks, bottleLast = -1;

    private static int has(net.minecraft.class_1792 item) {
        int n = 0;
        for (int i = 0; i < 41; i++) { var x = mc.field_1724.method_31548().method_5438(i); if (x.method_31574(item)) n += x.method_7947(); }
        return n;
    }

    /** Killed someone: is the kit full again and the armour whole? */
    private static boolean looted() {
        if (at < 53) { gone = false; goneId = -1; bottles = bottlesFrom = bottleTicks = 0; bottleLast = -1; }
        class_1309 f = foe();
        if ((at < 53 || goneId < 1) && f != null) goneId = f.method_5628();
        if (at > 53 && f != null && goneId > 0 && f.method_5628() != goneId || at > 53 && f != null && (f.method_6032() <= 0 || f.method_23321() > 36 && goneZ < 32)) { if (!gone) say("  gone at " + at + " id " + goneId + " now " + (f == null ? "-" : f.method_5628() + " health " + f.method_6032())); gone = true; }
        if (f != null) { goneZ = f.method_23321(); }
        if (gone) cmd("gamemode spectator SlamBot");
        int xp = has(net.minecraft.class_1802.field_8287), worn = 0;
        for (var slot : new net.minecraft.class_1304[]{net.minecraft.class_1304.field_6169, net.minecraft.class_1304.field_6174, net.minecraft.class_1304.field_6172, net.minecraft.class_1304.field_6166}) worn = Math.max(worn, mc.field_1724.method_6118(slot).method_7919());
        if (bottleLast > xp) { bottles += bottleLast - xp; if (bottlesFrom == 0) bottlesFrom = at; bottleTicks = at - bottlesFrom + 1; }
        bottleLast = xp;
        if (at % 20 == 0) say("  loot " + at + " totems " + has(net.minecraft.class_1802.field_8288) + " crystals " + has(net.minecraft.class_1802.field_8301) + " apples " + has(net.minecraft.class_1802.field_8463) + " worn " + worn + String.format(Locale.ROOT, " bottles %d in %d ticks = %.1f a second", bottles, bottleTicks, bottleTicks == 0 ? 0 : bottles * 20.0 / bottleTicks));
        return has(net.minecraft.class_1802.field_8288) >= 6 && has(net.minecraft.class_1802.field_8301) > 60 && worn < 60;
    }

    private static class_1309 foe() {
        for (class_1657 p : mc.field_1687.method_18456()) if (p != mc.field_1724) return p;
        return null;
    }

    private static float hurt() {
        class_1309 f = foe();
        return f == null ? -1 : foeStart - f.method_6032();
    }

    private static int farmedFor;

    private static boolean farmed() {
        try {
            var f = AutoBuilder.class.getDeclaredField("autoBuilderRampActive");
            f.setAccessible(true);
            farmedFor = f.getBoolean(bot("AutoBuilder")) ? farmedFor + 1 : 0;
        } catch (ReflectiveOperationException e) {
            say("  " + e);
        }
        if (farmedFor < Integer.getInteger("hook.bots.farmafter", 3000)) return false; // everything is placed: now the dirt has to go, and he switches himself off
        farmedFor = 0;
        return true;
    }

    private static void farmWorld() {
        StringBuilder b = new StringBuilder();
        for (class_2338 p : class_2338.method_10094(-14, 199, -4, 34, 212, 34)) {
            var st = mc.field_1687.method_8320(p);
            if (!st.method_26215()) b.append(p.method_10263()).append(' ').append(p.method_10264()).append(' ').append(p.method_10260()).append(' ').append(st.toString().replace("Block{", "").replace("}", "")).append('\n');
        }
        try {
            Files.writeString(Path.of("farm_world.txt"), b.toString());
        } catch (java.io.IOException e) {
            say("  " + e);
        }
        say("  hoed " + hookbots.Fields.done);
    }

    /** Still water around the building, waterlogged blocks included. */
    private static int water() {
        int n = 0;
        for (class_2338 p : class_2338.method_10094(-10, 199, -10, 18, 206, 18)) if (mc.field_1687.method_8316(p).method_15771()) n++;
        return n;
    }

    private static int solid(int x, int y, int z, int a, int b, int c) {
        int n = 0;
        for (class_2338 p : class_2338.method_10094(x, y, z, a, b, c)) if (!mc.field_1687.method_8320(p).method_26215()) n++;
        return n;
    }

    private static int have(String id) {
        int n = 0;
        for (int i = 0; i < 36; i++) {
            var st = mc.field_1724.method_31548().method_5438(i);
            if (class_7923.field_41178.method_10221((class_1792) st.method_7909()).method_12832().equals(id)) n += st.method_7947();
        }
        return n;
    }

    private static Module bot(String name) {
        for (Module m : ModuleRegistry.getModules()) if (m.getClass().getSimpleName().equals(name)) return m;
        return null;
    }

    private static ClientBots.Bot wrapper(Module m) {
        for (ClientBots.Bot w : ClientBots.BOTS) if (w.bot == m) return w;
        return null;
    }

    private static String state(Module m) {
        try {
            for (String n : new String[]{"getStatusSnapshot", "getStateDescription", "getCachedStatusText"}) {
                for (var x : m.getClass().getDeclaredMethods()) if (x.getName().equals(n) && x.getParameterCount() == 0) {
                    x.setAccessible(true);
                    return String.valueOf(x.invoke(m));
                }
            }
            for (String n : new String[]{"flightState", "state", "phase", "elytraStatus", "startErrorText", "endNeedText", "statusDetail"}) {
                try {
                    var f = m.getClass().getDeclaredField(n);
                    f.setAccessible(true);
                    return n + "=" + f.get(m);
                } catch (NoSuchFieldException ignored) {
                }
            }
        } catch (Throwable t) {
            return t.toString();
        }
        return "";
    }

    private static void shot(String name) {
        class_318.method_22690(mc.field_1697, name + ".png", mc.method_1522(), 1, msg -> { });
    }

    static void tick(class_310 client) {
        if (client.field_1687 != null && client.field_1687.method_75260() % 200 == 0) System.out.println("CARTTEST FPS " + client.method_47599());
        mc = client;
        class_746 p = mc.field_1724;
        if (p == null || mc.field_1687 == null) return;
        if (clock == 0) net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.COMMAND.register(c -> { if (!own) { SENT.add(c); say("  bot sends /" + c); } });
        if (clock == 0) net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents.AFTER.register((w, pl, at, st) -> { if (run < ALL.length && ALL[run].label.startsWith("dig")) drilled(at); });
        if (clock == 0) hookbots.Server.mode = System.getProperty("hook.bots.server", hookbots.Server.AUTO).replace("_", " ");
        if (at == 0 && !p.method_5805()) return;
        clock++;
        try {
            step(p);
        } catch (Throwable t) {
            t.printStackTrace();
            say("FAIL test error " + t);
            at = 0;
            run++;
        }
    }

    private static void step(class_746 p) throws Exception {
        if (MirrorTest.HOST && clock == 60) MirrorTest.open(mc);
        if (clock == 40) for (String c : s("gamemode creative|difficulty peaceful|time set day|gamerule spawn_mobs false|effect clear @s|tp @s 0.5 202 0.5 0 0")) cmd(c);
        if (clock == 80) for (String c : s("fill -20 199 -20 20 199 45 smooth_stone|playerspawn SlamBot at 0.5 200 40.5")) cmd(c);
        if (clock == 120) cmd("gamemode survival SlamBot");
        if (clock < 140) return;
        if ((foe() == null || MirrorTest.HOST && MirrorTest.TWO && mc.field_1687.method_18456().size() < 3) && run < ALL.length && at == 0 && warm++ < (MirrorTest.HOST ? 2400 : 900)) return; // the other player joins late on a slow start
        while (at == 0 && run < ALL.length && !ALL[run].label.matches(RUNS)) run++;
        if (run >= ALL.length) {
            if (run == 999) return;
            if (RUNS.contains("menu") && !menu()) return;
            if (RUNS.contains("look") && !look()) return;
            System.out.println("CARTTEST DONE bots ok=" + ok + "/" + done);
            cmd("execute in overworld run tp @s 0.5 202 0.5");
            cmd("kill @e[type=!player]");
            run = 999;
            mc.method_1592();
            return;
        }
        Run r = ALL[run];
        Module m = bot(r.bot);
        ClientBots.Bot w = wrapper(m);
        at++;
        boolean end = r.scene.length > 0 && r.scene[0].equals("END");
        if (at == 1) {
            if (!p.method_5805()) p.method_7331();
            for (String c : s("execute in overworld run tp @s 0.5 200 0.5 0 0|gamemode survival|gamemode survival SlamBot|difficulty peaceful|kill @e[type=!player]|clear @s|clear SlamBot|effect clear @s|effect give @s instant_health 1 20|effect give @s saturation 1 20|tp SlamBot 0.5 200 40.5 180 0")) cmd(c);
        }
        if (at == 4) for (String c : s("fill -20 195 -20 20 198 45 air|fill -20 199 -20 20 199 45 smooth_stone|fill -20 200 -20 20 207 12 air|fill -20 200 13 20 207 45 air|kill @e[type=item]")) cmd(c);
        mc.field_1690.field_1837 = false;
        if (at < 40 && mc.field_1755 instanceof net.minecraft.class_433) { mc.method_1507(null); at = 0; }
        if (at == 10) {
            SENT.clear();
            for (String c : r.scene) {
                if (c.equals("END")) for (String e : s("gamemode creative|execute in the_end run tp @s 1500.5 120 1500.5")) cmd(e);
                else if (c.startsWith("GROUND")) SparringTest.ground(c.charAt(6) - '0');
                else if (c.equals("FARM")) Files.readAllLines(Path.of(System.getProperty("hook.bots.farm", "farm_cmds.txt"))).forEach(BotsTest::cmd);
                else if (c.equals("BUILD")) {
                    Path dir = hook.bots.config.SchematicLoader.getSchematicsDir();
                    Files.createDirectories(dir);
                    Files.copy(Path.of(System.getProperty("hook.bots.house", "house.litematic")), dir.resolve("house.litematic"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    ((AutoBuilder) m).schematicBuilder.refreshFolderList();
                    ((AutoBuilder) m).schematicBuilder.loadSchematicAsync("house.litematic");
                } else if (c.equals("TRADE")) ((hook.bots.categories.bots.VillagerTradeBot) m).addTargetIfAbsent(hook.bots.config.VillagerTradeRule.createSellItemRule("Farmer", "Wheat", 60));
                else cmd(c);
                if (MirrorTest.HOST && c.startsWith("item replace entity @s")) cmd(c.replace("@s", "SlamBot"));
                // a team left over from a fight against two saves them from their own crystals
                if (MirrorTest.HOST && !MirrorTest.TWO && c.contains("gamemode survival SlamBot")) cmd("team remove foes");
                if (MirrorTest.HOST && MirrorTest.TWO) {
                    if (c.contains("@s") && (c.startsWith("item replace") || c.startsWith("clear") || c.startsWith("attribute") || c.startsWith("effect"))) cmd(c.replace("@s", "SlamBoy"));
                    if (c.contains("tp SlamBot")) cmd(c.substring(c.indexOf("tp SlamBot")).replace("tp SlamBot 0.5 200 12.5", "tp SlamBoy 3.5 200 14.5"));
                    if (c.contains("gamemode survival SlamBot")) { cmd("gamemode survival SlamBoy"); cmd("team add foes"); cmd("team modify foes friendlyFire false"); cmd("team join foes SlamBot"); cmd("team join foes SlamBoy"); }
                }
            }
        }
        if (end && at == 100) for (String e : s("fill 1497 119 1497 1503 119 1503 end_stone|tp @s 1500.5 120 1500.5|gamemode survival")) cmd(e);
        int start = end ? 130 : 50;
        if ((r.label.startsWith("duelcpvp") || r.label.equals("duelwalk")) && at == 45 && !SparringTest.ground) at--; // a lot of earth takes a moment
        if (at < start) return;
        if (at == start) {
            if (r.label.equals("chests") || r.label.equals("farm")) {
                hookbots.Chests.markNearby((AutoBuilder) m);
                say("  marked " + hookbots.Chests.count((AutoBuilder) m) + " chests");
            }
            if (r.settings != null) for (String[] v : r.settings) for (ConfigSetting c : m.getSettings()) if (c.getSettingName().equals(v[0])) say("  set " + v[0] + " " + c.applyJsonValue(JsonParser.parseString(v[1])));
            for (String v : System.getProperty("hook.bots.set", "").split(";")) if (v.contains("=")) for (ConfigSetting c : m.getSettings())
                if (c.getSettingName().replace(" ", "").equals(v.substring(0, v.indexOf('=')))) say("  set " + v + " " + c.applyJsonValue(JsonParser.parseString(v.substring(v.indexOf('=') + 1).matches("true|false|[0-9.]+") ? v.substring(v.indexOf('=') + 1) : "\"" + v.substring(v.indexOf('=') + 1) + "\"")));
            class_1309 f = foe();
            foeStart = f == null ? 0 : f.method_6032();
            died = false;
            say("start " + r.label);
            if (r.label.startsWith("duel")) SparringTest.start(r.label);
            w.toggle();
            return;
        }
        mc.field_1690.field_1837 = false;
        int t = at - start;
        String behind = System.getProperty("hook.bots.screen", "");
        if (behind.isEmpty() && mc.field_1755 instanceof net.minecraft.class_433) mc.method_1507(null); // the hidden window pauses itself
        // tries the bots while the player is in the chat or has pressed Esc
        if (t > 5 && mc.field_1755 == null && behind.equals("chat")) mc.method_1507(new net.minecraft.class_408("hello", false));
        if (t > 5 && mc.field_1755 == null && behind.equals("pause")) mc.method_1507(new net.minecraft.class_433(true));
        if (!p.method_5805()) died = true;
        watch(p, r, t);
        if (r.label.startsWith("duel")) {
            SparringTest.look(p);
            SparringTest.foe();
            if (r.label.startsWith("duelc") && Boolean.getBoolean("hook.duel.log")) say("STATE " + t + " held " + p.method_6047().method_7909() + " hp " + Math.round(p.method_6032()) + " " + state(m));
        }
        if (t % 40 == 5) say("  " + r.label + " " + t + " on=" + m.isEnabled() + (mc.field_1755 == null ? "" : " [" + mc.field_1755.getClass().getSimpleName() + "]") + String.format(Locale.ROOT, " at %.1f %.1f %.1f hp %.0f foe %.0f | ", p.method_23317(), p.method_23318(), p.method_23321(), p.method_6032(), hurt()) + state(m));
        if (r.label.startsWith("dig") && t % 10 == 5) digLog(m);
        if (r.label.startsWith("duel")) FightTest.film(mc, r.label);
        String film = System.getProperty("hook.duel.film", ""); // first-every: 40 pictures of the fight in small steps
        if (!film.isEmpty() && r.label.startsWith("duel")) {
            int first = Integer.parseInt(film.split("-")[0]), every = Integer.parseInt(film.split("-")[1]);
            if (t >= first && t < first + every * 40 && (t - first) % every == 0) shot(String.format("film_%s_%04d", r.label, t));
        }
        if (r.label.equals("farm") && t % 600 == 599) farmWorld();
        if (r.label.equals("farm") && t % 200 == 100) shot("farm_" + t);
        if (t == 60 || t == 300) shot("bots_" + r.label + "_" + t);
        boolean good = t > 20 && r.good.getAsBoolean();
        idleFor = m.isEnabled() ? 0 : idleFor + 1;
        if (!good && t < r.most && !died && (m.isEnabled() || t < 60 || r.label.startsWith("dig") && idleFor < 70)) return;
        say((good ? "ok   " : "FAIL ") + r.label + " after " + t / 20.0 + " s" + (died ? " DIED" : "") + ", on=" + m.isEnabled() + ", foe lost " + Math.round(hurt()) + ", " + state(m));
        if (r.label.startsWith("duel")) {
            say((SparringTest.won() ? "WON  " : "LOST ") + (ArenaTest.now == null ? "" : "{" + ArenaTest.now.text() + "} ") + SparringTest.result());
            FightTest.film(mc, null);
            SparringTest.stop();
        }
        if (r.label.equals("farm")) farmWorld();
        done++;
        if (good) ok++;
        if (m.isEnabled()) w.toggle();
        if (mc.field_1755 != null) mc.method_1507(null);
        at = 0;
        run++;
    }

    private static int ui, warm;

    /** Pictures of the announcements and the arrival screen in some themes. */
    private static boolean look() {
        UiPalette[] themes = {UiPalette.Zinc, UiPalette.Royal, UiPalette.Ocean, UiPalette.Light};
        int k = ui++ / 60, t = ui % 60;
        if (k > 4) return true;
        if (k < 4) hook.module.modules.client.Hook.theme.setMode(themes[k]);
        var toast = hook.bots.gui.DisabledEnabled.getInstance();
        if (k < 4 && t == 15) {
            toast.handleDisabledEnabled("Elytra Finder", "Go to The End first.", false);
            toast.handleDisabledEnabled("Module Enabled", "Elytra Pilot enabled", true);
        }
        if (k < 4 && t == 28) shot("look_toast_" + k);
        if (t == 30) mc.method_1507(new BotArrivalScreen(null, new hook.bots.utils.TripStats(k < 4, "", k < 4 ? "" : "Out of rockets", "X 0  Z 0", "Overworld", -17, 83, -10, 1040, 44, 5, 0, 0, k == 1 ? 2 : 0, k == 1 ? 125000 : 0, 46, 20)));
        if (t == 34 && k == 0) shot("look_early");
        if (t == 58) shot("look_screen_" + k);
        if (t == 59) mc.method_1507(null);
        return false;
    }

    private static boolean menu() {
        ui++;
        String theme = System.getProperty("hook.bots.look");
        if (ui == 1 && theme != null) {
            hook.module.modules.client.Hook.theme.setMode(UiPalette.valueOf(theme));
            ui = 59 + 30 * ClientBots.BOTS.size();
            return false;
        }
        if (ui == 1) {
            hookbots.Server.mode = System.getProperty("hook.bots.server", hookbots.Server.AUTO).replace("_", " ");
            for (ClientBots.Bot b : ClientBots.BOTS) if (b.more != null) b.more.setValue(Boolean.getBoolean("hook.bots.more"));
        }
        if (ui == 1) mc.method_1507(new HookClickGuiScreen());
        if (ui == 5 && mc.field_1755 instanceof HookClickGuiScreen g) g.testTab(hook.module.Category.BOTS);
        if (Boolean.getBoolean("hook.bots.room")) return room();
        if (ui == 40) shot("bots_menu");
        // hook.bots.own=true: only the pages of the client's own bots, top and bottom
        if (Boolean.getBoolean("hook.bots.own")) {
            int n = FightBase.ALL.size(), i = (ui - 50) / 60, at = (ui - 50) % 60;
            if (ui >= 50 && i < n) {
                String name = FightBase.ALL.get(i).getClass().getSimpleName();
                if (at == 0 && mc.field_1755 instanceof HookClickGuiScreen g) g.testPage(FightBase.ALL.get(i));
                if (at == 28) {
                    shot("bots_top_" + name);
                    for (int s = 0; s < 12; s++) mc.field_1755.method_25401(mc.field_1755.field_22789 / 2.0, mc.field_1755.field_22790 / 2.0, 0, -1);
                }
                if (at == 55) shot("bots_page_" + name);
            }
            if (ui == 60 + n * 60) mc.method_1507(null);
            return ui > 70 + n * 60;
        }
        for (int i = 0; i < ClientBots.BOTS.size(); i++) {
            if (ui == 50 + i * 30 && mc.field_1755 instanceof HookClickGuiScreen g) g.testPage(ClientBots.BOTS.get(i));
            if (ui == 75 + i * 30 && ClientBots.BOTS.get(i).bot.getClass().getSimpleName().matches("AutoAreaMiner|AutoBuilder|VillagerTradeBot")) {
                shot("bots_top_" + ClientBots.BOTS.get(i).bot.getClass().getSimpleName());
                if (Boolean.getBoolean("hook.bots.more")) for (int n = 0; n < 6; n++) mc.field_1755.method_25401(mc.field_1755.field_22789 / 2.0, mc.field_1755.field_22790 / 2.0, 0, -1);
            }
            if (ui == 79 + i * 30) shot("bots_page_" + ClientBots.BOTS.get(i).bot.getClass().getSimpleName());
        }
        int k = ui - 60 - 30 * ClientBots.BOTS.size();
        if (k == 0) hook.bots.gui.SideNudgeSchematic.handleScreenInstance((AutoBuilder) bot("AutoBuilder"));
        if (k == 40) shot("bots_screen_builder" + System.getProperty("hook.bots.look", ""));
        if (k == 45) {
            mc.method_1507(null);
            hook.bots.inventory.VillagerTrader.handleScreenInstance((hook.bots.categories.bots.VillagerTradeBot) bot("VillagerTradeBot"));
        }
        if (k == 85) shot("bots_screen_trader" + System.getProperty("hook.bots.look", ""));
        if (k == 95) mc.method_1507(null);
        return k > 100;
    }
}
