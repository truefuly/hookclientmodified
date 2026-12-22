package hook.feature;

import hook.module.setting.ItemSetting;
import hook.module.setting.RgbSetting;
import hook.module.setting.StorageBlocksSetting;
import hook.utils.EncryptedString;
import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Picks blocks, items, mobs or particles inside the menu: topics on the left, everything as pictures in the middle, and
 * what is picked on the right with its colour. Everything counts at once, there is no save button to forget.
 */
final class BlockPicker {
    private record Thing(String id, String name, Object item, StorageBlocksSetting.Entry entry) {
    }

    private final HookUiController c;
    private StorageBlocksSetting many;
    private ItemSetting one;
    private String query = "", topic = "All";
    private List<Thing> all = List.of(), shown = List.of();
    private final Map<String, Integer> topics = new LinkedHashMap<>();
    private final float[] scroll = new float[2], side = new float[2];
    private final float[] grid = new float[4], tray = new float[4];
    private float gridMax, trayMax;
    private String shownFor = "";
    private boolean mobs;

    BlockPicker(HookUiController c) {
        this.c = c;
    }

    boolean active() { return this.many != null || this.one != null; }

    void open(StorageBlocksSetting q) {
        this.many = q;
        this.one = null;
        List<Thing> l = new ArrayList<>();
        this.mobs = false;
        for (StorageBlocksSetting.Entry e : q.entries()) {
            this.mobs |= e.entityType() != null;
            l.add(new Thing(e.id().toLowerCase(Locale.ROOT), e.displayName(), picture(e), e));
        }
        this.start(l);
    }

    void open(ItemSetting q) {
        this.one = q;
        this.many = null;
        this.mobs = false;
        List<Thing> l = new ArrayList<>();
        for (Object o : this.c.host.items()) if (!q.blocksOnly() || q.accepts(o)) l.add(new Thing(idOf(o), this.c.host.itemName(o), o, null));
        this.start(l);
    }

    /** Blocks without an item get one that fits. */
    static Object picture(StorageBlocksSetting.Entry e) {
        if (e.item() != null && e.item() != net.minecraft.class_1802.field_8162) return e.item();
        String id = e.id().toLowerCase(Locale.ROOT);
        String as = id.contains("lava") ? "lava_bucket" : id.contains("water") || id.contains("bubble") ? "water_bucket" : id.contains("fire") ? "flint_and_steel" : id.contains("portal") ? "ender_eye" : id.contains("piston") ? "piston" : id.contains("kelp") ? "kelp" : id.contains("vine") ? "vine" : id.contains("snow") ? "snowball" : "map";
        return net.minecraft.class_7923.field_41178.method_63535(net.minecraft.class_2960.method_60656(as));
    }

    private static String idOf(Object item) {
        try { return net.minecraft.class_7923.field_41178.method_10221((net.minecraft.class_1792) item).method_12832(); } catch (Throwable t) { return ""; }
    }

    private void start(List<Thing> l) {
        this.all = l;
        this.query = "";
        this.topic = "All";
        this.shownFor = null;
        this.scroll[0] = this.scroll[1] = this.side[0] = this.side[1] = 0;
        this.topics.clear();
        this.topics.put("All", l.size());
        // only topics that have something in this list
        boolean gear = false;
        for (Thing x : l) gear |= x.id.endsWith("diamond_sword");
        if (l.size() > 24) for (Map.Entry<String, Predicate<String>> t : TOPICS.entrySet()) {
            boolean mob = t.getKey().equals("Hostile") || t.getKey().equals("Animals"), item = t.getKey().equals("Gear") || t.getKey().equals("Food");
            if (mob != this.mobs || item && !gear) continue;
            int n = 0;
            for (Thing x : l) if (t.getValue().test(x.id)) n++;
            if (n > 1) this.topics.put(t.getKey(), n);
        }
        UiAudio.play(UiAudio.Cue.OPEN);
    }

    /** Gone without a sound, the menu itself opens or closes. */
    void drop() {
        this.many = null;
        this.one = null;
    }

    void close() {
        this.many = null;
        this.one = null;
        UiAudio.play(UiAudio.Cue.BACK);
    }

    private static Predicate<String> of(String regex) {
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(regex);
        return s -> p.matcher(s).find();
    }

