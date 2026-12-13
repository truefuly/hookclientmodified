package hook.feature;

import hook.event.EventListener;
import hook.event.events.Render2DEvent;
import hook.event.events.Render3DEvent;
import hook.event.events.TickEvent;
import hook.module.setting.BooleanSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.RgbSetting;
import hook.module.setting.SettingVisibility;
import hook.utils.EncryptedString;
import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.class_1297;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_2818;
import net.minecraft.class_310;
import net.minecraft.class_638;

/**
 * Base hunting modules that judge whole areas instead of single blocks: suspicious chunks, caves, clusters, block
 * entities, tunnels that lead to something, decorated bases, dug shafts, spawner beams and a radar. They all read the
 * shared {@link BaseFinder} scan, so several of them together cost no more than one.
 */
public final class BaseHuntModules {
    private BaseHuntModules() {
    }

    // ------------------------------------------------------------------ shared: labels and beams
    record Label(double x, double y, double z, String title, String sub, int argb) {
    }

    /** A Base Finder module with name plates on its finds, refreshed twice a second. */
    abstract static class Hunt extends BaseFinderModules.Esp {
        final BooleanSetting beams = new BooleanSetting(EncryptedString.of("Beams"), true);
        final BooleanSetting tags = new BooleanSetting(EncryptedString.of("Name Tags"), true);
        volatile List<Label> labels = List.of();
        private final float[] scr = new float[2];
        private int nextRefresh;

        Hunt(String name, String desc, int argb) {
            super(name, desc, argb);
            this.beams.setDescription(EncryptedString.of("A beam of light over every find, visible from far away."));
            this.tags.setDescription(EncryptedString.of("Writes what was found and how far away it is."));
        }

        /** Looks at the scan results again and fills {@link #labels}. */
        abstract void refresh(List<Label> out);

        @Override
        void check() {
            int t = this.mc.field_1724.field_6012;
            if (t < this.nextRefresh && this.nextRefresh - t <= 10) return;
            this.nextRefresh = t + 10;
            List<Label> out = new ArrayList<>();
            this.refresh(out);
            this.labels = out;
        }

        @Override
        public void onDisable() {
            this.labels = List.of();
            this.nextRefresh = 0;
            super.onDisable();
        }

        void beam(BaseFinder.Draw d, double x, double z, double y, double half, Color c) {
            if (!this.beams.getValue()) return;
            d.box(x - half, y, z - half, x + half, Math.max(y + 40, 320), z + half, c, 60);
        }

        @EventListener
        public void onRender2D(Render2DEvent event) {
            List<Label> list = this.labels;
            if (list.isEmpty() || !this.tags.getValue() || this.mc.field_1724 == null || this.mc.field_1690.field_1842) return;
            net.minecraft.class_1041 w = this.mc.method_22683();
            int ww = w.method_4489(), wh = w.method_4506();
            float gui = Math.max(1.0f, (float) w.method_4495()), u = Math.max(0.75f, wh / 1080.0f);
            event.context.method_51448().pushMatrix();
            event.context.method_51448().scale(1.0f / gui, 1.0f / gui);
            try {
                MinecraftUiRenderer ui = new MinecraftUiRenderer(event.context, gui);
                int drawn = 0;
                for (Label l : list) {
                    if (drawn >= 60) break;
                    if (!hook.utils.RenderVisibility.project(l.x, l.y, l.z, ww, wh, this.scr)) continue;
                    float x = this.scr[0], y = this.scr[1];
                    if (x < 0 || y < 0 || x > ww || y > wh) continue;
                    drawn++;
                    String sub = l.sub + "  " + (int) hook.utils.RenderVisibility.cameraDistance(l.x, l.y, l.z) + "m";
                    float tw = Math.max(ui.textWidth(l.title, 13 * u, 1), ui.textWidth(sub, 10.5f * u, 0)) + 18 * u, th = 35 * u;
                    ui.round(x - tw / 2, y - th / 2, tw, th, 7 * u, 0xB00C0D11);
                    ui.textCentered(l.title, x, y - th / 2 + 4 * u, 13 * u, 1, l.argb | 0xFF000000);
                    ui.textCentered(sub, x, y - th / 2 + 19 * u, 10.5f * u, 0, 0xC8FFFFFF);
                }
            } finally {
                event.context.method_51448().popMatrix();
            }
        }
    }

    // ------------------------------------------------------------------ shared: rating of a chunk
    /** How suspicious a chunk is (0-100) and why. */
    record Rating(int score, String why) {
        static final Rating NONE = new Rating(0, "");
    }

    private static final Map<Long, Rating> CHUNKS = new HashMap<>();
    private static final Map<Long, Rating> CAVES = new HashMap<>();
    private static int ratedAt = Integer.MIN_VALUE;
    private static class_638 ratedWorld;

    /** Rates every scanned chunk, at most once a second no matter how many modules ask. */
    private static void rateAll() {
        class_310 mc = class_310.method_1551();
        int t = mc.field_1724.field_6012;
        if (ratedWorld == mc.field_1687 && t >= ratedAt && t - ratedAt < 20) return;
        ratedAt = t;
        ratedWorld = mc.field_1687;
        CHUNKS.clear();
        CAVES.clear();
        for (BaseFinder.ChunkData cd : BaseFinder.all()) {
            if (!BaseFinder.settled(cd)) continue;
            Rating all = rate(cd, false), cave = rate(cd, true);
            long k = BaseFinder.key(cd.cx, cd.cz);
            if (all.score > 0) CHUNKS.put(k, all);
            if (cave.score > 0) CAVES.put(k, cave);
        }
    }

    static Rating chunkRating(int cx, int cz) {
        return CHUNKS.getOrDefault(BaseFinder.key(cx, cz), Rating.NONE);
    }

    static Rating caveRating(int cx, int cz) {
        return CAVES.getOrDefault(BaseFinder.key(cx, cz), Rating.NONE);
    }

    /** No sky above it: a cave, a tunnel or a hidden room. In the Nether that is everything. */
    static boolean under(class_2338 p) {
        return BaseFinder.overworld() ? p.method_10264() < 40 || p.method_10264() < 62 && BaseFinder.skyLight(p) == 0 : BaseFinder.dimension().equals("the_nether");
    }

    private static int amount(List<class_2338> list, boolean underOnly) {
        if (!underOnly) return list.size();
        int n = 0;
        for (class_2338 p : list) if (under(p)) n++;
        return n;
    }

    private static Rating rate(BaseFinder.ChunkData cd, boolean cave) {
        int s = 0;
        StringBuilder why = new StringBuilder();
        int blocks = amount(BaseFinder.finds(cd, BaseFinder.BASE, BaseFinder.BASE_W), cave);
        if (blocks > 0) s += add(why, Math.min(40, cave ? blocks * 3 : BaseFinder.baseScore(cd) * 2), blocks + " blocks");
        int boxes = amount(BaseFinder.finds(cd, BaseFinder.STORAGE, BaseFinder.STORAGE_W), cave);
        if (boxes > 0) s += add(why, Math.min(30, 4 + boxes * 4), boxes + " containers");
        int lights = amount(BaseFinder.finds(cd, BaseFinder.LIGHT, BaseFinder.LIGHT_W), true);
        if (lights > 0) s += add(why, Math.min(25, 4 + lights * 4), lights + " hidden lights");
        if (!BaseFinder.natural(cd)) {
            boolean lit = cd.litVerdict != null ? cd.litVerdict : BaseFinder.overworld() && BaseFinder.litByPlayer(cd, 6, 8);
            if (lit && lights == 0) s += add(why, 20, "lit cave");
            int tunnel = cd.count(BaseFinder.TUNNEL);
            if (tunnel >= 4) s += add(why, Math.min(cave ? 35 : 20, 5 + tunnel), "tunnel");
            if (!cave) {
                int portals = cd.count(BaseFinder.PORTAL), signs = cd.count(BaseFinder.SIGN);
                if (portals > 0) s += add(why, 12, "portal");
                if (signs > 0) s += add(why, Math.min(12, signs * 3), signs + " signs");
            }
        }
        if (!cave) {
            int grown = cd.count(BaseFinder.KELP_GROWN), growable = cd.count(BaseFinder.KELP) - cd.kelpStuck;
            if (grown >= 3 && grown * 4 >= growable) s += add(why, 22, "grown kelp");
            int full = cd.count(BaseFinder.AMETHYST_FULL), bud = cd.count(BaseFinder.AMETHYST_BUD);
            if (full >= 6 && full * 100 >= (full + bud) * 60) s += add(why, 22, "grown amethyst");
            int picked = cd.count(BaseFinder.BERRY_PICKED);
            if (picked >= 3 && picked * 2 >= cd.count(BaseFinder.BERRY)) s += add(why, 8, "picked berries");
        }
        return s == 0 ? Rating.NONE : new Rating(Math.min(100, s), why.toString());
    }

    private static int add(StringBuilder why, int points, String text) {
        if (why.length() > 0) why.append(", ");
        why.append(text);
        return points;
    }

    /** Yellow (just over the threshold) to deep red (100). */
    static int heat(int score, int from) {
        double t = Math.max(0.0, Math.min(1.0, (score - from) / Math.max(1.0, 100.0 - from)));
        return 0xFF000000 | 255 << 16 | (int) (214 - 170 * t) << 8 | (int) (70 - 20 * t);
    }

