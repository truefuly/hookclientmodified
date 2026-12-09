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
 * The Hook Phone: held in your left hand at the left side of the screen while the game keeps running behind it.
 * Home button (bottom middle): closes the open app, or puts the phone away on the home screen.
 */
public final class PhoneScreen extends class_437 {
    static PhoneScreen current;
    static final float BEZ_X = 12f, BEZ_TOP = 40f, BEZ_BOT = 48f;
    static final float BODY_W = PhoneGfx.W + BEZ_X * 2, BODY_H = PhoneGfx.H + BEZ_TOP + BEZ_BOT;

    final PhoneData data = PhoneData.get();
    PhoneGfx g;
    float mx = -1, my = -1;
    boolean mouseDown;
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
    private float dragStartY, dragLastY, dragLastX;
    private boolean dragging;
    PhoneUi.Field focus;
    private float sx0, sy0;
    long frameNanos, lastNanos;
    float dt = 0.016f;
    private final PhoneApps.Home home = new PhoneApps.Home();
    /** Set while a photo is taken: the phone is hidden for a frame. */
    int hideFrames;

    public PhoneScreen() {
        super(class_2561.method_43473());
    }

    public static void open(String appId) {
        class_310 mc = class_310.method_1551();
        PhoneModule.ensureOn();
        PhoneScreen s = mc.field_1755 instanceof PhoneScreen ps ? ps : new PhoneScreen();
        if (mc.field_1755 != s) mc.method_1507(s);
        if (appId != null) s.launch(PhoneApps.create(appId), PhoneGfx.W / 2, PhoneGfx.H / 2);
    }

    static boolean viewingChat(String uuid) {
        PhoneScreen s = current;
        return s != null && s.closingAt < 0 && s.app instanceof PhoneApps.Messages m && uuid.equals(m.chat);
    }

    @Override
    protected void method_25426() {
        current = this;
        PhoneNet.phoneOpen = true;
        PhoneNet.wake();
        PhoneSounds.tap();
    }

    @Override
    public void method_25432() {
        if (current == this) current = null;
        PhoneNet.phoneOpen = false;
        if (this.app != null) this.app.closed();
        PhoneNet.wake();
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

    private float[] layout() {
        int sw = class_310.method_1551().method_22683().method_4489(), sh = class_310.method_1551().method_22683().method_4506();
        float f = new float[]{0.62f, 0.72f, 0.82f}[Math.max(0, Math.min(2, this.data.settings.phoneSize))];
        float p = f * sh / BODY_H;
        p = Math.min(p, sw * 0.42f / BODY_W);
        // whole pixels per quarter point keep the bezel blocks even
        p = Math.max(1.0f, Math.round(p * 4f) / 4f);
        float bw = BODY_W * p, bh = BODY_H * p;
        float x = Math.max(sw * 0.05f, 24f);
        float y = sh - bh - sh * 0.035f;
        return new float[]{x, y, p, bw, bh, sw, sh};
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
        this.dt = this.lastNanos == 0 ? 0.016f : Math.min(0.1f, (now - this.lastNanos) / 1e9f);
        this.lastNanos = now;
        PhoneCall.renderTick();
        float open = openAmount();
        if (this.closingAt >= 0 && open <= 0.001f) {
            class_310.method_1551().method_1507(null);
            return;
        }
        if (this.hideFrames > 0) {
            this.hideFrames--;
            if (this.app instanceof PhoneApps.Camera cam) cam.captureNow(this);
            return;
        }
        float s = scale();
        float[] L = layout();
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
            drawArm(ctx, bx, by, p);
            drawBody(ctx, bx, by, p);
            drawScreen(ctx);
            drawFingers(ctx, bx, by, p);
        } finally {
            ctx.method_51448().popMatrix();
        }
    }

