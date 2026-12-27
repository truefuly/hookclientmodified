package hook.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_318;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_746;
import net.minecraft.server.MinecraftServer;

/** Tests only (-Dhook.carttest.only=fights): the Spear Mace Bot and the Cart Bot against scripted players with the same gear, real health and totems. */
final class FightTest {
    private static final String RUNS = System.getProperty("hook.fight.runs", "mace-.*");
    private static final int LONG = Integer.getInteger("hook.fight.ticks", 1600), TOTEMS = Integer.getInteger("hook.fight.totems", 5), TIMES = Integer.getInteger("hook.fight.times", 1);
    private static final boolean LOG = Boolean.getBoolean("hook.duel.log");
    private static final float WEAK = Float.parseFloat(System.getProperty("hook.duel.weak", "0"));
    private static final String[] FOES = {"rush", "crit", "space", "circle", "jump", "still", "shield", "flee", "mace", "cart", "perch"};
    private static final int[] GROUNDS = {1, 4, 2, 1, 4, 5, 1, 4, 1, 1};

    private record Fight(String kit, String foe, int ground, int seed) {
        String text() {
            return this.kit + "-" + this.foe + "-g" + this.ground + "-" + this.seed;
        }
    }

    private static final List<Fight> LIST = new ArrayList<>();
    private static class_310 mc;
    private static int clock, run, at, won, done;
    private static Random dice = new Random(1);
    private static volatile boolean live;
    // server side
    private static int tick, mePops, foePops, side = 1, sideFor, reset, foeRefill, stage, stageAt, away, near, bareTicks, stuck, lastWalkSide;
    private static volatile boolean foeDead, meDead;
    private static float foeHp = -1, meHp = -1, dealt, taken, biggest;
    private static int hits, foeHits;
    private static boolean swing, wasSprint, hooked;
    private static class_3222 last;
    private static final double[][] seen = new double[8][3];
    private static final java.util.Map<String, Integer> why = new java.util.TreeMap<>();
    private static int walk, walkSide;

    private FightTest() {
    }

    private static void say(String t) {
        System.out.println("CARTTEST FIT " + t);
    }

    private static void cmd(String c) {
        if (mc.method_1562() != null) mc.method_1562().method_45730(c);
    }

    private static void all(String list) {
        for (String c : list.split("\\|")) if (!c.isBlank()) cmd(c);
    }

    // hook.fight.second=crit: a second enemy who fights in that way
    private static final String SECOND = System.getProperty("hook.fight.second", "");
    private static final String[] WHO = {"SlamBot", "SlamBot2"};
    private static int turn; // whose turn it is: everything below about "him" is about this one
    private static final Him[] HIM = {new Him(), new Him()};

    private static class Him {
        int pops, side = 1, sideFor, reset, refill, stage, stageAt, away, near, stuck, cartAt;
        float hp = -1;
        boolean swing, gone;
        class_3222 last;
        net.minecraft.class_1701 cart;

        void in() {
            foePops = this.pops; FightTest.side = this.side; FightTest.sideFor = this.sideFor; FightTest.reset = this.reset; foeRefill = this.refill; FightTest.stage = this.stage; FightTest.stageAt = this.stageAt;
            FightTest.away = this.away; FightTest.near = this.near; FightTest.stuck = this.stuck; FightTest.cartAt = this.cartAt; foeHp = this.hp; FightTest.swing = this.swing; FightTest.last = this.last; FightTest.cart = this.cart;
        }

        void out() {
            this.pops = foePops; this.side = FightTest.side; this.sideFor = FightTest.sideFor; this.reset = FightTest.reset; this.refill = foeRefill; this.stage = FightTest.stage; this.stageAt = FightTest.stageAt;
            this.away = FightTest.away; this.near = FightTest.near; this.stuck = FightTest.stuck; this.cartAt = FightTest.cartAt; this.hp = foeHp; this.swing = FightTest.swing; this.last = FightTest.last; this.cart = FightTest.cart;
        }
    }

    /** A raised spear close to them: where the server has both, and where the picture has them. */
    private static void spear(MinecraftServer srv) {
        class_3222 b = foe(srv), a = me(srv);
        if (a == null || b == null || !a.method_6115() || !a.method_6030().method_7909().toString().contains("spear") || a.method_5739(b) > 8.0F) return;
        String seen = "-";
        if (mc.field_1687 != null) for (net.minecraft.class_1657 p : mc.field_1687.method_18456()) if (p.method_5477().getString().startsWith("SlamBot")) seen = String.format(Locale.ROOT, "%.2f %.2f %.2f", p.method_23317(), p.method_23318(), p.method_23321());
        say(String.format(Locale.ROOT, "  %d SPEAR used %d eye %.2f %.2f %.2f view %.1f %.1f foe %.2f %.2f %.2f seen %s", tick, a.method_6048(), a.method_23317(), a.method_23320(), a.method_23321(), a.method_36454(), a.method_36455(), b.method_23317(), b.method_23318(), b.method_23321(), seen));
    }

    private static class_3222 foe(MinecraftServer srv) {
        return srv.method_3760().method_14566("SlamBot");
    }

