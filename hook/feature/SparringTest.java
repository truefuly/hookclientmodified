package hook.feature;

import java.util.Locale;
import java.util.Random;
import net.minecraft.class_310;
import net.minecraft.class_3222;
import net.minecraft.class_3532;
import net.minecraft.class_746;
import net.minecraft.server.MinecraftServer;

/** Tests only: a second player that really fights (its style is the name of the run), and what the fight looked like. */
final class SparringTest {
    static final int LONG = Integer.getInteger("hook.duel.ticks", 800);
    private static final Random random = new Random();
    private static String style = "";
    private static boolean swing;
    private static int tick, side = 1, sideFor, reset, foeLastHurt, meLastHurt, aimLag, dealtRow, takenRow, bestRow, worstRow;
    private static double noiseYaw, noisePitch;
    private static final double[][] seen = new double[8][3];
    private static volatile float dealt, taken;
    private static int walkTicks, walkSide, comboTicks, comboSide;
    private static volatile int hits, crits, sprintHits, hurts, foeSwings;
    private static float foeHp, meHp;
    // the view of the bot
    private static float yaw0, pitch0, turnYaw0, turnPitch0;
    private static int looks, down30, down45, back, off;
    private static double shakeUp, shake, pitchSum, pitchMax, speedMax, wantShake, wy0, wt0, gapSum, hpSum, move, wasted;
    private static int[] gaps = new int[8];

    private static boolean deaths;
    private static volatile int sent, came, weak, safe;

    /** Tests: a bad line (hook.duel.ping, both ways together, in ms) and a slow server (hook.duel.lag, ms more per tick); counts what becomes of every hit. */
    private static void line() {
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((p, w, hand, e, at) -> {
            if (w.method_8608()) sent++;
            else if (!p.method_5477().getString().equals("SlamBot") && e instanceof class_3222 b) {
                came++;
                if (p.method_7261(0.5F) < 0.9F) weak++;
                if (b.field_6008 > 10) safe++;
            }
            return net.minecraft.class_1269.field_5811;
        });
        int lag = Integer.getInteger("hook.duel.lag", 0), ping = Integer.getInteger("hook.duel.ping", 0) / 2;
        if (lag > 0) net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(x -> { try { Thread.sleep(lag); } catch (InterruptedException e) { } });
        slow(ping);
    }

    /** So many ms longer each way between this player and the server. */
    static void slow(int ping) {
        if (ping <= 0) return;
        try {
            var net = class_310.method_1551().method_1562().method_48296();
            for (var f : net.minecraft.class_2535.class.getDeclaredFields()) if (f.getType() == io.netty.channel.Channel.class) {
                f.setAccessible(true);
                ((io.netty.channel.Channel) f.get(net)).pipeline().addBefore("packet_handler", "slow", new io.netty.channel.ChannelDuplexHandler() {
                    @Override public void channelRead(io.netty.channel.ChannelHandlerContext c, Object m) { c.executor().schedule(() -> { c.fireChannelRead(m); }, ping, java.util.concurrent.TimeUnit.MILLISECONDS); }
                    @Override public void write(io.netty.channel.ChannelHandlerContext c, Object m, io.netty.channel.ChannelPromise p) { c.executor().schedule(() -> { c.writeAndFlush(m, p); }, ping, java.util.concurrent.TimeUnit.MILLISECONDS); }
                });
                System.out.println("CARTTEST BOT line with " + ping * 2 + " ms");
            }
        } catch (Exception e) {
            System.out.println("CARTTEST BOT no slow line: " + e);
        }
    }

    private static String anchorBy = "?";

    /** Every blast that hurts one of the two: whose it was, how much, and what the one who is hit was doing. */
    private static void blasts() {
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((p, w, hand, hit) -> {
            if (!w.method_8608() && w.method_8320(hit.method_17777()).method_27852(net.minecraft.class_2246.field_23152)) anchorBy = p.method_5477().getString();
            return net.minecraft.class_1269.field_5811;
        });
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((e, d, base, took, blocked) -> {
            if (!(e instanceof class_3222 p) || !style.startsWith("duelcpvp")) return;
            String kind = d.method_5525(), by = d.method_5529() == null ? kind.startsWith("badRespawn") ? anchorBy : "-" : d.method_5529().method_5477().getString(), who = p.method_5477().getString();
            boolean mine = by.equals(who);
            if (d.method_48789(net.minecraft.class_8103.field_42246) && d.method_5526() == null) fires.put(who, tick);
            if (kind.startsWith("player")) thrown.add(new Thrown(p, tick, tick - fires.getOrDefault(who, -999), took, p.method_24828(), p.method_23317(), p.method_23318(), p.method_23321()));
            if (kind.startsWith("badRespawn") || kind.startsWith("explosion")) {
                if (who.equals("SlamBot")) { if (mine) foeSelf += took; } else if (who.equals("LoaderTest")) { if (mine) meSelf += took; else meFrom += took; }
            }
            var at = d.method_5510();
            if (Boolean.getBoolean("hook.duel.log")) System.out.println(String.format(Locale.ROOT, "CARTTEST DMG %d %s %s by %s base %.1f took %.1f blocked %s left %.1f %s vy %.2f blast %s", tick, who, kind, mine ? "SELF" : by, base, took, blocked, p.method_6032() + p.method_6067(), p.method_24828() ? "ground" : "air",
                p.method_18798().field_1351, at == null ? "?" : String.format(Locale.ROOT, "dy %.2f far %.2f ang %.0f use %d", at.field_1351 - p.method_23318(), Math.hypot(at.field_1352 - p.method_23317(), at.field_1350 - p.method_23321()), Math.abs(class_3532.method_15338(Math.toDegrees(Math.atan2(-(at.field_1352 - p.method_23317()), at.field_1350 - p.method_23321())) - p.method_5791())), p.method_6115() ? p.method_6048() : -1)));
        });
    }

    private static float meSelf, meFrom, foeSelf;

    /** What a sword hit does to the one who is hit: how high and how far he goes in the next eight ticks, and how long ago the fire hurt him. */
    private static final class Thrown {
        final class_3222 who;
        final int at, fire;
        final float took;
        final boolean ground;
        final double x, y, z;
        double up;

        Thrown(class_3222 who, int at, int fire, float took, boolean ground, double x, double y, double z) {
            this.who = who; this.at = at; this.fire = fire; this.took = took; this.ground = ground; this.x = x; this.y = y; this.z = z;
        }
    }

