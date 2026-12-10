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
 * TikTok inside the Hook Phone. The real tiktok.com runs in the Chromium browser already installed on this PC (Edge,
 * Chrome or Brave), in a window parked off-screen with its own profile under %LOCALAPPDATA%\HookVisuals\tiktok-window.
 * Its picture is streamed onto the phone screen, and taps, swipes, scrolling and typing are sent back to the page.
 * The sign-in happens on tiktok.com itself: HookVisuals never stores passwords, cookies or anything from the feed;
 * the login stays in that private browser profile on this PC. The control channel listens on a random port on
 * 127.0.0.1 only, and the browser is closed together with the game.
 */
final class PhoneTikTok {
    static final String HOME = "https://www.tiktok.com/foryou";
    /** CSS size of the page (a tall, phone-shaped viewport). */
    static final int CSS_W = 360, CSS_H = 604; // the phone screen below the status bar, above the home-bar strip
    /** Device pixels per CSS pixel: follows the size the page has on screen, so every page pixel is a screen pixel. */
    private static volatile float dpr = 2f, wantDpr = 2f;
    private static volatile long wantAt;

    /** The app view is this many screen pixels wide right now. */
    static void viewPixels(int px) {
        // exactly the pixels it covers on screen: drawn 1:1, every page pixel is one screen pixel (as sharp as it gets)
        float d = Math.max(0.5f, Math.min(4f, px / (float) CSS_W));
        if (Math.abs(d * CSS_W - wantDpr * CSS_W) >= 0.5f) {
            wantDpr = d;
            wantAt = System.currentTimeMillis();
        }
    }

    private static volatile String chromeMajor = "131";
    /**
     * TikTok's phone web page has no search results (it sends you to the app for them). Search results are shown with
     * TikTok's full page squeezed to the phone's width instead; leaving the search goes back to the phone page.
     */
    private static volatile boolean desktopSearch;
    /**
     * Logged in: TikTok's full page is used for everything, squeezed to the phone and made to look like the app (the
     * phone page stops after two videos even with an account and pushes the app; the full page keeps going).
     */
    static volatile boolean desktopFeed;
    /** The video feed is on screen in the full page (a swipe there moves one video). */
    static volatile boolean onFeed;

