package hook.phone;

import net.minecraft.class_310;
import net.minecraft.class_332;

/** What the phone shows while it is in your pocket: message banners, incoming calls, the running call. */
final class PhoneHud {
    private static PhoneNet.Banner banner;
    private static long bannerAt;

    /** Pop-up look: dark glass, a hairline edge and only slightly rounded corners. */
    static final int CARD = 0xF4121318, EDGE = 0x24FFFFFF;
    static final float CARD_R = 4.5f;

    private PhoneHud() {
    }

    /** How long a pop-up stays: a bit longer when it can be answered, so there is time to press the reply key. */
    static long duration(PhoneNet.Banner b) {
        return b != null && b.replyable() ? 6500L : 4500L;
    }

    /** The pop-up shown right now (null when none): the quick reply key answers it. */
    static PhoneNet.Banner shown() {
        PhoneNet.Banner b = banner;
        return b != null && System.currentTimeMillis() - bannerAt < duration(b) ? b : null;
    }

    /** The pop-up was answered (it is gone, the reply box took over). */
    static void taken() {
        banner = null;
    }

    static void card(PhoneGfx g, float x, float y, float w, float h) {
        g.round(x, y, w, h, CARD_R, CARD);
        g.ring(x, y, w, h, CARD_R, 0.5f, EDGE);
    }

    /** A small app label for pop-ups: the app's icon and name. */
    static void appLabel(PhoneGfx g, String kind, float x, float y) {
        String icon = switch (kind) {
            case "request" -> "icon_contacts.png";
            case "missed" -> "icon_facetime.png";
            case "whatsapp" -> "icon_whatsapp.png";
            case "chess" -> "icon_chess.png";
            default -> "icon_messages.png";
        };
        String name = switch (kind) {
            case "request" -> "FRIENDS";
            case "missed" -> "FACETIME";
            case "whatsapp" -> "WHATSAPP";
            case "chess" -> "CHESS";
            case "info" -> "PHONE";
            default -> "MESSAGES";
        };
        PhoneGfx.Tex t = PhoneGfx.asset(icon);
        if (t != null) g.image(t, x, y, 10, 10);
        g.text(name, x + 14, y + 5 - g.th(0.55f) / 2, 0xFF9C9DA6, 0.55f);
    }

    static void render(class_332 ctx) {
        class_310 mc = class_310.method_1551();
        if (mc.field_1690.field_1842) return;
        if (mc.field_1755 instanceof PhoneReply.Box) return; // the reply box draws the pop-up itself
        float s = Math.max(1f, (float) mc.method_22683().method_4495());
        int sw = mc.method_22683().method_4489();
        float p = Math.max(1f, Math.round(s * 0.9f));
        PhoneData d = PhoneData.get();
        ctx.method_51448().pushMatrix();
        ctx.method_51448().scale(1f / s, 1f / s);
        try {
            float ts = new float[]{0.85f, 1f, 1.2f}[Math.max(0, Math.min(2, d.settings.textSize))];
            PhoneCall.State st = PhoneCall.state;
            String key = keyName();
            float q = crispScale(s);
            if (st == PhoneCall.State.INCOMING) {
                String name = d.name(PhoneCall.peer);
                String dk = keyName(PhoneModule.instance.declineKey.getValue(), "N");
                callCard(ctx, sw, q, ts, PhoneCall.stateAt, PhoneCall.peer, name, PhoneCall.video ? "FaceTime video" : "Hook Phone call", 0xFF34C759,
                    PhoneCall.video ? "video" : "phone", dk, key, PhoneCall.video ? "missed" : "missed");
                return;
            }
            // with the phone out, calls and banners show on the phone itself
            // (sideways the phone shows only the video: then the pop-ups come here too)
            if (PhoneScreen.current != null && !PhoneScreen.current.isLand()) return;
            String wa = PhoneWhatsApp.callFrom;
            if (wa != null) {
                // a WhatsApp call: who calls; the phone key opens WhatsApp to answer
                callCard(ctx, sw, q, ts, PhoneWhatsApp.callAt, null, wa, "WhatsApp call · " + key + " to answer", 0xFF25D366, "phone", null, null, "whatsapp");
                return;
            }
            if (PhoneCall.busy() || st == PhoneCall.State.ENDED) {
                PhoneGfx g = new PhoneGfx(ctx, 8 * p, 6 * p, p);
                g.ts = ts;
                g.crisp = true;
                String name = PhoneCall.peer == null ? "" : d.name(PhoneCall.peer);
                String t = st == PhoneCall.State.LIVE ? String.format("%02d:%02d", PhoneCall.seconds() / 60, PhoneCall.seconds() % 60)
                    : st == PhoneCall.State.OUTGOING ? "calling..." : PhoneCall.endReason;
                float pw = 30 + g.tw(name + "  " + t, 0.7f) + (PhoneCall.muted ? 14 : 0);
                g.round(0, 0, pw, 18, 4, st == PhoneCall.State.ENDED ? 0xEE3A3B43 : 0xEE1F8F3F);
                g.ring(0, 0, pw, 18, 4, 0.5f, 0x22FFFFFF);
                g.headRound(PhoneCall.peer, name, 4, 3, 12);
                g.text(name + "  " + t, 20, 9 - g.th(0.7f) / 2, 0xFFFFFFFF, 0.7f);
                if (PhoneCall.muted) PhoneUi.glyph(g, "micoff", pw - 13, 5, 8, 0xFFFFFFFF);
                if (st == PhoneCall.State.LIVE && !PhoneCall.muted && PhoneCall.myLevel > 0.04f) {
                    g.rect(4, 15.5f, 12 * Math.min(1f, PhoneCall.myLevel * 3), 1.2f, 0xFFFFFFFF);
                }
            }
            // message / request banners
            if (banner == null || System.currentTimeMillis() - bannerAt > duration(banner)) {
                banner = PhoneNet.banners.poll();
                bannerAt = System.currentTimeMillis();
                if (banner != null && (!d.settings.banners || d.settings.dnd)) banner = null;
            }
            if (banner == null) return;
            float bw = 232;
            PhoneGfx b = new PhoneGfx(ctx, Math.round(sw / 2f - bw * q / 2f), Math.round(6 * q), q);
            b.ts = ts;
            b.crisp = true;
            float age = (System.currentTimeMillis() - bannerAt) / 1000f, dur = duration(banner) / 1000f;
            float in = PhoneScreen.ease(Math.min(1f, age / 0.28f)), out = age > dur - 0.4f ? PhoneScreen.ease(Math.min(1f, (age - (dur - 0.4f)) / 0.35f)) : 0f;
            String rk = replyKeyName();
            float h = bannerCard(b, banner, bw, 0, false, rk);
            float y = -h - 10 + (h + 10) * in - (h + 10) * out;
            bannerCard(b, banner, bw, y, true, rk);
        } finally {
            ctx.method_51448().popMatrix();
        }
    }