    // ------------------------------------------------------------------ shared: block entities
    record Entity(class_2338 pos, String id, boolean natural) {
    }

    private static final Set<String> ALWAYS_NATURAL = Set.of("bee_nest", "spawner", "trial_spawner", "vault", "sculk_sensor", "sculk_catalyst",
        "sculk_shrieker", "suspicious_sand", "suspicious_gravel", "creaking_heart", "end_portal", "end_gateway");
    private static List<Entity> entities = List.of();
    private static int entitiesAt = Integer.MIN_VALUE;
    private static class_638 entitiesWorld;

    /** Every block entity in the loaded chunks (chests, furnaces, signs, spawners...), read at most once a second. */
    static List<Entity> blockEntities() {
        class_310 mc = class_310.method_1551();
        int t = mc.field_1724.field_6012;
        if (entitiesWorld == mc.field_1687 && t >= entitiesAt && t - entitiesAt < 20) return entities;
        entitiesAt = t;
        entitiesWorld = mc.field_1687;
        List<Entity> out = new ArrayList<>();
        for (class_2818 chunk : hook.utils.BlockUtil.getLoadedChunksList()) {
            if (chunk.method_12021().isEmpty()) continue;
            BaseFinder.ChunkData cd = BaseFinder.get(chunk.method_12004().field_9181, chunk.method_12004().field_9180);
            boolean structure = cd == null || !BaseFinder.settled(cd) || BaseFinder.natural(cd);
            for (class_2338 p : chunk.method_12021()) {
                class_2680 st = mc.field_1687.method_8320(p);
                String id = BaseFinder.id(st.method_26204());
                if (id.equals("air")) continue;
                boolean natural = ALWAYS_NATURAL.contains(id) || !BaseFinder.strong(id) && (structure || BaseFinder.naturalContainer(st, id, p));
                out.add(new Entity(p.method_10062(), id, natural));
            }
        }
        entities = out;
        return out;
    }

    static String nice(String id) {
        return id.replace('_', ' ');
    }

