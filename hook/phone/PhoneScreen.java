package hook.phone;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_437;

/**
 * The Hook Phone, held in your left hand. Unfocused it sits at the side and is drawn over the HUD while you keep
 * playing; focused it moves to the middle, grows and is the open screen (mouse and keys go to the phone).
 * Swipe up on the bottom bar to leave an app; Esc on the home screen (or the power button) puts the phone away.
 */
public final class PhoneScreen extends class_437 {
    static PhoneScreen current;

    /** Zoom of the phone camera while it is open (1 = none); used by the game's field of view. */
    public static float cameraZoom() {
        PhoneScreen s = current;
        if (s == null || !(s.app instanceof PhoneApps.Camera c)) return 1f;
        return c.zoomShown;
    }

    /** Selfie camera distance (arm's length) while the phone's front camera is on, else 0. */
    public static float selfieDistance() {
        PhoneScreen s = current;
        if (!(s != null && s.app instanceof PhoneApps.Camera c && c.selfie)) return 0f;
        // zoomed out (wide lens) the arm reaches further: more of you and around you is in the picture
        return c.zoomShown < 1f ? 1.15f + (1f - c.zoomShown) * 1.0f : 1.15f;
    }

    /** Focused: big in the middle and taking the mouse. Unfocused: at the side while you play. */
    boolean focused = true;
    private float focusT = -1f;
    private boolean putAway;
    private long volumeAt, powerAt, volUpAt, volDownAt;
    private float volShown = -1f;

    /** Takes the phone out (only when it is not out yet). */
    static PhoneScreen takeOut(boolean focused) {
        PhoneModule.ensureOn();
        if (current != null) {
            current.setFocused(focused);
            return current;
        }
        PhoneScreen s = new PhoneScreen();
        s.focused = focused;
        s.focusT = focused ? 1f : 0f;
        s.shown();
        if (focused) class_310.method_1551().method_1507(s);
        return s;
    }

    /** Held mode: the phone keeps its place and size, the mouse uses it only while the focus key is held down. */
    boolean held;

    void setFocused(boolean f) {
        setFocused(f, false);
    }

    void setFocused(boolean f, boolean inPlace) {
        class_310 mc = class_310.method_1551();
        if (this.closingAt >= 0) return;
        this.held = f && inPlace;
        this.mouseDown = false;
        this.homeSwipe = false;
        this.swipeUp = 0f;
        this.pending = -1;
        this.pendingAction = null;
        if (f) {
            this.focused = true;
            if (mc.field_1755 != this) mc.method_1507(this);
        } else {
            this.focused = false;
            this.focus = null;
            this.sideHintAt = System.currentTimeMillis();
            if (this.app instanceof PhoneApps.Camera c) c.cancelShot(this);
            if (mc.field_1755 == this) mc.method_1507(null);
        }
    }

    private long sideHintAt = System.currentTimeMillis();

    /** Puts the phone away at once (world left, module turned off): no animation. */
    static void forceAway() {
        PhoneScreen s = current;
        if (s == null) return;
        s.putAway = true;
        if (s.app instanceof PhoneApps.Camera c) c.cancelShot(s);
        if (class_310.method_1551().field_1755 == s) class_310.method_1551().method_1507(null);
        s.finish();
    }

    /** Self-test: runs the action of a random button on screen right now (like a click on it). */
    void tapRandomForTest(java.util.Random r) {
        if (this.hitActions.isEmpty() || this.closingAt >= 0) return;
        int i = r.nextInt(this.hitActions.size());
        float[] b = this.hits.get(i);
        // the power button would end the test run early: leave it out
        if (b[0] >= this.sx0 + PhoneGfx.W * this.g.p) return;
        this.hitActions.get(i).run();
    }

    boolean onHome() {
        return this.app == null && !this.appClosing && this.closingAt < 0;
    }

    /** Draws the phone at the side while you play (called from the HUD). */
    static void renderSide(class_332 ctx) {
        PhoneScreen s = current;
        class_310 mc = class_310.method_1551();
        if (s == null || s.focused || mc.field_1755 == s || mc.field_1690.field_1842) return;
        if (s.app instanceof PhoneApps.Camera && s.closingAt < 0) {
            // what an unfocused photo will keep: corner marks around the crosshair
            float sc = Math.max(1f, (float) mc.method_22683().method_4495());
            int[] r = PhoneApps.Camera.centreRect();
            ctx.method_51448().pushMatrix();
            ctx.method_51448().scale(1f / sc, 1f / sc);
            int len = Math.round(Math.min(r[2] - r[0], r[3] - r[1]) * 0.08f), t = Math.max(2, Math.round(sc));
            int c = 0xCCFFFFFF;
            for (int i = 0; i < 4; i++) {
                int x = i % 2 == 0 ? r[0] : r[2], y = i < 2 ? r[1] : r[3], dx = i % 2 == 0 ? 1 : -1, dy = i < 2 ? 1 : -1;
                ctx.method_25294(Math.min(x, x + dx * len), Math.min(y, y + dy * t), Math.max(x, x + dx * len), Math.max(y, y + dy * t), c);
                ctx.method_25294(Math.min(x, x + dx * t), Math.min(y, y + dy * len), Math.max(x, x + dx * t), Math.max(y, y + dy * len), c);
            }
            ctx.method_51448().popMatrix();
        }
        s.method_25394(ctx, -100000, -100000, 0f);
        // for a few seconds after it lands at the side: which key gives the phone the mouse
        long age = System.currentTimeMillis() - s.sideHintAt;
        PhoneModule m = PhoneModule.instance;
        if (age < 5000L && s.closingAt < 0 && s.g != null && m != null) {
            float a = age < 4500L ? 1f : 1f - (age - 4500L) / 500f;
            String label = "Hold " + PhoneHud.keyName(m.focusKey.getValue(), "Focus key") + " - use phone";
            PhoneGfx g = s.g;
            float sc = Math.max(1f, (float) mc.method_22683().method_4495());
            ctx.method_51448().pushMatrix();
            ctx.method_51448().scale(1f / sc, 1f / sc);
            int sa = g.alpha;
            g.alpha = Math.round(255 * a);
            float w = g.tw(label, 0.6f) + 12;
            g.round(PhoneGfx.W / 2 - w / 2, -BEZ_TOP - 18, w, 12, 6, 0xE0141519);
            g.textC(label, PhoneGfx.W / 2, -BEZ_TOP - 12 - g.th(0.6f) / 2, 0xFFFFFFFF, 0.6f);
            g.alpha = sa;
            ctx.method_51448().popMatrix();
        }
    }

    private void shown() {
        if (current == this) return;
        if (current != null) current.finish();
        current = this;
        PhoneNet.phoneOpen = true;
        PhoneNet.wake();
        PhoneSounds.tap();
    }

    /** The phone is put away for real (end of the closing animation). */
    private void finish() {
        if (current == this) current = null;
        PhoneNet.phoneOpen = false;
        if (this.app != null) this.app.closed();
        this.app = null;
        PhoneNet.wake();
    }
    static final float BEZ_X = 5.5f, BEZ_TOP = 5.5f, BEZ_BOT = 5.5f; // almost no bezel, like a modern phone
    static final float BODY_W = PhoneGfx.W + BEZ_X * 2, BODY_H = PhoneGfx.H + BEZ_TOP + BEZ_BOT;

