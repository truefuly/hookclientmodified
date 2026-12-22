package hook.manager;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The files of the 3D characters. They are not in the mod: at launch everything that is missing is fetched from the
 * HookVisuals repository on GitHub in the background and then stays on this PC (one folder for all game profiles).
 * A file is only used when its SHA-256 matches the one below, so a changed or broken download is never loaded.
 *
 * They lie in an older commit of the repository, so they cost the mod no space. New or changed character: commit the file, then change the line here.
 */
public final class CharacterStore {
    private static final String BASE = "https://raw.githubusercontent.com/truefuly/hookclientmodified/80a856d2c50a928d44428519fdc34935317d272f/assets/hook/characters/";
    private static final java.net.http.HttpClient WEB = java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    private record Entry(String id, String hash, long size) {
        Path file() {
            return folder().resolve(id + "-" + hash.substring(0, 12) + ".anc");
        }
    }

    private static final Entry[] ENTRIES = {
        new Entry("batman", "194837c062f72f60f0ba244fdf9960cdb71af7a82886bde5be18a0a580df8dc1", 2100716L),
        new Entry("bonnie", "d6c4827348c4b353c837179fd17623a0db5db7ff2b28fba3f79df5f7371d1cdb", 1942905L),
        new Entry("breckie_hill", "ff8d60a492f85ac536c59b453a5d4a59b77941a1bc25e306e345055f7dbcae16", 2725052L),
        new Entry("charlie_kirk", "4ea2314528a96f05703cfe1c4e3ab4d06ef00b0a81db92088d2cb126e029ea70", 1852616L),
        new Entry("dancing_banana", "84bb2ccc07e4c1b55109a1c9585803ae2eff4dc88e6cc948b3568ea8ecbae0db", 1793261L),
        new Entry("ghost_azrael", "7c3d07b348ecb6e915ff36a23b4c890c73556133e7a82945941542c324a36720", 2751478L),
        new Entry("juri_han", "0be11d7c2ad3b21b028fe3ece41b7ddb0cf226e98f6cb0ec562e5f6a144ad0a5", 2547125L),
        new Entry("neighbor", "95af2536feccb53296601965942b01a7cb582e468c13411f92819ce0bcda7647", 5038471L),
        new Entry("rico", "6d4cc1e18bb520ae25117634ec55318aab5bfa774c789b051626ece950d122d5", 395014L),
        new Entry("six_seven", "21aa0d68797080c198d555b67ee0f32244d6901102509ee6e252c22da044c492", 298240L),
        new Entry("six_seven_kid", "a3a4730ad48482ecf9f2a46f075167c515fc26a232c84de63bfaaae337f97e58", 3597974L),
        new Entry("skibidi_toilet", "585806ec5c9d0f09c5f10222cef152cb210e1e9d9d3767a5a7e43a537a792a2f", 1529684L),
        new Entry("spongebob", "de3249ae4298e787668ba120e8fbf3f0dea7f3e2fcee527affc9a903cd70cf29", 1180964L),
        new Entry("tung_sahur", "a22e4fc2c3df4510ac1547949211b65f2c353bdf6f883cb0f04cb20beb389b8f", 1622475L),
        new Entry("verity", "5aa14181964f00736bab1b25b128d7527901df0e7bfe6399d79ed82ade75bf56", 3298390L)
    };
    private static final Map<String, Entry> BY_ID = new LinkedHashMap<>();

    static {
        for (Entry e : ENTRIES) BY_ID.put(e.id, e);
    }

    private static final Set<String> READY = ConcurrentHashMap.newKeySet();
    /** The character somebody waits for right now: fetched before all others. */
    private static volatile String wanted;
    private static volatile String loading;
    private static volatile float progress;
    private static volatile boolean offline;
    private static Thread thread;

    private CharacterStore() {
    }

    /** Shared by all profiles on this PC. */
    public static Path folder() {
        String test = System.getProperty("hook.characterFolder"), local = System.getenv("LOCALAPPDATA");
        if (test != null) return Path.of(test);
        return local != null && !local.isBlank() ? Path.of(local, "HookVisuals", "characters") : FabricLoader.getInstance().getConfigDir().resolve("hook").resolve("character-files");
    }