    /** "6 chest, 2 furnace, ..." - the most frequent first. */
    static String summary(Map<String, Integer> types, int max) {
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (Map.Entry<String, Integer> e : types.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).toList()) {
            if (b.length() > 0) b.append(", ");
            if (n++ == max) { b.append("..."); break; }
            b.append(e.getValue()).append(' ').append(nice(e.getKey()));
        }
        return b.toString();
    }

    // =================================================================== Sus Chunk Finder
    public static final class SusChunks extends Hunt {
        private final NumberSetting minScore = new NumberSetting(EncryptedString.of("Sus Score"), 5.0, 100.0, 30.0, 1.0);
        private final BooleanSetting neighbours = new BooleanSetting(EncryptedString.of("Count Neighbours"), true);
        private final BooleanSetting chunks = new BooleanSetting(EncryptedString.of("Highlight Chunks"), true);
        private final BooleanSetting blocks = new BooleanSetting(EncryptedString.of("Show Blocks"), true);
        private final BooleanSetting hideStructures = new BooleanSetting(EncryptedString.of("Hide Structures"), true);
        private Map<Long, Integer> found = Map.of();

        public SusChunks() {
            super("Sus Chunk Finder", "Adds up every clue in a chunk - player blocks, containers, hidden lights, lit caves, tunnels, portals, signs, grown kelp and amethyst - into a score from 0 to 100 and marks the suspicious ones. Yellow = a hint, red = almost certainly a base.", 0xFFFF6B4A);
            this.minScore.setDescription(EncryptedString.of("Score a chunk needs to be marked. Lower finds more, but also more false alarms."));
            this.neighbours.setDescription(EncryptedString.of("Chunks next to other suspicious chunks score higher - real bases are bigger than one chunk."));
            this.chunks.setDescription(EncryptedString.of("Colours the whole chunk at your feet height."));
            this.hideStructures.setDescription(EncryptedString.of("Skips villages, trial chambers, mineshafts and other natural structures unless blocks only players make are inside."));
            this.blocks.setDescription(EncryptedString.of("Boxes around every block a player placed in those chunks."));
            this.addSettings(this.minScore, this.neighbours, this.chunks, this.blocks, this.beams, this.tags, this.hideStructures, this.range, this.fill, this.tracers, this.walls, this.alerts);
            this.moreSettings(this.hideStructures, this.range, this.fill, this.walls);
        }

        @Override
        boolean needAir() {
            return true;
        }

        int score(BaseFinder.ChunkData cd) {
            int s = chunkRating(cd.cx, cd.cz).score;
            if (s == 0) return 0;
            if (this.hideStructures.getValue() && BaseFinder.natural(cd) && cd.count(BaseFinder.BASE) + cd.count(BaseFinder.STORAGE) < 4) return 0;
            if (this.neighbours.getValue()) {
                int best = 0;
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                    if (dx != 0 || dz != 0) best = Math.max(best, chunkRating(cd.cx + dx, cd.cz + dz).score);
                s += best / 4;
            }
            return Math.min(100, s);
        }

        Map<Long, Integer> testFound() {
            return this.found;
        }

        @Override
        void refresh(List<Label> out) {
            rateAll();
            Map<Long, Integer> f = new HashMap<>();
            for (BaseFinder.ChunkData cd : BaseFinder.all()) {
                int s = this.score(cd);
                if (s < this.minScore.getIntValue()) continue;
                String why = chunkRating(cd.cx, cd.cz).why;
                long k = BaseFinder.key(cd.cx, cd.cz);
                this.alertOnce(k, "suspicious chunk at " + BaseFinderModules.xz(cd) + " - " + s + "/100 (" + why + ")");
                if (!this.chunkInRange(cd)) continue;
                f.put(k, s);
                out.add(new Label(cd.centerX(), BaseFinder.feetY() + 3.0, cd.centerZ(), "Sus " + s, why, heat(s, this.minScore.getIntValue())));
            }
            this.found = f;
        }

        @EventListener
        public void onRender3D(Render3DEvent event) {
            if (this.found.isEmpty()) return;
            BaseFinder.Draw d = new BaseFinder.Draw();
            double y = BaseFinder.feetY();
            int n = 0;
            for (Map.Entry<Long, Integer> e : this.found.entrySet()) {
                int cx = net.minecraft.class_1923.method_8325(e.getKey()), cz = net.minecraft.class_1923.method_8332(e.getKey());
                Color c = BaseFinder.col(heat(e.getValue(), this.minScore.getIntValue()), 230);
                if (this.chunks.getValue()) d.chunk(cx, cz, y, c, Math.min(160, this.fill.getIntValue() + e.getValue() / 3));
                BaseFinder.ChunkData cd = this.blocks.getValue() ? BaseFinder.get(cx, cz) : null;
                if (cd != null) n = BaseFinderModules.drawList(this, d, c, playerBlocks(cd), n);
                this.beam(d, (cx << 4) + 8, (cz << 4) + 8, y, 0.4, c);
                if (this.tracers.getValue()) d.tracer(new class_243((cx << 4) + 8, y, (cz << 4) + 8), c);
            }
            d.render(event, this.walls.getValue());
        }
    }

    // =================================================================== Cave Analyzer
    public static final class CaveAnalyzer extends Hunt {
        private final NumberSetting low = new NumberSetting(EncryptedString.of("Visited From"), 5.0, 100.0, 15.0, 1.0);
        private final NumberSetting high = new NumberSetting(EncryptedString.of("Base From"), 5.0, 100.0, 38.0, 1.0);
        private final RgbSetting visited = new RgbSetting(EncryptedString.of("Visited Color"), 0xFF57C7FF);
        private final BooleanSetting baseOnly = new BooleanSetting(EncryptedString.of("Bases Only"), false);
        private final BooleanSetting outline = new BooleanSetting(EncryptedString.of("Mark Finds"), true);
        private List<BaseFinder.ChunkData> found = List.of();

        public CaveAnalyzer() {
            super("Cave Analyzer", "Rates what is under the ground in every chunk: placed lights, light nothing natural explains, dead-straight tunnels, containers and player blocks in caves. Puts a beam over caves somebody was in and a different one over caves that look like a base.", 0xFFFF5A5A);
            this.low.setDescription(EncryptedString.of("Cave rating (0-100) from which a cave counts as visited."));
            this.high.setDescription(EncryptedString.of("Cave rating from which it counts as a base."));
            this.baseOnly.setDescription(EncryptedString.of("Only shows caves that look like a base."));
            this.outline.setDescription(EncryptedString.of("Boxes the underground blocks that gave the rating."));
            this.addSettings(this.color, this.visited, this.low, this.high, this.baseOnly, this.outline, this.beams, this.tags, this.range, this.fill, this.tracers, this.walls, this.alerts);
            this.moreSettings(this.low, this.high, this.range, this.fill, this.walls);
        }

        @Override
        boolean needAir() {
            return true;
        }

        private int from() {
            return this.baseOnly.getValue() ? this.high.getIntValue() : Math.min(this.low.getIntValue(), this.high.getIntValue());
        }

        /** The chunk's own rating plus a part of its best neighbour: rooms rarely end at a chunk border. */
        int score(BaseFinder.ChunkData cd) {
            int s = caveRating(cd.cx, cd.cz).score;
            if (s == 0) return 0;
            int best = 0;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                if (dx != 0 || dz != 0) best = Math.max(best, caveRating(cd.cx + dx, cd.cz + dz).score);
            return Math.min(100, s + best / 3);
        }

        boolean base(BaseFinder.ChunkData cd) {
            return this.score(cd) >= this.high.getIntValue();
        }

        boolean shown(BaseFinder.ChunkData cd) {
            return caveRating(cd.cx, cd.cz).score >= 8 && this.score(cd) >= this.from();
        }

        @Override
        void refresh(List<Label> out) {
            rateAll();
            List<BaseFinder.ChunkData> f = new ArrayList<>();
            for (BaseFinder.ChunkData cd : BaseFinder.all()) {
                if (!this.shown(cd)) continue;
                Rating r = caveRating(cd.cx, cd.cz);
                boolean base = this.base(cd);
                if (base) this.alertOnce(BaseFinder.key(cd.cx, cd.cz), "cave base at " + BaseFinderModules.xz(cd) + " - " + this.score(cd) + "/100 (" + r.why + ")");
                if (!this.chunkInRange(cd)) continue;
                f.add(cd);
                out.add(new Label(cd.centerX(), BaseFinder.feetY() + 3.0, cd.centerZ(), (base ? "Cave Base " : "Visited Cave ") + this.score(cd), r.why, (base ? this.color : this.visited).getArgb()));
            }
            this.found = f;
        }

        @EventListener
        public void onRender3D(Render3DEvent event) {
            if (this.found.isEmpty()) return;
            BaseFinder.Draw d = new BaseFinder.Draw();
            int n = 0;
            for (BaseFinder.ChunkData cd : this.found) {
                Color c = BaseFinder.col((this.base(cd) ? this.color : this.visited).getArgb(), 230);
                this.beam(d, cd.centerX(), cd.centerZ(), -60, this.base(cd) ? 0.6 : 0.3, c);
                if (this.tracers.getValue()) d.tracer(new class_243(cd.centerX(), BaseFinder.feetY(), cd.centerZ()), c);
                if (!this.outline.getValue()) continue;
                for (class_2338 p : playerBlocks(cd)) {
                    if (n >= 1200) break;
                    if (!under(p) || !this.inRange(p)) continue;
                    d.block(p, c, this.fill.getIntValue());
                    n++;
                }
            }
            d.render(event, this.walls.getValue());
        }
    }

    /** Everything in the chunk a player placed: blocks, containers and lights. */
    static List<class_2338> playerBlocks(BaseFinder.ChunkData cd) {
        List<class_2338> out = new ArrayList<>(BaseFinder.finds(cd, BaseFinder.BASE, BaseFinder.BASE_W));
        out.addAll(BaseFinder.finds(cd, BaseFinder.STORAGE, BaseFinder.STORAGE_W));
        out.addAll(BaseFinder.finds(cd, BaseFinder.LIGHT, BaseFinder.LIGHT_W));
        return out;
    }

    // =================================================================== Block Entity ESP
    public static final class BlockEntityEsp extends Hunt {
        private final BooleanSetting storage = new BooleanSetting(EncryptedString.of("Storage"), true);
        private final BooleanSetting redstone = new BooleanSetting(EncryptedString.of("Redstone"), true);
        private final BooleanSetting work = new BooleanSetting(EncryptedString.of("Workstations"), true);
        private final BooleanSetting deco = new BooleanSetting(EncryptedString.of("Decoration"), true);
        private final BooleanSetting other = new BooleanSetting(EncryptedString.of("Everything Else"), true);
        private final BooleanSetting natural = new BooleanSetting(EncryptedString.of("Show Natural"), false);
        private final BooleanSetting debug = new BooleanSetting(EncryptedString.of("Chunk Counter"), false);
        private final NumberSetting minCount = new NumberSetting(EncryptedString.of("Counter Alert"), 2.0, 200.0, 20.0, 1.0);
        private final BooleanSetting movers = new BooleanSetting(EncryptedString.of("Chest Minecarts & Donkeys"), true);
        private final BooleanSetting signText = new BooleanSetting(EncryptedString.of("Signs In Chat"), false);
        private final hook.module.setting.StorageBlocksSetting kinds = new hook.module.setting.StorageBlocksSetting(EncryptedString.of("Containers"))
                .add("chest", "Chest", net.minecraft.class_1802.field_8106, true, new Color(255, 179, 71))
                .add("ender_chest", "Ender Chest", net.minecraft.class_1802.field_8466, true, new Color(60, 210, 170))
                .add("shulker", "Shulker Box", net.minecraft.class_1802.field_8545, true, new Color(200, 110, 255))
                .add("barrel", "Barrel", net.minecraft.class_1802.field_16307, true, new Color(232, 151, 70))
                .add("bookshelf", "Bookshelves & Shelves", net.minecraft.class_1802.field_40215, true, new Color(189, 126, 255));
        private final Set<Long> read = new HashSet<>();
        private static final int[] COLORS = {0xFFFFB347, 0xFFFF5A5A, 0xFF66A8FF, 0xFFC77DFF, 0xFF8BE28B};
        private static final Set<String> REDSTONE = Set.of("hopper", "dropper", "dispenser", "comparator", "crafter", "daylight_detector", "moving_piston", "calibrated_sculk_sensor", "command_block");
        private static final Set<String> WORK = Set.of("furnace", "blast_furnace", "smoker", "brewing_stand", "enchanting_table", "beacon", "conduit", "lectern", "jukebox", "campfire", "soul_campfire", "beehive");
        private List<Entity> shown = List.of();

        public BlockEntityEsp() {
            super("Block Entity ESP", "Marks every block with data in it: storage (pick which containers, each with its own color, plus chest minecarts and donkeys), redstone (red), workstations (blue), decoration like beds, signs, banners and heads (purple), everything else (green). Chunk Counter writes over each chunk how many of which it holds.", 0xFFFFB347);
            this.natural.setDescription(EncryptedString.of("Also shows block entities that generate on their own (spawners, bee nests, structure loot...)."));
            this.debug.setDescription(EncryptedString.of("Writes the number and kinds of block entities over every chunk that has some."));
            this.minCount.setDescription(EncryptedString.of("Chat alert when one chunk holds this many of them."));
            this.movers.setDescription(EncryptedString.of("Also shows chest minecarts, chest boats and donkeys or llamas with chests."));
            this.signText.setDescription(EncryptedString.of("Writes the text of every player sign with its coordinates in chat, once per sign."));
            SettingVisibility.set(this.kinds, this.storage::getValue);
            SettingVisibility.set(this.movers, this.storage::getValue);
            this.addSettings(this.storage, this.kinds, this.movers, this.redstone, this.work, this.deco, this.signText, this.other, this.natural, this.debug, this.minCount, this.range, this.fill, this.tracers, this.walls, this.alerts);
            this.moreSettings(this.minCount, this.range, this.fill, this.walls);
        }

        static int group(String id) {
            if (id.endsWith("chest") || id.equals("barrel") || id.endsWith("shulker_box") || id.equals("chiseled_bookshelf") || id.endsWith("_shelf")) return 0;
            if (REDSTONE.contains(id)) return 1;
            if (WORK.contains(id)) return 2;
            if (id.endsWith("_bed") || id.endsWith("sign") || id.endsWith("banner") || id.endsWith("head") || id.endsWith("skull") || id.equals("decorated_pot") || id.equals("bell") || id.endsWith("statue")) return 3;
            return 4;
        }

        private hook.module.setting.StorageBlocksSetting.Entry kind(String id) {
            return this.kinds.get(id.endsWith("shulker_box") ? "shulker" : id.equals("ender_chest") || id.equals("barrel") ? id : id.endsWith("shelf") ? "bookshelf" : "chest");
        }

        private Color colorOf(String id) {
            int g = group(id);
            hook.module.setting.StorageBlocksSetting.Entry k = g == 0 ? this.kind(id) : null;
            return k == null ? BaseFinder.col(COLORS[g], 235) : new Color(k.color().getRed(), k.color().getGreen(), k.color().getBlue(), 235);
        }

        private boolean shown(String id) {
            int g = group(id);
            if (!this.on(g)) return false;
            hook.module.setting.StorageBlocksSetting.Entry k = g == 0 ? this.kind(id) : null;
            return k == null || k.enabled();
        }

        @Override
        public void onDisable() {
            this.read.clear();
            super.onDisable();
        }

        private static String signText(net.minecraft.class_8242 t) {
            StringBuilder sb = new StringBuilder();
            for (net.minecraft.class_2561 line : t.method_49877(false)) {
                String s = line.getString().trim();
                if (!s.isEmpty()) sb.append(sb.length() > 0 ? " | " : "").append(s);
            }
            return sb.toString();
        }

        private void readSign(class_2338 p) {
            if (!(this.mc.field_1687.method_8321(p) instanceof net.minecraft.class_2625 sign) || !this.read.add(p.method_10063())) return;
            String text = (signText(sign.method_49853()) + " " + signText(sign.method_49854())).trim();
            if (!text.isEmpty()) BaseFinder.chat("Sign", BaseFinderModules.pos(p) + ": §e" + text);
        }

        private boolean on(int group) {
            return switch (group) {
                case 0 -> this.storage.getValue();
                case 1 -> this.redstone.getValue();
                case 2 -> this.work.getValue();
                case 3 -> this.deco.getValue();
                default -> this.other.getValue();
            };
        }

        int count() {
            return this.shown.size();
        }

        @Override
        void refresh(List<Label> out) {
            List<Entity> list = new ArrayList<>();
            Map<Long, Map<String, Integer>> per = new HashMap<>();
            for (Entity e : blockEntities()) {
                if (e.natural && !this.natural.getValue() || !this.shown(e.id)) continue;
                if (this.signText.getValue() && !e.natural && e.id.endsWith("sign")) this.readSign(e.pos);
                per.computeIfAbsent(BaseFinder.key(e.pos.method_10263() >> 4, e.pos.method_10260() >> 4), k -> new HashMap<>()).merge(e.id, 1, Integer::sum);
                if (list.size() < 2500 && this.inRange(e.pos)) list.add(e);
            }
            this.shown = list;
            for (Map.Entry<Long, Map<String, Integer>> e : per.entrySet()) {
                int total = 0;
                for (int v : e.getValue().values()) total += v;
                int x = (net.minecraft.class_1923.method_8325(e.getKey()) << 4) + 8, z = (net.minecraft.class_1923.method_8332(e.getKey()) << 4) + 8;
                if (total >= this.minCount.getIntValue()) this.alertOnce(e.getKey(), total + " block entities in the chunk at " + x + ", " + z + " (" + summary(e.getValue(), 4) + ")");
                if (this.debug.getValue() && this.inRange(new class_2338(x, (int) BaseFinder.feetY(), z)))
                    out.add(new Label(x, BaseFinder.feetY() + 2.0, z, total + " block entities", summary(e.getValue(), 3), this.color.getArgb()));
            }
        }

        @EventListener
        public void onRender3D(Render3DEvent event) {
            BaseFinder.Draw d = new BaseFinder.Draw().soft();
            for (Entity e : this.shown) {
                Color c = this.colorOf(e.id);
                d.block(e.pos, c, this.fill.getIntValue());
                if (this.tracers.getValue()) d.tracer(class_243.method_24953(e.pos), c);
            }
            if (this.storage.getValue() && this.movers.getValue() && this.mc.field_1687 != null && this.mc.field_1724 != null) {
                Color c = this.colorOf("chest");
                for (net.minecraft.class_1297 e : this.mc.field_1687.method_18112()) {
                    boolean animal = e instanceof net.minecraft.class_1492 h && h.method_6703();
                    String t = BaseFinder.entityId(e);
                    if (animal ? t.equals("trader_llama") : !(t.equals("chest_minecart") || t.equals("hopper_minecart") || t.endsWith("chest_boat") || t.endsWith("chest_raft"))) continue;
                    // mineshaft loot carts are natural
                    if (t.equals("chest_minecart") && !this.natural.getValue() && BaseFinder.naturalAt(e.method_23317(), e.method_23321())) continue;
                    if (e.method_5707(this.mc.field_1724.method_33571()) > this.range.getValue() * this.range.getValue()) continue;
                    net.minecraft.class_238 b = e.method_5829();
                    d.box(b.field_1323, b.field_1322, b.field_1321, b.field_1320, b.field_1325, b.field_1324, c, this.fill.getIntValue());
                    if (this.tracers.getValue()) d.tracer(new class_243(e.method_23317(), e.method_23318(), e.method_23321()), c);
                }
            }
            d.render(event, this.walls.getValue());
        }
    }

    // =================================================================== Cluster ESP
    public static final class ClusterEsp extends Hunt {
        private final NumberSetting minSize = new NumberSetting(EncryptedString.of("Min Blocks"), 2.0, 100.0, 6.0, 1.0);
        private final NumberSetting reach = new NumberSetting(EncryptedString.of("Max Gap"), 1.0, 16.0, 6.0, 1.0);
        private final BooleanSetting storageOnly = new BooleanSetting(EncryptedString.of("Storage Only"), false);
        /** {x1, y1, z1, x2, y2, z2, size} per group. */
        private List<double[]> found = List.of();

        public ClusterEsp() {
            super("Cluster ESP", "Groups player-placed containers, workstations and other block entities that stand close together and draws one box around each group - storage rooms, farms and hidden stashes stand out, single lost chests don't.", 0xFF5AE0C8);
            this.minSize.setDescription(EncryptedString.of("Blocks a group needs to be shown."));
            this.reach.setDescription(EncryptedString.of("Blocks with at most this many blocks between them belong to the same group."));
            this.storageOnly.setDescription(EncryptedString.of("Only counts chests, barrels, shulkers and shelves."));
            this.addSettings(this.color, this.minSize, this.reach, this.storageOnly, this.beams, this.tags, this.range, this.fill, this.tracers, this.walls, this.alerts);
            this.moreSettings(this.range, this.fill, this.walls);
        }

        List<double[]> testFound() {
            return this.found;
        }

        private static long cell(int x, int y, int z) {
            return ((long) x & 0x1FFFFFL) << 42 | ((long) z & 0x1FFFFFL) << 21 | (long) y & 0x1FFFFFL;
        }

        @Override
        void refresh(List<Label> out) {
            List<Entity> list = new ArrayList<>();
            for (Entity e : blockEntities()) {
                if (e.natural || this.storageOnly.getValue() && BlockEntityEsp.group(e.id) != 0) continue;
                if (list.size() < 6000) list.add(e);
            }
            // neighbours are looked up through a grid with cells as big as the gap
            int g = this.reach.getIntValue() + 1;
            Map<Long, List<Integer>> grid = new HashMap<>();
            for (int i = 0; i < list.size(); i++) {
                class_2338 p = list.get(i).pos;
                grid.computeIfAbsent(cell(Math.floorDiv(p.method_10263(), g), Math.floorDiv(p.method_10264(), g), Math.floorDiv(p.method_10260(), g)), k -> new ArrayList<>()).add(i);
            }
            boolean[] done = new boolean[list.size()];
            List<double[]> f = new ArrayList<>();
            for (int i = 0; i < list.size(); i++) {
                if (done[i]) continue;
                done[i] = true;
                ArrayDeque<Integer> open = new ArrayDeque<>(List.of(i));
                Map<String, Integer> types = new HashMap<>();
                double[] b = {1e9, 1e9, 1e9, -1e9, -1e9, -1e9, 0};
                while (!open.isEmpty()) {
                    Entity e = list.get(open.poll());
                    int x = e.pos.method_10263(), y = e.pos.method_10264(), z = e.pos.method_10260();
                    types.merge(e.id, 1, Integer::sum);
                    b[0] = Math.min(b[0], x);
                    b[1] = Math.min(b[1], y);
                    b[2] = Math.min(b[2], z);
                    b[3] = Math.max(b[3], x + 1);
                    b[4] = Math.max(b[4], y + 1);
                    b[5] = Math.max(b[5], z + 1);
                    b[6]++;
                    int gx = Math.floorDiv(x, g), gy = Math.floorDiv(y, g), gz = Math.floorDiv(z, g);
                    for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                        List<Integer> near = grid.get(cell(gx + dx, gy + dy, gz + dz));
                        if (near == null) continue;
                        for (int j : near) {
                            if (done[j]) continue;
                            class_2338 q = list.get(j).pos;
                            if (Math.abs(q.method_10263() - x) > g || Math.abs(q.method_10264() - y) > g || Math.abs(q.method_10260() - z) > g) continue;
                            done[j] = true;
                            open.add(j);
                        }
                    }
                }
                if (b[6] < this.minSize.getIntValue()) continue;
                class_2338 mid = new class_2338((int) Math.floor((b[0] + b[3]) / 2), (int) Math.floor((b[1] + b[4]) / 2), (int) Math.floor((b[2] + b[5]) / 2));
                this.alertOnce(BaseFinder.key(mid.method_10263() >> 4, mid.method_10260() >> 4), (int) b[6] + " blocks close together at " + BaseFinderModules.pos(mid) + " (" + summary(types, 4) + ")");
                if (!this.inRange(mid)) continue;
                f.add(b);
                out.add(new Label((b[0] + b[3]) / 2, b[4] + 1.2, (b[2] + b[5]) / 2, "Cluster " + (int) b[6], summary(types, 3), this.color.getArgb()));
            }
            this.found = f;
        }

        @EventListener
        public void onRender3D(Render3DEvent event) {
            if (this.found.isEmpty()) return;
            BaseFinder.Draw d = new BaseFinder.Draw();
            Color c = BaseFinder.col(this.color.getArgb(), 230);
            for (double[] b : this.found) {
                d.box(b[0] - 0.3, b[1] - 0.3, b[2] - 0.3, b[3] + 0.3, b[4] + 0.3, b[5] + 0.3, c, this.fill.getIntValue());
                this.beam(d, (b[0] + b[3]) / 2, (b[2] + b[5]) / 2, b[4] + 0.3, 0.25, c);
                if (this.tracers.getValue()) d.tracer(new class_243((b[0] + b[3]) / 2, (b[1] + b[4]) / 2, (b[2] + b[5]) / 2), c);
            }
            d.render(event, this.walls.getValue());
        }
    }

    // =================================================================== Tunnel Base Finder
    public static final class TunnelBases extends Hunt {
        private final NumberSetting minTunnel = new NumberSetting(EncryptedString.of("Min Tunnel"), 8.0, 200.0, 12.0, 4.0);
        private final NumberSetting minBlocks = new NumberSetting(EncryptedString.of("Min Blocks"), 1.0, 30.0, 4.0, 1.0);
        private final BooleanSetting path = new BooleanSetting(EncryptedString.of("Show Tunnel"), true);
        private final RgbSetting pathColor = new RgbSetting(EncryptedString.of("Tunnel Color"), 0xFF4FA3FF);
        private final BooleanSetting every = new BooleanSetting(EncryptedString.of("All Tunnels"), false);
        private List<List<class_2338>> bases = List.of();
        private List<class_2338> tunnel = List.of();

        public TunnelBases() {
            super("Tunnel Base Finder", "Follows dug tunnels from chunk to chunk and marks where they lead to player blocks, containers or lights underground. A tunnel alone is just mining - a tunnel with a room full of chests at the end is a base.", 0xFFFF7A3D);
            this.minTunnel.setDescription(EncryptedString.of("Blocks of straight tunnel that have to be connected (over several chunks)."));
            this.minBlocks.setDescription(EncryptedString.of("Player blocks needed in or next to the tunnel's chunks."));
            this.path.setDescription(EncryptedString.of("Also draws the tunnel that leads there."));
            this.every.setDescription(EncryptedString.of("Draws every dug tunnel, also the ones without a base - strip mines and travel tunnels show where players were."));
            SettingVisibility.set(this.pathColor, () -> this.path.getValue() || this.every.getValue());
            this.addSettings(this.color, this.minTunnel, this.minBlocks, this.path, this.every, this.pathColor, this.beams, this.tags, this.range, this.fill, this.tracers, this.walls, this.alerts);
            this.moreSettings(this.range, this.fill, this.walls);
        }

        @Override
        boolean needAir() {
            return true;
        }

        String testFound() {
            StringBuilder b = new StringBuilder();
            for (List<class_2338> l : this.bases) b.append(BaseFinderModules.pos(l.get(0))).append(" x").append(l.size()).append("; ");
            return b.toString();
        }

        @Override
        void refresh(List<Label> out) {
            Map<Long, BaseFinder.ChunkData> dug = new LinkedHashMap<>();
            for (BaseFinder.ChunkData cd : BaseFinder.all())
                if (cd.count(BaseFinder.TUNNEL) > 0 && BaseFinder.settled(cd) && !BaseFinder.natural(cd)) dug.put(BaseFinder.key(cd.cx, cd.cz), cd);
            Set<Long> seen = new HashSet<>(), used = new HashSet<>();
            List<List<class_2338>> f = new ArrayList<>();
            List<class_2338> line = new ArrayList<>();
            for (BaseFinder.ChunkData start : dug.values()) {
                if (!seen.add(BaseFinder.key(start.cx, start.cz))) continue;
                List<BaseFinder.ChunkData> group = new ArrayList<>();
                ArrayDeque<BaseFinder.ChunkData> open = new ArrayDeque<>(List.of(start));
                int length = 0;
                while (!open.isEmpty()) {
                    BaseFinder.ChunkData cd = open.poll();
                    group.add(cd);
                    length += cd.count(BaseFinder.TUNNEL) * 2; // every second block is sampled
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                        long k = BaseFinder.key(cd.cx + dx, cd.cz + dz);
                        BaseFinder.ChunkData n = dug.get(k);
                        if (n != null && seen.add(k)) open.add(n);
                    }
                }
                if (length < this.minTunnel.getIntValue()) continue;
                boolean any = false;
                for (BaseFinder.ChunkData cd : group) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    BaseFinder.ChunkData n = BaseFinder.get(cd.cx + dx, cd.cz + dz);
                    if (n == null || !BaseFinder.settled(n) || BaseFinder.natural(n)) continue;
                    long k = BaseFinder.key(n.cx, n.cz);
                    if (used.contains(k)) { any = true; continue; }
                    List<class_2338> blocks = playerBlocks(n);
                    blocks.removeIf(p -> !under(p));
                    if (blocks.size() < this.minBlocks.getIntValue()) continue;
                    any = true;
                    used.add(k);
                    class_2338 p = blocks.get(0);
                    this.alertOnce(k, "a tunnel leads to " + blocks.size() + " player blocks at " + BaseFinderModules.pos(p));
                    if (!this.inRange(p)) continue;
                    f.add(blocks);
                    out.add(new Label(p.method_10263() + 0.5, p.method_10264() + 1.8, p.method_10260() + 0.5, "Tunnel Base", blocks.size() + " blocks, " + length + " tunnel", this.color.getArgb()));
                }
                if (any && this.path.getValue() || this.every.getValue()) for (BaseFinder.ChunkData cd : group) line.addAll(cd.hits[BaseFinder.TUNNEL]);
            }
            this.bases = f;
            this.tunnel = line;
        }

        @EventListener
        public void onRender3D(Render3DEvent event) {
            if (this.bases.isEmpty() && this.tunnel.isEmpty()) return;
            BaseFinder.Draw d = new BaseFinder.Draw();
            Color c = BaseFinder.col(this.color.getArgb(), 230), pc = BaseFinder.col(this.pathColor.getArgb(), 150);
            int n = 0;
            for (List<class_2338> blocks : this.bases) {
                n = BaseFinderModules.drawList(this, d, c, blocks, n);
                class_2338 p = blocks.get(0);
                this.beam(d, p.method_10263() + 0.5, p.method_10260() + 0.5, p.method_10264() + 1.0, 0.3, c);
            }
            if (!this.tunnel.isEmpty()) {
                int m = 0;
                for (class_2338 p : this.tunnel) {
                    if (!this.inRange(p)) continue;
                    d.box(p.method_10263() + 0.25, p.method_10264() + 0.02, p.method_10260() + 0.25, p.method_10263() + 0.75, p.method_10264() + 0.1, p.method_10260() + 0.75, pc, 70);
                    if (++m > 800) break;
                }
            }
            d.render(event, this.walls.getValue());
        }
    }

    // =================================================================== Media Base Finder
    public static final class MediaBases extends Hunt {
        private final BooleanSetting music = new BooleanSetting(EncryptedString.of("Jukeboxes & Note Blocks"), true);
        private final BooleanSetting pictures = new BooleanSetting(EncryptedString.of("Maps, Frames & Paintings"), true);
        private final BooleanSetting banners = new BooleanSetting(EncryptedString.of("Banners & Heads"), true);
        private final BooleanSetting books = new BooleanSetting(EncryptedString.of("Books & Lecterns"), true);
        private final BooleanSetting decor = new BooleanSetting(EncryptedString.of("Pots & Candles"), true);
        private final NumberSetting minItems = new NumberSetting(EncryptedString.of("Min Items"), 1.0, 60.0, 5.0, 1.0);
        private final NumberSetting minKinds = new NumberSetting(EncryptedString.of("Min Kinds"), 1.0, 5.0, 2.0, 1.0);
        private static final String[] KIND = {"music", "pictures", "banners", "books", "pots"};
        private List<List<class_2338>> rooms = List.of();

        public MediaBases() {
            super("Media Base Finder", "Finds furnished bases by the things people only put up where they live: jukeboxes and note blocks, map walls, item frames, paintings, banners, heads, bookshelves, lecterns, flower pots and candles. Villages, mansions and other structures that have them too are left out.", 0xFFFF7AD9);
            this.minItems.setDescription(EncryptedString.of("How many of these a chunk needs."));
            this.minKinds.setDescription(EncryptedString.of("How many different kinds (music, pictures, banners, books, pots) have to be there."));
            this.addSettings(this.color, this.music, this.pictures, this.banners, this.books, this.decor, this.minItems, this.minKinds, this.beams, this.tags, this.range, this.fill, this.tracers, this.walls, this.alerts);
            this.moreSettings(this.range, this.fill, this.walls);
        }

        String testFound() {
            StringBuilder b = new StringBuilder();
            for (List<class_2338> l : this.rooms) b.append(BaseFinderModules.pos(l.get(0))).append(" x").append(l.size()).append("; ");
            return b.toString();
        }

        private int kind(String id) {
            if (id.equals("jukebox") || id.equals("note_block")) return this.music.getValue() ? 0 : -1;
            if (id.endsWith("item_frame") || id.equals("painting")) return this.pictures.getValue() ? 1 : -1;
            if (id.endsWith("banner") || id.endsWith("_head") || id.endsWith("_skull")) return this.banners.getValue() ? 2 : -1;
            if (id.endsWith("bookshelf") || id.equals("lectern")) return this.books.getValue() ? 3 : -1;
            if (id.equals("flower_pot") || id.startsWith("potted_") || id.equals("decorated_pot") || id.endsWith("candle")) return this.decor.getValue() ? 4 : -1;
            return -1;
        }

        @Override
        void refresh(List<Label> out) {
            Map<Long, List<class_2338>> spots = new HashMap<>();
            Map<Long, Map<String, Integer>> kinds = new HashMap<>();
            for (BaseFinder.ChunkData cd : BaseFinder.all()) {
                if (!BaseFinder.settled(cd)) continue;
                for (class_2338 p : playerBlocks(cd)) this.put(spots, kinds, p, BaseFinder.id(this.mc.field_1687.method_8320(p).method_26204()));
            }
            // heads are block entities, pictures are entities
            for (Entity e : blockEntities()) if (!e.natural && (e.id.endsWith("_head") || e.id.endsWith("_skull"))) this.put(spots, kinds, e.pos, e.id);
            if (this.pictures.getValue()) for (class_1297 e : this.mc.field_1687.method_18112()) {
                String id = BaseFinder.entityId(e);
                if ((id.endsWith("item_frame") || id.equals("painting")) && !BaseFinder.naturalAt(e.method_23317(), e.method_23321())) this.put(spots, kinds, e.method_24515(), id);
            }
            List<List<class_2338>> f = new ArrayList<>();
            for (Map.Entry<Long, List<class_2338>> e : spots.entrySet()) {
                Map<String, Integer> k = kinds.get(e.getKey());
                if (e.getValue().size() < this.minItems.getIntValue() || k.size() < this.minKinds.getIntValue()) continue;
                class_2338 p = e.getValue().get(0);
                this.alertOnce(e.getKey(), "furnished base at " + BaseFinderModules.pos(p) + " (" + summary(k, 5) + ")");
                if (!this.inRange(p)) continue;
                f.add(e.getValue());
                out.add(new Label(p.method_10263() + 0.5, p.method_10264() + 2.0, p.method_10260() + 0.5, "Media Base", summary(k, 3), this.color.getArgb()));
            }
            this.rooms = f;
        }

        private void put(Map<Long, List<class_2338>> spots, Map<Long, Map<String, Integer>> kinds, class_2338 p, String id) {
            int k = this.kind(id);
            if (k < 0) return;
            long key = BaseFinder.key(p.method_10263() >> 4, p.method_10260() >> 4);
            spots.computeIfAbsent(key, x -> new ArrayList<>()).add(p);
            kinds.computeIfAbsent(key, x -> new HashMap<>()).merge(KIND[k], 1, Integer::sum);
        }

        @EventListener
        public void onRender3D(Render3DEvent event) {
            if (this.rooms.isEmpty()) return;
            BaseFinder.Draw d = new BaseFinder.Draw();
            Color c = BaseFinder.col(this.color.getArgb(), 230);
            int n = 0;
            for (List<class_2338> blocks : this.rooms) {
                n = BaseFinderModules.drawList(this, d, c, blocks, n);
                class_2338 p = blocks.get(0);
                this.beam(d, p.method_10263() + 0.5, p.method_10260() + 0.5, p.method_10264() + 1.0, 0.3, c);
            }
            d.render(event, this.walls.getValue());
        }
    }

    // =================================================================== Hole ESP
    /** Shafts and staircases somebody dug. Chunks are read a few columns per tick, so it never costs a frame. */
    public static final class HoleEsp extends BaseFinderModules.Esp {
        private final BooleanSetting shafts = new BooleanSetting(EncryptedString.of("1x1 Shafts"), true);
        private final NumberSetting minDepth = new NumberSetting(EncryptedString.of("Min Depth"), 3.0, 60.0, 6.0, 1.0);
        private final BooleanSetting stairs = new BooleanSetting(EncryptedString.of("Staircases"), true);
        private final NumberSetting minSteps = new NumberSetting(EncryptedString.of("Min Steps"), 4.0, 40.0, 7.0, 1.0);
        private final RgbSetting stairColor = new RgbSetting(EncryptedString.of("Staircase Color"), 0xFFFFC857);
        /** chunk -> finds: {x, bottom y, z, height, 0} for a shaft, {x, top y, z, steps, direction 1-4} for stairs. */
        private final Map<Long, List<int[]>> found = new HashMap<>();
        private final Map<Long, Long> doneAt = new HashMap<>();
        private final class_2338.class_2339 at = new class_2338.class_2339();
        private class_638 world;
        private long chunk;
        private int column = -1;
        private List<int[]> current = new ArrayList<>();
        private static final class_2350[] SIDES = {class_2350.field_11043, class_2350.field_11035, class_2350.field_11034, class_2350.field_11039};

        public HoleEsp() {
            super("Hole ESP", "Finds 1x1 shafts straight down and dug staircases - caves never make them, so someone went down there. Good for hidden entrances and ladder shafts.", 0xFF7CFF9B);
            this.minDepth.setDescription(EncryptedString.of("How deep a shaft has to be."));
            this.minSteps.setDescription(EncryptedString.of("How many steps in a row a staircase needs."));
            SettingVisibility.set(this.minDepth, this.shafts::getValue);
            SettingVisibility.set(this.minSteps, this.stairs::getValue);
            SettingVisibility.set(this.stairColor, this.stairs::getValue);
            this.addSettings(this.color, this.shafts, this.minDepth, this.stairs, this.minSteps, this.stairColor, this.range, this.fill, this.tracers, this.walls, this.alerts);
            this.moreSettings(this.range, this.fill, this.walls);
        }

        @Override
        public void onDisable() {
            this.clear();
            super.onDisable();
        }

        private void clear() {
            this.found.clear();
            this.doneAt.clear();
            this.column = -1;
        }

        String testFound() {
            StringBuilder b = new StringBuilder("read=" + this.doneAt.size() + " ");
            for (List<int[]> l : this.found.values()) for (int[] f : l)
                b.append(f[4] == 0 ? "shaft " : "stairs ").append(f[0]).append(',').append(f[1]).append(',').append(f[2]).append(" x").append(f[3]).append("; ");
            return b.toString();
        }

        private boolean air(int x, int y, int z) {
            class_2680 st = this.world.method_8320(this.at.method_10103(x, y, z));
            if (st.method_26215()) return true;
            // ladders, vines and torches hang in dug shafts
            return st.method_26227().method_15769() && (BaseFinder.id(st.method_26204()).equals("ladder") || st.method_26220(this.world, this.at).method_1110());
        }

        private boolean solid(int x, int y, int z) {
            class_2680 st = this.world.method_8320(this.at.method_10103(x, y, z));
            return st.method_26216() && st.method_26227().method_15769();
        }

        private boolean walled(int x, int y, int z) {
            for (class_2350 s : SIDES) if (!this.solid(x + s.method_10148(), y, z + s.method_10165())) return false;
            return true;
        }

        @Override
        void check() {
            if (this.mc.field_1687 != this.world) {
                this.world = this.mc.field_1687;
                this.clear();
            }
            long end = hook.utils.Perf.deadline(1.0);
            while (System.nanoTime() < end) {
                if (this.column < 0 && !this.next()) return;
                this.column(this.column & 15, this.column >> 4);
                if (++this.column < 256) continue;
                this.column = -1;
                this.found.put(this.chunk, this.current);
                this.doneAt.put(this.chunk, System.currentTimeMillis());
                for (int[] f : this.current)
                    this.alertOnce(this.chunk, (f[4] == 0 ? "dug shaft, " + f[3] + " deep, at " : "dug staircase, " + f[3] + " steps, at ") + f[0] + ", " + f[1] + ", " + f[2]);
            }
        }

        /** The nearest chunk not read yet; chunks right around you are read again after a while. */
        private boolean next() {
            int pcx = (int) Math.floor(this.mc.field_1724.method_23317()) >> 4, pcz = (int) Math.floor(this.mc.field_1724.method_23321()) >> 4;
            int r = Math.min((int) (this.range.getValue() / 16.0) + 1, Math.max(2, this.mc.field_1690.method_38521()));
            if (this.mc.field_1724.field_6012 % 100 == 0) {
                this.doneAt.keySet().removeIf(k -> Math.abs(net.minecraft.class_1923.method_8325(k) - pcx) > r + 3 || Math.abs(net.minecraft.class_1923.method_8332(k) - pcz) > r + 3);
                this.found.keySet().retainAll(this.doneAt.keySet());
            }
            long now = System.currentTimeMillis();
            for (int ring = 0; ring <= r; ring++) for (int dx = -ring; dx <= ring; dx++) for (int dz = -ring; dz <= ring; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                long k = BaseFinder.key(pcx + dx, pcz + dz);
                Long t = this.doneAt.get(k);
                if (t != null && (ring > 2 || now - t < 20_000L)) continue;
                BaseFinder.ChunkData cd = BaseFinder.get(pcx + dx, pcz + dz);
                if (cd == null || !BaseFinder.settled(cd)) continue;
                if (BaseFinder.natural(cd)) {
                    this.doneAt.put(k, now);
                    continue;
                }
                this.chunk = k;
                this.column = 0;
                this.current = new ArrayList<>();
                return true;
            }
            return false;
        }

        private void column(int lx, int lz) {
            int x = (net.minecraft.class_1923.method_8325(this.chunk) << 4) + lx, z = (net.minecraft.class_1923.method_8332(this.chunk) << 4) + lz;
            int bottom = this.world.method_31607();
            // from the highest of the neighbours down: the shaft itself may be open to the sky
            int top = bottom;
            for (class_2350 s : SIDES) top = Math.max(top, this.world.method_8624(net.minecraft.class_2902.class_2903.field_13202, x + s.method_10148(), z + s.method_10165()));
            int run = 0;
            for (int y = top; y >= bottom; y--) {
                boolean open = this.air(x, y, z);
                if (open && this.shafts.getValue() && this.walled(x, y, z)) {
                    run++;
                    continue;
                }
                if (run >= this.minDepth.getIntValue()) this.current.add(new int[]{x, y + 1, z, run, 0});
                run = 0;
                if (!open || !this.stairs.getValue() || !this.solid(x, y - 1, z)) continue;
                for (int dir = 0; dir < 4; dir++) {
                    int dx = SIDES[dir].method_10148(), dz = SIDES[dir].method_10165();
                    if (!this.step(x, y, z, dir) || this.step(x - dx, y + 1, z - dz, dir)) continue; // only from the top step
                    int n = 1;
                    while (n < 80 && this.step(x + dx * n, y - n, z + dz * n, dir)) n++;
                    if (n >= this.minSteps.getIntValue()) this.current.add(new int[]{x, y, z, n, dir + 1});
                }
            }
        }

        /** One step of a staircase one block wide: floor, air to walk through and closed walls on both sides. */
        private boolean step(int x, int y, int z, int dir) {
            if (!this.solid(x, y - 1, z) || !this.air(x, y, z) || !this.air(x, y + 1, z)) return false;
            int sx = SIDES[dir].method_10165(), sz = SIDES[dir].method_10148();
            for (int h = 0; h < 2; h++) if (!this.solid(x + sx, y + h, z + sz) || !this.solid(x - sx, y + h, z - sz)) return false;
            return true;
        }

        @EventListener
        public void onRender3D(Render3DEvent event) {
            if (this.found.isEmpty()) return;
            BaseFinder.Draw d = new BaseFinder.Draw();
            Color c = BaseFinder.col(this.color.getArgb(), 230), sc = BaseFinder.col(this.stairColor.getArgb(), 230);
            int n = 0;
            for (List<int[]> l : this.found.values()) for (int[] f : l) {
                if (n > 300 || !this.inRange(new class_2338(f[0], f[1], f[2]))) continue;
                n++;
                if (f[4] == 0) {
                    d.box(f[0] + 0.05, f[1], f[2] + 0.05, f[0] + 0.95, f[1] + f[3], f[2] + 0.95, c, this.fill.getIntValue());
                    if (this.tracers.getValue()) d.tracer(new class_243(f[0] + 0.5, f[1] + f[3], f[2] + 0.5), c);
                } else {
                    int dx = SIDES[f[4] - 1].method_10148(), dz = SIDES[f[4] - 1].method_10165();
                    for (int i = 0; i < f[3]; i++)
                        d.box(f[0] + dx * i + 0.05, f[1] - i + 0.01, f[2] + dz * i + 0.05, f[0] + dx * i + 0.95, f[1] - i + 0.12, f[2] + dz * i + 0.95, sc, Math.min(200, this.fill.getIntValue() + 30));
                    if (this.tracers.getValue()) d.tracer(new class_243(f[0] + 0.5, f[1], f[2] + 0.5), sc);
                }
            }
            d.render(event, this.walls.getValue());
        }
    }

    // =================================================================== Spawner Beam
    public static final class SpawnerBeam extends Hunt {
        private final NumberSetting width = new NumberSetting(EncryptedString.of("Beam Width"), 0.1, 1.5, 0.4, 0.1);
        private final BooleanSetting box = new BooleanSetting(EncryptedString.of("Spawner Box"), true);
        private final BooleanSetting trial = new BooleanSetting(EncryptedString.of("Trial Spawners"), false);
        private final BooleanSetting used = new BooleanSetting(EncryptedString.of("Find Used Ones"), true);
        private final BooleanSetting usedOnly = new BooleanSetting(EncryptedString.of("Used Only"), false);
        /** pos -> 0 untouched, 1 lit / farm blocks, 2 its timer ran (someone stood close). */
        private final Map<Long, Integer> verdicts = new HashMap<>();
        private final Map<Long, String> why = new HashMap<>();
        private static java.lang.reflect.Field delayField;
        private List<Entity> found = List.of();

        public SpawnerBeam() {
            super("Spawner Beam", "A beam of light over every mob spawner and a name tag with the mob in it, how many spawners stand there and the distance - easy to find from far away, even several stacked ones. Spawners a player was at turn red (somebody stood next to it) or orange (lit up or farm blocks around it).", 0xFFB45CFF);
            this.width.setDescription(EncryptedString.of("How thick the beams are."));
            this.box.setDescription(EncryptedString.of("A box around the spawner itself."));
            this.trial.setDescription(EncryptedString.of("Also the spawners in trial chambers."));
            SettingVisibility.set(this.width, this.beams::getValue);
            this.used.setDescription(EncryptedString.of("A spawner's timer only runs with a player within 16 blocks: one that already ran when you see it from far away was used by somebody."));
            this.usedOnly.setDescription(EncryptedString.of("Hides spawners nobody was at."));
            SettingVisibility.set(this.usedOnly, this.used::getValue);
            this.addSettings(this.color, this.used, this.usedOnly, this.beams, this.width, this.tags, this.box, this.trial, this.range, this.fill, this.tracers, this.walls, this.alerts);
            this.moreSettings(this.range, this.fill, this.walls);
        }

        @Override
        public void onDisable() {
            this.verdicts.clear();
            this.why.clear();
            super.onDisable();
        }

        /** Self-test: pos -> verdict / reason. */
        String testSeen() {
            StringBuilder b = new StringBuilder();
            for (Map.Entry<Long, Integer> e : this.verdicts.entrySet()) b.append(BaseFinderModules.pos(class_2338.method_10092(e.getKey()))).append('=').append(e.getValue()).append(' ').append(this.why.getOrDefault(e.getKey(), "")).append("; ");
            return b.toString();
        }

        private static int delay(net.minecraft.class_1917 logic) {
            try {
                if (delayField == null) {
                    for (String n : new String[]{"field_9154", "spawnDelay"}) {
                        try { delayField = net.minecraft.class_1917.class.getDeclaredField(n); break; } catch (NoSuchFieldException ignored) { }
                    }
                    if (delayField == null) return 20;
                    delayField.setAccessible(true);
                }
                return delayField.getInt(logic);
            } catch (Throwable t) {
                return 20;
            }
        }

        private static final java.util.Set<String> FARM = java.util.Set.of("water", "oak_sign", "oak_wall_sign", "hopper", "oak_trapdoor", "spruce_trapdoor", "iron_trapdoor",
                "stone_slab", "smooth_stone_slab", "oak_slab", "glass", "chest", "magma_block", "soul_sand", "kelp", "campfire", "lantern", "torch", "wall_torch", "sea_lantern", "glowstone");

        private int farmBlocks(net.minecraft.class_638 w, class_2338 sp) {
            int n = 0;
            class_2338.class_2339 m = new class_2338.class_2339();
            for (int dx = -4; dx <= 4; dx++) for (int dy = -4; dy <= 4; dy++) for (int dz = -4; dz <= 4; dz++) {
                m.method_10103(sp.method_10263() + dx, sp.method_10264() + dy, sp.method_10260() + dz);
                String id = BaseFinder.id(w.method_8320(m).method_26204());
                if (FARM.contains(id) || id.endsWith("_sign") || id.endsWith("_trapdoor")) n++;
            }
            return n;
        }

        private int verdict(class_2338 p) {
            long k = p.method_10063();
            Integer old = this.verdicts.get(k);
            if (old != null && old == 2) return 2;
            if (!(this.mc.field_1687.method_8321(p) instanceof net.minecraft.class_2636 sp)) return old == null ? 0 : old;
            int v = 0;
            // only a value seen from out of activation range tells about someone else
            int del = delay(sp.method_11390());
            if (old == null && BaseFinder.distSq(p) > 17.5 * 17.5 && del != 20) { v = 2; this.why.put(k, "someone stood here"); }
            else if (this.mc.field_1687.method_8314(net.minecraft.class_1944.field_9282, p.method_10084()) >= 3) { v = 1; this.why.put(k, "lit up"); }
            else {
                int farm = this.farmBlocks(this.mc.field_1687, p);
                if (farm >= 3) { v = 1; this.why.put(k, farm + " farm blocks"); }
            }
            if (old != null && old > v) return old;
            this.verdicts.put(k, v);
            return v;
        }

        private int argb(class_2338 p) {
            int v = this.used.getValue() ? this.verdicts.getOrDefault(p.method_10063(), 0) : 0;
            return v == 2 ? 0xFFFF5A4A : v == 1 ? 0xFFFFA03C : this.color.getArgb();
        }

        private String mob(class_2338 p) {
            try {
                if (this.mc.field_1687.method_8321(p) instanceof net.minecraft.class_2636 s) {
                    String id = ((hook.mixin.MobSpawnerLogicAccessor) s.method_11390()).getSpawnEntry().method_38093().method_10558("id").orElse("");
                    id = id.substring(id.indexOf(':') + 1).replace('_', ' ');
                    if (!id.isBlank()) return Character.toUpperCase(id.charAt(0)) + id.substring(1) + " Spawner";
                }
            } catch (Throwable ignored) {
                // the server sent no mob
            }
            return "Spawner";
        }

        @Override
        void refresh(List<Label> out) {
            List<Entity> f = new ArrayList<>();
            for (Entity e : blockEntities()) {
                if (!e.id.equals("spawner") && !(e.id.equals("trial_spawner") && this.trial.getValue())) continue;
                int v = this.used.getValue() ? this.verdict(e.pos) : 0;
                if (v == 0 && this.used.getValue() && this.usedOnly.getValue()) continue;
                if (this.inRange(e.pos)) f.add(e);
            }
            if (this.used.getValue()) f.sort((a, b) -> this.verdicts.getOrDefault(b.pos.method_10063(), 0) - this.verdicts.getOrDefault(a.pos.method_10063(), 0));
            List<class_2338> tagged = new ArrayList<>();
            for (Entity e : f) {
                boolean near = false;
                for (class_2338 t : tagged) if (t.method_10262(e.pos) < 9 * 9) {
                    near = true;
                    break;
                }
                if (near) continue; // one tag and one message for a stack of spawners
                tagged.add(e.pos);
                int n = 0;
                for (Entity o : f) if (o.pos.method_10262(e.pos) < 9 * 9) n++;
                String name = (n > 1 ? n + "x " : "") + (e.id.equals("spawner") ? this.mob(e.pos) : "Trial Spawner");
                String note = this.used.getValue() && this.verdicts.getOrDefault(e.pos.method_10063(), 0) > 0 ? this.why.get(e.pos.method_10063()) : null;
                this.alertOnce(e.pos.method_10063(), name + " at " + BaseFinderModules.pos(e.pos) + (note == null ? "" : " - " + note));
                out.add(new Label(e.pos.method_10263() + 0.5, e.pos.method_10264() + 1.9, e.pos.method_10260() + 0.5, name, note == null ? BaseFinderModules.pos(e.pos) : note, this.argb(e.pos)));
            }
            this.found = f;
        }

        @EventListener
        public void onRender3D(Render3DEvent event) {
            if (this.found.isEmpty()) return;
            BaseFinder.Draw d = new BaseFinder.Draw();
            for (Entity e : this.found) {
                Color c = BaseFinder.col(this.argb(e.pos), 230);
                if (this.box.getValue()) d.block(e.pos, c, this.fill.getIntValue());
                this.beam(d, e.pos.method_10263() + 0.5, e.pos.method_10260() + 0.5, e.pos.method_10264() + 1.0, this.width.getValue() / 2.0, c);
                if (this.tracers.getValue()) d.tracer(class_243.method_24953(e.pos), c);
            }
            d.render(event, this.walls.getValue());
        }
    }

    // =================================================================== Base Radar
    public static final class Radar extends hook.module.Module {
        private final NumberSetting chunks = new NumberSetting(EncryptedString.of("Radius (Chunks)"), 4.0, 32.0, 12.0, 1.0);
        private final NumberSetting size = new NumberSetting(EncryptedString.of("Size"), 100.0, 420.0, 210.0, 10.0);
        private final NumberSetting posX = new NumberSetting(EncryptedString.of("Position X %"), 0.0, 100.0, 1.0, 1.0);
        private final NumberSetting posY = new NumberSetting(EncryptedString.of("Position Y %"), 0.0, 100.0, 30.0, 1.0);
        private final NumberSetting minScore = new NumberSetting(EncryptedString.of("Sus Score"), 1.0, 100.0, 12.0, 1.0);
        private final NumberSetting opacity = new NumberSetting(EncryptedString.of("Background"), 0.0, 100.0, 70.0, 5.0);
        private final BooleanSetting players = new BooleanSetting(EncryptedString.of("Players"), true);
        private final BooleanSetting coords = new BooleanSetting(EncryptedString.of("Coordinates"), true);

        public Radar() {
            super(EncryptedString.of("Base Radar"), EncryptedString.of("A small map of the chunks around you, north up: suspicious chunks glow from yellow to red, natural structures are grey, players are white dots. Shows at a glance where to fly."), -1, hook.module.Category.DONUT);
            this.chunks.setDescription(EncryptedString.of("How many chunks in each direction the radar shows."));
            this.minScore.setDescription(EncryptedString.of("Suspicion score (0-100) from which a chunk lights up."));
            this.opacity.setDescription(EncryptedString.of("How dark the background of the map is."));
            this.addSettings(this.chunks, this.size, this.posX, this.posY, this.minScore, this.opacity, this.players, this.coords);
            this.moreSettings(this.posX, this.posY, this.opacity);
        }

        @EventListener
        public void onTick(TickEvent event) {
            if (this.mc.field_1687 == null || this.mc.field_1724 == null) return;
            BaseFinder.tick(true);
            rateAll();
        }

        @EventListener
        public void onPacket(hook.event.events.PacketReceiveEvent event) {
            BaseFinder.onPacket(event.packet);
        }

        @EventListener
        public void onRender2D(Render2DEvent event) {
            net.minecraft.class_746 me = this.mc.field_1724;
            if (me == null || this.mc.field_1690.field_1842) return;
            net.minecraft.class_1041 w = this.mc.method_22683();
            int ww = w.method_4489(), wh = w.method_4506();
            float gui = Math.max(1.0f, (float) w.method_4495()), u = Math.max(0.6f, wh / 1080.0f);
            float s = this.size.getIntValue() * u, foot = this.coords.getValue() ? 18 * u : 0;
            float x = (float) ((ww - s) * this.posX.getValue() / 100.0), y = (float) ((wh - s - foot) * this.posY.getValue() / 100.0);
            int r = this.chunks.getIntValue();
            float pad = 6 * u, cell = (s - pad * 2) / (r * 2 + 1), mid = x + s / 2, midY = y + s / 2;
            double px = me.method_23317(), pz = me.method_23321();
            int pcx = (int) Math.floor(px) >> 4, pcz = (int) Math.floor(pz) >> 4;
            // the map slides with you inside the chunk you are in
            float ox = (float) ((px - (pcx << 4) - 8) / 16.0) * cell, oz = (float) ((pz - (pcz << 4) - 8) / 16.0) * cell;
            event.context.method_51448().pushMatrix();
            event.context.method_51448().scale(1.0f / gui, 1.0f / gui);
            try {
                MinecraftUiRenderer ui = new MinecraftUiRenderer(event.context, gui);
                ui.round(x, y, s, s + foot, 10 * u, (int) (this.opacity.getValue() * 2.55) << 24 | 0x0C0D11);
                ui.pushClip(x + pad, y + pad, s - pad * 2, s - pad * 2);
                // scanned chunks next to each other in a row are one rectangle, only the special ones are drawn on their own
                for (int dz = -r - 1; dz <= r + 1; dz++) {
                    float cy = midY + (dz - 0.5f) * cell - oz;
                    int from = -r - 1, last = 0;
                    for (int dx = -r - 1; dx <= r + 2; dx++) {
                        int col = dx == r + 2 ? 0 : this.color(pcx + dx, pcz + dz);
                        if (dx > -r - 1 && col == last) continue;
                        if (last != 0) {
                            // whole pixels, so neighbouring rows touch without a seam
                            int x1 = Math.round(mid + (from - 0.5f) * cell - ox), x2 = Math.round(mid + (dx - 0.5f) * cell - ox), y1 = Math.round(cy), y2 = Math.round(cy + cell);
                            ui.rect(x1, y1, x2 - x1, y2 - y1, last);
                        }
                        from = dx;
                        last = col;
                    }
                }
                if (this.players.getValue()) for (net.minecraft.class_1657 p : this.mc.field_1687.method_18456()) {
                    if (p == me) continue;
                    ui.circle(mid + (float) ((p.method_23317() - px) / 16.0) * cell, midY + (float) ((p.method_23321() - pz) / 16.0) * cell, 3 * u, 0xFFFFFFFF);
                }
                // you: a dot and a line in the direction you look
                double yaw = Math.toRadians(me.method_36454());
                for (int i = 2; i <= 6; i++) ui.circle(mid - (float) Math.sin(yaw) * i * 2.0f * u, midY + (float) Math.cos(yaw) * i * 2.0f * u, 1.2f * u, UiPalette.accent(1.0f));
                ui.circle(mid, midY, 3.2f * u, UiPalette.accent(1.0f));
                ui.popClip();
                ui.textCentered("N", mid, y + 4 * u, 10 * u, 1, 0xB0FFFFFF);
                if (foot > 0) ui.textCentered((int) Math.floor(px) + ", " + (int) Math.floor(pz), mid, y + s - 1 * u, 11 * u, 0, 0xC8FFFFFF);
            } finally {
                event.context.method_51448().popMatrix();
            }
        }

        private int color(int cx, int cz) {
            BaseFinder.ChunkData cd = BaseFinder.get(cx, cz);
            if (cd == null) return 0;
            int score = chunkRating(cx, cz).score;
            return score >= this.minScore.getIntValue() ? heat(score, this.minScore.getIntValue()) : cd.inZone != null ? 0x40FFFFFF : 0x14FFFFFF;
        }
    }
}
