package hook.feature;

import hook.manager.Friends;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.class_310;
import net.minecraft.class_640;

/** The friends page of the click GUI: type a name to add it, or pick players that are on your server. */
final class FriendsUiScreen {
    private static final int TEXT = UiRenderer.white(0.96f);
    private static final int SUB = UiRenderer.white(0.55f);
    private final List<Hit> hits = new ArrayList<>();
    private final Map<String, Float> hover = new HashMap<>();
    private final UiScrollbar bar = new UiScrollbar();
    private boolean opened, error;
    private float progress, u, dt, caret;
    private float x, y, w, h;
    private double mx, my;
    private float[] clip;
    private String input = "", status = "";

    private record Hit(float x, float y, float w, float h, Runnable action) {
    }

    void open() {
        this.opened = true;
        this.input = "";
        this.status = "";
        this.bar.reset();
        UiAudio.play(UiAudio.Cue.OPEN);
    }

    void close() {
        this.opened = false;
        this.bar.release();
        UiAudio.play(UiAudio.Cue.BACK);
    }

    boolean active() {
        return this.opened || this.progress > 0.005f;
    }

    float visibility() {
        return this.progress;
    }

    private float d(float v) {
        return v * this.u;
    }

    private float an(String key, boolean on) {
        float v = this.hover.getOrDefault(key, 0.0f);
        v += ((on ? 1.0f : 0.0f) - v) * (1.0f - (float) Math.exp(-14.0f * this.dt));
        this.hover.put(key, v);
        return v;
    }

    private boolean hot(float bx, float by, float bw, float bh) {
        if (this.clip != null && (this.my < this.clip[1] || this.my >= this.clip[1] + this.clip[3])) return false;
        return this.mx >= bx && this.my >= by && this.mx < bx + bw && this.my < by + bh;
    }

    private void hit(float bx, float by, float bw, float bh, Runnable action) {
        if (this.clip != null) {
            float end = Math.min(by + bh, this.clip[1] + this.clip[3]);
            by = Math.max(by, this.clip[1]);
            bh = end - by;
            if (bh <= 0.0f) return;
        }
        this.hits.add(new Hit(bx, by, bw, bh, action));
    }

