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
 * WhatsApp inside the Hook Phone. The real m.youtube.com runs windowless in the Chromium browser already installed on
 * this PC (Edge, Chrome or Brave), with its own profile under %LOCALAPPDATA%\HookVisuals\youtube-window; its picture is
 * streamed onto the phone and taps, scrolling and typing go back to the page. Signing in with Google happens in a
 * normal, separate window on Google's own page (HookVisuals never sees the password); the login stays in that private
 * profile. A built-in ad blocker hides ad slots, blocks ad servers and skips video ads. Light / dark follows the
 * phone's own setting.
 */
final class PhoneWhatsApp {
    static final String HOME = "https://web.whatsapp.com/";
    /** CSS size of the page (a tall, phone-shaped viewport). */
    static final int CSS_W = 400, CSS_H = 671; // the phone screen below the status bar, above the home-bar strip
    /** Turned sideways (full-screen video): the whole screen, no status bar. */
    static final int LAND_W = 660, LAND_H = 360;
    /** Sideways right now (the page has the landscape size). */
    static volatile boolean land;
    /** The page is showing a video full screen (WhatsApp's own full-screen button). */
    static volatile boolean fullscreen;
    /** Turned by hand (rotate key) while no video is full screen. */
    static volatile boolean manualLand;
    private static volatile boolean landApplied;

    static int cw() {
        return land ? LAND_W : CSS_W;
    }

    static int ch() {
        return land ? LAND_H : CSS_H;
    }
    /** Device pixels per CSS pixel: follows the size the page has on screen, so every page pixel is a screen pixel. */
    private static volatile float dpr = 2f, wantDpr = 2f;
    private static volatile long wantAt;

    /** The app view is this many screen pixels wide right now. */
    static void viewPixels(int px) {
        // exactly the pixels it covers on screen: drawn 1:1, every page pixel is one screen pixel (as sharp as it gets)
        float d = Math.max(0.5f, Math.min(4f, px / (float) cw()));
        if (Math.abs(d - wantDpr) * cw() >= 0.5f) {
            wantDpr = d;
            wantAt = System.currentTimeMillis();
        }
    }

    private static volatile String chromeMajor = "131";