    final PhoneData data = PhoneData.get();
    PhoneGfx g;
    float mx = -1, my = -1;
    boolean mouseDown;
    static int lastFills;
    private final long openedAt = System.nanoTime();
    private long closingAt = -1L;
    PhoneApps.App app;
    private PhoneApps.App closingApp;
    private long appAt;
    private boolean appClosing;
    private float iconX = PhoneGfx.W / 2, iconY = PhoneGfx.H / 2;
    private final List<float[]> hits = new ArrayList<>();
    private final List<Runnable> hitActions = new ArrayList<>();
    private long homePressAt;
    private PhoneNet.Banner banner;
    private long bannerAt;
    private float dragStartY, dragStartX, dragLastY, dragLastX;
    boolean dragging;
    private boolean homeSwipe;
    private float swipeUp;
    PhoneUi.Field focus;
    private float sx0, sy0;
    long frameNanos, lastNanos;
    float dt = 0.016f;
    final PhoneApps.Home home = new PhoneApps.Home();
    /** Set while a photo is taken: the phone is hidden for a frame. */
    int hideFrames;

    public PhoneScreen() {
        super(class_2561.method_43473());
    }

    public static void open(String appId) {
        PhoneScreen s = takeOut(true);
        if (appId != null) s.launch(PhoneApps.create(appId), PhoneGfx.W / 2, PhoneGfx.H / 2);
    }

    static boolean viewingChess(String id) {
        PhoneScreen s = current;
        return s != null && s.closingAt < 0 && s.app instanceof PhoneChess.ChessApp c && c.open != null && id.equals(c.open.id);
    }

    static boolean viewingChat(String uuid) {
        PhoneScreen s = current;
        return s != null && s.closingAt < 0 && s.app instanceof PhoneApps.Messages m && uuid.equals(m.chat);
    }

    @Override
    protected void method_25426() {
        this.focused = true;
        if (this.focusT < 0) this.focusT = 1f;
        shown();
    }

    @Override
    public void method_25432() {
        // another screen took over (or focus was given up): the phone stays out at the side
        if (this.putAway) finish();
        else this.focused = false;
    }

    // ------------------------------------------------------------------ theme

    boolean dark() {
        return this.data.settings.dark;
    }

    int bg() {
        return dark() ? 0xFF0F1015 : 0xFFF2F2F7;
    }

    int card() {
        return dark() ? 0xFF1C1D24 : 0xFFFFFFFF;
    }

    int fg() {
        return dark() ? 0xFFF4F4F6 : 0xFF141418;
    }

    int sub() {
        return dark() ? 0xFF9C9DA6 : 0xFF6E6E76;
    }

    int sep() {
        return dark() ? 0x1FFFFFFF : 0x1F000000;
    }

    int accent() {
        return this.data.settings.accent;
    }

    // ------------------------------------------------------------------ geometry

    private float scale() {
        return Math.max(1.0f, (float) class_310.method_1551().method_22683().method_4495());
    }

    /** The phone's scale at the side: its own size setting times the size set in the HUD editor. */
    static float sideScale(int sw, int sh, float hudScale) {
        float f = new float[]{0.53f, 0.61f, 0.70f}[Math.max(0, Math.min(2, PhoneData.get().settings.phoneSize))];
        float p = f * sh / 410f; // scale from the old full height, so slimmer bezels really make the phone shorter
        p = Math.min(p, sw * 0.36f / BODY_W) * hudScale;
        // whole pixels per quarter point keep the bezel blocks even
        return Math.max(0.5f, Math.round(p * 4f) / 4f);
    }

    /** Where the phone sits at the side when it was never moved in the HUD editor. */
    static float[] sideDefault(int sw, int sh, float w, float h) {
        return new float[]{Math.max(sw * 0.05f, 24f), sh - h - sh * 0.17f}; // held up a bit, the arm shows below
    }

    private float[] layout() {
        int sw = class_310.method_1551().method_22683().method_4489(), sh = class_310.method_1551().method_22683().method_4506();
        float p = sideScale(sw, sh, hook.feature.HudModule.phoneScale());
        float[] at = hook.feature.HudModule.phonePos(BODY_W * p, BODY_H * p, sw, sh);
        if (at == null) at = sideDefault(sw, sh, BODY_W * p, BODY_H * p);
        float x = at[0];
        float y = at[1];
        // focused: bigger, in the middle of the screen
        float fp = Math.min(Math.max(p, sideScale(sw, sh, 1f)) * PhoneModule.focusScale(), sh * 0.9f / BODY_H);
        fp = Math.max(p, Math.round(fp * 4f) / 4f);
        float fx = sw / 2f - BODY_W * fp / 2f, fy = (sh - BODY_H * fp) / 2f;
        float target = this.focused && !this.held ? 1f : 0f;
        if (this.focusT < 0) this.focusT = target;
        this.focusT += (target - this.focusT) * Math.min(1f, this.dt * 12f);
        if (Math.abs(target - this.focusT) < 0.002f) this.focusT = target;
        float e = ease(this.focusT);
        float P = p + (fp - p) * e;
        if (this.focusT == 0f || this.focusT == 1f) P = Math.round(P * 4f) / 4f;
        float X = x + (fx - x) * e, Y = y + (fy - y) * e;
        return new float[]{X, Y, P, BODY_W * P, BODY_H * P, sw, sh, p, x, y + BODY_H * p};
    }

    private float openAmount() {
        long now = System.nanoTime();
        if (this.closingAt >= 0) {
            float t = Math.min(1f, (now - this.closingAt) / 1e6f / 200f);
            return 1f - t * t;
        }
        float t = Math.min(1f, (now - this.openedAt) / 1e6f / 260f);
        return 1f - (float) Math.pow(1f - t, 3);
    }

    /** Every tick: a phone being put away always ends up away, even when it is not drawn (HUD hidden). */
    static void tickClose() {
        PhoneScreen s = current;
        if (s == null || s.closingAt < 0 || System.nanoTime() - s.closingAt < 600_000_000L) return;
        s.putAway = true;
        class_310 mc = class_310.method_1551();
        if (mc.field_1755 == s) mc.method_1507(null);
        if (current == s) s.finish();
    }

    void close() {
        if (this.closingAt < 0) {
            this.closingAt = System.nanoTime();
            PhoneSounds.tap();
        }
    }

    // ------------------------------------------------------------------ apps

    void launch(PhoneApps.App a, float fromX, float fromY) {
        if (a == null) return;
        if (this.app != null) this.app.closed();
        this.app = a;
        this.appAt = System.nanoTime();
        this.appClosing = false;
        this.closingApp = null;
        this.iconX = fromX;
        this.iconY = fromY;
        this.focus = null;
        a.opened(this);
        PhoneSounds.tap();
    }

    void closeApp() {
        if (this.app == null || this.appClosing) return;
        this.app.closed();
        this.closingApp = this.app;
        this.app = null;
        this.appClosing = true;
        this.appAt = System.nanoTime();
        this.focus = null;
    }

    void homeButton() {
        this.homePressAt = System.nanoTime();
        if (PhoneCall.busy() && PhoneApps.CallUi.minimized) {
            // nothing special: the home button behaves the same during a call
        }
        if (this.app != null || this.appClosing && this.closingApp != null) {
            if (this.app != null) closeApp();
        } else {
            close();
        }
    }

    // ------------------------------------------------------------------ hit testing

    /** Registers a clickable box (in points). Returns true when the mouse is over it. */
    boolean hit(float x, float y, float w, float h, Runnable action) {
        float[] r = {this.g.X(x), this.g.Y(y), this.g.X(x + w), this.g.Y(y + h)};
        this.hits.add(r);
        this.hitActions.add(action);
        return over(x, y, w, h);
    }

