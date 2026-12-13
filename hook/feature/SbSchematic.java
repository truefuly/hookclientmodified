package hook.feature;

import com.mojang.serialization.Dynamic;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import net.minecraft.class_1208;
import net.minecraft.class_155;
import net.minecraft.class_1747;
import net.minecraft.class_1792;
import net.minecraft.class_1920;
import net.minecraft.class_1944;
import net.minecraft.class_1959;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_2415;
import net.minecraft.class_2470;
import net.minecraft.class_2487;
import net.minecraft.class_2499;
import net.minecraft.class_2505;
import net.minecraft.class_2507;
import net.minecraft.class_2509;
import net.minecraft.class_2512;
import net.minecraft.class_2520;
import net.minecraft.class_2586;
import net.minecraft.class_2680;
import net.minecraft.class_2769;
import net.minecraft.class_310;
import net.minecraft.class_3551;
import net.minecraft.class_3568;
import net.minecraft.class_3610;
import net.minecraft.class_6539;
import net.minecraft.class_7923;

/**
 * HookVisuals' own schematics, no Litematica needed: reads .litematic, .schem (WorldEdit) and .nbt (structure block)
 * files and holds the one that is placed in the world, with position, rotation, mirror and the layers shown.
 * An instance never changes: moving or turning it makes a new one, so the builder and the hologram can read it from
 * any thread. As a block view it answers in world coordinates.
 */
final class SbSchematic implements class_1920 {
    /** The blocks of a schematic: a palette and one palette number per cell (x, then z, then y). */
    static final class Data {
        final String name;
        final int sx, sy, sz;
        final char[] cells;
        final class_2680[] palette;
        final int[] counts;
        final int blocks;
        /** Blocks this Minecraft version doesn't know (from mods or newer versions): left out. */
        final int unknown;
        private Map<class_1792, Integer> materials;

        Data(String name, int sx, int sy, int sz, char[] cells, class_2680[] palette, int unknown) {
            this.name = name;
            this.sx = sx;
            this.sy = sy;
            this.sz = sz;
            this.cells = cells;
            this.palette = palette;
            this.unknown = unknown;
            this.counts = new int[palette.length];
            for (char c : cells) this.counts[c]++;
            int n = 0;
            for (int i = 0; i < palette.length; i++) if (!palette[i].method_26215()) n += this.counts[i];
            this.blocks = n;
        }

        class_2680 at(int x, int y, int z) {
            return x < 0 || y < 0 || z < 0 || x >= this.sx || y >= this.sy || z >= this.sz ? AIR : this.palette[this.cells[(y * this.sz + z) * this.sx + x]];
        }

        /** Items the whole schematic needs, most first. */
        Map<class_1792, Integer> materials() {
            if (this.materials == null) {
                Map<class_1792, Integer> m = new HashMap<>();
                for (int i = 0; i < this.palette.length; i++) addItems(m, this.palette[i], this.counts[i]);
                Map<class_1792, Integer> sorted = new LinkedHashMap<>();
                m.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).forEach(e -> sorted.put(e.getKey(), e.getValue()));
                this.materials = sorted;
            }
            return this.materials;
        }

