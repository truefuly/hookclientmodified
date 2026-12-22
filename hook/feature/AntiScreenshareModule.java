package hook.feature;

import hook.module.Category;
import hook.module.Module;
import hook.utils.EncryptedString;
import net.minecraft.class_310;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32;
import org.lwjgl.system.JNI;
import org.lwjgl.system.windows.User32;

/**
 * Anti Screenshare. Every frame is drawn twice:
 *  1. the normal frame (with everything from the client) goes into a second window that sits exactly on top of the
 *     game window and is excluded from screen capture (Windows "WDA_EXCLUDEFROMCAPTURE") - that is what you see;
 *  2. then the frame is drawn again with every client visual switched off, and that clean frame goes to the real
 *     game window - that is what OBS, Discord, screenshots and screen shares see.
 * Windows 10 (2004) or newer. Real fullscreen is turned into borderless while it is on.
 * The second mode (Stream Window) works the other way round: the game window stays as it is, also in real fullscreen,
 * and a second normal window behind it shows the clean frame for OBS or Discord.
 */
public final class AntiScreenshareModule extends Module {
    static AntiScreenshareModule instance;
    public static final boolean TEST = "stream".equals(System.getProperty("hook.carttest.only"));
    static { if (TEST) StreamProofTest.leaveRealMouseAlone(); }
    /** True while the clean (capture) frame is being drawn: client visuals must stay off. */
    public static volatile boolean CLEAN_PASS = false;
    /** True while the normal frame is drawn with the module on; CLIENT_DREW records whether anything of the client showed up in it. */
    public static volatile boolean FULL_PASS = false, CLIENT_DREW = false;
    /** Clean pass that reuses the world image of the normal frame and only redraws the HUD / screens. */
    public static volatile boolean GUI_ONLY = false;
    /** Set when the world image of this frame was saved and whether the client drew into the world (ESP...). */
    public static boolean WORLD_SNAP = false, WORLD_DIRTY = false;
    private com.mojang.blaze3d.textures.GpuTexture worldCache;

    private static final int WDA_NONE = 0, WDA_EXCLUDEFROMCAPTURE = 0x11;
    private static final int GWL_EXSTYLE = -20, GWLP_HWNDPARENT = -8, GWLP_WNDPROC = -4;
    private static final long WS_EX_NOACTIVATE = 0x08000000L, WS_EX_TOOLWINDOW = 0x80L, WS_EX_LAYERED = 0x80000L, WS_EX_TRANSPARENT = 0x20L;

    private long overlay;
    private org.lwjgl.opengl.GLCapabilities overlayCaps;
    private long overlayHwnd;
    private int readFbo;
    /** Window procedure that makes the overlay invisible to the mouse (clicks go to the game window below). */
    private org.lwjgl.system.windows.WindowProc hitProc;
    private long prevProc;
    private boolean layeredFallback;
    private int hitCheckIn;
    private long lastPresent;
    private long presentPeriod = 1L;
    private boolean singleBuffered;
    /** Exclusive fullscreen was switched to borderless fullscreen (nothing can be drawn over exclusive fullscreen). */
    private long borderlessMonitor;
    private int coverCheck;
    private boolean excluded;
    private int ox = Integer.MIN_VALUE, oy, ow, oh;
    private boolean failed, testShown, streaming;
    private long nextAffinity;
    public static String status = "off";

    public enum Mode {
        Overlay("Same Window"), Window("Stream Window");
        private final String name;

        Mode(String name) { this.name = name; }

        @Override
        public String toString() { return this.name; }
    }

    static final String STREAM_TITLE = "Minecraft Stream";
    final hook.module.setting.ModeSetting<Mode> mode = new hook.module.setting.ModeSetting<>(EncryptedString.of("Mode"), Mode.Overlay, Mode.class);
    final hook.module.setting.BooleanSetting preview = new hook.module.setting.BooleanSetting(EncryptedString.of("Show What Viewers See"), false);
    final hook.module.setting.NumberSetting captureFps = new hook.module.setting.NumberSetting(EncryptedString.of("Capture FPS"), 10.0, 120.0, 60.0, 5.0);
    final hook.module.setting.BooleanSetting hideCursor = new hook.module.setting.BooleanSetting(EncryptedString.of("Hide Mouse In Menus"), true);
    private static final int CURSOR = 0x33001, CURSOR_NORMAL = 0x34001, CURSOR_HIDDEN = 0x34002;
    private boolean cursorHidden;
    /** The pointer has a window of its own; otherwise it is drawn into the game picture. */
    private boolean ownPointer;
    private int caught;
    private int errors;
    private long lastError;

    // ------------------------------------------------------------------ texts written by the client
    private static final java.util.Map<Object, Boolean> OWN = new java.util.IdentityHashMap<>();
    private static final java.util.ArrayDeque<Object> OWN_ORDER = new java.util.ArrayDeque<>();

    /** Whether the text that is being shown right now was written by the client (and not by the server or the game). */
    public static boolean fromClient() {
        try {
            return StackWalker.getInstance().walk(s -> s.limit(10).anyMatch(f -> {
                String n = f.getClassName();
                return n.startsWith("hook.") && !n.startsWith("hook.mixin.") && !n.startsWith("hook.phone.mixin.") || n.startsWith("com.corz.") || n.startsWith("ai.auth.");
            }));
        } catch (Throwable t) {
            return false;
        }
    }

    private static void own(Object o) {
        if (OWN.put(o, Boolean.TRUE) == null) OWN_ORDER.addLast(o);
        while (OWN_ORDER.size() > 600) OWN.remove(OWN_ORDER.pollFirst());
    }

    public static void markMessage(net.minecraft.class_2561 text) { own(text); }
    public static boolean ownMessage(net.minecraft.class_2561 text) { return OWN.containsKey(text); }
    public static void markLine(Object line) { own(line); }
    public static boolean ownLine(Object line) { return OWN.containsKey(line); }

