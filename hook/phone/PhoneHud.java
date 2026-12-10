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
                // the call pop-up: a clean dark pill at the top, the caller's face in a circle, decline / accept with their keys
                float q = crispScale(s);
                w = 214;
                float gts = g.ts;
                g = new PhoneGfx(ctx, Math.round(sw / 2f - w * q / 2f), Math.round(6 * q), q);
                g.ts = gts;
                g.crisp = true;
                float pulse = (float) (Math.sin(System.currentTimeMillis() / 220.0) * 0.5 + 0.5);
                float age = Math.min(1f, (System.currentTimeMillis() - PhoneCall.stateAt) / 300f);
                float ph = 46, top = -ph - 10 + (ph + 10) * PhoneScreen.ease(age);
                g.round(0, top, w, ph, ph / 2, 0xF20E0F12);
                g.round(0.5f, top + 0.5f, w - 1, ph * 0.45f, ph / 2, 0x0DFFFFFF);
                String name = d.name(PhoneCall.peer);
                float hs = 32, hx = 7, hy = top + (ph - hs) / 2;
                // a soft green ring that breathes while it rings
                g.circle(hx + hs / 2, hy + hs / 2, hs / 2 + 2 + pulse * 1.5f, PhoneGfx.alpha(0xFF34C759, 0.35f + pulse * 0.4f));
                g.circle(hx + hs / 2, hy + hs / 2, hs / 2 + 1, 0xFF0E0F12);
                g.headRound(PhoneCall.peer, name, hx, hy, hs);
                float tx = hx + hs + 8;
                g.text(g.fit(name, w - tx - 70, 0.8f), tx, top + 11, 0xFFFFFFFF, 0.8f);
                g.text(PhoneCall.video ? "FaceTime video" : "Hook Phone call", tx, top + 26, 0xFF9C9DA6, 0.6f);
                String dk = keyName(PhoneModule.instance.declineKey.getValue(), "N");
                float cy = top + ph / 2;
                g.circle(w - 56, cy, 14, 0xFFFF3B30);
                PhoneUi.glyph(g, "end", w - 61, cy - 5, 10, 0xFFFFFFFF);
                g.circle(w - 22, cy, 14, 0xFF34C759);
                PhoneUi.glyph(g, PhoneCall.video ? "video" : "phone", w - 27, cy - 5, 10, 0xFFFFFFFF);
                keyCap(g, w - 56, top + ph + 3, dk);
                keyCap(g, w - 22, top + ph + 3, key);
                return;
            }
            // with the phone out, calls and banners show on the phone itself
            // (sideways the phone shows only the video: then the pop-ups come here too)
            if (PhoneScreen.current != null && !PhoneScreen.current.isLand()) return;
            String wa = PhoneWhatsApp.callFrom;
            if (wa != null) {
                // a WhatsApp call: the green call pill with who calls; the phone key opens WhatsApp to answer
                float q = crispScale(s);
                float cw = 214;
                PhoneGfx c = new PhoneGfx(ctx, Math.round(sw / 2f - cw * q / 2f), Math.round(6 * q), q);
                c.ts = g.ts;
                c.crisp = true;
                float pulse = (float) (Math.sin(System.currentTimeMillis() / 220.0) * 0.5 + 0.5);
                float age = Math.min(1f, (System.currentTimeMillis() - PhoneWhatsApp.callAt) / 300f);
                float ph = 46, top = -ph - 10 + (ph + 10) * PhoneScreen.ease(age);
                c.round(0, top, cw, ph, ph / 2, 0xF20E0F12);
                c.round(0.5f, top + 0.5f, cw - 1, ph * 0.45f, ph / 2, 0x0DFFFFFF);
                float hs = 32, hx = 7, hy = top + (ph - hs) / 2;
                c.circle(hx + hs / 2, hy + hs / 2, hs / 2 + 2 + pulse * 1.5f, PhoneGfx.alpha(0xFF25D366, 0.35f + pulse * 0.4f));
                c.circle(hx + hs / 2, hy + hs / 2, hs / 2 + 1, 0xFF0E0F12);
                c.headRound(null, wa, hx, hy, hs);
                c.text(c.fit(wa, cw - 100, 0.8f), 46, top + 12, 0xFFFFFFFF, 0.8f);
                c.text("WhatsApp call · " + key + " to answer", 46, top + 25, 0xFF8E8E96, 0.6f);
                c.circle(cw - 24, top + ph / 2, 14, 0xFF25D366);
                PhoneUi.glyph(c, "phone", cw - 29, top + ph / 2 - 5, 10, 0xFFFFFFFF);
                return;
            }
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
            // the message pop-up: same dark pill style, round face, name, the message on up to two sharp lines
            float q = crispScale(s);
            float bw = 220;
            PhoneGfx b = new PhoneGfx(ctx, Math.round(sw / 2f - bw * q / 2f), Math.round(6 * q), q);
            b.ts = g.ts;
            b.crisp = true;
            java.util.List<String> lines = b.wrap(banner.text(), bw - 58, 0.66f);
            if (lines.size() > 2) {
                lines = new java.util.ArrayList<>(lines.subList(0, 2));
                lines.set(1, b.fit(lines.get(1) + "…", bw - 58, 0.66f));
            }
            float bh = 24 + Math.max(1, lines.size()) * 10 + 4;
            float age = (System.currentTimeMillis() - bannerAt) / 1000f;
            float in = PhoneScreen.ease(Math.min(1f, age / 0.3f)), out = age > 4.1f ? PhoneScreen.ease(Math.min(1f, (age - 4.1f) / 0.35f)) : 0f;
            float y = -bh - 10 + (bh + 10) * in - (bh + 10) * out;
            b.round(0, y, bw, bh, 18, 0xF20E0F12);
            b.round(0.5f, y + 0.5f, bw - 1, Math.min(bh, 20), 18, 0x0DFFFFFF);
            float hs = 30;
            b.headRound(banner.uuid(), banner.title(), 9, y + 8, hs);
            String kind = "request".equals(banner.kind()) ? "Friends" : "missed".equals(banner.kind()) ? "FaceTime" : "whatsapp".equals(banner.kind()) ? "WhatsApp" : "chess".equals(banner.kind()) ? "Chess" : "Messages";
            b.text(b.fit(banner.title(), bw - 110, 0.78f), 47, y + 8, 0xFFFFFFFF, 0.78f);
            b.textR(kind + " · now", bw - 12, y + 9, 0xFF8E8E96, 0.55f);
            for (int i = 0; i < lines.size(); i++) b.text(lines.get(i), 47, y + 21 + i * 10, 0xFFD6D6DC, 0.66f);
        } finally {
            ctx.method_51448().popMatrix();
        }
    }

    /** Whole screen pixels per point, about the GUI scale: pop-ups stay sharp and readable at every size. */
    private static float crispScale(float guiScale) {
        return Math.max(1f, Math.round(guiScale * 0.75f));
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
        g.round(cx - w / 2, y, w, 10, 2.5f, 0xE0141519);
        g.textC(k, cx, y + 5 - g.th(0.55f) / 2, 0xFFFFFFFF, 0.55f);
    }
}