        Data turned(int rot, int mirror) {
            if (rot == 0 && mirror == 0) return this;
            class_2415 m = MIRRORS[mirror];
            class_2470 r = ROTATIONS[rot];
            class_2680[] p = new class_2680[this.palette.length];
            for (int i = 0; i < p.length; i++) p[i] = this.palette[i].method_26185(m).method_26186(r);
            boolean swap = (rot & 1) == 1;
            int nx = swap ? this.sz : this.sx, nz = swap ? this.sx : this.sz;
            char[] out = new char[this.cells.length];
            int i = 0;
            for (int y = 0; y < this.sy; y++) for (int z = 0; z < this.sz; z++) for (int x = 0; x < this.sx; x++) {
                int mx = mirror == 2 ? this.sx - 1 - x : x, mz = mirror == 1 ? this.sz - 1 - z : z;
                int tx = rot == 0 ? mx : rot == 1 ? this.sz - 1 - mz : rot == 2 ? this.sx - 1 - mx : mz;
                int tz = rot == 0 ? mz : rot == 1 ? mx : rot == 2 ? this.sz - 1 - mz : this.sx - 1 - mx;
                out[(y * nz + tz) * nx + tx] = this.cells[i++];
            }
            return new Data(this.name, nx, this.sy, nz, out, p, this.unknown);
        }
    }

    private static final class_2680 AIR = class_2246.field_10124.method_9564();
    private static final class_2470[] ROTATIONS = {class_2470.field_11467, class_2470.field_11463, class_2470.field_11464, class_2470.field_11465};
    private static final class_2415[] MIRRORS = {class_2415.field_11302, class_2415.field_11300, class_2415.field_11301};
    static final String[] MIRROR_NAMES = {"Off", "Left-Right", "Front-Back"};
    private static final int MAX_CELLS = 60_000_000;

    /** As in the file. */
    final Data source;
    /** Rotated and mirrored. */
    final Data data;
    /** Path inside the schematics folder. */
    final String file;
    /** World position of the lowest north-west corner. */
    final int x, y, z;
    final int rot, mirror;
    /** Only the lowest so many layers are shown and built (0 = all). */
    final int layers;
    private final class_1959 biome;

    private SbSchematic(Data source, Data data, String file, int x, int y, int z, int rot, int mirror, int layers) {
        this.source = source;
        this.data = data;
        this.file = file;
        this.x = x;
        this.y = y;
        this.z = z;
        this.rot = rot;
        this.mirror = mirror;
        this.layers = Math.max(0, Math.min(layers, data.sy));
        class_1959 b = null;
        try {
            class_310 mc = class_310.method_1551();
            b = mc.field_1687.method_23753(mc.field_1724.method_24515()).comp_349();
        } catch (Throwable ignored) {
            // no world: default colours
        }
        this.biome = b;
    }

    static SbSchematic at(Data source, String file, int x, int y, int z, int rot, int mirror, int layers) {
        return new SbSchematic(source, source.turned(rot, mirror), file, x, y, z, rot, mirror, layers);
    }

    SbSchematic moved(int x, int y, int z) {
        return new SbSchematic(this.source, this.data, this.file, x, y, z, this.rot, this.mirror, this.layers);
    }

    SbSchematic withLayers(int n) {
        return new SbSchematic(this.source, this.data, this.file, this.x, this.y, this.z, this.rot, this.mirror, n);
    }

    /** Turned around its own middle. */
    SbSchematic turned(int rot, int mirror) {
        Data d = this.source.turned(rot & 3, mirror);
        int cx = this.x + (this.data.sx - d.sx) / 2, cz = this.z + (this.data.sz - d.sz) / 2;
        return new SbSchematic(this.source, d, this.file, cx, this.y, cz, rot & 3, mirror, this.layers);
    }

    int[] box() {
        return new int[]{this.x, this.y, this.z, this.x + this.data.sx - 1, this.y + this.data.sy - 1, this.z + this.data.sz - 1};
    }

    String signature() {
        return this.file + "|" + this.x + "|" + this.y + "|" + this.z + "|" + this.rot + "|" + this.mirror;
    }

    boolean shows(int wy) {
        return this.layers == 0 || wy - this.y < this.layers;
    }

    // ------------------------------------------------------------------ the placed schematic

    private static volatile SbSchematic current;
    private static String worldKey = "";
    private static volatile String loading = "";

    static SbSchematic current() {
        return current;
    }

    /** File being read right now ("" = none). */
    static String loading() {
        return loading;
    }

    static void place(SbSchematic s) {
        current = s;
        save();
    }

    static void remove() {
        current = null;
        save();
    }

    static Path folder() {
        Path p = class_310.method_1551().field_1697.toPath().resolve("schematics");
        try {
            Files.createDirectories(p);
        } catch (Throwable ignored) {
            // shown as an empty list
        }
        return p;
    }

    static boolean supported(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.endsWith(".litematic") || n.endsWith(".schem") || n.endsWith(".nbt");
    }

    /** Every schematic in the folder and its sub-folders (paths with /). */
    static List<String> files() {
        List<String> out = new ArrayList<>();
        Path root = folder();
        try (Stream<Path> s = Files.walk(root, 5)) {
            s.filter(p -> supported(p.getFileName().toString()) && Files.isRegularFile(p)).limit(2000)
                .forEach(p -> out.add(root.relativize(p).toString().replace('\\', '/')));
        } catch (Throwable ignored) {
            // empty list
        }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    /** Reads a file on its own thread; {@code done} gets the blocks or an error text, on the game thread. */
    static void read(String file, BiConsumer<Data, String> done) {
        loading = file;
        Thread t = new Thread(() -> {
            Data d = null;
            String err = null;
            try {
                Path p = folder().resolve(file).normalize();
                if (!p.startsWith(folder())) throw new IllegalStateException("outside the schematics folder");
                d = parse(p);
            } catch (OutOfMemoryError e) {
                err = "too big for the memory Minecraft has";
            } catch (Throwable e) {
                err = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            }
            final Data fd = d;
            final String fe = err;
            class_310.method_1551().execute(() -> {
                if (loading.equals(file)) loading = "";
                done.accept(fd, fe);
            });
        }, "Hook schematic reader");
        t.setDaemon(true);
        t.start();
    }

    private static Path saveFile() {
        return class_310.method_1551().field_1697.toPath().resolve("config").resolve("hook-schematic-placements.txt");
    }

    /** Called every tick: brings back the schematic that was placed in this world. */
    static void worldTick(String key) {
        if (key.equals(worldKey)) return;
        worldKey = key;
        current = null;
        try {
            if (!Files.exists(saveFile())) return;
            for (String line : Files.readAllLines(saveFile())) {
                String[] p = line.split("\t");
                if (p.length != 8 || !p[0].equals(key)) continue;
                int[] v = new int[6];
                for (int i = 0; i < 6; i++) v[i] = Integer.parseInt(p[2 + i]);
                read(p[1], (d, err) -> {
                    if (d != null && key.equals(worldKey) && current == null) current = at(d, p[1], v[0], v[1], v[2], v[3] & 3, Math.floorMod(v[4], 3), v[5]);
                });
                return;
            }
        } catch (Throwable ignored) {
            // nothing to bring back
        }
    }

    private static void save() {
        if (worldKey.isEmpty()) return;
        try {
            List<String> keep = new ArrayList<>();
            if (Files.exists(saveFile())) for (String line : Files.readAllLines(saveFile())) if (!line.startsWith(worldKey + "\t")) keep.add(line);
            SbSchematic s = current;
            if (s != null) keep.add(worldKey + "\t" + s.file + "\t" + s.x + "\t" + s.y + "\t" + s.z + "\t" + s.rot + "\t" + s.mirror + "\t" + s.layers);
            Files.createDirectories(saveFile().getParent());
            Files.write(saveFile(), keep);
        } catch (Throwable ignored) {
            // only the position is forgotten
        }
    }

    // ------------------------------------------------------------------ reading files

    static Data parse(Path p) throws Exception {
        class_2487 root;
        try (InputStream in = new BufferedInputStream(Files.newInputStream(p))) {
            root = class_2507.method_10629(in, class_2505.method_53899(1L << 30));
        }
        String file = p.getFileName().toString(), name = file.substring(0, file.lastIndexOf('.'));
        String lower = file.toLowerCase(Locale.ROOT);
        Data d = lower.endsWith(".litematic") ? litematic(root, name) : lower.endsWith(".schem") ? sponge(root, name) : structure(root, name);
        if (d.blocks == 0) throw new IllegalStateException("there are no blocks in it");
        return d;
    }

    private static int cells(long sx, long sy, long sz) {
        if (sx <= 0 || sy <= 0 || sz <= 0) throw new IllegalStateException("it has no size");
        if (sx > MAX_CELLS || sy > MAX_CELLS || sz > MAX_CELLS || sx * sy > MAX_CELLS || sx * sy * sz > MAX_CELLS) throw new IllegalStateException("too big (" + sx + " x " + sy + " x " + sz + ")");
        return (int) (sx * sy * sz);
    }

    /** Collects the block states of one file; number 0 is always air. */
    private static final class Palette {
        final List<class_2680> states = new ArrayList<>(List.of(AIR));
        final Map<class_2680, Integer> index = new HashMap<>(Map.of(AIR, 0));
        final int from;
        int unknown;

        Palette(int from) {
            this.from = from;
        }

        int add(class_2487 tag) {
            class_2680 st = AIR;
            String id = tag.method_68564("Name", "minecraft:air");
            try {
                class_2520 t = tag;
                int now = class_155.method_16673().comp_4026().comp_4038();
                if (this.from > 0 && this.from < now) // blocks that were renamed since the file was made
                    t = class_3551.method_15450().update(class_1208.field_5720, new Dynamic<>(class_2509.field_11560, t), this.from, now).getValue();
                st = class_2512.method_10681(class_7923.field_41175, (class_2487) t);
            } catch (Throwable ignored) {
                // counted as unknown below
            }
            if (st.method_26204() == class_2246.field_10369) st = AIR; // structure void: "don't care"
            if (st.method_26215() && !id.endsWith("air") && !id.endsWith("structure_void")) this.unknown++;
            if (st.method_26215()) return 0;
            Integer i = this.index.get(st);
            if (i == null) {
                if (this.states.size() >= 65535) return 0;
                this.index.put(st, i = this.states.size());
                this.states.add(st);
            }
            return i;
        }

        /** "minecraft:oak_stairs[facing=east,half=top]" */
        int add(String s) {
            class_2487 t = new class_2487();
            int b = s.indexOf('[');
            t.method_10582("Name", b < 0 ? s : s.substring(0, b));
            if (b >= 0 && s.endsWith("]")) {
                class_2487 props = new class_2487();
                for (String kv : s.substring(b + 1, s.length() - 1).split(",")) {
                    int e = kv.indexOf('=');
                    if (e > 0) props.method_10582(kv.substring(0, e).trim(), kv.substring(e + 1).trim());
                }
                t.method_10566("Properties", props);
            }
            return this.add(t);
        }

        class_2680[] array() {
            return this.states.toArray(new class_2680[0]);
        }
    }

    private static Data litematic(class_2487 root, String name) {
        class_2487 regions = root.method_68568("Regions");
        int[] lo = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, hi = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        List<int[]> boxes = new ArrayList<>();
        List<class_2487> tags = new ArrayList<>();
        for (String k : regions.method_10541()) {
            class_2487 r = regions.method_68568(k), pos = r.method_68568("Position"), size = r.method_68568("Size");
            int[] b = new int[6];
            String[] ax = {"x", "y", "z"};
            for (int i = 0; i < 3; i++) {
                int at = pos.method_68083(ax[i], 0), len = size.method_68083(ax[i], 0);
                b[i] = len < 0 ? at + len + 1 : at;
                b[3 + i] = Math.abs(len);
                lo[i] = Math.min(lo[i], b[i]);
                hi[i] = Math.max(hi[i], b[i] + b[3 + i]);
            }
            boxes.add(b);
            tags.add(r);
        }
        if (boxes.isEmpty()) throw new IllegalStateException("there are no regions in it");
        int sx = hi[0] - lo[0], sy = hi[1] - lo[1], sz = hi[2] - lo[2];
        char[] cells = new char[cells((long) hi[0] - lo[0], (long) hi[1] - lo[1], (long) hi[2] - lo[2])];
        Palette pal = new Palette(root.method_68083("MinecraftDataVersion", 0));
        for (int n = 0; n < boxes.size(); n++) {
            int[] b = boxes.get(n);
            class_2499 list = tags.get(n).method_68569("BlockStatePalette");
            int[] map = new int[list.size()];
            for (int i = 0; i < map.length; i++) map[i] = pal.add(list.method_68582(i));
            long[] bits = tags.get(n).method_10565("BlockStates").orElse(new long[0]);
            int width = Math.max(2, 32 - Integer.numberOfLeadingZeros(Math.max(1, map.length - 1)));
            long mask = (1L << width) - 1, at = 0;
            for (int y = 0; y < b[4]; y++) for (int z = 0; z < b[5]; z++) for (int x = 0; x < b[3]; x++, at += width) {
                int word = (int) (at >>> 6), shift = (int) (at & 63);
                if (word >= bits.length) break;
                long v = bits[word] >>> shift;
                if (shift + width > 64 && word + 1 < bits.length) v |= bits[word + 1] << (64 - shift);
                int i = (int) (v & mask), id = i < map.length ? map[i] : 0;
                if (id != 0) cells[((b[1] - lo[1] + y) * sz + b[2] - lo[2] + z) * sx + b[0] - lo[0] + x] = (char) id;
            }
        }
        return new Data(name, sx, sy, sz, cells, pal.array(), pal.unknown);
    }

    private static Data sponge(class_2487 root, String name) {
        class_2487 r = root.method_10545("Schematic") ? root.method_68568("Schematic") : root;
        int sx = r.method_68565("Width", (short) 0) & 0xFFFF, sy = r.method_68565("Height", (short) 0) & 0xFFFF, sz = r.method_68565("Length", (short) 0) & 0xFFFF;
        char[] cells = new char[cells(sx, sy, sz)];
        class_2487 blocks = r.method_10545("Blocks") ? r.method_68568("Blocks") : r;
        class_2487 names = blocks.method_68568("Palette");
        byte[] raw = blocks.method_10547(blocks.method_10545("Data") ? "Data" : "BlockData").orElse(new byte[0]);
        Palette pal = new Palette(r.method_68083("DataVersion", 0));
        Map<Integer, Integer> map = new HashMap<>();
        for (String k : names.method_10541()) map.put(names.method_68083(k, 0), pal.add(k));
        int i = 0;
        for (int c = 0; c < cells.length && i < raw.length; c++) {
            int v = 0, shift = 0;
            while (i < raw.length) {
                byte b = raw[i++];
                v |= (b & 127) << shift;
                if (b >= 0 || (shift += 7) > 28) break;
            }
            cells[c] = (char) (int) map.getOrDefault(v, 0);
        }
        return new Data(name, sx, sy, sz, cells, pal.array(), pal.unknown);
    }

    private static Data structure(class_2487 root, String name) {
        class_2499 size = root.method_68569("size"), blocks = root.method_68569("blocks");
        int sx = size.method_68576(0, 0), sy = size.method_68576(1, 0), sz = size.method_68576(2, 0);
        char[] cells = new char[cells(sx, sy, sz)];
        class_2499 list = root.method_10545("palettes") ? root.method_68569("palettes").method_68588(0) : root.method_68569("palette");
        Palette pal = new Palette(root.method_68083("DataVersion", 0));
        int[] map = new int[list.size()];
        for (int i = 0; i < map.length; i++) map[i] = pal.add(list.method_68582(i));
        for (int i = 0; i < blocks.size(); i++) {
            class_2487 b = blocks.method_68582(i);
            class_2499 p = b.method_68569("pos");
            int x = p.method_68576(0, -1), y = p.method_68576(1, -1), z = p.method_68576(2, -1), s = b.method_68083("state", -1);
            if (x < 0 || y < 0 || z < 0 || x >= sx || y >= sy || z >= sz || s < 0 || s >= map.length) continue;
            cells[(y * sz + z) * sx + x] = (char) map[s];
        }
        return new Data(name, sx, sy, sz, cells, pal.array(), pal.unknown);
    }

    // ------------------------------------------------------------------ materials

    /** Adds what {@code n} blocks of this state need (two slabs for a double one, several candles...). */
    static void addItems(Map<class_1792, Integer> m, class_2680 st, int n) {
        if (n <= 0 || st.method_26215() || SbWorld.secondaryPart(st)) return;
        class_1792 it = SchematicBuilderModule.itemFor(st);
        if (!(it instanceof class_1747)) return;
        int per = SbFix.firstSteps(st).length;
        for (class_2769<?> p : st.method_28501()) {
            String k = p.method_11899();
            if (k.equals("candles") || k.equals("pickles") || k.equals("eggs") || k.equals("flower_amount") || k.equals("layers") || k.equals("segment_amount"))
                if (st.method_11654(p) instanceof Integer i) per = i;
        }
        m.merge(it, per * n, Integer::sum);
    }

    // ------------------------------------------------------------------ block view (world coordinates)

    @Override
    public class_2680 method_8320(class_2338 p) {
        return this.data.at(p.method_10263() - this.x, p.method_10264() - this.y, p.method_10260() - this.z);
    }

    @Override
    public class_3610 method_8316(class_2338 p) {
        return this.method_8320(p).method_26227();
    }

    @Override
    public class_2586 method_8321(class_2338 p) {
        return null;
    }

    @Override
    public int method_31605() {
        return 4096;
    }

    @Override
    public int method_31607() {
        return -2048;
    }

    @Override
    public float method_24852(class_2350 d, boolean shaded) {
        if (!shaded) return 1.0f;
        return d == class_2350.field_11036 ? 1.0f : d == class_2350.field_11033 ? 0.5f : d.method_10148() != 0 ? 0.6f : 0.8f;
    }

    @Override
    public class_3568 method_22336() {
        return class_3568.field_52658;
    }

    @Override
    public int method_8314(class_1944 type, class_2338 p) {
        return 15;
    }

    @Override
    public int method_22335(class_2338 p, int dark) {
        return 15;
    }

    @Override
    public boolean method_8311(class_2338 p) {
        return true;
    }

    @Override
    public int method_23752(class_2338 p, class_6539 resolver) {
        return this.biome == null ? 0xFF79C05A : resolver.getColor(this.biome, p.method_10263(), p.method_10260());
    }
}
