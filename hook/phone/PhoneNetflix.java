package hook.phone;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;

/**
 * Netflix inside the Hook Phone. The real netflix.com (its desktop site, like on a laptop) runs windowless in the
 * Chromium browser already on this PC, with its own profile under %LOCALAPPDATA%\HookVisuals\netflix-window. The phone
 * is always turned sideways for it, like watching on a tablet. The page is told it has a Full HD screen and is drawn
 * pixel for pixel at the size it has on screen, so films stream in high quality and look sharp. The login is
 * Netflix's own page (typed on the phone or in a separate window); HookVisuals never stores the password.
 */
final class PhoneNetflix {
    static final String HOME = "https://www.netflix.com/browse";
    /** CSS size of the page: upright (the phone screen between status bar and home bar), sideways for full screen video. */
    static final int PORT_W = 400, PORT_H = 671, LAND_W = 792, LAND_H = 432;
    /** A video is in full screen: the phone turns sideways. */
    static volatile boolean land;
    private static volatile boolean landApplied;

    static int cssW() {
        return landApplied ? LAND_W : PORT_W;
    }

    static int cssH() {
        return landApplied ? LAND_H : PORT_H;
    }

    private static volatile float dpr = 2f, wantDpr = 2f;
    private static volatile long wantAt;

    /** The view is this many screen pixels wide right now: the page is rendered at exactly that resolution. */
    static void viewPixels(int px) {
        // never below 1.5x: the stream keeps its high resolution even while the phone is small at the side
        float d = Math.max(1.5f, Math.min(4f, px / (float) cssW()));
        if (Math.abs(d - wantDpr) * cssW() >= 0.5f) {
            wantDpr = d;
            wantAt = System.currentTimeMillis();
        }
    }

