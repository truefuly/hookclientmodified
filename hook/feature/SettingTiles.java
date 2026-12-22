package hook.feature;

import hook.module.Module;
import hook.module.setting.BindSetting;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ButtonSetting;
import hook.module.setting.ChoiceSetting;
import hook.module.setting.ItemSetting;
import hook.module.setting.MinMaxSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.RgbSetting;
import hook.module.setting.Setting;
import hook.module.setting.SettingVisibility;
import hook.module.setting.StorageBlocksSetting;
import hook.module.setting.StringSetting;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The settings of a module as tiles, sorted by topic: choices show all their options, switches stand three in a row
 * with a picture of what they are about and their colour, sliders two in a row. Extras fold out under "More".
 */
final class SettingTiles {
    /** One topic on a page. fold = the switch that opens it, null for a topic that is always open. */
    record Group(String title, List<Setting> list, BooleanSetting fold, int hidden) {
    }

    private record Tile(Setting st, RgbSetting tint, float x, float y, float w, float h) {
    }

    private static final int COLS = 12;
    private final HookUiController c;

    SettingTiles(HookUiController c) {
        this.c = c;
    }

    // ------------------------------------------------------------------ topics

    static String nameOf(Setting s) {
        return s.getName() == null ? "" : s.getName().toString();
    }

    private static final Pattern TARGETS = Pattern.compile("player|mob|friend|animal|monster|entit|target|weapon|sword|axes|mace|spear|trident|hostile|passive|neutral|named|tamed|villager|pets|boss|armor stand|holding|ignore|skip"),
        TIMING = Pattern.compile("delay|speed|tick|cooldown|time|interval|per second|seconds|duration|pause|chance|cps|reaction|repeat"),
        ALERTS = Pattern.compile("chat|sound|alert|notif|volume|message|toast"),
        LOOK = Pattern.compile("colou?r|opacity|alpha\\b|^fill$|outline|glow|tracer|beam|line width|\\bstyle|shape|rainbow|fade|font|background|shadow|label|\\btags?\\b|animation|theme|^show |\\bscale\\b|text size");

    static String topic(Setting s) {
        String n = nameOf(s).toLowerCase(Locale.ROOT);
        if (s instanceof RgbSetting) return "Look";
        if (ALERTS.matcher(n).find()) return "Alerts";
        if (TIMING.matcher(n).find()) return "Timing";
        if (s instanceof BooleanSetting && TARGETS.matcher(n).find()) return "Targets";
        if (LOOK.matcher(n).find()) return "Look";
        return "Main";
    }

    private static final List<String> ORDER = List.of("Main", "Targets", "Timing", "Look", "Alerts");

    /** Replaces the plain settings of a page by topics. Pictures, previews and their headings stay where they are. */
    static List<Object> arrange(Module m, List<Object> items, java.util.function.Predicate<Object> own) {
        if (m instanceof CorzBots.Bot b) items = b.sections(items);
        List<Object> out = new ArrayList<>();
        List<Setting> run = new ArrayList<>();
        String title = null;
        boolean plain = true;
        for (Object o : items) if (!(o instanceof Setting)) plain = false;
        for (Object o : items) {
            if (o instanceof Setting s && !own.test(o)) {
                if (!(s instanceof BindSetting b && b.isModuleKey())) run.add(s);
                continue;
            }
            flush(m, out, run, title, plain);
            title = null;
            if (o instanceof String t) title = t;
            else out.add(o);
            // a heading over a picture stays a heading
            if (title != null) {
                int i = items.indexOf(o) + 1;
                if (i < items.size() && (!(items.get(i) instanceof Setting) || own.test(items.get(i)))) { out.add(title); title = null; }
            }
        }
        flush(m, out, run, title, plain);
        return out;
    }

    private static void flush(Module m, List<Object> out, List<Setting> run, String title, boolean plain) {
        if (run.isEmpty()) return;
        List<Setting> all = new ArrayList<>(run);
        run.clear();
        BooleanSetting more = null;
        for (Setting s : all) if (s instanceof BooleanSetting b && nameOf(s).equals("More Settings")) more = b;
        List<Setting> extra = new ArrayList<>();
        if (more != null) {
            all.remove(more);
            for (Setting s : all) if (SettingVisibility.isAdvanced(s)) extra.add(s);
            all.removeAll(extra);
        }
        if (title != null || !plain || all.size() <= 6) {
            if (!all.isEmpty()) out.add(new Group(title, all, null, 0));
        } else {
            Map<String, List<Setting>> by = new HashMap<>();
            for (Setting s : all) by.computeIfAbsent(topic(s), k -> new ArrayList<>()).add(s);
            // a colour goes where its switch is
            for (Setting s : all) if (s instanceof RgbSetting r) {
                BooleanSetting b = switchOf(r, all);
                if (b == null) continue;
                String t = topic(b);
                if (!t.equals("Look")) { by.get("Look").remove(r); by.get(t).add(r); }
            }
            List<Setting> main = by.computeIfAbsent("Main", k -> new ArrayList<>());
            // a topic of one is no topic
            for (String k : ORDER) if (!k.equals("Main") && by.get(k) != null && by.get(k).size() == 1) main.addAll(by.remove(k));
            for (String k : ORDER) if (by.get(k) != null && !by.get(k).isEmpty()) out.add(new Group(k, by.get(k), null, 0));
        }
        if (more != null) {
            int hidden = 0;
            for (Setting s : m.getSettings()) if (SettingVisibility.isAdvanced(s)) hidden++;
            out.add(new Group("More", more.getValue() ? extra : List.of(), more, hidden));
        }
    }