    /**
     * The message pop-up (also the head of the reply box): app label, face, name, up to two lines of the message and,
     * when it can be answered, the reply key. Returns its height; draws only when {@code draw}.
     */
    static float bannerCard(PhoneGfx b, PhoneNet.Banner bn, float bw, float y, boolean draw, String replyKey) {
        java.util.List<String> lines = b.wrap(bn.text(), bw - 56, 0.72f);
        if (lines.size() > 2) {
            lines = new java.util.ArrayList<>(lines.subList(0, 2));
            lines.set(1, b.fit(lines.get(1) + "…", bw - 56, 0.72f));
        }
        boolean reply = replyKey != null && bn.replyable();
        float lh = b.th(0.72f) + 2.5f;
        float h = 34 + Math.max(1, lines.size()) * lh + (reply ? 12 : 4);
        if (!draw) return h;
        card(b, 0, y, bw, h);
        appLabel(b, bn.kind(), 9, y + 7);
        b.textR("now", bw - 9, y + 12 - b.th(0.55f) / 2, 0xFF8E8E96, 0.55f);
        float hs = 24;
        b.headRound(bn.uuid(), bn.title(), 9, y + 23, hs);
        b.text(b.fit(bn.title(), bw - 52, 0.78f), 41, y + 23, 0xFFFFFFFF, 0.78f);
        for (int i = 0; i < lines.size(); i++) b.text(lines.get(i), 41, y + 25 + b.th(0.78f) + i * lh, 0xFFC8C8D0, 0.72f);
        if (reply) {
            String label = "Reply";
            float lw = b.tw(label, 0.55f);
            float kw = Math.max(12, b.tw(replyKey, 0.5f) + 6);
            float ry = y + h - 12;
            b.text(label, bw - 9 - lw, ry + 1, 0xFF9C9DA6, 0.55f);
            float kx = bw - 9 - lw - 4 - kw;
            b.round(kx, ry - 0.5f, kw, 9, 2, 0x33FFFFFF);
            b.textC(replyKey, kx + kw / 2, ry + 4 - b.th(0.5f) / 2, 0xFFFFFFFF, 0.5f);
            PhoneUi.glyph(b, "reply", kx - 11, ry, 8, 0xFF9C9DA6);
        }
        return h;
    }

