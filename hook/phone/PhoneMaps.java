package hook.phone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import net.minecraft.class_2338;
import net.minecraft.class_2812;
import net.minecraft.class_2818;
import net.minecraft.class_2902;
import net.minecraft.class_310;
import net.minecraft.class_3620;
import net.minecraft.class_638;

/**
 * The Maps app's data. While Maps is installed, the surface around the player is drawn into map tiles: one colour per
 * block column (the top block's map colour, shaded by height like a paper map), nothing else, so it is light on
 * memory, disk and frame time. Tiles are 256 x 256 blocks, kept per server and dimension under config/hook/maps, and
 * a few chunks are looked at per tick. Waypoints live in config/hook/maps/waypoints.json.
 */
final class PhoneMaps {
    private PhoneMaps() {
    }

    static final int TILE = 256;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Hook Maps save");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    // ------------------------------------------------------------------ waypoints

    static final class Waypoint {
        String id = UUID.randomUUID().toString();
        String name = "Waypoint";
        String server = "", serverName = "", dim = "minecraft:overworld";
        int x, y, z;
        int color = 0xFFFF453A;
        long at = System.currentTimeMillis();
    }

    static final int[] COLORS = {0xFFFF453A, 0xFFFF9F0A, 0xFFFFD60A, 0xFF34C759, 0xFF2FD3C7, 0xFF0A84FF, 0xFFBF5AF2, 0xFFFFFFFF};

    private static List<Waypoint> waypoints;

    static Path dir() {
        return Path.of("config", "hook", "maps");
    }

    /** The Maps app was deleted: its files are gone, forget what was loaded. */
    static synchronized void forget() {
        waypoints = null;
    }