    static volatile String status = "";
    static volatile String problem;
    static volatile boolean ready;
    /** On a watch page (a film or episode is playing). */
    static volatile boolean watching;
    private static volatile BufferedImage frame;
    private static volatile long shownAt;
    private static volatile boolean streaming;
    private static Process process;
    private static Thread worker;
    private static volatile WebSocket socket;
    private static final Object SEND = new Object();
    private static final AtomicInteger IDS = new AtomicInteger(1);
    private static final Map<Integer, CompletableFuture<JsonObject>> WAITING = new ConcurrentHashMap<>();
    private static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(4)).build();
    private static final ExecutorService OUT = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Hook Phone Netflix input");
        t.setDaemon(true);
        return t;
    });
    private static DynTex tex;
    private static volatile Process loginWindow;
    private static volatile boolean loginBusy, canBack, closeRequested;
    private static volatile long failedAt;

    private PhoneNetflix() {
    }

    static boolean loggingIn() {
        Process p = loginWindow;
        return loginBusy || p != null && p.isAlive();
    }

    static boolean canGoBack() {
        return canBack;
    }

    private static Path profile() {
        String base = System.getenv("LOCALAPPDATA");
        String name = System.getProperty("hook.carttest") != null ? "netflix-window-test" : "netflix-window";
        return base == null ? Path.of(System.getProperty("user.home"), ".hookvisuals", name) : Path.of(base, "HookVisuals", name);
    }

    /** Sign in in a normal window on netflix.com (same private profile, so the phone is signed in afterwards). */
    static void openLogin() {
        if (loggingIn()) return;
        if (System.getProperty("hook.carttest") != null) {
            System.out.println("CARTTEST PHONE (would open the Netflix sign-in window)");
            return;
        }
        loginBusy = true;
        frame = null;
        Thread t = new Thread(() -> {
            try {
                stop();
                Thread w = worker;
                if (w != null) w.join(4000L);
                Path lock = profile().resolve("lockfile");
                for (int i = 0; i < 40; i++) {
                    try {
                        if (!Files.exists(lock) || Files.deleteIfExists(lock)) break;
                    } catch (Exception busy) {
                        // still in use
                    }
                    Thread.sleep(150L);
                }
                String browser = hook.utils.BrowserWindow.browserPath();
                if (browser == null) {
                    fail("Netflix needs Microsoft Edge, Chrome or Brave installed on this PC.");
                    return;
                }
                Files.createDirectories(profile());
                long started = System.currentTimeMillis();
                Process p = new ProcessBuilder(browser, "--user-data-dir=" + profile().toAbsolutePath(), "--app=https://www.netflix.com/login",
                    "--window-size=520,760", "--window-position=120,60", "--new-window", "--no-first-run", "--no-default-browser-check", "--disable-sync")
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
                loginWindow = p;
                p.waitFor();
                if (System.currentTimeMillis() - started < 2500L) {
                    fail("The sign-in window could not open. Close Netflix on the phone, wait a moment and try again.");
                }
            } catch (Exception e) {
                fail("Could not open the Netflix sign-in window.");
            } finally {
                loginWindow = null;
                loginBusy = false;
                frame = null;
            }
        }, "Hook Phone Netflix sign-in");
        t.setDaemon(true);
        t.start();
    }

    static void cancelLogin() {
        Process p = loginWindow;
        if (p != null) {
            p.descendants().forEach(ProcessHandle::destroy);
            p.destroy();
        }
    }

    /** The app was left: Netflix shuts down completely (the login stays saved). */
    static void close() {
        closeRequested = true;
    }

    /** Called every frame the Netflix app is on screen. */
    static synchronized void shown() {
        shownAt = System.currentTimeMillis();
        if (loggingIn()) return;
        if (worker == null || !worker.isAlive()) {
            if (problem != null && System.currentTimeMillis() - failedAt < 8000L) return;
            problem = null;
            closeRequested = false;
            watching = false;
            worker = new Thread(PhoneNetflix::run, "Hook Phone Netflix");
            worker.setDaemon(true);
            worker.start();
        } else if (ready && !streaming) {
            OUT.execute(PhoneNetflix::resume);
        }
    }

    static synchronized void retry() {
        failedAt = 0;
        problem = null;
    }

    private static void fail(String why) {
        problem = why;
        failedAt = System.currentTimeMillis();
    }

    private static void metrics(float scale) {
        JsonObject m = new JsonObject();
        m.addProperty("width", cssW());
        m.addProperty("height", cssH());
        m.addProperty("deviceScaleFactor", scale);
        m.addProperty("mobile", false);
        // a Full HD screen: Netflix picks its stream for the screen it thinks it plays on
        m.addProperty("screenWidth", landApplied ? 1920 : 1080);
        m.addProperty("screenHeight", landApplied ? 1080 : 1920);
        JsonObject o = new JsonObject();
        o.addProperty("type", landApplied ? "landscapePrimary" : "portraitPrimary");
        o.addProperty("angle", landApplied ? 90 : 0);
        m.add("screenOrientation", o);
        send("Emulation.setDeviceMetricsOverride", m);
    }

    private static void screencast() {
        JsonObject sc = new JsonObject();
        sc.addProperty("format", "jpeg");
        sc.addProperty("quality", 95);
        sc.addProperty("maxWidth", Math.round(cssW() * dpr));
        sc.addProperty("maxHeight", Math.round(cssH() * dpr));
        sc.addProperty("everyNthFrame", 1);
        send("Page.startScreencast", sc);
    }

    private static void userAgent(String major) {
        JsonObject ua = new JsonObject();
        ua.addProperty("userAgent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + major + ".0.0.0 Safari/537.36");
        ua.addProperty("platform", "Win32");
        JsonObject meta = new JsonObject();
        JsonArray brands = new JsonArray();
        for (String[] b : new String[][]{{"Chromium", major}, {"Google Chrome", major}, {"Not_A Brand", "24"}}) {
            JsonObject o = new JsonObject();
            o.addProperty("brand", b[0]);
            o.addProperty("version", b[1]);
            brands.add(o);
        }
        meta.add("brands", brands);
        meta.addProperty("fullVersion", major + ".0.0.0");
        meta.addProperty("platform", "Windows");
        meta.addProperty("platformVersion", "15.0.0");
        meta.addProperty("architecture", "x86");
        meta.addProperty("model", "");
        meta.addProperty("mobile", false);
        ua.add("userAgentMetadata", meta);
        send("Emulation.setUserAgentOverride", ua);
    }

    /** No scrollbars, tap flashes or text selection: it should feel like the app. */
    private static final String APP_FEEL = "(()=>{const css='*{-webkit-tap-highlight-color:transparent!important}"
        + "::-webkit-scrollbar{display:none!important;width:0!important;height:0!important}"
        + "html,body{overscroll-behavior:none!important;scrollbar-width:none!important}';"
        + "const add=()=>{if(document.getElementById('hk-app'))return;const st=document.createElement('style');st.id='hk-app';st.textContent=css;(document.head||document.documentElement).appendChild(st)};"
        + "add();document.addEventListener('DOMContentLoaded',add);window.open=(u)=>{if(u)location.href=u;return null};"
        // the player's full screen button turns the phone sideways (headless browsers cannot really go full screen)
        + "const P=Element.prototype,D=Document.prototype;"
        + "for(const n of ['requestFullscreen','webkitRequestFullscreen','webkitRequestFullScreen']){const o=P[n];P[n]=function(){window.__hkWantFs=true;try{const r=o&&o.apply(this,arguments);if(r&&r.catch)r.catch(()=>{})}catch(e){}return Promise.resolve()}}"
        + "for(const n of ['exitFullscreen','webkitExitFullscreen','webkitCancelFullScreen']){const o=D[n];D[n]=function(){window.__hkWantFs=false;try{const r=o&&o.apply(this,arguments);if(r&&r.catch)r.catch(()=>{})}catch(e){}return Promise.resolve()}}"
        + "document.addEventListener('fullscreenchange',()=>{if(!document.fullscreenElement&&window.__hkRealFs)window.__hkWantFs=false;window.__hkRealFs=!!document.fullscreenElement})})()";

    private static void run() {
        try {
            String browser = hook.utils.BrowserWindow.browserPath();
            if (browser == null) {
                fail("Netflix needs Microsoft Edge, Chrome or Brave installed on this PC.");
                return;
            }
            status = "Starting Netflix…";
            Path profile = profile();
            Files.createDirectories(profile);
            Path portFile = profile.resolve("DevToolsActivePort");
            Files.deleteIfExists(portFile);
            List<String> cmd = new ArrayList<>(List.of(browser,
                "--headless=new",
                "--user-data-dir=" + profile.toAbsolutePath(),
                "--remote-debugging-address=127.0.0.1",
                "--remote-debugging-port=0",
                "--window-size=" + PORT_W + "," + PORT_H,
                "--no-first-run", "--no-default-browser-check", "--disable-sync",
                "--autoplay-policy=no-user-gesture-required",
                "--disable-renderer-backgrounding",
                "--disable-background-timer-throttling",
                "about:blank"));
            if (System.getProperty("hook.carttest") != null) cmd.add(cmd.size() - 1, "--mute-audio");
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            Process proc = pb.start();
            synchronized (PhoneNetflix.class) {
                process = proc;
            }
            int port = -1;
            for (int i = 0; i < 150 && port < 0; i++) {
                Thread.sleep(100L);
                if (Files.exists(portFile)) {
                    try {
                        port = Integer.parseInt(Files.readAllLines(portFile).get(0).trim());
                    } catch (Exception ignored) {
                    }
                }
                if (!proc.isAlive() && port < 0 && i > 20) break;
            }
            if (port < 0) {
                fail("Netflix did not start. Try again in a moment.");
                stop();
                return;
            }
            String wsUrl = null;
            for (int i = 0; i < 60 && wsUrl == null; i++) {
                try {
                    HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/json/list")).timeout(Duration.ofSeconds(3)).build(), HttpResponse.BodyHandlers.ofString());
                    for (JsonElement el : JsonParser.parseString(r.body()).getAsJsonArray()) {
                        JsonObject t = el.getAsJsonObject();
                        if ("page".equals(t.get("type").getAsString()) && t.has("webSocketDebuggerUrl")) {
                            wsUrl = t.get("webSocketDebuggerUrl").getAsString();
                            break;
                        }
                    }
                } catch (Exception ignored) {
                }
                if (wsUrl == null) Thread.sleep(150L);
            }
            if (wsUrl == null) {
                fail("Netflix did not open.");
                stop();
                return;
            }
            status = "Loading Netflix…";
            socket = HTTP.newWebSocketBuilder().buildAsync(URI.create(wsUrl), new Listener()).get(8, TimeUnit.SECONDS);
            send("Page.enable", new JsonObject());
            land = landApplied = false; // a fresh start is upright
            dpr = wantDpr;
            metrics(dpr);
            JsonObject early = new JsonObject();
            early.addProperty("source", APP_FEEL);
            send("Page.addScriptToEvaluateOnNewDocument", early);
            JsonObject media = new JsonObject();
            JsonArray features = new JsonArray();
            JsonObject f = new JsonObject();
            f.addProperty("name", "prefers-color-scheme");
            f.addProperty("value", "dark");
            features.add(f);
            media.add("features", features);
            send("Emulation.setEmulatedMedia", media);
            JsonObject ver = send("Browser.getVersion", new JsonObject()).get(3, TimeUnit.SECONDS);
            String major = "131";
            if (ver != null && ver.has("product")) {
                String prod = ver.get("product").getAsString();
                int slash = prod.indexOf('/');
                if (slash > 0) major = prod.substring(slash + 1).split("\\.")[0];
            }
            userAgent(major);
            JsonObject focusEm = new JsonObject();
            focusEm.addProperty("enabled", true);
            send("Emulation.setFocusEmulationEnabled", focusEm);
            JsonObject nav = new JsonObject();
            nav.addProperty("url", HOME);
            send("Page.navigate", nav);
            ready = true;
            resume();
            int n = 0;
            while (proc.isAlive() && socket != null && !closeRequested) {
                Thread.sleep(150L);
                if (System.currentTimeMillis() - shownAt > 1200L) break;
                if (n++ % 4 == 0) {
                    applyVolume();
                    land = watching && fullscreenNow();
                }
                if (land != landApplied) {
                    // turn the page with the phone: new size, new stream
                    landApplied = land;
                    metrics(dpr);
                    if (streaming) {
                        send("Page.stopScreencast", new JsonObject());
                        screencast();
                    }
                }
                if (Math.abs(wantDpr - dpr) * cssW() >= 0.5f && System.currentTimeMillis() - wantAt > 350L) {
                    dpr = wantDpr;
                    metrics(dpr);
                    if (streaming) {
                        send("Page.stopScreencast", new JsonObject());
                        screencast();
                    }
                }
            }
        } catch (Throwable t) {
            if (problem == null) fail("Netflix stopped unexpectedly.");
        }
        stop();
    }

    private static void resume() {
        if (streaming || !ready) return;
        streaming = true;
        JsonObject life = new JsonObject();
        life.addProperty("state", "active");
        send("Page.setWebLifecycleState", life);
        screencast();
    }

    static synchronized void stop() {
        ready = false;
        streaming = false;
        WebSocket ws = socket;
        socket = null;
        if (ws != null) {
            try {
                ws.sendText("{\"id\":0,\"method\":\"Browser.close\"}", true).get(1, TimeUnit.SECONDS);
            } catch (Throwable ignored) {
            }
            ws.abort();
        }
        Process p = process;
        process = null;
        if (p != null) {
            try {
                p.waitFor(1500, TimeUnit.MILLISECONDS);
            } catch (InterruptedException ignored) {
            }
            try {
                p.descendants().forEach(ProcessHandle::destroy);
                p.destroy();
                p.waitFor(3, TimeUnit.SECONDS);
            } catch (Throwable ignored) {
            }
        }
        frame = null;
        land = landApplied = false;
        freeTex = true;
    }

    /** The picture of a closed Netflix is given back on the render thread (a few MB of graphics memory). */
    private static volatile boolean freeTex;

    /** Closes Netflix and deletes its private browser profile (login, cookies, cache) from this PC. */
    static boolean signOut() {
        cancelLogin();
        stop();
        try {
            Thread.sleep(800L);
            Path profile = profile();
            if (!Files.exists(profile)) return true;
            try (var walk = Files.walk(profile)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try {
                        Files.deleteIfExists(p);
                    } catch (Exception ignored) {
                    }
                });
            }
            return !Files.exists(profile);
        } catch (Exception e) {
            return false;
        }
    }

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(PhoneNetflix::stop, "Hook Phone Netflix close"));
    }

    // ------------------------------------------------------------------ protocol

    private static CompletableFuture<JsonObject> send(String method, JsonObject params) {
        WebSocket ws = socket;
        CompletableFuture<JsonObject> f = new CompletableFuture<>();
        if (ws == null) {
            f.complete(null);
            return f;
        }
        int id = IDS.incrementAndGet();
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("method", method);
        o.add("params", params);
        WAITING.put(id, f);
        synchronized (SEND) {
            try {
                ws.sendText(o.toString(), true).get(3, TimeUnit.SECONDS);
            } catch (Throwable t) {
                WAITING.remove(id);
                f.complete(null);
            }
        }
        return f;
    }

    private static final class Listener implements WebSocket.Listener {
        private final StringBuilder buf = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            this.buf.append(data);
            if (last) {
                String msg = this.buf.toString();
                this.buf.setLength(0);
                try {
                    handle(JsonParser.parseString(msg).getAsJsonObject());
                } catch (Throwable ignored) {
                }
            }
            ws.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
            socket = null;
            return null;
        }

        @Override
        public void onError(WebSocket ws, Throwable error) {
            socket = null;
        }
    }

    /** Netflix's own pages (and its sign-in / payment pages): anything else is sent straight back. */
    static boolean leavesNetflix(String url) {
        if (url == null || !url.startsWith("http")) return false;
        try {
            String h = URI.create(url).getHost();
            if (h == null) return false;
            h = h.toLowerCase(java.util.Locale.ROOT);
            return !(h.equals("netflix.com") || h.endsWith(".netflix.com") || h.endsWith(".nflxext.com") || h.endsWith(".nflximg.net") || h.endsWith(".nflxvideo.net"));
        } catch (Throwable t) {
            return false;
        }
    }

    private static void handle(JsonObject m) throws Exception {
        if (m.has("id")) {
            CompletableFuture<JsonObject> f = WAITING.remove(m.get("id").getAsInt());
            if (f != null) f.complete(m.has("result") ? m.getAsJsonObject("result") : null);
            return;
        }
        String method = m.has("method") ? m.get("method").getAsString() : "";
        if ("Page.screencastFrame".equals(method)) {
            JsonObject p = m.getAsJsonObject("params");
            JsonObject ack = new JsonObject();
            ack.addProperty("sessionId", p.get("sessionId").getAsInt());
            OUT.execute(() -> send("Page.screencastFrameAck", ack));
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(p.get("data").getAsString())));
            if (img != null) {
                frame = img;
                status = "";
            }
        } else if ("Page.frameNavigated".equals(method) || "Page.navigatedWithinDocument".equals(method)) {
            JsonObject p = m.getAsJsonObject("params");
            JsonObject fr = p.has("frame") ? p.getAsJsonObject("frame") : null;
            if (fr != null && fr.has("parentId")) return;
            String url = fr != null ? fr.get("url").getAsString() : p.has("url") ? p.get("url").getAsString() : "";
            if (leavesNetflix(url)) {
                back();
                return;
            }
            watching = url.contains("/watch/");
            OUT.execute(() -> {
                try {
                    JsonObject h = send("Page.getNavigationHistory", new JsonObject()).get(1500, TimeUnit.MILLISECONDS);
                    if (h != null) canBack = h.get("currentIndex").getAsInt() > 0;
                } catch (Throwable ignored) {
                }
            });
        }
    }

    // ------------------------------------------------------------------ drawing

    /** Called on the render thread: gives back the picture of a closed Netflix. */
    static void tidy() {
        if (!freeTex) return;
        freeTex = false;
        if (tex != null && frame == null) {
            tex.destroy();
            tex = null;
        }
    }

    static PhoneGfx.Tex texture() {
        tidy();
        BufferedImage img = frame;
        if (img == null) return null;
        if (tex == null || tex.w != img.getWidth() || tex.h != img.getHeight()) {
            if (tex != null) tex.destroy();
            tex = new DynTex(img.getWidth(), img.getHeight());
        }
        tex.update(img);
        return tex.tex;
    }

    private static final class DynTex {
        final int w, h;
        final net.minecraft.class_1043 texture;
        final PhoneGfx.Tex tex;
        private BufferedImage last;
        private final int[] px;

        DynTex(int w, int h) {
            this.w = w;
            this.h = h;
            this.px = new int[w * h];
            this.texture = new net.minecraft.class_1043(() -> "Hook phone Netflix", new net.minecraft.class_1011(w, h, false)) {
                {
                    try {
                        this.field_63613 = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().method_75294(com.mojang.blaze3d.textures.FilterMode.LINEAR);
                    } catch (Throwable ignored) {
                    }
                }
            };
            net.minecraft.class_2960 id = net.minecraft.class_2960.method_60655("hook", "phone_netflix/" + System.nanoTime());
            net.minecraft.class_310.method_1551().method_1531().method_4616(id, this.texture);
            this.tex = new PhoneGfx.Tex(id, w, h);
        }

        void update(BufferedImage img) {
            if (img == this.last) return;
            this.last = img;
            img.getRGB(0, 0, this.w, this.h, this.px, 0, this.w);
            net.minecraft.class_1011 n = this.texture.method_4525();
            if (n == null) return;
            for (int i = 0; i < this.px.length; i++) {
                int c = this.px[i];
                this.px[i] = (c & 0xFF00FF00) | ((c >> 16) & 0xFF) | ((c & 0xFF) << 16);
            }
            try {
                org.lwjgl.system.MemoryUtil.memIntBuffer(n.method_67769(), this.px.length).put(this.px);
            } catch (Throwable t) {
                for (int y = 0, i = 0; y < this.h; y++) {
                    for (int x = 0; x < this.w; x++, i++) {
                        int c = this.px[i];
                        n.method_61941(x, y, (c & 0xFF00FF00) | ((c >> 16) & 0xFF) | ((c & 0xFF) << 16));
                    }
                }
            }
            this.texture.method_4524();
        }

        void destroy() {
            net.minecraft.class_310.method_1551().method_1531().method_4615(this.tex.id());
        }
    }

    // ------------------------------------------------------------------ input (CSS pixels; Netflix is a mouse site)

    private static void mouse(String type, double x, double y, String button, double wheelX, double wheelY) {
        if (!ready) return;
        JsonObject p = new JsonObject();
        p.addProperty("type", type);
        p.addProperty("x", x);
        p.addProperty("y", y);
        p.addProperty("button", button);
        p.addProperty("clickCount", "left".equals(button) ? 1 : 0);
        if ("mouseWheel".equals(type)) {
            p.addProperty("deltaX", wheelX);
            p.addProperty("deltaY", wheelY);
        }
        OUT.execute(() -> send("Input.dispatchMouseEvent", p));
    }

    private static double lastHx = -1, lastHy = -1;

    static void hover(double x, double y) {
        if (Math.abs(x - lastHx) < 1 && Math.abs(y - lastHy) < 1) return;
        lastHx = x;
        lastHy = y;
        mouse("mouseMoved", x, y, "none", 0, 0);
    }

    static void tap(double x, double y) {
        mouse("mouseMoved", x, y, "none", 0, 0);
        mouse("mousePressed", x, y, "left", 0, 0);
        mouse("mouseReleased", x, y, "left", 0, 0);
    }

    static void wheel(double x, double y, double dx, double dy) {
        mouse("mouseWheel", x, y, "none", dx, dy);
    }

    private static boolean fullscreenNow() {
        try {
            JsonObject p = new JsonObject();
            p.addProperty("expression", "!!(window.__hkWantFs||document.fullscreenElement)");
            p.addProperty("returnByValue", true);
            JsonObject r = send("Runtime.evaluate", p).get(1500, TimeUnit.MILLISECONDS);
            return r != null && r.has("result") && r.getAsJsonObject("result").has("value") && r.getAsJsonObject("result").get("value").getAsBoolean();
        } catch (Throwable t) {
            return land;
        }
    }

    /** Leaves full screen video (Esc, back): the phone turns upright again. */
    static void exitFullscreen() {
        land = false;
        if (!ready) return;
        OUT.execute(() -> {
            JsonObject p = new JsonObject();
            p.addProperty("expression", "window.__hkWantFs=false;try{(document.exitFullscreen||document.webkitExitFullscreen).call(document)}catch(e){}");
            send("Runtime.evaluate", p);
        });
    }

    static void evalForTest(String js) {
        if (!ready) return;
        OUT.execute(() -> {
            try {
                JsonObject p = new JsonObject();
                p.addProperty("expression", js);
                p.addProperty("returnByValue", true);
                p.addProperty("awaitPromise", true);
                System.out.println("CARTTEST PHONE nf eval " + send("Runtime.evaluate", p).get(5, TimeUnit.SECONDS));
            } catch (Throwable t) {
                System.out.println("CARTTEST PHONE nf eval failed " + t);
            }
        });
    }

    static void volume(float v) {
        if (ready) OUT.execute(PhoneNetflix::applyVolume);
    }

    /** Keeps every video at the phone's volume (Netflix's own slider would otherwise win). */
    private static void applyVolume() {
        if (!ready) return;
        float v = PhoneData.get().settings.volume;
        JsonObject p = new JsonObject();
        p.addProperty("expression", "(()=>{window.__hkVol=" + String.format(java.util.Locale.ROOT, "%.2f", v) + ";if(!window.__hkVolHook){window.__hkVolHook=1;"
            + "const P=HTMLMediaElement.prototype,dv=Object.getOwnPropertyDescriptor(P,'volume'),dm=Object.getOwnPropertyDescriptor(P,'muted');"
            + "const ap=m=>{const x=window.__hkVol;if(x==null)return;try{if(Math.abs(dv.get.call(m)-x)>0.001)dv.set.call(m,Math.max(0,Math.min(1,x)));if(dm.get.call(m)!==(x<=0.001))dm.set.call(m,x<=0.001)}catch(e){}};"
            + "Object.defineProperty(P,'volume',{configurable:true,get(){return this.__hkPv!=null?this.__hkPv:dv.get.call(this)},set(x){this.__hkPv=x;ap(this)}});"
            + "Object.defineProperty(P,'muted',{configurable:true,get(){return this.__hkPm!=null?this.__hkPm:dm.get.call(this)},set(x){this.__hkPm=x;ap(this)}});"
            + "for(const ev of ['play','playing','loadedmetadata','volumechange'])document.addEventListener(ev,e=>{if(e.target instanceof HTMLMediaElement)ap(e.target)},true);"
            + "window.__hkApVol=()=>document.querySelectorAll('video,audio').forEach(ap)}window.__hkApVol()})();" + APP_FEEL);
        send("Runtime.evaluate", p);
    }

    static void type(char c) {
        if (!ready) return;
        String s = String.valueOf(c);
        JsonObject down = new JsonObject();
        down.addProperty("type", "keyDown");
        down.addProperty("text", s);
        down.addProperty("unmodifiedText", s);
        down.addProperty("key", s);
        JsonObject up = new JsonObject();
        up.addProperty("type", "keyUp");
        up.addProperty("key", s);
        if (c == ' ') {
            for (JsonObject o : new JsonObject[]{down, up}) {
                o.addProperty("code", "Space");
                o.addProperty("windowsVirtualKeyCode", 32);
            }
        } else if (Character.isLetterOrDigit(c) && c < 128) {
            down.addProperty("windowsVirtualKeyCode", (int) Character.toUpperCase(c));
        }
        OUT.execute(() -> {
            send("Input.dispatchKeyEvent", down);
            send("Input.dispatchKeyEvent", up);
        });
    }

    static void paste(String text) {
        if (!ready || text == null || text.isEmpty()) return;
        JsonObject p = new JsonObject();
        p.addProperty("text", text.length() > 2000 ? text.substring(0, 2000) : text);
        OUT.execute(() -> send("Input.insertText", p));
    }

    /** A special key (GLFW code): arrows seek, Enter, Backspace, Tab... Returns false if the page has no use for it. */
    static boolean key(int glfw) {
        String key;
        int vk;
        String text = null;
        switch (glfw) {
            case 259 -> { key = "Backspace"; vk = 8; }
            case 261 -> { key = "Delete"; vk = 46; }
            case 257, 335 -> { key = "Enter"; vk = 13; text = "\r"; }
            case 258 -> { key = "Tab"; vk = 9; }
            case 262 -> { key = "ArrowRight"; vk = 39; }
            case 263 -> { key = "ArrowLeft"; vk = 37; }
            case 264 -> { key = "ArrowDown"; vk = 40; }
            case 265 -> { key = "ArrowUp"; vk = 38; }
            case 268 -> { key = "Home"; vk = 36; }
            case 269 -> { key = "End"; vk = 35; }
            default -> {
                return false;
            }
        }
        if (!ready) return true;
        JsonObject down = new JsonObject();
        down.addProperty("type", text != null ? "keyDown" : "rawKeyDown");
        down.addProperty("key", key);
        down.addProperty("code", key);
        down.addProperty("windowsVirtualKeyCode", vk);
        if (text != null) down.addProperty("text", text);
        JsonObject up = new JsonObject();
        up.addProperty("type", "keyUp");
        up.addProperty("key", key);
        up.addProperty("code", key);
        up.addProperty("windowsVirtualKeyCode", vk);
        OUT.execute(() -> {
            send("Input.dispatchKeyEvent", down);
            send("Input.dispatchKeyEvent", up);
        });
        return true;
    }

    /** Play / pause, ten seconds on / back: Netflix's own keyboard shortcuts (its player does not like direct seeking). */
    static void playPause() {
        type(' ');
    }

    static void seek(boolean forward) {
        key(forward ? 262 : 263);
    }

    static void back() {
        OUT.execute(() -> {
            try {
                JsonObject h = send("Page.getNavigationHistory", new JsonObject()).get(1500, TimeUnit.MILLISECONDS);
                if (h == null) return;
                int idx = h.get("currentIndex").getAsInt();
                JsonArray entries = h.getAsJsonArray("entries");
                if (idx <= 0) return;
                JsonObject e = new JsonObject();
                e.addProperty("entryId", entries.get(idx - 1).getAsJsonObject().get("id").getAsInt());
                send("Page.navigateToHistoryEntry", e);
            } catch (Throwable ignored) {
            }
        });
    }
}
