package hook.phone;

import net.minecraft.class_310;
import net.minecraft.class_332;

/** What the phone shows while it is in your pocket: message banners, incoming calls, the running call. */
final class PhoneHud {
    private static PhoneNet.Banner banner;
    private static long bannerAt;

    private PhoneHud() {
    }

    static void render(class_332 ctx) {
        class_310 mc = class_310.method_1551();
        if (mc.field_1690.field_1842) return;
        float s = Math.max(1f, (float) mc.method_22683().method_4495());
        int sw = mc.method_22683().method_4489();
        float p = Math.max(1.5f, Math.round(s * 0.9f * 2f) / 2f);
        PhoneData d = PhoneData.get();
        ctx.method_51448().pushMatrix();
        ctx.method_51448().scale(1f / s, 1f / s);
        try {
            float w = 190;
            float ox = sw / 2f - w * p / 2f;
            PhoneGfx g = new PhoneGfx(ctx, ox, 6 * p, p);
            g.ts = new float[]{0.85f, 1f, 1.2f}[Math.max(0, Math.min(2, d.settings.textSize))];
            boolean dark = d.settings.dark;
            int bg = dark ? 0xF01C1D24 : 0xF5FFFFFF, fg = dark ? 0xFFF4F4F6 : 0xFF141418, sub = dark ? 0xFF9C9DA6 : 0xFF6E6E76;
            PhoneCall.State st = PhoneCall.state;
            String key = keyName();
            if (st == PhoneCall.State.INCOMING) {
                // small call pill at the top: skin face, name, decline / accept with their keys
                float p2 = Math.max(1f, p * 0.7f);
                w = 176;
                float gts = g.ts;
                g = new PhoneGfx(ctx, sw / 2f - w * p2 / 2f, 5 * p, p2);
                g.ts = gts;
                float pulse = (float) (Math.sin(System.currentTimeMillis() / 220.0) * 0.5 + 0.5);
                float age = Math.min(1f, (System.currentTimeMillis() - PhoneCall.stateAt) / 280f);
                float ph = 38, top = -ph - 8 + (ph + 8) * PhoneScreen.ease(age);
                g.round(0, top, w, ph, ph / 2, 0xF2141519);
                String name = d.name(PhoneCall.peer);
                float hs = 26;
                g.round(6 - pulse * 1.5f, top + 6 - pulse * 1.5f, hs + pulse * 3, hs + pulse * 3, 5, PhoneGfx.alpha(0xFF34C759, 0.25f + pulse * 0.35f));
                g.head(PhoneCall.peer, name, 6, top + 6, hs);
                g.text(g.fit(name, w - 112, 0.8f), 38, top + 8, 0xFFFFFFFF, 0.8f);
                g.text(PhoneCall.video ? "FaceTime video" : "Hook call", 38, top + 21, 0xFF9C9DA6, 0.6f);
                // decline (red) and accept (green), each with the key that does it
                String dk = keyName(PhoneModule.instance.declineKey.getValue(), "N");
                float cy = top + ph / 2;
                g.circle(w - 52, cy, 12, 0xFFFF3B30);
                PhoneUi.glyph(g, "end", w - 57, cy - 5, 10, 0xFFFFFFFF);
                g.circle(w - 20, cy, 12, 0xFF34C759);
                PhoneUi.glyph(g, PhoneCall.video ? "video" : "phone", w - 25, cy - 5, 10, 0xFFFFFFFF);
                keyCap(g, w - 52, top + ph + 3, dk);
                keyCap(g, w - 20, top + ph + 3, key);
                return;
            }
            // with the phone out, calls and banners show on the phone itself
            if (PhoneScreen.current != null) return;
            if (PhoneCall.busy() || st == PhoneCall.State.ENDED) {
                String name = PhoneCall.peer == null ? "" : d.name(PhoneCall.peer);
                String t = st == PhoneCall.State.LIVE ? String.format("%02d:%02d", PhoneCall.seconds() / 60, PhoneCall.seconds() % 60)
                    : st == PhoneCall.State.OUTGOING ? "calling..." : PhoneCall.endReason;
                g.ox = 8 * p;
                float pw = 30 + g.tw(name + "  " + t, 0.7f) + (PhoneCall.muted ? 14 : 0);
                g.round(0, 0, pw, 18, 9, st == PhoneCall.State.ENDED ? 0xEE3A3B43 : 0xEE1F8F3F);
                g.head(PhoneCall.peer, name, 4, 3, 12);
                g.text(name + "  " + t, 20, 5, 0xFFFFFFFF, 0.7f);
                if (PhoneCall.muted) PhoneUi.glyph(g, "micoff", pw - 13, 5, 8, 0xFFFFFFFF);
                if (st == PhoneCall.State.LIVE && !PhoneCall.muted && PhoneCall.myLevel > 0.04f) {
                    g.rect(4, 15.5f, 12 * Math.min(1f, PhoneCall.myLevel * 3), 1.2f, 0xFFFFFFFF);
                }
                g.ox = ox;
            }
            // message / request banners
            if (banner == null || System.currentTimeMillis() - bannerAt > 4500L) {
                banner = PhoneNet.banners.poll();
                bannerAt = System.currentTimeMillis();
                if (banner != null && (!d.settings.banners || d.settings.dnd)) banner = null;
            }
            if (banner == null) return;
            float age = (System.currentTimeMillis() - bannerAt) / 1000f;
            float in = PhoneScreen.ease(Math.min(1f, age / 0.3f)), out = age > 4.1f ? PhoneScreen.ease(Math.min(1f, (age - 4.1f) / 0.35f)) : 0f;
            float y = -48 + 48 * in - 48 * out;
            g.round(0, y, w, 40, 11, bg);
            g.head(banner.uuid(), banner.title(), 8, y + 7, 26);
            g.text(g.fit(banner.title(), w - 80, 0.8f), 42, y + 7, fg, 0.8f);
            g.textR("Phone", w - 8, y + 7.5f, sub, 0.55f);
            g.text(g.fit(banner.text(), w - 50, 0.66f), 42, y + 22, sub, 0.66f);
        } finally {
            ctx.method_51448().popMatrix();
        }
    }

    static String keyName() {
        try {
            return keyName(PhoneModule.instance.openKey.getValue(), "O");
        } catch (Throwable t) {
            return "O";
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
                default -> k >= 290 && k <= 314 ? "F" + (k - 289) : fallback;
            };
        } catch (Throwable t) {
            return fallback;
        }
    }

    private static void keyCap(PhoneGfx g, float cx, float y, String k) {
        float w = Math.max(11, g.tw(k, 0.55f) + 6);
        g.round(cx - w / 2, y, w, 10, 2.5f, 0xE0141519);
        g.textC(k, cx, y + 5 - g.th(0.55f) / 2, 0xFFFFFFFF, 0.55f);
    }
}
