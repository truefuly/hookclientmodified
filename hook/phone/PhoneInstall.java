package hook.phone;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;

/**
 * App Store apps are downloaded from the Hook server when they are installed (their icons and pictures are not inside
 * the mod).
 *
 * Safe by design:
 * - every file has a SHA-256 fingerprint built into the mod; a file that does not match it byte for byte is thrown
 *   away, so not even a changed or hacked server can deliver anything else;
 * - only pictures: no code is ever downloaded, every file must decode as a small PNG;
 * - fixed file names chosen by the mod (the server never picks a path), a size limit while downloading, and the
 *   same pinned HTTPS connection as the phone itself;
 * - files are written to a temporary name and only moved into place once they are checked.
 */
final class PhoneInstall {
    private PhoneInstall() {
    }

    /** A file of an app package: the name in the jar code (asset name), the name on the server, its fingerprint. */
    record File(String asset, String app, String name, String sha256) {}

    private static final List<File> FILES = List.of(
        new File("icon_game.png", "beeline", "icon.png", "5f7171c95d9da8652af461739e5e4491f6a53c2b8b1d258a1cbbc20c0f60bb31"),
        new File("icon_tiktok.png", "tiktok", "icon.png", "03b7a1a2ed935977647f7b346ac942465612725fecc79f0a8af1ac58d93510ae"),
        new File("icon_youtube.png", "youtube", "icon.png", "bac0e11d1ab96676714f577c7fad119f287ea1cbf681377b9d6e129186113e68"),
        new File("icon_whatsapp.png", "whatsapp", "icon.png", "a918c22fe6451f5285b8558307e06ed85a17b8230d62b8043806b67f7bab66d3"),
        new File("icon_calc.png", "calc", "icon.png", "d8a96a53fc317ecfb4ed3b987da25a7089a3491b4c8d56e6b3c7d8ced620383f"),
        new File("icon_notes.png", "notes", "icon.png", "b043ba6c564fc788dac82ba7edb75a045b7b980b76954c0f9ee67741f56f0b59"),
        new File("icon_world.png", "world", "icon.png", "8a926bb22879490e190d763d80b4458d45fc9375fe972d888fa40735ab74447a"),
        new File("icon_maps.png", "maps", "icon.png", "1a66fcc8bf6d45a302d725805d26e130a10c110d38a6b43e28528cbbd760d0b9"),
        new File("icon_netflix.png", "netflix", "icon.png", "49ae80033a218bb9a5f90fd45728e56a5b169a2f1d8ac721721c78c2ebd640b6"),
        new File("icon_chess.png", "chess", "icon.png", "ec68d9f63ea133b1d5cb40b32a6c26482babc19d8ce407df8159edb6f05cff99")
    );

    private static final int MAX_BYTES = 256 * 1024, MAX_SIDE = 512;