    /** Something of the client is in this frame; world = it may sit in the world image itself (name tags). */
    public static void drew(boolean world) {
        if (!FULL_PASS) return;
        CLIENT_DREW = true;
        if (world && !LAYER_ON && !PAST_WORLD) WORLD_DIRTY = true;
    }

    /** Last clean frame, shown to recorders on frames where no new clean frame is drawn. */
    private com.mojang.blaze3d.textures.GpuTexture cleanCache;
    private long lastClean;

    public AntiScreenshareModule() {
        super(EncryptedString.of("Stream Proof"), EncryptedString.of("Viewers in OBS, Discord, screenshots and recordings only see the plain game. You still see everything."), -1, Category.MISC);
        this.mode.setDescription(EncryptedString.of("Same Window: share the game as always. Stream Window: share the extra window \"" + STREAM_TITLE + "\" instead, it also works in real fullscreen"));
        this.preview.setDescription(EncryptedString.of("Shows a small live picture of what your viewers get, only for you (Same Window mode)"));
        this.captureFps.setDescription(EncryptedString.of("How smooth it is for viewers. Lower gives you more FPS. Discord streams at 30, OBS usually at 60"));
        this.hideCursor.setDescription(EncryptedString.of("Viewers do not see your mouse while a client menu is open"));
        this.addSettings(this.mode, this.captureFps, this.preview, this.hideCursor);
        instance = this;
    }

    /** True when this frame needs a fresh clean frame; otherwise the cached one is put back into the game window. */
    public static boolean wantsCleanFrame(int w, int h) {
        AntiScreenshareModule m = instance;
        if (m == null) return true;
        double fps = m.captureFps.getValue();
        if (m.window()) return System.nanoTime() - m.lastClean >= (long) (1.0e9 / Math.max(1.0, fps));
        var c = m.cleanCache;
        if (c == null || c.isClosed() || c.getWidth(0) != w || c.getHeight(0) != h) return true;
        return System.nanoTime() - m.lastClean >= (long) (1.0e9 / Math.max(1.0, fps));
    }

    /** Keeps a copy of the clean frame that was just drawn. */
    public static void storeClean(com.mojang.blaze3d.textures.GpuTexture main, int w, int h) {
        AntiScreenshareModule m = instance;
        if (m == null) return;
        // steady pacing: next capture frame is due one interval after the last one, without drifting
        long now = System.nanoTime(), iv = (long) (1.0e9 / Math.max(1.0, m.captureFps.getValue()));
        m.lastClean = now - m.lastClean > 2 * iv ? now : m.lastClean + iv;
        var dev = com.mojang.blaze3d.systems.RenderSystem.getDevice();
        var c = m.cleanCache;
        if (c == null || c.isClosed() || c.getWidth(0) != w || c.getHeight(0) != h) {
            m.freeCache();
            c = m.cleanCache = dev.createTexture(() -> "Hook AntiScreenshare clean frame",
                com.mojang.blaze3d.textures.GpuTexture.USAGE_COPY_DST | com.mojang.blaze3d.textures.GpuTexture.USAGE_COPY_SRC,
                com.mojang.blaze3d.textures.TextureFormat.RGBA8, w, h, 1, 1);
        }
        dev.createCommandEncoder().copyTextureToTexture(main, c, 0, 0, 0, 0, 0, w, h);
    }

    private boolean window() {
        return this.mode.isMode(Mode.Window);
    }

    /** Stream Window mode: the clean frame goes into the second window, the game keeps the normal one. */
    public static boolean windowMode() {
        AntiScreenshareModule m = instance;
        return m != null && m.window();
    }

    /** Stream Window mode: keeps the normal frame while the clean one is drawn over it. */
    public static void saveFull(com.mojang.blaze3d.textures.GpuTexture main, int w, int h) {
        AntiScreenshareModule m = instance;
        long before = m.lastClean;
        storeClean(main, w, h);
        m.lastClean = before;
    }

    /** Stream Window mode: the clean frame (now in the main target) goes to the viewers. */
    public static void stream(int tex, int w, int h) {
        long now = System.nanoTime(), iv = (long) (1.0e9 / Math.max(1.0, instance.captureFps.getValue()));
        instance.lastClean = now - instance.lastClean > 2 * iv ? now : instance.lastClean + iv;
        afterFullFrame(tex, w, h);
    }

    /** Puts the last clean frame back into the main target so the game window (what recorders see) stays clean. */
    public static void restoreClean(com.mojang.blaze3d.textures.GpuTexture main, int w, int h) {
        AntiScreenshareModule m = instance;
        if (m == null || m.cleanCache == null) return;
        com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(m.cleanCache, main, 0, 0, 0, 0, 0, w, h);
    }

    // ------------------------------------------------------------------ client layer
    // Everything the client draws into the world (ESP, lines, hitboxes, mod visuals) is drawn into this separate,
    // transparent layer instead of the world image. The world image right before it is the clean one (saved for
    // recorders), the layer is then laid on top for your own view. So the world is only rendered once.

    /** A clean frame is due this frame (decided once at frame start). */
    public static boolean CLEAN_DUE = false;
    /** The world image was saved; from here on client drawing no longer dirties it. */
    public static boolean PAST_WORLD = false;
    /** Client drawing currently goes into the layer. */
    public static boolean LAYER_ON = false;
    private static boolean layerReady, layerUsed, layerCleared;
    private static com.mojang.blaze3d.textures.GpuTextureView layerPrev;
    private net.minecraft.class_6367 layer;
    private static com.mojang.blaze3d.pipeline.RenderPipeline layerBlit;

