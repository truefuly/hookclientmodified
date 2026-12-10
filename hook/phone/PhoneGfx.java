package hook.phone;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import net.minecraft.class_10799;
import net.minecraft.class_1011;
import net.minecraft.class_1043;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_327;
import net.minecraft.class_332;

/**
 * Drawing for the phone in "points": the phone screen is {@link #W} x {@link #H} points and every point is {@link #p}
 * real pixels. Everything snaps to whole pixels and the Minecraft font is drawn at a whole pixel size, so the screen
 * stays sharp at any window size.
 */
final class PhoneGfx {
    static final float W = 180f, H = 330f;

    final class_332 ctx;
    final class_327 font;
    float ox, oy, p, ts = 1f;
    /** Whole-number text scales only (pop-ups that must be easy to read). */
    boolean crisp;
    int alpha = 255;

    PhoneGfx(class_332 ctx, float ox, float oy, float p) {
        this.ctx = ctx;
        this.font = class_310.method_1551().field_1772;
        this.ox = ox;
        this.oy = oy;
        this.p = p;
    }

    int X(float x) {
        return Math.round(this.ox + x * this.p);
    }

    int Y(float y) {
        return Math.round(this.oy + y * this.p);
    }

    int a(int argb) {
        if (this.alpha >= 255) return argb;
        int al = (argb >>> 24) * this.alpha / 255;
        return (al << 24) | (argb & 0xFFFFFF);
    }

    void rect(float x, float y, float w, float h, int c) {
        int x1 = X(x), y1 = Y(y), x2 = X(x + w), y2 = Y(y + h);
        if (x2 > x1 && y2 > y1) this.ctx.method_25294(x1, y1, x2, y2, a(c));
    }

    void gradient(float x, float y, float w, float h, int top, int bottom) {
        this.ctx.method_25296(X(x), Y(y), X(x + w), Y(y + h), a(top), a(bottom));
    }

    /** Rounded rectangle with smooth (pixel-exact) corners. */
    void round(float x, float y, float w, float h, float r, int c) {
        int x1 = X(x), y1 = Y(y), x2 = X(x + w), y2 = Y(y + h);
        int rad = Math.min(Math.round(r * this.p), Math.min((x2 - x1) / 2, (y2 - y1) / 2));
        roundPx(x1, y1, x2, y2, rad, a(c));
    }

    void roundPx(int x1, int y1, int x2, int y2, int rad, int c) {
        if (x2 <= x1 || y2 <= y1) return;
        if (rad <= 0) {
            this.ctx.method_25294(x1, y1, x2, y2, c);
            return;
        }
        this.ctx.method_25294(x1, y1 + rad, x2, y2 - rad, c);
        for (int i = 0; i < rad; i++) {
            double dy = rad - i - 0.5;
            int inset = (int) Math.round(rad - Math.sqrt(Math.max(0, rad * rad - dy * dy)));
            this.ctx.method_25294(x1 + inset, y1 + i, x2 - inset, y1 + i + 1, c);
            this.ctx.method_25294(x1 + inset, y2 - i - 1, x2 - inset, y2 - i, c);
        }
    }

    /** Chunky "Minecraft pixel" rounded rectangle: the corners step in blocks of {@code block} pixels. */
    void blocky(int x1, int y1, int x2, int y2, int steps, int block, int c) {
        this.ctx.method_25294(x1, y1 + steps * block, x2, y2 - steps * block, c);
        for (int i = 0; i < steps; i++) {
            int inset = (steps - i) * block;
            if (i == steps - 1) inset = block;
            this.ctx.method_25294(x1 + inset, y1 + i * block, x2 - inset, y1 + (i + 1) * block, c);
            this.ctx.method_25294(x1 + inset, y2 - (i + 1) * block, x2 - inset, y2 - i * block, c);
        }
    }

    void circle(float cx, float cy, float r, int c) {
        round(cx - r, cy - r, r * 2, r * 2, r, c);
    }

