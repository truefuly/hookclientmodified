package hook.feature;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.class_310;
import net.minecraft.class_638;
import net.minecraft.class_746;
import net.minecraft.class_2338;
import net.minecraft.class_2620;
import net.minecraft.class_2622;
import net.minecraft.class_2623;
import net.minecraft.class_2672;
import net.minecraft.class_2673;
import net.minecraft.class_2767;
import net.minecraft.class_1657;
import net.minecraft.class_2591;
import net.minecraft.class_2680;
import net.minecraft.class_2818;
import net.minecraft.class_2826;
import net.minecraft.class_2841;
import net.minecraft.class_243;

/**
 * Listens to what the server sends anyway and keeps the parts the game itself throws away:
 * <ul>
 *   <li>containers a chunk announces although the block you get to see there is plain stone,</li>
 *   <li>the exact place of chest lids, broken and placed blocks, doors, pistons and steps of players out of view,</li>
 *   <li>how a chunk is packed: read from disk (somebody was there before) or generated just now.</li>
 * </ul>
 * Nothing is sent or asked for.
 */
final class BaseSense {
    private BaseSense() {
    }

    /** A container the server told us about but does not show. */
    record Hidden(class_2338 place, String type, boolean natural) {
    }

    enum Sort { Container, Somebody, Building, Machine, Workstation, Far }

    /** Something somebody did a moment ago. */
    record Ping(class_243 place, Sort sort, String what, String who, long since) {
        long age() { return System.currentTimeMillis() - this.since; }
    }

    private static final Map<Long, Hidden> HIDDEN = new HashMap<>();
    private static final ArrayDeque<Ping> PINGS = new ArrayDeque<>();
    /** chunk -> 1 generated just now, -1 loaded from disk, 0 can't tell. */
    private static final Map<Long, Integer> AGE = new HashMap<>();
    private static final ConcurrentLinkedQueue<Runnable> TODO = new ConcurrentLinkedQueue<>();
    private static final ArrayDeque<long[]> CHUNKS = new ArrayDeque<>();
    private static final Map<Long, List<Object[]>> ANNOUNCED = new HashMap<>();
    private static class_638 level;
    private static int lastTick = Integer.MIN_VALUE;
    private static Object lastPacket;
    static int olds, news;

    /** Where these are, natural structures have them too. */
    private static final Set<String> COMMON = Set.of("chest", "barrel", "spawner", "mob_spawner", "trial_spawner", "vault", "brushable_block", "decorated_pot", "beehive", "bed", "bell", "sculk_sensor",
        "calibrated_sculk_sensor", "sculk_catalyst", "sculk_shrieker", "end_portal", "end_gateway", "campfire", "banner", "skull", "sign", "lectern", "comparator", "chiseled_bookshelf", "furnace", "smoker", "blast_furnace", "brewing_stand", "hopper", "dispenser", "trapped_chest", "potent_sulfur", "creaking_heart", "conduit");
    /** Only these say something as a hidden block. */
    private static final Set<String> TELLING = Set.of("chest", "trapped_chest", "barrel", "shulker_box", "hopper", "furnace", "blast_furnace", "smoker", "brewing_stand", "ender_chest", "enchanting_table", "beacon", "dispenser", "dropper", "crafter", "jukebox", "comparator", "daylight_detector", "lectern", "bed", "sign", "hanging_sign", "banner", "chiseled_bookshelf", "decorated_pot", "mob_spawner", "conduit", "copper_chest", "copper_golem_statue", "shelf");

    /** Every finder passes its packets on, one of them is enough. Comes from the network thread. */
    static void packet(Object pk) {
        if (pk == lastPacket) return;
        lastPacket = pk;
        if (pk instanceof net.minecraft.class_8038<?> bundle) { for (Object o : bundle.method_48324()) packet(o); return; }
        BaseFinder.onPacket(pk);
        if (pk instanceof class_2672 c) {
            List<Object[]> found = new ArrayList<>();
            int x = c.method_11523(), z = c.method_11524();
            c.method_38598().method_38587(x, z).accept((p, type, tag) -> found.add(new Object[]{new class_2338(p.method_10263(), p.method_10264(), p.method_10260()), type}));
            TODO.add(() -> {
                long k = BaseFinder.key(x, z);
                ANNOUNCED.put(k, found);
                CHUNKS.add(new long[]{x, z, 0});
            });
        } else if (pk instanceof class_2622 d) {
            class_2338 p = d.method_11293();
            class_2591<?> t = d.method_11291();
            TODO.add(() -> compare(p, t));
        } else if (pk instanceof class_2623 e) {
            class_2338 p = e.method_11298();
            String id = BaseFinder.id(e.method_11295());
            TODO.add(() -> {
                boolean box = id.contains("chest") || id.contains("shulker") || id.equals("barrel");
                ping(mid(p), box ? Sort.Container : Sort.Machine, words(id) + (box ? " opened" : ""));
                if (box && !BaseFinder.id(level.method_8320(p).method_26204()).equals(id)) HIDDEN.put(p.method_10063(), new Hidden(p, id, false));
            });
        } else if (pk instanceof class_2620 b) {
            class_2338 p = b.method_11277();
            int who = b.method_11280();
            if (b.method_11278() >= 0 && b.method_11278() < 10) TODO.add(() -> { if (class_310.method_1551().field_1724.method_5628() != who) ping(mid(p), Sort.Building, "Mining"); });
        } else if (pk instanceof class_2767 s) {
            String id = s.method_11894().method_55840().replace("minecraft:", "");
            boolean player = s.method_11888().name().equals("PLAYERS");
            class_243 at = new class_243(s.method_11890(), s.method_11889(), s.method_11893());
            TODO.add(() -> heard(id, player, at));
        } else if (pk instanceof class_2673 e) {
            int t = e.method_11532();
            class_2338 p = e.method_11531();
            if (e.method_11533()) {
                // the whole server hears these. Close by it is the exact place, else a point 32 blocks away in the right direction
                String what = t == 1023 ? "Wither spawned" : t == 1028 ? "Ender Dragon died" : t == 1038 ? "End portal opened" : null;
                if (what != null) TODO.add(() -> far(mid(p), what));
            }
            else if (t == 2001) TODO.add(() -> ping(mid(p), Sort.Building, "Block broken"));
            else if (t == 1000 || t == 1001 || t == 1002 || t == 1049 || t == 1050) TODO.add(() -> ping(mid(p), Sort.Machine, "Dispenser or crafter"));
            else if (t == 1029 || t == 1030 || t == 1031 || t == 1042 || t == 1043 || t == 1044) TODO.add(() -> ping(mid(p), Sort.Workstation, "Anvil or workstation"));
        }
    }

