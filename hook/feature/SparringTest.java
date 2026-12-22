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
    private static volatile int hits, crits, sprintHits, hurts, foeSwings;
    private static float foeHp, meHp;
    // the view of the bot
    private static float yaw0, pitch0, turnYaw0, turnPitch0;
    private static int looks, down30, down45, back, off;
    private static double shakeUp, shake, pitchSum, pitchMax, speedMax, wantShake, wy0, wt0, gapSum, move, wasted;
    private static int[] gaps = new int[8];

    static void start(String name) {
        style = name;
        tick = looks = down30 = down45 = back = off = hits = crits = sprintHits = hurts = foeSwings = dealtRow = takenRow = bestRow = worstRow = 0;
        reset = 0;
        dealt = taken = 0;
        shakeUp = shake = pitchSum = pitchMax = speedMax = wantShake = gapSum = 0;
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
            shake += Math.abs(ty - turnYaw0) + Math.abs(tp - turnPitch0);
            shakeUp += Math.abs(tp - turnPitch0);
            wantShake += Math.abs(wt - wt0);
            if (ty * turnYaw0 < 0 && Math.abs(ty) > 0.6 && Math.abs(turnYaw0) > 0.6) back++;
            pitchSum += pitch;
            pitchMax = Math.max(pitchMax, pitch);
            if (pitch > 30) down30++;
            if (pitch > 45) down45++;
            if (pitch > 38 && Boolean.getBoolean("hook.duel.log")) System.out.println(String.format(Locale.ROOT, "CARTTEST DOWN %d pitch %.0f dist %.2f me y %.2f foe y %.2f off %.0f ground %b", tick, pitch, dist, p.method_23318() - 200, foe.method_23318() - 200, class_3532.method_15338(wy - yaw), p.method_24828()));
            speedMax = Math.max(speedMax, Math.hypot(ty, tp) * 20);
            if (Math.abs(class_3532.method_15338(wy - yaw)) > 25) off++;
            gapSum += dist;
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
        return tick >= LONG;
    }

    static boolean won() {
        return dealt > taken * 1.15F;
    }

    static String result() {
        int n = Math.max(1, looks);
        return String.format(Locale.ROOT, "%s dealt %.1f taken %.1f | hits %d (crit %d, sprint %d) got %d of %d swings, best combo %d, worst %d | pitch avg %.0f max %.0f, over 30: %d%%, over 45: %d%% | shake %.2f (up/down %.2f, needed %.2f) turns back %d%% top %.0f/s, off target %d%% | gap %.1f %s",
            style, dealt, taken, hits, crits, sprintHits, hurts, foeSwings, bestRow, worstRow, pitchSum / n, pitchMax, down30 * 100 / n, down45 * 100 / n, shake / n, shakeUp / n, wantShake / n, back * 100 / n, speedMax, off * 100 / n, gapSum / n, java.util.Arrays.toString(gaps));
    }

    /** One tick of the other player, on the server. */
    static void foe() {
        MinecraftServer srv = class_310.method_1551().method_1576();
        if (srv == null) return;
        srv.execute(() -> {
            class_3222 b = srv.method_3760().method_14566("SlamBot"), me = null;
            for (class_3222 x : srv.method_3760().method_14571()) if (x != b) me = x;
            if (b == null || me == null) return;
            count(b, me);
            if (Boolean.getBoolean("hook.duel.log")) {
                if (hits != lastHits) { lastHits = hits; since = 0; }
                if (++since == 1 || since == 3 || since == 6 || since == 9) System.out.println(String.format(Locale.ROOT, "CARTTEST BACK %d +%d moved %.2f speed %.2f up %.2f", tick, since, Math.hypot(b.method_23317() - hx, b.method_23321() - hz), b.method_18798().method_37267(), b.method_18798().field_1351));
                if (since == 1) { hx = b.method_23317(); hz = b.method_23321(); }
            }
            think(srv, b, me);
        });
    }

    private static void count(class_3222 b, class_3222 me) {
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
                push(b, 0.4, me.method_23317() - b.method_23317(), me.method_23321() - b.method_23321());
                double yaw = Math.toRadians(me.method_36454());
                if (wasSprint) push(b, 0.5, Math.sin(yaw), -Math.cos(yaw));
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

    private static int lastHits, since;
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
        noiseYaw = noiseYaw * 0.85 + random.nextGaussian() * 0.06;
        noisePitch = noisePitch * 0.85 + random.nextGaussian() * 0.05;
        double px = old[0] + (now[0] - old[0]) * 0.7 + noiseYaw, pz = old[2] + (now[2] - old[2]) * 0.7 + noiseYaw;
        run(srv, String.format(Locale.ROOT, "look at %.3f %.3f %.3f", px, old[1] - 0.35 + noisePitch, pz));
        double dx = old[0] - b.method_23317(), dz = old[2] - b.method_23321(), dist = Math.max(0, Math.hypot(dx, dz) - 0.3);
        float charge = b.method_7261(0.5F);
        boolean ground = b.method_24828(), falling = !ground && b.field_6017 > 0;
        String mode = style;
        if (mode.endsWith("mixed") || mode.endsWith("crystal")) mode = new String[]{"duelrush", "duelcrit", "duelspace"}[(tick / 90 + (int) (style.hashCode() & 7)) % 3];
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
        if (swing) {
            swing = false;
            run(srv, "attack once");
            foeSwings++;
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