    /** The full page made phone-like: no side bar, the video fills the screen, actions on the video, own tab bar. */
    private static final String DESK = "(()=>{const css=\"html,body{overflow-x:hidden!important;background:#000!important}\\n[class*=DivSideNavPlaceholderContainer],[class*=DivSideNavContainer],aside[class*=Sidebar]{display:none!important}\\nhtml.hk-feed #app-header,html.hk-feed #top-right-action-bar,html.hk-feed [class*=DivHeaderWrapper]{display:none!important}\\nhtml.hk-feed #app [class*=BaseBodyContainer]{width:100vw!important;min-width:0!important;padding:0!important}\\nhtml.hk-feed main[id^=main-content]{margin:0!important;padding:0!important;width:100vw!important;min-width:0!important;max-width:none!important;left:0!important}\\nhtml.hk-feed #column-list-container{width:100vw!important;min-width:0!important;max-width:none!important;padding:0!important;margin:0!important}\\nhtml.hk-feed article[data-e2e=recommend-list-item-container]{width:100vw!important;min-width:0!important;max-width:none!important;height:100vh!important;padding:0!important;margin:0!important}\\nhtml.hk-feed article[data-e2e=recommend-list-item-container] [class*=DivContentFlexLayout]{position:relative!important;width:100vw!important;height:100vh!important;max-width:none!important;margin:0!important;padding:0!important;gap:0!important}\\nhtml.hk-feed section[data-e2e=feed-video]{width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;border-radius:0!important;margin:0!important;aspect-ratio:auto!important}\\nhtml.hk-feed section[data-e2e=feed-video] video{object-fit:contain!important}\\nhtml.hk-feed section[class*=SectionActionBarContainer]{position:absolute!important;right:6px!important;bottom:84px!important;top:auto!important;z-index:20!important;height:auto!important;filter:drop-shadow(0 1px 2px rgba(0,0,0,.6))}\\nhtml.hk-feed section[class*=SectionActionBarContainer] strong{color:#fff!important}\\nhtml.hk-feed section[class*=SectionActionBarContainer] [class*=ButtonActionItem]{background:transparent!important}\\nhtml.hk-feed article[data-e2e=recommend-list-item-container],html.hk-feed article[data-e2e=recommend-list-item-container] [class*=DivContentFlexLayout],html.hk-feed section[data-e2e=feed-video]{height:calc(100vh - 50px)!important}\\nmain[id^=main-content],#app [class*=BaseBodyContainer]{margin-left:0!important;padding-bottom:50px!important}\\n#hk-tabs{position:fixed;left:0;right:0;bottom:0;height:50px;z-index:2147483000;display:flex;background:#000;border-top:1px solid #222;font:600 11px/1.1 system-ui,sans-serif}\\n#hk-tabs div{flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:3px;color:#9a9a9a;cursor:pointer}\\n#hk-tabs div b{font-size:19px;line-height:19px;font-weight:400}\\n#hk-tabs div.on{color:#fff}\";let st=document.getElementById('hk-desk');if(!st&&(document.head||document.documentElement)){st=document.createElement('style');st.id='hk-desk';st.textContent=css;(document.head||document.documentElement).appendChild(st)}const p=location.pathname;const feed=p==='/'||p==='/foryou'||p==='/following'||p==='/friends'||p.startsWith('/foryou');document.documentElement.classList.toggle('hk-feed',feed);if(document.body&&!document.getElementById('hk-tabs')){const bar=document.createElement('div');bar.id='hk-tabs';const tabs=[['⌂','Home','/foryou'],['◎','Discover','/explore'],['✉','Inbox','/messages'],['●','Profile','']];for(const t of tabs){const b=document.createElement('div');b.dataset.path=t[2];b.innerHTML='<b>'+t[0]+'</b>'+t[1];b.addEventListener('click',e=>{e.preventDefault();e.stopPropagation();let u=t[2];if(!u){const a=document.querySelector('a[data-e2e=nav-profile]');u=a?a.getAttribute('href'):'/profile'}if(u)location.href=u},true);bar.appendChild(b)}document.body.appendChild(bar)}for(const b of document.querySelectorAll('#hk-tabs div')){const q=b.dataset.path;b.classList.toggle('on',q?(q==='/foryou'?feed:p.startsWith(q)):p.startsWith('/@')||p==='/profile')}try{const cb=document.querySelector('tiktok-cookie-banner');const r=cb&&cb.shadowRoot;if(r){const b=[...r.querySelectorAll('button')].find(x=>/ablehnen|decline|reject/i.test(x.textContent||''));if(b)b.click()}}catch(e){}return feed?'feed':''})()";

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

    /** Switches between the phone page and the search-results page layout and loads the address in it. */
    static void searchLayout(boolean desktop, String url) {
        OUT.execute(() -> {
            desktopSearch = desktop;
            userAgent(desktop);
            metrics(dpr);
            if (streaming) {
                send("Page.stopScreencast", new JsonObject());
                screencast();
            }
            JsonObject nav = new JsonObject();
            nav.addProperty("url", url);
            send("Page.navigate", nav);
        });
    }

    private static void metrics(float scale) {
        JsonObject metrics = new JsonObject();
        metrics.addProperty("width", CSS_W);
        metrics.addProperty("height", CSS_H);
        metrics.addProperty("deviceScaleFactor", scale);
        metrics.addProperty("mobile", !desktopSearch);
        send("Emulation.setDeviceMetricsOverride", metrics);
    }