    private static class_243 mid(class_2338 p) { return new class_243(p.method_10263() + 0.5, p.method_10264() + 0.5, p.method_10260() + 0.5); }

    static String words(String id) {
        String s = id.replace('_', ' ');
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static void heard(String id, boolean player, class_243 at) {
        if (id.contains("chest.") || id.contains("barrel.") || id.contains("shulker_box.")) ping(at, Sort.Container, id.contains("close") ? "Container closed" : "Container opened");
        else if (id.startsWith("block.") && id.endsWith(".place")) ping(at, Sort.Building, "Block placed");
        else if (id.startsWith("block.") && id.endsWith(".break")) ping(at, Sort.Building, "Block broken");
        else if (id.contains("piston") || id.contains("dispenser") || id.contains("comparator") || id.contains("note_block") || id.contains("crafter")) ping(at, Sort.Machine, "Machine");
        else if (id.contains("anvil") || id.contains("grindstone") || id.contains("enchantment_table") || id.contains("smithing_table") || id.contains("brewing_stand") || id.contains("respawn_anchor") || id.contains("stonecutter") || id.contains("beacon") || id.contains("composter")) ping(at, Sort.Workstation, "Workstation");
        else if (player || id.startsWith("entity.player.") || id.startsWith("item.") || id.startsWith("entity.ender_pearl") || id.startsWith("entity.fishing_bobber"))
            ping(at, Sort.Somebody, id.endsWith(".step") ? "Somebody walks" : id.contains("eat") || id.contains("drink") ? "Somebody eats" : "Player");
        else if (id.contains("door.") || id.contains("fence_gate") || id.contains("button") || id.contains("lever")) ping(at, Sort.Building, "Door or button");
    }

    static final String[] WAYS = {"south", "south west", "west", "north west", "north", "north east", "east", "south east"};

    private static void far(class_243 at, String what) {
        class_746 me = class_310.method_1551().field_1724;
        double dx = at.field_1352 - me.method_23317(), dy = at.field_1351 - me.method_23318(), dz = at.field_1350 - me.method_23321(), d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        // right on top of us: it was in another dimension
        String where = d < 3 ? " in another dimension" : d < 30 ? "" : " far to the " + WAYS[Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45), 8)];
        PINGS.addLast(new Ping(at, Sort.Far, what + where, null, System.currentTimeMillis()));
    }

    private static void ping(class_243 at, Sort sort, String what) {
        class_746 me = class_310.method_1551().field_1724;
        if (me == null || level == null) return;
        // what we do ourselves is no news
        if (Math.abs(me.method_23317() - at.field_1352) < 7 && Math.abs(me.method_23321() - at.field_1350) < 7 && Math.abs(me.method_23318() - at.field_1351) < 7) return;
        String who = null;
        for (class_1657 p : level.method_18456()) if (p != me && Math.abs(p.method_23317() - at.field_1352) < 6 && Math.abs(p.method_23321() - at.field_1350) < 6 && Math.abs(p.method_23318() - at.field_1351) < 6) who = p.method_5820();
        for (Iterator<Ping> i = PINGS.iterator(); i.hasNext(); ) {
            Ping o = i.next();
            if (o.sort == sort && Math.abs(o.place.field_1352 - at.field_1352) < 3 && Math.abs(o.place.field_1351 - at.field_1351) < 3 && Math.abs(o.place.field_1350 - at.field_1350) < 3) { i.remove(); break; }
        }
        PINGS.addLast(new Ping(at, sort, what, who, System.currentTimeMillis()));
        if (PINGS.size() > 200) PINGS.pollFirst();
    }

    /** The server says a block with data is there: is that what we see? */
    private static void compare(class_2338 p, class_2591<?> type) {
        long k = p.method_10063();
        class_2680 s = level.method_8320(p);
        if (s.method_31709()) { HIDDEN.remove(k); return; }
        String id;
        try { id = class_2591.method_11033(type).method_12832(); } catch (Throwable t) { return; }
        if (!TELLING.contains(id)) return;
        HIDDEN.put(k, new Hidden(p, id, COMMON.contains(id)));
    }

    static void tick() {
        class_310 mc = class_310.method_1551();
        class_746 me = mc.field_1724;
        if (me == null || mc.field_1687 == null) return;
        if (me.field_6012 == lastTick) return;
        lastTick = me.field_6012;
        if (level != mc.field_1687) {
            level = mc.field_1687;
            HIDDEN.clear();
            PINGS.clear();
            AGE.clear();
            ANNOUNCED.clear();
            CHUNKS.clear();
            olds = news = 0;
        }
        for (Runnable r; (r = TODO.poll()) != null; ) {
            try { r.run(); } catch (RuntimeException ignored) { } // a packet of the world before
        }
        int n = CHUNKS.size();
        long budget = hook.utils.Perf.deadline(1.0);
        while (n-- > 0 && System.nanoTime() < budget) {
            long[] c = CHUNKS.poll();
            int x = (int) c[0], z = (int) c[1];
            Object o = level.method_2935().method_2857(x, z, net.minecraft.class_2806.field_12803, false);
            if (!(o instanceof class_2818 chunk)) {
                if (++c[2] < 40) CHUNKS.add(c);
                continue;
            }
            long k = BaseFinder.key(x, z);
            List<Object[]> list = ANNOUNCED.remove(k);
            if (list != null) for (Object[] e : list) compare((class_2338) e[0], (class_2591<?>) e[1]);
            int a = age(chunk);
            AGE.put(k, a);
            if (a > 0) news++; else if (a < 0) olds++;
        }
        if (me.field_6012 % 40 == 0) {
            HIDDEN.values().removeIf(h -> level.method_8320(h.place).method_31709());
            while (!PINGS.isEmpty() && PINGS.peekFirst().age() > 600_000) PINGS.pollFirst();
            if (AGE.size() > 40_000) AGE.clear();
        }
    }

    static float lastPacked;
    private static java.lang.reflect.Field dataField, kindsField, bitsField;
    private static boolean closed;

    /** The list of kinds and the numbers behind them, the game keeps both to itself. */
    private static Object[] inside(class_2841<class_2680> box) {
        if (closed) return null;
        try {
            if (bitsField == null) {
                for (var f : class_2841.class.getDeclaredFields()) if (f.getType().isRecord()) for (var g : f.getType().getDeclaredFields()) {
                    if (net.minecraft.class_2837.class.isAssignableFrom(g.getType())) { dataField = f; kindsField = g; }
                    if (net.minecraft.class_6490.class.isAssignableFrom(g.getType())) bitsField = g;
                }
                for (var f : new java.lang.reflect.Field[]{dataField, kindsField, bitsField}) f.setAccessible(true);
            }
            Object d = dataField.get(box);
            return new Object[]{kindsField.get(d), bitsField.get(d)};
        } catch (Throwable t) {
            closed = true;
            return null;
        }
    }

    /**
     * Saving writes the kinds of blocks of a section in the order they appear, without left-overs. A section that was
     * just generated still has the order the generator worked in, and kinds that were replaced again.
     */
    private static int age(class_2818 chunk) {
        int fits = 0, all = 0;
        for (class_2826 sec : chunk.method_12006()) {
            class_2841<class_2680> box = sec.method_12265();
            Object[] in = inside(box);
            if (in == null) return 0;
            net.minecraft.class_2837<?> kinds = (net.minecraft.class_2837<?>) in[0];
            net.minecraft.class_6490 bits = (net.minecraft.class_6490) in[1];
            int n = kinds.method_12197();
            if (n < 3 || n > 256) continue;
            int[] rank = new int[n];
            java.util.Arrays.fill(rank, -1);
            int seen = 0;
            for (int i = 0; i < 4096 && seen < n; i++) {
                int v = bits.method_15211(i);
                if (v < n && rank[v] < 0) rank[v] = seen++;
            }
            int run = 0;
            while (run < n && rank[run] == run) run++;
            fits += run;
            all += n;
        }
        if (all < 8) return 0;
        lastPacked = fits / (float) all;
        return lastPacked > 0.8f ? -1 : lastPacked < 0.55f ? 1 : 0;
    }

    static int ageOf(int cx, int cz) { return AGE.getOrDefault(BaseFinder.key(cx, cz), 0); }

    static Map<Long, Integer> ages() { return AGE; }

    /** Servers with an anti x-ray pack every chunk anew: then this tells nothing. */
    static boolean agesUseless() { return olds + news > 120 && (olds == 0 || news > olds * 60); }

    static java.util.Collection<Hidden> hidden() { return HIDDEN.values(); }

    static java.util.Collection<Ping> pings() { return PINGS; }
}
