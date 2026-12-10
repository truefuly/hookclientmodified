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
        new File("icon_game.png", "beeline", "icon_v2.png", "95a055ad9f1eb1178fc19c9ed039bab2e7f32b39b851cb95c62eccab57093c0c"),
        new File("icon_tiktok.png", "tiktok", "icon_v3.png", "65a1ed82809487380e63e57053aed42f04a80bffbfe8806645bb0ffd81d487be"),
        new File("icon_youtube.png", "youtube", "icon_v2.png", "525e4f0b5538f6afcd524447f536a2129d26a0f96f0c247349c0179ba78166f3"),
        new File("icon_whatsapp.png", "whatsapp", "icon_v2.png", "41e76dedf2e7fabbe13133a9114c188455bdb9f9d6cac9134eaa8af9699cdf45"),
        new File("icon_calc.png", "calc", "icon_v2.png", "e5a475ec62b9786c0bf46cdc4969d86af9ff14729dbce8b58d753c8e7c361223"),
        new File("icon_notes.png", "notes", "icon_v2.png", "6fc2585fcb8db0774c83463447993b05e1ac87c1fc924330e6b9d65cfb7a3269"),
        new File("icon_world.png", "world", "icon_v2.png", "8fe4ad29f3c1b98186b0f2e7b6a838c59509baaf7933930662f7ff90b90875b1"),
        new File("icon_maps.png", "maps", "icon_v2.png", "6ece31de55009abb0d6826b13b8d889f13f0e2db56706ffe50633f2493158864"),
        new File("icon_netflix.png", "netflix", "icon_v2.png", "cb23dd62542769b5fd4737514a2579d671d31d160055473be5fb5fd257e089e4"),
        new File("icon_chess.png", "chess", "icon_v2.png", "821c35d0956ab6686201162ef35e5b6436ace7eceea17f96062978d192533577")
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
        if (!upgraded) upgrade();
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
                t = PhoneGfx.keepSource(PhoneGfx.upload("phone_app/" + f.app + "_" + f.name.replaceAll("[^a-z0-9_]", "_"), img), img);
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

    private static volatile boolean upgraded;

    /**
     * Once per start: installed apps get the files of this version (new icons replace the old ones by themselves,
     * in the background, before the phone is even opened) and files older versions left behind are removed.
     */
    static synchronized void upgrade() {
        if (upgraded) return;
        java.util.Set<String> installed;
        try {
            installed = new java.util.HashSet<>(PhoneData.get().settings.installed);
        } catch (Throwable t) {
            return;
        }
        upgraded = true;
        IO.execute(() -> {
            for (String app : installed) {
                List<File> files = FILES.stream().filter(f -> f.app.equals(app)).toList();
                if (files.isEmpty()) continue;
                if (!complete(app)) fetchApp(app, null);
                if (!complete(app)) continue; // keep the old files until the new ones are really there
                java.util.Set<String> keep = new java.util.HashSet<>();
                for (File f : files) keep.add(f.name);
                try (var old = Files.list(dir().resolve(app))) {
                    old.filter(p -> !keep.contains(p.getFileName().toString())).forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (Exception ignored) {
                        }
                    });
                } catch (Exception ignored) {
                }
            }
        });
    }

    /** Apps that run a hidden browser with their own sign-in (deleting the app signs you out there). */
    static boolean signsIn(String app) {
        return switch (app) {
            case "tiktok", "youtube", "whatsapp", "netflix" -> true;
            default -> false;
        };
    }

    /**
     * Deletes an App Store app and everything it saved on this PC: its pictures, its data in the phone (notes, chess
     * games, best score), its own files (Maps) and, for apps with a sign-in, their private browser profile.
     */
    static void uninstall(String app) {
        PhoneData d = PhoneData.get();
        synchronized (d) {
            d.settings.installed.remove(app);
            d.settings.dock.remove(app);
            if (d.settings.order != null) d.settings.order.remove(app);
            switch (app) {
                case "notes" -> d.notes.clear();
                case "chess" -> d.chess.clear();
                case "beeline" -> d.gameBest = 0;
                default -> {
                }
            }
        }
        d.changed();
        // the icon stays in memory only (the App Store still shows it), nothing is fetched back to disk
        PROGRESS.remove(app);
        TRIED.put(app, System.currentTimeMillis() + 3_600_000L);
        IO.execute(() -> {
            deleteTree(dir().resolve(app));
            Path profile = null;
            try {
                switch (app) {
                    case "maps" -> {
                        deleteTree(PhoneMaps.dir());
                        PhoneMaps.forget();
                    }
                    case "tiktok" -> {
                        PhoneTikTok.close();
                        profile = PhoneTikTok.profile();
                    }
                    case "youtube" -> {
                        PhoneYouTube.close();
                        profile = PhoneYouTube.profile();
                    }
                    case "whatsapp" -> {
                        PhoneWhatsApp.close();
                        profile = PhoneWhatsApp.profile();
                    }
                    case "netflix" -> {
                        PhoneNetflix.close();
                        profile = PhoneNetflix.profile();
                    }
                    default -> {
                    }
                }
            } catch (Throwable ignored) {
            }
            // the browser needs a moment to let go of its files
            for (int i = 0; profile != null && i < 20 && Files.exists(profile); i++) {
                deleteTree(profile);
                if (!Files.exists(profile)) break;
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
    }

    private static void deleteTree(Path root) {
        if (root == null || !Files.exists(root)) return;
        try (var walk = Files.walk(root)) {
            walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (Exception ignored) {
                }
            });
        } catch (Exception ignored) {
        }
    }

    private static PhoneGfx.Tex placeholder() {
        if (placeholder == null) {
            // a grey icon with a small down arrow: "downloading" (drawn smooth, like the real icons)
            BufferedImage img = new BufferedImage(192, 192, BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D gr = img.createGraphics();
            gr.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            gr.setRenderingHint(java.awt.RenderingHints.KEY_STROKE_CONTROL, java.awt.RenderingHints.VALUE_STROKE_PURE);
            gr.setColor(new java.awt.Color(0x3A3B43));
            gr.fill(new java.awt.geom.RoundRectangle2D.Float(0, 0, 192, 192, 86, 86));
            gr.setColor(new java.awt.Color(0xB8B8C0));
            gr.setStroke(new java.awt.BasicStroke(13f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            gr.draw(new java.awt.geom.Line2D.Float(96, 58, 96, 126));
            java.awt.geom.Path2D.Float ar = new java.awt.geom.Path2D.Float();
            ar.moveTo(68, 100);
            ar.lineTo(96, 128);
            ar.lineTo(124, 100);
            gr.draw(ar);
            gr.dispose();
            placeholder = PhoneGfx.keepSource(PhoneGfx.upload("phone_app/placeholder", img), img);
        }
        return placeholder;
    }

    // ------------------------------------------------------------------ installing

    /** Starts installing an app. Watch {@link #progress}. */
    static void install(String app) {
        PROGRESS.put(app, 0f);
        TRIED.remove(app);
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