    private static final Map<String, Predicate<String>> TOPICS = new LinkedHashMap<>();
    static {
        TOPICS.put("Ores", of("_ore$|ancient_debris|^raw_|amethyst|_ingot$|^diamond$|^emerald$"));
        TOPICS.put("Containers", of("chest|barrel|shulker|hopper|furnace|smoker|dispenser|dropper|crafter|brewing|decorated_pot|vault"));
        TOPICS.put("Valuable", of("spawner|beacon|enchant|anvil|end_portal|dragon|^(diamond|emerald|gold|netherite|iron)_block|conduit|respawn_anchor|lodestone|netherite|totem|elytra"));
        TOPICS.put("Redstone", of("redstone|piston|observer|lever|button|pressure_plate|rail|comparator|repeater|lamp$|target|daylight|tripwire|note_block|tnt|sculk"));
        TOPICS.put("Building", of("planks|brick|stone|glass|wool|concrete|terracotta|slab|stairs|wall|fence|door|quartz|tuff|basalt|andesite|diorite|granite|prismarine|purpur|copper"));
        TOPICS.put("Nature", of("log$|wood$|leaves|sapling|grass|flower|fern|mushroom|vine|moss|azalea|bamboo|cactus|kelp|coral|dirt|sand|gravel|clay|snow|ice|crop|wheat|carrot|potato|beetroot|melon|pumpkin|berry|lily|dripstone|mud"));
        TOPICS.put("Hostile", of("zombie|skeleton|creeper|spider|witch|phantom|slime|magma|blaze|ghast|enderman|endermite|silverfish|guardian|pillager|vindicator|evoker|ravager|vex|warden|wither|hoglin|piglin|shulker$|breeze|bogged|stray|husk|drowned|creaking|dragon"));
        TOPICS.put("Animals", of("cow|pig$|sheep|chicken|horse|donkey|mule|llama|wolf|cat$|ocelot|fox|panda|rabbit|goat|frog|bee$|turtle|dolphin|squid|axolotl|camel|parrot|bat$|cod|salmon|tadpole|strider|sniffer|armadillo|mooshroom"));
        TOPICS.put("Gear", of("sword|_axe|pickaxe|shovel|_hoe|helmet|chestplate|leggings|boots|^bow$|crossbow|trident|mace|shield|spear|elytra"));
        TOPICS.put("Food", of("apple|bread|beef|porkchop|mutton|chicken|cod|salmon|carrot|potato|stew|soup|cookie|pie|cake|melon_slice|berries|honey_bottle"));
    }

    private List<Thing> visible() {
        String key = this.topic + "|" + this.query;
        if (key.equals(this.shownFor)) return this.shown;
        this.shownFor = key;
        String q = this.query.toLowerCase(Locale.ROOT).trim();
        Predicate<String> t = TOPICS.get(this.topic);
        List<Thing> first = new ArrayList<>(), rest = new ArrayList<>();
        for (Thing x : this.all) {
            if (q.isEmpty() ? t != null && !t.test(x.id) : !x.name.toLowerCase(Locale.ROOT).contains(q) && !x.id.contains(q.replace(' ', '_'))) continue;
            (!q.isEmpty() && x.name.toLowerCase(Locale.ROOT).startsWith(q) ? first : rest).add(x);
        }
        first.addAll(rest);
        this.shown = first;
        return first;
    }

    /** The colour of one block as a setting the colour wheel can work with. */
    static RgbSetting colorOf(StorageBlocksSetting.Entry e) {
        return new RgbSetting(EncryptedString.of(e.displayName()), 0xFF000000 | e.color().getRGB()) {
            @Override
            public void setArgb(int v) {
                super.setArgb(v);
                e.setColor(new Color(v & 0xFFFFFF));
            }
        };
    }

    boolean key(int k, boolean ctrl) {
        if (k == 256) this.close();
        else if (k == 259 && !this.query.isEmpty()) this.typed(ctrl ? "" : this.query.substring(0, this.query.length() - 1));
        else if ((k == 257 || k == 335) && !this.query.isEmpty() && !this.visible().isEmpty()) this.pick(this.visible().get(0));
        return true;
    }

    void type(char ch) { if (this.query.length() < 32) this.typed(this.query + ch); }

    private void typed(String q) {
        this.query = q;
        this.scroll[1] = 0;
        this.c.caretT = 0;
    }