    private static void screencast() {
        JsonObject sc = new JsonObject();
        sc.addProperty("format", "jpeg");
        sc.addProperty("quality", 100);
        sc.addProperty("maxWidth", Math.round(CSS_W * dpr));
        sc.addProperty("maxHeight", Math.round(CSS_H * dpr));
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
        Thread t = new Thread(r, "Hook Phone TikTok input");
        t.setDaemon(true);
        return t;
    });

    private static DynTex tex;

    private PhoneTikTok() {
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
        // self-tests use their own profile, so they never touch the user's saved TikTok login
        String name = System.getProperty("hook.carttest") != null ? "tiktok-window-test" : "tiktok-window";
        return base == null ? Path.of(System.getProperty("user.home"), ".hookvisuals", name) : Path.of(base, "HookVisuals", name);
    }

    /**
     * Sign-in happens in a normal, separate TikTok window that uses the same private profile, so the login is saved and
     * the phone is signed in afterwards. The phone's own picture is closed meanwhile (a profile can only be open once).
     */
    static void openLogin() {
        dismissWall();
        if (loggingIn()) return;
        if (System.getProperty("hook.carttest") != null && System.getProperty("hook.tiktokLoginTest") == null) { // the self-test never opens windows on the desktop
            System.out.println("CARTTEST PHONE (would open the TikTok sign-in window)");
            return;
        }
        loginBusy = true; // from now on nothing restarts the hidden TikTok (it would take the window over)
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
                    fail("TikTok needs Microsoft Edge, Chrome or Brave installed on this PC.");
                    return;
                }
                Files.createDirectories(profile());
                long started = System.currentTimeMillis();
                Process p = new ProcessBuilder(browser, "--user-data-dir=" + profile().toAbsolutePath(), "--app=https://www.tiktok.com/login",
                    "--window-size=500,860", "--window-position=120,60", "--new-window", "--no-first-run", "--no-default-browser-check", "--disable-sync")
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
                loginWindow = p;
                p.waitFor();
                // a browser that ends at once handed the window to another copy that still had the profile open
                if (System.currentTimeMillis() - started < 2500L) {
                    fail("The sign-in window could not open. Close TikTok on the phone, wait a moment and press Log in again.");
                }
            } catch (Exception e) {
                fail("Could not open the TikTok sign-in window.");
            } finally {
                loginWindow = null;
                loginBusy = false;
                frame = null;
            }
        }, "Hook Phone TikTok sign-in");
        t.setDaemon(true);
        t.start();
    }

    /** Sign-in pages of the accounts TikTok lets you log in with; they all open in the real sign-in window. */
    static boolean isSignInSite(String url) {
        String u = url.toLowerCase(java.util.Locale.ROOT);
        return u.startsWith("https://accounts.google.") || u.startsWith("https://appleid.apple.com") || u.contains("facebook.com/login")
            || u.contains("facebook.com/v") && u.contains("/dialog/oauth") || u.startsWith("https://api.twitter.com/oauth") || u.startsWith("https://twitter.com/i/oauth")
            || u.startsWith("https://x.com/i/oauth") || u.startsWith("https://access.line.me") || u.startsWith("https://kauth.kakao.com")
            || u.startsWith("https://www.instagram.com/oauth") || u.startsWith("https://login.live.com");
    }

    static void cancelLogin() {
        Process p = loginWindow;
        if (p != null) {
            p.descendants().forEach(ProcessHandle::destroy);
            p.destroy();
        }
    }

    private static volatile boolean closeRequested;

    /** The app was left: TikTok shuts down completely (its worker closes the browser; the login stays saved). */
    static void close() {
        closeRequested = true;
    }

    /** Called every frame the TikTok app is on screen. */
    static synchronized void shown() {
        shownAt = System.currentTimeMillis();
        if (loggingIn()) return;
        if (worker == null || !worker.isAlive()) {
            if (problem != null && System.currentTimeMillis() - failedAt < 8000L) return;
            problem = null;
            closeRequested = false;
            worker = new Thread(PhoneTikTok::run, "Hook Phone TikTok");
            worker.setDaemon(true);
            worker.start();
        } else if (ready && !streaming) {
            OUT.execute(PhoneTikTok::resume);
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
                fail("TikTok needs Microsoft Edge, Chrome or Brave installed on this PC.");
                return;
            }
            status = "Starting TikTok…";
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
            synchronized (PhoneTikTok.class) {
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
                fail("TikTok did not start. Try again in a moment.");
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
                fail("TikTok did not open.");
                stop();
                return;
            }
            status = "Loading TikTok…";
            socket = HTTP.newWebSocketBuilder().buildAsync(URI.create(wsUrl), new Listener()).get(8, TimeUnit.SECONDS);
            send("Page.enable", new JsonObject());
            dpr = wantDpr;
            metrics(dpr);
            JsonObject early = new JsonObject();
            early.addProperty("source", APP_FEEL);
            send("Page.addScriptToEvaluateOnNewDocument", early);
            // the phone layout of TikTok (like DevTools' device mode), with touch input
            JsonObject touch = new JsonObject();
            touch.addProperty("enabled", true);
            touch.addProperty("maxTouchPoints", 5);
            send("Emulation.setTouchEmulationEnabled", touch);
            JsonObject ver = send("Browser.getVersion", new JsonObject()).get(3, TimeUnit.SECONDS);
            String major = "131";
            if (ver != null && ver.has("product")) {
                String prod = ver.get("product").getAsString();
                int slash = prod.indexOf('/');
                if (slash > 0) major = prod.substring(slash + 1).split("\\.")[0];
            }
            chromeMajor = major;
            // logged in: the full page (endless feed); a guest gets the phone page
            boolean account = false;
            try {
                JsonObject q = new JsonObject();
                JsonArray urls = new JsonArray();
                urls.add("https://www.tiktok.com/");
                q.add("urls", urls);
                JsonObject ck = send("Network.getCookies", q).get(3, TimeUnit.SECONDS);
                if (ck != null && ck.has("cookies")) {
                    for (var c : ck.getAsJsonArray("cookies")) {
                        String n = c.getAsJsonObject().get("name").getAsString();
                        if (n.equals("sessionid") || n.equals("sessionid_ss") || n.equals("sid_tt")) account = true;
                    }
                }
            } catch (Throwable ignored) {
            }
            desktopFeed = account || System.getProperty("hook.ttDesk") != null;
            desktopSearch = desktopFeed;
            onFeed = false;
            userAgent(desktopFeed);
            metrics(dpr);
            JsonObject nav = new JsonObject();
            nav.addProperty("url", HOME);
            send("Page.navigate", nav);
            JsonObject focusEm = new JsonObject();
            focusEm.addProperty("enabled", true);
            send("Emulation.setFocusEmulationEnabled", focusEm);
            ready = true;
            resume();
            // TikTok only lives while its app is on screen: leaving the app (or the phone) closes it completely
            int n = 0;
            while (proc.isAlive() && socket != null && !closeRequested) {
                Thread.sleep(150L);
                if (System.currentTimeMillis() - shownAt > 1200L) break;
                if (n++ % 4 == 0) applyVolume(); // new videos start at full volume: keep them at the phone's volume
                // sharp at any phone size: once the size on screen settles, render the page at that resolution
                if (Math.abs(wantDpr * CSS_W - dpr * CSS_W) >= 0.5f && System.currentTimeMillis() - wantAt > 350L) {
                    dpr = wantDpr;
                    metrics(dpr);
                    if (streaming) {
                        send("Page.stopScreencast", new JsonObject());
                        screencast();
                    }
                }
            }
        } catch (Throwable t) {
            if (problem == null) fail("TikTok stopped unexpectedly.");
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

    /** Closes TikTok and deletes its private browser profile (login, cookies, cache) from this PC. */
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
        Runtime.getRuntime().addShutdownHook(new Thread(PhoneTikTok::stop, "Hook Phone TikTok close"));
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
            // TikTok's own "Log in" opens the separate sign-in window instead of logging in on the phone picture
            if (url.contains("tiktok.com/login") || url.contains("/login?") || isSignInSite(url)) {
                if (isSignInSite(url)) back(); // Google / Apple / Facebook ... never run in the hidden picture
                openLogin();
                return;
            }
            String path = url.replaceFirst("^https?://[^/]+", "");
            boolean searchPage = path.startsWith("/search");
            if (!desktopSearch && searchPage && path.matches(".*[?&]q=[^&]+.*")) {
                searchLayout(true, url); // a search was sent: show its results
                return;
            }
            if (!desktopFeed && desktopSearch && url.contains("tiktok.com") && !searchPage && !path.startsWith("/@") && !path.contains("/video/") && !path.contains("/photo/")) {
                searchLayout(false, path.isEmpty() || path.equals("/") ? HOME : url); // left the search: back to the phone page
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
        if (tex != null && frame == null && System.currentTimeMillis() - shownAt > 3000L) {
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
            this.texture = new net.minecraft.class_1043(() -> "Hook phone TikTok", new net.minecraft.class_1011(w, h, false)) {
                {
                    try {
                        this.field_63613 = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().method_75294(com.mojang.blaze3d.textures.FilterMode.LINEAR);
                    } catch (Throwable ignored) {
                    }
                }
            };
            net.minecraft.class_2960 id = net.minecraft.class_2960.method_60655("hook", "phone_tiktok/" + System.nanoTime());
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

    private static volatile long flickAt;

    /**
     * One video forward (next) or back. A whole wheel notch, however small or hard, moves exactly one video: further
     * notches are ignored until the swipe has settled.
     */
    static void flick(boolean next) {
        if (!ready) return;
        long now = System.currentTimeMillis();
        if (now - flickAt < 700L) return;
        flickAt = now;
        OUT.execute(() -> {
            double x = CSS_W / 2.0, from = next ? CSS_H * 0.78 : CSS_H * 0.22, to = next ? CSS_H * 0.18 : CSS_H * 0.82;
            // pop-ups over the feed are closed first; if the swipe does not move the feed, it is scrolled one page directly
            String before = currentVideo();
            JsonObject guard = new JsonObject();
            guard.addProperty("expression", FLICK_GUARD.replace("DIR", next ? "1" : "-1"));
            send("Runtime.evaluate", guard);
            Thread check = new Thread(() -> {
                try {
                    Thread.sleep(1400L);
                    String after = currentVideo();
                    if (System.getProperty("hook.carttest") != null) System.out.println("CARTTEST PHONE flick " + tail(before) + " -> " + tail(after) + " stuck=" + stuckFlicks);
                    // the same video still there, or no playable video at all (TikTok shows guests only stills after its limit)
                    if (after != null && (after.isEmpty() || after.equals(before))) {
                        if (++stuckFlicks >= 2) checkWall();
                    } else {
                        stuckFlicks = 0;
                        wall = false;
                    }
                } catch (Throwable ignored) {
                }
            }, "Hook Phone TikTok feed check");
            check.setDaemon(true);
            check.start();
            if (desktopSearch) {
                String k = next ? "ArrowDown" : "ArrowUp";
                JsonObject down = new JsonObject();
                down.addProperty("type", "rawKeyDown");
                down.addProperty("key", k);
                down.addProperty("code", k);
                down.addProperty("windowsVirtualKeyCode", next ? 40 : 38);
                JsonObject up = down.deepCopy();
                up.addProperty("type", "keyUp");
                send("Input.dispatchKeyEvent", down);
                send("Input.dispatchKeyEvent", up);
                return;
            }
            try {
                touchNow("touchStart", x, from);
                for (int i = 1; i <= 6; i++) {
                    Thread.sleep(12L);
                    touchNow("touchMove", x, from + (to - from) * i / 6.0);
                }
                Thread.sleep(12L);
                touchNow("touchEnd", x, to);
            } catch (InterruptedException ignored) {
            }
        });
    }

    /**
     * Runs around every swipe. Closes what lies over the feed (TikTok's "get the app" / "log in" sheets that can be
     * closed), remembers the video on screen, and if it is still the same one a moment after the swipe (photo posts,
     * a page that ignores the swipe) scrolls the feed by exactly one screen.
     */
    private static final String FLICK_GUARD = "(()=>{const cur=()=>{let b=null,bd=1e9;for(const v of document.querySelectorAll('video')){const r=v.getBoundingClientRect();"
        + "if(r.height<120||r.bottom<0||r.top>innerHeight)continue;const d=Math.abs(r.top+r.height/2-innerHeight/2);if(d<bd){bd=d;b=v}}return b};"
        + "for(const b of document.querySelectorAll('[role=dialog] button,[role=dialog] [aria-label],[class*=odal] button,[class*=odal] [aria-label],[class*=heet] button,[class*=heet] [aria-label]')){"
        + "const l=(b.getAttribute('aria-label')||'').trim(),t=(b.textContent||'').trim();"
        + "if(/^(close|schlie(ß|ss)en|dismiss|×|✕)$/i.test(l)||/^(×|✕|jetzt nicht|nicht jetzt|not now|maybe later|später|im browser (fortfahren|weiter(schauen|machen)?|ansehen)|continue (in|on) (the )?(browser|web)|weiter im browser)$/i.test(t))b.click();}"
        + "const v=cur(),src=v&&(v.currentSrc||v.src),y0=(()=>{const r=v&&v.getBoundingClientRect();return r?r.top:0})();"
        + "setTimeout(()=>{const w=cur();const moved=w&&((w.currentSrc||w.src)!==src||w!==v)||v&&Math.abs(v.getBoundingClientRect().top-y0)>innerHeight*0.4;if(moved)return;"
        + "let el=v||document.querySelector('[data-e2e*=feed],[class*=eed]');while(el&&el!==document.body&&el!==document.documentElement){const cs=getComputedStyle(el);"
        + "if(/(auto|scroll)/.test(cs.overflowY)&&el.scrollHeight>el.clientHeight+20)break;el=el.parentElement}"
        + "const t=(!el||el===document.body||el===document.documentElement)?document.scrollingElement:el;t.scrollBy({top:DIR*t.clientHeight,behavior:'smooth'})},900)})()";

    private static String tail(String v) {
        return v == null ? "null" : v.isEmpty() ? "none" : v.substring(Math.max(0, v.length() - 10));
    }

    /** The video in the middle of the page right now ("" if none), or null if the page did not answer. */
    private static String currentVideo() {
        try {
            JsonObject p = new JsonObject();
            p.addProperty("expression", "(()=>{let b=null,bd=1e9;for(const v of document.querySelectorAll('video')){const r=v.getBoundingClientRect();if(r.height<120)continue;"
                + "const d=Math.abs(r.top+r.height/2-innerHeight/2);if(d<bd){bd=d;b=v}}return b?(b.currentSrc||b.src||''):''})()");
            p.addProperty("returnByValue", true);
            JsonObject r = send("Runtime.evaluate", p).get(1500, TimeUnit.MILLISECONDS);
            if (r == null || !r.has("result")) return null;
            JsonObject res = r.getAsJsonObject("result");
            return res.has("value") ? res.get("value").getAsString() : "";
        } catch (Throwable t) {
            return null;
        }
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
    /** Runs a bit of script as if the user had tapped (so play is allowed). */
    static void run(String js) {
        if (!ready) return;
        OUT.execute(() -> {
            JsonObject p = new JsonObject();
            p.addProperty("expression", js);
            p.addProperty("userGesture", true);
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
                System.out.println("CARTTEST PHONE eval " + send("Runtime.evaluate", p).get(3, TimeUnit.SECONDS));
            } catch (Throwable t) {
                System.out.println("CARTTEST PHONE eval failed " + t);
            }
        });
    }

    /** The phone's volume buttons: TikTok's sound follows them. */
    static void volume(float v) {
        if (ready) OUT.execute(PhoneTikTok::applyVolume);
    }

    private static void applyVolume() {
        if (!ready) return;
        float v = PhoneData.get().settings.volume;
        JsonObject p = new JsonObject();
        // also keeps it looking like the app: TikTok's "get the app" nags are dismissed, "Open app" buttons hidden
        p.addProperty("expression", "(()=>{window.__hkVol=" + String.format(java.util.Locale.ROOT, "%.2f", v) + ";if(!window.__hkVolHook){window.__hkVolHook=1;"
            + "const P=HTMLMediaElement.prototype,dv=Object.getOwnPropertyDescriptor(P,'volume'),dm=Object.getOwnPropertyDescriptor(P,'muted');"
            + "const ap=m=>{const x=window.__hkVol;if(x==null)return;try{if(Math.abs(dv.get.call(m)-x)>0.001)dv.set.call(m,Math.max(0,Math.min(1,x)));if(dm.get.call(m)!==(x<=0.001))dm.set.call(m,x<=0.001)}catch(e){}};"
            + "Object.defineProperty(P,'volume',{configurable:true,get(){return this.__hkPv!=null?this.__hkPv:dv.get.call(this)},set(x){this.__hkPv=x;ap(this)}});"
            + "Object.defineProperty(P,'muted',{configurable:true,get(){return this.__hkPm!=null?this.__hkPm:dm.get.call(this)},set(x){this.__hkPm=x;ap(this)}});"
            + "for(const ev of ['play','playing','loadedmetadata','volumechange'])document.addEventListener(ev,e=>{if(e.target instanceof HTMLMediaElement)ap(e.target)},true);"
            + "window.__hkApVol=()=>document.querySelectorAll('video,audio').forEach(ap)}window.__hkApVol()})();"
            + "for(const b of document.querySelectorAll('button,a,div[role=button],span')){const t=(b.textContent||'').trim();"
            + "if(/^(jetzt nicht|nicht jetzt|not now|maybe later|später|im browser fortfahren|weiter im browser|continue in browser|continue on web)$/i.test(t)&&b.offsetParent)b.click();"
            + "else if(/^(app öffnen|open app|get app|app holen|in der app öffnen|open in app)$/i.test(t)){const e=b.closest('button,a,div[role=button]')||b;e.style.visibility='hidden';}}"
            + "for(const e of document.querySelectorAll('[aria-label]')){if(/^(menü|menu|menü öffnen|open menu|hauptmenü|main menu)$/i.test(e.getAttribute('aria-label').trim()))e.style.visibility='hidden';}"
            + APP_FEEL + ";"
            // TikTok's "more videos in the app" sheet: closed (any language); it means the feed stops for guests
            + "(()=>{const p=document.querySelector('[data-e2e=fyp-launch-popup]');if(!p)return '';"
            + "const d=p.querySelector('[data-e2e=fyp-launch-popup-dismiss],[data-e2e=bottom-cta-cancel-btn]');if(d)d.click();return 'wall'})()"
            + (desktopSearch ? "+'|'+" + DESK : ""));
        p.addProperty("returnByValue", true);
        boolean desk = desktopSearch;
        send("Runtime.evaluate", p).thenAccept(r -> {
            String res = r != null ? r.toString() : "";
            onFeed = desk && res.contains("|feed");
            if (res.contains("\"wall")) checkWall();
        });
    }

    /**
     * True while TikTok refuses more videos because nobody is logged in (it allows about two as a guest). The phone then
     * offers to log in instead of a feed that silently stops.
     */
    static volatile boolean wall;
    private static volatile long wallCheckedAt;
    private static volatile int stuckFlicks;

    /** Asks the browser whether a TikTok login exists; without one, the feed limit is shown on the phone. */
    private static void checkWall() {
        long now = System.currentTimeMillis();
        if (now - wallCheckedAt < 1500L) return;
        wallCheckedAt = now;
        JsonObject q = new JsonObject();
        JsonArray urls = new JsonArray();
        urls.add("https://www.tiktok.com/");
        q.add("urls", urls);
        send("Network.getCookies", q).thenAccept(r -> {
            boolean loggedIn = false;
            if (r != null && r.has("cookies")) {
                for (var c : r.getAsJsonArray("cookies")) {
                    String n = c.getAsJsonObject().get("name").getAsString();
                    if (n.equals("sessionid") || n.equals("sessionid_ss") || n.equals("sid_tt")) loggedIn = true;
                }
            }
            if (!loggedIn) wall = true;
            else if (!desktopFeed) {
                desktopFeed = true;
                stuckFlicks = 0;
                searchLayout(true, HOME);
            }
        });
    }

    static void dismissWall() {
        wall = false;
        stuckFlicks = 0;
    }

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
            if (vk == 13) {
                // Enter in TikTok's search box searches (its phone page only reacts to its own "Search" button)
                JsonObject p = new JsonObject();
                p.addProperty("expression", SUBMIT_SEARCH);
                send("Runtime.evaluate", p);
            }
        });
        return true;
    }

    private static final String SUBMIT_SEARCH = "setTimeout(()=>{if(!location.pathname.startsWith('/search')||/[?&]q=/.test(location.search))return;"
        + "const i=document.activeElement&&document.activeElement.tagName==='INPUT'?document.activeElement:document.querySelector('input[type=search],input[name=q],input[placeholder]');"
        + "const q=i&&i.value.trim();if(!q)return;"
        + "const ir=i.getBoundingClientRect(),cy=ir.top+ir.height/2;"
        + "const b=[...document.querySelectorAll('button,div[role=button],span,p,div')].find(e=>{if(e.children.length||!/^(suchen|search)$/i.test((e.textContent||'').trim()))return false;"
        + "const r=e.getBoundingClientRect();return r.width>0&&r.left>=ir.right-4&&Math.abs(r.top+r.height/2-cy)<24});"
        + "if(b){b.click();setTimeout(()=>{if(!/[?&]q=/.test(location.search))location.href='/search?q='+encodeURIComponent(q)},900)}else location.href='/search?q='+encodeURIComponent(q);},300)";

    /** Goes one page back inside TikTok (in the background). */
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