    private void drawScreen(class_332 ctx) {
        PhoneGfx g = this.g;
        g.clip(0, 0, PhoneGfx.W, PhoneGfx.H);
        boolean cameraView = this.app instanceof PhoneApps.Camera && !this.appClosing;
        // home screen (always underneath, apps zoom open over it)
        if (!cameraView || appAnim() < 1f) this.home.render(this, g);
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
                ctx.method_51448().pushMatrix();
                float px = g.X(cx), py = g.Y(cy);
                ctx.method_51448().translate(px, py);
                ctx.method_51448().scale(k, k);
                ctx.method_51448().translate(-g.X(PhoneGfx.W / 2), -g.Y(PhoneGfx.H / 2));
                int savedA = g.alpha;
                g.alpha = Math.round(255 * Math.min(1f, e * 1.6f));
                if (!(shown instanceof PhoneApps.Camera)) g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, bg());
                if (e > 0.98f || !this.appClosing) {
                    shown.render(this, g);
                    shown.sc.paint(this, g);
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
        // brightness
        float b = this.data.settings.brightness;
        if (b < 0.999f) g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, PhoneGfx.alpha(0xFF000000, (1f - b) * 0.65f));
        g.unclip();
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
        if (onWall) g.gradient(0, 0, PhoneGfx.W, 18, 0x55000000, 0x00000000);
        g.textC(time, PhoneGfx.W / 2, 4.5f, c, 0.72f);
        // signal: green bars when connected to the Hook Phone servers
        boolean on = PhoneNet.online;
        for (int i = 0; i < 4; i++) {
            float h = 2.5f + i * 1.6f;
            g.rect(7 + i * 3.2f, 11 - h, 2.2f, h, on ? c : PhoneGfx.alpha(c, 0.3f));
        }
        g.text(on ? "Hook" : "No Service", 21, 4.5f, c, 0.6f);
        // battery
        float bx = PhoneGfx.W - 22;
        g.rect(bx, 4.5f, 13, 6.5f, PhoneGfx.alpha(c, 0.45f));
        g.rect(bx + 0.8f, 5.3f, 11.4f, 4.9f, onWall ? 0x00000000 : bg());
        g.rect(bx + 1.2f, 5.7f, 10.6f, 4.1f, 0xFF35D25A);
        g.rect(bx + 13, 6.5f, 1.2f, 2.5f, PhoneGfx.alpha(c, 0.45f));
        if (this.data.settings.dnd) g.text("z", bx - 7, 4f, c, 0.7f);
        if (PhoneCall.state == PhoneCall.State.LIVE && PhoneApps.CallUi.minimized) g.round(PhoneGfx.W / 2 - 22, 2, 44, 11, 5.5f, 0xFF34C759);
    }

    private void drawBanner(PhoneGfx g) {
        if (this.banner == null || System.currentTimeMillis() - this.bannerAt > 4200L) {
            this.banner = null;
            PhoneNet.Banner b = PhoneNet.banners.poll();
            if (b != null) {
                if (b.uuid() != null && viewingChat(b.uuid())) return;
                this.banner = b;
                this.bannerAt = System.currentTimeMillis();
            }
            if (this.banner == null) return;
        }
        float age = (System.currentTimeMillis() - this.bannerAt) / 1000f;
        float in = ease(Math.min(1f, age / 0.3f)), out = age > 3.8f ? ease(Math.min(1f, (age - 3.8f) / 0.35f)) : 0f;
        float y = -40 + 58 * in - 58 * out;
        PhoneNet.Banner b = this.banner;
        g.round(6, y, PhoneGfx.W - 12, 34, 9, dark() ? 0xF02A2B33 : 0xF5FFFFFF);
        g.head(b.uuid(), b.title(), 12, y + 7, 20);
        g.text(g.fit(b.title(), PhoneGfx.W - 60, 0.8f), 38, y + 7, fg(), 0.8f);
        g.text(g.fit(b.text(), PhoneGfx.W - 52, 0.7f), 38, y + 19, sub(), 0.7f);
        g.textR("now", PhoneGfx.W - 12, y + 7, sub(), 0.6f);
        PhoneNet.Banner bb = b;
        hit(6, y, PhoneGfx.W - 12, 34, () -> {
            this.banner = null;
            openFor(bb);
        });
    }

    void openFor(PhoneNet.Banner b) {
        if (b == null || b.uuid() == null) return;
        switch (b.kind()) {
            case "request" -> launch(PhoneApps.create("contacts"), PhoneGfx.W / 2, 20);
            case "missed" -> launch(PhoneApps.create("facetime"), PhoneGfx.W / 2, 20);
            default -> {
                PhoneApps.Messages m = new PhoneApps.Messages();
                m.chat = b.uuid();
                launch(m, PhoneGfx.W / 2, 20);
            }
        }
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
        // side buttons (behind the body)
        ctx.method_25294(x1 - blk, Math.round(by + 70 * p), x1 + blk, Math.round(by + 88 * p), 0xFF2A2D35);
        ctx.method_25294(x1 - blk, Math.round(by + 94 * p), x1 + blk, Math.round(by + 112 * p), 0xFF2A2D35);
        ctx.method_25294(Math.round(bx + 150 * p), y1 - blk, Math.round(bx + 176 * p), y1 + blk, 0xFF2A2D35);
        Runnable shell = () -> {
            // shadow
            g.blocky(x1 + blk, y1 + blk, x2 + blk, y2 + blk, 3, blk, 0x55000000);
            // body: graphite with a Minecraft-style bevel (light top/left, dark bottom/right)
            g.blocky(x1, y1, x2, y2, 3, blk, 0xFF16181D);
            g.blocky(x1 + blk, y1 + blk, x2 - blk, y2 - blk, 3, blk, 0xFF3A3E48);
            g.blocky(x1 + blk, y1 + blk, x2 - blk * 2, y2 - blk * 2, 3, blk, 0xFF555A66);
            g.blocky(x1 + blk * 2, y1 + blk * 2, x2 - blk * 2, y2 - blk * 2, 3, blk, 0xFF2B2E36);
        };
        if (this.app instanceof PhoneApps.Camera && !this.appClosing && appAnim() >= 1f) {
            // the camera screen is a window into the world: draw the body around it, not under it
            float o = 20;
            float[][] parts = {{-o, -o, BODY_W + 2 * o, BEZ_TOP + o}, {-o, BEZ_TOP + PhoneGfx.H, BODY_W + 2 * o, BODY_H}, {-o, BEZ_TOP, BEZ_X + o, PhoneGfx.H}, {BEZ_X + PhoneGfx.W, BEZ_TOP, BODY_W, PhoneGfx.H}};
            for (float[] r : parts) {
                g.clip(r[0], r[1], r[2], r[3]);
                shell.run();
                g.unclip();
            }
        } else {
            shell.run();
        }
        // subtle pixel noise on the frame, like a block texture
        long seed = 1234567L;
        for (int i = 0; i < 60; i++) {
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            int rx = (int) ((seed >>> 33) % Math.max(1, (x2 - x1 - blk * 6) / blk));
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            int ry = (int) ((seed >>> 33) % Math.max(1, (y2 - y1 - blk * 6) / blk));
            int px = x1 + blk * 3 + rx * blk, py = y1 + blk * 3 + ry * blk;
            boolean inScreen = px >= this.sx0 - blk && px <= this.sx0 + PhoneGfx.W * p && py >= this.sy0 - blk && py <= this.sy0 + PhoneGfx.H * p;
            if (!inScreen) ctx.method_25294(px, py, px + blk, py + blk, (i & 1) == 0 ? 0x18FFFFFF : 0x22000000);
        }
        // speaker + camera
        float cx = BODY_W / 2;
        g.round(cx - 18, 18, 36, 4.5f, 2.2f, 0xFF0B0C0F);
        g.circle(cx - 30, 20.2f, 3.2f, 0xFF0B0C0F);
        g.circle(cx - 30, 20.2f, 1.4f, 0xFF27324A);
        // screen glass edge
        int s1x = Math.round(this.sx0) - Math.max(1, Math.round(p)), s1y = Math.round(this.sy0) - Math.max(1, Math.round(p));
        int s2x = Math.round(this.sx0 + PhoneGfx.W * p) + Math.max(1, Math.round(p)), s2y = Math.round(this.sy0 + PhoneGfx.H * p) + Math.max(1, Math.round(p));
        int e = Math.max(1, Math.round(p)) + 1;
        // only the rim: the screen itself stays see-through for the camera
        ctx.method_25294(s1x, s1y, s2x, s1y + e, 0xFF050506);
        ctx.method_25294(s1x, s2y - e, s2x, s2y, 0xFF050506);
        ctx.method_25294(s1x, s1y, s1x + e, s2y, 0xFF050506);
        ctx.method_25294(s2x - e, s1y, s2x, s2y, 0xFF050506);
        // home button
        float hy = BEZ_TOP + PhoneGfx.H + BEZ_BOT / 2;
        boolean hov = this.mx >= cx - BEZ_X - 16 && this.mx <= cx - BEZ_X + 16 && this.my >= hy - BEZ_TOP - 16 && this.my <= hy - BEZ_TOP + 16;
        float press = Math.max(0f, 1f - (System.nanoTime() - this.homePressAt) / 1e6f / 160f);
        float r = 13f - press * 1.2f;
        g.circle(cx, hy, r + 1.4f, 0xFF0C0D10);
        g.circle(cx, hy, r, hov ? 0xFF2E323B : 0xFF23262D);
        g.circle(cx, hy, r - 1.6f, hov ? 0xFF262A32 : 0xFF1C1F25);
        g.round(cx - 4.6f, hy - 4.6f, 9.2f, 9.2f, 2.4f, 0xFF8D93A0);
        g.round(cx - 3.6f, hy - 3.6f, 7.2f, 7.2f, 1.6f, hov ? 0xFF262A32 : 0xFF1C1F25);
        // the home button hit box (in screen points)
        float hx = cx - BEZ_X, hyy = hy - BEZ_TOP;
        this.hits.add(new float[]{this.g == null ? 0 : Math.round(bx + (cx - 15) * p), Math.round(by + (hy - 15) * p), Math.round(bx + (cx + 15) * p), Math.round(by + (hy + 15) * p)});
        this.hitActions.add(this::homeButton);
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

    private void drawArm(class_332 ctx, float bx, float by, float p) {
        float sh = class_310.method_1551().method_22683().method_4506();
        net.minecraft.class_2960 tex = skin();
        float armW = 46 * p, armL = 260 * p;
        ctx.method_51448().pushMatrix();
        // the wrist sits under the lower left of the phone, the arm comes in from the bottom-left corner
        ctx.method_51448().translate(bx + 40 * p, by + BODY_H * p - 66 * p);
        ctx.method_51448().rotate((float) Math.toRadians(-18));
        int x0 = Math.round(-armW / 2), y0 = 0, x1 = Math.round(armW / 2), y1 = Math.round(Math.max(armL, sh));
        if (tex != null) {
            // left arm, front face (4 x 12 texels) of the player's own skin
            ctx.method_25293(net.minecraft.class_10799.field_56883, tex, x0, y0, 36f, 52f, x1 - x0, y1 - y0, 4, 12, 64, 64, 0xFFFFFFFF);
            ctx.method_25293(net.minecraft.class_10799.field_56883, tex, x0, y0, 52f, 52f, x1 - x0, y1 - y0, 4, 12, 64, 64, 0xFFFFFFFF);
        } else {
            ctx.method_25294(x0, y0, x1, y1, 0xFFC99A74);
            ctx.method_25294(x0, y0 + (y1 - y0) / 3, x1, y1, 0xFF2E8B9A);
        }
        ctx.method_25294(x1 - Math.round(4 * p), y0, x1, y1, 0x33000000);
        ctx.method_51448().popMatrix();
    }

    private static void skinRect(class_332 ctx, net.minecraft.class_2960 tex, int x, int y, int w, int h, float u, float v, int tu, int tv, int fallback) {
        if (w <= 0 || h <= 0) return;
        if (tex != null) ctx.method_25293(net.minecraft.class_10799.field_56883, tex, x, y, u, v, w, h, tu, tv, 64, 64, 0xFFFFFFFF);
        else ctx.method_25294(x, y, x + w, y + h, fallback);
    }

    private void drawFingers(class_332 ctx, float bx, float by, float p) {
        net.minecraft.class_2960 tex = skin();
        int c = 0xFFC99A74;
        int shade = Math.max(1, Math.round(2 * p));
        // heel of the hand along the lower left edge, joining the arm below the phone
        int hx0 = Math.round(bx - 9 * p), hx1 = Math.round(bx + 7 * p), hy0 = Math.round(by + BODY_H * p - 118 * p), hy1 = Math.round(by + BODY_H * p - 30 * p);
        skinRect(ctx, tex, hx0, hy0, hx1 - hx0, hy1 - hy0, 36f, 60f, 4, 4, c);
        ctx.method_25294(hx0, hy1 - shade, hx1, hy1, 0x30000000);
        ctx.method_25294(hx1 - shade, hy0, hx1, hy1, 0x30000000);
        // thumb resting over the left bezel
        ctx.method_51448().pushMatrix();
        ctx.method_51448().translate(bx - 10 * p, hy0 + 8 * p);
        ctx.method_51448().rotate((float) Math.toRadians(14));
        int tw = Math.round(18 * p), tl = Math.round(56 * p);
        skinRect(ctx, tex, 0, -tl, tw, tl, 36f, 60f, 4, 4, c);
        ctx.method_25294(0, -tl, tw, -tl + shade, 0x22FFFFFF);
        ctx.method_25294(tw - shade, -tl, tw, 0, 0x30000000);
        ctx.method_51448().popMatrix();
        // four fingers curled around the right edge, touching each other
        int fw = Math.round(11 * p), fh = Math.round(23 * p);
        for (int i = 0; i < 4; i++) {
            int fx = Math.round(bx + BODY_W * p - 4 * p), fy = Math.round(by + BODY_H * p - 182 * p) + i * fh;
            int w = fw - (i == 3 ? Math.round(2 * p) : 0);
            skinRect(ctx, tex, fx, fy, w, fh - Math.max(1, Math.round(p)), 36f, 60f + i, 4, 1, c);
            ctx.method_25294(fx, fy + fh - Math.max(1, Math.round(p)) - shade, fx + w, fy + fh - Math.max(1, Math.round(p)), 0x40000000);
            ctx.method_25294(fx + w - shade, fy, fx + w, fy + fh - Math.max(1, Math.round(p)), 0x26000000);
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean method_25402(class_11909 click, boolean doubled) {
        if (this.closingAt >= 0) return true;
        float s = scale();
        double x = click.comp_4798() * s, y = click.comp_4799() * s;
        this.mouseDown = true;
        this.dragging = false;
        this.dragStartY = this.dragLastY = (float) ((y - this.sy0) / this.g.p);
        this.dragLastX = (float) ((x - this.sx0) / this.g.p);
        if (click.method_74245() == 1 && this.app != null) {
            // right click = back
            if (!this.app.back(this)) closeApp();
            return true;
        }
        if (click.method_74245() != 0) return true;
        if (this.app != null) this.app.press(this, this.dragLastX, this.dragLastY);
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
        if (Math.abs(y - this.dragStartY) > 4f) this.dragging = true;
        if (this.dragging && this.app != null) this.app.drag(this, x - this.dragLastX, y - this.dragLastY);
        else if (this.dragging && this.app == null) this.home.drag(this, y - this.dragLastY);
        this.dragLastY = y;
        this.dragLastX = x;
        return true;
    }

    @Override
    public boolean method_25406(class_11909 click) {
        this.mouseDown = false;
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
        if (code == 256) { // Esc
            if (PhoneCall.state == PhoneCall.State.INCOMING) {
                close();
                return true;
            }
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
        if (this.app != null && this.app.key(this, code)) return true;
        // the phone key puts the phone away again (when nothing is being typed)
        if (this.focus == null && PhoneModule.isOpenKey(code)) {
            close();
            return true;
        }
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
        close();
    }

    @Override
    public boolean method_25421() {
        return false;
    }
}