    private static final Map<String, PhoneGfx.Tex> TEX = new ConcurrentHashMap<>();
    private static final Map<String, Long> TRIED = new ConcurrentHashMap<>();
    /** Install progress per app: 0..1 while downloading, 2 done, -1 failed. */
    private static final Map<String, Float> PROGRESS = new ConcurrentHashMap<>();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Hook Phone installer");
        t.setDaemon(true);
        return t;
    });
    private static HttpClient plain;
    private static PhoneGfx.Tex placeholder;

    static File byAsset(String asset) {
        for (File f : FILES) if (f.asset.equals(asset)) return f;
        return null;
    }

    /** Is this asset part of a downloaded app (not inside the mod)? */
    static boolean remote(String asset) {
        return byAsset(asset) != null;
    }

    private static Path dir() {
        return PhoneData.dir().resolve("apps");
    }

    private static Path local(File f) {
        return dir().resolve(f.app).resolve(f.name);
    }

    // ------------------------------------------------------------------ drawing

    /** The texture of a downloaded asset; a neutral placeholder while it is not there (and it is fetched). */
    static PhoneGfx.Tex tex(String asset) {
        PhoneGfx.Tex t = TEX.get(asset);
        if (t != null) return t;
        File f = byAsset(asset);
        Path p = local(f);
        byte[] bytes = null;
        try {
            if (Files.exists(p)) bytes = Files.readAllBytes(p);
        } catch (Exception ignored) {
        }
        if (bytes != null && ok(f, bytes)) {
            BufferedImage img = image(bytes);
            if (img != null) {
                t = PhoneGfx.upload("phone_app/" + f.app + "_" + f.name.replaceAll("[^a-z0-9_]", "_"), img);
                TEX.put(asset, t);
                return t;
            }
        }
        // missing or changed on disk: fetch it again in the background (not more than every 30 seconds)
        long now = System.currentTimeMillis();
        Long last = TRIED.get(f.app);
        if (last == null || now - last > 30_000L) {
            TRIED.put(f.app, now);
            IO.execute(() -> fetchApp(f.app, null));
        }
        return placeholder();
    }

    private static PhoneGfx.Tex placeholder() {
        if (placeholder == null) {
            BufferedImage img = new BufferedImage(24, 24, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < 24; y++) {
                for (int x = 0; x < 24; x++) {
                    boolean corner = (x < 2 || x > 21) && (y < 2 || y > 21);
                    img.setRGB(x, y, corner ? 0 : 0xFF3A3B43);
                }
            }
            // a small down arrow: "downloading"
            for (int y = 7; y < 14; y++) for (int x = 11; x < 13; x++) img.setRGB(x, y, 0xFFB8B8C0);
            for (int i = 0; i < 4; i++) for (int x = 8 + i; x < 16 - i; x++) img.setRGB(x, 13 + i, 0xFFB8B8C0);
            placeholder = PhoneGfx.upload("phone_app/placeholder", img);
        }
        return placeholder;
    }

    // ------------------------------------------------------------------ installing

    /** Starts installing an app. Watch {@link #progress}. */
    static void install(String app) {
        PROGRESS.put(app, 0f);
        IO.execute(() -> fetchApp(app, p -> PROGRESS.put(app, p)));
    }

    /** 0..1 downloading, 2 installed, -1 failed, null not started. */
    static Float progress(String app) {
        return PROGRESS.get(app);
    }

    static void forget(String app) {
        PROGRESS.remove(app);
    }

    /** Does the app have every file it needs, checked? */
    static boolean complete(String app) {
        for (File f : FILES) {
            if (!f.app.equals(app)) continue;
            try {
                Path p = local(f);
                if (!Files.exists(p) || !ok(f, Files.readAllBytes(p))) return false;
            } catch (Exception e) {
                return false;
            }
        }
        return true;
    }

    private static void fetchApp(String app, java.util.function.Consumer<Float> progress) {
        List<File> files = FILES.stream().filter(f -> f.app.equals(app)).toList();
        try {
            for (int i = 0; i < files.size(); i++) {
                File f = files.get(i);
                Path p = local(f);
                if (Files.exists(p) && ok(f, Files.readAllBytes(p))) continue;
                int idx = i;
                byte[] data = download(f, part -> {
                    if (progress != null) progress.accept((idx + part) / files.size());
                });
                if (!ok(f, data) || image(data) == null) throw new SecurityException("file failed the safety check");
                Files.createDirectories(p.getParent());
                Path tmp = p.resolveSibling(f.name + ".part");
                Files.write(tmp, data);
                Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                TEX.remove(f.asset); // the real picture replaces the placeholder on the next frame
            }
            if (progress != null) progress.accept(2f);
        } catch (Throwable t) {
            if (progress != null) progress.accept(-1f);
        }
    }

    private static String base() {
        if (System.getProperty("hook.appsLive") != null && System.getProperty("hook.carttest") != null) return hook.manager.ConfigShare.base();
        return PhoneNet.base();
    }

    private static HttpClient http(String base) throws Exception {
        if (base.startsWith("https:")) return hook.manager.ConfigShare.client();
        if (plain == null) plain = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(6)).build();
        return plain;
    }

    private static byte[] download(File f, java.util.function.Consumer<Float> part) throws Exception {
        String base = base();
        // both parts of the path come from the list above, never from the server
        URI uri = URI.create(base + "/v1/ph/app/" + f.app + "/" + f.name);
        HttpRequest req = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15)).GET().build();
        HttpResponse<InputStream> res = http(base).send(req, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = res.body()) {
            if (res.statusCode() != 200) throw new IllegalStateException("HTTP " + res.statusCode());
            long len = res.headers().firstValueAsLong("content-length").orElse(-1L);
            if (len > MAX_BYTES) throw new SecurityException("too big");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > MAX_BYTES) throw new SecurityException("too big");
                if (len > 0) part.accept(Math.min(1f, out.size() / (float) len));
            }
            return out.toByteArray();
        }
    }

    /** The exact bytes the mod expects. */
    private static boolean ok(File f, byte[] data) {
        if (data == null || data.length == 0 || data.length > MAX_BYTES) return false;
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(data);
            return MessageDigest.isEqual(h, HexFormat.of().parseHex(f.sha256));
        } catch (Exception e) {
            return false;
        }
    }

    private static BufferedImage image(byte[] data) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(data));
            if (img == null || img.getWidth() > MAX_SIDE || img.getHeight() > MAX_SIDE) return null;
            return img;
        } catch (Exception e) {
            return null;
        }
    }
}