    /** Frame start (normal pass): clears the client layer. */
    public static void beginFrame(net.minecraft.class_276 target) {
        layerReady = false;
        layerUsed = false;
        PAST_WORLD = false;
        LAYER_ON = false;
        AntiScreenshareModule m = instance;
        if (m == null || !active()) return;
        int w = target.field_1482, h = target.field_1481;
        CLEAN_DUE = wantsCleanFrame(w, h);
        try {
            if (m.layer == null) m.layer = new net.minecraft.class_6367("Hook client layer", w, h, false);
            else if (m.layer.field_1482 != w || m.layer.field_1481 != h) m.layer.method_1234(w, h);
            layerCleared = false; // cleared on first use only - frames without client 3D drawing cost nothing
            layerReady = true;
        } catch (Throwable t) {
            layerReady = false;
        }
    }

    /** Client drawing starts: send it into the layer. */
    public static boolean pushLayer() {
        AntiScreenshareModule m = instance;
        if (!FULL_PASS || !layerReady || LAYER_ON || m == null || m.layer == null) return false;
        if (!layerCleared) {
            try {
                com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().clearColorTexture(m.layer.method_30277(), 0);
            } catch (Throwable t) {
                layerReady = false;
                return false;
            }
            layerCleared = true;
        }
        layerPrev = com.mojang.blaze3d.systems.RenderSystem.outputColorTextureOverride;
        com.mojang.blaze3d.systems.RenderSystem.outputColorTextureOverride = m.layer.method_71639();
        LAYER_ON = true;
        layerUsed = true;
        return true;
    }

    public static void popLayer() {
        if (!LAYER_ON) return;
        com.mojang.blaze3d.systems.RenderSystem.outputColorTextureOverride = layerPrev;
        layerPrev = null;
        LAYER_ON = false;
    }

    /** At the client-3D point (world done, before the hand): save the clean world image when one is needed. */
    public static void worldDone(net.minecraft.class_276 target) {
        AntiScreenshareModule m = instance;
        if (m == null || !FULL_PASS) return;
        PAST_WORLD = true;
        if (WORLD_DIRTY || !CLEAN_DUE) return; // a world-changing visual is on: the clean frame needs a full render
        int w = target.field_1482, h = target.field_1481;
        var main = target.method_30277();
        if (main == null) return;
        var dev = com.mojang.blaze3d.systems.RenderSystem.getDevice();
        var c = m.worldCache;
        if (c == null || c.isClosed() || c.getWidth(0) != w || c.getHeight(0) != h) {
            if (c != null) try { c.close(); } catch (Throwable ignored) {}
            c = m.worldCache = dev.createTexture(() -> "Hook AntiScreenshare world",
                com.mojang.blaze3d.textures.GpuTexture.USAGE_COPY_DST | com.mojang.blaze3d.textures.GpuTexture.USAGE_COPY_SRC,
                com.mojang.blaze3d.textures.TextureFormat.RGBA8, w, h, 1, 1);
        }
        dev.createCommandEncoder().copyTextureToTexture(main, c, 0, 0, 0, 0, 0, w, h);
        WORLD_SNAP = true;
    }

    /** Lays the client layer over the world (your own view only). */
    public static void compositeLayer(net.minecraft.class_276 target) {
        AntiScreenshareModule m = instance;
        if (m == null || !layerUsed || m.layer == null) return;
        if (layerBlit == null) {
            com.mojang.blaze3d.pipeline.RenderPipeline p = com.mojang.blaze3d.pipeline.RenderPipeline.builder(new com.mojang.blaze3d.pipeline.RenderPipeline.Snippet[0])
                .withLocation(net.minecraft.class_2960.method_60655("hook", "pipeline/client_layer_blit"))
                .withVertexShader("core/screenquad").withFragmentShader("core/blit_screen").withSampler("InSampler")
                .withBlend(com.mojang.blaze3d.pipeline.BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
                .withDepthWrite(false).withDepthTestFunction(com.mojang.blaze3d.platform.DepthTestFunction.NO_DEPTH_TEST)
                .withColorWrite(true, false)
                .withVertexFormat(net.minecraft.class_290.field_60033, com.mojang.blaze3d.vertex.VertexFormat.class_5596.field_27379).build();
            layerBlit = hook.mixin.RenderPipelinesAccessor.hook$register(p);
        }
        try (com.mojang.blaze3d.systems.RenderPass pass = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "Hook client layer", target.method_71639(), java.util.OptionalInt.empty())) {
            pass.setPipeline(layerBlit);
            com.mojang.blaze3d.systems.RenderSystem.bindDefaultUniforms(pass);
            pass.bindTexture("InSampler", m.layer.method_71639(), com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().method_75294(com.mojang.blaze3d.textures.FilterMode.NEAREST));
            pass.draw(0, 3);
        }
        layerUsed = false;
    }

    /** Puts the saved world image back so the clean pass only has to draw the HUD on top. */
    public static boolean restoreWorld(com.mojang.blaze3d.textures.GpuTexture main, int w, int h) {
        AntiScreenshareModule m = instance;
        if (m == null || m.worldCache == null || m.worldCache.isClosed()) return false;
        com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(m.worldCache, main, 0, 0, 0, 0, 0, w, h);
        return true;
    }

    /** Test only: lets the overlay show up in screen captures, to check what the player sees. */
    static void testVisible(boolean visible) {
        AntiScreenshareModule m = instance;
        if (m != null && m.overlayHwnd != 0L) { m.testShown = visible; setAffinity(m.overlayHwnd, visible ? WDA_NONE : WDA_EXCLUDEFROMCAPTURE); }
    }

    private void freeLayer() {
        popLayer();
        layerReady = false;
        if (this.layer != null) {
            try { this.layer.method_1238(); } catch (Throwable ignored) {}
            this.layer = null;
        }
    }

    private void freeCache() {
        if (this.worldCache != null) {
            try { this.worldCache.close(); } catch (Throwable ignored) {}
            this.worldCache = null;
        }
        if (this.cleanCache != null) {
            try { this.cleanCache.close(); } catch (Throwable ignored) {}
            this.cleanCache = null;
        }
    }