    void render(UiRenderer ui, float px, float py, float pw, float ph, float unit, float delta, double mouseX, double mouseY, boolean interactive) {
        this.u = unit;
        this.dt = delta;
        this.mx = mouseX;
        this.my = mouseY;
        this.caret += delta;
        this.progress += ((this.opened ? 1.0f : 0.0f) - this.progress) * (1.0f - (float) Math.exp(-14.0f * delta));
        this.hits.clear();
        if (this.progress < 0.005f && !this.opened) {
            this.progress = 0.0f;
            return;
        }
        this.x = px;
        this.y = py + this.d(6.0f) * (1.0f - UiEasing.out(this.progress));
        this.w = pw;
        this.h = ph;
        this.clip = null;
        boolean on = this.opened && interactive && this.progress > 0.6f;
        ui.pushAlpha(this.progress);
        float line = Math.max(1.0f, this.u * 0.9f);
        List<Friends.Friend> friends = Friends.all();
        ui.round(this.x + this.d(22.0f), this.y + this.d(18.0f), this.d(44.0f), this.d(44.0f), this.d(14.0f), UiRenderer.white(0.07f));
        ui.outline(this.x + this.d(22.0f), this.y + this.d(18.0f), this.d(44.0f), this.d(44.0f), this.d(14.0f), line, UiRenderer.white(0.09f));
        ui.icon(UiIcon.HEART, this.x + this.d(33.5f), this.y + this.d(29.5f), this.d(21.0f), TEXT);
        ui.text("Friends", this.x + this.d(82.0f), this.y + this.d(19.0f), this.d(21.0f), 1, TEXT);
        ui.text(friends.size() + (friends.size() == 1 ? " friend" : " friends") + ". Modules with \"Ignore Friends\" leave them alone.", this.x + this.d(83.0f), this.y + this.d(45.0f), this.d(12.0f), 0, SUB);
        float cx = this.x + this.w - this.d(54.0f), cy = this.y + this.d(24.0f);
        float ca = this.an("close", on && this.hot(cx, cy, this.d(32.0f), this.d(32.0f)));
        ui.round(cx, cy, this.d(32.0f), this.d(32.0f), this.d(10.0f), UiRenderer.white(0.02f + 0.075f * ca));
        ui.icon(UiIcon.CLOSE, cx + this.d(8.0f), cy + this.d(8.0f), this.d(16.0f), UiRenderer.white(0.55f + 0.4f * ca));
        if (on) this.hit(cx, cy, this.d(32.0f), this.d(32.0f), this::close);
        ui.rect(this.x + this.d(20.0f), this.y + this.d(78.0f), this.w - this.d(40.0f), Math.max(1.0f, this.u), UiRenderer.white(0.055f));

        // name field + add
        float fx = this.x + this.d(22.0f), fy = this.y + this.d(92.0f), fw = this.w - this.d(44.0f) - this.d(120.0f), fh = this.d(40.0f);
        ui.round(fx, fy, fw, fh, this.d(12.0f), UiRenderer.white(0.055f));
        ui.outline(fx, fy, fw, fh, this.d(12.0f), line, UiPalette.accent(0.35f));
        ui.text(this.input.isEmpty() ? "Type a player name to add or search" : this.input, fx + this.d(14.0f), fy + this.d(12.0f), this.d(13.0f), 0, this.input.isEmpty() ? SUB : TEXT);
        if (this.caret % 1.2f < 0.6f) ui.rect(fx + this.d(15.0f) + (this.input.isEmpty() ? -this.d(4.0f) : ui.textWidth(this.input, this.d(13.0f), 0)), fy + this.d(10.0f), line, this.d(20.0f), TEXT);
        this.button(ui, "add", "Add friend", fx + fw + this.d(10.0f), fy, this.d(110.0f), fh, on && !this.input.isEmpty(), true, this::addTyped);

        // one list: friends first, then players on this server
        String q = this.input.toLowerCase(Locale.ROOT);
        List<String> mine = new ArrayList<>();
        List<String> others = new ArrayList<>();
        Set<String> here = new HashSet<>();
        Map<String, class_640> infos = new HashMap<>();
        for (class_640 info : Friends.online()) {
            String n = info.method_2966().name();
            here.add(n.toLowerCase(Locale.ROOT));
            infos.put(n, info);
            if (!Friends.is(n) && n.toLowerCase(Locale.ROOT).contains(q)) others.add(n);
        }
        for (Friends.Friend f : friends) if (f.name().toLowerCase(Locale.ROOT).contains(q)) mine.add(f.name());
        mine.sort((a, b) -> Boolean.compare(here.contains(b.toLowerCase(Locale.ROOT)), here.contains(a.toLowerCase(Locale.ROOT))));
        float lx = this.x + this.d(22.0f), lw = this.w - this.d(44.0f), ly = this.y + this.d(146.0f), lh = this.h - this.d(146.0f) - this.d(46.0f);
        float rowH = this.d(48.0f), step = this.d(54.0f), head = this.d(28.0f);
        float content = head + Math.max(1, mine.size()) * step + (others.isEmpty() ? 0.0f : head + others.size() * step) + this.d(6.0f);
        this.bar.update(lh, content, delta);
        ui.pushClip(lx - this.d(2.0f), ly, lw + this.d(4.0f), lh);
        this.clip = new float[]{lx, ly, lw, lh};
        float ry = ly - this.bar.pos;
        ui.text("YOUR FRIENDS", lx + this.d(2.0f), ry + this.d(6.0f), this.d(10.5f), 1, UiRenderer.white(0.42f));
        ry += head;
        if (mine.isEmpty()) {
            ui.text(friends.isEmpty() ? "No friends yet. Type a name above, or middle-click a player in game." : "No friend with that name.", lx + this.d(2.0f), ry + this.d(14.0f), this.d(12.0f), 0, SUB);
            ry += step;
        }
        for (String n : mine) {
            if (ry + rowH > ly && ry < ly + lh) this.row(ui, n, here.contains(n.toLowerCase(Locale.ROOT)) ? "On this server" : "Not on this server", true, lx, ry, lw - this.d(10.0f), rowH, on, null);
            ry += step;
        }
        if (!others.isEmpty()) {
            ui.text("PLAYERS ON THIS SERVER", lx + this.d(2.0f), ry + this.d(6.0f), this.d(10.5f), 1, UiRenderer.white(0.42f));
            ry += head;
            for (String n : others) {
                if (ry + rowH > ly && ry < ly + lh) this.row(ui, n, infos.get(n).method_2959() + " ms", false, lx, ry, lw - this.d(10.0f), rowH, on, infos.get(n));
                ry += step;
            }
        }
        this.clip = null;
        ui.popClip();
        this.bar.draw(ui, lx + lw - this.d(1.0f), ly, lh, this.u, this.mx, this.my, delta);
        String foot = this.status.isEmpty() ? "Tip: middle-click a player in game, or use .friend add <name> in chat." : this.status;
        ui.text(ui.ellipsize(foot, lw, this.d(11.0f), 0), lx, this.y + this.h - this.d(30.0f), this.d(11.0f), 0, this.error && !this.status.isEmpty() ? UiRenderer.argb(1.0f, 255, 120, 120) : SUB);
        ui.popAlpha();
    }