    private static final java.util.List<Thrown> thrown = new java.util.ArrayList<>();
    private static final java.util.Map<String, Integer> fires = new java.util.HashMap<>();
    /** on = the enemy burns all the time, in = he stands in the fire all the time. */
    private static final String BURN = System.getProperty("hook.duel.burn", "");

    private static void burns(class_3222 b) {
        if (!BURN.isEmpty() && tick > 20) {
            b.method_6016(net.minecraft.class_1294.field_5918);
            if (b.method_20802() <= 20) b.method_20803(200 + Math.max(0, b.method_20802()) % 20);
            if (BURN.equals("in")) b.method_64397((net.minecraft.class_3218) b.method_73183(), b.method_48923().method_48794(), 1.0F);
        }
        for (var i = thrown.iterator(); i.hasNext(); ) {
            Thrown t = i.next();
            t.up = Math.max(t.up, t.who.method_23318() - t.y);
            if (tick >= t.at && tick - t.at < 8) continue;
            i.remove();
            if (tick >= t.at) System.out.println(String.format(Locale.ROOT, "CARTTEST THROWN %d %s up %.2f far %.2f took %.1f %s fire %d", t.at, t.who.method_5477().getString(), t.up, Math.hypot(t.who.method_23317() - t.x, t.who.method_23321() - t.z), t.took, t.ground ? "ground" : "air", t.fire));
        }
    }

    static void start(String name) {
        ArenaTest.Fight f = ArenaTest.now = ArenaTest.of(name);
        if (f != null) {
            TOTEMS = f.totems();
            HARD = f.skill() > 0;
            PAUSE = new int[]{14, 8, 2}[f.skill()];
        }
        meSelf = meFrom = foeSelf = 0;
        thrown.clear();
        fires.clear();
        // the other test player gets up again at once when it dies: only this event shows that the fight is over
        if (!deaths) net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((who, by) -> {
            if (!(who instanceof class_3222 p) || !p.method_5477().getString().equals("SlamBot") || tick < 5) return;
            foeDeaths++;
            if (!ENDLESS) foeDead = true;
        });
        if (!deaths) blasts();
        if (!deaths) line();
        deaths = true;
        sent = came = weak = safe = 0;
        foeDeaths = 0;
        style = name;
        foeTotems = -1;
        tick = looks = down30 = down45 = back = off = hits = crits = sprintHits = hurts = foeSwings = dealtRow = takenRow = bestRow = worstRow = 0;
        reset = 0;
        walkTicks = walkSide = comboTicks = comboSide = 0;
        dealt = taken = 0;
        shakeUp = shake = pitchSum = pitchMax = speedMax = wantShake = gapSum = hpSum = 0;
        near = farTicks = farDown = 0;
        farSum = farMax = 0;
        covered = bare = bareNow = bareMost = emptyFor = both = taps = 0; foePopAt = -99; refills.clear(); foeUsed = refill = mePops = nextCrystal = 0;
        meTotems = -1;
        why.clear();
        foeDead = false;
        mine = null;
        mineAt = null;
        stuck = foePlaced = foeNoSpot = 0;
        foeHp = meHp = -1;
        gaps = new int[8];
        rate(Integer.getInteger("hook.duel.rate", 20));
        random.setSeed(name.hashCode() + Long.getLong("hook.duel.seed", 1L));
    }

    /** The view of the bot, once per tick. */
    static void look(class_746 p) {
        var foe = class_310.method_1551().field_1687.method_18456().stream().filter(x -> x != p).findFirst().orElse(null);
        if (foe == null) return;
        float yaw = p.method_36454(), pitch = p.method_36455(), ty = class_3532.method_15393(yaw - yaw0), tp = pitch - pitch0;
        double dx = foe.method_23317() - p.method_23317(), dz = foe.method_23321() - p.method_23321(), dist = Math.hypot(dx, dz);
        double wy = Math.toDegrees(Math.atan2(-dx, dz)), wt = class_3532.method_15338(wy - wy0);
        if (tick > 40) {
            looks++;
            var k = p.field_3913.field_54155;
            boolean across = k.comp_3161() != k.comp_3162();
            if (dist > 3.9) { walkTicks++; if (across) walkSide++; }
            else if (dealtRow > 0) { comboTicks++; if (across) comboSide++; }
            shake += Math.abs(ty - turnYaw0) + Math.abs(tp - turnPitch0);
            shakeUp += Math.abs(tp - turnPitch0);
            wantShake += Math.abs(wt - wt0);
            if (ty * turnYaw0 < 0 && Math.abs(ty) > 0.6 && Math.abs(turnYaw0) > 0.6) back++;
            pitchSum += pitch;
            pitchMax = Math.max(pitchMax, pitch);
            if (dist > 5) {
                double level = Math.toDegrees(Math.atan2(p.method_23320() - foe.method_23320(), dist)), low = pitch - level;
                farTicks++;
                farSum += low;
                farMax = Math.max(farMax, low);
                if (low > 8) farDown++;
                if (Boolean.getBoolean("hook.duel.log") && tick % 4 == 0) System.out.println(String.format(Locale.ROOT, "CARTTEST WALK %d dist %.1f pitch %.0f his head %.0f off %.0f", tick, dist, pitch, level, class_3532.method_15338(wy - yaw)));
            }
            if (dist < 9 && Boolean.getBoolean("hook.duel.log")) {
                net.minecraft.class_10185 in = p.field_3913.field_54155;
                System.out.println("CARTTEST KEYS " + tick + " " + (in.comp_3159() ? "W" : "") + (in.comp_3160() ? "S" : "") + (in.comp_3161() ? "A" : "") + (in.comp_3162() ? "D" : "") + (in.comp_3163() ? "J" : "") + " d " + String.format(Locale.ROOT, "%.1f", dist));
            }
            if (pitch > 30) down30++;
            if (pitch > 45) down45++;
            if (pitch > 38 && Boolean.getBoolean("hook.duel.log")) System.out.println(String.format(Locale.ROOT, "CARTTEST DOWN %d pitch %.0f dist %.2f me y %.2f foe y %.2f off %.0f ground %b", tick, pitch, dist, p.method_23318() - 200, foe.method_23318() - 200, class_3532.method_15338(wy - yaw), p.method_24828()));
            speedMax = Math.max(speedMax, Math.hypot(ty, tp) * 20);
            if (Math.abs(class_3532.method_15338(wy - yaw)) > 25) off++;
            gapSum += dist;
            hpSum += p.method_6032() + p.method_6067();
            gaps[(int) Math.min(7, dist)]++;
        }
        yaw0 = yaw;
        pitch0 = pitch;
        turnYaw0 = ty;
        turnPitch0 = tp;
        wy0 = wy;
        wt0 = wt;
        tick++;
    }