    /** "Barrels Color" belongs to the switch "Barrels". */
    private static BooleanSetting switchOf(RgbSetting r, List<Setting> all) {
        String n = nameOf(r);
        if (!n.endsWith(" Color") && !n.endsWith(" Colour")) return null;
        String base = n.substring(0, n.lastIndexOf(' '));
        for (Setting s : all) if (s instanceof BooleanSetting b) {
            String o = nameOf(b);
            if (o.equalsIgnoreCase(base) || o.equalsIgnoreCase(base + "s") || (o + "s").equalsIgnoreCase(base)) return b;
        }
        return null;
    }

    // ------------------------------------------------------------------ pictures

    private static final String[][] ART = {
        {"^boss|dragon", "dragon_head"}, {"^mob kills", "netherite_sword"}, {"trapped chest", "trapped_chest"}, {"ender chest", "ender_chest"}, {"shulker", "shulker_box"}, {"chest|stash|container|storage", "chest"}, {"barrel", "barrel"}, {"hopper", "hopper"}, {"furnace|smelt", "furnace"},
        {"spawner", "spawner"}, {"shield", "shield"}, {"totem", "totem_of_undying"}, {"workstation|anvil", "anvil"}, {"glow", "glowstone_dust"}, {"crystal", "end_crystal"}, {"anchor", "respawn_anchor"}, {"obsidian", "obsidian"}, {"pearl", "ender_pearl"}, {"wind", "wind_charge"},
        {"mace|smash", "mace"}, {"trident", "trident"}, {"spear", "diamond_spear"}, {"\\baxes?\\b", "diamond_axe"}, {"sword|weapon", "diamond_sword"}, {"crit", "netherite_sword"}, {"crossbow|xbow", "crossbow"}, {"\\bbow\\b|arrow", "bow"},
        {"golden head|heads|skull", "player_head"}, {"golden apple|gapple|health|heal|heart", "golden_apple"}, {"potion|effect", "splash_potion"}, {"friend", "poppy"}, {"villager|trade|emerald|price|sell|buy", "emerald"},
        {"monster|hostile|\\bmobs?\\b", "zombie_head"}, {"animal|passive|\\bpens?\\b|breed", "wheat"}, {"tame|pets?\\b", "bone"}, {"named|name ?tag|\\btags?\\b", "name_tag"}, {"item frame|frames", "item_frame"}, {"armor stand|stands", "armor_stand"},
        {"armou?r|helmet|chestplate", "diamond_chestplate"}, {"player|people|enem|target", "player_head"}, {"invisible", "glass_bottle"}, {"elytra|fly|flight", "elytra"}, {"rocket|firework", "firework_rocket"},
        {"lava", "lava_bucket"}, {"liquid|water|swim", "water_bucket"}, {"fishing|rod", "fishing_rod"}, {"torch|lamp|light|bright", "torch"}, {"redstone|machine|tech", "redstone"}, {"piston", "piston"},
        {"eat|food|hunger", "cooked_beef"}, {"sapling|plant", "oak_sapling"}, {"bone meal", "bone_meal"}, {"wood|tree|log", "oak_log"}, {"ore\\b|ores", "diamond_ore"}, {"tunnel|mine|mining|dig|break|building", "iron_pickaxe"}, {"shaft|ladder", "ladder"},
        {"tool", "diamond_pickaxe"}, {"deepslate", "deepslate"}, {"kelp", "kelp"}, {"amethyst|geode", "amethyst_shard"}, {"berr", "sweet_berries"}, {"portal|nether", "crying_obsidian"}, {"bed\\b|beds", "red_bed"},
        {"beam", "beacon"}, {"tracer|lines?\\b", "string"}, {"sound|music|volume|song", "note_block"}, {"chat|message|alert|notif", "writable_book"}, {"coordinate|position|direction", "compass"}, {"map|chunk", "filled_map"},
        {"range|distance|reach|view|zoom|look", "spyglass"}, {"time|delay|cooldown|duration|fps|ping|tps|speed", "clock"}, {"glass|transparent|opacity|fog", "glass"}, {"fire|burn", "campfire"}, {"rain|snow|weather", "snowball"},
        {"cloud|sky", "feather"}, {"hand|swing", "stick"}, {"skin|cape|head|face", "player_head"}, {"inventory|hotbar|slot|restock|refill", "bundle"}, {"door|gate", "oak_door"}, {"hole|web|cobweb", "cobweb"}, {"sprint|walk|run|step|jump|strafe", "leather_boots"},
        {"leave|disconnect|server|reconnect", "ender_eye"}, {"stop|pause|off", "barrier"}, {"wall", "bricks"}, {"block|place|scaffold", "bricks"}, {"hidden|hide|skip|ignore", "ender_pearl"}, {"box|outline|frame", "item_frame"}, {"color|rainbow", "magenta_dye"}, {"key|bind", "tripwire_hook"}, {"switch|swap|toggle", "lever"}, {"^other", "bundle"},
        {"randomi|human", "rabbit_foot"}, {"damage|hit|attack|knock", "iron_sword"}, {"drop|collect|pickup|loot", "hopper"}, {"status|info|reason|show", "book"}, {"sneak|crouch|legit", "leather_boots"}, {"only|require|filter", "comparator"}, {"click|mouse", "stone_button"}};
    private static final Map<String, Object> PICKED = new HashMap<>();
    private static List<Pattern> patterns;