    // ------------------------------------------------------------------ text

    /**
     * Text scale in screen pixels per font pixel. Small scales stay whole numbers (crisp pixel font); from 2 up it moves
     * in half steps, so text grows with the phone (focused, full screen) instead of jumping a whole step smaller.
     */
    float k(float size) {
        float raw = this.p * 1.1f * size * this.ts;
        if (raw < 1.75f || this.crisp) return Math.max(1, Math.round(raw));
        return Math.max(2f, Math.round(raw * 2f) / 2f);
    }

    /** Text height in points. */
    float th(float size) {
        return 8f * k(size) / this.p;
    }

    float tw(String s, float size) {
        return this.font.method_1727(s) * k(size) / this.p;
    }

    void text(String s, float x, float y, int c, float size) {
        float k = k(size);
        this.ctx.method_51448().pushMatrix();
        this.ctx.method_51448().translate(X(x), Y(y));
        this.ctx.method_51448().scale(k, k);
        this.ctx.method_51433(this.font, s, 0, 0, a(c), false);
        this.ctx.method_51448().popMatrix();
    }

    void textC(String s, float cx, float y, int c, float size) {
        text(s, cx - tw(s, size) / 2f, y, c, size);
    }

    void textR(String s, float rx, float y, int c, float size) {
        text(s, rx - tw(s, size), y, c, size);
    }