    /** The call pop-up: face with a breathing ring, who and what, decline / accept with their keys. */
    private static void callCard(class_332 ctx, int sw, float q, float ts, long since, String uuid, String name, String sub, int green, String acceptGlyph,
                                 String declineKey, String acceptKey, String kind) {
        float w = 232;
        PhoneGfx g = new PhoneGfx(ctx, Math.round(sw / 2f - w * q / 2f), Math.round(6 * q), q);
        g.ts = ts;
        g.crisp = true;
        float pulse = (float) (Math.sin(System.currentTimeMillis() / 220.0) * 0.5 + 0.5);
        float age = Math.min(1f, (System.currentTimeMillis() - since) / 300f);
        float ph = 50, top = -ph - 10 + (ph + 10) * PhoneScreen.ease(age);
        card(g, 0, top, w, ph);
        float hs = 32, hx = 9, hy = top + (ph - hs) / 2;
        g.circle(hx + hs / 2, hy + hs / 2, hs / 2 + 2 + pulse * 1.5f, PhoneGfx.alpha(green, 0.30f + pulse * 0.4f));
        g.circle(hx + hs / 2, hy + hs / 2, hs / 2 + 1, CARD | 0xFF000000);
        g.headRound(uuid, name, hx, hy, hs);
        float tx = hx + hs + 9;
        float right = declineKey != null ? 78 : 44;
        g.text(g.fit(name, w - tx - right, 0.8f), tx, top + 14, 0xFFFFFFFF, 0.8f);
        g.text(g.fit(sub, w - tx - right, 0.7f), tx, top + 27, 0xFF9C9DA6, 0.7f);
        float cy = top + ph / 2, bwid = 28, bh = 24;
        if (declineKey != null) {
            float dx = w - 2 * bwid - 16;
            g.round(dx, cy - bh / 2, bwid, bh, 4, 0xFFFF3B30);
            PhoneUi.glyph(g, "end", dx + bwid / 2 - 6, cy - 6, 12, 0xFFFFFFFF);
            keyCap(g, dx + bwid / 2, top + ph + 3, declineKey);
        }
        float ax = w - bwid - 9;
        g.round(ax, cy - bh / 2, bwid, bh, 4, green);
        PhoneUi.glyph(g, acceptGlyph, ax + bwid / 2 - 5.5f, cy - 5.5f, 11, 0xFFFFFFFF);
        if (acceptKey != null) keyCap(g, ax + bwid / 2, top + ph + 3, acceptKey);
    }

    /** Whole screen pixels per point, about the GUI scale: pop-ups stay sharp and readable at every size. */
    static float crispScale(float guiScale) {
        return Math.max(1f, Math.round(guiScale * 0.75f));
    }

    static String keyName() {
        try {
            return keyName(PhoneModule.instance.openKey.getValue(), "O");
        } catch (Throwable t) {
            return "O";
        }
    }

    static String replyKeyName() {
        try {
            int k = PhoneModule.instance.replyKey.getValue();
            return k <= 0 ? null : keyName(k, "Enter");
        } catch (Throwable t) {
            return null;
        }
    }

    static String keyName(int k, String fallback) {
        try {
            String n = org.lwjgl.glfw.GLFW.glfwGetKeyName(k, 0);
            if (n != null && !n.isBlank()) return n.toUpperCase();
            return switch (k) {
                case 32 -> "Space";
                case 257 -> "Enter";
                case 258 -> "Tab";
                case 280 -> "Caps Lock";
                case 340 -> "Left Shift";
                case 341 -> "Left Ctrl";
                case 342 -> "Left Alt";
                case 344 -> "Right Shift";
                case 345 -> "Right Ctrl";
                case 346 -> "Right Alt";
                case 262 -> "Right";
                case 263 -> "Left";
                case 264 -> "Down";
                case 265 -> "Up";
                case 260 -> "Insert";
                case 261 -> "Delete";
                case 266 -> "Page Up";
                case 267 -> "Page Down";
                case 268 -> "Home";
                case 269 -> "End";
                case 283 -> "Print";
                case 284 -> "Pause";
                default -> k >= 290 && k <= 314 ? "F" + (k - 289) : fallback;
            };
        } catch (Throwable t) {
            return fallback;
        }
    }

    private static void keyCap(PhoneGfx g, float cx, float y, String k) {
        float w = Math.max(11, g.tw(k, 0.55f) + 6);
        g.round(cx - w / 2, y, w, 10, 2, 0xE0141519);
        g.ring(cx - w / 2, y, w, 10, 2, 0.5f, 0x22FFFFFF);
        g.textC(k, cx, y + 5 - g.th(0.55f) / 2, 0xFFFFFFFF, 0.55f);
    }
}