    /** The Minecraft item that fits a setting, null when none does. */
    static Object art(Setting s) {
        String n = nameOf(s).toLowerCase(Locale.ROOT);
        if (PICKED.containsKey(n)) return PICKED.get(n);
        if (patterns == null) {
            patterns = new ArrayList<>();
            for (String[] a : ART) patterns.add(Pattern.compile(a[0]));
        }
        Object found = null;
        for (int i = 0; i < ART.length && found == null; i++) if (patterns.get(i).matcher(n).find()) {
            Object item = net.minecraft.class_7923.field_41178.method_63535(net.minecraft.class_2960.method_60656(ART[i][1]));
            if (item != net.minecraft.class_1802.field_8162) found = item;
        }
        PICKED.put(n, found);
        return found;
    }

    // ------------------------------------------------------------------ layout

    private float gap() { return this.c.d(9.0f); }

    private List<String> options(Setting s) {
        List<String> l = new ArrayList<>();
        if (s instanceof ModeSetting<?> m) for (Object o : m.getPossibleValues()) l.add(HookUiController.prettyEnum(String.valueOf(o)));
        else if (s instanceof ChoiceSetting q) l.addAll(q.getModes());
        return l;
    }

    private float chipW(UiRenderer r, String t) { return r.textWidth(t, this.c.d(12.0f), 1) + this.c.d(24.0f); }

    /** Lines the options need in a tile of that width. */
    private int lines(UiRenderer r, List<String> l, float w) {
        float room = w - this.c.d(28.0f), x = 0;
        int n = 1;
        for (String t : l) {
            float cw = this.chipW(r, t);
            if (x > 0 && x + cw > room) { n++; x = 0; }
            x += cw + this.c.d(5.0f);
        }
        return n;
    }

    private static boolean many(List<String> l) { return l.size() > 14; }

    private static int rank(Setting s) {
        if (s instanceof ButtonSetting && nameOf(s).startsWith("Open ") && !nameOf(s).equals("Open Folder")) return -1; // the way into a screen comes first
        if (s instanceof StorageBlocksSetting || s instanceof ItemSetting) return 0;
        if (s instanceof ModeSetting || s instanceof ChoiceSetting) return 1;
        if (s instanceof StringSetting) return 2;
        if (s instanceof BooleanSetting) return 3;
        if (s instanceof NumberSetting || s instanceof MinMaxSetting) return 4;
        if (s instanceof RgbSetting) return 5;
        if (s instanceof BindSetting) return 6;
        return 7;
    }