    /** Cuts text to fit a width, adding "…". */
    String fit(String s, float maxW, float size) {
        if (tw(s, size) <= maxW) return s;
        String e = "...";
        int lo = 0, hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (tw(s.substring(0, mid) + e, size) <= maxW) lo = mid;
            else hi = mid - 1;
        }
        return s.substring(0, lo) + e;
    }

    /** Word wrap to lines no wider than maxW. */
    java.util.List<String> wrap(String s, float maxW, float size) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String para : s.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ", -1)) {
                String trial = line.length() == 0 ? word : line + " " + word;
                if (tw(trial, size) <= maxW) {
                    line.setLength(0);
                    line.append(trial);
                    continue;
                }
                if (line.length() > 0) out.add(line.toString());
                line.setLength(0);
                // a single word longer than the line: hard break
                String w = word;
                while (tw(w, size) > maxW && w.length() > 1) {
                    int n = w.length();
                    while (n > 1 && tw(w.substring(0, n), size) > maxW) n--;
                    out.add(w.substring(0, n));
                    w = w.substring(n);
                }
                line.append(w);
            }
            out.add(line.toString());
        }
        return out;
    }

    void clip(float x, float y, float w, float h) {
        this.ctx.method_44379(X(x), Y(y), X(x + w), Y(y + h));
    }

    void unclip() {
        this.ctx.method_44380();
    }

    // ------------------------------------------------------------------ images

    record Tex(class_2960 id, int w, int h) {}

    private static final Map<String, Tex> ASSETS = new ConcurrentHashMap<>();
    private static final Map<String, Tex> DYNAMIC = new LinkedHashMap<>(64, 0.75f, true);
    private static int dynId;

    static Tex asset(String name) {
        // App Store apps bring their own pictures: downloaded and checked when installed (see PhoneInstall)
        if (PhoneInstall.remote(name)) return PhoneInstall.tex(name);
        return ASSETS.computeIfAbsent(name, n -> {
            try (InputStream in = PhoneGfx.class.getResourceAsStream("/assets/hook/phone/" + n)) {
                if (in == null) return null;
                BufferedImage img = ImageIO.read(in);
                return upload("phone/" + n.replaceAll("[^a-z0-9_]", "_"), img);
            } catch (Throwable t) {
                return null;
            }
        });
    }

    static Tex upload(String path, BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        class_1011 image = new class_1011(w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) image.method_61941(x, y, img.getRGB(x, y));
        }
        class_2960 id = class_2960.method_60655("hook", path);
        class_310.method_1551().method_1531().method_4616(id, new class_1043(() -> "Hook phone " + path, image));
        return new Tex(id, w, h);
    }

    /** A photo file as a texture (downscaled, cached, loaded in the background). */
    private static final java.util.Map<String, Long> PHOTO_FAILED = new java.util.concurrent.ConcurrentHashMap<>();

    static Tex photo(Path file, int max) {
        String key = file.toAbsolutePath() + "@" + max;
        synchronized (DYNAMIC) {
            // a photo that could not be read yet (still being saved) is tried again a moment later
            Long failed = PHOTO_FAILED.get(key);
            if (failed != null && System.currentTimeMillis() - failed > 600L) {
                PHOTO_FAILED.remove(key);
                DYNAMIC.remove(key);
            }
            if (DYNAMIC.containsKey(key)) return DYNAMIC.get(key);
            DYNAMIC.put(key, null);
        }
        PhoneNet.action(() -> {
            try {
                BufferedImage src = java.nio.file.Files.exists(file) ? ImageIO.read(file.toFile()) : null;
                if (src == null) {
                    PHOTO_FAILED.put(key, System.currentTimeMillis());
                    return;
                }
                BufferedImage img = PhoneMedia.scaled(src, max);
                class_310.method_1551().execute(() -> {
                    Tex t = upload("phone_dyn/" + (dynId++), img);
                    synchronized (DYNAMIC) {
                        DYNAMIC.put(key, t);
                        while (DYNAMIC.size() > 80) {
                            String eldest = DYNAMIC.keySet().iterator().next();
                            Tex old = DYNAMIC.remove(eldest);
                            if (old != null) class_310.method_1551().method_1531().method_4615(old.id);
                        }
                    }
                });
            } catch (Throwable ignored) {
                PHOTO_FAILED.put(key, System.currentTimeMillis());
            }
        });
        return null;
    }

    static void forget(Path file) {
        synchronized (DYNAMIC) {
            // a deleted photo also frees its texture (it used to stay loaded until the game closed)
            String prefix = file.toAbsolutePath() + "@";
            var it = DYNAMIC.entrySet().iterator();
            while (it.hasNext()) {
                var e = it.next();
                if (!e.getKey().startsWith(prefix)) continue;
                Tex t = e.getValue();
                it.remove();
                if (t != null) class_310.method_1551().execute(() -> class_310.method_1551().method_1531().method_4615(t.id));
            }
        }
    }

    private static Tex video;
    private static BufferedImage videoSrc;

    /** The newest World cam frame of the other caller as a texture. */
    static Tex videoFrame(BufferedImage img) {
        if (img == null) return null;
        if (img != videoSrc) {
            videoSrc = img;
            if (video != null) class_310.method_1551().method_1531().method_4615(video.id);
            video = upload("phone_video/" + (dynId++), img);
        }
        return video;
    }

    void image(Tex t, float x, float y, float w, float h) {
        if (t == null) return;
        int x1 = X(x), y1 = Y(y), x2 = X(x + w), y2 = Y(y + h);
        this.ctx.method_25293(class_10799.field_56883, t.id, x1, y1, 0f, 0f, x2 - x1, y2 - y1, t.w, t.h, t.w, t.h, a(0xFFFFFFFF));
    }

    /**
     * A picture made for exactly this box's size on screen (live pages): drawn pixel for pixel, no scaling at all.
     * Falls back to a normal scaled draw while the picture's size does not match yet.
     */
    void pixelImage(Tex t, float x, float y, float w, float h) {
        if (t == null) return;
        int x1 = X(x), y1 = Y(y), pw = X(x + w) - x1, ph = Y(y + h) - y1;
        if (Math.abs(t.w - pw) > 1 || Math.abs(t.h - ph) > 2) {
            image(t, x, y, w, h);
            return;
        }
        int dw = Math.min(t.w, pw), dh = Math.min(t.h, ph);
        this.ctx.method_25293(class_10799.field_56883, t.id, x1, y1, 0f, 0f, dw, dh, dw, dh, t.w, t.h, a(0xFFFFFFFF));
    }

    void region(Tex t, float x, float y, float w, float h, float u, float v, float uw, float vh, int color) {
        if (t == null) return;
        int x1 = X(x), y1 = Y(y), x2 = X(x + w), y2 = Y(y + h);
        this.ctx.method_25293(class_10799.field_56883, t.id, x1, y1, u, v, x2 - x1, y2 - y1, (int) uw, (int) vh, t.w, t.h, a(color));
    }

    /** Draws an image to fill the box (cropping the overflow), like CSS object-fit: cover. */
    void cover(Tex t, float x, float y, float w, float h, int color) {
        if (t == null) return;
        float boxA = w / h, imgA = t.w / (float) t.h;
        float u = 0, v = 0, uw = t.w, vh = t.h;
        if (imgA > boxA) {
            uw = t.h * boxA;
            u = (t.w - uw) / 2f;
        } else {
            vh = t.w / boxA;
            v = (t.h - vh) / 2f;
        }
        int x1 = X(x), y1 = Y(y), x2 = X(x + w), y2 = Y(y + h);
        this.ctx.method_25293(class_10799.field_56883, t.id, x1, y1, u, v, x2 - x1, y2 - y1, Math.round(uw), Math.round(vh), t.w, t.h, a(color));
    }

    /** Fits the whole image inside the box (letterbox). */
    void contain(Tex t, float x, float y, float w, float h) {
        if (t == null) return;
        float k = Math.min(w / t.w, h / t.h);
        float iw = t.w * k, ih = t.h * k;
        image(t, x + (w - iw) / 2f, y + (h - ih) / 2f, iw, ih);
    }

    // ------------------------------------------------------------------ skin heads

    private static final Map<String, Tex> HEADS = new ConcurrentHashMap<>();
    private static final Map<String, Long> HEAD_TRIED = new ConcurrentHashMap<>();
    private static HttpClient web;

    /** The player's face from their real skin (front + hat layer); a coloured letter until it is loaded. */
    /** A player's face in a circle (hat layer on top), cut row by row so the edge stays pixel sharp. */
    void headRound(String uuid, String name, float x, float y, float size) {
        Tex t = uuid == null ? null : HEADS.get(uuid);
        if (t == null && uuid != null) fetchHead(uuid);
        int x0 = X(x), y0 = Y(y), S = Math.max(4, X(x + size) - x0);
        float r = S / 2f;
        int hash = (name == null ? "?" : name).hashCode();
        int c = 0xFF000000 | (java.awt.Color.HSBtoRGB((hash & 0xFF) / 255f, 0.45f, 0.75f) & 0xFFFFFF);
        for (int row = 0; row < S; row++) {
            float dy = row + 0.5f - r;
            float half = (float) Math.sqrt(Math.max(0f, r * r - dy * dy));
            int a = Math.round(r - half), b = Math.round(r + half);
            if (b <= a) continue;
            if (t != null) {
                // a virtual texture S times the skin's size: one screen pixel = 8 units, so every row is a whole region
                int tw = t.w * S, thh = t.h * S;
                this.ctx.method_25293(class_10799.field_56883, t.id, x0 + a, y0 + row, 8f * S + a * 8f, 8f * S + row * 8f, b - a, 1, (b - a) * 8, 8, tw, thh, a(0xFFFFFFFF));
                this.ctx.method_25293(class_10799.field_56883, t.id, x0 + a, y0 + row, 40f * S + a * 8f, 8f * S + row * 8f, b - a, 1, (b - a) * 8, 8, tw, thh, a(0xFFFFFFFF));
            } else {
                this.ctx.method_25294(x0 + a, y0 + row, x0 + b, y0 + row + 1, a(c));
            }
        }
        if (t == null) {
            String l = name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
            float s = size / 14f;
            textC(l, x + size / 2f, y + (size - th(s)) / 2f, 0xFFFFFFFF, s);
        }
    }

    void head(String uuid, String name, float x, float y, float size) {
        Tex t = uuid == null ? null : HEADS.get(uuid);
        if (t == null && uuid != null) fetchHead(uuid);
        if (t != null) {
            region(t, x, y, size, size, 8, 8, 8, 8, 0xFFFFFFFF);
            region(t, x, y, size, size, 40, 8, 8, 8, 0xFFFFFFFF);
            return;
        }
        int hash = (name == null ? "?" : name).hashCode();
        int c = 0xFF000000 | (java.awt.Color.HSBtoRGB((hash & 0xFF) / 255f, 0.45f, 0.75f) & 0xFFFFFF);
        rect(x, y, size, size, c);
        String l = name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
        float s = size / 14f;
        textC(l, x + size / 2f, y + (size - th(s)) / 2f, 0xFFFFFFFF, s);
    }

    private static void fetchHead(String uuid) {
        long now = System.currentTimeMillis();
        Long tried = HEAD_TRIED.get(uuid);
        if (tried != null && now - tried < 120_000L) return;
        HEAD_TRIED.put(uuid, now);
        PhoneNet.action(() -> {
            try {
                if (web == null) web = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).followRedirects(HttpClient.Redirect.NEVER).build();
                String u = uuid.replace("-", "");
                if (!u.matches("[0-9a-f]{32}")) return;
                HttpResponse<String> r = web.send(HttpRequest.newBuilder(URI.create("https://sessionserver.mojang.com/session/minecraft/profile/" + u)).timeout(Duration.ofSeconds(8)).build(), HttpResponse.BodyHandlers.ofString());
                if (r.statusCode() != 200) return;
                JsonObject prof = JsonParser.parseString(r.body()).getAsJsonObject();
                String b64 = prof.getAsJsonArray("properties").get(0).getAsJsonObject().get("value").getAsString();
                JsonObject tex = JsonParser.parseString(new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8)).getAsJsonObject();
                String url = tex.getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString();
                URI skin = URI.create(url.replaceFirst("^http:", "https:"));
                if (!"textures.minecraft.net".equals(skin.getHost())) return;
                HttpResponse<byte[]> img = web.send(HttpRequest.newBuilder(skin).timeout(Duration.ofSeconds(8)).build(), HttpResponse.BodyHandlers.ofByteArray());
                if (img.statusCode() != 200 || img.body().length > 100_000) return;
                BufferedImage bi = ImageIO.read(new java.io.ByteArrayInputStream(img.body()));
                if (bi == null || bi.getWidth() != 64) return;
                // like the game: old skins often fill the hat layer with solid colour; then it is not a hat at all
                if (bi.getType() != BufferedImage.TYPE_INT_ARGB) {
                    BufferedImage c = new BufferedImage(bi.getWidth(), bi.getHeight(), BufferedImage.TYPE_INT_ARGB);
                    c.getGraphics().drawImage(bi, 0, 0, null);
                    bi = c;
                }
                boolean solid = true;
                for (int yy = 0; yy < 16 && solid; yy++) for (int xx = 32; xx < 64; xx++) if ((bi.getRGB(xx, yy) >>> 24) < 128) {
                    solid = false;
                    break;
                }
                if (solid) for (int yy = 0; yy < 16; yy++) for (int xx = 32; xx < 64; xx++) bi.setRGB(xx, yy, 0);
                final BufferedImage skinImg = bi;
                class_310.method_1551().execute(() -> HEADS.put(uuid, upload("phone_head/" + u, skinImg)));
            } catch (Throwable ignored) {
            }
        });
    }

    // ------------------------------------------------------------------ colours

    static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = a >>> 24, ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
        int ba = b >>> 24, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return Math.round(aa + (ba - aa) * t) << 24 | Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
    }

    static int alpha(int c, float a) {
        return Math.round((c >>> 24) * Math.max(0f, Math.min(1f, a))) << 24 | (c & 0xFFFFFF);
    }
}