    private static String armor(String who, boolean blast) {
        String out = "";
        String[][] parts = {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}};
        for (String[] p : parts) out += "|item replace entity " + who + " armor." + p[0] + " with netherite_" + p[1] + "[enchantments={" + (blast && p[0].equals("legs") ? "blast_protection" : "protection") + ":4,unbreaking:3" + (p[0].equals("feet") ? ",feather_falling:4" : "") + "}]";
        return out;
    }

    private static final String SWORD = "netherite_sword[enchantments={sharpness:5,knockback:1}]", MACE = "mace[enchantments={density:5,wind_burst:1}]", BREACH = "mace[enchantments={breach:4,wind_burst:1}]", SPEAR = "netherite_spear[enchantments={lunge:3,sharpness:5}]";

    /** hook.fight.cartkit=lt or ht: the kits of the tier tests. lt: bow only, for LT5 to LT3. ht: two crossbows, for HT3 and up. */
    private static final String TIER = System.getProperty("hook.fight.cartkit", "");

    private static void tierKit(String who) {
        boolean lt = TIER.equals("lt");
        String pot = "splash_potion[potion_contents={potion:\"minecraft:";
        String[] bar = lt ? new String[]{"bow[enchantments={flame:1,power:5}]", "golden_apple 64", "ender_pearl 16", "netherite_sword[enchantments={sharpness:5}]", "netherite_axe[enchantments={sharpness:5}]", "rail 64", "tnt_minecart", "end_stone 64", "tnt_minecart"}
            : new String[]{SWORD, "crossbow[enchantments={quick_charge:3}]", "rail 64", "tnt_minecart", "flint_and_steel", "crossbow[enchantments={quick_charge:3}]", "end_stone 64", "ender_pearl 16", "golden_apple 64"};
        for (int i = 0; i < bar.length; i++) cmd("item replace entity " + who + " hotbar." + i + " with " + bar[i]);
        cmd("item replace entity " + who + " weapon.offhand with totem_of_undying");
        java.util.List<String> bag = new java.util.ArrayList<>();
        for (int i = 1; i < TOTEMS; i++) bag.add("totem_of_undying");
        bag.add("arrow 64");
        for (int i = 0; i < (lt ? 3 : 2); i++) bag.add("ender_pearl 16");
        for (int i = 0; i < 2; i++) for (String p : new String[]{"strong_swiftness", "strong_strength", "long_fire_resistance"}) bag.add(pot + p + "\"}]");
        bag.add("rail 64");
        bag.add("cobweb 64");
        bag.add("experience_bottle 64");
        if (!lt) bag.add("end_stone 64");
        int most = lt ? bag.size() + 12 : 27;
        while (bag.size() < Math.min(27, most)) bag.add("tnt_minecart");
        for (int i = 0; i < bag.size() && i < 27; i++) cmd("item replace entity " + who + " inventory." + i + " with " + bag.get(i));
    }

    private static void kit(String kit, String who) {
        if (kit.equals("cart") && !TIER.isEmpty()) {
            tierKit(who);
            return;
        }
        String[] bar = switch (kit) {
            case "cart" -> new String[]{SWORD, "bow[enchantments={flame:1,power:5,punch:1}]", "crossbow[enchantments={quick_charge:3}]", "rail 64", "tnt_minecart", "flint_and_steel", "cobblestone 64", "ender_pearl 16", "golden_apple 64"};
            case "smp" -> new String[]{SWORD, "bow[enchantments={power:5,punch:1}]", "cobweb 64", "cobblestone 64", "netherite_axe[enchantments={sharpness:5}]", "ender_pearl 16", "golden_apple 64", "arrow 64", "cooked_beef 64"};
            default -> new String[]{MACE, Boolean.parseBoolean(System.getProperty("hook.fight.shield", "true")) ? "shield[enchantments={unbreaking:3}]" : BREACH, SPEAR, "wind_charge 64", SWORD, "netherite_axe[enchantments={sharpness:5}]", "ender_pearl 16", "golden_apple 64", "totem_of_undying"};
        };
        for (int i = 0; i < bar.length; i++) cmd("item replace entity " + who + " hotbar." + i + " with " + bar[i]);
        cmd("item replace entity " + who + " weapon.offhand with totem_of_undying");
        int n = 0;
        for (int i = kit.equals("mace") ? 2 : 1; i < TOTEMS; i++) cmd("item replace entity " + who + " inventory." + n++ + " with totem_of_undying");
        if (kit.equals("cart")) {
            cmd("item replace entity " + who + " inventory." + n++ + " with arrow 64");
            cmd("item replace entity " + who + " inventory." + n++ + " with shulker_box[container=[" + shulker() + "]]");
            cmd("item replace entity " + who + " inventory." + n++ + " with cobweb 64");
            while (n < 27) cmd("item replace entity " + who + " inventory." + n++ + " with tnt_minecart");
        } else {
            cmd("item replace entity " + who + " inventory." + n++ + " with wind_charge 64");
            cmd("item replace entity " + who + " inventory." + n++ + " with cooked_beef 64");
        }
    }

    private static String shulker() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 27; i++) b.append(i == 0 ? "" : ",").append("{slot:").append(i).append(",item:{id:").append(i < 24 ? "tnt_minecart" : i == 24 ? "golden_apple,count:64" : i == 25 ? "arrow,count:64" : "rail,count:64").append("}}");
        return b.toString();
    }

    private static void make() {
        for (int t = 1; t <= TIMES; t++) for (String kit : new String[]{"mace", "cart", "smp"}) for (int i = 0; i < FOES.length; i++) {
            Fight f = new Fight(kit, FOES[i], GROUNDS[(i + (t - 1) * 3) % GROUNDS.length], t + Integer.getInteger("hook.fight.seed", 0));
            if (f.text().matches(RUNS)) LIST.add(f);
        }
    }

    /** hook.fight.video=30: that many pictures a second of a running fight, with hand and hotbar, for a video. */
    static final int VIDEO = System.getProperty("hook.carttest") == null ? 0 : Integer.getInteger("hook.fight.video", 0);
    private static long nextPicture;

    /** Called while a frame is drawn; the picture is taken when it is finished. */
    static void frame() {
        long now = System.nanoTime();
        if (VIDEO <= 0 || !live || mc == null || now < nextPicture) return;
        nextPicture = Math.max(nextPicture + 1_000_000_000L / VIDEO, now - 20_000_000L);
        java.util.concurrent.CompletableFuture.runAsync(() -> mc.execute(() -> class_318.method_22690(mc.field_1697, String.format("video_%s_%09d.png", LIST.get(run).text().replace('+', '_'), System.nanoTime() / 1_000_000L % 1_000_000_000L), mc.method_1522(), 1, msg -> { })));
    }

    private static Thread film;
    static volatile String filmed;

    /** The same for the fights of the crystal bot: they have no frame of their own to hang on to. */
    static void film(class_310 client, String name) {
        filmed = name;
        if (VIDEO <= 0 || name == null || film != null) return;
        film = new Thread(() -> {
            try {
                while (true) {
                    Thread.sleep(1000L / VIDEO);
                    String n = filmed;
                    if (n != null) client.execute(() -> class_318.method_22690(client.field_1697, String.format("video_%s_%09d.png", n, System.nanoTime() / 1_000_000L % 1_000_000_000L), client.method_1522(), 1, msg -> { }));
                }
            } catch (InterruptedException e) {
                film = null;
            }
        }, "test film");
        film.setDaemon(true);
        film.start();
    }

    static void tick(class_310 client) {
        if (client.field_1687 != null && client.field_1687.method_75260() % 200 == 0) System.out.println("CARTTEST FPS " + client.method_47599());
        mc = client;
        class_746 p = mc.field_1724;
        if (p == null || mc.field_1687 == null) return;
        if (at == 0 && !p.method_5805()) {
            p.method_7331();
            return;
        }
        clock++;
        mc.field_1690.field_1837 = false;
        try {
            step(p);
        } catch (Throwable t) {
            t.printStackTrace();
            say("FAIL test error " + t);
            at = 0;
            run++;
        }
    }

    private static FightBase bot(String kit) {
        for (FightBase b : FightBase.ALL) if (b.getClass().getSimpleName().equals(kit.equals("mace") ? "SpearMaceBot" : "CartBot")) return b;
        return null;
    }

    private static void flight(net.minecraft.class_1297 e, String what) {
        boolean arrow = e instanceof net.minecraft.class_1665;
        if (!arrow && !(e instanceof net.minecraft.class_1701)) return;
        net.minecraft.class_1297 by = arrow ? ((net.minecraft.class_1665) e).method_24921() : null;
        say(String.format(Locale.ROOT, "  %d TRACK %s %d %s age %d at %.2f %.2f %.2f speed %.2f fire %b by %s", tick, arrow ? "arrow" : "cart", e.method_5628(), what, e.field_6012, e.method_23317(), e.method_23318(), e.method_23321(), e.method_18798().method_1033(), e.method_5809(), by == null ? "-" : by.method_5477().getString().startsWith("SlamBot") ? "HIM" : "ME"));
    }

    private static void step(class_746 p) {
        if (clock == 1) make();
        if (clock == 60 && MirrorTest.HOST) MirrorTest.open(mc);
        if (clock == 40) all("gamemode creative|difficulty peaceful|time set day|weather clear|gamerule spawn_mobs false|effect clear @s|tp @s 0.5 202 0.5 0 0|forceload add -48 -48 48 48");
        if (clock == 80) all("fill -20 199 -20 20 199 45 smooth_stone" + (MirrorTest.HOST ? "" : "|playerspawn SlamBot at 0.5 200 20.5"));
        if (clock == 118) cmd("team remove foes");
        if (clock == 120) cmd("gamemode survival SlamBot");
        if (clock < 140) return;
        MinecraftServer srv = mc.method_1576();
        if (srv == null) return;
        if (!hooked) {
            hooked = true;
            net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(FightTest::server);
            if (LOG) net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((e, d, base, took, blocked) -> {
                if (d.method_5525().startsWith("explosion") && d.method_5526() != null) {
                    net.minecraft.class_243 from = new net.minecraft.class_243(d.method_5526().method_23317(), d.method_5526().method_23318(), d.method_5526().method_23321()), feet = new net.minecraft.class_243(e.method_23317(), e.method_23318(), e.method_23321());
                    say(String.format(Locale.ROOT, "  %d BLAST at %.1f %.1f %.1f on %s at %.1f %.1f %.1f far %.1f seen %.2f raw %.0f life %.1f", tick, from.field_1352, from.field_1351, from.field_1350, e.method_5477().getString().equals("SlamBot") ? "HIM" : "ME", feet.field_1352, feet.field_1351, feet.field_1350, from.method_1022(feet), net.minecraft.class_9892.method_61731(from, e), base, e.method_6032() + e.method_6067()));
                }
                if (last != null && e == last) say(String.format(Locale.ROOT, "  %d damage: %s, %.1f of it %.1f got through, shield %b", tick, d.method_5525(), base, took, blocked));
            });
            if (LOG) { // what became of every arrow and every cart
                net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((e, w) -> flight(e, "comes"));
                net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_UNLOAD.register((e, w) -> flight(e, "goes " + e.method_35049()));
                net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(x -> {
                    for (net.minecraft.class_1297 e : x.method_30002().method_27909()) if (e.field_6012 <= 2 && e instanceof net.minecraft.class_1665) flight(e, "flies");
                    spear(x);
                });
            }
            if (LOG) net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((a, w, hand, e, hr) -> {
                if (!w.method_8608() && !a.method_5477().getString().startsWith("SlamBot")) say(String.format(Locale.ROOT, "  %d server: %s charge %.2f fall %.1f sprint %b ground %b his hurt time %d", tick, a.method_6047().method_7909(), a.method_7261(0.5F), a.field_6017, a.method_5624(), a.method_24828(), e.field_6008));
                return net.minecraft.class_1269.field_5811;
            });
        }
        if (run >= LIST.size()) {
            if (run == 9999) return;
            say("DONE won " + won + "/" + done);
            System.out.println("CARTTEST DONE fights ok=" + won + "/" + done);
            run = 9999;
            mc.method_1592();
            return;
        }
        if (MirrorTest.HOST && at == 0 && foe(srv) == null) return; // the other game is still on its way
        Fight f = LIST.get(run);
        FightBase bot = bot(f.kit);
        at++;
        String behind = System.getProperty("hook.fight.screen", ""); // chat or pause: the bot fights while you are in there
        if (behind.isEmpty()) {
            if (mc.field_1755 instanceof net.minecraft.class_433) mc.method_1507(null);
        } else if (mc.field_1755 == null && live) mc.method_1507(behind.equals("chat") ? new net.minecraft.class_408("hello", false) : new net.minecraft.class_433(true));
        if (at == 1) {
            live = false;
            dice = new Random(f.seed * 7919L + f.foe.hashCode());
            all("execute in overworld run tp @s 0.5 230 0.5 0 0|gamemode creative|kill @e[type=!player]|clear @s|effect clear @s|difficulty peaceful");
            if (foe(srv) == null && !MirrorTest.HOST) all("playerspawn SlamBot at 0.5 230 12.5");
            if (!SECOND.isEmpty() && srv.method_3760().method_14566(WHO[1]) == null) all("playerspawn SlamBot2 at 4.5 230 12.5");
        }
        if (at == 8) SparringTest.ground(f.ground);
        if (at > 8 && at < 20 && !SparringTest.ground) at--;
        if (at == 22) {
            all("fill -45 200 -45 -45 245 45 barrier|fill 45 200 -45 45 245 45 barrier|fill -45 200 -45 45 245 -45 barrier|fill -45 200 45 45 245 45 barrier");
            all("difficulty normal|gamerule natural_health_regeneration true|gamemode survival|gamemode survival SlamBot|clear SlamBot|effect clear SlamBot|kill @e[type=!player]");
            boolean blast = f.kit.equals("cart") || f.foe.equals("cart");
            all(armor("@s", blast).substring(1));
            all(armor("SlamBot", blast).substring(1));
            if (!SECOND.isEmpty()) all("gamemode survival SlamBot2|clear SlamBot2|effect clear SlamBot2" + armor("SlamBot2", blast));
            kit(f.kit, "@s");
            if (MirrorTest.HOST) kit(f.kit, "SlamBot");
            int y = f.ground == 4 ? 206 : 200;
            if (Boolean.getBoolean("hook.fight.low")) for (int i = 0; i < 27; i++) cmd("execute if items entity @s inventory." + i + " minecraft:tnt_minecart run item replace entity @s inventory." + i + " with air");
            if (Boolean.getBoolean("hook.fight.rain")) all("weather rain|gamerule max_block_modifications 200000|fillbiome -40 192 -40 40 216 40 jungle");
            all("tp @s 0.5 " + y + " 0.5 0 0|tp SlamBot 0.5 " + y + " 13.5 180 0|attribute @s max_health base set 20|attribute SlamBot max_health base set 20|effect give @s instant_health 1 20|effect give SlamBot instant_health 1 20|effect give @s saturation 1 20|effect give SlamBot saturation 1 20");
            if (f.foe.equals("perch")) all("fill -4 200 8 5 205 9 stone_bricks"); // a wall between the two
            if (!SECOND.isEmpty()) all("tp SlamBot2 5.5 " + y + " 12.5 180 0|attribute SlamBot2 max_health base set 20|effect give SlamBot2 instant_health 1 20|effect give SlamBot2 saturation 1 20");
        }
        if (at < 60) return;
        int t = at - 60;
        if (t == 0) {
            mePops = foePops = hits = foeHits = bareTicks = stuck = walk = walkSide = 0;
            dealt = taken = biggest = 0;
            foeHp = meHp = -1;
            tick = stage = reset = foeRefill = away = near = 0;
            foeDead = meDead = swing = false;
            why.clear();
            last = null;
            foeRefill = 0;
            for (int i = 0; i < 2; i++) {
                HIM[i] = new Him();
                HIM[i].gone = i == 1 && SECOND.isEmpty();
            }
            say("start " + f.text());
            live = true;
            if (bot != null && !bot.isEnabled()) bot.toggle();
        }
        String film = System.getProperty("hook.duel.film", "");
        if (!film.isEmpty()) {
            int first = Integer.parseInt(film.split("-")[0]), every = Integer.parseInt(film.split("-")[1]);
            if (t >= first && t < first + every * 40 && (t - first) % every == 0) class_318.method_22690(mc.field_1697, String.format("film_%s_%04d.png", f.text(), t), mc.method_1522(), 1, msg -> { });
        }
        if (t % 100 == 50 && bot != null) say(String.format(Locale.ROOT, "  %d on=%b %s | hp %.0f food %d at %.1f %.1f %.1f", t, bot.isEnabled(), bot.live(), p.method_6032(), p.method_7344().method_7586(), p.method_23317(), p.method_23318(), p.method_23321()));
        if (!p.method_5805()) meDead = true;
        if (t < 20 || !meDead && !foeDead && t < LONG) return;
        live = false;
        boolean win = foeDead && !meDead || !meDead && foePops > mePops;
        done++;
        if (win) won++;
        say((win ? "WON  " : meDead || mePops > foePops ? "LOST " : "EVEN ") + String.format(Locale.ROOT, "%s after %.0f s: pops %d/%d%s dealt %.0f in %d (best %.0f) taken %.0f in %d, bare %d, sideways %d%% | %s | %s", f.text() + (SECOND.isEmpty() ? "" : "+" + SECOND), t / 20.0, foePops, mePops, foeDead ? " KILLED" : meDead ? " DIED" : "", dealt, hits, biggest, taken, foeHits, bareTicks,
            walkSide * 100 / Math.max(1, walk), bot == null ? "" : bot.testState() + " | " + bot.looks(), why));
        if (bot != null && bot.isEnabled()) bot.toggle();
        if (mc.field_1755 != null) mc.method_1507(null);
        if (meDead) p.method_7331();
        at = 0;
        run++;
    }

    // ------------------------------------------------------------------ on the server: the other player

    private static void run(MinecraftServer srv, String c) {
        srv.method_3734().method_44252(srv.method_3739().method_9217(), "player " + WHO[turn] + " " + c);
    }

    private static class_3222 me(MinecraftServer srv) {
        for (class_3222 p : srv.method_3760().method_14571()) if (!p.method_5477().getString().startsWith("SlamBot")) return p;
        return null;
    }

    private static void push(class_3222 b, double strength, double x, double z) {
        double l = Math.max(1.0E-4, Math.hypot(x, z));
        class_243 v = b.method_18798();
        b.method_18800(v.field_1352 / 2 - x / l * strength, b.method_24828() ? Math.min(0.4, v.field_1351 / 2 + strength) : v.field_1351, v.field_1350 / 2 - z / l * strength);
    }

    private static void server(MinecraftServer srv) {
        if (!live) return;
        class_3222 me = me(srv);
        if (me == null || !me.method_5805()) {
            meDead = true;
            return;
        }
        tick++;
        me(me);
        Fight f = LIST.get(Math.min(run, LIST.size() - 1));
        int pops = 0;
        for (turn = 0; turn < 2; turn++) {
            Him h = HIM[turn];
            if (!h.gone) {
                h.in();
                class_3222 b = srv.method_3760().method_14566(WHO[turn]);
                if (b == null || !b.method_5805() || last != null && last != b && tick > 5) { // died and came back
                    h.gone = true;
                    say("  " + tick + " " + WHO[turn] + " is dead");
                    if (!SECOND.isEmpty()) srv.method_3734().method_44252(srv.method_3739().method_9217(), "gamemode spectator " + WHO[turn]);
                } else him(srv, b, me, turn == 0 ? f : new Fight(f.kit, SECOND, f.ground, f.seed));
                h.out();
            }
            pops += h.pops;
        }
        turn = 0;
        foePops = pops;
        if (HIM[0].gone && HIM[1].gone) foeDead = true;
        wasSprint = me.method_5624();
    }

    private static void me(class_3222 me) {
        float mine = me.method_6032() + me.method_6067();
        int have = 0;
        for (int i = 0; i < me.method_31548().method_5439(); i++) if (me.method_31548().method_5438(i).method_31574(class_1802.field_8288)) have++;
        int pops = TOTEMS - have;
        if (tick > 5 && pops > mePops) {
            why.merge("me " + cause(me, me), pops - mePops, Integer::sum);
            if (LOG) say("  " + tick + " I POP by " + cause(me, me));
            mePops = pops;
        }
        if (!me.method_6079().method_31574(class_1802.field_8288) && !me.method_6047().method_31574(class_1802.field_8288)) bareTicks++;
        if (meHp >= 0 && mine < meHp - 0.01F) {
            taken += meHp - mine;
            foeHits++;
            if (LOG) say(String.format(Locale.ROOT, "  %d got %.1f (%s) hp %.1f | he is %.1f over me, %.1f away, my ground %b vy %.2f fall %.1f hand %s", tick, meHp - mine, cause(me, me), mine, last == null ? 0.0 : last.method_23318() - me.method_23318(), last == null ? 0.0 : Math.hypot(last.method_23317() - me.method_23317(), last.method_23321() - me.method_23321()), me.method_24828(), me.method_18798().field_1351, me.field_6017, me.method_6047().method_7909()));
        }
        meHp = mine;
    }

    private static boolean shieldUp, shieldGone;

    private static void him(MinecraftServer srv, class_3222 b, class_3222 me, Fight f) {
        last = b;
        float hp = b.method_6032() + b.method_6067();
        // his shield as the game sees it: up, or taken away for five seconds by an axe
        boolean up = b.method_6039(), gone = b.method_7357().method_7904(new class_1799(class_1802.field_8255));
        if (LOG && (up != shieldUp || gone != shieldGone)) say("  " + tick + " his shield " + (gone ? "taken away" : up ? "up" : "down") + ", my hand " + me.method_6047().method_7909() + " load " + me.method_7261(0.5F));
        if (up || gone && !shieldGone) try { // the test player forgets to forget: a hit his shield took leaves the damage of the hit before, the game sets it to nothing
            if (b.field_6008 > 10 && b.field_6235 == 0 || gone && !shieldGone) {
                var before = net.minecraft.class_1309.class.getDeclaredField("field_6253");
                before.setAccessible(true);
                if (!MirrorTest.HOST) before.setFloat(b, 0);
            }
        } catch (ReflectiveOperationException e) {
            say("shield " + e);
        }
        shieldUp = up;
        shieldGone = gone;
        class_1799 totem = new class_1799(class_1802.field_8288);
        if (MirrorTest.HOST) { // a real player with real totems and the same bot
            int have = 0;
            for (int i = 0; i < b.method_31548().method_5439(); i++) if (b.method_31548().method_5438(i).method_31574(class_1802.field_8288)) have++;
            if (tick > 5 && TOTEMS - have > foePops) {
                why.merge("foe " + cause(b, b), TOTEMS - have - foePops, Integer::sum);
                if (LOG) say("  " + tick + " HE POPS by " + cause(b, b));
                foePops = TOTEMS - have;
            }
            if (foeHp >= 0 && hp < foeHp - 0.01F) {
                dealt += foeHp - hp;
                hits++;
                biggest = Math.max(biggest, foeHp - hp);
                if (LOG) say(String.format(Locale.ROOT, "  %d hits him %.1f (%s) hp %.1f fall %.1f", tick, foeHp - hp, cause(b, b), hp, me.field_6017));
            }
            foeHp = hp;
            return;
        }
        // pops: the other player has his totems in the back of his mind, mine are real ones
        if (foeRefill > 0 && --foeRefill == 0) b.method_6122(class_1268.field_5810, totem);
        if (tick == 1) b.method_6122(class_1268.field_5810, totem);
        if (tick > 2 && foeRefill == 0 && b.method_6079().method_7960()) {
            foePops++;
            why.merge("foe " + cause(b, b), 1, Integer::sum);
            if (LOG) say("  " + tick + " HE POPS by " + cause(b, b));
            if (foePops < TOTEMS) foeRefill = 5 + dice.nextInt(6);
            else foeRefill = 1 << 20;
        }
        if (WEAK > 0 && b.method_5805() && b.field_6008 <= 0 && foeRefill == 0) { // drill: never more health than this
            b.method_6033(WEAK);
            b.method_6073(0);
            hp = foeHp = WEAK;
        }
        if (foeHp >= 0 && hp < foeHp - 0.01F) {
            float d = foeHp - hp;
            dealt += d;
            hits++;
            biggest = Math.max(biggest, d);
            String by = cause(b, b);
            if (LOG) say(String.format(Locale.ROOT, "  %d hits him %.1f (%s) hp %.1f fall %.1f", tick, d, by, hp, me.field_6017));
            // players without a client get no push from a hit: the same pushes as in the game
            if (by.startsWith("player") || by.startsWith("mace") || by.startsWith("spear")) {
                push(b, 0.4, me.method_23317() - b.method_23317(), me.method_23321() - b.method_23321());
                double yaw = Math.toRadians(me.method_36454());
                if (wasSprint) push(b, 0.5, Math.sin(yaw), -Math.cos(yaw));
            }
        }
        foeHp = hp;
        double real = Math.hypot(me.method_23317() - b.method_23317(), me.method_23321() - b.method_23321());
        if (me.method_24828() && real > 4 && real < 14) {
            class_243 v = me.method_60478();
            double speed = v.method_37267();
            if (speed > 0.08) {
                walk++;
                double cross = (v.field_1352 * (b.method_23321() - me.method_23321()) - v.field_1350 * (b.method_23317() - me.method_23317())) / speed / real;
                if (Math.abs(cross) > 0.35) walkSide++;
            }
        }
        // an apple in time, like a player with a full kit
        if (hp < 8 && tick % 45 == 0) {
            b.method_6092(new net.minecraft.class_1293(net.minecraft.class_1294.field_5924, 100, 1));
            b.method_6092(new net.minecraft.class_1293(net.minecraft.class_1294.field_5898, 2400, 0));
        }
        think(srv, b, me, f, real);
    }

    private static String cause(class_3222 who, class_3222 foe) {
        var d = who.method_6081();
        return d == null ? "?" : d.method_5525() + (d.method_5529() == null ? "" : d.method_5529() == who ? " by himself" : "");
    }

    private static void hold(class_3222 b, net.minecraft.class_1792 item, String enchantment, int level) {
        if (b.method_6047().method_31574(item)) return;
        class_1799 s = new class_1799(item);
        if (enchantment != null) {
            var reg = b.method_51469().method_30349().method_30530(net.minecraft.class_7924.field_41265);
            for (String e : enchantment.split(",")) reg.method_10223(net.minecraft.class_2960.method_60656(e)).ifPresent(x -> s.method_7978(x, e.equals("knockback") ? 1 : level));
        }
        b.method_6122(class_1268.field_5808, s);
    }

    private static void think(MinecraftServer srv, class_3222 b, class_3222 me, Fight f, double real) {
        // what he sees is three ticks old, his hits come a tick later
        double[] now = seen[tick % 8], old = seen[(tick + 5) % 8];
        now[0] = me.method_23317();
        now[1] = me.method_23320();
        now[2] = me.method_23321();
        if (tick < 12) return;
        double px = old[0] + (now[0] - old[0]) * 0.7, pz = old[2] + (now[2] - old[2]) * 0.7;
        String mode = f.foe;
        if (mode.equals("perch") && tick % 120 == 40) { // his pearls: up on the wall, down behind it
            boolean top = tick % 240 == 40;
            b.method_5859(0.5 + dice.nextInt(5) - 2, top ? 206.1 : 200.1, top ? 9.0 : me.method_23321() > 9.0 ? 5.5 : 12.5);
            say("  " + tick + " PERCH " + (top ? "on the wall" : "behind the wall"));
        }
        double dx = old[0] - b.method_23317(), dz = old[2] - b.method_23321(), dist = Math.max(0, Math.hypot(dx, dz) - 0.3);
        boolean ground = b.method_24828(), falling = !ground && b.field_6017 > 0;
        if (mode.equals("mace") && mace(srv, b, me, real, ground, px, old[1], pz)) return;
        if (mode.equals("cart")) carts(srv, b, me, real);
        hold(b, class_1802.field_22022, "sharpness,knockback", 5);
        run(srv, String.format(Locale.ROOT, "look at %.3f %.3f %.3f", px, old[1] - 0.35, pz));
        float charge = b.method_7261(0.5F);
        double up = me.method_23318() - b.method_23318();
        if (--sideFor <= 0) {
            side = -side;
            sideFor = 8 + dice.nextInt(16);
        }
        String step = "forward", across = "";
        boolean sprint = true, hit = charge >= 0.96F && b.method_33571().method_1022(new class_243(px, Math.max(old[1] - 1.6, Math.min(old[1], b.method_23320())), pz)) <= 3.2, jump = false;
        if (reset > 0) {
            reset--;
            sprint = false;
            step = mode.equals("space") ? "backward" : "";
        } else switch (mode) {
            case "crit" -> {
                jump = ground && charge >= 0.4F && charge < 0.75F && dist < 4.2;
                if (falling && charge > 0.85F) sprint = false;
                if (!ground) hit &= falling && !b.method_5624();
                else if (charge < 0.99F) hit = false;
            }
            case "space" -> {
                across = side > 0 ? "left" : "right";
                if (charge < 0.7F) {
                    step = dist < 3.2 ? "backward" : dist > 3.9 ? "forward" : "";
                    sprint = step.equals("forward");
                }
            }
            case "circle" -> {
                across = (tick / 60) % 2 == 0 ? "left" : "right";
                step = real > 3.6 ? "forward" : real < 2.4 ? "backward" : "";
            }
            case "jump" -> jump = ground;
            case "still", "perch" -> {
                step = real > 4.5 ? "forward" : "";
                sprint = false;
            }
            case "shield" -> {
                hit &= tick % 50 > 38;
                sprint = real > 5;
                if (b.method_6079().method_7960() || !b.method_6079().method_31574(class_1802.field_8288)) { }
            }
            case "cart" -> {
                across = side > 0 ? "left" : "right";
                step = real > 5.0 ? "forward" : real < 3.6 ? "backward" : "";
                sprint = step.equals("forward");
            }
            default -> {
                if (dist < 3.5) across = side > 0 ? "left" : "right";
                if (dist < 1.2) step = "";
            }
        }
        if (mode.equals("flee") && (near = real < 5 ? near + 1 : near) > 50) {
            // runs off, turns around a moment later
            if (++away > 70) away = near = 0;
            run(srv, String.format(Locale.ROOT, "look at %.3f %.3f %.3f", b.method_23317() * 2 - px, old[1], b.method_23321() * 2 - pz));
            step = "forward";
            sprint = true;
            hit = false;
        }
        if (mode.equals("shield")) {
            if (tick % 50 <= 38) hold(b, class_1802.field_8255, null, 0);
            if (real < 7 && tick % 50 == 0) run(srv, "use continuous");
            if (tick % 50 == 39) run(srv, "stop");
        }
        if (swing) {
            swing = false;
            run(srv, "attack once");
        }
        jump |= ground && b.field_5976;
        // cannot get to him from down there (or up there)
        boolean reaches = b.method_33571().method_1022(new class_243(px, Math.max(old[1] - 1.6, Math.min(old[1], b.method_23320())), pz)) <= 3.2;
        stuck = !reaches && me.method_24828() && !mode.equals("flee") ? stuck + 1 : reaches ? 0 : stuck;
        if (stuck > 60) { // his pearl
            stuck = 0;
            b.method_5859(me.method_23317() + 0.8, me.method_23318() + 0.1, me.method_23321() + 0.8);
            b.method_64397((class_3218) b.method_51469(), b.method_51469().method_48963().method_48827(), 5);
        }
        run(srv, "move");
        if (!step.isEmpty()) run(srv, "move " + step);
        if (!across.isEmpty()) run(srv, "move " + across);
        run(srv, sprint && step.equals("forward") ? "sprint" : "unsprint");
        if (jump) run(srv, "jump once");
        if (hit && !swing && dice.nextInt(100) < 65) {
            swing = true;
            reset = 3 + dice.nextInt(2);
        }
    }

    /** Up with a wind charge every few seconds, down with the mace. */
    private static boolean mace(MinecraftServer srv, class_3222 b, class_3222 me, double real, boolean ground, double px, double py, double pz) {
        if (stage == 0) {
            if (!ground || real > 9 || tick - stageAt < 50 + dice.nextInt(30)) return false;
            stage = 1;
            stageAt = tick;
            run(srv, "stop");
            hold(b, class_1802.field_49098, null, 0);
            run(srv, "look down");
            return true;
        }
        if (stage == 1) {
            run(srv, "move forward");
            if (tick - stageAt == 2) run(srv, "jump once");
            if (tick - stageAt == 3) run(srv, "use once");
            if (tick - stageAt >= 5) {
                stage = 2;
                run(srv, "sprint");
            }
            return true;
        }
        if (stage == 2) {
            hold(b, class_1802.field_49814, "density,wind_burst", 5 > 0 ? 3 : 0);
            run(srv, String.format(Locale.ROOT, "look at %.3f %.3f %.3f", px, py - 0.5, pz));
            run(srv, "move");
            run(srv, real > 0.6 ? "move forward" : "move");
            double reach = b.method_33571().method_1022(new class_243(px, py - 0.3, pz));
            if (b.field_6017 > 1.5 && reach < 2.9) {
                run(srv, "attack once");
                stage = 3;
                stageAt = tick;
            } else if (ground && tick - stageAt > 8 || tick - stageAt > 80) {
                stage = 0;
                stageAt = tick;
            }
            return true;
        }
        if (tick - stageAt > 3) {
            stage = b.method_24828() ? 0 : 2;
            stageAt = tick;
        }
        return true;
    }

    private static net.minecraft.class_1701 cart;
    private static int cartAt;

    /** A cart next to the player now and then; the arrow comes a moment later. */
    private static void carts(MinecraftServer srv, class_3222 b, class_3222 me, double real) {
        class_3218 w = b.method_51469();
        if (cart != null && tick - cartAt >= 7) {
            if (!cart.method_31481()) {
                net.minecraft.class_1667 a = new net.minecraft.class_1667(w, cart.method_23317(), cart.method_23318() + 1.4, cart.method_23321(), new class_1799(class_1802.field_8107), null);
                a.method_7432(b);
                a.method_5639(20);
                a.method_18800(0, -2.6, 0);
                w.method_8649(a);
            }
            cart = null;
            return;
        }
        if (cart != null || tick - cartAt < 55 + dice.nextInt(20) || real > 6 || real < 2.5 || !b.method_6057(me)) return;
        double k = 1.3 / Math.max(0.1, real);
        class_2338 at = class_2338.method_49637(me.method_23317() + (b.method_23317() - me.method_23317()) * k, me.method_23318() + 0.2, me.method_23321() + (b.method_23321() - me.method_23321()) * k);
        if (!w.method_8320(at).method_26215() && !w.method_8320(at).method_27852(class_2246.field_10167) || w.method_8320(at.method_10074()).method_26215()) return;
        w.method_8501(at, class_2246.field_10167.method_9564());
        cart = new net.minecraft.class_1701(net.minecraft.class_1299.field_6053, w);
        cart.method_5814(at.method_10263() + 0.5, at.method_10264() + 0.0625, at.method_10260() + 0.5);
        w.method_8649(cart);
        cartAt = tick;
    }
}