    void wheel(double x, double y, float by) {
        if (HookUiController.inside(x, y, this.tray) && this.many != null) this.side[1] = UiEasing.clamp(this.side[1] - by, 0, this.trayMax);
        else this.scroll[1] = UiEasing.clamp(this.scroll[1] - by, 0, this.gridMax);
    }

    private void pick(Thing t) {
        if (this.one != null) {
            this.c.host.setItem(this.one, t.item);
            this.one = null;
            UiAudio.play(UiAudio.Cue.CONFIRM);
            return;
        }
        t.entry.toggle();
        UiAudio.play(t.entry.enabled() ? UiAudio.Cue.ON : UiAudio.Cue.OFF);
    }

    void draw(UiRenderer r) {
        HookUiController c = this.c;
        float a = c.an("blockpicker", this.active() ? 1.0f : 0.0f, 13.0f);
        if (a < 0.01f || !this.active()) return;
        float x = c.mainX(), y = c.wy, w = c.mainW(), h = c.mainH(), line = Math.max(1.0f, c.u * 0.9f);
        r.pushAlpha(a);
        r.pushTransform(0, (1 - UiEasing.out(a)) * c.d(16.0f), 1.0f);
        r.shadow(x, y, w, h, c.d(22.0f), c.d(26.0f), UiRenderer.argb(0.4f, 0, 0, 0));
        r.round(x, y, w, h, c.d(22.0f), UiRenderer.argb(0.975f, 19, 20, 24));
        r.outline(x, y, w, h, c.d(22.0f), line, UiRenderer.white(0.1f));
        c.hit(x, y, w, h, b -> { });

        // head: back, title, search
        float bs = c.d(40.0f), bx = x + c.d(18.0f), by = y + c.d(18.0f);
        float ha = c.an("bp:back", c.hot(bx, by, bs, bs) ? 1.0f : 0.0f, 15.0f);
        r.round(bx, by, bs, bs, c.d(13.0f), UiRenderer.white(0.06f + 0.07f * ha));
        r.icon(UiIcon.CHEVRON_LEFT, bx + c.d(9.0f), by + c.d(9.5f), c.d(21.0f), HookUiController.TEXT);
        c.hit(bx, by, bs, bs, b -> this.close());
        String title = this.many != null ? String.valueOf(this.many.getName()) : this.one.blocksOnly() ? "Pick a block" : "Pick an item";
        r.text(title, bx + bs + c.d(14.0f), by + c.d(1.0f), c.d(19.0f), 1, HookUiController.TEXT);
        r.text(this.many == null ? "Click the one you want" : this.many.isPickerOnly() ? "Click to pick, click again to take it out" : "Click to pick, right click to change the color", bx + bs + c.d(14.0f), by + c.d(24.0f), c.d(11.5f), 0, HookUiController.SUB);
        float fw = c.d(250.0f);
        c.field(r, x + w - fw - c.d(18.0f), by + c.d(1.0f), fw, c.d(38.0f), this.query, "Search " + this.all.size() + "…", true, 1.0f, UiIcon.SEARCH);

        float top = by + bs + c.d(16.0f), foot = y + h - c.d(18.0f), left = bx;
        // topics
        float tw = this.topics.size() > 1 ? c.d(126.0f) : 0;
        if (tw > 0) {
            float ty = top;
            for (Map.Entry<String, Integer> t : this.topics.entrySet()) {
                boolean on = this.query.isEmpty() && t.getKey().equals(this.topic);
                float th = c.d(34.0f), o = c.an("bp:t" + t.getKey(), on ? 1.0f : 0.0f, 14.0f), v = c.an("bp:th" + t.getKey(), c.hot(left, ty, tw, th) ? 1.0f : 0.0f, 14.0f);
                r.round(left, ty, tw, th, c.d(11.0f), UiEasing.mix(UiRenderer.white(0.05f * v), UiPalette.accent(0.92f), o));
                r.text(t.getKey(), left + c.d(12.0f), ty + c.d(9.5f), c.d(12.5f), 1, UiEasing.mix(UiRenderer.white(0.66f + 0.3f * v), HookUiController.INK, o));
                r.textRight(String.valueOf(t.getValue()), left + tw - c.d(10.0f), ty + c.d(11.0f), c.d(10.5f), 0, UiEasing.mix(UiRenderer.white(0.35f), HookUiController.INK, o));
                c.hit(left, ty, tw, th, b -> { this.topic = t.getKey(); this.query = ""; this.scroll[1] = 0; UiAudio.play(UiAudio.Cue.TAB); });
                ty += th + c.d(3.0f);
            }
            left += tw + c.d(14.0f);
        }
        // what is picked
        float right = x + w - c.d(18.0f);
        if (this.many != null) {
            float sw = c.d(190.0f), sx = right - sw;
            this.picked(r, sx, top, sw, foot - top);
            right = sx - c.d(14.0f);
        }
        // everything
        List<Thing> l = this.visible();
        float gw = right - left, cell = c.d(52.0f), g = c.d(7.0f);
        int cols = Math.max(1, (int) ((gw + g) / (cell + g)));
        cell = (gw - g * (cols - 1)) / cols;
        float all = (l.size() + cols - 1) / cols * (cell + g) - g, gh = foot - top;
        this.grid[0] = left; this.grid[1] = top; this.grid[2] = gw; this.grid[3] = gh;
        this.gridMax = Math.max(0, all - gh);
        float off = c.scroll(this.scroll, this.gridMax);
        Thing over = null;
        float ox = 0, oy = 0;
        r.pushClip(left - c.d(3.0f), top, gw + c.d(6.0f), gh);
        c.hitClip = new float[]{left, top, gw, gh};
        Object now = this.one != null ? c.host.itemOf(this.one) : null;
        for (int i = (int) (off / (cell + g)) * cols; i < l.size(); i++) {
            float cx = left + i % cols * (cell + g), cy = top + i / cols * (cell + g) - off;
            if (cy > top + gh) break;
            Thing t = l.get(i);
            boolean on = t.entry != null ? t.entry.enabled() : t.item == now, hot = c.hot(cx, cy, cell, cell);
            int k = t.entry != null && !this.many.isPickerOnly() ? t.entry.color().getRGB() & 0xFFFFFF : UiPalette.accent(1.0f) & 0xFFFFFF;
            r.round(cx, cy, cell, cell, c.d(13.0f), on ? k | 0x33000000 : UiRenderer.white(hot ? 0.09f : 0.035f));
            if (on) r.outline(cx, cy, cell, cell, c.d(13.0f), line * 1.5f, k | 0xE0000000);
            else if (hot) r.outline(cx, cy, cell, cell, c.d(13.0f), line, UiRenderer.white(0.2f));
            float s = cell * (hot ? 0.66f : 0.6f);
            r.item(t.item, cx + (cell - s) / 2, cy + (cell - s) / 2, s);
            if (on) { r.circle(cx + cell - c.d(9.0f), cy + c.d(9.0f), c.d(6.0f), k | 0xFF000000); r.icon(UiIcon.CHECK, cx + cell - c.d(13.0f), cy + c.d(5.0f), c.d(8.0f), HookUiController.INK); }
            if (hot) { over = t; ox = cx + cell / 2; oy = cy; }
            c.hit(cx, cy, cell, cell, b -> {
                if (b == 1 && t.entry != null && !this.many.isPickerOnly()) { if (!t.entry.enabled()) t.entry.toggle(); c.openColor(colorOf(t.entry)); }
                else this.pick(t);
            });
        }
        c.hitClip = null;
        r.popClip();
        c.scrollbar(r, right + c.d(3.0f), top, gh, off, this.gridMax, all, this.scroll);
        if (l.isEmpty()) r.textCentered("Nothing found. Try a shorter word.", left + gw / 2, top + gh / 2, c.d(13.0f), 0, HookUiController.SUB);
        if (over != null) {
            float nw = r.textWidth(over.name, c.d(12.0f), 1) + c.d(20.0f), nh = c.d(26.0f), nx = Math.max(x + c.d(8.0f), Math.min(x + w - nw - c.d(8.0f), ox - nw / 2)), ny = oy - nh - c.d(5.0f) < top ? oy + cell + c.d(5.0f) : oy - nh - c.d(5.0f);
            r.round(nx, ny, nw, nh, c.d(9.0f), UiRenderer.argb(0.98f, 38, 39, 46));
            r.outline(nx, ny, nw, nh, c.d(9.0f), line, UiRenderer.white(0.14f));
            r.text(over.name, nx + c.d(10.0f), ny + c.d(6.0f), c.d(12.0f), 1, HookUiController.TEXT);
        }
        r.popTransform();
        r.popAlpha();
    }