    boolean over(float x, float y, float w, float h) {
        return this.mx >= x && this.mx < x + w && this.my >= y && this.my < y + h;
    }

    // ------------------------------------------------------------------ render

    @Override
    public void method_25420(class_332 ctx, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void method_25394(class_332 ctx, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        lastFills = PhoneGfx.fills;
        PhoneGfx.fills = 0;
        this.dt = this.lastNanos == 0 ? 0.016f : Math.min(0.1f, (now - this.lastNanos) / 1e9f);
        this.lastNanos = now;
        PhoneCall.renderTick();
        float open = openAmount();
        if (this.closingAt >= 0 && open <= 0.001f) {
            this.putAway = true;
            if (class_310.method_1551().field_1755 == this) class_310.method_1551().method_1507(null);
            else finish();
            return;
        }
        if (this.hideFrames > 0) {
            this.hideFrames--;
            if (this.app instanceof PhoneApps.Camera cam) cam.captureNow(this);
            return;
        }
        float s = scale();
        float[] L = layout();
        // YouTube full screen: the phone turns sideways
        boolean wantLand = (this.app instanceof PhoneApps.YouTube && PhoneYouTube.land || this.app instanceof PhoneApps.Netflix && PhoneNetflix.land) && !this.appClosing && this.closingAt < 0;
        if (!(this.app instanceof PhoneApps.Netflix)) PhoneNetflix.tidy();
        float lt = wantLand ? 1f : 0f;
        if (this.landT < 0) this.landT = lt;
        this.landT += (lt - this.landT) * Math.min(1f, this.dt * 9f);
        if (Math.abs(lt - this.landT) < 0.004f) this.landT = lt;
        if (this.landT > 0f) {
            renderLand(ctx, mouseX, mouseY, s, L, open);
            return;
        }
        float p = L[2];
        float slide = (1f - open) * (L[4] + L[6] * 0.05f);
        float bx = L[0], by = L[1] + slide;
        this.sx0 = bx + BEZ_X * p;
        this.sy0 = by + BEZ_TOP * p;
        this.hits.clear();
        this.hitActions.clear();
        ctx.method_51448().pushMatrix();
        ctx.method_51448().scale(1f / s, 1f / s);
        try {
            this.g = new PhoneGfx(ctx, this.sx0, this.sy0, p);
            this.g.ts = new float[]{0.85f, 1f, 1.2f}[Math.max(0, Math.min(2, this.data.settings.textSize))];
            this.mx = (mouseX * s - this.sx0) / p;
            this.my = (mouseY * s - this.sy0) / p;
            if (this.focusT > 0.01f) ctx.method_25294(0, 0, (int) L[5], (int) L[6], PhoneGfx.alpha(0xFF000000, 0.35f * ease(this.focusT) * open));
            drawArm(ctx, bx, by, p);
            drawBody(ctx, bx, by, p);
            drawScreen(ctx);
            screenCorners(ctx, p);
        } finally {
            ctx.method_51448().popMatrix();
        }
    }

    /** 0 = upright, 1 = sideways. */
    float landT = -1f;

    boolean isLand() {
        return this.landT >= 1f;
    }

    /** The phone turned sideways (or turning): the body rotates, the wide screen shows the video edge to edge. */
    private void renderLand(class_332 ctx, int mouseX, int mouseY, float s, float[] L, float open) {
        int sw = (int) L[5], sh = (int) L[6];
        float e = ease(this.landT), fe = ease(Math.max(0f, Math.min(1f, this.focusT)));
        float pP = L[2], pcx = L[0] + BODY_W * pP / 2, pcy = L[1] + BODY_H * pP / 2;
        // at the side: where the upright phone stands (bottom left), never wider than half the screen; focused: big, centred
        float sideP = Math.max(1f, Math.round(Math.min(L[7], sw * 0.5f / BODY_H) * 4f) / 4f);
        float focP = Math.max(1f, Math.round(Math.min(sw * 0.92f / BODY_H, sh * 0.86f / BODY_W) * 4f) / 4f);
        float lp = sideP + (focP - sideP) * fe;
        float lcxS = L[8] + BODY_H * sideP / 2, lcyS = L[9] - BODY_W * sideP / 2;
        lcxS = Math.min(lcxS, sw - BODY_H * sideP / 2 - 4);
        float lcx = lcxS + (sw / 2f - lcxS) * fe, lcy = lcyS + (sh / 2f - lcyS) * fe;
        float P = pP + (lp - pP) * e, cx = pcx + (lcx - pcx) * e, cy = pcy + (lcy - pcy) * e;
        cy += (1f - open) * (BODY_W * P + sh * 0.05f);
        this.hits.clear();
        this.hitActions.clear();
        ctx.method_51448().pushMatrix();
        ctx.method_51448().scale(1f / s, 1f / s);
        try {
            if (this.focusT > 0.01f) ctx.method_25294(0, 0, sw, sh, PhoneGfx.alpha(0xFF000000, 0.35f * fe * open));
            ctx.method_51448().pushMatrix();
            ctx.method_51448().translate(cx, cy);
            ctx.method_51448().rotate((float) (-Math.PI / 2 * e));
            float bx = -BODY_W * P / 2, by = -BODY_H * P / 2;
            this.sx0 = bx + BEZ_X * P;
            this.sy0 = by + BEZ_TOP * P;
            int before = this.hits.size();
            drawBody(ctx, bx, by, P);
            // the side buttons do not line up with the mouse once turned
            while (this.hits.size() > before) {
                this.hits.remove(this.hits.size() - 1);
                this.hitActions.remove(this.hitActions.size() - 1);
            }
            if (this.landT < 1f) ctx.method_25294(Math.round(this.sx0), Math.round(this.sy0), Math.round(this.sx0 + PhoneGfx.W * P), Math.round(this.sy0 + PhoneGfx.H * P), 0xFF000000);
            float lx = Math.round(cx + this.sy0), ly = Math.round(cy - (this.sx0 + PhoneGfx.W * P));
            ctx.method_51448().popMatrix();
            this.sx0 = lx;
            this.sy0 = ly;
            this.g = new PhoneGfx(ctx, lx, ly, P);
            this.g.ts = new float[]{0.85f, 1f, 1.2f}[Math.max(0, Math.min(2, this.data.settings.textSize))];
            this.mx = (mouseX * s - lx) / P;
            this.my = (mouseY * s - ly) / P;
            if (this.landT >= 1f && this.app instanceof PhoneApps.YouTube yt) {
                PhoneGfx g = this.g;
                g.clip(0, 0, PhoneGfx.H, PhoneGfx.W);
                g.rect(0, 0, PhoneGfx.H, PhoneGfx.W, 0xFF000000);
                yt.renderLand(this, g);
                drawVolume(g);
                landHomeBar(g);
                g.cornerMaskPx(g.X(0), g.Y(0), g.X(PhoneGfx.H), g.Y(PhoneGfx.W), Math.round(SCREEN_RADIUS * P), BEZEL);
                g.unclip();
            } else if (this.landT >= 1f && this.app instanceof PhoneApps.Netflix nf) {
                PhoneGfx g = this.g;
                g.clip(0, 0, PhoneGfx.H, PhoneGfx.W);
                nf.renderLand(this, g);
                drawVolume(g);
                landHomeBar(g);
                g.cornerMaskPx(g.X(0), g.Y(0), g.X(PhoneGfx.H), g.Y(PhoneGfx.W), Math.round(SCREEN_RADIUS * P), BEZEL);
                g.unclip();
            } else if (this.app instanceof PhoneApps.Netflix || this.closingApp instanceof PhoneApps.Netflix) {
                PhoneNetflix.shown(); // keeps running while it turns
            } else {
                PhoneYouTube.shown(); // keeps running while it turns
            }
        } finally {
            ctx.method_51448().popMatrix();
        }
        // focused and sideways: calls and messages still pop up at the top
        if (class_310.method_1551().field_1755 == this) PhoneHud.render(ctx);
    }

    private void drawScreen(class_332 ctx) {
        PhoneGfx g = this.g;
        g.clip(0, 0, PhoneGfx.W, PhoneGfx.H);
        boolean cameraView = this.app instanceof PhoneApps.Camera && !this.appClosing;
        // home screen (always underneath, apps zoom open over it)
        if (!cameraView || appAnim() < 1f) {
            int before = this.hits.size();
            this.home.render(this, g);
            // with an app open the home screen is only a picture: its icons must not catch taps meant for the app
            if (this.app != null || this.closingApp != null) {
                while (this.hits.size() > before) {
                    this.hits.remove(this.hits.size() - 1);
                    this.hitActions.remove(this.hitActions.size() - 1);
                }
            }
        }
        float t = appAnim();
        PhoneApps.App shown = this.app != null ? this.app : this.closingApp;
        if (shown != null) {
            float e = this.appClosing ? 1f - t : t;
            if (this.appClosing && t >= 1f) {
                this.closingApp = null;
                this.appClosing = false;
            } else {
                float k = 0.18f + 0.82f * ease(e);
                float cx = this.iconX + (PhoneGfx.W / 2 - this.iconX) * ease(e), cy = this.iconY + (PhoneGfx.H / 2 - this.iconY) * ease(e);
                if (this.homeSwipe && !this.appClosing) {
                    // the app follows the finger while swiping up from the bottom bar
                    float sp = Math.min(1f, this.swipeUp / 170f);
                    k *= 1f - 0.32f * sp;
                    cy -= this.swipeUp * 0.55f;
                }
                ctx.method_51448().pushMatrix();
                float px = g.X(cx), py = g.Y(cy);
                ctx.method_51448().translate(px, py);
                ctx.method_51448().scale(k, k);
                ctx.method_51448().translate(-g.X(PhoneGfx.W / 2), -g.Y(PhoneGfx.H / 2));
                int savedA = g.alpha;
                g.alpha = Math.round(255 * Math.min(1f, e * 1.6f));
                if (!(shown instanceof PhoneApps.Camera)) g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, bg());
                if (e > 0.98f || !this.appClosing) {
                    int hitsBefore = this.hits.size();
                    shown.render(this, g);
                    shown.sc.paint(this, g);
                    // an app on its way out is only a picture: its buttons no longer react
                    if (this.appClosing) {
                        while (this.hits.size() > hitsBefore) {
                            this.hits.remove(this.hits.size() - 1);
                            this.hitActions.remove(this.hitActions.size() - 1);
                        }
                    }
                }
                g.alpha = savedA;
                ctx.method_51448().popMatrix();
            }
        }
        // call screen over everything
        if (PhoneCall.state != PhoneCall.State.IDLE && !PhoneApps.CallUi.minimized) PhoneApps.CallUi.render(this, g);
        else if (PhoneCall.busy()) PhoneApps.CallUi.pill(this, g);
        statusBar(g, cameraView || PhoneCall.state != PhoneCall.State.IDLE && !PhoneApps.CallUi.minimized);
        drawBanner(g);
        drawDeleteSheet(g);
        island(g);
        drawVolume(g);
        // home indicator: swipe it up to leave an app (or put the phone away on the home screen)
        float lift = this.homeSwipe ? Math.min(14f, this.swipeUp * 0.15f) : 0f;
        float hw = this.homeSwipe ? 62 : 56;
        g.round(PhoneGfx.W / 2 - hw / 2 - 0.6f, PhoneGfx.H - 7.6f - lift, hw + 1.2f, 4.2f, 2.1f, 0x55000000);
        g.round(PhoneGfx.W / 2 - hw / 2, PhoneGfx.H - 7f - lift, hw, 3f, 1.5f, 0xF2FFFFFF);
        // brightness
        float b = this.data.settings.brightness;
        if (b < 0.999f) g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, PhoneGfx.alpha(0xFF000000, (1f - b) * 0.65f));
        g.unclip();
    }

    /** Sideways the home bar sits on the long bottom edge: swipe it up to close the app. */
    private void landHomeBar(PhoneGfx g) {
        float lift = this.homeSwipe ? Math.min(10f, this.swipeUp * 0.15f) : 0f;
        float hw = this.homeSwipe ? 62 : 56, cx = PhoneGfx.H / 2;
        g.round(cx - hw / 2 - 0.6f, PhoneGfx.W - 6.6f - lift, hw + 1.2f, 4.2f, 2.1f, 0x55000000);
        g.round(cx - hw / 2, PhoneGfx.W - 6f - lift, hw, 3f, 1.5f, 0xCCFFFFFF);
    }

    float appAnim() {
        if (this.app == null && this.closingApp == null) return 0f;
        return Math.min(1f, (System.nanoTime() - this.appAt) / 1e6f / (this.appClosing ? 200f : 260f));
    }

    static float ease(float t) {
        return 1f - (float) Math.pow(1f - Math.max(0f, Math.min(1f, t)), 3);
    }

    private void statusBar(PhoneGfx g, boolean light) {
        boolean onWall = this.app == null && !this.appClosing;
        int c = light || onWall || dark() ? 0xFFFFFFFF : 0xFF111114;
        if (this.app != null && this.app.lightStatus()) c = 0xFFFFFFFF;
        LocalTime now = LocalTime.now();
        String time = this.data.settings.clock24 ? String.format("%02d:%02d", now.getHour(), now.getMinute())
            : String.format("%d:%02d", now.getHour() % 12 == 0 ? 12 : now.getHour() % 12, now.getMinute());
        if (onWall) g.gradient(0, 0, PhoneGfx.W, 20, 0x55000000, 0x00000000);
        // left of the island: the time; right of it: signal and battery (clear of the round corners)
        float mid = 10.3f;
        float leftC = (PhoneGfx.W / 2 - 30) / 2 + 7;
        g.textC(time, leftC, mid - g.th(0.72f) / 2, c, 0.72f);
        float bx = PhoneGfx.W - 31, by = mid - 3.25f;
        // battery
        g.round(bx, by, 13.5f, 6.5f, 1.8f, PhoneGfx.alpha(c, 0.4f));
        g.round(bx + 1, by + 1, 11.5f, 4.5f, 1.1f, 0xFF35D25A);
        g.round(bx + 14, by + 2, 1.2f, 2.5f, 0.6f, PhoneGfx.alpha(c, 0.4f));
        // signal: full bars when connected to the Hook Phone servers
        boolean on = PhoneNet.online;
        float sx = bx - 15;
        for (int i = 0; i < 4; i++) {
            float h = 2.4f + i * 1.4f;
            g.round(sx + i * 3f, mid + 3.2f - h, 2f, h, 0.6f, on || i == 0 ? c : PhoneGfx.alpha(c, 0.3f));
        }
        if (this.data.settings.dnd) PhoneUi.glyph(g, "moon", sx - 10, mid - 3.5f, 7, c);
    }

    private void drawBanner(PhoneGfx g) {
        if (this.replying != null) {
            drawReply(g);
            return;
        }
        if (this.banner == null || System.currentTimeMillis() - this.bannerAt > PhoneHud.duration(this.banner) - 300L) {
            this.banner = null;
            PhoneNet.Banner b = PhoneNet.banners.poll();
            if (b != null) {
                if (b.chat() != null && viewingChat(b.chat())) return;
                this.banner = b;
                this.bannerAt = System.currentTimeMillis();
                this.bannerPulseAt = this.bannerAt;
            }
            if (this.banner == null) return;
        }
        float age = (System.currentTimeMillis() - this.bannerAt) / 1000f, dur = (PhoneHud.duration(this.banner) - 300L) / 1000f;
        float in = ease(Math.min(1f, age / 0.3f)), out = age > dur - 0.4f ? ease(Math.min(1f, (age - (dur - 0.4f)) / 0.35f)) : 0f;
        PhoneNet.Banner b = this.banner;
        float h = 44, x = 5, w = PhoneGfx.W - 10;
        float y = -h - 4 + (h + 22) * in - (h + 22) * out;
        bannerCard(g, b, x, y, w, h);
        PhoneNet.Banner bb = b;
        hit(x, y, w, h, () -> {
            this.banner = null;
            openFor(bb);
        });
        if (b.replyable()) {
            // a small Reply button: answer right here, the app does not open
            float rw = g.tw("Reply", 0.55f) + 18, rx = x + w - rw - 6, ry = y + 5;
            boolean hv = hit(rx - 2, ry - 3, rw + 4, 15, this::startReply);
            g.round(rx, ry, rw, 10, 2.5f, hv ? PhoneGfx.mix(accent(), 0xFFFFFFFF, 0.2f) : accent());
            PhoneUi.glyph(g, "reply", rx + 3, ry + 1.5f, 7, 0xFFFFFFFF);
            g.text("Reply", rx + 12, ry + 5 - g.th(0.55f) / 2, 0xFFFFFFFF, 0.55f);
        } else {
            g.textR("now", x + w - 7, y + 10 - g.th(0.55f) / 2, sub(), 0.55f);
        }
    }

    /** The phone's pop-up card: app label, face, who, the message. Slightly rounded, with a hairline edge. */
    private void bannerCard(PhoneGfx g, PhoneNet.Banner b, float x, float y, float w, float h) {
        g.round(x, y, w, h, 4.5f, dark() ? 0xF61F2027 : 0xF8FFFFFF);
        g.ring(x, y, w, h, 4.5f, 0.5f, dark() ? 0x1FFFFFFF : 0x16000000);
        PhoneHud.appLabel(g, b.kind(), x + 6, y + 5);
        g.headRound(b.uuid(), b.title(), x + 6, y + 19, 19);
        g.text(g.fit(b.title(), w - 38, 0.72f), x + 30, y + 19, fg(), 0.72f);
        g.text(g.fit(b.text(), w - 38, 0.64f), x + 30, y + 20 + g.th(0.72f) + 2, sub(), 0.64f);
    }

    // ------------------------------------------------------------------ quick reply on the phone

    private PhoneNet.Banner replying;
    PhoneUi.Field replyField;
    private volatile String replyNote;
    private volatile boolean replySending;
    private volatile long replySentAt = -1L;

    /** The pop-up showing on the phone right now, if any. */
    PhoneNet.Banner bannerShowing() {
        PhoneNet.Banner b = this.banner;
        return b != null && System.currentTimeMillis() - this.bannerAt < PhoneHud.duration(b) - 300L ? b : null;
    }

    /** Opens a text box under the pop-up: the reply goes out from here, no app opens. */
    void startReply() {
        PhoneNet.Banner b = bannerShowing();
        if (b == null || !b.replyable()) return;
        this.replying = b;
        this.replyNote = null;
        this.replySending = false;
        this.replySentAt = -1L;
        this.replyField = new PhoneUi.Field("whatsapp".equals(b.kind()) ? "Reply in WhatsApp" : "Reply...", v -> sendReply());
        this.replyField.max = 1500;
        this.focus = this.replyField;
    }

    void closeReply() {
        if (this.focus == this.replyField) this.focus = null;
        this.replying = null;
        this.replyField = null;
        this.banner = null;
    }

    boolean replyOpen() {
        return this.replying != null;
    }

    private void sendReply() {
        if (this.replying == null || this.replySending || this.replySentAt > 0) return;
        this.replySending = true;
        this.replyNote = null;
        PhoneReply.send(this.replying, this.replyField.value(), err -> {
            this.replySending = false;
            if (err == null) this.replySentAt = System.currentTimeMillis();
            else this.replyNote = err;
        });
    }

    private void drawReply(PhoneGfx g) {
        if (this.replySentAt > 0 && System.currentTimeMillis() - this.replySentAt > 750L) {
            closeReply();
            return;
        }
        PhoneNet.Banner b = this.replying;
        float x = 5, w = PhoneGfx.W - 10, y = 18;
        // dim the app behind: the reply has the attention
        g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, 0x66000000);
        hit(0, 0, PhoneGfx.W, PhoneGfx.H, () -> {
        });
        float h = 82;
        bannerCard(g, b, x, y, w, h);
        boolean hx = hit(x + w - 16, y + 2, 14, 14, this::closeReply);
        PhoneUi.glyph(g, "x", x + w - 12, y + 6, 6, hx ? fg() : sub());
        float fy = y + 46, fw = w - 40;
        this.replyField.render(this, g, x + 6, fy, fw, 20, 0.7f);
        boolean can = !this.replyField.value().isBlank() && !this.replySending && this.replySentAt < 0;
        float bx = x + w - 30;
        int accent = "whatsapp".equals(b.kind()) ? 0xFF25D366 : accent();
        boolean hv = hit(bx, fy, 24, 20, this::sendReply);
        g.round(bx, fy, 24, 20, 3, this.replySentAt > 0 ? 0xFF34C759 : can ? (hv ? PhoneGfx.mix(accent, 0xFFFFFFFF, 0.2f) : accent) : (dark() ? 0xFF3A3B43 : 0xFFD0D0D6));
        PhoneUi.glyph(g, this.replySentAt > 0 ? "check" : "send", bx + 7, fy + 5, 10, 0xFFFFFFFF);
        String note = this.replySentAt > 0 ? "Sent" : this.replySending ? "Sending..." : this.replyNote != null ? this.replyNote : "Enter to send  ·  Esc to close";
        int nc = this.replySentAt > 0 ? 0xFF34C759 : this.replyNote != null && !this.replySending ? 0xFFFF453A : sub();
        g.textC(g.fit(note, w - 12, 0.55f), x + w / 2, fy + 25, nc, 0.55f);
    }

    void openFor(PhoneNet.Banner b) {
        if (b != null && "whatsapp".equals(b.kind())) {
            launch(PhoneApps.create("whatsapp"), PhoneGfx.W / 2, 20);
            return;
        }
        if (b == null || b.uuid() == null) return;
        switch (b.kind()) {
            case "request" -> launch(PhoneApps.create("contacts"), PhoneGfx.W / 2, 20);
            case "missed" -> launch(PhoneApps.create("facetime"), PhoneGfx.W / 2, 20);
            case "chess" -> {
                PhoneChess.ChessApp c = new PhoneChess.ChessApp();
                for (PhoneChess.Game g : PhoneChess.games()) {
                    if (b.uuid().equals(g.opp)) {
                        c.show(g);
                        break;
                    }
                }
                launch(c, PhoneGfx.W / 2, 20);
            }
            default -> {
                PhoneApps.Messages m = new PhoneApps.Messages();
                m.chat = b.chat() != null ? b.chat() : b.uuid();
                launch(m, PhoneGfx.W / 2, 20);
            }
        }
    }

    String bannerShown() {
        return this.banner == null ? "none" : this.banner.title() + ":" + this.banner.kind();
    }

    void showBanner(PhoneNet.Banner b) {
        this.banner = b;
        this.bannerAt = System.currentTimeMillis();
    }

    // ------------------------------------------------------------------ the phone itself

    private void drawBody(class_332 ctx, float bx, float by, float p) {
        int x1 = Math.round(bx), y1 = Math.round(by), x2 = Math.round(bx + BODY_W * p), y2 = Math.round(by + BODY_H * p);
        int blk = Math.max(2, Math.round(p * 2.5f));
        PhoneGfx g = new PhoneGfx(ctx, bx, by, p);
        // side buttons (behind the body): volume up / down on the left, power on the right, like a real phone
        long nowMs = System.currentTimeMillis();
        sideButton(ctx, x1, by + 64 * p, by + 84 * p, blk, true, nowMs - this.volUpAt < 140, () -> volume(0.1f));
        sideButton(ctx, x1, by + 90 * p, by + 110 * p, blk, true, nowMs - this.volDownAt < 140, () -> volume(-0.1f));
        sideButton(ctx, x2, by + 76 * p, by + 112 * p, blk, false, nowMs - this.powerAt < 140, () -> {
            this.powerAt = System.currentTimeMillis();
            close();
        });
        int rad = Math.round(BODY_RADIUS * p), rim = Math.max(1, Math.round(p * 1.7f)), hair = Math.max(1, Math.round(p * 0.5f));
        // Only rings, nothing under the screen: the frame is a thin band around the glass, so the camera screen
        // (a window into the world) needs no special case and no edge can show through.
        int sh = Math.max(1, Math.round(p * 1.2f));
        for (int i = 4; i >= 1; i--) {
            // a soft shadow outside the frame
            int d = Math.round(i * p);
            g.ringPx(x1 - d, y1 - d + sh, x2 + d, y2 + d + sh, rad + d, d + rim, PhoneGfx.alpha(0xFF000000, 0.06f));
        }
        g.ringPx(x1, y1, x2, y2, rad, rim, 0xFF5A5F6B);            // titanium edge
        g.ringPx(x1 + hair, y1 + hair, x2 - hair, y2 - hair, rad - hair, Math.max(1, rim - hair), 0xFF3B3F49);
        int sx1 = Math.round(this.sx0), sy1 = Math.round(this.sy0);
        int bez = Math.max(1, sx1 - (x1 + rim)) + Math.max(1, Math.round(p)); // black glass edge, a little under the screen
        g.ringPx(x1 + rim, y1 + rim, x2 - rim, y2 - rim, rad - rim, bez, BEZEL);
    }


    // ------------------------------------------------------------------ delete an app (asks first)

    private PhoneApps.Info deleting;
    private long deletingAt;

    /** Asks "Delete this app?" over everything; Delete removes it with all of its files. */
    void askDelete(PhoneApps.Info i) {
        if (i == null || !i.store()) return;
        this.deleting = i;
        this.deletingAt = System.currentTimeMillis();
        this.focus = null;
    }

    boolean asking() {
        return this.deleting != null;
    }

    void closeDelete() {
        this.deleting = null;
    }

    void cancelTap() {
        this.pending = -1;
        this.pendingAction = null;
    }

    private void drawDeleteSheet(PhoneGfx g) {
        PhoneApps.Info i = this.deleting;
        if (i == null) return;
        float in = ease(Math.min(1f, (System.currentTimeMillis() - this.deletingAt) / 200f));
        g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, PhoneGfx.alpha(0xFF000000, 0.45f * in));
        hit(0, 0, PhoneGfx.W, PhoneGfx.H, () -> {
        });
        float w = 150, x = PhoneGfx.W / 2 - w / 2;
        String body = "Deleting it also deletes all of its data on this PC." + (PhoneInstall.signsIn(i.id()) ? " You will be signed out." : "");
        java.util.List<String> lines = g.wrap(body, w - 20, 0.58f);
        float lh = g.th(0.58f) + 2.5f;
        float h = 16 + 30 + 6 + g.th(0.8f) + 6 + lines.size() * lh + 12 + 22;
        float y = PhoneGfx.H / 2 - h / 2 + 8 * (1 - in);
        int sa = g.alpha;
        g.alpha = Math.round(sa * in);
        g.round(x, y, w, h, 8, dark() ? 0xFF26272E : 0xFFF8F8FA);
        g.ring(x, y, w, h, 8, 0.5f, dark() ? 0x22FFFFFF : 0x14000000);
        g.image(PhoneGfx.asset(i.icon()), PhoneGfx.W / 2 - 15, y + 14, 30, 30);
        float ty = y + 14 + 30 + 8;
        g.textC(g.fit("Delete “" + i.name() + "”?", w - 16, 0.8f), PhoneGfx.W / 2, ty, fg(), 0.8f);
        ty += g.th(0.8f) + 6;
        for (String l : lines) {
            g.textC(l, PhoneGfx.W / 2, ty, sub(), 0.58f);
            ty += lh;
        }
        float by = y + h - 30, bw = (w - 24) / 2;
        PhoneUi.button(this, g, x + 8, by, bw, 20, "Cancel", dark() ? 0xFF3A3B43 : 0xFFE4E4EA, fg(), () -> this.deleting = null);
        PhoneUi.button(this, g, x + 16 + bw, by, bw, 20, "Delete", 0xFFFF3B30, 0xFFFFFFFF, () -> {
            PhoneInstall.uninstall(i.id());
            this.deleting = null;
            if (this.app instanceof PhoneApps.AppStore st) st.page = null;
            PhoneSounds.tap();
        });
        g.alpha = sa;
    }

    // ------------------------------------------------------------------ dynamic island

    private float islW = 56, islH = 13.5f, islVW, islVH;
    private long bannerPulseAt;

    /**
     * The black island at the top of the screen. It holds the front camera and grows to show what is going on:
     * a call (face + timer), a voice recording (red dot + time), the camera being in use (green dot), and it
     * bounces a little when something new arrives.
     */
    private void island(PhoneGfx g) {
        float tw = 56, thh = 13.5f;
        int mode = 0;
        boolean callBar = PhoneCall.busy() && (PhoneApps.CallUi.minimized || PhoneCall.state == PhoneCall.State.ENDED);
        if (callBar) {
            mode = 1;
            tw = 132;
            thh = 17;
        } else if (PhoneVoice.recording) {
            mode = 2;
            tw = 104;
            thh = 15;
        } else if (System.currentTimeMillis() - this.bannerPulseAt < 380L) {
            tw = 74;
            thh = 15;
        }
        // a spring: quick, with a small bounce, like the real thing
        float dt = Math.min(0.05f, this.dt);
        this.islVW += ((tw - this.islW) * 260f - this.islVW * 22f) * dt;
        this.islVH += ((thh - this.islH) * 260f - this.islVH * 22f) * dt;
        this.islW += this.islVW * dt;
        this.islH += this.islVH * dt;
        float w = this.islW, h = this.islH, x = PhoneGfx.W / 2 - w / 2, y = 3.6f;
        g.round(x, y, w, h, h / 2, 0xFF000000);
        // the lens on the right
        float lx = x + w - h / 2 - 0.5f, ly = y + h / 2;
        g.circle(lx, ly, 2.4f, 0xFF0B0E16);
        g.circle(lx, ly, 1.3f, 0xFF1A2236);
        g.circle(lx - 0.5f, ly - 0.5f, 0.4f, 0x88A8C4FF);
        boolean camOn = this.app instanceof PhoneApps.Camera && !this.appClosing;
        if (camOn) g.circle(lx - 6, ly, 1.3f, 0xFF34C759);
        float show = Math.max(0f, Math.min(1f, (w - 70f) / Math.max(1f, tw - 70f)));
        if (mode == 0 || show <= 0.05f) return;
        int sa = g.alpha;
        g.alpha = Math.round(sa * show);
        if (mode == 1) {
            String peer = PhoneCall.peer;
            g.headRound(peer, peer == null ? "" : this.data.name(peer), x + 3, y + 2.5f, h - 5);
            String t = PhoneCall.state == PhoneCall.State.LIVE ? String.format("%d:%02d", PhoneCall.seconds() / 60, PhoneCall.seconds() % 60)
                : PhoneCall.state == PhoneCall.State.ENDED ? "Ended" : "Calling";
            int col = PhoneCall.state == PhoneCall.State.ENDED ? 0xFFFF453A : 0xFF34C759;
            g.textR(t, lx - 6, y + h / 2 - g.th(0.6f) / 2, col, 0.6f);
            // live level: small bars that move with the voices
            float lvl = Math.max(PhoneCall.peerLevel, PhoneCall.muted ? 0 : PhoneCall.myLevel);
            float bx = x + h + 2;
            for (int i = 0; i < 4; i++) {
                float bh = 2 + Math.min(1f, lvl * 3f) * (3 + 3 * (float) Math.abs(Math.sin(System.currentTimeMillis() / 90.0 + i * 1.3)));
                g.round(bx + i * 2.6f, y + h / 2 - bh / 2, 1.5f, bh, 0.75f, col);
            }
            hit(x, y, w, h, () -> PhoneApps.CallUi.minimized = false);
        } else {
            float blink = (System.currentTimeMillis() / 500L) % 2 == 0 ? 1f : 0.4f;
            g.circle(x + 8, y + h / 2, 2.2f, PhoneGfx.alpha(0xFFFF3B30, blink));
            g.text(PhoneVoice.clock(PhoneVoice.recSeconds()), x + 14, y + h / 2 - g.th(0.6f) / 2, 0xFFFFFFFF, 0.6f);
        }
        g.alpha = sa;
    }

    /** Bezel colour and corner sizes of the phone (points). */
    static final int BEZEL = 0xFF111216;
    // the rounded screen must sit fully inside the rounded body: (R - bezel) * sqrt2 <= R
    static final float BODY_RADIUS = 17.5f, SCREEN_RADIUS = BODY_RADIUS - BEZ_X;

    /** Rounds the screen's corners (drawn over the finished screen, so apps never have to care). */
    private void screenCorners(class_332 ctx, float p) {
        int x1 = Math.round(this.sx0), y1 = Math.round(this.sy0), x2 = Math.round(this.sx0 + PhoneGfx.W * p), y2 = Math.round(this.sy0 + PhoneGfx.H * p);
        new PhoneGfx(ctx, this.sx0, this.sy0, p).cornerMaskPx(x1, y1, x2, y2, Math.round(SCREEN_RADIUS * p), BEZEL);
    }

    private void sideButton(class_332 ctx, int edge, float top, float bottom, int blk, boolean left, boolean pressed, Runnable action) {
        int out = pressed ? Math.max(1, blk / 2) : blk;
        int x0 = left ? edge - out : edge - blk, x1 = left ? edge + blk : edge + out;
        int t = Math.round(top), b = Math.round(bottom);
        PhoneGfx sg = new PhoneGfx(ctx, 0, 0, 1);
        int r = Math.max(1, Math.min(out, blk) - 0);
        sg.roundPx(x0, t, x1, b, r, 0xFF3B3F49);
        sg.roundPx(left ? x0 : x0 + Math.max(1, (x1 - x0) / 3), t + 1, left ? x1 - Math.max(1, (x1 - x0) / 3) : x1, b - 1, r, 0xFF5A5F6B);
        int pad = blk * 3;
        this.hits.add(new float[]{left ? edge - pad : edge - blk, t - blk, left ? edge + blk : edge + pad, b + blk});
        this.hitActions.add(action);
    }

    void volume(float d) {
        if (d > 0) this.volUpAt = System.currentTimeMillis();
        else this.volDownAt = System.currentTimeMillis();
        float v = Math.round(Math.max(0f, Math.min(1f, this.data.settings.volume + d)) * 10f) / 10f;
        this.data.settings.volume = v;
        this.data.changed();
        this.volumeAt = System.currentTimeMillis();
        PhoneTikTok.volume(v);
        PhoneYouTube.volume(v);
        PhoneNetflix.volume(v);
        PhoneSounds.tap();
    }

    private void drawVolume(PhoneGfx g) {
        long age = System.currentTimeMillis() - this.volumeAt;
        if (age > 1800L) {
            this.volShown = -1f;
            return;
        }
        // a slim glass capsule beside the volume buttons: slides in, the white level glides to the new value,
        // the speaker sits inside the level (dark on white, white once the level drops below it)
        float in = ease(Math.min(1f, age / 180f));
        float out = age > 1450L ? ease(Math.min(1f, (age - 1450L) / 350f)) : 0f;
        float v = this.data.settings.volume;
        if (this.volShown < 0f) this.volShown = v;
        this.volShown += (v - this.volShown) * 0.35f;
        if (Math.abs(v - this.volShown) < 0.002f) this.volShown = v;
        int sa = g.alpha;
        g.alpha = Math.round(sa * Math.max(0f, in - out));
        float w = 13, h = 100, r = w / 2;
        float x = 6 - 10 * (1f - in) - 10 * out, y = 46;
        g.round(x - 1, y - 1, w + 2, h + 2, r + 1, 0x33000000);
        g.round(x, y, w, h, r, 0xF51C1C20);
        g.round(x + 0.5f, y + 0.5f, w - 1, h * 0.5f, r, 0x0FFFFFFF);
        float fh = h * this.volShown;
        if (fh > 0.3f) {
            // rounded like the capsule at the bottom, flat on top until it reaches the top
            g.round(x, y + h - fh, w, fh, Math.min(r, fh / 2f), 0xFFF2F2F5);
            if (fh > 2 * r && fh < h - r) g.rect(x, y + h - fh, w, r, 0xFFF2F2F5);
        }
        float gs = 7, gx = x + (w - gs) / 2, gy = y + h - gs - 5;
        PhoneUi.glyph(g, v <= 0.001f ? "mute" : "speaker", gx, gy, gs, fh > gs + 6 ? 0xFF1C1C20 : 0xFFF2F2F5);
        g.alpha = sa;
    }

    private net.minecraft.class_2960 skin() {
        try {
            class_310 mc = class_310.method_1551();
            var e = mc.method_1562() == null ? null : mc.method_1562().method_2871(mc.field_1724.method_5667());
            return e == null ? null : e.method_52810().comp_1626().comp_3627();
        } catch (Throwable t) {
            return null;
        }
    }

    /** The player's left arm, blocky like the vanilla first-person arm, coming up from the bottom; the phone rests on the fist. */
    private void drawArm(class_332 ctx, float bx, float by, float p) {
        float sh = class_310.method_1551().method_22683().method_4506();
        net.minecraft.class_2960 tex = skin();
        // as thick as the vanilla first-person arm, reaching up and a little forward to the phone
        float armW = 118 * p, sideW = 34 * p;
        float hx = bx + BODY_W * p * 0.5f, hy = by + BODY_H * p - 46 * p;
        int len = Math.round(Math.max(sh, 400 * p));
        ctx.method_51448().pushMatrix();
        ctx.method_51448().translate(hx, hy);
        // a slight angle, coming in from the lower left; turned around so the hand end of the skin is at the top
        ctx.method_51448().rotate((float) Math.toRadians(180 + 22));
        int x0 = Math.round(-armW / 2), x1 = Math.round(armW / 2), y0 = -len, y1 = 0, s0 = Math.round(-armW / 2 - sideW);
        if (tex != null) {
            // front (4 x 12 texels) and the side seen from the right, each with the sleeve layer on top
            ctx.method_25293(net.minecraft.class_10799.field_56883, tex, x0, y0, 36f, 52f, x1 - x0, y1 - y0, 4, 12, 64, 64, 0xFFFFFFFF);
            ctx.method_25293(net.minecraft.class_10799.field_56883, tex, x0, y0, 52f, 52f, x1 - x0, y1 - y0, 4, 12, 64, 64, 0xFFFFFFFF);
            ctx.method_25293(net.minecraft.class_10799.field_56883, tex, s0, y0, 40f, 52f, x0 - s0, y1 - y0, 4, 12, 64, 64, 0xFFB4B4B4);
            ctx.method_25293(net.minecraft.class_10799.field_56883, tex, s0, y0, 56f, 52f, x0 - s0, y1 - y0, 4, 12, 64, 64, 0xFFB4B4B4);
            // top of the fist
            ctx.method_25293(net.minecraft.class_10799.field_56883, tex, x0, -Math.round(16 * p), 40f, 48f, x1 - x0, Math.round(16 * p), 4, 4, 64, 64, 0xFFDADADA);
        } else {
            ctx.method_25294(x0, y0, x1, y1, 0xFFC99A74);
            ctx.method_25294(s0, y0, x0, y1, 0xFF9C7556);
        }
        ctx.method_25294(s0, y0, x0, y1, 0x18000000);
        ctx.method_51448().popMatrix();
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean method_25402(class_11909 click, boolean doubled) {
        if (this.closingAt >= 0) return true;
        if (this.landT > 0f && this.landT < 1f) return true; // turning: no taps until it is round
        float s = scale();
        double x = click.comp_4798() * s, y = click.comp_4799() * s;
        this.mouseDown = true;
        this.dragging = false;
        this.dragStartY = this.dragLastY = (float) ((y - this.sy0) / this.g.p);
        this.dragStartX = this.dragLastX = (float) ((x - this.sx0) / this.g.p);
        if (click.method_74245() == 1 && this.app != null) {
            // right click = back
            if (!this.app.back(this)) closeApp();
            return true;
        }
        if (click.method_74245() != 0) return true;
        this.swipeUp = 0f;
        this.homeSwipe = isLand()
            ? this.dragLastY >= PhoneGfx.W - 10 && this.dragLastY <= PhoneGfx.W + 4 && this.dragLastX >= 0 && this.dragLastX <= PhoneGfx.H
            : this.dragLastY >= PhoneGfx.H - 10 && this.dragLastY <= PhoneGfx.H + 4 && this.dragLastX >= 0 && this.dragLastX <= PhoneGfx.W;
        if (this.homeSwipe) {
            this.pending = -1;
            this.pendingAction = null;
            return true;
        }
        if (this.app != null) this.app.press(this, this.dragLastX, this.dragLastY);
        else if (this.deleting == null) this.home.press(this, this.dragLastX, this.dragLastY);
        this.pending = -1;
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            float[] r = this.hits.get(i);
            if (x >= r[0] && x < r[2] && y >= r[1] && y < r[3]) {
                this.pending = i;
                this.pendingAction = this.hitActions.get(i);
                return true;
            }
        }
        // clicking next to the phone does nothing (the game keeps the focus on the phone)
        return true;
    }

    private int pending = -1;
    private Runnable pendingAction;

    @Override
    public boolean method_25403(class_11909 click, double dx, double dy) {
        float s = scale();
        float y = (float) ((click.comp_4799() * s - this.sy0) / this.g.p), x = (float) ((click.comp_4798() * s - this.sx0) / this.g.p);
        if (Math.abs(y - this.dragStartY) > 4f || Math.abs(x - this.dragStartX) > 4f) this.dragging = true;
        if (this.homeSwipe) {
            this.swipeUp = Math.max(0f, this.dragStartY - y);
            this.dragLastY = y;
            this.dragLastX = x;
            return true;
        }
        if (this.dragging && this.app != null) this.app.drag(this, x - this.dragLastX, y - this.dragLastY);
        else if (this.dragging && this.app == null) this.home.drag(this, x - this.dragLastX, y - this.dragLastY);
        this.dragLastY = y;
        this.dragLastX = x;
        return true;
    }

    @Override
    public boolean method_25406(class_11909 click) {
        this.mouseDown = false;
        if (this.homeSwipe) {
            boolean go = this.swipeUp > 26f;
            this.homeSwipe = false;
            this.swipeUp = 0f;
            this.dragging = false;
            if (go) homeButton();
            return true;
        }
        if (this.app != null) this.app.release(this);
        else this.home.release(this);
        Runnable a = this.pendingAction;
        this.pendingAction = null;
        if (!this.dragging && a != null && this.pending >= 0) {
            a.run();
        }
        this.pending = -1;
        this.dragging = false;
        return true;
    }

    @Override
    public boolean method_25401(double mouseX, double mouseY, double h, double v) {
        if (this.app != null) this.app.scroll(this, (float) v);
        return true;
    }

    @Override
    public boolean method_25404(class_11908 key) {
        int code = key.comp_4795();
        if (code == 256 && this.replying != null) { // Esc closes the reply box first
            closeReply();
            return true;
        }
        if (code == 256 && this.deleting != null) {
            this.deleting = null;
            return true;
        }
        if (code == 256 && this.app == null && this.home.editing) {
            this.home.editing = false;
            return true;
        }
        PhoneModule pm = PhoneModule.instance;
        if (this.focus == null && this.replying == null && pm != null && PhoneModule.isKey(pm.replyKey, code)) {
            PhoneNet.Banner rb = bannerShowing();
            if (rb != null && rb.replyable()) {
                startReply();
                return true;
            }
        }
        if (code == 256) { // Esc
            if (this.focus != null) {
                this.focus = null;
                return true;
            }
            if (this.app != null) {
                if (!this.app.back(this)) closeApp();
            } else {
                close();
            }
            return true;
        }
        if (this.focus != null && this.focus.key(this, code, key.comp_4797())) return true;
        // focus key (or the phone key): back to the side, keep playing
        PhoneModule m = PhoneModule.instance;
        if (m != null && this.held && PhoneModule.isKey(m.focusKey, code)) return true; // still held (key repeat)
        if (this.focus == null && m != null && (PhoneModule.isKey(m.focusKey, code) || PhoneModule.isKey(m.openKey, code))) {
            setFocused(false);
            return true;
        }
        // video keys also work in focused mode, as long as they cannot be meant as typing (F-keys, arrows, ...)
        if (code >= 256 && (code < 320 || code > 336)) {
            String media = PhoneKeys.actionFor(code);
            if (media != null && PhoneKeys.run(this, media)) return true;
        }
        if (this.app != null && this.app.key(this, code)) return true;
        return true;
    }

    @Override
    public boolean method_25400(class_11905 input) {
        if (!input.method_74227()) return true;
        if (this.focus != null) {
            this.focus.type(this, input.method_74226());
            return true;
        }
        if (this.app != null) this.app.chr(this, (char) input.comp_4793());
        return true;
    }

    @Override
    public void method_25419() {
        setFocused(false);
    }

    @Override
    public boolean method_25421() {
        return false;
    }
}