    private void row(UiRenderer ui, String name, String sub, boolean friend, float rx, float ry, float rw, float rh, boolean on, class_640 info) {
        float a = this.an("row:" + friend + name, on && this.hot(rx, ry, rw, rh));
        int accent = friend ? 0xFF000000 | hook.module.modules.client.Hook.friendColor.getArgb() : UiRenderer.white(0.75f);
        ui.round(rx, ry, rw, rh, this.d(14.0f), UiRenderer.white(0.03f + 0.025f * a));
        ui.outline(rx, ry, rw, rh, this.d(14.0f), Math.max(1.0f, this.u * 0.9f), UiRenderer.white(0.055f + 0.05f * a));
        float s = this.d(28.0f);
        ui.round(rx + this.d(10.0f), ry + (rh - s) / 2.0f, s, s, this.d(9.0f), UiRenderer.white(0.08f));
        ui.textCentered(name.replaceAll("^[.*]", "").substring(0, 1).toUpperCase(Locale.ROOT), rx + this.d(10.0f) + s / 2.0f, ry + (rh - this.d(13.0f)) / 2.0f - this.d(0.5f), this.d(13.0f), 1, accent);
        ui.text(ui.ellipsize(name, rw - this.d(170.0f), this.d(13.5f), 1), rx + this.d(50.0f), ry + this.d(8.0f), this.d(13.5f), 1, friend ? accent : TEXT);
        ui.text(sub, rx + this.d(50.0f), ry + this.d(28.0f), this.d(10.5f), 0, SUB);
        this.button(ui, "btn:" + friend + name, friend ? "Remove" : "Add", rx + rw - this.d(96.0f), ry + this.d(8.0f), this.d(86.0f), this.d(32.0f), on, !friend, () -> {
            if (friend) {
                Friends.remove(name);
                this.status = name + " removed.";
                this.error = false;
            } else {
                this.result(name, Friends.add(name, info.method_2966().id()));
            }
            UiAudio.play(UiAudio.Cue.CONFIRM);
        });
    }

    private void button(UiRenderer ui, String key, String label, float bx, float by, float bw, float bh, boolean on, boolean accent, Runnable action) {
        float a = this.an(key, on && this.hot(bx, by, bw, bh));
        ui.round(bx, by, bw, bh, this.d(11.0f), UiEasing.mix(UiRenderer.white((accent && on ? 0.07f : 0.035f) + 0.04f * a), UiPalette.accent(0.09f + 0.04f * a), accent && on ? 0.25f : 0.0f));
        ui.outline(bx, by, bw, bh, this.d(11.0f), Math.max(1.0f, this.u * 0.9f), UiRenderer.white(on ? 0.08f + 0.075f * a : 0.035f));
        ui.textCentered(label, bx + bw / 2.0f, by + (bh - this.d(11.5f)) / 2.0f - this.d(0.5f), this.d(11.5f), 1, UiRenderer.white(on ? 0.84f + 0.12f * a : 0.26f));
        if (on) this.hit(bx, by, bw, bh, action);
    }

    private void result(String name, String problem) {
        this.error = problem != null;
        this.status = problem == null ? name + " is now your friend." : problem;
    }

    private void addTyped() {
        if (this.input.isEmpty()) return;
        String name = this.input;
        this.result(name, Friends.add(name, null));
        if (!this.error) {
            this.input = "";
            UiAudio.play(UiAudio.Cue.CONFIRM);
        }
    }

    boolean mouseClicked(double cx, double cy, int button) {
        if (!this.opened || this.progress < 0.6f || button != 0) return true;
        if (this.bar.press(cx, cy)) return true;
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            Hit t = this.hits.get(i);
            if (cx < t.x || cy < t.y || cx >= t.x + t.w || cy >= t.y + t.h) continue;
            t.action.run();
            return true;
        }
        if (cx < this.x || cy < this.y || cx >= this.x + this.w || cy >= this.y + this.h) this.close();
        return true;
    }

    void mouseDragged(double cy) {
        this.bar.drag(cy);
    }

    void mouseReleased() {
        this.bar.release();
    }

    void mouseScrolled(double amount) {
        this.bar.wheel((float) -amount * this.d(70.0f));
    }

    boolean keyPressed(int key, int mods) {
        boolean ctrl = (mods & 2) != 0;
        if (key == 256) this.close();
        else if (key == 257 || key == 335) this.addTyped();
        else if (key == 259 && !this.input.isEmpty()) this.type(ctrl ? "" : this.input.substring(0, this.input.length() - 1));
        else if (ctrl && key == 86) this.type(this.input + class_310.method_1551().field_1774.method_1460().replaceAll("[^\\w.*]", ""));
        return true;
    }

    boolean charTyped(char c) {
        if (Character.isLetterOrDigit(c) || c == '_' || c == '.' || c == '*') this.type(this.input + c);
        return true;
    }

    private void type(String text) {
        this.input = text.substring(0, Math.min(17, text.length()));
        this.status = "";
        this.caret = 0.0f;
        this.bar.reset();
    }
}