    public static boolean active() {
        AntiScreenshareModule m = instance;
        return m != null && m.isEnabled() && !m.failed;
    }

    @Override
    public void onEnable() {
        this.failed = false;
        this.errors = 0;
        super.onEnable();
    }

    @Override
    public void onDisable() {
        // the window is destroyed on the render thread at the next frame
        super.onDisable();
    }

    /** Called on the render thread right after the normal frame was drawn into the main render target. */
    public static void afterFullFrame(int colorTexId, int texW, int texH) {
        AntiScreenshareModule m = instance;
        if (m == null) return;
        try {
            if (!m.isEnabled() || m.failed) { m.destroy(); return; }
            m.present(colorTexId, texW, texH);
        } catch (Throwable t) {
            System.err.println("[Stream Proof] " + t);
            try { m.destroy(); } catch (Throwable ignored) {}
            long now = System.currentTimeMillis();
            if (now - m.lastError > 30_000L) m.errors = 0;
            m.lastError = now;
            status = "error: " + t;
            // a hiccup (graphics driver reset, monitor unplugged): the window is made again next frame
            if (++m.errors < 5) return;
            m.failed = true;
            status = "failed: " + t;
            warn(t);
        }
    }

    /** Never fail silently: otherwise you would think you are hidden. */
    private static void warn(Throwable t) {
        class_310 mc = class_310.method_1551();
        mc.execute(() -> {
            say("\u00a7cStream Proof stopped working. \u00a7fViewers CAN see the client now! Turn it off and on again, or try the mode Stream Window. (" + t.getMessage() + ")");
        });
    }

    /** A chat line only you see (it is left out of the clean frame too). */
    private static void say(String text) {
        class_310 mc = class_310.method_1551();
        if (mc.field_1724 != null) mc.field_1724.method_7353(net.minecraft.class_2561.method_43470(text), false);
    }

    /** Called every frame when the module is off, to clean up. */
    public static void idle() {
        AntiScreenshareModule m = instance;
        if (m != null && m.overlay != 0L && (!m.isEnabled() || m.failed)) m.destroy();
    }

    private long mainHandle() {
        return class_310.method_1551().method_22683().method_4490();
    }