    static boolean done() {
        return tick >= LONG || style.startsWith("duelcpvp") && foeDead;
    }

    static boolean won() {
        return style.startsWith("duelcpvp") ? foeDead || foeUsed > mePops * (ENDLESS ? 1.15 : 1) : dealt > taken * 1.15F;
    }

    static String result() {
        int n = Math.max(1, looks);
        if (style.startsWith("duelcpvp")) return String.format(Locale.ROOT, "[self %.0f his %.0f | he self %.0f] ", meSelf, meFrom, foeSelf) + String.format(Locale.ROOT, "%s ratio %.2f he used %d totems%s, I used %d (own fault %d, health %.1f), after %.1f s | dtaps %d, no totem %d ticks (longest %d), refill %.1f, both hands %d%%, shield %d%% | his crystals %d (no spot %d) | sword hits %d got %d | pitch avg %.0f shake %.2f gap %.1f %s", style, foeUsed / (double) Math.max(1, mePops), foeUsed, foeDead ? " and DIED" : "", mePops, why.getOrDefault("me:explosion.player by me", 0) + why.getOrDefault("me:badRespawnPoint", 0), hpSum / n, tick / 20.0, taps, bare, bareMost, refills.stream().mapToInt(i -> i).average().orElse(0), both * 100 / Math.max(1, tick), covered * 100 / Math.max(1, tick), foePlaced, foeNoSpot, hits, hurts, pitchSum / n, shake / n, gapSum / n, why);
        return String.format(Locale.ROOT, "walk: below his head %.1f max %.0f, over 8: %d%% of %d | ", farSum / Math.max(1, farTicks), farMax, farDown * 100 / Math.max(1, farTicks), farTicks) + "sent " + sent + " came " + came + " weak " + weak + " too early " + safe + " | " + String.format(Locale.ROOT, "%s dealt %.1f taken %.1f | hits %d (crit %d, sprint %d) got %d of %d swings, best combo %d, worst %d | pitch avg %.0f max %.0f, over 30: %d%%, over 45: %d%% | shake %.2f (up/down %.2f, needed %.2f) turns back %d%% top %.0f/s, off target %d%% | gap %.1f %s | sideways: walking up %d%%, in a combo %d%%",
            style, dealt, taken, hits, crits, sprintHits, hurts, foeSwings, bestRow, worstRow, pitchSum / n, pitchMax, down30 * 100 / n, down45 * 100 / n, shake / n, shakeUp / n, wantShake / n, back * 100 / n, speedMax, off * 100 / n, gapSum / n, java.util.Arrays.toString(gaps), walkSide * 100 / Math.max(1, walkTicks), comboSide * 100 / Math.max(1, comboTicks));
    }

    /** One tick of the other player, on the server. */
    static void foe() {
        MinecraftServer srv = class_310.method_1551().method_1576();
        if (srv == null) return;
        srv.execute(() -> {
            class_3222 b = srv.method_3760().method_14566("SlamBot"), me = null;
            for (class_3222 x : srv.method_3760().method_14571()) if (x != b && !x.method_5477().getString().equals("SlamBoy")) me = x;
            if (b == null && tick > 40) foeDead = true;
            if (b == null || me == null) return;
            // nobody starves: without food the one who can not refill it had no sprint after two minutes
            if (MirrorTest.HOST) for (class_3222 p : new class_3222[]{b, me}) if (p.method_7344().method_7586() < 20) { p.method_7344().method_7580(20); p.method_7344().method_7581(5.0F); }
            count(b, me);
            if (style.startsWith("duelcpvp")) burns(b);
            if (style.startsWith("duelcpvp")) crystals(srv, b, me);
            if (Boolean.getBoolean("hook.duel.log")) {
                if (hits != lastHits) { lastHits = hits; since = 0; }
                if (++since == 1 || since == 3 || since == 6 || since == 9) System.out.println(String.format(Locale.ROOT, "CARTTEST BACK %d +%d moved %.2f speed %.2f up %.2f", tick, since, Math.hypot(b.method_23317() - hx, b.method_23321() - hz), b.method_18798().method_37267(), b.method_18798().field_1351));
                if (since == 1) { hx = b.method_23317(); hz = b.method_23321(); }
            }
            if (style.endsWith("walk") || style.equals("duelcpvp4") || ArenaTest.now != null && ArenaTest.now.foe().equals("flee")) away(b, me);
            if (!MirrorTest.HOST) think(srv, b, me);
        });
    }

    /** He gets away again and again: the other player has to walk to him over hills. */
    private static int near, away;
    private static double farSum, farMax;
    private static int farTicks, farDown;
    private static void away(class_3222 b, class_3222 me) {
        near = b.method_5739(me) < 5 ? near + 1 : near;
        away++;
        if (near < 60 && away < 160 && tick != 3) return;
        away = 0;
        near = 0;
        for (int i = 0; i < 40; i++) {
            double a = random.nextDouble() * Math.PI * 2, far = 10 + random.nextInt(6), x = Math.floor(me.method_23317() + Math.cos(a) * far) + 0.5, z = Math.floor(me.method_23321() + Math.sin(a) * far) + 0.5;
            if (Math.abs(x) > 38 || Math.abs(z) > 38) continue;
            int y = 214;
            while (y > 190 && b.method_51469().method_22347(new net.minecraft.class_2338((int) Math.floor(x), y - 1, (int) Math.floor(z)))) y--;
            b.method_5859(x, y, z);
            return;
        }
    }