    /** The tray on the right: picked things with their colour, one click takes them out again. */
    private void picked(UiRenderer r, float x, float y, float w, float h) {
        HookUiController c = this.c;
        float line = Math.max(1.0f, c.u * 0.9f);
        r.round(x, y, w, h, c.d(16.0f), UiRenderer.white(0.03f));
        r.outline(x, y, w, h, c.d(16.0f), line, UiRenderer.white(0.06f));
        List<Thing> on = new ArrayList<>();
        for (Thing t : this.all) if (t.entry.enabled()) on.add(t);
        r.text("Picked", x + c.d(14.0f), y + c.d(13.0f), c.d(13.5f), 1, HookUiController.TEXT);
        r.textRight(String.valueOf(on.size()), x + w - c.d(14.0f), y + c.d(14.0f), c.d(12.5f), 1, UiPalette.accent(1.0f));
        float top = y + c.d(40.0f), foot = y + h - c.d(94.0f), row = c.d(38.0f);
        this.tray[0] = x; this.tray[1] = top; this.tray[2] = w; this.tray[3] = foot - top;
        float all = on.size() * row;
        this.trayMax = Math.max(0, all - (foot - top));
        float off = c.scroll(this.side, this.trayMax);
        r.pushClip(x, top, w, foot - top);
        c.hitClip = new float[]{x, top, w, foot - top};
        for (int i = (int) (off / row); i < on.size(); i++) {
            Thing t = on.get(i);
            float ry = top + i * row - off;
            if (ry > foot) break;
            boolean hot = c.hot(x, ry, w, row);
            if (hot) r.round(x + c.d(6.0f), ry + c.d(1.0f), w - c.d(12.0f), row - c.d(2.0f), c.d(10.0f), UiRenderer.white(0.06f));
            r.item(t.item, x + c.d(12.0f), ry + c.d(8.0f), c.d(22.0f));
            float s = this.many.isPickerOnly() ? 0 : c.d(16.0f), sx = x + w - c.d(18.0f) - s;
            r.text(r.ellipsize(t.name, sx - x - c.d(46.0f), c.d(12.0f), 0), x + c.d(41.0f), ry + c.d(11.5f), c.d(12.0f), 0, UiRenderer.white(0.88f));
            c.hit(x, ry, w, row, b -> this.pick(t));
            if (s > 0) {
                r.round(sx, ry + (row - s) / 2, s, s, s * 0.36f, 0xFF000000 | t.entry.color().getRGB());
                r.outline(sx, ry + (row - s) / 2, s, s, s * 0.36f, line, UiRenderer.white(0.35f));
                c.hit(sx - c.d(6.0f), ry, s + c.d(12.0f), row, b -> c.openColor(colorOf(t.entry)));
            }
        }
        c.hitClip = null;
        r.popClip();
        c.scrollbar(r, x + w - c.d(7.0f), top, foot - top, off, this.trayMax, all, this.side);
        if (on.isEmpty()) r.textCentered("Nothing yet", x + w / 2, top + c.d(30.0f), c.d(12.0f), 0, HookUiController.SUB);
        List<Thing> now = this.visible();
        boolean every = this.topic.equals("All") && this.query.isEmpty();
        this.button(r, x + c.d(10.0f), foot + c.d(10.0f), w - c.d(20.0f), every ? "Pick a topic to add all" : "Add all " + now.size() + " shown", !every, () -> now.forEach(t -> t.entry.setEnabled(true)));
        this.button(r, x + c.d(10.0f), foot + c.d(50.0f), w - c.d(20.0f), "Clear all", !on.isEmpty(), () -> on.forEach(t -> t.entry.setEnabled(false)));
    }

    private void button(UiRenderer r, float x, float y, float w, String text, boolean works, Runnable run) {
        HookUiController c = this.c;
        float h = c.d(34.0f), a = c.an("bp:b" + (int) (y - c.wy), works && c.hot(x, y, w, h) ? 1.0f : 0.0f, 14.0f);
        r.round(x, y, w, h, c.d(11.0f), UiRenderer.white(0.05f + 0.06f * a));
        r.textCentered(text, x + w / 2, y + c.d(10.0f), c.d(12.0f), 1, UiRenderer.white(works ? 0.8f + 0.2f * a : 0.3f));
        if (works) c.hit(x, y, w, h, b -> { run.run(); UiAudio.play(UiAudio.Cue.CONFIRM); });
    }
}