    private List<Tile> place(UiRenderer r, Group g, float width) {
        List<Setting> list = new ArrayList<>(g.list);
        Map<BooleanSetting, RgbSetting> tints = new HashMap<>();
        for (Setting s : g.list) if (s instanceof RgbSetting q) {
            BooleanSetting b = switchOf(q, g.list);
            if (b != null && !tints.containsKey(b)) { tints.put(b, q); list.remove(q); }
        }
        list.sort(java.util.Comparator.comparingInt(SettingTiles::rank)); // keeps the order inside a kind
        float cell = (width + this.gap()) / COLS;
        // long names need more room: then all switches stand two in a row, that looks calmer than a mix
        boolean wide = false;
        for (Setting s : list) if (s instanceof BooleanSetting b) {
            float room = cell * 4 - this.gap() - this.c.d(14 + 14 + 38 + 8) - (art(s) != null ? this.c.d(30.0f) : 0) - (tints.containsKey(b) ? this.c.d(26.0f) : 0);
            if (r.textWidth(nameOf(s), this.c.d(13.0f), 1) > room) wide = true;
        }
        // rows of 12 columns, whatever is left at the end of a row is shared out: straight edges everywhere
        List<Tile> out = new ArrayList<>();
        List<Object[]> row = new ArrayList<>(); // setting, columns, height
        float y = 0;
        for (int i = 0; i <= list.size(); i++) {
            Setting s = i < list.size() ? list.get(i) : null;
            int span = 12;
            float h = 48;
            if (s instanceof BooleanSetting) span = wide ? 6 : 4;
            else if (s instanceof NumberSetting || s instanceof MinMaxSetting) { span = 6; h = 66; }
            else if (s instanceof ModeSetting || s instanceof ChoiceSetting) {
                float sum = this.c.d(28.0f);
                for (String t : this.options(s)) sum += this.chipW(r, t) + this.c.d(5.0f);
                span = many(this.options(s)) || sum <= cell * 6 - this.gap() ? 6 : 12;
            } else if (s instanceof StringSetting) { span = nameOf(s).length() < 12 ? 6 : 12; h = 82; }
            else if (s instanceof ItemSetting) { span = 6; h = 62; }
            else if (s instanceof StorageBlocksSetting) h = 96;
            else if (s instanceof RgbSetting) span = 4;
            else if (s instanceof BindSetting) span = 6;
            else if (s != null) { span = r.textWidth(nameOf(s), this.c.d(13.0f), 1) > cell * 4 - this.c.d(66.0f) ? 6 : 4; h = 46; }
            int used = 0;
            for (Object[] o : row) used += (Integer) o[1];
            if (!row.isEmpty() && (s == null || used + span > COLS || rank((Setting) row.get(row.size() - 1)[0]) != rank(s))) {
                int free = COLS - used;
                float x = 0, high = 0;
                for (Object[] o : row) {
                    float w = cell * ((Integer) o[1] + free / (float) row.size()) - this.gap();
                    Setting t = (Setting) o[0];
                    float th = this.c.d((Float) o[2]);
                    if (t instanceof ModeSetting || t instanceof ChoiceSetting) th = this.c.d(many(this.options(t)) ? 82 : 46 + 38 * this.lines(r, this.options(t), w));
                    out.add(new Tile(t, t instanceof BooleanSetting b ? tints.get(b) : null, x, y, w, th));
                    high = Math.max(high, th);
                    x += w + this.gap();
                }
                for (int k = out.size() - row.size(); k < out.size(); k++) { Tile o = out.get(k); out.set(k, new Tile(o.st, o.tint, o.x, o.y, o.w, high)); }
                y += high + this.gap();
                row.clear();
            }
            if (s != null) row.add(new Object[]{s, span, h});
        }
        return out;
    }

    private float head(Group g) { return g.title == null ? 0 : this.c.d(g.fold != null ? 44.0f : 32.0f); }

    private final Map<Group, Float> heights = new java.util.WeakHashMap<>();
    /** How far a folded topic is open. */
    private float openOf(Group g) { return g.fold == null ? 1.0f : this.c.an("fold:" + System.identityHashCode(g.fold), g.fold.getValue() ? 1.0f : 0.0f, 12.0f); }

    float height(UiRenderer r, Group g, float width) {
        float h = 0;
        for (Tile t : this.place(r, g, width)) h = Math.max(h, t.y + t.h);
        return this.head(g) + h * this.openOf(g);
    }

    // ------------------------------------------------------------------ drawing

    void draw(UiRenderer r, Module m, Group g, float x, float y, float width, boolean live) {
        HookUiController c = this.c;
        float open = this.openOf(g), hh = this.head(g);
        if (g.fold != null) {
            boolean hot = live && c.hot(x, y, width, c.d(38.0f));
            float a = c.an("fold:h" + System.identityHashCode(g.fold), hot ? 1.0f : 0.0f, 14.0f);
            r.round(x, y, width, c.d(36.0f), c.d(12.0f), UiRenderer.white(0.025f + 0.03f * a));
            r.outline(x, y, width, c.d(36.0f), c.d(12.0f), Math.max(1.0f, c.u * 0.9f), UiRenderer.white(0.05f + 0.05f * a));
            r.text(open > 0.5f ? "Fewer settings" : "More settings", x + c.d(38.0f), y + c.d(10.0f), c.d(13.0f), 1, UiEasing.mix(UiRenderer.white(0.7f), HookUiController.TEXT, a));
            float s = c.d(16.0f);
            r.icon(open > 0.5f ? UiIcon.CLOSE : UiIcon.PLUS, x + c.d(13.0f), y + c.d(10.0f), s, UiPalette.accent(0.95f));
            r.textRight(String.valueOf(g.hidden), x + width - c.d(14.0f), y + c.d(11.0f), c.d(12.0f), 1, HookUiController.SUB);
            if (live) c.hit(x, y, width, c.d(36.0f), b -> {
                g.fold.toggle();
                UiAudio.play(g.fold.getValue() ? UiAudio.Cue.OPEN : UiAudio.Cue.BACK);
            });
        } else if (g.title != null) {
            r.round(x + c.d(2.0f), y + c.d(8.0f), c.d(3.0f), c.d(13.0f), c.d(1.5f), UiPalette.accent(0.95f));
            r.text(g.title, x + c.d(13.0f), y + c.d(7.0f), c.d(14.0f), 1, HookUiController.TEXT);
        }
        if (g.list.isEmpty() || open < 0.02f) return;
        r.pushAlpha(open);
        for (Tile t : this.place(r, g, width)) this.tile(r, m, t, x + t.x, y + hh + t.y * open, live && open > 0.9f);
        r.popAlpha();
    }