    private static final float WEAK = Float.parseFloat(System.getProperty("hook.duel.weak", "0"));
    private static final int BURY = Integer.getInteger("hook.duel.bury", 0);
    private static int buriedAt;
    private static float allBefore = -1;
    private static void count(class_3222 b, class_3222 me) {
        float all = b.method_6032() + b.method_6067();
        if (allBefore >= 0 && Math.abs(all - allBefore) > 0.3F && style.startsWith("duelcpvp") && b.method_6081() != null && Boolean.getBoolean("hook.duel.log"))
            System.out.println(String.format(Locale.ROOT, "CARTTEST HURT %d %.1f -> %.1f %s up %.1f dist %.1f", tick, allBefore, all, cause(b, MirrorTest.HOST ? me : b).replace(' ', '_'), b.method_23318() - me.method_23318(), b.method_5739(me)));
        allBefore = all;
        if (foeHp >= 0) {
            float d = foeHp - b.method_6032(), t = meHp - me.method_6032();
            if (d > 0.01F) {
                dealt += d;
                hits++;
                if (wasCrit) crits++;
                if (wasSprint) sprintHits++;
                takenRow = 0;
                bestRow = Math.max(bestRow, ++dealtRow);
                // players without a client get no push from the game: the same two pushes as in the game, plain and sprint
                boolean blast = MirrorTest.HOST || cause(b, b).startsWith("explosion") || cause(b, b).startsWith("badRespawn");
                if (!blast) push(b, 0.4, me.method_23317() - b.method_23317(), me.method_23321() - b.method_23321());
                double yaw = Math.toRadians(me.method_36454());
                if (wasSprint && !blast) push(b, 0.5, Math.sin(yaw), -Math.cos(yaw));
                log("HIT  " + (wasCrit ? "crit " : wasSprint ? "sprint " : "plain "), d, b, me);
            }
            if (t > 0.01F) {
                taken += t;
                hurts++;
                dealtRow = 0;
                worstRow = Math.max(worstRow, ++takenRow);
                log("got  ", t, b, me);
            }
        }
        if (WEAK > 0 && b.method_5805()) { // the drill for double taps: he never has more than this
            boolean fresh = tick - foePopAt < 30; // the totem gives its two yellow hearts, the second pop has to get through them
            float most = fresh ? 4 : 0;
            if (b.method_6067() > most) b.method_6073(most);
            if (b.method_6032() > WEAK || !fresh && tick - foePopAt > 45 && b.field_6008 <= 0) b.method_6033(WEAK);
        }
        if (BURY > 0 && me.method_5805() && tick % BURY == BURY - 1) { // a block on the head: does he get out of there?
            net.minecraft.class_2338 head = net.minecraft.class_2338.method_49638(me.method_33571());
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = -1; y <= 0; y++) if (y == 0 || x != 0 || z != 0)
                me.method_51469().method_8501(head.method_10069(x, y, z), (tick / BURY % 2 == 0 || x + z > 0 && x * z == 0 ? net.minecraft.class_2246.field_10340 : net.minecraft.class_2246.field_10540).method_9564());
            buriedAt = tick;
        }
        if (buriedAt > 0 && tick > buriedAt + 1 && !me.method_5757()) {
            System.out.println("CARTTEST BURY free after " + (tick - buriedAt) + " ticks");
            buriedAt = 0;
        }
        foeHp = b.method_6032();
        meHp = me.method_6032();
        wasSprint = me.method_5624();
        wasCrit = !me.method_24828() && me.field_6017 > 0 && !wasSprint;
    }

    private static void push(class_3222 b, double strength, double x, double z) {
        double l = Math.max(1.0E-4, Math.hypot(x, z));
        var v = b.method_18798();
        b.method_18800(v.field_1352 / 2 - x / l * strength, b.method_24828() ? Math.min(0.4, v.field_1351 / 2 + strength) : v.field_1351, v.field_1350 / 2 - z / l * strength);
    }

    private static void log(String what, float d, class_3222 b, class_3222 me) {
        if (Boolean.getBoolean("hook.duel.log")) System.out.println(String.format(Locale.ROOT, "CARTTEST FIGHT %d %s%.1f dist %.2f me y %.2f %s foe y %.2f charge %.2f", tick, what, d, Math.hypot(b.method_23317() - me.method_23317(), b.method_23321() - me.method_23321()) - 0.3, me.method_23318() - 200, me.method_24828() ? "ground" : "air", b.method_23318() - 200, b.method_7261(0.5F)));
    }

    // ---- a crystal fight with real health: totems for both, and the other player uses crystals too
    static int TOTEMS = 12;
    private static boolean HARD = Boolean.getBoolean("hook.duel.hard");
    private static final boolean ENDLESS = Boolean.getBoolean("hook.duel.endless");
    private static int PAUSE = Integer.getInteger("hook.duel.pause", 14);
    private static int foeTotems = -1, foeUsed, refill, meTotems, mePops, nextCrystal;
    static volatile boolean foeDead;
    private static volatile int foeDeaths;
    private static net.minecraft.class_1511 mine;

    private static final java.util.Map<String, Integer> why = java.util.Collections.synchronizedMap(new java.util.TreeMap<>());
    private static String cause(class_3222 who, class_3222 foe) {
        var d = who.method_6081();
        if (d == null) return "?";
        var by = d.method_5529();
        return d.method_5525() + (by == null ? "" : by == foe ? " by him" : " by me");
    }

    private static int totems(class_3222 p) {
        int n = 0;
        for (int i = 0; i < p.method_31548().method_5439(); i++) if (p.method_31548().method_5438(i).method_31574(net.minecraft.class_1802.field_8288)) n++;
        return n;
    }

    // how he holds his totems: ticks without one in either hand, ticks until the off-hand is full again, ticks with one in both hands; and pops shortly after another
    private static int covered, bare, bareNow, bareMost, emptyFor, both, taps, foePopAt = -99;
    private static final java.util.List<Integer> refills = new java.util.ArrayList<>();
    private static void hands(class_3222 me) {
        var totem = net.minecraft.class_1802.field_8288;
        boolean off = me.method_6079().method_31574(totem), main = me.method_6047().method_31574(totem);
        if (!off && !main) { bare++; bareMost = Math.max(bareMost, ++bareNow); } else bareNow = 0;
        if (off && main) both++;
        if (me.method_6039()) covered++;
        if (!off) emptyFor++;
        else if (emptyFor > 0) { refills.add(emptyFor); emptyFor = 0; }
    }

    /** A hard enemy digs himself in and takes nothing from his own blasts; on a flat floor that cannot be broken nobody can do that. */
    private static boolean covered(net.minecraft.class_3218 w, class_3222 b) {
        return HARD && !(ArenaTest.now != null && ArenaTest.now.ground() == 5);
    }

    private static void crystals(MinecraftServer srv, class_3222 b, class_3222 me) {
        if (me.method_5805()) hands(me);
        if (!b.method_5805() || b.method_6032() <= 0) { if (tick > 40) foeDead = true; return; }
        int mt = totems(me);
        if (meTotems >= 0 && mt < meTotems) { mePops += meTotems - mt; why.merge("me:" + cause(me, b), 1, Integer::sum); }
        if (ENDLESS && me.method_5805()) { // supplies never run out: the pops of both sides in the same time show who is better
            for (class_3222 p : new class_3222[]{me, b}) for (var slot : new net.minecraft.class_1304[]{net.minecraft.class_1304.field_6169, net.minecraft.class_1304.field_6174, net.minecraft.class_1304.field_6172, net.minecraft.class_1304.field_6166}) p.method_6118(slot).method_7974(0);
            var inv = me.method_31548();
            for (int i = 9; i < 15; i++) if (inv.method_5438(i).method_7960()) inv.method_5447(i, new net.minecraft.class_1799(net.minecraft.class_1802.field_8288));
            for (int i = 0; i < 9; i++) { var st = inv.method_5438(i); if (st.method_7914() > 1 && st.method_7947() < 8 && !st.method_7960()) st.method_7939(16); }
            mt = totems(me);
        }
        meTotems = mt;
        if (MirrorTest.HOST) { // the other one is a real player with the same bot: count what he really uses
            int ft = totems(b);
            if (foeTotems >= 0 && ft < foeTotems) { foeUsed += foeTotems - ft; if (tick - foePopAt <= 13) taps++; foePopAt = tick; why.merge("him:" + cause(b, me).replace("by him", "by ME").replace("by me", "by him").replace("by ME", "by me"), 1, Integer::sum); }
            foeTotems = ft;
            return;
        }
        // a new totem is back in his hand 5 ticks after the old one was used
        if (!b.method_6079().method_31574(net.minecraft.class_1802.field_8288)) {
            if (refill == 0) { refill = 5; foeUsed++; if (tick - foePopAt <= 13) taps++; foePopAt = tick; why.merge("him:" + cause(b, b), 1, Integer::sum); }
            else if (--refill == 0 && (ENDLESS || foeUsed < TOTEMS)) b.method_6122(net.minecraft.class_1268.field_5810, new net.minecraft.class_1799(net.minecraft.class_1802.field_8288));
            else if (refill == 0) refill = 1;
        } else refill = 0;
        if (ArenaTest.now != null && (ArenaTest.now.foe().equals("elytra") || ArenaTest.now.foe().equals("windmace"))) return; // only mace and wings
        net.minecraft.class_3218 w = (net.minecraft.class_3218) b.method_51469();
        if (mine != null) {
            if (nextCrystal <= 0) {
                if (!covered(w, b)) {
                    if (mine.method_5805() && mine.method_5739(b) < 5.0) mine.method_64397(w, w.method_48963().method_48802(b), 1.0F);
                } else if (mine.method_5805() && mine.method_5739(b) < 5.0) {
                    // he stands covered from his own blast: only what the bot does costs him something
                    float hp = b.method_6032();
                    int safe = b.field_6008;
                    var speed = b.method_18798();
                    var hand = b.method_6079().method_7972();
                    mine.method_64397(w, w.method_48963().method_48802(b), 1.0F);
                    b.method_6122(net.minecraft.class_1268.field_5810, hand);
                    if (b.method_5805()) b.method_6033(hp);
                    b.field_6008 = safe;
                    b.method_18799(speed);
                }
                mine = null;
                nextCrystal = PAUSE + random.nextInt(PAUSE < 4 ? 5 : 12);
            } else nextCrystal--;
            return;
        }
        if (tick < 30 || --nextCrystal > 0) return;
        if (mineAt != null) { // the obsidian lies there, now the crystal on it
            var box = new net.minecraft.class_238(mineAt.method_10084()).method_1012(0, 1, 0);
            if (w.method_22347(mineAt.method_10084()) && w.method_8335(null, box).isEmpty()) {
                mine = new net.minecraft.class_1511(w, mineAt.method_10263() + 0.5, mineAt.method_10264() + 1, mineAt.method_10260() + 0.5);
                mine.method_6839(false);
                w.method_8649(mine);
                foePlaced++;
                nextCrystal = 2 + random.nextInt(3);
            } else nextCrystal = 2;
            mineAt = null;
            return;
        }
        // next to the other player where it hurts them more than himself; in reach and in sight, on obsidian that lies there or that he places
        net.minecraft.class_2338 best = null, feet = me.method_24515();
        double score = -99;
        var eye = b.method_33571();
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = -3; y <= 1; y++) {
            var at = feet.method_10069(x, y, z);
            var st = w.method_8320(at);
            boolean there = st.method_27852(net.minecraft.class_2246.field_9987) || st.method_27852(net.minecraft.class_2246.field_10540);
            if (!w.method_22347(at.method_10084())) continue;
            if (!there && (!w.method_22347(at) || w.method_22347(at.method_10074()) || !w.method_8335(null, new net.minecraft.class_238(at)).isEmpty())) continue;
            var c = new net.minecraft.class_243(at.method_10263() + 0.5, at.method_10264() + 1, at.method_10260() + 0.5);
            double toMe = c.method_1022(me.method_73189()), toHim = c.method_1022(b.method_73189());
            if (eye.method_1022(c) > 4.5 || !w.method_8335(null, new net.minecraft.class_238(at.method_10084()).method_1012(0, 1, 0)).isEmpty()) continue;
            double hurtsMe = (1 - toMe / 12) * net.minecraft.class_9892.method_61731(c, me), hurtsHim = (1 - toHim / 12) * net.minecraft.class_9892.method_61731(c, b);
            if (hurtsMe < 0.35 || !covered(w, b) && hurtsHim > hurtsMe - 0.05) continue;
            if (w.method_17742(new net.minecraft.class_3959(eye, c.method_1031(0, 0.5, 0), net.minecraft.class_3959.class_3960.field_17558, net.minecraft.class_3959.class_242.field_1348, b)).method_17783() != net.minecraft.class_239.class_240.field_1333) continue;
            double v = hurtsMe * 1.5 - hurtsHim + (there ? 0.1 : 0);
            if (v > score) { score = v; best = at; }
        }
        if (best == null) { nextCrystal = 2; foeNoSpot++; return; }
        if (!w.method_22347(best)) nextCrystal = 1;
        else { w.method_8652(best, net.minecraft.class_2246.field_10540.method_9564(), 3); nextCrystal = 2; }
        mineAt = best;
    }
    private static net.minecraft.class_2338 mineAt;
    private static int foePlaced, foeNoSpot;

    /** A meadow with 200 layers of earth below it. kind 1: flat, 2: they start in a big crater, 3: both stand deep in a narrow pit. */
    static volatile boolean ground;
    static void ground(int kind) {
        ground = false;
        MinecraftServer srv = class_310.method_1551().method_1576();
        srv.execute(() -> {
            long t = System.nanoTime();
            var w = srv.method_30002();
            var grass = net.minecraft.class_2246.field_10219.method_9564();
            var dirt = net.minecraft.class_2246.field_10566.method_9564();
            var air = net.minecraft.class_2246.field_10124.method_9564();
            var p = new net.minecraft.class_2338.class_2339();
            var log = net.minecraft.class_2246.field_10431.method_9564();
            Random r = new Random(77);
            double[][] holes = new double[14][];
            for (int i = 0; i < holes.length; i++) holes[i] = new double[]{r.nextInt(40) - 20, 200 - r.nextInt(3), r.nextInt(40) - 14, 2.5 + r.nextInt(3)};
            var hard = (kind == 5 ? net.minecraft.class_2246.field_9987 : net.minecraft.class_2246.field_38420).method_9564();
            for (int x = -44; x <= 44; x++) for (int z = -44; z <= 44; z++) for (int y = 0; y < 216; y++) {
                var want = y > 199 ? air : y == 199 ? grass : dirt;
                if (kind >= 5 && y > 195 && y < 200) want = hard;
                if (kind == 4) {
                    int top = 200 + (int) Math.floor(2.2 * Math.sin(x * 0.23 + 1) + 2.2 * Math.cos(z * 0.19) + 0.5);
                    want = y < top ? dirt : y == top ? grass : y <= top + 3 && Math.floorMod(x * 31 + z * 17, 53) == 0 ? log : air;
                }
                if (kind == 2 && y > 190) for (double[] h : holes) if ((x - h[0]) * (x - h[0]) + (y - h[1]) * (y - h[1]) + (z - h[2]) * (z - h[2]) < h[3] * h[3]) want = air;
                if (kind == 3 && y > 191 && x >= -3 && x <= 3 && z >= -1 && z <= 14) want = air;
                if (w.method_8320(p.method_10103(x, y, z)) != want) w.method_8652(p, want, 2 | 16);
            }
            System.out.println("CARTTEST BOT ground " + kind + " in " + (System.nanoTime() - t) / 1000000 + " ms");
            ground = true;
        });
    }

    private static int lastHits, since, calm, stuck;

    /** The enemy really throws one: the angle that comes down nearest to the player. */
    private static void pearl(net.minecraft.class_3222 b, net.minecraft.class_243 to) {
        net.minecraft.class_243 from = b.method_33571().method_1031(0.0, -0.1, 0.0);
        double x = to.field_1352 - from.field_1352, z = to.field_1350 - from.field_1350, flat = Math.hypot(x, z), up = to.field_1351 - from.field_1351, best = 1e9, pitch = 0;
        for (double a = -60; a <= 45; a += 1) {
            double vx = Math.cos(Math.toRadians(a)) * 1.5, vy = Math.sin(Math.toRadians(a)) * 1.5, px = 0, py = 0;
            for (int i = 0; i < 60; i++) {
                vy = (vy - 0.03) * 0.99;
                vx *= 0.99;
                px += vx;
                py += vy;
                double d = Math.hypot(px - flat, py - up);
                if (d < best - 0.05) { best = d; pitch = a; }
            }
        }
        net.minecraft.class_1684 e = new net.minecraft.class_1684(b.method_51469(), b, new net.minecraft.class_1799(net.minecraft.class_1802.field_8634));
        double c = Math.cos(Math.toRadians(pitch));
        e.method_7485(x / flat * c, Math.sin(Math.toRadians(pitch)), z / flat * c, 1.5F, 0.0F);
        b.method_51469().method_8649(e);
    }
    private static double hx, hz;
    private static boolean wasCrit, wasSprint;

    private static void run(MinecraftServer srv, String c) {
        srv.method_3734().method_44252(srv.method_3739().method_9217(), "player SlamBot " + c);
    }

    private static void think(MinecraftServer srv, class_3222 b, class_3222 me) {
        // what it sees is 3 ticks old and its hits arrive one tick later, just like for the player with the bot
        double[] now = seen[tick % 8], old = seen[(tick + 5) % 8];
        now[0] = me.method_23317();
        now[1] = me.method_23320();
        now[2] = me.method_23321();
        if (tick < 12) return;
        if (ArenaTest.now != null && (ArenaTest.now.foe().equals("elytra") || ArenaTest.now.foe().equals("windmace"))) {
            if (ArenaTest.now.foe().equals("windmace")) hops(srv, b, me, old);
            else glides(srv, b, me, old);
            return;
        }
        noiseYaw = noiseYaw * 0.85 + random.nextGaussian() * 0.06;
        noisePitch = noisePitch * 0.85 + random.nextGaussian() * 0.05;
        double px = old[0] + (now[0] - old[0]) * 0.7 + noiseYaw, pz = old[2] + (now[2] - old[2]) * 0.7 + noiseYaw;
        run(srv, String.format(Locale.ROOT, "look at %.3f %.3f %.3f", px, old[1] - 0.35 + noisePitch, pz));
        double dx = old[0] - b.method_23317(), dz = old[2] - b.method_23321(), dist = Math.max(0, Math.hypot(dx, dz) - 0.3);
        float charge = b.method_7261(0.5F);
        boolean ground = b.method_24828(), falling = !ground && b.field_6017 > 0;
        String mode = style, foe = ArenaTest.now == null ? "" : ArenaTest.now.foe();
        if (!foe.isEmpty()) mode = "duel" + foe;
        if (mode.endsWith("mixed") || mode.endsWith("crystal")) mode = new String[]{"duelrush", "duelcrit", "duelspace", "duelselect"}[(tick / 150 + (int) (style.hashCode() & 7)) % 4];
        if (--sideFor <= 0) {
            side = -side;
            sideFor = 8 + random.nextInt(16);
        }
        String step = "forward", across = "";
        boolean sprint = true, hit = charge >= 0.96F && dist <= 2.95, jump = false;
        if (reset > 0) {
            reset--;
            sprint = false;
            step = mode.equals("duelspace") ? "backward" : "";
        } else if (mode.equals("duelcrit")) {
            jump = ground && charge >= 0.4F && charge < 0.75F && dist < 4.2;
            if (falling && charge > 0.85F) sprint = false;
            if (!ground) hit &= falling && !b.method_5624();
            else if (charge < 0.99F) hit = false;
        } else if (mode.equals("duelselect")) {
            // waits just out of reach, takes the hit and gives it back while he is still flying; comes himself when nothing happens
            across = side > 0 ? "left" : "right";
            boolean answer = b.field_6235 > 0 && b.field_6235 < 9, bored = ++calm > 30;
            if (answer) calm = 0;
            hit &= answer || bored || dist < 2.4;
            step = answer || bored ? "forward" : dist < 3.1 ? "backward" : dist > 3.7 ? "forward" : "";
            sprint = step.equals("forward");
            if (hit && bored) calm = 0;
        } else if (mode.equals("duelspace")) {
            across = side > 0 ? "left" : "right";
            if (charge < 0.7F) {
                step = dist < 3.2 ? "backward" : dist > 3.9 ? "forward" : "";
                sprint = step.equals("forward");
            }
        } else {
            if (dist < 3.5) across = side > 0 ? "left" : "right";
            if (dist < 1.2) step = "";
        }
        double real = Math.hypot(me.method_23317() - b.method_23317(), me.method_23321() - b.method_23321());
        switch (foe) {
            case "jump" -> jump = ground;
            case "still" -> { step = real > 4.5 ? "forward" : ""; across = ""; sprint = false; }
            case "circle" -> { across = (tick / 60) % 2 == 0 ? "left" : "right"; step = real > 3.6 ? "forward" : real < 2.4 ? "backward" : ""; }
            case "shield" -> { hit = false; sprint = real > 5; }
            default -> { }
        }
        if (foe.equals("shield")) { // the shield is up whenever the player is near, and drops for a moment now and then
            var held = b.method_6047();
            if (!held.method_31574(net.minecraft.class_1802.field_8255)) b.method_6122(net.minecraft.class_1268.field_5808, new net.minecraft.class_1799(net.minecraft.class_1802.field_8255));
            if (real < 6 && tick % 50 == 0) run(srv, "use continuous");
            if (tick % 50 == 38) run(srv, "stop");
        }
        if (swing) {
            swing = false;
            run(srv, "attack once");
            foeSwings++;
        }
        if (style.endsWith("walk")) jump |= ground && b.field_5976;
        if (style.startsWith("duelcpvp")) {
            jump |= ground && b.field_5976;
            stuck = b.method_73189().method_1022(me.method_73189()) > 4.5 ? stuck + 1 : 0;
            if (stuck > (foe.equals("pearl") ? 12 : 60) && me.method_24828()) { // a pearl to the player costs him five health, like for everybody
                stuck = 0;
                if (Boolean.getBoolean("hook.duel.realpearl")) {
                    stuck = -25;
                    pearl(b, me.method_73189());
                    return;
                }
                b.method_5859(me.method_23317() + 0.6, me.method_23318() + 0.1, me.method_23321() + 0.6);
                b.method_64397((net.minecraft.class_3218) b.method_51469(), b.method_51469().method_48963().method_48827(), 5);
            }
        }
        run(srv, "move");
        if (!step.isEmpty()) run(srv, "move " + step);
        if (!across.isEmpty()) run(srv, "move " + across);
        run(srv, sprint && step.equals("forward") ? "sprint" : "unsprint");
        if (jump) run(srv, "jump once");
        if (hit && !swing && random.nextInt(100) < 65) {
            swing = true;
            reset = 3 + random.nextInt(2);
        }
    }

    private static int flight, flightAt, passes, smashes, topAt;
    private static double turnedYaw, turnedPitch, eyeX, eyeY, eyeZ;
    private static boolean rockets;

    /** Up with rockets, a turn, down with the mace, away again: real wings and real rockets, eyes three ticks old, and only so many degrees a tick. */
    private static void glides(MinecraftServer srv, class_3222 b, class_3222 me, double[] old) {
        if (tick == 12) {
            run(srv, "stop");
            flight = passes = smashes = 0;
            topAt = 20;
        }
        if (tick < 24) return;
        boolean wings = b.method_6118(net.minecraft.class_1304.field_6174).method_31574(net.minecraft.class_1802.field_8833);
        if (flight == 0 && !wings) {
            if (b.method_24828() && tick - flightAt < 9) return; // hands need a moment for the wings and the wind charge
            cmd(srv, "attribute SlamBot fall_damage_multiplier base set 0");
            cmd(srv, "item replace entity SlamBot armor.chest with elytra[unbreakable={}]");
            cmd(srv, "item replace entity SlamBot weapon.mainhand with mace[enchantments={density:5,wind_burst:1}]");
            return;
        }
        var v = b.method_18798();
        double up = b.method_23318() - me.method_23318(), far = Math.hypot(b.method_23317() - me.method_23317(), b.method_23321() - me.method_23321());
        if (flight == 0 && !b.method_6128()) {
            if (b.method_24828()) v = new net.minecraft.class_243(v.field_1352, 0.95, v.field_1350); // his wind charge
            b.method_18799(v);
            if (!b.method_24828()) b.method_23669();
        }
        double wantYaw = turnedYaw, wantPitch = -62;
        boolean rocket = true;
        if (flight == 0) {
            if (Math.abs(b.method_23317()) > 26 || Math.abs(b.method_23321()) > 26) wantYaw = Math.toDegrees(Math.atan2(b.method_23317(), -b.method_23321()));
            if (up > topAt) {
                flight = 1;
                flightAt = tick;
                rockets = random.nextInt(2) == 0;
                passes++;
            }
        } else {
            double speed = Math.max(0.4, v.method_1033()), dist = Math.sqrt(far * far + up * up), t = Math.min(8, dist / speed);
            double tx = old[0] + (me.method_23317() - eyeX) * t, tz = old[2] + (me.method_23321() - eyeZ) * t, ty = old[1] - 0.6;
            double dx = tx - b.method_23317(), dy = ty - b.method_23320(), dz = tz - b.method_23321();
            wantYaw = Math.toDegrees(Math.atan2(-dx, dz));
            wantPitch = Math.toDegrees(Math.atan2(-dy, Math.hypot(dx, dz)));
            rocket = rockets && tick - flightAt > 6 && tick - flightAt < 16;
            var box = me.method_5829();
            var e = b.method_33571();
            double nx = Math.max(box.field_1323, Math.min(box.field_1320, e.field_1352)), ny = Math.max(box.field_1322, Math.min(box.field_1325, e.field_1351)), nz = Math.max(box.field_1321, Math.min(box.field_1324, e.field_1350));
            if (wings && dist < 8.0) { // a mace only smashes without wings: chestplate on, the rest of the way he falls
                cmd(srv, "item replace entity SlamBot armor.chest with netherite_chestplate[enchantments={protection:4}]");
                b.method_66281();
            }
            boolean near = !wings && e.method_1022(new net.minecraft.class_243(nx, ny, nz)) < 2.95;
            if (near && b.field_6017 > 1.5) {
                float before = me.method_6032() + me.method_6067();
                boolean shield = me.method_6039();
                double fall = b.field_6017;
                b.method_7324(me);
                b.method_6104(net.minecraft.class_1268.field_5808);
                smashes++;
                System.out.println(String.format(Locale.ROOT, "CARTTEST DIVE %d hits, fall %.1f, shield %b, health %.1f > %.1f, passes %d", tick, fall, shield, before, me.method_6032() + me.method_6067(), passes));
                flight = 0;
                flightAt = tick;
                topAt = 16 + random.nextInt(14);
            } else if (up < 0.6 || b.method_24828() || tick - flightAt > 70) {
                System.out.println(String.format(Locale.ROOT, "CARTTEST DIVE %d misses by %.1f, passes %d", tick, far, passes));
                flight = 0;
                flightAt = tick;
                topAt = 16 + random.nextInt(14);
            }
        }
        eyeX = me.method_23317();
        eyeZ = me.method_23321();
        double most = 13;
        turnedYaw += Math.max(-most, Math.min(most, class_3532.method_15338(wantYaw - turnedYaw)));
        turnedPitch += Math.max(-most, Math.min(most, wantPitch - turnedPitch));
        b.method_36456((float) turnedYaw);
        b.method_5847((float) turnedYaw);
        b.method_36457((float) turnedPitch);
        if (rocket && b.method_6128()) {
            double y = Math.toRadians(turnedYaw), p = Math.toRadians(turnedPitch), c = Math.cos(p), lx = -Math.sin(y) * c, ly = -Math.sin(p), lz = Math.cos(y) * c;
            v = b.method_18798();
            b.method_18800(v.field_1352 + lx * 0.1 + (lx * 1.5 - v.field_1352) * 0.5, v.field_1351 + ly * 0.1 + (ly * 1.5 - v.field_1351) * 0.5, v.field_1350 + lz * 0.1 + (lz * 1.5 - v.field_1350) * 0.5);
        }
        if (Boolean.getBoolean("hook.duel.log") && tick % 5 == 0) System.out.println(String.format(Locale.ROOT, "CARTTEST WINGS %d state %d up %.1f far %.1f speed %.2f fall %.1f hp %.1f", tick, flight, up, far, b.method_18798().method_1033(), b.field_6017, b.method_6032()));
    }

    /** A mace and wind charges, no wings: walks up, launches, steers a little on the way down like everybody can. */
    private static void hops(MinecraftServer srv, class_3222 b, class_3222 me, double[] old) {
        if (tick == 12) {
            run(srv, "stop");
            cmd(srv, "attribute SlamBot fall_damage_multiplier base set 0");
            cmd(srv, "item replace entity SlamBot weapon.mainhand with mace[enchantments={density:5,wind_burst:1}]");
            flight = passes = smashes = 0;
            flightAt = tick;
        }
        if (tick < 24) return;
        double dx = old[0] - b.method_23317(), dz = old[2] - b.method_23321(), far = Math.hypot(dx, dz), l = Math.max(0.1, far);
        double wantYaw = Math.toDegrees(Math.atan2(-dx, dz)), wantPitch = Math.toDegrees(Math.atan2(b.method_23320() - old[1], l));
        turnedYaw += Math.max(-13, Math.min(13, class_3532.method_15338(wantYaw - turnedYaw)));
        turnedPitch += Math.max(-13, Math.min(13, wantPitch - turnedPitch));
        b.method_36456((float) turnedYaw);
        b.method_5847((float) turnedYaw);
        b.method_36457((float) turnedPitch);
        var v = b.method_18798();
        if (b.method_24828()) {
            if (flight == 1 && tick - flightAt > 6) {
                System.out.println(String.format(Locale.ROOT, "CARTTEST DIVE %d misses by %.1f, passes %d", tick, far, passes));
                flight = 0;
                flightAt = tick;
            }
            if (far < 6.5 && tick - flightAt > 16) {
                flight = 1;
                flightAt = tick;
                passes++;
                b.method_18800(dx / l * Math.min(0.28, far / 26), 1.25, dz / l * Math.min(0.28, far / 26)); // jump and wind charge: about eight blocks
            } else b.method_18800(v.field_1352 * 0.4 + dx / l * 0.17, v.field_1351, v.field_1350 * 0.4 + dz / l * 0.17);
            return;
        }
        b.method_18800(v.field_1352 + dx / l * 0.024, v.field_1351, v.field_1350 + dz / l * 0.024);
        var box = me.method_5829();
        var e = b.method_33571();
        double nx = Math.max(box.field_1323, Math.min(box.field_1320, e.field_1352)), ny = Math.max(box.field_1322, Math.min(box.field_1325, e.field_1351)), nz = Math.max(box.field_1321, Math.min(box.field_1324, e.field_1350));
        if (flight == 1 && v.field_1351 < 0 && b.field_6017 > 1.5 && e.method_1022(new net.minecraft.class_243(nx, ny, nz)) < 2.95) {
            float before = me.method_6032() + me.method_6067();
            boolean shield = me.method_6039();
            double fall = b.field_6017;
            b.method_7324(me);
            b.method_6104(net.minecraft.class_1268.field_5808);
            smashes++;
            System.out.println(String.format(Locale.ROOT, "CARTTEST DIVE %d hits, fall %.1f, shield %b, health %.1f > %.1f, passes %d", tick, fall, shield, before, me.method_6032() + me.method_6067(), passes));
            flight = 0;
            flightAt = tick;
        }
    }

    private static void cmd(MinecraftServer srv, String c) {
        srv.method_3734().method_44252(srv.method_3739().method_9217(), c);
    }

    /** The game can run faster in tests: both players still move tick by tick. */
    static void rate(int perSecond) {
        MinecraftServer srv = class_310.method_1551().method_1576();
        if (srv != null) srv.execute(() -> srv.method_3734().method_44252(srv.method_3739().method_9217(), "tick rate " + perSecond));
    }

    static void stop() {
        rate(20);
        MinecraftServer srv = class_310.method_1551().method_1576();
        if (srv != null) srv.execute(() -> run(srv, "stop"));
    }
}