    private static void userAgent(boolean desktop) {
        String major = chromeMajor;
        JsonObject ua = new JsonObject();
        ua.addProperty("userAgent", desktop
            ? "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + major + ".0.0.0 Safari/537.36"
            : "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + major + ".0.0.0 Mobile Safari/537.36");
        ua.addProperty("platform", desktop ? "Win32" : "Linux armv8l");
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
        meta.addProperty("platform", desktop ? "Windows" : "Android");
        meta.addProperty("platformVersion", desktop ? "15.0.0" : "14.0.0");
        meta.addProperty("architecture", desktop ? "x86" : "");
        meta.addProperty("model", desktop ? "" : "Pixel 8");
        meta.addProperty("mobile", !desktop);
        ua.add("userAgentMetadata", meta);
        send("Emulation.setUserAgentOverride", ua);
    }


    private static void metrics(float scale) {
        JsonObject metrics = new JsonObject();
        metrics.addProperty("width", cw());
        metrics.addProperty("height", ch());
        JsonObject orient = new JsonObject();
        orient.addProperty("type", land ? "landscapePrimary" : "portraitPrimary");
        orient.addProperty("angle", land ? 90 : 0);
        metrics.add("screenOrientation", orient);
        metrics.addProperty("deviceScaleFactor", scale);
        metrics.addProperty("mobile", false);
        send("Emulation.setDeviceMetricsOverride", metrics);
    }

    private static void screencast() {
        JsonObject sc = new JsonObject();
        sc.addProperty("format", "jpeg");
        sc.addProperty("quality", 100);
        sc.addProperty("maxWidth", Math.round(cw() * dpr));
        sc.addProperty("maxHeight", Math.round(ch() * dpr));
        sc.addProperty("everyNthFrame", 1);
        send("Page.startScreencast", sc);
    }

    /** Things that give a web page away (tap flashes, selection, scrollbars, bounce, new tabs): switched off. */
    private static final String APP_FEEL = "(()=>{const css='*{-webkit-tap-highlight-color:transparent!important;-webkit-user-select:none!important;user-select:none!important;-webkit-touch-callout:none!important}"
        + "input,textarea,[contenteditable]{-webkit-user-select:text!important;user-select:text!important}"
        + "::-webkit-scrollbar{display:none!important;width:0!important;height:0!important}"
        + "html,body{overscroll-behavior:none!important;scrollbar-width:none!important}';"
        + "const add=()=>{if(document.getElementById('hk-app'))return;const st=document.createElement('style');st.id='hk-app';st.textContent=css;(document.head||document.documentElement).appendChild(st)};"
        + "add();document.addEventListener('DOMContentLoaded',add);"
        + "window.open=(u)=>{if(u)location.href=u;return null};"
        + "document.addEventListener('click',e=>{const a=e.target.closest&&e.target.closest('a[target]');if(a)a.removeAttribute('target')},true);"
        + "document.addEventListener('contextmenu',e=>e.preventDefault(),true);"
        // the search page: the box is ready to type into at once, like in the app
        + "if(!window.__hkSearchWatch){window.__hkSearchWatch=setInterval(()=>{if(!location.pathname.startsWith('/search')){window.__hkSearch=null;return}if(/[?&]q=/.test(location.search)||window.__hkSearch===location.href)return;"
        + "const i=document.querySelector('input[type=search],input[name=q],input[placeholder]');if(i){window.__hkSearch=location.href;if(document.activeElement!==i){i.focus();i.click();}}},120)}"
        + "})()";

    static volatile String status = "";
    static volatile String problem;
    static volatile boolean ready;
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
    /** Input goes out in order on one thread. */
    private static final ExecutorService OUT = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Hook Phone WhatsApp input");
        t.setDaemon(true);
        return t;
    });

    private static DynTex tex;

    private PhoneWhatsApp() {
    }

    // ------------------------------------------------------------------ lifecycle

    /** The visible sign-in window (same private profile, so the login is kept). */
    private static volatile Process loginWindow;
    private static volatile boolean canBack;

    /** Set from the moment "Log in" is pressed until the sign-in window is closed: the phone picture stays off. */
    private static volatile boolean loginBusy;

    static boolean loggingIn() {
        Process p = loginWindow;
        return loginBusy || p != null && p.isAlive();
    }

    static boolean canGoBack() {
        return canBack;
    }

    private static Path profile() {
        String base = System.getenv("LOCALAPPDATA");
        // self-tests use their own profile, so they never touch the user's saved WhatsApp login
        String name = System.getProperty("hook.carttest") != null ? "whatsapp-window-test" : "whatsapp-window";
        return base == null ? Path.of(System.getProperty("user.home"), ".hookvisuals", name) : Path.of(base, "HookVisuals", name);
    }

    /**
     * Sign-in happens in a normal, separate WhatsApp window that uses the same private profile, so the login is saved and
     * the phone is signed in afterwards. The phone's own picture is closed meanwhile (a profile can only be open once).
     */
    static void openLogin() {
        if (loggingIn()) return;
        if (System.getProperty("hook.carttest") != null) { // the self-test never opens windows on the desktop
            System.out.println("CARTTEST PHONE (would open the Google sign-in window)");
            return;
        }
        loginBusy = true; // from now on nothing restarts the hidden WhatsApp (it would take the window over)
        frame = null;
        Thread t = new Thread(() -> {
            try {
                stop();
                Thread w = worker;
                if (w != null) w.join(4000L);
                // the profile can be open only once: wait until the hidden browser has really let go of it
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
                    fail("WhatsApp needs Microsoft Edge, Chrome or Brave installed on this PC.");
                    return;
                }
                Files.createDirectories(profile());
                long started = System.currentTimeMillis();
                Process p = new ProcessBuilder(browser, "--user-data-dir=" + profile().toAbsolutePath(), "--app=https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F",
                    "--window-size=500,860", "--window-position=120,60", "--new-window", "--no-first-run", "--no-default-browser-check", "--disable-sync")
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
                loginWindow = p;
                p.waitFor();
                // a browser that ends at once handed the window to another copy that still had the profile open
                if (System.currentTimeMillis() - started < 2500L) {
                    fail("The sign-in window could not open. Close WhatsApp on the phone, wait a moment and press Log in again.");
                }
            } catch (Exception e) {
                fail("Could not open the Google sign-in window.");
            } finally {
                loginWindow = null;
                loginBusy = false;
                frame = null;
            }
        }, "Hook Phone WhatsApp sign-in");
        t.setDaemon(true);
        t.start();
    }

    /** Google's sign-in pages: they always open in the real sign-in window. */
    private static void openOutside(String url) {
        if (url == null || !url.startsWith("https://") || System.getProperty("hook.carttest") != null) return;
        try {
            new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start();
        } catch (Throwable ignored) {
        }
    }

    static boolean leavesWhatsApp(String url) {
        if (url == null || !url.startsWith("http")) return false;
        try {
            String h = java.net.URI.create(url).getHost();
            if (h == null) return false;
            h = h.toLowerCase(java.util.Locale.ROOT);
            return !(h.equals("whatsapp.com") || h.endsWith(".whatsapp.com") || h.endsWith(".whatsapp.net"));
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean isSignInSite(String url) {
        String u = url.toLowerCase(java.util.Locale.ROOT);
        return u.startsWith("https://accounts.google.") || u.startsWith("https://accounts.youtube.com") || u.contains("youtube.com/signin");
    }

    static void cancelLogin() {
        Process p = loginWindow;
        if (p != null) {
            p.descendants().forEach(ProcessHandle::destroy);
            p.destroy();
        }
    }

    private static volatile boolean closeRequested;

    /** The app was left: WhatsApp shuts down completely (its worker closes the browser; the login stays saved). */
    static void close() {
        closeRequested = true;
    }

    /** Called every frame the WhatsApp app is on screen. */
    static synchronized void shown() {
        shownAt = System.currentTimeMillis();
        if (loggingIn()) return;
        if (worker == null || !worker.isAlive()) {
            if (problem != null && System.currentTimeMillis() - failedAt < 8000L) return;
            problem = null;
            closeRequested = false;
            land = fullscreen = manualLand = landApplied = false; // a fresh start is upright
            worker = new Thread(PhoneWhatsApp::run, "Hook Phone WhatsApp");
            worker.setDaemon(true);
            worker.start();
        } else if (ready && !streaming) {
            OUT.execute(PhoneWhatsApp::resume);
        }
    }

    private static volatile long failedAt;

    static synchronized void retry() {
        failedAt = 0;
        problem = null;
    }

    private static void fail(String why) {
        problem = why;
        failedAt = System.currentTimeMillis();
    }

    private static void run() {
        try {
            String browser = hook.utils.BrowserWindow.browserPath();
            if (browser == null) {
                fail("WhatsApp needs Microsoft Edge, Chrome or Brave installed on this PC.");
                return;
            }
            status = "Starting WhatsApp…";
            Path profile = profile();
            Files.createDirectories(profile);
            Path portFile = profile.resolve("DevToolsActivePort");
            Files.deleteIfExists(portFile);
            // windowless: the browser draws only into the phone, nothing opens on the desktop or the taskbar
            List<String> cmd = new ArrayList<>(List.of(browser,
                "--headless=new",
                "--user-data-dir=" + profile.toAbsolutePath(),
                "--remote-debugging-address=127.0.0.1",
                "--remote-debugging-port=0",
                "--window-size=" + CSS_W + "," + CSS_H,
                "--no-first-run", "--no-default-browser-check", "--disable-sync",
                "--autoplay-policy=no-user-gesture-required",
                "--disable-renderer-backgrounding",
                "--disable-background-timer-throttling",
                "about:blank"));
            if (System.getProperty("hook.carttest") != null) cmd.add(cmd.size() - 1, "--mute-audio"); // self-tests are silent
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            Process proc = pb.start();
            synchronized (PhoneWhatsApp.class) {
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
                fail("WhatsApp did not start. Try again in a moment.");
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
                fail("WhatsApp did not open.");
                stop();
                return;
            }
            status = "Loading WhatsApp…";
            socket = HTTP.newWebSocketBuilder().buildAsync(URI.create(wsUrl), new Listener()).get(8, TimeUnit.SECONDS);
            send("Page.enable", new JsonObject());
            dpr = wantDpr;
            metrics(dpr);
            JsonObject early = new JsonObject();
            early.addProperty("source", APP_FEEL);
            send("Page.addScriptToEvaluateOnNewDocument", early);
            JsonObject ads = new JsonObject();
            ads.addProperty("source", WA_FEEL);
            send("Page.addScriptToEvaluateOnNewDocument", ads);
            send("Network.enable", new JsonObject());
            JsonObject blocked = new JsonObject();
            JsonArray list = new JsonArray();
            for (String b : BLOCKED) list.add(b);
            blocked.add("urls", list);
            send("Network.setBlockedURLs", blocked);
            themeDark = null;
            applyTheme();
            JsonObject ver = send("Browser.getVersion", new JsonObject()).get(3, TimeUnit.SECONDS);
            String major = "131";
            if (ver != null && ver.has("product")) {
                String prod = ver.get("product").getAsString();
                int slash = prod.indexOf('/');
                if (slash > 0) major = prod.substring(slash + 1).split("\\.")[0];
            }
            chromeMajor = major;
            userAgent(true);
            grantNotifications();
            JsonObject nav = new JsonObject();
            nav.addProperty("url", HOME);
            send("Page.navigate", nav);
            JsonObject focusEm = new JsonObject();
            focusEm.addProperty("enabled", true);
            send("Emulation.setFocusEmulationEnabled", focusEm);
            ready = true;
            resume();
            // WhatsApp only lives while its app is on screen: leaving the app (or the phone) closes it completely
            int n = 0;
            while (proc.isAlive() && socket != null && !closeRequested) {
                Thread.sleep(150L);
                long away = System.currentTimeMillis() - shownAt;
                if (away > KEEP_MS) break;
                // not on screen: no picture, and WhatsApp sees the window as "away" so it sends its message notifications
                if (away > 1200L && streaming) background();
                if (n++ % 4 == 0) applyVolume(); // new videos start at full volume: keep them at the phone's volume
                // sharp at any phone size: once the size on screen settles, render the page at that resolution
                boolean wantLand = fullscreen || manualLand;
                if (wantLand != landApplied) {
                    // turned sideways or back: the page gets the new shape at once
                    landApplied = wantLand;
                    land = wantLand;
                    metrics(dpr);
                    if (streaming) {
                        send("Page.stopScreencast", new JsonObject());
                        screencast();
                    }
                } else if (Math.abs(wantDpr - dpr) * cw() >= 0.5f && System.currentTimeMillis() - wantAt > 350L) {
                    dpr = wantDpr;
                    metrics(dpr);
                    if (streaming) {
                        send("Page.stopScreencast", new JsonObject());
                        screencast();
                    }
                }
            }
        } catch (Throwable t) {
            if (problem == null) fail("WhatsApp stopped unexpectedly.");
        }
        stop();
    }

    /** After the app is left WhatsApp keeps running this long, so new messages still pop up in game. */
    static final long KEEP_MS = 15L * 60L * 1000L;

    private static void focus(boolean on) {
        JsonObject f = new JsonObject();
        f.addProperty("enabled", on);
        send("Emulation.setFocusEmulationEnabled", f);
    }

    private static void background() {
        streaming = false;
        send("Page.stopScreencast", new JsonObject());
        focus(false);
    }

    private static void grantNotifications() {
        JsonObject g = new JsonObject();
        g.addProperty("origin", "https://web.whatsapp.com");
        JsonArray perms = new JsonArray();
        perms.add("notifications");
        g.add("permissions", perms);
        send("Browser.grantPermissions", g);
    }

    private static void resume() {
        if (streaming || !ready) return;
        streaming = true;
        focus(true);
        JsonObject life = new JsonObject();
        life.addProperty("state", "active");
        send("Page.setWebLifecycleState", life);
        screencast();
    }

    /** Stops the picture and freezes the page (videos stop playing) while the app is closed. */
    private static void pause() {
        streaming = false;
        send("Page.stopScreencast", new JsonObject());
        JsonObject life = new JsonObject();
        life.addProperty("state", "frozen");
        send("Page.setWebLifecycleState", life);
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
    }

    /** Closes WhatsApp and deletes its private browser profile (login, cookies, cache) from this PC. */
    static boolean signOut() {
        cancelLogin();
        stop();
        try {
            Thread.sleep(800L);
            Path profile = profile(); // in self-tests: the test profile, never the real login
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
        Runtime.getRuntime().addShutdownHook(new Thread(PhoneWhatsApp::stop, "Hook Phone WhatsApp close"));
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
            // a link from a chat: it opens in the normal browser, the phone stays on WhatsApp
            if (leavesWhatsApp(url)) {
                back();
                openOutside(url);
                return;
            }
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

    /** The newest picture of the page as a texture (one reused texture, updated in place). */
    static PhoneGfx.Tex texture() {
        BufferedImage img = frame;
        if (img == null) return null;
        if (tex == null || tex.w != img.getWidth() || tex.h != img.getHeight()) {
            if (tex != null) tex.destroy();
            tex = new DynTex(img.getWidth(), img.getHeight());
        }
        tex.update(img);
        return tex.tex;
    }

    /** One dynamic texture of a fixed size that gets new pixels instead of being re-created. */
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
            // smooth (linear) sampling: the page is rendered a bit bigger than it is shown and scaled down cleanly,
            // instead of Minecraft's blocky nearest-pixel look
            this.texture = new net.minecraft.class_1043(() -> "Hook phone WhatsApp", new net.minecraft.class_1011(w, h, false)) {
                {
                    try {
                        this.field_63613 = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().method_75294(com.mojang.blaze3d.textures.FilterMode.LINEAR);
                    } catch (Throwable ignored) {
                    }
                }
            };
            net.minecraft.class_2960 id = net.minecraft.class_2960.method_60655("hook", "phone_youtube/" + System.nanoTime());
            net.minecraft.class_310.method_1551().method_1531().method_4616(id, this.texture);
            this.tex = new PhoneGfx.Tex(id, w, h);
        }

        void update(BufferedImage img) {
            if (img == this.last) return;
            this.last = img;
            img.getRGB(0, 0, this.w, this.h, this.px, 0, this.w);
            net.minecraft.class_1011 n = this.texture.method_4525();
            if (n == null) return;
            // ARGB -> the image's ABGR, copied in one go (big pages at full resolution)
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

    // ------------------------------------------------------------------ input (coordinates are CSS pixels)

    private static void mouse(String type, double x, double y, String button, double wheelY) {
        if (!ready) return;
        JsonObject p = new JsonObject();
        p.addProperty("type", type);
        p.addProperty("x", x);
        p.addProperty("y", y);
        p.addProperty("button", button);
        p.addProperty("clickCount", "left".equals(button) ? 1 : 0);
        if ("mouseWheel".equals(type)) {
            p.addProperty("deltaX", 0);
            p.addProperty("deltaY", wheelY);
        }
        OUT.execute(() -> send("Input.dispatchMouseEvent", p));
    }

    static void hover(double x, double y) {
        mouse("mouseMoved", x, y, "none", 0);
    }

    static void tap(double x, double y) {
        mouse("mouseMoved", x, y, "none", 0);
        mouse("mousePressed", x, y, "left", 0);
        mouse("mouseReleased", x, y, "left", 0);
    }

    static void wheel(double x, double y, double dy) {
        mouse("mouseWheel", x, y, "none", dy);
    }

    private static void touchNow(String type, double x, double y) {
        JsonObject p = new JsonObject();
        p.addProperty("type", type);
        JsonArray pts = new JsonArray();
        if (!"touchEnd".equals(type)) {
            JsonObject pt = new JsonObject();
            pt.addProperty("x", x);
            pt.addProperty("y", y);
            pt.addProperty("id", 1);
            pts.add(pt);
        }
        p.add("touchPoints", pts);
        send("Input.dispatchTouchEvent", p);
    }

    /** Test only: runs a script in the page and prints its result. */
    static void evalForTest(String js) {
        if (!ready) return;
        OUT.execute(() -> {
            try {
                JsonObject p = new JsonObject();
                p.addProperty("expression", js);
                p.addProperty("returnByValue", true);
                System.out.println("CARTTEST PHONE eval " + send("Runtime.evaluate", p).get(3, TimeUnit.SECONDS));
            } catch (Throwable t) {
                System.out.println("CARTTEST PHONE eval failed " + t);
            }
        });
    }

    /** The phone's volume buttons: WhatsApp's sound follows them. */
    static void volume(float v) {
        if (ready) OUT.execute(PhoneWhatsApp::applyVolume);
    }

    /** Runs a bit of script as if the user had tapped (so play / full screen are allowed). */
    static void run(String js) {
        if (!ready) return;
        OUT.execute(() -> {
            JsonObject p = new JsonObject();
            p.addProperty("expression", js);
            p.addProperty("userGesture", true);
            send("Runtime.evaluate", p);
        });
    }

    /**
     * Turns the phone: a video page goes full screen (and with it sideways); full screen ends and it turns back.
     * Anywhere else the page just turns.
     */
    static void rotate() {
        if (!ready) return;
        if (fullscreen || land) {
            manualLand = false;
            fullscreen = false;
            run("window.__hkWantFs=false;document.documentElement.classList.remove('hk-land');try{(document.exitFullscreen||document.webkitExitFullscreen).call(document)}catch(e){}");
            return;
        }
        run("(()=>{const el=document.querySelector('#player-container-id,.player-container,#movie_player,.html5-video-player');"
            + "if(el&&/^.(watch|shorts)/.test(location.pathname)){try{const r=(el.requestFullscreen||el.webkitRequestFullscreen).call(el);if(r&&r.catch)r.catch(()=>{})}catch(e){}}})()");
        // no video page: turn the page itself
        OUT.execute(() -> {
            try {
                Thread.sleep(700L);
            } catch (InterruptedException ignored) {
            }
            if (!fullscreen) manualLand = true;
        });
    }

    /** A chat is open (Esc closes it first, then the app). */
    static volatile boolean chatOpen;
    /** Signed in (the chat list is there), or still showing the QR code. */
    static volatile boolean linked;

    private static void applyVolume() {
        if (!ready) return;
        applyTheme();
        JsonObject p = new JsonObject();
        p.addProperty("expression", WA_FEEL + ";" + APP_FEEL + ";(()=>{const n=(window.__hkNotes||[]).splice(0,20);"
            + "return JSON.stringify({n:n,chat:!!document.querySelector('#main'),linked:!!document.querySelector('#side,#pane-side')})})()");
        p.addProperty("returnByValue", true);
        send("Runtime.evaluate", p).thenAccept(r -> {
            try {
                JsonObject o = JsonParser.parseString(r.getAsJsonObject("result").get("value").getAsString()).getAsJsonObject();
                chatOpen = o.get("chat").getAsBoolean();
                linked = o.get("linked").getAsBoolean();
                // new WhatsApp messages: the same pop-up as Hook Phone messages
                for (JsonElement e : o.getAsJsonArray("n")) {
                    JsonObject m = e.getAsJsonObject();
                    String title = m.get("t").getAsString(), body = m.get("b").getAsString();
                    if (title.isBlank() && body.isBlank()) continue;
                    PhoneNet.banners.add(new PhoneNet.Banner(null, title.isBlank() ? "WhatsApp" : title, body, "whatsapp", System.currentTimeMillis()));
                }
            } catch (Throwable ignored) {
            }
        });
    }

    /** Light or dark like the phone (WhatsApp follows the device theme). */
    private static volatile Boolean themeDark;

    private static void applyTheme() {
        boolean dark = PhoneData.get().settings.dark;
        if (themeDark != null && themeDark == dark) return;
        themeDark = dark;
        JsonObject media = new JsonObject();
        JsonArray features = new JsonArray();
        JsonObject f = new JsonObject();
        f.addProperty("name", "prefers-color-scheme");
        f.addProperty("value", dark ? "dark" : "light");
        features.add(f);
        media.add("features", features);
        send("Emulation.setEmulatedMedia", media);
    }

    /**
     * The ad blocker. Ad slots in lists and under videos are hidden, ad servers are blocked (see BLOCKED), and a video
     * ad that still starts is muted, skipped with WhatsApp's own skip button or run to its end at once.
     */
    /**
     * WhatsApp on a phone-sized screen: one column at a time (the chat list, or the open chat filling the screen),
     * and its message notifications are caught so they can pop up in game.
     */
    static final String WA_FEEL = "(()=>{if(!window.__hkWa){window.__hkWa=1;window.__hkNotes=[];const N=function(t,o){try{window.__hkNotes.push({t:String(t||''),b:String((o&&o.body)||'')})}catch(e){}this.close=()=>{};this.addEventListener=()=>{};};N.permission='granted';N.requestPermission=(cb)=>{if(cb)cb('granted');return Promise.resolve('granted')};try{Object.defineProperty(window,'Notification',{value:N,configurable:true,writable:true})}catch(e){window.Notification=N}try{ServiceWorkerRegistration.prototype.showNotification=function(t,o){window.__hkNotes.push({t:String(t||''),b:String((o&&o.body)||'')});return Promise.resolve()}}catch(e){}}const root=document.head||document.documentElement;if(root&&!document.getElementById('hk-wa')){const st=document.createElement('style');st.id='hk-wa';st.textContent='html,body{overflow-x:hidden!important;min-width:0!important;max-width:100vw!important}'+'html.hk-chat [data-hk-side]{display:none!important}html.hk-list [data-hk-main]{display:none!important}[data-hk-rail]{display:none!important}'+'[data-hk-col]{flex:1 1 100%!important;max-width:100vw!important;width:100vw!important;min-width:0!important}'+'[data-hk-fit]{min-width:0!important;max-width:100%!important;box-sizing:border-box!important}';root.appendChild(st)}const W=innerWidth;if(document.body){const q=[document.body];let n=0;while(q.length&&n<1500){const e=q.shift();n++;const lim=Math.min(W,e.clientWidth||W)+1;for(const c of e.children){const r=c.getBoundingClientRect();if(r.width>lim){if(!c.hasAttribute('data-hk-fit'))c.setAttribute('data-hk-fit','');q.push(c)}else if(r.width>=W*0.6||c.scrollWidth>c.clientWidth+1&&c.clientWidth>40)q.push(c)}}}const side=document.querySelector('#side');const main=document.querySelector('#main');if(side){let c=side;while(c.parentElement&&c.parentElement!==document.body){const pr=c.parentElement;const kids=[...pr.children].filter(k=>k.getBoundingClientRect().width>0||k.hasAttribute('data-hk-col')||k.hasAttribute('data-hk-rail'));if(kids.length>1)break;c=pr}const box=c.parentElement;if(box){c.setAttribute('data-hk-side','');c.setAttribute('data-hk-col','');for(const o of box.children){if(o===c)continue;if(o.hasAttribute('data-hk-col')||o.hasAttribute('data-hk-rail'))continue;const r=o.getBoundingClientRect();if(r.width<=0)continue;if(r.width<90&&r.left<c.getBoundingClientRect().left)o.setAttribute('data-hk-rail','');else{o.setAttribute('data-hk-main','');o.setAttribute('data-hk-col','')}}}}document.documentElement.classList.toggle('hk-chat',!!main);document.documentElement.classList.toggle('hk-list',!!side&&!main);return document.documentElement.scrollWidth})()";

    /** Nothing is blocked for WhatsApp. */
    private static final String[] BLOCKED = {};


    /** Finger input (the page is in phone mode): type is touchStart, touchMove or touchEnd. */
    static void touch(String type, double x, double y) {
        if (!ready) return;
        JsonObject p = new JsonObject();
        p.addProperty("type", type);
        JsonArray pts = new JsonArray();
        if (!"touchEnd".equals(type)) {
            JsonObject pt = new JsonObject();
            pt.addProperty("x", x);
            pt.addProperty("y", y);
            pt.addProperty("id", 1);
            pts.add(pt);
        }
        p.add("touchPoints", pts);
        OUT.execute(() -> send("Input.dispatchTouchEvent", p));
    }

    /** A typed character, sent as a real key press so the page's own shortcuts (space = pause) work too. */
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

    /** A special key (GLFW code). Returns false if the page has no use for it. */
    static boolean key(int glfw) {
        String key;
        int vk;
        String text = null;
        switch (glfw) {
            case 256 -> { key = "Escape"; vk = 27; }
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


    /** Goes one page back inside WhatsApp (in the background). */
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

    static void home() {
        JsonObject p = new JsonObject();
        p.addProperty("url", HOME);
        OUT.execute(() -> send("Page.navigate", p));
    }
}