    /** Where the tiles were drawn last. */
    final Map<Setting, float[]> spots = new java.util.WeakHashMap<>();

    private void tile(UiRenderer r, Module m, Tile t, float x, float y, boolean live) {
        this.spots.put(t.st, new float[]{x, y, t.w, t.h});
        HookUiController c = this.c;
        Setting st = t.st;
        float w = t.w, h = t.h, line = Math.max(1.0f, c.u * 0.9f), rad = c.d(14.0f), pad = c.d(14.0f);
        String key = "tile:" + System.identityHashCode(st), name = nameOf(st);
        boolean hot = live && c.hot(x, y, w, h);
        float a = c.an(key + ":h", hot ? 1.0f : 0.0f, 14.0f);
        float lit = st instanceof BooleanSetting b ? c.an(key + ":on", b.getValue() ? 1.0f : 0.0f, 11.0f) : 0.0f;
        r.round(x, y, w, h, rad, UiEasing.mix(UiRenderer.white(0.03f + 0.03f * a), UiPalette.accent(0.10f + 0.04f * a), lit));
        r.outline(x, y, w, h, rad, line, UiEasing.mix(UiRenderer.white(0.05f + 0.06f * a), UiPalette.accent(0.34f), lit));
        c.flash(r, st, x, y, w, h);
        if (hot) c.explain(r, st, x, y, w, h);
        // right click puts one setting back, a dot shows it is not at its default
        if (live && HookUiController.resettable(st)) c.hit(x, y, w, h, b -> { if (b == 1) c.resetTile(st); });
        float ch = c.an(key + ":c", HookUiController.changed(st) ? 1.0f : 0.0f, 12.0f);
        if (ch > 0.01f && !(st instanceof BooleanSetting)) r.circle(x + w - c.d(9.0f), y + c.d(9.0f), c.d(2.6f) * ch, UiPalette.accent(0.95f));

        float mid = y + h / 2.0f;
        if (st instanceof BooleanSetting b) {
            float left = x + pad;
            Object art = art(st);
            if (art != null) {
                r.pushAlpha(0.55f + 0.45f * Math.max(lit, a));
                r.item(art, left - c.d(2.0f), mid - c.d(11.0f), c.d(22.0f));
                r.popAlpha();
                left += c.d(28.0f);
            }
            float tw = c.d(36.0f), th = c.d(20.0f), right = x + w - c.d(12.0f) - tw;
            c.toggle(r, right, mid - th / 2.0f, tw, th, lit, a);
            if (live) c.hit(x, y, w, h, k -> {
                if (k == 1) { c.resetTile(st); return; }
                b.toggle();
                if (b.getValue()) hook.killfx.VisualsModule.picked(b);
                UiAudio.play(b.getValue() ? UiAudio.Cue.ON : UiAudio.Cue.OFF);
            });
            if (t.tint != null) {
                float s = c.d(18.0f), sx = right - c.d(9.0f) - s;
                this.swatch(r, t.tint, sx, mid - s / 2.0f, s, live);
                right = sx;
            }
            r.text(r.ellipsize(name, right - left - c.d(6.0f), c.d(13.0f), 1), left, mid - c.d(8.0f), c.d(13.0f), 1, UiEasing.mix(UiRenderer.white(0.8f), HookUiController.TEXT, Math.max(lit, a)));
        } else if (st instanceof NumberSetting n) {
            String v = HookUiController.format(n.getValue(), n.getFormat());
            this.top(r, st, x, y, w, v);
            double span = n.getMax() - n.getMin();
            float at = span <= 0 ? 0 : (float) ((n.getValue() - n.getMin()) / span);
            float ty = y + h - c.d(18.0f);
            c.slider(r, n, x + pad + c.d(2.0f), ty, w - pad * 2 - c.d(4.0f), c.an(key + ":v", at, 20.0f), -1.0f, c.sliding == n ? 1.0f : a);
            if (ch > 0.01f && span > 0) r.round(x + pad + c.d(2.0f) + (w - pad * 2 - c.d(4.0f)) * (float) ((n.getDefaultValue() - n.getMin()) / span) - c.d(1.0f), ty + c.d(6.0f), c.d(2.0f), c.d(5.0f), c.d(1.0f), UiRenderer.white(0.4f * ch));
            if (live) c.hit(x + c.d(6.0f), y + h - c.d(34.0f), w - c.d(12.0f), c.d(34.0f), k -> { if (k == 1) c.resetTile(st); else c.beginSlide(n, 0); });
        } else if (st instanceof MinMaxSetting q) {
            this.top(r, st, x, y, w, HookUiController.format(q.getCurrentMin(), q.getStep()) + " – " + HookUiController.format(q.getCurrentMax(), q.getStep()));
            double span = q.getMaxValue() - q.getMinValue();
            float p = span <= 0 ? 0 : (float) ((q.getCurrentMin() - q.getMinValue()) / span), o = span <= 0 ? 1 : (float) ((q.getCurrentMax() - q.getMinValue()) / span);
            float sx = x + pad + c.d(2.0f), sw = w - pad * 2 - c.d(4.0f);
            c.slider(r, q, sx, y + h - c.d(18.0f), sw, c.an(key + ":v1", p, 20.0f), c.an(key + ":v2", o, 20.0f), c.sliding == q ? 1.0f : a);
            if (live) c.hit(x + c.d(6.0f), y + h - c.d(34.0f), w - c.d(12.0f), c.d(34.0f), k -> {
                float f = (float) ((c.mx - sx) / sw);
                c.beginSlide(q, Math.abs(f - p) <= Math.abs(f - o) && !(f > o) ? 0 : 1);
            });
        } else if (st instanceof ModeSetting<?> || st instanceof ChoiceSetting) this.choice(r, st, key, x, y, w, live);
        else if (st instanceof RgbSetting q) {
            float s = c.d(24.0f);
            this.swatch(r, q, x + c.d(12.0f), mid - s / 2.0f, s, false);
            r.text(r.ellipsize(name, w - c.d(60.0f), c.d(13.0f), 1), x + c.d(46.0f), mid - c.d(14.0f), c.d(13.0f), 1, HookUiController.TEXT);
            r.text(HookUiController.hex(q.getArgb()), x + c.d(46.0f), mid + c.d(3.0f), c.d(10.5f), 0, HookUiController.SUB);
            if (live) c.hit(x, y, w, h, k -> { if (k == 1) c.resetTile(st); else c.openColor(q); });
        } else if (st instanceof ItemSetting q) {
            Object item = c.host.itemOf(q);
            r.round(x + c.d(10.0f), mid - c.d(21.0f), c.d(42.0f), c.d(42.0f), c.d(12.0f), UiRenderer.white(0.05f + 0.04f * a));
            r.item(item, x + c.d(16.0f), mid - c.d(15.0f), c.d(30.0f));
            r.text(name, x + c.d(64.0f), mid - c.d(17.0f), c.d(11.5f), 0, HookUiController.SUB);
            r.text(r.ellipsize(c.host.itemName(item), w - c.d(100.0f), c.d(14.0f), 1), x + c.d(64.0f), mid + c.d(1.0f), c.d(14.0f), 1, HookUiController.TEXT);
            r.icon(UiIcon.CHEVRON_RIGHT, x + w - c.d(28.0f), mid - c.d(8.0f), c.d(16.0f), UiRenderer.white(0.4f + 0.4f * a));
            if (live) c.hit(x, y, w, h, k -> c.openPicker(q));
        } else if (st instanceof StorageBlocksSetting q) this.blocks(r, q, x, y, w, h, a, live);
        else if (st instanceof StringSetting q) {
            r.text(name, x + pad, y + c.d(11.0f), c.d(13.0f), 1, HookUiController.TEXT);
            boolean on = c.editing == q;
            c.field(r, x + c.d(10.0f), y + c.d(36.0f), w - c.d(20.0f), c.d(36.0f), q.getValue() == null ? "" : q.getValue(), "Type here…", on, c.an(key + ":f", on ? 1.0f : a * 0.5f, 15.0f), null);
            if (live) c.hit(x, y, w, h, k -> { c.editing = q; c.caretT = 0.0f; });
        } else if (st instanceof BindSetting q) {
            boolean wait = c.listening == q;
            r.text(r.ellipsize(name, w - c.d(150.0f), c.d(13.0f), 1), x + pad, mid - c.d(8.0f), c.d(13.0f), 1, HookUiController.TEXT);
            this.key(r, q, m, x + w - c.d(10.0f), mid, wait, live);
        } else if (st instanceof ButtonSetting q) {
            float press = c.an(key + ":press", 0.0f, 9.0f);
            if (press > 0.01f) r.round(x, y, w, h, rad, UiPalette.accent(0.3f * press));
            Object art = art(st);
            float left = x + pad;
            if (art != null) { r.item(art, left - c.d(2.0f), mid - c.d(10.0f), c.d(20.0f)); left += c.d(26.0f); }
            r.text(r.ellipsize(name, x + w - left - c.d(30.0f), c.d(13.0f), 1), left, mid - c.d(8.0f), c.d(13.0f), 1, UiEasing.mix(UiRenderer.white(0.85f), HookUiController.TEXT, a));
            r.icon(UiIcon.CHEVRON_RIGHT, x + w - c.d(26.0f), mid - c.d(7.5f), c.d(15.0f), UiEasing.mix(UiRenderer.white(0.35f), UiPalette.accent(1.0f), a));
            if (live) c.hit(x, y, w, h, k -> {
                c.anims.put(key + ":press", new float[]{1.0f});
                UiAudio.play(UiAudio.Cue.CONFIRM);
                q.run();
            });
        }
    }