    static synchronized List<Waypoint> waypoints() {
        if (waypoints == null) {
            waypoints = new ArrayList<>();
            try {
                Path f = dir().resolve("waypoints.json");
                if (Files.exists(f)) {
                    List<Waypoint> l = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), new TypeToken<List<Waypoint>>() {}.getType());
                    if (l != null) for (Waypoint w : l) if (w != null && w.id != null) waypoints.add(w);
                }
            } catch (Exception ignored) {
            }
        }
        return waypoints;
    }

    static synchronized void saveWaypoints() {
        String json = GSON.toJson(new ArrayList<>(waypoints()));
        IO.execute(() -> {
            try {
                Files.createDirectories(dir());
                Path tmp = dir().resolve("waypoints.json.tmp");
                Files.writeString(tmp, json, StandardCharsets.UTF_8);
                Files.move(tmp, dir().resolve("waypoints.json"), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (Exception ignored) {
            }
        });
    }

    static synchronized Waypoint add(String name, String server, String serverName, String dim, int x, int y, int z, int color) {
        Waypoint w = new Waypoint();
        w.name = name;
        w.server = server;
        w.serverName = serverName;
        w.dim = dim;
        w.x = x;
        w.y = y;
        w.z = z;
        w.color = color;
        waypoints().add(w);
        saveWaypoints();
        return w;
    }

    static synchronized void remove(Waypoint w) {
        waypoints().remove(w);
        saveWaypoints();
    }

    /** A waypoint as it travels in a message. */
    static JsonObject toJson(Waypoint w) {
        JsonObject o = new JsonObject();
        o.addProperty("n", w.name);
        o.addProperty("s", w.server);
        o.addProperty("sn", w.serverName);
        o.addProperty("d", w.dim);
        o.addProperty("x", w.x);
        o.addProperty("y", w.y);
        o.addProperty("z", w.z);
        o.addProperty("c", w.color);
        return o;
    }

    static Waypoint fromJson(String json) {
        try {
            JsonObject o = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
            Waypoint w = new Waypoint();
            w.name = clip(o.get("n").getAsString(), 32);
            w.server = clip(o.has("s") ? o.get("s").getAsString() : "", 120);
            w.serverName = clip(o.has("sn") ? o.get("sn").getAsString() : w.server, 60);
            w.dim = clip(o.has("d") ? o.get("d").getAsString() : "minecraft:overworld", 80);
            w.x = o.get("x").getAsInt();
            w.y = o.has("y") ? o.get("y").getAsInt() : 64;
            w.z = o.get("z").getAsInt();
            w.color = o.has("c") ? (o.get("c").getAsInt() | 0xFF000000) : COLORS[0];
            return w;
        } catch (Exception e) {
            return null;
        }
    }

    private static String clip(String s, int max) {
        s = s.replaceAll("[\\u0000-\\u001f\\u007f]", "");
        return s.length() > max ? s.substring(0, max) : s;
    }

    /** True if this shared waypoint is already in the list (same server, dimension and spot). */
    static synchronized boolean has(Waypoint s) {
        for (Waypoint w : waypoints()) if (w.server.equals(s.server) && w.dim.equals(s.dim) && w.x == s.x && w.z == s.z && w.y == s.y) return true;
        return false;
    }

    static synchronized void addShared(Waypoint s) {
        if (has(s)) return;
        s.id = UUID.randomUUID().toString();
        s.at = System.currentTimeMillis();
        waypoints().add(s);
        saveWaypoints();
    }

    // ------------------------------------------------------------------ servers

    static final class Server {
        String key, name;
        long seen;
    }

    private static Map<String, Server> servers;

    static synchronized Map<String, Server> servers() {
        if (servers == null) {
            servers = new LinkedHashMap<>();
            try {
                Path f = dir().resolve("servers.json");
                if (Files.exists(f)) {
                    List<Server> l = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), new TypeToken<List<Server>>() {}.getType());
                    if (l != null) for (Server s : l) if (s != null && s.key != null) servers.put(s.key, s);
                }
            } catch (Exception ignored) {
            }
        }
        return servers;
    }

    private static synchronized void saveServers() {
        String json = GSON.toJson(new ArrayList<>(servers().values()));
        IO.execute(() -> {
            try {
                Files.createDirectories(dir());
                Files.writeString(dir().resolve("servers.json"), json, StandardCharsets.UTF_8);
            } catch (Exception ignored) {
            }
        });
    }

    /** The server (or single-player world) being played right now, or null. */
    static String currentKey() {
        class_310 mc = class_310.method_1551();
        if (mc.field_1687 == null) return null;
        try {
            var entry = mc.method_1558();
            if (entry != null && entry.field_3761 != null && !entry.field_3761.isBlank()) return "mp_" + safe(entry.field_3761.toLowerCase(Locale.ROOT));
            if (mc.method_1542() && mc.method_1576() != null) return "sp_" + safe(mc.method_1576().method_27728().method_150());
        } catch (Throwable ignored) {
        }
        return "unknown";
    }

    static String currentName() {
        class_310 mc = class_310.method_1551();
        try {
            var entry = mc.method_1558();
            if (entry != null) return entry.field_3752 != null && !entry.field_3752.isBlank() ? entry.field_3752 : entry.field_3761;
            if (mc.method_1542() && mc.method_1576() != null) return mc.method_1576().method_27728().method_150();
        } catch (Throwable ignored) {
        }
        return "This world";
    }

    static String currentDim() {
        class_638 w = class_310.method_1551().field_1687;
        if (w == null) return "minecraft:overworld";
        try {
            return w.method_27983().method_29177().toString();
        } catch (Throwable t) {
            return "minecraft:overworld";
        }
    }

    static String safe(String s) {
        String r = s.replaceAll("[^a-zA-Z0-9._-]", "_");
        return r.length() > 80 ? r.substring(0, 80) : r;
    }

    static String dimName(String dim) {
        return switch (dim) {
            case "minecraft:overworld" -> "Overworld";
            case "minecraft:the_nether" -> "Nether";
            case "minecraft:the_end" -> "The End";
            default -> {
                String d = dim.contains(":") ? dim.substring(dim.indexOf(':') + 1) : dim;
                d = d.replace('_', ' ');
                yield d.isEmpty() ? dim : Character.toUpperCase(d.charAt(0)) + d.substring(1);
            }
        };
    }

    /** Dimensions with map data for a server (the current one always counts). */
    static List<String> dims(String server) {
        List<String> out = new ArrayList<>();
        try (var st = Files.list(dir().resolve(server))) {
            st.filter(Files::isDirectory).forEach(p -> out.add(p.getFileName().toString().replaceFirst("_", ":")));
        } catch (Exception ignored) {
        }
        return out;
    }

    // ------------------------------------------------------------------ tiles

    static final class Tile {
        final String server, dim;
        final int tx, tz;
        final int[] px = new int[TILE * TILE]; // ARGB, 0 = not explored
        volatile boolean dirty, changed;
        long changedAt, uploadedAt, usedAt;
        PhoneGfx.Tex tex;

        Tile(String server, String dim, int tx, int tz) {
            this.server = server;
            this.dim = dim;
            this.tx = tx;
            this.tz = tz;
        }

        Path file() {
            return dir().resolve(this.server).resolve(this.dim.replaceFirst(":", "_")).resolve(this.tx + "_" + this.tz + ".png");
        }
    }

    private static final Map<String, Tile> TILES = new HashMap<>();
    private static final Map<String, Boolean> MISSING = new HashMap<>();

    private static String tkey(String server, String dim, int tx, int tz) {
        return server + "|" + dim + "|" + tx + "|" + tz;
    }

    /** A tile, loaded from disk if needed. create=false returns null where nothing was explored. */
    static synchronized Tile tile(String server, String dim, int tx, int tz, boolean create) {
        String k = tkey(server, dim, tx, tz);
        Tile t = TILES.get(k);
        if (t == null && (create || !MISSING.containsKey(k))) {
            Tile n = new Tile(server, dim, tx, tz);
            Path f = n.file();
            boolean loaded = false;
            if (Files.exists(f)) {
                try {
                    BufferedImage img = ImageIO.read(f.toFile());
                    if (img != null && img.getWidth() == TILE && img.getHeight() == TILE) {
                        img.getRGB(0, 0, TILE, TILE, n.px, 0, TILE);
                        loaded = true;
                    }
                } catch (Exception ignored) {
                }
            }
            if (loaded || create) {
                n.changed = true;
                TILES.put(k, n);
                MISSING.remove(k);
                t = n;
            } else {
                MISSING.put(k, Boolean.TRUE);
            }
        }
        if (t != null) t.usedAt = System.currentTimeMillis();
        return t;
    }

    static synchronized Tile cached(String server, String dim, int tx, int tz) {
        Tile t = TILES.get(tkey(server, dim, tx, tz));
        if (t != null) t.usedAt = System.currentTimeMillis();
        return t;
    }

    static synchronized boolean knownEmpty(String server, String dim, int tx, int tz) {
        return MISSING.containsKey(tkey(server, dim, tx, tz));
    }

    /** The texture of a tile (re-uploaded at most twice a second while it is being drawn into). */
    static PhoneGfx.Tex texture(Tile t, int[] budget) {
        long now = System.currentTimeMillis();
        if (t.changed && (t.tex == null || now - t.uploadedAt > 500L) && budget[0] > 0) {
            budget[0]--;
            t.changed = false;
            t.uploadedAt = now;
            BufferedImage img = new BufferedImage(TILE, TILE, BufferedImage.TYPE_INT_ARGB);
            synchronized (t) {
                img.setRGB(0, 0, TILE, TILE, t.px, 0, TILE);
            }
            if (t.tex != null) class_310.method_1551().method_1531().method_4615(t.tex.id());
            t.tex = PhoneGfx.upload("maps/" + safe(t.server).toLowerCase(Locale.ROOT) + "_" + System.nanoTime(), img);
        }
        return t.tex;
    }

    // ------------------------------------------------------------------ scanning (client thread)

    private static final class_2338.class_2339 POS = new class_2338.class_2339();
    private static int spiral, lastCx = Integer.MIN_VALUE, lastCz;
    private static String lastServer, lastDim;
    private static long lastSave;
    private static int[] SPIRAL;
    private static boolean scanFailed;

    static synchronized String debug() {
        int px = 0;
        for (Tile t : TILES.values()) for (int v : t.px) if (v != 0) px++;
        return "tiles=" + TILES.size() + " px=" + px + " missing=" + MISSING.size() + " spiral=" + spiral;
    }

    private static int[] spiral(int r) {
        List<int[]> l = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) if (dx * dx + dz * dz <= r * r) l.add(new int[]{dx, dz});
        l.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));
        int[] out = new int[l.size() * 2];
        for (int i = 0; i < l.size(); i++) {
            out[i * 2] = l.get(i)[0];
            out[i * 2 + 1] = l.get(i)[1];
        }
        return out;
    }

    /** Every client tick while Maps is installed: a few chunks around the player go into the map. */
    static void tick() {
        class_310 mc = class_310.method_1551();
        class_638 world = mc.field_1687;
        if (world == null || mc.field_1724 == null) {
            if (lastServer != null) {
                saveAll();
                lastServer = null;
            }
            return;
        }
        String server = currentKey(), dim = currentDim();
        if (!server.equals(lastServer) || !dim.equals(lastDim)) {
            saveAll();
            lastServer = server;
            lastDim = dim;
            spiral = 0;
            synchronized (PhoneMaps.class) {
                Server s = servers().computeIfAbsent(server, k -> new Server());
                s.key = server;
                s.name = currentName();
                s.seen = System.currentTimeMillis();
                saveServers();
            }
        }
        if (SPIRAL == null) SPIRAL = spiral(10);
        int cx = mc.field_1724.method_31477() >> 4, cz = mc.field_1724.method_31479() >> 4;
        // moved to another chunk: start again from the player outwards
        if (lastCx == Integer.MIN_VALUE || Math.abs((long) cx - lastCx) + Math.abs((long) cz - lastCz) >= 2) {
            lastCx = cx;
            lastCz = cz;
            spiral = 0;
        }
        for (int n = 0; n < 3; n++) {
            int i = spiral % (SPIRAL.length / 2);
            spiral++;
            try {
                scanChunk(world, server, dim, lastCx + SPIRAL[i * 2], lastCz + SPIRAL[i * 2 + 1]);
            } catch (Throwable t) {
                if (!scanFailed) {
                    scanFailed = true;
                    System.out.println("[Hook Maps] scan failed: " + t);
                    t.printStackTrace(System.out);
                }
            }
        }
        long now = System.currentTimeMillis();
        if (now - lastSave > 20_000L) {
            lastSave = now;
            saveAll();
            unloadIdle(now);
        }
    }

    private static void scanChunk(class_638 world, String server, String dim, int cx, int cz) {
        if (!world.method_8393(cx, cz)) return;
        class_2818 chunk = world.method_8497(cx, cz);
        if (chunk == null || chunk instanceof class_2812) return;
        int bx = cx << 4, bz = cz << 4;
        int tx = Math.floorDiv(bx, TILE), tz = Math.floorDiv(bz, TILE);
        Tile t = tile(server, dim, tx, tz, true);
        int ox = bx - tx * TILE, oz = bz - tz * TILE;
        int bottom = world.method_31607();
        boolean nether = dim.equals("minecraft:the_nether");
        boolean any = false;
        synchronized (t) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    int x = bx + lx, z = bz + lz;
                    int top = nether ? netherTop(world, x, z, bottom) : chunk.method_12005(class_2902.class_2903.field_13202, lx, lz);
                    int c = colour(world, x, top, z, bottom);
                    if (c == 0) continue;
                    // shade by the height of the block to the north, like a paper map
                    int north = nether ? top : world.method_8624(class_2902.class_2903.field_13202, x, z - 1);
                    float k = top > north ? 1.0f : top < north ? 0.71f : 0.86f;
                    int argb = 0xFF000000 | shade(c, k);
                    int i = (oz + lz) * TILE + ox + lx;
                    if (t.px[i] != argb) {
                        t.px[i] = argb;
                        any = true;
                    }
                }
            }
        }
        if (any) {
            t.dirty = true;
            t.changed = true;
            t.changedAt = System.currentTimeMillis();
        }
    }

    /** The Nether has a roof: the map shows the first open floor below the player's height instead. */
    private static int netherTop(class_638 world, int x, int z, int bottom) {
        class_310 mc = class_310.method_1551();
        int start = Math.min(120, mc.field_1724 == null ? 100 : mc.field_1724.method_31478() + 2);
        boolean air = false;
        for (int y = start; y > bottom; y--) {
            POS.method_10103(x, y, z);
            boolean a = world.method_8320(POS).method_26215();
            if (!a && air) return y + 1;
            air = a;
        }
        return bottom;
    }

    /** Map colour (RGB) of the column whose surface heightmap value is top, 0 if there is nothing to draw. */
    private static int colour(class_638 world, int x, int top, int z, int bottom) {
        int y = top - 1;
        int water = 0;
        for (int i = 0; i < 64 && y >= bottom; i++, y--) {
            POS.method_10103(x, y, z);
            var st = world.method_8320(POS);
            class_3620 mc = st.method_26205(world, POS);
            if (mc == null || mc.field_16021 == 0) continue; // clear (air, glass...)
            if (mc == class_3620.field_16019) { // water: deeper looks darker, like on a map
                water++;
                if (water < 10) continue;
                return shade(mc.field_16011, 0.7f);
            }
            if (water > 0) {
                int wc = class_3620.field_16019.field_16011;
                float k = water <= 2 ? 1.0f : water <= 5 ? 0.88f : 0.78f;
                return mix(shade(wc, k), mc.field_16011, 0.18f);
            }
            return mc.field_16011;
        }
        return water > 0 ? shade(class_3620.field_16019.field_16011, 0.7f) : 0;
    }

    private static int shade(int rgb, float k) {
        int r = Math.min(255, Math.round(((rgb >> 16) & 255) * k)), g = Math.min(255, Math.round(((rgb >> 8) & 255) * k)), b = Math.min(255, Math.round((rgb & 255) * k));
        return (r << 16) | (g << 8) | b;
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** Writes changed tiles to disk in the background. */
    static void saveAll() {
        saveAll(false);
    }

    static synchronized void saveAll(boolean now) {
        for (Tile t : TILES.values()) {
            if (!t.dirty) continue;
            t.dirty = false;
            int[] copy;
            synchronized (t) {
                copy = t.px.clone();
            }
            Path f = t.file();
            Runnable job = () -> {
                try {
                    Files.createDirectories(f.getParent());
                    BufferedImage img = new BufferedImage(TILE, TILE, BufferedImage.TYPE_INT_ARGB);
                    img.setRGB(0, 0, TILE, TILE, copy, 0, TILE);
                    Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
                    ImageIO.write(img, "png", tmp.toFile());
                    Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception ignored) {
                }
            };
            if (now) job.run();
            else IO.execute(job);
        }
    }

    /** Tiles nobody looked at or drew into for a while leave memory (and their textures the GPU). */
    private static synchronized void unloadIdle(long now) {
        Iterator<Map.Entry<String, Tile>> it = TILES.entrySet().iterator();
        while (it.hasNext()) {
            Tile t = it.next().getValue();
            if (t.dirty || now - Math.max(t.usedAt, t.changedAt) < 90_000L) continue;
            if (t.tex != null) {
                PhoneGfx.Tex tex = t.tex;
                class_310.method_1551().execute(() -> class_310.method_1551().method_1531().method_4615(tex.id()));
            }
            it.remove();
        }
        MISSING.clear();
    }

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> saveAll(true), "Hook Maps final save"));
    }
}
