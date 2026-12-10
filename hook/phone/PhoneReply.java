package hook.phone;

import java.util.function.Consumer;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_437;

/**
 * Answering a pop-up without opening the phone: Hook Phone chats, groups and (through the hidden WhatsApp page)
 * WhatsApp chats.
 */
final class PhoneReply {
    private PhoneReply() {
    }

    /** Sends a reply to where the pop-up came from. {@code done} gets null when it went out, else a short problem. */
    static void send(PhoneNet.Banner b, String text, Consumer<String> done) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            done.accept("Type a message first");
            return;
        }
        if ("whatsapp".equals(b.kind())) {
            PhoneWhatsApp.reply(b.chat(), t, ok -> done.accept(ok ? null : "Couldn't reach that chat - open WhatsApp to reply"));
            return;
        }
        String chat = b.chat();
        PhoneData d = PhoneData.get();
        if (chat == null || (PhoneData.isGroup(chat) ? d.group(chat) == null : PhoneNet.friend(chat) == null)) {
            done.accept("You can't write there anymore");
            return;
        }
        PhoneNet.sendText(chat, t);
        d.markRead(chat);
        PhoneSounds.tap();
        done.accept(null);
    }

    /** The reply box in game: the pop-up stays at the top and gets a text box under it. */
    static final class Box extends class_437 {
        private final PhoneNet.Banner banner;
        private final StringBuilder text = new StringBuilder();
        private volatile String problem;
        private volatile boolean sending;
        private volatile long sentAt = -1L;
        private final long openedAt = System.currentTimeMillis();
        private float sendX, sendY, sendW, sendH, ox, oy, q;

        Box(PhoneNet.Banner banner) {
            super(class_2561.method_43473());
            this.banner = banner;
        }

        static void open(PhoneNet.Banner b) {
            PhoneHud.taken();
            class_310.method_1551().method_1507(new Box(b));
        }

        @Override
        public void method_25420(class_332 ctx, int mouseX, int mouseY, float delta) {
        }

        @Override
        public void method_25394(class_332 ctx, int mouseX, int mouseY, float delta) {
            class_310 mc = class_310.method_1551();
            if (this.sentAt > 0 && System.currentTimeMillis() - this.sentAt > 750L) {
                mc.method_1507(null);
                return;
            }
            float s = Math.max(1f, (float) mc.method_22683().method_4495());
            int sw = mc.method_22683().method_4489();
            this.q = PhoneHud.crispScale(s);
            float bw = 232;
            this.ox = Math.round(sw / 2f - bw * this.q / 2f);
            this.oy = Math.round(6 * this.q);
            ctx.method_51448().pushMatrix();
            ctx.method_51448().scale(1f / s, 1f / s);
            try {
                PhoneData d = PhoneData.get();
                PhoneGfx g = new PhoneGfx(ctx, this.ox, this.oy, this.q);
                g.ts = new float[]{0.85f, 1f, 1.2f}[Math.max(0, Math.min(2, d.settings.textSize))];
                g.crisp = true;
                float in = PhoneScreen.ease(Math.min(1f, (System.currentTimeMillis() - this.openedAt) / 220f));
                float h = PhoneHud.bannerCard(g, this.banner, bw, 0, true, null);
                // the text box slides out under the pop-up
                float by = h + 3, bh = 34;
                g.alpha = Math.round(255 * in);
                PhoneHud.card(g, 0, by - 6 * (1 - in), bw, bh);
                float fx = 8, fy = by + 7 - 6 * (1 - in), fw = bw - 50, fh = 20;
                g.round(fx, fy, fw, fh, 3, 0xFF22232A);
                g.ring(fx, fy, fw, fh, 3, 0.5f, 0x33FFFFFF);
                float size = 0.72f;
                String shown = this.text.toString();
                while (g.tw(shown, size) > fw - 14 && shown.length() > 0) shown = shown.substring(1);
                if (this.text.length() == 0) g.text(this.banner.replyable() && "whatsapp".equals(this.banner.kind()) ? "Reply in WhatsApp" : "Reply to " + this.banner.title(), fx + 7, fy + (fh - g.th(size)) / 2, 0xFF6E6F78, size);
                else g.text(shown, fx + 7, fy + (fh - g.th(size)) / 2, 0xFFFFFFFF, size);
                if (!this.sending && this.sentAt < 0 && (System.currentTimeMillis() / 530L) % 2 == 0) {
                    float cx = fx + 7 + (this.text.length() == 0 ? 0 : g.tw(shown, size)) + 0.5f;
                    g.rect(cx, fy + 4, Math.max(1f / this.q, 0.8f), fh - 8, 0xFF2F8CFF);
                }
                boolean can = this.text.toString().trim().length() > 0 && !this.sending && this.sentAt < 0;
                this.sendX = bw - 36;
                this.sendY = fy;
                this.sendW = 28;
                this.sendH = fh;
                int accent = "whatsapp".equals(this.banner.kind()) ? 0xFF25D366 : d.settings.accent;
                g.round(this.sendX, this.sendY, this.sendW, this.sendH, 3, this.sentAt > 0 ? 0xFF34C759 : can ? accent : 0xFF3A3B43);
                PhoneUi.glyph(g, this.sentAt > 0 ? "check" : "send", this.sendX + this.sendW / 2 - 5, this.sendY + fh / 2 - 5, 10, 0xFFFFFFFF);
                // under the box: what Enter / Esc do, or how it went
                String hint = this.sentAt > 0 ? "Sent" : this.sending ? "Sending..." : this.problem != null ? this.problem : "Enter to send  ·  Esc to close";
                int hc = this.sentAt > 0 ? 0xFF34C759 : this.problem != null && !this.sending ? 0xFFFF6B5E : 0xFFB8B9C2;
                float hw = g.tw(hint, 0.55f) + 12;
                g.round(bw / 2 - hw / 2, by + bh + 4, hw, 11, 2.5f, 0xC8121318);
                g.textC(hint, bw / 2, by + bh + 9.5f - g.th(0.55f) / 2, hc, 0.55f);
                g.alpha = 255;
            } finally {
                ctx.method_51448().popMatrix();
            }
        }

        private void submit() {
            if (this.sending || this.sentAt > 0) return;
            if (this.text.toString().trim().isEmpty()) {
                this.problem = "Type a message first";
                return;
            }
            this.sending = true;
            this.problem = null;
            send(this.banner, this.text.toString(), err -> {
                this.sending = false;
                if (err == null) this.sentAt = System.currentTimeMillis();
                else this.problem = err;
            });
        }

        @Override
        public boolean method_25404(class_11908 key) {
            int code = key.comp_4795(), mods = key.comp_4797();
            boolean ctrl = (mods & 2) != 0;
            if (code == 256) {
                class_310.method_1551().method_1507(null);
                return true;
            }
            if (this.sending || this.sentAt > 0) return true;
            if (code == 257 || code == 335) {
                submit();
                return true;
            }
            if (code == 259 && this.text.length() > 0) {
                if (ctrl) {
                    int i = this.text.toString().stripTrailing().lastIndexOf(' ');
                    this.text.setLength(Math.max(0, i + 1));
                } else {
                    this.text.setLength(this.text.length() - 1);
                }
                this.problem = null;
                return true;
            }
            if (ctrl && code == 86) {
                try {
                    String clip = org.lwjgl.glfw.GLFW.glfwGetClipboardString(class_310.method_1551().method_22683().method_4490());
                    if (clip != null) type(clip.replaceAll("[\\r\\n]+", " "));
                } catch (Throwable ignored) {
                }
                return true;
            }
            return true;
        }

        void type(String s) {
            for (char c : s.toCharArray()) {
                if (this.text.length() >= 1500) break;
                if (c >= 32 && c != 127) this.text.append(c);
            }
            this.problem = null;
        }

        @Override
        public boolean method_25400(class_11905 input) {
            if (!input.method_74227() || this.sending || this.sentAt > 0) return true;
            type(input.method_74226());
            return true;
        }

        @Override
        public boolean method_25402(class_11909 click, boolean doubled) {
            float s = Math.max(1f, (float) class_310.method_1551().method_22683().method_4495());
            float x = (float) ((click.comp_4798() * s - this.ox) / this.q), y = (float) ((click.comp_4799() * s - this.oy) / this.q);
            if (x >= this.sendX && x < this.sendX + this.sendW && y >= this.sendY && y < this.sendY + this.sendH) submit();
            return true;
        }

        @Override
        public boolean method_25421() {
            return false;
        }
    }
}