    /** The key of something, right-aligned at x. Returns how wide it is. */
    float key(UiRenderer r, BindSetting q, Module m, float right, float mid, boolean wait, boolean live) {
        HookUiController c = this.c;
        String t = wait ? "Press a key" : c.keyLabel(q.getValue());
        float w = r.textWidth(t, c.d(12.0f), 1) + c.d(44.0f), h = c.d(28.0f), x = right - w, y = mid - h / 2.0f;
        boolean hot = live && c.hot(x, y, w, h);
        float a = c.an("key:" + System.identityHashCode(q), hot || wait ? 1.0f : 0.0f, 14.0f), beat = wait ? 0.5f + 0.5f * (float) Math.sin(c.time * 6.0f) : 0.0f;
        r.round(x, y, w, h, c.d(10.0f), UiEasing.mix(UiRenderer.white(0.06f + 0.05f * a), UiPalette.accent(0.2f), beat));
        r.outline(x, y, w, h, c.d(10.0f), Math.max(1.0f, c.u * 0.9f), UiEasing.mix(UiRenderer.white(0.09f + 0.08f * a), UiPalette.accent(0.6f), beat));
        r.icon(UiIcon.KEYBOARD, x + c.d(11.0f), mid - c.d(7.5f), c.d(15.0f), UiRenderer.white(0.55f + 0.3f * a));
        r.text(t, x + c.d(32.0f), mid - c.d(7.0f), c.d(12.0f), 1, HookUiController.TEXT);
        if (live) c.hit(x, y, w, h, k -> {
            if (k == 1) { c.assignBind(q, m, -1); return; }
            c.listening = q;
            c.listeningModule = m;
            UiAudio.play(UiAudio.Cue.TICK);
        });
        return w;
    }

