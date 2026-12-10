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

    /** An incoming WhatsApp call: who calls (null = none), since when, and whether the phone should open WhatsApp. */
    static volatile String callFrom;
    static volatile long callAt;
    static volatile boolean callLaunch;
    private static volatile long lastWarm;

    /**
     * Called every tick: a linked WhatsApp runs in the background from the start of the game (no picture, like a
     * phone in the pocket), so its messages and calls pop up even if the app was never opened.
     */
    static void keepAlive() {
        if (System.getProperty("hook.carttest") != null) return;
        PhoneData d = PhoneData.get();
        if (!d.settings.waLinked || !d.settings.installed.contains("whatsapp")) return;
        if (net.minecraft.class_310.method_1551().field_1687 == null) return;
        long now = System.currentTimeMillis();
        if (now - lastWarm < 60000L) return;
        synchronized (PhoneWhatsApp.class) {
            if (worker != null && worker.isAlive() || loggingIn()) return;
            if (problem != null && now - failedAt < 8000L) return;
            lastWarm = now;
            shownAt = now - 5000L; // starts hidden
            problem = null;
            closeRequested = false;
            land = fullscreen = manualLand = landApplied = false;
            worker = new Thread(PhoneWhatsApp::run, "Hook Phone WhatsApp");
            worker.setDaemon(true);
            worker.start();
        }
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
                if (away > KEEP_MS && !PhoneData.get().settings.waLinked) break; // linked: runs like on a real phone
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
        perms.add("audioCapture"); // calls: the microphone is allowed at once, no question on the phone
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
        PhoneData.get().settings.waLinked = false;
        PhoneData.get().changed();
        callFrom = null;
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
    /** Gives back the page picture once the app has shut down (render thread; several MB of memory). */
    static void tidy() {
        if (tex != null && frame == null) {
            tex.destroy();
            tex = null;
        }
    }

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
        PhoneData.Settings set = PhoneData.get().settings;
        String devs = "window.__hkMic=" + new com.google.gson.JsonPrimitive(set.micDevice == null ? "" : set.micDevice)
            + ";window.__hkSpk=" + new com.google.gson.JsonPrimitive(set.speakerDevice == null ? "" : set.speakerDevice)
            + ";try{window.__hkDev&&window.__hkDev()}catch(e){};";
        p.addProperty("expression", WA_FEEL + ";" + APP_FEEL + ";" + devs + "(()=>{const n=(window.__hkNotes||[]).splice(0,20);"
            + "const bk=!!window.__hkBackReq;window.__hkBackReq=0;"
            + "const cl=(()=>{try{return window.__hkCall?window.__hkCall():''}catch(e){return ''}})();"
            + "return JSON.stringify({n:n,back:bk,call:cl,qr:location.pathname.indexOf('login')>=0,chat:!!document.querySelector('#main'),linked:!!document.querySelector('#side,#pane-side')})})()");
        p.addProperty("returnByValue", true);
        send("Runtime.evaluate", p).thenAccept(r -> {
            try {
                JsonObject o = JsonParser.parseString(r.getAsJsonObject("result").get("value").getAsString()).getAsJsonObject();
                chatOpen = o.get("chat").getAsBoolean();
                linked = o.get("linked").getAsBoolean();
                PhoneData pd = PhoneData.get();
                boolean qr = o.has("qr") && o.get("qr").getAsBoolean();
                if (linked && !pd.settings.waLinked || qr && pd.settings.waLinked) {
                    pd.settings.waLinked = linked;
                    pd.changed();
                }
                boolean quiet = pd.settings.dnd || !pd.settings.banners;
                // an incoming WhatsApp call: a call pop-up in game, and the phone opens WhatsApp to answer
                String call = o.has("call") ? o.get("call").getAsString() : "";
                if (!call.isEmpty() && callFrom == null) {
                    callFrom = call;
                    callAt = System.currentTimeMillis();
                    callLaunch = true;
                    if (!quiet && pd.settings.sounds) PhoneSounds.message();
                } else if (call.isEmpty() && callFrom != null) {
                    callFrom = null;
                }
                // the back arrow in the chat header: a real Esc closes the chat, like the phone's back button
                if (o.has("back") && o.get("back").getAsBoolean()) key(256);
                // new WhatsApp messages: the same pop-up as Hook Phone messages
                for (JsonElement e : o.getAsJsonArray("n")) {
                    JsonObject m = e.getAsJsonObject();
                    String title = m.get("t").getAsString(), body = m.get("b").getAsString();
                    if (title.isBlank() && body.isBlank()) continue;
                    if (callFrom != null && (body.toLowerCase().contains("anruf") || body.toLowerCase().contains("call"))) continue; // the call pop-up shows it
                    if (!pd.settings.previews) body = "New message";
                    PhoneNet.banners.add(new PhoneNet.Banner(null, title.isBlank() ? "WhatsApp" : title, body, "whatsapp", System.currentTimeMillis(), title.isBlank() ? null : title));
                    while (PhoneNet.banners.size() > 6) PhoneNet.banners.poll();
                    if (!quiet && pd.settings.sounds) PhoneSounds.message();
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
    static final String WA_FEEL = "(()=>{if(!window.__hkWa){window.__hkWa=1;window.__hkNotes=[];\n"
        + "const N=function(t,o){try{window.__hkNotes.push({t:String(t||''),b:String((o&&o.body)||'')})}catch(e){}this.close=()=>{};this.addEventListener=()=>{};};\n"
        + "N.permission='granted';N.requestPermission=(cb)=>{if(cb)cb('granted');return Promise.resolve('granted')};\n"
        + "try{Object.defineProperty(window,'Notification',{value:N,configurable:true,writable:true})}catch(e){window.Notification=N}\n"
        + "try{ServiceWorkerRegistration.prototype.showNotification=function(t,o){window.__hkNotes.push({t:String(t||''),b:String((o&&o.body)||'')});return Promise.resolve()}}catch(e){}\n"
        + "try{const md=navigator.mediaDevices;if(md&&!md.__hk){md.__hk=1;const orig=md.getUserMedia.bind(md);\n"
        + "const pick=async(kind,name)=>{if(!name)return null;const n=name.toLowerCase().trim();const ds=(await md.enumerateDevices()).filter(d=>d.kind===kind&&d.label);const L=d=>d.label.toLowerCase().trim();\n"
        + "const f=ds.find(d=>L(d)===n)||ds.find(d=>L(d).startsWith(n)||n.startsWith(L(d)))||ds.find(d=>L(d).includes(n)||n.includes(L(d)));return f?f.deviceId:null};\n"
        + "window.__hkPick=pick;\n"
        + "md.getUserMedia=async c=>{try{if(c&&c.audio&&window.__hkMic){const id=await pick('audioinput',window.__hkMic);if(id){c=Object.assign({},c);c.audio=Object.assign({},typeof c.audio==='object'?c.audio:{},{deviceId:{exact:id}})}}}catch(e){}return orig(c)}}}catch(e){}\n"
        + "window.__hkDev=()=>{if(!window.__hkPick||window.__hkSpkBusy)return;window.__hkSpkBusy=1;window.__hkPick('audiooutput',window.__hkSpk||'').then(id=>{id=id||'';for(const m of document.querySelectorAll('audio,video'))if(m.setSinkId&&m.sinkId!==id)m.setSinkId(id).catch(()=>{})}).catch(()=>{}).finally(()=>{window.__hkSpkBusy=0})};\n"
        + "const lab=b=>((b.getAttribute('aria-label')||'')+' '+(b.getAttribute('title')||'')+' '+(b.textContent||'')).trim().toLowerCase();\n"
        + "window.__hkAcc=()=>{for(const b of document.querySelectorAll('button,[role=button]')){if(!/(annehmen|accept|abnehmen|answer)/.test(lab(b)))continue;let c=b.parentElement;for(let i=0;i<8&&c;i++,c=c.parentElement){if([...c.querySelectorAll('button,[role=button]')].some(x=>x!==b&&/(ablehnen|decline|reject|auflegen)/.test(lab(x))))return b}}return null};\n"
        + "window.__hkCall=()=>{const b=window.__hkAcc();if(!b)return '';let c=b.parentElement;for(let i=0;i<8&&c;i++,c=c.parentElement)if([...c.querySelectorAll('button,[role=button]')].some(x=>x!==b&&/(ablehnen|decline|reject|auflegen)/.test(lab(x))))break;\n"
        + "const t=((c&&c.innerText)||'').split('\\n').map(x=>x.trim()).filter(x=>x&&!/(annehmen|ablehnen|accept|decline|reject|stumm|mute|nachricht|message|whatsapp|anruf|call|video)/i.test(x));return (t[0]||'WhatsApp').slice(0,60)};\n"
        + "window.__hkFit=function(){\n"
        + "const root=document.head||document.documentElement;if(!root)return 0;\n"
        + "if(!document.getElementById('hk-wa')){const st=document.createElement('style');st.id='hk-wa';st.textContent=\n"
        + "'html,body{overflow-x:hidden!important;min-width:0!important;max-width:100vw!important}'+\n"
        + "'#app,#app>div,#app>div>div{min-width:0!important;max-width:100vw!important}'+\n"
        + "'[data-hk-off],[data-hk-rail]{display:none!important}'+\n"
        + "'[data-hk-box]{display:flex!important;flex-direction:row!important;min-width:0!important;max-width:100vw!important}'+\n"
        + "'[data-hk-box]>[data-hk-col]{grid-column:auto!important;grid-row:auto!important}'+\n"
        + "'[data-hk-col]{flex:1 1 100%!important;max-width:100vw!important;width:100vw!important;min-width:0!important;left:0!important;right:auto!important;box-sizing:border-box!important}'+\n"
        + "'html.hk-tabs.hk-list [data-hk-col]{padding-bottom:66px!important}'+\n"
        + "'html{--hk-bg:#fff;--hk-ln:rgba(0,0,0,.08);--hk-fg:#54656f;--hk-on:#111b21;--hk-pill:#d9fdd3;--hk-ion:#0a5c36;--hk-bd:#fff}'+\n"
        + "'html.hk-dark{--hk-bg:#111b21;--hk-ln:rgba(255,255,255,.07);--hk-fg:#aebac1;--hk-on:#e9edef;--hk-pill:#103529;--hk-ion:#d9fdd3;--hk-bd:#111b21}'+\n"
        + "'html.hk-list #side header h1{font-size:0!important;letter-spacing:0!important}html.hk-list #side header h1:after{content:\"WhatsApp\";font-size:22px;font-weight:700;letter-spacing:-.2px;color:#1daa61}'+\n"
        + "'[data-hk-fit]{min-width:0!important;max-width:100%!important;box-sizing:border-box!important}'+\n"
        + "'#pane-side,[data-hk-col]{overflow-x:hidden!important}'+\n"
        + "'#hk-wtabs{display:none;position:fixed;left:0;right:0;bottom:0;height:66px;z-index:9990;align-items:stretch;justify-content:space-around;padding:0 4px 2px;background:var(--hk-bg);border-top:1px solid var(--hk-ln);box-sizing:border-box;-webkit-user-select:none;user-select:none}'+\n"
        + "'html.hk-tabs.hk-list #hk-wtabs{display:flex}'+\n"
        + "'#hk-wtabs>div{flex:1 1 0;min-width:0;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:4px;cursor:pointer;color:var(--hk-fg);position:relative}'+\n"
        + "'#hk-wtabs .ic{width:58px;height:30px;border-radius:15px;display:flex;align-items:center;justify-content:center;transition:background-color .18s ease,color .18s ease}'+\n"
        + "'#hk-wtabs .on .ic{background:var(--hk-pill);color:var(--hk-ion)}'+\n"
        + "'#hk-wtabs .ic>*{display:flex;align-items:center;justify-content:center}#hk-wtabs svg{width:22px!important;height:22px!important}#hk-wtabs img{width:24px!important;height:24px!important;border-radius:50%;object-fit:cover}'+\n"
        + "'#hk-wtabs .lb{font-size:11.5px;line-height:14px;font-weight:500;max-width:100%;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;padding:0 2px;box-sizing:border-box}'+\n"
        + "'#hk-wtabs .on .lb{font-weight:700;color:var(--hk-on)}'+\n"
        + "'#hk-wtabs .bd{position:absolute;top:7px;left:calc(50% + 5px);min-width:18px;height:18px;padding:0 5px;box-sizing:border-box;border-radius:9px;background:#1daa61;color:var(--hk-bd);font-size:11px;font-weight:700;line-height:18px;text-align:center}'+\n"
        + "'#hk-fab{display:none;position:fixed;right:16px;bottom:82px;width:56px;height:56px;border-radius:16px;background:#1daa61;color:#fff;z-index:9991;align-items:center;justify-content:center;cursor:pointer;box-shadow:0 2px 6px rgba(0,0,0,.18),0 6px 16px rgba(0,0,0,.14);transition:transform .15s ease}'+\n"
        + "'#hk-fab:active{transform:scale(.94)}#hk-fab svg{width:24px;height:24px}'+\n"
        + "'html.hk-tabs.hk-list.hk-chats #hk-fab{display:flex}'+\n"
        + "'html.hk-tabs.hk-list.hk-chats [data-hk-nc]{display:none!important}'+\n"
        + "'#hk-back{flex:none;width:40px;height:40px;border-radius:50%;display:flex;align-items:center;justify-content:center;cursor:pointer;margin:0 2px 0 -8px;color:inherit}#hk-back:active{background:rgba(128,128,128,.18)}#hk-back svg{width:24px;height:24px}';\n"
        + "root.appendChild(st)}\n"
        + "const W=innerWidth,de=document.documentElement,body=document.body;if(!body)return de.scrollWidth;\n"
        + "let box=window.__hkBox;\n"
        + "const side=document.querySelector('#side'),main=document.querySelector('#main');\n"
        + "const setBox=(b,l)=>{if(b===box&&l===window.__hkLeft)return;for(const o of document.querySelectorAll('[data-hk-col],[data-hk-off],[data-hk-box]')){if(o.parentElement!==b&&o!==b){o.removeAttribute('data-hk-col');o.removeAttribute('data-hk-off');o.removeAttribute('data-hk-box')}}\n"
        + "box=b;window.__hkBox=b;window.__hkLeft=l;b.setAttribute('data-hk-box','');let a=b;while(a&&a!==body&&a.parentElement){const p=a.parentElement,ax=a.getBoundingClientRect().left;for(const o of p.children){if(o===a||o.hasAttribute('data-hk-rail'))continue;const r=o.getBoundingClientRect();if(r.width>0&&r.width<90&&r.height>innerHeight*0.5&&r.left<ax)o.setAttribute('data-hk-rail','')}a=p}};\n"
        + "if(side&&main){let a=side.parentElement;while(a&&!a.contains(main))a=a.parentElement;if(a&&a!==body&&a!==de){let l=side;while(l.parentElement!==a)l=l.parentElement;setBox(a,l)}}\n"
        + "else if(side&&(!box||!box.isConnected||!box.contains(side))){let c=side;while(c.parentElement&&c.parentElement!==body){const pr=c.parentElement;if(pr.getBoundingClientRect().width>c.getBoundingClientRect().width+40||[...pr.children].some(k=>k!==c&&k.hasAttribute('data-hk-col')))break;c=pr}\n"
        + "if(c.parentElement&&c.parentElement!==body)setBox(c.parentElement,c)}\n"
        + "if(box&&box.isConnected){const left=window.__hkLeft&&window.__hkLeft.parentElement===box?window.__hkLeft:null;\n"
        + "const lx=left?left.getBoundingClientRect().left:0;const cols=[];\n"
        + "for(const o of box.children){if(o.id==='hk-wtabs'||o.tagName==='STYLE'||o.tagName==='SCRIPT')continue;\n"
        + "if(!o.hasAttribute('data-hk-col')&&!o.hasAttribute('data-hk-rail')){const r=o.getBoundingClientRect();\n"
        + "if(o!==left&&r.width>0&&r.width<90&&r.height>innerHeight*0.5&&r.left<=lx+1&&!(side&&o.contains(side))){o.setAttribute('data-hk-rail','');continue}o.setAttribute('data-hk-col','')}\n"
        + "if(o.hasAttribute('data-hk-col'))cols.push(o)}\n"
        + "const live=o=>!!o.querySelector('header,button,input,img,[role=button],[contenteditable],span[data-icon],svg');\n"
        + "let act=left||cols[0];\n"
        + "if(main){const mc=cols.find(o=>o.contains(main));if(mc){act=mc;for(let i=cols.indexOf(mc)+1;i<cols.length;i++)if(live(cols[i]))act=cols[i]}}\n"
        + "const ca=window.__hkAcc&&window.__hkAcc();if(ca){const cc=cols.find(o=>o.contains(ca));if(cc)act=cc}\n"
        + "for(const o of cols){if(o===act)o.removeAttribute('data-hk-off');else if(!o.hasAttribute('data-hk-off'))o.setAttribute('data-hk-off','')}\n"
        + "const rail=document.querySelector('[data-hk-rail]');\n"
        + "const bgOf=e=>{for(;e;e=e.parentElement){const c=getComputedStyle(e).backgroundColor;if(c&&c!=='transparent'&&!/rgba\\([^)]*,\\s*0\\)$/.test(c))return c}return 'rgb(255, 255, 255)'};\n"
        + "const lum=c=>{const m=(c.match(/[\\d.]+/g)||[255,255,255]).map(Number);return(0.299*m[0]+0.587*m[1]+0.114*m[2])/255};\n"
        + "const sb=bgOf(side||act);de.classList.toggle('hk-dark',lum(sb)<0.45);de.style.setProperty('--hk-bg',sb);\n"
        + "de.classList.toggle('hk-chats',!!(side&&act&&act.contains(side)));\n"
        + "if(rail){let bar=document.getElementById('hk-wtabs');\n"
        + "const lab=b=>(b.getAttribute('aria-label')||b.getAttribute('title')||'').split(/[,(:]/)[0].trim();\n"
        + "const all=[...rail.querySelectorAll('button,[role=button],a')].filter(b=>b.querySelector('svg,img')&&!b.parentElement.closest('button,[role=button],a'));\n"
        + "const BQ='button,[role=button],a';let g=rail;for(let k=0;k<8;k++){const ch=[...g.children].filter(c=>c.matches(BQ)||c.querySelector(BQ));if(ch.length===1&&!ch[0].matches(BQ))g=ch[0];else break}\n"
        + "const grp=[...g.children].filter(c=>!c.matches(BQ)&&c.querySelector(BQ));const sec=grp.length>=2?grp[grp.length-1]:null;\n"
        + "const top=all.filter(b=>!(sec&&sec.contains(b))&&!/meta ai/i.test(lab(b)));\n"
        + "const set=all.find(b=>!top.includes(b)&&!b.querySelector('img')&&/(einstell|setting|réglage|ajustes|impostaz)/i.test(lab(b)))||all.find(b=>!top.includes(b)&&!b.querySelector('img')&&!/meta ai/i.test(lab(b)));\n"
        + "const btns=top.slice(0,set?5:6);if(set)btns.push(set);\n"
        + "const sig=btns.length+':'+btns.map(lab).join('|');\n"
        + "if(!bar||bar.__sig!==sig||[...bar.children].some(t=>!t.__b.isConnected)){if(bar)bar.remove();bar=document.createElement('div');bar.id='hk-wtabs';bar.__sig=sig;\n"
        + "for(const b of btns){const t=document.createElement('div');const ic=document.createElement('div');ic.className='ic';const lb=document.createElement('div');lb.className='lb';lb.textContent=lab(b);const bd=document.createElement('div');bd.className='bd';bd.style.display='none';\n"
        + "t.appendChild(ic);t.appendChild(lb);t.appendChild(bd);t.__b=b;t.__on=null;t.addEventListener('click',e=>{e.preventDefault();e.stopPropagation();try{t.__b.click()}catch(x){}});bar.appendChild(t)}\n"
        + "body.appendChild(bar)}\n"
        + "for(const t of bar.children){const b=t.__b;const cur=b&&b.getAttribute('aria-current');const on=!!(b&&(b.getAttribute('aria-pressed')==='true'||b.getAttribute('aria-selected')==='true'||cur&&cur!=='false'||b.getAttribute('data-state')==='active'));\n"
        + "if(t.__on!==on){t.__on=on;t.classList.toggle('on',on);const ic=t.firstChild,src=b.querySelector('svg,img');ic.textContent='';if(src){const w=document.createElement('span');w.appendChild(src.cloneNode(true));ic.appendChild(w)}}\n"
        + "const m=((b.textContent||'').match(/\\d+/)||[])[0];const bd=t.lastChild;if(m&&m!=='0'){bd.textContent=+m>99?'99+':m;bd.style.display=''}else bd.style.display='none'}\n"
        + "de.classList.add('hk-tabs')}else de.classList.remove('hk-tabs');\n"
        + "const nc=side&&(side.querySelector('header [data-icon*=\"new-chat\"]')||[...side.querySelectorAll('header button,header [role=button]')].find(b=>/(neuer chat|new chat|nouvelle discussion|nuevo chat)/i.test(b.getAttribute('aria-label')||b.getAttribute('title')||'')));\n"
        + "let fab=document.getElementById('hk-fab');if(nc){if(!fab){fab=document.createElement('div');fab.id='hk-fab';fab.innerHTML='<svg viewBox=\"0 0 24 24\"><path fill=\"currentColor\" d=\"M19.005 3.175H4.674C3.642 3.175 3 3.789 3 4.821V21.02l3.544-3.514h12.461c1.033 0 2.064-1.06 2.064-2.093V4.821c-.001-1.032-1.032-1.646-2.064-1.646zm-4.989 9.869H12.84v1.183a.97.97 0 0 1-1.94 0v-1.183H9.723a.97.97 0 0 1 0-1.94H10.9V9.921a.97.97 0 0 1 1.94 0v1.183h1.177a.97.97 0 0 1 0 1.94z\"/></svg>';\n"
        + "fab.addEventListener('click',e=>{e.preventDefault();e.stopPropagation();const n=fab.__n;try{(n.closest('button,[role=button]')||n).click()}catch(x){}});body.appendChild(fab)}fab.__n=nc;const nb=nc.closest('button,[role=button]')||nc;if(!nb.hasAttribute('data-hk-nc'))nb.setAttribute('data-hk-nc','')}else if(fab)fab.remove()}\n"
        + "if(main){const h=main.querySelector('header');if(h&&!h.querySelector('#hk-back')){const b=document.createElement('div');b.id='hk-back';b.innerHTML='<svg viewBox=\"0 0 24 24\"><path fill=\"currentColor\" d=\"M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20z\"/></svg>';\n"
        + "b.addEventListener('click',e=>{e.preventDefault();e.stopPropagation();window.__hkBackReq=1},true);h.insertBefore(b,h.firstChild)}}\n"
        + "const q=[body];let n=0;while(q.length&&n<4000){const e=q.shift();n++;const lim=Math.min(W,e.clientWidth||W)+1;for(const c of e.children){if(c.hasAttribute('data-hk-off')||c.id==='hk-wtabs')continue;const r=c.getBoundingClientRect();if(r.width<=0&&r.height<=0&&!c.childElementCount)continue;\n"
        + "if(r.width>lim||r.right>W+1&&r.width>W*0.5){if(!c.hasAttribute('data-hk-fit'))c.setAttribute('data-hk-fit','');q.push(c)}else if(r.width>=W*0.6||c.scrollWidth>c.clientWidth+1&&c.clientWidth>40)q.push(c)}}\n"
        + "for(const s of [de,body,document.getElementById('app'),box])if(s&&s.scrollLeft)s.scrollLeft=0;\n"
        + "de.classList.toggle('hk-chat',!!main);de.classList.toggle('hk-list',!main);\n"
        + "return de.scrollWidth};\n"
        + "const run=()=>{window.__hkL=performance.now();try{window.__hkFit()}catch(e){}};const go=()=>{if(performance.now()-(window.__hkL||0)>90)run();else if(!window.__hkT)window.__hkT=setTimeout(()=>{window.__hkT=0;run()},90)};\n"
        + "let mo=null;const watch=()=>{go();if(mo||!document.documentElement)return;try{mo=new MutationObserver(go);mo.observe(document.documentElement,{childList:true,subtree:true})}catch(e){}};\n"
        + "watch();document.addEventListener('readystatechange',watch);addEventListener('DOMContentLoaded',watch);addEventListener('load',watch);addEventListener('resize',go)}\n"
        + "try{return window.__hkFit()}catch(e){return -1}})()";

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


    /** Opens a chat by its name (as the notification called it) and puts the cursor in its message box. */
    private static final String OPEN_CHAT = "(async(T)=>{const norm=s=>(s||'').replace(/\\s+/g,' ').trim().toLowerCase();const want=norm(T);"
        + "const head=()=>{const h=document.querySelector('#main header');if(!h)return '';const s=h.querySelector('span[title]')||h.querySelector('span[dir=auto]');return norm(s?(s.getAttribute('title')||s.textContent):'')};"
        + "const box=()=>document.querySelector('#main footer [contenteditable=\"true\"]');const wait=ms=>new Promise(r=>setTimeout(r,ms));"
        + "const same=()=>{const h=head();return h===want||(h.length>2&&h.startsWith(want))};"
        + "if(document.querySelector('#main')&&same()&&box()){box().focus();return 'open:ready'}"
        + "const find=()=>[...document.querySelectorAll('#pane-side span[title]')].find(s=>norm(s.getAttribute('title'))===want);"
        + "const click=el=>{const row=el.closest('[role=listitem],[role=row],[role=gridcell]')||el;for(const t of ['mousedown','mouseup','click'])row.dispatchEvent(new MouseEvent(t,{bubbles:true,cancelable:true,view:window}))};"
        + "let s=find(),searched=false;"
        + "if(!s){const sb=document.querySelector('#side [contenteditable=\"true\"]');if(sb){sb.focus();document.execCommand('selectAll',false,null);document.execCommand('insertText',false,T);searched=true;for(let i=0;i<30&&!(s=find());i++)await wait(100)}}"
        + "if(!s)return (searched?'searched':'closed')+':nochat';click(s);"
        + "for(let i=0;i<40;i++){await wait(100);const b=box();if(b&&same()){b.focus();return (searched?'searched':'closed')+':ready'}}"
        + "return (searched?'searched':'closed')+':nobox'})";

    /**
     * A quick reply from the pop-up: opens that chat in the hidden WhatsApp page, types the text and presses Enter,
     * then leaves WhatsApp as it was. Only a chat whose name matches the notification exactly is used, never a guess.
     */
    static void reply(String chatName, String text, java.util.function.Consumer<Boolean> done) {
        if (!ready || !linked || chatName == null || chatName.isBlank() || text == null || text.isBlank()) {
            done.accept(false);
            return;
        }
        Thread t = new Thread(() -> {
            boolean ok = false;
            try {
                JsonObject p = new JsonObject();
                p.addProperty("expression", OPEN_CHAT + "(" + new com.google.gson.JsonPrimitive(chatName) + ")");
                p.addProperty("awaitPromise", true);
                p.addProperty("returnByValue", true);
                JsonObject r = send("Runtime.evaluate", p).get(10, TimeUnit.SECONDS);
                String v = r == null ? "" : r.getAsJsonObject("result").get("value").getAsString();
                if (v.endsWith(":ready")) {
                    JsonObject ins = new JsonObject();
                    ins.addProperty("text", text.length() > 2000 ? text.substring(0, 2000) : text);
                    send("Input.insertText", ins).get(4, TimeUnit.SECONDS);
                    Thread.sleep(120);
                    for (String type : new String[]{"keyDown", "keyUp"}) {
                        JsonObject k = new JsonObject();
                        k.addProperty("type", type);
                        k.addProperty("key", "Enter");
                        k.addProperty("code", "Enter");
                        k.addProperty("windowsVirtualKeyCode", 13);
                        if (type.equals("keyDown")) k.addProperty("text", "\r");
                        send("Input.dispatchKeyEvent", k).get(4, TimeUnit.SECONDS);
                    }
                    ok = true;
                    Thread.sleep(450);
                }
                // leave WhatsApp as it was: clear the search, close the chat unless you are looking at it
                if (v.startsWith("searched")) run("(()=>{const sb=document.querySelector('#side [contenteditable=\"true\"]');if(sb){sb.focus();document.execCommand('selectAll',false,null);document.execCommand('delete',false,null);sb.blur()}})()");
                PhoneScreen ps = PhoneScreen.current;
                boolean looking = ps != null && ps.app instanceof PhoneApps.WhatsApp;
                if (!v.startsWith("open") && !looking && ok) key(256);
            } catch (Throwable ignored) {
            }
            done.accept(ok);
        }, "Hook Phone WhatsApp reply");
        t.setDaemon(true);
        t.start();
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