    private void create() {
        long main = this.mainHandle();
        this.streaming = this.window();
        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_OPENGL_API);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 2);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE);
        GLFW.glfwWindowHint(GLFW.GLFW_DECORATED, this.streaming ? GLFW.GLFW_TRUE : GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_RESIZABLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        // single-buffered: the overlay never calls SwapBuffers, so stream hooks (Discord Go Live, OBS Game Capture)
        // only ever see the real game window and its clean frame - no black frames, no client visuals
        GLFW.glfwWindowHint(GLFW.GLFW_DOUBLEBUFFER, AntiScreenshareTest.FORCE_DOUBLE ? GLFW.GLFW_TRUE : GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_AUTO_ICONIFY, GLFW.GLFW_FALSE);
        int[] w = new int[1], h = new int[1];
        GLFW.glfwGetWindowSize(main, w, h);
        this.overlay = GLFW.glfwCreateWindow(Math.max(1, w[0]), Math.max(1, h[0]), this.streaming ? STREAM_TITLE : "HookOverlay", 0L, main);
        this.singleBuffered = this.overlay != 0L && !AntiScreenshareTest.FORCE_DOUBLE;
        if (this.overlay == 0L) {
            GLFW.glfwWindowHint(GLFW.GLFW_DOUBLEBUFFER, GLFW.GLFW_TRUE);
            this.overlay = GLFW.glfwCreateWindow(Math.max(1, w[0]), Math.max(1, h[0]), this.streaming ? STREAM_TITLE : "HookOverlay", 0L, main);
        }
        GLFW.glfwDefaultWindowHints();
        if (this.overlay == 0L) throw new IllegalStateException("overlay window could not be created");
        this.overlayHwnd = GLFWNativeWin32.glfwGetWin32Window(this.overlay);
        long mainHwnd = GLFWNativeWin32.glfwGetWin32Window(main);
        if (!this.streaming) {
        // owned by the game window: stays right above it, minimises with it, never shows in the taskbar or takes focus
        User32.SetWindowLongPtr(this.overlayHwnd, GWLP_HWNDPARENT, mainHwnd);
        long ex = User32.GetWindowLongPtr(this.overlayHwnd, GWL_EXSTYLE);
        // a normal (not layered) window: OpenGL in layered windows flickers / goes black on many drivers at high FPS
        User32.SetWindowLongPtr(this.overlayHwnd, GWL_EXSTYLE, ex | WS_EX_NOACTIVATE | WS_EX_TOOLWINDOW);
        // mouse goes straight through to the game window (same thread -> HTTRANSPARENT forwards the hit test)
        this.prevProc = User32.GetWindowLongPtr(this.overlayHwnd, GWLP_WNDPROC);
        final long prevProcF = this.prevProc;
        this.hitProc = org.lwjgl.system.windows.WindowProc.create((hwnd, msg, wParam, lParam) -> {
            if (msg == 0x0084) return -1L;          // WM_NCHITTEST -> HTTRANSPARENT
            if (msg == 0x0021) return 3L;           // WM_MOUSEACTIVATE -> MA_NOACTIVATE
            return User32.nCallWindowProc(prevProcF, hwnd, msg, wParam, lParam);
        });
        User32.SetWindowLongPtr(this.overlayHwnd, GWLP_WNDPROC, this.hitProc.address());
        this.layeredFallback = false;
        this.hitCheckIn = 5;
        this.excluded = setAffinity(this.overlayHwnd, WDA_EXCLUDEFROMCAPTURE);
        if (!this.excluded) throw new IllegalStateException("Windows refused to hide the overlay from capture (needs Windows 10 2004+)");
        }
        long prev = GLFW.glfwGetCurrentContext();
        org.lwjgl.opengl.GLCapabilities mainCaps = org.lwjgl.opengl.GL.getCapabilities();
        GLFW.glfwMakeContextCurrent(this.overlay);
        this.overlayCaps = org.lwjgl.opengl.GL.createCapabilities();
        GLFW.glfwSwapInterval(0);
        this.readFbo = GL30.glGenFramebuffers();
        GLFW.glfwMakeContextCurrent(prev);
        org.lwjgl.opengl.GL.setCapabilities(mainCaps);
        this.ox = Integer.MIN_VALUE;
        this.presentPeriod = presentPeriodNs();
        this.lastPresent = 0L;
        status = "on";
        say(this.streaming ? "\u00a7aStream Proof is on. \u00a7fShare the window \"" + STREAM_TITLE + "\" in OBS or Discord, not the game." : "\u00a7aStream Proof is on. \u00a7fViewers only see the plain game.");
        if (AntiScreenshareTest.ENABLED) System.out.println("ASTEST overlay created singleBuffered=" + this.singleBuffered);
    }

    /**
     * Exclusive fullscreen owns the whole screen, no window can show on top of it. While the module is on, fullscreen
     * is turned into borderless fullscreen (same look, covers the whole monitor) so the overlay can sit above it.
     */
    private void keepBorderless(long main) {
        long mon = GLFW.glfwGetWindowMonitor(main);
        if (mon != 0L) {
            org.lwjgl.glfw.GLFWVidMode vm = GLFW.glfwGetVideoMode(mon);
            if (vm == null) return;
            int[] mx = new int[1], my = new int[1];
            GLFW.glfwGetMonitorPos(mon, mx, my);
            GLFW.glfwSetWindowAttrib(main, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
            // 1 px taller than the monitor: a window that covers the monitor exactly is turned back into exclusive
            // fullscreen by many GPU drivers (NVIDIA OpenGL, fullscreen optimisations) and then nothing can show above it
            GLFW.glfwSetWindowMonitor(main, 0L, mx[0], my[0], vm.width(), vm.height() + 1, GLFW.GLFW_DONT_CARE);
            this.borderlessMonitor = mon;
            this.ox = Integer.MIN_VALUE;
            if (AntiScreenshareTest.ENABLED) System.out.println("ASTEST fullscreen -> borderless");
        } else if (this.borderlessMonitor == 0L && ++this.coverCheck >= 60) {
            // borderless fullscreen from Windows / another mod: a frameless window that covers a monitor exactly is
            // also promoted to exclusive fullscreen by the driver - make it 1 px taller too
            this.coverCheck = 0;
            if (GLFW.glfwGetWindowAttrib(main, GLFW.GLFW_DECORATED) == GLFW.GLFW_FALSE) {
                int[] wx = new int[1], wy = new int[1], ww = new int[1], wh = new int[1];
                GLFW.glfwGetWindowPos(main, wx, wy);
                GLFW.glfwGetWindowSize(main, ww, wh);
                org.lwjgl.PointerBuffer mons = GLFW.glfwGetMonitors();
                if (mons != null) for (int i = 0; i < mons.limit(); i++) {
                    org.lwjgl.glfw.GLFWVidMode vm = GLFW.glfwGetVideoMode(mons.get(i));
                    if (vm == null) continue;
                    int[] mx = new int[1], my = new int[1];
                    GLFW.glfwGetMonitorPos(mons.get(i), mx, my);
                    if (wx[0] == mx[0] && wy[0] == my[0] && ww[0] == vm.width() && wh[0] == vm.height()) {
                        GLFW.glfwSetWindowSize(main, vm.width(), vm.height() + 1);
                        this.ox = Integer.MIN_VALUE;
                        if (AntiScreenshareTest.ENABLED) System.out.println("ASTEST borderless cover -> +1px");
                        break;
                    }
                }
            }
        } else if (this.borderlessMonitor != 0L && !class_310.method_1551().method_22683().method_4498()) {
            // the game left fullscreen itself (F11): give the window its frame back
            GLFW.glfwSetWindowAttrib(main, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
            this.borderlessMonitor = 0L;
        }
    }

    /** Back to real fullscreen when the module is turned off. */
    private void restoreFullscreen() {
        long mon = this.borderlessMonitor;
        this.borderlessMonitor = 0L;
        if (mon == 0L) return;
        long main = this.mainHandle();
        if (!class_310.method_1551().method_22683().method_4498()) {
            GLFW.glfwSetWindowAttrib(main, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
            return;
        }
        org.lwjgl.glfw.GLFWVidMode vm = GLFW.glfwGetVideoMode(mon);
        GLFW.glfwSetWindowAttrib(main, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
        if (vm != null) GLFW.glfwSetWindowMonitor(main, mon, 0, 0, vm.width(), vm.height(), vm.refreshRate());
    }

    /** The overlay is only updated as often as the fastest monitor can show it - more frames are never seen anyway. */
    private static long presentPeriodNs() {
        int hz = 60;
        try {
            org.lwjgl.PointerBuffer mons = GLFW.glfwGetMonitors();
            if (mons != null) for (int i = 0; i < mons.limit(); i++) {
                org.lwjgl.glfw.GLFWVidMode vm = GLFW.glfwGetVideoMode(mons.get(i));
                if (vm != null) hz = Math.max(hz, vm.refreshRate());
            }
        } catch (Throwable ignored) {
        }
        // a bit faster than the refresh rate so every refresh gets a fresh frame
        return (long) (1.0e9 / (hz * 1.5));
    }

    /** Checks once (from the game's own thread) that a click on the overlay really lands on the game window. */
    private void checkClickThrough(long mainHwnd) {
        if (--this.hitCheckIn > 0) return;
        this.hitCheckIn = 600; // and again every few seconds
        try (org.lwjgl.system.MemoryStack st = org.lwjgl.system.MemoryStack.stackPush()) {
            int[] x = new int[1], y = new int[1], w = new int[1], h = new int[1];
            GLFW.glfwGetWindowPos(this.overlay, x, y);
            GLFW.glfwGetWindowSize(this.overlay, w, h);
            long pt = ((long) (y[0] + h[0] / 2) << 32) | ((x[0] + w[0] / 2) & 0xFFFFFFFFL);
            long fn = User32.getLibrary().getFunctionAddress("WindowFromPoint");
            long hit = fn == 0L ? 0L : JNI.callPP(pt, fn);
            if (AntiScreenshareTest.ENABLED) System.out.println("ASTEST clickthrough hit=" + (hit == mainHwnd ? "game" : hit == this.overlayHwnd ? "OVERLAY" : "other"));
            if (hit == this.overlayHwnd) this.useLayeredFallback();
        } catch (Throwable ignored) {
        }
    }

    /** Old way of letting clicks through, only if the normal way does not work on this PC. */
    private void useLayeredFallback() {
        if (this.layeredFallback) return;
        this.layeredFallback = true;
        long ex = User32.GetWindowLongPtr(this.overlayHwnd, GWL_EXSTYLE);
        User32.SetWindowLongPtr(this.overlayHwnd, GWL_EXSTYLE, ex | WS_EX_LAYERED | WS_EX_TRANSPARENT);
        User32.SetLayeredWindowAttributes(this.overlayHwnd, 0, (byte) 255, User32.LWA_ALPHA);
        System.err.println("[Stream Proof] click-through needed the layered fallback");
    }

    private static boolean setAffinity(long hwnd, int affinity) {
        long fn = User32.getLibrary().getFunctionAddress("SetWindowDisplayAffinity");
        if (fn == 0L) return false;
        return JNI.callPI(hwnd, affinity, fn) != 0;
    }

    /** Windows can forget that the overlay is hidden from recordings. Checked every second, put right at once. */
    private void checkHidden() {
        if (this.testShown || System.nanoTime() < this.nextAffinity) return;
        this.nextAffinity = System.nanoTime() + 1_000_000_000L;
        long fn = User32.getLibrary().getFunctionAddress("GetWindowDisplayAffinity");
        if (fn == 0L) return;
        try (org.lwjgl.system.MemoryStack st = org.lwjgl.system.MemoryStack.stackPush()) {
            java.nio.IntBuffer now = st.mallocInt(1);
            if (JNI.callPPI(this.overlayHwnd, org.lwjgl.system.MemoryUtil.memAddress(now), fn) != 0 && now.get(0) == WDA_EXCLUDEFROMCAPTURE) return;
        }
        if (!setAffinity(this.overlayHwnd, WDA_EXCLUDEFROMCAPTURE)) throw new IllegalStateException("Windows shows the overlay to recordings");
    }

    private void present(int tex, int texW, int texH) {
        long main = this.mainHandle();
        if (this.overlay != 0L && this.streaming != this.window()) this.destroy();
        if (this.window()) {
            this.presentStream(main, tex, texW, texH);
            return;
        }
        if (GLFW.glfwGetWindowAttrib(main, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE || GLFW.glfwGetWindowAttrib(main, GLFW.GLFW_VISIBLE) == GLFW.GLFW_FALSE) {
            this.cursor(main, false);
            if (this.overlay != 0L) GLFW.glfwHideWindow(this.overlay);
            if (AntiScreenshareTest.ENABLED) System.out.println("ASTEST overlay hidden (iconified)");
            return;
        }
        this.keepBorderless(main);
        if (this.overlay == 0L) this.create();
        this.checkHidden();
        this.freeMouse();
        this.cursor(main, CLIENT_SCREEN && this.hideCursor.getValue());
        // follow the game window's client area exactly
        int[] x = new int[1], y = new int[1], w = new int[1], h = new int[1];
        GLFW.glfwGetWindowPos(main, x, y);
        GLFW.glfwGetWindowSize(main, w, h);
        boolean moved = false;
        if (x[0] != this.ox || y[0] != this.oy || w[0] != this.ow || h[0] != this.oh) {
            moved = true;
            this.ox = x[0]; this.oy = y[0]; this.ow = w[0]; this.oh = h[0];
            GLFW.glfwSetWindowPos(this.overlay, x[0], y[0]);
            GLFW.glfwSetWindowSize(this.overlay, Math.max(1, w[0]), Math.max(1, h[0]));
        }
        if (GLFW.glfwGetWindowAttrib(this.overlay, GLFW.GLFW_VISIBLE) == GLFW.GLFW_FALSE) { GLFW.glfwShowWindow(this.overlay); moved = true; }
        if (this.hitCheckIn > 0) this.checkClickThrough(GLFWNativeWin32.glfwGetWin32Window(main));
        // only as often as the monitor can show (saves FPS, steadier frame pacing)
        long nowNs = System.nanoTime();
        if (!moved && nowNs - this.lastPresent < this.presentPeriod) return;
        this.lastPresent = nowNs - this.lastPresent > 4 * this.presentPeriod ? nowNs : this.lastPresent + this.presentPeriod;

        this.blit(main, tex, texW, texH);
    }

    /** The second window: a normal one behind the game, as big as the game, that OBS and Discord can pick. */
    private void presentStream(long main, int tex, int texW, int texH) {
        this.cursor(main, false);
        this.freeMouse();
        if (this.overlay == 0L) this.create();
        if (GLFW.glfwWindowShouldClose(this.overlay)) {
            this.destroy();
            this.toggle(false);
            say("\u00a7eStream Proof is off, \u00a7fyou closed its window.");
            return;
        }
        int[] w = new int[1], h = new int[1];
        GLFW.glfwGetWindowSize(main, w, h);
        if (w[0] > 0 && h[0] > 0 && (w[0] != this.ow || h[0] != this.oh)) {
            this.ow = w[0]; this.oh = h[0];
            GLFW.glfwSetWindowSize(this.overlay, w[0], h[0]);
        }
        if (GLFW.glfwGetWindowAttrib(this.overlay, GLFW.GLFW_VISIBLE) == GLFW.GLFW_FALSE) {
            int[] x = new int[1], y = new int[1];
            GLFW.glfwGetWindowPos(main, x, y);
            GLFW.glfwSetWindowPos(this.overlay, x[0] + 24, y[0] + 24);
            GLFW.glfwShowWindow(this.overlay);
            // behind the game, without taking the focus
            this.behind(GLFWNativeWin32.glfwGetWin32Window(main));
        }
        this.stayBehind(main);
        this.blit(main, tex, texW, texH);
    }

    private void behind(long mainHwnd) {
        User32.SetWindowPos(this.overlayHwnd, mainHwnd, 0, 0, 0, 0, User32.SWP_NOMOVE | User32.SWP_NOSIZE | User32.SWP_NOACTIVATE);
    }

    private long nextOrder;
    /** Leaving fullscreen can bring the second window in front of the game, it would take the mouse. While you play it stays behind. */
    private void stayBehind(long main) {
        long now = System.nanoTime();
        if (now < this.nextOrder || GLFW.glfwGetWindowAttrib(main, GLFW.GLFW_FOCUSED) == GLFW.GLFW_FALSE) return;
        this.nextOrder = now + 100_000_000L;
        long fn = User32.getLibrary().getFunctionAddress("GetWindow"), mainHwnd = GLFWNativeWin32.glfwGetWin32Window(main);
        if (fn == 0L) return;
        long above = mainHwnd;
        for (int i = 0; i < 500 && (above = JNI.callPP(above, 3, fn)) != 0L; i++) {
            if (above == this.overlayHwnd) { this.behind(mainHwnd); return; }
        }
    }

    /** A menu is open, so the mouse has to be free. Whatever left it caught, it is let go again. */
    private void freeMouse() {
        class_310 mc = class_310.method_1551();
        if (mc.field_1755 == null || !mc.field_1729.method_1613()) this.caught = 0;
        else if (++this.caught > 5) { this.caught = 0; mc.field_1729.method_1610(); }
    }

    /** Draws a picture of the game into the second window. */
    private void blit(long main, int tex, int texW, int texH) {
        // make sure the game's GL work on the frame is submitted before the other context reads it
        long fence = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
        GL11.glFlush();
        long prev = GLFW.glfwGetCurrentContext();
        org.lwjgl.opengl.GLCapabilities mainCaps = org.lwjgl.opengl.GL.getCapabilities();
        GLFW.glfwMakeContextCurrent(this.overlay);
        org.lwjgl.opengl.GL.setCapabilities(this.overlayCaps);
        long back = 0L;
        try {
            GL32.glWaitSync(fence, 0, GL32.GL_TIMEOUT_IGNORED);
            int[] fw = new int[1], fh = new int[1];
            GLFW.glfwGetFramebufferSize(this.overlay, fw, fh);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, this.readFbo);
            GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, tex, 0);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, 0);
            GL11.glViewport(0, 0, fw[0], fh[0]);
            int filter = texW == fw[0] && texH == fh[0] ? GL11.GL_NEAREST : GL11.GL_LINEAR;
            var small = this.cleanCache;
            if (!this.streaming && this.preview.getValue() && small != null && !small.isClosed() && small instanceof net.minecraft.class_10868) {
                // the game goes around the small picture, never under it: there is only one buffer, painting twice flickers
                int bw = Math.max(1, fh[0] / 540), pw = fw[0] / 4 + 2 * bw, ph = fh[0] / 4 + 2 * bw, px = fw[0] - pw - 12 + bw, py = fh[0] - ph - 12 + bw;
                int[][] parts = {{0, 0, px, fh[0]}, {px, 0, fw[0] - px, py}, {px, py + ph, fw[0] - px, fh[0] - py - ph}, {px + pw, py, fw[0] - px - pw, ph}};
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
                for (int[] p : parts) {
                    if (p[2] <= 0 || p[3] <= 0) continue;
                    GL11.glScissor(p[0], p[1], p[2], p[3]);
                    GL30.glBlitFramebuffer(0, 0, texW, texH, 0, 0, fw[0], fh[0], GL11.GL_COLOR_BUFFER_BIT, filter);
                }
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
                this.drawPreview(fw[0], fh[0]);
            } else {
                GL30.glBlitFramebuffer(0, 0, texW, texH, 0, 0, fw[0], fh[0], GL11.GL_COLOR_BUFFER_BIT, filter);
            }
            if (this.cursorHidden && !this.ownPointer) this.drawCursor(main, fw[0], fh[0]);
            if (AntiScreenshareLeakTest.ON) AntiScreenshareLeakTest.window(fw[0], fh[0]);
            if (AntiScreenshareTest.ENABLED) AntiScreenshareTest.overlayProbe(fw[0], fh[0]);
            GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, 0, 0);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, 0);
            back = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
            GL11.glFlush();
            if (this.singleBuffered) GL11.glFlush(); else GLFW.glfwSwapBuffers(this.overlay);
        } finally {
            GLFW.glfwMakeContextCurrent(prev);
            org.lwjgl.opengl.GL.setCapabilities(mainCaps);
            GL32.glDeleteSync(fence);
            // the game must not overwrite the frame before the overlay has read it
            if (back != 0L) { GL32.glWaitSync(back, 0, GL32.GL_TIMEOUT_IGNORED); GL32.glDeleteSync(back); }
        }
    }

    /** The small live picture of what viewers get, in the top right corner with a thin frame. */
    private void drawPreview(int fw, int fh) {
        var c = this.cleanCache;
        if (c == null || c.isClosed() || !(c instanceof net.minecraft.class_10868 gl)) return;
        int w = fw / 4, h = fh / 4, x = fw - w - 12, y = fh - h - 12, b = Math.max(1, fh / 540);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glClearColor(0.9f, 0.25f, 0.25f, 1.0f);
        for (int[] e : new int[][]{{x - b, y - b, w + 2 * b, b}, {x - b, y + h, w + 2 * b, b}, {x - b, y, b, h}, {x + w, y, b, h}}) {
            GL11.glScissor(e[0], e[1], e[2], e[3]);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, gl.method_68427(), 0);
        GL30.glBlitFramebuffer(0, 0, c.getWidth(0), c.getHeight(0), x, y, x + w, y + h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
    }

    /** While the viewers' picture is drawn the open client menu is put aside. What would change menus or the mouse then waits. */
    public static boolean SCREEN_AWAY = false;
    private static final java.util.ArrayDeque<Runnable> LATER = new java.util.ArrayDeque<>();
    public static void later(Runnable r) { LATER.add(r); }
    public static void runLater() {
        for (Runnable r; (r = LATER.poll()) != null; ) {
            try { r.run(); } catch (Throwable t) { System.err.println("[Stream Proof] " + t); }
        }
    }

    /** A client screen is open this frame (recordings see the game without it). */
    public static boolean CLIENT_SCREEN = false;

    /** Hides the real mouse pointer over the game while a client menu is open (our own one is drawn in the overlay). */
    private void cursor(long main, boolean hide) {
        int mode = GLFW.glfwGetInputMode(main, CURSOR);
        // only while you are in the game: with another program in front the mouse is that program's business
        if (hide && GLFW.glfwGetWindowAttrib(main, GLFW.GLFW_FOCUSED) == GLFW.GLFW_FALSE) hide = false;
        if (hide && mode == CURSOR_NORMAL) GLFW.glfwSetInputMode(main, CURSOR, CURSOR_HIDDEN);
        else if (!hide && this.cursorHidden && mode == CURSOR_HIDDEN) GLFW.glfwSetInputMode(main, CURSOR, CURSOR_NORMAL);
        this.cursorHidden = hide && (mode == CURSOR_NORMAL || mode == CURSOR_HIDDEN);
        if (this.cursorHidden) {
            float[] sx = new float[1], sy = new float[1];
            GLFW.glfwGetWindowContentScale(main, sx, sy);
            this.ownPointer = StreamPointer.show(GLFWNativeWin32.glfwGetWin32Window(main), this.overlayHwnd, sx[0]);
        } else {
            StreamPointer.hide();
            this.ownPointer = false;
        }
    }

    static long window2() { return instance.overlayHwnd; }
    static boolean drawsPointer() { return instance.cursorHidden && (StreamPointer.shown || System.nanoTime() - instance.pointerDrawn < 150_000_000L); }
    private long pointerDrawn;

    private void drawCursor(long main, int fw, int fh) {
        double[] cx = new double[1], cy = new double[1];
        this.pointerDrawn = System.nanoTime();
        GLFW.glfwGetCursorPos(main, cx, cy);
        if (cx[0] < 0 || cy[0] < 0 || cx[0] >= this.ow || cy[0] >= this.oh) return;
        float[] sx = new float[1], sy = new float[1];
        GLFW.glfwGetWindowContentScale(main, sx, sy);
        float s = Math.max(1.0f, sx[0]);
        int px = (int) (cx[0] * fw / Math.max(1, this.ow)), py = (int) (cy[0] * fh / Math.max(1, this.oh));
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        for (int r = 0; r < StreamPointer.ARROW.length; r++) {
            String row = StreamPointer.ARROW[r];
            int y0 = Math.round(r * s), y1 = Math.round((r + 1) * s);
            for (int a = 0; a < row.length(); ) {
                char c = row.charAt(a);
                int b = a;
                while (b < row.length() && row.charAt(b) == c) b++;
                if (c != ' ') {
                    float v = c == 'o' ? 1.0f : 0.0f;
                    int x0 = Math.round(a * s), x1 = Math.round(b * s);
                    GL11.glScissor(px + x0, fh - py - y1, x1 - x0, y1 - y0);
                    GL11.glClearColor(v, v, v, 1.0f);
                    GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
                }
                a = b;
            }
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    private void destroy() {
        try { this.cursor(this.mainHandle(), false); } catch (Throwable ignored) {}
        this.freeCache();
        this.freeLayer();
        try { this.restoreFullscreen(); } catch (Throwable ignored) {}
        if (this.overlay == 0L) return;
        long prev = GLFW.glfwGetCurrentContext();
        org.lwjgl.opengl.GLCapabilities mainCaps = org.lwjgl.opengl.GL.getCapabilities();
        try {
            GLFW.glfwMakeContextCurrent(this.overlay);
            if (this.overlayCaps != null) org.lwjgl.opengl.GL.setCapabilities(this.overlayCaps);
            if (this.readFbo != 0) GL30.glDeleteFramebuffers(this.readFbo);
        } catch (Throwable ignored) {
        } finally {
            GLFW.glfwMakeContextCurrent(prev);
            org.lwjgl.opengl.GL.setCapabilities(mainCaps);
        }
        if (AntiScreenshareTest.ENABLED) System.out.println("ASTEST overlay destroyed");
        if (this.hitProc != null) {
            try { User32.SetWindowLongPtr(this.overlayHwnd, GWLP_WNDPROC, this.prevProc); } catch (Throwable ignored) {}
        }
        GLFW.glfwDestroyWindow(this.overlay);
        if (this.hitProc != null) { this.hitProc.free(); this.hitProc = null; }
        this.overlay = 0L;
        this.overlayHwnd = 0L;
        this.readFbo = 0;
        this.overlayCaps = null;
        status = "off";
    }
}