    private void top(UiRenderer r, Setting st, float x, float y, float w, String value) {
        HookUiController c = this.c;
        float vw = r.textWidth(value, c.d(13.5f), 1);
        r.text(r.ellipsize(nameOf(st), w - vw - c.d(44.0f), c.d(13.0f), 1), x + c.d(14.0f), y + c.d(12.0f), c.d(13.0f), 1, UiRenderer.white(0.88f));
        r.textRight(value, x + w - c.d(18.0f), y + c.d(12.0f), c.d(13.5f), 1, UiPalette.accent(1.0f));
    }

    private void swatch(UiRenderer r, RgbSetting q, float x, float y, float s, boolean live) {
        HookUiController c = this.c;
        boolean hot = live && c.hot(x - c.d(4.0f), y - c.d(4.0f), s + c.d(8.0f), s + c.d(8.0f));
        float a = c.an("sw:" + System.identityHashCode(q), hot ? 1.0f : 0.0f, 15.0f), g = c.d(1.5f) * a;
        if (a > 0.01f) r.glow(x + s / 2, y + s / 2, s, q.getArgb() & 0xFFFFFF | (int) (90 * a) << 24);
        r.round(x - g, y - g, s + g * 2, s + g * 2, (s + g * 2) * 0.36f, q.getArgb() | 0xFF000000);
        r.outline(x - g, y - g, s + g * 2, s + g * 2, (s + g * 2) * 0.36f, Math.max(1.0f, c.u), UiRenderer.white(0.3f + 0.4f * a));
        if (live) c.hit(x - c.d(5.0f), y - c.d(6.0f), s + c.d(10.0f), s + c.d(12.0f), k -> { if (k == 1) c.resetTile(q); else c.openColor(q); });
    }