    /** True when this character can be opened now. Characters that are not on the server (own models) always can. */
    public static boolean ready(String id) {
        if (READY.contains(id) || !BY_ID.containsKey(id)) return true;
        if (!id.equals(wanted)) {
            wanted = id;
            synchronized (CharacterStore.class) {
                CharacterStore.class.notifyAll();
            }
        }
        start();
        return false;
    }

    /** What to show while it is not there yet. */
    public static String status(String id) {
        if (id.equals(loading)) return "Downloading " + Math.round(progress * 100f) + "%";
        return offline ? "Waiting for the internet connection" : "Waiting for download";
    }

    public static InputStream open(String id) throws IOException {
        Entry e = BY_ID.get(id);
        if (e == null) throw new IOException("unknown character " + id);
        return Files.newInputStream(e.file());
    }

    public static synchronized void start() {
        if (thread != null) return;
        thread = new Thread(CharacterStore::run, "Hook Characters");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    private static void run() {
        for (Entry e : ENTRIES) if (good(e)) READY.add(e.id);
        long wait = 20_000L;
        while (READY.size() < ENTRIES.length) {
            Entry e = next();
            long began = System.currentTimeMillis();
            try {
                fetch(e);
                READY.add(e.id);
                offline = false;
                wait = 20_000L;
            } catch (InterruptedException stop) {
                return;
            } catch (Throwable t) {
                offline = true;
                System.err.println("Hook: 3D character " + e.id + " not downloaded yet: " + t);
            } finally {
                loading = null;
            }
            if (offline) {
                // wait longer every time; somebody picking a character wakes it up
                try {
                    synchronized (CharacterStore.class) {
                        CharacterStore.class.wait(wait);
                    }
                    Thread.sleep(Math.max(2000L, began + 15_000L - System.currentTimeMillis()));
                } catch (InterruptedException stop) {
                    return;
                }
                wait = Math.min(wait * 2, 600_000L);
            }
        }
    }

    private static Entry next() {
        Entry w = wanted == null ? null : BY_ID.get(wanted);
        if (w != null && !READY.contains(w.id)) return w;
        for (Entry e : ENTRIES) if (!READY.contains(e.id)) return e;
        throw new IllegalStateException();
    }

    private static boolean good(Entry e) {
        try {
            Path f = e.file();
            if (!Files.isRegularFile(f) || Files.size(f) != e.size) return false;
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[65536];
            try (InputStream in = Files.newInputStream(f)) {
                for (int n; (n = in.read(buf)) > 0; ) sha.update(buf, 0, n);
            }
            return HexFormat.of().formatHex(sha.digest()).equals(e.hash);
        } catch (Exception broken) {
            return false;
        }
    }

    private static void fetch(Entry e) throws Exception {
        loading = e.id;
        progress = 0f;
        Files.createDirectories(folder());
        // own name per game, so two games starting together do not write into the same file
        Path part = folder().resolve(e.id + "-" + ProcessHandle.current().pid() + ".part");
        try {
            HttpResponse<InputStream> r = WEB.send(HttpRequest.newBuilder(URI.create(BASE + (e.id.equals("tung_sahur") ? "tung_tung_sahur" : e.id) + ".anc")).timeout(Duration.ofSeconds(20)).GET().build(), HttpResponse.BodyHandlers.ofInputStream());
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            long got = 0;
            try (InputStream in = r.body(); OutputStream out = Files.newOutputStream(part)) {
                if (r.statusCode() != 200) throw new IOException("server answered " + r.statusCode());
                byte[] buf = new byte[65536];
                for (int n; (n = in.read(buf)) > 0; ) {
                    got += n;
                    if (got > e.size) throw new IOException("file too big");
                    sha.update(buf, 0, n);
                    out.write(buf, 0, n);
                    progress = (float) got / e.size;
                }
            }
            if (got != e.size || !HexFormat.of().formatHex(sha.digest()).equals(e.hash)) throw new IOException("file is not complete");
            Files.move(part, e.file(), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(part);
        }
    }
}