    private void choice(UiRenderer r, Setting st, String key, float x, float y, float w, boolean live) {
        HookUiController c = this.c;
        List<String> l = this.options(st);
        int now = st instanceof ModeSetting<?> m ? m.getModeIndex() : ((ChoiceSetting) st).getIndex();
        r.text(r.ellipsize(nameOf(st), w - c.d(40.0f), c.d(13.0f), 1), x + c.d(14.0f), y + c.d(11.0f), c.d(13.0f), 1, UiRenderer.white(0.88f));
        java.util.function.IntConsumer set = i -> {
            if (st instanceof ModeSetting<?> m) m.setModeIndex(i); else ((ChoiceSetting) st).setIndex(i);
            UiAudio.play(UiAudio.Cue.TICK);
        };
        float h = c.d(33.0f), px = x + c.d(14.0f), py = y + c.d(36.0f);
        if (many(l)) {
            // too many to show: arrows and the name
            float bw = w - c.d(28.0f);
            r.round(px, py, bw, h, c.d(11.0f), UiRenderer.white(0.05f));
            r.textCentered(r.ellipsize(now >= 0 && now < l.size() ? l.get(now) : "", bw - c.d(80.0f), c.d(12.5f), 1) + "   " + (now + 1) + "/" + l.size(), px + bw / 2, py + c.d(9.0f), c.d(12.5f), 1, HookUiController.TEXT);
            r.icon(UiIcon.CHEVRON_LEFT, px + c.d(9.0f), py + c.d(8.5f), c.d(16.0f), UiRenderer.white(0.7f));
            r.icon(UiIcon.CHEVRON_RIGHT, px + bw - c.d(25.0f), py + c.d(8.5f), c.d(16.0f), UiRenderer.white(0.7f));
            if (live) {
                c.hit(px, py, bw / 2, h, k -> set.accept((now - 1 + l.size()) % l.size()));
                c.hit(px + bw / 2, py, bw / 2, h, k -> set.accept((now + 1) % l.size()));
            }
            return;
        }
        float room = w - c.d(28.0f), cx = 0, cy = 0;
        float[][] box = new float[l.size()][];
        for (int i = 0; i < l.size(); i++) {
            float cw = this.chipW(r, l.get(i));
            if (cx > 0 && cx + cw > room) { cx = 0; cy += c.d(38.0f); }
            box[i] = new float[]{px + cx, py + cy, cw};
            cx += cw + c.d(5.0f);
        }
        // the marked one glides to the option you pick
        if (now >= 0 && now < box.length) {
            float mx = c.an(key + ":mx", box[now][0] - x, 20.0f) + x, my = c.an(key + ":my", box[now][1] - y, 20.0f) + y, mw = c.an(key + ":mw", box[now][2], 20.0f);
            for (int i = 0; i < box.length; i++) if (i != now) r.round(box[i][0], box[i][1], box[i][2], h, c.d(11.0f), UiRenderer.white(0.045f));
            r.glow(mx + mw / 2, my + h / 2, mw * 0.6f, UiPalette.accent(0.12f));
            r.round(mx, my, mw, h, c.d(11.0f), UiPalette.accent(0.95f));
        }
        for (int i = 0; i < box.length; i++) {
            boolean hot = live && c.hot(box[i][0], box[i][1], box[i][2], h);
            float a = c.an(key + ":o" + i, hot ? 1.0f : 0.0f, 15.0f), on = c.an(key + ":s" + i, i == now ? 1.0f : 0.0f, 16.0f);
            r.textCentered(l.get(i), box[i][0] + box[i][2] / 2, box[i][1] + c.d(9.5f), c.d(12.0f), 1, UiEasing.mix(UiRenderer.white(0.66f + 0.3f * a), HookUiController.INK, on));
            int pick = i;
            if (live) c.hit(box[i][0], box[i][1], box[i][2], h, k -> { if (k == 1) c.resetTile(st); else set.accept(pick); });
        }
    }

    /** The chosen blocks as pictures, a click opens the picker. */
    private void blocks(UiRenderer r, StorageBlocksSetting q, float x, float y, float w, float h, float a, boolean live) {
        HookUiController c = this.c;
        if (q.isColorOnly()) {
            java.awt.Color k = q.entries().get(0).color();
            r.round(x + c.d(14.0f), y + h / 2 - c.d(20.0f), c.d(40.0f), c.d(40.0f), c.d(13.0f), 0xFF000000 | k.getRGB());
            r.text(nameOf(q), x + c.d(68.0f), y + h / 2 - c.d(16.0f), c.d(14.0f), 1, HookUiController.TEXT);
            r.text("Click to change it", x + c.d(68.0f), y + h / 2 + c.d(4.0f), c.d(11.5f), 0, HookUiController.SUB);
            if (live) c.hit(x, y, w, h, b -> c.openColor(BlockPicker.colorOf(q.entries().get(0))));
            return;
        }
        int n = q.selectedCount();
        r.text(nameOf(q), x + c.d(14.0f), y + c.d(12.0f), c.d(13.0f), 1, UiRenderer.white(0.88f));
        r.text(n == 0 ? "Nothing picked yet" : n + " picked", x + c.d(22.0f) + r.textWidth(nameOf(q), c.d(13.0f), 1), y + c.d(13.0f), c.d(12.0f), 0, HookUiController.SUB);
        float s = c.d(42.0f), g = c.d(7.0f), bx = x + c.d(14.0f), by = y + c.d(40.0f), bw = c.d(112.0f), end = x + w - bw - c.d(28.0f);
        int shown = 0, fits = (int) ((end - bx + g) / (s + g));
        for (StorageBlocksSetting.Entry e : q.entries()) {
            if (!e.enabled()) continue;
            if (shown == fits - 1 && n > fits) {
                r.round(bx, by, s, s, c.d(12.0f), UiRenderer.white(0.05f));
                r.textCentered("+" + (n - shown), bx + s / 2, by + c.d(13.0f), c.d(12.5f), 1, HookUiController.TEXT);
                break;
            }
            int k = e.color().getRGB();
            r.round(bx, by, s, s, c.d(12.0f), k & 0xFFFFFF | 0x2E000000);
            r.outline(bx, by, s, s, c.d(12.0f), Math.max(1.0f, c.u), k & 0xFFFFFF | 0x90000000);
            r.item(BlockPicker.picture(e), bx + c.d(8.0f), by + c.d(8.0f), c.d(26.0f));
            bx += s + g;
            shown++;
        }
        float tx = x + w - bw - c.d(14.0f);
        r.round(tx, by + c.d(3.0f), bw, c.d(36.0f), c.d(12.0f), UiPalette.accent(0.86f + 0.12f * a));
        r.textCentered("Choose", tx + bw / 2, by + c.d(13.0f), c.d(13.0f), 1, HookUiController.INK);
        if (live) c.hit(x, y, w, h, b -> c.blockPicker.open(q));
    }
}
